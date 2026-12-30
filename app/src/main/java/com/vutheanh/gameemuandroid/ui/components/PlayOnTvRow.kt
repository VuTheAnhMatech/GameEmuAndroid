package com.vutheanh.gameemuandroid.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.utils.UrlHelper

@Composable
internal fun PlayOnTvRow(last: Boolean = false) {
    val context = LocalContext.current
    var showing by rememberSaveable { mutableStateOf(false) }
    GameRow(R.drawable.img_parity_television, stringResource(R.string.play_tv), last = last) { showing = true }
    if (!showing) return
    var unavailable by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { showing = false },
        icon = { Icon(painterResource(R.drawable.img_parity_television), null, Modifier.size(36.dp)) },
        title = { Text(stringResource(R.string.play_tv)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(if (unavailable) R.string.cast_missing else R.string.cast_guide))
                Text(stringResource(R.string.cast_privacy), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            if (!unavailable) Button({
                if (UrlHelper.openCastSettings(context)) showing = false else unavailable = true
            }) { Text(stringResource(R.string.cast_settings)) }
        },
        dismissButton = { TextButton({ showing = false }) { Text(stringResource(R.string.back)) } }
    )
}
