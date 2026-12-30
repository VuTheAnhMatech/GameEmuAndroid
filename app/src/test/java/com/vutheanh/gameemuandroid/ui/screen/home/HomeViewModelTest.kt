package com.vutheanh.gameemuandroid.ui.screen.home

import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.core.model.Console
import org.junit.Assert.*
import org.junit.Test

class HomeViewModelTest {
    private val first = LibraryGame("a", "Sky", "gba", 512, 1, 0, emptyList())
    private val second = first.copy(id = "b", extension = "nds", position = 2)
    private val state = HomeUiState(games = listOf(first, second))

    @Test fun combinesSystemAndQueryWithoutChangingTheLibraryPosition() {
        val filter = state.copy(console = Console.DS, query = "  sKY ")
        assertEquals(listOf(second), filter.results)
        assertEquals(2, filter.results.single().position)
        assertTrue(filter.copy(query = "gba").results.isEmpty())
        assertEquals(listOf(second), state.copy(query = "nds").results)
        assertSame(state.games, state.results)
    }
}
