package com.vanilletee.peek.extraction

import java.net.URI
import java.util.Locale

/** Parses only a single text URL matching an existing ACTION_VIEW link filter. */
internal object SharedLink {
    private val whitespace = Regex("\\s+")

    fun fromText(text: CharSequence?): String? {
        // Do not process attachments or unbounded text from another app.
        if (text == null || text.length > 16_384) return null
        val candidates = text.toString().split(whitespace)
            .map { it.trim('<', '>', '"', '\'', '(', ')', '[', ']', '{', '}') }
            .filter { it.startsWith("https://", ignoreCase = true) ||
                it.startsWith("http://", ignoreCase = true) }
        val url = candidates.singleOrNull() ?: return null
        val platform = SupportedPlatform.fromUrl(url) ?: return null
        val uri = URI(url)
        val host = uri.host.lowercase(Locale.ROOT)
        val path = uri.path.orEmpty()
        val accepted = when (platform) {
            SupportedPlatform.TIKTOK -> when (host) {
                "tiktok.com", "www.tiktok.com" -> path.startsWith("/@")
                else -> true // Existing short/mobile link filters do not constrain paths.
            }
            SupportedPlatform.INSTAGRAM -> listOf("/reel/", "/p/", "/tv/").any(path::startsWith)
        }
        return url.takeIf { accepted }
    }
}
