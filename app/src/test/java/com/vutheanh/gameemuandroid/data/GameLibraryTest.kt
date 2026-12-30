package com.vutheanh.gameemuandroid.data

import com.vutheanh.gameemuandroid.domain.model.Cartridge
import com.vutheanh.gameemuandroid.domain.model.LibraryGame
import com.vutheanh.gameemuandroid.domain.repository.CartridgeRepository
import com.vutheanh.gameemuandroid.domain.usecase.GameLibrary
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GameLibraryTest {
    private val repository = object : CartridgeRepository {
        override suspend fun list() = emptyList<LibraryGame>()
        override suspend fun game(id: String) = error("unexpected lookup")
        override suspend fun read(id: String): Cartridge = error("unexpected open")
        override fun remember(cart: Cartridge) = error("unexpected launch")
        override suspend fun remove(ids: Set<String>) = error("unexpected removal")
        override suspend fun editSave(id: String, slot: Long, name: String?) = error("unexpected edit")
        override suspend fun importFile(source: String) = when (source) {
            "invalid" -> throw IOException()
            "denied" -> throw SecurityException()
            "duplicate" -> ImportReport(duplicates = 1)
            "pack.zip" -> ImportReport(added = 2, duplicates = 1, rejected = 1)
            "skin" -> ImportReport(added = 1, skinsAdded = 1, skinSystem = com.vutheanh.gameemuandroid.core.model.Console.GBA)
            else -> ImportReport(added = 1)
        }
    }

    @Test fun mixedImportCountsEntriesRatherThanArchives() = runTest {
        val report = GameLibrary(repository).importFiles(listOf("skin", "pack.zip", "rom", "invalid")) {}
        assertEquals(4, report.added)
        assertEquals(3, report.gamesAdded)
        assertEquals(1, report.skinsAdded)
        assertEquals(1, report.duplicates)
        assertEquals(2, report.rejected)
        assertEquals(com.vutheanh.gameemuandroid.core.model.Console.GBA, report.skinSystem)
    }

    @Test fun importContinuesAfterInvalidOrInaccessibleDocuments() = runTest {
        val progress = mutableListOf<Int>()
        val report = GameLibrary(repository).importFiles(
            listOf("first", "invalid", "duplicate", "denied", "last")
        ) { progress.add(it) }
        assertEquals(ImportReport(added = 2, duplicates = 1, rejected = 2), report)
        assertEquals(listOf(1, 2, 3, 4, 5), progress)
    }
}
