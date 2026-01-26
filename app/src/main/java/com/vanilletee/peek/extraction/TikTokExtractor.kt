package com.vanilletee.peek.extraction

import android.util.Log
import com.vanilletee.peek.data.NetworkClient
import com.vanilletee.peek.domain.VideoExtractor
import com.vanilletee.peek.utils.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

private const val TAG = "TikTokExtractor"

/**
 * Extracts direct video URLs from TikTok links using the TikWM API.
 *
 * This extractor handles both standard TikTok URLs and short URLs (vm.tiktok, vt.tiktok).
 * It automatically resolves short URLs before extraction and supports both regular videos
 * and photo slideshows with music.
 *
 * Extraction Process:
 * 1. Detect and resolve short URLs if present
 * 2. Query TikWM API with the resolved URL
 * 3. Parse JSON response to extract video URLs or photo slideshow data
 * 4. Return structured result with fallback URLs when available
 *
 * Principles applied:
 * - SRP: Focuses solely on TikTok extraction logic
 * - DRY: Uses shared NetworkClient and Constants
 * - Fail Fast: Returns errors immediately on failure
 * - Abstraction: Implements VideoExtractor interface
 *
 * @see VideoExtractor for the extraction contract
 * @see NetworkClient for HTTP client configuration
 */
class TikTokExtractor : VideoExtractor {

    /**
     * Extracts video or photo slideshow data from a TikTok URL.
     *
     * Handles the complete extraction flow including short URL resolution
     * and API querying. Supports both video content and photo slideshows.
     *
     * @param url The TikTok URL to extract from (supports short and long URLs)
     * @return ExtractionResult containing Success, PhotoSlideshow, or Error
     */
    override suspend fun extract(url: String): VideoExtractor.ExtractionResult = withContext(Dispatchers.IO) {
        Log.d(TAG, "Starting extraction for URL: $url")

        val resolvedUrl = resolveUrlIfNeeded(url)

        return@withContext extractViaTikWmApi(resolvedUrl)
    }

    /**
     * Resolves short URLs to their full TikTok URL equivalents.
     *
     * Short URLs (vm.tiktok.com, vt.tiktok.com) redirect to full URLs.
     * This method follows the redirect and returns the final URL.
     *
     * @param url The URL to resolve
     * @return The resolved URL, or original URL if resolution fails or URL is not short
     */
    private fun resolveUrlIfNeeded(url: String): String {
        if (!isShortUrl(url)) {
            return url
        }

        return try {
            Log.d(TAG, "Resolving short URL: $url")
            resolveShortUrl(url).also {
                Log.d(TAG, "Resolved to: $it")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Short URL resolution failed, using original URL", e)
            url
        }
    }

    /**
     * Checks if the URL is a TikTok short URL.
     *
     * @param url The URL to check
     * @return true if URL is a short format (vm.tiktok or vt.tiktok), false otherwise
     */
    private fun isShortUrl(url: String): Boolean {
        return url.contains(Constants.Platforms.TIKTOK_SHORT_VM) ||
               url.contains(Constants.Platforms.TIKTOK_SHORT_VT)
    }

    /**
     * Resolves a short URL by following HTTP redirects.
     *
     * @param shortUrl The short URL to resolve
     * @return The final redirected URL
     * @throws Exception if HTTP request fails
     */
    private fun resolveShortUrl(shortUrl: String): String {
        val request = Request.Builder()
            .url(shortUrl)
            .header(Constants.Headers.USER_AGENT, NetworkClient.USER_AGENT_BOT)
            .build()

        NetworkClient.client.newCall(request).execute().use { response ->
            return response.request.url.toString()
        }
    }

    /**
     * Extracts content using the TikWM API.
     *
     * TikWM API provides:
     * - HD video URLs when available
     * - Multiple quality fallback URLs
     * - Photo slideshow data with music
     * - Metadata (title, author, ID)
     *
     * @param tiktokUrl The TikTok URL to extract
     * @return ExtractionResult with parsed data or error
     */
    private fun extractViaTikWmApi(tiktokUrl: String): VideoExtractor.ExtractionResult {
        val encodedUrl = URLEncoder.encode(tiktokUrl, "UTF-8")
        val apiUrl = Constants.Api.tikWmApiUrl(encodedUrl, isHd = true)

        Log.d(TAG, "Requesting TikWM API")

        val request = Request.Builder()
            .url(apiUrl)
            .header(Constants.Headers.USER_AGENT, NetworkClient.USER_AGENT_BOT)
            .header(Constants.Headers.ACCEPT, Constants.Headers.ACCEPT_JSON)
            .header(Constants.Headers.REFERER, Constants.Api.TIKWM_REFERER)
            .build()

        return try {
            NetworkClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "TikWM API HTTP error: ${response.code}")
                    return VideoExtractor.ExtractionResult.Error(
                        VideoExtractor.ExtractionError.NetworkError(
                            "HTTP ${response.code}: ${response.message}"
                        )
                    )
                }

                val body = response.body?.string()
                if (body.isNullOrEmpty()) {
                    Log.e(TAG, "Empty response body from TikWM API")
                    return VideoExtractor.ExtractionResult.Error(
                        VideoExtractor.ExtractionError.ParseError(
                            Constants.ErrorMessages.TIKWM_API_FAILED
                        )
                    )
                }

                parseApiResponse(body)
            }
        } catch (e: Exception) {
            Log.e(TAG, "TikWM API request failed", e)
            VideoExtractor.ExtractionResult.Error(
                VideoExtractor.ExtractionError.NetworkError(
                    e.message ?: Constants.ErrorMessages.UNKNOWN_NETWORK_ERROR
                )
            )
        }
    }

    /**
     * Parses the TikWM API JSON response.
     *
     * Response structure:
     * {
     *   "code": 0,  // 0 = success
     *   "data": {
     *     "id": "video_id",
     *     "title": "video title",
     *     "author": { "nickname": "author name" },
     *     "images": ["url1", "url2"],  // for photo slideshows
     *     "music": "music_url",         // for photo slideshows
     *     "hdplay": "hd_video_url",
     *     "play": "normal_video_url",
     *     "wmplay": "watermark_video_url"
     *   }
     * }
     *
     * @param jsonBody The JSON response body as string
     * @return ExtractionResult with parsed video or slideshow data
     */
    private fun parseApiResponse(jsonBody: String): VideoExtractor.ExtractionResult {
        return try {
            val json = JSONObject(jsonBody)

            val code = json.optInt(Constants.JsonFields.CODE, -1)
            if (code != 0) {
                Log.e(TAG, "TikWM API returned error code: $code")
                return VideoExtractor.ExtractionResult.Error(
                    VideoExtractor.ExtractionError.ParseError(
                        Constants.ErrorMessages.TIKWM_API_FAILED
                    )
                )
            }

            val data = json.optJSONObject(Constants.JsonFields.DATA)
            if (data == null) {
                Log.e(TAG, "Missing 'data' field in API response")
                return VideoExtractor.ExtractionResult.Error(
                    VideoExtractor.ExtractionError.ParseError(
                        Constants.ErrorMessages.TIKWM_API_FAILED
                    )
                )
            }

            // Check for photo slideshow first
            val photoSlideshowResult = parsePhotoSlideshow(data)
            if (photoSlideshowResult != null) {
                Log.d(TAG, "Successfully extracted photo slideshow")
                return photoSlideshowResult
            }

            // Parse as video
            val videoResult = parseVideo(data)
            if (videoResult != null) {
                Log.d(TAG, "Successfully extracted video")
                return videoResult
            }

            Log.e(TAG, "No valid video or slideshow data found in response")
            VideoExtractor.ExtractionResult.Error(
                VideoExtractor.ExtractionError.ParseError(
                    Constants.ErrorMessages.TIKWM_API_FAILED
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse API response", e)
            VideoExtractor.ExtractionResult.Error(
                VideoExtractor.ExtractionError.ParseError(
                    "JSON parsing failed: ${e.message}"
                )
            )
        }
    }

    /**
     * Parses photo slideshow data from the API response.
     *
     * @param data The 'data' JSONObject from the API response
     * @return PhotoSlideshow result if images are present, null otherwise
     */
    private fun parsePhotoSlideshow(data: JSONObject): VideoExtractor.ExtractionResult.PhotoSlideshow? {
        val imagesArray = data.optJSONArray(Constants.JsonFields.IMAGES)
        if (imagesArray == null || imagesArray.length() == 0) {
            return null
        }

        val imageUrls = mutableListOf<String>()
        for (i in 0 until imagesArray.length()) {
            val imageUrl = imagesArray.optString(i)
            if (imageUrl.isNotEmpty()) {
                imageUrls.add(imageUrl)
            }
        }

        if (imageUrls.isEmpty()) {
            return null
        }

        val author = data.optJSONObject(Constants.JsonFields.AUTHOR)

        return VideoExtractor.ExtractionResult.PhotoSlideshow(
            VideoExtractor.PhotoSlideshowData(
                videoId = data.optString(Constants.JsonFields.ID),
                title = data.optString(Constants.JsonFields.TITLE).takeIf { it.isNotEmpty() },
                authorName = author?.optString(Constants.JsonFields.NICKNAME),
                imageUrls = imageUrls,
                musicUrl = data.optString(Constants.JsonFields.MUSIC).takeIf { it.isNotEmpty() }
            )
        )
    }

    /**
     * Parses video data from the API response.
     *
     * Extracts video URLs in order of preference:
     * 1. HD quality (hdplay)
     * 2. Normal quality (play)
     * 3. Watermarked quality (wmplay)
     *
     * @param data The 'data' JSONObject from the API response
     * @return Success result if video URL is found, null otherwise
     */
    private fun parseVideo(data: JSONObject): VideoExtractor.ExtractionResult.Success? {
        val hdplayUrl = data.optString(Constants.JsonFields.HDPLAY).takeIf { it.isNotEmpty() }
        val playUrl = data.optString(Constants.JsonFields.PLAY).takeIf { it.isNotEmpty() }
        val wmplayUrl = data.optString(Constants.JsonFields.WMPLAY).takeIf { it.isNotEmpty() }

        // Select primary video URL (prefer HD)
        val primaryVideoUrl = hdplayUrl ?: playUrl ?: wmplayUrl
        if (primaryVideoUrl == null) {
            return null
        }

        // Build list of fallback URLs (exclude the primary URL)
        val fallbackUrls = listOfNotNull(hdplayUrl, playUrl, wmplayUrl)
            .filter { it != primaryVideoUrl }
            .distinct()

        val author = data.optJSONObject(Constants.JsonFields.AUTHOR)

        return VideoExtractor.ExtractionResult.Success(
            VideoExtractor.VideoResult(
                videoUrl = primaryVideoUrl,
                videoId = data.optString(Constants.JsonFields.ID),
                title = data.optString(Constants.JsonFields.TITLE).takeIf { it.isNotEmpty() },
                authorName = author?.optString(Constants.JsonFields.NICKNAME),
                fallbackUrls = fallbackUrls,
                isPhotoSlideshow = false
            )
        )
    }
}
