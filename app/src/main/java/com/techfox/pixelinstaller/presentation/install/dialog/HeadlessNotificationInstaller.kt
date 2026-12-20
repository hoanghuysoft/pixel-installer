package com.techfox.pixelinstaller.presentation.install.dialog

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.domain.manager.AutoApproveApps
import com.techfox.pixelinstaller.domain.model.ApkInfo
import com.techfox.pixelinstaller.domain.model.ExternalOpenMode
import com.techfox.pixelinstaller.domain.model.VtStatus
import com.techfox.pixelinstaller.presentation.install.InstallPromptNotifier
import com.techfox.pixelinstaller.presentation.install.InstallViewModel
import com.techfox.pixelinstaller.presentation.install.PendingInstallStore
import com.techfox.pixelinstaller.presentation.setting.PreferencesKeys
import com.techfox.pixelinstaller.presentation.setting.SecurityLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

private const val PARSE_TIMEOUT_MS = 30_000L
private const val LOG = "NotifInstall"

@Composable
fun HeadlessNotificationInstall(
    mode: ExternalOpenMode,
    uri: Uri,
    viewModel: InstallViewModel,
    promptNotifier: InstallPromptNotifier,
    callerPackage: String? = null,
    onFallbackToDialog: (skipParse: Boolean) -> Unit,
    onInstallFromNotificationAction: () -> Unit,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(uri) {
        Timber.i("$LOG: mode=$mode, caller=$callerPackage, parsing $uri")
        runCatching {
            DialogInstallUriHelper.parseAndPush(context, uri, viewModel)
        }.onFailure { e ->
            Timber.e(e, "$LOG: parse threw - giving up")
            onFinish()
            return@LaunchedEffect
        }

        val apkInfo = withTimeoutOrNull(PARSE_TIMEOUT_MS.milliseconds) {
            viewModel.uiState.mapNotNull { it.pendingApkInfo }.first()
        }
        if (apkInfo == null) {
            Timber.w("$LOG: no parse result within ${PARSE_TIMEOUT_MS}ms - falling back to the dialog")
            onFallbackToDialog(true)
            return@LaunchedEffect
        }

        Timber.i("$LOG: parsed ${apkInfo.packageName}, ${apkInfo.splitEntries.size} split(s)")

        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val strictVirusTotal = !(prefs?.get(PreferencesKeys.DISABLE_VIRUSTOTAL) ?: false) &&
            SecurityLevel.from(
            prefs?.get(PreferencesKeys.SECURITY_LEVEL)
        ) == SecurityLevel.Strict
        val blockOnTrackers = prefs?.get(PreferencesKeys.AUTO_APPROVE_BLOCK_TRACKERS) ?: false
        val vtDisabled = prefs?.get(PreferencesKeys.DISABLE_VIRUSTOTAL) ?: false

        // If VirusTotal hash lookup or tracker scanning is in progress, give it a brief window to complete so security flags aren't bypassed
        var currentApkInfo: ApkInfo = apkInfo
        if ((!vtDisabled && currentApkInfo.vtResult?.status == VtStatus.SCANNING) ||
            (blockOnTrackers && currentApkInfo.isScanningTrackers)
        ) {
            val updated = withTimeoutOrNull(2500L.milliseconds) {
                viewModel.uiState.mapNotNull { it.pendingApkInfo }.first {
                    // When VirusTotal is on, keep waiting until its scan leaves SCANNING;
                    // when it is off, ignore the stale VirusTotal state entirely.
                    (vtDisabled || it.vtResult?.status != VtStatus.SCANNING) &&
                        (!blockOnTrackers || !it.isScanningTrackers)
                }
            }
            // Even if the combined wait timed out, preserve whichever scan finished
            // (e.g. trackers finished but VirusTotal was still scanning).
            currentApkInfo = updated ?: viewModel.uiState.value.pendingApkInfo ?: currentApkInfo
        }

        // If either required check is still actively scanning after the timeout,
        // do not auto-install without confirmation.
        val isRequiredScanPending = (blockOnTrackers && currentApkInfo.isScanningTrackers) ||
            (strictVirusTotal && !vtDisabled && currentApkInfo.vtResult?.status == VtStatus.SCANNING)

        val risks = detectInstallRisks(currentApkInfo, strictVirusTotal, blockOnTrackers, vtDisabled)
        // A stale verdict from before the user disabled VirusTotal must not block auto-install.
        val hasVtFlags = !vtDisabled && currentApkInfo.vtResult?.let { it.malicious > 0 || it.suspicious > 0 } == true
        val isCallerAutoApproved = AutoApproveApps.isAutoApproved(prefs, callerPackage)

        if ((mode == ExternalOpenMode.AutoNotification || isCallerAutoApproved) &&
            !isRequiredScanPending &&
            risks.isEmpty() &&
            !hasVtFlags
        ) {
            Timber.i("$LOG: auto mode/approved, no risks - installing without asking (caller=$callerPackage, mode=$mode)")
            onInstallFromNotificationAction()
            return@LaunchedEffect
        }

        if (risks.isNotEmpty()) {
            Timber.i("$LOG: ${risks.size} risk(s) - asking rather than auto-installing")
        }
        val canPost = promptNotifier.canPost()
        if (!canPost) Timber.w("$LOG: notifications unavailable")
        val entry = if (canPost) viewModel.stashPendingInstall() else null
        if (canPost && entry == null) {
            Timber.w("$LOG: nothing to stash - staging the APKs must have failed")
        }
        if (entry == null || !promptNotifier.prompt(entry)) {
            Timber.w("$LOG: falling back to the dialog")
            entry?.let {
                viewModel.restorePendingInstall(it)
                PendingInstallStore.consume(it.id)
            }
            onFallbackToDialog(entry != null)
            return@LaunchedEffect
        }
        Timber.i("$LOG: prompt ${entry.id} posted for ${entry.packageName}, ${entry.apkUris.size} staged uri(s)")
        onFinish()
    }
}
