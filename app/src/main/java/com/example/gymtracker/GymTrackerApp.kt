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

class GymTrackerApp : Application() {
    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        SessionNotification.ensureChannel(this)
        applicationScope.launch {
            ExerciseSeed.ensureSeeded(this@GymTrackerApp, container.repository, container.prefs)
            // Builds before plan cleanup on delete could leave deleted exercises in plans.
            container.repository.removeDeletedExercisesFromPlans()
            // Re-arm automatic backup at the saved cadence (a no-op when it is off).
            container.backupScheduler.apply(container.prefs.backupIntervalHours.first())
        }
        // Start the foreground tracker whenever a draft appears; the service stops itself when the
        // draft is cleared. This survives process death — restart hydrates from Room.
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
