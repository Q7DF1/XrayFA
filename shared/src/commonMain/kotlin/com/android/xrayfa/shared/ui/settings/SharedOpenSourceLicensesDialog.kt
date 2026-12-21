package com.android.xrayfa.shared.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.xrayfa.shared.resources.Res

internal data class BundledLicenseDocument(
    val title: String,
    val resourcePath: String,
)

internal data class ThirdPartyLicenseNotice(
    val name: String,
    val license: String,
    val summary: String,
    val url: String? = null,
)

internal val BUNDLED_LICENSE_DOCUMENTS = listOf(
    BundledLicenseDocument("NOTICE", "files/licenses/NOTICE"),
    BundledLicenseDocument("Apache-2.0", "files/licenses/Apache-2.0.txt"),
    BundledLicenseDocument("LGPL-3.0", "files/licenses/LGPL-3.0-only.txt"),
    BundledLicenseDocument("GPL-3.0", "files/licenses/GPL-3.0-only.txt"),
    BundledLicenseDocument("MPL-2.0", "files/licenses/MPL-2.0.txt"),
)

internal val THIRD_PARTY_LICENSE_NOTICES = listOf(
    ThirdPartyLicenseNotice(
        name = "XrayFA",
        license = "Apache-2.0",
        summary = "Copyright 2025-2026 XrayFA Contributors.",
        url = "https://github.com/Q7DF1/XrayFA",
    ),
    ThirdPartyLicenseNotice(
        name = "AndroidLibXrayLite",
        license = "LGPL-3.0",
        summary =
            "Used to bind Xray-core for mobile platforms. Governed by GNU LGPL v3.0; " +
                "copies of both LGPL-3.0 and GPL-3.0 are bundled above. Source and build " +
                "instructions to rebuild and relink are available in the XrayFA repository.",
        url = "https://github.com/2dust/AndroidLibXrayLite",
    ),
    ThirdPartyLicenseNotice(
        name = "Xray-core",
        license = "MPL-2.0",
        summary = "Core proxy engine included via AndroidLibXrayLite.",
        url = "https://github.com/XTLS/Xray-core",
    ),
    ThirdPartyLicenseNotice(
        name = "hev-socks5-tunnel",
        license = "MIT / BSD-3-Clause",
        summary =
            "Copyright (c) 2022 hev (MIT). Includes hev-task-system & yaml (MIT) and " +
                "lwIP (Copyright (c) 2001, 2002 Swedish Institute of Computer Science, BSD-3-Clause).",
        url = "https://github.com/heiher/hev-socks5-tunnel",
    ),
    ThirdPartyLicenseNotice(
        name = "Routing & GeoIP Data",
        license = "GPL-3.0 / CC BY-SA 4.0",
        summary =
            "Bundled geoip.dat and geosite.dat are sourced from Loyalsoldier/v2ray-rules-dat " +
                "(GPL-3.0). Optional runtime GeoIP updates use v2fly/geoip (CC BY-SA 4.0). " +
                "This product includes or may download GeoLite2 data created by MaxMind, " +
                "available from https://www.maxmind.com.",
        url = "https://github.com/Loyalsoldier/v2ray-rules-dat",
    ),
    ThirdPartyLicenseNotice(
        name = "Go Mobile (ref.h)",
        license = "BSD-3-Clause",
        summary = "Copyright 2015 The Go Authors. All rights reserved.",
        url = "https://cs.opensource.google/go/x/mobile",
    ),
    ThirdPartyLicenseNotice(
        name = "Natural Earth (1:110m land)",
        license = "Public Domain",
        summary = "Simplified land polygons rendered in the Connect Map.",
        url = "https://www.naturalearthdata.com/",
    ),
    ThirdPartyLicenseNotice(
        name = "AndroidX, Compose, Kotlin & KMP Ecosystem",
        license = "Apache-2.0",
        summary =
            "Includes AndroidX, Jetpack Compose, Material Components, Kotlin, Compose " +
                "Multiplatform, kotlinx.coroutines, kotlinx.serialization, Ktor, Koin, " +
                "Decompose, Essenty, OkHttp, Gson, Guava, ZXing, kyant0/Backdrop, and kyant0/Shapes.",
    ),
    ThirdPartyLicenseNotice(
        name = "qrcode-kotlin",
        license = "MIT",
        summary = "QR code generation library for Apple targets.",
        url = "https://github.com/g0dkar/qrcode-kotlin",
    ),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SharedOpenSourceLicensesDialog(
    title: String,
    closeText: String,
    backText: String,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedDoc by remember { mutableStateOf<BundledLicenseDocument?>(null) }
    var docText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedDoc) {
        val doc = selectedDoc
        if (doc == null) {
            docText = null
        } else {
            docText =
                runCatching { Res.readBytes(doc.resourcePath).decodeToString() }
                    .getOrElse { "Unable to load ${doc.title}: ${it.message.orEmpty()}" }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(text = selectedDoc?.title ?: title) },
        text = {
            val activeDoc = selectedDoc
            if (activeDoc != null) {
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(scrollState),
                ) {
                    SelectionContainer {
                        Text(
                            text = docText ?: "...",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        BUNDLED_LICENSE_DOCUMENTS.forEach { doc ->
                            AssistChip(
                                onClick = { selectedDoc = doc },
                                label = { Text(doc.title) },
                            )
                        }
                    }
                    HorizontalDivider()
                    THIRD_PARTY_LICENSE_NOTICES.forEach { notice ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (notice.url != null) {
                                        Modifier.clickable { onOpenUrl(notice.url) }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${notice.name} · ${notice.license}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = notice.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                notice.url?.let { url ->
                                    Text(
                                        text = url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton =
            if (selectedDoc != null) {
                {
                    TextButton(onClick = { selectedDoc = null }) {
                        Text(backText)
                    }
                }
            } else {
                null
            },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(closeText)
            }
        },
    )
}
