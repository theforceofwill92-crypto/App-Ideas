package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CapComplianceStatus
import com.example.model.CapDashboardFilter
import com.example.model.LeagueCapDashboardSnapshot
import com.example.model.TeamCapUtilization
import com.example.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualSalaryCapDashboardCard(
    snapshot: LeagueCapDashboardSnapshot,
    selectedFilter: CapDashboardFilter,
    onSelectFilter: (CapDashboardFilter) -> Unit,
    onSelectTeam: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val capRatio = (snapshot.salaryCapMillions.toFloat() / snapshot.maxChartScaleMillions.coerceAtLeast(1L).toFloat())
        .coerceIn(0.05f, 0.98f)
    val taxRatio = (snapshot.luxuryTaxThresholdMillions.toFloat() / snapshot.maxChartScaleMillions.coerceAtLeast(1L).toFloat())
        .coerceIn(0.05f, 0.99f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, CyanAccent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .testTag("card_visual_salary_cap_dashboard"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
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
                        imageVector = Icons.Default.Assessment,
                        contentDescription = "Salary Cap Dashboard",
                        tint = CyanAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "REAL-TIME SALARY CAP DASHBOARD",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = CyanAccent,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "Franchise Payroll Utilization & Limit Thresholds",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (snapshot.exceedingCount > 0) {
                    Surface(
                        color = CrimsonAlert.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("badge_cap_exceeding_alert")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = CrimsonAlert,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${snapshot.exceedingCount} OVER",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = CrimsonAlert
                            )
                        }
                    }
                }
            }

            // 4-Metric Executive KPI Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CapSummaryMetricTile(
                    label = "LEAGUE SPEND",
                    value = "\$${snapshot.totalPayrollMillions}M",
                    sub = "${snapshot.teams.size} Clubs",
                    accent = CyanAccent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cap_kpi_total_spend")
                )
                CapSummaryMetricTile(
                    label = "CAP / TAX LINE",
                    value = "\$${snapshot.salaryCapMillions}M",
                    sub = "Tax \$${snapshot.luxuryTaxThresholdMillions}M",
                    accent = GoldPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cap_kpi_limits")
                )
                CapSummaryMetricTile(
                    label = "EXCEEDING",
                    value = "${snapshot.exceedingCount}",
                    sub = "${snapshot.approachingCount} Near Limit",
                    accent = if (snapshot.exceedingCount > 0) CrimsonAlert else EmeraldAccent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cap_kpi_exceeding")
                )
            }

            // Filter Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CapDashboardFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        CapDashboardFilter.ALL -> snapshot.teams.size
                        CapDashboardFilter.EXCEEDING -> snapshot.exceedingCount
                        CapDashboardFilter.APPROACHING -> snapshot.approachingCount
                        CapDashboardFilter.COMPLIANT -> snapshot.underCapCount
                    }
                    val active = selectedFilter == filter
                    FilterChip(
                        selected = active,
                        onClick = { onSelectFilter(filter) },
                        label = {
                            Text(
                                text = "${filter.label} ($count)",
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chip_cap_filter_${filter.name}")
                    )
                }
            }

            // Legend for Threshold Lines & Status Colors
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CapLegendDot("Under Cap", EmeraldAccent)
                CapLegendDot("Approaching (>=88%)", AmberWarning)
                CapLegendDot("Exceeding Cap/Tax", CrimsonAlert)
            }

            // Visual Horizontal Bar Chart with Cap & Tax Reference Lines
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp)
                    .testTag("salary_cap_visual_chart"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "0M",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Cap: \$${snapshot.salaryCapMillions}M",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = GoldPrimary
                    )
                    Text(
                        text = "Tax: \$${snapshot.luxuryTaxThresholdMillions}M",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = CrimsonAlert
                    )
                }

                snapshot.teams.forEach { entry ->
                    CapChartTeamRow(
                        entry = entry,
                        maxScaleMillions = snapshot.maxChartScaleMillions,
                        capRatio = capRatio,
                        taxRatio = taxRatio,
                        onClick = if (onSelectTeam != null) {
                            { onSelectTeam(entry.franchise.id) }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
private fun CapChartTeamRow(
    entry: TeamCapUtilization,
    maxScaleMillions: Long,
    capRatio: Float,
    taxRatio: Float,
    onClick: (() -> Unit)?
) {
    val barColor = capStatusColor(entry.status)
    val fillRatio = (entry.payrollMillions.toFloat() / maxScaleMillions.coerceAtLeast(1L).toFloat())
        .coerceIn(0.03f, 1.0f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onClick() }
                } else Modifier
            )
            .padding(vertical = 3.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("cap_chart_row_${entry.franchise.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.width(104.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(entry.franchise.colorHex))
            )
            Text(
                text = entry.franchise.nickname,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(18.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fillRatio)
                    .clip(RoundedCornerShape(6.dp))
                    .background(barColor.copy(alpha = 0.88f))
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val capX = size.width * capRatio
                val taxX = size.width * taxRatio
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                drawLine(
                    color = GoldPrimary,
                    start = Offset(capX, 0f),
                    end = Offset(capX, size.height),
                    strokeWidth = 3f,
                    pathEffect = dash
                )
                drawLine(
                    color = CrimsonAlert,
                    start = Offset(taxX, 0f),
                    end = Offset(taxX, size.height),
                    strokeWidth = 3f,
                    pathEffect = dash
                )
            }
        }

        Column(
            modifier = Modifier.width(66.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = "\$${entry.payrollMillions}M",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = barColor
            )
            Text(
                text = "${entry.utilizationPct}% cap",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CapSummaryMetricTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.semantics(mergeDescendants = true) {}
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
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
private fun CapLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun capStatusColor(status: CapComplianceStatus): Color = when (status) {
    CapComplianceStatus.UNDER_CAP -> EmeraldAccent
    CapComplianceStatus.APPROACHING_LIMIT -> AmberWarning
    CapComplianceStatus.OVER_CAP -> CrimsonAlert
    CapComplianceStatus.OVER_LUXURY_TAX -> CrimsonAlert
}
