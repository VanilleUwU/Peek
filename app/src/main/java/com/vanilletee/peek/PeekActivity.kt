package com.vanilletee.peek

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.vanilletee.peek.extraction.TikTokExtractor
import com.vanilletee.peek.ui.player.VideoPlayer
import com.vanilletee.peek.ui.theme.PeekTheme
import kotlinx.coroutines.launch

class PeekActivity : ComponentActivity() {

    private val extractor = TikTokExtractor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val tiktokUrl = intent?.data?.toString()
        if (tiktokUrl == null) {
            showErrorAndFinish("No URL provided")
            return
        }

        setContent {
            PeekTheme {
                PeekScreen(
                    tiktokUrl = tiktokUrl,
                    onDismiss = { finish() },
                    onError = { message -> showErrorAndFinish(message) }
                )
            }
        }
    }

    private fun showErrorAndFinish(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        finish()
    }

    private sealed class ScreenState {
        data object Loading : ScreenState()
        data class ShowVideo(
            val videoUrl: String,
            val fallbackUrls: List<String> = emptyList(),
            val originalUrl: String = "",
            val videoId: String = ""
        ) : ScreenState()
        data class ShowPhotoSlideshow(
            val imageUrls: List<String>,
            val musicUrl: String? = null
        ) : ScreenState()
        data class ShowWebView(val url: String, val videoId: String = "") : ScreenState()
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
    @Composable
    private fun PeekScreen(
        tiktokUrl: String,
        onDismiss: () -> Unit,
        onError: (String) -> Unit
    ) {
        var screenState by remember { mutableStateOf<ScreenState>(ScreenState.Loading) }

        // Extract video URL
        LaunchedEffect(tiktokUrl) {
            lifecycleScope.launch {
                when (val result = extractor.extract(tiktokUrl)) {
                    is TikTokExtractor.ExtractionResult.Success -> {
                        screenState = ScreenState.ShowVideo(
                            videoUrl = result.video.videoUrl,
                            fallbackUrls = result.video.fallbackUrls,
                            originalUrl = tiktokUrl,
                            videoId = result.video.videoId
                        )
                    }
                    is TikTokExtractor.ExtractionResult.PhotoSlideshow -> {
                        // Photo TikToks - show native slideshow viewer
                        screenState = ScreenState.ShowPhotoSlideshow(
                            imageUrls = result.data.imageUrls,
                            musicUrl = result.data.musicUrl
                        )
                    }
                    is TikTokExtractor.ExtractionResult.NeedWebView -> {
                        screenState = ScreenState.ShowWebView(result.url)
                    }
                    is TikTokExtractor.ExtractionResult.Error -> {
                        val message = when (result.error) {
                            is TikTokExtractor.ExtractionError.VideoDeleted -> "Video has been deleted"
                            is TikTokExtractor.ExtractionError.VideoPrivate -> "Video is private"
                            is TikTokExtractor.ExtractionError.VideoNotFound -> "Video not found"
                            is TikTokExtractor.ExtractionError.NetworkError -> "Network error"
                            is TikTokExtractor.ExtractionError.ParseError -> "Could not load video"
                        }
                        onError(message)
                    }
                }
            }
        }

        // Full screen box - clicking anywhere dismisses
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            when (val state = screenState) {
                is ScreenState.Loading -> {
                    // Material 3 Expressive wavy loading indicator
                    CircularWavyProgressIndicator(
                        modifier = Modifier.size(64.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                }
                is ScreenState.ShowVideo -> {
                    VideoContainer(
                        content = {
                            VideoPlayer(
                                videoUrl = state.videoUrl,
                                fallbackUrls = state.fallbackUrls,
                                modifier = Modifier.fillMaxSize(),
                                onError = onError,
                                onAudioOnly = {
                                    // All API URLs were audio-only, fall back to WebView embed
                                    screenState = ScreenState.ShowWebView(
                                        url = state.originalUrl,
                                        videoId = state.videoId
                                    )
                                }
                            )
                        }
                    )
                }
                is ScreenState.ShowPhotoSlideshow -> {
                    VideoContainer(
                        content = {
                            PhotoSlideshow(
                                imageUrls = state.imageUrls,
                                musicUrl = state.musicUrl,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    )
                }
                is ScreenState.ShowWebView -> {
                    VideoContainer(
                        content = {
                            TikTokWebView(
                                url = state.url,
                                videoId = state.videoId,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    private fun PhotoSlideshow(
        imageUrls: List<String>,
        musicUrl: String?,
        modifier: Modifier = Modifier
    ) {
        val context = LocalContext.current
        val pagerState = rememberPagerState(pageCount = { imageUrls.size })
        
        // Music player for the slideshow
        val exoPlayer = remember {
            ExoPlayer.Builder(context).build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
            }
        }
        
        // Set up music when URL is available
        LaunchedEffect(musicUrl) {
            if (!musicUrl.isNullOrEmpty()) {
                exoPlayer.setMediaItem(MediaItem.fromUri(musicUrl))
                exoPlayer.prepare()
                exoPlayer.play()
            }
        }
        
        // Clean up player when composable is disposed
        DisposableEffect(Unit) {
            onDispose {
                exoPlayer.release()
            }
        }
        
        Box(modifier = modifier) {
            // Fullscreen pager with parallax effect
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                pageSpacing = 0.dp
            ) { page ->
                var isLoading by remember { mutableStateOf(true) }
                
                // Calculate page offset for parallax effect
                val pageOffset = (
                    (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                )
                
                val imageShape = RoundedCornerShape(24.dp)
                
                Box(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    // The image with rounded corners and border
                    AsyncImage(
                        model = imageUrls[page],
                        contentDescription = "Photo ${page + 1}",
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(imageShape)
                            .border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                shape = imageShape
                            )
                            .graphicsLayer {
                                // Parallax effect - image moves slower than the page
                                translationX = pageOffset * size.width * 0.3f
                            },
                        contentScale = ContentScale.Fit,
                        onLoading = { isLoading = true },
                        onSuccess = { isLoading = false },
                        onError = { isLoading = false }
                    )
                    
                    if (isLoading) {
                        CircularWavyProgressIndicator(
                            modifier = Modifier.size(48.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            
            // Page indicator - show current position
            if (imageUrls.size > 1) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    androidx.compose.material3.Text(
                        text = "${pagerState.currentPage + 1} / ${imageUrls.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }

    @Composable
    private fun VideoContainer(content: @Composable () -> Unit) {
        val shape = RoundedCornerShape(24.dp)
        val borderGradient = Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.tertiary,
                MaterialTheme.colorScheme.secondary,
                MaterialTheme.colorScheme.primary
            )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .aspectRatio(9f / 16f)
                .border(
                    width = 3.dp,
                    brush = borderGradient,
                    shape = shape
                )
                .padding(3.dp)
                .clip(shape)
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // Consume clicks
                )
        ) {
            content()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    private fun TikTokWebView(url: String, videoId: String = "", modifier: Modifier = Modifier) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    
                    settings.apply {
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
                        userAgentString = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.6099.230 Mobile Safari/537.36"
                    }
                    
                    webChromeClient = WebChromeClient()
                    
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val scheme = request?.url?.scheme ?: ""
                            // Block non-http schemes
                            if (scheme != "http" && scheme != "https") {
                                return true
                            }
                            // Load everything else in this webview
                            return false
                        }
                    }
                    
                    // Just load the original TikTok URL - not the embed
                    loadUrl(url)
                }
            },
            modifier = modifier
        )
    }
}
