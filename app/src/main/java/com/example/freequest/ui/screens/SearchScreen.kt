package com.example.freequest.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.freequest.core.model.CategoryGroup
import com.example.freequest.core.model.EligibilityTier
import com.example.freequest.core.model.LocationFilter
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.SavedEntry
import com.example.freequest.core.model.SavedSearch
import com.example.freequest.core.model.SearchFilters
import com.example.freequest.discovery.NameCrawlState
import com.example.freequest.discovery.NameMatchResult
import com.example.freequest.discovery.NameSearchScope
import com.example.freequest.search.SearchEngine
import com.example.freequest.ui.components.EmptyStatePanel
import com.example.freequest.ui.components.ResourceResultCard

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    query: String,
    filters: SearchFilters,
    results: List<ResourceItem>,
    savedEntries: List<SavedEntry>,
    savedSearches: List<SavedSearch>,
    nameCrawlState: NameCrawlState,
    initialNameMode: Boolean = false,
    onConsumeInitialNameMode: () -> Unit = {},
    onQueryChange: (String) -> Unit,
    onUpdateFilters: ((SearchFilters) -> SearchFilters) -> Unit,
    onResetFilters: () -> Unit,
    onSaveSearch: (String) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
    onSelectResource: (ResourceItem) -> Unit,
    onToggleSave: (ResourceItem, Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onNameLocationChange: (String) -> Unit,
    onToggleNameScope: (NameSearchScope) -> Unit,
    onSetNameDepth: (Int) -> Unit,
    onStartNameCrawl: (List<String>) -> Unit,
    onStopNameCrawl: () -> Unit,
    onClearNameCrawl: () -> Unit,
    onSaveNameMatch: (NameMatchResult) -> Unit
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var nameMode by remember { mutableStateOf(initialNameMode) }
    androidx.compose.runtime.LaunchedEffect(initialNameMode) {
        if (initialNameMode) {
            nameMode = true
            onConsumeInitialNameMode()
        }
    }
    val savedIds = savedEntries.map { it.resourceId }.toSet()

    val activeFilterCount = listOf(
        filters.verifiedOnly,
        filters.unconditionallyFreeOnly,
        filters.noPurchaseRequired,
        filters.noSubscription,
        filters.noMembershipFee,
        filters.noCoupon,
        filters.noRebate,
        filters.noShippingFees,
        filters.onlineAccessOnly,
        filters.localPickupOnly,
        filters.recentlyDiscoveredOnly,
        filters.location.isActive
    ).count { it } + filters.categories.size + filters.tiers.size

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !nameMode,
                        onClick = { nameMode = false },
                        label = { Text("Products & Cash", maxLines = 1, softWrap = false) },
                        modifier = Modifier.weight(1f).testTag("search_mode_products")
                    )
                    FilterChip(
                        selected = nameMode,
                        onClick = { nameMode = true },
                        label = { Text("Name Crawl (WWW)", maxLines = 1, softWrap = false) },
                        modifier = Modifier.weight(1f).testTag("search_mode_name")
                    )
                }
            }

            if (nameMode) {
                item {
                    NameSearchSection(
                        state = nameCrawlState,
                        onNameChange = onNameChange,
                        onLocationChange = onNameLocationChange,
                        onToggleScope = onToggleNameScope,
                        onSetDepth = onSetNameDepth,
                        onStartCrawl = onStartNameCrawl,
                        onStopCrawl = onStopNameCrawl,
                        onClear = onClearNameCrawl,
                        onSaveMatch = onSaveNameMatch,
                        onOpenUrl = onOpenUrl
                    )
                }
            } else {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("AND, OR, NOT, \"exact phrase\", -exclude") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
                    trailingIcon = {
                        Row {
                            if (query.isNotBlank()) {
                                IconButton(onClick = { onSaveSearch(query.take(28)) }) {
                                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save search")
                                }
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                }
                            }
                            IconButton(
                                onClick = { showFilterSheet = true },
                                modifier = Modifier.testTag("open_filters_button")
                            ) {
                                Icon(Icons.Outlined.FilterList, contentDescription = "Filter results")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_query_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        val cashCats = remember {
                            ResourceCategory.entries.filter { it.group == CategoryGroup.CASH_AND_AID }.toSet()
                        }
                        val allCashSelected = filters.categories.isNotEmpty() && filters.categories == cashCats
                        FilterChip(
                            selected = allCashSelected,
                            onClick = {
                                onUpdateFilters { f ->
                                    f.copy(categories = if (allCashSelected) emptySet() else cashCats)
                                }
                            },
                            label = { Text("Cash & Aid") },
                            modifier = Modifier.testTag("filter_cash_and_aid")
                        )
                    }
                    item {
                        val productCats = remember {
                            ResourceCategory.entries.filter { it.group == CategoryGroup.FREE_PRODUCTS }.toSet()
                        }
                        val allProductSelected = filters.categories.isNotEmpty() && filters.categories == productCats
                        FilterChip(
                            selected = allProductSelected,
                            onClick = {
                                onUpdateFilters { f ->
                                    f.copy(categories = if (allProductSelected) emptySet() else productCats)
                                }
                            },
                            label = { Text("Free Products") },
                            modifier = Modifier.testTag("filter_free_products")
                        )
                    }
                    item {
                        FilterChip(
                            selected = filters.verifiedOnly,
                            onClick = { onUpdateFilters { it.copy(verifiedOnly = !it.verifiedOnly) } },
                            label = { Text("Verified (A+B)") },
                            modifier = Modifier.testTag("filter_verified_only")
                        )
                    }
                    item {
                        FilterChip(
                            selected = filters.unconditionallyFreeOnly,
                            onClick = { onUpdateFilters { it.copy(unconditionallyFreeOnly = !it.unconditionallyFreeOnly) } },
                            label = { Text("Tier A Only") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filters.noPurchaseRequired,
                            onClick = { onUpdateFilters { it.copy(noPurchaseRequired = !it.noPurchaseRequired) } },
                            label = { Text("No Purchase") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filters.noSubscription,
                            onClick = { onUpdateFilters { it.copy(noSubscription = !it.noSubscription) } },
                            label = { Text("No Subscription") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filters.noShippingFees,
                            onClick = { onUpdateFilters { it.copy(noShippingFees = !it.noShippingFees) } },
                            label = { Text("No Shipping Fee") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeFilterCount > 0,
                            onClick = { showFilterSheet = true },
                            label = { Text(if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "All Filters") }
                        )
                    }
                }
            }

            if (query.isBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (savedSearches.isNotEmpty()) "Saved & Suggested Queries" else "Boolean Query Examples",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(savedSearches) { s ->
                                SuggestionChip(
                                    onClick = { onQueryChange(s.queryText) },
                                    label = { Text(s.name, maxLines = 1) },
                                    icon = {
                                        Icon(Icons.Outlined.Close, contentDescription = "Remove saved search", modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                            items(SearchEngine.suggestedQueries) { q ->
                                SuggestionChip(
                                    onClick = { onQueryChange(q) },
                                    label = { Text(q, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${results.size} result(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f)
                    )
                    if (activeFilterCount > 0) {
                        TextButton(onClick = onResetFilters) {
                            Text("Reset filters", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            if (results.isEmpty()) {
                item {
                    EmptyStatePanel(
                        title = "No matching resources",
                        body = "Try relaxing filters, using the one-tap product finder on Discover, or running a deeper crawl from Sources & Crawler. Unverified listings stay hidden while Verified Only is on."
                    )
                }
            } else {
                items(results, key = { it.id }) { item ->
                    ResourceResultCard(
                        item = item,
                        isSaved = item.id in savedIds,
                        onClick = { onSelectResource(item) },
                        onToggleSave = { onToggleSave(item, item.id in savedIds) },
                        onOpenUrl = { onOpenUrl(item.directClaimUrl) }
                    )
                }
            }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var city by remember(filters.location.city) { mutableStateOf(filters.location.city) }
        var state by remember(filters.location.state) { mutableStateOf(filters.location.state) }
        var zip by remember(filters.location.postalCode) { mutableStateOf(filters.location.postalCode) }

        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Search & Location Filters", style = MaterialTheme.typography.headlineSmall)

                Text("Eligibility Gates", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = filters.verifiedOnly,
                        onClick = { onUpdateFilters { it.copy(verifiedOnly = !it.verifiedOnly) } },
                        label = { Text("Verified Only") }
                    )
                    FilterChip(
                        selected = filters.noCoupon,
                        onClick = { onUpdateFilters { it.copy(noCoupon = !it.noCoupon) } },
                        label = { Text("No Coupon") }
                    )
                    FilterChip(
                        selected = filters.noRebate,
                        onClick = { onUpdateFilters { it.copy(noRebate = !it.noRebate) } },
                        label = { Text("No Rebate") }
                    )
                    FilterChip(
                        selected = filters.noMembershipFee,
                        onClick = { onUpdateFilters { it.copy(noMembershipFee = !it.noMembershipFee) } },
                        label = { Text("No Paid Membership") }
                    )
                    FilterChip(
                        selected = filters.onlineAccessOnly,
                        onClick = { onUpdateFilters { it.copy(onlineAccessOnly = !it.onlineAccessOnly) } },
                        label = { Text("Online Access") }
                    )
                    FilterChip(
                        selected = filters.localPickupOnly,
                        onClick = { onUpdateFilters { it.copy(localPickupOnly = !it.localPickupOnly) } },
                        label = { Text("Local Pickup") }
                    )
                    FilterChip(
                        selected = filters.recentlyDiscoveredOnly,
                        onClick = { onUpdateFilters { it.copy(recentlyDiscoveredOnly = !it.recentlyDiscoveredOnly) } },
                        label = { Text("Last 7 Days") }
                    )
                }

                Text("Eligibility Tiers", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EligibilityTier.entries.forEach { tier ->
                        val selected = tier in filters.tiers
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateFilters { f ->
                                    val next = if (selected) f.tiers - tier else f.tiers + tier
                                    f.copy(tiers = next)
                                }
                            },
                            label = { Text("Tier ${tier.code}") }
                        )
                    }
                }

                Text("Categories", style = MaterialTheme.typography.titleSmall)
                CategoryGroup.entries.forEach { group ->
                    val groupCats = ResourceCategory.entries.filter { it.group == group }
                    Text(
                        text = group.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        groupCats.forEach { cat ->
                            val selected = cat in filters.categories
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateFilters { f ->
                                        val next = if (selected) f.categories - cat else f.categories + cat
                                        f.copy(categories = next)
                                    }
                                },
                                label = { Text(cat.displayName) }
                            )
                        }
                    }
                }

                Text("Optional Manual Location (no GPS required)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state,
                        onValueChange = { state = it },
                        label = { Text("State") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = zip,
                    onValueChange = { zip = it },
                    label = { Text("Postal Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            city = ""
                            state = ""
                            zip = ""
                            onResetFilters()
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear All")
                    }
                    Button(
                        onClick = {
                            onUpdateFilters {
                                it.copy(
                                    location = LocationFilter(
                                        city = city.trim(),
                                        state = state.trim(),
                                        postalCode = zip.trim()
                                    )
                                )
                            }
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Apply")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
