package com.vutheanh.gameemuandroid.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.vutheanh.gameemuandroid.ui.components.CollectEffects
import com.vutheanh.gameemuandroid.ui.screen.browser.BrowserScreen
import com.vutheanh.gameemuandroid.ui.screen.browser.BrowserViewModel
import com.vutheanh.gameemuandroid.ui.screen.main.MainTab
import com.vutheanh.gameemuandroid.ui.screen.main.MainViewModel
import com.vutheanh.gameemuandroid.ui.screen.intro.IntroScreen
import com.vutheanh.gameemuandroid.ui.screen.home.HomeScreen
import com.vutheanh.gameemuandroid.ui.screen.home.HomeViewModel
import com.vutheanh.gameemuandroid.ui.screen.main.MainScreen
import com.vutheanh.gameemuandroid.ui.screen.player.PlayerScreen
import com.vutheanh.gameemuandroid.ui.screen.settings.SettingsScreen
import com.vutheanh.gameemuandroid.ui.screen.splash.SplashScreen
import com.vutheanh.gameemuandroid.ui.theme.LibraryTheme
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AppNavigation(privacyOptions: @Composable () -> Unit) {
    val navController = rememberNavController()
    fun navigateFromHome(route: Screen) {
        if (navController.currentDestination?.hasRoute<Screen.Main>() == true) {
            navController.navigate(route)
        }
    }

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
            LibraryTheme {
                val home = koinViewModel<HomeViewModel>()
                val main = koinViewModel<MainViewModel>()
                val browser = koinViewModel<BrowserViewModel>()
                CollectEffects(browser.libraryChanges) { home.refresh() }
                val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
                    if (uris.isNotEmpty()) home.importFiles(uris.map { it.toString() })
                }
                val choose = { picker.launch(arrayOf("*/*")) }
                val settings = { navigateFromHome(Screen.Settings) }
                MainScreen(
                    viewModel = main,
                    home = { help ->
                        HomeScreen(home, settings, choose, help) { id, slot, speed ->
                            navigateFromHome(Screen.Player(id, slot, speed))
                        }
                    },
                    browser = {
                        BrowserScreen(browser, settings) {
                            home.reset()
                            main.select(MainTab.Home)
                        }
                    },
                    onFind = browser::start,
                    onImport = choose
                )
            }
        }
        composable<Screen.Settings> {
            LibraryTheme {
                SettingsScreen(koinViewModel(), privacyOptions) { navController.navigateUp() }
            }
        }
        composable<Screen.Player> {
            val route = it.toRoute<Screen.Player>()
            LibraryTheme {
                PlayerScreen(koinViewModel(), route.gameId, route.slot, route.speed) {
                    if (navController.currentDestination?.hasRoute<Screen.Player>() == true) {
                        navController.popBackStack()
                    }
                }
            }
        }
    }
}
