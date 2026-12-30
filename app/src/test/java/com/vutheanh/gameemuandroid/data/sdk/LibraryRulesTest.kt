package com.vutheanh.gameemuandroid.data.sdk

import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.RestoreResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LibraryRulesTest {
    private val rules = LibraryRules()
    private val calls = mutableListOf<AccessPoint>()
    private val owned = MutableStateFlow(false)
    private val library = SDKGameLibraryAccess(rules, object : FeatureAccess {
        override val enabled = true
        override val premium = owned
        override suspend fun authorize(point: AccessPoint): Boolean {
            calls.add(point)
            return false
        }
        override suspend fun restore() = RestoreResult.NothingOwned
    })
    private val config = """{"game_library":[{"name":"All","item":[
        {"no":"1","type":"vip"},{"no":"2","type":"reward"},{"no":"others","type":"free"}
    ]}]}"""

    @Test fun badgesDoNotConsumeTurnsAndActionsRespectDenial() = runTest {
        rules.update(config)
        assertEquals(AccessTier.Vip, library.badge(1).first())
        assertEquals(AccessTier.Reward, library.badge(2).first())
        assertEquals(AccessTier.Free, library.badge(3).first())
        assertEquals(0, calls.size)
        for (index in 1..3) assertFalse(library.authorize(index))
        assertEquals(listOf(AccessPoint.PremiumGame, AccessPoint.RewardedGame, AccessPoint.FreeGame), calls)
        owned.value = true
        assertEquals(AccessTier.Free, library.badge(1).first())
    }

    @Test fun skinGroupsRespectAliasesAndUseFlowKitForEveryDecision() = runTest {
        rules.update(config)
        rules.update("""{"skins":[
            {"name":"Nintendo DS","item":[{"no":"1","type":"reward"},{"no":"others","type":"vip"}]},
            {"name":"Game Boy Color","item":[{"no":"others","type":"free"}]}
        ]}""")
        assertEquals(AccessTier.Vip, library.badge(1).first())
        assertEquals(AccessTier.Reward, library.skinBadge(Console.DS, 1).first())
        assertEquals(AccessTier.Vip, library.skinBadge(Console.DS, 2).first())
        assertEquals(AccessTier.Free, library.skinBadge(Console.GB, 2).first())
        assertEquals(emptyList<AccessPoint>(), calls)
        rules.update("""{"skins":[{"name":"nds","item":[{"no":"1","type":"free"}]}]}""")
        assertFalse(library.authorizeSkin(Console.DS, 1))
        assertFalse(library.authorizeSkin(Console.DS, 2))
        assertFalse(library.authorizeSkin(Console.GB, 1))
        assertEquals(listOf(AccessPoint.RewardedSkin, AccessPoint.PremiumSkin, AccessPoint.FreeSkin), calls)
        owned.value = true
        assertEquals(AccessTier.Free, library.skinBadge(Console.DS, 2).first())
        owned.value = false
        rules.update(null)
        assertEquals(AccessTier.Free, library.skinBadge(Console.DS, 2).first())
    }

    @Test fun incompleteGroupsDoNotDiscardValidSiblingsOrOverrideEarlierRules() = runTest {
        rules.update("""{"skins":[{"name":"GBA","item":[{"no":"others","type":"vip"}]}]}""")
        rules.update("""{"game_library":[{"name":"All","item":[{"no":"others","type":"reward"}]}],
            "skins":[{"name":"GBA","item":[{"type":"free"}]},
            {"name":"Genesis Beta","item":[{"no":"others","type":"reward"}]},
            {"name":"DS","item":[{"no":"others","type":"vip"}]},
            {"name":"NDS","item":[{"no":"others","type":"free"}]}]}""")
        assertEquals(AccessTier.Reward, library.badge(1).first())
        assertEquals(AccessTier.Vip, library.skinBadge(Console.GBA, 2).first())
        assertEquals(AccessTier.Reward, library.skinBadge(Console.GENESIS, 1).first())
        assertEquals(AccessTier.Free, library.skinBadge(Console.DS, 1).first())
    }

    @Test fun invalidOverridesKeepLastValidGroupAndRemovalResetsIt() = runTest {
        rules.update(config)
        for (bad in listOf("{", config.replace("vip", "unknown"), config.replace("2", "1"),
            config.replace("others", "3"), config.replace("1", "0"))) {
            rules.update(bad)
            assertEquals(AccessTier.Vip, library.badge(1).first())
        }
        rules.update(null)
        assertEquals(AccessTier.Free, library.badge(1).first())
    }
}
