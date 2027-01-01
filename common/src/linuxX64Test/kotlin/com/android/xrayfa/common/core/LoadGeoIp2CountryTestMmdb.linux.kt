package com.android.xrayfa.common.core

internal actual fun loadGeoIp2CountryTestMmdb(): ByteArray? =
    AssetFiles.read("src/androidHostTest/resources/GeoIP2-Country-Test.mmdb")
