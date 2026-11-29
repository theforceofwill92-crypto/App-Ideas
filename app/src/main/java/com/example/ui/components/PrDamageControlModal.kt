package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun PrDamageControlModal(
    prState: PrDamageControlState,
    sponsorsState: LeagueSponsorsState,
    currentFanSentiment: Int,
    ownerApprovalRating: Int,
    cashReservesMillions: Long,
    currentYear: Int,
    onExecuteAction: (PrDamageActionType) -> Unit,
    onDismiss: () -> Unit
) {
    val activeMoralityWarnings = sponsorsState.allActiveContracts().count { it.hasMoralityWarning } +
        (if (sponsorsState.activeUltimatum != null) 1 else 0) +
        (if (sponsorsState.activeLeagueScandal != null) 1 else 0)

    val sentimentColor = when {
        currentFanSentiment >= 72 -> CyanAccent
        currentFanSentiment >= 45 -> GoldPrimary
        else -> CrimsonAlert
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .border(2.dp, CyanAccent, RoundedCornerShape(20.dp))
                .testTag("modal_pr_damage_control"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "COMMISSIONER CRISIS COMMUNICATIONS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = CyanAccent,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "PR Damage Control",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_pr_damage_control")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close PR Damage Control"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Telemetry Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PrStatPill(
                        label = "FAN SENTIMENT",
                        value = "$currentFanSentiment%",
                        accent = sentimentColor,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pr_stat_sentiment")
                    )
                    PrStatPill(
                        label = "OWNERS",
                        value = "$ownerApprovalRating%",
                        accent = if (ownerApprovalRating >= 60) GoldPrimary else CrimsonAlert,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pr_stat_owners")
                    )
                    PrStatPill(
                        label = "LEAGUE CASH",
                        value = "\$${cashReservesMillions}M",
                        accent = EmeraldAccent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pr_stat_cash")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Active seasonal modifiers
                if (prState.ticketConcessionCapActiveThisSeason ||
                    prState.isSponsorRulePassingBlocked(currentYear) ||
                    activeMoralityWarnings > 0
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (prState.ticketConcessionCapActiveThisSeason) {
                            Surface(
                                color = AmberWarning.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_pr_ticket_cap_active")
                            ) {
                                Text(
                                    text = "ACTIVE CAP: Ticket & Concession prices capped (-20% stadium revenue this season)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberWarning,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (prState.isSponsorRulePassingBlocked(currentYear)) {
                            Surface(
                                color = CrimsonAlert.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_pr_sponsor_rules_blocked")
                            ) {
                                Text(
                                    text = "RULE FREEZE: Emergency Apology blocks passing new sponsor rules until ${prState.sponsorRulesBlockedUntilYear}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CrimsonAlert,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (activeMoralityWarnings > 0) {
                            Surface(
                                color = GoldPrimary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("badge_pr_morality_warnings")
                            ) {
                                Text(
                                    text = "$activeMoralityWarnings active sponsor morality / scandal warning(s) — Charity & Youth Tour clears all",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text(
                    text = prState.lastActionNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("pr_last_action_note")
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("pr_actions_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PrDamageActionType.entries, key = { it.name }) { action ->
                        val blocker = prState.availabilityError(
                            type = action,
                            currentFanSentiment = currentFanSentiment,
                            cashReservesMillions = cashReservesMillions
                        )
                        val (previewGain, isDiminished) = prState.previewSentimentGain(action)
                        val tracker = prState.trackerFor(action)
                        val isEnabled = blocker == null
                        val accent = when (action) {
                            PrDamageActionType.CAP_TICKET_CONCESSION_PRICES -> GoldPrimary
                            PrDamageActionType.FREE_BROADCAST_WEEKEND -> CyanAccent
                            PrDamageActionType.PUBLICLY_BLAME_OWNERS -> AmberWarning
                            PrDamageActionType.CHARITY_AND_YOUTH_TOUR -> EmeraldAccent
                            PrDamageActionType.EMERGENCY_APOLOGY_PRESS_CONFERENCE -> CrimsonAlert
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.2.dp,
                                    if (isEnabled) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                    RoundedCornerShape(14.dp)
                                )
                                .testTag("pr_action_card_${action.name}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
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
                                    Text(
                                        text = action.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = (if (isDiminished) AmberWarning else accent).copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (isDiminished) {
                                                "DIMINISHED +$previewGain"
                                            } else {
                                                "+$previewGain Sentiment"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = if (isDiminished) AmberWarning else accent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = action.shortBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )

                                Text(
                                    text = action.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (isDiminished) {
                                    Text(
                                        text = "Diminishing Returns (${tracker.diminishingReturnsTurnsRemaining} turn window): reduced from +${action.baseFanSentimentGain} to +$previewGain.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberWarning,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("pr_diminished_note_${action.name}")
                                    )
                                }

                                Button(
                                    onClick = { onExecuteAction(action) },
                                    enabled = isEnabled,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        disabledContainerColor = MaterialTheme.colorScheme.surface
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_pr_action_${action.name}")
                                ) {
                                    val useWhiteText = accent == CrimsonAlert
                                    Text(
                                        text = blocker ?: "Deploy (+$previewGain Sentiment)",
                                        color = when {
                                            !isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                            useWhiteText -> Color.White
                                            else -> Color.Black
                                        },
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (prState.actionHistory.isNotEmpty()) {
                        item(key = "pr_history_header") {
                            Text(
                                text = "RECENT PR INTERVENTIONS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(prState.actionHistory.take(5), key = { it.id }) { entry ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Y${entry.seasonYear} W${entry.weekNumber} • ${entry.summary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(10.dp)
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
private fun PrStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ActiveLeagueScandalCard(
    incident: LeagueScandalIncident,
    cashReservesMillions: Long,
    onResolveChoice: (LeagueScandalInterventionChoice) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(incident.severity.badgeColorHex)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, accent, RoundedCornerShape(16.dp))
            .testTag("card_active_league_scandal"),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "League Scandal",
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${incident.severity.label} • ${incident.weeksUntilPenalty}W TO PENALTY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = accent,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = incident.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Text(
                text = incident.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (incident.affectedSponsorNames.isNotEmpty()) {
                Text(
                    text = "Sponsors Rattled: ${incident.affectedSponsorNames.joinToString(", ")} (Risk: -${incident.severity.unaddressedPayoutPenaltyPct}% payout if unaddressed)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = CrimsonAlert
                )
            }

            LeagueScandalInterventionChoice.entries.forEach { choice ->
                val canAfford = choice.cashCostMillions <= 0L || cashReservesMillions >= choice.cashCostMillions
                if (choice == LeagueScandalInterventionChoice.STONEWALL_IGNORE) {
                    OutlinedButton(
                        onClick = { onResolveChoice(choice) },
                        border = BorderStroke(1.2.dp, CrimsonAlert),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_scandal_${choice.name}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = choice.title,
                                color = CrimsonAlert,
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = choice.subtitle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = { onResolveChoice(choice) },
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (choice == LeagueScandalInterventionChoice.AUDIT_AND_SANCTIONS) GoldPrimary else CyanAccent
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_scandal_${choice.name}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (canAfford) choice.title else "${choice.title} (Need \$${choice.cashCostMillions}M)",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = choice.subtitle,
                                color = Color.Black.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}
