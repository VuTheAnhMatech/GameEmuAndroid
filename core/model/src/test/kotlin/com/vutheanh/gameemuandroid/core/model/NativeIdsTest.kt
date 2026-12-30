package com.vutheanh.gameemuandroid.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NativeIdsTest {
    @Test fun consoleIdsMatchPlayerSystem() {
        assertEquals(
            listOf("GBA", "NES", "SNES", "GENESIS", "GB", "DS", "N64"),
            (0..6).map { id -> Console.entries.single { it.id == id }.name }
        )
        for (console in Console.entries) {
            for (extension in console.formats) {
                assertEquals(console, Console.forExtension(extension.uppercase()))
            }
        }
        assertNull(Console.forExtension("zip"))
    }

    @Test fun keyIdsPreserveInputMaskAndLeaveAnalogBitsFree() {
        val names = listOf("B", "Y", "SELECT", "START", "UP", "DOWN", "LEFT", "RIGHT",
            "A", "X", "L", "R", "C_LEFT", "C_RIGHT")
        assertEquals(names.indices.toList(), Key.entries.map { it.id }.sorted())
        assertEquals(names, Key.entries.sortedBy { it.id }.map { it.name })
    }
}
