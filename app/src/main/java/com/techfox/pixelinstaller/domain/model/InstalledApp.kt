package com.techfox.pixelinstaller.domain.model

data class InstalledApp(
    val packageName: String,
    val appName: String,
    /** Alternate label (e.g. English) used for cross-locale search when app UI uses another language. */
    val alternateAppName: String? = null,
    val versionName: String,
    val versionCode: Long = 0L,
    val isSystemApp: Boolean,
    /** Total APK size on disk (base + splits), bytes. 0 if unknown. */
    val sizeBytes: Long = 0L,
    /** Total storage used by the app (app + user data + cache via StorageStatsManager), bytes. 0 if unavailable. */
    val totalStorageBytes: Long = 0L,
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
    val is32BitOnly: Boolean = false,
    /** First install time, epoch ms. 0 if unknown. */
    val installedAt: Long = 0L,
    /** Last update (re-install / upgrade) time, epoch ms. 0 if unknown. */
    val lastUpdatedAt: Long = 0L,
    /** Last time the app was used (UsageStatsManager). 0 if unknown or no permission. */
    val lastUsedAt: Long = 0L,
    /** True when the install has split APKs (`splitSourceDirs` non-empty). */
    val hasSplits: Boolean = false,
    /** Mirror of [android.content.pm.ApplicationInfo.enabled]. False after `pm disable`. */
    val enabled: Boolean = true,
    /**
     * The package that registered as the installer for this app, if known. Examples:
     * `com.android.vending` (Play), `org.fdroid.fdroid`, `com.aurora.store`. Null on
     * sideload, unknown, or platform pre-installed apps.
     */
    val installerPackage: String? = null,
    /** Package that initiated the installation request (Android 11+). */
    val initiatingPackage: String? = null,
    /** Package from which the install originated (Android 11+). */
    val originatingPackage: String? = null,
    /** Whether the app declares Android Auto compatibility (MediaBrowserService, CarAppService, etc.). */
    val isAndroidAutoSupported: Boolean = false,
) {
    /** Whole app storage size when available from StorageStatsManager, otherwise APK size on disk. */
    val displaySizeBytes: Long
        get() = if (totalStorageBytes > 0L) totalStorageBytes else sizeBytes
}
