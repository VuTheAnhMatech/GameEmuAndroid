package com.vutheanh.gameemuandroid.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlHelperTest {
    @Test
    fun webUrlAddsHttpsAndPreservesAnExplicitScheme() {
        assertEquals("https://example.com/path", UrlHelper.webUrl(" example.com/path ")?.toString())
        assertEquals("http://example.com", UrlHelper.webUrl("http://example.com")?.toString())
        assertEquals("https://localhost:8080/path", UrlHelper.webUrl("localhost:8080/path")?.toString())
        assertEquals("https://example.com:8443", UrlHelper.webUrl("example.com:8443")?.toString())
    }

    @Test
    fun webUrlRejectsEmptyHostsAndNonWebSchemes() {
        for (value in listOf("", "https://", "https:///path", "ftp://example.com", "javascript:alert(1)", "mailto:dev@example.com", "dev@example.com")) {
            assertNull(value, UrlHelper.webUrl(value))
        }
    }

    @Test
    fun webUrlIgnoresSchemesInsideTheQuery() {
        assertEquals(
            "https://example.com?next=https://other.example",
            UrlHelper.webUrl("example.com?next=https://other.example")?.toString()
        )
    }

    @Test
    fun phoneUrlNormalizesFormattingAndRejectsInvalidNumbers() {
        assertEquals("tel:+8428123456", UrlHelper.phoneUrl("+84 (28) 123-456")?.toString())
        assertNull(UrlHelper.phoneUrl("+"))
        assertNull(UrlHelper.phoneUrl("123+456"))
        assertNull(UrlHelper.phoneUrl("call 123"))
    }
}
