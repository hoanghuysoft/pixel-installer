package com.techfox.pixelinstaller.core.util

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileNotFoundException

object SourceFileDeleter {
    private const val TAG = "SourceFileDeleter"

    fun deleteSourceFile(context: Context, uri: Uri): Boolean {
        // 1. Direct file:// scheme
        if (uri.scheme == ContentResolver.SCHEME_FILE) {
            val path = uri.path
            if (path == null) {
                Log.e(TAG, "No path on file uri: $uri")
                return false
            }
            if (canDirectlyAccessPath(context, path)) {
                return runCatching {
                    val file = File(path)
                    if (!file.exists()) {
                        notifyMediaStoreDeleted(context, path)
                        return@runCatching true
                    }
                    val deleted = runCatching { file.delete() }.getOrDefault(false)
                    if (deleted || !file.exists()) {
                        notifyMediaStoreDeleted(context, path)
                        true
                    } else {
                        false
                    }
                }.onFailure { Log.e(TAG, "Failed to delete source file: $uri", it) }
                    .getOrDefault(false)
            }
            // API 30+ without All Files Access on shared storage: do not treat !file.exists() as deleted.
            val deleted = runCatching {
                context.contentResolver.delete(
                    MediaStore.Files.getContentUri("external"),
                    "${MediaStore.MediaColumns.DATA} = ?",
                    arrayOf(path),
                ) > 0
            }.onFailure { Log.e(TAG, "Failed to delete shared file uri via MediaStore: $uri", it) }
                .getOrDefault(false)
            if (deleted) {
                notifyMediaStoreDeleted(context, path)
            }
            return deleted
        }

        // For content:// scheme, resolve real filesystem path if possible
        val resolvedPath = resolveFilePathFromUri(context, uri)
        if (isFileDefinitelyGone(context, uri, resolvedPath)) {
            notifyMediaStoreDeleted(context, resolvedPath)
            return true
        }

        // Own FileProvider fast-path (e.g. Find Automatic / Recent APKs)
        if (uri.authority == "${context.packageName}.fileprovider") {
            if (resolvedPath != null && canDirectlyAccessPath(context, resolvedPath)) {
                val file = File(resolvedPath)
                if (!file.exists() || runCatching { file.delete() }.getOrDefault(false) || !file.exists()) {
                    notifyMediaStoreDeleted(context, resolvedPath)
                    return true
                }
            }
            val fpDeleted = runCatching {
                context.contentResolver.delete(uri, null, null) > 0
            }.getOrDefault(false)
            if (fpDeleted && isFileDefinitelyGone(context, uri, resolvedPath)) {
                notifyMediaStoreDeleted(context, resolvedPath)
                return true
            }
        }

        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }

        // 2. DocumentsContract.deleteDocument
        val docDeleted = runCatching {
            if (DocumentsContract.isDocumentUri(context, uri)) {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            } else {
                false
            }
        }.getOrDefault(false)
        if (docDeleted && isFileDefinitelyGone(context, uri, resolvedPath)) {
            notifyMediaStoreDeleted(context, resolvedPath)
            return true
        }

        // 3. DocumentFile delete
        val docFileDeleted = runCatching {
            DocumentFile.fromSingleUri(context, uri)?.delete() == true
        }.getOrDefault(false)
        if (docFileDeleted && isFileDefinitelyGone(context, uri, resolvedPath)) {
            notifyMediaStoreDeleted(context, resolvedPath)
            return true
        }

        // 4. ContentResolver.delete
        val crDeleted = runCatching {
            context.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
        if (crDeleted && isFileDefinitelyGone(context, uri, resolvedPath)) {
            notifyMediaStoreDeleted(context, resolvedPath)
            return true
        }

        // 4b. MediaStore ID delete for msf:/msd:/document: document URIs
        val mediaId = SourceUriPathResolver.extractMediaStoreId(context, uri)
        if (mediaId != null) {
            val collections = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
                }
                add(MediaStore.Files.getContentUri("external"))
            }
            for (collection in collections) {
                val targetUri = ContentUris.withAppendedId(collection, mediaId)
                runCatching { context.contentResolver.delete(targetUri, null, null) }
                if (isFileDefinitelyGone(context, uri, resolvedPath)) {
                    notifyMediaStoreDeleted(context, resolvedPath)
                    return true
                }
            }
        }

        // 5. Direct path resolution fallback (only when direct filesystem access is permitted)
        if (resolvedPath != null && canDirectlyAccessPath(context, resolvedPath)) {
            val directDeleted = runCatching {
                val file = File(resolvedPath)
                if (!file.exists() || file.delete() || !file.exists()) {
                    runCatching { context.contentResolver.delete(uri, null, null) }
                    notifyMediaStoreDeleted(context, resolvedPath)
                    true
                } else {
                    false
                }
            }.onFailure { Log.e(TAG, "Failed to delete resolved file from uri: $uri", it) }
                .getOrDefault(false)
            if (directDeleted) return true
        }

        // Final verification
        val gone = isFileDefinitelyGone(context, uri, resolvedPath)
        if (!gone) {
            val directAccess = resolvedPath?.let { canDirectlyAccessPath(context, it) }
            Log.w(TAG, "Unable to delete source file: uri=$uri resolvedPath=$resolvedPath directAccess=$directAccess")
        }
        return gone
    }

    fun resolveFilePathFromUri(context: Context, uri: Uri): String? =
        SourceUriPathResolver.resolve(context, uri)

    private fun canDirectlyAccessPath(context: Context, path: String): Boolean {
        val privateDirs = listOfNotNull(
            context.cacheDir?.absolutePath,
            context.filesDir?.absolutePath,
            context.externalCacheDir?.absolutePath,
            context.getExternalFilesDir(null)?.absolutePath,
        )
        if (privateDirs.any { path.startsWith(it) }) return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    private fun isFileDefinitelyGone(context: Context, uri: Uri, resolvedPath: String?): Boolean {
        if (resolvedPath != null && canDirectlyAccessPath(context, resolvedPath)) {
            return !File(resolvedPath).exists()
        }
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { false } ?: true
        }.getOrElse { throwable ->
            throwable is FileNotFoundException
        }
    }

    private fun notifyMediaStoreDeleted(context: Context, resolvedPath: String?) {
        if (resolvedPath.isNullOrBlank()) return
        val privateDirs = listOfNotNull(
            context.cacheDir?.absolutePath,
            context.filesDir?.absolutePath,
        )
        if (privateDirs.any { resolvedPath.startsWith(it) }) return

        runCatching {
            context.contentResolver.delete(
                MediaStore.Files.getContentUri("external"),
                "${MediaStore.MediaColumns.DATA} = ?",
                arrayOf(resolvedPath),
            )
        }
        runCatching {
            MediaScannerConnection.scanFile(context, arrayOf(resolvedPath), null, null)
        }
    }
}
