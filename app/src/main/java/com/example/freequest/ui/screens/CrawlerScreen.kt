package com.example.freequest.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.freequest.core.model.ConnectorConfig
import com.example.freequest.core.model.CrawlProgressState
import com.example.freequest.core.model.CrawlStrategy
import com.example.freequest.core.model.ResourceCategory
import com.example.freequest.core.model.ScanSchedule
import com.example.freequest.storage.AppPreferences
import com.example.freequest.ui.components.formatShortDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CrawlerScreen(
    progress: CrawlProgressState,
    connectors: List<ConnectorConfig>,
    preferences: AppPreferences,
    onStartScan: () -> Unit,
    onPauseScan: () -> Unit,
    onResumeScan: () -> Unit,
    onStopScan: () -> Unit,
    onSubmitUrl: (String, ResourceCategory) -> Unit,
    onToggleConnector: (ConnectorConfig, Boolean) -> Unit,
    onAddConnector: (String, String, String, ResourceCategory) -> Unit,
    onDeleteConnector: (String) -> Unit,
    onSetSchedule: (ScanSchedule) -> Unit,
    onSetStrategy: (CrawlStrategy) -> Unit,
    onSetMaxDepth: (Int) -> Unit,
    onSetRespectRobots: (Boolean) -> Unit
) {
    var targetUrl by remember { mutableStateOf("") }
    var targetCategory by remember { mutableStateOf(ResourceCategory.DIGITAL_PRODUCTS) }
    var showAddConnector by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Crawler Control Center", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (progress.isRunning) (if (progress.isPaused) "PAUSED" else "RUNNING") else "IDLE",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (progress.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = progress.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (progress.isRunning) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            if (progress.currentDomain.isNotBlank()) {
                                Text(
                                    text = "Domain: ${progress.currentDomain}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TelemetryBadge("Processed", progress.pagesProcessed.toString(), Modifier.weight(1f))
                            TelemetryBadge("Queued", progress.pagesQueued.toString(), Modifier.weight(1f))
                            TelemetryBadge("New", progress.newDiscoveries.toString(), Modifier.weight(1f))
                            TelemetryBadge("Dupes", progress.duplicatesConsolidated.toString(), Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TelemetryBadge("Rejected", progress.rejectedCount.toString(), Modifier.weight(1f))
                            TelemetryBadge("Errors", progress.errorCount.toString(), Modifier.weight(1f))
                            TelemetryBadge("429 Backoff", progress.rateLimitEvents.toString(), Modifier.weight(1f))
                            TelemetryBadge("Robots Skip", progress.robotsBlockedEvents.toString(), Modifier.weight(1f))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!progress.isRunning) {
                                Button(
                                    onClick = onStartScan,
                                    modifier = Modifier.testTag("crawler_start_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start Scan")
                                }
                            } else {
                                if (progress.isPaused) {
                                    Button(onClick = onResumeScan) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Resume")
                                    }
                                } else {
                                    OutlinedButton(onClick = onPauseScan) {
                                        Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Pause")
                                    }
                                }
                                Button(
                                    onClick = onStopScan,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stop")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Submit Targeted URL", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = targetUrl,
                            onValueChange = { targetUrl = it },
                            placeholder = { Text("https://example.org/free-resource") },
                            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("submit_url_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Category: ${targetCategory.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    if (targetUrl.isNotBlank()) {
                                        onSubmitUrl(targetUrl, targetCategory)
                                        targetUrl = ""
                                    }
                                },
                                modifier = Modifier.testTag("submit_url_button")
                            ) {
                                Text("Crawl URL")
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Schedule & Politeness", style = MaterialTheme.typography.titleMedium)
                        Text("WorkManager Background Schedule", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ScanSchedule.entries.forEach { s ->
                                FilterChip(
                                    selected = preferences.schedule == s,
                                    onClick = { onSetSchedule(s) },
                                    label = { Text(s.label) }
                                )
                            }
                        }

                        Text("Traversal Strategy & Depth", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CrawlStrategy.entries.forEach { st ->
                                FilterChip(
                                    selected = preferences.crawlStrategy == st,
                                    onClick = { onSetStrategy(st) },
                                    label = { Text(st.label) }
                                )
                            }
                            listOf(0, 1, 2).forEach { depth ->
                                FilterChip(
                                    selected = preferences.maxCrawlDepth == depth,
                                    onClick = { onSetMaxDepth(depth) },
                                    label = { Text("Depth $depth") }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Respect robots.txt", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Enforces Allow/Disallow & Crawl-delay directives automatically",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.respectRobotsTxt,
                                onCheckedChange = onSetRespectRobots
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
                    Text("Source Connectors (${connectors.size})", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = { showAddConnector = true },
                        modifier = Modifier.testTag("add_connector_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Source")
                    }
                }
            }

            items(connectors, key = { it.id }) { conn ->
                ConnectorCard(
                    connector = conn,
                    onToggle = { enabled -> onToggleConnector(conn, enabled) },
                    onDelete = if (conn.id.startsWith("custom_")) ({ onDeleteConnector(conn.id) }) else null
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showAddConnector) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("RSS") }
        AlertDialog(
            onDismissRequest = { showAddConnector = false },
            title = { Text("Add Public Source Connector") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Feed or Page URL (https://)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("RSS", "SITEMAP", "DIRECTORY").forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddConnector(name, url, type, ResourceCategory.DIGITAL_PRODUCTS)
                        showAddConnector = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddConnector = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TelemetryBadge(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun ConnectorCard(
    connector: ConnectorConfig,
    onToggle: (Boolean) -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(connector.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${connector.type} · Trust ${connector.trustScore} · ${connector.itemsDiscovered} found",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete connector", modifier = Modifier.size(18.dp))
                        }
                    }
                    Switch(checked = connector.enabled, onCheckedChange = onToggle)
                }
            }
            Text(
                text = connector.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = connector.seedUrl,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (connector.lastSuccessAtEpochMs != null) {
                Text(
                    text = "Last crawled ${formatShortDate(connector.lastSuccessAtEpochMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
