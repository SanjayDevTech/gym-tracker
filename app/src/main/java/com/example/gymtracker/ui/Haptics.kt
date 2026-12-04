package com.example.gymtracker.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * App haptics backed by the system [Vibrator] (we hold the VIBRATE permission), so feedback is
 * actually felt — the Compose [androidx.compose.ui.platform.LocalHapticFeedback] taps were far too
 * faint on most devices. Every cue is gated by the user's "Haptics" preference.
 */
@Immutable
class AppHaptics(
    /**
     * Subtle tick — a discrete value changing under the thumb (stepper, chips, switches, set type),
     * mid-workout actions (rest, add set, remove with undo), long-press, tabs, Start / Resume, Add.
     */
    val light: () -> Unit,
    /** Heavy cue — something big lands, often unseen: rest over, a new PR, workout saved, onboarding done. */
    val confirm: () -> Unit,
    /** Crisp click — each step of a drag reorder (pick-up and every slot passed). */
    val reorder: () -> Unit,
    /** Crisp click — a set ticked or unticked, the core loop; deliberately firmer than [light]. */
    val toggle: () -> Unit,
)

@Composable
fun rememberAppHaptics(): AppHaptics {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val enabled by container.prefs.hapticsEnabled.collectAsStateWithLifecycle(initialValue = true)
    val vibrator = remember(context) { context.obtainVibrator() }
    return remember(vibrator, enabled) {
        AppHaptics(
            light = { if (enabled) vibrator.play(VibrationEffect.EFFECT_TICK) },
            confirm = { if (enabled) vibrator.play(VibrationEffect.EFFECT_HEAVY_CLICK) },
            reorder = { if (enabled) vibrator.play(VibrationEffect.EFFECT_CLICK) },
            toggle = { if (enabled) vibrator.play(VibrationEffect.EFFECT_CLICK) },
        )
    }
}

private fun Context.obtainVibrator(): Vibrator {
    val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
    return manager.defaultVibrator
}

private fun Vibrator.play(effectId: Int) {
    if (!hasVibrator()) return
    runCatching { vibrate(VibrationEffect.createPredefined(effectId)) }
}
