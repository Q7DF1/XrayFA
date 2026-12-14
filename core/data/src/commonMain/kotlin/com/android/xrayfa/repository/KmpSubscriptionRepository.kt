package com.android.xrayfa.repository

import com.android.xrayfa.common.utils.ShareLinkCleaner
import com.android.xrayfa.database.dao.NodeDao
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.database.dao.SubscriptionDao
import com.android.xrayfa.dto.ParseLinkInput
import com.android.xrayfa.dto.ParsedNode
import com.android.xrayfa.dto.toDomain
import com.android.xrayfa.dto.toEntity
import com.android.xrayfa.model.Subscription
import com.android.xrayfa.model.SubscriptionMeta
import com.android.xrayfa.network.SubscriptionFetcher
import com.android.xrayfa.parser.ParserFactory
import com.android.xrayfa.parser.SubscriptionParser
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private const val XHWID = "x-hwid"
private const val USER_AGENT = "User-Agent"

/** KMP [SubscriptionRepository] for Android and iOS. */
class KmpSubscriptionRepository(
    private val subscriptionDao: SubscriptionDao,
    private val subscriptionFetcher: SubscriptionFetcher,
    private val nodeRepository: NodeRepository,
    private val subscriptionParser: SubscriptionParser,
    private val parserFactory: ParserFactory,
    private val settingsRepository: SettingsRepository,
    private val nodeDao: NodeDao,
) : SubscriptionRepository {

    override val allSubscriptions: Flow<List<Subscription>> =
        subscriptionDao.getALLSubscriptions().map { list -> list.map { it.toDomain() } }

    override suspend fun addSubscription(subscription: Subscription): Long {
        return subscriptionDao.addSubscription(subscription.toEntity())
    }

    override suspend fun deleteSubscription(subscription: Subscription) {
        nodeRepository.deleteLinkBySubscriptionId(subscription.id)
        subscriptionDao.deleteSubscription(subscription.toEntity())
    }

    override suspend fun updateSubscription(subscription: Subscription) {
        subscriptionDao.updateSubscription(subscription.toEntity())
    }

    override fun getSubscriptionById(id: Int): Flow<Subscription?> {
        return subscriptionDao.selectSubscriptionById(id).map { it?.toDomain() }
    }

    override suspend fun fetchAndSaveNodes(
        url: String,
        subscriptionId: Int,
        extraHeaders: Map<String, String>,
    ): SubscriptionMeta {
        val (subscriptionMeta, parsedResult) = fetchAndParseSubscription(
            url = url,
            subscriptionId = subscriptionId,
            extraHeaders = extraHeaders,
        )
        if (parsedResult == null) {
            subscriptionStep(SubscriptionFailure.Stage.SAVE) {
                persistSubscriptionMeta(subscriptionId, subscriptionMeta)
            }
            return subscriptionMeta
        }

        subscriptionStep(SubscriptionFailure.Stage.SAVE) {
            if (subscriptionId > 0) {
                nodeRepository.deleteLinkBySubscriptionId(0)
            }
            nodeDao.replaceSubscriptionNodes(subscriptionId, parsedResult.nodes.map { it.toEntity() })
            persistSubscriptionMeta(subscriptionId, subscriptionMeta)
        }
        return subscriptionMeta.copy(
            strippedAllowInsecureCount = parsedResult.strippedAllowInsecureCount,
        )
    }

    override suspend fun createSubscriptionWithNodes(
        subscription: Subscription,
        extraHeaders: Map<String, String>,
    ): Pair<Int, SubscriptionMeta> {
        val initialMark = subscription.mark.trim()
        if (initialMark.isNotEmpty() && hasDuplicateMark(subscriptionDao, initialMark)) {
            throw DuplicateSubscriptionMarkException()
        }
        val (subscriptionMeta, parsedResult) = fetchAndParseSubscription(
            url = subscription.url,
            subscriptionId = 0,
            extraHeaders = extraHeaders,
        )
        val resolvedMark = initialMark.ifEmpty { subscriptionMeta.profileTitle?.trim().orEmpty() }
        val newId = saveNewSubscriptionWithNodes(
            subscription = subscription,
            resolvedMark = resolvedMark,
            subscriptionMeta = subscriptionMeta,
            parsedResult = parsedResult,
            subscriptionDao = subscriptionDao,
            nodeDao = nodeDao,
            nodeRepository = nodeRepository,
        )
        return newId to subscriptionMeta.copy(
            strippedAllowInsecureCount = parsedResult?.strippedAllowInsecureCount ?: 0,
        )
    }

    private suspend fun fetchAndParseSubscription(
        url: String,
        subscriptionId: Int,
        extraHeaders: Map<String, String>,
    ): Pair<SubscriptionMeta, ParsedSubscriptionNodes?> {
        val currentSettings = settingsRepository.settingsFlow.first()
        val requestHeaders = buildMap {
            if (currentSettings.sendHwid) {
                put(XHWID, currentSettings.hwid)
            }
            val customUserAgent = currentSettings.subscriptionUserAgent.trim()
            if (customUserAgent.isNotEmpty() && customUserAgent.none { it == '\r' || it == '\n' }) {
                put(USER_AGENT, customUserAgent)
            }
            putAll(extraHeaders)
        }

        val fetchResult = subscriptionStep(SubscriptionFailure.Stage.FETCH) {
            subscriptionFetcher.fetch(url, requestHeaders)
        }
        val subscriptionMeta = fetchResult.meta
        val content = fetchResult.body
        if (content.isBlank()) {
            return subscriptionMeta to null
        }

        val parsedResult = withContext(Dispatchers.Default) {
            subscriptionStep(SubscriptionFailure.Stage.PARSE) {
                parseSubscriptionNodesWithSummary(
                    content = content,
                    subscriptionId = subscriptionId,
                    subscriptionParser = subscriptionParser,
                    parserFactory = parserFactory,
                )
            }
        }
        return subscriptionMeta to parsedResult
    }

    private suspend fun persistSubscriptionMeta(
        subscriptionId: Int,
        meta: SubscriptionMeta,
    ) {
        if (subscriptionId <= 0) return
        val existing = subscriptionDao.selectSubscriptionById(subscriptionId).first()?.toDomain() ?: return
        val updated = existing.withMeta(meta)
        if (updated != existing) {
            subscriptionDao.updateSubscription(updated.toEntity())
        }
    }
}

internal data class ParsedSubscriptionNodes(
    val nodes: List<ParsedNode>,
    val strippedAllowInsecureCount: Int = 0,
)

internal suspend fun parseSubscriptionNodes(
    content: String,
    subscriptionId: Int,
    subscriptionParser: SubscriptionParser,
    parserFactory: ParserFactory,
): List<ParsedNode> = parseSubscriptionNodesWithSummary(
    content = content,
    subscriptionId = subscriptionId,
    subscriptionParser = subscriptionParser,
    parserFactory = parserFactory,
).nodes

internal suspend fun parseSubscriptionNodesWithSummary(
    content: String,
    subscriptionId: Int,
    subscriptionParser: SubscriptionParser,
    parserFactory: ParserFactory,
): ParsedSubscriptionNodes {
    val urls = try {
        subscriptionParser.parseUrl(content)
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        throw SubscriptionParseFailure("decode_subscription", null, null, e)
    }
    var firstUnsupported: Pair<Int, String>? = null
    var strippedAllowInsecureCount = 0
    val parsedNodes = buildList {
        urls.forEachIndexed { index, rawUrl ->
            val schemeEnd = rawUrl.indexOf("://")
            val protocolPrefix = if (schemeEnd > 0) {
                rawUrl.substring(0, schemeEnd).lowercase()
            } else {
                rawUrl.substringBefore("://")
            }
            val parser = parserFactory.getParserOrNull(rawUrl)
            if (parser == null) {
                if (schemeEnd > 0) {
                    if (firstUnsupported == null) {
                        firstUnsupported = (index + 1) to protocolPrefix
                    }
                    return@forEachIndexed
                }
                throw SubscriptionParseFailure(
                    "parse_node",
                    index + 1,
                    protocolPrefix,
                    IllegalArgumentException("Unsupported protocol: $protocolPrefix"),
                )
            }
            val sanitized = ShareLinkCleaner.stripLegacyAllowInsecure(rawUrl)
            val input = ParseLinkInput(
                protocolPrefix = protocolPrefix,
                content = sanitized.url,
                selected = false,
                subscriptionId = subscriptionId,
            )
            try {
                add(parser.preParse(input))
                if (sanitized.strippedAllowInsecure) {
                    strippedAllowInsecureCount++
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                throw SubscriptionParseFailure("parse_node", index + 1, input.protocolPrefix, e)
            }
        }
    }
    if (parsedNodes.isEmpty() && firstUnsupported != null) {
        val (nodeIndex, protocol) = firstUnsupported
        throw SubscriptionParseFailure(
            "parse_node",
            nodeIndex,
            protocol,
            IllegalArgumentException("Unsupported protocol: $protocol"),
        )
    }
    return ParsedSubscriptionNodes(
        nodes = parsedNodes,
        strippedAllowInsecureCount = strippedAllowInsecureCount,
    )
}

internal suspend fun hasDuplicateMark(
    subscriptionDao: SubscriptionDao,
    mark: String,
    excludeId: Int = 0,
): Boolean {
    val trimmed = mark.trim()
    if (trimmed.isEmpty()) return false
    return subscriptionDao.getALLSubscriptions().first().any { entity ->
        entity.id != excludeId && entity.mark.trim() == trimmed
    }
}

internal suspend fun saveNewSubscriptionWithNodes(
    subscription: Subscription,
    resolvedMark: String,
    subscriptionMeta: SubscriptionMeta,
    parsedResult: ParsedSubscriptionNodes?,
    subscriptionDao: SubscriptionDao,
    nodeDao: NodeDao,
    nodeRepository: NodeRepository,
): Int {
    if (resolvedMark.isNotEmpty() && hasDuplicateMark(subscriptionDao, resolvedMark)) {
        throw DuplicateSubscriptionMarkException()
    }
    val toInsert = subscription
        .copy(id = 0, mark = resolvedMark)
        .withMeta(subscriptionMeta)

    return subscriptionStep(SubscriptionFailure.Stage.SAVE) {
        val insertedId = subscriptionDao.addSubscription(toInsert.toEntity()).toInt()
        try {
            if (parsedResult != null) {
                if (insertedId > 0) {
                    nodeRepository.deleteLinkBySubscriptionId(0)
                }
                nodeDao.replaceSubscriptionNodes(
                    insertedId,
                    parsedResult.nodes.map { it.copy(subscriptionId = insertedId).toEntity() },
                )
            }
            insertedId
        } catch (e: Throwable) {
            if (insertedId > 0) {
                withContext(NonCancellable) {
                    runCatching {
                        subscriptionDao.deleteSubscription(toInsert.copy(id = insertedId).toEntity())
                    }
                }
            }
            throw e
        }
    }
}

private suspend fun <T> subscriptionStep(stage: SubscriptionFailure.Stage, block: suspend () -> T): T =
    try {
        block()
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        if (e is DuplicateSubscriptionMarkException) throw e
        throw SubscriptionFailure(stage, e)
    }
