package com.vutheanh.gameemuandroid.data

import android.content.Context
import android.provider.OpenableColumns
import android.util.AtomicFile
import androidx.core.net.toUri
import com.vutheanh.gameemuandroid.data.browser.downloadLimit
import com.vutheanh.gameemuandroid.data.browser.importDownloaded
import com.vutheanh.gameemuandroid.data.skins.LocalSkinRepository
import com.vutheanh.gameemuandroid.data.skins.copySkin
import com.vutheanh.gameemuandroid.domain.model.Cartridge
import com.vutheanh.gameemuandroid.domain.model.isSkinFile
import com.vutheanh.gameemuandroid.domain.repository.CartridgeRepository
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import com.vutheanh.gameemuandroid.core.model.Console
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class FileCartridgeRepository(private val context: Context, private val skins: LocalSkinRepository) : CartridgeRepository {
    private val files = context.filesDir
    internal val library = RomFiles(files)
    override suspend fun list() = withContext(Dispatchers.IO) { library.list() }
    override suspend fun game(id: String) = withContext(Dispatchers.IO) { library.game(id) }
    override suspend fun read(id: String) = withContext(Dispatchers.IO) {
        library.read(id).also(::prepareDatabase)
    }
    override fun remember(cart: Cartridge) = library.remember(cart)
    override suspend fun remove(ids: Set<String>) = withContext(Dispatchers.IO) { library.remove(ids) }
    override suspend fun editSave(id: String, slot: Long, name: String?) = withContext(Dispatchers.IO) {
        library.editSave(id, slot, name)
    }

    override suspend fun importFile(source: String): ImportReport = withContext(Dispatchers.IO) {
        val uri = source.toUri()
        if (uri.scheme != "content") throw IOException()
        val resolver = context.contentResolver
        try {
            val column = OpenableColumns.DISPLAY_NAME
            val name = resolver.query(uri, arrayOf(column), null, null, null)?.use {
                val index = it.getColumnIndex(column)
                if (index >= 0 && it.moveToFirst()) it.getString(index) else null
            } ?: uri.lastPathSegment.orEmpty()
            val skin = isSkinFile(name)
            val limit = downloadLimit(name)
            val input = resolver.openInputStream(uri) ?: throw IOException()
            input.use {
                if (!skin && !name.endsWith(".zip", true)) {
                    if (library.add(name, input)) ImportReport(added = 1) else ImportReport(duplicates = 1)
                } else {
                    // ZipFile needs random access. Never use the provider's display name as a path.
                    val archive = File.createTempFile("import-", ".part", context.cacheDir)
                    try {
                        archive.outputStream().use { output -> input.copySkin(output, limit) }
                        if (skin) {
                            val result = skins.install(archive)
                            if (result.duplicate) ImportReport(duplicates = 1, skinSystem = result.skin.system)
                            else ImportReport(added = 1, skinsAdded = 1, skinSystem = result.skin.system)
                        } else library.importDownloaded(archive, name)
                    } finally {
                        archive.delete()
                    }
                }
            }
        } catch (error: IllegalArgumentException) {
            throw IOException(error)
        } catch (error: android.database.SQLException) {
            throw IOException(error)
        } catch (error: UnsupportedOperationException) {
            throw IOException(error)
        }
    }

    private fun prepareDatabase(cart: Cartridge) {
        val (directory, name) = when (Console.forExtension(cart.file.extension)) {
            Console.NES -> File(files, "saves") to "NstDatabase.xml"
            Console.N64 -> File(files, "saves/${cart.digest}.n64") to "mupen64plus.ini"
            else -> return
        }
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException()
        val database = AtomicFile(File(directory, name))
        val stream = database.startWrite()
        try {
            context.assets.open(name).use { it.copyTo(stream) }
            database.finishWrite(stream)
        } catch (e: IOException) {
            database.failWrite(stream)
            throw e
        }
    }
}

// Never trust a provider's reported length. Only retain the header and a streaming digest.
internal fun copyCartridge(input: InputStream, out: OutputStream?, console: Console = Console.GBA): String {
    val buffer = ByteArray(64 * 1024)
    val header = ByteArray(512)
    val digest = MessageDigest.getInstance("SHA-256")
    var size = 0
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (size + count > console.maxMiB * 1024 * 1024) throw IOException()
        if (size < header.size) buffer.copyInto(header, size, 0, minOf(count, header.size - size))
        digest.update(buffer, 0, count)
        out?.write(buffer, 0, count)
        size += count
    }
    if (!validHeader(console, header, size)) throw IOException()
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private fun validHeader(console: Console, h: ByteArray, size: Int): Boolean {
    fun byte(index: Int) = h[index].toInt() and 255
    fun word(index: Int) = (0..3).fold(0L) { n, i -> n or (byte(index+i).toLong() shl (8*i)) }
    fun program(offset: Int): Boolean {
        val start = word(offset)
        val length = word(offset + 12)
        return start >= 512 && length >= 4 && start + ((length + 3) and -4L) <= size
    }
    return when (console) {
        Console.GBA -> size >= 192 && byte(0xb2) == 0x96
        Console.NES -> {
            val trainer = if (byte(6) and 4 != 0) 512 else 0
            word(0) == 0x1a53454eL && byte(4) != 0 &&
                16 + trainer + byte(4) * 16384 + byte(5) * 8192 <= size
        }
        Console.SNES -> size >= 32768 && size % 1024 in listOf(0, 512)
        Console.GENESIS -> size >= 16384 && h.decodeToString(256, 260) == "SEGA"
        Console.GB -> {
            val checksum = (0x134..0x14c).fold(0) { value, index -> value - byte(index) - 1 }
            size >= 32768 && size % 16384 == 0 && (checksum and 255) == byte(0x14d)
        }
        Console.DS -> size >= 32768 && byte(0x12) == 0 && program(0x20) && program(0x30) &&
            (word(0x20) !in 0x4000L..0x7fffL || word(0x20) + 0x800 <= size)
        Console.N64 -> size >= 4096 && size % 4 == 0 &&
            word(0) in listOf(0x40123780L, 0x12408037L, 0x80371240L)
    }
}
