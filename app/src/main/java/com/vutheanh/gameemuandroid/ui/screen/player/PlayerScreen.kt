package com.vutheanh.gameemuandroid.ui.screen.player

import android.content.ActivityNotFoundException
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.ui.components.*
import com.vutheanh.gameemuandroid.ui.theme.PlayerColors

@Composable
internal fun PlayerScreen(model: PlayerViewModel, gameId: String, slot: Long?, speed: Int, exit: () -> Unit) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val session = model.session
    LaunchedEffect(model) { model.start(gameId, slot, speed) }
    LaunchedEffect(state.finished) { if (state.finished) exit() }
    CollectEffects(model.effects) { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    PlayerPlayback(session, state.active, state.preferences.respectSilent)
    if (state.finished) return
    BackHandler(state.playing) {
        when (state.panel) {
            PlayerPanel.Game -> model.pause()
            PlayerPanel.Pause -> model.resume()
            else -> model.panel(PlayerPanel.Pause)
        }
    }

    Surface(color = PlayerColors.background, contentColor = PlayerColors.foreground) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp)) {
            val game = state.game
            val error = state.failure
            if (error != null) {
                Column(Modifier.align(Alignment.Center).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(error))
                    Button(exit) { Text(stringResource(R.string.to_library)) }
                }
            } else if (!state.playing || game == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                val wide = maxWidth > maxHeight && maxWidth >= 540.dp
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(model::pause, enabled = state.active) {
                            Text(stringResource(R.string.pause))
                        }
                        Text(game.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium)
                        Text(speedTitle(state.speed), Modifier.padding(horizontal = 12.dp))
                    }
                    PlayerKeys(state.held, preferences = state.preferences) {
                        if (wide) {
                            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                                DirectionPad(session, state.console)
                                Display(session, state.console, Modifier.weight(1f), state.active)
                                ActionPad(session, state.console)
                            }
                        } else {
                            Display(session, state.console, Modifier.weight(1f).fillMaxWidth(), state.active)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                DirectionPad(session, state.console)
                                ActionPad(session, state.console)
                            }
                        }
                    }
                }
                if (state.panel != PlayerPanel.Game) PauseMenu(model, state)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PauseMenu(model: PlayerViewModel, state: PlayerUiState) {
    val game = state.game ?: return
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        confirmValueChange = { it != SheetValue.Hidden })
    val back = { model.panel(PlayerPanel.Pause) }
    val context = LocalContext.current
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) model.screenshot(uri.toString())
    }
    fun capture() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) model.screenshot()
        else try {
            export.launch("GameEmu-${System.currentTimeMillis()}.png")
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.screenshot_error, Toast.LENGTH_SHORT).show()
        }
    }
    ModalBottomSheet(onDismissRequest = {}, sheetState = sheet, sheetGesturesEnabled = false, dragHandle = null) {
        BackHandler {
            if (state.panel == PlayerPanel.Pause) model.resume() else back()
        }
        Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.TopCenter) {
            if (state.busy) {
                CircularProgressIndicator(Modifier.padding(48.dp))
            } else if (state.panel == PlayerPanel.Cheats) {
                CheatPanel(state, model::changeCheats, back)
            } else if (state.panel == PlayerPanel.Hold) {
                HoldPanel(state, model.session, model::hold, back)
            } else if (state.panel == PlayerPanel.History) {
                SaveHistory(game, model::load, model::editSave, back, model::save)
            } else {
                Column(
                    Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp).padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.paused_title), color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge)
                            Text(game.title, style = MaterialTheme.typography.titleLarge, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(model::resume) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.resume))
                        }
                    }
                    Button(model::resume, Modifier.fillMaxWidth()) { Text(stringResource(R.string.resume)) }
                    FilledTonalButton(model::save, Modifier.fillMaxWidth()) { Text(stringResource(R.string.new_save)) }
                    FilledTonalButton({ model.panel(PlayerPanel.History) }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.history_count, game.saves.size))
                    }
                    FilledTonalButton({ model.panel(PlayerPanel.Speed) }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.fast_forward) + "  ·  " + speedTitle(state.speed))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton({ model.panel(PlayerPanel.Cheats) }, Modifier.weight(1f)) {
                            Text(stringResource(R.string.cheat_title))
                        }
                        FilledTonalButton({ model.panel(PlayerPanel.Hold) }, Modifier.weight(1f)) {
                            Text(stringResource(R.string.hold_title) +
                                if (state.held.isEmpty()) "" else " (${state.held.size})")
                        }
                    }
                    OutlinedButton(::capture, Modifier.fillMaxWidth()) { Text(stringResource(R.string.screenshot)) }
                    OutlinedButton({ model.panel(PlayerPanel.Restart) }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.restart_game))
                    }
                    TextButton(model::quit, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.quit_game), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        if (!state.busy && state.panel == PlayerPanel.Speed) SpeedPicker(state.speed, model::speed, back)
        if (!state.busy && state.panel == PlayerPanel.Restart) {
            ConfirmGameAction(stringResource(R.string.restart_game), stringResource(R.string.restart_hint),
                stringResource(R.string.restart_game), back, model::restart)
        }
    }
}
