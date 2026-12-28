package com.example.data.vault

import com.example.data.local.VaultVideoEntity
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.StringReader
import java.io.StringWriter
import java.util.Properties

private val NXC2_HEADER_MAGIC = byteArrayOf(
    'N'.code.toByte(),
    'X'.code.toByte(),
    'C'.code.toByte(),
    '2'.code.toByte()
)
private const val NXC2_HEADER_VERSION = 2

data class PendingVaultMove(
    val id: String,
    val title: String,
    val originalUri: String,
    val folderUri: String?,
    val encryptedFilePath: String,
    val encryptedThumbPath: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val addedAt: Long
) {
    fun toEntity(): VaultVideoEntity = VaultVideoEntity(
        id = id,
        title = title,
        originalUri = originalUri,
        encryptedFilePath = encryptedFilePath,
        encryptedThumbPath = encryptedThumbPath,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        width = width,
        height = height,
        addedAt = addedAt
    )

    fun serialize(): String {
        val props = Properties()
        props.setProperty("id", id)
        props.setProperty("title", title)
        props.setProperty("originalUri", originalUri)
        if (folderUri != null) props.setProperty("folderUri", folderUri)
        props.setProperty("encryptedFilePath", encryptedFilePath)
        props.setProperty("encryptedThumbPath", encryptedThumbPath)
        props.setProperty("durationMs", durationMs.toString())
        props.setProperty("sizeBytes", sizeBytes.toString())
        props.setProperty("width", width.toString())
        props.setProperty("height", height.toString())
        props.setProperty("addedAt", addedAt.toString())
        val writer = StringWriter()
        props.store(writer, null)
        return writer.toString()
    }

    companion object {
        fun fromEntity(entity: VaultVideoEntity, folderUri: String?): PendingVaultMove =
            PendingVaultMove(
                id = entity.id,
                title = entity.title,
                originalUri = entity.originalUri,
                folderUri = folderUri,
                encryptedFilePath = entity.encryptedFilePath,
                encryptedThumbPath = entity.encryptedThumbPath,
                durationMs = entity.durationMs,
                sizeBytes = entity.sizeBytes,
                width = entity.width,
                height = entity.height,
                addedAt = entity.addedAt
            )

        fun deserialize(raw: String): PendingVaultMove? = runCatching {
            val props = Properties()
            props.load(StringReader(raw))
            val id = props.getProperty("id")?.trim().orEmpty()
            val encPath = props.getProperty("encryptedFilePath")?.trim().orEmpty()
            if (id.isBlank() || encPath.isBlank()) return@runCatching null
            val rawFolder = props.getProperty("folderUri")?.takeIf { it.isNotBlank() }
            PendingVaultMove(
                id = id,
                title = props.getProperty("title") ?: "Vault Video",
                originalUri = props.getProperty("originalUri") ?: "",
                folderUri = rawFolder,
                encryptedFilePath = encPath,
                encryptedThumbPath = props.getProperty("encryptedThumbPath") ?: "",
                durationMs = props.getProperty("durationMs")?.toLongOrNull() ?: 0L,
                sizeBytes = props.getProperty("sizeBytes")?.toLongOrNull() ?: 0L,
                width = props.getProperty("width")?.toIntOrNull() ?: 0,
                height = props.getProperty("height")?.toIntOrNull() ?: 0,
                addedAt = props.getProperty("addedAt")?.toLongOrNull() ?: System.currentTimeMillis()
            )
        }.getOrNull()
    }
}

/**
 * Validates that an NXC2 vault container has a well-formed header and matches its declared
 * plaintext length exactly (catching truncated or corrupted files without decryption).
 */
internal fun isValidNxc2Container(file: File): Boolean {
    if (!file.exists() || !file.isFile) return false
    val fileLen = file.length()
    if (fileLen < 16L) return false
    return runCatching {
        DataInputStream(BufferedInputStream(FileInputStream(file), 512)).use { dis ->
            val magic = ByteArray(4)
            dis.readFully(magic)
            if (!magic.contentEquals(NXC2_HEADER_MAGIC)) return@runCatching false
            val version = dis.readUnsignedByte()
            if (version != NXC2_HEADER_VERSION) return@runCatching false
            val ivLen = dis.readUnsignedByte()
            if (ivLen !in 12..16) return@runCatching false
            if (dis.skipBytes(ivLen) != ivLen) return@runCatching false
            val wrappedLen = dis.readUnsignedShort()
            if (wrappedLen <= 0 || wrappedLen > 256) return@runCatching false
            if (dis.skipBytes(wrappedLen) != wrappedLen) return@runCatching false
            val plaintextSize = dis.readLong()
            if (plaintextSize < 0L) return@runCatching false
            val dataOffset = (4 + 1 + 1 + ivLen + 2 + wrappedLen + 8).toLong()
            if (plaintextSize > Long.MAX_VALUE - dataOffset) return@runCatching false
            fileLen == dataOffset + plaintextSize
        }
    }.getOrDefault(false)
}

/**
 * Crash-safe per-item transaction journal stored under filesDir/vault/.pending_tx/.
 * Written atomically (temp file + fsync + rename) before original files are deleted.
 */
class VaultMoveJournal(private val vaultDir: File) {
    private val journalDir: File
        get() = File(vaultDir, JOURNAL_DIR_NAME).apply { mkdirs() }

    private fun safeFile(name: String): File? = runCatching {
        val dir = journalDir
        val candidate = File(dir, name)
        if (candidate.canonicalPath.startsWith(dir.canonicalPath + File.separator)) candidate else null
    }.getOrNull()

    fun recordPending(entry: PendingVaultMove): Boolean {
        val safeId = sanitizeId(entry.id) ?: return false
        val target = safeFile("$safeId.tx") ?: return false
        val tmp = safeFile("$safeId.tx.tmp") ?: return false
        return runCatching {
            val bytes = entry.serialize().toByteArray(Charsets.UTF_8)
            FileOutputStream(tmp).use { fos ->
                fos.write(bytes)
                fos.flush()
                fos.fd.sync()
            }
            if (target.exists()) target.delete()
            val renamed = tmp.renameTo(target)
            if (!renamed) {
                tmp.delete()
                false
            } else {
                true
            }
        }.getOrElse {
            runCatching { tmp.delete() }
            false
        }
    }

    fun removePending(id: String) {
        val safeId = sanitizeId(id) ?: return
        safeFile("$safeId.tx")?.let { if (it.exists()) runCatching { it.delete() } }
        safeFile("$safeId.tx.tmp")?.let { if (it.exists()) runCatching { it.delete() } }
    }

    fun loadAllPending(): List<PendingVaultMove> {
        val dir = journalDir
        val files = dir.listFiles() ?: return emptyList()
        val entries = mutableListOf<PendingVaultMove>()
        for (file in files) {
            if (!file.isFile) continue
            if (file.name.endsWith(".tmp")) {
                runCatching { file.delete() }
                continue
            }
            if (!file.name.endsWith(".tx")) continue
            val parsed = runCatching {
                PendingVaultMove.deserialize(file.readText(Charsets.UTF_8))
            }.getOrNull()
            if (parsed != null) {
                entries.add(parsed)
            } else {
                runCatching { file.delete() }
            }
        }
        return entries
    }

    private fun sanitizeId(id: String): String? {
        val clean = id.trim()
        if (clean.isEmpty()) return null
        return if (clean.all { it.isLetterOrDigit() || it == '-' || it == '_' }) clean else null
    }

    companion object {
        const val JOURNAL_DIR_NAME = ".pending_tx"

        fun cleanupStalePartFiles(vaultDir: File): Int {
            val files = vaultDir.listFiles() ?: return 0
            var removed = 0
            for (file in files) {
                if (file.isFile && file.name.endsWith(".part")) {
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        removed++
                    }
                }
            }
            return removed
        }
    }
}
