package com.vanilletee.peek.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.vanilletee.peek.utils.Constants

/**
 * Container component that wraps video content with a styled border and rounded corners.
 *
 * This container provides a visually appealing frame for video content with:
 * - Rounded corners (24dp radius)
 * - Gradient border using Material 3 theme colors
 * - 9:16 aspect ratio (vertical video format)
 * - Black background
 * - Click consumption to prevent accidental dismissal
 *
 * The gradient border cycles through primary, tertiary, secondary, and back to primary colors
 * for a modern, dynamic appearance.
 *
 * Principles applied:
 * - Composition: Wraps arbitrary content via function parameter
 * - DRY: Centralizes video container styling
 * - Separation of Concerns: Handles only visual presentation
 *
 * @param content The composable content to display within the container (typically video player)
 *
 * @see Constants.Dimensions for dimension constants
 */
@Composable
fun VideoContainer(content: @Composable () -> Unit) {
    val containerShape = RoundedCornerShape(Constants.Dimensions.CORNER_RADIUS_LARGE)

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
            .fillMaxWidth(Constants.Dimensions.VIDEO_CONTAINER_WIDTH_FRACTION)
            .aspectRatio(Constants.Dimensions.VIDEO_ASPECT_RATIO)
            .border(
                width = Constants.Dimensions.BORDER_WIDTH_MEDIUM,
                brush = borderGradient,
                shape = containerShape
            )
            .padding(Constants.Dimensions.BORDER_WIDTH_MEDIUM)
            .clip(containerShape)
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {} // Consume clicks to prevent parent dismissal
            )
    ) {
        content()
    }
}
