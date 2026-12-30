package com.vutheanh.gameemuandroid.ui.screen.player

import android.view.HapticFeedbackConstants
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import com.vutheanh.gameemuandroid.domain.model.*
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.emulator.PlayerOutput
import com.vutheanh.gameemuandroid.core.model.Key
import com.vutheanh.gameemuandroid.ui.components.drawArt
import com.vutheanh.gameemuandroid.ui.components.rememberSkinArt

@Composable
internal fun SkinController(
    skin: ControllerSkin, layout: SkinLayout, session: PlayerOutput, active: Boolean,
    prefs: GamePreferences, held: Set<Key>, action: (SkinAction) -> Unit,
    holdSpeed: (Boolean) -> Unit, fallback: @Composable () -> Unit
) {
    val result by rememberSkinArt(skin, layout, false)
    val art = result?.getOrNull()
    if (result == null) {
        CircularProgressIndicator()
        return
    }
    if (art == null) {
        fallback()
        return
    }
    val onButton by rememberUpdatedState(action)
    val onHoldSpeed by rememberUpdatedState(holdSpeed)
    var pressed by remember(layout) { mutableStateOf(emptySet<Key>()) }
    var stick by remember(layout) { mutableStateOf(Offset.Zero) }
    val view = LocalView.current
    val split = skin.system == Console.DS && layout.screens.size == 2
    val tint = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.aspectRatio(layout.aspect)) {
            val alpha = prefs.opacity / 100f
            val background: @Composable () -> Unit = {
                Canvas(Modifier.fillMaxSize()) {
                    drawArt(art, layout, pressed + held, stick, alpha)
                    if (layout.layers.isEmpty()) {
                        layout.buttons.filter { button -> button.keys.any { it in pressed || it in held } }.forEach {
                            val frame = it.frame
                            drawCircle(tint.copy(alpha = .42f), minOf(frame.width * size.width, frame.height * size.height) / 2,
                                Offset((frame.x + frame.width / 2) * size.width, (frame.y + frame.height / 2) * size.height))
                        }
                    }
                }
            }
            if (!layout.overlay) background()
            key(session, split) {
                layout.screens.forEachIndexed { index, frame ->
                    val modifier = Modifier.offset(maxWidth * frame.x, maxHeight * frame.y)
                        .size(maxWidth * frame.width, maxHeight * frame.height)
                    ScreenSurface(session, skin.system, modifier, active, split, index == 1)
                }
            }
            if (layout.overlay) background()
            // One owner for all touch points. A lifted finger must not release a button still held by another.
            Box(Modifier.matchParentSize().pointerInput(layout, active, prefs) {
                if (!active) return@pointerInput
                val captures = mutableMapOf<PointerId, SkinButton>()
                val touch = layout.screens.last()
                var speeding = false
                fun setSpeedHeld(down: Boolean) {
                    if (down == speeding) return
                    speeding = down
                    onHoldSpeed(down)
                }
                fun release() {
                    setSpeedHeld(false)
                    pressed.forEach { session.key(it, false) }
                    pressed = emptySet()
                    stick = Offset.Zero
                    session.stick(0f, 0f)
                    session.touch()
                }
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    try {
                        var event = currentEvent
                        while (true) {
                            val down = mutableSetOf<Key>()
                            var hold = false
                            var axis = Offset.Zero
                            var pen: Offset? = null
                            for (change in event.changes) {
                                change.consume()
                                if (!change.pressed) {
                                    captures.remove(change.id)
                                    continue
                                }
                                val x = change.position.x / size.width
                                val y = change.position.y / size.height
                                if (skin.system == Console.DS && touch.contains(x, y)) {
                                    val fraction = ((y - touch.y) / touch.height - if (split) 0f else .5f) * if (split) 1f else 2f
                                    if (fraction >= 0f) pen = Offset((x - touch.x) / touch.width, fraction)
                                    continue
                                }
                                val button = captures[change.id] ?: layout.buttonAt(x, y) ?: continue
                                val frame = button.frame
                                if (button.analog || button.directions.isNotEmpty()) {
                                    captures[change.id] = button
                                    val delta = Offset((x - frame.x) * 2 / frame.width - 1, (y - frame.y) * 2 / frame.height - 1)
                                    if (button.analog) {
                                        axis = delta / maxOf(1f, delta.getDistance())
                                        if (!change.previousPressed && prefs.stickHaptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    } else {
                                        if (delta.x < -.27f) button.directions["left"]?.let(down::add)
                                        if (delta.x > .27f) button.directions["right"]?.let(down::add)
                                        if (delta.y < -.27f) button.directions["up"]?.let(down::add)
                                        if (delta.y > .27f) button.directions["down"]?.let(down::add)
                                    }
                                }
                                down.addAll(button.keys)
                                if (button.action == SkinAction.HoldSpeed) hold = true
                                else if (!change.previousPressed) button.action?.let(onButton)
                            }
                            setSpeedHeld(hold)
                            if (prefs.buttonHaptics && down.any { it !in pressed }) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            (pressed - down).forEach { session.key(it, false) }
                            (down - pressed).forEach { session.key(it, true) }
                            pressed = down
                            if (skin.system == Console.N64) {
                                stick = axis
                                session.stick(axis.x, -axis.y)
                            }
                            if (skin.system == Console.DS) {
                                if (pen == null) session.touch()
                                else session.touch((pen.x * 256).toInt(), (pen.y * 192).toInt())
                            }
                            if (event.changes.none { it.pressed }) break
                            event = awaitPointerEvent()
                        }
                    } finally {
                        captures.clear()
                        release()
                    }
                }
            })
        }
    }
}

@Composable
private fun ScreenSurface(session: PlayerOutput, system: Console, modifier: Modifier,
                          active: Boolean, split: Boolean, lower: Boolean) {
    AndroidView(modifier = modifier, factory = { context ->
        val surface = if (lower) SurfaceView(context) else GameSurface(context, session)
        surface.keepScreenOn = true
        if (system == Console.GBA) surface.holder.setFixedSize(240, 160)
        surface.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) = session.attach(holder, split, lower)
            override fun surfaceDestroyed(holder: SurfaceHolder) = session.detach(holder)
            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
        })
        surface
    }, update = { if (it is GameSurface) it.accepting = active })
}
