package com.example.gymtracker.ui.screens.plans

import com.example.gymtracker.data.db.PlanEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpNextTest {

    private fun card(id: Long, name: String, exercises: Int = 5) = PlanCard(
        plan = PlanEntity(id = id, clientUuid = "p$id", name = name, createdAtMillis = id),
        exerciseCount = exercises,
        muscleGroups = emptyList(),
        lastTrainedEpochDay = null,
        recentVolumes = emptyList(),
        typicalDurationMillis = null,
    )

    private val ppl = listOf(card(1, "Push A"), card(2, "Pull A"), card(3, "Legs A"))

    @Test
    fun followsListOrderAfterTheLastPlanTrained() {
        val next = PlanListViewModel.upNext(ppl, lastPlanId = 1)!!
        assertEquals("Pull A", next.card.plan.name)
        assertEquals("Push A", next.after)
    }

    @Test
    fun wrapsRoundFromTheLastPlan() {
        assertEquals("Push A", PlanListViewModel.upNext(ppl, lastPlanId = 3)!!.card.plan.name)
    }

    @Test
    fun skipsEmptyPlans() {
        val plans = listOf(card(1, "Push"), card(2, "Draft", exercises = 0), card(3, "Legs"))
        assertEquals("Legs", PlanListViewModel.upNext(plans, lastPlanId = 1)!!.card.plan.name)
    }

    @Test
    fun startsAtTheFirstPlanWhenNothingIsTrainedOrTheLastPlanIsGone() {
        assertEquals("Push A", PlanListViewModel.upNext(ppl, lastPlanId = null)!!.card.plan.name)
        assertNull(PlanListViewModel.upNext(ppl, lastPlanId = 99)!!.after)
    }

    @Test
    fun nothingWithoutAStartablePlan() {
        assertNull(PlanListViewModel.upNext(listOf(card(1, "Draft", exercises = 0)), lastPlanId = null))
        assertNull(PlanListViewModel.upNext(emptyList(), lastPlanId = null))
    }
}
