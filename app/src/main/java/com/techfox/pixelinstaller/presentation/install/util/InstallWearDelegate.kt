package com.techfox.pixelinstaller.presentation.install.util

import android.app.Application
import android.net.Uri
import com.techfox.pixelinstaller.core.util.WatchAppCheck
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.presentation.install.ScanState
import com.techfox.pixelinstaller.presentation.install.WatchSendState
import com.techfox.pixelinstaller.presentation.install.wear.WearApkSender
import com.techfox.pixelinstaller.presentation.install.wear.WearTransferService
import com.techfox.pixelinstaller.presentation.install.wear.WearTransferState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Backs the Send-to-Watch sheet: which watch is reachable, which packages are on this device, and
 * the handover to [WearTransferService], which owns the transfer itself.
 */
class InstallWearDelegate(
    private val application: Application,
    private val scope: CoroutineScope,
) {
    val sendState: StateFlow<WatchSendState> = WearTransferState.state

    private val _watchName = MutableStateFlow<String?>(null)
    val watchName: StateFlow<String?> = _watchName.asStateFlow()

    private val _isLookingUpWatch = MutableStateFlow(false)
    val isLookingUpWatch: StateFlow<Boolean> = _isLookingUpWatch.asStateFlow()

    // Kept apart from InstallScanDelegate's scan so opening this sheet cannot pop the other one.
    private val _apkScanState = MutableStateFlow<ScanState>(ScanState.Idle)
    val apkScanState: StateFlow<ScanState> = _apkScanState.asStateFlow()

    private var scanJob: Job? = null
    private var precheckJob: Job? = null

    fun refreshWatch() {
        scope.launch {
            _isLookingUpWatch.value = true
            _watchName.value = WearApkSender.connectedWatchName(application)
            _isLookingUpWatch.value = false
        }
    }

    fun scanForApks(force: Boolean = false) {
        if (!force && _apkScanState.value is ScanState.Ready) return
        scanJob?.cancel()
        _apkScanState.value = ScanState.Scanning()
        scanJob = scope.launch {
            val readyState = InstallScanHelper.performDeviceScan(application) { status, count, progress ->
                _apkScanState.value = ScanState.Scanning(status = status, foundCount = count, progress = progress)
            }
            if (readyState is ScanState.Ready) {
                _apkScanState.value = ScanState.Scanning(
                    status = application.getString(R.string.find_auto_count, readyState.files.size),
                    foundCount = readyState.files.size,
                    progress = 1.0f,
                )
                kotlinx.coroutines.delay(300)
            }
            _apkScanState.value = readyState
        }
    }

    fun reportUnsupported(reason: String) {
        WearTransferState.update(WatchSendState.Unsupported(reason))
    }

    /**
     * [declaresWatchFeature] comes from the parsed APK when the caller already has it; `null` means
     * it has to be read off [apkUri] first.
     */
    fun sendToWatch(apkUri: Uri, fileName: String, declaresWatchFeature: Boolean?) {
        if (sendState.value is WatchSendState.Sending) return
        if (declaresWatchFeature != null) {
            startOrConfirm(apkUri, fileName, declaresWatchFeature)
            return
        }

        WearTransferState.update(WatchSendState.CheckingWatch)
        precheckJob = scope.launch {
            startOrConfirm(apkUri, fileName, WatchAppCheck.declaresWatchFeature(application, apkUri))
        }
    }

    fun confirmSendToWatch() {
        val pending = sendState.value as? WatchSendState.ConfirmNotWatchApp ?: return
        WearTransferService.start(
            context = application,
            uri = pending.apkUri,
            fileName = pending.fileName,
            isWatchApp = false,
            deviceName = _watchName.value,
        )
    }

    fun cancelWatchSend() {
        precheckJob?.cancel()
        // The confirm prompt is the only state the service never sees, so it has nothing to cancel.
        if (sendState.value is WatchSendState.ConfirmNotWatchApp) {
            WearTransferState.reset()
            return
        }
        WearTransferService.cancel(application)
    }

    fun dismissWatchSend() {
        WearTransferState.reset()
    }

    private fun startOrConfirm(apkUri: Uri, fileName: String, declaresWatchFeature: Boolean) {
        if (declaresWatchFeature) {
            WearTransferService.start(
                context = application,
                uri = apkUri,
                fileName = fileName,
                isWatchApp = true,
                deviceName = _watchName.value,
            )
        } else {
            WearTransferState.update(WatchSendState.ConfirmNotWatchApp(apkUri, fileName))
        }
    }
}
