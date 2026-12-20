package com.example.freequest.discovery

import com.example.freequest.core.model.ConnectorConfig
import com.example.freequest.core.model.CrawlProgressState
import com.example.freequest.core.model.CrawlStrategy
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.crawler.HttpFetcher
import com.example.freequest.crawler.UrlCanonicalizer
import com.example.freequest.deduplication.DeduplicationEngine
import com.example.freequest.extraction.ContentExtractor
import com.example.freequest.scraper.HtmlExtractor
import com.example.freequest.storage.CrawlQueueEntity
import com.example.freequest.storage.FreeQuestRepository
import com.example.freequest.storage.PreferencesRepository
import com.example.freequest.verification.VerificationPipeline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Orchestrates live asynchronous crawling across enabled connectors,
 * persistent SQLite crawl queues, robots.txt compliance, structured extraction,
 * deduplication, strict zero-cost classification, and verification.
 */
class DiscoveryCoordinator(
    private val repository: FreeQuestRepository,
    private val preferencesRepository: PreferencesRepository,
    private val fetcher: HttpFetcher = HttpFetcher(),
    private val onNewQualifyingOffers: (Int, Int) -> Unit = { _, _ -> }
) {
    private val _progress = MutableStateFlow(CrawlProgressState())
    val progress: StateFlow<CrawlProgressState> = _progress.asStateFlow()

    @Volatile
    private var paused = false

    @Volatile
    private var stopRequested = false

    private var activeJob: Job? = null

    fun startScan(scope: CoroutineScope) {
        if (_progress.value.isRunning) return
        paused = false
        stopRequested = false
        activeJob = scope.launch(Dispatchers.IO) {
            runFullScan()
        }
    }

    fun submitUrlScan(scope: CoroutineScope, rawUrl: String, category: ResourceCategory) {
        val canonical = UrlCanonicalizer.canonicalize(rawUrl)
        if (canonical == null) {
            scope.launch(Dispatchers.IO) {
                repository.log("ERROR", rawUrl, rawUrl, "Invalid URL submitted for targeted crawl.")
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            val domain = UrlCanonicalizer.extractDomain(canonical)
            repository.enqueueUrl(canonical, domain, category.name, trustScore = 70, depth = 0)
            repository.log("INFO", domain, canonical, "Queued targeted URL for verification crawl.")
            if (!_progress.value.isRunning) {
                paused = false
                stopRequested = false
                runQueueOnly()
            }
        }
    }

    fun pause() {
        paused = true
        _progress.update { it.copy(isPaused = true, statusMessage = "Paused by user") }
    }

    fun resume() {
        paused = false
        _progress.update { it.copy(isPaused = false, statusMessage = "Resuming crawl...") }
    }

    fun stop() {
        stopRequested = true
        paused = false
        activeJob?.cancel()
        _progress.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                statusMessage = "Stopped by user"
            )
        }
    }

    suspend fun runFullScan() {
        repository.ensureSeedConnectors()
        val prefs = preferencesRepository.preferences.first()
        val enabledConnectors = repository.getConnectorsOnce().filter { it.enabled }

        if (enabledConnectors.isEmpty()) {
            _progress.update { it.copy(isRunning = false, statusMessage = "No active connectors enabled") }
            return
        }

        // Seed persistent queue with enabled connectors
        enabledConnectors.forEach { conn ->
            val canonical = UrlCanonicalizer.canonicalize(conn.seedUrl) ?: return@forEach
            repository.enqueueUrl(
                canonicalUrl = canonical,
                domain = UrlCanonicalizer.extractDomain(canonical),
                category = conn.defaultCategory.name,
                trustScore = conn.trustScore,
                depth = 0
            )
        }

        executeQueue(
            maxPages = prefs.maxPagesPerScan,
            maxDepth = prefs.maxCrawlDepth,
            respectRobots = prefs.respectRobotsTxt,
            strategy = prefs.crawlStrategy,
            connectors = enabledConnectors
        )
    }

    private suspend fun runQueueOnly() {
        val prefs = preferencesRepository.preferences.first()
        val connectors = repository.getConnectorsOnce()
        executeQueue(
            maxPages = prefs.maxPagesPerScan,
            maxDepth = prefs.maxCrawlDepth,
            respectRobots = prefs.respectRobotsTxt,
            strategy = prefs.crawlStrategy,
            connectors = connectors
        )
    }

    private suspend fun executeQueue(
        maxPages: Int,
        maxDepth: Int,
        respectRobots: Boolean,
        strategy: CrawlStrategy,
        connectors: List<ConnectorConfig>
    ) {
        val existing = repository.getAllResourcesOnce().toMutableList()
        var processed = 0
        var newDiscoveries = 0
        var newQualifying = 0
        var newFinancial = 0
        var duplicates = 0
        var rejected = 0
        var errors = 0
        var rateLimits = 0
        var robotsBlocked = 0

        _progress.value = CrawlProgressState(
            isRunning = true,
            isPaused = false,
            pagesQueued = repository.nextQueuedTasks(100).size,
            statusMessage = "Initializing crawler queue (${strategy.label})..."
        )

        try {
            while (processed < maxPages && !stopRequested) {
                currentCoroutineContext().ensureActive()
                while (paused && !stopRequested) {
                    delay(350L)
                    currentCoroutineContext().ensureActive()
                }
                if (stopRequested) break

                val batch = repository.nextQueuedTasks(20)
                if (batch.isEmpty()) break

                val task: CrawlQueueEntity = if (strategy == CrawlStrategy.DEPTH_FIRST) {
                    batch.maxByOrNull { it.depth } ?: batch.first()
                } else {
                    batch.first()
                }

                _progress.update {
                    it.copy(
                        currentDomain = task.domain,
                        currentUrl = task.canonicalUrl,
                        pagesQueued = batch.size - 1,
                        statusMessage = "Crawling ${task.domain}..."
                    )
                }

                val result = fetcher.fetch(task.canonicalUrl, respectRobots = respectRobots)
                processed++

                if (result.blockedByRobots) {
                    robotsBlocked++
                    repository.updateQueueTask(task.copy(status = "BLOCKED_ROBOTS", lastError = result.errorMessage))
                    repository.log("ROBOTS", task.domain, task.canonicalUrl, "Respected robots.txt disallow rule.")
                    updateMetrics(processed, batch.size - 1, newDiscoveries, duplicates, rejected, errors, rateLimits, robotsBlocked)
                    continue
                }

                if (result.rateLimited) {
                    rateLimits++
                    repository.log("RATE_LIMIT", task.domain, task.canonicalUrl, "Backed off after rate-limit signal.")
                }

                if (result.statusCode !in 200..299 || result.body.isBlank()) {
                    errors++
                    repository.updateQueueTask(
                        task.copy(
                            status = "FAILED",
                            retryCount = task.retryCount + 1,
                            lastError = result.errorMessage ?: "HTTP ${result.statusCode}"
                        )
                    )
                    repository.log(
                        "ERROR",
                        task.domain,
                        task.canonicalUrl,
                        result.errorMessage ?: "Empty response (HTTP ${result.statusCode})"
                    )
                    updateMetrics(processed, batch.size - 1, newDiscoveries, duplicates, rejected, errors, rateLimits, robotsBlocked)
                    continue
                }

                val parsed = HtmlExtractor.parse(result.body, result.finalUrl, result.contentType)
                val defaultCategory = ResourceCategory.entries.firstOrNull { it.name == task.defaultCategory }
                    ?: ResourceCategory.DIGITAL_PRODUCTS
                val matchingConnector = connectors.firstOrNull {
                    UrlCanonicalizer.extractDomain(it.seedUrl) == task.domain
                }
                var discoveredFromThisPage = 0

                if (parsed.isFeed && parsed.feedEntries.isNotEmpty()) {
                    for (entry in parsed.feedEntries.take(15)) {
                        val candidate = ContentExtractor.extractFromFeedEntry(
                            entry = entry,
                            sourceFeedUrl = result.finalUrl,
                            feedProvider = parsed.authorOrProvider.ifBlank { task.domain },
                            defaultCategory = defaultCategory
                        )
                        val verified = VerificationPipeline.verify(candidate, task.trustScore)
                        val outcome = ingestVerifiedItem(verified, existing)
                        when (outcome) {
                            IngestOutcome.NEW_QUALIFYING -> {
                                newDiscoveries++
                                newQualifying++
                                discoveredFromThisPage++
                                if (verified.category == ResourceCategory.MONEY_AND_FINANCE) newFinancial++
                            }
                            IngestOutcome.NEW_OTHER -> {
                                newDiscoveries++
                                discoveredFromThisPage++
                                if (verified.tier.code == "F") rejected++
                            }
                            IngestOutcome.DUPLICATE -> duplicates++
                        }
                    }
                    repository.log("INFO", task.domain, task.canonicalUrl, "Parsed ${parsed.feedEntries.size} feed entries ($discoveredFromThisPage new).")
                } else if (parsed.isSitemap) {
                    if (task.depth < maxDepth) {
                        parsed.sitemapUrls.take(12).forEach { loc ->
                            val cUrl = UrlCanonicalizer.canonicalize(loc) ?: return@forEach
                            repository.enqueueUrl(cUrl, UrlCanonicalizer.extractDomain(cUrl), task.defaultCategory, task.trustScore, task.depth + 1)
                        }
                    }
                    repository.log("INFO", task.domain, task.canonicalUrl, "Discovered ${parsed.sitemapUrls.size} sitemap URLs.")
                } else {
                    if (parsed.requiresJsHint) {
                        repository.log("WARN", task.domain, task.canonicalUrl, "Page appears JS-rendered; extracted static fallback metadata only.")
                    }
                    val candidate = ContentExtractor.extractFromPage(parsed, defaultCategory)
                    val verified = VerificationPipeline.verify(candidate, task.trustScore)
                    when (ingestVerifiedItem(verified, existing)) {
                        IngestOutcome.NEW_QUALIFYING -> {
                            newDiscoveries++
                            newQualifying++
                            discoveredFromThisPage++
                            if (verified.category == ResourceCategory.MONEY_AND_FINANCE) newFinancial++
                        }
                        IngestOutcome.NEW_OTHER -> {
                            newDiscoveries++
                            discoveredFromThisPage++
                            if (verified.tier.code == "F") rejected++
                        }
                        IngestOutcome.DUPLICATE -> duplicates++
                    }

                    // Enqueue same-domain links for BFS/DFS discovery within depth cap
                    if (task.depth < maxDepth) {
                        parsed.outboundLinks
                            .filter { UrlCanonicalizer.extractDomain(it) == task.domain }
                            .take(6)
                            .forEach { link ->
                                val cUrl = UrlCanonicalizer.canonicalize(link) ?: return@forEach
                                repository.enqueueUrl(cUrl, task.domain, task.defaultCategory, task.trustScore, task.depth + 1)
                            }
                    }
                    repository.log(
                        "INFO",
                        task.domain,
                        task.canonicalUrl,
                        "Verified as Tier ${verified.tier.code} (${verified.tier.label})."
                    )
                }

                repository.updateQueueTask(task.copy(status = "DONE", lastError = null))
                if (matchingConnector != null) {
                    repository.upsertConnector(
                        matchingConnector.copy(
                            lastSuccessAtEpochMs = System.currentTimeMillis(),
                            lastError = null,
                            itemsDiscovered = matchingConnector.itemsDiscovered + discoveredFromThisPage
                        )
                    )
                }
                updateMetrics(processed, repository.nextQueuedTasks(100).size, newDiscoveries, duplicates, rejected, errors, rateLimits, robotsBlocked)
            }

            val finishedAt = System.currentTimeMillis()
            preferencesRepository.recordLastScan(finishedAt)
            if (newQualifying > 0) {
                onNewQualifyingOffers(newQualifying, newFinancial)
            }
            _progress.update {
                it.copy(
                    isRunning = false,
                    isPaused = false,
                    currentDomain = "",
                    currentUrl = "",
                    lastScanEpochMs = finishedAt,
                    statusMessage = "Scan complete: $newDiscoveries new ($newQualifying verified free), $duplicates deduplicated, $errors errors"
                )
            }
        } catch (e: CancellationException) {
            _progress.update { it.copy(isRunning = false, isPaused = false, statusMessage = "Scan cancelled") }
            throw e
        } catch (e: Exception) {
            repository.log("ERROR", "engine", "", "Crawl loop failed: ${e.localizedMessage}")
            _progress.update {
                it.copy(
                    isRunning = false,
                    isPaused = false,
                    statusMessage = "Error: ${e.localizedMessage ?: "Unknown crawler failure"}"
                )
            }
        }
    }

    private enum class IngestOutcome { NEW_QUALIFYING, NEW_OTHER, DUPLICATE }

    private suspend fun ingestVerifiedItem(
        item: ResourceItem,
        existing: MutableList<ResourceItem>
    ): IngestOutcome {
        val dup = DeduplicationEngine.checkDuplicate(item, existing)
        if (dup.isDuplicate && dup.matchedExistingId != null) {
            val idx = existing.indexOfFirst { it.id == dup.matchedExistingId }
            if (idx >= 0) {
                val merged = DeduplicationEngine.mergeDuplicate(existing[idx], item)
                existing[idx] = merged
                repository.upsertResource(merged)
            }
            return IngestOutcome.DUPLICATE
        }
        existing.add(item)
        repository.upsertResource(item)
        return if (item.qualifiesForPrimary) IngestOutcome.NEW_QUALIFYING else IngestOutcome.NEW_OTHER
    }

    private fun updateMetrics(
        processed: Int,
        queued: Int,
        newDiscoveries: Int,
        duplicates: Int,
        rejected: Int,
        errors: Int,
        rateLimits: Int,
        robotsBlocked: Int
    ) {
        _progress.update {
            it.copy(
                pagesProcessed = processed,
                pagesQueued = queued,
                newDiscoveries = newDiscoveries,
                duplicatesConsolidated = duplicates,
                rejectedCount = rejected,
                errorCount = errors,
                rateLimitEvents = rateLimits,
                robotsBlockedEvents = robotsBlocked
            )
        }
    }
}
