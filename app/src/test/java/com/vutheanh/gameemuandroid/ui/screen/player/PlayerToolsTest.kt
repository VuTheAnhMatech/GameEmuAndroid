package com.vutheanh.gameemuandroid.ui.screen.player

import com.vutheanh.gameemuandroid.domain.model.CheatType
import com.vutheanh.gameemuandroid.domain.model.GameCheat
import com.vutheanh.gameemuandroid.domain.repository.PlayerToolsRepository
import com.vutheanh.gameemuandroid.domain.usecase.PlayerTools
import com.vutheanh.gameemuandroid.domain.usecase.activeCodes
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.core.model.Key
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class PlayerToolsTest {
    private val memory = mutableMapOf<String, List<GameCheat>>()
    private val tools = PlayerTools(object : PlayerToolsRepository {
        override suspend fun read(id: String) = memory[id].orEmpty()
        override suspend fun write(id: String, cheats: List<GameCheat>) { memory[id] = cheats }
        override suspend fun screenshot(png: ByteArray, destination: String?) = Unit
    })
    private val pixel = GameCheat("Test", CheatType.CodeBreaker, "86000002 03E0", true)

    @Test fun offersValidExamplesForAllEngines() {
        Console.entries.forEach { assertTrue(CheatType.forSystem(it).isNotEmpty()) }
        CheatType.entries.forEach { type ->
            assertEquals(type.name, type.example, type.normalize(type.example.lowercase()))
            assertNull(type.normalize(" "))
            assertNull(type.normalize(type.example + "!"))
        }
    }

    @Test fun normalizesPastedCodesWithoutJoiningInstructions() {
        assertEquals("82001000 00FF\n82001002 AAAA",
            CheatType.CodeBreaker.normalize("8200100000ff + 82001002 aaaa"))
        assertEquals("DF47-0915", CheatType.SnesGenie.normalize("df470915"))
        assertEquals("FF0100:0001", CheatType.GenesisReplay.normalize("ff0100 0001"))
        assertEquals("7E004201", CheatType.SnesReplay.normalize("7e0042:01"))
        assertNull(CheatType.CodeBreaker.normalize("82001000\n0001"))
    }

    @Test fun rejectsUnsupportedAndUnalignedWrites() {
        assertNull(CheatType.N64Shark.normalize("81800000 0001"))
        assertNull(CheatType.N64Shark.normalize("81000001 0001"))
        assertNull(CheatType.N64Shark.normalize("80000000 FFFF"))
        assertNull(CheatType.DsReplay.normalize("02000001 11223344"))
        assertNull(CheatType.DsReplay.normalize("02400000 11223344"))
        assertNull(CheatType.DsReplay.normalize("C2000000 000000FF"))
        assertNull(CheatType.CodeBreaker.normalize("82001001 0001"))
        assertNull(CheatType.CodeBreaker.normalize("42001000 0001"))
        assertNull(CheatType.GbShark.normalize("990100C0"))
        assertNull(CheatType.NesGenie.normalize("AAEAAA"))
    }

    @Test fun rejectsDuplicatesCrossSystemCodesAndEmptyNames() {
        assertFalse(tools.valid(listOf(pixel, pixel.copy(name = "Again")), Console.GBA))
        assertFalse(tools.valid(listOf(pixel), Console.DS))
        assertFalse(tools.valid(listOf(pixel.copy(name = " ")), Console.GBA))
    }

    @Test fun respectsTheGlobalInstructionLimit() {
        val full = pixel.copy(code = List(64) { pixel.code }.joinToString("\n"))
        assertTrue(tools.valid(listOf(full), Console.GBA))
        assertFalse(tools.valid(listOf(full, pixel), Console.GBA))
        assertNull(pixel.type.normalize(full.code + "\n" + pixel.code))
    }

    @Test fun keepsCodesPerGameAndOnlyAppliesEnabledLines() = runTest {
        val disabled = pixel.copy(code = "82000100 0001", enabled = false)
        tools.save("a", listOf(pixel, disabled), Console.GBA)
        assertEquals(listOf(pixel.code), tools.read("a", Console.GBA).activeCodes())
        assertTrue(tools.read("b", Console.GBA).isEmpty())
        assertTrue(tools.read("a", Console.NES).isEmpty())
        tools.save("a", emptyList(), Console.GBA)
        assertTrue(tools.read("a", Console.GBA).isEmpty())
    }

    @Test fun directionChangesReleaseOppositesAndKeepOtherButtons() {
        val selected = setOf(Key.UP, Key.A, Key.LEFT)
        assertEquals(setOf(Key.DOWN, Key.A, Key.LEFT), toggleButton(selected, Key.DOWN))
        assertEquals(setOf(Key.UP, Key.A, Key.RIGHT), toggleButton(selected, Key.RIGHT))
        assertEquals(setOf(Key.UP, Key.LEFT), toggleButton(selected, Key.A))
        assertEquals(selected + Key.R, toggleButton(selected, Key.R))
    }
}
