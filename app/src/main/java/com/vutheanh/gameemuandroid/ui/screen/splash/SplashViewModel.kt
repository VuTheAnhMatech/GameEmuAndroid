package com.vutheanh.gameemuandroid.ui.screen.splash

import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.usecase.PrepareAppUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class SplashUiState(val isReady: Boolean = false, val showIntro: Boolean = false)

/** Việc trước màn đầu tiên: chờ Remote Config, đọc lần mở đầu, paywall mở đầu. Giữ ngắn, đã có timeout của awaitFetch. */
internal class SplashViewModel(
    private val prepareApp: PrepareAppUseCase,
    private val access: FeatureAccess,
    private val settings: GameSettings
) : ViewModel() {
    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prepareApp()
            val onboarding = !settings.current().introComplete
            access.authorize(if (onboarding) AccessPoint.Intro else AccessPoint.ReopenApp)
            _uiState.value = SplashUiState(isReady = true, showIntro = onboarding)
        }
    }
}
