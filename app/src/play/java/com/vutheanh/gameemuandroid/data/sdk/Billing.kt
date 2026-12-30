package com.vutheanh.gameemuandroid.data.sdk

import android.content.Context
import com.codez.flowkit.FlowKit
import com.codez.paymentkit.ProductType
import org.json.JSONObject

internal fun paymentConfiguration(context: Context): FlowKit.PaymentConfiguration {
    val billing = context.assets.open("billing.json").bufferedReader().use { JSONObject(it.readText()) }
    val products = billing.getJSONObject("products")
    val plans = billing.optJSONObject("basePlanIds") ?: JSONObject()
    return FlowKit.PaymentConfiguration.GooglePlay(
        products = products.keys().asSequence().associateWith { ProductType.valueOf(products.getString(it)) },
        playPublicKey = billing.getString("playPublicKey"),
        basePlanIds = plans.keys().asSequence().associateWith { plans.getString(it) }
    )
}

// Current PaymentKit checks out the base plan only, without an introductory offer token.
internal fun trialDaysFor(@Suppress("UNUSED_PARAMETER") id: String): Int? = null
