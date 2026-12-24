package com.vanilletee.peek.extraction

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** Recognize only the HTTPS hosts advertised by the app's intent filters. */
internal enum class SupportedPlatform {
    TIKTOK, INSTAGRAM;

    companion object {
        fun fromUrl(url: String): SupportedPlatform? {
            val uri = try {
                URI(url)
            } catch (_: URISyntaxException) {
                return null
            }
            if (!uri.scheme.equals("https", ignoreCase = true) ||
                uri.rawUserInfo != null || (uri.port != -1 && uri.port != 443)
            ) return null
            return when (uri.host?.lowercase(Locale.ROOT)) {
                "tiktok.com", "www.tiktok.com", "m.tiktok.com",
                "vm.tiktok.com", "vt.tiktok.com" -> TIKTOK
                "instagram.com", "www.instagram.com" -> INSTAGRAM
                else -> null
            }
        }
    }
}
