package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import com.vutheanh.gameemuandroid.domain.repository.SkinRepository

internal class GameSkins(private val repository: SkinRepository) {
    val library = repository.library
    suspend fun synchronize() = repository.synchronize()
    suspend fun apply(skin: ControllerSkin) = repository.apply(skin)
    suspend fun favorite(id: String) = repository.favorite(id)
    suspend fun remove(ids: Set<String>) = repository.remove(ids)
}
