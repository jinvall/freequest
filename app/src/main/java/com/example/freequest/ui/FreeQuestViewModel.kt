package com.example.freequest.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.freequest.classification.AiClassificationAuditor
import com.example.freequest.core.model.ClaimStatus
import com.example.freequest.core.model.ConnectorConfig
import com.example.freequest.core.model.CrawlLogEntry
import com.example.freequest.core.model.CrawlProgressState
import com.example.freequest.core.model.CrawlStrategy
import com.example.freequest.core.model.DiagnosticsSnapshot
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.LocationFilter
import com.example.freequest.core.model.NotificationPreferences
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.SavedEntry
import com.example.freequest.core.model.SavedSearch
import com.example.freequest.core.model.ScanSchedule
import com.example.freequest.core.model.SearchFilters
import com.example.freequest.core.model.TestSuiteResult
import com.example.freequest.crawler.HttpFetcher
import com.example.freequest.crawler.UrlCanonicalizer
import com.example.freequest.deduplication.DeduplicationEngine
import com.example.freequest.discovery.DiscoveryCoordinator
import com.example.freequest.discovery.NameCrawlState
import com.example.freequest.discovery.NameMatchResult
import com.example.freequest.discovery.NameSearchEngine
import com.example.freequest.discovery.NameSearchScope
import com.example.freequest.platform.android.ExportFormat
import com.example.freequest.platform.android.ExportManager
import com.example.freequest.platform.android.FreeQuestNotifier
import com.example.freequest.platform.android.FreeQuestWorkScheduler
import com.example.freequest.search.SearchEngine
import com.example.freequest.storage.AppPreferences
import com.example.freequest.storage.FreeQuestDatabase
import com.example.freequest.storage.FreeQuestRepository
import com.example.freequest.storage.PreferencesRepository
import com.example.freequest.testing.VerificationTestSuite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface AiAuditUiState {
    data object Idle : AiAuditUiState
    data class Running(val resourceId: String) : AiAuditUiState
    data class Success(val resourceId: String, val message: String) : AiAuditUiState
    data class Error(val resourceId: String, val message: String) : AiAuditUiState
}

class FreeQuestViewModel(application: Application) : AndroidViewModel(application) {
    private val db = FreeQuestDatabase.getInstance(application)
    private val repository = FreeQuestRepository(application, db.dao())
    private val prefsRepository = PreferencesRepository(application)
    private val aiAuditor = AiClassificationAuditor()

    private val coordinator = DiscoveryCoordinator(
        repository = repository,
        preferencesRepository = prefsRepository,
        onNewQualifyingOffers = { qualifying, financial ->
            val currentPrefs = preferences.value
            if (currentPrefs.notifications.enabled && currentPrefs.notifications.newQualifyingOffers) {
                val extra = if (financial > 0 && currentPrefs.notifications.financialAssistance) {
                    " ($financial financial assistance)"
                } else ""
                FreeQuestNotifier.postDiscoveryAlert(
                    application,
                    "FreeQuest found $qualifying verified free resource(s)",
                    "All passed mandatory zero-cost gates$extra."
                )
            }
        }
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSeedConnectors()
        }
    }

    val allResources: StateFlow<List<ResourceItem>> = repository.resources
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedEntries: StateFlow<List<SavedEntry>> = repository.savedEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val connectors: StateFlow<List<ConnectorConfig>> = repository.connectors
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val crawlLogs: StateFlow<List<CrawlLogEntry>> = repository.crawlLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedSearches: StateFlow<List<SavedSearch>> = repository.savedSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<AppPreferences> = prefsRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val crawlProgress: StateFlow<CrawlProgressState> = coordinator.progress

    private val queuedCount = repository.queuedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    private val failedCount = repository.failedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFilters = MutableStateFlow(SearchFilters())
    val searchFilters: StateFlow<SearchFilters> = _searchFilters.asStateFlow()

    val searchResults: StateFlow<List<ResourceItem>> = combine(
        allResources,
        searchQuery,
        searchFilters
    ) { items, query, filters ->
        SearchEngine.search(items, query, filters)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val diagnostics: StateFlow<DiagnosticsSnapshot> = combine(
        allResources,
        connectors,
        queuedCount,
        failedCount
    ) { items, conns, queued, failed ->
        val rt = Runtime.getRuntime()
        val usedMb = ((rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)).toInt()
        val maxMb = (rt.maxMemory() / (1024 * 1024)).toInt()
        DiagnosticsSnapshot(
            totalResources = items.size,
            verifiedCount = items.count { it.qualifiesForPrimary },
            tierACount = items.count { it.tier == EligibilityTier.UNCONDITIONALLY_FREE },
            tierBCount = items.count { it.tier == EligibilityTier.NONFINANCIAL_ELIGIBILITY },
            tierCCount = items.count { it.tier == EligibilityTier.LOGISTICAL_COST },
            tierDCount = items.count { it.tier == EligibilityTier.FINANCIALLY_CONDITIONAL },
            tierECount = items.count { it.tier == EligibilityTier.UNVERIFIED },
            tierFCount = items.count { it.tier == EligibilityTier.REJECTED },
            queuedUrls = queued,
            failedUrls = failed,
            databaseSizeBytes = repository.databaseSizeBytes(),
            memoryUsedMb = usedMb,
            memoryMaxMb = maxMb,
            networkConnected = isNetworkAvailable(getApplication()),
            activeConnectors = conns.count { it.enabled },
            totalConnectors = conns.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DiagnosticsSnapshot())

    private val _testResults = MutableStateFlow<List<TestSuiteResult>>(emptyList())
    val testResults: StateFlow<List<TestSuiteResult>> = _testResults.asStateFlow()

    private val _aiAuditState = MutableStateFlow<AiAuditUiState>(AiAuditUiState.Idle)
    val aiAuditState: StateFlow<AiAuditUiState> = _aiAuditState.asStateFlow()

    private val _huntQuery = MutableStateFlow("")
    val huntQuery: StateFlow<String> = _huntQuery.asStateFlow()

    private val _selectedHuntCategory = MutableStateFlow<ResourceCategory?>(null)
    val selectedHuntCategory: StateFlow<ResourceCategory?> = _selectedHuntCategory.asStateFlow()

    private val _huntTipLoading = MutableStateFlow(false)
    val huntTipLoading: StateFlow<Boolean> = _huntTipLoading.asStateFlow()

    private val _huntTip = MutableStateFlow<com.example.freequest.core.model.HuntTipResult?>(null)
    val huntTip: StateFlow<com.example.freequest.core.model.HuntTipResult?> = _huntTip.asStateFlow()

    private val _huntTipError = MutableStateFlow<String?>(null)
    val huntTipError: StateFlow<String?> = _huntTipError.asStateFlow()

    private val _nameCrawlState = MutableStateFlow(NameCrawlState())
    val nameCrawlState: StateFlow<NameCrawlState> = _nameCrawlState.asStateFlow()
    private var nameCrawlJob: Job? = null
    private val nameFetcher = HttpFetcher()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun updateNameSearchQuery(name: String) {
        _nameCrawlState.update { it.copy(fullName = name) }
    }

    fun updateNameLocationHint(location: String) {
        _nameCrawlState.update { it.copy(locationHint = location) }
    }

    fun toggleNameScope(scope: NameSearchScope) {
        _nameCrawlState.update { st ->
            val next = if (scope in st.selectedScopes && st.selectedScopes.size > 1) {
                st.selectedScopes - scope
            } else {
                st.selectedScopes + scope
            }
            st.copy(selectedScopes = next)
        }
    }

    fun setNameCrawlDepth(depth: Int) {
        _nameCrawlState.update { it.copy(maxDepth = depth.coerceIn(0, 4)) }
    }

    fun startNameCrawl(extraSeedUrls: List<String> = emptyList()) {
        val current = _nameCrawlState.value
        val cleanName = current.fullName.trim()
        if (cleanName.length < 2) {
            _snackbarMessage.value = "Enter your full name to search & crawl the web."
            return
        }
        nameCrawlJob?.cancel()
        val respectRobots = preferences.value.respectRobotsTxt
        _nameCrawlState.update {
            it.copy(
                isRunning = true,
                pagesCrawled = 0,
                linksDiscovered = 0,
                results = emptyList(),
                statusMessage = "Starting web search & crawl for \"$cleanName\"..."
            )
        }
        nameCrawlJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val existing = repository.getAllResourcesOnce().toMutableList()
                val results = NameSearchEngine.crawlNameAcrossWeb(
                    fetcher = nameFetcher,
                    fullName = cleanName,
                    locationHint = current.locationHint.trim(),
                    scopes = current.selectedScopes,
                    extraSeedUrls = extraSeedUrls,
                    maxDepth = current.maxDepth,
                    maxPages = current.maxPages,
                    respectRobots = respectRobots,
                    onProgress = { pages, links, message, partial ->
                        _nameCrawlState.update {
                            it.copy(
                                pagesCrawled = pages,
                                linksDiscovered = links,
                                statusMessage = message,
                                results = partial
                            )
                        }
                    },
                    onResourceVerified = { verified ->
                        val dup = DeduplicationEngine.checkDuplicate(verified, existing)
                        if (!dup.isDuplicate) {
                            repository.upsertResource(verified)
                            existing.add(verified)
                        }
                    }
                )
                repository.log(
                    "INFO",
                    "name-crawl",
                    "",
                    "Name crawl completed for \"$cleanName\": ${results.size} result(s) found."
                )
                _nameCrawlState.update {
                    it.copy(
                        isRunning = false,
                        results = results,
                        lastSearchedEpochMs = System.currentTimeMillis()
                    )
                }
            } catch (_: CancellationException) {
                _nameCrawlState.update {
                    it.copy(isRunning = false, statusMessage = "Name crawl stopped.")
                }
            } catch (e: Exception) {
                repository.log("ERROR", "name-crawl", "", "Name crawl failed: ${e.localizedMessage}")
                _nameCrawlState.update {
                    it.copy(isRunning = false, statusMessage = "Name crawl error: ${e.localizedMessage}")
                }
            }
        }
    }

    fun stopNameCrawl() {
        nameCrawlJob?.cancel()
        nameCrawlJob = null
        _nameCrawlState.update {
            it.copy(isRunning = false, statusMessage = "Name crawl stopped by user.")
        }
    }

    fun clearNameCrawl() {
        nameCrawlJob?.cancel()
        nameCrawlJob = null
        _nameCrawlState.value = NameCrawlState()
    }

    fun saveNameMatch(match: NameMatchResult) {
        val candidate = match.resourceCandidate ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertResource(candidate)
            repository.saveResource(
                resourceId = candidate.id,
                collectionName = "Name Matches",
                notes = "Found during name crawl: ${match.evidenceSnippet.take(160)}"
            )
            _snackbarMessage.value = "Saved \"${candidate.title}\" to Name Matches."
        }
    }

    fun updateHuntQuery(q: String) {
        _huntQuery.value = q
    }

    fun selectHuntCategory(category: ResourceCategory?) {
        _selectedHuntCategory.value = category
    }

    fun findProductFree(query: String = _huntQuery.value, category: ResourceCategory? = _selectedHuntCategory.value) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            _snackbarMessage.value = "Type what you want free (e.g. laptop, groceries, rent help)."
            return
        }
        _huntQuery.value = clean
        _searchQuery.value = clean
        coordinator.findProductFree(viewModelScope, clean, category)
        _snackbarMessage.value = "Hunting genuinely free matches for \"$clean\"..."
    }

    fun requestAiHuntTips(query: String = _huntQuery.value) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            _snackbarMessage.value = "Enter an item or cash need first."
            return
        }
        viewModelScope.launch {
            _huntTipLoading.value = true
            _huntTipError.value = null
            val res = aiAuditor.suggestFreeHuntTips(clean)
            _huntTipLoading.value = false
            res.fold(
                onSuccess = { _huntTip.value = it },
                onFailure = { _huntTipError.value = it.localizedMessage ?: "Unable to fetch AI hunt tips." }
            )
        }
    }

    fun clearHuntTips() {
        _huntTip.value = null
        _huntTipError.value = null
    }

    fun dismissOnboardingGuide() {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.dismissOnboardingGuide()
        }
    }

    fun addProductWish(query: String, category: ResourceCategory? = null) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.addProductWish(
                com.example.freequest.core.model.ProductWish(
                    query = clean,
                    category = category
                )
            )
            _snackbarMessage.value = "Saved \"$clean\" to your Free Watchlist."
        }
    }

    fun removeProductWish(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.removeProductWish(id)
        }
    }

    fun startScan() {
        coordinator.startScan(viewModelScope)
    }

    fun pauseScan() = coordinator.pause()

    fun resumeScan() = coordinator.resume()

    fun stopScan() = coordinator.stop()

    fun submitTargetUrl(url: String, category: ResourceCategory) {
        coordinator.submitUrlScan(viewModelScope, url, category)
        _snackbarMessage.value = "Queued URL for live crawl and verification."
    }

    fun submitMultipleUrls(urls: List<String>, category: ResourceCategory) {
        if (urls.isEmpty()) {
            _snackbarMessage.value = "Select at least one preset or enter a valid URL."
            return
        }
        coordinator.submitMultipleUrls(viewModelScope, urls, category)
        _snackbarMessage.value = "Queued ${urls.size} URL(s) for verification crawl."
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSearchFilters(transform: (SearchFilters) -> SearchFilters) {
        _searchFilters.value = transform(_searchFilters.value)
    }

    fun resetSearchFilters() {
        _searchFilters.value = SearchFilters()
    }

    fun saveCurrentSearch(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveSearch(name, _searchQuery.value)
            _snackbarMessage.value = "Saved search query."
        }
    }

    fun deleteSavedSearch(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSavedSearch(id)
        }
    }

    fun toggleBookmark(item: ResourceItem, currentlySaved: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (currentlySaved) {
                repository.removeSavedResource(item.id)
                _snackbarMessage.value = "Removed from Saved."
            } else {
                repository.saveResource(item.id)
                _snackbarMessage.value = "Bookmarked to Saved."
            }
        }
    }

    fun updateSavedEntry(resourceId: String, collection: String, notes: String, status: ClaimStatus) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveResource(resourceId, collection, notes, status)
            _snackbarMessage.value = "Updated saved record."
        }
    }

    fun toggleConnector(connector: ConnectorConfig, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleConnector(connector, enabled)
        }
    }

    fun addCustomConnector(name: String, url: String, type: String, category: ResourceCategory) {
        val canonical = UrlCanonicalizer.canonicalize(url)
        if (canonical == null) {
            _snackbarMessage.value = "Please enter a valid http(s) URL."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertConnector(
                ConnectorConfig(
                    id = "custom_${UUID.randomUUID().toString().take(8)}",
                    name = name.ifBlank { UrlCanonicalizer.extractDomain(canonical) },
                    type = type,
                    seedUrl = canonical,
                    defaultCategory = category,
                    trustScore = 68,
                    enabled = true,
                    requiresApiKey = false,
                    description = "User-defined public source connector."
                )
            )
            _snackbarMessage.value = "Added connector: ${name.ifBlank { canonical }}."
        }
    }

    fun addMultiplePresetsAsConnectors(
        presets: List<com.example.freequest.core.model.UrlPreset>,
        customUrls: List<String>,
        customName: String,
        customType: String,
        defaultCategory: ResourceCategory
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            var added = 0
            presets.forEach { p ->
                repository.upsertConnector(
                    ConnectorConfig(
                        id = "preset_${p.url.hashCode().toUInt().toString(16)}",
                        name = p.label,
                        type = p.type,
                        seedUrl = p.url,
                        defaultCategory = p.category,
                        trustScore = 80,
                        enabled = true,
                        requiresApiKey = false,
                        description = p.description
                    )
                )
                added++
            }
            customUrls.forEach { raw ->
                val canonical = UrlCanonicalizer.canonicalize(raw) ?: return@forEach
                repository.upsertConnector(
                    ConnectorConfig(
                        id = "custom_${UUID.randomUUID().toString().take(8)}",
                        name = if (customUrls.size == 1 && customName.isNotBlank()) customName else UrlCanonicalizer.extractDomain(canonical),
                        type = customType,
                        seedUrl = canonical,
                        defaultCategory = defaultCategory,
                        trustScore = 68,
                        enabled = true,
                        requiresApiKey = false,
                        description = "User-defined public source connector."
                    )
                )
                added++
            }
            _snackbarMessage.value = if (added > 0) "Added $added source connector(s)." else "No valid URLs selected."
        }
    }

    fun resetToProductAndCashConnectors() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.resetToProductAndCashDefaults()
            _snackbarMessage.value = "Reset connectors to Free Products & Cash defaults."
        }
    }

    fun deleteConnector(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteConnector(id)
        }
    }

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearLogs()
        }
    }

    fun setSchedule(schedule: ScanSchedule) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.setSchedule(schedule)
            FreeQuestWorkScheduler.applySchedule(getApplication(), schedule)
            _snackbarMessage.value = "Scan schedule set to ${schedule.label}."
        }
    }

    fun setCrawlStrategy(strategy: CrawlStrategy) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.setCrawlStrategy(strategy)
        }
    }

    fun setMaxDepth(depth: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.setMaxDepth(depth)
        }
    }

    fun setMaxPages(maxPages: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.setMaxPages(maxPages)
        }
    }

    fun setRespectRobots(respect: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.setRespectRobots(respect)
        }
    }

    fun updateNotifications(prefs: NotificationPreferences) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.updateNotifications(prefs)
        }
    }

    fun updateDefaultLocation(location: LocationFilter) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.updateDefaultLocation(location)
            _searchFilters.value = _searchFilters.value.copy(location = location)
            _snackbarMessage.value = "Updated location preferences (stored locally only)."
        }
    }

    fun runAiAudit(item: ResourceItem) {
        viewModelScope.launch {
            _aiAuditState.value = AiAuditUiState.Running(item.id)
            val result = aiAuditor.auditResource(item)
            result.fold(
                onSuccess = { summary ->
                    val updated = item.copy(
                        aiAudit = summary,
                        lastVerifiedAtEpochMs = System.currentTimeMillis()
                    )
                    withContext(Dispatchers.IO) {
                        repository.upsertResource(updated)
                        repository.log(
                            "INFO",
                            item.sourceWebsite,
                            item.canonicalUrl,
                            "AI audit completed (${summary.modelUsed}): suggested Tier ${summary.suggestedTier.code}."
                        )
                    }
                    _aiAuditState.value = AiAuditUiState.Success(
                        item.id,
                        "AI audit complete via ${summary.modelUsed}: Tier ${summary.suggestedTier.code}."
                    )
                },
                onFailure = { error ->
                    _aiAuditState.value = AiAuditUiState.Error(
                        item.id,
                        error.localizedMessage ?: "AI audit failed. Check network or App Check configuration."
                    )
                }
            )
        }
    }

    fun clearAiAuditState() {
        _aiAuditState.value = AiAuditUiState.Idle
    }

    fun runVerificationTestSuite() {
        viewModelScope.launch(Dispatchers.Default) {
            val results = VerificationTestSuite.runAll()
            _testResults.value = results
            val passed = results.count { it.passed }
            _snackbarMessage.value = "Verification suite: $passed/${results.size} passed."
        }
    }

    fun exportSavedToUri(uri: Uri, format: ExportFormat) {
        viewModelScope.launch(Dispatchers.IO) {
            val savedMap = savedEntries.value.associateBy { it.resourceId }
            val items = allResources.value.filter { it.id in savedMap.keys }.ifEmpty { allResources.value }
            val res = ExportManager.writeExport(getApplication(), uri, format, items, savedMap)
            res.fold(
                onSuccess = { _snackbarMessage.value = "Exported ${items.size} items as ${format.label}." },
                onFailure = { _snackbarMessage.value = "Export failed: ${it.localizedMessage}" }
            )
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = repository.exportBackupJson()
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                    it.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open backup destination.")
            }.fold(
                onSuccess = { _snackbarMessage.value = "Full SQLite backup exported." },
                onFailure = { _snackbarMessage.value = "Backup failed: ${it.localizedMessage}" }
            )
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Unable to read backup file.")
                repository.restoreBackupJson(json)
            }.fold(
                onSuccess = { count -> _snackbarMessage.value = "Restored $count resource(s) from backup." },
                onFailure = { _snackbarMessage.value = "Restore failed: ${it.localizedMessage}" }
            )
        }
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }
}
