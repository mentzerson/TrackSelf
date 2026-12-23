package com.trackself.app.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val GLOW_PEAK_ALPHA_DARK = 0.14f
private const val GLOW_PEAK_ALPHA_LIGHT = 0.075f
private const val GLOW_STOP_COUNT = 8

// Le halo s'éteint aussi vers le haut : les écrans commencent sous la barre d'état, un halo coupé net
// à cet endroit y dessinerait une couture.
private const val GLOW_CENTER_Y = 0.18f
private const val GLOW_RADIUS_Y = 0.20f
private const val GLOW_RADIUS_X = 0.90f

private const val SHIMMER_ALPHA = 0.26f
private const val SHIMMER_PASSES = 2
private const val SHIMMER_PASS_MILLIS = 700
private const val SHIMMER_SLOPE = 0.4f

/** Faux quand l'utilisateur (ou l'économie d'énergie) a désactivé les animations Android. */
fun areSystemAnimationsEnabled(): Boolean = ValueAnimator.areAnimatorsEnabled()

/** Interpolé sur la luminance du fond, elle-même animée : pas de saut pendant le fondu clair/sombre. */
internal fun ambientGlowPeakAlpha(backgroundLuminance: Float, boost: Float = 0f): Float {
    val light = backgroundLuminance.coerceIn(0f, 1f)
    return (GLOW_PEAK_ALPHA_DARK + (GLOW_PEAK_ALPHA_LIGHT - GLOW_PEAK_ALPHA_DARK) * light + boost)
        .coerceIn(0f, 1f)
}

/** Intensité du halo selon la distance au centre : 1 au centre, 0 au bord, sans cassure visible. */
internal fun glowFalloff(distance: Float): Float {
    val t = distance.coerceIn(0f, 1f)
    return 1f - t * t * (3f - 2f * t)
}

/** Décalage horizontal du reflet : hors du badge à 0 (à gauche) comme à 1 (à droite). */
internal fun shimmerOffset(progress: Float, width: Float, height: Float, bandWidth: Float): Float {
    val start = -bandWidth * (1f + SHIMMER_SLOPE * SHIMMER_SLOPE)
    val end = width + height * SHIMMER_SLOPE
    return start + (end - start) * progress.coerceIn(0f, 1f)
}

/**
 * Halo statique en haut de l'écran, à poser juste après le fond. Redessiné seulement si la taille ou les
 * couleurs du thème changent, donc aucun coût au repos. [boost] s'ajoute à l'opacité maximale.
 */
@Composable
fun Modifier.ambientAccentGlow(boost: Float = 0f): Modifier {
    val colors = TrackSelfThemeTokens.colors
    val inner = colors.accent
    val outer = colors.secondary
    val peakAlpha = ambientGlowPeakAlpha(colors.background.luminance(), boost)

    return this then remember(inner, outer, peakAlpha) {
        Modifier.drawWithCache {
            val radiusX = size.width * GLOW_RADIUS_X
            val radiusY = size.height * GLOW_RADIUS_Y
            if (radiusX <= 0f || radiusY <= 0f) {
                onDrawBehind {}
            } else {
                val center = Offset(size.width / 2f, size.height * GLOW_CENTER_Y)
                val stops = List(GLOW_STOP_COUNT + 1) { index ->
                    val distance = index / GLOW_STOP_COUNT.toFloat()
                    lerp(inner, outer, distance).copy(alpha = peakAlpha * glowFalloff(distance))
                }
                val brush = Brush.radialGradient(colors = stops, center = center, radius = radiusX)
                onDrawBehind {
                    scale(scaleX = 1f, scaleY = radiusY / radiusX, pivot = center) {
                        drawCircle(brush = brush, radius = radiusX, center = center)
                    }
                }
            }
        }
    }
}

/**
 * Reflet diagonal qui traverse un badge deux fois puis s'arrête. À placer après `clip` et `background`.
 * Ne dessine rien quand [enabled] est faux, une fois terminé, ou si les animations sont désactivées.
 */
@Composable
fun Modifier.accentShimmer(
    color: Color,
    enabled: Boolean = true,
    startDelayMillis: Long = 0L
): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(enabled) {
        progress.snapTo(0f)
        if (!enabled || !areSystemAnimationsEnabled()) return@LaunchedEffect
        delay(startDelayMillis)
        repeat(SHIMMER_PASSES) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(SHIMMER_PASS_MILLIS, easing = FastOutSlowInEasing))
        }
    }

    return this then remember(color) {
        Modifier.drawWithCache {
            val bandWidth = (size.width * 0.5f).coerceAtLeast(12.dp.toPx())
            val brush = Brush.linearGradient(
                colors = listOf(
                    color.copy(alpha = 0f),
                    color.copy(alpha = SHIMMER_ALPHA),
                    color.copy(alpha = 0f)
                ),
                start = Offset.Zero,
                end = Offset(bandWidth, bandWidth * SHIMMER_SLOPE)
            )
            onDrawWithContent {
                drawContent()
                val value = progress.value
                if (value > 0f && value < 1f) {
                    val offset = shimmerOffset(value, size.width, size.height, bandWidth)
                    translate(left = offset) {
                        drawRect(brush = brush, topLeft = Offset(-offset, 0f), size = size)
                    }
                }
            }
        }
    }
}
