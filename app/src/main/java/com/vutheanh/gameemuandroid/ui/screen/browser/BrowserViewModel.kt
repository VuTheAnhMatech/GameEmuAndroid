package com.vutheanh.gameemuandroid.ui.screen.browser

import androidx.lifecycle.viewModelScope
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.BrowserVisit
import com.vutheanh.gameemuandroid.domain.model.DownloadPhase
import com.vutheanh.gameemuandroid.domain.model.GameDownload
import com.vutheanh.gameemuandroid.domain.usecase.BrowseGames
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import com.vutheanh.gameemuandroid.domain.usecase.browserDestination
import com.vutheanh.gameemuandroid.domain.usecase.webHost
import com.vutheanh.gameemuandroid.ui.common.BaseViewModel
import com.vutheanh.gameemuandroid.ui.common.UiMessage
import com.vutheanh.gameemuandroid.utils.downloadRequest
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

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

internal class BrowserViewModel(private val games: BrowseGames) :
    BaseViewModel<BrowserUiState, UiMessage>(BrowserUiState()) {
    private val imports = Channel<Unit>(Channel.CONFLATED)
    val libraryChanges = imports.receiveAsFlow()
    private val slots = Semaphore(2)
    private val jobs = mutableMapOf<String, Job>()

    init {
        viewModelScope.launch {
            games.history.collect { visits -> setState { copy(history = visits) } }
        }
    }

    fun panel(panel: BrowserPanel?) = setState { copy(panel = panel) }
    fun edit(text: String) = setState { copy(query = text.take(4096)) }
    fun start() = setState { copy(page = null, query = "", panel = null) }

    fun open(text: String) {
        val url = browserDestination(text)
        if (url == null) {
            sendEffect(UiMessage(R.string.browser_invalid))
            return
        }
        panel(null)
        val file = downloadRequest(url, null, -1)
        if (file != null) {
            offer(file)
            return
        }
        setState { copy(page = url, query = url, navigation = navigation + 1) }
    }

    fun current(url: String) {
        if (webHost(url) == null) return
        setState { if (page == null) this else copy(page = url, query = url) }
    }

    fun pauseHistory(paused: Boolean) = setState { copy(historyPaused = paused) }

    fun record(url: String, title: String?) {
        if (!currentState.historyPaused) historyChange { games.visit(url, title) }
    }
    fun remove(url: String?) = historyChange { games.remove(url) }

    private fun historyChange(change: suspend () -> Unit) {
        viewModelScope.launch {
            try { change() } catch (_: IOException) { sendEffect(UiMessage(R.string.browser_storage_error)) }
        }
    }

    fun offer(file: GameDownload?) {
        if (file == null) sendEffect(UiMessage(R.string.browser_unsupported))
        else if (currentState.pending == null && currentState.panel == null) setState { copy(pending = file) }
    }

    fun dismiss() = setState { copy(pending = null, query = page ?: query) }
    fun confirm(cookie: String?) {
        val request = currentState.pending ?: return
        setState { copy(pending = null, panel = BrowserPanel.Downloads, query = page.orEmpty()) }
        enqueue(request, cookie)
    }

    fun cancel(url: String) {
        if (currentState.downloads.any { it.request.url == url && it.cancellable }) {
            jobs[url]?.cancel()
            change(url) { it.copy(phase = DownloadPhase.Cancelled) }
        }
    }

    fun clearFinished() = setState { copy(downloads = downloads.filter(Transfer::active)) }

    private fun change(url: String, transform: (Transfer) -> Transfer) {
        setState {
            copy(downloads = downloads.map { if (it.request.url == url) transform(it) else it })
        }
    }

    fun retry(request: GameDownload, cookie: String?) {
        if (currentState.downloads.any { it.request == request && !it.active }) enqueue(request, cookie)
    }

    private fun enqueue(request: GameDownload, cookie: String?) {
        val url = request.url
        if (jobs[url]?.isCompleted == false) return
        jobs.entries.removeAll { it.value.isCompleted }
        setState {
            val rest = downloads.filterNot { it.request.url == url }
            copy(downloads = listOf(Transfer(request)) + rest.filter(Transfer::active) +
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
