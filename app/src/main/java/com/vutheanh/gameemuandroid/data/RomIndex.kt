package com.vutheanh.gameemuandroid.data

import com.vutheanh.gameemuandroid.domain.model.Cartridge
import com.vutheanh.gameemuandroid.domain.model.LibraryGame

internal class RomIndex {
    private class Entry(val cart: Cartridge) {
        val importedAt = cart.file.lastModified()
        var metadata: LibraryGame? = null
    }

    private val entries = mutableMapOf<String, Entry>()
    private var positions: Map<String, Int>? = null
    private var ordered: List<LibraryGame>? = null

    operator fun get(id: String): Cartridge? = entries[id]?.cart

    fun add(cart: Cartridge) {
        if (cart.digest in entries) return
        entries[cart.digest] = Entry(cart)
        positions = null
        ordered = null
    }

    fun invalidateMetadata(id: String) {
        entries[id]?.metadata = null
        ordered = null
    }

    fun game(id: String, load: (Cartridge, Int) -> LibraryGame): LibraryGame? {
        val entry = entries[id] ?: return null
        val ranks = positions ?: entries.values.sortedWith(compareBy({ it.importedAt }, { it.cart.digest }))
            .mapIndexed { index, item -> item.cart.digest to index + 1 }.toMap().also { positions = it }
        val position = ranks.getValue(id)
        val cached = entry.metadata
        if (cached != null && cached.position == position) return cached
        return (cached?.copy(position = position) ?: load(entry.cart, position)).also { entry.metadata = it }
    }

    fun games(load: (Cartridge, Int) -> LibraryGame): List<LibraryGame> = ordered ?: entries.keys
        .mapNotNull { game(it, load) }
        .sortedWith(compareByDescending<LibraryGame> { it.lastPlayed }.thenByDescending { it.position })
        .also { ordered = it }
}
