package com.vutheanh.gameemuandroid.ui.screen.home

import com.vutheanh.gameemuandroid.ui.components.profileAvatar
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextOverflow
import com.vutheanh.gameemuandroid.ui.components.RoundAction
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes
import com.vutheanh.gameemuandroid.ui.theme.GameType
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R

private val players = listOf(
    Triple("Nova", R.drawable.img_avatar_2, 864),
    Triple("Echo", R.drawable.img_avatar_5, 735),
    Triple("Mika", R.drawable.img_avatar_1, 623),
    Triple(null, R.drawable.img_avatar_3, 482),
    Triple("Ace", R.drawable.img_avatar_4, 371)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RankingSheet(profile: GamePreferences, dismiss: () -> Unit) {
    val sheet = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheet, containerColor = GamePalette.sheet,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = GameShapes.sheet) {
        Column(
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.img_trophy), null, Modifier.size(44.dp))
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(stringResource(R.string.leaderboard), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.weekly), color = MaterialTheme.colorScheme.primary)
                }
                RoundAction(R.drawable.ic_close, stringResource(R.string.back), onClick = dismiss)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom) {
                for (rank in listOf(2, 1, 3)) {
                    val (name, avatar, minutes) = players[rank - 1]
                    val tint = when (rank) {
                        1 -> MaterialTheme.colorScheme.primary
                        2 -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> GamePalette.amber
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (rank == 1) Image(painterResource(R.drawable.img_parity_crown), null, Modifier.size(36.dp))
                        Image(painterResource(avatar), null, Modifier.size(if (rank == 1) 66.dp else 54.dp))
                        Text(name.orEmpty(), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(stringResource(R.string.play_time, minutes / 60, minutes % 60),
                            style = MaterialTheme.typography.bodySmall, color = tint)
                        Box(Modifier.fillMaxWidth().height((104 - 20 * rank).dp)
                            .background(tint.copy(alpha = .18f), MaterialTheme.shapes.medium),
                            contentAlignment = Alignment.Center) {
                            Text(rank.toString(), style = GameType.console, color = tint)
                        }
                    }
                }
            }
            for (index in 3 until players.size) {
                val (name, avatar, minutes) = players[index]
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (name == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text((index + 1).toString(), style = MaterialTheme.typography.titleMedium)
                        Image(painterResource(if (name == null) profileAvatar(profile.avatar) else avatar), null, Modifier.size(36.dp))
                        Text(name ?: profile.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.play_time, minutes / 60, minutes % 60),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Text(stringResource(R.string.leaderboard_demo), Modifier.padding(top = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}
