package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import java.io.IOException

internal sealed interface PlayerLaunch {
    data class Ready(val game: LibraryGame, val console: Console, val slot: Long?) : PlayerLaunch
    data object Denied : PlayerLaunch
    data object MissingSave : PlayerLaunch
    data object LibraryUnavailable : PlayerLaunch
}

internal class PreparePlayerUseCase(
    private val games: GameLibrary,
    private val library: GameLibraryAccess,
    private val access: FeatureAccess
) {
    suspend operator fun invoke(id: String, requestedSlot: Long?, restoring: Boolean): PlayerLaunch {
        val game = try {
            games.game(id)
        } catch (_: IOException) {
            return PlayerLaunch.LibraryUnavailable
        }
        val slot = if (restoring) game.resumeSlot ?: requestedSlot else requestedSlot
        if (!library.authorize(game.position) || !access.authorize(AccessPoint.PlayingGame) ||
            (slot != null && !access.authorize(AccessPoint.HistoryState))) return PlayerLaunch.Denied
        if (slot != null && game.saves.none { it.slot == slot }) return PlayerLaunch.MissingSave
        val console = Console.forExtension(game.extension) ?: throw IOException("Unsupported cartridge")
        return PlayerLaunch.Ready(game, console, slot)
    }
}
