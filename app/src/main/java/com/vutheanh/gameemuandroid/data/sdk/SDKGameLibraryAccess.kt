package com.vutheanh.gameemuandroid.data.sdk

import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

@JsonClass(generateAdapter = true)
internal data class StatusData(val game_library: List<LibraryGroup>)

@JsonClass(generateAdapter = true)
internal data class LibraryGroup(val name: String, val item: List<LibraryItem>)

@JsonClass(generateAdapter = true)
internal data class LibraryItem(val no: String, val type: String)

internal class LibraryRules {
    private val adapter = Moshi.Builder().build().adapter(StatusData::class.java)
    private val defaults = mapOf(0 to AccessTier.Free)
    val tiers = MutableStateFlow(defaults)

    // Index zero represents "others". Reject partial groups and retain the last valid rule.
    fun update(json: String?) {
        if (json.isNullOrBlank()) {
            tiers.value = defaults
            return
        }
        val group = try {
            adapter.fromJson(json)?.game_library?.singleOrNull { it.name.equals("All", true) }
        } catch (_: Exception) { null } ?: return
        val parsed = mutableMapOf<Int, AccessTier>()
        for (item in group.item) {
            val no = item.no.trim()
            val index = if (no.equals("others", true)) 0 else no.toIntOrNull()?.takeIf { it > 0 } ?: return
            val tier = AccessTier.entries.firstOrNull { it.name.equals(item.type, true) } ?: return
            if (parsed.put(index, tier) != null) return
        }
        if (0 in parsed) tiers.value = parsed
    }
}

internal class SDKGameLibraryAccess(
    private val rules: LibraryRules,
    private val access: FeatureAccess
) : GameLibraryAccess {
    private fun tier(index: Int, tiers: Map<Int, AccessTier>): AccessTier {
        require(index > 0)
        return tiers[index] ?: tiers.getValue(0)
    }

    // Previewing a badge never consumes a turn. Authorization always goes through FlowKit.
    override fun badge(oneBasedIndex: Int): Flow<AccessTier> =
        combine(rules.tiers, access.premium) { tiers, premium ->
            if (premium) AccessTier.Free else tier(oneBasedIndex, tiers)
        }.distinctUntilChanged()

    override suspend fun authorize(oneBasedIndex: Int): Boolean = access.authorize(
        when (tier(oneBasedIndex, rules.tiers.value)) {
            AccessTier.Free -> AccessPoint.FreeGame
            AccessTier.Reward -> AccessPoint.RewardedGame
            AccessTier.Vip -> AccessPoint.PremiumGame
        }
    )
}
