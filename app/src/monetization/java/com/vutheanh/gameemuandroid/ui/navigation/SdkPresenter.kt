package com.vutheanh.gameemuandroid.ui.navigation

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.data.sdk.SDKPaywallSession
import com.vutheanh.gameemuandroid.ui.components.AppButton
import com.vutheanh.gameemuandroid.ui.components.AppButtonStyle
import com.vutheanh.gameemuandroid.ui.components.PaywallContent
import com.vutheanh.gameemuandroid.ui.components.PremiumPaywall
import com.vutheanh.gameemuandroid.ui.components.PremiumLayout
import com.vutheanh.gameemuandroid.ui.theme.LibraryTheme
import com.codez.adkit.AdKit
import com.codez.adkit.AdResult
import com.codez.adkit.ShowOptions
import com.codez.flowkit.FlowAdType
import com.codez.flowkit.PaywallBinding
import com.codez.flowkit.ui.FlowKitPresenter
import com.codez.flowkit.ui.PaywallScreen
import com.codez.paymentkit.PaymentKit
import kotlinx.coroutines.launch

internal class Paywall(private val layout: PremiumLayout, private val payment: () -> PaymentKit) : PaywallScreen {
    override val id = layout.name

    @Composable
    override fun Content(binding: PaywallBinding) {
        val session = remember(binding) { SDKPaywallSession(binding, payment()) }
        LibraryTheme {
            if (binding.paywall.isDialog) PaywallContent(session)
            else PremiumPaywall(layout, session)
        }
    }
}

internal fun adCompleted(type: FlowAdType, result: AdResult) =
    if (type.isRewarded) result == AdResult.REWARDED else result == AdResult.SHOWN

internal class SdkPresenter(
    private val ads: AdKit,
    private val maxPositions: Map<String, Set<String>>,
    payment: () -> PaymentKit
) : FlowKitPresenter(Paywall(PremiumLayout.IAP01, payment), Paywall(PremiumLayout.IAP02, payment)), AppPresenter {
    override suspend fun startAds() {
        ads.start()
    }

    @Composable override fun Host() = PaywallHost()

    @Composable
    override fun PrivacyOptions() {
        val revision by ads.revision.collectAsStateWithLifecycle()
        val activity = LocalActivity.current ?: return
        val scope = rememberCoroutineScope()
        if (remember(revision) { ads.privacyOptionsRequired }) {
            AppButton(
                text = stringResource(R.string.ads_privacy),
                onClick = { scope.launch { ads.showPrivacyOptions(activity) } },
                modifier = Modifier.fillMaxWidth(),
                style = AppButtonStyle.Outline
            )
        }
    }

    override suspend fun showAd(dataType: FlowAdType, position: String): Boolean {
        val options = ShowOptions(onDemand = true, timeoutMillis = if (dataType.isRewarded) 8_000 else 1_500)
        val format = when (dataType) {
            FlowAdType.POPUP -> "interstitial"
            FlowAdType.OPEN_AD -> "app_open"
            FlowAdType.REWARD -> "rewarded"
            FlowAdType.REWARDED_INTERSTITIAL -> null
        }
        val provider = if (format != null && position in maxPositions[format].orEmpty()) "applovin" else "admob"
        val result = when (dataType) {
            FlowAdType.POPUP -> ads.showInterstitial(position, options, provider)
            FlowAdType.OPEN_AD -> ads.showAppOpen(position, options, provider)
            FlowAdType.REWARD -> ads.showRewarded(position, options, provider)
            FlowAdType.REWARDED_INTERSTITIAL -> ads.showRewardedInterstitial(position, options, provider)
        }
        return adCompleted(dataType, result)
    }
}
