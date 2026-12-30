package com.vutheanh.gameemuandroid.ui.screen.player

import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.core.model.Key
import com.vutheanh.gameemuandroid.domain.model.GameCheat
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.model.LibraryGame

internal enum class PlayerPanel { Game, Pause, History, Speed, Restart, Cheats, Hold, Skins }

internal data class PlayerUiState(
    val game: LibraryGame? = null,
    val preferences: GamePreferences = GamePreferences(),
    val playing: Boolean = false,
    val console: Console = Console.GBA,
    val panel: PlayerPanel = PlayerPanel.Game,
    val speed: Int = 1,
    val codes: List<GameCheat> = emptyList(),
    val held: Set<Key> = emptySet(),
    val busy: Boolean = false,
    val failure: Int? = null,
    val finished: Boolean = false
) {
    val active get() = playing && panel == PlayerPanel.Game && !busy && !finished
}
