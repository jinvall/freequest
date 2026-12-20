package com.example.freequest.storage

import com.example.freequest.core.model.AiAuditSummary
import com.example.freequest.core.model.AvailabilityStatus
import com.example.freequest.core.model.ClaimStatus
import com.example.freequest.core.model.ConnectorConfig
import com.example.freequest.core.model.CrawlLogEntry
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.EvidenceExcerpt
import com.example.freequest.core.model.GateCheck
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ResourceConditions
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.RiskLevel
import com.example.freequest.core.model.SavedEntry
import com.example.freequest.core.model.SavedSearch
import com.example.freequest.core.model.ScoreBreakdown
import com.example.freequest.core.model.TriStateCondition
import org.json.JSONArray
import org.json.JSONObject

object ResourceMappers {

    fun ResourceItem.toEntity(): ResourceEntity = ResourceEntity(
        id = id,
        title = title,
        description = description,
        category = category.name,
        subcategory = subcategory,
        originalUrl = originalUrl,
        canonicalUrl = canonicalUrl,
        directClaimUrl = directClaimUrl,
        termsUrl = termsUrl,
        sourceWebsite = sourceWebsite,
        provider = provider,
        location = location,
        geographicRestrictions = geographicRestrictions,
        isOnlineAccess = isOnlineAccess,
        isDeliveryAvailable = isDeliveryAvailable,
        availability = availability.name,
        quantityLimitations = quantityLimitations,
        eligibilitySummary = eligibilitySummary,
        explanation = explanation,
        expirationDateEpochMs = expirationDateEpochMs,
        publicationDateEpochMs = publicationDateEpochMs,
        discoveredAtEpochMs = discoveredAtEpochMs,
        lastVerifiedAtEpochMs = lastVerifiedAtEpochMs,
        contactInfo = contactInfo,
        imageUrl = imageUrl,
        contentFingerprint = contentFingerprint,
        tierCode = tier.code,
        conditionsJson = encodeConditions(conditions),
        scoresJson = encodeScores(scores),
        gateChecksJson = encodeGates(gateChecks),
        evidenceExcerptsJson = encodeExcerpts(evidenceExcerpts),
        alternateSourcesJson = JSONArray(alternateSources).toString(),
        aiAuditJson = aiAudit?.let { encodeAiAudit(it) },
        isTestFixture = isTestFixture
    )

    fun ResourceEntity.toDomain(): ResourceItem = ResourceItem(
        id = id,
        title = title,
        description = description,
        category = ResourceCategory.entries.firstOrNull { it.name == category } ?: ResourceCategory.DIGITAL_PRODUCTS,
        subcategory = subcategory,
        originalUrl = originalUrl,
        canonicalUrl = canonicalUrl,
        directClaimUrl = directClaimUrl,
        termsUrl = termsUrl,
        sourceWebsite = sourceWebsite,
        provider = provider,
        location = location,
        geographicRestrictions = geographicRestrictions,
        isOnlineAccess = isOnlineAccess,
        isDeliveryAvailable = isDeliveryAvailable,
        availability = AvailabilityStatus.entries.firstOrNull { it.name == availability } ?: AvailabilityStatus.UNKNOWN,
        quantityLimitations = quantityLimitations,
        eligibilitySummary = eligibilitySummary,
        explanation = explanation,
        expirationDateEpochMs = expirationDateEpochMs,
        publicationDateEpochMs = publicationDateEpochMs,
        discoveredAtEpochMs = discoveredAtEpochMs,
        lastVerifiedAtEpochMs = lastVerifiedAtEpochMs,
        contactInfo = contactInfo,
        imageUrl = imageUrl,
        contentFingerprint = contentFingerprint,
        tier = EligibilityTier.entries.firstOrNull { it.code == tierCode } ?: EligibilityTier.UNVERIFIED,
        conditions = decodeConditions(conditionsJson),
        scores = decodeScores(scoresJson),
        gateChecks = decodeGates(gateChecksJson),
        evidenceExcerpts = decodeExcerpts(evidenceExcerptsJson),
        alternateSources = decodeStringList(alternateSourcesJson),
        aiAudit = aiAuditJson?.let { decodeAiAudit(it) },
        isTestFixture = isTestFixture
    )

    fun SavedEntry.toEntity(): SavedEntryEntity = SavedEntryEntity(
        resourceId = resourceId,
        collectionName = collectionName,
        notes = notes,
        status = status.name,
        savedAtEpochMs = savedAtEpochMs
    )

    fun SavedEntryEntity.toDomain(): SavedEntry = SavedEntry(
        resourceId = resourceId,
        collectionName = collectionName,
        notes = notes,
        status = ClaimStatus.entries.firstOrNull { it.name == status } ?: ClaimStatus.SAVED,
        savedAtEpochMs = savedAtEpochMs
    )

    fun ConnectorConfig.toEntity(): ConnectorEntity = ConnectorEntity(
        id = id,
        name = name,
        type = type,
        seedUrl = seedUrl,
        defaultCategory = defaultCategory.name,
        trustScore = trustScore,
        enabled = enabled,
        requiresApiKey = requiresApiKey,
        apiKeyPresent = apiKeyPresent,
        description = description,
        lastSuccessAtEpochMs = lastSuccessAtEpochMs,
        lastError = lastError,
        itemsDiscovered = itemsDiscovered
    )

    fun ConnectorEntity.toDomain(): ConnectorConfig = ConnectorConfig(
        id = id,
        name = name,
        type = type,
        seedUrl = seedUrl,
        defaultCategory = ResourceCategory.entries.firstOrNull { it.name == defaultCategory }
            ?: ResourceCategory.DIGITAL_PRODUCTS,
        trustScore = trustScore,
        enabled = enabled,
        requiresApiKey = requiresApiKey,
        apiKeyPresent = apiKeyPresent,
        description = description,
        lastSuccessAtEpochMs = lastSuccessAtEpochMs,
        lastError = lastError,
        itemsDiscovered = itemsDiscovered
    )

    fun CrawlLogEntry.toEntity(): CrawlLogEntity = CrawlLogEntity(
        id = id,
        timestampEpochMs = timestampEpochMs,
        level = level,
        domain = domain,
        url = url,
        message = message
    )

    fun CrawlLogEntity.toDomain(): CrawlLogEntry = CrawlLogEntry(
        id = id,
        timestampEpochMs = timestampEpochMs,
        level = level,
        domain = domain,
        url = url,
        message = message
    )

    fun SavedSearch.toEntity(): SavedSearchEntity = SavedSearchEntity(
        id = id,
        name = name,
        queryText = queryText,
        createdAtEpochMs = createdAtEpochMs
    )

    fun SavedSearchEntity.toDomain(): SavedSearch = SavedSearch(
        id = id,
        name = name,
        queryText = queryText,
        createdAtEpochMs = createdAtEpochMs
    )

    private fun encodeConditions(c: ResourceConditions): String = JSONObject().apply {
        put("requiresPurchase", c.requiresPurchase.name)
        put("isFreeTrial", c.isFreeTrial.name)
        put("requiresSubscription", c.requiresSubscription.name)
        put("requiresMembershipFee", c.requiresMembershipFee.name)
        put("requiresCreditCard", c.requiresCreditCard.name)
        put("requiresCoupon", c.requiresCoupon.name)
        put("requiresRebate", c.requiresRebate.name)
        put("hasCashbackSpending", c.hasCashbackSpending.name)
        put("hasShippingOrHandlingFee", c.hasShippingOrHandlingFee.name)
        put("hasHiddenFees", c.hasHiddenFees.name)
        put("requiresDeposit", c.requiresDeposit.name)
        put("requiresPaidUpgrade", c.requiresPaidUpgrade.name)
        put("requiresBankOrCreditAccount", c.requiresBankOrCreditAccount.name)
        put("isLoanOrRepayable", c.isLoanOrRepayable.name)
        put("requiresLocalPickup", c.requiresLocalPickup.name)
        put("nonfinancialEligibility", JSONArray(c.nonfinancialEligibility))
    }.toString()

    private fun decodeConditions(raw: String): ResourceConditions = try {
        val j = JSONObject(raw)
        fun ts(k: String) = TriStateCondition.entries.firstOrNull { it.name == j.optString(k) }
            ?: TriStateCondition.UNKNOWN
        ResourceConditions(
            requiresPurchase = ts("requiresPurchase"),
            isFreeTrial = ts("isFreeTrial"),
            requiresSubscription = ts("requiresSubscription"),
            requiresMembershipFee = ts("requiresMembershipFee"),
            requiresCreditCard = ts("requiresCreditCard"),
            requiresCoupon = ts("requiresCoupon"),
            requiresRebate = ts("requiresRebate"),
            hasCashbackSpending = ts("hasCashbackSpending"),
            hasShippingOrHandlingFee = ts("hasShippingOrHandlingFee"),
            hasHiddenFees = ts("hasHiddenFees"),
            requiresDeposit = ts("requiresDeposit"),
            requiresPaidUpgrade = ts("requiresPaidUpgrade"),
            requiresBankOrCreditAccount = ts("requiresBankOrCreditAccount"),
            isLoanOrRepayable = ts("isLoanOrRepayable"),
            requiresLocalPickup = ts("requiresLocalPickup"),
            nonfinancialEligibility = decodeJsonStringArray(j.optJSONArray("nonfinancialEligibility"))
        )
    } catch (_: Exception) {
        ResourceConditions()
    }

    private fun encodeScores(s: ScoreBreakdown): String = JSONObject().apply {
        put("zeroCost", s.zeroCostEligibility)
        put("credibility", s.sourceCredibility)
        put("completeness", s.evidenceCompleteness)
        put("availability", s.availabilityConfidence)
        put("freshness", s.freshnessScore)
        put("risk", s.riskLevel.name)
    }.toString()

    private fun decodeScores(raw: String): ScoreBreakdown = try {
        val j = JSONObject(raw)
        ScoreBreakdown(
            zeroCostEligibility = j.optInt("zeroCost", 0),
            sourceCredibility = j.optInt("credibility", 50),
            evidenceCompleteness = j.optInt("completeness", 0),
            availabilityConfidence = j.optInt("availability", 0),
            freshnessScore = j.optInt("freshness", 0),
            riskLevel = RiskLevel.entries.firstOrNull { it.name == j.optString("risk") } ?: RiskLevel.MODERATE
        )
    } catch (_: Exception) {
        ScoreBreakdown(0, 0, 0, 0, 0, RiskLevel.MODERATE)
    }

    private fun encodeGates(gates: List<GateCheck>): String = JSONArray().apply {
        gates.forEach { g ->
            put(JSONObject().apply {
                put("id", g.id)
                put("title", g.title)
                put("passed", when (g.passed) { true -> "TRUE"; false -> "FALSE"; null -> "NULL" })
                put("evidence", g.evidence)
                put("mandatory", g.mandatory)
            })
        }
    }.toString()

    private fun decodeGates(raw: String): List<GateCheck> = try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    GateCheck(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        passed = when (o.optString("passed")) {
                            "TRUE" -> true
                            "FALSE" -> false
                            else -> null
                        },
                        evidence = o.optString("evidence"),
                        mandatory = o.optBoolean("mandatory", true)
                    )
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun encodeExcerpts(list: List<EvidenceExcerpt>): String = JSONArray().apply {
        list.forEach { e ->
            put(JSONObject().apply {
                put("label", e.label)
                put("text", e.text)
                put("sourceUrl", e.sourceUrl)
                put("capturedAtEpochMs", e.capturedAtEpochMs)
            })
        }
    }.toString()

    private fun decodeExcerpts(raw: String): List<EvidenceExcerpt> = try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    EvidenceExcerpt(
                        label = o.optString("label"),
                        text = o.optString("text"),
                        sourceUrl = o.optString("sourceUrl"),
                        capturedAtEpochMs = o.optLong("capturedAtEpochMs")
                    )
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun encodeAiAudit(a: AiAuditSummary): String = JSONObject().apply {
        put("tier", a.suggestedTier.code)
        put("confidence", a.confidence)
        put("hidden", JSONArray(a.hiddenConditionsFound))
        put("unknown", JSONArray(a.unknownConditions))
        put("misleading", JSONArray(a.misleadingPhrases))
        put("rationale", a.rationale)
        put("model", a.modelUsed)
        put("ts", a.auditedAtEpochMs)
    }.toString()

    private fun decodeAiAudit(raw: String): AiAuditSummary? = try {
        val j = JSONObject(raw)
        AiAuditSummary(
            suggestedTier = EligibilityTier.entries.firstOrNull { it.code == j.optString("tier") }
                ?: EligibilityTier.UNVERIFIED,
            confidence = j.optDouble("confidence", 0.5),
            hiddenConditionsFound = decodeJsonStringArray(j.optJSONArray("hidden")),
            unknownConditions = decodeJsonStringArray(j.optJSONArray("unknown")),
            misleadingPhrases = decodeJsonStringArray(j.optJSONArray("misleading")),
            rationale = j.optString("rationale"),
            modelUsed = j.optString("model"),
            auditedAtEpochMs = j.optLong("ts")
        )
    } catch (_: Exception) {
        null
    }

    private fun decodeStringList(raw: String): List<String> = try {
        decodeJsonStringArray(JSONArray(raw))
    } catch (_: Exception) {
        emptyList()
    }

    private fun decodeJsonStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotBlank()) add(s)
            }
        }
    }
}
