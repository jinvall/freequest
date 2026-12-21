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
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.freequest.core.model.ClaimStatus
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.core.model.SavedEntry
import com.example.freequest.platform.android.ExportFormat
import com.example.freequest.ui.components.EligibilityTierBadge
import com.example.freequest.ui.components.EmptyStatePanel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedScreen(
    resources: List<ResourceItem>,
    savedEntries: List<SavedEntry>,
    onSelectResource: (ResourceItem) -> Unit,
    onUpdateSaved: (String, String, String, ClaimStatus) -> Unit,
    onRemoveSaved: (ResourceItem) -> Unit,
    onExport: (ExportFormat) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit
) {
    val savedMap = savedEntries.associateBy { it.resourceId }
    val savedItems = resources.filter { it.id in savedMap.keys }
    val collections = listOf("All") + savedEntries.map { it.collectionName }.distinct().sorted()
    var activeCollection by remember { mutableStateOf("All") }
    var editingEntry by remember { mutableStateOf<Pair<ResourceItem, SavedEntry>?>(null) }

    val visibleItems = savedItems.filter { item ->
        activeCollection == "All" || savedMap[item.id]?.collectionName == activeCollection
    }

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
                        Text("Export & Local Backup", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExportFormat.entries.forEach { format ->
                                OutlinedButton(
                                    onClick = { onExport(format) },
                                    modifier = Modifier.testTag("export_${format.extension}_button")
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(format.label)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onBackup, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Backup DB", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(onClick = onRestore, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restore DB", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            if (collections.size > 1) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        collections.forEach { name ->
                            FilterChip(
                                selected = activeCollection == name,
                                onClick = { activeCollection = name },
                                label = { Text(name) }
                            )
                        }
                    }
                }
            }

            if (visibleItems.isEmpty()) {
                item {
                    EmptyStatePanel(
                        title = "No bookmarked resources",
                        body = "Bookmark discovered offers from Discover or Search to organize collections, track claim status, add private notes, and export reports."
                    )
                }
            } else {
                items(visibleItems, key = { it.id }) { item ->
                    val entry = savedMap[item.id] ?: return@items
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EligibilityTierBadge(tier = item.tier)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${entry.collectionName} · ${entry.status.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            if (entry.notes.isNotBlank()) {
                                Text(
                                    text = entry.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OutlinedButton(onClick = { onSelectResource(item) }) {
                                    Text("Evidence", maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(onClick = { editingEntry = item to entry }) {
                                    Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Notes", maxLines = 1, softWrap = false)
                                }
                                TextButton(onClick = { onRemoveSaved(item) }) {
                                    Text("Remove", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    editingEntry?.let { (item, entry) ->
        var collection by remember(entry) { mutableStateOf(entry.collectionName) }
        var notes by remember(entry) { mutableStateOf(entry.notes) }
        var status by remember(entry) { mutableStateOf(entry.status) }
        AlertDialog(
            onDismissRequest = { editingEntry = null },
            title = { Text("Update Saved Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = collection,
                        onValueChange = { collection = it },
                        label = { Text("Collection") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Private Notes") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ClaimStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSaved(item.id, collection, notes, status)
                        editingEntry = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingEntry = null }) { Text("Cancel") }
            }
        )
    }
}
