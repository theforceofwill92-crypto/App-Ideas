package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BoardroomQuarter(
    val number: Int,
    val code: String,
    val label: String,
    val subtitle: String
) {
    Q1(1, "Q1", "Q1 Opening Boardroom", "Early-season liquidity, attendance & payroll compliance"),
    Q2(2, "Q2", "Q2 Mid-Season Boardroom", "Trade deadline heat, ratings momentum & sponsor trust"),
    Q3(3, "Q3", "Q3 Stretch-Run Boardroom", "Playoff race integrity, CBA harmony & officiating check"),
    Q4(4, "Q4", "Q4 Year-End Renewal Summit", "Annual balance sheet & formal commissioner contract vote");

    fun nextQuarter(currentYear: Int): Pair<Int, BoardroomQuarter> = when (this) {
        Q1 -> currentYear to Q2
        Q2 -> currentYear to Q3
        Q3 -> currentYear to Q4
        Q4 -> (currentYear + 1) to Q1
    }
}

enum class BoardroomPitchStrategy(
    val title: String,
    val badge: String,
    val summary: String,
    val favoredArchetypes: Set<OwnerArchetype>
) {
    FISCAL_STEWARDSHIP(
        title = "Margin & Valuation Pitch",
        badge = "FISCAL +8",
        summary = "Emphasize balance-sheet discipline, luxury-tax parity & enterprise value (+Fiscal Hawks & Community Stewards).",
        favoredArchetypes = setOf(OwnerArchetype.FISCAL_HAWK, OwnerArchetype.COMMUNITY_STEWARD)
    ),
    RATINGS_EXPANSION(
        title = "Ratings & Global Growth Pitch",
        badge = "MEDIA +8",
        summary = "Highlight TV marquee viewership, superstar drama & expansion equity (+Broadcast Showmen & Globalists).",
        favoredArchetypes = setOf(OwnerArchetype.BROADCAST_SHOWMAN, OwnerArchetype.GLOBAL_EXPANSIONIST)
    ),
    COMPETITIVE_HARMONY(
        title = "Labor Peace & Integrity Pitch",
        badge = "TRUST +8",
        summary = "Champion CBA stability, officiating replay trust & roster analytics (+Players-First, Purists & Analytics).",
        favoredArchetypes = setOf(
            OwnerArchetype.PLAYERS_FIRST_PATRON,
            OwnerArchetype.TRADITIONALIST_PURIST,
            OwnerArchetype.ANALYTICS_VISIONARY
        )
    )
}

enum class BoardroomContractVerdict(
    val label: String,
    val badge: String,
    val colorHex: Long,
    val summary: String
) {
    RENEWED_MULTI_YEAR(
        label = "Multi-Year Contract Renewed (+2 Yrs)",
        badge = "SUPERMAJORITY",
        colorHex = 0xFF10B981,
        summary = "Board supermajority ratified a multi-year commissioner contract extension and lifted probation."
    ),
    RENEWED_ONE_YEAR(
        label = "Mandate Renewed (+1 Yr)",
        badge = "RENEWED",
        colorHex = 0xFF06B6D4,
        summary = "Franchise owners voted majority confidence to extend your tenure, contingent on quarterly ultimatum targets."
    ),
    PROBATION_WARNING(
        label = "Renewal Stalled — Formal Board Probation",
        badge = "PROBATION",
        colorHex = 0xFFF59E0B,
        summary = "Owners withheld long-term renewal and placed your desk on strict Board Probation. Clear the ultimatums or face removal."
    ),
    TERMINATED_NO_CONFIDENCE(
        label = "Contract Non-Renewal — Vote of No Confidence",
        badge = "TERMINATED",
        colorHex = 0xFFEF4444,
        summary = "Franchise owners rejected contract renewal amid sustained probation and confidence collapse."
    )
}

enum class BoardroomUltimatumMetric(
    val label: String,
    val unitSuffix: String,
    val higherIsBetter: Boolean
) {
    CASH_RESERVES("Treasury Cash Reserves", "M", true),
    LEAGUE_VALUATION("League Valuation", "M", true),
    OWNER_APPROVAL("Owner Approval Rating", "%", true),
    UNION_STRIKE_RISK("Players Strike Risk (Max)", "%", false),
    COMPETITIVE_PARITY("Competitive Parity Index", " pts", true),
    LEAGUE_INTEGRITY("League Integrity Score", "/100", true),
    FAN_SENTIMENT("Fan Sentiment Index", "%", true)
}

enum class BoardroomUltimatumStatus(
    val label: String,
    val colorHex: Long
) {
    ACTIVE("IN PROGRESS", 0xFFF59E0B),
    COMPLETED("ULTIMATUM MET", 0xFF10B981),
    FAILED("DEADLINE MISSED", 0xFFEF4444)
}

@Immutable
data class BoardroomUltimatumGoal(
    val id: String,
    val seasonYear: Int,
    val quarter: BoardroomQuarter,
    val issuingOwnerName: String,
    val issuingFranchiseName: String,
    val issuingArchetype: OwnerArchetype,
    val title: String,
    val description: String,
    val metric: BoardroomUltimatumMetric,
    val targetValue: Int,
    val baselineValue: Int,
    val dueSeasonYear: Int,
    val dueQuarter: BoardroomQuarter,
    val dueWeek: Int,
    val rewardOwnerApprovalDelta: Int = 4,
    val rewardSecurityDelta: Int = 4,
    val rewardLegacyPoints: Int = 20,
    val penaltyOwnerApprovalDelta: Int = -8,
    val penaltySecurityDelta: Int = -7,
    val status: BoardroomUltimatumStatus = BoardroomUltimatumStatus.ACTIVE,
    val resolvedValue: Int? = null,
    val isSoftened: Boolean = false
)

@Immutable
data class BoardroomOwnerBallot(
    val franchiseId: String,
    val teamFullName: String,
    val ownershipGroupName: String,
    val ownerName: String,
    val ownerRoleTitle: String,
    val archetype: OwnerArchetype,
    val marketTier: String,
    val ownerApprovalSnapshot: Int,
    val confidenceScore: Int,
    val vote: VoteChoice,
    val proposedTermYears: Int,
    val rationale: String
)

@Immutable
data class QuarterlyBoardroomSession(
    val id: String,
    val seasonYear: Int,
    val quarter: BoardroomQuarter,
    val weekConvened: Int,
    val isContractRenewalVoteRequired: Boolean,
    val selectedPitch: BoardroomPitchStrategy = BoardroomPitchStrategy.FISCAL_STEWARDSHIP,
    val ballots: List<BoardroomOwnerBallot> = emptyList(),
    val proposedUltimatums: List<BoardroomUltimatumGoal> = emptyList(),
    val verdict: BoardroomContractVerdict? = null,
    val yesVotes: Int = 0,
    val noVotes: Int = 0,
    val abstainVotes: Int = 0,
    val isResolved: Boolean = false,
    val executiveSummary: String = ""
) {
    val totalVotes: Int get() = ballots.size
    val supportPct: Int
        get() = if (totalVotes == 0) 0 else ((yesVotes.toDouble() / totalVotes.toDouble()) * 100.0).roundToInt()
}

@Immutable
data class QuarterlyBoardroomState(
    val pendingMeeting: QuarterlyBoardroomSession? = null,
    val activeUltimatums: List<BoardroomUltimatumGoal> = emptyList(),
    val completedUltimatums: List<BoardroomUltimatumGoal> = emptyList(),
    val meetingHistory: List<QuarterlyBoardroomSession> = emptyList(),
    val boardProbationActive: Boolean = false,
    val lastConvenedQuarterKey: String = "",
    val lastBoardroomHeadline: String = "Board of Governors quarterly meeting cycle initialized (Q1–Q4)."
)

data class BoardroomTickEvaluation(
    val updatedState: QuarterlyBoardroomState,
    val newlyCompletedUltimatums: List<BoardroomUltimatumGoal> = emptyList(),
    val newlyFailedUltimatums: List<BoardroomUltimatumGoal> = emptyList(),
    val convenedMeeting: QuarterlyBoardroomSession? = null,
    val ownerApprovalDelta: Int = 0,
    val securityDelta: Int = 0,
    val legacyDelta: Int = 0,
    val newsHeadlines: List<String> = emptyList()
)

data class BoardroomVoteOutcome(
    val updatedBoardroomState: QuarterlyBoardroomState,
    val resolvedSession: QuarterlyBoardroomSession,
    val verdict: BoardroomContractVerdict,
    val ownerApprovalDelta: Int,
    val newContractYearsDelta: Int,
    val setContractYearsAtLeast: Int,
    val extensionsEarnedDelta: Int,
    val warningsIssuedDelta: Int,
    val securityDelta: Int,
    val legacyDelta: Int,
    val triggersTermination: Boolean,
    val headline: String
)

object QuarterlyBoardroomEngine {

    fun quarterTriggerWeeks(regularSeasonWeeks: Int): Map<BoardroomQuarter, Int> {
        val reg = regularSeasonWeeks.coerceIn(10, 28)
        val q1 = (reg / 4).coerceAtLeast(3)
        val q2 = (reg / 2).coerceAtLeast(q1 + 3)
        val q3 = ((reg * 3) / 4).coerceAtLeast(q2 + 3).coerceAtMost(reg)
        return mapOf(
            BoardroomQuarter.Q1 to q1,
            BoardroomQuarter.Q2 to q2,
            BoardroomQuarter.Q3 to q3
        )
    }

    fun currentQuarterForState(
        currentWeek: Int,
        seasonPhase: SeasonPhase,
        regularSeasonWeeks: Int
    ): BoardroomQuarter {
        if (seasonPhase == SeasonPhase.OFF_SEASON || seasonPhase == SeasonPhase.PLAYOFFS) {
            return BoardroomQuarter.Q4
        }
        val triggers = quarterTriggerWeeks(regularSeasonWeeks)
        return when {
            currentWeek >= (triggers[BoardroomQuarter.Q3] ?: 12) -> BoardroomQuarter.Q3
            currentWeek >= (triggers[BoardroomQuarter.Q2] ?: 8) -> BoardroomQuarter.Q2
            else -> BoardroomQuarter.Q1
        }
    }

    fun computeLiveMetricValue(
        metric: BoardroomUltimatumMetric,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        ownerApprovalRating: Int,
        unionStrikeRisk: Int,
        competitiveParityScore: Int,
        leagueIntegrityScore: Int,
        fanSentimentAvg: Int
    ): Int = when (metric) {
        BoardroomUltimatumMetric.CASH_RESERVES -> cashReservesMillions.toInt()
        BoardroomUltimatumMetric.LEAGUE_VALUATION -> leagueValuationMillions.toInt()
        BoardroomUltimatumMetric.OWNER_APPROVAL -> ownerApprovalRating
        BoardroomUltimatumMetric.UNION_STRIKE_RISK -> unionStrikeRisk
        BoardroomUltimatumMetric.COMPETITIVE_PARITY -> competitiveParityScore
        BoardroomUltimatumMetric.LEAGUE_INTEGRITY -> leagueIntegrityScore
        BoardroomUltimatumMetric.FAN_SENTIMENT -> fanSentimentAvg
    }

    fun isUltimatumMet(goal: BoardroomUltimatumGoal, currentValue: Int): Boolean {
        return if (goal.metric.higherIsBetter) {
            currentValue >= goal.targetValue
        } else {
            currentValue <= goal.targetValue
        }
    }

    fun progressFraction(goal: BoardroomUltimatumGoal, currentValue: Int): Float {
        if (isUltimatumMet(goal, currentValue)) return 1f
        return if (goal.metric.higherIsBetter) {
            val start = goal.baselineValue.coerceAtMost(goal.targetValue - 1)
            val span = (goal.targetValue - start).coerceAtLeast(1)
            ((currentValue - start).toFloat() / span.toFloat()).coerceIn(0.05f, 0.98f)
        } else {
            val start = goal.baselineValue.coerceAtLeast(goal.targetValue + 1)
            val span = (start - goal.targetValue).coerceAtLeast(1)
            ((start - currentValue).toFloat() / span.toFloat()).coerceIn(0.05f, 0.98f)
        }
    }

    fun evaluateQuarterTick(
        current: QuarterlyBoardroomState,
        seasonYear: Int,
        week: Int,
        seasonPhase: SeasonPhase,
        regularSeasonWeeks: Int,
        franchises: List<Franchise>,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        ownerApprovalRating: Int,
        unionStrikeRisk: Int,
        competitiveParityScore: Int,
        leagueIntegrityScore: Int,
        fanSentimentAvg: Int,
        contractYearsRemaining: Int,
        jobSecurityScore: Int,
        forceConveneQuarter: BoardroomQuarter? = null
    ): BoardroomTickEvaluation {
        val completedNow = mutableListOf<BoardroomUltimatumGoal>()
        val failedNow = mutableListOf<BoardroomUltimatumGoal>()
        val stillActive = mutableListOf<BoardroomUltimatumGoal>()
        var approvalDelta = 0
        var secDelta = 0
        var legDelta = 0
        val headlines = mutableListOf<String>()

        current.activeUltimatums.forEach { goal ->
            val currentVal = computeLiveMetricValue(
                metric = goal.metric,
                cashReservesMillions = cashReservesMillions,
                leagueValuationMillions = leagueValuationMillions,
                ownerApprovalRating = ownerApprovalRating,
                unionStrikeRisk = unionStrikeRisk,
                competitiveParityScore = competitiveParityScore,
                leagueIntegrityScore = leagueIntegrityScore,
                fanSentimentAvg = fanSentimentAvg
            )
            val isPastDue = seasonYear > goal.dueSeasonYear ||
                (seasonYear == goal.dueSeasonYear && seasonPhase == SeasonPhase.OFF_SEASON && goal.dueQuarter != BoardroomQuarter.Q4) ||
                (seasonYear == goal.dueSeasonYear && week > goal.dueWeek && goal.dueQuarter != BoardroomQuarter.Q4)

            when {
                isUltimatumMet(goal, currentVal) -> {
                    val done = goal.copy(
                        status = BoardroomUltimatumStatus.COMPLETED,
                        resolvedValue = currentVal
                    )
                    completedNow.add(done)
                    approvalDelta += goal.rewardOwnerApprovalDelta
                    secDelta += goal.rewardSecurityDelta
                    legDelta += goal.rewardLegacyPoints
                    headlines.add(
                        "BOARDROOM ULTIMATUM CLEARED: '${goal.title}' met ($currentVal${goal.metric.unitSuffix})! +${goal.rewardOwnerApprovalDelta} Owner Approval, +${goal.rewardLegacyPoints} Legacy."
                    )
                }
                isPastDue -> {
                    val missed = goal.copy(
                        status = BoardroomUltimatumStatus.FAILED,
                        resolvedValue = currentVal
                    )
                    failedNow.add(missed)
                    approvalDelta += goal.penaltyOwnerApprovalDelta
                    secDelta += goal.penaltySecurityDelta
                    headlines.add(
                        "BOARDROOM ULTIMATUM FAILED: '${goal.title}' missed deadline (${currentVal}${goal.metric.unitSuffix} vs ${goal.targetValue}${goal.metric.unitSuffix})! ${goal.penaltyOwnerApprovalDelta} Owner Approval."
                    )
                }
                else -> stillActive.add(goal)
            }
        }

        val triggers = quarterTriggerWeeks(regularSeasonWeeks)
        val q1Week = triggers[BoardroomQuarter.Q1] ?: 3
        val q2Week = triggers[BoardroomQuarter.Q2] ?: 7
        val q3Week = triggers[BoardroomQuarter.Q3] ?: 10
        val dueQuarterToConvene: BoardroomQuarter? = forceConveneQuarter ?: when {
            seasonPhase == SeasonPhase.OFF_SEASON -> BoardroomQuarter.Q4
            seasonPhase == SeasonPhase.REGULAR_SEASON -> when {
                week >= q3Week -> BoardroomQuarter.Q3
                week >= q2Week -> BoardroomQuarter.Q2
                week >= q1Week -> BoardroomQuarter.Q1
                else -> null
            }
            else -> null
        }

        var updatedPending = current.pendingMeeting
        var updatedKey = current.lastConvenedQuarterKey
        var newlyConvened: QuarterlyBoardroomSession? = null

        if (dueQuarterToConvene != null) {
            val quarterKey = "${seasonYear}_${dueQuarterToConvene.code}"
            val lastParts = current.lastConvenedQuarterKey.split("_")
            val lastYear = lastParts.getOrNull(0)?.toIntOrNull() ?: 0
            val lastQNum = lastParts.getOrNull(1)?.removePrefix("Q")?.toIntOrNull() ?: 0
            val isNewerQuarter = seasonYear > lastYear ||
                (seasonYear == lastYear && dueQuarterToConvene.number > lastQNum)
            if (forceConveneQuarter != null || (isNewerQuarter && quarterKey != current.lastConvenedQuarterKey && updatedPending == null)) {
                val meeting = conveneMeeting(
                    quarter = dueQuarterToConvene,
                    seasonYear = seasonYear,
                    week = week,
                    regularSeasonWeeks = regularSeasonWeeks,
                    franchises = franchises,
                    cashReservesMillions = cashReservesMillions,
                    leagueValuationMillions = leagueValuationMillions,
                    ownerApprovalRating = (ownerApprovalRating + approvalDelta).coerceIn(5, 100),
                    unionStrikeRisk = unionStrikeRisk,
                    competitiveParityScore = competitiveParityScore,
                    leagueIntegrityScore = leagueIntegrityScore,
                    fanSentimentAvg = fanSentimentAvg,
                    contractYearsRemaining = contractYearsRemaining,
                    jobSecurityScore = (jobSecurityScore + secDelta).coerceIn(5, 100),
                    boardProbationActive = current.boardProbationActive || failedNow.isNotEmpty(),
                    existingActiveUltimatums = stillActive
                )
                updatedPending = meeting
                updatedKey = quarterKey
                newlyConvened = meeting
                headlines.add(
                    "BOARDROOM CONVENED (${dueQuarterToConvene.label}): Franchise owners request a ${if (meeting.isContractRenewalVoteRequired) "Commissioner Contract Renewal Vote" else "Confidence & Ultimatum Check"}."
                )
            }
        }

        val nextHeadline = headlines.firstOrNull() ?: current.lastBoardroomHeadline
        val nextState = current.copy(
            pendingMeeting = updatedPending,
            activeUltimatums = stillActive,
            completedUltimatums = (completedNow + failedNow + current.completedUltimatums).take(30),
            boardProbationActive = current.boardProbationActive || failedNow.isNotEmpty(),
            lastConvenedQuarterKey = updatedKey,
            lastBoardroomHeadline = nextHeadline
        )

        return BoardroomTickEvaluation(
            updatedState = nextState,
            newlyCompletedUltimatums = completedNow,
            newlyFailedUltimatums = failedNow,
            convenedMeeting = newlyConvened,
            ownerApprovalDelta = approvalDelta,
            securityDelta = secDelta,
            legacyDelta = legDelta,
            newsHeadlines = headlines
        )
    }

    fun conveneMeeting(
        quarter: BoardroomQuarter,
        seasonYear: Int,
        week: Int,
        regularSeasonWeeks: Int,
        franchises: List<Franchise>,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        ownerApprovalRating: Int,
        unionStrikeRisk: Int,
        competitiveParityScore: Int,
        leagueIntegrityScore: Int,
        fanSentimentAvg: Int,
        contractYearsRemaining: Int,
        jobSecurityScore: Int,
        boardProbationActive: Boolean,
        existingActiveUltimatums: List<BoardroomUltimatumGoal> = emptyList(),
        pitch: BoardroomPitchStrategy = BoardroomPitchStrategy.FISCAL_STEWARDSHIP
    ): QuarterlyBoardroomSession {
        val renewalRequired = quarter == BoardroomQuarter.Q4 ||
            contractYearsRemaining <= 1 ||
            boardProbationActive ||
            ownerApprovalRating < 55

        val ballots = buildOwnerBallots(
            franchises = franchises,
            pitch = pitch,
            cashReservesMillions = cashReservesMillions,
            leagueValuationMillions = leagueValuationMillions,
            ownerApprovalRating = ownerApprovalRating,
            unionStrikeRisk = unionStrikeRisk,
            competitiveParityScore = competitiveParityScore,
            leagueIntegrityScore = leagueIntegrityScore,
            fanSentimentAvg = fanSentimentAvg,
            jobSecurityScore = jobSecurityScore,
            boardProbationActive = boardProbationActive
        )

        val ultimatums = generateQuarterUltimatums(
            quarter = quarter,
            seasonYear = seasonYear,
            week = week,
            regularSeasonWeeks = regularSeasonWeeks,
            franchises = franchises,
            cashReservesMillions = cashReservesMillions,
            leagueValuationMillions = leagueValuationMillions,
            ownerApprovalRating = ownerApprovalRating,
            unionStrikeRisk = unionStrikeRisk,
            competitiveParityScore = competitiveParityScore,
            leagueIntegrityScore = leagueIntegrityScore,
            fanSentimentAvg = fanSentimentAvg,
            existingActiveMetrics = existingActiveUltimatums.map { it.metric }.toSet()
        )

        val yes = ballots.count { it.vote == VoteChoice.APPROVE }
        val no = ballots.count { it.vote == VoteChoice.OPPOSE }
        val abstain = ballots.count { it.vote == VoteChoice.ABSTAIN }

        return QuarterlyBoardroomSession(
            id = "boardroom_${seasonYear}_${quarter.code}_w${week}",
            seasonYear = seasonYear,
            quarter = quarter,
            weekConvened = week,
            isContractRenewalVoteRequired = renewalRequired,
            selectedPitch = pitch,
            ballots = ballots,
            proposedUltimatums = ultimatums,
            yesVotes = yes,
            noVotes = no,
            abstainVotes = abstain,
            isResolved = false,
            executiveSummary = "${quarter.label} • ${ballots.size} Governors seated • Projected ${yes}-${no} renewal support."
        )
    }

    fun selectPitch(
        session: QuarterlyBoardroomSession,
        pitch: BoardroomPitchStrategy,
        franchises: List<Franchise>,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        ownerApprovalRating: Int,
        unionStrikeRisk: Int,
        competitiveParityScore: Int,
        leagueIntegrityScore: Int,
        fanSentimentAvg: Int,
        jobSecurityScore: Int,
        boardProbationActive: Boolean
    ): QuarterlyBoardroomSession {
        if (session.isResolved) return session
        val ballots = buildOwnerBallots(
            franchises = franchises,
            pitch = pitch,
            cashReservesMillions = cashReservesMillions,
            leagueValuationMillions = leagueValuationMillions,
            ownerApprovalRating = ownerApprovalRating,
            unionStrikeRisk = unionStrikeRisk,
            competitiveParityScore = competitiveParityScore,
            leagueIntegrityScore = leagueIntegrityScore,
            fanSentimentAvg = fanSentimentAvg,
            jobSecurityScore = jobSecurityScore,
            boardProbationActive = boardProbationActive
        )
        val yes = ballots.count { it.vote == VoteChoice.APPROVE }
        val no = ballots.count { it.vote == VoteChoice.OPPOSE }
        val abstain = ballots.count { it.vote == VoteChoice.ABSTAIN }
        return session.copy(
            selectedPitch = pitch,
            ballots = ballots,
            yesVotes = yes,
            noVotes = no,
            abstainVotes = abstain,
            executiveSummary = "Pitch set: ${pitch.title} • Projected roll call ${yes} Yea / ${no} Nay / ${abstain} Abstain."
        )
    }

    fun softenUltimatum(
        session: QuarterlyBoardroomSession,
        ultimatumId: String
    ): QuarterlyBoardroomSession {
        if (session.isResolved) return session
        val updated = session.proposedUltimatums.map { u ->
            if (u.id == ultimatumId && !u.isSoftened) {
                val relaxedTarget = if (u.metric.higherIsBetter) {
                    val delta = ((u.targetValue - u.baselineValue).coerceAtLeast(2) * 0.35).roundToInt().coerceAtLeast(1)
                    (u.targetValue - delta).coerceAtLeast(u.baselineValue + 1)
                } else {
                    val delta = ((u.baselineValue - u.targetValue).coerceAtLeast(2) * 0.35).roundToInt().coerceAtLeast(1)
                    u.targetValue + delta
                }
                u.copy(
                    targetValue = relaxedTarget,
                    description = "${u.description} (Negotiated compromise target)",
                    isSoftened = true,
                    rewardLegacyPoints = (u.rewardLegacyPoints - 5).coerceAtLeast(10)
                )
            } else u
        }
        return session.copy(proposedUltimatums = updated)
    }

    fun executeContractRenewalVote(
        currentState: QuarterlyBoardroomState,
        session: QuarterlyBoardroomSession,
        contractYearsRemaining: Int,
        jobSecurityScore: Int
    ): BoardroomVoteOutcome {
        val total = session.ballots.size.coerceAtLeast(1)
        val yes = session.ballots.count { it.vote == VoteChoice.APPROVE }
        val no = session.ballots.count { it.vote == VoteChoice.OPPOSE }
        val abstain = session.ballots.count { it.vote == VoteChoice.ABSTAIN }
        val superMajority = yes * 3 >= total * 2
        val simpleMajority = yes * 2 > total

        val verdict = when {
            superMajority -> BoardroomContractVerdict.RENEWED_MULTI_YEAR
            simpleMajority -> BoardroomContractVerdict.RENEWED_ONE_YEAR
            (currentState.boardProbationActive && contractYearsRemaining <= 1 && jobSecurityScore < 42) ||
                yes == 0 -> BoardroomContractVerdict.TERMINATED_NO_CONFIDENCE
            else -> BoardroomContractVerdict.PROBATION_WARNING
        }

        val resolvedSession = session.copy(
            verdict = verdict,
            yesVotes = yes,
            noVotes = no,
            abstainVotes = abstain,
            isResolved = true,
            executiveSummary = "${verdict.label} ($yes Yea - $no Nay${if (abstain > 0) " - $abstain Abstain" else ""}) • ${session.proposedUltimatums.size} Ultimatum Goal(s) issued."
        )

        val mergedActiveUltimatums = (session.proposedUltimatums + currentState.activeUltimatums)
            .distinctBy { it.id }
            .take(4)

        val nextProbation = when (verdict) {
            BoardroomContractVerdict.RENEWED_MULTI_YEAR -> false
            BoardroomContractVerdict.RENEWED_ONE_YEAR -> false
            BoardroomContractVerdict.PROBATION_WARNING -> true
            BoardroomContractVerdict.TERMINATED_NO_CONFIDENCE -> true
        }

        val nextHeadline = "BOARDROOM VOTE (${session.quarter.code} Y${session.seasonYear}): ${verdict.label} ($yes-$no) • ${session.proposedUltimatums.size} Ultimatum Goal(s) active."

        val nextBoardState = currentState.copy(
            pendingMeeting = null,
            activeUltimatums = mergedActiveUltimatums,
            meetingHistory = (listOf(resolvedSession) + currentState.meetingHistory).take(24),
            boardProbationActive = nextProbation,
            lastConvenedQuarterKey = "${session.seasonYear}_${session.quarter.code}",
            lastBoardroomHeadline = nextHeadline
        )

        return when (verdict) {
            BoardroomContractVerdict.RENEWED_MULTI_YEAR -> BoardroomVoteOutcome(
                updatedBoardroomState = nextBoardState,
                resolvedSession = resolvedSession,
                verdict = verdict,
                ownerApprovalDelta = +5,
                newContractYearsDelta = 2,
                setContractYearsAtLeast = 3,
                extensionsEarnedDelta = 1,
                warningsIssuedDelta = 0,
                securityDelta = +6,
                legacyDelta = +25,
                triggersTermination = false,
                headline = nextHeadline
            )
            BoardroomContractVerdict.RENEWED_ONE_YEAR -> BoardroomVoteOutcome(
                updatedBoardroomState = nextBoardState,
                resolvedSession = resolvedSession,
                verdict = verdict,
                ownerApprovalDelta = +2,
                newContractYearsDelta = 1,
                setContractYearsAtLeast = 2,
                extensionsEarnedDelta = 0,
                warningsIssuedDelta = 0,
                securityDelta = +2,
                legacyDelta = +12,
                triggersTermination = false,
                headline = nextHeadline
            )
            BoardroomContractVerdict.PROBATION_WARNING -> BoardroomVoteOutcome(
                updatedBoardroomState = nextBoardState,
                resolvedSession = resolvedSession,
                verdict = verdict,
                ownerApprovalDelta = -6,
                newContractYearsDelta = 0,
                setContractYearsAtLeast = 1,
                extensionsEarnedDelta = 0,
                warningsIssuedDelta = 1,
                securityDelta = -6,
                legacyDelta = 0,
                triggersTermination = false,
                headline = nextHeadline
            )
            BoardroomContractVerdict.TERMINATED_NO_CONFIDENCE -> BoardroomVoteOutcome(
                updatedBoardroomState = nextBoardState,
                resolvedSession = resolvedSession,
                verdict = verdict,
                ownerApprovalDelta = -15,
                newContractYearsDelta = -contractYearsRemaining,
                setContractYearsAtLeast = 0,
                extensionsEarnedDelta = 0,
                warningsIssuedDelta = 1,
                securityDelta = -20,
                legacyDelta = 0,
                triggersTermination = true,
                headline = nextHeadline
            )
        }
    }

    private fun buildOwnerBallots(
        franchises: List<Franchise>,
        pitch: BoardroomPitchStrategy,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        ownerApprovalRating: Int,
        unionStrikeRisk: Int,
        competitiveParityScore: Int,
        leagueIntegrityScore: Int,
        fanSentimentAvg: Int,
        jobSecurityScore: Int,
        boardProbationActive: Boolean
    ): List<BoardroomOwnerBallot> {
        return franchises.map { franchise ->
            val owner = franchise.ownership.primaryOwner
            val arch = owner.archetype
            val clubApproval = franchise.ownership.ownerApproval

            var confidence = ((clubApproval * 0.48) + (ownerApprovalRating * 0.30) + (jobSecurityScore * 0.22)).roundToInt()

            // Archetype-specific league performance modifiers
            confidence += when (arch) {
                OwnerArchetype.FISCAL_HAWK -> when {
                    cashReservesMillions >= 95L -> +10
                    cashReservesMillions < 25L -> -18
                    else -> +2
                }
                OwnerArchetype.BROADCAST_SHOWMAN -> when {
                    leagueValuationMillions >= 480L && fanSentimentAvg >= 72 -> +10
                    fanSentimentAvg < 60 -> -14
                    else -> +3
                }
                OwnerArchetype.COMMUNITY_STEWARD -> when {
                    competitiveParityScore >= 76 && fanSentimentAvg >= 70 -> +10
                    competitiveParityScore < 64 -> -14
                    else -> +2
                }
                OwnerArchetype.ANALYTICS_VISIONARY -> when {
                    leagueValuationMillions >= 450L && leagueIntegrityScore >= 78 -> +9
                    leagueIntegrityScore < 62 -> -12
                    else -> +3
                }
                OwnerArchetype.PLAYERS_FIRST_PATRON -> when {
                    unionStrikeRisk <= 28 -> +10
                    unionStrikeRisk >= 55 -> -16
                    else -> +2
                }
                OwnerArchetype.GLOBAL_EXPANSIONIST -> when {
                    franchises.size >= 8 || leagueValuationMillions >= 500L -> +10
                    cashReservesMillions < 20L -> -12
                    else -> +3
                }
                OwnerArchetype.TRADITIONALIST_PURIST -> when {
                    leagueIntegrityScore >= 82 -> +10
                    leagueIntegrityScore < 65 -> -18
                    else -> +2
                }
            }

            if (arch in pitch.favoredArchetypes) {
                confidence += 8
            }
            if (boardProbationActive) {
                confidence -= 6
            }

            val clamped = confidence.coerceIn(8, 99)
            val vote = when {
                clamped >= 56 -> VoteChoice.APPROVE
                clamped in 48..55 -> VoteChoice.ABSTAIN
                else -> VoteChoice.OPPOSE
            }
            val termYears = when {
                clamped >= 78 -> 3
                clamped >= 62 -> 2
                clamped >= 52 -> 1
                else -> 0
            }

            val rationale = buildOwnerRationale(
                owner = owner,
                vote = vote,
                cashReservesMillions = cashReservesMillions,
                leagueValuationMillions = leagueValuationMillions,
                unionStrikeRisk = unionStrikeRisk,
                competitiveParityScore = competitiveParityScore,
                leagueIntegrityScore = leagueIntegrityScore,
                fanSentimentAvg = fanSentimentAvg,
                pitchFavored = arch in pitch.favoredArchetypes
            )

            BoardroomOwnerBallot(
                franchiseId = franchise.id,
                teamFullName = franchise.teamFullName,
                ownershipGroupName = franchise.ownership.name,
                ownerName = owner.fullName,
                ownerRoleTitle = owner.roleTitle,
                archetype = arch,
                marketTier = franchise.marketTierLabel,
                ownerApprovalSnapshot = clubApproval,
                confidenceScore = clamped,
                vote = vote,
                proposedTermYears = termYears,
                rationale = rationale
            )
        }
    }

    private fun buildOwnerRationale(
        owner: FranchiseOwner,
        vote: VoteChoice,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        unionStrikeRisk: Int,
        competitiveParityScore: Int,
        leagueIntegrityScore: Int,
        fanSentimentAvg: Int,
        pitchFavored: Boolean
    ): String {
        val pitchNote = if (pitchFavored) " Your boardroom pitch resonated." else ""
        return when (vote) {
            VoteChoice.APPROVE -> when (owner.archetype) {
                OwnerArchetype.FISCAL_HAWK -> "\$${cashReservesMillions}M reserves & \$${leagueValuationMillions}M league valuation protect ownership ROI.$pitchNote"
                OwnerArchetype.BROADCAST_SHOWMAN -> "Strong ratings upside and marquee buzz justify extending the mandate.$pitchNote"
                OwnerArchetype.COMMUNITY_STEWARD -> "Parity ($competitiveParityScore/100) and civic trust ($fanSentimentAvg% fans) earn my Yea vote.$pitchNote"
                OwnerArchetype.ANALYTICS_VISIONARY -> "Modern growth metrics & clean governance support renewal.$pitchNote"
                OwnerArchetype.PLAYERS_FIRST_PATRON -> "Manageable labor climate ($unionStrikeRisk% strike risk) keeps players on the floor.$pitchNote"
                OwnerArchetype.GLOBAL_EXPANSIONIST -> "Commercial footprint & expansion momentum earn full backing.$pitchNote"
                OwnerArchetype.TRADITIONALIST_PURIST -> "Integrity ($leagueIntegrityScore/100) and steady stewardship merit renewal.$pitchNote"
            }
            VoteChoice.ABSTAIN -> "Holding vote pending proof on quarterly ultimatum benchmarks (${ownerApprovalNote(owner)}).$pitchNote"
            VoteChoice.OPPOSE -> when (owner.archetype) {
                OwnerArchetype.FISCAL_HAWK -> "Cash buffer (\$${cashReservesMillions}M) and operating risk require tighter fiscal discipline."
                OwnerArchetype.BROADCAST_SHOWMAN -> "Broadcast excitement and fan heat ($fanSentimentAvg%) are below expectation."
                OwnerArchetype.COMMUNITY_STEWARD -> "Competitive parity ($competitiveParityScore/100) and small-market confidence are slipping."
                OwnerArchetype.ANALYTICS_VISIONARY -> "Modernization metrics and integrity ($leagueIntegrityScore/100) lag board targets."
                OwnerArchetype.PLAYERS_FIRST_PATRON -> "Elevated Players Union tension ($unionStrikeRisk% strike risk) threatens season continuity."
                OwnerArchetype.GLOBAL_EXPANSIONIST -> "Valuation trajectory (\$${leagueValuationMillions}M) must accelerate before new term lock-in."
                OwnerArchetype.TRADITIONALIST_PURIST -> "League integrity ($leagueIntegrityScore/100) and crisis handling warrant probation."
            }
        }
    }

    private fun ownerApprovalNote(owner: FranchiseOwner): String = owner.archetype.title

    private fun generateQuarterUltimatums(
        quarter: BoardroomQuarter,
        seasonYear: Int,
        week: Int,
        regularSeasonWeeks: Int,
        franchises: List<Franchise>,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        ownerApprovalRating: Int,
        unionStrikeRisk: Int,
        competitiveParityScore: Int,
        leagueIntegrityScore: Int,
        fanSentimentAvg: Int,
        existingActiveMetrics: Set<BoardroomUltimatumMetric>
    ): List<BoardroomUltimatumGoal> {
        val (dueYear, dueQuarter) = quarter.nextQuarter(seasonYear)
        val triggers = quarterTriggerWeeks(regularSeasonWeeks)
        val dueWeek = when (dueQuarter) {
            BoardroomQuarter.Q1 -> triggers[BoardroomQuarter.Q1] ?: 4
            BoardroomQuarter.Q2 -> triggers[BoardroomQuarter.Q2] ?: 8
            BoardroomQuarter.Q3 -> triggers[BoardroomQuarter.Q3] ?: 12
            BoardroomQuarter.Q4 -> regularSeasonWeeks + 4
        }

        // Order franchises starting with lowest approval so skeptical owners drive ultimatums
        val skepticalOwners = franchises.sortedBy { it.ownership.ownerApproval }
        val leadTeam = skepticalOwners.firstOrNull()
        val secondTeam = skepticalOwners.getOrNull(1) ?: leadTeam

        val metricPool = listOf(
            BoardroomUltimatumMetric.CASH_RESERVES to (cashReservesMillions < 75L),
            BoardroomUltimatumMetric.OWNER_APPROVAL to (ownerApprovalRating < 82),
            BoardroomUltimatumMetric.UNION_STRIKE_RISK to (unionStrikeRisk > 24),
            BoardroomUltimatumMetric.LEAGUE_INTEGRITY to (leagueIntegrityScore < 85),
            BoardroomUltimatumMetric.FAN_SENTIMENT to (fanSentimentAvg < 78),
            BoardroomUltimatumMetric.COMPETITIVE_PARITY to (competitiveParityScore < 80),
            BoardroomUltimatumMetric.LEAGUE_VALUATION to true
        ).filter { it.first !in existingActiveMetrics }
            .sortedByDescending { it.second }
            .map { it.first }
            .ifEmpty { listOf(BoardroomUltimatumMetric.CASH_RESERVES, BoardroomUltimatumMetric.OWNER_APPROVAL) }

        return metricPool.take(2).mapIndexed { index, metric ->
            val team = if (index == 0) leadTeam else secondTeam
            val owner = team?.ownership?.primaryOwner
            val ownerName = owner?.fullName ?: "Board Executive Committee"
            val teamName = team?.teamFullName ?: "Board of Governors"
            val archetype = owner?.archetype ?: OwnerArchetype.FISCAL_HAWK

            val (baseline, target, title, desc) = when (metric) {
                BoardroomUltimatumMetric.CASH_RESERVES -> {
                    val b = cashReservesMillions.toInt()
                    val t = maxOf(45, b + 15).coerceAtMost(280)
                    Quad(
                        b, t,
                        "Fortify League Treasury to \$${t}M",
                        "Deliver net positive weekly cash flow to hold reserves at or above \$${t}M by ${dueQuarter.code}."
                    )
                }
                BoardroomUltimatumMetric.LEAGUE_VALUATION -> {
                    val b = leagueValuationMillions.toInt()
                    val t = b + 20
                    Quad(
                        b, t,
                        "Grow League Valuation to \$${t}M",
                        "Drive franchise enterprise value to \$${t}M via TV, sponsors, or attendance gains."
                    )
                }
                BoardroomUltimatumMetric.OWNER_APPROVAL -> {
                    val b = ownerApprovalRating
                    val t = (b + 6).coerceIn(65, 92)
                    Quad(
                        b, t,
                        "Raise Board Approval to ${t}%",
                        "Win back skeptical governors and push league-wide Owner Approval to ${t}%+."
                    )
                }
                BoardroomUltimatumMetric.UNION_STRIKE_RISK -> {
                    val b = unionStrikeRisk
                    val t = (b - 8).coerceIn(12, 35)
                    Quad(
                        b, t,
                        "Contain Union Strike Risk <= ${t}%",
                        "Stabilize Players Association talks so strike probability drops to ${t}% or lower."
                    )
                }
                BoardroomUltimatumMetric.COMPETITIVE_PARITY -> {
                    val b = competitiveParityScore
                    val t = (b + 5).coerceIn(72, 92)
                    Quad(
                        b, t,
                        "Lift Competitive Parity to ${t}",
                        "Keep standings tight via fair trade oversight and revenue parity (${t}+ score)."
                    )
                }
                BoardroomUltimatumMetric.LEAGUE_INTEGRITY -> {
                    val b = leagueIntegrityScore
                    val t = (b + 5).coerceIn(75, 95)
                    Quad(
                        b, t,
                        "Protect Integrity Rating at ${t}/100",
                        "Enforce clean officiating, anti-gambling rulings & scandal poise (${t}+ score)."
                    )
                }
                BoardroomUltimatumMetric.FAN_SENTIMENT -> {
                    val b = fanSentimentAvg
                    val t = (b + 6).coerceIn(70, 92)
                    Quad(
                        b, t,
                        "Boost Fan Sentiment to ${t}%",
                        "Elevate casual & die-hard arena morale to ${t}%+ before ${dueQuarter.code}."
                    )
                }
            }

            BoardroomUltimatumGoal(
                id = "ult_${seasonYear}_${quarter.code}_${metric.name.lowercase()}_$index",
                seasonYear = seasonYear,
                quarter = quarter,
                issuingOwnerName = ownerName,
                issuingFranchiseName = teamName,
                issuingArchetype = archetype,
                title = title,
                description = desc,
                metric = metric,
                targetValue = target,
                baselineValue = baseline,
                dueSeasonYear = dueYear,
                dueQuarter = dueQuarter,
                dueWeek = dueWeek,
                rewardOwnerApprovalDelta = if (index == 0) 5 else 3,
                rewardSecurityDelta = if (index == 0) 5 else 3,
                rewardLegacyPoints = if (index == 0) 25 else 15,
                penaltyOwnerApprovalDelta = if (index == 0) -9 else -6,
                penaltySecurityDelta = if (index == 0) -8 else -5
            )
        }
    }

    private data class Quad(
        val baseline: Int,
        val target: Int,
        val title: String,
        val desc: String
    )
}
