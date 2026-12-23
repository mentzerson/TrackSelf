package com.trackself.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.exp
import kotlin.math.ln

// -----------------------------------------------------------------------------
// Selection (floating tooltip)
// -----------------------------------------------------------------------------

/**
 * Selected point of a line chart. The selection belongs to the points it was made on: as soon as
 * the chart shows other data, [indexIn] returns null, so no tooltip can outlive its point.
 */
@Stable
class ChartSelectionState {
    private data class Selection(val points: List<ChartPoint>, val index: Int)

    private var selection by mutableStateOf<Selection?>(null)

    /** Plot area of the chart, read only when a press has to be located. */
    internal var plotCoordinates: LayoutCoordinates? = null

    val hasSelection: Boolean get() = selection != null

    fun indexIn(points: List<ChartPoint>): Int? =
        selection?.takeIf { it.index in points.indices && it.points == points }?.index

    fun select(points: List<ChartPoint>, index: Int) {
        selection = Selection(points, index)
    }

    fun toggle(points: List<ChartPoint>, index: Int) {
        if (indexIn(points) == index) clear() else select(points, index)
    }

    fun clear() {
        selection = null
    }
}

/** Presses inside the plot are left to the chart itself; any other press closes the tooltip. */
internal fun shouldDismissChartSelection(
    hasSelection: Boolean,
    press: Offset,
    plotBounds: Rect?
): Boolean = hasSelection && (plotBounds == null || !plotBounds.contains(press))

/**
 * Closes the tooltip of [selection] on any press outside its chart. The press is only observed
 * (initial pass, never consumed), so scrolling and clicks keep working underneath.
 */
@Composable
fun Modifier.dismissChartSelectionOnOutsidePress(selection: ChartSelectionState): Modifier {
    val container = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return this
        .onGloballyPositioned { container[0] = it }
        .pointerInput(selection) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (!selection.hasSelection) return@awaitEachGesture
                val root = container[0]?.takeIf { it.isAttached }
                val plot = selection.plotCoordinates?.takeIf { it.isAttached }
                val plotBounds = if (root != null && plot != null) root.localBoundingBoxOf(plot) else null
                if (shouldDismissChartSelection(selection.hasSelection, down.position, plotBounds)) {
                    selection.clear()
                }
            }
        }
}

// -----------------------------------------------------------------------------
// Y bounds
// -----------------------------------------------------------------------------

internal data class LineChartBounds(val min: Double, val max: Double) {
    /** Never zero, so values can always be normalized. */
    val span: Double get() = (max - min).coerceAtLeast(0.1)
}

internal fun computeLineChartBounds(values: List<Double>): LineChartBounds {
    val finite = values.filter { it.isFinite() }
    if (finite.isEmpty()) return LineChartBounds(0.0, 1.0)
    val low = finite.min()
    val high = finite.max()
    val padding = if (high == low) (high * 0.05).coerceAtLeast(1.0) else (high - low) * 0.2
    return LineChartBounds(min = (low - padding).coerceAtLeast(0.0), max = high + padding)
}

// -----------------------------------------------------------------------------
// Window morph (zoom between two windows of the same history)
// -----------------------------------------------------------------------------

/**
 * True when one list is the most recent part of the other, i.e. both are windows ending on the same
 * point. Going from one to the other is then a plain zoom anchored on the right edge.
 */
internal fun canMorphBetween(from: List<ChartPoint>, to: List<ChartPoint>): Boolean {
    val shared = minOf(from.size, to.size)
    if (shared < 2) return false
    val fromOffset = from.size - shared
    val toOffset = to.size - shared
    return (0 until shared).all { i ->
        val a = from[fromOffset + i]
        val b = to[toOffset + i]
        a.value == b.value && a.label == b.label
    }
}

/** Portion of the history visible in the plot. [logIntervals] is ln(visible points - 1). */
internal data class LineChartViewport(
    val min: Double,
    val span: Double,
    val logIntervals: Double,
    val dotScale: Float
)

internal fun lineChartViewport(bounds: LineChartBounds, count: Int, dotScale: Float) = LineChartViewport(
    min = bounds.min,
    span = bounds.span,
    logIntervals = ln((count - 1).coerceAtLeast(1).toDouble()),
    dotScale = dotScale
)

internal fun lerpViewport(from: LineChartViewport, to: LineChartViewport, t: Float) = LineChartViewport(
    min = from.min + (to.min - from.min) * t,
    span = from.span + (to.span - from.span) * t,
    logIntervals = from.logIntervals + (to.logIntervals - from.logIntervals) * t,
    dotScale = from.dotScale + (to.dotScale - from.dotScale) * t
)

/** Maps a series laid out for its own bounds into another viewport. */
internal data class LineSeriesTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translateX: Float,
    val translateY: Float
) {
    fun map(point: Offset): Offset = Offset(point.x * scaleX + translateX, point.y * scaleY + translateY)
}

internal fun computeSeriesTransform(
    seriesBounds: LineChartBounds,
    seriesCount: Int,
    viewport: LineChartViewport,
    width: Float,
    height: Float,
    zoomScale: Float = 1f,
    panOffsetPx: Float = 0f
): LineSeriesTransform {
    val scaleX = ((seriesCount - 1).coerceAtLeast(1) / exp(viewport.logIntervals)).toFloat()
    val scaleY = (seriesBounds.span / viewport.span).toFloat()
    val rightEdge = width * zoomScale + panOffsetPx
    return LineSeriesTransform(
        scaleX = scaleX,
        scaleY = scaleY,
        translateX = (1f - scaleX) * rightEdge,
        translateY = height * (1f - scaleY - ((seriesBounds.min - viewport.min) / viewport.span).toFloat())
    )
}

/** A running zoom from one window to another; interrupting it restarts from [current]. */
internal class LineChartMorph(
    private val from: LineChartViewport,
    private val to: LineChartViewport
) {
    val progress = Animatable(0f)

    fun current(): LineChartViewport = lerpViewport(from, to, progress.value)
}
