package com.techfox.pixelinstaller.wearos

import android.app.Application
import android.content.Context
import com.techfox.pixelinstaller.core.network.VirusDetecHttpHelper
import com.techfox.pixelinstaller.core.ui.ApkFileIconFetcher
import com.techfox.pixelinstaller.wearos.di.wearModule
import coil3.ImageLoader
import coil3.SingletonImageLoader
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class WearApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        VirusDetecHttpHelper.defaultAppFlavor = "wearos"
        com.techfox.pixelinstaller.wearos.telemetry.WearTelemetryInit.init(this)
        startKoin {
            androidLogger()
            androidContext(this@WearApp)
            modules(wearModule)
        }
    }

    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(ApkFileIconFetcher.Factory(context)) }
            .build()
}
