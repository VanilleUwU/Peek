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
         */
    override suspend fun extract(url: String): VideoExtractor.ExtractionResult {
        return when (SupportedPlatform.fromUrl(url)) {
            SupportedPlatform.TIKTOK -> tiktokExtractor.extract(url)
            SupportedPlatform.INSTAGRAM -> instagramExtractor.extract(url)
            null -> {
                Log.e(TAG, "Unsupported URL")
                VideoExtractor.ExtractionResult.Error(
                    VideoExtractor.ExtractionError.ParseError(
                        Constants.ErrorMessages.UNSUPPORTED_PLATFORM
                    )
                )
            }
        }
    }
}
