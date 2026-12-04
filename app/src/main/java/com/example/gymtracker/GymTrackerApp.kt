package com.example.gymtracker

import android.app.Application
import com.example.gymtracker.data.db.ExerciseSeed
import com.example.gymtracker.session.SessionNotification
import com.example.gymtracker.session.SessionTrackingService
import com.example.gymtracker.ui.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class GymTrackerApp : Application() {
    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Guards [initializeForUi] so repeated Activity launches don't re-run it. */
    private val uiInitStarted = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        // Only what every entry point needs belongs here. Application.onCreate also runs when the
        // process starts just to run the backup worker or restart the sticky session service.
        container = AppContainer(this)
        SessionNotification.ensureChannel(this)
    }

    /**
     * Startup work that only matters when there is a UI: seeding the exercise library, the plan
     * repair, re-arming automatic backup, and the draft watcher that starts the session service.
     * Called once from [MainActivity].
     *
     * Kept out of [onCreate], which also fires on worker-only process starts: re-seeding there is
     * pure IO and battery, and the watcher would try to start a foreground service from the
     * background, which Android 12+ refuses. Nothing here is load-bearing for those paths:
     * WorkManager keeps the backup job across reboots, and the service is START_STICKY and
     * rehydrates from Room on its own.
     */
    fun initializeForUi() {
        if (!uiInitStarted.compareAndSet(false, true)) return
        applicationScope.launch {
            ExerciseSeed.ensureSeeded(this@GymTrackerApp, container.repository, container.prefs)
            // Builds before plan cleanup on delete could leave deleted exercises in plans.
            container.repository.removeDeletedExercisesFromPlans()
            // Re-arm automatic backup at the saved cadence (a no-op when it is off).
            container.backupScheduler.apply(container.prefs.backupIntervalHours.first())
        }
        // Start the foreground tracker whenever a draft appears; the service stops itself when the
        // draft is cleared.
        applicationScope.launch {
            // EXISTS, not the whole row: this runs on every draft write (the logger saves ~every
            // 400ms while typing) and only needs to know whether there is one.
            container.repository.observeHasSessionDraft()
                .distinctUntilChanged()
                .collect { hasDraft ->
                    if (hasDraft) SessionTrackingService.start(this@GymTrackerApp)
                }
        }
    }
}
