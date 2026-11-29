package com.example.gymtracker.data.plan

import com.example.gymtracker.data.db.PlanEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanOrderTest {

    private fun plan(id: Long, key: Long) = PlanEntity(id = id, clientUuid = "p$id", name = "P$id", createdAtMillis = key)

    /** Applies the keys and reads the order back the way the DAO sorts. */
    private fun reorder(plans: List<PlanEntity>, ids: List<Long>): List<Long> {
        val keys = PlanOrder.keysFor(plans, ids)
        return plans.map { it.copy(createdAtMillis = keys[it.id] ?: it.createdAtMillis) }
            .sortedBy { it.createdAtMillis }.map { it.id }
    }

    private val three = listOf(plan(1, 100), plan(2, 200), plan(3, 300))

    @Test
    fun movesAPlanAndOnlyRewritesWhatChanged() {
        assertEquals(listOf(3L, 1L, 2L), reorder(three, listOf(3, 1, 2)))
        assertEquals(mapOf(3L to 100L, 1L to 200L, 2L to 300L), PlanOrder.keysFor(three, listOf(3, 1, 2)))
        assertEquals(emptyMap<Long, Long>(), PlanOrder.keysFor(three, listOf(1, 2, 3)))
    }

    @Test
    fun reusesExistingKeysSoNewPlansStillGoLast() {
        val keys = PlanOrder.keysFor(three, listOf(2, 3, 1))
        assertEquals(setOf(100L, 200L, 300L), keys.values.toSet())
    }

    @Test
    fun unlistedPlansKeepTheirPlaceAfterTheListedOnesAndUnknownIdsAreIgnored() {
        assertEquals(listOf(2L, 1L, 3L), reorder(three, listOf(2, 99, 1)))
    }

    @Test
    fun equalKeysAreSpreadSoTheOrderSticks() {
        val tied = listOf(plan(1, 500), plan(2, 500), plan(3, 500))
        assertEquals(listOf(3L, 2L, 1L), reorder(tied, listOf(3, 2, 1)))
    }
}
