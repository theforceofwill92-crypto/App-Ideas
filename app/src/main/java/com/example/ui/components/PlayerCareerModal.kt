package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.*
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerCareerModal(
    profile: PlayerCareerProfile,
    sportType: SportType,
    countRivalLeagueSeasons: Boolean,
    onDismiss: () -> Unit
) {
    val statLabels = remember(sportType) { RecordBookEngine.getStatLabels(sportType) }
    val totals = remember(profile, countRivalLeagueSeasons) {
        profile.careerTotals(countRivalLeagueSeasons)
    }
    val orderedLogs = remember(profile.seasonLogs) {
        profile.seasonLogs.sortedWith(compareBy<PlayerSeasonLogEntry> { it.year }.thenBy { it.isRivalLeague })
    }
    val orderedMilestones = remember(profile.milestones) {
        profile.milestones.sortedWith(compareBy<PlayerCareerMilestone> { it.year }.thenBy { it.week ?: 0 })
    }

    val statusText = when {
        profile.isHallOfFamer -> "HALL OF FAME '${(profile.hallOfFameInductionYear ?: 2026) % 100}"
        profile.isRetired -> "RETIRED (${profile.retiredYear ?: ""})"
        profile.inRivalLeague -> "RIVAL LEAGUE"
        else -> "ACTIVE"
    }
    val statusColor = when {
        profile.isHallOfFamer -> GoldPrimary
        profile.isRetired -> Color(0xFF94A3B8)
        profile.inRivalLeague -> Color(0xFFEC4899)
        else -> EmeraldAccent
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .heightIn(max = 760.dp)
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .border(1.5.dp, GoldPrimary.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                .testTag("player_career_modal"),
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
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(GoldPrimary.copy(alpha = 0.2f))
                                .border(1.5.dp, GoldPrimary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = profile.position,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            FlowRow(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = statusColor.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    color = RoyalBlueAccent.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = profile.draftPedigreeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanAccent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (profile.isGenerational) {
                                    Surface(
                                        color = GoldPrimary.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, GoldPrimary),
                                        modifier = Modifier.testTag("badge_generational_icon")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = GoldPrimary,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "Generational Icon",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = GoldPrimary
                                            )
                                        }
                                    }
                                }
                                if (profile.seasonLogs.any { it.isTaintedSeason }) {
                                    Surface(
                                        color = CrimsonAlert.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, CrimsonAlert),
                                        modifier = Modifier.testTag("badge_player_tainted_record")
                                    ) {
                                        Text(
                                            text = "TAINTED • RECORD VOIDED",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = CrimsonAlert,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = profile.playerName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val hypeNote = if (profile.isGenerational || profile.mediaHype >= 80) {
                                " • Hype ${profile.mediaHype}"
                            } else ""
                            Text(
                                text = "${profile.currentTeamName} • Age ${profile.age} • ${profile.currentOverall} OVR (Peak ${profile.peakOverall}) • ${profile.archetype}$hypeNote",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_player_career_modal")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Career Dossier"
                        )
                    }
                }

                // Career Totals Summary Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_career_totals_card")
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "CAREER TOTALS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            Text(
                                text = "${totals.seasonsPlayed} YRS • ${totals.gamesPlayed} GP",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CyanAccent
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CareerMetricTile(
                                label = "Total ${statLabels.primaryShort}",
                                value = "${totals.totalPoints}",
                                sub = "${totals.ppg}/G",
                                modifier = Modifier.weight(1f)
                            )
                            CareerMetricTile(
                                label = "Total ${statLabels.secondaryShort}",
                                value = "${totals.totalRebounds}",
                                sub = "${totals.rpg}/G",
                                modifier = Modifier.weight(1f)
                            )
                            CareerMetricTile(
                                label = "Total ${statLabels.tertiaryShort}",
                                value = "${totals.totalAssists}",
                                sub = "${totals.apg}/G",
                                modifier = Modifier.weight(1f)
                            )
                            CareerMetricTile(
                                label = "Rings / MVP",
                                value = "${totals.championships} / ${totals.mvpCount}",
                                sub = "${totals.awardsCount} Hon",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (totals.rivalSeasonsIncluded > 0 || totals.rivalSeasonsExcluded > 0) {
                            Surface(
                                color = if (countRivalLeagueSeasons) EmeraldAccent.copy(alpha = 0.14f) else AmberAccent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (countRivalLeagueSeasons) {
                                        "Commissioner Ruling: ${totals.rivalSeasonsIncluded} Rival League season(s) INCLUDED in career totals & HoF ballot."
                                    } else {
                                        "Commissioner Ruling: ${totals.rivalSeasonsExcluded} Rival League season(s) EXCLUDED from official career totals & HoF ballot."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (countRivalLeagueSeasons) EmeraldAccent else AmberAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Year-by-Year Stats Table
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.HistoryEdu,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "YEAR-BY-YEAR CAREER LOGS (Swipe ↔)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = CyanAccent,
                        letterSpacing = 0.8.sp
                    )
                }

                if (orderedLogs.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_career_season_logs_table")
                    ) {
                        Text(
                            text = "No completed regular-season logs recorded yet. Complete a season to log official year-by-year numbers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    YearByYearStatsTable(
                        logs = orderedLogs,
                        totals = totals,
                        labels = statLabels,
                        countRivalLeagueSeasons = countRivalLeagueSeasons
                    )
                }

                // Milestone Timeline
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Timeline,
                        contentDescription = null,
                        tint = GoldPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CAREER MILESTONE TIMELINE (${orderedMilestones.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary,
                        letterSpacing = 0.8.sp
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_career_milestones_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (orderedMilestones.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Drafted ${profile.draftPedigreeLabel}. Major awards, rings, suspensions, record games, and defections appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        orderedMilestones.forEach { ms ->
                            MilestoneTimelineRow(ms = ms)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CareerMetricTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = GoldPrimary,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = EmeraldAccent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun YearByYearStatsTable(
    logs: List<PlayerSeasonLogEntry>,
    totals: PlayerCareerTotalsSummary,
    labels: SportStatLabels,
    countRivalLeagueSeasons: Boolean
) {
    val scrollState = rememberScrollState()
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("player_career_season_logs_table")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
        ) {
            Column(
                modifier = Modifier
                    .width(742.dp)
                    .padding(bottom = 2.dp)
            ) {
            // Header
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableCell("YEAR", 52.dp, FontWeight.Black, CyanAccent, TextAlign.Start)
                TableCell("TEAM", 128.dp, FontWeight.Black, CyanAccent, TextAlign.Start)
                TableCell("LEAGUE", 104.dp, FontWeight.Black, CyanAccent, TextAlign.Start)
                TableCell("GP", 40.dp, FontWeight.Black, CyanAccent)
                TableCell(labels.primaryShort, 52.dp, FontWeight.Black, CyanAccent)
                TableCell("${labels.primaryShort}/G", 54.dp, FontWeight.Black, CyanAccent)
                TableCell(labels.secondaryShort, 52.dp, FontWeight.Black, CyanAccent)
                TableCell(labels.tertiaryShort, 52.dp, FontWeight.Black, CyanAccent)
                TableCell("BEST", 48.dp, FontWeight.Black, CyanAccent)
                TableCell("AWARDS", 140.dp, FontWeight.Black, CyanAccent, TextAlign.Start)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            logs.forEachIndexed { idx, log ->
                val excludedByRuling = log.isRivalLeague && !countRivalLeagueSeasons
                val rowAlpha = if (excludedByRuling) 0.52f else 1f
                Row(
                    modifier = Modifier
                        .background(
                            when {
                                log.isTaintedSeason -> CrimsonAlert.copy(alpha = 0.12f)
                                log.isRivalLeague -> Color(0xFFEC4899).copy(alpha = 0.08f)
                                idx % 2 == 0 -> MaterialTheme.colorScheme.surface
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TableCell(
                        text = when {
                            log.isTaintedSeason -> "${log.year}†"
                            log.isRivalLeague -> "${log.year}*"
                            else -> "${log.year}"
                        },
                        width = 52.dp,
                        weight = FontWeight.Bold,
                        color = when {
                            log.isTaintedSeason -> CrimsonAlert
                            log.isRivalLeague -> Color(0xFFEC4899)
                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha)
                        },
                        align = TextAlign.Start
                    )
                    TableCell(
                        text = log.teamName,
                        width = 128.dp,
                        weight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha),
                        align = TextAlign.Start
                    )
                    TableCell(
                        text = if (log.isRivalLeague) "${log.leagueName} (Rival)" else log.leagueName,
                        width = 104.dp,
                        weight = FontWeight.Normal,
                        color = (if (log.isRivalLeague) Color(0xFFEC4899) else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = rowAlpha),
                        align = TextAlign.Start
                    )
                    TableCell("${log.gamesPlayed}", 40.dp, FontWeight.Normal, MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha))
                    TableCell("${log.stats.points}", 52.dp, FontWeight.Bold, GoldPrimary.copy(alpha = rowAlpha))
                    TableCell("${log.stats.ppg(log.gamesPlayed)}", 54.dp, FontWeight.Normal, EmeraldAccent.copy(alpha = rowAlpha))
                    TableCell("${log.stats.rebounds}", 52.dp, FontWeight.Normal, MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha))
                    TableCell("${log.stats.assists}", 52.dp, FontWeight.Normal, MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha))
                    TableCell("${log.stats.bestGamePoints}", 48.dp, FontWeight.Normal, CyanAccent.copy(alpha = rowAlpha))
                    val awardsText = buildList {
                        if (log.isTaintedSeason) add(log.taintReason ?: "TAINTED • RECORD VOIDED")
                        addAll(log.awards)
                    }.joinToString(", ").ifBlank { "-" }
                    TableCell(
                        text = awardsText,
                        width = 140.dp,
                        weight = if (log.isTaintedSeason || log.awards.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            log.isTaintedSeason -> CrimsonAlert
                            log.awards.isNotEmpty() -> GoldPrimary.copy(alpha = rowAlpha)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        align = TextAlign.Start
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            }

            // Career Totals Footer
            Row(
                modifier = Modifier
                    .background(GoldPrimary.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableCell("TOTAL", 52.dp, FontWeight.Black, GoldPrimary, TextAlign.Start)
                TableCell("${totals.seasonsPlayed} Eligible Seasons", 128.dp, FontWeight.Black, GoldPrimary, TextAlign.Start)
                TableCell(
                    text = if (countRivalLeagueSeasons) "Incl. Rival" else "Parent Only",
                    width = 104.dp,
                    weight = FontWeight.Bold,
                    color = GoldPrimary,
                    align = TextAlign.Start
                )
                TableCell("${totals.gamesPlayed}", 40.dp, FontWeight.Black, GoldPrimary)
                TableCell("${totals.totalPoints}", 52.dp, FontWeight.Black, GoldPrimary)
                TableCell("${totals.ppg}", 54.dp, FontWeight.Black, EmeraldAccent)
                TableCell("${totals.totalRebounds}", 52.dp, FontWeight.Black, GoldPrimary)
                TableCell("${totals.totalAssists}", 52.dp, FontWeight.Black, GoldPrimary)
                TableCell("-", 48.dp, FontWeight.Black, GoldPrimary)
                TableCell("${totals.championships}x Champ • ${totals.awardsCount} Hon", 140.dp, FontWeight.Black, GoldPrimary, TextAlign.Start)
            }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    weight: FontWeight,
    color: Color,
    align: TextAlign = TextAlign.Center
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = weight,
        color = color,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(end = 6.dp)
    )
}

@Composable
private fun MilestoneTimelineRow(ms: PlayerCareerMilestone) {
    val accent = Color(ms.type.accentHex)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MilitaryTech,
                    contentDescription = ms.type.badge,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = ms.type.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = if (ms.week != null) "${ms.year} • Week ${ms.week}" else "${ms.year}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = ms.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = ms.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (ms.teamName.isNotBlank()) {
                    Text(
                        text = "${ms.teamName} • ${ms.leagueName}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = CyanAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
