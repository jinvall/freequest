package com.example.freequest.platform.android

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.freequest.core.model.ScanSchedule
import com.example.freequest.discovery.DiscoveryCoordinator
import com.example.freequest.storage.FreeQuestDatabase
import com.example.freequest.storage.FreeQuestRepository
import com.example.freequest.storage.PreferencesRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class FreeQuestScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val db = FreeQuestDatabase.getInstance(applicationContext)
            val repo = FreeQuestRepository(applicationContext, db.dao())
            val prefsRepo = PreferencesRepository(applicationContext)
            val prefs = prefsRepo.preferences.first()
            val coordinator = DiscoveryCoordinator(
                repository = repo,
                preferencesRepository = prefsRepo,
                onNewQualifyingOffers = { qualifying, financial ->
                    if (prefs.notifications.enabled && prefs.notifications.newQualifyingOffers) {
                        val extra = if (financial > 0 && prefs.notifications.financialAssistance) {
                            " including $financial financial assistance item(s)"
                        } else ""
                        FreeQuestNotifier.postDiscoveryAlert(
                            applicationContext,
                            "FreeQuest found $qualifying verified free resource(s)",
                            "All passed zero-cost eligibility gates$extra."
                        )
                    }
                }
            )
            coordinator.runFullScan()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object FreeQuestWorkScheduler {
    private const val UNIQUE_WORK_NAME = "freequest_periodic_scan"

    fun applySchedule(context: Context, schedule: ScanSchedule) {
        val wm = WorkManager.getInstance(context)
        val hours = schedule.intervalHours
        if (hours == null) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<FreeQuestScanWorker>(hours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
