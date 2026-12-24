package com.trackself.app.ui.components

import com.trackself.app.ui.components.TrackSelfIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackself.app.ui.theme.TrackSelfThemeTokens
import com.trackself.app.util.FormatUtils
import kotlin.math.roundToInt

fun applyNumericKeypadInput(
    current: String,
    key: String,
    allowDecimal: Boolean,
    maxLength: Int = 6,
    maxDecimals: Int = 2
): String {
    if (key == ".") {
        if (!allowDecimal || current.contains('.')) return current
        return if (current.isEmpty()) "0." else "$current."
    }
    if (key.length != 1 || key[0] !in '0'..'9') return current
    if (current == "0") return key
    val dotIdx = current.indexOf('.')
    if (dotIdx >= 0 && current.length - dotIdx - 1 >= maxDecimals) return current
    if (current.length >= maxLength) return current
    return current + key
}

fun applyNumericKeypadBackspace(current: String): String = current.dropLast(1)

fun applyNumericKeypadStep(
    current: String,
    fallbackHint: String = "",
    delta: Double,
    allowDecimal: Boolean,
    minValue: Double = 0.0,
    maxValue: Double? = null
): String {
    val base = current.replace(",", ".").toDoubleOrNull()
        ?: fallbackHint.replace(",", ".").toDoubleOrNull()
        ?: 0.0
    var next = (base + delta).coerceAtLeast(minValue)
    if (maxValue != null) {
        next = next.coerceAtMost(maxValue)
    }
    return if (allowDecimal) {
        if (next <= 0.0) "0" else FormatUtils.formatWeightInput(next)
    } else {
        next.roundToInt().toString()
    }
}

fun applyRepRangeKeypadInput(
    current: String,
    key: String,
    maxLength: Int = 7
): String {
    if (key == "-") {
        if (current.isNotEmpty() && !current.contains('-') && current.length < maxLength) {
            return "$current-"
        }
        return current
    }
    if (key.length == 1 && key[0] in '0'..'9' && current.length < maxLength) {
        return if (current == "0") key else current + key
    }
    return current
}

fun applyRepRangeKeypadStep(current: String, delta: Int): String {
    val trimmed = current.trim()
    if (trimmed.isEmpty()) return if (delta >= 0) "8" else "1"
    if (trimmed.contains('-')) {
        val parts = trimmed.split('-')
        if (parts.size == 2) {
            val start = parts[0].toIntOrNull()
            val end = parts[1].toIntOrNull()
            if (start != null && end != null) {
                return "${(start + delta).coerceAtLeast(1)}-${(end + delta).coerceAtLeast(1)}"
            }
        }
        return current
    }
    val single = trimmed.toIntOrNull() ?: return current
    return (single + delta).coerceAtLeast(1).toString()
}

@Composable
fun TrackSelfNumericKeypadOverlay(
    visible: Boolean,
    allowDecimal: Boolean = true,
    separatorKey: String? = if (allowDecimal) "." else null,
    stepDelta: Double = if (allowDecimal) 2.5 else 1.0,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onStep: (Double) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = expandVertically(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Bottom
        ),
        exit = shrinkVertically(
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Bottom
        )
    ) {
        TrackSelfNumericKeypad(
            allowDecimal = allowDecimal,
            separatorKey = separatorKey,
            stepDelta = stepDelta,
            onDigit = onDigit,
            onBackspace = onBackspace,
            onStep = onStep,
            onConfirm = onConfirm,
            onDismiss = onDismiss
        )
    }
}

@Composable
fun TrackSelfNumericKeypad(
    allowDecimal: Boolean = true,
    separatorKey: String? = if (allowDecimal) "." else null,
    stepDelta: Double = if (allowDecimal) 2.5 else 1.0,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onStep: (Double) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TrackSelfThemeTokens.colors
    val haptic = LocalHapticFeedback.current

    @Composable
    fun DigitKey(
        label: String,
        keyModifier: Modifier = Modifier,
        onClick: () -> Unit
    ) {
        Box(
            modifier = keyModifier
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.cardElevated)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary
            )
        }
    }

    @Composable
    fun ActionIconKey(
        icon: ImageVector,
        contentDescription: String,
        backgroundColor: Color,
        tintColor: Color,
        keyModifier: Modifier = Modifier,
        onClick: () -> Unit
    ) {
        Box(
            modifier = keyModifier
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(backgroundColor)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tintColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(colors.card)
            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: 1, 2, 3, Hide keyboard
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DigitKey("1", Modifier.weight(1f)) { onDigit("1") }
            DigitKey("2", Modifier.weight(1f)) { onDigit("2") }
            DigitKey("3", Modifier.weight(1f)) { onDigit("3") }
            ActionIconKey(
                icon = TrackSelfIcons.KeyboardHide,
                contentDescription = "Fermer le clavier",
                backgroundColor = colors.cardElevated,
                tintColor = colors.textPrimary,
                keyModifier = Modifier.weight(1f),
                onClick = onDismiss
            )
        }

        // Row 2: 4, 5, 6, +
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DigitKey("4", Modifier.weight(1f)) { onDigit("4") }
            DigitKey("5", Modifier.weight(1f)) { onDigit("5") }
            DigitKey("6", Modifier.weight(1f)) { onDigit("6") }
            ActionIconKey(
                icon = Icons.Rounded.Add,
                contentDescription = "Augmenter",
                backgroundColor = colors.cardElevated,
                tintColor = colors.textPrimary,
                keyModifier = Modifier.weight(1f),
                onClick = { onStep(+stepDelta) }
            )
        }

        // Row 3: 7, 8, 9, -
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DigitKey("7", Modifier.weight(1f)) { onDigit("7") }
            DigitKey("8", Modifier.weight(1f)) { onDigit("8") }
            DigitKey("9", Modifier.weight(1f)) { onDigit("9") }
            ActionIconKey(
                icon = TrackSelfIcons.Remove,
                contentDescription = "Diminuer",
                backgroundColor = colors.cardElevated,
                tintColor = colors.textPrimary,
                keyModifier = Modifier.weight(1f),
                onClick = { onStep(-stepDelta) }
            )
        }

        // Row 4: (separator or blank), 0, Backspace, Check
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (separatorKey != null) {
                DigitKey(separatorKey, Modifier.weight(1f)) { onDigit(separatorKey) }
            } else {
                Spacer(Modifier.weight(1f))
            }
            DigitKey("0", Modifier.weight(1f)) { onDigit("0") }
            ActionIconKey(
                icon = TrackSelfIcons.Backspace,
                contentDescription = "Effacer",
                backgroundColor = Color.Transparent,
                tintColor = colors.textPrimary,
                keyModifier = Modifier.weight(1f),
                onClick = onBackspace
            )
            ActionIconKey(
                icon = Icons.Rounded.Check,
                contentDescription = "Valider",
                backgroundColor = colors.emerald,
                tintColor = colors.onSecondary,
                keyModifier = Modifier.weight(1f),
                onClick = onConfirm
            )
        }

        // Bottom-right collapse chevron
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Réduire",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Blinking caret of the focused numeric field. The alpha is only read in the layer block,
 * so blinking never recomposes the field around it. Compose it only while the field is selected.
 */
@Composable
internal fun NumericKeypadCursor() {
    val cursorAlpha = rememberInfiniteTransition(label = "numericKeypadCursor").animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520),
            repeatMode = RepeatMode.Reverse
        ),
        label = "numericKeypadCursorAlpha"
    )
    Box(
        modifier = Modifier
            .width(2.dp)
            .height(18.dp)
            .graphicsLayer { alpha = cursorAlpha.value }
            .background(TrackSelfThemeTokens.colors.accent)
    )
}

@Composable
fun TrackSelfNumericField(
    label: String?,
    value: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    suffix: String = ""
) {
    val colors = TrackSelfThemeTokens.colors
    val labelColor by animateColorAsState(
        targetValue = if (isSelected) colors.accent else colors.textSecondary,
        animationSpec = tween(durationMillis = 160),
        label = "numericFieldLabelColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.accent else colors.border,
        animationSpec = tween(durationMillis = 160),
        label = "numericFieldBorderColor"
    )

    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.cardElevated)
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary.copy(alpha = 0.35f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (value.isNotEmpty()) {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isSelected) {
                        Spacer(Modifier.width(1.dp))
                        NumericKeypadCursor()
                    }
                }
                if (suffix.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = suffix,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
