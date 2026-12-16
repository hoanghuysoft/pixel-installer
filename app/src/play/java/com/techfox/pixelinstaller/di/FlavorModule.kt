package com.techfox.pixelinstaller.di

import com.techfox.pixelinstaller.core.billing.BillingManager
import com.techfox.pixelinstaller.billing.createBillingManager
import com.techfox.pixelinstaller.data.NoOpTrackedAppsBackupDataSource
import com.techfox.pixelinstaller.domain.backup.TrackedAppsBackupDataSource
import com.techfox.pixelinstaller.presentation.install.controller.FullInstallerBackendFactory
import com.techfox.pixelinstaller.presentation.install.controller.InstallerBackendFactory
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val flavorModule = module {
    single<InstallerBackendFactory> { FullInstallerBackendFactory() }
    single<TrackedAppsBackupDataSource> { NoOpTrackedAppsBackupDataSource() }
    single<BillingManager> { createBillingManager(androidContext()) }
}


