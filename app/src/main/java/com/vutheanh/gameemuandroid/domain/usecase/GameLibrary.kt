package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.repository.CartridgeRepository
import java.io.IOException

internal data class ImportReport(val added: Int = 0, val duplicates: Int = 0, val rejected: Int = 0)

internal class GameLibrary(private val repository: CartridgeRepository) {
    suspend fun games() = repository.list()
    suspend fun game(id: String) = games().find { it.id == id } ?: throw IOException("Missing cartridge")

    suspend fun importFiles(sources: List<String>, progress: (Int) -> Unit): ImportReport {
        var report = ImportReport()
        for ((index, uri) in sources.withIndex()) {
            progress(index + 1)
            report = try {
                if (repository.importRom(uri)) report.copy(added = report.added + 1)
                else report.copy(duplicates = report.duplicates + 1)
            } catch (_: IOException) {
                report.copy(rejected = report.rejected + 1)
            } catch (_: SecurityException) {
                report.copy(rejected = report.rejected + 1)
            }
        }
        return report
    }

    suspend fun remove(ids: Set<String>) = repository.remove(ids)
    suspend fun renameSave(id: String, slot: Long, name: String) {
        val clean = name.trim()
        require(clean.length in 1..60)
        repository.editSave(id, slot, clean)
    }
    suspend fun deleteSave(id: String, slot: Long) = repository.editSave(id, slot, null)
}
