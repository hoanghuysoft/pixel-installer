package com.techfox.pixelinstaller.updater.domain.seed

import android.content.Context
import android.content.pm.PackageManager
import com.techfox.pixelinstaller.updater.domain.model.TrackedApp
import com.techfox.pixelinstaller.updater.domain.model.UpdateSourceType

/**
 * Seeds the default tracked app (Pixel Installer itself) on first launch
 * so users get a self-update mechanism out of the box.
 */
object DefaultAppSeeder {

    // Fork: self-update tracks our own repo, not upstream's.
    private const val DEFAULT_SOURCE_URL = "https://github.com/hoanghuysoft/pixel-installer"
    const val SELF_PACKAGE_NAME = "com.techfox.pixelinstaller"
    private const val DEFAULT_APP_NAME = "Pixel Installer"

    fun isSelfRepo(url: String): Boolean =
        url.contains("hoanghuysoft/pixel-installer", ignoreCase = true)

    /**
     * True for the built-in Pixel Installer self-update entry: our own
     * package tracking our own repo. Only this entry is non-deletable.
     */
    fun isSelfUpdateApp(app: TrackedApp): Boolean =
        app.packageName == SELF_PACKAGE_NAME && isSelfRepo(app.sourceUrl)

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
