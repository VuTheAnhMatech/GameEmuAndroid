package com.vutheanh.gameemuandroid.core.network

import com.vutheanh.gameemuandroid.domain.repository.SessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext

/** A new identity for each login prevents retries from crossing account boundaries. */
internal class Session(val tokens: TokenPair, val identity: Any = Any())

internal class SessionManager(private val store: TokenStore) : SessionRepository {
    private val expirations = Channel<Unit>(Channel.CONFLATED)
    override val expired = expirations.receiveAsFlow()
    private var loaded = false
    private var current: Session? = null

    @Synchronized
    fun snapshot(): Session? {
        if (!loaded) {
            current = store.read()?.let { Session(it) }
            loaded = true
        }
        return current
    }

    override suspend fun signIn(accessToken: String, refreshToken: String) = withContext(Dispatchers.IO) {
        replace(Session(TokenPair(accessToken, refreshToken)))
    }

    override suspend fun signOut() = withContext(Dispatchers.IO) { replace(null) }

    @Synchronized
    private fun replace(session: Session?) {
        store.write(session?.tokens)
        current = session
        loaded = true
    }

    @Synchronized
    fun completeRefresh(expected: Session, tokens: TokenPair?): Session? {
        if (current !== expected) return null
        replace(tokens?.let { Session(it, expected.identity) })
        if (tokens == null) expirations.trySend(Unit)
        return current
    }
}
