package com.example

import com.example.freequest.core.model.AvailabilityStatus
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.SearchFilters
import com.example.freequest.crawler.RateLimiter
import com.example.freequest.crawler.RobotsTxtParser
import com.example.freequest.crawler.UrlCanonicalizer
import com.example.freequest.deduplication.DeduplicationEngine
import com.example.freequest.extraction.ContentExtractor
import com.example.freequest.monitoring.AvailabilityMonitor
import com.example.freequest.scraper.HtmlExtractor
import com.example.freequest.search.SearchEngine
import com.example.freequest.testing.VerificationTestSuite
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
}
