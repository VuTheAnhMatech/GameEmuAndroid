package com.vutheanh.gameemuandroid.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRefreshCoordinator @Inject constructor(
    private val refreshApi: TokenRefreshApi,
    private val tokenStore: TokenStore,
    private val sessionEvents: SessionEvents
) {
    private val mutex = Mutex()

    /**
     * Refreshes credentials unless another caller already replaced [staleAccessToken]
     * while this one was waiting, so concurrent 401s share a single refresh call.
     */
    suspend fun refresh(staleAccessToken: String?): TokenPair = mutex.withLock {
        val refreshToken = tokenStore.refreshToken
            ?: throw AuthRefreshError.InvalidGrant
        val currentAccessToken = tokenStore.accessToken
        if (currentAccessToken != null && currentAccessToken != staleAccessToken) {
            return@withLock TokenPair(currentAccessToken, refreshToken)
        }
        try {
            val tokens = refreshApi.refresh(RefreshRequest(refreshToken)).toTokenPair(refreshToken)
            tokenStore.save(tokens.accessToken, tokens.refreshToken)
            tokens
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            when (error) {
                is AuthRefreshError -> {
                    expireSession()
                    throw error
                }
                is retrofit2.HttpException -> when (error.code()) {
                    400, 401, 403 -> {
                        expireSession()
                        throw AuthRefreshError.InvalidGrant
                    }
                    else -> throw NetworkError.from(error)
                }
                else -> throw NetworkError.from(error)
            }
        }
    }

    private fun expireSession() {
        tokenStore.clear()
        sessionEvents.emit(SessionEvent.Expired)
    }
}
