package com.android.xrayfa.utils

import com.android.xrayfa.common.utils.ShareLinkCleaner

object LinkUtils {
    /**
     * Cleans a proxy URL for sharing by removing security-sensitive or personal-preference parameters
     * like `allowInsecure`, `insecure`, and `skip-cert-verify`.
     */
    fun cleanUrlForSharing(url: String): String = ShareLinkCleaner.cleanUrlForSharing(url)
}
