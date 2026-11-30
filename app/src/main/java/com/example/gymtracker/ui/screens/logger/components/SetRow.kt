package com.example.gymtracker.ui.screens.logger.components

import com.example.gymtracker.ui.components.atoms.cardColor
import com.example.gymtracker.ui.components.atoms.LocalBehind
import androidx.compose.runtime.CompositionLocalProvider
import com.composables.icons.lucide.Check
import com.example.gymtracker.ui.components.atoms.softFill
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.Lucide
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.gymtracker.data.SetType
import com.example.gymtracker.data.WeightUnit
import com.example.gymtracker.data.displayName
import com.example.gymtracker.data.kgToDisplay
import com.example.gymtracker.ui.components.atoms.AppBadge
import com.example.gymtracker.ui.components.atoms.NumberField
import com.example.gymtracker.ui.format.trimDecimal
import com.example.gymtracker.ui.screens.logger.SetDraft
import com.example.gymtracker.ui.theme.AppText
import com.example.gymtracker.ui.theme.AppTheme
import com.example.gymtracker.ui.theme.Effort
import com.example.gymtracker.ui.theme.Elevation
import com.example.gymtracker.ui.theme.Radius
import com.example.gymtracker.ui.theme.Sizes
import com.example.gymtracker.ui.theme.Spacing

/** The check's nudge: slow rings rippling out from the empty disc's edge until it is ticked. */
private const val PULSE_WAVE_MILLIS = 1400
/** The ring starts on the disc's edge: half its size. */
private const val PULSE_RING_START = 0.5f
/** The check disc inside its 48dp touch target. */
private val CheckDisc = 30.dp
private val PulseRingGrow = 8.dp
private val PulseRingStroke = 2.dp

/** Size tokens local to the set table (sizes, not gaps). */
internal object SetTable {
    val rowMinHeight = 64.dp
    val badge = 40.dp
}

/**
 * One set.
 *
 * Badge (set number, `W` muted, `F` in [Effort]; tap → type menu + Delete set) · weight and reps
 * [NumberField]s (soft filled boxes) · a 48dp check (a soft disc, a green disc with a tick once done).
 * Weight first: "62.5 × 9". A done row carries the full-bleed `doneRow` tint that fades in over
 * 150ms, and its numerals tween from `onSurfaceVariant` to `onSurface`. A PR turns the numerals
 * the accent and adds a `PR` badge. The row draws its own inset so the tint can run edge to edge.
 *
 * Values are underlined numbers, not boxes, so the table reads like a log sheet; the field being
 * typed in gets its box. The [active] set — the next one to do — carries a soft highlight.
 *
 * [pulse] nudges the empty check — slow green rings rippling out from its edge until ticked — when
 * typing has filled the set that would complete its exercise, which is left for the user to tick.
 */
@Composable
fun SetRow(
    index: Int,
    set: SetDraft,
    unit: WeightUnit,
    showWeight: Boolean,
    isPr: Boolean,
    canDelete: Boolean,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onCompletedChange: (Boolean) -> Unit,
    onSetTypeChange: (SetType) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    pulse: Boolean = false,
    onPulseEnd: () -> Unit = {},
    active: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val done = set.isCompleted
    val pulseLevel = remember { Animatable(0f) }
    val endPulse by rememberUpdatedState(onPulseEnd)
    val pulsing = pulse && !done
    LaunchedEffect(pulsing) {
        pulseLevel.snapTo(0f)
        // Rings keep coming until the user ticks the set.
        while (pulsing) {
            pulseLevel.snapTo(0f)
            pulseLevel.animateTo(1f, tween(PULSE_WAVE_MILLIS, easing = LinearOutSlowInEasing))
        }
    }
    LaunchedEffect(done) { if (done && pulse) endPulse() }
    // White on the active row's grey highlight, grey on the white card.
    val checkFill by animateColorAsState(
        when {
            done -> scheme.secondary
            active -> cardColor()
            else -> softFill()
        },
        animationSpec = tween(300),
        label = "checkFill",
    )
    // Fade from the same colour at zero alpha, not Color.Transparent: that is transparent *black*,
    // so the midpoint of the fade is a translucent grey that flashes on the light card.
    val checkTint by animateColorAsState(
        if (done) scheme.onSecondary else scheme.onSecondary.copy(alpha = 0f),
        animationSpec = tween(300),
        label = "checkTint",
    )
    val tint by animateColorAsState(
        AppTheme.extras.doneRow.let { if (done) it else it.copy(alpha = 0f) },
        animationSpec = tween(150),
        label = "doneTint",
    )
    val numeral by animateColorAsState(
        when {
            isPr -> scheme.tertiary
            done -> scheme.onSurface
            else -> scheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "numeral",
    )
    val firstField = Modifier.then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)

    val highlight = softFill()
    val activeFill by animateColorAsState(
        if (active && !done) highlight else highlight.copy(alpha = 0f),
        animationSpec = tween(200),
        label = "activeRow",
    )
    // What the inputs sit on, so a focused field's box contrasts with it.
    val behind = when {
        done -> AppTheme.extras.doneRow
        active -> highlight
        else -> cardColor()
    }
    CompositionLocalProvider(LocalBehind provides behind) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .background(tint)
                .drawBehind {
                    // Inset, rounded: the set you're on, without boxing each field.
                    val inset = Spacing.s.toPx()
                    drawRoundRect(
                        activeFill,
                        topLeft = Offset(inset, 2.dp.toPx()),
                        size = Size(size.width - inset * 2, size.height - 4.dp.toPx()),
                        cornerRadius = CornerRadius(Radius.md.toPx()),
                    )
                }
                .heightIn(min = SetTable.rowMinHeight)
                .padding(start = Spacing.cardPadding, end = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            SetBadge(
                index = index,
                setType = set.setType,
                canDelete = canDelete,
                onSetTypeChange = onSetTypeChange,
                onDelete = onDelete,
            )
            if (showWeight) {
                NumberField(
                    value = set.weightInput,
                    onValueChange = onWeightChange,
                    hint = set.hintWeightKg?.let { trimDecimal(it.kgToDisplay(unit)) },
                    decimal = true,
                    color = numeral,
                    boxed = false,
                    modifier = Modifier.weight(1f).then(firstField),
                )
            }
            Row(
                modifier = Modifier.weight(1f).then(if (showWeight) Modifier else firstField),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberField(
                    value = set.repsInput,
                    onValueChange = onRepsChange,
                    hint = set.hintReps?.toString(),
                    maxLength = 3,
                    color = numeral,
                    boxed = false,
                    modifier = Modifier.weight(1f),
                )
                AnimatedVisibility(
                    visible = isPr,
                    enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.9f),
                    exit = fadeOut(tween(200)),
                ) {
                    AppBadge(
                        "PR",
                        container = scheme.tertiaryContainer,
                        content = scheme.onTertiaryContainer,
                        modifier = Modifier.padding(start = Spacing.s),
                    )
                }
            }
            IconButton(
                onClick = { onCompletedChange(!done) },
                modifier = Modifier.size(Sizes.touchTarget),
            ) {
                Box(
                    Modifier
                        .size(CheckDisc)
                        .drawBehind {
                            val p = pulseLevel.value
                            if (pulsing && p > 0f && p < 1f) {
                                drawCircle(
                                    color = scheme.secondary.copy(alpha = 0.7f * (1f - p)),
                                    radius = size.minDimension * PULSE_RING_START + PulseRingGrow.toPx() * p,
                                    style = Stroke(width = PulseRingStroke.toPx()),
                                )
                            }
                            drawCircle(checkFill)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Lucide.Check,
                        contentDescription = if (done) "Mark set ${index + 1} not done" else "Mark set ${index + 1} done",
                        tint = checkTint,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * 40dp set badge: the set number, or `W` (warm-up, muted) / `F` (failure, [Effort]). Tap opens
 * Warm-up / Working / Failure / — / Delete set, so any set can be removed, not only the last.
 */
@Composable
private fun SetBadge(
    index: Int,
    setType: SetType,
    canDelete: Boolean,
    onSetTypeChange: (SetType) -> Unit,
    onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val (label, color) = when (setType) {
        SetType.Working -> "${index + 1}" to scheme.onSurface
        SetType.Warmup -> "W" to scheme.onSurfaceVariant
        SetType.Failure -> "F" to Effort
    }
    Box {
        Box(
            modifier = Modifier
                .size(SetTable.badge)
                .clip(RoundedCornerShape(Radius.sm))
                .clickable(role = Role.Button, onClickLabel = "Set ${index + 1} options") { open = true },
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = AppText.numberM, color = color)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(Radius.md),
            containerColor = scheme.surfaceContainer,
        ) {
            SetType.entries.forEach { type ->
                DropdownMenuItem(
                    text = {
                        Text(
                            type.displayName,
                            style = AppText.body,
                            color = if (type == setType) scheme.onSurface else scheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = if (type == setType) {
                        { Icon(Lucide.CircleCheck, contentDescription = "Selected", tint = scheme.onSurface) }
                    } else null,
                    onClick = {
                        open = false
                        if (type != setType) onSetTypeChange(type)
                    },
                )
            }
            HorizontalDivider(thickness = Elevation.hairline, color = scheme.outlineVariant)
            DropdownMenuItem(
                text = {
                    Text(
                        "Delete set",
                        style = AppText.body,
                        color = if (canDelete) scheme.error else scheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                },
                enabled = canDelete,
                onClick = {
                    open = false
                    onDelete()
                },
            )
        }
    }
}
