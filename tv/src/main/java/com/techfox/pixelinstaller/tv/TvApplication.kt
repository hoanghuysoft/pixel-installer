package com.techfox.pixelinstaller.tv

import android.app.Application
import com.techfox.pixelinstaller.core.network.VirusDetecHttpHelper
import com.techfox.pixelinstaller.core.network.sync.CloudSyncSessionRefresher
import com.techfox.pixelinstaller.tv.di.flavorModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import timber.log.Timber

class TvApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        VirusDetecHttpHelper.defaultAppFlavor = BuildConfig.FLAVOR
        Timber.plant(if (BuildConfig.DEBUG) Timber.DebugTree() else Timber.DebugTree())
        startKoin {
            androidLogger()
            androidContext(this@TvApplication)
            modules(flavorModule)
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            CloudSyncSessionRefresher.refreshIfSignedIn(this@TvApplication)
        }
    }
}
