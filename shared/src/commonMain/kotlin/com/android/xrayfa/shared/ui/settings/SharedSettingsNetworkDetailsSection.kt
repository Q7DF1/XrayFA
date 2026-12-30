package com.android.xrayfa.shared.ui.settings

import com.android.xrayfa.shared.ui.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.android.xrayfa.common.core.geoLiteDownloadEnabled
import com.android.xrayfa.shared.navigation.SettingsComponent
import com.android.xrayfa.shared.ui.transitions.SettingsDetailTransitions
import com.android.xrayfa.shared.ui.transitions.settingsDetailSource
import com.arkivanov.decompose.extensions.compose.subscribeAsState

private enum class NetworkEditField {
    HTTP_PORT,
    SOCKS_PORT,
    SOCKS_USERNAME,
    SOCKS_PASSWORD,
    DELAY_TEST_URL,
}

@Composable
fun SharedSettingsNetworkDetailsSection(
    component: SettingsComponent,
    labels: SettingsUiLabels = SettingsUiLabels(),
    onDnsSettingsClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val state by component.state.subscribeAsState()
    val geoLite by component.geoLiteDownload.subscribeAsState()
    var editField by remember { mutableStateOf<NetworkEditField?>(null) }
    var editInitialValue by remember { mutableStateOf("") }

    fun openEdit(
        field: NetworkEditField,
        value: String,
    ) {
        editField = field
        editInitialValue = value
    }

    SharedSettingsFieldRow(
        title = labels.httpProxyPortTitle,
        content = state.httpPort.toString(),
        icon = Icons.Outlined.Numbers,
        enabled = state.lanHttpProxyEnable,
        onClick = { openEdit(NetworkEditField.HTTP_PORT, state.httpPort.toString()) },
        modifier = modifier,
    )
    SharedSettingsFieldRow(
        title = labels.socksPortTitle,
        content = state.socksPort.toString(),
        icon = Icons.Outlined.Numbers,
        onClick = { openEdit(NetworkEditField.SOCKS_PORT, state.socksPort.toString()) },
    )
    SharedSettingsFieldRow(
        title = labels.socksUsernameTitle,
        content = state.socksUserName,
        icon = Icons.Outlined.Person,
        onClick = { openEdit(NetworkEditField.SOCKS_USERNAME, state.socksUserName) },
    )
    SharedSettingsFieldRow(
        title = labels.socksPasswordTitle,
        content =
            if (state.socksPassword.isEmpty()) {
                ""
            } else {
                "••••••"
            },
        icon = Icons.Outlined.Password,
        onClick = { openEdit(NetworkEditField.SOCKS_PASSWORD, state.socksPassword) },
    )
    if (onDnsSettingsClick != null) {
        val proxyMode = if (state.dnsOverHttpsEnabled) labels.dnsSummaryDoh else labels.dnsSummaryUdp
        val directActive = if (state.directDnsOverHttpsEnabled) {
            state.directDohServers.isNotBlank()
        } else {
            state.directUdpDnsServers.isNotBlank()
        }
        val directMode = when {
            !directActive -> labels.dnsSummaryDirectOff
            state.directDnsOverHttpsEnabled -> labels.dnsSummaryDoh
            else -> labels.dnsSummaryUdp
        }
        val dnsSummary =
            "${labels.proxyDnsSectionTitle}: $proxyMode · ${labels.directDnsSectionTitle}: $directMode"
        SharedSettingsFieldRow(
            title = labels.dnsSettingsTitle,
            content = dnsSummary,
            icon = Icons.Outlined.Dns,
            trailingIcon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            onClick = onDnsSettingsClick,
            modifier = Modifier.settingsDetailSource(SettingsDetailTransitions.Dns),
        )
    }
    SharedSettingsSwitchRow(
        title = labels.enableIpv6Title,
        description = labels.enableIpv6Description,
        checked = state.ipV6Enable,
        onCheckedChange = component::onSetIpV6Enable,
        icon = Icons.Outlined.NetworkCheck,
    )
    SharedSettingsDownloadRow(
        title = labels.geoLiteTitle,
        description = labels.geoLiteDescription,
        installed = state.geoLiteInstall,
        downloading = geoLite.downloading,
        progress = geoLite.progress,
        downloadEnabled =
            geoLiteDownloadEnabled(
                geoLite.vpnConnected,
                geoLite.downloading,
                geoLite.downloadSupported,
            ),
        downloadDisabledHint =
            if (geoLite.downloadSupported) {
                labels.geoDownloadNeedServiceHint
            } else {
                labels.geoLiteDownloadUnavailableHint
            },
        onDownloadClick = component::onDownloadGeoLite,
        onCancelClick = component::onCancelGeoLiteDownload,
        cancelLabel = labels.cancelLabel,
        icon = Icons.Outlined.DataUsage,
    )
    SharedSettingsFieldRow(
        title = labels.delayTestUrlTitle,
        content = state.delayTestUrl,
        icon = Icons.Outlined.Speed,
        onClick = { openEdit(NetworkEditField.DELAY_TEST_URL, state.delayTestUrl) },
    )

    editField?.let { field ->
        val isNumeric = field == NetworkEditField.HTTP_PORT || field == NetworkEditField.SOCKS_PORT
        val validator: (String) -> String? =
            when (field) {
                NetworkEditField.HTTP_PORT,
                NetworkEditField.SOCKS_PORT,
                -> {
                    { input ->
                        SettingsValidators.validatePort(input, labels)
                    }
                }
                NetworkEditField.SOCKS_USERNAME -> {
                    { input ->
                        SettingsValidators.validateSocksCredential(input, labels, isPassword = false)
                    }
                }
                NetworkEditField.SOCKS_PASSWORD -> {
                    { input ->
                        SettingsValidators.validateSocksCredential(input, labels, isPassword = true)
                    }
                }
                NetworkEditField.DELAY_TEST_URL -> {
                    { input ->
                        SettingsValidators.validateNonEmpty(input, labels)
                    }
                }
            }

        SharedSettingsEditDialog(
            initialText = editInitialValue,
            title = labels.editDialogTitle,
            confirmText = labels.saveLabel,
            dismissText = labels.cancelLabel,
            isNumeric = isNumeric,
            validator = validator,
            onConfirm = { value ->
                when (field) {
                    NetworkEditField.HTTP_PORT ->
                        component.onSetHttpPort(value.toIntOrNull() ?: 10809)
                    NetworkEditField.SOCKS_PORT ->
                        component.onSetSocksPort(value.toIntOrNull() ?: 10808)
                    NetworkEditField.SOCKS_USERNAME -> component.onSetSocksUsername(value)
                    NetworkEditField.SOCKS_PASSWORD -> component.onSetSocksPassword(value)
                    NetworkEditField.DELAY_TEST_URL -> component.onSetDelayTestUrl(value)
                }
                editField = null
            },
            onDismiss = { editField = null },
        )
    }
}
