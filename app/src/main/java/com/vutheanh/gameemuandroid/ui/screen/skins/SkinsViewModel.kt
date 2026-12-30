package com.vutheanh.gameemuandroid.ui.screen.skins

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import com.vutheanh.gameemuandroid.domain.model.SkinLibrary
import com.vutheanh.gameemuandroid.domain.usecase.GameSkins
import com.vutheanh.gameemuandroid.emulator.Console
import java.io.IOException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

internal data class SkinsUiState(
    val library: SkinLibrary = SkinLibrary(),
    val console: Console = Console.GBA,
    val favoritesOnly: Boolean = false,
    val importing: Boolean = false,
    val busy: Boolean = false,
    val appliedId: String? = null,
    val message: Int? = null
)

internal class SkinsViewModel(private val skins: GameSkins, private val access: GameLibraryAccess) : ViewModel() {
    private val state = MutableStateFlow(SkinsUiState())
    val uiState = state.asStateFlow()

    init {
        viewModelScope.launch {
            skins.library.collect { library -> state.update { it.copy(library = library) } }
        }
    }

    fun badge(system: Console, position: Int) = access.skinBadge(system, position)
    fun system(console: Console) = state.update { it.copy(console = console) }
    fun favorites(only: Boolean) = state.update { it.copy(favoritesOnly = only) }
    fun prompt(show: Boolean) = state.update { it.copy(importing = show) }
    fun dismiss() = state.update { it.copy(message = null) }
    fun favorite(id: String) = edit { skins.favorite(id) }
    fun remove(ids: Set<String>) = edit { skins.remove(ids) }
    fun consumeApplied() = state.update { it.copy(appliedId = null) }
    fun apply(skin: ControllerSkin) = edit {
        val index = state.value.library.positions[skin.id] ?: return@edit
        if (!access.authorizeSkin(skin.system, index)) {
            state.update { it.copy(message = R.string.pay_required) }
            return@edit
        }
        // A catalog refresh while FlowKit was visible can move an item to a different tier.
        if (skins.library.first().positions[skin.id] != index) {
            state.update { it.copy(message = R.string.skin_catalog_changed) }
            return@edit
        }
        skins.apply(skin)
        val current = skins.library.first()
        state.update { it.copy(library = current, appliedId = skin.id) }
    }

    private fun edit(action: suspend () -> Unit) {
        if (state.value.busy) return
        state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                action()
            } catch (_: IOException) {
                state.update { it.copy(message = R.string.preference_error) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }
}
