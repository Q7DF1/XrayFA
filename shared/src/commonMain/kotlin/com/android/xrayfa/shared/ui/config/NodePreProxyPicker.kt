package com.android.xrayfa.shared.ui.config

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.android.xrayfa.config.NodePreProxyPolicy
import com.android.xrayfa.model.Node
import com.android.xrayfa.shared.resources.Res
import com.android.xrayfa.shared.resources.node_pre_hint
import com.android.xrayfa.shared.resources.node_pre_inherit
import com.android.xrayfa.shared.resources.node_pre_unavailable
import com.android.xrayfa.shared.resources.pre_node
import com.android.xrayfa.shared.ui.widgets.SharedOptionPickerField
import org.jetbrains.compose.resources.stringResource

internal data class PreProxyPickerModel(
    val valueLabel: String,
    val options: List<Pair<String, Int?>>,
)

internal fun preProxyPickerModel(
    ownerId: Int,
    selectedNodeId: Int?,
    nodes: List<Node>,
    hasSubscriptionPreNode: Boolean,
    noneLabel: String,
    inheritLabel: String,
    unavailableLabel: String,
): PreProxyPickerModel {
    val defaultLabel = if (hasSubscriptionPreNode) inheritLabel else noneLabel
    val valueLabel = when (selectedNodeId) {
        null -> defaultLabel
        NodePreProxyPolicy.DISABLED -> noneLabel
        else -> nodes.find { it.id == selectedNodeId }?.displayName() ?: unavailableLabel
    }
    val options = buildList<Pair<String, Int?>> {
        add(defaultLabel to null)
        if (hasSubscriptionPreNode) add(noneLabel to NodePreProxyPolicy.DISABLED)
        nodes.filter { NodePreProxyPolicy.isEligible(it, ownerId) }.forEach { node ->
            add(node.displayName() to node.id)
        }
    }
    return PreProxyPickerModel(valueLabel = valueLabel, options = options)
}

@Composable
internal fun NodePreProxyPicker(
    ownerId: Int,
    selectedNodeId: Int?,
    nodes: List<Node>,
    hasSubscriptionPreNode: Boolean,
    noneLabel: String,
    onSelected: (Int?) -> Unit,
) {
    val model = preProxyPickerModel(
        ownerId = ownerId,
        selectedNodeId = selectedNodeId,
        nodes = nodes,
        hasSubscriptionPreNode = hasSubscriptionPreNode,
        noneLabel = noneLabel,
        inheritLabel = stringResource(Res.string.node_pre_inherit),
        unavailableLabel = stringResource(Res.string.node_pre_unavailable),
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SharedOptionPickerField(
            valueLabel = model.valueLabel,
            label = stringResource(Res.string.pre_node),
            options = model.options,
            onSelected = onSelected,
            modifier = Modifier.testTag("node-pre-picker"),
        )
        Text(stringResource(Res.string.node_pre_hint), style = MaterialTheme.typography.bodySmall)
    }
}

private fun Node.displayName(): String = remark?.takeIf(String::isNotBlank) ?: address
