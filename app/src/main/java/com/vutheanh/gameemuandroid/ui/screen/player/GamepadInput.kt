package com.vutheanh.gameemuandroid.ui.screen.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.input.InputManager
import android.media.AudioManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.emulator.PlayerOutput
import com.vutheanh.gameemuandroid.core.model.Key
import kotlin.math.abs

@Composable
internal fun PlayerPlayback(session: PlayerOutput, active: Boolean, respectSilent: Boolean) {
    val context = LocalContext.current
    LifecycleResumeEffect(session, active, respectSilent) {
        val audio = context.getSystemService(AudioManager::class.java)
        fun sync() {
            session.setMuted(respectSilent && audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = sync()
        }
        if (active && respectSilent) {
            ContextCompat.registerReceiver(context, receiver, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        sync()
        session.setActive(active)
        onPauseOrDispose {
            if (active && respectSilent) context.unregisterReceiver(receiver)
            session.setActive(false)
        }
    }
}

internal fun gamepadKey(console: Console, code: Int): Key? = when (code) {
    KeyEvent.KEYCODE_DPAD_LEFT -> Key.LEFT
    KeyEvent.KEYCODE_DPAD_RIGHT -> Key.RIGHT
    KeyEvent.KEYCODE_DPAD_UP -> Key.UP
    KeyEvent.KEYCODE_DPAD_DOWN -> Key.DOWN
    KeyEvent.KEYCODE_BUTTON_START -> Key.START
    KeyEvent.KEYCODE_BUTTON_SELECT -> Key.SELECT
    KeyEvent.KEYCODE_BUTTON_A -> if (console == Console.GENESIS) Key.Y else Key.A
    KeyEvent.KEYCODE_BUTTON_B -> Key.B
    KeyEvent.KEYCODE_BUTTON_C -> if (console == Console.GENESIS) Key.A else null
    KeyEvent.KEYCODE_BUTTON_X -> if (console == Console.GENESIS) Key.A else Key.X
    KeyEvent.KEYCODE_BUTTON_Y -> if (console == Console.GENESIS) Key.X else Key.Y
    KeyEvent.KEYCODE_BUTTON_L1 -> Key.L
    KeyEvent.KEYCODE_BUTTON_R1 -> Key.R
    KeyEvent.KEYCODE_BUTTON_L2 -> if (console == Console.N64) Key.SELECT else null
    KeyEvent.KEYCODE_BUTTON_R2 -> if (console == Console.N64) Key.C_RIGHT else null
    else -> null
}

internal fun axisMask(console: Console, x: Float, y: Float, hatX: Float, hatY: Float,
                      rightX: Float = 0f, rightY: Float = 0f): Int {
    fun bit(key: Key) = 1 shl key.id
    fun direction(value: Float, negative: Key, positive: Key) = when {
        value < -.5f -> bit(negative)
        value > .5f -> bit(positive)
        else -> 0
    }
    var mask = direction(hatX, Key.LEFT, Key.RIGHT) or direction(hatY, Key.UP, Key.DOWN)
    if (console != Console.N64) {
        if (mask == 0) mask = direction(x, Key.LEFT, Key.RIGHT) or direction(y, Key.UP, Key.DOWN)
        return mask
    }
    fun analog(value: Float) = if (abs(value) < .16f) 0 else (value.coerceIn(-1f, 1f) * 80).toInt() and 255
    return mask or (analog(x) shl 16) or (analog(-y) shl 24) or
        direction(rightX, Key.C_LEFT, Key.C_RIGHT) or direction(rightY, Key.X, Key.Y)
}

/** A single physical controller owns the assigned port. Release it on focus loss or unplug. */
@android.annotation.SuppressLint("ViewConstructor") // Created only by AndroidView with its active PlayerOutput.
internal class GameSurface(context: Context, private val session: PlayerOutput) :
    SurfaceView(context), InputManager.InputDeviceListener {
    private val input = context.getSystemService(InputManager::class.java)
    private val down = mutableSetOf<Int>()
    private var current: Int? = null
    private var axes = 0
    var accepting = false
        set(value) {
            if (!value) reset()
            field = value
            if (value && !isFocused) requestFocus()
        }

    init {
        isFocusableInTouchMode = true
        isFocusable = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        input?.registerInputDeviceListener(this, null)
        if (accepting) requestFocus()
    }

    override fun onDetachedFromWindow() {
        input?.unregisterInputDeviceListener(this)
        reset()
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) reset() else if (accepting) requestFocus()
    }

    override fun onInputDeviceChanged(deviceId: Int) = Unit
    override fun onInputDeviceAdded(deviceId: Int) = Unit
    override fun onInputDeviceRemoved(deviceId: Int) {
        if (current == deviceId) reset()
    }

    private fun reset() {
        down.clear()
        current = null
        axes = 0
        session.setGamepad(0)
    }

    private fun publish(id: Int) {
        current = id
        val keys = down.mapNotNull { gamepadKey(session.console, it) }
        session.setGamepad(keys.fold(axes) { mask, key -> mask or (1 shl key.id) })
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val fromPad = event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
            event.device?.supportsSource(InputDevice.SOURCE_GAMEPAD) == true
        if (!accepting || !fromPad || gamepadKey(session.console, event.keyCode) == null) {
            return super.dispatchKeyEvent(event)
        }
        if (current != null && current != event.deviceId) return false
        if (event.action == KeyEvent.ACTION_DOWN) down.add(event.keyCode) else down.remove(event.keyCode)
        publish(event.deviceId)
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (!accepting || !event.isFromSource(InputDevice.SOURCE_JOYSTICK) ||
            (current != null && current != event.deviceId)) return super.onGenericMotionEvent(event)
        axes = axisMask(session.console, event.x, event.y,
            event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y),
            event.getAxisValue(MotionEvent.AXIS_Z), event.getAxisValue(MotionEvent.AXIS_RZ))
        publish(event.deviceId)
        return true
    }
}
