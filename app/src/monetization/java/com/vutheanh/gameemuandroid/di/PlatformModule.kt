package com.vutheanh.gameemuandroid.di

import android.content.Context
import com.vutheanh.gameemuandroid.data.RemoteConfigKey
import com.vutheanh.gameemuandroid.data.RemoteConfigService
import com.vutheanh.gameemuandroid.data.sdk.LibraryRules
import com.vutheanh.gameemuandroid.data.sdk.SDKFeatureAccess
import com.vutheanh.gameemuandroid.data.sdk.SDKFlowBadgePreview
import com.vutheanh.gameemuandroid.data.sdk.paymentConfiguration
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.FlowBadgePreview
import com.vutheanh.gameemuandroid.ui.navigation.AppPresenter
import com.vutheanh.gameemuandroid.ui.navigation.SdkPresenter
import com.codez.adkit.AdKit
import com.codez.adkit.AdmobProvider
import com.codez.adkit.AppLovinProvider
import com.codez.flowkit.FlowKit
import com.codez.paymentkit.PaymentKit
import org.json.JSONObject
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

internal val platformModule = module {
    single(createdAtStart = true) { SdkRuntime(androidContext(), get(), get()) }
    single<AppPresenter> { get<SdkRuntime>().presenter }
    single<FeatureAccess> { SDKFeatureAccess(get<SdkRuntime>().flow) }
    single<FlowBadgePreview> { SDKFlowBadgePreview(get<SdkRuntime>().flow) }
}

internal class SdkRuntime(context: Context, remote: RemoteConfigService, rules: LibraryRules) {
    private val max = context.assets.open("adkit_adapter_info.json").bufferedReader().use {
        JSONObject(it.readText()).optJSONObject("applovin")
    }
    private val ads = AdKit(context, providers = buildList {
        add(AdmobProvider(context))
        if (max != null) add(AppLovinProvider(context))
    }, defaultProvider = "admob")

    private val maxPositions = max?.optJSONObject("placement_ids")?.let { formats ->
        formats.keys().asSequence().associateWith {
            formats.getJSONObject(it).keys().asSequence().toSet()
        }
    }.orEmpty()

    val presenter = SdkPresenter(ads, maxPositions) { payment() }
    val flow = FlowKit(presenter, paymentConfiguration(context), context = context)
    private fun payment(): PaymentKit = flow.payment

    init {
        fun refresh() {
            RemoteConfigKey.Position.entries.forEach { flow.update(it, remote.json(it)) }
            ads.updateNativeConfig(remote.json(RemoteConfigKey.Ad.config_show_native_ad) ?: "[]")
            ads.updateBannerConfig(remote.json(RemoteConfigKey.Ad.config_show_banner_ad) ?: "[]")
            rules.update(remote.json(RemoteConfigKey.General.config_show_status_data))
        }
        remote.onActivated = ::refresh
        refresh()
    }
}
