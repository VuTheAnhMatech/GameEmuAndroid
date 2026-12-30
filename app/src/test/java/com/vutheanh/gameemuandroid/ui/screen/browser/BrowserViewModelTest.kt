package com.vutheanh.gameemuandroid.ui.screen.browser

import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.*
import com.vutheanh.gameemuandroid.domain.repository.BrowserRepository
import com.vutheanh.gameemuandroid.domain.usecase.*
import com.vutheanh.gameemuandroid.utils.downloadRequest
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val game = GameDownload("https://games.test/demo.gba", "demo.gba")
    private val repo = FakeBrowser()
    private lateinit var model: BrowserViewModel

    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
        model = BrowserViewModel(BrowseGames(repo))
    }

    @After fun cleanup() = Dispatchers.resetMain()

    @Test fun invalidAddressEmitsAMessageWithoutChangingThePage() = runTest(dispatcher) {
        model.open("games.test")
        val before = model.uiState.value
        model.open("javascript:alert(1)")
        assertEquals(R.string.browser_invalid, model.effects.first().messageRes)
        assertEquals(before, model.uiState.value)
    }

    @Test fun addressesAndSearchAreHttpsOnly() {
        assertEquals("https://games.test:443/a%20b", browserDestination("http://games.test:443/a b"))
        assertEquals("https://games.test:443", browserDestination("games.test:443"))
        assertEquals("https://www.google.com/search?q=game+%26+test", browserDestination("game & test"))
        listOf("", "javascript:alert(1)", "file:///data/a", "intent://a", "https://user@host.test/",
            "https://games.test:65536", "content://store/gba", "data:text/plain,a", "//other.test").forEach {
            assertNull(it, browserDestination(it))
        }
    }

    @Test fun dispositionAndExtensionFiltering() {
        assertEquals("My Game.GBA", downloadRequest("https://games.test/get",
            "attachment; filename*=UTF-8''My%20Game.GBA", 100)?.filename)
        assertEquals("Pack.zip", downloadRequest(game.url, "attachment; filename=\"../Pack.zip\"", 2)?.filename)
        assertEquals("a+b.nes", downloadRequest("https://games.test/a+b.nes?id=2", null, -1)?.filename)
        assertNull(downloadRequest("https://games.test/dir/a.apk", null, 1))
        assertNull(downloadRequest("http://games.test/a.zip", null, 1))
    }

    @Test fun requiresConfirmationThenReportsAndRefreshesLibrary() = runTest(dispatcher) {
        model.open("games.test")
        model.open(game.url)
        runCurrent()
        assertEquals(game, model.uiState.value.pending)
        assertTrue(model.uiState.value.downloads.isEmpty())
        model.dismiss()
        assertEquals("https://games.test", model.uiState.value.page)
        model.open(game.url)
        model.confirm(null)
        runCurrent()
        assertEquals(DownloadPhase.Downloading, model.uiState.value.downloads.single().phase)
        repo.gate.complete(Unit)
        runCurrent()
        assertEquals(DownloadPhase.Complete, model.uiState.value.downloads.single().phase)
        assertEquals(1, model.uiState.value.downloads.single().report?.added)
        model.libraryChanges.first()
        model.clearFinished()
        assertTrue(model.uiState.value.downloads.isEmpty())
    }

    @Test fun queueLimitsConcurrencyAndSupportsCancellationAndRetry() = runTest(dispatcher) {
        for (i in 1..3) {
            model.panel(null)
            model.offer(game.copy(url = game.url + "?id=$i"))
            model.confirm(null)
        }
        runCurrent()
        val list = model.uiState.value.downloads
        assertEquals(2, list.count { it.phase == DownloadPhase.Downloading })
        assertEquals(DownloadPhase.Queued, list.first().phase)
        model.cancel(list.last().request.url)
        runCurrent()
        assertEquals(DownloadPhase.Cancelled, model.uiState.value.downloads.last().phase)
        assertEquals(DownloadPhase.Downloading, model.uiState.value.downloads.first().phase)
        repo.fail = true
        repo.gate.complete(Unit)
        runCurrent()
        assertEquals(DownloadPhase.Failed, model.uiState.value.downloads.first().phase)
        repo.fail = false
        model.retry(list.first().request, null)
        runCurrent()
        assertEquals(DownloadPhase.Complete, model.uiState.value.downloads.first().phase)
    }

    @Test fun pausingHistorySkipsNewVisitsAndKeepsEarlierOnes() = runTest(dispatcher) {
        model.record("https://one.test", null)
        model.pauseHistory(true)
        model.start()
        model.record("https://two.test", null)
        model.pauseHistory(false)
        model.record("https://three.test", null)
        runCurrent()
        assertEquals(listOf("one.test", "three.test"), repo.visits.map { it.title })
    }

    @Test fun omitsSensitiveVisits() = runTest(dispatcher) {
        model.record("https://example.test/?access_token=secret", "Private")
        model.record("https://example.test/#secret", "Private")
        model.record("https://example.test/games", null)
        runCurrent()
        assertEquals("example.test", repo.visits.single().title)
    }

    private class FakeBrowser : BrowserRepository {
        val gate = CompletableDeferred<Unit>()
        var fail = false
        val visits = mutableListOf<BrowserVisit>()
        override val history = flowOf(emptyList<BrowserVisit>())
        override suspend fun record(visit: BrowserVisit) { visits.add(visit) }
        override suspend fun remove(url: String?) = Unit
        override suspend fun download(request: GameDownload, cookie: String?,
            progress: (Long, Long) -> Unit, importing: () -> Unit): ImportReport {
            progress(70, 100)
            gate.await()
            if (fail) throw IOException()
            importing()
            return ImportReport(1)
        }
    }
}
