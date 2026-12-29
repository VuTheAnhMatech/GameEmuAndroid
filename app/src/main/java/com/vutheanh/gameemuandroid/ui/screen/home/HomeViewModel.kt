package com.vutheanh.gameemuandroid.ui.screen.home

import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.domain.usecase.GameLibrary
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import com.vutheanh.gameemuandroid.emulator.Console
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

internal data class HomeUiState(
    val preferences: GamePreferences = GamePreferences(),
    val games: List<LibraryGame> = emptyList(),
    val loading: Boolean = true,
    val console: Console? = null,
    val searching: Boolean = false,
    val query: String = "",
    val progress: Int = 0,
    val total: Int = 0,
    val error: Boolean = false,
    val report: ImportReport? = null
) {
    val results get() = games.filter { game ->
        val term = query.trim()
        val system = Console.forExtension(game.extension)
        (console == null || console == system) &&
            (game.title.contains(term, true) || game.extension.contains(term, true) ||
                system?.name?.contains(term, true) == true)
    }
}

internal class HomeViewModel(private val library: GameLibrary, private val access: GameLibraryAccess, settings: GameSettings) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState = _uiState.asStateFlow()
    private val changes = Mutex()

    init {
        viewModelScope.launch {
            settings.values.collect { prefs -> _uiState.update { it.copy(preferences = prefs) } }
        }
    }

    fun badge(game: LibraryGame) = access.badge(game.position)
    fun filter(console: Console?) = _uiState.update { it.copy(console = console) }
    fun search(query: String) = _uiState.update { it.copy(searching = true, query = query) }
    fun closeSearch() = _uiState.update { it.copy(searching = false, query = "") }
    fun reset() = _uiState.update { it.copy(console = null, searching = false, query = "") }
    fun dismiss() = _uiState.update { it.copy(report = null, error = false) }

    fun refresh() = change {}
    fun importFiles(sources: List<String>) = change {
        reset()
        val report = library.importFiles(sources) { index ->
            _uiState.update { it.copy(progress = index, total = sources.size) }
        }
        _uiState.update { it.copy(report = report) }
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
                    _uiState.update { it.copy(games = games) }
                } catch (_: IOException) {
                    _uiState.update { it.copy(error = true) }
                } finally {
                    _uiState.update { it.copy(loading = false, progress = 0, total = 0) }
                }
            }
        }
    }
}
