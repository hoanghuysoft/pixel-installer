package com.techfox.pixelinstaller.presentation.install.util

import android.app.Application
import android.net.Uri
import android.widget.Toast
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.domain.keystore.ApkResigner
import com.techfox.pixelinstaller.domain.keystore.KeystoreRepository
import com.techfox.pixelinstaller.domain.keystore.ResignedApkResult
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
        resignKeystoreId: String? = null,
        keystoreRepository: KeystoreRepository? = null,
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
        val deleteAfterInstall =
            (profile?.deleteApkAfterInstall ?: InstallSessionManager.readDeleteApkPref(application)) && !keepApk
        val resolvedFilePath = originalUri?.let {
            com.techfox.pixelinstaller.core.util.SourceFileDeleter.resolveFilePathFromUri(application, it)
        } ?: originalUri?.path
        val controller = resolveActiveController(currentProfileId)
        // Only the default system installer remains; a stored profile preference
        // for a removed backend is ignored.
        val backendName = "Default"
        if (profile?.preferredBackend != null && profile.preferredBackend != "Default") {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    application,
                    application.getString(R.string.install_engine_fallback_toast, profile.preferredBackend),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
        val opType = when {
            apkInfo?.installedVersionCode == null || apkInfo.installedVersionCode == 0L -> "INSTALL"
            apkInfo.versionCode < apkInfo.installedVersionCode -> "DOWNGRADE"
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
            allowDowngrade = false,
            targetUserId = profile?.targetUserId ?: prefs?.get(PreferencesKeys.INSTALL_USER_ID),
            abiOverride = AbiOverrideUtil.sanitize(abiOverride),
            installerMode = backendName,
            operationType = opType,
            fileSizeBytes = apkInfo?.fileSizeBytes ?: 0L,
            filePath = resolvedFilePath,
            sha256 = apkInfo?.sha256.orEmpty(),
        )
        val hasZipObbs = obbEntries.isNotEmpty() && originalUri != null
        val hasAttachedObbs = attachedObbs.isNotEmpty()
        val pkg = apkInfo?.packageName
        val appName = apkInfo?.appName?.ifBlank { pkg.orEmpty() } ?: pkg.orEmpty()
        val onSuccess: (suspend () -> Unit)? = if (apkInfo != null && (hasZipObbs || hasAttachedObbs)) {
            val callback: suspend () -> Unit = {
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
            var resignedResult: ResignedApkResult? = null
            if (!resignKeystoreId.isNullOrBlank() && keystoreRepository != null) {
                val entry = keystoreRepository.getById(resignKeystoreId)
                if (entry == null) {
                    val msg = application.getString(R.string.dialog_resign_failed_prefix, "Keystore not found")
                    withContext(Dispatchers.Main) {
                        Toast.makeText(application, msg, Toast.LENGTH_LONG).show()
                    }
                    if (onFailed != null) onFailed(msg) else onAbort?.invoke()
                    return
                }
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        application,
                        application.getString(R.string.dialog_resign_signing_toast, entry.name),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                resignedResult = try {
                    ApkResigner.resignUris(
                        context = application,
                        inputUris = uris,
                        keystoreRepository = keystoreRepository,
                        entry = entry,
                        minSdkVersion = apkInfo?.minSdkVersion ?: 24,
                    )
                } catch (t: Throwable) {
                    val causeMsg = generateSequence(t.cause) { it.cause }
                        .mapNotNull { it.message?.takeIf(String::isNotBlank) }
                        .lastOrNull()
                    val detail = listOfNotNull(
                        t.message?.takeIf(String::isNotBlank) ?: t.javaClass.simpleName,
                        causeMsg?.takeIf { it != t.message },
                    ).joinToString(" — ")
                    val msg = application.getString(R.string.dialog_resign_failed_prefix, detail)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(application, msg, Toast.LENGTH_LONG).show()
                    }
                    if (onFailed != null) onFailed(msg) else onAbort?.invoke()
                    return
                }
            }
            val effectiveUris = resignedResult?.signedUris ?: uris
            val effectiveSessionData = if (resignedResult != null) {
                sessionData.copy(uris = effectiveUris)
            } else {
                sessionData
            }
            if (controller is com.techfox.pixelinstaller.presentation.install.controller.DefaultInstallController &&
                com.techfox.pixelinstaller.presentation.setting.security.util.SystemInstallerManager.isSystemPackageInstallerDisabled(application)
            ) {
                val warning = application.getString(R.string.system_installer_frozen_warning)
                withContext(Dispatchers.Main) {
                    Toast.makeText(application, warning, Toast.LENGTH_LONG).show()
                }
                if (onFailed != null) {
                    onFailed(warning)
                } else {
                    onAbort?.invoke()
                }
                return
            }
            InstallSessionManager.writeProfileFlags(application, profile)
            onStarted?.invoke()
            controller.install(
                uris = effectiveUris,
                sessionData = effectiveSessionData,
                scope = appScope,
                context = application,
                originalUri = originalUri,
                deleteAfterInstall = deleteAfterInstall,
                allowDowngrade = apkInfo?.let { isDowngrade(it) } ?: false,
                resignedCacheDir = resignedResult?.cacheDir,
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
        val prefs = try { application.dataStore.data.first() } catch (_: Exception) { null }
        val profile = ProfileManager.parseProfiles(prefs?.get(PreferencesKeys.INSTALLER_PROFILES)).find { it.id == currentProfileId }
        val deleteAfterInstall =
            profile?.deleteApkAfterInstall ?: InstallSessionManager.readDeleteApkPref(application)
        InstallSessionManager.writeProfileFlags(application, profile)
        val controller = resolveActiveController(currentProfileId)
        val backendName = "Default"

        for ((uri, fileName, apkInfo, splitUris) in picked) {
            val iconPath = InstallSessionManager.cacheIcon(application, apkInfo)
            val opType = when {
                apkInfo.installedVersionCode == null || apkInfo.installedVersionCode == 0L -> "INSTALL"
                apkInfo.versionCode < apkInfo.installedVersionCode -> "DOWNGRADE"
                else -> "UPDATE"
            }
            val sessionData = SessionData(
                id = UUID.randomUUID(),
                name = fileName,
                appName = apkInfo.appName,
                packageName = apkInfo.packageName,
                versionName = apkInfo.versionName,
                oldVersionName = apkInfo.installedVersionName,
                iconPath = iconPath,
                uris = splitUris,
                originalUri = uri,
                deleteAfterInstall = deleteAfterInstall,
                allowDowngrade = isDowngrade(apkInfo),
                installerMode = backendName,
                operationType = opType,
                fileSizeBytes = apkInfo.fileSizeBytes,
                filePath = com.techfox.pixelinstaller.core.util.SourceFileDeleter.resolveFilePathFromUri(application, uri) ?: uri.path,
                sha256 = apkInfo.sha256,
            )
            val batchOnSuccess: (suspend () -> Unit)? = null

            val pkgName = apkInfo.packageName
            val appLabel = apkInfo.appName.ifBlank { fileName }
            controller.install(
                uris = splitUris,
                sessionData = sessionData,
                scope = scope,
                context = application,
                originalUri = uri,
                deleteAfterInstall = deleteAfterInstall,
                allowDowngrade = isDowngrade(apkInfo),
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
