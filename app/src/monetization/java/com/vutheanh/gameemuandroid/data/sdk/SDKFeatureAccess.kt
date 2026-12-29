package com.vutheanh.gameemuandroid.data.sdk

import com.vutheanh.gameemuandroid.data.RemoteConfigKey.Position
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.RestoreResult
import com.codez.flowkit.FlowKit
import com.codez.paymentkit.PaymentException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

internal val AccessPoint.position: Position
    get() = when (this) {
        AccessPoint.Intro -> Position.position_show_inapp_intro
        AccessPoint.AfterIntro -> Position.position_show_inapp_after_intro
        AccessPoint.ReopenApp -> Position.position_show_inapp_reopen_app
        AccessPoint.ResumeApp -> Position.position_show_inapp_resume_app
        AccessPoint.SettingsBanner -> Position.position_show_inapp_banner_setting
        AccessPoint.Upgrade -> Position.position_show_inapp_vip_icon
        AccessPoint.PlayingGame -> Position.position_show_inapp_playing_game
        AccessPoint.SaveState -> Position.position_show_inapp_save_state
        AccessPoint.HistoryState -> Position.position_show_inapp_history_state
        AccessPoint.FastForward -> Position.position_show_inapp_fast_forward
        AccessPoint.HoldButtons -> Position.position_show_inapp_hold_buttons
        AccessPoint.Screenshot -> Position.position_show_inapp_screenshot
        AccessPoint.Resume -> Position.position_show_inapp_resume
        AccessPoint.Quit -> Position.position_show_inapp_quit
        AccessPoint.AddCheat -> Position.position_show_inapp_add_cheat_code
        AccessPoint.NextLevel -> Position.position_show_inapp_next_level
        AccessPoint.FreeSkin, AccessPoint.FreeGame -> Position.position_show_inapp_funnel
        AccessPoint.RewardedSkin, AccessPoint.RewardedGame -> Position.position_show_inapp_reward_funnel
        AccessPoint.PremiumSkin, AccessPoint.PremiumGame -> Position.position_show_inapp_iap_funnel
    }

internal class SDKFeatureAccess(private val flow: FlowKit) : FeatureAccess {
    override val enabled = true
    override val premium = flow.payment.entitlements.filterNot { it.isStale }
        .map { it.productIds.isNotEmpty() }.onStart { emit(false) }.distinctUntilChanged()

    override suspend fun authorize(point: AccessPoint) = flow.trigger(point.position)

    override suspend fun restore(): RestoreResult = try {
        val snapshot = flow.payment.restorePurchases()
        when {
            snapshot.isStale -> RestoreResult.Unavailable
            snapshot.productIds.isEmpty() -> RestoreResult.NothingOwned
            else -> RestoreResult.Restored
        }
    } catch (_: PaymentException) {
        RestoreResult.Unavailable
    }
}
