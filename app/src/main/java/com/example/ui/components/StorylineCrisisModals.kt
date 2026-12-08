package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ActiveRetaliationCrisis
import com.example.model.EndorsementCrisisEngine
import com.example.model.EndorsementCrisisPath
import com.example.model.EndorsementCrisisState
import com.example.model.RetaliationCrisisChoiceId
import com.example.model.RetaliationCrisisEngine
import com.example.model.RsnCrisisPath
import com.example.model.RsnCrisisState
import com.example.ui.theme.*

@Composable
fun EndorsementCrisisModal(
    state: EndorsementCrisisState,
    cashReservesMillions: Long,
    onSelectChoice: (EndorsementCrisisPath) -> Unit
) {
    val activeStage = state.activeStage ?: return
    val accent = when (activeStage) {
        1 -> AmberWarning
        2 -> CrimsonAlert
        else -> CyanAccent
    }
    val stageBadge = when (activeStage) {
        1 -> "TELEVISED COVER-UP"
        2 -> "\$${EndorsementCrisisEngine.STAGE2_THREAT_MILLIONS}M STANDOFF"
        else -> "OFFSEASON CHARTER"
    }
    val headlineTitle = when (activeStage) {
        1 -> "The Sneaker & Sponsor Revolt"
        2 -> "Ambush Marketing Escalation"
        else -> "Endorsement Governance Settlement"
    }
    val narrativeBody = when (activeStage) {
        1 -> "On national television, league superstar ${state.starName} taped over ${state.affectedSponsorName}'s official logo. ${state.affectedSponsorName} executives are demanding an immediate disciplinary response."
        2 -> "Three more stars (${state.coStarNames.joinToString(", ")}) joined ${state.starName} in coordinated ambush marketing. ${state.affectedSponsorName} now threatens to withhold \$${EndorsementCrisisEngine.STAGE2_THREAT_MILLIONS}M unless you restore brand control."
        else -> "With the season concluded, set permanent league policy on athlete footwear & sponsorship royalties (Current Cash: \$${cashReservesMillions}M)."
    }

    CrisisDirectorBottomSheetFrame(
        accent = accent,
        modalTestTag = "endorsement_crisis_modal"
    ) {
        CrisisActProgressHeader(
            codeLabel = "CASE B",
            stageNumber = activeStage,
            stageBadge = stageBadge,
            title = headlineTitle,
            icon = Icons.Default.Storefront,
            accent = accent
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Lead Star: ${state.starName} • Sponsor: ${state.affectedSponsorName}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = GoldPrimary
                )
                Text(
                    text = narrativeBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        when (activeStage) {
            1 -> {
                CrisisChoiceActionCard(
                    title = EndorsementCrisisPath.FINE_AND_WARN.title,
                    effectSummary = EndorsementCrisisPath.FINE_AND_WARN.effectSummary,
                    accent = AmberWarning,
                    isPrimary = true,
                    testTag = "btn_endorse_fine_and_warn",
                    onClick = { onSelectChoice(EndorsementCrisisPath.FINE_AND_WARN) }
                )
                CrisisChoiceActionCard(
                    title = EndorsementCrisisPath.IGNORE_INCIDENT.title,
                    effectSummary = EndorsementCrisisPath.IGNORE_INCIDENT.effectSummary,
                    accent = CyanAccent,
                    isPrimary = false,
                    testTag = "btn_endorse_ignore",
                    onClick = { onSelectChoice(EndorsementCrisisPath.IGNORE_INCIDENT) }
                )
            }

            2 -> {
                CrisisChoiceActionCard(
                    title = EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN.title,
                    effectSummary = EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN.effectSummary,
                    accent = CrimsonAlert,
                    isPrimary = true,
                    testTag = "btn_endorse_gear_ban",
                    onClick = { onSelectChoice(EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN) }
                )
                CrisisChoiceActionCard(
                    title = EndorsementCrisisPath.CARVE_OUT_COMPROMISE.title,
                    effectSummary = EndorsementCrisisPath.CARVE_OUT_COMPROMISE.effectSummary,
                    accent = GoldPrimary,
                    isPrimary = false,
                    testTag = "btn_endorse_carve_out",
                    onClick = { onSelectChoice(EndorsementCrisisPath.CARVE_OUT_COMPROMISE) }
                )
                CrisisChoiceActionCard(
                    title = EndorsementCrisisPath.VOID_SPONSOR_EXCLUSIVITY.title,
                    effectSummary = EndorsementCrisisPath.VOID_SPONSOR_EXCLUSIVITY.effectSummary,
                    accent = EmeraldAccent,
                    isPrimary = false,
                    testTag = "btn_endorse_void_exclusivity",
                    onClick = { onSelectChoice(EndorsementCrisisPath.VOID_SPONSOR_EXCLUSIVITY) }
                )
            }

            else -> {
                CrisisChoiceActionCard(
                    title = EndorsementCrisisPath.SUPERSTAR_ROYALTY_POOL.title,
                    effectSummary = EndorsementCrisisPath.SUPERSTAR_ROYALTY_POOL.effectSummary,
                    accent = EmeraldAccent,
                    isPrimary = true,
                    testTag = "btn_endorse_royalty_pool",
                    onClick = { onSelectChoice(EndorsementCrisisPath.SUPERSTAR_ROYALTY_POOL) }
                )
                CrisisChoiceActionCard(
                    title = EndorsementCrisisPath.STRICT_CORPORATE_BYLAWS.title,
                    effectSummary = EndorsementCrisisPath.STRICT_CORPORATE_BYLAWS.effectSummary,
                    accent = GoldPrimary,
                    isPrimary = false,
                    testTag = "btn_endorse_strict_bylaws",
                    onClick = { onSelectChoice(EndorsementCrisisPath.STRICT_CORPORATE_BYLAWS) }
                )
            }
        }
    }
}

@Composable
fun RsnCrisisModal(
    state: RsnCrisisState,
    cashReservesMillions: Long,
    currentSalaryCapMillions: Long,
    onSelectChoice: (RsnCrisisPath) -> Unit
) {
    val activeStage = state.activeStage ?: return
    val accent = when (activeStage) {
        1 -> AmberWarning
        2 -> CrimsonAlert
        else -> GoldPrimary
    }
    val stageBadge = when (activeStage) {
        1 -> "PAYMENT DEFAULT"
        2 -> "CHAPTER 11 BANKRUPTCY"
        else -> "THE REVENUE HOLE"
    }
    val headlineTitle = when (activeStage) {
        1 -> "The RSN Cable Collapse"
        2 -> "RSN Chapter 11 Bankruptcy"
        else -> "The Revenue Hole (Offseason)"
    }
    val teamsSummary = state.affectedTeamNames.ifEmpty { state.affectedTeams }.joinToString(", ")
    val narrativeBody = when (activeStage) {
        1 -> "A regional sports cable network just missed its scheduled rights payment for ${state.affectedTeams.size} small-market franchises ($teamsSummary). Clubs face immediate payroll strain (League Cash: \$${cashReservesMillions}M)."
        2 -> "Two weeks after defaulting, the regional cable syndicate filed Chapter 11 Bankruptcy, blacking out local broadcasts for $teamsSummary. Decide how to distribute their games."
        else -> "With the regional media revenue hole calculated heading into next season, owners and players are locked over how to absorb the shortfall (Current Salary Cap: \$${currentSalaryCapMillions}M)."
    }

    CrisisDirectorBottomSheetFrame(
        accent = accent,
        modalTestTag = "rsn_crisis_modal"
    ) {
        CrisisActProgressHeader(
            codeLabel = "CASE A",
            stageNumber = activeStage,
            stageBadge = stageBadge,
            title = headlineTitle,
            icon = Icons.Default.LiveTv,
            accent = accent
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${state.affectedTeams.size} Small-Market Clubs Impacted",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = CyanAccent
                )
                Text(
                    text = narrativeBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        when (activeStage) {
            1 -> {
                CrisisChoiceActionCard(
                    title = RsnCrisisPath.BRIDGE_LOAN.title,
                    effectSummary = RsnCrisisPath.BRIDGE_LOAN.effectSummary,
                    accent = EmeraldAccent,
                    isPrimary = true,
                    testTag = "btn_rsn_bridge_loan",
                    onClick = { onSelectChoice(RsnCrisisPath.BRIDGE_LOAN) }
                )
                CrisisChoiceActionCard(
                    title = RsnCrisisPath.REFUSE_AID.title,
                    effectSummary = RsnCrisisPath.REFUSE_AID.effectSummary,
                    accent = CrimsonAlert,
                    isPrimary = false,
                    testTag = "btn_rsn_refuse_aid",
                    onClick = { onSelectChoice(RsnCrisisPath.REFUSE_AID) }
                )
            }

            2 -> {
                CrisisChoiceActionCard(
                    title = RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP.title,
                    effectSummary = RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP.effectSummary,
                    accent = EmeraldAccent,
                    isPrimary = true,
                    testTag = "btn_rsn_free_app",
                    onClick = { onSelectChoice(RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP) }
                )
                CrisisChoiceActionCard(
                    title = RsnCrisisPath.SELL_TO_TECH_STREAMER.title,
                    effectSummary = RsnCrisisPath.SELL_TO_TECH_STREAMER.effectSummary,
                    accent = CyanAccent,
                    isPrimary = false,
                    testTag = "btn_rsn_tech_streamer",
                    onClick = { onSelectChoice(RsnCrisisPath.SELL_TO_TECH_STREAMER) }
                )
                CrisisChoiceActionCard(
                    title = RsnCrisisPath.MOVE_TO_FREE_ANTENNA_TV.title,
                    effectSummary = RsnCrisisPath.MOVE_TO_FREE_ANTENNA_TV.effectSummary,
                    accent = GoldPrimary,
                    isPrimary = false,
                    testTag = "btn_rsn_antenna_tv",
                    onClick = { onSelectChoice(RsnCrisisPath.MOVE_TO_FREE_ANTENNA_TV) }
                )
            }

            else -> {
                CrisisChoiceActionCard(
                    title = RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING.title,
                    effectSummary = RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING.effectSummary,
                    accent = GoldPrimary,
                    isPrimary = true,
                    testTag = "btn_rsn_revenue_sharing",
                    onClick = { onSelectChoice(RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING) }
                )
                CrisisChoiceActionCard(
                    title = RsnCrisisPath.LET_SALARY_CAP_DROP.title,
                    effectSummary = RsnCrisisPath.LET_SALARY_CAP_DROP.effectSummary,
                    accent = CrimsonAlert,
                    isPrimary = false,
                    testTag = "btn_rsn_cap_drop",
                    onClick = { onSelectChoice(RsnCrisisPath.LET_SALARY_CAP_DROP) }
                )
            }
        }
    }
}

@Composable
fun RetaliationPowderKegModal(
    crisis: ActiveRetaliationCrisis,
    cashReservesMillions: Long,
    onInspectRematchBoxScore: () -> Unit = {},
    onSelectChoice: (RetaliationCrisisChoiceId) -> Unit
) {
    val activeStage = crisis.stage
    val accent = when (activeStage) {
        1 -> AmberWarning
        2 -> CrimsonAlert
        else -> CyanAccent
    }
    val stageBadge = when (activeStage) {
        1 -> "CHEAP SHOT & REVENGE THREAT"
        2 -> "REMATCH BLINDSIDE SUCKER PUNCH"
        else -> "OFFSEASON SAFETY REFORM"
    }
    val headlineTitle = when (activeStage) {
        1 -> "The Retaliation Powder Keg"
        2 -> "Bench-Clearing Rematch Brawl"
        else -> "Player Safety Reform Committee"
    }
    val isPhysical = RetaliationCrisisEngine.isPhysicalSport(crisis.sportType)
    val scaleBadge = if (isPhysical) " (1.5x Physical Sport Fan Swing)" else ""
    val narrativeBody = when (activeStage) {
        1 -> "${crisis.aggressorPlayerName} (${crisis.aggressorTeamName}) delivered a borderline cheap hit injuring superstar ${crisis.injuredStarName} (${crisis.injuredTeamName}) for 3 weeks. Teammates publicly vowed payback ahead of the Week ${crisis.rematchWeek} rematch (${crisis.rematchMatchupTitle}).$scaleBadge"
        2 -> "During the hyped rematch (+12 TV Hype), enforcer ${crisis.enforcerPlayerName} unleashed a blindside sucker punch late in a blowout — sparking '${crisis.brawlBoxScoreNote.ifBlank { RetaliationCrisisEngine.BRAWL_BOX_SCORE_NOTE }}' and sending ${crisis.injuredStarName} out on a stretcher!$scaleBadge"
        else -> "In the offseason Rules Committee, adopt permanent player-safety reform following The Retaliation Powder Keg arc (League Cash: \$${cashReservesMillions}M).$scaleBadge"
    }

    CrisisDirectorBottomSheetFrame(
        accent = accent,
        modalTestTag = "retaliation_crisis_modal"
    ) {
        CrisisActProgressHeader(
            codeLabel = "CASE R",
            stageNumber = activeStage,
            stageBadge = stageBadge,
            title = headlineTitle,
            icon = Icons.Default.LiveTv,
            accent = accent
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${crisis.aggressorTeamName} vs ${crisis.injuredTeamName} • Rematch W${crisis.rematchWeek}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = GoldPrimary
                )
                Text(
                    text = narrativeBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeStage == 2 && crisis.brawlBoxScoreNote.isNotBlank()) {
                    OutlinedButton(
                        onClick = onInspectRematchBoxScore,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_retaliation_inspect_box_score")
                    ) {
                        Text("Inspect Rematch Box Score ('${crisis.brawlBoxScoreNote}')")
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        when (activeStage) {
            1 -> {
                CrisisChoiceActionCard(
                    title = RetaliationCrisisChoiceId.ACT1_HEAVY_SUSPENSION.title,
                    effectSummary = RetaliationCrisisChoiceId.ACT1_HEAVY_SUSPENSION.effectSummary,
                    accent = EmeraldAccent,
                    isPrimary = true,
                    testTag = "btn_retaliation_act1_heavy_suspension",
                    onClick = { onSelectChoice(RetaliationCrisisChoiceId.ACT1_HEAVY_SUSPENSION) }
                )
                CrisisChoiceActionCard(
                    title = RetaliationCrisisChoiceId.ACT1_MINOR_FINE.title,
                    effectSummary = RetaliationCrisisChoiceId.ACT1_MINOR_FINE.effectSummary,
                    accent = CrimsonAlert,
                    isPrimary = false,
                    testTag = "btn_retaliation_act1_minor_fine",
                    onClick = { onSelectChoice(RetaliationCrisisChoiceId.ACT1_MINOR_FINE) }
                )
            }

            2 -> {
                CrisisChoiceActionCard(
                    title = RetaliationCrisisChoiceId.ACT2_INDEFINITE_BAN.title,
                    effectSummary = RetaliationCrisisChoiceId.ACT2_INDEFINITE_BAN.effectSummary,
                    accent = EmeraldAccent,
                    isPrimary = true,
                    testTag = "btn_retaliation_act2_indefinite_ban",
                    onClick = { onSelectChoice(RetaliationCrisisChoiceId.ACT2_INDEFINITE_BAN) }
                )
                CrisisChoiceActionCard(
                    title = RetaliationCrisisChoiceId.ACT2_STANDARD_BAN.title,
                    effectSummary = RetaliationCrisisChoiceId.ACT2_STANDARD_BAN.effectSummary,
                    accent = CrimsonAlert,
                    isPrimary = false,
                    testTag = "btn_retaliation_act2_standard_ban",
                    onClick = { onSelectChoice(RetaliationCrisisChoiceId.ACT2_STANDARD_BAN) }
                )
            }

            else -> {
                CrisisChoiceActionCard(
                    title = RetaliationCrisisChoiceId.ACT3_ZERO_TOLERANCE_BYLAWS.title,
                    effectSummary = RetaliationCrisisChoiceId.ACT3_ZERO_TOLERANCE_BYLAWS.effectSummary,
                    accent = EmeraldAccent,
                    isPrimary = true,
                    testTag = "btn_retaliation_act3_bylaws",
                    onClick = { onSelectChoice(RetaliationCrisisChoiceId.ACT3_ZERO_TOLERANCE_BYLAWS) }
                )
                CrisisChoiceActionCard(
                    title = RetaliationCrisisChoiceId.ACT3_INDEPENDENT_SAFETY_CZAR.title,
                    effectSummary = RetaliationCrisisChoiceId.ACT3_INDEPENDENT_SAFETY_CZAR.effectSummary,
                    accent = CyanAccent,
                    isPrimary = false,
                    testTag = "btn_retaliation_act3_safety_czar",
                    onClick = { onSelectChoice(RetaliationCrisisChoiceId.ACT3_INDEPENDENT_SAFETY_CZAR) }
                )
            }
        }
    }
}

