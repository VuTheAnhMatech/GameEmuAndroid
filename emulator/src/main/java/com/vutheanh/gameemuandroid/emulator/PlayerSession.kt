package com.vutheanh.gameemuandroid.emulator

import android.view.SurfaceHolder
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.core.model.Key
import java.io.File

enum class Result { OPENED, INVALID, SAVED, LOADED, SAVE_ERROR, LOAD_ERROR, AUDIO_ERROR, RESTORE_ERROR, CHEAT_ERROR }

interface PlayerOutput {
    val console: Console
    fun setActive(value: Boolean, done: () -> Unit = {})
    fun setMuted(value: Boolean)
    fun setGamepad(mask: Int)
    fun key(key: Key, down: Boolean)
    fun stick(x: Float, y: Float)
    fun touch(x: Int = -1, y: Int = -1)
    fun attach(holder: SurfaceHolder, split: Boolean = false, lower: Boolean = false)
    fun detach(holder: SurfaceHolder)
}

interface PlayerSession : PlayerOutput {
    fun open(
        file: File, digest: String, restore: Long? = null, cheats: List<String> = emptyList(),
        screenPort: Int = 0, padPort: Int = 0, accepted: () -> Unit = {}
    )
    fun setSpeed(multiplier: Int)
    fun hold(buttons: Set<Key>)
    suspend fun setCodes(lines: List<String>): Boolean
    suspend fun capture(): ByteArray?
    fun save(slot: Long = -1)
    fun load(slot: Long = -1)
    fun close(done: () -> Unit = {})
}
