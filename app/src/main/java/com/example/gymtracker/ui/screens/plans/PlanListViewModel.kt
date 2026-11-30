package com.example.gymtracker.ui.screens.plans

import com.example.gymtracker.data.SetType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gymtracker.data.GymRepository
import com.example.gymtracker.data.MuscleGroup
import com.example.gymtracker.data.PreferencesStore
import com.example.gymtracker.data.WeightUnit
import com.example.gymtracker.data.db.ExerciseEntity
import com.example.gymtracker.data.db.PlanEntity
import com.example.gymtracker.data.db.PlannedExerciseEntity
import com.example.gymtracker.data.db.SessionDao
import com.example.gymtracker.data.db.SessionDraftEntity
import com.example.gymtracker.data.db.SessionDraftPayload
import com.example.gymtracker.data.db.SessionVolume
import com.example.gymtracker.data.toMuscleGroups
import com.example.gymtracker.domain.DateUtil
import com.example.gymtracker.domain.WeeklyTarget
import com.example.gymtracker.domain.currentRunOfWeeks
import com.example.gymtracker.domain.WeeksOnTarget
import com.example.gymtracker.ui.screens.history.RecentSessions
import com.example.gymtracker.ui.screens.history.toRow
import com.example.gymtracker.ui.screens.train.HEAT_WEEKS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

/** A plan plus the at-a-glance facts its row shows. */
data class PlanCard(
    val plan: PlanEntity,
    val exerciseCount: Int,
    val muscleGroups: List<MuscleGroup>,
    val lastTrainedEpochDay: Long?,
    /** Volume of the plan's last ≤ 8 sessions, oldest first (the sparkline). */
    val recentVolumes: List<Double>,
    /** Median length of the plan's timed sessions; null when none is timed. */
    val typicalDurationMillis: Long?,
)

/** The running draft as the live strip reads it. */
data class LiveSession(
    val planId: Long?,
    val title: String,
    val startedAtMillis: Long,
    val doneSets: Int,
    val totalSets: Int,
    /** Wall-clock of the last completed set; 0 while rest is cleared. */
    val lastSetCompletedAtMillis: Long,
    /** Wall-clock the workout was paused at; 0 = running. */
    val pausedAtMillis: Long = 0L,
)

/** This week against the weekly target. */
data class WeekSummary(
    val sessions: Int,
    val target: Int,
    /** Mon = 0 … Sun = 6: days of this week with at least one session. */
    val trainedDays: Set<Int>,
    /** Mon = 0 … Sun = 6. */
    val todayIndex: Int,
    val onTarget: WeeksOnTarget,
    /** Weeks in a row on target (see [WeeklyTarget.currentRunOfWeeks]). */
    val streakWeeks: Int,
    /** Longest run of weeks on target, ever. */
    val bestRunWeeks: Int,
    val volumeKg7d: Double,
    val sets7d: Int,
)

/** Train's Up next: the plan to start, and the name of the one last trained (null if none). */
data class UpNext(val card: PlanCard, val after: String?)

data class TrainState(
    val live: LiveSession?,
    val week: WeekSummary,
    val plans: List<PlanCard>,
    /** Null with no plan that has exercises. */
    val upNext: UpNext?,
    val unit: WeightUnit,
    /** Working sets per day this week, Mon = 0 … Sun = 6. */
    val setsByDay: List<Int>,
)

class PlanListViewModel(
    private val repository: GymRepository,
    sessionDao: SessionDao,
    prefs: PreferencesStore,
) : ViewModel() {

    private val settings = combine(prefs.weeklyTargetSessions, prefs.weightUnit) { target, unit -> target to unit }

    // shortcut: the week is fixed when Train opens, so a session left open past midnight on Sunday
    // keeps showing last week until Train is reopened.
    private val weekStart = WeeklyTarget.weekStart(DateUtil.todayEpochDay())

    /** Null until the first Room emission: no "No plans yet" flash. */
    val state: StateFlow<TrainState?> = combine(
        combine(
            repository.observePlans(),
            repository.observeAllPlanned(),
            repository.observeExercises(),
            sessionDao.observeSessionVolumes(),
            repository.observeSessionDraft(),
        ) { plans, planned, exercises, sessions, draft -> Inputs(plans, planned, exercises, sessions, draft) },
        settings,
        repository.observeSessionsWithSetsInRange(weekStart, weekStart + 6),
    ) { inputs, (target, unit), weekSessions ->
        val today = DateUtil.todayEpochDay()
        val exById = inputs.exercises.associateBy { it.id }
        val plannedByPlan = inputs.planned.groupBy { it.planId }
        val sessionsByPlan = inputs.sessions.filter { it.planId != null }.groupBy { it.planId!! }
        val volumesByPlan = PlanStats.recentVolumesByPlan(inputs.sessions)

        val cards = inputs.plans.map { plan ->
            val rows = plannedByPlan[plan.id].orEmpty()
            val planSessions = sessionsByPlan[plan.id].orEmpty()
            PlanCard(
                plan = plan,
                exerciseCount = rows.size,
                muscleGroups = rows.flatMap { exById[it.exerciseId]?.primaryMuscles.orEmpty() }.toMuscleGroups(),
                lastTrainedEpochDay = planSessions.maxOfOrNull { it.dateEpochDay },
                recentVolumes = volumesByPlan[plan.id].orEmpty(),
                typicalDurationMillis = PlanStats.medianDurationMillis(planSessions),
            )
        }

        val days = inputs.sessions.map { it.dateEpochDay }
        val weekStart = WeeklyTarget.weekStart(today)
        val (volume7d, sets7d) = PlanStats.lastSevenDays(inputs.sessions, today)
        val week = WeekSummary(
            sessions = WeeklyTarget.sessionsInWeek(days, today),
            target = target,
            trainedDays = days.filter { it in weekStart until weekStart + 7 }.map { (it - weekStart).toInt() }.toSet(),
            todayIndex = (today - weekStart).toInt(),
            onTarget = WeeklyTarget.weeksOnTarget(days, target, today),
            streakWeeks = WeeklyTarget.currentRunOfWeeks(days, target, today),
            bestRunWeeks = WeeklyTarget.bestRunOfWeeks(days, target),
            volumeKg7d = volume7d,
            sets7d = sets7d,
        )
        val setsByDay = List(7) { i ->
            weekSessions.filter { it.session.dateEpochDay == weekStart + i }
                .sumOf { s -> s.sets.count { it.isCompleted && it.setType != SetType.Warmup } }
        }
        val lastPlanId = inputs.sessions
            .filter { it.planId != null }
            .maxByOrNull { it.loggedAtMillis }
            ?.planId
        TrainState(
            live = inputs.draft?.toLive(),
            week = week,
            plans = cards,
            upNext = upNext(cards, lastPlanId),
            unit = unit,
            setsByDay = setsByDay,
        )
    }
        // Folds every session and decodes the draft JSON on each emission (Train is the start
        // destination, so this ran on Main during startup): keep it off Main.
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    fun createPlan(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repository.insertPlan(
                PlanEntity(
                    clientUuid = UUID.randomUUID().toString(),
                    name = name.trim().ifBlank { "Untitled plan" },
                    createdAtMillis = System.currentTimeMillis(),
                )
            )
            onCreated(id)
        }
    }

    private data class Inputs(
        val plans: List<PlanEntity>,
        val planned: List<PlannedExerciseEntity>,
        val exercises: List<ExerciseEntity>,
        val sessions: List<SessionVolume>,
        val draft: SessionDraftEntity?,
    )

    /**
     * Train's rhythm heatmap and History section: the newest sessions and how many there are (it is the way into the
     * full History page). Null until Room's first emission.
     */
    val recent: StateFlow<RecentSessions?> = combine(
        repository.observeAllSessionsWithSets(),
        repository.observePlans(),
    ) { sessions, plans ->
        // The DAO returns newest first.
        val names = plans.associate { it.id to it.name }
        val rows = sessions.map { it.toRow(names) }
        val heatStart = WeeklyTarget.weekStart(DateUtil.todayEpochDay()) - (HEAT_WEEKS - 1) * 7L
        val setsByDate = rows.filter { it.dateEpochDay >= heatStart }
            .groupBy { it.dateEpochDay }
            .mapValues { (_, v) -> v.sumOf { it.doneSets } }
        RecentSessions(
            rows = rows.take(RECENT_SESSIONS),
            total = sessions.size,
            heatStart = heatStart,
            heatSets = List(HEAT_WEEKS * 7) { setsByDate[heatStart + it] ?: 0 },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        /** Sessions in Train's History section. */
        const val RECENT_SESSIONS = 3

        /**
         * The plan after [lastPlanId] in list order, skipping empty plans and wrapping round — so
         * Push A → Pull A → Legs A → Push B … follows a template's rotation. With nothing trained
         * yet (or the last plan deleted), the first plan that has exercises.
         */
        fun upNext(cards: List<PlanCard>, lastPlanId: Long?): UpNext? {
            val startable = cards.filter { it.exerciseCount > 0 }
            if (startable.isEmpty()) return null
            val i = cards.indexOfFirst { it.plan.id == lastPlanId }
            if (i < 0) return UpNext(startable.first(), after = null)
            val next = (1..cards.size).map { cards[(i + it) % cards.size] }.first { it.exerciseCount > 0 }
            return UpNext(next, after = cards[i].plan.name)
        }

        private val json = Json { ignoreUnknownKeys = true }

        private fun SessionDraftEntity.toLive(): LiveSession {
            val payload = runCatching {
                json.decodeFromString(SessionDraftPayload.serializer(), payloadJson)
            }.getOrNull()
            val sets = payload?.groups?.flatMap { it.sets }.orEmpty()
            return LiveSession(
                planId = planId,
                title = payload?.planName ?: "Quick log",
                startedAtMillis = startedAtMillis,
                doneSets = sets.count { it.isCompleted },
                totalSets = sets.size,
                lastSetCompletedAtMillis = payload?.lastSetCompletedAtMillis ?: 0L,
                pausedAtMillis = payload?.pausedAtMillis ?: 0L,
            )
        }
    }
}
