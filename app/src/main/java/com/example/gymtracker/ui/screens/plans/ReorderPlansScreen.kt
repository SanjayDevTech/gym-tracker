package com.example.gymtracker.ui.screens.plans

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.GripVertical
import com.composables.icons.lucide.Lucide
import com.example.gymtracker.data.db.PlanEntity
import com.example.gymtracker.ui.LocalAppContainer
import com.example.gymtracker.ui.components.atoms.AppTopBar
import com.example.gymtracker.ui.components.atoms.cardColor
import com.example.gymtracker.ui.rememberAppHaptics
import com.example.gymtracker.ui.theme.AppText
import com.example.gymtracker.ui.theme.Radius
import com.example.gymtracker.ui.theme.Sizes
import com.example.gymtracker.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Reorder plans (from the Plans card on Train). The order is Train's list and Up next's rotation.
 * Long-press a plan and drag it; the drag moves a *local* copy and saves once on release, so the
 * gesture has no side effects mid-way. TalkBack gets Move up / Move down on each row instead.
 */
@Composable
fun ReorderPlansScreen(onBack: () -> Unit) {
    val repository = LocalAppContainer.current.repository
    val plansFlow = remember(repository) { repository.observePlans() }
    val plans by plansFlow.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val haptics = rememberAppHaptics()
    val scheme = MaterialTheme.colorScheme

    var order by remember { mutableStateOf<List<PlanEntity>>(emptyList()) }
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    // Mirror the database while idle.
    LaunchedEffect(plans) { plans?.let { if (draggedId == null) order = it } }
    fun save(list: List<PlanEntity>) {
        order = list
        scope.launch { repository.reorderPlans(list.map { it.id }) }
    }
    val listState = rememberLazyListState()

    Scaffold(
        topBar = { AppTopBar(title = "Reorder plans", onBack = onBack) },
        containerColor = scheme.background,
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + Spacing.s,
                bottom = padding.calculateBottomPadding() + Spacing.xxl,
                start = Spacing.gutter,
                end = Spacing.gutter,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            item(key = "hint", contentType = "hint") {
                Text(
                    "Long-press a plan and drag it. Up next on Train follows this order, " +
                        "starting again from the top after the last plan.",
                    style = AppText.bodyS,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Spacing.xs, bottom = Spacing.s),
                )
            }
            itemsIndexed(order, key = { _, p -> p.id }) { index, plan ->
                val dragging = draggedId == plan.id
                val moves = buildList {
                    if (index > 0) add(CustomAccessibilityAction("Move up") {
                        save(order.toMutableList().apply { add(index - 1, removeAt(index)) }); true
                    })
                    if (index < order.lastIndex) add(CustomAccessibilityAction("Move down") {
                        save(order.toMutableList().apply { add(index + 1, removeAt(index)) }); true
                    })
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { translationY = if (dragging) dragOffsetY else 0f }
                        .then(if (dragging) Modifier else Modifier.animateItem())
                        .clip(RoundedCornerShape(Radius.md))
                        .background(if (dragging) scheme.surfaceContainerHigh else cardColor())
                        .semantics(mergeDescendants = true) { customActions = moves }
                        .pointerInput(plan.id) {
                            fun end(commit: Boolean) {
                                if (commit) save(order) else plans?.let { order = it }
                                draggedId = null
                                dragOffsetY = 0f
                            }
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggedId = plan.id
                                    dragOffsetY = 0f
                                    haptics.reorder()
                                },
                                onDragEnd = { end(commit = true) },
                                onDragCancel = { end(commit = false) },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffsetY += amount.y
                                    val id = draggedId ?: return@detectDragGesturesAfterLongPress
                                    val info = listState.layoutInfo
                                    val cur = info.visibleItemsInfo.firstOrNull { it.key == id }
                                        ?: return@detectDragGesturesAfterLongPress
                                    val from = order.indexOfFirst { it.id == id }
                                    val center = cur.offset + cur.size / 2 + dragOffsetY
                                    val target = info.visibleItemsInfo.firstOrNull {
                                        it.key != id && it.key is Long && center.toInt() in it.offset..(it.offset + it.size)
                                    } ?: return@detectDragGesturesAfterLongPress
                                    val to = order.indexOfFirst { it.id == target.key }
                                    if (to < 0 || to == from) return@detectDragGesturesAfterLongPress
                                    order = order.toMutableList().apply { add(to, removeAt(from)) }
                                    // Re-anchor under the finger, as the logger's reorder list does.
                                    val newBase = if (to > from) target.offset + target.size - cur.size else target.offset
                                    dragOffsetY = (cur.offset + dragOffsetY) - newBase
                                    haptics.reorder()
                                },
                            )
                        }
                        .heightIn(min = Sizes.touchTarget)
                        .padding(horizontal = Spacing.cardPadding, vertical = Spacing.l),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}",
                        style = AppText.numberM,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.width(Sizes.icon + Spacing.s),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(plan.name, style = AppText.titleM, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Lucide.GripVertical, contentDescription = null, tint = scheme.onSurfaceVariant)
                }
            }
        }
    }
}
