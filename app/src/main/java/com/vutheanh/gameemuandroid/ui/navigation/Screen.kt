package com.vutheanh.gameemuandroid.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
internal sealed interface Screen {
    @Serializable data object Splash : Screen
    @Serializable data object Intro : Screen
    @Serializable data object Main : Screen
    @Serializable data object Settings : Screen
    @Serializable data class Player(val gameId: String, val slot: Long?, val speed: Int) : Screen
}
