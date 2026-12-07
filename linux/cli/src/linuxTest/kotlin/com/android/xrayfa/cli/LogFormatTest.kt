package com.android.xrayfa.cli

import kotlin.test.Test
import kotlin.test.assertEquals

class LogFormatTest {
    @Test
    fun coreLogsKeepOriginalFormatOnTerminal() {
        val coreLine = "2026/12/07 22:10:01.123456 [Info] [102934] app/dispatcher: taking detour [proxy]"
        assertEquals(
            "$coreLine\n",
            formatTerminalLogLine("2026/12/07 22:10:01", "runtime", coreLine, "CORE-OUT", LogLevel.INFO),
        )
        assertEquals(
            "Xray 26.10.21 started\n",
            formatTerminalLogLine("2026/12/07 22:10:01", "validate", "Xray 26.10.21 started", "CORE-ERR", LogLevel.WARNING),
        )
    }

    @Test
    fun cliLogsUseCompactReadableTerminalFormat() {
        assertEquals(
            "2026/12/07 22:10:01 [Info] [xrayfa/runtime] START SOCKS5 listen=127.0.0.1:10808\n",
            formatTerminalLogLine(
                "2026/12/07 22:10:01",
                "runtime",
                "START SOCKS5 listen=127.0.0.1:10808",
                "CLI",
                LogLevel.INFO,
            ),
        )
        assertEquals(
            "2026/12/07 22:10:01 [Error] [xrayfa/error] Core exited\n",
            formatTerminalLogLine(
                "2026/12/07 22:10:01",
                "error",
                "Core exited",
                "CLI",
                LogLevel.ERROR,
            ),
        )
    }
}
