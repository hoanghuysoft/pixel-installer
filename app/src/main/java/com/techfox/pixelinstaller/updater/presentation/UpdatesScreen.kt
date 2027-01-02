package com.techfox.pixelinstaller.updater.presentation

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.presentation.adaptive.AdaptiveTwoPane
import com.techfox.pixelinstaller.core.presentation.adaptive.LocalAdaptiveLayoutInfo
import com.techfox.pixelinstaller.core.presentation.adaptive.MaxWidthContainer
import com.techfox.pixelinstaller.core.ui.component.EmptyStateView
import com.techfox.pixelinstaller.core.ui.component.PrimaryTextTabs
import com.techfox.pixelinstaller.core.ui.theme.Spacing
import com.techfox.pixelinstaller.updater.domain.matcher.SmartAbiMatcher
import com.techfox.pixelinstaller.updater.domain.model.TrackedApp
import com.techfox.pixelinstaller.updater.presentation.component.CommunityRadarSection
import com.techfox.pixelinstaller.updater.presentation.component.TrackedAppCard
import com.techfox.pixelinstaller.updater.presentation.component.UpdaterSearchBar
import com.techfox.pixelinstaller.updater.presentation.component.UpdatesSkeleton
import com.techfox.pixelinstaller.updater.presentation.component.UpdatesTopAppBar
import com.techfox.pixelinstaller.updater.presentation.dialog.AppFilePickerDialog
import com.techfox.pixelinstaller.updater.presentation.dialog.EditCategoryDialog
import com.techfox.pixelinstaller.updater.presentation.dialog.SourceTokensDialog
import com.techfox.pixelinstaller.updater.presentation.dialog.TrackedAppDetailBottomSheet
import com.techfox.pixelinstaller.updater.presentation.dialog.TrackedAppDetailContent
import kotlinx.coroutines.launch

private fun needsAssetPicker(app: TrackedApp): Boolean =
    app.availableAssets.size > 1 &&
        (app.customRegexFilter.isNullOrBlank() || app.latestDownloadUrl.isNullOrBlank())

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdatesScreen(
    modifier: Modifier = Modifier,
    viewModel: UpdatesViewModel,
    onNavigateToAddApp: () -> Unit,
    onBackClick: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val pullRefreshState = rememberPullToRefreshState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())

    var searchActive by rememberSaveable { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    var appToEditCategory by remember { mutableStateOf<TrackedApp?>(null) }
    var appForFilePicker by remember { mutableStateOf<TrackedApp?>(null) }

    LaunchedEffect(searchActive) {
        if (searchActive) {
            searchFocusRequester.requestFocus()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val stream = context.contentResolver.openInputStream(uri)
                val jsonString = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (jsonString.isNotBlank()) {
                    viewModel.importTrackedAppsFromJson(jsonString) { count ->
                        scope.launch {
                            snackbarHostState.showSnackbar(resources.getString(R.string.updates_import_success, count))
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UpdatesUiEvent.ShowToast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                UpdatesUiEvent.OpenAiSettings -> {
                    context.startActivity(
                        Intent(
                            context,
                            com.techfox.pixelinstaller.presentation.setting.ai.AiSettingActivity::class.java,
                        ),
                    )
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshInstalledVersions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val useTwoPane = adaptiveInfo.useTwoPane

    val listPane: @Composable () -> Unit = {
        Scaffold(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                UpdatesTopAppBar(
                    uiState = uiState,
                    context = context,
                    searchActive = searchActive,
                    scrollBehavior = scrollBehavior,
                    onToggleSearch = {
                        searchActive = !searchActive
                        if (!searchActive) {
                            viewModel.onSearchQueryChanged("")
                        }
                    },
                    onBackClick = onBackClick,
                    onUpdateAll = { viewModel.updateAll(context) },
                    onSortOptionChanged = viewModel::onSortOptionChanged,
                    onUpdateSettingsClick = { viewModel.showUpdateCheckSettingsDialog(true) },
                    onTokensClick = { viewModel.showSourceTokensDialog(true) },
                    onImportClick = { importLauncher.launch("*/*") },
                    onExportClick = {
                        val jsonString = viewModel.exportTrackedAppsJson()
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_TEXT, jsonString)
                            putExtra(Intent.EXTRA_TITLE, "universal_installer_apps.json")
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Export Tracked Apps"))
                    },
                )
            },
            floatingActionButtonPosition = if (adaptiveInfo.useNavigationRail) FabPosition.Start else FabPosition.End,
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = onNavigateToAddApp,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.updates_track_app)) },
                    shape = MaterialTheme.shapes.large,
                    modifier = if (adaptiveInfo.useNavigationRail) Modifier.navigationBarsPadding() else Modifier,
                )
            },
            bottomBar = bottomBar,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            PullToRefreshBox(
                isRefreshing = uiState.isChecking,
                onRefresh = { viewModel.checkAllUpdates() },
                state = pullRefreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = pullRefreshState,
                        isRefreshing = uiState.isChecking,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                MaxWidthContainer(
                    maxWidth = if (useTwoPane) 1120.dp else 680.dp,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        UpdaterSearchBar(
                            query = uiState.searchQuery,
                            onQueryChange = viewModel::onSearchQueryChanged,
                            active = searchActive,
                            focusRequester = searchFocusRequester,
                        )

                        CheckingProgress(uiState = uiState)

                        val allLabel = stringResource(R.string.updates_filter_all)
                        val installedLabel = stringResource(R.string.updates_filter_installed)
                        val notInstalledLabel = stringResource(R.string.updates_filter_not_installed)
                        val updatesLabel = stringResource(R.string.updates_filter_updates)
                        val tabTitles = remember(
                            allLabel,
                            installedLabel,
                            notInstalledLabel,
                            updatesLabel,
                            uiState.installedCount,
                            uiState.notInstalledCount,
                            uiState.updateCount,
                            uiState.categories,
                        ) {
                            buildList {
                                add(allLabel)
                                add(if (uiState.installedCount > 0) "$installedLabel (${uiState.installedCount})" else installedLabel)
                                add(if (uiState.notInstalledCount > 0) "$notInstalledLabel (${uiState.notInstalledCount})" else notInstalledLabel)
                                add(if (uiState.updateCount > 0) "$updatesLabel (${uiState.updateCount})" else updatesLabel)
                                addAll(uiState.categories)
                            }
                        }
                        val tabValues = remember(uiState.categories) {
                            buildList {
                                add(null)
                                add(UpdatesUiState.CATEGORY_INSTALLED)
                                add(UpdatesUiState.CATEGORY_NOT_INSTALLED)
                                add(UpdatesUiState.CATEGORY_UPDATES)
                                addAll(uiState.categories)
                            }
                        }
                        val selectedTabIndex = tabValues.indexOf(uiState.selectedCategory).takeIf { it >= 0 } ?: 1

                        if (uiState.isLoading) {
                            UpdatesSkeleton()
                        } else if (uiState.trackedApps.isEmpty()) {
                            val showRadar = showRadarFor(uiState, null)
                            if (!showRadar) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(Spacing.XXL),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EmptyStateView(
                                        icon = Icons.Rounded.CloudDownload,
                                        title = stringResource(R.string.updates_no_apps_title),
                                        subtitle = stringResource(R.string.updates_no_apps_subtitle),
                                        actionLabel = stringResource(R.string.updates_track_first_app),
                                        onAction = onNavigateToAddApp,
                                        illustrationRes = R.drawable.mascot_updates,
                                    )
                                }
                            } else {
                                UpdatesAppList(
                                    apps = emptyList(),
                                    showRadar = true,
                                    showEmptyTrackedItem = true,
                                    uiState = uiState,
                                    useTwoPane = useTwoPane,
                                    onNavigateToAddApp = onNavigateToAddApp,
                                    onEditCategoryClick = { appToEditCategory = it },
                                    onFilePickerClick = { appForFilePicker = it },
                                    viewModel = viewModel,
                                )
                            }
                        } else {
                            PrimaryTextTabs(
                                titles = tabTitles,
                                selectedTabIndex = selectedTabIndex,
                                onTabSelected = { index ->
                                    viewModel.onCategorySelected(tabValues.getOrNull(index))
                                },
                                modifier = Modifier.weight(1f),
                            ) { page ->
                                val category = tabValues.getOrNull(page)
                                val apps = uiState.filteredAppsFor(category)
                                val showRadar = showRadarFor(uiState, category)
                                if (apps.isEmpty() && !showRadar) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(Spacing.XXL),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        EmptyStateView(
                                            icon = Icons.Rounded.SearchOff,
                                            title = stringResource(R.string.updates_no_results_title),
                                            subtitle = if (uiState.searchQuery.isNotBlank()) {
                                                stringResource(R.string.updates_no_results_subtitle, uiState.searchQuery)
                                            } else {
                                                stringResource(R.string.updates_no_apps_subtitle)
                                            },
                                        )
                                    }
                                } else {
                                    UpdatesAppList(
                                        apps = apps,
                                        showRadar = showRadar,
                                        showEmptyTrackedItem = false,
                                        uiState = uiState,
                                        useTwoPane = useTwoPane,
                                        onNavigateToAddApp = onNavigateToAddApp,
                                        onEditCategoryClick = { appToEditCategory = it },
                                        onFilePickerClick = { appForFilePicker = it },
                                        viewModel = viewModel,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (useTwoPane) {
        AdaptiveTwoPane(
            firstWeight = 0.50f,
            first = listPane,
            second = {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        val selectedApp = uiState.selectedAppForDetail
                        if (selectedApp != null) {
                            TrackedAppDetailContent(
                                app = selectedApp,
                                onDismiss = { viewModel.selectAppForDetail(null) },
                                onUpdateApp = { updatedApp ->
                                    viewModel.updateTrackedApp(updatedApp)
                                },
                                onDeleteApp = { appToDelete ->
                                    viewModel.removeTrackedApp(appToDelete.packageName)
                                    viewModel.selectAppForDetail(null)
                                },
                                onCheckUpdate = { appToCheck ->
                                    viewModel.checkSingleUpdate(appToCheck.packageName)
                                },
                                onDownloadAndInstall = { appToInstall ->
                                    if (needsAssetPicker(appToInstall)) {
                                        appForFilePicker = appToInstall
                                    } else {
                                        viewModel.downloadAndInstall(context, appToInstall)
                                    }
                                },
                                changelogAiEntry = uiState.changelogAiEntryFor(selectedApp),
                                onShowOriginalChangelog = { viewModel.showOriginalChangelog(selectedApp) },
                                onTranslateChangelog = { viewModel.translateChangelog(selectedApp) },
                                onSummarizeChangelog = { viewModel.summarizeChangelog(selectedApp) },
                                modifier = Modifier.padding(top = Spacing.L),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(Spacing.XXL),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyStateView(
                                    icon = Icons.Rounded.CloudDownload,
                                    title = stringResource(R.string.nav_updates),
                                    subtitle = stringResource(R.string.updates_no_apps_subtitle),
                                )
                            }
                        }
                    }
                }
            },
        )
    } else {
        listPane()
    }

    if (appToEditCategory != null) {
        val currentApp = appToEditCategory!!
        EditCategoryDialog(
            appName = currentApp.appName,
            currentCategory = currentApp.category,
            existingCategories = uiState.categories,
            onDismiss = { appToEditCategory = null },
            onConfirm = { newCategory ->
                viewModel.updateAppCategory(currentApp.packageName, newCategory)
                appToEditCategory = null
            },
        )
    }

    if (!useTwoPane && uiState.selectedAppForDetail != null) {
        val detailApp = uiState.selectedAppForDetail!!
        TrackedAppDetailBottomSheet(
            app = detailApp,
            onDismiss = { viewModel.selectAppForDetail(null) },
            onUpdateApp = { updatedApp ->
                viewModel.updateTrackedApp(updatedApp)
            },
            onDeleteApp = { appToDelete ->
                viewModel.removeTrackedApp(appToDelete.packageName)
                viewModel.selectAppForDetail(null)
            },
            onCheckUpdate = { appToCheck ->
                viewModel.checkSingleUpdate(appToCheck.packageName)
            },
            onDownloadAndInstall = { appToInstall ->
                if (needsAssetPicker(appToInstall)) {
                    appForFilePicker = appToInstall
                } else {
                    viewModel.downloadAndInstall(context, appToInstall)
                }
            },
            changelogAiEntry = uiState.changelogAiEntryFor(detailApp),
            onShowOriginalChangelog = { viewModel.showOriginalChangelog(detailApp) },
            onTranslateChangelog = { viewModel.translateChangelog(detailApp) },
            onSummarizeChangelog = { viewModel.summarizeChangelog(detailApp) },
        )
    }

    if (appForFilePicker != null) {
        val currentApp = appForFilePicker!!
        AppFilePickerDialog(
            appName = currentApp.appName,
            assets = currentApp.availableAssets,
            currentDownloadUrl = currentApp.latestDownloadUrl,
            onDismiss = { appForFilePicker = null },
            onConfirm = { chosenAsset ->
                val inferredRegex = SmartAbiMatcher.inferVariantRegex(
                    chosenAssetName = chosenAsset.name,
                    allAssets = currentApp.availableAssets,
                )
                val chosenApp = currentApp.copy(
                    latestDownloadUrl = chosenAsset.downloadUrl,
                    customRegexFilter = inferredRegex ?: currentApp.customRegexFilter,
                )
                viewModel.updateTrackedApp(chosenApp)
                viewModel.downloadAndInstall(context, chosenApp)
                appForFilePicker = null
            },
        )
    }

    if (uiState.showSourceTokensDialog) {
        SourceTokensDialog(
            initialGithubToken = uiState.githubToken,
            initialGitlabToken = uiState.gitlabToken,
            initialCodebergToken = uiState.codebergToken,
            onDismiss = { viewModel.showSourceTokensDialog(false) },
            onSave = { gh, gl, cb ->
                viewModel.saveSourceTokens(gh, gl, cb)
            },
        )
    }

    if (uiState.showUpdateSettingsDialog) {
        com.techfox.pixelinstaller.updater.presentation.dialog.UpdateCheckSettingsDialog(
            intervalHours = uiState.autoCheckIntervalHours,
            wifiOnly = uiState.autoCheckWifiOnly,
            notificationsEnabled = uiState.updateNotificationsEnabled,
            lastSuccessfulCheckAt = uiState.lastSuccessfulCheckAt,
            nextScheduledCheckAt = uiState.nextScheduledCheckAt,
            onDismiss = { viewModel.showUpdateCheckSettingsDialog(false) },
            onSave = { enabled, intervalHours, wifiOnly, notificationsEnabled ->
                viewModel.saveUpdateCheckSettings(enabled, intervalHours, wifiOnly, notificationsEnabled)
            },
        )
    }
}

private fun showRadarFor(uiState: UpdatesUiState, category: String?): Boolean =
    uiState.searchQuery.isBlank() &&
        (category == null || category == UpdatesUiState.CATEGORY_INSTALLED || category == UpdatesUiState.CATEGORY_UPDATES) &&
        (uiState.totalSideloadedCount > 0 || uiState.radarUpdates.isNotEmpty() || uiState.isScanningRadar)

@Composable
private fun CheckingProgress(
    uiState: UpdatesUiState,
    modifier: Modifier = Modifier,
) {
    if (uiState.isChecking && uiState.checkingProgress != null) {
        val (current, total) = uiState.checkingProgress
        val progress = if (total > 0) current.toFloat() / total.toFloat() else 0f
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.L, vertical = Spacing.XS),
        ) {
            Text(
                text = stringResource(R.string.updates_checking_progress, current, total),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(Spacing.XS))
            val animatedProgress by animateFloatAsState(
                targetValue = progress.coerceIn(0f, 1f),
                animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                label = "CheckingProgress",
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(MaterialTheme.shapes.small),
            )
        }
    }
}

@Composable
private fun UpdatesAppList(
    apps: List<TrackedApp>,
    showRadar: Boolean,
    showEmptyTrackedItem: Boolean,
    uiState: UpdatesUiState,
    useTwoPane: Boolean,
    onNavigateToAddApp: () -> Unit,
    onEditCategoryClick: (TrackedApp) -> Unit,
    onFilePickerClick: (TrackedApp) -> Unit,
    viewModel: UpdatesViewModel,
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.S,
            end = Spacing.S,
            top = Spacing.M,
            bottom = 100.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        if (showRadar) {
            item(key = "__community_radar_section__") {
                CommunityRadarSection(
                    updates = uiState.radarUpdates,
                    totalSideloadedCount = uiState.totalSideloadedCount,
                    checkedSideloadedCount = uiState.checkedSideloadedCount,
                    isScanning = uiState.isScanningRadar,
                    hasScanned = uiState.hasScannedRadar,
                    hasProAccess = uiState.hasRadarProAccess,
                    onScanClick = { viewModel.scanCommunityRadar() },
                )
            }
        }

        if (showEmptyTrackedItem) {
            item(key = "__empty_tracked_apps__") {
                EmptyStateView(
                    icon = Icons.Rounded.CloudDownload,
                    title = stringResource(R.string.updates_no_apps_title),
                    subtitle = stringResource(R.string.updates_no_apps_subtitle),
                    actionLabel = stringResource(R.string.updates_track_first_app),
                    onAction = onNavigateToAddApp,
                )
            }
        } else {
            items(
                items = apps,
                key = { it.packageName },
            ) { app ->
                TrackedAppCard(
                    app = app,
                    downloadInfo = uiState.downloadProgressMap[app.packageName],
                    isChecking = uiState.checkingPackageNames.contains(app.packageName),
                    isSelected = useTwoPane && uiState.selectedAppForDetail?.packageName == app.packageName,
                    isNewlyAdded = uiState.recentlyAddedPackages.contains(app.packageName),
                    onClick = { viewModel.selectAppForDetail(app) },
                    onUpdateClick = {
                        if (needsAssetPicker(app)) {
                            onFilePickerClick(app)
                        } else {
                            viewModel.downloadAndInstall(context, app)
                        }
                    },
                    onCancelDownloadClick = { viewModel.cancelDownload(app.packageName) },
                    onCheckClick = { viewModel.checkSingleUpdate(app.packageName) },
                    onDeleteClick = { viewModel.removeTrackedApp(app.packageName) },
                    onEditCategoryClick = { onEditCategoryClick(app) },
                    changelogAiEntry = uiState.changelogAiEntryFor(app),
                    onShowOriginalChangelog = { viewModel.showOriginalChangelog(app) },
                    onTranslateChangelog = { viewModel.translateChangelog(app) },
                    onSummarizeChangelog = { viewModel.summarizeChangelog(app) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}
