package com.techfox.pixelinstaller.presentation.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.billing.BillingManager
import com.techfox.pixelinstaller.core.presentation.adaptive.MaxWidthContainer
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.domain.model.ExternalOpenMode
import com.techfox.pixelinstaller.domain.model.InstallUiStyle
import com.techfox.pixelinstaller.presentation.composable.EmptyStateView
import com.techfox.pixelinstaller.presentation.composable.UniversalSearchBar
import com.techfox.pixelinstaller.presentation.setting.backup.BackupViewModel
import com.techfox.pixelinstaller.presentation.setting.components.SettingProBanner
import com.techfox.pixelinstaller.presentation.setting.components.SettingSheetsHost
import com.techfox.pixelinstaller.presentation.setting.components.matchesQuery
import com.techfox.pixelinstaller.presentation.setting.sections.SettingsHubSections
import com.techfox.pixelinstaller.telemetry.Telemetry
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun SettingScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val externalOpenMode by viewModel.externalOpenMode.collectAsState()
    val installUiStyle by viewModel.installUiStyle.collectAsState()
    val analyticsEnabled by viewModel.analyticsEnabled.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { stringRes ->
            android.widget.Toast.makeText(context, stringRes, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    SettingUi(
        modifier = modifier,
        uiState = uiState,
        externalOpenMode = externalOpenMode,
        onExternalOpenModeChanged = viewModel::setExternalOpenMode,
        installUiStyle = installUiStyle,
        onInstallUiStyleChanged = viewModel::setInstallUiStyle,
        onReplayTutorial = {
            context.startActivity(
                android.content.Intent(context, com.techfox.pixelinstaller.MainActivity::class.java)
                    .putExtra(com.techfox.pixelinstaller.MainActivity.EXTRA_SHOW_ONBOARDING, true)
            )
        },
        onDeleteApkChanged = viewModel::setDeleteApkAfterInstall,
        onAutoOpenAfterInstallChanged = viewModel::setAutoOpenAfterInstall,
        onLanguageClick = {
            context.startActivity(android.content.Intent(context, com.techfox.pixelinstaller.presentation.setting.language.LanguageActivity::class.java))
        },
        onSyncRequirePinChanged = viewModel::setSyncRequirePin,
        onSyncPinCodeChanged = viewModel::setSyncPinCode,
        onSyncServerPortChanged = viewModel::setSyncServerPort,
        onAutoConfirmExternalInstallChanged = viewModel::setAutoConfirmExternalInstall,
        onShowDownloadTabChanged = viewModel::setShowDownloadTab,
        onDefaultInstallerChanged = viewModel::toggleDefaultInstaller,
        onDefaultUninstallerChanged = viewModel::toggleDefaultUninstaller,
        onProfilesClick = {
            context.startActivity(android.content.Intent(context, com.techfox.pixelinstaller.presentation.setting.profile.ProfileActivity::class.java))
        },
        analyticsEnabled = analyticsEnabled,
        onAnalyticsEnabledChanged = viewModel::setAnalyticsEnabled,
        onToggleSecurityScan = viewModel::setVirusTotalDisabled,
    )
}

@Composable
private fun SettingUi(
    modifier: Modifier = Modifier,
    uiState: SettingUiState = SettingUiState(),
    externalOpenMode: ExternalOpenMode = ExternalOpenMode.Dialog,
    onExternalOpenModeChanged: (ExternalOpenMode) -> Unit = {},
    installUiStyle: InstallUiStyle = InstallUiStyle.Dialog,
    onInstallUiStyleChanged: (InstallUiStyle) -> Unit = {},
    onReplayTutorial: () -> Unit = {},
    onDeleteApkChanged: (Boolean) -> Unit = {},
    onAutoOpenAfterInstallChanged: (Boolean) -> Unit = {},
    onLanguageClick: () -> Unit = {},
    onSyncRequirePinChanged: (Boolean) -> Unit = {},
    onSyncPinCodeChanged: (String) -> Unit = {},
    onSyncServerPortChanged: (String) -> Unit = {},
    onAutoConfirmExternalInstallChanged: (Boolean) -> Unit = {},
    onShowDownloadTabChanged: (Boolean) -> Unit = {},
    onDefaultInstallerChanged: (Boolean) -> Unit = {},
    onDefaultUninstallerChanged: (Boolean) -> Unit = {},
    onProfilesClick: () -> Unit = {},
    analyticsEnabled: Boolean = true,
    onAnalyticsEnabledChanged: (Boolean) -> Unit = {},
    onToggleSecurityScan: (Boolean) -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val backupViewModel: BackupViewModel = koinViewModel()
    var openRestorePicker by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showSyncOptionsSheet by rememberSaveable { mutableStateOf(false) }
    var showUpgradeProSheet by rememberSaveable { mutableStateOf(false) }
    var showApkMirrorHistorySheet by rememberSaveable { mutableStateOf(false) }
    val apkMirrorService: com.techfox.pixelinstaller.data.remote.apkmirror.ApkMirrorService = koinInject()
    var showManageVisibleTabsSheet by rememberSaveable { mutableStateOf(false) }
    val billingManager: BillingManager = koinInject()
    val isProUser by billingManager.isProUser.collectAsState()
    val proEntitlement by billingManager.proEntitlement.collectAsState()

    LaunchedEffect(Unit) {
        billingManager.startConnection()
    }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Settings search. Filters per-item (discrete rows hide individually) and per-section
    // (a section disappears entirely when nothing under it matches). Survives rotation.
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val q = searchQuery.trim()

    var searchActive by rememberSaveable { mutableStateOf(searchQuery.isNotBlank()) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchActive) {
        if (searchActive) {
            // Small delay to ensure the search bar is mounted before requesting focus.
            kotlinx.coroutines.delay(100.milliseconds)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.setting_title),
                    )
                },
                actions = {
                    ExpressiveIconButton(
                        onClick = {
                            if (searchActive) {
                                searchQuery = ""
                                searchActive = false
                            } else {
                                searchActive = true
                            }
                        },
                        icon = if (searchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = stringResource(
                            if (searchActive) R.string.uninstall_search_close_cd
                            else R.string.uninstall_search_open_cd,
                        ),
                        containerColor = Color.Transparent,
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        MaxWidthContainer(
            maxWidth = 720.dp,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            UniversalSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                active = searchActive,
                onActiveChange = { searchActive = it },
                placeholder = stringResource(R.string.setting_search_hint),
                focusRequester = searchFocusRequester,
            )

            // Resolve searchable labels here (composable scope) so the LazyListScope `if`
            // gates below — which aren't composable — can decide section visibility without
            // calling stringResource. `matchesQuery` returns true on a blank query, so the
            // full list renders when search is empty.
            val installLabels = listOf(
                stringResource(R.string.setting_use_dhizuku_title), "dhizuku",
                stringResource(R.string.setting_install_mode_title), "shizuku", "root", "default",
                stringResource(R.string.setting_section_install_options),
                "downgrade", "replace", "permission", "test", "bypass", "source", "rollback",
                stringResource(R.string.setting_delete_apk_title),
                stringResource(R.string.setting_auto_open_title),
                stringResource(R.string.setting_auto_confirm_title),
                stringResource(R.string.setting_show_download_tab_title),
                stringResource(R.string.setting_download_threads_title), "download", "thread", "connection", "luồng",
                stringResource(R.string.setting_default_installer_title),
                stringResource(R.string.setting_default_uninstaller_title), "uninstaller",
                stringResource(R.string.setting_auto_approve_title),
                "auto approve", "whitelist", "trusted",
                stringResource(R.string.setting_keystore_library_title),
                "keystore", "sign", "resign", "signing", "jks", "pkcs12", "p12", "bks",
            )
            val profileLabels = listOf(
                stringResource(R.string.setting_profiles_title),
                stringResource(R.string.setting_profiles_subtitle), "profile",
            )
            val interfaceLabels = listOf(
                "interface",
                stringResource(R.string.theme_screen_title),
                stringResource(R.string.setting_language_title),
                stringResource(R.string.setting_manage_visible_tabs_title),
                "tabs",
            )
            val securityLabels = listOf("security", "lock", "biometric", "fingerprint", "installations", "uninstalls",
                stringResource(R.string.setting_blacklist_title), "blacklist", "block",
            )
            val syncLabels = listOf("sync", "port", "pin")
            val backupLabels = listOf(stringResource(R.string.setting_section_backup), "backup", "restore", "export", "import")
            val advancedLabels = listOf("advanced", "security", "bảo mật", "virusdetec")
            val proLabels = listOf("pro", "premium", "upgrade", "subscription", "lifetime", "virustotal")
            val privacyLabels = listOf(
                stringResource(R.string.setting_analytics_title),
                "privacy", "analytics", "crash", "data", "telemetry",
            )
            val aboutLabels = listOf(stringResource(R.string.help_title), "help", "tutorial",
                "about", "diagnostics",
                stringResource(R.string.setting_section_about),
            )

            // Whether any (currently-applicable) section survives the filter — drives the
            // "no results" state. Shizuku/Root only count when they'd be shown at all.
            val isBillingAvailable by billingManager.isBillingAvailable.collectAsState()
            val anyVisible = ((isBillingAvailable || isProUser) && matchesQuery(q, proLabels)) ||
                    matchesQuery(q, installLabels) ||
                    matchesQuery(q, profileLabels) ||
                    matchesQuery(q, interfaceLabels) ||
                    matchesQuery(q, securityLabels) ||
                    matchesQuery(q, syncLabels) ||
                    matchesQuery(q, backupLabels) ||
                    matchesQuery(q, advancedLabels) ||
                    (Telemetry.isCollecting && matchesQuery(q, privacyLabels)) ||
                    matchesQuery(q, aboutLabels)

            androidx.compose.animation.Crossfade(
                targetState = uiState.isLoading,
                label = "SettingsLoading",
                modifier = Modifier.fillMaxSize()
            ) { isLoading ->
                if (isLoading) {
                    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize())
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = navBarPadding + 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                // ── Pro Banner ───────────────────────────────
                if (matchesQuery(q, proLabels)) item {
                    SettingProBanner(
                        isProUser = isProUser,
                        proEntitlement = proEntitlement,
                        isBillingAvailable = isBillingAvailable,
                        onUpgradeClick = { showUpgradeProSheet = true },
                    )
                }

                // ── Settings Hub Sections ────────────────────
                SettingsHubSections(
                    q = q,
                    context = context,
                    uiState = uiState,
                    analyticsEnabled = analyticsEnabled,
                    onAnalyticsEnabledChanged = onAnalyticsEnabledChanged,
                    onLanguageClick = onLanguageClick,
                    onManageVisibleTabsClick = { showManageVisibleTabsSheet = true },
                    onProfilesClick = onProfilesClick,
                    onOpenSyncOptions = { showSyncOptionsSheet = true },
                    onExportClick = { backupViewModel.showExportSheet(true) },
                    onRestoreClick = { openRestorePicker?.invoke() },
                    onCloudSyncClick = { backupViewModel.showCloudSyncSheet(true) },
                    showApkMirrorHistory = apkMirrorService.isConfigured(),
                    onApkMirrorHistoryClick = { showApkMirrorHistorySheet = true },
                    onReplayTutorial = onReplayTutorial,
                )

                if (q.isNotBlank() && !anyVisible) item {
                    EmptyStateView(
                        icon = Icons.Rounded.SearchOff,
                        title = stringResource(R.string.setting_search_no_results),
                        subtitle = stringResource(R.string.setting_search_no_results_sub, q),
                        modifier = Modifier
                            .fillParentMaxWidth()
                            .padding(top = 48.dp, start = 32.dp, end = 32.dp),
                    )
                }
            } // end of LazyColumn
                } // end of else
            } // end of Crossfade
        } // end of Column
        } // end of MaxWidthContainer
    } // end of Scaffold

    if (showApkMirrorHistorySheet) {
        com.techfox.pixelinstaller.presentation.apkmirror.ApkMirrorHistorySheet(
            onDismiss = { showApkMirrorHistorySheet = false },
            service = apkMirrorService,
        )
    }

    SettingSheetsHost(
        backupViewModel = backupViewModel,
        onPickerReady = { openRestorePicker = it },
        showSyncOptionsSheet = showSyncOptionsSheet,
        onDismissSyncOptionsSheet = { showSyncOptionsSheet = false },
        showUpgradeProSheet = showUpgradeProSheet,
        onDismissUpgradeProSheet = { showUpgradeProSheet = false },
        billingManager = billingManager,
        uiState = uiState,
        onSyncServerPortChanged = onSyncServerPortChanged,
        onSyncRequirePinChanged = onSyncRequirePinChanged,
        onSyncPinCodeChanged = onSyncPinCodeChanged,
    )

    if (showManageVisibleTabsSheet) {
        com.techfox.pixelinstaller.presentation.setting.components.ManageVisibleTabsBottomSheet(
            onDismiss = { showManageVisibleTabsSheet = false },
        )
    }
} // end of SettingUi
