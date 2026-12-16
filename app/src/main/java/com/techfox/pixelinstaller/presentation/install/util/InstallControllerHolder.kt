package com.techfox.pixelinstaller.presentation.install.util

import android.app.Application
import com.techfox.pixelinstaller.data.local.InstallHistoryDao
import com.techfox.pixelinstaller.domain.repository.SessionDataRepository
import com.techfox.pixelinstaller.presentation.install.controller.BaseInstallController
import com.techfox.pixelinstaller.presentation.install.controller.CustomInstallController
import com.techfox.pixelinstaller.presentation.install.controller.DefaultInstallController
import com.techfox.pixelinstaller.presentation.install.controller.DhizukuInstallController
import com.techfox.pixelinstaller.presentation.install.controller.InstallerBackendFactory
import com.techfox.pixelinstaller.presentation.install.controller.ManualInstallController
import com.techfox.pixelinstaller.presentation.install.controller.MicroGInstallController
import com.techfox.pixelinstaller.presentation.install.controller.ShizukuInstallController
import com.techfox.pixelinstaller.util.DhizukuCompat
import ru.solrudev.ackpine.installer.PackageInstaller
import ru.solrudev.ackpine.uninstaller.PackageUninstaller

internal class InstallControllerHolder(
    private val application: Application,
    packageInstaller: PackageInstaller,
    sessionDataRepository: SessionDataRepository,
    historyDao: InstallHistoryDao,
    val backendFactory: InstallerBackendFactory,
    private val packageUninstaller: PackageUninstaller,
) {
    val defaultController = DefaultInstallController(
        application, packageInstaller, sessionDataRepository, historyDao,
    )
    val shizukuController = ShizukuInstallController(
        application, packageInstaller, sessionDataRepository, historyDao,
    )
    val manualController = ManualInstallController(
        application, packageInstaller, sessionDataRepository, historyDao, backendFactory,
    )
    val dhizukuController: BaseInstallController? by lazy {
        if (!DhizukuCompat.isSupported) null
        else DhizukuInstallController(application, packageInstaller, sessionDataRepository, historyDao)
    }
    val rootController: BaseInstallController? = backendFactory.createRootController(
        application, packageInstaller, sessionDataRepository, historyDao,
    )
    val customController = CustomInstallController(
        application, packageInstaller, sessionDataRepository, historyDao,
    )
    val microGController = MicroGInstallController(
        application, packageInstaller, sessionDataRepository, historyDao,
    )

    suspend fun activeController(profileId: String? = null): BaseInstallController =
        InstallSessionManager.activeController(
            context = application,
            profileId = profileId,
            defaultController = defaultController,
            shizukuController = shizukuController,
            rootController = rootController,
            dhizukuController = dhizukuController,
            customController = customController,
            microGController = microGController,
            backendFactory = backendFactory,
        )

    suspend fun uninstallConflictingApp(packageName: String, profileId: String?): Boolean =
        InstallSessionManager.uninstallConflictingApp(
            context = application,
            packageName = packageName,
            profileId = profileId,
            defaultController = defaultController,
            shizukuController = shizukuController,
            rootController = rootController,
            dhizukuController = dhizukuController,
            customController = customController,
            microGController = microGController,
            backendFactory = backendFactory,
            packageUninstaller = packageUninstaller,
        )
}
