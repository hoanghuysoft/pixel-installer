package com.techfox.pixelinstaller.di

import com.techfox.pixelinstaller.core.billing.BillingManager
import com.techfox.pixelinstaller.billing.createBillingManager
import com.techfox.pixelinstaller.data.NoOpTrackedAppsBackupDataSource
import com.techfox.pixelinstaller.domain.backup.TrackedAppsBackupDataSource
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val flavorModule = module {
    single<TrackedAppsBackupDataSource> { NoOpTrackedAppsBackupDataSource() }
    single<BillingManager> { createBillingManager(androidContext()) }
}


