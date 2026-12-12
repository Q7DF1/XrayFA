package com.android.xrayfa.shared.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Security
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.android.xrayfa.shared.navigation.SettingsComponent
import com.arkivanov.decompose.extensions.compose.subscribeAsState

@Composable
fun SharedSettingsSubscriptionSection(
    component: SettingsComponent,
    modifier: Modifier = Modifier,
    labels: SettingsUiLabels = SettingsUiLabels(),
) {
    val state by component.state.subscribeAsState()
    var showUserAgentDialog by remember { mutableStateOf(false) }

    SharedSettingsGroup(groupName = labels.subscriptionSectionTitle, modifier = modifier) {
        SharedSettingsSwitchRow(
            title = labels.sendHwidTitle,
            description = labels.sendHwidDescription,
            checked = state.sendHwid,
            onCheckedChange = component::onSetSendHwid,
            icon = Icons.Outlined.Security,
        )
        SharedSettingsFieldRow(
            title = labels.subscriptionUserAgentTitle,
            content = state.subscriptionUserAgent.ifBlank { labels.subscriptionUserAgentDefault },
            icon = Icons.Outlined.Badge,
            onClick = { showUserAgentDialog = true },
        )
    }

    if (showUserAgentDialog) {
        SharedSettingsEditDialog(
            initialText = state.subscriptionUserAgent,
            title = labels.subscriptionUserAgentTitle,
            confirmText = labels.saveLabel,
            dismissText = labels.cancelLabel,
            placeholder = labels.subscriptionUserAgentPlaceholder,
            onConfirm = { value ->
                component.onSetSubscriptionUserAgent(value)
                showUserAgentDialog = false
            },
            onDismiss = { showUserAgentDialog = false },
        )
    }
}
