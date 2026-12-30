package com.vutheanh.gameemuandroid.domain.model

import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.core.model.Key

internal val skinSystems = listOf(Console.N64, Console.DS, Console.GBA, Console.NES, Console.SNES, Console.GB, Console.GENESIS)
internal fun Console.skinLabel() = when (this) {
    Console.GB -> "GBC"
    Console.DS -> "NDS"
    Console.GENESIS -> "GEN"
    else -> name
}

internal fun isSkinFile(name: String) = name.substringAfterLast('.', "").lowercase() in setOf("deltaskin", "gemskin")

// All frames are fractions of the same stage, including the space above controller-only artwork.
internal data class SkinFrame(val x: Float, val y: Float, val width: Float, val height: Float) {
    fun contains(px: Float, py: Float) = px >= x && px < x + width && py >= y && py < y + height
}

internal enum class SkinAction { Menu, Speed, HoldSpeed, QuickSave, QuickLoad }
internal data class SkinButton(
    val frame: SkinFrame, val hit: SkinFrame, val keys: Set<Key>,
    val directions: Map<String, Key>, val analog: Boolean, val action: SkinAction?,
    val thumb: SkinSprite? = null
)

internal data class SkinSprite(val file: String, val frame: SkinFrame)
internal data class SkinLayer(val normal: SkinSprite, val pressed: Map<Key, SkinSprite>)

internal data class SkinLayout(
    val wide: Boolean, val aspect: Float, val art: SkinFrame, val screens: List<SkinFrame>,
    val buttons: List<SkinButton>, val overlay: Boolean, val background: String, val layers: List<SkinLayer>
) {
    fun buttonAt(x: Float, y: Float): SkinButton? =
        buttons.firstOrNull { it.frame.contains(x, y) } ?: buttons.firstOrNull { it.hit.contains(x, y) }
}

internal data class ControllerSkin(
    val id: String, val name: String, val system: Console, val folder: String,
    val builtIn: Boolean, val portrait: SkinLayout?, val landscape: SkinLayout?,
    val packaged: Boolean = builtIn, val version: Int = 0, val sourceHash: String = ""
) {
    val recovery get() = builtIn && folder.endsWith("_gameplay_default")
    val standard get() = builtIn && folder.endsWith("_standard")
    fun layout(wide: Boolean) = if (wide) landscape else portrait
}

// Same stable IDs as BuiltInSkinCatalog.newSkinNames on iOS. A filename alone
// must not move an older or imported skin ahead of Standard in Remote Config.
private val prioritySkins = mapOf(
    "com.retrogame.gameclassic.emuconsole.skin.gba.retro-green" to "gba_01",
    "com.retrogame.gameclassic.emuconsole.skin.gba.underwater" to "gba_02",
    "com.retrogame.gameclassic.emuconsole.skin.gbc.retro-yellow" to "gbc_01",
    "com.retrogame.gameclassic.emuconsole.skin.gbc.orange-dark" to "gbc_02",
    "com.retrogame.gameclassic.emuconsole.skin.n64.n64-01" to "n64_01",
    "com.retrogame.gameclassic.emuconsole.skin.n64.n64-02" to "n64_02",
    "com.retrogame.gameclassic.emuconsole.skin.ds.nds-01-pink" to "nds_01",
    "com.retrogame.gameclassic.emuconsole.skin.ds.ivory-retro" to "nds_02",
    "com.retrogame.gameclassic.emuconsole.skin.ds.nds-03" to "nds_03",
    "com.retrogame.gameclassic.emuconsole.skin.ds.nds-04" to "nds_04",
    "com.retrogame.gameclassic.emuconsole.skin.nes.nes-01" to "nes_01",
    "com.retrogame.gameclassic.emuconsole.skin.nes.nes-02" to "nes_02",
    "com.retrogame.gameclassic.emuconsole.skin.snes.snes-01" to "snes_01",
    "com.retrogame.gameclassic.emuconsole.skin.snes.snes-02" to "snes_02"
)

private val catalogOrder = compareBy<ControllerSkin> {
    when {
        it.builtIn && it.id in prioritySkins -> 0
        it.standard -> 1
        else -> 2
    }
}.thenBy { prioritySkins[it.id] ?: it.name }.thenBy { it.id }

internal data class SkinLibrary(
    val items: List<ControllerSkin> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val preferred: Map<Console, String> = emptyMap()
) {
    fun selected(system: Console) = items.firstOrNull { it.system == system && !it.recovery && it.id == preferred[system] }
        ?: items.firstOrNull { it.system == system && it.builtIn && it.name.endsWith("_01") }
        ?: items.firstOrNull { it.system == system && it.standard }

    // Resolve a missing preview independently of the selected controller.
    fun previewFor(skin: ControllerSkin, wide: Boolean): ControllerSkin? =
        skin.takeIf { it.layout(wide)?.let { layout -> !wide || layout.aspect >= 1f } == true }
            ?: items.firstOrNull { it.system == skin.system && it.recovery && it.layout(wide) != null }

    fun playable(system: Console, wide: Boolean) = selected(system)?.takeIf { it.layout(wide) != null }
        ?: items.firstOrNull { it.system == system && it.recovery && it.layout(wide) != null }
        ?: items.firstOrNull { it.system == system && it.standard && it.layout(wide) != null }

    // Match the catalog order before pinning the active skin or filtering favorites.
    val positions: Map<String, Int> by lazy {
        buildMap {
            items.filterNot { it.recovery }.groupBy { it.system }.values.forEach { group ->
                group.sortedWith(catalogOrder).forEachIndexed { index, skin -> put(skin.id, index + 1) }
            }
        }
    }

    fun list(system: Console, favoritesOnly: Boolean): List<ControllerSkin> {
        val active = selected(system)?.id
        return items.filter { it.system == system && !it.recovery && (!favoritesOnly || it.id in favorites) }
            .sortedWith(compareByDescending<ControllerSkin> { it.id == active }.thenBy { positions.getValue(it.id) })
    }
}

internal data class SkinImport(val skin: ControllerSkin, val duplicate: Boolean)
