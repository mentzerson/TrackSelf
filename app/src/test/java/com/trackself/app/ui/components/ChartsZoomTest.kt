package com.trackself.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ChartsZoomTest {

    @Test
    fun applyPinchZoomClampsScaleAndAnchorsCentroid() {
        // Zooming in 2x around center (200f out of 400f) should shift pan to -200f
        val (scale, pan) = applyPinchZoom(
            currentScale = 1f,
            currentPan = 0f,
            zoomChange = 2f,
            panChangeX = 0f,
            centroidX = 200f,
            viewportWidth = 400f,
            maxZoom = 4f
        )
        assertEquals(2f, scale, 0.001f)
        assertEquals(-200f, pan, 0.001f)

        // Clamping to maxZoom
        val (clampedScale, clampedPan) = applyPinchZoom(
            currentScale = 3f,
            currentPan = -400f,
            zoomChange = 3f,
            panChangeX = 0f,
            centroidX = 200f,
            viewportWidth = 400f,
            maxZoom = 4f
        )
        assertEquals(4f, clampedScale, 0.001f)
        val minPan = -(4f - 1f) * 400f
        assertEquals(true, clampedPan in minPan..0f)

        // Zooming back out resets scale to 1f and pan to 0f
        val (resetScale, resetPan) = applyPinchZoom(
            currentScale = 2f,
            currentPan = -200f,
            zoomChange = 0.4f,
            panChangeX = 25f,
            centroidX = 200f,
            viewportWidth = 400f,
            maxZoom = 4f
        )
        assertEquals(1f, resetScale, 0.001f)
        assertEquals(0f, resetPan, 0.001f)
    }

    @Test
    fun pointScreenXAndNearestPointIndexZoomedRoundTrip() {
        val width = 300f
        val count = 11
        val zoom = 2.5f
        val pan = -180f

        for (idx in 0 until count) {
            val screenX = pointScreenX(idx, count, width, zoom, pan)
            val recovered = nearestPointIndexZoomed(screenX, width, count, zoom, pan)
            assertEquals(idx, recovered)
        }
    }

    @Test
    fun computeFloatingTooltipPositionPlacesAboveOrFlipsBelowAndClampsX() {
        // Enough room above -> placed above point
        val above = computeFloatingTooltipPosition(
            pointX = 150f,
            pointY = 120f,
            tooltipWidth = 100f,
            tooltipHeight = 50f,
            containerWidth = 300f,
            containerHeight = 200f,
            gapPx = 14f
        )
        assertEquals(100f, above.x, 0.001f)
        assertEquals(56f, above.y, 0.001f)

        // Near top edge -> flips below point
        val below = computeFloatingTooltipPosition(
            pointX = 15f,
            pointY = 20f,
            tooltipWidth = 100f,
            tooltipHeight = 50f,
            containerWidth = 300f,
            containerHeight = 200f,
            gapPx = 14f
        )
        assertEquals(0f, below.x, 0.001f)
        assertEquals(34f, below.y, 0.001f)

        // Near right edge -> clamped horizontally
        val rightEdge = computeFloatingTooltipPosition(
            pointX = 295f,
            pointY = 150f,
            tooltipWidth = 100f,
            tooltipHeight = 50f,
            containerWidth = 300f,
            containerHeight = 200f,
            gapPx = 14f
        )
        assertEquals(200f, rightEdge.x, 0.001f)
        assertEquals(86f, rightEdge.y, 0.001f)
    }
}
