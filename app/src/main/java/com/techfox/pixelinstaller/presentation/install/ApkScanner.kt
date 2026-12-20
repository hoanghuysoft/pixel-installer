package com.techfox.pixelinstaller.presentation.install

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.techfox.pixelinstaller.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * State of a found APK relative to what's currently installed on the device.
 * Drives the chip tag shown next to each scan result.
 */
enum class InstallState {
    /** Couldn't determine — typically split-bundle archives we don't unpack during scan. */
    Unknown,
    /** Package isn't installed on this device. */
    NotInstalled,
    /** Same versionCode is already installed (re-install / no-op upgrade). */
    SameVersion,
    /** APK is older than what's installed (would be a downgrade). */
    Older,
    /** APK is newer than what's installed (would be an update). */
    Newer,
}

data class FoundPackageFile(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val modifiedMillis: Long,
    val extension: String,
    /** Parsed from the APK archive at scan time; null for split bundles or parse failures. */
    val packageName: String? = null,
    val versionCode: Long? = null,
    val versionName: String? = null,
    val installState: InstallState = InstallState.Unknown,
    val isAndroidAutoSupported: Boolean = false,
    val isWearOsSupported: Boolean = false,
    val originalPath: String? = null,
)

object ApkScanner {

    private const val EMIT_THROTTLE_MS = 150L
    private const val ENRICH_EMIT_THROTTLE_MS = 180L
    private const val MAX_WALK_PARALLELISM = 4
    private const val MAX_ENRICH_PARALLELISM = 8

    private val SUPPORTED_EXTENSIONS = setOf("apk", "apks", "xapk", "apkm", "apk+")

    private val PRIORITY_DIR_NAMES = setOf(
        "download", "downloads", "telegram", "whatsapp", "documents",
        "apk", "apks", "backup", "backups",
    )

    private val IGNORED_DIR_NAMES = setOf(
        "android", "dcim", "pictures", "movies", "music", "podcasts",
        "alarms", "ringtones", "notifications", "audiobooks",
        ".thumbnails", "cache", ".cache", ".git",
    )

    private fun isExcludedDir(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith(".") || lower == "android" || lower in IGNORED_DIR_NAMES
    }

    fun hasAllFilesAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun buildGrantIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = "package:${context.packageName}".toUri()
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${context.packageName}".toUri()
            }
        }
    }

    internal fun buildInstalledVersionMap(pm: PackageManager): Map<String, Long> =
        ApkScanCache.buildInstalledVersionMap(pm)

    /**
     * Fast, lightweight scan for the Install screen's "Recent APKs" section.
     * Queries MediaStore plus shallow Downloads, then enriches only the newest [limit] files.
     */
    suspend fun scanRecent(
        context: Context,
        limit: Int = 5,
    ): List<FoundPackageFile> = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess(context)) return@withContext emptyList()
        val foundMap = ConcurrentHashMap<String, FoundPackageFile>()
        scanMediaStore(context).forEach { foundMap[it.path] = it }
        scanDownloadsShallow(foundMap)

        val newest = foundMap.values
            .filter { File(it.path).exists() }
            .sortedByDescending { it.modifiedMillis }
            .take(limit)

        val pm = context.packageManager
        val installedVersions = buildInstalledVersionMap(pm)
        newest.map { file ->
            if (file.extension == "apk") ApkScanCache.enrichWithPackageInfo(pm, file, installedVersions) else file
        }
    }

    suspend fun scan(
        context: Context,
        onProgress: (status: String, foundCount: Int, progress: Float?) -> Unit = { _, _, _ -> },
    ): List<FoundPackageFile> = scanProgressive(context) { files, status, progress, _ ->
        if (status != null) {
            onProgress(status, files.size, progress)
        }
    }

    suspend fun scanProgressive(
        context: Context,
        onUpdate: (files: List<FoundPackageFile>, status: String?, progress: Float?, isDone: Boolean) -> Unit,
    ): List<FoundPackageFile> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val installedVersions = buildInstalledVersionMap(pm)
        val lastEmitMs = AtomicLong(0L)

        // Phase 0: Emit instant cached results if available
        val cached = ApkScanCache.getValidCachedResults(installedVersions)
        if (cached.isNotEmpty()) {
            onUpdate(cached, context.getString(R.string.find_auto_scanning_mediastore), 0.05f, false)
        }

        // Phase 1: Fast path — MediaStore + shallow Download/
        val foundMap = ConcurrentHashMap<String, FoundPackageFile>()
        scanMediaStore(context).forEach { raw ->
            foundMap[raw.path] = applyCachedMetadata(raw, installedVersions)
        }
        scanDownloadsShallow(foundMap, installedVersions)

        if (foundMap.isNotEmpty() || cached.isEmpty()) {
            val fastSnapshot = snapshotSorted(foundMap)
            lastEmitMs.set(System.currentTimeMillis())
            onUpdate(fastSnapshot, context.getString(R.string.find_auto_scanning_storage), 0.20f, false)
        }

        // Phase 2: Parallel prioritized disk walk
        val roots = collectVolumeRoots(context)
        val walkTasks = buildList<Pair<File, Int>> {
            for (root in roots) {
                root.listFiles { f -> f.isFile }?.forEach { file ->
                    addIfPackageFile(file, foundMap, installedVersions)
                }
                root.listFiles { f -> f.isDirectory && !isExcludedDir(f.name) }
                    ?.sortedBy { if (it.name.lowercase() in PRIORITY_DIR_NAMES) 0 else 1 }
                    ?.forEach { dir -> add(dir to 1) }
                val androidMedia = File(root, "Android/media")
                if (androidMedia.exists() && androidMedia.canRead()) {
                    add(androidMedia to 0)
                }
            }
        }

        val totalTasks = walkTasks.size.coerceAtLeast(1)
        val completedDirs = AtomicInteger(0)
        val foundNew = AtomicBoolean(false)
        val walkDispatcher = Dispatchers.IO.limitedParallelism(MAX_WALK_PARALLELISM)

        coroutineScope {
            walkTasks.map { (dir, startDepth) ->
                async(walkDispatcher) {
                    currentCoroutineContext().ensureActive()
                    val maxDepth = if (startDepth == 0) 5 else 6
                    scanRecursive(dir, foundMap, installedVersions, startDepth, maxDepth, foundNew)
                    val done = completedDirs.incrementAndGet()
                    val now = System.currentTimeMillis()
                    val prev = lastEmitMs.get()
                    if (now - prev >= EMIT_THROTTLE_MS && lastEmitMs.compareAndSet(prev, now)) {
                        val progress = 0.20f + 0.35f * (done.toFloat() / totalTasks)
                        val shouldSendFiles = foundNew.getAndSet(false)
                        if (shouldSendFiles || done == totalTasks) {
                            onUpdate(
                                snapshotSorted(foundMap),
                                context.getString(R.string.find_auto_scanning_folder, dir.name),
                                progress,
                                false,
                            )
                        }
                    }
                }
            }.awaitAll()
        }

        // Phase 3: Parallel cache-first enrichment
        val toEnrich = foundMap.values.filter { it.extension == "apk" && it.packageName == null }
        if (toEnrich.isNotEmpty()) {
            val enrichTotal = toEnrich.size
            val enrichDone = AtomicInteger(0)
            val enrichDispatcher = Dispatchers.IO.limitedParallelism(MAX_ENRICH_PARALLELISM)
            val enrichStatus = context.getString(R.string.find_auto_scanning_enrich, 0, enrichTotal)
            onUpdate(snapshotSorted(foundMap), enrichStatus, 0.55f, false)

            coroutineScope {
                toEnrich.map { file ->
                    async(enrichDispatcher) {
                        currentCoroutineContext().ensureActive()
                        val enriched = ApkScanCache.enrichWithPackageInfo(pm, file, installedVersions)
                        foundMap[file.path] = enriched
                        val done = enrichDone.incrementAndGet()
                        val now = System.currentTimeMillis()
                        val prev = lastEmitMs.get()
                        if (now - prev >= ENRICH_EMIT_THROTTLE_MS && lastEmitMs.compareAndSet(prev, now)) {
                            val progress = 0.55f + 0.43f * (done.toFloat() / enrichTotal)
                            onUpdate(
                                snapshotSorted(foundMap),
                                context.getString(R.string.find_auto_scanning_enrich, done, enrichTotal),
                                progress,
                                false,
                            )
                        }
                    }
                }.awaitAll()
            }
        }

        // Phase 4: Finalize
        val finalList = snapshotSorted(foundMap)
        ApkScanCache.saveResults(finalList)
        onUpdate(finalList, null, 1.0f, true)
        finalList
    }

    private fun snapshotSorted(map: ConcurrentHashMap<String, FoundPackageFile>): List<FoundPackageFile> {
        return map.values.sortedByDescending { it.modifiedMillis }
    }

    private fun scanDownloadsShallow(
        out: ConcurrentHashMap<String, FoundPackageFile>,
        installedVersions: Map<String, Long>? = null,
    ) {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (downloadDir == null || !downloadDir.exists() || !downloadDir.canRead()) return
        downloadDir.listFiles()?.forEach { child ->
            if (child.isFile) {
                addIfPackageFile(child, out, installedVersions)
            } else if (child.isDirectory && !isExcludedDir(child.name)) {
                child.listFiles()?.forEach { nested ->
                    if (nested.isFile) addIfPackageFile(nested, out, installedVersions)
                }
            }
        }
    }

    private fun applyCachedMetadata(
        file: FoundPackageFile,
        installedVersions: Map<String, Long>?,
    ): FoundPackageFile = ApkScanCache.applyCachedMetadata(file, installedVersions)

    private fun scanMediaStore(context: Context): List<FoundPackageFile> {
        val out = mutableListOf<FoundPackageFile>()
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
        )
        val nameCol = MediaStore.Files.FileColumns.DISPLAY_NAME
        val selection = SUPPORTED_EXTENSIONS.joinToString(" OR ") { "$nameCol LIKE '%.$it'" }
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

        try {
            context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val dataIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val nameIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val dateIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val path = if (dataIdx != -1) cursor.getString(dataIdx) else null
                    if (path.isNullOrBlank()) continue
                    val file = File(path)
                    if (!file.exists() || !file.canRead()) continue

                    val name = if (nameIdx != -1) cursor.getString(nameIdx) ?: file.name else file.name
                    val size = if (sizeIdx != -1) cursor.getLong(sizeIdx) else file.length()
                    val modifiedSec = if (dateIdx != -1) cursor.getLong(dateIdx) else 0L
                    val modifiedMillis = if (modifiedSec > 0L) modifiedSec * 1000L else file.lastModified()
                    val ext = file.extension.lowercase()

                    if (ext in SUPPORTED_EXTENSIONS) {
                        out.add(
                            FoundPackageFile(
                                path = file.absolutePath,
                                name = name,
                                sizeBytes = if (size > 0L) size else file.length(),
                                modifiedMillis = modifiedMillis,
                                extension = ext,
                            ),
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Timber.w(e, "MediaStore package query failed")
        }
        return out
    }

    private fun addIfPackageFile(
        file: File,
        out: ConcurrentHashMap<String, FoundPackageFile>,
        installedVersions: Map<String, Long>? = null,
        foundNew: AtomicBoolean? = null,
    ) {
        val ext = file.extension.lowercase()
        if (ext !in SUPPORTED_EXTENSIONS) return
        val path = file.absolutePath
        if (out.containsKey(path)) return
        val raw = FoundPackageFile(
            path = path,
            name = file.name,
            sizeBytes = file.length(),
            modifiedMillis = file.lastModified(),
            extension = ext,
        )
        val entry = applyCachedMetadata(raw, installedVersions)
        if (out.putIfAbsent(path, entry) == null) {
            foundNew?.set(true)
        }
    }

    private fun collectVolumeRoots(context: Context): List<File> {
        val out = LinkedHashSet<File>()
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (sm != null) {
            for (vol in sm.storageVolumes) {
                val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    vol.directory
                } else if (vol.isPrimary) {
                    Environment.getExternalStorageDirectory()
                } else {
                    null
                }
                if (dir != null && dir.exists() && dir.canRead()) out.add(dir)
            }
        }

        val externalDirs = ContextCompat.getExternalFilesDirs(context, null)
        for (dir in externalDirs) {
            if (dir != null) {
                val rootPath = dir.absolutePath.substringBefore("/Android/data/")
                val rootDir = File(rootPath)
                if (rootDir.exists() && rootDir.canRead()) {
                    out.add(rootDir)
                }
            }
        }

        if (out.isEmpty()) {
            Environment.getExternalStorageDirectory()
                ?.takeIf { it.exists() && it.canRead() }
                ?.let { out.add(it) }
        }
        return out.toList()
    }

    private suspend fun scanRecursive(
        dir: File,
        out: ConcurrentHashMap<String, FoundPackageFile>,
        installedVersions: Map<String, Long>,
        depth: Int,
        maxDepth: Int,
        foundNew: AtomicBoolean,
    ) {
        currentCoroutineContext().ensureActive()
        if (depth > maxDepth) return
        if (!dir.exists() || !dir.canRead()) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            currentCoroutineContext().ensureActive()
            if (child.isDirectory) {
                val name = child.name
                if (name.startsWith(".")) continue
                if (depth == 0 && name.equals("Android", ignoreCase = true)) continue
                if (name.lowercase() in IGNORED_DIR_NAMES) continue
                scanRecursive(child, out, installedVersions, depth + 1, maxDepth, foundNew)
            } else {
                addIfPackageFile(child, out, installedVersions, foundNew)
            }
        }
    }
}
