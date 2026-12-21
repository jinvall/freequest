package com.example.freequest.extraction

import com.example.freequest.core.model.AvailabilityStatus
import com.example.freequest.core.model.EvidenceExcerpt
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ResourceConditions
import com.example.freequest.core.model.TriStateCondition
import com.example.freequest.core.util.HashUtil
import com.example.freequest.crawler.UrlCanonicalizer
import com.example.freequest.scraper.FeedEntry
import com.example.freequest.scraper.ParsedPage
import java.util.Locale

data class ExtractedCandidate(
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
    val contactInfo: String,
    val imageUrl: String?,
    val contentFingerprint: String,
    val conditions: ResourceConditions,
    val evidenceExcerpts: List<EvidenceExcerpt>,
    val combinedTextForAudit: String
)

/**
 * Extracts structured fields and zero-cost conditions conservatively from parsed pages
 * or feed entries. Unknown conditions ALWAYS remain UNKNOWN (never assumed free).
 */
object ContentExtractor {

    fun extractFromPage(
        page: ParsedPage,
        defaultCategory: ResourceCategory = ResourceCategory.DIGITAL_PRODUCTS,
        nowMs: Long = System.currentTimeMillis()
    ): ExtractedCandidate {
        val text = buildString {
            append(page.title)
            append(". ")
            append(page.description)
            append(". ")
            append(page.bodyText.take(4000))
            if (page.jsonLdBlocks.isNotEmpty()) {
                append(" ")
                append(page.jsonLdBlocks.joinToString(" ").take(1200))
            }
        }
        val canonical = UrlCanonicalizer.canonicalize(page.canonicalUrl ?: page.url) ?: page.url
        val domain = UrlCanonicalizer.extractDomain(canonical)
        val conditions = inferConditions(text, page.jsonLdBlocks)
        val category = inferCategory(text, defaultCategory)
        val availability = inferAvailability(text)
        val excerpts = buildExcerpts(text, page.url, nowMs)

        return ExtractedCandidate(
            title = page.title.ifBlank { domain },
            description = page.description.ifBlank { page.bodyText.take(280) },
            category = category,
            subcategory = inferSubcategory(text, category),
            originalUrl = page.url,
            canonicalUrl = canonical,
            directClaimUrl = canonical,
            termsUrl = page.termsUrl,
            sourceWebsite = domain,
            provider = page.authorOrProvider.ifBlank { domain },
            location = inferLocation(text),
            geographicRestrictions = inferGeoRestrictions(text),
            isOnlineAccess = isOnlineText(text, category),
            isDeliveryAvailable = text.contains("free shipping", ignoreCase = true) ||
                text.contains("delivered to", ignoreCase = true),
            availability = availability,
            quantityLimitations = inferQuantityLimit(text),
            contactInfo = inferContact(text),
            imageUrl = page.imageUrl,
            contentFingerprint = HashUtil.sha256(
                HashUtil.normalizeForFingerprint("${page.title} ${page.description} ${page.bodyText.take(600)}")
            ),
            conditions = conditions,
            evidenceExcerpts = excerpts,
            combinedTextForAudit = text
        )
    }

    fun extractFromFeedEntry(
        entry: FeedEntry,
        sourceFeedUrl: String,
        feedProvider: String,
        defaultCategory: ResourceCategory,
        nowMs: Long = System.currentTimeMillis()
    ): ExtractedCandidate {
        val text = "${entry.title}. ${entry.description} ${entry.categories.joinToString(", ")}"
        val canonical = UrlCanonicalizer.canonicalize(entry.link) ?: entry.link
        val domain = UrlCanonicalizer.extractDomain(canonical)
        val conditions = inferConditions(text, emptyList())
        val category = inferCategory(text, defaultCategory)

        return ExtractedCandidate(
            title = entry.title.ifBlank { domain },
            description = entry.description.ifBlank { "Discovered from $feedProvider" }.take(380),
            category = category,
            subcategory = entry.categories.firstOrNull() ?: inferSubcategory(text, category),
            originalUrl = entry.link,
            canonicalUrl = canonical,
            directClaimUrl = canonical,
            termsUrl = null,
            sourceWebsite = domain,
            provider = entry.author.ifBlank { feedProvider.ifBlank { domain } },
            location = inferLocation(text),
            geographicRestrictions = inferGeoRestrictions(text),
            isOnlineAccess = isOnlineText(text, category),
            isDeliveryAvailable = false,
            availability = inferAvailability(text),
            quantityLimitations = inferQuantityLimit(text),
            contactInfo = inferContact(text),
            imageUrl = entry.imageUrl,
            contentFingerprint = HashUtil.sha256(
                HashUtil.normalizeForFingerprint("${entry.title} ${entry.description}")
            ),
            conditions = conditions,
            evidenceExcerpts = buildExcerpts(text, sourceFeedUrl, nowMs),
            combinedTextForAudit = text
        )
    }

    fun inferConditions(text: String, jsonLd: List<String>): ResourceConditions {
        val lower = text.lowercase(Locale.ROOT)
        val ldLower = jsonLd.joinToString(" ").lowercase(Locale.ROOT)

        fun yesIf(vararg patterns: String): Boolean = patterns.any { Regex(it).containsMatchIn(lower) }
        val lowerNoNegated = lower
            .replace(Regex("\\bno\\s+purchase\\s+(?:necessary|required)\\b"), " ")
            .replace(Regex("\\bwithout\\s+(?:a\\s+)?purchase\\b"), " ")
            .replace(Regex("\\bno\\s+trial\\b"), " ")
            .replace(Regex("\\bnot\\s+a\\s+trial\\b"), " ")
            .replace(Regex("\\bno\\s+subscription(?:\\s+required)?\\b"), " ")
            .replace(Regex("\\bwithout\\s+subscription\\b"), " ")
            .replace(Regex("\\bno\\s+membership\\s+(?:required|fee)\\b"), " ")
            .replace(Regex("\\bno\\s+credit\\s+card(?:\\s+required)?\\b"), " ")
            .replace(Regex("\\bno\\s+card\\s+required\\b"), " ")
            .replace(Regex("\\bno\\s+payment\\s+(?:method|info|required)\\b"), " ")
            .replace(Regex("\\bno\\s+coupon(?:\\s+code|\\s+required)?\\b"), " ")
            .replace(Regex("\\bno\\s+promo\\s+code(?:\\s+required)?\\b"), " ")
            .replace(Regex("\\bno\\s+rebate(?:\\s+required)?\\b"), " ")
            .replace(Regex("\\bno\\s+cashback\\b"), " ")
            .replace(Regex("\\bno\\s+shipping\\s+(?:fee|cost|charge|and\\s+handling)\\b"), " ")
            .replace(Regex("\\bno\\s+hidden\\s+fees?\\b"), " ")
            .replace(Regex("\\bno\\s+processing\\s+fees?\\b"), " ")
            .replace(Regex("\\bno\\s+fees?\\b"), " ")
            .replace(Regex("\\bno\\s+deposit(?:\\s+required)?\\b"), " ")
            .replace(Regex("\\bno\\s+paid\\s+upgrade\\b"), " ")
            .replace(Regex("\\bno\\s+bank\\s+account\\b"), " ")
            .replace(Regex("\\bno\\s+repayment(?:\\s+required)?\\b"), " ")
            .replace(Regex("\\bdoes\\s+not\\s+require\\s+repayment\\b"), " ")

        fun triState(yesPatterns: Array<String>, noPatterns: Array<String>): TriStateCondition = when {
            yesPatterns.any { Regex(it).containsMatchIn(lowerNoNegated) } -> TriStateCondition.YES
            noPatterns.any { Regex(it).containsMatchIn(lower) } -> TriStateCondition.NO
            else -> TriStateCondition.UNKNOWN
        }

        val jsonLdZeroPrice = Regex("\"price\"\\s*:\\s*\"?0(?:\\.0+)?\"?").containsMatchIn(ldLower) &&
            !Regex("\"price\"\\s*:\\s*\"?[1-9]").containsMatchIn(ldLower)

        val explicitFreePhrase = yesIf(
            "\\b100%\\s+free\\b",
            "\\bcompletely\\s+free\\b",
            "\\bfree\\s+of\\s+charge\\b",
            "\\bno\\s+cost\\b",
            "\\bpublic\\s+domain\\b",
            "\\bopen[-\\s]?source\\b",
            "\\bcc0\\b",
            "\\bmit\\s+license\\b",
            "\\bgpl\\b",
            "\\bapache\\s+2\\.0\\b",
            "\\b\\$0(?:\\.00)?\\b",
            "\\bfree\\s+forever\\b"
        ) || jsonLdZeroPrice

        val noWord = if (explicitFreePhrase) arrayOf(".*") else emptyArray()

        val requiresPurchase = triState(
            yesPatterns = arrayOf(
                "\\bpurchase\\s+required\\b",
                "\\bwith\\s+(?:any\\s+)?purchase\\b",
                "\\bbuy\\s+one\\b",
                "\\bbogo\\b",
                "\\bwhen\\s+you\\s+buy\\b",
                "\\bminimum\\s+(?:spend|purchase|order)\\b",
                "\\bpaid\\s+product\\b",
                "\\bprice\\s*[:\\-]\\s*\\$[1-9]"
            ),
            noPatterns = arrayOf(
                "\\bno\\s+purchase\\s+(?:necessary|required)\\b",
                "\\bwithout\\s+(?:a\\s+)?purchase\\b"
            ) + noWord
        )

        val isFreeTrial = triState(
            yesPatterns = arrayOf(
                "\\bfree\\s+trial\\b",
                "\\b\\d+[-\\s]?day\\s+(?:free\\s+)?trial\\b",
                "\\btrial\\s+period\\b",
                "\\bthen\\s+\\$\\d+",
                "\\bafter\\s+trial\\b",
                "\\bauto[-\\s]?renew\\b"
            ),
            noPatterns = arrayOf(
                "\\bno\\s+trial\\b",
                "\\bnot\\s+a\\s+trial\\b",
                "\\bpermanent(?:ly)?\\s+free\\b",
                "\\bfree\\s+forever\\b"
            ) + noWord
        )

        val requiresSubscription = triState(
            yesPatterns = arrayOf(
                "\\bsubscription\\s+required\\b",
                "\\bmonthly\\s+plan\\b",
                "\\bper\\s+month\\b",
                "\\b/mo\\b",
                "\\b/year\\b",
                "\\bannual\\s+subscription\\b",
                "\\brecurring\\s+(?:billing|charge|fee)\\b",
                "\\bsubscribe\\s+to\\s+unlock\\b"
            ),
            noPatterns = arrayOf(
                "\\bno\\s+subscription\\b",
                "\\bwithout\\s+subscription\\b",
                "\\bone[-\\s]?time\\s+free\\b",
                "\\bpermanent\\s+free\\s+access\\b"
            ) + noWord
        )

        val requiresMembershipFee = triState(
            yesPatterns = arrayOf(
                "\\bpaid\\s+membership\\b",
                "\\bmembership\\s+fee\\b",
                "\\bmembers[-\\s]?only\\s+paid\\b",
                "\\bprime\\s+required\\b",
                "\\bpro\\s+membership\\s+required\\b"
            ),
            noPatterns = arrayOf(
                "\\bno\\s+membership\\s+(?:required|fee)\\b",
                "\\bfree\\s+membership\\b"
            ) + noWord
        )

        val requiresCreditCard = triState(
            yesPatterns = arrayOf(
                "\\bcredit\\s+card\\s+required\\b",
                "\\bcard\\s+required\\b",
                "\\bpayment\\s+method\\s+required\\b",
                "\\benter\\s+payment\\b",
                "\\bbilling\\s+info(?:rmation)?\\s+required\\b",
                "\\bcredit\\s+card\\s+offer\\b",
                "\\bsign[-\\s]?up\\s+bonus\\s+card\\b"
            ),
            noPatterns = arrayOf(
                "\\bno\\s+credit\\s+card\\b",
                "\\bno\\s+card\\s+required\\b",
                "\\bno\\s+payment\\s+(?:method|info|required)\\b"
            ) + noWord
        )

        val requiresCoupon = triState(
            yesPatterns = arrayOf(
                "\\bcoupon\\s+(?:code|required)\\b",
                "\\bpromo\\s+code\\s+required\\b",
                "\\buse\\s+code\\b",
                "\\bdiscount\\s+code\\b",
                "\\bvoucher\\s+required\\b"
            ),
            noPatterns = arrayOf("\\bno\\s+coupon\\b", "\\bno\\s+promo\\s+code\\b") + noWord
        )

        val requiresRebate = triState(
            yesPatterns = arrayOf(
                "\\bmail[-\\s]?in\\s+rebate\\b",
                "\\bafter\\s+rebate\\b",
                "\\brebate\\s+required\\b",
                "\\breimbursement\\s+after\\s+purchase\\b",
                "\\brefund[-\\s]?after[-\\s]?purchase\\b"
            ),
            noPatterns = arrayOf("\\bno\\s+rebate\\b") + noWord
        )

        val hasCashbackSpending = triState(
            yesPatterns = arrayOf(
                "\\bcashback\\b",
                "\\bcash\\s+back\\s+when\\s+you\\s+spend\\b",
                "\\bspend\\s+\\$\\d+\\s+get\\b"
            ),
            noPatterns = arrayOf("\\bno\\s+cashback\\b") + noWord
        )

        val hasShippingFee = triState(
            yesPatterns = arrayOf(
                "\\bjust\\s+pay\\s+(?:s\\s*&\\s*h|shipping)\\b",
                "\\bplus\\s+shipping\\b",
                "\\bshipping\\s+(?:and\\s+handling\\s+)?fee\\b",
                "\\bshipping\\s*[:\\-]\\s*\\$[1-9]",
                "\\bhandling\\s+(?:fee|charge)\\b",
                "\\bprocessing\\s+fee\\b",
                "\\bpay\\s+shipping\\b"
            ),
            noPatterns = arrayOf(
                "\\bfree\\s+shipping\\b",
                "\\bno\\s+shipping\\s+(?:fee|cost|charge)\\b",
                "\\bno\\s+fees?\\b",
                "\\binstant\\s+download\\b",
                "\\bdigital\\s+download\\b",
                "\\bonline\\s+access\\b",
                "\\bpublic\\s+domain\\b",
                "\\be[-\\s]?book\\b",
                "\\bopen[-\\s]?source\\b",
                "\\bgrant\\b",
                "\\butility\\s+assistance\\b",
                "\\brent\\s+assistance\\b",
                "\\bcash\\s+assistance\\b",
                "\\bsoftware\\b",
                "\\bcourse\\b"
            )
        )

        val hasHiddenFees = triState(
            yesPatterns = arrayOf(
                "\\bhidden\\s+fees?\\b",
                "\\badministrative\\s+fee\\b",
                "\\bactivation\\s+fee\\b",
                "\\bservice\\s+charge\\s+applies\\b",
                "\\bconvenience\\s+fee\\b",
                "\\bapplication\\s+fee\\s*[:\\-]?\\s*\\$"
            ),
            noPatterns = arrayOf("\\bno\\s+hidden\\s+fees?\\b", "\\bno\\s+fees?\\b") + noWord
        )

        val requiresDeposit = triState(
            yesPatterns = arrayOf(
                "\\bdeposit\\s+required\\b",
                "\\brefundable\\s+deposit\\b",
                "\\bsecurity\\s+deposit\\b"
            ),
            noPatterns = arrayOf("\\bno\\s+deposit\\b") + noWord
        )

        val requiresPaidUpgrade = triState(
            yesPatterns = arrayOf(
                "\\bpaid\\s+upgrade\\s+required\\b",
                "\\bupgrade\\s+to\\s+pro\\s+to\\s+(?:export|save|claim)\\b",
                "\\bunlock\\s+full\\s+version\\s+for\\b"
            ),
            noPatterns = arrayOf("\\bno\\s+paid\\s+upgrade\\b") + noWord
        )

        val requiresBank = triState(
            yesPatterns = arrayOf(
                "\\bbank\\s+account\\s+required\\b",
                "\\bopen\\s+a\\s+(?:checking|savings)\\s+account\\b",
                "\\bdirect\\s+deposit\\s+required\\b"
            ),
            noPatterns = arrayOf("\\bno\\s+bank\\s+account\\b") + noWord
        )

        val isLoan = triState(
            yesPatterns = arrayOf(
                "\\bloan\\b",
                "\\brepayment\\s+required\\b",
                "\\bmust\\s+be\\s+repaid\\b",
                "\\bapr\\b",
                "\\binterest\\s+rate\\b",
                "\\bpayday\\s+advance\\b"
            ),
            noPatterns = arrayOf(
                "\\bno\\s+repayment\\b",
                "\\bdoes\\s+not\\s+require\\s+repayment\\b",
                "\\bgrant\\b",
                "\\bnon[-\\s]?repayable\\b"
            ) + noWord
        )

        val requiresPickup = triState(
            yesPatterns = arrayOf(
                "\\blocal\\s+pickup\\b",
                "\\bpick[-\\s]?up\\s+only\\b",
                "\\bin[-\\s]?person\\s+pickup\\b"
            ),
            noPatterns = arrayOf("\\bonline\\b", "\\bdownload\\b", "\\bdigital\\b")
        )

        val nonfinancial = mutableListOf<String>()
        if (yesIf("\\bresiden(?:t|cy)\\b")) nonfinancial.add("Residency requirement")
        if (yesIf("\\bincome[-\\s]?(?:based|eligible|qualif|limit)\\b", "\\blow[-\\s]?income\\b")) {
            nonfinancial.add("Income eligibility")
        }
        if (yesIf("\\bage\\s+(?:requirement|\\d+\\+)", "\\bseniors?\\b", "\\bstudents?\\b")) {
            nonfinancial.add("Age / status eligibility")
        }
        if (yesIf("\\bapplication\\s+(?:required|approval)\\b", "\\bmust\\s+apply\\b")) {
            nonfinancial.add("Application approval required")
        }
        if (yesIf("\\blimited\\s+(?:availability|quantity|supply)\\b", "\\bwhile\\s+supplies\\s+last\\b")) {
            nonfinancial.add("Limited availability")
        }
        if (yesIf("\\bone\\s+per\\s+household\\b", "\\blimit\\s+one\\b")) {
            nonfinancial.add("One per household")
        }
        if (yesIf("\\battend(?:ance)?\\s+required\\b", "\\bin[-\\s]?person\\s+event\\b")) {
            nonfinancial.add("Event attendance required")
        }
        if (yesIf("\\bu\\.s\\.\\s+only\\b", "\\bus\\s+residents\\b", "\\bstate\\s+residents\\b")) {
            nonfinancial.add("Geographic restriction")
        }

        return ResourceConditions(
            requiresPurchase = requiresPurchase,
            isFreeTrial = isFreeTrial,
            requiresSubscription = requiresSubscription,
            requiresMembershipFee = requiresMembershipFee,
            requiresCreditCard = requiresCreditCard,
            requiresCoupon = requiresCoupon,
            requiresRebate = requiresRebate,
            hasCashbackSpending = hasCashbackSpending,
            hasShippingOrHandlingFee = hasShippingFee,
            hasHiddenFees = hasHiddenFees,
            requiresDeposit = requiresDeposit,
            requiresPaidUpgrade = requiresPaidUpgrade,
            requiresBankOrCreditAccount = requiresBank,
            isLoanOrRepayable = isLoan,
            requiresLocalPickup = requiresPickup,
            nonfinancialEligibility = nonfinancial
        )
    }

    private fun inferCategory(text: String, fallback: ResourceCategory): ResourceCategory {
        val l = text.lowercase(Locale.ROOT)
        return when {
            Regex("\\b(unclaimed\\s+(?:money|property|funds|cash|check)|missingmoney|lost\\s+property|treasury\\s+unclaimed)\\b").containsMatchIn(l) ->
                ResourceCategory.UNCLAIMED_MONEY
            Regex("\\b(class\\s+action|settlement|payout\\s+claim|no\\s+proof\\s+of\\s+purchase|claim\\s+form\\s+deadline)\\b").containsMatchIn(l) ->
                ResourceCategory.SETTLEMENTS
            Regex("\\b(utility\\s+(?:assistance|bill|relief)|liheap|rent\\s+(?:assistance|relief)|eviction|heating\\s+bill|electric\\s+bill|energy\\s+assistance)\\b").containsMatchIn(l) ->
                ResourceCategory.UTILITY_RENT
            Regex("\\b(cash\\s+grant|direct\\s+cash|emergency\\s+(?:fund|grant|cash)|cash\\s+assistance|financial\\s+aid|grant\\s+program|no\\s+repayment)\\b").containsMatchIn(l) ->
                ResourceCategory.CASH_GRANTS
            Regex("\\b(benefit\\s+program|snap|tanf|wic|medicaid|public\\s+benefit|government\\s+assistance)\\b").containsMatchIn(l) ->
                ResourceCategory.MONEY_AND_FINANCE
            Regex("\\b(baby|diaper|formula|stroller|crib|infant|toddler|kids\\s+toy|car\\s+seat)\\b").containsMatchIn(l) ->
                ResourceCategory.BABY_KIDS
            Regex("\\b(pet\\s+food|dog\\s+food|cat\\s+food|litter|pet\\s+suppl)\\b").containsMatchIn(l) ->
                ResourceCategory.PET_SUPPLIES
            Regex("\\b(food\\s+pantry|grocer|free\\s+meal|free\\s+food|restaurant\\s+giveaway|pizza|burger|coffee|snack|lunch|dinner)\\b").containsMatchIn(l) ->
                ResourceCategory.FREE_FOOD
            Regex("\\b(laptop|chromebook|desktop|computer|monitor|keyboard|phone|tablet|headphones|electronics)\\b").containsMatchIn(l) ->
                ResourceCategory.ELECTRONICS
            Regex("\\b(washer|dryer|fridge|refrigerator|microwave|stove|oven|dishwasher|air\\s+conditioner|appliance)\\b").containsMatchIn(l) ->
                ResourceCategory.APPLIANCES
            Regex("\\b(couch|sofa|mattress|bed\\s+frame|dresser|table|chair|desk|bookshelf|furniture|lamp)\\b").containsMatchIn(l) ->
                ResourceCategory.HOUSEHOLD_FURNITURE
            Regex("\\b(clothing|clothes|jacket|winter\\s+coat|shoes|sneakers|boots|shirt|dress|apparel|t-shirt|hoodie)\\b").containsMatchIn(l) ->
                ResourceCategory.CLOTHING_SHOES
            Regex("\\b(hygiene|toiletries|toothpaste|soap|shampoo|deodorant|sanitary|first\\s+aid|vitamin|sample\\s+pack)\\b").containsMatchIn(l) ->
                ResourceCategory.HEALTH_HYGIENE
            Regex("\\b(drill|wrench|hammer|saw|tools|lumber|paint|building\\s+material|hardware|gardening)\\b").containsMatchIn(l) ->
                ResourceCategory.TOOLS_HARDWARE
            Regex("\\b(backpack|school\\s+suppl|notebook|pen|pencil|office\\s+suppl|printer\\s+paper)\\b").containsMatchIn(l) ->
                ResourceCategory.OFFICE_SCHOOL
            Regex("\\b(free\\s+sample|mail[-\\s]?in\\s+sample|freebie|try\\s+it\\s+free|free\\s+pack)\\b").containsMatchIn(l) ->
                ResourceCategory.FREE_SAMPLES
            Regex("\\b(curb\\s+alert|freecycle|buy\\s+nothing|local\\s+giveaway|free\\s+pickup)\\b").containsMatchIn(l) ->
                ResourceCategory.LOCAL_GIVEAWAYS
            Regex("\\b(internet\\s+access|wifi|wi-fi|legal\\s+aid|healthcare|clinic|transport|repair\\s+cafe|nonprofit\\s+service)\\b").containsMatchIn(l) ->
                ResourceCategory.SERVICES
            Regex("\\b(concert|museum|workshop|festival|community\\s+event|admission|webinar)\\b").containsMatchIn(l) ->
                ResourceCategory.EXPERIENCES
            Regex("\\b(ebook|e-book|audiobook|public\\s+domain\\s+book|gutenberg|library\\s+card)\\b").containsMatchIn(l) ->
                ResourceCategory.BOOKS_MEDIA
            Regex("\\b(no[-\\s]?deposit\\s+bonus|welcome\\s+bonus\\s+cash|intro\\s+bonus|sweepstakes\\s+casino|social\\s+casino|sweeps\\s+coins|redeem\\s+points\\s+for\\s+cash|casino\\s+slots|online\\s+casino|free\\s+bonus\\s+cash|bonus\\s+epc)\\b").containsMatchIn(l) ->
                ResourceCategory.CASINO_BONUS_NO_CC
            Regex("\\b(certif|scholarship|contest|sweepstakes|research\\s+study|fellowship|training\\s+program)\\b").containsMatchIn(l) ->
                ResourceCategory.OPPORTUNITIES
            Regex("\\b(free[-\\s]?to[-\\s]?play|free\\s+game|game\\s+giveaway|free\\s+to\\s+keep|indie\\s+game|steam\\s+free|epic\\s+games\\s+free|itch\\.io)\\b").containsMatchIn(l) &&
                !Regex("\\b(casino|slots|roulette|blackjack|poker|sports\\s+bet|wager)\\b").containsMatchIn(l) ->
                ResourceCategory.FREE_GAMES_REWARDS
            Regex("\\b(open[-\\s]?source\\s+software|github|api|cloud\\s+tier|font|template)\\b").containsMatchIn(l) ->
                ResourceCategory.DIGITAL_PRODUCTS
            else -> fallback
        }
    }

    private fun inferSubcategory(text: String, category: ResourceCategory): String {
        val l = text.lowercase(Locale.ROOT)
        return when (category) {
            ResourceCategory.CASH_GRANTS -> "Direct Cash Grant"
            ResourceCategory.UNCLAIMED_MONEY -> "Unclaimed Property"
            ResourceCategory.SETTLEMENTS -> if ("no proof" in l) "No-Proof Cash Payout" else "Class-Action Settlement"
            ResourceCategory.CASINO_BONUS_NO_CC -> if ("redeem" in l || "points" in l) "Points-to-Cash Gaming" else "No-Deposit Bonus / EPC"
            ResourceCategory.UTILITY_RENT -> if ("rent" in l) "Rent Relief" else "Utility Bill Aid"
            ResourceCategory.MONEY_AND_FINANCE -> "Public Benefit Program"
            ResourceCategory.FREE_FOOD -> if ("pantry" in l) "Food Pantry" else "Free Meal / Groceries"
            ResourceCategory.HOUSEHOLD_FURNITURE -> "Furniture & Decor"
            ResourceCategory.ELECTRONICS -> "Tech & Devices"
            ResourceCategory.CLOTHING_SHOES -> "Apparel & Footwear"
            ResourceCategory.BABY_KIDS -> "Baby & Family Gear"
            ResourceCategory.HEALTH_HYGIENE -> "Wellness & Hygiene"
            ResourceCategory.TOOLS_HARDWARE -> "Tools & Materials"
            ResourceCategory.APPLIANCES -> "Home Appliances"
            ResourceCategory.OFFICE_SCHOOL -> "School & Office"
            ResourceCategory.PET_SUPPLIES -> "Pet Care"
            ResourceCategory.FREE_SAMPLES -> "Mail-In Free Sample"
            ResourceCategory.LOCAL_GIVEAWAYS -> "Community Giveaway"
            ResourceCategory.FREE_GAMES_REWARDS -> "Free-to-Play / Game Giveaway"
            ResourceCategory.PHYSICAL_GOODS -> "Free Item"
            ResourceCategory.SERVICES -> "Public & Nonprofit Service"
            ResourceCategory.BOOKS_MEDIA -> "Free Books & Media"
            ResourceCategory.EXPERIENCES -> "Events & Workshops"
            ResourceCategory.OPPORTUNITIES -> "Training & Contests"
            ResourceCategory.DIGITAL_PRODUCTS -> "Open-Source / Digital"
        }
    }

    private fun inferAvailability(text: String): AvailabilityStatus {
        val l = text.lowercase(Locale.ROOT)
        return when {
            Regex("\\b(expired|offer\\s+ended|no\\s+longer\\s+available|closed\\s+permanently|sold\\s+out|out\\s+of\\s+stock)\\b").containsMatchIn(l) ->
                AvailabilityStatus.EXPIRED
            Regex("\\b(limited\\s+supply|while\\s+supplies\\s+last|few\\s+left|limited\\s+spots)\\b").containsMatchIn(l) ->
                AvailabilityStatus.LIMITED
            Regex("\\b(available\\s+now|download\\s+now|open\\s+enrollment|currently\\s+available|free\\s+download|accepting\\s+applications)\\b").containsMatchIn(l) ->
                AvailabilityStatus.AVAILABLE
            else -> AvailabilityStatus.UNKNOWN
        }
    }

    private fun inferLocation(text: String): String {
        val l = text.lowercase(Locale.ROOT)
        return when {
            "worldwide" in l || "global" in l || "online" in l || "digital download" in l || "open source" in l -> "Online / Global"
            "nationwide" in l || "united states" in l || "u.s." in l -> "United States (Nationwide)"
            else -> "Unknown"
        }
    }

    private fun inferGeoRestrictions(text: String): String {
        val l = text.lowercase(Locale.ROOT)
        return when {
            "u.s. only" in l || "us residents only" in l -> "U.S. residents only"
            "state residents" in l -> "State residency required"
            "local pickup" in l -> "Local pickup area"
            "worldwide" in l || "global" in l || "public domain" in l -> "None disclosed"
            else -> "UNKNOWN"
        }
    }

    private fun isOnlineText(text: String, category: ResourceCategory): Boolean {
        if (category == ResourceCategory.DIGITAL_PRODUCTS ||
            category == ResourceCategory.FREE_GAMES_REWARDS ||
            category == ResourceCategory.CASINO_BONUS_NO_CC
        ) return true
        val l = text.lowercase(Locale.ROOT)
        return "online" in l || "download" in l || "webinar" in l || "website" in l || "virtual" in l
    }

    private fun inferQuantityLimit(text: String): String {
        val match = Regex("(limit\\s+\\w+\\s+per\\s+(?:household|person|customer)|while\\s+supplies\\s+last)", RegexOption.IGNORE_CASE)
            .find(text)
        return match?.value ?: "Unknown"
    }

    private fun inferContact(text: String): String {
        val email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(text)?.value
        return email ?: "Unknown"
    }

    private fun buildExcerpts(text: String, sourceUrl: String, nowMs: Long): List<EvidenceExcerpt> {
        val keywords = listOf(
            "free", "no cost", "$0", "no purchase", "trial", "subscription",
            "shipping", "rebate", "coupon", "eligibility", "grant", "loan", "public domain", "open source"
        )
        val sentences = text.split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length in 20..280 }

        val matched = sentences.filter { s ->
            val l = s.lowercase(Locale.ROOT)
            keywords.any { it in l }
        }.distinct().take(4)

        val fallback = if (matched.isEmpty()) sentences.take(2) else matched
        return fallback.mapIndexed { idx, excerpt ->
            EvidenceExcerpt(
                label = "Evidence #${idx + 1}",
                text = excerpt,
                sourceUrl = sourceUrl,
                capturedAtEpochMs = nowMs
            )
        }
    }
}
