package com.vanilletee.peek.data

import com.vanilletee.peek.utils.Constants
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Singleton network client configuration for HTTP operations.
 *
 * Provides a configured OkHttpClient instance with appropriate timeouts,
 * redirect handling, and default headers for video playback.
 *
 * Principles applied:
 * - DRY: Single source of truth for HTTP client configuration
 * - Separation of Concerns: Networking infrastructure isolated from business logic
 * - Singleton Pattern: One client instance shared across the application
 *
 * @property client Lazily initialized OkHttpClient with optimized settings
 * @property VIDEO_HEADERS Standard headers required for video streaming via ExoPlayer
 */
object NetworkClient {

    /**
     * User agent string mimicking Facebook's crawler bot.
     * Used to bypass certain platform restrictions when fetching metadata.
     */
    const val USER_AGENT_BOT = Constants.Network.USER_AGENT_BOT

    /**
     * Headers required for successful video playback in ExoPlayer.
     * These headers ensure proper content delivery from TikTok and Instagram CDNs.
     */
    val VIDEO_HEADERS = mapOf(
        Constants.Headers.REFERER to "https://www.tiktok.com/",
        Constants.Headers.USER_AGENT to Constants.Network.USER_AGENT_ANDROID
    )

    /**
     * Shared OkHttpClient instance with optimized configuration.
     *
     * Configuration:
     * - Connect timeout: 15 seconds
     * - Read timeout: 15 seconds
     * - Automatic redirect following enabled
     *
     * The client is lazily initialized on first access for efficient resource usage.
     */
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(Constants.Network.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(Constants.Network.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
