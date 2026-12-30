package com.vutheanh.gameemuandroid.domain.model

import com.vutheanh.gameemuandroid.core.model.Console

internal data class GamePreferences(
    val name: String = "NewPlayer",
    val avatar: Int = 1,
    val touchPlayer: Int = 1,
    val padPlayer: Int = 1,
    val opacity: Int = 70,
    val respectSilent: Boolean = false,
    val buttonHaptics: Boolean = true,
    val stickHaptics: Boolean = true,
    val favorite: Console = Console.GB,
    val introComplete: Boolean = false,
    val guideComplete: Boolean = false,
    val speeds: Map<Console, Int> = emptyMap()
) {
    fun speedFor(console: Console) = speeds[console]?.takeIf { it in 0..4 } ?: 1

    fun checked(): GamePreferences = copy(
        name = playerName(name) ?: "NewPlayer",
        avatar = avatar.takeIf { it in 1..20 } ?: 1,
        touchPlayer = touchPlayer.takeIf { it in 1..4 } ?: 1,
        padPlayer = padPlayer.takeIf { it in 1..4 } ?: 1,
        opacity = opacity.coerceIn(0, 100),
        speeds = speeds.filterValues { it in 0..4 }
    )
}

internal fun playerName(input: String): String? {
    val name = input.trim()
    if (name.codePointCount(0, name.length) !in 1..24) return null
    if (name.any { it.isISOControl() || it == '\u2028' || it == '\u2029' ||
            it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' }) return null
    return name.takeIf { it.any { c -> !c.isWhitespace() && c.category != CharCategory.FORMAT } }
}
