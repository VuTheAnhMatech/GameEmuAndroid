package com.vutheanh.gameemuandroid.data.repository

import com.vutheanh.gameemuandroid.data.AppPreferences
import com.vutheanh.gameemuandroid.data.RemoteConfigService
import com.vutheanh.gameemuandroid.domain.repository.StartupRepository
import kotlinx.coroutines.flow.first

internal class AppStartupRepository(
    private val config: RemoteConfigService,
    private val preferences: AppPreferences
) : StartupRepository {
    override suspend fun awaitConfig() = config.awaitFetch()
    override suspend fun isFirstOpen() = preferences.firstOpen.first()
    override suspend fun markOpened() = preferences.setFirstOpen(false)
}
