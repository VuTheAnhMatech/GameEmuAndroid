package com.vutheanh.gameemuandroid.core.network

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SessionEvent {
    /** Credentials were cleared because the refresh token was rejected; the user must sign in again. */
    data object Expired : SessionEvent
}

/** Delivers session events to the single app-level collector, even if it starts collecting later. */
@Singleton
class SessionEvents @Inject constructor() {
    private val channel = Channel<SessionEvent>(Channel.CONFLATED)
    val events: Flow<SessionEvent> = channel.receiveAsFlow()

    fun emit(event: SessionEvent) {
        channel.trySend(event)
    }
}
