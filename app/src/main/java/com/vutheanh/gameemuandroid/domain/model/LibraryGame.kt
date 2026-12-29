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
    val resumeSlot get() = saves.firstOrNull()?.slot
}

internal data class GameSave(
    val slot: Long,
    val savedAt: Long,
    val name: String?,
    val thumbnail: File?
) {
    val automatic get() = slot == 0L
}
