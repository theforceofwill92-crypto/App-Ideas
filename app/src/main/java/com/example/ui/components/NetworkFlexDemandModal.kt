package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.SwapHoriz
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
import com.example.model.NetworkFlexDemand
import com.example.model.ScheduleCalendarEngine
import com.example.ui.theme.*

@Composable
fun NetworkFlexDemandModal(
    demand: NetworkFlexDemand,
    networkSatisfaction: Int,
    onApproveFlex: () -> Unit,
    onVetoFlex: () -> Unit
) {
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
                .heightIn(max = 680.dp)
                .testTag("network_flex_demand_modal"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.8.dp, GoldPrimary.copy(alpha = 0.78f)),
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
                            contentDescription = "Network Flex Demand",
                            tint = GoldPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "NETWORK FLEX DEMAND",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                letterSpacing = 0.9.sp
                            )
                            Text(
                                text = "Week ${demand.week} of ${demand.regularSeasonWeeks} • Late-Season Flex",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        color = CyanAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("flex_modal_network_satisfaction")
                    ) {
                        Text(
                            text = "Net Sat $networkSatisfaction",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = CyanAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = demand.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Current low-hype Prime Time / Streaming matchup
                FlexMatchupPreviewCard(
                    slotBadge = demand.nationalBroadcastSlot.shortBadge,
                    slotKey = demand.nationalBroadcastSlot.key,
                    slotAccent = Color(demand.nationalBroadcastSlot.accentHex),
                    matchupTitle = demand.nationalMatchupTitle,
                    recordsLine = "${demand.nationalHomeRecord} vs ${demand.nationalAwayRecord}",
                    hypeScore = demand.nationalHypeScore,
                    hypeColor = CrimsonAlert,
                    isPositive = false,
                    statusNote = "Low Hype (< 45)",
                    testTag = "flex_card_national_game"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Swap Broadcast Slots",
                        tint = GoldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Proposed Slot Swap: regional ↔ ${demand.nationalBroadcastSlot.key}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary
                    )
                }

                // High-hype Regional matchup
                FlexMatchupPreviewCard(
                    slotBadge = demand.regionalBroadcastSlot.shortBadge,
                    slotKey = demand.regionalBroadcastSlot.key,
                    slotAccent = EmeraldAccent,
                    matchupTitle = demand.regionalMatchupTitle,
                    recordsLine = "${demand.regionalHomeRecord} vs ${demand.regionalAwayRecord}",
                    hypeScore = demand.regionalHypeScore,
                    hypeColor = EmeraldAccent,
                    isPositive = true,
                    statusNote = "Marquee Hype (> 75)",
                    testTag = "flex_card_regional_game"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                // Choice 1: Approve Flex
                Surface(
                    color = EmeraldAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.3.dp, EmeraldAccent.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Swaps ${demand.nationalBroadcastSlot.key} ↔ regional • +${ScheduleCalendarEngine.FLEX_NETWORK_SATISFACTION_GAIN} Network Satisfaction • +${ScheduleCalendarEngine.FLEX_INJURY_RISK_BONUS_PCT}% Injury Risk (Flexed Teams) • ${ScheduleCalendarEngine.FLEX_APPROVE_UNION_DELTA} Union Happiness • ${ScheduleCalendarEngine.FLEX_APPROVE_FAN_SENTIMENT_DELTA} Fan Sentiment",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Button(
                            onClick = onApproveFlex,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("btn_approve_network_flex")
                        ) {
                            Text(
                                text = "Approve Flex",
                                color = Color.Black,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                // Choice 2: Veto Flex
                Surface(
                    color = CrimsonAlert.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, CrimsonAlert.copy(alpha = 0.50f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Keeps original slots • +${ScheduleCalendarEngine.FLEX_VETO_UNION_DELTA} Union Happiness • -\$${ScheduleCalendarEngine.FLEX_VETO_TV_PAYOUT_PENALTY_MILLIONS}M TV Payout (Poor Ratings)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = onVetoFlex,
                            border = BorderStroke(1.4.dp, CrimsonAlert),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("btn_veto_network_flex")
                        ) {
                            Text(
                                text = "Veto Flex",
                                color = CrimsonAlert,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlexMatchupPreviewCard(
    slotBadge: String,
    slotKey: String,
    slotAccent: Color,
    matchupTitle: String,
    recordsLine: String,
    hypeScore: Int,
    hypeColor: Color,
    isPositive: Boolean,
    statusNote: String,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, slotAccent.copy(alpha = 0.45f))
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
                Surface(
                    color = slotAccent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "$slotBadge ($slotKey)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = slotAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                        contentDescription = statusNote,
                        tint = hypeColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Hype $hypeScore • $statusNote",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = hypeColor
                    )
                }
            }
            Text(
                text = matchupTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Current Records: $recordsLine",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
