package com.vutheanh.gameemuandroid.di

import android.webkit.WebSettings
import com.vutheanh.gameemuandroid.data.skins.LocalSkinRepository
import com.vutheanh.gameemuandroid.domain.repository.SkinRepository
import com.vutheanh.gameemuandroid.domain.usecase.GameSkins
import androidx.room.Room
import com.vutheanh.gameemuandroid.data.StoredGamePreferences
import com.vutheanh.gameemuandroid.domain.repository.GamePreferencesRepository
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.BuildConfig
import com.vutheanh.gameemuandroid.core.network.ApiEnvironment
import com.vutheanh.gameemuandroid.core.network.GameDownloader
import com.vutheanh.gameemuandroid.core.network.SecureTokenStore
import com.vutheanh.gameemuandroid.core.network.SessionManager
import com.vutheanh.gameemuandroid.core.network.TokenStore
import com.vutheanh.gameemuandroid.core.network.createRetrofit
import com.vutheanh.gameemuandroid.data.AppPreferences
import com.vutheanh.gameemuandroid.data.FileCartridgeRepository
import com.vutheanh.gameemuandroid.data.LocalPlayerTools
import com.vutheanh.gameemuandroid.data.RemoteConfigService
import com.vutheanh.gameemuandroid.data.browser.LocalBrowserRepository
import com.vutheanh.gameemuandroid.data.appDataStore
import com.vutheanh.gameemuandroid.data.local.BaseDatabase
import com.vutheanh.gameemuandroid.data.remote.HomePostApi
import com.vutheanh.gameemuandroid.data.repository.AppStartupRepository
import com.vutheanh.gameemuandroid.data.repository.RoomHomePostRepository
import com.vutheanh.gameemuandroid.domain.repository.BrowserRepository
import com.vutheanh.gameemuandroid.domain.repository.CartridgeRepository
import com.vutheanh.gameemuandroid.domain.repository.HomePostRepository
import com.vutheanh.gameemuandroid.domain.repository.PlayerToolsRepository
import com.vutheanh.gameemuandroid.domain.repository.SessionRepository
import com.vutheanh.gameemuandroid.domain.repository.StartupRepository
import com.vutheanh.gameemuandroid.domain.usecase.BrowseGames
import com.vutheanh.gameemuandroid.domain.usecase.GameLibrary
import com.vutheanh.gameemuandroid.domain.usecase.GetHomePostUseCase
import com.vutheanh.gameemuandroid.domain.usecase.LoadHomePostsUseCase
import com.vutheanh.gameemuandroid.domain.usecase.OpenCartridgeUseCase
import com.vutheanh.gameemuandroid.domain.usecase.PlayerTools
import com.vutheanh.gameemuandroid.domain.usecase.PrepareAppUseCase
import com.vutheanh.gameemuandroid.utils.AppInfo
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import retrofit2.Retrofit

/** Repo và service dùng chung cho nhiều tính năng. Mỗi thứ khai báo đúng một lần, ở đây. */
internal val dataModule = module {
    single { AppInfo(androidContext()) }
    single { FileCartridgeRepository(androidContext(), get()) }
    single<CartridgeRepository> { get<FileCartridgeRepository>() }
    single { LocalSkinRepository(androidContext(), get()) }
    single<SkinRepository> { get<LocalSkinRepository>() }
    factory { GameSkins(get()) }
    single<BrowserRepository> {
        val context = androidContext()
        val downloader = GameDownloader { WebSettings.getDefaultUserAgent(context) }
        LocalBrowserRepository(context, get(), get(), downloader, get())
    }
    factory { BrowseGames(get()) }
    factory { OpenCartridgeUseCase(get()) }
    factory { GameLibrary(get()) }
    single<PlayerToolsRepository> { LocalPlayerTools(androidContext(), get()) }
    factory { PlayerTools(get()) }
    single { androidContext().appDataStore }
    single { AppPreferences(get()) }
    single<GamePreferencesRepository> { StoredGamePreferences(get()) }
    factory { GameSettings(get()) }
    single { RemoteConfigService(androidContext()) }
    single<StartupRepository> { AppStartupRepository(get(), get()) }
    factory { PrepareAppUseCase(get()) }

    single<TokenStore> { SecureTokenStore(androidContext()) }
    single { SessionManager(get()) }
    single<SessionRepository> { get<SessionManager>() }
    single {
        val environment = ApiEnvironment.from(BuildConfig.FLAVOR, BuildConfig.API_BASE_URL)
        createRetrofit(environment, get())
    }
    single { get<Retrofit>().create(HomePostApi::class.java) }

    single { Room.databaseBuilder(androidContext(), BaseDatabase::class.java, "base_android.db").build() }
    single { get<BaseDatabase>().homePostDao() }
    single<HomePostRepository> { RoomHomePostRepository(get(), get()) }
    factory { LoadHomePostsUseCase(get()) }
    factory { GetHomePostUseCase(get()) }
}
