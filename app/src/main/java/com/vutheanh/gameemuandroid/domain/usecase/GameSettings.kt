package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.repository.GamePreferencesRepository
import com.vutheanh.gameemuandroid.core.model.Console
import kotlinx.coroutines.flow.first

internal class GameSettings(private val repository: GamePreferencesRepository) {
    val values = repository.values
    suspend fun current() = values.first()
    suspend fun update(change: (GamePreferences) -> GamePreferences) =
        repository.update { change(it).checked() }

    suspend fun setSpeed(console: Console, rate: Int) {
        require(rate in 0..4)
        update { it.copy(speeds = it.speeds + (console to rate)) }
    }

    suspend fun finishIntro(console: Console) = update { it.copy(favorite = console, introComplete = true) }
    suspend fun finishGuide() = update { it.copy(guideComplete = true) }
}
