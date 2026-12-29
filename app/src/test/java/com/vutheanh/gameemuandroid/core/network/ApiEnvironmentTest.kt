package com.vutheanh.gameemuandroid.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiEnvironmentTest {
    @Test fun acceptsSafeCustomHttpsUrl() {
        assertEquals("api.example.com", ApiEnvironment.Custom("https://api.example.com").validatedBaseUrl()?.host)
    }

    @Test fun appendsTrailingSlashForRetrofit() {
        assertEquals("https://api.example.com/", ApiEnvironment.Custom("https://api.example.com").validatedBaseUrl().toString())
        assertEquals("https://api.example.com/v1/", ApiEnvironment.Custom("https://api.example.com/v1").validatedBaseUrl().toString())
        assertEquals("https://api.example.com/v1/", ApiEnvironment.Custom("https://api.example.com/v1/").validatedBaseUrl().toString())
    }

    @Test fun rejectsCredentialsQueryAndFragment() {
        assertNull(ApiEnvironment.Custom("https://user:pass@api.example.com").validatedBaseUrl())
        assertNull(ApiEnvironment.Custom("https://api.example.com?token=secret").validatedBaseUrl())
        assertNull(ApiEnvironment.Custom("https://api.example.com#fragment").validatedBaseUrl())
    }

    @Test fun stagingAndProductionRequireHttps() {
        assertNull(ApiEnvironment.Production("http://api.example.com").validatedBaseUrl())
        assertNull(ApiEnvironment.Staging("http://api.example.com").validatedBaseUrl())
        assertEquals("api.example.com", ApiEnvironment.Production("https://api.example.com").validatedBaseUrl()?.host)
        assertEquals("localhost", ApiEnvironment.Dev("http://localhost:8080").validatedBaseUrl()?.host)
    }

    @Test fun mapsFlavorNames() {
        assertEquals(ApiEnvironment.Production("https://a.b/"), ApiEnvironment.from("production", "https://a.b/"))
        assertEquals(ApiEnvironment.Custom("https://a.b/"), ApiEnvironment.from("unknown", "https://a.b/"))
    }
}
