package com.android.xrayfa.model

import com.android.xrayfa.common.utils.Base64Compat
import com.android.xrayfa.common.utils.UrlCodec
import com.android.xrayfa.config.GsonXrayConfigEncoder
import com.android.xrayfa.config.KotlinxXrayConfigEncoder
import com.android.xrayfa.config.NodeMuxConfig
import com.android.xrayfa.config.XDriveForm
import com.android.xrayfa.config.JsonVpnConfig
import com.android.xrayfa.config.JsonVpnTransport
import com.android.xrayfa.config.withNodeMux
import com.android.xrayfa.parser.ParserTestFixtures
import com.google.gson.Gson
import java.io.File
import org.junit.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.*

/** Export generated JSON for source-pinned Xray loader validation without connecting to servers. */
class CoreConfigFixturesTest {
    @Test
    fun exportRuntimeConfigurationsForCoreValidation() {
        val id = "00000000-0000-0000-0000-000000000001"
        val key = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
        val extra = """{"xmux":{"maxConnections":3},"noSSEHeader":true,"downloadSettings":{"address":"example.com","port":443,"network":"xhttp","security":"tls","tlsSettings":{"serverName":"example.com"},"xhttpSettings":{"path":"/download"}}}"""
        val links = linkedMapOf(
            "vless-raw" to "vless://$id@127.0.0.1:443",
            "vless-default-routing" to "vless://$id@127.0.0.1:443",
            "vless-ws" to "vless://$id@192.0.2.1:443?type=ws&security=tls&sni=cert.example&host=cdn.example&alpn=http%2F1.1",
            "vless-xhttp" to "vless://$id@example.com:443?type=xhttp&security=tls&extra=${UrlCodec.encode(extra)}",
            "vless-reality" to "vless://$id@example.com:443?security=reality&pbk=$key&sid=00&fp=chrome",
            "vless-grpc" to "vless://$id@example.com:443?type=grpc&security=tls&serviceName=service&mode=multi&authority=cdn.example",
            "vless-upgrade" to "vless://$id@example.com:443?type=httpupgrade&security=tls&path=%2Fup&host=cdn.example",
            "vless-cert-pin" to "vless://$id@example.com:443?security=tls&pcs=${"a".repeat(64)}&vcn=cert.example",
            "trojan-xhttp" to "trojan://password@example.com?type=xhttp&security=reality&pbk=$key",
            "hysteria-obfs" to "hy2://auth@example.com?obfs=salamander&obfs-password=password&sni=cert.example&alpn=h3",
            "vless-kcp-current" to "vless://$id@example.com:443?type=kcp&security=tls&mtu=1350&tti=50&cwndMultiplier=2&maxSendingWindow=2097152",
            "socks-ipv6" to "socks://user:$id@[2001:db8::1]:1080",
            "http-ipv6" to "http://user:$id@[2001:db8::1]:8080",
            "ss-ipv6" to "ss://${Base64Compat.encode("aes-256-gcm:$id".encodeToByteArray())}@[2001:db8::1]:8388",
            "vless-ipv6" to "vless://$id@[2001:db8::1]:443?security=tls&sni=cert.example",
        )
        for (header in listOf("none", "http")) {
            val json = """{"add":"example.com","port":443,"id":"$id","net":"tcp","type":"$header","host":"cdn.example","path":"/one,/two"}"""
            links["vmess-$header"] = "vmess://" + Base64Compat.encode(json.encodeToByteArray())
        }
        val vmessReality = """{"add":"example.com","port":443,"id":"$id","net":"raw","tls":"reality","pbk":"$key","sid":"abcd","fp":"chrome"}"""
        links["vmess-reality"] = "vmess://" + Base64Compat.encode(vmessReality.encodeToByteArray())
        val directory = File("build/generated/xray-config-fixtures").apply { mkdirs() }
        for (service in XDriveForm.services) {
            // Dummy storage credentials; loader checks do not connect to any provider.
            val credential = "fixture-only"
            val profile = XDriveForm(id = id, encryption = "mlkem768x25519plus.native.1rtt.${"A".repeat(43)}",
                service = service, remoteFolder = if (service == "local") "/tmp/xrayfa-xdrive-fixture" else "fixture-folder",
                secrets = listOf(credential, credential, credential), endpoint = "https://s3.example.com", bucket = "fixture-bucket",
                security = if (service == "google-drive") "tls" else "none", alpn = if (service == "google-drive") "h3" else "",
                advanced = if (service == "template") """{"template":{"put":{"url":"https://example.com/{name}"},"get":{"url":"https://example.com/{name}"},"delete":{"url":"https://example.com/{name}"},"list":{"url":"https://example.com/list","namesRegex":"(.*)"}}}"""
                    else """{"xmux":{"maxConnections":"1-4","hKeepAlivePeriod":-1},"segmentBytes":524288}""")
            val source = profile.build().toString()
            File(directory, "xdrive-$service-source.json").writeText(source)
            File(directory, "xdrive-$service-runtime.json").writeText(JsonVpnConfig.prepare(source, JsonVpnTransport()))
        }
        val factory = ParserTestFixtures.factory()
        for ((name, link) in links) {
            val config = XrayConfiguration(
                inbounds = emptyList(), outbounds = listOf(factory.getParser(link).parseOutbound(link)),
                routing = if (name == "vless-default-routing") RoutingObject(rules = listOf(
                    RuleObject(outboundTag = "proxy", domain = listOf("geosite:telegram", "geosite:google",
                        "geosite:cn", "geosite:geolocation-cn", "geosite:private", "geosite:category-ads-all")),
                    RuleObject(outboundTag = "proxy", ip = listOf("geoip:private", "geoip:cn")),
                )) else null,
            )
            for ((encoderName, encoder) in listOf("gson" to GsonXrayConfigEncoder(Gson()), "kotlinx" to KotlinxXrayConfigEncoder())) {
                val text = encoder.encode(config)
                File(directory, "$name-$encoderName.json").writeText(text)
                val root = Json.parseToJsonElement(text).jsonObject
                assertEquals(1, root["outbounds"]!!.jsonArray.size)
            }
        }
        // Validate native Multiplex fixtures (VLESS, VLESS Vision, VMess) against real Xray-core.
        val muxSettings = NodeMuxConfig.encode(MultiplexObject(maxInnerConns = 4, xudpMaxInnerConns = 16, xudpProxyUDP443 = "reject"))
        val muxLinks = linkedMapOf(
            "vless-mux" to "vless://$id@example.com:443?security=tls&sni=cert.example",
            "vless-vision-mux" to "vless://$id@example.com:443?security=tls&sni=cert.example&flow=xtls-rprx-vision",
            "vmess-mux" to ("vmess://" + Base64Compat.encode("""{"add":"example.com","port":443,"id":"$id","net":"tcp","type":"none"}""".encodeToByteArray())),
        )
        for ((name, link) in muxLinks) {
            val outbound = withNodeMux(factory.getParser(link).parseOutbound(link), muxSettings)
            val config = XrayConfiguration(inbounds = emptyList(), outbounds = listOf(outbound))
            for ((encoderName, encoder) in listOf("gson" to GsonXrayConfigEncoder(Gson()), "kotlinx" to KotlinxXrayConfigEncoder())) {
                File(directory, "$name-$encoderName.json").writeText(encoder.encode(config))
            }
        }
        // Validate legacy saved custom JSON configs normalized by JsonVpnConfig.prepare() against real Xray-core.
        val legacyJson = """{
            "outbounds": [
                {"tag":"proxy","protocol":"vless","settings":{"vnext":[{"address":"example.com","port":443,"users":[{"id":"$id","encryption":"none","flow":"","level":0,"security":"auto"}]}]},"streamSettings":{"network":"raw","security":"tls","tlsSettings":{"serverName":"example.com"}},"mux":{"enabled":true,"concurrency":4,"xudpConcurrency":16,"xudpProxyUDP443":"reject"}},
                {"tag":"vmess-legacy","protocol":"vmess","settings":{"vnext":[{"address":"example.com","port":443,"users":[{"id":"$id","security":"auto","level":8}]}]},"mux":{"enabled":true,"concurrency":4,"xudpConcurrency":0}},
                {"tag":"trojan-legacy","protocol":"trojan","settings":{"servers":[{"address":"example.com","port":443,"password":"secret"}]},"streamSettings":{"network":"raw","security":"tls","tlsSettings":{"serverName":"example.com"}}},
                {"tag":"ss-legacy","protocol":"shadowsocks","settings":{"servers":[{"address":"example.com","port":8388,"method":"aes-256-gcm","password":"secret"}]}},
                {"tag":"socks-legacy","protocol":"socks","settings":{"servers":[{"address":"example.com","port":1080,"users":[{"user":"u","pass":"p"}]}]}},
                {"tag":"http-legacy","protocol":"http","settings":{"servers":[{"address":"example.com","port":8080,"users":[{"user":"u","pass":"p"}]}]}}
            ]
        }"""
        File(directory, "legacy-json-compat-runtime.json").writeText(JsonVpnConfig.prepare(legacyJson, JsonVpnTransport()))

        // Validate DNS defaults: split DNS + disableFallbackIfMatch, private WireGuard UDP DNS in Global mode, and dns.script.
        val splitDnsJson = """{
            "outbounds": [{"tag":"proxy","protocol":"vless","settings":{"address":"example.com","port":443,"id":"$id","encryption":"none"},"streamSettings":{"network":"raw","security":"tls","tlsSettings":{"serverName":"example.com"}}}],
            "dns": {
                "servers": [
                    {"address": "10.64.0.1", "domains": ["geosite:geolocation-!cn"]},
                    "udp+local://223.5.5.5"
                ]
            }
        }"""
        File(directory, "dns-split-global-runtime.json").writeText(
            JsonVpnConfig.prepare(
                splitDnsJson,
                JsonVpnTransport(
                    dnsOverHttpsEnabled = false,
                    udpDnsServers = listOf("10.64.0.1"),
                    appRouting = com.android.xrayfa.config.JsonAppRouting(
                        routingMode = com.android.xrayfa.common.routing.RoutingMode.GLOBAL.code,
                    ),
                ),
                followAppRouting = true,
                followAppDns = false,
            ),
        )
        val scriptedDnsJson = """{
            "outbounds": [{"tag":"proxy","protocol":"freedom"}],
            "dns": {
                "script": "function lookup(ctx) return {ip={'1.1.1.1'}} end",
                "servers": ["8.8.8.8"]
            }
        }"""
        File(directory, "dns-script-runtime.json").writeText(
            JsonVpnConfig.prepare(scriptedDnsJson, JsonVpnTransport(), followAppRouting = false, followAppDns = false),
        )
        // Validate Direct DoH and Direct UDP (IP + localhost) split DNS against Xray-core v26.
        val vlessJsonNode = """{
            "outbounds": [{"tag":"proxy","protocol":"vless","settings":{"address":"example.com","port":443,"id":"$id","encryption":"none"},"streamSettings":{"network":"raw","security":"tls","tlsSettings":{"serverName":"example.com"}}}]
        }"""
        File(directory, "direct-doh-route-runtime.json").writeText(
            JsonVpnConfig.prepare(
                vlessJsonNode,
                JsonVpnTransport(
                    dnsOverHttpsEnabled = false,
                    udpDnsServers = listOf("10.64.0.1"),
                    directDnsOverHttpsEnabled = true,
                    directDohServers = listOf("https://dns.alidns.com/dns-query", "https://doh.pub/dns-query"),
                ),
                followAppRouting = true,
                followAppDns = true,
            ),
        )
        File(directory, "direct-udp-localhost-route-runtime.json").writeText(
            JsonVpnConfig.prepare(
                vlessJsonNode,
                JsonVpnTransport(
                    dnsOverHttpsEnabled = true,
                    directDnsOverHttpsEnabled = false,
                    directUdpDnsServers = listOf("223.5.5.5", "localhost"),
                ),
                followAppRouting = true,
                followAppDns = true,
            ),
        )
    }
}
