package com.vutheanh.gameemuandroid.ui.screen.player

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.CheatType
import com.vutheanh.gameemuandroid.domain.model.GameCheat
import com.vutheanh.gameemuandroid.emulator.Console
import com.vutheanh.gameemuandroid.emulator.GameSession
import com.vutheanh.gameemuandroid.emulator.Key
import com.vutheanh.gameemuandroid.ui.components.ActionPad
import com.vutheanh.gameemuandroid.ui.components.ConfirmGameAction
import com.vutheanh.gameemuandroid.ui.components.DirectionPad
import com.vutheanh.gameemuandroid.ui.components.PlayerKeys

private fun CheatType.label() = when (this) {
    CheatType.CodeBreaker -> R.string.cheat_breaker
    CheatType.Rocky -> R.string.cheat_rocky
    CheatType.GbShark, CheatType.N64Shark -> R.string.cheat_shark
    CheatType.DsReplay, CheatType.SnesReplay, CheatType.GenesisReplay -> R.string.cheat_replay
    else -> R.string.cheat_genie
}

private fun CheatType.hint() = when (this) {
    CheatType.CodeBreaker -> R.string.cheat_format_gba
    CheatType.GbShark -> R.string.cheat_format_gb
    CheatType.N64Shark -> R.string.cheat_format_n64
    CheatType.DsReplay -> R.string.cheat_format_ds
    else -> null
}

@Composable
private fun Heading(title: Int, back: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(back) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        action()
    }
}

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
        Heading(R.string.hold_title, back)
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

@Composable
internal fun CheatPanel(state: PlayerUiState, change: (List<GameCheat>) -> Boolean, back: () -> Unit) {
    val items = state.codes
    var edit by rememberSaveable { mutableStateOf<Int?>(null) }
    var remove by rememberSaveable { mutableStateOf<Int?>(null) }
    var help by rememberSaveable { mutableStateOf(false) }
    fun submit(next: List<GameCheat>) {
        if (change(next)) {
            edit = null
            remove = null
        }
    }
    Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading(R.string.cheat_title, back) {
            TextButton({ help = true }) { Text(stringResource(R.string.cheat_help)) }
        }
        Button({ edit = items.size }, Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_add), null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.cheat_add))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (items.isEmpty()) item {
                Text(stringResource(R.string.cheat_empty), Modifier.padding(vertical = 24.dp))
            }
            itemsIndexed(items) { index, cheat ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(cheat.name, style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(cheat.type.label()), color = MaterialTheme.colorScheme.primary)
                            }
                            Switch(cheat.enabled, { checked ->
                                submit(items.toMutableList().apply { set(index, cheat.copy(enabled = checked)) })
                            }, Modifier.semantics { contentDescription = cheat.name })
                        }
                        Text(cheat.code, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium)
                        Row(Modifier.align(Alignment.End)) {
                            TextButton({ edit = index }) { Text(stringResource(R.string.cheat_edit)) }
                            TextButton({ remove = index }) {
                                Text(stringResource(R.string.delete_action), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
    if (help) AlertDialog(
        onDismissRequest = { help = false },
        title = { Text(stringResource(R.string.cheat_help)) },
        text = { Text(stringResource(R.string.cheat_help_text), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton({ help = false }) { Text(stringResource(R.string.done_action)) } }
    )
    remove?.let { index ->
        ConfirmGameAction(stringResource(R.string.cheat_delete), items[index].name,
            stringResource(R.string.delete_action), { remove = null }) {
            submit(items.filterIndexed { i, _ -> i != index })
        }
    }
    edit?.let { index ->
        CheatEditor(items.getOrNull(index), state.console, { edit = null }) { cheat ->
            val next = items.toMutableList()
            if (index == next.size) next.add(cheat) else next[index] = cheat
            submit(next)
        }
    }
}

@Composable
private fun CheatEditor(original: GameCheat?, console: Console, dismiss: () -> Unit, save: (GameCheat) -> Unit) {
    val types = CheatType.forSystem(console)
    var name by rememberSaveable { mutableStateOf(original?.name.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(original?.type ?: types.first()) }
    var code by rememberSaveable { mutableStateOf(original?.code.orEmpty()) }
    val normalized = type.normalize(code)
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(if (original == null) R.string.cheat_add else R.string.cheat_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(stringResource(R.string.cheat_name)) })
                Text(stringResource(R.string.cheat_type), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    types.forEach {
                        FilterChip(type == it, { type = it }, label = { Text(stringResource(it.label())) })
                    }
                }
                Text(stringResource(R.string.cheat_hint, type.example))
                type.hint()?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                OutlinedTextField(code, { code = it.take(2048) }, Modifier.fillMaxWidth(),
                    minLines = 2, maxLines = 5, label = { Text(stringResource(R.string.cheat_value)) },
                    isError = code.isNotBlank() && normalized == null)
                if (code.isNotBlank() && normalized == null) {
                    Text(stringResource(R.string.cheat_invalid), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button({
                if (normalized != null) save(GameCheat(name.trim(), type, normalized, original?.enabled ?: true))
            }, enabled = name.isNotBlank() && normalized != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(dismiss) { Text(stringResource(R.string.cancel_action)) } }
    )
}
