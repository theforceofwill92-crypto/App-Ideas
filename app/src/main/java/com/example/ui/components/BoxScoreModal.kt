package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BoxScorePlayerStat
import com.example.model.GamblingBoxScoreAnomaly
import com.example.model.GameBoxScore
import com.example.model.GameMatch
import com.example.model.PeriodLineScore
import com.example.model.SportType
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

private data class BoxStatColumnDef(
    val header: String,
    val width: Dp,
    val valueFor: (BoxScorePlayerStat) -> String,
    val totalFor: (List<BoxScorePlayerStat>, Int) -> String
)

@Composable
fun BoxScoreModal(
    match: GameMatch,
    boxScore: GameBoxScore,
    anomaly: GamblingBoxScoreAnomaly? = null,
    onPlayerClick: (playerId: String, playerName: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    var selectedAway by remember(match.id) { mutableStateOf(false) }
    val activePlayers = if (selectedAway) boxScore.awayPlayers else boxScore.homePlayers
    val activeTeamScore = if (selectedAway) boxScore.awayScore else boxScore.homeScore
    val activeTeamName = if (selectedAway) boxScore.awayTeamName else boxScore.homeTeamName

    val formattedAttendance = remember(boxScore.attendance) {
        NumberFormat.getNumberInstance(Locale.US).format(boxScore.attendance)
    }
    val columns = remember(boxScore.sportType) { columnsForSport(boxScore.sportType) }
    val statsScrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .heightIn(max = 760.dp)
                .border(1.5.dp, GoldPrimary.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                .testTag("box_score_modal"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (boxScore.isPlayoffs && boxScore.roundName.isNotBlank()) {
                                "${boxScore.seasonYear} • ${boxScore.roundName.uppercase()} • BOX SCORE"
                            } else {
                                "${boxScore.seasonYear} SEASON • WEEK ${boxScore.week} • BOX SCORE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = GoldPrimary,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "${boxScore.awayTeamName} @ ${boxScore.homeTeamName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_box_score")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Box Score"
                        )
                    }
                }

                // Final Scoreboard + Attendance
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AWAY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                Text(
                                    text = boxScore.awayTeamName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${boxScore.awayScore}  -  ${boxScore.homeScore}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("HOME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                Text(
                                    text = boxScore.homeTeamName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.testTag("text_box_score_attendance")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stadium,
                                    contentDescription = "Attendance",
                                    tint = CyanAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$formattedAttendance Attendance • ${boxScore.venueLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanAccent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        val weatherText = match.weatherCondition.orEmpty()
                        val confRuleText = match.conferenceRuleNote.orEmpty()
                        if (weatherText.isNotBlank() || confRuleText.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (weatherText.isNotBlank()) {
                                    Surface(
                                        color = CyanAccent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "Weather: $weatherText",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = CyanAccent,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (confRuleText.isNotBlank()) {
                                    Surface(
                                        color = GoldPrimary.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = confRuleText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = GoldPrimary,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (boxScore.offensiveModifierNote.isNotBlank()) {
                            Text(
                                text = "Modifiers: ${boxScore.offensiveModifierNote}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (boxScore.brawlIncidentNote.isNotBlank()) {
                            Surface(
                                color = CrimsonAlert.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("banner_box_score_brawl")
                            ) {
                                Text(
                                    text = boxScore.brawlIncidentNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = CrimsonAlert,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                if (anomaly != null) {
                    Surface(
                        color = CrimsonAlert.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.4.dp, CrimsonAlert.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_box_score_anomaly")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Integrity Box-Score Anomaly",
                                    tint = CrimsonAlert,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "FORENSIC ANOMALY: ${anomaly.anomalyTypeLabel.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = CrimsonAlert
                                )
                            }
                            Text(
                                text = "${anomaly.suspectPlayerName} (${anomaly.suspectTeamName}) • ${anomaly.periodWindowLabel} • ${anomaly.marketSignalLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = anomaly.flaggedMetricSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarning
                            )
                        }
                    }
                }

                // Game MVP Badge (Clickable to view Player Career)
                Surface(
                    color = GoldPrimary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayerClick(boxScore.gameMvpPlayerId, boxScore.gameMvpPlayerName) }
                        .semantics(mergeDescendants = true) {}
                        .testTag("badge_game_mvp")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(GoldPrimary.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "Game MVP",
                                tint = GoldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GAME MVP • ${boxScore.gameMvpTeamName.uppercase()} (Tap for Career)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary
                            )
                            Text(
                                text = "${boxScore.gameMvpPlayerName} — ${boxScore.gameMvpStatSummary}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = CyanAccent
                            )
                        }
                    }
                }

                // Period-by-Period Line Score
                PeriodLineScoreTable(
                    awayTeamLabel = boxScore.awayTeamName.substringAfterLast(' '),
                    homeTeamLabel = boxScore.homeTeamName.substringAfterLast(' '),
                    awayTotal = boxScore.awayScore,
                    homeTotal = boxScore.homeScore,
                    periods = boxScore.periods
                )

                // Away / Home Team Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedAway,
                        onClick = { selectedAway = true },
                        label = {
                            Text(
                                text = "Away: ${boxScore.awayTeamName.substringAfterLast(' ')} (${boxScore.awayScore})",
                                fontWeight = if (selectedAway) FontWeight.Black else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_box_score_away")
                    )
                    FilterChip(
                        selected = !selectedAway,
                        onClick = { selectedAway = false },
                        label = {
                            Text(
                                text = "Home: ${boxScore.homeTeamName.substringAfterLast(' ')} (${boxScore.homeScore})",
                                fontWeight = if (!selectedAway) FontWeight.Black else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("btn_box_score_home")
                    )
                }

                // Sticky Player Name Column + Horizontally Scrollable Stat Table
                Text(
                    text = "$activeTeamName • Top ${activePlayers.size} Rotation (Swipe stats ↔)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                StickyPlayerBoxScoreTable(
                    players = activePlayers,
                    columns = columns,
                    teamFinalScore = activeTeamScore,
                    suspectPlayerId = anomaly?.suspectPlayerId,
                    scrollState = statsScrollState,
                    onPlayerClick = onPlayerClick
                )
            }
        }
    }
}

@Composable
private fun PeriodLineScoreTable(
    awayTeamLabel: String,
    homeTeamLabel: String,
    awayTotal: Int,
    homeTotal: Int,
    periods: List<PeriodLineScore>
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("box_score_line_score")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LINE SCORE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = CyanAccent,
                    modifier = Modifier.weight(1.4f)
                )
                periods.forEach { p ->
                    Text(
                        text = p.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (p.isOvertime) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Text(
                    text = "T",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.9f)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            // Away Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = awayTeamLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.4f)
                )
                periods.forEach { p ->
                    Text(
                        text = "${p.awayScore}",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Text(
                    text = "$awayTotal",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Black,
                    color = if (awayTotal > homeTotal) GoldPrimary else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.9f)
                )
            }
            // Home Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = homeTeamLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.4f)
                )
                periods.forEach { p ->
                    Text(
                        text = "${p.homeScore}",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Text(
                    text = "$homeTotal",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Black,
                    color = if (homeTotal > awayTotal) GoldPrimary else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }
    }
}

@Composable
private fun StickyPlayerBoxScoreTable(
    players: List<BoxScorePlayerStat>,
    columns: List<BoxStatColumnDef>,
    teamFinalScore: Int,
    suspectPlayerId: String? = null,
    scrollState: androidx.compose.foundation.ScrollState,
    onPlayerClick: (playerId: String, playerName: String) -> Unit
) {
    val headerHeight = 34.dp
    val rowHeight = 42.dp
    val totalHeight = 34.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        // Sticky Left Player Name Column
        Column(
            modifier = Modifier
                .width(134.dp)
                .background(MaterialTheme.colorScheme.surface)
                .testTag("box_score_sticky_player_col")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerHeight)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "PLAYER",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = CyanAccent
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            players.forEachIndexed { idx, player ->
                val isSuspect = suspectPlayerId != null && player.playerId == suspectPlayerId
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .background(
                            when {
                                isSuspect -> CrimsonAlert.copy(alpha = 0.16f)
                                idx % 2 == 0 -> MaterialTheme.colorScheme.surface
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }
                        )
                        .clickable { onPlayerClick(player.playerId, player.playerName) }
                        .padding(horizontal = 10.dp)
                        .testTag("btn_box_player_${player.playerId}"),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (isSuspect) "⚠ ${player.playerName}" else player.playerName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isSuspect) CrimsonAlert else CyanAccent
                    )
                    Text(
                        text = "${player.position} • ${player.usageRatePct}% USG",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeight)
                    .background(GoldPrimary.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "TEAM TOTAL",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary
                )
            }
        }

        // Subtle vertical divider between sticky column and scrollable stats
        Box(
            modifier = Modifier
                .width(1.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        )

        // Horizontally Scrollable Stat Columns
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState)
                .testTag("box_score_stats_scroll")
        ) {
            Column {
                // Header Row
                Row(
                    modifier = Modifier
                        .height(headerHeight)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    columns.forEach { col ->
                        Box(
                            modifier = Modifier
                                .width(col.width)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = col.header,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = CyanAccent,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Player Stat Rows
                players.forEachIndexed { idx, player ->
                    Row(
                        modifier = Modifier
                            .height(rowHeight)
                            .background(
                                if (idx % 2 == 0) MaterialTheme.colorScheme.surface
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        columns.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .width(col.width)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = col.valueFor(player),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (col.header in listOf("PTS", "G")) FontWeight.Bold else FontWeight.Normal,
                                    color = if (col.header in listOf("PTS", "G")) GoldPrimary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                }

                // Team Totals Row
                Row(
                    modifier = Modifier
                        .height(totalHeight)
                        .background(GoldPrimary.copy(alpha = 0.12f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    columns.forEach { col ->
                        Box(
                            modifier = Modifier
                                .width(col.width)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = col.totalFor(players, teamFinalScore),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun columnsForSport(sportType: SportType): List<BoxStatColumnDef> = when (sportType) {
    SportType.BASKETBALL -> listOf(
        BoxStatColumnDef("MIN", 48.dp, { "${it.minutesOrToi}" }, { _, _ -> "-" }),
        BoxStatColumnDef("PTS", 50.dp, { "${it.points}" }, { list, _ -> "${list.sumOf { p -> p.points }}" }),
        BoxStatColumnDef("REB", 48.dp, { "${it.rebounds}" }, { list, _ -> "${list.sumOf { p -> p.rebounds }}" }),
        BoxStatColumnDef("AST", 48.dp, { "${it.assists}" }, { list, _ -> "${list.sumOf { p -> p.assists }}" }),
        BoxStatColumnDef("STL", 44.dp, { "${it.steals}" }, { list, _ -> "${list.sumOf { p -> p.steals }}" }),
        BoxStatColumnDef("BLK", 44.dp, { "${it.blocks}" }, { list, _ -> "${list.sumOf { p -> p.blocks }}" }),
        BoxStatColumnDef("FG", 58.dp, { "${it.fgMade}-${it.fgAttempted}" }, { list, _ -> "${list.sumOf { p -> p.fgMade }}-${list.sumOf { p -> p.fgAttempted }}" }),
        BoxStatColumnDef("3PT", 56.dp, { "${it.threeMade}-${it.threeAttempted}" }, { list, _ -> "${list.sumOf { p -> p.threeMade }}-${list.sumOf { p -> p.threeAttempted }}" }),
        BoxStatColumnDef("FT", 54.dp, { "${it.ftMade}-${it.ftAttempted}" }, { list, _ -> "${list.sumOf { p -> p.ftMade }}-${list.sumOf { p -> p.ftAttempted }}" }),
        BoxStatColumnDef("TO", 42.dp, { "${it.turnovers}" }, { list, _ -> "${list.sumOf { p -> p.turnovers }}" }),
        BoxStatColumnDef("+/-", 48.dp, { if (it.plusMinus >= 0) "+${it.plusMinus}" else "${it.plusMinus}" }, { _, _ -> "-" })
    )
    SportType.FOOTBALL -> listOf(
        BoxStatColumnDef("MIN", 48.dp, { "${it.minutesOrToi}" }, { _, _ -> "-" }),
        BoxStatColumnDef("PTS", 50.dp, { "${it.points}" }, { list, _ -> "${list.sumOf { p -> p.points }}" }),
        BoxStatColumnDef("TD", 44.dp, { "${it.touchdowns}" }, { list, _ -> "${list.sumOf { p -> p.touchdowns }}" }),
        BoxStatColumnDef("PASS", 58.dp, { "${it.passingYards}" }, { list, _ -> "${list.sumOf { p -> p.passingYards }}" }),
        BoxStatColumnDef("RUSH", 58.dp, { "${it.rushingYards}" }, { list, _ -> "${list.sumOf { p -> p.rushingYards }}" }),
        BoxStatColumnDef("REC", 46.dp, { "${it.receptions}" }, { list, _ -> "${list.sumOf { p -> p.receptions }}" }),
        BoxStatColumnDef("RYDS", 58.dp, { "${it.receivingYards}" }, { list, _ -> "${list.sumOf { p -> p.receivingYards }}" }),
        BoxStatColumnDef("TKL", 46.dp, { "${it.tackles}" }, { list, _ -> "${list.sumOf { p -> p.tackles }}" }),
        BoxStatColumnDef("SCK", 46.dp, { "${it.sacks}" }, { list, _ -> "${list.sumOf { p -> p.sacks }}" }),
        BoxStatColumnDef("INT", 44.dp, { "${it.interceptions}" }, { list, _ -> "${list.sumOf { p -> p.interceptions }}" })
    )
    SportType.SOCCER -> listOf(
        BoxStatColumnDef("MIN", 48.dp, { "${it.minutesOrToi}" }, { _, _ -> "-" }),
        BoxStatColumnDef("G", 44.dp, { "${it.goals}" }, { list, _ -> "${list.sumOf { p -> p.goals }}" }),
        BoxStatColumnDef("A", 44.dp, { "${it.assists}" }, { list, _ -> "${list.sumOf { p -> p.assists }}" }),
        BoxStatColumnDef("SH", 46.dp, { "${it.shots}" }, { list, _ -> "${list.sumOf { p -> p.shots }}" }),
        BoxStatColumnDef("SOT", 48.dp, { "${it.shotsOnTarget}" }, { list, _ -> "${list.sumOf { p -> p.shotsOnTarget }}" }),
        BoxStatColumnDef("KP", 44.dp, { "${it.keyPasses}" }, { list, _ -> "${list.sumOf { p -> p.keyPasses }}" }),
        BoxStatColumnDef("TKL", 48.dp, { "${it.tackles}" }, { list, _ -> "${list.sumOf { p -> p.tackles }}" }),
        BoxStatColumnDef("SV", 44.dp, { "${it.saves}" }, { list, _ -> "${list.sumOf { p -> p.saves }}" })
    )
    SportType.BASEBALL -> listOf(
        BoxStatColumnDef("AB", 44.dp, { "${it.atBats}" }, { list, _ -> "${list.sumOf { p -> p.atBats }}" }),
        BoxStatColumnDef("R", 42.dp, { "${it.points}" }, { list, _ -> "${list.sumOf { p -> p.points }}" }),
        BoxStatColumnDef("H", 42.dp, { "${it.hitsBaseball}" }, { list, _ -> "${list.sumOf { p -> p.hitsBaseball }}" }),
        BoxStatColumnDef("HR", 44.dp, { "${it.homeRuns}" }, { list, _ -> "${list.sumOf { p -> p.homeRuns }}" }),
        BoxStatColumnDef("RBI", 46.dp, { "${it.rbi}" }, { list, _ -> "${list.sumOf { p -> p.rbi }}" }),
        BoxStatColumnDef("BB", 44.dp, { "${it.walks}" }, { list, _ -> "${list.sumOf { p -> p.walks }}" }),
        BoxStatColumnDef("SO", 44.dp, { "${it.strikeoutsBatting}" }, { list, _ -> "${list.sumOf { p -> p.strikeoutsBatting }}" }),
        BoxStatColumnDef("AVG", 56.dp, {
            if (it.atBats > 0) String.format(Locale.US, ".%03d", ((it.hitsBaseball.toDouble() / it.atBats) * 1000).toInt().coerceIn(0, 999))
            else "-"
        }, { list, _ ->
            val ab = list.sumOf { p -> p.atBats }
            val h = list.sumOf { p -> p.hitsBaseball }
            if (ab > 0) String.format(Locale.US, ".%03d", ((h.toDouble() / ab) * 1000).toInt().coerceIn(0, 999)) else ".000"
        }),
        BoxStatColumnDef("IP", 48.dp, {
            if (it.inningsPitchedTenths > 0) "${it.inningsPitchedTenths / 10}.${it.inningsPitchedTenths % 10}" else "-"
        }, { list, _ ->
            val outs = list.sumOf { p -> (p.inningsPitchedTenths / 10) * 3 + (p.inningsPitchedTenths % 10) }
            "${outs / 3}.${outs % 3}"
        }),
        BoxStatColumnDef("K", 44.dp, { "${it.strikeoutsPitching}" }, { list, _ -> "${list.sumOf { p -> p.strikeoutsPitching }}" })
    )
    SportType.HOCKEY -> listOf(
        BoxStatColumnDef("TOI", 48.dp, { "${it.minutesOrToi}" }, { _, _ -> "-" }),
        BoxStatColumnDef("G", 44.dp, { "${it.goals}" }, { list, _ -> "${list.sumOf { p -> p.goals }}" }),
        BoxStatColumnDef("A", 44.dp, { "${it.assists}" }, { list, _ -> "${list.sumOf { p -> p.assists }}" }),
        BoxStatColumnDef("PTS", 48.dp, { "${it.points}" }, { list, _ -> "${list.sumOf { p -> p.points }}" }),
        BoxStatColumnDef("SOG", 50.dp, { "${it.shotsOnTarget}" }, { list, _ -> "${list.sumOf { p -> p.shotsOnTarget }}" }),
        BoxStatColumnDef("HIT", 48.dp, { "${it.hits}" }, { list, _ -> "${list.sumOf { p -> p.hits }}" }),
        BoxStatColumnDef("BLK", 48.dp, { "${it.blocks}" }, { list, _ -> "${list.sumOf { p -> p.blocks }}" }),
        BoxStatColumnDef("SV", 46.dp, { "${it.saves}" }, { list, _ -> "${list.sumOf { p -> p.saves }}" }),
        BoxStatColumnDef("PIM", 48.dp, { "${it.penaltyMinutes}" }, { list, _ -> "${list.sumOf { p -> p.penaltyMinutes }}" }),
        BoxStatColumnDef("+/-", 48.dp, { if (it.plusMinus >= 0) "+${it.plusMinus}" else "${it.plusMinus}" }, { _, _ -> "-" })
    )
}
