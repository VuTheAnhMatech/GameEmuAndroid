package com.vutheanh.gameemuandroid.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R

@Composable
internal fun GameHeader(settings: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp).heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            Image(painterResource(R.drawable.img_game_logo), stringResource(R.string.app_name),
                Modifier.widthIn(max = 218.dp).fillMaxWidth())
        }
        actions()
        IconButton(settings) {
            Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.tab_settings))
        }
    }
}
