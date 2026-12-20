package com.example.freequest.scraper

import org.jsoup.Jsoup
import org.jsoup.parser.Parser

data class FeedEntry(
    val title: String,
    val description: String,
    val link: String,
    val author: String,
    val publishedText: String,
    val imageUrl: String?,
    val categories: List<String>
)

data class ParsedPage(
    val url: String,
    val title: String,
    val description: String,
    val bodyText: String,
    val authorOrProvider: String,
    val imageUrl: String?,
    val termsUrl: String?,
    val canonicalUrl: String?,
    val jsonLdBlocks: List<String>,
    val openGraph: Map<String, String>,
    val outboundLinks: List<String>,
    val feedEntries: List<FeedEntry>,
    val sitemapUrls: List<String>,
    val isFeed: Boolean = false,
    val isSitemap: Boolean = false,
    val requiresJsHint: Boolean = false
)

/**
 * Multi-format structured extractor supporting HTML5, Open Graph, JSON-LD,
 * RSS 2.0, Atom feeds, and XML sitemaps via Jsoup.
 */
object HtmlExtractor {
    fun parse(content: String, pageUrl: String, contentType: String = ""): ParsedPage {
        val trimmed = content.trimStart()
        val lowerType = contentType.lowercase()

        if (lowerType.contains("xml") || trimmed.startsWith("<?xml") ||
            trimmed.startsWith("<rss") || trimmed.startsWith("<feed") ||
            trimmed.startsWith("<urlset") || trimmed.startsWith("<sitemapindex")
        ) {
            if (trimmed.contains("<urlset") || trimmed.contains("<sitemapindex")) {
                return parseSitemap(trimmed, pageUrl)
            }
            if (trimmed.contains("<rss") || trimmed.contains("<feed") || trimmed.contains("<channel")) {
                return parseFeed(trimmed, pageUrl)
            }
        }

        val doc = Jsoup.parse(content, pageUrl)

        val openGraph = mutableMapOf<String, String>()
        doc.select("meta[property^=og:], meta[name^=twitter:]").forEach { el ->
            val key = el.attr("property").ifBlank { el.attr("name") }.lowercase()
            val value = el.attr("content").trim()
            if (key.isNotEmpty() && value.isNotEmpty()) {
                openGraph[key] = value
            }
        }

        val jsonLdBlocks = doc.select("script[type=application/ld+json]")
            .map { it.data().trim() }
            .filter { it.isNotEmpty() }

        val title = openGraph["og:title"]
            ?.takeIf { it.isNotBlank() }
            ?: doc.title().trim().ifBlank { doc.selectFirst("h1")?.text()?.trim().orEmpty() }

        val metaDesc = doc.selectFirst("meta[name=description]")?.attr("content")?.trim().orEmpty()
        val description = openGraph["og:description"]?.takeIf { it.isNotBlank() }
            ?: metaDesc.ifBlank {
                doc.selectFirst("main p, article p, p")?.text()?.trim().orEmpty().take(360)
            }

        val canonical = doc.selectFirst("link[rel=canonical]")?.absUrl("href")?.takeIf { it.isNotBlank() }
        val author = openGraph["og:site_name"]
            ?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("meta[name=author]")?.attr("content")?.trim().orEmpty()

        val imageUrl = openGraph["og:image"]?.takeIf { it.startsWith("http") }
            ?: doc.selectFirst("article img[src], main img[src], img[src]")
                ?.absUrl("src")
                ?.takeIf { it.startsWith("http") }

        val termsUrl = doc.select("a[href]")
            .firstOrNull { a ->
                val text = a.text().lowercase()
                val href = a.attr("href").lowercase()
                "terms" in text || "conditions" in text || "eligibility" in text ||
                    "terms" in href || "tos" in href || "legal" in href
            }
            ?.absUrl("href")
            ?.takeIf { it.startsWith("http") }

        val links = doc.select("a[href]")
            .mapNotNull { it.absUrl("href").takeIf { href -> href.startsWith("http") } }
            .distinct()
            .take(80)

        // Remove scripts/styles/nav boilerplate for cleaner body text evidence extraction
        doc.select("script, style, noscript, svg").remove()
        val bodyText = doc.body()?.text()?.replace(Regex("\\s+"), " ")?.trim().orEmpty()

        val requiresJsHint = bodyText.length < 120 &&
            (content.contains("__NEXT_DATA__") || content.contains("id=\"root\"") ||
                content.contains("id=\"app\"") || content.contains("enable JavaScript", ignoreCase = true))

        return ParsedPage(
            url = pageUrl,
            title = title,
            description = description,
            bodyText = bodyText,
            authorOrProvider = author,
            imageUrl = imageUrl,
            termsUrl = termsUrl,
            canonicalUrl = canonical,
            jsonLdBlocks = jsonLdBlocks,
            openGraph = openGraph,
            outboundLinks = links,
            feedEntries = emptyList(),
            sitemapUrls = emptyList(),
            requiresJsHint = requiresJsHint
        )
    }

    private fun parseFeed(xml: String, feedUrl: String): ParsedPage {
        val doc = Jsoup.parse(xml, feedUrl, Parser.xmlParser())
        val feedTitle = doc.selectFirst("channel > title, feed > title")?.text()?.trim().orEmpty()
        val feedDesc = doc.selectFirst("channel > description, feed > subtitle")?.text()?.trim().orEmpty()

        val entries = mutableListOf<FeedEntry>()
        // RSS items
        doc.select("item").forEach { item ->
            val title = item.selectFirst("title")?.text()?.trim().orEmpty()
            val rawDesc = item.selectFirst("description, content\\:encoded")?.text().orEmpty()
            val cleanDesc = Jsoup.parse(rawDesc).text().replace(Regex("\\s+"), " ").trim()
            val link = item.selectFirst("link")?.text()?.trim().orEmpty()
            val author = item.selectFirst("author, dc\\:creator")?.text()?.trim().orEmpty()
            val pub = item.selectFirst("pubDate")?.text()?.trim().orEmpty()
            val cats = item.select("category").map { it.text().trim() }.filter { it.isNotEmpty() }
            val img = item.selectFirst("media\\:thumbnail, media\\:content, enclosure[type^=image]")
                ?.attr("url")
                ?.takeIf { it.startsWith("http") }
            if (title.isNotBlank() && link.startsWith("http")) {
                entries.add(FeedEntry(title, cleanDesc, link, author, pub, img, cats))
            }
        }
        // Atom entries
        doc.select("entry").forEach { entry ->
            val title = entry.selectFirst("title")?.text()?.trim().orEmpty()
            val rawSummary = entry.selectFirst("summary, content")?.text().orEmpty()
            val cleanDesc = Jsoup.parse(rawSummary).text().replace(Regex("\\s+"), " ").trim()
            val link = entry.selectFirst("link[rel=alternate][href], link[href]")
                ?.attr("href")?.trim().orEmpty()
            val author = entry.selectFirst("author > name")?.text()?.trim().orEmpty()
            val pub = entry.selectFirst("updated, published")?.text()?.trim().orEmpty()
            val cats = entry.select("category").mapNotNull {
                it.attr("term").ifBlank { it.text() }.trim().takeIf(String::isNotEmpty)
            }
            if (title.isNotBlank() && link.startsWith("http")) {
                entries.add(FeedEntry(title, cleanDesc, link, author, pub, null, cats))
            }
        }

        return ParsedPage(
            url = feedUrl,
            title = feedTitle.ifBlank { feedUrl },
            description = feedDesc,
            bodyText = entries.joinToString(" ") { "${it.title}. ${it.description}" },
            authorOrProvider = feedTitle,
            imageUrl = null,
            termsUrl = null,
            canonicalUrl = feedUrl,
            jsonLdBlocks = emptyList(),
            openGraph = emptyMap(),
            outboundLinks = entries.map { it.link }.distinct(),
            feedEntries = entries.take(30),
            sitemapUrls = emptyList(),
            isFeed = true
        )
    }

    private fun parseSitemap(xml: String, sitemapUrl: String): ParsedPage {
        val doc = Jsoup.parse(xml, sitemapUrl, Parser.xmlParser())
        val locs = doc.select("loc")
            .map { it.text().trim() }
            .filter { it.startsWith("http://") || it.startsWith("https://") }
            .distinct()
            .take(100)
        return ParsedPage(
            url = sitemapUrl,
            title = "Sitemap ($sitemapUrl)",
            description = "${locs.size} discovered URLs",
            bodyText = "",
            authorOrProvider = "",
            imageUrl = null,
            termsUrl = null,
            canonicalUrl = sitemapUrl,
            jsonLdBlocks = emptyList(),
            openGraph = emptyMap(),
            outboundLinks = locs,
            feedEntries = emptyList(),
            sitemapUrls = locs,
            isSitemap = true
        )
    }
}
