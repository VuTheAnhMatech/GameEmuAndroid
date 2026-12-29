package com.vutheanh.gameemuandroid.ui.components

import android.content.Context
import com.vutheanh.gameemuandroid.emulator.GbaSession
import java.io.File

internal typealias CartridgeEvent = com.vutheanh.gameemuandroid.emulator.Result

/** A route owns its native player. Only the factory is shared. */
internal class PlayerSessionFactory(private val context: Context) {
    fun create(notify: (CartridgeEvent) -> Unit) = GbaSession(File(context.filesDir, "saves"), notify)
}
