package com.vutheanh.gameemuandroid.domain.repository

import kotlinx.coroutines.flow.Flow

internal interface SessionRepository {
    val expired: Flow<Unit>
    suspend fun signIn(accessToken: String, refreshToken: String)
    suspend fun signOut()
}
