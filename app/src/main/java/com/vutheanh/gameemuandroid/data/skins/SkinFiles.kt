package com.vutheanh.gameemuandroid.data.skins

import com.vutheanh.gameemuandroid.utils.images
import com.vutheanh.gameemuandroid.data.remote.MAX_CDN_ARCHIVE
import com.vutheanh.gameemuandroid.data.remote.CatalogSkin
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipFile
import kotlin.math.roundToInt

internal const val MAX_SKIN_BYTES = 64L * 1024 * 1024

internal fun InputStream.copySkin(output: OutputStream, limit: Long = MAX_SKIN_BYTES) {
    val buffer = ByteArray(32768)
    var total = 0L
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        total += count
        if (total > limit) throw IOException("Skin exceeds size limit")
        output.write(buffer, 0, count)
    }
}

private fun rasterize(source: File, target: File, longestSide: Int) {
    val pdf = source.inputStream().use { it.read() == '%'.code }
    val bitmap = if (pdf) {
        PdfRenderer(ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
            require(renderer.pageCount == 1)
            renderer.openPage(0).use { page ->
                require(page.width in 1..16384 && page.height in 1..16384)
                val scale = longestSide.toFloat() / maxOf(page.width, page.height)
                createBitmap(maxOf(1, (page.width * scale).roundToInt()), maxOf(1, (page.height * scale).roundToInt()))
                    .also { page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
            }
        }
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inSampleSize = 1 }
        BitmapFactory.decodeFile(source.path, options)
        require(options.outWidth in 1..8192 && options.outHeight in 1..8192)
        options.inJustDecodeBounds = false
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > longestSide) options.inSampleSize *= 2
        BitmapFactory.decodeFile(source.path, options) ?: throw IOException("Unsupported artwork")
    }
    try {
        target.outputStream().buffered().use {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("Invalid image")
        }
    } finally {
        bitmap.recycle()
    }
}

internal fun unpackSkin(archive: File, folder: File, installed: List<ControllerSkin>,
                        expected: CatalogSkin? = null): ControllerSkin {
    val limit = if (expected == null) MAX_SKIN_BYTES else MAX_CDN_ARCHIVE
    require(archive.length() in 1..limit)
    ZipFile(archive).use { zip ->
        require(zip.size() in 2..512)
        val names = mutableSetOf<String>()
        zip.entries().asSequence().forEach {
            require(!it.name.startsWith('/') && '\\' !in it.name && ".." !in it.name.split('/') && names.add(it.name))
        }
        var remaining = MAX_SKIN_BYTES * 2
        fun extract(name: String, target: File, maximum: Long) {
            val entry = zip.getEntry(name) ?: throw IOException("Missing skin layer")
            val limit = minOf(maximum, remaining)
            require(!entry.isDirectory && entry.size in 1..limit)
            zip.getInputStream(entry).use { input -> target.outputStream().use { input.copySkin(it, limit) } }
            require(target.length() == entry.size)
            remaining -= target.length()
        }
        val info = names.singleOrNull { it == "info.json" || it.endsWith("/info.json") } ?: throw IOException("Missing manifest")
        val prefix = info.removeSuffix("info.json")
        fun json(name: String): ByteArray {
            val file = File(folder, name)
            extract(prefix + name, file, 2_000_000)
            return file.readBytes()
        }
        val shared = if (prefix + "shared-buttons.json" in names) json("shared-buttons.json") else null
        val skin = parseSkin(json("info.json"), folder.name, false, shared, expected)
        installed.find { it.id == skin.id }?.let { return it }
        val images = skin.images()
        require(images.size in 1..80)
        val scratch = File(folder, "source")
        var written = 0L
        for ((index, name) in images.withIndex()) {
            extract(prefix + name, scratch, if (expected == null) 24L * 1024 * 1024 else MAX_CDN_ARCHIVE)
            val target = File(folder, "image-$index")
            val background = name == skin.portrait?.background || name == skin.landscape?.background
            rasterize(scratch, target, if (background) 2304 else 640)
            written += target.length()
            require(written <= MAX_SKIN_BYTES)
        }
        scratch.delete()
        return skin
    }
}
