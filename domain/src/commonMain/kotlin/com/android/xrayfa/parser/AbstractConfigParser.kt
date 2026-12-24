package com.android.xrayfa.parser

import com.android.xrayfa.common.core.CoreStartOptions
import com.android.xrayfa.common.core.GeoIpProvider
import com.android.xrayfa.common.config.DnsDefaults
import com.android.xrayfa.common.config.XrayLogLevel
import com.android.xrayfa.common.repository.ConfigParserSettings
import com.android.xrayfa.common.repository.ConfigParserSettingsProvider
import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.decodeRules
import com.android.xrayfa.common.routing.defaultRoutes
import com.android.xrayfa.config.JsonVpnConfig
import com.android.xrayfa.config.XrayConfigEncoder
import com.android.xrayfa.config.XrayJson
import com.android.xrayfa.config.withNodeMux
import com.android.xrayfa.model.stream.StreamSettingsObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import com.android.xrayfa.dto.ParseLinkInput
import com.android.xrayfa.dto.ParsedNode
import com.android.xrayfa.model.AbsOutboundConfigurationObject
import com.android.xrayfa.model.ApiObject
import com.android.xrayfa.model.DnsObject
import com.android.xrayfa.model.HttpInboundConfigurationObject
import com.android.xrayfa.model.InboundObject
import com.android.xrayfa.model.LogObject
import com.android.xrayfa.model.NoneOutboundConfigurationObject
import com.android.xrayfa.model.OutboundObject
import com.android.xrayfa.model.PolicyObject
import com.android.xrayfa.model.RoutingObject
import com.android.xrayfa.model.RuleObject
import com.android.xrayfa.model.SniffingObject
import com.android.xrayfa.model.Sockopt
import com.android.xrayfa.model.SocksInboundConfigurationObject
import com.android.xrayfa.model.SystemPolicyObject
import com.android.xrayfa.model.TunInboundConfigurationObject
import com.android.xrayfa.model.TunnelInboundConfigurationObject
import com.android.xrayfa.model.XrayConfiguration

/**
 * An abstract parser that provides parsing of common structures.
 * The specific content of each protocol is implemented by its subclass parser.
 * This parser defines the parsing standard for JSON configuration files.
 */
abstract class AbstractConfigParser<T : AbsOutboundConfigurationObject, P> {

    private var apiEnable: Boolean = false

    abstract val settingsProvider: ConfigParserSettingsProvider

    abstract val geoIpProvider: GeoIpProvider

    abstract val configEncoder: XrayConfigEncoder

    var otherProtocolParser: ((String) -> OutboundObject<*>)? = null

    abstract fun decodeProtocol(url: String): P

    abstract fun encodeProtocol(protocol: P): String

    fun getBaseInboundConfig(settings: ConfigParserSettings): InboundObject {
        return InboundObject(
            listen = settings.socksListen,
            port = settings.socksPort,
            protocol = "socks",
            settings = SocksInboundConfigurationObject(
                auth = "password",
                accounts = listOf(
                    SocksInboundConfigurationObject.AccountObject(
                        user = settings.socksUserName,
                        pass = settings.socksPassword,
                    ),
                ),
                udp = true,
                userLevel = 8,
            ),
            sniffing = SniffingObject(
                destOverride = listOf("http", "tls"),
                enabled = true,
            ),
            tag = "socks",
        )
    }

    fun getHttpInboundConfig(settings: ConfigParserSettings): InboundObject {
        return InboundObject(
            listen = "0.0.0.0",
            port = settings.httpPort,
            protocol = "http",
            settings = HttpInboundConfigurationObject(
                userLevel = 8,
            ),
            sniffing = SniffingObject(
                destOverride = listOf("http", "tls"),
                enabled = true,
            ),
            tag = "http",
        )
    }

    fun getInboundConfigs(settings: ConfigParserSettings): List<InboundObject> {
        val inbounds = mutableListOf(
            getBaseInboundConfig(settings),
        )
        if (settings.lanHttpProxyEnable) {
            inbounds.add(getHttpInboundConfig(settings))
        }
        inbounds.add(getAPIInboundConfig())
        inbounds.add(getTunInboundConfig())
        return inbounds
    }

    fun getTunInboundConfig(): InboundObject {
        return InboundObject(
            port = 0,
            protocol = "tun",
            settings = TunInboundConfigurationObject(
                name = "xray0",
                MTU = 1500,
                userLevel = 8,
            ),
            sniffing = SniffingObject(
                destOverride = listOf("http", "tls"),
                enabled = true,
                routeOnly = false,
            ),
            tag = "tun",
        )
    }

    fun getAPIInboundConfig(): InboundObject {
        return InboundObject(
            listen = "127.0.0.1",
            port = 10085,
            protocol = "dokodemo-door",
            settings = TunnelInboundConfigurationObject(
                address = "127.0.0.1",
            ),
            tag = "api",
        )
    }

    fun getBaseOutboundConfig(): OutboundObject<NoneOutboundConfigurationObject> {
        return OutboundObject(
            protocol = "freedom",
            tag = "direct",
            settings = NoneOutboundConfigurationObject(),
        )
    }

    fun getBaseLogObject(settings: ConfigParserSettings): LogObject {
        val level = settings.xrayLogLevel
        return LogObject(
            logLevel = level.wireValue,
            dnsLog = if (settings.xrayDnsLog && level != XrayLogLevel.NONE) true else null,
        )
    }

    suspend fun getBaseDnsConfig(): DnsObject {
        val settings = settingsProvider.getConfigParserSettings()
        val dnsServers =
            if (settings.dnsOverHttpsEnabled) {
                DnsDefaults.parseDohServers(settings.dnsOverHttpsServers)
            } else {
                DnsDefaults.parseUdpDnsServers(settings.udpDnsServers)
            }
        val hosts = buildMap<String, Any> {
            put("domain:googleapis.cn", "googleapis.com")
            if (settings.dnsOverHttpsEnabled) {
                putAll(DnsDefaults.bootstrapHostsFor(dnsServers))
            }
        }
        return DnsObject(
            hosts = hosts,
            servers = dnsServers,
            queryStrategy = if (settings.ipV6Enable) "UseIP" else "UseIPv4",
        )
    }

    fun getBaseRoutingObject(
        settings: ConfigParserSettings,
        tcpOnlyProxy: Boolean = false,
        includeInternalRules: Boolean = true,
    ): RoutingObject {
        var rules: List<RuleObject>? = if (settings.routingMode == RoutingMode.GLOBAL.code) {
            getGlobalRules(includeApiRule = includeInternalRules)
        } else {
            decodeRules(settings.routingRules).toRuleObjects()
        }

        if (rules != null && rules.any { it.outboundTag == null && it.balancerTag == null }) {
            rules = decodeRules(defaultRoutes).toRuleObjects()
        }

        if (tcpOnlyProxy) {
            rules = getTcpOnlyProxyRules() + (rules ?: emptyList())
        }

        val dnsInboundTags = listOf("tun", "socks")
        val existingRules = (rules ?: emptyList()).filterNot {
            it.type == "field" &&
                (it.inboundTag == listOf("tun") || it.inboundTag == dnsInboundTags) &&
                it.port == "53" && it.outboundTag == "dns-out"
        }
        rules = if (includeInternalRules) {
            // Always intercept device DNS before custom/global catch-all rules. The
            // dns-out outbound forwards these classic port-53 packets to Xray's DNS
            // module, whose upstreams are selected by the DNS setting above.
            val dnsRule = RuleObject(
                type = "field",
                inboundTag = dnsInboundTags,
                port = "53",
                outboundTag = "dns-out",
                ruleTag = "DNS Traffic",
            )
            listOf(dnsRule) + existingRules
        } else {
            val internalInboundTags = setOf("tun", "socks", "http", "api")
            existingRules.mapNotNull { rule ->
                if (rule.outboundTag?.lowercase() in setOf("dns-out", "api")) return@mapNotNull null
                val rawInbounds = rule.inboundTag ?: return@mapNotNull rule
                val cleaned = rawInbounds.filterNot { it.lowercase() in internalInboundTags }
                if (cleaned.isEmpty()) null else rule.copy(inboundTag = cleaned)
            }
        }

        return RoutingObject(
            domainStrategy = when (settings.domainStrategy) {
                DomainStrategy.ASIS.code -> "AsIs"
                DomainStrategy.IP_IF_NON_MATCH.code -> "IPIfNonMatch"
                DomainStrategy.IP_ON_DEMAND.code -> "IPOnDemand"
                else -> throw IllegalArgumentException("wrong domain strategy")
            },
            rules = rules,
        )
    }

    fun getTcpOnlyProxyRules(): List<RuleObject> {
        return listOf(
            RuleObject(
                type = "field",
                network = "udp",
                outboundTag = "direct",
                ruleTag = "UDP Direct (TCP-only proxy)",
            ),
        )
    }

    fun getGlobalRules(includeApiRule: Boolean = true): List<RuleObject> {
        return buildList {
            if (includeApiRule) {
                add(
                    RuleObject(
                        type = "field",
                        inboundTag = listOf("api"),
                        outboundTag = "api",
                    ),
                )
            }
            add(
                RuleObject(
                    type = "field",
                    port = "443",
                    network = "udp",
                    outboundTag = "block",
                ),
            )
            add(
                RuleObject(
                    type = "field",
                    outboundTag = "direct",
                    ip = listOf("geoip:private"),
                ),
            )
            add(
                RuleObject(
                    type = "field",
                    outboundTag = "direct",
                    domain = listOf("geosite:private"),
                ),
            )
            add(
                RuleObject(
                    type = "field",
                    port = "0-65535",
                    outboundTag = "proxy",
                ),
            )
        }
    }

    private fun getBaseAPIObject(): ApiObject {
        apiEnable = true
        return ApiObject(
            tag = "api",
            services = listOf(
                "StatsService",
            ),
        )
    }

    private fun getBasePolicyObject(): PolicyObject {
        return PolicyObject(
            system = SystemPolicyObject(
                statsOutboundUplink = true,
                statsOutboundDownlink = true,
                statsInboundUplink = true,
                statsInboundDownlink = true,
            ),
        )
    }

    suspend fun parse(startOptions: CoreStartOptions): String {
        val settings = settingsProvider.getConfigParserSettings()
        val outbound = withNodeMux(parseOutbound(startOptions.url), startOptions.muxSettings)
        val outbounds = mutableListOf<OutboundObject<*>>()

        val pre = parsePreNodeIfNeeded(startOptions)
        val next = parseNextNodeIfNeeded(startOptions)
        if (pre != null) {
            outbound.streamSettings?.sockopt = Sockopt(dialerProxy = pre.tag)
            outbounds.add(pre)
        }
        outbounds.add(outbound)
        if (next != null) {
            next.streamSettings?.sockopt = Sockopt(dialerProxy = outbound.tag)
            outbounds.add(next)
        }
        outbounds.add(getBaseOutboundConfig())
        outbounds.add(
            OutboundObject(
                protocol = "dns",
                tag = "dns-out",
                settings = NoneOutboundConfigurationObject(),
            ),
        )
        outbounds.add(
            OutboundObject(
                protocol = "freedom",
                tag = "api",
                settings = NoneOutboundConfigurationObject(),
            ),
        )
        outbounds.add(
            OutboundObject(
                protocol = "blackhole",
                tag = "block",
                settings = NoneOutboundConfigurationObject(),
            ),
        )
        val tcpOnlyProxy = outbound.protocol == "http" && outbound.mux?.let {
            it.enabled && (it.xudpConcurrency > 0 || (it.xudpConcurrency == 0 && it.concurrency >= 0))
        } != true
        val xrayConfig = XrayConfiguration(
            stats = emptyMap(),
            api = getBaseAPIObject(),
            dns = getBaseDnsConfig(),
            log = getBaseLogObject(settings),
            policy = getBasePolicyObject(),
            inbounds = getInboundConfigs(settings),
            outbounds = outbounds,
            routing = getBaseRoutingObject(settings, tcpOnlyProxy),
        )
        return configEncoder.encode(xrayConfig)
    }

    /**
     * Builds a pretty-printed Xray JSON configuration compatible with [JsonVpnConfig.prepare].
     * Omits platform-managed inbounds, API, stats, and DNS sections so users can edit and save
     * directly without port, TUN, or inboundTag conflicts.
     */
    suspend fun buildEditableJsonTemplate(startOptions: CoreStartOptions): String {
        val settings = settingsProvider.getConfigParserSettings()
        val parsedOutbound = withNodeMux(parseOutbound(startOptions.url), startOptions.muxSettings)
        val pre = parsePreNodeIfNeeded(startOptions)
        val next = parseNextNodeIfNeeded(startOptions)
        val primaryOutbound = if (pre != null) {
            val stream = parsedOutbound.streamSettings?.copy(sockopt = Sockopt(dialerProxy = pre.tag))
                ?: StreamSettingsObject(sockopt = Sockopt(dialerProxy = pre.tag))
            parsedOutbound.copy(streamSettings = stream)
        } else {
            parsedOutbound
        }
        val chainedNext = if (next != null) {
            val stream = next.streamSettings?.copy(sockopt = Sockopt(dialerProxy = primaryOutbound.tag))
                ?: StreamSettingsObject(sockopt = Sockopt(dialerProxy = primaryOutbound.tag))
            next.copy(streamSettings = stream)
        } else {
            null
        }
        // Keep the primary proxy outbound at index 0 so unmatched routing traffic never falls back to pre-node.
        val outbounds = buildList<OutboundObject<*>> {
            add(primaryOutbound)
            if (pre != null) add(pre)
            if (chainedNext != null) add(chainedNext)
            add(getBaseOutboundConfig())
            add(
                OutboundObject(
                    protocol = "blackhole",
                    tag = "block",
                    settings = NoneOutboundConfigurationObject(),
                ),
            )
        }
        val tcpOnlyProxy = primaryOutbound.protocol == "http" && primaryOutbound.mux?.let {
            it.enabled && (it.xudpConcurrency > 0 || (it.xudpConcurrency == 0 && it.concurrency >= 0))
        } != true
        val editableConfig = XrayConfiguration(
            log = getBaseLogObject(settings),
            inbounds = emptyList(),
            outbounds = outbounds,
            routing = getBaseRoutingObject(settings, tcpOnlyProxy, includeInternalRules = false),
        )
        val encoded = XrayJson.encodeToString(XrayConfiguration.serializer(), editableConfig)
        val root = Json.parseToJsonElement(encoded) as JsonObject
        val withoutInbounds = JsonObject(root - "inbounds")
        return JsonVpnConfig.formatPretty(withoutInbounds.toString())
    }

    fun parsePreNodeIfNeeded(startOptions: CoreStartOptions): OutboundObject<*>? {
        val outbound = startOptions.preUrl?.let {
            otherProtocolParser?.invoke(it)?.let { parsed -> withNodeMux(parsed, startOptions.preMuxSettings) }
        }
        outbound?.tag = "pre-node"
        return outbound
    }

    fun parseNextNodeIfNeeded(startOptions: CoreStartOptions): OutboundObject<*>? {
        val outbound = startOptions.nextUrl?.let {
            otherProtocolParser?.invoke(it)?.let { parsed -> withNodeMux(parsed, startOptions.nextMuxSettings) }
        }
        outbound?.tag = "next-node"
        return outbound
    }

    @Throws(Exception::class)
    abstract fun parseOutbound(url: String): OutboundObject<T>

    @Throws(Exception::class)
    abstract suspend fun preParse(link: ParseLinkInput): ParsedNode

    protected suspend fun countryIsoForServer(ip: String): String {
        return if (settingsProvider.getConfigParserSettings().geoLiteInstall) {
            geoIpProvider.countryIsoFromIp(ip)
        } else {
            ""
        }
    }
}
