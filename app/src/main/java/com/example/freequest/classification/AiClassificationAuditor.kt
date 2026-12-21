package com.example.freequest.classification

import android.util.Log
import com.example.freequest.core.model.AiAuditSummary
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.ResourceItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiClassificationAuditor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * AI-assisted classification layer powered by Firebase AI Logic (Gemini).
 * Audited offers strictly follow conservative rules:
 * - Never invent missing facts.
 * - Unknown financial conditions MUST remain UNKNOWN (Tier E).
 * - Automatic failover only occurs on transient timeout/429/503/504 failures.
 */
class AiClassificationAuditor {

    private val auditSchema = Schema.obj(
        properties = mapOf(
            "suggestedTierCode" to Schema.enumeration(
                values = listOf("A", "B", "C", "D", "E", "F"),
                description = "A=Unconditionally free, B=Nonfinancial eligibility, C=Logistical cost, D=Financially conditional, E=Unverified/unknown, F=Rejected"
            ),
            "confidence" to Schema.double(
                description = "Confidence from 0.0 to 1.0 based strictly on provided evidence"
            ),
            "hiddenConditionsFound" to Schema.array(
                items = Schema.string(),
                description = "Hidden fees, trials, subscriptions, purchases, coupons, rebates, deposits, or repayment obligations found verbatim in the text"
            ),
            "unknownConditions" to Schema.array(
                items = Schema.string(),
                description = "Important cost conditions that cannot be determined from the provided text and MUST stay UNKNOWN"
            ),
            "misleadingPhrases" to Schema.array(
                items = Schema.string(),
                description = "Marketing phrases that imply free when conditions may apply"
            ),
            "rationale" to Schema.string(
                description = "Concise, conservative evidence-based explanation"
            )
        )
    )

    private val auditInstruction = content {
        text(
            "You are FreeQuest's strict zero-cost verification auditor. " +
                "Analyze ONLY the provided listing text and evidence excerpts. " +
                "NEVER invent, assume, or extrapolate missing pricing, shipping, or subscription terms. " +
                "If a financial condition is not explicitly confirmed absent, list it in unknownConditions and prefer Tier E (Unverified). " +
                "Free trials that renew, purchases, BOGO, coupons, rebates, cashback spending, deposits, paid upgrades, credit card requirements, or loans are NEVER Tier A or B."
        )
    }

    private fun auditConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = auditSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400.
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = auditConfig(ThinkingLevel.LOW),
            systemInstruction = auditInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = auditConfig(ThinkingLevel.MINIMAL),
            systemInstruction = auditInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun runAuditStream(
        model: GenerativeModel,
        prompt: String
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    suspend fun auditResource(item: ResourceItem): Result<AiAuditSummary> {
        val prompt = buildString {
            appendLine("Audit this resource listing for strict zero-cost eligibility:")
            appendLine("Title: ${item.title}")
            appendLine("Provider: ${item.provider}")
            appendLine("Source domain: ${item.sourceWebsite}")
            appendLine("Category: ${item.category.displayName}")
            appendLine("Description: ${item.description}")
            appendLine("Current rule-based tier: ${item.tier.code} (${item.tier.label})")
            appendLine("Rule-based summary: ${item.eligibilitySummary}")
            appendLine("Availability: ${item.availability.label}")
            appendLine("Location: ${item.location} | Restrictions: ${item.geographicRestrictions}")
            if (item.evidenceExcerpts.isNotEmpty()) {
                appendLine("Evidence Excerpts:")
                item.evidenceExcerpts.forEach { ex ->
                    appendLine("- [${ex.label}] ${ex.text}")
                }
            }
        }

        return try {
            var modelUsed = "gemini-4-hydrogen"
            val jsonString = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    runAuditStream(primaryModel, prompt)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
                modelUsed = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    runAuditStream(fallbackModel, prompt)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                Log.w(TAG, "Primary model transient failure; failing over to gemini-3.5-flash-lite", e)
                modelUsed = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    runAuditStream(fallbackModel, prompt)
                }
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI auditor returned an empty response."))
            }

            val json = JSONObject(jsonString)
            val tierCode = json.optString("suggestedTierCode", "E")
            val suggestedTier = EligibilityTier.entries.firstOrNull { it.code == tierCode }
                ?: EligibilityTier.UNVERIFIED

            val hiddenArr = json.optJSONArray("hiddenConditionsFound")
            val hidden = buildList {
                if (hiddenArr != null) {
                    for (i in 0 until hiddenArr.length()) {
                        add(hiddenArr.optString(i))
                    }
                }
            }.filter { it.isNotBlank() }

            val unknownArr = json.optJSONArray("unknownConditions")
            val unknowns = buildList {
                if (unknownArr != null) {
                    for (i in 0 until unknownArr.length()) {
                        add(unknownArr.optString(i))
                    }
                }
            }.filter { it.isNotBlank() }

            val misleadingArr = json.optJSONArray("misleadingPhrases")
            val misleading = buildList {
                if (misleadingArr != null) {
                    for (i in 0 until misleadingArr.length()) {
                        add(misleadingArr.optString(i))
                    }
                }
            }.filter { it.isNotBlank() }

            Result.success(
                AiAuditSummary(
                    suggestedTier = suggestedTier,
                    confidence = json.optDouble("confidence", 0.5).coerceIn(0.0, 1.0),
                    hiddenConditionsFound = hidden,
                    unknownConditions = unknowns,
                    misleadingPhrases = misleading,
                    rationale = json.optString("rationale", "No rationale returned."),
                    modelUsed = modelUsed,
                    auditedAtEpochMs = System.currentTimeMillis()
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI audit timed out after fallback attempt", e)
            Result.failure(Exception("AI audit timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI classification audit failed", e)
            Result.failure(e)
        }
    }

    suspend fun suggestFreeHuntTips(productOrCashQuery: String): Result<com.example.freequest.core.model.HuntTipResult> {
        val tipSchema = Schema.obj(
            properties = mapOf(
                "suggestedKeywords" to Schema.array(
                    items = Schema.string(),
                    description = "4-5 practical search queries to find this exact item or cash genuinely free with no purchase/trial/rebate"
                ),
                "bestPlacesToCheck" to Schema.array(
                    items = Schema.string(),
                    description = "3-5 real legitimate public programs, nonprofit networks, or giveaway communities to check"
                ),
                "redFlagsToAvoid" to Schema.array(
                    items = Schema.string(),
                    description = "3-4 common traps or scams for this item (e.g. shipping fees, trial conversions, coupon-only promos, loans)"
                )
            )
        )
        val instruction = content {
            text(
                "You help users find genuinely \$0 physical goods, freebies, grants, unclaimed cash, or aid. " +
                    "Never recommend loans, paid trials, cashback apps, surveys requiring credit cards, or coupon-only discounts. " +
                    "Be concise, practical, and honest."
            )
        }
        val primary by lazy {
            Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = tipSchema
                    maxOutputTokens = 2048
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                },
                systemInstruction = instruction
            )
        }
        val fallback by lazy {
            Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = tipSchema
                    maxOutputTokens = 2048
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                },
                systemInstruction = instruction
            )
        }
        val prompt = "Give practical zero-cost discovery tips for someone looking to get free: \"$productOrCashQuery\"."
        return try {
            var modelUsed = "gemini-4-hydrogen"
            val jsonString = try {
                withTimeout(PRIMARY_TIMEOUT_MS) { runAuditStream(primary, prompt) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                modelUsed = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) { runAuditStream(fallback, prompt) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                modelUsed = "gemini-3.5-flash-lite"
                withTimeout(FALLBACK_TIMEOUT_MS) { runAuditStream(fallback, prompt) }
            }
            val j = JSONObject(jsonString)
            fun listOf(key: String): List<String> {
                val arr = j.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
            }
            Result.success(
                com.example.freequest.core.model.HuntTipResult(
                    query = productOrCashQuery,
                    suggestedKeywords = listOf("suggestedKeywords"),
                    bestPlacesToCheck = listOf("bestPlacesToCheck"),
                    redFlagsToAvoid = listOf("redFlagsToAvoid"),
                    modelUsed = modelUsed
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI hunt tips failed", e)
            Result.failure(e)
        }
    }
}
