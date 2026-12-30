package com.vutheanh.gameemuandroid.ui.screen.player

import android.content.Context
import com.vutheanh.gameemuandroid.emulator.GbaSession
import com.vutheanh.gameemuandroid.emulator.PlayerSession
import java.io.File

internal typealias CartridgeEvent = com.vutheanh.gameemuandroid.emulator.Result

internal fun interface PlayerSessionFactory {
    fun create(notify: (CartridgeEvent) -> Unit): PlayerSession
}

internal class NativePlayerSessionFactory(private val context: Context) : PlayerSessionFactory {
    override fun create(notify: (CartridgeEvent) -> Unit): PlayerSession =
        GbaSession(File(context.filesDir, "saves"), notify)
}
