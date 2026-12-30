package com.vutheanh.gameemuandroid.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.get
import com.vutheanh.gameemuandroid.domain.model.*
import com.vutheanh.gameemuandroid.core.model.Key
import com.vutheanh.gameemuandroid.utils.openArt
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal data class SkinArt(
    val background: ImageBitmap,
    val sprites: Map<String, ImageBitmap>,
    val merged: Boolean,
    val accent: Color?
)

// Sample the casing on the decode dispatcher. Skip transparent pixels and dark screen cutouts.
private fun ImageBitmap.skinAccent(): Color? {
    val bitmap = asAndroidBitmap()
    var best: Color? = null
    var score = 0f
    for (row in 0..7) for (column in 0..5) {
        val color = Color(bitmap[(2 * column + 1) * width / 12, (2 * row + 1) * height / 16])
        val chroma = maxOf(color.red, color.green, color.blue) - minOf(color.red, color.green, color.blue)
        if (color.alpha > .8f && chroma > score) {
            best = color
            score = chroma
        }
    }
    return best
}

private suspend fun decodeSkin(context: Context, skin: ControllerSkin, layout: SkinLayout, thumbnail: Boolean,
                               preview: Boolean, useCard: Boolean) =
    withContext(Dispatchers.IO) {
        val merged = thumbnail && skin.packaged && useCard
        fun load(file: String, sample: Int = 1): ImageBitmap {
            ensureActive()
            return skin.openArt(context, file).use { input ->
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeStream(input, null, options)?.asImageBitmap() ?: throw IOException()
            }
        }
        val background = if (merged) load(layout.background.removeSuffix(".webp") + "-card.webp")
            else load(layout.background, if (thumbnail) 2 else 1)
        val sprites = if (merged) emptyMap() else buildSet {
            layout.layers.forEach {
                add(it.normal.file)
                if (!preview) it.pressed.values.forEach { pressed -> add(pressed.file) }
            }
            layout.buttons.mapNotNullTo(this) { it.thumb?.file }
        }.associateWith { load(it) }
        SkinArt(background, sprites, merged, if (thumbnail) background.skinAccent() else null)
    }

@Composable
internal fun rememberSkinArt(skin: ControllerSkin, layout: SkinLayout, thumbnail: Boolean,
                             preview: Boolean = false, useCard: Boolean = false): State<Result<SkinArt>?> {
    val context = LocalContext.current.applicationContext
    return key(skin.folder, layout.wide, thumbnail, preview, useCard) {
        produceState<Result<SkinArt>?>(null) {
            value = try {
                Result.success(decodeSkin(context, skin, layout, thumbnail, preview, useCard))
            } catch (e: IOException) {
                Result.failure(e)
            }
        }
    }
}

@Composable
internal fun SkinArtwork(skin: ControllerSkin, layout: SkinLayout, modifier: Modifier, thumbnail: Boolean = false) {
    BoxWithConstraints(modifier) {
        // Packaged thumbnails are 620px. Decode the larger source on denser displays.
        val small = maxOf(constraints.maxHeight, constraints.maxWidth) <= 620
        val result by rememberSkinArt(skin, layout, thumbnail, preview = true, useCard = small)
        PreviewCanvas(result, layout, thumbnail)
    }
}

@Composable
private fun PreviewCanvas(result: Result<SkinArt>?, layout: SkinLayout, thumbnail: Boolean) {
    val modifier = Modifier.fillMaxSize()
    val art = result?.getOrNull()
    val accent = art?.accent
    val stage = if (thumbnail) modifier.drawWithCache {
        val glow = accent?.let {
            Brush.radialGradient(listOf(it.copy(alpha = .28f), Color.Transparent),
                center = Offset(size.width / 2, size.height * .6f), radius = size.maxDimension * .69f)
        }
        onDrawBehind { if (glow != null) drawRect(glow) }
    }.padding(8.dp) else modifier
    Box(stage, contentAlignment = Alignment.Center) {
        if (art != null) {
            val screen = MaterialTheme.colorScheme.scrim
            // Preview the actual pixels. Some older archives describe a different
            // gameplay mapping size or only provide the controller below the game.
            Canvas(Modifier.aspectRatio(art.background.width.toFloat() / art.background.height)) {
                if (layout.art.y == 0f && !layout.overlay) {
                    layout.screens.forEach { drawRect(screen, Offset(it.x * size.width, it.y * size.height),
                        androidx.compose.ui.geometry.Size(it.width * size.width, it.height * size.height)) }
                }
                val reserved = size.height * layout.art.y / layout.art.height
                inset(0f, -reserved, 0f, 0f) { drawArt(art, layout) }
            }
        } else if (result == null) {
            CircularProgressIndicator(Modifier.size(22.dp))
        } else {
            androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(com.vutheanh.gameemuandroid.R.string.skin_invalid))
        }
    }
}

private fun DrawScope.paint(image: ImageBitmap, frame: SkinFrame, alpha: Float) {
    drawImage(image, dstOffset = IntOffset((frame.x * size.width).roundToInt(), (frame.y * size.height).roundToInt()),
        dstSize = IntSize(maxOf(1, (frame.width * size.width).roundToInt()), maxOf(1, (frame.height * size.height).roundToInt())),
        alpha = alpha)
}

internal fun DrawScope.drawArt(art: SkinArt, layout: SkinLayout, keys: Set<Key> = emptySet(),
                               stick: Offset = Offset.Zero, alpha: Float = 1f) {
    paint(art.background, layout.art, if (layout.overlay || layout.layers.isEmpty()) alpha else 1f)
    if (art.merged) return
    for (layer in layout.layers) {
        val sprite = keys.firstNotNullOfOrNull { layer.pressed[it] } ?: layer.normal
        paint(art.sprites.getValue(sprite.file), sprite.frame, alpha)
    }
    for (button in layout.buttons) {
        val sprite = button.thumb ?: continue
        val f = sprite.frame
        val moved = f.copy(x = f.x + stick.x * button.frame.width * .28f, y = f.y + stick.y * button.frame.height * .28f)
        paint(art.sprites.getValue(sprite.file), moved, alpha)
    }
}
