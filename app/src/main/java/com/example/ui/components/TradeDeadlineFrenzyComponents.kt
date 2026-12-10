package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun TradeRumorTickerBanner(
    frenzyState: TradeDeadlineFrenzyState,
    isTradeOpen: Boolean,
    isDeadlineWeek: Boolean,
    onSimulateDeadlineRush: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rumors = frenzyState.rumorTicker
    var activeRumorIndex by remember(rumors.size) { mutableIntStateOf(0) }
    var expandFeed by remember { mutableStateOf(false) }

    LaunchedEffect(rumors.size) {
        if (rumors.size > 1) {
            while (true) {
                delay(3800L)
                activeRumorIndex = (activeRumorIndex + 1) % rumors.size
            }
        }
    }

    val currentRumor = rumors.getOrNull(activeRumorIndex % rumors.size.coerceAtLeast(1))
    val borderColor = when {
        frenzyState.activeDemands.isNotEmpty() -> CrimsonAlert
        isDeadlineWeek || frenzyState.isFrenzyActive -> GoldPrimary
        else -> CyanAccent.copy(alpha = 0.6f)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_trade_rumor_ticker"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.3.dp, borderColor),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            borderColor.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = borderColor,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (frenzyState.isFrenzyActive || isDeadlineWeek) "DEADLINE FRENZY" else "TRADE WIRE",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = if (borderColor == CrimsonAlert) Color.White else Color.Black,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = frenzyState.countdownLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = borderColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isTradeOpen) {
                    Button(
                        onClick = onSimulateDeadlineRush,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = Color.Black
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .testTag("btn_simulate_deadline_rush")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Deadline Rush",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            // Live Ticker Strip
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, borderColor.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (rumors.size > 1) {
                            activeRumorIndex = (activeRumorIndex + 1) % rumors.size
                        }
                    }
                    .testTag("trade_rumor_ticker_strip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentRumor != null) {
                        val heatColor = Color(currentRumor.heat.badgeHex)
                        Surface(
                            color = heatColor.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = currentRumor.heat.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = heatColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${currentRumor.reporterHandle} • ${currentRumor.timestampLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = GoldPrimary
                            )
                            Text(
                                text = currentRumor.headline,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = null,
                            tint = CyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "No breaking trade rumors yet. Tap 'Deadline Rush' or simulate regular season weeks to spark deadline chatter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (rumors.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${rumors.size} Rumor(s) on Wire • ${frenzyState.activeDemands.size} Live Star Demand(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    TextButton(
                        onClick = { expandFeed = !expandFeed },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("btn_toggle_rumor_wire")
                    ) {
                        Text(
                            text = if (expandFeed) "Hide Wire" else "All Rumors (${rumors.size})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = CyanAccent
                        )
                    }
                }

                AnimatedVisibility(visible = expandFeed) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rumor_ticker_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rumors.take(6).forEach { item ->
                            val hColor = Color(item.heat.badgeHex)
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, hColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(color = hColor.copy(alpha = 0.16f), shape = RoundedCornerShape(4.dp)) {
                                        Text(
                                            text = item.heat.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Black,
                                            color = hColor,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.reporterHandle} • ${item.timestampLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = GoldPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = item.headline,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SuperstarTradeDemandCard(
    demand: SuperstarTradeDemand,
    isTradeOpen: Boolean,
    onResolveChoice: (SuperstarDemandResolutionChoice) -> Unit,
    onOpenInTradeMachine: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = Color(demand.status.badgeHex)
    val isActive = demand.status == SuperstarDemandStatus.ACTIVE

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_superstar_trade_demand_${demand.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.5.dp, statusColor),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SUDDEN SUPERSTAR TRADE DEMAND • W${demand.weekIssued}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = statusColor,
                        letterSpacing = 0.7.sp
                    )
                    Text(
                        text = "${demand.playerName} (${demand.playerOverallRating} OVR ${demand.playerPosition} • \$${demand.playerSalaryMillions}M)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "From ${demand.currentFranchiseName} • Reason: ${demand.demandReason.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Surface(color = statusColor.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = demand.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = demand.publicStatement,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Preferred Suitors: ${demand.preferredDestinationNames.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldPrimary
                    )
                }
            }

            demand.suggestedBlockbusterProposal?.let { pkg ->
                val outgoingNames = pkg.teamASendsPlayers.joinToString(", ") { "${it.name} (${it.overallRating})" }
                val pickNames = pkg.teamASendsPicks.joinToString(", ") { "${it.year} R${it.round}" }
                Surface(
                    color = VioletAccent.copy(alpha = 0.11f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "PROPOSED BLOCKBUSTER: ${pkg.teamAName} ⇄ ${pkg.teamBName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = VioletAccent
                        )
                        Text(
                            text = "${pkg.teamAName} sends: ${listOf(outgoingNames, pickNames).filter { it.isNotBlank() }.joinToString(" + ")} • Fairness ${pkg.fairnessScore}%",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            if (isActive && isTradeOpen) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onResolveChoice(SuperstarDemandResolutionChoice.BROKER_BLOCKBUSTER) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldAccent,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_demand_broker_${demand.id}")
                        ) {
                            Text(
                                text = "Fast-Track Deal",
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenInTradeMachine,
                            border = BorderStroke(1.dp, GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_demand_machine_${demand.id}")
                        ) {
                            Text(
                                text = "Trade Machine",
                                color = GoldPrimary,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onResolveChoice(SuperstarDemandResolutionChoice.INVESTIGATE_TAMPERING) },
                            border = BorderStroke(1.dp, AmberWarning),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_demand_probe_${demand.id}")
                        ) {
                            Text(
                                text = "Tampering Probe",
                                color = AmberWarning,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { onResolveChoice(SuperstarDemandResolutionChoice.ENFORCE_CONTRACT) },
                            border = BorderStroke(1.dp, RoyalBlueAccent),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_demand_enforce_${demand.id}")
                        ) {
                            Text(
                                text = "Enforce Contract",
                                color = RoyalBlueAccent,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else if (!demand.resolutionNote.isNullOrBlank()) {
                Text(
                    text = demand.resolutionNote,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
            }
        }
    }
}

@Composable
fun HomeBoardroomSummonsCard(
    boardroomState: QuarterlyBoardroomState,
    onOpenBoardroom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pending = boardroomState.pendingMeeting
    val activeUltimatums = boardroomState.activeUltimatums
    if (pending == null && activeUltimatums.isEmpty() && !boardroomState.boardProbationActive) return

    val accent = when {
        boardroomState.boardProbationActive -> CrimsonAlert
        pending != null -> GoldPrimary
        else -> CyanAccent
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenBoardroom)
            .testTag("card_home_boardroom_summons"),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.13f)),
        border = BorderStroke(1.5.dp, accent),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AccountBalance,
                contentDescription = "Quarterly Boardroom Meeting",
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        pending != null -> "${pending.quarter.label.uppercase()} SUMMONS"
                        boardroomState.boardProbationActive -> "BOARD PROBATION ACTIVE"
                        else -> "ACTIVE OWNER ULTIMATUMS (${activeUltimatums.size})"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = accent
                )
                Text(
                    text = when {
                        pending != null -> "Owners await renewal vote (${pending.yesVotes}-${pending.noVotes}) & ${pending.proposedUltimatums.size} ultimatum goal(s)."
                        else -> activeUltimatums.firstOrNull()?.title ?: boardroomState.lastBoardroomHeadline
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onOpenBoardroom,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = if (accent == CrimsonAlert) Color.White else Color.Black
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_home_enter_boardroom")
            ) {
                Text(
                    text = if (pending != null) "Vote" else "Boardroom",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
fun HomeTradeDeadlineFrenzyCard(
    frenzyState: TradeDeadlineFrenzyState,
    onOpenTradeDesk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDemands = frenzyState.activeDemands
    if (!frenzyState.isFrenzyActive && activeDemands.isEmpty()) return

    val topDemand = activeDemands.firstOrNull()
    val topRumor = frenzyState.rumorTicker.firstOrNull()
    val accent = if (topDemand != null) CrimsonAlert else GoldPrimary

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenTradeDesk)
            .testTag("card_home_deadline_frenzy"),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.13f)),
        border = BorderStroke(1.5.dp, accent),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (topDemand != null) Icons.Default.LocalFireDepartment else Icons.Default.Bolt,
                contentDescription = "Trade Deadline Frenzy",
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (topDemand != null) {
                        "SUPERSTAR DEMAND • ${frenzyState.countdownLabel}"
                    } else {
                        "TRADE DEADLINE FRENZY • ${frenzyState.countdownLabel}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = accent
                )
                Text(
                    text = topDemand?.let {
                        "${it.playerName} (${it.playerOverallRating} OVR) demands trade from ${it.currentFranchiseName}!"
                    } ?: topRumor?.headline ?: frenzyState.lastFrenzyHeadline,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onOpenTradeDesk,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = if (accent == CrimsonAlert) Color.White else Color.Black
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_home_enter_trade_frenzy")
            ) {
                Text(
                    text = "Wire",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

