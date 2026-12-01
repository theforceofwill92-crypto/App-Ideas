package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.HistoricalMergerOutcomeType
import com.example.model.MergerNegotiationProposal
import com.example.model.MergerScope
import com.example.model.MergerStructure
import com.example.model.MergerTerms
import com.example.model.RivalLeague
import com.example.model.RivalLeagueEngine
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RivalMergerNegotiationModal(
    rivalLeague: RivalLeague,
    rejectionFeedback: String?,
    onSubmitProposal: (MergerNegotiationProposal) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedScope by remember { mutableStateOf(MergerScope.ALL_TEAMS) }
    var selectedStructure by remember { mutableStateOf(MergerStructure.UNIFIED_LEAGUE) }
    var selectedTerms by remember { mutableStateOf(MergerTerms.EQUAL_PARTNERS) }

    val proposal = remember(selectedScope, selectedStructure, selectedTerms) {
        MergerNegotiationProposal(
            scope = selectedScope,
            structure = selectedStructure,
            terms = selectedTerms
        )
    }
    val evaluation = remember(rivalLeague.capital, rivalLeague.hype, rivalLeague.isActive, proposal) {
        RivalLeagueEngine.evaluateMergerProposal(rivalLeague = rivalLeague, proposal = proposal)
    }
    val outcomeColor = when (evaluation.projectedOutcome) {
        HistoricalMergerOutcomeType.AFL_NFL_EQUAL_MERGER -> GoldPrimary
        HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE -> CyanAccent
        HistoricalMergerOutcomeType.NBA_SELECTIVE_ABSORPTION -> EmeraldAccent
        HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION -> CrimsonAlert
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .heightIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .border(1.5.dp, GoldPrimary.copy(alpha = 0.75f), RoundedCornerShape(22.dp))
                .testTag("rival_merger_negotiation_modal"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(GoldPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Handshake,
                                contentDescription = "Historical Merger Summit",
                                tint = GoldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "HISTORICAL MERGER NEGOTIATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.9.sp
                            )
                            Text(
                                text = "${rivalLeague.name} Peace Summit",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_merger_negotiation")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Merger Negotiation",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Rival Leverage Card
                    val levColor = when {
                        evaluation.rivalLeverage > 70 -> CrimsonAlert
                        evaluation.rivalLeverage > 40 -> AmberWarning
                        else -> EmeraldAccent
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, levColor.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("merger_rival_leverage_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "RIVAL BARGAINING LEVERAGE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = levColor
                                )
                                Text(
                                    text = "${evaluation.rivalLeverage}/100",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = levColor,
                                    modifier = Modifier.testTag("text_merger_rival_leverage")
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (evaluation.rivalLeverage / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = levColor,
                                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Capital: \$${rivalLeague.capital}M • Hype: ${rivalLeague.hype}/100",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (evaluation.rivalLeverage > 40) "Harsh Terms Blocked (>40)" else "Harsh Terms Vulnerable (<=40)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = levColor
                                )
                            }
                        }
                    }

                    // Rejection banner if rival AI rejected the previous proposal
                    if (!rejectionFeedback.isNullOrBlank()) {
                        Surface(
                            color = CrimsonAlert.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_merger_rejection")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Proposal Rejected",
                                    tint = CrimsonAlert,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = rejectionFeedback,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // 1. Scope Toggle
                    MergerTermGroupSection(
                        title = "1. FRANCHISE SCOPE",
                        modifier = Modifier.testTag("merger_scope_group")
                    ) {
                        MergerScope.entries.forEach { scope ->
                            MergerToggleOptionRow(
                                label = scope.title,
                                subtitle = scope.subtitle,
                                selected = selectedScope == scope,
                                accent = CyanAccent,
                                tag = "btn_merger_scope_${scope.name}",
                                onClick = { selectedScope = scope }
                            )
                        }
                    }

                    // 2. Structure Toggle
                    MergerTermGroupSection(
                        title = "2. LEAGUE & RULE STRUCTURE",
                        modifier = Modifier.testTag("merger_structure_group")
                    ) {
                        MergerStructure.entries.forEach { structure ->
                            MergerToggleOptionRow(
                                label = structure.title,
                                subtitle = structure.subtitle,
                                selected = selectedStructure == structure,
                                accent = RoyalBlueAccent,
                                tag = "btn_merger_structure_${structure.name}",
                                onClick = { selectedStructure = structure }
                            )
                        }
                    }

                    // 3. Financial & Reclaim Terms Toggle
                    MergerTermGroupSection(
                        title = "3. FINANCIAL & ROSTER TERMS",
                        modifier = Modifier.testTag("merger_terms_group")
                    ) {
                        MergerTerms.entries.forEach { terms ->
                            MergerToggleOptionRow(
                                label = terms.title,
                                subtitle = terms.subtitle,
                                selected = selectedTerms == terms,
                                accent = if (terms.isHarsh) CrimsonAlert else EmeraldAccent,
                                tag = "btn_merger_terms_${terms.name}",
                                onClick = { selectedTerms = terms }
                            )
                        }
                    }

                    // Projected Outcome & Rival AI Stance Card
                    Surface(
                        color = outcomeColor.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, outcomeColor.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_merger_projection")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.HistoryEdu,
                                        contentDescription = null,
                                        tint = outcomeColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = evaluation.projectedOutcome.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = outcomeColor
                                    )
                                }
                                Surface(
                                    color = if (evaluation.willAccept) EmeraldAccent.copy(alpha = 0.2f) else CrimsonAlert.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (evaluation.willAccept) "RIVAL WILL ACCEPT" else "LIKELY REJECTED",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = if (evaluation.willAccept) EmeraldAccent else CrimsonAlert,
                                        modifier = Modifier
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                            .testTag("badge_merger_ai_stance")
                                    )
                                }
                            }
                            Text(
                                text = evaluation.projectedOutcome.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("text_projected_merger_outcome")
                            )
                            Text(
                                text = evaluation.projectedOutcome.headlineSummary,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (evaluation.rejectionReason != null) {
                                Text(
                                    text = evaluation.rejectionReason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonAlert
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_cancel_merger_proposal")
                    ) {
                        Text("Back", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onSubmitProposal(proposal) },
                        enabled = rivalLeague.isActive,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (evaluation.willAccept) GoldPrimary else CrimsonAlert,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_submit_merger_proposal")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (evaluation.willAccept) "Ratify Merger Pact" else "Table Ultimatum",
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MergerTermGroupSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = GoldPrimary,
            letterSpacing = 0.8.sp
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

@Composable
private fun MergerToggleOptionRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = accent)
            )
        }
    }
}
