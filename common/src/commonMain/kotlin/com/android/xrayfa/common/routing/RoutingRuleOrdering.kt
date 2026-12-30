package com.android.xrayfa.common.routing

/** Built-in Quick Config preset rules managed by the route settings screen. */
object RoutePresetRules {
    const val TELEGRAM_TAG = "Proxy Telegram & Google"
    const val CHINA_TAG = "Bypass Mainland China"
    const val AD_BLOCK_TAG = "Ad Block"

    val telegramRule = Rule(
        type = "field",
        outboundTag = "proxy",
        domain = listOf("geosite:telegram", "geosite:google"),
        ruleTag = TELEGRAM_TAG,
    )

    val adBlockRule = Rule(
        type = "field",
        outboundTag = "block",
        domain = listOf("geosite:category-ads-all"),
        ruleTag = AD_BLOCK_TAG,
    )

    fun isSystemRule(rule: Rule): Boolean =
        rule.inboundTag?.any { it == "api" || it == "tun" } == true

    fun isPresetRule(rule: Rule): Boolean {
        val normalized = if (rule.disabled) rule.copy(disabled = false) else rule
        return normalized == telegramRule || isRegionPresetRule(normalized) || normalized == adBlockRule
    }
}

/** Built-in toggleable presets that participate in the unified routing priority list. */
enum class BuiltInRoutePreset(val id: String, val rules: List<Rule>) {
    BYPASS_CHINA("china", RegionRoutingPreset.CHINA.rules),
    BYPASS_RUSSIA("russia", RegionRoutingPreset.RUSSIA.rules),
    PROXY_TELEGRAM_GOOGLE("telegram_google", listOf(RoutePresetRules.telegramRule)),
    BLOCK_ADS("block_ads", listOf(RoutePresetRules.adBlockRule));

    fun isEnabled(allRules: List<Rule>): Boolean = allRules.containsAll(rules)

    fun disabledRules(): List<Rule> = rules.map { it.copy(disabled = true) }

    fun isDisabledStored(allRules: List<Rule>): Boolean = allRules.containsAll(disabledRules())
}

/** A single row in the unified routing rules list (built-in preset or user custom rule). */
sealed interface RouteRuleEntry {
    val key: String
    val enabled: Boolean

    data class Preset(
        val preset: BuiltInRoutePreset,
        override val enabled: Boolean,
    ) : RouteRuleEntry {
        override val key: String get() = "preset:${preset.id}"
    }

    data class Custom(
        override val key: String,
        val rule: Rule,
    ) : RouteRuleEntry {
        override val enabled: Boolean get() = !rule.disabled
    }
}

fun extractCustomRules(rules: List<Rule>): List<Rule> =
    rules.filterNot { RoutePresetRules.isSystemRule(it) || RoutePresetRules.isPresetRule(it) }

/**
 * Projects persisted Xray [Rule]s into a unified priority-ordered list mixing
 * presets (enabled or disabled, preserving their exact user-chosen positions) and custom rules.
 */
fun buildRouteRuleEntries(allRules: List<Rule>): List<RouteRuleEntry> {
    val enabledPresets = BuiltInRoutePreset.entries.filter { it.isEnabled(allRules) }.toSet()
    val disabledStoredPresets = BuiltInRoutePreset.entries
        .filter { it !in enabledPresets && it.isDisabledStored(allRules) }
        .toSet()
    val emittedPresets = mutableSetOf<BuiltInRoutePreset>()
    val customSeen = mutableMapOf<Rule, Int>()
    val orderedEntries = mutableListOf<RouteRuleEntry>()

    for (rule in allRules) {
        if (RoutePresetRules.isSystemRule(rule)) continue
        val normalized = if (rule.disabled) rule.copy(disabled = false) else rule
        val matchedEnabled = enabledPresets.firstOrNull { !rule.disabled && normalized in it.rules }
        if (matchedEnabled != null) {
            if (emittedPresets.add(matchedEnabled)) {
                orderedEntries += RouteRuleEntry.Preset(matchedEnabled, enabled = true)
            }
            continue
        }
        val matchedDisabled = disabledStoredPresets.firstOrNull { rule.disabled && normalized in it.rules }
        if (matchedDisabled != null) {
            if (emittedPresets.add(matchedDisabled)) {
                orderedEntries += RouteRuleEntry.Preset(matchedDisabled, enabled = false)
            }
            continue
        }
        val occurrence = (customSeen[normalized] ?: 0) + 1
        customSeen[normalized] = occurrence
        orderedEntries += RouteRuleEntry.Custom(
            key = "custom:${normalized.hashCode()}:$occurrence",
            rule = rule,
        )
    }

    val missingDisabledPresets = BuiltInRoutePreset.entries
        .filterNot { it in emittedPresets }
        .map { RouteRuleEntry.Preset(it, enabled = false) }

    return orderedEntries + missingDisabledPresets
}

/**
 * Serializes a unified [RouteRuleEntry] list back to persisted [Rule]s while preserving
 * leading system rules (`api`, `tun`) and the exact user-chosen position of every entry
 * (disabled presets are stored with `disabled = true` and omitted from Xray runtime JSON).
 */
fun flattenRouteRuleEntries(allRules: List<Rule>, entries: List<RouteRuleEntry>): List<Rule> {
    val system = allRules.filter(RoutePresetRules::isSystemRule)
    val ordered = buildList {
        for (entry in entries) {
            when (entry) {
                is RouteRuleEntry.Preset -> {
                    if (entry.enabled) {
                        addAll(entry.preset.rules)
                    } else {
                        addAll(entry.preset.disabledRules())
                    }
                }
                is RouteRuleEntry.Custom -> add(entry.rule)
            }
        }
    }
    return system + ordered
}

/** Moves any entry from [fromIndex] to [toIndex] within [entries]. */
fun moveRouteRuleEntry(entries: List<RouteRuleEntry>, fromIndex: Int, toIndex: Int): List<RouteRuleEntry> {
    if (fromIndex !in entries.indices || toIndex !in entries.indices || fromIndex == toIndex) {
        return entries
    }
    val mutable = entries.toMutableList()
    val item = mutable.removeAt(fromIndex)
    mutable.add(toIndex, item)
    return mutable
}

/** Toggles a built-in preset ON or OFF in place without disturbing its position in the list. */
fun togglePresetRule(allRules: List<Rule>, preset: BuiltInRoutePreset, enabled: Boolean): List<Rule> {
    val entries = buildRouteRuleEntries(allRules).toMutableList()
    // Clean up any partial orphan fragment of this preset if present as a Custom row.
    entries.removeAll { it is RouteRuleEntry.Custom && it.rule.copy(disabled = false) in preset.rules }
    val existingIndex = entries.indexOfFirst { it is RouteRuleEntry.Preset && it.preset == preset }
    if (existingIndex >= 0) {
        entries[existingIndex] = RouteRuleEntry.Preset(preset, enabled = enabled)
    } else {
        entries.add(RouteRuleEntry.Preset(preset, enabled = enabled))
    }
    return flattenRouteRuleEntries(allRules, entries)
}

/** Prepends a new custom rule at the top of active rules so overrides take priority by default. */
fun addCustomRouteRule(allRules: List<Rule>, newRule: Rule): List<Rule> {
    val entries = buildRouteRuleEntries(allRules).toMutableList()
    entries.add(0, RouteRuleEntry.Custom(key = "custom:new", rule = newRule))
    return flattenRouteRuleEntries(allRules, entries)
}

/** Toggles a specific custom entry ON or OFF in place without disturbing its position in [entries]. */
fun toggleCustomRouteRule(
    allRules: List<Rule>,
    entries: List<RouteRuleEntry>,
    entryIndex: Int,
    enabled: Boolean,
): List<Rule> {
    val target = entries.getOrNull(entryIndex) as? RouteRuleEntry.Custom ?: return allRules
    val mutable = entries.toMutableList()
    mutable[entryIndex] = target.copy(rule = target.rule.copy(disabled = !enabled))
    return flattenRouteRuleEntries(allRules, mutable)
}

/** Updates a specific custom entry by its position in [entries]. */
fun updateCustomRouteRule(allRules: List<Rule>, entries: List<RouteRuleEntry>, entryIndex: Int, updatedRule: Rule): List<Rule> {
    val target = entries.getOrNull(entryIndex) as? RouteRuleEntry.Custom ?: return allRules
    val mutable = entries.toMutableList()
    mutable[entryIndex] = target.copy(rule = updatedRule)
    return flattenRouteRuleEntries(allRules, mutable)
}

/** Removes a specific custom entry by its position in [entries]. */
fun removeCustomRouteRule(allRules: List<Rule>, entries: List<RouteRuleEntry>, entryIndex: Int): List<Rule> {
    if (entries.getOrNull(entryIndex) !is RouteRuleEntry.Custom) return allRules
    val mutable = entries.toMutableList()
    mutable.removeAt(entryIndex)
    return flattenRouteRuleEntries(allRules, mutable)
}
