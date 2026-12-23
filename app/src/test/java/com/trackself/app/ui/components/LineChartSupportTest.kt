package com.trackself.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LineChartSupportTest {

    private val history = List(91) { ChartPoint(label = "j$it", value = 80.0 - it * 0.1 + (it % 3) * 0.4) }
    private val week = history.takeLast(8)

    private fun boundsOf(points: List<ChartPoint>) = computeLineChartBounds(points.map { it.value })

    private fun viewportOf(points: List<ChartPoint>) = lineChartViewport(boundsOf(points), points.size, 1f)

    @Test
    fun boundsStayValidForEmptySingleAndIdenticalValues() {
        listOf(emptyList(), listOf(72.5), List(5) { 72.5 }, listOf(Double.NaN, 72.5), listOf(0.0)).forEach { values ->
            val bounds = computeLineChartBounds(values)
            assertTrue("$values", bounds.min.isFinite() && bounds.max.isFinite())
            assertTrue("$values", bounds.max > bounds.min && bounds.span > 0.0)
        }

        val flat = computeLineChartBounds(List(5) { 72.5 })
        assertEquals(72.5 - flat.min, flat.max - 72.5, 1e-9)
    }

    @Test
    fun boundsPadTheRangeOnBothSides() {
        val bounds = computeLineChartBounds(listOf(70.0, 75.0))
        assertEquals(69.0, bounds.min, 1e-9)
        assertEquals(76.0, bounds.max, 1e-9)
    }

    @Test
    fun morphOnlyAppliesToWindowsOfTheSameHistory() {
        assertTrue(canMorphBetween(history, week))
        assertTrue(canMorphBetween(week, history))
        assertFalse(canMorphBetween(history, history.dropLast(1)))
        assertFalse(canMorphBetween(history, history.takeLast(1)))
        assertFalse(canMorphBetween(emptyList(), history))
    }

    @Test
    fun morphStartsAndEndsExactlyOnEachWindowLayout() {
        val width = 600f
        val height = 400f
        val bounds = boundsOf(history)

        fun screen(points: List<ChartPoint>, index: Int): Offset {
            val b = boundsOf(points)
            return Offset(
                pointScreenX(index, points.size, width, 1f, 0f),
                height - ((points[index].value - b.min) / b.span).toFloat() * height
            )
        }

        val from = viewportOf(history)
        val to = viewportOf(week)
        val start = computeSeriesTransform(bounds, history.size, lerpViewport(from, to, 0f), width, height)
        val end = computeSeriesTransform(bounds, history.size, lerpViewport(from, to, 1f), width, height)

        week.indices.forEach { i ->
            val base = screen(history, history.size - week.size + i)
            assertEquals(base.x, start.map(base).x, 0.05f)
            assertEquals(base.y, start.map(base).y, 0.05f)
            assertEquals(screen(week, i).x, end.map(base).x, 0.05f)
            assertEquals(screen(week, i).y, end.map(base).y, 0.05f)
        }
    }

    @Test
    fun transformStaysFiniteForFlatAndSinglePointSeries() {
        val flat = List(3) { ChartPoint("j$it", 70.0) }
        val single = flat.take(1)
        val viewport = lerpViewport(viewportOf(flat), viewportOf(single), 0.5f)
        val transform = computeSeriesTransform(boundsOf(single), 1, viewport, 600f, 400f)
        val mapped = transform.map(Offset(300f, 200f))

        assertTrue(mapped.x.isFinite() && mapped.y.isFinite())
    }

    @Test
    fun onlyPressesOutsideThePlotDismissAnActiveSelection() {
        val plot = Rect(left = 50f, top = 100f, right = 350f, bottom = 300f)

        assertFalse(shouldDismissChartSelection(true, Offset(200f, 200f), plot))
        assertTrue(shouldDismissChartSelection(true, Offset(200f, 320f), plot))
        assertTrue(shouldDismissChartSelection(true, Offset(20f, 200f), plot))
        assertTrue(shouldDismissChartSelection(true, Offset(200f, 200f), null))
        assertFalse(shouldDismissChartSelection(false, Offset(200f, 320f), plot))
    }

    @Test
    fun selectionTogglesAndNeverSurvivesAWindowChange() {
        val state = ChartSelectionState()
        state.toggle(history, 90)
        assertEquals(90, state.indexIn(history))
        assertNull(state.indexIn(week))

        state.toggle(week, 3)
        assertEquals(3, state.indexIn(week))
        assertNull(state.indexIn(history))

        state.toggle(week, 3)
        assertFalse(state.hasSelection)
    }
}
