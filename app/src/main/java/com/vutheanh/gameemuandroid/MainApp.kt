package com.vutheanh.gameemuandroid

import android.app.Application
import com.vutheanh.gameemuandroid.domain.usecase.GameSkins
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.vutheanh.gameemuandroid.data.RemoteConfigService
import com.vutheanh.gameemuandroid.di.appModule
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class MainApp : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@MainApp)
            modules(appModule)
        }
        get<RemoteConfigService>().start()
        applicationScope.launch { get<GameSkins>().synchronize() }
    }
}
