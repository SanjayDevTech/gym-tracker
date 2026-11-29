package com.example.gymtracker.data.plan

import com.example.gymtracker.data.db.PlanEntity

/**
 * Plans are listed by [PlanEntity.createdAtMillis], so reordering hands the plans' *existing* keys
 * back out in the new order. Reusing them keeps every key in the past, so a plan made later still
 * lands at the end, and keeps backups and restores in the same order with no new field.
 */
object PlanOrder {

    /**
     * The new key for each plan whose key changes, putting [plans] in [orderedIds] order. Ids that
     * aren't plans are ignored; plans missing from [orderedIds] (added meanwhile) keep their
     * relative order after the listed ones. Equal keys are spread 1ms apart so the order is total.
     */
    fun keysFor(plans: List<PlanEntity>, orderedIds: List<Long>): Map<Long, Long> {
        val byId = plans.associateBy { it.id }
        val listed = orderedIds.distinct().mapNotNull(byId::get)
        val ordered = listed + plans.sortedBy { it.createdAtMillis }.filter { it !in listed }
        val keys = plans.map { it.createdAtMillis }.sorted().toMutableList()
        for (i in 1 until keys.size) if (keys[i] <= keys[i - 1]) keys[i] = keys[i - 1] + 1
        return ordered.withIndex()
            .filter { (i, plan) -> plan.createdAtMillis != keys[i] }
            .associate { (i, plan) -> plan.id to keys[i] }
    }
}
