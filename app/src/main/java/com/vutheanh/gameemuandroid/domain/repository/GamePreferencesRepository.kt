package com.vutheanh.gameemuandroid.domain.repository

import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import kotlinx.coroutines.flow.Flow

internal interface GamePreferencesRepository {
    val values: Flow<GamePreferences>
    suspend fun update(change: (GamePreferences) -> GamePreferences)
}
