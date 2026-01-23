package com.vanilletee.peek.extraction

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Extracts direct video URLs from TikTok links using multiple methods.
 * Primary: TikWM API (no captcha)
 * Fallback: Returns NeedWebView to let user solve captcha in browser
 */
class TikTokExtractor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    data class VideoResult(
        val videoUrl: String,
        val videoId: String,
        val title: String? = null,
        val authorName: String? = null,
        val fallbackUrls: List<String> = emptyList(),
        val isPhotoSlideshow: Boolean = false // True if this is a photo TikTok, not video
    )

    /**
     * Data class for photo slideshow TikToks
     */
    data class PhotoSlideshowData(
        val videoId: String,
        val title: String? = null,
        val authorName: String? = null,
        val imageUrls: List<String>,
        val musicUrl: String? = null
    )

    sealed class ExtractionResult {
        data class Success(val video: VideoResult) : ExtractionResult()
        data class NeedWebView(val url: String) : ExtractionResult()
        data class PhotoSlideshow(val data: PhotoSlideshowData) : ExtractionResult() // Photo TikToks with image URLs
        data class Error(val error: ExtractionError) : ExtractionResult()
    }

    sealed class ExtractionError : Exception() {
        data object VideoDeleted : ExtractionError()
        data object VideoPrivate : ExtractionError()
        data object VideoNotFound : ExtractionError()
        data class NetworkError(override val message: String) : ExtractionError()
        data class ParseError(override val message: String) : ExtractionError()
    }

    /**
     * Extracts video URL from any TikTok link.
     * Returns PhotoSlideshow for photo TikToks with actual image URLs.
     * Returns NeedWebView if all API methods fail (user needs to solve captcha).
     */
    suspend fun extract(tiktokUrl: String): ExtractionResult = withContext(Dispatchers.IO) {
        // Resolve short URLs first
        val resolvedUrl = try {
            if (isShortUrl(tiktokUrl)) resolveShortUrl(tiktokUrl) else tiktokUrl
        } catch (e: Exception) {
            tiktokUrl // Use original if resolution fails
        }

        // Method 1: Try TikWM API (most reliable, no captcha)
        try {
            val result = extractViaTikWm(resolvedUrl)
            if (result != null) {
                return@withContext result
            }
        } catch (e: Exception) {
            // Continue to next method
        }

        // Method 2: Try direct scraping with bot User-Agent
        try {
            val result = extractViaScraping(resolvedUrl)
            return@withContext ExtractionResult.Success(result)
        } catch (e: ExtractionError.VideoDeleted) {
            return@withContext ExtractionResult.Error(e)
        } catch (e: ExtractionError.VideoPrivate) {
            return@withContext ExtractionResult.Error(e)
        } catch (e: ExtractionError.VideoNotFound) {
            return@withContext ExtractionResult.Error(e)
        } catch (e: Exception) {
            // Likely captcha or parse error - fall through to WebView
        }

        // Fallback: Need WebView for user to solve captcha
        ExtractionResult.NeedWebView(resolvedUrl)
    }

    private fun isShortUrl(url: String): Boolean {
        return url.contains("vm.tiktok") || url.contains("vt.tiktok")
    }

    private fun resolveShortUrl(shortUrl: String): String {
        val request = Request.Builder()
            .url(shortUrl)
            .header("User-Agent", USER_AGENT_BOT)
            .build()

        client.newCall(request).execute().use { response ->
            return response.request.url.toString()
        }
    }

    // ==================== TikWM API Method ====================

    private fun extractViaTikWm(tiktokUrl: String): ExtractionResult? {
        val encodedUrl = URLEncoder.encode(tiktokUrl, "UTF-8")
        val apiUrl = "https://www.tikwm.com/api/?url=$encodedUrl&hd=1"

        val request = Request.Builder()
            .url(apiUrl)
            .header("User-Agent", USER_AGENT_BOT)
            .header("Accept", "application/json")
            .header("Referer", "https://www.tikwm.com/")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null

            val body = response.body?.string() ?: return null
            val json = JSONObject(body)

            if (json.optInt("code") != 0) return null

            val data = json.optJSONObject("data") ?: return null
            
            // Check if this is a photo slideshow (has images array)
            val images = data.optJSONArray("images")
            if (images != null && images.length() > 0) {
                // Extract all image URLs
                val imageUrls = mutableListOf<String>()
                for (i in 0 until images.length()) {
                    images.optString(i)?.takeIf { it.isNotEmpty() }?.let {
                        imageUrls.add(it)
                    }
                }
                
                if (imageUrls.isNotEmpty()) {
                    val author = data.optJSONObject("author")
                    val musicUrl = data.optString("music").takeIf { it.isNotEmpty() }
                    
                    return ExtractionResult.PhotoSlideshow(
                        PhotoSlideshowData(
                            videoId = data.optString("id"),
                            title = data.optString("title").takeIf { it.isNotEmpty() },
                            authorName = author?.optString("nickname"),
                            imageUrls = imageUrls,
                            musicUrl = musicUrl
                        )
                    )
                }
            }

            // It's a video - collect all available video URLs for fallback
            // hdplay = HD no watermark (sometimes audio-only)
            // play = SD no watermark (sometimes audio-only)  
            // wmplay = with watermark (always has video)
            val hdplay = data.optString("hdplay").takeIf { it.isNotEmpty() }
            val play = data.optString("play").takeIf { it.isNotEmpty() }
            val wmplay = data.optString("wmplay").takeIf { it.isNotEmpty() }
            
            // Primary URL: prefer HD, then SD
            val videoUrl = hdplay ?: play ?: wmplay ?: return null
            
            // Build fallback list (excluding primary, prioritizing quality)
            val fallbacks = listOfNotNull(hdplay, play, wmplay)
                .filter { it != videoUrl }
                .distinct()

            val author = data.optJSONObject("author")

            return ExtractionResult.Success(
                VideoResult(
                    videoUrl = videoUrl,
                    videoId = data.optString("id"),
                    title = data.optString("title").takeIf { it.isNotEmpty() },
                    authorName = author?.optString("nickname"),
                    fallbackUrls = fallbacks,
                    isPhotoSlideshow = false
                )
            )
        }
    }

    // ==================== Direct Scraping Method ====================

    private fun extractViaScraping(url: String): VideoResult {
        val html = fetchWebpage(url)
        checkForErrors(html)
        return extractVideoData(html)
    }

    private fun fetchWebpage(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT_BOT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.5")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ExtractionError.NetworkError("HTTP ${response.code}")
            }
            return response.body?.string()
                ?: throw ExtractionError.ParseError("Empty response")
        }
    }

    private fun checkForErrors(html: String) {
        if (html.contains("\"statusMsg\":\"status_deleted") ||
            html.contains("\"statusMsg\":\"item doesn't exist") ||
            html.contains("status_audit_not_pass")
        ) {
            throw ExtractionError.VideoDeleted
        }

        if (html.contains("\"statusMsg\":\"status_self_see") ||
            html.contains("\"privateItem\":true")
        ) {
            throw ExtractionError.VideoPrivate
        }

        if (html.contains("verify-wrap") || html.contains("captcha")) {
            throw ExtractionError.ParseError("Captcha required")
        }

        if (html.contains("\"canonical\":\"https:\\u002F\\u002Fwww.tiktok.com\\u002Fexplore\"")) {
            throw ExtractionError.VideoNotFound
        }
    }

    private fun extractVideoData(html: String): VideoResult {
        extractUniversalData(html)?.let { return it }
        extractSigiState(html)?.let { return it }
        return extractWithRegex(html)
    }

    private fun extractUniversalData(html: String): VideoResult? {
        val regex = """<script[^>]+id="__UNIVERSAL_DATA_FOR_REHYDRATION__"[^>]*>(.+?)</script>""".toRegex()
        val json = regex.find(html)?.groupValues?.get(1) ?: return null

        return try {
            val root = JSONObject(json)
            val defaultScope = root.optJSONObject("__DEFAULT_SCOPE__") ?: return null
            val videoDetail = defaultScope.optJSONObject("webapp.video-detail") ?: return null
            val itemStruct = videoDetail.optJSONObject("itemInfo")?.optJSONObject("itemStruct")
                ?: return null

            val video = itemStruct.optJSONObject("video") ?: return null
            val videoUrl = video.optString("playAddr")
                .ifEmpty { video.optString("downloadAddr") }
                .decodeUnicode()

            if (videoUrl.isEmpty()) return null

            VideoResult(
                videoUrl = videoUrl,
                videoId = itemStruct.optString("id"),
                title = itemStruct.optString("desc").takeIf { it.isNotEmpty() },
                authorName = itemStruct.optJSONObject("author")?.optString("uniqueId")
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun extractSigiState(html: String): VideoResult? {
        val regex = """<script[^>]+id="(?:SIGI_STATE|sigi-persisted-data)"[^>]*>(.+?)</script>""".toRegex()
        val json = regex.find(html)?.groupValues?.get(1) ?: return null

        return try {
            val root = JSONObject(json)
            val itemModule = root.optJSONObject("ItemModule") ?: return null
            val videoId = itemModule.keys().asSequence().firstOrNull() ?: return null
            val item = itemModule.optJSONObject(videoId) ?: return null
            val video = item.optJSONObject("video") ?: return null

            val videoUrl = video.optString("playAddr")
                .ifEmpty { video.optString("downloadAddr") }
                .decodeUnicode()

            if (videoUrl.isEmpty()) return null

            VideoResult(
                videoUrl = videoUrl,
                videoId = videoId,
                title = item.optString("desc").takeIf { it.isNotEmpty() },
                authorName = item.optJSONObject("author")?.optString("uniqueId")
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun extractWithRegex(html: String): VideoResult {
        val videoUrl = extractPlayAddr(html)
            ?: extractDownloadAddr(html)
            ?: throw ExtractionError.ParseError("Could not find video URL")

        val videoId = extractVideoId(html) ?: "unknown"

        return VideoResult(videoUrl = videoUrl, videoId = videoId)
    }

    private fun extractPlayAddr(html: String): String? {
        if (!html.contains("\"playAddr\"")) return null
        return try {
            html.substringAfter("\"playAddr\"")
                .substringAfter("\"")
                .substringBefore("\"")
                .decodeUnicode()
                .takeIf { it.startsWith("http") }
        } catch (e: Exception) {
            null
        }
    }

    private fun extractDownloadAddr(html: String): String? {
        if (!html.contains("\"downloadAddr\"")) return null
        return try {
            html.substringAfter("\"downloadAddr\"")
                .substringAfter("\"")
                .substringBefore("\"")
                .decodeUnicode()
                .takeIf { it.startsWith("http") }
        } catch (e: Exception) {
            null
        }
    }

    private fun extractVideoId(html: String): String? {
        val regex = """/video/(\d+)""".toRegex()
        return regex.find(html)?.groupValues?.get(1)
    }

    private fun String.decodeUnicode(): String {
        return this
            .replace("\\u002F", "/")
            .replace("\\u0026", "&")
            .replace("\\u003C", "<")
            .replace("\\u003E", ">")
    }

    companion object {
        private const val USER_AGENT_BOT = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"

        /** Headers required for video playback in ExoPlayer */
        val VIDEO_HEADERS = mapOf(
            "Referer" to "https://www.tiktok.com/",
            "User-Agent" to "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        )
    }
}
