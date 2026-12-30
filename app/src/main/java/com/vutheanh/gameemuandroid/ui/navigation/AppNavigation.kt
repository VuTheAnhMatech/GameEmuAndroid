package com.vutheanh.gameemuandroid.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.vutheanh.gameemuandroid.ui.screen.home.RankingSheet
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.emulator.Console
import com.vutheanh.gameemuandroid.ui.components.CollectEffects
import com.vutheanh.gameemuandroid.ui.components.ImportPopup
import com.vutheanh.gameemuandroid.ui.screen.browser.BrowserScreen
import com.vutheanh.gameemuandroid.ui.screen.browser.BrowserViewModel
import com.vutheanh.gameemuandroid.ui.screen.home.HomeScreen
import com.vutheanh.gameemuandroid.ui.screen.home.HomeViewModel
import com.vutheanh.gameemuandroid.ui.screen.intro.IntroScreen
import com.vutheanh.gameemuandroid.ui.screen.main.MainScreen
import com.vutheanh.gameemuandroid.ui.screen.main.MainTab
import com.vutheanh.gameemuandroid.ui.screen.main.MainViewModel
import com.vutheanh.gameemuandroid.ui.screen.player.PlayerScreen
import com.vutheanh.gameemuandroid.ui.screen.player.PlayerViewModel
import com.vutheanh.gameemuandroid.ui.screen.settings.SettingsScreen
import com.vutheanh.gameemuandroid.ui.screen.skins.SkinPicker
import com.vutheanh.gameemuandroid.ui.screen.skins.SkinsScreen
import com.vutheanh.gameemuandroid.ui.screen.skins.SkinsViewModel
import com.vutheanh.gameemuandroid.ui.screen.splash.SplashScreen
import com.vutheanh.gameemuandroid.ui.theme.LibraryTheme
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AppNavigation(
    incoming: List<String>, consumeIncoming: () -> Unit, privacyOptions: @Composable () -> Unit
) {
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
                val skins = koinViewModel<SkinsViewModel>()
                val main = koinViewModel<MainViewModel>()
                val browser = koinViewModel<BrowserViewModel>()
                CollectEffects(browser.libraryChanges) { home.refresh() }
                val host by main.uiState.collectAsStateWithLifecycle()
                val library by home.uiState.collectAsStateWithLifecycle()
                val parked = host.parkedId
                LaunchedEffect(parked, library.games, library.loading) {
                    if (parked != null && !library.loading && library.games.none { it.id == parked }) {
                        navController.clearBackStack<Screen.Player>()
                        main.parked(null)
                    }
                }
                fun importSources(sources: List<String>) {
                    if (sources.isEmpty()) return
                    main.select(MainTab.Home)
                    home.importFiles(sources)
                }
                if (incoming.isNotEmpty() && library.total == 0 && library.report == null) {
                    ImportPopup(pluralStringResource(R.plurals.open_shared, incoming.size, incoming.size),
                        consumeIncoming, stringResource(R.string.import_confirm), {
                            importSources(incoming)
                            consumeIncoming()
                        }, stringResource(R.string.cancel_action)) {
                        Text(stringResource(R.string.import_sources))
                        Text(stringResource(R.string.rom_formats))
                    }
                }
                var picking by rememberSaveable { mutableStateOf(false) }
                val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
                    picking = false
                    importSources(uris.map { it.toString() })
                }
                val showSkins: (Console) -> Unit = { system ->
                    skins.system(system)
                    skins.favorites(false)
                    main.select(MainTab.Skins)
                }
                val choose = {
                    picking = true
                    picker.launch(arrayOf("*/*"))
                }
                // Process events exclude configuration changes, navigation and short system prompts.
                // Remember eligibility at STOP, before a document result can clear the picker flag.
                val process = ProcessLifecycleOwner.get()
                var returning by remember { mutableStateOf(false) }
                LifecycleEventEffect(Lifecycle.Event.ON_STOP, lifecycleOwner = process) {
                    returning = !picking && !host.guiding && incoming.isEmpty()
                }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME, lifecycleOwner = process) {
                    val eligible = returning && !picking && !host.guiding && incoming.isEmpty()
                    returning = false
                    if (eligible) home.onAppReturn()
                }
                val settings = { navigateFromHome(Screen.Settings) }
                var ranking by rememberSaveable { mutableStateOf(false) }
                if (ranking) RankingSheet(library.preferences) { ranking = false }
                MainScreen(
                    viewModel = main,
                    home = { help ->
                        HomeScreen(home, settings, choose, help, { system, close -> SkinPicker(skins, system, close) },
                            parked, showSkins) { id, slot, live ->
                            if (navController.currentDestination?.hasRoute<Screen.Main>() == true) {
                                val restore = live && parked == id
                                if (!restore) navController.clearBackStack<Screen.Player>()
                                main.parked(null)
                                navController.navigate(Screen.Player(id, slot)) { restoreState = restore }
                            }
                        }
                    },
                    browser = {
                        BrowserScreen(browser, settings, showSkins) {
                            home.reset()
                            main.select(MainTab.Home)
                        }
                    },
                    onFind = browser::start,
                    onImport = choose,
                    skins = { help ->
                        SkinsScreen(skins, settings, choose, help, { ranking = true }) {
                            browser.start()
                            main.select(MainTab.Browser)
                        }
                    },
                    addSkin = { skins.prompt(true) }
                )
            }
        }
        composable<Screen.Settings> {
            LibraryTheme {
                SettingsScreen(koinViewModel(), privacyOptions) { navController.navigateUp() }
            }
        }
        composable<Screen.Player> { entry ->
            val route = entry.toRoute<Screen.Player>()
            LibraryTheme {
                val skins = koinViewModel<SkinsViewModel>()
                val skinState by skins.uiState.collectAsStateWithLifecycle()
                val player = koinViewModel<PlayerViewModel>()
                val owner = remember(entry) { navController.getBackStackEntry<Screen.Main>() }
                val main = koinViewModel<MainViewModel>(viewModelStoreOwner = owner)
                PlayerScreen(player, route.gameId, route.slot, skinState.library,
                    { system, close -> SkinPicker(skins, system, close) }, park = {
                        if (navController.currentBackStackEntry == entry && player.park()) {
                            main.parked(route.gameId)
                            navController.popBackStack<Screen.Player>(inclusive = true, saveState = true)
                        }
                    }) {
                    if (navController.currentDestination?.hasRoute<Screen.Player>() == true) {
                        navController.popBackStack()
                    }
                }
            }
        }
    }
}
