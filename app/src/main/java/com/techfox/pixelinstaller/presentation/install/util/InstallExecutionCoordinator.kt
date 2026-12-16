package com.techfox.pixelinstaller.presentation.install.util

import android.app.Application
import android.net.Uri
import android.widget.Toast
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.domain.manager.ProfileManager
import com.techfox.pixelinstaller.domain.model.ApkInfo
import com.techfox.pixelinstaller.domain.model.SessionData
import com.techfox.pixelinstaller.presentation.install.AttachedObb
import com.techfox.pixelinstaller.presentation.install.BatchApkEntry
import com.techfox.pixelinstaller.presentation.install.DialogTarget
import com.techfox.pixelinstaller.presentation.install.ObbEntry
import com.techfox.pixelinstaller.presentation.install.controller.BaseInstallController
import com.techfox.pixelinstaller.presentation.install.dialog.isDowngrade
import com.techfox.pixelinstaller.presentation.setting.PreferencesKeys
import com.techfox.pixelinstaller.telemetry.Telemetry
import com.techfox.pixelinstaller.telemetry.TelemetryEvents
import com.techfox.pixelinstaller.util.extension.getDisplayName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.UUID

object InstallExecutionCoordinator {

    suspend fun executeSingleInstall(
        application: Application,
        scope: CoroutineScope,
        appScope: CoroutineScope,
        trackDialogTarget: Boolean,
        keepApk: Boolean = false,
        apkInfo: ApkInfo?,
        fileName: String,
        originalUri: Uri?,
        uris: List<Uri>,
        obbEntries: List<ObbEntry>,
        attachedObbs: List<AttachedObb>,
        currentProfileId: String?,
        abiOverride: String? = null,
        resolveActiveController: suspend (String?) -> BaseInstallController,
        onDialogTargetCreated: (DialogTarget) -> Unit,
        onCopyObbs: suspend (Uri?, List<ObbEntry>, List<AttachedObb>, String, String) -> Unit,
        onSessionTracked: ((UUID, String, String, String?) -> Unit)? = null,
        onStarted: (() -> Unit)? = null,
        onAbort: (() -> Unit)? = null,
        onFailed: ((String) -> Unit)? = null,
    ) {
        val prefs = try { application.dataStore.data.first() } catch (_: Exception) { null }
        val profiles = ProfileManager.parseProfiles(prefs?.get(PreferencesKeys.INSTALLER_PROFILES))
        val profile = profiles.find { it.id == currentProfileId }
        val iconPath = InstallSessionManager.cacheIcon(application, apkInfo)
        val deleteAfterInstall = InstallSessionManager.readDeleteApkPref(application) && !keepApk
        val controller = resolveActiveController(currentProfileId)
        // Only the default system installer remains; a stored profile preference
        // for a removed backend is ignored.
        val backendName = "Default"
        if (profile?.preferredBackend != null && profile.preferredBackend != "Default") {
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(
                    application,
                    application.getString(R.string.install_engine_fallback_toast, profile.preferredBackend),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
        val opType = when {
            apkInfo?.installedVersionCode == null || apkInfo.installedVersionCode == 0L -> "INSTALL"
            apkInfo.versionCode < (apkInfo.installedVersionCode ?: 0L) -> "DOWNGRADE"
            else -> "UPDATE"
        }
        val sessionData = SessionData(
            id = UUID.randomUUID(),
            name = fileName,
            appName = apkInfo?.appName ?: "",
            packageName = apkInfo?.packageName ?: "",
            versionName = apkInfo?.versionName ?: "",
            oldVersionName = apkInfo?.installedVersionName,
            iconPath = iconPath,
            uris = uris,
            originalUri = originalUri,
            deleteAfterInstall = deleteAfterInstall,
            allowDowngrade = apkInfo?.let { it.installedVersionCode != null && it.versionCode < (it.installedVersionCode ?: 0L) } ?: false,
            targetUserId = profile?.targetUserId ?: prefs?.get(PreferencesKeys.INSTALL_USER_ID),
            abiOverride = AbiOverrideUtil.sanitize(abiOverride),
            installerMode = backendName,
            operationType = opType,
            fileSizeBytes = apkInfo?.fileSizeBytes ?: 0L,
            filePath = originalUri?.path,
            sha256 = apkInfo?.sha256.orEmpty(),
        )
        val hasZipObbs = obbEntries.isNotEmpty() && originalUri != null
        val hasAttachedObbs = attachedObbs.isNotEmpty()
        val pkg = apkInfo?.packageName
        val appName = apkInfo?.appName?.ifBlank { pkg.orEmpty() } ?: pkg.orEmpty()
        val onSuccess: (suspend () -> Unit)? = if (apkInfo != null && (hasZipObbs || hasAttachedObbs)) {
            val callback: suspend () -> Unit = {
                com.techfox.pixelinstaller.domain.stats.UserStatsTracker.recordObbInstall(application)
                com.techfox.pixelinstaller.review.ReviewGate.markComplexInstall(application)
                onCopyObbs(originalUri, obbEntries, attachedObbs, pkg.orEmpty(), appName)
            }
            callback
        } else {
            null
        }

        val pkgForTarget = apkInfo?.packageName.orEmpty()
        val nameForTarget = apkInfo?.appName.orEmpty().ifBlank { fileName }
        val targetedUserId = profile?.targetUserId ?: prefs?.get(PreferencesKeys.INSTALL_USER_ID)
        if (targetedUserId != null) {
            // Installing into a specific user/profile needs a privileged backend,
            // and all of them were removed. Fail with the same message as before
            // instead of silently installing into the current user.
            val errorRes = if (com.techfox.pixelinstaller.presentation.install.isKnoxOrSecureFolder(targetedUserId)) {
                R.string.install_targeted_knox_requires_root
            } else {
                R.string.install_targeted_no_backend
            }
            withContext(Dispatchers.Main) {
                Toast.makeText(application, application.getString(errorRes), Toast.LENGTH_LONG).show()
            }
            if (onFailed != null) {
                onFailed(application.getString(errorRes))
            } else {
                onAbort?.invoke()
            }
            return
        } else {
            InstallSessionManager.writeProfileFlags(application, profile)
            onStarted?.invoke()
            controller.install(
                uris = uris,
                sessionData = sessionData,
                scope = appScope,
                context = application,
                originalUri = originalUri,
                deleteAfterInstall = deleteAfterInstall,
                allowDowngrade = apkInfo?.let { isDowngrade(it) } ?: false,
                onSuccess = onSuccess,
                onSessionCreated = { realId ->
                    if (trackDialogTarget) {
                        onDialogTargetCreated(
                            DialogTarget(
                                sessionId = realId,
                                packageName = pkgForTarget,
                                appName = nameForTarget,
                                iconPath = iconPath,
                                apkUri = originalUri,
                                deleteAfterInstall = deleteAfterInstall,
                            )
                        )
                    }
                    onSessionTracked?.invoke(realId, pkgForTarget, nameForTarget, iconPath)
                },
            )
        }
    }

    suspend fun executeBatchInstall(
        application: Application,
        scope: CoroutineScope,
        picked: List<BatchApkEntry>,
        currentProfileId: String?,
        resolveActiveController: suspend (String?) -> BaseInstallController,
        onSessionTracked: ((UUID, String, String, String?) -> Unit)? = null,
    ) {
        if (picked.isEmpty()) return
        Telemetry.feature(TelemetryEvents.FEATURE_BATCH_INSTALL)
        val deleteAfterInstall = InstallSessionManager.readDeleteApkPref(application)
        val prefs = try { application.dataStore.data.first() } catch (_: Exception) { null }
        val profile = ProfileManager.parseProfiles(prefs?.get(PreferencesKeys.INSTALLER_PROFILES)).find { it.id == currentProfileId }
        InstallSessionManager.writeProfileFlags(application, profile)
        val controller = resolveActiveController(currentProfileId)
        val backendName = "Default"

        for (entry in picked) {
            val iconPath = InstallSessionManager.cacheIcon(application, entry.apkInfo)
            val opType = when {
                entry.apkInfo.installedVersionCode == null || entry.apkInfo.installedVersionCode == 0L -> "INSTALL"
                entry.apkInfo.versionCode < (entry.apkInfo.installedVersionCode ?: 0L) -> "DOWNGRADE"
                else -> "UPDATE"
            }
            val sessionData = SessionData(
                id = UUID.randomUUID(),
                name = entry.fileName,
                appName = entry.apkInfo.appName,
                packageName = entry.apkInfo.packageName,
                versionName = entry.apkInfo.versionName,
                oldVersionName = entry.apkInfo.installedVersionName,
                iconPath = iconPath,
                uris = entry.splitUris,
                originalUri = entry.uri,
                deleteAfterInstall = deleteAfterInstall,
                allowDowngrade = isDowngrade(entry.apkInfo),
                installerMode = backendName,
                operationType = opType,
                fileSizeBytes = entry.apkInfo.fileSizeBytes,
                filePath = entry.uri.path,
                sha256 = entry.apkInfo.sha256,
            )
            val batchOnSuccess: (suspend () -> Unit)? = null

            val pkgName = entry.apkInfo.packageName
            val appLabel = entry.apkInfo.appName.ifBlank { entry.fileName }
            controller.install(
                uris = entry.splitUris,
                sessionData = sessionData,
                scope = scope,
                context = application,
                originalUri = entry.uri,
                deleteAfterInstall = deleteAfterInstall,
                allowDowngrade = isDowngrade(entry.apkInfo),
                onSuccess = batchOnSuccess,
                onSessionCreated = { id ->
                    onSessionTracked?.invoke(id, pkgName, appLabel, iconPath)
                },
            )
        }
    }

    suspend fun executeSkipSingle(
        application: Application,
        scope: CoroutineScope,
        uri: Uri,
        fileName: String,
        sessionId: UUID,
        resolveActiveController: suspend () -> BaseInstallController,
        onSuccess: () -> Unit,
    ) {
        val deleteAfterInstall = InstallSessionManager.readDeleteApkPref(application)
        val controller = resolveActiveController()
        val sessionData = SessionData(
            id = sessionId,
            name = fileName,
            appName = fileName,
        )
        controller.install(
            uris = listOf(uri),
            sessionData = sessionData,
            scope = scope,
            context = application,
            originalUri = uri,
            deleteAfterInstall = deleteAfterInstall,
            onSuccess = onSuccess,
        )
    }

    suspend fun executeSkipBatch(
        application: Application,
        scope: CoroutineScope,
        uris: List<Uri>,
        resolveActiveController: suspend () -> BaseInstallController,
    ) {
        val deleteAfterInstall = InstallSessionManager.readDeleteApkPref(application)
        val controller = resolveActiveController()
        for (uri in uris) {
            val fileName = application.contentResolver.getDisplayName(uri)
            val sessionData = SessionData(
                id = UUID.randomUUID(),
                name = fileName,
                appName = fileName,
            )
            controller.install(
                uris = listOf(uri),
                sessionData = sessionData,
                scope = scope,
                context = application,
                originalUri = uri,
                deleteAfterInstall = deleteAfterInstall,
                onSuccess = null,
            )
        }
    }

}
