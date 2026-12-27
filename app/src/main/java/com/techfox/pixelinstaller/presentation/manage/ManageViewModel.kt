package com.techfox.pixelinstaller.presentation.manage

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.data.local.UninstallLogDao
import com.techfox.pixelinstaller.domain.manager.InstallBlacklist
import com.techfox.pixelinstaller.domain.model.InstalledApp
import android.content.Context
import android.os.Environment
import com.techfox.pixelinstaller.core.domain.model.VtResult
import com.techfox.pixelinstaller.core.domain.scanner.SecurityScannerOrchestrator
import com.techfox.pixelinstaller.data.remote.VirusTotalNotifier
import com.techfox.pixelinstaller.presentation.manage.export.DebloatApplyAction
import com.techfox.pixelinstaller.presentation.manage.export.DebloatPresetManager
import com.techfox.pixelinstaller.presentation.manage.util.InstalledAppsLoader
import com.techfox.pixelinstaller.presentation.manage.util.ManageExtractHelper
import com.techfox.pixelinstaller.presentation.manage.util.ManageFilterHelper
import com.techfox.pixelinstaller.presentation.manage.util.ManagePrivilegedActionHelper
import com.techfox.pixelinstaller.presentation.manage.util.ManageScanHelper
import com.techfox.pixelinstaller.presentation.manage.util.ManageUninstallHelper
import com.techfox.pixelinstaller.presentation.manage.util.ManageUsageStatsHelper
import com.techfox.pixelinstaller.core.telemetry.AnalyticsHelper
import com.techfox.pixelinstaller.telemetry.Telemetry
import com.techfox.pixelinstaller.telemetry.TelemetryEvents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.solrudev.ackpine.uninstaller.PackageUninstaller
import java.io.File
import com.techfox.pixelinstaller.domain.model.VtStatus

class ManageViewModel(
    private val application: Application,
    private val packageUninstaller: PackageUninstaller,
    private val uninstallLogDao: UninstallLogDao,
    private val scannerOrchestrator: SecurityScannerOrchestrator,
    private val virusTotalNotifier: VirusTotalNotifier,
) : ViewModel() {

    private val notifier = UninstallNotifier(application)

    private val _apps = MutableStateFlow(InstalledAppsLoader.getCachedApps())
    private val _searchQuery = MutableStateFlow("")
    private val _isLoading = MutableStateFlow(_apps.value.isEmpty())
    private val _isRefreshing = MutableStateFlow(false)
    private val _appFilter = MutableStateFlow(setOf(AppFilter.User))
    private val _unusedFilter = MutableStateFlow(UnusedFilter.Off)
    private val _techFilters = MutableStateFlow<Set<TechFilter>>(emptySet())
    private val _selectedPackages = MutableStateFlow<Set<String>>(emptySet())
    private val _sortBy = MutableStateFlow(UninstallSortBy.Name)
    private val _sortDirection = MutableStateFlow(SortDirection.Asc)
    private val _groupBy = MutableStateFlow(GroupBy.None)
    private val _usageAccess = MutableStateFlow(false)
    private val _systemAppPrompt = MutableStateFlow<SystemAppPrompt?>(null)
    private val _extractState = MutableStateFlow<ExtractState>(ExtractState.Idle)
    private val _batchExtractState = MutableStateFlow<BatchExtractState>(BatchExtractState.Idle)
    private val _privilegedReady = MutableStateFlow(false)
    private val _privilegedActionResult = MutableStateFlow<PrivilegedActionResult?>(null)
    private val _securityScanTarget = MutableStateFlow<InstalledApp?>(null)
    private val _securityScanResult = MutableStateFlow<VtResult?>(null)
    private val _securityScanSha256 = MutableStateFlow("")
    private var scanJob: Job? = null

    val securityScanTarget: StateFlow<InstalledApp?> = _securityScanTarget.asStateFlow()
    val securityScanResult: StateFlow<VtResult?> = _securityScanResult.asStateFlow()
    val securityScanSha256: StateFlow<String> = _securityScanSha256.asStateFlow()

    private var extractJob: Job? = null

    val blacklist: StateFlow<Set<String>> = application.dataStore.data
        .map { InstallBlacklist.read(it) }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

    @Suppress("UNCHECKED_CAST")
    private val filteredAppsFlow = combine(
        listOf(_apps, _searchQuery, _appFilter, blacklist, _sortBy, _sortDirection, _unusedFilter, _techFilters),
    ) { f ->
        ManageFilterHelper.filterApps(
            apps = f[0] as List<InstalledApp>,
            query = f[1] as String,
            appFilter = f[2] as Set<AppFilter>,
            blocked = f[3] as Set<String>,
            sortBy = f[4] as UninstallSortBy,
            direction = f[5] as SortDirection,
            unusedFilter = f[6] as UnusedFilter,
            techFilters = f[7] as Set<TechFilter>,
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<ManageUiState> = combine(
        listOf(
            _apps, _searchQuery, _isLoading, _appFilter, _selectedPackages,
            _sortBy, _sortDirection, _usageAccess, _systemAppPrompt, _extractState,
            _privilegedReady, _privilegedActionResult, _groupBy, _batchExtractState, _isRefreshing,
            _unusedFilter, _techFilters, filteredAppsFlow,
        ),
    ) { flows ->
        @Suppress("UNCHECKED_CAST")
        ManageFilterHelper.buildManageUiStateWithFiltered(flows[17] as List<InstalledApp>, flows)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ManageUiState())

    init {
        refreshUsageAccess()
        viewModelScope.launch {
            val savedPrefs = ManageFilterHelper.loadFilterPreferences(application)
            _sortBy.value = savedPrefs.sortBy
            _sortDirection.value = savedPrefs.sortDirection
            _groupBy.value = savedPrefs.groupBy
            _appFilter.value = savedPrefs.appFilter
            _unusedFilter.value = savedPrefs.unusedFilter
            _techFilters.value = savedPrefs.techFilters
        }
        loadInstalledApps(isRefresh = _apps.value.isNotEmpty())
        refreshPrivilegedReady()
    }

    // ── Extraction Actions ──────────────────────────────────────────────────

    fun extractApp(packageName: String, appName: String) =
        runExtraction(packageName, appName, ExtractMode.Backup, outputDir = null)

    fun shareApp(packageName: String, appName: String) =
        runExtraction(packageName, appName, ExtractMode.Share, outputDir = cleanCacheSubdir("share"))

    fun reinstallApp(packageName: String, appName: String) =
        runExtraction(packageName, appName, ExtractMode.Reinstall, outputDir = cleanCacheSubdir("reinstall"))

    fun addToServer(packageName: String, appName: String) {
        val serverDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "PixelInstaller").apply { mkdirs() }
        runExtraction(packageName, appName, ExtractMode.Server, outputDir = serverDir)
    }

    fun sendToTv(packageName: String, appName: String) =
        runExtraction(packageName, appName, ExtractMode.SendToTv, outputDir = cleanCacheSubdir("transfer"))

    fun sendToQuickDrop(packageName: String, appName: String) =
        runExtraction(packageName, appName, ExtractMode.QuickDrop, outputDir = cleanCacheSubdir("transfer"))

    private fun cleanCacheSubdir(name: String): File =
        File(application.cacheDir, name).apply { mkdirs(); listFiles()?.forEach { runCatching { it.delete() } } }

    fun scanVirusTotal(context: Context, app: InstalledApp) {
        AnalyticsHelper.logAppManagementAction("scan_security")
        _securityScanTarget.value = app
        _securityScanResult.value = VtResult(status = VtStatus.SCANNING)
        _securityScanSha256.value = ""
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            ManageScanHelper.scanInstalledApp(
                context = context,
                app = app,
                scannerOrchestrator = scannerOrchestrator,
                notifier = virusTotalNotifier,
                onUpdateSha256 = { _securityScanSha256.value = it },
                onProgress = { _securityScanResult.value = it },
            )
        }
    }

    fun dismissSecurityScan() {
        scanJob?.cancel()
        scanJob = null
        _securityScanTarget.value = null
        _securityScanResult.value = null
        _securityScanSha256.value = ""
    }

    private fun runExtraction(
        packageName: String,
        appName: String,
        mode: ExtractMode,
        outputDir: File?,
    ) {
        if (_extractState.value is ExtractState.Running) return
        if (mode == ExtractMode.Backup) Telemetry.feature(TelemetryEvents.FEATURE_APK_BACKUP)
        val actionType = when (mode) {
            ExtractMode.Backup -> com.techfox.pixelinstaller.core.telemetry.TelemetryEvents.ACTION_BACKUP_APK
            ExtractMode.Share -> com.techfox.pixelinstaller.core.telemetry.TelemetryEvents.ACTION_SHARE_APK
            ExtractMode.Reinstall -> com.techfox.pixelinstaller.core.telemetry.TelemetryEvents.ACTION_EXTRACT_SPLITS
            else -> null
        }
        actionType?.let { AnalyticsHelper.logAppManagementAction(it) }
        extractJob?.cancel()
        _extractState.value = ExtractState.Running(packageName, appName, 0L, 1L, mode)
        extractJob = viewModelScope.launch {
            _extractState.value = ManageExtractHelper.extractApp(
                context = application,
                packageName = packageName,
                appName = appName,
                mode = mode,
                outputDir = outputDir,
            ) { bytes, total ->
                _extractState.value = ExtractState.Running(packageName, appName, bytes, total, mode)
            }
        }
    }

    fun dismissExtractResult() { _extractState.value = ExtractState.Idle }
    fun dismissBatchExtractResult() { _batchExtractState.value = BatchExtractState.Idle }
    fun dismissSystemAppPrompt() { _systemAppPrompt.value = null }
    fun refreshApps() = loadInstalledApps(isRefresh = true)
    fun refreshPrivilegedReady() { _privilegedReady.value = false }

    fun extractSelected() {
        val packages = _selectedPackages.value.toList()
        if (packages.isEmpty() || _extractState.value is ExtractState.Running || _batchExtractState.value is BatchExtractState.Running) return
        _selectedPackages.value = emptySet()
        extractJob = viewModelScope.launch {
            _batchExtractState.value = ManageExtractHelper.extractBatch(application, packages, _apps.value) {
                _batchExtractState.value = it
            }
        }
    }

    fun openAppPrivileged(packageName: String, appName: String) = launchPriv {
        ManagePrivilegedActionHelper.openAppPrivileged(application, packageName, appName)
    }

    fun forceStop(packageName: String, appName: String) = launchPriv {
        ManagePrivilegedActionHelper.forceStop(application, packageName, appName)
    }

    fun setEnabled(packageName: String, appName: String, enabled: Boolean) = launchPriv(reloadOnSuccess = true) {
        ManagePrivilegedActionHelper.setEnabled(application, packageName, appName, enabled)
    }

    fun installToSecureFolder(packageName: String, appName: String, userId: Int) = launchPriv {
        ManagePrivilegedActionHelper.installToSecureFolder(application, packageName, appName, userId)
    }

    fun clearAllData(packageName: String, appName: String) = launchPriv {
        ManagePrivilegedActionHelper.clearAllData(application, packageName, appName)
    }

    fun applyDebloatPreset(packages: List<String>, action: DebloatApplyAction) = launchPriv(reloadAlways = true) {
        DebloatPresetManager.applyPreset(application, packages, action)
    }

    private fun launchPriv(
        reloadOnSuccess: Boolean = false,
        reloadAlways: Boolean = false,
        block: suspend () -> PrivilegedActionResult,
    ) {
        viewModelScope.launch {
            val result = block()
            _privilegedActionResult.value = result
            if (reloadAlways || (reloadOnSuccess && result is PrivilegedActionResult.Success)) {
                loadInstalledApps()
            }
        }
    }

    fun dismissPrivilegedActionResult() { _privilegedActionResult.value = null }

    // Privileged batch actions (force-stop / enable / disable / clear data over
    // the selection) no longer exist without a Root/Shizuku backend. The
    // functions stay so the Manage UI's batch menu keeps compiling; each one
    // just reports the action as unavailable.
    fun enableSelected() = runPrivilegedBatch(R.string.manage_batch_action_enable, reloadAfter = true)

    fun disableSelected() = runPrivilegedBatch(R.string.manage_batch_action_disable, reloadAfter = true)

    fun forceStopSelected() = runPrivilegedBatch(R.string.manage_batch_action_force_stop, reloadAfter = false)

    fun clearDataSelected() = runPrivilegedBatch(R.string.manage_batch_action_clear_data, reloadAfter = false)

    private fun runPrivilegedBatch(
        actionLabelRes: Int,
        reloadAfter: Boolean,
    ) {
        val packages = _selectedPackages.value.toList()
        if (packages.isEmpty()) return
        _selectedPackages.value = emptySet()
        launchPriv(reloadAlways = reloadAfter) {
            ManagePrivilegedActionHelper.runPrivilegedBatch(application, packages, actionLabelRes)
        }
    }

    suspend fun queryUsageBuckets(packageName: String): List<UsageBucket> =
        ManageUsageStatsHelper.queryUsageBuckets(application, packageName)

    suspend fun queryStorageStats(packageName: String): StorageBreakdown? =
        ManageUsageStatsHelper.queryStorageStats(application, packageName)

    // ── Filter & Search ─────────────────────────────────────────────────────

    fun setSort(sortBy: UninstallSortBy) {
        val newDirection = if (_sortBy.value == sortBy) {
            if (_sortDirection.value == SortDirection.Asc) SortDirection.Desc else SortDirection.Asc
        } else {
            if (sortBy == UninstallSortBy.Name) SortDirection.Asc else SortDirection.Desc
        }
        _sortBy.value = sortBy
        _sortDirection.value = newDirection
        AnalyticsHelper.logManageSortChanged(sortBy.name.lowercase(), newDirection.name.lowercase())
        persistFilterSheetState()
    }

    fun refreshUsageAccess() {
        val granted = ManageUsageStatsHelper.hasUsageAccess(application)
        val newlyGranted = granted && !_usageAccess.value
        _usageAccess.value = granted
        if (newlyGranted && _apps.value.isNotEmpty()) loadInstalledApps(isRefresh = true)
    }

    private fun persistFilterSheetState() {
        viewModelScope.launch {
            ManageFilterHelper.saveFilterPreferences(
                application,
                _sortBy.value,
                _sortDirection.value,
                _groupBy.value,
                _appFilter.value,
                _unusedFilter.value,
                _techFilters.value,
            )
        }
    }

    fun setUnusedFilter(filter: UnusedFilter) {
        _unusedFilter.value = filter
        persistFilterSheetState()
    }

    fun toggleTechFilter(filter: TechFilter) {
        val current = _techFilters.value
        _techFilters.value = if (filter in current) current - filter else current + filter
        persistFilterSheetState()
    }

    fun selectAllFiltered() {
        val allPackages = uiState.value.filteredApps.map { it.packageName }.toSet()
        if (allPackages.isNotEmpty()) _selectedPackages.value = allPackages
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun toggleAppFilter(filter: AppFilter) {
        val current = _appFilter.value
        val next = ManageFilterHelper.toggleAppFilter(current, filter)
        if (next == current) return
        _appFilter.value = next
        AnalyticsHelper.logManageFilterChanged(filter.name.lowercase(), filter in next)
        persistFilterSheetState()
    }

    fun setGroupBy(groupBy: GroupBy) {
        _groupBy.value = groupBy
        AnalyticsHelper.logManageGroupChanged(groupBy.name.lowercase())
        persistFilterSheetState()
    }

    fun resetFilters() {
        _sortBy.value = UninstallSortBy.Name
        _sortDirection.value = SortDirection.Asc
        _groupBy.value = GroupBy.None
        _appFilter.value = setOf(AppFilter.User)
        _unusedFilter.value = UnusedFilter.Off
        _techFilters.value = emptySet()
        AnalyticsHelper.logManageFiltersReset()
        persistFilterSheetState()
    }

    // ── Selection & Blacklist ───────────────────────────────────────────────

    fun toggleSelection(packageName: String) {
        val current = _selectedPackages.value
        _selectedPackages.value = if (packageName in current) current - packageName else current + packageName
    }

    fun clearSelection() { _selectedPackages.value = emptySet() }

    fun toggleSelectAll() {
        val allPackages = uiState.value.filteredApps.map { it.packageName }.toSet()
        _selectedPackages.value = if (_selectedPackages.value == allPackages) emptySet() else allPackages
    }

    fun toggleBlockPackage(packageName: String) {
        if (packageName.isBlank()) return
        val wasBlocked = packageName in blacklist.value
        viewModelScope.launch {
            application.dataStore.edit { p ->
                val current = InstallBlacklist.read(p)
                p[InstallBlacklist.KEY] = if (wasBlocked) {
                    InstallBlacklist.remove(current, packageName)
                } else {
                    InstallBlacklist.add(current, packageName)
                }
            }
            withContext(Dispatchers.Main) {
                val msg = application.getString(if (wasBlocked) R.string.manage_unblocked_toast else R.string.manage_blocked_toast, packageName)
                android.widget.Toast.makeText(application, msg, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    // ── Uninstall Operations ────────────────────────────────────────────────

    fun uninstallSelected() {
        val packages = _selectedPackages.value.toList()
        if (packages.isEmpty()) return
        _selectedPackages.value = emptySet()
        if (packages.size == 1) {
            uninstallApp(packages.first())
            return
        }
        val (systemApps, userApps) = ManageUninstallHelper.partitionByKind(packages, _apps.value)
        if (systemApps.isEmpty()) {
            viewModelScope.launch { runBatchUninstall(userApps.map { it.first }) }
            return
        }
        viewModelScope.launch {
            _systemAppPrompt.value = SystemAppPrompt.Batch(systemApps = systemApps, userApps = userApps)
        }
    }

    fun uninstallApp(packageName: String) {
        Telemetry.feature(TelemetryEvents.FEATURE_UNINSTALL)
        AnalyticsHelper.logAppManagementAction(com.techfox.pixelinstaller.core.telemetry.TelemetryEvents.ACTION_UNINSTALL_APP)
        val app = _apps.value.firstOrNull { it.packageName == packageName }
        if (app != null && app.isSystemApp) {
            // No privileged backend exists, so a system app always goes
            // through the standard user-confirmed uninstall dialog.
            _systemAppPrompt.value = SystemAppPrompt.Single(pkg = packageName, appName = app.appName)
            return
        }

        viewModelScope.launch {
            ManageUninstallHelper.uninstallSingle(
                context = application,
                packageName = packageName,
                appName = app?.appName ?: packageName,
                packageUninstaller = packageUninstaller,
                uninstallLogDao = uninstallLogDao,
                notifier = notifier,
                onSuccess = {
                    InstalledAppsLoader.removeCachedPackage(packageName)
                    _apps.value = _apps.value.filter { it.packageName != packageName }
                },
            )
        }
    }

    fun confirmSystemAppPrompt() {
        val prompt = _systemAppPrompt.value ?: return
        _systemAppPrompt.value = null
        _selectedPackages.value = emptySet()
        viewModelScope.launch {
            ManageUninstallHelper.handleSystemAppPromptConfirmation(
                context = application,
                prompt = prompt,
                packageUninstaller = packageUninstaller,
                uninstallLogDao = uninstallLogDao,
                notifier = notifier,
                apps = _apps.value,
                onAppRemoved = { removedPkg ->
                    InstalledAppsLoader.removeCachedPackage(removedPkg)
                    _apps.value = _apps.value.filter { it.packageName != removedPkg }
                },
            )
        }
    }

    private suspend fun runBatchUninstall(packages: List<String>) {
        ManageUninstallHelper.runBatchUninstall(
            context = application,
            packages = packages,
            apps = _apps.value,
            packageUninstaller = packageUninstaller,
            uninstallLogDao = uninstallLogDao,
            notifier = notifier,
            onAppRemoved = { removedPkg ->
                InstalledAppsLoader.removeCachedPackage(removedPkg)
                _apps.value = _apps.value.filter { it.packageName != removedPkg }
            },
        )
    }

    private fun loadInstalledApps(isRefresh: Boolean = false) {
        viewModelScope.launch {
            if (isRefresh) _isRefreshing.value = true else _isLoading.value = true
            _apps.value = InstalledAppsLoader.loadInstalledApps(application)
            _isLoading.value = false
            _isRefreshing.value = false
        }
    }
}
