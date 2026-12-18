package com.android.xrayfa.parser

import com.android.xrayfa.common.config.XrayLogLevel
import com.android.xrayfa.common.core.CoreStartOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class XrayLogConfigParserTest {
    private val sampleVless =
        "vless://11111111-1111-1111-1111-111111111111@example.com:443?encryption=none&security=tls&type=tcp#demo"

    @Test
    fun debugLevelAndDnsLog_serializeIntoXrayLogBlock() = runBlocking {
        val settings = ParserTestFixtures.settings.copy(
            xrayLogLevel = XrayLogLevel.DEBUG,
            xrayDnsLog = true,
        )
        val json = ParserTestFixtures.factory(settings)
            .getParser(sampleVless)
            .parse(CoreStartOptions(url = sampleVless))
        val logObj = Json.parseToJsonElement(json).jsonObject["log"]!!.jsonObject
        assertEquals("debug", logObj["logLevel"]?.jsonPrimitive?.content)
        assertEquals(true, logObj["dnsLog"]?.jsonPrimitive?.booleanOrNull)
    }

    @Test
    fun noneLevel_omitsDnsLogEvenWhenEnabled() = runBlocking {
        val settings = ParserTestFixtures.settings.copy(
            xrayLogLevel = XrayLogLevel.NONE,
            xrayDnsLog = true,
        )
        val json = ParserTestFixtures.factory(settings)
            .getParser(sampleVless)
            .parse(CoreStartOptions(url = sampleVless))
        val logObj = Json.parseToJsonElement(json).jsonObject["log"]!!.jsonObject
        assertEquals("none", logObj["logLevel"]?.jsonPrimitive?.content)
        assertNull(logObj["dnsLog"])
    }
}
