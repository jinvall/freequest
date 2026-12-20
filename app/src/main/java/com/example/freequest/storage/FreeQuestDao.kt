package com.example.freequest.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FreeQuestDao {
    // Resources
    @Query("SELECT * FROM resources ORDER BY lastVerifiedAtEpochMs DESC")
    fun observeAllResources(): Flow<List<ResourceEntity>>

    @Query("SELECT * FROM resources")
    suspend fun getAllResourcesOnce(): List<ResourceEntity>

    @Query("SELECT * FROM resources WHERE id = :id LIMIT 1")
    suspend fun getResourceById(id: String): ResourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResource(entity: ResourceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertResources(entities: List<ResourceEntity>)

    @Query("DELETE FROM resources WHERE id = :id")
    suspend fun deleteResourceById(id: String)

    @Query("DELETE FROM resources")
    suspend fun clearAllResources()

    // Saved entries
    @Query("SELECT * FROM saved_entries ORDER BY savedAtEpochMs DESC")
    fun observeSavedEntries(): Flow<List<SavedEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedEntry(entry: SavedEntryEntity)

    @Query("DELETE FROM saved_entries WHERE resourceId = :resourceId")
    suspend fun deleteSavedEntry(resourceId: String)

    @Query("SELECT * FROM saved_entries")
    suspend fun getAllSavedEntriesOnce(): List<SavedEntryEntity>

    // Connectors
    @Query("SELECT * FROM connectors ORDER BY trustScore DESC, name ASC")
    fun observeConnectors(): Flow<List<ConnectorEntity>>

    @Query("SELECT * FROM connectors")
    suspend fun getConnectorsOnce(): List<ConnectorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConnector(connector: ConnectorEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConnectorsIfMissing(connectors: List<ConnectorEntity>)

    @Query("DELETE FROM connectors WHERE id = :id")
    suspend fun deleteConnector(id: String)

    // Crawl queue
    @Query("SELECT * FROM crawl_queue WHERE status = 'QUEUED' ORDER BY depth ASC, queuedAtEpochMs ASC LIMIT :limit")
    suspend fun getQueuedTasks(limit: Int): List<CrawlQueueEntity>

    @Query("SELECT COUNT(*) FROM crawl_queue WHERE status = 'QUEUED'")
    fun observeQueuedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM crawl_queue WHERE status = 'FAILED'")
    fun observeFailedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueueIfAbsent(entity: CrawlQueueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueueTask(entity: CrawlQueueEntity)

    @Query("DELETE FROM crawl_queue WHERE status != 'QUEUED'")
    suspend fun pruneCompletedQueue()

    @Query("DELETE FROM crawl_queue")
    suspend fun clearQueue()

    // Crawl logs
    @Query("SELECT * FROM crawl_logs ORDER BY timestampEpochMs DESC LIMIT 150")
    fun observeCrawlLogs(): Flow<List<CrawlLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: CrawlLogEntity)

    @Query("DELETE FROM crawl_logs WHERE id NOT IN (SELECT id FROM crawl_logs ORDER BY timestampEpochMs DESC LIMIT 300)")
    suspend fun trimOldLogs()

    @Query("DELETE FROM crawl_logs")
    suspend fun clearLogs()

    // Saved searches
    @Query("SELECT * FROM saved_searches ORDER BY createdAtEpochMs DESC")
    fun observeSavedSearches(): Flow<List<SavedSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedSearch(search: SavedSearchEntity)

    @Query("DELETE FROM saved_searches WHERE id = :id")
    suspend fun deleteSavedSearch(id: String)
}
