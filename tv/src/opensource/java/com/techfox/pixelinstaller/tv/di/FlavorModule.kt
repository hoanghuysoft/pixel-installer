package com.techfox.pixelinstaller.tv.di

import com.techfox.pixelinstaller.updater.di.updaterModule
import com.techfox.pixelinstaller.updater.worker.PeriodicUpdateCheckWorker
import org.koin.dsl.module

val flavorModule = module {
    includes(updaterModule)
    single {
        PeriodicUpdateCheckWorker.schedule(get())
        Unit
    }
}
