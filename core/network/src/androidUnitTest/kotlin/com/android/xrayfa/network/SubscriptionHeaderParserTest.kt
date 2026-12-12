package com.android.xrayfa.network

import com.android.xrayfa.common.utils.Base64Compat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SubscriptionHeaderParserTest {

    @Test
    fun parseSubscriptionMeta_matchesLowercaseHttp2Headers() {
        val title = Base64Compat.encodeUrlSafeNoPadding("测试订阅".encodeToByteArray())
        val announce = Base64Compat.encodeUrlSafeNoPadding("节点维护通知".encodeToByteArray())
        val headers = mapOf(
            "subscription-userinfo" to listOf("Upload=1024; Download=2048; Total=1048576; Expire=1798761600"),
            "profile-title" to listOf("base64:$title"),
            "profile-update-interval" to listOf("12"),
            "profile-web-page-url" to listOf("https://example.com"),
            "support-url" to listOf("https://t.me/example_support"),
            "announce" to listOf("base64:$announce"),
        )

        val meta = SubscriptionHeaderParser.parseSubscriptionMeta(headers)

        assertEquals("测试订阅", meta.profileTitle)
        assertEquals("节点维护通知", meta.announce)
        assertEquals(12, meta.profileUpdateIntervalHours)
        assertEquals("https://example.com", meta.profileWebPageUrl)
        assertEquals("https://t.me/example_support", meta.supportUrl)
        assertNotNull(meta.userInfo)
        assertEquals(1024L, meta.userInfo?.upload)
        assertEquals(2048L, meta.userInfo?.download)
        assertEquals(1048576L, meta.userInfo?.total)
        assertEquals(1798761600L, meta.userInfo?.expire)
    }

    @Test
    fun parseSubscriptionUserInfo_returnsNullWhenNoValidNumericFieldsExist() {
        assertNull(SubscriptionHeaderParser.parseSubscriptionUserInfo(""))
        assertNull(SubscriptionHeaderParser.parseSubscriptionUserInfo("foo=bar; baz=qux"))
        assertNull(SubscriptionHeaderParser.parseSubscriptionUserInfo("upload=abc; total=xyz"))
    }

    @Test
    fun decodeBase64Header_handlesMixedCasePrefixAndWhitespace() {
        val encoded = Base64Compat.encodeUrlSafeNoPadding("测试公告".encodeToByteArray())
        assertEquals("测试公告", SubscriptionHeaderParser.decodeBase64Header("  Base64: $encoded  "))
    }
}
