package com.example.freequest.search

import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.SearchFilters
import com.example.freequest.core.model.TriStateCondition
import java.util.Locale

data class ParsedSearchQuery(
    val requiredTerms: List<String> = emptyList(),
    val orGroups: List<List<String>> = emptyList(),
    val excludedTerms: List<String> = emptyList(),
    val exactPhrases: List<String> = emptyList()
)

/**
 * Unified local search engine supporting:
 * - Natural language keyword matching
 * - Exact "quoted phrases"
 * - Boolean AND, OR, NOT operators
 * - -exclusion prefixes
 * - Multi-facet zero-cost & location filters
 * - Transparent relevance + verification ranking
 */
object SearchEngine {

    private val stopWords = setOf("with", "that", "from", "this", "have", "what", "when", "where", "for", "the", "are")

    fun parseQuery(raw: String): ParsedSearchQuery {
        val phrases = mutableListOf<String>()
        var remaining = raw
        val phraseRegex = Regex("\"([^\"]+)\"")
        phraseRegex.findAll(raw).forEach { match ->
            phrases.add(match.groupValues[1].trim().lowercase(Locale.ROOT))
        }
        remaining = phraseRegex.replace(remaining, " ")

        val required = mutableListOf<String>()
        val excluded = mutableListOf<String>()
        val orGroups = mutableListOf<List<String>>()

        val tokens = remaining.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            val upper = tok.uppercase(Locale.ROOT)
            when {
                upper == "NOT" && i + 1 < tokens.size -> {
                    excluded.add(tokens[i + 1].lowercase(Locale.ROOT).trimStart('-'))
                    i += 2
                }
                tok.startsWith("-") && tok.length > 1 -> {
                    excluded.add(tok.substring(1).lowercase(Locale.ROOT))
                    i += 1
                }
                upper == "AND" -> {
                    i += 1
                }
                upper == "OR" && required.isNotEmpty() && i + 1 < tokens.size -> {
                    val left = required.removeAt(required.lastIndex)
                    val right = tokens[i + 1].lowercase(Locale.ROOT)
                    orGroups.add(listOf(left, right))
                    i += 2
                }
                else -> {
                    val cleaned = tok.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9-]"), "")
                    if (cleaned.length > 1 && cleaned !in stopWords) {
                        required.add(cleaned)
                    }
                    i += 1
                }
            }
        }
        return ParsedSearchQuery(required, orGroups, excluded, phrases)
    }

    fun search(
        items: List<ResourceItem>,
        queryText: String,
        filters: SearchFilters,
        nowMs: Long = System.currentTimeMillis()
    ): List<ResourceItem> {
        val parsed = parseQuery(queryText)
        val sevenDaysAgo = nowMs - 7L * 24L * 60L * 60L * 1000L

        return items
            .asSequence()
            .filter { item -> matchesFilters(item, filters, sevenDaysAgo) }
            .mapNotNull { item ->
                val score = scoreMatch(item, parsed)
                if (score == null) null else item to score
            }
            .sortedWith(
                compareByDescending<Pair<ResourceItem, Int>> { it.first.qualifiesForPrimary }
                    .thenByDescending { it.second }
                    .thenByDescending { it.first.scores.compositeScore }
                    .thenByDescending { it.first.lastVerifiedAtEpochMs }
            )
            .map { it.first }
            .toList()
    }

    private fun matchesFilters(item: ResourceItem, f: SearchFilters, sevenDaysAgo: Long): Boolean {
        if (f.verifiedOnly && !item.qualifiesForPrimary) return false
        if (f.unconditionallyFreeOnly && item.tier.code != "A") return false
        if (f.noPurchaseRequired && item.conditions.requiresPurchase != TriStateCondition.NO) return false
        if (f.noSubscription && item.conditions.requiresSubscription != TriStateCondition.NO) return false
        if (f.noMembershipFee && item.conditions.requiresMembershipFee != TriStateCondition.NO) return false
        if (f.noCoupon && item.conditions.requiresCoupon != TriStateCondition.NO) return false
        if (f.noRebate && item.conditions.requiresRebate != TriStateCondition.NO) return false
        if (f.noShippingFees && item.conditions.hasShippingOrHandlingFee != TriStateCondition.NO) return false
        if (f.onlineAccessOnly && !item.isOnlineAccess) return false
        if (f.localPickupOnly && item.conditions.requiresLocalPickup != TriStateCondition.YES) return false
        if (f.recentlyDiscoveredOnly && item.discoveredAtEpochMs < sevenDaysAgo) return false
        if (f.categories.isNotEmpty() && item.category !in f.categories) return false
        if (f.tiers.isNotEmpty() && item.tier !in f.tiers) return false

        val loc = f.location
        if (loc.isActive) {
            val haystack = "${item.location} ${item.geographicRestrictions}".lowercase(Locale.ROOT)
            val isOnline = item.isOnlineAccess || "online" in haystack || "global" in haystack
            val isNationwide = "nationwide" in haystack || "united states" in haystack
            if (loc.localPickupOnly && item.conditions.requiresLocalPickup != TriStateCondition.YES) return false
            if (loc.city.isNotBlank() && !haystack.contains(loc.city.lowercase(Locale.ROOT))) {
                if (!(loc.includeOnline && isOnline) && !(loc.includeNationwide && isNationwide)) return false
            }
            if (loc.state.isNotBlank() && !haystack.contains(loc.state.lowercase(Locale.ROOT))) {
                if (!(loc.includeOnline && isOnline) && !(loc.includeNationwide && isNationwide)) return false
            }
            if (loc.country.isNotBlank() && !haystack.contains(loc.country.lowercase(Locale.ROOT))) {
                if (!(loc.includeOnline && isOnline)) return false
            }
        }
        return true
    }

    private fun scoreMatch(item: ResourceItem, parsed: ParsedSearchQuery): Int? {
        val hasQuery = parsed.requiredTerms.isNotEmpty() ||
            parsed.orGroups.isNotEmpty() ||
            parsed.exactPhrases.isNotEmpty() ||
            parsed.excludedTerms.isNotEmpty()

        val titleLower = item.title.lowercase(Locale.ROOT)
        val fullLower = buildString {
            append(titleLower).append(' ')
            append(item.description.lowercase(Locale.ROOT)).append(' ')
            append(item.category.displayName.lowercase(Locale.ROOT)).append(' ')
            append(item.subcategory.lowercase(Locale.ROOT)).append(' ')
            append(item.provider.lowercase(Locale.ROOT)).append(' ')
            append(item.location.lowercase(Locale.ROOT))
        }

        if (parsed.excludedTerms.any { it in fullLower }) return null
        if (parsed.exactPhrases.any { it !in fullLower }) return null
        if (parsed.requiredTerms.any { it !in fullLower }) return null
        if (parsed.orGroups.any { group -> group.none { it in fullLower } }) return null

        if (!hasQuery) return item.scores.compositeScore

        var score = 0
        parsed.exactPhrases.forEach { phrase ->
            score += if (phrase in titleLower) 35 else 20
        }
        parsed.requiredTerms.forEach { term ->
            score += if (term in titleLower) 20 else 8
        }
        parsed.orGroups.forEach { group ->
            if (group.any { it in titleLower }) score += 12 else score += 5
        }
        return score + (item.scores.compositeScore / 4)
    }

    val suggestedQueries = listOf(
        "\"cash grant\" OR settlement \"no proof\"",
        "laptop OR furniture free NOT trial",
        "groceries OR \"food pantry\" NOT coupon",
        "\"free sample\" NOT shipping",
        "\"unclaimed money\" OR \"utility assistance\"",
        "\"no deposit\" OR \"bonus cash\" \"no credit card\""
    )
}
