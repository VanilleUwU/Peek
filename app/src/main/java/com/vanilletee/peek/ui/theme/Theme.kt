package com.vanilletee.peek.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Default dark color scheme for the application.
 * Used on devices running Android 11 and below, or when dynamic colors are unavailable.
 */
private val DarkColorScheme = darkColorScheme()

/**
 * Default light color scheme for the application.
 * Used on devices running Android 11 and below, or when dynamic colors are unavailable.
 */
private val LightColorScheme = lightColorScheme()

/**
 * Main theme composable for the Peek application.
 *
 * This theme implements Material 3 (Material You) design system with support for:
 * - Dynamic color schemes (Android 12+)
 * - Dark and light themes
 * - System theme preferences
 *
 * Theme Behavior:
 * - On Android 12+ (API 31+): Uses dynamic colors derived from system wallpaper
 * - On Android 11 and below: Uses predefined Material 3 color schemes
 * - Automatically respects system dark/light theme preference
 *
 * Material 3 Features:
 * - Dynamic color generation from user's wallpaper
 * - Enhanced contrast and accessibility
 * - Improved color harmonization
 * - Tonal surface colors
 *
 * Principles applied:
 * - Adaptability: Respects user's system preferences
 * - Accessibility: Uses Material 3's built-in accessibility features
 * - Modern Design: Implements latest Material Design guidelines
 * - Consistency: Single theme source for entire application
 *
 * @param darkTheme Whether to use dark theme. Defaults to system preference via [isSystemInDarkTheme]
 * @param content The composable content to be themed
 *
 * @see MaterialTheme for the underlying theme implementation
 * @see dynamicDarkColorScheme for Android 12+ dark theme colors
 * @see dynamicLightColorScheme for Android 12+ light theme colors
 */
@Composable
fun PeekTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        // Use dynamic colors on Android 12+ (minSdk is 31, so always available on target devices)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
        }
        // Fallback to predefined color schemes on older devices
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
