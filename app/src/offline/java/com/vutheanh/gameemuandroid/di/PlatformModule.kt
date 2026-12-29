package com.vutheanh.gameemuandroid.di

import androidx.compose.runtime.Composable
import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.FlowBadgePreview
import com.vutheanh.gameemuandroid.domain.RestoreResult
import com.vutheanh.gameemuandroid.ui.navigation.AppPresenter
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module

// No private SDKs, ad providers or test store in this build.
internal val platformModule = module {
    single<FeatureAccess> {
        object : FeatureAccess {
            override val enabled = false
            override val premium = flowOf(false)
            override suspend fun restore() = RestoreResult.Unavailable
            override suspend fun authorize(point: AccessPoint) = when (point) {
                AccessPoint.PremiumSkin, AccessPoint.PremiumGame, AccessPoint.RewardedSkin,
                AccessPoint.RewardedGame, AccessPoint.Upgrade, AccessPoint.SettingsBanner -> false
                else -> true
            }
        }
    }
    single<FlowBadgePreview> {
        object : FlowBadgePreview {
            override suspend fun preview(point: AccessPoint) = AccessTier.Free
        }
    }
    single<AppPresenter> {
        object : AppPresenter {
            override suspend fun startAds() = Unit
            @Composable override fun Host() = Unit
            @Composable override fun PrivacyOptions() = Unit
        }
    }
}
