package com.example.freequest.platform.android

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ScanSchedule
import com.example.freequest.crawler.HttpFetcher
import com.example.freequest.crawler.UrlCanonicalizer
import com.example.freequest.discovery.DiscoveryCoordinator
import com.example.freequest.discovery.ProductSearchEngine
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
            val fetcher = HttpFetcher()
            val coordinator = DiscoveryCoordinator(
                repository = repo,
                preferencesRepository = prefsRepo,
                fetcher = fetcher,
                onNewQualifyingOffers = { qualifying, financial ->
                    if (prefs.notifications.enabled && prefs.notifications.newQualifyingOffers) {
                        val extra = if (financial > 0 && prefs.notifications.financialAssistance) {
                            " including $financial cash & aid item(s)"
                        } else ""
                        FreeQuestNotifier.postDiscoveryAlert(
                            applicationContext,
                            "FreeQuest found $qualifying verified free resource(s)",
                            "All passed zero-cost eligibility gates$extra."
                        )
                    }
                }
            )
            // Also queue live search hits for up to 3 saved Free Watchlist items
            prefs.wishlist.take(3).forEach { wish ->
                val hits = ProductSearchEngine.searchWeb(
                    fetcher = fetcher,
                    productQuery = wish.query,
                    category = wish.category,
                    maxResults = 4
                )
                hits.forEach { hit ->
                    val domain = UrlCanonicalizer.extractDomain(hit.url)
                    repo.enqueueUrl(
                        canonicalUrl = hit.url,
                        domain = domain,
                        category = (wish.category ?: ResourceCategory.PHYSICAL_GOODS).name,
                        trustScore = 66,
                        depth = 0
                    )
                }
                if (hits.isNotEmpty()) {
                    repo.log(
                        "INFO",
                        "watchlist",
                        "",
                        "Queued ${hits.size} background search hit(s) for watchlist item \"${wish.query}\"."
                    )
                }
            }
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
