package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CommissionerAwardCategory
import com.example.model.ChampionshipTrophyRecord
import com.example.model.DynastyStreakRecord
import com.example.model.RetiredJerseyRecord
import com.example.model.TrophyCabinetEngine
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.RoyalBlueAccent
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrophyCabinetScreen(
    uiState: LeagueUiState,
    viewModel: LeagueViewModel
) {
    BackHandler { viewModel.openTrophyCabinet(false) }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0: Champions, 1: Dynasties, 2: Awards, 3: Retired Jerseys
    var selectedChampionFranchiseId by rememberSaveable { mutableStateOf<String?>(null) }
    var showRafterCeremonyPanel by rememberSaveable { mutableStateOf(true) }
    var rafterActionFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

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
            .testTag("trophy_cabinet_screen"),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "HISTORICAL ARCHIVES & RAFTERS",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldPrimary,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "League Trophy Cabinet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.openTrophyCabinet(false) },
                        modifier = Modifier
                            .testTag("btn_close_trophy_cabinet")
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
            // KPI Summary Hero Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("trophy_cabinet_hero_card")
                    .border(1.2.dp, GoldPrimary.copy(alpha = 0.65f), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(GoldPrimary.copy(alpha = 0.18f), RoyalBlueAccent.copy(alpha = 0.12f))
                            )
                        )
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(GoldPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = "Trophy Cabinet Crest",
                                    tint = Color.Black,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${uiState.leagueName} • ${uiState.sportType.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldPrimary,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${uiState.commissionerName} Legacy • ${uiState.jobSecurityLegacyState.legacyTier.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TrophyKpiChip(
                                label = "Titles",
                                value = "${hydratedChampions.size}",
                                accent = GoldPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TrophyKpiChip(
                                label = "Dynasties",
                                value = "${dynastyStreaks.size}",
                                accent = EmeraldAccent,
                                modifier = Modifier.weight(1f)
                            )
                            TrophyKpiChip(
                                label = "Awards",
                                value = "${commissionerAwards.size}",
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
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = GoldPrimary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Champions", fontWeight = FontWeight.Bold, maxLines = 1) },
                    modifier = Modifier.testTag("tab_trophy_champions")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Dynasties", fontWeight = FontWeight.Bold, maxLines = 1) },
                    modifier = Modifier.testTag("tab_trophy_dynasties")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Awards", fontWeight = FontWeight.Bold, maxLines = 1) },
                    modifier = Modifier.testTag("tab_trophy_awards")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Jerseys", fontWeight = FontWeight.Bold, maxLines = 1) },
                    modifier = Modifier.testTag("tab_trophy_jerseys")
                )
            }

            when (selectedTab) {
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
                2 -> CommissionerAwardsTabContent(awards = commissionerAwards)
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

@Composable
private fun TrophyKpiChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChampionsTabContent(
    champions: List<ChampionshipTrophyRecord>,
    franchises: List<com.example.model.Franchise>,
    selectedFranchiseId: String?,
    onSelectFranchise: (String) -> Unit,
    onInspectFinalsMvp: (String?, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("trophy_champions_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "champ_filter_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(title = "Past Championship Banners")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "filter_all") {
                        FilterChip(
                            selected = selectedFranchiseId == null,
                            onClick = { selectedFranchiseId?.let { onSelectFranchise(it) } },
                            label = { Text("All Clubs (${franchises.size})") },
                            modifier = Modifier.testTag("chip_champ_filter_all")
                        )
                    }
                    items(franchises, key = { it.id }) { club ->
                        FilterChip(
                            selected = selectedFranchiseId == club.id,
                            onClick = { onSelectFranchise(club.id) },
                            label = { Text("${club.nickname} (${club.championships})") },
                            modifier = Modifier.testTag("chip_champ_filter_${club.id}")
                        )
                    }
                }
            }
        }

        if (champions.isEmpty()) {
            item(key = "champ_empty") {
                EmptyCabinetCard(
                    icon = Icons.Default.EmojiEvents,
                    title = "No Season Champions Crowned Yet",
                    description = "Simulate through the Championship Finals to raise the inaugural title banner into your trophy cabinet."
                )
            }
        } else {
            items(champions, key = { it.id }) { rec ->
                ChampionBannerCard(
                    record = rec,
                    onInspectMvp = { onInspectFinalsMvp(rec.finalsMvpPlayerId, rec.finalsMvpName) }
                )
            }
        }
    }
}

@Composable
private fun ChampionBannerCard(
    record: ChampionshipTrophyRecord,
    onInspectMvp: () -> Unit
) {
    val teamColor = Color(record.teamColorHex)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_trophy_champion_${record.seasonYear}")
            .border(1.2.dp, teamColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(teamColor.copy(alpha = 0.22f), MaterialTheme.colorScheme.surfaceVariant)
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(teamColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Championship Trophy",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "${record.seasonYear} ${record.sportType.displayName.uppercase()} CHAMPION",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldPrimary,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.7.sp
                        )
                        Text(
                            text = record.championTeamName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Surface(
                    color = GoldPrimary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = record.regularSeasonRecord,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Defeated ${record.runnerUpTeamName} (${record.seriesSummary})",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onInspectMvp)
                    .testTag("btn_inspect_fmvp_${record.seasonYear}"),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MilitaryTech,
                            contentDescription = "Finals MVP",
                            tint = EmeraldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Finals MVP: ${record.finalsMvpName}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = record.finalsMvpStatsSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "Career",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DynastiesTabContent(dynasties: List<DynastyStreakRecord>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("trophy_dynasties_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "dynasty_header") {
            SectionHeader(title = "Dynasty Streaks & Multi-Title Eras")
        }
        if (dynasties.isEmpty()) {
            item(key = "dynasty_empty") {
                EmptyCabinetCard(
                    icon = Icons.Default.Whatshot,
                    title = "No Modern Dynasties Established Yet",
                    description = "Win back-to-back titles or multiple championships within a 5-year window to etch a Dynasty banner here."
                )
            }
        } else {
            items(dynasties, key = { it.id }) { streak ->
                val accent = if (streak.isActiveDynasty) GoldPrimary else EmeraldAccent
                val clubColor = Color(streak.teamColorHex)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_dynasty_streak_${streak.id}")
                        .border(1.2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(clubColor.copy(alpha = 0.2f), MaterialTheme.colorScheme.surfaceVariant)
                                )
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = streak.streakTierLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = streak.franchiseName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black
                                )
                            }
                            Surface(
                                color = accent.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = if (streak.isActiveDynasty) "ACTIVE STREAK" else "${streak.titlesCount} TITLES",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (streak.startYear > 0) {
                            Text(
                                text = "Championship Window: ${streak.startYear} – ${streak.endYear}" +
                                    if (streak.consecutiveCount >= 2) " (${streak.consecutiveCount} consecutive)" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = streak.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (streak.signatureCorePlayers.isNotEmpty()) {
                            Text(
                                text = "Core Stars: ${streak.signatureCorePlayers.joinToString(" • ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommissionerAwardsTabContent(awards: List<com.example.model.CommissionerAwardRecord>) {
    var selectedCategory by rememberSaveable { mutableStateOf<CommissionerAwardCategory?>(null) }
    val filtered = remember(awards, selectedCategory) {
        if (selectedCategory == null) awards else awards.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("trophy_awards_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "awards_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(title = "Commissioner Honors & League Awards")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "award_filter_all") {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All (${awards.size})") }
                        )
                    }
                    items(CommissionerAwardCategory.values(), key = { it.name }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = if (selectedCategory == cat) null else cat
                            },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "awards_empty") {
                EmptyCabinetCard(
                    icon = Icons.Default.WorkspacePremium,
                    title = "No Honors Logged in This Filter",
                    description = "Complete seasons, ratify annual commissioner reviews, and unlock executive legacy plaques to populate this timeline."
                )
            }
        } else {
            items(filtered, key = { it.id }) { award ->
                val badgeColor = Color(award.category.badgeColorHex)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_comm_award_${award.id}")
                        .border(1.dp, badgeColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${award.seasonYear} • ${award.awardType.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.7.sp
                            )
                            Surface(
                                color = badgeColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = award.gradeOrValue,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = award.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "${award.recipientName} • ${award.teamOrContext}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = award.detailSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetiredJerseysTabContent(
    retiredJerseys: List<RetiredJerseyRecord>,
    candidates: List<com.example.model.RafterEligibilityCandidate>,
    showCeremonyPanel: Boolean,
    feedback: Pair<Boolean, String>?,
    onToggleCeremonyPanel: () -> Unit,
    onRetireJersey: (String, String) -> Unit,
    onInspectPlayer: (String?, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("trophy_jerseys_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (feedback != null) {
            item(key = "jersey_feedback") {
                val fbColor = if (feedback.first) EmeraldAccent else GoldPrimary
                Surface(
                    color = fbColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, fbColor.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = fbColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = feedback.second,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item(key = "rafters_header") {
            SectionHeader(title = "Arena Rafters & Retired Numbers (${retiredJerseys.size})")
        }

        if (retiredJerseys.isEmpty()) {
            item(key = "jerseys_empty") {
                EmptyCabinetCard(
                    icon = Icons.Default.Shield,
                    title = "Rafters Awaiting Their First Jersey Banner",
                    description = "Legends automatically have their jersey numbers retired upon retirement, or you can honor a Hall of Fame / franchise icon below."
                )
            }
        } else {
            items(retiredJerseys, key = { it.id }) { jersey ->
                RetiredJerseyBannerCard(
                    record = jersey,
                    onClick = { onInspectPlayer(jersey.playerId, jersey.playerName) }
                )
            }
        }

        item(key = "honor_legend_toggle") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCeremonyPanel)
                    .testTag("btn_toggle_rafter_ceremony"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Honor Legend",
                            tint = GoldPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Honor Legend in Arena Rafters",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "${candidates.size} eligible Hall of Famers, alumni & franchise stars",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showCeremonyPanel) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle Eligible Legends"
                    )
                }
            }
        }

        if (showCeremonyPanel) {
            items(candidates.take(16), key = { "${it.franchiseId}_${it.playerId}" }) { cand ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_rafter_candidate_${cand.playerId}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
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
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GoldPrimary.copy(alpha = 0.16f))
                                    .border(1.dp, GoldPrimary.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#${cand.preferredJerseyNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${cand.playerName} (${cand.position})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = cand.franchiseName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = cand.accoladeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onRetireJersey(cand.franchiseId, cand.playerId) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .testTag("btn_retire_jersey_${cand.playerId}")
                                .minimumInteractiveComponentSize()
                        ) {
                            Text("Retire #${cand.preferredJerseyNumber}", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RetiredJerseyBannerCard(
    record: RetiredJerseyRecord,
    onClick: () -> Unit
) {
    val teamColor = Color(record.teamColorHex)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("card_retired_jersey_${record.id}")
            .border(1.3.dp, teamColor.copy(alpha = 0.7f), RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(teamColor.copy(alpha = 0.24f), MaterialTheme.colorScheme.surfaceVariant)
                    )
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(teamColor)
                    .border(1.5.dp, GoldPrimary, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#${record.jerseyNumber}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${record.franchiseName.uppercase()} • RETIRED ${record.retiredYear}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldPrimary,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${record.playerName} (${record.position})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = record.accoladeSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldAccent,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (record.isHallOfFamer) {
                        Surface(
                            color = GoldPrimary.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "HALL OF FAME",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (record.isAutoRetired) "Auto Rafter Ceremony" else "Commissioner Honor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCabinetCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(32.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
