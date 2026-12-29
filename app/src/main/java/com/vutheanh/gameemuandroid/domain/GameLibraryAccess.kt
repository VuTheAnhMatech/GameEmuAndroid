package com.vutheanh.gameemuandroid.domain

import kotlinx.coroutines.flow.Flow

internal enum class AccessTier { Free, Reward, Vip }

internal interface GameLibraryAccess {
    fun badge(oneBasedIndex: Int): Flow<AccessTier>
    suspend fun authorize(oneBasedIndex: Int): Boolean
}

internal interface FlowBadgePreview {
    suspend fun preview(point: AccessPoint): AccessTier
}
