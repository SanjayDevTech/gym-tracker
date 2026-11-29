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

/**
 * Icon-disc colours: the rainbow kept, turned down. Each hue is the original pastel with about half
 * its saturation, so a screen of discs reads as quiet colour rather than candy. Each has a light
 * and a dark reading: a two-stop gradient and an "ink" for the icon, at 5:1 or better on its disc.
 */
enum class Pastel(
    private val light: Triple<Color, Color, Color>,
    private val dark: Triple<Color, Color, Color>,
) {
    Peach(
        Triple(Color(0xFFF2E9DC), Color(0xFFE9D6C4), Color(0xFF774F1A)),
        Triple(Color(0xFF31291D), Color(0xFF3F3023), Color(0xFFF0D1A9)),
    ),
    Rose(
        Triple(Color(0xFFF5E7E4), Color(0xFFF0D8DF), Color(0xFF8F4339)),
        Triple(Color(0xFF352322), Color(0xFF3E292F), Color(0xFFF2C0B5)),
    ),
    Lavender(
        Triple(Color(0xFFF0EDF8), Color(0xFFE1DCF2), Color(0xFF5B4EA5)),
        Triple(Color(0xFF2D2A3D), Color(0xFF3A354F), Color(0xFFD2C9F5)),
    ),
    Mint(
        Triple(Color(0xFFE6EFE9), Color(0xFFD3E4DA), Color(0xFF286244)),
        Triple(Color(0xFF1B2A21), Color(0xFF213328), Color(0xFFB0E1C3)),
    ),
    Sky(
        Triple(Color(0xFFE6EEF6), Color(0xFFD6E2F0), Color(0xFF2F5F90)),
        Triple(Color(0xFF1E2A36), Color(0xFF243241), Color(0xFFB6D3F2)),
    ),
    Teal(
        Triple(Color(0xFFDFECEA), Color(0xFFCDDFDC), Color(0xFF1D5D56)),
        Triple(Color(0xFF192A28), Color(0xFF1E3330), Color(0xFFA9DBD4)),
    ),
    Sand(
        Triple(Color(0xFFEFEDEA), Color(0xFFE4E1DB), Color(0xFF655949)),
        Triple(Color(0xFF242321), Color(0xFF2C2A27), Color(0xFFDDD4C7)),
    );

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

/**
 * Soft per-concept tiles — one hue per thing the app measures, desaturated to about half the
 * original pastel so a screen of them stays calm. Each has a light and a dark reading and an
 * [ink]: the deep shade of the same hue for icons, labels and meters on the tile, at 5:1 or better
 * on every stop. Figures on a tile use the normal `onSurface`.
 */
enum class Rich(
    private val light: List<Long>,
    private val lightInk: Long,
    private val dark: List<Long>,
    private val darkInk: Long,
) {
    /** Volume — clay. */
    Volume(listOf(0xFFF5EAE4, 0xFFEFDCD6, 0xFFF2E8DC), 0xFF944432, listOf(0xFF322420, 0xFF3D2A25, 0xFF352A20), 0xFFF0BDAD),
    /** Records and PRs — rose. */
    Records(listOf(0xFFF5EBEF, 0xFFEDDBE3, 0xFFF6E6EB), 0xFF89325E, listOf(0xFF34212A, 0xFF3D2937, 0xFF36242C), 0xFFE9B4CC),
    /** Time — wheat. */
    Duration(listOf(0xFFF5EFE4, 0xFFEBDFCC, 0xFFF1E9D9), 0xFF7B521E, listOf(0xFF31291B, 0xFF3B3124, 0xFF332C1E), 0xFFE4C38D),
    /** Sets — lavender. */
    Sets(listOf(0xFFF2F0F9, 0xFFE6E2F4, 0xFFEFECF8), 0xFF594CA5, listOf(0xFF2A2838, 0xFF343147, 0xFF2F2B3E), 0xFFCCC3F4),
    /** Sessions and consistency — sage. */
    Sessions(listOf(0xFFE9F1EC, 0xFFD8E6DE, 0xFFE9F0EA), 0xFF276246, listOf(0xFF1B2A21, 0xFF213429, 0xFF1E2E25), 0xFFA9D9BE),
    /** Rest — mist blue. */
    Rest(listOf(0xFFEBF1F7, 0xFFDCE6F2, 0xFFE9F0F6), 0xFF335F96, listOf(0xFF1F2B38, 0xFF273445, 0xFF222F3D), 0xFFB3CFF2),
    /** Body and exercises — seafoam. */
    Body(listOf(0xFFE4EEEC, 0xFFD3E2E0, 0xFFE5EEEC), 0xFF1C5D57, listOf(0xFF192928, 0xFF1E3330, 0xFF1B2E2B), 0xFFA1D7CE),
    /** Muscles — lilac through rose to sand. */
    Muscles(listOf(0xFFF2EEF9, 0xFFF7EAF1, 0xFFF6EEE8), 0xFF723C80, listOf(0xFF2D2537, 0xFF342532, 0xFF352C27), 0xFFDFBEE9),
    /** Streaks — apricot. */
    Streak(listOf(0xFFF5EBE4, 0xFFF0DED6, 0xFFEFE8D6), 0xFF8E482D, listOf(0xFF33241E, 0xFF3D2A23, 0xFF372F23), 0xFFEFBDA4);

    val brush: Brush
        @Composable get() = Brush.linearGradient((if (AppTheme.extras.isDark) dark else light).map { Color(it) })

    val ink: Color
        @Composable get() = Color(if (AppTheme.extras.isDark) darkInk else lightInk)

    /** The hue's one flat pastel (the middle of [brush]), for blending several hues in one gradient. */
    val tint: Color
        @Composable get() = Color((if (AppTheme.extras.isDark) dark else light)[1])
}
