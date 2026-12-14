package com.android.xrayfa.parser

import com.android.xrayfa.common.utils.Base64Compat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Xray-core rejected `allowInsecure: true` after 2026-06-01.
 * Legacy share-link `allowInsecure=1` / `insecure=1` / `skip-cert-verify=true`
 * must be ignored during parsing and never emitted as `allowInsecure: true` in runtime JSON.
 */
class AllowInsecureNotEmittedTest {

    private val factory = ParserTestFixtures.factory()

    @Test
    fun vlessTls_allowInsecureQuery_isIgnoredAndEmitsFalse() {
        val url =
            "vless://00000000-0000-0000-0000-000000000001@example.com:443" +
                "?type=tcp&security=tls&encryption=none&allowInsecure=1#n"
        assertOutboundHasNoAllowInsecureTrue(url)
    }

    @Test
    fun vmessTls_allowInsecureJson_isIgnoredAndEmitsFalse() {
        val payload =
            """{"v":"2","ps":"n","add":"example.com","port":443,"id":"00000000-0000-0000-0000-000000000001","aid":0,"net":"tcp","tls":"tls","allowInsecure":"1"}"""
        val url = "vmess://${Base64Compat.encode(payload.encodeToByteArray())}"
        assertOutboundHasNoAllowInsecureTrue(url)
    }

    @Test
    fun trojanTls_allowInsecureQuery_isIgnoredAndEmitsFalse() {
        val url = "trojan://password@example.com:443?type=tcp&security=tls&allowInsecure=1#n"
        assertOutboundHasNoAllowInsecureTrue(url)
    }

    @Test
    fun hysteria2_allowInsecureQuery_isIgnoredAndEmitsFalse() {
        val url = "hysteria2://auth-token@example.com:443?alpn=h3&allowInsecure=1&insecure=1&skip-cert-verify=true#n"
        assertOutboundHasNoAllowInsecureTrue(url)
    }

    @Test
    fun hy2AndVmessBoolean_allowInsecure_isIgnoredAndEmitsFalse() {
        assertOutboundHasNoAllowInsecureTrue("hy2://auth-token@example.com:443?insecure=1#n")
        val payload =
            """{"v":"2","ps":"n","add":"example.com","port":443,"id":"00000000-0000-0000-0000-000000000001","aid":0,"net":"tcp","tls":"tls","allowInsecure":true}"""
        assertOutboundHasNoAllowInsecureTrue("vmess://${Base64Compat.encode(payload.encodeToByteArray())}")
    }

    private fun assertOutboundHasNoAllowInsecureTrue(url: String) {
        val outbound = factory.getParser(url).parseOutbound(url)
        assertEquals(false, outbound.streamSettings?.tlsSettings?.allowInsecure)
        val json = ParserTestFixtures.encodeOutbound(outbound)
        assertFalse(json.contains("\"allowInsecure\":true") || json.contains("\"allowInsecure\": true"))
    }
}
