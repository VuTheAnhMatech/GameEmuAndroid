package com.vutheanh.gameemuandroid.ui.screen.settings

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.model.playerName
import com.vutheanh.gameemuandroid.ui.components.GameRow
import com.vutheanh.gameemuandroid.ui.components.GroupPanel
import com.vutheanh.gameemuandroid.ui.components.profileAvatar
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes
import com.vutheanh.gameemuandroid.ui.theme.GameType
import kotlin.math.roundToInt

internal enum class SettingsPanel(val title: Int) {
    Profile(R.string.profile_edit), Touch(R.string.touch_controller), Pad(R.string.physical_controller),
    Privacy(R.string.privacy_heading), Terms(R.string.terms_heading)
}

@Composable
internal fun EditProfile(prefs: GamePreferences, save: (String, Int) -> Unit) {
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
internal fun PlayerPicker(selected: Int, select: (Int) -> Unit) {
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
internal fun Section(title: Int, content: @Composable ColumnScope.() -> Unit) {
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
internal fun GameControls(prefs: GamePreferences, edit: ((GamePreferences) -> GamePreferences) -> Unit,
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
internal fun PremiumBanner(upgrade: () -> Unit) {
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
