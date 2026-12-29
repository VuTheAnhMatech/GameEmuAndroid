package com.vutheanh.gameemuandroid.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor(
    private val tokenStore: TokenStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = tokenStore.accessToken
        val request = if (token.isNullOrBlank() || chain.request().isPublicEndpoint()) {
            chain.request()
        } else {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }
        return chain.proceed(request)
    }
}

@Singleton
class AuthAuthenticator @Inject constructor(
    private val coordinator: AuthRefreshCoordinator,
    private val tokenStore: TokenStore
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.isPublicEndpoint()) return null
        if (responseCount(response) >= 2 || tokenStore.refreshToken == null) return null
        val staleToken = response.request.header(AUTHORIZATION)?.removePrefix(BEARER_PREFIX)
        val token = runCatching { runBlocking { coordinator.refresh(staleToken) }.accessToken }.getOrNull()
            ?: return null
        return response.request.newBuilder()
            .header(AUTHORIZATION, "$BEARER_PREFIX$token")
            .build()
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var previous = response.priorResponse
        while (previous != null) {
            count++
            previous = previous.priorResponse
        }
        return count
    }

    private companion object {
        const val AUTHORIZATION = "Authorization"
        const val BEARER_PREFIX = "Bearer "
    }
}
