package com.techfox.pixelinstaller.core.util

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.File

internal object SourceUriPathResolver {

    private const val VERIFY_PREFIX_BYTES = 4096

    fun resolve(context: Context, uri: Uri): String? {
        if (uri.scheme == ContentResolver.SCHEME_FILE) {
            return uri.path
        }

        return runCatching {
            resolveOwnFileProviderPath(context, uri)?.let { return it }

            val rawPath = Uri.decode(uri.path) ?: uri.path
            if (rawPath != null) {
                val storageIdx = rawPath.indexOf("/storage/")
                if (storageIdx != -1) {
                    return rawPath.substring(storageIdx)
                }
            }

            if (DocumentsContract.isDocumentUri(context, uri)) {
                val docId = DocumentsContract.getDocumentId(uri)
                when {
                    docId.startsWith("primary:") -> {
                        val relativePath = Uri.decode(docId.substringAfter("primary:"))
                        return File(Environment.getExternalStorageDirectory(), relativePath).absolutePath
                    }
                    docId.startsWith("raw:") -> {
                        return Uri.decode(docId.substringAfter("raw:"))
                    }
                    uri.authority == "com.android.externalstorage.documents" && docId.contains(':') -> {
                        val volumeId = docId.substringBefore(':')
                        val relativePath = Uri.decode(docId.substringAfter(':'))
                        if (volumeId.isNotEmpty() && !volumeId.contains('/') && !volumeId.contains("..")) {
                            return "/storage/$volumeId/$relativePath"
                        }
                    }
                    docId.startsWith("msf:") || docId.startsWith("msd:") || docId.startsWith("document:") -> {
                        val mediaId = docId.substringAfter(':').toLongOrNull()
                        if (mediaId != null) {
                            queryMediaStorePathById(context, mediaId)?.let { return it }
                        }
                    }
                    uri.authority == "com.android.providers.downloads.documents" -> {
                        val downloadId = docId.toLongOrNull()
                        if (downloadId != null) {
                            for (prefix in arrayOf(
                                "content://downloads/public_downloads",
                                "content://downloads/my_downloads",
                                "content://downloads/all_downloads",
                            )) {
                                val downloadUri = ContentUris.withAppendedId(Uri.parse(prefix), downloadId)
                                queryPathColumns(context, downloadUri)?.let { return it }
                            }
                        }
                    }
                }
            }

            queryPathColumns(context, uri)?.let { return it }

            // Android 10–15 DownloadManager notifications (content://downloads/all_downloads/<id>,
            // FileProvider downloads, etc.) often hide _data and RELATIVE_PATH. Resolve via
            // DISPLAY_NAME + SIZE + content prefix verification so we only match the exact file.
            resolveByDisplayNameAndSize(context, uri)?.let { return it }

            null
        }.getOrNull()
    }

    fun extractMediaStoreId(context: Context, uri: Uri): Long? {
        if (!DocumentsContract.isDocumentUri(context, uri)) return null
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
        return when {
            docId.startsWith("msf:") || docId.startsWith("msd:") || docId.startsWith("document:") ->
                docId.substringAfter(':').toLongOrNull()
            else -> null
        }
    }

    private fun resolveOwnFileProviderPath(context: Context, uri: Uri): String? {
        if (uri.authority != "${context.packageName}.fileprovider") return null
        val decodedPath = Uri.decode(uri.path) ?: return null
        return when {
            decodedPath.startsWith("/external_files/") ->
                File(Environment.getExternalStorageDirectory(), decodedPath.removePrefix("/external_files/")).absolutePath
            decodedPath.startsWith("/root/") ->
                "/${decodedPath.removePrefix("/root/")}"
            decodedPath.startsWith("/cache/") ->
                File(context.cacheDir, decodedPath.removePrefix("/cache/")).absolutePath
            decodedPath.startsWith("/downloads/") ->
                File(File(context.cacheDir, "downloads"), decodedPath.removePrefix("/downloads/")).absolutePath
            decodedPath.startsWith("/share/") ->
                File(File(context.cacheDir, "share"), decodedPath.removePrefix("/share/")).absolutePath
            decodedPath.startsWith("/apk_parse_fallback/") ->
                File(
                    File(context.cacheDir, "apk_parse_fallback"),
                    decodedPath.removePrefix("/apk_parse_fallback/"),
                ).absolutePath
            decodedPath.startsWith("/external_cache/") ->
                context.externalCacheDir?.let { File(it, decodedPath.removePrefix("/external_cache/")).absolutePath }
            else -> null
        }
    }

    private fun queryPathColumns(context: Context, uri: Uri): String? {
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val colIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    if (colIdx != -1) {
                        val filePath = cursor.getString(colIdx)
                        if (!filePath.isNullOrBlank()) {
                            return filePath
                        }
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        MediaStore.MediaColumns.DISPLAY_NAME,
                    ),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val relIdx = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                        val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                        val relPath = if (relIdx != -1) cursor.getString(relIdx) else null
                        val name = if (nameIdx != -1) cursor.getString(nameIdx) else null
                        if (!relPath.isNullOrBlank() && !name.isNullOrBlank()) {
                            return File(
                                File(Environment.getExternalStorageDirectory(), relPath),
                                name,
                            ).absolutePath
                        }
                    }
                }
            }
        }

        return null
    }

    private fun queryMediaStorePathById(context: Context, mediaId: Long): String? {
        val collections = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
            }
            add(MediaStore.Files.getContentUri("external"))
        }
        val selection = "${MediaStore.MediaColumns._ID} = ?"
        val selectionArgs = arrayOf(mediaId.toString())

        for (collection in collections) {
            queryMediaStoreSinglePath(context, collection, selection, selectionArgs)?.let { return it }
        }
        return null
    }

    private fun queryMediaStoreSinglePath(
        context: Context,
        collection: Uri,
        selection: String,
        selectionArgs: Array<String>,
    ): String? {
        val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.DISPLAY_NAME,
            )
        } else {
            arrayOf(MediaStore.MediaColumns.DATA)
        }
        return runCatching {
            context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                extractPathFromCursor(cursor)
            }
        }.getOrNull()
    }

    private fun extractPathFromCursor(cursor: Cursor): String? {
        val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
        if (dataIdx != -1) {
            val data = cursor.getString(dataIdx)
            if (!data.isNullOrBlank()) return data
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relIdx = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val relPath = if (relIdx != -1) cursor.getString(relIdx) else null
            val name = if (nameIdx != -1) cursor.getString(nameIdx) else null
            if (!relPath.isNullOrBlank() && !name.isNullOrBlank()) {
                return File(File(Environment.getExternalStorageDirectory(), relPath), name).absolutePath
            }
        }
        return null
    }

    private fun resolveByDisplayNameAndSize(context: Context, uri: Uri): String? {
        var displayName: String? = null
        var fileSize: Long = -1L

        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx != -1) displayName = cursor.getString(nameIdx)
                    if (sizeIdx != -1 && !cursor.isNull(sizeIdx)) fileSize = cursor.getLong(sizeIdx)
                }
            }
        }

        val safeName = displayName?.trim()?.takeIf {
            it.isNotEmpty() && !it.contains('/') && !it.contains('\\') && !it.contains("..")
        } ?: return null

        val uriPrefix = readUriPrefix(context, uri)
        val candidates = LinkedHashSet<File>()

        // 1. Check the public Downloads directory directly
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val directDownload = File(downloadsDir, safeName)
        if (directDownload.isFile && (fileSize <= 0L || directDownload.length() == fileSize)) {
            candidates.add(directDownload)
        }

        // 2. Query MediaStore (Downloads first, then general Files) by DISPLAY_NAME (+ SIZE)
        val collections = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
            }
            add(MediaStore.Files.getContentUri("external"))
        }
        val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.RELATIVE_PATH,
                MediaStore.MediaColumns.DISPLAY_NAME,
            )
        } else {
            arrayOf(MediaStore.MediaColumns.DATA)
        }
        val selection = if (fileSize > 0L) {
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.SIZE} = ?"
        } else {
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
        }
        val selectionArgs = if (fileSize > 0L) {
            arrayOf(safeName, fileSize.toString())
        } else {
            arrayOf(safeName)
        }

        for (collection in collections) {
            runCatching {
                context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val path = extractPathFromCursor(cursor) ?: continue
                        val file = File(path)
                        if (file.isFile && (fileSize <= 0L || file.length() == fileSize)) {
                            candidates.add(file)
                        }
                    }
                }
            }
        }

        if (candidates.isEmpty()) return null

        // Prefer a candidate whose leading bytes match the source URI stream
        if (uriPrefix != null) {
            val matched = candidates.filter { file ->
                readFilePrefix(file)?.contentEquals(uriPrefix) == true
            }
            if (matched.size == 1) {
                return matched.first().absolutePath
            }
            // If multiple identical copies exist, prefer the one in Downloads
            if (matched.size > 1) {
                matched.firstOrNull { it.parentFile == downloadsDir }?.let { return it.absolutePath }
            }
            return null
        }

        // If the URI stream can no longer be read, only accept a single unambiguous size-verified match
        return if (candidates.size == 1 && fileSize > 0L) {
            candidates.first().absolutePath
        } else {
            null
        }
    }

    private fun readUriPrefix(context: Context, uri: Uri): ByteArray? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(VERIFY_PREFIX_BYTES)
            var total = 0
            while (total < buf.size) {
                val n = input.read(buf, total, buf.size - total)
                if (n <= 0) break
                total += n
            }
            if (total > 0) buf.copyOf(total) else null
        }
    }.getOrNull()

    private fun readFilePrefix(file: File): ByteArray? = runCatching {
        file.inputStream().use { input ->
            val buf = ByteArray(VERIFY_PREFIX_BYTES)
            var total = 0
            while (total < buf.size) {
                val n = input.read(buf, total, buf.size - total)
                if (n <= 0) break
                total += n
            }
            if (total > 0) buf.copyOf(total) else null
        }
    }.getOrNull()
}
