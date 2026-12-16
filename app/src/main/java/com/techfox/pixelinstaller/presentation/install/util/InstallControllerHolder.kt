package com.techfox.pixelinstaller.presentation.install.util

import android.app.Application
import com.techfox.pixelinstaller.data.local.InstallHistoryDao
import com.techfox.pixelinstaller.domain.repository.SessionDataRepository
import com.techfox.pixelinstaller.presentation.install.controller.BaseInstallController
import com.techfox.pixelinstaller.presentation.install.controller.DefaultInstallController
import ru.solrudev.ackpine.installer.PackageInstaller
import ru.solrudev.ackpine.uninstaller.PackageUninstaller

/**
 * Holds the single install controller Pixel Installer ships:
 * [DefaultInstallController] (standard system installer via Ackpine).
 */
internal class InstallControllerHolder(
    private val application: Application,
    packageInstaller: PackageInstaller,
    sessionDataRepository: SessionDataRepository,
    historyDao: InstallHistoryDao,
    private val packageUninstaller: PackageUninstaller,
) {
    val defaultController = DefaultInstallController(
        application, packageInstaller, sessionDataRepository, historyDao,
    )

    suspend fun activeController(profileId: String? = null): BaseInstallController =
        InstallSessionManager.activeController(
            context = application,
            defaultController = defaultController,
        )

    suspend fun uninstallConflictingApp(packageName: String, profileId: String?): Boolean =
        InstallSessionManager.uninstallConflictingApp(
            context = application,
            packageName = packageName,
            profileId = profileId,
            defaultController = defaultController,
            packageUninstaller = packageUninstaller,
        )
}
