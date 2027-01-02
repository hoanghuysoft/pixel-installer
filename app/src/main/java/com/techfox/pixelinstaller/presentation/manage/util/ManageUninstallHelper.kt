package com.techfox.pixelinstaller.presentation.manage.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import com.techfox.pixelinstaller.data.local.UninstallLogDao
import com.techfox.pixelinstaller.data.local.UninstallLogEntity
import com.techfox.pixelinstaller.domain.model.InstalledApp
import com.techfox.pixelinstaller.presentation.manage.SystemAppPrompt
import com.techfox.pixelinstaller.presentation.manage.UninstallNotifier
import com.techfox.pixelinstaller.telemetry.Telemetry
import com.techfox.pixelinstaller.telemetry.TelemetryEvents
import ru.solrudev.ackpine.session.Session
import ru.solrudev.ackpine.session.await
import ru.solrudev.ackpine.session.parameters.Confirmation
import ru.solrudev.ackpine.uninstaller.PackageUninstaller
import ru.solrudev.ackpine.uninstaller.createSession
import ru.solrudev.ackpine.uninstaller.parameters.UninstallerType
import timber.log.Timber

/**
 * Uninstall options for the standard system installer. The privileged
 * Shizuku/Root options (keep-data, all-users, silent system-app removal)
 * are gone with those backends; the fields remain only so existing
 * [UninstallOptions] construction sites keep compiling, and are ignored.
 */
data class UninstallOptions(
    val useShizuku: Boolean = false,
    val useRoot: Boolean = false,
    val keepData: Boolean = false,
    val allUsers: Boolean = false,
)

object ManageUninstallHelper {

    @Suppress("DEPRECATION")
    private val UNINSTALL_ACTIONS = arrayOf(Intent.ACTION_UNINSTALL_PACKAGE, Intent.ACTION_DELETE)

    fun isSelfDefaultUninstaller(context: Context): Boolean {
        val probeUri = "package:${context.packageName}.probe".toUri()
        val pm = context.packageManager
        val selfPkg = context.packageName
        return UNINSTALL_ACTIONS.any { action ->
            val probe = Intent(action).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                data = probeUri
            }
            val resolved = runCatching {
                pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrNull()
            resolved?.activityInfo?.packageName == selfPkg
        }
    }

    fun findFallbackUninstallerComponent(context: Context): ComponentName? {
        val probeUri = "package:${context.packageName}.probe".toUri()
        val pm = context.packageManager
        val selfPkg = context.packageName
        val candidates = mutableListOf<ComponentName>()
        for (action in UNINSTALL_ACTIONS) {
            val probe = Intent(action).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                data = probeUri
            }
            val list = runCatching {
                pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrDefault(emptyList())
            for (info in list) {
                val ai = info.activityInfo ?: continue
                if (ai.packageName == selfPkg || ai.packageName == "android" || !ai.enabled) continue
                val cn = ComponentName(ai.packageName, ai.name)
                if (cn !in candidates) candidates += cn
            }
        }
        return candidates.firstOrNull { it.packageName.contains("packageinstaller", ignoreCase = true) }
            ?: candidates.firstOrNull()
    }

    fun readUninstallOptions(context: Context): UninstallOptions = UninstallOptions()

    suspend fun uninstallSingle(
        context: Context,
        packageName: String,
        appName: String,
        packageUninstaller: PackageUninstaller,
        uninstallLogDao: UninstallLogDao,
        notifier: UninstallNotifier,
        onSuccess: () -> Unit,
    ): Boolean {
        val opts = readUninstallOptions(context)
        val notifId = notifier.notifySingleStart(appName)
        val ok = performUninstall(context, packageName, appName, opts, packageUninstaller, uninstallLogDao)
        if (ok) onSuccess()
        notifier.notifySingleResult(notifId, appName, success = ok)
        return ok
    }

    suspend fun runBatchUninstall(
        context: Context,
        packages: List<String>,
        apps: List<InstalledApp>,
        packageUninstaller: PackageUninstaller,
        uninstallLogDao: UninstallLogDao,
        notifier: UninstallNotifier,
        onAppRemoved: (String) -> Unit,
    ) {
        Telemetry.feature(TelemetryEvents.FEATURE_UNINSTALL)
        val opts = readUninstallOptions(context)
        val total = packages.size
        val notifId = notifier.notifyBatchStart(total)
        var successful = 0
        var failed = 0
        val lookup = apps.associateBy { it.packageName }
        packages.forEachIndexed { index, pkg ->
            val appName = lookup[pkg]?.appName ?: pkg
            notifier.notifyBatchProgress(notifId, completed = index, total = total, currentAppName = appName)
            val ok = performUninstall(context, pkg, appName, opts, packageUninstaller, uninstallLogDao)
            if (ok) {
                successful++
                onAppRemoved(pkg)
            } else {
                failed++
            }
        }
        notifier.notifyBatchDone(notifId, successful = successful, failed = failed)
    }

    /**
     * System-app prompts now only ever run the standard user-confirmed
     * uninstall flow: the system installer shows its own confirmation, and
     * system apps it cannot remove simply fail and are logged. The
     * privileged silent-removal method choice is gone.
     */
    suspend fun handleSystemAppPromptConfirmation(
        context: Context,
        prompt: SystemAppPrompt,
        packageUninstaller: PackageUninstaller,
        uninstallLogDao: UninstallLogDao,
        notifier: UninstallNotifier,
        apps: List<InstalledApp>,
        onAppRemoved: (String) -> Unit,
    ) {
        val opts = readUninstallOptions(context)
        when (prompt) {
            is SystemAppPrompt.Single -> {
                val notifId = notifier.notifySingleStart(prompt.appName)
                val ok = performUninstall(context, prompt.pkg, prompt.appName, opts, packageUninstaller, uninstallLogDao)
                if (ok) onAppRemoved(prompt.pkg)
                notifier.notifySingleResult(notifId, prompt.appName, success = ok)
            }
            is SystemAppPrompt.Batch -> {
                runBatchUninstall(
                    context,
                    prompt.userApps.map { it.first } + prompt.systemApps.map { it.first },
                    apps,
                    packageUninstaller,
                    uninstallLogDao,
                    notifier,
                    onAppRemoved,
                )
            }
            is SystemAppPrompt.PrivilegedRequired -> {
                // No privileged backend exists, so only the regular user apps
                // can be uninstalled; system apps are skipped.
                if (prompt.userAppsAvailable.isNotEmpty()) {
                    runBatchUninstall(
                        context, prompt.userAppsAvailable, apps, packageUninstaller, uninstallLogDao, notifier, onAppRemoved
                    )
                }
            }
        }
    }

    suspend fun performUninstall(
        context: Context,
        packageName: String,
        appName: String,
        opts: UninstallOptions,
        packageUninstaller: PackageUninstaller,
        uninstallLogDao: UninstallLogDao,
    ): Boolean {
        val useIntentBased = !opts.useShizuku && !opts.useRoot && isSelfDefaultUninstaller(context)
        return try {
            val session = packageUninstaller.createSession(packageName) {
                confirmation = Confirmation.IMMEDIATE
                if (useIntentBased) {
                    // When this app is the default uninstaller, PackageInstallerBasedUninstallActivity
                    // delegates to DialogUninstallActivity, which finishes without triggering
                    // PackageInstaller's status broadcast — causing an infinite loading overlay.
                    // INTENT_BASED relies on EXTRA_RETURN_RESULT instead and completes immediately.
                    uninstallerType = UninstallerType.INTENT_BASED
                }
            }
            when (val result = session.await()) {
                Session.State.Succeeded -> {
                    Timber.d("Uninstalled $packageName successfully")
                    saveLog(uninstallLogDao, packageName, appName, success = true, errorMessage = null)
                    true
                }
                is Session.State.Failed -> {
                    val reason = result.failure.message?.takeIf { it.isNotBlank() }
                        ?: "Uninstall failed (no reason reported)"
                    Timber.w("Ackpine uninstall failed for $packageName: $reason")
                    saveLog(uninstallLogDao, packageName, appName, success = false, errorMessage = reason)
                    false
                }
            }
        } catch (e: Exception) {
            Timber.w(e, "Ackpine session error for $packageName")
            saveLog(uninstallLogDao, packageName, appName, success = false, errorMessage = e.message ?: "Exception")
            false
        }
    }

    fun partitionByKind(
        packages: List<String>,
        apps: List<InstalledApp>,
    ): Pair<List<Pair<String, String>>, List<Pair<String, String>>> {
        val lookup = apps.associateBy { it.packageName }
        val system = mutableListOf<Pair<String, String>>()
        val user = mutableListOf<Pair<String, String>>()
        for (pkg in packages) {
            val app = lookup[pkg]
            val entry = pkg to (app?.appName ?: pkg)
            if (app?.isSystemApp == true) system += entry else user += entry
        }
        return system to user
    }

    private suspend fun saveLog(
        dao: UninstallLogDao,
        packageName: String,
        appName: String,
        success: Boolean,
        errorMessage: String?,
    ) {
        try {
            dao.insert(
                UninstallLogEntity(
                    packageName = packageName,
                    appName = appName,
                    success = success,
                    errorMessage = errorMessage,
                )
            )
            if (success) {
                runCatching {
                    val appContext = org.koin.java.KoinJavaComponent.get<Context>(Context::class.java)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to persist uninstall log")
        }
    }
}
