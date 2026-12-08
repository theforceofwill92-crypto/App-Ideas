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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.*
import com.example.ui.theme.*
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiTeamExpansionDraftScreen(
    uiState: LeagueUiState,
    viewModel: LeagueViewModel,
    modifier: Modifier = Modifier
) {
    val session = uiState.activeMultiTeamExpansionDraft ?: return

    var showCancelDialog by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(0) } // 0: Unprotected Pool, 1: Protected Lists, 2: Pick Log
    var selectedSourceTeamId by remember { mutableStateOf<String?>(null) }
    var selectedProtectedClubId by remember(uiState.franchises) {
        mutableStateOf(uiState.franchises.firstOrNull()?.id)
    }

    BackHandler {
        showCancelDialog = true
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("multi_team_expansion_draft_screen"),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Multi-Team Expansion Draft",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${session.expansionTeams.size} Expansion Clubs • ${session.phase.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { showCancelDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_cancel_multi_expansion_draft")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Abort Multi-Team Expansion Draft"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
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
                    .widthIn(max = 700.dp)
                    .testTag("multi_team_expansion_content"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Incoming Expansion Class Strip
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_multi_expansion_class"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.55f)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "INCOMING ${session.expansionTeams.size}-TEAM CLASS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    letterSpacing = 0.9.sp
                                )
                                Surface(
                                    color = EmeraldAccent.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "Total Fees: +\$${session.totalAdjustedFeesMillions}M",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = EmeraldAccent,
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                            .testTag("text_multi_expansion_total_fees")
                                    )
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(session.expansionTeams, key = { it.city.id }) { cfg ->
                                    val isOnClock = session.currentTeamOnClock?.city?.id == cfg.city.id
                                    val brand = Color(cfg.brandColorHex)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isOnClock) brand.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            width = if (isOnClock) 2.dp else 1.dp,
                                            color = if (isOnClock) GoldPrimary else brand.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier
                                            .widthIn(min = 148.dp)
                                            .testTag("chip_incoming_team_${cfg.city.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(brand)
                                                    .border(1.5.dp, Color(cfg.secondaryColorHex), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "#${cfg.draftOrderIndex + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color.White
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = cfg.fullName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Black,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val picksCount = session.picksForExpansionTeam(cfg.city.id).size
                                                Text(
                                                    text = "\$${cfg.adjustedFeeMillions}M • $picksCount/${session.totalRounds} picks",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    color = if (isOnClock) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // PHASE 1: PRE-DRAFT PROTECTION RULES SELECTION
                if (session.phase == MultiTeamExpansionPhase.RULE_SELECTION) {
                    item(key = "phase1_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "STEP 1 • SELECT PROTECTION RULES",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = CyanAccent,
                                letterSpacing = 0.9.sp
                            )
                            Text(
                                text = "Choose how many top-rated players each existing team can protect before exposing the rest to the shared unprotected pool.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    items(ExpansionProtectionRulePreset.values().toList(), key = { "rule_${it.name}" }) { preset ->
                        val selected = session.selectedRulePreset == preset
                        val accent = Color(preset.accentColorHex)
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectMultiTeamProtectionRule(preset) }
                                        .testTag("card_protection_rule_${preset.name.lowercase()}"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    ),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                                RadioButton(
                                                    selected = selected,
                                                    onClick = { viewModel.selectMultiTeamProtectionRule(preset) },
                                                    colors = RadioButtonDefaults.colors(selectedColor = accent)
                                                )
                                                Column {
                                                    Text(
                                                        text = preset.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                    Text(
                                                        text = "Protect Top ${preset.protectionLimit} Players / Club",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = accent
                                                    )
                                                }
                                            }

                                            Surface(
                                                color = accent.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "${preset.protectionLimit} Protected",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = accent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        Text(
                                            text = preset.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                                            ) {
                                                Text(
                                                    text = preset.feeImpactLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = GoldPrimary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                                            ) {
                                                Text(
                                                    text = preset.governanceImpactLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                    }

                    item(key = "phase1_custom_charter_controls") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_custom_expansion_charter_limits")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "CUSTOM DRAFT CHARTER LIMITS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = CyanAccent,
                                    letterSpacing = 0.8.sp
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Protection Limit / Club",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Range ${MultiTeamExpansionDraftEngine.MIN_PROTECTION_LIMIT}–${MultiTeamExpansionDraftEngine.MAX_PROTECTION_LIMIT} protected players",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconButton(
                                            enabled = session.protectionLimit > MultiTeamExpansionDraftEngine.MIN_PROTECTION_LIMIT,
                                            onClick = {
                                                viewModel.updateMultiTeamExpansionConfig(
                                                    protectionLimit = session.protectionLimit - 1
                                                )
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_protection_limit_minus")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Remove,
                                                contentDescription = "Decrease Protection Limit",
                                                tint = GoldPrimary
                                            )
                                        }
                                        Text(
                                            text = "${session.protectionLimit}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Black,
                                            color = GoldPrimary,
                                            modifier = Modifier.testTag("text_custom_protection_limit")
                                        )
                                        IconButton(
                                            enabled = session.protectionLimit < MultiTeamExpansionDraftEngine.MAX_PROTECTION_LIMIT,
                                            onClick = {
                                                viewModel.updateMultiTeamExpansionConfig(
                                                    protectionLimit = session.protectionLimit + 1
                                                )
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_protection_limit_plus")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "Increase Protection Limit",
                                                tint = GoldPrimary
                                            )
                                        }
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Max Losses Per Existing Club (${session.maxLossesPerTeam})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        (1..4).forEach { lossCap ->
                                            val isCapSelected = session.maxLossesPerTeam == lossCap
                                            FilterChip(
                                                selected = isCapSelected,
                                                onClick = {
                                                    viewModel.updateMultiTeamExpansionConfig(
                                                        maxLossesPerTeam = lossCap
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = "$lossCap Max",
                                                        fontWeight = if (isCapSelected) FontWeight.Black else FontWeight.SemiBold
                                                    )
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("btn_max_losses_$lossCap")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "phase1_pool_preview") {
                        // Pool Preview Card
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_protection_pool_preview")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "SHARED UNPROTECTED POOL",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = GoldPrimary
                                    )
                                    Text(
                                        text = "${session.unprotectedPool.size} Exposed Players • Max ${session.maxLossesPerTeam} Losses/Club",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${session.protectionLimit} Protected/Team",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black,
                                    color = CyanAccent
                                )
                            }
                        }
                    }

                    item(key = "phase1_lock_button") {
                        Button(
                            onClick = { viewModel.confirmMultiTeamProtectionRulesAndStartDraft() },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("btn_lock_protection_rules_start_draft")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = Color.Black)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Lock ${session.selectedRulePreset.title} & Start 10-Round Snake Draft",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // PHASE 3: DRAFT SUMMARY CARD + IMMEDIATE REALIGNMENT CTA
                if (session.phase == MultiTeamExpansionPhase.SUMMARY) {
                    item(key = "phase3_summary_header") {
                        MultiTeamExpansionSummaryHeaderCard(session = session)
                    }
                    items(session.expansionTeams, key = { "summary_team_${it.city.id}" }) { team ->
                        MultiTeamExpansionSummaryTeamCard(session = session, team = team)
                    }
                    item(key = "phase3_proceed_button") {
                        Button(
                            onClick = { viewModel.finalizeMultiTeamExpansionDraftAndOpenRealignment() },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("btn_proceed_to_realignment_after_multi_draft")
                        ) {
                            Text(
                                text = "Ratify Expansion & Open Offseason Realignment",
                                color = Color.Black,
                                fontWeight = FontWeight.Black
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.Black)
                        }
                    }
                }

                // PHASE 2: LIVE 10-ROUND SNAKE DRAFT WAR ROOM
                if (session.phase == MultiTeamExpansionPhase.SNAKE_DRAFT) {
                    item {
                        val roundOrder = session.snakeOrderForRound(session.currentRound)
                        val isReverseRound = session.currentRound % 2 == 0
                        val onClock = session.currentTeamOnClock
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_snake_draft_tracker"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.5.dp, CyanAccent.copy(alpha = 0.65f)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "ROUND ${session.currentRound} OF ${session.totalRounds} • ${if (isReverseRound) "REVERSE SNAKE ◀" else "FORWARD SNAKE ▶"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = CyanAccent,
                                            modifier = Modifier.testTag("text_snake_round_header")
                                        )
                                        Text(
                                            text = onClock?.let { "On the Clock: ${it.fullName}" } ?: "Completing Round",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Surface(
                                        color = GoldPrimary.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "${session.draftPicks.size}/${session.totalExpectedPicks} Picks",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Black,
                                            color = GoldPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = {
                                        (session.draftPicks.size.toFloat() / session.totalExpectedPicks.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = GoldPrimary,
                                    trackColor = MaterialTheme.colorScheme.surface
                                )

                                Text(
                                    text = "Round ${session.currentRound} Order: ${roundOrder.joinToString(" → ") { it.nickname }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { viewModel.simNextRoundMultiTeamExpansion() },
                                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("btn_sim_next_round_multi_expansion")
                                    ) {
                                        Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Sim Next Round",
                                            color = Color.Black,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Button(
                                        onClick = { viewModel.simAllMultiTeamExpansion() },
                                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("btn_sim_all_multi_expansion")
                                    ) {
                                        Icon(Icons.Default.FastForward, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Sim All",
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

                    // Existing Team Loss Cap Tracker (maxLossesPerTeam = 2)
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_existing_team_loss_caps"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "EXISTING FRANCHISE LOSS CAPS (MAX ${session.maxLossesPerTeam} PER TEAM)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(uiState.franchises, key = { it.id }) { team ->
                                        val losses = session.lossesForTeam(team.id)
                                        val capped = session.isExistingTeamCapped(team.id)
                                        val chipColor = when {
                                            capped -> CrimsonAlert
                                            losses == 1 -> AmberWarning
                                            else -> EmeraldAccent
                                        }
                                        FilterChip(
                                            selected = selectedSourceTeamId == team.id,
                                            onClick = {
                                                selectedSourceTeamId = if (selectedSourceTeamId == team.id) null else team.id
                                            },
                                            label = {
                                                Text(
                                                    text = if (capped) "${team.nickname} (${losses}/${session.maxLossesPerTeam} CAPPED)" else "${team.nickname} ($losses/${session.maxLossesPerTeam})",
                                                    fontWeight = if (capped) FontWeight.Black else FontWeight.SemiBold,
                                                    color = chipColor
                                                )
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("chip_loss_cap_${team.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Shared Tabs for SNAKE_DRAFT & SUMMARY review
                if (session.phase != MultiTeamExpansionPhase.RULE_SELECTION) {
                    item {
                        TabRow(
                            selectedTabIndex = activeTab,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = GoldPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            Tab(
                                selected = activeTab == 0,
                                onClick = { activeTab = 0 },
                                text = { Text("Unprotected (${session.unprotectedPool.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("tab_multi_unprotected_pool")
                            )
                            Tab(
                                selected = activeTab == 1,
                                onClick = { activeTab = 1 },
                                text = { Text("Protected (${session.protectionLimit}/Club)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("tab_multi_protected_lists")
                            )
                            Tab(
                                selected = activeTab == 2,
                                onClick = { activeTab = 2 },
                                text = { Text("Pick Log (${session.draftPicks.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("tab_multi_draft_log")
                            )
                        }
                    }

                    when (activeTab) {
                        0 -> {
                            val visiblePool = if (selectedSourceTeamId != null) {
                                session.unprotectedPool.filter { it.sourceTeamId == selectedSourceTeamId }
                            } else {
                                session.unprotectedPool
                            }
                            if (visiblePool.isEmpty()) {
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(Icons.Default.Shield, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(32.dp))
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = if (session.unprotectedPool.isEmpty()) {
                                                    "All existing franchises have reached the ${session.maxLossesPerTeam}-player loss cap or pool is exhausted. Remaining picks draw from supplemental Free Agency."
                                                } else {
                                                    "This franchise's remaining unprotected players were removed after reaching the ${session.maxLossesPerTeam}-loss limit."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(visiblePool.take(60), key = { it.id }) { player ->
                                    MultiExpansionPoolPlayerCard(
                                        player = player,
                                        canDraft = session.phase == MultiTeamExpansionPhase.SNAKE_DRAFT,
                                        onClockTeamName = session.currentTeamOnClock?.nickname,
                                        onDraft = { viewModel.draftPlayerInMultiTeamExpansion(player.id) }
                                    )
                                }
                            }
                        }

                        1 -> {
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(uiState.franchises, key = { "prot_tab_${it.id}" }) { club ->
                                        FilterChip(
                                            selected = selectedProtectedClubId == club.id,
                                            onClick = { selectedProtectedClubId = club.id },
                                            label = { Text(club.nickname, fontWeight = FontWeight.Bold) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("chip_protected_club_${club.id}")
                                        )
                                    }
                                }
                            }
                            val protectedList = selectedProtectedClubId?.let { session.protectedPlayersByTeam[it] }.orEmpty()
                            items(protectedList, key = { "prot_${it.id}" }) { player ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${player.name} (${player.position})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${player.sourceTeamName} • ${player.archetype} • Age ${player.age}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            color = EmeraldAccent.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "PROTECTED • ${player.overallRating} OVR",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Black,
                                                color = EmeraldAccent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            val picksReversed = session.draftPicks.reversed()
                            if (picksReversed.isEmpty()) {
                                item {
                                    Text(
                                        text = "No snake draft picks recorded yet. Tap Sim Next Round or Sim All to begin.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                items(picksReversed, key = { "pick_${it.overallPickNumber}" }) { pick ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("pick_log_item_${pick.overallPickNumber}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "R${pick.round}.P${pick.pickInRound} (#${pick.overallPickNumber}) • ${pick.expansionTeamName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = GoldPrimary
                                                )
                                                Text(
                                                    text = "${pick.player.name} (${pick.player.position}) — ${pick.player.overallRating} OVR",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "From: ${pick.player.sourceTeamName}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = "\$${pick.player.salaryMillions}M",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldAccent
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

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Abort Multi-Team Expansion Draft?") },
            text = {
                Text("Canceling now will discard this ${session.expansionTeams.size}-team expansion draft without adding franchises or modifying rosters.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelDialog = false
                        viewModel.cancelMultiTeamExpansionDraft()
                    },
                    modifier = Modifier.testTag("btn_confirm_abort_multi_expansion")
                ) {
                    Text("Abort Draft", color = CrimsonAlert, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text("Continue")
                }
            }
        )
    }
}

@Composable
private fun MultiExpansionPoolPlayerCard(
    player: ExpansionDraftPlayer,
    canDraft: Boolean,
    onClockTeamName: String?,
    onDraft: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_multi_pool_player_${player.id}"),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${player.overallRating} OVR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${player.name} (${player.position})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${player.sourceTeamName} • ${player.archetype} • Age ${player.age} • \$${player.salaryMillions}M/yr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (canDraft) {
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onDraft,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_draft_multi_player_${player.id}")
                ) {
                    Text(
                        text = if (onClockTeamName != null) "Draft" else "Pick",
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiTeamExpansionSummaryHeaderCard(
    session: MultiTeamExpansionDraftSession
) {
    val preset = session.selectedRulePreset
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, EmeraldAccent, RoundedCornerShape(18.dp))
            .testTag("card_multi_expansion_summary"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Celebration, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(30.dp))
                Column {
                    Text(
                        text = "10-ROUND EXPANSION DRAFT COMPLETE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = EmeraldAccent
                    )
                    Text(
                        text = "${session.expansionTeams.size} New Franchises Ready for Realignment",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Rules: ${preset.title} (Protect ${preset.protectionLimit}/club) • Capped Clubs (2/2): ${session.removedCappedTeamIds.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldPrimary
                    )
                    Text(
                        text = "Treasury Fees: +\$${session.totalAdjustedFeesMillions}M (${preset.feeImpactLabel}) • ${preset.governanceImpactLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiTeamExpansionSummaryTeamCard(
    session: MultiTeamExpansionDraftSession,
    team: MultiTeamExpansionTeamConfig
) {
    val topPicks = session.topPicksForExpansionTeam(team.city.id, limit = 3)
    val avgOvr = session.averageOvrForExpansionTeam(team.city.id)
    val brand = Color(team.brandColorHex)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, brand.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("summary_team_${team.city.id}")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(brand)
                            .border(1.5.dp, Color(team.secondaryColorHex), CircleShape)
                    )
                    Column {
                        Text(
                            text = team.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "${team.city.country} • Fee \$${team.adjustedFeeMillions}M • ${session.picksForExpansionTeam(team.city.id).size} Picks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = GoldPrimary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "$avgOvr AVG OVR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "TOP PICKS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = CyanAccent,
                fontSize = 10.sp
            )

            topPicks.forEach { pick ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${pick.overallPickNumber} (R${pick.round}) ${pick.player.name} (${pick.player.position})",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pick.player.overallRating} OVR • ${pick.player.sourceTeamName}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MultiTeamExpansionSetupDialog(
    uiState: LeagueUiState,
    viewModel: LeagueViewModel,
    initialSelectedCityIds: Set<String> = emptySet(),
    onDismiss: () -> Unit
) {
    val openCities = remember(uiState.cities) {
        uiState.cities.filter { !it.hasFranchise }
    }
    val initialChecked = remember(openCities, initialSelectedCityIds) {
        val matching = openCities.map { it.id }.filter { it in initialSelectedCityIds }.take(4)
        if (matching.size >= 2) matching.toSet() else openCities.take(2).map { it.id }.toSet()
    }
    var selectedCityIds by remember { mutableStateOf(initialChecked) }

    val colorPalette = remember { FranchiseIdentityEngine.brandColorPalette }
    val nicknameMap = remember { mutableStateMapOf<String, String>() }
    val colorMap = remember { mutableStateMapOf<String, Long>() }
    val ownershipMap = remember { mutableStateMapOf<String, OwnershipType>() }

    openCities.forEachIndexed { idx, city ->
        if (!nicknameMap.containsKey(city.id)) {
            val reqMatch = uiState.pendingExpansionRequests.find { it.city.id == city.id }
            nicknameMap[city.id] = reqMatch?.proposedNickname
                ?: viewModel.generateRandomFranchiseNickname(targetCityId = city.id)
        }
        if (!colorMap.containsKey(city.id)) {
            colorMap[city.id] = colorPalette[idx % colorPalette.size].hex
        }
        if (!ownershipMap.containsKey(city.id)) {
            ownershipMap[city.id] = OwnershipType.values()[idx % OwnershipType.values().size]
        }
    }

    val isValidCount = selectedCityIds.size in 2..4

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .testTag("dialog_multi_team_expansion_setup"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "SIMULTANEOUS EXPANSION (2–4 TEAMS)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary
                )
                Text(
                    text = "Select 2 to 4 Markets for Offseason Expansion",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Selected: ${selectedCityIds.size} / 4 (Min 2). You will choose protection rules (7 / 10 / 14) and run a 10-round snake draft next.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isValidCount) EmeraldAccent else CrimsonAlert
                )

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (openCities.size < 2) {
                        Text(
                            text = "At least 2 unawarded cities are required in the candidate pool.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert
                        )
                    } else {
                        openCities.forEach { city ->
                            val isChecked = city.id in selectedCityIds
                            val canSelectMore = selectedCityIds.size < 4
                            val brandHex = colorMap[city.id] ?: (colorPalette.firstOrNull()?.hex ?: 0xFF0EA5E9L)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChecked) GoldPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (isChecked) GoldPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCityIds = if (isChecked) {
                                            selectedCityIds - city.id
                                        } else if (canSelectMore) {
                                            selectedCityIds + city.id
                                        } else {
                                            selectedCityIds
                                        }
                                    }
                                    .testTag("multi_setup_city_${city.id}")
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { checked ->
                                                    selectedCityIds = if (checked && canSelectMore) {
                                                        selectedCityIds + city.id
                                                    } else if (!checked) {
                                                        selectedCityIds - city.id
                                                    } else selectedCityIds
                                                }
                                            )
                                            Column {
                                                Text(
                                                    text = "${city.name} (${city.country})",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Black
                                                )
                                                Text(
                                                    text = "Fee \$${city.expansionFeeMillions}M • ${city.viabilityGrade.shortBadge}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    if (isChecked) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = nicknameMap[city.id].orEmpty(),
                                                onValueChange = { nicknameMap[city.id] = it },
                                                label = { Text("Nickname") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("input_multi_nickname_${city.id}")
                                            )
                                            IconButton(
                                                onClick = {
                                                    nicknameMap[city.id] = viewModel.generateRandomFranchiseNickname(
                                                        targetCityId = city.id,
                                                        excludeNickname = nicknameMap[city.id]
                                                    )
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("btn_random_multi_nick_${city.id}")
                                            ) {
                                                Icon(Icons.Default.Casino, contentDescription = "Randomize Nickname", tint = Color(brandHex))
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = FranchiseIdentityEngine.colorNameFor(brandHex),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(min = 84.dp, max = 112.dp)
                                            )
                                            LazyRow(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("list_multi_colors_${city.id}"),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                itemsIndexed(colorPalette, key = { _, c -> c.id }) { idx, colorOpt ->
                                                    val isColorSel = brandHex == colorOpt.hex
                                                    Box(
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                            .clickable { colorMap[city.id] = colorOpt.hex }
                                                            .semantics { contentDescription = colorOpt.name }
                                                            .testTag("multi_setup_color_${city.id}_$idx"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(22.dp)
                                                                .clip(CircleShape)
                                                                .background(Color(colorOpt.hex))
                                                                .border(
                                                                    width = if (isColorSel) 2.dp else 1.dp,
                                                                    color = if (isColorSel) GoldPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                                                    shape = CircleShape
                                                                )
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        enabled = isValidCount,
                        onClick = {
                            val orderedCities = openCities.filter { it.id in selectedCityIds }
                            val entries = orderedCities.map { city ->
                                val colorHex = colorMap[city.id] ?: (colorPalette.firstOrNull()?.hex ?: 0xFF0EA5E9L)
                                MultiTeamExpansionEntryRequest(
                                    targetCityId = city.id,
                                    nickname = nicknameMap[city.id]?.trim()?.ifBlank { "${city.name} Expansion" }
                                        ?: "${city.name} Expansion",
                                    brandColorHex = colorHex,
                                    ownershipType = ownershipMap[city.id] ?: OwnershipType.TECH_BILLIONAIRE
                                )
                            }
                            if (viewModel.startMultiTeamExpansionDraft(entries)) {
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_launch_multi_team_expansion_draft")
                    ) {
                        Text("Start ${selectedCityIds.size}-Team Draft", color = Color.Black, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
