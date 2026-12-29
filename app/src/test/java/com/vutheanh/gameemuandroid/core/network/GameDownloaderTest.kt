package com.vutheanh.gameemuandroid.core.network

import com.vutheanh.gameemuandroid.domain.model.GameDownload
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class GameDownloaderTest {
    @get:Rule val tmp = TemporaryFolder()
    private val game = GameDownload("https://example.test/demo.gba", "demo.gba")

    private fun client(reply: (Request) -> Response.Builder) = GameDownloader(
        OkHttpClient.Builder().addInterceptor { chain ->
            reply(chain.request()).request(chain.request()).protocol(Protocol.HTTP_1_1).message("test").build()
        }.build()
    )

    private fun redirect(url: String) = Response.Builder().code(302)
        .header("Location", url).body("".toResponseBody())

    @Test fun redirectedDownloadReportsProgressAndDoesNotForwardCookies() = runTest {
        val requests = mutableListOf<Request>()
        val download = client { request ->
            requests.add(request)
            if (requests.size == 1) redirect("https://cdn.test/game")
            else Response.Builder().code(200).body("demo".toResponseBody())
        }
        val file = tmp.newFile()
        val events = mutableListOf<Pair<Long, Long>>()
        download.fetch(game, file, 5, "id=test") { bytes, size -> events.add(bytes to size) }
        assertEquals("demo", file.readText())
        assertEquals(4L to 4L, events.last())
        assertEquals("id=test", requests.first().header("Cookie"))
        assertNull(requests.last().header("Cookie"))
        assertEquals("cdn.test", requests.last().url.host)
    }

    @Test fun cancellationStopsTheUnderlyingCall() = runTest {
        val started = CompletableDeferred<Unit>()
        var stopped = false
        val download = GameDownloader(OkHttpClient.Builder().addInterceptor { chain ->
            started.complete(Unit)
            val end = System.nanoTime() + 3_000_000_000
            while (!chain.call().isCanceled() && System.nanoTime() < end) Thread.sleep(5)
            stopped = chain.call().isCanceled()
            throw IOException()
        }.build())
        val file = tmp.newFile()
        val job = launch(Dispatchers.Default) { download.fetch(game, file, 16, null) { _, _ -> } }
        started.await()
        job.cancelAndJoin()
        assertTrue(stopped)
        assertEquals(0L, file.length())
    }

    @Test fun rejectsDowngradesAndRedirectLoops() = runTest {
        for (target in listOf("http://other.test/", game.url)) {
            var calls = 0
            val download = client { calls++; redirect(target) }
            val problem = runCatching { download.fetch(game, tmp.newFile(), 4, null) { _, _ -> } }.exceptionOrNull()
            assertTrue(problem is IOException)
            assertEquals(if (target == game.url) 6 else 1, calls)
        }
    }

    @Test fun enforcesActualAndReportedLengthsEvenForStreamingResponses() = runTest {
        for ((size, data) in listOf(10L to "tiny", -1L to "large", 4L to "cut", -1L to "")) {
            val download = client {
                Response.Builder().code(200).body(object : ResponseBody() {
                    private val stream = Buffer().writeUtf8(data)
                    override fun contentLength() = size
                    override fun contentType() = null
                    override fun source() = stream
                })
            }
            val problem = runCatching { download.fetch(game, tmp.newFile(), 4, null) { _, _ -> } }.exceptionOrNull()
            assertTrue(problem is IOException)
        }
    }
}
