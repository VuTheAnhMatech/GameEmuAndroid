package com.vutheanh.gameemuandroid.ui.screen.intro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.emulator.Console
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

internal data class IntroUiState(
    val console: Console = Console.GB,
    val saving: Boolean = false,
    val done: Boolean = false,
    val saveFailed: Boolean = false
)

internal class IntroViewModel(private val settings: GameSettings, private val access: FeatureAccess) : ViewModel() {
    private val state = MutableStateFlow(IntroUiState())
    val uiState = state.asStateFlow()

    fun select(console: Console) {
        if (!state.value.saving) state.update { it.copy(console = console) }
    }

    fun finish() {
        if (state.value.saving || state.value.done) return
        state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                settings.finishIntro(state.value.console)
                access.authorize(AccessPoint.AfterIntro)
                state.update { it.copy(done = true) }
            } catch (_: IOException) {
                // Allow app entry. Retry onboarding on a later launch.
                state.update { it.copy(done = true, saveFailed = true) }
            }
        }
    }
}
