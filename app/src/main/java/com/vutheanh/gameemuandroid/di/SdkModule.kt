package com.vutheanh.gameemuandroid.di

import com.vutheanh.gameemuandroid.data.sdk.LibraryRules
import com.vutheanh.gameemuandroid.data.sdk.SDKGameLibraryAccess
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import org.koin.dsl.module

internal val sdkModule = module {
    includes(platformModule)
    single { LibraryRules() }
    single<GameLibraryAccess> { SDKGameLibraryAccess(get(), get()) }
}
