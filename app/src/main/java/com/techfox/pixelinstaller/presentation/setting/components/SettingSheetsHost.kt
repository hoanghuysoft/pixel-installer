package com.techfox.pixelinstaller.presentation.setting.components

import androidx.compose.runtime.Composable
import androidx.datastore.preferences.core.Preferences
import com.techfox.pixelinstaller.core.billing.BillingManager
import com.techfox.pixelinstaller.presentation.composable.InstallPriorityBottomSheet
import com.techfox.pixelinstaller.presentation.pro.UpgradeProBottomSheet
import com.techfox.pixelinstaller.presentation.setting.SettingUiState
import com.techfox.pixelinstaller.presentation.setting.SettingViewModel
import com.techfox.pixelinstaller.presentation.setting.backup.BackupSheetsHost
import com.techfox.pixelinstaller.presentation.setting.backup.BackupViewModel

@Composable
fun SettingSheetsHost(
    backupViewModel: BackupViewModel,
    onPickerReady: (() -> Unit) -> Unit,
    showInstallOptionsSheet: Boolean,
    onDismissInstallOptionsSheet: () -> Unit,
    showInstallPrioritySheet: Boolean,
    onDismissInstallPrioritySheet: () -> Unit,
    showSyncOptionsSheet: Boolean,
    onDismissSyncOptionsSheet: () -> Unit,
    showUpgradeProSheet: Boolean,
    onDismissUpgradeProSheet: () -> Unit,
    billingManager: BillingManager,
    uiState: SettingUiState,
    useDhizuku: Boolean,
    onPrivilegedOptionChanged: (SettingViewModel.PrivilegedOption, Boolean) -> Unit,
    onInstallerPackageChanged: (String) -> Unit,
    onShizukuOptionChanged: (Preferences.Key<Boolean>, Boolean) -> Unit,
    onSyncServerPortChanged: (String) -> Unit,
    onSyncRequirePinChanged: (Boolean) -> Unit,
    onSyncPinCodeChanged: (String) -> Unit,
) {
    BackupSheetsHost(
        viewModel = backupViewModel,
        onPickerReady = onPickerReady,
    )

    if (showInstallOptionsSheet) {
        InstallOptionsBottomSheet(
            uiState = uiState,
            useDhizuku = useDhizuku,
            onDismiss = onDismissInstallOptionsSheet,
            onPrivilegedOptionChanged = onPrivilegedOptionChanged,
            onInstallerPackageChanged = onInstallerPackageChanged,
            onShizukuOptionChanged = onShizukuOptionChanged,
        )
    }

    if (showInstallPrioritySheet) {
        InstallPriorityBottomSheet(
            onDismissRequest = onDismissInstallPrioritySheet,
        )
    }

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
