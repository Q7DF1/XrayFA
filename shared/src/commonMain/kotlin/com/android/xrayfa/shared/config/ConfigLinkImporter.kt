package com.android.xrayfa.shared.config

import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.common.utils.ShareLinkCleaner
import com.android.xrayfa.dto.ParseLinkInput
import com.android.xrayfa.model.protocol.Protocol
import com.android.xrayfa.model.protocol.protocolsPrefix
import com.android.xrayfa.parser.ParserFactory
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.shared.navigation.ConfigFilterIds
import com.android.xrayfa.shared.platform.ClipboardReader
import com.android.xrayfa.shared.subscription.SubscriptionShareCodec
import com.android.xrayfa.shared.subscription.validateSubscriptionUrl
import kotlinx.coroutines.CancellationException

data class LinkImportBatchResult(
    val strippedAllowInsecureCount: Int = 0,
    val parseFailed: Boolean = false,
)

sealed interface SingleLinkImportResult {
    data class Imported(val strippedAllowInsecure: Boolean) : SingleLinkImportResult
    data object MismatchedSubscription : SingleLinkImportResult
    data object UnsupportedScheme : SingleLinkImportResult
    data object ParseFailed : SingleLinkImportResult
}

class ConfigLinkImporter(
    private val nodeRepository: NodeRepository,
    private val parserFactory: ParserFactory,
    private val clipboardReader: ClipboardReader,
    private val logger: Logger,
) {
    suspend fun importFromClipboard(): LinkImportBatchResult {
        val clipboardText = clipboardReader.readText()
        if (clipboardText.isBlank()) {
            return LinkImportBatchResult()
        }
        var strippedCount = 0
        val links = clipboardText
            .split(Regex("\\s+|,(?=[a-zA-Z][a-zA-Z0-9+.-]*://)"))
            .filter { it.isNotBlank() }
        for (link in links) {
            when (val result = importSingleLink(link)) {
                is SingleLinkImportResult.Imported -> {
                    if (result.strippedAllowInsecure) strippedCount++
                }
                SingleLinkImportResult.UnsupportedScheme,
                SingleLinkImportResult.MismatchedSubscription,
                -> Unit
                SingleLinkImportResult.ParseFailed -> {
                    return LinkImportBatchResult(
                        strippedAllowInsecureCount = strippedCount,
                        parseFailed = true,
                    )
                }
            }
        }
        return LinkImportBatchResult(strippedAllowInsecureCount = strippedCount)
    }

    suspend fun importSingleLink(link: String): SingleLinkImportResult {
        val trimmed = link.trimStart { it.isWhitespace() || it == '\uFEFF' }.trimEnd()
        if (trimmed.isEmpty()) {
            logger.i(TAG, "Link import skipped: reason=empty")
            return SingleLinkImportResult.UnsupportedScheme
        }
        val schemeSep = trimmed.indexOf("://")
        if (schemeSep <= 0) {
            logger.i(TAG, "Link import skipped: scheme=no_scheme, payloadBytes=${trimmed.encodeToByteArray().size}")
            return SingleLinkImportResult.UnsupportedScheme
        }
        val protocolPrefix = trimmed.substring(0, schemeSep).lowercase()
        if (protocolPrefix == "https") {
            return if (validateSubscriptionUrl(SubscriptionShareCodec.stripFragment(trimmed))) {
                logger.i(TAG, "Link import rejected: scheme=https, reason=mismatched_subscription")
                SingleLinkImportResult.MismatchedSubscription
            } else {
                logger.i(TAG, "Link import skipped: scheme=https, reason=invalid_url")
                SingleLinkImportResult.UnsupportedScheme
            }
        }
        if (protocolPrefix == Protocol.HTTP.protocolType && isHttpSubscriptionLikeUrl(trimmed)) {
            return if (validateSubscriptionUrl(SubscriptionShareCodec.stripFragment(trimmed))) {
                logger.i(TAG, "Link import rejected: scheme=http_subscription, reason=mismatched_subscription")
                SingleLinkImportResult.MismatchedSubscription
            } else {
                logger.i(TAG, "Link import failed: scheme=http, reason=invalid_url")
                SingleLinkImportResult.ParseFailed
            }
        }
        if (protocolPrefix !in protocolsPrefix) {
            logger.i(TAG, "Link import skipped: scheme=unknown_scheme, payloadBytes=${trimmed.encodeToByteArray().size}")
            return SingleLinkImportResult.UnsupportedScheme
        }

        val normalizedLink =
            if (!trimmed.startsWith("$protocolPrefix://")) {
                "$protocolPrefix://${trimmed.substring(schemeSep + 3)}"
            } else {
                trimmed
            }

        return try {
            val sanitized = ShareLinkCleaner.stripLegacyAllowInsecure(normalizedLink)
            val input =
                ParseLinkInput(
                    protocolPrefix = protocolPrefix,
                    content = sanitized.url,
                    subscriptionId = ConfigFilterIds.SUB_MANUAL,
                )
            val node = parserFactory.getParser(sanitized.url).preParse(input)
            nodeRepository.addNode(node)
            if (sanitized.strippedAllowInsecure) {
                logger.i(TAG, "Ignored deprecated allowInsecure parameter during $protocolPrefix link import")
            }
            SingleLinkImportResult.Imported(strippedAllowInsecure = sanitized.strippedAllowInsecure)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.e(TAG, "Link import failed: scheme=$protocolPrefix, errorType=${e::class.simpleName}")
            SingleLinkImportResult.ParseFailed
        }
    }

    private fun isHttpSubscriptionLikeUrl(url: String): Boolean {
        val withoutFragment = url.substringBefore('#')
        val schemeSep = withoutFragment.indexOf("://")
        if (schemeSep <= 0) return false
        val rest = withoutFragment.substring(schemeSep + 3)
        if ('?' in rest) return true
        val slashIndex = rest.indexOf('/')
        if (slashIndex >= 0) {
            val path = rest.substring(slashIndex)
            if (path.length > 1) return true
        }
        return false
    }

    private companion object {
        const val TAG = "ConfigLinkImporter"
    }
}
