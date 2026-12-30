package com.vutheanh.gameemuandroid.ui.screen.player

import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.model.GameCheat
import com.vutheanh.gameemuandroid.domain.model.GameSave
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.domain.usecase.GameLibrary
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.domain.usecase.OpenCartridgeUseCase
import com.vutheanh.gameemuandroid.domain.usecase.PlayerLaunch
import com.vutheanh.gameemuandroid.domain.usecase.PlayerTools
import com.vutheanh.gameemuandroid.domain.usecase.PreparePlayerUseCase
import com.vutheanh.gameemuandroid.domain.usecase.activeCodes
import com.vutheanh.gameemuandroid.core.model.Key
import com.vutheanh.gameemuandroid.emulator.PlayerOutput
import com.vutheanh.gameemuandroid.ui.common.BaseViewModel
import com.vutheanh.gameemuandroid.ui.common.UiMessage
import java.io.IOException
import kotlinx.coroutines.launch

internal class PlayerViewModel(
    openCartridge: OpenCartridgeUseCase,
    private val access: FeatureAccess,
    private val preparePlayer: PreparePlayerUseCase,
    private val games: GameLibrary,
    private val tools: PlayerTools,
    private val settings: GameSettings,
    sessions: PlayerSessionFactory
) : BaseViewModel<PlayerUiState, UiMessage>(PlayerUiState()) {
    private val owner = PlayerSessionOwner(sessions, openCartridge, viewModelScope, ::onEvent)
    private val session get() = owner.session
    val output: PlayerOutput get() = session

    fun park() = owner.park(currentState)

    private suspend fun allowedSpeed(rate: Int, current: Int = 1): Int {
        if (rate == 1 || rate == current || access.authorize(AccessPoint.FastForward)) return rate
        sendEffect(UiMessage(R.string.pay_required))
        return 1
    }

    private fun returnToGame(id: String) {
        perform(AccessPoint.Resume) {
            val before = currentState
            val latest = games.game(id)
            val prefs = settings.current().copy(
                touchPlayer = before.preferences.touchPlayer,
                padPlayer = before.preferences.padPlayer
            )
            val codes = tools.read(id, before.console)
            val rate = prefs.speedFor(before.console)
            val speed = allowedSpeed(rate, before.speed)
            if (before.codes != codes && !session.setCodes(codes.activeCodes())) {
                sendEffect(UiMessage(R.string.cheat_error))
                setState { copy(busy = false) }
                return@perform
            }
            session.setSpeed(speed)
            setState { copy(game = latest, preferences = prefs, speed = speed,
                codes = codes, busy = false, panel = PlayerPanel.Game) }
        }
    }

    private fun onEvent(event: CartridgeEvent) {
        when (event) {
            CartridgeEvent.OPENED -> setState {
                copy(playing = true, busy = false, console = session.console, panel = PlayerPanel.Game)
            }
            CartridgeEvent.INVALID -> fail(R.string.invalid_rom)
            CartridgeEvent.RESTORE_ERROR -> fail(R.string.load_error)
            CartridgeEvent.SAVED -> {
                sendEffect(UiMessage(R.string.saved))
                refresh()
            }
            CartridgeEvent.LOADED -> {
                sendEffect(UiMessage(R.string.loaded))
                setState { copy(panel = PlayerPanel.Game, busy = false) }
            }
            CartridgeEvent.SAVE_ERROR -> {
                sendEffect(UiMessage(R.string.save_error))
                if (!owner.awaitingCheckpoint) setState { copy(busy = false) }
            }
            CartridgeEvent.LOAD_ERROR -> {
                sendEffect(UiMessage(R.string.load_error))
                setState { copy(busy = false) }
            }
            CartridgeEvent.CHEAT_ERROR -> {
                sendEffect(UiMessage(R.string.cheat_error))
                setState { copy(codes = codes.map { it.copy(enabled = false) }) }
            }
            CartridgeEvent.AUDIO_ERROR -> sendEffect(UiMessage(R.string.audio_error))
        }
    }

    private fun fail(reason: Int) = setState {
        copy(playing = false, busy = false, failure = reason, panel = PlayerPanel.Game)
    }

    fun start(id: String, requestedSlot: Long?, restoring: Boolean) = owner.enter(
        open = { launchGame(id, requestedSlot, restoring) },
        resume = { returnToGame(id) }
    )

    private fun launchGame(id: String, requestedSlot: Long?, restoring: Boolean) {
        setState { copy(busy = true) }
        viewModelScope.launch {
            try {
                val (game, system, slot) = when (val launch = preparePlayer(id, requestedSlot, restoring)) {
                    PlayerLaunch.Denied -> return@launch fail(R.string.pay_required)
                    PlayerLaunch.MissingSave -> return@launch fail(R.string.load_error)
                    PlayerLaunch.LibraryUnavailable -> return@launch fail(R.string.library_error)
                    is PlayerLaunch.Ready -> launch
                }
                val codes = try {
                    tools.read(id, system)
                } catch (_: IOException) {
                    sendEffect(UiMessage(R.string.cheat_error))
                    emptyList()
                }
                val preferences = settings.current()
                val speed = allowedSpeed(preferences.speedFor(system))
                setState { copy(game = game, speed = speed, codes = codes, preferences = preferences) }
                session.setSpeed(speed)
                owner.open(id, slot, currentState)
            } catch (_: IOException) {
                fail(R.string.invalid_rom)
            }
        }
    }

    fun quickSave() = perform(AccessPoint.SaveState) { session.save(GameSave.QUICK_SLOT) }

    fun quickLoad() {
        if (currentState.game?.saves?.any { it.quick } == true) load(GameSave.QUICK_SLOT)
        else sendEffect(UiMessage(R.string.load_error))
    }

    private var holdRequest: Any? = null
    private var speedBoost = false

    fun holdSpeed(pressed: Boolean) {
        if (!pressed) {
            holdRequest = null
            if (speedBoost) session.setSpeed(currentState.speed)
            speedBoost = false
            return
        }
        if (!currentState.active || currentState.speed != 1 || holdRequest != null) return
        val request = Any()
        holdRequest = request
        viewModelScope.launch {
            val allowed = access.authorize(AccessPoint.FastForward)
            if (holdRequest !== request || !currentState.active) return@launch
            if (allowed) {
                speedBoost = true
                session.setSpeed(2)
            } else sendEffect(UiMessage(R.string.pay_required))
        }
    }

    fun pause() {
        if (!currentState.active) return
        setState { copy(panel = PlayerPanel.Pause, busy = true) }
        owner.pause(::refresh)
    }

    private fun refresh() {
        val game = currentState.game ?: return
        viewModelScope.launch {
            try {
                val updated = games.game(game.id)
                setState { copy(game = updated, busy = false) }
            } catch (_: IOException) {
                setState { copy(busy = false) }
                sendEffect(UiMessage(R.string.library_error))
            }
        }
    }

    fun panel(panel: PlayerPanel) {
        if (!currentState.busy && panel != PlayerPanel.Game) setState { copy(panel = panel) }
    }

    fun resume() = perform(AccessPoint.Resume) {
        setState { copy(panel = PlayerPanel.Game, busy = false) }
    }

    fun save() = perform(AccessPoint.SaveState) { game ->
        val slot = maxOf(1L, System.currentTimeMillis())
        session.save(generateSequence(slot) { it + 1 }.first { n -> game.saves.none { it.slot == n } })
    }

    fun load(slot: Long) = perform(AccessPoint.HistoryState) { session.load(slot) }

    fun speed(value: Int, resume: Boolean = false) = perform(if (value == 1) null else AccessPoint.FastForward) {
        if (!resume) {
            try {
                settings.setSpeed(currentState.console, value)
            } catch (_: IOException) {
                sendEffect(UiMessage(R.string.preference_error))
                setState { copy(busy = false) }
                return@perform
            }
        }
        session.setSpeed(value)
        setState { copy(speed = value, panel = if (resume) PlayerPanel.Game else PlayerPanel.Pause, busy = false) }
    }

    fun restart() = perform(AccessPoint.PlayingGame) { game ->
        setState { copy(playing = false, panel = PlayerPanel.Game, held = emptySet()) }
        try {
            owner.open(game.id, null, currentState)
        } catch (_: IOException) {
            fail(R.string.invalid_rom)
        }
    }

    fun editSave(slot: Long, label: String?) = perform(null) { game ->
        if (label == null) games.deleteSave(game.id, slot) else games.renameSave(game.id, slot, label)
        refresh()
    }

    fun hold(keys: Set<Key>) = perform(if (keys.isEmpty()) null else AccessPoint.HoldButtons) {
        session.hold(keys)
        setState { copy(held = keys, panel = PlayerPanel.Pause, busy = false) }
    }

    fun changeCheats(items: List<GameCheat>): Boolean {
        val state = currentState
        if (state.busy || state.panel != PlayerPanel.Cheats) return false
        if (!tools.valid(items, state.console)) {
            sendEffect(UiMessage(R.string.cheat_conflict))
            return false
        }
        val point = if (items.size > state.codes.size) AccessPoint.AddCheat else null
        perform(point) { game ->
            val before = state.codes.activeCodes()
            val after = items.activeCodes()
            try {
                if (before != after && !session.setCodes(after)) throw IOException()
                try {
                    tools.save(game.id, items, state.console)
                } catch (error: IOException) {
                    if (before != after) session.setCodes(before)
                    throw error
                }
                setState { copy(codes = items) }
            } catch (_: IOException) {
                sendEffect(UiMessage(R.string.cheat_error))
            } finally {
                setState { copy(busy = false) }
            }
        }
        return true
    }

    fun screenshot(destination: String? = null) = perform(AccessPoint.Screenshot) {
        try {
            val image = session.capture() ?: throw IOException()
            tools.screenshot(image, destination)
            sendEffect(UiMessage(R.string.screenshot_saved))
        } catch (_: IOException) {
            sendEffect(UiMessage(R.string.screenshot_error))
        } finally {
            setState { copy(busy = false) }
        }
    }

    fun quit() = perform(AccessPoint.Quit) {
        owner.close {
            setState { copy(playing = false, busy = false, finished = true, panel = PlayerPanel.Game) }
        }
    }

    private fun perform(point: AccessPoint?, action: suspend (LibraryGame) -> Unit) {
        val state = currentState
        val game = state.game ?: return
        if (!state.playing || state.busy) return
        setState { copy(busy = true) }
        viewModelScope.launch {
            try {
                if (point == null || access.authorize(point)) action(game)
                else {
                    sendEffect(UiMessage(R.string.pay_required))
                    setState { copy(busy = false) }
                }
            } catch (_: IOException) {
                sendEffect(UiMessage(R.string.save_error))
                setState { copy(busy = false) }
            }
        }
    }

    override fun onCleared() {
        owner.close()
    }
}
