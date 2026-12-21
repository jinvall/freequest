package com.example.freequest.discovery

import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.UrlPreset
import com.example.freequest.crawler.HttpFetcher
import com.example.freequest.crawler.UrlCanonicalizer
import com.example.freequest.extraction.ContentExtractor
import com.example.freequest.scraper.HtmlExtractor
import com.example.freequest.verification.VerificationPipeline
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.jsoup.Jsoup
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

enum class NameSearchScope(
    val label: String,
    val querySuffix: String,
    val defaultCategory: ResourceCategory
) {
    UNCLAIMED_MONEY(
        label = "Unclaimed Cash",
        querySuffix = "\"unclaimed property\" OR \"unclaimed money\"",
        defaultCategory = ResourceCategory.UNCLAIMED_MONEY
    ),
    SETTLEMENTS(
        label = "Settlements",
        querySuffix = "settlement OR payout OR claim",
        defaultCategory = ResourceCategory.SETTLEMENTS
    ),
    GRANTS_SCHOLARSHIPS(
        label = "Grants & Awards",
        querySuffix = "grant OR scholarship OR award",
        defaultCategory = ResourceCategory.CASH_GRANTS
    ),
    GIVEAWAYS(
        label = "Giveaways",
        querySuffix = "giveaway OR sweepstakes OR winner",
        defaultCategory = ResourceCategory.LOCAL_GIVEAWAYS
    ),
    GENERAL_WEB(
        label = "All Web",
        querySuffix = "",
        defaultCategory = ResourceCategory.OPPORTUNITIES
    )
}

data class NameMatchResult(
    val url: String,
    val domain: String,
    val title: String,
    val snippet: String,
    val matchedScopes: List<NameSearchScope>,
    val exactNameInPage: Boolean,
    val exactNameInSnippet: Boolean,
    val crawledStatusCode: Int? = null,
    val crawledLinksFound: Int = 0,
    val crawlDepthLevel: Int = 0,
    val linkedFromUrl: String? = null,
    val evidenceSnippet: String = "",
    val tier: EligibilityTier? = null,
    val resourceCandidate: ResourceItem? = null
)

data class NameCrawlState(
    val isRunning: Boolean = false,
    val fullName: String = "",
    val locationHint: String = "",
    val selectedScopes: Set<NameSearchScope> = setOf(
        NameSearchScope.UNCLAIMED_MONEY,
        NameSearchScope.SETTLEMENTS,
        NameSearchScope.GENERAL_WEB
    ),
    val maxDepth: Int = 2,
    val maxPages: Int = 24,
    val pagesCrawled: Int = 0,
    val linksDiscovered: Int = 0,
    val statusMessage: String = "Enter your full name to search & crawl public web pages.",
    val results: List<NameMatchResult> = emptyList(),
    val lastSearchedEpochMs: Long? = null
)

/**
 * Real multi-depth public web search & crawl engine keyed by a user's full name.
 * Uses DuckDuckGo Lite HTML (no API key required) + FreeQuest's HttpFetcher/robots.txt
 * pipeline to scrape seed hits and follow discovered links across the WWW.
 */
object NameSearchEngine {

    val officialNamePortals: List<UrlPreset> = listOf(
        UrlPreset(
            label = "MissingMoney.com",
            url = "https://www.missingmoney.com/",
            type = "DIRECTORY",
            category = ResourceCategory.UNCLAIMED_MONEY,
            description = "Official multi-state unclaimed property & cash lookup by name."
        ),
        UrlPreset(
            label = "USA.gov Unclaimed Money",
            url = "https://www.usa.gov/unclaimed-money",
            type = "DIRECTORY",
            category = ResourceCategory.UNCLAIMED_MONEY,
            description = "Federal directory for forgotten paychecks, bank funds, and tax refunds."
        ),
        UrlPreset(
            label = "Unclaimed.org (NAUPA)",
            url = "https://unclaimed.org/",
            type = "DIRECTORY",
            category = ResourceCategory.UNCLAIMED_MONEY,
            description = "Direct links to every official U.S. state treasury name search."
        ),
        UrlPreset(
            label = "Open Cash Settlements",
            url = "https://topclassactions.com/category/lawsuit-settlements/open-lawsuit-settlements/",
            type = "DIRECTORY",
            category = ResourceCategory.SETTLEMENTS,
            description = "Active class-action settlement payouts & claim notices."
        ),
        UrlPreset(
            label = "USA.gov Benefit Finder",
            url = "https://www.usa.gov/benefit-finder",
            type = "DIRECTORY",
            category = ResourceCategory.CASH_GRANTS,
            description = "Official federal benefits, grants, and cash assistance directory."
        )
    )

    private val skipCrawlDomains = setOf(
        "duckduckgo.com",
        "facebook.com",
        "instagram.com",
        "tiktok.com",
        "youtube.com",
        "youtu.be",
        "x.com",
        "twitter.com",
        "linkedin.com"
    )

    fun buildQuery(fullName: String, locationHint: String, scope: NameSearchScope): String {
        val cleanName = fullName.trim().replace("\"", "")
        val cleanLoc = locationHint.trim().replace("\"", "")
        return buildString {
            append('"').append(cleanName).append('"')
            if (cleanLoc.isNotBlank()) {
                append(' ').append(cleanLoc)
            }
            if (scope.querySuffix.isNotBlank()) {
                append(' ').append(scope.querySuffix)
            }
        }
    }

    fun containsExactName(text: String, fullName: String): Boolean {
        val needle = fullName.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
        if (needle.length < 2) return false
        val hay = text.replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
        return needle in hay
    }

    fun extractNameExcerpt(plainText: String, fullName: String, radius: Int = 95): String? {
        val normalizedName = fullName.trim().replace(Regex("\\s+"), " ")
        if (normalizedName.length < 2) return null
        val normalizedText = plainText.replace(Regex("\\s+"), " ").trim()
        val idx = normalizedText.indexOf(normalizedName, ignoreCase = true)
        if (idx < 0) return null
        val start = (idx - radius).coerceAtLeast(0)
        val end = (idx + normalizedName.length + radius).coerceAtMost(normalizedText.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < normalizedText.length) "…" else ""
        return prefix + normalizedText.substring(start, end).trim() + suffix
    }

    suspend fun searchWebForName(
        fetcher: HttpFetcher,
        fullName: String,
        locationHint: String,
        scopes: Set<NameSearchScope>,
        maxResultsPerScope: Int = 8
    ): List<NameMatchResult> {
        val cleanName = fullName.trim()
        if (cleanName.isEmpty()) return emptyList()
        val activeScopes = scopes.ifEmpty { setOf(NameSearchScope.GENERAL_WEB) }

        val merged = linkedMapOf<String, NameMatchResult>()
        for (scope in activeScopes) {
            currentCoroutineContext().ensureActive()
            val query = buildQuery(cleanName, locationHint, scope)
            val encoded = URLEncoder.encode(query, "UTF-8")
            val searchUrl = "https://lite.duckduckgo.com/lite/?q=$encoded"
            val res = fetcher.fetch(searchUrl, respectRobots = false, maxRetries = 1)
            if (res.statusCode !in 200..299 || res.body.isBlank()) continue

            val hits = parseDuckDuckGoLite(res.body, searchUrl, cleanName, scope, maxResultsPerScope)
            for (hit in hits) {
                val existing = merged[hit.url]
                if (existing == null) {
                    merged[hit.url] = hit
                } else {
                    merged[hit.url] = existing.copy(
                        matchedScopes = (existing.matchedScopes + hit.matchedScopes).distinct(),
                        exactNameInSnippet = existing.exactNameInSnippet || hit.exactNameInSnippet
                    )
                }
            }
        }
        return merged.values.toList()
    }

    fun parseDuckDuckGoLite(
        html: String,
        baseUrl: String,
        fullName: String,
        scope: NameSearchScope,
        maxResults: Int = 8
    ): List<NameMatchResult> {
        val doc = Jsoup.parse(html, baseUrl)
        val links = doc.select("a.result-link")
        val snippets = doc.select("td.result-snippet")
        val hits = mutableListOf<NameMatchResult>()

        for (i in links.indices) {
            val anchor = links[i]
            val title = anchor.text().trim()
            val rawHref = anchor.attr("href").trim()
            val unwrapped = unwrapDuckDuckGoRedirect(rawHref)
            val canonical = UrlCanonicalizer.canonicalize(unwrapped) ?: continue
            val domain = UrlCanonicalizer.extractDomain(canonical).lowercase(Locale.ROOT)
            if (title.isBlank()) continue
            val snippet = snippets.getOrNull(i)?.text()?.trim().orEmpty()
            val exactInSnippet = containsExactName("$title $snippet", fullName)
            hits.add(
                NameMatchResult(
                    url = canonical,
                    domain = domain,
                    title = title,
                    snippet = snippet,
                    matchedScopes = listOf(scope),
                    exactNameInPage = false,
                    exactNameInSnippet = exactInSnippet,
                    evidenceSnippet = snippet,
                    crawlDepthLevel = 0
                )
            )
            if (hits.size >= maxResults) break
        }
        return hits.distinctBy { it.url }
    }

    private data class CrawlNode(
        val url: String,
        val depth: Int,
        val scopes: List<NameSearchScope>,
        val seedTitle: String,
        val seedSnippet: String,
        val linkedFrom: String?
    )

    suspend fun crawlNameAcrossWeb(
        fetcher: HttpFetcher,
        fullName: String,
        locationHint: String,
        scopes: Set<NameSearchScope>,
        extraSeedUrls: List<String>,
        maxDepth: Int,
        maxPages: Int,
        respectRobots: Boolean,
        onProgress: (pagesCrawled: Int, linksDiscovered: Int, message: String, currentResults: List<NameMatchResult>) -> Unit,
        onResourceVerified: suspend (ResourceItem) -> Unit
    ): List<NameMatchResult> {
        val cleanName = fullName.trim()
        val safeDepth = maxDepth.coerceIn(0, 4)
        val safeMaxPages = maxPages.coerceIn(5, 50)
        val activeScopes = scopes.ifEmpty { setOf(NameSearchScope.GENERAL_WEB) }

        onProgress(0, 0, "Searching the web for \"$cleanName\"...", emptyList())

        val seedHits = searchWebForName(
            fetcher = fetcher,
            fullName = cleanName,
            locationHint = locationHint,
            scopes = activeScopes,
            maxResultsPerScope = 7
        )

        val visited = mutableSetOf<String>()
        val queue = ArrayDeque<CrawlNode>()
        val resultsByUrl = linkedMapOf<String, NameMatchResult>()

        seedHits.forEach { hit ->
            resultsByUrl[hit.url] = hit
            if (visited.add(hit.url)) {
                queue.add(
                    CrawlNode(
                        url = hit.url,
                        depth = 0,
                        scopes = hit.matchedScopes,
                        seedTitle = hit.title,
                        seedSnippet = hit.snippet,
                        linkedFrom = null
                    )
                )
            }
        }

        extraSeedUrls.mapNotNull { UrlCanonicalizer.canonicalize(it) }.distinct().forEach { extraUrl ->
            if (visited.add(extraUrl)) {
                val domain = UrlCanonicalizer.extractDomain(extraUrl)
                queue.add(
                    CrawlNode(
                        url = extraUrl,
                        depth = 0,
                        scopes = activeScopes.toList(),
                        seedTitle = domain,
                        seedSnippet = "User-selected portal for name lookup.",
                        linkedFrom = null
                    )
                )
            }
        }

        var pagesCrawled = 0
        var linksDiscovered = queue.size

        if (queue.isEmpty()) {
            onProgress(0, 0, "No public web results returned for \"$cleanName\". Try removing location or broadening scopes.", emptyList())
            return emptyList()
        }

        onProgress(
            0,
            linksDiscovered,
            "Found ${queue.size} seed page(s) — crawling up to depth $safeDepth...",
            sortResults(resultsByUrl.values)
        )

        while (queue.isNotEmpty() && pagesCrawled < safeMaxPages) {
            currentCoroutineContext().ensureActive()
            val node = queue.removeFirst()
            val domain = UrlCanonicalizer.extractDomain(node.url).lowercase(Locale.ROOT)
            if (skipCrawlDomains.any { domain == it || domain.endsWith(".$it") }) {
                continue
            }

            onProgress(
                pagesCrawled,
                linksDiscovered,
                "Scraping $domain (depth ${node.depth}/$safeDepth)...",
                sortResults(resultsByUrl.values)
            )

            val res = fetcher.fetch(node.url, respectRobots = respectRobots, maxRetries = 1)
            pagesCrawled++

            if (res.statusCode !in 200..299 || res.body.isBlank()) {
                val existing = resultsByUrl[node.url]
                if (existing != null) {
                    resultsByUrl[node.url] = existing.copy(crawledStatusCode = res.statusCode)
                }
                continue
            }

            val parsed = HtmlExtractor.parse(res.body, res.finalUrl, res.contentType)
            val bodyText = parsed.bodyText
            val nameInPage = containsExactName("${parsed.title} $bodyText", cleanName)
            val excerpt = extractNameExcerpt(bodyText, cleanName)
                ?: node.seedSnippet.ifBlank { parsed.description.take(180) }

            val defaultCategory = node.scopes.firstOrNull()?.defaultCategory ?: ResourceCategory.OPPORTUNITIES
            val candidate = ContentExtractor.extractFromPage(parsed, defaultCategory)
            val verified = VerificationPipeline.verify(candidate, connectorTrustScore = 66)

            val isSeed = node.depth == 0
            if (nameInPage || isSeed) {
                val existing = resultsByUrl[node.url]
                val updated = NameMatchResult(
                    url = node.url,
                    domain = domain,
                    title = parsed.title.ifBlank { existing?.title ?: node.seedTitle.ifBlank { domain } },
                    snippet = node.seedSnippet.ifBlank { parsed.description.take(200) },
                    matchedScopes = (existing?.matchedScopes.orEmpty() + node.scopes).distinct(),
                    exactNameInPage = nameInPage,
                    exactNameInSnippet = existing?.exactNameInSnippet ?: containsExactName(node.seedSnippet, cleanName),
                    crawledStatusCode = res.statusCode,
                    crawledLinksFound = parsed.outboundLinks.size,
                    crawlDepthLevel = node.depth,
                    linkedFromUrl = node.linkedFrom,
                    evidenceSnippet = excerpt,
                    tier = verified.tier,
                    resourceCandidate = if (verified.qualifiesForPrimary) verified else null
                )
                resultsByUrl[node.url] = updated
                if (verified.qualifiesForPrimary) {
                    onResourceVerified(verified)
                }
            }

            if (node.depth < safeDepth) {
                val nextLinks = parsed.outboundLinks
                    .mapNotNull { UrlCanonicalizer.canonicalize(it) }
                    .filter { link ->
                        val linkDomain = UrlCanonicalizer.extractDomain(link).lowercase(Locale.ROOT)
                        !skipCrawlDomains.any { linkDomain == it || linkDomain.endsWith(".$it") } &&
                            !link.endsWith(".jpg", true) &&
                            !link.endsWith(".png", true) &&
                            !link.endsWith(".css", true) &&
                            !link.endsWith(".js", true) &&
                            !link.endsWith(".svg", true)
                    }
                    .distinct()
                    .take(if (node.depth == 0) 5 else 3)

                for (nextUrl in nextLinks) {
                    if (visited.size >= safeMaxPages * 2) break
                    if (visited.add(nextUrl)) {
                        linksDiscovered++
                        queue.add(
                            CrawlNode(
                                url = nextUrl,
                                depth = node.depth + 1,
                                scopes = node.scopes,
                                seedTitle = "",
                                seedSnippet = "",
                                linkedFrom = node.url
                            )
                        )
                    }
                }
            }
        }

        val finalResults = sortResults(resultsByUrl.values)
        val exactCount = finalResults.count { it.exactNameInPage || it.exactNameInSnippet }
        onProgress(
            pagesCrawled,
            linksDiscovered,
            "Done: crawled $pagesCrawled page(s), found ${finalResults.size} result(s) ($exactCount exact name match${if (exactCount == 1) "" else "es"}).",
            finalResults
        )
        return finalResults
    }

    private fun sortResults(items: Collection<NameMatchResult>): List<NameMatchResult> =
        items.sortedWith(
            compareByDescending<NameMatchResult> { it.exactNameInPage }
                .thenByDescending { it.exactNameInSnippet }
                .thenByDescending { it.tier?.qualifiesPrimary == true }
                .thenBy { it.crawlDepthLevel }
        )

    private fun unwrapDuckDuckGoRedirect(href: String): String {
        val marker = "uddg="
        val idx = href.indexOf(marker)
        if (idx >= 0) {
            val encoded = href.substring(idx + marker.length).substringBefore('&')
            return try {
                URLDecoder.decode(encoded, "UTF-8")
            } catch (_: Exception) {
                href
            }
        }
        return if (href.startsWith("//")) "https:$href" else href
    }
}
