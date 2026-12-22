package com.android.xrayfa.shared.ui.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.android.xrayfa.shared.ui.theme.AppRadius
import com.android.xrayfa.shared.ui.theme.danger

enum class SharedDialogActionTone {
    /** Default Material 3 text action in primary color. */
    Primary,
    /** High-emphasis filled primary action (e.g. form submission). */
    PrimaryFilled,
    /** Solid destructive red action backed by `ColorScheme.danger` container/onContainer. */
    DangerFilled,
    /** Lower-emphasis dismiss/cancel text action. */
    Neutral,
}

@Immutable
data class SharedDialogAction(
    val label: String,
    val onClick: () -> Unit,
    val tone: SharedDialogActionTone = SharedDialogActionTone.Primary,
    val enabled: Boolean = true,
    val modifier: Modifier = Modifier,
)

/**
 * Master centered dialog shell. All centered dialogs in XrayFA build on this container so corner
 * radius, surface color, elevation, outer margins, max width, and IME insets stay consistent
 * across Android and iOS without depending on Material 3 `AlertDialog` binary layout differences.
 */
@Composable
fun SharedDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 400.dp,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        Surface(
            modifier = modifier
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(min = 280.dp, max = maxWidth)
                .fillMaxWidth(),
            shape = AppRadius.shapeDialog,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
        }
    }
}

/**
 * Standard structured dialog built on the [SharedDialog] master container: optional icon, title,
 * body slot (auto-weighted so tall content cannot push actions off-screen), and semantic actions.
 */
@Composable
fun SharedDialog(
    onDismissRequest: () -> Unit,
    title: String? = null,
    icon: (@Composable () -> Unit)? = null,
    confirmAction: SharedDialogAction? = null,
    dismissAction: SharedDialogAction? = null,
    maxWidth: Dp = 400.dp,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    SharedDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        maxWidth = maxWidth,
        contentPadding = PaddingValues(24.dp),
        properties = properties,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.secondary,
                    content = icon,
                )
            }
        }
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (content != null) 16.dp else 0.dp),
            )
        }
        if (content != null) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant,
                LocalTextStyle provides MaterialTheme.typography.bodyMedium,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    content = content,
                )
            }
        }
        if (dismissAction != null || confirmAction != null) {
            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                dismissAction?.let { SharedDialogActionButton(it) }
                confirmAction?.let { SharedDialogActionButton(it) }
            }
        }
    }
}

/**
 * Single-choice option dialog built on the [SharedDialog] master container, shared by settings
 * pickers and node-editor dropdown fields.
 */
@Composable
fun <T> SharedSingleChoiceDialog(
    title: String,
    options: List<Pair<String, T>>,
    isSelected: (label: String, value: T) -> Boolean,
    onSelected: (T) -> Unit,
    onDismissRequest: () -> Unit,
) {
    SharedDialog(
        onDismissRequest = onDismissRequest,
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .selectableGroup(),
        ) {
            options.forEach { (optionLabel, optionValue) ->
                val selected = isSelected(optionLabel, optionValue)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = {
                                onSelected(optionValue)
                                onDismissRequest()
                            },
                        )
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = optionLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun SharedDialogActionButton(action: SharedDialogAction) {
    val colors = MaterialTheme.colorScheme
    when (action.tone) {
        SharedDialogActionTone.Primary -> TextButton(
            onClick = action.onClick,
            enabled = action.enabled,
            modifier = action.modifier,
        ) {
            Text(action.label)
        }
        SharedDialogActionTone.PrimaryFilled -> Button(
            onClick = action.onClick,
            enabled = action.enabled,
            modifier = action.modifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
        ) {
            Text(action.label)
        }
        SharedDialogActionTone.DangerFilled -> {
            val danger = colors.danger
            Button(
                onClick = action.onClick,
                enabled = action.enabled,
                modifier = action.modifier,
                colors = ButtonDefaults.buttonColors(
                    containerColor = danger.container,
                    contentColor = danger.onContainer,
                ),
            ) {
                Text(action.label)
            }
        }
        SharedDialogActionTone.Neutral -> TextButton(
            onClick = action.onClick,
            enabled = action.enabled,
            modifier = action.modifier,
            colors = ButtonDefaults.textButtonColors(
                contentColor = colors.onSurfaceVariant,
            ),
        ) {
            Text(action.label)
        }
    }
}
