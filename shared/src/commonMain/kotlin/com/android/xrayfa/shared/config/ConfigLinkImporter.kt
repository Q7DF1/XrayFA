package com.android.xrayfa.shared.config

import com.android.xrayfa.common.utils.Logger
import com.android.xrayfa.common.utils.ShareLinkCleaner
import com.android.xrayfa.dto.ParseLinkInput
import com.android.xrayfa.model.protocol.protocolsPrefix
import com.android.xrayfa.parser.ParserFactory
import com.android.xrayfa.repository.NodeRepository
import com.android.xrayfa.shared.navigation.ConfigFilterIds
import com.android.xrayfa.shared.platform.ClipboardReader

data class LinkImportBatchResult(
    val strippedAllowInsecureCount: Int = 0,
    val error: Exception? = null,
)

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
            try {
                if (addLink(link)) strippedCount++
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                return LinkImportBatchResult(strippedAllowInsecureCount = strippedCount, error = e)
            }
        }
        return LinkImportBatchResult(strippedAllowInsecureCount = strippedCount)
    }

    suspend fun addLink(link: String): Boolean {
        val trimmed = link.trim()
        val protocolPrefix = trimmed.substringBefore("://").lowercase()
        if (!protocolsPrefix.contains(protocolPrefix)) {
            logger.i(TAG, "Unsupported protocol prefix: $protocolPrefix")
            return false
        }
        val sanitized = ShareLinkCleaner.stripLegacyAllowInsecure(trimmed)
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
        return sanitized.strippedAllowInsecure
    }

    private companion object {
        const val TAG = "ConfigLinkImporter"
    }
}
