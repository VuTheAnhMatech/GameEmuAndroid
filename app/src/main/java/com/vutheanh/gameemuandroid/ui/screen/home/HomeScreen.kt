package com.vutheanh.gameemuandroid.ui.screen.home

import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.ui.components.startupReady
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.ui.components.*
import com.vutheanh.gameemuandroid.ui.theme.*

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
    ReportDrawnWhen { !state.loading }
    CollectMessages(viewModel.effects)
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

    Column(Modifier.fillMaxSize().startupReady("startup_home_${state.games.size}", !state.loading && !state.error)) {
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
