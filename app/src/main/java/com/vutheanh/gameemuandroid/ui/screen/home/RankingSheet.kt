package com.vutheanh.gameemuandroid.ui.screen.home

import com.vutheanh.gameemuandroid.ui.components.profileAvatar
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import androidx.compose.foundation.Image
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
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = sheet) {
        Column(
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(painterResource(R.drawable.img_trophy), null, Modifier.size(64.dp))
            Text(stringResource(R.string.leaderboard), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.weekly), Modifier.padding(bottom = 16.dp), color = MaterialTheme.colorScheme.primary)
            players.forEachIndexed { index, (name, avatar, minutes) ->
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
                        Text(name ?: profile.name, Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.play_time, minutes / 60, minutes % 60),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
