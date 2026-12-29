package com.vutheanh.gameemuandroid.ui.screen.settings

import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import java.io.IOException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.RestoreResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class SettingsUiState(
    val appVersion: String,
    val enabled: Boolean,
    val preferences: GamePreferences = GamePreferences(),
    val saveError: Boolean = false,
    val premium: Boolean = false,
    val busy: Boolean = false,
    val restore: RestoreResult? = null
)

internal class SettingsViewModel(appVersion: String, private val access: FeatureAccess, private val settings: GameSettings) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState(appVersion, access.enabled))
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settings.values.collect { prefs -> _uiState.update { it.copy(preferences = prefs) } }
        }
        viewModelScope.launch {
            access.premium.collect { premium -> _uiState.update { it.copy(premium = premium) } }
        }
    }

    fun edit(change: (GamePreferences) -> GamePreferences) {
        viewModelScope.launch {
            try {
                settings.update(change)
            } catch (_: IOException) {
                _uiState.update { it.copy(saveError = true) }
            }
        }
    }

    fun dismissError() = _uiState.update { it.copy(saveError = false) }

    fun upgrade() = perform { access.authorize(AccessPoint.SettingsBanner) }

    fun restore() = perform {
        val result = access.restore()
        _uiState.update { it.copy(restore = result) }
    }

    private fun perform(action: suspend () -> Unit) {
        if (!access.enabled || uiState.value.busy) return
        _uiState.update { it.copy(busy = true, restore = null) }
        viewModelScope.launch {
            try {
                action()
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }
}
