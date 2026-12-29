package com.example.data.vault

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.LruCache
import android.util.Size
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.VaultVideoEntity
import com.example.data.preferences.PlayerPreferencesRepository
import com.example.utils.VideoThumbCache
import kotlinx.coroutines.CancellationException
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
import java.io.RandomAccessFile
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed class VaultAuthResult {
    data object Success : VaultAuthResult()
    data class LockedOut(val remainingSeconds: Int) : VaultAuthResult()
    data class InvalidPin(val attemptsRemaining: Int) : VaultAuthResult()
    data object KeystoreError : VaultAuthResult()
}

sealed class DeleteOriginalResult {
    data object Deleted : DeleteOriginalResult()
    data class PendingPermission(val intentSender: IntentSender) : DeleteOriginalResult()
    data object Unavailable : DeleteOriginalResult()
}

data class BatchDeleteOutcome(
    val deletedUris: Set<String> = emptySet(),
    val failedUris: Set<String> = emptySet(),
    val pendingPermission: IntentSender? = null
)

data class VaultRestoreResult(
    val success: Boolean,
    val displayPath: String = "",
    val restoredUri: String = "",
    val mimeType: String = "video/mp4"
)

private data class Nxc2Header(
    val gcmIv: ByteArray,
    val wrappedDekAndIv: ByteArray,
    val plaintextSize: Long,
    val dataOffset: Long
)

/**
 * Upgraded Vault security & streaming engine:
 * - NXC2 single-pass AES/CTR/NoPadding container in filesDir/vault/v_<uuid>.nexa (+ .nomedia)
 * - Hardware-backed 256-bit AES-GCM master key in AndroidKeyStore (NexaPlayVaultAESGCMv2)
 * - Keeps full read compatibility with legacy KNXV1 files so existing Vault videos remain playable
 * - PBKDF2-HMAC-SHA256 (100,000 iterations), 16-byte random salt, constant-time compare
 * - Dual monotonic + wall-clock lockout (5 attempts -> 1h escalating lockout)
 * - Mandatory Recovery Key (separately salted & hashed)
 * - Zero-disk-decryption seekable streaming via StorageManager.openProxyFileDescriptor (API 26+)
 */
class PrivateVaultManager(
    private val context: Context,
    private val preferences: PlayerPreferencesRepository
) {
    private val secureRandom = SecureRandom()
    private val vaultDir: File by lazy {
        File(context.filesDir, "vault").apply {
            mkdirs()
            runCatching {
                val nomedia = File(this, ".nomedia")
                if (!nomedia.exists()) nomedia.createNewFile()
            }
        }
    }
    private val tempPlayDir: File by lazy { File(context.cacheDir, "vault_play").apply { mkdirs() } }
    private val restoredDir: File by lazy { File(context.filesDir, "restored").apply { mkdirs() } }

    @Volatile
    private var unlocked: Boolean = false

    @Volatile
    private var decoyMode: Boolean = false

    @Volatile
    private var legacyDataKey: SecretKeySpec? = null

    private val activeItemsMap = ConcurrentHashMap<String, VaultVideoEntity>()

    private val proxyThread: HandlerThread by lazy {
        HandlerThread("NexaVaultProxy").apply { start() }
    }
    private val proxyHandler: Handler by lazy { Handler(proxyThread.looper) }

    private val thumbCache = object : LruCache<String, Bitmap>(MAX_THUMB_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    init {
        wipeTempPlaybackCache()
        VaultContentProvider.registerOpener { itemId ->
            if (!unlocked) return@registerOpener null
            val item = activeItemsMap[itemId] ?: return@registerOpener null
            openSeekableVaultFdBlocking(item)
        }
        VaultContentProvider.registerMimeResolver { itemId ->
            if (!unlocked) return@registerMimeResolver null
            val item = activeItemsMap[itemId] ?: return@registerMimeResolver null
            resolveMimeTypeForTitle(item.title)
        }
    }

    fun syncVaultItemsIndex(items: List<VaultVideoEntity>) {
        val ids = items.map { it.id }.toSet()
        activeItemsMap.keys.retainAll(ids)
        items.forEach { activeItemsMap[it.id] = it }
    }

    fun isUnlocked(): Boolean = unlocked

    fun isDecoyMode(): Boolean = decoyMode

    fun lockVault() {
        unlocked = false
        decoyMode = false
        legacyDataKey = null
        activeItemsMap.clear()
        thumbCache.evictAll()
        wipeTempPlaybackCache()
    }

    private val moveJournal: VaultMoveJournal by lazy { VaultMoveJournal(vaultDir) }

    fun getVaultMoveJournal(): VaultMoveJournal = moveJournal

    fun wipeTempPlaybackCache() {
        runCatching {
            tempPlayDir.listFiles()?.forEach { it.deleteRecursively() }
        }
    }

    fun cleanupStaleTempFiles() {
        VaultMoveJournal.cleanupStalePartFiles(vaultDir)
        wipeTempPlaybackCache()
    }

    fun isVaultFileValid(filePath: String): Boolean {
        if (filePath.isBlank()) return false
        val file = File(filePath)
        if (!isInsideVaultDir(file)) return false
        return isValidNxc2Container(file)
    }

    fun findOrphanedVaultVideoFiles(knownIds: Set<String>): List<Pair<String, File>> {
        val files = vaultDir.listFiles() ?: return emptyList()
        val result = mutableListOf<Pair<String, File>>()
        for (file in files) {
            if (!file.isFile) continue
            val name = file.name
            if (name.startsWith("v_") && name.endsWith(".nexa")) {
                val id = name.removePrefix("v_").removeSuffix(".nexa")
                if (id.isNotBlank() && id !in knownIds) {
                    result.add(id to file)
                }
            }
        }
        return result
    }

    fun findThumbPathIfExists(id: String): String {
        val th = safeChild(vaultDir, "t_${id}.nexa") ?: return ""
        return if (th.exists() && th.length() > 0L) th.absolutePath else ""
    }

    fun removeOrphanVaultFilesById(id: String) {
        activeItemsMap.remove(id)
        thumbCache.remove(id)
        safeChild(vaultDir, "v_${id}.nexa")?.let { if (it.exists()) runCatching { it.delete() } }
        safeChild(vaultDir, "v_${id}.nexa.part")?.let { if (it.exists()) runCatching { it.delete() } }
        safeChild(vaultDir, "t_${id}.nexa")?.let { if (it.exists()) runCatching { it.delete() } }
        safeChild(vaultDir, "t_${id}.nexa.part")?.let { if (it.exists()) runCatching { it.delete() } }
        safeChild(tempPlayDir, "${id}.mp4")?.let { if (it.exists()) runCatching { it.delete() } }
    }

    fun originalUriStillExists(uriString: String): Boolean {
        if (uriString.isBlank()) return false
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        return when (uri.scheme?.lowercase(Locale.US)) {
            "file" -> {
                val path = uri.path ?: return false
                File(path).exists()
            }
            "content" -> {
                if (uri.authority == MediaStore.AUTHORITY) {
                    uriStillExistsInMediaStore(uri)
                } else {
                    runCatching {
                        val doc = DocumentFile.fromSingleUri(context, uri)
                        if (doc != null) doc.exists()
                        else context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                    }.getOrDefault(false)
                }
            }
            else -> false
        }
    }

    suspend fun getRemainingLockoutMs(): Long = withContext(Dispatchers.IO) {
        val state = preferences.getVaultLockoutState()
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val wallRem = if (state.lockoutUntilWallMs > nowWall) state.lockoutUntilWallMs - nowWall else 0L
        val elapsedRem = if (state.lockoutUntilElapsedMs > nowElapsed) state.lockoutUntilElapsedMs - nowElapsed else 0L
        maxOf(wallRem, elapsedRem)
    }

    suspend fun setupPinAndUnlock(pin: String, recoverySecret: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            if (!isValidPinFormat(pin)) return@withContext false
            if (recoverySecret != null && recoverySecret.trim().length < MIN_RECOVERY_LENGTH) {
                return@withContext false
            }
            val masterV2 = runCatching { getOrCreateMasterKey(MASTER_KEY_ALIAS_V2) }.getOrNull()
                ?: return@withContext false
            val _ignoreCheck = masterV2.algorithm // ensure key initialized

            val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
            val hash = hashSecret(pin, salt, PBKDF2_ITERATIONS)
            preferences.saveVaultPinHash(
                hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
                saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                iterations = PBKDF2_ITERATIONS
            )
            if (!recoverySecret.isNullOrBlank()) {
                saveRecoverySecretInternal(recoverySecret.trim())
            }
            preferences.saveVaultLockoutState(attempts = 0, lockoutUntilWallMs = 0L, lockoutUntilElapsedMs = 0L)
            legacyDataKey = runCatching { loadExistingLegacyDataKey() }.getOrNull()
            decoyMode = false
            unlocked = true
            true
        }

    suspend fun setRecoverySecret(secret: String): Boolean = withContext(Dispatchers.IO) {
        val clean = secret.trim()
        if (clean.length < MIN_RECOVERY_LENGTH) return@withContext false
        saveRecoverySecretInternal(clean)
        true
    }

    private suspend fun saveRecoverySecretInternal(cleanSecret: String) {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hash = hashSecret(cleanSecret, salt, PBKDF2_ITERATIONS)
        preferences.saveVaultRecoveryHash(
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            iterations = PBKDF2_ITERATIONS
        )
    }

    suspend fun verifyRecoverySecret(secret: String): Boolean =
        verifyRecoverySecretDetailed(secret) is VaultAuthResult.Success

    suspend fun verifyRecoverySecretDetailed(secret: String): VaultAuthResult = withContext(Dispatchers.IO) {
        val remainingMs = getRemainingLockoutMs()
        if (remainingMs > 0L) {
            val remaining = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            return@withContext VaultAuthResult.LockedOut(remaining)
        }
        val state = preferences.getVaultLockoutState()
        val clean = secret.trim()
        val (hashB64, saltB64) = preferences.getVaultRecoveryCredentials()
        if (hashB64.isBlank() || saltB64.isBlank()) {
            return@withContext VaultAuthResult.KeystoreError
        }
        val storedIterations = preferences.getVaultRecoveryIterations().coerceIn(10_000, 300_000)
        val matched = if (clean.length < MIN_RECOVERY_LENGTH) {
            false
        } else {
            runCatching {
                val salt = Base64.decode(saltB64, Base64.NO_WRAP)
                val expected = Base64.decode(hashB64, Base64.NO_WRAP)
                val actual = hashSecret(clean, salt, storedIterations)
                MessageDigest.isEqual(expected, actual)
            }.getOrDefault(false)
        }
        if (!matched) {
            val nextRecoveryAttempts = state.recoveryFailedAttempts + 1
            return@withContext if (nextRecoveryAttempts >= MAX_PIN_ATTEMPTS) {
                val nextLevel = (state.lockoutLevel + 1).coerceAtLeast(1)
                val durationMs = nextLevel * LOCKOUT_DURATION_MS
                val nowWall = System.currentTimeMillis()
                val nowElapsed = SystemClock.elapsedRealtime()
                preferences.saveVaultLockoutState(
                    attempts = 0,
                    lockoutUntilWallMs = nowWall + durationMs,
                    lockoutUntilElapsedMs = nowElapsed + durationMs,
                    recoveryAttempts = 0,
                    lockoutLevel = nextLevel
                )
                VaultAuthResult.LockedOut((durationMs / 1000L).toInt())
            } else {
                preferences.saveVaultLockoutState(
                    attempts = state.failedAttempts,
                    lockoutUntilWallMs = 0L,
                    lockoutUntilElapsedMs = 0L,
                    recoveryAttempts = nextRecoveryAttempts,
                    lockoutLevel = state.lockoutLevel
                )
                VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS - nextRecoveryAttempts)
            }
        }
        if (storedIterations != PBKDF2_ITERATIONS) {
            saveRecoverySecretInternal(clean)
        }
        VaultAuthResult.Success
    }

    suspend fun unlockWithBiometric(): Boolean = withContext(Dispatchers.IO) {
        if (getRemainingLockoutMs() > 0L) return@withContext false
        val masterV2 = runCatching { getOrCreateMasterKey(MASTER_KEY_ALIAS_V2) }.getOrNull()
            ?: return@withContext false
        val _ignoreCheck = masterV2.algorithm
        preferences.saveVaultLockoutState(
            attempts = 0,
            lockoutUntilWallMs = 0L,
            lockoutUntilElapsedMs = 0L,
            recoveryAttempts = 0
        )
        legacyDataKey = runCatching { loadExistingLegacyDataKey() }.getOrNull()
        decoyMode = false
        unlocked = true
        true
    }

    suspend fun resetPinWithRecovery(recoverySecret: String, newPin: String): Boolean =
        resetPinWithRecoveryDetailed(recoverySecret, newPin) is VaultAuthResult.Success

    suspend fun resetPinWithRecoveryDetailed(
        recoverySecret: String,
        newPin: String
    ): VaultAuthResult = withContext(Dispatchers.IO) {
        val remainingMs = getRemainingLockoutMs()
        if (remainingMs > 0L) {
            val remaining = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            return@withContext VaultAuthResult.LockedOut(remaining)
        }
        val check = verifyRecoverySecretDetailed(recoverySecret)
        if (check !is VaultAuthResult.Success) return@withContext check
        if (!isValidPinFormat(newPin)) return@withContext VaultAuthResult.KeystoreError
        if (applyNewPinAndUnlock(newPin)) VaultAuthResult.Success else VaultAuthResult.KeystoreError
    }

    suspend fun resetPinWithBiometric(newPin: String): Boolean = withContext(Dispatchers.IO) {
        if (getRemainingLockoutMs() > 0L) return@withContext false
        if (!preferences.getVaultBiometricEnabled()) return@withContext false
        if (!isValidPinFormat(newPin)) return@withContext false
        if (matchesDecoyPinInternal(newPin)) return@withContext false
        val masterV2 = runCatching { getOrCreateMasterKey(MASTER_KEY_ALIAS_V2) }.getOrNull()
            ?: return@withContext false
        val _ignoreCheck = masterV2.algorithm
        applyNewPinAndUnlock(newPin)
    }

    suspend fun getRemainingAppLockLockoutMs(): Long = withContext(Dispatchers.IO) {
        val state = preferences.getAppLockLockoutState()
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val wallRem = if (state.lockoutUntilWallMs > nowWall) state.lockoutUntilWallMs - nowWall else 0L
        val elapsedRem = if (state.lockoutUntilElapsedMs > nowElapsed) state.lockoutUntilElapsedMs - nowElapsed else 0L
        maxOf(wallRem, elapsedRem)
    }

    suspend fun setAppLockPin(pin: String): Boolean = withContext(Dispatchers.IO) {
        if (!isValidPinFormat(pin)) return@withContext false
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hash = hashSecret(pin, salt, PBKDF2_ITERATIONS)
        preferences.saveAppLockPinHash(
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            iterations = PBKDF2_ITERATIONS
        )
        preferences.saveAppLockLockoutState(attempts = 0, lockoutUntilWallMs = 0L, lockoutUntilElapsedMs = 0L)
        true
    }

    suspend fun verifyAppLockPin(pin: String): VaultAuthResult = withContext(Dispatchers.IO) {
        val remainingMs = getRemainingAppLockLockoutMs()
        if (remainingMs > 0L) {
            val remaining = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            return@withContext VaultAuthResult.LockedOut(remaining)
        }
        val (appHashB64, appSaltB64) = preferences.getAppLockCredentials()
        // If a dedicated App Lock PIN isn't set yet, allow the Vault PIN as a fallback
        val usingVaultFallback = appHashB64.isBlank() || appSaltB64.isBlank()
        val storedHashB64: String
        val storedSaltB64: String
        val iterations: Int
        if (!usingVaultFallback) {
            storedHashB64 = appHashB64
            storedSaltB64 = appSaltB64
            iterations = preferences.getAppLockPinIterations().coerceIn(10_000, 300_000)
        } else {
            val (vaultHash, vaultSalt, _) = preferences.getVaultCredentials()
            if (vaultHash.isBlank() || vaultSalt.isBlank()) {
                return@withContext VaultAuthResult.KeystoreError
            }
            storedHashB64 = vaultHash
            storedSaltB64 = vaultSalt
            iterations = preferences.getVaultPinIterations().coerceIn(10_000, 300_000)
        }

        val state = preferences.getAppLockLockoutState()
        val valid = runCatching {
            val salt = Base64.decode(storedSaltB64, Base64.NO_WRAP)
            val expected = Base64.decode(storedHashB64, Base64.NO_WRAP)
            val actual = hashSecret(pin, salt, iterations)
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)

        if (!valid) {
            val nextAttempts = state.failedAttempts + 1
            return@withContext if (nextAttempts >= MAX_PIN_ATTEMPTS) {
                val nextLevel = (state.lockoutLevel + 1).coerceAtLeast(1)
                val durationMs = nextLevel * LOCKOUT_DURATION_MS
                val nowWall = System.currentTimeMillis()
                val nowElapsed = SystemClock.elapsedRealtime()
                preferences.saveAppLockLockoutState(
                    attempts = 0,
                    lockoutUntilWallMs = nowWall + durationMs,
                    lockoutUntilElapsedMs = nowElapsed + durationMs,
                    lockoutLevel = nextLevel
                )
                VaultAuthResult.LockedOut((durationMs / 1000L).toInt())
            } else {
                preferences.saveAppLockLockoutState(
                    attempts = nextAttempts,
                    lockoutUntilWallMs = 0L,
                    lockoutUntilElapsedMs = 0L,
                    lockoutLevel = state.lockoutLevel
                )
                VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS - nextAttempts)
            }
        }
        preferences.saveAppLockLockoutState(attempts = 0, lockoutUntilWallMs = 0L, lockoutUntilElapsedMs = 0L, lockoutLevel = 0)
        VaultAuthResult.Success
    }

    private suspend fun applyNewPinAndUnlock(newPin: String): Boolean {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hash = hashSecret(newPin, salt, PBKDF2_ITERATIONS)
        preferences.saveVaultPinHash(
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            iterations = PBKDF2_ITERATIONS
        )
        preferences.saveVaultLockoutState(
            attempts = 0,
            lockoutUntilWallMs = 0L,
            lockoutUntilElapsedMs = 0L,
            recoveryAttempts = 0
        )
        legacyDataKey = runCatching { loadExistingLegacyDataKey() }.getOrNull()
        decoyMode = false
        unlocked = true
        return true
    }

    suspend fun verifyPinAndUnlock(pin: String): VaultAuthResult =
        verifyPinAndUnlockInternal(pin, allowDecoy = true)

    private suspend fun verifyPinAndUnlockInternal(
        pin: String,
        allowDecoy: Boolean
    ): VaultAuthResult = withContext(Dispatchers.IO) {
        val remainingMs = getRemainingLockoutMs()
        if (remainingMs > 0L) {
            val remaining = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            return@withContext VaultAuthResult.LockedOut(remaining)
        }

        val state = preferences.getVaultLockoutState()
        val (storedHashB64, storedSaltB64, _) = preferences.getVaultCredentials()
        if (storedHashB64.isBlank() || storedSaltB64.isBlank()) {
            return@withContext VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS)
        }
        val storedIterations = preferences.getVaultPinIterations().coerceIn(10_000, 300_000)
        val validReal = runCatching {
            val salt = Base64.decode(storedSaltB64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(storedHashB64, Base64.NO_WRAP)
            val actualHash = hashSecret(pin, salt, storedIterations)
            MessageDigest.isEqual(expectedHash, actualHash)
        }.getOrElse {
            return@withContext VaultAuthResult.KeystoreError
        }
        if (!validReal) {
            if (allowDecoy && matchesDecoyPinInternal(pin)) {
                preferences.saveVaultLockoutState(attempts = 0, lockoutUntilWallMs = 0L, lockoutUntilElapsedMs = 0L)
                legacyDataKey = null
                decoyMode = true
                unlocked = true
                return@withContext VaultAuthResult.Success
            }
            val nextAttempts = state.failedAttempts + 1
            return@withContext if (nextAttempts >= MAX_PIN_ATTEMPTS) {
                val nextLevel = (state.lockoutLevel + 1).coerceAtLeast(1)
                val durationMs = nextLevel * LOCKOUT_DURATION_MS
                val nowWall = System.currentTimeMillis()
                val nowElapsed = SystemClock.elapsedRealtime()
                preferences.saveVaultLockoutState(
                    attempts = 0,
                    lockoutUntilWallMs = nowWall + durationMs,
                    lockoutUntilElapsedMs = nowElapsed + durationMs,
                    recoveryAttempts = 0,
                    lockoutLevel = nextLevel
                )
                VaultAuthResult.LockedOut((durationMs / 1000L).toInt())
            } else {
                preferences.saveVaultLockoutState(
                    attempts = nextAttempts,
                    lockoutUntilWallMs = 0L,
                    lockoutUntilElapsedMs = 0L,
                    recoveryAttempts = state.recoveryFailedAttempts,
                    lockoutLevel = state.lockoutLevel
                )
                VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS - nextAttempts)
            }
        }

        // Auto-upgrade legacy iteration count seamlessly
        if (storedIterations != PBKDF2_ITERATIONS) {
            val newSalt = ByteArray(16).also { secureRandom.nextBytes(it) }
            val newHash = hashSecret(pin, newSalt, PBKDF2_ITERATIONS)
            preferences.saveVaultPinHash(
                hashBase64 = Base64.encodeToString(newHash, Base64.NO_WRAP),
                saltBase64 = Base64.encodeToString(newSalt, Base64.NO_WRAP),
                iterations = PBKDF2_ITERATIONS
            )
        }

        preferences.saveVaultLockoutState(attempts = 0, lockoutUntilWallMs = 0L, lockoutUntilElapsedMs = 0L)
        val masterV2 = runCatching { getOrCreateMasterKey(MASTER_KEY_ALIAS_V2) }.getOrNull()
            ?: return@withContext VaultAuthResult.KeystoreError
        val _ignoreCheck = masterV2.algorithm
        legacyDataKey = runCatching { loadExistingLegacyDataKey() }.getOrNull()
        decoyMode = false
        unlocked = true
        VaultAuthResult.Success
    }

    private suspend fun matchesDecoyPinInternal(pin: String): Boolean {
        if (!isValidPinFormat(pin)) return false
        val (decoyHashB64, decoySaltB64) = preferences.getVaultDecoyCredentials()
        if (decoyHashB64.isBlank() || decoySaltB64.isBlank()) return false
        val decoyIterations = preferences.getVaultDecoyPinIterations().coerceIn(10_000, 300_000)
        return runCatching {
            val salt = Base64.decode(decoySaltB64, Base64.NO_WRAP)
            val expected = Base64.decode(decoyHashB64, Base64.NO_WRAP)
            val actual = hashSecret(pin, salt, decoyIterations)
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }

    suspend fun matchesDecoyPin(pin: String): Boolean = withContext(Dispatchers.IO) {
        matchesDecoyPinInternal(pin)
    }

    suspend fun setDecoyPin(currentRealPin: String, decoyPin: String): VaultAuthResult = withContext(Dispatchers.IO) {
        if (!isValidPinFormat(decoyPin)) return@withContext VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS)
        val authResult = verifyPinAndUnlockInternal(currentRealPin, allowDecoy = false)
        if (authResult !is VaultAuthResult.Success) return@withContext authResult
        if (decoyPin == currentRealPin) return@withContext VaultAuthResult.KeystoreError
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hash = hashSecret(decoyPin, salt, PBKDF2_ITERATIONS)
        preferences.saveVaultDecoyPinHash(
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            iterations = PBKDF2_ITERATIONS
        )
        VaultAuthResult.Success
    }

    suspend fun removeDecoyPin(currentRealPin: String): VaultAuthResult = withContext(Dispatchers.IO) {
        val authResult = verifyPinAndUnlockInternal(currentRealPin, allowDecoy = false)
        if (authResult !is VaultAuthResult.Success) return@withContext authResult
        preferences.clearVaultDecoyPin()
        VaultAuthResult.Success
    }

    suspend fun verifyPinOnly(pin: String): VaultAuthResult = withContext(Dispatchers.IO) {
        val remainingMs = getRemainingLockoutMs()
        if (remainingMs > 0L) {
            val remaining = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            return@withContext VaultAuthResult.LockedOut(remaining)
        }

        val state = preferences.getVaultLockoutState()
        val (storedHashB64, storedSaltB64, _) = preferences.getVaultCredentials()
        if (storedHashB64.isBlank() || storedSaltB64.isBlank()) {
            return@withContext VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS)
        }
        val storedIterations = preferences.getVaultPinIterations().coerceIn(10_000, 300_000)
        val valid = runCatching {
            val salt = Base64.decode(storedSaltB64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(storedHashB64, Base64.NO_WRAP)
            val actualHash = hashSecret(pin, salt, storedIterations)
            MessageDigest.isEqual(expectedHash, actualHash)
        }.getOrElse {
            return@withContext VaultAuthResult.KeystoreError
        }
        if (!valid) {
            val nextAttempts = state.failedAttempts + 1
            return@withContext if (nextAttempts >= MAX_PIN_ATTEMPTS) {
                val nextLevel = (state.lockoutLevel + 1).coerceAtLeast(1)
                val durationMs = nextLevel * LOCKOUT_DURATION_MS
                val nowWall = System.currentTimeMillis()
                val nowElapsed = SystemClock.elapsedRealtime()
                preferences.saveVaultLockoutState(
                    attempts = 0,
                    lockoutUntilWallMs = nowWall + durationMs,
                    lockoutUntilElapsedMs = nowElapsed + durationMs,
                    recoveryAttempts = 0,
                    lockoutLevel = nextLevel
                )
                VaultAuthResult.LockedOut((durationMs / 1000L).toInt())
            } else {
                preferences.saveVaultLockoutState(
                    attempts = nextAttempts,
                    lockoutUntilWallMs = 0L,
                    lockoutUntilElapsedMs = 0L,
                    recoveryAttempts = state.recoveryFailedAttempts,
                    lockoutLevel = state.lockoutLevel
                )
                VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS - nextAttempts)
            }
        }

        preferences.saveVaultLockoutState(attempts = 0, lockoutUntilWallMs = 0L, lockoutUntilElapsedMs = 0L, lockoutLevel = 0)
        VaultAuthResult.Success
    }

    suspend fun changePin(currentPin: String, newPin: String): VaultAuthResult = withContext(Dispatchers.IO) {
        if (!isValidPinFormat(newPin)) return@withContext VaultAuthResult.InvalidPin(MAX_PIN_ATTEMPTS)
        val authResult = verifyPinAndUnlockInternal(currentPin, allowDecoy = false)
        if (authResult !is VaultAuthResult.Success) return@withContext authResult
        if (matchesDecoyPinInternal(newPin)) return@withContext VaultAuthResult.KeystoreError
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val hash = hashSecret(newPin, salt, PBKDF2_ITERATIONS)
        preferences.saveVaultPinHash(
            hashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            iterations = PBKDF2_ITERATIONS
        )
        VaultAuthResult.Success
    }

    fun hasEnoughStorageForVault(requiredBytes: Long): Boolean {
        if (requiredBytes <= 0L) return true
        val usable = runCatching { vaultDir.usableSpace }.getOrDefault(Long.MAX_VALUE)
        return usable >= (requiredBytes + 4_194_304L)
    }

    suspend fun encryptVideoIntoVault(
        sourceUri: Uri,
        title: String,
        durationMs: Long,
        sizeBytes: Long,
        width: Int,
        height: Int,
        allowWhenLocked: Boolean = false
    ): VaultVideoEntity? = withContext(Dispatchers.IO) {
        if (!unlocked && !allowWhenLocked) return@withContext null
        if (sizeBytes > 0L && !hasEnoughStorageForVault(sizeBytes)) return@withContext null
        val masterKey = getOrCreateMasterKey(MASTER_KEY_ALIAS_V2) ?: return@withContext null
        val itemId = UUID.randomUUID().toString()
        val encVideoFile = safeChild(vaultDir, "v_${itemId}.nexa") ?: return@withContext null
        val encVideoPart = safeChild(vaultDir, "v_${itemId}.nexa.part") ?: return@withContext null
        val encThumbFile = safeChild(vaultDir, "t_${itemId}.nexa") ?: return@withContext null
        val encThumbPart = safeChild(vaultDir, "t_${itemId}.nexa.part") ?: return@withContext null

        var detectedDur = durationMs
        var detectedW = width
        var detectedH = height
        var thumbBytes: ByteArray? = null

        val extracted = extractVideoThumbnailAndMeta(sourceUri, detectedDur, detectedW, detectedH)
        detectedDur = extracted.durationMs
        detectedW = extracted.width
        detectedH = extracted.height
        val rawBmp = extracted.bitmap
        val softBmp = toSoftwareBitmap(rawBmp)
        if (rawBmp != null && softBmp !== rawBmp) {
            runCatching { rawBmp.recycle() }
        }
        if (softBmp != null) {
            val frame = downscaleBitmapIfNeeded(softBmp, 320)
            if (frame !== softBmp) runCatching { softBmp.recycle() }
            val baos = ByteArrayOutputStream()
            val compressed = runCatching {
                frame.compress(Bitmap.CompressFormat.JPEG, 84, baos)
            }.getOrDefault(false)
            val bytes = baos.toByteArray()
            if (compressed && bytes.size > 64) {
                thumbBytes = bytes
                if (unlocked) {
                    thumbCache.put(itemId, frame)
                } else {
                    runCatching { frame.recycle() }
                }
            } else {
                runCatching { frame.recycle() }
            }
        }

        val inputStream = runCatching {
            if (sourceUri.scheme == "file") {
                val path = sourceUri.path ?: return@runCatching null
                FileInputStream(File(path))
            } else {
                context.contentResolver.openInputStream(sourceUri)
            }
        }.getOrNull() ?: return@withContext null

        val dekAndIv = ByteArray(48).also { secureRandom.nextBytes(it) }
        val dek = dekAndIv.copyOfRange(0, 32)
        val ctrIv = dekAndIv.copyOfRange(32, 48)
        var plaintextWritten = 0L

        val success = try {
            runCatching {
                val wrapCipher = Cipher.getInstance(AES_GCM)
                wrapCipher.init(Cipher.ENCRYPT_MODE, masterKey)
                val gcmIv = wrapCipher.iv
                val wrapped = wrapCipher.doFinal(dekAndIv)

                val ctrCipher = Cipher.getInstance(AES_CTR)
                ctrCipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(dek, "AES"), IvParameterSpec(ctrIv))

                val headerOffset: Long
                val fos = FileOutputStream(encVideoPart)
                DataOutputStream(BufferedOutputStream(fos, STREAM_BUFFER_SIZE)).use { dos ->
                    dos.write(NXC2_MAGIC)
                    dos.writeByte(NXC2_VERSION)
                    dos.writeByte(gcmIv.size)
                    dos.write(gcmIv)
                    dos.writeShort(wrapped.size)
                    dos.write(wrapped)
                    dos.writeLong(0L) // placeholder for plaintextSize
                    dos.flush()
                    headerOffset = dos.size().toLong()

                    BufferedInputStream(inputStream, STREAM_BUFFER_SIZE).use { bis ->
                        val buffer = ByteArray(STREAM_BUFFER_SIZE)
                        while (true) {
                            val read = bis.read(buffer)
                            if (read <= 0) break
                            val enc = ctrCipher.update(buffer, 0, read)
                            if (enc != null && enc.isNotEmpty()) {
                                dos.write(enc)
                            }
                            plaintextWritten += read.toLong()
                        }
                        val tail = ctrCipher.doFinal()
                        if (tail != null && tail.isNotEmpty()) {
                            dos.write(tail)
                        }
                    }
                    dos.flush()
                    fos.fd.sync()
                }
                // Patch exact plaintextSize into header and fsync before atomic rename
                RandomAccessFile(encVideoPart, "rw").use { raf ->
                    raf.seek(headerOffset - 8L)
                    raf.writeLong(plaintextWritten)
                    raf.fd.sync()
                }
                if (encVideoFile.exists()) encVideoFile.delete()
                if (!encVideoPart.renameTo(encVideoFile)) {
                    throw IllegalStateException("Failed to finalize encrypted vault container")
                }
                if (!isValidNxc2Container(encVideoFile)) {
                    throw IllegalStateException("Finalized vault container failed integrity check")
                }
            }.isSuccess
        } finally {
            dekAndIv.fill(0)
            dek.fill(0)
            ctrIv.fill(0)
        }

        if (!success) {
            encVideoPart.delete()
            encVideoFile.delete()
            thumbCache.remove(itemId)
            return@withContext null
        }

        val localThumb = thumbBytes
        if (localThumb != null) {
            runCatching {
                val encThumb = encryptSmallBlob(masterKey, localThumb)
                FileOutputStream(encThumbPart).use { fos ->
                    fos.write(encThumb)
                    fos.flush()
                    fos.fd.sync()
                }
                if (encThumbFile.exists()) encThumbFile.delete()
                if (!encThumbPart.renameTo(encThumbFile)) {
                    encThumbPart.delete()
                }
            }.onFailure {
                encThumbPart.delete()
            }
        }

        // Remove any previously cached plaintext preview image for the locked source video
        VideoThumbCache.removeCached(context, sourceUri)

        val actualSize = if (plaintextWritten > 0L) plaintextWritten else if (sizeBytes > 0L) sizeBytes else encVideoFile.length()

        val entity = VaultVideoEntity(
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
        activeItemsMap[entity.id] = entity
        entity
    }

    suspend fun deleteOriginalAfterVaultMove(sourceUri: Uri): DeleteOriginalResult = withContext(Dispatchers.IO) {
        when (sourceUri.scheme?.lowercase()) {
            "file" -> {
                val path = sourceUri.path ?: return@withContext DeleteOriginalResult.Unavailable
                val file = File(path)
                val deleted = runCatching { file.exists() && file.delete() }.getOrDefault(false)
                if (deleted) {
                    runCatching { MediaScannerConnection.scanFile(context, arrayOf(path), null, null) }
                    DeleteOriginalResult.Deleted
                } else {
                    DeleteOriginalResult.Unavailable
                }
            }
            "content" -> {
                // Attempt SAF document deletion first
                val safDeleted = runCatching {
                    val doc = DocumentFile.fromSingleUri(context, sourceUri)
                    doc != null && doc.exists() && doc.delete()
                }.getOrDefault(false)
                if (safDeleted) return@withContext DeleteOriginalResult.Deleted

                // Attempt MediaStore delete
                try {
                    val rows = context.contentResolver.delete(sourceUri, null, null)
                    if (rows > 0) return@withContext DeleteOriginalResult.Deleted
                } catch (secEx: SecurityException) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val sender = runCatching {
                            MediaStore.createDeleteRequest(context.contentResolver, listOf(sourceUri)).intentSender
                        }.getOrNull()
                        if (sender != null) {
                            return@withContext DeleteOriginalResult.PendingPermission(sender)
                        }
                    } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && secEx is RecoverableSecurityException) {
                        return@withContext DeleteOriginalResult.PendingPermission(
                            secEx.userAction.actionIntent.intentSender
                        )
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Fall through to unavailable
                }

                // On API 30+, some MediaStore URIs silently return 0 rows instead of throwing
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    sourceUri.authority == MediaStore.AUTHORITY
                ) {
                    val sender = runCatching {
                        MediaStore.createDeleteRequest(context.contentResolver, listOf(sourceUri)).intentSender
                    }.getOrNull()
                    if (sender != null) {
                        return@withContext DeleteOriginalResult.PendingPermission(sender)
                    }
                }
                DeleteOriginalResult.Unavailable
            }
            else -> DeleteOriginalResult.Unavailable
        }
    }

    /**
     * Deletes multiple original media files atomically with respect to Scoped Storage prompts,
     * returning exact per-URI deletion outcomes so originals that could not be deleted are never hidden.
     */
    suspend fun deleteOriginalsBatchDetailed(sourceUris: List<Uri>): BatchDeleteOutcome =
        withContext(Dispatchers.IO) {
            if (sourceUris.isEmpty()) return@withContext BatchDeleteOutcome()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val mediaStoreUris = sourceUris.filter {
                    it.scheme?.lowercase() == "content" && it.authority == MediaStore.AUTHORITY
                }
                if (mediaStoreUris.isNotEmpty()) {
                    val sender = runCatching {
                        MediaStore.createDeleteRequest(context.contentResolver, mediaStoreUris).intentSender
                    }.getOrNull()
                    if (sender != null) {
                        return@withContext BatchDeleteOutcome(pendingPermission = sender)
                    }
                }
            }
            deleteLocalAndSafBatch(sourceUris)
        }

    /**
     * Finalizes deletion of original files after an approved MediaStore confirmation prompt.
     * MediaStore URIs (Android 11+) were already deleted by the OS when the user tapped Allow.
     */
    suspend fun finalizeOriginalsAfterPrompt(sourceUris: List<Uri>): BatchDeleteOutcome =
        withContext(Dispatchers.IO) {
            val deleted = LinkedHashSet<String>()
            val remaining = mutableListOf<Uri>()
            for (uri in sourceUris) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    uri.scheme?.lowercase() == "content" &&
                    uri.authority == MediaStore.AUTHORITY
                ) {
                    val stillExists = runCatching {
                        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                    }.getOrDefault(false)
                    if (!stillExists) {
                        deleted.add(uri.toString())
                    } else {
                        remaining.add(uri)
                    }
                } else {
                    remaining.add(uri)
                }
            }
            val localOutcome = deleteLocalAndSafBatch(remaining)
            BatchDeleteOutcome(
                deletedUris = deleted + localOutcome.deletedUris,
                failedUris = localOutcome.failedUris,
                pendingPermission = localOutcome.pendingPermission
            )
        }

    private fun deleteLocalAndSafBatch(sourceUris: List<Uri>): BatchDeleteOutcome {
        val deleted = LinkedHashSet<String>()
        val failed = LinkedHashSet<String>()
        for (uri in sourceUris) {
            val raw = uri.toString()
            when (uri.scheme?.lowercase()) {
                "file" -> {
                    val path = uri.path
                    if (path.isNullOrBlank()) {
                        failed.add(raw)
                    } else {
                        val file = File(path)
                        if (!file.exists() || runCatching { file.delete() }.getOrDefault(false)) {
                            runCatching { MediaScannerConnection.scanFile(context, arrayOf(path), null, null) }
                            deleted.add(raw)
                        } else {
                            failed.add(raw)
                        }
                    }
                }
                "content" -> {
                    val safDeleted = runCatching {
                        val doc = DocumentFile.fromSingleUri(context, uri)
                        doc != null && (!doc.exists() || doc.delete())
                    }.getOrDefault(false)
                    if (safDeleted) {
                        deleted.add(raw)
                    } else {
                        try {
                            val rows = context.contentResolver.delete(uri, null, null)
                            if (rows > 0) {
                                deleted.add(raw)
                            } else {
                                failed.add(raw)
                            }
                        } catch (secEx: SecurityException) {
                            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && secEx is RecoverableSecurityException) {
                                return BatchDeleteOutcome(
                                    deletedUris = deleted,
                                    failedUris = failed,
                                    pendingPermission = secEx.userAction.actionIntent.intentSender
                                )
                            }
                            failed.add(raw)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            failed.add(raw)
                        }
                    }
                }
                else -> failed.add(raw)
            }
        }
        return BatchDeleteOutcome(deletedUris = deleted, failedUris = failed)
    }

    suspend fun deleteOriginalsBatch(sourceUris: List<Uri>): DeleteOriginalResult {
        val res = deleteOriginalsBatchDetailed(sourceUris)
        return when {
            res.pendingPermission != null -> DeleteOriginalResult.PendingPermission(res.pendingPermission)
            res.failedUris.isNotEmpty() -> DeleteOriginalResult.Unavailable
            else -> DeleteOriginalResult.Deleted
        }
    }

    /**
     * Permanently deletes device video files with exact per-URI outcomes:
     * - API 30+: All Files Access deletes directly, otherwise launches one batched createDeleteRequest.
     * - API 29 (Android 10): Returns pendingPermission on each RecoverableSecurityException while
     *   preserving deletedUris so callers can prompt the user sequentially without losing batch state.
     */
    suspend fun deletePermanentRequestOrExecuteDetailed(sourceUris: List<Uri>): BatchDeleteOutcome =
        withContext(Dispatchers.IO) {
            val realUris = sourceUris.filter { uri ->
                val scheme = uri.scheme?.lowercase()
                scheme == "file" || scheme == "content"
            }
            if (realUris.isEmpty()) return@withContext BatchDeleteOutcome()

            val hasAllFilesAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                Environment.isExternalStorageManager()
            if (hasAllFilesAccess) {
                val directRes = finalizePermanentLocalDeletesDetailed(
                    sourceUris = realUris,
                    alreadyApprovedViaMediaStore = false
                )
                if (directRes.failedUris.isEmpty() && directRes.pendingPermission == null) {
                    return@withContext directRes
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val mediaStoreUris = realUris.filter { uri ->
                    uri.scheme?.lowercase() == "content" &&
                        uri.authority == MediaStore.AUTHORITY &&
                        uriStillExistsInMediaStore(uri)
                }
                if (mediaStoreUris.isNotEmpty()) {
                    val sender = runCatching {
                        MediaStore.createDeleteRequest(context.contentResolver, mediaStoreUris).intentSender
                    }.getOrNull()
                    if (sender != null) {
                        return@withContext BatchDeleteOutcome(pendingPermission = sender)
                    }
                }
            }
            finalizePermanentLocalDeletesDetailed(
                sourceUris = realUris,
                alreadyApprovedViaMediaStore = false
            )
        }

    suspend fun deletePermanentRequestOrExecute(sourceUris: List<Uri>): DeleteOriginalResult {
        val res = deletePermanentRequestOrExecuteDetailed(sourceUris)
        return when {
            res.pendingPermission != null -> DeleteOriginalResult.PendingPermission(res.pendingPermission)
            res.failedUris.isNotEmpty() -> DeleteOriginalResult.Unavailable
            else -> DeleteOriginalResult.Deleted
        }
    }

    suspend fun finalizePermanentLocalDeletes(
        sourceUris: List<Uri>,
        alreadyApprovedViaMediaStore: Boolean = true
    ): DeleteOriginalResult {
        val res = finalizePermanentLocalDeletesDetailed(sourceUris, alreadyApprovedViaMediaStore)
        return when {
            res.pendingPermission != null -> DeleteOriginalResult.PendingPermission(res.pendingPermission)
            res.failedUris.isNotEmpty() -> DeleteOriginalResult.Unavailable
            else -> DeleteOriginalResult.Deleted
        }
    }

    /**
     * Deletes file://, MediaStore, and SAF content:// URIs on disk and reports deleted/failed/pending URIs.
     */
    suspend fun finalizePermanentLocalDeletesDetailed(
        sourceUris: List<Uri>,
        alreadyApprovedViaMediaStore: Boolean = true
    ): BatchDeleteOutcome =
        withContext(Dispatchers.IO) {
            val deleted = LinkedHashSet<String>()
            val failed = LinkedHashSet<String>()
            val pathsToScan = mutableListOf<String>()

            for (uri in sourceUris) {
                val raw = uri.toString()
                when (uri.scheme?.lowercase()) {
                    "file" -> {
                        val path = uri.path
                        if (!path.isNullOrBlank()) {
                            val file = File(path)
                            if (file.exists()) {
                                val fileDeleted = runCatching { file.delete() }.getOrDefault(false)
                                if (fileDeleted && !file.exists()) {
                                    pathsToScan.add(path)
                                    deleted.add(raw)
                                } else {
                                    failed.add(raw)
                                }
                            } else {
                                pathsToScan.add(path)
                                deleted.add(raw)
                            }
                        } else {
                            failed.add(raw)
                        }
                    }
                    "content" -> {
                        if (uri.authority == MediaStore.AUTHORITY) {
                            if (alreadyApprovedViaMediaStore &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                                !uriStillExistsInMediaStore(uri)
                            ) {
                                deleted.add(raw)
                                continue
                            }

                            val diskPath = queryMediaStoreDiskPath(uri)
                            var recoverableException: RecoverableSecurityException? = null
                            var resolverRows = 0
                            try {
                                resolverRows = context.contentResolver.delete(uri, null, null)
                            } catch (secEx: SecurityException) {
                                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q &&
                                    secEx is RecoverableSecurityException
                                ) {
                                    recoverableException = secEx
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                            }

                            if (!diskPath.isNullOrBlank()) {
                                val file = File(diskPath)
                                if (file.exists()) {
                                    runCatching { file.delete() }
                                }
                                if (!file.exists()) {
                                    pathsToScan.add(diskPath)
                                }
                            }

                            val fileStillExists = !diskPath.isNullOrBlank() && File(diskPath).exists()
                            if (fileStillExists) {
                                if (recoverableException != null) {
                                    if (pathsToScan.isNotEmpty()) scanDeletedPathsAndWait(pathsToScan.distinct())
                                    return@withContext BatchDeleteOutcome(
                                        deletedUris = deleted,
                                        failedUris = failed,
                                        pendingPermission = recoverableException.userAction.actionIntent.intentSender
                                    )
                                }
                                failed.add(raw)
                            } else if (uriStillExistsInMediaStore(uri)) {
                                if (!diskPath.isNullOrBlank()) {
                                    scanDeletedPathsAndWait(listOf(diskPath))
                                    pathsToScan.remove(diskPath)
                                }
                                if (uriStillExistsInMediaStore(uri)) {
                                    runCatching { context.contentResolver.delete(uri, null, null) }
                                }
                                if (uriStillExistsInMediaStore(uri)) {
                                    if (recoverableException != null && resolverRows <= 0) {
                                        if (pathsToScan.isNotEmpty()) scanDeletedPathsAndWait(pathsToScan.distinct())
                                        return@withContext BatchDeleteOutcome(
                                            deletedUris = deleted,
                                            failedUris = failed,
                                            pendingPermission = recoverableException.userAction.actionIntent.intentSender
                                        )
                                    }
                                    failed.add(raw)
                                } else {
                                    deleted.add(raw)
                                }
                            } else {
                                deleted.add(raw)
                            }
                        } else {
                            val safResult = runCatching {
                                val doc = DocumentFile.fromSingleUri(context, uri)
                                doc != null && (!doc.exists() || doc.delete())
                            }.getOrDefault(false)
                            if (safResult) {
                                deleted.add(raw)
                                continue
                            }
                            try {
                                val rows = context.contentResolver.delete(uri, null, null)
                                if (rows > 0) deleted.add(raw) else failed.add(raw)
                            } catch (secEx: SecurityException) {
                                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q &&
                                    secEx is RecoverableSecurityException
                                ) {
                                    if (pathsToScan.isNotEmpty()) scanDeletedPathsAndWait(pathsToScan.distinct())
                                    return@withContext BatchDeleteOutcome(
                                        deletedUris = deleted,
                                        failedUris = failed,
                                        pendingPermission = secEx.userAction.actionIntent.intentSender
                                    )
                                }
                                failed.add(raw)
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                failed.add(raw)
                            }
                        }
                    }
                    else -> failed.add(raw)
                }
            }

            if (pathsToScan.isNotEmpty()) {
                scanDeletedPathsAndWait(pathsToScan.distinct())
            }
            BatchDeleteOutcome(deletedUris = deleted, failedUris = failed)
        }

    @Suppress("DEPRECATION")
    private fun queryMediaStoreDiskPath(uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.Video.Media.DATA),
            null,
            null,
            null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()

    private fun uriStillExistsInMediaStore(uri: Uri): Boolean = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.Video.Media._ID),
            null,
            null,
            null
        )?.use { it.moveToFirst() } ?: false
    }.getOrDefault(false)

    private fun scanDeletedPathsAndWait(paths: List<String>) {
        if (paths.isEmpty()) return
        val latch = CountDownLatch(paths.size)
        runCatching {
            MediaScannerConnection.scanFile(
                context,
                paths.toTypedArray(),
                null
            ) { _, _ -> latch.countDown() }
            latch.await(1500L, TimeUnit.MILLISECONDS)
        }
    }

    suspend fun getDecryptedThumbnail(
        item: VaultVideoEntity,
        onThumbRecovered: (suspend (String) -> Unit)? = null
    ): Bitmap? = withContext(Dispatchers.IO) {
        thumbCache.get(item.id)?.let { return@withContext it }
        if (!unlocked) return@withContext null

        val existingPath = item.encryptedThumbPath
        if (existingPath.isNotBlank()) {
            val thumbFile = File(existingPath)
            if (thumbFile.exists() && isInsideVaultDir(thumbFile) && thumbFile.length() <= MAX_ENCRYPTED_THUMB_BYTES) {
                val bitmap = runCatching {
                    val blob = thumbFile.readBytes()
                    val plain = if (thumbFile.name.endsWith(".nexa")) {
                        val master = getOrCreateMasterKey(MASTER_KEY_ALIAS_V2) ?: return@runCatching null
                        decryptSmallBlob(master, blob)
                    } else {
                        val legKey = legacyDataKey ?: loadExistingLegacyDataKey() ?: return@runCatching null
                        decryptSmallBlob(legKey, blob)
                    }
                    BitmapFactory.decodeByteArray(plain, 0, plain.size)
                }.getOrNull()

                if (bitmap != null) {
                    thumbCache.put(item.id, bitmap)
                    return@withContext bitmap
                }
            }
        }

        // Lazy fallback: extract a frame directly from the encrypted Vault video and save t_<id>.nexa
        activeItemsMap[item.id] = item
        val recovered = recoverAndEncryptThumbnail(item)
        if (recovered != null) {
            val (bmp, thumbPath) = recovered
            thumbCache.put(item.id, bmp)
            activeItemsMap[item.id] = item.copy(encryptedThumbPath = thumbPath)
            if (onThumbRecovered != null) {
                runCatching { onThumbRecovered(thumbPath) }
            }
            return@withContext bmp
        }
        null
    }

    private suspend fun recoverAndEncryptThumbnail(item: VaultVideoEntity): Pair<Bitmap, String>? {
        val masterKey = getOrCreateMasterKey(MASTER_KEY_ALIAS_V2) ?: return null
        val encFile = File(item.encryptedFilePath)
        if (!encFile.exists() || !isInsideVaultDir(encFile)) return null
        val encThumbFile = safeChild(vaultDir, "t_${item.id}.nexa") ?: return null
        val encThumbPart = safeChild(vaultDir, "t_${item.id}.nexa.part") ?: return null

        activeItemsMap[item.id] = item
        var rawFrame: Bitmap? = null

        val pfd = openSeekableVaultFdBlocking(item)
        if (pfd != null) {
            val retrieved = try {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(pfd.fileDescriptor)
                    extractBestFrame(retriever)
                } catch (_: Exception) {
                    null
                } finally {
                    runCatching { retriever.release() }
                }
            } finally {
                runCatching { pfd.close() }
            }
            val soft = toSoftwareBitmap(retrieved)
            if (retrieved != null && soft !== retrieved) runCatching { retrieved.recycle() }
            if (soft != null && !VideoThumbCache.isMostlyDarkFrame(soft)) {
                rawFrame = soft
            } else if (soft != null) {
                // Keep as candidate if FFmpeg fails, or recycle if FFmpeg finds a better frame
                rawFrame = soft
            }
        }

        if (rawFrame == null || VideoThumbCache.isMostlyDarkFrame(rawFrame)) {
            val streamUri = getVaultStreamUri(item)
            VideoThumbCache.clearFailed(streamUri)
            val ffmpegBmp = toSoftwareBitmap(VideoThumbCache.extractViaFfmpeg(context, streamUri, 480, 270))
            if (ffmpegBmp != null) {
                if (rawFrame != null && rawFrame !== ffmpegBmp) runCatching { rawFrame.recycle() }
                rawFrame = ffmpegBmp
            }
        }

        if ((rawFrame == null || VideoThumbCache.isMostlyDarkFrame(rawFrame)) &&
            encFile.length() <= 350L * 1024L * 1024L
        ) {
            val tempFile = decryptNxc2ToTempFile(encFile, item.id)
            if (tempFile != null) {
                try {
                    val ffmpegTempBmp = toSoftwareBitmap(
                        VideoThumbCache.extractViaFfmpegFileNoCache(tempFile.absolutePath, 480, 270)
                    )
                    if (ffmpegTempBmp != null) {
                        if (rawFrame != null && rawFrame !== ffmpegTempBmp) runCatching { rawFrame.recycle() }
                        rawFrame = ffmpegTempBmp
                    } else if (rawFrame == null) {
                        val retriever = MediaMetadataRetriever()
                        val tempRet = try {
                            retriever.setDataSource(tempFile.absolutePath)
                            extractBestFrame(retriever)
                        } catch (_: Exception) {
                            null
                        } finally {
                            runCatching { retriever.release() }
                        }
                        val softTemp = toSoftwareBitmap(tempRet)
                        if (tempRet != null && softTemp !== tempRet) runCatching { tempRet.recycle() }
                        if (softTemp != null) rawFrame = softTemp
                    }
                } finally {
                    runCatching { tempFile.delete() }
                }
            }
        }

        val finalRaw = rawFrame ?: return null
        val frame = downscaleBitmapIfNeeded(finalRaw, 320)
        if (frame !== finalRaw) runCatching { finalRaw.recycle() }
        return runCatching {
            val baos = ByteArrayOutputStream()
            val compressed = frame.compress(Bitmap.CompressFormat.JPEG, 84, baos)
            val jpegBytes = baos.toByteArray()
            if (!compressed || jpegBytes.size <= 64) {
                runCatching { frame.recycle() }
                return@runCatching null
            }
            val encThumb = encryptSmallBlob(masterKey, jpegBytes)
            FileOutputStream(encThumbPart).use { fos ->
                fos.write(encThumb)
                fos.flush()
                fos.fd.sync()
            }
            if (encThumbFile.exists()) encThumbFile.delete()
            if (!encThumbPart.renameTo(encThumbFile)) {
                encThumbPart.delete()
                runCatching { frame.recycle() }
                return@runCatching null
            }
            frame to encThumbFile.absolutePath
        }.onFailure {
            runCatching { encThumbPart.delete() }
            runCatching { frame.recycle() }
        }.getOrNull()
    }

    private data class ExtractedVideoThumb(
        val bitmap: Bitmap?,
        val durationMs: Long,
        val width: Int,
        val height: Int
    )

    private suspend fun extractVideoThumbnailAndMeta(
        sourceUri: Uri,
        initialDurationMs: Long,
        initialWidth: Int,
        initialHeight: Int
    ): ExtractedVideoThumb {
        var dur = initialDurationMs
        var w = initialWidth
        var h = initialHeight
        var bmp: Bitmap? = toSoftwareBitmap(VideoThumbCache.readCached(context, sourceUri))

        if (bmp == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sourceUri.scheme == "content") {
            val loaded = runCatching {
                context.contentResolver.loadThumbnail(sourceUri, Size(480, 270), null)
            }.getOrNull()
            val softLoaded = toSoftwareBitmap(loaded)
            if (loaded != null && softLoaded !== loaded) runCatching { loaded.recycle() }
            if (softLoaded != null && !VideoThumbCache.isMostlyDarkFrame(softLoaded)) {
                bmp = softLoaded
            } else if (softLoaded != null) {
                runCatching { softLoaded.recycle() }
            }
        }

        if (bmp == null || dur <= 0L || w <= 0 || h <= 0) {
            val retriever = MediaMetadataRetriever()
            var pfd: ParcelFileDescriptor? = null
            try {
                val setOk = runCatching {
                    if (sourceUri.scheme == "file") {
                        sourceUri.path?.let { retriever.setDataSource(it) }
                    } else {
                        retriever.setDataSource(context, sourceUri)
                    }
                    true
                }.getOrDefault(false) || runCatching {
                    pfd = context.contentResolver.openFileDescriptor(sourceUri, "r")
                    pfd?.fileDescriptor?.let { retriever.setDataSource(it) }
                    pfd != null
                }.getOrDefault(false)

                if (setOk) {
                    if (dur <= 0L) {
                        dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    }
                    if (w <= 0) {
                        w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    }
                    if (h <= 0) {
                        h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    }
                    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    if (rotation == 90 || rotation == 270) {
                        val tmp = w; w = h; h = tmp
                    }
                    if (bmp == null) {
                        val extracted = extractBestFrame(retriever)
                        val soft = toSoftwareBitmap(extracted)
                        if (extracted != null && soft !== extracted) runCatching { extracted.recycle() }
                        bmp = soft
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { retriever.release() }
                runCatching { pfd?.close() }
            }
        }

        if (bmp == null || VideoThumbCache.isMostlyDarkFrame(bmp)) {
            VideoThumbCache.clearFailed(sourceUri)
            val ffmpegBmp = toSoftwareBitmap(
                VideoThumbCache.extractViaFfmpeg(context, sourceUri, 480, 270, allowCache = false)
            )
            if (ffmpegBmp != null) {
                if (bmp != null && bmp !== ffmpegBmp) runCatching { bmp.recycle() }
                bmp = ffmpegBmp
            }
        }

        return ExtractedVideoThumb(bmp, dur, w, h)
    }

    private fun toSoftwareBitmap(bmp: Bitmap?): Bitmap? {
        if (bmp == null || bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
            runCatching { bmp.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        } else {
            bmp
        }
    }

    private fun extractBestFrame(retriever: MediaMetadataRetriever): Bitmap? {
        val timestampsUs = longArrayOf(1_500_000L, 500_000L, 0L, -1L)
        val syncOptions = intArrayOf(
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            MediaMetadataRetriever.OPTION_PREVIOUS_SYNC,
            MediaMetadataRetriever.OPTION_NEXT_SYNC
        )
        for (tsUs in timestampsUs) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                for (opt in syncOptions) {
                    val scaled = runCatching {
                        retriever.getScaledFrameAtTime(tsUs, opt, 360, 240)
                    }.getOrNull()
                    if (scaled != null && !scaled.isRecycled && scaled.width > 0 && scaled.height > 0) {
                        return scaled
                    }
                }
            }
            for (opt in syncOptions) {
                val raw = try {
                    retriever.getFrameAtTime(tsUs, opt)
                } catch (_: OutOfMemoryError) {
                    System.gc()
                    null
                } catch (_: Exception) {
                    null
                }
                if (raw != null && !raw.isRecycled && raw.width > 0 && raw.height > 0) {
                    return if (raw.width > 480 || raw.height > 320) {
                        runCatching {
                            val scale = minOf(480f / raw.width, 320f / raw.height)
                            val dstW = (raw.width * scale).toInt().coerceAtLeast(1)
                            val dstH = (raw.height * scale).toInt().coerceAtLeast(1)
                            val scaled = Bitmap.createScaledBitmap(raw, dstW, dstH, true)
                            if (scaled !== raw) raw.recycle()
                            scaled
                        }.getOrDefault(raw)
                    } else raw
                }
            }
        }
        return runCatching { retriever.frameAtTime }.getOrNull()
    }

    /**
     * Opens a zero-disk-decryption seekable ParcelFileDescriptor for libmpv (fd://).
     * Uses StorageManager.openProxyFileDescriptor on API 26+ for NXC2 files.
     * Falls back to temp file only for legacy KNXV1 files or API 24-25.
     */
    fun openSeekableVaultFdBlocking(item: VaultVideoEntity): ParcelFileDescriptor? {
        if (!unlocked) return null
        val encFile = File(item.encryptedFilePath)
        if (!encFile.exists() || !isInsideVaultDir(encFile)) return null

        if (isNxc2File(encFile)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val reader = openCtrReader(encFile) ?: return null
                val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
                if (storageManager != null) {
                    val pfd = runCatching {
                        storageManager.openProxyFileDescriptor(
                            ParcelFileDescriptor.MODE_READ_ONLY,
                            NexaProxyFileDescriptorCallback(reader),
                            proxyHandler
                        )
                    }.getOrNull()
                    if (pfd != null) return pfd
                }
                reader.close()
            }
            // Seekable temp-file fallback for API 24-25 (wiped automatically on vault lock)
            val tempFile = decryptNxc2ToTempFile(encFile, item.id) ?: return null
            return runCatching {
                ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            }.getOrNull()
        }

        // Legacy KNXV1: decrypt to cache temp file so libmpv can seek reliably (wiped on lockVault)
        val tempFile = decryptNxc2ToTempFile(encFile, item.id) ?: return null
        return runCatching {
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
        }.getOrNull()
    }

    private fun openPipeDecryptedStream(writer: (java.io.OutputStream) -> Boolean): ParcelFileDescriptor? {
        return runCatching {
            val pipe = ParcelFileDescriptor.createPipe()
            val readEnd = pipe[0]
            val writeEnd = pipe[1]
            Thread({
                runCatching {
                    ParcelFileDescriptor.AutoCloseOutputStream(writeEnd).use { out ->
                        writer(out)
                    }
                }
            }, "KinoXVaultPipe").apply {
                isDaemon = true
                start()
            }
            readEnd
        }.getOrNull()
    }

    fun getVaultStreamUri(item: VaultVideoEntity): Uri {
        activeItemsMap[item.id] = item
        return VaultContentProvider.buildUri(context.packageName, item.id)
    }

    suspend fun restoreFromVaultDetailed(item: VaultVideoEntity): VaultRestoreResult = withContext(Dispatchers.IO) {
        if (!unlocked) return@withContext VaultRestoreResult(false)
        val encFile = File(item.encryptedFilePath)
        if (!encFile.exists() || !isInsideVaultDir(encFile)) return@withContext VaultRestoreResult(false)

        val knownExts = KNOWN_VIDEO_EXTENSIONS
        val rawExt = item.title.substringAfterLast('.', "").lowercase(Locale.US)
        val hasKnownExt = item.title.contains('.') && rawExt in knownExts
        val ext = if (hasKnownExt) rawExt else "mp4"
        val baseName = (if (hasKnownExt) item.title.substringBeforeLast(".") else item.title)
            .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
            .trim()
            .ifBlank { "vault_video_${item.id.take(6)}" }
        val fileName = "$baseName.$ext"
        val mimeType = resolveRestoreMimeType(ext)

        // Scoped storage: save to Movies/KinoX Vault/ using MediaStore IS_PENDING
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relPath = "${Environment.DIRECTORY_MOVIES}/KinoX Vault"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, mimeType)
                put(MediaStore.Video.Media.RELATIVE_PATH, relPath)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = runCatching {
                context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()
            if (uri != null) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        decryptAnyToStream(encFile, out)
                    } ?: false
                }.getOrDefault(false)
                if (ok) {
                    val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    runCatching { context.contentResolver.update(uri, ready, null, null) }
                    deleteEncryptedFiles(item)
                    return@withContext VaultRestoreResult(
                        success = true,
                        displayPath = "Movies/KinoX Vault/$fileName",
                        restoredUri = uri.toString(),
                        mimeType = mimeType
                    )
                } else {
                    runCatching { context.contentResolver.delete(uri, null, null) }
                }
            }
        }

        // Legacy / fallback: Movies/KinoX Vault/ directly, or app filesDir/restored
        val targetDir = runCatching {
            val pub = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "KinoX Vault")
            if (pub.exists() || pub.mkdirs()) pub else restoredDir
        }.getOrDefault(restoredDir)

        var targetFile = safeChild(targetDir, fileName) ?: return@withContext VaultRestoreResult(false)
        var counter = 1
        while (targetFile.exists()) {
            targetFile = safeChild(targetDir, "${baseName}_$counter.$ext") ?: return@withContext VaultRestoreResult(false)
            counter++
        }
        val ok = runCatching {
            FileOutputStream(targetFile).use { out -> decryptAnyToStream(encFile, out) }
        }.getOrDefault(false)
        if (!ok) {
            targetFile.delete()
            return@withContext VaultRestoreResult(false)
        }
        runCatching {
            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf(mimeType), null)
        }
        deleteEncryptedFiles(item)
        VaultRestoreResult(
            success = true,
            displayPath = targetFile.absolutePath,
            restoredUri = Uri.fromFile(targetFile).toString(),
            mimeType = mimeType
        )
    }

    fun resolveMimeTypeForTitle(title: String): String {
        val rawExt = title.substringAfterLast('.', "").lowercase(Locale.US)
        val ext = if (title.contains('.') && rawExt in KNOWN_VIDEO_EXTENSIONS) rawExt else "mp4"
        return resolveRestoreMimeType(ext)
    }

    private fun resolveRestoreMimeType(ext: String): String {
        val mapped = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        if (!mapped.isNullOrBlank() && mapped.startsWith("video/")) return mapped
        return when (ext) {
            "mkv" -> "video/x-matroska"
            "mp4" -> "video/mp4"
            "m4v" -> "video/x-m4v"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "3gp" -> "video/3gpp"
            "flv" -> "video/x-flv"
            "ts", "m2ts" -> "video/mp2t"
            "wmv" -> "video/x-ms-wmv"
            "mpg", "mpeg" -> "video/mpeg"
            "ogv" -> "video/ogg"
            else -> "video/mp4"
        }
    }

    suspend fun deleteVaultItemFiles(item: VaultVideoEntity) = withContext(Dispatchers.IO) {
        deleteEncryptedFiles(item)
    }

    private fun deleteEncryptedFiles(item: VaultVideoEntity) {
        activeItemsMap.remove(item.id)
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

    private fun decryptAnyToStream(encFile: File, out: java.io.OutputStream): Boolean {
        return if (isNxc2File(encFile)) {
            val reader = openCtrReader(encFile) ?: return false
            try {
                val buf = ByteArray(STREAM_BUFFER_SIZE)
                var pos = 0L
                while (pos < reader.plaintextSize) {
                    val read = reader.readAt(pos, buf, 0, buf.size)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    pos += read.toLong()
                }
                out.flush()
                buf.fill(0)
                true
            } catch (_: Exception) {
                false
            } finally {
                reader.close()
            }
        } else {
            val legKey = legacyDataKey ?: return false
            decryptLegacyStreamToOutput(legKey, encFile, out)
        }
    }

    private fun decryptNxc2ToTempFile(encFile: File, itemId: String): File? {
        tempPlayDir.mkdirs()
        val tempFile = safeChild(tempPlayDir, "${itemId}.mp4") ?: return null
        if (tempFile.exists() && tempFile.length() > 0L) return tempFile
        val ok = runCatching {
            FileOutputStream(tempFile).use { out -> decryptAnyToStream(encFile, out) }
        }.getOrDefault(false)
        return if (ok) tempFile else {
            tempFile.delete()
            null
        }
    }

    private fun openCtrReader(file: File): CtrStreamReader? {
        val header = readNxc2Header(file) ?: return null
        val masterKey = getOrCreateMasterKey(MASTER_KEY_ALIAS_V2) ?: return null
        val dekAndIv = runCatching {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, header.gcmIv))
            cipher.doFinal(header.wrappedDekAndIv)
        }.getOrNull() ?: return null
        if (dekAndIv.size != 48) {
            dekAndIv.fill(0)
            return null
        }
        val dek = dekAndIv.copyOfRange(0, 32)
        val ctrIv = dekAndIv.copyOfRange(32, 48)
        dekAndIv.fill(0)
        return try {
            CtrStreamReader(
                file = file,
                dataOffset = header.dataOffset,
                plaintextSize = header.plaintextSize,
                dek = dek,
                baseIv = ctrIv
            )
        } finally {
            dek.fill(0)
            ctrIv.fill(0)
        }
    }

    private fun isNxc2File(file: File): Boolean {
        return runCatching {
            FileInputStream(file).use { fis ->
                val magic = ByteArray(4)
                fis.read(magic) == 4 && magic.contentEquals(NXC2_MAGIC)
            }
        }.getOrDefault(false)
    }

    private fun readNxc2Header(file: File): Nxc2Header? {
        return runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(file))).use { dis ->
                val magic = ByteArray(4)
                dis.readFully(magic)
                if (!magic.contentEquals(NXC2_MAGIC)) return@runCatching null
                val version = dis.readUnsignedByte()
                if (version != NXC2_VERSION) return@runCatching null
                val ivLen = dis.readUnsignedByte()
                if (ivLen !in 12..16) return@runCatching null
                val gcmIv = ByteArray(ivLen)
                dis.readFully(gcmIv)
                val wrappedLen = dis.readUnsignedShort()
                if (wrappedLen <= 0 || wrappedLen > 256) return@runCatching null
                val wrapped = ByteArray(wrappedLen)
                dis.readFully(wrapped)
                val plaintextSize = dis.readLong()
                if (plaintextSize < 0L) return@runCatching null
                val dataOffset = (4 + 1 + 1 + ivLen + 2 + wrappedLen + 8).toLong()
                Nxc2Header(gcmIv, wrapped, plaintextSize, dataOffset)
            }
        }.getOrNull()
    }

    private fun decryptLegacyFileStream(key: SecretKeySpec, srcFile: File, dstFile: File): Boolean {
        return runCatching {
            BufferedOutputStream(FileOutputStream(dstFile), LEGACY_CHUNK_SIZE).use { bos ->
                decryptLegacyStreamToOutput(key, srcFile, bos)
            }
        }.getOrDefault(false)
    }

    private fun decryptLegacyStreamToOutput(
        key: SecretKeySpec,
        srcFile: File,
        out: java.io.OutputStream
    ): Boolean {
        return runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(srcFile), LEGACY_CHUNK_SIZE)).use { dis ->
                val magic = ByteArray(LEGACY_MAGIC_HEADER.size)
                dis.readFully(magic)
                if (!magic.contentEquals(LEGACY_MAGIC_HEADER)) {
                    throw IllegalStateException("Invalid legacy vault header")
                }
                val cipher = Cipher.getInstance(AES_GCM)
                while (true) {
                    val chunkLen = try {
                        dis.readInt()
                    } catch (_: EOFException) {
                        break
                    }
                    if (chunkLen <= IV_LENGTH || chunkLen > LEGACY_CHUNK_SIZE + 1024) {
                        throw IllegalStateException("Invalid encrypted chunk length")
                    }
                    val iv = ByteArray(IV_LENGTH)
                    dis.readFully(iv)
                    val cipherBytes = ByteArray(chunkLen)
                    dis.readFully(cipherBytes)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    val plain = cipher.doFinal(cipherBytes)
                    out.write(plain)
                }
                out.flush()
            }
        }.isSuccess
    }

    private suspend fun loadExistingLegacyDataKey(): SecretKeySpec? {
        val (_, _, wrappedPair) = preferences.getVaultCredentials()
        val (wrappedKeyB64, keyIvB64) = wrappedPair
        if (wrappedKeyB64.isBlank() || keyIvB64.isBlank()) return null
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val legacyMaster = ks.getKey(LEGACY_MASTER_KEY_ALIAS, null) as? SecretKey ?: return null
        return runCatching {
            val cipher = Cipher.getInstance(AES_GCM)
            val iv = Base64.decode(keyIvB64, Base64.NO_WRAP)
            val wrapped = Base64.decode(wrappedKeyB64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, legacyMaster, GCMParameterSpec(GCM_TAG_BITS, iv))
            SecretKeySpec(cipher.doFinal(wrapped), "AES")
        }.getOrNull()
    }

    private fun getOrCreateMasterKey(alias: String): SecretKey? {
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(alias, null) as? SecretKey
            if (existing != null) return@runCatching existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                alias,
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

    private fun encryptSmallBlob(key: SecretKey, plain: ByteArray): ByteArray {
        val iv = ByteArray(IV_LENGTH).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plain)
        return iv + encrypted
    }

    private fun decryptSmallBlob(key: SecretKey, blob: ByteArray): ByteArray {
        require(blob.size > IV_LENGTH)
        val iv = blob.copyOfRange(0, IV_LENGTH)
        val cipherBytes = blob.copyOfRange(IV_LENGTH, blob.size)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherBytes)
    }

    private fun hashSecret(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = secret.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun isValidPinFormat(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all(Char::isDigit)

    private fun downscaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return runCatching { Bitmap.createScaledBitmap(bitmap, targetW, targetH, true) }.getOrDefault(bitmap)
    }

    private fun safeChild(baseDir: File, fileName: String): File? {
        return runCatching {
            val candidate = File(baseDir, fileName)
            if (candidate.canonicalPath.startsWith(baseDir.canonicalPath + File.separator)) {
                candidate
            } else null
        }.getOrNull()
    }

    private fun isInsideVaultDir(file: File): Boolean {
        return runCatching {
            file.canonicalPath.startsWith(vaultDir.canonicalPath + File.separator)
        }.getOrDefault(false)
    }

    companion object {
        const val PIN_LENGTH = 4
        const val MIN_RECOVERY_LENGTH = 4
        const val MAX_PIN_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 3_600_000L // 1 hour base, escalates by +1h per lockout level
        private const val PBKDF2_ITERATIONS = 100_000
        private const val MAX_THUMB_CACHE_BYTES = 4 * 1024 * 1024 // 4 MB
        private const val MAX_ENCRYPTED_THUMB_BYTES = 2 * 1024 * 1024L // 2 MB cap
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS_V2 = "NexaPlayVaultAESGCMv2"
        private const val LEGACY_MASTER_KEY_ALIAS = "kinox_vault_master_v1"
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val AES_CTR = "AES/CTR/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val IV_LENGTH = 12
        private const val STREAM_BUFFER_SIZE = 1024 * 1024 // 1 MB single-pass buffer
        private const val LEGACY_CHUNK_SIZE = 256 * 1024
        private val NXC2_MAGIC = byteArrayOf('N'.code.toByte(), 'X'.code.toByte(), 'C'.code.toByte(), '2'.code.toByte())
        private const val NXC2_VERSION = 2
        private val KNOWN_VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "mov", "webm", "avi", "m4v", "3gp", "flv", "ts", "m2ts",
            "wmv", "mpg", "mpeg", "ogv", "vob", "rmvb"
        )
        private val LEGACY_MAGIC_HEADER = byteArrayOf('K'.code.toByte(), 'N'.code.toByte(), 'X'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())
    }
}
