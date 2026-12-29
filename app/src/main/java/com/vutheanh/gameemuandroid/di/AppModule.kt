package com.vutheanh.gameemuandroid.di

import org.koin.dsl.module

/** Gốc của Koin, nạp trong MainApp. Module của từng màn nằm trong FeatureModules.kt. */
internal val appModule = module {
    includes(listOf(dataModule, sdkModule) + featureModules)
}
