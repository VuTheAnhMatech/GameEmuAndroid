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

    @Test fun paywallDefaultsAndRemoteOverridesUseTheSandboxCatalog() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val presenter = Presenter()
            FlowKit(presenter, sandboxBilling(), readAsset = { path ->
                val profile = if (path.startsWith("screens/")) "sandbox" else "monetization"
                File("src/$profile/assets/$path").readText()
            }).use { flow ->
                val access = SDKFeatureAccess(flow)
                val vip = async { access.authorize(AccessPoint.Upgrade) }
                runCurrent()
                val first = SDKPaywallSession(checkNotNull(presenter.presentedPaywall), flow.payment)
                val plans = first.products()
                assertEquals("demo.premium.monthly", first.selectedId)
                assertEquals(listOf(3, null), plans.map { it.trialDays })
                assertTrue(plans.all { it.recurring && it.price.isNotBlank() })
                // Optional positions allow dismissal without granting a purchase.
                first.close()
                assertTrue(vip.await())

                val settings = async { access.authorize(AccessPoint.SettingsBanner) }
                runCurrent()
                assertEquals("IAP02", presenter.presentedPaywall?.paywall?.id)
                val second = SDKPaywallSession(checkNotNull(presenter.presentedPaywall), flow.payment)
                assertEquals("demo.premium.yearly", second.selectedId)
                second.close()
                assertTrue(settings.await())

                flow.update(AccessPoint.Upgrade.position, """
                    {"data_types":["iap"],"iap":{"iap_id":"IAP01","data":{
                      "title":"Custom","benefit":["One","Two"],
                      "bundle_price":{"select_default":1,"id":["unknown","demo.premium.monthly"]},
                      "cta":{"text":"Join","font_size":24,"color":"#111111"},
                      "cta_trial":{"text":"Try"},"creative":{"cta_color":["#112233","#445566"]}
                    }}}
                """.trimIndent())
                val customized = async { access.authorize(AccessPoint.Upgrade) }
                runCurrent()
                val custom = SDKPaywallSession(checkNotNull(presenter.presentedPaywall), flow.payment)
                assertEquals("Custom", custom.title)
                assertEquals(listOf("One", "Two"), custom.benefits)
                assertEquals(plans, custom.products())
                assertEquals("demo.premium.yearly", custom.selectedId)
                assertEquals("Join", custom.button?.text)
                assertEquals(24, custom.button?.fontSize)
                assertEquals("#111111", custom.button?.color)
                assertEquals("Try", custom.trialButton?.text)
                assertEquals(listOf("#112233", "#445566"), custom.buttonColors)
                custom.close()
                assertTrue(customized.await())
                assertEquals(RestoreResult.NothingOwned, access.restore())
            }
        } finally {
            Dispatchers.resetMain()
        }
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
