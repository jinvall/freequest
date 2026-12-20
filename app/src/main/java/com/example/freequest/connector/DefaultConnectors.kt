package com.example.freequest.connector

import com.example.freequest.core.model.ConnectorConfig
import com.example.freequest.core.model.ResourceCategory

/**
 * Curated list of real, publicly accessible, zero-key-required connectors
 * across public-domain archives, open-source software, education, government
 * open data, and nonprofit civic resources.
 * No fabricated listings are embedded.
 */
object DefaultConnectors {
    val initial: List<ConnectorConfig> = listOf(
        ConnectorConfig(
            id = "conn_standard_ebooks",
            name = "Standard Ebooks (RSS)",
            type = "RSS",
            seedUrl = "https://standardebooks.org/rss/new-releases",
            defaultCategory = ResourceCategory.DIGITAL_PRODUCTS,
            trustScore = 88,
            enabled = true,
            requiresApiKey = false,
            description = "Carefully formatted public-domain e-books released at \$0 with no account or DRM."
        ),
        ConnectorConfig(
            id = "conn_gutenberg_today",
            name = "Project Gutenberg (RSS)",
            type = "RSS",
            seedUrl = "https://www.gutenberg.org/cache/epub/feeds/today.rss",
            defaultCategory = ResourceCategory.DIGITAL_PRODUCTS,
            trustScore = 90,
            enabled = true,
            requiresApiKey = false,
            description = "Daily feed of newly digitized free public-domain e-books worldwide."
        ),
        ConnectorConfig(
            id = "conn_fdroid_apps",
            name = "F-Droid Open-Source (RSS)",
            type = "RSS",
            seedUrl = "https://f-droid.org/feed.xml",
            defaultCategory = ResourceCategory.DIGITAL_PRODUCTS,
            trustScore = 87,
            enabled = true,
            requiresApiKey = false,
            description = "Free and open-source Android software repository with no mandatory subscriptions."
        ),
        ConnectorConfig(
            id = "conn_mit_ocw",
            name = "MIT OpenCourseWare (RSS)",
            type = "RSS",
            seedUrl = "https://ocw.mit.edu/rss/all/mit-allcourses.xml",
            defaultCategory = ResourceCategory.OPPORTUNITIES,
            trustScore = 92,
            enabled = true,
            requiresApiKey = false,
            description = "University course materials published openly at zero cost with permanent access."
        ),
        ConnectorConfig(
            id = "conn_usagov_news",
            name = "USA.gov Public Info (HTML)",
            type = "DIRECTORY",
            seedUrl = "https://www.usa.gov/benefit-finder",
            defaultCategory = ResourceCategory.MONEY_AND_FINANCE,
            trustScore = 95,
            enabled = true,
            requiresApiKey = false,
            description = "Official U.S. government directory for public benefit and financial assistance programs."
        ),
        ConnectorConfig(
            id = "conn_nasa_opendata",
            name = "NASA Open Data (HTML)",
            type = "PUBLIC_API",
            seedUrl = "https://data.nasa.gov/",
            defaultCategory = ResourceCategory.DIGITAL_PRODUCTS,
            trustScore = 94,
            enabled = false,
            requiresApiKey = false,
            description = "Publicly accessible federal scientific datasets and open educational imagery."
        ),
        ConnectorConfig(
            id = "conn_freecodecamp",
            name = "freeCodeCamp News (RSS)",
            type = "RSS",
            seedUrl = "https://www.freecodecamp.org/news/rss/",
            defaultCategory = ResourceCategory.OPPORTUNITIES,
            trustScore = 82,
            enabled = false,
            requiresApiKey = false,
            description = "Nonprofit coding tutorials, free certifications, and open developer resources."
        )
    )
}
