package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.example.model.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGameSetupScreen(
    initialCommissionerName: String = "Commissioner Sterling",
    initialLeagueName: String = "Apex Premier League",
    savedRunsCount: Int = 0,
    onDismiss: () -> Unit,
    onOpenHallOfCommissioners: () -> Unit,
    onCreateLeague: (NewGameSetupConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onDismiss() }

    var commissionerName by remember { mutableStateOf(initialCommissionerName.ifBlank { "Commissioner Sterling" }) }
    var leagueName by remember { mutableStateOf(initialLeagueName.ifBlank { "Apex Premier League" }) }
    var selectedSport by remember { mutableStateOf(SportType.BASKETBALL) }
    var selectedMakeup by remember { mutableStateOf(PlayerMakeup.MIXED_COED) }
    var selectedEra by remember { mutableStateOf(StartingEra.MODERN_STREAMING_ERA) }
    var selectedArchetype by remember { mutableStateOf(CommissionerArchetype.MEDIA_MOGUL) }

    val orderedSports = remember {
        listOf(
            SportType.FOOTBALL,
            SportType.SOCCER,
            SportType.BASKETBALL,
            SportType.BASEBALL,
            SportType.HOCKEY
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("new_league_dialog_card"),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "NEW GAME SETUP",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary
                        )
                        Text(
                            text = "MASTER_LEAGUE_SCHEMA • Local Save Ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_new_game_setup")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenHallOfCommissioners,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_top_hall_of_commissioners")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Hall of Commissioners",
                            tint = GoldPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val eraCash = selectedEra.initialCashReservesMillions + selectedArchetype.cashBonusMillions
                    Text(
                        text = "${selectedEra.startYear} • \$${selectedEra.initialSalaryCapMillions}M Cap • \$${eraCash}M Cash • ${selectedSport.defaultSeasonWeeks}W • ${selectedSport.defaultPlayoffFormat.shortBadge}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CyanAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 620.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("btn_cancel_new_game_setup")
                        ) {
                            Text("Cancel", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                if (leagueName.isNotBlank() && commissionerName.isNotBlank()) {
                                    onCreateLeague(
                                        NewGameSetupConfig(
                                            commissionerName = commissionerName.trim(),
                                            leagueName = leagueName.trim(),
                                            sportType = selectedSport,
                                            playerMakeup = selectedMakeup,
                                            startingEra = selectedEra,
                                            commissionerArchetype = selectedArchetype
                                        )
                                    )
                                }
                            },
                            enabled = leagueName.isNotBlank() && commissionerName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("confirm_create_league_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RocketLaunch,
                                contentDescription = "Launch League",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Launch League",
                                color = Color.Black,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("new_game_setup_screen"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Hero & Hall of Commissioners Banner
                item(key = "setup_hero") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.2.dp, GoldPrimary.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            GoldPrimary.copy(alpha = 0.16f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "FOUND SPORTS EMPIRE",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary
                            )
                            Text(
                                text = "Configure your league identity, discipline, era economics & commissioner doctrine.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onOpenHallOfCommissioners,
                                border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_hall_of_commissioners")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = "Hall of Commissioners",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (savedRunsCount > 0) {
                                        "Hall of Commissioners ($savedRunsCount Saved Runs)"
                                    } else {
                                        "Hall of Commissioners"
                                    },
                                    color = GoldPrimary,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }

                // Identity Section
                item(key = "identity_inputs") {
                    SetupSectionCard(
                        stepNumber = "IDENTITY",
                        title = "Commissioner & League Name",
                        accent = GoldPrimary
                    ) {
                        OutlinedTextField(
                            value = commissionerName,
                            onValueChange = { commissionerName = it },
                            label = { Text("Commissioner Name") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = "Commissioner Name", tint = GoldPrimary)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("commissioner_name_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = leagueName,
                            onValueChange = { leagueName = it },
                            label = { Text("League Name") },
                            leadingIcon = {
                                Icon(Icons.Default.Shield, contentDescription = "League Name", tint = CyanAccent)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("league_name_input")
                        )
                    }
                }

                // 1) Starting Sport Header & Cards (each card is its own LazyColumn item for smooth mobile scrolling)
                item(key = "sport_header") {
                    SetupSectionHeader(
                        stepNumber = "1",
                        title = "Starting Sport",
                        subtitle = "Sets season length, box-score columns & default playoff format",
                        accent = CyanAccent
                    )
                }

                items(orderedSports, key = { "sport_${it.name}" }) { sport ->
                    val isSelected = sport == selectedSport
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedSport = sport }
                            .testTag("sport_choice_${sport.name}")
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) GoldPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) GoldPrimary.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sport.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = if (isSelected) GoldPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SetupStatPill(
                                        text = "${sport.defaultSeasonWeeks}W Season",
                                        color = CyanAccent
                                    )
                                    SetupStatPill(
                                        text = sport.defaultPlayoffFormat.shortBadge,
                                        color = if (sport.defaultPlayoffFormat == PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL) AmberWarning else EmeraldAccent
                                    )
                                }
                            }
                            Text(
                                text = sport.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Box Score: ${sport.boxScoreColumnsSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) GoldPrimary.copy(alpha = 0.95f) else MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                // 2) Player Makeup
                item(key = "makeup_selector") {
                    SetupSectionCard(
                        stepNumber = "2",
                        title = "Player Makeup",
                        subtitle = "Filters procedural name pools across rosters, draft classes & free agency",
                        accent = VioletAccent
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlayerMakeup.values().forEach { makeup ->
                                val isSelected = makeup == selectedMakeup
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedMakeup = makeup }
                                        .testTag("makeup_choice_${makeup.name}")
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) VioletAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(12.dp)
                                        ),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) VioletAccent.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.surface
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = makeup.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Black,
                                            color = if (isSelected) VioletAccent else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val sampleNames = remember(selectedMakeup) {
                            ProceduralNamePools.firstNamesFor(selectedMakeup).take(5).joinToString(", ")
                        }
                        Text(
                            text = selectedMakeup.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Sample Name Pool: $sampleNames...",
                            style = MaterialTheme.typography.labelSmall,
                            color = VioletAccent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                // 3) Starting Era Header & Cards
                item(key = "era_header") {
                    SetupSectionHeader(
                        stepNumber = "3",
                        title = "Starting Era",
                        subtitle = "Sets founding year, salary cap, rival league threat & global conferences",
                        accent = EmeraldAccent
                    )
                }

                items(StartingEra.values().toList(), key = { "era_${it.name}" }) { era ->
                    val isSelected = era == selectedEra
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedEra = era }
                            .testTag("era_choice_${era.name}")
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) EmeraldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) EmeraldAccent.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = era.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = if (isSelected) EmeraldAccent else MaterialTheme.colorScheme.onSurface
                                )
                                SetupStatPill(
                                    text = "${era.startYear} • \$${era.initialSalaryCapMillions}M Cap",
                                    color = GoldPrimary
                                )
                            }
                            Text(
                                text = era.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SetupStatPill(
                                    text = "Cash \$${era.initialCashReservesMillions}M",
                                    color = CyanAccent
                                )
                                if (era.startsWithActiveRivalLeague) {
                                    SetupStatPill(
                                        text = "Active Rival League",
                                        color = CrimsonAlert
                                    )
                                }
                                if (era.overseasConferencesActive) {
                                    SetupStatPill(
                                        text = "NA + Overseas Conf.",
                                        color = VioletAccent
                                    )
                                }
                            }
                        }
                    }
                }

                // 4) Commissioner Archetype Header & Cards
                item(key = "archetype_header") {
                    SetupSectionHeader(
                        stepNumber = "4",
                        title = "Commissioner Archetype",
                        subtitle = "Sets starting stakeholder capital and executive reputation bonuses",
                        accent = AmberWarning
                    )
                }

                items(CommissionerArchetype.values().toList(), key = { "arch_${it.name}" }) { arch ->
                    val isSelected = arch == selectedArchetype
                    val accent = Color(arch.accentColorHex)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedArchetype = arch }
                            .testTag("archetype_choice_${arch.name}")
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) accent.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = arch.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface
                            )
                            SetupStatPill(
                                text = arch.badgeSummary,
                                color = accent
                            )
                            Text(
                                text = arch.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun SetupSectionHeader(
    stepNumber: String,
    title: String,
    subtitle: String? = null,
    accent: Color
) {
    Column(modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.2f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = stepNumber,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

@Composable
private fun SetupSectionCard(
    stepNumber: String,
    title: String,
    subtitle: String? = null,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = accent.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = stepNumber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SetupStatPill(
    text: String,
    color: Color
) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}
