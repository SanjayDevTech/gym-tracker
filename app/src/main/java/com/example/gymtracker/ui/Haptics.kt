package com.example.gymtracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * App haptics through Compose's [LocalHapticFeedback] (`View.performHapticFeedback`), so every cue
 * is scaled by the user's system touch-feedback intensity. The old `Vibrator` path skipped that
 * setting, which is the only reason it felt "stronger".
 *
 * The in-app "Haptics" switch swaps [LocalHapticFeedback] for [NoOpHapticFeedback] at the root
 * (MainActivity). That silences these cues and Material 3's own haptics with one gate.
 *
 * Constants checked against the API 34 fallbacks for minSdk 31: below 34, [light] becomes
 * CONTEXT_CLICK and [reorder] becomes CLOCK_TICK. [toggle] (VIRTUAL_KEY) and [confirm] (CONFIRM,
 * API 30) are native. That leaves four distinct cues at every API level we ship to.
 * When to use which: docs/ui-house-rules.md §7, Haptics.
 */
@Immutable
class AppHaptics(private val delegate: HapticFeedback) {
    /** Heavy cue: something big lands, often unseen. Rest over, a new PR, workout saved, onboarding done. */
    fun confirm() = delegate.performHapticFeedback(HapticFeedbackType.Confirm)

    /** Click: a set ticked or unticked, the core loop. Firmer than [light]. */
    fun toggle() = delegate.performHapticFeedback(HapticFeedbackType.VirtualKey)

    /** Frequent tick: each step of a drag reorder (pick-up and every slot passed). */
    fun reorder() = delegate.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)

    /**
     * Tick: a discrete value changing under the thumb (stepper, chips, switches, set type),
     * mid-workout actions (rest, add set, remove with undo), long-press, tabs, Start / Resume, Add.
     */
    fun light() = delegate.performHapticFeedback(HapticFeedbackType.SegmentTick)
}

@Composable
fun rememberAppHaptics(): AppHaptics {
    val delegate = LocalHapticFeedback.current
    return remember(delegate) { AppHaptics(delegate) }
}

/** Provided at the root in place of [LocalHapticFeedback] while the user has haptics off. */
val NoOpHapticFeedback: HapticFeedback = object : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {}
}
