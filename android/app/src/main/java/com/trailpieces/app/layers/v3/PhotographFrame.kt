package com.trailpieces.app.layers.v3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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

/**
 * Frames a normalized anchor (0–1 across the photograph) in the area above a bottom panel.
 * The same fraction stays on the same part of the picture at any screen size.
 */
internal fun photographFrameOnDetail(
    anchorX: Float,
    anchorY: Float,
    zoom: Float,
    view: Size,
    fitted: Size,
    panelFraction: Float,
): PhotographFrame {
    val scale = zoom.coerceIn(PhotographMinScale, PhotographMaxScale)
    val fromCenter = Offset(
        (anchorX.coerceIn(0f, 1f) - 0.5f) * fitted.width,
        (anchorY.coerceIn(0f, 1f) - 0.5f) * fitted.height,
    )
    val viewCenter = Offset(view.width / 2f, view.height / 2f)
    val visible = (1f - panelFraction).coerceIn(0.45f, 1f)
    val target = Offset(view.width / 2f, view.height * visible / 2f)
    val offset = target - viewCenter - fromCenter * scale
    val window = Rect(0f, 0f, view.width, view.height * visible)
    return photographClampToWindow(scale, offset, window, view, fitted)
}

/** Where a normalized anchor lands on screen for the current scale and pan. */
internal fun photographAnchorViewPoint(
    anchorX: Float,
    anchorY: Float,
    scale: Float,
    pan: Offset,
    view: Size,
    fitted: Size,
): Offset {
    val fromCenter = Offset(
        (anchorX.coerceIn(0f, 1f) - 0.5f) * fitted.width,
        (anchorY.coerceIn(0f, 1f) - 0.5f) * fitted.height,
    )
    val viewCenter = Offset(view.width / 2f, view.height / 2f)
    return viewCenter + fromCenter * scale + pan
}

/**
 * Keeps the photograph covering [window]. A picture smaller than that window
 * is centered in it, so a bottom panel does not hide the subject.
 */
internal fun photographClampToWindow(
    scale: Float,
    offset: Offset,
    window: Rect,
    view: Size,
    fitted: Size,
): PhotographFrame {
    val next = scale.coerceIn(PhotographMinScale, PhotographMaxScale)
    val contentW = fitted.width * next
    val contentH = fitted.height * next
    val viewCenter = Offset(view.width / 2f, view.height / 2f)
    return PhotographFrame(
        next,
        Offset(
            clampAxis(offset.x, contentW, viewCenter.x, window.left, window.right),
            clampAxis(offset.y, contentH, viewCenter.y, window.top, window.bottom),
        ),
    )
}

private fun clampAxis(
    offset: Float,
    content: Float,
    viewCenter: Float,
    windowStart: Float,
    windowEnd: Float,
): Float {
    val windowSize = (windowEnd - windowStart).coerceAtLeast(0f)
    if (content <= windowSize + 0.5f) {
        val desiredStart = windowStart + (windowSize - content) / 2f
        return desiredStart - viewCenter + content / 2f
    }
    val min = windowEnd - viewCenter - content / 2f
    val max = windowStart - viewCenter + content / 2f
    return offset.coerceIn(min, max)
}

/** "1×" on the whole photograph, "2.4×" once it is in between. */
internal fun photographZoomLabel(scale: Float): String {
    val tenths = (scale * 10f).roundToInt().coerceAtLeast(0)
    val whole = tenths / 10
    val frac = tenths % 10
    return if (frac == 0) "$whole×" else "$whole.$frac×"
}
