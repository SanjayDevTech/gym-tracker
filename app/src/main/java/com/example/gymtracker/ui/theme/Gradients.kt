package com.example.gymtracker.ui.theme

import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The soft "mesh" gradient behind hero cards: a pale base with four large
 * radial blobs (lavender, pink, peach, mint). With [animate] the blobs drift
 * on a slow 14-second loop — movement you feel more than see. [parallax]
 * (a scroll offset in px, read at draw time) shifts the blobs at half speed.
 */
fun Modifier.meshGradient(
    animate: Boolean = true,
    parallax: () -> Float = { 0f },
): Modifier = composed {
    val mesh = AppTheme.extras.mesh
    val t = if (animate) {
        val transition = rememberInfiniteTransition(label = "mesh")
        val v by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
            label = "meshT",
        )
        v
    } else 0f
    drawBehind {
        drawRect(mesh[0])
        val w = size.width
        val h = size.height
        val r = maxOf(w, h) * 0.75f
        val a = (t * 2 * PI).toFloat()
        // Blobs drift down at half the scroll speed, so the colour field
        // moves slower than the card it is painted on.
        val p = parallax() * 0.6f
        // (anchor x, anchor y, phase) per blob; each orbits its anchor a little.
        val blobs = listOf(
            Triple(0.10f, 0.05f, 0f),
            Triple(0.95f, 0.35f, 1.6f),
            Triple(0.70f, 1.05f, 3.1f),
            Triple(0.05f, 0.95f, 4.7f),
        )
        blobs.forEachIndexed { i, (ax, ay, phase) ->
            val c = Offset(
                w * ax + cos(a + phase) * w * 0.06f,
                h * ay + sin(a + phase) * h * 0.08f + p,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(mesh[i + 1], mesh[i + 1].copy(alpha = 0f)),
                    center = c,
                    radius = r,
                ),
                radius = r,
                center = c,
            )
        }
    }
}

private val SteelLight = Triple(Color(0xFFEDF0F4), Color(0xFFE2E6EC), Color(0xFF3D4452))
private val SteelDark = Triple(Color(0xFF20242B), Color(0xFF262B33), Color(0xFFC5CCD8))

/**
 * Icon-disc colours. Iron and ember spends colour only where it means something (house rule 0,
 * "colour is earned"), so every disc is the same steel with an ink icon: the icon names the row,
 * the colour doesn't. The hue names stay so call sites don't churn; they no longer differ.
 */
enum class Pastel(
    private val light: Triple<Color, Color, Color>,
    private val dark: Triple<Color, Color, Color>,
) {
    Peach(SteelLight, SteelDark),
    Rose(SteelLight, SteelDark),
    Lavender(SteelLight, SteelDark),
    Mint(SteelLight, SteelDark),
    Sky(SteelLight, SteelDark),
    Teal(SteelLight, SteelDark),
    Sand(SteelLight, SteelDark);

    private val tone: Triple<Color, Color, Color>
        @Composable get() = if (AppTheme.extras.isDark) dark else light

    val brush: Brush
        @Composable get() = tone.let { Brush.linearGradient(listOf(it.first, it.second)) }

    /** The flat fill, for small discs where a gradient would not read. */
    val fill: Color
        @Composable get() = tone.first

    val ink: Color
        @Composable get() = tone.third
}

/**
 * A tiled field of small dots over a background — the printed-paper texture on
 * gradient cards. One dot is drawn into a tiny bitmap once and repeated by a
 * shader, then faded out across the card so it reads as texture, not pattern.
 * [parallax] (px) shifts the dots at a fraction of the scroll for depth.
 */
fun Modifier.dotTexture(
    color: Color = Color.White.copy(alpha = 0.22f),
    spacing: Dp = 7.dp,
    radius: Dp = 0.9.dp,
    parallax: () -> Float = { 0f },
): Modifier = drawWithCache {
    val cell = spacing.toPx().roundToInt().coerceAtLeast(2)
    val tile = ImageBitmap(cell, cell)
    Canvas(tile).drawCircle(
        Offset(cell / 2f, cell / 2f),
        radius.toPx(),
        Paint().apply { this.color = color; isAntiAlias = true },
    )
    val dots = ImageShader(tile, TileMode.Repeated, TileMode.Repeated)
    // Dots strongest at the top-right, gone by the bottom-left.
    val fade = LinearGradientShader(
        from = Offset(size.width, 0f),
        to = Offset(0f, size.height),
        colors = listOf(Color.White, Color.White.copy(alpha = 0.35f), Color.Transparent),
    )
    val brush = ShaderBrush(android.graphics.ComposeShader(dots, fade, android.graphics.BlendMode.DST_IN))
    onDrawBehind {
        val shift = -parallax() * 0.3f
        translate(top = shift % cell) { drawRect(brush, topLeft = Offset(0f, -cell.toFloat()), size = Size(size.width, size.height + 2 * cell)) }
    }
}

private val STEEL = listOf(0xFFEDF0F4, 0xFFE2E6EC, 0xFFEAEDF2)
private const val STEEL_INK = 0xFF3D4452
private val STEEL_D = listOf(0xFF20242B, 0xFF262B33, 0xFF23272F)
private const val STEEL_INK_D = 0xFFC5CCD8
private val EMBER = listOf(0xFFFFEADD, 0xFFFFDCC8, 0xFFFFE8D6)
private const val EMBER_INK = 0xFFA8380A
private val EMBER_D = listOf(0xFF3A1E12, 0xFF45240F, 0xFF3E2214)
private const val EMBER_INK_D = 0xFFFFB48A
private val GREEN = listOf(0xFFE4F4EA, 0xFFD3ECDC, 0xFFE2F2E7)
private const val GREEN_INK = 0xFF166534
private val GREEN_D = listOf(0xFF15301F, 0xFF1A3B27, 0xFF183424)
private const val GREEN_INK_D = 0xFF9FE3BD

/**
 * Per-concept tiles, in three families only, so colour carries meaning (house rule 0):
 * **ember** for what you earn (records, streaks), **green** for done and on target (sessions),
 * **steel** for plain measures (volume, time, sets, rest, body, muscles). Each has a light and a
 * dark reading and an [ink] for icons, labels and meters on the tile, at 5:1 or better on its
 * darkest stop. Figures on a tile use the normal `onSurface`.
 */
enum class Rich(
    private val light: List<Long>,
    private val lightInk: Long,
    private val dark: List<Long>,
    private val darkInk: Long,
) {
    Volume(STEEL, STEEL_INK, STEEL_D, STEEL_INK_D),
    Records(EMBER, EMBER_INK, EMBER_D, EMBER_INK_D),
    Duration(STEEL, STEEL_INK, STEEL_D, STEEL_INK_D),
    Sets(STEEL, STEEL_INK, STEEL_D, STEEL_INK_D),
    Sessions(GREEN, GREEN_INK, GREEN_D, GREEN_INK_D),
    Rest(STEEL, STEEL_INK, STEEL_D, STEEL_INK_D),
    Body(STEEL, STEEL_INK, STEEL_D, STEEL_INK_D),
    Muscles(STEEL, STEEL_INK, STEEL_D, STEEL_INK_D),
    Streak(EMBER, EMBER_INK, EMBER_D, EMBER_INK_D);

    val brush: Brush
        @Composable get() = Brush.linearGradient((if (AppTheme.extras.isDark) dark else light).map { Color(it) })

    val ink: Color
        @Composable get() = Color(if (AppTheme.extras.isDark) darkInk else lightInk)

    /** The hue's one flat pastel (the middle of [brush]), for blending several hues in one gradient. */
    val tint: Color
        @Composable get() = Color((if (AppTheme.extras.isDark) dark else light)[1])
}
