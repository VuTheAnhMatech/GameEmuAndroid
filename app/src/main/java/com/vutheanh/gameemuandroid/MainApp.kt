package com.vutheanh.gameemuandroid

import android.app.Application
import com.vutheanh.gameemuandroid.data.RemoteConfigService
import com.vutheanh.gameemuandroid.di.appModule
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class MainApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@MainApp)
            modules(appModule)
        }
        get<RemoteConfigService>().start()
    }
}
