package com.vutheanh.gameemuandroid.data.sdk

import android.content.Context
import com.vutheanh.gameemuandroid.R
import com.codez.flowkit.FlowKit
import com.codez.paymentkit.Consumption
import com.codez.paymentkit.DeliveryJournal
import com.codez.paymentkit.DeliveryRecord
import com.codez.paymentkit.PaymentProduct
import com.codez.paymentkit.PaymentStore
import com.codez.paymentkit.PaymentTransaction
import com.codez.paymentkit.ProductType
import com.codez.paymentkit.StorePurchase
import com.codez.paymentkit.StorePurchaseResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow

internal fun paymentConfiguration(context: Context) = sandboxBilling(
    context.getString(R.string.iap_demo_month), context.getString(R.string.iap_demo_month_price),
    context.getString(R.string.iap_demo_year), context.getString(R.string.iap_demo_year_price)
)

internal fun sandboxBilling(
    monthly: String = "Premium Monthly", monthlyPrice: String = "$2.99 / month",
    yearly: String = "Premium Yearly", yearlyPrice: String = "$24.99 / year"
): FlowKit.PaymentConfiguration {
    val catalog = listOf(
        PaymentProduct("demo.premium.monthly", monthly, monthlyPrice, ProductType.AUTO_RENEWABLE),
        PaymentProduct("demo.premium.yearly", yearly, yearlyPrice, ProductType.AUTO_RENEWABLE)
    )
    return FlowKit.PaymentConfiguration.Custom(
        products = catalog.associate { it.id to it.type },
        store = SandboxStore(catalog),
        journal = SandboxJournal(),
        dispatcher = Dispatchers.Main.immediate,
    )
}

private class SandboxStore(private val catalog: List<PaymentProduct>) : PaymentStore {
    private val owned = mutableMapOf<String, StorePurchase>()
    override val updates = emptyFlow<StorePurchase>()

    override suspend fun products() = catalog
    override suspend fun purchases() = owned.values.toList()

    override suspend fun purchase(productId: String): StorePurchaseResult {
        if (productId in owned) return StorePurchaseResult.AlreadyOwned
        val product = catalog.firstOrNull { it.id == productId } ?: return StorePurchaseResult.Cancelled
        val purchase = StorePurchase(PaymentTransaction("sandbox-${product.id}", product.id, product.type, null))
        owned[productId] = purchase
        return StorePurchaseResult.Purchase(purchase)
    }

    override suspend fun verify(purchase: StorePurchase) =
        owned[purchase.transaction.productId]?.transaction == purchase.transaction

    override suspend fun acknowledge(token: String) {
        val purchase = owned.values.single { it.transaction.purchaseToken == token }
        owned[purchase.transaction.productId] = purchase.copy(acknowledged = true)
    }

    override suspend fun consume(token: String) = Consumption.NOT_OWNED
}

private class SandboxJournal : DeliveryJournal {
    private val records = mutableMapOf<String, DeliveryRecord>()

    override suspend fun record(token: String) = records[token]
    override suspend fun save(record: DeliveryRecord) {
        records[record.transaction.purchaseToken] = record
    }
    override suspend fun unfinished() = records.values.filterNot(DeliveryRecord::consumed)
}

// Only the sandbox simulates an introductory period. It never charges or renews.
internal fun trialDaysFor(id: String): Int? = if (id == "demo.premium.monthly") 3 else null
