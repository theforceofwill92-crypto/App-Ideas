package com.example.model

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

data class PeriodLineScore(
    val label: String,
    val awayScore: Int,
    val homeScore: Int,
    val isOvertime: Boolean = false
)

data class BoxScorePlayerStat(
    val playerId: String,
    val playerName: String,
    val position: String,
    val overallRating: Int,
    val isStarter: Boolean,
    val usageRatePct: Double,
    val minutesOrToi: Int,
    val points: Int,
    val rebounds: Int = 0,
    val assists: Int = 0,
    val steals: Int = 0,
    val blocks: Int = 0,
    val turnovers: Int = 0,
    val fgMade: Int = 0,
    val fgAttempted: Int = 0,
    val threeMade: Int = 0,
    val threeAttempted: Int = 0,
    val ftMade: Int = 0,
    val ftAttempted: Int = 0,
    val plusMinus: Int = 0,
    // Football
    val passingYards: Int = 0,
    val rushingYards: Int = 0,
    val receivingYards: Int = 0,
    val receptions: Int = 0,
    val touchdowns: Int = 0,
    val tackles: Int = 0,
    val sacks: Int = 0,
    val interceptions: Int = 0,
    val fieldGoalsMade: Int = 0,
    val extraPointsMade: Int = 0,
    // Soccer & Hockey
    val goals: Int = 0,
    val shots: Int = 0,
    val shotsOnTarget: Int = 0,
    val keyPasses: Int = 0,
    val saves: Int = 0,
    val hits: Int = 0,
    val penaltyMinutes: Int = 0,
    // Baseball
    val atBats: Int = 0,
    val hitsBaseball: Int = 0,
    val homeRuns: Int = 0,
    val rbi: Int = 0,
    val walks: Int = 0,
    val strikeoutsBatting: Int = 0,
    val inningsPitchedTenths: Int = 0,
    val strikeoutsPitching: Int = 0,
    val statSummary: String = ""
) {
    fun primaryTeamScoreContribution(sportType: SportType): Int = when (sportType) {
        SportType.BASKETBALL, SportType.FOOTBALL, SportType.BASEBALL -> points
        SportType.SOCCER, SportType.HOCKEY -> goals
    }
}

data class GameBoxScore(
    val matchId: String,
    val sportType: SportType,
    val seasonYear: Int,
    val week: Int,
    val isPlayoffs: Boolean = false,
    val roundName: String = "",
    val awayTeamId: String,
    val awayTeamName: String,
    val awayScore: Int,
    val homeTeamId: String,
    val homeTeamName: String,
    val homeScore: Int,
    val periods: List<PeriodLineScore>,
    val attendance: Int,
    val venueLabel: String,
    val gameMvpPlayerId: String,
    val gameMvpPlayerName: String,
    val gameMvpTeamId: String,
    val gameMvpTeamName: String,
    val gameMvpStatSummary: String,
    val offensiveModifierNote: String = "",
    val homeFatigueApplied: Int = 0,
    val awayFatigueApplied: Int = 0,
    val awayPlayers: List<BoxScorePlayerStat>,
    val homePlayers: List<BoxScorePlayerStat>
) {
    fun toPlayerGameStatLines(
        home: Franchise,
        away: Franchise
    ): List<PlayerGameStatLine> {
        val homeWon = homeScore > awayScore
        val labels = RecordBookEngine.getStatLabels(sportType)

        fun mapTeam(
            players: List<BoxScorePlayerStat>,
            team: Franchise,
            opponent: Franchise,
            won: Boolean
        ): List<PlayerGameStatLine> = players.map { p ->
            val pts = p.primaryTeamScoreContribution(sportType)
            val reb = when (sportType) {
                SportType.BASKETBALL -> p.rebounds
                SportType.FOOTBALL -> p.passingYards + p.rushingYards + p.receivingYards
                SportType.SOCCER -> p.shotsOnTarget
                SportType.BASEBALL -> p.hitsBaseball
                SportType.HOCKEY -> p.shotsOnTarget
            }
            val ast = when (sportType) {
                SportType.FOOTBALL -> p.touchdowns
                SportType.BASEBALL -> p.rbi
                else -> p.assists
            }
            val def = when (sportType) {
                SportType.BASKETBALL -> p.steals + p.blocks
                SportType.FOOTBALL -> p.tackles + p.sacks + p.interceptions
                SportType.SOCCER -> p.tackles + p.saves
                SportType.BASEBALL -> p.strikeoutsPitching
                SportType.HOCKEY -> p.hits + p.blocks
            }
            val eff = when (sportType) {
                SportType.BASKETBALL -> pts + (reb * 1.2).roundToInt() + (ast * 1.5).roundToInt() + (def * 2) + if (won) 5 else 0
                SportType.FOOTBALL -> (pts * 2) + (reb / 14) + (ast * 5) + (def * 3) + if (won) 6 else 0
                SportType.SOCCER -> (pts * 12) + (ast * 7) + (reb * 2) + (p.saves * 2) + (def) + if (won) 6 else 0
                SportType.BASEBALL -> (pts * 4) + (reb * 3) + (p.homeRuns * 6) + (ast * 3) + (def * 2) + if (won) 5 else 0
                SportType.HOCKEY -> (pts * 10) + (ast * 7) + (reb * 2) + (p.saves / 3) + (def) + if (won) 6 else 0
            }
            val lineSummary = p.statSummary.ifBlank {
                when (sportType) {
                    SportType.BASKETBALL -> "$pts ${labels.primaryShort} • $reb ${labels.secondaryShort} • $ast ${labels.tertiaryShort} • $def ${labels.defenseShort}"
                    SportType.FOOTBALL -> "$pts ${labels.primaryShort} • $reb ${labels.secondaryShort} • $ast ${labels.tertiaryShort}"
                    else -> "$pts ${labels.primaryShort} • $ast ${labels.tertiaryShort} • $reb ${labels.secondaryShort}"
                }
            }
            PlayerGameStatLine(
                playerId = p.playerId,
                playerName = p.playerName,
                franchiseId = team.id,
                franchiseName = team.teamFullName,
                position = p.position,
                week = week,
                seasonYear = seasonYear,
                isPlayoffs = isPlayoffs,
                roundName = roundName,
                opponentId = opponent.id,
                opponentName = opponent.teamFullName,
                teamWon = won,
                points = pts,
                rebounds = reb,
                assists = ast,
                stealsBlocks = def,
                minutes = p.minutesOrToi,
                efficiencyScore = eff,
                statSummary = lineSummary
            )
        }

        return mapTeam(homePlayers, home, away, homeWon) + mapTeam(awayPlayers, away, home, !homeWon)
    }
}

object BoxScoreEngine {

    private val reserveFirstNames = listOf("Devon", "Kieran", "Nolan", "Trey", "Camden", "Lucas", "Bryce", "Micah")
    private val reserveLastNames = listOf("Foster", "Grant", "Ellis", "Bennett", "Keller", "Price", "Lawson", "Dalton")

    fun computeOffensiveModifierNote(
        sportType: SportType,
        ruleBook: LeagueRuleBook,
        committeeModifiers: RuleCommitteeModifierSummary,
        homeFatigue: Int,
        awayFatigue: Int,
        home: Franchise? = null,
        away: Franchise? = null,
        snowGameApplied: Boolean = false,
        conferenceRuleProfile: ConferenceRuleProfile? = null,
        internationalSuperBowlFatigue: Int = 0
    ): String {
        val parts = mutableListOf<String>()
        if (snowGameApplied) parts.add("Snow Game (-14% Scoring, +25% Defense/Grit)")
        if (internationalSuperBowlFatigue > 0) parts.add("Intl Host Travel (+$internationalSuperBowlFatigue Fatigue)")
        if (conferenceRuleProfile != null) {
            parts.add("${conferenceRuleProfile.conference.shortCode} Home Rules: ${conferenceRuleProfile.ruleTitle}")
        }
        if (ruleBook.isRuleEnacted("rule_shot_clock")) parts.add("Tempo Pace +")
        if (ruleBook.isRuleEnacted("rule_freedom_of_movement")) parts.add("Freedom of Movement +")
        if (committeeModifiers.sportType == sportType && kotlin.math.abs(committeeModifiers.scoringDeltaPerTeam) >= 0.5) {
            val sign = if (committeeModifiers.scoringDeltaPerTeam > 0) "+" else ""
            parts.add("Rule Committee (${sign}${committeeModifiers.scoringDeltaPerTeam.roundToInt()})")
        }
        if (home?.headCoach?.effectiveScheme == CoachingScheme.PACE_AND_SPACE ||
            away?.headCoach?.effectiveScheme == CoachingScheme.PACE_AND_SPACE
        ) {
            parts.add("Pace & Space (+8% Scoring)")
        }
        if (home?.headCoach?.effectiveScheme == CoachingScheme.GRIND_IT_OUT ||
            away?.headCoach?.effectiveScheme == CoachingScheme.GRIND_IT_OUT
        ) {
            parts.add("Grind-It-Out (-8% Opp Scoring)")
        }
        if (homeFatigue > TravelFatigueMarketEngine.HIGH_FATIGUE_THRESHOLD) parts.add("Home Fatigue Penalty")
        if (awayFatigue > TravelFatigueMarketEngine.HIGH_FATIGUE_THRESHOLD) parts.add("Away Fatigue Penalty")
        return parts.joinToString(" • ")
    }

    fun generatePeriodLineScores(
        awayScore: Int,
        homeScore: Int,
        sportType: SportType,
        awayFatigue: Int,
        homeFatigue: Int,
        offensiveDelta: Double = 0.0,
        overtimeTriggered: Boolean = false,
        random: Random = Random.Default
    ): List<PeriodLineScore> {
        val regCount = when (sportType) {
            SportType.BASKETBALL, SportType.FOOTBALL -> 4
            SportType.SOCCER -> 2
            SportType.BASEBALL -> 9
            SportType.HOCKEY -> 3
        }
        val labels = when (sportType) {
            SportType.BASKETBALL, SportType.FOOTBALL -> listOf("Q1", "Q2", "Q3", "Q4")
            SportType.SOCCER -> listOf("1H", "2H")
            SportType.BASEBALL -> listOf("1", "2", "3", "4", "5", "6", "7", "8", "9")
            SportType.HOCKEY -> listOf("P1", "P2", "P3")
        }

        val closeMargin = abs(homeScore - awayScore)
        val allowOt = overtimeTriggered || when (sportType) {
            SportType.BASKETBALL -> closeMargin in 1..4 && minOf(homeScore, awayScore) >= 75 && random.nextInt(100) < 20
            SportType.FOOTBALL -> closeMargin in listOf(3, 6) && minOf(homeScore, awayScore) >= 14 && random.nextInt(100) < 16
            SportType.HOCKEY -> closeMargin == 1 && minOf(homeScore, awayScore) >= 1 && random.nextInt(100) < 22
            SportType.BASEBALL -> closeMargin in 1..2 && minOf(homeScore, awayScore) >= 2 && random.nextInt(100) < 18
            SportType.SOCCER -> false
        }

        if (allowOt && homeScore != awayScore) {
            val winnerIsHome = homeScore > awayScore
            val loserScore = minOf(homeScore, awayScore)
            val otDiff = when (sportType) {
                SportType.BASKETBALL -> closeMargin.coerceAtLeast(1)
                SportType.FOOTBALL -> closeMargin.coerceAtMost(6).coerceAtLeast(1)
                SportType.HOCKEY, SportType.SOCCER, SportType.BASEBALL -> 1
            }
            val loserOt = when (sportType) {
                SportType.BASKETBALL -> if (loserScore >= 10) random.nextInt(4, 10) else 0
                SportType.FOOTBALL -> if (loserScore >= 6 && closeMargin <= 3 && random.nextBoolean()) 3 else 0
                else -> 0
            }
            val regTarget = (loserScore - loserOt).coerceAtLeast(0)
            val regAwayArr = distributeScoreAcrossPeriods(
                total = if (winnerIsHome) regTarget else (awayScore - (loserOt + otDiff)).coerceAtLeast(0),
                periodCount = regCount,
                sportType = sportType,
                fatigue = awayFatigue,
                offensiveDelta = offensiveDelta,
                random = random
            )
            val regHomeArr = distributeScoreAcrossPeriods(
                total = if (winnerIsHome) (homeScore - (loserOt + otDiff)).coerceAtLeast(0) else regTarget,
                periodCount = regCount,
                sportType = sportType,
                fatigue = homeFatigue,
                offensiveDelta = offensiveDelta,
                random = random
            )
            // Ensure regulation sums + OT match final scores strictly
            val otAway = awayScore - regAwayArr.sum()
            val otHome = homeScore - regHomeArr.sum()
            if (otAway >= 0 && otHome >= 0) {
                val periods = (0 until regCount).map { idx ->
                    PeriodLineScore(labels[idx], regAwayArr[idx], regHomeArr[idx], isOvertime = false)
                }.toMutableList()
                val otLabel = when (sportType) {
                    SportType.SOCCER -> "ET"
                    SportType.BASEBALL -> "EI"
                    else -> "OT"
                }
                periods.add(PeriodLineScore(otLabel, otAway, otHome, isOvertime = true))
                return periods
            }
        }

        val awayPeriods = distributeScoreAcrossPeriods(
            total = awayScore,
            periodCount = regCount,
            sportType = sportType,
            fatigue = awayFatigue,
            offensiveDelta = offensiveDelta,
            random = random
        )
        val homePeriods = distributeScoreAcrossPeriods(
            total = homeScore,
            periodCount = regCount,
            sportType = sportType,
            fatigue = homeFatigue,
            offensiveDelta = offensiveDelta,
            random = random
        )
        return (0 until regCount).map { idx ->
            PeriodLineScore(labels[idx], awayPeriods[idx], homePeriods[idx], isOvertime = false)
        }
    }

    private fun distributeScoreAcrossPeriods(
        total: Int,
        periodCount: Int,
        sportType: SportType,
        fatigue: Int,
        offensiveDelta: Double,
        random: Random
    ): IntArray {
        val result = IntArray(periodCount)
        if (total <= 0) return result

        val highFatigue = fatigue > TravelFatigueMarketEngine.HIGH_FATIGUE_THRESHOLD
        val periodWeights = DoubleArray(periodCount) { idx ->
            val lateFactor = when {
                highFatigue && idx == periodCount - 1 -> 0.80
                highFatigue && idx == 0 -> 1.12
                idx == periodCount - 1 && offensiveDelta > 0 -> 1.10
                else -> 1.0
            }
            (lateFactor * random.nextDouble(0.75, 1.28)).coerceAtLeast(0.25)
        }

        if (sportType == SportType.FOOTBALL) {
            var remaining = total
            val chunks = mutableListOf<Int>()
            while (remaining > 0) {
                val nextChunk = when {
                    remaining >= 7 && random.nextInt(100) < 58 -> 7
                    remaining >= 6 && random.nextInt(100) < 30 -> 6
                    remaining >= 3 && random.nextInt(100) < 75 -> 3
                    remaining >= 2 && random.nextInt(100) < 35 -> 2
                    remaining >= 3 -> 3
                    else -> remaining
                }
                chunks.add(nextChunk)
                remaining -= nextChunk
            }
            chunks.forEach { pts ->
                val chosen = pickWeightedIndex(periodWeights, random)
                result[chosen] += pts
            }
            return result
        }

        if (sportType == SportType.SOCCER || sportType == SportType.HOCKEY || sportType == SportType.BASEBALL) {
            repeat(total) {
                val chosen = pickWeightedIndex(periodWeights, random)
                result[chosen] += 1
            }
            return result
        }

        // Basketball: continuous weighted split with exact remainder assignment
        val weightSum = periodWeights.sum().coerceAtLeast(1.0)
        var assigned = 0
        for (i in 0 until periodCount - 1) {
            val share = ((periodWeights[i] / weightSum) * total).roundToInt().coerceIn(0, total - assigned)
            result[i] = share
            assigned += share
        }
        result[periodCount - 1] = (total - assigned).coerceAtLeast(0)
        return result
    }

    private fun pickWeightedIndex(weights: DoubleArray, random: Random): Int {
        val total = weights.sum().coerceAtLeast(0.001)
        var r = random.nextDouble(0.0, total)
        for (i in weights.indices) {
            r -= weights[i]
            if (r <= 0.0) return i
        }
        return weights.lastIndex
    }

    fun generateGameBoxScore(
        match: GameMatch,
        home: Franchise,
        away: Franchise,
        sportType: SportType,
        ruleBook: LeagueRuleBook = LeagueRuleBook(),
        committeeModifiers: RuleCommitteeModifierSummary = RuleCommitteeModifierSummary.NONE,
        seasonYear: Int = 2026,
        isPlayoffs: Boolean = false,
        overtimeTriggered: Boolean = false,
        snowGameApplied: Boolean = match.weatherCondition?.contains("Snow", ignoreCase = true) == true,
        conferenceRuleProfile: ConferenceRuleProfile? = null,
        internationalSuperBowlFatigue: Int = 0,
        random: Random = Random.Default
    ): GameBoxScore {
        val commDelta = if (committeeModifiers.sportType == sportType) committeeModifiers.scoringDeltaPerTeam else 0.0
        val confDelta = conferenceRuleProfile?.scoringDeltaPerTeam ?: 0.0
        val offenseBoost = commDelta +
            confDelta +
            (if (snowGameApplied) -4.0 else 0.0) +
            (if (ruleBook.isRuleEnacted("rule_shot_clock")) 2.5 else 0.0) +
            (if (ruleBook.isRuleEnacted("rule_freedom_of_movement")) 1.5 else 0.0)

        val periods = generatePeriodLineScores(
            awayScore = match.awayScore,
            homeScore = match.homeScore,
            sportType = sportType,
            awayFatigue = away.fatigue,
            homeFatigue = home.fatigue,
            offensiveDelta = offenseBoost,
            overtimeTriggered = overtimeTriggered,
            random = random
        )

        val baseDefMult = if (committeeModifiers.sportType == sportType) committeeModifiers.defenseStatMultiplier else 1.0
        val baseRebMult = if (committeeModifiers.sportType == sportType) committeeModifiers.reboundStatMultiplier else 1.0
        val confDefMult = conferenceRuleProfile?.defenseStatMultiplier ?: 1.0
        val confRebMult = conferenceRuleProfile?.reboundStatMultiplier ?: 1.0
        val defMult = baseDefMult * confDefMult * (if (snowGameApplied) 1.25 else 1.0)
        val rebMult = baseRebMult * confRebMult * (if (snowGameApplied) 1.20 else 1.0)

        val awayPlayers = generateTeamBoxScoreStats(
            franchise = away,
            teamScore = match.awayScore,
            opponentScore = match.homeScore,
            sportType = sportType,
            isPlayoffs = isPlayoffs,
            defenseStatMultiplier = defMult,
            reboundStatMultiplier = rebMult,
            random = random
        )
        val homePlayers = generateTeamBoxScoreStats(
            franchise = home,
            teamScore = match.homeScore,
            opponentScore = match.awayScore,
            sportType = sportType,
            isPlayoffs = isPlayoffs,
            defenseStatMultiplier = defMult,
            reboundStatMultiplier = rebMult,
            random = random
        )

        val attendance = computeRealisticAttendance(
            home = home,
            away = away,
            match = match,
            isPlayoffs = isPlayoffs,
            random = random
        )
        val venueLabel = match.internationalVenueLabel
            ?: home.stadium.sponsorName?.let { "$it Center (${home.cityName})" }
            ?: "${home.cityName} Arena"

        val homeWon = match.homeScore >= match.awayScore
        val winningCandidates = (if (homeWon) homePlayers else awayPlayers)
        val losingCandidates = (if (homeWon) awayPlayers else homePlayers)
        val mvpCandidateHome = homePlayers.maxByOrNull { computeMvpImpact(it, sportType, homeWon) }
        val mvpCandidateAway = awayPlayers.maxByOrNull { computeMvpImpact(it, sportType, !homeWon) }
        val bestWin = winningCandidates.maxByOrNull { computeMvpImpact(it, sportType, true) }
        val bestLoss = losingCandidates.maxByOrNull { computeMvpImpact(it, sportType, false) }
        val mvpIsHome = when {
            homeWon && bestWin != null -> true
            !homeWon && bestWin != null -> false
            mvpCandidateHome != null && mvpCandidateAway != null ->
                computeMvpImpact(mvpCandidateHome, sportType, homeWon) >= computeMvpImpact(mvpCandidateAway, sportType, !homeWon)
            else -> homeWon
        }
        val mvpPlayer = (if (mvpIsHome) mvpCandidateHome else mvpCandidateAway)
            ?: bestWin ?: bestLoss ?: homePlayers.firstOrNull()
        val mvpTeam = if (mvpIsHome) home else away

        return GameBoxScore(
            matchId = match.id,
            sportType = sportType,
            seasonYear = seasonYear,
            week = match.week,
            isPlayoffs = isPlayoffs,
            roundName = match.roundName,
            awayTeamId = away.id,
            awayTeamName = away.teamFullName,
            awayScore = match.awayScore,
            homeTeamId = home.id,
            homeTeamName = home.teamFullName,
            homeScore = match.homeScore,
            periods = periods,
            attendance = attendance,
            venueLabel = venueLabel,
            gameMvpPlayerId = mvpPlayer?.playerId ?: "${mvpTeam.id}_mvp",
            gameMvpPlayerName = mvpPlayer?.playerName ?: mvpTeam.nickname,
            gameMvpTeamId = mvpTeam.id,
            gameMvpTeamName = mvpTeam.teamFullName,
            gameMvpStatSummary = mvpPlayer?.statSummary ?: "${mvpTeam.nickname} Game Leader",
            offensiveModifierNote = computeOffensiveModifierNote(
                sportType = sportType,
                ruleBook = ruleBook,
                committeeModifiers = committeeModifiers,
                homeFatigue = home.fatigue,
                awayFatigue = away.fatigue,
                home = home,
                away = away,
                snowGameApplied = snowGameApplied,
                conferenceRuleProfile = conferenceRuleProfile,
                internationalSuperBowlFatigue = internationalSuperBowlFatigue
            ),
            homeFatigueApplied = home.fatigue,
            awayFatigueApplied = away.fatigue,
            awayPlayers = awayPlayers,
            homePlayers = homePlayers
        )
    }

    private fun computeMvpImpact(p: BoxScorePlayerStat, sportType: SportType, teamWon: Boolean): Double {
        val winBonus = if (teamWon) 1.18 else 0.90
        val raw = when (sportType) {
            SportType.BASKETBALL -> p.points + p.rebounds * 1.1 + p.assists * 1.4 + (p.steals + p.blocks) * 2.0 - p.turnovers * 0.8
            SportType.FOOTBALL -> p.points * 2.2 + p.passingYards * 0.08 + (p.rushingYards + p.receivingYards) * 0.14 + (p.tackles + p.sacks * 3 + p.interceptions * 4)
            SportType.SOCCER -> p.goals * 16.0 + p.assists * 9.0 + p.shotsOnTarget * 2.0 + p.keyPasses * 1.5 + p.saves * 2.2 + p.tackles
            SportType.BASEBALL -> p.points * 4.5 + p.hitsBaseball * 3.0 + p.homeRuns * 7.5 + p.rbi * 3.2 + p.strikeoutsPitching * 2.1 + p.inningsPitchedTenths * 0.25
            SportType.HOCKEY -> p.goals * 14.0 + p.assists * 9.0 + p.shotsOnTarget * 1.5 + p.saves * 0.8 + p.hits + p.blocks
        }
        return raw * winBonus
    }

    private fun computeRealisticAttendance(
        home: Franchise,
        away: Franchise,
        match: GameMatch,
        isPlayoffs: Boolean,
        random: Random
    ): Int {
        val capacity = home.stadiumCapacity.coerceAtLeast(12_000)
        val hypeFactor = ((match.hypeScore - 50) / 250.0)
        val loyaltyFactor = (home.fanLoyalty - 60) / 300.0
        val moraleFactor = (home.fanMorale - 60) / 350.0
        val awayDraw = if (away.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_BIG) 0.04 else 0.0
        val bonusRate = (if (isPlayoffs) 0.14 else 0.0) +
            (if (match.isHolidayMarquee) 0.09 else 0.0) +
            (if (match.rivalryIntensity >= 60) 0.07 else 0.0) +
            awayDraw
        val baseRate = (0.78 + hypeFactor + loyaltyFactor + moraleFactor + bonusRate + random.nextDouble(-0.04, 0.05))
            .coerceIn(0.62, 1.04)
        val rawAttendance = (capacity * baseRate).roundToInt()
        return if (isPlayoffs || match.isHolidayMarquee) {
            rawAttendance.coerceAtMost((capacity * 1.03).roundToInt())
        } else {
            rawAttendance.coerceAtMost(capacity)
        }
    }

    private fun prepareTopRotationPlayers(
        franchise: Franchise,
        sportType: SportType
    ): List<RosterPlayer> {
        val baseRoster = franchise.roster.ifEmpty {
            TradeEngine.generateDefaultRosterForFranchise(
                franchiseId = franchise.id,
                cityName = franchise.cityName,
                sportType = sportType,
                baseRating = franchise.rosterRating
            )
        }
        val activePool = baseRoster
            .filter { !it.isUnavailableForGame && !it.isAssignedToMinorLeague }
            .ifEmpty { baseRoster.filter { !it.isUnavailableForGame } }
            .ifEmpty { baseRoster }
            .sortedWith(
                compareByDescending<RosterPlayer> { it.isStarter }
                    .thenBy { it.depthOrder }
                    .thenByDescending { it.effectiveOverallRating }
            )
            .take(10)
            .toMutableList()

        // Ensure 8-10 players appear in every box score
        val desiredCount = activePool.size.coerceIn(9, 10)
        val fallbackPositions = when (sportType) {
            SportType.BASKETBALL -> listOf("SG", "PF", "PG", "SF", "C")
            SportType.FOOTBALL -> listOf("K", "TE", "RB", "WR", "CB")
            SportType.SOCCER -> listOf("CM", "WNG", "ST", "CB", "GK")
            SportType.BASEBALL -> listOf("2B", "3B", "LF", "DH", "RP")
            SportType.HOCKEY -> listOf("LW", "D", "C", "RW", "D")
        }
        var extraIdx = 0
        while (activePool.size < desiredCount && activePool.size < 10) {
            val pos = fallbackPositions[extraIdx % fallbackPositions.size]
            val fn = reserveFirstNames[(abs(franchise.id.hashCode()) + extraIdx * 3) % reserveFirstNames.size]
            val ln = reserveLastNames[(abs(franchise.cityName.hashCode()) + extraIdx * 5) % reserveLastNames.size]
            activePool.add(
                RosterPlayer(
                    id = "box_res_${franchise.id}_$extraIdx",
                    name = "$fn $ln",
                    franchiseId = franchise.id,
                    position = pos,
                    overallRating = (franchise.rosterRating - 9 - extraIdx).coerceIn(66, 82),
                    age = 24 + (extraIdx % 5),
                    salaryMillions = 4L,
                    contractYearsRemaining = 2,
                    depthOrder = 8 + extraIdx,
                    isStarter = false
                )
            )
            extraIdx++
        }
        // In Football, if no Kicker exists in rotation and pool < 10, ensure a Kicker slot exists so FG/XP map cleanly
        if (sportType == SportType.FOOTBALL && activePool.none { it.position == "K" }) {
            val fn = reserveFirstNames[abs(franchise.id.hashCode()) % reserveFirstNames.size]
            val ln = reserveLastNames[abs(franchise.cityName.hashCode() + 2) % reserveLastNames.size]
            val kicker = RosterPlayer(
                id = "box_k_${franchise.id}",
                name = "$fn $ln",
                franchiseId = franchise.id,
                position = "K",
                overallRating = (franchise.rosterRating - 6).coerceIn(70, 88),
                age = 27,
                salaryMillions = 4L,
                contractYearsRemaining = 3,
                depthOrder = activePool.size,
                isStarter = false
            )
            if (activePool.size < 10) {
                activePool.add(kicker)
            } else {
                activePool[activePool.lastIndex] = kicker
            }
        }
        return activePool.take(10)
    }

    private fun positionScoringMultiplier(position: String, sportType: SportType): Double {
        val pos = position.uppercase()
        return when (sportType) {
            SportType.BASKETBALL -> when (pos) {
                "PG", "SG" -> 1.24
                "SF" -> 1.15
                "PF" -> 1.02
                "C" -> 0.94
                else -> 1.0
            }
            SportType.FOOTBALL -> when (pos) {
                "WR" -> 1.38
                "RB" -> 1.32
                "TE" -> 1.08
                "QB" -> 0.58
                "K" -> 1.0
                else -> 0.10
            }
            SportType.SOCCER -> when (pos) {
                "ST" -> 1.65
                "WNG" -> 1.35
                "CAM", "CM" -> 1.05
                "CB" -> 0.22
                "GK" -> 0.0
                else -> 0.85
            }
            SportType.BASEBALL -> when (pos) {
                "1B", "OF", "DH" -> 1.38
                "SS", "3B" -> 1.25
                "C", "2B" -> 1.05
                "SP", "RP" -> 0.0
                else -> 1.0
            }
            SportType.HOCKEY -> when (pos) {
                "C" -> 1.45
                "LW", "RW" -> 1.35
                "D" -> 0.55
                "G" -> 0.0
                else -> 0.90
            }
        }
    }

    private fun generateTeamBoxScoreStats(
        franchise: Franchise,
        teamScore: Int,
        opponentScore: Int,
        sportType: SportType,
        isPlayoffs: Boolean,
        defenseStatMultiplier: Double,
        reboundStatMultiplier: Double,
        random: Random
    ): List<BoxScorePlayerStat> {
        val rotation = prepareTopRotationPlayers(franchise, sportType)
        if (rotation.isEmpty()) return emptyList()

        val rawWeights = rotation.mapIndexed { idx, player ->
            val ovrFactor = (player.effectiveOverallRating - 58).coerceAtLeast(4).toDouble()
            val roleFactor = when {
                player.isStarter && idx == 0 -> 1.36
                player.isStarter && idx == 1 -> 1.20
                player.isStarter -> 1.04
                idx <= 6 -> 0.72
                else -> 0.50
            }
            val posFactor = positionScoringMultiplier(player.position, sportType)
            val injMult = player.statProductionMultiplier.coerceAtLeast(0.35)
            val variance = random.nextDouble(0.80, 1.24)
            (ovrFactor * roleFactor * posFactor * injMult * variance).coerceAtLeast(0.05)
        }
        val usageWeights = rotation.mapIndexed { idx, player ->
            val ovrFactor = (player.effectiveOverallRating - 58).coerceAtLeast(4).toDouble()
            val roleFactor = if (player.isStarter) 1.25 - (idx * 0.05).coerceAtMost(0.25) else 0.65
            (ovrFactor * roleFactor * player.statProductionMultiplier.coerceAtLeast(0.35) * random.nextDouble(0.85, 1.18))
                .coerceAtLeast(1.0)
        }
        val totalUsageWeight = usageWeights.sum().coerceAtLeast(1.0)
        val usagePcts = usageWeights.map { ((it / totalUsageWeight) * 1000.0).roundToInt() / 10.0 }

        return when (sportType) {
            SportType.BASKETBALL -> buildBasketballPlayerRows(
                rotation = rotation,
                rawWeights = rawWeights,
                usagePcts = usagePcts,
                teamScore = teamScore,
                opponentScore = opponentScore,
                isPlayoffs = isPlayoffs,
                defenseStatMultiplier = defenseStatMultiplier,
                reboundStatMultiplier = reboundStatMultiplier,
                random = random
            )
            SportType.FOOTBALL -> buildFootballPlayerRows(
                rotation = rotation,
                rawWeights = rawWeights,
                usagePcts = usagePcts,
                teamScore = teamScore,
                isPlayoffs = isPlayoffs,
                defenseStatMultiplier = defenseStatMultiplier,
                reboundStatMultiplier = reboundStatMultiplier,
                random = random
            )
            SportType.SOCCER -> buildSoccerPlayerRows(
                rotation = rotation,
                rawWeights = rawWeights,
                usagePcts = usagePcts,
                teamScore = teamScore,
                isPlayoffs = isPlayoffs,
                defenseStatMultiplier = defenseStatMultiplier,
                reboundStatMultiplier = reboundStatMultiplier,
                random = random
            )
            SportType.BASEBALL -> buildBaseballPlayerRows(
                rotation = rotation,
                rawWeights = rawWeights,
                usagePcts = usagePcts,
                teamScore = teamScore,
                isPlayoffs = isPlayoffs,
                defenseStatMultiplier = defenseStatMultiplier,
                reboundStatMultiplier = reboundStatMultiplier,
                random = random
            )
            SportType.HOCKEY -> buildHockeyPlayerRows(
                rotation = rotation,
                rawWeights = rawWeights,
                usagePcts = usagePcts,
                teamScore = teamScore,
                opponentScore = opponentScore,
                isPlayoffs = isPlayoffs,
                defenseStatMultiplier = defenseStatMultiplier,
                reboundStatMultiplier = reboundStatMultiplier,
                random = random
            )
        }
    }

    private fun allocateExactIntegerBudget(
        total: Int,
        weights: List<Double>,
        random: Random,
        maxPerPlayer: Int = Int.MAX_VALUE
    ): IntArray {
        val count = weights.size
        val allocated = IntArray(count)
        if (count == 0 || total <= 0) return allocated

        val safeWeights = weights.map { it.coerceAtLeast(0.0) }
        val sumW = safeWeights.sum()
        if (sumW <= 0.0) {
            allocated[0] = total
            return allocated
        }

        val fractional = DoubleArray(count)
        var assigned = 0
        for (i in 0 until count) {
            val exact = (safeWeights[i] / sumW) * total
            val floored = exact.toInt().coerceAtMost(maxPerPlayer)
            allocated[i] = floored
            fractional[i] = exact - floored
            assigned += floored
        }

        var remainder = total - assigned
        if (remainder > 0) {
            val priority = (0 until count).sortedByDescending { fractional[it] + random.nextDouble(0.0, 0.15) }
            var guard = 0
            while (remainder > 0 && guard < count * 8) {
                val idx = priority[guard % count]
                if (allocated[idx] < maxPerPlayer) {
                    allocated[idx] += 1
                    remainder--
                }
                guard++
            }
            if (remainder > 0) {
                allocated[0] += remainder
            }
        }
        return allocated
    }

    private fun buildBasketballPlayerRows(
        rotation: List<RosterPlayer>,
        rawWeights: List<Double>,
        usagePcts: List<Double>,
        teamScore: Int,
        opponentScore: Int,
        isPlayoffs: Boolean,
        defenseStatMultiplier: Double,
        reboundStatMultiplier: Double,
        random: Random
    ): List<BoxScorePlayerStat> {
        val maxSinglePlayer = maxOf(14, (teamScore * 0.46).roundToInt())
        val ptsArray = allocateExactIntegerBudget(
            total = teamScore,
            weights = rawWeights,
            random = random,
            maxPerPlayer = maxSinglePlayer
        )
        val margin = teamScore - opponentScore

        return rotation.mapIndexed { idx, player ->
            val pts = ptsArray[idx]
            val ovrBonus = ((player.effectiveOverallRating - 74).coerceAtLeast(0)) / 3
            val injScale = player.statProductionMultiplier.coerceAtLeast(0.35)
            val mins = ((if (player.isStarter) 28 else 15) + ovrBonus * 2 + (if (isPlayoffs) 2 else 0) + random.nextInt(-3, 5))
                .coerceIn(8, 42)

            // Exact shot decomposition: 3*threeMade + 2*twoMade + ftMade == pts
            val threeShare = when (player.position.uppercase()) {
                "PG", "SG" -> random.nextDouble(0.28, 0.46)
                "SF" -> random.nextDouble(0.22, 0.38)
                "PF" -> random.nextDouble(0.10, 0.25)
                else -> random.nextDouble(0.0, 0.12)
            }
            val threeMade = ((pts * threeShare) / 3.0).toInt().coerceIn(0, pts / 3)
            val remAfterThree = pts - (threeMade * 3)
            val ftTarget = (remAfterThree * random.nextDouble(0.14, 0.30)).roundToInt()
            var twoMade = ((remAfterThree - ftTarget) / 2).coerceIn(0, remAfterThree / 2)
            var ftMade = remAfterThree - (twoMade * 2)
            // Keep FTM realistic while preserving strict equality 3*3PT + 2*2PT + FTM == pts
            while (ftMade > 12 && twoMade + 1 <= remAfterThree / 2) {
                twoMade += 1
                ftMade -= 2
            }
            val fgMade = threeMade + twoMade
            val threeAtt = if (threeMade == 0) random.nextInt(0, 3) else threeMade + random.nextInt(1, 5)
            val twoAtt = if (twoMade == 0) random.nextInt(0, 3) else twoMade + random.nextInt(1, 6)
            val fgAtt = (threeAtt + twoAtt).coerceAtLeast(fgMade)
            val ftAtt = if (ftMade == 0) (if (random.nextInt(100) < 25) 1 else 0) else ftMade + random.nextInt(0, 3)

            val rebBias = when (player.position.uppercase()) {
                "C" -> 6
                "PF" -> 5
                "SF" -> 3
                else -> 1
            }
            val reb = ((1 + rebBias + ovrBonus / 2 + random.nextInt(0, 5)) * (mins / 28.0) * injScale * reboundStatMultiplier)
                .roundToInt().coerceIn(0, 22)

            val astBias = when (player.position.uppercase()) {
                "PG" -> 5
                "SG" -> 3
                "SF" -> 2
                else -> 1
            }
            val ast = ((1 + astBias + ovrBonus / 2 + random.nextInt(0, 4)) * (mins / 28.0) * injScale)
                .roundToInt().coerceIn(0, 16)

            val stl = ((random.nextInt(0, 3) + if (player.effectiveOverallRating >= 84) 1 else 0) * defenseStatMultiplier)
                .roundToInt().coerceIn(0, 6)
            val blk = ((if (player.position.uppercase() in listOf("C", "PF")) random.nextInt(0, 3) else random.nextInt(0, 2)) * defenseStatMultiplier)
                .roundToInt().coerceIn(0, 6)
            val tov = (if (player.isStarter) random.nextInt(1, 4) else random.nextInt(0, 2)).coerceIn(0, 6)
            val pm = ((margin * (mins / 42.0)) + random.nextInt(-6, 7)).roundToInt().coerceIn(-35, 35)

            BoxScorePlayerStat(
                playerId = player.id,
                playerName = player.name,
                position = player.position,
                overallRating = player.effectiveOverallRating,
                isStarter = player.isStarter,
                usageRatePct = usagePcts[idx],
                minutesOrToi = mins,
                points = pts,
                rebounds = reb,
                assists = ast,
                steals = stl,
                blocks = blk,
                turnovers = tov,
                fgMade = fgMade,
                fgAttempted = fgAtt,
                threeMade = threeMade,
                threeAttempted = threeAtt,
                ftMade = ftMade,
                ftAttempted = ftAtt,
                plusMinus = pm,
                statSummary = "$pts PTS • $reb REB • $ast AST"
            )
        }
    }

    private fun buildFootballPlayerRows(
        rotation: List<RosterPlayer>,
        rawWeights: List<Double>,
        usagePcts: List<Double>,
        teamScore: Int,
        isPlayoffs: Boolean,
        defenseStatMultiplier: Double,
        reboundStatMultiplier: Double,
        random: Random
    ): List<BoxScorePlayerStat> {
        // Decompose teamScore strictly into TDs (6), FGs (3), XPs (1), 2PT/Safety (2)
        var bestTd = 0
        var bestXp = 0
        var bestFg = 0
        var bestTwoPt = 0

        if (teamScore > 0) {
            val maxTd = teamScore / 6
            val targetTd = ((teamScore * 0.72) / 6.0).roundToInt().coerceIn(0, maxTd)
            var found = false
            for (td in targetTd downTo 0) {
                val rem = teamScore - (td * 6)
                for (xp in minOf(td, rem) downTo 0) {
                    val afterXp = rem - xp
                    if (afterXp % 3 == 0) {
                        bestTd = td
                        bestXp = xp
                        bestFg = afterXp / 3
                        bestTwoPt = 0
                        found = true
                        break
                    }
                }
                if (found) break
            }
            if (!found) {
                // Handle remainder like 2 or 5 points cleanly via a 2-pt conversion or safety
                bestTd = maxTd
                val rem = teamScore - (bestTd * 6)
                bestTwoPt = rem / 2
                bestXp = rem % 2
                bestFg = 0
            }
        }

        val tdCounts = IntArray(rotation.size)
        val tdEligibleIndices = rotation.indices.filter {
            rotation[it].position.uppercase() in listOf("RB", "WR", "TE", "QB")
        }.ifEmpty { rotation.indices.filter { rotation[it].position.uppercase() != "K" }.ifEmpty { rotation.indices.toList() } }

        val tdWeights = tdEligibleIndices.map { i ->
            val posBoost = when (rotation[i].position.uppercase()) {
                "RB" -> 1.45
                "WR" -> 1.40
                "TE" -> 1.10
                "QB" -> 0.45 // QB rushing TD
                else -> 0.20
            }
            rawWeights[i] * posBoost
        }
        repeat(bestTd) {
            val localPick = pickWeightedIndex(tdWeights.toDoubleArray(), random)
            tdCounts[tdEligibleIndices[localPick]] += 1
        }

        val fgCounts = IntArray(rotation.size)
        val xpCounts = IntArray(rotation.size)
        val twoPtBonus = IntArray(rotation.size)

        val kickerIdx = rotation.indexOfFirst { it.position.uppercase() == "K" }
            .takeIf { it >= 0 } ?: tdEligibleIndices.first()
        fgCounts[kickerIdx] = bestFg
        xpCounts[kickerIdx] = bestXp
        if (bestTwoPt > 0) {
            val convIdx = tdEligibleIndices.firstOrNull { tdCounts[it] > 0 } ?: tdEligibleIndices.first()
            twoPtBonus[convIdx] = bestTwoPt * 2
        }

        // QB passing yards & TDs summary reflects air production
        val receivingTds = rotation.indices.sumOf { i ->
            val pos = rotation[i].position.uppercase()
            if (pos in listOf("WR", "TE")) tdCounts[i] else 0
        }

        return rotation.mapIndexed { idx, player ->
            val pos = player.position.uppercase()
            val ovrBonus = ((player.effectiveOverallRating - 74).coerceAtLeast(0)) / 3
            val injScale = player.statProductionMultiplier.coerceAtLeast(0.4)
            val mins = ((if (player.isStarter) 46 else 24) + ovrBonus + (if (isPlayoffs) 3 else 0) + random.nextInt(-4, 7))
                .coerceIn(12, 60)

            val playerTds = tdCounts[idx]
            val pts = (playerTds * 6) + (fgCounts[idx] * 3) + xpCounts[idx] + twoPtBonus[idx]

            val passYds = if (pos == "QB") {
                val basePass = if (player.isStarter) 185 else 18
                ((basePass + ovrBonus * 18 + (receivingTds * 28) + random.nextInt(0, 75)) * injScale * reboundStatMultiplier)
                    .roundToInt().coerceIn(0, 480)
            } else 0
            val rushYds = when (pos) {
                "RB" -> ((58 + ovrBonus * 11 + (playerTds * 18) + random.nextInt(0, 45)) * injScale * reboundStatMultiplier)
                    .roundToInt().coerceIn(8, 220)
                "QB" -> ((14 + ovrBonus * 3 + (playerTds * 12) + random.nextInt(0, 24)) * injScale)
                    .roundToInt().coerceIn(0, 95)
                "WR" -> if (random.nextInt(100) < 25) random.nextInt(2, 18) else 0
                else -> 0
            }
            val recYds = when (pos) {
                "WR" -> ((48 + ovrBonus * 12 + (playerTds * 22) + random.nextInt(0, 48)) * injScale * reboundStatMultiplier)
                    .roundToInt().coerceIn(6, 210)
                "TE" -> ((28 + ovrBonus * 8 + (playerTds * 15) + random.nextInt(0, 32)) * injScale)
                    .roundToInt().coerceIn(0, 140)
                "RB" -> ((16 + ovrBonus * 4 + random.nextInt(0, 22)) * injScale).roundToInt().coerceIn(0, 75)
                else -> 0
            }
            val recs = if (recYds > 0) (recYds / random.nextInt(9, 15)).coerceAtLeast(1) else 0
            val tackles = when (pos) {
                "EDGE", "CB" -> ((4 + ovrBonus + random.nextInt(0, 5)) * defenseStatMultiplier).roundToInt().coerceIn(1, 15)
                else -> 0
            }
            val sacks = if (pos == "EDGE") ((random.nextInt(0, 3)) * defenseStatMultiplier).roundToInt().coerceIn(0, 4) else 0
            val ints = if (pos == "CB" && random.nextInt(100) < 28) 1 else 0

            val summary = when (pos) {
                "QB" -> "$passYds PASS YDS • ${receivingTds + playerTds} TD" + if (pts > 0) " • $pts PTS" else ""
                "K" -> "${fgCounts[idx]} FG • ${xpCounts[idx]} XP • $pts PTS"
                "RB" -> "$rushYds RUSH YDS • $playerTds TD • $pts PTS"
                "WR", "TE" -> "$recs REC • $recYds YDS • $pts PTS"
                else -> "$tackles TKL • $sacks SCK • $ints INT"
            }

            BoxScorePlayerStat(
                playerId = player.id,
                playerName = player.name,
                position = player.position,
                overallRating = player.effectiveOverallRating,
                isStarter = player.isStarter,
                usageRatePct = usagePcts[idx],
                minutesOrToi = mins,
                points = pts,
                passingYards = passYds,
                rushingYards = rushYds,
                receivingYards = recYds,
                receptions = recs,
                touchdowns = playerTds,
                tackles = tackles,
                sacks = sacks,
                interceptions = ints,
                fieldGoalsMade = fgCounts[idx],
                extraPointsMade = xpCounts[idx],
                statSummary = summary
            )
        }
    }

    private fun buildSoccerPlayerRows(
        rotation: List<RosterPlayer>,
        rawWeights: List<Double>,
        usagePcts: List<Double>,
        teamScore: Int,
        isPlayoffs: Boolean,
        defenseStatMultiplier: Double,
        reboundStatMultiplier: Double,
        random: Random
    ): List<BoxScorePlayerStat> {
        val scorerWeights = rotation.mapIndexed { idx, p ->
            if (p.position.uppercase() == "GK") 0.0 else rawWeights[idx]
        }
        val goalIndices = if (scorerWeights.sum() <= 0.0) rawWeights.map { 1.0 } else scorerWeights
        val goalsArr = allocateExactIntegerBudget(teamScore, goalIndices, random)

        // Assists <= goals total
        val assistsTarget = if (teamScore == 0) 0 else (teamScore - (if (random.nextInt(100) < 25) 1 else 0)).coerceAtLeast(0)
        val assistWeights = rotation.mapIndexed { idx, p ->
            val pos = p.position.uppercase()
            val mult = when (pos) {
                "CAM", "CM" -> 1.65
                "WNG" -> 1.45
                "ST" -> 1.05
                "GK" -> 0.0
                else -> 0.45
            }
            rawWeights[idx] * mult
        }
        val assistsArr = allocateExactIntegerBudget(assistsTarget, assistWeights, random)

        return rotation.mapIndexed { idx, player ->
            val pos = player.position.uppercase()
            val g = goalsArr[idx]
            val a = assistsArr[idx]
            val ovrBonus = ((player.effectiveOverallRating - 74).coerceAtLeast(0)) / 3
            val mins = if (pos == "GK") 90 else ((if (player.isStarter) 76 else 26) + ovrBonus * 2 + (if (isPlayoffs) 4 else 0) + random.nextInt(-8, 10)).coerceIn(15, 90)
            val sot = if (pos == "GK") 0 else (g + random.nextInt(0, 3) * (if (pos in listOf("ST", "WNG", "CAM")) 1 else 0)).coerceAtLeast(g)
            val sh = if (pos == "GK") 0 else ((sot + random.nextInt(0, 3)) * reboundStatMultiplier).roundToInt().coerceAtLeast(sot)
            val kp = if (pos == "GK") 0 else (a + random.nextInt(0, 4)).coerceAtLeast(a)
            val tkl = if (pos == "GK") 0 else ((1 + random.nextInt(0, 4) + if (pos == "CB") 2 else 0) * defenseStatMultiplier).roundToInt().coerceIn(0, 10)
            val sv = if (pos == "GK") ((2 + ovrBonus + random.nextInt(0, 5)) * defenseStatMultiplier).roundToInt().coerceIn(1, 11) else 0

            val summary = if (pos == "GK") {
                "$sv SV • $mins MIN"
            } else {
                "$g G • $a A • $sot SOT"
            }

            BoxScorePlayerStat(
                playerId = player.id,
                playerName = player.name,
                position = player.position,
                overallRating = player.effectiveOverallRating,
                isStarter = player.isStarter,
                usageRatePct = usagePcts[idx],
                minutesOrToi = mins,
                points = g,
                assists = a,
                goals = g,
                shots = sh,
                shotsOnTarget = sot,
                keyPasses = kp,
                tackles = tkl,
                saves = sv,
                statSummary = summary
            )
        }
    }

    private fun buildHockeyPlayerRows(
        rotation: List<RosterPlayer>,
        rawWeights: List<Double>,
        usagePcts: List<Double>,
        teamScore: Int,
        opponentScore: Int,
        isPlayoffs: Boolean,
        defenseStatMultiplier: Double,
        reboundStatMultiplier: Double,
        random: Random
    ): List<BoxScorePlayerStat> {
        val skaterWeights = rotation.mapIndexed { idx, p ->
            if (p.position.uppercase() == "G") 0.0 else rawWeights[idx]
        }
        val goalWeights = if (skaterWeights.sum() <= 0.0) rawWeights.map { 1.0 } else skaterWeights
        val goalsArr = allocateExactIntegerBudget(teamScore, goalWeights, random)

        // Hockey typically averages ~1.5 assists per goal
        val assistsTarget = if (teamScore == 0) 0 else ((teamScore * 1.5).roundToInt() + random.nextInt(0, 2)).coerceAtMost(teamScore * 2)
        val assistWeights = rotation.mapIndexed { idx, p ->
            val pos = p.position.uppercase()
            val mult = when (pos) {
                "C" -> 1.45
                "LW", "RW" -> 1.20
                "D" -> 1.10
                "G" -> 0.0
                else -> 1.0
            }
            rawWeights[idx] * mult
        }
        val assistsArr = allocateExactIntegerBudget(assistsTarget, assistWeights, random)
        val margin = teamScore - opponentScore

        return rotation.mapIndexed { idx, player ->
            val pos = player.position.uppercase()
            val g = goalsArr[idx]
            val a = assistsArr[idx]
            val pts = g + a
            val ovrBonus = ((player.effectiveOverallRating - 74).coerceAtLeast(0)) / 3
            val toi = if (pos == "G") 60 else ((if (player.isStarter) 18 else 11) + ovrBonus + (if (isPlayoffs) 2 else 0) + random.nextInt(-2, 4)).coerceIn(7, 26)
            val sog = if (pos == "G") 0 else ((g + 1 + random.nextInt(0, 4)) * reboundStatMultiplier).roundToInt().coerceAtLeast(g)
            val hits = if (pos == "G") 0 else ((1 + random.nextInt(0, 4) + if (pos == "D") 1 else 0) * defenseStatMultiplier).roundToInt().coerceIn(0, 9)
            val blk = if (pos == "G") 0 else ((random.nextInt(0, 3) + if (pos == "D") 2 else 0) * defenseStatMultiplier).roundToInt().coerceIn(0, 8)
            val sv = if (pos == "G") ((21 + ovrBonus * 2 + random.nextInt(0, 12)) * defenseStatMultiplier).roundToInt().coerceIn(14, 46) else 0
            val pim = if (pos == "G") 0 else if (random.nextInt(100) < 28) 2 else 0
            val pm = if (pos == "G") 0 else ((margin / 2.0) + g - (if (random.nextInt(100) < 35) 1 else 0)).roundToInt().coerceIn(-5, 5)

            val summary = if (pos == "G") {
                "$sv SV • ${opponentScore} GA"
            } else {
                "$g G • $a A • $pts PTS • $sog SOG"
            }

            BoxScorePlayerStat(
                playerId = player.id,
                playerName = player.name,
                position = player.position,
                overallRating = player.effectiveOverallRating,
                isStarter = player.isStarter,
                usageRatePct = usagePcts[idx],
                minutesOrToi = toi,
                points = pts,
                assists = a,
                blocks = blk,
                plusMinus = pm,
                goals = g,
                shots = sog,
                shotsOnTarget = sog,
                saves = sv,
                hits = hits,
                penaltyMinutes = pim,
                statSummary = summary
            )
        }
    }

    private fun buildBaseballPlayerRows(
        rotation: List<RosterPlayer>,
        rawWeights: List<Double>,
        usagePcts: List<Double>,
        teamScore: Int,
        isPlayoffs: Boolean,
        defenseStatMultiplier: Double,
        reboundStatMultiplier: Double,
        random: Random
    ): List<BoxScorePlayerStat> {
        val batterWeights = rotation.mapIndexed { idx, p ->
            if (p.position.uppercase() in listOf("SP", "RP")) 0.0 else rawWeights[idx]
        }
        val safeBatterWeights = if (batterWeights.sum() <= 0.0) rawWeights.map { 1.0 } else batterWeights
        val runsArr = allocateExactIntegerBudget(teamScore, safeBatterWeights, random)
        val rbiTarget = teamScore.coerceAtLeast(0)
        val rbiArr = allocateExactIntegerBudget(rbiTarget, safeBatterWeights, random)
        val hrBudget = ((teamScore * 0.28).roundToInt() + if (teamScore >= 5 && random.nextBoolean()) 1 else 0).coerceAtMost(teamScore)
        val hrArr = allocateExactIntegerBudget(hrBudget, safeBatterWeights, random, maxPerPlayer = 2)

        return rotation.mapIndexed { idx, player ->
            val pos = player.position.uppercase()
            val isPitcher = pos in listOf("SP", "RP")
            val ovrBonus = ((player.effectiveOverallRating - 74).coerceAtLeast(0)) / 3
            if (isPitcher) {
                val ipTenths = if (pos == "SP") {
                    ((5 + ovrBonus / 2 + if (isPlayoffs) 1 else 0).coerceIn(4, 8)) * 10 + listOf(0, 1, 2).random(random)
                } else {
                    10 + listOf(0, 1, 2).random(random)
                }
                val kPitch = ((if (pos == "SP") 5 else 2) + ovrBonus + random.nextInt(0, 5) * defenseStatMultiplier)
                    .roundToInt().coerceIn(1, 14)
                val ipStr = "${ipTenths / 10}.${ipTenths % 10}"
                BoxScorePlayerStat(
                    playerId = player.id,
                    playerName = player.name,
                    position = player.position,
                    overallRating = player.effectiveOverallRating,
                    isStarter = player.isStarter,
                    usageRatePct = usagePcts[idx],
                    minutesOrToi = ipTenths / 10,
                    points = 0,
                    inningsPitchedTenths = ipTenths,
                    strikeoutsPitching = kPitch,
                    statSummary = "$ipStr IP • $kPitch K"
                )
            } else {
                val runs = runsArr[idx]
                val hr = hrArr[idx]
                val rbi = maxOf(rbiArr[idx], hr)
                val ab = (3 + random.nextInt(0, 3)).coerceIn(2, 5)
                val hits = (maxOf(hr, if (runs > 0 || rbi > 0) 1 else 0) +
                    ((ovrBonus * 0.35 + random.nextDouble(0.0, 1.3)) * reboundStatMultiplier).toInt())
                    .coerceIn(hr, ab)
                val bb = if (random.nextInt(100) < 34) random.nextInt(1, 3) else 0
                val so = random.nextInt(0, (ab - hits).coerceAtLeast(0) + 1)
                BoxScorePlayerStat(
                    playerId = player.id,
                    playerName = player.name,
                    position = player.position,
                    overallRating = player.effectiveOverallRating,
                    isStarter = player.isStarter,
                    usageRatePct = usagePcts[idx],
                    minutesOrToi = 9,
                    points = runs,
                    assists = rbi,
                    atBats = ab,
                    hitsBaseball = hits,
                    homeRuns = hr,
                    rbi = rbi,
                    walks = bb,
                    strikeoutsBatting = so,
                    statSummary = "$hits-$ab • $hr HR • $rbi RBI • $runs R"
                )
            }
        }
    }
}
