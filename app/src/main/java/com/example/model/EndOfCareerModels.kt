package com.example.model

import kotlin.math.roundToInt

/**
 * The 5 explicit commissioner firing conditions evaluated every season (and on critical state updates).
 */
enum class FiringConditionReason(
    val code: String,
    val badgeText: String,
    val headlineTitle: String,
    val thresholdSummary: String
) {
    OWNER_APPROVAL_COLLAPSE(
        code = "owner_approval",
        badgeText = "OWNER REVOLT",
        headlineTitle = "REMOVED BY OWNER NO-CONFIDENCE VOTE",
        thresholdSummary = "Owner Approval dropped below 20% (< 20)"
    ),
    LEAGUE_CASH_INSOLVENCY(
        code = "league_cash",
        badgeText = "TREASURY INSOLVENCY",
        headlineTitle = "FIRED FOR LEAGUE TREASURY INSOLVENCY",
        thresholdSummary = "League Cash Reserves fell below -\$25M (< -\$25M)"
    ),
    TWO_YEAR_LOCKOUT(
        code = "two_year_lockout",
        badgeText = "CATASTROPHIC LABOR WAR",
        headlineTitle = "CATASTROPHIC LABOR WAR — FIRED AFTER 2-YEAR LOCKOUT",
        thresholdSummary = "League suffered 2 consecutive seasons lost to lockout (>= 2 yrs)"
    ),
    CONFLICT_OF_INTEREST_BREACH(
        code = "conflict_of_interest",
        badgeText = "CONFLICT BREACH",
        headlineTitle = "FIRED FOR CONFLICT OF INTEREST",
        thresholdSummary = "League Receivership Conflict Meter reached 100/100 (>= 100)"
    ),
    INTEGRITY_COLLAPSE(
        code = "integrity_collapse",
        badgeText = "INTEGRITY COLLAPSE",
        headlineTitle = "REMOVED FOR LEAGUE INTEGRITY COLLAPSE",
        thresholdSummary = "League Integrity Score collapsed below 20/100 (< 20)"
    )
}

data class FiredOutcome(
    val reason: FiringConditionReason,
    val headline: String,
    val detailSummary: String,
    val seasonYear: Int,
    val triggerMetricLabel: String
)

data class SuccessorCandidate(
    val id: String,
    val name: String,
    val title: String,
    val archetypeTag: String,
    val visionSummary: String,
    val projectedValuationBoostPct: Int,
    val projectedIntegrityDelta: Int,
    val projectedUnionDelta: Int,
    val quote: String
)

data class LegacyScorePlaqueRecord(
    val id: String,
    val commissionerName: String,
    val leagueName: String,
    val sportType: SportType,
    val seasonsCompleted: Int,
    val startYear: Int,
    val endYear: Int,
    val legacyScore0To1000: Int,
    val legacyTierTitle: String,
    val gradeLetter: String,
    val successorName: String,
    val successorTitle: String,
    val championshipsAwarded: Int,
    val peakValuationMillions: Long,
    val crisesResolvedCount: Int,
    val longevityScore: Int,
    val valuationScore: Int,
    val integrityScore: Int,
    val stabilityScore: Int,
    val inscribedAtTimestamp: Long = System.currentTimeMillis()
)

data class EndOfCareerState(
    val seasonsCompleted: Int = 0,
    val startYear: Int = 2026,
    val isFired: Boolean = false,
    val firedOutcome: FiredOutcome? = null,
    val isRetired: Boolean = false,
    val showSuccessorSelectionModal: Boolean = false,
    val successorCandidates: List<SuccessorCandidate> = emptyList(),
    val selectedSuccessor: SuccessorCandidate? = null,
    val activeLegacyPlaque: LegacyScorePlaqueRecord? = null
) {
    val canAnnounceRetirement: Boolean
        get() = seasonsCompleted >= EndOfCareerEngine.RETIREMENT_MIN_SEASONS && !isFired && !isRetired

    val seasonsUntilRetirement: Int
        get() = (EndOfCareerEngine.RETIREMENT_MIN_SEASONS - seasonsCompleted).coerceAtLeast(0)
}

data class LegacyScoreBreakdown(
    val totalScore0To1000: Int,
    val longevityScore250: Int,
    val valuationScore250: Int,
    val integrityScore250: Int,
    val stabilityScore250: Int,
    val legacyTierTitle: String,
    val gradeLetter: String
)

object EndOfCareerEngine {

    const val RETIREMENT_MIN_SEASONS = 30
    const val OWNER_APPROVAL_MIN = 20
    const val LEAGUE_CASH_MIN_MILLIONS = -25L
    const val CONSECUTIVE_LOCKOUT_MAX_SEASONS = 2
    const val CONFLICT_METER_MAX = 100.0
    const val INTEGRITY_SCORE_MIN = 20

    /**
     * Checks the 5 commissioner firing conditions cleanly.
     * Respects an unresolved Board No-Confidence tribunal when [hasPendingTribunal] is true so
     * emergency dividend bribe flows remain interactive before final dismissal.
     */
    fun evaluateSeasonalFiringConditions(
        leagueName: String,
        seasonYear: Int,
        ownerApprovalRating: Int,
        cashReservesMillions: Long,
        unionAgreement: LaborUnionAgreement,
        receivershipState: LeagueReceivershipState,
        franchises: List<Franchise>,
        leagueIntegrityScore: Int,
        hasPendingTribunal: Boolean = receivershipState.activeTribunal != null
    ): FiredOutcome? {
        if (receivershipState.isFiredForConflictOfInterest) {
            return FiredOutcome(
                reason = FiringConditionReason.CONFLICT_OF_INTEREST_BREACH,
                headline = receivershipState.firedSummaryHeadline
                    ?: "Board removed you in Season $seasonYear after Receivership Conflict Meter reached 100/100.",
                detailSummary = "Governance tribunal confirmed intolerable conflict of interest across league-owned franchise operations in $leagueName.",
                seasonYear = seasonYear,
                triggerMetricLabel = "Conflict Meter 100/100"
            )
        }

        val maxConflict = maxOf(
            receivershipState.recordsByFranchiseId.values.maxOfOrNull { it.conflictMeter } ?: 0.0,
            franchises.filter { it.isLeagueOwned }.maxOfOrNull { it.conflictMeter } ?: 0.0
        )
        if (!hasPendingTribunal && maxConflict >= CONFLICT_METER_MAX) {
            return FiredOutcome(
                reason = FiringConditionReason.CONFLICT_OF_INTEREST_BREACH,
                headline = "Board of Governors dismissed you in Season $seasonYear: Conflict Meter hit ${maxConflict.roundToInt()}/100.",
                detailSummary = "Prolonged league receivership without a buyer triggered automatic fiduciary termination under $leagueName bylaws.",
                seasonYear = seasonYear,
                triggerMetricLabel = "Conflict Meter ${maxConflict.roundToInt()}/100"
            )
        }

        if (unionAgreement.consecutiveLockoutSeasons >= CONSECUTIVE_LOCKOUT_MAX_SEASONS) {
            return FiredOutcome(
                reason = FiringConditionReason.TWO_YEAR_LOCKOUT,
                headline = "Board of Governors voted to terminate your mandate after ${unionAgreement.consecutiveLockoutSeasons} consecutive lockout seasons.",
                detailSummary = "A 2-year work stoppage devastated broadcast contracts, stadium revenues, and supporter confidence across $leagueName.",
                seasonYear = seasonYear,
                triggerMetricLabel = "${unionAgreement.consecutiveLockoutSeasons}-Year Lockout"
            )
        }

        if (cashReservesMillions < LEAGUE_CASH_MIN_MILLIONS) {
            return FiredOutcome(
                reason = FiringConditionReason.LEAGUE_CASH_INSOLVENCY,
                headline = "$leagueName declared treasury insolvency (\$$cashReservesMillions M) — Board revoked your commissionership.",
                detailSummary = "League reserve deficits fell past the -\$25M insolvency floor, forcing creditors and governors to install emergency restructuring leadership.",
                seasonYear = seasonYear,
                triggerMetricLabel = "Cash \$$cashReservesMillions M (< -\$25M)"
            )
        }

        if (ownerApprovalRating < OWNER_APPROVAL_MIN) {
            return FiredOutcome(
                reason = FiringConditionReason.OWNER_APPROVAL_COLLAPSE,
                headline = "Owners convened an emergency vote in Season $seasonYear and ousted you with $ownerApprovalRating% approval.",
                detailSummary = "Governor support collapsed below the 20% constitutional threshold, ending your commissionership immediately.",
                seasonYear = seasonYear,
                triggerMetricLabel = "Owner Approval $ownerApprovalRating% (< 20%)"
            )
        }

        if (leagueIntegrityScore < INTEGRITY_SCORE_MIN) {
            return FiredOutcome(
                reason = FiringConditionReason.INTEGRITY_COLLAPSE,
                headline = "Institutional Integrity collapsed to $leagueIntegrityScore/100 — sponsors and Board forced your removal.",
                detailSummary = "Compounded scandals, unaddressed anomalies, and credibility loss dropped league integrity beneath the 20/100 floor.",
                seasonYear = seasonYear,
                triggerMetricLabel = "Integrity $leagueIntegrityScore/100 (< 20)"
            )
        }

        return null
    }

    fun buildSuccessorCandidates(
        sportType: SportType,
        leagueName: String,
        seasonsCompleted: Int,
        leagueIntegrityScore: Int,
        unionSatisfaction: Int
    ): List<SuccessorCandidate> {
        val sportLabel = sportType.displayName
        return listOf(
            SuccessorCandidate(
                id = "succ_growth_architect",
                name = "Elena Vance-Sterling",
                title = "EVP of Global Media & Franchise Expansion",
                archetypeTag = "GLOBAL EXPANSION",
                visionSummary = "Scale international $sportLabel broadcasts, streamline global streaming rights, and protect franchise valuations.",
                projectedValuationBoostPct = 14,
                projectedIntegrityDelta = 2,
                projectedUnionDelta = -2,
                quote = "\"After $seasonsCompleted historic seasons, $leagueName is ready to become the flagship global property in $sportLabel.\""
            ),
            SuccessorCandidate(
                id = "succ_players_steward",
                name = "Marcus Thornton",
                title = "Chief Labor Counsel & Former All-League Captain",
                archetypeTag = "LABOR PEACE",
                visionSummary = "Lock in a generational 8-year CBA, modernize player health trusts, and shield stars from rival-league defections.",
                projectedValuationBoostPct = 7,
                projectedIntegrityDelta = 5,
                projectedUnionDelta = 12,
                quote = "\"Union stability sits at $unionSatisfaction% today — I will make locker rooms our strongest institutional partner.\""
            ),
            SuccessorCandidate(
                id = "succ_integrity_guardian",
                name = "Dr. Julian Holloway",
                title = "Chair of Officiating & Integrity Analytics",
                archetypeTag = "INTEGRITY FIRST",
                visionSummary = "Fortify competition fairness, audit prop telemetry rigorously, and preserve small-market heritage rules.",
                projectedValuationBoostPct = 9,
                projectedIntegrityDelta = if (leagueIntegrityScore < 85) 14 else 6,
                projectedUnionDelta = 3,
                quote = "\"A commissioner's signature is trust in every box score. We will guard $leagueName's competitive soul.\""
            )
        )
    }

    fun computeCompositeLegacyScore0To1000(
        seasonsCompleted: Int,
        championshipsAwarded: Int,
        leagueValuationMillions: Long,
        initialValuationMillions: Long,
        cashReservesMillions: Long,
        leagueIntegrityScore: Int,
        ownerApprovalRating: Int,
        unionSatisfaction: Int,
        fanSentimentScore: Int,
        competitiveParityScore: Int,
        crisesResolvedCount: Int,
        jobSecurityLegacyState: JobSecurityLegacyState
    ): LegacyScoreBreakdown {
        // 1. Longevity & Era Milestones (0-250)
        val seasonPts = ((seasonsCompleted.toDouble() / 35.0) * 165.0).roundToInt().coerceIn(0, 175)
        val champPts = (championshipsAwarded * 2).coerceIn(0, 45)
        val execPts = ((jobSecurityLegacyState.legacyPoints.toDouble() / 1000.0) * 30.0).roundToInt().coerceIn(0, 30)
        val longevityScore = (seasonPts + champPts + execPts).coerceIn(0, 250)

        // 2. Enterprise & Cash Health (0-250)
        val baseVal = initialValuationMillions.coerceAtLeast(100L).toDouble()
        val valRatio = (leagueValuationMillions.toDouble() / baseVal).coerceIn(0.4, 4.5)
        val valPts = ((valRatio - 0.5) / 3.0 * 180.0).roundToInt().coerceIn(20, 190)
        val cashPts = when {
            cashReservesMillions >= 180L -> 60
            cashReservesMillions >= 95L -> 48
            cashReservesMillions >= 30L -> 34
            cashReservesMillions >= 0L -> 20
            else -> 0
        }
        val valuationScore = (valPts + cashPts).coerceIn(0, 250)

        // 3. Institutional Integrity & Crisis Leadership (0-250)
        val intPts = (leagueIntegrityScore * 1.9).roundToInt().coerceIn(0, 190)
        val crisisPts = (crisesResolvedCount * 8).coerceIn(0, 60)
        val integrityScore = (intPts + crisisPts).coerceIn(0, 250)

        // 4. Coalition & Competitive Balance (0-250)
        val coalitionAvg = (ownerApprovalRating + unionSatisfaction + fanSentimentScore + competitiveParityScore) / 4.0
        val stabilityScore = (coalitionAvg * 2.5).roundToInt().coerceIn(0, 250)

        val total = (longevityScore + valuationScore + integrityScore + stabilityScore).coerceIn(0, 1000)
        val tierTitle = LegacyTier.fromPoints(total).title
        val grade = when {
            total >= 900 -> "S+"
            total >= 820 -> "A+"
            total >= 740 -> "A"
            total >= 650 -> "B+"
            total >= 550 -> "B"
            total >= 420 -> "C"
            else -> "D"
        }

        return LegacyScoreBreakdown(
            totalScore0To1000 = total,
            longevityScore250 = longevityScore,
            valuationScore250 = valuationScore,
            integrityScore250 = integrityScore,
            stabilityScore250 = stabilityScore,
            legacyTierTitle = tierTitle,
            gradeLetter = grade
        )
    }

    fun finalizeRetirement(
        currentState: EndOfCareerState,
        candidate: SuccessorCandidate,
        commissionerName: String,
        leagueName: String,
        sportType: SportType,
        currentYear: Int,
        championshipsAwarded: Int,
        leagueValuationMillions: Long,
        initialValuationMillions: Long,
        cashReservesMillions: Long,
        leagueIntegrityScore: Int,
        ownerApprovalRating: Int,
        unionSatisfaction: Int,
        fanSentimentScore: Int,
        competitiveParityScore: Int,
        crisesResolvedCount: Int,
        jobSecurityLegacyState: JobSecurityLegacyState
    ): Pair<EndOfCareerState, LegacyScorePlaqueRecord> {
        val score = computeCompositeLegacyScore0To1000(
            seasonsCompleted = currentState.seasonsCompleted,
            championshipsAwarded = championshipsAwarded,
            leagueValuationMillions = leagueValuationMillions,
            initialValuationMillions = initialValuationMillions,
            cashReservesMillions = cashReservesMillions,
            leagueIntegrityScore = leagueIntegrityScore,
            ownerApprovalRating = ownerApprovalRating,
            unionSatisfaction = unionSatisfaction,
            fanSentimentScore = fanSentimentScore,
            competitiveParityScore = competitiveParityScore,
            crisesResolvedCount = crisesResolvedCount,
            jobSecurityLegacyState = jobSecurityLegacyState
        )
        val plaque = LegacyScorePlaqueRecord(
            id = "plaque_${leagueName.hashCode()}_${currentYear}_${System.currentTimeMillis() % 100000L}",
            commissionerName = commissionerName,
            leagueName = leagueName,
            sportType = sportType,
            seasonsCompleted = currentState.seasonsCompleted,
            startYear = currentState.startYear,
            endYear = currentYear,
            legacyScore0To1000 = score.totalScore0To1000,
            legacyTierTitle = score.legacyTierTitle,
            gradeLetter = score.gradeLetter,
            successorName = candidate.name,
            successorTitle = candidate.title,
            championshipsAwarded = championshipsAwarded,
            peakValuationMillions = leagueValuationMillions,
            crisesResolvedCount = crisesResolvedCount,
            longevityScore = score.longevityScore250,
            valuationScore = score.valuationScore250,
            integrityScore = score.integrityScore250,
            stabilityScore = score.stabilityScore250
        )
        val nextState = currentState.copy(
            isRetired = true,
            showSuccessorSelectionModal = false,
            selectedSuccessor = candidate,
            activeLegacyPlaque = plaque
        )
        return nextState to plaque
    }
}
