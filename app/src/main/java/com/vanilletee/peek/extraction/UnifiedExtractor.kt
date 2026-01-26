package com.vanilletee.peek.extraction

import android.util.Log
import com.vanilletee.peek.domain.VideoExtractor
import com.vanilletee.peek.utils.Constants

private const val TAG = "UnifiedExtractor"

/**
 * Unified extractor that routes extraction requests to platform-specific extractors.
 *
 * This class acts as a facade pattern implementation, determining the appropriate
 * extractor based on URL patterns and delegating the extraction work accordingly.
 *
 * Supported Platforms:
 * - TikTok (tiktok.com and short URLs)
 * - Instagram (instagram.com posts, reels, and TV)
 *
 * Principles applied:
 * - SRP: Focuses solely on routing logic, not extraction implementation
 * - Open/Closed: Open for extension (new platforms), closed for modification
 * - DRY: Single entry point for all extraction logic
 * - Strategy Pattern: Delegates to appropriate strategy based on URL
 * - Dependency on Abstraction: Depends on VideoExtractor interface
 *
 * @see VideoExtractor for the extraction contract
 * @see TikTokExtractor for TikTok-specific implementation
 * @see InstagramExtractor for Instagram-specific implementation
 */
class UnifiedExtractor : VideoExtractor {

    private val tiktokExtractor: VideoExtractor = TikTokExtractor()
    private val instagramExtractor: VideoExtractor = InstagramExtractor()

    /**
     * Extracts video content from the provided URL.
     *
     * Determines the appropriate platform extractor based on URL pattern matching,
     * then delegates the extraction to that extractor.
     *
     * @param url The content URL to extract from (TikTok or Instagram)
     * @return ExtractionResult containing either Success, PhotoSlideshow, or Error
     * @throws IllegalArgumentException if URL is empty or blank
     */
    override suspend fun extract(url: String): VideoExtractor.ExtractionResult {
        require(url.isNotBlank()) { "URL cannot be empty or blank" }

        Log.d(TAG, "Processing URL: $url")

        return when {
            isTikTokUrl(url) -> {
                Log.d(TAG, "Detected TikTok URL, routing to TikTokExtractor")
                tiktokExtractor.extract(url)
            }
            isInstagramUrl(url) -> {
                Log.d(TAG, "Detected Instagram URL, routing to InstagramExtractor")
                instagramExtractor.extract(url)
            }
            else -> {
                Log.e(TAG, "Unsupported URL: $url")
                VideoExtractor.ExtractionResult.Error(
                    VideoExtractor.ExtractionError.ParseError(
                        Constants.ErrorMessages.UNSUPPORTED_PLATFORM
                    )
                )
            }
        }
    }

    /**
     * Checks if the URL is from TikTok.
     *
     * Supports both standard TikTok URLs and short URL formats.
     *
     * @param url The URL to check
     * @return true if URL contains TikTok domain, false otherwise
     */
    private fun isTikTokUrl(url: String): Boolean {
        return url.contains(Constants.Platforms.TIKTOK_DOMAIN, ignoreCase = true)
    }

    /**
     * Checks if the URL is from Instagram.
     *
     * @param url The URL to check
     * @return true if URL contains Instagram domain, false otherwise
     */
    private fun isInstagramUrl(url: String): Boolean {
        return url.contains(Constants.Platforms.INSTAGRAM_DOMAIN, ignoreCase = true)
    }
}
