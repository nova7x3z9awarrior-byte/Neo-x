package com.example.data.vault

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class VaultSecurityAndRecoveryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `addBlockCounter handles zero carry multi-byte carry and overflow wrap`() {
        val base = ByteArray(16) { 0 }
        assertArrayEquals(base, addBlockCounter(base, 0L))

        val one = ByteArray(16) { if (it == 15) 1 else 0 }
        assertArrayEquals(one, addBlockCounter(base, 1L))

        val carryBase = ByteArray(16).also { it[15] = 0xFF.toByte() }
        val carryExpected = ByteArray(16).also {
            it[14] = 0x01
            it[15] = 0x00
        }
        assertArrayEquals(carryExpected, addBlockCounter(carryBase, 1L))

        val maxBase = ByteArray(16) { 0xFF.toByte() }
        val wrappedExpected = ByteArray(16) { 0x00 }
        assertArrayEquals(wrappedExpected, addBlockCounter(maxBase, 1L))
    }

    @Test
    fun `CtrStreamReader decrypts random-access slices across block boundaries`() {
        val random = SecureRandom()
        val plaintext = ByteArray(1024 + 13).also { random.nextBytes(it) }
        val dek = ByteArray(32).also { random.nextBytes(it) }
        val baseIv = ByteArray(16).also { random.nextBytes(it) }

        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(dek, "AES"), IvParameterSpec(baseIv))
        val ciphertext = cipher.doFinal(plaintext)

        val headerBytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7)
        val file = tempFolder.newFile("sample.nexa")
        file.writeBytes(headerBytes + ciphertext)

        CtrStreamReader(
            file = file,
            dataOffset = headerBytes.size.toLong(),
            plaintextSize = plaintext.size.toLong(),
            dek = dek,
            baseIv = baseIv
        ).use { reader ->
            // Unaligned read crossing multiple 16-byte block boundaries
            val slice = ByteArray(77)
            val read = reader.readAt(13L, slice, 0, slice.size)
            assertEquals(slice.size, read)
            assertArrayEquals(plaintext.copyOfRange(13, 13 + 77), slice)

            // Tail read clipped cleanly at EOF
            val tailBuf = ByteArray(50)
            val tailStart = plaintext.size - 19
            val tailRead = reader.readAt(tailStart.toLong(), tailBuf, 0, tailBuf.size)
            assertEquals(19, tailRead)
            assertArrayEquals(
                plaintext.copyOfRange(tailStart, plaintext.size),
                tailBuf.copyOfRange(0, 19)
            )

            // Read at EOF returns 0
            assertEquals(0, reader.readAt(plaintext.size.toLong(), tailBuf, 0, tailBuf.size))
        }
    }

    @Test
    fun `isValidNxc2Container accepts intact file and rejects tampered header or truncated body`() {
        val validBody = ByteArray(128) { it.toByte() }
        val validFile = writeNxc2File("valid.nexa", gcmIvLen = 12, wrappedLen = 64, body = validBody)
        assertTrue(isValidNxc2Container(validFile))

        // Missing file
        assertFalse(isValidNxc2Container(File(tempFolder.root, "missing.nexa")))

        // Truncated body
        val truncated = tempFolder.newFile("truncated.nexa")
        val fullBytes = validFile.readBytes()
        truncated.writeBytes(fullBytes.copyOfRange(0, fullBytes.size - 1))
        assertFalse(isValidNxc2Container(truncated))

        // Extra trailing bytes
        val extended = tempFolder.newFile("extended.nexa")
        extended.writeBytes(fullBytes + byteArrayOf(0x42))
        assertFalse(isValidNxc2Container(extended))

        // Corrupted magic bytes
        val badMagic = tempFolder.newFile("bad_magic.nexa")
        badMagic.writeBytes(fullBytes.clone().also { it[0] = 'X'.code.toByte() })
        assertFalse(isValidNxc2Container(badMagic))

        // Unsupported version
        val badVersion = tempFolder.newFile("bad_version.nexa")
        badVersion.writeBytes(fullBytes.clone().also { it[4] = 9 })
        assertFalse(isValidNxc2Container(badVersion))

        // Invalid IV length
        val badIvLen = writeNxc2File("bad_iv.nexa", gcmIvLen = 8, wrappedLen = 64, body = validBody)
        assertFalse(isValidNxc2Container(badIvLen))
    }

    @Test
    fun `VaultMoveJournal persists loads removes and cleans corrupt entries`() {
        val vaultDir = tempFolder.newFolder("vault")
        val journal = VaultMoveJournal(vaultDir)

        val entry = PendingVaultMove(
            id = "abc-123",
            title = "clip.mp4",
            originalUri = "content://media/external/video/media/42",
            folderUri = "mediastore://1",
            encryptedFilePath = File(vaultDir, "v_abc-123.nexa").absolutePath,
            encryptedThumbPath = File(vaultDir, "t_abc-123.nexa").absolutePath,
            durationMs = 15_000L,
            sizeBytes = 4096L,
            width = 1920,
            height = 1080,
            addedAt = 1_700_000_000_000L
        )

        assertTrue(journal.recordPending(entry))

        // Simulate leftover temp and corrupt journal files from an interrupted write
        val journalDir = File(vaultDir, VaultMoveJournal.JOURNAL_DIR_NAME)
        val tmpFile = File(journalDir, "stale.tx.tmp").apply { writeText("id=partial") }
        val corruptFile = File(journalDir, "corrupt.tx").apply { writeText("not-a-valid-entry") }

        val loaded = journal.loadAllPending()
        assertEquals(listOf(entry), loaded)
        assertFalse(tmpFile.exists())
        assertFalse(corruptFile.exists())

        journal.removePending(entry.id)
        assertTrue(journal.loadAllPending().isEmpty())
    }

    @Test
    fun `cleanupStalePartFiles deletes only interrupted part files`() {
        val vaultDir = tempFolder.newFolder("vault_parts")
        val partVideo = File(vaultDir, "v_1.nexa.part").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val partThumb = File(vaultDir, "t_1.nexa.part").apply { writeBytes(byteArrayOf(4, 5)) }
        val completeVideo = File(vaultDir, "v_2.nexa").apply { writeBytes(byteArrayOf(9, 9, 9)) }

        val removed = VaultMoveJournal.cleanupStalePartFiles(vaultDir)
        assertEquals(2, removed)
        assertFalse(partVideo.exists())
        assertFalse(partThumb.exists())
        assertTrue(completeVideo.exists())
    }

    @Test
    fun `adversarial tampering is rejected by GCM key wrap while CTR body lacks authentication`() {
        val keyGen = KeyGenerator.getInstance("AES").apply { init(256) }
        val masterKey = keyGen.generateKey()
        val random = SecureRandom()
        val dekAndIv = ByteArray(48).also { random.nextBytes(it) }

        val wrapCipher = Cipher.getInstance("AES/GCM/NoPadding")
        wrapCipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val gcmIv = wrapCipher.iv
        val wrapped = wrapCipher.doFinal(dekAndIv)

        // Flip a bit in the GCM-wrapped key blob -> must fail authentication
        val tamperedWrapped = wrapped.clone().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        var tagRejected = false
        try {
            val unwrap = Cipher.getInstance("AES/GCM/NoPadding")
            unwrap.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, gcmIv))
            unwrap.doFinal(tamperedWrapped)
        } catch (_: AEADBadTagException) {
            tagRejected = true
        }
        assertTrue("Expected AEADBadTagException on tampered wrapped key", tagRejected)

        // Flip a bit in raw AES-CTR ciphertext -> produces silently flipped plaintext byte
        val dek = dekAndIv.copyOfRange(0, 32)
        val ctrIv = dekAndIv.copyOfRange(32, 48)
        val plaintext = "secret-video-bytes-payload-12345".toByteArray()
        val ctr = Cipher.getInstance("AES/CTR/NoPadding")
        ctr.init(Cipher.ENCRYPT_MODE, SecretKeySpec(dek, "AES"), IvParameterSpec(ctrIv))
        val ciphertext = ctr.doFinal(plaintext)
        ciphertext[5] = (ciphertext[5].toInt() xor 0x04).toByte()

        val file = tempFolder.newFile("tampered_ctr.nexa").apply { writeBytes(ciphertext) }
        CtrStreamReader(file, 0L, plaintext.size.toLong(), dek, ctrIv).use { reader ->
            val out = ByteArray(plaintext.size)
            reader.readAt(0L, out, 0, out.size)
            assertEquals(plaintext[5].toInt() xor 0x04, out[5].toInt())
        }
    }

    private fun writeNxc2File(
        name: String,
        gcmIvLen: Int,
        wrappedLen: Int,
        body: ByteArray
    ): File {
        val file = tempFolder.newFile(name)
        DataOutputStream(FileOutputStream(file)).use { dos ->
            dos.write(byteArrayOf('N'.code.toByte(), 'X'.code.toByte(), 'C'.code.toByte(), '2'.code.toByte()))
            dos.writeByte(2)
            dos.writeByte(gcmIvLen)
            dos.write(ByteArray(gcmIvLen) { 0x0A })
            dos.writeShort(wrappedLen)
            dos.write(ByteArray(wrappedLen) { 0x0B })
            dos.writeLong(body.size.toLong())
            dos.write(body)
        }
        return file
    }
}
