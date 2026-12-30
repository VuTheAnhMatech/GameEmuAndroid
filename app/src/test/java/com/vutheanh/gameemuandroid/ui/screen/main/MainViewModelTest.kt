package com.vutheanh.gameemuandroid.ui.screen.main

import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.repository.GamePreferencesRepository
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    @Test
    fun startsOnHomeAndSwitchesTabs() = runTest {
        val preferences = object : GamePreferencesRepository {
            override val values = MutableStateFlow(GamePreferences())
            override suspend fun update(change: (GamePreferences) -> GamePreferences) {
                values.value = change(values.value)
            }
        }
        val settings = GameSettings(preferences)
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val model = MainViewModel(settings)
            assertEquals(MainTab.Home, model.uiState.value.tab)
            assertTrue(model.uiState.value.guiding)
            model.finishGuide()
            assertFalse(model.uiState.value.guiding)
            assertEquals(listOf(MainTab.Home, MainTab.Skins, MainTab.Browser), MainTab.entries)
            model.select(MainTab.Skins)
            assertEquals(MainTab.Skins, model.uiState.value.tab)
            model.select(MainTab.Browser)
            assertEquals(MainTab.Browser, model.uiState.value.tab)
            model.select(MainTab.Home)
            assertEquals(MainTab.Home, model.uiState.value.tab)
            val next = MainViewModel(settings)
            assertFalse(next.uiState.value.guiding)
            next.replay()
            assertTrue(next.uiState.value.guiding)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
