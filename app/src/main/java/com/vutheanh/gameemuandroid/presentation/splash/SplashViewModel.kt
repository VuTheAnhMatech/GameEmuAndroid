package com.vutheanh.gameemuandroid.presentation.splash

import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.presentation.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SplashUiState(val isReady: Boolean = false)

/**
 * Owns app startup. The system splash screen stays visible until [SplashUiState.isReady].
 * Put startup work here (remote config, consent, session restore) and keep it short.
 */
@HiltViewModel
class SplashViewModel @Inject constructor() : BaseViewModel<SplashUiState, Nothing>(SplashUiState()) {
    init {
        viewModelScope.launch {
            setState { copy(isReady = true) }
        }
    }
}
