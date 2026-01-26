package com.vanilletee.peek.extraction

import android.util.Log
import com.vanilletee.peek.data.NetworkClient
import com.vanilletee.peek.domain.VideoExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

private const val TAG = "InstagramExtractor"

/**
 * Extracts direct video/image URLs from Instagram Reels/Posts.
 *
 * Uses a simple approach: fetch Instagram's public API endpoint that returns JSON data.
 * This endpoint is used by Instagram's own embed feature and is relatively stable.
 *
 * Principles applied:
 * - KISS: Keep it simple - use Instagram's own public endpoints
 * - DRY: Reuse NetworkClient
 * - SRP: Single responsibility - extract Instagram content only
 */
class InstagramExtractor : VideoExtractor {

    override suspend fun extract(url: String): VideoExtractor.ExtractionResult = withContext(Dispatchers.IO) {
        Log.d(TAG, "Starting extraction for URL: $url")

        // Clean URL - remove query parameters and trailing slashes
        val cleanUrl = url.split("?")[0].trimEnd('/')
        Log.d(TAG, "Clean URL: $cleanUrl")

        // Extract the shortcode from URL
        val shortcode = extractShortcode(cleanUrl)
        if (shortcode == null) {
            Log.e(TAG, "Could not extract shortcode from URL")
            return@withContext VideoExtractor.ExtractionResult.Error(
                VideoExtractor.ExtractionError.ParseError("Invalid Instagram URL format")
            )
        }

        Log.d(TAG, "Extracted shortcode: $shortcode")

        // Try method 1: Instagram's public API endpoint
        try {
            val result = extractViaPublicApi(shortcode, cleanUrl)
            if (result != null) {
                Log.d(TAG, "Public API extraction succeeded")
                return@withContext result
            }
        } catch (e: Exception) {
            Log.w(TAG, "Public API extraction failed: ${e.message}", e)
        }

        // Try method 2: Embed page scraping
        try {
            val result = extractViaEmbed(cleanUrl, shortcode)
            if (result != null) {
                Log.d(TAG, "Embed extraction succeeded")
                return@withContext result
            }
        } catch (e: Exception) {
            Log.w(TAG, "Embed extraction failed: ${e.message}", e)
        }

        // Try method 3: Regular page with comprehensive scraping
        try {
            val result = extractViaRegularPage(cleanUrl, shortcode)
            if (result != null) {
                Log.d(TAG, "Regular page extraction succeeded")
                return@withContext result
            }
        } catch (e: Exception) {
            Log.w(TAG, "Regular page extraction failed: ${e.message}", e)
        }

        Log.e(TAG, "All extraction methods failed")
        return@withContext VideoExtractor.ExtractionResult.Error(
            VideoExtractor.ExtractionError.ParseError(
                "Unable to extract Instagram content. The content may be private or unavailable."
            )
        )
    }

    /**
     * Extracts shortcode from Instagram URL.
     * Supports /p/, /reel/, and /tv/ formats.
     */
    private fun extractShortcode(url: String): String? {
        val patterns = listOf(
            Regex("""/p/([A-Za-z0-9_-]+)"""),
            Regex("""/reel/([A-Za-z0-9_-]+)"""),
            Regex("""/tv/([A-Za-z0-9_-]+)""")
        )

        for (pattern in patterns) {
            val match = pattern.find(url)
            if (match != null) {
                return match.groupValues[1]
            }
        }

        return null
    }

    /**
     * Uses Instagram's public API endpoint.
     * This is the endpoint Instagram uses for their oEmbed and public features.
     */
    private fun extractViaPublicApi(shortcode: String, originalUrl: String): VideoExtractor.ExtractionResult? {
        // Instagram's public GraphQL-like endpoint
        val apiUrl = "https://www.instagram.com/p/$shortcode/?__a=1&__d=dis"

        Log.d(TAG, "Requesting public API: $apiUrl")

        val request = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .header("Accept", "application/json")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Sec-Fetch-Dest", "empty")
            .header("Sec-Fetch-Mode", "cors")
            .header("Sec-Fetch-Site", "same-origin")
            .build()

        NetworkClient.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.e(TAG, "Public API HTTP error: ${response.code}")
                return null
            }

            val body = response.body?.string()
            if (body.isNullOrEmpty()) {
                Log.e(TAG, "Empty response body")
                return null
            }

            Log.d(TAG, "Response received, length: ${body.length}")

            try {
                val json = JSONObject(body)
                return parseInstagramJson(json, shortcode)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse JSON response", e)
                return null
            }
        }
    }

    /**
     * Extracts media by requesting Instagram's embed page.
     * The embed page contains structured data we can parse.
     */
    private fun extractViaEmbed(originalUrl: String, shortcode: String): VideoExtractor.ExtractionResult? {
        val embedUrl = "${originalUrl}/embed/captioned/"
        Log.d(TAG, "Requesting embed page: $embedUrl")

        val request = Request.Builder()
            .url(embedUrl)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()

        NetworkClient.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.e(TAG, "Embed HTTP error: ${response.code}")
                return null
            }

            val html = response.body?.string()
            if (html.isNullOrEmpty()) {
                return null
            }

            Log.d(TAG, "Embed page received, length: ${html.length}")

            // First, try to extract from script tags with type="application/json"
            val scriptJsonPattern = Regex("""<script type="application/json"[^>]*>(.+?)</script>""", RegexOption.DOT_MATCHES_ALL)
            for (scriptMatch in scriptJsonPattern.findAll(html)) {
                try {
                    val jsonStr = scriptMatch.groupValues[1]
                    Log.d(TAG, "Found JSON script tag, parsing...")

                    val json = JSONObject(jsonStr)
                    val result = parseInstagramJson(json, shortcode)
                    if (result != null) {
                        Log.d(TAG, "Successfully extracted from JSON script tag in embed")
                        return result
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to parse JSON script tag: ${e.message}")
                }
            }

            // Try multiple patterns to find video URL
            val videoPatterns = listOf(
                Regex(""""video_url":"([^"]+)""""),
                Regex(""""videoUrl":"([^"]+)""""),
                Regex("""video_url\\?":\\?"([^"]+)""""),
                Regex("""<meta property="og:video" content="([^"]+)""""),
                Regex("""<meta property="og:video:secure_url" content="([^"]+)""""),
                Regex("""contentUrl":\s*"([^"]+\.mp4[^"]*)""""),
                Regex("""playback_url":"([^"]+)""""),
                Regex(""""video_versions":\s*\[.*?"url":\s*"([^"]+)"""", RegexOption.DOT_MATCHES_ALL),
                Regex(""""VideoUrl":"([^"]+)"""")
            )

            for (pattern in videoPatterns) {
                val videoMatch = pattern.find(html)
                if (videoMatch != null) {
                    val videoUrl = videoMatch.groupValues[1]
                        .replace("\\/", "/")
                        .replace("\\u0026", "&")
                        .replace("&amp;", "&")

                    if (videoUrl.contains("http") && (videoUrl.contains("instagram") || videoUrl.contains("fbcdn"))) {
                        Log.d(TAG, "Found video URL in embed page using pattern: ${pattern.pattern.take(50)}")

                        return VideoExtractor.ExtractionResult.Success(
                            VideoExtractor.VideoResult(
                                videoUrl = videoUrl,
                                videoId = shortcode,
                                title = null,
                                authorName = null,
                                fallbackUrls = emptyList(),
                                isPhotoSlideshow = false
                            )
                        )
                    }
                }
            }

            // Look for image URLs (for posts with images)
            val imagePatterns = listOf(
                Regex(""""display_url":"([^"]+)""""),
                Regex(""""displayUrl":"([^"]+)""""),
                Regex("""<meta property="og:image" content="([^"]+)""""),
                Regex("""display_url\\?":\\?"([^"]+)"""")
            )

            val imageUrls = mutableSetOf<String>()
            for (pattern in imagePatterns) {
                val matches = pattern.findAll(html).take(10)
                for (match in matches) {
                    val imageUrl = match.groupValues[1]
                        .replace("\\/", "/")
                        .replace("\\u0026", "&")
                        .replace("&amp;", "&")

                    if (imageUrl.contains("http") && (imageUrl.contains("instagram") || imageUrl.contains("fbcdn"))) {
                        imageUrls.add(imageUrl)
                    }
                }
            }

            if (imageUrls.isNotEmpty()) {
                Log.d(TAG, "Found ${imageUrls.size} images in embed page")

                return VideoExtractor.ExtractionResult.PhotoSlideshow(
                    VideoExtractor.PhotoSlideshowData(
                        videoId = shortcode,
                        title = null,
                        authorName = null,
                        imageUrls = imageUrls.toList(),
                        musicUrl = null
                    )
                )
            }

            // Final fallback: Look for any Instagram CDN video URLs
            Log.d(TAG, "Trying final CDN URL extraction from embed page")
            val cdnVideoPattern = Regex("""(https://[^"'\s]+\.cdninstagram\.com/[^"'\s]+\.(mp4|mov)[^"'\s]*)""")
            val cdnMatch = cdnVideoPattern.find(html)

            if (cdnMatch != null) {
                val videoUrl = cdnMatch.groupValues[1]
                    .replace("&amp;", "&")

                Log.d(TAG, "Found video via CDN URL extraction")

                return VideoExtractor.ExtractionResult.Success(
                    VideoExtractor.VideoResult(
                        videoUrl = videoUrl,
                        videoId = shortcode,
                        title = null,
                        authorName = null,
                        fallbackUrls = emptyList(),
                        isPhotoSlideshow = false
                    )
                )
            }

            // Debug: Look for script tags and their types
            val scriptTagPattern = Regex("""<script[^>]*type="([^"]*)"[^>]*>""")
            val scriptTypes = scriptTagPattern.findAll(html).map { it.groupValues[1] }.take(10).toList()
            Log.d(TAG, "Found script tag types: ${scriptTypes.joinToString(", ")}")

            // Log more of the HTML to help debug
            val htmlPreview = html.take(1000)
            Log.w(TAG, "No media found in embed page. HTML preview: $htmlPreview")

            // Try to find any video-related strings in the HTML
            if (html.contains("video_url") || html.contains("videoUrl")) {
                val videoIndex = html.indexOf("video_url")
                if (videoIndex != -1) {
                    val snippet = html.substring(maxOf(0, videoIndex - 100), minOf(html.length, videoIndex + 200))
                    Log.d(TAG, "Found 'video_url' at position $videoIndex: $snippet")
                }
            }
            return null
        }
    }

    /**
     * Extracts media from regular Instagram page.
     * Uses comprehensive pattern matching on the full page HTML.
     */
    private fun extractViaRegularPage(originalUrl: String, shortcode: String): VideoExtractor.ExtractionResult? {
        Log.d(TAG, "Requesting regular Instagram page: $originalUrl")

        val request = Request.Builder()
            .url(originalUrl)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Sec-Fetch-Dest", "document")
            .header("Sec-Fetch-Mode", "navigate")
            .header("Sec-Fetch-Site", "none")
            .header("Sec-Fetch-User", "?1")
            .build()

        NetworkClient.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.e(TAG, "Regular page HTTP error: ${response.code}")
                return null
            }

            val html = response.body?.string()
            if (html.isNullOrEmpty()) {
                return null
            }

            Log.d(TAG, "Regular page received, length: ${html.length}")

            // Try to extract from all script tags with type="application/json"
            val scriptJsonPattern = Regex("""<script type="application/json"[^>]*>(.+?)</script>""", RegexOption.DOT_MATCHES_ALL)
            for (scriptMatch in scriptJsonPattern.findAll(html)) {
                try {
                    val jsonStr = scriptMatch.groupValues[1]
                    Log.d(TAG, "Found JSON script tag in regular page, parsing...")

                    val json = JSONObject(jsonStr)
                    val result = parseInstagramJson(json, shortcode)
                    if (result != null) {
                        Log.d(TAG, "Successfully extracted from JSON script tag")
                        return result
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to parse JSON script tag: ${e.message}")
                }
            }

            // Try to extract from script tags containing LD+JSON
            val ldJsonPattern = Regex("""<script type="application/ld\+json">(.+?)</script>""", RegexOption.DOT_MATCHES_ALL)
            val ldJsonMatch = ldJsonPattern.find(html)

            if (ldJsonMatch != null) {
                try {
                    val jsonStr = ldJsonMatch.groupValues[1]
                    val json = JSONObject(jsonStr)

                    val videoUrl = json.optString("videoUrl")
                    if (videoUrl.isNotEmpty() && videoUrl != "null") {
                        Log.d(TAG, "Found video via LD+JSON in regular page")

                        return VideoExtractor.ExtractionResult.Success(
                            VideoExtractor.VideoResult(
                                videoUrl = videoUrl,
                                videoId = shortcode,
                                title = json.optString("caption").takeIf { it.isNotEmpty() },
                                authorName = json.optJSONObject("author")?.optString("name"),
                                fallbackUrls = emptyList(),
                                isPhotoSlideshow = false
                            )
                        )
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to parse LD+JSON from regular page", e)
                }
            }

            // Try to extract window._sharedData or window.__additionalDataLoaded
            val sharedDataPattern = Regex("""window\._sharedData\s*=\s*(\{.+?\});""", RegexOption.DOT_MATCHES_ALL)
            val sharedDataMatch = sharedDataPattern.find(html)
            if (sharedDataMatch != null) {
                try {
                    val jsonStr = sharedDataMatch.groupValues[1]
                    Log.d(TAG, "Found window._sharedData, parsing...")
                    val json = JSONObject(jsonStr)
                    val result = parseInstagramJson(json, shortcode)
                    if (result != null) {
                        Log.d(TAG, "Successfully extracted from window._sharedData")
                        return result
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to parse window._sharedData: ${e.message}")
                }
            }

            // Comprehensive video URL patterns
            val videoPatterns = listOf(
                Regex(""""video_url":"([^"]+)""""),
                Regex(""""videoUrl":"([^"]+)""""),
                Regex("""video_url\\?":\\?"([^"]+)""""),
                Regex("""playback_url":"([^"]+)""""),
                Regex(""""src":"([^"]+\.mp4[^"]*)""""),
                Regex("""<video[^>]+src="([^"]+)""""),
                Regex(""""video_versions":\s*\[.*?"url":\s*"([^"]+)"""", RegexOption.DOT_MATCHES_ALL),
                Regex(""""VideoUrl":"([^"]+)"""")
            )

            for (pattern in videoPatterns) {
                val videoMatch = pattern.find(html)
                if (videoMatch != null) {
                    val videoUrl = videoMatch.groupValues[1]
                        .replace("\\/", "/")
                        .replace("\\u0026", "&")
                        .replace("&amp;", "&")

                    if (videoUrl.contains("http") && (videoUrl.contains("instagram") || videoUrl.contains("fbcdn"))) {
                        Log.d(TAG, "Found video URL in regular page using pattern: ${pattern.pattern.take(50)}")

                        return VideoExtractor.ExtractionResult.Success(
                            VideoExtractor.VideoResult(
                                videoUrl = videoUrl,
                                videoId = shortcode,
                                title = null,
                                authorName = null,
                                fallbackUrls = emptyList(),
                                isPhotoSlideshow = false
                            )
                        )
                    }
                }
            }

            // Look for images
            val imagePatterns = listOf(
                Regex(""""display_url":"([^"]+)""""),
                Regex(""""displayUrl":"([^"]+)""""),
                Regex("""display_url\\?":\\?"([^"]+)"""")
            )

            val imageUrls = mutableSetOf<String>()
            for (pattern in imagePatterns) {
                val matches = pattern.findAll(html).take(10)
                for (match in matches) {
                    val imageUrl = match.groupValues[1]
                        .replace("\\/", "/")
                        .replace("\\u0026", "&")
                        .replace("&amp;", "&")

                    if (imageUrl.contains("http") && (imageUrl.contains("instagram") || imageUrl.contains("fbcdn"))) {
                        imageUrls.add(imageUrl)
                    }
                }
            }

            if (imageUrls.isNotEmpty()) {
                Log.d(TAG, "Found ${imageUrls.size} images in regular page")

                return VideoExtractor.ExtractionResult.PhotoSlideshow(
                    VideoExtractor.PhotoSlideshowData(
                        videoId = shortcode,
                        title = null,
                        authorName = null,
                        imageUrls = imageUrls.toList(),
                        musicUrl = null
                    )
                )
            }

            // Final fallback: Direct CDN URL extraction
            Log.d(TAG, "Trying final CDN URL extraction from regular page")
            val cdnVideoPattern = Regex("""(https://[^"'\s]+\.cdninstagram\.com/[^"'\s]+\.(mp4|mov)[^"'\s]*)""")
            val cdnMatch = cdnVideoPattern.find(html)

            if (cdnMatch != null) {
                val videoUrl = cdnMatch.groupValues[1]
                    .replace("&amp;", "&")

                Log.d(TAG, "Found video via CDN URL extraction from regular page")

                return VideoExtractor.ExtractionResult.Success(
                    VideoExtractor.VideoResult(
                        videoUrl = videoUrl,
                        videoId = shortcode,
                        title = null,
                        authorName = null,
                        fallbackUrls = emptyList(),
                        isPhotoSlideshow = false
                    )
                )
            }

            // Debug: Look for script tags and their types
            val scriptTagPattern = Regex("""<script[^>]*type="([^"]*)"[^>]*>""")
            val scriptTypes = scriptTagPattern.findAll(html).map { it.groupValues[1] }.take(10).toList()
            Log.d(TAG, "Found script tag types in regular page: ${scriptTypes.joinToString(", ")}")

            Log.w(TAG, "No media found in regular page")
            return null
        }
    }

    /**
     * Parses Instagram's JSON response to extract media information.
     */
    private fun parseInstagramJson(json: JSONObject, shortcode: String): VideoExtractor.ExtractionResult? {
        try {
            Log.d(TAG, "Parsing JSON with top-level keys: ${json.keys().asSequence().take(10).toList()}")

            // Try multiple JSON structure paths that Instagram uses

            // Path 1: items array
            val items = json.optJSONArray("items")
            if (items != null && items.length() > 0) {
                Log.d(TAG, "Found items array with ${items.length()} items")
                val media = items.getJSONObject(0)
                return parseMediaNode(media, shortcode)
            }

            // Path 2: graphql.shortcode_media
            val graphql = json.optJSONObject("graphql")
            if (graphql != null) {
                val media = graphql.optJSONObject("shortcode_media")
                if (media != null) {
                    Log.d(TAG, "Found media in graphql.shortcode_media")
                    return parseMediaNode(media, shortcode)
                }
            }

            // Path 3: data (newer API format)
            val data = json.optJSONObject("data")
            if (data != null) {
                // Try xdt_shortcode_media
                val xdtMedia = data.optJSONObject("xdt_shortcode_media")
                if (xdtMedia != null) {
                    Log.d(TAG, "Found media in data.xdt_shortcode_media")
                    return parseMediaNode(xdtMedia, shortcode)
                }

                // Try shortcode_media
                val shortcodeMedia = data.optJSONObject("shortcode_media")
                if (shortcodeMedia != null) {
                    Log.d(TAG, "Found media in data.shortcode_media")
                    return parseMediaNode(shortcodeMedia, shortcode)
                }
            }

            // Path 4: require (embedded JS format)
            val require = json.optJSONArray("require")
            if (require != null) {
                Log.d(TAG, "Found require array, searching for media data")
                for (i in 0 until require.length()) {
                    val item = require.optJSONArray(i)
                    if (item != null) {
                        // Recursively search for media in nested structures
                        for (j in 0 until item.length()) {
                            val subItem = item.opt(j)
                            if (subItem is JSONObject) {
                                val result = searchForMediaInJson(subItem, shortcode)
                                if (result != null) {
                                    return result
                                }
                            }
                        }
                    }
                }
            }

            // Path 5: Direct media object at root (some embed formats)
            if (json.has("video_url") || json.has("display_url")) {
                Log.d(TAG, "Found media data at JSON root")
                return parseMediaNode(json, shortcode)
            }

            // Path 6: entry_data (older page format)
            val entryData = json.optJSONObject("entry_data")
            if (entryData != null) {
                // Try PostPage
                val postPage = entryData.optJSONArray("PostPage")
                if (postPage != null && postPage.length() > 0) {
                    val page = postPage.getJSONObject(0)
                    val graphqlData = page.optJSONObject("graphql")
                    if (graphqlData != null) {
                        val media = graphqlData.optJSONObject("shortcode_media")
                        if (media != null) {
                            Log.d(TAG, "Found media in entry_data.PostPage")
                            return parseMediaNode(media, shortcode)
                        }
                    }
                }
            }

            Log.w(TAG, "Could not find media data in any known JSON structure path")
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing Instagram JSON", e)
        }

        return null
    }

    /**
     * Recursively searches for media data in nested JSON structures.
     */
    private fun searchForMediaInJson(json: JSONObject, shortcode: String): VideoExtractor.ExtractionResult? {
        try {
            // Check if this object has media data
            if (json.has("video_url") || json.has("display_url")) {
                return parseMediaNode(json, shortcode)
            }

            // Look for common Instagram media containers
            val mediaKeys = listOf("media", "shortcode_media", "xdt_shortcode_media", "node")
            for (key in mediaKeys) {
                val mediaObj = json.optJSONObject(key)
                if (mediaObj != null) {
                    val result = parseMediaNode(mediaObj, shortcode)
                    if (result != null) {
                        return result
                    }
                }
            }

            // Recursively search nested objects
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = json.opt(key)

                if (value is JSONObject) {
                    val result = searchForMediaInJson(value, shortcode)
                    if (result != null) {
                        return result
                    }
                }
            }
        } catch (e: Exception) {
            // Ignore errors in recursive search
        }

        return null
    }

    /**
     * Parses a media node from Instagram's JSON structure.
     */
    private fun parseMediaNode(media: JSONObject, shortcode: String): VideoExtractor.ExtractionResult? {
        // Check if it's a video - try multiple field names
        val isVideo = media.optBoolean("is_video", false) ||
                      media.has("video_url") ||
                      media.has("video_versions")

        if (isVideo) {
            // Try multiple video URL field names
            var videoUrl = media.optString("video_url")

            // Try video_versions array (newer format)
            if (videoUrl.isEmpty() || videoUrl == "null") {
                val videoVersions = media.optJSONArray("video_versions")
                if (videoVersions != null && videoVersions.length() > 0) {
                    val firstVersion = videoVersions.getJSONObject(0)
                    videoUrl = firstVersion.optString("url")
                    Log.d(TAG, "Found video URL in video_versions array")
                }
            }

            // Try playback_url
            if (videoUrl.isEmpty() || videoUrl == "null") {
                videoUrl = media.optString("playback_url")
            }

            if (videoUrl.isNotEmpty() && videoUrl != "null") {
                Log.d(TAG, "Found video in media node with URL: ${videoUrl.take(100)}")

                // Look for caption - try multiple paths
                val caption = try {
                    // Path 1: edge_media_to_caption
                    media.optJSONObject("edge_media_to_caption")
                        ?.optJSONArray("edges")
                        ?.optJSONObject(0)
                        ?.optJSONObject("node")
                        ?.optString("text")
                        ?: // Path 2: caption object
                        media.optJSONObject("caption")?.optString("text")
                        ?: // Path 3: caption string
                        media.optString("caption")?.takeIf { it.isNotEmpty() && it != "null" }
                } catch (e: Exception) {
                    null
                }

                // Look for username - try multiple paths
                val username = try {
                    // Path 1: owner.username
                    media.optJSONObject("owner")?.optString("username")
                        ?: // Path 2: user.username
                        media.optJSONObject("user")?.optString("username")
                        ?: // Path 3: username string
                        media.optString("username")?.takeIf { it.isNotEmpty() && it != "null" }
                } catch (e: Exception) {
                    null
                }

                return VideoExtractor.ExtractionResult.Success(
                    VideoExtractor.VideoResult(
                        videoUrl = videoUrl,
                        videoId = shortcode,
                        title = caption?.takeIf { it.isNotEmpty() },
                        authorName = username?.takeIf { it.isNotEmpty() },
                        fallbackUrls = emptyList(),
                        isPhotoSlideshow = false
                    )
                )
            }
        }

        // Check for carousel (multiple images/videos)
        val carousel = media.optJSONObject("edge_sidecar_to_children")
        if (carousel != null) {
            val edges = carousel.optJSONArray("edges")
            if (edges != null && edges.length() > 0) {
                val imageUrls = mutableListOf<String>()

                for (i in 0 until edges.length()) {
                    val node = edges.optJSONObject(i)?.optJSONObject("node")
                    val displayUrl = node?.optString("display_url")
                    if (!displayUrl.isNullOrEmpty()) {
                        imageUrls.add(displayUrl)
                    }
                }

                if (imageUrls.isNotEmpty()) {
                    Log.d(TAG, "Found carousel with ${imageUrls.size} items")

                    val caption = try {
                        media.optJSONObject("edge_media_to_caption")
                            ?.optJSONArray("edges")
                            ?.optJSONObject(0)
                            ?.optJSONObject("node")
                            ?.optString("text")
                    } catch (e: Exception) {
                        null
                    }

                    val username = try {
                        media.optJSONObject("owner")?.optString("username")
                    } catch (e: Exception) {
                        null
                    }

                    return VideoExtractor.ExtractionResult.PhotoSlideshow(
                        VideoExtractor.PhotoSlideshowData(
                            videoId = shortcode,
                            title = caption?.takeIf { it.isNotEmpty() },
                            authorName = username?.takeIf { it.isNotEmpty() },
                            imageUrls = imageUrls,
                            musicUrl = null
                        )
                    )
                }
            }
        }

        // Single image post
        val displayUrl = media.optString("display_url")
        if (displayUrl.isNotEmpty() && displayUrl != "null") {
            Log.d(TAG, "Found single image")

            val caption = try {
                media.optJSONObject("edge_media_to_caption")
                    ?.optJSONArray("edges")
                    ?.optJSONObject(0)
                    ?.optJSONObject("node")
                    ?.optString("text")
            } catch (e: Exception) {
                null
            }

            val username = try {
                media.optJSONObject("owner")?.optString("username")
            } catch (e: Exception) {
                null
            }

            return VideoExtractor.ExtractionResult.PhotoSlideshow(
                VideoExtractor.PhotoSlideshowData(
                    videoId = shortcode,
                    title = caption?.takeIf { it.isNotEmpty() },
                    authorName = username?.takeIf { it.isNotEmpty() },
                    imageUrls = listOf(displayUrl),
                    musicUrl = null
                )
            )
        }

        return null
    }
}
