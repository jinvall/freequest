package com.example.freequest.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.ui.AiAuditUiState
import com.example.freequest.ui.components.EligibilityTierBadge
import com.example.freequest.ui.components.ScoreBarRow
import com.example.freequest.ui.components.formatShortDate
import com.example.ui.theme.TierAFg
import com.example.ui.theme.TierDFg
import com.example.ui.theme.TierEFg

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourceDetailSheet(
    item: ResourceItem,
    isSaved: Boolean,
    aiAuditState: AiAuditUiState,
    onDismiss: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onRunAiAudit: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAuditing = aiAuditState is AiAuditUiState.Running && aiAuditState.resourceId == item.id

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EligibilityTierBadge(tier = item.tier, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Risk: ${item.scores.riskLevel.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(text = item.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "${item.provider} · ${item.sourceWebsite} · ${item.category.displayName}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(text = item.description, style = MaterialTheme.typography.bodyMedium)

            // Action row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onOpenUrl(item.directClaimUrl) },
                    modifier = Modifier.weight(1f).testTag("detail_open_claim_url")
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Source", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onToggleSave,
                    modifier = Modifier.testTag("detail_bookmark_button")
                ) {
                    Icon(
                        if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isSaved) "Saved" else "Save", maxLines = 1, softWrap = false)
                }
            }

            item.termsUrl?.let { terms ->
                OutlinedButton(
                    onClick = { onOpenUrl(terms) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Inspect Terms & Eligibility Page")
                }
            }

            // Explanation block
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Why it got Tier ${item.tier.code}", style = MaterialTheme.typography.titleSmall)
                    Text(item.explanation, style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Last verified: ${formatShortDate(item.lastVerifiedAtEpochMs)} · Availability: ${item.availability.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Transparent score breakdown
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Transparent Verification Scores (${item.scores.compositeScore}/100)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    ScoreBarRow("Zero-Cost Eligibility", item.scores.zeroCostEligibility)
                    ScoreBarRow("Source Credibility", item.scores.sourceCredibility)
                    ScoreBarRow("Evidence Completeness", item.scores.evidenceCompleteness)
                    ScoreBarRow("Availability Confidence", item.scores.availabilityConfidence)
                    ScoreBarRow("Freshness", item.scores.freshnessScore)
                }
            }

            // AI-Assisted Hidden-Fee Auditor (Firebase AI Logic)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI Hidden-Fee Auditor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Conservative audit — never invents missing details",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = onRunAiAudit,
                            enabled = !isAuditing,
                            modifier = Modifier.testTag("run_ai_audit_button")
                        ) {
                            if (isAuditing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Audit", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    if (aiAuditState is AiAuditUiState.Error && aiAuditState.resourceId == item.id) {
                        Text(
                            text = aiAuditState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    item.aiAudit?.let { audit ->
                        Text(
                            text = "Suggested: Tier ${audit.suggestedTier.code} (${audit.suggestedTier.label}) · Confidence ${(audit.confidence * 100).toInt()}% · ${audit.modelUsed}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(audit.rationale, style = MaterialTheme.typography.bodySmall)
                        if (audit.hiddenConditionsFound.isNotEmpty()) {
                            Text(
                                text = "Hidden conditions: ${audit.hiddenConditionsFound.joinToString("; ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TierDFg
                            )
                        }
                        if (audit.unknownConditions.isNotEmpty()) {
                            Text(
                                text = "Remains UNKNOWN: ${audit.unknownConditions.joinToString("; ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TierEFg
                            )
                        }
                    }
                }
            }

            // Mandatory gate checklist
            Text("Mandatory Zero-Cost Gate Audit", style = MaterialTheme.typography.titleSmall)
            item.gateChecks.forEach { gate ->
                val (icon, tint) = when (gate.passed) {
                    true -> Icons.Outlined.CheckCircle to TierAFg
                    false -> Icons.Outlined.ErrorOutline to TierDFg
                    null -> Icons.Outlined.HelpOutline to TierEFg
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(gate.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text(gate.evidence, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Evidence excerpts
            if (item.evidenceExcerpts.isNotEmpty()) {
                Text("Captured Evidence Excerpts", style = MaterialTheme.typography.titleSmall)
                item.evidenceExcerpts.forEach { ex ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(ex.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("\"${ex.text}\"", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (item.alternateSources.isNotEmpty()) {
                Text(
                    text = "Consolidated duplicate sources: ${item.alternateSources.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
