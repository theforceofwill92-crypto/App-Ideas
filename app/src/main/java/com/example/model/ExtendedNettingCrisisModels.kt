package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.random.Random

enum class ExtendedNettingCrisisChoiceId(
    val stage: Int,
    val title: String,
    val effectSummary: String
) {
    ACT1_SAFETY_ADVISORY_MEDICAL_FUND(
        stage = 1,
        title = "Issue Immediate League-Wide Safety Advisory & Medical Fund (-\$3M)",
        effectSummary = "-\$3M League Cash • +10 Union Happiness • +8 Fan Sentiment • +8 Sponsor Trust -> Stage 2 Pushback"
    ),
    ACT1_UNAVOIDABLE_FRONT_ROW_RISK(
        stage = 1,
        title = "Call It an Unavoidable Risk of Buying Front-Row Tickets",
        effectSummary = "Preserves League Cash • -15 Fan Sentiment • -12 Sponsor Trust • -8 Union Happiness -> Stage 2 Pushback"
    ),
    ACT2_MANDATE_OWNERS_PAY(
        stage = 2,
        title = "Mandate Full Corner-to-Corner Protective Netting Paid by Owners",
        effectSummary = "+12 Sponsor Trust • +10 Union Happiness • -12 Small-Market Approval • -6 Big-Market Approval -> Stage 3 Offseason"
    ),
    ACT2_SUBSIDIZE_FROM_RESERVES(
        stage = 2,
        title = "Subsidize 100% of Stadium Retrofits From League Reserve Cash (-\$15M)",
        effectSummary = "-\$15M League Cash • +8 Small & Big-Market Approval • +12 Sponsor Trust -> Stage 3 Offseason"
    ),
    ACT2_KEEP_NETTING_OPTIONAL(
        stage = 2,
        title = "Keep Netting Optional (\"Let Each Owner Decide\")",
        effectSummary = "Preserves Cash & Owner Approval • -10 Fan Sentiment • 35% Repeat Spectator Injury Risk"
    ),
    ACT3_MANDATORY_INVISIBLE_MESH(
        stage = 3,
        title = "Enact Mandatory High-Visibility Invisible Mesh & Fan-Zone Standards",
        effectSummary = "Adds 'Mandatory Extended Protective Netting' • Eliminates Spectator-Injury Crises • -3% Luxury Box Rev • +10 Sponsor Trust"
    ),
    ACT3_LIABILITY_WAIVERS_WARNINGS(
        stage = 3,
        title = "Rely on Ticket-Back Liability Waivers & Warning Announcements",
        effectSummary = "100% Luxury Box Revenue Retained • -8 Sponsor Trust • Clears Crisis"
    )
}

@Immutable
data class ActiveExtendedNettingCrisis(
    override val id: String = ExtendedNettingCrisisEngine.EVENT_ID,
    override val title: String = ExtendedNettingCrisisEngine.EVENT_TITLE,
    override val stage: Int = 1,
    val sportType: SportType = SportType.BASKETBALL,
    override val hazardText: String = ExtendedNettingCrisisEngine.hazardPhrase(sportType),
    val broadcastMatchupTitle: String = "",
    val broadcastNetworkName: String = "National Showcase TV",
    val victimTeamId: String = "",
    val victimTeamName: String = "",
    val victimCityName: String = "",
    val incidentNarrative: String = "",
    val triggerYear: Int = 2026,
    val triggerWeek: Int = 6,
    val stage2DueWeek: Int = 8,
    val isAwaitingAct2Delay: Boolean = false,
    val isAwaitingOffseason: Boolean = false,
    val isRepeatScandal: Boolean = false,
    val fundedMedicalAdvisoryAct1: Boolean = false,
    val retrofitPaidByOwnersAct2: Boolean = false,
    val subsidizedFromLeagueCashAct2: Boolean = false
) : ActiveLeagueCrisis {
    override val shouldPresentModalNow: Boolean
        get() = when (stage) {
            1 -> true
            2 -> !isAwaitingAct2Delay
            3 -> !isAwaitingOffseason
            else -> false
        }
}

@Immutable
data class ExtendedNettingCrisisState(
    val activeCrisis: ActiveExtendedNettingCrisis? = null,
    val spectatorInjuryEliminated: Boolean = false,
    val mandatoryNettingRuleEnacted: Boolean = false,
    val repeatScandalArmed: Boolean = false,
    val repeatScandalChancePct: Int = ExtendedNettingCrisisEngine.REPEAT_SCANDAL_CHANCE_PCT,
    val lastIncidentYear: Int = 0,
    val lastIncidentWeek: Int = 0,
    val triggeredSeasonYears: Set<Int> = emptySet(),
    val resolvedArcCount: Int = 0,
    val repeatScandalCount: Int = 0,
    val lastSummary: String = ""
) {
    val repeatScandalProbability: Double
        get() = if (repeatScandalArmed && !spectatorInjuryEliminated) {
            repeatScandalChancePct / 100.0
        } else {
            0.0
        }
}

data class ExtendedNettingWeekEvaluation(
    val triggeredStage1: Boolean = false,
    val activatedStage2: Boolean = false,
    val updatedState: ExtendedNettingCrisisState,
    val headline: String? = null
)

data class ExtendedNettingResolutionOutcome(
    val success: Boolean,
    val message: String,
    val updatedState: ExtendedNettingCrisisState,
    val updatedFranchises: List<Franchise>,
    val updatedRuleBook: LeagueRuleBook,
    val updatedUnionAgreement: LaborUnionAgreement,
    val cashDeltaMillions: Long = 0L,
    val unionHappinessDelta: Int = 0,
    val fanSentimentDelta: Int = 0,
    val sponsorTrustDelta: Int = 0,
    val smallMarketApprovalDelta: Int = 0,
    val bigMarketApprovalDelta: Int = 0,
    val luxuryBoxRevenueMultiplier: Double = 1.0
)

object ExtendedNettingCrisisEngine {

    const val EVENT_ID = "extended_stadium_netting"
    const val EVENT_TITLE = "Spectator Safety & Protective Netting"
    const val ACT1_MEDICAL_FUND_COST_MILLIONS = 3L
    const val ACT2_RETROFIT_SUBSIDY_COST_MILLIONS = 15L
    const val ACT2_DELAY_WEEKS = 2
    const val INITIAL_TRIGGER_CHANCE_PCT = 28
    const val REPEAT_SCANDAL_CHANCE_PCT = 35
    const val MANDATORY_NETTING_RULE_ID = "rule_mandatory_extended_netting"
    const val MANDATORY_NETTING_RULE_TITLE = "Mandatory Extended Protective Netting"
    const val MANDATORY_NETTING_LUXURY_MULTIPLIER = 0.97 // -3% luxury box revenue

    fun hazardPhrase(sportType: SportType): String = when (sportType) {
        SportType.BASEBALL -> "110-mph foul ball"
        SportType.HOCKEY -> "slapshot puck over the glass"
        SportType.FOOTBALL -> "sideline collision"
        SportType.BASKETBALL -> "sideline collision"
        SportType.SOCCER -> "sideline collision"
    }

    fun luxuryBoxRevenueMultiplier(ruleBook: LeagueRuleBook): Double {
        val enacted = ruleBook.isRuleEnacted(MANDATORY_NETTING_RULE_ID) ||
            ruleBook.rules.any { it.name.equals(MANDATORY_NETTING_RULE_TITLE, ignoreCase = true) && it.isEnacted }
        return if (enacted) MANDATORY_NETTING_LUXURY_MULTIPLIER else 1.0
    }

    fun buildStage1IncidentNarrative(
        sportType: SportType,
        matchupTitle: String,
        cityName: String,
        networkName: String,
        isRepeat: Boolean
    ): String {
        val phrase = hazardPhrase(sportType)
        val detail = when (sportType) {
            SportType.BASEBALL ->
                "During $matchupTitle on $networkName, a blistering $phrase rocketed past the dugout into the unprotected lower-bowl luxury seats in $cityName, hospitalizing a young fan on live TV."
            SportType.HOCKEY ->
                "During $matchupTitle on $networkName, a deflected $phrase flew directly into the unprotected lower-bowl luxury seats in $cityName, hospitalizing a young fan on live TV."
            SportType.FOOTBALL ->
                "During $matchupTitle on $networkName, a violent full-speed $phrase crashed over the boundary wall into the unprotected lower-bowl luxury seats in $cityName, hospitalizing a young fan on live TV."
            SportType.BASKETBALL ->
                "During $matchupTitle on $networkName, a diving high-velocity $phrase spilled straight into the unprotected courtside lower-bowl luxury seats in $cityName, hospitalizing a young fan on live TV."
            SportType.SOCCER ->
                "During $matchupTitle on $networkName, a high-velocity touchline strike and $phrase hurtled into the unprotected lower-bowl luxury seats in $cityName, hospitalizing a young fan on live TV."
        }
        val repeatPrefix = if (isRepeat) {
            "REPEAT SAFETY SCANDAL: After protective netting remained optional, tragedy struck again! "
        } else {
            ""
        }
        return "$repeatPrefix$detail Players visibly broke down in tears as the child was wheeled out, and star athletes are publicly demanding immediate protective netting and barriers across all arenas."
    }

    fun evaluateRegularSeasonWeek(
        state: ExtendedNettingCrisisState,
        franchises: List<Franchise>,
        weekMatches: List<GameMatch>,
        activeBroadcast: BroadcastContract,
        sportType: SportType,
        seasonYear: Int,
        week: Int,
        random: Random = Random.Default,
        forceTrigger: Boolean = false
    ): ExtendedNettingWeekEvaluation {
        val existing = state.activeCrisis
        if (existing != null) {
            if (existing.stage == 2 && existing.isAwaitingAct2Delay && week >= existing.stage2DueWeek) {
                val awakened = existing.copy(isAwaitingAct2Delay = false)
                val headline = "SUITE & OWNER PUSHBACK (${existing.victimTeamName}): Corporate suite holders threaten renewal cancellations & small-market owners balk at \$4M stadium retrofits!"
                return ExtendedNettingWeekEvaluation(
                    triggeredStage1 = false,
                    activatedStage2 = true,
                    updatedState = state.copy(activeCrisis = awakened, lastSummary = headline),
                    headline = headline
                )
            }
            return ExtendedNettingWeekEvaluation(updatedState = state)
        }

        if (state.spectatorInjuryEliminated || franchises.isEmpty()) {
            return ExtendedNettingWeekEvaluation(updatedState = state)
        }

        if (!forceTrigger && week !in 4..12) {
            return ExtendedNettingWeekEvaluation(updatedState = state)
        }

        val isRepeat = state.repeatScandalArmed
        if (!forceTrigger) {
            if (isRepeat) {
                // Allow at least 3 weeks cooldown inside same season before repeat scandal can strike again
                if (seasonYear == state.lastIncidentYear && week < state.lastIncidentWeek + 3) {
                    return ExtendedNettingWeekEvaluation(updatedState = state)
                }
                if (random.nextInt(100) >= state.repeatScandalChancePct) {
                    return ExtendedNettingWeekEvaluation(updatedState = state)
                }
            } else {
                if (seasonYear in state.triggeredSeasonYears) {
                    return ExtendedNettingWeekEvaluation(updatedState = state)
                }
                if (random.nextInt(100) >= INITIAL_TRIGGER_CHANCE_PCT) {
                    return ExtendedNettingWeekEvaluation(updatedState = state)
                }
            }
        }

        val teamMap = franchises.associateBy { it.id }
        val primeMatch = weekMatches.firstOrNull { it.broadcastSlot == GameBroadcastSlot.PRIME_TIME }
            ?: weekMatches.firstOrNull()
        val victimTeam = primeMatch?.let { teamMap[it.homeTeamId] }
            ?: franchises.maxByOrNull { it.fanBaseMillions }
            ?: franchises.first()
        val opponentTeam = primeMatch?.let { teamMap[it.awayTeamId] }
            ?: franchises.firstOrNull { it.id != victimTeam.id }
            ?: victimTeam

        val matchupTitle = if (victimTeam.id != opponentTeam.id) {
            "${opponentTeam.teamFullName} at ${victimTeam.teamFullName}"
        } else {
            "${victimTeam.teamFullName} Primetime Showcase"
        }
        val networkName = activeBroadcast.partnerName.ifBlank { "National Broadcast TV" }
        val phrase = hazardPhrase(sportType)
        val narrative = buildStage1IncidentNarrative(
            sportType = sportType,
            matchupTitle = matchupTitle,
            cityName = victimTeam.cityName,
            networkName = networkName,
            isRepeat = isRepeat
        )

        val newCrisis = ActiveExtendedNettingCrisis(
            id = EVENT_ID,
            title = EVENT_TITLE,
            stage = 1,
            sportType = sportType,
            hazardText = phrase,
            broadcastMatchupTitle = matchupTitle,
            broadcastNetworkName = networkName,
            victimTeamId = victimTeam.id,
            victimTeamName = victimTeam.teamFullName,
            victimCityName = victimTeam.cityName,
            incidentNarrative = narrative,
            triggerYear = seasonYear,
            triggerWeek = week,
            stage2DueWeek = week + ACT2_DELAY_WEEKS,
            isAwaitingAct2Delay = false,
            isAwaitingOffseason = false,
            isRepeatScandal = isRepeat
        )
        val headlinePrefix = if (isRepeat) "REPEAT SPECTATOR INJURY SCANDAL" else "LIVE TV SPECTATOR INJURY"
        val headline = "$headlinePrefix ($phrase): Young fan hospitalized in ${victimTeam.cityName} lower-bowl luxury seats during $matchupTitle on $networkName — stars demand immediate protective netting!"

        val nextState = state.copy(
            activeCrisis = newCrisis,
            repeatScandalArmed = false,
            lastIncidentYear = seasonYear,
            lastIncidentWeek = week,
            triggeredSeasonYears = state.triggeredSeasonYears + seasonYear,
            repeatScandalCount = if (isRepeat) state.repeatScandalCount + 1 else state.repeatScandalCount,
            lastSummary = headline
        )
        return ExtendedNettingWeekEvaluation(
            triggeredStage1 = true,
            activatedStage2 = false,
            updatedState = nextState,
            headline = headline
        )
    }

    fun evaluateOffseasonEntry(state: ExtendedNettingCrisisState): ExtendedNettingCrisisState {
        val crisis = state.activeCrisis ?: return state
        return when {
            crisis.stage == 2 && crisis.isAwaitingAct2Delay ->
                state.copy(activeCrisis = crisis.copy(isAwaitingAct2Delay = false))
            crisis.stage == 3 && crisis.isAwaitingOffseason ->
                state.copy(activeCrisis = crisis.copy(isAwaitingOffseason = false))
            else -> state
        }
    }

    fun resolveChoice(
        state: ExtendedNettingCrisisState,
        choice: ExtendedNettingCrisisChoiceId,
        franchises: List<Franchise>,
        ruleBook: LeagueRuleBook,
        unionAgreement: LaborUnionAgreement,
        currentWeek: Int = 6
    ): ExtendedNettingResolutionOutcome {
        val crisis = state.activeCrisis
            ?: return ExtendedNettingResolutionOutcome(
                success = false,
                message = "No active Spectator Safety & Protective Netting crisis.",
                updatedState = state,
                updatedFranchises = franchises,
                updatedRuleBook = ruleBook,
                updatedUnionAgreement = unionAgreement,
                luxuryBoxRevenueMultiplier = luxuryBoxRevenueMultiplier(ruleBook)
            )
        if (choice.stage != crisis.stage) {
            return ExtendedNettingResolutionOutcome(
                success = false,
                message = "Choice ${choice.title} belongs to Act ${choice.stage}, not Act ${crisis.stage}.",
                updatedState = state,
                updatedFranchises = franchises,
                updatedRuleBook = ruleBook,
                updatedUnionAgreement = unionAgreement,
                luxuryBoxRevenueMultiplier = luxuryBoxRevenueMultiplier(ruleBook)
            )
        }

        return when (choice) {
            ExtendedNettingCrisisChoiceId.ACT1_SAFETY_ADVISORY_MEDICAL_FUND -> {
                val updatedFranchises = franchises.map { team ->
                    team.copy(fanMorale = (team.fanMorale + 8).coerceIn(5, 100))
                }
                val updatedUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction + 10).coerceIn(0, 100)
                )
                val dueWeek = currentWeek.coerceAtLeast(crisis.triggerWeek) + ACT2_DELAY_WEEKS
                val nextCrisis = crisis.copy(
                    stage = 2,
                    stage2DueWeek = dueWeek,
                    isAwaitingAct2Delay = true,
                    fundedMedicalAdvisoryAct1 = true
                )
                val summary = "SAFETY ADVISORY & MEDICAL FUND (-\$3M): League commits \$3M to victim's care (+10 Union Happiness, +8 Fan Sentiment, +8 Sponsor Trust). Owner pushback expected in 2 weeks."
                ExtendedNettingResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(activeCrisis = nextCrisis, lastSummary = summary),
                    updatedFranchises = updatedFranchises,
                    updatedRuleBook = ruleBook,
                    updatedUnionAgreement = updatedUnion,
                    cashDeltaMillions = -ACT1_MEDICAL_FUND_COST_MILLIONS,
                    unionHappinessDelta = 10,
                    fanSentimentDelta = 8,
                    sponsorTrustDelta = 8,
                    luxuryBoxRevenueMultiplier = luxuryBoxRevenueMultiplier(ruleBook)
                )
            }

            ExtendedNettingCrisisChoiceId.ACT1_UNAVOIDABLE_FRONT_ROW_RISK -> {
                val updatedFranchises = franchises.map { team ->
                    team.copy(fanMorale = (team.fanMorale - 15).coerceIn(5, 100))
                }
                val updatedUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction - 8).coerceIn(0, 100)
                )
                val dueWeek = currentWeek.coerceAtLeast(crisis.triggerWeek) + ACT2_DELAY_WEEKS
                val nextCrisis = crisis.copy(
                    stage = 2,
                    stage2DueWeek = dueWeek,
                    isAwaitingAct2Delay = true,
                    fundedMedicalAdvisoryAct1 = false
                )
                val summary = "FRONTLINE BACKLASH: Calling the ${crisis.hazardText} an unavoidable front-row risk sparks outrage (-15 Fan Sentiment, -12 Sponsor Trust, -8 Union Happiness)."
                ExtendedNettingResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(activeCrisis = nextCrisis, lastSummary = summary),
                    updatedFranchises = updatedFranchises,
                    updatedRuleBook = ruleBook,
                    updatedUnionAgreement = updatedUnion,
                    cashDeltaMillions = 0L,
                    unionHappinessDelta = -8,
                    fanSentimentDelta = -15,
                    sponsorTrustDelta = -12,
                    luxuryBoxRevenueMultiplier = luxuryBoxRevenueMultiplier(ruleBook)
                )
            }

            ExtendedNettingCrisisChoiceId.ACT2_MANDATE_OWNERS_PAY -> {
                val updatedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
                    franchises = franchises,
                    delta = -6,
                    smallMarketDelta = -12,
                    bigMarketDelta = -6
                )
                val updatedUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction + 10).coerceIn(0, 100)
                )
                val nextCrisis = crisis.copy(
                    stage = 3,
                    isAwaitingAct2Delay = false,
                    isAwaitingOffseason = true,
                    retrofitPaidByOwnersAct2 = true
                )
                val summary = "OWNER-PAID NETTING MANDATE: Full corner-to-corner protective netting ordered at owner expense (+12 Sponsor Trust, +10 Union Happiness, -12 Small Market, -6 Big Market)."
                ExtendedNettingResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(activeCrisis = nextCrisis, lastSummary = summary),
                    updatedFranchises = updatedFranchises,
                    updatedRuleBook = ruleBook,
                    updatedUnionAgreement = updatedUnion,
                    cashDeltaMillions = 0L,
                    unionHappinessDelta = 10,
                    sponsorTrustDelta = 12,
                    smallMarketApprovalDelta = -12,
                    bigMarketApprovalDelta = -6,
                    luxuryBoxRevenueMultiplier = luxuryBoxRevenueMultiplier(ruleBook)
                )
            }

            ExtendedNettingCrisisChoiceId.ACT2_SUBSIDIZE_FROM_RESERVES -> {
                val updatedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
                    franchises = franchises,
                    delta = 8,
                    smallMarketDelta = 8,
                    bigMarketDelta = 8
                )
                val nextCrisis = crisis.copy(
                    stage = 3,
                    isAwaitingAct2Delay = false,
                    isAwaitingOffseason = true,
                    subsidizedFromLeagueCashAct2 = true
                )
                val summary = "100% LEAGUE RESERVE SUBSIDY (-\$15M): League covers stadium retrofits for every market (+8 Small & Big-Market Approval, +12 Sponsor Trust)."
                ExtendedNettingResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(activeCrisis = nextCrisis, lastSummary = summary),
                    updatedFranchises = updatedFranchises,
                    updatedRuleBook = ruleBook,
                    updatedUnionAgreement = unionAgreement,
                    cashDeltaMillions = -ACT2_RETROFIT_SUBSIDY_COST_MILLIONS,
                    sponsorTrustDelta = 12,
                    smallMarketApprovalDelta = 8,
                    bigMarketApprovalDelta = 8,
                    luxuryBoxRevenueMultiplier = luxuryBoxRevenueMultiplier(ruleBook)
                )
            }

            ExtendedNettingCrisisChoiceId.ACT2_KEEP_NETTING_OPTIONAL -> {
                val updatedFranchises = franchises.map { team ->
                    team.copy(fanMorale = (team.fanMorale - 10).coerceIn(5, 100))
                }
                val summary = "NETTING LEFT OPTIONAL: Owners retain discretion (-10 Fan Sentiment). Unprotected luxury seats leave a 35% risk of a repeat spectator injury scandal!"
                ExtendedNettingResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = null,
                        repeatScandalArmed = true,
                        repeatScandalChancePct = REPEAT_SCANDAL_CHANCE_PCT,
                        resolvedArcCount = state.resolvedArcCount + 1,
                        lastSummary = summary
                    ),
                    updatedFranchises = updatedFranchises,
                    updatedRuleBook = ruleBook,
                    updatedUnionAgreement = unionAgreement,
                    cashDeltaMillions = 0L,
                    fanSentimentDelta = -10,
                    smallMarketApprovalDelta = 0,
                    bigMarketApprovalDelta = 0,
                    luxuryBoxRevenueMultiplier = luxuryBoxRevenueMultiplier(ruleBook)
                )
            }

            ExtendedNettingCrisisChoiceId.ACT3_MANDATORY_INVISIBLE_MESH -> {
                val newRule = LeagueRule(
                    id = MANDATORY_NETTING_RULE_ID,
                    name = MANDATORY_NETTING_RULE_TITLE,
                    category = RuleCategory.INTEGRITY_CONDUCT,
                    summary = "High-visibility invisible protective mesh & fan-zone barriers across all stadiums; eliminates future spectator injury crises (-3% luxury box rev, +10 Sponsor Trust).",
                    isEnacted = true,
                    parityImpact = 0,
                    scoringTempoModifier = 0,
                    integrityImpact = 10,
                    fanAppealModifier = 6,
                    smallMarketBenefitRating = 3,
                    description = "Passed following the ${crisis.hazardText} spectator scare. Permanently protects lower-bowl luxury seats across every league venue.",
                    enactedEffect = "Mandatory High-Visibility Invisible Mesh & Fan-Zone Standards (-3% Luxury Box Revenue, Spectator-Injury Crises Eliminated).",
                    repealedEffect = "Ticket-back liability waivers remain primary spectator disclaimer.",
                    proPerspective = "Eliminates devastating broadcast spectator injury scandals and reassures corporate partners (+10 Sponsor Trust).",
                    contraPerspective = "Sightline complaints trim luxury suite renewals by 3%."
                )
                val nextRuleBook = ruleBook.copy(
                    rules = ruleBook.rules.filterNot { it.id == MANDATORY_NETTING_RULE_ID } + newRule
                )
                val summary = "STADIUM SAFETY CHARTER PASSED: '$MANDATORY_NETTING_RULE_TITLE' enacted (-3% luxury box revenue, +10 Sponsor Trust, spectator-injury crises permanently eliminated)."
                ExtendedNettingResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = null,
                        spectatorInjuryEliminated = true,
                        mandatoryNettingRuleEnacted = true,
                        repeatScandalArmed = false,
                        resolvedArcCount = state.resolvedArcCount + 1,
                        lastSummary = summary
                    ),
                    updatedFranchises = franchises,
                    updatedRuleBook = nextRuleBook,
                    updatedUnionAgreement = unionAgreement,
                    sponsorTrustDelta = 10,
                    luxuryBoxRevenueMultiplier = MANDATORY_NETTING_LUXURY_MULTIPLIER
                )
            }

            ExtendedNettingCrisisChoiceId.ACT3_LIABILITY_WAIVERS_WARNINGS -> {
                val nextRuleBook = ruleBook.copy(
                    rules = ruleBook.rules.filterNot { it.id == MANDATORY_NETTING_RULE_ID }
                )
                val summary = "LIABILITY WAIVERS RETAINED: Stadiums rely on ticket-back disclaimers (100% luxury box revenue preserved, -8 Sponsor Trust)."
                ExtendedNettingResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = null,
                        mandatoryNettingRuleEnacted = false,
                        resolvedArcCount = state.resolvedArcCount + 1,
                        lastSummary = summary
                    ),
                    updatedFranchises = franchises,
                    updatedRuleBook = nextRuleBook,
                    updatedUnionAgreement = unionAgreement,
                    sponsorTrustDelta = -8,
                    luxuryBoxRevenueMultiplier = 1.0
                )
            }
        }
    }
}
