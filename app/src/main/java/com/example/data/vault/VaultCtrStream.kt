package com.example.data.vault

import android.media.MediaDataSource
import android.os.Build
import android.os.ProxyFileDescriptorCallback
import android.system.ErrnoException
import android.system.OsConstants
import androidx.annotation.RequiresApi
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Exact 128-bit big-endian counter addition for AES-CTR random-access decryption.
 */
internal fun addBlockCounter(baseIv: ByteArray, blockOffset: Long): ByteArray {
    require(baseIv.size == 16) { "AES-CTR IV must be 16 bytes" }
    val out = baseIv.copyOf()
    var carry = blockOffset
    var idx = 15
    while (idx >= 0 && carry > 0L) {
        val sum = (out[idx].toInt() and 0xFF) + (carry and 0xFFL).toInt()
        out[idx] = (sum and 0xFF).toByte()
        carry = (carry ushr 8) + (sum ushr 8)
        idx--
    }
    return out
}

/**
 * Thread-safe seekable AES/CTR/NoPadding stream reader over an NXC2 encrypted container.
 * Performs zero disk decryption; decrypts only requested byte ranges in memory.
 */
class CtrStreamReader(
    file: File,
    private val dataOffset: Long,
    val plaintextSize: Long,
    dek: ByteArray,
    baseIv: ByteArray
) : Closeable {
    private val lock = Any()
    private val raf = RandomAccessFile(file, "r")
    private val keySpec = dek.copyOf().let { keyCopy ->
        try {
            SecretKeySpec(keyCopy, "AES")
        } finally {
            keyCopy.fill(0)
        }
    }
    private val ivCopy = baseIv.copyOf()
    private val cipher = Cipher.getInstance("AES/CTR/NoPadding")
    private var closed = false

    fun readAt(position: Long, dest: ByteArray, destOffset: Int, length: Int): Int {
        if (length <= 0 || position < 0L || position >= plaintextSize) return 0
        val toRead = minOf(length.toLong(), plaintextSize - position).toInt()
        if (toRead <= 0) return 0

        synchronized(lock) {
            if (closed) return 0
            val blockIndex = position / 16L
            val inBlockOffset = (position % 16L).toInt()
            val alignedOffset = dataOffset + blockIndex * 16L

            val alignedLength = inBlockOffset + toRead
            val encryptedBuf = ByteArray(alignedLength)
            raf.seek(alignedOffset)
            var totalRead = 0
            while (totalRead < alignedLength) {
                val r = raf.read(encryptedBuf, totalRead, alignedLength - totalRead)
                if (r <= 0) break
                totalRead += r
            }
            if (totalRead <= inBlockOffset) return 0

            val counterIv = addBlockCounter(ivCopy, blockIndex)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, IvParameterSpec(counterIv))
            val decrypted = cipher.doFinal(encryptedBuf, 0, totalRead)
            val usable = minOf(toRead, decrypted.size - inBlockOffset)
            if (usable > 0) {
                System.arraycopy(decrypted, inBlockOffset, dest, destOffset, usable)
            }
            encryptedBuf.fill(0)
            decrypted.fill(0)
            return usable.coerceAtLeast(0)
        }
    }

    override fun close() {
        synchronized(lock) {
            if (!closed) {
                closed = true
                runCatching { raf.close() }
                ivCopy.fill(0)
            }
        }
    }
}

/**
 * Zero-disk seekable MediaDataSource for Vault thumbnail extraction.
 */
class VaultMediaDataSource(
    private val reader: CtrStreamReader
) : MediaDataSource() {
    override fun getSize(): Long = reader.plaintextSize

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position >= reader.plaintextSize) return -1
        val read = reader.readAt(position, buffer, offset, size)
        return if (read <= 0) -1 else read
    }

    override fun close() {
        reader.close()
    }
}

/**
 * Zero-disk seekable ProxyFileDescriptorCallback (API 26+) backing
 * StorageManager.openProxyFileDescriptor for direct libmpv fd:// playback.
 */
@RequiresApi(Build.VERSION_CODES.O)
class NexaProxyFileDescriptorCallback(
    private val reader: CtrStreamReader
) : ProxyFileDescriptorCallback() {
    override fun onGetSize(): Long = reader.plaintextSize

    override fun onRead(offset: Long, size: Int, data: ByteArray): Int {
        if (offset < 0L) throw ErrnoException("onRead", OsConstants.EINVAL)
        if (offset >= reader.plaintextSize) return 0
        return try {
            reader.readAt(offset, data, 0, size)
        } catch (_: Exception) {
            throw ErrnoException("onRead", OsConstants.EIO)
        }
    }

    override fun onWrite(offset: Long, size: Int, data: ByteArray): Int {
        throw ErrnoException("onWrite", OsConstants.EROFS)
    }

    override fun onFsync() {
        // Read-only descriptor
    }

    override fun onRelease() {
        reader.close()
    }
}
