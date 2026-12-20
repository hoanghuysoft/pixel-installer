package com.techfox.pixelinstaller.presentation.install

import android.content.pm.PackageManager
import android.os.Build
import com.techfox.pixelinstaller.core.util.WatchAppCheck
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal object ApkScanCache {

    data class MetadataKey(
        val path: String,
        val sizeBytes: Long,
        val modifiedMillis: Long,
    )

    data class CachedApkMetadata(
        val packageName: String,
        val versionCode: Long,
        val versionName: String?,
        val isAndroidAutoSupported: Boolean,
        val isWearOsSupported: Boolean,
    )

    private val metadataCache = ConcurrentHashMap<MetadataKey, CachedApkMetadata>()

    @Volatile
    private var lastResults: List<FoundPackageFile> = emptyList()

    fun getMetadata(file: FoundPackageFile): CachedApkMetadata? {
        return metadataCache[MetadataKey(file.path, file.sizeBytes, file.modifiedMillis)]
    }

    fun putMetadata(file: FoundPackageFile, meta: CachedApkMetadata) {
        metadataCache[MetadataKey(file.path, file.sizeBytes, file.modifiedMillis)] = meta
    }

    fun saveResults(results: List<FoundPackageFile>) {
        lastResults = results
    }

    fun getValidCachedResults(installedVersions: Map<String, Long>): List<FoundPackageFile> {
        val snapshot = lastResults
        if (snapshot.isEmpty()) return emptyList()
        return snapshot.mapNotNull { entry ->
            if (!File(entry.path).exists()) return@mapNotNull null
            entry.copy(
                installState = computeInstallState(
                    packageName = entry.packageName,
                    versionCode = entry.versionCode,
                    installedVersions = installedVersions,
                ),
            )
        }
    }

    fun invalidatePaths(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val pathSet = paths.toSet()
        lastResults = lastResults.filterNot { it.path in pathSet || it.originalPath in pathSet }
        metadataCache.keys.removeAll { it.path in pathSet }
    }

    fun computeInstallState(
        packageName: String?,
        versionCode: Long?,
        installedVersions: Map<String, Long>,
    ): InstallState {
        if (packageName.isNullOrBlank() || versionCode == null) return InstallState.Unknown
        val installedCode = installedVersions[packageName]
        return when {
            installedCode == null -> InstallState.NotInstalled
            versionCode == installedCode -> InstallState.SameVersion
            versionCode > installedCode -> InstallState.Newer
            else -> InstallState.Older
        }
    }

    fun buildInstalledVersionMap(pm: PackageManager): Map<String, Long> {
        return runCatching {
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION") pm.getInstalledPackages(0)
            }
            HashMap<String, Long>(packages.size).apply {
                for (pkg in packages) {
                    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        pkg.longVersionCode
                    } else {
                        @Suppress("DEPRECATION") pkg.versionCode.toLong()
                    }
                    put(pkg.packageName, code)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun applyCachedMetadata(
        file: FoundPackageFile,
        installedVersions: Map<String, Long>?,
    ): FoundPackageFile {
        if (file.extension != "apk" || installedVersions == null) return file
        val cached = getMetadata(file) ?: return file
        return file.copy(
            packageName = cached.packageName,
            versionCode = cached.versionCode,
            versionName = cached.versionName,
            installState = computeInstallState(
                cached.packageName,
                cached.versionCode,
                installedVersions,
            ),
            isAndroidAutoSupported = cached.isAndroidAutoSupported,
            isWearOsSupported = cached.isWearOsSupported,
        )
    }

    fun enrichWithPackageInfo(
        pm: PackageManager,
        file: FoundPackageFile,
        installedVersions: Map<String, Long>,
    ): FoundPackageFile {
        getMetadata(file)?.let { cached ->
            return file.copy(
                packageName = cached.packageName,
                versionCode = cached.versionCode,
                versionName = cached.versionName,
                installState = computeInstallState(
                    cached.packageName,
                    cached.versionCode,
                    installedVersions,
                ),
                isAndroidAutoSupported = cached.isAndroidAutoSupported,
                isWearOsSupported = cached.isWearOsSupported,
            )
        }

        val archive = runCatching {
            val flags = PackageManager.GET_CONFIGURATIONS or
                PackageManager.GET_SERVICES or
                PackageManager.GET_META_DATA
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(file.path, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION") pm.getPackageArchiveInfo(file.path, flags)
            }
        }.getOrNull() ?: return file

        val pkgName = archive.packageName.takeIf { it.isNotBlank() } ?: return file
        val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            @Suppress("DEPRECATION") archive.versionCode.toLong()
        }

        val hasCarService = archive.services?.any { service ->
            service.name.contains("MediaBrowserService", ignoreCase = true) ||
                service.name.contains("CarAppService", ignoreCase = true) ||
                service.name.contains("CarService", ignoreCase = true)
        } == true
        val hasCarMeta = archive.applicationInfo?.metaData
            ?.containsKey("com.google.android.gms.car.application") == true
        val isAa = hasCarService || hasCarMeta
        val isWear = archive.reqFeatures?.any { it.name == WatchAppCheck.WATCH_FEATURE } == true

        val meta = CachedApkMetadata(
            packageName = pkgName,
            versionCode = archiveCode,
            versionName = archive.versionName,
            isAndroidAutoSupported = isAa,
            isWearOsSupported = isWear,
        )
        putMetadata(file, meta)

        return file.copy(
            packageName = pkgName,
            versionCode = archiveCode,
            versionName = archive.versionName,
            installState = computeInstallState(pkgName, archiveCode, installedVersions),
            isAndroidAutoSupported = isAa,
            isWearOsSupported = isWear,
        )
    }
}
