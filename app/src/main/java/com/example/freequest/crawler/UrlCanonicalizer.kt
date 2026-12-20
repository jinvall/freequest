package com.example.freequest.crawler

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

/**
 * Normalizes and canonicalizes HTTP(S) URLs for duplicate elimination
 * and safe crawler queue management.
 */
object UrlCanonicalizer {
    private val trackingParams = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "gclid", "fbclid", "mc_cid", "mc_eid", "ref", "ref_src", "source",
        "igshid", "si", "yclid", "msclkid"
    )

    fun canonicalize(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = if (!trimmed.contains("://")) {
            "https://$trimmed"
        } else {
            trimmed
        }
        return try {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
            if (scheme != "http" && scheme != "https") return null
            val host = uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return null
            val port = when {
                uri.port == -1 -> ""
                scheme == "http" && uri.port == 80 -> ""
                scheme == "https" && uri.port == 443 -> ""
                else -> ":${uri.port}"
            }
            var path = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
            path = path.replace(Regex("/+"), "/")
            if (path.length > 1 && path.endsWith("/")) {
                path = path.dropLast(1)
            }
            val query = uri.rawQuery?.let { cleanQuery(it) }?.takeIf { it.isNotEmpty() }
            buildString {
                append(scheme)
                append("://")
                append(host)
                append(port)
                append(path)
                if (query != null) {
                    append('?')
                    append(query)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun extractDomain(rawUrl: String): String {
        return try {
            val uri = URI(rawUrl.trim())
            uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: rawUrl
        } catch (_: Exception) {
            rawUrl
        }
    }

    private fun cleanQuery(rawQuery: String): String {
        val kept = rawQuery.split("&")
            .mapNotNull { pair ->
                if (pair.isBlank()) return@mapNotNull null
                val parts = pair.split("=", limit = 2)
                val key = URLDecoder.decode(parts[0], "UTF-8").lowercase(Locale.ROOT)
                if (key in trackingParams) return@mapNotNull null
                val encodedKey = URLEncoder.encode(key, "UTF-8")
                if (parts.size == 2) {
                    val value = URLDecoder.decode(parts[1], "UTF-8")
                    encodedKey to URLEncoder.encode(value, "UTF-8")
                } else {
                    encodedKey to ""
                }
            }
            .sortedWith(compareBy({ it.first }, { it.second }))
        return kept.joinToString("&") { (k, v) -> if (v.isEmpty()) k else "$k=$v" }
    }

    fun resolveLink(baseUrl: String, relativeOrAbsolute: String): String? {
        return try {
            val resolved = URI(baseUrl).resolve(relativeOrAbsolute.trim()).toString()
            canonicalize(resolved)
        } catch (_: Exception) {
            null
        }
    }
}
