package com.vutheanh.gameemuandroid.ui.components

import android.graphics.BitmapFactory
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.GameSave
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun gameDate(time: Long): String = DateUtils.formatDateTime(
    LocalContext.current, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH
)

@Composable
internal fun GameArtwork(game: LibraryGame, modifier: Modifier, save: GameSave? = game.resumeSave ?: game.saves.firstOrNull()) {
    val image by produceState<ImageBitmap?>(null, game.id, save) {
        value = null
        val path = save?.thumbnail?.path ?: return@produceState
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path)?.asImageBitmap() }
    }
    val preview = image
    if (preview != null) {
        Image(preview, null, modifier, contentScale = ContentScale.Crop)
    } else if (save == null || save == game.resumeSave) {
        val variant = (game.position - 1).coerceAtLeast(0) % 3
        val placeholder = when (variant) {
            1 -> R.drawable.img_gem_placeholderblue
            2 -> R.drawable.img_gem_placeholderpink
            else -> R.drawable.img_gem_placeholder
        }
        Box(modifier.background(GamePalette.card).drawWithCache {
            val glow = Brush.radialGradient(listOf(GamePalette.glows[variant], Color.Transparent),
                center = Offset(size.width / 2, size.height * 1.12f), radius = size.maxDimension * .85f)
            onDrawBehind { drawRect(glow) }
        }, contentAlignment = Alignment.Center) {
            Image(painterResource(placeholder), null, Modifier.sizeIn(maxWidth = 98.dp, maxHeight = 98.dp)
                .fillMaxSize(.72f))
        }
    } else {
        val fallback = when (Console.forExtension(game.extension)) {
            Console.SNES -> R.drawable.img_cover_1
            Console.DS -> R.drawable.img_cover_2
            Console.N64 -> R.drawable.img_cover_3
            Console.NES -> R.drawable.img_cover_4
            Console.GENESIS -> R.drawable.img_cover_5
            Console.GB -> R.drawable.img_cover_6
            else -> R.drawable.img_cover_0
        }
        Image(painterResource(fallback), null, modifier, contentScale = ContentScale.Crop)
    }
}

@Composable
internal fun speedTitle(speed: Int) = if (speed == 0) stringResource(R.string.maximum_speed)
    else stringResource(R.string.speed_multiplier, speed)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpeedPicker(speed: Int, choose: (Int) -> Unit, dismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = GamePalette.sheet, contentColor = MaterialTheme.colorScheme.onSurface,
        shape = GameShapes.sheet,
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)), dragHandle = null) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 78.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 7.dp).size(64.dp, 5.dp)
                    .background(GamePalette.edge, GameShapes.pill))
                Text(stringResource(R.string.fast_forward), Modifier.padding(horizontal = 46.dp),
                    style = MaterialTheme.typography.titleMedium)
                RoundAction(R.drawable.ic_close, stringResource(R.string.cancel_action), Modifier.align(Alignment.CenterEnd), dismiss)
            }
            GroupPanel {
                LazyColumn {
                    items(listOf(1, 2, 3, 4, 0)) { rate ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .selectable(rate == speed, role = Role.RadioButton) { choose(rate) }
                            .padding(start = 20.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(speedTitle(rate), Modifier.weight(1f))
                            RadioButton(rate == speed, onClick = null)
                        }
                        if (rate != 0) HorizontalDivider(color = GamePalette.divider)
                    }
                    item {
                        Text(stringResource(R.string.speed_audio), Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ConfirmGameAction(title: String, body: String, action: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss, title = { Text(title) }, text = { Text(body) },
        confirmButton = { TextButton(confirm) { Text(action, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(dismiss) { Text(stringResource(R.string.cancel_action)) } }
    )
}

@Composable
internal fun SaveHistory(
    game: LibraryGame,
    onLoad: (Long) -> Unit,
    onEdit: (Long, String?) -> Unit,
    back: () -> Unit,
    onSave: (() -> Unit)? = null
) {
    var rename by remember(game.id) { mutableStateOf<GameSave?>(null) }
    var remove by remember(game.id) { mutableStateOf<GameSave?>(null) }
    var load by remember(game.id) { mutableStateOf<GameSave?>(null) }
    Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
            Text(stringResource(R.string.history_count, game.saves.size), style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (onSave != null) item {
                Button(onSave, Modifier.fillMaxWidth()) { Text(stringResource(R.string.new_save)) }
            }
            if (game.saves.isEmpty()) item {
                Text(stringResource(R.string.no_saves), Modifier.padding(vertical = 24.dp))
            }
            items(game.saves, key = { it.slot }) { save ->
                Card(shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        GameArtwork(game, Modifier.size(84.dp, 62.dp).clip(MaterialTheme.shapes.small), save)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            val label = when {
                                save.automatic -> R.string.auto_save
                                save.quick -> R.string.quick_save
                                else -> R.string.manual_save
                            }
                            Text(save.name ?: stringResource(label),
                                maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                            Text(gameDate(save.savedAt), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton({ remove = save }) {
                            Text(stringResource(R.string.delete_action), color = MaterialTheme.colorScheme.error)
                        }
                        if (!save.automatic && !save.quick) TextButton({ rename = save }) { Text(stringResource(R.string.rename_save)) }
                        TextButton({ load = save }) { Text(stringResource(R.string.load)) }
                    }
                }
            }
        }
    }
    rename?.let { item ->
        var label by remember(item) { mutableStateOf(item.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { rename = null },
            title = { Text(stringResource(R.string.rename_save)) },
            text = {
                OutlinedTextField(label, { if (it.length <= 60) label = it }, singleLine = true,
                    label = { Text(stringResource(R.string.save_label)) })
            },
            confirmButton = {
                TextButton({ rename = null; onEdit(item.slot, label.trim()) }, enabled = label.isNotBlank()) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = { TextButton({ rename = null }) { Text(stringResource(R.string.cancel_action)) } }
        )
    }
    remove?.let { item ->
        ConfirmGameAction(stringResource(R.string.delete_save), gameDate(item.savedAt),
            stringResource(R.string.delete_action), { remove = null }) { remove = null; onEdit(item.slot, null) }
    }
    load?.let { item ->
        ConfirmGameAction(stringResource(R.string.load_save), gameDate(item.savedAt),
            stringResource(R.string.load), { load = null }) { load = null; onLoad(item.slot) }
    }
}
