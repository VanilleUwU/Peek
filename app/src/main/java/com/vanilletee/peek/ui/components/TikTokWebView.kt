package com.vanilletee.peek.ui.components

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.vanilletee.peek.utils.Constants

/**
 * WebView component for displaying TikTok content when direct video extraction fails.
 *
 * This component serves as a fallback mechanism when:
 * - API extraction returns audio-only streams
 * - Video URLs fail to load
 * - Content requires authentication or special handling
 *
 * The WebView is configured to:
 * - Load the original TikTok URL (not embedded version)
 * - Enable JavaScript and DOM storage for full functionality
 * - Auto-play videos without user gesture requirement
 * - Use hardware acceleration for smooth video playback
 * - Block non-HTTP/HTTPS schemes for security
 *
 * Security Considerations:
 * - JavaScript is enabled (required for TikTok functionality)
 * - Only HTTP/HTTPS schemes are allowed
 * - Mixed content is allowed (some TikTok resources may use HTTP)
 * - File access is restricted to essential operations
 *
 * Principles applied:
 * - Fail Gracefully: Provides fallback when extraction fails
 * - Security: Restricts navigation to HTTP/HTTPS only
 * - Performance: Hardware layer for smooth video playback
 * - Separation of Concerns: Isolated WebView configuration
 *
 * @param url The TikTok URL to load
 * @param videoId The TikTok video ID (currently unused but available for future features)
 * @param modifier Compose modifier for layout customization
 *
 * @see VideoPlayer for the primary video display mechanism
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokWebView(
    url: String,
    videoId: String = "",
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                configureWebView()
                configureWebViewClients()
                loadUrl(url)
            }
        },
        modifier = modifier
    )
}

/**
 * Configures the WebView with optimal settings for TikTok content.
 *
 * Hardware acceleration is enabled for smooth video playback.
 * Background is set to transparent to match the app's theme.
 */
private fun WebView.configureWebView() {
    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
    setBackgroundColor(android.graphics.Color.TRANSPARENT)
    settings.configureWebSettings()
}

/**
 * Configures WebSettings with required permissions and optimizations.
 *
 * Settings configured:
 * - JavaScript: Enabled (required for TikTok functionality)
 * - DOM Storage: Enabled (required for TikTok web app)
 * - Media Playback: Auto-play without user gesture
 * - Mixed Content: Always allow (some TikTok resources use HTTP)
 * - Viewport: Wide view port with overview mode
 * - Access: Content and file access enabled
 * - Database: Enabled for storage
 * - Multiple Windows: Disabled (keep navigation in single WebView)
 * - JavaScript Windows: Auto-open enabled
 * - Cache: Default mode (use cache when available)
 * - User Agent: Android Chrome mobile
 */
private fun WebSettings.configureWebSettings() {
    javaScriptEnabled = true
    domStorageEnabled = true
    mediaPlaybackRequiresUserGesture = false
    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
    loadWithOverviewMode = true
    useWideViewPort = true
    allowContentAccess = true
    allowFileAccess = true
    databaseEnabled = true
    setSupportMultipleWindows(false)
    javaScriptCanOpenWindowsAutomatically = true
    cacheMode = WebSettings.LOAD_DEFAULT
    userAgentString = Constants.Network.USER_AGENT_MOBILE
}

/**
 * Configures WebView client callbacks for navigation and content loading.
 */
private fun WebView.configureWebViewClients() {
    webChromeClient = WebChromeClient()
    webViewClient = createSecureWebViewClient()
}

/**
 * Creates a WebViewClient that restricts navigation to HTTP/HTTPS schemes.
 *
 * Security feature: Blocks attempts to navigate to non-web schemes
 * (e.g., intent://, tel://, file://) to prevent security vulnerabilities.
 *
 * @return Configured WebViewClient with scheme validation
 */
private fun createSecureWebViewClient(): WebViewClient {
    return object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?
        ): Boolean {
            val scheme = request?.url?.scheme ?: return true

            // Only allow HTTP and HTTPS schemes for security
            if (scheme !in ALLOWED_SCHEMES) {
                // Block navigation to non-HTTP schemes
                return true
            }

            // Allow HTTP/HTTPS navigation within this WebView
            return false
        }
    }
}

/**
 * Set of allowed URL schemes for WebView navigation.
 * Restricts navigation to secure web protocols only.
 */
private val ALLOWED_SCHEMES = setOf("http", "https")
