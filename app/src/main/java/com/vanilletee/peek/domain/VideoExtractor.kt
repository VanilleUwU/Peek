package com.vanilletee.peek.domain

/**
 * Abstraction for video extraction logic.
 * Follows the Abstraction Principle: Separate "what" (interface) from "how" (implementation).
 */
interface VideoExtractor {

    suspend fun extract(url: String): ExtractionResult

    sealed class ExtractionResult {
        data class Success(val video: VideoResult) : ExtractionResult()
        data class PhotoSlideshow(val data: PhotoSlideshowData) : ExtractionResult()
        data class Error(val error: ExtractionError) : ExtractionResult()
    }

    data class VideoResult(
        val videoUrl: String,
        val videoId: String,
        val title: String? = null,
        val authorName: String? = null,
        val fallbackUrls: List<String> = emptyList(),
        val isPhotoSlideshow: Boolean = false
    )

    data class PhotoSlideshowData(
        val videoId: String,
        val title: String? = null,
        val authorName: String? = null,
        val imageUrls: List<String>,
        val musicUrl: String? = null
    )

    sealed class ExtractionError : Exception() {
        data class NetworkError(override val message: String) : ExtractionError()
        data class ParseError(override val message: String) : ExtractionError()
    }
}
