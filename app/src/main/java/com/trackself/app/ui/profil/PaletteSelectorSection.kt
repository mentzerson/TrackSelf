package com.trackself.app.ui.profil

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackself.app.ui.components.TrackSelfIcons
import com.trackself.app.ui.theme.AppColorPalette
import com.trackself.app.ui.theme.PaletteScheme
import com.trackself.app.ui.theme.THEME_MORPH_MILLIS
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.triggerSelectionHaptic
import kotlin.math.hypot

private const val PALETTE_COLUMNS = 2
private const val BORDER_SWEEP_MILLIS = 6_000
private const val PRESSED_SCALE = 0.96f
private val PaletteCardRadius = 16.dp

/**
 * Choix de la palette : grille fixe de 2 colonnes, chaque carte montrant un aperçu dans le mode clair ou
 * sombre actif. [isVisible] coupe la bordure animée quand la page Profil reste composée hors écran.
 */
@Composable
internal fun PaletteSelectorSection(
    selectedPalette: AppColorPalette,
    isDarkMode: Boolean,
    isVisible: Boolean,
    onSelectPalette: (AppColorPalette) -> Unit
) {
    val colors = TrackSelfThemeTokens.colors
    val context = LocalContext.current
    val view = LocalView.current
    val darkFraction by animateFloatAsState(
        targetValue = if (isDarkMode) 1f else 0f,
        animationSpec = tween(durationMillis = THEME_MORPH_MILLIS, easing = FastOutSlowInEasing),
        label = "palettePreviewMode"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = TrackSelfIcons.Palette,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Palette",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = selectedPalette.displayName,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppColorPalette.entries.chunked(PALETTE_COLUMNS).forEach { rowPalettes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowPalettes.forEach { palette ->
                        val selected = palette == selectedPalette
                        PalettePreviewCard(
                            palette = palette,
                            darkFraction = darkFraction,
                            selected = selected,
                            animateBorder = selected && isVisible,
                            onClick = {
                                if (!selected) {
                                    triggerSelectionHaptic(context, view)
                                    onSelectPalette(palette)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PalettePreviewCard(
    palette: AppColorPalette,
    darkFraction: Float,
    selected: Boolean,
    animateBorder: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    fun preview(pick: (PaletteScheme) -> Color): Color =
        lerp(pick(palette.light), pick(palette.dark), darkFraction)

    val interactionSource = remember { MutableInteractionSource() }
    val accent = preview { it.accent }
    val secondary = preview { it.secondary }
    val textPrimary = preview { it.textPrimary }
    val cardScale = rememberSelectionScale(selected, interactionSource)
    val selectionFraction = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "paletteSelection"
    )
    val sweepAngle: State<Float>? = if (animateBorder) rememberBorderSweep() else null

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale.value
                scaleY = cardScale.value
            }
            .clip(RoundedCornerShape(PaletteCardRadius))
            .paletteCardBackground(
                fill = preview { it.background },
                idleBorder = TrackSelfThemeTokens.colors.border,
                accent = accent,
                secondary = secondary,
                selection = selectionFraction,
                sweepAngle = sweepAngle
            )
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(preview { it.card })
                .padding(horizontal = 9.dp, vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(52.dp)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(secondary)
                    )
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(preview { it.surfaceHighlight })
                    )
                }
            }
            PaletteCheckBadge(
                visible = selected,
                fill = accent,
                checkTint = preview { it.onAccent },
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        Spacer(Modifier.height(8.dp))

        // La taille s'ajuste pour que le nom tienne toujours en entier, même avec une grande police système.
        BasicText(
            text = palette.displayName,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = { textPrimary },
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.sp, stepSize = 0.5.sp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PaletteCheckBadge(
    visible: Boolean,
    fill: Color,
    checkTint: Color,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(
            initialScale = 0.5f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ) + fadeIn(tween(durationMillis = 140)),
        exit = scaleOut(targetScale = 0.6f, animationSpec = tween(durationMillis = 120)) +
            fadeOut(tween(durationMillis = 120))
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(fill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = checkTint,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
            )
        }
    }
}

/** Enfoncement au toucher, puis rebond à la sélection. Aucun rebond à la première composition. */
@Composable
private fun rememberSelectionScale(
    selected: Boolean,
    interactionSource: MutableInteractionSource
): Animatable<Float, *> {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    var wasSelected by remember { mutableStateOf(selected) }

    LaunchedEffect(pressed, selected) {
        val justSelected = selected && !wasSelected
        wasSelected = selected
        if (pressed || justSelected) {
            scale.animateTo(PRESSED_SCALE, animationSpec = tween(durationMillis = 70))
        }
        if (!pressed) {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    return scale
}

/** S'arrête d'elle-même quand Android désactive les animations (échelle de durée à 0). */
@Composable
private fun rememberBorderSweep(): State<Float> =
    rememberInfiniteTransition(label = "paletteBorder").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = BORDER_SWEEP_MILLIS, easing = LinearEasing)),
        label = "paletteBorderAngle"
    )

/**
 * Fond et bordure de la carte. [selection] et [sweepAngle] ne sont lus que dans `onDrawBehind` :
 * chaque image de l'animation redessine la carte sans recomposition ni nouvelle mesure.
 */
private fun Modifier.paletteCardBackground(
    fill: Color,
    idleBorder: Color,
    accent: Color,
    secondary: Color,
    selection: State<Float>,
    sweepAngle: State<Float>?
): Modifier = drawWithCache {
    val radius = PaletteCardRadius.toPx()
    val idleWidth = 1.dp.toPx()
    val activeWidth = 2.dp.toPx()
    val sweepRadius = hypot(size.width, size.height) / 2f
    val sweepBrush = Brush.sweepGradient(
        colors = listOf(accent, secondary, accent),
        center = Offset(size.width / 2f, size.height / 2f)
    )
    onDrawBehind {
        val fraction = selection.value
        drawRect(idleBorder)
        if (fraction > 0f) {
            rotate(degrees = sweepAngle?.value ?: 0f) {
                drawCircle(brush = sweepBrush, radius = sweepRadius, alpha = fraction)
            }
        }
        val inset = idleWidth + (activeWidth - idleWidth) * fraction
        drawRoundRect(
            color = fill,
            topLeft = Offset(inset, inset),
            size = Size(size.width - 2 * inset, size.height - 2 * inset),
            cornerRadius = CornerRadius(radius - inset)
        )
    }
}
