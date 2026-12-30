package com.android.xrayfa.shared.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.android.xrayfa.common.config.DnsDefaults
import com.android.xrayfa.common.config.DnsPreset
import com.android.xrayfa.shared.navigation.SettingsComponent
import com.android.xrayfa.shared.ui.chrome.SharedListScaffold
import com.android.xrayfa.shared.ui.icons.Icons
import com.android.xrayfa.shared.ui.widgets.SharedModalBottomSheet
import com.arkivanov.decompose.extensions.compose.subscribeAsState

private enum class DnsEditField {
    PROXY_DOH,
    PROXY_UDP,
    DIRECT_DOH,
    DIRECT_UDP,
}

@Composable
fun SharedDnsSettingsScreen(
    component: SettingsComponent,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    labels: SettingsUiLabels = SettingsUiLabels(),
) {
    val state by component.state.subscribeAsState()
    var editField by remember { mutableStateOf<DnsEditField?>(null) }
    var editInitialValue by remember { mutableStateOf("") }

    fun openEdit(field: DnsEditField, value: String) {
        editField = field
        editInitialValue = value
    }

    SharedListScaffold(
        scrolledChromeShadowElevation = 4.dp,
        title = labels.dnsSettingsTitle,
        modifier = modifier.fillMaxSize(),
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = labels.cancelLabel,
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
        ) {
            SharedSettingsGroup(groupName = labels.proxyDnsSectionTitle) {
                SharedSettingsSwitchRow(
                    title = labels.enableDohTitle,
                    description = labels.enableDohDescription,
                    checked = state.dnsOverHttpsEnabled,
                    onCheckedChange = component::onSetDnsOverHttpsEnabled,
                    icon = Icons.Outlined.Dns,
                )
                if (state.dnsOverHttpsEnabled) {
                    SharedSettingsFieldRow(
                        title = labels.dohServersTitle,
                        content = state.dnsOverHttpsServers,
                        description = labels.dohServersDescription,
                        icon = Icons.Outlined.Dns,
                        onClick = { openEdit(DnsEditField.PROXY_DOH, state.dnsOverHttpsServers) },
                    )
                } else {
                    SharedSettingsFieldRow(
                        title = labels.udpDnsServersTitle,
                        content = state.udpDnsServers,
                        description = labels.udpDnsServersDescription,
                        icon = Icons.Outlined.Dns,
                        onClick = { openEdit(DnsEditField.PROXY_UDP, state.udpDnsServers) },
                    )
                }
            }

            SharedSettingsGroup(groupName = labels.directDnsSectionTitle) {
                SharedSettingsSwitchRow(
                    title = labels.enableDohTitle,
                    description = labels.enableDohDescription,
                    checked = state.directDnsOverHttpsEnabled,
                    onCheckedChange = component::onSetDirectDnsOverHttpsEnabled,
                    icon = Icons.Outlined.Dns,
                )
                if (state.directDnsOverHttpsEnabled) {
                    SharedSettingsFieldRow(
                        title = labels.directDohServersTitle,
                        content = state.directDohServers.ifBlank { labels.directDnsNotSet },
                        description = labels.directDohServersDescription,
                        icon = Icons.Outlined.Dns,
                        onClick = { openEdit(DnsEditField.DIRECT_DOH, state.directDohServers) },
                    )
                } else {
                    SharedSettingsFieldRow(
                        title = labels.directUdpDnsServersTitle,
                        content = state.directUdpDnsServers.ifBlank { labels.directDnsNotSet },
                        description = labels.directUdpDnsServersDescription,
                        icon = Icons.Outlined.Dns,
                        onClick = { openEdit(DnsEditField.DIRECT_UDP, state.directUdpDnsServers) },
                    )
                }
            }

            Text(
                text = labels.directDnsFooterHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }
    }

    editField?.let { field ->
        val title =
            when (field) {
                DnsEditField.PROXY_DOH -> labels.dohServersTitle
                DnsEditField.PROXY_UDP -> labels.udpDnsServersTitle
                DnsEditField.DIRECT_DOH -> labels.directDohServersTitle
                DnsEditField.DIRECT_UDP -> labels.directUdpDnsServersTitle
            }
        val description =
            when (field) {
                DnsEditField.PROXY_DOH -> labels.dohServersDescription
                DnsEditField.PROXY_UDP -> labels.udpDnsServersDescription
                DnsEditField.DIRECT_DOH -> labels.directDohServersDescription
                DnsEditField.DIRECT_UDP -> labels.directUdpDnsServersDescription
            }
        val validator: (String) -> String? =
            when (field) {
                DnsEditField.PROXY_DOH -> { input -> SettingsValidators.validateDohServerList(input, labels) }
                DnsEditField.PROXY_UDP -> { input -> SettingsValidators.validateUdpDnsServerList(input, labels) }
                DnsEditField.DIRECT_DOH -> { input -> SettingsValidators.validateDirectDohServerList(input, labels) }
                DnsEditField.DIRECT_UDP -> { input -> SettingsValidators.validateDirectUdpDnsServerList(input, labels) }
            }
        val presets =
            when (field) {
                DnsEditField.PROXY_DOH -> DnsDefaults.proxyDohPresets
                DnsEditField.PROXY_UDP -> DnsDefaults.proxyUdpPresets
                DnsEditField.DIRECT_DOH -> DnsDefaults.directDohPresets
                DnsEditField.DIRECT_UDP -> DnsDefaults.directUdpPresets
            }
        val isDirect = field == DnsEditField.DIRECT_DOH || field == DnsEditField.DIRECT_UDP

        SharedDnsEditorBottomSheet(
            title = title,
            description = description,
            initialText = DnsDefaults.splitServerList(editInitialValue).joinToString("\n"),
            placeholder = if (isDirect) labels.directDnsPlaceholder else labels.dnsSeparatorHint,
            separatorHint = labels.dnsSeparatorHint,
            presets = presets,
            presetsTitle = labels.dnsPresetsLabel,
            clearLabel = if (isDirect) labels.clearLabel else null,
            confirmLabel = labels.saveLabel,
            validator = validator,
            onDismiss = { editField = null },
            onConfirm = { value ->
                val normalized = DnsDefaults.splitServerList(value).joinToString(",")
                when (field) {
                    DnsEditField.PROXY_DOH -> component.onSetDnsOverHttpsServers(normalized)
                    DnsEditField.PROXY_UDP -> component.onSetUdpDnsServers(normalized)
                    DnsEditField.DIRECT_DOH -> component.onSetDirectDohServers(normalized)
                    DnsEditField.DIRECT_UDP -> component.onSetDirectUdpDnsServers(normalized)
                }
                editField = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SharedDnsEditorBottomSheet(
    title: String,
    description: String,
    initialText: String,
    placeholder: String,
    separatorHint: String,
    presets: List<DnsPreset>,
    presetsTitle: String,
    clearLabel: String?,
    confirmLabel: String,
    validator: (String) -> String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var textValue by remember(initialText) {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(initialText.length),
            ),
        )
    }
    var error by remember(initialText) { mutableStateOf<String?>(null) }

    SharedModalBottomSheet(
        onDismissRequest = onDismiss,
        title = title,
        footer = {
            if (clearLabel != null && textValue.text.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        textValue = TextFieldValue("")
                        error = validator("")
                    },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(clearLabel)
                }
            }
            Button(
                onClick = {
                    val current = textValue.text
                    val validation = validator(current)
                    if (validation == null) {
                        onConfirm(current)
                    } else {
                        error = validation
                    }
                },
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(confirmLabel)
            }
        },
    ) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (presets.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = presetsTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    presets.forEach { preset ->
                        val selected = DnsDefaults.isPresetSelectedInCommaList(textValue.text, preset.value)
                        Surface(
                            onClick = {
                                val next = DnsDefaults.togglePresetInCommaList(
                                    current = textValue.text,
                                    presetValue = preset.value,
                                    separator = "\n",
                                )
                                textValue = TextFieldValue(
                                    text = next,
                                    selection = TextRange(next.length),
                                )
                                error = validator(next)
                            },
                            shape = RoundedCornerShape(50),
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(
                                    start = if (selected) 10.dp else 14.dp,
                                    end = 14.dp,
                                    top = 8.dp,
                                    bottom = 8.dp,
                                ),
                            ) {
                                AnimatedVisibility(visible = selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = textValue,
            onValueChange = { newValue ->
                textValue = newValue
                error = validator(newValue.text)
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder) },
            isError = error != null,
            supportingText = {
                Text(error ?: separatorHint)
            },
            minLines = 3,
            maxLines = 5,
            shape = MaterialTheme.shapes.medium,
        )
    }
}
