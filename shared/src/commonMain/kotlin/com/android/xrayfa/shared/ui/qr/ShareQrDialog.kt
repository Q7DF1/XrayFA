package com.android.xrayfa.shared.ui.qr

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.xrayfa.shared.platform.qr.encodeQrImageBitmap
import com.android.xrayfa.shared.resources.Res
import com.android.xrayfa.shared.resources.qr_generate_unavailable
import com.android.xrayfa.shared.resources.xdrive_no_sharing
import com.android.xrayfa.shared.ui.widgets.SharedDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

sealed interface ShareQrState {
    data object Loading : ShareQrState
    data class Ready(val bitmap: ImageBitmap) : ShareQrState
    data object Unavailable : ShareQrState
}

@Composable
fun AsyncShareQrDialog(
    contents: String,
    showStorageHint: Boolean,
    copyLabel: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
    onEncodeError: ((payloadBytes: Int, reason: String) -> Unit)? = null,
) {
    if (contents.isBlank()) {
        LaunchedEffect(contents) { onDismiss() }
        return
    }
    val qrState by produceState<ShareQrState>(initialValue = ShareQrState.Loading, key1 = contents) {
        value = ShareQrState.Loading
        value = withContext(Dispatchers.Default) {
            try {
                val bitmap = encodeQrImageBitmap(contents)
                if (bitmap != null) {
                    ShareQrState.Ready(bitmap)
                } else {
                    onEncodeError?.invoke(contents.encodeToByteArray().size, "encode_null")
                    ShareQrState.Unavailable
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onEncodeError?.invoke(
                    contents.encodeToByteArray().size,
                    e::class.simpleName ?: "Exception",
                )
                ShareQrState.Unavailable
            }
        }
    }

    ShareQrDialog(
        qrState = qrState,
        title = title,
        showStorageHint = showStorageHint,
        copyLabel = copyLabel,
        onCopy = onCopy,
        onDismiss = onDismiss,
    )
}

@Composable
fun ShareQrDialog(
    qrState: ShareQrState,
    showStorageHint: Boolean,
    copyLabel: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
) {
    SharedDialog(
        onDismissRequest = onDismiss,
        maxWidth = 320.dp,
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val resolvedTitle = title?.trim()?.takeIf { it.isNotEmpty() }
            if (resolvedTitle != null) {
                Text(
                    text = resolvedTitle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            when (qrState) {
                ShareQrState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                    Spacer(Modifier.height(16.dp))
                }
                is ShareQrState.Ready -> {
                    ExpandableShareQrCode(qrState.bitmap)
                    Spacer(Modifier.height(16.dp))
                }
                ShareQrState.Unavailable -> {
                    Text(
                        text = stringResource(Res.string.qr_generate_unavailable),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 16.dp,
                                top = if (resolvedTitle == null) 20.dp else 8.dp,
                                end = 16.dp,
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
            if (showStorageHint) {
                Text(
                    text = stringResource(Res.string.xdrive_no_sharing),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
            }
            Button(
                onClick = onCopy,
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            ) {
                Text(copyLabel)
            }
        }
    }
}
