package com.vutheanh.gameemuandroid.ui.screen.browser

import android.text.format.Formatter
import android.webkit.CookieManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.BrowserVisit
import com.vutheanh.gameemuandroid.domain.model.isSkinFile
import com.vutheanh.gameemuandroid.domain.usecase.webHost
import com.vutheanh.gameemuandroid.emulator.Console
import com.vutheanh.gameemuandroid.ui.components.CollectEffects
import com.vutheanh.gameemuandroid.ui.components.GameHeader
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes

private enum class Shortcut(val label: Int, val url: String, val image: Int) {
    Games(R.string.browser_indie, "https://itch.io/games/tag-homebrew", R.drawable.img_cover_1),
    Development(R.string.browser_dev, "https://gbdev.io/", R.drawable.img_cover_0),
    Forum(R.string.browser_forum, "https://www.reddit.com/r/homebrew/", R.drawable.img_cover_2)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowserScreen(viewModel: BrowserViewModel, settings: () -> Unit, skins: (Console) -> Unit, library: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    fun open(text: String) {
        focus.clearFocus()
        viewModel.open(text)
    }
    CollectEffects(viewModel.notices) { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    BackHandler(state.page == null && state.query.isNotEmpty()) { viewModel.start() }

    if (state.page == null) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            GameHeader(settings) { BrowserActions(state, viewModel::panel) }
            BrowserStart(state, viewModel::edit, viewModel::pauseHistory, ::open)
        }
    } else {
        WebPage(state, viewModel)
    }
    state.panel?.let { panel ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.panel(null) },
            sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
        ) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
                .padding(horizontal = 16.dp).padding(bottom = 16.dp).imePadding()) {
                when (panel) {
                    BrowserPanel.History -> HistoryPanel(state.history, ::open, viewModel::remove)
                    BrowserPanel.Downloads -> DownloadsPanel(state.downloads, viewModel, { viewModel.panel(null); skins(it) }) {
                        viewModel.panel(null)
                        library()
                    }
                }
            }
        }
    }
    state.pending?.let { file ->
        AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text(stringResource(if (isSkinFile(file.filename)) R.string.skin_download else R.string.browser_prompt)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(file.filename, style = MaterialTheme.typography.titleMedium)
                    Text(webHost(file.url).orEmpty(), color = MaterialTheme.colorScheme.primary)
                    if (file.size > 0) Text(Formatter.formatShortFileSize(context, file.size))
                    Text(stringResource(if (isSkinFile(file.filename)) R.string.skin_import_hint else R.string.browser_rights))
                }
            },
            confirmButton = {
                Button({ viewModel.confirm(CookieManager.getInstance().getCookie(file.url)) }) {
                    Text(stringResource(R.string.browser_download))
                }
            },
            dismissButton = { TextButton(viewModel::dismiss) { Text(stringResource(R.string.cancel_action)) } }
        )
    }
}

@Composable
internal fun BrowserActions(state: BrowserUiState, show: (BrowserPanel) -> Unit) {
    IconButton({ show(BrowserPanel.History) }) {
        Icon(painterResource(R.drawable.ic_history), stringResource(R.string.browser_history))
    }
    IconButton({ show(BrowserPanel.Downloads) }) {
        BadgedBox(badge = {
            val count = state.downloads.count(Transfer::active)
            if (count > 0) Badge { Text(count.toString()) }
        }) {
            Icon(painterResource(R.drawable.ic_download), stringResource(R.string.browser_downloads))
        }
    }
}

@Composable
internal fun AddressField(query: String, edit: (String) -> Unit, compact: Boolean = false, open: (String) -> Unit) {
    OutlinedTextField(
        value = query, onValueChange = edit, singleLine = true,
        shape = GameShapes.pill, modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = GamePalette.edge,
            unfocusedContainerColor = GamePalette.glass, focusedContainerColor = GamePalette.glass),
        placeholder = { Text(stringResource(R.string.browser_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = if (compact) null else ({ Icon(painterResource(R.drawable.ic_search), null) }),
        trailingIcon = {
            if (query.isNotEmpty()) Row {
                IconButton({ edit("") }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear))
                }
                if (!compact) FilledIconButton({ open(query) }) {
                    Icon(painterResource(R.drawable.ic_forward), stringResource(R.string.browser_search))
                }
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { open(query) })
    )
}

internal fun BrowserVisit.matches(query: String) =
    title.contains(query.trim(), true) || url.contains(query.trim(), true)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrowserStart(state: BrowserUiState, edit: (String) -> Unit, pauseHistory: (Boolean) -> Unit,
                         open: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val term = state.query.trim()
    val recent = if (state.historyPaused) emptyList() else state.history.filter { it.matches(term) }.take(3)
    val compact = WindowInsets.isImeVisible || term.isNotEmpty()
    LazyColumn(
        Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!compact) item {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Icon(painterResource(R.drawable.img_parity_browser), null, Modifier.size(96.dp),
                    tint = if (state.historyPaused) colors.primary else colors.onSurfaceVariant)
                Text(stringResource(R.string.find_game), style = MaterialTheme.typography.titleLarge)
            }
        }
        item(key = "address") { AddressField(state.query, edit, open = open) }
        if (term.isNotEmpty() && '.' !in term && ':' !in term) {
            items(listOf(term, "$term homebrew", "$term GBA", "$term NES")) { suggestion ->
                TextButton({ open(suggestion) }, Modifier.fillMaxWidth()) {
                    Icon(painterResource(R.drawable.ic_search), null)
                    Text(suggestion, Modifier.weight(1f).padding(start = 12.dp), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (term.isEmpty()) {
            item {
                Surface(checked = state.historyPaused, onCheckedChange = pauseHistory,
                    shape = MaterialTheme.shapes.large, color = GamePalette.glass, contentColor = colors.onSurface) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.browser_no_log), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(if (state.historyPaused) R.string.browser_no_log_note else R.string.browser_notice),
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        Switch(state.historyPaused, onCheckedChange = null)
                    }
                }
            }
            item { SectionTitle(R.string.quick_links) }
            item {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth < 320.dp) 2 else 3
                    val cardWidth = (maxWidth - 10.dp * (columns - 1)) / columns
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = columns) {
                        Shortcut.entries.forEach { link ->
                            Surface(onClick = { open(link.url) }, shape = MaterialTheme.shapes.large,
                                modifier = Modifier.width(cardWidth).heightIn(min = 158.dp),
                                border = BorderStroke(.75.dp, GamePalette.edge),
                                color = GamePalette.glass, contentColor = colors.onSurface) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(painterResource(link.image), null, Modifier.fillMaxWidth().height(64.dp),
                                        contentScale = ContentScale.Crop)
                                    Text(webHost(link.url).orEmpty(), Modifier.padding(top = 12.dp),
                                        style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(stringResource(link.label), Modifier.padding(6.dp), textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (recent.isNotEmpty()) {
            item { SectionTitle(R.string.browser_recent) }
            items(recent) { VisitRow(it, open) }
        }
    }
}

@Composable
private fun SectionTitle(label: Int) {
    Text(stringResource(label), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
}
