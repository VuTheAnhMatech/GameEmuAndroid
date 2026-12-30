package com.vutheanh.gameemuandroid.ui.screen.player

import android.view.KeyEvent
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.core.model.Key
import org.junit.Assert.*
import org.junit.Test

class GamepadInputTest {
    @Test fun mappingDoesNotCaptureSystemKeys() {
        for (console in Console.entries) {
            assertNull(gamepadKey(console, KeyEvent.KEYCODE_BACK))
            assertNull(gamepadKey(console, KeyEvent.KEYCODE_VOLUME_DOWN))
            assertEquals(Key.START, gamepadKey(console, KeyEvent.KEYCODE_BUTTON_START))
        }
        assertEquals(Key.Y, gamepadKey(Console.GENESIS, KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(Key.A, gamepadKey(Console.GBA, KeyEvent.KEYCODE_BUTTON_A))
    }

    @Test fun hatTakesPriorityOverLeftStick() {
        assertEquals(1 shl Key.LEFT.id, axisMask(Console.SNES, 1f, 1f, -1f, 0f))
        assertEquals(1 shl Key.DOWN.id, axisMask(Console.NES, 0f, 1f, 0f, 0f))
    }

    @Test fun n64SticksHaveSeparateAxesAndDeadZone() {
        assertEquals(0, axisMask(Console.N64, .1f, -.1f, 0f, 0f))
        val mask = axisMask(Console.N64, -1f, 1f, 0f, -1f, 1f, 0f)
        assertEquals(-80, (mask shr 16).toByte().toInt())
        assertEquals(-80, mask shr 24)
        assertEquals((1 shl Key.UP.id) or (1 shl Key.C_RIGHT.id), mask and 65535)
    }
}
