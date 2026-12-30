package com.vutheanh.gameemuandroid.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.model.playerName
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.core.model.Console
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GameSettingsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun startupFlagsAndProfileAreIndependent() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "app.preferences_pb") }
        val startup = AppPreferences(store)
        startup.setFirstOpen(false)
        val settings = GameSettings(StoredGamePreferences(store))
        assertEquals(GamePreferences(), settings.current())
        settings.finishIntro(Console.N64)
        assertFalse(settings.current().guideComplete)
        settings.update { it.copy(name = " An 🎮 ", avatar = 20, touchPlayer = 2, padPlayer = 4, opacity = 0,
            respectSilent = true, buttonHaptics = false, stickHaptics = false) }
        settings.finishGuide()
        val next = GameSettings(StoredGamePreferences(store)).current()
        assertEquals(GamePreferences("An 🎮", 20, 2, 4, 0, true, false, false, Console.N64, true, true), next)
        assertFalse(startup.firstOpen.first())
    }

    @Test fun speedPersistsPerSystemIncludingUnlimitedAndSharedGameBoy() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "app.preferences_pb") }
        val settings = GameSettings(StoredGamePreferences(store))
        settings.setSpeed(Console.GBA, 0)
        settings.setSpeed(requireNotNull(Console.forExtension("gbc")), 4)
        settings.finishGuide()
        val saved = GameSettings(StoredGamePreferences(store)).current()
        assertEquals(0, saved.speedFor(Console.GBA))
        assertEquals(4, saved.speedFor(requireNotNull(Console.forExtension("gb"))))
        assertEquals(1, saved.speedFor(Console.NES))
        settings.setSpeed(Console.GBA, 1)
        assertEquals(1, settings.current().speedFor(Console.GBA))
        assertEquals(4, settings.current().speedFor(Console.GB))
    }

    @Test fun invalidSpeedsFallBackToNormal() {
        val invalid = GamePreferences(speeds = mapOf(Console.GBA to -1, Console.NES to 5))
        assertEquals(1, invalid.speedFor(Console.GBA))
        assertEquals(GamePreferences(), invalid.checked())
    }

    @Test fun limitsNamesByCodePointAndRejectsControlCharacters() {
        val limit = "🎮".repeat(24)
        assertEquals(limit, playerName(limit))
        listOf(limit + "a", " ", "\u200b", "An\nB", "A\u202eB").forEach { assertNull(playerName(it)) }
    }

    @Test fun invalidPreferencesUseSafeSlotsAndOpacity() {
        assertEquals(GamePreferences(opacity = 100), GamePreferences(" ", 21, -1, 5, 101).checked())
        assertEquals(0, GamePreferences(opacity = -1).checked().opacity)
    }
}
