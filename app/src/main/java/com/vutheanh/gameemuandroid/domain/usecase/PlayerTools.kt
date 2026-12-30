package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.model.CheatType
import com.vutheanh.gameemuandroid.domain.model.GameCheat
import com.vutheanh.gameemuandroid.domain.repository.PlayerToolsRepository
import com.vutheanh.gameemuandroid.core.model.Console

internal class PlayerTools(private val repository: PlayerToolsRepository) {
    suspend fun read(id: String, system: Console): List<GameCheat> {
        val stored = repository.read(id)
        return stored.takeIf { valid(it, system) }.orEmpty()
    }

    fun valid(items: List<GameCheat>, system: Console): Boolean =
        items.size <= CheatType.MAX_LINES &&
            items.all { it.name.isNotBlank() && it.name.length <= 60 && it.type.system == system &&
                it.type.normalize(it.code) == it.code } &&
            items.sumOf { it.code.lines().size } <= CheatType.MAX_LINES &&
            items.distinctBy { it.type to it.code }.size == items.size

    suspend fun save(id: String, items: List<GameCheat>, system: Console) {
        require(valid(items, system))
        repository.write(id, items)
    }

    suspend fun screenshot(png: ByteArray, destination: String?) = repository.screenshot(png, destination)
}

internal fun List<GameCheat>.activeCodes() = filter { it.enabled }.flatMap { it.code.lines() }
