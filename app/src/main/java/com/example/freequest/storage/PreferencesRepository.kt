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
import com.example.freequest.core.model.ProductWish
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ScanSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.freeQuestDataStore by preferencesDataStore(name = "freequest_prefs")

data class AppPreferences(
    val schedule: ScanSchedule = ScanSchedule.MANUAL,
    val crawlStrategy: CrawlStrategy = CrawlStrategy.BREADTH_FIRST,
    val maxCrawlDepth: Int = 2,
    val respectRobotsTxt: Boolean = true,
    val maxPagesPerScan: Int = 40,
    val lastScanEpochMs: Long? = null,
    val showOnboardingGuide: Boolean = true,
    val wishlist: List<ProductWish> = emptyList(),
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
        val SHOW_ONBOARDING = booleanPreferencesKey("show_onboarding_guide")
        val WISHLIST_JSON = stringPreferencesKey("product_wishlist_json")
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
            maxCrawlDepth = (p[Keys.MAX_DEPTH] ?: 2).coerceIn(0, 6),
            respectRobotsTxt = p[Keys.RESPECT_ROBOTS] ?: true,
            maxPagesPerScan = (p[Keys.MAX_PAGES] ?: 40).coerceIn(10, 150),
            lastScanEpochMs = if (lastScan != null && lastScan > 0L) lastScan else null,
            showOnboardingGuide = p[Keys.SHOW_ONBOARDING] ?: true,
            wishlist = decodeWishlist(p[Keys.WISHLIST_JSON]),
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
        context.freeQuestDataStore.edit { it[Keys.MAX_DEPTH] = depth.coerceIn(0, 6) }
    }

    suspend fun setRespectRobots(respect: Boolean) {
        context.freeQuestDataStore.edit { it[Keys.RESPECT_ROBOTS] = respect }
    }

    suspend fun setMaxPages(maxPages: Int) {
        context.freeQuestDataStore.edit { it[Keys.MAX_PAGES] = maxPages.coerceIn(10, 150) }
    }

    suspend fun recordLastScan(epochMs: Long) {
        context.freeQuestDataStore.edit { it[Keys.LAST_SCAN] = epochMs }
    }

    suspend fun dismissOnboardingGuide() {
        context.freeQuestDataStore.edit { it[Keys.SHOW_ONBOARDING] = false }
    }

    suspend fun addProductWish(wish: ProductWish) {
        context.freeQuestDataStore.edit { p ->
            val current = decodeWishlist(p[Keys.WISHLIST_JSON]).toMutableList()
            if (current.none { it.query.equals(wish.query, ignoreCase = true) }) {
                current.add(0, wish)
            }
            p[Keys.WISHLIST_JSON] = encodeWishlist(current.take(25))
        }
    }

    suspend fun removeProductWish(wishId: String) {
        context.freeQuestDataStore.edit { p ->
            val current = decodeWishlist(p[Keys.WISHLIST_JSON]).filterNot { it.id == wishId }
            p[Keys.WISHLIST_JSON] = encodeWishlist(current)
        }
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

    private fun encodeWishlist(list: List<ProductWish>): String = JSONArray().apply {
        list.forEach { w ->
            put(JSONObject().apply {
                put("id", w.id)
                put("query", w.query)
                put("category", w.category?.name ?: JSONObject.NULL)
                put("createdAtEpochMs", w.createdAtEpochMs)
            })
        }
    }.toString()

    private fun decodeWishlist(raw: String?): List<ProductWish> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val catName = o.optString("category").takeIf { it.isNotBlank() && it != "null" }
                    add(
                        ProductWish(
                            id = o.optString("id"),
                            query = o.optString("query"),
                            category = catName?.let { n -> ResourceCategory.entries.firstOrNull { it.name == n } },
                            createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis())
                        )
                    )
                }
            }.filter { it.query.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
