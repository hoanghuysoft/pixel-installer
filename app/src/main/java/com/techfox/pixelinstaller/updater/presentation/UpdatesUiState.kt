package com.techfox.pixelinstaller.updater.presentation

import com.techfox.pixelinstaller.core.network.ai.AiProviderConfig
import com.techfox.pixelinstaller.updater.domain.model.TrackedApp
import com.techfox.pixelinstaller.updater.domain.radar.CommunityRadarAppUpdate
import com.techfox.pixelinstaller.updater.domain.radar.CommunityRadarLimits

enum class AppSortOption {
    NAME_ASC,
    NAME_DESC,
    UPDATES_FIRST,
    LAST_CHECKED,
}

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val isTracked: Boolean = false,
)

data class AppDownloadProgress(
    val packageName: String,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
) {
    val bytesText: String
        get() = if (totalBytes > 0) {
            "${com.techfox.pixelinstaller.updater.presentation.util.InstallerUtils.formatBytes(bytesDownloaded)} / ${com.techfox.pixelinstaller.updater.presentation.util.InstallerUtils.formatBytes(totalBytes)}"
        } else if (bytesDownloaded > 0) {
            com.techfox.pixelinstaller.updater.presentation.util.InstallerUtils.formatBytes(bytesDownloaded)
        } else {
            ""
        }
}

data class UpdatesUiState(
    val trackedApps: List<TrackedApp> = emptyList(),
    val isLoading: Boolean = true,
    val isChecking: Boolean = false,
    val isAdding: Boolean = false,
    val isUpdatingAll: Boolean = false,
    val downloadProgressMap: Map<String, AppDownloadProgress> = emptyMap(),
    val searchQuery: String = "",
    val selectedCategory: String? = CATEGORY_INSTALLED,
    val sortOption: AppSortOption = AppSortOption.UPDATES_FIRST,
    val selectedAppForDetail: TrackedApp? = null,
    val error: String? = null,
    val showAddDialog: Boolean = false,
    val showAppPickerDialog: Boolean = false,
    val showSourceTokensDialog: Boolean = false,
    val githubToken: String = "",
    val gitlabToken: String = "",
    val codebergToken: String = "",
    val installedApps: List<InstalledAppItem> = emptyList(),
    val isLoadingInstalledApps: Boolean = false,
    val checkingPackageNames: Set<String> = emptySet(),
    val checkingProgress: Pair<Int, Int>? = null,
    val radarUpdates: List<CommunityRadarAppUpdate> = emptyList(),
    val isScanningRadar: Boolean = false,
    val hasScannedRadar: Boolean = false,
    val totalSideloadedCount: Int = 0,
    val checkedSideloadedCount: Int = 0,
    val hasRadarProAccess: Boolean = false,
    val radarTierMaxApps: Int = CommunityRadarLimits.FREE_MAX_APPS,
    val aiConfig: AiProviderConfig = AiProviderConfig(),
    val changelogAiStates: Map<String, ChangelogAiEntry> = emptyMap(),
    /** Packages added during the current session, ordered newest-first for top-pinning + dot badge. */
    val recentlyAddedPackages: List<String> = emptyList(),
    val showUpdateSettingsDialog: Boolean = false,
    val autoCheckIntervalHours: Long = com.techfox.pixelinstaller.updater.worker.PeriodicUpdateCheckWorker.DEFAULT_INTERVAL_HOURS,
    val autoCheckWifiOnly: Boolean = false,
    val updateNotificationsEnabled: Boolean = true,
    val lastSuccessfulCheckAt: Long = 0L,
    val nextScheduledCheckAt: Long? = null,
) {
    fun changelogAiEntryFor(app: TrackedApp): ChangelogAiEntry =
        changelogAiStates[changelogCacheKey(app)] ?: ChangelogAiEntry()

    val downloadingPackage: String?
        get() = downloadProgressMap.keys.firstOrNull()

    val downloadProgress: Float
        get() = downloadProgressMap.values.firstOrNull()?.progress ?: 0f

    val downloadBytesText: String?
        get() = downloadProgressMap.values.firstOrNull()?.bytesText

    val updateCount: Int
        get() = trackedApps.count { it.hasUpdate }

    val installedCount: Int
        get() = trackedApps.count { it.isInstalled }

    val notInstalledCount: Int
        get() = trackedApps.count { !it.isInstalled }

    val categories: List<String>
        get() = trackedApps.mapNotNull { it.category?.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedBy { it.lowercase() }

    /** Filtered list for one tab's category, so each pager page shows its own list. */
    fun filteredAppsFor(category: String?): List<TrackedApp> {
        val base = trackedApps.filter { app ->
            val matchesSearch = searchQuery.isBlank() ||
                app.appName.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)

            val matchesCategory = when (category) {
                null -> true
                CATEGORY_INSTALLED -> app.isInstalled
                CATEGORY_NOT_INSTALLED -> !app.isInstalled
                CATEGORY_UPDATES -> app.hasUpdate
                else -> app.category?.equals(category, ignoreCase = true) == true
            }

            matchesSearch && matchesCategory
        }

        val sorted = when (sortOption) {
            AppSortOption.NAME_ASC -> base.sortedBy { it.appName.lowercase() }
            AppSortOption.NAME_DESC -> base.sortedByDescending { it.appName.lowercase() }
            AppSortOption.UPDATES_FIRST -> base.sortedWith(
                compareByDescending<TrackedApp> { it.hasUpdate }
                    .thenBy { it.appName.lowercase() }
            )
            AppSortOption.LAST_CHECKED -> base.sortedByDescending { it.lastCheckedAt }
        }

        if (recentlyAddedPackages.isEmpty()) return sorted
        return sorted.sortedBy { app ->
            val idx = recentlyAddedPackages.indexOf(app.packageName)
            if (idx >= 0) idx else Int.MAX_VALUE
        }
    }

    val filteredApps: List<TrackedApp>
        get() = filteredAppsFor(selectedCategory)

    companion object {
        const val CATEGORY_INSTALLED = "__INSTALLED_ONLY__"
        const val CATEGORY_NOT_INSTALLED = "__NOT_INSTALLED_ONLY__"
        const val CATEGORY_UPDATES = "__UPDATES_ONLY__"
    }
}
