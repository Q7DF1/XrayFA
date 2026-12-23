package com.android.xrayfa.parser

import com.android.xrayfa.common.utils.Base64Compat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SubscriptionParserTest {

    private val parser = SubscriptionParser()

    @Test
    fun parseUrl_decodesBase64AndSplitsLines() {
        val payload = Base64Compat.encode("vless://a\n\nvmess://b\n".encodeToByteArray())
        assertEquals(listOf("vless://a", "vmess://b"), parser.parseUrl(payload))
    }

    @Test
    fun parseUrl_decodesUrlSafeBase64WithLineBreaks() {
        // Contains bytes that produce '-' and '_' in URL-safe Base64.
        val raw = "trojan://pass?sni=a~b#节点_1\nvless://id@192.0.2.1:443#节点?2\n"
        val urlSafe = Base64Compat.encodeUrlSafeNoPadding(raw.encodeToByteArray())
        val wrapped = "${urlSafe.substring(0, 16)}\r\n${urlSafe.substring(16)}\n"

        assertEquals(
            listOf("trojan://pass?sni=a~b#节点_1", "vless://id@192.0.2.1:443#节点?2"),
            parser.parseUrl(wrapped),
        )
    }

    @Test
    fun parseUrl_acceptsPlainTextUriLinesWithBomCrlfAndSpacedFragment() {
        val plain = "\uFEFF  vmess://eyJ2IjoiMiJ9\r\n\r\nvless://id@example.com:443#美国 CDN\nanytls://pass@example.com:443#AnyTLS  \n"
        assertEquals(
            listOf(
                "vmess://eyJ2IjoiMiJ9",
                "vless://id@example.com:443#美国 CDN",
                "anytls://pass@example.com:443#AnyTLS",
            ),
            parser.parseUrl(plain),
        )
    }

    @Test
    fun parseUrl_rejectsHtmlYamlAndMalformedPlainText() {
        assertFailsWith<IllegalArgumentException> {
            parser.parseUrl("<html><body><a href=\"https://example.com\">err</a></body></html>")
        }
        assertFailsWith<IllegalArgumentException> {
            parser.parseUrl("proxies:\n  - name: test\n")
        }
        assertFailsWith<IllegalArgumentException> {
            parser.parseUrl("vmess://eyJ2IjoiMiJ9\nnot-a-uri-line")
        }
    }
}
