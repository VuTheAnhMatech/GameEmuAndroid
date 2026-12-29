package com.vutheanh.gameemuandroid.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalizationKeysTest {
    // Thêm chuỗi mới thì thêm vào mọi values-*/strings.xml, thiếu bản dịch thì test fail.
    private fun keys(folder: String): Set<String> =
        Regex("""<string name="([^"]+)"""").findAll(File("src/main/res/$folder/strings.xml").readText())
            .map { it.groupValues[1] }
            .toSet()

    @Test
    fun vietnameseHasEveryDefaultKey() {
        assertEquals(keys("values"), keys("values-vi"))
    }
}
