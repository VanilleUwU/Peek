package com.vanilletee.peek.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vanilletee.peek.domain.VideoExtractor
import com.vanilletee.peek.extraction.UnifiedExtractor
import com.vanilletee.peek.utils.Constants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for managing Peek screen state and content extraction.
 *
 * This ViewModel orchestrates the extraction of video and photo content from
 * TikTok and Instagram URLs, managing the UI state throughout the process.
 *
 * State Flow:
 * 1. Loading: Initial state while content is being extracted
 * 2. ShowVideo: Video URL successfully extracted
 * 3. ShowPhotoSlideshow: Photo carousel content extracted
 * 4. ShowWebView: Fallback to WebView when extraction fails
 * 5. Error: Extraction failed with error message
 *
 * Principles applied:
 * - MVVM Pattern: Separates UI logic from UI implementation
 * - Unidirectional Data Flow: State flows down, events flow up
 * - SRP: Solely responsible for content extraction orchestration
 * - Dependency Injection: Extractor injected via constructor
 * - Immutability: State exposed as read-only StateFlow
 *
 * @property extractor The video extractor implementation for content retrieval
 *
 * @see ScreenState for all possible UI states
 * @see VideoExtractor for the extraction contract
 * @see UnifiedExtractor for the default extractor implementation
 */
class PeekViewModel(
    private val extractor: VideoExtractor
) : ViewModel() {

    /**
     * Sealed class representing all possible screen states.
     *
     * Using a sealed class ensures exhaustive when expressions and type-safe state handling.
     * Each state contains only the data relevant to that particular screen configuration.
     */
    sealed class ScreenState {
        /**
         * Loading state displayed while content is being extracted.
         */
        data object Loading : ScreenState()

        /**
         * State for displaying a video player with extracted video URL.
         *
         * @property videoUrl The primary video URL to play
         * @property fallbackUrls Alternative video URLs to try if primary fails
         * @property originalUrl The original TikTok/Instagram URL (for WebView fallback)
         * @property videoId The unique identifier for the video content
         */
        data class ShowVideo(
            val videoUrl: String,
            val fallbackUrls: List<String> = emptyList(),
            val originalUrl: String = "",
            val videoId: String = ""
        ) : ScreenState()

        /**
         * State for displaying a photo slideshow with optional background music.
         *
         * Used for TikTok/Instagram posts that contain multiple images instead of video.
         *
         * @property imageUrls List of image URLs to display in the carousel
         * @property musicUrl Optional background music URL for the slideshow
         */
        data class ShowPhotoSlideshow(
            val imageUrls: List<String>,
            val musicUrl: String? = null
        ) : ScreenState()

        /**
         * State for displaying content in a WebView as a fallback mechanism.
         *
         * Used when:
         * - Direct video extraction fails
         * - Video URLs return audio-only streams
         * - Content requires special handling
         *
         * @property url The URL to load in the WebView
         * @property videoId The unique identifier for the video content
         */
        data class ShowWebView(
            val url: String,
            val videoId: String = ""
        ) : ScreenState()

        /**
         * Error state with a user-friendly error message.
         *
         * @property message The error message to display to the user
         */
        data class Error(val message: String) : ScreenState()
    }

    private val _uiState = MutableStateFlow<ScreenState>(ScreenState.Loading)

    /**
     * Observable UI state for the Peek screen.
     *
     * Exposed as read-only StateFlow to prevent external state mutations.
     * UI components should collect this flow to react to state changes.
     */
    val uiState: StateFlow<ScreenState> = _uiState.asStateFlow()

    /**
     * Loads content from the provided URL and updates UI state based on extraction result.
     *
     * This method:
     * 1. Sets state to Loading
     * 2. Delegates extraction to the injected extractor
     * 3. Maps extraction result to appropriate screen state
     * 4. Updates UI state with the result
     *
     * The extraction is performed on a coroutine within the viewModelScope,
     * which is automatically cancelled when the ViewModel is cleared.
     *
     * @param contentUrl The TikTok or Instagram URL to extract content from
     */
    fun loadContent(contentUrl: String) {
        viewModelScope.launch {
            _uiState.value = ScreenState.Loading

            when (val result = extractor.extract(contentUrl)) {
                is VideoExtractor.ExtractionResult.Success -> {
                    handleSuccessfulExtraction(result, contentUrl)
                }

                is VideoExtractor.ExtractionResult.PhotoSlideshow -> {
                    handlePhotoSlideshowExtraction(result)
                }

                is VideoExtractor.ExtractionResult.Error -> {
                    handleExtractionError(result)
                }
            }
        }
    }

    /**
     * Handles successful video extraction by transitioning to ShowVideo state.
     *
     * @param result The successful extraction result containing video data
     * @param originalUrl The original content URL for WebView fallback
     */
    private fun handleSuccessfulExtraction(
        result: VideoExtractor.ExtractionResult.Success,
        originalUrl: String
    ) {
        _uiState.value = ScreenState.ShowVideo(
            videoUrl = result.video.videoUrl,
            fallbackUrls = result.video.fallbackUrls,
            originalUrl = originalUrl,
            videoId = result.video.videoId
        )
    }

    /**
     * Handles photo slideshow extraction by transitioning to ShowPhotoSlideshow state.
     *
     * @param result The extraction result containing photo slideshow data
     */
    private fun handlePhotoSlideshowExtraction(
        result: VideoExtractor.ExtractionResult.PhotoSlideshow
    ) {
        _uiState.value = ScreenState.ShowPhotoSlideshow(
            imageUrls = result.data.imageUrls,
            musicUrl = result.data.musicUrl
        )
    }

    /**
     * Handles extraction errors by mapping them to user-friendly error messages.
     *
     * Error mapping:
     * - NetworkError -> "Network error"
     * - ParseError -> "Could not load video"
     *
     * @param result The error extraction result
     */
    private fun handleExtractionError(result: VideoExtractor.ExtractionResult.Error) {
        val errorMessage = when (result.error) {
            is VideoExtractor.ExtractionError.NetworkError -> {
                Constants.ErrorMessages.NETWORK_ERROR
            }
            is VideoExtractor.ExtractionError.ParseError -> {
                Constants.ErrorMessages.PARSE_ERROR
            }
        }

        _uiState.value = ScreenState.Error(errorMessage)
    }

    /**
     * Switches from video player to WebView fallback mode.
     *
     * This is called when:
     * - All video URLs fail to load
     * - Video URLs return audio-only streams
     * - User explicitly requests WebView view
     *
     * @param originalUrl The original TikTok/Instagram URL to load in WebView
     * @param videoId The unique identifier for the video content
     */
    fun switchToWebView(originalUrl: String, videoId: String) {
        _uiState.value = ScreenState.ShowWebView(
            url = originalUrl,
            videoId = videoId
        )
    }

    /**
     * Factory for creating PeekViewModel instances.
     *
     * This factory uses the default UnifiedExtractor implementation.
     * For testing, inject a mock extractor via the ViewModel constructor instead.
     *
     * Principles applied:
     * - Factory Pattern: Encapsulates ViewModel creation logic
     * - Dependency Injection: Allows different extractor implementations
     *
     * @see UnifiedExtractor for the default extractor implementation
     */
    @Suppress("UNCHECKED_CAST")
    class Factory : ViewModelProvider.Factory {
        /**
         * Creates a new PeekViewModel instance with the default UnifiedExtractor.
         *
         * @param modelClass The ViewModel class to create
         * @return A new PeekViewModel instance
         * @throws IllegalArgumentException if modelClass is not PeekViewModel
         */
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PeekViewModel::class.java)) {
                return PeekViewModel(extractor = UnifiedExtractor()) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
