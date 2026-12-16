package com.techfox.pixelinstaller.presentation.setting

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.domain.AppThemePreset
import com.techfox.pixelinstaller.core.domain.ThemeMode
import com.techfox.pixelinstaller.domain.model.ExternalOpenMode
import com.techfox.pixelinstaller.domain.model.InstallUiStyle
import com.techfox.pixelinstaller.domain.model.InstallerProfile
import com.techfox.pixelinstaller.presentation.setting.util.SettingPreferencesDelegate
import com.techfox.pixelinstaller.presentation.setting.util.SettingPrivilegeDelegate
import com.techfox.pixelinstaller.presentation.setting.util.SettingProfilesDelegate
import com.techfox.pixelinstaller.presentation.setting.util.SettingUiStateBuilder
import com.techfox.pixelinstaller.util.LocaleHelper
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingViewModel(
    private val application: Application,
) : ViewModel() {

    private val dataStore = application.dataStore

    private val _events = Channel<Int>(Channel.BUFFERED)
    val events: Flow<Int> = _events.receiveAsFlow()

    private fun emitEvent(stringRes: Int) {
        viewModelScope.launch {
            _events.send(stringRes)
        }
    }

    private val privilegeDelegate = SettingPrivilegeDelegate(
        application = application,
        scope = viewModelScope,
        emitEvent = { emitEvent(it) },
    )

    private val preferencesDelegate = SettingPreferencesDelegate(
        application = application,
        scope = viewModelScope,
        emitEvent = { emitEvent(it) },
    )

    private val profilesDelegate = SettingProfilesDelegate(
        application = application,
        scope = viewModelScope,
    )

    val securityLevel: StateFlow<SecurityLevel> = preferencesDelegate.securityLevel
    val externalOpenMode: StateFlow<ExternalOpenMode> = preferencesDelegate.externalOpenMode
    val installUiStyle: StateFlow<InstallUiStyle> = preferencesDelegate.installUiStyle
    val blacklist: StateFlow<List<String>> = preferencesDelegate.blacklist
    val autoApproveEnabled: StateFlow<Boolean> = preferencesDelegate.autoApproveEnabled
    val autoApprovePackages: StateFlow<Set<String>> = preferencesDelegate.autoApprovePackages
    val analyticsEnabled: StateFlow<Boolean> = preferencesDelegate.analyticsEnabled

    private val _selectedLanguage = MutableStateFlow(LocaleHelper.getStoredLanguage(application))

    val uiState: StateFlow<SettingUiState> = combine(
        dataStore.data.map { prefs ->
            val modeName = prefs[PreferencesKeys.THEME_MODE] ?: ThemeMode.System.name
            val mode = ThemeMode.entries.find { it.name == modeName } ?: ThemeMode.System
            val dynamicColor = prefs[PreferencesKeys.DYNAMIC_COLOR] ?: false
            val amoledMode = prefs[PreferencesKeys.AMOLED_MODE] ?: false
            val presetName = prefs[PreferencesKeys.THEME_PRESET] ?: AppThemePreset.Orange.name
            val preset = AppThemePreset.entries.find { it.name == presetName } ?: AppThemePreset.Orange
            SettingThemeState(mode, dynamicColor, amoledMode, preset)
        },
        dataStore.data.map { it[PreferencesKeys.VIRUSTOTAL_API_KEY] ?: "" },
        dataStore.data.map { it[PreferencesKeys.DELETE_APK_AFTER_INSTALL] ?: false },
        dataStore.data.map { prefs ->
            SyncOptions(
                requirePin = prefs[PreferencesKeys.SYNC_REQUIRE_PIN] ?: true,
                pinCode = prefs[PreferencesKeys.SYNC_PIN_CODE] ?: "",
                serverPort = prefs[PreferencesKeys.SYNC_SERVER_PORT] ?: "8080",
            )
        },
        dataStore.data.map { prefs ->
            (prefs[PreferencesKeys.BIOMETRIC_LOCK_INSTALL] ?: false) to
                (prefs[PreferencesKeys.BIOMETRIC_LOCK_UNINSTALL] ?: false)
        },
        dataStore.data.map { prefs ->
            listOf(
                prefs[PreferencesKeys.DIALOG_INSTALL_MODE] ?: true,
                prefs[PreferencesKeys.AUTO_OPEN_AFTER_INSTALL] ?: false,
                prefs[PreferencesKeys.AUTO_CONFIRM_EXTERNAL_INSTALL] ?: false,
                prefs[PreferencesKeys.SHOW_DOWNLOAD_TAB] ?: true,
                prefs[PreferencesKeys.STRICT_VIRUSTOTAL_CHECK] ?: false,
                prefs[PreferencesKeys.AUTO_APPROVE_CALLER_APPS] ?: false,
                prefs[PreferencesKeys.AUTO_APPROVE_BLOCK_TRACKERS] ?: false,
                prefs[PreferencesKeys.DISABLE_VIRUSTOTAL] ?: false,
            )
        },
        dataStore.data.map { prefs ->
            listOf(
                prefs[PreferencesKeys.APK_EXTRACTOR_OUTPUT_PATH] ?: "",
                prefs[PreferencesKeys.APK_EXTRACTOR_FILENAME_TEMPLATE] ?: "{name}-{version}",
                prefs[PreferencesKeys.INSTALLER_PROFILES] ?: "",
                prefs[PreferencesKeys.APP_PROFILE_MAPPING] ?: "",
                (prefs[PreferencesKeys.AUTO_APPROVE_PACKAGES]?.size ?: 0).toString(),
            )
        },
        _selectedLanguage,
        privilegeDelegate.isDefaultInstaller,
        privilegeDelegate.isDefaultUninstaller,
    ) { flows ->
        SettingUiStateBuilder.build(application, flows)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingUiState(),
    )

    // ── Theme Delegates ─────────────────────────────────────────────────────

    fun setThemeMode(mode: ThemeMode) = preferencesDelegate.setThemeMode(mode)
    fun setDynamicColor(enabled: Boolean) = preferencesDelegate.setDynamicColor(enabled)
    fun setAmoledMode(enabled: Boolean) = preferencesDelegate.setAmoledMode(enabled)
    fun setThemePreset(preset: AppThemePreset) = preferencesDelegate.setThemePreset(preset)

    // ── Default installer / uninstaller role ──────────────────────────────

    fun toggleDefaultInstaller(enabled: Boolean) = privilegeDelegate.toggleDefaultInstaller(enabled)
    fun toggleDefaultUninstaller(enabled: Boolean) = privilegeDelegate.toggleDefaultUninstaller(enabled)
    fun updateDefaultInstallerStatus() = privilegeDelegate.updateDefaultInstallerStatus()
    fun updateDefaultUninstallerStatus() = privilegeDelegate.updateDefaultUninstallerStatus()

    // No-op stubs kept for out-of-set callers (InstallActivity,
    // InstallTipOverlay) that still refresh the old privilege states on
    // resume. There is no Shizuku / Root state left to refresh.
    fun updateShizukuState() {}
    fun refreshRootState() {}
    fun refreshDhizukuState() {}

    // ── Preferences Delegates ───────────────────────────────────────────────

    fun setInstallUiStyle(style: InstallUiStyle) = preferencesDelegate.setInstallUiStyle(style)
    fun setExternalOpenMode(mode: ExternalOpenMode) = preferencesDelegate.setExternalOpenMode(mode)
    fun setSecurityLevel(level: SecurityLevel) = preferencesDelegate.setSecurityLevel(level)
    fun addToBlacklist(packageName: String) = preferencesDelegate.addToBlacklist(packageName)
    fun removeFromBlacklist(packageName: String) = preferencesDelegate.removeFromBlacklist(packageName)
    fun setVirusTotalApiKey(key: String) = preferencesDelegate.setVirusTotalApiKey(key)
    fun setStrictVirusTotalCheck(enabled: Boolean) = preferencesDelegate.setStrictVirusTotalCheck(enabled)
    fun setVirusTotalDisabled(enabled: Boolean) = preferencesDelegate.setVirusTotalDisabled(enabled)
    fun setDeleteApkAfterInstall(enabled: Boolean) = preferencesDelegate.setDeleteApkAfterInstall(enabled)
    fun setAutoOpenAfterInstall(enabled: Boolean) = preferencesDelegate.setAutoOpenAfterInstall(enabled)
    fun setBiometricLockInstall(enabled: Boolean) = preferencesDelegate.setBiometricLockInstall(enabled)
    fun setBiometricLockUninstall(enabled: Boolean) = preferencesDelegate.setBiometricLockUninstall(enabled)
    fun setDialogInstallMode(enabled: Boolean) = preferencesDelegate.setDialogInstallMode(enabled)
    fun setAutoConfirmExternalInstall(enabled: Boolean) = preferencesDelegate.setAutoConfirmExternalInstall(enabled)
    fun setAutoApproveEnabled(enabled: Boolean) = preferencesDelegate.setAutoApproveEnabled(enabled)
    fun setAutoApproveBlockTrackers(enabled: Boolean) =
        preferencesDelegate.setAutoApproveBlockTrackers(enabled)
    fun toggleAutoApprovePackage(packageName: String, approved: Boolean) =
        preferencesDelegate.toggleAutoApprovePackage(packageName, approved)
    fun setAutoApprovePackages(packages: Set<String>) = preferencesDelegate.setAutoApprovePackages(packages)
    fun setShowDownloadTab(enabled: Boolean) = preferencesDelegate.setShowDownloadTab(enabled)
    fun setSyncRequirePin(enabled: Boolean) = preferencesDelegate.setSyncRequirePin(enabled)
    fun setSyncPinCode(code: String) = preferencesDelegate.setSyncPinCode(code)
    fun setSyncServerPort(port: String) = preferencesDelegate.setSyncServerPort(port)
    fun setExtractorOutputPath(path: String) = preferencesDelegate.setExtractorOutputPath(path)
    fun setExtractorFilenameTemplate(template: String) = preferencesDelegate.setExtractorFilenameTemplate(template)
    fun setAnalyticsEnabled(enabled: Boolean) = preferencesDelegate.setAnalyticsEnabled(enabled)
    fun setPrimaryScanner(scannerId: String) = preferencesDelegate.setPrimaryScanner(scannerId)
    fun setAutoFallbackEnabled(enabled: Boolean) = preferencesDelegate.setAutoFallbackEnabled(enabled)
    fun setOfflineChecksEnabled(enabled: Boolean) = preferencesDelegate.setOfflineChecksEnabled(enabled)
    val githubPatToken: StateFlow<String> = preferencesDelegate.githubPatToken
    fun setGithubPatToken(token: String) = preferencesDelegate.setGithubPatToken(token)
    val downloadMaxConnections: StateFlow<Int> = preferencesDelegate.downloadMaxConnections
    fun setDownloadMaxConnections(count: Int) = preferencesDelegate.setDownloadMaxConnections(count)

    // ── Profiles Delegates ──────────────────────────────────────────────────

    fun saveProfile(profile: InstallerProfile, onSaved: () -> Unit = {}) = profilesDelegate.saveProfile(profile, onSaved)
    fun deleteProfile(profileId: String) = profilesDelegate.deleteProfile(profileId)

    // ── Language ────────────────────────────────────────────────────────────

    fun setLanguage(tag: String) {
        LocaleHelper.setAppLanguage(application, tag)
        _selectedLanguage.value = tag
    }
}
