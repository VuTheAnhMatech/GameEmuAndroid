package com.vutheanh.gameemuandroid.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R

internal enum class GuideTarget(val title: Int, val hint: Int) {
    Import(R.string.import_rom, R.string.guide_import),
    Add(R.string.add_game, R.string.guide_add),
    Skins(R.string.tab_skins, R.string.guide_skins),
    Browser(R.string.tab_browser, R.string.guide_browser),
    Help(R.string.tutorial, R.string.guide_help)
}

internal class GuideAnchors {
    val bounds = mutableStateMapOf<GuideTarget, Rect>()
    var ready by mutableStateOf(false)
}

internal val LocalGuide = staticCompositionLocalOf { GuideAnchors() }

@Composable
internal fun Modifier.guideTarget(target: GuideTarget): Modifier {
    val anchors = LocalGuide.current
    DisposableEffect(anchors, target) { onDispose { anchors.bounds.remove(target) } }
    return onGloballyPositioned { anchors.bounds[target] = it.boundsInRoot() }
}

@Composable
internal fun LibraryGuide(anchors: GuideAnchors, finish: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(GuideTarget.Import) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val colors = MaterialTheme.colorScheme
    var placed by remember(anchors.ready) { mutableStateOf(false) }
    LaunchedEffect(anchors.ready) {
        if (anchors.ready) {
            // Wait for the empty library button to be measured before choosing step one.
            withFrameNanos { }
            placed = true
        }
    }
    val targets = GuideTarget.entries.filter { anchors.bounds[it]?.isEmpty == false }
    if (!placed || !anchors.ready || GuideTarget.Add !in targets || GuideTarget.Help !in targets) return
    val current = targets.firstOrNull { it.ordinal >= step.ordinal } ?: targets.last()
    val index = targets.indexOf(current)
    val last = index == targets.lastIndex
    val rect = anchors.bounds.getValue(current).translate(-origin)
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }) {
        Canvas(Modifier.fillMaxSize()) {
            val cutout = rect.inflate(7.dp.toPx())
            val radius = 20.dp.toPx()
            val mask = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                addRoundRect(RoundRect(cutout, radius, radius))
            }
            drawPath(mask, colors.scrim.copy(alpha = .8f))
            drawRoundRect(colors.primary, cutout.topLeft, cutout.size,
                androidx.compose.ui.geometry.CornerRadius(radius), style = Stroke(2.dp.toPx()))
        }
        val density = LocalDensity.current
        val above = with(density) { rect.top.toDp() }
        val below = with(density) { rect.bottom.toDp() }
        val top = above > maxHeight - below
        val inset = (if (top) maxHeight - above else below) + 22.dp
        val available = maxHeight - inset
        val narrowHeight = available < 172.dp
        val shift = if (narrowHeight) 0.dp else inset
        Box(Modifier.fillMaxSize().padding(horizontal = 16.dp)
            .padding(top = if (top) 0.dp else shift, bottom = if (top) shift else 0.dp),
            contentAlignment = if (top) Alignment.BottomCenter else Alignment.TopCenter) {
            Surface(Modifier.widthIn(max = 400.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(current.title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.step_number, index + 1, targets.size), color = colors.primary)
                    }
                    Text(stringResource(current.hint), color = colors.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (!last) TextButton(finish) { Text(stringResource(R.string.intro_skip)) }
                        Spacer(Modifier.weight(1f))
                        if (index > 0) IconButton({ step = targets[index - 1] }) {
                            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                        }
                        Button({ if (last) finish() else step = targets[index + 1] }) {
                            Text(stringResource(if (last) R.string.done_action else R.string.guide_next))
                        }
                    }
                }
            }
        }
    }
}

private data class Instruction(val icon: Int, val title: Int, val body: Int)
private val instructions = listOf(
    Instruction(R.drawable.ic_browser, R.string.find_game, R.string.guide_browser),
    Instruction(R.drawable.ic_download, R.string.tutorial_download, R.string.tutorial_download_body),
    Instruction(R.drawable.ic_folder, R.string.tutorial_files, R.string.tutorial_files_body)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GameTutorial(close: () -> Unit, browse: () -> Unit, files: () -> Unit, replay: () -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val page = instructions[index]
    val last = index == instructions.lastIndex
    ModalBottomSheet(onDismissRequest = close, containerColor = GamePalette.sheet,
        contentColor = MaterialTheme.colorScheme.onSurface, shape = GameShapes.sheet, sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 540.dp).fillMaxWidth()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ if (index == 0) close() else index-- }) {
                    Icon(painterResource(if (index == 0) R.drawable.ic_close else R.drawable.ic_back), stringResource(R.string.back))
                }
                Text(stringResource(R.string.tutorial), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.step_number, index + 1, instructions.size), color = MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                instructions.forEachIndexed { number, item ->
                    val active = number == index
                    Surface(selected = active, onClick = { index = number }, modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.large,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Icon(painterResource(item.icon), stringResource(item.title), Modifier.padding(22.dp).size(36.dp),
                            tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(stringResource(page.title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth().background(GamePalette.glass, MaterialTheme.shapes.large).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.img_parity_bot), null, Modifier.size(60.dp))
                Text(stringResource(page.body), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (!last) GlowAction(stringResource(R.string.guide_next), { index++ }, Modifier.fillMaxWidth())
            AppButton(stringResource(if (last) R.string.import_rom else R.string.find_game),
                if (last) files else browse, Modifier.fillMaxWidth(), icon = page.icon, style = AppButtonStyle.Secondary)
            TextButton(replay) {
                Icon(painterResource(R.drawable.ic_help), null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.tutorial_replay))
            }
        }
    }
}
