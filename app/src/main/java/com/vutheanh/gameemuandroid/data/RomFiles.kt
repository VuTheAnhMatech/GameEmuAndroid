package com.vutheanh.gameemuandroid.data

import com.vutheanh.gameemuandroid.domain.model.Cartridge
import com.vutheanh.gameemuandroid.domain.model.GameSave
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.emulator.Console
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Only content IDs and numeric slots become paths. Provider filenames are display data. */
internal class RomFiles(private val root: File) {
    private val roms = File(root, "roms")
    private val saves = File(root, "saves")
    private val legacy = File(root, "last.gba")
    private val recent = File(root, "last.rom")
    private val idPattern = Regex("[0-9a-f]{64}")
    private val statePattern = Regex("([0-9a-f]{64})(?:[.]([0-9]+))?[.]state")
    private var legacyHash: String? = null

    private fun cartridges(): List<Cartridge> = buildList {
        if (legacy.isFile) {
            val hash = legacyHash ?: try {
                legacy.inputStream().use { copyCartridge(it, null) }.also { legacyHash = it }
            } catch (_: IOException) { null }
            if (hash != null) add(Cartridge(legacy, hash))
        }
        val files = roms.listFiles() ?: if (roms.exists()) throw IOException() else emptyArray()
        for (file in files) {
            if (file.isFile && idPattern.matches(file.nameWithoutExtension) &&
                Console.forExtension(file.extension) != null) {
                add(Cartridge(file, file.nameWithoutExtension))
            }
        }
    }.distinctBy { it.digest }.sortedWith(compareBy({ it.file.lastModified() }, { it.digest }))

    private fun title(id: String) = File(roms, "$id.title")
    private fun played(id: String) = File(roms, "$id.played")

    private fun writeLabel(target: File, value: String) {
        val temp = File.createTempFile("label-", ".part", target.parentFile)
        try {
            temp.writeText(value)
            if (!temp.renameTo(target)) throw IOException()
        } finally {
            temp.delete()
        }
    }

    @Synchronized
    fun add(name: String, input: InputStream): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase()
        val console = Console.forExtension(extension) ?: throw IOException()
        if (!roms.isDirectory && !roms.mkdirs()) throw IOException()
        val temp = File.createTempFile("game-", ".part", roms)
        try {
            val id = temp.outputStream().use { copyCartridge(input, it, console) }
            val display = name.substringBeforeLast('.').filterNot(Char::isISOControl).trim().take(160)
            val duplicate = cartridges().any { it.digest == id }
            if (display.isNotBlank() && (!duplicate || !title(id).isFile)) writeLabel(title(id), display)
            if (duplicate) return false
            if (!temp.renameTo(File(roms, "$id.$extension"))) throw IOException()
            return true
        } finally {
            temp.delete()
        }
    }

    @Synchronized
    fun list(): List<LibraryGame> {
        val last = if (recent.isFile) recent.readText() else null
        val history = saves.listFiles().orEmpty().mapNotNull { file ->
            val match = statePattern.matchEntire(file.name) ?: return@mapNotNull null
            if (!file.isFile || file.length() == 0L) return@mapNotNull null
            val slot = match.groups[2]?.let { it.value.toLongOrNull() ?: return@mapNotNull null } ?: -1L
            val base = file.nameWithoutExtension
            val label = File(saves, "$base.name").takeIf { it.isFile }?.readText()
            val image = File(saves, "$base.jpg").takeIf { it.isFile }
            match.groupValues[1] to GameSave(slot, file.lastModified(), label, image)
        }.groupBy({ it.first }, { it.second })
        return cartridges().mapIndexed { index, (file, id) ->
            val name = title(id).takeIf { it.isFile }?.readText()
                ?: (file.extension.uppercase() + " · " + id.take(8))
            val playedAt = played(id).lastModified().takeIf { it > 0L }
                ?: when {
                    last == file.name -> recent.lastModified()
                    file == legacy -> file.lastModified()
                    else -> 0L
                }
            LibraryGame(id, name, file.extension, file.length(), index + 1, playedAt,
                history[id].orEmpty().sortedByDescending { it.savedAt })
        }.sortedWith(compareByDescending<LibraryGame> { it.lastPlayed }.thenByDescending { it.position })
    }

    @Synchronized
    fun read(id: String): Cartridge {
        val cart = cartridges().firstOrNull { it.digest == id } ?: throw IOException()
        val console = Console.forExtension(cart.file.extension) ?: throw IOException()
        if (cart.file.inputStream().use { copyCartridge(it, null, console) } != id) throw IOException()
        return cart
    }

    @Synchronized
    fun remember(cart: Cartridge) {
        if (!idPattern.matches(cart.digest)) throw IOException()
        if (!roms.isDirectory && !roms.mkdirs()) throw IOException()
        writeLabel(played(cart.digest), cart.file.name)
        if (cart.file == legacy) recent.delete() else writeLabel(recent, cart.file.name)
    }

    @Synchronized
    fun remove(ids: Set<String>) {
        val last = if (recent.isFile) recent.readText() else null
        for ((file, id) in cartridges()) {
            if (id !in ids) continue
            if (!file.delete()) throw IOException()
            if (last == file.name) recent.delete()
            title(id).delete()
            played(id).delete()
        }
        // Keep battery files and snapshots so re-importing the same game restores them.
    }

    @Synchronized
    fun editSave(id: String, slot: Long, name: String?) {
        if (!idPattern.matches(id) || slot < -1) throw IOException()
        val base = if (slot == -1L) id else "$id.$slot"
        val state = File(saves, "$base.state")
        val label = File(saves, "$base.name")
        if (!state.isFile) throw IOException()
        if (name == null) {
            if (!state.delete()) throw IOException()
            label.delete()
            File(saves, "$base.jpg").delete()
        } else writeLabel(label, name)
    }
}
