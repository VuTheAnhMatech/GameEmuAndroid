package com.vutheanh.gameemuandroid.data.sdk

import androidx.compose.runtime.Composable
import com.vutheanh.gameemuandroid.data.RemoteConfigKey.Position
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.RestoreResult
import com.vutheanh.gameemuandroid.ui.navigation.adCompleted
import com.codez.adkit.AdResult
import com.codez.flowkit.FlowAdType
import com.codez.flowkit.FlowKit
import com.codez.flowkit.PaywallBinding
import com.codez.flowkit.ui.FlowKitPresenter
import com.codez.flowkit.ui.PaywallScreen
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FlowIntegrationTest {
    private class Screen(override val id: String) : PaywallScreen {
        @Composable override fun Content(binding: PaywallBinding) = Unit
    }

    private class Presenter : FlowKitPresenter(Screen("IAP01"), Screen("IAP02")) {
        var result = AdResult.NOT_AVAILABLE
        override suspend fun showAd(dataType: FlowAdType, position: String) = adCompleted(dataType, result)
    }

    @Test fun bundledPositionsAndRealFlowKitGates() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val presenter = Presenter()
            FlowKit(presenter, sandboxBilling(), readAsset = { path ->
                val profile = if (path.startsWith("screens/")) "sandbox" else "monetization"
                File("src/$profile/assets/$path").readText()
            }).use { flow ->
                val access = SDKFeatureAccess(flow)
                val preview = SDKFlowBadgePreview(flow)
                assertEquals(Position.entries.toSet(), AccessPoint.entries.map { it.position }.toSet())
                Position.entries.forEach { flow.update(it, null) }
                assertTrue(access.authorize(AccessPoint.FreeGame))
                assertEquals(RestoreResult.NothingOwned, access.restore())
                assertEquals(AccessTier.Reward, preview.preview(AccessPoint.RewardedGame))
                assertFalse(access.authorize(AccessPoint.RewardedGame))
                presenter.result = AdResult.NOT_REWARDED
                assertFalse(access.authorize(AccessPoint.RewardedGame))
                presenter.result = AdResult.REWARDED
                assertTrue(access.authorize(AccessPoint.RewardedGame))

                val save = AccessPoint.SaveState
                flow.update(save.position, """{"frequency":2,"data_types":["reward"]}""")
                repeat(2) { assertEquals(AccessTier.Free, preview.preview(save)) }
                assertTrue(access.authorize(save))
                assertEquals(AccessTier.Reward, preview.preview(save))
                flow.update(save.position, null)
                assertEquals(AccessTier.Free, preview.preview(save))

                val vip = AccessPoint.PremiumGame
                assertEquals(AccessTier.Vip, preview.preview(vip))
                val dismissed = async { access.authorize(vip) }
                runCurrent()
                checkNotNull(presenter.presentedPaywall).close()
                assertFalse(dismissed.await())
                val cancelled = async { access.authorize(AccessPoint.Upgrade) }
                runCurrent()
                assertEquals("IAP01", presenter.presentedPaywall?.paywall?.id)
                cancelled.cancelAndJoin()
                assertNull(presenter.presentedPaywall)

                val purchase = async { access.authorize(vip) }
                runCurrent()
                val session = SDKPaywallSession(checkNotNull(presenter.presentedPaywall), flow.payment)
                assertEquals(2, session.products().size)
                assertEquals("demo.premium.yearly", session.selectedId)
                assertFalse(access.authorize(vip))
                session.purchase(checkNotNull(session.selectedId))
                assertTrue(purchase.await())
                assertEquals(RestoreResult.Restored, access.restore())
                assertTrue(access.premium.first { it })
                assertEquals(AccessTier.Free, preview.preview(vip))
                assertTrue(access.authorize(vip))
                assertNull(presenter.presentedPaywall)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }
}
