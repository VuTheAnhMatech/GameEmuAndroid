package com.vutheanh.gameemuandroid.core.network

import com.squareup.moshi.Moshi
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

internal fun createRetrofit(
    environment: ApiEnvironment,
    sessions: SessionManager
): Retrofit {
    val origin = requireNotNull(environment.validatedBaseUrl()) { "Invalid API base URL" }
        .toString().toHttpUrl()
    val client = OkHttpClient()
    val builder = Retrofit.Builder()
        .baseUrl(origin)
        .addConverterFactory(MoshiConverterFactory.create(Moshi.Builder().build()))
    val refresh = builder.client(client.newBuilder().followRedirects(false).build()).build()
        .create(TokenRefreshApi::class.java)
    val coordinator = AuthRefreshCoordinator(refresh, sessions)
    val authenticated = client.newBuilder()
        .addInterceptor(AuthInterceptor(origin, sessions))
        .authenticator(AuthAuthenticator(origin, coordinator))
        .build()
    return builder.client(authenticated).build()
}
