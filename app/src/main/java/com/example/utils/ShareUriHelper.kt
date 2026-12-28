package com.example.utils

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.vault.VaultContentProvider
import java.io.File

/**
 * Resolves a safe shareable URI for non-vault video items.
 * Prefers existing content:// URIs or MediaStore lookups for file:// paths
 * before falling back to the scoped FileProvider configuration.
 */
object ShareUriHelper {
    fun resolveSafeShareUri(context: Context, uriString: String): Uri? {
        if (VaultContentProvider.isVaultUri(uriString, context.packageName)) return null
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (parsed.scheme.equals("content", ignoreCase = true)) return parsed
        if (parsed.scheme.equals("file", ignoreCase = true)) {
            val path = parsed.path ?: return null
            val file = File(path)
            if (!file.exists()) return null
            val canonical = runCatching { file.canonicalPath }.getOrNull() ?: return null

            // Never expose app-private directories (e.g. vault/, datastore/, cache/) except restored/
            val appDataDir = runCatching { context.filesDir.parentFile?.canonicalPath }.getOrNull()
            val restoredDir = runCatching { File(context.filesDir, "restored").canonicalPath }.getOrNull()
            val isInsideRestored = restoredDir != null && canonical.startsWith(restoredDir + File.separator)
            if (!isInsideRestored && appDataDir != null && canonical.startsWith(appDataDir + File.separator)) {
                return null
            }

            // Prefer MediaStore content:// URI so custom external folders work with scoped file_paths.xml
            if (!isInsideRestored) {
                queryMediaStoreVideoUri(context, canonical)?.let { return it }
            }

            return runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.getOrNull()
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun queryMediaStoreVideoUri(context: Context, filePath: String): Uri? = runCatching {
        context.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Video.Media._ID),
            "${MediaStore.Video.Media.DATA} = ?",
            arrayOf(filePath),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idIdx = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                if (idIdx >= 0 && !cursor.isNull(idIdx)) {
                    val id = cursor.getLong(idIdx)
                    return@runCatching ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                }
            }
        }
        null
    }.getOrNull()
}
