package com.vutheanh.gameemuandroid.ui.screen.player

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.vutheanh.gameemuandroid.domain.model.Cartridge
import com.vutheanh.gameemuandroid.domain.model.GameCheat
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.model.GameSave
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.domain.repository.CartridgeRepository
import com.vutheanh.gameemuandroid.domain.repository.GamePreferencesRepository
import com.vutheanh.gameemuandroid.domain.repository.PlayerToolsRepository
import com.vutheanh.gameemuandroid.domain.usecase.GameLibrary
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import com.vutheanh.gameemuandroid.domain.usecase.OpenCartridgeUseCase
import com.vutheanh.gameemuandroid.domain.usecase.PlayerTools
import com.vutheanh.gameemuandroid.domain.usecase.PreparePlayerUseCase
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {
    @Test fun repeatedStartOpensOnceAndRemembersOnlyAfterAcceptance() = playerTest {
        val model = player()
        model.start(game.id, null, false)
        model.start(game.id, null, true)
        assertEquals(listOf(null), session.opened)
        assertEquals(1 to 3, session.ports)
        assertTrue(model.uiState.value.busy)
        assertTrue(remembered.isEmpty())
        session.accept()
        assertEquals(listOf(cart), remembered)
        assertEquals(Console.NES, model.uiState.value.console)
        assertTrue(model.uiState.value.active)
        assertFalse(model.park())
    }

    @Test fun pauseWaitsForCheckpointAndParkedEntryResumesWithoutOpeningAgain() = playerTest {
        val model = playing()
        model.pause()
        assertEquals(listOf(false), session.active)
        assertFalse(model.uiState.value.active)
        assertFalse(model.park())
        assertEquals(1, lookups)
        saves(0)
        session.paused()
        assertEquals(0L, model.uiState.value.game?.resumeSlot)
        assertTrue(model.park())
        assertFalse(model.park())
        assertEquals(0, session.closes)
        model.start(game.id, null, true)
        assertEquals(listOf(AccessPoint.PlayingGame, AccessPoint.Resume), requests)
        assertEquals(1, session.opened.size)
        assertTrue(model.uiState.value.active)
    }

    @Test fun fatalFrameDuringCheckpointCannotResumeOrRefreshDeadSession() = playerTest {
        val model = playing()
        model.pause()
        session.emit(CartridgeEvent.INVALID)
        session.paused()
        session.emit(CartridgeEvent.OPENED)
        model.resume()
        model.quickSave()
        assertEquals(R.string.invalid_rom, model.uiState.value.failure)
        assertFalse(model.uiState.value.playing)
        assertFalse(model.uiState.value.busy)
        assertFalse(model.park())
        assertEquals(1, lookups)
        assertTrue(session.saved.isEmpty())
        store.clear()
        assertEquals(1, session.closes)
    }

    @Test fun unreadableHistoryNeverFallsBackToFreshLaunch() = playerTest {
        libraryUnavailable = true
        val model = player()
        model.start(game.id, null, true)
        assertEquals(R.string.library_error, model.uiState.value.failure)
        assertFalse(model.uiState.value.busy)
        assertEquals(0, reads)
        assertTrue(session.opened.isEmpty())
    }

    @Test fun parkedSessionKeepsItsPortsButNextOpenUsesNewSettings() = playerTest {
        val model = playing()
        model.pause()
        session.paused()
        assertTrue(model.park())
        values.value = values.value.copy(touchPlayer = 3, padPlayer = 1, opacity = 55)
        model.start(game.id, null, true)
        val prefs = model.uiState.value.preferences
        assertEquals(session.ports, prefs.touchPlayer - 1 to prefs.padPlayer - 1)
        assertEquals(55, prefs.opacity)
        assertEquals(1, session.opened.size)
        store.clear()
        player().start(game.id, null, false)
        assertEquals(2 to 0, sessions.last().ports)
    }

    @Test fun checkpointErrorDoesNotAllowParkingBeforeWorkerFinishes() = playerTest {
        val model = playing()
        model.pause()
        session.emit(CartridgeEvent.SAVE_ERROR)
        assertEquals(R.string.save_error, model.effects.first().messageRes)
        assertTrue(model.uiState.value.busy)
        assertFalse(model.park())
        session.paused()
        assertTrue(model.park())
        store.clear()
        assertEquals(1, session.closes)
    }

    @Test fun restoredEntriesPreferAutomaticThenLegacyButFreshLaunchHonorsExplicitSave() = playerTest {
        saves(42, -1, 0, GameSave.QUICK_SLOT)
        player().start(game.id, 42, true)
        player().start(game.id, 42, false)
        saves(42, -1)
        player().start(game.id, 42, true)
        saves(42, GameSave.QUICK_SLOT)
        player().start(game.id, 42, true)
        player().start(game.id, null, true)
        assertEquals(listOf(0L, 42L, -1L, 42L, null), sessions.map { it.opened.single() })
        assertEquals(4, requests.count { it == AccessPoint.HistoryState })
    }

    @Test fun missingSlotAndDeniedAccessNeverReadRomOrStartEngine() = playerTest {
        val missing = player()
        missing.start(game.id, 42, false)
        assertEquals(R.string.load_error, missing.uiState.value.failure)
        saves(0)
        denied = AccessPoint.HistoryState
        val blocked = player()
        blocked.start(game.id, null, true)
        assertEquals(R.string.pay_required, blocked.uiState.value.failure)
        allowLibrary = false
        val restricted = player()
        restricted.start(game.id, null, false)
        assertEquals(R.string.pay_required, restricted.uiState.value.failure)
        assertEquals(0, reads)
        assertTrue(sessions.all { it.opened.isEmpty() })
    }

    @Test fun rejectedNativeRestoreDoesNotRecordGameOrStartFresh() = playerTest {
        saves(0)
        val model = player()
        model.start(game.id, null, true)
        session.emit(CartridgeEvent.RESTORE_ERROR)
        assertEquals(R.string.load_error, model.uiState.value.failure)
        assertFalse(model.uiState.value.playing)
        assertFalse(model.uiState.value.busy)
        assertTrue(remembered.isEmpty())
        assertEquals(listOf(0L), session.opened)
    }

    @Test fun quickAndManualSavesWaitForEngineAndRefreshHistoryBeforeLoading() = playerTest {
        val model = playing()
        model.quickLoad()
        assertTrue(session.loaded.isEmpty())
        assertEquals(R.string.load_error, model.effects.first().messageRes)
        model.quickSave()
        model.save()
        assertEquals(listOf(GameSave.QUICK_SLOT), session.saved)
        assertTrue(model.uiState.value.busy)
        saves(GameSave.QUICK_SLOT)
        session.emit(CartridgeEvent.SAVED)
        model.quickLoad()
        assertEquals(listOf(GameSave.QUICK_SLOT), session.loaded)
        session.emit(CartridgeEvent.LOADED)
        model.save()
        val manual = session.saved.last()
        assertTrue(manual in 1L until GameSave.QUICK_SLOT)
        saves(GameSave.QUICK_SLOT, manual)
        session.emit(CartridgeEvent.SAVED)
        model.load(manual)
        assertEquals(listOf(GameSave.QUICK_SLOT, manual), session.loaded)
        session.emit(CartridgeEvent.LOAD_ERROR)
        assertFalse(model.uiState.value.busy)
        assertTrue(model.uiState.value.playing)
    }

    @Test fun quitWaitsForCloseAndIgnoresLateEventsAndStoreCleanup() = playerTest {
        val model = playing()
        model.quit()
        assertFalse(model.uiState.value.finished)
        assertEquals(1, session.closes)
        session.closed()
        session.emit(CartridgeEvent.OPENED)
        assertTrue(model.uiState.value.finished)
        assertFalse(model.uiState.value.playing)
        store.clear()
        assertEquals(1, session.closes)
    }

    private fun playerTest(test: suspend Fixture.() -> Unit) = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val fixture = Fixture()
        try {
            fixture.test()
        } finally {
            fixture.store.clear()
            Dispatchers.resetMain()
        }
    }

    private class Fixture : CartridgeRepository, GamePreferencesRepository, GameLibraryAccess, FeatureAccess {
        val store = ViewModelStore()
        val sessions = mutableListOf<FakePlayerSession>()
        val session get() = sessions.single()
        val requests = mutableListOf<AccessPoint>()
        val remembered = mutableListOf<Cartridge>()
        val cart = Cartridge(File("test.nes"), "a".repeat(64))
        var game = LibraryGame(cart.digest, "Test", "nes", 10, 3, 0, emptyList())
        var denied: AccessPoint? = null
        var allowLibrary = true
        var libraryUnavailable = false
        var lookups = 0
        var reads = 0

        private val tools = object : PlayerToolsRepository {
            override suspend fun read(id: String) = emptyList<GameCheat>()
            override suspend fun write(id: String, cheats: List<GameCheat>) = error("Unexpected edit")
            override suspend fun screenshot(png: ByteArray, destination: String?) = error("Unexpected screenshot")
        }

        fun player(): PlayerViewModel {
            val games = GameLibrary(this)
            val factory = viewModelFactory {
                initializer {
                    PlayerViewModel(OpenCartridgeUseCase(this@Fixture), this@Fixture,
                        PreparePlayerUseCase(games, this@Fixture, this@Fixture), games,
                        PlayerTools(tools), GameSettings(this@Fixture)) { notify ->
                        FakePlayerSession(notify).also { sessions.add(it) }
                    }
                }
            }
            return ViewModelProvider.create(store, factory)["player${sessions.size}", PlayerViewModel::class]
        }

        fun playing() = player().also {
            it.start(game.id, null, false)
            session.accept()
        }

        fun saves(vararg slots: Long) {
            game = game.copy(saves = slots.map { GameSave(it, 1, null, null) })
        }

        override suspend fun list() = error("Player must not load the entire library")
        override suspend fun game(id: String): LibraryGame? {
            lookups++
            if (libraryUnavailable) throw IOException()
            return game.takeIf { it.id == id }
        }
        override suspend fun read(id: String) = cart.also { reads++ }
        override fun remember(cart: Cartridge) { remembered.add(cart) }
        override suspend fun remove(ids: Set<String>) = error("Unexpected removal")
        override suspend fun editSave(id: String, slot: Long, name: String?) = error("Unexpected edit")
        override suspend fun importFile(source: String) = error("Unexpected import")
        override val values = MutableStateFlow(GamePreferences(touchPlayer = 2, padPlayer = 4))
        override suspend fun update(change: (GamePreferences) -> GamePreferences) = error("Unexpected setting")
        override fun badge(oneBasedIndex: Int) = error("Unexpected badge")
        override fun skinBadge(system: Console, oneBasedIndex: Int) = error("Unexpected skin")
        override suspend fun authorizeSkin(system: Console, oneBasedIndex: Int) = error("Unexpected skin")
        override suspend fun authorize(oneBasedIndex: Int) = allowLibrary && oneBasedIndex == game.position
        override val enabled = true
        override val premium = flowOf(false)
        override suspend fun restore() = error("Unexpected purchase")
        override suspend fun authorize(point: AccessPoint): Boolean {
            requests.add(point)
            return point != denied
        }
    }
}
