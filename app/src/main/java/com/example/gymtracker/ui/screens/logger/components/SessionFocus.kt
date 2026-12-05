package com.example.gymtracker.ui.screens.logger.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.SkipForward
import com.example.gymtracker.ui.components.atoms.AppButton
import com.example.gymtracker.ui.components.atoms.AppOutlinedButton
import com.example.gymtracker.ui.components.atoms.LocalBehind
import com.example.gymtracker.ui.components.atoms.NumberField
import com.example.gymtracker.ui.components.atoms.RestRing
import com.example.gymtracker.ui.components.atoms.RestTransport
import com.example.gymtracker.ui.components.atoms.RoundIconButton
import com.example.gymtracker.ui.components.atoms.cardColor
import com.example.gymtracker.ui.format.formatClock
import com.example.gymtracker.ui.screens.logger.restClockLabel
import com.example.gymtracker.ui.screens.logger.restReached
import com.example.gymtracker.ui.screens.logger.restRemainingFraction
import com.example.gymtracker.ui.theme.AppText
import com.example.gymtracker.ui.theme.Radius
import com.example.gymtracker.ui.theme.Rich
import com.example.gymtracker.ui.theme.Spacing
import com.example.gymtracker.ui.theme.dotTexture
import com.example.gymtracker.ui.theme.meshGradient

/** The set [SessionFocus] is on: the first one still to tick (the one the list highlights). */
data class FocusSet(
    val exerciseName: String,
    val setNumber: Int,
    val setCount: Int,
    val logsWeight: Boolean,
    val weight: String,
    val weightHint: String?,
    val weightUnit: String,
    val reps: String,
    val repsHint: String?,
    val repUnit: String,
    /** No exercise after this one is still open, so its button skips or ends this one instead. */
    val lastExercise: Boolean,
    /** Some of this exercise's sets are ticked: stopping it now is "End", not "Skip". */
    val anyTicked: Boolean,
)

/**
 * The workout in one screen: the current set, the rest timer and the two actions that move on.
 *
 * Top, the exercise, `Set 3 of 4` and its weight × reps — underlined figures that read as a
 * readout but can be tapped and changed (they never auto-tick here; Complete does). Then the rest
 * ring (tap it idle to start a rest; `of 2:00` opens rest settings) with `−15 · Skip · +15` under
 * it, and at the foot `Next exercise` (skips this exercise's unticked sets, keeping ticked ones)
 * and `Complete set`. With every set settled the foot offers Finish instead. While the keyboard is
 * up the ring and transport fold away, leaving the set and its actions.
 *
 * Opened from the top bar's focus icon or by tapping the dock's ring while resting; closes with
 * the chevron or system back.
 */
@Composable
fun SessionFocus(
    elapsed: () -> String,
    restElapsed: () -> Long?,
    targetSeconds: Int,
    set: FocusSet?,
    keyboardOpen: Boolean,
    finishLabel: String,
    onCollapse: () -> Unit,
    onTargetClick: () -> Unit,
    onStartRest: () -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onSkipRest: () -> Unit,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onComplete: () -> Unit,
    onNextExercise: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    stepSeconds: Int = 15,
) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val rest = restElapsed()
    val reached = restReached(rest, targetSeconds)
    val clock = restClockLabel(rest, targetSeconds)
    Box(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) {}
            .background(scheme.background)
            .meshGradient(animate = false)
            .dotTexture(color = scheme.onSurface.copy(alpha = 0.08f)),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = Spacing.gutter, vertical = Spacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(icon = Lucide.ChevronDown, contentDescription = "Close", onClick = onCollapse)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = Spacing.s)) {
                    Text("Workout", style = AppText.eyebrow, color = scheme.onSurfaceVariant)
                    Text(elapsed(), style = AppText.numberM, color = scheme.onSurface)
                }
            }
            Spacer(Modifier.weight(1f))
            if (set != null) {
                CurrentSet(set, onWeightChange, onRepsChange, onDone = { focus.clearFocus() })
            } else {
                Text("All sets done", style = AppText.titleL, color = scheme.secondary)
            }
            AnimatedVisibility(
                visible = !keyboardOpen,
                enter = fadeIn(tween(200)) + expandVertically(tween(220)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(Spacing.xl))
                    RestRing(
                        remaining = restRemainingFraction(rest, targetSeconds),
                        color = if (reached) scheme.secondary else Rich.Rest.ink,
                        size = 220.dp,
                        stroke = 16.dp,
                        full = reached,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.pill))
                            .then(
                                if (rest == null) {
                                    Modifier.clickable(role = Role.Button, onClickLabel = "Start rest", onClick = onStartRest)
                                } else Modifier,
                            )
                            .semantics {
                                contentDescription = when {
                                    rest == null -> "Rest not running, ${formatClock(targetSeconds * 1000L)} target"
                                    reached -> "Rest over, ${clock.removePrefix("+")} past target"
                                    else -> "$clock of rest left"
                                }
                            },
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                when {
                                    rest == null -> "Tap to rest"
                                    reached -> "Rest over"
                                    else -> "Rest"
                                },
                                style = AppText.eyebrow,
                                color = if (reached) scheme.secondary else scheme.onSurfaceVariant,
                            )
                            Text(clock, style = AppText.numberXXL, color = if (reached) scheme.secondary else scheme.onSurface)
                            Text(
                                "of ${formatClock(targetSeconds * 1000L)}",
                                style = AppText.bodyS,
                                color = scheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Radius.pill))
                                    .clickable(role = Role.Button, onClickLabel = "Rest settings", onClick = onTargetClick)
                                    .padding(horizontal = Spacing.s, vertical = Spacing.xs),
                            )
                        }
                    }
                    Spacer(Modifier.height(Spacing.l))
                    CompositionLocalProvider(LocalBehind provides scheme.background) {
                        RestTransport(
                            onMinus = onMinus,
                            onSkip = onSkipRest,
                            onPlus = onPlus,
                            stepSeconds = stepSeconds,
                            skipEnabled = rest != null,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            CompositionLocalProvider(LocalBehind provides scheme.background) {
                if (set != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        AppOutlinedButton(
                            text = when {
                                !set.lastExercise -> "Next exercise"
                                set.anyTicked -> "End exercise"
                                else -> "Skip exercise"
                            },
                            icon = Lucide.SkipForward,
                            onClick = { focus.clearFocus(); onNextExercise() },
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            text = "Complete set",
                            icon = Lucide.Check,
                            onClick = { focus.clearFocus(); onComplete() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    AppButton(text = finishLabel, icon = Lucide.Check, onClick = onFinish, modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(Spacing.m))
        }
    }
}

/** `Bench Press` · `Set 3 of 4` · the weight and reps as big editable figures over their units. */
@Composable
private fun CurrentSet(
    set: FocusSet,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(cardColor().copy(alpha = 0.75f))
            .padding(horizontal = Spacing.l, vertical = Spacing.l),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Set ${set.setNumber} of ${set.setCount}", style = AppText.eyebrow, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(
            set.exerciseName,
            style = AppText.titleL,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(Spacing.m))
        CompositionLocalProvider(LocalBehind provides cardColor()) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.Center) {
                if (set.logsWeight) {
                    Figure(set.weight, set.weightHint, set.weightUnit, decimal = true, onChange = onWeightChange, onDone = onDone)
                    Text(
                        "×",
                        style = AppText.numberL,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
                    )
                }
                Figure(set.reps, set.repsHint, set.repUnit, decimal = false, onChange = onRepsChange, onDone = onDone)
            }
        }
    }
}

@Composable
private fun Figure(
    value: String,
    hint: String?,
    unit: String,
    decimal: Boolean,
    onChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        NumberField(
            value = value,
            onValueChange = onChange,
            hint = hint,
            decimal = decimal,
            maxLength = if (decimal) 6 else 3,
            imeAction = ImeAction.Done,
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
            textStyle = AppText.numberXL,
            textAlign = TextAlign.Center,
            boxed = false,
            modifier = Modifier.widthIn(min = 96.dp).width(112.dp),
        )
        Text(unit, style = AppText.bodyS, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
