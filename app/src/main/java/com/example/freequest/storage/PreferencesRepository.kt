package com.example.freequest.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.freequest.core.model.CrawlStrategy
import com.example.freequest.core.model.LocationFilter
import com.example.freequest.core.model.NotificationPreferences
import com.example.freequest.core.model.ScanSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.freeQuestDataStore by preferencesDataStore(name = "freequest_prefs")

data class AppPreferences(
    val schedule: ScanSchedule = ScanSchedule.MANUAL,
    val crawlStrategy: CrawlStrategy = CrawlStrategy.BREADTH_FIRST,
    val maxCrawlDepth: Int = 1,
    val respectRobotsTxt: Boolean = true,
    val maxPagesPerScan: Int = 20,
    val lastScanEpochMs: Long? = null,
    val notifications: NotificationPreferences = NotificationPreferences(),
    val defaultLocation: LocationFilter = LocationFilter()
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val SCHEDULE = stringPreferencesKey("scan_schedule")
        val STRATEGY = stringPreferencesKey("crawl_strategy")
        val MAX_DEPTH = intPreferencesKey("max_depth")
        val RESPECT_ROBOTS = booleanPreferencesKey("respect_robots")
        val MAX_PAGES = intPreferencesKey("max_pages")
        val LAST_SCAN = longPreferencesKey("last_scan_ms")
        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
        val NOTIF_NEW = booleanPreferencesKey("notif_new")
        val NOTIF_LOCAL = booleanPreferencesKey("notif_local")
        val NOTIF_FINANCE = booleanPreferencesKey("notif_finance")
        val NOTIF_EXPIRING = booleanPreferencesKey("notif_expiring")
        val NOTIF_TERMS = booleanPreferencesKey("notif_terms")
        val NOTIF_UNAVAIL = booleanPreferencesKey("notif_unavail")
        val LOC_COUNTRY = stringPreferencesKey("loc_country")
        val LOC_STATE = stringPreferencesKey("loc_state")
        val LOC_CITY = stringPreferencesKey("loc_city")
        val LOC_ZIP = stringPreferencesKey("loc_zip")
        val LOC_RADIUS = intPreferencesKey("loc_radius")
    }

    val preferences: Flow<AppPreferences> = context.freeQuestDataStore.data.map { p ->
        val lastScan = p[Keys.LAST_SCAN]
        AppPreferences(
            schedule = ScanSchedule.entries.firstOrNull { it.name == p[Keys.SCHEDULE] } ?: ScanSchedule.MANUAL,
            crawlStrategy = CrawlStrategy.entries.firstOrNull { it.name == p[Keys.STRATEGY] } ?: CrawlStrategy.BREADTH_FIRST,
            maxCrawlDepth = p[Keys.MAX_DEPTH] ?: 1,
            respectRobotsTxt = p[Keys.RESPECT_ROBOTS] ?: true,
            maxPagesPerScan = p[Keys.MAX_PAGES] ?: 20,
            lastScanEpochMs = if (lastScan != null && lastScan > 0L) lastScan else null,
            notifications = NotificationPreferences(
                enabled = p[Keys.NOTIF_ENABLED] ?: false,
                newQualifyingOffers = p[Keys.NOTIF_NEW] ?: true,
                localResources = p[Keys.NOTIF_LOCAL] ?: true,
                financialAssistance = p[Keys.NOTIF_FINANCE] ?: true,
                expiringOpportunities = p[Keys.NOTIF_EXPIRING] ?: true,
                termsChanges = p[Keys.NOTIF_TERMS] ?: true,
                savedUnavailable = p[Keys.NOTIF_UNAVAIL] ?: true
            ),
            defaultLocation = LocationFilter(
                country = p[Keys.LOC_COUNTRY].orEmpty(),
                state = p[Keys.LOC_STATE].orEmpty(),
                city = p[Keys.LOC_CITY].orEmpty(),
                postalCode = p[Keys.LOC_ZIP].orEmpty(),
                radiusMiles = p[Keys.LOC_RADIUS] ?: 25
            )
        )
    }

    suspend fun setSchedule(schedule: ScanSchedule) {
        context.freeQuestDataStore.edit { it[Keys.SCHEDULE] = schedule.name }
    }

    suspend fun setCrawlStrategy(strategy: CrawlStrategy) {
        context.freeQuestDataStore.edit { it[Keys.STRATEGY] = strategy.name }
    }

    suspend fun setMaxDepth(depth: Int) {
        context.freeQuestDataStore.edit { it[Keys.MAX_DEPTH] = depth.coerceIn(0, 3) }
    }

    suspend fun setRespectRobots(respect: Boolean) {
        context.freeQuestDataStore.edit { it[Keys.RESPECT_ROBOTS] = respect }
    }

    suspend fun setMaxPages(maxPages: Int) {
        context.freeQuestDataStore.edit { it[Keys.MAX_PAGES] = maxPages.coerceIn(5, 80) }
    }

    suspend fun recordLastScan(epochMs: Long) {
        context.freeQuestDataStore.edit { it[Keys.LAST_SCAN] = epochMs }
    }

    suspend fun updateNotifications(n: NotificationPreferences) {
        context.freeQuestDataStore.edit {
            it[Keys.NOTIF_ENABLED] = n.enabled
            it[Keys.NOTIF_NEW] = n.newQualifyingOffers
            it[Keys.NOTIF_LOCAL] = n.localResources
            it[Keys.NOTIF_FINANCE] = n.financialAssistance
            it[Keys.NOTIF_EXPIRING] = n.expiringOpportunities
            it[Keys.NOTIF_TERMS] = n.termsChanges
            it[Keys.NOTIF_UNAVAIL] = n.savedUnavailable
        }
    }

    suspend fun updateDefaultLocation(loc: LocationFilter) {
        context.freeQuestDataStore.edit {
            it[Keys.LOC_COUNTRY] = loc.country.trim()
            it[Keys.LOC_STATE] = loc.state.trim()
            it[Keys.LOC_CITY] = loc.city.trim()
            it[Keys.LOC_ZIP] = loc.postalCode.trim()
            it[Keys.LOC_RADIUS] = loc.radiusMiles.coerceIn(5, 250)
        }
    }
}
