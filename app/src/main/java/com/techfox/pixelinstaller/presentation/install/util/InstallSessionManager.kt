package com.techfox.pixelinstaller.presentation.install.util

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.domain.model.ApkInfo
import com.techfox.pixelinstaller.domain.model.InstallerProfile
import com.techfox.pixelinstaller.presentation.install.controller.BaseInstallController
import com.techfox.pixelinstaller.presentation.install.controller.DefaultInstallController
import com.techfox.pixelinstaller.presentation.setting.PreferencesKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ru.solrudev.ackpine.uninstaller.PackageUninstaller
import java.io.File

/**
 * Pixel Installer ships exactly one install backend: the standard system
 * installer via Ackpine ([DefaultInstallController]). The Shizuku / Dhizuku /
 * Root / Custom / MicroG backends were removed, so there is no backend
 * selection, no priority list and no privileged fallback anymore.
 */
object InstallSessionManager {

    suspend fun activeController(
        context: Context,
        defaultController: DefaultInstallController,
    ): BaseInstallController = defaultController

    /**
     * The DEFAULT backend always needs the `REQUEST_INSTALL_PACKAGES`
     * permission on Android 8.0+ (the system installer UI is the one that
     * shows the install confirmation).
     */
    fun requiresInstallPermission(
        context: Context,
    ): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
    }

    /**
     * Silent uninstall of a conflicting app is not possible with the system
     * installer (it always asks the user). Callers fall back to the normal
     * user-confirmed uninstall flow.
     */
    suspend fun uninstallConflictingApp(
        context: Context,
        packageName: String,
        profileId: String?,
        defaultController: DefaultInstallController,
        packageUninstaller: PackageUninstaller,
    ): Boolean {
        if (packageName.isBlank()) return false
        return false
    }

    suspend fun writeProfileFlags(context: Context, profile: InstallerProfile?) {
        profile ?: return
        context.dataStore.edit { p ->
            profile.targetUserId?.let {
                p[PreferencesKeys.INSTALL_USER_ID] = it
            }
            profile.deleteApkAfterInstall?.let {
                p[PreferencesKeys.DELETE_APK_AFTER_INSTALL] = it
            }
            profile.autoOpenAfterInstall?.let {
                p[PreferencesKeys.AUTO_OPEN_AFTER_INSTALL] = it
            }
        }
    }

    suspend fun readDeleteApkPref(context: Context): Boolean {
        return try {
            val prefs = context.dataStore.data.first()
            prefs[booleanPreferencesKey("delete_apk_after_install")] ?: false
        } catch (_: Exception) {
            false
        }
    }

    fun lookupInstalledVersion(context: Context, packageName: String): Pair<String, Long>? {
        if (packageName.isBlank()) return null
        return try {
            val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            val name = pi.versionName.orEmpty()
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pi.longVersionCode
            } else {
                @Suppress("DEPRECATION") pi.versionCode.toLong()
            }
            name to code
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    fun lookupInstalledPermissions(context: Context, packageName: String): List<String> {
        if (packageName.isBlank()) return emptyList()
        return try {
            val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
            pi.requestedPermissions?.toList() ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun cacheIcon(context: Context, apkInfo: ApkInfo?): String? {
        val drawable = apkInfo?.icon ?: return null
        return withContext(Dispatchers.IO) {
            try {
                val bitmap = (drawable as? BitmapDrawable)?.bitmap
                    ?: createBitmap(192, 192).also { bmp ->
                        val canvas = android.graphics.Canvas(bmp)
                        drawable.setBounds(0, 0, 192, 192)
                        drawable.draw(canvas)
                    }
                val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
                context.cacheDir.listFiles { f ->
                    f.name.startsWith("session_icon_") && f.name.endsWith(".png") && f.lastModified() < cutoff
                }?.forEach { old -> runCatching { old.delete() } }
                val file = File(context.cacheDir, "session_icon_${System.currentTimeMillis()}.png")
                file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) }
                file.absolutePath
            } catch (_: Exception) {
                null
            }
        }
    }
}
