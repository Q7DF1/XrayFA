package com.android.xrayfa.shared.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import com.android.xrayfa.shared.ui.widgets.SharedDialog
import com.android.xrayfa.shared.ui.widgets.SharedDialogAction
import com.android.xrayfa.shared.ui.widgets.SharedDialogActionTone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun SharedSettingsEditDialog(
    initialText: String,
    title: String,
    confirmText: String,
    dismissText: String,
    isNumeric: Boolean = false,
    placeholder: String? = null,
    validator: (String) -> String? = { null },
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var textValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(initialText.length),
            ),
        )
    }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(120)
        focusRequester.requestFocus()
    }

    SharedDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmAction = SharedDialogAction(
            label = confirmText,
            onClick = {
                val currentText = textValue.text
                val validation = validator(currentText)
                if (validation == null) {
                    onConfirm(currentText)
                } else {
                    error = validation
                }
            },
        ),
        dismissAction = SharedDialogAction(
            label = dismissText,
            onClick = onDismiss,
            tone = SharedDialogActionTone.Neutral,
        ),
    ) {
        TextField(
            value = textValue,
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
            onValueChange = { newValue ->
                if (isNumeric) {
                    if (newValue.text.all { it.isDigit() }) {
                        textValue = newValue
                    }
                } else {
                    textValue = newValue
                }
                error = validator(newValue.text)
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            placeholder = placeholder?.let { hint ->
                { Text(text = hint) }
            },
            isError = error != null,
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    keyboardType =
                        if (isNumeric) {
                            KeyboardType.Number
                        } else {
                            KeyboardType.Text
                        },
                ),
        )
        if (error != null) {
            Text(
                text = error ?: "",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
