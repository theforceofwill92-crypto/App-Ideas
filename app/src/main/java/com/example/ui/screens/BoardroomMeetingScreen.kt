package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardroomMeetingScreen(
    uiState: LeagueUiState,
    viewModel: LeagueViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler {
        viewModel.openBoardroomMeetingScreen(false)
    }

    val boardState = uiState.boardroomState
    val pending = boardState.pendingMeeting
    val secState = uiState.jobSecurityLegacyState
    val regWeeks = uiState.ruleBook.regularSeasonWeeks
    val triggers = remember(regWeeks) { QuarterlyBoardroomEngine.quarterTriggerWeeks(regWeeks) }
    val currentQuarter = remember(uiState.currentWeek, uiState.seasonPhase, regWeeks) {
        QuarterlyBoardroomEngine.currentQuarterForState(uiState.currentWeek, uiState.seasonPhase, regWeeks)
    }
    val avgFanSentiment = remember(uiState.franchises) {
        if (uiState.franchises.isEmpty()) 75
        else uiState.franchises.map { (it.fanMorale * 0.55) + (it.fanLoyalty * 0.45) }.average().roundToInt().coerceIn(0, 100)
    }

    var selectedTab by remember(pending?.id) { mutableIntStateOf(0) } // 0: Boardroom Vote, 1: Ultimatums, 2: Minutes

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("boardroom_meeting_screen"),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "OWNER BOARDROOM",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black
                            )
                            Surface(
                                color = if (boardState.boardProbationActive) CrimsonAlert else GoldPrimary,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (boardState.boardProbationActive) "PROBATION" else "${currentQuarter.code} • ${secState.contractYearsRemaining}Y TERM",
                                    color = if (boardState.boardProbationActive) Color.White else Color.Black,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${uiState.franchises.size} Franchise Governors • Owner Approval ${uiState.ownerApprovalRating}% • Security ${secState.jobSecurityScore}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldPrimary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { viewModel.openBoardroomMeetingScreen(false) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_back_boardroom")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Commissioner Desk"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = GoldPrimary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        val marker = if (pending != null) " • LIVE" else ""
                        Text("Roll Call$marker", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    modifier = Modifier.testTag("tab_boardroom_vote")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "Ultimatums (${boardState.activeUltimatums.size})",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("tab_boardroom_ultimatums")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Text(
                            text = "Minutes (${boardState.meetingHistory.size})",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("tab_boardroom_history")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("boardroom_lazy_column"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item(key = "quarter_cadence_strip") {
                            BoardroomQuarterCadenceCard(
                                currentQuarter = currentQuarter,
                                triggers = triggers,
                                currentWeek = uiState.currentWeek,
                                seasonPhase = uiState.seasonPhase,
                                contractYearsRemaining = secState.contractYearsRemaining,
                                boardProbationActive = boardState.boardProbationActive
                            )
                        }

                        if (pending != null) {
                            item(key = "pending_meeting_header") {
                                BoardroomPendingVoteHeaderCard(
                                    session = pending,
                                    onSelectPitch = { pitch -> viewModel.selectBoardroomPitch(pitch) },
                                    onCallVote = { viewModel.callBoardroomRenewalVote() }
                                )
                            }

                            if (pending.proposedUltimatums.isNotEmpty()) {
                                item(key = "proposed_ultimatums_header") {
                                    Text(
                                        text = "QUARTERLY BOARD ULTIMATUM GOALS (${pending.proposedUltimatums.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = AmberWarning,
                                        letterSpacing = 0.8.sp
                                    )
                                }
                                items(pending.proposedUltimatums, key = { it.id }) { goal ->
                                    val liveVal = QuarterlyBoardroomEngine.computeLiveMetricValue(
                                        metric = goal.metric,
                                        cashReservesMillions = uiState.cashReservesMillions,
                                        leagueValuationMillions = uiState.leagueValuationMillions,
                                        ownerApprovalRating = uiState.ownerApprovalRating,
                                        unionStrikeRisk = uiState.unionAgreement.strikeRisk,
                                        competitiveParityScore = uiState.competitiveParityScore,
                                        leagueIntegrityScore = uiState.leagueIntegrityScore,
                                        fanSentimentAvg = avgFanSentiment
                                    )
                                    BoardroomUltimatumCard(
                                        goal = goal,
                                        currentValue = liveVal,
                                        canSoften = !pending.isResolved && !goal.isSoftened,
                                        onSoften = { viewModel.softenPendingBoardroomUltimatum(goal.id) }
                                    )
                                }
                            }

                            item(key = "owner_ballots_header") {
                                Text(
                                    text = "FRANCHISE OWNER ROLL CALL (${pending.ballots.size} GOVERNORS)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    letterSpacing = 0.8.sp
                                )
                            }

                            items(pending.ballots, key = { it.franchiseId }) { ballot ->
                                BoardroomOwnerBallotCard(ballot = ballot)
                            }
                        } else {
                            item(key = "no_pending_meeting_card") {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("card_boardroom_idle"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                                    .background(GoldPrimary.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AccountBalance,
                                                    contentDescription = null,
                                                    tint = GoldPrimary
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "NEXT SESSION: ${currentQuarter.label.uppercase()}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = GoldPrimary
                                                )
                                                Text(
                                                    text = "Board Chamber Between Sessions",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                        }
                                        Text(
                                            text = boardState.lastBoardroomHeadline,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Convene an immediate ${currentQuarter.code} Boardroom Meeting to hold a franchise-owner contract renewal vote and receive new quarterly ultimatum targets.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Button(
                                            onClick = { viewModel.conveneQuarterlyBoardroomNow(currentQuarter) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = GoldPrimary,
                                                contentColor = Color.Black
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("btn_convene_boardroom_now")
                                        ) {
                                            Icon(Icons.Default.Groups, contentDescription = null, tint = Color.Black)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Convene ${currentQuarter.code} Boardroom & Renewal Vote",
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (boardState.activeUltimatums.isEmpty() && boardState.completedUltimatums.isEmpty()) {
                            item(key = "empty_ultimatums") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Flag, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(36.dp))
                                        Text("No Active Boardroom Ultimatums", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Convene a quarterly Boardroom Meeting or simulate to Q1/Q2/Q3/Q4 to receive owner ultimatum benchmarks.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            if (boardState.activeUltimatums.isNotEmpty()) {
                                item(key = "active_ult_header") {
                                    Text(
                                        text = "ACTIVE OWNER ULTIMATUMS (${boardState.activeUltimatums.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = AmberWarning,
                                        letterSpacing = 0.8.sp
                                    )
                                }
                                items(boardState.activeUltimatums, key = { "active_${it.id}" }) { goal ->
                                    val liveVal = QuarterlyBoardroomEngine.computeLiveMetricValue(
                                        metric = goal.metric,
                                        cashReservesMillions = uiState.cashReservesMillions,
                                        leagueValuationMillions = uiState.leagueValuationMillions,
                                        ownerApprovalRating = uiState.ownerApprovalRating,
                                        unionStrikeRisk = uiState.unionAgreement.strikeRisk,
                                        competitiveParityScore = uiState.competitiveParityScore,
                                        leagueIntegrityScore = uiState.leagueIntegrityScore,
                                        fanSentimentAvg = avgFanSentiment
                                    )
                                    BoardroomUltimatumCard(
                                        goal = goal,
                                        currentValue = liveVal,
                                        canSoften = false,
                                        onSoften = {}
                                    )
                                }
                            }

                            if (boardState.completedUltimatums.isNotEmpty()) {
                                item(key = "resolved_ult_header") {
                                    Text(
                                        text = "PAST ULTIMATUM LEDGER (${boardState.completedUltimatums.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = TextSecondary,
                                        letterSpacing = 0.8.sp
                                    )
                                }
                                items(boardState.completedUltimatums, key = { "done_${it.id}" }) { goal ->
                                    BoardroomUltimatumCard(
                                        goal = goal,
                                        currentValue = goal.resolvedValue ?: goal.targetValue,
                                        canSoften = false,
                                        onSoften = {}
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        if (boardState.meetingHistory.isEmpty()) {
                            item(key = "empty_boardroom_history") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.HistoryEdu, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(36.dp))
                                        Text("No Boardroom Votes Logged Yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Completed quarterly owner renewal votes and ultimatum mandates appear here.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(boardState.meetingHistory, key = { it.id }) { session ->
                                val verdict = session.verdict ?: BoardroomContractVerdict.RENEWED_ONE_YEAR
                                val verdictColor = Color(verdict.colorHex)
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("card_boardroom_history_${session.id}"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(14.dp)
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
                                            Text(
                                                text = "SEASON ${session.seasonYear} • ${session.quarter.code} (W${session.weekConvened})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Black,
                                                color = GoldPrimary
                                            )
                                            Surface(color = verdictColor.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    text = "${verdict.badge} (${session.yesVotes}-${session.noVotes})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = verdictColor,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = verdict.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text(
                                            text = session.executiveSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun BoardroomQuarterCadenceCard(
    currentQuarter: BoardroomQuarter,
    triggers: Map<BoardroomQuarter, Int>,
    currentWeek: Int,
    seasonPhase: SeasonPhase,
    contractYearsRemaining: Int,
    boardProbationActive: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_boardroom_cadence"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            GoldPrimary.copy(alpha = 0.10f),
                            RoyalBlueAccent.copy(alpha = 0.08f)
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
                Text(
                    text = "QUARTERLY GOVERNORS CALENDAR",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary,
                    letterSpacing = 0.7.sp
                )
                Text(
                    text = if (boardProbationActive) "STATUS: BOARD PROBATION" else "TERM: $contractYearsRemaining YR(S) LEFT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (boardProbationActive) CrimsonAlert else EmeraldAccent
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BoardroomQuarter.entries.forEach { q ->
                    val isCurrent = q == currentQuarter
                    val weekLabel = when (q) {
                        BoardroomQuarter.Q4 -> "End"
                        else -> "W${triggers[q] ?: q.number * 4}"
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = if (isCurrent) GoldPrimary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) GoldPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = q.code,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = if (isCurrent) GoldPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = weekLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Text(
                text = "Current: ${seasonPhase.title} Week $currentWeek • Supermajority (>=67%) awards +2 Yr extension; Majority (>50%) renews 1 Yr.",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BoardroomPendingVoteHeaderCard(
    session: QuarterlyBoardroomSession,
    onSelectPitch: (BoardroomPitchStrategy) -> Unit,
    onCallVote: () -> Unit
) {
    val total = session.totalVotes.coerceAtLeast(1)
    val yesRatio = session.yesVotes.toFloat() / total.toFloat()
    val noRatio = session.noVotes.toFloat() / total.toFloat()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_boardroom_pending_session"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.5.dp, GoldPrimary),
        shape = RoundedCornerShape(16.dp)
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
                        text = "${session.quarter.label.uppercase()} • WEEK ${session.weekConvened}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = if (session.isContractRenewalVoteRequired) {
                            "Commissioner Contract Renewal Vote"
                        } else {
                            "Quarterly Confidence & Mandate Vote"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black
                    )
                }
                Surface(
                    color = if (yesRatio >= 0.67f) EmeraldAccent.copy(alpha = 0.18f)
                    else if (yesRatio > 0.5f) CyanAccent.copy(alpha = 0.18f)
                    else CrimsonAlert.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${session.supportPct}% YEA",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Black,
                        color = if (yesRatio >= 0.67f) EmeraldAccent else if (yesRatio > 0.5f) CyanAccent else CrimsonAlert,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Projected Roll-Call Vote Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                if (yesRatio > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(yesRatio)
                            .fillMaxHeight()
                            .background(EmeraldAccent)
                    )
                }
                val abstainRatio = (1f - yesRatio - noRatio).coerceAtLeast(0f)
                if (abstainRatio > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(abstainRatio)
                            .fillMaxHeight()
                            .background(CyanAccent.copy(alpha = 0.6f))
                    )
                }
                if (noRatio > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(noRatio)
                            .fillMaxHeight()
                            .background(CrimsonAlert)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Yea: ${session.yesVotes}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = EmeraldAccent)
                Text("Abstain: ${session.abstainVotes}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CyanAccent)
                Text("Nay: ${session.noVotes}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CrimsonAlert)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            Text(
                text = "SELECT OPENING ADDRESS TO SWAY GOVERNORS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = CyanAccent
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BoardroomPitchStrategy.entries.forEach { pitch ->
                    val selected = session.selectedPitch == pitch
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onSelectPitch(pitch) }
                            .testTag("btn_boardroom_pitch_${pitch.name}"),
                        color = if (selected) CyanAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.2.dp,
                            if (selected) CyanAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pitch.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(pitch.summary, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(color = GoldPrimary.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = pitch.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onCallVote,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("btn_call_boardroom_vote")
            ) {
                Icon(Icons.Default.Gavel, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Call Roll-Call Renewal Vote (${session.yesVotes}-${session.noVotes})",
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun BoardroomUltimatumCard(
    goal: BoardroomUltimatumGoal,
    currentValue: Int,
    canSoften: Boolean,
    onSoften: () -> Unit
) {
    val statusColor = Color(goal.status.colorHex)
    val progress = QuarterlyBoardroomEngine.progressFraction(goal, currentValue)
    val isMetLive = QuarterlyBoardroomEngine.isUltimatumMet(goal, currentValue)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_boardroom_ultimatum_${goal.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.2.dp, (if (isMetLive) EmeraldAccent else statusColor).copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp)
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
                        text = "${goal.issuingOwnerName} (${goal.issuingFranchiseName})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldPrimary
                    )
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black
                    )
                }
                Surface(
                    color = (if (isMetLive) EmeraldAccent else statusColor).copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (goal.status == BoardroomUltimatumStatus.ACTIVE && isMetLive) "TARGET MET" else goal.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isMetLive) EmeraldAccent else statusColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = goal.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (isMetLive) EmeraldAccent else AmberWarning,
                trackColor = MaterialTheme.colorScheme.surface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Current: ${currentValue}${goal.metric.unitSuffix} • Target: ${if (goal.metric.higherIsBetter) ">=" else "<="} ${goal.targetValue}${goal.metric.unitSuffix}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Due ${goal.dueQuarter.code} Y${goal.dueSeasonYear}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Reward: +${goal.rewardOwnerApprovalDelta} Approval, +${goal.rewardLegacyPoints} Legacy • Miss: ${goal.penaltyOwnerApprovalDelta} Approval",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = TextSecondary
            )

            if (canSoften) {
                OutlinedButton(
                    onClick = onSoften,
                    border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_soften_ultimatum_${goal.id}")
                ) {
                    Text(
                        text = "Negotiate Compromise Target (-2 Owner Approval)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CyanAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun BoardroomOwnerBallotCard(ballot: BoardroomOwnerBallot) {
    val voteColor = when (ballot.vote) {
        VoteChoice.APPROVE -> EmeraldAccent
        VoteChoice.OPPOSE -> CrimsonAlert
        VoteChoice.ABSTAIN -> CyanAccent
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_owner_ballot_${ballot.franchiseId}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, voteColor.copy(alpha = 0.42f)),
        shape = RoundedCornerShape(12.dp)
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
                        text = "${ballot.ownerName} • ${ballot.teamFullName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${ballot.archetype.title} • ${ballot.marketTier} • Approval ${ballot.ownerApprovalSnapshot}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Surface(color = voteColor.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "${ballot.vote.label.uppercase()} (${ballot.confidenceScore}%)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = voteColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "\"${ballot.rationale}\"",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
