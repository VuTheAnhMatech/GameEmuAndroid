package com.vutheanh.gameemuandroid.data.skins

import android.content.Context
import android.util.Log
import com.vutheanh.gameemuandroid.core.network.GameDownloader
import com.vutheanh.gameemuandroid.data.remote.CatalogSkin
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.vutheanh.gameemuandroid.domain.model.*
import com.vutheanh.gameemuandroid.domain.repository.SkinRepository
import com.vutheanh.gameemuandroid.core.model.Console
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class LocalSkinRepository(
    private val context: Context, private val store: DataStore<Preferences>
) : SkinRepository {
    private val lock = Mutex()
    private val root = File(context.filesDir, "skins")
    private val revisions = stringSetPreferencesKey("skin_cdn_revisions_v1")
    private val sync by lazy { SkinCatalogSync(context.cacheDir) }
    private val favorites = stringSetPreferencesKey("skin_favorites")
    private val imports = stringSetPreferencesKey("skin_imports")
    private val selection = Console.entries.associateWith { stringPreferencesKey("skin_selected_" + it.name) }
    private val bundled by lazy {
        context.assets.open("skins/index.txt").bufferedReader().use { it.readLines() }.map { folder ->
            val info = context.assets.open("skins/$folder/info.json").use { it.readBytes() }
            parseSkin(info, folder, true)
        }
    }

    private var cache: Pair<Set<String>, List<ControllerSkin>>? = null

    @Synchronized
    private fun installed(folders: Set<String>): List<ControllerSkin> {
        cache?.takeIf { it.first == folders }?.let { return it.second }
        val list = readImported(folders)
        cache = folders to list
        return list
    }

    private fun readImported(folders: Set<String>) = folders.sorted().mapNotNull { folder ->
        if (!folder.matches(Regex("[a-f0-9-]{36}"))) return@mapNotNull null
        try {
            val dir = File(root, folder)
            parseSkin(File(dir, "info.json").readBytes(), folder, false,
                File(dir, "shared-buttons.json").takeIf { it.isFile }?.readBytes())
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    // Verify each rendered revision once per process, including its manifest and all button layers.
    private val verified = mutableMapOf<String, ControllerSkin?>()

    @Synchronized
    private fun catalog(receipts: Set<String>): List<ControllerSkin> {
        verified.keys.retainAll(receipts)
        val managed = bundled.associateByTo(linkedMapOf()) { it.id }
        for (receipt in receipts.sorted()) {
            if (receipt !in verified) verified[receipt] = readRevision(receipt)
            val skin = verified[receipt] ?: continue
            val base = managed[skin.id]
            if (base == null || (!base.standard && !base.recovery && base.system == skin.system &&
                base.name == skin.name && skin.version >= base.version)) managed[skin.id] = skin
        }
        return managed.values.toList()
    }

    private fun readRevision(receipt: String): ControllerSkin? {
        val parts = receipt.split(':')
        if (parts.size != 4 || !parts[0].matches(Regex("cdn-[a-f0-9-]{36}"))) return null
        val dir = File(root, parts[0])
        return try {
            if (installedHash(dir) != parts[3]) return null
            parseSkin(File(dir, "info.json").readBytes(), dir.name, false,
                File(dir, "shared-buttons.json").takeIf { it.isFile }?.readBytes())
                .copy(builtIn = true, packaged = false, version = parts[1].toInt(), sourceHash = parts[2])
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun read(p: Preferences) = SkinLibrary(
        catalog(p[revisions].orEmpty()) + installed(p[imports].orEmpty()), p[favorites].orEmpty(),
        selection.mapNotNull { (console, key) -> p[key]?.let { console to it } }.toMap()
    )

    override val library = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { read(it) }.distinctUntilChanged().flowOn(Dispatchers.IO)

    override suspend fun synchronize() {
        try {
            val result = synchronize(GameDownloader(allowRedirects = false))
            if (result.offline || result.failed > 0) {
                Log.i("SkinCDN", "Offline catalog=${result.offline}, failed updates=${result.failed}")
            }
        } catch (_: IOException) {
            Log.w("SkinCDN", "Local skin storage unavailable")
        }
    }

    internal suspend fun synchronize(client: GameDownloader) = withContext(Dispatchers.IO) {
        sync.synchronize(client, current = ::prepareSync, install = ::installRevision)
    }

    private suspend fun prepareSync(): List<ControllerSkin> = lock.withLock {
        // Only the sync writer creates cdn-* directories. Reclaim interrupted or corrupt updates.
        val prefs = store.data.first()
        val current = read(prefs).items
        val folders = current.filter { it.builtIn && !it.packaged }.mapTo(mutableSetOf()) { it.folder }
        val receipts = prefs[revisions].orEmpty()
        val valid = receipts.filterTo(mutableSetOf()) { it.substringBefore(':') in folders }
        if (valid != receipts) store.edit { it[revisions] = valid }
        root.listFiles().orEmpty().filter {
            it.name.matches(Regex("cdn-[a-f0-9-]{36}")) && it.name !in folders
        }.forEach { it.deleteRecursively() }
        current
    }

    private suspend fun installRevision(entry: CatalogSkin, archive: File) {
        val dir = File(root, "cdn-" + UUID.randomUUID())
        if (!dir.mkdirs()) throw IOException()
        var committed = false
        try {
            // Decode before taking the writer lock so a network update never stalls a user action.
            val parsed = unpackSkin(archive, dir, emptyList(), entry)
            val receipt = "${dir.name}:${entry.version}:${entry.checksum}:${installedHash(dir)}"
            currentCoroutineContext().ensureActive()
            lock.withLock {
                val previous = read(store.data.first()).items.firstOrNull { it.id == entry.id }
                if (!entry.needsUpdate(previous, cached = false)) return
                require(previous == null || previous.system == parsed.system)
                withContext(NonCancellable) {
                    store.edit { prefs ->
                        val keep = prefs[revisions].orEmpty().filterTo(mutableSetOf()) {
                            it.substringBefore(':') != previous?.folder
                        }
                        prefs[revisions] = keep + receipt
                    }
                    committed = true
                    if (previous != null && !previous.packaged) File(root, previous.folder).deleteRecursively()
                }
            }
        } finally {
            if (!committed) dir.deleteRecursively()
        }
    }

    override suspend fun apply(skin: ControllerSkin) = change { p, list ->
        if (list.none { it.id == skin.id && it.system == skin.system && !it.recovery }) throw IOException()
        p[selection.getValue(skin.system)] = skin.id
    }

    override suspend fun favorite(id: String) = change { p, list ->
        if (list.none { it.id == id && !it.recovery }) throw IOException()
        val old = p[favorites].orEmpty()
        p[favorites] = if (id in old) old - id else old + id
    }

    private suspend fun change(block: (MutablePreferences, List<ControllerSkin>) -> Unit) {
        lock.withLock { store.edit { block(it, read(it).items) } }
    }

    override suspend fun remove(ids: Set<String>) = withContext(Dispatchers.IO) {
        val folders = mutableSetOf<String>()
        change { p, list ->
            val removed = list.filter { !it.builtIn && it.id in ids }
            folders.addAll(removed.map { it.folder })
            val deleted = removed.map { it.id }.toSet()
            p[imports] = p[imports].orEmpty() - folders
            p[favorites] = p[favorites].orEmpty() - deleted
            selection.values.forEach { if (p[it] in deleted) p.remove(it) }
        }
        folders.forEach { File(root, it).deleteRecursively() }
    }

    suspend fun install(archive: File): SkinImport = withContext(Dispatchers.IO) {
        lock.withLock {
            val folder = File(root, UUID.randomUUID().toString())
            if (!folder.mkdirs()) throw IOException()
            var committed = false
            try {
                val skin = unpackSkin(archive, folder, read(store.data.first()).items)
                val duplicate = skin.folder != folder.name
                if (!duplicate) withContext(NonCancellable) {
                    store.edit { it[imports] = it[imports].orEmpty() + folder.name }
                    committed = true
                }
                SkinImport(skin, duplicate)
            } catch (error: RuntimeException) {
                ensureActive()
                throw IOException("Invalid skin", error)
            } finally {
                if (!committed) folder.deleteRecursively()
            }
        }
    }
}
