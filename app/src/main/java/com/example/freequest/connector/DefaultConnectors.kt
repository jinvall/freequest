package com.example.freequest.connector

import com.example.freequest.core.model.ConnectorConfig
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.UrlPreset

/**
 * Curated real, public, zero-API-key connectors focused on genuinely
 * FREE PHYSICAL PRODUCTS, GIVEAWAYS, FREE SAMPLES, CASH GRANTS,
 * UNCLAIMED MONEY, UTILITY/RENT AID, AND NO-PROOF SETTLEMENTS.
 * No developer news feeds or subscription promos are enabled by default.
 */
object DefaultConnectors {
    val initial: List<ConnectorConfig> = listOf(
        ConnectorConfig(
            id = "conn_reddit_freebies",
            name = "r/freebies Giveaways (RSS)",
            type = "RSS",
            seedUrl = "https://www.reddit.com/r/freebies/.rss",
            defaultCategory = ResourceCategory.FREE_SAMPLES,
            trustScore = 76,
            enabled = true,
            requiresApiKey = false,
            description = "Community-vetted free physical product samples, mail-ins, and giveaways."
        ),
        ConnectorConfig(
            id = "conn_reddit_freefood",
            name = "r/FreeFood Deals & Pantry (RSS)",
            type = "RSS",
            seedUrl = "https://www.reddit.com/r/FreeFood/.rss",
            defaultCategory = ResourceCategory.FREE_FOOD,
            trustScore = 74,
            enabled = true,
            requiresApiKey = false,
            description = "Live free meals, grocery drops, and zero-cost food giveaways."
        ),
        ConnectorConfig(
            id = "conn_hunt4freebies",
            name = "Hunt4Freebies Samples (RSS)",
            type = "RSS",
            seedUrl = "https://www.hunt4freebies.com/feed/",
            defaultCategory = ResourceCategory.FREE_SAMPLES,
            trustScore = 70,
            enabled = true,
            requiresApiKey = false,
            description = "Daily feed of free physical samples and sweepstakes (filtered for \$0 shipping)."
        ),
        ConnectorConfig(
            id = "conn_freebiedepot",
            name = "FreebieDepot (RSS)",
            type = "RSS",
            seedUrl = "https://www.freebiedepot.com/feed/",
            defaultCategory = ResourceCategory.PHYSICAL_GOODS,
            trustScore = 70,
            enabled = true,
            requiresApiKey = false,
            description = "Free physical merchandise, stickers, household items, and sample offers."
        ),
        ConnectorConfig(
            id = "conn_topclassactions",
            name = "Open Cash Settlements (RSS)",
            type = "RSS",
            seedUrl = "https://topclassactions.com/category/lawsuit-settlements/open-lawsuit-settlements/feed/",
            defaultCategory = ResourceCategory.SETTLEMENTS,
            trustScore = 84,
            enabled = true,
            requiresApiKey = false,
            description = "Open class-action cash settlement payouts (verify no-proof eligibility per claim)."
        ),
        ConnectorConfig(
            id = "conn_usagov_benefits",
            name = "USA.gov Benefit Finder",
            type = "DIRECTORY",
            seedUrl = "https://www.usa.gov/benefit-finder",
            defaultCategory = ResourceCategory.CASH_GRANTS,
            trustScore = 96,
            enabled = true,
            requiresApiKey = false,
            description = "Official U.S. government directory for cash, food, rent, and emergency aid."
        ),
        ConnectorConfig(
            id = "conn_usagov_unclaimed",
            name = "USA.gov Unclaimed Money",
            type = "DIRECTORY",
            seedUrl = "https://www.usa.gov/unclaimed-money",
            defaultCategory = ResourceCategory.UNCLAIMED_MONEY,
            trustScore = 97,
            enabled = true,
            requiresApiKey = false,
            description = "Official portal to claim forgotten bank, paycheck, tax, and insurance cash."
        ),
        ConnectorConfig(
            id = "conn_liheap_energy",
            name = "LIHEAP Utility Assistance",
            type = "DIRECTORY",
            seedUrl = "https://www.acf.hhs.gov/ocs/programs/liheap",
            defaultCategory = ResourceCategory.UTILITY_RENT,
            trustScore = 96,
            enabled = true,
            requiresApiKey = false,
            description = "Federal program providing free grants for heating, cooling, and electric bills."
        ),
        ConnectorConfig(
            id = "conn_211_aid",
            name = "211 Local Food/Rent/Goods",
            type = "DIRECTORY",
            seedUrl = "https://www.211.org/",
            defaultCategory = ResourceCategory.MONEY_AND_FINANCE,
            trustScore = 94,
            enabled = false,
            requiresApiKey = false,
            description = "Nationwide nonprofit directory for local rent relief, groceries, clothing, and furniture."
        ),
        ConnectorConfig(
            id = "conn_freecycle",
            name = "Freecycle Local Free Goods",
            type = "DIRECTORY",
            seedUrl = "https://www.freecycle.org/",
            defaultCategory = ResourceCategory.LOCAL_GIVEAWAYS,
            trustScore = 82,
            enabled = false,
            requiresApiKey = false,
            description = "Neighbors giving away free furniture, appliances, electronics, clothes, and tools."
        ),
        ConnectorConfig(
            id = "conn_missingmoney",
            name = "MissingMoney.com Search",
            type = "DIRECTORY",
            seedUrl = "https://www.missingmoney.com/",
            defaultCategory = ResourceCategory.UNCLAIMED_MONEY,
            trustScore = 95,
            enabled = false,
            requiresApiKey = false,
            description = "Multi-state official unclaimed cash and property search backed by NAUPA."
        ),
        ConnectorConfig(
            id = "conn_freegamefindings",
            name = "r/FreeGameFindings (RSS)",
            type = "RSS",
            seedUrl = "https://www.reddit.com/r/FreeGameFindings/.rss",
            defaultCategory = ResourceCategory.FREE_GAMES_REWARDS,
            trustScore = 82,
            enabled = false,
            requiresApiKey = false,
            description = "Permanently free-to-keep PC, console, and mobile game giveaways (no CC or gambling)."
        ),
        ConnectorConfig(
            id = "conn_freegames",
            name = "r/freegames Releases (RSS)",
            type = "RSS",
            seedUrl = "https://www.reddit.com/r/freegames/.rss",
            defaultCategory = ResourceCategory.FREE_GAMES_REWARDS,
            trustScore = 78,
            enabled = false,
            requiresApiKey = false,
            description = "Free-to-play browser, PC, and indie games with zero obligation or credit card."
        ),
        ConnectorConfig(
            id = "conn_beermoney_rss",
            name = "r/beermoney Bonus & Cash (RSS)",
            type = "RSS",
            seedUrl = "https://www.reddit.com/r/beermoney/.rss",
            defaultCategory = ResourceCategory.CASINO_BONUS_NO_CC,
            trustScore = 76,
            enabled = false,
            requiresApiKey = false,
            description = "Community reports of no-CC sign-up bonuses, points-to-cash apps, and free payouts."
        ),
        ConnectorConfig(
            id = "conn_sweeps_casino_rss",
            name = "r/ChumbaCasino Sweeps (RSS)",
            type = "RSS",
            seedUrl = "https://www.reddit.com/r/ChumbaCasino/.rss",
            defaultCategory = ResourceCategory.CASINO_BONUS_NO_CC,
            trustScore = 68,
            enabled = false,
            requiresApiKey = false,
            description = "Social & sweepstakes casino free daily coins/SC & redemption discussions (verify terms)."
        ),
        ConnectorConfig(
            id = "conn_gutenberg_books",
            name = "Project Gutenberg Books (RSS)",
            type = "RSS",
            seedUrl = "https://www.gutenberg.org/cache/epub/feeds/today.rss",
            defaultCategory = ResourceCategory.BOOKS_MEDIA,
            trustScore = 90,
            enabled = false,
            requiresApiKey = false,
            description = "Optional: free public-domain books (disabled by default to focus on goods & cash)."
        )
    )

    val urlPresets: List<UrlPreset> = listOf(
        UrlPreset("r/freebies (Samples & Goods)", "https://www.reddit.com/r/freebies/.rss", "RSS", ResourceCategory.FREE_SAMPLES, "Freebies & giveaways"),
        UrlPreset("r/FreeFood (Meals & Groceries)", "https://www.reddit.com/r/FreeFood/.rss", "RSS", ResourceCategory.FREE_FOOD, "Free food & drops"),
        UrlPreset("r/giveaways (Prizes)", "https://www.reddit.com/r/giveaways/.rss", "RSS", ResourceCategory.LOCAL_GIVEAWAYS, "No-purchase contests"),
        UrlPreset("r/FreeGameFindings (RSS)", "https://www.reddit.com/r/FreeGameFindings/.rss", "RSS", ResourceCategory.FREE_GAMES_REWARDS, "Free-to-keep game drops"),
        UrlPreset("r/freegames (RSS)", "https://www.reddit.com/r/freegames/.rss", "RSS", ResourceCategory.FREE_GAMES_REWARDS, "Free-to-play indie games"),
        UrlPreset("itch.io Free Games", "https://itch.io/games/free", "DIRECTORY", ResourceCategory.FREE_GAMES_REWARDS, "No-CC free browser/PC games"),
        UrlPreset("r/beermoney (Cash & Points)", "https://www.reddit.com/r/beermoney/.rss", "RSS", ResourceCategory.CASINO_BONUS_NO_CC, "Points-to-cash & sign-up bonuses"),
        UrlPreset("r/ChumbaCasino (Sweeps)", "https://www.reddit.com/r/ChumbaCasino/.rss", "RSS", ResourceCategory.CASINO_BONUS_NO_CC, "Daily free SC & sweeps payouts"),
        UrlPreset("r/sweepstakes (AMOE Cash)", "https://www.reddit.com/r/sweepstakes/.rss", "RSS", ResourceCategory.CASINO_BONUS_NO_CC, "No-purchase sweepstakes & bonuses"),
        UrlPreset("Casino.org No-Deposit", "https://www.casino.org/bonuses/no-deposit/", "DIRECTORY", ResourceCategory.CASINO_BONUS_NO_CC, "No-deposit intro bonus directory"),
        UrlPreset("AskGamblers No-Deposit", "https://www.askgamblers.com/bonus/no-deposit", "DIRECTORY", ResourceCategory.CASINO_BONUS_NO_CC, "No-CC bonus & playthrough checks"),
        UrlPreset("Hunt4Freebies RSS", "https://www.hunt4freebies.com/feed/", "RSS", ResourceCategory.FREE_SAMPLES, "Product samples feed"),
        UrlPreset("FreebieDepot RSS", "https://www.freebiedepot.com/feed/", "RSS", ResourceCategory.PHYSICAL_GOODS, "Free merchandise feed"),
        UrlPreset("Top Class Actions Cash", "https://topclassactions.com/category/lawsuit-settlements/open-lawsuit-settlements/feed/", "RSS", ResourceCategory.SETTLEMENTS, "Open cash settlements"),
        UrlPreset("USA.gov Benefit Finder", "https://www.usa.gov/benefit-finder", "DIRECTORY", ResourceCategory.CASH_GRANTS, "Federal cash & aid"),
        UrlPreset("USA.gov Unclaimed Money", "https://www.usa.gov/unclaimed-money", "DIRECTORY", ResourceCategory.UNCLAIMED_MONEY, "Unclaimed cash portal"),
        UrlPreset("MissingMoney.com", "https://www.missingmoney.com/", "DIRECTORY", ResourceCategory.UNCLAIMED_MONEY, "State unclaimed property"),
        UrlPreset("LIHEAP Utility Grants", "https://www.acf.hhs.gov/ocs/programs/liheap", "DIRECTORY", ResourceCategory.UTILITY_RENT, "Heating & electric aid"),
        UrlPreset("211.org Local Aid", "https://www.211.org/", "DIRECTORY", ResourceCategory.MONEY_AND_FINANCE, "Rent, food, clothing"),
        UrlPreset("FindHelp.org Directory", "https://www.findhelp.org/", "DIRECTORY", ResourceCategory.SERVICES, "Free local programs"),
        UrlPreset("Freecycle.org", "https://www.freecycle.org/", "DIRECTORY", ResourceCategory.HOUSEHOLD_FURNITURE, "Free local goods"),
        UrlPreset("Grants.gov", "https://www.grants.gov/", "DIRECTORY", ResourceCategory.CASH_GRANTS, "Official public grants"),
        UrlPreset("Project Gutenberg RSS", "https://www.gutenberg.org/cache/epub/feeds/today.rss", "RSS", ResourceCategory.BOOKS_MEDIA, "Free public-domain books")
    )
}
