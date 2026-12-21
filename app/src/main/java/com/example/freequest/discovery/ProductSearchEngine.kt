package com.example.freequest.discovery

import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.crawler.HttpFetcher
import com.example.freequest.crawler.UrlCanonicalizer
import org.jsoup.Jsoup
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

data class WebSearchHit(
    val title: String,
    val snippet: String,
    val url: String
)

/**
 * Live keyword-targeted public discovery using DuckDuckGo Lite HTML.
 * Requires zero API key, honors rate limiting, strips tracker redirects,
 * and filters out developer-news / app-store / paywall / subscription clutter.
 */
object ProductSearchEngine {

    private val blockedNoiseDomains = setOf(
        "f-droid.org", "github.com", "gitlab.com", "npmjs.com", "pypi.org",
        "stackoverflow.com", "medium.com", "youtube.com", "youtu.be",
        "facebook.com", "instagram.com", "tiktok.com", "pinterest.com",
        "amazon.com", "ebay.com", "walmart.com", "target.com"
    )

    suspend fun searchWeb(
        fetcher: HttpFetcher,
        productQuery: String,
        category: ResourceCategory? = null,
        maxResults: Int = 12
    ): List<WebSearchHit> {
        val clean = productQuery.trim()
        if (clean.isEmpty()) return emptyList()

        val queryBuilder = buildString {
            append(clean)
            when (category) {
                ResourceCategory.CASH_GRANTS -> append(" free grant no repayment")
                ResourceCategory.UNCLAIMED_MONEY -> append(" unclaimed money official state treasury")
                ResourceCategory.SETTLEMENTS -> append(" class action settlement no proof of purchase")
                ResourceCategory.UTILITY_RENT -> append(" emergency assistance relief free program")
                ResourceCategory.FREE_GAMES_REWARDS -> append(" \"free to play\" OR \"free to keep\" game \"no credit card\" -casino -gambling -betting -deposit")
                ResourceCategory.CASINO_BONUS_NO_CC -> append(" \"no deposit\" OR \"bonus cash\" OR \"EPC\" OR \"redeem points\" \"no credit card\" -\"deposit required\" -\"credit card required\"")
                else -> append(" free giveaway OR sample \"no purchase\"")
            }
            append(" -trial -subscription -rebate -coupon -\"free shipping over\"")
        }

        val encoded = URLEncoder.encode(queryBuilder, "UTF-8")
        val searchUrl = "https://lite.duckduckgo.com/lite/?q=$encoded"
        val res = fetcher.fetch(searchUrl, respectRobots = false, maxRetries = 1)
        if (res.statusCode !in 200..299 || res.body.isBlank()) {
            return emptyList()
        }

        val doc = Jsoup.parse(res.body, searchUrl)
        val links = doc.select("a.result-link")
        val snippets = doc.select("td.result-snippet")
        val hits = mutableListOf<WebSearchHit>()

        for (i in links.indices) {
            val anchor = links[i]
            val title = anchor.text().trim()
            val rawHref = anchor.attr("href").trim()
            val unwrapped = unwrapDuckDuckGoRedirect(rawHref)
            val canonical = UrlCanonicalizer.canonicalize(unwrapped) ?: continue
            val domain = UrlCanonicalizer.extractDomain(canonical).lowercase(Locale.ROOT)
            val allowTechDomain = category == ResourceCategory.DIGITAL_PRODUCTS
            if (!allowTechDomain && blockedNoiseDomains.any { domain == it || domain.endsWith(".$it") }) {
                continue
            }
            val snippet = snippets.getOrNull(i)?.text()?.trim().orEmpty()
            if (title.isNotBlank()) {
                hits.add(WebSearchHit(title = title, snippet = snippet, url = canonical))
            }
            if (hits.size >= maxResults) break
        }
        return hits.distinctBy { it.url }
    }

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
