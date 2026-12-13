package com.android.xrayfa.shared.platform

actual fun currentEpochSeconds(): Long = System.currentTimeMillis() / 1000L
