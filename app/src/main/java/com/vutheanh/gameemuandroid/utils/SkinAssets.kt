package com.vutheanh.gameemuandroid.utils

import android.content.Context
import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import java.io.File
import java.io.IOException
import java.io.InputStream

// Archive names are lookup keys only. Never use them as destination paths.
internal fun ControllerSkin.images() = listOfNotNull(portrait, landscape).flatMap { layout ->
    listOf(layout.background) + layout.buttons.mapNotNull { it.thumb?.file } +
        layout.layers.flatMap { layer -> listOf(layer.normal.file) + layer.pressed.values.map { it.file } }
}.distinct().sorted()

internal fun ControllerSkin.openArt(context: Context, name: String): InputStream {
    if (packaged) return context.assets.open("skins/$folder/$name")
    val index = images().indexOf(name)
    if (index < 0) throw IOException("Unknown skin layer")
    return File(context.filesDir, "skins/$folder/image-$index").inputStream()
}
