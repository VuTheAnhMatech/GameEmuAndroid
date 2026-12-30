package com.vutheanh.gameemuandroid.domain

import kotlinx.coroutines.flow.StateFlow

internal data class ProductChoice(
    val id: String, val title: String, val price: String,
    val recurring: Boolean, val trialDays: Int? = null
)

internal data class PurchaseLabel(val text: String?, val color: String?, val fontSize: Int?)

internal interface PaywallSession {
    val title: String?
    val benefits: List<String>
    val selectedId: String?
    val button: PurchaseLabel?
    val trialButton: PurchaseLabel?
    val buttonColors: List<String>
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
