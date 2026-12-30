package com.vutheanh.gameemuandroid.core.model

// Explicit IDs match player::System in Player.h.
enum class Console(val id: Int, val aspect: Float, val maxMiB: Int, vararg val formats: String) {
    GBA(0, 1.5f, 32, "gba"),
    NES(1, 4f / 3, 8, "nes"),
    SNES(2, 4f / 3, 8, "sfc", "smc"),
    GENESIS(3, 4f / 3, 10, "md", "gen", "bin"),
    GB(4, 160f / 144, 8, "gb", "gbc"),
    DS(5, 256f / 384, 512, "nds"),
    N64(6, 4f / 3, 64, "z64", "v64", "n64");

    companion object {
        fun forExtension(extension: String) = entries.firstOrNull { extension.lowercase() in it.formats }
    }
}
