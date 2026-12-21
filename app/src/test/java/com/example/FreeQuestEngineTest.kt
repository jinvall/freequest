package com.example

import com.example.freequest.connector.DefaultConnectors
import com.example.freequest.core.model.AvailabilityStatus
import com.example.freequest.core.model.CategoryGroup
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.SearchFilters
import com.example.freequest.crawler.RateLimiter
import com.example.freequest.crawler.RobotsTxtParser
import com.example.freequest.crawler.UrlCanonicalizer
import com.example.freequest.deduplication.DeduplicationEngine
import com.example.freequest.discovery.NameSearchEngine
import com.example.freequest.discovery.NameSearchScope
import com.example.freequest.extraction.ContentExtractor
import com.example.freequest.monitoring.AvailabilityMonitor
import com.example.freequest.scraper.HtmlExtractor
import com.example.freequest.search.SearchEngine
import com.example.freequest.testing.VerificationTestSuite
import com.example.freequest.ui.components.parseCustomUrls
import com.example.freequest.verification.VerificationPipeline
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeQuestEngineTest {

    @Test
    fun deterministic_verification_corpus_passes_all_cases() {
        val results = VerificationTestSuite.runAll()
        val failed = results.filter { !it.passed }
        assertTrue(
            "Failed verification suite cases: ${failed.joinToString { "${it.testName} -> ${it.detail}" }}",
            failed.isEmpty()
        )
        assertTrue(results.size >= 17)
    }

    @Test
    fun rate_limiter_applies_backoff_on_rate_limit() = runTest {
        var fakeTime = 1_000L
        var totalSlept = 0L
        val limiter = RateLimiter(
            defaultDelayMs = 500L,
            clockMs = { fakeTime },
            sleeper = { ms ->
                totalSlept += ms
                fakeTime += ms
            }
        )
        limiter.awaitSlot("example.org")
        limiter.recordRateLimit("example.org")
        val waited = limiter.awaitSlot("example.org")
        assertTrue("Expected backoff wait > 500ms, got $waited", waited >= 1_000L)
        assertTrue(totalSlept >= 1_000L)
    }

    @Test
    fun rss_and_sitemap_parsing_extracts_entries_and_urls() {
        val rss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel><title>Open Archive Feed</title>
            <item><title>Public Domain Handbook</title><link>https://archive.example/handbook</link>
            <description>100% free public domain ebook download.</description></item></channel></rss>
        """.trimIndent()
        val parsedRss = HtmlExtractor.parse(rss, "https://archive.example/feed.xml", "application/rss+xml")
        assertTrue(parsedRss.isFeed)
        assertEquals(1, parsedRss.feedEntries.size)

        val sitemap = """
            <?xml version="1.0" encoding="UTF-8"?>
            <urlset><url><loc>https://civic.gov/grants</loc></url><url><loc>https://civic.gov/food</loc></url></urlset>
        """.trimIndent()
        val parsedMap = HtmlExtractor.parse(sitemap, "https://civic.gov/sitemap.xml", "application/xml")
        assertTrue(parsedMap.isSitemap)
        assertEquals(2, parsedMap.sitemapUrls.size)
    }

    @Test
    fun robots_txt_wildcard_and_agent_specificity() {
        val robots = """
            User-agent: *
            Disallow: /admin/
            User-agent: FreeQuestBot
            Disallow: /no-crawl/
            Allow: /no-crawl/open/
        """.trimIndent()
        val rules = RobotsTxtParser.parse(robots, "FreeQuestBot")
        assertFalse(rules.isAllowed("https://site.org/no-crawl/secret"))
        assertTrue(rules.isAllowed("https://site.org/no-crawl/open/page"))
        assertTrue(rules.isAllowed("https://site.org/admin/info"))
    }

    @Test
    fun availability_monitor_detects_404_and_expiration() {
        val item = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(
                HtmlExtractor.parse(
                    "<html><head><title>Free Community Workshop</title></head><body><p>100% free event available now, no purchase necessary.</p></body></html>",
                    "https://civic.org/workshop"
                ),
                ResourceCategory.EXPERIENCES
            )
        )
        val (removed, change404) = AvailabilityMonitor.evaluateRecheck(item, 404, "", "h")
        assertEquals(AvailabilityStatus.REMOVED, removed.availability)
        assertEquals(EligibilityTier.REJECTED, removed.tier)
        assertTrue(change404 != null)

        val (expired, changeExp) = AvailabilityMonitor.evaluateRecheck(item, 200, "Sorry, this offer ended.", "h2")
        assertEquals(AvailabilityStatus.EXPIRED, expired.availability)
        assertFalse(expired.qualifiesForPrimary)
        assertTrue(changeExp != null)
    }

    @Test
    fun search_engine_handles_or_and_exclusions() {
        val ebook = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(
                HtmlExtractor.parse("<html><head><title>Open Physics Textbook</title></head><body><p>100% free public domain ebook.</p></body></html>", "https://edu.org/physics")
            )
        )
        val grant = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(
                HtmlExtractor.parse("<html><head><title>Housing Relief Grant</title></head><body><p>100% free grant no repayment required.</p></body></html>", "https://city.gov/housing")
            )
        )
        val orResults = SearchEngine.search(listOf(ebook, grant), "ebook OR grant", SearchFilters())
        assertEquals(2, orResults.size)

        val filtered = SearchEngine.search(listOf(ebook, grant), "grant -housing", SearchFilters())
        assertTrue(filtered.isEmpty())
    }

    @Test
    fun deduplication_preserves_alternate_sources() {
        val a = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(
                HtmlExtractor.parse("<html><head><title>Free Linux Security Field Guide</title></head><body><p>100% free open source guide.</p></body></html>", "https://source-a.org/guide")
            )
        )
        val b = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(
                HtmlExtractor.parse("<html><head><title>Free Linux Security Field Guide</title></head><body><p>100% free open source guide.</p></body></html>", "https://mirror-b.org/guide")
            )
        )
        val outcome = DeduplicationEngine.checkDuplicate(b, listOf(a))
        assertTrue(outcome.isDuplicate)
        val merged = DeduplicationEngine.mergeDuplicate(a, b)
        assertTrue(merged.alternateSources.contains("https://mirror-b.org/guide"))
    }

    @Test
    fun expanded_categories_classify_products_and_cash_accurately() {
        val cases = listOf(
            "State Unclaimed Property Cash Search" to ResourceCategory.UNCLAIMED_MONEY,
            "Open Class Action Settlement Payout No Proof Required" to ResourceCategory.SETTLEMENTS,
            "LIHEAP Utility Bill and Rent Relief Assistance" to ResourceCategory.UTILITY_RENT,
            "Community Food Pantry Free Groceries Distribution" to ResourceCategory.FREE_FOOD,
            "Free Baby Diapers Formula and Stroller Giveaway" to ResourceCategory.BABY_KIDS,
            "Refurbished Free Laptop Computer for Families" to ResourceCategory.ELECTRONICS,
            "Curb Alert Free Wooden Sofa Couch Furniture" to ResourceCategory.HOUSEHOLD_FURNITURE,
            "Free to Keep Indie Game Giveaway No Credit Card" to ResourceCategory.FREE_GAMES_REWARDS
        )
        cases.forEach { (title, expected) ->
            val extracted = ContentExtractor.extractFromPage(
                HtmlExtractor.parse(
                    "<html><head><title>$title</title></head><body><p>100% free $title with no purchase necessary.</p></body></html>",
                    "https://example.org/${expected.name.lowercase()}"
                )
            )
            assertEquals("Expected $expected for '$title'", expected, extracted.category)
        }
        val casinoExtracted = ContentExtractor.extractFromPage(
            HtmlExtractor.parse(
                "<html><head><title>Free Casino Slots Bonus</title></head><body><p>Play online casino slots free with no deposit bonus.</p></body></html>",
                "https://example.org/slots"
            )
        )
        assertEquals(ResourceCategory.CASINO_BONUS_NO_CC, casinoExtracted.category)
        assertFalse(casinoExtracted.category == ResourceCategory.FREE_GAMES_REWARDS)
        assertTrue(ResourceCategory.entries.size >= 20)
        assertTrue(ResourceCategory.entries.any { it.group == CategoryGroup.CASH_AND_AID })
        assertTrue(ResourceCategory.entries.any { it.group == CategoryGroup.FREE_PRODUCTS })
    }

    @Test
    fun parse_custom_urls_splits_and_deduplicates() {
        val raw = """
            https://www.freecycle.org/
            https://www.usa.gov/unclaimed-money, https://www.freecycle.org/
            missingmoney.com; not_a_url
        """.trimIndent()
        val parsed = parseCustomUrls(raw)
        assertEquals(3, parsed.size)
        assertEquals("https://www.freecycle.org/", parsed[0])
        assertEquals("https://www.usa.gov/unclaimed-money", parsed[1])
        assertEquals("missingmoney.com", parsed[2])
    }

    @Test
    fun default_connectors_and_presets_focus_on_products_and_cash() {
        val enabledIds = DefaultConnectors.initial.filter { it.enabled }.map { it.id }.toSet()
        val obsoleteIds = setOf(
            "conn_fdroid_apps",
            "conn_mit_ocw",
            "conn_freecodecamp",
            "conn_nasa_opendata",
            "conn_standard_ebooks",
            "conn_usagov_news"
        )
        assertTrue("No dev-news connectors should be enabled", (enabledIds intersect obsoleteIds).isEmpty())
        assertTrue(DefaultConnectors.urlPresets.size >= 10)
        assertTrue(DefaultConnectors.urlPresets.all { it.url.startsWith("https://") })
    }

    @Test
    fun name_search_engine_builds_quoted_queries_and_extracts_excerpts() {
        val query = NameSearchEngine.buildQuery("Jane Doe", "Ohio", NameSearchScope.UNCLAIMED_MONEY)
        assertTrue(query.startsWith("\"Jane Doe\" Ohio"))
        assertTrue(query.contains("unclaimed"))

        val pageText = "Welcome to the state treasury report. Listing #44: Jane Doe is eligible for unclaimed payroll funds totaling \$240 with zero fees."
        assertTrue(NameSearchEngine.containsExactName(pageText, "jane  doe"))
        val excerpt = NameSearchEngine.extractNameExcerpt(pageText, "Jane Doe", radius = 25)
        assertTrue(excerpt != null && excerpt.contains("Jane Doe"))

        val ddgHtml = """
            <table>
              <tr><td><a class="result-link" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Ftreasury.example%2Flist">State Treasury List</a></td></tr>
              <tr><td class="result-snippet">Official unclaimed funds notice for Jane Doe in Ohio.</td></tr>
            </table>
        """.trimIndent()
        val parsed = NameSearchEngine.parseDuckDuckGoLite(
            html = ddgHtml,
            baseUrl = "https://lite.duckduckgo.com/lite/?q=test",
            fullName = "Jane Doe",
            scope = NameSearchScope.UNCLAIMED_MONEY
        )
        assertEquals(1, parsed.size)
        assertEquals("https://treasury.example/list", parsed[0].url)
        assertTrue(parsed[0].exactNameInSnippet)
        assertTrue(NameSearchEngine.officialNamePortals.all { it.url.startsWith("https://") })
    }
}
