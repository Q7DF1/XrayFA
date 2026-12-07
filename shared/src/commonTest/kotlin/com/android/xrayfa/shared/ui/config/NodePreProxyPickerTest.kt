package com.android.xrayfa.shared.ui.config

import com.android.xrayfa.config.NodePreProxyPolicy
import com.android.xrayfa.model.Node
import kotlin.test.Test
import kotlin.test.assertEquals

class NodePreProxyPickerTest {
    private val hop = Node(
        id = 10,
        protocolPrefix = "vless",
        address = "hop.example.com",
        port = 443,
        subscriptionId = -1,
        remark = "HK Relay",
        url = "vless://00000000-0000-4000-8000-000000000001@hop.example.com:443#HK",
    )

    @Test
    fun addAndManualNodeDefaultToNoneWithoutInheritOption() {
        val model = preProxyPickerModel(
            ownerId = 0,
            selectedNodeId = null,
            nodes = listOf(hop),
            hasSubscriptionPreNode = false,
            noneLabel = "None",
            inheritLabel = "Use subscription setting",
            unavailableLabel = "Unavailable",
        )
        assertEquals("None", model.valueLabel)
        assertEquals(
            listOf("None" to null, "HK Relay" to 10),
            model.options,
        )
    }

    @Test
    fun subscriptionWithPreNodeDefaultsToInheritAndOffersNoneOverride() {
        val inherited = preProxyPickerModel(
            ownerId = 5,
            selectedNodeId = null,
            nodes = listOf(hop),
            hasSubscriptionPreNode = true,
            noneLabel = "None",
            inheritLabel = "Use subscription setting",
            unavailableLabel = "Unavailable",
        )
        assertEquals("Use subscription setting", inherited.valueLabel)
        assertEquals(
            listOf(
                "Use subscription setting" to null,
                "None" to NodePreProxyPolicy.DISABLED,
                "HK Relay" to 10,
            ),
            inherited.options,
        )

        val disabled = preProxyPickerModel(
            ownerId = 5,
            selectedNodeId = NodePreProxyPolicy.DISABLED,
            nodes = listOf(hop),
            hasSubscriptionPreNode = true,
            noneLabel = "None",
            inheritLabel = "Use subscription setting",
            unavailableLabel = "Unavailable",
        )
        assertEquals("None", disabled.valueLabel)
    }
}
