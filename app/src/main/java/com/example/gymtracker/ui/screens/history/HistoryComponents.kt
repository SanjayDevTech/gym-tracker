package com.example.gymtracker.ui.screens.history

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.gymtracker.ui.components.RichTile
import com.example.gymtracker.ui.components.tileInk
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Dumbbell
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.Lucide
import com.example.gymtracker.domain.DateUtil
import com.example.gymtracker.ui.components.atoms.Section
import com.example.gymtracker.ui.components.atoms.cardColor
import com.example.gymtracker.ui.components.atoms.heatColor
import com.example.gymtracker.ui.components.atoms.heatRamp
import com.example.gymtracker.ui.format.plural
import com.example.gymtracker.ui.screens.plans.WeekSummary
import com.example.gymtracker.ui.theme.AppText
import com.example.gymtracker.ui.theme.Rich
import com.example.gymtracker.ui.theme.Spacing

private val DAY_INITIALS = listOf("M", "T", "W", "T", "F", "S", "S")

/** Weeks on History's rhythm heatmap. */
const val HEAT_WEEKS = 18

/**
 * The streak, wide and featured: weeks in a row on target, the best run, and this week as seven
 * discs — filled with a dumbbell for a day you trained, ringed for today.
 */
@Composable
fun StreakTile(week: WeekSummary, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    RichTile(Rich.Streak, modifier.fillMaxWidth(), featured = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(tileInk().copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Lucide.Flame, contentDescription = null, tint = tileInk(), modifier = Modifier.size(28.dp)) }
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${week.streakWeeks}", style = AppText.numberXL, color = scheme.onSurface)
                    Text(
                        " week streak",
                        style = AppText.titleM,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
                val left = week.target - week.sessions
                Text(
                    when {
                        left > 0 -> "$left more ${plural(left, "session")} this week to keep it going · best ${week.bestRunWeeks}"
                        else -> "This week's target is met · best ${week.bestRunWeeks} ${plural(week.bestRunWeeks, "week")}"
                    },
                    style = AppText.bodyS,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(Spacing.m))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DAY_INITIALS.forEachIndexed { i, d ->
                val trained = i in week.trainedDays
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(if (trained) tileInk() else tileInk().copy(alpha = 0.12f))
                            .then(if (i == week.todayIndex) Modifier.border(2.dp, tileInk(), CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (trained) Icon(Lucide.Dumbbell, contentDescription = null, tint = cardColor(), modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        d,
                        style = AppText.eyebrow,
                        color = if (i == week.todayIndex) scheme.onSurface else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * "Your rhythm": the last [HEAT_WEEKS] weeks as a heatmap, one column per week, each day shaded
 * by the sets you did on the body map's ramp; today wears a ring.
 */
@Composable
fun RhythmHeatmap(start: Long, sets: List<Int>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val today = DateUtil.todayEpochDay()
    val ramp = heatRamp()
    val trained = sets.count { it > 0 }
    val ring = scheme.onSurface
    Section(
        "Your rhythm",
        modifier,
        trailing = {
            Text("$trained ${plural(trained, "day")} in $HEAT_WEEKS weeks", style = AppText.bodyS, color = scheme.onSurfaceVariant)
        },
    ) {
        // Month names over the first week of each month, skipping ones that would collide.
        val labels = remember(start) {
            val out = mutableListOf<Pair<Int, String>>()
            var lastMonth = -1
            for (w in 0 until HEAT_WEEKS) {
                val date = java.time.LocalDate.ofEpochDay(start + w * 7L)
                if (date.monthValue != lastMonth) {
                    val name = date.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
                    if (out.isEmpty() || w - out.last().first >= 3) out += w to name
                    else if (out.last().first == 0) out[out.lastIndex] = w to name
                    lastMonth = date.monthValue
                }
            }
            out
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 18.dp).height(16.dp)) {
            val colW = maxWidth / HEAT_WEEKS
            labels.forEach { (w, name) ->
                Text(
                    name,
                    style = AppText.eyebrow,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.offset(x = colW * w),
                )
            }
        }
        Spacer(Modifier.height(Spacing.xs))
        Row {
            Column(Modifier.width(18.dp).height(HeatHeight), verticalArrangement = Arrangement.SpaceBetween) {
                listOf("M", "", "W", "", "F", "", "S").forEach {
                    Text(it, style = AppText.eyebrow, color = scheme.onSurfaceVariant)
                }
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .height(HeatHeight)
                    .semantics { contentDescription = "$trained training days in the last $HEAT_WEEKS weeks" },
            ) {
                val cw = size.width / HEAT_WEEKS
                val ch = size.height / 7f
                val gap = 3.dp.toPx()
                val cell = Size(cw - gap, ch - gap)
                val r = CornerRadius(cell.minDimension * 0.32f)
                for (i in 0 until HEAT_WEEKS * 7) {
                    val day = start + i
                    val tl = Offset((i / 7) * cw, (i % 7) * ch)
                    if (day > today) {
                        // The rest of this week: present but quieter, so the grid is always whole.
                        drawRoundRect(ramp.first(), tl, cell, r, alpha = 0.45f)
                        continue
                    }
                    val n = sets.getOrElse(i) { 0 }
                    drawRoundRect(heatColor(heatLevel(n), ramp), tl, cell, r)
                    if (day == today) drawRoundRect(ring, tl, cell, r, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
        Spacer(Modifier.height(Spacing.m))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Rest", style = AppText.eyebrow, color = scheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.xs))
            listOf(0, 6, 14, 22).forEach { n ->
                Box(Modifier.padding(horizontal = 1.5.dp).size(11.dp).clip(RoundedCornerShape(3.dp)).background(heatColor(heatLevel(n), ramp)))
            }
            Spacer(Modifier.width(Spacing.xs))
            Text("More sets", style = AppText.eyebrow, color = scheme.onSurfaceVariant)
        }
    }
}

/** Sets in a day → a level on the heat ramp: none, light (<10), solid (<20), big day. */
private fun heatLevel(sets: Int): Float = when {
    sets <= 0 -> 0f
    sets < 10 -> 0.4f
    sets < 20 -> 0.7f
    else -> 1f
}

private val HeatHeight = 132.dp

