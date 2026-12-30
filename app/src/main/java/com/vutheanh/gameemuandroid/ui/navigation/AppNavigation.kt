package com.vutheanh.gameemuandroid.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.vutheanh.gameemuandroid.ui.screen.intro.IntroScreen
import com.vutheanh.gameemuandroid.ui.screen.settings.SettingsScreen
import com.vutheanh.gameemuandroid.ui.screen.splash.SplashScreen
import com.vutheanh.gameemuandroid.ui.theme.LibraryTheme
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AppNavigation(
    incoming: List<String>, consumeIncoming: () -> Unit, privacyOptions: @Composable () -> Unit
) {
    val navController = rememberNavController()
    NavHost(navController, startDestination = Screen.Splash) {
        composable<Screen.Splash> {
            LibraryTheme {
                SplashScreen(koinViewModel()) { intro ->
                    if (intro) navController.navigate(Screen.Intro) { popUpTo<Screen.Splash> { inclusive = true } }
                    else navController.navigate(Screen.Main) { popUpTo<Screen.Splash> { inclusive = true } }
                }
            }
        }
        composable<Screen.Intro> {
            LibraryTheme {
                IntroScreen(koinViewModel()) {
                    navController.navigate(Screen.Main) { popUpTo<Screen.Intro> { inclusive = true } }
                }
            }
        }
        composable<Screen.Main> {
            LibraryTheme { MainRoute(navController, incoming, consumeIncoming) }
        }
        composable<Screen.Settings> {
            LibraryTheme {
                SettingsScreen(koinViewModel(), privacyOptions) { navController.navigateUp() }
            }
        }
        composable<Screen.Player> { entry ->
            LibraryTheme { PlayerRoute(navController, entry) }
        }
    }
}
