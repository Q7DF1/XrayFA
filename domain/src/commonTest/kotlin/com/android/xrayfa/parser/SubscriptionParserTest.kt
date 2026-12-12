package com.android.xrayfa.parser

import com.android.xrayfa.common.utils.Base64Compat
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
