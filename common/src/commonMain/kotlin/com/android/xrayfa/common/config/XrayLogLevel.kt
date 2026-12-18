package com.android.xrayfa.common.config

/** Xray-core `log.loglevel` levels serialized via [wireValue]. */
enum class XrayLogLevel(val wireValue: String) {
    NONE("none"),
    ERROR("error"),
    WARNING("warning"),
    INFO("info"),
    DEBUG("debug"),
    ;

    companion object {
        val DEFAULT: XrayLogLevel = WARNING

        fun fromWireValue(value: String?): XrayLogLevel =
            entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}
