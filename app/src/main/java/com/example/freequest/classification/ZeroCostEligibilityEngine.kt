package com.example.freequest.classification

import com.example.freequest.core.model.AvailabilityStatus
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.GateCheck
import com.example.freequest.core.model.ResourceConditions
import com.example.freequest.core.model.TriStateCondition

data class EligibilityAssessment(
    val tier: EligibilityTier,
    val gateChecks: List<GateCheck>,
    val eligibilitySummary: String,
    val explanation: String
)

/**
 * The heart of FreeQuest: Strict Zero-Cost Eligibility Engine.
 * Evaluates all mandatory zero-cost rejection criteria independently.
 * Unknown conditions are NEVER treated as free/passed.
 */
object ZeroCostEligibilityEngine {

    fun evaluate(
        conditions: ResourceConditions,
        availability: AvailabilityStatus,
        hasExplicitFreeEvidence: Boolean = true
    ): EligibilityAssessment {
        val checks = listOf(
            gate("no_purchase", "No purchase required", conditions.requiresPurchase),
            gate("no_trial", "Not a free trial that charges", conditions.isFreeTrial),
            gate("no_subscription", "No subscription required", conditions.requiresSubscription),
            gate("no_membership_fee", "No paid membership required", conditions.requiresMembershipFee),
            gate("no_credit_card", "No credit card / payment info", conditions.requiresCreditCard),
            gate("no_coupon", "No coupon dependency", conditions.requiresCoupon),
            gate("no_rebate", "No rebate / reimbursement", conditions.requiresRebate),
            gate("no_cashback", "No cashback spending rule", conditions.hasCashbackSpending),
            gate("no_shipping_fee", "No shipping or handling fee", conditions.hasShippingOrHandlingFee),
            gate("no_hidden_fees", "No hidden/processing fees", conditions.hasHiddenFees),
            gate("no_deposit", "No deposit required", conditions.requiresDeposit),
            gate("no_paid_upgrade", "No mandatory paid upgrade", conditions.requiresPaidUpgrade),
            gate("no_bank_account", "No bank/credit account required", conditions.requiresBankOrCreditAccount),
            gate("not_a_loan", "Not a loan / repayable debt", conditions.isLoanOrRepayable),
            GateCheck(
                id = "not_expired",
                title = "Not expired or removed",
                passed = when (availability) {
                    AvailabilityStatus.EXPIRED, AvailabilityStatus.REMOVED -> false
                    AvailabilityStatus.AVAILABLE, AvailabilityStatus.LIMITED -> true
                    AvailabilityStatus.CHANGED_TERMS -> false
                    AvailabilityStatus.UNKNOWN -> null
                },
                evidence = "Availability status: ${availability.label}",
                mandatory = true
            )
        )

        val financialFailures = checks.filter {
            it.id !in setOf("no_shipping_fee", "not_expired") && it.passed == false
        }
        val shippingFailure = checks.firstOrNull { it.id == "no_shipping_fee" && it.passed == false }
        val expiredFailure = availability == AvailabilityStatus.EXPIRED || availability == AvailabilityStatus.REMOVED
        val termsChanged = availability == AvailabilityStatus.CHANGED_TERMS
        val criticalReject = conditions.isLoanOrRepayable == TriStateCondition.YES ||
            conditions.requiresCreditCard == TriStateCondition.YES && conditions.requiresBankOrCreditAccount == TriStateCondition.YES ||
            conditions.hasHiddenFees == TriStateCondition.YES

        val coreFinancialChecks = checks.filter { it.id !in setOf("not_expired", "no_shipping_fee") }
        val unknownCoreCount = coreFinancialChecks.count { it.passed == null }

        val tier = when {
            expiredFailure || criticalReject -> EligibilityTier.REJECTED
            termsChanged -> EligibilityTier.UNVERIFIED
            financialFailures.isNotEmpty() -> EligibilityTier.FINANCIALLY_CONDITIONAL
            shippingFailure != null || conditions.requiresLocalPickup == TriStateCondition.YES ->
                EligibilityTier.LOGISTICAL_COST
            !hasExplicitFreeEvidence || unknownCoreCount > 2 -> EligibilityTier.UNVERIFIED
            conditions.nonfinancialEligibility.isNotEmpty() -> EligibilityTier.NONFINANCIAL_ELIGIBILITY
            coreFinancialChecks.all { it.passed == true } -> EligibilityTier.UNCONDITIONALLY_FREE
            else -> EligibilityTier.UNVERIFIED
        }

        val summary = when (tier) {
            EligibilityTier.UNCONDITIONALLY_FREE ->
                "Verified \$0 — no purchase, trial, subscription, or fees detected."
            EligibilityTier.NONFINANCIAL_ELIGIBILITY ->
                "Free with nonfinancial criteria: ${conditions.nonfinancialEligibility.joinToString(", ")}."
            EligibilityTier.LOGISTICAL_COST -> buildString {
                append("\$0 item, logistical cost disclosed")
                if (conditions.hasShippingOrHandlingFee == TriStateCondition.YES) append(" (shipping/handling fee)")
                if (conditions.requiresLocalPickup == TriStateCondition.YES) append(" (local pickup required)")
                append(".")
            }
            EligibilityTier.FINANCIALLY_CONDITIONAL ->
                "Not 100% free — failed: ${financialFailures.joinToString { it.title }}."
            EligibilityTier.UNVERIFIED ->
                "Unverified — $unknownCoreCount mandatory condition(s) remain UNKNOWN."
            EligibilityTier.REJECTED -> when {
                expiredFailure -> "Rejected — listing is ${availability.label.lowercase()}."
                conditions.isLoanOrRepayable == TriStateCondition.YES ->
                    "Rejected — loan or repayable obligation cannot be classified as free."
                else -> "Rejected — mandatory zero-cost safety gates failed."
            }
        }

        val explanation = buildString {
            append("Classification: Tier ${tier.code} (${tier.label}). ")
            append(summary)
            val passedCount = checks.count { it.passed == true }
            val failedCount = checks.count { it.passed == false }
            val unknownCount = checks.count { it.passed == null }
            append(" Gate audit: $passedCount passed, $failedCount failed, $unknownCount unknown.")
            if (unknownCount > 0 && tier == EligibilityTier.UNVERIFIED) {
                append(" Conservative rule: UNKNOWN conditions are never assumed free.")
            }
        }

        return EligibilityAssessment(
            tier = tier,
            gateChecks = checks,
            eligibilitySummary = summary,
            explanation = explanation
        )
    }

    private fun gate(id: String, title: String, condition: TriStateCondition): GateCheck =
        when (condition) {
            TriStateCondition.NO -> GateCheck(
                id = id,
                title = title,
                passed = true,
                evidence = "Confirmed absent from source evidence.",
                mandatory = true
            )
            TriStateCondition.YES -> GateCheck(
                id = id,
                title = title,
                passed = false,
                evidence = "Source text indicates this financial condition applies.",
                mandatory = true
            )
            TriStateCondition.UNKNOWN -> GateCheck(
                id = id,
                title = title,
                passed = null,
                evidence = "Insufficient evidence; left as UNKNOWN (never assumed free).",
                mandatory = true
            )
        }
}
