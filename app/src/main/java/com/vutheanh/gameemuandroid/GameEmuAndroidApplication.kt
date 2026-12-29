package com.vutheanh.gameemuandroid

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber

@HiltAndroidApp
class GameEmuAndroidApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Plant a release tree that forwards to the product's crash reporter here.
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
    }
}
