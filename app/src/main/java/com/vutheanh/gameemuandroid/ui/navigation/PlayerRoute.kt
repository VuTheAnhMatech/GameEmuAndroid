package com.vutheanh.gameemuandroid.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.vutheanh.gameemuandroid.ui.screen.main.MainViewModel
import com.vutheanh.gameemuandroid.ui.screen.player.PlayerScreen
import com.vutheanh.gameemuandroid.ui.screen.player.PlayerViewModel
import com.vutheanh.gameemuandroid.ui.screen.skins.SkinPicker
import com.vutheanh.gameemuandroid.ui.screen.skins.SkinsViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun PlayerRoute(navController: NavHostController, entry: NavBackStackEntry) {
    val route = entry.toRoute<Screen.Player>()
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
