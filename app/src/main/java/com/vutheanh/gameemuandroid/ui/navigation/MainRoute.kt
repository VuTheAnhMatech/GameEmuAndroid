package com.vutheanh.gameemuandroid.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.ui.components.CollectEffects
import com.vutheanh.gameemuandroid.ui.screen.browser.BrowserScreen
import com.vutheanh.gameemuandroid.ui.screen.browser.BrowserViewModel
import com.vutheanh.gameemuandroid.ui.screen.home.HomeScreen
import com.vutheanh.gameemuandroid.ui.screen.home.HomeViewModel
import com.vutheanh.gameemuandroid.ui.screen.home.RankingSheet
import com.vutheanh.gameemuandroid.ui.screen.main.MainScreen
import com.vutheanh.gameemuandroid.ui.screen.main.MainTab
import com.vutheanh.gameemuandroid.ui.screen.main.MainViewModel
import com.vutheanh.gameemuandroid.ui.screen.skins.SkinPicker
import com.vutheanh.gameemuandroid.ui.screen.skins.SkinsScreen
import com.vutheanh.gameemuandroid.ui.screen.skins.SkinsViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun MainRoute(
    navController: NavHostController,
    incoming: List<String>,
    consumeIncoming: () -> Unit
) {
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
    val choose = rememberGameImport(
        incoming = incoming,
        canImport = library.total == 0 && library.report == null,
        guiding = host.guiding,
        consumeIncoming = consumeIncoming,
        onAppReturn = home::onAppReturn
    ) { sources ->
        main.select(MainTab.Home)
        home.importFiles(sources)
    }
    val showSkins: (Console) -> Unit = { system ->
        skins.system(system)
        skins.favorites(false)
        main.select(MainTab.Skins)
    }
    val settings = {
        if (navController.currentDestination?.hasRoute<Screen.Main>() == true) {
            navController.navigate(Screen.Settings)
        }
    }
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
