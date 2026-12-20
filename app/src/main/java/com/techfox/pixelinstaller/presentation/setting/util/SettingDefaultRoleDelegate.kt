package com.techfox.pixelinstaller.presentation.setting.util

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import com.techfox.pixelinstaller.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import androidx.core.net.toUri

/**
 * Tracks whether this app is the default installer / uninstaller handler and
 * reports the toggle attempts. Pixel Installer ships no privileged backend
 * (Shizuku / Root were removed), so the default roles can no longer be set
 * programmatically — toggling only explains that to the user. The status
 * probes below are plain PackageManager intent resolution and still work.
 */
class SettingDefaultRoleDelegate(
    private val application: Application,
    private val scope: CoroutineScope,
    private val emitEvent: (Int) -> Unit,
) {
    private val _isDefaultInstaller = MutableStateFlow(false)
    val isDefaultInstaller: StateFlow<Boolean> = _isDefaultInstaller.asStateFlow()

    private val _isDefaultUninstaller = MutableStateFlow(false)
    val isDefaultUninstaller: StateFlow<Boolean> = _isDefaultUninstaller.asStateFlow()

    fun toggleDefaultInstaller(enabled: Boolean) {
        // No privileged backend remains to write the default-installer setting.
        // The user picks the default handler in the system chooser instead.
        emitEvent(R.string.setting_default_installer_needs_backend)
        updateDefaultInstallerStatus()
    }

    private fun resolveIsDefaultInstaller(): Boolean {
        val probe = Intent(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            setDataAndType(
                "content://storage/emulated/0/test.apk".toUri(),
                "application/vnd.android.package-archive",
            )
        }
        val resolved = try {
            application.packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
        } catch (t: Throwable) {
            Timber.w(t, "resolveActivity failed")
            null
        }
        return resolved?.activityInfo?.packageName == application.packageName
    }

    fun updateDefaultInstallerStatus() {
        scope.launch(Dispatchers.IO) {
            _isDefaultInstaller.value = resolveIsDefaultInstaller()
        }
    }

    fun toggleDefaultUninstaller(enabled: Boolean) {
        // No privileged backend remains to write the default-uninstaller setting.
        emitEvent(R.string.setting_default_uninstaller_needs_backend)
        updateDefaultUninstallerStatus()
    }

    private fun resolveIsDefaultUninstaller(): Boolean {
        val uri = "package:com.techfox.pixelinstaller.test".toUri()
        val pDelete = Intent(Intent.ACTION_DELETE).apply { addCategory(Intent.CATEGORY_DEFAULT); data = uri }
        val pUninstall = Intent(Intent.ACTION_UNINSTALL_PACKAGE).apply { addCategory(Intent.CATEGORY_DEFAULT); data = uri }
        val pm = application.packageManager
        val rDelete = runCatching { pm.resolveActivity(pDelete, PackageManager.MATCH_DEFAULT_ONLY) }.getOrNull()
        val rUninstall = runCatching { pm.resolveActivity(pUninstall, PackageManager.MATCH_DEFAULT_ONLY) }.getOrNull()
        val pkg = application.packageName
        return rDelete?.activityInfo?.packageName == pkg || rUninstall?.activityInfo?.packageName == pkg
    }

    fun updateDefaultUninstallerStatus() {
        scope.launch(Dispatchers.IO) {
            _isDefaultUninstaller.value = resolveIsDefaultUninstaller()
        }
    }
}
