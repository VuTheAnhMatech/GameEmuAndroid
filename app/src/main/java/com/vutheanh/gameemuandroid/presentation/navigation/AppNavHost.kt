package com.vutheanh.gameemuandroid.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.vutheanh.gameemuandroid.presentation.main.MainScreen
import kotlinx.serialization.Serializable

@Serializable data object MainRoute

// Add full-screen routes here (detail, paywall...). Tabs live inside MainScreen.
@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = MainRoute) {
        composable<MainRoute> {
            MainScreen()
        }
    }
}
