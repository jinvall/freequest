package com.example.freequest.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.freequest.core.model.CrawlLogEntry
import com.example.freequest.core.model.DiagnosticsSnapshot
import com.example.freequest.core.model.NotificationPreferences
import com.example.freequest.core.model.TestSuiteResult
import com.example.freequest.ui.components.MetricStatCard
import com.example.freequest.ui.components.formatShortDate
import com.example.ui.theme.TierAFg
import com.example.ui.theme.TierBFg
import com.example.ui.theme.TierCFg
import com.example.ui.theme.TierDFg
import com.example.ui.theme.TierEFg
import com.example.ui.theme.TierFFg

@Composable
fun DiagnosticsScreen(
    diagnostics: DiagnosticsSnapshot,
    logs: List<CrawlLogEntry>,
    testResults: List<TestSuiteResult>,
    notificationPrefs: NotificationPreferences,
    onRunTests: () -> Unit,
    onClearLogs: () -> Unit,
    onUpdateNotifications: (NotificationPreferences) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val dbKb = diagnostics.databaseSizeBytes / 1024L

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("System Health", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricStatCard(
                            label = "Network",
                            value = if (diagnostics.networkConnected) "Online" else "Offline",
                            accentColor = if (diagnostics.networkConnected) TierAFg else TierDFg,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            label = "SQLite Size",
                            value = "${dbKb} KB",
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricStatCard(
                            label = "RAM Used",
                            value = "${diagnostics.memoryUsedMb} MB",
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard("Connectors", "${diagnostics.activeConnectors}/${diagnostics.totalConnectors}", TierAFg, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricStatCard("Queued URLs", diagnostics.queuedUrls.toString(), TierBFg, Modifier.weight(1f))
                        MetricStatCard("Failed URLs", diagnostics.failedUrls.toString(), TierDFg, Modifier.weight(1f))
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
                        Text("Zero-Cost Tier Distribution", style = MaterialTheme.typography.titleMedium)
                        TierRow("Tier A · Unconditionally Free", diagnostics.tierACount, TierAFg)
                        TierRow("Tier B · Nonfinancial Eligibility", diagnostics.tierBCount, TierBFg)
                        TierRow("Tier C · Logistical Costs", diagnostics.tierCCount, TierCFg)
                        TierRow("Tier D · Financially Conditional", diagnostics.tierDCount, TierDFg)
                        TierRow("Tier E · Unverified / Unknown", diagnostics.tierECount, TierEFg)
                        TierRow("Tier F · Rejected", diagnostics.tierFCount, TierFFg)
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
                        Text("Configurable Alerts (No Promos)", style = MaterialTheme.typography.titleMedium)
                        ToggleRow(
                            title = "Enable discovery notifications",
                            checked = notificationPrefs.enabled,
                            onChange = { enabled ->
                                if (enabled) onRequestNotificationPermission()
                                onUpdateNotifications(notificationPrefs.copy(enabled = enabled))
                            }
                        )
                        if (notificationPrefs.enabled) {
                            ToggleRow("New qualifying offers (A+B)", notificationPrefs.newQualifyingOffers) {
                                onUpdateNotifications(notificationPrefs.copy(newQualifyingOffers = it))
                            }
                            ToggleRow("Financial assistance & grants", notificationPrefs.financialAssistance) {
                                onUpdateNotifications(notificationPrefs.copy(financialAssistance = it))
                            }
                            ToggleRow("Eligibility / terms changes", notificationPrefs.termsChanges) {
                                onUpdateNotifications(notificationPrefs.copy(termsChanges = it))
                            }
                            ToggleRow("Saved offers unavailable", notificationPrefs.savedUnavailable) {
                                onUpdateNotifications(notificationPrefs.copy(savedUnavailable = it))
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Deterministic Verification Suite", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Isolated test fixtures (never added to live database)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Button(
                                onClick = onRunTests,
                                modifier = Modifier.testTag("run_verification_suite_button")
                            ) {
                                Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Run Tests", maxLines = 1, softWrap = false)
                            }
                        }

                        if (testResults.isNotEmpty()) {
                            val passed = testResults.count { it.passed }
                            Text(
                                text = "Result: $passed / ${testResults.size} passed",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (passed == testResults.size) TierAFg else TierDFg
                            )
                            testResults.forEach { res ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (res.passed) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                        contentDescription = if (res.passed) "Passed" else "Failed",
                                        tint = if (res.passed) TierAFg else TierDFg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${res.category}: ${res.testName}", style = MaterialTheme.typography.bodySmall)
                                        Text(res.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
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
                        text = "Audit & Crawl Logs (${logs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearLogs) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear logs")
                    }
                }
            }

            if (logs.isEmpty()) {
                item {
                    Text(
                        text = "No crawl events logged yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "[${log.level}] ${log.domain}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (log.level) {
                                        "ERROR" -> TierDFg
                                        "ROBOTS", "RATE_LIMIT", "WARN" -> TierCFg
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatShortDate(log.timestampEpochMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(log.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun TierRow(label: String, count: Int, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
