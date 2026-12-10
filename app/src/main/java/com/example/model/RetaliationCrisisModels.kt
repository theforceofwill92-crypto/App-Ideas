package com.example.model

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

enum class RetaliationCrisisChoiceId(
    val stage: Int,
    val title: String,
    val effectSummary: String
) {
    ACT1_HEAVY_SUSPENSION(
        stage = 1,
        title = "Levy Heavy 8-Game Supplemental Suspension & Revenge Warning",
        effectSummary = "+8 Sponsor Trust • -5 Fan Sentiment (1.5x in Hockey/Football) • Prevents Act 2 Brawl -> Stage 3 Offseason"
    ),
    ACT1_MINOR_FINE(
        stage = 1,
        title = "Issue Minor Fine & Let Players Police Themselves",
        effectSummary = "+6 Fan Sentiment (1.5x in Hockey/Football) • +5 Union Happiness • +15 Rematch Hype • Triggers Stage 2 at Rematch"
    ),
    ACT2_INDEFINITE_BAN(
        stage = 2,
        title = "Indefinite Rest-of-Season Suspension + \$2M Team/Coach Fine",
        effectSummary = "+15 Sponsor Trust • +8 Fan Sentiment (1.5x in Hockey/Football) • -15 Union Happiness • Logs Career Suspension -> Stage 3"
    ),
    ACT2_STANDARD_BAN(
        stage = 2,
        title = "Issue Standard 10-Game Fighting Ban",
        effectSummary = "-18 Fan Sentiment (1.5x in Hockey/Football) • -15 Sponsor Trust (Sponsor Morality Warning) -> Stage 3"
    ),
    ACT3_ZERO_TOLERANCE_BYLAWS(
        stage = 3,
        title = "Pass Automatic Punch Ejection & Escalating Suspension Bylaws",
        effectSummary = "Adds 'Zero-Tolerance Anti-Retaliation Rule' • +10 Sponsor Trust • -6 Fan Sentiment (1.5x) • -80% Retaliation Odds"
    ),
    ACT3_INDEPENDENT_SAFETY_CZAR(
        stage = 3,
        title = "Fund Independent Former-Player Safety Czar",
        effectSummary = "-\$4M League Cash • Keeps Union & Fan Sentiment Neutral • -60% Future Retaliation Odds"
    )
}

@androidx.compose.runtime.Immutable
data class ActiveRetaliationCrisis(
    override val id: String = "retaliation_powder_keg",
    override val title: String = "The Retaliation Powder Keg",
    override val stage: Int = 1,
    override val prevented: Boolean = false,
    val isAwaitingRematch: Boolean = false,
    val isAwaitingOffseason: Boolean = false,
    override val rematchGameId: String,
    override val rematchWeek: Int,
    val rematchMatchupTitle: String = "",
    val aggressorPlayerId: String,
    val aggressorPlayerName: String,
    override val aggressorTeamId: String,
    val aggressorTeamName: String,
    override val injuredStarId: String,
    val injuredStarName: String,
    override val injuredTeamId: String,
    val injuredTeamName: String,
    override val enforcerPlayerId: String = aggressorPlayerId,
    val enforcerPlayerName: String = aggressorPlayerName,
    override val brawlBoxScoreNote: String = "",
    override val tvHypeBoostApplied: Boolean = false,
    val sportType: SportType = SportType.BASKETBALL,
    val triggerYear: Int = 2026,
    val triggerWeek: Int = 6
) : ActiveLeagueCrisis {
    override val shouldPresentModalNow: Boolean
        get() = when (stage) {
            1 -> !isAwaitingRematch && !isAwaitingOffseason
            2 -> !prevented
            3 -> !isAwaitingOffseason
            else -> false
        }
}

data class RetaliationCrisisState(
    val activeCrisis: ActiveRetaliationCrisis? = null,
    val futureRetaliationOddsMultiplier: Double = 1.0,
    val triggeredSeasonYears: Set<Int> = emptySet(),
    val zeroToleranceRuleEnacted: Boolean = false,
    val safetyCzarFunded: Boolean = false,
    val sponsorMoralityWarningTriggered: Boolean = false,
    val resolvedArcCount: Int = 0,
    val lastSummary: String = ""
)

data class RetaliationTriggerResult(
    val triggered: Boolean,
    val updatedState: RetaliationCrisisState,
    val updatedFranchises: List<Franchise>,
    val headline: String? = null
)

data class RetaliationRematchOutcome(
    val stage2Triggered: Boolean,
    val updatedState: RetaliationCrisisState,
    val updatedFranchises: List<Franchise>,
    val updatedPlayedMatches: List<GameMatch>,
    val updatedAllSeasonMatches: List<GameMatch>,
    val updatedScheduleState: SeasonScheduleState,
    val headline: String? = null
)

data class RetaliationResolutionOutcome(
    val success: Boolean,
    val message: String,
    val updatedState: RetaliationCrisisState,
    val updatedFranchises: List<Franchise>,
    val updatedRuleBook: LeagueRuleBook,
    val updatedUnionAgreement: LaborUnionAgreement,
    val updatedSponsorsState: LeagueSponsorsState,
    val updatedScheduleState: SeasonScheduleState,
    val updatedCurrentWeekMatches: List<GameMatch>,
    val updatedCareers: Map<String, PlayerCareerProfile>,
    val fanSentimentDelta: Int = 0,
    val sponsorTrustDelta: Int = 0,
    val cashDeltaMillions: Long = 0L,
    val unionHappinessDelta: Int = 0
)

object RetaliationCrisisEngine {

    const val EVENT_ID = "retaliation_powder_keg"
    const val BASE_TRIGGER_CHANCE_PCT = 32
    const val BRAWL_BOX_SCORE_NOTE = "Bench-Clearing Brawl & Ejections"
    const val ZERO_TOLERANCE_RULE_ID = "rule_zero_tolerance_retaliation"
    const val ZERO_TOLERANCE_RULE_TITLE = "Zero-Tolerance Anti-Retaliation Rule"

    fun isPhysicalSport(sportType: SportType): Boolean =
        sportType == SportType.HOCKEY || sportType == SportType.FOOTBALL

    fun physicalSentimentMultiplier(sportType: SportType): Double =
        if (isPhysicalSport(sportType)) 1.5 else 1.0

    fun scaledFanSentiment(baseDelta: Int, sportType: SportType): Int {
        if (baseDelta == 0) return 0
        val mult = physicalSentimentMultiplier(sportType)
        val mag = (abs(baseDelta) * mult).roundToInt()
        return if (baseDelta < 0) -mag else mag
    }

    fun slotMatchId(slot: ScheduledGameSlot): String =
        "match_w${slot.week}_${slot.homeTeamId}_${slot.awayTeamId}"

    private fun isRematchMatch(
        match: GameMatch,
        crisis: ActiveRetaliationCrisis
    ): Boolean {
        if (match.id == crisis.rematchGameId) return true
        val targetTeams = setOf(crisis.aggressorTeamId, crisis.injuredTeamId)
        val matchTeams = setOf(match.homeTeamId, match.awayTeamId)
        return match.week == crisis.rematchWeek && matchTeams == targetTeams
    }

    fun evaluateMidSeasonTrigger(
        state: RetaliationCrisisState,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        scheduleState: SeasonScheduleState,
        sportType: SportType,
        seasonYear: Int,
        week: Int,
        regularSeasonWeeks: Int,
        random: Random = Random.Default,
        forceTrigger: Boolean = false
    ): RetaliationTriggerResult {
        if (state.activeCrisis != null) {
            return RetaliationTriggerResult(false, state, franchises)
        }
        if (week !in 5..14) {
            return RetaliationTriggerResult(false, state, franchises)
        }
        if (!forceTrigger && seasonYear in state.triggeredSeasonYears) {
            return RetaliationTriggerResult(false, state, franchises)
        }
        if (!forceTrigger) {
            val effectivePct = (BASE_TRIGGER_CHANCE_PCT * state.futureRetaliationOddsMultiplier)
                .roundToInt()
                .coerceIn(1, 100)
            if (random.nextInt(100) >= effectivePct) {
                return RetaliationTriggerResult(false, state, franchises)
            }
        }

        val activeSchedule = scheduleState.activeSeasonSchedule ?: scheduleState.upcomingPlan
        val slots = activeSchedule?.slots.orEmpty()
        val windowEnd = (week + 4).coerceAtMost(regularSeasonWeeks)
        val candidateWindow = (week + 2)..windowEnd

        val rivalTeamPairs: Set<Pair<String, String>> = rivalries.flatMap { r ->
            listOf(r.teamAId to r.teamBId, r.teamBId to r.teamAId)
        }.toSet()

        val upcomingSlots = slots.filter { it.week in candidateWindow && it.homeTeamId != it.awayTeamId }
        val chosenSlot = upcomingSlots.firstOrNull { s ->
            s.isMarqueeRivalry || (s.homeTeamId to s.awayTeamId) in rivalTeamPairs
        } ?: upcomingSlots.firstOrNull()

        val teamMap = franchises.associateBy { it.id }
        val (aggressorTeam, injuredTeam, rematchWeek, rematchGameId) = if (chosenSlot != null) {
            val home = teamMap[chosenSlot.homeTeamId]
            val away = teamMap[chosenSlot.awayTeamId]
            if (home != null && away != null) {
                val homeStar = home.roster.maxByOrNull { it.overallRating }?.overallRating ?: 0
                val awayStar = away.roster.maxByOrNull { it.overallRating }?.overallRating ?: 0
                if (awayStar >= homeStar) {
                    Quad(home, away, chosenSlot.week, slotMatchId(chosenSlot))
                } else {
                    Quad(away, home, chosenSlot.week, slotMatchId(chosenSlot))
                }
            } else {
                fallbackMatchup(franchises, rivalries, week, regularSeasonWeeks)
                    ?: return RetaliationTriggerResult(false, state, franchises)
            }
        } else {
            fallbackMatchup(franchises, rivalries, week, regularSeasonWeeks)
                ?: return RetaliationTriggerResult(false, state, franchises)
        }

        val injuredStar = injuredTeam.roster
            .filter { !it.isMedicallyOut && it.suspendedGamesRemaining <= 0 }
            .maxByOrNull { it.overallRating }
            ?: injuredTeam.roster.maxByOrNull { it.overallRating }
            ?: return RetaliationTriggerResult(false, state, franchises)

        val aggressorRolePlayer = aggressorTeam.roster
            .filter { p -> p.id != injuredStar.id && p.suspendedGamesRemaining <= 0 }
            .sortedWith(
                compareBy<RosterPlayer> { p -> abs(p.overallRating - 78) }
                    .thenBy { p -> p.overallRating }
            )
            .firstOrNull { p -> p.overallRating in 65..86 }
            ?: aggressorTeam.roster.filter { p -> p.id != injuredStar.id }.minByOrNull { p -> p.overallRating }
            ?: return RetaliationTriggerResult(false, state, franchises)

        val enforcerCandidate = aggressorTeam.roster
            .filter { p -> p.id != aggressorRolePlayer.id && p.suspendedGamesRemaining <= 0 }
            .minByOrNull { p -> p.overallRating }
            ?: aggressorRolePlayer

        val injury = PlayerInjury(
            id = "inj_retal_y${seasonYear}_w${week}_${injuredStar.id}",
            type = InjuryType.RIB_FRACTURE,
            weeksRemaining = 3,
            initialWeeks = 3,
            sustainedWeek = week,
            sustainedOpponent = aggressorTeam.teamFullName,
            gameContext = "Cheap shot incident vs ${aggressorTeam.teamFullName}",
            isOnInjuredReserve = false
        )

        val updatedFranchises = franchises.map { team ->
            if (team.id != injuredTeam.id) team
            else team.copy(
                roster = team.roster.map { p ->
                    if (p.id == injuredStar.id) p.copy(activeInjury = injury, morale = (p.morale - 6).coerceIn(0, 100))
                    else p
                }
            )
        }

        val rematchTitle = "${injuredTeam.cityName.take(3).uppercase()} vs ${aggressorTeam.cityName.take(3).uppercase()} (W$rematchWeek)"
        val activeCrisis = ActiveRetaliationCrisis(
            id = EVENT_ID,
            title = "The Retaliation Powder Keg",
            stage = 1,
            prevented = false,
            isAwaitingRematch = false,
            isAwaitingOffseason = false,
            rematchGameId = rematchGameId,
            rematchWeek = rematchWeek,
            rematchMatchupTitle = rematchTitle,
            aggressorPlayerId = aggressorRolePlayer.id,
            aggressorPlayerName = aggressorRolePlayer.name,
            aggressorTeamId = aggressorTeam.id,
            aggressorTeamName = aggressorTeam.teamFullName,
            injuredStarId = injuredStar.id,
            injuredStarName = injuredStar.name,
            injuredTeamId = injuredTeam.id,
            injuredTeamName = injuredTeam.teamFullName,
            enforcerPlayerId = enforcerCandidate.id,
            enforcerPlayerName = enforcerCandidate.name,
            sportType = sportType,
            triggerYear = seasonYear,
            triggerWeek = week
        )

        val headline = "POWDER KEG BREWING: ${aggressorRolePlayer.name} (${aggressorTeam.teamFullName}) injures star ${injuredStar.name} (${injuredTeam.teamFullName}, 3 wks) — payback vowed for Week $rematchWeek rematch!"
        val updatedState = state.copy(
            activeCrisis = activeCrisis,
            triggeredSeasonYears = state.triggeredSeasonYears + seasonYear,
            lastSummary = headline
        )
        return RetaliationTriggerResult(
            triggered = true,
            updatedState = updatedState,
            updatedFranchises = updatedFranchises,
            headline = headline
        )
    }

    private data class Quad(
        val aggressorTeam: Franchise,
        val injuredTeam: Franchise,
        val rematchWeek: Int,
        val rematchGameId: String
    )

    private fun fallbackMatchup(
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        week: Int,
        regularSeasonWeeks: Int
    ): Quad? {
        if (franchises.size < 2) return null
        val riv = rivalries.firstOrNull()
        val teamA = riv?.let { r -> franchises.firstOrNull { it.id == r.teamAId } } ?: franchises[0]
        val teamB = riv?.let { r -> franchises.firstOrNull { it.id == r.teamBId } } ?: franchises[1]
        val rematchWeek = (week + 3).coerceIn(week + 2, regularSeasonWeeks.coerceAtLeast(week + 2))
        return Quad(
            aggressorTeam = teamA,
            injuredTeam = teamB,
            rematchWeek = rematchWeek,
            rematchGameId = "match_w${rematchWeek}_${teamB.id}_${teamA.id}"
        )
    }

    fun onWeekMatchesSimulated(
        state: RetaliationCrisisState,
        franchises: List<Franchise>,
        playedThisWeek: List<GameMatch>,
        allSeasonMatches: List<GameMatch>,
        scheduleState: SeasonScheduleState,
        sportType: SportType,
        seasonYear: Int,
        week: Int,
        ruleBook: LeagueRuleBook
    ): RetaliationRematchOutcome {
        val crisis = state.activeCrisis
            ?: return RetaliationRematchOutcome(
                stage2Triggered = false,
                updatedState = state,
                updatedFranchises = franchises,
                updatedPlayedMatches = playedThisWeek,
                updatedAllSeasonMatches = allSeasonMatches,
                updatedScheduleState = scheduleState
            )

        if (crisis.prevented || crisis.stage != 1 || !crisis.isAwaitingRematch) {
            return RetaliationRematchOutcome(
                stage2Triggered = false,
                updatedState = state,
                updatedFranchises = franchises,
                updatedPlayedMatches = playedThisWeek,
                updatedAllSeasonMatches = allSeasonMatches,
                updatedScheduleState = scheduleState
            )
        }

        val rematch = playedThisWeek.firstOrNull { isRematchMatch(it, crisis) }
            ?: return RetaliationRematchOutcome(
                stage2Triggered = false,
                updatedState = state,
                updatedFranchises = franchises,
                updatedPlayedMatches = playedThisWeek,
                updatedAllSeasonMatches = allSeasonMatches,
                updatedScheduleState = scheduleState
            )

        val homeTeam = franchises.firstOrNull { it.id == rematch.homeTeamId }
        val awayTeam = franchises.firstOrNull { it.id == rematch.awayTeamId }
        val baseBox = rematch.boxScore ?: if (homeTeam != null && awayTeam != null) {
            BoxScoreEngine.generateGameBoxScore(
                match = rematch,
                home = homeTeam,
                away = awayTeam,
                sportType = sportType,
                ruleBook = ruleBook,
                seasonYear = seasonYear
            )
        } else null

        val patchedBox = baseBox?.copy(
            offensiveModifierNote = listOf(baseBox.offensiveModifierNote, BRAWL_BOX_SCORE_NOTE)
                .filter { it.isNotBlank() }
                .joinToString(" • "),
            brawlIncidentNote = BRAWL_BOX_SCORE_NOTE
        )

        val boostedHypeMatch = rematch.copy(
            hypeScore = (rematch.hypeScore + 12).coerceIn(1, 100),
            scheduleBroadcastBonusMillions = rematch.scheduleBroadcastBonusMillions + 1.2,
            highlightStory = "${rematch.highlightStory} [$BRAWL_BOX_SCORE_NOTE]".trim(),
            boxScore = patchedBox
        )

        val updatedPlayed = playedThisWeek.map { if (it.id == rematch.id) boostedHypeMatch else it }
        val updatedAllSeason = allSeasonMatches.map { if (it.id == rematch.id) boostedHypeMatch else it }

        val targetTeamId = crisis.injuredTeamId
        val stretcherInjury = PlayerInjury(
            id = "inj_brawl_y${seasonYear}_w${week}_${crisis.injuredStarId}",
            type = InjuryType.CONCUSSION_PROTOCOL,
            weeksRemaining = 4,
            initialWeeks = 4,
            sustainedWeek = week,
            sustainedOpponent = crisis.aggressorTeamName,
            gameContext = "Blindside sucker punch during $BRAWL_BOX_SCORE_NOTE",
            isOnInjuredReserve = false
        )
        val updatedFranchises = franchises.map { team ->
            if (team.id != targetTeamId) team
            else team.copy(
                roster = team.roster.map { p ->
                    if (p.id == crisis.injuredStarId) p.copy(activeInjury = stretcherInjury)
                    else p
                }
            )
        }

        val updatedSlotPlan = scheduleState.activeSeasonSchedule?.let { plan ->
            plan.copy(
                slots = plan.slots.map { slot ->
                    if (slotMatchId(slot) == rematch.id || slot.id == crisis.rematchGameId) {
                        slot.copy(hypeBonus = slot.hypeBonus + 12)
                    } else slot
                }
            )
        }

        val updatedCrisis = crisis.copy(
            stage = 2,
            isAwaitingRematch = false,
            brawlBoxScoreNote = BRAWL_BOX_SCORE_NOTE,
            tvHypeBoostApplied = true,
            rematchGameId = rematch.id
        )
        val headline = "REMATCH BRAWL! ${crisis.enforcerPlayerName} delivers a blindside sucker punch (+12 TV Hype) — ${crisis.injuredStarName} carted off on a stretcher!"

        return RetaliationRematchOutcome(
            stage2Triggered = true,
            updatedState = state.copy(activeCrisis = updatedCrisis, lastSummary = headline),
            updatedFranchises = updatedFranchises,
            updatedPlayedMatches = updatedPlayed,
            updatedAllSeasonMatches = updatedAllSeason,
            updatedScheduleState = scheduleState.copy(activeSeasonSchedule = updatedSlotPlan),
            headline = headline
        )
    }

    fun evaluateOffseasonEntry(state: RetaliationCrisisState): RetaliationCrisisState {
        val crisis = state.activeCrisis ?: return state
        return if (crisis.stage == 3 && crisis.isAwaitingOffseason) {
            state.copy(activeCrisis = crisis.copy(isAwaitingOffseason = false))
        } else {
            state
        }
    }

    fun resolveChoice(
        state: RetaliationCrisisState,
        choice: RetaliationCrisisChoiceId,
        franchises: List<Franchise>,
        ruleBook: LeagueRuleBook,
        unionAgreement: LaborUnionAgreement,
        sponsorsState: LeagueSponsorsState,
        scheduleState: SeasonScheduleState,
        currentWeekMatches: List<GameMatch>,
        careers: Map<String, PlayerCareerProfile>,
        seasonYear: Int,
        week: Int,
        leagueName: String
    ): RetaliationResolutionOutcome {
        val crisis = state.activeCrisis
            ?: return RetaliationResolutionOutcome(
                success = false,
                message = "No active Retaliation Powder Keg crisis.",
                updatedState = state,
                updatedFranchises = franchises,
                updatedRuleBook = ruleBook,
                updatedUnionAgreement = unionAgreement,
                updatedSponsorsState = sponsorsState,
                updatedScheduleState = scheduleState,
                updatedCurrentWeekMatches = currentWeekMatches,
                updatedCareers = careers
            )

        if (choice.stage != crisis.stage) {
            return RetaliationResolutionOutcome(
                success = false,
                message = "Choice ${choice.title} is invalid for Stage ${crisis.stage}.",
                updatedState = state,
                updatedFranchises = franchises,
                updatedRuleBook = ruleBook,
                updatedUnionAgreement = unionAgreement,
                updatedSponsorsState = sponsorsState,
                updatedScheduleState = scheduleState,
                updatedCurrentWeekMatches = currentWeekMatches,
                updatedCareers = careers
            )
        }

        val sport = crisis.sportType
        var nextFranchises = franchises
        var nextRuleBook = ruleBook
        var nextUnion = unionAgreement
        var nextSponsors = sponsorsState
        var nextSchedule = scheduleState
        var nextWeekMatches = currentWeekMatches
        var nextCareers = careers

        when (choice) {
            RetaliationCrisisChoiceId.ACT1_HEAVY_SUSPENSION -> {
                val sentimentDelta = scaledFanSentiment(-5, sport)
                nextFranchises = franchises.map { team ->
                    val withFan = team.copy(
                        fanMorale = (team.fanMorale + sentimentDelta).coerceIn(0, 100)
                    )
                    if (withFan.id == crisis.aggressorTeamId) {
                        withFan.copy(
                            roster = withFan.roster.map { p ->
                                if (p.id == crisis.aggressorPlayerId) {
                                    p.copy(suspendedGamesRemaining = (p.suspendedGamesRemaining + 8).coerceAtMost(30))
                                } else p
                            }
                        )
                    } else withFan
                }
                val summary = "PREVENTED ACT 2: ${crisis.aggressorPlayerName} handed an 8-game supplemental suspension (+8 Sponsor Trust, $sentimentDelta Fan Sentiment). Advancing straight to Stage 3."
                return RetaliationResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = crisis.copy(
                            stage = 3,
                            prevented = true,
                            isAwaitingRematch = false,
                            isAwaitingOffseason = true
                        ),
                        lastSummary = summary
                    ),
                    updatedFranchises = nextFranchises,
                    updatedRuleBook = nextRuleBook,
                    updatedUnionAgreement = nextUnion,
                    updatedSponsorsState = nextSponsors,
                    updatedScheduleState = nextSchedule,
                    updatedCurrentWeekMatches = nextWeekMatches,
                    updatedCareers = nextCareers,
                    fanSentimentDelta = sentimentDelta,
                    sponsorTrustDelta = 8
                )
            }

            RetaliationCrisisChoiceId.ACT1_MINOR_FINE -> {
                val sentimentDelta = scaledFanSentiment(+6, sport)
                nextFranchises = franchises.map { team ->
                    team.copy(fanMorale = (team.fanMorale + sentimentDelta).coerceIn(0, 100))
                }
                nextUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction + 5).coerceIn(0, 100)
                )
                val targetTeams = setOf(crisis.aggressorTeamId, crisis.injuredTeamId)
                nextSchedule = scheduleState.copy(
                    activeSeasonSchedule = scheduleState.activeSeasonSchedule?.let { plan ->
                        plan.copy(
                            slots = plan.slots.map { slot ->
                                val matchesPair = setOf(slot.homeTeamId, slot.awayTeamId) == targetTeams
                                if (slotMatchId(slot) == crisis.rematchGameId ||
                                    slot.id == crisis.rematchGameId ||
                                    (slot.week == crisis.rematchWeek && matchesPair)
                                ) {
                                    slot.copy(hypeBonus = slot.hypeBonus + 15)
                                } else slot
                            }
                        )
                    }
                )
                nextWeekMatches = currentWeekMatches.map { m ->
                    if (isRematchMatch(m, crisis)) m.copy(hypeScore = (m.hypeScore + 15).coerceIn(1, 100)) else m
                }
                val summary = "POWDER KEG LIT: Minor fine issued (+$sentimentDelta Fan Sentiment, +5 Union Happiness). Week ${crisis.rematchWeek} rematch hyped +15!"
                return RetaliationResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = crisis.copy(
                            stage = 1,
                            prevented = false,
                            isAwaitingRematch = true,
                            isAwaitingOffseason = false
                        ),
                        lastSummary = summary
                    ),
                    updatedFranchises = nextFranchises,
                    updatedRuleBook = nextRuleBook,
                    updatedUnionAgreement = nextUnion,
                    updatedSponsorsState = nextSponsors,
                    updatedScheduleState = nextSchedule,
                    updatedCurrentWeekMatches = nextWeekMatches,
                    updatedCareers = nextCareers,
                    fanSentimentDelta = sentimentDelta,
                    unionHappinessDelta = 5
                )
            }

            RetaliationCrisisChoiceId.ACT2_INDEFINITE_BAN -> {
                val sentimentDelta = scaledFanSentiment(+8, sport)
                nextFranchises = franchises.map { team ->
                    val baseTeam = team.copy(
                        fanMorale = (team.fanMorale + sentimentDelta).coerceIn(0, 100)
                    )
                    if (baseTeam.id == crisis.aggressorTeamId) {
                        baseTeam.copy(
                            teamMorale = (baseTeam.teamMorale - 5).coerceIn(0, 100),
                            roster = baseTeam.roster.map { p ->
                                if (p.id == crisis.enforcerPlayerId) {
                                    p.copy(
                                        suspendedGamesRemaining = 30,
                                        morale = (p.morale - 20).coerceIn(0, 100)
                                    )
                                } else p
                            }
                        )
                    } else baseTeam
                }
                nextUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction - 15).coerceIn(0, 100)
                )
                val targetEnforcer = nextFranchises.flatMap { it.roster }.firstOrNull { it.id == crisis.enforcerPlayerId }
                if (targetEnforcer != null) {
                    val enforcerTeam = nextFranchises.firstOrNull { it.id == crisis.aggressorTeamId }
                    val existing = careers[targetEnforcer.id] ?: PlayerCareerProfile(
                        playerId = targetEnforcer.id,
                        playerName = targetEnforcer.name,
                        position = targetEnforcer.position,
                        archetype = targetEnforcer.archetype,
                        draftYear = (seasonYear - (targetEnforcer.age - 19).coerceAtLeast(1)).coerceAtLeast(2010),
                        draftPick = 18,
                        age = targetEnforcer.age,
                        currentOverall = targetEnforcer.overallRating,
                        peakOverall = targetEnforcer.overallRating,
                        currentTeamId = crisis.aggressorTeamId,
                        currentTeamName = crisis.aggressorTeamName,
                        currentLeagueName = leagueName
                    )
                    val suspMilestone = PlayerCareerMilestone(
                        id = "ms_retal_susp_${seasonYear}_${week}_${targetEnforcer.id}",
                        year = seasonYear,
                        week = week,
                        type = MilestoneType.SUSPENSION,
                        title = "Indefinite Rest-of-Season Suspension",
                        detail = "Suspended indefinitely + \$2M fine following blindside sucker punch ($BRAWL_BOX_SCORE_NOTE).",
                        teamName = enforcerTeam?.teamFullName ?: crisis.aggressorTeamName,
                        leagueName = leagueName
                    )
                    nextCareers = careers + (
                        targetEnforcer.id to existing.copy(
                            milestones = (listOf(suspMilestone) + existing.milestones).distinctBy { it.id }
                        )
                    )
                }
                val summary = "HAMMER DROPPED: ${crisis.enforcerPlayerName} suspended indefinitely + \$2M fine (+15 Sponsor Trust, +$sentimentDelta Fan Sentiment, -15 Union Happiness). Career Suspension logged."
                return RetaliationResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = crisis.copy(stage = 3, isAwaitingOffseason = true),
                        lastSummary = summary
                    ),
                    updatedFranchises = nextFranchises,
                    updatedRuleBook = nextRuleBook,
                    updatedUnionAgreement = nextUnion,
                    updatedSponsorsState = nextSponsors,
                    updatedScheduleState = nextSchedule,
                    updatedCurrentWeekMatches = nextWeekMatches,
                    updatedCareers = nextCareers,
                    fanSentimentDelta = sentimentDelta,
                    sponsorTrustDelta = 15,
                    cashDeltaMillions = 2L,
                    unionHappinessDelta = -15
                )
            }

            RetaliationCrisisChoiceId.ACT2_STANDARD_BAN -> {
                val sentimentDelta = scaledFanSentiment(-18, sport)
                nextFranchises = franchises.map { team ->
                    val baseTeam = team.copy(
                        fanMorale = (team.fanMorale + sentimentDelta).coerceIn(0, 100)
                    )
                    if (baseTeam.id == crisis.aggressorTeamId) {
                        baseTeam.copy(
                            roster = baseTeam.roster.map { p ->
                                if (p.id == crisis.enforcerPlayerId) {
                                    p.copy(suspendedGamesRemaining = (p.suspendedGamesRemaining + 10).coerceAtMost(30))
                                } else p
                            }
                        )
                    } else baseTeam
                }
                val warnText = "Sponsor Morality Warning: Standard 10-game fighting ban after ${crisis.enforcerPlayerName}'s blindside sucker punch drew severe sponsor backlash."
                nextSponsors = sponsorsState.copy(
                    apparel = sponsorsState.apparel?.copy(moralityWarningReason = warnText),
                    beverage = sponsorsState.beverage?.copy(moralityWarningReason = warnText),
                    tech = sponsorsState.tech?.copy(moralityWarningReason = warnText),
                    betting = sponsorsState.betting?.copy(moralityWarningReason = warnText),
                    lastSummary = warnText
                )
                val summary = "MORALITY WARNING: Standard 10-game ban slammed by fans & sponsors ($sentimentDelta Fan Sentiment, -15 Sponsor Trust)."
                return RetaliationResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = crisis.copy(stage = 3, isAwaitingOffseason = true),
                        sponsorMoralityWarningTriggered = true,
                        lastSummary = summary
                    ),
                    updatedFranchises = nextFranchises,
                    updatedRuleBook = nextRuleBook,
                    updatedUnionAgreement = nextUnion,
                    updatedSponsorsState = nextSponsors,
                    updatedScheduleState = nextSchedule,
                    updatedCurrentWeekMatches = nextWeekMatches,
                    updatedCareers = nextCareers,
                    fanSentimentDelta = sentimentDelta,
                    sponsorTrustDelta = -15
                )
            }

            RetaliationCrisisChoiceId.ACT3_ZERO_TOLERANCE_BYLAWS -> {
                val sentimentDelta = scaledFanSentiment(-6, sport)
                nextFranchises = franchises.map { team ->
                    team.copy(fanMorale = (team.fanMorale + sentimentDelta).coerceIn(0, 100))
                }
                val newRule = LeagueRule(
                    id = ZERO_TOLERANCE_RULE_ID,
                    name = ZERO_TOLERANCE_RULE_TITLE,
                    category = RuleCategory.INTEGRITY_CONDUCT,
                    summary = "Automatic match ejection & escalating multi-game suspension bylaws for any retaliatory hit or sucker punch.",
                    isEnacted = true,
                    parityImpact = 2,
                    scoringTempoModifier = -1,
                    integrityImpact = 10,
                    fanAppealModifier = sentimentDelta,
                    smallMarketBenefitRating = 4,
                    description = "Enacted following The Retaliation Powder Keg crisis. Cuts future retaliation brawls by 80%.",
                    enactedEffect = "Automatic punch ejection + escalating supplemental bans (-80% Retaliation Odds).",
                    repealedEffect = "Standard fighting penalties remain.",
                    proPerspective = "Protects superstars and reassures blue-chip sponsors (+10 Sponsor Trust).",
                    contraPerspective = "Purists complain physical intensity is policed too strictly."
                )
                val updatedRules = ruleBook.rules.filterNot { it.id == ZERO_TOLERANCE_RULE_ID } + newRule
                nextRuleBook = ruleBook.copy(rules = updatedRules)
                val nextOdds = (state.futureRetaliationOddsMultiplier * 0.20).coerceIn(0.02, 1.0)
                val summary = "BYLAWS ENACTED: '$ZERO_TOLERANCE_RULE_TITLE' added (+10 Sponsor Trust, $sentimentDelta Fan Sentiment, -80% future retaliation odds)."
                return RetaliationResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = null,
                        futureRetaliationOddsMultiplier = nextOdds,
                        zeroToleranceRuleEnacted = true,
                        resolvedArcCount = state.resolvedArcCount + 1,
                        lastSummary = summary
                    ),
                    updatedFranchises = nextFranchises,
                    updatedRuleBook = nextRuleBook,
                    updatedUnionAgreement = nextUnion,
                    updatedSponsorsState = nextSponsors,
                    updatedScheduleState = nextSchedule,
                    updatedCurrentWeekMatches = nextWeekMatches,
                    updatedCareers = nextCareers,
                    fanSentimentDelta = sentimentDelta,
                    sponsorTrustDelta = 10
                )
            }

            RetaliationCrisisChoiceId.ACT3_INDEPENDENT_SAFETY_CZAR -> {
                val nextOdds = (state.futureRetaliationOddsMultiplier * 0.40).coerceIn(0.02, 1.0)
                val summary = "SAFETY CZAR FUNDED: Committed \$4M to an independent former-player Safety Czar (Union & Fan Sentiment neutral, -60% future retaliation odds)."
                return RetaliationResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = null,
                        futureRetaliationOddsMultiplier = nextOdds,
                        safetyCzarFunded = true,
                        resolvedArcCount = state.resolvedArcCount + 1,
                        lastSummary = summary
                    ),
                    updatedFranchises = nextFranchises,
                    updatedRuleBook = nextRuleBook,
                    updatedUnionAgreement = nextUnion,
                    updatedSponsorsState = nextSponsors,
                    updatedScheduleState = nextSchedule,
                    updatedCurrentWeekMatches = nextWeekMatches,
                    updatedCareers = nextCareers,
                    fanSentimentDelta = 0,
                    sponsorTrustDelta = 0,
                    cashDeltaMillions = -4L,
                    unionHappinessDelta = 0
                )
            }
        }
    }
}
