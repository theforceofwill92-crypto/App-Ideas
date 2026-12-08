package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.FiredOutcome
import com.example.model.FiringConditionReason
import com.example.model.LegacyScorePlaqueRecord
import com.example.model.SuccessorCandidate
import com.example.ui.theme.*

@Composable
fun CommissionerFiredGameOverScreen(
    leagueName: String,
    commissionerName: String,
    seasonYear: Int,
    seasonsCompleted: Int,
    firedOutcome: FiredOutcome?,
    fallbackSummaryHeadline: String?,
    onStartNewDynasty: () -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveReason = firedOutcome?.reason ?: FiringConditionReason.CONFLICT_OF_INTEREST_BREACH
    val titleText = effectiveReason.headlineTitle
    val bodyText = firedOutcome?.headline
        ?: fallbackSummaryHeadline
        ?: "The Board of Governors voted to terminate your commissionership of $leagueName in Season $seasonYear."
    val detailText = firedOutcome?.detailSummary ?: effectiveReason.thresholdSummary
    val metricLabel = firedOutcome?.triggerMetricLabel ?: effectiveReason.badgeText
    val reasonIcon = when (effectiveReason) {
        FiringConditionReason.OWNER_APPROVAL_COLLAPSE -> Icons.Default.ThumbDown
        FiringConditionReason.LEAGUE_CASH_INSOLVENCY -> Icons.Default.MoneyOff
        FiringConditionReason.TWO_YEAR_LOCKOUT -> Icons.Default.Lock
        FiringConditionReason.CONFLICT_OF_INTEREST_BREACH -> Icons.Default.Gavel
        FiringConditionReason.INTEGRITY_COLLAPSE -> Icons.Default.Shield
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_fired_for_conflict_of_interest"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("screen_commissioner_game_over"),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CrimsonAlert.copy(alpha = 0.13f)),
                    border = BorderStroke(2.dp, CrimsonAlert),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = reasonIcon,
                            contentDescription = effectiveReason.badgeText,
                            tint = CrimsonAlert,
                            modifier = Modifier.size(50.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = CrimsonAlert.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CrimsonAlert)
                            ) {
                                Text(
                                    text = "GAME OVER",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = CrimsonAlert,
                                    letterSpacing = 1.6.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = AmberWarning.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = effectiveReason.badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = AmberWarning,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = bodyText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "TRIGGER CONDITION: $metricLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = CrimsonAlert
                                )
                                Text(
                                    text = detailText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Tenure: $commissionerName • $leagueName • $seasonsCompleted Seasons (Ended Y$seasonYear)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GoldPrimary
                                )
                            }
                        }

                        Button(
                            onClick = onStartNewDynasty,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 50.dp)
                                .testTag("btn_start_new_dynasty")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Start New Dynasty",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        if (effectiveReason == FiringConditionReason.CONFLICT_OF_INTEREST_BREACH) {
                            OutlinedButton(
                                onClick = onStartNewDynasty,
                                border = BorderStroke(1.2.dp, GoldPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("btn_fired_start_new_league")
                            ) {
                                Text(
                                    text = "Start New League",
                                    color = GoldPrimary,
                                    fontWeight = FontWeight.Black,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SuccessorSelectionBottomSheetModal(
    leagueName: String,
    commissionerName: String,
    seasonsCompleted: Int,
    candidates: List<SuccessorCandidate>,
    onConfirmSuccessor: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCandidateId by remember(candidates) {
        mutableStateOf(candidates.firstOrNull()?.id ?: "")
    }

    CrisisDirectorBottomSheetFrame(
        accent = GoldPrimary,
        modalTestTag = "modal_successor_selection"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = "Announce Retirement",
                    tint = GoldPrimary,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "RETIREMENT & SUCCESSION PROTOCOL",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "Appoint Next Commissioner",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_cancel_successor_modal")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel Retirement",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            color = GoldPrimary.copy(alpha = 0.12f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "After $seasonsCompleted completed seasons leading $leagueName, $commissionerName is eligible to step down with full ceremonial honors. Choose 1 of 3 Board-vetted successors to receive your Legacy Score Plaque (0–1000).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(12.dp)
            )
        }

        candidates.forEachIndexed { index, candidate ->
            val selected = candidate.id == selectedCandidateId
            val accent = when (index) {
                0 -> CyanAccent
                1 -> EmeraldAccent
                else -> GoldPrimary
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_select_successor_$index")
                    .clickable { selectedCandidateId = candidate.id },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                ),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = candidate.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = candidate.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = accent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = candidate.archetypeTag,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = candidate.visionSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = candidate.quote,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SuccessorDeltaPill("Val +${candidate.projectedValuationBoostPct}%", GoldPrimary)
                        SuccessorDeltaPill(
                            "Int ${if (candidate.projectedIntegrityDelta >= 0) "+" else ""}${candidate.projectedIntegrityDelta}",
                            CyanAccent
                        )
                        SuccessorDeltaPill(
                            "Union ${if (candidate.projectedUnionDelta >= 0) "+" else ""}${candidate.projectedUnionDelta}",
                            if (candidate.projectedUnionDelta >= 0) EmeraldAccent else AmberWarning
                        )
                    }
                }
            }
        }

        Button(
            onClick = {
                if (selectedCandidateId.isNotBlank()) {
                    onConfirmSuccessor(selectedCandidateId)
                }
            },
            enabled = selectedCandidateId.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .testTag("btn_confirm_successor")
        ) {
            Icon(
                imageVector = Icons.Default.Verified,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Confirm Successor & Engrave Legacy Plaque",
                color = Color.Black,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun SuccessorDeltaPill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun LegacyScorePlaqueModal(
    plaque: LegacyScorePlaqueRecord,
    onStartNewDynasty: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .border(2.5.dp, GoldPrimary, RoundedCornerShape(22.dp))
                    .testTag("modal_legacy_score_plaque"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MilitaryTech,
                        contentDescription = "Legacy Score Plaque",
                        tint = GoldPrimary,
                        modifier = Modifier.size(48.dp)
                    )

                    Text(
                        text = "COMMISSIONER LEGACY SCORE PLAQUE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        letterSpacing = 1.4.sp,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = plaque.commissionerName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "${plaque.leagueName} (${plaque.sportType.displayName}) • ${plaque.startYear}–${plaque.endYear} (${plaque.seasonsCompleted} Seasons)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    // Big Score Badge
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.14f),
                        border = BorderStroke(1.5.dp, GoldPrimary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${plaque.legacyScore0To1000} / 1000",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                modifier = Modifier.testTag("text_legacy_plaque_score")
                            )
                            Text(
                                text = "Grade ${plaque.gradeLetter} • ${plaque.legacyTierTitle}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = EmeraldAccent
                            )
                        }
                    }

                    // 4 Pillar Breakdown
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlaquePillarBar("Longevity & Dynasty Milestones", plaque.longevityScore, 250, GoldPrimary)
                        PlaquePillarBar("Enterprise Valuation & Cash", plaque.valuationScore, 250, CyanAccent)
                        PlaquePillarBar("Institutional Integrity & Crisis Leadership", plaque.integrityScore, 250, EmeraldAccent)
                        PlaquePillarBar("Coalition & Competitive Parity", plaque.stabilityScore, 250, VioletAccent)
                    }

                    Surface(
                        color = EmeraldAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Appointed Successor: ${plaque.successorName}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = EmeraldLight
                            )
                            Text(
                                text = "${plaque.successorTitle} • Peak Valuation \$${plaque.peakValuationMillions}M • ${plaque.championshipsAwarded} Titles • ${plaque.crisesResolvedCount} Crises Resolved",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Enshrined in Local Storage Legacy Vault",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = GoldPrimary
                            )
                        }
                    }

                    Button(
                        onClick = onStartNewDynasty,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("btn_plaque_start_new_dynasty")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Start New Dynasty",
                            color = Color.Black,
                            fontWeight = FontWeight.Black
                        )
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_dismiss_legacy_plaque")
                    ) {
                        Text("Close Plaque", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaquePillarBar(
    label: String,
    score: Int,
    maxScore: Int,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$score / $maxScore",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { (score.toFloat() / maxScore.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}
