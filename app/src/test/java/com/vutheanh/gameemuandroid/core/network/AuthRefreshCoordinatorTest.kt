package com.vutheanh.gameemuandroid.core.network

import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Url

class AuthRefreshCoordinatorTest {
    private interface Api {
        @GET("private") suspend fun fetch(): Response<ResponseBody>
        @PublicEndpoint @GET("public") suspend fun publicCall(): Response<ResponseBody>
        @GET suspend fun fetchUrl(@Url url: String): Response<ResponseBody>
    }

    private val store = object : TokenStore {
        var tokens: TokenPair? = TokenPair("old", "refresh")
        override fun read() = tokens
        override fun write(tokens: TokenPair?) { this.tokens = tokens }
    }
    private val sessions = SessionManager(store)
    private val server = MockWebServer()
    private val api = createRetrofit(ApiEnvironment.Dev(server.url("/").toString()), sessions)
        .create(Api::class.java)

    @After fun stop() = server.shutdown()

    private fun enqueue(code: Int, body: String = "") {
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))
    }

    private fun request(): RecordedRequest = checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))

    @Test fun refreshIsUnauthenticatedAndOnlyRetriesOnce() = runTest {
        enqueue(401)
        enqueue(200, """{"accessToken":"new"}""")
        enqueue(401)
        assertEquals(401, api.fetch().code())
        assertEquals("Bearer old", request().getHeader("Authorization"))
        val refresh = request()
        assertEquals("POST", refresh.method)
        assertEquals("/auth/refresh", refresh.path)
        assertNull(refresh.getHeader("Authorization"))
        assertEquals("""{"refreshToken":"refresh"}""", refresh.body.readUtf8())
        assertEquals("Bearer new", request().getHeader("Authorization"))
        assertEquals("refresh", store.tokens?.refreshToken)
        assertEquals(3, server.requestCount)
    }

    @Test fun concurrentUnauthorizedRequestsShareOneRefresh() = runTest {
        val calls = AtomicInteger()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.path == "/auth/refresh" -> {
                    calls.incrementAndGet()
                    MockResponse().setBody("""{"accessToken":"new","refreshToken":"rotated"}""")
                }
                request.getHeader("Authorization") == "Bearer new" -> MockResponse().setResponseCode(204)
                else -> MockResponse().setResponseCode(401)
            }
        }
        val codes = List(4) { async { api.fetch().code() } }.awaitAll()
        assertTrue(codes.all { it == 204 })
        assertEquals(1, calls.get())
        assertEquals("rotated", store.tokens?.refreshToken)
    }

    @Test fun publicAndForeignRequestsSkipAuthentication() = runTest {
        enqueue(401)
        assertEquals(401, api.publicCall().code())
        assertNull(request().getHeader("Authorization"))
        MockWebServer().use { other ->
            other.enqueue(MockResponse().setResponseCode(401))
            assertEquals(401, api.fetchUrl(other.url("/elsewhere").toString()).code())
            assertNull(other.takeRequest().getHeader("Authorization"))
        }
        assertEquals(1, server.requestCount)
    }

    @Test fun rejectionClearsSessionWhileTemporaryFailureKeepsIt() = runTest {
        enqueue(401)
        enqueue(503)
        assertEquals(401, api.fetch().code())
        assertEquals("old", store.tokens?.accessToken)
        enqueue(401)
        enqueue(401)
        assertEquals(401, api.fetch().code())
        assertNull(store.tokens)
        assertEquals(Unit, sessions.expired.first())
    }

    @Test fun staleRefreshCannotReopenOrReplaceSession() = runTest {
        val previous = checkNotNull(sessions.snapshot())
        sessions.signOut()
        assertNull(sessions.completeRefresh(previous, TokenPair("late", "old-refresh")))
        assertNull(store.tokens)
        sessions.signIn("other", "new-refresh")
        assertNull(sessions.completeRefresh(previous, null))
        assertEquals("other", store.tokens?.accessToken)
    }
}
