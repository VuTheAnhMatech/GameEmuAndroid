package com.vutheanh.gameemuandroid.data.sdk

import com.vutheanh.gameemuandroid.domain.PaywallSession
import com.vutheanh.gameemuandroid.domain.ProductChoice
import com.codez.flowkit.PaywallBinding
import com.codez.paymentkit.PaymentException
import com.codez.paymentkit.PaymentKit

internal class SDKPaywallSession(
    private val binding: PaywallBinding,
    private val payment: PaymentKit
) : PaywallSession {
    private val ids = binding.paywall.products.orEmpty()
    override val title = binding.paywall.title
    override val benefits = binding.paywall.benefits.orEmpty()
    override val selectedId = ids.getOrNull(binding.paywall.selectedIndex ?: 0)
    override val canWatchAd = binding.canWatchAd
    override val watchOnly = binding.paywall.isWatchAdsOnly
    override val busy = binding.isBusy
    override val canClose = binding.canClose
    override val pending = binding.isPaymentPending
    override val error = binding.paymentError

    override suspend fun products(): List<ProductChoice> = try {
        val catalog = payment.products().products.associateBy { it.id }
        ids.mapNotNull { id -> catalog[id]?.let { ProductChoice(id, it.title, it.displayPrice) } }
    } catch (_: PaymentException) {
        emptyList()
    }

    override suspend fun purchase(id: String) = binding.purchase(id)
    override suspend fun restore() = binding.restore()
    override suspend fun watchAd() = binding.watchAd()
    override fun close() = binding.close()
}
