package com.trailpieces.app.layers.v3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.roundToInt

/** 1× is the fitted photograph. Pinch, buttons, and double-tap stay inside this range. */
internal const val PhotographMinScale = 1f
internal const val PhotographMaxScale = 4f
internal const val PhotographDoubleTapScale = 2.5f
internal const val PhotographZoomStep = 1.25f

internal data class PhotographFrame(val scale: Float, val offset: Offset)

/** Whole photograph inside the view. Wide frames letterbox; tall frames fill the height. */
internal fun photographFitSize(imageWidth: Float, imageHeight: Float, viewWidth: Float, viewHeight: Float): Size {
    if (imageWidth <= 0f || imageHeight <= 0f || viewWidth <= 0f || viewHeight <= 0f) return Size.Zero
    val aspect = imageWidth / imageHeight
    val viewAspect = viewWidth / viewHeight
    return if (aspect >= viewAspect) {
        Size(viewWidth, viewWidth / aspect)
    } else {
        Size(viewHeight * aspect, viewHeight)
    }
}

/** Stops a zoomed photograph from sliding far enough to open an empty gap. */
internal fun photographClamp(scale: Float, offset: Offset, view: Size, fitted: Size): PhotographFrame {
    val next = scale.coerceIn(PhotographMinScale, PhotographMaxScale)
    val contentW = fitted.width * next
    val contentH = fitted.height * next
    val maxX = ((contentW - view.width) / 2f).coerceAtLeast(0f)
    val maxY = ((contentH - view.height) / 2f).coerceAtLeast(0f)
    return PhotographFrame(
        next,
        Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY)),
    )
}

/**
 * Changes scale while keeping the photograph point under [focal] (view coordinates) still.
 * [focal] is where the finger is, so a pinch or a double-tap grows around that spot.
 */
internal fun photographZoomTo(
    frame: PhotographFrame,
    scale: Float,
    focal: Offset,
    view: Size,
    fitted: Size,
): PhotographFrame {
    val next = scale.coerceIn(PhotographMinScale, PhotographMaxScale)
    val center = Offset(view.width / 2f, view.height / 2f)
    val fromCenter = focal - center
    val ratio = if (frame.scale == 0f) 1f else next / frame.scale
    val offset = fromCenter * (1f - ratio) + frame.offset * ratio
    return photographClamp(next, offset, view, fitted)
}

internal fun photographStep(frame: PhotographFrame, factor: Float, view: Size, fitted: Size): PhotographFrame {
    val center = Offset(view.width / 2f, view.height / 2f)
    return photographZoomTo(frame, frame.scale * factor, center, view, fitted)
}

/** "1×" on the whole photograph, "2.4×" once it is in between. */
internal fun photographZoomLabel(scale: Float): String {
    val tenths = (scale * 10f).roundToInt().coerceAtLeast(0)
    val whole = tenths / 10
    val frac = tenths % 10
    return if (frac == 0) "$whole×" else "$whole.$frac×"
}
