package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DebugCrisisOption
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugEventTesterBottomSheet(
    inspectorJson: String,
    lastStatusMessage: String?,
    onLaunchCrisis: (DebugCrisisOption) -> Unit,
    onAddLeagueCash100M: () -> Unit,
    onSetCashNegative30M: () -> Unit,
    onSpawnHighHypeRivalLeague: () -> Unit,
    onOpenMergerModal: () -> Unit,
    onInjectGenerationalProspect: () -> Unit,
    onTriggerCrossBorderEvent: () -> Unit,
    onSetAllApprovalsToFifteen: () -> Unit,
    onFastForwardToSeason30Offseason: () -> Unit,
    onTriggerCbaSummit: () -> Unit = {},
    onClearActiveCrisis: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCrisis by remember { mutableStateOf(DebugCrisisOption.RSN_BANKRUPTCY) }
    var crisisDropdownExpanded by remember { mutableStateOf(false) }
    var inspectorExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        modifier = Modifier.testTag("debug_event_tester_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
        ) {
            // Drawer Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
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
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "Debug & Event Tester",
                            tint = GoldPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Debug & Event Tester Drawer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Force-launch 3-Act crises, mutate economy & test endgame paths",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_close_debug_drawer")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Debug Drawer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!lastStatusMessage.isNullOrBlank()) {
                Surface(
                    color = EmeraldAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("banner_debug_last_status")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = lastStatusMessage,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldAccent
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .testTag("debug_drawer_scroll_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // SECTION A — Force-Trigger Any 3-Act Crisis
                item(key = "section_a_crisis_launcher") {
                    DebugSectionCard(
                        sectionTag = "SECTION A • FORCE-TRIGGER ANY 3-ACT CRISIS",
                        title = "Crisis Storyline Director",
                        subtitle = "Clears any existing activeCrisis and initializes Stage 1 with live league teams & players.",
                        accentColor = AmberWarning,
                        icon = Icons.Default.WarningAmber,
                        modifier = Modifier.testTag("debug_section_a_card")
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = crisisDropdownExpanded,
                            onExpandedChange = { crisisDropdownExpanded = !crisisDropdownExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = "${selectedCrisis.label} (${selectedCrisis.id})",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Select 3-Act Crisis Event") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = crisisDropdownExpanded)
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AmberWarning,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    focusedLabelColor = AmberWarning
                                ),
                                singleLine = true,
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("dropdown_debug_crisis_selector")
                            )

                            ExposedDropdownMenu(
                                expanded = crisisDropdownExpanded,
                                onDismissRequest = { crisisDropdownExpanded = false },
                                modifier = Modifier.testTag("menu_debug_crisis_options")
                            ) {
                                DebugCrisisOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Surface(
                                                        color = AmberWarning.copy(alpha = 0.18f),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = option.categoryBadge,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Black,
                                                            color = AmberWarning,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = option.label,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Text(
                                                    text = "${option.id} • ${option.description}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedCrisis = option
                                            crisisDropdownExpanded = false
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("menu_item_crisis_${option.id}")
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = selectedCrisis.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = { onLaunchCrisis(selectedCrisis) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberWarning,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_debug_launch_crisis")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Launch Crisis",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Launch Crisis",
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                // SECTION B — Quick State & Economy Mutators
                item(key = "section_b_mutators") {
                    DebugSectionCard(
                        sectionTag = "SECTION B • QUICK STATE & ECONOMY MUTATORS",
                        title = "One-Tap League Mutators",
                        subtitle = "Mutate cash, rival threat, mergers, draft talent, cross-border ops, approvals & Season 30 tenure.",
                        accentColor = CyanAccent,
                        icon = Icons.Default.Tune,
                        modifier = Modifier.testTag("debug_section_b_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DebugMutatorButton(
                                label = "Trigger CBA Summit",
                                subtitle = "Sets cbaYearsLeft = 0 & opens interactive CBA Bargaining Summit modal",
                                icon = Icons.Default.Balance,
                                accent = AmberWarning,
                                testTag = "btn_debug_trigger_cba_summit",
                                onClick = onTriggerCbaSummit
                            )
                            DebugMutatorButton(
                                label = "+ \$100M League Cash",
                                subtitle = "Adds \$100M to cash reserves immediately",
                                icon = Icons.Default.AddCard,
                                accent = EmeraldAccent,
                                testTag = "btn_debug_add_cash_100m",
                                onClick = onAddLeagueCash100M
                            )
                            DebugMutatorButton(
                                label = "Set Cash to -\$30M (Test Bankruptcy Firing)",
                                subtitle = "Drops cash below -\$25M insolvency floor & runs firing check",
                                icon = Icons.Default.MoneyOff,
                                accent = CrimsonAlert,
                                testTag = "btn_debug_set_cash_neg_30m",
                                onClick = onSetCashNegative30M
                            )
                            DebugMutatorButton(
                                label = "Spawn Active Rival League (High Hype)",
                                subtitle = "Spawns active rival at 86 Hype & \$155M capital (merger-eligible)",
                                icon = Icons.Default.LocalFireDepartment,
                                accent = AmberWarning,
                                testTag = "btn_debug_spawn_rival_league",
                                onClick = onSpawnHighHypeRivalLeague
                            )
                            DebugMutatorButton(
                                label = "Open 4-Outcome Merger Modal",
                                subtitle = "Opens historical 4-outcome Rival Merger negotiation modal",
                                icon = Icons.Default.Handshake,
                                accent = GoldPrimary,
                                testTag = "btn_debug_open_merger_modal",
                                onClick = onOpenMergerModal
                            )
                            DebugMutatorButton(
                                label = "Inject Generational Prospect into Next Draft",
                                subtitle = "Places a 90+ Hype / 97+ POT phenom at #1 in upcomingDraftClass",
                                icon = Icons.Default.AutoAwesome,
                                accent = RoyalBlueAccent,
                                testTag = "btn_debug_inject_generational_prospect",
                                onClick = onInjectGenerationalProspect
                            )
                            DebugMutatorButton(
                                label = "Trigger Cross-Border Currency/Visa Event",
                                subtitle = "Launches FX Squeeze & Border Visa/Customs Delay alerts on Desk",
                                icon = Icons.Default.Public,
                                accent = CyanAccent,
                                testTag = "btn_debug_trigger_cross_border",
                                onClick = onTriggerCrossBorderEvent
                            )
                            DebugMutatorButton(
                                label = "Set All Approval Meters to 15 (Test Owner Mutiny Firing)",
                                subtitle = "Drops owner, market, union & sponsor meters to 15 & tests firing",
                                icon = Icons.Default.Gavel,
                                accent = CrimsonAlert,
                                testTag = "btn_debug_set_approvals_15",
                                onClick = onSetAllApprovalsToFifteen
                            )
                            DebugMutatorButton(
                                label = "Fast-Forward to Season 30 Offseason (Test Retirement & Legacy Plaque)",
                                subtitle = "Unlocks 30-season Retirement, 3-Successor Modal & Legacy Score Plaque",
                                icon = Icons.Default.WorkspacePremium,
                                accent = GoldPrimary,
                                testTag = "btn_debug_fast_forward_s30",
                                onClick = onFastForwardToSeason30Offseason
                            )
                        }
                    }
                }

                // SECTION C — State Inspector & Reset
                item(key = "section_c_inspector") {
                    DebugSectionCard(
                        sectionTag = "SECTION C • STATE INSPECTOR & RESET",
                        title = "Live JSON Inspector & Safety Reset",
                        subtitle = "Inspect activeCrisis, rivalLeague & approvalMeters JSON or clear stuck crisis modals.",
                        accentColor = VioletAccent,
                        icon = Icons.Default.DataObject,
                        modifier = Modifier.testTag("debug_section_c_card")
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { inspectorExpanded = !inspectorExpanded }
                                .testTag("btn_debug_toggle_inspector")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Code,
                                        contentDescription = null,
                                        tint = VioletAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (inspectorExpanded) {
                                            "Hide JSON State Preview"
                                        } else {
                                            "Show JSON State Preview (activeCrisis, rivalLeague, approvals)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = if (inspectorExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (inspectorExpanded) "Collapse JSON" else "Expand JSON",
                                    tint = VioletAccent
                                )
                            }
                        }

                        AnimatedVisibility(visible = inspectorExpanded) {
                            Surface(
                                color = Color(0xFF0E131D),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = inspectorJson,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp
                                        ),
                                        color = Color(0xFFD6E2FF),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(10.dp)
                                            .testTag("text_debug_inspector_json")
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = onClearActiveCrisis,
                            border = BorderStroke(1.4.dp, CrimsonAlert),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_debug_clear_active_crisis")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CleaningServices,
                                contentDescription = "Clear Active Crisis",
                                tint = CrimsonAlert,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Clear Active Crisis",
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
private fun DebugSectionCard(
    sectionTag: String,
    title: String,
    subtitle: String,
    accentColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sectionTag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = accentColor,
                        letterSpacing = 0.5.sp,
                        fontSize = 10.sp
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun DebugMutatorButton(
    label: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = accent.copy(alpha = 0.11f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.1.dp, accent.copy(alpha = 0.48f)),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }
    }
}
