package com.vutheanh.gameemuandroid.ui.screen.player

import android.view.SurfaceHolder
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.draw.alpha
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import com.vutheanh.gameemuandroid.core.model.Console
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.emulator.PlayerOutput
import com.vutheanh.gameemuandroid.core.model.Key
import com.vutheanh.gameemuandroid.ui.theme.PlayerColors

private val LocalControls = compositionLocalOf { GamePreferences(opacity = 100) }
private val LocalHeldKeys = compositionLocalOf { emptySet<Key>() }
private val LocalToggleKey = compositionLocalOf<((Key) -> Unit)?> { null }

@Composable
internal fun PlayerKeys(selected: Set<Key>, toggle: ((Key) -> Unit)? = null,
                        preferences: GamePreferences = GamePreferences(opacity = 100), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalControls provides preferences, LocalHeldKeys provides selected, LocalToggleKey provides toggle, content = content)
}

@Composable
internal fun Display(session: PlayerOutput, console: Console, modifier: Modifier, active: Boolean) {
    Box(modifier, contentAlignment = Alignment.Center) {
        val input = Modifier.aspectRatio(console.aspect).pointerInput(session, console) {
            if (console != Console.DS) return@pointerInput
            awaitEachGesture {
                var stylus = awaitFirstDown(requireUnconsumed = false)
                try {
                    while (stylus.pressed) {
                        val x = stylus.position.x * 256 / size.width
                        val y = stylus.position.y * 384 / size.height - 192
                        if (x >= 0 && y >= 0) session.touch(x.toInt(), y.toInt()) else session.touch()
                        stylus.consume()
                        stylus = awaitPointerEvent().changes.firstOrNull { it.id == stylus.id } ?: break
                    }
                } finally {
                    session.touch()
                }
            }
        }
        AndroidView(modifier = input, factory = { context ->
            GameSurface(context, session).apply {
                keepScreenOn = true
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) = session.attach(holder)
                    override fun surfaceDestroyed(holder: SurfaceHolder) = session.detach(holder)
                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
                })
            }
        }, update = { view ->
            view.accepting = active
            if (console == Console.GBA) view.holder.setFixedSize(240, 160)
            else view.holder.setSizeFromLayout()
        })
    }
}

@Composable
private fun Stick(session: PlayerOutput) {
    val choosing = LocalToggleKey.current != null
    val haptic = LocalControls.current.stickHaptics
    val view = LocalView.current
    var position by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.size(80.dp).clip(CircleShape).background(PlayerColors.pad)
        .pointerInput(session, choosing, haptic) {
            if (choosing) return@pointerInput
            awaitEachGesture {
                var input = awaitFirstDown(requireUnconsumed = false)
                if (haptic) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                try {
                    while (input.pressed) {
                        val radius = size.width / 2f
                        val delta = input.position - Offset(radius, radius)
                        val unit = delta / maxOf(radius, delta.getDistance())
                        session.stick(unit.x, -unit.y)
                        position = unit * (radius * 0.58f)
                        input.consume()
                        input = awaitPointerEvent().changes.firstOrNull { it.id == input.id } ?: break
                    }
                } finally {
                    position = Offset.Zero
                    session.stick(0f, 0f)
                }
            }
        }, contentAlignment = Alignment.Center) {
        Box(Modifier.offset { IntOffset(position.x.toInt(), position.y.toInt()) }
            .size(32.dp).clip(CircleShape).background(PlayerColors.action))
    }
}

@Composable
internal fun DirectionPad(session: PlayerOutput, console: Console) {
    Column(Modifier.width(144.dp).alpha(LocalControls.current.opacity / 100f), horizontalAlignment = Alignment.CenterHorizontally) {
        if (console == Console.N64) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PadButton(session, Key.L, "L")
                Stick(session)
            }
        } else if (console in listOf(Console.GBA, Console.DS, Console.SNES)) {
            PadButton(session, Key.L, "L", 80)
        }
        PadButton(session, Key.UP, "▲")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PadButton(session, Key.LEFT, "◀")
            PadButton(session, Key.RIGHT, "▶")
        }
        PadButton(session, Key.DOWN, "▼")
    }
}

@Composable
internal fun ActionPad(session: PlayerOutput, console: Console) {
    Column(Modifier.width(144.dp).alpha(LocalControls.current.opacity / 100f), horizontalAlignment = Alignment.CenterHorizontally) {
        when (console) {
            Console.N64 -> {
                Row {
                    PadButton(session, Key.SELECT, "Z")
                    PadButton(session, Key.X, "C▲")
                    PadButton(session, Key.R, "R")
                }
                Row {
                    PadButton(session, Key.C_LEFT, "C◀")
                    PadButton(session, Key.Y, "C▼")
                    PadButton(session, Key.C_RIGHT, "C▶")
                }
            }
            Console.GENESIS -> Row {
                PadButton(session, Key.L, "X")
                PadButton(session, Key.X, "Y")
                PadButton(session, Key.R, "Z")
            }
            Console.GBA, Console.SNES, Console.DS -> PadButton(session, Key.R, "R", 80)
            else -> Unit
        }
        if (console == Console.SNES || console == Console.DS) {
            Row {
                PadButton(session, Key.Y, "Y", 64)
                PadButton(session, Key.X, "X", 64)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (console == Console.GENESIS) {
                PadButton(session, Key.Y, "A")
                PadButton(session, Key.B, "B")
                PadButton(session, Key.A, "C")
            } else {
                PadButton(session, Key.B, "B", 64)
                PadButton(session, Key.A, "A", 64)
            }
        }
        Row {
            if (console != Console.N64) PadButton(session, Key.SELECT, stringResource(R.string.pad_select), 72)
            PadButton(session, Key.START, stringResource(R.string.pad_start), 72)
        }
    }
}

@Composable
private fun PadButton(session: PlayerOutput, key: Key, label: String, width: Int = 48) {
    var pressed by remember { mutableStateOf(false) }
    val toggle = LocalToggleKey.current
    val haptic = LocalControls.current.buttonHaptics
    val view = LocalView.current
    val held = key in LocalHeldKeys.current
    val round = key == Key.A || key == Key.B
    val color = when {
        held || pressed -> PlayerColors.pressed
        round -> PlayerColors.action
        else -> PlayerColors.pad
    }
    Box(
        Modifier.size(width.dp, if (round) 64.dp else 48.dp).padding(3.dp)
            .clip(if (round) CircleShape else RoundedCornerShape(12.dp))
            .background(color).then(if (toggle != null) {
                Modifier.toggleable(held, role = Role.Checkbox) { toggle(key) }
            } else Modifier.pointerInput(session, key, haptic) {
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent().changes.any { it.pressed }
                            if (pressed != down) {
                                if (down && haptic) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                pressed = down
                                session.key(key, down)
                            }
                        }
                    }
                } finally {
                    session.key(key, false)
                    pressed = false
                }
            }),
        contentAlignment = Alignment.Center
    ) { Text(label, color = PlayerColors.foreground, style = MaterialTheme.typography.labelLarge) }
}
