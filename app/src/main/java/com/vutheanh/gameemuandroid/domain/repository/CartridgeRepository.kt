package com.vutheanh.gameemuandroid.domain.repository

import com.vutheanh.gameemuandroid.domain.model.Cartridge
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import com.vutheanh.gameemuandroid.domain.model.LibraryGame

internal interface CartridgeRepository {
    suspend fun list(): List<LibraryGame>
    suspend fun game(id: String): LibraryGame?
    suspend fun importFile(source: String): ImportReport
    suspend fun read(id: String): Cartridge
    fun remember(cart: Cartridge)
    suspend fun remove(ids: Set<String>)
    suspend fun editSave(id: String, slot: Long, name: String?)
}
