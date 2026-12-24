package com.vanilletee.peek

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.vanilletee.peek.extraction.ContentIntent
import com.vanilletee.peek.ui.screens.PeekScreen
import com.vanilletee.peek.ui.theme.PeekTheme
import com.vanilletee.peek.utils.Constants

/**
 * Main activity for the Peek application.
 *
 * This activity serves as the entry point for viewing TikTok and Instagram content.
 * It receives shared URLs via intent and displays them in a transparent overlay.
 *
 * Principles applied:
 * - SRP: Solely responsible for activity lifecycle and delegation to Compose UI
 * - Fail Fast: Validates intent data immediately and exits if invalid
 * - Separation of Concerns: Delegates all UI logic to PeekScreen composable
 *
 * @see PeekScreen for the main UI implementation
 */
class PeekActivity : ComponentActivity() {

    /**
     * Initializes the activity and sets up the Compose UI.
     *
     * Validates that a URL was provided via intent data. If no URL is present,
     * displays an error and finishes the activity immediately (Fail Fast principle).
     *
     * @param savedInstanceState Bundle containing the activity's previously saved state
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val contentUrl = extractContentUrl()
        if (contentUrl == null) {
            showErrorAndFinish(Constants.ErrorMessages.NO_URL_PROVIDED)
            return
        }

        setContent {
            PeekTheme {
                PeekScreen(
                    contentUrl = contentUrl,
                    onDismiss = { finish() },
                    onError = { message -> showErrorAndFinish(message) }
                )
            }
        }
    }

    /**
     * Extracts a direct URL or a single supported plain-text shared link.
     *
     * @return The URL string if present, null otherwise
     */
    private fun extractContentUrl(): String? {
        return ContentIntent.url(intent)
    }

    /**
     * Displays an error message to the user and finishes the activity.
     *
     * Uses a short Toast to provide immediate feedback before closing.
     * This follows the Fail Fast principle - exit immediately on error.
     *
     * @param message The error message to display to the user
     */
    private fun showErrorAndFinish(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        finish()
    }
}
