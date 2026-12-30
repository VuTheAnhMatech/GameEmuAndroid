package com.vutheanh.gameemuandroid.data.sdk

import com.vutheanh.gameemuandroid.domain.AccessPoint
import com.vutheanh.gameemuandroid.domain.AccessTier
import com.vutheanh.gameemuandroid.domain.FeatureAccess
import com.vutheanh.gameemuandroid.domain.GameLibraryAccess
import com.vutheanh.gameemuandroid.core.model.Console
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

@JsonClass(generateAdapter = true)
internal data class StatusData(
    val game_library: List<LibraryGroup> = emptyList(),
    val skins: List<LibraryGroup> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class LibraryGroup(val name: String? = null, val item: List<LibraryItem?>? = null)

@JsonClass(generateAdapter = true)
internal data class LibraryItem(val no: String? = null, val type: String? = null)

internal class LibraryRules {
    private val adapter = Moshi.Builder().build().adapter(StatusData::class.java)
    private val defaults = mapOf(0 to AccessTier.Free)
    val tiers = MutableStateFlow(defaults)
    val skinTiers = MutableStateFlow<Map<Console, Map<Int, AccessTier>>>(emptyMap())

    // The server uses iOS console names, independent of the visible filter abbreviations.
    private val aliases = mapOf(
        Console.GBA to listOf("gba", "gameboyadvance"), Console.GB to listOf("gbc", "gameboycolor"),
        Console.NES to listOf("nes", "nintendo"), Console.SNES to listOf("snes", "supernintendo"),
        Console.N64 to listOf("n64", "nintendo64"), Console.DS to listOf("nds", "ds", "nintendods"),
        Console.GENESIS to listOf("genesis", "genesisbeta", "segagenesis", "senga")
    )

    // Index zero represents "others". Reject partial groups and retain the last valid rule.
    fun update(json: String?) {
        if (json.isNullOrBlank()) {
            tiers.value = defaults
            skinTiers.value = emptyMap()
            return
        }
        val data = try {
            adapter.fromJson(json)
        } catch (_: Exception) { null } ?: return
        data.game_library.singleOrNull { it.name.equals("All", true) }?.validRules()?.let { tiers.value = it }
        val groups = data.skins.groupBy { it.name.orEmpty().lowercase().filter(Char::isLetterOrDigit) }
        val updated = skinTiers.value.toMutableMap()
        for ((console, names) in aliases) {
            val rules = names.firstNotNullOfOrNull { groups[it]?.singleOrNull()?.validRules() }
            if (rules != null) updated[console] = rules
        }
        skinTiers.value = updated
    }

    private fun LibraryGroup.validRules(): Map<Int, AccessTier>? {
        val parsed = mutableMapOf<Int, AccessTier>()
        for (item in this.item ?: return null) {
            val no = item?.no?.trim() ?: return null
            val index = if (no.equals("others", true)) 0 else no.toIntOrNull()?.takeIf { it > 0 } ?: return null
            val tier = AccessTier.entries.firstOrNull { it.name.equals(item.type, true) } ?: return null
            if (parsed.put(index, tier) != null) return null
        }
        return parsed.takeIf { 0 in it }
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

    override fun skinBadge(system: Console, oneBasedIndex: Int): Flow<AccessTier> =
        combine(rules.skinTiers, access.premium) { groups, premium ->
            if (premium) AccessTier.Free else groups[system]?.let { tier(oneBasedIndex, it) } ?: AccessTier.Free
        }.distinctUntilChanged()

    override suspend fun authorizeSkin(system: Console, oneBasedIndex: Int): Boolean {
        val group = rules.skinTiers.value[system]
        val point = when (group?.let { tier(oneBasedIndex, it) } ?: AccessTier.Free) {
            AccessTier.Free -> AccessPoint.FreeSkin
            AccessTier.Reward -> AccessPoint.RewardedSkin
            AccessTier.Vip -> AccessPoint.PremiumSkin
        }
        return access.authorize(point)
    }

    override suspend fun authorize(oneBasedIndex: Int): Boolean = access.authorize(
        when (tier(oneBasedIndex, rules.tiers.value)) {
            AccessTier.Free -> AccessPoint.FreeGame
            AccessTier.Reward -> AccessPoint.RewardedGame
            AccessTier.Vip -> AccessPoint.PremiumGame
        }
    )
}
