package com.vutheanh.gameemuandroid.ui.screen.home

import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.vutheanh.gameemuandroid.domain.model.GameCheat
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.domain.usecase.GameLibrary
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import com.vutheanh.gameemuandroid.domain.usecase.PlayerTools
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.ui.common.BaseViewModel
import com.vutheanh.gameemuandroid.ui.common.UiMessage
import java.io.IOException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class HomeUiState(
    val preferences: GamePreferences = GamePreferences(),
    val games: List<LibraryGame> = emptyList(),
    val loading: Boolean = true,
    val showUpgrade: Boolean = false,
    val console: Console? = null,
    val searching: Boolean = false,
    val query: String = "",
    val progress: Int = 0,
    val total: Int = 0,
    val error: Boolean = false,
    val report: ImportReport? = null,
    val cheatGame: String? = null,
    val codes: List<GameCheat> = emptyList(),
    val editing: Boolean = false
) {
    val results: List<LibraryGame> get() {
        val term = query.trim()
        if (console == null && term.isEmpty()) return games
        return games.filter { game ->
            val system = Console.forExtension(game.extension)
            (console == null || console == system) &&
                (term.isEmpty() || game.title.contains(term, true) || game.extension.contains(term, true) ||
                    system?.name?.contains(term, true) == true)
        }
    }
}

internal class HomeViewModel(
    private val library: GameLibrary, private val access: GameLibraryAccess, private val settings: GameSettings,
    private val tools: PlayerTools, private val features: FeatureAccess
) : BaseViewModel<HomeUiState, UiMessage>(HomeUiState()) {
    private val changes = Mutex()

    init {
        if (features.enabled) viewModelScope.launch {
            features.premium.collect { premium -> setState { copy(showUpgrade = !premium) } }
        }
        viewModelScope.launch {
            settings.values.collect { prefs -> setState { copy(preferences = prefs) } }
        }
    }

    fun onAppReturn() {
        val state = currentState
        if (state.showUpgrade && state.preferences.introComplete && !state.loading &&
            state.total == 0 && state.report == null && !state.editing) {
            viewModelScope.launch { features.authorize(AccessPoint.ResumeApp) }
        }
    }

    fun upgrade() {
        if (currentState.showUpgrade) viewModelScope.launch { features.authorize(AccessPoint.Upgrade) }
    }

    fun badge(game: LibraryGame) = access.badge(game.position)
    fun filter(console: Console?) = setState { copy(console = console) }
    fun search(query: String) = setState { copy(searching = true, query = query) }
    fun closeSearch() = setState { copy(searching = false, query = "") }
    fun reset() = setState { copy(console = null, searching = false, query = "") }
    fun dismiss() = setState { copy(report = null, error = false) }

    fun setSpeed(console: Console, rate: Int) = edit(R.string.preference_error) {
        settings.setSpeed(console, rate)
    }

    fun openCheats(game: LibraryGame) = edit(R.string.cheat_error) {
        val console = Console.forExtension(game.extension) ?: throw IOException()
        val codes = tools.read(game.id, console)
        setState { copy(cheatGame = game.id, codes = codes) }
    }

    fun closeCheats() = setState { copy(cheatGame = null, codes = emptyList()) }

    fun changeCheats(game: LibraryGame, items: List<GameCheat>): Boolean {
        val state = currentState
        val console = Console.forExtension(game.extension) ?: return false
        if (state.editing || state.cheatGame != game.id) return false
        if (!tools.valid(items, console)) {
            sendEffect(UiMessage(R.string.cheat_conflict))
            return false
        }
        edit(R.string.cheat_error) {
            if (items.size > state.codes.size && !features.authorize(AccessPoint.AddCheat)) {
                sendEffect(UiMessage(R.string.pay_required))
                return@edit
            }
            tools.save(game.id, items, console)
            setState { if (cheatGame == game.id) copy(codes = items) else this }
        }
        return true
    }

    private fun edit(error: Int, block: suspend () -> Unit) {
        if (currentState.editing) return
        setState { copy(editing = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (_: IOException) {
                sendEffect(UiMessage(error))
            } finally {
                setState { copy(editing = false) }
            }
        }
    }

    fun refresh() = change {}
    fun importFiles(sources: List<String>) = change {
        reset()
        val report = library.importFiles(sources) { index ->
            setState { copy(progress = index, total = sources.size) }
        }
        setState { copy(report = report) }
    }
    fun remove(ids: Set<String>) = change { library.remove(ids) }
    fun editSave(id: String, slot: Long, label: String?) = change {
        if (label == null) library.deleteSave(id, slot) else library.renameSave(id, slot, label)
    }

    private fun change(block: suspend () -> Unit) {
        viewModelScope.launch {
            changes.withLock {
                try {
                    block()
                    val games = library.games()
                    setState { copy(games = games) }
                } catch (_: IOException) {
                    setState { copy(error = true) }
                } finally {
                    setState { copy(loading = false, progress = 0, total = 0) }
                }
            }
        }
    }
}
