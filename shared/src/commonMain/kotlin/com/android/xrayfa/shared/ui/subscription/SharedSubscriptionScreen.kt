package com.android.xrayfa.shared.ui.subscription

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Title
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.android.xrayfa.shared.ui.nav.ProvideFloatingNavBackdrop
import com.android.xrayfa.shared.ui.nav.FloatingNavBackdropSource
import com.android.xrayfa.shared.ui.theme.danger
import com.android.xrayfa.shared.ui.widgets.SharedDialog
import com.android.xrayfa.shared.ui.widgets.SharedDialogAction
import com.android.xrayfa.shared.ui.widgets.SharedDialogActionTone
import com.android.xrayfa.shared.ui.widgets.SharedGlassFloatingActionButton
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.xrayfa.model.Node
import com.android.xrayfa.model.isJsonConfig
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.shared.navigation.SubscriptionComponent
import com.android.xrayfa.shared.navigation.SubscriptionScanError
import com.android.xrayfa.shared.ui.chrome.SharedListScaffold
import com.android.xrayfa.shared.ui.qr.AsyncShareQrDialog
import com.android.xrayfa.shared.ui.widgets.SharedModalBottomSheet
import com.android.xrayfa.shared.ui.widgets.SharedOptionPickerField
import com.android.xrayfa.shared.platform.ClipboardWriter
import com.android.xrayfa.shared.platform.currentEpochSeconds
import com.android.xrayfa.shared.resources.Res
import com.android.xrayfa.shared.resources.*
import com.android.xrayfa.shared.subscription.SubscriptionErrorKind
import com.android.xrayfa.shared.subscription.SubscriptionShareCodec
import com.android.xrayfa.shared.subscription.SubscriptionShareParseResult
import com.android.xrayfa.shared.subscription.formatEpochDate
import com.android.xrayfa.shared.subscription.formatTrafficBytes
import com.android.xrayfa.shared.subscription.isSafeHttpUrl
import com.android.xrayfa.shared.subscription.sanitizeNoticeLabel
import com.android.xrayfa.shared.subscription.validateSubscriptionUrl
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform

@Composable
internal fun subscriptionErrorReasonText(
    kind: SubscriptionErrorKind,
    httpStatus: Int?,
): String = when (kind) {
    SubscriptionErrorKind.HTTP -> httpStatus?.let { "HTTP $it" } ?: stringResource(Res.string.subscription_error_network)
    SubscriptionErrorKind.TIMEOUT -> stringResource(Res.string.subscription_error_timeout)
    SubscriptionErrorKind.DNS -> stringResource(Res.string.subscription_error_dns)
    SubscriptionErrorKind.TLS -> stringResource(Res.string.subscription_error_tls)
    SubscriptionErrorKind.NETWORK -> stringResource(Res.string.subscription_error_network)
    SubscriptionErrorKind.PARSE -> stringResource(Res.string.subscription_error_parse)
    SubscriptionErrorKind.SAVE -> stringResource(Res.string.subscription_error_save)
    SubscriptionErrorKind.DUPLICATE -> stringResource(Res.string.subscription_error_duplicate)
    SubscriptionErrorKind.UNKNOWN -> stringResource(Res.string.subscription_error_unknown)
}

@Composable
fun SharedSubscriptionScreen(
    component: SubscriptionComponent,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    labels: SubscriptionUiLabels = SubscriptionUiLabels(),
    onScanQr: (() -> Unit)? = null,
) {
    val state by component.state.subscribeAsState()
    val sheetErrorMessage = state.sheetErrorKind?.let { errorKind ->
        "${labels.subscribeFailed}: ${subscriptionErrorReasonText(errorKind, null)}"
    }
    val clipboardWriter = remember { KoinPlatform.getKoin().get<ClipboardWriter>() }
    val uriHandler = LocalUriHandler.current
    var copiedMessage by remember { mutableStateOf<String?>(null) }
    var announcementDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var shareSubscriptionId by remember { mutableStateOf<Int?>(null) }
    val shareSubscription = remember(shareSubscriptionId, state.subscriptions) {
        shareSubscriptionId?.let { id -> state.subscriptions.firstOrNull { it.id == id } }
    }
    LaunchedEffect(shareSubscriptionId, shareSubscription) {
        if (shareSubscriptionId != null && shareSubscription == null) {
            shareSubscriptionId = null
        }
    }

    ProvideFloatingNavBackdrop {
        SharedListScaffold(
            scrolledChromeShadowElevation = 4.dp,
            title = labels.title,
            modifier = modifier,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.cancel),
                    )
                }
            },
            actions = {
                if (onScanQr != null) {
                    IconButton(onClick = onScanQr) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = labels.scanQr)
                    }
                }
            },
            floatingActionButton = {
                SharedGlassFloatingActionButton(
                    onClick = component::openAddSheet,
                    icon = Icons.Default.Add,
                    nativeSystemImage = "plus",
                    contentDescription = labels.addSubscription,
                )
            },
        ) { innerPadding ->
            FloatingNavBackdropSource(Modifier.fillMaxSize()) {
                Box(
                    modifier =
                        Modifier
                            .padding(innerPadding)
                            .fillMaxSize(),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (state.subscriptions.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    SubscriptionIcon(
                                        contentDescription = null,
                                        modifier = Modifier.size(64.dp),
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = labels.noSubscriptions,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.outline,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(items = state.subscriptions, key = { it.id }) { item ->
                                    val isRefreshing = item.id in state.refreshingIds
                                    val syncError = state.errorsById[item.id]
                                    val cardErrorMessage = syncError?.let { err ->
                                        "${labels.subscribeFailed}: ${subscriptionErrorReasonText(err.kind, err.httpStatus)}"
                                    }
                                    SharedSubscriptionCard(
                                        subscription = item,
                                        isRefreshing = isRefreshing,
                                        errorMessage = cardErrorMessage,
                                        labels = labels,
                                        onRefresh = { component.refreshSubscription(item) },
                                        onEdit = { component.openEditSheet(item.id) },
                                        onDelete = { component.showDeleteDialog(item) },
                                        onShareUrl = {
                                            shareSubscriptionId = item.id
                                        },
                                        onOpenUrl = { targetUrl ->
                                            if (isSafeHttpUrl(targetUrl)) {
                                                runCatching { uriHandler.openUri(targetUrl.trim()) }
                                            }
                                        },
                                        onShowAnnouncement = { title, content ->
                                            announcementDialog = title to content
                                        },
                                    )
                                }
                            }
                        }
                    }

                    copiedMessage?.let { message ->
                        LaunchedEffect(message) {
                            kotlinx.coroutines.delay(2000)
                            copiedMessage = null
                        }
                        Surface(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.inverseSurface,
                        ) {
                            Text(
                                text = message,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    state.sheetSubscription?.let { sheetSubscription ->
        val existingMarks = remember(state.subscriptions, sheetSubscription.id) {
            state.subscriptions
                .asSequence()
                .filter { it.id != sheetSubscription.id }
                .map { it.mark.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        }
        SharedSubscriptionEditSheet(
            subscription = sheetSubscription,
            openedFromScan = state.sheetOpenedFromScan,
            errorMessage = sheetErrorMessage,
            saving = state.savingSheet,
            nodes = state.allNodes,
            labels = labels,
            existingMarks = existingMarks,
            onDismiss = component::closeSheet,
            onConfirm = { updated ->
                component.addOrUpdateSubscription(updated)
            },
        )
    }

    shareSubscription?.let { subscription ->
        val shareLink = remember(subscription.url, subscription.mark) {
            SubscriptionShareCodec.format(subscription.url, subscription.mark)
        }
        val dialogTitle = remember(subscription.mark, subscription.url) {
            subscription.mark.trim()
                .ifEmpty { sanitizeNoticeLabel(subscription) }
                .ifBlank { null }
        }
        AsyncShareQrDialog(
            contents = shareLink,
            title = dialogTitle,
            showStorageHint = false,
            copyLabel = labels.clipboardExport,
            onCopy = {
                clipboardWriter.writeText(shareLink, sensitive = true)
                shareSubscriptionId = null
                copiedMessage = labels.subscriptionUrlCopied
            },
            onDismiss = { shareSubscriptionId = null },
        )
    }

    state.scanError?.let { scanError ->
        val message = when (scanError) {
            SubscriptionScanError.MismatchedNodeLink -> labels.scanErrorMismatchedNodeLink
            SubscriptionScanError.InvalidLink -> labels.scanErrorInvalidLink
        }
        SharedDialog(
            onDismissRequest = component::dismissScanError,
            confirmAction = SharedDialogAction(
                label = labels.close,
                onClick = component::dismissScanError,
            ),
        ) {
            Text(message)
        }
    }

    announcementDialog?.let { (dialogTitle, dialogBody) ->
        SharedDialog(
            onDismissRequest = { announcementDialog = null },
            title = dialogTitle,
            confirmAction = SharedDialogAction(
                label = labels.close,
                onClick = { announcementDialog = null },
            ),
        ) {
            Text(
                text = dialogBody,
                modifier = Modifier.verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }

    state.deleteTarget?.let {
        SharedDialog(
            onDismissRequest = component::dismissDeleteDialog,
            title = labels.delete,
            confirmAction = SharedDialogAction(
                label = labels.delete,
                onClick = component::confirmDelete,
                tone = SharedDialogActionTone.DangerFilled,
            ),
            dismissAction = SharedDialogAction(
                label = labels.cancel,
                onClick = component::dismissDeleteDialog,
                tone = SharedDialogActionTone.Neutral,
            ),
        ) {
            Text(it.mark.ifEmpty { it.url })
        }
    }
}

@Composable
private fun SharedSubscriptionCard(
    subscription: Subscription,
    isRefreshing: Boolean,
    errorMessage: String?,
    labels: SubscriptionUiLabels,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onShareUrl: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onShowAnnouncement: (title: String, body: String) -> Unit,
) {
    val hasError = !isRefreshing && errorMessage != null
    OutlinedCard(
        onClick = { if (!isRefreshing) onRefresh() },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors =
            CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        border =
            CardDefaults.outlinedCardBorder(enabled = true).copy(
                brush = SolidColor(
                    if (hasError) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    },
                ),
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ListItem(
                headlineContent = {
                    Text(
                        text = subscription.mark.ifEmpty { subscription.url },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                supportingContent = {
                    Text(
                        text = if (isRefreshing) labels.updating else subscription.url,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isRefreshing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                },
                leadingContent = {
                    Surface(
                        color = if (hasError) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        },
                        shape = CircleShape,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                isRefreshing -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                hasError -> {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Outlined.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                },
                trailingContent = {
                    Row {
                        IconButton(onClick = onShareUrl) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = labels.shareSubscriptionUrl,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Outlined.Edit, contentDescription = labels.edit, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = labels.delete,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.danger.content,
                            )
                        }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )

            if (hasError) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = labels.tapToRetry,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val safeWebPageUrl = subscription.webPageUrl?.takeIf(::isSafeHttpUrl)
            val safeSupportUrl = subscription.supportUrl?.takeIf(::isSafeHttpUrl)
            val showMetadata = subscription.hasUserInfo ||
                !subscription.announce.isNullOrBlank() ||
                safeWebPageUrl != null ||
                safeSupportUrl != null

            if (showMetadata) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    thickness = 0.6.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                SubscriptionMetadataSection(
                    subscription = subscription,
                    safeWebPageUrl = safeWebPageUrl,
                    safeSupportUrl = safeSupportUrl,
                    labels = labels,
                    onOpenUrl = onOpenUrl,
                    onShowAnnouncement = onShowAnnouncement,
                )
            }
        }
    }
}

@Composable
private fun SubscriptionMetadataSection(
    subscription: Subscription,
    safeWebPageUrl: String?,
    safeSupportUrl: String?,
    labels: SubscriptionUiLabels,
    onOpenUrl: (String) -> Unit,
    onShowAnnouncement: (title: String, body: String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (subscription.hasUserInfo) {
            val total = subscription.totalBytes ?: 0L
            val used = subscription.usedBytes
            val expire = subscription.expireEpochSeconds
            val now = remember(subscription) { currentEpochSeconds() }
            val isExpired = expire != null && expire > 0L && expire < now
            val progress = if (total > 0L) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null

            val trafficText = if (total > 0L) {
                "${formatTrafficBytes(used)} / ${formatTrafficBytes(total)}"
            } else {
                "${labels.usedPrefix} ${formatTrafficBytes(used)} · ${labels.trafficUnlimited}"
            }
            val expiryText = when {
                expire == null || expire <= 0L -> labels.noExpiry
                isExpired -> "${labels.expired} (${formatEpochDate(expire)})"
                else -> "${labels.expirePrefix} ${formatEpochDate(expire)}"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = trafficText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = expiryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            if (progress != null) {
                val barColor = when {
                    isExpired || progress >= 0.95f -> MaterialTheme.colorScheme.error
                    progress >= 0.80f -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = barColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        }

        val announce = subscription.announce
        if (!announce.isNullOrBlank()) {
            Surface(
                onClick = {
                    onShowAnnouncement(
                        subscription.mark.ifEmpty { labels.announcement },
                        announce,
                    )
                },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Campaign,
                        contentDescription = labels.announcement,
                        modifier = Modifier.padding(top = 1.dp).size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = announce,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (safeWebPageUrl != null || safeSupportUrl != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (safeWebPageUrl != null) {
                    SubscriptionLinkChip(
                        icon = Icons.Outlined.Language,
                        label = labels.website,
                        onClick = { onOpenUrl(safeWebPageUrl) },
                    )
                }
                if (safeSupportUrl != null) {
                    SubscriptionLinkChip(
                        icon = Icons.Outlined.SupportAgent,
                        label = labels.support,
                        onClick = { onOpenUrl(safeSupportUrl) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SubscriptionLinkChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(15.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun SharedSubscriptionEditSheet(
    subscription: Subscription,
    openedFromScan: Boolean,
    errorMessage: String?,
    saving: Boolean,
    nodes: List<Node>,
    labels: SubscriptionUiLabels,
    existingMarks: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Subscription) -> Unit,
) {
    var nickName by remember(subscription) { mutableStateOf(subscription.mark) }
    var url by remember(subscription) { mutableStateOf(subscription.url) }
    var preNodeId by remember(subscription) { mutableStateOf(subscription.preNodeId) }
    var nextNodeId by remember(subscription) { mutableStateOf(subscription.nextNodeId) }
    var nameTouched by remember(subscription, openedFromScan) { mutableStateOf(openedFromScan) }
    var urlTouched by remember(subscription) { mutableStateOf(false) }
    val nameFocusRequester = remember { FocusRequester() }
    val resolvedMark = nickName.trim()
    val nameMissing = resolvedMark.isBlank()
    val duplicateName = resolvedMark.isNotBlank() && resolvedMark in existingMarks
    val normalizedUrl = SubscriptionShareCodec.stripFragment(url)
    val validUrl = validateSubscriptionUrl(normalizedUrl)
    val canConfirm = !saving && !nameMissing && !duplicateName && validUrl

    SharedModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        title = if (subscription.id <= 0) labels.addSubscription else labels.editSubscription,
        footer = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(labels.cancel) }
            Button(
                onClick = {
                    if (canConfirm) {
                        onConfirm(
                            subscription.copy(
                                mark = resolvedMark,
                                url = normalizedUrl,
                                preNodeId = preNodeId,
                                nextNodeId = nextNodeId,
                            ),
                        )
                    }
                },
                enabled = canConfirm,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) { Text(labels.confirm) }
        },
    ) {
        LaunchedEffect(subscription, openedFromScan) {
            if (openedFromScan && subscription.mark.isBlank()) {
                withFrameNanos { }
                runCatching { nameFocusRequester.requestFocus() }
            }
        }
        errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(
            value = nickName,
            onValueChange = { nickName = it; nameTouched = true },
            label = { Text(labels.nickName) },
            leadingIcon = { Icon(Icons.Outlined.Title, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().focusRequester(nameFocusRequester),
            isError = duplicateName || (nameTouched && nameMissing),
            supportingText = when {
                duplicateName -> {
                    { Text(labels.duplicateMarkError) }
                }
                nameTouched && nameMissing -> {
                    { Text(labels.cannotBeEmpty) }
                }
                else -> null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            shape = RoundedCornerShape(16.dp),
        )
        OutlinedTextField(
            value = url,
            onValueChange = { input ->
                urlTouched = true
                val prefix = url.commonPrefixWith(input).length
                val suffix = url.drop(prefix).commonSuffixWith(input.drop(prefix)).length
                val insertedLen = input.length - prefix - suffix
                if (insertedLen > 1 && '#' in input) {
                    val parsed = SubscriptionShareCodec.parse(input) as? SubscriptionShareParseResult.Parsed
                    if (parsed != null) {
                        url = parsed.url
                        if (nickName.isBlank() && parsed.mark.isNotEmpty()) {
                            nickName = parsed.mark
                        }
                        return@OutlinedTextField
                    }
                }
                url = input
            },
            label = { Text(labels.subscriptionUrl) },
            placeholder = { Text("https://") },
            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            isError = urlTouched && !validUrl,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            shape = RoundedCornerShape(16.dp),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        SharedSubscriptionNodeSelector(
            label = labels.preNode,
            selectedNodeId = preNodeId,
            nodes = nodes.filterNot { it.isJsonConfig },
            noneLabel = labels.none,
            onNodeSelected = { preNodeId = it },
        )
        SharedSubscriptionNodeSelector(
            label = labels.nextNode,
            selectedNodeId = nextNodeId,
            nodes = nodes.filterNot { it.isJsonConfig },
            noneLabel = labels.none,
            onNodeSelected = { nextNodeId = it },
        )
    }
}

@Composable
private fun SharedSubscriptionNodeSelector(
    label: String,
    selectedNodeId: Int,
    nodes: List<Node>,
    noneLabel: String,
    onNodeSelected: (Int) -> Unit,
) {
    val selectedNode = nodes.find { it.id == selectedNodeId }
    val options =
        buildList {
            add(noneLabel to -1)
            nodes.forEach { node ->
                add((node.remark ?: node.address) to node.id)
            }
        }
    SharedOptionPickerField(
        valueLabel = selectedNode?.remark ?: selectedNode?.address ?: noneLabel,
        label = label,
        options = options,
        onSelected = onNodeSelected,
    )
}
