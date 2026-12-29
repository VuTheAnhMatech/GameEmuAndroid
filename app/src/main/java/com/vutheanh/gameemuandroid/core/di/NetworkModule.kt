package com.vutheanh.gameemuandroid.core.di

import com.squareup.moshi.Moshi
import com.vutheanh.gameemuandroid.BuildConfig
import com.vutheanh.gameemuandroid.core.network.ApiEnvironment
import com.vutheanh.gameemuandroid.core.network.AuthAuthenticator
import com.vutheanh.gameemuandroid.core.network.AuthInterceptor
import com.vutheanh.gameemuandroid.core.network.TokenRefreshApi
import com.vutheanh.gameemuandroid.data.remote.HomePostApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideApiEnvironment(): ApiEnvironment =
        ApiEnvironment.from(BuildConfig.API_ENVIRONMENT, BuildConfig.API_BASE_URL)

    @Provides
    @Singleton
    @Named("baseUrl")
    fun provideBaseUrl(environment: ApiEnvironment): String =
        environment.validatedBaseUrl()?.toString()
            ?: error("API_BASE_URL must be an absolute URL without credentials, query or fragment, and HTTPS outside dev")

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder().build()

    @Provides
    @Singleton
    fun provideLoggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }

    @Provides
    @Singleton
    @Named("refreshClient")
    fun provideRefreshClient(logging: HttpLoggingInterceptor): OkHttpClient =
        OkHttpClient.Builder().addInterceptor(logging).build()

    @Provides
    @Singleton
    @Named("refreshRetrofit")
    fun provideRefreshRetrofit(
        @Named("baseUrl") baseUrl: String,
        @Named("refreshClient") client: OkHttpClient,
        moshi: Moshi
    ): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    @Provides
    @Singleton
    fun provideTokenRefreshApi(@Named("refreshRetrofit") retrofit: Retrofit): TokenRefreshApi =
        retrofit.create(TokenRefreshApi::class.java)

    @Provides
    @Singleton
    fun provideHttpClient(
        logging: HttpLoggingInterceptor,
        authInterceptor: AuthInterceptor,
        authenticator: AuthAuthenticator
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(logging)
        .addInterceptor(authInterceptor)
        .authenticator(authenticator)
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(
        @Named("baseUrl") baseUrl: String,
        client: OkHttpClient,
        moshi: Moshi
    ): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    @Provides
    @Singleton
    fun provideHomePostApi(retrofit: Retrofit): HomePostApi =
        retrofit.create(HomePostApi::class.java)
}
