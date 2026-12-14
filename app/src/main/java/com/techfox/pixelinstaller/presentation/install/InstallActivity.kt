package com.techfox.pixelinstaller.presentation.install

import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.techfox.pixelinstaller.base.BaseActivity
import com.techfox.pixelinstaller.review.AppReview
import com.techfox.pixelinstaller.review.ReviewGate
import com.techfox.pixelinstaller.telemetry.Telemetry
import com.techfox.pixelinstaller.telemetry.TelemetryEvents
import com.techfox.pixelinstaller.presentation.composable.AdaptiveNavScaffold
import com.techfox.pixelinstaller.presentation.composable.BottomBarItem
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.androidx.viewmodel.ext.android.viewModel
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.datastore.preferences.core.edit
import com.techfox.pixelinstaller.core.billing.BillingManager
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.BuildConfig
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.bridge.AntiSplitBridge
import com.techfox.pixelinstaller.presentation.composable.AntiSplitPromptDialog
import com.techfox.pixelinstaller.presentation.pro.components.ProLinkEmailReminderDialog
import com.techfox.pixelinstaller.presentation.pro.components.ProLinkEmailReminderHelper
import com.techfox.pixelinstaller.presentation.setting.backup.CloudSyncActivity
import com.techfox.pixelinstaller.presentation.install.components.DefaultInstallerPromptCard
import com.techfox.pixelinstaller.presentation.setting.SettingViewModel
import com.techfox.pixelinstaller.util.extension.disableSceneTransition
import kotlinx.coroutines.delay
import org.koin.android.ext.android.inject
import ru.solrudev.ackpine.splits.SplitPackage.Companion.toSplitPackage

class InstallActivity : BaseActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted or not — uninstall flow works either way, notifications just won't show */ }

    private var showAntiSplitPrompt by mutableStateOf(false)
    private var showProLinkEmailReminder by mutableStateOf(false)

    val antiSplitLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val mergeResult = AntiSplitBridge.parseResult(result.resultCode, result.data)
            val outputUri = mergeResult?.outputUri
            if (outputUri != null) {
                val fileName = mergeResult.outputPath?.substringAfterLast('/')
                    ?: "${mergeResult.packageName ?: "app"}_merged.apk"
                val splitPackage = SingletonApkSequence(outputUri, this).toSplitPackage()
                viewModel.parseApkInfo(this, outputUri, splitPackage, fileName)
                Toast.makeText(this, getString(R.string.antisplit_merge_success), Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun requestMergeExternalFile(fileUri: Uri, autoStart: Boolean = false) {
        val intent = AntiSplitBridge.createMergeFileIntent(fileUri, autoStart = autoStart)
        if (!AntiSplitBridge.canResolveIntent(this, intent)) {
            showAntiSplitPrompt = true
            return
        }
        runCatching {
            antiSplitLauncher.launch(intent)
        }.onFailure {
            showAntiSplitPrompt = true
        }
    }

    fun requestMergeInstalledPackage(packageName: String, autoStart: Boolean = false) {
        val intent = AntiSplitBridge.createMergeInstalledAppIntent(packageName, autoStart = autoStart)
        if (!AntiSplitBridge.canResolveIntent(this, intent)) {
            showAntiSplitPrompt = true
            return
        }
        runCatching {
            antiSplitLauncher.launch(intent)
        }.onFailure {
            showAntiSplitPrompt = true
        }
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private val viewModel: InstallViewModel by viewModel()
    private val settingViewModel: SettingViewModel by viewModel()
    private val billingManager: BillingManager by inject()

    // Prompt Priority Arbiter state: max 1 prompt per install session (#1 Review > #2 Default Installer)
    private var promptClaimedInSession by mutableStateOf(false)
    private var showDefaultInstallerPrompt by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        maybeRequestNotificationPermission()
        observeReviewOpportunities()
        // Pro email-linking reminder (upstream 1a0b5360): Play flavor only —
        // FLAVOR is always "opensource" here, so this never fires. The
        // `celebrationTier` check from upstream is dropped: the milestone
        // celebration UI it guarded was removed with Stats.
        lifecycleScope.launch {
            if (BuildConfig.FLAVOR != "play") return@launch
            delay(1_200L)
            if (!showAntiSplitPrompt && ProLinkEmailReminderHelper.shouldShow(this@InstallActivity)) {
                showProLinkEmailReminder = true
            }
        }
        setContentWithTheme {
            AdaptiveNavScaffold(currentTab = BottomBarItem.Install) {
                Box(modifier = Modifier.fillMaxSize()) {
                    InstallScreen(
                        viewModel = viewModel,
                        onMergeSplits = { uri -> requestMergeExternalFile(uri) },
                    )
                    DefaultInstallerPromptCard(
                        visible = showDefaultInstallerPrompt,
                        onSetDefaultClick = {
                            showDefaultInstallerPrompt = false
                            lifecycleScope.launch {
                                runCatching {
                                    dataStore.edit { it[SharedPrefsKeys.DEFAULT_INSTALLER_PROMPT_DISMISSED] = true }
                                }
                            }
                            settingViewModel.toggleDefaultInstaller(true)
                        },
                        onDismissClick = {
                            showDefaultInstallerPrompt = false
                            com.techfox.pixelinstaller.core.telemetry.AnalyticsHelper.logDefaultInstallerAction(
                                com.techfox.pixelinstaller.core.telemetry.TelemetryEvents.DEFAULT_INSTALLER_CANCELLED,
                            )
                            lifecycleScope.launch {
                                runCatching {
                                    dataStore.edit { it[SharedPrefsKeys.DEFAULT_INSTALLER_PROMPT_DISMISSED] = true }
                                }
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
            if (showAntiSplitPrompt) {
                AntiSplitPromptDialog(
                    onDismiss = { showAntiSplitPrompt = false },
                    onDownload = { AntiSplitBridge.openDownloadPage(this@InstallActivity) },
                )
            }
            if (showProLinkEmailReminder) {
                ProLinkEmailReminderDialog(
                    onLinkEmail = {
                        showProLinkEmailReminder = false
                        lifecycleScope.launch {
                            ProLinkEmailReminderHelper.recordDismissed(this@InstallActivity)
                        }
                        startActivity(
                            Intent(
                                this@InstallActivity,
                                CloudSyncActivity::class.java,
                            ),
                        )
                    },
                    onDismiss = {
                        showProLinkEmailReminder = false
                        lifecycleScope.launch {
                            ProLinkEmailReminderHelper.recordDismissed(this@InstallActivity)
                        }
                    },
                )
            }
        }
    }

    private suspend fun maybeShowDefaultInstallerPrompt() {
        // The default-installer prompt only fired when a privileged backend
        // (Shizuku/Root) was ready but Pixel Installer was not the default
        // installer. With only the Default backend there is no privileged
        // state to prompt about, so the prompt never shows.
        return
    }

    private fun observeReviewOpportunities() {
        lifecycleScope.launch {
            if (AppReview.isAvailable && ReviewGate.isEligible(this@InstallActivity)) {
                AppReview.prepare()
            }
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // Priority Arbiter on RESUMED: #1 Pending Review > #2 Default Installer
                launch {
                    if (!promptClaimedInSession && AppReview.isAvailable && ReviewGate.hasPendingPrompt(this@InstallActivity)) {
                        AppReview.prepare()
                        delay(PENDING_RESUME_DELAY_MS)
                        if (!promptClaimedInSession && ReviewGate.consumePendingPrompt(this@InstallActivity)) {
                            promptClaimedInSession = true
                            launchNativeReview(triggerReason = "pending_queue_resume")
                            return@launch
                        }
                    }
                    delay(1_000L)
                    maybeShowDefaultInstallerPrompt()
                }
                // Live install completion observer while InstallActivity is in the foreground.
                if (AppReview.isAvailable) {
                    ReviewGate.opportunities.collect {
                        val settled = withTimeoutOrNull(QUIET_TIMEOUT_MS) {
                            viewModel.uiState.first {
                                it.sessions.isEmpty() && it.pendingApkInfo == null
                            }
                        }
                        if (settled == null) return@collect
                        if (!promptClaimedInSession && ReviewGate.consumePendingPrompt(this@InstallActivity)) {
                            promptClaimedInSession = true
                            launchNativeReview(
                                triggerReason = com.techfox.pixelinstaller.core.telemetry.TelemetryEvents.TRIGGER_INSTALL_SUCCESS_MILESTONE,
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun launchNativeReview(triggerReason: String) {
        AppReview.launch(this@InstallActivity)
        val installs = ReviewGate.getSuccessfulInstallCount(this@InstallActivity)
        ReviewGate.recordPrompted(this@InstallActivity)
        Telemetry.feature(TelemetryEvents.FEATURE_REVIEW_PROMPT)
        com.techfox.pixelinstaller.core.telemetry.AnalyticsHelper.logReviewPromptTriggered(
            triggerReason = triggerReason,
            totalSuccessfulInstalls = installs,
        )
    }

    private companion object {
        /** Long enough for a batch to finish, short enough that the ask stays connected to it. */
        const val QUIET_TIMEOUT_MS = 30_000L
        /** Brief pause on resume before surfacing a queued review so UI has settled. */
        const val PENDING_RESUME_DELAY_MS = 1_500L
    }
}
