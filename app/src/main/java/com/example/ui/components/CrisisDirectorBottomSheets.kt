package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CrisisDirectorArcType
import com.example.model.CrisisDirectorChoiceId
import com.example.model.CrisisDirectorEngine
import com.example.model.CrisisDirectorState
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrisisDirectorBottomSheetFrame(
    accent: Color,
    modalTestTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { /* Mandatory commissioner ruling */ },
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp)
            ) {
                Surface(
                    color = accent.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.size(width = 44.dp, height = 4.dp)
                ) {}
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(modalTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun CrisisActProgressHeader(
    codeLabel: String,
    stageNumber: Int,
    stageBadge: String,
    title: String,
    icon: ImageVector,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = "$codeLabel • $stageBadge",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = accent,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "Act $stageNumber/3",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // 3-Act Stepper Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Act I", "Act II", "Act III").forEachIndexed { idx, label ->
                val stepNum = idx + 1
                val active = stepNum == stageNumber
                val completed = stepNum < stageNumber
                val pillColor = when {
                    active -> accent
                    completed -> EmeraldAccent
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                }
                Surface(
                    color = pillColor.copy(alpha = if (active || completed) 0.18f else 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, pillColor),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (completed) "✓ $label" else label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Black else FontWeight.Bold,
                        color = if (active || completed) pillColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CrisisChoiceActionCard(
    title: String,
    effectSummary: String,
    accent: Color,
    isPrimary: Boolean,
    testTag: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Surface(
        color = accent.copy(alpha = if (isPrimary) 0.13f else 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = effectSummary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            if (isPrimary) {
                Button(
                    onClick = onClick,
                    enabled = enabled,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag(testTag)
                ) {
                    Text(
                        text = title,
                        color = Color.Black,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onClick,
                    enabled = enabled,
                    border = BorderStroke(1.3.dp, accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag(testTag)
                ) {
                    Text(
                        text = title,
                        color = accent,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CrisisDirectorStorylineBottomSheet(
    state: CrisisDirectorState,
    cashReservesMillions: Long,
    onInspectGamblingBoxScore: () -> Unit,
    onSelectChoice: (CrisisDirectorChoiceId) -> Unit
) {
    val arc = state.activeArc ?: return
    val accent = Color(arc.arcType.accentHex)
    val icon = when (arc.arcType) {
        CrisisDirectorArcType.BRAWL_IN_THE_STANDS -> Icons.Default.Security
        CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL -> Icons.Default.Search
        CrisisDirectorArcType.SCORCHED_EARTH_PODCAST -> Icons.Default.Mic
        CrisisDirectorArcType.MIDNIGHT_MOVING_VANS -> Icons.Default.LocalShipping
        CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY -> Icons.Default.HealthAndSafety
        CrisisDirectorArcType.REPLACEMENT_REFS -> Icons.Default.Sports
        CrisisDirectorArcType.PARTY_YACHT_SCANDAL -> Icons.Default.DirectionsBoat
        CrisisDirectorArcType.SUPERTEAM_TAMPERING -> Icons.Default.Groups
        CrisisDirectorArcType.PED_RECORD_SCANDAL -> Icons.Default.Biotech
    }
    val stageTitle = when (arc.currentStage) {
        1 -> arc.arcType.act1Title
        2 -> arc.arcType.act2Title
        else -> arc.arcType.act3Title
    }
    val bodyNarrative = when (arc.currentStage) {
        1 -> arc.act1Summary
        2 -> arc.act2Summary
        else -> arc.act3Summary
    }
    val choices = CrisisDirectorEngine.choicesForStage(arc)

    CrisisDirectorBottomSheetFrame(
        accent = accent,
        modalTestTag = "crisis_director_bottom_sheet"
    ) {
        CrisisActProgressHeader(
            codeLabel = "CASE ${arc.arcType.storylineId.code.uppercase()}",
            stageNumber = arc.currentStage,
            stageBadge = stageTitle.uppercase(),
            title = arc.arcType.title,
            icon = icon,
            accent = accent
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${arc.targetFranchiseName} • Subject: ${arc.targetPlayerName} • Cash: \$${cashReservesMillions}M",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldPrimary
                )
                Text(
                    text = bodyNarrative,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Combinatorial Inspectable Box-Score Anomaly Card for Sports Gambling Scandal (d)
        val anomaly = arc.gamblingAnomaly
        if (arc.arcType == CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL && anomaly != null) {
            Surface(
                color = AmberWarning.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, AmberWarning.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_gambling_anomaly_preview")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "TELEMETRY ANOMALY: ${anomaly.anomalyTypeLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = AmberWarning
                    )
                    Text(
                        text = "${anomaly.suspectPlayerName} (${anomaly.matchupTitle}) • ${anomaly.periodWindowLabel} • ${anomaly.marketSignalLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Line: ${anomaly.minutesPlayed} MIN • ${anomaly.pointsScored} PTS • ${anomaly.turnoversRecorded} TOV • ${anomaly.freeThrowsSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAccent,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = onInspectGamblingBoxScore,
                        border = BorderStroke(1.2.dp, CyanAccent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("btn_inspect_gambling_box_score")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Assessment,
                            contentDescription = "Inspect Flagged Game Box Score",
                            tint = CyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Inspect Flagged Box Score",
                            color = CyanAccent,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        // Route & Heritage Name Split badge for Midnight Moving Vans (f)
        if (arc.arcType == CrisisDirectorArcType.MIDNIGHT_MOVING_VANS) {
            Surface(
                color = CyanAccent.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "RELOCATION CORRIDOR & HERITAGE STAKES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = CyanAccent
                    )
                    Text(
                        text = "Vacated City: ${arc.vacatedCityName} (Name '${arc.heritageNicknameRetained}') -> Destination: ${arc.destinationCityName} (Rebrand '${arc.relocatedNewNickname}')",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Solemn Protocol indicator for Rare Disaster Draft & Medical Emergency (h)
        if (arc.arcType == CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY) {
            Surface(
                color = SlateSubtle.copy(alpha = 0.22f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "SOLEMN LEAGUE PROTOCOL: Tabloid headlines automatically muted across Social, Radio, Headlines, and Press Wire.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = CyanAccent,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        choices.forEachIndexed { index, choice ->
            CrisisChoiceActionCard(
                title = choice.title,
                effectSummary = choice.effectSummary,
                accent = if (index == 0) accent else GoldPrimary,
                isPrimary = index == 0,
                testTag = "btn_crisis_choice_${choice.name.lowercase()}",
                onClick = { onSelectChoice(choice) }
            )
        }
    }
}

private val SlateSubtle = Color(0xFF64748B)
