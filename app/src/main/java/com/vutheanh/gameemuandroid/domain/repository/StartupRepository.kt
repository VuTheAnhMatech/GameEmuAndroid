package com.vutheanh.gameemuandroid.domain.repository

internal interface StartupRepository {
    suspend fun awaitConfig()
    suspend fun isFirstOpen(): Boolean
    suspend fun markOpened()
}
