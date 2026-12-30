package com.android.xrayfa.model

import com.android.xrayfa.config.GsonXrayConfigEncoder
import com.android.xrayfa.config.KotlinxXrayConfigEncoder
import com.android.xrayfa.model.stream.*
import com.google.gson.Gson
import kotlinx.serialization.json.*
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NestedTransportSerializationTest {
    @Test
    fun bothEncodersPreserveJsonTypesAndUseFlatMultiplex() {
        val extra = Json.parseToJsonElement("""{"noSSEHeader":true,"xmux":{"maxConnections":3},"headers":{"X-Test":"a=b&c"},"downloadSettings":{"network":"xhttp"}}""").jsonObject
        val mask = Json.parseToJsonElement("""{"password":"secret"}""").jsonObject
        val config = XrayConfiguration(
            inbounds = emptyList(),
            outbounds = listOf(OutboundObject(
                tag = "proxy", protocol = "vless",
                settings = VLESSOutboundConfigurationObject(
                    address = "example.com",
                    port = 443,
                    id = "00000000-0000-0000-0000-000000000001",
                    multiplex = MultiplexObject(maxInnerConns = 8, xudpMaxInnerConns = 16, xudpProxyUDP443 = "reject"),
                ),
                streamSettings = StreamSettingsObject(network = "xhttp",
                    xhttpSettings = XHttpSettings(extra = extra),
                    finalMask = FinalMask(udp = listOf(MaskObject("salamander", mask)),
                        quicParams = buildJsonObject { put("congestion", "bbr"); put("debug", false) }),
                ),
            )),
        )
        val outputs = listOf(GsonXrayConfigEncoder(Gson()).encode(config), KotlinxXrayConfigEncoder().encode(config))
            .map { Json.parseToJsonElement(it) }
        assertEquals(outputs[0], outputs[1])
        val outbound = outputs[0].jsonObject["outbounds"]!!.jsonArray[0].jsonObject
        val stream = outbound["streamSettings"]!!.jsonObject
        assertEquals(extra, stream["xhttpSettings"]!!.jsonObject["extra"])
        assertEquals(mask, stream["finalMask"]!!.jsonObject["udp"]!!.jsonArray[0].jsonObject["settings"])
        assertNull(outbound["mux"])
        val multiplex = outbound["settings"]!!.jsonObject["multiplex"]!!.jsonObject
        assertEquals(8, multiplex["maxInnerConns"]!!.jsonPrimitive.int)
        assertEquals(16, multiplex["xudpMaxInnerConns"]!!.jsonPrimitive.int)
        assertEquals("reject", multiplex["xudpProxyUDP443"]!!.jsonPrimitive.content)
        assertNull(multiplex["maxReuseTimes"])
    }
}
