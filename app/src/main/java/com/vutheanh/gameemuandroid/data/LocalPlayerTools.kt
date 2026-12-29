package com.vutheanh.gameemuandroid.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.vutheanh.gameemuandroid.domain.model.CheatType
import com.vutheanh.gameemuandroid.domain.model.GameCheat
import com.vutheanh.gameemuandroid.domain.repository.PlayerToolsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException

@JsonClass(generateAdapter = true)
internal data class StoredCheat(val name: String, val type: String, val code: String, val enabled: Boolean)

@JsonClass(generateAdapter = true)
internal data class StoredCodes(val items: List<StoredCheat>)

internal class LocalPlayerTools(context: Context, private val store: DataStore<Preferences>) : PlayerToolsRepository {
    private val resolver = context.contentResolver
    private val adapter = Moshi.Builder().build().adapter(StoredCodes::class.java)
    private fun key(id: String) = stringPreferencesKey("cheat_codes_$id")

    override suspend fun read(id: String): List<GameCheat> {
        val json = store.data.first()[key(id)] ?: return emptyList()
        val saved = try { adapter.fromJson(json) } catch (_: com.squareup.moshi.JsonDataException) { null }
        return saved?.items.orEmpty().mapNotNull { item ->
            val type = CheatType.entries.find { it.name == item.type } ?: return@mapNotNull null
            GameCheat(item.name, type, item.code, item.enabled)
        }
    }

    override suspend fun write(id: String, cheats: List<GameCheat>) {
        val codes = StoredCodes(cheats.map { StoredCheat(it.name, it.type.name, it.code, it.enabled) })
        store.edit {
            if (cheats.isEmpty()) it.remove(key(id)) else it[key(id)] = adapter.toJson(codes)
        }
    }

    override suspend fun screenshot(png: ByteArray, destination: String?): Unit = withContext(Dispatchers.IO) {
        try {
            if (destination != null) {
                val uri = destination.toUri()
                if (uri.scheme != "content") throw IOException()
                resolver.openOutputStream(uri, "w")?.use { it.write(png) } ?: throw IOException()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "GameEmu-${System.currentTimeMillis()}.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/GameEmu")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw IOException()
                var published = false
                try {
                    resolver.openOutputStream(uri)?.use { it.write(png) } ?: throw IOException()
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    if (resolver.update(uri, values, null, null) == 0) throw IOException()
                    published = true
                } finally {
                    if (!published) resolver.delete(uri, null, null)
                }
            } else throw IOException()
        } catch (error: RuntimeException) {
            throw IOException(error)
        }
    }
}
