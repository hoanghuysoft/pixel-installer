package com.techfox.pixelinstaller.presentation.manage.util

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.domain.model.InstalledApp
import com.techfox.pixelinstaller.presentation.manage.AppFilter
import com.techfox.pixelinstaller.presentation.manage.BatchExtractState
import com.techfox.pixelinstaller.presentation.manage.ExtractState
import com.techfox.pixelinstaller.presentation.manage.GroupBy
import com.techfox.pixelinstaller.presentation.manage.ManageUiState
import com.techfox.pixelinstaller.presentation.manage.PrivilegedActionResult
import com.techfox.pixelinstaller.presentation.manage.SortDirection
import com.techfox.pixelinstaller.presentation.manage.SystemAppPrompt
import com.techfox.pixelinstaller.presentation.manage.TechFilter
import com.techfox.pixelinstaller.presentation.manage.UninstallSortBy
import com.techfox.pixelinstaller.presentation.manage.UnusedFilter
import com.techfox.pixelinstaller.presentation.setting.PreferencesKeys
import kotlinx.coroutines.flow.first

data class ManageFilterPreferences(
    val sortBy: UninstallSortBy = UninstallSortBy.Name,
    val sortDirection: SortDirection = SortDirection.Asc,
    val groupBy: GroupBy = GroupBy.None,
    val appFilter: Set<AppFilter> = setOf(AppFilter.User),
    val unusedFilter: UnusedFilter = UnusedFilter.Off,
    val techFilters: Set<TechFilter> = emptySet(),
)

object ManageFilterHelper {

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val PLAY_STORE_PACKAGE = "com.android.vending"
    const val OLD_TARGET_SDK_THRESHOLD = 31

    suspend fun loadFilterPreferences(context: Context): ManageFilterPreferences {
        return runCatching {
            val prefs = context.dataStore.data.first()
            val sortBy = prefs[PreferencesKeys.MANAGE_SORT_BY]
                ?.let { name -> UninstallSortBy.entries.firstOrNull { it.name == name } }
                ?: UninstallSortBy.Name
            val sortDirection = prefs[PreferencesKeys.MANAGE_SORT_DIRECTION]
                ?.let { name -> SortDirection.entries.firstOrNull { it.name == name } }
                ?: SortDirection.Asc
            val groupBy = prefs[PreferencesKeys.MANAGE_GROUP_BY]
                ?.let { name -> GroupBy.entries.firstOrNull { it.name == name } }
                ?: GroupBy.None
            val appFilter = prefs[PreferencesKeys.MANAGE_APP_FILTER]
                ?.mapNotNull { name -> AppFilter.entries.firstOrNull { it.name == name } }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: setOf(AppFilter.User)
            val unusedFilter = prefs[PreferencesKeys.MANAGE_UNUSED_FILTER]
                ?.let { name -> UnusedFilter.entries.firstOrNull { it.name == name } }
                ?: UnusedFilter.Off
            val techFilters = prefs[PreferencesKeys.MANAGE_TECH_FILTERS]
                ?.mapNotNull { name -> TechFilter.entries.firstOrNull { it.name == name } }
                ?.toSet()
                ?: emptySet()
            ManageFilterPreferences(sortBy, sortDirection, groupBy, appFilter, unusedFilter, techFilters)
        }.getOrDefault(ManageFilterPreferences())
    }

    suspend fun saveFilterPreferences(
        context: Context,
        sortBy: UninstallSortBy,
        sortDirection: SortDirection,
        groupBy: GroupBy,
        appFilter: Set<AppFilter>,
        unusedFilter: UnusedFilter = UnusedFilter.Off,
        techFilters: Set<TechFilter> = emptySet(),
    ) {
        runCatching {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.MANAGE_SORT_BY] = sortBy.name
                prefs[PreferencesKeys.MANAGE_SORT_DIRECTION] = sortDirection.name
                prefs[PreferencesKeys.MANAGE_GROUP_BY] = groupBy.name
                prefs[PreferencesKeys.MANAGE_APP_FILTER] = appFilter.map { it.name }.toSet()
                prefs[PreferencesKeys.MANAGE_UNUSED_FILTER] = unusedFilter.name
                prefs[PreferencesKeys.MANAGE_TECH_FILTERS] = techFilters.map { it.name }.toSet()
            }
        }
    }

    fun buildManageUiState(flows: Array<Any?>): ManageUiState {
        @Suppress("UNCHECKED_CAST")
        val apps = flows[0] as List<InstalledApp>
        val query = flows[1] as String
        val loading = flows[2] as Boolean
        @Suppress("UNCHECKED_CAST")
        val appFilter = flows[3] as Set<AppFilter>
        @Suppress("UNCHECKED_CAST")
        val selected = flows[4] as Set<String>
        val sortBy = flows[5] as UninstallSortBy
        val direction = flows[6] as SortDirection
        val usage = flows[7] as Boolean
        val prompt = flows[8] as SystemAppPrompt?
        val extract = flows[9] as ExtractState
        val privReady = flows[10] as Boolean
        val privResult = flows[11] as PrivilegedActionResult?
        val groupBy = flows[12] as GroupBy
        val batchExtract = flows[13] as BatchExtractState
        val refreshing = flows[14] as Boolean
        @Suppress("UNCHECKED_CAST")
        val blocked = flows[15] as Set<String>
        val unusedFilter = flows[16] as UnusedFilter
        @Suppress("UNCHECKED_CAST")
        val techFilters = flows[17] as Set<TechFilter>

        val filtered = filterApps(
            apps = apps,
            query = query,
            appFilter = appFilter,
            blocked = blocked,
            sortBy = sortBy,
            direction = direction,
            unusedFilter = unusedFilter,
            techFilters = techFilters,
        )
        return buildManageUiStateWithFiltered(filtered, flows)
    }

    fun buildManageUiStateWithFiltered(
        filtered: List<InstalledApp>,
        flows: Array<Any?>,
    ): ManageUiState {
        @Suppress("UNCHECKED_CAST")
        val apps = flows[0] as List<InstalledApp>
        val query = flows[1] as String
        val loading = flows[2] as Boolean
        @Suppress("UNCHECKED_CAST")
        val appFilter = flows[3] as Set<AppFilter>
        @Suppress("UNCHECKED_CAST")
        val selected = flows[4] as Set<String>
        val sortBy = flows[5] as UninstallSortBy
        val direction = flows[6] as SortDirection
        val usage = flows[7] as Boolean
        val prompt = flows[8] as SystemAppPrompt?
        val extract = flows[9] as ExtractState
        val privReady = flows[10] as Boolean
        val privResult = flows[11] as PrivilegedActionResult?
        val groupBy = flows[12] as GroupBy
        val batchExtract = flows[13] as BatchExtractState
        val refreshing = flows[14] as Boolean
        val unusedFilter = flows[15] as UnusedFilter
        @Suppress("UNCHECKED_CAST")
        val techFilters = flows[16] as Set<TechFilter>

        return ManageUiState(
            apps = apps,
            filteredApps = filtered,
            searchQuery = query,
            isLoading = loading,
            isRefreshing = refreshing,
            appFilter = appFilter,
            unusedFilter = unusedFilter,
            techFilters = techFilters,
            selectedPackages = selected,
            isSelectionMode = selected.isNotEmpty(),
            isAllSelected = filtered.isNotEmpty() && filtered.all { it.packageName in selected },
            sortBy = sortBy,
            sortDirection = direction,
            groupBy = groupBy,
            usageAccessGranted = usage,
            systemAppPrompt = prompt,
            extractState = extract,
            batchExtractState = batchExtract,
            privilegedReady = privReady,
            privilegedActionResult = privResult,
        )
    }

    fun toggleAppFilter(current: Set<AppFilter>, filter: AppFilter): Set<AppFilter> {
        val isAdding = filter !in current
        val next = when {
            filter == AppFilter.Disabled && isAdding ->
                (current - AppFilter.User - AppFilter.System) + AppFilter.Disabled
            isAdding -> current + filter
            else -> current - filter
        }
        return when {
            next.isNotEmpty() -> next
            filter == AppFilter.Disabled || filter == AppFilter.Blocked -> setOf(AppFilter.User)
            else -> current
        }
    }

    fun filterApps(
        apps: List<InstalledApp>,
        query: String,
        appFilter: Set<AppFilter>,
        blocked: Set<String>,
        sortBy: UninstallSortBy,
        direction: SortDirection,
        unusedFilter: UnusedFilter = UnusedFilter.Off,
        techFilters: Set<TechFilter> = emptySet(),
        nowMillis: Long = System.currentTimeMillis(),
    ): List<InstalledApp> {
        val unusedThresholdMs = unusedFilter.days * DAY_MS
        val wantUser = AppFilter.User in appFilter
        val wantSystem = AppFilter.System in appFilter
        val hasTypeFilter = wantUser || wantSystem
        val wantDisabled = AppFilter.Disabled in appFilter
        val wantBlocked = AppFilter.Blocked in appFilter
        val wantUnused = unusedFilter != UnusedFilter.Off
        val wantSplit = TechFilter.SplitApk in techFilters
        val wantSideloaded = TechFilter.Sideloaded in techFilters
        val wantOldSdk = TechFilter.OldTargetSdk in techFilters
        val want32Bit = TechFilter.Bit32Only in techFilters
        val hasQuery = query.isNotBlank()

        val filtered = apps.filter { app ->
            val matchesType = !hasTypeFilter || (wantUser && !app.isSystemApp) || (wantSystem && app.isSystemApp)
            val matchesState = if (wantDisabled) !app.enabled else true
            if (wantBlocked && app.packageName !in blocked) return@filter false
            if (!matchesType || !matchesState) return@filter false

            if (wantUnused) {
                val lastActivity = maxOf(app.lastUsedAt, app.installedAt)
                if (lastActivity <= 0L || (nowMillis - lastActivity) < unusedThresholdMs) {
                    return@filter false
                }
            }

            if (wantSplit && !app.hasSplits) return@filter false
            if (wantSideloaded && (app.isSystemApp || app.installerPackage == PLAY_STORE_PACKAGE)) {
                return@filter false
            }
            if (wantOldSdk && (app.targetSdk !in 1..<OLD_TARGET_SDK_THRESHOLD)) {
                return@filter false
            }
            if (want32Bit && !app.is32BitOnly) return@filter false

            if (!hasQuery) return@filter true
            app.appName.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true) ||
                (app.alternateAppName?.contains(query, ignoreCase = true) == true)
        }
        return applySort(filtered, sortBy, direction)
    }

    fun applySort(
        list: List<InstalledApp>,
        sortBy: UninstallSortBy,
        direction: SortDirection,
    ): List<InstalledApp> {
        val comparator: Comparator<InstalledApp> = when (sortBy) {
            UninstallSortBy.Name -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.appName }
            UninstallSortBy.Size -> compareBy<InstalledApp> { it.displaySizeBytes }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.appName }
            UninstallSortBy.InstalledAt -> compareBy<InstalledApp> { it.installedAt }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.appName }
            UninstallSortBy.LastUpdated -> compareBy<InstalledApp> { it.lastUpdatedAt }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.appName }
            UninstallSortBy.LastUsed -> compareBy<InstalledApp> { it.lastUsedAt }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.appName }
        }
        val sorted = list.sortedWith(comparator)
        return if (direction == SortDirection.Asc) sorted else sorted.reversed()
    }
}
