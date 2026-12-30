package com.android.xrayfa.common.routing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoutingRuleOrderingTest {

    private val ruleA = Rule(domain = listOf("full:a.example"), outboundTag = "proxy", ruleTag = "A")
    private val ruleB = Rule(domain = listOf("domain:example.com"), outboundTag = "direct", ruleTag = "B")

    @Test
    fun mixedPresetAndCustomRulesPreserveExactExecutionOrder() {
        val initial = defaultRouteList + listOf(ruleA, ruleB)
        val entries = buildRouteRuleEntries(initial)
        // Default active order: Telegram -> China -> AdBlock -> ruleA -> ruleB, then disabled Russia.
        assertEquals(
            listOf(
                "preset:telegram_google",
                "preset:china",
                "preset:block_ads",
            ),
            entries.take(3).map { it.key },
        )
        assertTrue(entries.take(5).all { it.enabled })
        assertEquals(RouteRuleEntry.Preset(BuiltInRoutePreset.BYPASS_RUSSIA, enabled = false), entries[5])

        // Drag ruleB (index 4) between Telegram (0) and China (1) -> index 1.
        val moved = moveRouteRuleEntry(entries, fromIndex = 4, toIndex = 1)
        val persisted = flattenRouteRuleEntries(initial, moved)

        // System rules stay first, then Telegram -> ruleB -> China (domain+ip) -> AdBlock -> ruleA -> disabled Russia.
        assertEquals(listOf("api"), persisted[0].inboundTag)
        assertEquals(listOf("tun"), persisted[1].inboundTag)
        assertEquals(RoutePresetRules.telegramRule, persisted[2])
        assertEquals(ruleB, persisted[3])
        assertEquals(chinaDirectRules[0], persisted[4])
        assertEquals(chinaDirectRules[1], persisted[5])
        assertEquals(RoutePresetRules.adBlockRule, persisted[6])
        assertEquals(ruleA, persisted[7])
        assertEquals(BuiltInRoutePreset.BYPASS_RUSSIA.disabledRules(), persisted.subList(8, 10))
    }

    @Test
    fun disabledPresetCanBeReorderedAndToggledInPlace() {
        val initial = defaultRouteList + listOf(ruleA)
        val entries = buildRouteRuleEntries(initial)
        // 0: Telegram, 1: China, 2: AdBlock, 3: ruleA, 4: Russia (disabled)
        assertEquals(RouteRuleEntry.Preset(BuiltInRoutePreset.BYPASS_RUSSIA, enabled = false), entries[4])

        // Drag disabled Russia from index 4 to index 0.
        val moved = moveRouteRuleEntry(entries, fromIndex = 4, toIndex = 0)
        val persistedDisabledAtTop = flattenRouteRuleEntries(initial, moved)
        val rebuilt = buildRouteRuleEntries(persistedDisabledAtTop)
        assertEquals(RouteRuleEntry.Preset(BuiltInRoutePreset.BYPASS_RUSSIA, enabled = false), rebuilt[0])
        assertFalse(BuiltInRoutePreset.BYPASS_RUSSIA.isEnabled(persistedDisabledAtTop))

        // Toggling Russia ON keeps it at index 0 instead of jumping to the bottom.
        val enabledInPlace = togglePresetRule(persistedDisabledAtTop, BuiltInRoutePreset.BYPASS_RUSSIA, enabled = true)
        assertTrue(BuiltInRoutePreset.BYPASS_RUSSIA.isEnabled(enabledInPlace))
        val rebuiltEnabled = buildRouteRuleEntries(enabledInPlace)
        assertEquals(RouteRuleEntry.Preset(BuiltInRoutePreset.BYPASS_RUSSIA, enabled = true), rebuiltEnabled[0])

        // Out-of-bounds moves are ignored.
        assertEquals(entries, moveRouteRuleEntry(entries, fromIndex = 0, toIndex = -1))
        assertEquals(entries, moveRouteRuleEntry(entries, fromIndex = 0, toIndex = 5))
        assertEquals(entries, moveRouteRuleEntry(entries, fromIndex = 1, toIndex = 1))
    }

    @Test
    fun toggleAddUpdateAndRemovePreserveOtherRulesOrder() {
        val added = addCustomRouteRule(defaultRouteList, ruleA)
        val entriesAfterAdd = buildRouteRuleEntries(added)
        // New custom rule is inserted at top (index 0) ahead of presets.
        assertEquals(ruleA, (entriesAfterAdd[0] as RouteRuleEntry.Custom).rule)

        // Toggle Russia ON -> stays at its current tail slot.
        val withRussia = togglePresetRule(added, BuiltInRoutePreset.BYPASS_RUSSIA, enabled = true)
        val russiaEntries = buildRouteRuleEntries(withRussia)
        assertTrue(russiaEntries.all { it.enabled })
        assertEquals(BuiltInRoutePreset.BYPASS_RUSSIA, (russiaEntries.last() as RouteRuleEntry.Preset).preset)

        // Toggle China OFF -> stays in place (index 2) rather than jumping to the tail.
        val withoutChina = togglePresetRule(withRussia, BuiltInRoutePreset.BYPASS_CHINA, enabled = false)
        assertFalse(BuiltInRoutePreset.BYPASS_CHINA.isEnabled(withoutChina))
        val afterDisable = buildRouteRuleEntries(withoutChina)
        assertEquals(RouteRuleEntry.Preset(BuiltInRoutePreset.BYPASS_CHINA, enabled = false), afterDisable[2])

        // Update and remove work by exact entry index even for duplicate custom rules.
        val dup = Rule(domain = listOf("dup.example"), outboundTag = "proxy")
        val withDups = addCustomRouteRule(addCustomRouteRule(defaultRouteList, dup), dup)
        val dupEntries = buildRouteRuleEntries(withDups)
        val updated = updateCustomRouteRule(withDups, dupEntries, entryIndex = 1, updatedRule = dup.copy(outboundTag = "direct"))
        assertEquals(listOf(dup, dup.copy(outboundTag = "direct")), extractCustomRules(updated))
        val removed = removeCustomRouteRule(updated, buildRouteRuleEntries(updated), entryIndex = 0)
        assertEquals(listOf(dup.copy(outboundTag = "direct")), extractCustomRules(removed))
    }

    @Test
    fun customRuleCanBeToggledInPlaceWithStableKeyAndReordered() {
        val initial = addCustomRouteRule(addCustomRouteRule(defaultRouteList, ruleB), ruleA)
        val entries = buildRouteRuleEntries(initial)
        // Order: ruleA (0), ruleB (1), Telegram (2), China (3), AdBlock (4), Russia (5, disabled)
        val keyA = entries[0].key
        val keyB = entries[1].key
        assertTrue(entries[0].enabled)

        // Toggle ruleA OFF in place: keeps index 0 and identical key for smooth Compose toggle animation.
        val disabledA = toggleCustomRouteRule(initial, entries, entryIndex = 0, enabled = false)
        val entriesAfterDisable = buildRouteRuleEntries(disabledA)
        assertEquals(keyA, entriesAfterDisable[0].key)
        assertFalse(entriesAfterDisable[0].enabled)
        assertTrue((entriesAfterDisable[0] as RouteRuleEntry.Custom).rule.disabled)
        assertEquals(keyB, entriesAfterDisable[1].key)
        assertTrue(entriesAfterDisable[1].enabled)

        // Reorder disabled ruleA past ruleB and Telegram (index 0 -> index 2).
        val movedDisabled = flattenRouteRuleEntries(
            disabledA,
            moveRouteRuleEntry(entriesAfterDisable, fromIndex = 0, toIndex = 2),
        )
        val entriesAfterMove = buildRouteRuleEntries(movedDisabled)
        assertEquals(keyA, entriesAfterMove[2].key)
        assertFalse(entriesAfterMove[2].enabled)

        // Re-enable ruleA in place at index 2.
        val reEnabledA = toggleCustomRouteRule(movedDisabled, entriesAfterMove, entryIndex = 2, enabled = true)
        val entriesAfterEnable = buildRouteRuleEntries(reEnabledA)
        assertEquals(keyA, entriesAfterEnable[2].key)
        assertTrue(entriesAfterEnable[2].enabled)
        assertEquals(ruleA, (entriesAfterEnable[2] as RouteRuleEntry.Custom).rule)

        // Duplicate custom rules toggle independently with distinct stable keys.
        val dup = Rule(domain = listOf("dup.example"), outboundTag = "proxy")
        val withDups = addCustomRouteRule(addCustomRouteRule(defaultRouteList, dup), dup)
        val dupEntries = buildRouteRuleEntries(withDups)
        val dupDisabledFirst = toggleCustomRouteRule(withDups, dupEntries, entryIndex = 0, enabled = false)
        val dupEntriesAfter = buildRouteRuleEntries(dupDisabledFirst)
        assertEquals(dupEntries[0].key, dupEntriesAfter[0].key)
        assertEquals(dupEntries[1].key, dupEntriesAfter[1].key)
        assertFalse(dupEntriesAfter[0].enabled)
        assertTrue(dupEntriesAfter[1].enabled)
    }
}
