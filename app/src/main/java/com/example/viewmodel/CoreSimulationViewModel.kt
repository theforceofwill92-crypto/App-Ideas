package com.example.viewmodel

import androidx.lifecycle.ViewModel
import com.example.data.InitialLeagueData
import com.example.model.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.random.Random

data class LaborTriggerEvaluationResult(
    val triggeredEvent: LaborUnionTriggerEvent?,
    val updatedUnionAgreement: LaborUnionAgreement,
    val headlines: List<String>,
    val negotiationOverlay: LaborNegotiationOverlaySession? = null
)

class CoreSimulationViewModel : ViewModel() {

    private val _simulationState = MutableStateFlow(CoreSimulationState())
    val simulationState: StateFlow<CoreSimulationState> = _simulationState.asStateFlow()

    private val _standaloneLeagueState = MutableStateFlow(LeagueUiState())
    val standaloneLeagueState: StateFlow<LeagueUiState> = _standaloneLeagueState.asStateFlow()

    private val _laborUnionEvents = MutableSharedFlow<LaborUnionTriggerEvent>(
        replay = 0,
        extraBufferCapacity = 16
    )
    val laborUnionEvents: SharedFlow<LaborUnionTriggerEvent> = _laborUnionEvents.asSharedFlow()

    private val _seasonProgressionEvents = MutableSharedFlow<SeasonProgressionEvent>(
        replay = 0,
        extraBufferCapacity = 16
    )
    val seasonProgressionEvents: SharedFlow<SeasonProgressionEvent> = _seasonProgressionEvents.asSharedFlow()

    private val _dashboardNotifications = MutableSharedFlow<DashboardSnackbarEvent>(
        replay = 0,
        extraBufferCapacity = 32
    )
    val dashboardNotifications: SharedFlow<DashboardSnackbarEvent> = _dashboardNotifications.asSharedFlow()

    private val _dashboardTrends = MutableStateFlow<List<DashboardTrendPoint>>(emptyList())
    val dashboardTrends: StateFlow<List<DashboardTrendPoint>> = _dashboardTrends.asStateFlow()

    private val reachedFinancialMilestones = mutableSetOf<String>()
    private val emittedLaborTriggerIds = mutableSetOf<String>()
    private var wasLowCashWarningActive: Boolean = false

    fun clearNotificationTracking() {
        reachedFinancialMilestones.clear()
        emittedLaborTriggerIds.clear()
        wasLowCashWarningActive = false
        _dashboardTrends.value = emptyList()
        _simulationState.update {
            it.copy(
                trendBaselineValuationMillions = 420L,
                dashboardTrends = emptyList()
            )
        }
    }

    fun computeFanSentimentMetrics(franchises: List<Franchise>): Triple<Int, Int, Int> {
        val avgMorale = if (franchises.isNotEmpty()) franchises.map { it.fanMorale }.average().roundToInt() else 75
        val avgLoyalty = if (franchises.isNotEmpty()) franchises.map { it.fanLoyalty }.average().roundToInt() else 75
        val composite = ((avgMorale * 0.55) + (avgLoyalty * 0.45)).roundToInt().coerceIn(0, 100)
        return Triple(composite, avgMorale, avgLoyalty)
    }

    fun computeExecutiveTrendMetrics(state: LeagueUiState): Triple<Long, Double, Int> {
        val exclusivityFactor = if (state.activeBroadcast.hasExclusivity) {
            1.0
        } else {
            ((100 - state.activeBroadcast.exclusivityLostPenaltyPct.coerceIn(0, 50)) / 100.0)
        }
        val weeklyRevenueM = if (state.unionAgreement.isLockoutActive) {
            0L
        } else {
            state.lastRevenueBreakdown?.grossLeagueRevenueMillions?.coerceAtLeast(1L)
                ?: (((state.activeBroadcast.annualPayoutMillions / 16.0) * exclusivityFactor * 0.15) +
                    (state.franchises.sumOf { it.localSponsorRevenueMillions + it.stadium.namingRightsRevenue } / 16.0 * 0.15))
                    .roundToLong()
                    .coerceAtLeast(4L)
        }
        val (sentiment, _, _) = computeFanSentimentMetrics(state.franchises)
        val rawRating = (state.activeBroadcast.reachMultiplier * 2.35) +
            (state.totalLeagueFanbaseMillions * 0.08) +
            ((sentiment - 68) * 0.025) -
            (if (!state.activeBroadcast.hasExclusivity) 0.9 else 0.0) -
            (if (state.unionAgreement.isLockoutActive) 2.4 else 0.0)
        val tvRating = (Math.round(rawRating.coerceIn(0.8, 12.5) * 10.0) / 10.0)
        val playerSatisfactionPct = state.unionAgreement.unionSatisfaction.coerceIn(5, 100)
        return Triple(weeklyRevenueM, tvRating, playerSatisfactionPct)
    }

    fun seedDashboardTrendsIfNeeded(state: LeagueUiState): List<DashboardTrendPoint> {
        if (state.dashboardTrends.isNotEmpty()) {
            val baseVal = state.dashboardTrends.first().leagueValuationMillions.coerceAtLeast(100L)
            _simulationState.update {
                it.copy(
                    trendBaselineValuationMillions = baseVal,
                    dashboardTrends = state.dashboardTrends
                )
            }
            _dashboardTrends.value = state.dashboardTrends
            return state.dashboardTrends
        }

        val (currentSentiment, currentMorale, currentLoyalty) = computeFanSentimentMetrics(state.franchises)
        val (currentRevM, currentTvRating, currentPlayerSat) = computeExecutiveTrendMetrics(state)
        val snapshots = state.financialSnapshots
        val seeded: List<DashboardTrendPoint>
        val baselineVal: Long

        if (snapshots.size >= 2) {
            baselineVal = snapshots.first().valuation.toLong().coerceAtLeast(100L)
            val lastIdx = snapshots.size - 1
            seeded = snapshots.mapIndexed { idx, snap ->
                val isLast = idx == lastIdx
                val valM = if (isLast) state.leagueValuationMillions else snap.valuation.toLong().coerceAtLeast(100L)
                val cashM = if (isLast) state.cashReservesMillions else snap.cashReserves.toLong().coerceAtLeast(0L)
                val growthPct = ((valM - baselineVal).toFloat() / baselineVal.toFloat()) * 100f
                val stepBack = lastIdx - idx
                val pointSentiment = if (isLast) {
                    currentSentiment
                } else {
                    (currentSentiment - (stepBack * 2)).coerceIn(30, 99)
                }
                val pointMorale = if (isLast) currentMorale else (currentMorale - (stepBack * 2)).coerceIn(30, 99)
                val pointLoyalty = if (isLast) currentLoyalty else (currentLoyalty - stepBack).coerceIn(30, 99)
                val pointRev = if (isLast) currentRevM else snap.totalRevenue.roundToLong().coerceAtLeast(2L)
                val pointTv = if (isLast) currentTvRating else (Math.round((currentTvRating - stepBack * 0.12).coerceIn(1.2, 12.5) * 10.0) / 10.0)
                val pointPlayerSat = if (isLast) currentPlayerSat else (currentPlayerSat - stepBack).coerceIn(20, 99)
                DashboardTrendPoint(
                    id = "seed_${state.currentYear}_${idx}_${snap.weekNumber}",
                    periodLabel = snap.periodLabel,
                    seasonYear = state.currentYear,
                    weekNumber = snap.weekNumber,
                    leagueValuationMillions = valM,
                    cashReservesMillions = cashM,
                    financialGrowthPct = growthPct,
                    fanSentimentPct = pointSentiment,
                    avgMoralePct = pointMorale,
                    avgLoyaltyPct = pointLoyalty,
                    totalFanbaseMillions = state.totalLeagueFanbaseMillions,
                    leagueRevenueMillions = pointRev,
                    tvBroadcastRating = pointTv,
                    playerSatisfactionPct = pointPlayerSat
                )
            }.takeLast(24)
        } else {
            baselineVal = state.leagueValuationMillions.coerceAtLeast(100L)
            seeded = listOf(
                DashboardTrendPoint(
                    id = "seed_${state.currentYear}_w${state.currentWeek}",
                    periodLabel = "W${state.currentWeek}",
                    seasonYear = state.currentYear,
                    weekNumber = state.currentWeek,
                    leagueValuationMillions = state.leagueValuationMillions,
                    cashReservesMillions = state.cashReservesMillions,
                    financialGrowthPct = 0f,
                    fanSentimentPct = currentSentiment,
                    avgMoralePct = currentMorale,
                    avgLoyaltyPct = currentLoyalty,
                    totalFanbaseMillions = state.totalLeagueFanbaseMillions,
                    leagueRevenueMillions = currentRevM,
                    tvBroadcastRating = currentTvRating,
                    playerSatisfactionPct = currentPlayerSat
                )
            )
        }

        _simulationState.update {
            it.copy(
                trendBaselineValuationMillions = baselineVal,
                dashboardTrends = seeded
            )
        }
        _dashboardTrends.value = seeded
        return seeded
    }

    fun appendDashboardTrendPoint(
        state: LeagueUiState,
        periodLabel: String,
        eventTag: String = periodLabel
    ): List<DashboardTrendPoint> {
        val currentSeries = state.dashboardTrends.ifEmpty {
            _simulationState.value.dashboardTrends.ifEmpty { seedDashboardTrendsIfNeeded(state) }
        }
        val baselineVal = (_simulationState.value.trendBaselineValuationMillions.takeIf { it > 0L }
            ?: currentSeries.firstOrNull()?.leagueValuationMillions
            ?: state.leagueValuationMillions).coerceAtLeast(100L)
        val (sentiment, morale, loyalty) = computeFanSentimentMetrics(state.franchises)
        val (revMillions, tvRating, playerSat) = computeExecutiveTrendMetrics(state)
        val growthPct = ((state.leagueValuationMillions - baselineVal).toFloat() / baselineVal.toFloat()) * 100f
        val newPoint = DashboardTrendPoint(
            id = "trend_${state.currentYear}_w${state.currentWeek}_${eventTag}_${currentSeries.size}",
            periodLabel = periodLabel,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            leagueValuationMillions = state.leagueValuationMillions,
            cashReservesMillions = state.cashReservesMillions,
            financialGrowthPct = growthPct,
            fanSentimentPct = sentiment,
            avgMoralePct = morale,
            avgLoyaltyPct = loyalty,
            totalFanbaseMillions = state.totalLeagueFanbaseMillions,
            leagueRevenueMillions = revMillions,
            tvBroadcastRating = tvRating,
            playerSatisfactionPct = playerSat
        )
        val updated = (currentSeries + newPoint).takeLast(24)
        _simulationState.update {
            it.copy(
                trendBaselineValuationMillions = baselineVal,
                dashboardTrends = updated
            )
        }
        _dashboardTrends.value = updated
        return updated
    }

    fun emitDashboardSnackbar(event: DashboardSnackbarEvent) {
        _dashboardNotifications.tryEmit(event)
    }

    fun evaluateFinancialMilestonesAndEmit(
        previousValuation: Long,
        newValuation: Long,
        previousCash: Long,
        newCash: Long
    ) {
        val cashMilestones = listOf(150L, 250L, 500L, 1000L)
        cashMilestones.lastOrNull { threshold ->
            previousCash < threshold &&
                newCash >= threshold &&
                reachedFinancialMilestones.add("cash_$threshold")
        }?.let { threshold ->
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "milestone_cash_$threshold",
                    type = DashboardAlertType.FINANCIAL_MILESTONE,
                    severity = DashboardAlertSeverity.MILESTONE,
                    message = "Treasury Milestone: Bank balance crossed \$${threshold}M (\$$newCash M)!",
                    actionLabel = "Finances",
                    targetRoute = DashboardSnackbarRoute.FINANCES
                )
            )
        }

        val valuationMilestones = listOf(500L, 750L, 1000L, 1500L, 2000L, 3000L, 5000L)
        valuationMilestones.lastOrNull { threshold ->
            previousValuation < threshold &&
                newValuation >= threshold &&
                reachedFinancialMilestones.add("val_$threshold")
        }?.let { threshold ->
            val label = if (threshold >= 1000L) {
                val billions = threshold / 1000.0
                if (threshold % 1000L == 0L) "\$${threshold / 1000}B" else "\$${billions}B"
            } else {
                "\$${threshold}M"
            }
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "milestone_val_$threshold",
                    type = DashboardAlertType.FINANCIAL_MILESTONE,
                    severity = DashboardAlertSeverity.MILESTONE,
                    message = "Financial Milestone: League valuation surpassed $label (\$$newValuation M)!",
                    actionLabel = "Finances",
                    targetRoute = DashboardSnackbarRoute.FINANCES
                )
            )
        }

        if (newCash < 15L && !wasLowCashWarningActive) {
            wasLowCashWarningActive = true
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "alert_low_cash_$newCash",
                    type = DashboardAlertType.FINANCIAL_MILESTONE,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Treasury Alert: League cash reserves fell to \$${newCash}M!",
                    actionLabel = "Finances",
                    targetRoute = DashboardSnackbarRoute.FINANCES
                )
            )
        } else if (newCash >= 25L) {
            wasLowCashWarningActive = false
        }
    }

    fun syncFromLeagueState(state: LeagueUiState) {
        _standaloneLeagueState.value = state
        val resolvedTrends = if (state.dashboardTrends.isNotEmpty()) {
            state.dashboardTrends
        } else if (_dashboardTrends.value.isNotEmpty()) {
            _dashboardTrends.value
        } else {
            seedDashboardTrendsIfNeeded(state)
        }
        _simulationState.update {
            it.copy(
                currentYear = state.currentYear,
                currentWeek = state.currentWeek,
                totalWeeks = state.totalWeeks,
                seasonPhase = state.seasonPhase,
                isSimulationRunning = state.isSimulationRunning,
                financialSnapshots = state.financialSnapshots,
                lastRevenueBreakdown = state.lastRevenueBreakdown ?: it.lastRevenueBreakdown,
                activeLaborTrigger = state.activeLaborTrigger,
                activeLaborNegotiationOverlay = state.activeLaborNegotiationOverlay,
                laborTriggerHistory = state.laborTriggerHistory.ifEmpty { it.laborTriggerHistory },
                dashboardTrends = resolvedTrends
            )
        }
        _dashboardTrends.value = resolvedTrends
    }

    fun seedStandaloneLeagueState(state: LeagueUiState) {
        syncFromLeagueState(state)
    }

    fun simulateStandaloneWeek(): LeagueUiState {
        val next = advanceWeek(_standaloneLeagueState.value)
        _standaloneLeagueState.value = next
        return next
    }

    fun buildDefaultFinancialSnapshots(
        currentWeek: Int,
        broadcastAnnual: Long,
        totalSponsorsAnnual: Long,
        currentCash: Long,
        currentValuation: Long
    ): List<FinancialSnapshot> = LeagueSimulationEngine.generateDefaultFinancialSnapshots(
        currentWeek = currentWeek,
        broadcastAnnual = broadcastAnnual,
        totalSponsorsAnnual = totalSponsorsAnnual,
        currentCash = currentCash,
        currentValuation = currentValuation
    )

    fun calculateWeeklyRevenue(
        state: LeagueUiState,
        franchises: List<Franchise>,
        rivalryTicketBonusMillions: Double,
        fanGrowthBonusPct: Double,
        facilityValuationGainMillions: Long,
        specialEventBonusMillions: Double = 0.0,
        tvPayoutDeductionMillions: Double = 0.0
    ): WeeklyRevenueBreakdown {
        val committeeTvBonus = RuleCommitteeEngine.computeSimulationModifiers(
            ruleBook = state.ruleBook,
            sportType = state.sportType,
            state = state.ruleCommitteeState
        ).annualTvInventoryBonusMillions
        val breakdown = LeagueSimulationEngine.calculateWeeklyRevenue(
            seasonYear = state.currentYear,
            week = state.currentWeek,
            franchises = franchises,
            activeBroadcast = state.activeBroadcast,
            unionAgreement = state.unionAgreement,
            campaigns = state.campaigns,
            rivalryTicketBonusMillions = rivalryTicketBonusMillions,
            fanGrowthBonusPct = fanGrowthBonusPct,
            facilityValuationGainMillions = facilityValuationGainMillions,
            specialEventBonusMillions = specialEventBonusMillions,
            leagueSponsors = state.leagueSponsors,
            ticketConcessionCapActive = state.prDamageControlState.ticketConcessionCapActiveThisSeason,
            broadcastDeals = state.broadcastDeals,
            tvPayoutDeductionMillions = tvPayoutDeductionMillions,
            merchRevenueBoostPct = state.endorsementCrisis.merchRevenueBoostPct,
            luxuryBoxRevenueMultiplier = ExtendedNettingCrisisEngine.luxuryBoxRevenueMultiplier(state.ruleBook),
            committeeTvBonusMillions = committeeTvBonus
        )
        val newCash = (state.cashReservesMillions + breakdown.netCashFlowMillions).coerceAtLeast(-500L)
        val newValuation = (state.leagueValuationMillions + breakdown.valuationDeltaMillions).coerceAtLeast(100L)
        return breakdown.copy(
            snapshot = breakdown.snapshot.copy(
                cashReserves = newCash.toFloat(),
                valuation = newValuation.toFloat()
            )
        )
    }

    fun evaluateLaborUnionTriggers(
        state: LeagueUiState,
        revenueBreakdown: WeeklyRevenueBreakdown? = null,
        justRolledSeason: Boolean = false
    ): LaborTriggerEvaluationResult {
        var union = state.unionAgreement
        val year = state.currentYear
        val week = state.currentWeek
        val history = _simulationState.value.laborTriggerHistory
        val headlines = mutableListOf<String>()

        fun alreadyTriggeredRecently(type: LaborTriggerType, minWeekGap: Int = 4): Boolean =
            history.any {
                it.type == type &&
                    it.seasonYear == year &&
                    kotlin.math.abs(it.week - week) < minWeekGap
            }

        var candidateEvent: LaborUnionTriggerEvent? = null

        // 0. Active Owner Lockout suspending operations
        if (union.isLockoutActive && !alreadyTriggeredRecently(LaborTriggerType.LOCKOUT_ACTIVE, minWeekGap = 2)) {
            candidateEvent = LaborUnionTriggerEvent(
                id = "labor_${year}_w${week}_lockout",
                type = LaborTriggerType.LOCKOUT_ACTIVE,
                severity = LaborTriggerSeverity.CRITICAL,
                title = "LEAGUE LOCKOUT ACTIVE — GAMES SUSPENDED",
                description = "CBA negotiations collapsed and owners locked out the Players Association (${union.lockoutWeeksLost} week(s) lost). Weekly broadcasts and ticket gates are frozen until a new accord passes.",
                recommendedAction = "Ratify a compromise CBA raising the salary cap or roster rules to lift the lockout immediately.",
                seasonYear = year,
                week = week,
                strikeRiskSnapshot = union.strikeRisk,
                cbaYearsRemainingSnapshot = union.cbaYearsRemaining,
                autoPromptNegotiation = true
            )
        }
        // 1. Imminent work stoppage (Strike Risk >= 75%)
        else if (union.strikeRisk >= 75 && !alreadyTriggeredRecently(LaborTriggerType.WORK_STOPPAGE_ALERT, minWeekGap = 3)) {
            candidateEvent = LaborUnionTriggerEvent(
                id = "labor_${year}_w${week}_stoppage",
                type = LaborTriggerType.WORK_STOPPAGE_ALERT,
                severity = LaborTriggerSeverity.CRITICAL,
                title = "IMMINENT WORK STOPPAGE (${union.strikeRisk}% Strike Risk)",
                description = "Players Association executive committee authorized a walkout vote. Gate revenues are taking a 30% confidence hit until concessions or a summit occur.",
                recommendedAction = "Open Labor Union Negotiations to deploy an emergency grant, convene a summit, or ratify a revised CBA.",
                seasonYear = year,
                week = week,
                strikeRiskSnapshot = union.strikeRisk,
                cbaYearsRemainingSnapshot = union.cbaYearsRemaining,
                autoPromptNegotiation = true
            )
        }
        // 2. Expired CBA (0 years remaining)
        else if (union.cbaYearsRemaining <= 0 && !alreadyTriggeredRecently(LaborTriggerType.CBA_EXPIRED, minWeekGap = 5)) {
            if (justRolledSeason) {
                val escalatedRisk = (union.strikeRisk + 12).coerceAtMost(95)
                val reducedSat = (union.unionSatisfaction - 8).coerceAtLeast(20)
                val triggersLockout = escalatedRisk >= 60
                union = union.copy(
                    strikeRisk = escalatedRisk,
                    unionSatisfaction = reducedSat,
                    isLockoutActive = union.isLockoutActive || triggersLockout,
                    lastLockoutSeasonYear = if (triggersLockout) year else union.lastLockoutSeasonYear
                )
            }
            candidateEvent = LaborUnionTriggerEvent(
                id = "labor_${year}_w${week}_cba_expired",
                type = LaborTriggerType.CBA_EXPIRED,
                severity = LaborTriggerSeverity.CRITICAL,
                title = if (union.isLockoutActive) "CBA EXPIRED — LOCKOUT ENFORCED" else "CBA EXPIRED — MANDATORY UNION NEGOTIATIONS",
                description = "The Collective Bargaining Agreement has expired (0 years remaining). Players refuse to play under old cap & roster terms as strike risk hits ${union.strikeRisk}%.",
                recommendedAction = "Submit and ratify a new 5-year CBA with Salary Cap & Roster Rules concessions to prevent prolonged lockout.",
                seasonYear = year,
                week = week,
                strikeRiskSnapshot = union.strikeRisk,
                cbaYearsRemainingSnapshot = union.cbaYearsRemaining,
                autoPromptNegotiation = true
            )
        }
        // 3. Critical strike risk escalation (>= 55% or satisfaction <= 45%)
        else if ((union.strikeRisk >= 55 || union.unionSatisfaction <= 45) &&
            !alreadyTriggeredRecently(LaborTriggerType.STRIKE_THREAT_CRITICAL, minWeekGap = 4)
        ) {
            candidateEvent = LaborUnionTriggerEvent(
                id = "labor_${year}_w${week}_strike_critical",
                type = LaborTriggerType.STRIKE_THREAT_CRITICAL,
                severity = LaborTriggerSeverity.CRITICAL,
                title = "UNION STRIKE THREAT ESCALATING (${union.strikeRisk}%)",
                description = "Player satisfaction has dropped to ${union.unionSatisfaction}% under current cap and welfare terms. Union reps demand immediate table talks.",
                recommendedAction = "Address player welfare, revenue split, or travel terms inside Labor Union Management.",
                seasonYear = year,
                week = week,
                strikeRiskSnapshot = union.strikeRisk,
                cbaYearsRemainingSnapshot = union.cbaYearsRemaining,
                autoPromptNegotiation = true
            )
        }
        // 4. CBA Expiring Soon (1 year remaining — generates Labor Dispute demanding Salary Cap or Roster Rules changes)
        else if (union.cbaYearsRemaining == 1 &&
            (justRolledSeason || week == 1 || week == 10 || week == 14) &&
            !alreadyTriggeredRecently(LaborTriggerType.CBA_EXPIRING_SOON, minWeekGap = 6)
        ) {
            candidateEvent = LaborUnionTriggerEvent(
                id = "labor_${year}_w${week}_cba_expiring",
                type = LaborTriggerType.CBA_EXPIRING_SOON,
                severity = LaborTriggerSeverity.WARNING,
                title = "LABOR DISPUTE: CBA EXPIRING — CAP & ROSTER DEMANDS",
                description = "Only 1 season remains on the CBA expiration timer. Players demand a higher Salary Cap (+\$12M) and Expanded 18-Man Roster slots—failing to reach a deal risks a lockout.",
                recommendedAction = "Negotiate Salary Cap & Roster Rules concessions or ratify a new 5-year CBA before expiration.",
                seasonYear = year,
                week = week,
                strikeRiskSnapshot = union.strikeRisk,
                cbaYearsRemainingSnapshot = union.cbaYearsRemaining,
                autoPromptNegotiation = true
            )
        }
        // 5. Revenue share imbalance during strong league earnings or Hard Cap restriction
        else if (union.playerRevenueSharePct < 49 &&
            ((revenueBreakdown?.grossLeagueRevenueMillions ?: 0L) >= 18L || union.salaryCapType == SalaryCapType.HARD_CAP) &&
            !alreadyTriggeredRecently(LaborTriggerType.REVENUE_SHARE_DISPUTE, minWeekGap = 6)
        ) {
            candidateEvent = LaborUnionTriggerEvent(
                id = "labor_${year}_w${week}_rev_share",
                type = LaborTriggerType.REVENUE_SHARE_DISPUTE,
                severity = LaborTriggerSeverity.WARNING,
                title = "PLAYERS UNION DEMANDS REVENUE SPLIT REVIEW",
                description = "With league revenues surging and player share at ${union.playerRevenueSharePct}%, union reps filed a formal CBA revenue-split grievance.",
                recommendedAction = "Open CBA Negotiations to adjust player revenue share or expand welfare benefits.",
                seasonYear = year,
                week = week,
                strikeRiskSnapshot = union.strikeRisk,
                cbaYearsRemainingSnapshot = union.cbaYearsRemaining,
                autoPromptNegotiation = false
            )
        }
        // 6. Travel & Safety Grievance with international expansion or missing flight/B2B protections
        else {
            val hasInternational = state.franchises.any { it.conference.isContinentalInternational }
            val missingTravelSafety = !union.mandatoryPrivateCharterFlights || !union.maxBackToBackGamesLimit
            if ((hasInternational && missingTravelSafety) &&
                !alreadyTriggeredRecently(LaborTriggerType.TRAVEL_SAFETY_GRIEVANCE, minWeekGap = 7)
            ) {
                candidateEvent = LaborUnionTriggerEvent(
                    id = "labor_${year}_w${week}_travel_safety",
                    type = LaborTriggerType.TRAVEL_SAFETY_GRIEVANCE,
                    severity = LaborTriggerSeverity.WARNING,
                    title = "INTERNATIONAL TRAVEL & SAFETY GRIEVANCE",
                    description = "Intercontinental expansion travel without mandatory private charters or back-to-back limits triggered a formal union safety notice.",
                    recommendedAction = "Enable Charter Flights & Back-to-Back Caps in the Labor Union Summit.",
                    seasonYear = year,
                    week = week,
                    strikeRiskSnapshot = union.strikeRisk,
                    cbaYearsRemainingSnapshot = union.cbaYearsRemaining,
                    autoPromptNegotiation = false
                )
            }
        }

        var overlaySession: LaborNegotiationOverlaySession? = null
        if (candidateEvent == null && state.seasonPhase == SeasonPhase.REGULAR_SEASON) {
            val disputeRoll = LaborDisputeEngine.maybeGenerateRandomContractDispute(
                state = state.copy(unionAgreement = union),
                triggerHistory = _simulationState.value.laborTriggerHistory
            )
            if (disputeRoll != null) {
                candidateEvent = disputeRoll.trigger
                overlaySession = disputeRoll.overlaySession
            }
        }

        if (candidateEvent != null) {
            headlines.add("LABOR TRIGGER [${candidateEvent.severity.label}]: ${candidateEvent.title}")
            if (candidateEvent.autoPromptNegotiation && overlaySession == null) {
                overlaySession = buildLaborNegotiationOverlay(candidateEvent, state.copy(unionAgreement = union))
            }
            _simulationState.update { sim ->
                sim.copy(
                    activeLaborTrigger = candidateEvent,
                    activeLaborNegotiationOverlay = overlaySession ?: sim.activeLaborNegotiationOverlay,
                    laborTriggerHistory = (listOf(candidateEvent) + sim.laborTriggerHistory).take(30)
                )
            }
            _laborUnionEvents.tryEmit(candidateEvent)
            if (emittedLaborTriggerIds.add(candidateEvent.id)) {
                val snackbarSeverity = when (candidateEvent.severity) {
                    LaborTriggerSeverity.CRITICAL -> DashboardAlertSeverity.CRITICAL
                    LaborTriggerSeverity.WARNING -> DashboardAlertSeverity.WARNING
                    LaborTriggerSeverity.INFO -> DashboardAlertSeverity.INFO
                }
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_${candidateEvent.id}",
                        type = DashboardAlertType.LABOR_DISPUTE,
                        severity = snackbarSeverity,
                        message = "Labor Dispute: ${candidateEvent.title}",
                        actionLabel = "Resolve",
                        targetRoute = DashboardSnackbarRoute.LABOR_UNION
                    )
                )
            }
        }

        return LaborTriggerEvaluationResult(
            triggeredEvent = candidateEvent,
            updatedUnionAgreement = union,
            headlines = headlines,
            negotiationOverlay = overlaySession
        )
    }

    fun triggerRandomContractDispute(
        state: LeagueUiState,
        seed: Long? = null
    ): LaborDisputeEngine.RandomDisputeRoll {
        val roll = LaborDisputeEngine.maybeGenerateRandomContractDispute(
            state = state,
            triggerHistory = _simulationState.value.laborTriggerHistory,
            seed = seed,
            forceTrigger = true
        ) ?: run {
            val fallbackTrigger = LaborUnionTriggerEvent(
                id = "dispute_fallback_${state.currentYear}_w${state.currentWeek}",
                type = LaborTriggerType.CONTRACT_DISPUTE_RANDOM,
                severity = LaborTriggerSeverity.WARNING,
                title = "NBPA Contract Grievance Escalates",
                description = "Union representatives requested an expedited review of roster compensation terms.",
                recommendedAction = "Negotiate",
                seasonYear = state.currentYear,
                week = state.currentWeek,
                strikeRiskSnapshot = state.unionAgreement.strikeRisk,
                cbaYearsRemainingSnapshot = state.unionAgreement.cbaYearsRemaining
            )
            LaborDisputeEngine.RandomDisputeRoll(
                trigger = fallbackTrigger,
                overlaySession = buildLaborNegotiationOverlay(fallbackTrigger.copy(type = LaborTriggerType.STRIKE_THREAT_CRITICAL), state)
            )
        }
        _simulationState.update { sim ->
            sim.copy(
                activeLaborTrigger = roll.trigger,
                activeLaborNegotiationOverlay = roll.overlaySession,
                laborTriggerHistory = (listOf(roll.trigger) + sim.laborTriggerHistory).take(30)
            )
        }
        _laborUnionEvents.tryEmit(roll.trigger)
        if (emittedLaborTriggerIds.add(roll.trigger.id)) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_${roll.trigger.id}",
                    type = DashboardAlertType.LABOR_DISPUTE,
                    severity = when (roll.trigger.severity) {
                        LaborTriggerSeverity.CRITICAL -> DashboardAlertSeverity.CRITICAL
                        LaborTriggerSeverity.WARNING -> DashboardAlertSeverity.WARNING
                        LaborTriggerSeverity.INFO -> DashboardAlertSeverity.INFO
                    },
                    message = "Contract Dispute: ${roll.trigger.title}",
                    actionLabel = "Negotiate",
                    targetRoute = DashboardSnackbarRoute.LABOR_UNION
                )
            )
        }
        return roll
    }

    fun acknowledgeLaborTrigger() {
        _simulationState.update { it.copy(activeLaborTrigger = null) }
        _standaloneLeagueState.update { it.copy(activeLaborTrigger = null) }
    }

    fun dismissLaborNegotiationOverlay() {
        _simulationState.update { it.copy(activeLaborNegotiationOverlay = null) }
        _standaloneLeagueState.update { it.copy(activeLaborNegotiationOverlay = null) }
    }

    fun buildLaborNegotiationOverlay(
        trigger: LaborUnionTriggerEvent?,
        state: LeagueUiState
    ): LaborNegotiationOverlaySession {
        if (trigger?.type == LaborTriggerType.CONTRACT_DISPUTE_RANDOM) {
            val generated = LaborDisputeEngine.maybeGenerateRandomContractDispute(
                state = state,
                triggerHistory = emptyList(),
                seed = trigger.id.hashCode().toLong(),
                forceTrigger = true
            )
            if (generated != null) {
                return generated.overlaySession.copy(
                    id = "overlay_${trigger.id}",
                    headline = trigger.title,
                    subheadline = trigger.description
                )
            }
        }
        val avgTeamMorale = if (state.franchises.isNotEmpty()) state.franchises.map { it.teamMorale }.average().toInt() else 78
        val avgMorale = if (state.franchises.isNotEmpty()) state.franchises.map { it.fanMorale }.average() else 75.0
        val avgLoyalty = if (state.franchises.isNotEmpty()) state.franchises.map { it.fanLoyalty }.average() else 75.0
        val fanSentimentPct = ((avgMorale * 0.55) + (avgLoyalty * 0.45)).toInt().coerceIn(0, 100)
        val triggerType = trigger?.type ?: when {
            state.unionAgreement.isLockoutActive -> LaborTriggerType.LOCKOUT_ACTIVE
            state.unionAgreement.cbaYearsRemaining <= 0 -> LaborTriggerType.CBA_EXPIRED
            state.unionAgreement.strikeRisk >= 55 -> LaborTriggerType.STRIKE_THREAT_CRITICAL
            state.unionAgreement.playerRevenueSharePct < 49 -> LaborTriggerType.REVENUE_SHARE_DISPUTE
            !state.unionAgreement.mandatoryPrivateCharterFlights || !state.unionAgreement.maxBackToBackGamesLimit ->
                LaborTriggerType.TRAVEL_SAFETY_GRIEVANCE
            else -> LaborTriggerType.CBA_EXPIRING_SOON
        }
        val severity = trigger?.severity ?: when {
            state.unionAgreement.isLockoutActive || state.unionAgreement.strikeRisk >= 55 || state.unionAgreement.cbaYearsRemaining <= 0 -> LaborTriggerSeverity.CRITICAL
            state.unionAgreement.strikeRisk >= 35 || state.unionAgreement.cbaYearsRemaining <= 1 -> LaborTriggerSeverity.WARNING
            else -> LaborTriggerSeverity.INFO
        }

        val (repName, repTitle, repQuote) = when (triggerType) {
            LaborTriggerType.CONTRACT_DISPUTE_RANDOM -> Triple(
                "Marcus Vance",
                "PA Bargaining Committee",
                "Players demand fair cap growth and wage structure predictability to keep team locker-room morale steady."
            )
            LaborTriggerType.LOCKOUT_ACTIVE -> Triple(
                "Marcus Vance & Devon Brooks",
                "PA Emergency Bargaining Committee",
                "Arenas are dark and broadcasts are suspended. Lift the lockout by conceding salary cap room and expanded roster slots."
            )
            LaborTriggerType.WORK_STOPPAGE_ALERT,
            LaborTriggerType.STRIKE_THREAT_CRITICAL -> Triple(
                "Marcus Vance",
                "PA Executive Director",
                "Our locker rooms are unified. Without meaningful relief on welfare or revenue share, players are prepared to withhold services."
            )
            LaborTriggerType.CBA_EXPIRED,
            LaborTriggerType.CBA_EXPIRING_SOON -> Triple(
                "Devon Brooks",
                "Lead CBA Counsel",
                "With the CBA clock ticking down, players demand higher salary cap room and expanded 18-man rosters. Refuse and we risk a full lockout."
            )
            LaborTriggerType.REVENUE_SHARE_DISPUTE -> Triple(
                "Devon Brooks",
                "Lead CBA Counsel",
                "Media rights and gate receipts jumped this season—players expect their share of gross league revenue to reflect that growth."
            )
            LaborTriggerType.TRAVEL_SAFETY_GRIEVANCE -> Triple(
                "Elena Rostova",
                "Player Health & Travel Chair",
                "Cross-continental scheduling without private charters and back-to-back limits is burning out stars and risking injuries."
            )
        }

        val headline = trigger?.title ?: when (triggerType) {
            LaborTriggerType.CONTRACT_DISPUTE_RANDOM -> "PA CONTRACT DISPUTE — SALARY STRUCTURE TALKS"
            LaborTriggerType.LOCKOUT_ACTIVE -> "LEAGUE LOCKOUT CRISIS — EMERGENCY ACCORD"
            LaborTriggerType.CBA_EXPIRED -> "CBA TABLE DEADLOCK — RENEWAL DECISION"
            LaborTriggerType.WORK_STOPPAGE_ALERT -> "IMMINENT WORK STOPPAGE SHOWDOWN"
            LaborTriggerType.STRIKE_THREAT_CRITICAL -> "STRIKE CRISIS BARGAINING FLASHPOINT"
            LaborTriggerType.REVENUE_SHARE_DISPUTE -> "REVENUE SPLIT COUNTER-PROPOSAL"
            LaborTriggerType.TRAVEL_SAFETY_GRIEVANCE -> "TRAVEL & SAFETY CHARTER ULTIMATUM"
            LaborTriggerType.CBA_EXPIRING_SOON -> "CBA EXPIRING LABOR DISPUTE — CAP & ROSTER RULES"
        }

        val subheadline = trigger?.description
            ?: "Union leadership requested an immediate Commissioner ruling on the ${state.currentYear} labor table (${state.unionAgreement.strikeRisk}% strike risk)."

        val elevatedCapMillions = (state.unionAgreement.salaryCapMillions + 12L).coerceIn(85L, 160L)
        val choices = when (triggerType) {
            LaborTriggerType.LOCKOUT_ACTIVE -> listOf(
                LaborNegotiationChoice(
                    id = "choice_end_lockout_compromise",
                    title = "Lift Lockout: +\$12M Cap (\$${elevatedCapMillions}M) & 18-Man Roster",
                    stanceTag = "END LOCKOUT • 5-YR CBA",
                    summary = "Ratify a 5-year CBA granting +\$12M salary cap room and Expanded 18-man rosters to immediately resume games.",
                    projectedCashImpactMillions = -5L,
                    projectedWeeklyNetImpactMillions = 1L,
                    projectedValuationImpactMillions = 20L,
                    projectedFanMoraleDelta = 9,
                    projectedFanLoyaltyDelta = 6,
                    projectedUnionSatisfactionDelta = 20,
                    projectedStrikeRiskDelta = -26,
                    projectedRevenueShareDeltaPct = 1,
                    projectedCbaYearsSet = 5,
                    requestedSalaryCapMillions = elevatedCapMillions,
                    requestedSalaryCapType = SalaryCapType.SOFT_CAP_LUXURY_TAX,
                    requestedRosterSizeRule = RosterSizeRule.EXPANDED_18,
                    clearsLockout = true
                ),
                LaborNegotiationChoice(
                    id = "choice_end_lockout_bridge",
                    title = "Suspend Lockout via 2-Year Binding Arbitration",
                    stanceTag = "ARBITRATION BRIDGE",
                    summary = "Reopen arenas under a 2-year CBA extension and transition straight to the custom CBA bargaining table.",
                    projectedCashImpactMillions = -2L,
                    projectedWeeklyNetImpactMillions = 0L,
                    projectedValuationImpactMillions = 8L,
                    projectedFanMoraleDelta = 5,
                    projectedFanLoyaltyDelta = 3,
                    projectedUnionSatisfactionDelta = 11,
                    projectedStrikeRiskDelta = -15,
                    projectedCbaYearsSet = 2,
                    clearsLockout = true,
                    opensCbaTableAfter = true
                ),
                LaborNegotiationChoice(
                    id = "choice_maintain_lockout",
                    title = "Hold Lockout Line & Enforce Owner Freeze",
                    stanceTag = "LOCKOUT HARDLINE",
                    summary = "Refuse cap and roster concessions—keeps arenas dark and escalates weekly financial and TV rating losses.",
                    projectedCashImpactMillions = 0L,
                    projectedWeeklyNetImpactMillions = -5L,
                    projectedValuationImpactMillions = -16L,
                    projectedFanMoraleDelta = -10,
                    projectedFanLoyaltyDelta = -6,
                    projectedUnionSatisfactionDelta = -10,
                    projectedStrikeRiskDelta = 12,
                    activatesLockoutOnReject = true
                )
            )

            LaborTriggerType.WORK_STOPPAGE_ALERT,
            LaborTriggerType.STRIKE_THREAT_CRITICAL -> listOf(
                LaborNegotiationChoice(
                    id = "choice_welfare_concession",
                    title = "Emergency Welfare Grant & Neutral Arbitration",
                    stanceTag = "PLAYER CONCESSION",
                    summary = "Inject \$6M into player health and guarantee neutral arbitration to immediately cool walkout momentum.",
                    projectedCashImpactMillions = -6L,
                    projectedWeeklyNetImpactMillions = -1L,
                    projectedValuationImpactMillions = 10L,
                    projectedFanMoraleDelta = 6,
                    projectedFanLoyaltyDelta = 4,
                    projectedUnionSatisfactionDelta = 15,
                    projectedStrikeRiskDelta = -18,
                    clearsLockout = true
                ),
                LaborNegotiationChoice(
                    id = "choice_balanced_safeguards",
                    title = "Balanced +1% Split & Charter Safeguards",
                    stanceTag = "BALANCED COMPROMISE",
                    summary = "Trade a modest +1% revenue share and travel protections for an immediate return-to-work peace pledge.",
                    projectedCashImpactMillions = -2L,
                    projectedWeeklyNetImpactMillions = -1L,
                    projectedValuationImpactMillions = 6L,
                    projectedFanMoraleDelta = 3,
                    projectedFanLoyaltyDelta = 2,
                    projectedUnionSatisfactionDelta = 10,
                    projectedStrikeRiskDelta = -12,
                    projectedRevenueShareDeltaPct = 1,
                    enactsCharterFlights = true,
                    enactsBackToBackLimit = true,
                    clearsLockout = true
                ),
                LaborNegotiationChoice(
                    id = "choice_hardline_escrow",
                    title = "Hold Cap Ceiling & Enforce Owner Escrow",
                    stanceTag = "OWNER HARDLINE",
                    summary = "Protect franchise payroll margins and retain \$4M escrow, risking severe fan backlash and lockout escalation.",
                    projectedCashImpactMillions = 4L,
                    projectedWeeklyNetImpactMillions = 1L,
                    projectedValuationImpactMillions = -14L,
                    projectedFanMoraleDelta = -9,
                    projectedFanLoyaltyDelta = -5,
                    projectedUnionSatisfactionDelta = -10,
                    projectedStrikeRiskDelta = 12,
                    activatesLockoutOnReject = true
                )
            )

            LaborTriggerType.CBA_EXPIRED,
            LaborTriggerType.CBA_EXPIRING_SOON -> listOf(
                LaborNegotiationChoice(
                    id = "choice_ratify_5yr_accord",
                    title = "Ratify 5-Yr CBA: \$${elevatedCapMillions}M Cap & 18-Man Roster",
                    stanceTag = "5-YEAR ACCORD",
                    summary = "Pay \$4M bonus, raise salary cap to \$${elevatedCapMillions}M Soft Cap, and expand active rosters to 18 slots for 5 years of labor peace.",
                    projectedCashImpactMillions = -4L,
                    projectedWeeklyNetImpactMillions = -1L,
                    projectedValuationImpactMillions = 22L,
                    projectedFanMoraleDelta = 7,
                    projectedFanLoyaltyDelta = 5,
                    projectedUnionSatisfactionDelta = 16,
                    projectedStrikeRiskDelta = -20,
                    projectedRevenueShareDeltaPct = 1,
                    projectedCbaYearsSet = 5,
                    requestedSalaryCapMillions = elevatedCapMillions,
                    requestedSalaryCapType = SalaryCapType.SOFT_CAP_LUXURY_TAX,
                    requestedRosterSizeRule = RosterSizeRule.EXPANDED_18,
                    clearsLockout = true
                ),
                LaborNegotiationChoice(
                    id = "choice_interim_bridge",
                    title = "Sign 1-Year Bridge & Open Custom CBA Table",
                    stanceTag = "INTERIM BRIDGE",
                    summary = "Authorize a \$1M good-faith bridge extension to avert a lockout while fine-tuning cap and roster sliders.",
                    projectedCashImpactMillions = -1L,
                    projectedWeeklyNetImpactMillions = 0L,
                    projectedValuationImpactMillions = 5L,
                    projectedFanMoraleDelta = 2,
                    projectedFanLoyaltyDelta = 1,
                    projectedUnionSatisfactionDelta = 6,
                    projectedStrikeRiskDelta = -8,
                    projectedCbaYearsSet = 1,
                    clearsLockout = true,
                    opensCbaTableAfter = true
                ),
                LaborNegotiationChoice(
                    id = "choice_hard_cap_offer",
                    title = "Enforce Compact 12 & Hard Cap (Risks Lockout)",
                    stanceTag = "HARDLINE STANCE",
                    summary = "Reject roster expansion and impose a strict hard cap freeze; failing to reach a deal activates an immediate lockout if impasse escalates.",
                    projectedCashImpactMillions = 3L,
                    projectedWeeklyNetImpactMillions = 2L,
                    projectedValuationImpactMillions = -12L,
                    projectedFanMoraleDelta = -8,
                    projectedFanLoyaltyDelta = -4,
                    projectedUnionSatisfactionDelta = -12,
                    projectedStrikeRiskDelta = 18,
                    requestedSalaryCapType = SalaryCapType.HARD_CAP,
                    requestedRosterSizeRule = RosterSizeRule.COMPACT_12,
                    activatesLockoutOnReject = true
                )
            )

            LaborTriggerType.REVENUE_SHARE_DISPUTE -> listOf(
                LaborNegotiationChoice(
                    id = "choice_raise_split_2pct",
                    title = "Raise Player Revenue Share (+2%)",
                    stanceTag = "REVENUE CONCESSION",
                    summary = "Share booming broadcast revenue with players, lifting fan excitement while trimming weekly league cash flow.",
                    projectedCashImpactMillions = -3L,
                    projectedWeeklyNetImpactMillions = -2L,
                    projectedValuationImpactMillions = 8L,
                    projectedFanMoraleDelta = 5,
                    projectedFanLoyaltyDelta = 3,
                    projectedUnionSatisfactionDelta = 14,
                    projectedStrikeRiskDelta = -16,
                    projectedRevenueShareDeltaPct = 2
                ),
                LaborNegotiationChoice(
                    id = "choice_transition_stipend",
                    title = "Post-Career Stipend (+1% Split Compromise)",
                    stanceTag = "TARGETED COMPROMISE",
                    summary = "Direct \$5M into player transition annuities with a +1% revenue adjustment to bridge owners and union reps.",
                    projectedCashImpactMillions = -5L,
                    projectedWeeklyNetImpactMillions = -1L,
                    projectedValuationImpactMillions = 6L,
                    projectedFanMoraleDelta = 4,
                    projectedFanLoyaltyDelta = 2,
                    projectedUnionSatisfactionDelta = 10,
                    projectedStrikeRiskDelta = -12,
                    projectedRevenueShareDeltaPct = 1
                ),
                LaborNegotiationChoice(
                    id = "choice_defend_split",
                    title = "Reject Mid-Term Split Reopening",
                    stanceTag = "FISCAL DEFENSE",
                    summary = "Hold the existing revenue collar to protect league treasury liquidity despite negative fan and union headlines.",
                    projectedCashImpactMillions = 2L,
                    projectedWeeklyNetImpactMillions = 1L,
                    projectedValuationImpactMillions = -8L,
                    projectedFanMoraleDelta = -6,
                    projectedFanLoyaltyDelta = -3,
                    projectedUnionSatisfactionDelta = -9,
                    projectedStrikeRiskDelta = 10
                )
            )

            LaborTriggerType.TRAVEL_SAFETY_GRIEVANCE -> listOf(
                LaborNegotiationChoice(
                    id = "choice_full_safety_charter",
                    title = "Mandate Private Charters & Back-to-Back Caps",
                    stanceTag = "FULL SAFETY CHARTER",
                    summary = "Invest \$5M in league charter logistics and schedule relief—protecting star availability and boosting fan buzz.",
                    projectedCashImpactMillions = -5L,
                    projectedWeeklyNetImpactMillions = -1L,
                    projectedValuationImpactMillions = 10L,
                    projectedFanMoraleDelta = 6,
                    projectedFanLoyaltyDelta = 4,
                    projectedUnionSatisfactionDelta = 15,
                    projectedStrikeRiskDelta = -18,
                    enactsCharterFlights = true,
                    enactsBackToBackLimit = true
                ),
                LaborNegotiationChoice(
                    id = "choice_international_charter_only",
                    title = "Subsidize Intercontinental Charters Only",
                    stanceTag = "PARTIAL CONCESSION",
                    summary = "Cover overseas charter flights for \$2M while keeping domestic road schedules intact.",
                    projectedCashImpactMillions = -2L,
                    projectedWeeklyNetImpactMillions = 0L,
                    projectedValuationImpactMillions = 4L,
                    projectedFanMoraleDelta = 2,
                    projectedFanLoyaltyDelta = 1,
                    projectedUnionSatisfactionDelta = 8,
                    projectedStrikeRiskDelta = -9,
                    enactsCharterFlights = true
                ),
                LaborNegotiationChoice(
                    id = "choice_defer_travel_mandate",
                    title = "Defer Travel Rules Until Off-Season",
                    stanceTag = "COST CONTAINMENT",
                    summary = "Avoid immediate charter overhead, risking player fatigue headlines and cooled fanbase enthusiasm.",
                    projectedCashImpactMillions = 0L,
                    projectedWeeklyNetImpactMillions = 1L,
                    projectedValuationImpactMillions = -6L,
                    projectedFanMoraleDelta = -5,
                    projectedFanLoyaltyDelta = -3,
                    projectedUnionSatisfactionDelta = -8,
                    projectedStrikeRiskDelta = 10
                )
            )
            LaborTriggerType.CONTRACT_DISPUTE_RANDOM -> LaborDisputeEngine.maybeGenerateRandomContractDispute(
                state = state,
                triggerHistory = emptyList(),
                forceTrigger = true
            )?.overlaySession?.choices ?: listOf(
                LaborNegotiationChoice(
                    id = "dispute_compromise",
                    title = "Broker Interim Contract Compromise",
                    stanceTag = "ARBITRATION",
                    summary = "Convene emergency arbitration to settle grievance without work stoppage.",
                    projectedCashImpactMillions = -2L,
                    projectedWeeklyNetImpactMillions = 0L,
                    projectedValuationImpactMillions = 2L,
                    projectedFanMoraleDelta = 1,
                    projectedFanLoyaltyDelta = 1,
                    projectedUnionSatisfactionDelta = 5,
                    projectedStrikeRiskDelta = -6
                )
            )
        }

        return LaborNegotiationOverlaySession(
            id = trigger?.id ?: "labor_overlay_${state.currentYear}_w${state.currentWeek}_${triggerType.name}",
            triggerType = triggerType,
            severity = severity,
            headline = headline,
            subheadline = subheadline,
            unionRepName = repName,
            unionRepTitle = repTitle,
            unionRepQuote = repQuote,
            currentCashMillions = state.cashReservesMillions,
            currentFanSentimentPct = fanSentimentPct,
            currentStrikeRiskPct = state.unionAgreement.strikeRisk,
            choices = choices,
            currentTeamMoralePct = avgTeamMorale,
            disputeScenarioId = trigger?.disputeScenarioId
        )
    }

    fun reassessTriggersAfterUnionAction(
        updatedAgreement: LaborUnionAgreement,
        year: Int,
        week: Int
    ): LaborUnionTriggerEvent? {
        val current = _simulationState.value.activeLaborTrigger ?: return null
        val resolved = when (current.type) {
            LaborTriggerType.CONTRACT_DISPUTE_RANDOM -> true
            LaborTriggerType.LOCKOUT_ACTIVE -> !updatedAgreement.isLockoutActive && updatedAgreement.cbaYearsRemaining >= 1
            LaborTriggerType.CBA_EXPIRED,
            LaborTriggerType.CBA_EXPIRING_SOON -> !updatedAgreement.isLockoutActive && updatedAgreement.cbaYearsRemaining >= 2
            LaborTriggerType.STRIKE_THREAT_CRITICAL,
            LaborTriggerType.WORK_STOPPAGE_ALERT -> !updatedAgreement.isLockoutActive && updatedAgreement.strikeRisk < 50 && updatedAgreement.unionSatisfaction >= 50
            LaborTriggerType.REVENUE_SHARE_DISPUTE -> updatedAgreement.playerRevenueSharePct >= 49
            LaborTriggerType.TRAVEL_SAFETY_GRIEVANCE ->
                updatedAgreement.mandatoryPrivateCharterFlights && updatedAgreement.maxBackToBackGamesLimit
        }
        val nextActive = if (resolved) null else current.copy(
            seasonYear = year,
            week = week,
            strikeRiskSnapshot = updatedAgreement.strikeRisk,
            cbaYearsRemainingSnapshot = updatedAgreement.cbaYearsRemaining
        )
        _simulationState.update { it.copy(activeLaborTrigger = nextActive) }
        return nextActive
    }

    fun advanceWeek(state: LeagueUiState): LeagueUiState {
        if (state.activeDilemma != null ||
            state.seasonScheduleState.activeFlexDemand != null ||
            state.endorsementCrisis.isModalActive ||
            state.rsnCrisis.isModalActive ||
            (state.activeCrisis?.let { it.shouldPresentModalNow && it.stage in 1..2 } == true) ||
            state.receivershipState.activeTakeoverCrisis != null ||
            state.receivershipState.activeBlockbusterVeto != null ||
            state.receivershipState.activeSaleAuction != null ||
            state.receivershipState.activeTribunal != null ||
            state.receivershipState.isFiredForConflictOfInterest
        ) return state

        if (state.seasonPhase == SeasonPhase.REGULAR_SEASON && !state.unionAgreement.isLockoutActive) {
            val flexDemand = ScheduleCalendarEngine.evaluateNetworkFlexDemand(
                scheduleState = state.seasonScheduleState,
                currentYear = state.currentYear,
                currentWeek = state.currentWeek,
                regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                franchises = state.franchises,
                rivalries = state.rivalries
            )
            if (flexDemand != null) {
                val pausedState = state.copy(
                    seasonScheduleState = state.seasonScheduleState.copy(activeFlexDemand = flexDemand)
                )
                syncFromLeagueState(pausedState)
                return pausedState
            }
        }

        val flightTick = RivalLeagueEngine.processPendingFlightRiskDefections(
            rivalLeague = state.rivalLeague,
            franchises = state.franchises,
            playerCareers = state.playerCareers,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        if (flightTick.defectedPlayers.isNotEmpty()) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_flight_defect_${state.currentYear}_w${state.currentWeek}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = flightTick.headlines.firstOrNull()
                        ?: "${flightTick.defectedPlayers.first().name} defected to ${state.rivalLeague.name}!",
                    actionLabel = "Rival Watch",
                    targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
                )
            )
        }
        val stateAfterFlightTick = if (
            flightTick.defectedPlayers.isNotEmpty() ||
            flightTick.newlyFlaggedAlerts.isNotEmpty() ||
            flightTick.updatedRivalLeague != state.rivalLeague ||
            flightTick.updatedFranchises != state.franchises
        ) {
            state.copy(
                franchises = flightTick.updatedFranchises,
                rivalLeague = flightTick.updatedRivalLeague,
                playerCareers = flightTick.updatedPlayerCareers,
                recentNews = (flightTick.headlines + state.recentNews).take(20)
            )
        } else {
            state
        }

        val rawNextState = when (stateAfterFlightTick.seasonPhase) {
            SeasonPhase.PRE_SEASON -> launchRegularSeasonFromPreSeason(stateAfterFlightTick)
            SeasonPhase.REGULAR_SEASON -> simulateRegularSeasonWeek(stateAfterFlightTick)
            SeasonPhase.ALL_STAR_INTERNATIONAL -> simulateAllStarWeek(stateAfterFlightTick)
            SeasonPhase.PLAYOFFS -> simulatePlayoffWeek(stateAfterFlightTick)
            SeasonPhase.OFF_SEASON -> stateAfterFlightTick.copy(showOffSeasonScreen = true)
        }
        val nextState = applyQuarterlyBoardroomEvaluation(
            previousPhase = stateAfterFlightTick.seasonPhase,
            nextState = rawNextState
        )
        evaluateFinancialMilestonesAndEmit(
            previousValuation = state.leagueValuationMillions,
            newValuation = nextState.leagueValuationMillions,
            previousCash = state.cashReservesMillions,
            newCash = nextState.cashReservesMillions
        )
        syncFromLeagueState(nextState)
        return nextState
    }

    private fun applyQuarterlyBoardroomEvaluation(
        previousPhase: SeasonPhase,
        nextState: LeagueUiState
    ): LeagueUiState {
        val shouldEvaluate = nextState.seasonPhase == SeasonPhase.REGULAR_SEASON ||
            (previousPhase != SeasonPhase.OFF_SEASON && nextState.seasonPhase == SeasonPhase.OFF_SEASON) ||
            (nextState.seasonPhase == SeasonPhase.OFF_SEASON &&
                nextState.boardroomState.lastConvenedQuarterKey != "${nextState.currentYear}_Q4" &&
                nextState.boardroomState.pendingMeeting == null)
        if (!shouldEvaluate) return nextState

        val fanSentimentAvg = if (nextState.franchises.isEmpty()) 75 else {
            nextState.franchises
                .map { (it.fanMorale * 0.55) + (it.fanLoyalty * 0.45) }
                .average()
                .roundToInt()
                .coerceIn(0, 100)
        }

        val eval = QuarterlyBoardroomEngine.evaluateQuarterTick(
            current = nextState.boardroomState,
            seasonYear = nextState.currentYear,
            week = nextState.currentWeek,
            seasonPhase = nextState.seasonPhase,
            regularSeasonWeeks = nextState.ruleBook.regularSeasonWeeks,
            franchises = nextState.franchises,
            cashReservesMillions = nextState.cashReservesMillions,
            leagueValuationMillions = nextState.leagueValuationMillions,
            ownerApprovalRating = nextState.ownerApprovalRating,
            unionStrikeRisk = nextState.unionAgreement.strikeRisk,
            competitiveParityScore = nextState.competitiveParityScore,
            leagueIntegrityScore = nextState.leagueIntegrityScore,
            fanSentimentAvg = fanSentimentAvg,
            contractYearsRemaining = nextState.jobSecurityLegacyState.contractYearsRemaining,
            jobSecurityScore = nextState.jobSecurityLegacyState.jobSecurityScore
        )

        if (eval.convenedMeeting != null) {
            val meeting = eval.convenedMeeting
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_boardroom_${meeting.seasonYear}_${meeting.quarter.code}",
                    type = if (nextState.boardroomState.boardProbationActive) {
                        DashboardAlertType.CRISIS_ALERT
                    } else {
                        DashboardAlertType.SEASON_MILESTONE
                    },
                    severity = if (meeting.isContractRenewalVoteRequired || nextState.boardroomState.boardProbationActive) {
                        DashboardAlertSeverity.WARNING
                    } else {
                        DashboardAlertSeverity.INFO
                    },
                    message = "${meeting.quarter.label}: Owners convened (${meeting.yesVotes}-${meeting.noVotes} projected) with ${meeting.proposedUltimatums.size} ultimatum(s).",
                    actionLabel = "Boardroom",
                    targetRoute = DashboardSnackbarRoute.BOARDROOM_MEETING
                )
            )
        } else if (eval.newlyFailedUltimatums.isNotEmpty()) {
            val failed = eval.newlyFailedUltimatums.first()
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_ult_fail_${nextState.currentYear}_${failed.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Ultimatum Missed: ${failed.title} (${failed.penaltyOwnerApprovalDelta} Owner Approval).",
                    actionLabel = "Boardroom",
                    targetRoute = DashboardSnackbarRoute.BOARDROOM_MEETING
                )
            )
        } else if (eval.newlyCompletedUltimatums.isNotEmpty()) {
            val met = eval.newlyCompletedUltimatums.first()
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_ult_met_${nextState.currentYear}_${met.id}",
                    type = DashboardAlertType.SEASON_MILESTONE,
                    severity = DashboardAlertSeverity.MILESTONE,
                    message = "Boardroom Ultimatum Cleared: ${met.title} (+${met.rewardOwnerApprovalDelta} Owner Approval).",
                    actionLabel = "Boardroom",
                    targetRoute = DashboardSnackbarRoute.BOARDROOM_MEETING
                )
            )
        }

        val approvalAdjustedFranchises = if (eval.ownerApprovalDelta != 0) {
            nextState.franchises.map { team ->
                team.copy(
                    ownership = team.ownership.copy(
                        ownerApproval = (team.ownership.ownerApproval + eval.ownerApprovalDelta).coerceIn(5, 100)
                    )
                )
            }
        } else nextState.franchises

        val nextOwnerApproval = (nextState.ownerApprovalRating + eval.ownerApprovalDelta).coerceIn(5, 100)
        val factions = OwnerGovernanceEngine.computeFactionApprovals(
            franchises = approvalAdjustedFranchises,
            fallbackApproval = nextOwnerApproval
        )
        val nextJobSecurity = nextState.jobSecurityLegacyState.copy(
            jobSecurityScore = (nextState.jobSecurityLegacyState.jobSecurityScore + eval.securityDelta).coerceIn(5, 100),
            legacyPoints = (nextState.jobSecurityLegacyState.legacyPoints + eval.legacyDelta).coerceAtLeast(0),
            lastUpdateHeadline = eval.newsHeadlines.firstOrNull() ?: nextState.jobSecurityLegacyState.lastUpdateHeadline
        )

        return nextState.copy(
            franchises = approvalAdjustedFranchises,
            ownerApprovalRating = nextOwnerApproval,
            smallMarketApproval = factions.smallMarketApproval,
            bigMarketApproval = factions.bigMarketApproval,
            jobSecurityLegacyState = nextJobSecurity,
            boardroomState = eval.updatedState,
            recentNews = if (eval.newsHeadlines.isNotEmpty()) {
                (eval.newsHeadlines + nextState.recentNews).take(20)
            } else {
                nextState.recentNews
            }
        )
    }

    private fun launchRegularSeasonFromPreSeason(state: LeagueUiState): LeagueUiState {
        val faSweep = FreeAgencyEngine.runAutomaticFreeAgencySweep(
            franchises = state.franchises,
            freeAgentPool = state.freeAgentPool,
            sportType = state.sportType,
            ruleBook = state.ruleBook,
            unionAgreement = state.unionAgreement,
            week = 1,
            seasonYear = state.currentYear,
            maxSigningsPerSweep = 4,
            urgentOnly = false
        )
        val openingHeadline = "Pre-season concludes. Regular season games officially underway!"
        val ensuredSchedulePlan = state.seasonScheduleState.activeSeasonSchedule
            ?.takeIf { plan ->
                plan.targetYear == state.currentYear &&
                    plan.slots.isNotEmpty() &&
                    faSweep.updatedFranchises.all { team ->
                        plan.slots.any { it.homeTeamId == team.id || it.awayTeamId == team.id }
                    }
            }
            ?: ScheduleCalendarEngine.generateFullSeasonSchedule(
                targetYear = state.currentYear,
                regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                franchises = faSweep.updatedFranchises,
                rivalries = state.rivalries,
                cities = state.cities,
                sportType = state.sportType,
                byeWeeksPerTeam = state.ruleBook.byeWeeksPerTeam
            )
        val openingMatches = ScheduleCalendarEngine.buildWeekMatchesFromPlan(
            plan = ensuredSchedulePlan,
            week = 1,
            franchises = faSweep.updatedFranchises,
            rivalries = state.rivalries,
            cities = state.cities,
            sportType = state.sportType
        )
        val refreshedOfficiating = state.officiatingState.copy(
            assignments = OfficiatingEngine.buildAssignmentsForMatches(
                matches = openingMatches,
                referees = state.officiatingState.referees,
                franchises = faSweep.updatedFranchises,
                unionState = state.officiatingState.unionState,
                techCatalog = state.officiatingState.techCatalog,
                week = 1
            )
        )
        val preState = state.copy(
            seasonPhase = SeasonPhase.REGULAR_SEASON,
            currentWeek = 1,
            totalWeeks = ScheduleCalendarEngine.totalWeeksFor(state.ruleBook.regularSeasonWeeks),
            franchises = faSweep.updatedFranchises,
            freeAgentPool = faSweep.updatedPool,
            freeAgentSignings = (faSweep.newSignings + state.freeAgentSignings).take(40),
            seasonScheduleState = state.seasonScheduleState.copy(activeSeasonSchedule = ensuredSchedulePlan),
            currentWeekMatches = openingMatches,
            officiatingState = refreshedOfficiating
        )
        val triggerEval = evaluateLaborUnionTriggers(preState, revenueBreakdown = null, justRolledSeason = false)
        _seasonProgressionEvents.tryEmit(SeasonProgressionEvent.RegularSeasonLaunched(state.currentYear))
        return preState.copy(
            unionAgreement = triggerEval.updatedUnionAgreement,
            activeLaborTrigger = triggerEval.triggeredEvent ?: preState.activeLaborTrigger,
            activeLaborNegotiationOverlay = triggerEval.negotiationOverlay ?: preState.activeLaborNegotiationOverlay,
            laborTriggerHistory = _simulationState.value.laborTriggerHistory,
            annualRandomEventState = AnnualRandomEventEngine.ensureSeasonPlan(
                preState.annualRandomEventState,
                state.currentYear
            ),
            recentNews = (triggerEval.headlines + listOf(openingHeadline) + faSweep.headlines + state.recentNews).take(20)
        )
    }

    private fun simulateLockoutSuspendedWeek(state: LeagueUiState): LeagueUiState {
        val week = state.currentWeek
        val regWeeks = state.ruleBook.regularSeasonWeeks.coerceIn(14, 24)
        val nextWeek = week + 1
        val nextPhase = when {
            week >= regWeeks -> SeasonPhase.OFF_SEASON
            else -> SeasonPhase.REGULAR_SEASON
        }
        val newCash = (state.cashReservesMillions - 5L).coerceAtLeast(-500L)
        val newValuation = (state.leagueValuationMillions - 8L).coerceAtLeast(100L)
        val hitFranchises = state.franchises.map { team ->
            team.copy(
                fanMorale = (team.fanMorale - 3).coerceIn(15, 99),
                fanLoyalty = (team.fanLoyalty - 2).coerceIn(15, 100)
            )
        }
        val updatedUnion = state.unionAgreement.copy(
            lockoutWeeksLost = state.unionAgreement.lockoutWeeksLost + 1,
            strikeRisk = (state.unionAgreement.strikeRisk + 3).coerceAtMost(95),
            unionSatisfaction = (state.unionAgreement.unionSatisfaction - 2).coerceAtLeast(15)
        )
        val lockoutHeadline = "LOCKOUT SUSPENSION (W$week): Games canceled due to unresolved CBA dispute (-\$5M cash, -\$8M valuation)."
        val lockoutSnapshot = FinancialSnapshot(
            periodLabel = "W$week",
            weekNumber = week,
            broadcastRevenue = 0f,
            sponsorshipRevenue = 0f,
            expansionFeeRevenue = 0f,
            luxuryTaxRevenue = 0f,
            totalRevenue = 0f,
            operationsExpense = 5.0f,
            marketingExpense = 0f,
            welfareAndGrantsExpense = 0f,
            totalExpenses = 5.0f,
            netCashFlow = -5.0f,
            cashReserves = newCash.toFloat(),
            valuation = newValuation.toFloat()
        )
        val updatedSnapshots = (state.financialSnapshots + lockoutSnapshot).takeLast(24)

        var nextState = state.copy(
            currentWeek = nextWeek,
            seasonPhase = nextPhase,
            franchises = hitFranchises,
            unionAgreement = updatedUnion,
            cashReservesMillions = newCash,
            leagueValuationMillions = newValuation,
            financialSnapshots = updatedSnapshots,
            lastRevenueBreakdown = WeeklyRevenueBreakdown(
                seasonYear = state.currentYear,
                weekNumber = week,
                phaseLabel = "Week $week Lockout Suspension",
                weeklyBroadcastRevenueMillions = 0.0,
                weeklySponsorRevenueMillions = 0.0,
                loyaltyGateShareMillions = 0.0,
                rivalryGateShareMillions = 0.0,
                luxuryTaxCollectedMillions = 0L,
                grossLeagueRevenueMillions = 0L,
                playerRevenueSharePct = updatedUnion.playerRevenueSharePct,
                playerRevenueShareCostMillions = 0.0,
                operationsCostMillions = 5L,
                marketingCostMillions = 0.0,
                welfareAndGrantsCostMillions = 0.0,
                netCashFlowMillions = -5L,
                valuationDeltaMillions = -8L,
                snapshot = lockoutSnapshot
            ),
            recentNews = (listOf(lockoutHeadline) + state.recentNews).take(20)
        )

        if (nextPhase == SeasonPhase.OFF_SEASON) {
            val reusablePool = state.upcomingDraftClass.takeIf {
                it.isNotEmpty() && state.upcomingDraftClassYear == state.currentYear && it.none { p -> p.isDrafted }
            }
            val offSeasonSession = OffSeasonEngine.createOffSeasonSession(
                year = state.currentYear,
                franchises = nextState.franchises,
                sportType = state.sportType,
                ruleBook = state.ruleBook,
                initialParity = state.competitiveParityScore,
                careerStats = state.careerPlayerStats,
                seasonStats = state.seasonPlayerStats,
                weeklyAwards = state.weeklyAwards,
                champion = state.seasonChampion,
                autoCompleteDraft = false,
                preGeneratedProspectPool = reusablePool,
                playerMakeup = state.playerMakeup
            )
            val preDraftPoach = RivalLeagueEngine.evaluateGenerationalPoachPreDraft(
                rivalLeague = nextState.rivalLeague,
                prospects = offSeasonSession.draftProspectPool,
                seasonYear = state.currentYear
            )
            val (lotConflictState, lotConflictFranchises, lotConflictHeadlines) =
                LeagueReceivershipEngine.applyDraftLotteryConflictIfTop3(
                    state = nextState.receivershipState,
                    franchises = nextState.franchises,
                    lotteryResults = offSeasonSession.lotteryResults,
                    seasonYear = state.currentYear
                )
            val (tribunalStateAfterLottery, tribunalHeadlineAfterLottery) =
                LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
                    state = lotConflictState,
                    franchises = lotConflictFranchises,
                    cashReservesMillions = nextState.cashReservesMillions,
                    fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                    seasonYear = state.currentYear,
                    weekNumber = week
                )
            val nextCbaYearsOnLockoutEnd = (nextState.unionAgreement.cbaYearsRemaining - 1).coerceAtLeast(0)
            val cbaExpiredHeadline = if (nextCbaYearsOnLockoutEnd <= 0) {
                "CBA EXPIRED (0 YEARS LEFT): Mandatory CBA Bargaining Summit convened before next season can begin!"
            } else null
            nextState = nextState.copy(
                franchises = lotConflictFranchises,
                receivershipState = tribunalStateAfterLottery,
                unionAgreement = nextState.unionAgreement.copy(cbaYearsRemaining = nextCbaYearsOnLockoutEnd),
                cbaYearsLeft = nextCbaYearsOnLockoutEnd,
                showCbaBargainingSummit = nextCbaYearsOnLockoutEnd <= 0 && tribunalStateAfterLottery.activeTribunal == null,
                activeOffSeasonSession = offSeasonSession,
                upcomingDraftClassYear = state.currentYear,
                upcomingDraftClass = offSeasonSession.draftProspectPool,
                rivalLeague = if (preDraftPoach != null) {
                    nextState.rivalLeague.copy(
                        activeGenerationalPoachAttempt = preDraftPoach,
                        lastActionFeedback = preDraftPoach.headline
                    )
                } else nextState.rivalLeague,
                showOffSeasonScreen = tribunalStateAfterLottery.activeTribunal == null,
                endorsementCrisis = EndorsementCrisisEngine.evaluateOffseasonEntry(nextState.endorsementCrisis),
                rsnCrisis = RsnCrisisEngine.evaluateOffseasonEntry(nextState.rsnCrisis),
                retaliationCrisisState = RetaliationCrisisEngine.evaluateOffseasonEntry(nextState.retaliationCrisisState),
                extendedNettingCrisisState = ExtendedNettingCrisisEngine.evaluateOffseasonEntry(nextState.extendedNettingCrisisState),
                recentNews = (listOfNotNull(cbaExpiredHeadline) + lotConflictHeadlines + listOfNotNull(tribunalHeadlineAfterLottery) + nextState.recentNews).take(20)
            )
        }

        val triggerEval = evaluateLaborUnionTriggers(nextState, revenueBreakdown = null, justRolledSeason = false)
        val lockoutSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = nextState.fanSentimentState,
            category = FanDecisionCategory.LABOR_CBA,
            decisionTitle = "Week $week Lockout Cancellations",
            decisionSummary = lockoutHeadline,
            casualDelta = -3,
            dieHardDelta = -4,
            franchiseName = nextState.leagueName,
            cityName = nextState.franchises.firstOrNull()?.cityName ?: "Metro",
            sportType = nextState.sportType,
            seasonYear = nextState.currentYear,
            weekNumber = week,
            seedOffset = week + 40
        )
        val preTrend = nextState.copy(
            unionAgreement = triggerEval.updatedUnionAgreement,
            activeLaborTrigger = triggerEval.triggeredEvent ?: nextState.activeLaborTrigger,
            activeLaborNegotiationOverlay = triggerEval.negotiationOverlay ?: nextState.activeLaborNegotiationOverlay,
            laborTriggerHistory = _simulationState.value.laborTriggerHistory,
            fanSentimentState = lockoutSentiment,
            jobSecurityLegacyState = JobSecurityLegacyEngine.recalculateLiveSecurity(
                current = nextState.jobSecurityLegacyState,
                input = nextState.toPerformanceInput(),
                eventNote = lockoutHeadline
            )
        )
        val updatedTrends = appendDashboardTrendPoint(
            state = preTrend,
            periodLabel = "W$week",
            eventTag = "lockout_w$week"
        )
        _seasonProgressionEvents.tryEmit(
            SeasonProgressionEvent.WeekSimulated(
                year = state.currentYear,
                simulatedWeek = week,
                nextWeek = nextWeek,
                nextPhase = nextPhase,
                netCashFlowMillions = -5L
            )
        )
        return preTrend.copy(dashboardTrends = updatedTrends)
    }

    private fun simulateRegularSeasonWeek(state: LeagueUiState): LeagueUiState {
        if (state.unionAgreement.isLockoutActive) {
            return simulateLockoutSuspendedWeek(state)
        }
        val week = state.currentWeek
        val sport = state.sportType
        val committeeModifiers = RuleCommitteeEngine.computeSimulationModifiers(state.ruleBook, sport, state.ruleCommitteeState)
        val flexedTeamIds = state.seasonScheduleState.pendingFlexInjuryTeamIds
        val activePlanMatches = state.seasonScheduleState.activeSeasonSchedule
            ?.slotsForWeek(week)
            ?.takeIf { it.isNotEmpty() }
            ?.map { it.toGameMatch(state.franchises, state.rivalries, state.cities, flexedTeamIds) }
        val matchesToPlay = activePlanMatches ?: state.currentWeekMatches.ifEmpty {
            LeagueSimulationEngine.generateMatchesForWeek(week, state.franchises, sport, state.rivalries, state.cities)
        }.map { m ->
            if (m.homeTeamId in flexedTeamIds || m.awayTeamId in flexedTeamIds) m.copy(isFlexedGame = true) else m
        }
        val scheduledTeamIds = matchesToPlay.asSequence()
            .flatMap { sequenceOf(it.homeTeamId, it.awayTeamId) }
            .toSet()
        val byeTeamIds = state.franchises.map { it.id }.filter { it !in scheduledTeamIds }.toSet()
        val recoveryTick = InjuryEngine.advanceWeeklyRecovery(
            franchises = state.franchises,
            byeTeamIds = byeTeamIds
        )
        val updatedFranchises = recoveryTick.updatedFranchises.map { it.copy() }.toMutableList()
        val playedMatches = LeagueSimulationEngine.simulateRegularSeasonMatches(
            week = week,
            sport = sport,
            ruleBook = state.ruleBook,
            matchesToPlay = matchesToPlay,
            updatedFranchises = updatedFranchises,
            rivalries = state.rivalries,
            cities = state.cities,
            committeeModifiers = committeeModifiers,
            seasonYear = state.currentYear,
            unpatchedExploitTeamId = state.headCoachingState.activeRuleLoophole?.franchiseId,
            playoffSystemState = state.playoffSystemState
        )

        val franchisesById = updatedFranchises.associateBy { it.id }
        val weekPlayerStats = mutableListOf<PlayerGameStatLine>()
        playedMatches.forEach { m ->
            if (m.isPlayed) {
                val home = franchisesById[m.homeTeamId]
                val away = franchisesById[m.awayTeamId]
                if (home != null && away != null) {
                    val lines = m.boxScore?.toPlayerGameStatLines(home = home, away = away)
                        ?: RecordBookEngine.generateMatchPlayerStats(
                            match = m, home = home, away = away,
                            homeScore = m.homeScore, awayScore = m.awayScore,
                            sportType = sport, seasonYear = state.currentYear, isPlayoffs = false,
                            defenseStatMultiplier = committeeModifiers.defenseStatMultiplier,
                            reboundStatMultiplier = committeeModifiers.reboundStatMultiplier
                        )
                    weekPlayerStats.addAll(lines)
                }
            }
        }

        val injurySim = InjuryEngine.simulateMatchInjuries(
            playedMatches = playedMatches,
            franchises = updatedFranchises,
            week = week,
            seasonYear = state.currentYear,
            isPlayoffs = false,
            injuryFrequency = state.ruleBook.injuryFrequency,
            gameLength = state.ruleBook.gameLength,
            committeeInjuryMultiplier = committeeModifiers.injuryRiskMultiplier,
            flexedTeamIds = flexedTeamIds,
            insuranceAggravationReductionPct = state.medicalInsuranceState.selectedTier.aggravationReductionPct
        )
        val regInsuranceEval = MedicalInsuranceEngine.processWeeklyInsuranceAndReports(
            currentState = state.medicalInsuranceState,
            updatedFranchises = injurySim.updatedFranchises,
            newInjuryLogs = injurySim.newInjuryLogs,
            seasonYear = state.currentYear,
            weekNumber = week,
            isPlayoffs = false
        )

        val rivalryResult = RivalryEngine.processPlayedMatchups(
            playedMatches = playedMatches,
            franchises = injurySim.updatedFranchises,
            currentRivalries = state.rivalries,
            cities = state.cities,
            sportType = sport,
            seasonYear = state.currentYear,
            isPlayoffs = false
        )
        val postRivalryFranchises = LeagueSimulationEngine.applyRivalryWeekResults(
            franchises = injurySim.updatedFranchises,
            rivalryResult = rivalryResult
        )
        val annotatedPlayedMatches = RivalryEngine.annotateMatchesWithRivalries(
            matches = playedMatches,
            franchises = postRivalryFranchises,
            rivalries = rivalryResult.updatedRivalries,
            cities = state.cities,
            isPlayoffs = false
        )

        val fatigueUpdate = TravelFatigueMarketEngine.applyWeeklyFatigueUpdates(
            franchises = postRivalryFranchises,
            playedMatches = annotatedPlayedMatches,
            mismatchedTeamIds = state.realignmentPlayoffState.mismatchedTeamIds
        )
        val loyaltyResult = FanLoyaltyEngine.processWeeklyLoyaltyUpdates(
            franchises = fatigueUpdate.updatedFranchises,
            playedMatches = annotatedPlayedMatches,
            activeLeagueCampaigns = state.campaigns,
            rivalryBonusesByTeamId = rivalryResult.ticketBonusByFranchiseId,
            isPlayoffs = false
        )
        val facilityTick = FacilityEngine.advanceWeeklyConstruction(loyaltyResult.updatedFranchises)
        val faSweep = FreeAgencyEngine.runAutomaticFreeAgencySweep(
            franchises = facilityTick.updatedFranchises,
            freeAgentPool = state.freeAgentPool,
            sportType = sport,
            ruleBook = state.ruleBook,
            unionAgreement = state.unionAgreement,
            week = week,
            seasonYear = state.currentYear,
            maxSigningsPerSweep = 3,
            urgentOnly = false
        )
        val postLoyaltyFranchises = faSweep.updatedFranchises.toMutableList()

        val statsResult = LeagueSimulationEngine.processWeekPlayerStatsAndRecords(
            currentYear = state.currentYear,
            sportType = sport,
            seasonPlayerStats = state.seasonPlayerStats,
            careerPlayerStats = state.careerPlayerStats,
            recordBook = state.recordBook,
            weekStats = weekPlayerStats,
            playedMatches = annotatedPlayedMatches,
            updatedFranchises = postLoyaltyFranchises,
            week = week,
            isPlayoffs = false
        )
        val updatedWeeklyAwards = if (statsResult.playerOfTheWeek != null) {
            listOf(statsResult.playerOfTheWeek) + state.weeklyAwards
        } else state.weeklyAwards
        val potwHeadline = statsResult.playerOfTheWeek?.let {
            "PLAYER OF THE WEEK (W$week): ${it.playerName} (${it.franchiseName}) — ${it.statLineSummary}!"
        }
        val (recordPostFranchises, recordPostCareers) = PlayerCareerEngine.syncRecordBreakingMilestones(
            beforeBook = state.recordBook,
            afterBook = statsResult.recordBook,
            weekStats = weekPlayerStats,
            seasonStats = statsResult.seasonStats,
            franchises = postLoyaltyFranchises,
            careers = state.playerCareers,
            seasonYear = state.currentYear,
            week = week,
            leagueName = state.leagueName
        )

        var fanGrowthBonus = 0.0
        val updatedCampaigns = state.campaigns.map { camp ->
            if (camp.isActive && camp.remainingWeeks > 0) {
                fanGrowthBonus += camp.fanGrowthPct / camp.durationWeeks
                val newWeeks = camp.remainingWeeks - 1
                camp.copy(remainingWeeks = newWeeks, isActive = newWeeks > 0)
            } else camp
        }

        val specialEventBroadcastBonus = annotatedPlayedMatches.sumOf { it.scheduleBroadcastBonusMillions }
        val specialEventFanReachGain = annotatedPlayedMatches.sumOf { it.scheduleGlobalReachGainMillions }

        val tvDeduction = state.seasonScheduleState.pendingTvPayoutDeductionMillions.toDouble()
        val revenueBreakdown = calculateWeeklyRevenue(
            state = state,
            franchises = postLoyaltyFranchises,
            rivalryTicketBonusMillions = rivalryResult.totalRivalryTicketBonusMillions,
            fanGrowthBonusPct = fanGrowthBonus,
            facilityValuationGainMillions = facilityTick.totalLeagueValuationGainMillions,
            specialEventBonusMillions = specialEventBroadcastBonus,
            tvPayoutDeductionMillions = tvDeduction
        )

        val updatedFanbase = ((state.totalLeagueFanbaseMillions * (1.0 + (fanGrowthBonus / 100.0) + 0.005)) + specialEventFanReachGain).let {
            Math.round(it * 100.0) / 100.0
        }
        val sortedWins = postLoyaltyFranchises.map { it.wins }.sorted()
        val winSpread = if (sortedWins.isNotEmpty()) sortedWins.last() - sortedWins.first() else 0
        val newParity = (95 - (winSpread * 4)).coerceIn(50, 98)

        val regWeeks = state.ruleBook.regularSeasonWeeks.coerceIn(14, 24)
        val allStarWeek = ScheduleCalendarEngine.allStarWeekFor(regWeeks)
        val nextWeek = week + 1
        val nextPhase = when {
            week == allStarWeek -> SeasonPhase.ALL_STAR_INTERNATIONAL
            week >= regWeeks -> SeasonPhase.PLAYOFFS
            else -> SeasonPhase.REGULAR_SEASON
        }

        val newCash = (state.cashReservesMillions + revenueBreakdown.netCashFlowMillions + regInsuranceEval.netCashAdjustmentMillions).coerceAtLeast(-500L)
        val newValuation = (state.leagueValuationMillions + revenueBreakdown.valuationDeltaMillions).coerceAtLeast(100L)
        val updatedSnapshots = (state.financialSnapshots + revenueBreakdown.snapshot).takeLast(24)
        val newsMessage = "Week $week action concluded. Highlights: ${playedMatches.firstOrNull()?.highlightStory ?: ""}"

        val openCount = state.cities.count { !it.hasFranchise }
        var currentCitiesList = state.cities
        var extraNews: String? = null
        var newlyAddedCity: MarketCity? = null
        if (openCount < MAX_OPEN_EXPANSION_CANDIDATES && (week % 4 == 0 || openCount < 6)) {
            val existingIds = currentCitiesList.map { it.id }.toSet()
            val existingNames = currentCitiesList.map { it.name.lowercase() }.toSet()
            val prospect = InitialLeagueData.getProspectiveMarketPool()
                .filter { it.id !in existingIds && it.name.lowercase() !in existingNames }
                .shuffled()
                .firstOrNull()
            if (prospect != null) {
                val openProspect = prospect.copy(hasFranchise = false)
                currentCitiesList = currentCitiesList + openProspect
                newlyAddedCity = openProspect
                extraNews = "INCOMING EXPANSION PETITION: ${prospect.name} (${if (prospect.isInternational) prospect.country else "USA"}) submitted formal expansion dossier! Viability: ${prospect.overallViabilityScore}/100 [${prospect.viabilityGrade.label}]."
            }
        }

        val occupiedCityIds = currentCitiesList.asSequence().filter { it.hasFranchise }.mapTo(HashSet()) { it.id }
        val existingPendingIds = state.pendingExpansionRequests.map { it.city.id }.toSet()
        val existingReviewedIds = state.reviewedExpansionRequests.map { it.city.id }.toSet()
        var updatedPendingRequests = ExpansionRequestEngine.recalculateImpacts(
            requests = state.pendingExpansionRequests.filter { req ->
                req.city.id !in occupiedCityIds
            },
            franchises = postLoyaltyFranchises,
            activeBroadcast = state.activeBroadcast,
            activeSponsorship = state.activeSponsorship,
            currentMarketReachMillions = updatedFanbase
        )
        if (updatedPendingRequests.size < 4 && (newlyAddedCity != null || week % 4 == 0)) {
            val candidateForRequest = newlyAddedCity
                ?: currentCitiesList.firstOrNull { !it.hasFranchise && it.id !in existingPendingIds && it.id !in existingReviewedIds }
            if (candidateForRequest != null && updatedPendingRequests.none { it.city.id == candidateForRequest.id }) {
                val incomingRequest = ExpansionRequestEngine.buildRequestForCity(
                    city = candidateForRequest,
                    franchises = postLoyaltyFranchises,
                    activeBroadcast = state.activeBroadcast,
                    activeSponsorship = state.activeSponsorship,
                    currentMarketReachMillions = updatedFanbase,
                    seasonYear = state.currentYear,
                    week = nextWeek,
                    indexSeed = updatedPendingRequests.size + state.reviewedExpansionRequests.size
                )
                updatedPendingRequests = updatedPendingRequests + incomingRequest
            }
        }

        val tradeRules = state.ruleBook.tradeRules
        val updatedPendingTrades = state.pendingTrades.toMutableList()
        val updatedCompletedTrades = state.completedTrades.toMutableList()
        var tradeNewsHeadline: String? = null

        val frenzyTick = TradeDeadlineFrenzyEngine.processWeeklyFrenzyTick(
            current = state.tradeDeadlineFrenzyState,
            seasonYear = state.currentYear,
            nextWeek = nextWeek,
            nextPhase = nextPhase,
            franchises = postLoyaltyFranchises,
            tradeRules = tradeRules,
            unionAgreement = state.unionAgreement,
            capStrictness = state.ruleBook.salaryCapStrictness
        )
        frenzyTick.newlyGeneratedProposal?.let { frenzyProposal ->
            if (updatedPendingTrades.none { it.id == frenzyProposal.id }) {
                updatedPendingTrades.add(0, frenzyProposal)
            }
        }
        frenzyTick.newlyIssuedDemand?.let { demand ->
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_star_demand_${state.currentYear}_w${nextWeek}_${demand.playerId}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "${demand.playerName} (${demand.playerOverallRating} OVR) just issued a mid-season trade demand!",
                    actionLabel = "Trade Wire",
                    targetRoute = DashboardSnackbarRoute.TRADE_DESK
                )
            )
        } ?: run {
            if (frenzyTick.updatedState.isFrenzyActive && !state.tradeDeadlineFrenzyState.isFrenzyActive) {
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_frenzy_open_${state.currentYear}_w$nextWeek",
                        type = DashboardAlertType.SEASON_MILESTONE,
                        severity = DashboardAlertSeverity.WARNING,
                        message = "Trade Deadline Frenzy is LIVE! Rumors & blockbuster calls surging.",
                        actionLabel = "Trade Wire",
                        targetRoute = DashboardSnackbarRoute.TRADE_DESK
                    )
                )
            }
        }

        if (tradeRules.isTradeWindowOpen(nextWeek, nextPhase)) {
            val isDeadlineFrenzy = tradeRules.isTradeDeadlineWeek(nextWeek, nextPhase)
            if (isDeadlineFrenzy) {
                tradeNewsHeadline = "TRADE DEADLINE WEEK: Front offices enter final negotiations before the Week ${tradeRules.tradeDeadlineWeek} deadline!"
            }
            if (isDeadlineFrenzy || nextWeek % 2 == 0 || updatedPendingTrades.isEmpty()) {
                val newOffer = TradeEngine.generateRealisticTradeOffer(nextWeek, updatedFranchises, tradeRules)
                if (newOffer != null && updatedPendingTrades.none { it.teamAId == newOffer.teamAId && it.teamBId == newOffer.teamBId }) {
                    updatedPendingTrades.add(0, newOffer)
                    if (tradeNewsHeadline == null) {
                        tradeNewsHeadline = "BLOCKBUSTER TRADE PROPOSAL: ${newOffer.teamAName} and ${newOffer.teamBName} submit deal for commissioner review!"
                    }
                }
            }
        } else if (state.currentWeek <= tradeRules.tradeDeadlineWeek && nextWeek > tradeRules.tradeDeadlineWeek) {
            tradeNewsHeadline = "TRADE DEADLINE PASSED: The trade window is officially closed for the remainder of Season ${state.currentYear}."
            updatedPendingTrades.forEach { pending ->
                updatedCompletedTrades.add(0, pending.copy(status = TradeStatus.EXPIRED, commissionerReviewNotes = "Expired: Trade deadline elapsed."))
            }
            updatedPendingTrades.clear()
        }

        val minorWeekTick = MinorLeagueEngine.simulateRegularSeasonWeek(
            currentMinorState = state.minorLeagueState,
            franchises = postLoyaltyFranchises,
            sportType = sport,
            week = week,
            seasonYear = state.currentYear,
            gameLength = state.ruleBook.gameLength
        )

        val newImpactLog = RuleCommitteeEngine.buildImpactLog(
            seasonYear = state.currentYear,
            weekNumber = week,
            sportType = sport,
            playedMatches = annotatedPlayedMatches,
            modifiers = committeeModifiers,
            injuriesCount = injurySim.newInjuryLogs.size
        )
        val updatedCommitteeState = state.ruleCommitteeState.copy(
            impactLogs = (listOf(newImpactLog) + state.ruleCommitteeState.impactLogs).take(24)
        )

        val minorUpdatedById = minorWeekTick.updatedFranchises.associateBy { it.id }
        var resultState = state.copy(
            currentWeek = nextWeek,
            totalWeeks = ScheduleCalendarEngine.totalWeeksFor(regWeeks),
            seasonPhase = nextPhase,
            franchises = recordPostFranchises.map { rf ->
                minorUpdatedById[rf.id]?.copy(roster = rf.roster) ?: rf
            },
            minorLeagueState = minorWeekTick.minorState,
            cities = currentCitiesList,
            pendingExpansionRequests = updatedPendingRequests,
            cashReservesMillions = newCash,
            leagueValuationMillions = newValuation,
            totalLeagueFanbaseMillions = updatedFanbase,
            competitiveParityScore = newParity,
            campaigns = updatedCampaigns,
            currentWeekMatches = annotatedPlayedMatches,
            currentSeasonPlayedMatches = mergePlayedSeasonMatches(state.currentSeasonPlayedMatches, annotatedPlayedMatches),
            financialSnapshots = updatedSnapshots,
            lastRevenueBreakdown = revenueBreakdown,
            pendingTrades = updatedPendingTrades,
            completedTrades = updatedCompletedTrades,
            tradeDeadlineFrenzyState = frenzyTick.updatedState,
            recordBook = statsResult.recordBook,
            weeklyAwards = updatedWeeklyAwards,
            currentWeekPlayerStats = weekPlayerStats,
            seasonPlayerStats = statsResult.seasonStats,
            careerPlayerStats = statsResult.careerStats,
            playerCareers = recordPostCareers,
            injuryReportHistory = (injurySim.newInjuryLogs + state.injuryReportHistory).take(50),
            medicalInsuranceState = regInsuranceEval.updatedState,
            rivalries = rivalryResult.updatedRivalries,
            freeAgentPool = faSweep.updatedPool,
            freeAgentSignings = (faSweep.newSignings + state.freeAgentSignings).take(40),
            ruleCommitteeState = updatedCommitteeState,
            seasonScheduleState = state.seasonScheduleState.copy(
                pendingFlexInjuryTeamIds = emptySet(),
                pendingTvPayoutDeductionMillions = 0L
            )
        )

        if (nextPhase == SeasonPhase.PLAYOFFS) {
            val ensuredPlayoffSys = PlayoffSystemEngine.ensureHostBidsForSeason(
                state = resultState.playoffSystemState.copy(seriesFormat = resultState.ruleBook.playoffRules.seriesFormat),
                seasonYear = resultState.currentYear,
                cities = resultState.cities,
                franchises = resultState.franchises,
                sportType = sport
            )
            val dualHemisphereActive = WorldChampionshipEngine.isDualHemisphereActive(
                franchises = resultState.franchises,
                enabledConferences = resultState.realignmentPlayoffState.enabledConferences
            )
            if (dualHemisphereActive) {
                val regionalKickoff = WorldChampionshipEngine.kickoffRegionalPlayoffs(
                    week = nextWeek,
                    franchises = resultState.franchises,
                    rivalries = resultState.rivalries,
                    cities = resultState.cities,
                    ruleBook = resultState.ruleBook,
                    playoffSystemState = ensuredPlayoffSys,
                    worldState = resultState.worldChampionshipState
                )
                resultState = resultState.copy(
                    playoffMatches = regionalKickoff.initialMatches,
                    playoffSystemState = ensuredPlayoffSys.copy(
                        activeSeries = regionalKickoff.initialSeries,
                        superBowlByeWeeksRemaining = 0,
                        activeHalftimeAdEvent = null,
                        halftimeChoiceResolved = null,
                        halftimeControversyTriggered = false,
                        lastSuperBowlSnowGame = false,
                        activeGame7JackpotAlert = null,
                        totalPlayoffGateMillionsThisSeason = 0L,
                        totalPlayoffTvJackpotMillionsThisSeason = 0L,
                        lastSummary = regionalKickoff.headline
                    ),
                    worldChampionshipState = regionalKickoff.updatedWorldState,
                    recentNews = (listOf(regionalKickoff.headline) + resultState.recentNews).take(20)
                )
                val seedCount = regionalKickoff.initialMatches.size * 2
                _seasonProgressionEvents.tryEmit(
                    SeasonProgressionEvent.PlayoffsLocked(resultState.currentYear, seedCount.coerceAtLeast(2))
                )
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_world_regional_${resultState.currentYear}",
                        type = DashboardAlertType.SEASON_MILESTONE,
                        severity = DashboardAlertSeverity.INFO,
                        message = "Regional Playoffs Locked: NA & Overseas Champions advance to ${regionalKickoff.updatedWorldState.selectedFormat.shortBadge}!",
                        actionLabel = "Bracket",
                        targetRoute = DashboardSnackbarRoute.STANDINGS
                    )
                )
            } else {
                val bracket = LeagueSimulationEngine.buildInitialPlayoffBracket(
                    week = nextWeek,
                    franchises = resultState.franchises,
                    playoffRules = resultState.ruleBook.playoffRules,
                    rivalries = resultState.rivalries,
                    cities = resultState.cities
                )
                if (bracket != null) {
                    if (ensuredPlayoffSys.seriesFormat == PlayoffSeriesFormat.BEST_OF_7_SERIES) {
                        val playoffFranchisesById = resultState.franchises.associateBy { it.id }
                        val matchups = bracket.first.mapNotNull { gm ->
                            val h = playoffFranchisesById[gm.homeTeamId]
                            val a = playoffFranchisesById[gm.awayTeamId]
                            if (h != null && a != null) h to a else null
                        }
                        val openingRoundName = bracket.first.firstOrNull()?.roundName ?: "Playoff Opening Round"
                        val (seriesList, game1Matches) = PlayoffSystemEngine.buildSeriesForRound(
                            roundName = openingRoundName,
                            roundIndex = 1,
                            week = nextWeek,
                            matchups = matchups,
                            rivalries = resultState.rivalries,
                            cities = resultState.cities,
                            ruleBook = resultState.ruleBook,
                            playoffSystemState = ensuredPlayoffSys,
                            allFranchises = resultState.franchises
                        )
                        resultState = resultState.copy(
                            playoffMatches = game1Matches,
                            playoffSystemState = ensuredPlayoffSys.copy(
                                activeSeries = seriesList,
                                superBowlByeWeeksRemaining = 0,
                                activeHalftimeAdEvent = null,
                                halftimeChoiceResolved = null,
                                halftimeControversyTriggered = false,
                                lastSuperBowlSnowGame = false,
                                activeGame7JackpotAlert = null,
                                totalPlayoffGateMillionsThisSeason = 0L,
                                totalPlayoffTvJackpotMillionsThisSeason = 0L,
                                lastSummary = "Best-of-7 (2-2-1-1-1) $openingRoundName locked (${seriesList.size} series)."
                            ),
                            worldChampionshipState = resultState.worldChampionshipState.copy(
                                isIntercontinentalEnabled = false,
                                stage = WorldChampionshipStage.INACTIVE
                            ),
                            recentNews = (listOf("${bracket.second} Format: Best-of-7 (2-2-1-1-1).") + resultState.recentNews).take(20)
                        )
                    } else {
                        val isDirectFinals = bracket.first.size == 1 && bracket.first.first().roundName == "Championship Finals"
                        val hostBid = ensuredPlayoffSys.selectedHostBid
                        val annotatedHostMatches = if (isDirectFinals && hostBid != null) {
                            bracket.first.map { it.copy(internationalVenueLabel = "${hostBid.stadiumName} (${hostBid.cityName})") }
                        } else {
                            bracket.first
                        }
                        resultState = resultState.copy(
                            playoffMatches = annotatedHostMatches,
                            playoffSystemState = ensuredPlayoffSys.copy(
                                activeSeries = emptyList(),
                                superBowlByeWeeksRemaining = if (isDirectFinals) PlayoffSystemEngine.SUPER_BOWL_BYE_WEEKS else 0,
                                activeHalftimeAdEvent = null,
                                halftimeChoiceResolved = null,
                                halftimeControversyTriggered = false,
                                lastSuperBowlSnowGame = false,
                                activeGame7JackpotAlert = null,
                                totalPlayoffGateMillionsThisSeason = 0L,
                                totalPlayoffTvJackpotMillionsThisSeason = 0L,
                                lastSummary = if (isDirectFinals) {
                                    "Neutral-Site Super Bowl Finals set for ${hostBid?.cityName ?: "Host City"} after 2-week Bye."
                                } else {
                                    "Single-Elimination bracket underway toward Neutral-Site Super Bowl (${hostBid?.cityName ?: "Host TBD"})."
                                }
                            ),
                            worldChampionshipState = resultState.worldChampionshipState.copy(
                                isIntercontinentalEnabled = false,
                                stage = WorldChampionshipStage.INACTIVE
                            ),
                            recentNews = (listOf(bracket.second) + resultState.recentNews).take(20)
                        )
                    }
                    val seedCount = calculatePlayoffSeeds(resultState.franchises, resultState.ruleBook.playoffRules).size
                    _seasonProgressionEvents.tryEmit(
                        SeasonProgressionEvent.PlayoffsLocked(resultState.currentYear, seedCount)
                    )
                    emitDashboardSnackbar(
                        DashboardSnackbarEvent(
                            id = "snack_playoffs_${resultState.currentYear}",
                            type = DashboardAlertType.SEASON_MILESTONE,
                            severity = DashboardAlertSeverity.INFO,
                            message = "Playoffs Locked: Top $seedCount teams qualify for the ${resultState.currentYear} (${ensuredPlayoffSys.seriesFormat.shortBadge}) bracket!",
                            actionLabel = "Table",
                            targetRoute = DashboardSnackbarRoute.STANDINGS
                        )
                    )
                }
            }
        }

        val upcomingWeekMatches = if (nextPhase != SeasonPhase.PLAYOFFS) {
            ScheduleCalendarEngine.buildWeekMatchesFromPlan(
                plan = resultState.seasonScheduleState.activeSeasonSchedule,
                week = nextWeek,
                franchises = resultState.franchises,
                rivalries = resultState.rivalries,
                cities = resultState.cities,
                sportType = sport
            )
        } else {
            resultState.playoffMatches.filter { !it.isPlayed }
        }
        val officiatingEval = OfficiatingEngine.evaluateWeekOfficiating(
            state = resultState.officiatingState,
            playedMatches = annotatedPlayedMatches,
            nextMatches = upcomingWeekMatches,
            franchises = resultState.franchises,
            currentWeek = week,
            seasonYear = resultState.currentYear,
            isPlayoffs = false
        )
        resultState = resultState.copy(
            franchises = officiatingEval.updatedFranchises,
            officiatingState = officiatingEval.updatedState,
            leagueIntegrityScore = (resultState.leagueIntegrityScore + officiatingEval.integrityDelta).coerceIn(0, 100),
            cashReservesMillions = (resultState.cashReservesMillions - officiatingEval.weeklyTechOpsCostMillions).coerceAtLeast(-500L)
        )
        officiatingEval.newIncidents.firstOrNull {
            it.severity == BlownCallSeverity.HIGH_PROFILE || it.severity == BlownCallSeverity.PLAYOFF_SCANDAL
        }?.let { scandal ->
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_ref_${scandal.id}",
                    type = DashboardAlertType.OFFICIATING_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Officiating Backlash: ${scandal.callDescription} in ${scandal.matchupTitle}",
                    actionLabel = "Inspect",
                    targetRoute = DashboardSnackbarRoute.OFFICIATING
                )
            )
        } ?: if (officiatingEval.updatedState.unionState.lockoutRisk >= 65) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_ref_union_${resultState.currentYear}_w$week",
                    type = DashboardAlertType.OFFICIATING_ALERT,
                    severity = DashboardAlertSeverity.WARNING,
                    message = "Ref Union Alert: NLOA lockout threat at ${officiatingEval.updatedState.unionState.lockoutRisk}%!",
                    actionLabel = "Resolve",
                    targetRoute = DashboardSnackbarRoute.OFFICIATING
                )
            )
        } else Unit

        val disciplinaryTick = DisciplinaryEngine.generateWeeklyInfractions(
            state = resultState.disciplinaryState,
            franchises = resultState.franchises,
            playedMatches = annotatedPlayedMatches,
            ruleBook = resultState.ruleBook,
            sportType = sport,
            seasonYear = resultState.currentYear,
            week = week
        )
        val (postSuspFranchises, postSuspCareers) = PlayerCareerEngine.syncSuspensionMilestones(
            beforeFranchises = resultState.franchises,
            afterFranchises = disciplinaryTick.updatedFranchises,
            careers = resultState.playerCareers,
            seasonYear = resultState.currentYear,
            week = week,
            leagueName = resultState.leagueName,
            reasonPrefix = "Weekly Disciplinary Infraction"
        )
        resultState = resultState.copy(
            franchises = postSuspFranchises,
            playerCareers = postSuspCareers,
            disciplinaryState = disciplinaryTick.updatedState
        )
        disciplinaryTick.newIncidents.firstOrNull {
            it.severity == InfractionSeverity.SEVERE || it.severity == InfractionSeverity.CRITICAL
        }?.let { urgentCase ->
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_disc_${urgentCase.id}",
                    type = DashboardAlertType.DISCIPLINARY_ALERT,
                    severity = if (urgentCase.severity == InfractionSeverity.CRITICAL) DashboardAlertSeverity.CRITICAL else DashboardAlertSeverity.WARNING,
                    message = "Disciplinary Hearing (${urgentCase.caseCode}): ${urgentCase.playerName} — ${urgentCase.incidentTitle}",
                    actionLabel = "Rule Now",
                    targetRoute = DashboardSnackbarRoute.DISCIPLINARY_DESK
                )
            )
        }

        val (followUpCrisisState, followUpDilemma) = CrisisEngine.buildCrisisForWeekOrFollowUp(
            crisisState = resultState.crisisState,
            sportType = sport,
            franchises = resultState.franchises,
            activeBroadcast = resultState.activeBroadcast,
            activeSponsorship = resultState.activeSponsorship,
            cities = resultState.cities,
            leagueIntegrityScore = resultState.leagueIntegrityScore,
            unionAgreement = resultState.unionAgreement,
            officiatingState = resultState.officiatingState,
            seasonYear = resultState.currentYear,
            week = week,
            allowFreshCrisis = false
        )
        if (followUpDilemma?.isBranchFollowUp == true) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_crisis_${followUpDilemma.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Fallout Escalated: ${followUpDilemma.title} (from prior decision)",
                    actionLabel = "Timeline",
                    targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                )
            )
        }
        val postRebuildFranchisesById = if (facilityTick.rebuiltStadiumTeamIds.isNotEmpty()) {
            resultState.franchises.associateBy { it.id }
        } else emptyMap()
        val postRebuildStadiumState = facilityTick.rebuiltStadiumTeamIds.fold(resultState.stadiumDealState) { acc, teamId ->
            val rebuilt = postRebuildFranchisesById[teamId] ?: return@fold acc
            StadiumDealEngine.enqueueNamingRightsOfferForFranchise(
                currentState = acc,
                franchise = rebuilt,
                seasonYear = resultState.currentYear,
                triggerReason = NamingRightsTriggerReason.NEW_STADIUM_BUILT,
                allFranchises = resultState.franchises
            )
        }
        var postScandalLeagueSponsors = disciplinaryTick.newIncidents.fold(resultState.leagueSponsors) { acc, incident ->
            LeagueSponsorsEngine.evaluateScandalForUltimatum(
                currentState = acc,
                scandalSourceTitle = "${incident.playerName} • ${incident.incidentTitle}",
                scandalSummary = incident.incidentSummary,
                seasonYear = resultState.currentYear,
                weekNumber = week,
                relatedIncident = incident
            )
        }
        if (followUpDilemma != null) {
            postScandalLeagueSponsors = LeagueSponsorsEngine.evaluateScandalForUltimatum(
                currentState = postScandalLeagueSponsors,
                scandalSourceTitle = followUpDilemma.title,
                scandalSummary = followUpDilemma.description,
                seasonYear = resultState.currentYear,
                weekNumber = week
            )
        }
        val scandalExtraHeadlines = mutableListOf<String>()
        var scandalIntegrityDelta = 0
        var scandalOwnerDelta = 0
        var scandalSentimentDelta = 0
        var scandalFranchises = resultState.franchises

        val countdownOutcome = LeagueScandalEngine.tickScandalCountdownOnAdvanceWeek(
            sponsorsState = postScandalLeagueSponsors,
            seasonYear = resultState.currentYear,
            weekNumber = week
        )
        if (countdownOutcome != null) {
            postScandalLeagueSponsors = countdownOutcome.updatedSponsorsState
            scandalExtraHeadlines.add(countdownOutcome.headline)
            if (countdownOutcome.penaltyApplied) {
                scandalIntegrityDelta += countdownOutcome.integrityDelta
                scandalOwnerDelta += countdownOutcome.ownerApprovalDelta
                scandalSentimentDelta += countdownOutcome.fanSentimentDelta
                scandalFranchises = scandalFranchises.map { team ->
                    team.copy(
                        fanMorale = (team.fanMorale + countdownOutcome.fanSentimentDelta).coerceIn(5, 99),
                        fanLoyalty = (team.fanLoyalty + (countdownOutcome.fanSentimentDelta / 2)).coerceIn(5, 100),
                        ownership = team.ownership.copy(
                            ownerApproval = (team.ownership.ownerApproval + countdownOutcome.ownerApprovalDelta).coerceIn(5, 100)
                        )
                    )
                }
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_scandal_penalty_${resultState.currentYear}_w$week",
                        type = DashboardAlertType.CRISIS_ALERT,
                        severity = DashboardAlertSeverity.CRITICAL,
                        message = countdownOutcome.headline,
                        actionLabel = "Sponsors",
                        targetRoute = DashboardSnackbarRoute.LEAGUE_SPONSORS
                    )
                )
            }
        }

        // Advance active Stage 2 escalations for existing storylines (auto Stage 1 is governed by AnnualRandomEventEngine)
        val endorsementEval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = resultState.endorsementCrisis,
            leagueSponsors = postScandalLeagueSponsors,
            franchises = scandalFranchises,
            seasonYear = resultState.currentYear,
            week = week,
            regularSeasonWeeks = regWeeks,
            allowAutoTriggerStage1 = false
        )
        postScandalLeagueSponsors = endorsementEval.updatedSponsorsState
        endorsementEval.headline?.let { headline ->
            scandalExtraHeadlines.add(headline)
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_endorse_${resultState.currentYear}_s${endorsementEval.updatedState.stage}_w$week",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = headline,
                    actionLabel = "Resolve",
                    targetRoute = DashboardSnackbarRoute.LEAGUE_SPONSORS
                )
            )
        }

        val (stage2RsnCrisis, rsnStage2Headline) = RsnCrisisEngine.evaluateRegularSeasonWeek(
            state = resultState.rsnCrisis,
            franchises = scandalFranchises,
            cities = resultState.cities,
            seasonYear = resultState.currentYear,
            week = week,
            regularSeasonWeeks = regWeeks,
            avoidSameWeekOverlap = endorsementEval.updatedState.isModalActive,
            allowAutoTriggerStage1 = false
        )
        rsnStage2Headline?.let { headline ->
            scandalExtraHeadlines.add(headline)
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_rsn_${resultState.currentYear}_s${stage2RsnCrisis.stage}_w$week",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = headline,
                    actionLabel = "Resolve",
                    targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                )
            )
        }

        // Unified Annual Random Event Engine: triggers 1 random Crisis Event / Crisis Storyline / League Scandal once per year in Weeks 1..4 without back-to-back repeats
        val annualEval = AnnualRandomEventEngine.evaluateRegularSeasonWeek(
            annualState = resultState.annualRandomEventState,
            seasonYear = resultState.currentYear,
            week = week,
            regularSeasonWeeks = regWeeks,
            sportType = sport,
            franchises = scandalFranchises,
            cities = resultState.cities,
            activeBroadcast = resultState.activeBroadcast,
            activeSponsorship = resultState.activeSponsorship,
            leagueIntegrityScore = resultState.leagueIntegrityScore,
            unionAgreement = resultState.unionAgreement,
            officiatingState = resultState.officiatingState,
            crisisState = followUpCrisisState,
            existingDilemmaThisWeek = followUpDilemma,
            sponsorsState = postScandalLeagueSponsors,
            endorsementCrisis = endorsementEval.updatedState,
            rsnCrisis = stage2RsnCrisis
        )
        val updatedCrisisState = annualEval.updatedCrisisState
        val triggeredDilemma = annualEval.triggeredDilemma
        postScandalLeagueSponsors = annualEval.updatedSponsorsState
        val updatedEndorsementCrisis = annualEval.updatedEndorsementCrisis
        val updatedRsnCrisis = annualEval.updatedRsnCrisis

        if (annualEval.triggered) {
            when (annualEval.selectedCategory) {
                AnnualEventCategory.CRISIS_EVENT -> {
                    val freshDilemma = triggeredDilemma
                    if (freshDilemma != null && freshDilemma != followUpDilemma) {
                        postScandalLeagueSponsors = LeagueSponsorsEngine.evaluateScandalForUltimatum(
                            currentState = postScandalLeagueSponsors,
                            scandalSourceTitle = freshDilemma.title,
                            scandalSummary = freshDilemma.description,
                            seasonYear = resultState.currentYear,
                            weekNumber = week
                        )
                    }
                }
                AnnualEventCategory.CRISIS_STORYLINE -> {
                    annualEval.headline?.let { headline ->
                        scandalExtraHeadlines.add(headline)
                        val route = if (updatedEndorsementCrisis.isModalActive) {
                            DashboardSnackbarRoute.LEAGUE_SPONSORS
                        } else {
                            DashboardSnackbarRoute.CRISIS_COMMAND
                        }
                        emitDashboardSnackbar(
                            DashboardSnackbarEvent(
                                id = "snack_annual_storyline_${resultState.currentYear}_w$week",
                                type = DashboardAlertType.CRISIS_ALERT,
                                severity = DashboardAlertSeverity.CRITICAL,
                                message = headline,
                                actionLabel = "Resolve",
                                targetRoute = route
                            )
                        )
                    }
                }
                AnnualEventCategory.LEAGUE_SCANDAL -> {
                    val incident = annualEval.triggeredScandal
                    if (incident != null) {
                        val scandalAlert = annualEval.headline ?: incident.title
                        scandalExtraHeadlines.add(scandalAlert)
                        scandalIntegrityDelta -= 3
                        scandalSentimentDelta -= 4
                        scandalFranchises = scandalFranchises.map { team ->
                            team.copy(fanMorale = (team.fanMorale - 4).coerceIn(5, 99))
                        }
                        emitDashboardSnackbar(
                            DashboardSnackbarEvent(
                                id = "snack_scandal_${incident.id}",
                                type = DashboardAlertType.CRISIS_ALERT,
                                severity = DashboardAlertSeverity.CRITICAL,
                                message = "${incident.title} — Intervene within ${incident.weeksUntilPenalty}w!",
                                actionLabel = "Sponsors",
                                targetRoute = DashboardSnackbarRoute.LEAGUE_SPONSORS
                            )
                        )
                    }
                }
                null -> Unit
            }
        }

        val crisisHeadline = triggeredDilemma?.let {
            val branchTag = if (it.isBranchFollowUp) "BRANCHING ESCALATION" else "CRISIS ALERT"
            "$branchTag [Stage ${it.stageNumber}/${it.totalStages}]: ${it.title}"
        }
        val finalDilemmaForWeek = if ((updatedEndorsementCrisis.isModalActive || updatedRsnCrisis.isModalActive) &&
            triggeredDilemma?.isBranchFollowUp == false
        ) {
            null
        } else {
            triggeredDilemma
        }
        val finalCrisisHeadline = if (finalDilemmaForWeek != null) crisisHeadline else null

        val (suspensionTickFranchises, coachReinstatedHeadlines) = HeadCoachEngine.tickWeeklyCoachSuspensions(scandalFranchises)
        val coachScandalEval = HeadCoachEngine.evaluateWeeklyCoachingScandal(
            coachingState = resultState.headCoachingState,
            franchises = suspensionTickFranchises,
            seasonYear = resultState.currentYear,
            weekNumber = week
        )
        scandalExtraHeadlines.addAll(coachReinstatedHeadlines)
        if (coachScandalEval.triggered && !coachScandalEval.headline.isNullOrBlank()) {
            scandalExtraHeadlines.add(coachScandalEval.headline)
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_coach_scandal_${resultState.currentYear}_w$week",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = coachScandalEval.headline,
                    actionLabel = "Rule",
                    targetRoute = DashboardSnackbarRoute.DISCIPLINARY_DESK
                )
            )
        }

        val regWinningTeamIds = annotatedPlayedMatches.filter { it.isPlayed }.mapNotNull { m ->
            when {
                m.homeScore > m.awayScore -> m.homeTeamId
                m.awayScore > m.homeScore -> m.awayTeamId
                else -> null
            }
        }
        val (winConflictState, winConflictFranchises, winConflictHeadlines) =
            LeagueReceivershipEngine.recordGameWinConflicts(
                state = resultState.receivershipState,
                franchises = suspensionTickFranchises,
                winningTeamIds = regWinningTeamIds
            )
        scandalExtraHeadlines.addAll(winConflictHeadlines)

        val receivershipTick = LeagueReceivershipEngine.tickWeeklyReceivership(
            state = winConflictState,
            franchises = winConflictFranchises,
            cities = resultState.cities,
            seasonYear = resultState.currentYear,
            weekNumber = week
        )
        val postTickReceivershipFranchises = receivershipTick.updatedFranchises
        scandalExtraHeadlines.addAll(receivershipTick.headlines)

        var nextReceivershipState = receivershipTick.updatedState
        if (nextReceivershipState.activeTakeoverCrisis == null &&
            nextReceivershipState.activeSaleAuction == null &&
            nextReceivershipState.activeTribunal == null
        ) {
            val rsnBankruptTeamId = if (rsnStage2Headline != null &&
                stage2RsnCrisis.pathChosen == RsnCrisisPath.REFUSE_AID
            ) {
                stage2RsnCrisis.affectedTeams.firstOrNull { id ->
                    postTickReceivershipFranchises.any { it.id == id && !it.isLeagueOwned }
                }
            } else null

            if (rsnStage2Headline != null && stage2RsnCrisis.pathChosen == RsnCrisisPath.REFUSE_AID) {
                val (takeoverState, takeoverHeadline) = LeagueReceivershipEngine.triggerTakeoverCrisis(
                    state = nextReceivershipState,
                    franchises = postTickReceivershipFranchises,
                    reason = ReceivershipTriggerReason.RSN_COLLAPSE_BANKRUPTCY,
                    seasonYear = resultState.currentYear,
                    weekNumber = week,
                    preferredFranchiseId = rsnBankruptTeamId
                )
                nextReceivershipState = takeoverState
                takeoverHeadline?.let { scandalExtraHeadlines.add(it) }
            } else if (!updatedEndorsementCrisis.isModalActive &&
                !updatedRsnCrisis.isModalActive &&
                !nextReceivershipState.hasActiveReceivership
            ) {
                val collapsedStadiumTeam = postTickReceivershipFranchises.firstOrNull {
                    !it.isLeagueOwned &&
                        it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL &&
                        it.stadiumAge > 28 &&
                        it.stadiumCondition < 38
                }
                if (collapsedStadiumTeam != null) {
                    val (stadiumTakeoverState, stadiumTakeoverHeadline) = LeagueReceivershipEngine.triggerTakeoverCrisis(
                        state = nextReceivershipState,
                        franchises = postTickReceivershipFranchises,
                        reason = ReceivershipTriggerReason.STADIUM_FAILURE_DEFAULT,
                        seasonYear = resultState.currentYear,
                        weekNumber = week,
                        preferredFranchiseId = collapsedStadiumTeam.id
                    )
                    nextReceivershipState = stadiumTakeoverState
                    stadiumTakeoverHeadline?.let { scandalExtraHeadlines.add(it) }
                } else {
                    val (scandalTakeoverState, scandalTakeoverHeadline) = LeagueReceivershipEngine.maybeTriggerOwnerScandalTakeover(
                        state = nextReceivershipState,
                        franchises = postTickReceivershipFranchises,
                        seasonYear = resultState.currentYear,
                        weekNumber = week
                    )
                    nextReceivershipState = scandalTakeoverState
                    scandalTakeoverHeadline?.let { scandalExtraHeadlines.add(it) }
                }
            }
        }

        val postReceivershipCash = (resultState.cashReservesMillions - receivershipTick.weeklyCashLossMillions).coerceAtLeast(-500L)
        val (postTribunalReceivershipState, tribunalHeadline) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
            state = nextReceivershipState,
            franchises = postTickReceivershipFranchises,
            cashReservesMillions = postReceivershipCash,
            fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            seasonYear = resultState.currentYear,
            weekNumber = week
        )
        nextReceivershipState = postTribunalReceivershipState
        if (tribunalHeadline != null) {
            scandalExtraHeadlines.add(0, tribunalHeadline)
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_tribunal_${resultState.currentYear}_w$week",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = tribunalHeadline,
                    actionLabel = "Tribunal",
                    targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                )
            )
        } else if (receivershipTick.openedAuction != null) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_receivership_auction_${receivershipTick.openedAuction.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Franchise Sale Auction ready for ${receivershipTick.openedAuction.franchiseName}!",
                    actionLabel = "Auction",
                    targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                )
            )
        } else if (receivershipTick.triggeredVeto != null) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_receivership_veto_${receivershipTick.triggeredVeto.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.WARNING,
                    message = receivershipTick.triggeredVeto.headline,
                    actionLabel = "Review",
                    targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                )
            )
        } else {
            nextReceivershipState.activeTakeoverCrisis?.let { crisisEv ->
                if (crisisEv.weekNumber == week && crisisEv.seasonYear == resultState.currentYear) {
                    emitDashboardSnackbar(
                        DashboardSnackbarEvent(
                            id = "snack_takeover_${crisisEv.id}",
                            type = DashboardAlertType.CRISIS_ALERT,
                            severity = DashboardAlertSeverity.CRITICAL,
                            message = crisisEv.headline,
                            actionLabel = "Takeover",
                            targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                        )
                    )
                }
            }
        }

        val nextPrControlState = state.prDamageControlState.advanceTurn()
        val nextOwnerApproval = (resultState.ownerApprovalRating + scandalOwnerDelta + receivershipTick.ownerApprovalDelta).coerceIn(5, 100)
        val factionApprovals = OwnerGovernanceEngine.computeFactionApprovals(
            franchises = postTickReceivershipFranchises,
            fallbackApproval = nextOwnerApproval
        )
        val prevFxId = resultState.internationalOperationsState.activeCurrencySqueeze?.id
        val prevBorderId = resultState.internationalOperationsState.activeBorderDelayEvent?.id
        val afterFxOps = InternationalOperationsEngine.evaluateSeasonalCurrencyExchangeSqueeze(
            opsState = resultState.internationalOperationsState,
            franchises = postTickReceivershipFranchises,
            cities = resultState.cities,
            seasonYear = resultState.currentYear,
            weekNumber = week
        )
        val newFxEvent = afterFxOps.activeCurrencySqueeze
        if (newFxEvent != null && newFxEvent.id != prevFxId) {
            scandalExtraHeadlines.add(0, newFxEvent.headline)
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_fx_${newFxEvent.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.WARNING,
                    message = newFxEvent.headline,
                    actionLabel = "Resolve",
                    targetRoute = DashboardSnackbarRoute.FINANCES
                )
            )
        }
        val borderTargetMatches = upcomingWeekMatches.ifEmpty { annotatedPlayedMatches }
        val afterBorderOps = InternationalOperationsEngine.evaluateWeeklyBorderVisaCustomsDelay(
            opsState = afterFxOps,
            weekMatches = borderTargetMatches,
            franchises = postTickReceivershipFranchises,
            cities = resultState.cities,
            seasonYear = resultState.currentYear,
            weekNumber = week
        )
        val newBorderEvent = afterBorderOps.activeBorderDelayEvent
        if (newBorderEvent != null && newBorderEvent.id != prevBorderId) {
            scandalExtraHeadlines.add(0, newBorderEvent.headline)
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_border_${newBorderEvent.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.WARNING,
                    message = newBorderEvent.headline,
                    actionLabel = "Clear",
                    targetRoute = DashboardSnackbarRoute.STANDINGS
                )
            )
        }

        val rematchRetaliationOutcome = RetaliationCrisisEngine.onWeekMatchesSimulated(
            state = resultState.retaliationCrisisState,
            franchises = postTickReceivershipFranchises,
            playedThisWeek = resultState.currentWeekMatches,
            allSeasonMatches = resultState.currentSeasonPlayedMatches,
            scheduleState = resultState.seasonScheduleState,
            sportType = sport,
            seasonYear = resultState.currentYear,
            week = week,
            ruleBook = resultState.ruleBook
        )
        rematchRetaliationOutcome.headline?.let { headline ->
            scandalExtraHeadlines.add(0, headline)
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_retaliation_s2_${resultState.currentYear}_w$week",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = headline,
                    actionLabel = "Rule",
                    targetRoute = DashboardSnackbarRoute.STANDINGS
                )
            )
        }
        val midSeasonRetaliationTrigger = if (!rematchRetaliationOutcome.stage2Triggered &&
            resultState.extendedNettingCrisisState.activeCrisis == null &&
            !updatedEndorsementCrisis.isModalActive &&
            !updatedRsnCrisis.isModalActive &&
            resultState.crisisDirectorState.activeArc == null
        ) {
            RetaliationCrisisEngine.evaluateMidSeasonTrigger(
                state = rematchRetaliationOutcome.updatedState,
                franchises = rematchRetaliationOutcome.updatedFranchises,
                rivalries = resultState.rivalries,
                scheduleState = rematchRetaliationOutcome.updatedScheduleState,
                sportType = sport,
                seasonYear = resultState.currentYear,
                week = week,
                regularSeasonWeeks = regWeeks,
                forceTrigger = false
            )
        } else {
            RetaliationTriggerResult(
                triggered = false,
                updatedState = rematchRetaliationOutcome.updatedState,
                updatedFranchises = rematchRetaliationOutcome.updatedFranchises
            )
        }
        midSeasonRetaliationTrigger.headline?.let { headline ->
            scandalExtraHeadlines.add(0, headline)
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_retaliation_s1_${resultState.currentYear}_w$week",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = headline,
                    actionLabel = "Crisis",
                    targetRoute = DashboardSnackbarRoute.STANDINGS
                )
            )
        }

        val extendedNettingEval = if (resultState.extendedNettingCrisisState.activeCrisis != null ||
            (midSeasonRetaliationTrigger.updatedState.activeCrisis == null &&
                !rematchRetaliationOutcome.stage2Triggered &&
                !midSeasonRetaliationTrigger.triggered &&
                !updatedEndorsementCrisis.isModalActive &&
                !updatedRsnCrisis.isModalActive &&
                resultState.crisisDirectorState.activeArc == null &&
                resultState.civicRiotCrisisState.activeCrisis == null)
        ) {
            ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
                state = resultState.extendedNettingCrisisState,
                franchises = midSeasonRetaliationTrigger.updatedFranchises,
                weekMatches = rematchRetaliationOutcome.updatedPlayedMatches,
                activeBroadcast = resultState.activeBroadcast,
                sportType = sport,
                seasonYear = resultState.currentYear,
                week = week
            )
        } else {
            ExtendedNettingWeekEvaluation(updatedState = resultState.extendedNettingCrisisState)
        }
        extendedNettingEval.headline?.let { headline ->
            scandalExtraHeadlines.add(0, headline)
            val snackSuffix = if (extendedNettingEval.activatedStage2) "s2" else "s1"
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_extended_netting_${snackSuffix}_${resultState.currentYear}_w$week",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = headline,
                    actionLabel = "Crisis",
                    targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                )
            )
        }

        val canRollDirectorArc = resultState.crisisDirectorState.activeArc == null &&
            !extendedNettingEval.triggeredStage1 &&
            extendedNettingEval.updatedState.activeCrisis == null &&
            midSeasonRetaliationTrigger.updatedState.activeCrisis == null &&
            !rematchRetaliationOutcome.stage2Triggered &&
            !midSeasonRetaliationTrigger.triggered &&
            !updatedEndorsementCrisis.isModalActive &&
            !updatedRsnCrisis.isModalActive &&
            resultState.civicRiotCrisisState.activeCrisis == null &&
            finalDilemmaForWeek == null &&
            week in 6..13 &&
            resultState.crisisDirectorState.completedArcYears.values.none { it == resultState.currentYear }

        val (postDirectorCdState, directorHeadline) = if (canRollDirectorArc) {
            val roll = kotlin.math.abs(resultState.currentYear * 31 + week * 17 + resultState.franchises.sumOf { it.wins }) % 100
            if (roll < 10) {
                val eligibleArcs = listOf(
                    CrisisDirectorArcType.REPLACEMENT_REFS,
                    CrisisDirectorArcType.PARTY_YACHT_SCANDAL,
                    CrisisDirectorArcType.SUPERTEAM_TAMPERING,
                    CrisisDirectorArcType.PED_RECORD_SCANDAL
                ).filter { arcType ->
                    resultState.crisisDirectorState.completedArcYears[arcType.name] != resultState.currentYear
                }
                val chosen = eligibleArcs.getOrNull(roll % eligibleArcs.size.coerceAtLeast(1))
                if (chosen != null) {
                    CrisisDirectorEngine.triggerArc(
                        state = resultState.crisisDirectorState,
                        arcType = chosen,
                        franchises = midSeasonRetaliationTrigger.updatedFranchises,
                        cities = resultState.cities,
                        seasonYear = resultState.currentYear,
                        weekNumber = week,
                        sportType = sport,
                        seasonPlayedMatches = rematchRetaliationOutcome.updatedAllSeasonMatches
                    )
                } else resultState.crisisDirectorState to null
            } else resultState.crisisDirectorState to null
        } else {
            resultState.crisisDirectorState to null
        }
        directorHeadline?.let { headline ->
            scandalExtraHeadlines.add(0, headline)
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_cd_mid_${resultState.currentYear}_w$week",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = headline,
                    actionLabel = "Resolve",
                    targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                )
            )
        }

        resultState = resultState.copy(
            franchises = midSeasonRetaliationTrigger.updatedFranchises,
            currentWeekMatches = rematchRetaliationOutcome.updatedPlayedMatches,
            currentSeasonPlayedMatches = rematchRetaliationOutcome.updatedAllSeasonMatches,
            seasonScheduleState = rematchRetaliationOutcome.updatedScheduleState,
            headCoachingState = coachScandalEval.updatedCoachingState,
            receivershipState = nextReceivershipState,
            cashReservesMillions = postReceivershipCash,
            crisisState = updatedCrisisState,
            activeDilemma = finalDilemmaForWeek,
            stadiumDealState = postRebuildStadiumState,
            leagueSponsors = postScandalLeagueSponsors,
            endorsementCrisis = updatedEndorsementCrisis,
            rsnCrisis = updatedRsnCrisis,
            crisisDirectorState = postDirectorCdState,
            retaliationCrisisState = midSeasonRetaliationTrigger.updatedState,
            extendedNettingCrisisState = extendedNettingEval.updatedState,
            annualRandomEventState = annualEval.updatedAnnualState,
            prDamageControlState = nextPrControlState,
            internationalOperationsState = afterBorderOps,
            leagueIntegrityScore = (resultState.leagueIntegrityScore + scandalIntegrityDelta).coerceIn(0, 100),
            ownerApprovalRating = nextOwnerApproval,
            smallMarketApproval = factionApprovals.smallMarketApproval,
            bigMarketApproval = factionApprovals.bigMarketApproval
        )

        val triggerEval = evaluateLaborUnionTriggers(
            state = resultState,
            revenueBreakdown = revenueBreakdown,
            justRolledSeason = false
        )

        val compiledNews = (
            scandalExtraHeadlines +
                frenzyTick.newsHeadlines +
                triggerEval.headlines +
                listOfNotNull(finalCrisisHeadline) +
                disciplinaryTick.headlines +
                officiatingEval.headlines +
                minorWeekTick.headlines +
                fatigueUpdate.headlines +
                faSweep.headlines +
                facilityTick.headlines +
                loyaltyResult.headlines +
                rivalryResult.headlines +
                regInsuranceEval.headlines +
                injurySim.headlines +
                recoveryTick.clearanceHeadlines +
                statsResult.brokenAlerts +
                listOfNotNull(potwHeadline, tradeNewsHeadline, extraNews, newsMessage) +
                resultState.recentNews
            ).take(20)

        _simulationState.update {
            it.copy(
                lastRevenueBreakdown = revenueBreakdown,
                financialSnapshots = updatedSnapshots,
                lastProgressionEvent = SeasonProgressionEvent.WeekSimulated(
                    year = state.currentYear,
                    simulatedWeek = week,
                    nextWeek = nextWeek,
                    nextPhase = nextPhase,
                    netCashFlowMillions = revenueBreakdown.netCashFlowMillions
                )
            )
        }
        _seasonProgressionEvents.tryEmit(
            SeasonProgressionEvent.WeekSimulated(
                year = state.currentYear,
                simulatedWeek = week,
                nextWeek = nextWeek,
                nextPhase = nextPhase,
                netCashFlowMillions = revenueBreakdown.netCashFlowMillions
            )
        )

        val periodicBroadcastResult = if (
            week % 3 == 0 &&
            BroadcastBiddingEngine.shouldRunAutomaticBackgroundBidding(
                session = resultState.broadcastBiddingSession,
                activeBroadcast = resultState.activeBroadcast,
                broadcastDeals = resultState.broadcastDeals
            )
        ) {
            BroadcastBiddingEngine.receivePeriodicRivalBid(
                session = resultState.broadcastBiddingSession,
                currentContract = resultState.activeBroadcast,
                teamCount = resultState.franchises.size,
                playerRevenueSharePct = resultState.unionAgreement.playerRevenueSharePct,
                currentFanbaseMillions = resultState.totalLeagueFanbaseMillions,
                currentYear = resultState.currentYear,
                weekNumber = week
            )
        } else null

        if (periodicBroadcastResult != null && periodicBroadcastResult.headline != null) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_tv_bid_${resultState.currentYear}_w$week",
                    type = if (periodicBroadcastResult.exclusivityJustExpired) DashboardAlertType.CRISIS_ALERT else DashboardAlertType.FINANCIAL_MILESTONE,
                    severity = if (periodicBroadcastResult.exclusivityJustExpired) DashboardAlertSeverity.CRITICAL else DashboardAlertSeverity.INFO,
                    message = periodicBroadcastResult.headline,
                    actionLabel = "Bids",
                    targetRoute = DashboardSnackbarRoute.BROADCAST_WAR_ROOM
                )
            )
        }

        val updatedActiveBroadcast = if (periodicBroadcastResult?.exclusivityJustExpired == true && resultState.activeBroadcast.hasExclusivity) {
            resultState.activeBroadcast.copy(
                hasExclusivity = false,
                exclusivityLostPenaltyPct = BroadcastBiddingEngine.EXPIRY_REVENUE_PENALTY_PCT
            )
        } else {
            resultState.activeBroadcast
        }
        val postBroadcastFanbase = if (periodicBroadcastResult?.exclusivityJustExpired == true) {
            (Math.round((resultState.totalLeagueFanbaseMillions * 0.96) * 100.0) / 100.0).coerceAtLeast(1.0)
        } else {
            resultState.totalLeagueFanbaseMillions
        }

        val finalPreTrendState = resultState.copy(
            unionAgreement = triggerEval.updatedUnionAgreement,
            activeLaborTrigger = triggerEval.triggeredEvent ?: resultState.activeLaborTrigger,
            activeLaborNegotiationOverlay = triggerEval.negotiationOverlay ?: resultState.activeLaborNegotiationOverlay,
            laborTriggerHistory = _simulationState.value.laborTriggerHistory,
            broadcastBiddingSession = periodicBroadcastResult?.updatedSession ?: resultState.broadcastBiddingSession,
            activeBroadcast = updatedActiveBroadcast,
            totalLeagueFanbaseMillions = postBroadcastFanbase,
            recentNews = (listOfNotNull(periodicBroadcastResult?.headline) + compiledNews).take(20)
        )
        val updatedFanSentimentBase = FanSentimentEngine.runWeeklyBroadcastPulse(
            currentState = finalPreTrendState.fanSentimentState,
            franchises = finalPreTrendState.franchises,
            sportType = sport,
            seasonYear = finalPreTrendState.currentYear,
            weekNumber = week
        )
        val updatedFanSentiment = if (scandalSentimentDelta != 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = updatedFanSentimentBase,
                category = FanDecisionCategory.CRISIS_RULING,
                decisionTitle = if (countdownOutcome?.penaltyApplied == true) "Unaddressed Scandal Fallout" else "League Scandal Fallout",
                decisionSummary = scandalExtraHeadlines.firstOrNull() ?: "League scandal rattled sponsors and fan confidence.",
                casualDelta = scandalSentimentDelta,
                dieHardDelta = scandalSentimentDelta,
                franchiseName = finalPreTrendState.leagueName,
                cityName = finalPreTrendState.franchises.firstOrNull()?.cityName ?: "National",
                sportType = sport,
                seasonYear = finalPreTrendState.currentYear,
                weekNumber = week,
                seedOffset = week + 41
            )
        } else {
            updatedFanSentimentBase
        }
        val securityRefreshedPreTrend = finalPreTrendState.copy(
            fanSentimentState = updatedFanSentiment,
            jobSecurityLegacyState = JobSecurityLegacyEngine.recalculateLiveSecurity(
                current = finalPreTrendState.jobSecurityLegacyState,
                input = finalPreTrendState.toPerformanceInput(),
                eventNote = "Week $week metrics logged (${finalPreTrendState.jobSecurityLegacyState.latestBreakdown.compositeApprovalScore}% coalition index)."
            )
        )
        val updatedTrends = appendDashboardTrendPoint(
            state = securityRefreshedPreTrend,
            periodLabel = "W$week",
            eventTag = "sim_w$week"
        )
        return securityRefreshedPreTrend.copy(dashboardTrends = updatedTrends)
    }

    private fun simulateAllStarWeek(state: LeagueUiState): LeagueUiState {
        val recoveryTick = InjuryEngine.advanceWeeklyRecovery(state.franchises)
        val facilityTick = FacilityEngine.advanceWeeklyConstruction(recoveryTick.updatedFranchises)
        val faSweep = FreeAgencyEngine.runAutomaticFreeAgencySweep(
            franchises = facilityTick.updatedFranchises,
            freeAgentPool = state.freeAgentPool,
            sportType = state.sportType,
            ruleBook = state.ruleBook,
            unionAgreement = state.unionAgreement,
            week = state.currentWeek,
            seasonYear = state.currentYear,
            maxSigningsPerSweep = 2,
            urgentOnly = false
        )
        val simulationOutcome = AllStarEngine.simulateAllStarFestivities(
            state = state.copy(franchises = faSweep.updatedFranchises),
            isDressRehearsal = false
        )
        val adjustedFranchises = TravelFatigueMarketEngine.applyByeRecoveryAll(
            faSweep.updatedFranchises.map { team ->
                team.copy(
                    fanMorale = (team.fanMorale + simulationOutcome.moraleDelta).coerceIn(25, 99),
                    fanLoyalty = (team.fanLoyalty + simulationOutcome.loyaltyDelta).coerceIn(15, 100)
                )
            }
        )
        val updatedUnion = state.unionAgreement.copy(
            strikeRisk = (state.unionAgreement.strikeRisk + simulationOutcome.strikeRiskDelta).coerceIn(0, 100)
        )
        val nextMatches = ScheduleCalendarEngine.buildWeekMatchesFromPlan(
            plan = state.seasonScheduleState.activeSeasonSchedule,
            week = state.currentWeek,
            franchises = adjustedFranchises,
            rivalries = state.rivalries,
            cities = state.cities,
            sportType = state.sportType
        )
        val postAllStarStadiumState = facilityTick.rebuiltStadiumTeamIds.fold(state.stadiumDealState) { acc, teamId ->
            val rebuilt = adjustedFranchises.find { it.id == teamId } ?: return@fold acc
            StadiumDealEngine.enqueueNamingRightsOfferForFranchise(
                currentState = acc,
                franchise = rebuilt,
                seasonYear = state.currentYear,
                triggerReason = NamingRightsTriggerReason.NEW_STADIUM_BUILT,
                allFranchises = adjustedFranchises
            )
        }
        val nextState = state.copy(
            seasonPhase = SeasonPhase.REGULAR_SEASON,
            franchises = adjustedFranchises,
            freeAgentPool = faSweep.updatedPool,
            freeAgentSignings = (faSweep.newSignings + state.freeAgentSignings).take(40),
            unionAgreement = updatedUnion,
            stadiumDealState = postAllStarStadiumState,
            cashReservesMillions = state.cashReservesMillions + simulationOutcome.netRevenueMillions,
            totalLeagueFanbaseMillions = Math.round((state.totalLeagueFanbaseMillions + simulationOutcome.fanbaseGainMillions) * 100.0) / 100.0,
            leagueValuationMillions = state.leagueValuationMillions + simulationOutcome.valuationGainMillions + facilityTick.totalLeagueValuationGainMillions,
            allStarRedesignState = simulationOutcome.updatedRedesignState,
            prDamageControlState = state.prDamageControlState.advanceTurn(),
            currentWeekMatches = nextMatches,
            recentNews = (listOf(simulationOutcome.headline) + faSweep.headlines + facilityTick.headlines + recoveryTick.clearanceHeadlines + state.recentNews).take(20)
        )
        _seasonProgressionEvents.tryEmit(SeasonProgressionEvent.AllStarShowcaseCompleted(state.currentYear, simulationOutcome.netRevenueMillions))
        val allStarSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = nextState.fanSentimentState,
            category = FanDecisionCategory.ALL_STAR_SCHEDULE,
            decisionTitle = "All-Star Showcase (${state.allStarRedesignState.selectedFormat.displayName})",
            decisionSummary = simulationOutcome.headline,
            casualDelta = (simulationOutcome.moraleDelta + 2).coerceIn(1, 6),
            dieHardDelta = simulationOutcome.loyaltyDelta.coerceIn(-3, 5),
            franchiseName = state.leagueName,
            cityName = state.allStarRedesignState.hostCityName,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            seedOffset = state.currentYear + 11
        )
        val securityNextState = nextState.copy(
            fanSentimentState = allStarSentiment,
            jobSecurityLegacyState = JobSecurityLegacyEngine.recalculateLiveSecurity(
                current = nextState.jobSecurityLegacyState,
                input = nextState.toPerformanceInput(),
                eventNote = "All-Star Showcase complete: ${simulationOutcome.recap.actualViewersMillions}M viewers boosted Media & Fan standing."
            )
        )
        val updatedTrends = appendDashboardTrendPoint(
            state = securityNextState,
            periodLabel = "AllStar",
            eventTag = "allstar_w${state.currentWeek}"
        )
        return securityNextState.copy(dashboardTrends = updatedTrends)
    }

    private fun simulatePlayoffWeek(state: LeagueUiState): LeagueUiState {
        val sport = state.sportType
        val baseScore = sport.baseScoreScale
        val unplayed = state.playoffMatches.filter { !it.isPlayed }
        if (unplayed.isEmpty()) return state

        val effectiveSeriesFormat = state.ruleBook.playoffRules.seriesFormat
        val isWorldFinalsBestOf7 = state.worldChampionshipState.isIntercontinentalEnabled &&
            state.worldChampionshipState.stage == WorldChampionshipStage.WORLD_FINALS &&
            state.worldChampionshipState.selectedFormat == WorldChampionshipFormat.BEST_OF_7_2_3_2
        val seriesModeActiveThisRound = effectiveSeriesFormat == PlayoffSeriesFormat.BEST_OF_7_SERIES || isWorldFinalsBestOf7
        val ensuredPlayoffSys = PlayoffSystemEngine.ensureHostBidsForSeason(
            state = state.playoffSystemState.copy(seriesFormat = effectiveSeriesFormat),
            seasonYear = state.currentYear,
            cities = state.cities,
            franchises = state.franchises,
            sportType = sport
        )
        val firstUnplayedRound = unplayed.first().roundName
        val isFinalTitleMatch = firstUnplayedRound.startsWith("Championship Finals") ||
            firstUnplayedRound == "World Super Bowl Finals" ||
            firstUnplayedRound == "World Final Four Championship"
        val isSingleElimFinalsPending = !seriesModeActiveThisRound &&
            unplayed.size == 1 &&
            isFinalTitleMatch

        // 2-Week Super Bowl Bye: resets finalists' fatigue to 0 & triggers Halftime Show & Ad Auction
        if (isSingleElimFinalsPending && ensuredPlayoffSys.superBowlByeWeeksRemaining > 0) {
            val finalsMatch = unplayed.first()
            val finalistIds = setOf(finalsMatch.homeTeamId, finalsMatch.awayTeamId)
            val byeRecovery = InjuryEngine.advanceWeeklyRecovery(state.franchises)
            val byeFacility = FacilityEngine.advanceWeeklyConstruction(byeRecovery.updatedFranchises)
            val restedFranchises = byeFacility.updatedFranchises.map { team ->
                if (team.id in finalistIds) {
                    team.copy(fatigue = 0)
                } else {
                    team.copy(fatigue = (team.fatigue - 18).coerceAtLeast(0))
                }
            }
            val selectedHost = ensuredPlayoffSys.selectedHostBid
            val homeTeam = restedFranchises.find { it.id == finalsMatch.homeTeamId } ?: restedFranchises.firstOrNull()
            val awayTeam = restedFranchises.find { it.id == finalsMatch.awayTeamId } ?: restedFranchises.lastOrNull()
            val halftimeEvent = if (homeTeam != null && awayTeam != null) {
                PlayoffSystemEngine.buildHalftimeAdAuctionEvent(
                    seasonYear = state.currentYear,
                    hostBid = selectedHost,
                    home = homeTeam,
                    away = awayTeam
                )
            } else null
            val byeEndWeek = state.currentWeek + PlayoffSystemEngine.SUPER_BOWL_BYE_WEEKS
            val hostVenueLabel = selectedHost?.let { "${it.stadiumName} (${it.cityName})" } ?: finalsMatch.internationalVenueLabel
            val updatedFinalsMatches = state.playoffMatches.map { m ->
                if (m.id == finalsMatch.id) {
                    m.copy(
                        week = byeEndWeek,
                        internationalVenueLabel = hostVenueLabel
                    )
                } else m
            }
            val hostSummary = selectedHost?.let { "${it.cityName} (${it.archetype.badge})" } ?: "Neutral Site"
            val byeHeadline = "SUPER BOWL 2-WEEK BYE COMPLETE ($hostSummary): ${homeTeam?.teamFullName ?: "AFC"} & ${awayTeam?.teamFullName ?: "NFC"} fatigue reset to 0%! Halftime Show & Ad Auction is now open."
            val nextSys = ensuredPlayoffSys.copy(
                superBowlByeWeeksRemaining = 0,
                superBowlByeCompletedForYear = state.currentYear,
                activeHalftimeAdEvent = halftimeEvent,
                halftimeChoiceResolved = null,
                halftimeControversyTriggered = false,
                lastSummary = byeHeadline
            )
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_sb_bye_${state.currentYear}",
                    type = DashboardAlertType.FINANCIAL_MILESTONE,
                    severity = DashboardAlertSeverity.MILESTONE,
                    message = "2-Week Super Bowl Bye: Finalists at 0% fatigue! Set Halftime Show & Ad Auction before kickoff.",
                    actionLabel = "Halftime",
                    targetRoute = DashboardSnackbarRoute.STANDINGS
                )
            )
            val preTrendBye = state.copy(
                currentWeek = byeEndWeek,
                franchises = restedFranchises,
                playoffMatches = updatedFinalsMatches,
                playoffSystemState = nextSys,
                leagueValuationMillions = state.leagueValuationMillions + byeFacility.totalLeagueValuationGainMillions,
                prDamageControlState = state.prDamageControlState.advanceTurn(),
                recentNews = (listOf(byeHeadline) + byeRecovery.clearanceHeadlines + byeFacility.headlines + state.recentNews).take(20)
            )
            val updatedTrends = appendDashboardTrendPoint(
                state = preTrendBye,
                periodLabel = "SB Bye",
                eventTag = "sb_bye_${state.currentYear}"
            )
            return preTrendBye.copy(dashboardTrends = updatedTrends)
        }

        val committeeModifiers = RuleCommitteeEngine.computeSimulationModifiers(state.ruleCommitteeState, sport)
        val commScoreDelta = if (committeeModifiers.sportType == sport) committeeModifiers.scoringDeltaPerTeam else 0.0
        val commVar = if (committeeModifiers.sportType == sport) committeeModifiers.varianceDelta.coerceAtLeast(0) else 0

        val recoveryTick = InjuryEngine.advanceWeeklyRecovery(state.franchises)
        var workingPlayoffSys = ensuredPlayoffSys
        var halftimeAutoOutcome: HalftimeAdAuctionOutcome? = null
        if (isSingleElimFinalsPending && workingPlayoffSys.activeHalftimeAdEvent != null) {
            halftimeAutoOutcome = PlayoffSystemEngine.resolveHalftimeAdAuction(
                currentState = workingPlayoffSys,
                choice = HalftimeAdAuctionChoice.SAFE_FAMILY_BROADCAST
            )
            workingPlayoffSys = halftimeAutoOutcome.updatedState
        }

        val hostModResult = if (isSingleElimFinalsPending) {
            val fMatch = unplayed.first()
            PlayoffSystemEngine.applySuperBowlHostPreGameModifiers(
                hostBid = workingPlayoffSys.selectedHostBid,
                franchises = recoveryTick.updatedFranchises,
                homeTeamId = fMatch.homeTeamId,
                awayTeamId = fMatch.awayTeamId
            )
        } else null

        val recoveredFranchises = hostModResult?.updatedFranchises ?: recoveryTick.updatedFranchises
        if (seriesModeActiveThisRound && workingPlayoffSys.activeSeries.isEmpty()) {
            val bootstrapped = unplayed.mapNotNull { m ->
                val h = recoveredFranchises.find { it.id == m.homeTeamId }
                val a = recoveredFranchises.find { it.id == m.awayTeamId }
                if (h != null && a != null) {
                    val sid = m.seriesId ?: "ser_boot_${m.homeTeamId}_vs_${m.awayTeamId}"
                    PlayoffSeriesState(
                        seriesId = sid,
                        roundName = m.roundName.substringBefore(" • ").ifBlank { "Playoff Series" },
                        roundIndex = 1,
                        higherSeedId = h.id,
                        higherSeedName = h.teamFullName,
                        lowerSeedId = a.id,
                        lowerSeedName = a.teamFullName,
                        nextGameNumber = m.seriesGameNumber ?: 1,
                        gameMatchIds = listOf(m.id)
                    )
                } else null
            }
            workingPlayoffSys = workingPlayoffSys.copy(activeSeries = bootstrapped)
        }

        val roundWinners = mutableListOf<Franchise>()

        val playedCurrentRound = unplayed.mapNotNull { match ->
            val home = recoveredFranchises.find { it.id == match.homeTeamId } ?: return@mapNotNull null
            val away = recoveredFranchises.find { it.id == match.awayTeamId } ?: return@mapNotNull null
            val rivalryImpact = RivalryEngine.evaluateMatchupImpact(
                home = home, away = away, rivalries = state.rivalries, cities = state.cities, isPlayoffs = true
            )
            val confRule = if (!isSingleElimFinalsPending) {
                PlayoffSystemEngine.resolveHomeConferenceRule(home, state.ruleBook, workingPlayoffSys)
            } else null
            val confScoringDelta = confRule?.scoringDeltaPerTeam ?: 0.0
            val snowScoringMult = if (isSingleElimFinalsPending) hostModResult?.snowScoringMultiplier ?: 1.0 else 1.0
            val lengthScale = state.ruleBook.gameLength.scoreScaleMultiplier
            val homeFatigueMult = if (home.fatigue > TravelFatigueMarketEngine.HIGH_FATIGUE_THRESHOLD) {
                TravelFatigueMarketEngine.HIGH_FATIGUE_PERFORMANCE_MULTIPLIER
            } else 1.0
            val awayFatigueMult = if (away.fatigue > TravelFatigueMarketEngine.HIGH_FATIGUE_THRESHOLD) {
                TravelFatigueMarketEngine.HIGH_FATIGUE_PERFORMANCE_MULTIPLIER
            } else 1.0
            val homeScoringMult = HeadCoachEngine.offensiveScoringMultiplier(home, away)
            val awayScoringMult = HeadCoachEngine.offensiveScoringMultiplier(away, home)
            val homeCoachStrength = HeadCoachEngine.hardlinerStrengthBonus(home)
            val awayCoachStrength = HeadCoachEngine.hardlinerStrengthBonus(away)
            val rawHomeScore = ((baseScore + ((home.effectiveLineupRating + homeCoachStrength) * 0.4) + rivalryImpact.crowdHypeBoost + commScoreDelta + confScoringDelta + Random.nextInt(4 - commVar, 14 + commVar)) * lengthScale * homeFatigueMult * homeScoringMult * snowScoringMult).toInt().coerceAtLeast(1)
            var awayScore = ((baseScore + ((away.effectiveLineupRating + awayCoachStrength) * 0.4) + commScoreDelta + confScoringDelta + Random.nextInt(2 - commVar, 12 + commVar)) * lengthScale * awayFatigueMult * awayScoringMult * snowScoringMult).toInt().coerceAtLeast(1)
            var homeAdjusted = if (rawHomeScore == awayScore) rawHomeScore + 1 else rawHomeScore
            val hardlinerOddsAdj = HeadCoachEngine.hardlinerWinOddsAdjustment(home, away)
            if (hardlinerOddsAdj != 0.0 && Random.nextDouble() < kotlin.math.abs(hardlinerOddsAdj)) {
                if (kotlin.math.abs(homeAdjusted - awayScore) <= 4) {
                    if (hardlinerOddsAdj > 0 && homeAdjusted <= awayScore) homeAdjusted = awayScore + 1
                    else if (hardlinerOddsAdj < 0 && awayScore <= homeAdjusted) awayScore = homeAdjusted + 1
                }
            }
            val finalHome = homeAdjusted
            val winner = if (finalHome > awayScore) home else away
            roundWinners.add(winner)
            val note = if (committeeModifiers.activeRuleCount > 0) {
                "Playoff Rule Active: ${committeeModifiers.activeRuleTitles.firstOrNull() ?: "Rule Committee"}"
            } else ""
            val snowApplied = isSingleElimFinalsPending && (hostModResult?.snowGameTriggered == true)
            val intlFatigueApplied = if (isSingleElimFinalsPending) (hostModResult?.internationalFatigueApplied ?: 0) else 0
            val resolvedConfNote = confRule?.let { "${home.conference.shortCode} Home Rules: ${it.ruleTitle}" } ?: match.conferenceRuleNote
            val resolvedWeather = if (isSingleElimFinalsPending) (hostModResult?.weatherLabel ?: match.weatherCondition) else match.weatherCondition
            val resolvedVenue = if (isSingleElimFinalsPending) (hostModResult?.venueLabel ?: match.internationalVenueLabel) else match.internationalVenueLabel
            val playedDraft = match.copy(
                homeScore = finalHome,
                awayScore = awayScore,
                isPlayed = true,
                highlightStory = "${winner.teamFullName} victorious in ${match.roundName} ($finalHome - $awayScore)!",
                ruleImpactNote = note,
                weatherCondition = resolvedWeather,
                conferenceRuleNote = resolvedConfNote,
                internationalVenueLabel = resolvedVenue
            )
            val generatedBox = BoxScoreEngine.generateGameBoxScore(
                match = playedDraft,
                home = home,
                away = away,
                sportType = sport,
                ruleBook = state.ruleBook,
                committeeModifiers = committeeModifiers,
                seasonYear = state.currentYear,
                isPlayoffs = true,
                overtimeTriggered = (kotlin.math.abs(finalHome - awayScore) == 1),
                snowGameApplied = snowApplied,
                conferenceRuleProfile = confRule,
                internationalSuperBowlFatigue = intlFatigueApplied
            )
            playedDraft.copy(boxScore = generatedBox)
        }

        val allMatchesSoFar = state.playoffMatches.map { m -> playedCurrentRound.find { it.id == m.id } ?: m }
        val playoffRoundStats = mutableListOf<PlayerGameStatLine>()
        playedCurrentRound.forEach { m ->
            val home = recoveredFranchises.find { it.id == m.homeTeamId }
            val away = recoveredFranchises.find { it.id == m.awayTeamId }
            if (home != null && away != null) {
                val confRule = if (!isSingleElimFinalsPending) {
                    PlayoffSystemEngine.resolveHomeConferenceRule(home, state.ruleBook, workingPlayoffSys)
                } else null
                val snowDefMult = if (isSingleElimFinalsPending && hostModResult?.snowGameTriggered == true) hostModResult.snowDefenseMultiplier else 1.0
                val snowRebMult = if (isSingleElimFinalsPending && hostModResult?.snowGameTriggered == true) hostModResult.snowReboundMultiplier else 1.0
                val lines = m.boxScore?.toPlayerGameStatLines(home = home, away = away)
                    ?: RecordBookEngine.generateMatchPlayerStats(
                        match = m, home = home, away = away,
                        homeScore = m.homeScore, awayScore = m.awayScore,
                        sportType = sport, seasonYear = state.currentYear, isPlayoffs = true,
                        defenseStatMultiplier = committeeModifiers.defenseStatMultiplier * snowDefMult * (confRule?.defenseStatMultiplier ?: 1.0),
                        reboundStatMultiplier = committeeModifiers.reboundStatMultiplier * snowRebMult * (confRule?.reboundStatMultiplier ?: 1.0)
                    )
                playoffRoundStats.addAll(lines)
            }
        }

        val playoffInjurySim = InjuryEngine.simulateMatchInjuries(
            playedMatches = playedCurrentRound,
            franchises = recoveredFranchises,
            week = state.currentWeek,
            seasonYear = state.currentYear,
            isPlayoffs = true,
            injuryFrequency = state.ruleBook.injuryFrequency,
            gameLength = state.ruleBook.gameLength,
            committeeInjuryMultiplier = committeeModifiers.injuryRiskMultiplier,
            insuranceAggravationReductionPct = state.medicalInsuranceState.selectedTier.aggravationReductionPct
        )
        val playoffInsuranceEval = MedicalInsuranceEngine.processWeeklyInsuranceAndReports(
            currentState = state.medicalInsuranceState,
            updatedFranchises = playoffInjurySim.updatedFranchises,
            newInjuryLogs = playoffInjurySim.newInjuryLogs,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            isPlayoffs = true
        )
        val playoffRivalryResult = RivalryEngine.processPlayedMatchups(
            playedMatches = playedCurrentRound,
            franchises = playoffInjurySim.updatedFranchises,
            currentRivalries = state.rivalries,
            cities = state.cities,
            sportType = sport,
            seasonYear = state.currentYear,
            isPlayoffs = true
        )
        val postRivalryPlayoffFranchises = LeagueSimulationEngine.applyRivalryWeekResults(
            franchises = playoffInjurySim.updatedFranchises,
            rivalryResult = playoffRivalryResult
        )
        val playoffFatigueHeadlines = mutableListOf<String>()
        val postFatigueFranchises = if (seriesModeActiveThisRound) {
            PlayoffSystemEngine.applyBestOf7GameFatigue(
                franchises = postRivalryPlayoffFranchises,
                playedMatches = playedCurrentRound,
                mismatchedTeamIds = state.realignmentPlayoffState.mismatchedTeamIds,
                seriesList = workingPlayoffSys.activeSeries
            )
        } else {
            val upd = TravelFatigueMarketEngine.applyWeeklyFatigueUpdates(
                franchises = postRivalryPlayoffFranchises,
                playedMatches = playedCurrentRound,
                mismatchedTeamIds = state.realignmentPlayoffState.mismatchedTeamIds
            )
            playoffFatigueHeadlines.addAll(upd.headlines)
            val intlMinFatigue = if (isSingleElimFinalsPending) (hostModResult?.internationalFatigueApplied ?: 0) else 0
            if (intlMinFatigue > 0) {
                val finalistIds = playedCurrentRound.flatMap { listOf(it.homeTeamId, it.awayTeamId) }.toSet()
                upd.updatedFranchises.map { t ->
                    if (t.id in finalistIds) t.copy(fatigue = maxOf(t.fatigue, intlMinFatigue)) else t
                }
            } else {
                upd.updatedFranchises
            }
        }
        val finalsCrowdMandateActive = state.ruleBook.isRuleEnacted(ChampionshipCivicRiotsEngine.STRICT_FINALS_CROWD_RULE_ID)
        val bestOf7GateOutcome = if (seriesModeActiveThisRound) {
            PlayoffSystemEngine.awardBestOf7HomeGates(
                franchises = postFatigueFranchises,
                playedMatches = playedCurrentRound,
                seriesList = workingPlayoffSys.activeSeries,
                finalsSecurityMandateActive = finalsCrowdMandateActive
            )
        } else null
        val postGateFranchises = bestOf7GateOutcome?.updatedFranchises ?: postFatigueFranchises
        if (bestOf7GateOutcome != null) {
            workingPlayoffSys = workingPlayoffSys.copy(
                activeSeries = bestOf7GateOutcome.updatedSeries,
                totalPlayoffGateMillionsThisSeason = workingPlayoffSys.totalPlayoffGateMillionsThisSeason + bestOf7GateOutcome.totalGateRevenueMillions
            )
        }
        val playoffLoyaltyResult = FanLoyaltyEngine.processWeeklyLoyaltyUpdates(
            franchises = postGateFranchises,
            playedMatches = playedCurrentRound,
            activeLeagueCampaigns = state.campaigns,
            rivalryBonusesByTeamId = playoffRivalryResult.ticketBonusByFranchiseId,
            isPlayoffs = true
        )
        val playoffFacilityTick = FacilityEngine.advanceWeeklyConstruction(playoffLoyaltyResult.updatedFranchises)
        val playoffFaSweep = FreeAgencyEngine.runAutomaticFreeAgencySweep(
            franchises = playoffFacilityTick.updatedFranchises,
            freeAgentPool = state.freeAgentPool,
            sportType = sport,
            ruleBook = state.ruleBook,
            unionAgreement = state.unionAgreement,
            week = state.currentWeek,
            seasonYear = state.currentYear,
            maxSigningsPerSweep = 2,
            urgentOnly = true
        )
        val postInjuryPlayoffFranchises = playoffFaSweep.updatedFranchises
        val annotatedAllMatchesSoFar = RivalryEngine.annotateMatchesWithRivalries(
            matches = allMatchesSoFar,
            franchises = postInjuryPlayoffFranchises,
            rivalries = playoffRivalryResult.updatedRivalries,
            cities = state.cities,
            isPlayoffs = true
        )

        val roundLabel = unplayed.firstOrNull()?.roundName?.ifBlank { "Playoffs" } ?: "Playoffs"
        val (postCrashBroadcastDeals, triggeredStreamCrash) = BroadcastDealsEngine.maybeTriggerPlayoffStreamCrash(
            state = state.broadcastDeals,
            seasonYear = state.currentYear,
            roundName = roundLabel
        )
        val postStreamCrashFranchises = if (triggeredStreamCrash != null) {
            postInjuryPlayoffFranchises.map { team ->
                team.copy(
                    fanMorale = (team.fanMorale + triggeredStreamCrash.initialFanSentimentHit).coerceIn(0, 100),
                    fanLoyalty = (team.fanLoyalty + triggeredStreamCrash.initialFanSentimentHit).coerceIn(0, 100)
                )
            }
        } else postInjuryPlayoffFranchises
        val postCrashFanSentiment = if (triggeredStreamCrash != null) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = FanDecisionCategory.CRISIS_RULING,
                decisionTitle = "Playoff Stream Crash (${triggeredStreamCrash.streamingPartnerName})",
                decisionSummary = triggeredStreamCrash.summary,
                casualDelta = triggeredStreamCrash.initialFanSentimentHit,
                dieHardDelta = triggeredStreamCrash.initialFanSentimentHit,
                franchiseName = state.leagueName,
                cityName = postStreamCrashFranchises.firstOrNull()?.cityName ?: "Metro",
                sportType = sport,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                seedOffset = state.currentYear + state.currentWeek
            )
        } else state.fanSentimentState
        if (triggeredStreamCrash != null) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_stream_crash_${triggeredStreamCrash.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Playoff Stream Crash: ${triggeredStreamCrash.streamingPartnerName} outage during $roundLabel!",
                    actionLabel = "Media",
                    targetRoute = DashboardSnackbarRoute.FINANCES
                )
            )
        }
        val streamCrashHeadlines = if (triggeredStreamCrash != null) {
            listOf("PLAYOFF STREAM CRASH: ${triggeredStreamCrash.summary}")
        } else emptyList()

        val playoffRevenue = LeagueSimulationEngine.calculatePlayoffRoundRevenue(
            seasonYear = state.currentYear,
            week = state.currentWeek,
            roundLabel = roundLabel,
            franchises = postStreamCrashFranchises,
            activeBroadcast = state.activeBroadcast,
            unionAgreement = state.unionAgreement,
            rivalryTicketBonusMillions = playoffRivalryResult.totalRivalryTicketBonusMillions,
            facilityValuationGainMillions = playoffFacilityTick.totalLeagueValuationGainMillions,
            playoffTvMultiplier = RealignmentPlayoffEngine.resolvePlayoffTvMultiplier(
                playoffRules = state.ruleBook.playoffRules,
                selectedPreset = state.realignmentPlayoffState.selectedPlayoffPreset
            ),
            finalsSecurityMandateActive = finalsCrowdMandateActive
        )
        val playoffRivalryCashCut = playoffRevenue.netCashFlowMillions

        val statsResult = LeagueSimulationEngine.processWeekPlayerStatsAndRecords(
            currentYear = state.currentYear,
            sportType = sport,
            seasonPlayerStats = state.seasonPlayerStats,
            careerPlayerStats = state.careerPlayerStats,
            recordBook = state.recordBook,
            weekStats = playoffRoundStats,
            playedMatches = playedCurrentRound,
            updatedFranchises = postStreamCrashFranchises,
            week = state.currentWeek,
            isPlayoffs = true
        )
        val updatedWeeklyAwards = if (statsResult.playerOfTheWeek != null) {
            listOf(statsResult.playerOfTheWeek) + state.weeklyAwards
        } else state.weeklyAwards
        val potwNews = statsResult.playerOfTheWeek?.let {
            "PLAYOFF PLAYER OF THE WEEK: ${it.playerName} (${it.franchiseName}) shines in $roundLabel — ${it.statLineSummary}!"
        }
        val (poRecordFranchises, poRecordCareers) = PlayerCareerEngine.syncRecordBreakingMilestones(
            beforeBook = state.recordBook,
            afterBook = statsResult.recordBook,
            weekStats = playoffRoundStats,
            seasonStats = statsResult.seasonStats,
            franchises = postStreamCrashFranchises,
            careers = state.playerCareers,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            leagueName = state.leagueName
        )

        val nextWeek = state.currentWeek + 1
        val currentRoundName = unplayed.firstOrNull()?.roundName?.substringBefore(" • ") ?: "Playoffs"

        // Tally Best-of-7 wins & check Game 7 Ratings Jackpots (3-3)
        val talliedSeriesAfterGames = if (seriesModeActiveThisRound) {
            workingPlayoffSys.activeSeries.map { series ->
                val playedMatch = playedCurrentRound.find {
                    it.seriesId == series.seriesId ||
                        ((it.homeTeamId == series.higherSeedId && it.awayTeamId == series.lowerSeedId) ||
                            (it.homeTeamId == series.lowerSeedId && it.awayTeamId == series.higherSeedId))
                }
                if (playedMatch == null || series.isComplete) {
                    series
                } else {
                    val winnerId = if (playedMatch.homeScore > playedMatch.awayScore) playedMatch.homeTeamId else playedMatch.awayTeamId
                    val newHighWins = series.higherSeedWins + if (winnerId == series.higherSeedId) 1 else 0
                    val newLowWins = series.lowerSeedWins + if (winnerId == series.lowerSeedId) 1 else 0
                    val completeNow = newHighWins >= 4 || newLowWins >= 4
                    val seriesWinId = when {
                        newHighWins >= 4 -> series.higherSeedId
                        newLowWins >= 4 -> series.lowerSeedId
                        else -> null
                    }
                    val seriesLossId = when {
                        newHighWins >= 4 -> series.lowerSeedId
                        newLowWins >= 4 -> series.higherSeedId
                        else -> null
                    }
                    series.copy(
                        higherSeedWins = newHighWins,
                        lowerSeedWins = newLowWins,
                        nextGameNumber = if (completeNow) series.nextGameNumber else series.nextGameNumber + 1,
                        isComplete = completeNow,
                        winnerTeamId = seriesWinId,
                        loserTeamId = seriesLossId,
                        gameMatchIds = (series.gameMatchIds + playedMatch.id).distinct()
                    )
                }
            }
        } else emptyList()

        val jackpotOutcome = if (seriesModeActiveThisRound) {
            PlayoffSystemEngine.checkGame7RatingsJackpots(
                seriesList = talliedSeriesAfterGames,
                seasonYear = state.currentYear
            )
        } else null

        if (jackpotOutcome != null) {
            workingPlayoffSys = workingPlayoffSys.copy(
                activeSeries = jackpotOutcome.updatedSeries,
                activeGame7JackpotAlert = jackpotOutcome.triggeredAlerts.firstOrNull() ?: workingPlayoffSys.activeGame7JackpotAlert,
                totalPlayoffTvJackpotMillionsThisSeason = workingPlayoffSys.totalPlayoffTvJackpotMillionsThisSeason + jackpotOutcome.totalTvBonusMillions
            )
            jackpotOutcome.triggeredAlerts.firstOrNull()?.let { alert ->
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_g7_${alert.id}",
                        type = DashboardAlertType.FINANCIAL_MILESTONE,
                        severity = DashboardAlertSeverity.MILESTONE,
                        message = "Game 7 Ratings Jackpot (${alert.matchupTitle}): +$${alert.tvBonusMillions}M TV & +${alert.fanSentimentGain} Fan Sentiment!",
                        actionLabel = "Watch",
                        targetRoute = DashboardSnackbarRoute.STANDINGS
                    )
                )
            }
        }

        val incompleteSeries = if (seriesModeActiveThisRound) {
            workingPlayoffSys.activeSeries.filter { !it.isComplete }
        } else emptyList()

        val jackpotFanSentiment = if (jackpotOutcome != null && jackpotOutcome.totalFanSentimentBonus > 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = postCrashFanSentiment,
                category = FanDecisionCategory.MARKETING_BROADCAST,
                decisionTitle = "Game 7 Ratings Jackpot",
                decisionSummary = jackpotOutcome.headlines.firstOrNull() ?: "Series tied 3-3 sparks blockbuster Game 7 TV surge.",
                casualDelta = jackpotOutcome.totalFanSentimentBonus,
                dieHardDelta = jackpotOutcome.totalFanSentimentBonus,
                franchiseName = state.leagueName,
                cityName = postStreamCrashFranchises.firstOrNull()?.cityName ?: "National",
                sportType = sport,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                seedOffset = state.currentYear + state.currentWeek + 77
            )
        } else postCrashFanSentiment

        val jackpotFranchises = if (jackpotOutcome != null && jackpotOutcome.totalFanSentimentBonus > 0) {
            val g7Teams = jackpotOutcome.updatedSeries.filter { it.game7JackpotTriggered && !it.isComplete }
                .flatMap { listOf(it.higherSeedId, it.lowerSeedId) }
                .toSet()
            postStreamCrashFranchises.map { t ->
                if (t.id in g7Teams || g7Teams.isEmpty()) {
                    t.copy(fanMorale = (t.fanMorale + jackpotOutcome.totalFanSentimentBonus).coerceIn(5, 100))
                } else t
            }
        } else postStreamCrashFranchises

        val extraPlayoffSystemCashMillions = (hostModResult?.hostCashBonusMillions ?: 0L) +
            (halftimeAutoOutcome?.tvCashGainedMillions ?: 0L) +
            (bestOf7GateOutcome?.totalGateRevenueMillions ?: 0L) +
            (jackpotOutcome?.totalTvBonusMillions ?: 0L)
        val extraPlayoffHeadlines = buildList {
            hostModResult?.headline?.let { add(it) }
            halftimeAutoOutcome?.headline?.let { add(it) }
            jackpotOutcome?.headlines?.let { addAll(it) }
            bestOf7GateOutcome?.headlines?.let { addAll(it) }
        }

        val isWorldChampionshipTrack = state.worldChampionshipState.isIntercontinentalEnabled &&
            state.worldChampionshipState.stage != WorldChampionshipStage.INACTIVE &&
            state.worldChampionshipState.stage != WorldChampionshipStage.COMPLETED
        val worldTransition = if (isWorldChampionshipTrack) {
            WorldChampionshipEngine.advanceIntercontinentalPlayoffs(
                worldState = state.worldChampionshipState,
                allMatchesSoFar = annotatedAllMatchesSoFar,
                justPlayedMatches = playedCurrentRound,
                activeSeries = workingPlayoffSys.activeSeries,
                franchises = jackpotFranchises,
                rivalries = playoffRivalryResult.updatedRivalries,
                cities = state.cities,
                ruleBook = state.ruleBook,
                playoffSystemState = workingPlayoffSys,
                nextWeek = nextWeek
            )
        } else null

        val isSeriesRoundStillActive = if (isWorldChampionshipTrack) {
            false
        } else {
            effectiveSeriesFormat == PlayoffSeriesFormat.BEST_OF_7_SERIES && incompleteSeries.isNotEmpty()
        }
        val isParentFinalsCompleted = if (isWorldChampionshipTrack) {
            worldTransition?.worldBracketCompleted == true
        } else if (effectiveSeriesFormat == PlayoffSeriesFormat.BEST_OF_7_SERIES) {
            !isSeriesRoundStillActive && (
                currentRoundName.startsWith("Championship Finals") ||
                    (workingPlayoffSys.activeSeries.size == 1 && (state.playoffMatches.any { it.isPlayed } || state.ruleBook.playoffRules.fieldSize == 2))
                )
        } else {
            currentRoundName == "Championship Finals" ||
                (unplayed.size == 1 && (state.playoffMatches.size > 1 || state.ruleBook.playoffRules.fieldSize == 2))
        }

        if (isParentFinalsCompleted) {
            val finalsSeries = if (effectiveSeriesFormat == PlayoffSeriesFormat.BEST_OF_7_SERIES) {
                workingPlayoffSys.activeSeries.lastOrNull()
            } else null
            val finalsMatch = playedCurrentRound.lastOrNull()
                ?: return state.copy(seasonPhase = SeasonPhase.OFF_SEASON, showOffSeasonScreen = true)
            val home = jackpotFranchises.find { it.id == finalsMatch.homeTeamId }
                ?: jackpotFranchises.firstOrNull()
                ?: return state
            val away = jackpotFranchises.find { it.id == finalsMatch.awayTeamId }
                ?: jackpotFranchises.lastOrNull { it.id != home.id }
                ?: home
            val champion = worldTransition?.worldChampion ?: if (finalsSeries?.winnerTeamId != null) {
                jackpotFranchises.find { it.id == finalsSeries.winnerTeamId } ?: if (finalsMatch.homeScore > finalsMatch.awayScore) home else away
            } else {
                if (finalsMatch.homeScore > finalsMatch.awayScore) home else away
            }
            val runnerUp = worldTransition?.worldRunnerUp ?: if (finalsSeries?.loserTeamId != null) {
                jackpotFranchises.find { it.id == finalsSeries.loserTeamId } ?: if (champion.id == home.id) away else home
            } else {
                if (champion.id == home.id) away else home
            }

            val globalBroadcastOutcome = if (worldTransition != null) {
                WorldChampionshipEngine.applyGlobalBroadcastWindow(
                    timeZone = state.worldChampionshipState.selectedBroadcastTimeZone,
                    franchises = jackpotFranchises,
                    participatingTeamIds = setOf(champion.id, runnerUp.id)
                )
            } else null

            val preMinorFinalsFranchises = (globalBroadcastOutcome?.updatedFranchises ?: jackpotFranchises).map {
                if (it.id == champion.id) {
                    FanLoyaltyEngine.applyChampionLoyaltyBoost(it.copy(championships = it.championships + 1, fanMorale = 99))
                } else it
            }
            val finalsFranchisesWithRecords = preMinorFinalsFranchises.map { team ->
                poRecordFranchises.find { it.id == team.id }?.let { recTeam -> team.copy(roster = recTeam.roster) } ?: team
            }
            val minorPoFinals = MinorLeagueEngine.advancePlayoffRound(
                currentMinorState = state.minorLeagueState,
                franchises = finalsFranchisesWithRecords,
                sportType = sport,
                week = state.currentWeek,
                seasonYear = state.currentYear,
                completeAllRemainingRounds = true
            )
            val updatedFranchises = TeamReputationEngine.refreshAllFranchiseReputations(
                franchises = minorPoFinals.updatedFranchises,
                salaryCapMillions = state.unionAgreement.salaryCapMillions,
                incrementLowSpendingSeason = true
            )
            val championPlayerIds = champion.roster.map { it.id }.toSet()
            val finalCareerStats = statsResult.careerStats.mapValues { (pId, cStat) ->
                if (pId in championPlayerIds) cStat.copy(championships = cStat.championships + 1) else cStat
            }
            val committeeTvBonusFinals = RuleCommitteeEngine.computeSimulationModifiers(
                ruleBook = state.ruleBook,
                sportType = sport,
                state = state.ruleCommitteeState
            ).annualTvInventoryBonusMillions
            val annualRevProjection = LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
                franchises = updatedFranchises,
                activeBroadcast = state.activeBroadcast,
                unionAgreement = state.unionAgreement,
                leagueSponsors = state.leagueSponsors,
                ticketConcessionCapActive = state.prDamageControlState.ticketConcessionCapActiveThisSeason,
                broadcastDeals = postCrashBroadcastDeals,
                merchRevenueBoostPct = state.endorsementCrisis.merchRevenueBoostPct,
                rsnRevenueAdjustmentMillions = state.rsnCrisis.annualRevenueAdjustmentMillions,
                luxuryBoxRevenueMultiplier = ExtendedNettingCrisisEngine.luxuryBoxRevenueMultiplier(state.ruleBook),
                committeeTvBonusMillions = committeeTvBonusFinals
            )
            val newHistory = LeagueValuationHistory(
                year = state.currentYear,
                valuationMillions = state.leagueValuationMillions,
                totalRevenueMillions = annualRevProjection.annualLeagueRevenueMillions,
                championName = champion.teamFullName
            )
            val reusablePool = state.upcomingDraftClass.takeIf {
                it.isNotEmpty() && state.upcomingDraftClassYear == state.currentYear && it.none { p -> p.isDrafted }
            }
            val offSeasonSession = OffSeasonEngine.createOffSeasonSession(
                year = state.currentYear,
                franchises = updatedFranchises,
                sportType = state.sportType,
                ruleBook = state.ruleBook,
                initialParity = state.competitiveParityScore,
                careerStats = finalCareerStats,
                seasonStats = statsResult.seasonStats,
                weeklyAwards = updatedWeeklyAwards,
                champion = champion,
                autoCompleteDraft = false,
                preGeneratedProspectPool = reusablePool,
                playerMakeup = state.playerMakeup
            )
            val newTrophyRecord = TrophyCabinetEngine.createChampionshipRecord(
                seasonYear = state.currentYear,
                sportType = sport,
                champion = champion,
                runnerUp = runnerUp,
                seriesSummary = effectiveSeriesFormat.shortBadge,
                awardsCeremony = offSeasonSession.awardsCeremony,
                valuationMillions = state.leagueValuationMillions
            )
            _seasonProgressionEvents.tryEmit(
                SeasonProgressionEvent.PlayoffRoundCompleted(state.currentYear, currentRoundName, champion.teamFullName)
            )
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_champ_${state.currentYear}_${champion.id}",
                    type = DashboardAlertType.SEASON_MILESTONE,
                    severity = DashboardAlertSeverity.MILESTONE,
                    message = "Champion Crowned: ${champion.teamFullName} win the ${state.currentYear} Championship!",
                    actionLabel = "Table",
                    targetRoute = DashboardSnackbarRoute.STANDINGS
                )
            )
            offSeasonSession.tankAThonEvent?.let { frenzy ->
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_tankathon_${state.currentYear}_${frenzy.prospectId}",
                        type = DashboardAlertType.CRISIS_ALERT,
                        severity = DashboardAlertSeverity.WARNING,
                        message = "TANK-A-THON FRENZY: ${frenzy.prospectName} (${frenzy.prospectArchetype}, Hype ${frenzy.mediaHype}) enters the Draft!",
                        actionLabel = "Lottery",
                        targetRoute = DashboardSnackbarRoute.STANDINGS
                    )
                )
            }
            val rawRivalPoachResult = RivalLeagueEngine.processOffseasonPoaching(
                rivalLeague = state.rivalLeague,
                freeAgentPool = playoffFaSweep.updatedPool,
                seasonYear = state.currentYear,
                existingCities = state.cities
            )
            val preDraftGenPoach = RivalLeagueEngine.evaluateGenerationalPoachPreDraft(
                rivalLeague = rawRivalPoachResult.updatedRivalLeague,
                prospects = offSeasonSession.draftProspectPool,
                seasonYear = state.currentYear
            )
            val rivalPoachResult = if (preDraftGenPoach != null) {
                rawRivalPoachResult.copy(
                    updatedRivalLeague = rawRivalPoachResult.updatedRivalLeague.copy(
                        activeGenerationalPoachAttempt = preDraftGenPoach,
                        lastActionFeedback = preDraftGenPoach.headline
                    )
                )
            } else {
                rawRivalPoachResult
            }
            if (rivalPoachResult.triggeredAbsorptionNegotiation != null) {
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_rival_absorption_${state.currentYear}",
                        type = DashboardAlertType.CRISIS_ALERT,
                        severity = DashboardAlertSeverity.CRITICAL,
                        message = rivalPoachResult.triggeredAbsorptionNegotiation.headline,
                        actionLabel = "Summit",
                        targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
                    )
                )
            } else if (rivalPoachResult.headline != null && (rivalPoachResult.newlyPoachedPlayers.isNotEmpty() || rivalPoachResult.didFoldRivalLeague)) {
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_rival_poach_${state.currentYear}",
                        type = if (rivalPoachResult.didFoldRivalLeague) DashboardAlertType.SEASON_MILESTONE else DashboardAlertType.CRISIS_ALERT,
                        severity = if (rivalPoachResult.didFoldRivalLeague) DashboardAlertSeverity.MILESTONE else DashboardAlertSeverity.WARNING,
                        message = rivalPoachResult.headline,
                        actionLabel = "Rival Watch",
                        targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
                    )
                )
            }
            val finalsRecords = updatedFranchises.associate { it.id to (it.wins to it.losses) }
            val stadiumCheckRaw = StadiumDealEngine.processOffseasonStadiumsAndCheckUltimatums(
                currentState = state.stadiumDealState,
                franchises = updatedFranchises,
                seasonYear = state.currentYear,
                seasonRecordsByFranchiseId = finalsRecords
            )
            val playoffRebuiltById = if (playoffFacilityTick.rebuiltStadiumTeamIds.isNotEmpty()) {
                stadiumCheckRaw.updatedFranchises.associateBy { it.id }
            } else emptyMap()
            val stadiumDealAfterRebuilds = playoffFacilityTick.rebuiltStadiumTeamIds.fold(stadiumCheckRaw.updatedStadiumDealState) { acc, teamId ->
                val rebuilt = playoffRebuiltById[teamId] ?: return@fold acc
                StadiumDealEngine.enqueueNamingRightsOfferForFranchise(
                    currentState = acc,
                    franchise = rebuilt,
                    seasonYear = state.currentYear,
                    triggerReason = NamingRightsTriggerReason.NEW_STADIUM_BUILT,
                    allFranchises = stadiumCheckRaw.updatedFranchises
                )
            }
            val stadiumCheck = stadiumCheckRaw.copy(updatedStadiumDealState = stadiumDealAfterRebuilds)
            if (stadiumCheck.triggeredBankruptcyScandals.isNotEmpty()) {
                val scandal = stadiumCheck.triggeredBankruptcyScandals.first()
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_sponsor_scandal_${state.currentYear}_${scandal.franchiseId}",
                        type = DashboardAlertType.CRISIS_ALERT,
                        severity = DashboardAlertSeverity.CRITICAL,
                        message = scandal.headline,
                        actionLabel = "Replace",
                        targetRoute = DashboardSnackbarRoute.STADIUM_ULTIMATUM
                    )
                )
            } else if (stadiumCheck.triggeredUltimatums.isNotEmpty()) {
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_stadium_ultimatum_${state.currentYear}",
                        type = DashboardAlertType.CRISIS_ALERT,
                        severity = DashboardAlertSeverity.CRITICAL,
                        message = stadiumCheck.triggeredUltimatums.first().headline,
                        actionLabel = "Desk",
                        targetRoute = DashboardSnackbarRoute.STADIUM_ULTIMATUM
                    )
                )
            }
            val preUpcomingSchedule = ScheduleCalendarEngine.generateFullSeasonSchedule(
                targetYear = state.currentYear + 1,
                regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                franchises = stadiumCheck.updatedFranchises,
                rivalries = playoffRivalryResult.updatedRivalries,
                cities = state.cities,
                sportType = sport,
                byeWeeksPerTeam = state.ruleBook.byeWeeksPerTeam
            )
            val offseasonEndorsement = EndorsementCrisisEngine.evaluateOffseasonEntry(state.endorsementCrisis)
            val offseasonRsn = RsnCrisisEngine.evaluateOffseasonEntry(state.rsnCrisis)
            var finalsCareers = poRecordCareers
            var finalsCareerFranchises = stadiumCheck.updatedFranchises
            rivalPoachResult.newlyPoachedPlayers.forEach { poached ->
                val (fAfterPoach, cAfterPoach) = PlayerCareerEngine.logMilestone(
                    careers = finalsCareers,
                    franchises = finalsCareerFranchises,
                    playerId = poached.id,
                    playerName = poached.name,
                    milestone = PlayerCareerMilestone(
                        id = "ms_rival_${poached.id}_${state.currentYear}",
                        year = state.currentYear,
                        type = MilestoneType.RIVAL_DEFECTION,
                        title = "Defected to ${rivalPoachResult.updatedRivalLeague.name}",
                        detail = "Signed marquee breakaway contract jumping from ${poached.formerFranchiseName} to ${rivalPoachResult.updatedRivalLeague.name}.",
                        teamName = "${rivalPoachResult.updatedRivalLeague.name} Select",
                        leagueName = rivalPoachResult.updatedRivalLeague.name
                    ),
                    markInRivalLeague = true
                )
                finalsCareerFranchises = fAfterPoach
                finalsCareers = cAfterPoach
            }
            val (seasonLoggedFranchises, seasonLoggedCareers) = PlayerCareerEngine.appendSeasonEndLogsAndMilestones(
                seasonYear = state.currentYear,
                sportType = sport,
                leagueName = state.leagueName,
                franchises = finalsCareerFranchises,
                seasonStats = statsResult.seasonStats,
                awardsCeremony = offSeasonSession.awardsCeremony,
                champion = champion,
                rivalLeague = rivalPoachResult.updatedRivalLeague,
                existingCareers = finalsCareers
            )
            val poWinningTeamIds = playedCurrentRound.filter { it.isPlayed }.mapNotNull { m ->
                when {
                    m.homeScore > m.awayScore -> m.homeTeamId
                    m.awayScore > m.homeScore -> m.awayTeamId
                    else -> null
                }
            }
            val (poWinConflictState, poWinConflictFranchises, poWinConflictHeadlines) =
                LeagueReceivershipEngine.recordGameWinConflicts(
                    state = state.receivershipState,
                    franchises = stadiumCheck.updatedFranchises,
                    winningTeamIds = poWinningTeamIds
                )
            val poReceivershipTick = LeagueReceivershipEngine.tickWeeklyReceivership(
                state = poWinConflictState,
                franchises = poWinConflictFranchises,
                cities = state.cities,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
            val (poLotteryConflictState, poLotteryConflictFranchises, poLotteryHeadlines) =
                LeagueReceivershipEngine.applyDraftLotteryConflictIfTop3(
                    state = poReceivershipTick.updatedState,
                    franchises = poReceivershipTick.updatedFranchises,
                    lotteryResults = offSeasonSession.lotteryResults,
                    seasonYear = state.currentYear
                )
            val finalsCashAfterRec = (state.cashReservesMillions + playoffRivalryCashCut + extraPlayoffSystemCashMillions + (globalBroadcastOutcome?.tvCashMillions ?: 0L) + playoffInsuranceEval.netCashAdjustmentMillions - poReceivershipTick.weeklyCashLossMillions).coerceAtLeast(0L)
            val (poTribunalState, poTribunalHeadline) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
                state = poLotteryConflictState,
                franchises = poLotteryConflictFranchises,
                cashReservesMillions = finalsCashAfterRec,
                fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
            val finalsFactionApprovals = OwnerGovernanceEngine.computeFactionApprovals(
                franchises = poLotteryConflictFranchises,
                fallbackApproval = (state.ownerApprovalRating + poReceivershipTick.ownerApprovalDelta).coerceIn(5, 100)
            )
            val civicRiotTrigger = ChampionshipCivicRiotsEngine.evaluatePostChampionshipTrigger(
                state = state.civicRiotCrisisState,
                champion = champion,
                runnerUp = runnerUp,
                finalsMatch = finalsMatch,
                finalsSeries = finalsSeries,
                playoffSystemState = workingPlayoffSys,
                cities = state.cities,
                seasonYear = state.currentYear
            )
            if (civicRiotTrigger.triggered) {
                civicRiotTrigger.headline?.let { riotHeadline ->
                    emitDashboardSnackbar(
                        DashboardSnackbarEvent(
                            id = "snack_civic_riots_${state.currentYear}",
                            type = DashboardAlertType.CRISIS_ALERT,
                            severity = DashboardAlertSeverity.CRITICAL,
                            message = riotHeadline,
                            actionLabel = "Crisis",
                            targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                        )
                    )
                }
            }
            val nextSeasonHostState = PlayoffSystemEngine.ensureHostBidsForSeason(
                state = workingPlayoffSys.copy(
                    activeSeries = emptyList(),
                    superBowlByeWeeksRemaining = 0,
                    activeHalftimeAdEvent = null,
                    lastSuperBowlSnowGame = hostModResult?.snowGameTriggered ?: workingPlayoffSys.lastSuperBowlSnowGame,
                    activeGame7JackpotAlert = null,
                    lastSummary = "${champion.teamFullName} won the ${state.currentYear} Title (${effectiveSeriesFormat.shortBadge})."
                ),
                seasonYear = state.currentYear + 1,
                cities = state.cities,
                franchises = poLotteryConflictFranchises,
                sportType = sport,
                blacklistedCities = civicRiotTrigger.updatedState.activeBlacklistedKeysForYear(state.currentYear + 1)
            )
            val completedWorldState = worldTransition?.updatedWorldState?.copy(
                globalBroadcastRevenueMillions = globalBroadcastOutcome?.tvCashMillions ?: 0L,
                lastWorldSummary = worldTransition.headline
            ) ?: state.worldChampionshipState
            val nextCbaYearsOnOffseason = (state.unionAgreement.cbaYearsRemaining - 1).coerceAtLeast(0)
            val cbaExpiryHeadline = if (nextCbaYearsOnOffseason <= 0) {
                "CBA EXPIRED (0 YEARS LEFT): Mandatory CBA Bargaining Summit convened before next season can open!"
            } else null
            val poConflictNews = listOfNotNull(cbaExpiryHeadline, civicRiotTrigger.headline, poTribunalHeadline, globalBroadcastOutcome?.headline, worldTransition?.headline) + poLotteryHeadlines + poReceivershipTick.headlines + poWinConflictHeadlines
            val preTrendState = state.copy(
                currentWeek = nextWeek,
                seasonPhase = SeasonPhase.OFF_SEASON,
                seasonChampion = champion,
                seasonRunnerUp = runnerUp,
                totalLeagueFanbaseMillions = Math.round((state.totalLeagueFanbaseMillions + (globalBroadcastOutcome?.fanbaseGainMillions ?: 0.0)) * 100.0) / 100.0,
                franchises = poLotteryConflictFranchises.let { recUpdated ->
                    seasonLoggedFranchises.map { logged ->
                        recUpdated.find { it.id == logged.id }?.let { ru ->
                            logged.copy(
                                ownership = ru.ownership,
                                isLeagueOwned = ru.isLeagueOwned,
                                conflictMeter = ru.conflictMeter,
                                weeksHeld = ru.weeksHeld,
                                hasBlindTrust = ru.hasBlindTrust,
                                recusedFromDraftLottery = ru.recusedFromDraftLottery
                            )
                        } ?: logged
                    }
                },
                ownerApprovalRating = (state.ownerApprovalRating + poReceivershipTick.ownerApprovalDelta + (halftimeAutoOutcome?.ownerApprovalDelta ?: 0)).coerceIn(5, 100),
                smallMarketApproval = finalsFactionApprovals.smallMarketApproval,
                bigMarketApproval = finalsFactionApprovals.bigMarketApproval,
                unionAgreement = state.unionAgreement.copy(cbaYearsRemaining = nextCbaYearsOnOffseason),
                cbaYearsLeft = nextCbaYearsOnOffseason,
                showCbaBargainingSummit = nextCbaYearsOnOffseason <= 0 && poTribunalState.activeTribunal == null,
                receivershipState = poTribunalState,
                playoffSystemState = nextSeasonHostState,
                worldChampionshipState = completedWorldState,
                minorLeagueState = minorPoFinals.minorState,
                cashReservesMillions = finalsCashAfterRec,
                leagueValuationMillions = state.leagueValuationMillions + playoffFacilityTick.totalLeagueValuationGainMillions,
                leagueIntegrityScore = (state.leagueIntegrityScore + (halftimeAutoOutcome?.integrityDelta ?: 0) - stadiumCheck.totalLeaguePrDrain).coerceIn(20, 100),
                lastRevenueBreakdown = playoffRevenue,
                playoffMatches = annotatedAllMatchesSoFar,
                currentSeasonPlayedMatches = mergePlayedSeasonMatches(
                    state.currentSeasonPlayedMatches,
                    annotatedAllMatchesSoFar.filter { it.isPlayed }
                ),
                valuationHistory = listOf(newHistory) + state.valuationHistory,
                championshipTrophyRecords = listOf(newTrophyRecord) + state.championshipTrophyRecords.filterNot { it.seasonYear == state.currentYear },
                activeOffSeasonSession = offSeasonSession,
                upcomingDraftClassYear = state.currentYear,
                upcomingDraftClass = offSeasonSession.draftProspectPool,
                showOffSeasonScreen = poTribunalState.activeTribunal == null,
                prDamageControlState = state.prDamageControlState.advanceTurn(),
                seasonScheduleState = state.seasonScheduleState.copy(upcomingPlan = preUpcomingSchedule),
                recordBook = statsResult.recordBook,
                weeklyAwards = updatedWeeklyAwards,
                currentWeekPlayerStats = playoffRoundStats,
                seasonPlayerStats = statsResult.seasonStats,
                careerPlayerStats = finalCareerStats,
                playerCareers = seasonLoggedCareers,
                injuryReportHistory = (playoffInjurySim.newInjuryLogs + state.injuryReportHistory).take(50),
                medicalInsuranceState = playoffInsuranceEval.updatedState,
                rivalries = playoffRivalryResult.updatedRivalries,
                freeAgentPool = rivalPoachResult.updatedFreeAgentPool,
                freeAgentSignings = (playoffFaSweep.newSignings + state.freeAgentSignings).take(40),
                rivalLeague = rivalPoachResult.updatedRivalLeague,
                stadiumDealState = stadiumCheck.updatedStadiumDealState,
                broadcastDeals = postCrashBroadcastDeals,
                fanSentimentState = jackpotFanSentiment,
                endorsementCrisis = offseasonEndorsement,
                rsnCrisis = offseasonRsn,
                retaliationCrisisState = RetaliationCrisisEngine.evaluateOffseasonEntry(state.retaliationCrisisState),
                extendedNettingCrisisState = ExtendedNettingCrisisEngine.evaluateOffseasonEntry(state.extendedNettingCrisisState),
                civicRiotCrisisState = civicRiotTrigger.updatedState,
                tradedPickLedger = TradeEngine.buildTradedPickLedger(
                    franchises = stadiumCheck.updatedFranchises,
                    currentYear = state.currentYear,
                    activeSession = offSeasonSession,
                    latestCompletedOffSeason = state.latestCompletedOffSeason
                ),
                recentNews = (poConflictNews + extraPlayoffHeadlines + listOf("CHAMPION CROWNED! ${champion.teamFullName} lift the Apex Commissioner Trophy!") + streamCrashHeadlines + stadiumCheck.headlines + listOfNotNull(rivalPoachResult.headline) + minorPoFinals.headlines + playoffFatigueHeadlines + playoffFaSweep.headlines + playoffFacilityTick.headlines + playoffRivalryResult.headlines + playoffInsuranceEval.headlines + playoffInjurySim.headlines + recoveryTick.clearanceHeadlines + statsResult.brokenAlerts + listOfNotNull(potwNews) + state.recentNews).take(20)
            )
            val reviewInput = preTrendState.toPerformanceInput(seasonChampionNameOverride = champion.teamFullName)
            val legacyEval = LeagueLegacyTracker.evaluateAndUnlockMilestones(
                current = preTrendState.jobSecurityLegacyState,
                input = reviewInput,
                isSeasonRollover = false
            )
            legacyEval.newlyUnlockedMilestones.firstOrNull()?.let { milestone ->
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_legacy_milestone_${state.currentYear}_${milestone.id.name}",
                        type = DashboardAlertType.SEASON_MILESTONE,
                        severity = DashboardAlertSeverity.MILESTONE,
                        message = "League Legacy Unlocked: ${milestone.title} (+${milestone.rewardLegacyPoints} Pts)",
                        actionLabel = "Legacy",
                        targetRoute = DashboardSnackbarRoute.STANDINGS
                    )
                )
            }
            val generatedReview = JobSecurityLegacyEngine.generateAnnualReview(
                current = legacyEval.updatedState,
                input = reviewInput
            )
            val reviewHeadline = "ANNUAL PERFORMANCE REVIEW READY (Y${generatedReview.seasonYear}): Grade [${generatedReview.overallGrade.letter}] • ${generatedReview.contractAction.label} (+${generatedReview.legacyPointsAwarded} Legacy Pts)."
            val withReviewState = preTrendState.copy(
                jobSecurityLegacyState = legacyEval.updatedState.copy(
                    latestBreakdown = JobSecurityLegacyEngine.evaluateStakeholders(reviewInput),
                    pendingAnnualReview = generatedReview,
                    lastUpdateHeadline = legacyEval.headlines.firstOrNull() ?: reviewHeadline
                ),
                recentNews = (legacyEval.headlines + listOf(reviewHeadline) + preTrendState.recentNews).take(20)
            )
            val updatedTrends = appendDashboardTrendPoint(
                state = withReviewState,
                periodLabel = "Finals",
                eventTag = "finals_${state.currentYear}"
            )
            return withReviewState.copy(dashboardTrends = updatedTrends)
        } else if (isSeriesRoundStillActive) {
            val nextGames = incompleteSeries.mapNotNull { s ->
                PlayoffSystemEngine.buildNextGameForSeries(
                    series = s,
                    nextWeek = nextWeek,
                    franchises = jackpotFranchises,
                    rivalries = playoffRivalryResult.updatedRivalries,
                    cities = state.cities,
                    ruleBook = state.ruleBook,
                    playoffSystemState = workingPlayoffSys
                )
            }
            val updatedSeriesWithMatchIds = workingPlayoffSys.activeSeries.map { s ->
                val ng = nextGames.find { it.seriesId == s.seriesId }
                if (ng != null) s.copy(gameMatchIds = (s.gameMatchIds + ng.id).distinct()) else s
            }
            val playoffOfficiating = OfficiatingEngine.evaluateWeekOfficiating(
                state = state.officiatingState,
                playedMatches = playedCurrentRound,
                nextMatches = nextGames,
                franchises = jackpotFranchises,
                currentWeek = state.currentWeek,
                seasonYear = state.currentYear,
                isPlayoffs = true
            )
            val playoffDisciplinary = DisciplinaryEngine.generateWeeklyInfractions(
                state = state.disciplinaryState,
                franchises = playoffOfficiating.updatedFranchises.map { team ->
                    poRecordFranchises.find { it.id == team.id }?.let { recTeam -> team.copy(roster = recTeam.roster) } ?: team
                },
                playedMatches = playedCurrentRound,
                ruleBook = state.ruleBook,
                sportType = state.sportType,
                seasonYear = state.currentYear,
                week = state.currentWeek
            )
            val (poPostSuspFranchises, poPostSuspCareers) = PlayerCareerEngine.syncSuspensionMilestones(
                beforeFranchises = playoffOfficiating.updatedFranchises,
                afterFranchises = playoffDisciplinary.updatedFranchises,
                careers = poRecordCareers,
                seasonYear = state.currentYear,
                week = state.currentWeek,
                leagueName = state.leagueName,
                reasonPrefix = "Playoff Disciplinary Suspension"
            )
            val poRoundWinningIds = playedCurrentRound.filter { it.isPlayed }.mapNotNull { m ->
                when {
                    m.homeScore > m.awayScore -> m.homeTeamId
                    m.awayScore > m.homeScore -> m.awayTeamId
                    else -> null
                }
            }
            val (poRoundWinState, poRoundWinFranchises, poRoundWinHeadlines) =
                LeagueReceivershipEngine.recordGameWinConflicts(
                    state = state.receivershipState,
                    franchises = poPostSuspFranchises,
                    winningTeamIds = poRoundWinningIds
                )
            val poRoundReceivershipTick = LeagueReceivershipEngine.tickWeeklyReceivership(
                state = poRoundWinState,
                franchises = poRoundWinFranchises,
                cities = state.cities,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
            val poRoundCashAfterRec = (state.cashReservesMillions + playoffRivalryCashCut + extraPlayoffSystemCashMillions + playoffInsuranceEval.netCashAdjustmentMillions - playoffOfficiating.weeklyTechOpsCostMillions - poRoundReceivershipTick.weeklyCashLossMillions).coerceAtLeast(0L)
            val (poRoundTribunalState, poRoundTribunalHeadline) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
                state = poRoundReceivershipTick.updatedState,
                franchises = poRoundReceivershipTick.updatedFranchises,
                cashReservesMillions = poRoundCashAfterRec,
                fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
            val roundOwnerApproval = (state.ownerApprovalRating + poRoundReceivershipTick.ownerApprovalDelta).coerceIn(5, 100)
            val roundFactionApprovals = OwnerGovernanceEngine.computeFactionApprovals(
                franchises = poRoundReceivershipTick.updatedFranchises,
                fallbackApproval = roundOwnerApproval
            )
            val seriesStandingsNews = incompleteSeries.joinToString(" • ") { "${it.leaderLabel()} (Next: G${it.nextGameNumber})" }
            val roundHeadline = "$currentRoundName Series Update: $seriesStandingsNews"
            val roundConflictNews = listOfNotNull(poRoundTribunalHeadline) + poRoundReceivershipTick.headlines + poRoundWinHeadlines
            val preTrendRoundState = state.copy(
                currentWeek = nextWeek,
                franchises = poRoundReceivershipTick.updatedFranchises,
                ownerApprovalRating = roundOwnerApproval,
                smallMarketApproval = roundFactionApprovals.smallMarketApproval,
                bigMarketApproval = roundFactionApprovals.bigMarketApproval,
                receivershipState = poRoundTribunalState,
                playoffSystemState = workingPlayoffSys.copy(
                    activeSeries = updatedSeriesWithMatchIds,
                    lastSummary = roundHeadline
                ),
                disciplinaryState = playoffDisciplinary.updatedState,
                officiatingState = playoffOfficiating.updatedState,
                broadcastDeals = postCrashBroadcastDeals,
                fanSentimentState = jackpotFanSentiment,
                prDamageControlState = state.prDamageControlState.advanceTurn(),
                leagueIntegrityScore = (state.leagueIntegrityScore + playoffOfficiating.integrityDelta).coerceIn(20, 100),
                cashReservesMillions = poRoundCashAfterRec,
                leagueValuationMillions = state.leagueValuationMillions + playoffFacilityTick.totalLeagueValuationGainMillions,
                lastRevenueBreakdown = playoffRevenue,
                playoffMatches = annotatedAllMatchesSoFar + nextGames,
                currentSeasonPlayedMatches = mergePlayedSeasonMatches(
                    state.currentSeasonPlayedMatches,
                    annotatedAllMatchesSoFar.filter { it.isPlayed }
                ),
                recordBook = statsResult.recordBook,
                weeklyAwards = updatedWeeklyAwards,
                currentWeekPlayerStats = playoffRoundStats,
                seasonPlayerStats = statsResult.seasonStats,
                careerPlayerStats = statsResult.careerStats,
                playerCareers = poPostSuspCareers,
                injuryReportHistory = (playoffInjurySim.newInjuryLogs + state.injuryReportHistory).take(50),
                medicalInsuranceState = playoffInsuranceEval.updatedState,
                rivalries = playoffRivalryResult.updatedRivalries,
                freeAgentPool = playoffFaSweep.updatedPool,
                freeAgentSignings = (playoffFaSweep.newSignings + state.freeAgentSignings).take(40),
                recentNews = (roundConflictNews + extraPlayoffHeadlines + listOf(roundHeadline) + streamCrashHeadlines + playoffDisciplinary.headlines + playoffOfficiating.headlines + playoffFatigueHeadlines + playoffFaSweep.headlines + playoffFacilityTick.headlines + playoffRivalryResult.headlines + playoffInsuranceEval.headlines + playoffInjurySim.headlines + recoveryTick.clearanceHeadlines + statsResult.brokenAlerts + listOfNotNull(potwNews) + state.recentNews).take(20)
            )
            val securityRoundState = preTrendRoundState.copy(
                jobSecurityLegacyState = JobSecurityLegacyEngine.recalculateLiveSecurity(
                    current = preTrendRoundState.jobSecurityLegacyState,
                    input = preTrendRoundState.toPerformanceInput(),
                    eventNote = "$roundLabel Best-of-7 game logged."
                )
            )
            val updatedTrends = appendDashboardTrendPoint(
                state = securityRoundState,
                periodLabel = "PO W$nextWeek",
                eventTag = "po_w$nextWeek"
            )
            return securityRoundState.copy(dashboardTrends = updatedTrends)
        } else {
            val minorPoRound = MinorLeagueEngine.advancePlayoffRound(
                currentMinorState = state.minorLeagueState,
                franchises = jackpotFranchises,
                sportType = sport,
                week = state.currentWeek,
                seasonYear = state.currentYear,
                completeAllRemainingRounds = false
            )
            val postMinorPlayoffFranchises = minorPoRound.updatedFranchises
            val nextMatches: List<GameMatch>
            val roundHeadline: String
            var nextPlayoffSysAfterRound = workingPlayoffSys
            var nextWorldStateAfterRound = state.worldChampionshipState
            if (worldTransition != null) {
                nextMatches = worldTransition.nextMatches
                roundHeadline = worldTransition.headline
                nextWorldStateAfterRound = worldTransition.updatedWorldState
                nextPlayoffSysAfterRound = workingPlayoffSys.copy(
                    activeSeries = worldTransition.nextSeries,
                    superBowlByeWeeksRemaining = if (worldTransition.enterWorldSuperBowlBye) PlayoffSystemEngine.SUPER_BOWL_BYE_WEEKS else 0,
                    lastSummary = worldTransition.headline
                )
            } else {
                val completedRoundWinners = if (effectiveSeriesFormat == PlayoffSeriesFormat.BEST_OF_7_SERIES) {
                    workingPlayoffSys.activeSeries.mapNotNull { s ->
                        postMinorPlayoffFranchises.find { it.id == s.winnerTeamId }
                    }.ifEmpty { roundWinners }
                } else roundWinners
                val nextRoundPairings = resolveNextRoundPairings(
                    currentRoundName = currentRoundName,
                    franchises = postMinorPlayoffFranchises,
                    playoffRules = state.ruleBook.playoffRules,
                    roundWinners = completedRoundWinners
                )
                if (effectiveSeriesFormat == PlayoffSeriesFormat.BEST_OF_7_SERIES && nextRoundPairings.matchups.isNotEmpty()) {
                    val nextRoundIndex = (workingPlayoffSys.activeSeries.maxOfOrNull { it.roundIndex } ?: 1) + 1
                    val (newSeries, game1Matches) = PlayoffSystemEngine.buildSeriesForRound(
                        roundName = nextRoundPairings.nextRoundName,
                        roundIndex = nextRoundIndex,
                        week = nextWeek,
                        matchups = nextRoundPairings.matchups,
                        rivalries = playoffRivalryResult.updatedRivalries,
                        cities = state.cities,
                        ruleBook = state.ruleBook,
                        playoffSystemState = workingPlayoffSys,
                        allFranchises = postMinorPlayoffFranchises
                    )
                    nextMatches = game1Matches
                    roundHeadline = "${nextRoundPairings.headline} (Best-of-7 2-2-1-1-1)"
                    nextPlayoffSysAfterRound = workingPlayoffSys.copy(
                        activeSeries = newSeries,
                        lastSummary = roundHeadline
                    )
                } else {
                    val (builtMatches, builtHeadline) = buildNextPlayoffRound(
                        currentRoundName = currentRoundName,
                        nextWeek = nextWeek,
                        franchises = postMinorPlayoffFranchises,
                        playoffRules = state.ruleBook.playoffRules,
                        roundWinners = completedRoundWinners,
                        rivalries = playoffRivalryResult.updatedRivalries,
                        cities = state.cities
                    )
                    val enteringFinals = builtMatches.size == 1 && builtMatches.first().roundName == "Championship Finals"
                    val hostBid = workingPlayoffSys.selectedHostBid
                    nextMatches = if (enteringFinals && hostBid != null) {
                        builtMatches.map { it.copy(internationalVenueLabel = "${hostBid.stadiumName} (${hostBid.cityName})") }
                    } else builtMatches
                    roundHeadline = builtHeadline
                    nextPlayoffSysAfterRound = workingPlayoffSys.copy(
                        activeSeries = emptyList(),
                        superBowlByeWeeksRemaining = if (enteringFinals) PlayoffSystemEngine.SUPER_BOWL_BYE_WEEKS else 0,
                        lastSummary = builtHeadline
                    )
                }
            }
            val playoffOfficiating = OfficiatingEngine.evaluateWeekOfficiating(
                state = state.officiatingState,
                playedMatches = playedCurrentRound,
                nextMatches = nextMatches,
                franchises = postMinorPlayoffFranchises,
                currentWeek = state.currentWeek,
                seasonYear = state.currentYear,
                isPlayoffs = true
            )
            playoffOfficiating.newIncidents.firstOrNull()?.let { scandal ->
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_po_ref_${scandal.id}",
                        type = DashboardAlertType.OFFICIATING_ALERT,
                        severity = DashboardAlertSeverity.CRITICAL,
                        message = "Playoff Officiating Storm: ${scandal.matchupTitle} (${scandal.fanOutragePct}% outrage)",
                        actionLabel = "Inspect",
                        targetRoute = DashboardSnackbarRoute.OFFICIATING
                    )
                )
            }
            val playoffDisciplinary = DisciplinaryEngine.generateWeeklyInfractions(
                state = state.disciplinaryState,
                franchises = playoffOfficiating.updatedFranchises.map { team ->
                    poRecordFranchises.find { it.id == team.id }?.let { recTeam -> team.copy(roster = recTeam.roster) } ?: team
                },
                playedMatches = playedCurrentRound,
                ruleBook = state.ruleBook,
                sportType = state.sportType,
                seasonYear = state.currentYear,
                week = state.currentWeek
            )
            val (poPostSuspFranchises, poPostSuspCareers) = PlayerCareerEngine.syncSuspensionMilestones(
                beforeFranchises = playoffOfficiating.updatedFranchises,
                afterFranchises = playoffDisciplinary.updatedFranchises,
                careers = poRecordCareers,
                seasonYear = state.currentYear,
                week = state.currentWeek,
                leagueName = state.leagueName,
                reasonPrefix = "Playoff Disciplinary Suspension"
            )
            _seasonProgressionEvents.tryEmit(
                SeasonProgressionEvent.PlayoffRoundCompleted(state.currentYear, currentRoundName, null)
            )
            val playoffRoundStadiumState = playoffFacilityTick.rebuiltStadiumTeamIds.fold(state.stadiumDealState) { acc, teamId ->
                val rebuilt = poPostSuspFranchises.find { it.id == teamId } ?: return@fold acc
                StadiumDealEngine.enqueueNamingRightsOfferForFranchise(
                    currentState = acc,
                    franchise = rebuilt,
                    seasonYear = state.currentYear,
                    triggerReason = NamingRightsTriggerReason.NEW_STADIUM_BUILT,
                    allFranchises = poPostSuspFranchises
                )
            }
            val playoffRoundSponsors = playoffDisciplinary.newIncidents.fold(state.leagueSponsors) { acc, incident ->
                LeagueSponsorsEngine.evaluateScandalForUltimatum(
                    currentState = acc,
                    scandalSourceTitle = "${incident.playerName} • ${incident.incidentTitle}",
                    scandalSummary = incident.incidentSummary,
                    seasonYear = state.currentYear,
                    weekNumber = state.currentWeek,
                    relatedIncident = incident
                )
            }
            val poRoundWinningIds = playedCurrentRound.filter { it.isPlayed }.mapNotNull { m ->
                when {
                    m.homeScore > m.awayScore -> m.homeTeamId
                    m.awayScore > m.homeScore -> m.awayTeamId
                    else -> null
                }
            }
            val (poRoundWinState, poRoundWinFranchises, poRoundWinHeadlines) =
                LeagueReceivershipEngine.recordGameWinConflicts(
                    state = state.receivershipState,
                    franchises = poPostSuspFranchises,
                    winningTeamIds = poRoundWinningIds
                )
            val poRoundReceivershipTick = LeagueReceivershipEngine.tickWeeklyReceivership(
                state = poRoundWinState,
                franchises = poRoundWinFranchises,
                cities = state.cities,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
            val poRoundCashAfterRec = (state.cashReservesMillions + playoffRivalryCashCut + extraPlayoffSystemCashMillions + playoffInsuranceEval.netCashAdjustmentMillions - playoffOfficiating.weeklyTechOpsCostMillions - poRoundReceivershipTick.weeklyCashLossMillions).coerceAtLeast(0L)
            val (poRoundTribunalState, poRoundTribunalHeadline) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
                state = poRoundReceivershipTick.updatedState,
                franchises = poRoundReceivershipTick.updatedFranchises,
                cashReservesMillions = poRoundCashAfterRec,
                fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
            val roundOwnerApproval = (state.ownerApprovalRating + poRoundReceivershipTick.ownerApprovalDelta).coerceIn(5, 100)
            val roundFactionApprovals = OwnerGovernanceEngine.computeFactionApprovals(
                franchises = poRoundReceivershipTick.updatedFranchises,
                fallbackApproval = roundOwnerApproval
            )
            val roundConflictNews = listOfNotNull(poRoundTribunalHeadline) + poRoundReceivershipTick.headlines + poRoundWinHeadlines
            val preTrendRoundState = state.copy(
                currentWeek = nextWeek,
                franchises = poRoundReceivershipTick.updatedFranchises,
                ownerApprovalRating = roundOwnerApproval,
                smallMarketApproval = roundFactionApprovals.smallMarketApproval,
                bigMarketApproval = roundFactionApprovals.bigMarketApproval,
                receivershipState = poRoundTribunalState,
                playoffSystemState = nextPlayoffSysAfterRound,
                worldChampionshipState = nextWorldStateAfterRound,
                internationalOperationsState = InternationalOperationsEngine.evaluateWeeklyBorderVisaCustomsDelay(
                    opsState = state.internationalOperationsState,
                    weekMatches = nextMatches,
                    franchises = poRoundReceivershipTick.updatedFranchises,
                    cities = state.cities,
                    seasonYear = state.currentYear,
                    weekNumber = nextWeek
                ),
                disciplinaryState = playoffDisciplinary.updatedState,
                officiatingState = playoffOfficiating.updatedState,
                stadiumDealState = playoffRoundStadiumState,
                leagueSponsors = playoffRoundSponsors,
                broadcastDeals = postCrashBroadcastDeals,
                fanSentimentState = jackpotFanSentiment,
                prDamageControlState = state.prDamageControlState.advanceTurn(),
                leagueIntegrityScore = (state.leagueIntegrityScore + playoffOfficiating.integrityDelta).coerceIn(20, 100),
                minorLeagueState = minorPoRound.minorState,
                cashReservesMillions = poRoundCashAfterRec,
                leagueValuationMillions = state.leagueValuationMillions + playoffFacilityTick.totalLeagueValuationGainMillions,
                lastRevenueBreakdown = playoffRevenue,
                playoffMatches = annotatedAllMatchesSoFar + nextMatches,
                currentSeasonPlayedMatches = mergePlayedSeasonMatches(
                    state.currentSeasonPlayedMatches,
                    annotatedAllMatchesSoFar.filter { it.isPlayed }
                ),
                recordBook = statsResult.recordBook,
                weeklyAwards = updatedWeeklyAwards,
                currentWeekPlayerStats = playoffRoundStats,
                seasonPlayerStats = statsResult.seasonStats,
                careerPlayerStats = statsResult.careerStats,
                playerCareers = poPostSuspCareers,
                injuryReportHistory = (playoffInjurySim.newInjuryLogs + state.injuryReportHistory).take(50),
                medicalInsuranceState = playoffInsuranceEval.updatedState,
                rivalries = playoffRivalryResult.updatedRivalries,
                freeAgentPool = playoffFaSweep.updatedPool,
                freeAgentSignings = (playoffFaSweep.newSignings + state.freeAgentSignings).take(40),
                recentNews = (roundConflictNews + extraPlayoffHeadlines + listOf(roundHeadline) + streamCrashHeadlines + playoffDisciplinary.headlines + playoffOfficiating.headlines + minorPoRound.headlines + playoffFatigueHeadlines + playoffFaSweep.headlines + playoffFacilityTick.headlines + playoffRivalryResult.headlines + playoffInsuranceEval.headlines + playoffInjurySim.headlines + recoveryTick.clearanceHeadlines + statsResult.brokenAlerts + listOfNotNull(potwNews) + state.recentNews).take(20)
            )
            val securityRoundState = preTrendRoundState.copy(
                jobSecurityLegacyState = JobSecurityLegacyEngine.recalculateLiveSecurity(
                    current = preTrendRoundState.jobSecurityLegacyState,
                    input = preTrendRoundState.toPerformanceInput(),
                    eventNote = "$roundLabel concluded; playoff ratings & officiating audited."
                )
            )
            val updatedTrends = appendDashboardTrendPoint(
                state = securityRoundState,
                periodLabel = "PO W$nextWeek",
                eventTag = "po_w$nextWeek"
            )
            return securityRoundState.copy(dashboardTrends = updatedTrends)
        }
    }

    private data class NextRoundPairings(
        val nextRoundName: String,
        val matchups: List<Pair<Franchise, Franchise>>,
        val headline: String
    )

    private fun resolveNextRoundPairings(
        currentRoundName: String,
        franchises: List<Franchise>,
        playoffRules: PlayoffRules,
        roundWinners: List<Franchise>
    ): NextRoundPairings {
        val seeds = calculatePlayoffSeeds(franchises, playoffRules)
        if (franchises.size < 2 && roundWinners.size < 2) {
            return NextRoundPairings("Playoffs", emptyList(), "Postseason bracket awaiting eligible teams.")
        }
        val orderedSeeds = seeds.map { it.franchise }.ifEmpty { franchises }
        val seedRank = orderedSeeds.mapIndexed { idx, f -> f.id to idx }.toMap()
        fun higherFirst(a: Franchise, b: Franchise): Pair<Franchise, Franchise> {
            val ra = seedRank[a.id] ?: Int.MAX_VALUE
            val rb = seedRank[b.id] ?: Int.MAX_VALUE
            return if (ra <= rb) a to b else b to a
        }

        return when (currentRoundName) {
            "Global Opening Round" -> {
                val winnerIds = roundWinners.map { it.id }.toSet()
                val byeTeamsCount = (8 - roundWinners.size).coerceAtLeast(0)
                val qfByes = orderedSeeds.filter { it.id !in winnerIds }.take(byeTeamsCount)
                val qfField = (qfByes + roundWinners).distinctBy { it.id }
                val pairs = mutableListOf<Pair<Franchise, Franchise>>()
                for (i in 0 until qfField.size / 2) {
                    val hTeam = qfField[i]
                    val aTeam = qfField[qfField.size - 1 - i]
                    if (hTeam.id != aTeam.id) pairs.add(higherFirst(hTeam, aTeam))
                }
                NextRoundPairings("Playoff Quarterfinals", pairs, "Global Opening Round concluded! Playoff Quarterfinals bracket locked.")
            }
            "Wild Card Opening Round" -> {
                val seed1 = orderedSeeds.getOrNull(0)
                val seed2 = orderedSeeds.getOrNull(1)
                val seed3 = orderedSeeds.getOrNull(2)
                val wcLast = roundWinners.lastOrNull()
                val wcFirst = roundWinners.firstOrNull()
                if (roundWinners.size == 1 && seed1 != null && seed2 != null && seed3 != null && wcFirst != null) {
                    NextRoundPairings(
                        "Championship Semifinals",
                        listOf(higherFirst(seed1, wcFirst), higherFirst(seed2, seed3)),
                        "Wild Card round complete! Semifinals: ${seed1.teamFullName} vs ${wcFirst.teamFullName} & ${seed2.teamFullName} vs ${seed3.teamFullName}"
                    )
                } else if (seed1 != null && seed2 != null && wcLast != null && wcFirst != null && roundWinners.size >= 2) {
                    NextRoundPairings(
                        "Championship Semifinals",
                        listOf(higherFirst(seed1, wcLast), higherFirst(seed2, wcFirst)),
                        "Wild Card round complete! Semifinals: ${seed1.teamFullName} vs ${wcLast.teamFullName} & ${seed2.teamFullName} vs ${wcFirst.teamFullName}"
                    )
                } else {
                    val fallbackPair = (roundWinners + orderedSeeds).distinctBy { it.id }
                    val pairs = if (fallbackPair.size >= 2) listOf(higherFirst(fallbackPair[0], fallbackPair[1])) else emptyList()
                    NextRoundPairings("Championship Finals", pairs, "Wild Card concluded! Next postseason round scheduled.")
                }
            }
            "Playoff Quarterfinals" -> {
                val winnerIds = roundWinners.map { it.id }.toSet()
                val topBye = orderedSeeds.firstOrNull { it.id !in winnerIds } ?: orderedSeeds.firstOrNull()
                val semiField = (if (roundWinners.size == 3 && topBye != null) {
                    listOf(topBye) + roundWinners
                } else {
                    roundWinners
                }).distinctBy { it.id }
                when {
                    semiField.size >= 4 -> NextRoundPairings(
                        "Championship Semifinals",
                        listOf(higherFirst(semiField[0], semiField[3]), higherFirst(semiField[1], semiField[2])),
                        "Quarterfinals concluded! Contenders advance to the Championship Semifinals."
                    )
                    semiField.size >= 2 -> NextRoundPairings(
                        "Championship Finals",
                        listOf(higherFirst(semiField[0], semiField[1])),
                        "Quarterfinals concluded! Contenders advance to the Championship Finals."
                    )
                    else -> NextRoundPairings("Championship Semifinals", emptyList(), "Quarterfinals concluded!")
                }
            }
            else -> {
                val distinctWinners = roundWinners.distinctBy { it.id }
                val finalsHome = distinctWinners.getOrNull(0) ?: orderedSeeds.firstOrNull()
                val finalsAway = distinctWinners.getOrNull(1)
                    ?: orderedSeeds.firstOrNull { it.id != finalsHome?.id }
                val pairs = if (finalsHome != null && finalsAway != null && finalsHome.id != finalsAway.id) {
                    listOf(higherFirst(finalsHome, finalsAway))
                } else emptyList()
                val hl = if (finalsHome != null && finalsAway != null) {
                    "Semifinals concluded! Finals showdown: ${finalsHome.teamFullName} vs ${finalsAway.teamFullName}"
                } else {
                    "Semifinals concluded!"
                }
                NextRoundPairings("Championship Finals", pairs, hl)
            }
        }
    }

    private fun buildNextPlayoffRound(
        currentRoundName: String,
        nextWeek: Int,
        franchises: List<Franchise>,
        playoffRules: PlayoffRules,
        roundWinners: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>
    ): Pair<List<GameMatch>, String> {
        val pairings = resolveNextRoundPairings(currentRoundName, franchises, playoffRules, roundWinners)
        val matches = pairings.matchups.mapIndexed { idx, (hTeam, aTeam) ->
            val idPrefix = when (pairings.nextRoundName) {
                "Playoff Quarterfinals" -> "playoff_qf_${idx + 1}"
                "Championship Semifinals" -> "playoff_semi${idx + 1}"
                else -> "playoff_finals"
            }
            GameMatch(idPrefix, nextWeek, hTeam.id, aTeam.id, roundName = pairings.nextRoundName)
        }
        val annotated = RivalryEngine.annotateMatchesWithRivalries(matches, franchises, rivalries, cities, isPlayoffs = true)
        return annotated to pairings.headline
    }

    fun finalizeAndInaugurateNewSeason(state: LeagueUiState): LeagueUiState {
        val rawSession = state.activeOffSeasonSession ?: OffSeasonEngine.createOffSeasonSession(
            year = state.currentYear,
            franchises = state.franchises,
            sportType = state.sportType,
            ruleBook = state.ruleBook,
            initialParity = state.competitiveParityScore,
            careerStats = state.careerPlayerStats,
            seasonStats = state.seasonPlayerStats,
            weeklyAwards = state.weeklyAwards,
            champion = state.seasonChampion,
            autoCompleteDraft = true,
            playerMakeup = state.playerMakeup
        )
        val session = if (!rawSession.isDraftCompleted) {
            OffSeasonEngine.autoCompleteDraft(rawSession, state.franchises, state.sportType)
        } else rawSession

        val archivedCeremony = session.awardsCeremony?.copy(isPresented = true)
        val updatedPastCeremonies = if (archivedCeremony != null) {
            if (state.pastAwardsCeremonies.any { it.year == archivedCeremony.year }) {
                state.pastAwardsCeremonies.map { if (it.year == archivedCeremony.year) archivedCeremony else it }
            } else listOf(archivedCeremony) + state.pastAwardsCeremonies
        } else state.pastAwardsCeremonies

        val nextYear = state.currentYear + 1
        val careerRollover = PlayerCareerEngine.runOffseasonRollover(
            finishedYear = state.currentYear,
            nextYear = nextYear,
            sportType = state.sportType,
            leagueName = state.leagueName,
            franchises = state.franchises,
            seasonStats = state.seasonPlayerStats,
            awardsCeremony = archivedCeremony,
            champion = state.seasonChampion,
            rivalLeague = state.rivalLeague,
            draftPicks = session.draftPicks,
            existingCareers = state.playerCareers,
            existingHallOfFame = state.hallOfFame + session.hallOfFameInductees,
            countRivalLeagueSeasons = state.countRivalLeagueSeasonsInHof
        )

        val existingHofIds = state.hallOfFame.map { it.id }.toSet()
        val existingHofPlayerIds = state.hallOfFame.map { it.playerId }.toSet()
        val newInductees = (session.hallOfFameInductees + careerRollover.newHallOfFameInductees)
            .distinctBy { it.playerId.ifBlank { it.id } }
            .filter { it.id !in existingHofIds && (it.playerId.isBlank() || it.playerId !in existingHofPlayerIds) }
        val updatedHallOfFame = newInductees + state.hallOfFame

        val finishedSeasonRecords = state.franchises.associate { it.id to (it.wins to it.losses) }
        val preHealFranchises = careerRollover.updatedFranchises.map { team ->
            val movement = session.teamMovements.find { it.franchiseId == team.id }
            val newRating = movement?.endRating ?: team.rosterRating
            val draftedForTeam = session.draftPicks.filter { it.franchiseId == team.id }.mapNotNull { it.draftedPlayer }
            val existingPlayerIds = team.roster.map { it.id }.toSet()
            val newRookiesToAdd = draftedForTeam.filter { it.id !in existingPlayerIds }.mapIndexed { offset, rp ->
                rp.copy(depthOrder = team.roster.size + offset, isStarter = false)
            }
            val addedPayroll = newRookiesToAdd.sumOf { it.salaryMillions }
            val hasGenerationalStar = team.permanentGenerationalHypeBonus > 0 ||
                team.roster.any { it.isGenerational } ||
                newRookiesToAdd.any { it.isGenerational }
            team.copy(
                rosterRating = newRating,
                annualPayrollMillions = team.annualPayrollMillions + addedPayroll,
                roster = team.roster + newRookiesToAdd,
                permanentGenerationalHypeBonus = if (hasGenerationalStar) maxOf(team.permanentGenerationalHypeBonus, 15) else 0,
                wins = 0, losses = 0, pointsFor = 0, pointsAgainst = 0, rivalryTicketBonusMillions = 0.0,
                fatigue = 0
            )
        }
        val healedFranchises = InjuryEngine.recoverOffSeasonInjuries(preHealFranchises)
        val offSeasonFacilityTick = FacilityEngine.advanceWeeklyConstruction(healedFranchises, completeAllRemaining = true)
        val updatedFranchises = FacilityEngine.applyOffSeasonFacilityAppreciation(offSeasonFacilityTick.updatedFranchises)
        val facilityAppreciationDelta = updatedFranchises.sumOf { it.facilities.accumulatedFacilityValueMillions } -
            offSeasonFacilityTick.updatedFranchises.sumOf { it.facilities.accumulatedFacilityValueMillions }

        val retiredIdsThisOffseason = careerRollover.retiredPlayers.map { it.id }.toSet()
        val updatedCareerStats = state.careerPlayerStats.mapValues { (pId, cStat) ->
            when {
                pId in retiredIdsThisOffseason -> cStat.copy(isRetired = true, seasonsPlayed = cStat.seasonsPlayed + 1)
                !cStat.isRetired -> cStat.copy(seasonsPlayed = cStat.seasonsPlayed + 1)
                else -> cStat
            }
        }
        val newBroadcastDeal = if (state.activeBroadcast.yearsRemaining <= 1) {
            state.activeBroadcast.copy(
                annualPayoutMillions = (state.activeBroadcast.annualPayoutMillions * 1.15).toLong(),
                yearsRemaining = 3
            )
        } else {
            state.activeBroadcast.copy(yearsRemaining = state.activeBroadcast.yearsRemaining - 1)
        }

        val (rolledLeagueSponsors, sponsorExpiryNews) = LeagueSponsorsEngine.advanceOffseasonContracts(state.leagueSponsors)
        val rolledPrState = state.prDamageControlState.advanceOffseason(nextYear)
        val broadcastOffseasonOutcome = BroadcastDealsEngine.advanceOffseasonDeals(
            state = state.broadcastDeals,
            nextYear = nextYear
        )
        val rawRolledDeals = broadcastOffseasonOutcome.updatedState
        val rolledBroadcastDeals = rawRolledDeals.activeAuctionSession?.let { auction ->
            val hydratedBidding = BroadcastBiddingEngine.createSlotSession(
                slotType = auction.slotType,
                slotOffers = auction.offers,
                currentContract = newBroadcastDeal,
                teamCount = state.franchises.size,
                playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
                currentFanbaseMillions = state.totalLeagueFanbaseMillions,
                currentYear = nextYear
            )
            rawRolledDeals.copy(activeAuctionSession = auction.copy(biddingSession = hydratedBidding))
        } ?: rawRolledDeals
        if (rolledBroadcastDeals.activeAuctionSession != null) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_media_auction_${nextYear}_${rolledBroadcastDeals.activeAuctionSession.slotType.key}",
                    type = DashboardAlertType.FINANCIAL_MILESTONE,
                    severity = DashboardAlertSeverity.MILESTONE,
                    message = "Media Rights Auction Open: ${rolledBroadcastDeals.activeAuctionSession.slotType.displayName} expired!",
                    actionLabel = "Media",
                    targetRoute = DashboardSnackbarRoute.FINANCES
                )
            )
        }

        // Decrement CBA years remaining & scale next season's Salary Cap from annual league revenue (including stadium naming rights, league sponsors & 3 broadcast deal slots)
        val committeeTvBonusRollover = RuleCommitteeEngine.computeSimulationModifiers(
            ruleBook = state.ruleBook,
            sportType = state.sportType,
            state = state.ruleCommitteeState
        ).annualTvInventoryBonusMillions
        val capProjection = LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = state.franchises,
            activeBroadcast = newBroadcastDeal,
            unionAgreement = state.unionAgreement,
            leagueSponsors = rolledLeagueSponsors,
            ticketConcessionCapActive = state.prDamageControlState.ticketConcessionCapActiveThisSeason,
            broadcastDeals = rolledBroadcastDeals,
            merchRevenueBoostPct = state.endorsementCrisis.merchRevenueBoostPct,
            rsnRevenueAdjustmentMillions = state.rsnCrisis.annualRevenueAdjustmentMillions,
            luxuryBoxRevenueMultiplier = ExtendedNettingCrisisEngine.luxuryBoxRevenueMultiplier(state.ruleBook),
            committeeTvBonusMillions = committeeTvBonusRollover
        )
        val preservedCbaYears = state.cbaYearsLeft.coerceAtLeast(state.unionAgreement.cbaYearsRemaining).coerceAtLeast(0)
        val rsnCapPenalty = if (!state.rsnCrisis.salaryCapStabilized) state.rsnCrisis.salaryCapDropMillions else 0L
        val nextCapAfterCrises = if (rsnCapPenalty > 0L) {
            (state.unionAgreement.salaryCapMillions - rsnCapPenalty)
                .coerceAtLeast((state.startingEra.initialSalaryCapMillions / 2L).coerceAtLeast(8L))
        } else {
            capProjection.nextSalaryCapMillions
        }
        val permanentUnionCeiling = (100 - state.endorsementCrisis.permanentUnionHappinessPenalty).coerceIn(10, 100)
        val finishedWasLockout = state.unionAgreement.isLockoutActive ||
            state.unionAgreement.lockoutWeeksLost >= state.ruleBook.regularSeasonWeeks
        val nextConsecutiveLockouts = if (finishedWasLockout) {
            state.unionAgreement.consecutiveLockoutSeasons + 1
        } else {
            0
        }
        val rolledUnionAgreement = state.unionAgreement.copy(
            cbaYearsRemaining = preservedCbaYears,
            salaryCapMillions = nextCapAfterCrises,
            unionSatisfaction = state.unionAgreement.unionSatisfaction.coerceIn(10, permanentUnionCeiling),
            consecutiveLockoutSeasons = nextConsecutiveLockouts
        )
        val rolledRsnCrisis = state.rsnCrisis.copy(
            annualRevenueAdjustmentMillions = 0L,
            salaryCapDropMillions = 0L
        )

        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(
            franchises = updatedFranchises, cities = state.cities, currentRivalries = state.rivalries, seasonYear = nextYear
        )
        val targetRegWeeks = state.ruleBook.regularSeasonWeeks.coerceIn(14, 24)
        val targetByeWeeks = state.ruleBook.byeWeeksPerTeam.coerceIn(0, 2)
        val rawUpcoming = state.seasonScheduleState.upcomingPlan
        val promotedSchedule = when {
            rawUpcoming != null && rawUpcoming.slots.isNotEmpty() -> {
                val aligned = if (rawUpcoming.regularSeasonWeeks != targetRegWeeks || rawUpcoming.byeWeeksPerTeam != targetByeWeeks) {
                    ScheduleCalendarEngine.resizeScheduleForSeasonLength(
                        plan = rawUpcoming.copy(targetYear = nextYear),
                        newRegularSeasonWeeks = targetRegWeeks,
                        franchises = updatedFranchises,
                        rivalries = syncedRivalries,
                        unionAgreement = rolledUnionAgreement,
                        newByeWeeksPerTeam = targetByeWeeks
                    )
                } else {
                    rawUpcoming.copy(targetYear = nextYear)
                }
                if (aligned.isApproved) aligned else aligned.copy(
                    approvalStatus = ScheduleApprovalStatus.APPROVED_BY_BOARD,
                    lastVoteSummary = "Ratified automatically with $nextYear season inauguration."
                )
            }
            else -> ScheduleCalendarEngine.generateFullSeasonSchedule(
                targetYear = nextYear,
                regularSeasonWeeks = targetRegWeeks,
                franchises = updatedFranchises,
                rivalries = syncedRivalries,
                cities = state.cities,
                sportType = state.sportType,
                byeWeeksPerTeam = targetByeWeeks
            ).copy(
                approvalStatus = ScheduleApprovalStatus.APPROVED_BY_BOARD,
                lastVoteSummary = "Auto-generated $targetRegWeeks-week schedule ($targetByeWeeks bye/team) for Season $nextYear."
            )
        }
        val nextScheduleHistory = state.seasonScheduleState.activeSeasonSchedule?.let {
            (listOf(it) + state.seasonScheduleState.pastSeasonPlans).take(6)
        } ?: state.seasonScheduleState.pastSeasonPlans
        val nextSeasonScheduleState = SeasonScheduleState(
            upcomingPlan = null,
            activeSeasonSchedule = promotedSchedule,
            pastSeasonPlans = nextScheduleHistory,
            activeFlexDemand = null,
            flexEvaluatedWeeks = emptySet(),
            pendingFlexInjuryTeamIds = emptySet(),
            pendingTvPayoutDeductionMillions = 0L,
            flexHistory = state.seasonScheduleState.flexHistory
        )
        val initialMatches = ScheduleCalendarEngine.buildWeekMatchesFromPlan(
            plan = promotedSchedule,
            week = 1,
            franchises = updatedFranchises,
            rivalries = syncedRivalries,
            cities = state.cities,
            sportType = state.sportType
        )
        val completedSession = session.copy(
            isCompleted = true, awardsCeremony = archivedCeremony, hofClassRatified = true, currentStep = OffSeasonStep.SUMMARY
        )
        val hofNote = if (newInductees.isNotEmpty()) " Hall of Fame Class (${newInductees.joinToString(", ") { it.name }}) enshrined!" else ""
        val facilityNote = if (facilityAppreciationDelta > 0L) " Franchise infrastructure appreciated +\$${facilityAppreciationDelta}M." else ""
        val schedNote = " ${promotedSchedule.regularSeasonWeeks}W calendar (${promotedSchedule.holidayShowcaseCount} Holiday, ${promotedSchedule.internationalGameCount} Intl) locked."
        val capHeadlineNote = if (capProjection.salaryCapIncreaseMillions > 0L) {
            " Salary Cap rose +\$${capProjection.salaryCapIncreaseMillions}M to \$${capProjection.nextSalaryCapMillions}M (backed by \$${capProjection.totalNamingRightsRevenueMillions}M stadium naming rights & \$${capProjection.annualLeagueRevenueMillions}M annual revenue)."
        } else ""
        val headline = "OFF-SEASON CONCLUDED: Season $nextYear Pre-Season Training Camp opens with ${session.draftPicks.size} newly drafted rookies! Parity Index: ${session.finalParityScore}/100.$hofNote$facilityNote$schedNote$capHeadlineNote"

        val refreshedFaPool = FreeAgencyEngine.replenishFreeAgentPool(
            currentPool = state.freeAgentPool, franchises = updatedFranchises, sportType = state.sportType,
            seasonYear = nextYear, minPoolSize = 22, seedOffset = nextYear,
            playerMakeup = state.playerMakeup,
            salaryScaleFactor = state.startingEra.economicScaleFactor
        )
        val offseasonRivalCheck = RivalLeagueEngine.processOffseasonPoaching(
            rivalLeague = state.rivalLeague,
            freeAgentPool = refreshedFaPool,
            seasonYear = state.currentYear,
            existingCities = state.cities
        )
        var careersAfterPoach = careerRollover.updatedCareers
        offseasonRivalCheck.newlyPoachedPlayers.forEach { poached ->
            val (_, nextC) = PlayerCareerEngine.logMilestone(
                careers = careersAfterPoach,
                franchises = emptyList(),
                playerId = poached.id,
                playerName = poached.name,
                milestone = PlayerCareerMilestone(
                    id = "ms_rival_${poached.id}_${state.currentYear}",
                    year = state.currentYear,
                    type = MilestoneType.RIVAL_DEFECTION,
                    title = "Defected to ${offseasonRivalCheck.updatedRivalLeague.name}",
                    detail = "Signed marquee rival contract departing ${poached.formerFranchiseName}.",
                    teamName = "${offseasonRivalCheck.updatedRivalLeague.name} Select",
                    leagueName = offseasonRivalCheck.updatedRivalLeague.name
                ),
                markInRivalLeague = true
            )
            careersAfterPoach = nextC
        }
        if (offseasonRivalCheck.triggeredAbsorptionNegotiation != null) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_rival_absorption_roll_${state.currentYear}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = offseasonRivalCheck.triggeredAbsorptionNegotiation.headline,
                    actionLabel = "Summit",
                    targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
                )
            )
        }
        val postRookiePoachAttempt = RivalLeagueEngine.evaluateGenerationalPoachPostRookieContract(
            rivalLeague = offseasonRivalCheck.updatedRivalLeague,
            franchises = updatedFranchises,
            expiringPlayerIds = careerRollover.expiringGenerationalRookieIds,
            seasonYear = nextYear
        )
        val finalRolloverRivalLeague = if (postRookiePoachAttempt != null) {
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_gen_post_poach_${nextYear}_${postRookiePoachAttempt.prospectOrPlayerId}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = postRookiePoachAttempt.headline,
                    actionLabel = "Rival Watch",
                    targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
                )
            )
            offseasonRivalCheck.updatedRivalLeague.copy(
                activeGenerationalPoachAttempt = postRookiePoachAttempt,
                lastActionFeedback = postRookiePoachAttempt.headline
            )
        } else {
            offseasonRivalCheck.updatedRivalLeague
        }
        val rolledPickFranchises = TradeEngine.rollDraftPicksForNewSeason(
            franchises = updatedFranchises, finishedYear = state.currentYear, nextYear = nextYear,
            deferredSlots = session.draftOrderSlots.filter { it.retainedDueToProtection }
        )
        val nextSeasonLedger = TradeEngine.buildTradedPickLedger(
            franchises = rolledPickFranchises, currentYear = nextYear, activeSession = null, latestCompletedOffSeason = completedSession
        )
        val minorRollover = MinorLeagueEngine.rolloverForNewSeason(
            currentMinorState = state.minorLeagueState, franchises = rolledPickFranchises,
            sportType = state.sportType, finishedYear = state.currentYear, nextYear = nextYear
        )
        val stadiumRolloverRaw = StadiumDealEngine.processOffseasonStadiumsAndCheckUltimatums(
            currentState = state.stadiumDealState,
            franchises = minorRollover.updatedFranchises,
            seasonYear = state.currentYear,
            seasonRecordsByFranchiseId = finishedSeasonRecords
        )
        val rolloverRebuiltById = if (offSeasonFacilityTick.rebuiltStadiumTeamIds.isNotEmpty()) {
            stadiumRolloverRaw.updatedFranchises.associateBy { it.id }
        } else emptyMap()
        val stadiumStateAfterRebuilds = offSeasonFacilityTick.rebuiltStadiumTeamIds.fold(stadiumRolloverRaw.updatedStadiumDealState) { acc, teamId ->
            val rebuilt = rolloverRebuiltById[teamId] ?: return@fold acc
            val rec = finishedSeasonRecords[teamId]
            StadiumDealEngine.enqueueNamingRightsOfferForFranchise(
                currentState = acc,
                franchise = rebuilt,
                seasonYear = state.currentYear,
                triggerReason = NamingRightsTriggerReason.NEW_STADIUM_BUILT,
                winsOverride = rec?.first,
                lossesOverride = rec?.second,
                allFranchises = stadiumRolloverRaw.updatedFranchises
            )
        }
        val stadiumRolloverCheck = stadiumRolloverRaw.copy(updatedStadiumDealState = stadiumStateAfterRebuilds)
        if (stadiumRolloverCheck.triggeredBankruptcyScandals.isNotEmpty()) {
            val scandal = stadiumRolloverCheck.triggeredBankruptcyScandals.first()
            emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_sponsor_scandal_roll_${state.currentYear}_${scandal.franchiseId}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = scandal.headline,
                    actionLabel = "Replace",
                    targetRoute = DashboardSnackbarRoute.STADIUM_ULTIMATUM
                )
            )
        }

        val rolledRefs = state.officiatingState.referees.map {
            it.copy(
                fatigueLevel = 8,
                blownCallsSeason = 0,
                gamesOfficiatedSeason = 0,
                isRestedOrBenched = false,
                benchWeeksRemaining = 0
            )
        }
        val rolledRefUnion = state.officiatingState.unionState.copy(
            cbaYearsRemaining = (state.officiatingState.unionState.cbaYearsRemaining - 1).coerceAtLeast(0)
        )
        val rolledOfficiatingState = state.officiatingState.copy(
            referees = rolledRefs,
            unionState = rolledRefUnion,
            assignments = OfficiatingEngine.buildAssignmentsForMatches(
                matches = initialMatches,
                referees = rolledRefs,
                franchises = minorRollover.updatedFranchises,
                unionState = rolledRefUnion,
                techCatalog = state.officiatingState.techCatalog,
                week = 1
            ),
            lastAuditHeadline = "Season $nextYear NLOA officiating roster reset and certified."
        )

        val broadcastSentimentMod = broadcastOffseasonOutcome.appliedFanSentimentModifier
        val reputationSyncedFranchises = TeamReputationEngine.refreshAllFranchiseReputations(
            franchises = stadiumRolloverCheck.updatedFranchises,
            salaryCapMillions = rolledUnionAgreement.salaryCapMillions,
            incrementLowSpendingSeason = false
        ).let { list ->
            if (broadcastSentimentMod != 0) {
                list.map { team ->
                    team.copy(
                        fanMorale = (team.fanMorale + broadcastSentimentMod).coerceIn(5, 100),
                        fanLoyalty = (team.fanLoyalty + broadcastSentimentMod).coerceIn(5, 100)
                    )
                }
            } else list
        }
        val targetedPostRookieId = postRookiePoachAttempt?.prospectOrPlayerId
        val contractNormalizedFranchises = reputationSyncedFranchises.map { team ->
            val renewedRoster = team.roster.map { rp ->
                if (rp.isRookieContract && rp.contractYearsRemaining == 0 && rp.id != targetedPostRookieId) {
                    rp.copy(contractYearsRemaining = 4, isRookieContract = false)
                } else rp
            }
            team.copy(roster = renewedRoster)
        }
        val nextDraftClass = DraftClassGenerator.generateProceduralClass(
            year = nextYear,
            poolSize = 18,
            sportType = state.sportType,
            playerMakeup = state.playerMakeup
        )
        val coachCarousel = HeadCoachEngine.runOffseasonCoachingCarousel(
            franchises = contractNormalizedFranchises.map { team ->
                val rec = finishedSeasonRecords[team.id]
                if (rec != null) team.copy(wins = rec.first, losses = rec.second) else team
            },
            seasonYear = state.currentYear
        )
        val postCarouselWithJerseys = coachCarousel.updatedFranchises.map { team ->
            team.copy(wins = 0, losses = 0)
        }
        val jerseyRetirementOutcome = TrophyCabinetEngine.evaluateAutoRetiredJerseysOnRollover(
            franchises = state.franchises,
            careerStats = updatedCareerStats,
            hallOfFame = updatedHallOfFame,
            existingRetiredJerseys = state.retiredJerseys,
            retiredPlayers = careerRollover.retiredPlayers,
            seasonYear = state.currentYear
        )
        val postCarouselFranchises = TrophyCabinetEngine.assignMissingJerseyNumbers(
            franchises = postCarouselWithJerseys,
            retiredJerseys = jerseyRetirementOutcome.allRetiredJerseys
        )
        val deferredPatchedHeadline = if (state.headCoachingState.deferredRuleIdsForOffseason.isNotEmpty()) {
            "OFFSEASON BYLAW PATCH: Closed ${state.headCoachingState.deferredRuleIdsForOffseason.size} deferred rule loophole(s) ahead of $nextYear campaign."
        } else null
        val rolledHeadCoachingState = state.headCoachingState.copy(
            activeRuleLoophole = null,
            activeCoachingScandal = null,
            deferredRuleIdsForOffseason = emptyList(),
            lastOffseasonTurnover = coachCarousel.turnoverRecords,
            lastHeadline = coachCarousel.headlines.firstOrNull()
                ?: state.headCoachingState.lastHeadline
        )
        val completedWithCarousel = completedSession.copy(
            coachTurnovers = coachCarousel.turnoverRecords
        )
        val rolledPlayoffSystem = PlayoffSystemEngine.ensureHostBidsForSeason(
            state = state.playoffSystemState.copy(
                seriesFormat = state.ruleBook.playoffRules.seriesFormat,
                superBowlByeWeeksRemaining = 0,
                activeHalftimeAdEvent = null,
                halftimeChoiceResolved = null,
                halftimeControversyTriggered = false,
                lastSuperBowlSnowGame = false,
                activeSeries = emptyList(),
                activeGame7JackpotAlert = null,
                totalPlayoffGateMillionsThisSeason = 0L,
                totalPlayoffTvJackpotMillionsThisSeason = 0L
            ),
            seasonYear = nextYear,
            cities = state.cities,
            franchises = postCarouselFranchises,
            sportType = state.sportType,
            blacklistedCities = state.civicRiotCrisisState.activeBlacklistedKeysForYear(nextYear)
        )
        val preTriggerState = state.copy(
            currentYear = nextYear,
            currentWeek = 1,
            totalWeeks = ScheduleCalendarEngine.totalWeeksFor(targetRegWeeks),
            seasonPhase = SeasonPhase.PRE_SEASON,
            competitiveParityScore = session.finalParityScore,
            franchises = postCarouselFranchises,
            retiredJerseys = jerseyRetirementOutcome.allRetiredJerseys,
            headCoachingState = rolledHeadCoachingState,
            playoffSystemState = rolledPlayoffSystem,
            worldChampionshipState = state.worldChampionshipState.copy(
                isIntercontinentalEnabled = WorldChampionshipEngine.isDualHemisphereActive(
                    franchises = postCarouselFranchises,
                    enabledConferences = state.realignmentPlayoffState.enabledConferences
                ),
                stage = WorldChampionshipStage.INACTIVE,
                regionalChampions = emptyList(),
                worldChampionId = null,
                worldChampionName = null,
                worldRunnerUpName = null,
                globalBroadcastRevenueMillions = 0L,
                lastWorldSummary = "World Championship format (${state.worldChampionshipState.selectedFormat.shortBadge}) ready for Season $nextYear."
            ),
            internationalOperationsState = state.internationalOperationsState.copy(
                activeCurrencySqueeze = null,
                activeBorderDelayEvent = null
            ),
            minorLeagueState = minorRollover.minorState,
            freeAgentPool = offseasonRivalCheck.updatedFreeAgentPool,
            rivalLeague = finalRolloverRivalLeague,
            stadiumDealState = stadiumRolloverCheck.updatedStadiumDealState,
            leagueSponsors = rolledLeagueSponsors,
            broadcastDeals = rolledBroadcastDeals,
            prDamageControlState = rolledPrState,
            rsnCrisis = rolledRsnCrisis,
            annualRandomEventState = AnnualRandomEventEngine.ensureSeasonPlan(
                state = state.annualRandomEventState,
                seasonYear = nextYear
            ),
            unionAgreement = rolledUnionAgreement,
            cbaYearsLeft = preservedCbaYears,
            lockoutState = LockoutState(),
            showCbaBargainingSummit = false,
            officiatingState = rolledOfficiatingState,
            leagueValuationMillions = state.leagueValuationMillions + offSeasonFacilityTick.totalLeagueValuationGainMillions + facilityAppreciationDelta,
            leagueIntegrityScore = (state.leagueIntegrityScore - stadiumRolloverCheck.totalLeaguePrDrain).coerceIn(0, 100),
            activeBroadcast = newBroadcastDeal,
            broadcastBiddingSession = if (rolledBroadcastDeals.activeAuctionSession != null) {
                state.broadcastBiddingSession.copy(
                    isBiddingStopped = false,
                    biddingStoppedReason = null,
                    focusedSlotType = rolledBroadcastDeals.activeAuctionSession.slotType,
                    lastEscalationSummary = rolledBroadcastDeals.lastSummary
                )
            } else {
                state.broadcastBiddingSession
            },
            currentWeekMatches = initialMatches,
            playoffMatches = emptyList(),
            currentSeasonPlayedMatches = emptyList(),
            selectedBoxScoreMatch = null,
            seasonChampion = null,
            seasonRunnerUp = null,
            showOffSeasonScreen = false,
            activeOffSeasonSession = null,
            latestCompletedOffSeason = completedWithCarousel,
            upcomingDraftClassYear = nextYear,
            upcomingDraftClass = nextDraftClass,
            seasonScheduleState = nextSeasonScheduleState,
            hallOfFame = updatedHallOfFame,
            pastAwardsCeremonies = updatedPastCeremonies,
            seasonPlayerStats = emptyMap(),
            currentWeekPlayerStats = emptyList(),
            careerPlayerStats = updatedCareerStats,
            playerCareers = careersAfterPoach,
            tradedPickLedger = nextSeasonLedger
        )

        val basePreRolloverSecurity = preTriggerState.jobSecurityLegacyState
        val pendingOrFreshReview = when {
            basePreRolloverSecurity.pendingAnnualReview != null && !basePreRolloverSecurity.pendingAnnualReview.isRatified ->
                basePreRolloverSecurity.pendingAnnualReview
            basePreRolloverSecurity.reviewHistory.none { it.seasonYear == state.currentYear } ->
                JobSecurityLegacyEngine.generateAnnualReview(
                    current = basePreRolloverSecurity,
                    input = state.toPerformanceInput(
                        seasonChampionNameOverride = state.seasonChampion?.teamFullName
                            ?: state.valuationHistory.firstOrNull()?.championName
                    )
                )
            else -> null
        }

        val postReviewRolloverState = if (pendingOrFreshReview != null) {
            val lowestPillar = listOf(
                StakeholderPillar.OWNERS to pendingOrFreshReview.ownersScore,
                StakeholderPillar.PLAYERS to pendingOrFreshReview.playersScore,
                StakeholderPillar.FANS to pendingOrFreshReview.fansScore,
                StakeholderPillar.MEDIA to pendingOrFreshReview.mediaScore
            ).minByOrNull { it.second }?.first ?: StakeholderPillar.OWNERS
            val autoChoice = when (lowestPillar) {
                StakeholderPillar.OWNERS -> ReviewResponseChoice.OWNER_GROWTH_CHARTER
                StakeholderPillar.PLAYERS -> ReviewResponseChoice.PLAYER_PARTNERSHIP_ACCORD
                StakeholderPillar.FANS -> ReviewResponseChoice.FAN_ACCESS_BLITZ
                StakeholderPillar.MEDIA -> ReviewResponseChoice.MEDIA_SPECTACLE_SHOWCASE
            }
            val outcome = JobSecurityLegacyEngine.ratifyAnnualReview(
                current = basePreRolloverSecurity,
                review = pendingOrFreshReview,
                response = autoChoice
            )
            preTriggerState.copy(
                cashReservesMillions = (preTriggerState.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L),
                leagueValuationMillions = (preTriggerState.leagueValuationMillions + outcome.valuationDeltaMillions).coerceAtLeast(100L),
                totalLeagueFanbaseMillions = ((preTriggerState.totalLeagueFanbaseMillions + outcome.fanbaseDeltaMillions) * 100.0)
                    .let { kotlin.math.round(it) / 100.0 }
                    .coerceAtLeast(1.0),
                ownerApprovalRating = (preTriggerState.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(0, 100),
                unionAgreement = preTriggerState.unionAgreement.copy(
                    unionSatisfaction = (preTriggerState.unionAgreement.unionSatisfaction + outcome.unionSatisfactionDelta).coerceIn(10, 100),
                    strikeRisk = (preTriggerState.unionAgreement.strikeRisk + outcome.strikeRiskDelta).coerceIn(0, 95)
                ),
                franchises = preTriggerState.franchises.map { team ->
                    team.copy(
                        fanMorale = (team.fanMorale + outcome.fanMoraleDelta).coerceIn(20, 99),
                        fanLoyalty = (team.fanLoyalty + outcome.fanLoyaltyDelta).coerceIn(15, 100),
                        ownership = team.ownership.copy(
                            ownerApproval = (team.ownership.ownerApproval + outcome.ownerApprovalDelta).coerceIn(0, 100)
                        )
                    )
                },
                jobSecurityLegacyState = outcome.updatedState,
                recentNews = (listOf(outcome.headline) + preTriggerState.recentNews).take(20)
            )
        } else preTriggerState

        val triggerEval = evaluateLaborUnionTriggers(postReviewRolloverState, revenueBreakdown = null, justRolledSeason = true)
        val rolloverSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = postReviewRolloverState.fanSentimentState,
            category = FanDecisionCategory.EXPANSION_TRADE,
            decisionTitle = "Season $nextYear Inauguration & Draft Class",
            decisionSummary = headline,
            casualDelta = 3 + broadcastSentimentMod,
            dieHardDelta = 2 + broadcastSentimentMod,
            franchiseName = postReviewRolloverState.leagueName,
            cityName = postReviewRolloverState.franchises.firstOrNull()?.cityName ?: "Metro",
            sportType = postReviewRolloverState.sportType,
            seasonYear = nextYear,
            weekNumber = 0,
            seedOffset = nextYear
        )
        val rolloverFactionApprovals = OwnerGovernanceEngine.computeFactionApprovals(
            franchises = postReviewRolloverState.franchises,
            fallbackApproval = postReviewRolloverState.ownerApprovalRating
        )
        val preTrendFinalState = postReviewRolloverState.copy(
            unionAgreement = triggerEval.updatedUnionAgreement,
            smallMarketApproval = rolloverFactionApprovals.smallMarketApproval,
            bigMarketApproval = rolloverFactionApprovals.bigMarketApproval,
            activeLaborTrigger = triggerEval.triggeredEvent ?: postReviewRolloverState.activeLaborTrigger,
            activeLaborNegotiationOverlay = triggerEval.negotiationOverlay ?: postReviewRolloverState.activeLaborNegotiationOverlay,
            laborTriggerHistory = _simulationState.value.laborTriggerHistory,
            fanSentimentState = rolloverSentiment,
            recentNews = (listOf(headline) + jerseyRetirementOutcome.headlines + coachCarousel.headlines + listOfNotNull(deferredPatchedHeadline) + careerRollover.headlines + triggerEval.headlines + broadcastOffseasonOutcome.headlines + sponsorExpiryNews + stadiumRolloverCheck.headlines + listOfNotNull(offseasonRivalCheck.headline) + minorRollover.headlines + offSeasonFacilityTick.headlines + postReviewRolloverState.recentNews).take(20)
        ).let { s ->
            val beforeUnlockedIds = s.jobSecurityLegacyState.milestones
                .filter { it.isUnlocked }
                .map { it.id }
                .toSet()
            val updatedSec = JobSecurityLegacyEngine.recalculateLiveSecurity(
                current = s.jobSecurityLegacyState,
                input = s.toPerformanceInput(),
                isSeasonRollover = true
            )
            val newlyUnlocked = updatedSec.milestones.filter { it.isUnlocked && it.id !in beforeUnlockedIds }
            newlyUnlocked.firstOrNull()?.let { milestone ->
                emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_legacy_rollover_${nextYear}_${milestone.id.name}",
                        type = DashboardAlertType.SEASON_MILESTONE,
                        severity = DashboardAlertSeverity.MILESTONE,
                        message = "League Legacy Unlocked: ${milestone.title} (+${milestone.rewardLegacyPoints} Pts)",
                        actionLabel = "Legacy",
                        targetRoute = DashboardSnackbarRoute.STANDINGS
                    )
                )
            }
            val rolloverMilestoneHeadlines = newlyUnlocked.map { m ->
                "LEAGUE LEGACY MILESTONE UNLOCKED: '${m.title}' (+${m.rewardLegacyPoints} Legacy Pts) — ${m.progressNote}"
            }
            s.copy(
                jobSecurityLegacyState = updatedSec,
                recentNews = (rolloverMilestoneHeadlines + s.recentNews).take(20)
            )
        }
        val rolledCrisisDirector = preTrendFinalState.crisisDirectorState.let { cd ->
            if (cd.activeArc?.isSolemnProtocolActive == true) cd
            else cd.copy(
                isSolemnMedicalProtocolActive = false,
                solemnProtocolHeadline = null
            )
        }
        val incrementedSeasonsCompleted = preTrendFinalState.endOfCareerState.seasonsCompleted + 1
        val seasonalFired = EndOfCareerEngine.evaluateSeasonalFiringConditions(
            leagueName = preTrendFinalState.leagueName,
            seasonYear = preTrendFinalState.currentYear,
            ownerApprovalRating = preTrendFinalState.ownerApprovalRating,
            cashReservesMillions = preTrendFinalState.cashReservesMillions,
            unionAgreement = preTrendFinalState.unionAgreement,
            receivershipState = preTrendFinalState.receivershipState,
            franchises = preTrendFinalState.franchises,
            leagueIntegrityScore = preTrendFinalState.leagueIntegrityScore
        )
        val rolledEndOfCareer = preTrendFinalState.endOfCareerState.copy(
            seasonsCompleted = incrementedSeasonsCompleted,
            isFired = preTrendFinalState.endOfCareerState.isFired || seasonalFired != null,
            firedOutcome = preTrendFinalState.endOfCareerState.firedOutcome ?: seasonalFired
        )
        val updatedTrends = appendDashboardTrendPoint(
            state = preTrendFinalState,
            periodLabel = "Y${nextYear % 100} W1",
            eventTag = "rollover_$nextYear"
        )
        val finalState = preTrendFinalState.copy(
            crisisDirectorState = rolledCrisisDirector,
            endOfCareerState = rolledEndOfCareer,
            dashboardTrends = updatedTrends
        )

        syncFromLeagueState(finalState)
        _seasonProgressionEvents.tryEmit(SeasonProgressionEvent.NewSeasonInaugurated(nextYear, finalState.unionAgreement.cbaYearsRemaining))
        return finalState
    }

    private fun mergePlayedSeasonMatches(
        existing: List<GameMatch>,
        newlyPlayed: List<GameMatch>
    ): List<GameMatch> {
        val playedNew = newlyPlayed.filter { it.isPlayed }
        if (playedNew.isEmpty()) return existing
        val map = LinkedHashMap<String, GameMatch>()
        existing.filter { it.isPlayed }.forEach { map[it.id] = it }
        playedNew.forEach { map[it.id] = it }
        return map.values.sortedWith(
            compareBy<GameMatch> { it.roundName.isNotBlank() }
                .thenBy { it.week }
                .thenBy { it.id }
        )
    }
}
