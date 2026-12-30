package com.vutheanh.gameemuandroid.ui.screen.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.ui.components.*
import com.vutheanh.gameemuandroid.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MainScreen(
    viewModel: MainViewModel,
    home: @Composable (help: () -> Unit) -> Unit,
    browser: @Composable () -> Unit,
    onFind: () -> Unit,
    onImport: () -> Unit,
    skins: @Composable (help: () -> Unit) -> Unit,
    addSkin: () -> Unit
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
            Modifier.fillMaxSize().gameBackdrop().padding(insets).consumeWindowInsets(insets).imePadding()
        ) {
            val wide = maxWidth >= 640.dp
            val add = { if (state.tab == MainTab.Skins) addSkin() else importing = true }
            CompositionLocalProvider(LocalGuide provides anchors) {
                Row(Modifier.fillMaxSize().then(if (guiding && anchors.ready) Modifier.clearAndSetSemantics {} else Modifier)) {
                    if (wide) {
                        Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Column(Modifier.clip(GameShapes.pill).background(GamePalette.glass)
                                .border(1.dp, GamePalette.edge, GameShapes.pill).padding(4.dp).selectableGroup()) {
                                MainTab.entries.forEach { tab ->
                                    GameTab(tab, state.tab == tab, viewModel::select, Modifier.size(48.dp), false)
                                }
                            }
                            AddGame(state.tab, add, Modifier.size(52.dp))
                        }
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).widthIn(max = if (wide) 1120.dp else 600.dp).fillMaxWidth()) {
                            holder.SaveableStateProvider(state.tab.name) {
                                when (state.tab) {
                                    MainTab.Home -> home { tutorial = true }
                                    MainTab.Browser -> browser()
                                    MainTab.Skins -> skins { tutorial = true }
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
        replay = { tutorial = false; viewModel.select(MainTab.Home); viewModel.replay() }
    )
    if (importing) {
        Dialog(onDismissRequest = { importing = false }) {
            GroupPanel(Modifier.widthIn(max = 320.dp).clip(GameShapes.panel).background(GamePalette.sheet)) {
                Text(stringResource(R.string.find_game), Modifier.fillMaxWidth().clickable {
                    importing = false
                    onFind()
                    viewModel.select(MainTab.Browser)
                }.padding(18.dp), textAlign = TextAlign.Center, color = colors.onSurface, style = MaterialTheme.typography.titleSmall)
                HorizontalDivider(color = GamePalette.divider)
                Text(stringResource(R.string.import_rom), Modifier.fillMaxWidth().clickable {
                    importing = false
                    viewModel.select(MainTab.Home)
                    onImport()
                }.padding(18.dp), textAlign = TextAlign.Center, color = colors.onSurface, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun GameBar(selected: MainTab, select: (MainTab) -> Unit, add: () -> Unit) {
    BoxWithConstraints(Modifier.padding(horizontal = 12.dp, vertical = 10.dp).widthIn(max = 362.dp).fillMaxWidth()) {
        val narrow = maxWidth < 330.dp
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (narrow) 6.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(GameShapes.pill).background(GamePalette.glass)
                .border(1.dp, GamePalette.edge, GameShapes.pill).padding(4.dp).selectableGroup()) {
                MainTab.entries.forEach { tab ->
                    val weight = if (narrow && tab == MainTab.Browser) 1.25f else 1f
                    GameTab(tab, selected == tab, select, Modifier.weight(weight).heightIn(min = 56.dp), true)
                }
            }
            AddGame(selected, add, Modifier.size(if (narrow) 52.dp else 64.dp))
        }
    }
}

@Composable
private fun GameTab(tab: MainTab, active: Boolean, select: (MainTab) -> Unit, modifier: Modifier, labels: Boolean) {
    val colors = MaterialTheme.colorScheme
    val tint = animateColorAsState(
        if (active) colors.primary else colors.onSurface.copy(.62f), label = "tab").value
    val label = stringResource(tab.title)
    val anchor = when (tab) {
        MainTab.Home -> Modifier
        MainTab.Browser -> Modifier.guideTarget(GuideTarget.Browser)
        MainTab.Skins -> Modifier.guideTarget(GuideTarget.Skins)
    }
    Box(modifier.clip(GameShapes.pill).selectable(active, role = Role.Tab) { select(tab) },
        contentAlignment = Alignment.Center) {
        if (active) Image(painterResource(R.drawable.img_gem_tabglow), null,
            Modifier.matchParentSize().background(GamePalette.glass).border(.75.dp, GamePalette.edge, GameShapes.pill))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(painterResource(tab.icon), if (labels) null else label, anchor.size(24.dp), tint = tint)
            if (labels) Text(label, Modifier.padding(horizontal = 5.dp), style = GameType.tab(label), maxLines = 1, overflow = TextOverflow.Ellipsis, color = tint)
        }
    }
}

@Composable
private fun AddGame(tab: MainTab, onClick: () -> Unit, modifier: Modifier) {
    Box(modifier.guideTarget(GuideTarget.Add).clip(GameShapes.pill).background(GamePalette.glass)
        .border(1.dp, GamePalette.edge, GameShapes.pill).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.img_gem_add),
            stringResource(if (tab == MainTab.Skins) R.string.skin_import else R.string.add_game), Modifier.size(24.dp))
    }
}
