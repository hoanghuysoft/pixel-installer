package com.techfox.pixelinstaller.presentation.setting.util

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * Everything Shizuku / Dhizuku / Root / Custom / MicroG lived here and is gone:
 * Pixel Installer ships only the DEFAULT backend (standard system installer),
 * so there are no privilege flows left. What remains is the default
 * installer / uninstaller role status, delegated to [SettingDefaultRoleDelegate].
 */
class SettingPrivilegeDelegate(
    private val application: Application,
    private val scope: CoroutineScope,
    private val emitEvent: (Int) -> Unit,
) {
    private val defaultRoleDelegate = SettingDefaultRoleDelegate(
        application = application,
        scope = scope,
        emitEvent = emitEvent,
    )

    val isDefaultInstaller: StateFlow<Boolean> = defaultRoleDelegate.isDefaultInstaller
    val isDefaultUninstaller: StateFlow<Boolean> = defaultRoleDelegate.isDefaultUninstaller

    fun toggleDefaultInstaller(enabled: Boolean) = defaultRoleDelegate.toggleDefaultInstaller(enabled)
    fun updateDefaultInstallerStatus() = defaultRoleDelegate.updateDefaultInstallerStatus()
    fun toggleDefaultUninstaller(enabled: Boolean) = defaultRoleDelegate.toggleDefaultUninstaller(enabled)
    fun updateDefaultUninstallerStatus() = defaultRoleDelegate.updateDefaultUninstallerStatus()
}
