package com.example.freequest.storage

import android.content.Context
import com.example.freequest.connector.DefaultConnectors
import com.example.freequest.core.model.ClaimStatus
import com.example.freequest.core.model.ConnectorConfig
import com.example.freequest.core.model.CrawlLogEntry
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.SavedEntry
import com.example.freequest.core.model.SavedSearch
import com.example.freequest.storage.ResourceMappers.toDomain
import com.example.freequest.storage.ResourceMappers.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class FreeQuestRepository(
    private val context: Context,
    private val dao: FreeQuestDao
) {
    val resources: Flow<List<ResourceItem>> =
        dao.observeAllResources().map { list -> list.map { it.toDomain() } }

    val savedEntries: Flow<List<SavedEntry>> =
        dao.observeSavedEntries().map { list -> list.map { it.toDomain() } }

    val connectors: Flow<List<ConnectorConfig>> =
        dao.observeConnectors().map { list -> list.map { it.toDomain() } }

    val crawlLogs: Flow<List<CrawlLogEntry>> =
        dao.observeCrawlLogs().map { list -> list.map { it.toDomain() } }

    val savedSearches: Flow<List<SavedSearch>> =
        dao.observeSavedSearches().map { list -> list.map { it.toDomain() } }

    val queuedCount: Flow<Int> = dao.observeQueuedCount()
    val failedCount: Flow<Int> = dao.observeFailedCount()

    private val obsoleteDevConnectorIds = setOf(
        "conn_fdroid_apps", "conn_mit_ocw", "conn_freecodecamp",
        "conn_nasa_opendata", "conn_standard_ebooks", "conn_usagov_news"
    )

    suspend fun ensureSeedConnectors() {
        val existing = dao.getConnectorsOnce()
        // Automatically disable old developer-news connectors from earlier installs
        existing.filter { it.id in obsoleteDevConnectorIds && it.enabled }.forEach { old ->
            dao.upsertConnector(old.copy(enabled = false))
        }
        dao.insertConnectorsIfMissing(DefaultConnectors.initial.map { it.toEntity() })
    }

    suspend fun resetToProductAndCashDefaults() {
        dao.getConnectorsOnce().forEach { dao.deleteConnector(it.id) }
        dao.insertConnectorsIfMissing(DefaultConnectors.initial.map { it.toEntity() })
    }

    suspend fun getAllResourcesOnce(): List<ResourceItem> =
        dao.getAllResourcesOnce().map { it.toDomain() }

    suspend fun upsertResource(item: ResourceItem) = dao.upsertResource(item.toEntity())

    suspend fun deleteResource(id: String) {
        dao.deleteSavedEntry(id)
        dao.deleteResourceById(id)
    }

    suspend fun saveResource(resourceId: String, collectionName: String = "General", notes: String = "", status: ClaimStatus = ClaimStatus.SAVED) {
        dao.upsertSavedEntry(
            SavedEntry(
                resourceId = resourceId,
                collectionName = collectionName.ifBlank { "General" },
                notes = notes,
                status = status,
                savedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun removeSavedResource(resourceId: String) = dao.deleteSavedEntry(resourceId)

    suspend fun toggleConnector(config: ConnectorConfig, enabled: Boolean) {
        dao.upsertConnector(config.copy(enabled = enabled).toEntity())
    }

    suspend fun upsertConnector(config: ConnectorConfig) {
        dao.upsertConnector(config.toEntity())
    }

    suspend fun deleteConnector(id: String) = dao.deleteConnector(id)

    suspend fun getConnectorsOnce(): List<ConnectorConfig> =
        dao.getConnectorsOnce().map { it.toDomain() }

    suspend fun enqueueUrl(canonicalUrl: String, domain: String, category: String, trustScore: Int, depth: Int) {
        dao.enqueueIfAbsent(
            CrawlQueueEntity(
                canonicalUrl = canonicalUrl,
                domain = domain,
                defaultCategory = category,
                trustScore = trustScore,
                depth = depth,
                status = "QUEUED",
                retryCount = 0,
                lastError = null,
                queuedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun nextQueuedTasks(limit: Int): List<CrawlQueueEntity> = dao.getQueuedTasks(limit)

    suspend fun updateQueueTask(task: CrawlQueueEntity) = dao.upsertQueueTask(task)

    suspend fun clearCompletedQueue() = dao.pruneCompletedQueue()

    suspend fun log(level: String, domain: String, url: String, message: String) {
        dao.insertLog(
            CrawlLogEntry(
                level = level,
                domain = domain,
                url = url,
                message = message
            ).toEntity()
        )
        dao.trimOldLogs()
    }

    suspend fun clearLogs() = dao.clearLogs()

    suspend fun saveSearch(name: String, queryText: String) {
        if (queryText.isBlank()) return
        dao.upsertSavedSearch(
            SavedSearch(
                name = name.ifBlank { queryText.take(28) },
                queryText = queryText.trim()
            ).toEntity()
        )
    }

    suspend fun deleteSavedSearch(id: String) = dao.deleteSavedSearch(id)

    fun databaseSizeBytes(): Long {
        val dbFile: File = context.getDatabasePath(FreeQuestDatabase.DB_NAME)
        val walFile = File("${dbFile.path}-wal")
        val shmFile = File("${dbFile.path}-shm")
        return listOf(dbFile, walFile, shmFile).sumOf { if (it.exists()) it.length() else 0L }
    }

    suspend fun exportBackupJson(): String {
        val resources = dao.getAllResourcesOnce()
        val saved = dao.getAllSavedEntriesOnce()
        val connectors = dao.getConnectorsOnce()
        val root = JSONObject().apply {
            put("app", "FreeQuest")
            put("schemaVersion", 1)
            put("exportedAtEpochMs", System.currentTimeMillis())
            put("resources", JSONArray().apply {
                resources.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("title", r.title)
                        put("description", r.description)
                        put("category", r.category)
                        put("subcategory", r.subcategory)
                        put("originalUrl", r.originalUrl)
                        put("canonicalUrl", r.canonicalUrl)
                        put("directClaimUrl", r.directClaimUrl)
                        put("termsUrl", r.termsUrl ?: JSONObject.NULL)
                        put("sourceWebsite", r.sourceWebsite)
                        put("provider", r.provider)
                        put("location", r.location)
                        put("geographicRestrictions", r.geographicRestrictions)
                        put("isOnlineAccess", r.isOnlineAccess)
                        put("isDeliveryAvailable", r.isDeliveryAvailable)
                        put("availability", r.availability)
                        put("quantityLimitations", r.quantityLimitations)
                        put("eligibilitySummary", r.eligibilitySummary)
                        put("explanation", r.explanation)
                        put("discoveredAtEpochMs", r.discoveredAtEpochMs)
                        put("lastVerifiedAtEpochMs", r.lastVerifiedAtEpochMs)
                        put("contactInfo", r.contactInfo)
                        put("imageUrl", r.imageUrl ?: JSONObject.NULL)
                        put("contentFingerprint", r.contentFingerprint)
                        put("tierCode", r.tierCode)
                        put("conditionsJson", r.conditionsJson)
                        put("scoresJson", r.scoresJson)
                        put("gateChecksJson", r.gateChecksJson)
                        put("evidenceExcerptsJson", r.evidenceExcerptsJson)
                        put("alternateSourcesJson", r.alternateSourcesJson)
                        put("aiAuditJson", r.aiAuditJson ?: JSONObject.NULL)
                    })
                }
            })
            put("savedEntries", JSONArray().apply {
                saved.forEach { s ->
                    put(JSONObject().apply {
                        put("resourceId", s.resourceId)
                        put("collectionName", s.collectionName)
                        put("notes", s.notes)
                        put("status", s.status)
                        put("savedAtEpochMs", s.savedAtEpochMs)
                    })
                }
            })
            put("connectors", JSONArray().apply {
                connectors.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("type", c.type)
                        put("seedUrl", c.seedUrl)
                        put("defaultCategory", c.defaultCategory)
                        put("trustScore", c.trustScore)
                        put("enabled", c.enabled)
                        put("description", c.description)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun restoreBackupJson(rawJson: String): Int {
        val root = JSONObject(rawJson)
        val resArr = root.optJSONArray("resources") ?: JSONArray()
        var restored = 0
        for (i in 0 until resArr.length()) {
            val o = resArr.getJSONObject(i)
            val entity = ResourceEntity(
                id = o.getString("id"),
                title = o.optString("title"),
                description = o.optString("description"),
                category = o.optString("category", "DIGITAL_PRODUCTS"),
                subcategory = o.optString("subcategory"),
                originalUrl = o.optString("originalUrl"),
                canonicalUrl = o.optString("canonicalUrl"),
                directClaimUrl = o.optString("directClaimUrl"),
                termsUrl = o.optString("termsUrl").takeIf { it.isNotBlank() && it != "null" },
                sourceWebsite = o.optString("sourceWebsite"),
                provider = o.optString("provider"),
                location = o.optString("location", "Unknown"),
                geographicRestrictions = o.optString("geographicRestrictions", "UNKNOWN"),
                isOnlineAccess = o.optBoolean("isOnlineAccess", true),
                isDeliveryAvailable = o.optBoolean("isDeliveryAvailable", false),
                availability = o.optString("availability", "UNKNOWN"),
                quantityLimitations = o.optString("quantityLimitations", "Unknown"),
                eligibilitySummary = o.optString("eligibilitySummary"),
                explanation = o.optString("explanation"),
                expirationDateEpochMs = null,
                publicationDateEpochMs = null,
                discoveredAtEpochMs = o.optLong("discoveredAtEpochMs", System.currentTimeMillis()),
                lastVerifiedAtEpochMs = o.optLong("lastVerifiedAtEpochMs", System.currentTimeMillis()),
                contactInfo = o.optString("contactInfo", "Unknown"),
                imageUrl = o.optString("imageUrl").takeIf { it.isNotBlank() && it != "null" },
                contentFingerprint = o.optString("contentFingerprint"),
                tierCode = o.optString("tierCode", "E"),
                conditionsJson = o.optString("conditionsJson", "{}"),
                scoresJson = o.optString("scoresJson", "{}"),
                gateChecksJson = o.optString("gateChecksJson", "[]"),
                evidenceExcerptsJson = o.optString("evidenceExcerptsJson", "[]"),
                alternateSourcesJson = o.optString("alternateSourcesJson", "[]"),
                aiAuditJson = o.optString("aiAuditJson").takeIf { it.isNotBlank() && it != "null" }
            )
            dao.upsertResource(entity)
            restored++
        }
        val savedArr = root.optJSONArray("savedEntries") ?: JSONArray()
        for (i in 0 until savedArr.length()) {
            val s = savedArr.getJSONObject(i)
            dao.upsertSavedEntry(
                SavedEntryEntity(
                    resourceId = s.getString("resourceId"),
                    collectionName = s.optString("collectionName", "General"),
                    notes = s.optString("notes", ""),
                    status = s.optString("status", "SAVED"),
                    savedAtEpochMs = s.optLong("savedAtEpochMs", System.currentTimeMillis())
                )
            )
        }
        return restored
    }
}
