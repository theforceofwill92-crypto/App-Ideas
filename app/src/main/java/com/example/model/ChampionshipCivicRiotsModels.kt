package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Unified interface implemented by branching crises exposed via `LeagueUiState.activeCrisis`
 * (`retaliation_powder_keg` and `championship_civic_riots`) so callers can inspect `id`, `title`,
 * `stage`, and event-specific fields without breaking existing API contracts.
 */
@Immutable
interface ActiveLeagueCrisis {
    val id: String
    val title: String
    val stage: Int
    val shouldPresentModalNow: Boolean

    // Retaliation Powder Keg fields (defaulted for non-retaliation crises)
    val prevented: Boolean get() = false
    val rematchGameId: String get() = ""
    val rematchWeek: Int get() = 0
    val aggressorTeamId: String get() = ""
    val injuredTeamId: String get() = ""
    val injuredStarId: String get() = ""
    val enforcerPlayerId: String get() = ""
    val brawlBoxScoreNote: String get() = ""
    val tvHypeBoostApplied: Boolean get() = false

    // Championship Civic Riots fields (defaulted for non-riot crises)
    val riotCity: String get() = ""
    val riotCityId: String get() = ""
    val isNeutralSiteHostCity: Boolean get() = false
    val isGame7OrUpset: Boolean get() = false
    val threatenedHostCities: List<String> get() = emptyList()

    // Extended Stadium Netting fields (defaulted for non-netting crises)
    val hazardText: String get() = ""
}

enum class CivicRiotCrisisChoiceId(
    val stage: Int,
    val title: String,
    val effectSummary: String
) {
    ACT1_PLEDGE_10M_RELIEF(
        stage = 1,
        title = "Pledge \$10M League Civic Relief & Condemn Rioters Publicly",
        effectSummary = "-\$10M League Cash • +10 Sponsor Trust • +6 Fan Sentiment -> Stage 2 Mayor's Demand"
    ),
    ACT1_DENY_LIABILITY(
        stage = 1,
        title = "Deny League Liability (\"City Policing Issue, Not Ours\")",
        effectSummary = "Preserves League Cash • -12 Sponsor Trust • -10 Fan Sentiment -> Stage 2 Mayor's Demand"
    ),
    ACT2_COVER_SECURITY_COSTS(
        stage = 2,
        title = "Cover 100% of City Security Costs & Guarantee Future Showcase Game",
        effectSummary = "-\$12M League Cash • Restores Full Host-City Bidding • +8 Big-Market Approval -> Stage 3 Offseason Mandate"
    ),
    ACT2_REFUSE_AND_BLACKLIST(
        stage = 2,
        title = "Refuse Payment & Blacklist City From Hosting League Events for 10 Years",
        effectSummary = "Saves League Cash • 10-Year Neutral-Site & All-Star Blacklist • -15 Fan Sentiment -> Stage 3 Offseason Mandate"
    ),
    ACT3_STRICT_SECURITY_MANDATE(
        stage = 3,
        title = "Mandate Strict Arena Alcohol Cutoffs & Perimeter Fan-Zone Security",
        effectSummary = "Adds 'Strict Finals Crowd & Alcohol Mandate' • -8% Playoff Gate/Concession Rev • +12 Sponsor Trust • -85% Future Riot Odds"
    ),
    ACT3_LOCAL_MUNICIPALITIES(
        stage = 3,
        title = "Leave Security to Local Municipalities",
        effectSummary = "100% Playoff Concession Revenue Retained • -6 Sponsor Trust • Future Riot Odds Unchanged"
    )
}

@Immutable
data class ActiveCivicRiotCrisis(
    override val id: String = ChampionshipCivicRiotsEngine.EVENT_ID,
    override val title: String = ChampionshipCivicRiotsEngine.EVENT_TITLE,
    override val stage: Int = 1,
    override val riotCity: String,
    override val riotCityId: String,
    override val isNeutralSiteHostCity: Boolean = false,
    override val isGame7OrUpset: Boolean = false,
    val championTeamId: String = "",
    val championTeamName: String = "",
    val runnerUpTeamId: String = "",
    val runnerUpTeamName: String = "",
    val finalsSummaryLabel: String = "",
    override val threatenedHostCities: List<String> = emptyList(),
    val pledgedReliefAct1: Boolean = false,
    val hostBlacklistedInAct2: Boolean = false,
    val mayorBillMillions: Long = ChampionshipCivicRiotsEngine.MAYOR_DEMAND_MILLIONS,
    val triggerYear: Int = 2026
) : ActiveLeagueCrisis {
    val riotCityName: String get() = riotCity

    override val shouldPresentModalNow: Boolean
        get() = stage in 1..3
}

@Immutable
data class CivicRiotCrisisState(
    val activeCrisis: ActiveCivicRiotCrisis? = null,
    val futureRiotOddsMultiplier: Double = 1.0,
    val blacklistedHostCitiesUntilYear: Map<String, Int> = emptyMap(),
    val isHostBiddingBoycottActive: Boolean = false,
    val threatenedHostCities: List<String> = emptyList(),
    val strictCrowdMandateEnacted: Boolean = false,
    val triggeredSeasonYears: Set<Int> = emptySet(),
    val resolvedArcCount: Int = 0,
    val lastSummary: String = ""
) {
    fun isCityBlacklisted(cityName: String, cityId: String? = null, currentYear: Int): Boolean {
        val nameKey = cityName.trim().lowercase()
        val idKey = cityId?.trim()?.lowercase().orEmpty()
        val byName = blacklistedHostCitiesUntilYear[nameKey]
        if (byName != null && currentYear < byName) return true
        if (idKey.isNotEmpty()) {
            val byId = blacklistedHostCitiesUntilYear[idKey]
            if (byId != null && currentYear < byId) return true
        }
        return false
    }

    fun activeBlacklistedKeysForYear(currentYear: Int): Set<String> =
        blacklistedHostCitiesUntilYear
            .filterValues { untilYear -> currentYear < untilYear }
            .keys
}

data class CivicRiotTriggerResult(
    val triggered: Boolean,
    val updatedState: CivicRiotCrisisState,
    val headline: String? = null
)

data class CivicRiotResolutionOutcome(
    val success: Boolean,
    val message: String,
    val updatedState: CivicRiotCrisisState,
    val updatedFranchises: List<Franchise>,
    val updatedRuleBook: LeagueRuleBook,
    val updatedAllStarState: AllStarRedesignState,
    val updatedPlayoffSystemState: PlayoffSystemState,
    val cashDeltaMillions: Long = 0L,
    val sponsorTrustDelta: Int = 0,
    val fanSentimentDelta: Int = 0,
    val bigMarketApprovalDelta: Int = 0,
    val playoffConcessionMultiplier: Double = 1.0
)

object ChampionshipCivicRiotsEngine {

    const val EVENT_ID = "championship_civic_riots"
    const val EVENT_TITLE = "Championship Civic Riots"
    const val ACT1_RELIEF_COST_MILLIONS = 10L
    const val ACT2_SECURITY_PAYMENT_MILLIONS = 12L
    const val MAYOR_DEMAND_MILLIONS = 15L
    const val BLACKLIST_DURATION_YEARS = 10
    const val STRICT_FINALS_CROWD_RULE_ID = "rule_strict_finals_crowd_mandate"
    const val STRICT_FINALS_CROWD_RULE_TITLE = "Strict Finals Crowd & Alcohol Mandate"
    const val STRICT_CROWD_PLAYOFF_GATE_MULTIPLIER = 0.92
    const val STRICT_CROWD_FUTURE_ODDS_MULTIPLIER = 0.15 // cuts future riot crisis odds by 85%

    private val defaultProspectiveHostCities = listOf(
        "Las Vegas",
        "Miami",
        "Dallas",
        "Phoenix",
        "Chicago",
        "London",
        "Boston",
        "Denver"
    )

    fun playoffConcessionRevenueMultiplier(ruleBook: LeagueRuleBook): Double =
        if (ruleBook.isRuleEnacted(STRICT_FINALS_CROWD_RULE_ID)) {
            STRICT_CROWD_PLAYOFF_GATE_MULTIPLIER
        } else {
            1.0
        }

    fun isFinalsGame7OrUpset(
        champion: Franchise,
        runnerUp: Franchise,
        finalsMatch: GameMatch?,
        finalsSeries: PlayoffSeriesState?
    ): Boolean {
        if (finalsSeries != null) {
            val totalWinsPlayed = finalsSeries.higherSeedWins + finalsSeries.lowerSeedWins
            if (totalWinsPlayed >= 7 || finalsSeries.game7JackpotTriggered || finalsSeries.gameMatchIds.size >= 7) {
                return true
            }
            if (finalsSeries.winnerTeamId == finalsSeries.lowerSeedId) {
                return true
            }
        }
        if (runnerUp.wins > champion.wins || runnerUp.rosterRating > champion.rosterRating + 1) {
            return true
        }
        if (finalsMatch != null) {
            val margin = kotlin.math.abs(finalsMatch.homeScore - finalsMatch.awayScore)
            if (margin in 1..4) return true
        }
        return false
    }

    fun pickThreatenedHostCities(
        riotCityName: String,
        hostBids: List<SuperBowlHostBid>,
        cities: List<MarketCity>,
        blacklistedKeys: Set<String>
    ): List<String> {
        val excluded = riotCityName.trim().lowercase()
        val orderedCandidates = buildList {
            hostBids.forEach { add(it.cityName) }
            cities.filter { it.tier == MarketTier.TIER_1_MEGA || it.isInternational || it.hasFranchise }
                .forEach { add(it.name) }
            addAll(defaultProspectiveHostCities)
        }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .filter { name ->
                val key = name.lowercase()
                key != excluded && key !in blacklistedKeys
            }
        return orderedCandidates.take(3).ifEmpty {
            listOf("Las Vegas", "Miami", "Dallas").filterNot { it.equals(riotCityName, ignoreCase = true) }.take(3)
        }
    }

    fun evaluatePostChampionshipTrigger(
        state: CivicRiotCrisisState,
        champion: Franchise,
        runnerUp: Franchise,
        finalsMatch: GameMatch?,
        finalsSeries: PlayoffSeriesState?,
        playoffSystemState: PlayoffSystemState,
        cities: List<MarketCity>,
        seasonYear: Int,
        random: Random = Random.Default,
        forceTrigger: Boolean = false,
        preferNeutralSiteHost: Boolean? = null
    ): CivicRiotTriggerResult {
        if (state.activeCrisis != null) {
            return CivicRiotTriggerResult(triggered = false, updatedState = state)
        }
        if (!forceTrigger && seasonYear in state.triggeredSeasonYears) {
            return CivicRiotTriggerResult(triggered = false, updatedState = state)
        }

        val isDramatic = isFinalsGame7OrUpset(champion, runnerUp, finalsMatch, finalsSeries)
        val baseChancePct = if (isDramatic) 72 else 22
        val effectivePct = (baseChancePct * state.futureRiotOddsMultiplier).roundToInt().coerceIn(2, 95)

        if (!forceTrigger && random.nextInt(100) >= effectivePct) {
            return CivicRiotTriggerResult(triggered = false, updatedState = state)
        }

        val isNeutralFormat = playoffSystemState.seriesFormat == PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL
        val hostBid = playoffSystemState.selectedHostBid
        val activeBlacklisted = state.activeBlacklistedKeysForYear(seasonYear)

        val useNeutralCity = when {
            preferNeutralSiteHost == true && hostBid != null -> true
            preferNeutralSiteHost == false -> false
            isNeutralFormat && hostBid != null -> {
                val neutralNotBlacklisted = hostBid.cityName.lowercase() !in activeBlacklisted &&
                    hostBid.cityId.lowercase() !in activeBlacklisted
                neutralNotBlacklisted && (seasonYear % 2 == 0 || runnerUp.cityName.lowercase() in activeBlacklisted)
            }
            else -> false
        }

        val riotCityName: String
        val riotCityId: String
        if (useNeutralCity && hostBid != null) {
            riotCityName = hostBid.cityName
            riotCityId = cities.find { it.name.equals(hostBid.cityName, ignoreCase = true) }?.id ?: hostBid.cityId
        } else {
            riotCityName = runnerUp.cityName
            riotCityId = cities.find { it.name.equals(runnerUp.cityName, ignoreCase = true) }?.id
                ?: runnerUp.cityName.lowercase().replace(" ", "_")
        }

        val threatened = pickThreatenedHostCities(
            riotCityName = riotCityName,
            hostBids = playoffSystemState.hostCityBids,
            cities = cities,
            blacklistedKeys = activeBlacklisted
        )

        val summaryTag = when {
            finalsSeries != null && (finalsSeries.higherSeedWins + finalsSeries.lowerSeedWins >= 7) ->
                "Game 7 Finals (${champion.teamFullName} vs ${runnerUp.teamFullName})"
            isDramatic ->
                "Upset Finals Thriller (${champion.teamFullName} def. ${runnerUp.teamFullName})"
            else ->
                "Championship Finals (${champion.teamFullName} def. ${runnerUp.teamFullName})"
        }

        val crisis = ActiveCivicRiotCrisis(
            id = EVENT_ID,
            title = EVENT_TITLE,
            stage = 1,
            riotCity = riotCityName,
            riotCityId = riotCityId,
            isNeutralSiteHostCity = useNeutralCity,
            isGame7OrUpset = isDramatic,
            championTeamId = champion.id,
            championTeamName = champion.teamFullName,
            runnerUpTeamId = runnerUp.id,
            runnerUpTeamName = runnerUp.teamFullName,
            finalsSummaryLabel = summaryTag,
            threatenedHostCities = threatened,
            mayorBillMillions = MAYOR_DEMAND_MILLIONS,
            triggerYear = seasonYear
        )
        val headline = "CIVIC RIOT CRISIS ($riotCityName): Following $summaryTag, thousands of fans flood downtown $riotCityName in live international chaos!"
        val updatedState = state.copy(
            activeCrisis = crisis,
            triggeredSeasonYears = state.triggeredSeasonYears + seasonYear,
            lastSummary = headline
        )
        return CivicRiotTriggerResult(
            triggered = true,
            updatedState = updatedState,
            headline = headline
        )
    }

    fun resolveChoice(
        state: CivicRiotCrisisState,
        choice: CivicRiotCrisisChoiceId,
        franchises: List<Franchise>,
        ruleBook: LeagueRuleBook,
        allStarState: AllStarRedesignState,
        playoffSystemState: PlayoffSystemState,
        cities: List<MarketCity>,
        sportType: SportType,
        seasonYear: Int
    ): CivicRiotResolutionOutcome {
        val crisis = state.activeCrisis
            ?: return CivicRiotResolutionOutcome(
                success = false,
                message = "No active Championship Civic Riots crisis to resolve.",
                updatedState = state,
                updatedFranchises = franchises,
                updatedRuleBook = ruleBook,
                updatedAllStarState = allStarState,
                updatedPlayoffSystemState = playoffSystemState,
                playoffConcessionMultiplier = playoffConcessionRevenueMultiplier(ruleBook)
            )
        if (choice.stage != crisis.stage) {
            return CivicRiotResolutionOutcome(
                success = false,
                message = "Choice ${choice.title} belongs to Act ${choice.stage}, not Act ${crisis.stage}.",
                updatedState = state,
                updatedFranchises = franchises,
                updatedRuleBook = ruleBook,
                updatedAllStarState = allStarState,
                updatedPlayoffSystemState = playoffSystemState,
                playoffConcessionMultiplier = playoffConcessionRevenueMultiplier(ruleBook)
            )
        }

        return when (choice) {
            CivicRiotCrisisChoiceId.ACT1_PLEDGE_10M_RELIEF -> {
                val updatedFranchises = franchises.map { team ->
                    team.copy(fanMorale = (team.fanMorale + 6).coerceIn(5, 100))
                }
                val threatened = crisis.threatenedHostCities.ifEmpty {
                    pickThreatenedHostCities(
                        riotCityName = crisis.riotCity,
                        hostBids = playoffSystemState.hostCityBids,
                        cities = cities,
                        blacklistedKeys = state.activeBlacklistedKeysForYear(seasonYear)
                    )
                }
                val nextCrisis = crisis.copy(
                    stage = 2,
                    pledgedReliefAct1 = true,
                    threatenedHostCities = threatened
                )
                val summary = "CIVIC RELIEF PLEDGED (\$10M): League condemns rioters in ${crisis.riotCity} (+10 Sponsor Trust, +6 Fan Sentiment). Mayor's \$${MAYOR_DEMAND_MILLIONS}M security bill arrives next."
                CivicRiotResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = nextCrisis,
                        isHostBiddingBoycottActive = true,
                        threatenedHostCities = threatened,
                        lastSummary = summary
                    ),
                    updatedFranchises = updatedFranchises,
                    updatedRuleBook = ruleBook,
                    updatedAllStarState = allStarState,
                    updatedPlayoffSystemState = playoffSystemState,
                    cashDeltaMillions = -ACT1_RELIEF_COST_MILLIONS,
                    sponsorTrustDelta = 10,
                    fanSentimentDelta = 6,
                    playoffConcessionMultiplier = playoffConcessionRevenueMultiplier(ruleBook)
                )
            }

            CivicRiotCrisisChoiceId.ACT1_DENY_LIABILITY -> {
                val updatedFranchises = franchises.map { team ->
                    team.copy(fanMorale = (team.fanMorale - 10).coerceIn(5, 100))
                }
                val threatened = crisis.threatenedHostCities.ifEmpty {
                    pickThreatenedHostCities(
                        riotCityName = crisis.riotCity,
                        hostBids = playoffSystemState.hostCityBids,
                        cities = cities,
                        blacklistedKeys = state.activeBlacklistedKeysForYear(seasonYear)
                    )
                }
                val nextCrisis = crisis.copy(
                    stage = 2,
                    pledgedReliefAct1 = false,
                    threatenedHostCities = threatened
                )
                val summary = "LIABILITY DENIED: League cites municipal policing in ${crisis.riotCity} (-12 Sponsor Trust, -10 Fan Sentiment). Mayor retaliates with a \$${MAYOR_DEMAND_MILLIONS}M demand."
                CivicRiotResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = nextCrisis,
                        isHostBiddingBoycottActive = true,
                        threatenedHostCities = threatened,
                        lastSummary = summary
                    ),
                    updatedFranchises = updatedFranchises,
                    updatedRuleBook = ruleBook,
                    updatedAllStarState = allStarState,
                    updatedPlayoffSystemState = playoffSystemState,
                    cashDeltaMillions = 0L,
                    sponsorTrustDelta = -12,
                    fanSentimentDelta = -10,
                    playoffConcessionMultiplier = playoffConcessionRevenueMultiplier(ruleBook)
                )
            }

            CivicRiotCrisisChoiceId.ACT2_COVER_SECURITY_COSTS -> {
                val updatedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
                    franchises = franchises,
                    delta = 0,
                    smallMarketDelta = 0,
                    bigMarketDelta = 8
                )
                val restoredPlayoff = PlayoffSystemEngine.ensureHostBidsForSeason(
                    state = playoffSystemState,
                    seasonYear = (playoffSystemState.hostCityBidSeasonYear).coerceAtLeast(seasonYear),
                    cities = cities,
                    franchises = updatedFranchises,
                    sportType = sportType,
                    blacklistedCities = state.activeBlacklistedKeysForYear(seasonYear)
                )
                val nextCrisis = crisis.copy(
                    stage = 3,
                    hostBlacklistedInAct2 = false
                )
                val summary = "HOST BIDDING RESTORED: League covers 100% of ${crisis.riotCity} security costs (-\$${ACT2_SECURITY_PAYMENT_MILLIONS}M) and guarantees future showcase access (+8 Big-Market Approval)."
                CivicRiotResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = nextCrisis,
                        isHostBiddingBoycottActive = false,
                        threatenedHostCities = emptyList(),
                        lastSummary = summary
                    ),
                    updatedFranchises = updatedFranchises,
                    updatedRuleBook = ruleBook,
                    updatedAllStarState = allStarState,
                    updatedPlayoffSystemState = restoredPlayoff,
                    cashDeltaMillions = -ACT2_SECURITY_PAYMENT_MILLIONS,
                    bigMarketApprovalDelta = 8,
                    playoffConcessionMultiplier = playoffConcessionRevenueMultiplier(ruleBook)
                )
            }

            CivicRiotCrisisChoiceId.ACT2_REFUSE_AND_BLACKLIST -> {
                val updatedFranchises = franchises.map { team ->
                    team.copy(fanMorale = (team.fanMorale - 15).coerceIn(5, 100))
                }
                val expiryYear = seasonYear + BLACKLIST_DURATION_YEARS
                val nextBlacklist = state.blacklistedHostCitiesUntilYear.toMutableMap().apply {
                    put(crisis.riotCity.trim().lowercase(), expiryYear)
                    if (crisis.riotCityId.isNotBlank()) {
                        put(crisis.riotCityId.trim().lowercase(), expiryYear)
                    }
                }
                val updatedState = state.copy(
                    activeCrisis = crisis.copy(
                        stage = 3,
                        hostBlacklistedInAct2 = true
                    ),
                    blacklistedHostCitiesUntilYear = nextBlacklist,
                    isHostBiddingBoycottActive = false,
                    threatenedHostCities = emptyList()
                )
                val activeBlacklisted = updatedState.activeBlacklistedKeysForYear(seasonYear)
                val refreshedPlayoff = PlayoffSystemEngine.ensureHostBidsForSeason(
                    state = playoffSystemState.copy(
                        hostCityBids = playoffSystemState.hostCityBids.filterNot { bid ->
                            updatedState.isCityBlacklisted(bid.cityName, bid.cityId, seasonYear)
                        }
                    ),
                    seasonYear = playoffSystemState.hostCityBidSeasonYear.coerceAtLeast(seasonYear),
                    cities = cities,
                    franchises = updatedFranchises,
                    sportType = sportType,
                    blacklistedCities = activeBlacklisted
                )
                val refreshedAllStar = if (updatedState.isCityBlacklisted(allStarState.hostCityName, allStarState.hostCityId, seasonYear)) {
                    val safeCity = cities.firstOrNull { c ->
                        !updatedState.isCityBlacklisted(c.name, c.id, seasonYear) && (c.hasFranchise || c.tier == MarketTier.TIER_1_MEGA)
                    } ?: cities.firstOrNull { c -> !updatedState.isCityBlacklisted(c.name, c.id, seasonYear) }
                    if (safeCity != null) {
                        allStarState.copy(
                            hostCityId = safeCity.id,
                            hostCityName = safeCity.name,
                            isRedesignedAndPromoted = false
                        )
                    } else allStarState
                } else allStarState

                val summary = "10-YEAR HOST BLACKLIST: Refused \$${MAYOR_DEMAND_MILLIONS}M reimbursement and barred ${crisis.riotCity} from Neutral-Site Championships & All-Star games until $expiryYear (-15 Fan Sentiment)."
                CivicRiotResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = updatedState.copy(lastSummary = summary),
                    updatedFranchises = updatedFranchises,
                    updatedRuleBook = ruleBook,
                    updatedAllStarState = refreshedAllStar,
                    updatedPlayoffSystemState = refreshedPlayoff,
                    cashDeltaMillions = 0L,
                    fanSentimentDelta = -15,
                    playoffConcessionMultiplier = playoffConcessionRevenueMultiplier(ruleBook)
                )
            }

            CivicRiotCrisisChoiceId.ACT3_STRICT_SECURITY_MANDATE -> {
                val newRule = LeagueRule(
                    id = STRICT_FINALS_CROWD_RULE_ID,
                    name = STRICT_FINALS_CROWD_RULE_TITLE,
                    category = RuleCategory.INTEGRITY_CONDUCT,
                    summary = "Strict arena alcohol cutoffs & perimeter fan-zone security checkpoints across all postseason series (-8% playoff gate/concession rev, +12 Sponsor Trust).",
                    isEnacted = true,
                    parityImpact = 0,
                    scoringTempoModifier = 0,
                    integrityImpact = 12,
                    fanAppealModifier = -3,
                    smallMarketBenefitRating = 2,
                    description = "Passed in response to Championship Civic Riots in ${crisis.riotCity}. Cuts future post-Finals civic riot probability by 85%.",
                    enactedEffect = "Strict Arena Alcohol Cutoffs + Perimeter Fan-Zone Security (-8% Playoff Gate/Concession Rev, -85% Riot Odds).",
                    repealedEffect = "Local municipalities handle outside-arena crowd security.",
                    proPerspective = "Shields broadcast optics and reassures marquee corporate sponsors (+12 Sponsor Trust).",
                    contraPerspective = "Teams lose 8% in playoff gate and concession sales."
                )
                val nextRuleBook = ruleBook.copy(
                    rules = ruleBook.rules.filterNot { it.id == STRICT_FINALS_CROWD_RULE_ID } + newRule
                )
                val nextOdds = (state.futureRiotOddsMultiplier * STRICT_CROWD_FUTURE_ODDS_MULTIPLIER).coerceIn(0.02, 1.0)
                val summary = "FINALS SECURITY MANDATE PASSED: '$STRICT_FINALS_CROWD_RULE_TITLE' enacted (-8% playoff gate/concession revenue, +12 Sponsor Trust, -85% future riot odds)."
                CivicRiotResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = null,
                        futureRiotOddsMultiplier = nextOdds,
                        strictCrowdMandateEnacted = true,
                        resolvedArcCount = state.resolvedArcCount + 1,
                        lastSummary = summary
                    ),
                    updatedFranchises = franchises,
                    updatedRuleBook = nextRuleBook,
                    updatedAllStarState = allStarState,
                    updatedPlayoffSystemState = playoffSystemState,
                    sponsorTrustDelta = 12,
                    playoffConcessionMultiplier = STRICT_CROWD_PLAYOFF_GATE_MULTIPLIER
                )
            }

            CivicRiotCrisisChoiceId.ACT3_LOCAL_MUNICIPALITIES -> {
                val nextRuleBook = ruleBook.copy(
                    rules = ruleBook.rules.filterNot { it.id == STRICT_FINALS_CROWD_RULE_ID }
                )
                val summary = "LOCAL POLICING STATUS QUO: Playoff concession revenue stays at 100% (-6 Sponsor Trust, future riot odds unchanged)."
                CivicRiotResolutionOutcome(
                    success = true,
                    message = summary,
                    updatedState = state.copy(
                        activeCrisis = null,
                        strictCrowdMandateEnacted = false,
                        resolvedArcCount = state.resolvedArcCount + 1,
                        lastSummary = summary
                    ),
                    updatedFranchises = franchises,
                    updatedRuleBook = nextRuleBook,
                    updatedAllStarState = allStarState,
                    updatedPlayoffSystemState = playoffSystemState,
                    sponsorTrustDelta = -6,
                    playoffConcessionMultiplier = 1.0
                )
            }
        }
    }
}
