package com.vutheanh.gameemuandroid.ui.screen.home

import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.emulator.Console
import com.vutheanh.gameemuandroid.ui.components.*
import com.vutheanh.gameemuandroid.ui.theme.*
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(
    viewModel: HomeViewModel,
    settings: () -> Unit,
    choose: () -> Unit,
    help: () -> Unit,
    skinPicker: @Composable (Console, () -> Unit) -> Unit,
    parkedId: String?,
    showSkins: (Console) -> Unit,
    play: (String, Long?, Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    CollectEffects(viewModel.effects) { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    val anchors = LocalGuide.current
    SideEffect { anchors.ready = !state.loading && !state.searching }
    var ranking by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current
    val results = remember(state.games, state.console, state.query) { state.results }
    var checked by remember { mutableStateOf(emptySet<String>()) }
    var deleting by remember { mutableStateOf(emptySet<String>()) }
    fun toggle(id: String) {
        checked = if (id in checked) checked - id else checked + id
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    BackHandler(state.searching) { viewModel.closeSearch() }
    BackHandler(checked.isNotEmpty()) { checked = emptySet() }

    Column(Modifier.fillMaxSize()) {
        if (checked.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(min = 64.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton({ checked = emptySet() }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.cancel_action))
                }
                Text(stringResource(R.string.checked_games, checked.size), Modifier.weight(1f))
                TextButton({ deleting = checked }) {
                    Text(stringResource(R.string.delete_action), color = MaterialTheme.colorScheme.error)
                }
            }
        } else if (state.searching) {
            val request = remember { FocusRequester() }
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::search,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(request),
                shape = MaterialTheme.shapes.extraLarge,
                placeholder = { Text(stringResource(R.string.library_search)) },
                leadingIcon = {
                    IconButton(viewModel::closeSearch) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) IconButton({ viewModel.search("") }) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() })
            )
            LaunchedEffect(Unit) { request.requestFocus() }
        } else {
            GameHeader(settings) {
                if (state.showUpgrade) IconButton(viewModel::upgrade,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                    Image(painterResource(R.drawable.img_iap_vip), stringResource(R.string.pay_upgrade), Modifier.size(26.dp))
                }
                RoundAction(R.drawable.img_gem_search, stringResource(R.string.library_search)) { viewModel.search("") }
            }
        }
        Box(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            val showTools = checked.isEmpty() && !state.searching
            val tools: @Composable RowScope.() -> Unit = {
                if (showTools) {
                    IconButton({ ranking = true }) {
                        Image(painterResource(R.drawable.img_trophy), stringResource(R.string.leaderboard), Modifier.size(30.dp))
                    }
                    RoundAction(R.drawable.img_gem_help, stringResource(R.string.tutorial),
                        Modifier.guideTarget(GuideTarget.Help), help)
                }
            }
            if (state.loading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else if (state.games.isEmpty() && !state.searching) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 30.dp, bottom = 54.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    ControllerArtwork(Modifier.size(200.dp, 128.dp))
                    Text(stringResource(R.string.empty_library), Modifier.widthIn(max = 286.dp),
                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    GlowAction(stringResource(R.string.import_rom), choose,
                        Modifier.guideTarget(GuideTarget.Import).width(264.dp))
                }
                Row(Modifier.align(Alignment.BottomEnd), content = tools)
            } else {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (results.isEmpty()) {
                            Column(Modifier.verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Image(painterResource(R.drawable.img_parity_search_box), null,
                                    Modifier.widthIn(max = 160.dp).fillMaxWidth().aspectRatio(1.5f))
                                Text(stringResource(R.string.search_empty), style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center)
                                TextButton(viewModel::reset) { Text(stringResource(R.string.search_reset)) }
                            }
                        } else key(state.console, state.query) {
                            GameCarousel(results, parkedId, checked, ::toggle) { game ->
                                focus.clearFocus()
                                selected = game.id
                            }
                        }
                    }
                    if (checked.isEmpty()) Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            ConsoleRail(listOf(null, state.preferences.favorite) + (Console.entries - state.preferences.favorite),
                                state.console, viewModel::filter)
                        }
                        Row(content = tools)
                    }
                }
            }
        }
    }
    if (ranking) RankingSheet(state.preferences) { ranking = false }
    state.games.firstOrNull { it.id == selected }?.let { game ->
        val badge by remember(game.position) { viewModel.badge(game) }.collectAsStateWithLifecycle(AccessTier.Free)
        GameDetails(game, badge, skinPicker, parkedId == game.id, state, viewModel,
            { viewModel.closeCheats(); selected = null }, { deleting = setOf(game.id) },
            { slot, label -> viewModel.editSave(game.id, slot, label) }) { slot, live ->
            selected = null
            play(game.id, slot, live)
        }
    }
    if (deleting.isNotEmpty()) {
        ConfirmGameAction(pluralStringResource(R.plurals.remove_games, deleting.size, deleting.size), stringResource(R.string.keep_saves),
            stringResource(R.string.delete_action), { deleting = emptySet() }) {
            viewModel.remove(deleting)
            deleting = emptySet()
            checked = emptySet()
            selected = null
        }
    }
    if (state.total > 0) {
        AlertDialog(onDismissRequest = {}, confirmButton = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            title = { Text(stringResource(R.string.import_progress, state.progress, state.total)) },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) })
    } else if (state.error || state.report != null) {
        val report = state.report
        val title = when {
            state.error -> R.string.library_error
            report?.added == 0 -> R.string.import_none
            else -> R.string.import_done
        }
        ImportPopup(stringResource(title), viewModel::dismiss, stringResource(R.string.done_action),
            viewModel::dismiss, report?.skinSystem?.let { stringResource(R.string.skin_to_list) },
            { viewModel.dismiss(); report?.skinSystem?.let(showSkins) }) {
            if (report != null) {
                Text(stringResource(R.string.import_breakdown, report.gamesAdded, report.skinsAdded,
                    report.duplicates, report.rejected))
                if (report.rejected > 0) Text(stringResource(R.string.import_invalid))
            }
        }
    }
}

@Composable
private fun GameCarousel(games: List<LibraryGame>, parked: String?, checked: Set<String>,
                         toggle: (String) -> Unit, open: (LibraryGame) -> Unit) {
    val list = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val cardWidth = maxWidth.coerceAtMost(460.dp)
        val height = when (games.size) {
            1 -> cardWidth * 1.56f
            2 -> cardWidth * .79f
            else -> cardWidth * .56f
        }.coerceAtMost(maxHeight * .85f).coerceAtLeast(108.dp)
        val margin = ((maxHeight - height) / 2).coerceAtLeast(0.dp)
        LazyColumn(state = list, modifier = Modifier.width(cardWidth).fillMaxHeight(),
            contentPadding = PaddingValues(vertical = margin), verticalArrangement = Arrangement.spacedBy(16.dp),
            flingBehavior = rememberSnapFlingBehavior(list)) {
            itemsIndexed(games, key = { _, game -> game.id }) { index, game ->
                val shape = MaterialTheme.shapes.large
                Column(Modifier.fillMaxWidth().height(height).graphicsLayer {
                    val info = list.layoutInfo
                    val item = info.visibleItemsInfo.firstOrNull { it.index == index }
                    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                    val distance = if (item == null || games.size == 1) 0f else
                        (abs(item.offset + item.size / 2f - center) / item.size.coerceAtLeast(1)).coerceAtMost(1f)
                    scaleX = 1f - distance * .16f
                    scaleY = 1f - distance * .14f
                    alpha = 1f - distance * .33f
                }.clip(shape).background(GamePalette.card).border(1.dp, GamePalette.edge, shape).combinedClickable(
                    onClick = { if (checked.isNotEmpty()) toggle(game.id) else open(game) },
                    onLongClickLabel = stringResource(R.string.select_games), onLongClick = { toggle(game.id) }
                )) {
                    GameArtwork(game, Modifier.fillMaxWidth().weight(1f))
                    Row(Modifier.fillMaxWidth().background(GamePalette.glass).heightIn(min = 48.dp)
                        .padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(game.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (checked.isNotEmpty()) Checkbox(game.id in checked, onCheckedChange = null)
                        else if (cardWidth < 222.dp) {
                            Icon(painterResource(R.drawable.ic_play),
                                stringResource(if (game.id == parked || game.resumeSlot != null) R.string.resume else R.string.play_now),
                                Modifier.background(GamePalette.edge, GameShapes.pill).padding(6.dp).size(18.dp))
                        } else {
                            Text(stringResource(if (game.id == parked || game.resumeSlot != null) R.string.resume else R.string.play_now),
                                Modifier.background(GamePalette.edge, GameShapes.pill).padding(horizontal = 10.dp, vertical = 7.dp),
                                maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GameDetails(
    game: LibraryGame, badge: AccessTier, skinPicker: @Composable (Console, () -> Unit) -> Unit,
    parked: Boolean, state: HomeUiState, model: HomeViewModel, dismiss: () -> Unit, remove: () -> Unit,
    edit: (Long, String?) -> Unit, play: (Long?, Boolean) -> Unit
) {
    var skins by rememberSaveable { mutableStateOf(false) }
    var history by rememberSaveable { mutableStateOf(false) }
    var restart by rememberSaveable { mutableStateOf(false) }
    var pickingSpeed by rememberSaveable { mutableStateOf(false) }
    val console = Console.forExtension(game.extension)
    val speed = console?.let(state.preferences::speedFor) ?: 1
    val cheats = state.cheatGame == game.id
    val back = {
        if (!state.editing) when {
            cheats -> model.closeCheats()
            history -> history = false
            skins -> skins = false
            else -> dismiss()
        }
    }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().gameBackdrop().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            if (cheats && console != null) {
                CheatPanel(console, state.codes, { model.changeCheats(game, it) }, back)
            } else if (skins && console != null) {
                skinPicker(console) { skins = false }
            } else if (history) {
                SaveHistory(game, { play(it, false) }, edit, back)
            } else {
                val resume = parked || game.resumeSave != null
                val overview: @Composable () -> Unit = {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val shape = MaterialTheme.shapes.large
                        GameArtwork(game, Modifier.size(120.dp).clip(shape).border(.75.dp, GamePalette.edge, shape))
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(game.title, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                            Text(game.extension.uppercase() + "  ·  " + Formatter.formatFileSize(LocalContext.current, game.bytes),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                            if (badge != AccessTier.Free) Text(stringResource(
                                if (badge == AccessTier.Reward) R.string.pay_watch else R.string.pay_upgrade))
                            if (resume) Text(if (parked) stringResource(R.string.paused_session)
                                else stringResource(R.string.resume_from, gameDate(requireNotNull(game.resumeSave).savedAt)),
                                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center)
                        }
                        GlowAction(stringResource(if (resume) R.string.resume else R.string.play_now),
                            { play(game.resumeSlot, parked) }, Modifier.width(224.dp), R.drawable.img_gem_resume)
                        if (resume) GlowAction(stringResource(R.string.restart_game), { restart = true },
                            Modifier.width(224.dp), R.drawable.img_gem_restart, secondary = true)
                    }
                }
                val actions: @Composable () -> Unit = {
                    GroupPanel {
                        GameRow(R.drawable.img_gem_history, stringResource(R.string.history_title), game.saves.size.toString()) {
                            history = true
                        }
                        if (console != null) {
                            GameRow(R.drawable.img_gem_cheat, stringResource(R.string.cheat_title)) { model.openCheats(game) }
                            GameRow(R.drawable.img_gem_fastforward, stringResource(R.string.fast_forward), speedTitle(speed)) {
                                pickingSpeed = true
                            }
                            GameRow(R.drawable.img_gem_gameskin, stringResource(R.string.skin_choose)) { skins = true }
                        }
                        PlayOnTvRow()
                        GameRow(R.drawable.img_gem_delete, stringResource(R.string.remove_library), last = true, onClick = remove)
                    }
                }
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    RoundAction(R.drawable.ic_back, stringResource(R.string.back), Modifier.align(Alignment.Start).padding(top = 8.dp), back)
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        if (maxWidth >= 680.dp && maxWidth > maxHeight) {
                            Row(Modifier.widthIn(max = 900.dp).verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                                Box(Modifier.weight(1f)) { overview() }
                                Box(Modifier.weight(1f)) { actions() }
                            }
                        } else {
                            Column(Modifier.widthIn(max = 350.dp).fillMaxHeight().verticalScroll(rememberScrollState())
                                .padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)) {
                                overview()
                                actions()
                            }
                        }
                    }
                }
            }
            if (state.editing) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        }
    }
    if (pickingSpeed && console != null) SpeedPicker(speed, { model.setSpeed(console, it); pickingSpeed = false },
        { pickingSpeed = false })
    if (restart) ConfirmGameAction(stringResource(R.string.restart_game), stringResource(R.string.restart_hint),
        stringResource(R.string.restart_game), { restart = false }) { play(null, false) }
}
