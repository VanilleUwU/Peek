package com.vanilletee.peek.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vanilletee.peek.ui.PeekViewModel
import com.vanilletee.peek.ui.components.PhotoSlideshow
import com.vanilletee.peek.ui.components.TikTokWebView
import com.vanilletee.peek.ui.components.VideoContainer
import com.vanilletee.peek.ui.player.VideoPlayer

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PeekScreen(
    contentUrl: String,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
    viewModel: PeekViewModel = viewModel(factory = PeekViewModel.Factory())
) {
    val context = LocalContext.current
    var isInPipMode by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val activity = context as? ComponentActivity ?: return@DisposableEffect onDispose {}
        isInPipMode = activity.isInPictureInPictureMode

        val callback = Consumer<PictureInPictureModeChangedInfo> { info ->
            isInPipMode = info.isInPictureInPictureMode
        }
        activity.addOnPictureInPictureModeChangedListener(callback)
        onDispose {
            activity.removeOnPictureInPictureModeChangedListener(callback)
        }
    }

    val uiState by viewModel.uiState.collectAsState()

    // Initial load
    LaunchedEffect(contentUrl) {
        viewModel.loadContent(contentUrl)
    }

    // Handle errors from state
    LaunchedEffect(uiState) {
        if (uiState is PeekViewModel.ScreenState.Error) {
            onError((uiState as PeekViewModel.ScreenState.Error).message)
        }
    }

    // Full screen box - clicking anywhere dismisses
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !isInPipMode,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        when (val state = uiState) {
            is PeekViewModel.ScreenState.Loading -> {
                // Material 3 Expressive wavy loading indicator
                CircularWavyProgressIndicator(
                    modifier = Modifier.size(64.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            }
            is PeekViewModel.ScreenState.ShowVideo -> {
                VideoPlayer(
                    videoUrl = state.videoUrl,
                    fallbackUrls = state.fallbackUrls,
                    modifier = Modifier.fillMaxSize(),
                    isInPipMode = isInPipMode,
                    onError = onError,
                    onAudioOnly = {
                        // All API URLs were audio-only, fall back to WebView embed
                        viewModel.switchToWebView(state.originalUrl, state.videoId)
                    },
                    contentWrapper = { videoContent ->
                        if (isInPipMode) {
                            videoContent()
                        } else {
                            VideoContainer(content = videoContent)
                        }
                    }
                )
            }
            is PeekViewModel.ScreenState.ShowPhotoSlideshow -> {
                val content = @Composable {
                    PhotoSlideshow(
                        imageUrls = state.imageUrls,
                        musicUrl = state.musicUrl,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (isInPipMode) {
                    content()
                } else {
                    VideoContainer(content = content)
                }
            }
            is PeekViewModel.ScreenState.ShowWebView -> {
                val content = @Composable {
                    TikTokWebView(
                        url = state.url,
                        videoId = state.videoId,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (isInPipMode) {
                    content()
                } else {
                    VideoContainer(content = content)
                }
            }
            is PeekViewModel.ScreenState.Error -> {
                // Error handled by side effect
            }
        }
    }
}
