package com.vutheanh.gameemuandroid.ui.screen.player

import android.content.ActivityNotFoundException
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.SkinAction
import com.vutheanh.gameemuandroid.domain.model.SkinLibrary
import com.vutheanh.gameemuandroid.emulator.Console
import com.vutheanh.gameemuandroid.ui.components.*
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes
import com.vutheanh.gameemuandroid.ui.theme.PlayerColors

@Composable
internal fun PlayerScreen(
    model: PlayerViewModel, gameId: String, slot: Long?, library: SkinLibrary,
    skinPicker: @Composable (Console, () -> Unit) -> Unit, park: () -> Unit, exit: () -> Unit
) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val session = model.session
    // A restored navigation entry can outlive the process that owned the native session.
    var opened by rememberSaveable(gameId) { mutableStateOf(false) }
    LaunchedEffect(model) { model.start(gameId, slot, opened) }
    LaunchedEffect(state.playing) { if (state.playing) opened = true }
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
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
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
                val wide = maxWidth > maxHeight
                val skin = library.playable(state.console, wide)
                val layout = skin?.layout(wide)
                val fallback: @Composable () -> Unit = {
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
                }
                if (skin == null || layout == null) fallback()
                else SkinController(skin, layout, session, state.active, state.preferences, state.held,
                    action = { button ->
                        when (button) {
                            SkinAction.Menu -> model.pause()
                            SkinAction.Speed -> model.speed(if (state.speed == 1) 2 else 1, resume = true)
                            SkinAction.HoldSpeed -> Unit // Handled on both press and release.
                            SkinAction.QuickSave -> model.quickSave()
                            SkinAction.QuickLoad -> model.quickLoad()
                        }
                    }, holdSpeed = model::holdSpeed, fallback = fallback)
                if (state.panel != PlayerPanel.Game) PauseMenu(model, state, skinPicker, park)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PauseMenu(model: PlayerViewModel, state: PlayerUiState,
                      skinPicker: @Composable (Console, () -> Unit) -> Unit, park: () -> Unit) {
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
    ModalBottomSheet(onDismissRequest = {}, sheetState = sheet, sheetGesturesEnabled = false,
        containerColor = GamePalette.sheet, contentColor = MaterialTheme.colorScheme.onSurface,
        shape = GameShapes.sheet, dragHandle = null) {
        BackHandler {
            if (state.panel == PlayerPanel.Pause) model.resume() else back()
        }
        Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.TopCenter) {
            if (state.busy) {
                CircularProgressIndicator(Modifier.padding(48.dp))
            } else if (state.panel == PlayerPanel.Skins) {
                skinPicker(state.console, back)
            } else if (state.panel == PlayerPanel.Cheats) {
                CheatPanel(state.console, state.codes, model::changeCheats, back)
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
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(Modifier.padding(horizontal = 50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.paused_title), style = MaterialTheme.typography.titleMedium)
                            Text(game.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        RoundAction(R.drawable.ic_close, stringResource(R.string.resume), Modifier.align(Alignment.CenterEnd), model::resume)
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PauseAction(R.drawable.img_gem_play, R.string.resume, model::resume)
                        PauseAction(R.drawable.img_gem_save, R.string.new_save, model::save)
                        PauseAction(R.drawable.img_gem_hold, R.string.hold_title, { model.panel(PlayerPanel.Hold) }, state.held.isNotEmpty())
                        PauseAction(R.drawable.img_gem_camera, R.string.screenshot, ::capture)
                    }
                    GroupPanel {
                        GameRow(R.drawable.img_gem_history, stringResource(R.string.history_title), game.saves.size.toString()) {
                            model.panel(PlayerPanel.History)
                        }
                        GameRow(R.drawable.img_gem_fastforward, stringResource(R.string.fast_forward), speedTitle(state.speed)) {
                            model.panel(PlayerPanel.Speed)
                        }
                        GameRow(R.drawable.img_gem_cheat, stringResource(R.string.cheat_title)) { model.panel(PlayerPanel.Cheats) }
                        GameRow(R.drawable.img_gem_gameskin, stringResource(R.string.skin_choose), last = true) {
                            model.panel(PlayerPanel.Skins)
                        }
                    }
                    GroupPanel {
                        GameRow(R.drawable.img_gem_restart, stringResource(R.string.restart_game)) { model.panel(PlayerPanel.Restart) }
                        GameRow(R.drawable.ic_home, stringResource(R.string.pause_to_library), last = true, onClick = park)
                    }
                    TextButton(model::quit, Modifier.fillMaxWidth()) {
                        Icon(painterResource(R.drawable.img_gem_quit), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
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

@Composable
private fun RowScope.PauseAction(icon: Int, title: Int, action: () -> Unit, selected: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable(onClick = action),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(44.dp).background(GamePalette.glass, GameShapes.pill)
            .border(1.dp, if (selected) colors.primary else GamePalette.edge, GameShapes.pill),
            contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(24.dp),
                tint = if (selected || title == R.string.resume) colors.primary else colors.onSurface)
        }
        Text(stringResource(title), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
    }
}
