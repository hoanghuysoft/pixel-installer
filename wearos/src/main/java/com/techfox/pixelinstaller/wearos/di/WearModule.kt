package com.techfox.pixelinstaller.wearos.di

import com.techfox.pixelinstaller.core.data.ApkMetadataReader
import com.techfox.pixelinstaller.core.install.ApkInstaller
import com.techfox.pixelinstaller.wearos.domain.ApkCompatibilityCheck
import com.techfox.pixelinstaller.wearos.data.WearApkRepository
import com.techfox.pixelinstaller.wearos.data.WearInstalledAppsRepository
import com.techfox.pixelinstaller.wearos.data.WearSettings
import com.techfox.pixelinstaller.wearos.presentation.detail.DetailViewModel
import com.techfox.pixelinstaller.wearos.presentation.home.HomeViewModel
import com.techfox.pixelinstaller.wearos.presentation.manage.ManageViewModel
import com.techfox.pixelinstaller.wearos.presentation.settings.SettingsViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val wearModule = module {
    singleOf(::ApkMetadataReader)
    singleOf(::ApkInstaller)
    singleOf(::ApkCompatibilityCheck)
    singleOf(::WearApkRepository)
    singleOf(::WearInstalledAppsRepository)
    singleOf(::WearSettings)
    viewModelOf(::HomeViewModel)
    viewModelOf(::ManageViewModel)
    viewModelOf(::SettingsViewModel)
    viewModel { params ->
        DetailViewModel(
            apkId = params.get(),
            repository = get(),
            installer = get(),
            compatibility = get(),
            settings = get(),
            application = get(),
        )
    }
}
