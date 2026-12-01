package com.example.model

import kotlin.math.roundToLong

enum class CapComplianceStatus(
    val label: String,
    val badgeText: String
) {
    UNDER_CAP("Under Cap", "COMPLIANT"),
    APPROACHING_LIMIT("Approaching Limit", "APPROACHING CAP"),
    OVER_CAP("Over Cap", "OVER CAP"),
    OVER_LUXURY_TAX("Exceeding Luxury Tax", "LUXURY TAX");

    val isExceedingLimit: Boolean
        get() = this == OVER_CAP || this == OVER_LUXURY_TAX

    val isApproachingOrExceeding: Boolean
        get() = this != UNDER_CAP
}

enum class CapDashboardFilter(val label: String) {
    ALL("All Clubs"),
    EXCEEDING("Exceeding"),
    APPROACHING("Approaching"),
    COMPLIANT("Compliant")
}

data class TeamCapUtilization(
    val franchise: Franchise,
    val payrollMillions: Long,
    val salaryCapMillions: Long,
    val luxuryTaxThresholdMillions: Long,
    val capSpaceMillions: Long,
    val overageMillions: Long,
    val utilizationPct: Int,
    val taxUtilizationPct: Int,
    val estimatedTaxMillions: Long,
    val status: CapComplianceStatus,
    val strictness: SalaryCapStrictness
)

data class LeagueCapDashboardSnapshot(
    val salaryCapMillions: Long,
    val luxuryTaxThresholdMillions: Long,
    val strictness: SalaryCapStrictness,
    val teams: List<TeamCapUtilization>,
    val totalPayrollMillions: Long,
    val totalCapSpaceMillions: Long,
    val totalEstimatedTaxPoolMillions: Long,
    val exceedingCount: Int,
    val approachingCount: Int,
    val underCapCount: Int,
    val maxChartScaleMillions: Long
)

object SalaryCapDashboardEngine {

    const val APPROACHING_THRESHOLD_RATIO = 0.88

    fun effectiveLuxuryTaxThreshold(
        salaryCapMillions: Long,
        unionAgreement: LaborUnionAgreement
    ): Long {
        val safeCap = salaryCapMillions.coerceAtLeast(1L)
        return maxOf(unionAgreement.luxuryTaxThresholdMillions, (safeCap * 1.15).roundToLong())
    }

    fun buildSnapshot(
        franchises: List<Franchise>,
        unionAgreement: LaborUnionAgreement,
        ruleBook: LeagueRuleBook
    ): LeagueCapDashboardSnapshot {
        val salaryCap = unionAgreement.salaryCapMillions.coerceAtLeast(1L)
        val taxThreshold = effectiveLuxuryTaxThreshold(salaryCap, unionAgreement)
        val strictness = ruleBook.salaryCapStrictness
        val approachingFloor = (salaryCap * APPROACHING_THRESHOLD_RATIO).roundToLong()

        val taxRate = when (strictness) {
            SalaryCapStrictness.UNRESTRICTED_MARKET -> 0.0
            SalaryCapStrictness.STRICT_HARD_CAP -> 1.0
            else -> strictness.penaltyRatePct / 100.0
        }

        val entries = franchises.map { team ->
            val payroll = team.annualPayrollMillions.coerceAtLeast(0L)
            val diff = payroll - salaryCap
            val overage = diff.coerceAtLeast(0L)
            val space = (-diff).coerceAtLeast(0L)
            val utilPct = ((payroll.toDouble() / salaryCap.toDouble()) * 100.0).roundToLong().toInt()
            val taxUtilPct = ((payroll.toDouble() / taxThreshold.coerceAtLeast(1L).toDouble()) * 100.0).roundToLong().toInt()

            val estTax = if (overage > 0L && strictness != SalaryCapStrictness.UNRESTRICTED_MARKET) {
                kotlin.math.round(overage * taxRate).toLong().coerceAtLeast(1L)
            } else 0L

            val status = when {
                payroll > taxThreshold && strictness != SalaryCapStrictness.UNRESTRICTED_MARKET ->
                    CapComplianceStatus.OVER_LUXURY_TAX
                payroll > salaryCap ->
                    CapComplianceStatus.OVER_CAP
                payroll >= approachingFloor ->
                    CapComplianceStatus.APPROACHING_LIMIT
                else ->
                    CapComplianceStatus.UNDER_CAP
            }

            TeamCapUtilization(
                franchise = team,
                payrollMillions = payroll,
                salaryCapMillions = salaryCap,
                luxuryTaxThresholdMillions = taxThreshold,
                capSpaceMillions = space,
                overageMillions = overage,
                utilizationPct = utilPct,
                taxUtilizationPct = taxUtilPct,
                estimatedTaxMillions = estTax,
                status = status,
                strictness = strictness
            )
        }.sortedWith(
            compareByDescending<TeamCapUtilization> { it.payrollMillions }
                .thenBy { it.franchise.teamFullName }
        )

        val highestPayroll = entries.maxOfOrNull { it.payrollMillions } ?: salaryCap
        val maxScale = maxOf(
            (taxThreshold * 1.12).roundToLong(),
            (highestPayroll * 1.10).roundToLong(),
            salaryCap + 20L
        )

        return LeagueCapDashboardSnapshot(
            salaryCapMillions = salaryCap,
            luxuryTaxThresholdMillions = taxThreshold,
            strictness = strictness,
            teams = entries,
            totalPayrollMillions = entries.sumOf { it.payrollMillions },
            totalCapSpaceMillions = entries.sumOf { it.capSpaceMillions },
            totalEstimatedTaxPoolMillions = entries.sumOf { it.estimatedTaxMillions },
            exceedingCount = entries.count { it.status.isExceedingLimit },
            approachingCount = entries.count { it.status == CapComplianceStatus.APPROACHING_LIMIT },
            underCapCount = entries.count { it.status == CapComplianceStatus.UNDER_CAP },
            maxChartScaleMillions = maxScale
        )
    }
}
