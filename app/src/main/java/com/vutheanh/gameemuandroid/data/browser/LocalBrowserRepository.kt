package com.vutheanh.gameemuandroid.data.browser

import com.vutheanh.gameemuandroid.domain.model.isSkinFile
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.vutheanh.gameemuandroid.core.network.GameDownloader
import com.vutheanh.gameemuandroid.data.FileCartridgeRepository
import com.vutheanh.gameemuandroid.domain.model.BrowserVisit
import com.vutheanh.gameemuandroid.domain.model.GameDownload
import com.vutheanh.gameemuandroid.domain.repository.BrowserRepository
import com.vutheanh.gameemuandroid.domain.usecase.ImportReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

internal class LocalBrowserRepository(
    private val context: Context, store: DataStore<Preferences>,
    private val cartridges: FileCartridgeRepository,
    private val downloader: GameDownloader,
    private val skins: com.vutheanh.gameemuandroid.data.skins.LocalSkinRepository
) : BrowserRepository {
    private val visits = BrowserHistory(store)
    // One repository per process. Clean incomplete transfers left by process death.
    private val downloadCache by lazy {
        File(context.cacheDir, "rom-downloads").apply {
            if (!isDirectory && !mkdirs()) throw IOException()
            listFiles()?.filter { it.name.startsWith("browser-") && it.extension == "part" }
                ?.forEach { it.delete() }
        }
    }
    override val history = visits.visits
    override suspend fun record(visit: BrowserVisit) = visits.record(visit)
    override suspend fun remove(url: String?) = visits.remove(url)

    override suspend fun download(
        request: GameDownload, cookie: String?, progress: (Long, Long) -> Unit, importing: () -> Unit
    ): ImportReport = withContext(Dispatchers.IO) {
        val limit = downloadLimit(request.filename)
        val temp = File.createTempFile("browser-", ".part", downloadCache)
        try {
            downloader.fetch(request, temp, limit, cookie, progress)
            withContext(Dispatchers.Main.immediate) {
                ensureActive()
                importing()
            }
            ensureActive()
            try {
                if (isSkinFile(request.filename)) {
                    val result = skins.install(temp)
                    if (result.duplicate) ImportReport(duplicates = 1, skinSystem = result.skin.system)
                    else ImportReport(added = 1, skinsAdded = 1, skinSystem = result.skin.system)
                } else cartridges.library.importDownloaded(temp, request.filename)
            } catch (_: IOException) {
                ImportReport(rejected = 1)
            }
        } finally {
            temp.delete()
        }
    }
}
