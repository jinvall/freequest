package com.example.freequest.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.freequest.core.model.CategoryGroup
import com.example.freequest.core.model.CrawlProgressState
import com.example.freequest.core.model.DiagnosticsSnapshot
import com.example.freequest.core.model.HuntTipResult
import com.example.freequest.core.model.ProductWish
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.SavedEntry
import com.example.freequest.ui.components.EmptyStatePanel
import com.example.freequest.ui.components.MetricStatCard
import com.example.freequest.ui.components.ResourceResultCard
import com.example.freequest.ui.components.formatShortDate
import com.example.ui.theme.TierAFg
import com.example.ui.theme.TierBFg
import com.example.ui.theme.TierCFg
import com.example.ui.theme.TierDFg
import com.example.ui.theme.TierEFg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    resources: List<ResourceItem>,
    savedEntries: List<SavedEntry>,
    diagnostics: DiagnosticsSnapshot,
    progress: CrawlProgressState,
    lastScanEpochMs: Long?,
    huntQuery: String,
    selectedHuntCategory: ResourceCategory?,
    huntTipLoading: Boolean,
    huntTip: HuntTipResult?,
    huntTipError: String?,
    showOnboardingGuide: Boolean,
    wishlist: List<ProductWish>,
    onHuntQueryChange: (String) -> Unit,
    onSelectHuntCategory: (ResourceCategory?) -> Unit,
    onFindFree: (String, ResourceCategory?) -> Unit,
    onRequestAiTips: (String) -> Unit,
    onClearAiTips: () -> Unit,
    onAddWish: (String, ResourceCategory?) -> Unit,
    onRemoveWish: (String) -> Unit,
    onDismissGuide: () -> Unit,
    onScanNow: () -> Unit,
    onStopScan: () -> Unit,
    onSelectCategory: (ResourceCategory) -> Unit,
    onOpenCrawler: () -> Unit,
    onOpenNameSearch: () -> Unit,
    onSelectResource: (ResourceItem) -> Unit,
    onToggleSave: (ResourceItem, Boolean) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val savedIds = savedEntries.map { it.resourceId }.toSet()
    var activeGroup by remember { mutableStateOf<CategoryGroup?>(null) }
    var quickFeedFilter by remember { mutableStateOf("ALL") }

    val quickIdeas = listOf(
        "Cash grant" to ResourceCategory.CASH_GRANTS,
        "Unclaimed money" to ResourceCategory.UNCLAIMED_MONEY,
        "No-proof settlement" to ResourceCategory.SETTLEMENTS,
        "Groceries" to ResourceCategory.FREE_FOOD,
        "Laptop" to ResourceCategory.ELECTRONICS,
        "Furniture" to ResourceCategory.HOUSEHOLD_FURNITURE,
        "Rent & utility aid" to ResourceCategory.UTILITY_RENT,
        "Baby formula & diapers" to ResourceCategory.BABY_KIDS,
        "Clothes & coats" to ResourceCategory.CLOTHING_SHOES,
        "Free samples" to ResourceCategory.FREE_SAMPLES,
        "Free games" to ResourceCategory.FREE_GAMES_REWARDS,
        "No-CC bonus cash" to ResourceCategory.CASINO_BONUS_NO_CC,
        "Points-to-cash games" to ResourceCategory.CASINO_BONUS_NO_CC,
        "Tools" to ResourceCategory.TOOLS_HARDWARE,
        "Appliances" to ResourceCategory.APPLIANCES
    )

    val filteredFeed = resources.filter { item ->
        when (quickFeedFilter) {
            "CASH" -> item.category.group == CategoryGroup.CASH_AND_AID
            "GOODS" -> item.category.group == CategoryGroup.FREE_PRODUCTS
            "VERIFIED" -> item.qualifiesForPrimary
            "SAMPLES" -> item.category == ResourceCategory.FREE_SAMPLES
            else -> true
        }
    }.take(20)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. One-Tap "Find It Free" Instant Product & Cash Finder
            item {
                InstantProductFinderCard(
                    huntQuery = huntQuery,
                    selectedCategory = selectedHuntCategory,
                    isRunning = progress.isRunning,
                    lastScanEpochMs = lastScanEpochMs ?: progress.lastScanEpochMs,
                    huntTipLoading = huntTipLoading,
                    onQueryChange = onHuntQueryChange,
                    onFindFree = { onFindFree(huntQuery, selectedHuntCategory) },
                    onStopScan = onStopScan,
                    onRequestAiTips = { onRequestAiTips(huntQuery) },
                    onSaveWish = { onAddWish(huntQuery, selectedHuntCategory) },
                    onScanAllFeeds = onScanNow,
                    onOpenCrawler = onOpenCrawler,
                    onOpenNameSearch = onOpenNameSearch
                )
            }

            // Quick-tap popular cash & product searches
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "One-tap hunt ideas",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickIdeas) { (label, cat) ->
                            SuggestionChip(
                                onClick = {
                                    onHuntQueryChange(label)
                                    onSelectHuntCategory(cat)
                                    onFindFree(label, cat)
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.testTag("quick_hunt_${cat.name}")
                            )
                        }
                    }
                }
            }

            // AI Smart Hunt Tips Card (appears when requested)
            if (huntTip != null || huntTipError != null) {
                item {
                    AiHuntTipsCard(
                        tip = huntTip,
                        error = huntTipError,
                        onDismiss = onClearAiTips,
                        onRunSuggestedQuery = { kw ->
                            onHuntQueryChange(kw)
                            onFindFree(kw, selectedHuntCategory)
                        }
                    )
                }
            }

            // Live crawl status strip
            item {
                AnimatedVisibility(visible = progress.isRunning || progress.pagesProcessed > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Radar,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (progress.isRunning) "Hunting & Checking Live..." else "Last Hunt Summary",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${progress.pagesProcessed} pages · ${progress.newDiscoveries} new",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (progress.isRunning) {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = progress.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (progress.rejectedCount > 0 || progress.duplicatesConsolidated > 0) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Blocked ${progress.rejectedCount} rejected/fee trap(s) · Merged ${progress.duplicatesConsolidated} duplicate(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TierAFg
                                )
                            }
                        }
                    }
                }
            }

            // Dismissible 3-Step Intuitive Guide
            if (showOnboardingGuide) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "How FreeQuest Finds Real \$0 Offers",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onDismissGuide) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss guide", modifier = Modifier.size(18.dp))
                                }
                            }
                            StepLine("1", "Enter any product or cash need above (or tap a category).")
                            StepLine("2", "The engine scans public sources and blocks trials, loans, coupons, rebates & shipping fees.")
                            StepLine("3", "Only evidence-backed Tier A & B offers get the green badge. Tap Open Source to claim.")
                        }
                    }
                }
            }

            // Saved Product Watchlist ("Wish Alerts")
            if (wishlist.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Your Free Watchlist", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(wishlist, key = { it.id }) { wish ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.clickable {
                                        onHuntQueryChange(wish.query)
                                        onSelectHuntCategory(wish.category)
                                        onFindFree(wish.query, wish.category)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = wish.query,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(onClick = { onRemoveWish(wish.id) }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Remove wish", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // KPI Summary (2x2 grid prevents narrow vertical wrapping on compact phones)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatCard("Verified \$0", diagnostics.verifiedCount.toString(), TierAFg, Modifier.weight(1f))
                        MetricStatCard("Eligible (B)", diagnostics.tierBCount.toString(), TierBFg, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricStatCard("S&H Cost (C)", diagnostics.tierCCount.toString(), TierCFg, Modifier.weight(1f))
                        MetricStatCard("Unknown (E)", diagnostics.tierECount.toString(), TierEFg, Modifier.weight(1f))
                    }
                }
            }

            // Full 18+ Category Browser with Group Tabs
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Browse Categories (${ResourceCategory.entries.size})", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = activeGroup == null,
                                onClick = { activeGroup = null },
                                label = { Text("All") }
                            )
                        }
                        items(CategoryGroup.entries) { grp ->
                            FilterChip(
                                selected = activeGroup == grp,
                                onClick = { activeGroup = grp },
                                label = { Text(grp.displayName) }
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ResourceCategory.entries
                            .filter { activeGroup == null || it.group == activeGroup }
                            .forEach { category ->
                                FilterChip(
                                    selected = selectedHuntCategory == category,
                                    onClick = { onSelectCategory(category) },
                                    label = { Text(category.displayName, style = MaterialTheme.typography.labelLarge) },
                                    modifier = Modifier.testTag("category_chip_${category.name}")
                                )
                            }
                    }
                }
            }

            // Feed Quick Filter Tabs
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live Results (${filteredFeed.size})",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${diagnostics.activeConnectors}/${diagnostics.totalConnectors} active sources",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                "ALL" to "All Found",
                                "VERIFIED" to "Verified \$0 Only",
                                "CASH" to "Cash & Aid",
                                "GOODS" to "Physical Goods",
                                "SAMPLES" to "Free Samples"
                            )
                        ) { (key, label) ->
                            FilterChip(
                                selected = quickFeedFilter == key,
                                onClick = { quickFeedFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            if (filteredFeed.isEmpty()) {
                item {
                    EmptyStatePanel(
                        title = "Ready to hunt free products or cash",
                        body = "Type an item like \"laptop\", \"groceries\", or \"cash grant\" above and tap Find Free, or scan all curated freebie and cash-aid feeds.",
                        action = {
                            Button(
                                onClick = onScanNow,
                                modifier = Modifier.testTag("empty_scan_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Scan Freebie & Cash Feeds")
                            }
                        }
                    )
                }
            } else {
                items(filteredFeed, key = { it.id }) { item ->
                    ResourceResultCard(
                        item = item,
                        isSaved = item.id in savedIds,
                        onClick = { onSelectResource(item) },
                        onToggleSave = { onToggleSave(item, item.id in savedIds) },
                        onOpenUrl = { onOpenUrl(item.directClaimUrl) }
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun InstantProductFinderCard(
    huntQuery: String,
    selectedCategory: ResourceCategory?,
    isRunning: Boolean,
    lastScanEpochMs: Long?,
    huntTipLoading: Boolean,
    onQueryChange: (String) -> Unit,
    onFindFree: () -> Unit,
    onStopScan: () -> Unit,
    onRequestAiTips: () -> Unit,
    onSaveWish: () -> Unit,
    onScanAllFeeds: () -> Unit,
    onOpenCrawler: () -> Unit,
    onOpenNameSearch: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.hero_discovery_banner_1797800464138),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "What do you want free?",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Enter a product or cash need — we hunt & verify \$0 offers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (lastScanEpochMs != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatShortDate(lastScanEpochMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                OutlinedTextField(
                    value = huntQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("e.g. laptop, groceries, cash grant, couch") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (huntQuery.isNotBlank()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onFindFree() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("instant_product_input")
                )

                if (selectedCategory != null) {
                    Text(
                        text = "Focusing on: ${selectedCategory.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isRunning) {
                        Button(
                            onClick = onStopScan,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f).testTag("hero_stop_scan_button")
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Stop Hunt", maxLines = 1, softWrap = false)
                        }
                    } else {
                        Button(
                            onClick = onFindFree,
                            modifier = Modifier.weight(1f).testTag("hero_find_free_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Find Free", maxLines = 1, softWrap = false)
                        }
                    }

                    OutlinedButton(
                        onClick = onRequestAiTips,
                        enabled = !huntTipLoading,
                        modifier = Modifier.testTag("ai_hunt_tips_button")
                    ) {
                        if (huntTipLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = "AI Tips", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tips", maxLines = 1, softWrap = false)
                        }
                    }

                    IconButton(
                        onClick = onSaveWish,
                        modifier = Modifier.testTag("save_wish_button")
                    ) {
                        Icon(
                            Icons.Outlined.BookmarkAdd,
                            contentDescription = "Save to Free Watchlist",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(onClick = onScanAllFeeds, modifier = Modifier.testTag("hero_scan_button")) {
                        Text("Scan All Feeds", maxLines = 1, softWrap = false)
                    }
                    TextButton(onClick = onOpenCrawler, modifier = Modifier.testTag("hero_crawler_button")) {
                        Text("Pick Sources & Depth", maxLines = 1, softWrap = false)
                    }
                    TextButton(onClick = onOpenNameSearch, modifier = Modifier.testTag("hero_name_search_button")) {
                        Text("Check My Name", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun AiHuntTipsCard(
    tip: HuntTipResult?,
    error: String?,
    onDismiss: () -> Unit,
    onRunSuggestedQuery: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "AI Hunt Guide" + (tip?.let { " · ${it.query}" } ?: ""),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close tips", modifier = Modifier.size(18.dp))
                }
            }

            if (error != null) {
                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            } else if (tip != null) {
                if (tip.suggestedKeywords.isNotEmpty()) {
                    Text("Tap a smarter search:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(tip.suggestedKeywords) { kw ->
                            SuggestionChip(onClick = { onRunSuggestedQuery(kw) }, label = { Text(kw) })
                        }
                    }
                }
                if (tip.bestPlacesToCheck.isNotEmpty()) {
                    Text("Best legitimate places to check:", style = MaterialTheme.typography.labelSmall, color = TierAFg)
                    tip.bestPlacesToCheck.forEach { place ->
                        Text("• $place", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (tip.redFlagsToAvoid.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = TierDFg, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Traps to avoid:", style = MaterialTheme.typography.labelSmall, color = TierDFg)
                    }
                    tip.redFlagsToAvoid.forEach { flag ->
                        Text("• $flag", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepLine(num: String, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Text("$num. $text", style = MaterialTheme.typography.bodySmall)
    }
}
