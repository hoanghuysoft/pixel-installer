package com.techfox.pixelinstaller.presentation.setting

import com.techfox.pixelinstaller.core.domain.AppThemePreset
import com.techfox.pixelinstaller.core.domain.ThemeMode
import com.techfox.pixelinstaller.domain.model.InstallerProfile

const val DEFAULT_INSTALLER_PACKAGE_NAME = "com.android.vending"

data class SettingThemeState(
    val mode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val amoledMode: Boolean = false,
    val themePreset: AppThemePreset = AppThemePreset.Orange,
)

data class SyncOptions(
    val requirePin: Boolean = true,
    val pinCode: String = "",
    val serverPort: String = "8080",
)

data class CommonInstallOptions(
    val replaceExisting: Boolean,
    val requestDowngrade: Boolean,
    val grantAllPermissions: Boolean,
    val allowTest: Boolean,
    val bypassLowTargetSdk: Boolean,
    val allUsers: Boolean,
    val setInstallSource: Boolean,
    val installerPackageName: String,
    val allowRestrictedPermissions: Boolean = false,
    val dontKillApp: Boolean = false,
    val disableVerification: Boolean = false,
    val enableRollback: Boolean = false,
    val requestUpdateOwnership: Boolean = false,
    val dex2oatOptimization: Boolean = false,
)

enum class SecurityLevel {
    Normal,
    Strict;

    companion object {
        fun from(stored: String?, legacyStrict: Boolean = false): SecurityLevel =
            entries.firstOrNull { it.name == stored }
                ?: if (legacyStrict) Strict else Normal
    }
}

enum class ShizukuState {
    NOT_INSTALLED,   // no Shizuku app and no Sui — nothing to talk to
    NOT_RUNNING,     // Shizuku app installed but service not started (binder dead)
    UNSUPPORTED,     // pre-v11 Shizuku — modern API calls unavailable
    NO_PERMISSION,   // binder alive, permission not granted
    READY,           // binder alive, permission granted
}

data class SettingUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val amoledMode: Boolean = false,
    val themePreset: AppThemePreset = AppThemePreset.Orange,
    val virusTotalApiKey: String = "",
    val virusTotalDisabled: Boolean = false,
    val deleteApkAfterInstall: Boolean = false,
    val autoOpenAfterInstall: Boolean = false,
    val syncOptions: SyncOptions = SyncOptions(),
    val appVersion: String = "",
    val biometricLockInstall: Boolean = false,
    val biometricLockUninstall: Boolean = false,
    val dialogInstallMode: Boolean = true,
    val autoConfirmExternalInstall: Boolean = false,
    val autoApproveCallerApps: Boolean = false,
    val autoApproveCount: Int = 0,
    val autoApproveBlockTrackers: Boolean = false,
    val showDownloadTab: Boolean = true,
    val extractorOutputPath: String = "",
    val extractorFilenameTemplate: String = "{name}-{version}",
    val installerProfiles: List<InstallerProfile> = emptyList(),
    val appProfileMapping: Map<String, String> = emptyMap(),
    val isDefaultInstaller: Boolean = false,
    val isDefaultUninstaller: Boolean = false,
    val selectedLanguage: String = "",
    /**
     * True when the device has at least one biometric or device-credential enrolled.
     * Used to inform the user that the toggles will be no-ops until they
     * enrol a fingerprint or set a screen lock.
     */
    val biometricEnrolmentAvailable: Boolean = false,
)
