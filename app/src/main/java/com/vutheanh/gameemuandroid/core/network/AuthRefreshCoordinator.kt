package com.vutheanh.gameemuandroid.core.network

/** Synchronous OkHttp callback. The refresh client has no authenticator or redirect handling. */
internal class AuthRefreshCoordinator(
    private val api: TokenRefreshApi,
    private val sessions: SessionManager
) {
    @Synchronized
    fun refresh(stale: Session): Session? {
        val current = sessions.snapshot() ?: return null
        if (current.identity !== stale.identity) return null
        if (current !== stale) return current

        val token = current.tokens.refreshToken
        val response = api.refresh(RefreshRequest(token)).execute()
        if (!response.isSuccessful) {
            response.errorBody()?.close()
            if (response.code() in setOf(400, 401, 403)) sessions.completeRefresh(current, null)
            return null
        }
        val body = response.body()?.takeIf { it.accessToken.isNotBlank() } ?: return null
        val tokens = try {
            body.toTokenPair(token)
        } catch (_: IllegalArgumentException) {
            return null
        }
        return sessions.completeRefresh(current, tokens)
    }
}
