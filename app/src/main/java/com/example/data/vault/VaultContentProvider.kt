package com.example.data.vault

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.FileNotFoundException

/**
 * Unexported, read-only ContentProvider serving decrypted Vault video streams
 * directly into the existing libmpv player via StorageManager.openProxyFileDescriptor.
 * Zero plaintext bytes touch disk on API 26+.
 */
class VaultContentProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (!mode.contains("r") || mode.contains("w")) {
            throw SecurityException("Vault streams are read-only")
        }
        val itemId = uri.lastPathSegment?.takeIf { it.isNotBlank() && it.matches(SAFE_ID_REGEX) }
            ?: throw FileNotFoundException("Invalid vault URI")

        val opener = activeOpener ?: throw SecurityException("Vault is locked")
        return opener(itemId) ?: throw FileNotFoundException("Vault item unavailable or locked")
    }

    override fun getType(uri: Uri): String {
        val itemId = uri.lastPathSegment?.takeIf { it.isNotBlank() && it.matches(SAFE_ID_REGEX) }
            ?: return "video/mp4"
        return activeMimeResolver?.invoke(itemId)?.takeIf { it.startsWith("video/") } ?: "video/mp4"
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9-]+$")

        @Volatile
        private var activeOpener: ((String) -> ParcelFileDescriptor?)? = null

        @Volatile
        private var activeMimeResolver: ((String) -> String?)? = null

        fun registerOpener(opener: (String) -> ParcelFileDescriptor?) {
            activeOpener = opener
        }

        fun registerMimeResolver(resolver: (String) -> String?) {
            activeMimeResolver = resolver
        }

        fun clearOpener() {
            activeOpener = null
            activeMimeResolver = null
        }

        fun buildUri(packageName: String, itemId: String): Uri =
            Uri.parse("content://$packageName.vault/$itemId")

        fun isVaultUri(uriString: String?, packageName: String? = null): Boolean {
            if (uriString.isNullOrBlank()) return false
            val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
            return isVaultUri(parsed, packageName)
        }

        fun isVaultUri(uri: Uri?, packageName: String? = null): Boolean {
            if (uri == null) return false
            if (!uri.scheme.equals("content", ignoreCase = true)) return false
            val auth = uri.authority?.lowercase().orEmpty()
            if (auth.isBlank()) return false
            return if (!packageName.isNullOrBlank()) {
                auth == "${packageName.lowercase()}.vault"
            } else {
                auth.endsWith(".vault")
            }
        }
    }
}
