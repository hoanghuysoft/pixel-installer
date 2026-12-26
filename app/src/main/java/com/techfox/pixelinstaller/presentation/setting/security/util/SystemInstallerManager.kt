package com.techfox.pixelinstaller.presentation.setting.security.util

import android.content.Context
import android.content.pm.PackageManager
import timber.log.Timber

/**
 * Resolves the Android system package installer and reports whether it is
 * disabled. Freezing/unfreezing/restoring the system installer and revoking
 * other apps' install permission used to run through Shizuku or Root; Pixel
 * Installer ships no privileged backend anymore, so those operations can
 * no longer succeed and now report failure / zero. The functions are kept
 * for their existing call sites. Freezing is intentionally unsupported:
 * upstream removed the freeze switch because it can bootloop OEM firmware.
 */
object SystemInstallerManager {

    private val CANDIDATE_INSTALLERS = listOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
    )

    val SYSTEM_INSTALLER_PACKAGES: Set<String> = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.oplus.appdetail",
        "com.coloros.appdetail",
        "com.vivo.appinstaller",
        "com.huawei.appmarket.packageinstaller",
    )

    fun isProtectedSystemInstaller(packageName: String): Boolean =
        packageName in SYSTEM_INSTALLER_PACKAGES

    /**
     * Resolves the primary system package installer on this device.
     */
    fun findSystemPackageInstaller(context: Context): String? {
        val pm = context.packageManager
        for (pkg in CANDIDATE_INSTALLERS) {
            try {
                // Check if package exists even if disabled
                pm.getPackageInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
                return pkg
            } catch (_: PackageManager.NameNotFoundException) {
                // Continue searching
            }
        }
        return null
    }

    /**
     * Checks if any known system package installer on this device is currently disabled.
     */
    fun isSystemPackageInstallerDisabled(context: Context): Boolean {
        val pm = context.packageManager
        for (pkg in CANDIDATE_INSTALLERS) {
            val installed = try {
                pm.getPackageInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
            if (!installed) continue
            val disabled = try {
                val state = pm.getApplicationEnabledSetting(pkg)
                state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
                    state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            } catch (_: Throwable) {
                false
            }
            if (disabled) return true
        }
        return false
    }

    /**
     * Re-enables any frozen system package installer on this device.
     * Upstream does this via Shizuku or Root; no privileged backend remains,
     * so this always returns false.
     */
    suspend fun restoreSystemInstaller(context: Context): Boolean {
        Timber.i("Cannot restore system installer: no privileged backend available")
        return false
    }

    /**
     * Revokes `REQUEST_INSTALL_PACKAGES` permission from all third-party apps on the device
     * using `appops set <pkg> REQUEST_INSTALL_PACKAGES ignore`.
     * Previously done via Shizuku or Root; no privileged backend remains,
     * so this always returns 0.
     */
    suspend fun revokeOtherAppsInstallPermission(
        context: Context,
        isRoot: Boolean,
        isShizuku: Boolean,
    ): Int {
        Timber.i("Cannot revoke install permissions: no privileged backend available")
        return 0
    }
}
