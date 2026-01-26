package com.vanilletee.peek

import com.vanilletee.peek.utils.Constants
import org.junit.Test
import org.junit.Assert.*

/**
 * Unit tests for core utility classes and constants.
 *
 * These tests verify:
 * - Constants are properly defined
 * - Utility functions work as expected
 * - Configuration values are valid
 *
 * Tests run on the JVM without requiring an Android device.
 */
class UtilityUnitTests {

    /**
     * Tests for Constants.Network
     */
    @Test
    fun networkConstants_areProperlyDefined() {
        // Verify timeouts are positive
        assertTrue("Connect timeout must be positive", Constants.Network.CONNECT_TIMEOUT_SECONDS > 0)
        assertTrue("Read timeout must be positive", Constants.Network.READ_TIMEOUT_SECONDS > 0)

        // Verify user agents are not empty
        assertFalse("Bot user agent must not be empty", Constants.Network.USER_AGENT_BOT.isEmpty())
        assertFalse("Browser user agent must not be empty", Constants.Network.USER_AGENT_BROWSER.isEmpty())
        assertFalse("Mobile user agent must not be empty", Constants.Network.USER_AGENT_MOBILE.isEmpty())
        assertFalse("Android user agent must not be empty", Constants.Network.USER_AGENT_ANDROID.isEmpty())
    }

    /**
     * Tests for Constants.Api
     */
    @Test
    fun apiConstants_areProperlyDefined() {
        // Verify URLs are valid HTTPS
        assertTrue("TikWM base URL must use HTTPS", Constants.Api.TIKWM_BASE_URL.startsWith("https://"))
        assertTrue("TikWM referer must use HTTPS", Constants.Api.TIKWM_REFERER.startsWith("https://"))

        // Verify URL construction
        val encodedUrl = "https%3A%2F%2Fwww.tiktok.com%2F%40user%2Fvideo%2F1234567890"
        val apiUrl = Constants.Api.tikWmApiUrl(encodedUrl, isHd = true)

        assertTrue("API URL must contain base URL", apiUrl.contains(Constants.Api.TIKWM_BASE_URL))
        assertTrue("API URL must contain encoded URL parameter", apiUrl.contains("url=$encodedUrl"))
        assertTrue("API URL must contain HD parameter", apiUrl.contains("hd=1"))
    }

    @Test
    fun apiUrl_withHdFalse_generatesCorrectUrl() {
        val encodedUrl = "test%20url"
        val apiUrl = Constants.Api.tikWmApiUrl(encodedUrl, isHd = false)

        assertTrue("API URL must contain hd=0 when isHd is false", apiUrl.contains("hd=0"))
    }

    /**
     * Tests for Constants.Platforms
     */
    @Test
    fun platformConstants_areProperlyDefined() {
        // Verify domain names
        assertFalse("TikTok domain must not be empty", Constants.Platforms.TIKTOK_DOMAIN.isEmpty())
        assertFalse("Instagram domain must not be empty", Constants.Platforms.INSTAGRAM_DOMAIN.isEmpty())

        // Verify path constants
        assertTrue("Instagram post path must start with /", Constants.Platforms.INSTAGRAM_POST_PATH.startsWith("/"))
        assertTrue("Instagram reel path must start with /", Constants.Platforms.INSTAGRAM_REEL_PATH.startsWith("/"))
        assertTrue("Instagram TV path must start with /", Constants.Platforms.INSTAGRAM_TV_PATH.startsWith("/"))

        // Verify short URL domains
        assertTrue("TikTok short VM must contain tiktok", Constants.Platforms.TIKTOK_SHORT_VM.contains("tiktok"))
        assertTrue("TikTok short VT must contain tiktok", Constants.Platforms.TIKTOK_SHORT_VT.contains("tiktok"))
    }

    /**
     * Tests for Constants.Headers
     */
    @Test
    fun headerConstants_areProperlyDefined() {
        // Verify header names are standard HTTP headers
        assertEquals("User-Agent", Constants.Headers.USER_AGENT)
        assertEquals("Accept", Constants.Headers.ACCEPT)
        assertEquals("Accept-Language", Constants.Headers.ACCEPT_LANGUAGE)
        assertEquals("Referer", Constants.Headers.REFERER)

        // Verify header values
        assertFalse("Accept JSON must not be empty", Constants.Headers.ACCEPT_JSON.isEmpty())
        assertFalse("Accept HTML must not be empty", Constants.Headers.ACCEPT_HTML.isEmpty())
        assertTrue("Accept JSON must contain 'json'", Constants.Headers.ACCEPT_JSON.contains("json"))
        assertTrue("Accept HTML must contain 'html'", Constants.Headers.ACCEPT_HTML.contains("html"))
    }

    /**
     * Tests for Constants.Dimensions
     */
    @Test
    fun dimensionConstants_arePositive() {
        // Verify all dimensions are positive
        assertTrue("Loading indicator large must be positive", Constants.Dimensions.LOADING_INDICATOR_SIZE_LARGE.value > 0)
        assertTrue("Loading indicator medium must be positive", Constants.Dimensions.LOADING_INDICATOR_SIZE_MEDIUM.value > 0)
        assertTrue("Border width thin must be positive", Constants.Dimensions.BORDER_WIDTH_THIN.value > 0)
        assertTrue("Border width medium must be positive", Constants.Dimensions.BORDER_WIDTH_MEDIUM.value > 0)
        assertTrue("Corner radius large must be positive", Constants.Dimensions.CORNER_RADIUS_LARGE.value > 0)
        assertTrue("Padding small must be positive", Constants.Dimensions.PADDING_SMALL.value > 0)
        assertTrue("Icon size medium must be positive", Constants.Dimensions.ICON_SIZE_MEDIUM.value > 0)
    }

    @Test
    fun dimensionConstants_haveLogicalRelationships() {
        // Verify size hierarchies make sense
        assertTrue(
            "Large indicator must be larger than medium",
            Constants.Dimensions.LOADING_INDICATOR_SIZE_LARGE.value > Constants.Dimensions.LOADING_INDICATOR_SIZE_MEDIUM.value
        )

        assertTrue(
            "Medium border must be thicker than thin",
            Constants.Dimensions.BORDER_WIDTH_MEDIUM.value >= Constants.Dimensions.BORDER_WIDTH_THIN.value
        )

        assertTrue(
            "Large radius must be larger than medium",
            Constants.Dimensions.CORNER_RADIUS_LARGE.value > Constants.Dimensions.CORNER_RADIUS_MEDIUM.value
        )
    }

    @Test
    fun aspectRatio_isValidVerticalVideo() {
        val aspectRatio = Constants.Dimensions.VIDEO_ASPECT_RATIO
        val expected = 9f / 16f

        assertEquals("Video aspect ratio must be 9:16", expected, aspectRatio, 0.001f)
        assertTrue("Aspect ratio must be less than 1 (vertical)", aspectRatio < 1f)
    }

    /**
     * Tests for Constants.Timing
     */
    @Test
    fun timingConstants_arePositive() {
        assertTrue("Short animation duration must be positive", Constants.Timing.ANIMATION_DURATION_SHORT_MILLIS > 0)
        assertTrue("Medium animation duration must be positive", Constants.Timing.ANIMATION_DURATION_MEDIUM_MILLIS > 0)
        assertTrue("Long animation duration must be positive", Constants.Timing.ANIMATION_DURATION_LONG_MILLIS > 0)
        assertTrue("Controls hide delay must be positive", Constants.Timing.CONTROLS_HIDE_DELAY_MILLIS > 0)
    }

    @Test
    fun timingConstants_haveLogicalOrder() {
        assertTrue(
            "Medium duration must be longer than short",
            Constants.Timing.ANIMATION_DURATION_MEDIUM_MILLIS > Constants.Timing.ANIMATION_DURATION_SHORT_MILLIS
        )

        assertTrue(
            "Long duration must be longer than medium",
            Constants.Timing.ANIMATION_DURATION_LONG_MILLIS > Constants.Timing.ANIMATION_DURATION_MEDIUM_MILLIS
        )
    }

    /**
     * Tests for Constants.ErrorMessages
     */
    @Test
    fun errorMessages_areNotEmpty() {
        assertFalse("No URL error must not be empty", Constants.ErrorMessages.NO_URL_PROVIDED.isEmpty())
        assertFalse("Unsupported platform error must not be empty", Constants.ErrorMessages.UNSUPPORTED_PLATFORM.isEmpty())
        assertFalse("Network error must not be empty", Constants.ErrorMessages.NETWORK_ERROR.isEmpty())
        assertFalse("Parse error must not be empty", Constants.ErrorMessages.PARSE_ERROR.isEmpty())
    }

    /**
     * Tests for Constants.Download
     */
    @Test
    fun downloadConstants_areProperlyDefined() {
        assertFalse("Filename prefix must not be empty", Constants.Download.DEFAULT_FILENAME_PREFIX.isEmpty())
        assertEquals("Video extension must be .mp4", ".mp4", Constants.Download.VIDEO_FILE_EXTENSION)
        assertFalse("Download message must not be empty", Constants.Download.DOWNLOADING_MESSAGE.isEmpty())
    }

    /**
     * Tests for Constants.JsonFields
     */
    @Test
    fun jsonFieldConstants_areNotEmpty() {
        assertFalse("Code field must not be empty", Constants.JsonFields.CODE.isEmpty())
        assertFalse("Data field must not be empty", Constants.JsonFields.DATA.isEmpty())
        assertFalse("URL field must not be empty", Constants.JsonFields.URL.isEmpty())
        assertFalse("ID field must not be empty", Constants.JsonFields.ID.isEmpty())
    }

    /**
     * Tests for Constants.Media
     */
    @Test
    fun mediaConstants_arePositive() {
        assertTrue("Minimum buffer must be positive", Constants.Media.MINIMUM_BUFFER_MILLIS > 0)
        assertTrue("Maximum buffer must be positive", Constants.Media.MAXIMUM_BUFFER_MILLIS > 0)
        assertTrue("Buffer for playback must be positive", Constants.Media.BUFFER_FOR_PLAYBACK_MILLIS > 0)
    }

    @Test
    fun mediaConstants_haveLogicalRelationships() {
        assertTrue(
            "Maximum buffer must be greater than minimum",
            Constants.Media.MAXIMUM_BUFFER_MILLIS > Constants.Media.MINIMUM_BUFFER_MILLIS
        )

        assertTrue(
            "Buffer for playback must not exceed maximum",
            Constants.Media.BUFFER_FOR_PLAYBACK_MILLIS <= Constants.Media.MAXIMUM_BUFFER_MILLIS
        )
    }
}
