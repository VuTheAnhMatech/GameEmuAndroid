package com.vutheanh.gameemuandroid.ui.screen.main

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.ui.common.BaseViewModel
import java.io.IOException
import kotlinx.coroutines.launch

/** Tab của màn chính. Thêm tab: thêm entry ở đây và slot tương ứng trong MainScreen, MainRoute. */
internal enum class MainTab(@StringRes val title: Int, @DrawableRes val icon: Int) {
    Home(R.string.tab_home, R.drawable.ic_home),
    Skins(R.string.tab_skins, R.drawable.ic_skins),
    Browser(R.string.tab_browser, R.drawable.ic_browser)
}

internal data class MainUiState(val tab: MainTab = MainTab.Home, val guiding: Boolean = false, val parkedId: String? = null)

internal class MainViewModel(private val settings: GameSettings) :
    BaseViewModel<MainUiState, Nothing>(MainUiState()) {

    init {
        viewModelScope.launch {
            if (!settings.current().guideComplete) replay()
        }
    }

    fun parked(id: String?) = setState { copy(parkedId = id) }

    fun replay() = setState { copy(guiding = true) }

    fun finishGuide() {
        setState { copy(guiding = false) }
        viewModelScope.launch {
            try {
                settings.finishGuide()
            } catch (_: IOException) {
                // Keep Home available. Show the guide again next time.
            }
        }
    }

    fun select(tab: MainTab) {
        setState { copy(tab = tab) }
    }
}
