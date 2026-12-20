package com.example.freequest.deduplication

import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.util.HashUtil

data class DeduplicationOutcome(
    val isDuplicate: Boolean,
    val matchedExistingId: String?,
    val reason: String?
)

/**
 * Consolidates identical listings, reposts, syndicated announcements, and
 * multiple tracking URLs pointing to the same offer while preserving source references.
 */
object DeduplicationEngine {

    fun checkDuplicate(
        candidate: ResourceItem,
        existing: List<ResourceItem>,
        titleSimilarityThreshold: Double = 0.82
    ): DeduplicationOutcome {
        val candidateNormTitle = HashUtil.normalizeForFingerprint(candidate.title)
        val candidateTokens = tokenize(candidateNormTitle)

        for (item in existing) {
            if (item.canonicalUrl.equals(candidate.canonicalUrl, ignoreCase = true)) {
                return DeduplicationOutcome(true, item.id, "Canonical URL match")
            }
            if (item.contentFingerprint.isNotEmpty() &&
                item.contentFingerprint == candidate.contentFingerprint
            ) {
                return DeduplicationOutcome(true, item.id, "Identical content SHA-256 fingerprint")
            }
            val existingTokens = tokenize(HashUtil.normalizeForFingerprint(item.title))
            val similarity = jaccard(candidateTokens, existingTokens)
            if (candidateTokens.size >= 3 && similarity >= titleSimilarityThreshold) {
                return DeduplicationOutcome(
                    true,
                    item.id,
                    "High normalized title similarity (${(similarity * 100).toInt()}%)"
                )
            }
        }
        return DeduplicationOutcome(false, null, null)
    }

    fun mergeDuplicate(existing: ResourceItem, duplicate: ResourceItem): ResourceItem {
        val combinedSources = (existing.alternateSources + duplicate.originalUrl + duplicate.sourceWebsite)
            .filter { it.isNotBlank() && it != existing.originalUrl && it != existing.canonicalUrl }
            .distinct()
        return existing.copy(
            alternateSources = combinedSources,
            lastVerifiedAtEpochMs = maxOf(existing.lastVerifiedAtEpochMs, duplicate.lastVerifiedAtEpochMs)
        )
    }

    fun jaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val intersection = a.intersect(b).size.toDouble()
        val union = a.union(b).size.toDouble()
        return if (union == 0.0) 0.0 else intersection / union
    }

    private fun tokenize(normalized: String): Set<String> =
        normalized.split(" ")
            .filter { it.length > 2 }
            .toSet()
}
