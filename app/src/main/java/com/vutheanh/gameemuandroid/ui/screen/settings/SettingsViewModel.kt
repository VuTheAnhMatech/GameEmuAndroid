package com.vutheanh.gameemuandroid.ui.screen.settings

import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.RestoreResult
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.ui.common.BaseViewModel
import com.vutheanh.gameemuandroid.ui.common.UiMessage
import java.io.IOException
import kotlinx.coroutines.launch

internal data class SettingsUiState(
    val appVersion: String,
    val enabled: Boolean,
    val preferences: GamePreferences = GamePreferences(),
    val premium: Boolean = false,
    val busy: Boolean = false,
    val restore: RestoreResult? = null
)

internal class SettingsViewModel(appVersion: String, private val access: FeatureAccess, private val settings: GameSettings) :
    BaseViewModel<SettingsUiState, UiMessage>(SettingsUiState(appVersion, access.enabled)) {

    init {
        viewModelScope.launch {
            settings.values.collect { prefs -> setState { copy(preferences = prefs) } }
        }
        viewModelScope.launch {
            access.premium.collect { premium -> setState { copy(premium = premium) } }
        }
    }

    fun edit(change: (GamePreferences) -> GamePreferences) {
        viewModelScope.launch {
            try {
                settings.update(change)
            } catch (_: IOException) {
                sendEffect(UiMessage(R.string.preference_error))
            }
        }
    }

    fun upgrade() = perform { access.authorize(AccessPoint.SettingsBanner) }

    fun restore() = perform {
        val result = access.restore()
        setState { copy(restore = result) }
    }

    private fun perform(action: suspend () -> Unit) {
        if (!access.enabled || currentState.busy) return
        setState { copy(busy = true, restore = null) }
        viewModelScope.launch {
            try {
                action()
            } finally {
                setState { copy(busy = false) }
            }
        }
    }
}
