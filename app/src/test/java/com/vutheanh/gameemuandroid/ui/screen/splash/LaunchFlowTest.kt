package com.vutheanh.gameemuandroid.ui.screen.splash

import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.RestoreResult
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.repository.GamePreferencesRepository
import com.vutheanh.gameemuandroid.domain.repository.StartupRepository
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.domain.usecase.PrepareAppUseCase
import com.vutheanh.gameemuandroid.ui.screen.intro.IntroViewModel
import com.vutheanh.gameemuandroid.core.model.Console
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LaunchFlowTest {
    @Test fun introAfterIntroAndReopenAreDistinctAndDismissalDoesNotBlockNavigation() = runTest {
        val visited = mutableListOf<AccessPoint>()
        val startup = object : StartupRepository {
            var first = true
            override suspend fun awaitConfig() = Unit
            override suspend fun isFirstOpen() = first
            override suspend fun markOpened() { first = false }
        }
        val prepare = PrepareAppUseCase(startup)
        val settings = GameSettings(object : GamePreferencesRepository {
            override val values = MutableStateFlow(GamePreferences())
            override suspend fun update(change: (GamePreferences) -> GamePreferences) {
                values.value = change(values.value)
            }
        })
        val access = object : FeatureAccess {
            override val enabled = true
            override val premium = flowOf(false)
            override suspend fun authorize(point: AccessPoint): Boolean {
                visited.add(point)
                return false
            }
            override suspend fun restore() = RestoreResult.Unavailable
        }
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            assertTrue(SplashViewModel(prepare, access, settings).uiState.value.showIntro)
            assertFalse(startup.first)
            val intro = IntroViewModel(settings, access)
            intro.select(Console.N64)
            intro.finish()
            intro.finish()
            assertTrue(intro.uiState.value.done)
            assertEquals(Console.N64, settings.current().favorite)
            val reopen = SplashViewModel(prepare, access, settings).uiState.value
            assertTrue(reopen.isReady)
            assertFalse(reopen.showIntro)
            assertEquals(listOf(AccessPoint.Intro, AccessPoint.AfterIntro, AccessPoint.ReopenApp), visited)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
