package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CbaBargainingSummitModal(
    seasonYear: Int,
    cbaYearsLeft: Int,
    lockoutState: LockoutState,
    selections: CbaBargainingSelections,
    smallMarketApproval: Int,
    bigMarketApproval: Int,
    unionHappiness: Int,
    currentSalaryCapMillions: Long,
    minCapFloorMillions: Long,
    cashReservesMillions: Long,
    sponsorTrustScore: Int,
    rivalLeagueIsActive: Boolean,
    lastFeedbackMessage: String?,
    onSelectRevenueSplit: (CbaRevenueSplitOption) -> Unit,
    onSelectCapStructure: (CbaCapStructureOption) -> Unit,
    onSelectScheduleRest: (CbaScheduleRestOption) -> Unit,
    onSelectDisciplineEndorsements: (CbaDisciplineEndorsementsOption) -> Unit,
    onRatifyFiveYearCba: () -> Unit,
    onEscalateLockout: () -> Unit,
    onDismiss: () -> Unit
) {
    val preview = remember(
        selections,
        smallMarketApproval,
        bigMarketApproval,
        unionHappiness,
        lockoutState,
        currentSalaryCapMillions,
        minCapFloorMillions
    ) {
        CbaBargainingEngine.computeApprovalPreview(
            selections = selections,
            smallMarketApproval = smallMarketApproval,
            bigMarketApproval = bigMarketApproval,
            unionHappiness = unionHappiness,
            lockoutState = lockoutState,
            currentSalaryCapMillions = currentSalaryCapMillions,
            minCapFloorMillions = minCapFloorMillions
        )
    }

    val isMandatoryBlocking = cbaYearsLeft <= 0 || lockoutState.active
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = if (lockoutState.active) CrimsonAlert else GoldPrimary

    val nextStagePreviewText = when {
        !lockoutState.active || lockoutState.stage <= 0 ->
            "Stage 1 (Preseason Canceled): -10 Fans • -\$10M Cash • +8% Concession Bonus"
        lockoutState.stage == 1 ->
            "Stage 2 (Half-Season Canceled): -20 Fans • -\$35M Cash" +
                (if (rivalLeagueIsActive) " • +25 Rival Hype" else "") +
                " • +16% Concession Bonus"
        else -> {
            val nextCanceled = lockoutState.consecutiveCanceledSeasons + 1
            if (nextCanceled >= EndOfCareerEngine.CONSECUTIVE_LOCKOUT_MAX_SEASONS) {
                "Stage 3 (2nd Consecutive Canceled Season): Triggers CATASTROPHIC LABOR WAR Firing Game Over!"
            } else {
                "Stage 3 (Full Season & Playoffs Canceled): Year +1 • Skip Championship • -30 Fans • -15% Cap • +24% Concession"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!isMandatoryBlocking) onDismiss()
        },
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !isMandatoryBlocking),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cba_bargaining_summit_modal")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summit Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (lockoutState.active) Icons.Default.Lock else Icons.Default.Handshake,
                            contentDescription = "CBA Bargaining Summit",
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (lockoutState.active) {
                                "LABOR WORK STOPPAGE • ${lockoutState.stageTitle.uppercase()}"
                            } else {
                                "SEASON $seasonYear OFFSEASON • CBA EXPIRED"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = accent,
                            letterSpacing = 0.7.sp
                        )
                        Text(
                            text = "CBA Bargaining Summit",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (!isMandatoryBlocking) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_cba_summit")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close CBA Bargaining Summit"
                        )
                    }
                } else {
                    Surface(
                        color = accent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "MANDATORY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Live Approval Calculators Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_cba_live_calculators")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ApprovalGaugeTile(
                            label = "OWNER APPROVAL",
                            score = preview.ownerScore,
                            subtitle = "Small ${preview.projectedSmallMarketApproval}% • Big ${preview.projectedBigMarketApproval}%",
                            testTag = "text_cba_owner_score",
                            modifier = Modifier.weight(1f)
                        )
                        ApprovalGaugeTile(
                            label = "UNION APPROVAL",
                            score = preview.unionScore,
                            subtitle = "Base ${unionHappiness}% • Concession +${preview.concessionBonus}%",
                            testTag = "text_cba_union_score",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryChip(
                            label = "Cap",
                            value = "\$${preview.projectedSalaryCapMillions}M",
                            color = GoldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryChip(
                            label = "Byes",
                            value = "${preview.byeWeeksPerTeam}/Team",
                            color = CyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryChip(
                            label = "Trust Δ",
                            value = if (preview.sponsorTrustDelta >= 0) "+${preview.sponsorTrustDelta}" else "${preview.sponsorTrustDelta}",
                            color = if (preview.sponsorTrustDelta >= 0) EmeraldAccent else AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryChip(
                            label = "Cash Δ",
                            value = if (preview.cashDeltaMillions > 0L) "+\$${preview.cashDeltaMillions}M" else "\$0M",
                            color = EmeraldAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (lockoutState.active || lockoutState.consecutiveCanceledSeasons > 0) {
                        Surface(
                            color = CrimsonAlert.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Lockout Concession Bonus: +${preview.concessionBonus}% to both Owners & Union • " +
                                    "Canceled Seasons: ${lockoutState.consecutiveCanceledSeasons}/${EndOfCareerEngine.CONSECUTIVE_LOCKOUT_MAX_SEASONS} • " +
                                    "Treasury: \$$cashReservesMillions M • Sponsor Trust: $sponsorTrustScore%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CrimsonAlert,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (!lastFeedbackMessage.isNullOrBlank()) {
                Surface(
                    color = AmberWarning.copy(alpha = 0.13f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("banner_cba_summit_feedback")
                ) {
                    Text(
                        text = lastFeedbackMessage,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AmberWarning,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Clause 1: Revenue Split (BRI)
            CbaClauseSectionCard(
                clauseIndex = "CLAUSE 1",
                title = "Basketball/League-Related Income (BRI) Split",
                icon = Icons.Default.PieChart,
                accent = GoldPrimary
            ) {
                CbaRevenueSplitOption.entries.forEach { option ->
                    CbaClauseOptionRow(
                        title = option.label,
                        summary = option.summary,
                        selected = selections.revenueSplit == option,
                        accent = GoldPrimary,
                        testTag = "cba_clause_${option.id}",
                        onClick = { onSelectRevenueSplit(option) }
                    )
                }
            }

            // Clause 2: Salary Cap Structure
            CbaClauseSectionCard(
                clauseIndex = "CLAUSE 2",
                title = "Salary Cap & Competitive Parity Structure",
                icon = Icons.Default.AccountBalance,
                accent = CyanAccent
            ) {
                CbaCapStructureOption.entries.forEach { option ->
                    CbaClauseOptionRow(
                        title = option.label,
                        summary = option.summary,
                        selected = selections.capStructure == option,
                        accent = CyanAccent,
                        testTag = "cba_clause_${option.id}",
                        onClick = { onSelectCapStructure(option) }
                    )
                }
            }

            // Clause 3: Schedule & Rest
            CbaClauseSectionCard(
                clauseIndex = "CLAUSE 3",
                title = "Broadcast Flexing, Travel & Bye Weeks",
                icon = Icons.Default.EventRepeat,
                accent = EmeraldAccent
            ) {
                CbaScheduleRestOption.entries.forEach { option ->
                    CbaClauseOptionRow(
                        title = option.label,
                        summary = option.summary,
                        selected = selections.scheduleRest == option,
                        accent = EmeraldAccent,
                        testTag = "cba_clause_${option.id}",
                        onClick = { onSelectScheduleRest(option) }
                    )
                }
            }

            // Clause 4: Discipline & Endorsements
            CbaClauseSectionCard(
                clauseIndex = "CLAUSE 4",
                title = "Player Discipline & Endorsement Autonomy",
                icon = Icons.Default.Gavel,
                accent = VioletAccent
            ) {
                CbaDisciplineEndorsementsOption.entries.forEach { option ->
                    CbaClauseOptionRow(
                        title = option.label,
                        summary = option.summary,
                        selected = selections.disciplineEndorsements == option,
                        accent = VioletAccent,
                        testTag = "cba_clause_${option.id}",
                        onClick = { onSelectDisciplineEndorsements(option) }
                    )
                }
            }

            // Footer Actions
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (preview.canRatify) EmeraldAccent.copy(alpha = 0.65f) else CrimsonAlert.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (preview.canRatify) {
                        Text(
                            text = "QUORUM REACHED: Both Owners (${preview.ownerScore}%) and Players Union (${preview.unionScore}%) approve this 5-Year CBA.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldAccent
                        )
                        Button(
                            onClick = onRatifyFiveYearCba,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldAccent,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 50.dp)
                                .testTag("btn_cba_ratify_5yr")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Ratify 5-Year CBA",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ratify 5-Year CBA",
                                fontWeight = FontWeight.Black
                            )
                        }
                    } else {
                        Text(
                            text = "DEADLOCK: Both Owner (${preview.ownerScore}%) and Union (${preview.unionScore}%) scores must reach 50%+ to ratify.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = CrimsonAlert
                        )
                        Text(
                            text = nextStagePreviewText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                        Button(
                            onClick = onRatifyFiveYearCba,
                            enabled = false,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_cba_ratify_5yr")
                        ) {
                            Text("Ratify 5-Year CBA (Requires 50%+ Both Sides)", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onEscalateLockout,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CrimsonAlert,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 50.dp)
                                .testTag("btn_cba_escalate_lockout")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Declare or Escalate Lockout",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Declare / Escalate Lockout",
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
private fun ApprovalGaugeTile(
    label: String,
    score: Int,
    subtitle: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val passing = score >= CbaBargainingEngine.RATIFICATION_THRESHOLD
    val color = if (passing) EmeraldAccent else CrimsonAlert
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.2.dp, color.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                color = color
            )
            Text(
                text = "$score%",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = color,
                modifier = Modifier.testTag(testTag)
            )
            LinearProgressIndicator(
                progress = { (score / 100f).coerceIn(0f, 1f) },
                color = color,
                trackColor = color.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SummaryChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CbaClauseSectionCard(
    clauseIndex: String,
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = clauseIndex,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = accent
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun CbaClauseOptionRow(
    title: String,
    summary: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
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
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = accent)
            )
        }
    }
}
