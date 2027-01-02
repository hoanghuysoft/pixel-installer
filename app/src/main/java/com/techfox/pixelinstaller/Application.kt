package com.techfox.pixelinstaller

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.SingletonImageLoader
import org.lsposed.hiddenapibypass.HiddenApiBypass
import com.techfox.pixelinstaller.di.appModule
import com.techfox.pixelinstaller.di.flavorModule
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.network.VirusDetecHttpHelper
import com.techfox.pixelinstaller.core.network.VirusTotalKeyManager
import com.techfox.pixelinstaller.remoteconfig.createVtRemoteConfigSource
import com.techfox.pixelinstaller.review.AppReview
import com.techfox.pixelinstaller.review.ReviewGate
import com.techfox.pixelinstaller.review.createReviewPrompter
import com.techfox.pixelinstaller.telemetry.Telemetry
import com.techfox.pixelinstaller.telemetry.createTelemetrySink
import com.techfox.pixelinstaller.core.ui.ApkFileIconFetcher
import com.techfox.pixelinstaller.util.AppIconFetcher
import com.techfox.pixelinstaller.util.CrashHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext.startKoin
import android.util.Log
import timber.log.Timber

/**
 * Forwards WARN and above to logcat in release builds.
 *
 * Deliberately not everything: `Timber.d` carries URIs and file names that are fine on a
 * developer's machine but end up in a diagnostics report the user may paste into a public issue.
 * Warnings and errors are what makes a report actionable, and they are written to be safe to
 * share.
 */
private class ReleaseTree : Timber.Tree() {
    override fun isLoggable(tag: String?, priority: Int): Boolean = priority >= Log.WARN

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        val resolvedTag = tag ?: "PixelInstaller"
        if (t != null) Log.println(priority, resolvedTag, "$message\n${Log.getStackTraceString(t)}")
        else Log.println(priority, resolvedTag, message)
    }
}

/**
 * Feeds the same warnings and errors [ReleaseTree] writes to logcat into the crash reporter,
 * so a report arrives with the run-up to the failure attached rather than a bare stack trace.
 *
 * A no-op on `opensource`, where [Telemetry] has no sink. The WARN floor is the same one
 * [ReleaseTree] uses and for the same reason: debug-level lines carry URIs and file names.
 */
private class TelemetryTree : Timber.Tree() {
    override fun isLoggable(tag: String?, priority: Int): Boolean = priority >= Log.WARN

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        Telemetry.breadcrumb("${tag ?: "PixelInstaller"}: $message")
        // Timber.e(throwable) is how this codebase reports a failure it recovered from. Those
        // are exactly the non-fatals worth seeing; warnings stay breadcrumbs so a device that
        // warns in a loop can't drown out the crash reports.
        if (priority >= Log.ERROR && t != null) Telemetry.recordException(t)
    }
}

class App : Application(), SingletonImageLoader.Factory {

    init {
        // Exempt hidden API restrictions for the entire process so reflection and hidden AIDL stubs
        // (like IPackageInstaller$Stub, IPackageManager$Stub used by Shizuku and Ackpine) work across all Android versions.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                HiddenApiBypass.addHiddenApiExemptions("")
            } catch (t: Throwable) {
                // Ignore if platform denies exemption
            }
        }
    }

    private val billingManager: com.techfox.pixelinstaller.core.billing.BillingManager by inject()

    override fun onCreate() {
        super.onCreate()
        VirusDetecHttpHelper.defaultAppFlavor = BuildConfig.FLAVOR
        // Before CrashHandler.install: that one chains to whatever handler is already default,
        // which on `play` is Crashlytics'. Binding the sink first also means a crash during the
        // rest of onCreate is still reported.
        Telemetry.install(createTelemetrySink(this))
        AppReview.install(createReviewPrompter(this))
        VirusTotalKeyManager.install(createVtRemoteConfigSource(BuildConfig.DEBUG))
        CrashHandler.install(this)
        registerActivityLifecycleCallbacks(com.techfox.pixelinstaller.presentation.setting.security.util.AppLockManager)
        // Release builds used to plant nothing, so Settings -> Diagnostics collected a logcat
        // dump containing not one line from this app. Issues #92 and #100 both arrived with a
        // full report attached and no clue in it. Release now keeps warnings and errors — the
        // lines that explain a failure — while debug keeps everything.
        Timber.plant(if (BuildConfig.DEBUG) Timber.DebugTree() else ReleaseTree())
        if (Telemetry.isCollecting) Timber.plant(TelemetryTree())
        startKoin{
            androidLogger()
            androidContext(this@App)
            modules(appModule, flavorModule)
        }
        billingManager.startConnection()
        // Runs once per process on a background dispatcher; never blocks app start.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            applyTelemetryPreference()
            // Stamps the install date on first run — the review gate refuses to ask
            // anyone who has had the app for less than a few days.
            ReviewGate.rememberFirstLaunch(this@App)
            com.techfox.pixelinstaller.domain.scanner.DexTrackerScanner.getOrLoadRules(this@App)
            com.techfox.pixelinstaller.domain.keystore.ApkResigner.pruneStaleResignedCache(this@App)
            com.techfox.pixelinstaller.domain.pro.ProTrialManager.checkAndGrantNewUserTrial(this@App)
            com.techfox.pixelinstaller.core.network.sync.CloudSyncSessionRefresher.refreshIfSignedIn(this@App)
            runCatching {
                com.techfox.pixelinstaller.updater.worker.PeriodicUpdateCheckWorker.syncScheduleFromPreferences(this@App)
            }.onFailure { Timber.w(it, "Failed to sync periodic update check schedule") }
        }
    }

    /**
     * Hands the user's choice to the reporting sink at every start.
     *
     * Firebase remembers the flag on its own, so this is not what makes the setting stick — it
     * is what makes the *preference* authoritative, including after a restore onto a new device
     * where the preference travelled but Firebase's own state did not. Absent means on.
     *
     * Runs first in the same coroutine deliberately: nothing here reports before the
     * user's telemetry preference is applied.
     */
    private suspend fun applyTelemetryPreference() {
        if (!Telemetry.isCollecting) return
        val prefs = runCatching { dataStore.data.first() }
            .onFailure { Timber.w(it, "Could not read preferences; leaving analytics on") }
            .getOrNull()
        val enabled = prefs?.get(SharedPrefsKeys.ANALYTICS_ENABLED) ?: true
        Telemetry.setCollectionEnabled(enabled)
        if (enabled && prefs != null) {
            val pinActive = (prefs[com.techfox.pixelinstaller.presentation.setting.PreferencesKeys.PIN_LOCK_ENABLED] == true) &&
                !prefs[com.techfox.pixelinstaller.presentation.setting.PreferencesKeys.PIN_LOCK_HASH].isNullOrBlank() &&
                !prefs[com.techfox.pixelinstaller.presentation.setting.PreferencesKeys.PIN_LOCK_SALT].isNullOrBlank()
            val bioActive = prefs[com.techfox.pixelinstaller.presentation.setting.PreferencesKeys.BIOMETRIC_LOCK_INSTALL] == true ||
                prefs[com.techfox.pixelinstaller.presentation.setting.PreferencesKeys.BIOMETRIC_LOCK_UNINSTALL] == true
            com.techfox.pixelinstaller.core.telemetry.AnalyticsHelper.updateSecurityLockEnabled(pinActive || bioActive)
        }
    }

    override fun newImageLoader(context: android.content.Context): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(com.techfox.pixelinstaller.util.AppIconKeyer())
                add(AppIconFetcher.Factory(context))
                add(ApkFileIconFetcher.Factory(context))
            }
            .build()
    }
}