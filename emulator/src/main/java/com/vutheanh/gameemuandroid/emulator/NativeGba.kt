package com.vutheanh.gameemuandroid.emulator

import java.nio.ByteBuffer

// Retain the original JNI class name for compatibility with the R8 keep rule.
internal object NativeGba {
    init { System.loadLibrary("gameemu") }
    external fun open(system: Int, path: String, saveBase: String, screenPort: Int, padPort: Int): Boolean
    external fun sampleRate(): Int
    external fun fps(): Double
    external fun step(keys: Int, touch: Int, gamepad: Int, video: ByteBuffer, audio: ShortArray): Long
    external fun state(save: Boolean, slot: Long): Boolean
    external fun cheats(lines: Array<String>): Boolean
    external fun flush(): Boolean
    external fun close()
}
