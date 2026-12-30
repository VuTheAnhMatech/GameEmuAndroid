package com.vutheanh.gameemuandroid.ui.screen.intro

import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.ui.common.BaseViewModel
import java.io.IOException
import kotlinx.coroutines.launch

internal data class IntroUiState(
    val console: Console = Console.GB,
    val saving: Boolean = false,
    val done: Boolean = false,
    val saveFailed: Boolean = false
)

internal class IntroViewModel(private val settings: GameSettings, private val access: FeatureAccess) :
    BaseViewModel<IntroUiState, Nothing>(IntroUiState()) {

    fun select(console: Console) {
        if (!currentState.saving) setState { copy(console = console) }
    }

    fun finish() {
        if (currentState.saving || currentState.done) return
        setState { copy(saving = true) }
        viewModelScope.launch {
            try {
                settings.finishIntro(currentState.console)
                access.authorize(AccessPoint.AfterIntro)
                setState { copy(done = true) }
            } catch (_: IOException) {
                // Allow app entry. Retry onboarding on a later launch.
                setState { copy(done = true, saveFailed = true) }
            }
        }
    }
}
