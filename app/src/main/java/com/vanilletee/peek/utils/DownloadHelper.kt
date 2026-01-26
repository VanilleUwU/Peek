package com.vanilletee.peek.utils

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Log
import android.widget.Toast
import com.vanilletee.peek.utils.Constants

private const val TAG = "DownloadHelper"

/**
 * Utility helper for handling file downloads via Android's DownloadManager.
 *
 * Provides a centralized, reusable interface for downloading video files
 * with proper error handling, user feedback, and configuration.
 *
 * Principles applied:
 * - SRP: Centralizes download logic separate from UI components
 * - DRY: Reusable download function across the application
 * - Fail Fast: Validates input and exits immediately on error
 * - Error Handling: Proper exception catching with user feedback
 *
 * @see DownloadManager for Android's download service
 */
object DownloadHelper {

    /**
     * Downloads a video from the specified URL to the device's Movies directory.
     *
     * The download is managed by Android's DownloadManager, which handles:
     * - Network connectivity changes
     * - Download progress notifications
     * - Automatic retries on failure
     * - Download completion notifications
     *
     * File naming convention: {prefix}_{timestamp}.mp4
     * Example: Peek_1234567890.mp4
     *
     * @param context Android context for accessing system services
     * @param url The URL of the video to download
     * @param filenamePrefix Prefix for the downloaded file (default: "Peek")
     * @throws IllegalArgumentException if URL is empty or invalid
     */
    fun downloadVideo(
        context: Context,
        url: String,
        filenamePrefix: String = Constants.Download.DEFAULT_FILENAME_PREFIX
    ) {
        require(url.isNotBlank()) { "Download URL cannot be empty or blank" }
        require(filenamePrefix.isNotBlank()) { "Filename prefix cannot be empty or blank" }

        try {
            val uri = parseAndValidateUrl(url)
            val filename = generateFilename(filenamePrefix)

            Log.d(TAG, "Starting download: $filename from $url")

            val request = buildDownloadRequest(uri, filename, filenamePrefix)
            enqueueDownload(context, request)

            showSuccessToast(context)

            Log.d(TAG, "Download enqueued successfully: $filename")
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Invalid download URL: $url", e)
            showErrorToast(context, "Invalid download URL")
        } catch (e: Exception) {
            Log.e(TAG, "Download failed for URL: $url", e)
            showErrorToast(context, e.message)
        }
    }

    /**
     * Parses and validates the download URL.
     *
     * @param url The URL string to parse
     * @return Parsed Uri object
     * @throws IllegalArgumentException if URL is invalid
     */
    private fun parseAndValidateUrl(url: String): Uri {
        return try {
            Uri.parse(url).also { uri ->
                require(uri.scheme in listOf("http", "https")) {
                    "URL must use HTTP or HTTPS protocol"
                }
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid URL format: $url", e)
        }
    }

    /**
     * Generates a unique filename using the prefix and current timestamp.
     *
     * Format: {prefix}_{timestamp}.mp4
     * Example: Peek_1234567890.mp4
     *
     * @param prefix The filename prefix
     * @return Generated filename string
     */
    private fun generateFilename(prefix: String): String {
        val timestamp = System.currentTimeMillis()
        return "${prefix}_${timestamp}${Constants.Download.VIDEO_FILE_EXTENSION}"
    }

    /**
     * Builds a configured DownloadManager.Request.
     *
     * Configuration includes:
     * - User-visible notifications
     * - Download to Movies directory
     * - Allowed over metered connections (mobile data)
     * - Allowed over roaming connections
     *
     * @param uri The URI to download from
     * @param filename The destination filename
     * @param titlePrefix Prefix for the notification title
     * @return Configured DownloadManager.Request
     */
    private fun buildDownloadRequest(
        uri: Uri,
        filename: String,
        titlePrefix: String
    ): DownloadManager.Request {
        return DownloadManager.Request(uri).apply {
            setTitle("$titlePrefix${Constants.Download.DEFAULT_NOTIFICATION_TITLE_SUFFIX}")
            setDescription(Constants.Download.DOWNLOAD_DESCRIPTION)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, filename)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
        }
    }

    /**
     * Enqueues the download request with DownloadManager.
     *
     * @param context Android context
     * @param request The configured download request
     * @throws IllegalStateException if DownloadManager is unavailable
     */
    private fun enqueueDownload(context: Context, request: DownloadManager.Request) {
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: throw IllegalStateException("DownloadManager service unavailable")

        downloadManager.enqueue(request)
    }

    /**
     * Shows a success toast message to the user.
     *
     * @param context Android context
     */
    private fun showSuccessToast(context: Context) {
        Toast.makeText(
            context,
            Constants.Download.DOWNLOADING_MESSAGE,
            Toast.LENGTH_SHORT
        ).show()
    }

    /**
     * Shows an error toast message to the user.
     *
     * @param context Android context
     * @param errorMessage The error message to display (nullable)
     */
    private fun showErrorToast(context: Context, errorMessage: String?) {
        val message = if (errorMessage.isNullOrBlank()) {
            Constants.ErrorMessages.UNKNOWN_NETWORK_ERROR
        } else {
            "${Constants.ErrorMessages.DOWNLOAD_FAILED_PREFIX}$errorMessage"
        }

        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}
