package com.techfox.pixelinstaller.di

import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import com.techfox.pixelinstaller.BuildConfig
import com.techfox.pixelinstaller.core.domain.scanner.ScannerProviderId
import com.techfox.pixelinstaller.core.domain.scanner.SecurityPreferencesDataSource
import com.techfox.pixelinstaller.core.domain.scanner.SecurityScannerOrchestrator
import com.techfox.pixelinstaller.core.domain.scanner.impl.MockSecurityScanner
import com.techfox.pixelinstaller.core.domain.scanner.impl.OfflineStaticScanner
import com.techfox.pixelinstaller.core.domain.scanner.impl.VirusDetecScanner
import com.techfox.pixelinstaller.core.domain.scanner.impl.VirusTotalScanner
import com.techfox.pixelinstaller.core.network.DeviceIdProvider
import com.techfox.pixelinstaller.core.network.VirusTotalService
import com.techfox.pixelinstaller.data.local.AppDatabase
import com.techfox.pixelinstaller.data.remote.PackageDownloadService
import com.techfox.pixelinstaller.data.remote.VirusTotalNotifier
import com.techfox.pixelinstaller.data.remote.apkmirror.ApkMirrorService
import com.techfox.pixelinstaller.data.remote.apkmirror.ApkMirrorUploadManager
import com.techfox.pixelinstaller.data.remote.apkmirror.ApkMirrorUploadNotifier
import com.techfox.pixelinstaller.data.repository.SessionDataRepositoryImpl
import com.techfox.pixelinstaller.domain.keystore.KeystoreRepository
import com.techfox.pixelinstaller.domain.repository.SessionDataRepository
import com.techfox.pixelinstaller.presentation.download.DownloadHistoryViewModel
import com.techfox.pixelinstaller.presentation.install.InstallProgressNotifier
import com.techfox.pixelinstaller.presentation.install.InstallViewModel
import com.techfox.pixelinstaller.presentation.manage.BackupsViewModel
import com.techfox.pixelinstaller.presentation.manage.ManageViewModel
import com.techfox.pixelinstaller.presentation.manage.inspector.AppInspectorViewModel
import com.techfox.pixelinstaller.presentation.manage.logs.UninstallLogsViewModel
import com.techfox.pixelinstaller.presentation.manage.permissions.AppPermissionsViewModel
import com.techfox.pixelinstaller.presentation.reliability.ReliabilityViewModel
import com.techfox.pixelinstaller.presentation.setting.SettingViewModel
import com.techfox.pixelinstaller.presentation.setting.backup.BackupViewModel
import com.techfox.pixelinstaller.presentation.setting.keystore.KeystoreLibraryViewModel
import com.techfox.pixelinstaller.presentation.setting.security.SecurityViewModel
import com.techfox.pixelinstaller.presentation.setting.ai.AiSettingViewModel
import com.techfox.pixelinstaller.presentation.setting.virustotal.VirusTotalSettingViewModel
import com.techfox.pixelinstaller.presentation.sync.SyncViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import ru.solrudev.ackpine.installer.PackageInstaller
import ru.solrudev.ackpine.uninstaller.PackageUninstaller
import timber.log.Timber
import com.techfox.pixelinstaller.core.domain.scanner.DefaultSecurityPreferencesDataSource
import com.techfox.pixelinstaller.data.remote.VirusDetectService

val appModule = module {
    // Process-scoped coroutine scope for work that must outlive any single activity/VM —
    // e.g. installs that the user backgrounded from DialogInstallActivity. SupervisorJob so
    // one failed install doesn't poison the scope.
    single<CoroutineScope>(qualifier = org.koin.core.qualifier.named("appScope")) {
        CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
    single { PackageInstaller.getInstance(get()) }
    single { PackageUninstaller.getInstance(get()) }
    factory { (handle: SavedStateHandle) -> SessionDataRepositoryImpl(handle) }
    singleOf(::SessionDataRepositoryImpl) { bind<SessionDataRepository>() }

    // Room
    single {
        Room.databaseBuilder(get(), AppDatabase::class.java, "universal_installer.db")
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
            )
            .build()
    }
    single { get<AppDatabase>().installHistoryDao() }
    single { get<AppDatabase>().uninstallLogDao() }
    single { get<AppDatabase>().downloadHistoryDao() }

    // Ktor HttpClient. Uploads to VirusTotal can take minutes on slow connections, so we bump
    // the request timeout well past Ktor's default and leave the socket/connect timeouts sane.
    single {
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 5 * 60 * 1000L   // 5 minutes — covers 32 MB upload over 3G
                connectTimeoutMillis = 30_000L
                socketTimeoutMillis = 5 * 60 * 1000L     // match request timeout for large uploads
            }
            if (BuildConfig.DEBUG) {
                install(Logging) {
                    logger = object : Logger {
                        override fun log(message: String) {
                            Timber.tag("KtorHttp").d(message)
                        }
                    }
                    // HEADERS logs method/URL/status/headers without dumping request bodies —
                    // keeps multipart APK uploads out of logcat. Bump to LogLevel.BODY when
                    // you need to inspect JSON payloads (VT responses etc.).
                    level = LogLevel.HEADERS
                    sanitizeHeader { header ->
                        header.equals("Authorization", ignoreCase = true) ||
                            header.equals("x-apikey", ignoreCase = true) ||
                            header.equals("x-pro-token", ignoreCase = true)
                    }
                }
            }
        }
    }
    single {
        VirusDetectService(
            client = get(),
            deviceIdProvider = { DeviceIdProvider.getDeviceId(androidContext()) },
            proTokenProvider = { com.techfox.pixelinstaller.core.network.ProTokenStore.getValidToken(androidContext()) },
        )
    }
    single { VirusTotalService(get()) }
    single { com.techfox.pixelinstaller.core.network.ai.OpenAiCompatibleClient(get()) }
    single { com.techfox.pixelinstaller.core.network.ai.ChangelogAiService(get()) }
    single { com.techfox.pixelinstaller.presentation.reliability.data.CrashRepository(androidContext()) }
    single { com.techfox.pixelinstaller.presentation.reliability.data.CrashAiAnalyzer(get()) }
    single { VirusDetecScanner(get<VirusDetectService>()) }
    single { VirusTotalScanner(get<VirusTotalService>()) }
    single { OfflineStaticScanner() }
    single { MockSecurityScanner() }
    single<SecurityPreferencesDataSource> { DefaultSecurityPreferencesDataSource() }
    single {
        SecurityScannerOrchestrator(
            scanners = mapOf(
                ScannerProviderId.VIRUSDETEC to get<VirusDetecScanner>(),
                ScannerProviderId.VIRUSTOTAL to get<VirusTotalScanner>(),
                ScannerProviderId.OFFLINE_STATIC to get<OfflineStaticScanner>(),
                ScannerProviderId.MOCK to get<MockSecurityScanner>(),
            ),
            preferencesDataSource = get(),
        )
    }
    single { VirusTotalNotifier(get()) }
    single { PackageDownloadService(get()) }
    single {
        ApkMirrorService(
            username = BuildConfig.APKMIRROR_API_USER,
            password = BuildConfig.APKMIRROR_API_PASS,
            appVersionName = BuildConfig.VERSION_NAME,
        )
    }
    single { ApkMirrorUploadNotifier(get()) }
    single {
        ApkMirrorUploadManager(
            service = get(),
            notifier = get(),
            appScope = get(qualifier = org.koin.core.qualifier.named("appScope")),
        )
    }
    single { InstallProgressNotifier(get(), get(), get()) }
    single { com.techfox.pixelinstaller.presentation.install.InstallPromptNotifier(get()) }

    single { com.techfox.pixelinstaller.domain.backup.BackupRestoreManager(get(), get(), get()) }
    single { KeystoreRepository(androidContext()) }

    viewModel {
        InstallViewModel(
            get(), get(), get(),
            get<SecurityScannerOrchestrator>(),
            get(), get(), get(), get(), get(),
            get(qualifier = org.koin.core.qualifier.named("appScope")),
            get(),
            get<KeystoreRepository>(),
        )
    }
    viewModelOf(::VirusTotalSettingViewModel)
    viewModelOf(::AiSettingViewModel)
    viewModelOf(::ManageViewModel)
    viewModelOf(::BackupsViewModel)
    viewModelOf(::AppInspectorViewModel)
    viewModelOf(::AppPermissionsViewModel)
    viewModelOf(::SettingViewModel)
    viewModelOf(::UninstallLogsViewModel)
    viewModelOf(::DownloadHistoryViewModel)
    viewModelOf(::SyncViewModel)
    viewModelOf(::BackupViewModel)
    viewModelOf(::SecurityViewModel)
    viewModelOf(::KeystoreLibraryViewModel)
    viewModelOf(::ReliabilityViewModel)
}


