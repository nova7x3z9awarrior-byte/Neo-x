package com.example.data.vault

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.LruCache
import com.example.data.local.VaultVideoEntity
import com.example.data.preferences.PlayerPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed class VaultAuthResult {
    data object Success : VaultAuthResult()
    data class LockedOut(val remainingSeconds: Int) : VaultAuthResult()
    data class InvalidPin(val attemptsRemaining: Int) : VaultAuthResult()
    data object KeystoreError : VaultAuthResult()
}

/**
 * Chunked AES-256-GCM Private Vault manager:
 * - 4-digit PIN hashed with PBKDF2WithHmacSHA256 + 16-byte random salt (PBEKeySpec cleared immediately).
 * - Persistent brute-force cooldown after 5 consecutive wrong PIN attempts.
 * - Wrapped data key is NEVER overwritten if unwrapping fails, protecting existing encrypted videos.
 * - Byte-size-capped thumbnail LRU cache (4 MB max).
 */
class PrivateVaultManager(
    private val context: Context,
    private val preferences: PlayerPreferencesRepository
) {
    private val secureRandom = SecureRandom()
    private val vaultDir: File by lazy { File(context.filesDir, "vault").apply { mkdirs() } }
    private val tempPlayDir: File by lazy { File(context.cacheDir, "vault_play").apply { mkdirs() } }
    private val restoredDir: File by lazy { File(context.filesDir, "restored").apply { mkdirs() } }

    @Volatile
    private var activeDataKey: SecretKeySpec? = null

    private val thumbCache = object : LruCache<String, Bitmap>(MAX_THUMB_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    fun isUnlocked(): Boolean = activeDataKey != null

    fun lockVault() {
        activeDataKey = null
        thumbCache.evictAll()
        wipeTempPlaybackCache()
    }

    fun wipeTempPlaybackCache() {
        runCatching {
            tempPlayDir.listFiles()?.forEach { it.deleteRecursively() }
        }
    }

    suspend fun setupPinAndUnlock(pin: String): Boolean = withContext(Dispatchers.IO) {
        if (!isValidPinFormat(pin)) return@withContext false
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hash = hashPin(pin, salt)
        preferences.saveVaultPinHash(
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        )
        preferences.saveVaultLockoutState(attempts = 0, lockoutUntilMs = 0L)
        activeDataKey = loadOrCreateDataKey()
        activeDataKey != null
    }

    suspend fun verifyPinAndUnlock(pin: String): VaultAuthResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val (failedAttempts, lockoutUntilMs) = preferences.getVaultLockoutState()
        if (lockoutUntilMs > now) {
            val remaining = (((lockoutUntilMs - now) + 999L) / 1000L).toInt().coerceAtLeast(1)
            return@withContext VaultAuthResult.LockedOut(remaining)
        }

        val (storedHashB64, storedSaltB64, _) = preferences.getVaultCredentials()
        if (storedHashB64.isBlank() || storedSaltB64.isBlank()) {
            return@withContext VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS)
        }
        val salt = Base64.decode(storedSaltB64, Base64.NO_WRAP)
        val expectedHash = Base64.decode(storedHashB64, Base64.NO_WRAP)
        val actualHash = hashPin(pin, salt)
        val valid = MessageDigest.isEqual(expectedHash, actualHash)
        if (!valid) {
            val nextAttempts = failedAttempts + 1
            return@withContext if (nextAttempts >= MAX_PIN_ATTEMPTS) {
                preferences.saveVaultLockoutState(
                    attempts = 0,
                    lockoutUntilMs = now + LOCKOUT_DURATION_MS
                )
                VaultAuthResult.LockedOut((LOCKOUT_DURATION_MS / 1000L).toInt())
            } else {
                preferences.saveVaultLockoutState(attempts = nextAttempts, lockoutUntilMs = 0L)
                VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS - nextAttempts)
            }
        }

        preferences.saveVaultLockoutState(attempts = 0, lockoutUntilMs = 0L)
        val key = loadOrCreateDataKey() ?: return@withContext VaultAuthResult.KeystoreError
        activeDataKey = key
        VaultAuthResult.Success
    }

    suspend fun changePin(currentPin: String, newPin: String): VaultAuthResult = withContext(Dispatchers.IO) {
        if (!isValidPinFormat(newPin)) return@withContext VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS)
        val authResult = verifyPinAndUnlock(currentPin)
        if (authResult !is VaultAuthResult.Success) return@withContext authResult
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hash = hashPin(newPin, salt)
        preferences.saveVaultPinHash(
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        )
        VaultAuthResult.Success
    }

    suspend fun encryptVideoIntoVault(
        sourceUri: Uri,
        title: String,
        durationMs: Long,
        sizeBytes: Long,
        width: Int,
        height: Int
    ): VaultVideoEntity? = withContext(Dispatchers.IO) {
        val key = activeDataKey ?: return@withContext null
        val itemId = UUID.randomUUID().toString()
        val encVideoFile = safeChild(vaultDir, "$itemId.knxv") ?: return@withContext null
        val encThumbFile = safeChild(vaultDir, "$itemId.thumb.knxv") ?: return@withContext null

        var detectedDur = durationMs
        var detectedW = width
        var detectedH = height
        var thumbBytes: ByteArray? = null

        val retriever = MediaMetadataRetriever()
        runCatching {
            if (sourceUri.scheme == "file") {
                sourceUri.path?.let { retriever.setDataSource(it) }
            } else {
                retriever.setDataSource(context, sourceUri)
            }
            if (detectedDur <= 0L) {
                detectedDur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }
            if (detectedW <= 0) {
                detectedW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            }
            if (detectedH <= 0) {
                detectedH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            }
            val frame = retriever.getScaledFrameAtTime(
                1_500_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                320,
                180
            ) ?: retriever.frameAtTime
            if (frame != null) {
                val baos = ByteArrayOutputStream()
                frame.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                thumbBytes = baos.toByteArray()
                thumbCache.put(itemId, frame)
            }
        }
        runCatching { retriever.release() }

        val inputStream = runCatching {
            if (sourceUri.scheme == "file") {
                val path = sourceUri.path ?: return@runCatching null
                FileInputStream(File(path))
            } else {
                context.contentResolver.openInputStream(sourceUri)
            }
        }.getOrNull() ?: return@withContext null

        val success = runCatching {
            BufferedInputStream(inputStream, CHUNK_SIZE).use { bis ->
                DataOutputStream(BufferedOutputStream(FileOutputStream(encVideoFile), CHUNK_SIZE)).use { dos ->
                    dos.write(MAGIC_HEADER)
                    val buffer = ByteArray(CHUNK_SIZE)
                    val cipher = Cipher.getInstance(AES_GCM)
                    while (true) {
                        val read = bis.read(buffer)
                        if (read <= 0) break
                        val iv = ByteArray(IV_LENGTH).also { secureRandom.nextBytes(it) }
                        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                        val encryptedChunk = cipher.doFinal(buffer, 0, read)
                        dos.writeInt(encryptedChunk.size)
                        dos.write(iv)
                        dos.write(encryptedChunk)
                    }
                    dos.flush()
                }
            }
        }.isSuccess

        if (!success) {
            encVideoFile.delete()
            thumbCache.remove(itemId)
            return@withContext null
        }

        val localThumb = thumbBytes
        if (localThumb != null) {
            runCatching {
                val encryptedThumb = encryptSmallBlob(key, localThumb)
                FileOutputStream(encThumbFile).use { it.write(encryptedThumb) }
            }
        }

        val actualSize = if (sizeBytes > 0L) sizeBytes else encVideoFile.length()

        // If source is an app-internal file (such as restored or demo), delete plaintext after confirmed encryption
        if (sourceUri.scheme == "file") {
            val srcPath = sourceUri.path
            if (srcPath != null) {
                val srcFile = File(srcPath)
                val canonical = runCatching { srcFile.canonicalPath }.getOrNull()
                val filesCanonical = runCatching { context.filesDir.canonicalPath }.getOrNull()
                if (canonical != null && filesCanonical != null && canonical.startsWith(filesCanonical + File.separator)) {
                    runCatching { srcFile.delete() }
                }
            }
        }

        VaultVideoEntity(
            id = itemId,
            title = title,
            originalUri = sourceUri.toString(),
            encryptedFilePath = encVideoFile.absolutePath,
            encryptedThumbPath = if (encThumbFile.exists()) encThumbFile.absolutePath else "",
            durationMs = detectedDur,
            sizeBytes = actualSize,
            width = detectedW,
            height = detectedH
        )
    }

    suspend fun getDecryptedThumbnail(item: VaultVideoEntity): Bitmap? = withContext(Dispatchers.IO) {
        thumbCache.get(item.id)?.let { return@withContext it }
        val key = activeDataKey ?: return@withContext null
        if (item.encryptedThumbPath.isBlank()) return@withContext null
        val thumbFile = File(item.encryptedThumbPath)
        if (!thumbFile.exists() || !isInsideVaultDir(thumbFile)) return@withContext null

        val bitmap = runCatching {
            val blob = thumbFile.readBytes()
            val plain = decryptSmallBlob(key, blob)
            BitmapFactory.decodeByteArray(plain, 0, plain.size)
        }.getOrNull()

        if (bitmap != null) {
            thumbCache.put(item.id, bitmap)
        }
        bitmap
    }

    suspend fun decryptToTempPlaybackFile(item: VaultVideoEntity): File? = withContext(Dispatchers.IO) {
        val key = activeDataKey ?: return@withContext null
        val encFile = File(item.encryptedFilePath)
        if (!encFile.exists() || !isInsideVaultDir(encFile)) return@withContext null
        tempPlayDir.mkdirs()
        val tempFile = safeChild(tempPlayDir, "${item.id}.mp4") ?: return@withContext null
        if (tempFile.exists() && tempFile.length() > 0L) {
            return@withContext tempFile
        }
        val ok = decryptFileStream(key, encFile, tempFile)
        if (ok) tempFile else {
            tempFile.delete()
            null
        }
    }

    suspend fun restoreFromVault(item: VaultVideoEntity): File? = withContext(Dispatchers.IO) {
        val key = activeDataKey ?: return@withContext null
        val encFile = File(item.encryptedFilePath)
        if (!encFile.exists() || !isInsideVaultDir(encFile)) return@withContext null
        val safeTitle = item.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { item.id }
        val targetFile = safeChild(restoredDir, "${safeTitle}_${item.id.take(6)}.mp4") ?: return@withContext null
        val ok = decryptFileStream(key, encFile, targetFile)
        if (!ok) {
            targetFile.delete()
            return@withContext null
        }
        deleteEncryptedFiles(item)
        targetFile
    }

    suspend fun deleteVaultItemFiles(item: VaultVideoEntity) = withContext(Dispatchers.IO) {
        deleteEncryptedFiles(item)
    }

    private fun deleteEncryptedFiles(item: VaultVideoEntity) {
        thumbCache.remove(item.id)
        val vid = File(item.encryptedFilePath)
        if (isInsideVaultDir(vid)) runCatching { vid.delete() }
        if (item.encryptedThumbPath.isNotBlank()) {
            val th = File(item.encryptedThumbPath)
            if (isInsideVaultDir(th)) runCatching { th.delete() }
        }
        safeChild(tempPlayDir, "${item.id}.mp4")?.let { tmp ->
            if (tmp.exists()) runCatching { tmp.delete() }
        }
    }

    private fun decryptFileStream(key: SecretKeySpec, srcFile: File, dstFile: File): Boolean {
        return runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(srcFile), CHUNK_SIZE)).use { dis ->
                val magic = ByteArray(MAGIC_HEADER.size)
                dis.readFully(magic)
                if (!magic.contentEquals(MAGIC_HEADER)) {
                    throw IllegalStateException("Invalid vault file header")
                }
                BufferedOutputStream(FileOutputStream(dstFile), CHUNK_SIZE).use { bos ->
                    val cipher = Cipher.getInstance(AES_GCM)
                    while (true) {
                        val chunkLen = try {
                            dis.readInt()
                        } catch (_: EOFException) {
                            break
                        }
                        if (chunkLen <= IV_LENGTH || chunkLen > CHUNK_SIZE + 1024) {
                            throw IllegalStateException("Invalid encrypted chunk length")
                        }
                        val iv = ByteArray(IV_LENGTH)
                        dis.readFully(iv)
                        val cipherBytes = ByteArray(chunkLen)
                        dis.readFully(cipherBytes)
                        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                        val plain = cipher.doFinal(cipherBytes)
                        bos.write(plain)
                    }
                    bos.flush()
                }
            }
        }.isSuccess
    }

    private suspend fun loadOrCreateDataKey(): SecretKeySpec? {
        val (_, _, wrappedPair) = preferences.getVaultCredentials()
        val (wrappedKeyB64, keyIvB64) = wrappedPair
        val masterKey = getOrCreateAndroidKeyStoreMasterKey() ?: return null

        // NEVER overwrite an existing wrapped key if unwrapping fails — that would permanently lose encrypted files
        if (wrappedKeyB64.isNotBlank() && keyIvB64.isNotBlank()) {
            return runCatching {
                val cipher = Cipher.getInstance(AES_GCM)
                val iv = Base64.decode(keyIvB64, Base64.NO_WRAP)
                val wrapped = Base64.decode(wrappedKeyB64, Base64.NO_WRAP)
                cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                val rawKey = cipher.doFinal(wrapped)
                SecretKeySpec(rawKey, "AES")
            }.getOrNull()
        }

        val keyGen = KeyGenerator.getInstance("AES").apply { init(256, secureRandom) }
        val rawDataKey = keyGen.generateKey().encoded
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val encryptedKey = cipher.doFinal(rawDataKey)
        preferences.saveVaultWrappedKey(
            wrappedKeyBase64 = Base64.encodeToString(encryptedKey, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        )
        return SecretKeySpec(rawDataKey, "AES")
    }

    private fun getOrCreateAndroidKeyStoreMasterKey(): SecretKey? {
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
            if (existing != null) return@runCatching existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                MASTER_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        }.getOrNull()
    }

    private fun encryptSmallBlob(key: SecretKeySpec, plain: ByteArray): ByteArray {
        val iv = ByteArray(IV_LENGTH).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plain)
        return iv + encrypted
    }

    private fun decryptSmallBlob(key: SecretKeySpec, blob: ByteArray): ByteArray {
        require(blob.size > IV_LENGTH)
        val iv = blob.copyOfRange(0, IV_LENGTH)
        val cipherBytes = blob.copyOfRange(IV_LENGTH, blob.size)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherBytes)
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, 100_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun isValidPinFormat(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all(Char::isDigit)

    private fun safeChild(baseDir: File, fileName: String): File? {
        val candidate = File(baseDir, fileName)
        return if (candidate.canonicalPath.startsWith(baseDir.canonicalPath + File.separator)) {
            candidate
        } else null
    }

    private fun isInsideVaultDir(file: File): Boolean {
        return runCatching {
            file.canonicalPath.startsWith(vaultDir.canonicalPath + File.separator)
        }.getOrDefault(false)
    }

    companion object {
        const val PIN_LENGTH = 4
        private const val MAX_PIN_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 30_000L
        private const val MAX_THUMB_CACHE_BYTES = 4 * 1024 * 1024 // 4 MB
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "kinox_vault_master_v1"
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val IV_LENGTH = 12
        private const val CHUNK_SIZE = 256 * 1024
        private val MAGIC_HEADER = byteArrayOf('K'.code.toByte(), 'N'.code.toByte(), 'X'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())
    }
}
