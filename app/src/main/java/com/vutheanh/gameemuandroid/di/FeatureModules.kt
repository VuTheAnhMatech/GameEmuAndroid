package com.vutheanh.gameemuandroid.di

import com.vutheanh.gameemuandroid.domain.usecase.PreparePlayerUseCase
import com.vutheanh.gameemuandroid.ui.screen.player.NativePlayerSessionFactory
import com.vutheanh.gameemuandroid.ui.screen.player.PlayerSessionFactory
import com.vutheanh.gameemuandroid.ui.screen.browser.BrowserViewModel
import com.vutheanh.gameemuandroid.ui.screen.intro.IntroViewModel
import com.vutheanh.gameemuandroid.ui.screen.home.HomeViewModel
import com.vutheanh.gameemuandroid.ui.screen.main.MainViewModel
import com.vutheanh.gameemuandroid.ui.screen.player.PlayerViewModel
import com.vutheanh.gameemuandroid.ui.screen.settings.SettingsViewModel
import com.vutheanh.gameemuandroid.ui.screen.splash.SplashViewModel
import com.vutheanh.gameemuandroid.utils.AppInfo
import com.vutheanh.gameemuandroid.ui.screen.skins.SkinsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

// Module của từng màn: ViewModel và repo chỉ màn đó dùng. Repo dùng chung đặt ở dataModule, lấy bằng get().
// Thêm màn mới: thêm một val ở đây và thêm vào featureModules.

internal val splashModule = module {
    viewModelOf(::SplashViewModel)
}

internal val introModule = module {
    viewModelOf(::IntroViewModel)
}

internal val mainModule = module {
    viewModelOf(::MainViewModel)
}

internal val settingsModule = module {
    viewModel { SettingsViewModel(get<AppInfo>().versionAndBuild, get(), get()) }
}

internal val homeModule = module {
    viewModelOf(::HomeViewModel)
}

internal val browserModule = module {
    viewModelOf(::BrowserViewModel)
}

internal val skinsModule = module { viewModelOf(::SkinsViewModel) }

internal val playerModule = module {
    factory { PreparePlayerUseCase(get(), get(), get()) }
    single<PlayerSessionFactory> { NativePlayerSessionFactory(androidContext()) }
    viewModelOf(::PlayerViewModel)
}

internal val featureModules = listOf(splashModule, introModule, mainModule, settingsModule, homeModule, browserModule, skinsModule, playerModule)
