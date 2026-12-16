package com.techfox.pixelinstaller.presentation.setting.components

import androidx.compose.runtime.Composable
import com.techfox.pixelinstaller.core.billing.BillingManager
import com.techfox.pixelinstaller.presentation.pro.UpgradeProBottomSheet
import com.techfox.pixelinstaller.presentation.setting.SettingUiState
import com.techfox.pixelinstaller.presentation.setting.backup.BackupSheetsHost
import com.techfox.pixelinstaller.presentation.setting.backup.BackupViewModel

@Composable
fun SettingSheetsHost(
    backupViewModel: BackupViewModel,
    onPickerReady: (() -> Unit) -> Unit,
    showSyncOptionsSheet: Boolean,
    onDismissSyncOptionsSheet: () -> Unit,
    showUpgradeProSheet: Boolean,
    onDismissUpgradeProSheet: () -> Unit,
    billingManager: BillingManager,
    uiState: SettingUiState,
    onSyncServerPortChanged: (String) -> Unit,
    onSyncRequirePinChanged: (Boolean) -> Unit,
    onSyncPinCodeChanged: (String) -> Unit,
) {
    BackupSheetsHost(
        viewModel = backupViewModel,
        onPickerReady = onPickerReady,
    )

    if (showSyncOptionsSheet) {
        SyncOptionsBottomSheet(
            syncOptions = uiState.syncOptions,
            onDismiss = onDismissSyncOptionsSheet,
            onSyncServerPortChanged = onSyncServerPortChanged,
            onSyncRequirePinChanged = onSyncRequirePinChanged,
            onSyncPinCodeChanged = onSyncPinCodeChanged,
        )
    }

    if (showUpgradeProSheet) {
        UpgradeProBottomSheet(
            billingManager = billingManager,
            onDismissRequest = onDismissUpgradeProSheet,
            source = com.techfox.pixelinstaller.core.telemetry.TelemetryEvents.SOURCE_SETTINGS_BANNER,
        )
    }
}
