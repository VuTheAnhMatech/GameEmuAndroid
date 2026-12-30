package com.vutheanh.gameemuandroid.ui.screen.player

import android.view.SurfaceHolder
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.core.model.Key
import com.vutheanh.gameemuandroid.emulator.PlayerSession
import java.io.File

internal class FakePlayerSession(val emit: (CartridgeEvent) -> Unit) : PlayerSession {
    override val console = Console.NES
    val opened = mutableListOf<Long?>()
    val saved = mutableListOf<Long>()
    val loaded = mutableListOf<Long>()
    val active = mutableListOf<Boolean>()
    var closes = 0
    lateinit var ports: Pair<Int, Int>
    lateinit var accepted: () -> Unit
    lateinit var paused: () -> Unit
    lateinit var closed: () -> Unit

    override fun open(
        file: File, digest: String, restore: Long?, cheats: List<String>,
        screenPort: Int, padPort: Int, accepted: () -> Unit
    ) {
        opened.add(restore)
        ports = screenPort to padPort
        this.accepted = accepted
    }

    fun accept() {
        accepted()
        emit(CartridgeEvent.OPENED)
    }

    override fun setActive(value: Boolean, done: () -> Unit) {
        active.add(value)
        paused = done
    }

    override fun close(done: () -> Unit) {
        closes++
        closed = done
    }

    override fun save(slot: Long) { saved.add(slot) }
    override fun load(slot: Long) { loaded.add(slot) }
    override fun setSpeed(multiplier: Int) = Unit
    override fun setMuted(value: Boolean) = error("Unexpected mute")
    override fun setGamepad(mask: Int) = error("Unexpected input")
    override fun key(key: Key, down: Boolean) = error("Unexpected button")
    override fun stick(x: Float, y: Float) = error("Unexpected stick")
    override fun touch(x: Int, y: Int) = error("Unexpected touch")
    override fun attach(holder: SurfaceHolder, split: Boolean, lower: Boolean) = error("Unexpected surface")
    override fun detach(holder: SurfaceHolder) = error("Unexpected surface")
    override fun hold(buttons: Set<Key>) = error("Unexpected hold")
    override suspend fun setCodes(lines: List<String>) = error("Unexpected cheats")
    override suspend fun capture() = error("Unexpected screenshot")
}
