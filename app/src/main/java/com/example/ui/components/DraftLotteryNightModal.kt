package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.DraftLotteryDrawStep
import com.example.model.DraftLotteryNightSession
import com.example.model.LotteryReactionSentiment
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun DraftLotteryNightModal(
    nightSession: DraftLotteryNightSession,
    isReviewMode: Boolean = false,
    onRevealNext: () -> Unit,
    onSkipAll: () -> Unit,
    onRespinLottery: () -> Unit,
    onConfirmAndClose: () -> Unit,
    onDismiss: () -> Unit
) {
    var autoBroadcastPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(autoBroadcastPlaying, nightSession.revealedCount, nightSession.isComplete) {
        if (autoBroadcastPlaying && !nightSession.isComplete) {
            delay(850L)
            onRevealNext()
        } else if (nightSession.isComplete) {
            autoBroadcastPlaying = false
        }
    }

    val latestDraw = nightSession.latestRevealedDraw
    val nextPick = nightSession.nextPickNumber
    val displayedBalls = latestDraw?.drawnBalls ?: listOf(0, 0, 0, 0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.9f)
                .testTag("dialog_draft_lottery_night"),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.6f)),
            tonalElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(GoldPrimary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Casino,
                                contentDescription = "Draft Lottery Night",
                                tint = GoldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "PRIME TIME BROADCAST • ${nightSession.seasonYear}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Annual Draft Lottery Night",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_lottery_night")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Draft Lottery Night",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Mode Badges & Progress
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (nightSession.flattenedOddsApplied) EmeraldAccent.copy(alpha = 0.16f) else CyanAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (nightSession.flattenedOddsApplied) "FLATTENED ODDS" else "WEIGHTED ODDS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            color = if (nightSession.flattenedOddsApplied) EmeraldAccent else CyanAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    nightSession.generationalProspectName?.let { prospect ->
                        Surface(
                            color = VioletAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = "1.01 Watch: $prospect",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = VioletAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "${nightSession.revealedCount}/${nightSession.totalPicks}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { nightSession.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = GoldPrimary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("lottery_night_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Ping-Pong Hopper Stage Card
                    item(key = "ping_pong_stage") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_lottery_ping_pong_stage"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.5.dp,
                                if (latestDraw?.pickNumber == 1) GoldPrimary else CyanAccent.copy(alpha = 0.55f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = when {
                                        latestDraw != null -> "ON THE SCREEN • PICK #${latestDraw.pickNumber}"
                                        nextPick != null -> "NEXT ENVELOPE READY • PICK #$nextPick"
                                        else -> "LOTTERY HOPPER STANDBY"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = if (latestDraw?.pickNumber == 1) GoldPrimary else CyanAccent,
                                    letterSpacing = 0.8.sp
                                )

                                // 4 Ping-Pong Balls Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    displayedBalls.forEachIndexed { idx, ballNum ->
                                        val isRevealedBall = latestDraw != null && ballNum > 0
                                        val scale by animateFloatAsState(
                                            targetValue = if (isRevealedBall) 1f else 0.92f,
                                            animationSpec = tween(durationMillis = 280),
                                            label = "ball_scale_$idx"
                                        )
                                        Surface(
                                            color = when {
                                                !isRevealedBall -> MaterialTheme.colorScheme.surface
                                                latestDraw?.pickNumber == 1 -> GoldPrimary
                                                else -> Color.White
                                            },
                                            shape = CircleShape,
                                            border = BorderStroke(
                                                2.dp,
                                                if (latestDraw?.pickNumber == 1) GoldPrimary else CyanAccent
                                            ),
                                            shadowElevation = if (isRevealedBall) 6.dp else 1.dp,
                                            modifier = Modifier
                                                .size(54.dp)
                                                .scale(scale)
                                                .testTag("lottery_ball_$idx")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = if (isRevealedBall) ballNum.toString().padStart(2, '0') else "?",
                                                    fontSize = 20.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = when {
                                                        !isRevealedBall -> MaterialTheme.colorScheme.onSurfaceVariant
                                                        else -> Color.Black
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                if (latestDraw != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Surface(
                                                color = when {
                                                    latestDraw.pickNumber == 1 -> GoldPrimary.copy(alpha = 0.2f)
                                                    latestDraw.spotMovement >= 2 -> EmeraldAccent.copy(alpha = 0.18f)
                                                    latestDraw.spotMovement <= -2 -> CrimsonAlert.copy(alpha = 0.18f)
                                                    else -> CyanAccent.copy(alpha = 0.16f)
                                                },
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "${latestDraw.dramaTag} • [${latestDraw.winningCombinationCode}]",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = when {
                                                        latestDraw.pickNumber == 1 -> GoldPrimary
                                                        latestDraw.spotMovement >= 2 -> EmeraldAccent
                                                        latestDraw.spotMovement <= -2 -> CrimsonAlert
                                                        else -> CyanAccent
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Text(
                                                text = if (latestDraw.isTradedPick) {
                                                    "${latestDraw.pickOwnerFranchiseName} (via ${latestDraw.franchiseName})"
                                                } else {
                                                    latestDraw.franchiseName
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Black,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = "Seed #${latestDraw.preLotterySeed} • ${latestDraw.lotteryOddsPct}% Odds • " +
                                                    when {
                                                        latestDraw.spotMovement > 0 -> "Up +${latestDraw.spotMovement}"
                                                        latestDraw.spotMovement < 0 -> "Down ${latestDraw.spotMovement}"
                                                        else -> "Held Seed"
                                                    },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (latestDraw.protectionOutcomeNote.isNotBlank()) {
                                                Text(
                                                    text = latestDraw.protectionOutcomeNote,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CyanAccent,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "1,000 four-ball combinations (1–14) are loaded into the hopper. Countdown begins at Pick #$nextPick and builds to #1 Overall!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    // 2. Franchise Reaction Ticker
                    item(key = "reaction_ticker") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lottery_reaction_ticker"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Forum,
                                        contentDescription = "Franchise Reaction Ticker",
                                        tint = GoldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "LIVE FRANCHISE REACTION TICKER",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = GoldPrimary,
                                        letterSpacing = 0.7.sp
                                    )
                                }
                                val reactions = nightSession.allVisibleReactions
                                if (reactions.isEmpty()) {
                                    Text(
                                        text = "War rooms & fanbase beat writers are standing by as the first envelope opens...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(reactions, key = { it.id }) { reaction ->
                                            val accent = when (reaction.sentiment) {
                                                LotteryReactionSentiment.ECSTATIC -> GoldPrimary
                                                LotteryReactionSentiment.RELIEVED -> EmeraldAccent
                                                LotteryReactionSentiment.FRUSTRATED -> CrimsonAlert
                                                LotteryReactionSentiment.SHOCKED -> VioletAccent
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                                modifier = Modifier
                                                    .width(268.dp)
                                                    .testTag("lottery_reaction_card_${reaction.pickNumber}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "#${reaction.pickNumber} • ${reaction.franchiseName}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Black,
                                                            color = accent,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = reaction.speakerRole,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 9.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Text(
                                                        text = reaction.quote,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Official Draft Order Board (Top #1 at top, sealed until countdown hits it)
                    item(key = "board_header") {
                        Text(
                            text = "LOTTERY BOARD (#1 TO #${nightSession.totalPicks})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = CyanAccent,
                            letterSpacing = 0.7.sp
                        )
                    }

                    val ascendingByPick = nightSession.draws.sortedBy { it.pickNumber }
                    val revealedPickSet = nightSession.revealedDraws.map { it.pickNumber }.toSet()
                    items(ascendingByPick, key = { "board_pick_${it.pickNumber}" }) { step ->
                        val isRevealed = step.pickNumber in revealedPickSet
                        LotteryBoardPickRow(
                            step = step,
                            isRevealed = isRevealed
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Broadcast Controls Footer
                if (!nightSession.isComplete) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { autoBroadcastPlaying = !autoBroadcastPlaying },
                            border = BorderStroke(1.dp, CyanAccent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_lottery_autoplay")
                        ) {
                            Icon(
                                imageVector = if (autoBroadcastPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (autoBroadcastPlaying) "Pause Auto Reveal" else "Auto Play Lottery",
                                tint = CyanAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (autoBroadcastPlaying) "Pause" else "Auto",
                                color = CyanAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = {
                                autoBroadcastPlaying = false
                                onRevealNext()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1.6f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_lottery_reveal_next")
                        ) {
                            Text(
                                text = nextPick?.let { "Reveal #$it" } ?: "Reveal Next",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                autoBroadcastPlaying = false
                                onSkipAll()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_lottery_skip_all")
                        ) {
                            Text(
                                text = "Skip",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isReviewMode && !nightSession.isConfirmed) {
                            OutlinedButton(
                                onClick = {
                                    autoBroadcastPlaying = false
                                    onRespinLottery()
                                },
                                border = BorderStroke(1.dp, CyanAccent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_lottery_respin")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Re-Spin Hopper",
                                    tint = CyanAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Re-Spin",
                                    color = CyanAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Button(
                            onClick = onConfirmAndClose,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1.7f)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_lottery_confirm_close")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Certify Draft Order",
                                tint = Color.Black,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Certify Lottery Order",
                                color = Color.Black,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LotteryBoardPickRow(
    step: DraftLotteryDrawStep,
    isRevealed: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lottery_board_row_${step.pickNumber}"),
        color = if (isRevealed && step.pickNumber == 1) {
            GoldPrimary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isRevealed) 0.8f else 0.35f)
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            when {
                isRevealed && step.pickNumber == 1 -> GoldPrimary
                isRevealed -> CyanAccent.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = when {
                        !isRevealed -> MaterialTheme.colorScheme.surface
                        step.pickNumber == 1 -> GoldPrimary
                        step.pickNumber in 2..3 -> CyanAccent
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = CircleShape,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#${step.pickNumber}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = when {
                                !isRevealed -> MaterialTheme.colorScheme.onSurfaceVariant
                                step.pickNumber in 1..3 -> Color.Black
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                if (isRevealed) {
                    Column {
                        Text(
                            text = if (step.isTradedPick) {
                                "${step.pickOwnerFranchiseName} (via ${step.franchiseName})"
                            } else {
                                step.franchiseName
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Balls [${step.winningCombinationCode}] • Seed #${step.preLotterySeed} (${step.lotteryOddsPct}%)",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = "Sealed Envelope #${step.pickNumber} — Waiting for hopper draw",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isRevealed && step.spotMovement != 0) {
                Surface(
                    color = if (step.spotMovement > 0) EmeraldAccent.copy(alpha = 0.16f) else CrimsonAlert.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (step.spotMovement > 0) "+${step.spotMovement}" else "${step.spotMovement}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = if (step.spotMovement > 0) EmeraldAccent else CrimsonAlert,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
