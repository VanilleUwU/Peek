package com.vanilletee.peek.utils

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Application-wide constants following the "No Magic Numbers" principle.
 * Centralizes configuration values for maintainability and consistency.
 *
 * Principles applied:
 * - DRY: Single source of truth for constant values
 * - Maintainability: Easy to update values across the entire app
 * - Readability: Named constants are self-documenting
 */
object Constants {

    /**
     * Network configuration constants.
     */
    object Network {
        const val CONNECT_TIMEOUT_SECONDS = 15L
        const val READ_TIMEOUT_SECONDS = 15L
        const val USER_AGENT_BOT = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
        const val USER_AGENT_BROWSER = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        const val USER_AGENT_MOBILE = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.6099.230 Mobile Safari/537.36"
        const val USER_AGENT_ANDROID = "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }

    /**
     * API endpoint constants.
     */
    object Api {
        const val TIKWM_BASE_URL = "https://www.tikwm.com/api/"
        const val TIKWM_REFERER = "https://www.tikwm.com/"

        fun tikWmApiUrl(encodedUrl: String, isHd: Boolean = true): String {
            val hdParam = if (isHd) "1" else "0"
            return "${TIKWM_BASE_URL}?url=$encodedUrl&hd=$hdParam"
        }
    }

    /**
     * URL pattern constants for platform detection.
     */
    object Platforms {
        const val TIKTOK_DOMAIN = "tiktok.com"
        const val INSTAGRAM_DOMAIN = "instagram.com"

        // Instagram URL patterns
        const val INSTAGRAM_POST_PATH = "/p/"
        const val INSTAGRAM_REEL_PATH = "/reel/"
        const val INSTAGRAM_TV_PATH = "/tv/"

        // TikTok short URL domains
        const val TIKTOK_SHORT_VM = "vm.tiktok"
        const val TIKTOK_SHORT_VT = "vt.tiktok"
    }

    /**
     * HTTP header constants.
     */
    object Headers {
        const val USER_AGENT = "User-Agent"
        const val ACCEPT = "Accept"
        const val ACCEPT_LANGUAGE = "Accept-Language"
        const val REFERER = "Referer"
        const val X_REQUESTED_WITH = "X-Requested-With"
        const val SEC_FETCH_DEST = "Sec-Fetch-Dest"
        const val SEC_FETCH_MODE = "Sec-Fetch-Mode"
        const val SEC_FETCH_SITE = "Sec-Fetch-Site"

        const val ACCEPT_JSON = "application/json"
        const val ACCEPT_HTML = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
        const val ACCEPT_LANGUAGE_EN = "en-US,en;q=0.9"
    }

    /**
     * UI dimension constants.
     */
    object Dimensions {
        // Loading indicators
        val LOADING_INDICATOR_SIZE_LARGE: Dp = 64.dp
        val LOADING_INDICATOR_SIZE_MEDIUM: Dp = 48.dp
        val LOADING_INDICATOR_SIZE_SMALL: Dp = 32.dp

        // Border and corner radius
        val BORDER_WIDTH_THIN: Dp = 2.dp
        val BORDER_WIDTH_MEDIUM: Dp = 3.dp
        val CORNER_RADIUS_LARGE: Dp = 24.dp
        val CORNER_RADIUS_MEDIUM: Dp = 16.dp
        val CORNER_RADIUS_SMALL: Dp = 12.dp
        val CORNER_RADIUS_EXTRA_SMALL: Dp = 8.dp

        // Padding and spacing
        val PADDING_EXTRA_SMALL: Dp = 4.dp
        val PADDING_SMALL: Dp = 8.dp
        val PADDING_MEDIUM: Dp = 16.dp
        val PADDING_LARGE: Dp = 24.dp

        // Container dimensions
        const val VIDEO_CONTAINER_WIDTH_FRACTION = 0.92f
        const val VIDEO_ASPECT_RATIO = 9f / 16f

        // Icon sizes
        val ICON_SIZE_SMALL: Dp = 24.dp
        val ICON_SIZE_MEDIUM: Dp = 32.dp
        val ICON_SIZE_LARGE: Dp = 48.dp
    }

    /**
     * Animation and timing constants.
     */
    object Timing {
        const val ANIMATION_DURATION_SHORT_MILLIS = 200L
        const val ANIMATION_DURATION_MEDIUM_MILLIS = 300L
        const val ANIMATION_DURATION_LONG_MILLIS = 500L

        const val CONTROLS_HIDE_DELAY_MILLIS = 3000L
        const val TOAST_DURATION_SHORT_MILLIS = 2000L
        const val TOAST_DURATION_LONG_MILLIS = 3500L
    }

    /**
     * Error message constants.
     */
    object ErrorMessages {
        const val NO_URL_PROVIDED = "No URL provided"
        const val UNSUPPORTED_PLATFORM = "Unsupported platform"
        const val NETWORK_ERROR = "Network error"
        const val PARSE_ERROR = "Could not load video"
        const val INVALID_INSTAGRAM_URL = "Invalid Instagram URL format"
        const val INSTAGRAM_CONTENT_UNAVAILABLE = "Unable to extract Instagram content. The content may be private or unavailable."
        const val TIKWM_API_FAILED = "TikWM API failed to return data"
        const val DOWNLOAD_FAILED_PREFIX = "Download failed: "
        const val UNKNOWN_NETWORK_ERROR = "Unknown network error"
    }

    /**
     * Download configuration constants.
     */
    object Download {
        const val DEFAULT_FILENAME_PREFIX = "Peek"
        const val VIDEO_FILE_EXTENSION = ".mp4"
        const val DEFAULT_NOTIFICATION_TITLE_SUFFIX = " Video"
        const val DOWNLOADING_MESSAGE = "Downloading started..."
        const val DOWNLOAD_DESCRIPTION = "Downloading video..."
    }

    /**
     * JSON response field names for API parsing.
     */
    object JsonFields {
        // TikWM API fields
        const val CODE = "code"
        const val DATA = "data"
        const val IMAGES = "images"
        const val ID = "id"
        const val TITLE = "title"
        const val AUTHOR = "author"
        const val NICKNAME = "nickname"
        const val MUSIC = "music"
        const val HDPLAY = "hdplay"
        const val PLAY = "play"
        const val WMPLAY = "wmplay"

        // Instagram API fields
        const val VIDEO_URL = "video_url"
        const val VIDEO_VERSIONS = "video_versions"
        const val URL = "url"
        const val DISPLAY_URL = "display_url"
    }

    /**
     * Regex patterns for content extraction.
     */
    object RegexPatterns {
        const val INSTAGRAM_SHORTCODE = """/(?:p|reel|tv)/([A-Za-z0-9_-]+)"""
        const val VIDEO_URL_PATTERN = """"video_url":"([^"]+)""""
        const val DISPLAY_URL_PATTERN = """"display_url":"([^"]+)""""
    }

    /**
     * Media playback constants.
     */
    object Media {
        const val MINIMUM_BUFFER_MILLIS = 2500
        const val MAXIMUM_BUFFER_MILLIS = 5000
        const val BUFFER_FOR_PLAYBACK_MILLIS = 1000
        const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MILLIS = 2000
    }
}
