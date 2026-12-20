package com.example.freequest.storage

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "resources",
    indices = [
        Index(value = ["canonicalUrl"], unique = true),
        Index(value = ["category"]),
        Index(value = ["tierCode"]),
        Index(value = ["availability"]),
        Index(value = ["contentFingerprint"]),
        Index(value = ["lastVerifiedAtEpochMs"])
    ]
)
data class ResourceEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String,
    val subcategory: String,
    val originalUrl: String,
    val canonicalUrl: String,
    val directClaimUrl: String,
    val termsUrl: String?,
    val sourceWebsite: String,
    val provider: String,
    val location: String,
    val geographicRestrictions: String,
    val isOnlineAccess: Boolean,
    val isDeliveryAvailable: Boolean,
    val availability: String,
    val quantityLimitations: String,
    val eligibilitySummary: String,
    val explanation: String,
    val expirationDateEpochMs: Long?,
    val publicationDateEpochMs: Long?,
    val discoveredAtEpochMs: Long,
    val lastVerifiedAtEpochMs: Long,
    val contactInfo: String,
    val imageUrl: String?,
    val contentFingerprint: String,
    val tierCode: String,
    val conditionsJson: String,
    val scoresJson: String,
    val gateChecksJson: String,
    val evidenceExcerptsJson: String,
    val alternateSourcesJson: String,
    val aiAuditJson: String?,
    val isTestFixture: Boolean = false
)

@Entity(
    tableName = "saved_entries",
    indices = [Index(value = ["collectionName"]), Index(value = ["status"])]
)
data class SavedEntryEntity(
    @PrimaryKey val resourceId: String,
    val collectionName: String,
    val notes: String,
    val status: String,
    val savedAtEpochMs: Long
)

@Entity(
    tableName = "connectors",
    indices = [Index(value = ["enabled"])]
)
data class ConnectorEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val seedUrl: String,
    val defaultCategory: String,
    val trustScore: Int,
    val enabled: Boolean,
    val requiresApiKey: Boolean,
    val apiKeyPresent: Boolean,
    val description: String,
    val lastSuccessAtEpochMs: Long?,
    val lastError: String?,
    val itemsDiscovered: Int
)

@Entity(
    tableName = "crawl_queue",
    indices = [Index(value = ["status"]), Index(value = ["domain"])]
)
data class CrawlQueueEntity(
    @PrimaryKey val canonicalUrl: String,
    val domain: String,
    val defaultCategory: String,
    val trustScore: Int,
    val depth: Int,
    val status: String, // QUEUED, DONE, FAILED, BLOCKED_ROBOTS
    val retryCount: Int,
    val lastError: String?,
    val queuedAtEpochMs: Long
)

@Entity(
    tableName = "crawl_logs",
    indices = [Index(value = ["timestampEpochMs"]), Index(value = ["level"])]
)
data class CrawlLogEntity(
    @PrimaryKey val id: String,
    val timestampEpochMs: Long,
    val level: String,
    val domain: String,
    val url: String,
    val message: String
)

@Entity(tableName = "saved_searches")
data class SavedSearchEntity(
    @PrimaryKey val id: String,
    val name: String,
    val queryText: String,
    val createdAtEpochMs: Long
)
