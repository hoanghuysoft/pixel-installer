package com.techfox.pixelinstaller.updater.di

import com.techfox.pixelinstaller.core.network.intel.DoctorRadarService
import com.techfox.pixelinstaller.updater.data.local.UpdaterDatabase
import com.techfox.pixelinstaller.updater.data.remote.AppDownloader
import com.techfox.pixelinstaller.updater.data.repo.AppUpdateRepository
import com.techfox.pixelinstaller.updater.data.repo.AppUpdateRepositoryImpl
import com.techfox.pixelinstaller.updater.domain.provider.CodebergReleaseProvider
import com.techfox.pixelinstaller.updater.domain.provider.DirectApkProvider
import com.techfox.pixelinstaller.updater.domain.provider.FDroidReleaseProvider
import com.techfox.pixelinstaller.updater.domain.provider.GitHubReleaseProvider
import com.techfox.pixelinstaller.updater.domain.provider.GitLabReleaseProvider
import com.techfox.pixelinstaller.updater.domain.radar.CommunityUpdateRadarUseCase
import com.techfox.pixelinstaller.updater.presentation.UpdatesViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val updaterModule = module {
    single { UpdaterDatabase.getInstance(get()) }
    single { get<UpdaterDatabase>().trackedAppDao() }
    single { GitHubReleaseProvider() }
    single { GitLabReleaseProvider() }
    single { CodebergReleaseProvider() }
    single { FDroidReleaseProvider() }
    single { DirectApkProvider() }
    single { AppDownloader(get()) }
    single { DoctorRadarService(context = get()) }
    single {
        CommunityUpdateRadarUseCase(
            context = get(),
            trackedAppDao = get(),
            radarService = get(),
        )
    }
    single<AppUpdateRepository> {
        AppUpdateRepositoryImpl(
            dao = get(),
            context = get(),
            providers = listOf(
                get<GitHubReleaseProvider>(),
                get<GitLabReleaseProvider>(),
                get<CodebergReleaseProvider>(),
                get<FDroidReleaseProvider>(),
                get<DirectApkProvider>(),
            ),
        )
    }
    viewModel {
        UpdatesViewModel(
            repository = get(),
            downloader = get(),
            context = get(),
            providers = listOf(
                get<GitHubReleaseProvider>(),
                get<GitLabReleaseProvider>(),
                get<CodebergReleaseProvider>(),
                get<FDroidReleaseProvider>(),
                get<DirectApkProvider>(),
            ),
            radarUseCase = get(),
            changelogAiService = get(),
        )
    }
}
