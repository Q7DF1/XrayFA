package com.android.xrayfa.common.utils

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import com.android.xrayfa.common.json.AppJson

class ShareLinkCleanerTest {

    @Test
    fun vless_stripsAllowInsecureKeepsFragment() {
        val url = "vless://id@host:443?encryption=none&security=tls&allowInsecure=1#n"
        assertEquals(
            "vless://id@host:443?encryption=none&security=tls#n",
            ShareLinkCleaner.cleanUrlForSharing(url),
        )
    }

    @Test
    fun hysteria2_stripsAllowInsecure() {
        val url = "hysteria2://secret@host:443?insecure=0&allowInsecure=1"
        assertEquals(
            "hysteria2://secret@host:443?insecure=0",
            ShareLinkCleaner.cleanUrlForSharing(url),
        )
    }

    @Test
    fun vmess_stripsAllowInsecureKeepsOtherFields() {
        val payload = """{"add":"h","port":"443","id":"u","allowInsecure":"1","ps":"t"}"""
        val url = "vmess://${Base64Compat.encode(payload.encodeToByteArray())}"
        val cleaned = ShareLinkCleaner.cleanUrlForSharing(url)
        val decoded = Base64Compat.decode(cleaned.removePrefix("vmess://")).decodeToString()
        val obj = AppJson.parseToJsonElement(decoded).jsonObject
        assertNull(obj["allowInsecure"])
        assertEquals("h", obj["add"]?.jsonPrimitive?.content)
        assertEquals("t", obj["ps"]?.jsonPrimitive?.content)
    }

    @Test
    fun ss_andEmpty_unchanged() {
        assertEquals("ss://abc@host:443#n", ShareLinkCleaner.cleanUrlForSharing("ss://abc@host:443#n"))
        assertEquals("", ShareLinkCleaner.cleanUrlForSharing(""))
    }

    @Test
    fun stripLegacyAllowInsecure_stripsTruthyKeysAndPreservesFalseyKeys() {
        val trojan = ShareLinkCleaner.stripLegacyAllowInsecure(
            "trojan://pass@example.com:443?peer=example.com&allowInsecure=1&sni=example.com#Node1",
        )
        assertEquals(true, trojan.strippedAllowInsecure)
        assertEquals(
            "trojan://pass@example.com:443?peer=example.com&sni=example.com#Node1",
            trojan.url,
        )

        val h2 = ShareLinkCleaner.stripLegacyAllowInsecure(
            "hysteria2://auth@example.com:443?insecure=true&skip-cert-verify=1#H2",
        )
        assertEquals(true, h2.strippedAllowInsecure)
        assertEquals("hysteria2://auth@example.com:443#H2", h2.url)

        val safe = ShareLinkCleaner.stripLegacyAllowInsecure(
            "trojan://pass@example.com:443?allowInsecure=0&insecure=false#Safe",
        )
        assertEquals(false, safe.strippedAllowInsecure)
        assertEquals("trojan://pass@example.com:443?allowInsecure=0&insecure=false#Safe", safe.url)
    }

    @Test
    fun stripLegacyAllowInsecure_stripsVmessJsonTruthyKey() {
        val payload = """{"add":"h","port":"443","id":"u","allowInsecure":"1","ps":"t"}"""
        val url = "vmess://${Base64Compat.encode(payload.encodeToByteArray())}"
        val result = ShareLinkCleaner.stripLegacyAllowInsecure(url)
        assertEquals(true, result.strippedAllowInsecure)
        val decoded = Base64Compat.decodeFlexible(result.url.removePrefix("vmess://")).decodeToString()
        val obj = AppJson.parseToJsonElement(decoded).jsonObject
        assertNull(obj["allowInsecure"])
        assertEquals("h", obj["add"]?.jsonPrimitive?.content)
    }

    @Test
    fun stripLegacyAllowInsecure_handlesCaseInsensitiveKeysWhitespaceAndEdgeCases() {
        val mixedCase = ShareLinkCleaner.stripLegacyAllowInsecure(
            "  VLESS://id@example.com:443?security=tls&allowinsecure=1&Skip-Cert-Verify=TRUE#Node  ",
        )
        assertEquals(true, mixedCase.strippedAllowInsecure)
        assertEquals("VLESS://id@example.com:443?security=tls#Node", mixedCase.url)

        val hy2QueryOnly = ShareLinkCleaner.stripLegacyAllowInsecure(
            "hy2://auth@example.com:443?insecure=%31",
        )
        assertEquals(true, hy2QueryOnly.strippedAllowInsecure)
        assertEquals("hy2://auth@example.com:443", hy2QueryOnly.url)

        val vmessBoolPayload = """{"add":"h","port":443,"id":"u","AllowInsecure":true,"ps":"t"}"""
        val vmessBool = ShareLinkCleaner.stripLegacyAllowInsecure(
            "vmess://${Base64Compat.encode(vmessBoolPayload.encodeToByteArray())}",
        )
        assertEquals(true, vmessBool.strippedAllowInsecure)
        val decodedBool = Base64Compat.decodeFlexible(vmessBool.url.removePrefix("vmess://")).decodeToString()
        assertNull(AppJson.parseToJsonElement(decodedBool).jsonObject["AllowInsecure"])

        val vmessFalsePayload = """{"add":"h","port":443,"id":"u","allowInsecure":false,"ps":"t"}"""
        val vmessFalseUrl = "vmess://${Base64Compat.encode(vmessFalsePayload.encodeToByteArray())}"
        val vmessFalse = ShareLinkCleaner.stripLegacyAllowInsecure(vmessFalseUrl)
        assertEquals(false, vmessFalse.strippedAllowInsecure)
        assertEquals(vmessFalseUrl, vmessFalse.url)

        val malformed = ShareLinkCleaner.stripLegacyAllowInsecure("vmess://not-valid-base64!!!")
        assertEquals(false, malformed.strippedAllowInsecure)
        assertEquals("vmess://not-valid-base64!!!", malformed.url)
    }

    @Test
    fun cleanUrlForSharing_alsoStripsTruthyInsecureAndSkipCertVerify() {
        val url = "hy2://secret@host:443?insecure=1&skip-cert-verify=true&sni=host#H2"
        assertEquals("hy2://secret@host:443?sni=host#H2", ShareLinkCleaner.cleanUrlForSharing(url))
    }
}
