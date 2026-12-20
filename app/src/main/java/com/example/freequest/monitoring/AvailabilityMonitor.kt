package com.example.freequest.monitoring

import com.example.freequest.core.model.AvailabilityStatus
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.RiskLevel
import java.util.Locale

data class MonitoringChange(
    val resourceId: String,
    val previousStatus: AvailabilityStatus,
    val newStatus: AvailabilityStatus,
    val previousTier: EligibilityTier,
    val newTier: EligibilityTier,
    val reason: String
)

/**
 * Monitors existing indexed opportunities for removals (404/410),
 * expiration, altered content hashes, and newly introduced fees.
 */
object AvailabilityMonitor {

    fun evaluateRecheck(
        existing: ResourceItem,
        httpStatus: Int,
        newBodyText: String,
        newFingerprint: String,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<ResourceItem, MonitoringChange?> {
        if (httpStatus == 404 || httpStatus == 410) {
            val updated = existing.copy(
                availability = AvailabilityStatus.REMOVED,
                tier = EligibilityTier.REJECTED,
                lastVerifiedAtEpochMs = nowMs,
                eligibilitySummary = "Removed (HTTP $httpStatus) during re-verification.",
                scores = existing.scores.copy(
                    availabilityConfidence = 0,
                    zeroCostEligibility = 0,
                    riskLevel = RiskLevel.CRITICAL
                )
            )
            return updated to MonitoringChange(
                resourceId = existing.id,
                previousStatus = existing.availability,
                newStatus = AvailabilityStatus.REMOVED,
                previousTier = existing.tier,
                newTier = EligibilityTier.REJECTED,
                reason = "Source returned HTTP $httpStatus (removed/gone)."
            )
        }

        val lower = newBodyText.lowercase(Locale.ROOT)
        val expiredNow = Regex("\\b(offer\\s+ended|expired|no\\s+longer\\s+available|sold\\s+out|closed\\s+permanently)\\b")
            .containsMatchIn(lower)
        if (expiredNow) {
            val updated = existing.copy(
                availability = AvailabilityStatus.EXPIRED,
                tier = EligibilityTier.REJECTED,
                lastVerifiedAtEpochMs = nowMs,
                eligibilitySummary = "Expired — detected end-of-offer notice on recheck.",
                scores = existing.scores.copy(
                    availabilityConfidence = 0,
                    zeroCostEligibility = 0,
                    riskLevel = RiskLevel.CRITICAL
                )
            )
            return updated to MonitoringChange(
                resourceId = existing.id,
                previousStatus = existing.availability,
                newStatus = AvailabilityStatus.EXPIRED,
                previousTier = existing.tier,
                newTier = EligibilityTier.REJECTED,
                reason = "Offer now displays expiration/closed notice."
            )
        }

        val newFeeIntroduced = Regex(
            "\\b(now\\s+\\$\\d+|free\\s+trial|subscription\\s+required|shipping\\s+fee\\s+applies|plus\\s+shipping|credit\\s+card\\s+required)\\b"
        ).containsMatchIn(lower)
        if (newFeeIntroduced && existing.tier.qualifiesPrimary) {
            val updated = existing.copy(
                availability = AvailabilityStatus.CHANGED_TERMS,
                tier = EligibilityTier.FINANCIALLY_CONDITIONAL,
                lastVerifiedAtEpochMs = nowMs,
                eligibilitySummary = "Downgraded — newly introduced fee or subscription term detected.",
                scores = existing.scores.copy(
                    zeroCostEligibility = 15,
                    availabilityConfidence = 30,
                    riskLevel = RiskLevel.HIGH
                )
            )
            return updated to MonitoringChange(
                resourceId = existing.id,
                previousStatus = existing.availability,
                newStatus = AvailabilityStatus.CHANGED_TERMS,
                previousTier = existing.tier,
                newTier = EligibilityTier.FINANCIALLY_CONDITIONAL,
                reason = "Terms changed: newly introduced fee/trial/subscription phrase detected."
            )
        }

        val contentChanged = newFingerprint.isNotEmpty() && newFingerprint != existing.contentFingerprint
        val updated = existing.copy(
            lastVerifiedAtEpochMs = nowMs,
            contentFingerprint = newFingerprint.ifEmpty { existing.contentFingerprint },
            scores = existing.scores.copy(freshnessScore = 100)
        )
        return if (contentChanged) {
            updated to MonitoringChange(
                resourceId = existing.id,
                previousStatus = existing.availability,
                newStatus = existing.availability,
                previousTier = existing.tier,
                newTier = existing.tier,
                reason = "Content fingerprint changed; queued for re-audit."
            )
        } else {
            updated to null
        }
    }
}
