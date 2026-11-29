package com.example.gymtracker.ui.screens.analytics

import com.example.gymtracker.data.Equipment
import com.example.gymtracker.data.MovementType
import com.example.gymtracker.data.SetType
import com.example.gymtracker.data.db.ExerciseEntity
import com.example.gymtracker.data.db.LoggedSetEntity
import com.example.gymtracker.data.db.SessionEntity
import com.example.gymtracker.data.db.SessionWithSets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiftsTest {

    private fun ex(id: Long, name: String) = ExerciseEntity(
        id = id, clientUuid = "e$id", name = name, movementType = MovementType.Compound,
        primaryMuscles = emptyList(), secondaryMuscles = emptyList(), equipment = Equipment.Barbell,
    )

    private val exercises = listOf(ex(1, "Bench"), ex(2, "Squat"), ex(3, "Pull-up")).associateBy { it.id }

    private fun set(ex: Long, w: Float?, r: Int, done: Boolean = true, type: SetType = SetType.Working) =
        LoggedSetEntity(sessionId = 0, exerciseId = ex, setIndex = 0, repsDone = r, weightKg = w, isCompleted = done, setType = type)

    private fun session(day: Long, vararg sets: LoggedSetEntity) =
        SessionWithSets(SessionEntity(clientUuid = "s$day", dateEpochDay = day, loggedAtMillis = day), sets.toList())

    private val period = 100L..106L

    @Test
    fun bestE1rmInPeriodAgainstTheBestBefore() {
        val lifts = ProgressViewModel.liftsFor(
            listOf(
                session(90, set(1, 80f, 5)),
                session(101, set(1, 85f, 5), set(1, 80f, 8), set(1, 100f, 1, type = SetType.Warmup)),
            ),
            period, exercises,
        )
        val bench = lifts.single()
        assertEquals(2, bench.workingSets)
        // 80 × 8 → 101.33 beats 85 × 5 → 99.17; before: 80 × 5 → 93.33.
        assertEquals(80f, bench.bestWeightKg)
        assertEquals(8, bench.bestReps)
        assertEquals(80f * (1 + 8 / 30f) - 80f * (1 + 5 / 30f), bench.changeKg!!, 0.01f)
    }

    @Test
    fun skipsBodyweightUndoneAndOutOfPeriodOnlyLifts() {
        val lifts = ProgressViewModel.liftsFor(
            listOf(
                session(95, set(2, 100f, 5)),
                session(102, set(3, null, 10), set(2, 120f, 5, done = false)),
            ),
            period, exercises,
        )
        assertEquals(emptyList<Any>(), lifts)
    }

    @Test
    fun mostWorkingSetsFirstAndNewWithoutHistory() {
        val lifts = ProgressViewModel.liftsFor(
            listOf(session(103, set(1, 60f, 10), set(2, 100f, 5), set(2, 100f, 5))),
            period, exercises,
        )
        assertEquals(listOf("Squat", "Bench"), lifts.map { it.exercise.name })
        assertNull(lifts[0].changeKg)
    }
}
