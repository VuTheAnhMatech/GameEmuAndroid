package com.vutheanh.gameemuandroid.ui.screen.intro

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import com.vutheanh.gameemuandroid.ui.components.GlowAction
import com.vutheanh.gameemuandroid.ui.components.IntroVideo
import com.vutheanh.gameemuandroid.ui.components.gameBackdrop
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.ui.components.consoleArt
import com.vutheanh.gameemuandroid.ui.components.startupReady
import kotlinx.coroutines.launch

private data class Page(val title: Int, val body: Int, val movie: Int = 0, val image: Int = 0)
private val pages = listOf(
    Page(R.string.intro_welcome, R.string.intro_welcome_body, R.raw.intro_1, R.drawable.img_intro_1),
    Page(R.string.intro_library, R.string.intro_library_body, R.raw.intro_2, R.drawable.img_intro_2),
    Page(R.string.intro_console, R.string.intro_console_body),
    Page(R.string.intro_ready, R.string.intro_ready_body, R.raw.intro_4, R.drawable.img_intro_4)
)

@Composable
internal fun IntroScreen(viewModel: IntroViewModel, onFinished: () -> Unit) {
    ReportDrawn()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val finish by rememberUpdatedState(onFinished)
    val context = LocalContext.current
    LaunchedEffect(state.done) {
        if (state.done) {
            if (state.saveFailed) Toast.makeText(context, R.string.preference_error, Toast.LENGTH_LONG).show()
            finish()
        }
    }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val index = pager.currentPage
    val last = index == pages.lastIndex
    fun go(page: Int) {
        scope.launch { pager.animateScrollToPage(page.coerceIn(pages.indices)) }
    }
    BackHandler(index > 0) { go(index - 1) }

    Scaffold(Modifier.gameBackdrop(), containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        contentColor = MaterialTheme.colorScheme.onSurface) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).startupReady("startup_intro"), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (index > 0) IconButton({ go(index - 1) }) {
                    Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                } else Spacer(Modifier.width(48.dp))
                LinearProgressIndicator(progress = { (index + 1f) / pages.size }, modifier = Modifier.weight(1f).padding(12.dp))
                if (last) {
                    Text(stringResource(R.string.step_number, index + 1, pages.size),
                        Modifier.padding(12.dp), style = MaterialTheme.typography.labelLarge)
                } else TextButton(viewModel::finish, enabled = !state.saving) {
                    Text(stringResource(R.string.intro_skip))
                }
            }
            HorizontalPager(pager, Modifier.weight(1f), userScrollEnabled = !state.saving) { pageIndex ->
                val page = pages[pageIndex]
                BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
                    val wide = maxWidth >= 620.dp && maxHeight < 500.dp
                    val art: @Composable () -> Unit = {
                        if (page.movie == 0) {
                            Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)) {
                                IntroVideo(R.raw.intro_1, R.drawable.img_intro_1, pageIndex == pager.settledPage,
                                    Modifier.matchParentSize())
                                Box(Modifier.background(GamePalette.canvas.copy(.76f)).padding(12.dp)) {
                                    ConsoleGrid(state.console, wide, viewModel::select)
                                }
                            }
                        } else IntroVideo(page.movie, page.image, pageIndex == pager.settledPage,
                            Modifier.fillMaxWidth().aspectRatio(1.44f).clip(MaterialTheme.shapes.extraLarge))
                    }
                    val description: @Composable () -> Unit = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(stringResource(page.title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                            Text(stringResource(page.body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (wide) {
                        Row(Modifier.widthIn(max = 960.dp).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { art() }
                            Box(Modifier.weight(1f)) { description() }
                        }
                    } else {
                        Column(Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (page.movie == 0) { description(); art() } else { art(); description() }
                        }
                    }
                }
            }
            GlowAction(stringResource(if (last) R.string.intro_start else R.string.guide_next),
                { if (last) viewModel.finish() else go(index + 1) },
                Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(20.dp),
                enabled = !state.saving && !pager.isScrollInProgress)
        }
    }
}

@Composable
private fun ConsoleGrid(selected: Console, wide: Boolean, select: (Console) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val columns = if (wide) 4 else 3
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Console.entries.chunked(columns).forEach { consoles ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val gap = (columns - consoles.size) / 2f
                if (gap > 0) Spacer(Modifier.weight(gap))
                consoles.forEach { console ->
                    val active = selected == console
                    Surface(selected = active, onClick = { select(console) }, modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.large,
                        border = androidx.compose.foundation.BorderStroke(if (active) 2.dp else 1.dp,
                            if (active) colors.primary else GamePalette.edge),
                        color = if (active) colors.primaryContainer else GamePalette.sheet.copy(.72f),
                        contentColor = if (active) colors.primary else colors.onSurface) {
                        Column(Modifier.padding(vertical = if (wide) 6.dp else 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painterResource(consoleArt(console)), null, Modifier.size(if (wide) 44.dp else 56.dp))
                            Text(if (console == Console.GB) stringResource(R.string.intro_gb) else console.name,
                                style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                        }
                    }
                }
                if (gap > 0) Spacer(Modifier.weight(gap))
            }
        }
    }
}
