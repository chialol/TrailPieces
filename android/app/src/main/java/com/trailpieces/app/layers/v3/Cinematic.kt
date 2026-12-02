package com.trailpieces.app.layers.v3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * What the ending card says. The actions under it are a later step.
 */
data class RevealEnding(
    val title: String,
    val location: String,
)

/**
 * The field-guide page opened from the finished photograph.
 * [nextCover] is a Coil model, usually a file. The photographer page is separate
 * and opens only when that profile has been downloaded.
 */
data class FieldGuide(
    val title: String,
    val location: String,
    val paragraphs: List<String>,
    val trailTitle: String,
    val discovered: Int,
    val total: Int,
    val nextTitle: String? = null,
    val nextCover: Any? = null,
)

/**
 * Timings for the ending, measured from the moment the last piece locks.
 * A tap runs [SkipMs] instead of waiting out the rest.
 */
internal object CinematicTiming {
    const val ChromeMs = 2_000
    const val SheenMs = 2_000
    const val PullMs = 2_000
    const val AloneMs = 2_000
    const val CardMs = 3_000
    const val SkipMs = 280
}

/**
 * Gloss that crosses the whole photograph and leaves past the bottom-right.
 * Drawn while the tray and progress fade. Remove this call to drop the gloss.
 */
internal fun DrawScope.drawCinematicSheen(progress: Float) {
    if (progress <= 0f || progress >= 1f) return
    val band = size.minDimension * 0.22f
    val travel = size.width + size.height + band * 2f
    val head = -size.height - band + travel * progress
    drawRect(
        brush = Brush.linearGradient(
            0f to Color.Transparent,
            0.42f to Color.White.copy(alpha = 0f),
            0.5f to Color.White.copy(alpha = 0.4f),
            0.58f to Color.White.copy(alpha = 0f),
            1f to Color.Transparent,
            start = Offset(head, 0f),
            end = Offset(head + size.height, size.height),
        ),
        size = Size(size.width, size.height),
        blendMode = BlendMode.Plus,
    )
}
