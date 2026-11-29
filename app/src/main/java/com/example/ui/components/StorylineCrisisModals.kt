package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.EndorsementCrisisEngine
import com.example.model.EndorsementCrisisPath
import com.example.model.EndorsementCrisisState
import com.example.model.RsnCrisisEngine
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
        1 -> "ACT I OF III • TELEVISED COVER-UP"
        2 -> "ACT II OF III • \$${EndorsementCrisisEngine.STAGE2_THREAT_MILLIONS}M STANDOFF"
        else -> "ACT III OF III • OFFSEASON CHARTER"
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

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 690.dp)
                .testTag("endorsement_crisis_modal"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.8.dp, accent.copy(alpha = 0.80f)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            imageVector = Icons.Default.Storefront,
                            contentDescription = "Sneaker and Sponsor Revolt",
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stageBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = accent,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = headlineTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Stage $activeStage/3",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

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
                            fontWeight = FontWeight.Bold,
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
                        StorylineChoiceCard(
                            title = EndorsementCrisisPath.FINE_AND_WARN.title,
                            effectSummary = EndorsementCrisisPath.FINE_AND_WARN.effectSummary,
                            accent = AmberWarning,
                            isPrimary = true,
                            testTag = "btn_endorse_fine_and_warn",
                            onClick = { onSelectChoice(EndorsementCrisisPath.FINE_AND_WARN) }
                        )
                        StorylineChoiceCard(
                            title = EndorsementCrisisPath.IGNORE_INCIDENT.title,
                            effectSummary = EndorsementCrisisPath.IGNORE_INCIDENT.effectSummary,
                            accent = CyanAccent,
                            isPrimary = false,
                            testTag = "btn_endorse_ignore",
                            onClick = { onSelectChoice(EndorsementCrisisPath.IGNORE_INCIDENT) }
                        )
                    }

                    2 -> {
                        StorylineChoiceCard(
                            title = EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN.title,
                            effectSummary = EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN.effectSummary,
                            accent = CrimsonAlert,
                            isPrimary = true,
                            testTag = "btn_endorse_gear_ban",
                            onClick = { onSelectChoice(EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN) }
                        )
                        StorylineChoiceCard(
                            title = EndorsementCrisisPath.CARVE_OUT_COMPROMISE.title,
                            effectSummary = EndorsementCrisisPath.CARVE_OUT_COMPROMISE.effectSummary,
                            accent = GoldPrimary,
                            isPrimary = false,
                            testTag = "btn_endorse_carve_out",
                            onClick = { onSelectChoice(EndorsementCrisisPath.CARVE_OUT_COMPROMISE) }
                        )
                        StorylineChoiceCard(
                            title = EndorsementCrisisPath.VOID_SPONSOR_EXCLUSIVITY.title,
                            effectSummary = EndorsementCrisisPath.VOID_SPONSOR_EXCLUSIVITY.effectSummary,
                            accent = EmeraldAccent,
                            isPrimary = false,
                            testTag = "btn_endorse_void_exclusivity",
                            onClick = { onSelectChoice(EndorsementCrisisPath.VOID_SPONSOR_EXCLUSIVITY) }
                        )
                    }

                    else -> {
                        StorylineChoiceCard(
                            title = EndorsementCrisisPath.SUPERSTAR_ROYALTY_POOL.title,
                            effectSummary = EndorsementCrisisPath.SUPERSTAR_ROYALTY_POOL.effectSummary,
                            accent = EmeraldAccent,
                            isPrimary = true,
                            testTag = "btn_endorse_royalty_pool",
                            onClick = { onSelectChoice(EndorsementCrisisPath.SUPERSTAR_ROYALTY_POOL) }
                        )
                        StorylineChoiceCard(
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
        1 -> "ACT I OF III • PAYMENT DEFAULT"
        2 -> "ACT II OF III • CHAPTER 11 BANKRUPTCY"
        else -> "ACT III OF III • THE REVENUE HOLE"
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

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 690.dp)
                .testTag("rsn_crisis_modal"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.8.dp, accent.copy(alpha = 0.80f)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = "RSN Cable Collapse",
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stageBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = accent,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = headlineTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Stage $activeStage/3",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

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
                            fontWeight = FontWeight.Bold,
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
                        StorylineChoiceCard(
                            title = RsnCrisisPath.BRIDGE_LOAN.title,
                            effectSummary = RsnCrisisPath.BRIDGE_LOAN.effectSummary,
                            accent = EmeraldAccent,
                            isPrimary = true,
                            testTag = "btn_rsn_bridge_loan",
                            onClick = { onSelectChoice(RsnCrisisPath.BRIDGE_LOAN) }
                        )
                        StorylineChoiceCard(
                            title = RsnCrisisPath.REFUSE_AID.title,
                            effectSummary = RsnCrisisPath.REFUSE_AID.effectSummary,
                            accent = CrimsonAlert,
                            isPrimary = false,
                            testTag = "btn_rsn_refuse_aid",
                            onClick = { onSelectChoice(RsnCrisisPath.REFUSE_AID) }
                        )
                    }

                    2 -> {
                        StorylineChoiceCard(
                            title = RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP.title,
                            effectSummary = RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP.effectSummary,
                            accent = EmeraldAccent,
                            isPrimary = true,
                            testTag = "btn_rsn_free_app",
                            onClick = { onSelectChoice(RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP) }
                        )
                        StorylineChoiceCard(
                            title = RsnCrisisPath.SELL_TO_TECH_STREAMER.title,
                            effectSummary = RsnCrisisPath.SELL_TO_TECH_STREAMER.effectSummary,
                            accent = CyanAccent,
                            isPrimary = false,
                            testTag = "btn_rsn_tech_streamer",
                            onClick = { onSelectChoice(RsnCrisisPath.SELL_TO_TECH_STREAMER) }
                        )
                        StorylineChoiceCard(
                            title = RsnCrisisPath.MOVE_TO_FREE_ANTENNA_TV.title,
                            effectSummary = RsnCrisisPath.MOVE_TO_FREE_ANTENNA_TV.effectSummary,
                            accent = GoldPrimary,
                            isPrimary = false,
                            testTag = "btn_rsn_antenna_tv",
                            onClick = { onSelectChoice(RsnCrisisPath.MOVE_TO_FREE_ANTENNA_TV) }
                        )
                    }

                    else -> {
                        StorylineChoiceCard(
                            title = RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING.title,
                            effectSummary = RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING.effectSummary,
                            accent = GoldPrimary,
                            isPrimary = true,
                            testTag = "btn_rsn_revenue_sharing",
                            onClick = { onSelectChoice(RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING) }
                        )
                        StorylineChoiceCard(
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
    }
}

@Composable
private fun StorylineChoiceCard(
    title: String,
    effectSummary: String,
    accent: Color,
    isPrimary: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = accent.copy(alpha = if (isPrimary) 0.13f else 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = effectSummary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            if (isPrimary) {
                Button(
                    onClick = onClick,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag(testTag)
                ) {
                    Text(
                        text = title,
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onClick,
                    border = BorderStroke(1.3.dp, accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag(testTag)
                ) {
                    Text(
                        text = title,
                        color = accent,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
