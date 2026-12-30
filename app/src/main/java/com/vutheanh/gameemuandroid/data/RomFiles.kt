package com.vutheanh.gameemuandroid.data

import com.vutheanh.gameemuandroid.domain.model.Cartridge
import com.vutheanh.gameemuandroid.domain.model.GameSave
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.core.model.Console
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files

/** Only content IDs and numeric slots become paths. Provider filenames are display data. */
internal class RomFiles(private val root: File) {
    private val roms = File(root, "roms")
    private val saves = File(root, "saves")
    private val legacy = File(root, "last.gba")
    private val recent = File(root, "last.rom")
    private val idPattern = Regex("[0-9a-f]{64}")
    private val statePattern = Regex("([0-9a-f]{64})(?:[.]([0-9]+))?[.]state")
    private var index: RomIndex? = null
    private var directoryStamp = 0L
    private var legacyStamp = 0L

    private fun catalog(): RomIndex {
        val modified = roms.lastModified()
        val legacyModified = legacy.lastModified()
        index?.let { if (directoryStamp == modified && legacyStamp == legacyModified) return it }
        val fresh = RomIndex()
        if (legacy.isFile) {
            val hash = try {
                legacy.inputStream().use { copyCartridge(it, null) }
            } catch (_: IOException) { null }
            if (hash != null) fresh.add(Cartridge(legacy, hash))
        }
        val files = roms.listFiles() ?: if (roms.exists()) throw IOException() else emptyArray()
        for (file in files) {
            if (idPattern.matches(file.nameWithoutExtension) && Console.forExtension(file.extension) != null && file.isFile) {
                fresh.add(Cartridge(file, file.nameWithoutExtension))
            }
        }
        directoryStamp = modified
        legacyStamp = legacyModified
        index = fresh
        return fresh
    }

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

    fun add(name: String, input: InputStream): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase()
        val console = Console.forExtension(extension) ?: throw IOException()
        val temp = File.createTempFile("game-", ".part", root)
        try {
            val id = temp.outputStream().use { copyCartridge(input, it, console) }
            val display = name.substringBeforeLast('.').filterNot(Char::isISOControl).trim().take(160)
            return publish(temp, id, extension, display)
        } finally {
            temp.delete()
        }
    }

    @Synchronized
    private fun publish(temp: File, id: String, extension: String, display: String): Boolean {
        if (!roms.isDirectory && !roms.mkdirs()) throw IOException()
        val catalog = catalog()
        try {
            val duplicate = catalog[id] != null
            if (display.isNotBlank() && (!duplicate || !title(id).isFile)) {
                writeLabel(title(id), display)
                catalog.invalidateMetadata(id)
            }
            if (duplicate) return false
            val destination = File(roms, "$id.$extension")
            if (!temp.renameTo(destination)) throw IOException()
            catalog.add(Cartridge(destination, id))
            return true
        } finally {
            directoryStamp = roms.lastModified()
        }
    }

    private fun history(catalog: RomIndex, id: String? = null): Map<String, List<GameSave>> {
        val files = saves.listFiles { _, name -> name.endsWith(".state") && (id == null || name.startsWith(id)) }
            ?: if (Files.notExists(saves.toPath())) return emptyMap() else throw IOException("Cannot list saves")
        return files.mapNotNull { file ->
            val match = statePattern.matchEntire(file.name) ?: return@mapNotNull null
            val digest = match.groupValues[1]
            if (catalog[digest] == null) return@mapNotNull null
            if (!file.isFile || file.length() == 0L) return@mapNotNull null
            val slot = match.groups[2]?.let { it.value.toLongOrNull() ?: return@mapNotNull null } ?: -1L
            val base = file.nameWithoutExtension
            val label = File(saves, "$base.name").takeIf { it.isFile }?.readText()
            val image = File(saves, "$base.jpg").takeIf { it.isFile }
            digest to GameSave(slot, file.lastModified(), label, image)
        }.groupBy({ it.first }, { it.second }).mapValues { (_, items) -> items.sortedByDescending { it.savedAt } }
    }

    private fun metadataLoader(): (Cartridge, Int) -> LibraryGame {
        val last by lazy { if (recent.isFile) recent.readText() else null }
        return { (file, id), position ->
            val name = title(id).takeIf { it.isFile }?.readText() ?: (file.extension.uppercase() + " · " + id.take(8))
            val playedAt = played(id).lastModified().takeIf { it > 0L } ?: when {
                last == file.name -> recent.lastModified()
                file == legacy -> file.lastModified()
                else -> 0L
            }
            LibraryGame(id, name, file.extension, file.length(), position, playedAt, emptyList())
        }
    }

    @Synchronized
    fun list(): List<LibraryGame> {
        val catalog = catalog()
        val games = catalog.games(metadataLoader())
        if (games.isEmpty()) return emptyList()
        val history = history(catalog)
        return games.map { game -> history[game.id]?.let { game.copy(saves = it) } ?: game }
    }

    @Synchronized
    fun game(id: String): LibraryGame? {
        val catalog = catalog()
        val game = catalog.game(id, metadataLoader()) ?: return null
        return game.copy(saves = history(catalog, id)[id].orEmpty())
    }

    fun read(id: String): Cartridge {
        val cart = synchronized(this) { catalog()[id] } ?: throw IOException()
        val console = Console.forExtension(cart.file.extension) ?: throw IOException()
        if (cart.file.inputStream().use { copyCartridge(it, null, console) } != id) throw IOException()
        return synchronized(this) { catalog()[id]?.takeIf { it.file == cart.file } ?: throw IOException() }
    }

    @Synchronized
    fun remember(cart: Cartridge) {
        if (!idPattern.matches(cart.digest)) throw IOException()
        if (!roms.isDirectory && !roms.mkdirs()) throw IOException()
        val previous = recent.takeIf { it.isFile }?.readText()?.substringBeforeLast('.')
        writeLabel(played(cart.digest), cart.file.name)
        index?.invalidateMetadata(cart.digest)
        if (previous != null) index?.invalidateMetadata(previous)
        directoryStamp = roms.lastModified()
        if (cart.file == legacy) recent.delete() else writeLabel(recent, cart.file.name)
    }

    @Synchronized
    fun remove(ids: Set<String>) {
        val last = if (recent.isFile) recent.readText() else null
        val catalog = catalog()
        index = null
        for (id in ids) {
            val file = catalog[id]?.file ?: continue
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
