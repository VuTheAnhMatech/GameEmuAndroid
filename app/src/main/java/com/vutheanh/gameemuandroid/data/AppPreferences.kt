package com.vutheanh.gameemuandroid.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

// Mỗi file DataStore chỉ được có một instance trong process, nên tạo bằng delegate ở cấp file.
internal val Context.appDataStore: DataStore<Preferences> by preferencesDataStore("app_preferences")

/** Đọc bằng Flow, ghi bằng suspend. Thêm key: một `xxxPreferencesKey`, một `Flow` và một hàm `set`. */
internal class AppPreferences(private val dataStore: DataStore<Preferences>) {
    // Đọc file lỗi thì dùng giá trị mặc định thay vì crash.
    private val data: Flow<Preferences> = dataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val firstOpen: Flow<Boolean> = data.map { it[FIRST_OPEN] ?: true }

    suspend fun setFirstOpen(value: Boolean) {
        dataStore.edit { it[FIRST_OPEN] = value }
    }

    private companion object {
        val FIRST_OPEN = booleanPreferencesKey("first-open")
    }
}
