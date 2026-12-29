package com.vutheanh.gameemuandroid.domain

import kotlinx.coroutines.flow.StateFlow

internal data class ProductChoice(val id: String, val title: String, val price: String)

internal interface PaywallSession {
    val title: String?
    val benefits: List<String>
    val selectedId: String?
    val canWatchAd: Boolean
    val watchOnly: Boolean
    val busy: StateFlow<Boolean>
    val canClose: StateFlow<Boolean>
    val pending: StateFlow<Boolean>
    val error: StateFlow<String?>
    suspend fun products(): List<ProductChoice>
    suspend fun purchase(id: String)
    suspend fun watchAd()
    suspend fun restore()
    fun close()
}
