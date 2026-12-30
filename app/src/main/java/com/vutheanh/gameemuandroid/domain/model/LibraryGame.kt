package com.vutheanh.gameemuandroid.domain.model

import java.io.File

internal data class LibraryGame(
    val id: String,
    val title: String,
    val extension: String,
    val bytes: Long,
    val position: Int,
    val lastPlayed: Long,
    val saves: List<GameSave>
) {
    // A manual or quick save is an explicit choice in History, never the implicit resume target.
    val resumeSave get() = saves.firstOrNull { it.automatic } ?: saves.firstOrNull { it.slot == -1L }
    val resumeSlot get() = resumeSave?.slot
}

internal data class GameSave(
    val slot: Long,
    val savedAt: Long,
    val name: String?,
    val thumbnail: File?
) {
    val automatic get() = slot == 0L
    val quick get() = slot == QUICK_SLOT

    companion object {
        // Separate from the legacy (-1), automatic (0) and timestamp-based manual slots.
        const val QUICK_SLOT = Long.MAX_VALUE
    }
}
