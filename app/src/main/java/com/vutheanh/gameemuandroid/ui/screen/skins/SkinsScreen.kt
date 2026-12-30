package com.vutheanh.gameemuandroid.ui.screen.skins

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.model.*
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.ui.components.*
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes
import com.vutheanh.gameemuandroid.ui.theme.GameType

@Composable
internal fun SkinsScreen(viewModel: SkinsViewModel, settings: () -> Unit, choose: () -> Unit, help: () -> Unit, ranking: () -> Unit, browse: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SkinLibraryView(viewModel, state, null, settings, null) {
        IconButton(ranking) {
            Image(painterResource(R.drawable.img_trophy), stringResource(R.string.leaderboard), Modifier.size(28.dp))
        }
        RoundAction(R.drawable.img_gem_help, stringResource(R.string.tutorial), onClick = help)
    }
    if (state.importing) {
        val close = { viewModel.prompt(false) }
        AlertDialog(onDismissRequest = close,
            title = { Text(stringResource(R.string.skin_import)) },
            text = { Text(stringResource(R.string.skin_import_hint), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { Button({ close(); choose() }) { Text(stringResource(R.string.import_rom)) } },
            dismissButton = { TextButton({ close(); browse() }) { Text(stringResource(R.string.tab_browser)) } })
    }
}

@Composable
internal fun SkinPicker(viewModel: SkinsViewModel, system: Console, close: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(onBack = close)
    SkinLibraryView(viewModel, state, system, {}, close)
}

@Composable
private fun SkinLibraryView(
    model: SkinsViewModel, state: SkinsUiState, fixed: Console?, settings: () -> Unit, close: (() -> Unit)?,
    tools: @Composable () -> Unit = {}
) {
    val system = fixed ?: state.console
    val colors = MaterialTheme.colorScheme
    val active = state.library.selected(system)
    var favorites by rememberSaveable(fixed) { mutableStateOf(false) }
    val only = if (fixed == null) state.favoritesOnly else favorites
    val visible = remember(state.library, system, only) { state.library.list(system, only) }
    val removable = visible.filterNot { it.builtIn }.map { it.id }
    var editing by rememberSaveable(system, only) { mutableStateOf(false) }
    var chosen by rememberSaveable(system, only) { mutableStateOf(emptyList<String>()) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    var landscape by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val finishEdit = { editing = false; chosen = emptyList<String>(); deleting = false }
    BackHandler(editing, onBack = finishEdit)
    CollectMessages(model.effects, Toast.LENGTH_LONG)
    val filter: (Boolean) -> Unit = { if (fixed == null) model.favorites(it) else favorites = it }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 700.dp
        val showSystems = fixed == null && !editing
        val rail = showSystems && (wide || (maxWidth >= 384.dp && maxHeight >= 500.dp))
        Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 20.dp else 16.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (close != null) IconButton(close) {
                    Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                }
                Text(stringResource(R.string.tab_skins) + if (fixed != null) " · " + fixed.skinLabel() else "",
                    Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (wide && !editing) SkinFilters(only, filter, Modifier.width(306.dp))
                if (fixed == null) {
                    if (editing) TextButton(finishEdit) { Text(stringResource(R.string.cancel_action)) }
                    else {
                        if (removable.isNotEmpty()) IconButton({ editing = true }) {
                            Icon(painterResource(R.drawable.img_gem_profileedit), stringResource(R.string.skin_edit), Modifier.size(20.dp))
                        }
                        tools()
                        RoundAction(R.drawable.img_gem_settings, stringResource(R.string.tab_settings), onClick = settings)
                    }
                }
            }
            if (editing) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val all = chosen.containsAll(removable)
                    TextButton({ chosen = if (all) emptyList() else removable }) {
                        Text(stringResource(if (all) R.string.skin_none else R.string.skin_all))
                    }
                    Spacer(Modifier.weight(1f))
                    Button({ deleting = true }, enabled = chosen.isNotEmpty()) {
                        Text(stringResource(R.string.skin_remove, chosen.size))
                    }
                }
            } else if (!wide) {
                SkinFilters(only, filter, Modifier.fillMaxWidth().padding(vertical = 4.dp))
                if (showSystems && !rail) SkinSystems(system, model::system)
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!editing) SkinOrientation(landscape) { landscape = it }
                    BoxWithConstraints(Modifier.widthIn(max = if (wide) 488.dp else 376.dp).fillMaxSize()) {
                        val columns = if (maxWidth >= (if (landscape) 484.dp else 224.dp)) 2 else 1
                        val cellWidth = (maxWidth - 16.dp * (columns - 1)) / columns
                        // Keep one complete row (marker, artwork, footer and inset) on small phones.
                        val height = previewHeight(cellWidth, landscape)
                        val limit = if (wide) (if (landscape) 174.dp else 316.dp) else height
                        val artHeight = minOf(height, limit, (maxHeight - 78.dp).coerceAtLeast(160.dp))
                        if (visible.isEmpty() && only) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
                                Icon(painterResource(R.drawable.ic_heart), null, Modifier.size(46.dp), tint = colors.primary)
                                Text(stringResource(R.string.skin_empty), textAlign = TextAlign.Center)
                                Button({ filter(false) }) { Text(stringResource(R.string.skin_library)) }
                            }
                        } else key(system, only, active?.id, landscape) {
                            LazyVerticalGrid(columns = GridCells.Fixed(columns), contentPadding = PaddingValues(top = 18.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                items(visible, key = { it.id }) { skin ->
                                    val position = state.library.positions.getValue(skin.id)
                                    val tier by remember(system, position) { model.badge(system, position) }
                                        .collectAsStateWithLifecycle(AccessTier.Free)
                                    SkinCard(skin, state.library, landscape, artHeight, tier, skin == active, skin.id in state.library.favorites, editing,
                                        skin.id in chosen, { model.favorite(skin.id) }, { expanded = true; preview = skin.id }) {
                                        if (!editing) { expanded = false; preview = skin.id }
                                        else if (!skin.builtIn) chosen = if (skin.id in chosen) chosen - skin.id else chosen + skin.id
                                    }
                                }
                            }
                        }
                        if (state.busy || state.library.items.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
                if (rail) ConsoleRail(skinSystems, system) { it?.let(model::system) }
            }
        }
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false },
        title = { Text(stringResource(R.string.skin_remove, chosen.size)) },
        text = { Text(stringResource(R.string.skin_remove_hint)) },
        confirmButton = { TextButton({ model.remove(chosen.toSet()); finishEdit() }) {
            Text(stringResource(R.string.delete_action), color = colors.error)
        } },
        dismissButton = { TextButton({ deleting = false }) { Text(stringResource(R.string.cancel_action)) } })
    visible.firstOrNull { it.id == preview }?.let { skin ->
        val position = state.library.positions.getValue(skin.id)
        val tier by remember(system, position) { model.badge(system, position) }
            .collectAsStateWithLifecycle(AccessTier.Free)
        LaunchedEffect(state.appliedId) {
            if (state.appliedId == skin.id) {
                model.consumeApplied()
                preview = null
                close?.invoke()
            }
        }
        if (expanded) {
            val source = state.library.previewFor(skin, landscape) ?: return@let
            PreviewDialog(source, source.layout(landscape) ?: return@let) { preview = null }
        } else {
            SkinPreview(skin, skin == active, tier, state.busy, landscape, { preview = null }) { model.apply(skin) }
        }
    }
}

@Composable
private fun SkinFilters(only: Boolean, filter: (Boolean) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.clip(GameShapes.pill).background(GamePalette.glass).selectableGroup().padding(4.dp)) {
        listOf(R.string.skin_library, R.string.skin_favorites).forEachIndexed { i, label ->
            val current = only == (i == 1)
            val tint = if (current) colors.onPrimary else colors.onSurfaceVariant
            Row(Modifier.weight(1f).heightIn(min = 40.dp).clip(GameShapes.pill)
                .then(if (current) Modifier.background(colors.primary) else Modifier)
                .selectable(current, role = Role.Tab) { filter(i == 1) }.padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(if (i == 0) R.drawable.ic_skins else R.drawable.ic_heart), null,
                    Modifier.size(18.dp), tint = tint)
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = tint)
            }
        }
    }
}

@Composable
private fun SkinSystems(selected: Console, select: (Console) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        val minimum = 48.dp * density.fontScale.coerceAtLeast(1f)
        // Leave a hint of the next system when all seven controls cannot fit.
        val width = if (maxWidth >= minimum * skinSystems.size) maxWidth / skinSystems.size
            else maxOf(minimum, maxWidth / 5.5f)
        LaunchedEffect(selected, scroll.maxValue, width, density) {
            val center = with(density) { (width * (skinSystems.indexOf(selected) + .5f)).roundToPx() }
            scroll.animateScrollTo((center - scroll.viewportSize / 2).coerceIn(0, scroll.maxValue))
        }
        Row(Modifier.horizontalScroll(scroll).selectableGroup()) {
            skinSystems.forEach { system ->
                val current = system == selected
                Column(Modifier.width(width).clip(MaterialTheme.shapes.medium)
                    .selectable(current, role = Role.Tab) { select(system) }.padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ConsoleFilterImage(system, current, Modifier.size(28.dp))
                    Text(system.skinLabel(), style = GameType.tab(system.skinLabel()),
                        color = if (current) colors.primary else colors.onSurfaceVariant)
                    Spacer(Modifier.size(26.dp, 3.dp).then(
                        if (current) Modifier.background(colors.primary, GameShapes.pill) else Modifier))
                }
            }
        }
    }
}
