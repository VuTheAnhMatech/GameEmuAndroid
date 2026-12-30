package com.vutheanh.gameemuandroid.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.skinLabel
import com.vutheanh.gameemuandroid.emulator.Console
import com.vutheanh.gameemuandroid.ui.theme.*

internal fun Modifier.gameBackdrop() = composed {
    val tile = ImageBitmap.imageResource(R.drawable.img_gem_backgroundtile)
    drawWithCache {
        val pattern = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
        val factor = 36.dp.toPx() / tile.width
        val base = Brush.linearGradient(listOf(GamePalette.warm, GamePalette.canvas),
            start = Offset(size.width * 1.08f, -size.height * .05f),
            end = Offset(size.width * .49f, size.height * .35f))
        val shade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.44f)),
            startY = (size.height - 153.dp.toPx()).coerceAtLeast(0f))
        onDrawBehind {
            drawRect(base)
            scale(factor, pivot = Offset.Zero) { drawRect(pattern, size = size / factor, alpha = .95f) }
            drawRect(shade)
        }
    }
}

@Composable
internal fun RoundAction(@DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick, modifier.size(48.dp).padding(2.dp).background(GamePalette.glass, GameShapes.pill)
        .border(.5.dp, GamePalette.divider, GameShapes.pill)) {
        Icon(painterResource(icon), label, Modifier.size(22.dp))
    }
}

@Composable
internal fun GlowAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
                        @DrawableRes icon: Int? = null, secondary: Boolean = false, enabled: Boolean = true) {
    val surface = if (secondary) GamePalette.ink else GamePalette.amber
    val ink = if (secondary) GamePalette.light else GamePalette.ink
    val glow = if (secondary) GamePalette.amber.copy(alpha = .38f) else GamePalette.light
    val edge = Brush.horizontalGradient(listOf(surface, MaterialTheme.colorScheme.primary, surface))
    Row(modifier.heightIn(min = 52.dp).clip(GameShapes.pill).background(surface).drawWithCache {
        val brush = Brush.radialGradient(listOf(glow, Color.Transparent),
            center = Offset(size.width / 2, size.height * 1.45f), radius = 105.dp.toPx())
        onDrawBehind { drawRect(brush) }
    }.border(1.dp, edge, GameShapes.pill).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(22.dp), tint = ink)
        Text(label, style = GameType.action(label), color = ink, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun GroupPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(GameShapes.panel).background(GamePalette.glass)
        .border(.75.dp, GamePalette.edge, GameShapes.panel), content = content)
}

@Composable
internal fun GameRow(@DrawableRes icon: Int, label: String, value: String? = null,
                     last: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(icon), null, Modifier.size(21.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (value != null) Text(value, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
        Image(painterResource(R.drawable.img_gem_chevron), null, Modifier.size(18.dp))
    }
    if (!last) HorizontalDivider(color = GamePalette.divider)
}

// Match GamesConsolePicker in both orientations. SNES and Genesis use full-colour
// controller artwork, so multiply its luminance by the selection colour.
@Composable
internal fun ConsoleFilterImage(system: Console?, selected: Boolean, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val filter = remember(system, selected, accent) {
        val gray = ColorMatrix().apply { setToSaturation(0f) }
        when {
            !selected -> ColorFilter.colorMatrix(gray)
            system == null -> ColorFilter.tint(accent)
            system == Console.SNES || system == Console.GENESIS -> {
                val gold = ColorMatrix().apply { setToScale(accent.red, accent.green, accent.blue, 1f) }
                gold *= gray
                ColorFilter.colorMatrix(gold)
            }
            else -> null
        }
    }
    Image(painterResource(consoleFilterIcon(system)), null, modifier, colorFilter = filter,
        alpha = if (selected) 1f else .78f)
}

@DrawableRes
private fun consoleFilterIcon(system: Console?) = when (system) {
    null -> R.drawable.img_gem_filter_all
    Console.GBA -> R.drawable.img_gem_filter_gba
    Console.GB -> R.drawable.img_gem_filter_gbc
    Console.N64 -> R.drawable.img_gem_filter_n64
    Console.DS -> R.drawable.img_gem_filter_nds
    Console.NES -> R.drawable.img_gem_filter_nes
    else -> consoleArt(system)
}

@Composable
internal fun ConsoleRail(systems: List<Console?>, selected: Console?, select: (Console?) -> Unit) {
    val scroll = rememberScrollState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(selected, scroll.maxValue, systems) {
        val center = with(density) { (systems.indexOf(selected) * 52 + 26).dp.roundToPx() }
        if (scroll.viewportSize > 0) scroll.animateScrollTo((center - scroll.viewportSize / 2).coerceIn(0, scroll.maxValue))
    }
    Column(Modifier.widthIn(min = 90.dp, max = 114.dp).verticalScroll(scroll).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (system in systems) {
            val current = selected == system
            val label = system?.skinLabel() ?: stringResource(R.string.all_systems)
            Row(Modifier.heightIn(min = 48.dp).clip(GameShapes.pill)
                .then(if (current) Modifier.background(GamePalette.glass).border(.75.dp, GamePalette.edge, GameShapes.pill)
                    else Modifier).selectable(current, role = Role.RadioButton) { select(system) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                ConsoleFilterImage(system, current, Modifier.size(24.dp))
                Text(label, style = if (label.all { it.code < 128 }) GameType.console else MaterialTheme.typography.labelLarge,
                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(.68f))
            }
        }
    }
}

@Composable
internal fun ImportPopup(title: String, dismiss: () -> Unit, action: String, confirm: () -> Unit,
                         secondary: String? = null, secondaryAction: () -> Unit = dismiss,
                         message: @Composable ColumnScope.() -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = dismiss) {
        Column(Modifier.widthIn(max = 350.dp).fillMaxWidth().clip(GameShapes.panel)
            .background(GamePalette.sheet).border(1.dp, GamePalette.edge, GameShapes.panel)
            .verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ControllerArtwork(Modifier.size(120.dp, 76.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant)) { message() }
            GlowAction(action, confirm, Modifier.fillMaxWidth())
            if (secondary != null) TextButton(secondaryAction, Modifier.fillMaxWidth()) {
                Text(secondary, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

// Both layers come from emptyControllerMotion. Animate only the highlight on the outline.
@Composable
internal fun ControllerArtwork(modifier: Modifier) {
    val phase = rememberInfiniteTransition(label = "controller").animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "outline")
    val outline = ImageBitmap.imageResource(R.drawable.img_gem_outline)
    Image(painterResource(R.drawable.img_gem_controller), null, modifier.drawWithCache {
        val tint = Brush.sweepGradient(listOf(GamePalette.light, GamePalette.amber.copy(.25f),
            GamePalette.amber.copy(.05f), GamePalette.amber.copy(.15f), GamePalette.light))
        val dimensions = IntSize(size.width.toInt(), size.height.toInt())
        val paint = Paint()
        onDrawWithContent {
            drawContent()
            drawContext.canvas.withSaveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), paint) {
                drawImage(outline, dstSize = dimensions)
                rotate(phase.value) { drawCircle(tint, radius = size.maxDimension, blendMode = BlendMode.SrcIn) }
            }
        }
    })
}
