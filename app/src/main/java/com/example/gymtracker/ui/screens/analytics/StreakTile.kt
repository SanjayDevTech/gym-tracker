package com.example.gymtracker.ui.screens.analytics

import androidx.compose.foundation.border
import com.example.gymtracker.ui.components.RichTile
import com.example.gymtracker.ui.components.tileInk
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Dumbbell
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.Lucide
import com.example.gymtracker.ui.components.atoms.cardColor
import com.example.gymtracker.ui.format.plural
import com.example.gymtracker.ui.screens.plans.WeekSummary
import com.example.gymtracker.ui.theme.AppText
import com.example.gymtracker.ui.theme.Rich
import com.example.gymtracker.ui.theme.Spacing

private val DAY_INITIALS = listOf("M", "T", "W", "T", "F", "S", "S")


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
