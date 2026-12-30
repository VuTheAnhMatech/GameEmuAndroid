package com.vutheanh.gameemuandroid.ui.screen.skins

import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import com.vutheanh.gameemuandroid.domain.model.SkinLibrary
import com.vutheanh.gameemuandroid.domain.usecase.GameSkins
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.ui.common.BaseViewModel
import com.vutheanh.gameemuandroid.ui.common.UiMessage
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal data class SkinsUiState(
    val library: SkinLibrary = SkinLibrary(),
    val console: Console = Console.GBA,
    val favoritesOnly: Boolean = false,
    val importing: Boolean = false,
    val busy: Boolean = false,
    val appliedId: String? = null
)

internal class SkinsViewModel(private val skins: GameSkins, private val access: GameLibraryAccess) :
    BaseViewModel<SkinsUiState, UiMessage>(SkinsUiState()) {

    init {
        viewModelScope.launch {
            skins.library.collect { library -> setState { copy(library = library) } }
        }
    }

    fun badge(system: Console, position: Int) = access.skinBadge(system, position)
    fun system(console: Console) = setState { copy(console = console) }
    fun favorites(only: Boolean) = setState { copy(favoritesOnly = only) }
    fun prompt(show: Boolean) = setState { copy(importing = show) }
    fun favorite(id: String) = edit { skins.favorite(id) }
    fun remove(ids: Set<String>) = edit { skins.remove(ids) }
    fun consumeApplied() = setState { copy(appliedId = null) }
    fun apply(skin: ControllerSkin) = edit {
        val index = currentState.library.positions[skin.id] ?: return@edit
        if (!access.authorizeSkin(skin.system, index)) {
            sendEffect(UiMessage(R.string.pay_required))
            return@edit
        }
        // A catalog refresh while FlowKit was visible can move an item to a different tier.
        if (skins.library.first().positions[skin.id] != index) {
            sendEffect(UiMessage(R.string.skin_catalog_changed))
            return@edit
        }
        skins.apply(skin)
        val current = skins.library.first()
        setState { copy(library = current, appliedId = skin.id) }
    }

    private fun edit(action: suspend () -> Unit) {
        if (currentState.busy) return
        setState { copy(busy = true) }
        viewModelScope.launch {
            try {
                action()
            } catch (_: IOException) {
                sendEffect(UiMessage(R.string.preference_error))
            } finally {
                setState { copy(busy = false) }
            }
        }
    }
}
