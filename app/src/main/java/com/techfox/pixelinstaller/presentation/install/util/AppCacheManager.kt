package com.techfox.pixelinstaller.presentation.install.util

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages local application cache and provides staging for external package URIs.
 *
 * Incoming content URIs from third-party apps (e.g. Telegram, WhatsApp, file managers)
 * have transient permissions that are revoked by the Android OS as soon as the receiving
 * Activity terminates. Staging them in [EXTERNAL_APKS_DIR] keeps the package accessible
 * to background installer sessions (Ackpine / Shizuku / Dhizuku / Root).
 */
object AppCacheManager {

    private const val EXTERNAL_APKS_DIR = "external_apks"
    private const val STAGED_MAX_AGE_MS = 2 * 60 * 60 * 1000L // 2 hours

    data class StagedSource(val originalUri: Uri, val resolvedPath: String?)

    // Maps staged cache file path -> original external source URI and resolved path (when available)
    // so delete-after-install can try both the content URI and direct filesystem path.
    private val stagedToSource = ConcurrentHashMap<String, StagedSource>()

    fun resolveStagedSource(uri: Uri): StagedSource? {
        if (uri.scheme != ContentResolver.SCHEME_FILE) return null
        val path = uri.path ?: return null
        return stagedToSource[path]
    }

    fun resolveOriginalSourceForStaged(uri: Uri): Uri? = resolveStagedSource(uri)?.originalUri

    fun forgetStagedSource(uri: Uri) {
        if (uri.scheme == ContentResolver.SCHEME_FILE) {
            uri.path?.let { stagedToSource.remove(it) }
        }
    }

    /**
     * Deletes a staged copy inside [EXTERNAL_APKS_DIR] only (never touches the user's source file).
     * Strictly guards canonical path so user files outside [EXTERNAL_APKS_DIR] are never deleted.
     */
    fun deleteStagedCopyOnly(context: Context, uri: Uri) {
        if (uri.scheme != ContentResolver.SCHEME_FILE) return
        val rawPath = uri.path?.takeIf { it.isNotBlank() } ?: return
        runCatching {
            val stagedRoot = File(context.cacheDir, EXTERNAL_APKS_DIR).canonicalPath + File.separator
            val target = File(rawPath)
            if (target.canonicalPath.startsWith(stagedRoot)) {
                target.delete()
                stagedToSource.remove(target.absolutePath)
                stagedToSource.remove(rawPath)
            }
        }.onFailure {
            Timber.w(it, "Failed to delete staged cache copy: $rawPath")
        }
    }

    /**
     * Stages an external content URI into the app's internal cache directory.
     * Returns a [Uri] with `file` scheme pointing to the cached file, or null if staging failed.
     */
    suspend fun stageExternalUri(context: Context, uri: Uri, displayName: String): Uri? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, EXTERNAL_APKS_DIR).apply { mkdirs() }
            pruneOldStagedFiles(dir)

            val rawExt = displayName.substringAfterLast('.', "").lowercase()
            val ext = if (PackageFileFilter.isSupportedExtension(rawExt)) rawExt else "apk"
            val safeBaseName = (if (rawExt == ext) displayName.substringBeforeLast('.') else displayName)
                .ifBlank { "package" }
                .replace(Regex("[/\\\\:*?\"<>|]"), "_")
                .take(40)
            val dst = File(dir, "staged_${System.currentTimeMillis()}_$safeBaseName.$ext")

            // Resolve real external file path while we still hold transient read permission on `uri`,
            // while keeping the original content:// URI so DocumentsContract/MediaStore deletion still works.
            // If it's already directly readable on disk, avoid duplicating it into cacheDir (issue #244).
            val resolvedPath = com.techfox.pixelinstaller.core.util.SourceFileDeleter.resolveFilePathFromUri(context, uri)
            if (resolvedPath != null) {
                val direct = File(resolvedPath)
                if (direct.exists() && direct.isFile && direct.canRead()) {
                    return@withContext Uri.fromFile(direct)
                }
            }

            context.contentResolver.openInputStream(uri)?.use { input ->
                dst.outputStream().use { output -> input.copyTo(output, bufferSize = 128 * 1024) }
            } ?: return@withContext null

            stagedToSource[dst.absolutePath] = StagedSource(originalUri = uri, resolvedPath = resolvedPath)
            Timber.d("Staged external URI $uri -> ${dst.absolutePath} (resolvedPath=$resolvedPath)")

            Uri.fromFile(dst)
        } catch (e: Exception) {
            Timber.e(e, "Failed to stage external content URI: $uri")
            null
        }
    }

    /**
     * Calculates total cached bytes in internal and external cache directories.
     */
    fun getCacheSizeBytes(context: Context): Long {
        var size = 0L
        runCatching {
            context.cacheDir?.let { size += getFolderSize(it) }
            context.externalCacheDir?.let { size += getFolderSize(it) }
        }
        return size
    }

    /**
     * Clears all temporary files in internal and external cache directories.
     * Returns the total number of bytes freed.
     */
    suspend fun clearCache(context: Context): Long = withContext(Dispatchers.IO) {
        val initialSize = getCacheSizeBytes(context)
        runCatching {
            context.cacheDir?.listFiles()?.forEach { file ->
                file.deleteRecursively()
            }
            context.externalCacheDir?.listFiles()?.forEach { file ->
                file.deleteRecursively()
            }
        }.onFailure {
            Timber.e(it, "Error while clearing application cache")
        }
        val finalSize = getCacheSizeBytes(context)
        (initialSize - finalSize).coerceAtLeast(0L)
    }

    private fun getFolderSize(file: File): Long {
        var size = 0L
        if (file.isDirectory) {
            file.listFiles()?.forEach { size += getFolderSize(it) }
        } else {
            size += file.length()
        }
        return size
    }

    private fun pruneOldStagedFiles(dir: File) {
        val now = System.currentTimeMillis()
        dir.listFiles()?.forEach { file ->
            if (now - file.lastModified() > STAGED_MAX_AGE_MS) {
                file.deleteRecursively()
            }
        }
    }
}
