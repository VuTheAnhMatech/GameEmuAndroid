package com.vutheanh.gameemuandroid.data.skins

import com.vutheanh.gameemuandroid.core.network.GameDownloader
import com.vutheanh.gameemuandroid.data.remote.*
import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import com.vutheanh.gameemuandroid.domain.model.GameDownload
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import okio.ByteString.Companion.toByteString

// The incoming archive and the rasterized files have different hashes.
private fun MessageDigest.addFile(file: File) {
    file.inputStream().buffered().use { input ->
        val buffer = ByteArray(65536)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            update(buffer, 0, count)
        }
    }
}

private fun MessageDigest.hex() = digest().toByteString().hex()

internal fun installedHash(folder: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val files = folder.listFiles() ?: throw IOException("Missing installed skin")
    for (file in files.sortedBy { it.name }) {
        require(file.isFile)
        digest.update((file.name + ":" + file.length() + ":").toByteArray())
        digest.addFile(file)
    }
    return digest.hex()
}

internal data class SyncResult(val updated: Int, val failed: Int, val offline: Boolean)

internal class SkinCatalogSync(private val cache: File) {
    private val running = Mutex()

    private suspend fun catalog(client: GameDownloader): Pair<List<CatalogSkin>, Boolean> {
        val saved = File(cache, "skin-catalog.json")
        val next = File(cache, "skin-catalog.part")
        try {
            client.fetch(GameDownload(SKIN_CDN + "catalog.json", "catalog.json"), next, MAX_CATALOG, null) { _, _ -> }
            val entries = decodeCatalog(next.readText())
            next.renameTo(saved)
            return entries to false
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            if (saved.length() !in 1..MAX_CATALOG) throw error
            return decodeCatalog(saved.readText()) to true
        } finally {
            next.delete()
        }
    }

    suspend fun synchronize(
        client: GameDownloader,
        current: suspend () -> List<ControllerSkin>,
        install: suspend (CatalogSkin, File) -> Unit
    ): SyncResult {
        if (!running.tryLock()) return SyncResult(0, 0, false)
        val temporary = File(cache, "skin-update.part")
        try {
            val installed = current().associateBy { it.id }
            val (entries, offline) = try {
                catalog(client)
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                return SyncResult(0, 0, true)
            }
            var updated = 0
            var failed = 0
            for (entry in entries) {
                currentCoroutineContext().ensureActive()
                if (!entry.needsUpdate(installed[entry.id], offline)) continue
                try {
                    val bytes = entry.standard.bytes
                    client.fetch(GameDownload(entry.url, entry.name + ".gemskin"), temporary, bytes, null) { _, _ -> }
                    require(temporary.length() == bytes)
                    val digest = MessageDigest.getInstance("SHA-256")
                    digest.addFile(temporary)
                    require(digest.hex() == entry.checksum)
                    currentCoroutineContext().ensureActive()
                    install(entry, temporary)
                    updated++
                } catch (_: Exception) {
                    currentCoroutineContext().ensureActive()
                    // Do not advance this revision. The next launch will retry this skin.
                    failed++
                } finally {
                    temporary.delete()
                }
            }
            return SyncResult(updated, failed, offline)
        } finally {
            running.unlock()
        }
    }
}
