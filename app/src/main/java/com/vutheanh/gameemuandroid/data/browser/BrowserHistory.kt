package com.vutheanh.gameemuandroid.data.browser

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.vutheanh.gameemuandroid.domain.model.BrowserVisit
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

@JsonClass(generateAdapter = true)
internal data class StoredVisit(val url: String, val title: String, val time: Long)

@JsonClass(generateAdapter = true)
internal data class StoredHistory(val entries: List<StoredVisit>)

internal class BrowserHistory(private val store: DataStore<Preferences>) {
    private val key = stringPreferencesKey("browser_history")
    private val adapter = Moshi.Builder().build().adapter(StoredHistory::class.java)

    val visits = store.data.map { prefs ->
        read(prefs).map { BrowserVisit(it.url, it.title, it.time) }
    }.catch { if (it is IOException) emit(emptyList()) else throw it }

    private fun read(prefs: Preferences): List<StoredVisit> = prefs[key]?.let { json ->
        runCatching { adapter.fromJson(json)?.entries }.getOrNull()
    }.orEmpty()

    suspend fun record(visit: BrowserVisit) {
        store.edit { prefs ->
            val previous = read(prefs).filterNot { it.url == visit.url }
            val item = StoredVisit(visit.url, visit.title, visit.time)
            prefs[key] = adapter.toJson(StoredHistory(listOf(item) + previous.take(59)))
        }
    }

    suspend fun remove(url: String?) {
        store.edit { prefs ->
            if (url == null) prefs.remove(key)
            else prefs[key] = adapter.toJson(StoredHistory(read(prefs).filterNot { it.url == url }))
        }
    }
}
