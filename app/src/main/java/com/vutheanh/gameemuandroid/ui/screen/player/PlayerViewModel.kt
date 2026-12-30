package com.vutheanh.gameemuandroid.ui.screen.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.vutheanh.gameemuandroid.domain.model.GameCheat
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.model.GameSave
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.domain.usecase.GameLibrary
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.domain.usecase.OpenCartridgeUseCase
import com.vutheanh.gameemuandroid.domain.usecase.PlayerTools
import com.vutheanh.gameemuandroid.domain.usecase.activeCodes
import com.vutheanh.gameemuandroid.emulator.Console
import com.vutheanh.gameemuandroid.emulator.Key
import com.vutheanh.gameemuandroid.ui.components.CartridgeEvent
import com.vutheanh.gameemuandroid.ui.components.PlayerSessionFactory
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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

internal class PlayerViewModel(
    private val openCartridge: OpenCartridgeUseCase,
    private val access: FeatureAccess,
    private val library: GameLibraryAccess,
    private val games: GameLibrary,
    private val tools: PlayerTools,
    private val settings: GameSettings,
    sessions: PlayerSessionFactory
) : ViewModel() {
    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState = _uiState.asStateFlow()
    private val messages = Channel<Int>(Channel.BUFFERED)
    val effects = messages.receiveAsFlow()
    val session = sessions.create { event -> viewModelScope.launch { onEvent(event) } }
    private var started = false
    private var parked = false

    // This ViewModel stays attached to its saved Player entry. No second native owner.
    fun park(): Boolean {
        val state = uiState.value
        if (state.panel != PlayerPanel.Pause || state.busy || !state.playing) return false
        parked = true
        session.setActive(false)
        return true
    }

    private suspend fun allowedSpeed(rate: Int, current: Int = 1): Int {
        if (rate == 1 || rate == current || access.authorize(AccessPoint.FastForward)) return rate
        messages.trySend(R.string.pay_required)
        return 1
    }

    private fun returnToGame(id: String) {
        parked = false
        perform(AccessPoint.Resume) {
            val before = uiState.value
            val latest = games.game(id)
            val prefs = settings.current()
            val codes = tools.read(id, before.console)
            val rate = prefs.speedFor(before.console)
            val speed = allowedSpeed(rate, before.speed)
            if (before.codes != codes && !session.setCodes(codes.activeCodes())) {
                messages.trySend(R.string.cheat_error)
                _uiState.update { it.copy(busy = false) }
                return@perform
            }
            session.setSpeed(speed)
            _uiState.update { it.copy(game = latest, preferences = prefs, speed = speed,
                codes = codes, busy = false, panel = PlayerPanel.Game) }
        }
    }

    private fun onEvent(event: CartridgeEvent) {
        when (event) {
            CartridgeEvent.OPENED -> _uiState.update {
                it.copy(playing = true, busy = false, console = session.console, panel = PlayerPanel.Game)
            }
            CartridgeEvent.INVALID -> fail(R.string.invalid_rom)
            CartridgeEvent.RESTORE_ERROR -> fail(R.string.load_error)
            CartridgeEvent.SAVED -> {
                messages.trySend(R.string.saved)
                refresh()
            }
            CartridgeEvent.LOADED -> {
                messages.trySend(R.string.loaded)
                _uiState.update { it.copy(panel = PlayerPanel.Game, busy = false) }
            }
            CartridgeEvent.SAVE_ERROR -> {
                messages.trySend(R.string.save_error)
                _uiState.update { it.copy(busy = false) }
            }
            CartridgeEvent.LOAD_ERROR -> {
                messages.trySend(R.string.load_error)
                _uiState.update { it.copy(busy = false) }
            }
            CartridgeEvent.CHEAT_ERROR -> {
                messages.trySend(R.string.cheat_error)
                _uiState.update { s -> s.copy(codes = s.codes.map { it.copy(enabled = false) }) }
            }
            CartridgeEvent.AUDIO_ERROR -> messages.trySend(R.string.audio_error)
        }
    }

    private fun fail(reason: Int) = _uiState.update {
        it.copy(playing = false, busy = false, failure = reason, panel = PlayerPanel.Game)
    }

    fun start(id: String, requestedSlot: Long?, restoring: Boolean) {
        if (parked) return returnToGame(id)
        if (started) return
        started = true
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val game = games.game(id)
                val slot = if (restoring) game.resumeSlot ?: requestedSlot else requestedSlot
                if (!library.authorize(game.position) || !access.authorize(AccessPoint.PlayingGame) ||
                    (slot != null && !access.authorize(AccessPoint.HistoryState))) {
                    fail(R.string.pay_required)
                    return@launch
                }
                if (slot != null && game.saves.none { it.slot == slot }) {
                    fail(R.string.load_error)
                    return@launch
                }
                val system = Console.forExtension(game.extension) ?: throw IOException()
                val codes = try {
                    tools.read(id, system)
                } catch (_: IOException) {
                    messages.trySend(R.string.cheat_error)
                    emptyList()
                }
                val preferences = settings.current()
                val speed = allowedSpeed(preferences.speedFor(system))
                _uiState.update { it.copy(game = game, speed = speed, codes = codes, preferences = preferences) }
                session.setSpeed(speed)
                open(id, slot)
            } catch (_: IOException) {
                fail(R.string.invalid_rom)
            }
        }
    }

    private suspend fun open(id: String, slot: Long?) {
        val cart = openCartridge(id)
        val state = uiState.value
        val prefs = state.preferences
        session.open(cart.file, cart.digest, slot, state.codes.activeCodes(), prefs.touchPlayer - 1,
            prefs.padPlayer - 1) { openCartridge.remember(cart) }
    }

    fun quickSave() = perform(AccessPoint.SaveState) { session.save(GameSave.QUICK_SLOT) }

    fun quickLoad() {
        if (_uiState.value.game?.saves?.any { it.quick } == true) load(GameSave.QUICK_SLOT)
        else messages.trySend(R.string.load_error)
    }

    private var holdRequest: Any? = null
    private var speedBoost = false

    fun holdSpeed(pressed: Boolean) {
        if (!pressed) {
            holdRequest = null
            if (speedBoost) session.setSpeed(_uiState.value.speed)
            speedBoost = false
            return
        }
        if (!_uiState.value.active || _uiState.value.speed != 1 || holdRequest != null) return
        val request = Any()
        holdRequest = request
        viewModelScope.launch {
            val allowed = access.authorize(AccessPoint.FastForward)
            if (holdRequest !== request || !_uiState.value.active) return@launch
            if (allowed) {
                speedBoost = true
                session.setSpeed(2)
            } else messages.trySend(R.string.pay_required)
        }
    }

    fun pause() {
        if (!_uiState.value.active) return
        _uiState.update { it.copy(panel = PlayerPanel.Pause, busy = true) }
        // Read the history only after the engine has committed its automatic checkpoint.
        session.setActive(false) { refresh() }
    }

    private fun refresh() {
        val game = _uiState.value.game ?: return
        viewModelScope.launch {
            try {
                val updated = games.game(game.id)
                _uiState.update { it.copy(game = updated, busy = false) }
            } catch (_: IOException) {
                _uiState.update { it.copy(busy = false) }
                messages.trySend(R.string.library_error)
            }
        }
    }

    fun panel(panel: PlayerPanel) {
        if (!_uiState.value.busy && panel != PlayerPanel.Game) _uiState.update { it.copy(panel = panel) }
    }

    fun resume() = perform(AccessPoint.Resume) {
        _uiState.update { it.copy(panel = PlayerPanel.Game, busy = false) }
    }

    fun save() = perform(AccessPoint.SaveState) { game ->
        val slot = maxOf(1L, System.currentTimeMillis())
        session.save(generateSequence(slot) { it + 1 }.first { n -> game.saves.none { it.slot == n } })
    }

    fun load(slot: Long) = perform(AccessPoint.HistoryState) { session.load(slot) }

    fun speed(value: Int, resume: Boolean = false) = perform(if (value == 1) null else AccessPoint.FastForward) {
        if (!resume) {
            try {
                settings.setSpeed(uiState.value.console, value)
            } catch (_: IOException) {
                messages.trySend(R.string.preference_error)
                _uiState.update { it.copy(busy = false) }
                return@perform
            }
        }
        session.setSpeed(value)
        _uiState.update { it.copy(speed = value, panel = if (resume) PlayerPanel.Game else PlayerPanel.Pause, busy = false) }
    }

    fun restart() = perform(AccessPoint.PlayingGame) { game ->
        _uiState.update { it.copy(playing = false, panel = PlayerPanel.Game, held = emptySet()) }
        try {
            open(game.id, null)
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
        _uiState.update { it.copy(held = keys, panel = PlayerPanel.Pause, busy = false) }
    }

    fun changeCheats(items: List<GameCheat>): Boolean {
        val state = uiState.value
        if (state.busy || state.panel != PlayerPanel.Cheats) return false
        if (!tools.valid(items, state.console)) {
            messages.trySend(R.string.cheat_conflict)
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
                _uiState.update { it.copy(codes = items) }
            } catch (_: IOException) {
                messages.trySend(R.string.cheat_error)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
        return true
    }

    fun screenshot(destination: String? = null) = perform(AccessPoint.Screenshot) {
        try {
            val image = session.capture() ?: throw IOException()
            tools.screenshot(image, destination)
            messages.trySend(R.string.screenshot_saved)
        } catch (_: IOException) {
            messages.trySend(R.string.screenshot_error)
        } finally {
            _uiState.update { it.copy(busy = false) }
        }
    }

    fun quit() = perform(AccessPoint.Quit) {
        session.close {
            viewModelScope.launch {
                _uiState.update { it.copy(playing = false, busy = false, finished = true, panel = PlayerPanel.Game) }
            }
        }
    }

    private fun perform(point: AccessPoint?, action: suspend (LibraryGame) -> Unit) {
        val state = _uiState.value
        val game = state.game ?: return
        if (!state.playing || state.busy) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                if (point == null || access.authorize(point)) action(game)
                else {
                    messages.trySend(R.string.pay_required)
                    _uiState.update { it.copy(busy = false) }
                }
            } catch (_: IOException) {
                messages.trySend(R.string.save_error)
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    override fun onCleared() {
        session.close()
        messages.close()
    }
}
