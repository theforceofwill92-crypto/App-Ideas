package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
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
import com.example.model.*
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.RoyalBlueAccent
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RealignmentPlayoffsScreen(
    uiState: LeagueUiState,
    viewModel: LeagueViewModel
) {
    BackHandler {
        viewModel.openRealignmentPlayoffsScreen(false)
    }

    val realignState = uiState.realignmentPlayoffState
    val activeDivisions = realignState.divisions
    val activeConferences = Conference.values().filter { it in realignState.enabledConferences }
    val internationalConfs = remember { Conference.values().filter { it.isContinentalInternational } }
    var teamPendingReassign by remember { mutableStateOf<Franchise?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Realignment & Playoffs",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activeConferences.size} Conferences • ${activeDivisions.size} Divisions • ${realignState.selectedPlayoffPreset.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.openRealignmentPlayoffsScreen(false) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_realignment_playoffs")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back from Realignment and Playoffs"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("realignment_playoffs_screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section 1: League Structure (Conferences + 4/6/8 Divisions + Auto-Align)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, GoldPrimary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .testTag("card_realignment_structure"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "CONFERENCE & DIVISION STRUCTURE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "Configure 4, 6, or 8 total divisions across Eastern, Western, and optional International conferences.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Division count presets: 4, 6, 8
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DivisionCountPreset.values().forEach { preset ->
                                val selected = realignState.targetDivisionCount == preset.count
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setTotalDivisionCount(preset.count) },
                                    label = {
                                        Text(
                                            text = "${preset.count} Divs",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("chip_division_count_${preset.count}")
                                )
                            }
                        }

                        // Conferences row (2 NA + International toggles)
                        Text(
                            text = "Active Conferences (2 North America + International)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(Conference.EASTERN, Conference.WESTERN)) { baseConf ->
                                FilterChip(
                                    selected = true,
                                    onClick = {},
                                    enabled = false,
                                    label = {
                                        Text(
                                            text = "${baseConf.shortCode} (Core)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("chip_core_conf_${baseConf.name.lowercase()}")
                                )
                            }
                            items(internationalConfs) { intlConf ->
                                val enabled = intlConf in realignState.enabledConferences
                                FilterChip(
                                    selected = enabled,
                                    onClick = {
                                        viewModel.toggleInternationalConferenceInRealignment(intlConf, !enabled)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (enabled) Icons.Default.Check else Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = intlConf.regionLabel,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("chip_intl_conf_${intlConf.name.lowercase()}")
                                )
                            }
                        }

                        Button(
                            onClick = { viewModel.autoAlignByGeography() },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("btn_auto_align_by_geography")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Auto-Align by Geography",
                                color = Color.Black,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            // Section 2: Realignment Warnings & Penalties
            item {
                val warnings = realignState.warnings
                val cardAccent = if (warnings.isEmpty()) EmeraldAccent else CrimsonAlert
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, cardAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .testTag("card_realignment_warnings"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (warnings.isEmpty()) Icons.Default.Verified else Icons.Default.Warning,
                                contentDescription = null,
                                tint = cardAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (warnings.isEmpty()) {
                                    "GEOGRAPHY & RIVALRY INTEGRITY VERIFIED"
                                } else {
                                    "${warnings.size} REALIGNMENT WARNING${if (warnings.size > 1) "S" else ""} ACTIVE"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = cardAccent
                            )
                        }

                        if (warnings.isEmpty()) {
                            Text(
                                text = "Every club sits inside its matching geographic corridor and all historic divisional rivals share a division.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("banner_alignment_clean")
                            )
                        } else {
                            warnings.forEach { warn ->
                                val isTravelAdvisory = warn.type == RealignmentWarningType.OVERSEAS_COASTAL_TRAVEL
                                val warnAccent = if (isTravelAdvisory) GoldPrimary else CrimsonAlert
                                Surface(
                                    color = warnAccent.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, warnAccent.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("warning_item_${warn.id}")
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "${warn.type.label}: ${warn.title}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Black,
                                            color = warnAccent
                                        )
                                        Text(
                                            text = warn.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isTravelAdvisory) "Advisory: ${warn.penaltySummary}" else "Penalty: ${warn.penaltySummary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = GoldPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Playoff Format Selector (3 Presets)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, RoyalBlueAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .testTag("card_playoff_format_selector"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "PLAYOFF FORMAT PRESETS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = RoyalBlueAccent,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = "Active Rule: ${uiState.ruleBook.playoffRules.formatSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        PlayoffFormatPreset.values().forEach { preset ->
                            val isSelected = realignState.selectedPlayoffPreset == preset
                            val accent = Color(preset.accentColorHex)
                            val previewRules = preset.toPlayoffRules(
                                activeDivisionCount = activeDivisions.size,
                                teamCount = uiState.franchises.size,
                                seriesFormat = uiState.ruleBook.playoffRules.seriesFormat
                            )
                            Surface(
                                color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.6.dp else 1.dp,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { viewModel.selectPlayoffFormatPreset(preset) }
                                    .testTag("card_playoff_preset_${preset.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = preset.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Black,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Surface(
                                            color = accent.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = preset.tvCashLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = preset.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    val impactTags = buildList {
                                        add("${previewRules.fieldSize} Teams")
                                        if (previewRules.firstRoundByesCount > 0) add("#1/#2 Seed Byes")
                                        if (preset.fanSentimentDelta > 0) add("+Purist Fan Sentiment")
                                        if (preset.ownerApprovalDelta > 0) add("+${preset.ownerApprovalDelta} Owner Approval")
                                        if (preset.unionHappinessDelta < 0) add("${preset.unionHappinessDelta} Union Happiness")
                                    }
                                    Text(
                                        text = impactTags.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 3B: Regional Postseason Vote & World Championship Configuration
            item(key = "realign_playoff_series_vote") {
                com.example.ui.components.PlayoffFormatCommitteeCard(
                    playoffSystemState = uiState.playoffSystemState,
                    onVoteFormat = { format -> viewModel.votePlayoffSeriesFormatInCommittee(format) },
                    onToggleAsymmetricRules = { enabled -> viewModel.toggleAsymmetricConferenceRules(enabled) }
                )
            }

            if ((uiState.playoffSystemState.seriesFormat == PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL ||
                    (uiState.worldChampionshipState.isIntercontinentalEnabled &&
                        uiState.worldChampionshipState.selectedFormat != WorldChampionshipFormat.BEST_OF_7_2_3_2)) &&
                uiState.playoffSystemState.hostCityBids.isNotEmpty()
            ) {
                item(key = "realign_super_bowl_host_bids") {
                    com.example.ui.components.SuperBowlHostSelectionCard(
                        playoffSystemState = uiState.playoffSystemState,
                        onSelectBid = { bidId -> viewModel.selectSuperBowlHostBid(bidId) }
                    )
                }
            }

            item(key = "realign_world_championship_config") {
                com.example.ui.components.WorldChampionshipConfigCard(
                    worldState = uiState.worldChampionshipState,
                    onSelectFormat = { fmt -> viewModel.selectWorldChampionshipFormat(fmt) },
                    onSelectBroadcastTimeZone = { tz -> viewModel.selectGlobalBroadcastTimeZone(tz) }
                )
            }

            // Section 4: Divisions & Team Reassignment Roster
            activeConferences.forEach { conf ->
                val confDivs = activeDivisions.filter { it.conference == conf }
                if (confDivs.isNotEmpty()) {
                    item(key = "header_${conf.name}") {
                        val confColor = Color(conf.badgeColorHex)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(confColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${conf.displayName.uppercase()} (${confDivs.size} DIVISIONS)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = confColor
                            )
                        }
                    }

                    items(confDivs, key = { it.id }) { division ->
                        val divTeams = uiState.franchises.filter {
                            it.divisionId.ifBlank { it.division.name } == division.id
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("division_card_${division.id.lowercase()}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = division.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text(
                                            text = "ID: ${division.id} • Expected Region: ${division.expectedRegions.joinToString("/")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "${divTeams.size} Clubs",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                if (divTeams.isEmpty()) {
                                    Text(
                                        text = "No franchises currently assigned to ${division.name}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    divTeams.forEach { team ->
                                        val isMismatched = team.id in realignState.mismatchedTeamIds
                                        val hasOverseasTravelWarning = realignState.warnings.any {
                                            it.type == RealignmentWarningType.OVERSEAS_COASTAL_TRAVEL &&
                                                it.franchiseId == team.id
                                        }
                                        val hasSplitRival = realignState.warnings.any {
                                            it.type == RealignmentWarningType.HISTORIC_RIVAL_SEPARATED &&
                                                (it.franchiseId == team.id || it.secondaryFranchiseId == team.id)
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                when {
                                                    isMismatched -> CrimsonAlert.copy(alpha = 0.7f)
                                                    hasOverseasTravelWarning || hasSplitRival -> GoldPrimary.copy(alpha = 0.7f)
                                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                                }
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("team_division_row_${team.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(10.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(team.colorHex))
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = team.teamFullName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = "${team.resolvedContinentBloc} (${team.resolvedTimeZoneBelt}) • Fatigue ${team.fatigue}/100 • Owner ${team.ownership.ownerApproval}%",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (isMismatched) {
                                                        Text(
                                                            text = "Geo Mismatch (+10 wkly fatigue, -8 Owner Approval)",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = CrimsonAlert
                                                        )
                                                    } else if (hasOverseasTravelWarning) {
                                                        Text(
                                                            text = "Coastal NA Attachment • Transoceanic Travel Warning",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = GoldPrimary
                                                        )
                                                    } else if (hasSplitRival) {
                                                        Text(
                                                            text = "Historic Rival Split (-5 Fan Sentiment)",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = GoldPrimary
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                OutlinedButton(
                                                    onClick = { teamPendingReassign = team },
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("btn_reassign_team_${team.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.SwapHoriz,
                                                        contentDescription = "Reassign ${team.teamFullName}",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Move", fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
        }
    }

    teamPendingReassign?.let { selectedTeam ->
        AlertDialog(
            onDismissRequest = { teamPendingReassign = null },
            modifier = Modifier.testTag("dialog_reassign_team"),
            title = {
                Text(
                    text = "Move ${selectedTeam.teamFullName}",
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${selectedTeam.resolvedContinentBloc} (${selectedTeam.resolvedTimeZoneBelt}) • Division: ${selectedTeam.divisionId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeDivisions.forEach { targetDiv ->
                            val isCurrent = selectedTeam.divisionId.ifBlank { selectedTeam.division.name } == targetDiv.id
                            val wouldMismatch = RealignmentPlayoffEngine.isTeamGeographicallyMismatched(
                                team = selectedTeam,
                                division = targetDiv,
                                enabledConferences = realignState.enabledConferences,
                                allFranchises = uiState.franchises
                            )
                            Surface(
                                color = if (isCurrent) GoldPrimary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isCurrent -> GoldPrimary
                                        wouldMismatch -> CrimsonAlert.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        viewModel.reassignFranchiseToDivisionId(selectedTeam.id, targetDiv.id)
                                        teamPendingReassign = null
                                    }
                                    .testTag("btn_pick_division_${targetDiv.id}")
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
                                            text = "${targetDiv.name} (${targetDiv.conference.shortCode})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (wouldMismatch) {
                                                "Warning: Geographic Mismatch (+10 fatigue, -8 Owner Approval)"
                                            } else {
                                                "Geographic Match (${targetDiv.expectedRegions.joinToString("/")})"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (wouldMismatch) CrimsonAlert else EmeraldAccent
                                        )
                                    }
                                    if (isCurrent) {
                                        Text(
                                            text = "Current",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = GoldPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { teamPendingReassign = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Close")
                }
            }
        )
    }
}
