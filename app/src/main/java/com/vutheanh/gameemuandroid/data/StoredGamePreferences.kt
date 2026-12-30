package com.vutheanh.gameemuandroid.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.vutheanh.gameemuandroid.domain.model.GamePreferences
import com.vutheanh.gameemuandroid.domain.repository.GamePreferencesRepository
import com.vutheanh.gameemuandroid.core.model.Console
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

internal class StoredGamePreferences(private val store: DataStore<Preferences>) : GamePreferencesRepository {
    private val name = stringPreferencesKey("profile_name")
    private val avatar = intPreferencesKey("profile_avatar")
    private val touch = intPreferencesKey("touch_player")
    private val pad = intPreferencesKey("pad_player")
    private val opacity = intPreferencesKey("controls_opacity")
    private val silent = booleanPreferencesKey("respect_silent")
    private val buttons = booleanPreferencesKey("buttons_haptic")
    private val stick = booleanPreferencesKey("stick_haptic")
    private val favorite = stringPreferencesKey("intro_console")
    private val intro = booleanPreferencesKey("intro_complete")
    private val guide = booleanPreferencesKey("guide_complete")
    private val speeds = Console.entries.associateWith { intPreferencesKey("speed_" + it.name) }
    private val defaults = GamePreferences()

    private fun read(p: Preferences) = GamePreferences(
        name = p[name] ?: defaults.name,
        avatar = p[avatar] ?: defaults.avatar,
        touchPlayer = p[touch] ?: defaults.touchPlayer,
        padPlayer = p[pad] ?: defaults.padPlayer,
        opacity = p[opacity] ?: defaults.opacity,
        respectSilent = p[silent] ?: defaults.respectSilent,
        buttonHaptics = p[buttons] ?: defaults.buttonHaptics,
        stickHaptics = p[stick] ?: defaults.stickHaptics,
        favorite = Console.entries.find { it.name == p[favorite] } ?: defaults.favorite,
        introComplete = p[intro] ?: false,
        guideComplete = p[guide] ?: false,
        speeds = speeds.mapNotNull { (console, key) -> p[key]?.let { console to it } }.toMap()
    ).checked()

    override val values = store.data.map(::read).distinctUntilChanged().catch {
        if (it is IOException) emit(defaults) else throw it
    }

    override suspend fun update(change: (GamePreferences) -> GamePreferences) {
        store.edit { p ->
            val next = change(read(p))
            p[name] = next.name
            p[avatar] = next.avatar
            p[touch] = next.touchPlayer
            p[pad] = next.padPlayer
            p[opacity] = next.opacity
            p[silent] = next.respectSilent
            p[buttons] = next.buttonHaptics
            p[stick] = next.stickHaptics
            p[favorite] = next.favorite.name
            p[intro] = next.introComplete
            p[guide] = next.guideComplete
            speeds.forEach { (console, key) ->
                val speed = next.speeds[console]
                if (speed == null) p.remove(key) else p[key] = speed
            }
        }
    }
}
