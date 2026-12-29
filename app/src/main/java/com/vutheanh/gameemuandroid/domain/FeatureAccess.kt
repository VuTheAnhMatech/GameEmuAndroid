package com.vutheanh.gameemuandroid.domain

import kotlinx.coroutines.flow.Flow

internal enum class AccessPoint {
    Intro, AfterIntro, ReopenApp, ResumeApp, SettingsBanner, Upgrade,
    PlayingGame, SaveState, HistoryState, FastForward, HoldButtons,
    Screenshot, Resume, Quit, AddCheat, NextLevel, FreeSkin, RewardedSkin, PremiumSkin, FreeGame, RewardedGame, PremiumGame
}

internal enum class RestoreResult { Restored, NothingOwned, Unavailable }

internal interface FeatureAccess {
    val enabled: Boolean
    val premium: Flow<Boolean>
    suspend fun authorize(point: AccessPoint): Boolean
    suspend fun restore(): RestoreResult
}
