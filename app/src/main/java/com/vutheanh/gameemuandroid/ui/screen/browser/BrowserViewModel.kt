package com.vutheanh.gameemuandroid.ui.screen.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.BrowserVisit
import com.vutheanh.gameemuandroid.domain.model.DownloadPhase
import com.vutheanh.gameemuandroid.domain.model.GameDownload
import com.vutheanh.gameemuandroid.domain.usecase.BrowseGames
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import com.vutheanh.gameemuandroid.domain.usecase.browserDestination
import com.vutheanh.gameemuandroid.domain.usecase.webHost
import com.vutheanh.gameemuandroid.utils.downloadRequest
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.IOException

internal enum class BrowserPanel { History, Downloads }

internal data class Transfer(
    val request: GameDownload,
    val phase: DownloadPhase = DownloadPhase.Queued,
    val bytes: Long = 0,
    val total: Long = request.size,
    val report: ImportReport? = null
) {
    val cancellable get() = phase == DownloadPhase.Queued || phase == DownloadPhase.Downloading
    val active get() = cancellable || phase == DownloadPhase.Importing
}

internal data class BrowserUiState(
    val query: String = "",
    val page: String? = null,
    val navigation: Long = 0,
    val historyPaused: Boolean = false,
    val history: List<BrowserVisit> = emptyList(),
    val panel: BrowserPanel? = null,
    val pending: GameDownload? = null,
    val downloads: List<Transfer> = emptyList()
)

internal class BrowserViewModel(private val games: BrowseGames) : ViewModel() {
    private val state = MutableStateFlow(BrowserUiState())
    val uiState = state.asStateFlow()
    private val messages = Channel<Int>(Channel.BUFFERED)
    val notices = messages.receiveAsFlow()
    private val imports = Channel<Unit>(Channel.CONFLATED)
    val libraryChanges = imports.receiveAsFlow()
    private val slots = Semaphore(2)
    private val jobs = mutableMapOf<String, Job>()

    init {
        viewModelScope.launch {
            games.history.collect { visits -> state.update { it.copy(history = visits) } }
        }
    }

    fun panel(panel: BrowserPanel?) = state.update { it.copy(panel = panel) }
    fun edit(text: String) = state.update { it.copy(query = text.take(4096)) }
    fun start() = state.update { it.copy(page = null, query = "", panel = null) }

    fun open(text: String) {
        val url = browserDestination(text)
        if (url == null) {
            messages.trySend(R.string.browser_invalid)
            return
        }
        panel(null)
        val file = downloadRequest(url, null, -1)
        if (file != null) {
            offer(file)
            return
        }
        state.update { it.copy(page = url, query = url, navigation = it.navigation + 1) }
    }

    fun current(url: String) {
        if (webHost(url) == null) return
        state.update { if (it.page == null) it else it.copy(page = url, query = url) }
    }

    fun pauseHistory(paused: Boolean) = state.update { it.copy(historyPaused = paused) }

    fun record(url: String, title: String?) {
        if (!state.value.historyPaused) historyChange { games.visit(url, title) }
    }
    fun remove(url: String?) = historyChange { games.remove(url) }

    private fun historyChange(change: suspend () -> Unit) {
        viewModelScope.launch {
            try { change() } catch (_: IOException) { messages.trySend(R.string.browser_storage_error) }
        }
    }

    fun offer(file: GameDownload?) {
        if (file == null) messages.trySend(R.string.browser_unsupported)
        else if (state.value.pending == null && state.value.panel == null) state.update { it.copy(pending = file) }
    }

    fun dismiss() = state.update { it.copy(pending = null, query = it.page ?: it.query) }
    fun confirm(cookie: String?) {
        val request = state.value.pending ?: return
        state.update { it.copy(pending = null, panel = BrowserPanel.Downloads, query = it.page.orEmpty()) }
        enqueue(request, cookie)
    }

    fun cancel(url: String) {
        if (state.value.downloads.any { it.request.url == url && it.cancellable }) {
            jobs[url]?.cancel()
            change(url) { it.copy(phase = DownloadPhase.Cancelled) }
        }
    }

    fun clearFinished() = state.update { it.copy(downloads = it.downloads.filter(Transfer::active)) }

    private fun change(url: String, transform: (Transfer) -> Transfer) {
        state.update { s ->
            s.copy(downloads = s.downloads.map { if (it.request.url == url) transform(it) else it })
        }
    }

    fun retry(request: GameDownload, cookie: String?) {
        if (state.value.downloads.any { it.request == request && !it.active }) enqueue(request, cookie)
    }

    private fun enqueue(request: GameDownload, cookie: String?) {
        val url = request.url
        if (jobs[url]?.isCompleted == false) return
        jobs.entries.removeAll { it.value.isCompleted }
        state.update { s ->
            val rest = s.downloads.filterNot { it.request.url == url }
            s.copy(downloads = listOf(Transfer(request)) + rest.filter(Transfer::active) +
                rest.filterNot(Transfer::active).take(29))
        }
        jobs[url] = viewModelScope.launch {
            slots.withPermit {
                change(url) { it.copy(phase = DownloadPhase.Downloading) }
                try {
                    val report = games.download(request, cookie, { bytes, total ->
                        change(url) { it.copy(bytes = bytes, total = total) }
                    }, {
                        change(url) { it.copy(phase = DownloadPhase.Importing) }
                    })
                    val phase = if (report.added + report.duplicates > 0) DownloadPhase.Complete
                        else DownloadPhase.Failed
                    change(url) { it.copy(phase = phase, report = report) }
                    if (report.added > 0) imports.trySend(Unit)
                } catch (error: Exception) {
                    ensureActive()
                    if (error !is IOException && error !is IllegalArgumentException && error !is SecurityException) {
                        throw error
                    }
                    change(url) { it.copy(phase = DownloadPhase.Failed) }
                }
            }
        }
    }
}
