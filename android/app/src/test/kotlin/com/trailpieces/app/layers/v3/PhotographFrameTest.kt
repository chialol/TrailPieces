package com.trailpieces.app.layers.v3

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotographFrameTest {
    @Test
    fun aWidePhotographFitsTheWidthAndATallOneFillsTheHeight() {
        val wide = photographFitSize(2000f, 1000f, viewWidth = 1000f, viewHeight = 2000f)
        assertEquals(1000f, wide.width, 0.5f)
        assertEquals(500f, wide.height, 0.5f)

        val tall = photographFitSize(1000f, 2000f, viewWidth = 1000f, viewHeight = 2000f)
        assertEquals(1000f, tall.width, 0.5f)
        assertEquals(2000f, tall.height, 0.5f)
    }

    @Test
    fun fitCannotSlideAndAZoomCannotOpenAGap() {
        val view = Size(1000f, 1000f)
        val fitted = Size(1000f, 500f)
        val rested = photographClamp(1f, Offset(400f, 80f), view, fitted)
        assertEquals(1f, rested.scale, 0.001f)
        assertEquals(0f, rested.offset.x, 0.5f)
        assertEquals(0f, rested.offset.y, 0.5f)

        val zoomed = photographClamp(2f, Offset(900f, 40f), view, fitted)
        assertEquals(500f, zoomed.offset.x, 0.5f)
        assertEquals(0f, zoomed.offset.y, 0.5f)
    }

    @Test
    fun zoomKeepsTheFingerOnTheSamePointOfThePhotograph() {
        val view = Size(1000f, 1000f)
        val fitted = Size(1000f, 500f)
        val frame = PhotographFrame(1f, Offset.Zero)
        val focal = Offset(100f, 500f)
        val zoomed = photographZoomTo(frame, 2f, focal, view, fitted)

        val center = Offset(view.width / 2f, view.height / 2f)
        val fromCenter = focal - center
        val imagePoint = (fromCenter - frame.offset) / frame.scale
        val after = imagePoint * zoomed.scale + zoomed.offset
        assertEquals(fromCenter.x, after.x, 0.5f)
        assertEquals(fromCenter.y, after.y, 0.5f)
    }

    @Test
    fun theZoomLabelStaysQuietAtWholeStops() {
        assertEquals("1×", photographZoomLabel(1f))
        assertEquals("1×", photographZoomLabel(1.04f))
        assertEquals("2.4×", photographZoomLabel(2.36f))
        assertEquals("2.5×", photographZoomLabel(PhotographDoubleTapScale))
    }
}
