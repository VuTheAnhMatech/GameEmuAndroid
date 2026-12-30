package com.vutheanh.gameemuandroid.ui.screen.main

import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import java.io.IOException
import com.vutheanh.gameemuandroid.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Tab của màn chính. Thêm tab: thêm entry ở đây và slot tương ứng trong MainScreen, AppNavigation. */
internal enum class MainTab(@StringRes val title: Int, @DrawableRes val icon: Int) {
    Home(R.string.tab_home, R.drawable.ic_home),
    Skins(R.string.tab_skins, R.drawable.ic_skins),
    Browser(R.string.tab_browser, R.drawable.ic_browser)
}

internal data class MainUiState(val tab: MainTab = MainTab.Home, val guiding: Boolean = false, val parkedId: String? = null)

internal class MainViewModel(private val settings: GameSettings) : ViewModel() {
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            if (!settings.current().guideComplete) replay()
        }
    }

    fun parked(id: String?) = _uiState.update { it.copy(parkedId = id) }

    fun replay() = _uiState.update { it.copy(guiding = true) }

    fun finishGuide() {
        _uiState.update { it.copy(guiding = false) }
        viewModelScope.launch {
            try {
                settings.finishGuide()
            } catch (_: IOException) {
                // Keep Home available. Show the guide again next time.
            }
        }
    }

    fun select(tab: MainTab) {
        _uiState.update { it.copy(tab = tab) }
    }
}
