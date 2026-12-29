package com.vutheanh.gameemuandroid.ui.navigation

import androidx.compose.runtime.Composable

internal interface AppPresenter {
    suspend fun startAds()
    @Composable fun Host()
    @Composable fun PrivacyOptions()
}
