package com.techfox.pixelinstaller.presentation.setting.security.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import timber.log.Timber

/**
 * Resolves the Android system package installer and reports whether it (or its
 * `UninstallerActivity` component) is disabled. Freezing/unfreezing/restoring
 * the system installer used to run through Shizuku or Root; Pixel Installer
 * ships no privileged backend anymore, so restore reports failure. Freezing is
 * intentionally unsupported because it can bootloop OEM firmware.
 */
object SystemInstallerManager {

    private const val SYSTEM_UNINSTALLER_ACTIVITY = "com.android.packageinstaller.UninstallerActivity"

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
     * Checks if the system `UninstallerActivity` component inside any known system package
     * installer is currently disabled (e.g. left behind by the removed "Default uninstaller"
     * feature in older releases).
     */
    fun isSystemUninstallerComponentDisabled(context: Context): Boolean {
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
                val state = pm.getComponentEnabledSetting(ComponentName(pkg, SYSTEM_UNINSTALLER_ACTIVITY))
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
}
