package com.example.freequest.crawler

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class FetchResult(
    val url: String,
    val finalUrl: String,
    val statusCode: Int,
    val contentType: String,
    val body: String,
    val blockedByRobots: Boolean = false,
    val rateLimited: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Memory-safe, robots.txt-compliant async HTTP fetcher with redirects,
 * per-domain rate limiting, response capping, and retry/backoff support.
 */
class HttpFetcher(
    val rateLimiter: RateLimiter = RateLimiter(defaultDelayMs = 900L),
    private val maxBytes: Int = 1_500_000,
    private val userAgent: String = "FreeQuestBot/1.0 (+https://freequest.local/crawler-policy)"
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val robotsCache = ConcurrentHashMap<String, RobotsRuleSet>()

    suspend fun fetch(
        rawUrl: String,
        respectRobots: Boolean = true,
        maxRetries: Int = 2
    ): FetchResult = withContext(Dispatchers.IO) {
        val canonical = UrlCanonicalizer.canonicalize(rawUrl)
            ?: return@withContext FetchResult(
                url = rawUrl,
                finalUrl = rawUrl,
                statusCode = -1,
                contentType = "",
                body = "",
                errorMessage = "Invalid URL scheme or syntax"
            )
        val domain = UrlCanonicalizer.extractDomain(canonical)

        if (respectRobots) {
            val rules = getRobotsRules(canonical, domain)
            if (!rules.isAllowed(canonical)) {
                return@withContext FetchResult(
                    url = canonical,
                    finalUrl = canonical,
                    statusCode = 451,
                    contentType = "",
                    body = "",
                    blockedByRobots = true,
                    errorMessage = "Disallowed by robots.txt for $domain"
                )
            }
            rateLimiter.setDomainDelay(domain, rules.crawlDelayMs)
        }

        var attempt = 0
        var lastError: String? = null
        var sawRateLimit = false

        while (attempt <= maxRetries) {
            rateLimiter.awaitSlot(domain)
            try {
                val request = Request.Builder()
                    .url(canonical)
                    .header("User-Agent", userAgent)
                    .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/html, text/xml;q=0.9, */*;q=0.5")
                    .build()

                client.newCall(request).execute().use { response ->
                    val code = response.code
                    val finalUrl = response.request.url.toString()
                    val contentType = response.header("Content-Type").orEmpty()

                    if (code == 429 || code == 503) {
                        sawRateLimit = true
                        rateLimiter.recordRateLimit(domain)
                        lastError = "HTTP $code (rate limited / unavailable)"
                        attempt++
                        return@use
                    }

                    val bodyStream = response.body?.byteStream()
                    val text = if (bodyStream != null) {
                        readCappedUtf8(bodyStream, maxBytes)
                    } else {
                        ""
                    }

                    if (response.isSuccessful) {
                        rateLimiter.recordSuccess(domain)
                    }

                    return@withContext FetchResult(
                        url = canonical,
                        finalUrl = finalUrl,
                        statusCode = code,
                        contentType = contentType,
                        body = text,
                        rateLimited = sawRateLimit,
                        errorMessage = if (response.isSuccessful) null else "HTTP $code"
                    )
                }
            } catch (e: IOException) {
                lastError = e.localizedMessage ?: "Network I/O error"
                rateLimiter.recordRateLimit(domain)
                attempt++
            } catch (e: Exception) {
                return@withContext FetchResult(
                    url = canonical,
                    finalUrl = canonical,
                    statusCode = -1,
                    contentType = "",
                    body = "",
                    errorMessage = e.localizedMessage ?: "Unexpected fetch error"
                )
            }
        }

        FetchResult(
            url = canonical,
            finalUrl = canonical,
            statusCode = if (sawRateLimit) 429 else -1,
            contentType = "",
            body = "",
            rateLimited = sawRateLimit,
            errorMessage = lastError ?: "Failed after retries"
        )
    }

    private fun getRobotsRules(targetUrl: String, domain: String): RobotsRuleSet {
        robotsCache[domain]?.let { return it }
        val scheme = if (targetUrl.startsWith("http://")) "http" else "https"
        val robotsUrl = "$scheme://$domain/robots.txt"
        val rules = try {
            val request = Request.Builder()
                .url(robotsUrl)
                .header("User-Agent", userAgent)
                .build()
            client.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) {
                    val content = resp.body?.byteStream()?.let { readCappedUtf8(it, 128_000) }.orEmpty()
                    RobotsTxtParser.parse(content)
                } else {
                    RobotsRuleSet()
                }
            }
        } catch (_: Exception) {
            RobotsRuleSet()
        }
        robotsCache[domain] = rules
        return rules
    }

    private fun readCappedUtf8(stream: java.io.InputStream, limit: Int): String {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (total < limit) {
            val read = stream.read(buffer, 0, minOf(buffer.size, limit - total))
            if (read == -1) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toString("UTF-8")
    }
}
