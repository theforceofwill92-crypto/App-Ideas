package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.LeagueSimulationEngine
import com.example.model.LeagueSponsorContract
import com.example.model.LeagueSponsorOfferSession
import com.example.model.LeagueSponsorSlotType
import com.example.model.SponsorBidNegotiationState
import com.example.model.SponsorNegotiationTacticId
import com.example.model.SponsorScandalSensitivity
import com.example.model.SponsorUltimatumEvent
import com.example.ui.components.ProgressBarWithLabel
import com.example.ui.theme.*
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeagueSponsorsScreen(
    uiState: LeagueUiState,
    viewModel: LeagueViewModel,
    renderUltimatumOverlay: Boolean = false,
    modifier: Modifier = Modifier
) {
    BackHandler { viewModel.openLeagueSponsorsScreen(false) }

    val sponsorsState = uiState.leagueSponsors
    val capProjection = remember(
        uiState.franchises,
        uiState.activeBroadcast,
        uiState.unionAgreement,
        sponsorsState,
        uiState.broadcastDeals,
        uiState.prDamageControlState.ticketConcessionCapActiveThisSeason,
        uiState.endorsementCrisis.merchRevenueBoostPct,
        uiState.rsnCrisis.annualRevenueAdjustmentMillions,
        uiState.ruleBook
    ) {
        LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = uiState.franchises,
            activeBroadcast = uiState.activeBroadcast,
            unionAgreement = uiState.unionAgreement,
            leagueSponsors = sponsorsState,
            ticketConcessionCapActive = uiState.prDamageControlState.ticketConcessionCapActiveThisSeason,
            broadcastDeals = uiState.broadcastDeals,
            merchRevenueBoostPct = uiState.endorsementCrisis.merchRevenueBoostPct,
            rsnRevenueAdjustmentMillions = uiState.rsnCrisis.annualRevenueAdjustmentMillions,
            luxuryBoxRevenueMultiplier = com.example.model.ExtendedNettingCrisisEngine.luxuryBoxRevenueMultiplier(uiState.ruleBook)
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("league_sponsors_screen"),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "League Sponsors",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "4 Official Category Slots • Salary Cap Revenue Engine",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldPrimary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.openLeagueSponsorsScreen(false) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_back_league_sponsors")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back from League Sponsors",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 600.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 880.dp)
                    .align(Alignment.TopCenter)
                    .testTag("league_sponsors_slot_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "summary_card") {
                    LeagueSponsorsSummaryCard(
                        activeCount = sponsorsState.activeCount,
                        totalAnnualPayout = sponsorsState.totalAnnualPayoutMillions,
                        totalBonusPayout = sponsorsState.totalBonusPayoutMillions,
                        projectedNextCap = capProjection.nextSalaryCapMillions,
                        annualRevenueWithSponsors = capProjection.annualLeagueRevenueMillions,
                        highRiskCount = sponsorsState.highSensitivityContracts().size,
                        pendingRuleVoteCount = sponsorsState.pendingOffseasonRuleVotes.size,
                        lastSummary = sponsorsState.lastSummary
                    )
                }

                sponsorsState.activeLeagueScandal?.let { scandal ->
                    item(key = "league_scandal_card") {
                        com.example.ui.components.ActiveLeagueScandalCard(
                            incident = scandal,
                            cashReservesMillions = uiState.cashReservesMillions,
                            onResolveChoice = { choice -> viewModel.resolveLeagueScandalIncident(choice) }
                        )
                    }
                }

                sponsorsState.activeBreachWarning?.let { warning ->
                    item(key = "sponsor_breach_warning_card") {
                        SponsorBreachWarningCard(
                            warning = warning,
                            onDismiss = { viewModel.dismissSponsorBreachWarning() }
                        )
                    }
                }

                if (sponsorsState.pendingOffseasonRuleVotes.isNotEmpty()) {
                    item(key = "pending_sponsor_rule_votes_banner") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_pending_offseason_rule_votes")
                                .border(1.2.dp, CyanAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                            colors = CardDefaults.cardColors(containerColor = CyanAccent.copy(alpha = 0.1f)),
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
                                        text = "QUEUED FOR OFFSEASON RULES COMMITTEE VOTE (${sponsorsState.pendingOffseasonRuleVotes.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = CyanAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { viewModel.openRuleCommitteeScreen(true) },
                                        modifier = Modifier.testTag("btn_open_committee_from_sponsors")
                                    ) {
                                        Text("Open Vote", fontWeight = FontWeight.Black, color = GoldPrimary)
                                    }
                                }
                                sponsorsState.pendingOffseasonRuleVotes.forEach { vote ->
                                    Text(
                                        text = "• ${vote.sponsorName}: '${vote.ruleName}' (+\$${vote.bonusPayout}M/yr bonus • -${vote.fanPenalty} Fan, -${vote.unionPenalty} Union)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                if (sponsorsState.expiredSlotNotices.isNotEmpty()) {
                    item(key = "expiry_notices") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("league_sponsors_expiry_banner")
                                .border(1.dp, AmberWarning.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                            colors = CardDefaults.cardColors(containerColor = AmberWarning.copy(alpha = 0.12f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "RECENT OFFSEASON CONTRACT EXPIRATIONS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = AmberWarning
                                )
                                sponsorsState.expiredSlotNotices.forEach { notice ->
                                    Text(
                                        text = notice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                if (isWide) {
                    item(key = "slots_grid_row_1") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LeagueSponsorSlotCard(
                                slotType = LeagueSponsorSlotType.APPAREL,
                                contract = sponsorsState.apparel,
                                onOpenOffers = { viewModel.openLeagueSponsorSlotOffers(LeagueSponsorSlotType.APPAREL) },
                                modifier = Modifier.weight(1f)
                            )
                            LeagueSponsorSlotCard(
                                slotType = LeagueSponsorSlotType.BEVERAGE,
                                contract = sponsorsState.beverage,
                                onOpenOffers = { viewModel.openLeagueSponsorSlotOffers(LeagueSponsorSlotType.BEVERAGE) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item(key = "slots_grid_row_2") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LeagueSponsorSlotCard(
                                slotType = LeagueSponsorSlotType.TECH,
                                contract = sponsorsState.tech,
                                onOpenOffers = { viewModel.openLeagueSponsorSlotOffers(LeagueSponsorSlotType.TECH) },
                                modifier = Modifier.weight(1f)
                            )
                            LeagueSponsorSlotCard(
                                slotType = LeagueSponsorSlotType.BETTING,
                                contract = sponsorsState.betting,
                                onOpenOffers = { viewModel.openLeagueSponsorSlotOffers(LeagueSponsorSlotType.BETTING) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    LeagueSponsorSlotType.entries.forEach { slotType ->
                        item(key = "slot_card_${slotType.key}") {
                            LeagueSponsorSlotCard(
                                slotType = slotType,
                                contract = sponsorsState.getSlot(slotType),
                                onOpenOffers = { viewModel.openLeagueSponsorSlotOffers(slotType) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    sponsorsState.activeOfferSession?.let { session ->
        LeagueSponsorOffersModal(
            session = session,
            currentLeagueIntegrity = uiState.leagueIntegrityScore,
            onSelectOfferForNegotiation = { offerId -> viewModel.selectLeagueSponsorOfferForNegotiation(offerId) },
            onClearNegotiation = { viewModel.clearSelectedSponsorNegotiation() },
            onUpdateNegotiationTerms = { termYears, upfrontBonus ->
                viewModel.updateLeagueSponsorNegotiationTerms(termYears, upfrontBonus)
            },
            onApplyNegotiationTactic = { tactic -> viewModel.applyLeagueSponsorNegotiationTactic(tactic) },
            onSignOffer = { offerId -> viewModel.signLeagueSponsorOffer(offerId) },
            onDismiss = { viewModel.dismissLeagueSponsorOfferSession() }
        )
    }

    if (renderUltimatumOverlay) {
        sponsorsState.activeUltimatum?.let { ultimatum ->
            SponsorUltimatumModal(
                ultimatum = ultimatum,
                onEnforceMaxPenalty = { viewModel.resolveSponsorUltimatum(enforceMaxPenalty = true) },
                onLetSponsorPullOut = { viewModel.resolveSponsorUltimatum(enforceMaxPenalty = false) }
            )
        }
    }
}

@Composable
private fun LeagueSponsorsSummaryCard(
    activeCount: Int,
    totalAnnualPayout: Long,
    totalBonusPayout: Long,
    projectedNextCap: Long,
    annualRevenueWithSponsors: Long,
    highRiskCount: Int,
    pendingRuleVoteCount: Int,
    lastSummary: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("league_sponsors_summary_card")
            .border(1.5.dp, GoldPrimary.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            GoldPrimary.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surfaceVariant,
                            EmeraldAccent.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LEAGUE COMMERCIAL PORTFOLIO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "$activeCount / 4 Partner Slots Filled",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    color = if (highRiskCount > 0 || pendingRuleVoteCount > 0) AmberWarning.copy(alpha = 0.2f) else EmeraldAccent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = when {
                            pendingRuleVoteCount > 0 -> "$pendingRuleVoteCount Rule Vote(s) Queued"
                            highRiskCount > 0 -> "$highRiskCount High-Risk Clause"
                            else -> "Low PR Exposure"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = if (highRiskCount > 0 || pendingRuleVoteCount > 0) AmberWarning else EmeraldAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "SPONSOR PAYOUT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                        Text(
                            text = "+\$${totalAnnualPayout}M/yr",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = EmeraldAccent
                        )
                        if (totalBonusPayout > 0L) {
                            Text(
                                text = "incl. +\$${totalBonusPayout}M bonus",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = GoldPrimary
                            )
                        }
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "ANNUAL REV",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                        Text(
                            text = "\$${annualRevenueWithSponsors}M",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = CyanAccent
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "PROJ. CAP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                        Text(
                            text = "\$${projectedNextCap}M",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary
                        )
                    }
                }
            }

            Text(
                text = lastSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LeagueSponsorSlotCard(
    slotType: LeagueSponsorSlotType,
    contract: LeagueSponsorContract?,
    onOpenOffers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(slotType.accentHex)
    val slotIcon: ImageVector = when (slotType) {
        LeagueSponsorSlotType.APPAREL -> Icons.Default.Checkroom
        LeagueSponsorSlotType.BEVERAGE -> Icons.Default.LocalDrink
        LeagueSponsorSlotType.TECH -> Icons.Default.Memory
        LeagueSponsorSlotType.BETTING -> Icons.Default.QueryStats
    }
    val sensitivityColor = contract?.scandalSensitivity?.let { Color(it.badgeColorHex) } ?: accent
    val isEmpty = contract == null

    Card(
        modifier = modifier
            .testTag("sponsor_slot_card_${slotType.key}")
            .then(
                if (isEmpty) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onOpenOffers)
                } else Modifier
            )
            .border(
                width = if (isEmpty) 1.5.dp else 1.5.dp,
                color = if (isEmpty) accent.copy(alpha = 0.55f) else sensitivityColor.copy(alpha = 0.7f),
                shape = RoundedCornerShape(16.dp)
            ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = slotIcon,
                            contentDescription = "${slotType.displayName} Sponsor Slot",
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = slotType.badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = accent,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = slotType.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (contract == null) {
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "OPEN SLOT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Surface(
                        color = Color(contract.scandalSensitivity.badgeColorHex).copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = contract.scandalSensitivity.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(contract.scandalSensitivity.badgeColorHex),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (contract == null) {
                Text(
                    text = slotType.emptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpenOffers,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("btn_open_slot_offers_${slotType.key}")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddBusiness,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Select & Negotiate 6 Bids",
                        color = Color.Black,
                        fontWeight = FontWeight.Black
                    )
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = contract.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (contract.tagline.isNotBlank()) {
                            Text(
                                text = contract.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "PAYOUT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = if (contract.bonusPayoutActiveMillions > 0L) {
                                        "+\$${contract.payout}M + \$${contract.bonusPayoutActiveMillions}M/yr"
                                    } else {
                                        "+\$${contract.payout}M/yr"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = if (contract.ruleDemand?.isBreached == true) CrimsonAlert else EmeraldAccent
                                )
                            }
                            Column {
                                Text(
                                    text = "TERM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = "${contract.yearsLeft} yr(s) left",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldPrimary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "STABILITY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                                val stabColor = when {
                                    contract.stabilityScore >= 75 -> EmeraldAccent
                                    contract.stabilityScore >= 45 -> GoldPrimary
                                    else -> CrimsonAlert
                                }
                                Text(
                                    text = "${contract.stabilityScore}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = stabColor,
                                    modifier = Modifier.testTag("slot_stability_${slotType.key}")
                                )
                            }
                        }

                        if (contract.hasMoralityWarning) {
                            Surface(
                                color = CrimsonAlert.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("slot_morality_warning_${slotType.key}")
                            ) {
                                Text(
                                    text = "MORALITY WARNING: ${contract.moralityWarningReason ?: "Scandal rattled sponsor — clear with Charity & Youth Tour."}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CrimsonAlert,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }

                        contract.ruleDemand?.let { demand ->
                            val demandAccent = when {
                                demand.isBreached -> CrimsonAlert
                                demand.isPassed -> EmeraldAccent
                                else -> GoldPrimary
                            }
                            Surface(
                                color = demandAccent.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, demandAccent.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("slot_rule_demand_${slotType.key}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "RULE DEMAND • ${demand.status.label.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = demandAccent,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = demand.ruleName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Bonus: +\$${demand.bonusPayout}M/yr • Fan -${demand.fanPenalty} • Union -${demand.unionPenalty}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (contract.upfrontBonusMillions > 0L || contract.reputationImpact != 0 || contract.appliedTacticsSummary.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (contract.upfrontBonusMillions > 0L) {
                                    Surface(
                                        color = EmeraldAccent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Upfront: +\$${contract.upfrontBonusMillions}M",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (contract.reputationImpact != 0) {
                                    val repColor = if (contract.reputationImpact >= 0) CyanAccent else CrimsonAlert
                                    Surface(
                                        color = repColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (contract.reputationImpact >= 0) "+${contract.reputationImpact} Rep" else "${contract.reputationImpact} Rep",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = repColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (contract.appliedTacticsSummary.isNotBlank()) {
                                Text(
                                    text = "Concessions: ${contract.appliedTacticsSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (contract.scandalSensitivity.isHigh) Icons.Default.Warning else Icons.Default.VerifiedUser,
                                contentDescription = "Scandal Sensitivity Status",
                                tint = sensitivityColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${contract.scandalSensitivity.label}: ${contract.scandalSensitivity.clauseSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (contract.scandalSensitivity.isHigh) sensitivityColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LeagueSponsorOffersModal(
    session: LeagueSponsorOfferSession,
    currentLeagueIntegrity: Int = 80,
    onSelectOfferForNegotiation: (String) -> Unit = {},
    onClearNegotiation: () -> Unit = {},
    onUpdateNegotiationTerms: (Int, Long) -> Unit = { _, _ -> },
    onApplyNegotiationTactic: (SponsorNegotiationTacticId) -> Unit = {},
    onSignOffer: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeNeg = session.activeNegotiation
    val slotAccent = Color(session.slotType.accentHex)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .border(2.dp, if (activeNeg != null) EmeraldAccent else slotAccent, RoundedCornerShape(20.dp))
                .testTag("modal_league_sponsor_offers"),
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
                    if (activeNeg != null) {
                        IconButton(
                            onClick = onClearNegotiation,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_back_to_sponsor_bids")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to 6 Sponsor Bids"
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeNeg != null) {
                                "NEGOTIATION MINIGAME • ${session.slotType.displayName.uppercase()}"
                            } else {
                                "${session.slotType.displayName.uppercase()} SPONSORSHIP AUCTION"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = if (activeNeg != null) EmeraldAccent else slotAccent,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (activeNeg != null) {
                                activeNeg.partnerName
                            } else {
                                "Select 1 of ${session.offers.size} Bids to Negotiate"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_sponsor_offers_modal")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Sponsor Offers"
                        )
                    }
                }

                if (activeNeg == null) {
                    Text(
                        text = "Tap any bid below to trigger the Partner Negotiation Minigame — alter contract term, upfront cash, and boardroom concessions before signing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("list_league_sponsor_offers"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            count = session.offers.size,
                            key = { index -> session.offers[index].id }
                        ) { index ->
                            val offer = session.offers[index]
                            val sensColor = Color(offer.scandalSensitivity.badgeColorHex)
                            val perkColor = Color(offer.perkType.accentHex)

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSelectOfferForNegotiation(offer.id) }
                                    .testTag("card_league_sponsor_offer_$index")
                                    .border(
                                        width = 1.2.dp,
                                        color = sensColor.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(14.dp)
                                    ),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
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
                                                text = offer.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Black,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = offer.tagline,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Surface(
                                            color = EmeraldAccent.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "+\$${offer.payout}M/yr",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Black,
                                                color = EmeraldAccent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = sensColor.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = offer.scandalSensitivity.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Black,
                                                color = sensColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Surface(
                                            color = perkColor.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = offer.perkType.shortBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = perkColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        Text(
                                            text = "${offer.termYears}Y • +\$${offer.baseUpfrontBonusMillions}M Upfront",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = GoldPrimary
                                        )
                                    }

                                    Text(
                                        text = offer.tradeoffNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (offer.scandalSensitivity.isHigh) sensColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    offer.ruleDemand?.let { demand ->
                                        Surface(
                                            color = GoldPrimary.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("offer_rule_demand_${index}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "RULE DEMAND • OFFSEASON COMMITTEE VOTE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = GoldPrimary,
                                                    fontSize = 10.sp
                                                )
                                                Text(
                                                    text = demand.ruleName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "If Passed: +\$${demand.bonusPayout}M/yr bonus • -${demand.fanPenalty} Fan • -${demand.unionPenalty} Union",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Surface(
                                            color = GoldPrimary.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "Tap Bid to Negotiate Terms →",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Black,
                                                color = GoldPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    SponsorBidNegotiationMinigameBody(
                        negotiation = activeNeg,
                        currentLeagueIntegrity = currentLeagueIntegrity,
                        onUpdateTerms = onUpdateNegotiationTerms,
                        onApplyTactic = onApplyNegotiationTactic,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { onSignOffer(activeNeg.offerId) },
                        enabled = !activeNeg.isWalkedOut,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_sign_league_sponsor")
                    ) {
                        Text(
                            text = if (activeNeg.isWalkedOut) {
                                "Walked Out — Offer ESG Pledge or Pick Another Bid"
                            } else {
                                "Sign ${activeNeg.partnerName} (+\$${activeNeg.negotiatedAnnualPayoutMillions}M/yr + \$${activeNeg.negotiatedUpfrontBonusMillions}M)"
                            },
                            color = Color.Black,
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
private fun SponsorBidNegotiationMinigameBody(
    negotiation: SponsorBidNegotiationState,
    currentLeagueIntegrity: Int,
    onUpdateTerms: (Int, Long) -> Unit,
    onApplyTactic: (SponsorNegotiationTacticId) -> Unit,
    modifier: Modifier = Modifier
) {
    val projectedIntegrity = (currentLeagueIntegrity + negotiation.netReputationDelta).coerceIn(20, 100)
    val patienceColor = when {
        negotiation.patienceRating > 65 -> EmeraldAccent
        negotiation.patienceRating > 30 -> GoldPrimary
        else -> CrimsonAlert
    }
    val repColor = if (negotiation.netReputationDelta >= 0) EmeraldAccent else CrimsonAlert

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .testTag("sponsor_bid_negotiation_minigame"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Executive Boardroom Persona & Patience Thermometer
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .testTag("sponsor_executive_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(negotiation.slotType.accentHex).copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Handshake,
                            contentDescription = "Partner Executive",
                            tint = Color(negotiation.slotType.accentHex),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = negotiation.executiveName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${negotiation.executiveTitle} • ${negotiation.partnerName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = Color(negotiation.scandalSensitivity.badgeColorHex).copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = negotiation.scandalSensitivity.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(negotiation.scandalSensitivity.badgeColorHex),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubbleOutline,
                            contentDescription = null,
                            tint = EmeraldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "\"${negotiation.executiveQuote}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                ProgressBarWithLabel(
                    label = "Partner Board Patience",
                    progress = negotiation.patienceRating / 100f,
                    displayValue = when {
                        negotiation.patienceRating > 65 -> "${negotiation.patienceRating}% (Receptive)"
                        negotiation.patienceRating > 30 -> "${negotiation.patienceRating}% (Hardball)"
                        negotiation.patienceRating > 0 -> "${negotiation.patienceRating}% (Walkout Risk!)"
                        else -> "WALKED OUT"
                    },
                    color = patienceColor
                )
            }
        }

        // 2. Altered Bid Summary & League Integrity Forecast
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, repColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .testTag("reputation_impact_card"),
            colors = CardDefaults.cardColors(containerColor = repColor.copy(alpha = 0.08f)),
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
                            text = "ALTERED DEAL PACKAGE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = EmeraldAccent
                        )
                        Text(
                            text = "Opening: \$${negotiation.originalAnnualPayoutMillions}M/yr (${negotiation.originalTermYears}Y) -> Now: \$${negotiation.negotiatedAnnualPayoutMillions}M/yr (${negotiation.negotiatedTermYears}Y)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "\$${negotiation.totalPackageCommitmentMillions}M TOTAL",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        modifier = Modifier.testTag("text_negotiated_total_package")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Integrity: $currentLeagueIntegrity ➔ $projectedIntegrity/100",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (projectedIntegrity >= currentLeagueIntegrity) EmeraldAccent else CrimsonAlert
                    )
                    Surface(
                        color = repColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (negotiation.netReputationDelta >= 0) "+${negotiation.netReputationDelta} Rep" else "${negotiation.netReputationDelta} Rep",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = repColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                negotiation.ruleDemand?.let { demand ->
                    Text(
                        text = "Covenant Rule: '${demand.ruleName}' (+\$${demand.bonusPayout}M/yr if passed in Offseason)",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldPrimary
                    )
                }
            }
        }

        // 3. Interactive Sliders (Term Length vs Upfront Cash)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.2.dp, EmeraldAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .testTag("sponsor_negotiation_controls_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "ALTER CONTRACT TERMS BEFORE ACCEPTING",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = EmeraldAccent
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Term Length: ${negotiation.negotiatedTermYears} yrs",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("text_negotiated_term_years")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                onUpdateTerms(
                                    (negotiation.negotiatedTermYears - 1).coerceIn(1, 5),
                                    negotiation.negotiatedUpfrontBonusMillions
                                )
                            },
                            enabled = negotiation.negotiatedTermYears > 1,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_sponsor_term_minus")
                        ) { Text("-1Y") }
                        OutlinedButton(
                            onClick = {
                                onUpdateTerms(
                                    (negotiation.negotiatedTermYears + 1).coerceIn(1, 5),
                                    negotiation.negotiatedUpfrontBonusMillions
                                )
                            },
                            enabled = negotiation.negotiatedTermYears < 5,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_sponsor_term_plus")
                        ) { Text("+1Y") }
                    }
                }
                Slider(
                    value = negotiation.negotiatedTermYears.toFloat(),
                    onValueChange = { years ->
                        onUpdateTerms(years.toInt(), negotiation.negotiatedUpfrontBonusMillions)
                    },
                    valueRange = 1f..5f,
                    steps = 3,
                    colors = SliderDefaults.colors(thumbColor = EmeraldAccent, activeTrackColor = EmeraldAccent),
                    modifier = Modifier.testTag("slider_sponsor_term_length")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Upfront Cash: +\$${negotiation.negotiatedUpfrontBonusMillions}M",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldPrimary,
                        modifier = Modifier.testTag("text_negotiated_upfront_bonus")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                onUpdateTerms(
                                    negotiation.negotiatedTermYears,
                                    (negotiation.negotiatedUpfrontBonusMillions - 3L).coerceIn(3L, 60L)
                                )
                            },
                            enabled = negotiation.negotiatedUpfrontBonusMillions > 3L,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_sponsor_bonus_minus")
                        ) { Text("-\$3M") }
                        OutlinedButton(
                            onClick = {
                                onUpdateTerms(
                                    negotiation.negotiatedTermYears,
                                    (negotiation.negotiatedUpfrontBonusMillions + 3L).coerceIn(3L, 60L)
                                )
                            },
                            enabled = negotiation.negotiatedUpfrontBonusMillions < 60L,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_sponsor_bonus_plus")
                        ) { Text("+\$3M") }
                    }
                }
                Slider(
                    value = negotiation.negotiatedUpfrontBonusMillions.toFloat(),
                    onValueChange = { bonus ->
                        onUpdateTerms(negotiation.negotiatedTermYears, bonus.toLong())
                    },
                    valueRange = 3f..60f,
                    steps = 18,
                    colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary),
                    modifier = Modifier.testTag("slider_sponsor_lump_sum")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Negotiated Annual Rights:",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "\$${negotiation.negotiatedAnnualPayoutMillions}M / yr",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = CyanAccent,
                        modifier = Modifier.testTag("text_negotiated_annual_payout")
                    )
                }
            }
        }

        // 4. Boardroom Tactical Maneuvers
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sponsor_tactical_maneuvers_section"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "BOARDROOM TACTICAL MANEUVERS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SponsorNegotiationTacticId.entries.forEach { tactic ->
                val isApplied = tactic in negotiation.appliedTactics
                val canApply = !isApplied && negotiation.patienceRating >= tactic.minPatienceRequired
                val tag = when (tactic) {
                    SponsorNegotiationTacticId.JERSEY_CREST_EXCLUSIVITY -> "btn_tactic_jersey_crest"
                    SponsorNegotiationTacticId.COMMUNITY_ESG_PLEDGE -> "btn_tactic_esg_pledge"
                    SponsorNegotiationTacticId.PLAYOFF_PRESENTING_RIGHTS -> "btn_tactic_playoff_presenting"
                }
                val icon = when (tactic) {
                    SponsorNegotiationTacticId.JERSEY_CREST_EXCLUSIVITY -> Icons.Default.Shield
                    SponsorNegotiationTacticId.COMMUNITY_ESG_PLEDGE -> Icons.Default.VolunteerActivism
                    SponsorNegotiationTacticId.PLAYOFF_PRESENTING_RIGHTS -> Icons.Default.EmojiEvents
                }
                val accent = when (tactic) {
                    SponsorNegotiationTacticId.JERSEY_CREST_EXCLUSIVITY -> GoldPrimary
                    SponsorNegotiationTacticId.COMMUNITY_ESG_PLEDGE -> EmeraldAccent
                    SponsorNegotiationTacticId.PLAYOFF_PRESENTING_RIGHTS -> CyanAccent
                }

                OutlinedButton(
                    onClick = { onApplyTactic(tactic) },
                    enabled = canApply,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag(tag)
                ) {
                    Icon(icon, contentDescription = null, tint = if (isApplied) EmeraldAccent else accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isApplied) "${tactic.title} (APPLIED)" else tactic.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tactic.effectSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SponsorUltimatumModal(
    ultimatum: SponsorUltimatumEvent,
    onEnforceMaxPenalty: () -> Unit,
    onLetSponsorPullOut: () -> Unit
) {
    val riskColor = when (ultimatum.scandalSensitivity) {
        SponsorScandalSensitivity.CRITICAL -> CrimsonAlert
        else -> AmberWarning
    }

    Dialog(onDismissRequest = {}) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, riskColor, RoundedCornerShape(20.dp))
                .testTag("modal_sponsor_ultimatum"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(riskColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = "Sponsor Ultimatum",
                            tint = riskColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SPONSOR ULTIMATUM • ${ultimatum.slotType.displayName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = riskColor,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "${ultimatum.sponsorName} Threatens Pullout",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, riskColor.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = ultimatum.scandalSourceTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = ultimatum.scandalSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Deal At Risk: \$${ultimatum.sponsorPayoutMillions}M/yr (${ultimatum.scandalSensitivity.label})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = riskColor
                        )
                        ultimatum.relatedPlayerName?.let { playerName ->
                            Text(
                                text = "Implicated Player: $playerName (${ultimatum.relatedFranchiseName ?: "League Roster"})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = "${ultimatum.sponsorName} will void their official ${ultimatum.slotType.displayName} contract unless the Commissioner enforces a maximum suspension (${ultimatum.requiredMaxSuspensionGames} games) and maximum fine (\$${ultimatum.requiredMaxFineThousands}K).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Button(
                    onClick = onEnforceMaxPenalty,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("btn_ultimatum_max_penalty")
                ) {
                    Text(
                        text = "Levy Max Penalty (${ultimatum.requiredMaxSuspensionGames}G / \$${ultimatum.requiredMaxFineThousands}K) & Keep Sponsor",
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = onLetSponsorPullOut,
                    border = BorderStroke(1.5.dp, CrimsonAlert),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("btn_ultimatum_pull_out")
                ) {
                    Text(
                        text = "Decline Max Sanctions — Sponsor Pulls Out (-\$$${ultimatum.sponsorPayoutMillions}M/yr)".replace("-\$\$", "-\$"),
                        color = CrimsonAlert,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
fun SponsorBreachWarningCard(
    warning: com.example.model.SponsorBreachWarning,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, CrimsonAlert, RoundedCornerShape(16.dp))
            .testTag("card_sponsor_breach_warning"),
        colors = CardDefaults.cardColors(containerColor = CrimsonAlert.copy(alpha = 0.14f)),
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
                            .background(CrimsonAlert.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReportProblem,
                            contentDescription = "Sponsor Breach Warning",
                            tint = CrimsonAlert,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "SPONSOR BREACH WARNING • ${warning.slotType.displayName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = CrimsonAlert,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "${warning.sponsorName} Furious — Payout Cut 50%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Text(
                text = warning.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = "PAYOUT SLASHED",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = CrimsonAlert,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "\$${warning.originalPayoutMillions}M ➔ \$${warning.reducedPayoutMillions}M/yr",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = CrimsonAlert
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = "BONUS FORFEITED",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "-\$${warning.forfeitedBonusMillions}M/yr",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = AmberWarning
                        )
                    }
                }
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("btn_dismiss_sponsor_breach_warning")
            ) {
                Text(
                    text = "Acknowledge Breach Notice",
                    color = Color.White,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}
