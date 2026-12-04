package com.example.gymtracker.ui.screens.train

import com.example.gymtracker.ui.components.atoms.swallowTouches
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowUpDown
import com.composables.icons.lucide.Dumbbell
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.LayoutTemplate
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.UserRound
import com.example.gymtracker.ui.components.atoms.RoundIconButton
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Plus
import com.example.gymtracker.data.WeightUnit
import com.example.gymtracker.ui.components.Sparkline
import com.example.gymtracker.ui.components.atoms.AppButton
import com.example.gymtracker.ui.components.atoms.AppCard
import com.example.gymtracker.ui.components.atoms.AppTextButton
import com.example.gymtracker.ui.components.atoms.AppDivider
import com.example.gymtracker.ui.components.atoms.AppOutlinedButton
import com.example.gymtracker.ui.components.atoms.AnimatedCount
import com.example.gymtracker.ui.components.atoms.Meter
import com.example.gymtracker.ui.components.atoms.PastelIcon
import com.example.gymtracker.ui.components.atoms.Section
import com.example.gymtracker.ui.components.atoms.cardColor
import com.example.gymtracker.ui.components.atoms.pressable
import com.example.gymtracker.ui.components.atoms.softFill
import com.example.gymtracker.ui.format.EM_DASH
import com.example.gymtracker.ui.format.formatClock
import com.example.gymtracker.ui.format.formatDuration
import com.example.gymtracker.ui.format.formatVolumeNumber
import com.example.gymtracker.ui.format.grouped
import com.example.gymtracker.ui.format.plural
import com.example.gymtracker.ui.screens.plans.LiveSession
import com.example.gymtracker.ui.screens.plans.PlanCard
import com.example.gymtracker.ui.screens.plans.UpNext
import com.example.gymtracker.ui.screens.plans.WeekSummary
import com.example.gymtracker.ui.screens.plans.components.agoLabel
import com.example.gymtracker.ui.theme.AppText
import com.example.gymtracker.ui.theme.Pastel
import com.example.gymtracker.ui.theme.Radius
import com.example.gymtracker.ui.theme.Rich
import com.example.gymtracker.ui.theme.LiveCardBrush
import com.example.gymtracker.ui.theme.DarkIsland
import com.example.gymtracker.ui.theme.Spacing
import com.example.gymtracker.ui.theme.Sizes
import com.example.gymtracker.ui.theme.dotTexture
import com.example.gymtracker.ui.theme.meshGradient
import kotlinx.coroutines.delay

private val DAY_INITIALS = listOf("M", "T", "W", "T", "F", "S", "S")

/**
 * The page title with today's date over it; on the right the round person button to the You tab,
 * the same button Foodprint's Today header uses.
 */
@Composable
fun TrainHeader(onYou: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val today = remember { java.time.LocalDate.now() }
    val date = remember(today) {
        today.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMM", java.util.Locale.getDefault()))
    }
    Row(
        modifier
            .fillMaxWidth()
            // Train's list scrolls under this header; without it a tap here reached the card behind.
            .swallowTouches()
            .background(scheme.background)
            .statusBarsPadding()
            .padding(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.m, bottom = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(date, style = AppText.bodyS, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Train", style = AppText.headline, color = scheme.onSurface, maxLines = 1)
        }
        RoundIconButton(icon = Lucide.UserRound, contentDescription = "You", onClick = onYou)
    }
}

/**
 * The workout in progress: its name, a live clock, sets done, and Resume — on the dark iron card
 * in both themes ([DarkIsland]), so a running workout is the loudest thing on Train and every
 * line on it clears 4.5:1 (the pastel card it replaces sat at 1.02:1 against the light canvas).
 */
@Composable
fun LiveCard(live: LiveSession, onResume: () -> Unit, modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }
    DarkIsland {
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.lg))
                .background(LiveCardBrush)
                .dotTexture(color = Color.White.copy(alpha = 0.06f))
                .padding(Spacing.xl),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val paused = live.pausedAtMillis > 0L
                val state = if (paused) Rich.Duration.ink else scheme.secondary
                Box(Modifier.size(8.dp).clip(CircleShape).background(state))
                Spacer(Modifier.width(Spacing.s))
                Text(if (paused) "Paused" else "In progress", style = AppText.eyebrow, color = state, modifier = Modifier.weight(1f))
                Text(
                    formatClock((if (paused) live.pausedAtMillis else now) - live.startedAtMillis),
                    style = AppText.numberM,
                    color = scheme.onSurface,
                )
            }
            Spacer(Modifier.height(Spacing.s))
            Text(live.title, style = AppText.titleL, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(Spacing.m))
            Meter(
                fraction = if (live.totalSets > 0) live.doneSets.toFloat() / live.totalSets else 0f,
                color = scheme.secondary,
                track = Color.White.copy(alpha = 0.14f),
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                "${live.doneSets} of ${live.totalSets} ${plural(live.totalSets, "set")} done",
                style = AppText.bodyS,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.l))
            AppButton("Resume workout", onClick = onResume, icon = Lucide.Play, modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * The week on the steel-and-ember hero: sessions against the weekly target as one big counting
 * number, working sets per day as seven bars (today in the accent), and three figures along the
 * bottom. The colour field and content drift with the scroll.
 */
@Composable
fun WeekHero(
    week: WeekSummary,
    setsByDay: List<Int>,
    unit: WeightUnit,
    modifier: Modifier = Modifier,
    parallax: () -> Float = { 0f },
) {
    val scheme = MaterialTheme.colorScheme
    val pct = if (week.target > 0) (week.sessions * 100 / week.target) else 0
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg + 4.dp))
            .meshGradient(animate = false, parallax = parallax)
            .dotTexture(color = scheme.onSurface.copy(alpha = 0.10f), parallax = parallax)
            .padding(20.dp)
            .graphicsLayer {
                val p = parallax()
                val progress = (p / size.height).coerceIn(0f, 1f)
                translationY = p * 0.4f
                scaleX = 1f - 0.08f * progress
                scaleY = 1f - 0.08f * progress
                alpha = (1f - progress * 1.4f).coerceIn(0f, 1f)
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("This week", style = AppText.eyebrow, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            // Weeks in a row on target, up top where it is seen first.
            Row(
                Modifier
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(cardColor().copy(alpha = 0.75f))
                    .padding(horizontal = Spacing.m, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Lucide.Flame, contentDescription = null, tint = Rich.Streak.ink, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(Spacing.xs))
                Text(
                    "${week.streakWeeks} wk",
                    style = AppText.label,
                    color = scheme.onSurface,
                    modifier = Modifier.semantics { contentDescription = "${week.streakWeeks} weeks on target in a row" },
                )
            }
            Spacer(Modifier.width(Spacing.s))
            Text(
                "$pct% of target",
                style = AppText.label,
                color = scheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.pill))
                    .background(cardColor().copy(alpha = 0.75f))
                    .padding(horizontal = Spacing.m, vertical = 6.dp),
            )
        }
        Spacer(Modifier.height(Spacing.xs))
        Row(verticalAlignment = Alignment.Bottom) {
            AnimatedCount(value = week.sessions, style = AppText.numberXXL, color = scheme.onSurface)
            Text(
                " of ${week.target} ${plural(week.target, "session")}",
                style = AppText.titleM,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Spacer(Modifier.height(Spacing.l))
        DayBars(setsByDay = setsByDay, trainedDays = week.trainedDays, todayIndex = week.todayIndex)
        Spacer(Modifier.height(Spacing.l))
        Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.onSurface.copy(alpha = 0.08f)))
        Spacer(Modifier.height(Spacing.m))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            HeroStat("Volume · 7d", formatVolumeNumber(week.volumeKg7d, unit), unit.label, Modifier.weight(1f))
            HeroDivider()
            HeroStat("Sets · 7d", grouped(week.sets7d), "", Modifier.weight(1f))
            HeroDivider()
            HeroStat(
                "On target",
                if (week.onTarget.of == 0) EM_DASH else "${week.onTarget.met}",
                if (week.onTarget.of == 0) "" else "of ${week.onTarget.of} wk",
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.padding(horizontal = Spacing.s)) {
        Text(label, style = AppText.eyebrow, color = scheme.onSurfaceVariant, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = AppText.numberM, color = scheme.onSurface, maxLines = 1)
            if (unit.isNotEmpty()) {
                Text(" $unit", style = AppText.bodyS, color = scheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun HeroDivider() {
    Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)))
}

/** Seven rounded bars of working sets; days after today are stubs. Bars grow on first show. */
@Composable
private fun DayBars(setsByDay: List<Int>, trainedDays: Set<Int>, todayIndex: Int) {
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.tertiary
    val ink = scheme.onSurface.copy(alpha = 0.72f)
    val stub = scheme.onSurface.copy(alpha = 0.12f)
    val scale = maxOf(setsByDay.maxOrNull() ?: 0, 12).toFloat()
    val grow = remember { Animatable(0f) }
    LaunchedEffect(setsByDay) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    Column(
        Modifier.semantics {
            contentDescription = "Working sets this week: " +
                setsByDay.mapIndexed { i, v -> "${DAY_INITIALS[i]} $v" }.joinToString()
        },
    ) {
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val slot = size.width / 7f
            val barW = slot * 0.46f
            val r = CornerRadius(barW / 2.4f, barW / 2.4f)
            setsByDay.forEachIndexed { i, v ->
                val x = slot * i + (slot - barW) / 2f
                val trained = v > 0 || i in trainedDays
                val h = if (!trained || i > todayIndex) 4.dp.toPx()
                else (size.height * (v / scale) * grow.value).coerceAtLeast(8.dp.toPx())
                drawRoundRect(
                    color = when {
                        !trained || i > todayIndex -> stub
                        i == todayIndex -> accent
                        else -> ink
                    },
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = r,
                )
            }
        }
        Spacer(Modifier.height(Spacing.s))
        Row(Modifier.fillMaxWidth()) {
            DAY_INITIALS.forEachIndexed { i, d ->
                Text(
                    d,
                    style = if (i == todayIndex) AppText.eyebrow.copy(fontWeight = FontWeight.Bold) else AppText.eyebrow,
                    color = if (i == todayIndex) scheme.onSurface else scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Up next: the plan after the one you last trained, in list order — a PPL rotation's next day —
 * with a full-width Start. The one big action on Train (house rule 0, "start beats plan").
 */
@Composable
fun UpNextCard(next: UpNext, onStart: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val card = next.card
    AppCard(modifier.pressable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Up next", style = AppText.eyebrow, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            next.after?.let {
                Text("after $it", style = AppText.bodyS, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(Spacing.xs))
        Text(card.plan.name, style = AppText.titleL, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(Spacing.xs))
        val groups = card.muscleGroups.take(3).joinToString(" · ") { it.label }
        Text(
            listOfNotNull(
                "${card.exerciseCount} ${plural(card.exerciseCount, "exercise")}",
                groups.ifBlank { null },
                card.typicalDurationMillis?.let { "~" + formatDuration(it) },
            ).joinToString(" · "),
            style = AppText.bodyS,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "Last · " + (card.lastTrainedEpochDay?.let { agoLabel(it) } ?: "not yet"),
            style = AppText.bodyS,
            color = scheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.l))
        AppButton("Start ${card.plan.name}", onClick = onStart, icon = Lucide.Play, modifier = Modifier.fillMaxWidth())
    }
}


/**
 * Every plan as a row with its own round Start, in rotation order (Up next follows it). Making
 * and arranging plans is rare, so New plan, Templates and Reorder are text buttons at the foot; Quick log is the lightning button beside the tab bar, not a button here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlansCard(
    plans: List<PlanCard>,
    onOpenPlan: (Long) -> Unit,
    onStartPlan: (Long) -> Unit,
    onNewPlan: () -> Unit,
    onTemplates: () -> Unit,
    onReorder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Section(
        title = "Plans",
        modifier = modifier,
        trailing = {
            if (plans.isNotEmpty()) {
                Text("${plans.size} ${plural(plans.size, "plan")}", style = AppText.bodyS, color = scheme.onSurfaceVariant)
            }
        },
    ) {
        if (plans.isEmpty()) {
            Text(
                "No plans yet. Build one, or add a ready-made split. The lightning button starts a quick log any time.",
                style = AppText.body,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.m))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                AppOutlinedButton("New plan", onClick = onNewPlan, icon = Lucide.Plus, modifier = Modifier.weight(1f))
                AppOutlinedButton("Templates", onClick = onTemplates, icon = Lucide.LayoutTemplate, modifier = Modifier.weight(1f))
            }
            return@Section
        }
        plans.forEachIndexed { i, card ->
            if (i > 0) AppDivider()
            PlanLine(card = card, onOpen = { onOpenPlan(card.plan.id) }, onStart = { onStartPlan(card.plan.id) })
        }
        AppDivider()
        // Wraps at large font scales rather than clipping the last link.
        FlowRow(Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
            AppTextButton("New plan", onClick = onNewPlan, icon = Lucide.Plus, color = scheme.onSurfaceVariant)
            AppTextButton("Templates", onClick = onTemplates, icon = Lucide.LayoutTemplate, color = scheme.onSurfaceVariant)
            // The list order is Up next's rotation, so it can be changed.
            if (plans.size >= 2) {
                AppTextButton("Reorder", onClick = onReorder, icon = Lucide.ArrowUpDown, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PlanLine(card: PlanCard, onOpen: () -> Unit, onStart: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .pressable(onClick = onOpen)
            .padding(vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PastelIcon(Lucide.Dumbbell, Pastel.Peach)
        Spacer(Modifier.width(Spacing.m))
        Column(Modifier.weight(1f)) {
            Text(card.plan.name, style = AppText.titleM, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val groups = card.muscleGroups.take(3).joinToString(" · ") { it.label }
            Text(
                listOfNotNull(
                    "${card.exerciseCount} ${plural(card.exerciseCount, "exercise")}",
                    groups.ifBlank { null },
                ).joinToString(" · "),
                style = AppText.bodyS,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "Last · " + (card.lastTrainedEpochDay?.let { agoLabel(it) } ?: "not yet"),
                style = AppText.bodyS,
                color = scheme.onSurfaceVariant,
            )
        }
        // The volume trend of its last few sessions, once there are two to compare.
        if (card.recentVolumes.size >= 2) {
            Spacer(Modifier.width(Spacing.s))
            Sparkline(card.recentVolumes)
        }
        Spacer(Modifier.width(Spacing.s))
        StartButton(enabled = card.exerciseCount > 0, label = "Start ${card.plan.name}", onClick = onStart)
    }
}

/** A 40dp ink disc with a play mark — the one-tap Start on a plan row. */
@Composable
private fun StartButton(enabled: Boolean, label: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(48.dp)
            .semantics { role = Role.Button; contentDescription = label }
            .pressable(enabled = enabled, scaleTo = 0.9f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (enabled) scheme.primary else softFill()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Lucide.Play,
                contentDescription = null,
                tint = if (enabled) scheme.onPrimary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
