package com.vutheanh.gameemuandroid.ui.screen.main

import com.vutheanh.gameemuandroid.ui.components.LocalGuide
import com.vutheanh.gameemuandroid.ui.components.GuideAnchors
import com.vutheanh.gameemuandroid.ui.components.GuideTarget
import com.vutheanh.gameemuandroid.ui.components.LibraryGuide
import com.vutheanh.gameemuandroid.ui.components.GameTutorial
import com.vutheanh.gameemuandroid.ui.components.guideTarget
import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.ui.components.AppButton
import com.vutheanh.gameemuandroid.ui.components.AppButtonStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MainScreen(
    viewModel: MainViewModel,
    home: @Composable (help: () -> Unit) -> Unit,
    browser: @Composable () -> Unit,
    onFind: () -> Unit,
    onImport: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()
    val anchors = remember { GuideAnchors() }
    var tutorial by rememberSaveable { mutableStateOf(false) }
    var importing by rememberSaveable { mutableStateOf(false) }
    val guiding = state.guiding && state.tab == MainTab.Home && !tutorial && !importing
    BackHandler(state.tab != MainTab.Home) { viewModel.select(MainTab.Home) }

    val colors = MaterialTheme.colorScheme
    Scaffold(containerColor = colors.surface, contentColor = colors.onSurface) { insets ->
        BoxWithConstraints(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(colors.primary.copy(alpha = .09f), colors.surface, colors.surface))
            ).padding(insets).consumeWindowInsets(insets).imePadding()
        ) {
            val wide = maxWidth >= 640.dp
            val add = { importing = true }
            CompositionLocalProvider(LocalGuide provides anchors) {
                Row(Modifier.fillMaxSize().then(if (guiding && anchors.ready) Modifier.clearAndSetSemantics {} else Modifier)) {
                    if (wide) {
                        NavigationRail(
                            containerColor = colors.surface.copy(alpha = 0f),
                            windowInsets = WindowInsets(0),
                            header = { AddGame(add) }
                        ) {
                            MainTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = state.tab == tab,
                                    onClick = { viewModel.select(tab) },
                                    icon = { TabIcon(tab) },
                                    label = { Text(stringResource(tab.title)) }
                                )
                            }
                        }
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).widthIn(max = if (wide) 1120.dp else 600.dp).fillMaxWidth()) {
                            holder.SaveableStateProvider(state.tab.name) {
                                when (state.tab) {
                                    MainTab.Home -> home { tutorial = true }
                                    MainTab.Browser -> browser()
                                }
                            }
                        }
                        if (!wide && !WindowInsets.isImeVisible) {
                            GameBar(state.tab, viewModel::select, add)
                        }
                    }
                }
            }
            if (guiding) {
                BackHandler { viewModel.finishGuide() }
                LibraryGuide(anchors, viewModel::finishGuide)
            }
        }
    }
    if (tutorial) GameTutorial(
        close = { tutorial = false },
        browse = { tutorial = false; onFind(); viewModel.select(MainTab.Browser) },
        files = { tutorial = false; onImport() },
        replay = { tutorial = false; viewModel.replay() }
    )
    if (importing) {
        ModalBottomSheet(onDismissRequest = { importing = false }) {
            Column(
                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.add_game), style = MaterialTheme.typography.headlineSmall)
                AppButton(stringResource(R.string.find_game), {
                    importing = false
                    onFind()
                    viewModel.select(MainTab.Browser)
                }, Modifier.fillMaxWidth(), icon = R.drawable.ic_browser, style = AppButtonStyle.Secondary)
                AppButton(stringResource(R.string.import_rom), {
                    importing = false
                    viewModel.select(MainTab.Home)
                    onImport()
                }, Modifier.fillMaxWidth(), icon = R.drawable.ic_folder, style = AppButtonStyle.Secondary)
                Text(stringResource(R.string.rom_formats), Modifier.padding(bottom = 20.dp),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun GameBar(selected: MainTab, select: (MainTab) -> Unit, add: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavigationBar(
            modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.extraLarge),
            containerColor = colors.surfaceContainer,
            windowInsets = WindowInsets(0)
        ) {
            MainTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { select(tab) },
                    icon = { TabIcon(tab) },
                    label = { Text(stringResource(tab.title)) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primary,
                        selectedIconColor = colors.onPrimary,
                        selectedTextColor = colors.primary
                    )
                )
            }
        }
        AddGame(add)
    }
}

@Composable
private fun AddGame(onClick: () -> Unit) {
    FloatingActionButton(onClick, Modifier.guideTarget(GuideTarget.Add), containerColor = MaterialTheme.colorScheme.primary) {
        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_game), Modifier.size(28.dp))
    }
}

@Composable
private fun TabIcon(tab: MainTab) {
    val modifier = if (tab == MainTab.Browser) Modifier.guideTarget(GuideTarget.Browser) else Modifier
    Icon(painterResource(tab.icon), null, modifier)
}
