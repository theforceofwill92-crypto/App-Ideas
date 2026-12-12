package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.SectionHeader
import com.example.ui.theme.*
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordBookScreen(
    uiState: LeagueUiState,
    viewModel: LeagueViewModel,
    initialSection: Int = uiState.recordBookInitialSection,
    rootTestTag: String = if (initialSection == 1) "trophy_cabinet_screen" else "record_book_screen"
) {
    BackHandler { viewModel.openRecordBook(false) }

    var selectedSection by rememberSaveable(initialSection) { mutableIntStateOf(initialSection.coerceIn(0, 1)) }
    var selectedRecordsTab by rememberSaveable { mutableIntStateOf(0) } // 0: Stats & Box, 1: Player Recs, 2: Team Recs, 3: Hall of Fame
    var selectedCabinetTab by rememberSaveable { mutableIntStateOf(0) } // 0: Champions, 1: Dynasties, 2: Awards, 3: Jerseys
    var leadersSubMode by rememberSaveable { mutableIntStateOf(0) } // 0: Season Leaders, 1: Box, 2: All-Time Career
    var selectedChampionFranchiseId by rememberSaveable { mutableStateOf<String?>(null) }
    var showRafterCeremonyPanel by rememberSaveable { mutableStateOf(true) }
    var rafterActionFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var hofActionFeedback by remember { mutableStateOf<String?>(null) }

    val statLabels = remember(uiState.sportType) { RecordBookEngine.getStatLabels(uiState.sportType) }
    val sortedSeasonLeaders = remember(uiState.seasonPlayerStats) {
        uiState.seasonPlayerStats.values.sortedWith(
            compareByDescending<PlayerSeasonStats> { it.totalPoints }
                .thenByDescending { it.ppg }
                .thenByDescending { it.totalAssists }
        )
    }
    val sortedWeekBoxScores = remember(uiState.currentWeekPlayerStats) {
        uiState.currentWeekPlayerStats.sortedByDescending { it.efficiencyScore }
    }
    val allTimeCareerLeaders = remember(uiState.playerCareers, uiState.countRivalLeagueSeasonsInHof) {
        PlayerCareerEngine.buildAllTimeCareerLeaders(
            profiles = uiState.playerCareers,
            countRivalLeagueSeasons = uiState.countRivalLeagueSeasonsInHof
        )
    }
    val sortedHallOfFame = remember(uiState.hallOfFame) {
        uiState.hallOfFame.sortedByDescending { it.inductionYear }
    }
    val retiredJerseyByPlayerId = remember(uiState.retiredJerseys) {
        uiState.retiredJerseys.associateBy { it.playerId }
    }
    val hofWaitingRoom = remember(uiState.playerCareers, uiState.currentYear, uiState.countRivalLeagueSeasonsInHof) {
        PlayerCareerEngine.buildHofWaitingRoom(
            profiles = uiState.playerCareers,
            currentYear = uiState.currentYear,
            countRivalLeagueSeasons = uiState.countRivalLeagueSeasonsInHof
        )
    }
    val hydratedChampions = remember(
        uiState.championshipTrophyRecords,
        uiState.valuationHistory,
        uiState.pastAwardsCeremonies,
        uiState.franchises,
        uiState.sportType
    ) {
        if (uiState.championshipTrophyRecords.isNotEmpty()) {
            uiState.championshipTrophyRecords.sortedByDescending { it.seasonYear }
        } else {
            TrophyCabinetEngine.hydrateHistoricalChampionsIfEmpty(
                existing = emptyList(),
                valuationHistory = uiState.valuationHistory,
                pastCeremonies = uiState.pastAwardsCeremonies,
                franchises = uiState.franchises,
                sportType = uiState.sportType
            )
        }
    }
    val filteredChampions = remember(hydratedChampions, selectedChampionFranchiseId) {
        if (selectedChampionFranchiseId == null) hydratedChampions
        else hydratedChampions.filter { it.championFranchiseId == selectedChampionFranchiseId }
    }
    val dynastyStreaks = remember(hydratedChampions, uiState.franchises) {
        TrophyCabinetEngine.computeDynastyStreaks(
            champions = hydratedChampions,
            franchises = uiState.franchises
        )
    }
    val commissionerAwards = remember(
        uiState.pastAwardsCeremonies,
        uiState.jobSecurityLegacyState,
        uiState.hallOfFame,
        uiState.currentYear
    ) {
        TrophyCabinetEngine.buildCommissionerAwardsTimeline(
            pastCeremonies = uiState.pastAwardsCeremonies,
            jobSecurityLegacyState = uiState.jobSecurityLegacyState,
            hallOfFame = uiState.hallOfFame,
            currentYear = uiState.currentYear
        )
    }
    val rafterCandidates = remember(
        uiState.franchises,
        uiState.hallOfFame,
        uiState.playerCareers,
        uiState.careerPlayerStats,
        uiState.retiredJerseys
    ) {
        TrophyCabinetEngine.buildRafterEligibilityCandidates(
            franchises = uiState.franchises,
            hallOfFame = uiState.hallOfFame,
            playerCareers = uiState.playerCareers,
            careerStats = uiState.careerPlayerStats,
            retiredJerseys = uiState.retiredJerseys
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag(rootTestTag),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                expandedHeight = 52.dp,
                title = {
                    Text(
                        text = "League Archives & Honors",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.openRecordBook(false) },
                        modifier = Modifier
                            .testTag("btn_close_record_book")
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = GoldPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Unified League Archives Hero Card + POTW Spotlight
            val latestPotw = uiState.weeklyAwards.firstOrNull()
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .testTag("trophy_cabinet_hero_card")
                    .border(1.2.dp, GoldPrimary.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(GoldPrimary.copy(alpha = 0.16f), RoyalBlueAccent.copy(alpha = 0.1f))
                            )
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(GoldPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = "League Archives Crest",
                                    tint = Color.Black,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${uiState.leagueName} (${uiState.sportType.displayName}) • ${uiState.commissionerName}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TrophyKpiChip(
                                label = "Records",
                                value = "${uiState.recordBook.allRecordsCount}",
                                accent = GoldPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TrophyKpiChip(
                                label = "HoF",
                                value = "${sortedHallOfFame.size}",
                                accent = EmeraldAccent,
                                modifier = Modifier.weight(1f)
                            )
                            TrophyKpiChip(
                                label = "Titles",
                                value = "${hydratedChampions.size}",
                                accent = CyanAccent,
                                modifier = Modifier.weight(1f)
                            )
                            TrophyKpiChip(
                                label = "Jerseys",
                                value = "${uiState.retiredJerseys.size}",
                                accent = RoyalBlueAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = latestPotw != null) {
                                    latestPotw?.let { viewModel.openPlayerCareerModal(it.playerId, it.playerName) }
                                }
                                .testTag("potw_spotlight_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (latestPotw != null) Icons.Default.Star else Icons.Default.BarChart,
                                    contentDescription = "Weekly Spotlight",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (latestPotw != null) {
                                        val prefix = if (latestPotw.isPlayoffs) "PO POTW W${latestPotw.week}" else "POTW W${latestPotw.week}"
                                        "$prefix: ${latestPotw.playerName} (${latestPotw.franchiseName}) • ${latestPotw.statLineSummary}"
                                    } else {
                                        "Season ${uiState.currentYear} Archive • ${uiState.jobSecurityLegacyState.legacyTier.title}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (latestPotw != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Tier 1 Unified Section Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .testTag("archive_section_switcher"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val recSelected = selectedSection == 0
                val cabSelected = selectedSection == 1
                Surface(
                    color = if (recSelected) GoldPrimary else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (recSelected) GoldPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 32.dp)
                        .clickable { selectedSection = 0 }
                        .testTag("mode_archive_records_hof")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = if (recSelected) Color.Black else GoldPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Record Book & Hall of Fame",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = if (recSelected) Color.Black else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = if (cabSelected) GoldPrimary else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (cabSelected) GoldPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 32.dp)
                        .clickable { selectedSection = 1 }
                        .testTag("mode_archive_trophy_cabinet")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MilitaryTech,
                            contentDescription = null,
                            tint = if (cabSelected) Color.Black else GoldPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Trophy Cabinet & Jerseys",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = if (cabSelected) Color.Black else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (selectedSection == 0) {
                TabRow(
                    selectedTabIndex = selectedRecordsTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = GoldPrimary,
                    modifier = Modifier.testTag("record_book_tabs")
                ) {
                    Tab(
                        selected = selectedRecordsTab == 0,
                        onClick = { selectedRecordsTab = 0 },
                        text = { Text("Stats & Box", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_rb_leaders")
                    )
                    Tab(
                        selected = selectedRecordsTab == 1,
                        onClick = { selectedRecordsTab = 1 },
                        text = { Text("Player Recs", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_rb_player_records")
                    )
                    Tab(
                        selected = selectedRecordsTab == 2,
                        onClick = { selectedRecordsTab = 2 },
                        text = { Text("Team Recs", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_rb_franchise_records")
                    )
                    Tab(
                        selected = selectedRecordsTab == 3,
                        onClick = { selectedRecordsTab = 3 },
                        text = { Text("HoF (${sortedHallOfFame.size})", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_rb_hall_of_fame")
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("record_book_content"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (selectedRecordsTab) {
                    // TAB 0: SEASON LEADERS, ALL-TIME CAREER LEADERS & WEEKLY BOX SCORES
                    0 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = leadersSubMode == 0,
                                    onClick = { leadersSubMode = 0 },
                                    label = { Text("Season (${sortedSeasonLeaders.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("chip_season_leaders")
                                )
                                FilterChip(
                                    selected = leadersSubMode == 1,
                                    onClick = { leadersSubMode = 1 },
                                    label = { Text("Box (${sortedWeekBoxScores.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("chip_week_box_scores")
                                )
                                FilterChip(
                                    selected = leadersSubMode == 2,
                                    onClick = { leadersSubMode = 2 },
                                    label = { Text("All-Time (${allTimeCareerLeaders.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("chip_all_time_leaders")
                                )
                            }
                        }

                        when (leadersSubMode) {
                            0 -> {
                                if (sortedSeasonLeaders.isEmpty()) {
                                    item {
                                        EmptyArchiveCard(
                                            title = "No Season Stats Logged Yet",
                                            subtitle = "Simulate at least one regular season or playoff week to track every roster player's stats."
                                        )
                                    }
                                } else {
                                    item {
                                        SectionHeader(title = "Season ${uiState.currentYear} Statistical Leaders")
                                    }
                                    itemsIndexed(sortedSeasonLeaders) { index, stat ->
                                        SeasonLeaderRowCard(
                                            rank = index + 1,
                                            stat = stat,
                                            labels = statLabels,
                                            onClick = { viewModel.openPlayerCareerModal(stat.playerId, stat.playerName) }
                                        )
                                    }
                                }
                            }
                            1 -> {
                                if (sortedWeekBoxScores.isEmpty()) {
                                    item {
                                        EmptyArchiveCard(
                                            title = "No Match Box Scores Available",
                                            subtitle = "Advance a regular season or playoff week to inspect every player's game-by-game performance."
                                        )
                                    }
                                } else {
                                    item {
                                        SectionHeader(title = "Latest Week Box Scores (All Players)")
                                    }
                                    itemsIndexed(
                                        items = sortedWeekBoxScores,
                                        key = { idx, line -> "${idx}_${line.playerId}_${line.week}_${line.opponentId}" }
                                    ) { _, line ->
                                        GameBoxScoreRowCard(
                                            line = line,
                                            labels = statLabels,
                                            onClick = { viewModel.openPlayerCareerModal(line.playerId, line.playerName) }
                                        )
                                    }
                                }
                            }
                            else -> {
                                item {
                                    SectionHeader(title = "All-Time Career Leaders")
                                }
                                item {
                                    Surface(
                                        color = if (uiState.countRivalLeagueSeasonsInHof) EmeraldAccent.copy(alpha = 0.14f) else AmberAccent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (uiState.countRivalLeagueSeasonsInHof) {
                                                "Ruling Active: Rival League seasons ARE counted toward all-time totals. Tap any player for full career log."
                                            } else {
                                                "Ruling Active: Rival League seasons EXCLUDED from official all-time totals (change in Hall of Fame tab)."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (uiState.countRivalLeagueSeasonsInHof) EmeraldAccent else AmberAccent,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                itemsIndexed(allTimeCareerLeaders, key = { idx, leader -> "${idx}_${leader.playerId}" }) { _, leader ->
                                    AllTimeCareerLeaderRowCard(
                                        row = leader,
                                        labels = statLabels,
                                        onClick = { viewModel.openPlayerCareerModal(leader.playerId, leader.playerName) }
                                    )
                                }
                            }
                        }
                    }

                    // TAB 1: PLAYER RECORDS (GAME, SEASON, CAREER)
                    1 -> {
                        item {
                            SectionHeader(title = "Player Single-Game Records")
                        }
                        items(uiState.recordBook.playerGameRecords, key = { "pg_${it.id}" }) { rec ->
                            RecordEntryCard(entry = rec)
                        }

                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            SectionHeader(title = "Player Single-Season Records")
                        }
                        items(uiState.recordBook.playerSeasonRecords, key = { "ps_${it.id}" }) { rec ->
                            RecordEntryCard(entry = rec)
                        }

                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            SectionHeader(title = "Player All-Time Career Records")
                        }
                        items(uiState.recordBook.playerCareerRecords, key = { "pc_${it.id}" }) { rec ->
                            RecordEntryCard(entry = rec)
                        }
                    }

                    // TAB 2: FRANCHISE RECORDS (GAME, SEASON)
                    2 -> {
                        item {
                            SectionHeader(title = "Franchise Single-Game Records")
                        }
                        items(uiState.recordBook.franchiseGameRecords, key = { "fg_${it.id}" }) { rec ->
                            RecordEntryCard(entry = rec)
                        }

                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            SectionHeader(title = "Franchise Single-Season Records")
                        }
                        items(uiState.recordBook.franchiseSeasonRecords, key = { "fs_${it.id}" }) { rec ->
                            RecordEntryCard(entry = rec)
                        }
                    }

                    // TAB 3: HALL OF FAME GALLERY & COMMISSIONER RULING
                    3 -> {
                        // Commissioner Ruling: Rival League Seasons
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_hof_rival_league_ruling")
                                    .border(1.dp, CyanAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "COMMISSIONER RULING: RIVAL LEAGUE STATS",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = CyanAccent
                                        )
                                        Text(
                                            text = "Count Rival League Seasons in Career & HoF",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (uiState.countRivalLeagueSeasonsInHof) {
                                                "Ruling: Rival seasons COUNT toward career totals & HoF."
                                            } else {
                                                "Ruling: Rival seasons EXCLUDED from career totals & HoF."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = uiState.countRivalLeagueSeasonsInHof,
                                        onCheckedChange = { viewModel.setCountRivalLeagueSeasonsInHof(it) },
                                        modifier = Modifier.testTag("switch_hof_count_rival_seasons")
                                    )
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = GoldPrimary.copy(alpha = 0.12f)),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "APEX IMMORTALS GALLERY (3-YEAR BALLOT RULE)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = GoldPrimary
                                        )
                                        Text(
                                            text = "Legends qualify 3 seasons after retirement. Tap any card for career logs.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // 3-Season Waiting Room & Manual Induction Trigger
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_hof_waiting_room"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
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
                                                text = "3-SEASON RETIREMENT WAITING ROOM (${hofWaitingRoom.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Black,
                                                color = GoldPrimary
                                            )
                                            Text(
                                                text = "Legends waiting for their 3rd post-retirement season.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        val readyCount = hofWaitingRoom.count { it.yearsRemaining == 0 && it.qualifiesUnderCurrentRuling }
                                        Button(
                                            onClick = {
                                                val (_, msg) = viewModel.inductEligibleHallOfFameLegends()
                                                hofActionFeedback = msg
                                            },
                                            enabled = readyCount > 0,
                                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 44.dp)
                                                .testTag("btn_induct_eligible_hof")
                                        ) {
                                            Text(
                                                text = if (readyCount > 0) "Induct ($readyCount)" else "None Ready",
                                                color = Color.Black,
                                                fontWeight = FontWeight.Black,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }

                                    hofActionFeedback?.let { msg ->
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldAccent
                                        )
                                    }

                                    if (hofWaitingRoom.isEmpty()) {
                                        Text(
                                            text = "No retired players currently in the 3-season waiting window.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        hofWaitingRoom.take(8).forEach { cand ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { viewModel.openPlayerCareerModal(cand.playerId, cand.playerName) }
                                                    .testTag("hof_waiting_${cand.playerId}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "${cand.playerName} (${cand.position})",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = CyanAccent
                                                        )
                                                        Text(
                                                            text = "Retired ${cand.retiredYear} • Eligible ${cand.eligibleYear} • ${cand.totals.totalPoints} ${statLabels.primaryShort}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Surface(
                                                        color = if (cand.yearsRemaining == 0 && cand.qualifiesUnderCurrentRuling) EmeraldAccent.copy(alpha = 0.2f) else GoldPrimary.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = when {
                                                                cand.yearsRemaining == 0 && cand.qualifiesUnderCurrentRuling -> "ELIGIBLE NOW"
                                                                cand.yearsRemaining == 0 -> "BELOW CUTOFF"
                                                                else -> "${cand.yearsRemaining}Y WAIT"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Black,
                                                            color = if (cand.yearsRemaining == 0 && cand.qualifiesUnderCurrentRuling) EmeraldAccent else GoldPrimary,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        itemsIndexed(sortedHallOfFame, key = { idx, inductee -> "${idx}_${inductee.id}" }) { _, inductee ->
                            HallOfFameInducteeCard(
                                inductee = inductee,
                                labels = statLabels,
                                retiredJersey = retiredJerseyByPlayerId[inductee.playerId],
                                onClick = { viewModel.openPlayerCareerModal(inductee.playerId, inductee.name) }
                            )
                        }
                    }
                    }
                }
            } else {
                TabRow(
                    selectedTabIndex = selectedCabinetTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = GoldPrimary,
                    modifier = Modifier.testTag("trophy_cabinet_tabs")
                ) {
                    Tab(
                        selected = selectedCabinetTab == 0,
                        onClick = { selectedCabinetTab = 0 },
                        text = { Text("Champions", fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("tab_trophy_champions")
                    )
                    Tab(
                        selected = selectedCabinetTab == 1,
                        onClick = { selectedCabinetTab = 1 },
                        text = { Text("Dynasties", fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("tab_trophy_dynasties")
                    )
                    Tab(
                        selected = selectedCabinetTab == 2,
                        onClick = { selectedCabinetTab = 2 },
                        text = { Text("Awards", fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("tab_trophy_awards")
                    )
                    Tab(
                        selected = selectedCabinetTab == 3,
                        onClick = { selectedCabinetTab = 3 },
                        text = { Text("Jerseys", fontWeight = FontWeight.Bold, maxLines = 1) },
                        modifier = Modifier.testTag("tab_trophy_jerseys")
                    )
                }

                when (selectedCabinetTab) {
                    0 -> ChampionsTabContent(
                        champions = filteredChampions,
                        franchises = uiState.franchises,
                        selectedFranchiseId = selectedChampionFranchiseId,
                        onSelectFranchise = { fId ->
                            selectedChampionFranchiseId = if (selectedChampionFranchiseId == fId) null else fId
                        },
                        onInspectFinalsMvp = { playerId, playerName ->
                            viewModel.openPlayerCareerModal(playerId, playerName)
                        }
                    )
                    1 -> DynastiesTabContent(dynasties = dynastyStreaks)
                    2 -> CommissionerAwardsTabContent(
                        awards = commissionerAwards,
                        pastCeremonies = uiState.pastAwardsCeremonies,
                        weeklyAwards = uiState.weeklyAwards,
                        onInspectPlayer = { playerId, playerName ->
                            viewModel.openPlayerCareerModal(playerId, playerName)
                        }
                    )
                    else -> RetiredJerseysTabContent(
                        retiredJerseys = uiState.retiredJerseys,
                        candidates = rafterCandidates,
                        showCeremonyPanel = showRafterCeremonyPanel,
                        feedback = rafterActionFeedback,
                        onToggleCeremonyPanel = { showRafterCeremonyPanel = !showRafterCeremonyPanel },
                        onRetireJersey = { franchiseId, playerId ->
                            rafterActionFeedback = viewModel.retireJerseyToRafters(franchiseId, playerId)
                        },
                        onInspectPlayer = { playerId, playerName ->
                            viewModel.openPlayerCareerModal(playerId, playerName)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SeasonLeaderRowCard(
    rank: Int,
    stat: PlayerSeasonStats,
    labels: SportStatLabels,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("season_leader_${stat.playerId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#$rank",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = if (rank <= 3) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(34.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stat.playerName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CyanAccent
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = RoyalBlueAccent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "${stat.position} • ${stat.overallRating} OVR",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = RoyalBlueAccent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = "${stat.franchiseName} • ${stat.gamesPlayed} REG${if (stat.playoffGamesPlayed > 0) " + ${stat.playoffGamesPlayed} PO" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${stat.ppg} ${labels.primaryShort}/G",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary
                )
                Text(
                    text = "${stat.totalPoints} ${labels.primaryShort} • ${stat.rpg} ${labels.secondaryShort} • ${stat.apg} ${labels.tertiaryShort}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldAccent,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun AllTimeCareerLeaderRowCard(
    row: AllTimeCareerLeaderRow,
    labels: SportStatLabels,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("all_time_leader_${row.playerId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#${row.rank}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = if (row.rank <= 3) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(34.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.playerName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CyanAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = row.statusBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = "${row.position} • ${row.teamName} • ${row.seasonsPlayed} YRS (${row.gamesPlayed} GP)${if (row.hasRivalSeasons && row.rivalSeasonsCounted) " *incl. Rival" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${row.totalPoints} ${labels.primaryShort}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary
                )
                Text(
                    text = "${row.ppg}/G • ${row.championships}x Champ • ${row.mvpCount} MVP",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldAccent,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun GameBoxScoreRowCard(
    line: PlayerGameStatLine,
    labels: SportStatLabels,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("box_score_${line.playerId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${line.playerName} (${line.position})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (line.isPlayoffs) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(color = GoldPrimary.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                            Text(
                                text = "PLAYOFFS",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${line.minutes} MIN • ${line.efficiencyScore} EFF",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = CyanAccent
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${line.franchiseName} ${if (line.teamWon) "W" else "L"} vs ${line.opponentName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${line.points} ${labels.primaryShort} | ${line.rebounds} ${labels.secondaryShort} | ${line.assists} ${labels.tertiaryShort} | ${line.stealsBlocks} ${labels.defenseShort}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = EmeraldAccent
            )
        }
    }
}

@Composable
private fun RecordEntryCard(entry: RecordEntry) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("record_entry_${entry.id}")
            .border(
                width = 1.dp,
                color = if (entry.isActiveEraRecord) GoldPrimary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                shape = RoundedCornerShape(12.dp)
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (entry.isActiveEraRecord) GoldPrimary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.recordTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = GoldPrimary
                    )
                    if (entry.isActiveEraRecord) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(color = EmeraldAccent.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                            Text(
                                text = "NEW ERA",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                color = EmeraldAccent,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (entry.isVoided) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(color = CrimsonAlert.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                            Text(
                                text = "RECORD VOIDED",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                color = CrimsonAlert,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = entry.holderName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "${entry.teamName} • ${entry.contextLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                color = if (entry.isActiveEraRecord) EmeraldAccent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f))
            ) {
                Text(
                    text = entry.valueDisplay,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = if (entry.isActiveEraRecord) EmeraldAccent else GoldPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun HallOfFameInducteeCard(
    inductee: HallOfFameInductee,
    labels: SportStatLabels,
    retiredJersey: RetiredJerseyRecord? = null,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("hof_inductee_${inductee.id}")
            .border(1.5.dp, GoldPrimary.copy(alpha = 0.65f), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(GoldPrimary.copy(alpha = 0.22f))
                            .border(1.5.dp, GoldPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = inductee.position,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "CLASS OF ${inductee.inductionYear} • ${inductee.legacyTier.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                            retiredJersey?.let { rj ->
                                Surface(
                                    color = CyanAccent.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "#${rj.jerseyNumber} RETIRED",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        color = CyanAccent,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = inductee.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = inductee.primaryFranchiseName,
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    color = GoldPrimary,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${inductee.championships}x RINGS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HofStatPill(label = "Career ${labels.primaryShort}", value = "${inductee.careerPoints}", modifier = Modifier.weight(1f))
                HofStatPill(label = "Career ${labels.secondaryShort}", value = "${inductee.careerRebounds}", modifier = Modifier.weight(1f))
                HofStatPill(label = "Career ${labels.tertiaryShort}", value = "${inductee.careerAssists}", modifier = Modifier.weight(1f))
                HofStatPill(label = "Peak OVR", value = "${inductee.peakRating}", modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = inductee.bio,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "\"${inductee.inductionQuote}\"",
                style = MaterialTheme.typography.bodySmall,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HofStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = EmeraldAccent)
            Text(text = label, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
internal fun WeeklyAwardRowCard(
    award: WeeklyPlayerAward,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("weekly_award_${award.seasonYear}_w${award.week}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = GoldPrimary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (award.isPlayoffs) "PO W${award.week}" else "W${award.week}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${award.playerName} (${award.position}) • ${award.franchiseName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${award.statLineSummary} vs ${award.opponentName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldAccent,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = "${award.impactScore} EFF",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = CyanAccent
            )
        }
    }
}

@Composable
private fun EmptyArchiveCard(title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(36.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun YearlyAwardsArchiveCard(
    ceremony: YearlyAwardsCeremony,
    onPlayerClick: (String) -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("yearly_awards_archive_${ceremony.year}")
            .border(1.2.dp, GoldPrimary.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ceremony.ceremonyTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary
                )
                Surface(color = GoldPrimary.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "${ceremony.year} GALA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            ceremony.awards.forEach { w ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (w.awardType != AnnualAwardType.EXECUTIVE_FRANCHISE) {
                                onPlayerClick(w.winnerName)
                            }
                        }
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = w.awardType.badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = Color(w.awardType.accentColorHex),
                        modifier = Modifier.width(82.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${w.winnerName} (${w.franchiseName})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (w.awardType != AnnualAwardType.EXECUTIVE_FRANCHISE) CyanAccent else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = w.primaryStatLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldAccent,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}
