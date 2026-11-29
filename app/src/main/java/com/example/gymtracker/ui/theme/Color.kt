package com.example.gymtracker.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * The palette — "iron and ember": a calm canvas and white cards from the shared system, with
 * Lift Up's own steel-and-ember hero and an ember accent (house rule 0).
 *
 * Two tables, light and dark, chosen by You → Appearance (Match system by
 * default). Light: a cool off-white canvas with white cards, ink-black actions
 * and a steel-to-ember gradient behind the hero figures. Dark keeps the same roles
 * on a near-black canvas.
 *
 * Roles:
 *  - `primary` is **ink** — buttons, the add button, selected toggles. Not data.
 *  - `secondary` is **positive** — work done: ticked sets, a met target.
 *  - `tertiary` is the **accent** — today in a chart, records, highlights.
 *  - `error` / [Effort] — failure sets, drops.
 */

// ---- Light ----------------------------------------------------------------

val LightCanvas = Color(0xFFF4F4F7)
val LightCard = Color(0xFFFFFFFF)
val LightSurfaceLow = Color(0xFFF9F9FB)
val LightSurfaceHigh = Color(0xFFEEEEF2)
val LightSurfaceHighest = Color(0xFFE5E5EB)
val LightInk = Color(0xFF121214)
val LightInkSoft = Color(0xFF5F5F69)
val LightOutline = Color(0xFFD4D4DC)
val LightOutlineVariant = Color(0xFFEAEAF0)

val LightPositive = Color(0xFF15803D)
val LightPositiveContainer = Color(0xFFDDF5E6)
val LightAccent = Color(0xFFC9460C)
val LightAccentContainer = Color(0xFFFFE1D1)
val LightError = Color(0xFFE5484D)
val LightErrorContainer = Color(0xFFFDE3E3)
val LightOnErrorContainer = Color(0xFF8A1C1F)

// ---- Dark -----------------------------------------------------------------

val DarkCanvas = Color(0xFF0B0B0E)
val DarkCard = Color(0xFF17171B)
val DarkSurfaceLow = Color(0xFF121216)
val DarkSurfaceHigh = Color(0xFF222228)
val DarkSurfaceHighest = Color(0xFF2C2C33)
val DarkInk = Color(0xFFF3F3F6)
val DarkInkSoft = Color(0xFF9A9AA6)
val DarkOutline = Color(0xFF3A3A44)
val DarkOutlineVariant = Color(0xFF26262D)

val DarkPositive = Color(0xFF4ADE80)
val DarkPositiveContainer = Color(0xFF12321F)
val DarkAccent = Color(0xFFFF7A3D)
val DarkAccentContainer = Color(0xFF3D1D0E)
val DarkError = Color(0xFFFF6B6B)
val DarkErrorContainer = Color(0xFF3B1416)
val DarkOnErrorContainer = Color(0xFFFFD9D9)

// ---- Status ---------------------------------------------------------------

/**
 * Failure sets and negative deltas: red, so it never reads as the ember accent. Per theme, since
 * one red can't pass 4.5:1 on both a white card (#DC2626, 4.8:1) and a near-black one (#F87171).
 */
val Effort: Color
    @Composable @ReadOnlyComposable get() = if (AppTheme.extras.isDark) Color(0xFFF87171) else Color(0xFFDC2626)
