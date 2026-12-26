package com.techfox.pixelinstaller.presentation.manage.util

import android.content.Context
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.presentation.manage.PrivilegedActionResult
import com.techfox.pixelinstaller.presentation.setting.security.util.SystemInstallerManager

/**
 * Privileged (Root/Shizuku) app-management actions no longer exist: Pixel
 * Installer ships only the standard system installer, so force-stop,
 * enable/disable, clear-data, privileged launch and Secure Folder installs
 * cannot run. Every entry point below reports the same unavailable failure
 * the UI already surfaces via [PrivilegedActionResult]; the signatures are
 * kept so existing call sites keep compiling.
 */
object ManagePrivilegedActionHelper {

    private fun unavailable(context: Context): PrivilegedActionResult =
        PrivilegedActionResult.Failure(context.getString(R.string.manage_privileged_unavailable))

    suspend fun openAppPrivileged(
        context: Context,
        packageName: String,
        appName: String,
    ): PrivilegedActionResult = unavailable(context)

    suspend fun forceStop(
        context: Context,
        packageName: String,
        appName: String,
    ): PrivilegedActionResult {
        if (packageName == context.packageName) {
            return PrivilegedActionResult.Failure(context.getString(R.string.manage_action_force_stop_self_blocked))
        }
        return unavailable(context)
    }

    suspend fun setEnabled(
        context: Context,
        packageName: String,
        appName: String,
        enabled: Boolean,
    ): PrivilegedActionResult {
        if (packageName == context.packageName) {
            return PrivilegedActionResult.Failure(context.getString(R.string.manage_action_disable_self_blocked))
        }
        if (!enabled && SystemInstallerManager.isProtectedSystemInstaller(packageName)) {
            return PrivilegedActionResult.Failure(context.getString(R.string.manage_action_disable_system_installer_blocked))
        }
        return unavailable(context)
    }

    suspend fun clearAllData(
        context: Context,
        packageName: String,
        appName: String,
    ): PrivilegedActionResult {
        if (packageName == context.packageName) {
            return PrivilegedActionResult.Failure(context.getString(R.string.manage_action_clear_data_self_blocked))
        }
        return unavailable(context)
    }

    suspend fun runPrivilegedBatch(
        context: Context,
        packages: List<String>,
        actionLabelRes: Int,
    ): PrivilegedActionResult = unavailable(context)

    suspend fun installToSecureFolder(
        context: Context,
        packageName: String,
        appName: String,
        userId: Int,
    ): PrivilegedActionResult = unavailable(context)
}
