package com.example.freequest.verification

import com.example.freequest.classification.ZeroCostEligibilityEngine
import com.example.freequest.core.model.AvailabilityStatus
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.RiskLevel
import com.example.freequest.core.model.ScoreBreakdown
import com.example.freequest.extraction.ExtractedCandidate
import java.util.Locale

/**
 * Transparent multi-signal verification pipeline.
 * IMPORTANT: A high composite score NEVER qualifies an item for primary free results
 * unless all mandatory zero-cost gates pass independently.
 */
object VerificationPipeline {

    private val highTrustSuffixes = listOf(".gov", ".edu", ".mil")
    private val reputableDomains = setOf(
        "gutenberg.org", "standardebooks.org", "archive.org", "nasa.gov", "data.gov",
        "benefits.gov", "usa.gov", "ocw.mit.edu", "f-droid.org", "gnu.org",
        "freecodecamp.org", "github.com", "gitlab.com", "fsf.org", "eff.org",
        "wikimedia.org", "wikipedia.org", "openlibrary.org", "librivox.org"
    )

    fun verify(
        candidate: ExtractedCandidate,
        connectorTrustScore: Int = 70,
        nowMs: Long = System.currentTimeMillis()
    ): ResourceItem {
        val explicitFreeEvidence = hasExplicitZeroCostEvidence(candidate.combinedTextForAudit)
        val assessment = ZeroCostEligibilityEngine.evaluate(
            conditions = candidate.conditions,
            availability = candidate.availability,
            hasExplicitFreeEvidence = explicitFreeEvidence
        )

        val passedMandatory = assessment.gateChecks.count { it.mandatory && it.passed == true }
        val totalMandatory = assessment.gateChecks.count { it.mandatory }.coerceAtLeast(1)
        val failedMandatory = assessment.gateChecks.count { it.mandatory && it.passed == false }

        val zeroCostScore = when (assessment.tier) {
            EligibilityTier.UNCONDITIONALLY_FREE -> (90 + (passedMandatory * 10 / totalMandatory)).coerceAtMost(100)
            EligibilityTier.NONFINANCIAL_ELIGIBILITY -> (78 + (passedMandatory * 15 / totalMandatory)).coerceAtMost(95)
            EligibilityTier.LOGISTICAL_COST -> 60
            EligibilityTier.UNVERIFIED -> (30 + (passedMandatory * 35 / totalMandatory)).coerceAtMost(64)
            EligibilityTier.FINANCIALLY_CONDITIONAL -> (15 - failedMandatory * 3).coerceIn(0, 35)
            EligibilityTier.REJECTED -> 0
        }

        val credibility = computeSourceCredibility(candidate.sourceWebsite, connectorTrustScore, candidate.termsUrl != null)
        val completeness = computeEvidenceCompleteness(candidate)
        val availabilityConfidence = when (candidate.availability) {
            AvailabilityStatus.AVAILABLE -> 92
            AvailabilityStatus.LIMITED -> 76
            AvailabilityStatus.UNKNOWN -> 48
            AvailabilityStatus.CHANGED_TERMS -> 25
            AvailabilityStatus.EXPIRED, AvailabilityStatus.REMOVED -> 0
        }
        val freshnessScore = 95 // Freshly crawled

        val riskLevel = when (assessment.tier) {
            EligibilityTier.UNCONDITIONALLY_FREE -> if (credibility >= 75) RiskLevel.LOW else RiskLevel.MODERATE
            EligibilityTier.NONFINANCIAL_ELIGIBILITY -> if (credibility >= 70) RiskLevel.LOW else RiskLevel.MODERATE
            EligibilityTier.LOGISTICAL_COST -> RiskLevel.MODERATE
            EligibilityTier.UNVERIFIED -> RiskLevel.MODERATE
            EligibilityTier.FINANCIALLY_CONDITIONAL -> RiskLevel.HIGH
            EligibilityTier.REJECTED -> RiskLevel.CRITICAL
        }

        return ResourceItem(
            title = candidate.title.take(140),
            description = candidate.description.take(400),
            category = candidate.category,
            subcategory = candidate.subcategory,
            originalUrl = candidate.originalUrl,
            canonicalUrl = candidate.canonicalUrl,
            directClaimUrl = candidate.directClaimUrl,
            termsUrl = candidate.termsUrl,
            sourceWebsite = candidate.sourceWebsite,
            provider = candidate.provider,
            location = candidate.location,
            geographicRestrictions = candidate.geographicRestrictions,
            isOnlineAccess = candidate.isOnlineAccess,
            isDeliveryAvailable = candidate.isDeliveryAvailable,
            availability = candidate.availability,
            quantityLimitations = candidate.quantityLimitations,
            eligibilitySummary = assessment.eligibilitySummary,
            explanation = assessment.explanation,
            expirationDateEpochMs = null,
            publicationDateEpochMs = null,
            discoveredAtEpochMs = nowMs,
            lastVerifiedAtEpochMs = nowMs,
            contactInfo = candidate.contactInfo,
            imageUrl = candidate.imageUrl,
            contentFingerprint = candidate.contentFingerprint,
            tier = assessment.tier,
            conditions = candidate.conditions,
            scores = ScoreBreakdown(
                zeroCostEligibility = zeroCostScore,
                sourceCredibility = credibility,
                evidenceCompleteness = completeness,
                availabilityConfidence = availabilityConfidence,
                freshnessScore = freshnessScore,
                riskLevel = riskLevel
            ),
            gateChecks = assessment.gateChecks,
            evidenceExcerpts = candidate.evidenceExcerpts
        )
    }

    private fun hasExplicitZeroCostEvidence(text: String): Boolean {
        val l = text.lowercase(Locale.ROOT)
        return Regex(
            "\\b(100%\\s+free|completely\\s+free|free\\s+of\\s+charge|no\\s+cost|public\\s+domain|open[-\\s]?source|free\\s+ebook|free\\s+download|free\\s+forever|\\$0(?:\\.00)?|no\\s+purchase\\s+necessary|no\\s+repayment|cc0|mit\\s+license|gpl|apache\\s+2\\.0)\\b"
        ).containsMatchIn(l)
    }

    private fun computeSourceCredibility(domain: String, connectorTrust: Int, hasTerms: Boolean): Int {
        val lower = domain.lowercase(Locale.ROOT)
        val bonus = when {
            highTrustSuffixes.any { lower.endsWith(it) } -> 20
            reputableDomains.any { lower == it || lower.endsWith(".$it") } -> 15
            lower.endsWith(".org") -> 10
            else -> 0
        }
        val termsBonus = if (hasTerms) 5 else 0
        return (connectorTrust + bonus + termsBonus).coerceIn(10, 100)
    }

    private fun computeEvidenceCompleteness(candidate: ExtractedCandidate): Int {
        var score = 20
        if (candidate.title.isNotBlank()) score += 10
        if (candidate.description.length > 40) score += 15
        if (candidate.evidenceExcerpts.isNotEmpty()) score += 20
        if (candidate.termsUrl != null) score += 10
        if (candidate.contactInfo != "Unknown") score += 5
        if (candidate.availability != AvailabilityStatus.UNKNOWN) score += 10
        if (candidate.geographicRestrictions != "UNKNOWN") score += 10
        return score.coerceIn(0, 100)
    }
}
