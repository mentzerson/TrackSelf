package com.trackself.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Fraction safe to multiply by a canvas width: always finite and within 0..1. */
internal fun clampBarFraction(fraction: Float): Float =
    if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)

/** Share of [total] filled by [value], at least [minFraction]. Without a valid total, the bar is empty. */
internal fun barFraction(value: Float, total: Float, minFraction: Float = 0f): Float {
    if (value.isNaN() || total.isNaN() || total <= 0f) return 0f
    return clampBarFraction(value / total).coerceAtLeast(clampBarFraction(minFraction))
}

/**
 * Rounded horizontal bar that animates to [fraction]. The animated value is only read while
 * drawing, so neither this bar nor its parent recomposes or relayouts during the animation.
 */
@Composable
internal fun AnimatedMetricBar(
    fraction: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedFraction = animateFloatAsState(
        targetValue = clampBarFraction(fraction),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "metricBar"
    )
    Box(
        modifier = modifier
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(trackColor)
            .drawBehind {
                drawRoundRect(
                    color = color,
                    size = size.copy(width = size.width * clampBarFraction(animatedFraction.value)),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            }
    )
}
