package com.example.freequest.crawler

import java.net.URI
import java.util.Locale

data class RobotsRuleSet(
    val allowPatterns: List<String> = emptyList(),
    val disallowPatterns: List<String> = emptyList(),
    val crawlDelayMs: Long = 1_200L,
    val sitemaps: List<String> = emptyList()
) {
    fun isAllowed(url: String): Boolean {
        val path = try {
            val uri = URI(url)
            val p = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
            val q = uri.rawQuery
            if (q.isNullOrEmpty()) p else "$p?$q"
        } catch (_: Exception) {
            return false
        }

        // Longest-match wins; Allow wins ties.
        val longestAllow = allowPatterns
            .filter { matches(path, it) }
            .maxByOrNull { it.length }
        val longestDisallow = disallowPatterns
            .filter { it.isNotEmpty() && matches(path, it) }
            .maxByOrNull { it.length }

        return when {
            longestDisallow == null -> true
            longestAllow == null -> false
            else -> longestAllow.length >= longestDisallow.length
        }
    }

    private fun matches(path: String, pattern: String): Boolean {
        val anchoredEnd = pattern.endsWith("$")
        val raw = if (anchoredEnd) pattern.dropLast(1) else pattern
        val regexString = buildString {
            append('^')
            for (ch in raw) {
                when (ch) {
                    '*' -> append(".*")
                    '.', '+', '?', '^', '$', '(', ')', '[', ']', '{', '}', '|', '\\' -> {
                        append('\\')
                        append(ch)
                    }
                    else -> append(ch)
                }
            }
            if (anchoredEnd) append('$')
        }
        return Regex(regexString).containsMatchIn(path)
    }
}

object RobotsTxtParser {
    fun parse(content: String, targetUserAgent: String = "FreeQuestBot"): RobotsRuleSet {
        val uaTarget = targetUserAgent.lowercase(Locale.ROOT)
        val allowByUa = mutableMapOf<String, MutableList<String>>()
        val disallowByUa = mutableMapOf<String, MutableList<String>>()
        val delayByUa = mutableMapOf<String, Long>()
        val sitemaps = mutableListOf<String>()

        var currentAgents = mutableListOf<String>()
        var lastWasUa = false

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) {
                lastWasUa = false
                return@forEach
            }
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) return@forEach
            val key = line.substring(0, colonIdx).trim().lowercase(Locale.ROOT)
            val value = line.substring(colonIdx + 1).trim()

            when (key) {
                "user-agent" -> {
                    val agent = value.lowercase(Locale.ROOT)
                    if (!lastWasUa) {
                        currentAgents = mutableListOf()
                    }
                    currentAgents.add(agent)
                    lastWasUa = true
                }
                "allow" -> {
                    lastWasUa = false
                    if (value.isNotEmpty()) {
                        currentAgents.forEach { agent ->
                            allowByUa.getOrPut(agent) { mutableListOf() }.add(value)
                        }
                    }
                }
                "disallow" -> {
                    lastWasUa = false
                    currentAgents.forEach { agent ->
                        disallowByUa.getOrPut(agent) { mutableListOf() }.add(value)
                    }
                }
                "crawl-delay" -> {
                    lastWasUa = false
                    val secs = value.toDoubleOrNull()
                    if (secs != null && secs >= 0) {
                        val ms = (secs * 1000).toLong().coerceIn(500L, 60_000L)
                        currentAgents.forEach { agent -> delayByUa[agent] = ms }
                    }
                }
                "sitemap" -> {
                    lastWasUa = false
                    if (value.startsWith("http://") || value.startsWith("https://")) {
                        sitemaps.add(value)
                    }
                }
            }
        }

        val chosenAgent = when {
            allowByUa.containsKey(uaTarget) || disallowByUa.containsKey(uaTarget) || delayByUa.containsKey(uaTarget) -> uaTarget
            else -> "*"
        }

        return RobotsRuleSet(
            allowPatterns = allowByUa[chosenAgent].orEmpty(),
            disallowPatterns = disallowByUa[chosenAgent].orEmpty(),
            crawlDelayMs = delayByUa[chosenAgent] ?: 1_200L,
            sitemaps = sitemaps.distinct()
        )
    }
}
