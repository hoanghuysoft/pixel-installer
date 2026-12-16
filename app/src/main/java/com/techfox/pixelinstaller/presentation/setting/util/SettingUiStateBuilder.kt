package com.techfox.pixelinstaller.presentation.setting.util

import android.app.Application
import com.techfox.pixelinstaller.domain.manager.ProfileManager
import com.techfox.pixelinstaller.presentation.setting.SettingThemeState
import com.techfox.pixelinstaller.presentation.setting.SettingUiState
import com.techfox.pixelinstaller.presentation.setting.SyncOptions
import com.techfox.pixelinstaller.util.BiometricGate

object SettingUiStateBuilder {

    /**
     * Flow indices, matching the combine() in SettingViewModel:
     * 0 themeState, 1 virusTotal key, 2 delete-after-install, 3 sync options,
     * 4 biometric flags, 5 interface flags, 6 extractor + profiles,
     * 7 selected language, 8 is-default-installer, 9 is-default-uninstaller.
     */
    fun build(
        application: Application,
        flows: Array<*>,
    ): SettingUiState {
        val themeState = flows[0] as SettingThemeState
        val vtKey = flows[1] as String
        val deleteApk = flows[2] as Boolean
        val syncOpts = flows[3] as SyncOptions
        @Suppress("UNCHECKED_CAST")
        val biometricFlags = flows[4] as Pair<Boolean, Boolean>
        @Suppress("UNCHECKED_CAST")
        val interfaceFlags = flows[5] as List<Boolean>
        val dialogMode = interfaceFlags[0]
        val autoOpen = interfaceFlags[1]
        val autoConfirm = interfaceFlags[2]
        val showDownload = interfaceFlags[3]
        val autoApprove = interfaceFlags.getOrElse(5) { false }
        val autoApproveBlockTrackers = interfaceFlags.getOrElse(6) { false }
        val virusTotalDisabled = interfaceFlags.getOrElse(7) { false }
        @Suppress("UNCHECKED_CAST")
        val extractorAndProfiles = flows[6] as List<String>
        val extractorPath = extractorAndProfiles[0]
        val extractorTemplate = extractorAndProfiles[1]
        val profilesJson = extractorAndProfiles[2]
        val mappingJson = extractorAndProfiles[3]
        val autoApproveCount = extractorAndProfiles.getOrNull(4)?.toIntOrNull() ?: 0
        val selectedLang = flows[7] as String
        val isDefault = flows[8] as Boolean
        val isDefaultUninstaller = flows[9] as Boolean

        val versionName = try {
            application.packageManager
                .getPackageInfo(application.packageName, 0)
                .versionName ?: ""
        } catch (_: Exception) {
            ""
        }

        return SettingUiState(
            isLoading = false,
            themeMode = themeState.mode,
            dynamicColor = themeState.dynamicColor,
            amoledMode = themeState.amoledMode,
            themePreset = themeState.themePreset,
            virusTotalApiKey = vtKey,
            virusTotalDisabled = virusTotalDisabled,
            deleteApkAfterInstall = deleteApk,
            autoOpenAfterInstall = autoOpen,
            syncOptions = syncOpts,
            appVersion = versionName,
            biometricLockInstall = biometricFlags.first,
            biometricLockUninstall = biometricFlags.second,
            biometricEnrolmentAvailable = BiometricGate.canAuthenticate(application),
            dialogInstallMode = dialogMode,
            autoConfirmExternalInstall = autoConfirm,
            autoApproveCallerApps = autoApprove,
            autoApproveCount = autoApproveCount,
            autoApproveBlockTrackers = autoApproveBlockTrackers,
            showDownloadTab = showDownload,
            extractorOutputPath = extractorPath,
            extractorFilenameTemplate = extractorTemplate,
            installerProfiles = ProfileManager.parseProfiles(profilesJson),
            appProfileMapping = ProfileManager.parseMapping(mappingJson),
            selectedLanguage = selectedLang,
            isDefaultInstaller = isDefault,
            isDefaultUninstaller = isDefaultUninstaller,
        )
    }
}
