package com.example.freequest.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.freequest.core.model.CrawlProgressState
import com.example.freequest.core.model.DiagnosticsSnapshot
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
import com.example.ui.theme.TierEFg

@Composable
fun DashboardScreen(
    resources: List<ResourceItem>,
    savedEntries: List<SavedEntry>,
    diagnostics: DiagnosticsSnapshot,
    progress: CrawlProgressState,
    lastScanEpochMs: Long?,
    onScanNow: () -> Unit,
    onStopScan: () -> Unit,
    onSelectCategory: (ResourceCategory) -> Unit,
    onOpenCrawler: () -> Unit,
    onSelectResource: (ResourceItem) -> Unit,
    onToggleSave: (ResourceItem, Boolean) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val savedIds = savedEntries.map { it.resourceId }.toSet()
    val verifiedItems = resources.filter { it.qualifiesForPrimary }
    val recentlyDiscovered = resources.take(8)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HeroBannerCard(
                    lastScanEpochMs = lastScanEpochMs ?: progress.lastScanEpochMs,
                    isRunning = progress.isRunning,
                    onScanNow = onScanNow,
                    onStopScan = onStopScan,
                    onOpenCrawler = onOpenCrawler
                )
            }

            item {
                AnimatedVisibility(visible = progress.isRunning || progress.pagesProcessed > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Radar,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (progress.isRunning) "Live Crawl Activity" else "Last Crawl Summary",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Text(
                                    text = "${progress.pagesProcessed} crawled · ${progress.newDiscoveries} new",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatCard(
                            label = "Verified Free (A+B)",
                            value = diagnostics.verifiedCount.toString(),
                            accentColor = TierAFg,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = "Total Indexed",
                            value = diagnostics.totalResources.toString(),
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatCard(
                            label = "Tier B · Eligible",
                            value = diagnostics.tierBCount.toString(),
                            accentColor = TierBFg,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = "Tier C · Logistics",
                            value = diagnostics.tierCCount.toString(),
                            accentColor = TierCFg,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = "Unverified (E)",
                            value = diagnostics.tierECount.toString(),
                            accentColor = TierEFg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Column {
                    Text(
                        text = "Explore Categories",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ResourceCategory.entries) { category ->
                            FilterChip(
                                selected = false,
                                onClick = { onSelectCategory(category) },
                                label = { Text(category.displayName, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.testTag("category_chip_${category.name}")
                            )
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
                        text = if (verifiedItems.isNotEmpty()) "Verified Free & Recent" else "Discovered Feed",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${diagnostics.activeConnectors}/${diagnostics.totalConnectors} connectors",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (recentlyDiscovered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        title = stringResource(R.string.empty_discover_title),
                        body = stringResource(R.string.empty_discover_body),
                        action = {
                            Button(
                                onClick = onScanNow,
                                modifier = Modifier.testTag("empty_scan_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_scan_now))
                            }
                        }
                    )
                }
            } else {
                items(recentlyDiscovered, key = { it.id }) { item ->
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
private fun HeroBannerCard(
    lastScanEpochMs: Long?,
    isRunning: Boolean,
    onScanNow: () -> Unit,
    onStopScan: () -> Unit,
    onOpenCrawler: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(196.dp)) {
            Image(
                painter = painterResource(id = R.drawable.hero_discovery_banner_1797800464138),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.25f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.hero_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.hero_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.widthIn(max = 260.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (lastScanEpochMs != null) "Last: ${formatShortDate(lastScanEpochMs)}" else "Never scanned",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "Local-first · No login",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isRunning) {
                            Button(
                                onClick = onStopScan,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("hero_stop_scan_button")
                            ) {
                                Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_stop))
                            }
                        } else {
                            Button(
                                onClick = onScanNow,
                                modifier = Modifier.testTag("hero_scan_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_scan_now))
                            }
                        }
                        FilledTonalButton(
                            onClick = onOpenCrawler,
                            modifier = Modifier.testTag("hero_crawler_button")
                        ) {
                            Text("Sources")
                        }
                    }
                }
            }
        }
    }
}
