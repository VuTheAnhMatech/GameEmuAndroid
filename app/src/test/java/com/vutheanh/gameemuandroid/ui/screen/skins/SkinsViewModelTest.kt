package com.vutheanh.gameemuandroid.ui.screen.skins

import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import com.vutheanh.gameemuandroid.domain.model.SkinLibrary
import com.vutheanh.gameemuandroid.domain.repository.SkinRepository
import com.vutheanh.gameemuandroid.domain.usecase.GameSkins
import com.vutheanh.gameemuandroid.core.model.Console
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SkinsViewModelTest {
    @Test fun denialAndRepeatedTapsDoNotChangeTheSelectedController() = runTest {
        val original = ControllerSkin("original", "Standard", Console.GBA, "gba_standard", true, null, null)
        val other = original.copy(id = "other", name = "Android", folder = "imported", builtIn = false)
        val decisions = mutableListOf<CompletableDeferred<Boolean>>()
        val repo = object : SkinRepository {
            override val library = MutableStateFlow(SkinLibrary(listOf(other, original)))
            override suspend fun synchronize() = Unit
            override suspend fun favorite(id: String) = Unit
            override suspend fun remove(ids: Set<String>) = Unit
            override suspend fun apply(skin: ControllerSkin) {
                library.value = library.value.copy(preferred = mapOf(skin.system to skin.id))
            }
        }
        val access = object : GameLibraryAccess {
            override fun badge(oneBasedIndex: Int) = error("Unexpected game badge")
            override suspend fun authorize(oneBasedIndex: Int) = error("Unexpected game request")
            override fun skinBadge(system: Console, oneBasedIndex: Int) = flowOf(AccessTier.Vip)
            override suspend fun authorizeSkin(system: Console, oneBasedIndex: Int): Boolean {
                assertEquals(Console.GBA, system)
                assertEquals(2, oneBasedIndex)
                return CompletableDeferred<Boolean>().also { decisions.add(it) }.await()
            }
        }
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val model = SkinsViewModel(GameSkins(repo), access)
            model.apply(other)
            model.apply(other)
            assertTrue(model.uiState.value.busy)
            decisions.single().complete(false)
            assertEquals(original, repo.library.value.selected(Console.GBA))
            assertEquals(R.string.pay_required, model.effects.first().messageRes)
            assertNull(model.uiState.value.appliedId)
            assertFalse(model.uiState.value.busy)
            model.apply(other)
            assertEquals(2, decisions.size)
            decisions.last().complete(true)
            assertEquals(other, repo.library.value.selected(Console.GBA))
            assertEquals(other.id, model.uiState.value.appliedId)
            model.consumeApplied()
            assertNull(model.uiState.value.appliedId)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
