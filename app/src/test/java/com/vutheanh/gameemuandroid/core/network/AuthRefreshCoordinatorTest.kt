package com.vutheanh.gameemuandroid.core.network

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AuthRefreshCoordinatorTest {
    private class FakeTokenStore(
        override var accessToken: String?,
        override var refreshToken: String?
    ) : TokenStore {
        override fun save(accessToken: String?, refreshToken: String?) {
            this.accessToken = accessToken
            this.refreshToken = refreshToken
        }

        override fun clear() = save(null, null)
    }

    private class FakeRefreshApi(private val result: () -> TokenPairResponse) : TokenRefreshApi {
        var calls = 0

        override suspend fun refresh(request: RefreshRequest): TokenPairResponse {
            calls++
            return result()
        }
    }

    @Test fun keepsRefreshTokenWhenServerOmitsIt() = runBlocking {
        val store = FakeTokenStore("old-access", "refresh")
        val coordinator = AuthRefreshCoordinator(FakeRefreshApi { TokenPairResponse("new-access", null) }, store, SessionEvents())

        coordinator.refresh(staleAccessToken = "old-access")

        assertEquals("new-access", store.accessToken)
        assertEquals("refresh", store.refreshToken)
    }

    @Test fun concurrentRefreshesShareOneCall() = runBlocking {
        val store = FakeTokenStore("old-access", "refresh")
        val api = FakeRefreshApi { TokenPairResponse("new-access", "new-refresh") }
        val coordinator = AuthRefreshCoordinator(api, store, SessionEvents())

        val tokens = List(3) { async { coordinator.refresh(staleAccessToken = "old-access") } }.awaitAll()

        assertEquals(1, api.calls)
        assertTrue(tokens.all { it.accessToken == "new-access" })
    }

    @Test fun rejectedRefreshClearsCredentialsAndExpiresSession() = runBlocking {
        val store = FakeTokenStore("old-access", "refresh")
        val sessionEvents = SessionEvents()
        val coordinator = AuthRefreshCoordinator(
            FakeRefreshApi { throw HttpException(Response.error<Unit>(401, "".toResponseBody(null))) },
            store,
            sessionEvents
        )

        try {
            coordinator.refresh(staleAccessToken = "old-access")
            fail("Expected InvalidGrant")
        } catch (error: AuthRefreshError.InvalidGrant) {
            assertNull(store.accessToken)
            assertNull(store.refreshToken)
        }
        assertEquals(SessionEvent.Expired, sessionEvents.events.first())
    }

    @Test fun transientFailurePreservesCredentials() = runBlocking {
        val store = FakeTokenStore("old-access", "refresh")
        val coordinator = AuthRefreshCoordinator(
            FakeRefreshApi { throw HttpException(Response.error<Unit>(503, "".toResponseBody(null))) },
            store,
            SessionEvents()
        )

        try {
            coordinator.refresh(staleAccessToken = "old-access")
            fail("Expected NetworkError.Server")
        } catch (error: NetworkError.Server) {
            assertEquals("old-access", store.accessToken)
            assertEquals("refresh", store.refreshToken)
        }
    }
}
