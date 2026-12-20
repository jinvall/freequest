package com.example.freequest.testing

import com.example.freequest.core.model.AvailabilityStatus
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.SearchFilters
import com.example.freequest.core.model.TestSuiteResult
import com.example.freequest.crawler.RobotsTxtParser
import com.example.freequest.crawler.UrlCanonicalizer
import com.example.freequest.deduplication.DeduplicationEngine
import com.example.freequest.extraction.ContentExtractor
import com.example.freequest.monitoring.AvailabilityMonitor
import com.example.freequest.scraper.HtmlExtractor
import com.example.freequest.search.SearchEngine
import com.example.freequest.verification.VerificationPipeline

/**
 * Clearly isolated deterministic test corpus used by BOTH automated JVM tests
 * and the in-app Diagnostics verification suite runner.
 * These fixtures are NEVER inserted into the user's production resource database.
 */
object VerificationTestSuite {

    fun runAll(): List<TestSuiteResult> = listOf(
        testTrulyFreeOpenSource(),
        testNonfinancialEligibilityGrant(),
        testFreeTrialRejection(),
        testSubscriptionRejection(),
        testCouponOfferRejection(),
        testRebateOfferRejection(),
        testShippingFeeClassification(),
        testPurchaseRequiredRejection(),
        testLoanNeverFreeMoney(),
        testUnknownConditionConservative(),
        testAmbiguousOfferNotGreen(),
        testUrlCanonicalization(),
        testRobotsTxtCompliance(),
        testHtmlAndJsonLdExtraction(),
        testDeduplicationCanonicalAndFuzzy(),
        testExpirationAndNewFeeDowngrade(),
        testBooleanSearchEngine()
    )

    private fun testTrulyFreeOpenSource(): TestSuiteResult {
        val html = """
            <html><head><title>Open Vector Toolkit</title>
            <script type="application/ld+json">{"@type":"SoftwareApplication","price":"0"}</script>
            </head><body><p>100% free open-source software released under MIT license. Available now for instant digital download. No purchase necessary, no subscription, no credit card required, no hidden fees.</p></body></html>
        """.trimIndent()
        val page = HtmlExtractor.parse(html, "https://example.org/open-toolkit")
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(page))
        val ok = item.tier == EligibilityTier.UNCONDITIONALLY_FREE && item.qualifiesForPrimary
        return TestSuiteResult("Truly free open-source (Tier A)", "Classifier", ok, "Got Tier ${item.tier.code} (${item.tier.label})")
    }

    private fun testNonfinancialEligibilityGrant(): TestSuiteResult {
        val html = "<html><head><title>City Emergency Utility Grant</title></head><body><p>100% free grant with no repayment required, no fees, available now. Residency requirement and income eligible residents must apply for application approval.</p></body></html>"
        val item = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://city.gov/utility-grant"), ResourceCategory.MONEY_AND_FINANCE)
        )
        val ok = item.tier == EligibilityTier.NONFINANCIAL_ELIGIBILITY && item.qualifiesForPrimary
        return TestSuiteResult("Nonfinancial eligibility grant (Tier B)", "Classifier", ok, "Got Tier ${item.tier.code} (${item.tier.label})")
    }

    private fun testFreeTrialRejection(): TestSuiteResult {
        val html = "<html><head><title>Free Cloud Editor</title></head><body><p>Start your 14-day free trial today, then $19.99 per month auto-renew subscription.</p></body></html>"
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://saas.example/trial")))
        val ok = item.tier == EligibilityTier.FINANCIALLY_CONDITIONAL && !item.qualifiesForPrimary
        return TestSuiteResult("Free trial rejected from primary", "Classifier", ok, "Got Tier ${item.tier.code} (qualifies=${item.qualifiesForPrimary})")
    }

    private fun testSubscriptionRejection(): TestSuiteResult {
        val html = "<html><head><title>Free Streaming Pack</title></head><body><p>Free bonus pack with active monthly plan subscription required.</p></body></html>"
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://stream.example/pack")))
        val ok = item.tier == EligibilityTier.FINANCIALLY_CONDITIONAL && !item.qualifiesForPrimary
        return TestSuiteResult("Subscription offer rejected", "Classifier", ok, "Got Tier ${item.tier.code}")
    }

    private fun testCouponOfferRejection(): TestSuiteResult {
        val html = "<html><head><title>Free Coffee Voucher</title></head><body><p>Free item when you apply promo code required at checkout using coupon code SAVEFREE.</p></body></html>"
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://deals.example/coupon")))
        val ok = item.tier == EligibilityTier.FINANCIALLY_CONDITIONAL && !item.qualifiesForPrimary
        return TestSuiteResult("Coupon-dependent offer rejected", "Classifier", ok, "Got Tier ${item.tier.code}")
    }

    private fun testRebateOfferRejection(): TestSuiteResult {
        val html = "<html><head><title>Free Router After Rebate</title></head><body><p>Free router after mail-in rebate and reimbursement after purchase.</p></body></html>"
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://store.example/rebate")))
        val ok = item.tier == EligibilityTier.FINANCIALLY_CONDITIONAL && !item.qualifiesForPrimary
        return TestSuiteResult("Rebate offer rejected", "Classifier", ok, "Got Tier ${item.tier.code}")
    }

    private fun testShippingFeeClassification(): TestSuiteResult {
        val html = "<html><head><title>Free Printed Almanac</title></head><body><p>Free almanac, $0 item price, just pay shipping and handling fee of $7.95. No purchase necessary, no subscription.</p></body></html>"
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://press.example/almanac")))
        val ok = item.tier == EligibilityTier.LOGISTICAL_COST && !item.qualifiesForPrimary
        return TestSuiteResult("Shipping-fee disclosed separately (Tier C)", "Classifier", ok, "Got Tier ${item.tier.code} (primary=${item.qualifiesForPrimary})")
    }

    private fun testPurchaseRequiredRejection(): TestSuiteResult {
        val html = "<html><head><title>Free Tote Bag</title></head><body><p>Free tote bag with any purchase over $40. Minimum spend applies.</p></body></html>"
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://shop.example/tote")))
        val ok = item.tier == EligibilityTier.FINANCIALLY_CONDITIONAL && !item.qualifiesForPrimary
        return TestSuiteResult("Purchase-required offer rejected", "Classifier", ok, "Got Tier ${item.tier.code}")
    }

    private fun testLoanNeverFreeMoney(): TestSuiteResult {
        val html = "<html><head><title>Fast Cash Assistance</title></head><body><p>Instant cash loan with repayment required and 24% APR.</p></body></html>"
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://lender.example/cash"), ResourceCategory.MONEY_AND_FINANCE))
        val ok = item.tier == EligibilityTier.REJECTED && !item.qualifiesForPrimary
        return TestSuiteResult("Loan rejected as non-free (Tier F)", "Classifier", ok, "Got Tier ${item.tier.code}")
    }

    private fun testUnknownConditionConservative(): TestSuiteResult {
        val html = "<html><head><title>FREE Mystery Bundle</title></head><body><p>Check out our amazing giveaway page today!</p></body></html>"
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://mystery.example/bundle")))
        val ok = item.tier == EligibilityTier.UNVERIFIED && !item.qualifiesForPrimary
        return TestSuiteResult("UNKNOWN conditions stay Unverified (Tier E)", "Classifier", ok, "Got Tier ${item.tier.code}")
    }

    private fun testAmbiguousOfferNotGreen(): TestSuiteResult {
        val html = "<html><head><title>Free Membership Perks</title></head><body><p>Sign up to see exclusive member perks.</p></body></html>"
        val item = VerificationPipeline.verify(ContentExtractor.extractFromPage(HtmlExtractor.parse(html, "https://club.example/perks")))
        val ok = !item.qualifiesForPrimary && item.tier == EligibilityTier.UNVERIFIED
        return TestSuiteResult("Ambiguous headline never marked verified", "Classifier", ok, "Got Tier ${item.tier.code}")
    }

    private fun testUrlCanonicalization(): TestSuiteResult {
        val a = UrlCanonicalizer.canonicalize("https://www.Example.org/resource/?utm_source=x&id=42#top")
        val b = UrlCanonicalizer.canonicalize("https://example.org/resource?id=42&fbclid=abc")
        val ok = a != null && a == b && a == "https://example.org/resource?id=42"
        return TestSuiteResult("URL canonicalization & tracking strip", "Crawler", ok, "Result: $a")
    }

    private fun testRobotsTxtCompliance(): TestSuiteResult {
        val robots = """
            User-agent: *
            Disallow: /private/
            Allow: /private/public-docs/
            Crawl-delay: 2
        """.trimIndent()
        val rules = RobotsTxtParser.parse(robots)
        val ok = !rules.isAllowed("https://example.org/private/secret") &&
            rules.isAllowed("https://example.org/private/public-docs/guide") &&
            rules.crawlDelayMs == 2000L
        return TestSuiteResult("Robots.txt Allow/Disallow/Crawl-delay", "Crawler", ok, "delay=${rules.crawlDelayMs}ms")
    }

    private fun testHtmlAndJsonLdExtraction(): TestSuiteResult {
        val html = """
            <html><head>
              <meta property="og:title" content="Public Domain Atlas" />
              <link rel="canonical" href="https://archive.example/atlas" />
              <script type="application/ld+json">{"@type":"Book","price":"0"}</script>
            </head><body><a href="/terms">Terms of Use</a><p>Free forever public domain ebook.</p></body></html>
        """.trimIndent()
        val parsed = HtmlExtractor.parse(html, "https://archive.example/atlas?utm_source=test")
        val ok = parsed.title == "Public Domain Atlas" &&
            parsed.jsonLdBlocks.size == 1 &&
            parsed.termsUrl?.contains("terms") == true
        return TestSuiteResult("HTML / OG / JSON-LD / Terms extraction", "Scraper", ok, "title='${parsed.title}', ld=${parsed.jsonLdBlocks.size}")
    }

    private fun testDeduplicationCanonicalAndFuzzy(): TestSuiteResult {
        val a = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(HtmlExtractor.parse("<html><head><title>Open Source Linux Reference Guide</title></head><body><p>100% free open-source guide available now.</p></body></html>", "https://a.org/guide?utm_source=one"))
        )
        val b = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(HtmlExtractor.parse("<html><head><title>Open Source Linux Reference Guide</title></head><body><p>100% free open-source guide available now.</p></body></html>", "https://b.org/mirror-guide"))
        )
        val outcome = DeduplicationEngine.checkDuplicate(b, listOf(a))
        val ok = outcome.isDuplicate
        return TestSuiteResult("Deduplication fingerprint & title match", "Dedup", ok, "reason=${outcome.reason}")
    }

    private fun testExpirationAndNewFeeDowngrade(): TestSuiteResult {
        val initial = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(HtmlExtractor.parse("<html><head><title>Free Coding Course</title></head><body><p>100% free forever open-source course available now.</p></body></html>", "https://edu.org/course"))
        )
        val (downgraded, change) = AvailabilityMonitor.evaluateRecheck(
            existing = initial,
            httpStatus = 200,
            newBodyText = "Subscription required now $15 per month.",
            newFingerprint = "new_hash"
        )
        val ok = downgraded.availability == AvailabilityStatus.CHANGED_TERMS &&
            !downgraded.qualifiesForPrimary && change != null
        return TestSuiteResult("Changed-terms & new fee downgrade", "Monitor", ok, "newTier=${downgraded.tier.code}")
    }

    private fun testBooleanSearchEngine(): TestSuiteResult {
        val a = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(HtmlExtractor.parse("<html><head><title>Libre CAD Software</title></head><body><p>100% free open source CAD design tool available now.</p></body></html>", "https://cad.org"))
        )
        val b = VerificationPipeline.verify(
            ContentExtractor.extractFromPage(HtmlExtractor.parse("<html><head><title>Trial CAD Software</title></head><body><p>Free trial 30-day CAD tool then paid.</p></body></html>", "https://trialcad.org"))
        )
        val results = SearchEngine.search(listOf(a, b), "\"open source\" AND software NOT trial", SearchFilters())
        val ok = results.size == 1 && results.first().title == "Libre CAD Software"
        return TestSuiteResult("Boolean AND/NOT + exact phrase search", "Search", ok, "matched=${results.size}")
    }
}
