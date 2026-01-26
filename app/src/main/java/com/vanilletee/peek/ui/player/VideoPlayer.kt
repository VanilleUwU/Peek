package com.vanilletee.peek.ui.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.util.EventLogger
import androidx.media3.ui.PlayerView
import com.vanilletee.peek.R
import com.vanilletee.peek.data.NetworkClient
import com.vanilletee.peek.utils.DownloadHelper
import kotlinx.coroutines.delay

private const val TAG = "VideoPlayer"

/**
 * Video player composable using Media3/ExoPlayer.
 * Styled with Material 3 Expressive design language.
 *
 * Allows wrapping the video content (surface + loading) with a custom composable
 * via [contentWrapper], enabling the separation of the video "window" from the controls.
 *
 * Layout:
 * - Top: Video Content (wrapped by [contentWrapper], centered)
 * - Bottom: Controls Section (always visible)
 */
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(
    videoUrl: String,
    fallbackUrls: List<String> = emptyList(),
    modifier: Modifier = Modifier,
    isInPipMode: Boolean = false,
    onError: ((String) -> Unit)? = null,
    onAudioOnly: (() -> Unit)? = null,
    contentWrapper: @Composable (@Composable () -> Unit) -> Unit = { it() }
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
    var hasRenderedFirstFrame by remember { mutableStateOf(false) }
    var checkedForVideoTrack by remember { mutableStateOf(false) }
    var isSpeedingUp by remember { mutableStateOf(false) }

    val dataSourceFactory = remember {
        DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(NetworkClient.VIDEO_HEADERS)
            .setConnectTimeoutMs(10000)
            .setReadTimeoutMs(10000)
            .setAllowCrossProtocolRedirects(true)
    }

    val exoPlayer = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                1000, // min buffer
                3000, // max buffer
                100,  // buffer for playback
                500   // buffer for rebuffer
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
    }
    var audioOnlyCallbackTriggered by remember { mutableStateOf(false) }

    fun loadUrl(index: Int, isAudioOnlyFallback: Boolean = false) {
        Log.d(TAG, "Loading URL index: $index (AudioOnlyFallback: $isAudioOnlyFallback)")
        if (index >= allUrls.size) {
            Log.e(TAG, "All URLs exhausted")
            if (isAudioOnlyFallback && !audioOnlyCallbackTriggered && onAudioOnly != null) {
                audioOnlyCallbackTriggered = true
                Log.d(TAG, "Triggering Audio Only Fallback")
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
        Log.d(TAG, "Preparing player with URL: ${allUrls[index]}")

        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(Uri.parse(allUrls[index])))

        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(exoPlayer) {
        exoPlayer.repeatMode = Player.REPEAT_MODE_ONE
        exoPlayer.addAnalyticsListener(EventLogger("PeekExoPlayer"))

        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                Log.d(TAG, "Playback state changed: $playbackState")
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_IDLE && hasError) {
                    Log.e(TAG, "Player Idle with error")
                    onError?.invoke("Failed to load video")
                }
                if (playbackState == Player.STATE_READY) {
                    duration = exoPlayer.duration.coerceAtLeast(0L)

                    if (!checkedForVideoTrack) {
                        checkedForVideoTrack = true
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

                        Log.d(TAG, "Has video track: $hasVideoTrack")

                        if (!hasVideoTrack) {
                            Log.w(TAG, "No video track found, trying next URL")
                            loadUrl(currentUrlIndex + 1, isAudioOnlyFallback = true)
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "Player Error: ${error.message}", error)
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
                Log.d(TAG, "First frame rendered")
                hasRenderedFirstFrame = true
                isBuffering = false
            }
        })

        loadUrl(0)
    }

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

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (!isInPipMode) exoPlayer.pause()
                }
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

    // Main Layout: Column separating content from controls
    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // Spacer to push video down slightly (48dp)
        if (!isInPipMode) {
            Spacer(modifier = Modifier.height(48.dp))
        }

        // 1. Video Content Area
        // Takes up remaining space. Wraps the content with the provided wrapper.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            contentWrapper {
                // The actual video surface, loading indicator, and gesture overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                setBackgroundColor(android.graphics.Color.BLACK)
                                setShutterBackgroundColor(android.graphics.Color.BLACK)
                                videoSurfaceView?.let { surface ->
                                    if (surface is android.view.TextureView) {
                                        (layoutParams as? android.view.ViewGroup.LayoutParams)?.let {
                                            layoutParams = it
                                        }
                                    }
                                }
                                resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                                keepScreenOn = true
                            }
                        },
                        update = { playerView ->
                            playerView.player = exoPlayer
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Transparent Gesture Overlay - sits ON TOP of AndroidView
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        isSpeedingUp = true
                                        exoPlayer.setPlaybackSpeed(2f)
                                        try {
                                            awaitRelease()
                                        } finally {
                                            isSpeedingUp = false
                                            exoPlayer.setPlaybackSpeed(1f)
                                        }
                                    }
                                )
                            }
                    )

                    // 2x Speed Indicator
                    if (isSpeedingUp) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 16.dp)
                                .background(
                                    Color.Black.copy(alpha = 0.6f),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.FastForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "2x",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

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
                }
            }
        }

        // 2. Controls Section (Always Visible, Outside Content)
        if (!isInPipMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Progress Bar
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )

                // Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Skip Back Button - Secondary Theme
                    ControlPlayerButton(
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back 5s",
                                tint = Color.Black
                            )
                        },
                        onClick = {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 5000).coerceAtLeast(0))
                        },
                        isCenter = false,
                        containerColor = MaterialTheme.colorScheme.secondary
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    // Play/Pause Button - Primary Theme
                    ControlPlayerButton(
                        icon = {
                            Icon(
                                painter = painterResource(
                                    if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow
                                ),
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(28.dp)
                            )
                        },
                        onClick = {
                            if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        isCenter = true,
                        isPaused = !isPlaying,
                        containerColor = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    // Skip Forward Button - Secondary Theme
                    ControlPlayerButton(
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Forward 5s",
                                tint = Color.Black
                            )
                        },
                        onClick = {
                            exoPlayer.seekTo((exoPlayer.currentPosition + 5000).coerceAtMost(exoPlayer.duration))
                        },
                        isCenter = false,
                        containerColor = MaterialTheme.colorScheme.secondary
                    )

                    Spacer(modifier = Modifier.width(24.dp))

                    // Menu (Download & PiP)
                    var isMenuExpanded by remember { mutableStateOf(false) }

                    Box(
                        modifier = Modifier.size(56.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        // Toggle Button
                        FloatingActionButton(
                            onClick = { isMenuExpanded = !isMenuExpanded },
                            modifier = Modifier.size(56.dp),
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = Color.Black
                        ) {
                            val rotation by animateFloatAsState(if (isMenuExpanded) 45f else 0f, label = "fab_rotate")
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Menu",
                                modifier = Modifier.rotate(rotation)
                            )
                        }

                        // Menu Items (Expand Upwards)
                        Column(
                            modifier = Modifier
                                .offset(y = (-64).dp)
                                .zIndex(10f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AnimatedVisibility(
                                visible = isMenuExpanded,
                                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    SmallFloatingActionButton(
                                        onClick = {
                                            isMenuExpanded = false
                                            val activity = context as? ComponentActivity
                                            val params = android.app.PictureInPictureParams.Builder()
                                                .setAspectRatio(android.util.Rational(9, 16))
                                                .build()
                                            activity?.enterPictureInPictureMode(params)
                                        },
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ) {
                                        Icon(Icons.Default.PictureInPicture, contentDescription = "PiP")
                                    }

                                    SmallFloatingActionButton(
                                        onClick = {
                                            isMenuExpanded = false
                                            DownloadHelper.downloadVideo(context, allUrls[currentUrlIndex])
                                        },
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = "Download")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ControlPlayerButton(
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    isCenter: Boolean,
    isPaused: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.primary
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // Shape morphing logic:
    // - Fully rounded (50.dp) if pressed OR (center button AND video is paused)
    // - Rounded rectangle (16.dp) otherwise
    val targetCornerSize = if (isPressed || (isCenter && isPaused)) 50.dp else 16.dp
    val cornerSize by animateDpAsState(targetValue = targetCornerSize, label = "corner_animation")

    // Size configuration
    val width = if (isCenter) 90.dp else 64.dp
    val height = 56.dp

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(cornerSize))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}
