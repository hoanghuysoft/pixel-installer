package com.techfox.pixelinstaller.updater.domain.seed

import android.content.Context
import android.content.pm.PackageManager
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.updater.domain.model.TrackedApp
import com.techfox.pixelinstaller.updater.domain.model.UpdateSourceType
import kotlinx.coroutines.flow.firstOrNull

/**
 * Seeds the default tracked app (Pixel Installer itself) on first launch
 * so users get a self-update mechanism out of the box.
 */
object DefaultAppSeeder {

    private val SEEDED_KEY = booleanPreferencesKey("default_apps_seeded")

    // Fork: self-update tracks our own repo, not upstream's.
    private const val DEFAULT_SOURCE_URL = "https://github.com/hoanghuysoft/pixel-installer"
    const val SELF_PACKAGE_NAME = "com.techfox.pixelinstaller"
    private const val DEFAULT_APP_NAME = "Pixel Installer"

    fun isSelfRepo(url: String): Boolean =
        url.contains("hoanghuysoft/pixel-installer", ignoreCase = true)

    /**
     * Returns the release asset regex matching the current form factor so TV/Wear builds
     * ignore releases that only ship phone APKs (issue #253).
     */
    fun defaultAssetRegex(context: Context): String {
        val pm = context.packageManager
        return when {
            pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) -> "^tv-.*\\.apk$"
            pm.hasSystemFeature(PackageManager.FEATURE_WATCH) -> "^wearos-.*\\.apk$"
            else -> "^app-.*\\.apk$"
        }
    }

    /**
     * Returns true if seeding has already been performed.
     */
    suspend fun isSeeded(context: Context): Boolean {
        val prefs = context.dataStore.data.firstOrNull() ?: return false
        return prefs[SEEDED_KEY] == true
    }

    /**
     * Marks seeding as complete.
     */
    suspend fun markSeeded(context: Context) {
        context.dataStore.edit { it[SEEDED_KEY] = true }
    }

    /**
     * Returns the default seed app entry for Pixel Installer.
     */
    fun defaultSeedApp(context: Context? = null): TrackedApp {
        return TrackedApp(
            packageName = SELF_PACKAGE_NAME,
            appName = DEFAULT_APP_NAME,
            sourceType = UpdateSourceType.GITHUB,
            sourceUrl = DEFAULT_SOURCE_URL,
            currentVersionName = "Not Installed",
            currentVersionCode = 0L,
            customRegexFilter = context?.let { defaultAssetRegex(it) },
        )
    }
}
