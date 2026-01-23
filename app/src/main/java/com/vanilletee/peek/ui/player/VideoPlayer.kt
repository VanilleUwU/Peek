package com.vanilletee.peek.ui.player

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.vanilletee.peek.R
import com.vanilletee.peek.extraction.TikTokExtractor
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Video player composable using Media3/ExoPlayer.
 * Styled with Material 3 Expressive design language.
 * Uses LinearWavyProgressIndicator for the progress bar.
 * Supports fallback URLs for audio-only streams.
 */
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(
    videoUrl: String,
    fallbackUrls: List<String> = emptyList(),
    modifier: Modifier = Modifier,
    onError: ((String) -> Unit)? = null,
    onAudioOnly: (() -> Unit)? = null // Called when all URLs are audio-only
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    // All available URLs: primary + fallbacks
    val allUrls = remember(videoUrl, fallbackUrls) { 
        listOf(videoUrl) + fallbackUrls 
    }
    var currentUrlIndex by remember { mutableIntStateOf(0) }
    
    // Track player states
    var isBuffering by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var progress by remember { mutableFloatStateOf(0f) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var showControls by remember { mutableStateOf(true) }
    var hasRenderedFirstFrame by remember { mutableStateOf(false) }
    var checkedForVideoTrack by remember { mutableStateOf(false) }

    val dataSourceFactory = remember {
        DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(TikTokExtractor.VIDEO_HEADERS)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(15000)
            .setAllowCrossProtocolRedirects(true)
    }

    val exoPlayer = remember { ExoPlayer.Builder(context).build() }
    
    // Track if we've already triggered audio-only callback
    var audioOnlyCallbackTriggered by remember { mutableStateOf(false) }
    
    // Function to load a URL
    fun loadUrl(index: Int, isAudioOnlyFallback: Boolean = false) {
        if (index >= allUrls.size) {
            // All URLs exhausted
            if (isAudioOnlyFallback && !audioOnlyCallbackTriggered && onAudioOnly != null) {
                // All URLs were audio-only, trigger fallback
                audioOnlyCallbackTriggered = true
                onAudioOnly()
            } else {
                hasError = true
                onError?.invoke("No working video URL found")
            }
            return
        }
        
        currentUrlIndex = index
        hasRenderedFirstFrame = false
        checkedForVideoTrack = false
        isBuffering = true
        
        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(allUrls[index]))
        
        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Initialize player with listeners
    LaunchedEffect(exoPlayer) {
        exoPlayer.repeatMode = Player.REPEAT_MODE_ONE
        
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_IDLE && hasError) {
                    onError?.invoke("Failed to load video")
                }
                if (playbackState == Player.STATE_READY) {
                    duration = exoPlayer.duration.coerceAtLeast(0L)
                    
                    // Check for audio-only when player is ready
                    if (!checkedForVideoTrack) {
                        checkedForVideoTrack = true
                        
                        // Inline check for video track
                        val tracks = exoPlayer.currentTracks
                        var hasVideoTrack = false
                        
                        for (group in tracks.groups) {
                            for (i in 0 until group.length) {
                                val format = group.getTrackFormat(i)
                                if (format.sampleMimeType?.startsWith("video/") == true) {
                                    hasVideoTrack = true
                                    break
                                }
                            }
                            if (hasVideoTrack) break
                        }
                        
                        // If no video track, try next URL (mark as audio-only fallback)
                        if (!hasVideoTrack) {
                            loadUrl(currentUrlIndex + 1, isAudioOnlyFallback = true)
                        }
                    }
                }
            }
            
            override fun onPlayerError(error: PlaybackException) {
                // Try next URL on error
                if (currentUrlIndex < allUrls.size - 1) {
                    loadUrl(currentUrlIndex + 1)
                } else {
                    hasError = true
                    onError?.invoke("Playback error: ${error.message ?: "Unknown error"}")
                }
            }
            
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) isBuffering = false
            }
            
            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBuffering = false
            }
        })
        
        // Load initial URL
        loadUrl(0)
    }

    // Update progress periodically
    LaunchedEffect(exoPlayer) {
        while (true) {
            if (exoPlayer.duration > 0) {
                currentPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
                duration = exoPlayer.duration.coerceAtLeast(0L)
                progress = (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            }
            delay(100)
        }
    }

    // Auto-hide controls
    LaunchedEffect(showControls) {
        if (showControls && isPlaying) {
            delay(3000)
            showControls = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> exoPlayer.play()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { showControls = !showControls }
                )
            }
    ) {
        // Video surface - use SurfaceView for better codec compatibility
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false // We use custom Compose controls
                    setBackgroundColor(android.graphics.Color.BLACK)
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    // Use SurfaceView instead of TextureView for better compatibility
                    videoSurfaceView?.let { surface ->
                        if (surface is android.view.TextureView) {
                            // Force SurfaceView mode
                            (layoutParams as? android.view.ViewGroup.LayoutParams)?.let {
                                layoutParams = it
                            }
                        }
                    }
                    resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                    // Keep screen on while playing
                    keepScreenOn = true
                }
            },
            update = { playerView ->
                // Attach player in update to ensure surface is ready
                playerView.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )
        
        // M3E Wavy loading indicator while buffering or waiting for first frame
        if (isBuffering || !hasRenderedFirstFrame) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                CircularWavyProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                )
            }
        }

        // Custom M3E Controls overlay
        if (showControls) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.7f)
                            )
                        )
                    )
            ) {
                // Bottom controls
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    // M3E Linear Wavy Progress Bar
                    LinearWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Time and play button row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Time display
                        Text(
                            text = formatTime(currentPosition),
                            color = Color.White,
                            fontSize = 14.sp,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = " / ",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.sp
                        )
                        Text(
                            text = formatTime(duration),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.sp,
                            style = MaterialTheme.typography.labelMedium
                        )
                        
                        Spacer(modifier = Modifier.weight(1f))
                        
                        // Play/Pause button
                        IconButton(
                            onClick = {
                                if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow
                                ),
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
