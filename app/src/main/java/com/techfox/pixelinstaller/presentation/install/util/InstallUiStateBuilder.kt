package com.techfox.pixelinstaller.presentation.install.util

import android.net.Uri
import com.techfox.pixelinstaller.domain.manager.ProfileManager
import com.techfox.pixelinstaller.domain.model.ApkInfo
import com.techfox.pixelinstaller.domain.model.SessionData
import com.techfox.pixelinstaller.domain.model.SessionProgress
import com.techfox.pixelinstaller.presentation.install.AttachedObb
import com.techfox.pixelinstaller.presentation.install.BatchInstallState
import com.techfox.pixelinstaller.presentation.install.DialogStage
import com.techfox.pixelinstaller.presentation.install.DownloadState
import com.techfox.pixelinstaller.presentation.install.InstallUiState
import com.techfox.pixelinstaller.presentation.install.ObbCopyState
import com.techfox.pixelinstaller.presentation.install.ScanState
import com.techfox.pixelinstaller.presentation.install.WatchSendState
import com.techfox.pixelinstaller.presentation.sync.SyncState

object InstallUiStateBuilder {

    fun build(flows: Array<Any?>): InstallUiState {
        @Suppress("UNCHECKED_CAST")
        return InstallUiState(
            sessions = flows[0] as List<SessionData>,
            sessionsProgress = flows[1] as List<SessionProgress>,
            isLoading = flows[2] as Boolean,
            pendingApkInfo = flows[3] as ApkInfo?,
            downloadState = flows[4] as DownloadState,
            scanState = flows[5] as ScanState,
            obbCopyState = flows[6] as ObbCopyState,
            attachedObbFiles = flows[7] as List<AttachedObb>,
            batchState = flows[8] as BatchInstallState,
            dialogStage = flows[9] as DialogStage,
            mergeSplits = flows[10] as Boolean,
            installerProfiles = ProfileManager.parseProfiles(flows[11] as String?),
            appProfileMapping = ProfileManager.parseMapping(flows[12] as String?),
            syncState = flows[13] as SyncState,
            selectedProfileId = flows[14] as String?,
            allUsers = flows[15] as Boolean,
            selectedUserId = flows[16] as Int?,
            isApk = flows[17] as Boolean,
            batchDetailUri = flows[18] as Uri?,
            dialogDownloadProgress = flows[19] as com.techfox.pixelinstaller.core.network.DownloadProgress?,
            watchSendState = flows[20] as WatchSendState,
            abiOverride = flows[21] as String?,
        )
    }
}
