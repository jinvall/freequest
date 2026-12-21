package com.example.freequest.core.model

import java.util.UUID

/**
 * Six strict eligibility tiers required by the FreeQuest zero-cost engine.
 * Only UNCONDITIONALLY_FREE (A) and NONFINANCIAL_ELIGIBILITY (B) qualify
 * for primary 100% free results.
 */
enum class EligibilityTier(
    val code: String,
    val label: String,
    val shortLabel: String,
    val qualifiesPrimary: Boolean,
    val description: String
) {
    UNCONDITIONALLY_FREE(
        code = "A",
        label = "Unconditionally Free",
        shortLabel = "Tier A · Free",
        qualifiesPrimary = true,
        description = "\$0 with no purchase, subscription, trial, fee, or special eligibility."
    ),
    NONFINANCIAL_ELIGIBILITY(
        code = "B",
        label = "Free (Nonfinancial Eligibility)",
        shortLabel = "Tier B · Eligible",
        qualifiesPrimary = true,
        description = "Genuinely free, subject to nonfinancial criteria such as residency, age, income, or application approval."
    ),
    LOGISTICAL_COST(
        code = "C",
        label = "Free w/ Logistical Costs",
        shortLabel = "Tier C · Logistics",
        qualifiesPrimary = false,
        description = "Item has \$0 price but involves pickup, transit, or disclosed shipping/handling costs."
    ),
    FINANCIALLY_CONDITIONAL(
        code = "D",
        label = "Financially Conditional",
        shortLabel = "Tier D · Conditional",
        qualifiesPrimary = false,
        description = "Requires purchase, trial conversion, subscription, deposit, coupon, rebate, or payment info."
    ),
    UNVERIFIED(
        code = "E",
        label = "Unverified",
        shortLabel = "Tier E · Unverified",
        qualifiesPrimary = false,
        description = "Insufficient evidence to confirm zero-cost eligibility. Unknown conditions are never assumed free."
    ),
    REJECTED(
        code = "F",
        label = "Rejected",
        shortLabel = "Tier F · Rejected",
        qualifiesPrimary = false,
        description = "Failed mandatory zero-cost gate checks (paid, loan, credit-card incentive, scam risk, or expired)."
    )
}

enum class CategoryGroup(val displayName: String) {
    CASH_AND_AID("Cash & Aid"),
    FREE_PRODUCTS("Free Products"),
    SERVICES_AND_MORE("Services & More")
}

enum class ResourceCategory(
    val displayName: String,
    val group: CategoryGroup,
    val searchKeywords: String
) {
    CASH_GRANTS("Cash Grants & Aid", CategoryGroup.CASH_AND_AID, "cash grant no repayment emergency assistance"),
    UNCLAIMED_MONEY("Unclaimed Money", CategoryGroup.CASH_AND_AID, "unclaimed property unclaimed money state treasury"),
    SETTLEMENTS("Settlements (No Proof)", CategoryGroup.CASH_AND_AID, "class action settlement no proof of purchase cash payout"),
    CASINO_BONUS_NO_CC("Bonus Cash & Gaming (No CC)", CategoryGroup.CASH_AND_AID, "no deposit bonus cash free play EPC sweepstakes redeem points for cash no credit card"),
    UTILITY_RENT("Utility & Rent Help", CategoryGroup.CASH_AND_AID, "utility bill assistance rent relief LIHEAP"),
    MONEY_AND_FINANCE("Public Benefits", CategoryGroup.CASH_AND_AID, "government benefits financial assistance program"),
    FREE_FOOD("Food & Groceries", CategoryGroup.FREE_PRODUCTS, "free groceries food pantry free meal giveaway"),
    HOUSEHOLD_FURNITURE("Furniture & Home", CategoryGroup.FREE_PRODUCTS, "free furniture couch bed household items local"),
    ELECTRONICS("Electronics & Laptops", CategoryGroup.FREE_PRODUCTS, "free laptop computer phone electronics giveaway"),
    CLOTHING_SHOES("Clothing & Shoes", CategoryGroup.FREE_PRODUCTS, "free clothes winter coat shoes closet"),
    BABY_KIDS("Baby & Kids", CategoryGroup.FREE_PRODUCTS, "free baby gear diapers formula stroller toys"),
    HEALTH_HYGIENE("Health & Hygiene", CategoryGroup.FREE_PRODUCTS, "free hygiene kit health clinic toiletries supplies"),
    TOOLS_HARDWARE("Tools & Hardware", CategoryGroup.FREE_PRODUCTS, "free tools hardware building materials wood"),
    APPLIANCES("Appliances", CategoryGroup.FREE_PRODUCTS, "free washer dryer fridge microwave appliance"),
    OFFICE_SCHOOL("Office & School", CategoryGroup.FREE_PRODUCTS, "free school supplies backpacks desk office supplies"),
    PET_SUPPLIES("Pet Supplies", CategoryGroup.FREE_PRODUCTS, "free pet food supplies shelter pantry"),
    FREE_SAMPLES("Free Samples ($0 S&H)", CategoryGroup.FREE_PRODUCTS, "free sample no shipping fee no purchase necessary"),
    LOCAL_GIVEAWAYS("Local Giveaways", CategoryGroup.FREE_PRODUCTS, "free giveaway local curb alert freecycle"),
    FREE_GAMES_REWARDS("Free Games & Giveaways", CategoryGroup.FREE_PRODUCTS, "free to play game giveaway no credit card no deposit"),
    PHYSICAL_GOODS("General Free Goods", CategoryGroup.FREE_PRODUCTS, "free item giveaway no purchase"),
    SERVICES("Free Services & Wi-Fi", CategoryGroup.SERVICES_AND_MORE, "free internet wifi legal aid repair service"),
    BOOKS_MEDIA("Books & Media", CategoryGroup.SERVICES_AND_MORE, "free books ebook audiobook library"),
    EXPERIENCES("Events & Activities", CategoryGroup.SERVICES_AND_MORE, "free museum event concert workshop admission"),
    DIGITAL_PRODUCTS("Software & Digital", CategoryGroup.SERVICES_AND_MORE, "free open source software no subscription"),
    OPPORTUNITIES("Grants & Training", CategoryGroup.SERVICES_AND_MORE, "free certification training scholarship contest")
}

enum class TriStateCondition(val label: String) {
    NO("No"),
    YES("Yes"),
    UNKNOWN("Unknown")
}

enum class AvailabilityStatus(val label: String) {
    AVAILABLE("Available"),
    LIMITED("Limited"),
    EXPIRED("Expired"),
    REMOVED("Removed"),
    CHANGED_TERMS("Terms Changed"),
    UNKNOWN("Unknown")
}

enum class RiskLevel(val label: String) {
    LOW("Low Risk"),
    MODERATE("Moderate Risk"),
    HIGH("High Risk"),
    CRITICAL("Critical / Rejected")
}

enum class ClaimStatus(val label: String) {
    SAVED("Saved"),
    PLANNING("Planning"),
    APPLIED("Applied"),
    CLAIMED("Claimed"),
    UNAVAILABLE("Unavailable")
}

enum class ScanSchedule(val label: String, val intervalHours: Long?) {
    MANUAL("Manual Only", null),
    HOURLY("Hourly", 1L),
    EVERY_6_HOURS("Every 6 Hours", 6L),
    DAILY("Daily", 24L),
    WEEKLY("Weekly", 168L)
}

enum class CrawlStrategy(val label: String) {
    BREADTH_FIRST("Breadth-First"),
    DEPTH_FIRST("Depth-First")
}

data class GateCheck(
    val id: String,
    val title: String,
    val passed: Boolean?, // null = UNKNOWN (never treated as pass)
    val evidence: String,
    val mandatory: Boolean = true
)

data class ScoreBreakdown(
    val zeroCostEligibility: Int,   // 0..100
    val sourceCredibility: Int,     // 0..100
    val evidenceCompleteness: Int,  // 0..100
    val availabilityConfidence: Int,// 0..100
    val freshnessScore: Int,        // 0..100
    val riskLevel: RiskLevel
) {
    val compositeScore: Int
        get() = ((zeroCostEligibility * 0.35) +
            (sourceCredibility * 0.20) +
            (evidenceCompleteness * 0.15) +
            (availabilityConfidence * 0.15) +
            (freshnessScore * 0.15)).toInt().coerceIn(0, 100)
}

data class EvidenceExcerpt(
    val label: String,
    val text: String,
    val sourceUrl: String,
    val capturedAtEpochMs: Long
)

data class AiAuditSummary(
    val suggestedTier: EligibilityTier,
    val confidence: Double,
    val hiddenConditionsFound: List<String>,
    val unknownConditions: List<String>,
    val misleadingPhrases: List<String>,
    val rationale: String,
    val modelUsed: String,
    val auditedAtEpochMs: Long
)

data class ResourceConditions(
    val requiresPurchase: TriStateCondition = TriStateCondition.UNKNOWN,
    val isFreeTrial: TriStateCondition = TriStateCondition.UNKNOWN,
    val requiresSubscription: TriStateCondition = TriStateCondition.UNKNOWN,
    val requiresMembershipFee: TriStateCondition = TriStateCondition.UNKNOWN,
    val requiresCreditCard: TriStateCondition = TriStateCondition.UNKNOWN,
    val requiresCoupon: TriStateCondition = TriStateCondition.UNKNOWN,
    val requiresRebate: TriStateCondition = TriStateCondition.UNKNOWN,
    val hasCashbackSpending: TriStateCondition = TriStateCondition.UNKNOWN,
    val hasShippingOrHandlingFee: TriStateCondition = TriStateCondition.UNKNOWN,
    val hasHiddenFees: TriStateCondition = TriStateCondition.UNKNOWN,
    val requiresDeposit: TriStateCondition = TriStateCondition.UNKNOWN,
    val requiresPaidUpgrade: TriStateCondition = TriStateCondition.UNKNOWN,
    val requiresBankOrCreditAccount: TriStateCondition = TriStateCondition.UNKNOWN,
    val isLoanOrRepayable: TriStateCondition = TriStateCondition.UNKNOWN,
    val requiresLocalPickup: TriStateCondition = TriStateCondition.UNKNOWN,
    val nonfinancialEligibility: List<String> = emptyList()
)

data class ResourceItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val category: ResourceCategory,
    val subcategory: String,
    val originalUrl: String,
    val canonicalUrl: String,
    val directClaimUrl: String,
    val termsUrl: String?,
    val sourceWebsite: String,
    val provider: String,
    val location: String,
    val geographicRestrictions: String,
    val isOnlineAccess: Boolean,
    val isDeliveryAvailable: Boolean,
    val availability: AvailabilityStatus,
    val quantityLimitations: String,
    val eligibilitySummary: String,
    val explanation: String,
    val expirationDateEpochMs: Long?,
    val publicationDateEpochMs: Long?,
    val discoveredAtEpochMs: Long,
    val lastVerifiedAtEpochMs: Long,
    val contactInfo: String,
    val imageUrl: String?,
    val contentFingerprint: String,
    val tier: EligibilityTier,
    val conditions: ResourceConditions,
    val scores: ScoreBreakdown,
    val gateChecks: List<GateCheck>,
    val evidenceExcerpts: List<EvidenceExcerpt>,
    val alternateSources: List<String> = emptyList(),
    val aiAudit: AiAuditSummary? = null,
    val isTestFixture: Boolean = false
) {
    val qualifiesForPrimary: Boolean
        get() = tier.qualifiesPrimary &&
            availability != AvailabilityStatus.EXPIRED &&
            availability != AvailabilityStatus.REMOVED &&
            availability != AvailabilityStatus.CHANGED_TERMS &&
            gateChecks.filter { it.mandatory }.all { it.passed == true }
}

data class SavedEntry(
    val resourceId: String,
    val collectionName: String = "General",
    val notes: String = "",
    val status: ClaimStatus = ClaimStatus.SAVED,
    val savedAtEpochMs: Long = System.currentTimeMillis()
)

data class ConnectorConfig(
    val id: String,
    val name: String,
    val type: String, // RSS, SITEMAP, PUBLIC_API, DIRECTORY, CUSTOM_URL
    val seedUrl: String,
    val defaultCategory: ResourceCategory,
    val trustScore: Int, // 0..100
    val enabled: Boolean = true,
    val requiresApiKey: Boolean = false,
    val apiKeyPresent: Boolean = false,
    val description: String,
    val lastSuccessAtEpochMs: Long? = null,
    val lastError: String? = null,
    val itemsDiscovered: Int = 0
)

data class CrawlLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampEpochMs: Long = System.currentTimeMillis(),
    val level: String, // INFO, WARN, ERROR, RATE_LIMIT, ROBOTS
    val domain: String,
    val url: String,
    val message: String
)

data class CrawlProgressState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val currentDomain: String = "",
    val currentUrl: String = "",
    val pagesProcessed: Int = 0,
    val pagesQueued: Int = 0,
    val newDiscoveries: Int = 0,
    val duplicatesConsolidated: Int = 0,
    val rejectedCount: Int = 0,
    val errorCount: Int = 0,
    val rateLimitEvents: Int = 0,
    val robotsBlockedEvents: Int = 0,
    val lastScanEpochMs: Long? = null,
    val statusMessage: String = "Idle"
)

data class LocationFilter(
    val country: String = "",
    val state: String = "",
    val city: String = "",
    val postalCode: String = "",
    val radiusMiles: Int = 25,
    val includeOnline: Boolean = true,
    val includeNationwide: Boolean = true,
    val localPickupOnly: Boolean = false
) {
    val isActive: Boolean
        get() = country.isNotBlank() || state.isNotBlank() || city.isNotBlank() ||
            postalCode.isNotBlank() || localPickupOnly
}

data class SearchFilters(
    val verifiedOnly: Boolean = false,
    val unconditionallyFreeOnly: Boolean = false,
    val noPurchaseRequired: Boolean = false,
    val noSubscription: Boolean = false,
    val noMembershipFee: Boolean = false,
    val noCoupon: Boolean = false,
    val noRebate: Boolean = false,
    val noShippingFees: Boolean = false,
    val onlineAccessOnly: Boolean = false,
    val localPickupOnly: Boolean = false,
    val recentlyDiscoveredOnly: Boolean = false,
    val categories: Set<ResourceCategory> = emptySet(),
    val tiers: Set<EligibilityTier> = emptySet(),
    val location: LocationFilter = LocationFilter()
)

data class SavedSearch(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val queryText: String,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class NotificationPreferences(
    val enabled: Boolean = false,
    val newQualifyingOffers: Boolean = true,
    val localResources: Boolean = true,
    val financialAssistance: Boolean = true,
    val expiringOpportunities: Boolean = true,
    val termsChanges: Boolean = true,
    val savedUnavailable: Boolean = true
)

data class DiagnosticsSnapshot(
    val totalResources: Int = 0,
    val verifiedCount: Int = 0,
    val tierACount: Int = 0,
    val tierBCount: Int = 0,
    val tierCCount: Int = 0,
    val tierDCount: Int = 0,
    val tierECount: Int = 0,
    val tierFCount: Int = 0,
    val queuedUrls: Int = 0,
    val failedUrls: Int = 0,
    val databaseSizeBytes: Long = 0L,
    val memoryUsedMb: Int = 0,
    val memoryMaxMb: Int = 0,
    val networkConnected: Boolean = true,
    val activeConnectors: Int = 0,
    val totalConnectors: Int = 0
)

data class TestSuiteResult(
    val testName: String,
    val category: String,
    val passed: Boolean,
    val detail: String
)

data class UrlPreset(
    val label: String,
    val url: String,
    val type: String, // RSS, DIRECTORY, SITEMAP
    val category: ResourceCategory,
    val description: String
)

data class ProductWish(
    val id: String = UUID.randomUUID().toString(),
    val query: String,
    val category: ResourceCategory? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class HuntTipResult(
    val query: String,
    val suggestedKeywords: List<String>,
    val bestPlacesToCheck: List<String>,
    val redFlagsToAvoid: List<String>,
    val modelUsed: String
)
