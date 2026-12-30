package com.vutheanh.gameemuandroid.ui.screen.settings

import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import com.vutheanh.gameemuandroid.ui.components.PlayOnTvRow
import com.vutheanh.gameemuandroid.ui.theme.GameType
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.RestoreResult
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.model.playerName
import com.vutheanh.gameemuandroid.ui.components.AppButton
import com.vutheanh.gameemuandroid.ui.components.AppButtonStyle
import com.vutheanh.gameemuandroid.ui.components.GameRow
import com.vutheanh.gameemuandroid.ui.components.GroupPanel
import com.vutheanh.gameemuandroid.ui.components.RoundAction
import com.vutheanh.gameemuandroid.ui.components.gameBackdrop
import com.vutheanh.gameemuandroid.ui.components.profileAvatar
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes
import com.vutheanh.gameemuandroid.utils.UrlHelper
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(viewModel: SettingsViewModel, privacyOptions: @Composable () -> Unit, back: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val buttonModifier = Modifier.fillMaxWidth()

    val prefs = uiState.preferences
    var panel by rememberSaveable { mutableStateOf<SettingsPanel?>(null) }
    val close = { panel = null }
    LaunchedEffect(uiState.saveError) {
        if (uiState.saveError) {
            Toast.makeText(context, R.string.preference_error, Toast.LENGTH_LONG).show()
            viewModel.dismissError()
        }
    }
    panel?.let { current ->
        ModalBottomSheet(onDismissRequest = close, containerColor = GamePalette.sheet, shape = GameShapes.sheet,
            contentColor = MaterialTheme.colorScheme.onSurface,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
            )) {
            Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(current.title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    RoundAction(R.drawable.ic_close, stringResource(R.string.back), onClick = close)
                }
                when (current) {
                    SettingsPanel.Profile -> EditProfile(prefs) { name, avatar ->
                        viewModel.edit { it.copy(name = name, avatar = avatar) }
                        close()
                    }
                    SettingsPanel.Touch, SettingsPanel.Pad -> {
                        val touch = current == SettingsPanel.Touch
                        PlayerPicker(if (touch) prefs.touchPlayer else prefs.padPlayer) { player ->
                            viewModel.edit { if (touch) it.copy(touchPlayer = player) else it.copy(padPlayer = player) }
                            close()
                        }
                    }
                    SettingsPanel.Privacy, SettingsPanel.Terms -> {
                        Text(stringResource(R.string.draft_notice), color = MaterialTheme.colorScheme.primary)
                        Text(stringResource(if (current == SettingsPanel.Privacy) R.string.privacy_body else R.string.terms_body))
                        Text(SUPPORT_EMAIL, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    Scaffold(
        modifier = Modifier.gameBackdrop(),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center) {
                RoundAction(R.drawable.ic_back, stringResource(R.string.back), Modifier.align(Alignment.CenterStart), back)
                Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.titleLarge)
            }
        }
    ) { insets ->
        Box(
            modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(onClick = { panel = SettingsPanel.Profile }, shape = GameShapes.panel,
                    color = GamePalette.glass, contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(.75.dp, GamePalette.edge)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Image(painterResource(profileAvatar(prefs.avatar)), null, Modifier.size(60.dp))
                        Column(Modifier.weight(1f)) {
                            Text(prefs.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.profile_edit), color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge)
                        }
                        Icon(painterResource(R.drawable.img_gem_profileedit), null, Modifier.size(24.dp))
                    }
                }
                if (uiState.enabled) {
                    if (uiState.premium) Text(stringResource(R.string.pay_active))
                    if (uiState.busy) {
                        CircularProgressIndicator()
                    } else {
                        if (!uiState.premium) {
                            PremiumBanner(viewModel::upgrade)
                        }
                        AppButton(
                            stringResource(R.string.pay_restore), viewModel::restore,
                            buttonModifier, style = AppButtonStyle.Secondary
                        )
                        uiState.restore?.let {
                            Text(stringResource(when (it) {
                                RestoreResult.Restored -> R.string.pay_restored
                                RestoreResult.NothingOwned -> R.string.pay_none
                                RestoreResult.Unavailable -> R.string.pay_error
                            }))
                        }
                    }
                }
                GameControls(prefs, viewModel::edit) { panel = it }
                GroupPanel { PlayOnTvRow(last = true) }
                Section(R.string.support_heading) {
                    val subject = stringResource(R.string.app_name)
                    val noEmail = stringResource(R.string.no_email, SUPPORT_EMAIL)
                    GameRow(R.drawable.img_gem_contact, stringResource(R.string.contact_support)) {
                        if (!UrlHelper.sendEmail(context, SUPPORT_EMAIL, subject)) {
                            Toast.makeText(context, noEmail, Toast.LENGTH_LONG).show()
                        }
                    }
                    GameRow(R.drawable.img_gem_privacy, stringResource(R.string.privacy_heading)) { panel = SettingsPanel.Privacy }
                    GameRow(R.drawable.img_gem_terms, stringResource(R.string.terms_heading), last = true) { panel = SettingsPanel.Terms }
                }
                Text(stringResource(R.string.system_settings), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary)
                privacyOptions()
                // Ngôn ngữ riêng của app do hệ thống quản lý (Android 13+), đọc từ locale config sinh tự động.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    AppButton(
                        text = stringResource(R.string.app_language),
                        onClick = { UrlHelper.openAppLanguageSettings(context) },
                        modifier = buttonModifier,
                        icon = R.drawable.ic_language,
                        style = AppButtonStyle.Secondary
                    )
                }
                AppButton(
                    text = stringResource(R.string.open_app_settings),
                    onClick = {
                        if (!UrlHelper.openAppSettings(context)) {
                            Toast.makeText(context, R.string.app_settings_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = buttonModifier,
                    icon = R.drawable.ic_settings,
                    style = AppButtonStyle.Outline
                )
                Text(
                    stringResource(R.string.app_version, uiState.appVersion),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp)
                )
            }
        }
    }
}

private const val SUPPORT_EMAIL = "feedback.vietnamtourism@gmail.com"

private enum class SettingsPanel(val title: Int) {
    Profile(R.string.profile_edit), Touch(R.string.touch_controller), Pad(R.string.physical_controller),
    Privacy(R.string.privacy_heading), Terms(R.string.terms_heading)
}

@Composable
private fun EditProfile(prefs: GamePreferences, save: (String, Int) -> Unit) {
    var avatar by rememberSaveable { mutableIntStateOf(prefs.avatar) }
    var name by rememberSaveable { mutableStateOf(prefs.name) }
    val valid = playerName(name)
    OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
        modifier = Modifier.fillMaxWidth(), isError = valid == null,
        label = { Text(stringResource(R.string.profile_name)) },
        supportingText = { Text(stringResource(R.string.profile_hint)) })
    Text(stringResource(R.string.profile_picture), style = MaterialTheme.typography.titleMedium)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..20).chunked(5).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                group.forEach { id ->
                    Surface(selected = avatar == id, onClick = { avatar = id },
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                        shape = GameShapes.pill,
                        color = if (avatar == id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Image(painterResource(profileAvatar(id)), stringResource(R.string.avatar_number, id), Modifier.padding(5.dp))
                    }
                }
            }
        }
    }
    Button({ valid?.let { save(it, avatar) } }, Modifier.fillMaxWidth(), enabled = valid != null) {
        Text(stringResource(R.string.save))
    }
}

@Composable
private fun PlayerPicker(selected: Int, select: (Int) -> Unit) {
    GroupPanel(Modifier.selectableGroup()) {
        for (number in 1..4) {
            Row(Modifier.fillMaxWidth().selectable(selected == number, role = Role.RadioButton) { select(number) }
                .heightIn(min = 54.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.player_number, number), Modifier.weight(1f))
                RadioButton(selected == number, onClick = null)
            }
        }
    }
    Text(stringResource(R.string.port_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Section(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    GroupPanel(content = content)
}

@Composable
private fun Toggle(title: Int, checked: Boolean, update: (Boolean) -> Unit) {
    Row(Modifier.toggleable(checked, role = Role.Switch, onValueChange = update)
        .heightIn(min = 54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), Modifier.weight(1f))
        Switch(checked, onCheckedChange = null)
    }
}

@Composable
private fun GameControls(prefs: GamePreferences, edit: ((GamePreferences) -> GamePreferences) -> Unit,
                         open: (SettingsPanel) -> Unit) {
    Section(R.string.game_controls) {
        GameRow(R.drawable.img_gem_hold, stringResource(R.string.touch_controller),
            stringResource(R.string.player_number, prefs.touchPlayer)) { open(SettingsPanel.Touch) }
        GameRow(R.drawable.img_gem_controllericon, stringResource(R.string.physical_controller),
            stringResource(R.string.player_number, prefs.padPlayer)) { open(SettingsPanel.Pad) }
        val opacityLabel = stringResource(R.string.controller_opacity)
        val slider = key(prefs.opacity) { rememberSliderState(value = prefs.opacity / 100f) }
        Column(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp)) {
            Row {
                Text(opacityLabel, Modifier.weight(1f))
                Text(stringResource(R.string.opacity_value, (slider.value * 100).roundToInt()), color = MaterialTheme.colorScheme.primary)
            }
            Slider(state = slider, onValueChange = { slider.value = it }, onValueChangeFinished = {
                val percent = (slider.value * 100).roundToInt()
                edit { it.copy(opacity = percent) }
            }, modifier = Modifier.semantics { contentDescription = opacityLabel })
        }
        Toggle(R.string.haptics, prefs.buttonHaptics) { on -> edit { it.copy(buttonHaptics = on) } }
        Toggle(R.string.stick_vibration, prefs.stickHaptics) { on -> edit { it.copy(stickHaptics = on) } }
        Toggle(R.string.silent_mode, prefs.respectSilent) { on -> edit { it.copy(respectSilent = on) } }
    }
}

@Composable
private fun PremiumBanner(upgrade: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val title = stringResource(R.string.premium_gaming)
    val shift = rememberInfiniteTransition(label = "diamond").animateFloat(
        -3f, 3f, infiniteRepeatable(tween(1450), RepeatMode.Reverse), label = "float")
    Surface(onClick = upgrade, shape = MaterialTheme.shapes.large, color = GamePalette.warm,
        border = BorderStroke(1.dp, colors.primary)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = GameType.action(title), color = GamePalette.light)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.pay_upgrade), Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    Icon(painterResource(R.drawable.img_gem_chevron), null, Modifier.size(16.dp), tint = colors.primary)
                }
            }
            Image(painterResource(R.drawable.img_parity_premium_gem), null,
                Modifier.size(68.dp, 85.dp).graphicsLayer { translationY = shift.value.dp.toPx() })
        }
    }
}
