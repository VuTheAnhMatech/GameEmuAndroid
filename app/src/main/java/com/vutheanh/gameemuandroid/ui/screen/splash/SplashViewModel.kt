package com.vutheanh.gameemuandroid.ui.screen.splash

import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.domain.usecase.PrepareAppUseCase
import com.vutheanh.gameemuandroid.ui.common.BaseViewModel
import kotlinx.coroutines.launch

internal data class SplashUiState(val isReady: Boolean = false, val showIntro: Boolean = false)

/** Việc trước màn đầu tiên: chờ Remote Config, đọc lần mở đầu, paywall mở đầu. Giữ ngắn, đã có timeout của awaitFetch. */
internal class SplashViewModel(
    private val prepareApp: PrepareAppUseCase,
    private val access: FeatureAccess,
    private val settings: GameSettings
) : BaseViewModel<SplashUiState, Nothing>(SplashUiState()) {

    init {
        viewModelScope.launch {
            prepareApp()
            val onboarding = !settings.current().introComplete
            access.authorize(if (onboarding) AccessPoint.Intro else AccessPoint.ReopenApp)
            setState { copy(isReady = true, showIntro = onboarding) }
        }
    }
}
