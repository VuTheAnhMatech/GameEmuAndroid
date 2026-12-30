package com.vutheanh.gameemuandroid.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import java.io.IOException

internal const val SKIN_CDN = "https://cdn.roku-universal-remote-tv.com/GEM/new/"
internal const val MAX_CDN_ARCHIVE = 100_000_000L
internal const val MAX_CATALOG = 1_048_576L

@JsonClass(generateAdapter = true)
internal data class SkinCatalog(val schemaVersion: Int, val skins: List<CatalogSkin>)

@JsonClass(generateAdapter = true)
internal data class CatalogSkin(
    val id: String, val name: String, val system: String, val gameTypeIdentifier: String,
    val version: Int, val variants: Map<String, SkinVariant>
) {
    val standard get() = variants.getValue("standard")
    val checksum get() = standard.sha256.lowercase()
    val url get() = SKIN_CDN + standard.file + "?revision=" + version + "-" + checksum

    fun needsUpdate(current: ControllerSkin?, cached: Boolean): Boolean {
        if (current == null) return true
        if (!current.builtIn || current.standard || current.recovery || current.name != name) return false
        return version > current.version || (!cached && version == current.version && checksum != current.sourceHash)
    }
}

@JsonClass(generateAdapter = true)
internal data class SkinVariant(val identifier: String, val file: String, val bytes: Long, val sha256: String)

private val catalogAdapter by lazy { Moshi.Builder().build().adapter(SkinCatalog::class.java) }
private val gameTypes = mapOf("GBA" to "gba", "GBC" to "gbc", "N64" to "n64", "NDS" to "ds",
    "NES" to "nes", "SNES" to "snes", "GEN" to "genesis")

internal fun decodeCatalog(json: String): List<CatalogSkin> {
    val catalog = catalogAdapter.fromJson(json) ?: throw IOException("Empty catalog")
    require(catalog.schemaVersion == 1 && catalog.skins.size in 1..512)
    val ids = mutableSetOf<String>()
    val names = mutableSetOf<String>()
    for (skin in catalog.skins) {
        val type = gameTypes[skin.system] ?: throw IOException("Unsupported console")
        require(skin.version > 0 && ids.add(skin.id) && names.add(skin.name))
        require(skin.gameTypeIdentifier == "com.retrogame.gameclassic.emuconsole.game.$type")
        require(skin.id.matches(Regex("[a-zA-Z0-9._-]{1,240}")))
        require(skin.name.matches(Regex(skin.system.lowercase() + "_[0-9]{2,}")))
        val file = skin.variants["standard"] ?: throw IOException("Missing standard variant")
        require(file.identifier == skin.id && file.bytes in 1..MAX_CDN_ARCHIVE)
        require(file.sha256.matches(Regex("[a-fA-F0-9]{64}")))
        // CDN paths are case-sensitive. Only permit a file below the expected console directory.
        val parts = file.file.split('/')
        require(parts.size == 4 && parts[0] == "skins" && parts[1].equals(skin.system, ignoreCase = true)
            && parts[2] == skin.name && parts[3] == skin.name + ".gemskin")
    }
    return catalog.skins.sortedBy { it.name }
}
