package com.vutheanh.gameemuandroid.ui.screen.skins

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.model.*
import com.vutheanh.gameemuandroid.emulator.Console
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
    val context = LocalContext.current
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
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            model.dismiss()
        }
    }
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

// Only format generated catalog labels. Preserve user-provided names and storage keys.
private val catalogName = Regex("[a-zA-Z0-9]+_([0-9]+)")
private fun ControllerSkin.displayName(): String {
    if (!builtIn) return name
    val number = catalogName.matchEntire(name)?.groupValues?.get(1) ?: return name
    return system.skinLabel() + " " + number
}

@Composable
private fun SkinCard(skin: ControllerSkin, library: SkinLibrary, landscape: Boolean, artHeight: Dp, tier: AccessTier, selected: Boolean, favorite: Boolean, editing: Boolean,
                     checked: Boolean, toggle: () -> Unit, expand: () -> Unit, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val highlighted = if (editing) checked else selected
    val label = skin.displayName()
    val edge = if (highlighted) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, GamePalette.edge)
    Box {
        Card(onClick = open, enabled = !editing || !skin.builtIn, modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large, border = edge,
            colors = CardDefaults.cardColors(containerColor = GamePalette.sheet)) {
            Box(Modifier.fillMaxWidth().height(artHeight)) {
                val source = library.previewFor(skin, landscape)
                val layout = source?.layout(landscape)
                if (layout != null) {
                    SkinArtwork(source, layout, Modifier.fillMaxSize(), thumbnail = true)
                    if (source != skin) {
                        Surface(Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                            color = colors.scrim.copy(.76f), contentColor = colors.onSurface, shape = GameShapes.pill) {
                            Text(stringResource(R.string.skin_fallback), Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (!editing) IconButton(expand, Modifier.align(Alignment.BottomEnd)) {
                        Icon(painterResource(R.drawable.img_skin_expand), stringResource(R.string.skin_fullscreen, label),
                            Modifier.size(32.dp).background(colors.scrim.copy(.66f), GameShapes.pill).padding(7.dp),
                            tint = colors.onSurface)
                    }
                } else {
                    Column(Modifier.align(Alignment.Center).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(painterResource(R.drawable.ic_skins), null, tint = colors.onSurfaceVariant)
                        val title = stringResource(if (landscape) R.string.skin_landscape else R.string.skin_portrait)
                        Text(stringResource(R.string.skin_missing_layout, title), textAlign = TextAlign.Center,
                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (!selected && !editing && tier != AccessTier.Free) {
                    Surface(Modifier.padding(8.dp), shape = GameShapes.pill, color = colors.primary) {
                        val vip = tier == AccessTier.Vip
                        Icon(painterResource(if (vip) R.drawable.img_iap_vip else R.drawable.ic_play),
                            stringResource(if (vip) R.string.pay_upgrade else R.string.pay_watch),
                            Modifier.padding(5.dp).size(16.dp), tint = colors.onPrimary)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().background(if (highlighted) colors.primary.copy(alpha = .12f) else GamePalette.glass)
                .heightIn(min = 48.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (highlighted) colors.primary else colors.onSurface, style = MaterialTheme.typography.labelMedium)
                if (editing) {
                    if (!skin.builtIn) Checkbox(checked, null, Modifier.size(48.dp))
                } else IconButton(toggle, Modifier.size(48.dp)) {
                    Icon(painterResource(if (favorite) R.drawable.ic_heart_filled else R.drawable.ic_heart),
                        stringResource(if (favorite) R.string.skin_unfavorite else R.string.skin_favorite, label),
                        Modifier.size(22.dp), tint = if (favorite) colors.primary else colors.onSurfaceVariant)
                }
            }
        }
        if (selected && !editing) Image(painterResource(R.drawable.img_skin_applied), stringResource(R.string.skin_active),
            Modifier.align(Alignment.TopCenter).offset(y = (-14).dp).size(28.dp, 29.dp))
    }
}

@Composable
private fun SkinPreview(skin: ControllerSkin, active: Boolean, tier: AccessTier, busy: Boolean,
                        landscape: Boolean, close: () -> Unit, apply: () -> Unit) {
    var wide by rememberSaveable(skin.id) {
        mutableStateOf(skin.portrait == null || (landscape && skin.landscape != null && skin.landscape.aspect >= 1f))
    }
    var fullscreen by rememberSaveable(skin.id) { mutableStateOf(false) }
    val layout = skin.layout(wide) ?: skin.layout(!wide)!!
    var confirm by rememberSaveable { mutableStateOf(false) }
    val action = when (tier) {
        AccessTier.Vip -> R.string.pay_upgrade
        AccessTier.Reward -> R.string.pay_watch
        AccessTier.Free -> R.string.skin_apply
    }
    if (fullscreen) {
        PreviewDialog(skin, layout) { fullscreen = false }
        return
    }
    Dialog(onDismissRequest = { if (!busy) close() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(close, enabled = !busy) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.back)) }
                    Text(skin.displayName(), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge)
                    Text(skin.system.skinLabel(), color = MaterialTheme.colorScheme.primary)
                }
                SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = 400.dp).fillMaxWidth()) {
                    listOf(R.string.skin_portrait, R.string.skin_landscape).forEachIndexed { index, title ->
                        SegmentedButton(selected = wide == (index == 1), onClick = { wide = index == 1 },
                            enabled = if (index == 1) (skin.landscape?.aspect ?: 0f) >= 1f else skin.portrait != null,
                            shape = SegmentedButtonDefaults.itemShape(index, 2)) { Text(stringResource(title)) }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp).clickable(
                    enabled = !busy, onClickLabel = stringResource(R.string.skin_fullscreen, skin.displayName())
                ) { fullscreen = true }) {
                    SkinArtwork(skin, layout, Modifier.fillMaxSize())
                    Icon(painterResource(R.drawable.img_skin_expand), null, Modifier.align(Alignment.BottomEnd)
                        .size(44.dp).background(MaterialTheme.colorScheme.scrim.copy(.66f), GameShapes.pill).padding(12.dp))
                }
                Button(if (active) close else { { confirm = true } },
                    Modifier.widthIn(max = 540.dp).fillMaxWidth().padding(bottom = 12.dp).heightIn(min = 48.dp), enabled = !busy) {
                    if (active) Icon(painterResource(R.drawable.ic_skin_selected), stringResource(R.string.skin_active),
                        Modifier.padding(end = 6.dp).size(18.dp))
                    Text(stringResource(if (active) R.string.done_action else action))
                }
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.skin_apply_title, skin.displayName())) },
        text = { Text(stringResource(R.string.skin_apply_hint, skin.system.skinLabel()) +
            if (skin.portrait == null || skin.landscape == null) "\n\n" + stringResource(R.string.skin_orientation_hint) else "") },
        confirmButton = { Button({ confirm = false; apply() }, enabled = !busy) { Text(stringResource(action)) } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.cancel_action)) } })
}

// iPhone uses a 780 × 1688 artboard and an eight-point inset on each edge.
internal fun previewHeight(width: Dp, landscape: Boolean): Dp {
    val ratio = if (landscape) 780f / 1688f else 1688f / 780f
    return (width - 16.dp).coerceAtLeast(0.dp) * ratio + 16.dp
}

@Composable
private fun SkinOrientation(landscape: Boolean, select: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.widthIn(max = 376.dp).fillMaxWidth().selectableGroup().background(GamePalette.glass, GameShapes.pill)) {
        listOf(false, true).forEach { wide ->
            val active = landscape == wide
            Box(Modifier.weight(1f).height(48.dp).clip(GameShapes.pill)
                .selectable(active, role = Role.Tab) { select(wide) }, contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxSize().padding(4.dp)
                    .then(if (active) Modifier.background(GamePalette.edge, GameShapes.pill) else Modifier),
                    contentAlignment = Alignment.Center) {
                    Icon(painterResource(if (wide) R.drawable.img_skin_landscape else R.drawable.img_skin_portrait),
                        stringResource(if (wide) R.string.skin_landscape else R.string.skin_portrait),
                        Modifier.size(24.dp), tint = if (active) colors.primary else colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PreviewDialog(skin: ControllerSkin, layout: SkinLayout, close: () -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        FullSkinPreview(skin, layout, close)
    }
}

@Composable
private fun FullSkinPreview(skin: ControllerSkin, layout: SkinLayout, close: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.scrim)) {
        // Rotate the canvas, never the Activity or the player. Keep the close control upright.
        val turn = layout.wide && maxHeight > maxWidth
        val canvas = if (!turn) Modifier else Modifier.layout { measurable, constraints ->
            val child = measurable.measure(Constraints.fixed(constraints.maxHeight, constraints.maxWidth))
            layout(constraints.maxWidth, constraints.maxHeight) {
                child.placeWithLayer((constraints.maxWidth - child.width) / 2, (constraints.maxHeight - child.height) / 2) {
                    rotationZ = 90f
                }
            }
        }
        SkinArtwork(skin, layout, canvas.fillMaxSize())
        if (skin.recovery) Surface(Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(18.dp),
            color = colors.scrim.copy(.76f), contentColor = colors.onSurface, shape = GameShapes.pill) {
            Text(stringResource(R.string.skin_fallback), Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
        }
        FilledIconButton(close, Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(18.dp).size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = colors.scrim.copy(.65f),
                contentColor = colors.onSurface)) {
            Icon(painterResource(R.drawable.img_skin_collapse), stringResource(R.string.skin_collapse), Modifier.size(24.dp))
        }
    }
}
