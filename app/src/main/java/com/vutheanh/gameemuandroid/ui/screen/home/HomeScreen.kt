package com.vutheanh.gameemuandroid.ui.screen.home

import com.vutheanh.gameemuandroid.ui.components.LocalGuide
import com.vutheanh.gameemuandroid.ui.components.GuideTarget
import com.vutheanh.gameemuandroid.ui.components.guideTarget
import com.vutheanh.gameemuandroid.ui.components.consoleArt
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.emulator.Console
import com.vutheanh.gameemuandroid.ui.components.ConfirmGameAction
import com.vutheanh.gameemuandroid.ui.components.GameArtwork
import com.vutheanh.gameemuandroid.ui.components.GameHeader
import com.vutheanh.gameemuandroid.ui.components.SaveHistory
import com.vutheanh.gameemuandroid.ui.components.SpeedPicker
import com.vutheanh.gameemuandroid.ui.components.gameDate
import com.vutheanh.gameemuandroid.ui.components.speedTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(
    viewModel: HomeViewModel,
    settings: () -> Unit,
    choose: () -> Unit,
    help: () -> Unit,
    play: (String, Long?, Int) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
                IconButton(help, Modifier.guideTarget(GuideTarget.Help)) {
                    Icon(painterResource(R.drawable.ic_help), stringResource(R.string.tutorial))
                }
                IconButton({ ranking = true }) {
                    Image(painterResource(R.drawable.img_trophy), stringResource(R.string.leaderboard), Modifier.size(28.dp))
                }
                IconButton({ viewModel.search("") }) {
                    Icon(painterResource(R.drawable.ic_search), stringResource(R.string.library_search))
                }
            }
        }
        if (state.games.isNotEmpty() && checked.isEmpty()) ConsolePicker(state.console, state.preferences.favorite, viewModel::filter)
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (state.games.isEmpty()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(consoleArt(state.preferences.favorite)), null, Modifier.size(100.dp))
                Text(stringResource(R.string.empty_library), style = MaterialTheme.typography.headlineSmall)
                Button(choose, Modifier.guideTarget(GuideTarget.Import)) { Text(stringResource(R.string.import_rom)) }
                Text(stringResource(R.string.rom_formats), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (results.isEmpty()) {
            Column(
                Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.search_empty), style = MaterialTheme.typography.titleMedium)
                TextButton(viewModel::reset) { Text(stringResource(R.string.search_reset)) }
            }
        } else {
            key(state.console, state.query) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(322.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(results, key = { it.id }) { game ->
                        GameCard(game, checked.isNotEmpty(), game.id in checked, { toggle(game.id) }) {
                            focus.clearFocus()
                            selected = game.id
                        }
                    }
                }
            }
        }
    }
    if (ranking) RankingSheet(state.preferences) { ranking = false }
    state.games.firstOrNull { it.id == selected }?.let { game ->
        val badge by remember(game.position) { viewModel.badge(game) }.collectAsStateWithLifecycle(AccessTier.Free)
        GameDetails(game, badge, { selected = null }, { deleting = setOf(game.id) },
            { slot, label -> viewModel.editSave(game.id, slot, label) }) { slot, speed ->
            selected = null
            play(game.id, slot, speed)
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
        AlertDialog(onDismissRequest = viewModel::dismiss,
            title = { Text(stringResource(if (state.error) R.string.library_error else R.string.import_done)) },
            text = {
                state.report?.let { report ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.import_counts, report.added, report.duplicates, report.rejected))
                        if (report.rejected > 0) Text(stringResource(R.string.invalid_rom))
                    }
                }
            },
            confirmButton = { TextButton(viewModel::dismiss) { Text(stringResource(R.string.done_action)) } })
    }
}

@Composable
private fun ConsolePicker(current: Console?, favorite: Console, select: (Console?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf(null, favorite) + (Console.entries - favorite)) { console ->
            val icon = console?.let(::consoleArt)
            FilterChip(
                selected = current == console,
                onClick = { select(console) },
                label = { Text(console?.name ?: stringResource(R.string.all_systems)) },
                leadingIcon = {
                    if (icon != null) Image(painterResource(icon), null, Modifier.size(22.dp))
                    else Icon(painterResource(R.drawable.ic_library), null, Modifier.size(18.dp))
                },
                shape = MaterialTheme.shapes.large,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.surfaceContainerHigh,
                    selectedContainerColor = colors.primary,
                    selectedLabelColor = colors.onPrimary,
                    selectedLeadingIconColor = colors.onPrimary
                ),
                border = null
            )
        }
    }
}

@Composable
private fun GameCard(game: LibraryGame, selecting: Boolean, checked: Boolean, toggle: () -> Unit, details: () -> Unit) {
    val shape = MaterialTheme.shapes.large
    Card(modifier = Modifier.clip(shape).combinedClickable(
        onClick = if (selecting) toggle else details,
        onLongClickLabel = stringResource(R.string.select_games), onLongClick = toggle
    ), shape = shape, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        GameArtwork(game, Modifier.fillMaxWidth().aspectRatio(16f / 9))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(game.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val system = Console.forExtension(game.extension)?.name ?: game.extension.uppercase()
                Text(if (game.lastPlayed > 0) "$system · ${gameDate(game.lastPlayed)}" else system,
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selecting) Checkbox(checked, onCheckedChange = null)
            else Button(onClick = details, contentPadding = PaddingValues(horizontal = 14.dp)) {
                Icon(painterResource(R.drawable.ic_play), null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(if (game.resumeSlot == null) R.string.play_now else R.string.resume))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GameDetails(
    game: LibraryGame, badge: AccessTier, dismiss: () -> Unit, remove: () -> Unit,
    edit: (Long, String?) -> Unit, play: (Long?, Int) -> Unit
) {
    var history by rememberSaveable { mutableStateOf(false) }
    var restart by rememberSaveable { mutableStateOf(false) }
    var pickingSpeed by rememberSaveable { mutableStateOf(false) }
    var speed by rememberSaveable { mutableIntStateOf(1) }
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val back = { history = false }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheet) {
        BackHandler(history, onBack = back)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            if (history) {
                SaveHistory(game, { play(it, speed) }, edit, back)
            } else {
                Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GameArtwork(game, Modifier.fillMaxWidth().heightIn(max = 220.dp).aspectRatio(16f / 9)
                        .clip(MaterialTheme.shapes.large))
                    Text(game.title, style = MaterialTheme.typography.headlineSmall)
                    Text(game.extension.uppercase() + "  ·  " + Formatter.formatFileSize(LocalContext.current, game.bytes),
                        color = MaterialTheme.colorScheme.primary)
                    if (badge != AccessTier.Free) Text(stringResource(
                        if (badge == AccessTier.Reward) R.string.pay_watch else R.string.pay_upgrade))
                    Button({ play(game.resumeSlot, speed) }, Modifier.fillMaxWidth()) {
                        Text(stringResource(if (game.resumeSlot == null) R.string.play_now else R.string.resume))
                    }
                    if (game.resumeSlot != null) {
                        OutlinedButton({ restart = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.restart_game)) }
                    }
                    FilledTonalButton({ history = true }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.history_count, game.saves.size))
                    }
                    FilledTonalButton({ pickingSpeed = true }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.fast_forward) + "  ·  " + speedTitle(speed))
                    }
                    TextButton(remove, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.remove_library), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    if (pickingSpeed) SpeedPicker(speed, { speed = it; pickingSpeed = false }, { pickingSpeed = false })
    if (restart) ConfirmGameAction(stringResource(R.string.restart_game), stringResource(R.string.restart_hint),
        stringResource(R.string.restart_game), { restart = false }) { play(null, speed) }
}
