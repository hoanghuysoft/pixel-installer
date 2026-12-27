package com.techfox.pixelinstaller.presentation.install

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import com.techfox.pixelinstaller.IntentHandoff
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.billing.BillingManager
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.presentation.adaptive.MaxWidthContainer
import com.techfox.pixelinstaller.core.telemetry.AnalyticsHelper
import com.techfox.pixelinstaller.core.telemetry.TelemetryEvents
import com.techfox.pixelinstaller.core.ui.component.PrimaryTextTabs
import com.techfox.pixelinstaller.data.local.InstallHistoryEntity
import com.techfox.pixelinstaller.data.remote.apkmirror.ApkMirrorTarget
import com.techfox.pixelinstaller.domain.model.VtStatus
import com.techfox.pixelinstaller.presentation.apkmirror.ApkMirrorSubmitSheet
import com.techfox.pixelinstaller.presentation.composable.SessionCard
import com.techfox.pixelinstaller.presentation.download.DownloadHistoryActivity
import com.techfox.pixelinstaller.presentation.install.components.DownloadSourceContent
import com.techfox.pixelinstaller.presentation.install.components.InstallTipOverlay
import com.techfox.pixelinstaller.presentation.install.components.InstallTopBarActions
import com.techfox.pixelinstaller.presentation.install.components.PackageDropZone
import com.techfox.pixelinstaller.presentation.install.dialog.detectInstallRisks
import com.techfox.pixelinstaller.presentation.install.util.InstallApkSplitsHelper
import com.techfox.pixelinstaller.presentation.install.util.PackageFileFilter
import com.techfox.pixelinstaller.presentation.install.wear.WearApkSender
import com.techfox.pixelinstaller.presentation.pro.UpgradeProBottomSheet
import com.techfox.pixelinstaller.presentation.setting.PreferencesKeys
import com.techfox.pixelinstaller.presentation.setting.SecurityLevel
import com.techfox.pixelinstaller.presentation.setting.SettingActivity
import com.techfox.pixelinstaller.presentation.sync.SendToTvActivity
import com.techfox.pixelinstaller.presentation.sync.SyncActivity
import com.techfox.pixelinstaller.presentation.sync.SyncState
import com.techfox.pixelinstaller.util.SystemIntentInstaller
import com.techfox.pixelinstaller.util.extension.getDisplayName
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import ru.solrudev.ackpine.splits.SplitPackage
import timber.log.Timber
import androidx.compose.material.icons.rounded.Watch
import ru.solrudev.ackpine.splits.ApkSplits.validate

/** The three pages of the Install home tabs. */
enum class SourceTab { Actions, Download, History }

@Composable
fun InstallScreen(
    modifier: Modifier = Modifier,
    viewModel: InstallViewModel = koinViewModel(),
    onMergeSplits: ((Uri) -> Unit)? = null,
) {
    val context = LocalContext.current
    val resource = LocalResources.current
    val uiState by viewModel.uiState.collectAsState()
    val history by viewModel.history.collectAsState()
    val installGateEnabled by remember(context) {
        // Read the Settings toggle as a Flow so a change in Settings applies on the next
        // confirm without restarting the screen.
        context.dataStore.data.map {
            it[PreferencesKeys.BIOMETRIC_LOCK_INSTALL] ?: false
        }
    }.collectAsState(initial = false)

    val showDownloadTab by remember(context) {
        context.dataStore.data.map {
            it[PreferencesKeys.SHOW_DOWNLOAD_TAB] ?: true
        }
    }.collectAsState(initial = true)

    val deleteApkAfterInstall by remember(context) {
        context.dataStore.data.map {
            it[PreferencesKeys.DELETE_APK_AFTER_INSTALL] ?: false
        }
    }.collectAsState(initial = false)
    var keepApk by rememberSaveable { mutableStateOf(false) }

    // Strict is the only level that treats an unscanned file as a risk and lets the Scan button
    // take the primary slot; Normal keeps VirusTotal available without pushing it.
    val strictVirusTotalCheck by remember(context) {
        context.dataStore.data.map {
            !(it[PreferencesKeys.DISABLE_VIRUSTOTAL] ?: false) && SecurityLevel.from(
                stored = it[PreferencesKeys.SECURITY_LEVEL],
                legacyStrict = it[PreferencesKeys.STRICT_VIRUSTOTAL_CHECK] ?: false,
            ) == SecurityLevel.Strict
        }
    }.collectAsState(initial = false)

    val vtDisabled by remember(context) {
        context.dataStore.data.map { it[PreferencesKeys.DISABLE_VIRUSTOTAL] ?: false }
    }.collectAsState(initial = false)

    // Risk consent gate — populated when the user taps Install on a downgrade or
    // a VirusTotal-flagged APK. We render an AlertDialog over the rest of the screen
    // and only proceed to the biometric gate + confirmInstall after they acknowledge.
    var pendingRisks by remember { mutableStateOf<List<com.techfox.pixelinstaller.presentation.install.dialog.InstallRisk>>(emptyList()) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val securityGate = com.techfox.pixelinstaller.presentation.install.util.rememberInstallSecurityGate(
        context = context,
        onCancel = viewModel::dismissPendingInstall,
    )

    if (pendingRisks.isNotEmpty()) {
        com.techfox.pixelinstaller.presentation.install.dialog.RiskConfirmDialog(
            risks = pendingRisks,
            onConfirm = {
                pendingRisks = emptyList()
                val action = pendingAction
                pendingAction = null
                if (action != null) {
                    securityGate.authenticate(action)
                }
            },
            onCancel = {
                pendingRisks = emptyList()
                pendingAction = null
                viewModel.dismissPendingInstall()
            },
            onPrivilegedUninstall = viewModel::uninstallConflictingApp,
            onExistingAppUninstalled = {
                viewModel.onConflictingAppUninstalled()
                // Both of these only existed because the old copy was installed. Dropping them
                // closes the dialog when nothing else is left to warn about.
                pendingRisks = pendingRisks.filterNot {
                    it is com.techfox.pixelinstaller.presentation.install.dialog.InstallRisk.SignatureMismatch ||
                        it is com.techfox.pixelinstaller.presentation.install.dialog.InstallRisk.Downgrade
                }
            },
        )
    }

    val watchName by viewModel.watchName.collectAsState()
    val isLookingUpWatch by viewModel.isLookingUpWatch.collectAsState()
    val watchApkScanState by viewModel.watchApkScanState.collectAsState()
    var isWatchDialogMinimized by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.watchSendState) {
        if (uiState.watchSendState is WatchSendState.Idle ||
            uiState.watchSendState is WatchSendState.ConfirmNotWatchApp
        ) {
            isWatchDialogMinimized = false
        }
    }
    // Re-checked on every resume so putting the watch on after opening the app still registers.
    if (WearApkSender.isAvailable) {
        LifecycleResumeEffect(Unit) {
            viewModel.refreshWatch()
            onPauseOrDispose {}
        }
    }

    val pendingOriginalUri = viewModel.pendingOriginalUri
    var apkMirrorTarget by remember { mutableStateOf<ApkMirrorTarget?>(null) }
    val pendingApkInfoForMirror = uiState.pendingApkInfo
    val onSubmitToApkMirror: (() -> Unit)? = if (
        pendingApkInfoForMirror != null &&
        pendingOriginalUri != null &&
        pendingApkInfoForMirror.vtResult?.status != VtStatus.MALICIOUS
    ) {
        {
            apkMirrorTarget = ApkMirrorTarget.UriTarget(
                uri = pendingOriginalUri,
                appName = pendingApkInfoForMirror.appName,
                versionName = pendingApkInfoForMirror.versionName,
                fileFormat = pendingApkInfoForMirror.fileFormat,
            )
        }
    } else null
    val canMerge = uiState.pendingApkInfo?.splitEntries?.isNotEmpty() == true && pendingOriginalUri != null
    val onMerge: (() -> Unit)? = if (canMerge) {
        {
            if (onMergeSplits != null) {
                onMergeSplits(pendingOriginalUri)
            } else {
                (context as? InstallActivity)?.requestMergeExternalFile(pendingOriginalUri)
            }
        }
    } else null

    val installError by viewModel.installError.collectAsState()
    val activeDownloads by viewModel.activeDownloads.collectAsState()
    val keystores by viewModel.keystores.collectAsState()
    val resignState = com.techfox.pixelinstaller.presentation.install.dialog.rememberResignSelection(
        apkInfo = uiState.pendingApkInfo,
        keystores = keystores,
        findProposal = viewModel::findKeystoreProposal,
    )
    val batchDetailInitialSection by viewModel.batchDetailInitialSection.collectAsState()

    InstallUi(
        modifier = modifier,
        uiState = uiState,
        activeDownloads = activeDownloads,
        history = history,
        installError = installError,
        showDownloadTab = showDownloadTab,
        vtDisabled = vtDisabled,
        batchDetailInitialSection = batchDetailInitialSection,
        onFilePicked = { uri, splitPackage, fileName ->
            viewModel.parseApkInfo(context, uri, splitPackage, fileName)
        },
        onDownloadFromUrl = { url -> viewModel.downloadFromUrl(context, url) },
        onPauseDownload = viewModel::pauseDownload,
        onResumeDownload = { id -> viewModel.resumeDownload(context, id) },
        onCancelDownloadItem = viewModel::cancelDownloadItem,
        onCancelDownload = viewModel::cancelDownload,
        onDismissDownloadError = viewModel::dismissDownloadError,
        onConfirmInstall = {
            // Risk gate FIRST so the user sees what they're acknowledging — biometric
            // prompts that follow then feel like a confirmation of an explicit choice
            // rather than a surprise after fingerprint auth completes.
            val info = uiState.pendingApkInfo
            val risks = if (info != null) {
                detectInstallRisks(
                    info,
                    strictVirusTotalCheck,
                    vtDisabled = vtDisabled,
                    resigningWithMatchingKey = resignState.isResigningWithInstalledMatch,
                )
            } else emptyList()
            if (risks.isNotEmpty()) {
                pendingRisks = risks
                pendingAction = {
                    val keep = keepApk
                    val resignId = resignState.activeKeystoreId
                    keepApk = false
                    viewModel.confirmInstall(keepApk = keep, resignKeystoreId = resignId)
                }
            } else {
                securityGate.authenticate {
                    val keep = keepApk
                    val resignId = resignState.activeKeystoreId
                    keepApk = false
                    viewModel.confirmInstall(keepApk = keep, resignKeystoreId = resignId)
                }
            }
        },
        onDismissPreview = {
            keepApk = false
            viewModel.dismissPendingInstall()
        },
        onCancel = viewModel::cancelSession,
        onRetry = viewModel::retrySession,
        onDismissSession = viewModel::dismissSession,
        showKeepApkOption = deleteApkAfterInstall,
        keepApk = keepApk,
        onKeepApkChanged = { keepApk = it },
        resignState = resignState,
        onUnblock = viewModel::unblockPackage,
        strictSecurity = strictVirusTotalCheck,
        onClearHistory = viewModel::clearHistory,
        onMergeSplits = onMerge,
        onSubmitToApkMirror = onSubmitToApkMirror,
        onInspectApk = pendingOriginalUri?.let { uri ->
            {
                context.startActivity(
                    com.techfox.pixelinstaller.presentation.manage.inspector.AppInspectorActivity.createFileIntent(
                        context,
                        uri,
                        source = com.techfox.pixelinstaller.core.telemetry.TelemetryEvents.INSPECTOR_SOURCE_INSTALL_PREVIEW,
                    )
                )
            }
        },
        onCheckVirusTotal = { viewModel.scanVirusTotal(context) },
        onStartDeviceScan = { viewModel.startDeviceScan(context) },
        onDismissDeviceScan = viewModel::dismissDeviceScan,
        onPickFromScan = { found -> viewModel.pickFromScan(context, found) },
        onPickManyFromScan = { found -> viewModel.pickManyFromScan(context, found) },
        onDeleteScannedFiles = { found -> viewModel.deleteFoundFiles(context, found) },
        onDismissObbCopy = viewModel::dismissObbCopy,
        onAttachObb = { uri -> viewModel.attachObbFile(context, uri) },
        onRemoveObb = { obb -> viewModel.removeAttachedObb(obb.uri) },
        onGrantObbFolder = viewModel::onObbTreeGranted,
        obbTreeHintUri = viewModel::obbTreeHintUri,
        onOpenDownloadHistory = {
            context.startActivity(Intent(context, DownloadHistoryActivity::class.java))
        },
        onBatchPicked = { uris -> viewModel.parseBatch(context, uris) },
        onBatchToggleEntry = viewModel::toggleBatchSelection,
        onBatchToggleAll = viewModel::setBatchAllSelected,
        onBatchConfirm = {
            val ready = uiState.batchState as? BatchInstallState.Ready
            if (ready != null) {
                val picked = ready.entries.filter { it.selected && it.splitUris.isNotEmpty() }
                val risks = picked.flatMap { 
                    detectInstallRisks(
                        it.apkInfo,
                        strictVirusTotalCheck,
                        vtDisabled = vtDisabled,
                    )
                }.distinct()
                
                if (risks.isNotEmpty()) {
                    pendingRisks = risks
                    pendingAction = viewModel::confirmBatchInstall
                } else {
                    viewModel.confirmBatchInstall()
                }
            }
        },
        onBatchDismiss = viewModel::dismissBatchInstall,
        onSkipBatchParse = viewModel::skipBatchParseAndInstall,
        onSkipParseSingle = viewModel::skipParseAndInstallSingle,
        onToggleSplit = viewModel::toggleSplit,
        onOpenSendToTv = {
            context.startActivity(Intent(context, SendToTvActivity::class.java))
        },
        onOpenSyncServer = {
            context.startActivity(Intent(context, SyncActivity::class.java))
        },
        onSetMergeSplits = viewModel::setMergeSplits,
        onOpenBatchDetail = { uri ->
            viewModel.openBatchDetail(
                uri,
                com.techfox.pixelinstaller.presentation.install.components.ApkDetailSection.INFO,
            )
        },
        onOpenBatchSecurityDetail = { uri ->
            viewModel.openBatchDetail(
                uri,
                com.techfox.pixelinstaller.presentation.install.components.ApkDetailSection.SECURITY,
            )
        },
        onScanBatchEntry = { uri -> viewModel.scanBatchEntry(context, uri) },
        onCloseBatchDetail = viewModel::closeBatchDetail,
        onSaveBatchDetail = viewModel::saveBatchDetail,
        onProfileSelected = { profile ->
            // selectProfile accepts null, so "None" in the batch picker clears the selection.
            viewModel.selectProfile(profile?.id)
        },
        onMappingChanged = viewModel::setAppProfileMapping,
        onToggleAllUsers = viewModel::setAllUsers,
        onSelectUserId = viewModel::setUserId,
        onSelectAbiOverride = viewModel::setAbiOverride,
        onSendToWatch = { uri, name -> viewModel.sendToWatch(uri, name) },
        onSendFoundToWatch = { found -> viewModel.sendFoundFileToWatch(context, found) },
        onRefreshWatch = viewModel::refreshWatch,
        onScanApksForWatch = viewModel::scanApksForWatch,
        watchName = watchName,
        isLookingUpWatch = isLookingUpWatch,
        watchApkScanState = watchApkScanState,
        onCancelWatchSend = viewModel::cancelWatchSend,
        onExpandWatchSendDialog = { isWatchDialogMinimized = false },
    )

    val storageWarning by viewModel.storageWarningInfo.collectAsState()
    storageWarning?.let { warning ->
        com.techfox.pixelinstaller.presentation.install.dialog.InsufficientStorageDialog(
            warningInfo = warning,
            onDismiss = viewModel::dismissStorageWarning,
        )
    }

    // Watch send status dialog
    WatchSendDialog(
        state = uiState.watchSendState,
        onDismiss = viewModel::dismissWatchSend,
        onCancel = viewModel::cancelWatchSend,
        onConfirmSend = viewModel::confirmSendToWatch,
        isMinimized = isWatchDialogMinimized,
        onMinimize = { isWatchDialogMinimized = true },
    )

    apkMirrorTarget?.let { target ->
        ApkMirrorSubmitSheet(
            target = target,
            onDismiss = { apkMirrorTarget = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstallUi(
    modifier: Modifier = Modifier,
    uiState: InstallUiState = InstallUiState(),
    activeDownloads: List<ActiveDownloadItem> = emptyList(),
    history: List<InstallHistoryEntity> = emptyList(),
    installError: String? = null,
    showDownloadTab: Boolean = true,
    onMergeSplits: (() -> Unit)? = null,
    onSubmitToApkMirror: (() -> Unit)? = null,
    onInspectApk: (() -> Unit)? = null,
    onFilePicked: (uri: Uri, splitPackage: SplitPackage.Provider, fileName: String) -> Unit = { _, _, _ -> },
    onDownloadFromUrl: (String) -> Unit = {},
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onCancelDownloadItem: (String) -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onDismissDownloadError: () -> Unit = {},
    onConfirmInstall: () -> Unit = {},
    onDismissPreview: () -> Unit = {},
    onCancel: (java.util.UUID) -> Unit = {},
    onRetry: (java.util.UUID) -> Unit = {},
    onDismissSession: (java.util.UUID) -> Unit = {},
    showKeepApkOption: Boolean = false,
    keepApk: Boolean = false,
    onKeepApkChanged: (Boolean) -> Unit = {},
    resignState: com.techfox.pixelinstaller.presentation.install.dialog.ResignSelectionState? = null,
    onUnblock: (String) -> Unit = {},
    strictSecurity: Boolean = false,
    onClearHistory: () -> Unit = {},
    onCheckVirusTotal: () -> Unit = {},
    onStartDeviceScan: () -> Unit = {},
    onDismissDeviceScan: () -> Unit = {},
    onPickFromScan: (FoundPackageFile) -> Unit = {},
    onPickManyFromScan: (List<FoundPackageFile>) -> Unit = {},
    onDeleteScannedFiles: (List<FoundPackageFile>) -> Unit = {},
    onDismissObbCopy: () -> Unit = {},
    onAttachObb: (Uri) -> Unit = {},
    onRemoveObb: (AttachedObb) -> Unit = {},
    onGrantObbFolder: (Uri?) -> Unit = {},
    obbTreeHintUri: () -> Uri? = { null },
    onOpenDownloadHistory: () -> Unit = {},
    onBatchPicked: (List<Uri>) -> Unit = {},
    onBatchToggleEntry: (Uri) -> Unit = {},
    onBatchToggleAll: (Boolean) -> Unit = {},
    onBatchConfirm: () -> Unit = {},
    onBatchDismiss: () -> Unit = {},
    onSkipBatchParse: () -> Unit = {},
    onSkipParseSingle: () -> Unit = {},
    onToggleSplit: (Int) -> Unit = {},
    onOpenSendToTv: () -> Unit = {},
    onOpenSyncServer: () -> Unit = {},
    onSetMergeSplits: (Boolean) -> Unit = { },
    onProfileSelected: (com.techfox.pixelinstaller.domain.model.InstallerProfile?) -> Unit = {},
    onMappingChanged: (String, String?) -> Unit = { _, _ -> },
    onToggleAllUsers: (Boolean) -> Unit = {},
    onSelectUserId: (Int?) -> Unit = {},
    onSelectAbiOverride: (String?) -> Unit = {},
    onOpenBatchDetail: (Uri) -> Unit = {},
    onOpenBatchSecurityDetail: (Uri) -> Unit = onOpenBatchDetail,
    onScanBatchEntry: (Uri) -> Unit = {},
    vtDisabled: Boolean = false,
    batchDetailInitialSection: com.techfox.pixelinstaller.presentation.install.components.ApkDetailSection =
        com.techfox.pixelinstaller.presentation.install.components.ApkDetailSection.INFO,
    onCloseBatchDetail: () -> Unit = {},
    onSaveBatchDetail: (Uri, List<Uri>) -> Unit = { _, _ -> },
    onSendToWatch: (Uri?, String?) -> Unit = { _, _ -> },
    onSendFoundToWatch: (FoundPackageFile) -> Unit = {},
    onRefreshWatch: () -> Unit = {},
    onScanApksForWatch: (Boolean) -> Unit = {},
    watchName: String? = null,
    isLookingUpWatch: Boolean = false,
    watchApkScanState: ScanState = ScanState.Idle,
    onCancelWatchSend: () -> Unit = {},
    onExpandWatchSendDialog: () -> Unit = {},
) {
    val context = LocalContext.current
    val resource = LocalResources.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    // "strict" means validate extension strictly against known package types; "permissive" accepts anything.
    var strictPickerMode by remember { mutableStateOf(true) }

    val onFilesPicked: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            val takePersistable = { target: Uri ->
                val both = runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        target,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                }.isSuccess
                if (!both) {
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            target,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            target,
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                        )
                    }
                }
            }
            if (uris.size >= 2) {
                uris.forEach(takePersistable)
                onBatchPicked(uris)
            } else {
                val uri = uris.first()
                takePersistable(uri)
                val mimeType = context.contentResolver.getType(uri)?.lowercase()
                val displayName = context.contentResolver.getDisplayName(uri)
                val extension = displayName.substringAfterLast('.', "").lowercase()

                if (!PackageFileFilter.isSupportedPackage(context, uri, displayName)) {
                    Toast.makeText(
                        context,
                        resource.getString(R.string.install_unsupported_file),
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Timber.d("Selected file: $uri, MIME type: $mimeType, strict: $strictPickerMode")
                    val apks = InstallApkSplitsHelper.buildSplitProvider(
                        context,
                        uri,
                        extension
                    )
                    AnalyticsHelper.logFilePicked(extension, 1, TelemetryEvents.SOURCE_SYSTEM_FILE_PICKER)
                    onFilePicked(uri, apks, displayName)
                }
            }
        }
    }

    val filePickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), onFilesPicked)
    val fallbackFilePickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents(), onFilesPicked)

    val safeLaunchFilePicker: (Boolean) -> Unit = { strict ->
        strictPickerMode = strict
        val mimes = if (strict) PackageFileFilter.PACKAGE_MIME_TYPES else arrayOf("*/*")
        val launched = runCatching {
            filePickerLauncher.launch(mimes)
        }.isSuccess
        if (!launched) {
            val fallbackLaunched = runCatching {
                fallbackFilePickerLauncher.launch(if (strict) "application/vnd.android.package-archive" else "*/*")
            }.isSuccess
            if (!fallbackLaunched) {
                Toast.makeText(
                    context,
                    resource.getString(R.string.error_no_file_picker),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val onObbsPicked: (List<Uri>) -> Unit = { uris ->
        uris.forEach { onAttachObb(it) }
    }
    val obbPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
        onObbsPicked
    )
    val fallbackObbPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents(),
        onObbsPicked
    )
    val safeLaunchObbPicker = {
        val launched = runCatching {
            obbPickerLauncher.launch(arrayOf("*/*"))
        }.isSuccess
        if (!launched) {
            val fallbackLaunched = runCatching {
                fallbackObbPickerLauncher.launch("*/*")
            }.isSuccess
            if (!fallbackLaunched) {
                Toast.makeText(
                    context,
                    resource.getString(R.string.error_no_file_picker),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // SAF folder picker for granting access to /Android/obb/<pkg>/ when Shizuku isn't
    // available. Result is passed straight to the VM which validates the chosen folder
    // matches the target package and persists the grant.
    val obbTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> onGrantObbFolder(uri) }

    var showWatchSheet by rememberSaveable { mutableStateOf(false) }

    // No mime filter — "application/vnd.android.package-archive" hides .apks/.xapk/.apkm, which
    // the watch receiver does accept.
    val watchApkPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            showWatchSheet = false
            val displayName = context.contentResolver.getDisplayName(uri)
            onSendToWatch(uri, displayName)
        }
    }

    val billingManager: BillingManager = koinInject()
    val isProUser by billingManager.isProUser.collectAsState()
    val isBillingAvailable by billingManager.isBillingAvailable.collectAsState()
    var showUpgradeProSheet by rememberSaveable { mutableStateOf(false) }

    var selectedTab by rememberSaveable { mutableStateOf(SourceTab.Actions) }

    // Consume URIs delivered via ACTION_VIEW (Chrome downloads, file managers, Gmail). We
    // strict-validate the extension here because the manifest filter also accepts
    // `application/octet-stream`, which covers many non-package binaries.
    val pendingViewUri by IntentHandoff.pendingUri.collectAsState()
    LaunchedEffect(pendingViewUri) {
        val uri = pendingViewUri ?: return@LaunchedEffect
        IntentHandoff.consume()
        try {
            val mimeType = context.contentResolver.getType(uri)?.lowercase()
            val displayName = context.contentResolver.getDisplayName(uri)
            val extension = displayName.substringAfterLast('.', "").lowercase()
            val validExtensions = listOf("apk", "apks", "xapk", "apkm", "apk+", "zip")
            val isApkMime = mimeType == "application/vnd.android.package-archive"
            val isSupported = isApkMime || extension in validExtensions ||
                PackageFileFilter.isSupportedPackage(context, uri, displayName)
            if (!isSupported) {
                Toast.makeText(
                    context,
                    resource.getString(R.string.install_unsupported_file),
                    Toast.LENGTH_LONG,
                ).show()
                return@LaunchedEffect
            }
            val effectiveExt = if (extension in validExtensions) extension else "apk"
            val apks = InstallApkSplitsHelper.buildSplitProvider(
                context,
                uri,
                effectiveExt
            )
            AnalyticsHelper.logFilePicked(extension, 1, TelemetryEvents.SOURCE_EXTERNAL_INTENT)
            onFilePicked(uri, apks, displayName)
        } catch (e: Exception) {
            Timber.e(e, "Failed to process intent URI: $uri")
            Toast.makeText(
                context,
                resource.getString(R.string.install_unsupported_file),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    // Batch share (`ACTION_SEND_MULTIPLE`) — hand the URIs to the VM's batch parser.
    val pendingViewUris by IntentHandoff.pendingUris.collectAsState()
    LaunchedEffect(pendingViewUris) {
        val uris = pendingViewUris ?: return@LaunchedEffect
        IntentHandoff.consumeBatch()
        if (uris.size >= 2) onBatchPicked(uris)
    }

    // Plain-text share (browser share sheet → APK download URL). Switch to the Download
    // tab so the user can see the running progress, then kick off the existing
    // download-from-URL flow (which validates the URL and surfaces errors in the UI).
    val pendingDownloadUrl by IntentHandoff.pendingDownloadUrl.collectAsState()
    LaunchedEffect(pendingDownloadUrl) {
        val url = pendingDownloadUrl ?: return@LaunchedEffect
        IntentHandoff.consumeDownloadUrl()
        selectedTab = SourceTab.Download
        onDownloadFromUrl(url)
    }

    val grantPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            // Re-check on return — user may or may not have granted.
            onStartDeviceScan()
        }

    val watchGrantPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            // Re-check on return for WatchSendSheet only — do NOT trigger FoundApksSheet.
            onScanApksForWatch(true)
        }

    // The launcher callback only fires when the user comes back from system Settings via the
    // Back button. PermissionMonitor's REORDER_TO_FRONT / notification paths bypass the
    // launcher entirely, so without this resume-effect the sheet would stay stuck in
    // PermissionNeeded until the user closes and re-opens it. Re-trigger the scan on every
    // resume while the sheet is in PermissionNeeded — `startDeviceScan` itself re-checks the
    // permission and is cheap to call.
    val isAwaitingStoragePermission = uiState.scanState is ScanState.PermissionNeeded
    LifecycleResumeEffect(isAwaitingStoragePermission) {
        if (isAwaitingStoragePermission && ApkScanner.hasAllFilesAccess(context)) {
            onStartDeviceScan()
        }
        onPauseOrDispose {}
    }

    val isAwaitingWatchStoragePermission =
        showWatchSheet && watchApkScanState is ScanState.PermissionNeeded
    LifecycleResumeEffect(isAwaitingWatchStoragePermission) {
        if (isAwaitingWatchStoragePermission && ApkScanner.hasAllFilesAccess(context)) {
            onScanApksForWatch(true)
        }
        onPauseOrDispose {}
    }

    if (showWatchSheet) {
        WatchSendSheet(
            watchName = watchName,
            isLookingUpWatch = isLookingUpWatch,
            pendingApk = uiState.pendingApkInfo,
            scanState = watchApkScanState,
            onRefreshWatch = onRefreshWatch,
            onRescan = { onScanApksForWatch(true) },
            onGrantPermission = {
                runCatching {
                    watchGrantPermissionLauncher.launch(ApkScanner.buildGrantIntent(context))
                }.onFailure {
                    Toast.makeText(
                        context,
                        resource.getString(R.string.error_cannot_open_app),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onSendPending = {
                showWatchSheet = false
                onSendToWatch(null, null)
            },
            onSendFound = { found ->
                showWatchSheet = false
                onSendFoundToWatch(found)
            },
            onPickFile = { watchApkPickerLauncher.launch("*/*") },
            onDismiss = { showWatchSheet = false },
            watchSendState = uiState.watchSendState,
            onCancelSend = onCancelWatchSend,
            onOpenTransferDialog = {
                showWatchSheet = false
                onExpandWatchSendDialog()
            },
        )
    }

    FoundApksSheet(
        scanState = uiState.scanState,
        onDismiss = onDismissDeviceScan,
        onGrantPermission = {
            runCatching {
                grantPermissionLauncher.launch(ApkScanner.buildGrantIntent(context))
            }.onFailure {
                Toast.makeText(
                    context,
                    resource.getString(R.string.error_cannot_open_app),
                    Toast.LENGTH_SHORT
                ).show()
            }
        },
        onRescan = onStartDeviceScan,
        onPick = onPickFromScan,
        onPickMany = onPickManyFromScan,
        onDeleteMany = onDeleteScannedFiles,
    )

    // APK Info Preview Bottom Sheet
    if (uiState.pendingApkInfo != null) {
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

        ModalBottomSheet(
            onDismissRequest = onDismissPreview,
            sheetState = sheetState,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            ApkInfoContent(
                apkInfo = uiState.pendingApkInfo,
                onInstall = onConfirmInstall,
                onCancel = onDismissPreview,
                onCheckVirusTotal = onCheckVirusTotal,
                showKeepApkOption = showKeepApkOption,
                keepApk = keepApk,
                onKeepApkChanged = onKeepApkChanged,
                resignState = resignState,
                attachedObbFiles = uiState.attachedObbFiles,
                onAttachObb = safeLaunchObbPicker,
                onRemoveObb = onRemoveObb,
                onToggleSplit = onToggleSplit,
                profiles = uiState.installerProfiles,
                appProfileMapping = uiState.appProfileMapping,
                allUsers = uiState.allUsers,
                selectedUserId = uiState.selectedUserId,
                abiOverride = uiState.abiOverride,
                onProfileSelected = onProfileSelected,
                onMappingChanged = onMappingChanged,
                onToggleAllUsers = onToggleAllUsers,
                onSelectUserId = onSelectUserId,
                onSelectAbiOverride = onSelectAbiOverride,
                startCompact = true,
                onUnblock = onUnblock,
                strictSecurity = strictSecurity,
                onMergeSplits = onMergeSplits,
                onSubmitToApkMirror = onSubmitToApkMirror,
                onInspectApk = onInspectApk,
                installError = installError,
                onUpgradeProClick = if (isBillingAvailable) {
                    { showUpgradeProSheet = true }
                } else {
                    null
                },
            )
        }
    }

    BatchInstallSheet(
        state = uiState.batchState,
        mergeSplits = uiState.mergeSplits,
        profiles = uiState.installerProfiles,
        selectedProfileId = uiState.selectedProfileId,
        vtDisabled = vtDisabled,
        onProfileSelected = onProfileSelected,
        onDismiss = onBatchDismiss,
        onToggleEntry = onBatchToggleEntry,
        onToggleAll = onBatchToggleAll,
        onToggleMerge = onSetMergeSplits,
        onConfirm = onBatchConfirm,
        onSkipParse = onSkipBatchParse,
        onDetail = onOpenBatchDetail,
        onScanEntry = onScanBatchEntry,
        onOpenSecurityDetail = onOpenBatchSecurityDetail,
    )
    
    if (uiState.batchDetailUri != null && uiState.batchState is BatchInstallState.Ready) {
        BatchDetailSheet(
            state = uiState.batchState,
            detailUri = uiState.batchDetailUri,
            onDismiss = onCloseBatchDetail,
            onSave = onSaveBatchDetail,
            initialSection = batchDetailInitialSection,
            onScanEntry = onScanBatchEntry,
            onUpgradeProClick = if (isBillingAvailable) {
                { showUpgradeProSheet = true }
            } else {
                null
            },
            profiles = uiState.installerProfiles,
            appProfileMapping = uiState.appProfileMapping,
            allUsers = uiState.allUsers,
            selectedUserId = uiState.selectedUserId,
            onProfileSelected = onProfileSelected,
            onMappingChanged = onMappingChanged,
            onToggleAllUsers = onToggleAllUsers,
            onSelectUserId = onSelectUserId,
        )
    }

    var showPermissions by remember { mutableStateOf(false) }
    PermissionCenterSheet(
        visible = showPermissions,
        onDismiss = { showPermissions = false },
    )

    if (showUpgradeProSheet) {
        UpgradeProBottomSheet(
            billingManager = billingManager,
            onDismissRequest = { showUpgradeProSheet = false },
            source = TelemetryEvents.SOURCE_HOME_TOP_BAR,
        )
    }

    val trialWelcomeScope = androidx.compose.runtime.rememberCoroutineScope()
    val proEntitlement by billingManager.proEntitlement.collectAsState()
    val trialWelcomeShown by produceState<Boolean?>(initialValue = null, context) {
        context.dataStore.data.collect { prefs ->
            value = prefs[SharedPrefsKeys.PRO_TRIAL_WELCOME_SHOWN] ?: false
        }
    }
    val activeTrial = proEntitlement as? com.techfox.pixelinstaller.core.billing.ProEntitlement.Trial
    if (billingManager.isAvailable && activeTrial != null && trialWelcomeShown == false) {
        com.techfox.pixelinstaller.presentation.pro.components.ProTrialWelcomeDialog(
            expiresAtMillis = activeTrial.expiresAtMillis,
            onDismiss = {
                trialWelcomeScope.launch {
                    context.dataStore.edit { prefs ->
                        prefs[SharedPrefsKeys.PRO_TRIAL_WELCOME_SHOWN] = true
                    }
                }
            },
        )
    }

    val isSyncRunning = uiState.syncState == SyncState.RUNNING

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.fab_install),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    InstallTopBarActions(
                        isProUser = isProUser,
                        isSyncRunning = isSyncRunning,
                        showPro = isBillingAvailable || isProUser,
                        showWatch = WearApkSender.isAvailable,
                        isWatchSending = uiState.watchSendState is WatchSendState.Sending ||
                            uiState.watchSendState is WatchSendState.CheckingWatch,
                        onOpenPro = { showUpgradeProSheet = true },
                        onOpenWatch = {
                            showWatchSheet = true
                            onRefreshWatch()
                            onScanApksForWatch(false)
                        },
                        onOpenSendToTv = onOpenSendToTv,
                        onOpenSyncServer = onOpenSyncServer,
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
        PackageDropZone(
            onUrisDropped = onFilesPicked,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            MaxWidthContainer(
                maxWidth = 760.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                val hasTopBanners = uiState.obbCopyState !is ObbCopyState.Idle || uiState.sessions.isNotEmpty()
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .then(if (hasTopBanners) Modifier.padding(top = 8.dp, bottom = 8.dp) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                com.techfox.pixelinstaller.presentation.pro.components.TrialExpiredBanner()

                if (uiState.obbCopyState !is ObbCopyState.Idle) {
                    ObbCopyCard(
                        state = uiState.obbCopyState,
                        onDismiss = onDismissObbCopy,
                        onGrantFolder = {
                            @Suppress("DEPRECATION")
                            runCatching {
                                obbTreeLauncher.launch(obbTreeHintUri())
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    resource.getString(R.string.error_no_file_picker),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                    )
                }

                // Active sessions stay visible above the tabs.
                if (uiState.sessions.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.install_sessions_header),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    uiState.sessions.forEach { session ->
                        val sessionProgress =
                            uiState.sessionsProgress.find { it.id == session.id }
                        val fallbackUri = session.originalUri ?: session.uris.firstOrNull() ?: session.filePath?.let { Uri.fromFile(java.io.File(it)) }
                        SessionCard(
                            sessionData = session,
                            sessionProgress = sessionProgress,
                            onCancel = { onCancel(session.id) },
                            onRetry = { onRetry(session.id) },
                            onDismiss = { onDismissSession(session.id) },
                            onOpenShizuku = {
                                context.startActivity(Intent(context, SettingActivity::class.java))
                            },
                            onFallbackInstall = fallbackUri?.let { apkUri ->
                                {
                                    val intent = SystemIntentInstaller.createInstallIntent(context, apkUri)
                                    val launched = runCatching { context.startActivity(intent) }
                                        .onFailure { Timber.e(it, "Failed to launch system installer fallback") }
                                        .isSuccess
                                    if (!launched) {
                                        Toast.makeText(
                                            context,
                                            resource.getString(R.string.dialog_fallback_install_unavailable),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            },
                        )
                    }
                }
                }

            val actionsLabel = stringResource(R.string.install_tab_actions)
            val downloadLabel = stringResource(R.string.source_tab_download)
            val historyLabel = stringResource(R.string.install_history_header)
            val tabTitles = remember(actionsLabel, downloadLabel, historyLabel, showDownloadTab) {
                if (showDownloadTab) listOf(actionsLabel, downloadLabel, historyLabel)
                else listOf(actionsLabel, historyLabel)
            }
            val tabValues = remember(showDownloadTab) {
                if (showDownloadTab) listOf(SourceTab.Actions, SourceTab.Download, SourceTab.History)
                else listOf(SourceTab.Actions, SourceTab.History)
            }
            val selectedTabIndex = tabValues.indexOf(selectedTab).takeIf { it >= 0 } ?: 0

            PrimaryTextTabs(
                titles = tabTitles,
                selectedTabIndex = selectedTabIndex,
                onTabSelected = { index ->
                    selectedTab = tabValues.getOrNull(index) ?: SourceTab.Actions
                },
                modifier = Modifier.weight(1f),
            ) { page ->
                when (tabValues.getOrNull(page)) {
                    SourceTab.Download -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                DownloadSourceContent(
                                    downloadState = uiState.downloadState,
                                    onStartDownload = onDownloadFromUrl,
                                    onCancelDownload = onCancelDownload,
                                    onDismissDownloadError = onDismissDownloadError,
                                    onOpenHistory = onOpenDownloadHistory,
                                    activeDownloads = activeDownloads,
                                    onPauseDownload = onPauseDownload,
                                    onResumeDownload = onResumeDownload,
                                    onCancelItem = onCancelDownloadItem,
                                )
                            }
                        }
                    }
                    SourceTab.History -> {
                        com.techfox.pixelinstaller.presentation.install.components.InstallationTimeline(
                            history = history,
                            onClearHistory = onClearHistory,
                            onReinstall = { file ->
                                val fileUri = Uri.fromFile(file)
                                val provider = InstallApkSplitsHelper.buildSplitProvider(
                                    context,
                                    fileUri,
                                    file.extension.lowercase()
                                )
                                AnalyticsHelper.logFilePicked(
                                    file.extension,
                                    1,
                                    TelemetryEvents.SOURCE_LOCAL_DOWNLOADS
                                )
                                onFilePicked(fileUri, provider, file.name)
                            },
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                StorageCard()
                            }
                            if (billingManager.isAvailable || isProUser) {
                                item {
                                    com.techfox.pixelinstaller.presentation.install.components.RecentApksSection(
                                        isUnlocked = isProUser,
                                        onPick = onPickFromScan,
                                        onRequirePro = { showUpgradeProSheet = true },
                                        onSeeAll = onStartDeviceScan,
                                        refreshKey = history.size,
                                    )
                                }
                            }
                            item {
                                LocalSourceContent(
                                    isParsing = uiState.isLoading,
                                    onSkipParse = if (uiState.isApk) onSkipParseSingle else null,
                                    onFindAutomatic = onStartDeviceScan,
                                    onBrowsePackages = { safeLaunchFilePicker(true) },
                                    onBrowseAll = { safeLaunchFilePicker(false) },
                                )
                            }
                        }
                    }
                }
            }

            }
            }

        InstallTipOverlay(
            onOpenSyncServer = onOpenSyncServer,
            onOpenWatchSheet = {
                showWatchSheet = true
                onRefreshWatch()
                onScanApksForWatch(false)
            },
            onOpenDownloadTab = { selectedTab = SourceTab.Download },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
        }
    }
}
