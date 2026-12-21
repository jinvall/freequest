package com.example.freequest.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.freequest.discovery.NameCrawlState
import com.example.freequest.discovery.NameMatchResult
import com.example.freequest.discovery.NameSearchEngine
import com.example.freequest.discovery.NameSearchScope
import com.example.freequest.ui.components.EligibilityTierBadge
import com.example.freequest.ui.components.EmptyStatePanel
import com.example.freequest.ui.components.MultiUrlPresetPicker
import com.example.freequest.ui.components.parseCustomUrls
import com.example.ui.theme.TierABg
import com.example.ui.theme.TierAFg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NameSearchSection(
    state: NameCrawlState,
    onNameChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onToggleScope: (NameSearchScope) -> Unit,
    onSetDepth: (Int) -> Unit,
    onStartCrawl: (List<String>) -> Unit,
    onStopCrawl: () -> Unit,
    onClear: () -> Unit,
    onSaveMatch: (NameMatchResult) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var showPortals by remember { mutableStateOf(false) }
    var selectedPortalUrls by remember {
        mutableStateOf(
            setOf(
                "https://www.missingmoney.com/",
                "https://www.usa.gov/unclaimed-money"
            )
        )
    }
    var customPortalText by remember { mutableStateOf("") }

    val triggerCrawl: () -> Unit = {
        val extras = if (showPortals) {
            (selectedPortalUrls + parseCustomUrls(customPortalText)).distinct()
        } else {
            emptyList()
        }
        onStartCrawl(extras)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Input & Scope Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonSearch,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Name Search & Web Crawl",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Enter your name to search public web results, scrape pages, and follow links for unclaimed money, settlements, grants, giveaways, and exact mentions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = state.fullName,
                    onValueChange = onNameChange,
                    label = { Text("Your Full Name") },
                    placeholder = { Text("e.g. Jane Doe") },
                    leadingIcon = { Icon(Icons.Outlined.PersonSearch, contentDescription = null) },
                    trailingIcon = {
                        if (state.fullName.isNotEmpty()) {
                            IconButton(onClick = { onNameChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear name")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { triggerCrawl() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("name_search_input")
                )

                OutlinedTextField(
                    value = state.locationHint,
                    onValueChange = onLocationChange,
                    label = { Text("City or State (optional)") },
                    placeholder = { Text("Narrows matches, e.g. Ohio or Austin TX") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { triggerCrawl() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("name_location_input")
                )

                Text(
                    text = "Where to search across the web",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    NameSearchScope.entries.forEach { scope ->
                        FilterChip(
                            selected = scope in state.selectedScopes,
                            onClick = { onToggleScope(scope) },
                            label = { Text(scope.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("name_scope_${scope.name}")
                        )
                    }
                }

                Text(
                    text = "Crawl Depth (Depth ${state.maxDepth} / 4)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        1 to "Quick 1",
                        2 to "Standard 2",
                        3 to "Deep 3",
                        4 to "Max 4"
                    ).forEach { (d, lbl) ->
                        FilterChip(
                            selected = state.maxDepth == d,
                            onClick = { onSetDepth(d) },
                            label = { Text(lbl, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                // Expandable multi-select official portals + custom URL(s)
                TextButton(
                    onClick = { showPortals = !showPortals },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (showPortals) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (showPortals) "Hide extra portals & custom URLs" else "Include official portals or custom URLs",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                AnimatedVisibility(visible = showPortals) {
                    MultiUrlPresetPicker(
                        selectedPresetUrls = selectedPortalUrls,
                        customUrlText = customPortalText,
                        presets = NameSearchEngine.officialNamePortals,
                        compactHeight = true,
                        onTogglePreset = { preset ->
                            selectedPortalUrls = if (preset.url in selectedPortalUrls) {
                                selectedPortalUrls - preset.url
                            } else {
                                selectedPortalUrls + preset.url
                            }
                        },
                        onSelectAllGroup = { grp ->
                            selectedPortalUrls = selectedPortalUrls + grp.map { it.url }
                        },
                        onCustomUrlChange = { customPortalText = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.isRunning) {
                        Button(
                            onClick = onStopCrawl,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("name_search_stop_button")
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Stop Crawl", maxLines = 1, softWrap = false)
                        }
                    } else {
                        Button(
                            onClick = triggerCrawl,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("name_search_start_button")
                        ) {
                            Icon(Icons.Outlined.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Search & Crawl", maxLines = 1, softWrap = false)
                        }
                    }
                    if (state.fullName.isNotBlank() || state.results.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClear,
                            modifier = Modifier.testTag("name_search_clear_button")
                        ) {
                            Text("Clear", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Live Progress Strip
        if (state.isRunning || state.pagesCrawled > 0 || state.results.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.isRunning) "Crawling Web for Name..." else "Name Crawl Summary",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${state.pagesCrawled} pages · ${state.linksDiscovered} links",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (state.isRunning) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Results
        if (state.results.isEmpty() && !state.isRunning) {
            EmptyStatePanel(
                title = "Search your name across the web",
                body = "Results stay strictly on your device. Exact name matches found inside scraped pages are highlighted first with real text excerpts."
            )
        } else {
            state.results.forEach { match ->
                NameMatchCard(
                    match = match,
                    onOpenUrl = { onOpenUrl(match.url) },
                    onSaveMatch = { onSaveMatch(match) }
                )
            }
        }

        // Quick official portals strip
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Direct Official Name-Check Portals",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Some state treasuries run interactive forms that require typing your name directly on their official site.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    NameSearchEngine.officialNamePortals.forEach { portal ->
                        OutlinedButton(onClick = { onOpenUrl(portal.url) }) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(portal.label, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameMatchCard(
    match: NameMatchResult,
    onOpenUrl: () -> Unit,
    onSaveMatch: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (match.exactNameInPage) TierAFg.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (match.exactNameInPage) {
                    Surface(color = TierABg, shape = RoundedCornerShape(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = TierAFg, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Exact Name on Page",
                                style = MaterialTheme.typography.labelSmall,
                                color = TierAFg,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else if (match.exactNameInSnippet) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Exact Name in Result",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                match.tier?.let { tier ->
                    if (tier.qualifiesPrimary) {
                        EligibilityTierBadge(tier = tier)
                    }
                }

                match.matchedScopes.forEach { scope ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = scope.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = match.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (match.evidenceSnippet.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = match.evidenceSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${match.domain} · Depth ${match.crawlDepthLevel}" +
                        (if (match.crawledLinksFound > 0) " · ${match.crawledLinksFound} links" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                if (match.crawledStatusCode != null) {
                    Text(
                        text = "HTTP ${match.crawledStatusCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(onClick = onOpenUrl) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open Page", maxLines = 1, softWrap = false)
                }
                if (match.resourceCandidate != null) {
                    OutlinedButton(onClick = onSaveMatch) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Offer", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
