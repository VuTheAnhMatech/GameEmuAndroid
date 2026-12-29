package com.vutheanh.gameemuandroid.domain.repository

import com.vutheanh.gameemuandroid.domain.model.GameCheat

internal interface PlayerToolsRepository {
    suspend fun read(id: String): List<GameCheat>
    suspend fun write(id: String, cheats: List<GameCheat>)
    suspend fun screenshot(png: ByteArray, destination: String?)
}
