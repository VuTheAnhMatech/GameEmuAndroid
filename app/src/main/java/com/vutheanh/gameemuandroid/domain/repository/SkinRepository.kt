package com.vutheanh.gameemuandroid.domain.repository

import com.vutheanh.gameemuandroid.domain.model.ControllerSkin
import com.vutheanh.gameemuandroid.domain.model.SkinLibrary
import kotlinx.coroutines.flow.Flow

internal interface SkinRepository {
    val library: Flow<SkinLibrary>
    suspend fun synchronize()
    suspend fun apply(skin: ControllerSkin)
    suspend fun favorite(id: String)
    suspend fun remove(ids: Set<String>)
}
