package com.vutheanh.gameemuandroid.ui.screen.browser

import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.domain.model.isSkinFile
import android.text.format.Formatter
import android.webkit.CookieManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.BrowserVisit
import com.vutheanh.gameemuandroid.domain.model.DownloadPhase
import com.vutheanh.gameemuandroid.domain.usecase.webHost
import com.vutheanh.gameemuandroid.ui.components.AppButton

@Composable
private fun PanelHeading(title: Int, action: Int, enabled: Boolean, click: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        if (enabled) TextButton(click) { Text(stringResource(action)) }
    }
}

@Composable
internal fun HistoryPanel(history: List<BrowserVisit>, open: (String) -> Unit, remove: (String?) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var clear by rememberSaveable { mutableStateOf(false) }
    val matches = history.filter { it.matches(query) }
    PanelHeading(R.string.browser_history, R.string.browser_clear, history.isNotEmpty()) { clear = true }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (history.isNotEmpty()) item {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                placeholder = { Text(stringResource(R.string.browser_history_hint)) }
            )
        }
        if (matches.isEmpty()) item {
            Text(stringResource(if (history.isEmpty()) R.string.browser_history_empty else R.string.browser_no_results),
                Modifier.padding(vertical = 24.dp))
        }
        items(matches, key = BrowserVisit::url) { visit ->
            VisitRow(visit, open) {
                IconButton({ remove(visit.url) }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.delete_action))
                }
            }
        }
    }
    if (clear) AlertDialog(
        onDismissRequest = { clear = false },
        icon = { Icon(painterResource(R.drawable.ic_private_browser), null, Modifier.size(56.dp)) },
        title = { Text(stringResource(R.string.browser_clear_prompt)) },
        confirmButton = {
            TextButton({ clear = false; remove(null) }) { Text(stringResource(R.string.browser_clear)) }
        },
        dismissButton = { TextButton({ clear = false }) { Text(stringResource(R.string.cancel_action)) } }
    )
}

@Composable
internal fun VisitRow(visit: BrowserVisit, open: (String) -> Unit, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().clickable { open(visit.url) }.heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(R.drawable.ic_history), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(visit.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(visit.url, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant, overflow = TextOverflow.Ellipsis)
        }
        action()
    }
}

@Composable
internal fun DownloadsPanel(downloads: List<Transfer>, model: BrowserViewModel, skins: (Console) -> Unit, library: () -> Unit) {
    PanelHeading(R.string.browser_downloads, R.string.browser_clear_done,
        downloads.any { !it.active }, model::clearFinished)
    LazyColumn(contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (downloads.isEmpty()) item { Text(stringResource(R.string.browser_empty)) }
        if (downloads.any(Transfer::active)) item {
            Text(stringResource(R.string.browser_session), style = MaterialTheme.typography.bodySmall)
        }
        if (downloads.any { it.phase == DownloadPhase.Complete && !isSkinFile(it.request.filename) }) item {
            AppButton(stringResource(R.string.to_library), library, Modifier.fillMaxWidth(), R.drawable.ic_library)
        }
        items(downloads, key = { it.request.url }) { row ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(row.request.filename, style = MaterialTheme.typography.titleMedium)
                    Text(webHost(row.request.url).orEmpty(), style = MaterialTheme.typography.bodySmall)
                    TransferStatus(row)
                    row.report?.skinSystem?.let { system ->
                        AppButton(stringResource(R.string.skin_to_list), { skins(system) }, Modifier.fillMaxWidth(), R.drawable.ic_skins)
                    }
                    if (row.cancellable) {
                        TextButton({ model.cancel(row.request.url) }, Modifier.align(Alignment.End)) {
                            Text(stringResource(R.string.cancel_action))
                        }
                    } else if (!row.active && row.phase != DownloadPhase.Complete) {
                        OutlinedButton({
                            model.retry(row.request, CookieManager.getInstance().getCookie(row.request.url))
                        }, Modifier.align(Alignment.End)) { Text(stringResource(R.string.browser_retry)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferStatus(row: Transfer) {
    val context = LocalContext.current
    fun bytes(n: Long) = Formatter.formatShortFileSize(context, n)
    val colors = MaterialTheme.colorScheme
    when (row.phase) {
        DownloadPhase.Downloading -> {
            if (row.total > 0) {
                LinearProgressIndicator(progress = { (row.bytes.toFloat() / row.total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.browser_size, bytes(row.bytes), bytes(row.total)))
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(bytes(row.bytes))
            }
        }
        DownloadPhase.Importing -> {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(stringResource(R.string.browser_importing))
        }
        DownloadPhase.Queued -> Text(stringResource(R.string.browser_queued))
        DownloadPhase.Cancelled -> Text(stringResource(R.string.browser_cancelled))
        DownloadPhase.Failed -> Text(stringResource(if (row.report == null) R.string.browser_failed
            else if (isSkinFile(row.request.filename)) R.string.skin_invalid else R.string.browser_rejected), color = colors.error)
        DownloadPhase.Complete -> Text(stringResource(R.string.import_done), color = colors.primary)
    }
    row.report?.let {
        Text(stringResource(R.string.import_counts, it.added, it.duplicates, it.rejected),
            style = MaterialTheme.typography.bodyMedium)
    }
}
