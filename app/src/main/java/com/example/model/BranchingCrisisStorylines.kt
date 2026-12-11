package com.example.model

import kotlin.math.roundToLong

// =====================================================================
// STORYLINE A: "THE SNEAKER & SPONSOR REVOLT" (3-ACT BRANCHING CRISIS)
// =====================================================================

enum class EndorsementCrisisPath(
    val title: String,
    val stageNumber: Int,
    val effectSummary: String
) {
    // Stage 1
    FINE_AND_WARN(
        title = "Fine & Warn Star",
        stageNumber = 1,
        effectSummary = "-6 Union Happiness • -4 Fan Sentiment • Keeps Sponsor happy"
    ),
    IGNORE_INCIDENT(
        title = "Ignore Incident",
        stageNumber = 1,
        effectSummary = "+4 Union Happiness • Triggers angry Sponsor Ultimatum in 2 weeks"
    ),

    // Stage 2
    STRICT_ARENA_GEAR_BAN(
        title = "Strict Arena Gear Ban",
        stageNumber = 2,
        effectSummary = "Keeps full \$25M payout • -12 Union Happiness • -8 Fan Sentiment"
    ),
    CARVE_OUT_COMPROMISE(
        title = "Press-Conference Carve-Out Compromise",
        stageNumber = 2,
        effectSummary = "Loses \$6M payout • Neutral Union & Fan Sentiment"
    ),
    VOID_SPONSOR_EXCLUSIVITY(
        title = "Void Sponsor Exclusivity",
        stageNumber = 2,
        effectSummary = "Cancels sponsor deal • -15 Owner Approval • +15 Union Happiness"
    ),

    // Stage 3 (Offseason)
    SUPERSTAR_ROYALTY_POOL(
        title = "Fund \$10M Superstar Royalty Pool",
        stageNumber = 3,
        effectSummary = "-\$10M League Cash • +15% future merch revenue • Prevents future clashes"
    ),
    STRICT_CORPORATE_BYLAWS(
        title = "Lock in Strict Corporate Bylaws",
        stageNumber = 3,
        effectSummary = "+20% future sponsor bids • -5 permanent Union Happiness"
    )
}

data class EndorsementCrisisState(
    val stage: Int = 0, // 0 = idle, 1 = Act I, 2 = Act II, 3 = Act III (Offseason)
    val starName: String = "",
    val path: EndorsementCrisisPath? = null,
    val activeStage: Int? = null,
    val affectedSlot: LeagueSponsorSlotType? = null,
    val affectedSponsorName: String = "",
    val coStarNames: List<String> = emptyList(),
    val triggerSeasonYear: Int = 0,
    val stage2DueWeek: Int = 0,
    val triggerSponsorUltimatumOnStage2: Boolean = false,
    val pendingOffseasonStage3: Boolean = false,
    val completedSeasonYears: Set<Int> = emptySet(),
    val merchRevenueBoostPct: Int = 0,
    val futureSponsorBidsBoostPct: Int = 0,
    val preventFutureClashes: Boolean = false,
    val permanentUnionHappinessPenalty: Int = 0,
    val lastSummary: String = "No active sneaker or apparel revolt."
) {
    val isModalActive: Boolean
        get() = activeStage != null
}

data class EndorsementWeekEvaluation(
    val updatedState: EndorsementCrisisState,
    val updatedSponsorsState: LeagueSponsorsState,
    val triggeredUltimatum: SponsorUltimatumEvent? = null,
    val headline: String? = null
)

data class EndorsementResolutionOutcome(
    val success: Boolean,
    val updatedState: EndorsementCrisisState,
    val updatedSponsorsState: LeagueSponsorsState,
    val updatedFranchises: List<Franchise>,
    val updatedUnion: LaborUnionAgreement,
    val updatedFanSentiment: FanSentimentState,
    val cashDeltaMillions: Long = 0L,
    val ownerApprovalDelta: Int = 0,
    val headline: String
)

object EndorsementCrisisEngine {
    const val STAGE1_FINE_UNION_DELTA = -6
    const val STAGE1_FINE_FAN_DELTA = -4
    const val STAGE1_IGNORE_UNION_DELTA = 4
    const val STAGE2_THREAT_MILLIONS = 25L
    const val STAGE2_GEAR_BAN_UNION_DELTA = -12
    const val STAGE2_GEAR_BAN_FAN_DELTA = -8
    const val STAGE2_COMPROMISE_LOSS_MILLIONS = 6L
    const val STAGE2_VOID_OWNER_DELTA = -15
    const val STAGE2_VOID_UNION_DELTA = 15
    const val STAGE3_ROYALTY_COST_MILLIONS = 10L
    const val STAGE3_MERCH_BOOST_PCT = 15
    const val STAGE3_BYLAWS_BID_BOOST_PCT = 20
    const val STAGE3_BYLAWS_PERMANENT_UNION_PENALTY = 5

    fun eligibleSponsorContract(leagueSponsors: LeagueSponsorsState): LeagueSponsorContract? =
        leagueSponsors.apparel ?: leagueSponsors.beverage

    fun resolveTopStarAndCoStars(franchises: List<Franchise>): Pair<String, List<String>> {
        val ranked = franchises
            .flatMap { it.roster }
            .sortedWith(compareByDescending<RosterPlayer> { it.overallRating }.thenBy { it.name })
            .distinctBy { it.name }
        val topStar = ranked.firstOrNull()?.name ?: "Marcus Vance"
        val coStars = ranked.drop(1).take(3).map { it.name }.ifEmpty {
            listOf("Jalen Brooks", "Devon Carter", "Luca Rossi")
        }
        return topStar to coStars
    }

    fun evaluateRegularSeasonWeek(
        state: EndorsementCrisisState,
        leagueSponsors: LeagueSponsorsState,
        franchises: List<Franchise>,
        seasonYear: Int,
        week: Int,
        regularSeasonWeeks: Int,
        forceTriggerStage1: Boolean = false,
        allowAutoTriggerStage1: Boolean = true
    ): EndorsementWeekEvaluation {
        if (state.activeStage != null) {
            return EndorsementWeekEvaluation(state, leagueSponsors)
        }

        // Check if Stage 2 is due (2 weeks after Stage 1)
        if (state.stage == 1 && state.triggerSeasonYear == seasonYear && state.stage2DueWeek in 1..week) {
            val activeSlotContract = state.affectedSlot?.let { leagueSponsors.getSlot(it) }
                ?: eligibleSponsorContract(leagueSponsors)
            val sponsorName = activeSlotContract?.name ?: state.affectedSponsorName.ifBlank { "League Gear Partner" }
            val slotType = activeSlotContract?.slotType ?: state.affectedSlot ?: LeagueSponsorSlotType.APPAREL
            val (_, freshCoStars) = resolveTopStarAndCoStars(franchises)
            val coStars = state.coStarNames.ifEmpty { freshCoStars }

            var nextSponsors = leagueSponsors
            var newUltimatum: SponsorUltimatumEvent? = null
            if (state.triggerSponsorUltimatumOnStage2 && activeSlotContract != null) {
                val alreadyHasUlt = leagueSponsors.activeUltimatum?.slotType == slotType ||
                    leagueSponsors.pendingUltimatumQueue.any { it.slotType == slotType }
                if (!alreadyHasUlt) {
                    val ultimatum = SponsorUltimatumEvent(
                        id = "spon_ult_revolt_${slotType.key}_y${seasonYear}_w$week",
                        slotType = slotType,
                        sponsorName = activeSlotContract.name,
                        sponsorPayoutMillions = activeSlotContract.payout,
                        scandalSensitivity = activeSlotContract.scandalSensitivity,
                        scandalSourceTitle = "${state.starName} Logo Cover-Up Fallout",
                        scandalSummary = "${activeSlotContract.name} is furious the league ignored ${state.starName}'s on-air logo protest and demands maximum sanctions or threatens immediate pullout.",
                        relatedPlayerName = state.starName,
                        requiredMaxSuspensionGames = 8,
                        requiredMaxFineThousands = 500,
                        seasonYear = seasonYear,
                        weekNumber = week
                    )
                    newUltimatum = ultimatum
                    nextSponsors = nextSponsors
                        .withSlot(
                            slotType,
                            activeSlotContract.copy(
                                stabilityScore = (activeSlotContract.stabilityScore - 22).coerceIn(10, 100),
                                hasMoralityWarning = true,
                                moralityWarningReason = "${state.starName} televised logo cover-up went unpunished"
                            )
                        )
                        .let { s ->
                            if (s.activeUltimatum == null) {
                                s.copy(
                                    activeUltimatum = ultimatum,
                                    lastSummary = "ANGRY SPONSOR ULTIMATUM: ${activeSlotContract.name} threatens immediate ${slotType.displayName} pullout!"
                                )
                            } else {
                                s.copy(
                                    pendingUltimatumQueue = s.pendingUltimatumQueue + ultimatum
                                )
                            }
                        }
                }
            }

            val updated = state.copy(
                stage = 2,
                activeStage = 2,
                affectedSlot = slotType,
                affectedSponsorName = sponsorName,
                coStarNames = coStars,
                triggerSponsorUltimatumOnStage2 = false,
                lastSummary = "Act II Escalation: ${coStars.size} stars joined ${state.starName}'s ambush marketing; $sponsorName threatens to withhold \$${STAGE2_THREAT_MILLIONS}M."
            )
            val headline = "SNEAKER & SPONSOR REVOLT (ACT II): ${coStars.joinToString(", ")} join ${state.starName}'s ambush protest — $sponsorName threatens to withhold \$${STAGE2_THREAT_MILLIONS}M!"
            return EndorsementWeekEvaluation(updated, nextSponsors, newUltimatum, headline)
        }

        // Check Stage 1 mid-season trigger: ONLY when apparel or beverage sponsor is active and future clashes are not prevented
        val contract = eligibleSponsorContract(leagueSponsors)
        val regSpan = regularSeasonWeeks.coerceIn(14, 24)
        val midWindowStart = (regSpan / 3).coerceAtLeast(4)
        val midWindowEnd = (regSpan - 2).coerceAtLeast(midWindowStart)
        val canTriggerMidSeason = forceTriggerStage1 || (allowAutoTriggerStage1 && week in midWindowStart..midWindowEnd && week >= midWindowStart + 1)
        if (!state.preventFutureClashes &&
            contract != null &&
            state.stage == 0 &&
            !state.pendingOffseasonStage3 &&
            seasonYear !in state.completedSeasonYears &&
            canTriggerMidSeason
        ) {
            val (topStar, coStars) = resolveTopStarAndCoStars(franchises)
            val updated = state.copy(
                stage = 1,
                activeStage = 1,
                starName = topStar,
                path = null,
                affectedSlot = contract.slotType,
                affectedSponsorName = contract.name,
                coStarNames = coStars,
                triggerSeasonYear = seasonYear,
                stage2DueWeek = 0,
                triggerSponsorUltimatumOnStage2 = false,
                pendingOffseasonStage3 = false,
                lastSummary = "Act I: League top star $topStar taped over ${contract.name}'s official logo on national TV."
            )
            val headline = "THE SNEAKER & SPONSOR REVOLT (ACT I): Top star $topStar covered up ${contract.name}'s official ${contract.slotType.displayName} logo on live TV!"
            return EndorsementWeekEvaluation(updated, leagueSponsors, null, headline)
        }

        return EndorsementWeekEvaluation(state, leagueSponsors)
    }

    fun evaluateOffseasonEntry(state: EndorsementCrisisState): EndorsementCrisisState {
        if (state.pendingOffseasonStage3 && state.activeStage == null) {
            return state.copy(
                stage = 3,
                activeStage = 3,
                lastSummary = "Act III (Offseason): Resolve long-term athlete endorsement governance after ${state.starName}'s revolt."
            )
        }
        return state
    }

    fun resolveChoice(
        state: EndorsementCrisisState,
        choice: EndorsementCrisisPath,
        leagueSponsors: LeagueSponsorsState,
        franchises: List<Franchise>,
        unionAgreement: LaborUnionAgreement,
        fanSentimentState: FanSentimentState,
        seasonYear: Int,
        week: Int,
        regularSeasonWeeks: Int,
        sportType: SportType,
        leagueName: String
    ): EndorsementResolutionOutcome {
        val currentStage = state.activeStage ?: state.stage
        if (currentStage != choice.stageNumber || currentStage !in 1..3) {
            return EndorsementResolutionOutcome(
                success = false,
                updatedState = state,
                updatedSponsorsState = leagueSponsors,
                updatedFranchises = franchises,
                updatedUnion = unionAgreement,
                updatedFanSentiment = fanSentimentState,
                headline = "No active Sneaker & Sponsor Revolt decision for stage ${choice.stageNumber}."
            )
        }

        val slotType = state.affectedSlot ?: eligibleSponsorContract(leagueSponsors)?.slotType ?: LeagueSponsorSlotType.APPAREL
        val sponsorName = state.affectedSponsorName.ifBlank {
            leagueSponsors.getSlot(slotType)?.name ?: "Official Partner"
        }

        return when (choice) {
            EndorsementCrisisPath.FINE_AND_WARN -> {
                val dueWeek = (week + 2).coerceAtMost(regularSeasonWeeks.coerceAtLeast(week + 1))
                val updatedContract = leagueSponsors.getSlot(slotType)?.let { c ->
                    c.copy(
                        stabilityScore = (c.stabilityScore + 8).coerceIn(10, 100),
                        hasMoralityWarning = false,
                        moralityWarningReason = null
                    )
                }
                val updatedSponsors = if (updatedContract != null) {
                    leagueSponsors.withSlot(slotType, updatedContract)
                } else leagueSponsors
                val updatedUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction + STAGE1_FINE_UNION_DELTA).coerceIn(10, 100),
                    strikeRisk = (unionAgreement.strikeRisk + 3).coerceIn(0, 100)
                )
                val updatedFranchises = applyFanSentimentDelta(franchises, STAGE1_FINE_FAN_DELTA)
                val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
                    currentState = fanSentimentState,
                    category = FanDecisionCategory.CRISIS_RULING,
                    decisionTitle = choice.title,
                    decisionSummary = "Fined & warned ${state.starName} over $sponsorName logo cover-up.",
                    casualDelta = STAGE1_FINE_FAN_DELTA,
                    dieHardDelta = STAGE1_FINE_FAN_DELTA,
                    franchiseName = leagueName,
                    cityName = franchises.firstOrNull()?.cityName ?: "Metro",
                    sportType = sportType,
                    seasonYear = seasonYear,
                    weekNumber = week,
                    seedOffset = week + 101
                )
                val nextState = state.copy(
                    stage = 1,
                    activeStage = null,
                    path = choice,
                    stage2DueWeek = dueWeek,
                    triggerSponsorUltimatumOnStage2 = false,
                    lastSummary = "Fined & warned ${state.starName} (-6 Union, -4 Fan); $sponsorName pacified ahead of Week $dueWeek."
                )
                EndorsementResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedSponsorsState = updatedSponsors,
                    updatedFranchises = updatedFranchises,
                    updatedUnion = updatedUnion,
                    updatedFanSentiment = updatedSentiment,
                    headline = "SNEAKER REVOLT ACT I: Commissioner fined & warned ${state.starName} ($STAGE1_FINE_UNION_DELTA Union, $STAGE1_FINE_FAN_DELTA Fan Sentiment); $sponsorName satisfied."
                )
            }

            EndorsementCrisisPath.IGNORE_INCIDENT -> {
                val dueWeek = (week + 2).coerceAtMost(regularSeasonWeeks.coerceAtLeast(week + 1))
                val updatedUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction + STAGE1_IGNORE_UNION_DELTA).coerceIn(10, 100),
                    strikeRisk = (unionAgreement.strikeRisk - 2).coerceIn(0, 100)
                )
                val nextState = state.copy(
                    stage = 1,
                    activeStage = null,
                    path = choice,
                    stage2DueWeek = dueWeek,
                    triggerSponsorUltimatumOnStage2 = true,
                    lastSummary = "Ignored ${state.starName}'s cover-up (+4 Union). Angry $sponsorName Ultimatum scheduled for Week $dueWeek."
                )
                EndorsementResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedSponsorsState = leagueSponsors,
                    updatedFranchises = franchises,
                    updatedUnion = updatedUnion,
                    updatedFanSentiment = fanSentimentState,
                    headline = "SNEAKER REVOLT ACT I: Ignored ${state.starName}'s logo cover-up (+$STAGE1_IGNORE_UNION_DELTA Union); $sponsorName threatens Sponsor Ultimatum in 2 weeks!"
                )
            }

            EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN -> {
                val updatedUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction + STAGE2_GEAR_BAN_UNION_DELTA).coerceIn(10, 100),
                    strikeRisk = (unionAgreement.strikeRisk + 6).coerceIn(0, 100)
                )
                val updatedFranchises = applyFanSentimentDelta(franchises, STAGE2_GEAR_BAN_FAN_DELTA)
                val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
                    currentState = fanSentimentState,
                    category = FanDecisionCategory.CRISIS_RULING,
                    decisionTitle = choice.title,
                    decisionSummary = "Enforced Strict Arena Gear Ban keeping full \$25M $sponsorName payout.",
                    casualDelta = STAGE2_GEAR_BAN_FAN_DELTA,
                    dieHardDelta = STAGE2_GEAR_BAN_FAN_DELTA,
                    franchiseName = leagueName,
                    cityName = franchises.firstOrNull()?.cityName ?: "Metro",
                    sportType = sportType,
                    seasonYear = seasonYear,
                    weekNumber = week,
                    seedOffset = week + 102
                )
                val nextState = state.copy(
                    stage = 2,
                    activeStage = null,
                    path = choice,
                    pendingOffseasonStage3 = true,
                    lastSummary = "Enforced Strict Arena Gear Ban: retained \$${STAGE2_THREAT_MILLIONS}M $sponsorName payout ($STAGE2_GEAR_BAN_UNION_DELTA Union, $STAGE2_GEAR_BAN_FAN_DELTA Fan)."
                )
                EndorsementResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedSponsorsState = leagueSponsors,
                    updatedFranchises = updatedFranchises,
                    updatedUnion = updatedUnion,
                    updatedFanSentiment = updatedSentiment,
                    headline = "SNEAKER REVOLT ACT II: Strict Arena Gear Ban protected full \$${STAGE2_THREAT_MILLIONS}M $sponsorName payout ($STAGE2_GEAR_BAN_UNION_DELTA Union, $STAGE2_GEAR_BAN_FAN_DELTA Fan Sentiment)."
                )
            }

            EndorsementCrisisPath.CARVE_OUT_COMPROMISE -> {
                val nextState = state.copy(
                    stage = 2,
                    activeStage = null,
                    path = choice,
                    pendingOffseasonStage3 = true,
                    lastSummary = "Press-Conference Carve-Out Compromise: conceded \$${STAGE2_COMPROMISE_LOSS_MILLIONS}M sponsor payout; Union and Fans stayed neutral."
                )
                EndorsementResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedSponsorsState = leagueSponsors,
                    updatedFranchises = franchises,
                    updatedUnion = unionAgreement,
                    updatedFanSentiment = fanSentimentState,
                    cashDeltaMillions = -STAGE2_COMPROMISE_LOSS_MILLIONS,
                    headline = "SNEAKER REVOLT ACT II: Press-Conference Carve-Out Compromise cost \$${STAGE2_COMPROMISE_LOSS_MILLIONS}M payout while keeping Union & Fan Sentiment neutral."
                )
            }

            EndorsementCrisisPath.VOID_SPONSOR_EXCLUSIVITY -> {
                val clearedUltimatum = if (leagueSponsors.activeUltimatum?.slotType == slotType) {
                    leagueSponsors.pendingUltimatumQueue.firstOrNull { it.slotType != slotType }
                } else leagueSponsors.activeUltimatum
                val clearedQueue = leagueSponsors.pendingUltimatumQueue.filterNot {
                    it.slotType == slotType || it.id == clearedUltimatum?.id
                }
                val updatedSponsors = leagueSponsors
                    .withSlot(slotType, null)
                    .copy(
                        activeUltimatum = clearedUltimatum,
                        pendingUltimatumQueue = clearedQueue,
                        pendingOffseasonRuleVotes = leagueSponsors.pendingOffseasonRuleVotes.filterNot { it.slotType == slotType },
                        lastSummary = "Voided $sponsorName (${slotType.displayName}) exclusivity during Sneaker & Sponsor Revolt."
                    )
                val updatedFranchises = franchises.map { team ->
                    team.copy(
                        ownership = team.ownership.copy(
                            ownerApproval = (team.ownership.ownerApproval + STAGE2_VOID_OWNER_DELTA).coerceIn(5, 100)
                        )
                    )
                }
                val updatedUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction + STAGE2_VOID_UNION_DELTA).coerceIn(10, 100),
                    strikeRisk = (unionAgreement.strikeRisk - 6).coerceIn(0, 100)
                )
                val nextState = state.copy(
                    stage = 2,
                    activeStage = null,
                    path = choice,
                    pendingOffseasonStage3 = true,
                    lastSummary = "Voided $sponsorName exclusivity deal ($STAGE2_VOID_OWNER_DELTA Owner Approval, +$STAGE2_VOID_UNION_DELTA Union)."
                )
                EndorsementResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedSponsorsState = updatedSponsors,
                    updatedFranchises = updatedFranchises,
                    updatedUnion = updatedUnion,
                    updatedFanSentiment = fanSentimentState,
                    ownerApprovalDelta = STAGE2_VOID_OWNER_DELTA,
                    headline = "SNEAKER REVOLT ACT II: Voided $sponsorName exclusivity deal ($STAGE2_VOID_OWNER_DELTA Owner Approval, +$STAGE2_VOID_UNION_DELTA Union Happiness)!"
                )
            }

            EndorsementCrisisPath.SUPERSTAR_ROYALTY_POOL -> {
                val nextMerchBoost = (state.merchRevenueBoostPct + STAGE3_MERCH_BOOST_PCT).coerceAtLeast(STAGE3_MERCH_BOOST_PCT)
                val nextState = state.copy(
                    stage = 0,
                    activeStage = null,
                    path = choice,
                    pendingOffseasonStage3 = false,
                    completedSeasonYears = state.completedSeasonYears + seasonYear,
                    merchRevenueBoostPct = nextMerchBoost,
                    preventFutureClashes = true,
                    lastSummary = "Funded \$${STAGE3_ROYALTY_COST_MILLIONS}M Superstar Royalty Pool (+${STAGE3_MERCH_BOOST_PCT}% merch revenue & future clashes prevented)."
                )
                EndorsementResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedSponsorsState = leagueSponsors,
                    updatedFranchises = franchises,
                    updatedUnion = unionAgreement,
                    updatedFanSentiment = fanSentimentState,
                    cashDeltaMillions = -STAGE3_ROYALTY_COST_MILLIONS,
                    headline = "SNEAKER REVOLT ACT III: Funded \$${STAGE3_ROYALTY_COST_MILLIONS}M Superstar Royalty Pool (+${STAGE3_MERCH_BOOST_PCT}% future merch revenue, future endorsement clashes prevented)!"
                )
            }

            EndorsementCrisisPath.STRICT_CORPORATE_BYLAWS -> {
                val nextBidBoost = (state.futureSponsorBidsBoostPct + STAGE3_BYLAWS_BID_BOOST_PCT).coerceAtLeast(STAGE3_BYLAWS_BID_BOOST_PCT)
                val newPermanentPenalty = state.permanentUnionHappinessPenalty + STAGE3_BYLAWS_PERMANENT_UNION_PENALTY
                val updatedUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction - STAGE3_BYLAWS_PERMANENT_UNION_PENALTY).coerceIn(10, 100),
                    strikeRisk = (unionAgreement.strikeRisk + 4).coerceIn(0, 100)
                )
                val nextState = state.copy(
                    stage = 0,
                    activeStage = null,
                    path = choice,
                    pendingOffseasonStage3 = false,
                    completedSeasonYears = state.completedSeasonYears + seasonYear,
                    futureSponsorBidsBoostPct = nextBidBoost,
                    permanentUnionHappinessPenalty = newPermanentPenalty,
                    lastSummary = "Locked in Strict Corporate Bylaws (+${STAGE3_BYLAWS_BID_BOOST_PCT}% future sponsor bids, -${STAGE3_BYLAWS_PERMANENT_UNION_PENALTY} permanent Union Happiness)."
                )
                EndorsementResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedSponsorsState = leagueSponsors,
                    updatedFranchises = franchises,
                    updatedUnion = updatedUnion,
                    updatedFanSentiment = fanSentimentState,
                    headline = "SNEAKER REVOLT ACT III: Locked in Strict Corporate Bylaws (+${STAGE3_BYLAWS_BID_BOOST_PCT}% future sponsor bids, -${STAGE3_BYLAWS_PERMANENT_UNION_PENALTY} permanent Union Happiness)!"
                )
            }
        }
    }

    private fun applyFanSentimentDelta(franchises: List<Franchise>, delta: Int): List<Franchise> {
        if (delta == 0) return franchises
        return franchises.map { team ->
            team.copy(
                fanMorale = (team.fanMorale + delta).coerceIn(5, 100),
                fanLoyalty = (team.fanLoyalty + delta).coerceIn(5, 100)
            )
        }
    }
}

// =====================================================================
// STORYLINE B: "THE RSN CABLE COLLAPSE" (3-ACT BRANCHING CRISIS)
// =====================================================================

enum class RsnCrisisPath(
    val title: String,
    val stageNumber: Int,
    val effectSummary: String
) {
    // Stage 1
    BRIDGE_LOAN(
        title = "Pay \$15M League Bridge Loan",
        stageNumber = 1,
        effectSummary = "-\$15M League Cash • +Small Market Owner Approval"
    ),
    REFUSE_AID(
        title = "Refuse Aid",
        stageNumber = 1,
        effectSummary = "\$0 Cash • -Small Market Owner Approval"
    ),

    // Stage 2: RSN Chapter 11 Bankruptcy
    SEIZE_FOR_FREE_LEAGUE_APP(
        title = "Seize Rights for Free League App",
        stageNumber = 2,
        effectSummary = "+12 Fan Sentiment • -\$20M league revenue"
    ),
    SELL_TO_TECH_STREAMER(
        title = "Sell Bundle to Tech Streamer",
        stageNumber = 2,
        effectSummary = "-8 Fan Sentiment • Recovers \$15M"
    ),
    MOVE_TO_FREE_ANTENNA_TV(
        title = "Move to Free Local Antenna TV",
        stageNumber = 2,
        effectSummary = "+6 Fan Sentiment • -\$10M revenue"
    ),

    // Stage 3 (Offseason): The Revenue Hole
    FORCE_BIG_MARKET_REVENUE_SHARING(
        title = "Force Big-Market Revenue Sharing",
        stageNumber = 3,
        effectSummary = "-15 Big Market Owner Approval • Stabilizes Salary Cap"
    ),
    LET_SALARY_CAP_DROP(
        title = "Let Salary Cap Drop",
        stageNumber = 3,
        effectSummary = "-12 Players Union Happiness • Lowers Salary Cap"
    )
}

data class RsnCrisisState(
    val stage: Int = 0, // 0 = idle, 1 = Act I, 2 = Act II (Chapter 11), 3 = Act III (Offseason)
    val affectedTeams: List<String> = emptyList(), // 5 small-market team IDs
    val pathChosen: RsnCrisisPath? = null,
    val affectedTeamNames: List<String> = emptyList(),
    val bigMarketTeams: List<String> = emptyList(),
    val activeStage: Int? = null,
    val triggerSeasonYear: Int = 0,
    val stage2DueWeek: Int = 0,
    val pendingOffseasonStage3: Boolean = false,
    val completedSeasonYears: Set<Int> = emptySet(),
    val annualRevenueAdjustmentMillions: Long = 0L,
    val salaryCapStabilized: Boolean = false,
    val salaryCapDropMillions: Long = 0L,
    val lastSummary: String = "Regional Sports Network carriage remains stable."
) {
    val isModalActive: Boolean
        get() = activeStage != null
}

data class RsnResolutionOutcome(
    val success: Boolean,
    val updatedState: RsnCrisisState,
    val updatedFranchises: List<Franchise>,
    val updatedUnion: LaborUnionAgreement,
    val updatedFanSentiment: FanSentimentState,
    val cashDeltaMillions: Long = 0L,
    val ownerApprovalDelta: Int = 0,
    val headline: String
)

object RsnCrisisEngine {
    const val SMALL_MARKET_TEAM_COUNT = 5
    const val STAGE1_BRIDGE_LOAN_MILLIONS = 15L
    const val STAGE1_SMALL_MARKET_APPROVAL_BOOST = 12
    const val STAGE1_LEAGUE_APPROVAL_BOOST = 4
    const val STAGE1_SMALL_MARKET_APPROVAL_DROP = -14
    const val STAGE1_LEAGUE_APPROVAL_DROP = -6

    const val STAGE2_FREE_APP_FAN_DELTA = 12
    const val STAGE2_FREE_APP_REVENUE_DELTA = -20L
    const val STAGE2_TECH_STREAMER_FAN_DELTA = -8
    const val STAGE2_TECH_STREAMER_REVENUE_DELTA = 15L
    const val STAGE2_ANTENNA_TV_FAN_DELTA = 6
    const val STAGE2_ANTENNA_TV_REVENUE_DELTA = -10L

    const val STAGE3_BIG_MARKET_OWNER_DELTA = -15
    const val STAGE3_LEAGUE_OWNER_DELTA = -6
    const val STAGE3_CAP_DROP_UNION_DELTA = -12
    const val STAGE3_CAP_DROP_MILLIONS = 12L

    fun selectSmallAndBigMarketTeams(
        franchises: List<Franchise>,
        cities: List<MarketCity>
    ): Pair<List<Franchise>, List<Franchise>> {
        if (franchises.isEmpty()) return emptyList<Franchise>() to emptyList()
        val cityById = cities.associateBy { it.id }
        val cityByName = cities.associateBy { it.name.lowercase() }
        val sortedAsc = franchises.sortedWith(
            compareBy<Franchise> { it.normalizedMarketTier }
                .thenBy { team ->
                    val city = cityById[team.cityId] ?: cityByName[team.cityName.lowercase()]
                    city?.populationMillions ?: team.fanBaseMillions
                }
                .thenBy { it.fanBaseMillions }
                .thenBy { it.id }
        )
        val smallCount = SMALL_MARKET_TEAM_COUNT.coerceAtMost(sortedAsc.size)
        val smallTeams = sortedAsc.take(smallCount)
        val smallIds = smallTeams.map { it.id }.toSet()
        val bigTierTeams = franchises.filter { it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_BIG }
        val bigTeams = bigTierTeams.ifEmpty {
            sortedAsc.filterNot { it.id in smallIds }.ifEmpty {
                sortedAsc.takeLast((sortedAsc.size / 2).coerceAtLeast(1))
            }
        }
        return smallTeams to bigTeams
    }

    fun evaluateRegularSeasonWeek(
        state: RsnCrisisState,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        seasonYear: Int,
        week: Int,
        regularSeasonWeeks: Int,
        avoidSameWeekOverlap: Boolean = false,
        forceTriggerStage1: Boolean = false,
        allowAutoTriggerStage1: Boolean = true
    ): Pair<RsnCrisisState, String?> {
        if (state.activeStage != null || franchises.isEmpty()) {
            return state to null
        }

        // Stage 2: RSN Chapter 11 Bankruptcy (2 weeks after Stage 1)
        if (state.stage == 1 && state.triggerSeasonYear == seasonYear && state.stage2DueWeek in 1..week) {
            val updated = state.copy(
                stage = 2,
                activeStage = 2,
                lastSummary = "Act II ('RSN Chapter 11 Bankruptcy'): Regional broadcaster collapsed leaving ${state.affectedTeams.size} small-market teams without TV carriage."
            )
            val headline = "RSN CABLE COLLAPSE (ACT II — CHAPTER 11): Regional network filed Chapter 11 bankruptcy across ${state.affectedTeams.size} small-market clubs!"
            return updated to headline
        }

        // Stage 1: Mid-season payment default on 5 small-market clubs
        val regSpan = regularSeasonWeeks.coerceIn(14, 24)
        val midStart = (regSpan / 3 + 2).coerceAtLeast(6)
        val midEnd = (regSpan - 2).coerceAtLeast(midStart)
        val canTriggerMidSeason = forceTriggerStage1 || (allowAutoTriggerStage1 && !avoidSameWeekOverlap && week in midStart..midEnd)

        if (state.stage == 0 &&
            !state.pendingOffseasonStage3 &&
            seasonYear !in state.completedSeasonYears &&
            canTriggerMidSeason
        ) {
            val (smallTeams, bigTeams) = selectSmallAndBigMarketTeams(franchises, cities)
            val smallIds = smallTeams.map { it.id }
            val smallNames = smallTeams.map { it.teamFullName }
            val bigIds = bigTeams.map { it.id }
            val updated = state.copy(
                stage = 1,
                activeStage = 1,
                affectedTeams = smallIds,
                affectedTeamNames = smallNames,
                bigMarketTeams = bigIds,
                pathChosen = null,
                triggerSeasonYear = seasonYear,
                stage2DueWeek = 0,
                pendingOffseasonStage3 = false,
                annualRevenueAdjustmentMillions = 0L,
                salaryCapStabilized = false,
                salaryCapDropMillions = 0L,
                lastSummary = "Act I: Local RSN missed scheduled payment for ${smallIds.size} small-market teams (${smallNames.joinToString(", ")})."
            )
            val headline = "THE RSN CABLE COLLAPSE (ACT I): Regional cable network missed payments to ${smallIds.size} small-market clubs!"
            return updated to headline
        }

        return state to null
    }

    fun evaluateOffseasonEntry(state: RsnCrisisState): RsnCrisisState {
        if (state.pendingOffseasonStage3 && state.activeStage == null) {
            return state.copy(
                stage = 3,
                activeStage = 3,
                lastSummary = "Act III ('The Revenue Hole'): Decide whether to force Big-Market Revenue Sharing or let the Salary Cap drop."
            )
        }
        return state
    }

    fun resolveChoice(
        state: RsnCrisisState,
        choice: RsnCrisisPath,
        franchises: List<Franchise>,
        unionAgreement: LaborUnionAgreement,
        fanSentimentState: FanSentimentState,
        seasonYear: Int,
        week: Int,
        regularSeasonWeeks: Int,
        sportType: SportType,
        leagueName: String
    ): RsnResolutionOutcome {
        val currentStage = state.activeStage ?: state.stage
        if (currentStage != choice.stageNumber || currentStage !in 1..3) {
            return RsnResolutionOutcome(
                success = false,
                updatedState = state,
                updatedFranchises = franchises,
                updatedUnion = unionAgreement,
                updatedFanSentiment = fanSentimentState,
                headline = "No active RSN Cable Collapse decision for stage ${choice.stageNumber}."
            )
        }

        val smallSet = state.affectedTeams.toSet()
        val bigSet = state.bigMarketTeams.toSet()

        return when (choice) {
            RsnCrisisPath.BRIDGE_LOAN -> {
                val dueWeek = (week + 2).coerceAtMost(regularSeasonWeeks.coerceAtLeast(week + 1))
                val updatedFranchises = franchises.map { team ->
                    if (team.id in smallSet || team.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL) {
                        team.copy(
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval + STAGE1_SMALL_MARKET_APPROVAL_BOOST).coerceIn(5, 100)
                            )
                        )
                    } else team
                }
                val nextState = state.copy(
                    stage = 1,
                    activeStage = null,
                    pathChosen = choice,
                    stage2DueWeek = dueWeek,
                    lastSummary = "Paid \$${STAGE1_BRIDGE_LOAN_MILLIONS}M League Bridge Loan to ${smallSet.size} small-market clubs (+Small Market Owner Approval)."
                )
                RsnResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedFranchises = updatedFranchises,
                    updatedUnion = unionAgreement,
                    updatedFanSentiment = fanSentimentState,
                    cashDeltaMillions = -STAGE1_BRIDGE_LOAN_MILLIONS,
                    ownerApprovalDelta = STAGE1_LEAGUE_APPROVAL_BOOST,
                    headline = "RSN COLLAPSE ACT I: Paid \$${STAGE1_BRIDGE_LOAN_MILLIONS}M League Bridge Loan (+Small Market Owner Approval); Chapter 11 update due Week $dueWeek."
                )
            }

            RsnCrisisPath.REFUSE_AID -> {
                val dueWeek = (week + 2).coerceAtMost(regularSeasonWeeks.coerceAtLeast(week + 1))
                val updatedFranchises = franchises.map { team ->
                    if (team.id in smallSet || team.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL) {
                        team.copy(
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval + STAGE1_SMALL_MARKET_APPROVAL_DROP).coerceIn(5, 100)
                            )
                        )
                    } else team
                }
                val nextState = state.copy(
                    stage = 1,
                    activeStage = null,
                    pathChosen = choice,
                    stage2DueWeek = dueWeek,
                    lastSummary = "Refused bridge aid to ${smallSet.size} small-market clubs (-Small Market Owner Approval)."
                )
                RsnResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedFranchises = updatedFranchises,
                    updatedUnion = unionAgreement,
                    updatedFanSentiment = fanSentimentState,
                    ownerApprovalDelta = STAGE1_LEAGUE_APPROVAL_DROP,
                    headline = "RSN COLLAPSE ACT I: Refused aid to small-market teams (-Small Market Owner Approval); bankruptcy looms Week $dueWeek."
                )
            }

            RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP -> {
                val updatedFranchises = applyFanSentimentDelta(franchises, STAGE2_FREE_APP_FAN_DELTA)
                val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
                    currentState = fanSentimentState,
                    category = FanDecisionCategory.MARKETING_BROADCAST,
                    decisionTitle = choice.title,
                    decisionSummary = "Seized collapsed RSN rights for Free League App (+12 Fan Sentiment, -\$20M league revenue).",
                    casualDelta = STAGE2_FREE_APP_FAN_DELTA,
                    dieHardDelta = STAGE2_FREE_APP_FAN_DELTA,
                    franchiseName = leagueName,
                    cityName = franchises.firstOrNull()?.cityName ?: "Metro",
                    sportType = sportType,
                    seasonYear = seasonYear,
                    weekNumber = week,
                    seedOffset = week + 201
                )
                val nextState = state.copy(
                    stage = 2,
                    activeStage = null,
                    pathChosen = choice,
                    pendingOffseasonStage3 = true,
                    annualRevenueAdjustmentMillions = STAGE2_FREE_APP_REVENUE_DELTA,
                    lastSummary = "RSN Chapter 11: Seized rights for Free League App (+12 Fan Sentiment, -\$20M league revenue)."
                )
                RsnResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedFranchises = updatedFranchises,
                    updatedUnion = unionAgreement,
                    updatedFanSentiment = updatedSentiment,
                    cashDeltaMillions = STAGE2_FREE_APP_REVENUE_DELTA,
                    headline = "RSN CHAPTER 11: Seized RSN rights for Free League App (+12 Fan Sentiment, -\$20M league revenue)!"
                )
            }

            RsnCrisisPath.SELL_TO_TECH_STREAMER -> {
                val updatedFranchises = applyFanSentimentDelta(franchises, STAGE2_TECH_STREAMER_FAN_DELTA)
                val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
                    currentState = fanSentimentState,
                    category = FanDecisionCategory.MARKETING_BROADCAST,
                    decisionTitle = choice.title,
                    decisionSummary = "Sold collapsed RSN bundle to Tech Streamer (-8 Fan Sentiment, +\$15M recovered).",
                    casualDelta = STAGE2_TECH_STREAMER_FAN_DELTA,
                    dieHardDelta = STAGE2_TECH_STREAMER_FAN_DELTA,
                    franchiseName = leagueName,
                    cityName = franchises.firstOrNull()?.cityName ?: "Metro",
                    sportType = sportType,
                    seasonYear = seasonYear,
                    weekNumber = week,
                    seedOffset = week + 202
                )
                val nextState = state.copy(
                    stage = 2,
                    activeStage = null,
                    pathChosen = choice,
                    pendingOffseasonStage3 = true,
                    annualRevenueAdjustmentMillions = STAGE2_TECH_STREAMER_REVENUE_DELTA,
                    lastSummary = "RSN Chapter 11: Sold bundle to Tech Streamer (-8 Fan Sentiment, recovered \$15M)."
                )
                RsnResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedFranchises = updatedFranchises,
                    updatedUnion = unionAgreement,
                    updatedFanSentiment = updatedSentiment,
                    cashDeltaMillions = STAGE2_TECH_STREAMER_REVENUE_DELTA,
                    headline = "RSN CHAPTER 11: Sold regional bundle to Tech Streamer (-8 Fan Sentiment, +\$15M recovered)!"
                )
            }

            RsnCrisisPath.MOVE_TO_FREE_ANTENNA_TV -> {
                val updatedFranchises = applyFanSentimentDelta(franchises, STAGE2_ANTENNA_TV_FAN_DELTA)
                val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
                    currentState = fanSentimentState,
                    category = FanDecisionCategory.MARKETING_BROADCAST,
                    decisionTitle = choice.title,
                    decisionSummary = "Moved collapsed RSN games to Free Local Antenna TV (+6 Fan Sentiment, -\$10M revenue).",
                    casualDelta = STAGE2_ANTENNA_TV_FAN_DELTA,
                    dieHardDelta = STAGE2_ANTENNA_TV_FAN_DELTA,
                    franchiseName = leagueName,
                    cityName = franchises.firstOrNull()?.cityName ?: "Metro",
                    sportType = sportType,
                    seasonYear = seasonYear,
                    weekNumber = week,
                    seedOffset = week + 203
                )
                val nextState = state.copy(
                    stage = 2,
                    activeStage = null,
                    pathChosen = choice,
                    pendingOffseasonStage3 = true,
                    annualRevenueAdjustmentMillions = STAGE2_ANTENNA_TV_REVENUE_DELTA,
                    lastSummary = "RSN Chapter 11: Moved games to Free Local Antenna TV (+6 Fan Sentiment, -\$10M revenue)."
                )
                RsnResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedFranchises = updatedFranchises,
                    updatedUnion = unionAgreement,
                    updatedFanSentiment = updatedSentiment,
                    cashDeltaMillions = STAGE2_ANTENNA_TV_REVENUE_DELTA,
                    headline = "RSN CHAPTER 11: Moved games to Free Local Antenna TV (+6 Fan Sentiment, -\$10M revenue)!"
                )
            }

            RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING -> {
                val updatedFranchises = franchises.map { team ->
                    if (team.id in bigSet || team.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_BIG) {
                        team.copy(
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval + STAGE3_BIG_MARKET_OWNER_DELTA).coerceIn(5, 100)
                            )
                        )
                    } else team
                }
                val nextState = state.copy(
                    stage = 0,
                    activeStage = null,
                    pathChosen = choice,
                    pendingOffseasonStage3 = false,
                    completedSeasonYears = state.completedSeasonYears + seasonYear,
                    salaryCapStabilized = true,
                    salaryCapDropMillions = 0L,
                    lastSummary = "The Revenue Hole: Forced Big-Market Revenue Sharing (-15 Big Market Owner Approval, Salary Cap stabilized)."
                )
                RsnResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedFranchises = updatedFranchises,
                    updatedUnion = unionAgreement,
                    updatedFanSentiment = fanSentimentState,
                    ownerApprovalDelta = STAGE3_LEAGUE_OWNER_DELTA,
                    headline = "THE REVENUE HOLE (ACT III): Forced Big-Market Revenue Sharing ($STAGE3_BIG_MARKET_OWNER_DELTA Big Market Owner Approval, Salary Cap stabilized)!"
                )
            }

            RsnCrisisPath.LET_SALARY_CAP_DROP -> {
                val droppedCap = (unionAgreement.salaryCapMillions - STAGE3_CAP_DROP_MILLIONS).coerceAtLeast(60L)
                val updatedUnion = unionAgreement.copy(
                    salaryCapMillions = droppedCap,
                    unionSatisfaction = (unionAgreement.unionSatisfaction + STAGE3_CAP_DROP_UNION_DELTA).coerceIn(10, 100),
                    strikeRisk = (unionAgreement.strikeRisk + 8).coerceIn(0, 100)
                )
                val nextState = state.copy(
                    stage = 0,
                    activeStage = null,
                    pathChosen = choice,
                    pendingOffseasonStage3 = false,
                    completedSeasonYears = state.completedSeasonYears + seasonYear,
                    salaryCapStabilized = false,
                    salaryCapDropMillions = STAGE3_CAP_DROP_MILLIONS,
                    lastSummary = "The Revenue Hole: Let Salary Cap drop to \$${droppedCap}M ($STAGE3_CAP_DROP_UNION_DELTA Players Union Happiness)."
                )
                RsnResolutionOutcome(
                    success = true,
                    updatedState = nextState,
                    updatedFranchises = franchises,
                    updatedUnion = updatedUnion,
                    updatedFanSentiment = fanSentimentState,
                    headline = "THE REVENUE HOLE (ACT III): Salary Cap dropped -\$${STAGE3_CAP_DROP_MILLIONS}M to \$${droppedCap}M ($STAGE3_CAP_DROP_UNION_DELTA Players Union Happiness)!"
                )
            }
        }
    }

    private fun applyFanSentimentDelta(franchises: List<Franchise>, delta: Int): List<Franchise> {
        if (delta == 0) return franchises
        return franchises.map { team ->
            team.copy(
                fanMorale = (team.fanMorale + delta).coerceIn(5, 100),
                fanLoyalty = (team.fanLoyalty + delta).coerceIn(5, 100)
            )
        }
    }
}
