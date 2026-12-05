package com.example.gymtracker.ui.screens.train

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gymtracker.ui.components.atoms.AppSnackbarHost
import com.example.gymtracker.ui.components.atoms.staggerIn
import com.example.gymtracker.ui.navigation.bottomBarClearance
import com.example.gymtracker.ui.rememberAppHaptics
import com.example.gymtracker.ui.screens.plans.PlanListViewModel
import com.example.gymtracker.ui.screens.plans.components.TextEntrySheet
import com.example.gymtracker.ui.theme.Spacing

/**
 * Train — the start screen, laid out like the pre-revamp Train (house rule 0): you open it at the
 * gym door to start the next workout, so Start comes first and nothing sits between you and it.
 *
 * Top to bottom: `Train` + the person button to You, the workout in progress (only while one runs),
 * Up next with a full-width Start (only while nothing runs — Resume is the action then), the week
 * hero, the plans with a Start each and New plan / Templates / Reorder at their foot, the streak,
 * the rhythm heatmap, History (the newest sessions and All sessions), and the closing quote. Quick log is the lightning button
 * beside the tab bar.
 *
 * Loading: nothing but the header until the first emission, so empty states never flash.
 */
@Composable
fun TrainScreen(
    viewModel: PlanListViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenPlan: (Long) -> Unit,
    onStartPlan: (Long) -> Unit,
    onResumeSession: (planId: Long?) -> Unit,
    onOpenTemplates: () -> Unit,
    onReorderPlans: () -> Unit,
    onOpenYou: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSession: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val haptics = rememberAppHaptics()
    var showCreate by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val clearance = bottomBarClearance()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { TrainHeader(onYou = onOpenYou) },
        snackbarHost = { AppSnackbarHost(snackbarHostState, Modifier.padding(bottom = clearance - Spacing.l)) },
    ) { inner ->
        val s = state ?: return@Scaffold
        // The week hero's scroll offset while it is the first item; read at draw time.
        val heroIndex = listOfNotNull(s.live, s.upNext.takeIf { s.live == null }).size
        val parallax = {
            if (listState.firstVisibleItemIndex == heroIndex) listState.firstVisibleItemScrollOffset.toFloat() else 0f
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = inner.calculateTopPadding() + Spacing.s,
                bottom = clearance,
                start = Spacing.gutter,
                end = Spacing.gutter,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.section),
        ) {
            val live = s.live
            if (live != null) {
                item("live") {
                    LiveCard(live = live, onResume = { haptics.light(); onResumeSession(live.planId) }, modifier = Modifier.staggerIn(0))
                }
            } else {
                s.upNext?.let { next ->
                    item("upnext") {
                        UpNextCard(
                            next = next,
                            onStart = { haptics.light(); onStartPlan(next.card.plan.id) },
                            onOpen = { onOpenPlan(next.card.plan.id) },
                            modifier = Modifier.staggerIn(0),
                        )
                    }
                }
            }
            item("week") {
                WeekHero(
                    week = s.week,
                    setsByDay = s.setsByDay,
                    unit = s.unit,
                    parallax = parallax,
                    modifier = Modifier.staggerIn(1),
                )
            }
            item("plans") {
                PlansCard(
                    plans = s.plans,
                    onOpenPlan = onOpenPlan,
                    onStartPlan = { haptics.light(); onStartPlan(it) },
                    onNewPlan = { showCreate = true },
                    onTemplates = onOpenTemplates,
                    onReorder = onReorderPlans,
                    modifier = Modifier.staggerIn(2),
                )
            }
            item("streak") {
                StreakTile(week = s.week, modifier = Modifier.staggerIn(3))
            }
            recent?.let { r ->
                item("rhythm") {
                    RhythmHeatmap(start = r.heatStart, sets = r.heatSets, modifier = Modifier.staggerIn(3))
                }
                item("history") {
                    HistorySection(r, s.unit, onOpenSession, onOpenHistory, Modifier.staggerIn(3))
                }
            }
            item("quote") { ClosingQuote() }
        }
    }

    if (showCreate) {
        TextEntrySheet(
            title = "New plan",
            caption = "Name it; you add exercises next.",
            initial = "",
            placeholder = "Push day, Upper, Full body…",
            confirmLabel = "Create plan",
            secondaryLabel = "Start from a template",
            onSecondary = {
                showCreate = false
                onOpenTemplates()
            },
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                showCreate = false
                viewModel.createPlan(name) { onOpenPlan(it) }
            },
        )
    }
}
