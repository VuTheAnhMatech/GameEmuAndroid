package com.vutheanh.gameemuandroid.data.sdk

import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.FlowBadgePreview
import com.codez.flowkit.FlowAdType
import com.codez.flowkit.FlowKit
import com.codez.flowkit.FlowPresentation

internal class SDKFlowBadgePreview(private val flow: FlowKit) : FlowBadgePreview {
    override suspend fun preview(point: AccessPoint) = when (val next = flow.scan(point.position)) {
        null -> AccessTier.Free
        is FlowPresentation.Screen -> if (next.paywall.isDialog) AccessTier.Reward else AccessTier.Vip
        is FlowPresentation.Ad -> if (next.type == FlowAdType.POPUP) AccessTier.Free else AccessTier.Reward
    }
}
