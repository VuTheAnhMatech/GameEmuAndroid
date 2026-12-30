package com.vutheanh.gameemuandroid.core.network

import com.vutheanh.gameemuandroid.domain.model.GameDownload
import com.vutheanh.gameemuandroid.domain.usecase.webHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.ensureActive
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

// Never share API interceptors or credentials with websites.
internal class GameDownloader(
    private val calls: Call.Factory = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .readTimeout(45, TimeUnit.SECONDS)
        .build(),
    private val allowRedirects: Boolean = true,
    userAgent: () -> String? = { null }
) {
    private val browserAgent by lazy(userAgent)

    suspend fun fetch(
        game: GameDownload, target: File, limit: Long, cookie: String?,
        progress: (Long, Long) -> Unit
    ) {
        var url = game.url
        repeat(6) { hop ->
            if (webHost(url) == null) throw IOException()
            val request = Request.Builder().url(url).apply {
                browserAgent?.let { header("User-Agent", it) }
                if (hop == 0 && !cookie.isNullOrBlank()) header("Cookie", cookie)
            }.build()
            val call = calls.newCall(request)
            // A socket closed by cancel() can throw IOException after await was
            // cancelled. Keep that late failure from replacing the cancellation.
            val next = supervisorScope {
                val work = async(Dispatchers.IO) {
                    call.execute().use { response ->
                        if (response.isRedirect) {
                            if (!allowRedirects) throw IOException("Unexpected redirect")
                            val location = response.header("Location") ?: throw IOException()
                            request.url.resolve(location)?.toString() ?: throw IOException()
                        } else {
                            response.writeFile(target, limit, progress) { ensureActive() }
                            null
                        }
                    }
                }
                // Cancelling await also interrupts a blocked socket read.
                try {
                    work.await()
                } catch (cancelled: CancellationException) {
                    call.cancel()
                    throw cancelled
                }
            }
            url = next ?: return
        }
        throw IOException()
    }

    private fun Response.writeFile(
        target: File, limit: Long, progress: (Long, Long) -> Unit, checkActive: () -> Unit
    ) {
        if (code != 200) throw IOException()
        val body = body ?: throw IOException()
        val total = body.contentLength()
        if (total > limit || total == 0L || body.contentType()?.subtype == "html") throw IOException()
        val buffer = ByteArray(65536)
        var bytes = 0L
        var lastUpdate = 0L
        progress(0, total)
        target.outputStream().use { output ->
            val input = body.byteStream()
            while (true) {
                checkActive()
                val count = input.read(buffer)
                if (count < 0) break
                bytes += count
                if (bytes > limit) throw IOException()
                output.write(buffer, 0, count)
                val now = System.nanoTime()
                if (now - lastUpdate >= 100_000_000) {
                    progress(bytes, total)
                    lastUpdate = now
                }
            }
        }
        if (bytes == 0L || (total >= 0 && bytes != total)) throw IOException()
        progress(bytes, bytes)
    }
}
