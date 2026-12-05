package com.example.model

import kotlin.math.abs
import kotlin.random.Random

enum class CoachingScheme(
    val key: String,
    val displayName: String,
    val shortBadge: String,
    val effectSummary: String,
    val badgeColorHex: Long
) {
    PACE_AND_SPACE(
        key = "pace_and_space",
        displayName = "Pace & Space",
        shortBadge = "PACE & SPACE",
        effectSummary = "+8% team scoring in box scores",
        badgeColorHex = 0xFF06B6D4L
    ),
    GRIND_IT_OUT(
        key = "grind_it_out",
        displayName = "Grind-It-Out",
        shortBadge = "GRIND-IT-OUT",
        effectSummary = "-8% opponent scoring • -6 weekly fatigue",
        badgeColorHex = 0xFF3B82F6L
    ),
    PLAYER_DEVELOPER(
        key = "player_developer",
        displayName = "Player Developer",
        shortBadge = "PLAYER DEV",
        effectSummary = "+1 extra annual OVR growth (players under 24)",
        badgeColorHex = 0xFF10B981L
    ),
    HARDLINER(
        key = "hardliner",
        displayName = "Hardliner",
        shortBadge = "HARDLINER",
        effectSummary = "+5% win odds • -5 player morale • +8 weekly fatigue",
        badgeColorHex = 0xFFF59E0BL
    );

    companion object {
        fun fromKey(raw: String?): CoachingScheme {
            if (raw.isNullOrBlank()) return PACE_AND_SPACE
            return entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) ||
                    it.key.equals(raw, ignoreCase = true) ||
                    it.displayName.equals(raw, ignoreCase = true)
            } ?: PACE_AND_SPACE
        }
    }
}

data class HeadCoach(
    val id: String,
    val name: String,
    val scheme: CoachingScheme,
    val reputation: Int = 72,
    val scandalRisk: Int = 20,
    val yearsWithTeam: Int = 1,
    val isSuspended: Boolean = false,
    val suspendedGamesRemaining: Int = 0
) {
    val effectiveScheme: CoachingScheme?
        get() = if (isSuspended) null else scheme

    val statusBadge: String
        get() = if (isSuspended) "SUSPENDED (${suspendedGamesRemaining}W)" else scheme.shortBadge
}

data class CoachTurnoverRecord(
    val franchiseId: String,
    val franchiseName: String,
    val teamRecord: String,
    val winPct: Double,
    val firedCoachName: String,
    val firedCoachScheme: CoachingScheme,
    val firedCoachReputation: Int,
    val hiredCoach: HeadCoach,
    val wasRotatedFromPool: Boolean,
    val headline: String
)

enum class RuleLoopholeChoice(
    val title: String,
    val badge: String,
    val fanSentimentDelta: Int,
    val description: String
) {
    PATCH_MID_SEASON(
        title = "Patch Rule Mid-Season",
        badge = "+5 Fan Sentiment",
        fanSentimentDelta = 5,
        description = "Issue an immediate competition memo closing the loophole before the next slate of games."
    ),
    WAIT_UNTIL_OFFSEASON(
        title = "Wait Until Offseason",
        badge = "Defer to Offseason",
        fanSentimentDelta = 0,
        description = "Allow the tactical interpretation to stand for now and address the loophole at the Offseason Rules Summit."
    )
}

data class CoachRuleLoopholeEvent(
    val id: String,
    val ruleId: String,
    val ruleTitle: String,
    val exploitDetail: String,
    val coachId: String,
    val coachName: String,
    val coachScheme: CoachingScheme,
    val franchiseId: String,
    val franchiseName: String,
    val seasonYear: Int,
    val weekNumber: Int,
    val isResolved: Boolean = false,
    val chosenAction: RuleLoopholeChoice? = null,
    val resolutionNote: String = ""
)

enum class CoachingScandalType(
    val title: String,
    val shortTag: String
) {
    SIGN_STEALING(
        title = "Illegal Sign-Stealing Operation",
        shortTag = "SIGN-STEALING"
    ),
    BOUNTY_POOL(
        title = "Locker-Room Bounty Pool",
        shortTag = "BOUNTY POOL"
    )
}

enum class CoachingScandalChoice(
    val title: String,
    val badge: String,
    val sponsorTrustDelta: Int,
    val teamFanSentimentDelta: Int,
    val fineCashMillions: Long,
    val suspensionWeeks: Int,
    val description: String
) {
    DOCK_PICKS_AND_SUSPEND(
        title = "Dock Draft Picks & Suspend Coach",
        badge = "+12 Sponsor Trust • -10 Team Fan Sentiment",
        sponsorTrustDelta = 12,
        teamFanSentimentDelta = -10,
        fineCashMillions = 0L,
        suspensionWeeks = 6,
        description = "Forfeit the franchise's next owned draft pick and suspend the head coach for 6 weeks to protect sponsor & league integrity."
    ),
    ISSUE_MINOR_FINE(
        title = "Issue Minor Fine",
        badge = "+\$2M Cash • -6 Sponsor Trust",
        sponsorTrustDelta = -6,
        teamFanSentimentDelta = 0,
        fineCashMillions = 2L,
        suspensionWeeks = 0,
        description = "Levy a \$2M league fine with no suspension or forfeited draft picks, sparing local fans immediate backlash."
    )
}

data class CoachingScandalEvent(
    val id: String,
    val scandalType: CoachingScandalType,
    val headline: String,
    val description: String,
    val coachId: String,
    val coachName: String,
    val coachScheme: CoachingScheme,
    val scandalRiskAtTrigger: Int,
    val franchiseId: String,
    val franchiseName: String,
    val seasonYear: Int,
    val weekNumber: Int,
    val isResolved: Boolean = false,
    val chosenAction: CoachingScandalChoice? = null,
    val resolutionNote: String = ""
)

data class HeadCoachingSystemState(
    val activeRuleLoophole: CoachRuleLoopholeEvent? = null,
    val activeCoachingScandal: CoachingScandalEvent? = null,
    val loopholeHistory: List<CoachRuleLoopholeEvent> = emptyList(),
    val scandalHistory: List<CoachingScandalEvent> = emptyList(),
    val deferredRuleIdsForOffseason: List<String> = emptyList(),
    val loopholeTriggeredRuleIds: Set<String> = emptySet(),
    val lastScandalTriggeredYear: Int = 0,
    val lastOffseasonTurnover: List<CoachTurnoverRecord> = emptyList(),
    val sponsorTrustBonusScore: Int = 0,
    val lastHeadline: String = "Head coaching staffs active across all franchises."
)

data class CoachingCarouselResult(
    val updatedFranchises: List<Franchise>,
    val turnoverRecords: List<CoachTurnoverRecord>,
    val headlines: List<String>
)

data class RuleLoopholeResolutionOutcome(
    val updatedCoachingState: HeadCoachingSystemState,
    val updatedFranchises: List<Franchise>,
    val updatedFanSentiment: FanSentimentState,
    val integrityDelta: Int,
    val headline: String
)

data class CoachingScandalTriggerResult(
    val triggered: Boolean,
    val updatedCoachingState: HeadCoachingSystemState,
    val event: CoachingScandalEvent? = null,
    val headline: String? = null
)

data class CoachingScandalResolutionOutcome(
    val updatedCoachingState: HeadCoachingSystemState,
    val updatedFranchises: List<Franchise>,
    val updatedLeagueSponsors: LeagueSponsorsState,
    val updatedFanSentiment: FanSentimentState,
    val cashDeltaMillions: Long,
    val integrityDelta: Int,
    val dockedPickLabel: String? = null,
    val headline: String
)

object HeadCoachEngine {

    const val PACE_AND_SPACE_SCORING_MULTIPLIER = 1.08
    const val GRIND_IT_OUT_OPP_SCORING_MULTIPLIER = 0.92
    const val GRIND_IT_OUT_WEEKLY_FATIGUE_DELTA = -6
    const val PLAYER_DEVELOPER_AGE_CAP = 24
    const val PLAYER_DEVELOPER_EXTRA_GROWTH = 1
    const val HARDLINER_WIN_ODDS_BONUS = 0.05
    const val HARDLINER_MORALE_PENALTY = -5
    const val HARDLINER_WEEKLY_FATIGUE_DELTA = 8
    const val BOTTOM_TEAMS_FIRE_COUNT = 5

    private val coachPool: List<Triple<String, CoachingScheme, Pair<Int, Int>>> = listOf(
        Triple("Steve Mercer", CoachingScheme.PACE_AND_SPACE, 84 to 22),
        Triple("Rick Vance", CoachingScheme.HARDLINER, 86 to 52),
        Triple("Tom Thibodeau-Cole", CoachingScheme.GRIND_IT_OUT, 78 to 18),
        Triple("Kenny Atkinson-Hayes", CoachingScheme.PLAYER_DEVELOPER, 80 to 14),
        Triple("Mike D'Antoni-Vega", CoachingScheme.PACE_AND_SPACE, 76 to 36),
        Triple("Taylor Jenkins-Price", CoachingScheme.PLAYER_DEVELOPER, 82 to 19),
        Triple("Greg Callahan", CoachingScheme.GRIND_IT_OUT, 81 to 21),
        Triple("Marty Holloway", CoachingScheme.HARDLINER, 77 to 56),
        Triple("Elena Navarro", CoachingScheme.PACE_AND_SPACE, 79 to 25),
        Triple("Derrick Sloan", CoachingScheme.PLAYER_DEVELOPER, 75 to 16),
        Triple("Victor Kowalski", CoachingScheme.HARDLINER, 83 to 48),
        Triple("Simone Beaulieu", CoachingScheme.GRIND_IT_OUT, 79 to 15),
        Triple("Arthur Pendelton", CoachingScheme.PACE_AND_SPACE, 74 to 28),
        Triple("Carlos Mendoza", CoachingScheme.PLAYER_DEVELOPER, 77 to 18),
        Triple("Frankie Donovan", CoachingScheme.HARDLINER, 72 to 60),
        Triple("Nadia Okafor", CoachingScheme.GRIND_IT_OUT, 80 to 14),
        Triple("Grant Whitaker", CoachingScheme.PACE_AND_SPACE, 73 to 31),
        Triple("Samir Patel", CoachingScheme.PLAYER_DEVELOPER, 76 to 12)
    )

    fun defaultCoachFor(
        franchiseId: String,
        rosterRating: Int = 78,
        indexHint: Int = -1
    ): HeadCoach {
        val presetIdx = when (franchiseId) {
            "team_nyc" -> 0
            "team_la" -> 1
            "team_chicago" -> 2
            "team_austin" -> 3
            "team_vegas" -> 4
            "team_seattle" -> 5
            else -> {
                val base = if (indexHint >= 0) indexHint else abs(franchiseId.hashCode())
                base % coachPool.size
            }
        }
        val (name, scheme, repRisk) = coachPool[presetIdx]
        val repAdj = ((rosterRating - 78) / 2).coerceIn(-6, 8)
        return HeadCoach(
            id = "coach_${franchiseId}_${presetIdx}",
            name = name,
            scheme = scheme,
            reputation = (repRisk.first + repAdj).coerceIn(50, 96),
            scandalRisk = repRisk.second.coerceIn(8, 85),
            yearsWithTeam = 1
        )
    }

    fun assignInitialCoaches(franchises: List<Franchise>): List<Franchise> =
        franchises.mapIndexed { idx, team ->
            val coach = defaultCoachFor(team.id, team.rosterRating, idx)
            val baseMorale = if (coach.scheme == CoachingScheme.HARDLINER) {
                (team.teamMorale + HARDLINER_MORALE_PENALTY).coerceIn(10, 99)
            } else {
                team.teamMorale
            }
            team.copy(headCoach = coach, teamMorale = baseMorale)
        }

    fun assignCoachWithMoraleAdjustment(
        team: Franchise,
        newCoach: HeadCoach
    ): Franchise {
        val wasHardliner = team.headCoach.scheme == CoachingScheme.HARDLINER
        val isNowHardliner = newCoach.scheme == CoachingScheme.HARDLINER
        val moraleDelta = when {
            !wasHardliner && isNowHardliner -> HARDLINER_MORALE_PENALTY
            wasHardliner && !isNowHardliner -> -HARDLINER_MORALE_PENALTY // +5 recovery when Hardliner departs
            else -> 0
        }
        return team.copy(
            headCoach = newCoach,
            teamMorale = (team.teamMorale + moraleDelta).coerceIn(10, 99)
        )
    }

    fun offensiveScoringMultiplier(
        team: Franchise,
        opponent: Franchise,
        unpatchedExploitTeamId: String? = null
    ): Double {
        var mult = 1.0
        if (team.headCoach.effectiveScheme == CoachingScheme.PACE_AND_SPACE) {
            mult *= PACE_AND_SPACE_SCORING_MULTIPLIER
        }
        if (opponent.headCoach.effectiveScheme == CoachingScheme.GRIND_IT_OUT) {
            mult *= GRIND_IT_OUT_OPP_SCORING_MULTIPLIER
        }
        if (unpatchedExploitTeamId != null && unpatchedExploitTeamId == team.id) {
            mult *= 1.03
        }
        return mult
    }

    fun weeklyFatigueDelta(team: Franchise): Int = when (team.headCoach.effectiveScheme) {
        CoachingScheme.GRIND_IT_OUT -> GRIND_IT_OUT_WEEKLY_FATIGUE_DELTA
        CoachingScheme.HARDLINER -> HARDLINER_WEEKLY_FATIGUE_DELTA
        else -> 0
    }

    fun hardlinerWinOddsAdjustment(home: Franchise, away: Franchise): Double {
        var delta = 0.0
        if (home.headCoach.effectiveScheme == CoachingScheme.HARDLINER) delta += HARDLINER_WIN_ODDS_BONUS
        if (away.headCoach.effectiveScheme == CoachingScheme.HARDLINER) delta -= HARDLINER_WIN_ODDS_BONUS
        return delta
    }

    fun hardlinerStrengthBonus(team: Franchise): Int =
        if (team.headCoach.effectiveScheme == CoachingScheme.HARDLINER) 3 else 0

    fun playerDevelopmentBonus(team: Franchise, playerAge: Int): Int =
        if (team.headCoach.effectiveScheme == CoachingScheme.PLAYER_DEVELOPER &&
            playerAge < PLAYER_DEVELOPER_AGE_CAP
        ) {
            PLAYER_DEVELOPER_EXTRA_GROWTH
        } else 0

    fun tickWeeklyCoachSuspensions(franchises: List<Franchise>): Pair<List<Franchise>, List<String>> {
        val headlines = mutableListOf<String>()
        val updated = franchises.map { team ->
            val coach = team.headCoach
            if (!coach.isSuspended) {
                team
            } else {
                val nextGames = (coach.suspendedGamesRemaining - 1).coerceAtLeast(0)
                val reinstated = nextGames == 0
                if (reinstated) {
                    headlines.add("COACH REINSTATED: ${coach.name} (${team.teamFullName}) completes league suspension and returns to the sideline.")
                }
                team.copy(
                    headCoach = coach.copy(
                        isSuspended = !reinstated,
                        suspendedGamesRemaining = nextGames
                    )
                )
            }
        }
        return updated to headlines
    }

    /**
     * Fires head coaches on the bottom-5 teams by standings and rotates replacements
     * from a pool of fresh candidates and displaced coaches (never re-hiring to the same team).
     */
    fun runOffseasonCoachingCarousel(
        franchises: List<Franchise>,
        seasonYear: Int,
        random: Random = Random.Default
    ): CoachingCarouselResult {
        if (franchises.isEmpty()) {
            return CoachingCarouselResult(emptyList(), emptyList(), emptyList())
        }

        val sortedWorstFirst = franchises.sortedWith(
            compareBy<Franchise> { it.winPct }
                .thenBy { it.pointsFor - it.pointsAgainst }
                .thenBy { it.rosterRating }
                .thenBy { it.id }
        )
        val fireCount = minOf(BOTTOM_TEAMS_FIRE_COUNT, sortedWorstFirst.size)
        val bottomTeams = sortedWorstFirst.take(fireCount)
        val firedTeamIds = bottomTeams.map { it.id }.toSet()

        // Retained teams keep their coach (+1 year tenure, clear any expired suspension)
        val retainedNames = franchises
            .filter { it.id !in firedTeamIds }
            .map { it.headCoach.name }
            .toMutableSet()

        // Build candidate pool: fresh candidates from coachPool not currently coaching retained clubs,
        // plus rotated displaced coaches from fired teams (who can take a new job on a different team).
        val freshPool = coachPool
            .filter { (name, _, _) -> name !in retainedNames && bottomTeams.none { it.headCoach.name == name } }
            .mapIndexed { idx, (name, scheme, repRisk) ->
                HeadCoach(
                    id = "coach_hire_${seasonYear}_$idx",
                    name = name,
                    scheme = scheme,
                    reputation = repRisk.first,
                    scandalRisk = repRisk.second,
                    yearsWithTeam = 1
                ) to false
            }

        val rotatedFiredPool = bottomTeams.mapIndexed { idx, team ->
            val old = team.headCoach
            val rotatedScheme = CoachingScheme.entries[(old.scheme.ordinal + 1 + idx) % CoachingScheme.entries.size]
            old.copy(
                id = "coach_rot_${seasonYear}_${team.id}",
                scheme = rotatedScheme,
                reputation = (old.reputation - 4).coerceIn(55, 92),
                scandalRisk = old.scandalRisk,
                yearsWithTeam = 1,
                isSuspended = false,
                suspendedGamesRemaining = 0
            ) to true
        }

        val availablePool = (freshPool + rotatedFiredPool).toMutableList()
        val replacementsByTeamId = mutableMapOf<String, Pair<HeadCoach, Boolean>>()

        bottomTeams.forEachIndexed { idx, team ->
            val oldCoach = team.headCoach
            // Pick a replacement who is NOT the team's just-fired coach and ideally rotates scheme
            val candidateIdx = availablePool.indexOfFirst { (cand, _) ->
                !cand.name.equals(oldCoach.name, ignoreCase = true) &&
                    cand.scheme != oldCoach.scheme
            }.takeIf { it >= 0 }
                ?: availablePool.indexOfFirst { (cand, _) ->
                    !cand.name.equals(oldCoach.name, ignoreCase = true)
                }.takeIf { it >= 0 }
                ?: 0

            val chosenPair = if (availablePool.isNotEmpty()) {
                availablePool.removeAt(candidateIdx)
            } else {
                val fallbackScheme = CoachingScheme.entries[(oldCoach.scheme.ordinal + 1) % CoachingScheme.entries.size]
                HeadCoach(
                    id = "coach_new_${seasonYear}_${team.id}_$idx",
                    name = "Coach ${coachPool[(idx + seasonYear) % coachPool.size].first}",
                    scheme = fallbackScheme,
                    reputation = 72 + (idx % 6),
                    scandalRisk = if (fallbackScheme == CoachingScheme.HARDLINER) 42 else 18,
                    yearsWithTeam = 1
                ) to false
            }

            val hiredCoach = chosenPair.first.copy(
                id = "coach_${team.id}_${seasonYear + 1}",
                yearsWithTeam = 1,
                isSuspended = false,
                suspendedGamesRemaining = 0
            )
            replacementsByTeamId[team.id] = hiredCoach to chosenPair.second
        }

        val turnoverRecords = mutableListOf<CoachTurnoverRecord>()
        val headlines = mutableListOf<String>()

        val updatedFranchises = franchises.map { team ->
            val repPair = replacementsByTeamId[team.id]
            if (repPair != null) {
                val (newCoach, rotated) = repPair
                val firedCoach = team.headCoach
                val recordText = "${team.wins}-${team.losses}"
                val hl = "COACHING CAROUSEL: ${team.teamFullName} ($recordText) fire ${firedCoach.name} (${firedCoach.scheme.displayName}) and hire ${newCoach.name} (${newCoach.scheme.displayName})."
                turnoverRecords.add(
                    CoachTurnoverRecord(
                        franchiseId = team.id,
                        franchiseName = team.teamFullName,
                        teamRecord = recordText,
                        winPct = team.winPct,
                        firedCoachName = firedCoach.name,
                        firedCoachScheme = firedCoach.scheme,
                        firedCoachReputation = firedCoach.reputation,
                        hiredCoach = newCoach,
                        wasRotatedFromPool = rotated,
                        headline = hl
                    )
                )
                headlines.add(hl)
                assignCoachWithMoraleAdjustment(team, newCoach)
            } else {
                team.copy(
                    headCoach = team.headCoach.copy(
                        yearsWithTeam = team.headCoach.yearsWithTeam + 1,
                        isSuspended = false,
                        suspendedGamesRemaining = 0
                    )
                )
            }
        }

        return CoachingCarouselResult(
            updatedFranchises = updatedFranchises,
            turnoverRecords = turnoverRecords.sortedBy { it.winPct },
            headlines = headlines
        )
    }

    fun evaluateRulePassedTrigger(
        coachingState: HeadCoachingSystemState,
        franchises: List<Franchise>,
        ruleId: String,
        ruleTitle: String,
        seasonYear: Int,
        weekNumber: Int,
        random: Random = Random.Default
    ): HeadCoachingSystemState {
        if (coachingState.activeRuleLoophole != null || franchises.isEmpty()) return coachingState
        val scopedKey = "${seasonYear}_$ruleId"
        if (scopedKey in coachingState.loopholeTriggeredRuleIds) return coachingState

        val opportunisticCoachTeam = franchises
            .filter { !it.headCoach.isSuspended }
            .sortedByDescending {
                it.headCoach.scandalRisk + if (it.headCoach.scheme in listOf(CoachingScheme.PACE_AND_SPACE, CoachingScheme.HARDLINER)) 15 else 0
            }
            .firstOrNull() ?: franchises.first()

        val coach = opportunisticCoachTeam.headCoach
        val detail = when (coach.scheme) {
            CoachingScheme.PACE_AND_SPACE ->
                "${coach.name} uncovered an administrative timing loophole in '$ruleTitle', accelerating late-clock substitutions for extra possessions."
            CoachingScheme.GRIND_IT_OUT ->
                "${coach.name} is exploiting vague contact wording in '$ruleTitle' to run slow-down defensive trap formations."
            CoachingScheme.PLAYER_DEVELOPER ->
                "${coach.name} found a rotation exemption inside '$ruleTitle' to stash extra minutes for under-24 prospects."
            CoachingScheme.HARDLINER ->
                "${coach.name} weaponized a procedural gray area in '$ruleTitle' to challenge borderline whistles without penalty."
        }

        val event = CoachRuleLoopholeEvent(
            id = "loophole_${seasonYear}_w${weekNumber}_${abs(ruleId.hashCode())}",
            ruleId = ruleId,
            ruleTitle = ruleTitle,
            exploitDetail = detail,
            coachId = coach.id,
            coachName = coach.name,
            coachScheme = coach.scheme,
            franchiseId = opportunisticCoachTeam.id,
            franchiseName = opportunisticCoachTeam.teamFullName,
            seasonYear = seasonYear,
            weekNumber = weekNumber
        )
        return coachingState.copy(
            activeRuleLoophole = event,
            loopholeTriggeredRuleIds = coachingState.loopholeTriggeredRuleIds + scopedKey,
            lastHeadline = "RULE LOOPHOLE ALERT: Coach ${coach.name} (${opportunisticCoachTeam.teamFullName}) is exploiting '$ruleTitle'!"
        )
    }

    fun resolveRuleLoopholeChoice(
        coachingState: HeadCoachingSystemState,
        franchises: List<Franchise>,
        fanSentimentState: FanSentimentState,
        leagueIntegrityScore: Int,
        choice: RuleLoopholeChoice,
        sportType: SportType,
        seasonYear: Int,
        weekNumber: Int
    ): RuleLoopholeResolutionOutcome {
        val event = coachingState.activeRuleLoophole ?: return RuleLoopholeResolutionOutcome(
            updatedCoachingState = coachingState,
            updatedFranchises = franchises,
            updatedFanSentiment = fanSentimentState,
            integrityDelta = 0,
            headline = "No active coach rule loophole to resolve."
        )

        val resolved = event.copy(
            isResolved = true,
            chosenAction = choice,
            resolutionNote = if (choice == RuleLoopholeChoice.PATCH_MID_SEASON) {
                "Patched '${event.ruleTitle}' mid-season (+5 Fan Sentiment)."
            } else {
                "Deferred patch for '${event.ruleTitle}' until offseason."
            }
        )

        val (casualDelta, dieHardDelta, integrityDelta, moraleDelta) = when (choice) {
            RuleLoopholeChoice.PATCH_MID_SEASON -> listOf(5, 5, 3, 2)
            RuleLoopholeChoice.WAIT_UNTIL_OFFSEASON -> listOf(-1, -2, -2, 0)
        }

        val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = fanSentimentState,
            category = FanDecisionCategory.RULE_CHANGE,
            decisionTitle = "${choice.title}: ${event.ruleTitle}",
            decisionSummary = resolved.resolutionNote,
            casualDelta = casualDelta,
            dieHardDelta = dieHardDelta,
            franchiseName = event.franchiseName,
            cityName = franchises.find { it.id == event.franchiseId }?.cityName ?: "Metro",
            sportType = sportType,
            seasonYear = seasonYear,
            weekNumber = weekNumber,
            seedOffset = weekNumber + 31
        )

        val updatedFranchises = if (moraleDelta != 0) {
            franchises.map { it.copy(fanMorale = (it.fanMorale + moraleDelta).coerceIn(10, 99)) }
        } else franchises

        val nextDeferred = if (choice == RuleLoopholeChoice.WAIT_UNTIL_OFFSEASON) {
            (coachingState.deferredRuleIdsForOffseason + event.ruleId).distinct()
        } else {
            coachingState.deferredRuleIdsForOffseason
        }

        val headline = when (choice) {
            RuleLoopholeChoice.PATCH_MID_SEASON ->
                "LOOPHOLE PATCHED: Commissioner closed Coach ${event.coachName}'s '${event.ruleTitle}' exploit mid-season (+5 Fan Sentiment)."
            RuleLoopholeChoice.WAIT_UNTIL_OFFSEASON ->
                "LOOPHOLE DEFERRED: '${event.ruleTitle}' patch postponed until Offseason Rules Summit; Coach ${event.coachName} retains temporary gray-area edge."
        }

        return RuleLoopholeResolutionOutcome(
            updatedCoachingState = coachingState.copy(
                activeRuleLoophole = null,
                loopholeHistory = (listOf(resolved) + coachingState.loopholeHistory).take(20),
                deferredRuleIdsForOffseason = nextDeferred,
                lastHeadline = headline
            ),
            updatedFranchises = updatedFranchises,
            updatedFanSentiment = updatedSentiment,
            integrityDelta = integrityDelta,
            headline = headline
        )
    }

    fun evaluateWeeklyCoachingScandal(
        coachingState: HeadCoachingSystemState,
        franchises: List<Franchise>,
        seasonYear: Int,
        weekNumber: Int,
        forceTrigger: Boolean = false,
        random: Random = Random.Default
    ): CoachingScandalTriggerResult {
        if (coachingState.activeCoachingScandal != null || franchises.isEmpty()) {
            return CoachingScandalTriggerResult(false, coachingState)
        }
        if (!forceTrigger && coachingState.lastScandalTriggeredYear >= seasonYear) {
            return CoachingScandalTriggerResult(false, coachingState)
        }

        val activeCoaches = franchises.filter { !it.headCoach.isSuspended }
        if (activeCoaches.isEmpty()) {
            return CoachingScandalTriggerResult(false, coachingState)
        }

        val maxRisk = activeCoaches.maxOf { it.headCoach.scandalRisk }
        val triggerChance = ((maxRisk / 100.0) * 0.14 + if (weekNumber >= 6 && maxRisk >= 45) 0.04 else 0.0)
            .coerceIn(0.02, 0.25)

        if (!forceTrigger && random.nextDouble() >= triggerChance) {
            return CoachingScandalTriggerResult(false, coachingState)
        }

        val totalWeight = activeCoaches.sumOf { it.headCoach.scandalRisk.coerceAtLeast(5) }
        var roll = random.nextInt(totalWeight.coerceAtLeast(1))
        var chosenTeam = activeCoaches.maxByOrNull { it.headCoach.scandalRisk } ?: activeCoaches.first()
        for (team in activeCoaches) {
            roll -= team.headCoach.scandalRisk.coerceAtLeast(5)
            if (roll < 0) {
                chosenTeam = team
                break
            }
        }

        val coach = chosenTeam.headCoach
        val scandalType = when {
            coach.scheme == CoachingScheme.HARDLINER -> CoachingScandalType.BOUNTY_POOL
            coach.scheme == CoachingScheme.PACE_AND_SPACE -> CoachingScandalType.SIGN_STEALING
            random.nextBoolean() -> CoachingScandalType.SIGN_STEALING
            else -> CoachingScandalType.BOUNTY_POOL
        }

        val (headline, desc) = when (scandalType) {
            CoachingScandalType.SIGN_STEALING ->
                "COACHING SCANDAL: ${coach.name} (${chosenTeam.teamFullName}) Linked to Sign-Stealing Ring" to
                    "League investigators uncovered unauthorized sideline video feeds used by Coach ${coach.name}'s staff to decode opposing play-calls."
            CoachingScandalType.BOUNTY_POOL ->
                "COACHING SCANDAL: ${coach.name} (${chosenTeam.teamFullName}) Accused of Bounty Pool" to
                    "Whistleblowers allege Coach ${coach.name} ran an off-book sideline bounty pool rewarding reckless contact against rival stars."
        }

        val event = CoachingScandalEvent(
            id = "coach_scandal_${seasonYear}_w${weekNumber}_${chosenTeam.id}",
            scandalType = scandalType,
            headline = headline,
            description = desc,
            coachId = coach.id,
            coachName = coach.name,
            coachScheme = coach.scheme,
            scandalRiskAtTrigger = coach.scandalRisk,
            franchiseId = chosenTeam.id,
            franchiseName = chosenTeam.teamFullName,
            seasonYear = seasonYear,
            weekNumber = weekNumber
        )

        return CoachingScandalTriggerResult(
            triggered = true,
            updatedCoachingState = coachingState.copy(
                activeCoachingScandal = event,
                lastScandalTriggeredYear = seasonYear,
                lastHeadline = headline
            ),
            event = event,
            headline = headline
        )
    }

    fun resolveCoachingScandalChoice(
        coachingState: HeadCoachingSystemState,
        franchises: List<Franchise>,
        leagueSponsors: LeagueSponsorsState,
        fanSentimentState: FanSentimentState,
        choice: CoachingScandalChoice,
        sportType: SportType,
        seasonYear: Int,
        weekNumber: Int
    ): CoachingScandalResolutionOutcome {
        val event = coachingState.activeCoachingScandal ?: return CoachingScandalResolutionOutcome(
            updatedCoachingState = coachingState,
            updatedFranchises = franchises,
            updatedLeagueSponsors = leagueSponsors,
            updatedFanSentiment = fanSentimentState,
            cashDeltaMillions = 0L,
            integrityDelta = 0,
            headline = "No active coaching scandal to resolve."
        )

        var dockedPickLabel: String? = null
        val updatedFranchises = franchises.map { team ->
            if (team.id != event.franchiseId) return@map team
            when (choice) {
                CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND -> {
                    val targetPick = team.draftPicks
                        .filter { !it.isForfeited && it.currentFranchiseId == team.id && it.year >= seasonYear }
                        .sortedWith(compareBy<DraftPick> { it.year }.thenBy { it.round })
                        .firstOrNull()
                        ?: team.draftPicks
                            .filter { !it.isForfeited && it.currentFranchiseId == team.id }
                            .sortedWith(compareBy<DraftPick> { it.year }.thenBy { it.round })
                            .firstOrNull()

                    val updatedPicks = if (targetPick != null) {
                        dockedPickLabel = "${targetPick.year} R${targetPick.round} Pick"
                        team.draftPicks.map { pk ->
                            if (pk.id == targetPick.id) pk.copy(isForfeited = true) else pk
                        }
                    } else {
                        val nextYear = seasonYear + 1
                        dockedPickLabel = "$nextYear R1 Pick"
                        team.draftPicks + DraftPick(
                            id = "pick_forfeit_${team.id}_$nextYear",
                            year = nextYear,
                            round = 1,
                            originalFranchiseId = team.id,
                            originalFranchiseName = team.teamFullName,
                            currentFranchiseId = team.id,
                            isForfeited = true
                        )
                    }

                    team.copy(
                        headCoach = team.headCoach.copy(
                            isSuspended = true,
                            suspendedGamesRemaining = choice.suspensionWeeks,
                            reputation = (team.headCoach.reputation - 14).coerceIn(15, 99),
                            scandalRisk = (team.headCoach.scandalRisk - 12).coerceIn(5, 95)
                        ),
                        draftPicks = updatedPicks,
                        fanMorale = (team.fanMorale + choice.teamFanSentimentDelta).coerceIn(10, 99),
                        fanLoyalty = (team.fanLoyalty - 8).coerceIn(10, 100)
                    )
                }
                CoachingScandalChoice.ISSUE_MINOR_FINE -> {
                    team.copy(
                        headCoach = team.headCoach.copy(
                            reputation = (team.headCoach.reputation - 4).coerceIn(15, 99)
                        )
                    )
                }
            }
        }

        val updatedSponsors = leagueSponsors.copy(
            apparel = leagueSponsors.apparel?.let { c ->
                c.copy(
                    stabilityScore = (c.stabilityScore + choice.sponsorTrustDelta).coerceIn(10, 100),
                    hasMoralityWarning = if (choice == CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND) false else c.hasMoralityWarning
                )
            },
            beverage = leagueSponsors.beverage?.let { c ->
                c.copy(
                    stabilityScore = (c.stabilityScore + choice.sponsorTrustDelta).coerceIn(10, 100),
                    hasMoralityWarning = if (choice == CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND) false else c.hasMoralityWarning
                )
            },
            tech = leagueSponsors.tech?.let { c ->
                c.copy(
                    stabilityScore = (c.stabilityScore + choice.sponsorTrustDelta).coerceIn(10, 100),
                    hasMoralityWarning = if (choice == CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND) false else c.hasMoralityWarning
                )
            },
            betting = leagueSponsors.betting?.let { c ->
                c.copy(
                    stabilityScore = (c.stabilityScore + choice.sponsorTrustDelta).coerceIn(10, 100),
                    hasMoralityWarning = if (choice == CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND) false else c.hasMoralityWarning
                )
            },
            lastSummary = when (choice) {
                CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND ->
                    "Sponsor Trust boosted (+${choice.sponsorTrustDelta}) after docking picks & suspending Coach ${event.coachName}."
                CoachingScandalChoice.ISSUE_MINOR_FINE ->
                    "Sponsor Trust dipped (${choice.sponsorTrustDelta}) after issuing only a minor fine to Coach ${event.coachName}."
            }
        )

        val (casualDelta, dieHardDelta) = when (choice) {
            CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND -> -6 to -10
            CoachingScandalChoice.ISSUE_MINOR_FINE -> -2 to -4
        }

        val targetCity = franchises.find { it.id == event.franchiseId }?.cityName ?: "Metro"
        val resolvedNote = when (choice) {
            CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND ->
                "Docked ${dockedPickLabel ?: "draft pick"} & suspended Coach ${event.coachName} (${choice.suspensionWeeks}W) — +${choice.sponsorTrustDelta} Sponsor Trust, ${choice.teamFanSentimentDelta} Team Fan Sentiment."
            CoachingScandalChoice.ISSUE_MINOR_FINE ->
                "Issued \$${choice.fineCashMillions}M minor fine to Coach ${event.coachName} — no suspension or pick forfeiture."
        }

        val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = fanSentimentState,
            category = FanDecisionCategory.DISCIPLINARY,
            decisionTitle = "${event.scandalType.shortTag}: ${choice.title}",
            decisionSummary = resolvedNote,
            casualDelta = casualDelta,
            dieHardDelta = dieHardDelta,
            franchiseName = event.franchiseName,
            cityName = targetCity,
            sportType = sportType,
            seasonYear = seasonYear,
            weekNumber = weekNumber,
            seedOffset = weekNumber + 47
        )

        val resolvedEvent = event.copy(
            isResolved = true,
            chosenAction = choice,
            resolutionNote = resolvedNote
        )

        val headline = when (choice) {
            CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND ->
                "SCANDAL SANCTION: ${event.franchiseName} docked ${dockedPickLabel ?: "1st-round pick"} and Coach ${event.coachName} suspended ${choice.suspensionWeeks}W (+${choice.sponsorTrustDelta} Sponsor Trust, ${choice.teamFanSentimentDelta} Team Fan Sentiment)."
            CoachingScandalChoice.ISSUE_MINOR_FINE ->
                "SCANDAL FINE: Commissioner fined Coach ${event.coachName} (${event.franchiseName}) \$${choice.fineCashMillions}M for ${event.scandalType.title.lowercase()} (${choice.sponsorTrustDelta} Sponsor Trust)."
        }

        val integrityDelta = if (choice == CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND) 6 else -5

        return CoachingScandalResolutionOutcome(
            updatedCoachingState = coachingState.copy(
                activeCoachingScandal = null,
                scandalHistory = (listOf(resolvedEvent) + coachingState.scandalHistory).take(20),
                sponsorTrustBonusScore = coachingState.sponsorTrustBonusScore + choice.sponsorTrustDelta,
                lastHeadline = headline
            ),
            updatedFranchises = updatedFranchises,
            updatedLeagueSponsors = updatedSponsors,
            updatedFanSentiment = updatedSentiment,
            cashDeltaMillions = choice.fineCashMillions,
            integrityDelta = integrityDelta,
            dockedPickLabel = dockedPickLabel,
            headline = headline
        )
    }
}
