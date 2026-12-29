package com.vutheanh.gameemuandroid.presentation

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Every string key must exist in every locale, as required by docs/contracts.md. */
class LocalizationKeysTest {
    private fun keys(locale: String): Set<String> =
        Regex("""<string name="([^"]+)"""")
            .findAll(File("src/main/res/$locale/strings.xml").readText())
            .map { it.groupValues[1] }
            .toSet()

    @Test fun vietnameseMatchesDefaultKeys() {
        assertEquals(keys("values"), keys("values-vi"))
    }
}
