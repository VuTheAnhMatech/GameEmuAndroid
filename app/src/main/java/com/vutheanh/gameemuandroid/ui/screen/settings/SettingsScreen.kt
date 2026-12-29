package com.vutheanh.gameemuandroid.ui.screen.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextOverflow
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.model.playerName
import com.vutheanh.gameemuandroid.ui.components.profileAvatar
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.RestoreResult
import com.vutheanh.gameemuandroid.ui.components.AppButton
import com.vutheanh.gameemuandroid.ui.components.AppButtonStyle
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
        ModalBottomSheet(onDismissRequest = close, sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        )) {
            Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(current.title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    IconButton(close) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.back)) }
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
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_settings)) },
                navigationIcon = {
                    IconButton(back) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                }
            )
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
                Surface(onClick = { panel = SettingsPanel.Profile }, shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Image(painterResource(profileAvatar(prefs.avatar)), null, Modifier.size(60.dp))
                        Column(Modifier.weight(1f)) {
                            Text(prefs.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.profile_edit), color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge)
                        }
                        Icon(painterResource(R.drawable.ic_chevron_right), null)
                    }
                }
                if (uiState.enabled) {
                    if (uiState.premium) Text(stringResource(R.string.pay_active))
                    if (uiState.busy) {
                        CircularProgressIndicator()
                    } else {
                        if (!uiState.premium) {
                            AppButton(stringResource(R.string.pay_upgrade), viewModel::upgrade, buttonModifier)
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
                Section(R.string.support_heading) {
                    val subject = stringResource(R.string.app_name)
                    val noEmail = stringResource(R.string.no_email, SUPPORT_EMAIL)
                    SettingLink(R.string.contact_support) {
                        if (!UrlHelper.sendEmail(context, SUPPORT_EMAIL, subject)) {
                            Toast.makeText(context, noEmail, Toast.LENGTH_LONG).show()
                        }
                    }
                    SettingLink(R.string.privacy_heading) { panel = SettingsPanel.Privacy }
                    SettingLink(R.string.terms_heading) { panel = SettingsPanel.Terms }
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
                        shape = MaterialTheme.shapes.large,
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
    Column(Modifier.selectableGroup()) {
        for (number in 1..4) {
            Row(Modifier.fillMaxWidth().selectable(selected == number, role = Role.RadioButton) { select(number) }
                .heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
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
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), content = content)
    }
}

@Composable
private fun SettingLink(title: Int, detail: String? = null, click: () -> Unit) {
    Row(Modifier.clickable(onClick = click).heightIn(min = 54.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), Modifier.weight(1f))
        if (detail != null) Text(detail, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(18.dp))
    }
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
        SettingLink(R.string.touch_controller, stringResource(R.string.player_number, prefs.touchPlayer)) { open(SettingsPanel.Touch) }
        SettingLink(R.string.physical_controller, stringResource(R.string.player_number, prefs.padPlayer)) { open(SettingsPanel.Pad) }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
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
