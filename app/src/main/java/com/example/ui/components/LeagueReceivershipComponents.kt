package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BlockbusterTradeVetoEvent
import com.example.model.BlockbusterVetoChoice
import com.example.model.Franchise
import com.example.model.FranchiseReceivershipRecord
import com.example.model.FranchiseSaleAuctionSession
import com.example.model.FranchiseSaleBuyerType
import com.example.model.LeagueReceivershipEngine
import com.example.model.LeagueTakeoverCrisisEvent
import com.example.model.OwnerNoConfidenceTribunal
import com.example.model.TribunalResolutionChoice
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.GoldPrimary
import kotlin.math.roundToInt

@Composable
fun LeagueTakeoverCrisisCard(
    event: LeagueTakeoverCrisisEvent,
    cashReservesMillions: Long,
    onAssumeReceivership: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_league_takeover_crisis"),
        colors = CardDefaults.cardColors(containerColor = CrimsonAlert.copy(alpha = 0.14f)),
        border = BorderStroke(1.5.dp, CrimsonAlert),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = "League Takeover Crisis",
                    tint = CrimsonAlert,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LEAGUE TAKEOVER CRISIS • ${event.reason.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = CrimsonAlert,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "${event.franchiseName} (${event.ownerName})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = event.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Reserve Buyout: -\$${event.upfrontTakeoverCostMillions}M",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AmberWarning
                    )
                    Text(
                        text = "Drain: -\$${event.weeklyOperatingLossMillions}M/wk • -2 Owner/wk",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CrimsonAlert
                    )
                }
            }

            Button(
                onClick = onAssumeReceivership,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("btn_assume_receivership")
            ) {
                Text(
                    text = "Assume League Receivership (-\$$TAKEOVER_LABEL M • Reserve: \$${cashReservesMillions}M)",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

private const val TAKEOVER_LABEL = LeagueReceivershipEngine.TAKEOVER_COST_MILLIONS

@Composable
fun BlockbusterTradeVetoCard(
    event: BlockbusterTradeVetoEvent,
    onSelectChoice: (BlockbusterVetoChoice) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_blockbuster_trade_veto"),
        colors = CardDefaults.cardColors(containerColor = AmberWarning.copy(alpha = 0.13f)),
        border = BorderStroke(1.5.dp, AmberWarning),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Gavel,
                    contentDescription = "Blockbuster Trade Veto",
                    tint = AmberWarning,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BLOCKBUSTER TRADE VETO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = AmberWarning,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "${event.poachingFranchiseName} targets ${event.starPlayerName} (${event.starPlayerOvr} OVR)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                text = event.offerSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSelectChoice(BlockbusterVetoChoice.VETO_TRADE) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_veto_blockbuster_trade")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Veto Trade",
                            color = Color.Black,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "-10 Union • -10 Big Mkt • +15 Conflict",
                            color = Color.Black.copy(alpha = 0.82f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }

                OutlinedButton(
                    onClick = { onSelectChoice(BlockbusterVetoChoice.APPROVE_TRADE) },
                    border = BorderStroke(1.dp, CrimsonAlert),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("btn_approve_blockbuster_trade")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Allow Trade",
                            color = CrimsonAlert,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "-15% Sale Value",
                            color = CrimsonAlert.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InterimOwnerModal(
    franchise: Franchise,
    record: FranchiseReceivershipRecord?,
    cashReservesMillions: Long,
    fullSeasonWeeks: Int,
    activeBlockbusterVeto: BlockbusterTradeVetoEvent?,
    onSlashPayroll: () -> Unit,
    onAppointBlindTrust: () -> Unit,
    onRecuseFromDraftLottery: () -> Unit,
    onTriggerPoachCheck: () -> Unit,
    onResolveBlockbusterVeto: (BlockbusterVetoChoice) -> Unit,
    onOpenSaleAuction: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("modal_interim_owner"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, CyanAccent)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = "Interim Owner Controls",
                        tint = CyanAccent,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "INTERIM OWNER DESK",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = CyanAccent
                        )
                        Text(
                            text = franchise.teamFullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val weeks = record?.weeksInReceivership ?: franchise.weeksHeld
                        val target = record?.auctionTargetWeeks ?: 10
                        val salePct = record?.saleValuePct ?: 100
                        val cumLoss = record?.cumulativeOperatingLossMillions ?: LeagueReceivershipEngine.TAKEOVER_COST_MILLIONS
                        val conflictPct = franchise.conflictMeter.coerceIn(0.0, 100.0)
                        val conflictColor = when {
                            conflictPct >= 80.0 -> CrimsonAlert
                            conflictPct >= 50.0 -> AmberWarning
                            else -> EmeraldAccent
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Conflict of Interest Meter",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${conflictPct.roundToInt()}/100 • Held ${franchise.weeksHeld}/${fullSeasonWeeks}w",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = conflictColor,
                                modifier = Modifier.testTag("text_conflict_and_weeks_held")
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (conflictPct / 100.0).toFloat().coerceIn(0f, 1f) },
                            color = conflictColor,
                            trackColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .testTag("conflict_meter_bar")
                        )
                        Text(
                            text = "Receivership Clock: $weeks / $target wks until Sale • Weekly Drift: ${if (franchise.hasBlindTrust) "+0.75/wk (Blind Trust)" else "+1.5/wk"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Sale Value Retention: $salePct% • Cumulative Cost: -\$$cumLoss M",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (salePct < 100) AmberWarning else EmeraldAccent
                        )
                        Text(
                            text = if (record?.payrollSlashed == true) {
                                "Payroll Slashed: Weekly operating loss halted (\$0M/wk)."
                            } else {
                                "Active Carry Loss: -\$1M/wk cash • -2 Owner Approval/wk."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Governance Action A: Appoint Independent Blind Trust (-$4M Cash, halves weekly conflict)
                Button(
                    onClick = onAppointBlindTrust,
                    enabled = !franchise.hasBlindTrust && cashReservesMillions >= LeagueReceivershipEngine.BLIND_TRUST_COST_MILLIONS,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_appoint_blind_trust")
                ) {
                    Icon(Icons.Default.Security, contentDescription = "Appoint Independent Blind Trust", tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (franchise.hasBlindTrust) {
                            "Independent Blind Trust Active (+0.75/wk Growth)"
                        } else {
                            "Appoint Independent Blind Trust (-\$$BLIND_TRUST_LABEL M • Halves Weekly Conflict)"
                        },
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                // Governance Action B: Recuse from Draft Lottery (-12 conflictMeter, caps pick at #5)
                OutlinedButton(
                    onClick = onRecuseFromDraftLottery,
                    enabled = !franchise.recusedFromDraftLottery,
                    border = BorderStroke(1.2.dp, if (franchise.recusedFromDraftLottery) MaterialTheme.colorScheme.outline else CyanAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_recuse_draft_lottery")
                ) {
                    Icon(Icons.Default.Block, contentDescription = "Recuse from Draft Lottery", tint = CyanAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (franchise.recusedFromDraftLottery) {
                            "Recused from Draft Lottery (Pick Capped at #5)"
                        } else {
                            "Recuse from Draft Lottery (-12 Conflict • Cap Pick #5)"
                        },
                        color = CyanAccent,
                        fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                // Action 1: Slash Payroll
                Button(
                    onClick = onSlashPayroll,
                    enabled = record?.payrollSlashed != true,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_interim_slash_payroll")
                ) {
                    Icon(Icons.Default.MoneyOff, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (record?.payrollSlashed == true) {
                            "Payroll Already Slashed (-15% Sale Value Applied)"
                        } else {
                            "Slash Payroll (Stops -\$1M/wk Loss • -15% Sale Value)"
                        },
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                // Action 2: Blockbuster Trade Veto check / resolution
                val matchingVeto = activeBlockbusterVeto?.takeIf { it.receivershipFranchiseId == franchise.id }
                if (matchingVeto != null) {
                    BlockbusterTradeVetoCard(
                        event = matchingVeto,
                        onSelectChoice = onResolveBlockbusterVeto
                    )
                } else {
                    OutlinedButton(
                        onClick = onTriggerPoachCheck,
                        border = BorderStroke(1.dp, GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_interim_poach_check")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Review Big-Market Star Poach Offers (Trade Veto)",
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                if ((record?.weeksInReceivership ?: 0) >= (record?.auctionTargetWeeks ?: 10)) {
                    Button(
                        onClick = onOpenSaleAuction,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_open_sale_auction")
                    ) {
                        Text(
                            text = "Open Franchise Sale Auction",
                            color = Color.Black,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_close_interim_owner")
                ) {
                    Text("Close Interim Owner Desk")
                }
            }
        }
    }
}

private const val BLIND_TRUST_LABEL = LeagueReceivershipEngine.BLIND_TRUST_COST_MILLIONS

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FranchiseSaleAuctionModal(
    auction: FranchiseSaleAuctionSession,
    onSelectRelocationCity: (String) -> Unit,
    onSelectBuyer: (FranchiseSaleBuyerType) -> Unit
) {
    Dialog(
        onDismissRequest = { /* Mandatory commissioner ruling */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("modal_franchise_sale_auction"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, GoldPrimary)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Gavel,
                        contentDescription = "Franchise Sale Auction",
                        tint = GoldPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "FRANCHISE SALE AUCTION",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "${auction.franchiseName} (${auction.weeksInReceivership} wks in receivership)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                val retainedPct = (auction.saleValueMultiplier * 100).toInt()
                Text(
                    text = "Three ownership finalists have submitted binding bids (Valuation retention: $retainedPct%). Select the winning buyer to exit league receivership:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (auction.relocationCityOptions.isNotEmpty()) {
                    Text(
                        text = "Relocation Tycoon Destination City",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CyanAccent
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        auction.relocationCityOptions.forEach { opt ->
                            val selected = auction.selectedRelocationCityId == opt.cityId
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectRelocationCity(opt.cityId) },
                                label = { Text("${opt.cityName} (${opt.regionLabel})", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = CyanAccent
                                ),
                                modifier = Modifier.testTag("chip_auction_city_${opt.cityId}")
                            )
                        }
                    }
                }

                FranchiseSaleBuyerType.entries.forEach { buyer ->
                    val effectivePrice = auction.effectivePriceMillions(buyer)
                    val accent = when (buyer) {
                        FranchiseSaleBuyerType.LOCAL_BUYER -> EmeraldAccent
                        FranchiseSaleBuyerType.RELOCATION_TYCOON -> GoldPrimary
                        FranchiseSaleBuyerType.AGGRESSIVE_TECH_BILLIONAIRE -> CyanAccent
                    }
                    val buyerIcon = when (buyer) {
                        FranchiseSaleBuyerType.LOCAL_BUYER -> Icons.Default.LocationCity
                        FranchiseSaleBuyerType.RELOCATION_TYCOON -> Icons.Default.Warning
                        FranchiseSaleBuyerType.AGGRESSIVE_TECH_BILLIONAIRE -> Icons.Default.Tv
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.10f)),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(buyerIcon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = buyer.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Surface(
                                    color = accent.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "\$${effectivePrice}M",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Black,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = buyer.badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Text(
                                text = buyer.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onSelectBuyer(buyer) },
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("btn_auction_buyer_${buyer.name.lowercase()}")
                            ) {
                                Text(
                                    text = "Accept Bid (\$$effectivePrice M)",
                                    color = Color.Black,
                                    fontWeight = FontWeight.Black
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
fun LeagueTakeoverCrisisModal(
    event: LeagueTakeoverCrisisEvent,
    cashReservesMillions: Long,
    onAssumeReceivership: () -> Unit
) {
    Dialog(
        onDismissRequest = { /* Mandatory commissioner ruling */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("modal_league_takeover_crisis"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                LeagueTakeoverCrisisCard(
                    event = event,
                    cashReservesMillions = cashReservesMillions,
                    onAssumeReceivership = onAssumeReceivership
                )
            }
        }
    }
}

@Composable
fun BlockbusterTradeVetoModal(
    event: BlockbusterTradeVetoEvent,
    onSelectChoice: (BlockbusterVetoChoice) -> Unit
) {
    Dialog(
        onDismissRequest = { /* Mandatory commissioner ruling */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("modal_blockbuster_trade_veto"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                BlockbusterTradeVetoCard(
                    event = event,
                    onSelectChoice = onSelectChoice
                )
            }
        }
    }
}

@Composable
fun OwnerNoConfidenceTribunalModal(
    tribunal: OwnerNoConfidenceTribunal,
    cashReservesMillions: Long,
    onResolve: (TribunalResolutionChoice) -> Unit
) {
    Dialog(
        onDismissRequest = { /* Mandatory Board of Governors Tribunal */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("modal_owner_no_confidence_tribunal"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, CrimsonAlert)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Gavel,
                        contentDescription = "Owner Vote of No Confidence Tribunal",
                        tint = CrimsonAlert,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "OWNER VOTE OF NO CONFIDENCE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = CrimsonAlert,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "${tribunal.franchiseName} Governance Tribunal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Text(
                    text = tribunal.triggerReasonHeadline,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Conflict: ${tribunal.conflictMeterAtTrigger.roundToInt()}/100",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = CrimsonAlert
                            )
                            Text(
                                text = "Held: ${tribunal.weeksHeldAtTrigger} / ${tribunal.fullSeasonWeeks}w Season",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = AmberWarning
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Small-Market Approval: ${tribunal.smallMarketApproval}%",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (tribunal.smallMarketApproval >= 60) EmeraldAccent else CrimsonAlert
                            )
                            Text(
                                text = "Big-Market Approval: ${tribunal.bigMarketApproval}%",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (tribunal.bigMarketApproval >= 60) EmeraldAccent else CrimsonAlert
                            )
                        }
                        Text(
                            text = "Coalition Vote Tally: ${tribunal.votesToRetain} Retain vs ${tribunal.votesToFire} Fire (Score ${tribunal.survivalScore}/${tribunal.thresholdScore} needed)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = if (tribunal.survivedVote) EmeraldAccent else CrimsonAlert,
                            modifier = Modifier.testTag("text_tribunal_vote_tally")
                        )
                    }
                }

                if (tribunal.survivedVote) {
                    Text(
                        text = "Your owner coalition held the majority! The Board grants one final reprieve on condition of an immediate Franchise Sale Auction.",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldAccent
                    )
                    Button(
                        onClick = { onResolve(TribunalResolutionChoice.SURVIVE_VOTE) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_tribunal_survive")
                    ) {
                        Text(
                            text = "Survive Vote & Open Franchise Sale Auction",
                            color = Color.Black,
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    Text(
                        text = "The Board voted ${tribunal.votesToFire}-${tribunal.votesToRetain} for your immediate removal. Either pay an emergency \$25M owner dividend bribe to barely survive and force an immediate sale, or step down.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonAlert
                    )
                    Button(
                        onClick = { onResolve(TribunalResolutionChoice.EMERGENCY_BRIBE) },
                        enabled = tribunal.canAffordBribe && cashReservesMillions >= tribunal.bribeCostMillions,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_tribunal_dividend_bribe")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Pay \$${tribunal.bribeCostMillions}M Emergency Owner Dividend Bribe",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Text(
                                text = if (tribunal.canAffordBribe && cashReservesMillions >= tribunal.bribeCostMillions) {
                                    "Barely Survive & Force Immediate Franchise Sale (Reserve: \$${cashReservesMillions}M)"
                                } else {
                                    "Insufficient League Cash (\$${cashReservesMillions}M < \$${tribunal.bribeCostMillions}M)"
                                },
                                color = Color.Black.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onResolve(TribunalResolutionChoice.ACCEPT_DISMISSAL) },
                        border = BorderStroke(1.5.dp, CrimsonAlert),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_tribunal_accept_dismissal")
                    ) {
                        Text(
                            text = "Accept Removal (Fired for Conflict of Interest)",
                            color = CrimsonAlert,
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FiredForConflictGameOverScreen(
    leagueName: String,
    seasonYear: Int,
    summaryHeadline: String?,
    onStartNewLeague: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen_fired_for_conflict_of_interest"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CrimsonAlert.copy(alpha = 0.14f)),
                border = BorderStroke(2.dp, CrimsonAlert),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Gavel,
                        contentDescription = "Fired for Conflict of Interest",
                        tint = CrimsonAlert,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "GAME OVER",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        color = CrimsonAlert,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "FIRED FOR CONFLICT OF INTEREST",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = summaryHeadline
                            ?: "The Board of Governors voted to terminate your commissionership of $leagueName in Season $seasonYear due to unresolved receivership conflicts of interest.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onStartNewLeague,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("btn_fired_start_new_league")
                    ) {
                        Text(
                            text = "Start New League",
                            color = Color.Black,
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }
    }
}

