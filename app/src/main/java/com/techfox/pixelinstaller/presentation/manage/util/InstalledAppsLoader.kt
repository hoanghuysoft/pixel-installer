package com.techfox.pixelinstaller.presentation.manage.util

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Process
import com.techfox.pixelinstaller.domain.model.InstalledApp
import com.techfox.pixelinstaller.util.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

object InstalledAppsLoader {

    private const val MAX_LOAD_PARALLELISM = 8
    private const val CAR_APP_META_KEY = "com.google.android.gms.car.application"

    @Volatile
    private var cachedApps: List<InstalledApp> = emptyList()

    fun getCachedApps(): List<InstalledApp> = cachedApps

    fun removeCachedPackage(packageName: String) {
        val current = cachedApps
        if (current.isEmpty()) return
        cachedApps = current.filterNot { it.packageName == packageName }
    }

    suspend fun loadInstalledApps(context: Context): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager

        val baseMatchFlags: Long = (
            PackageManager.MATCH_DISABLED_COMPONENTS or
                PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS
            ).toLong() or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            PackageManager.MATCH_ARCHIVED_PACKAGES
        } else {
            0L
        }
        val packages: List<PackageInfo> = runCatching {
            val flags = PackageManager.GET_META_DATA.toLong() or baseMatchFlags
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(flags.toInt())
            }
        }.getOrElse {
            // Fallback without GET_META_DATA in case a device hits TransactionTooLargeException.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(baseMatchFlags))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(baseMatchFlags.toInt())
            }
        }.distinctBy { it.packageName }

        // Last-used lookup: single batch query over the past year
        val hasUsageAccess = ManageUsageStatsHelper.hasUsageAccess(context)
        val lastUsedMap = if (hasUsageAccess) ManageUsageStatsHelper.queryLastUsedMap(context) else emptyMap()
        val storageStatsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(StorageStatsManager::class.java)
        } else {
            null
        }
        val myUserHandle = Process.myUserHandle()
        val selfPackageName = context.packageName
        val storagePermissionDenied = AtomicBoolean(false)
        val isEnglishLocale = LocaleHelper.getEffectiveLocale(context).language.equals("en", ignoreCase = true)

        // Batch query for Android Auto services — single batch query for all apps
        val autoServicePackages: Set<String> = runCatching {
            val mediaIntent = Intent("android.media.browse.MediaBrowserService")
            val carAppIntent = Intent("androidx.car.app.CarAppService")
            val mediaList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(mediaIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(mediaIntent, 0)
            }
            val carList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(carAppIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(carAppIntent, 0)
            }
            (mediaList.mapNotNull { it.serviceInfo?.packageName } +
                carList.mapNotNull { it.serviceInfo?.packageName }).toSet()
        }.getOrDefault(emptySet())

        val loadDispatcher = Dispatchers.IO.limitedParallelism(MAX_LOAD_PARALLELISM)
        val result = coroutineScope {
            packages.mapNotNull { pkgInfo ->
                val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
                async(loadDispatcher) {
                    val pkgName = pkgInfo.packageName
                    val sourceDir = appInfo.sourceDir
                    val baseSize = if (!sourceDir.isNullOrBlank()) {
                        runCatching { File(sourceDir).length() }.getOrDefault(0L)
                    } else 0L
                    val splitsSize = appInfo.splitSourceDirs?.sumOf { path ->
                        runCatching { File(path).length() }.getOrDefault(0L)
                    } ?: 0L

                    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        pkgInfo.longVersionCode
                    } else {
                        @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
                    }
                    val nativeLibName = appInfo.nativeLibraryDir?.let { File(it).name.lowercase() }
                    val is32BitOnly = nativeLibName == "arm" || nativeLibName == "x86"

                    var installer: String? = null
                    var initiating: String? = null
                    var originating: String? = null
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val sourceInfo = pm.getInstallSourceInfo(pkgName)
                            installer = sourceInfo.installingPackageName
                            initiating = sourceInfo.initiatingPackageName
                            originating = sourceInfo.originatingPackageName
                        } else {
                            @Suppress("DEPRECATION")
                            installer = pm.getInstallerPackageName(pkgName)
                        }
                    } catch (_: Exception) {
                        // Ignore install source lookup failures on restricted/system packages.
                    }

                    val hasCarMeta = appInfo.metaData?.containsKey(CAR_APP_META_KEY) == true
                    val isAaSupported = autoServicePackages.contains(pkgName) || hasCarMeta

                    val enabledSetting = runCatching { pm.getApplicationEnabledSetting(pkgName) }
                        .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
                    val isTrulyDisabled =
                        enabledSetting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                            enabledSetting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
                            (!appInfo.enabled && enabledSetting != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED)

                    val isSelf = pkgName == selfPackageName
                    val totalStorageBytes = if (
                        storageStatsManager != null &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        (isSelf || !storagePermissionDenied.get())
                    ) {
                        val queried = ManageUsageStatsHelper.queryTotalStorageBytesOrDenied(
                            ssm = storageStatsManager,
                            packageName = pkgName,
                            storageUuid = appInfo.storageUuid,
                            userHandle = myUserHandle,
                        )
                        if (queried == -1L) {
                            if (!isSelf) storagePermissionDenied.set(true)
                            0L
                        } else {
                            queried
                        }
                    } else {
                        0L
                    }
                    val appLabel = runCatching { appInfo.loadLabel(pm).toString() }
                        .getOrDefault(pkgName)
                        .ifBlank { pkgName }
                    val alternateAppName = loadAlternateEnglishLabel(
                        context = context,
                        appInfo = appInfo,
                        primaryLabel = appLabel,
                        isEnglishLocale = isEnglishLocale,
                    )

                    val systemMask = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
                    InstalledApp(
                        packageName = pkgName,
                        appName = appLabel,
                        alternateAppName = alternateAppName,
                        versionName = pkgInfo.versionName ?: "",
                        versionCode = versionCode,
                        isSystemApp = (appInfo.flags and systemMask) != 0,
                        sizeBytes = baseSize + splitsSize,
                        totalStorageBytes = totalStorageBytes,
                        minSdk = appInfo.minSdkVersion,
                        targetSdk = appInfo.targetSdkVersion,
                        is32BitOnly = is32BitOnly,
                        installedAt = pkgInfo.firstInstallTime,
                        lastUpdatedAt = pkgInfo.lastUpdateTime,
                        lastUsedAt = lastUsedMap[pkgName] ?: 0L,
                        hasSplits = !appInfo.splitSourceDirs.isNullOrEmpty(),
                        enabled = !isTrulyDisabled,
                        installerPackage = installer,
                        initiatingPackage = initiating,
                        originatingPackage = originating,
                        isAndroidAutoSupported = isAaSupported,
                    )
                }
            }.awaitAll()
        }

        cachedApps = result
        result
    }

    private fun loadAlternateEnglishLabel(
        context: Context,
        appInfo: ApplicationInfo,
        primaryLabel: String,
        isEnglishLocale: Boolean,
    ): String? {
        if (isEnglishLocale || appInfo.labelRes == 0) return null
        return runCatching {
            val pkgContext = context.createPackageContext(appInfo.packageName, 0)
            val enConfig = Configuration(pkgContext.resources.configuration).apply {
                setLocale(Locale.ENGLISH)
            }
            val enLabel = pkgContext.createConfigurationContext(enConfig).getString(appInfo.labelRes).trim()
            enLabel.takeIf { it.isNotEmpty() && !it.equals(primaryLabel, ignoreCase = true) }
        }.getOrNull()
    }
}
