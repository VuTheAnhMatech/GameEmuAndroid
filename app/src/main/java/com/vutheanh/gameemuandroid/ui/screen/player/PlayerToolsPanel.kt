package com.vutheanh.gameemuandroid.ui.screen.player

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.emulator.GameSession
import com.vutheanh.gameemuandroid.emulator.Key
import com.vutheanh.gameemuandroid.ui.components.ActionPad
import com.vutheanh.gameemuandroid.ui.components.DirectionPad
import com.vutheanh.gameemuandroid.ui.components.PlayerKeys
import com.vutheanh.gameemuandroid.ui.components.ToolsHeading

internal fun toggleButton(selected: Set<Key>, key: Key): Set<Key> {
    if (key in selected) return selected - key
    val opposite = when (key) {
        Key.UP -> Key.DOWN
        Key.DOWN -> Key.UP
        Key.LEFT -> Key.RIGHT
        Key.RIGHT -> Key.LEFT
        else -> null
    }
    return selected.filterNot { it == opposite }.toSet() + key
}

@Composable
internal fun HoldPanel(state: PlayerUiState, session: GameSession, apply: (Set<Key>) -> Unit, back: () -> Unit) {
    var mask by rememberSaveable { mutableIntStateOf(state.held.fold(0) { bits, key -> bits or (1 shl key.id) }) }
    val selected = Key.entries.filter { mask and (1 shl it.id) != 0 }.toSet()
    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToolsHeading(R.string.hold_title, back)
        Text(stringResource(R.string.hold_hint), style = MaterialTheme.typography.bodyMedium)
        PlayerKeys(selected, { key ->
            mask = toggleButton(selected, key).fold(0) { bits, item -> bits or (1 shl item.id) }
        }) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                DirectionPad(session, state.console)
                ActionPad(session, state.console)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ mask = 0 }, Modifier.weight(1f), enabled = selected.isNotEmpty()) {
                Text(stringResource(R.string.hold_clear))
            }
            Button({ apply(selected) }, Modifier.weight(1f)) {
                Text(stringResource(R.string.hold_apply, selected.size))
            }
        }
    }
}
