package com.android.xrayfa.shared.ui.settings

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenSourceLicensesTest {

    @Test
    fun bundledLicenseResourcesExistAndMatchRepoSources() {
        val sharedDir = File(requireNotNull(System.getProperty("user.dir")))
        val repoRoot = sharedDir.parentFile
        val resourcesRoot = File(sharedDir, "src/commonMain/composeResources")

        assertTrue(BUNDLED_LICENSE_DOCUMENTS.isNotEmpty())
        BUNDLED_LICENSE_DOCUMENTS.forEach { doc ->
            val bundledFile = File(resourcesRoot, doc.resourcePath)
            assertTrue(bundledFile.isFile, "Missing bundled resource: ${bundledFile.path}")
            assertTrue(bundledFile.length() > 100, "Bundled license file is unexpectedly short: ${doc.title}")

            val repoFile =
                if (doc.title == "NOTICE") {
                    File(repoRoot, "NOTICE")
                } else {
                    File(repoRoot, "LICENSES/${bundledFile.name}")
                }
            assertTrue(repoFile.isFile, "Missing repository license file: ${repoFile.path}")
            assertEquals(
                repoFile.readText(),
                bundledFile.readText(),
                "Bundled ${doc.title} is out of sync with ${repoFile.path}",
            )
        }
    }

    @Test
    fun thirdPartyNoticesCoverCoreComplianceItems() {
        val names = THIRD_PARTY_LICENSE_NOTICES.map { it.name }
        val combinedText = THIRD_PARTY_LICENSE_NOTICES.joinToString("\n") { "${it.name} ${it.license} ${it.summary}" }

        assertTrue("AndroidLibXrayLite" in names)
        assertTrue("Xray-core" in names)
        assertTrue("hev-socks5-tunnel" in names)
        assertTrue(combinedText.contains("LGPL-3.0"))
        assertTrue(combinedText.contains("GPL-3.0"))
        assertTrue(combinedText.contains("MPL-2.0"))
        assertTrue(combinedText.contains("MaxMind"))
        assertTrue(combinedText.contains("lwIP"))
    }
}
