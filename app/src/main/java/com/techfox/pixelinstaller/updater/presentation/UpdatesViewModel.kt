package com.techfox.pixelinstaller.updater.presentation

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.network.ai.AiProviderConfig
import com.techfox.pixelinstaller.core.network.ai.ChangelogAiService
import com.techfox.pixelinstaller.core.network.ai.OpenAiCompatibleClient
import com.techfox.pixelinstaller.updater.data.local.UpdaterDatabase
import com.techfox.pixelinstaller.updater.data.remote.AppDownloader
import com.techfox.pixelinstaller.updater.data.repo.AppUpdateRepository
import com.techfox.pixelinstaller.updater.domain.backup.TrackedAppsBackupHelper
import com.techfox.pixelinstaller.updater.domain.model.TrackedApp
import com.techfox.pixelinstaller.updater.domain.provider.GitHubReleaseProvider
import com.techfox.pixelinstaller.updater.domain.provider.UpdateSourceProvider
import com.techfox.pixelinstaller.updater.domain.radar.CommunityUpdateRadarUseCase
import com.techfox.pixelinstaller.updater.domain.seed.DefaultAppSeeder
import com.techfox.pixelinstaller.updater.domain.usecase.AddTrackedAppUseCase
import com.techfox.pixelinstaller.updater.presentation.util.InstalledAppsLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

class UpdatesViewModel(
    private val repository: AppUpdateRepository,
    private val downloader: AppDownloader,
    private val context: Context,
    private val providers: List<UpdateSourceProvider> = listOf(GitHubReleaseProvider()),
    private val radarUseCase: CommunityUpdateRadarUseCase = CommunityUpdateRadarUseCase(
        context = context,
        trackedAppDao = UpdaterDatabase.getInstance(context).trackedAppDao(),
    ),
    changelogAiService: ChangelogAiService = ChangelogAiService(OpenAiCompatibleClient()),
) : ViewModel() {

    private val _uiState = MutableStateFlow(UpdatesUiState())
    val uiState: StateFlow<UpdatesUiState> = _uiState.asStateFlow()

    private val _events = Channel<UpdatesUiEvent>(Channel.BUFFERED)
    val events: Flow<UpdatesUiEvent> = _events.receiveAsFlow()

    private val addTrackedAppUseCase = AddTrackedAppUseCase(providers)
    private val downloadDelegate = UpdatesDownloadDelegate(
        scope = viewModelScope,
        repository = repository,
        downloader = downloader,
        uiState = _uiState,
        tokenResolver = ::getTokenForUrl,
    )
    private val changelogAiDelegate = UpdatesChangelogAiDelegate(
        scope = viewModelScope,
        context = context,
        uiState = _uiState,
        changelogAiService = changelogAiService,
        onShowMessage = { msg -> viewModelScope.launch { _events.send(UpdatesUiEvent.ShowToast(msg)) } },
        onOpenAiSettings = { viewModelScope.launch { _events.send(UpdatesUiEvent.OpenAiSettings) } },
    )

    private var radarScanJob: Job? = null
    private var hasTriggeredInitialProRadarScan = false

    init {
        loadTrackedApps()
        observePreferencesAndEntitlement()
        seedDefaultApps()
        refreshRadarLocalState()
    }

    private fun loadTrackedApps() {
        viewModelScope.launch {
            repository.syncInstalledVersions()
            repository.getAllTrackedApps().collect { apps ->
                _uiState.update { state ->
                    val updatedDetail = state.selectedAppForDetail?.let { detail ->
                        apps.firstOrNull { it.packageName == detail.packageName } ?: detail
                    }
                    state.copy(trackedApps = apps, selectedAppForDetail = updatedDetail, isLoading = false)
                }
                refreshRadarLocalState()
            }
        }
    }

    fun refreshInstalledVersions() {
        viewModelScope.launch {
            repository.syncInstalledVersions()
            refreshRadarLocalState()
        }
    }

    private fun refreshRadarLocalState() {
        viewModelScope.launch {
            runCatching { radarUseCase.inspectLocalState() }
                .onSuccess { summary ->
                    _uiState.update { state ->
                        state.copy(
                            totalSideloadedCount = summary.totalSideloadedCount,
                            hasRadarProAccess = summary.hasProOrTrialAccess,
                            radarTierMaxApps = summary.maxAllowedForTier,
                        )
                    }
                    if (summary.hasProOrTrialAccess && !hasTriggeredInitialProRadarScan && summary.totalSideloadedCount > 0) {
                        hasTriggeredInitialProRadarScan = true
                        scanCommunityRadar()
                    }
                }
        }
    }

    fun scanCommunityRadar() {
        if (radarScanJob?.isActive == true) return
        radarScanJob = viewModelScope.launch {
            _uiState.update { it.copy(isScanningRadar = true) }
            try {
                val summary = radarUseCase.scanSideloadedApps()
                _uiState.update { state ->
                    state.copy(
                        radarUpdates = summary.updates,
                        checkedSideloadedCount = summary.checkedCount,
                        totalSideloadedCount = summary.totalSideloadedCount,
                        hasRadarProAccess = summary.hasProOrTrialAccess,
                        radarTierMaxApps = summary.maxAllowedForTier,
                        hasScannedRadar = true,
                        isScanningRadar = false,
                    )
                }
            } catch (e: Exception) {
                Timber.d(e, "Community radar scan failed silently")
                _uiState.update { it.copy(isScanningRadar = false, hasScannedRadar = true) }
            }
        }
    }

    /**
     * Ensures the Pixel Installer self-update entry is always present.
     * Runs on every init, not just first launch: the old one-shot seed
     * (guarded by a "seeded" flag and an empty database) never re-added
     * the entry if it was deleted, or if any other app was already
     * tracked when seeding first ran — which is how the self-update card
     * could go missing and have to be added by hand.
     */
    private fun seedDefaultApps() {
        viewModelScope.launch {
            val existing = repository.getAllTrackedApps().firstOrNull().orEmpty()
            if (existing.any { DefaultAppSeeder.isSelfUpdateApp(it) }) return@launch
            val seedApp = DefaultAppSeeder.defaultSeedApp(context)
            repository.saveTrackedApp(seedApp)
            repository.syncInstalledVersions()
            runCatching {
                repository.checkForUpdate(seedApp.packageName)
            }.onFailure { e ->
                Timber.w(e, "Initial background update check for default seed app failed")
            }
        }
    }

    private fun observePreferencesAndEntitlement() {
        viewModelScope.launch {
            context.dataStore.data.collect { prefs ->
                val gh = prefs[SharedPrefsKeys.GITHUB_PAT_TOKEN].orEmpty()
                val gl = prefs[SharedPrefsKeys.GITLAB_PAT_TOKEN].orEmpty()
                val cb = prefs[SharedPrefsKeys.CODEBERG_PAT_TOKEN].orEmpty()
                val autoCheck = com.techfox.pixelinstaller.updater.worker.UpdateCheckScheduleHelper.readPrefs(prefs)
                val aiConfig = AiProviderConfig.fromPreferences(prefs)
                val hasPro = CommunityUpdateRadarUseCase.hasProOrTrialAccess(prefs)
                val tierMax = CommunityUpdateRadarUseCase.resolveTierMaxApps(hasPro)
                _uiState.update {
                    it.copy(
                        githubToken = gh,
                        gitlabToken = gl,
                        codebergToken = cb,
                        autoCheckIntervalHours = autoCheck.intervalHours,
                        autoCheckWifiOnly = autoCheck.wifiOnly,
                        updateNotificationsEnabled = autoCheck.notificationsEnabled,
                        lastSuccessfulCheckAt = autoCheck.lastSuccessfulCheckAt,
                        hasRadarProAccess = hasPro,
                        radarTierMaxApps = tierMax,
                        aiConfig = aiConfig,
                    )
                }
                if (hasPro && !hasTriggeredInitialProRadarScan && _uiState.value.totalSideloadedCount > 0) {
                    hasTriggeredInitialProRadarScan = true
                    scanCommunityRadar()
                }
            }
        }
    }

    fun showUpdateCheckSettingsDialog(show: Boolean) {
        _uiState.update { it.copy(showUpdateSettingsDialog = show) }
        if (show) refreshNextScheduledCheck()
    }

    private fun refreshNextScheduledCheck() {
        viewModelScope.launch {
            val nextRun = com.techfox.pixelinstaller.updater.worker.UpdateCheckScheduleHelper.queryNextScheduledRunMillis(context)
            _uiState.update { it.copy(nextScheduledCheckAt = nextRun) }
        }
    }

    fun saveUpdateCheckSettings(enabled: Boolean, intervalHours: Long, wifiOnly: Boolean, notificationsEnabled: Boolean) {
        viewModelScope.launch {
            val persisted = com.techfox.pixelinstaller.updater.worker.UpdateCheckScheduleHelper.saveAndSync(
                context, enabled, intervalHours, wifiOnly, notificationsEnabled,
            )
            _uiState.update {
                it.copy(
                    showUpdateSettingsDialog = false,
                    autoCheckIntervalHours = persisted,
                    autoCheckWifiOnly = wifiOnly,
                    updateNotificationsEnabled = notificationsEnabled,
                )
            }
            refreshNextScheduledCheck()
        }
    }

    fun showSourceTokensDialog(show: Boolean) {
        _uiState.update { it.copy(showSourceTokensDialog = show) }
    }

    fun saveSourceTokens(githubToken: String, gitlabToken: String, codebergToken: String) {
        viewModelScope.launch {
            context.dataStore.edit { prefs ->
                prefs[SharedPrefsKeys.GITHUB_PAT_TOKEN] = githubToken
                prefs[SharedPrefsKeys.GITLAB_PAT_TOKEN] = gitlabToken
                prefs[SharedPrefsKeys.CODEBERG_PAT_TOKEN] = codebergToken
            }
            _uiState.update {
                it.copy(
                    showSourceTokensDialog = false,
                    githubToken = githubToken,
                    gitlabToken = gitlabToken,
                    codebergToken = codebergToken,
                )
            }
        }
    }

    fun getTokenForUrl(url: String): String? {
        val state = _uiState.value
        val lower = url.lowercase()
        return when {
            lower.contains("github.com") -> state.githubToken.takeIf { it.isNotBlank() }
            lower.contains("gitlab.com") -> state.gitlabToken.takeIf { it.isNotBlank() }
            lower.contains("codeberg.org") -> state.codebergToken.takeIf { it.isNotBlank() }
            else -> null
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onCategorySelected(category: String?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun updateAppCategory(packageName: String, category: String?) {
        viewModelScope.launch {
            val app = _uiState.value.trackedApps.firstOrNull { it.packageName == packageName } ?: return@launch
            val updated = app.copy(category = category?.takeIf { it.isNotBlank() })
            repository.saveTrackedApp(updated)
        }
    }

    fun onSortOptionChanged(option: AppSortOption) {
        _uiState.update { it.copy(sortOption = option) }
    }

    fun selectAppForDetail(app: TrackedApp?) {
        _uiState.update { state ->
            val updatedRecent = if (app != null) {
                state.recentlyAddedPackages - app.packageName
            } else {
                state.recentlyAddedPackages
            }
            state.copy(selectedAppForDetail = app, recentlyAddedPackages = updatedRecent)
        }
    }

    fun updateTrackedApp(app: TrackedApp) {
        viewModelScope.launch {
            repository.saveTrackedApp(app)
            if (_uiState.value.selectedAppForDetail?.packageName == app.packageName) {
                _uiState.update { it.copy(selectedAppForDetail = app) }
            }
        }
    }

    fun showAddDialog(show: Boolean) {
        _uiState.update { it.copy(showAddDialog = show, error = null) }
    }

    fun showAppPickerDialog(show: Boolean) {
        _uiState.update { it.copy(showAppPickerDialog = show) }
    }

    fun loadInstalledApps(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingInstalledApps = true) }
            val trackedPkgSet = _uiState.value.trackedApps.map { it.packageName }.toSet()
            val appList = InstalledAppsLoader.load(context, trackedPkgSet)
            _uiState.update { it.copy(installedApps = appList, isLoadingInstalledApps = false) }
        }
    }

    fun checkAllUpdates() {
        if (_uiState.value.isChecking) return
        if (_uiState.value.hasRadarProAccess) {
            scanCommunityRadar()
        }
        viewModelScope.launch {
            val apps = _uiState.value.trackedApps
            if (apps.isEmpty()) return@launch
            _uiState.update { it.copy(isChecking = true, error = null, checkingProgress = Pair(0, apps.size)) }
            try {
                apps.forEachIndexed { index, app ->
                    _uiState.update {
                        it.copy(
                            checkingProgress = Pair(index + 1, apps.size),
                            checkingPackageNames = setOf(app.packageName),
                        )
                    }
                    val token = getTokenForUrl(app.sourceUrl)
                    runCatching {
                        repository.checkForUpdate(app.packageName, token)
                    }.onFailure { err ->
                        Timber.w(err, "Update check failed for ${app.packageName}")
                    }
                }
                context.dataStore.edit { prefs ->
                    prefs[SharedPrefsKeys.UPDATE_CHECK_LAST_SUCCESS_AT] = System.currentTimeMillis()
                }
                val freshApps = _uiState.value.trackedApps
                val foundCount = freshApps.count { it.hasUpdate }
                val message = if (foundCount > 0) {
                    context.getString(R.string.updates_check_completed_found, foundCount)
                } else {
                    context.getString(R.string.updates_check_completed_none)
                }
                _events.send(UpdatesUiEvent.ShowToast(message))
            } catch (e: Exception) {
                Timber.e(e, "Check all updates failed")
                _uiState.update { it.copy(error = e.message ?: "Failed to check updates") }
            } finally {
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        checkingProgress = null,
                        checkingPackageNames = emptySet(),
                    )
                }
            }
        }
    }

    fun checkSingleUpdate(packageName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(checkingPackageNames = it.checkingPackageNames + packageName) }
            try {
                val app = _uiState.value.trackedApps.firstOrNull { it.packageName == packageName }
                val token = app?.sourceUrl?.let { getTokenForUrl(it) }
                repository.checkForUpdate(packageName, token)
                val updatedApp = _uiState.value.trackedApps.firstOrNull { it.packageName == packageName }
                val message = if (updatedApp?.hasUpdate == true) {
                    context.getString(
                        R.string.updates_check_single_found,
                        updatedApp.appName,
                        updatedApp.latestVersionName.orEmpty(),
                    )
                } else {
                    context.getString(
                        R.string.updates_check_single_none,
                        updatedApp?.appName ?: packageName,
                    )
                }
                _events.send(UpdatesUiEvent.ShowToast(message))
            } catch (e: Exception) {
                Timber.e(e, "Check update failed for $packageName")
            } finally {
                _uiState.update { it.copy(checkingPackageNames = it.checkingPackageNames - packageName) }
            }
        }
    }

    fun addTrackedAppFromUrl(
        context: Context,
        url: String,
        includePrereleases: Boolean = false,
        apiToken: String? = null,
        targetPackageName: String? = null,
        category: String? = null,
        onSuccess: () -> Unit = {},
    ) {
        val effectiveToken = apiToken?.takeIf { it.isNotBlank() } ?: getTokenForUrl(url)
        viewModelScope.launch {
            _uiState.update { it.copy(isAdding = true, error = null) }
            val result = addTrackedAppUseCase.execute(
                context = context,
                url = url,
                includePrereleases = includePrereleases,
                effectiveToken = effectiveToken,
                targetPackageName = targetPackageName,
                category = category,
            )
            result.fold(
                onSuccess = { trackedApp ->
                    repository.saveTrackedApp(trackedApp)
                    _uiState.update { state ->
                        val nextCategory = com.techfox.pixelinstaller.updater.worker.UpdateCheckScheduleHelper
                            .resolveCategoryAfterAdd(state.selectedCategory, trackedApp)
                        state.copy(
                            isAdding = false,
                            showAddDialog = false,
                            showAppPickerDialog = false,
                            selectedCategory = nextCategory,
                            recentlyAddedPackages = listOf(trackedApp.packageName) +
                                (state.recentlyAddedPackages - trackedApp.packageName),
                        )
                    }
                    onSuccess()
                },
                onFailure = { e ->
                    Timber.e(e, "Add tracked app failed for $url")
                    _uiState.update { it.copy(isAdding = false, error = e.message ?: "Failed to add app") }
                },
            )
        }
    }

    fun exportTrackedAppsJson(): String = TrackedAppsBackupHelper.exportToJson(_uiState.value.trackedApps)

    fun importTrackedAppsFromJson(jsonContent: String, onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAdding = true) }
            try {
                val imported = TrackedAppsBackupHelper.importFromJson(jsonContent)
                for (app in imported) {
                    repository.saveTrackedApp(app)
                }
                onComplete(imported.size)
            } catch (e: Exception) {
                Timber.e(e, "Import tracked apps failed")
                _uiState.update { it.copy(error = "Failed to import apps: ${e.message}") }
            } finally {
                _uiState.update { it.copy(isAdding = false) }
            }
        }
    }

    fun removeTrackedApp(packageName: String) {
        viewModelScope.launch {
            // The built-in self-update entry cannot be deleted.
            val app = _uiState.value.trackedApps.firstOrNull { it.packageName == packageName }
            if (app != null && DefaultAppSeeder.isSelfUpdateApp(app)) return@launch
            repository.removeTrackedApp(packageName)
            _uiState.update { state ->
                state.copy(recentlyAddedPackages = state.recentlyAddedPackages - packageName)
            }
        }
    }

    fun cancelDownload(packageName: String) = downloadDelegate.cancelDownload(packageName)

    fun downloadAndInstall(
        context: Context,
        app: TrackedApp,
        apiToken: String? = null,
        onComplete: (() -> Unit)? = null,
    ) = downloadDelegate.downloadAndInstall(context, app, apiToken, onComplete)

    fun updateAll(context: Context, apiToken: String? = null) = downloadDelegate.updateAll(context, apiToken)

    fun showOriginalChangelog(app: TrackedApp) = changelogAiDelegate.showOriginal(app)

    fun translateChangelog(app: TrackedApp) = changelogAiDelegate.translate(app)

    fun summarizeChangelog(app: TrackedApp) = changelogAiDelegate.summarize(app)
}
