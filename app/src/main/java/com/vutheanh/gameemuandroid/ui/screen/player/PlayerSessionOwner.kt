package com.vutheanh.gameemuandroid.ui.screen.player

import com.vutheanh.gameemuandroid.domain.usecase.OpenCartridgeUseCase
import com.vutheanh.gameemuandroid.domain.usecase.activeCodes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class PlayerSessionOwner(
    sessions: PlayerSessionFactory,
    private val openCartridge: OpenCartridgeUseCase,
    private val scope: CoroutineScope,
    onEvent: (CartridgeEvent) -> Unit
) {
    private enum class Phase { New, Attached, Checkpointing, Parked, Failed, Closing, Closed }

    private var phase = Phase.New
    val session = sessions.create { event ->
        scope.launch {
            val terminal = event == CartridgeEvent.INVALID || event == CartridgeEvent.RESTORE_ERROR
            when (phase) {
                Phase.Attached -> Unit
                Phase.Checkpointing -> if (!terminal && event != CartridgeEvent.SAVE_ERROR) return@launch
                Phase.Parked, Phase.Closing -> if (event != CartridgeEvent.SAVE_ERROR) return@launch
                else -> return@launch
            }
            if (terminal) phase = Phase.Failed
            onEvent(event)
        }
    }

    val awaitingCheckpoint get() = phase == Phase.Checkpointing || phase == Phase.Closing

    fun enter(open: () -> Unit, resume: () -> Unit) {
        val action = when (phase) {
            Phase.New -> open
            Phase.Parked -> resume
            else -> return
        }
        phase = Phase.Attached
        action()
    }

    suspend fun open(id: String, slot: Long?, state: PlayerUiState) {
        val cart = openCartridge(id)
        if (phase != Phase.Attached) return
        val prefs = state.preferences
        session.open(cart.file, cart.digest, slot, state.codes.activeCodes(), prefs.touchPlayer - 1,
            prefs.padPlayer - 1) { openCartridge.remember(cart) }
    }

    fun pause(refresh: () -> Unit) {
        phase = Phase.Checkpointing
        session.setActive(false) {
            scope.launch {
                if (phase != Phase.Checkpointing) return@launch
                phase = Phase.Attached
                refresh()
            }
        }
    }

    fun park(state: PlayerUiState): Boolean {
        if (phase != Phase.Attached || state.panel != PlayerPanel.Pause || state.busy || !state.playing) return false
        phase = Phase.Parked
        session.setActive(false)
        return true
    }

    fun close(done: () -> Unit = {}) {
        if (phase == Phase.Closing || phase == Phase.Closed) return
        phase = Phase.Closing
        session.close {
            scope.launch {
                phase = Phase.Closed
                done()
            }
        }
    }
}
