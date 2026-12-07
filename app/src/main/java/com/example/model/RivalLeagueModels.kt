package com.example.model

import com.example.data.InitialLeagueData
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class RivalWatchAction(
    val title: String,
    val badgeTag: String,
    val description: String,
    val cashCostMillions: Long,
    val ownerApprovalDelta: Int,
    val unionSatisfactionDelta: Int,
    val strikeRiskDelta: Int,
    val capitalDrainMillions: Long,
    val hypeDrain: Int,
    val fanbaseDeltaMillions: Double
) {
    COUNTER_PROGRAM(
        title = "Counter-Program",
        badgeTag = "MEDIA BLITZ",
        description = "Launch competing prime-time showcases & bonus pools to starve rival TV windows.",
        cashCostMillions = 12L,
        ownerApprovalDelta = 4,
        unionSatisfactionDelta = 2,
        strikeRiskDelta = -2,
        capitalDrainMillions = 35L,
        hypeDrain = 16,
        fanbaseDeltaMillions = 0.2
    ),
    BLACKLIST_DEFECTORS(
        title = "Blacklist Defectors",
        badgeTag = "HARDLINE BAN",
        description = "Bar breakaway signees from league honors & facilities; thrills hawks, angers the Union.",
        cashCostMillions = 0L,
        ownerApprovalDelta = 7,
        unionSatisfactionDelta = -10,
        strikeRiskDelta = 9,
        capitalDrainMillions = 22L,
        hypeDrain = 18,
        fanbaseDeltaMillions = -0.1
    ),
    PROPOSE_MERGER(
        title = "Propose Merger",
        badgeTag = "BUYOUT PACT",
        description = "Offer a buyout & collective roster re-entry; wins Union peace at Owners' expense.",
        cashCostMillions = 20L,
        ownerApprovalDelta = -6,
        unionSatisfactionDelta = 9,
        strikeRiskDelta = -8,
        capitalDrainMillions = 60L,
        hypeDrain = 24,
        fanbaseDeltaMillions = 0.4
    )
}

data class RivalFranchiseCandidate(
    val id: String,
    val cityId: String,
    val cityName: String,
    val nickname: String,
    val colorHex: Long,
    val secondaryColorHex: Long,
    val rosterRating: Int,
    val fanBaseMillions: Double,
    val marketPopulationMillions: Double,
    val stadiumCapacity: Int,
    val arenaName: String,
    val localSponsorRevenueMillions: Long,
    val annualBroadcastContributionMillions: Long,
    val signatureStarName: String,
    val isSelected: Boolean = true
) {
    val teamFullName: String
        get() = "$cityName $nickname"
}

data class RivalAbsorptionNegotiationEvent(
    val id: String,
    val rivalLeagueName: String,
    val sportType: SportType,
    val seasonYear: Int,
    val seasonsSurvived: Int,
    val rivalHypeSnapshot: Int,
    val rivalCapitalSnapshot: Long,
    val candidateTeams: List<RivalFranchiseCandidate>,
    val baseTvBoostMillions: Long = 26L,
    val ownerApprovalHitPerTeam: Int = 5,
    val headline: String,
    val description: String
) {
    val selectedTeams: List<RivalFranchiseCandidate>
        get() = candidateTeams.filter { it.isSelected }

    val selectedCount: Int
        get() = selectedTeams.size

    val canApproveAbsorption: Boolean
        get() = selectedCount in 2..4

    val totalOwnerApprovalHit: Int
        get() = if (selectedCount == 0) 0 else -(4 + (selectedCount * ownerApprovalHitPerTeam))

    val totalPermanentTvBoostMillions: Long
        get() = if (selectedCount == 0) 0L else baseTvBoostMillions + selectedTeams.sumOf { it.annualBroadcastContributionMillions }

    val totalNewFanReachMillions: Double
        get() = ((selectedTeams.sumOf { it.fanBaseMillions }) * 10.0).roundToInt() / 10.0
}

enum class MergerScope(val title: String, val subtitle: String) {
    ALL_TEAMS("All Teams", "Integrate every active rival market into the league"),
    TWO_SEPARATE_CIRCUITS("Two Separate Circuits", "Preserve rival circuit identity alongside incumbents"),
    TOP_4_TEAMS("Top 4 Teams", "Vet and select premier rival clubs only")
}

enum class MergerStructure(val title: String, val subtitle: String) {
    UNIFIED_LEAGUE("Unified League", "Shared rulebook, blended standings & single playoff ladder"),
    SEPARATE_CONFERENCES_TITLE_GAME("Separate Conferences + Title Game", "Keep separate conferences & rules with a joint championship")
}

enum class MergerTerms(val title: String, val subtitle: String, val isHarsh: Boolean) {
    EQUAL_PARTNERS("Equal Partners", "No entry penalty; equal TV share & full voting parity", false),
    HEAVY_EXPANSION_FEE_RECLAIM_DRAFT("Heavy Expansion Fee + Reclaim Draft", "Demand huge cash fee & reclaim poached stars to old clubs", true)
}

enum class HistoricalMergerOutcomeType(
    val title: String,
    val badge: String,
    val headlineSummary: String
) {
    AFL_NFL_EQUAL_MERGER(
        title = "AFL-NFL Equal Merger",
        badge = "OUTCOME 1 • EQUAL MERGER",
        headlineSummary = "Adds all rival teams • +40% TV Revenue • -20 Owner Approval"
    ),
    MLB_DUAL_CIRCUIT_TRUCE(
        title = "MLB Dual-Circuit Truce",
        badge = "OUTCOME 2 • DUAL CIRCUITS",
        headlineSummary = "Separate conferences & rules + Joint Championship • +15 Fan Sentiment"
    ),
    NBA_SELECTIVE_ABSORPTION(
        title = "NBA Selective Absorption",
        badge = "OUTCOME 3 • SELECTIVE ABSORPTION",
        headlineSummary = "Adds top 5 teams • Disperses folded rosters • +10 Owner Approval"
    ),
    NHL_WHA_PREDATORY_ANNEXATION(
        title = "NHL-WHA Predatory Annexation",
        badge = "OUTCOME 4 • PREDATORY ANNEXATION",
        headlineSummary = "Adds top 3 teams for huge fee • Returns poached stars to old teams • -15 Union"
    )
}

data class MergerNegotiationProposal(
    val scope: MergerScope = MergerScope.ALL_TEAMS,
    val structure: MergerStructure = MergerStructure.UNIFIED_LEAGUE,
    val terms: MergerTerms = MergerTerms.EQUAL_PARTNERS
)

data class MergerAiEvaluation(
    val rivalLeverage: Int,
    val willAccept: Boolean,
    val projectedOutcome: HistoricalMergerOutcomeType,
    val rejectionReason: String? = null,
    val stanceHeadline: String
)

data class HistoricalMergerOutcome(
    val success: Boolean,
    val accepted: Boolean,
    val rivalLeverage: Int,
    val outcomeType: HistoricalMergerOutcomeType?,
    val message: String,
    val headline: String,
    val updatedRivalLeague: RivalLeague,
    val addedFranchises: List<Franchise> = emptyList(),
    val updatedExistingFranchises: List<Franchise> = emptyList(),
    val returnedPoachedPlayersToOldTeams: List<String> = emptyList(),
    val dispersedPoolPlayers: List<FreeAgentPlayer> = emptyList(),
    val updatedCities: List<MarketCity> = emptyList(),
    val updatedFreeAgentPool: List<FreeAgentPlayer> = emptyList(),
    val cashDeltaMillions: Long = 0L,
    val tvRevenueMultiplierPct: Int = 0,
    val ownerApprovalDelta: Int = 0,
    val fanSentimentDelta: Int = 0,
    val unionHappinessDelta: Int = 0,
    val strikeRiskDelta: Int = 0,
    val fanbaseDeltaMillions: Double = 0.0,
    val keepSeparateConferencesAndRules: Boolean = false
)

enum class GenerationalPoachWindow(val label: String) {
    PRE_ROOKIE_CONTRACT("Pre-Draft Breakaway Raid"),
    POST_ROOKIE_CONTRACT("Post-Rookie Contract Poach")
}

data class GenerationalRivalPoachAttempt(
    val id: String,
    val prospectOrPlayerId: String,
    val playerName: String,
    val position: String,
    val archetype: String,
    val overallRating: Int,
    val age: Int,
    val mediaHype: Int = 90,
    val window: GenerationalPoachWindow,
    val seasonYear: Int,
    val incumbentFranchiseId: String? = null,
    val incumbentFranchiseName: String? = null,
    val rivalOfferMillions: Long,
    val counterCostMillions: Long,
    val headline: String,
    val description: String
)

data class GenerationalPoachResolutionOutcome(
    val retainedInParentLeague: Boolean,
    val updatedRivalLeague: RivalLeague,
    val removedProspectId: String? = null,
    val updatedFranchises: List<Franchise>,
    val updatedFreeAgentPool: List<FreeAgentPlayer>,
    val cashDeltaMillions: Long = 0L,
    val fanSentimentDelta: Int = 0,
    val ownerApprovalDelta: Int = 0,
    val unionSatisfactionDelta: Int = 0,
    val headline: String,
    val defectionMilestone: PlayerCareerMilestone? = null,
    val retainedTeamId: String? = null,
    val retainedPlayerId: String? = null
)

enum class FlightRiskTriggerSource(val label: String, val badgeTag: String) {
    FINE("Disciplinary Fine", "FINE TRIGGERED"),
    GEAR_BAN("Strict Gear Ban", "GEAR BAN TRIGGERED"),
    SHORT_REST_FLEX("Short-Rest Broadcast Flex", "SHORT-REST FLEX")
}

data class StarFlightRiskAlert(
    val id: String,
    val playerId: String,
    val playerName: String,
    val position: String,
    val overallRating: Int,
    val age: Int,
    val morale: Int,
    val franchiseId: String,
    val franchiseName: String,
    val triggerSource: FlightRiskTriggerSource,
    val triggerSummary: String,
    val rivalOfferMillions: Long,
    val interventionCostMillions: Long,
    val weeksUntilDefection: Int = 1,
    val seasonYear: Int,
    val weekNumber: Int
) {
    val headline: String
        get() = "FLIGHT RISK ALERT: $playerName ($overallRating OVR, $morale Morale)"
}

data class FlightRiskImpactResult(
    val updatedFranchises: List<Franchise>,
    val updatedRivalLeague: RivalLeague,
    val newlyFlaggedAlerts: List<StarFlightRiskAlert>,
    val headlines: List<String>
)

data class FlightRiskInterventionOutcome(
    val success: Boolean,
    val intervened: Boolean,
    val message: String,
    val updatedFranchises: List<Franchise>,
    val updatedRivalLeague: RivalLeague,
    val updatedPlayerCareers: Map<String, PlayerCareerProfile>,
    val cashDeltaMillions: Long = 0L,
    val unionSatisfactionDelta: Int = 0,
    val ownerApprovalDelta: Int = 0,
    val fanSentimentDelta: Int = 0,
    val headline: String
)

data class FlightRiskWeeklyTickOutcome(
    val updatedFranchises: List<Franchise>,
    val updatedRivalLeague: RivalLeague,
    val updatedPlayerCareers: Map<String, PlayerCareerProfile>,
    val defectedPlayers: List<FreeAgentPlayer>,
    val newlyFlaggedAlerts: List<StarFlightRiskAlert> = emptyList(),
    val headlines: List<String>
)

data class RivalLeague(
    val isActive: Boolean = true,
    val name: String = "Apex Rogue Association",
    val capital: Long = 120L,
    val hype: Int = 58,
    val poachedPlayers: List<FreeAgentPlayer> = emptyList(),
    val sportType: SportType = SportType.BASKETBALL,
    val blacklistedPlayerIds: Set<String> = emptySet(),
    val lastPoachedSeasonYear: Int = 0,
    val totalPoachesCount: Int = 0,
    val mergerAttemptsCount: Int = 0,
    val seasonsSurvived: Int = 0,
    val highHypeSeasonsCount: Int = 0,
    val permanentTvRevenueBoostMillions: Long = 0L,
    val hasResolvedAbsorptionEvent: Boolean = false,
    val absorbedTeamNames: List<String> = emptyList(),
    val activeAbsorptionNegotiation: RivalAbsorptionNegotiationEvent? = null,
    val lastMergerOutcomeType: HistoricalMergerOutcomeType? = null,
    val dualCircuitTruceActive: Boolean = false,
    val activeGenerationalPoachAttempt: GenerationalRivalPoachAttempt? = null,
    val resolvedGenerationalPoachIds: Set<String> = emptySet(),
    val activeFlightRiskAlerts: List<StarFlightRiskAlert> = emptyList(),
    val lastOffseasonPoachSummary: String = "Breakaway investors scouting high-rated free agents ahead of offseason.",
    val lastActionFeedback: String = "Monitoring insurgent league capitalization and broadcast buzz.",
    val historyLog: List<String> = emptyList()
) {
    val rivalLeverage: Int
        get() = RivalLeagueEngine.calculateRivalLeverage(capital = capital, hype = hype)

    val threatLevelLabel: String
        get() = when {
            activeAbsorptionNegotiation != null -> "Merger Summit"
            !isActive && lastMergerOutcomeType != null -> lastMergerOutcomeType.title
            !isActive && absorbedTeamNames.isNotEmpty() -> "Absorbed (${absorbedTeamNames.size} Clubs)"
            !isActive -> "Folded / Absorbed"
            capital >= 110L && hype >= 65 -> "Critical Threat"
            capital >= 60L || hype >= 50 -> "Active Challenger"
            else -> "Weakened"
        }

    val threatColorHex: Long
        get() = when {
            activeAbsorptionNegotiation != null -> 0xFFD4AF37
            !isActive -> 0xFF10B981
            capital >= 110L && hype >= 65 -> 0xFFEF4444
            capital >= 60L || hype >= 50 -> 0xFFF59E0B
            else -> 0xFF06B6D4
        }
}

data class RivalPoachResult(
    val updatedRivalLeague: RivalLeague,
    val updatedFreeAgentPool: List<FreeAgentPlayer>,
    val newlyPoachedPlayers: List<FreeAgentPlayer>,
    val returnedPoolPlayers: List<FreeAgentPlayer> = emptyList(),
    val didFoldRivalLeague: Boolean = false,
    val triggeredAbsorptionNegotiation: RivalAbsorptionNegotiationEvent? = null,
    val headline: String? = null
)

data class RivalActionOutcome(
    val success: Boolean,
    val message: String,
    val updatedRivalLeague: RivalLeague,
    val updatedFreeAgentPool: List<FreeAgentPlayer>,
    val cashDeltaMillions: Long = 0L,
    val ownerApprovalDelta: Int = 0,
    val unionSatisfactionDelta: Int = 0,
    val strikeRiskDelta: Int = 0,
    val fanbaseDeltaMillions: Double = 0.0,
    val didFoldRivalLeague: Boolean = false,
    val returnedPlayersCount: Int = 0,
    val headline: String? = null
)

data class RivalAbsorptionOutcome(
    val success: Boolean,
    val absorbed: Boolean,
    val message: String,
    val updatedRivalLeague: RivalLeague,
    val absorbedFranchises: List<Franchise> = emptyList(),
    val updatedCities: List<MarketCity> = emptyList(),
    val updatedFreeAgentPool: List<FreeAgentPlayer> = emptyList(),
    val ownerApprovalDelta: Int = 0,
    val permanentTvBoostMillions: Long = 0L,
    val fanbaseDeltaMillions: Double = 0.0,
    val headline: String = ""
)

object RivalLeagueEngine {

    const val SURVIVAL_MIN_SEASONS_FAST_TRACK = 3
    const val SURVIVAL_STANDARD_SEASONS = 4
    const val HIGH_HYPE_TRIGGER_THRESHOLD = 70
    const val SUSTAINED_HIGH_HYPE_THRESHOLD = 65

    private data class CandidateIdentitySeed(
        val cityId: String,
        val cityName: String,
        val nickname: String,
        val colorHex: Long,
        val secondaryHex: Long,
        val populationMillions: Double,
        val stadiumCapacity: Int,
        val arenaName: String,
        val starName: String
    )

    private val fallbackMarketSeeds = listOf(
        CandidateIdentitySeed("rival_austin", "Austin", "Outlaws", 0xFFD97706L, 0xFF1F2937L, 2.4, 20500, "Lone Star Pavilion", "Darius Cole"),
        CandidateIdentitySeed("rival_louisville", "Louisville", "Thoroughbreds", 0xFF991B1BL, 0xFFFDE68AL, 1.4, 21200, "Bluegrass Garden", "Trey Callahan"),
        CandidateIdentitySeed("rival_st_louis", "St. Louis", "Archers", 0xFF1D4ED8L, 0xFF93C5FDL, 2.8, 20800, "Gateway Forum", "Marcus Holloway"),
        CandidateIdentitySeed("rival_san_diego", "San Diego", "Riptide", 0xFF0891B2L, 0xFFF59E0BL, 3.3, 19800, "Pacific Harbor Dome", "Mateo Cruz"),
        CandidateIdentitySeed("rival_nashville", "Nashville", "Sound", 0xFF7C3AEDL, 0xFFFBBF24L, 2.1, 20200, "Music Row Arena", "Jalen Brooks"),
        CandidateIdentitySeed("rival_montreal", "Montreal", "Royals", 0xFF0F766EL, 0xFFE5E7EBL, 4.2, 21500, "Centre Champlain", "Luc Tremblay"),
        CandidateIdentitySeed("rival_baltimore", "Baltimore", "Clippers", 0xFFEA580CL, 0xFF111827L, 2.8, 20000, "Harborfront Coliseum", "Andre Price"),
        CandidateIdentitySeed("rival_kansas_city", "Kansas City", "Monarchs", 0xFF4F46E5L, 0xFFFCD34DL, 2.2, 19600, "Heartland Center", "Kieran Vance")
    )

    private val rivalNicknames = listOf(
        "Renegades", "Stallions", "Monarchs", "Vanguard", "Centurions", "Voyagers", "Comets", "Corsairs"
    )
    private val rivalColors = listOf(
        0xFFD97706L to 0xFF1E293BL,
        0xFF0891B2L to 0xFFFDE68AL,
        0xFF7C3AEDL to 0xFFF3F4F6L,
        0xFFDC2626L to 0xFFFBBF24L
    )

    fun defaultNameForSport(sportType: SportType): String = when (sportType) {
        SportType.BASKETBALL -> "Continental Hoops Alliance"
        SportType.FOOTBALL -> "North American Blitz League"
        SportType.BASEBALL -> "Continental Diamond League"
        SportType.HOCKEY -> "Northern Breakaway Circuit"
        SportType.SOCCER -> "Atlantic Rebel Super League"
    }

    fun createDefaultRivalLeague(
        sportType: SportType,
        startActive: Boolean = true,
        initialCapital: Long = 120L,
        initialHype: Int = 58
    ): RivalLeague = RivalLeague(
        isActive = startActive,
        name = defaultNameForSport(sportType),
        capital = if (startActive) initialCapital else 0L,
        hype = if (startActive) initialHype else 0,
        poachedPlayers = emptyList(),
        sportType = sportType,
        blacklistedPlayerIds = emptySet(),
        lastPoachedSeasonYear = 0,
        totalPoachesCount = 0,
        mergerAttemptsCount = 0,
        seasonsSurvived = 0,
        highHypeSeasonsCount = 0,
        permanentTvRevenueBoostMillions = 0L,
        hasResolvedAbsorptionEvent = false,
        absorbedTeamNames = emptyList(),
        activeAbsorptionNegotiation = null,
        lastOffseasonPoachSummary = if (startActive) {
            "Breakaway financiers hold \$${initialCapital}M war chest targeting prime free agents."
        } else {
            "No active rival breakaway syndicate threatening the league."
        },
        lastActionFeedback = if (startActive) "Rival Watch desk online." else "Monopoly intact — no rival challenger.",
        historyLog = if (startActive) {
            listOf("Breakaway syndicate '${defaultNameForSport(sportType)}' incorporated with \$${initialCapital}M backing.")
        } else {
            listOf("League launched without an active rival breakaway challenger.")
        }
    )

    fun determineOffseasonPoachTargetCount(capital: Long, hype: Int): Int {
        if (capital <= 0L) return 0
        val compositeThreat = (capital.coerceAtMost(220L) * 0.65) + (hype.coerceIn(0, 100) * 1.1)
        return when {
            compositeThreat >= 140.0 && capital >= 75L -> 3
            compositeThreat >= 92.0 && capital >= 35L -> 2
            else -> 1
        }.coerceIn(1, 3)
    }

    fun isEligibleForAbsorptionNegotiation(
        rivalLeague: RivalLeague,
        seasonsSurvived: Int = rivalLeague.seasonsSurvived,
        hype: Int = rivalLeague.hype,
        highHypeSeasonsCount: Int = rivalLeague.highHypeSeasonsCount
    ): Boolean {
        if (!rivalLeague.isActive || rivalLeague.capital <= 0L) return false
        if (rivalLeague.hasResolvedAbsorptionEvent || rivalLeague.activeAbsorptionNegotiation != null) return false
        if (seasonsSurvived < SURVIVAL_MIN_SEASONS_FAST_TRACK) return false
        if (hype < HIGH_HYPE_TRIGGER_THRESHOLD) return false
        return seasonsSurvived >= SURVIVAL_STANDARD_SEASONS ||
            (seasonsSurvived >= SURVIVAL_MIN_SEASONS_FAST_TRACK && (hype >= 75 || highHypeSeasonsCount >= 2))
    }

    fun buildAbsorptionNegotiationEvent(
        rivalLeague: RivalLeague,
        existingCities: List<MarketCity>,
        seasonYear: Int
    ): RivalAbsorptionNegotiationEvent {
        val occupiedCityNames = existingCities.filter { it.hasFranchise }.map { it.name.lowercase() }.toSet()
        val openRealCities = existingCities
            .filter { !it.hasFranchise && it.name.lowercase() !in occupiedCityNames }
            .sortedByDescending { it.populationMillions }

        val candidates = mutableListOf<RivalFranchiseCandidate>()
        val usedCityNames = occupiedCityNames.toMutableSet()

        openRealCities.take(4).forEachIndexed { idx, city ->
            usedCityNames.add(city.name.lowercase())
            val colorPair = rivalColors[idx % rivalColors.size]
            val nick = rivalNicknames[idx % rivalNicknames.size]
            val starName = rivalLeague.poachedPlayers.getOrNull(idx)?.name
                ?: fallbackMarketSeeds[idx % fallbackMarketSeeds.size].starName
            val tvBonus = (12L + (city.populationMillions * 1.6).roundToLong()).coerceIn(11L, 20L)
            val rating = (86 - idx).coerceIn(80, 88)
            candidates.add(
                RivalFranchiseCandidate(
                    id = "rival_cand_${city.id}_$seasonYear",
                    cityId = city.id,
                    cityName = city.name,
                    nickname = nick,
                    colorHex = colorPair.first,
                    secondaryColorHex = colorPair.second,
                    rosterRating = rating,
                    fanBaseMillions = ((city.populationMillions * 0.42) * 10.0).roundToInt() / 10.0,
                    marketPopulationMillions = city.populationMillions,
                    stadiumCapacity = city.arenaCapacity,
                    arenaName = "${city.name} Union Pavilion",
                    localSponsorRevenueMillions = (city.populationMillions * 5.2).roundToLong().coerceIn(14L, 38L),
                    annualBroadcastContributionMillions = tvBonus,
                    signatureStarName = starName,
                    isSelected = idx < 3 // Default top 3 pre-selected; user can adjust 2..4
                )
            )
        }

        var seedIdx = 0
        while (candidates.size < 4 && seedIdx < fallbackMarketSeeds.size) {
            val seed = fallbackMarketSeeds[seedIdx++]
            if (seed.cityName.lowercase() in usedCityNames) continue
            usedCityNames.add(seed.cityName.lowercase())
            val idx = candidates.size
            val starName = rivalLeague.poachedPlayers.getOrNull(idx)?.name ?: seed.starName
            val tvBonus = (12L + (seed.populationMillions * 1.5).roundToLong()).coerceIn(11L, 19L)
            val rating = (86 - idx).coerceIn(80, 88)
            candidates.add(
                RivalFranchiseCandidate(
                    id = "rival_cand_${seed.cityId}_$seasonYear",
                    cityId = seed.cityId,
                    cityName = seed.cityName,
                    nickname = seed.nickname.replaceFirstChar { it.uppercase() },
                    colorHex = seed.colorHex,
                    secondaryColorHex = seed.secondaryHex,
                    rosterRating = rating,
                    fanBaseMillions = ((seed.populationMillions * 0.42) * 10.0).roundToInt() / 10.0,
                    marketPopulationMillions = seed.populationMillions,
                    stadiumCapacity = seed.stadiumCapacity,
                    arenaName = seed.arenaName,
                    localSponsorRevenueMillions = (seed.populationMillions * 5.2).roundToLong().coerceIn(14L, 36L),
                    annualBroadcastContributionMillions = tvBonus,
                    signatureStarName = starName,
                    isSelected = idx < 3
                )
            )
        }

        return RivalAbsorptionNegotiationEvent(
            id = "rival_absorb_${seasonYear}_${rivalLeague.seasonsSurvived}",
            rivalLeagueName = rivalLeague.name,
            sportType = rivalLeague.sportType,
            seasonYear = seasonYear,
            seasonsSurvived = rivalLeague.seasonsSurvived,
            rivalHypeSnapshot = rivalLeague.hype,
            rivalCapitalSnapshot = rivalLeague.capital,
            candidateTeams = candidates,
            baseTvBoostMillions = 26L,
            ownerApprovalHitPerTeam = 5,
            headline = "HIGH-STAKES MERGER SUMMIT: ${rivalLeague.name} Survived ${rivalLeague.seasonsSurvived} Seasons (${rivalLeague.hype} Hype)!",
            description = "${rivalLeague.name} has cemented major prime-time demand after ${rivalLeague.seasonsSurvived} seasons. Networks are offering a massive permanent national TV escalator if you absorb their top 2–4 franchises—though incumbent owners warn of dilution and governance friction."
        )
    }

    fun processOffseasonPoaching(
        rivalLeague: RivalLeague,
        freeAgentPool: List<FreeAgentPlayer>,
        seasonYear: Int,
        existingCities: List<MarketCity> = emptyList()
    ): RivalPoachResult {
        if (!rivalLeague.isActive || rivalLeague.capital <= 0L) {
            return if (rivalLeague.poachedPlayers.isNotEmpty() || rivalLeague.isActive) {
                val folded = foldRivalLeagueInternal(
                    rivalLeague = rivalLeague,
                    freeAgentPool = freeAgentPool,
                    reasonHeadline = "RIVAL COLLAPSE: ${rivalLeague.name} ran out of capital; ${rivalLeague.poachedPlayers.size} player(s) returned to Free Agency."
                )
                RivalPoachResult(
                    updatedRivalLeague = folded.first,
                    updatedFreeAgentPool = folded.second,
                    newlyPoachedPlayers = emptyList(),
                    returnedPoolPlayers = rivalLeague.poachedPlayers,
                    didFoldRivalLeague = true,
                    headline = folded.first.lastOffseasonPoachSummary
                )
            } else {
                RivalPoachResult(
                    updatedRivalLeague = rivalLeague,
                    updatedFreeAgentPool = freeAgentPool,
                    newlyPoachedPlayers = emptyList()
                )
            }
        }

        if (rivalLeague.lastPoachedSeasonYear >= seasonYear) {
            return RivalPoachResult(
                updatedRivalLeague = rivalLeague,
                updatedFreeAgentPool = freeAgentPool,
                newlyPoachedPlayers = emptyList()
            )
        }

        val targetCount = determineOffseasonPoachTargetCount(rivalLeague.capital, rivalLeague.hype)
        val candidates = freeAgentPool
            .filter { it.id !in rivalLeague.blacklistedPlayerIds }
            .sortedWith(compareByDescending<FreeAgentPlayer> { it.overallRating }.thenByDescending { it.askingSalaryMillions })

        val highRatedFirst = candidates.filter { it.overallRating >= 78 }.ifEmpty { candidates }
        val selected = highRatedFirst.take(targetCount)

        val poachedIds = selected.map { it.id }.toSet()
        val remainingPool = freeAgentPool.filterNot { it.id in poachedIds }
        val signingSpend = selected.sumOf { player ->
            (player.askingSalaryMillions * 1.25).roundToLong().coerceIn(8L, 26L)
        }
        val nextCapital = (rivalLeague.capital - signingSpend).coerceAtLeast(0L)
        val hypeGain = if (selected.isEmpty()) 2 else (selected.size * 5) + if (selected.any { it.overallRating >= 84 }) 4 else 0
        val nextHype = (rivalLeague.hype + hypeGain).coerceIn(10, 100)
        val mergedPoached = (selected + rivalLeague.poachedPlayers).distinctBy { it.id }
        val namesLabel = selected.joinToString(", ") { "${it.name} (${it.overallRating} OVR)" }

        if (nextCapital <= 0L) {
            val collapseMsg = "RIVAL BANKRUPT (Y$seasonYear): ${rivalLeague.name} overextended chasing $namesLabel, hit \$0M capital, and folded — ${mergedPoached.size} player(s) returned to Free Agency!"
            val (foldedRival, restoredPool) = foldRivalLeagueInternal(
                rivalLeague = rivalLeague.copy(
                    capital = 0L,
                    poachedPlayers = mergedPoached,
                    lastPoachedSeasonYear = seasonYear,
                    totalPoachesCount = rivalLeague.totalPoachesCount + selected.size
                ),
                freeAgentPool = remainingPool,
                reasonHeadline = collapseMsg
            )
            return RivalPoachResult(
                updatedRivalLeague = foldedRival,
                updatedFreeAgentPool = restoredPool,
                newlyPoachedPlayers = selected,
                returnedPoolPlayers = mergedPoached,
                didFoldRivalLeague = true,
                headline = collapseMsg
            )
        }

        val nextSeasonsSurvived = rivalLeague.seasonsSurvived + 1
        val nextHighHypeSeasons = if (nextHype >= SUSTAINED_HIGH_HYPE_THRESHOLD) {
            rivalLeague.highHypeSeasonsCount + 1
        } else {
            rivalLeague.highHypeSeasonsCount
        }

        val poachSummary = if (selected.isEmpty()) {
            "Y$seasonYear Off-Season: ${rivalLeague.name} retained stars across season $nextSeasonsSurvived ($nextHype Hype)."
        } else {
            "Y$seasonYear Off-Season: ${rivalLeague.name} poached ${selected.size} star(s): $namesLabel (-\$$signingSpend M Cap)."
        }

        var updatedRival = rivalLeague.copy(
            capital = nextCapital,
            hype = nextHype,
            poachedPlayers = mergedPoached,
            lastPoachedSeasonYear = seasonYear,
            totalPoachesCount = rivalLeague.totalPoachesCount + selected.size,
            seasonsSurvived = nextSeasonsSurvived,
            highHypeSeasonsCount = nextHighHypeSeasons,
            lastOffseasonPoachSummary = poachSummary,
            historyLog = (listOf(poachSummary) + rivalLeague.historyLog).take(16)
        )

        var triggeredNegotiation: RivalAbsorptionNegotiationEvent? = null
        if (isEligibleForAbsorptionNegotiation(updatedRival, nextSeasonsSurvived, nextHype, nextHighHypeSeasons)) {
            val event = buildAbsorptionNegotiationEvent(
                rivalLeague = updatedRival,
                existingCities = existingCities,
                seasonYear = seasonYear
            )
            triggeredNegotiation = event
            updatedRival = updatedRival.copy(
                activeAbsorptionNegotiation = event,
                lastActionFeedback = event.headline,
                historyLog = (listOf(event.headline) + updatedRival.historyLog).take(16)
            )
        }

        return RivalPoachResult(
            updatedRivalLeague = updatedRival,
            updatedFreeAgentPool = remainingPool,
            newlyPoachedPlayers = selected,
            didFoldRivalLeague = false,
            triggeredAbsorptionNegotiation = triggeredNegotiation,
            headline = triggeredNegotiation?.headline ?: if (selected.isNotEmpty()) "RIVAL POACH ALERT: $poachSummary" else null
        )
    }

    fun toggleAbsorptionCandidate(
        rivalLeague: RivalLeague,
        candidateId: String
    ): RivalLeague {
        val event = rivalLeague.activeAbsorptionNegotiation ?: return rivalLeague
        val currentSelectedCount = event.selectedCount
        val target = event.candidateTeams.find { it.id == candidateId } ?: return rivalLeague
        // Enforce 2..4 range smoothly
        if (target.isSelected && currentSelectedCount <= 2) return rivalLeague
        if (!target.isSelected && currentSelectedCount >= 4) return rivalLeague

        val updatedCandidates = event.candidateTeams.map { cand ->
            if (cand.id == candidateId) cand.copy(isSelected = !cand.isSelected) else cand
        }
        return rivalLeague.copy(
            activeAbsorptionNegotiation = event.copy(candidateTeams = updatedCandidates)
        )
    }

    fun resolveAbsorptionNegotiation(
        rivalLeague: RivalLeague,
        existingFranchises: List<Franchise>,
        existingCities: List<MarketCity>,
        ruleBook: LeagueRuleBook,
        freeAgentPool: List<FreeAgentPlayer>,
        sportType: SportType,
        seasonYear: Int,
        acceptAbsorption: Boolean
    ): RivalAbsorptionOutcome {
        val event = rivalLeague.activeAbsorptionNegotiation ?: return RivalAbsorptionOutcome(
            success = false,
            absorbed = false,
            message = "No active rival absorption negotiation event.",
            updatedRivalLeague = rivalLeague
        )

        if (!acceptAbsorption) {
            val headline = "RIVAL PACT REJECTED: ${rivalLeague.name} remains an independent competitor (+3 Owner Approval for exclusivity)."
            val updatedRival = rivalLeague.copy(
                capital = rivalLeague.capital + 15L,
                hype = (rivalLeague.hype + 4).coerceAtMost(100),
                hasResolvedAbsorptionEvent = true,
                activeAbsorptionNegotiation = null,
                lastActionFeedback = headline,
                historyLog = (listOf(headline) + rivalLeague.historyLog).take(16)
            )
            return RivalAbsorptionOutcome(
                success = true,
                absorbed = false,
                message = headline,
                updatedRivalLeague = updatedRival,
                updatedCities = existingCities,
                updatedFreeAgentPool = freeAgentPool,
                ownerApprovalDelta = 3,
                permanentTvBoostMillions = 0L,
                fanbaseDeltaMillions = 0.0,
                headline = headline
            )
        }

        val chosenCandidates = event.selectedTeams
        if (chosenCandidates.size !in 2..4) {
            return RivalAbsorptionOutcome(
                success = false,
                absorbed = false,
                message = "Select between 2 and 4 rival teams to absorb.",
                updatedRivalLeague = rivalLeague
            )
        }

        val tvBoost = event.totalPermanentTvBoostMillions
        val ownerHit = event.totalOwnerApprovalHit
        val fanReachGain = event.totalNewFanReachMillions

        var workingCities = existingCities
        val existingCityIds = existingCities.map { it.id }.toMutableSet()
        val existingCityNames = existingCities.associateBy { it.name.lowercase() }.toMutableMap()
        val existingPoached = rivalLeague.poachedPlayers.toMutableList()
        val createdFranchises = mutableListOf<Franchise>()

        chosenCandidates.forEachIndexed { idx, cand ->
            val matchedCity = existingCityNames[cand.cityName.lowercase()]
            val resolvedCityId = matchedCity?.id ?: cand.cityId
            if (matchedCity != null) {
                workingCities = workingCities.map { city ->
                    if (city.id == matchedCity.id) city.copy(hasFranchise = true) else city
                }
            } else if (resolvedCityId !in existingCityIds) {
                existingCityIds.add(resolvedCityId)
                val isMontreal = cand.cityName.equals("Montreal", ignoreCase = true)
                val newCity = MarketCity(
                    id = resolvedCityId,
                    name = cand.cityName,
                    country = if (isMontreal) "Canada" else "USA",
                    region = if (cand.cityName in setOf("San Diego", "Austin")) "West" else "East",
                    populationMillions = cand.marketPopulationMillions,
                    tier = if (cand.marketPopulationMillions >= 3.0) MarketTier.TIER_1_MEGA else MarketTier.HIGH_GROWTH_SUNBELT,
                    annualGrowthRatePct = 2.4,
                    sportsAppetite = 82,
                    medianIncomeK = 74,
                    isInternational = isMontreal,
                    hasFranchise = true,
                    expansionFeeMillions = 50L,
                    arenaName = cand.arenaName,
                    arenaCapacity = cand.stadiumCapacity
                )
                workingCities = workingCities + newCity
                existingCityNames[cand.cityName.lowercase()] = newCity
            }

            val cityObj = existingCityNames[cand.cityName.lowercase()] ?: workingCities.first()
            val owner = OwnerGovernanceEngine.buildExpansionOwnershipGroup(
                city = cityObj,
                ownershipType = if (idx % 2 == 0) OwnershipType.MEDIA_MOGUL else OwnershipType.TECH_BILLIONAIRE,
                existingFranchises = existingFranchises + createdFranchises
            )
            val (conf, div) = InitialLeagueData.getGeographicAlignment(
                cityName = cand.cityName,
                enabledConferences = ruleBook.enabledConferences,
                enabledDivisions = ruleBook.enabledDivisions
            )
            val teamId = "team_rival_${resolvedCityId}_$seasonYear"
            val generatedRoster = TradeEngine.generateDefaultRosterForFranchise(
                teamId,
                cand.cityName,
                sportType,
                cand.rosterRating
            ).toMutableList()

            // Assign a returning poached star if available onto the absorbed team's roster
            if (existingPoached.isNotEmpty() && generatedRoster.isNotEmpty()) {
                val starFa = existingPoached.removeAt(0)
                val boostedStar = generatedRoster[0].copy(
                    id = "pl_absorbed_${starFa.id}",
                    name = starFa.name,
                    position = starFa.position,
                    overallRating = starFa.overallRating.coerceAtLeast(generatedRoster[0].overallRating),
                    age = starFa.age,
                    salaryMillions = starFa.askingSalaryMillions.coerceIn(6L, 28L),
                    isStarter = true,
                    depthOrder = 0
                )
                generatedRoster[0] = boostedStar
            }

            val (inferredMarketTier, inferredRegion) = TravelFatigueMarketEngine.inferMarketTierAndRegion(
                cityName = cand.cityName,
                conference = conf,
                division = div,
                fanBaseMillions = cand.fanBaseMillions,
                isInternational = cityObj.isInternational,
                marketTierHint = cityObj.tier
            )
            createdFranchises.add(
                Franchise(
                    id = teamId,
                    cityId = resolvedCityId,
                    cityName = cand.cityName,
                    nickname = cand.nickname,
                    colorHex = cand.colorHex,
                    secondaryColorHex = cand.secondaryColorHex,
                    ownership = owner,
                    conference = conf,
                    division = div,
                    rosterRating = cand.rosterRating,
                    fanBaseMillions = cand.fanBaseMillions,
                    fanMorale = 84,
                    fanLoyalty = 80,
                    stadiumCapacity = cand.stadiumCapacity,
                    stadiumAge = 5,
                    stadiumCondition = 91,
                    ticketPrice = 80,
                    annualPayrollMillions = generatedRoster.sumOf { it.salaryMillions }.coerceAtLeast(65L),
                    localSponsorRevenueMillions = cand.localSponsorRevenueMillions,
                    roster = generatedRoster,
                    draftPicks = TradeEngine.generateDefaultDraftPicksForFranchise(
                        teamId,
                        cand.teamFullName,
                        seasonYear
                    ),
                    marketTier = inferredMarketTier,
                    region = inferredRegion,
                    fatigue = 0
                )
            )
        }

        // Return any leftover poached players to Free Agency pool
        val existingPoolIds = freeAgentPool.map { it.id }.toSet()
        val returningFa = existingPoached.filter { it.id !in existingPoolIds }
        val updatedFaPool = (freeAgentPool + returningFa).sortedByDescending { it.overallRating }

        val teamNames = createdFranchises.joinToString(", ") { it.teamFullName }
        val headline = "HISTORIC RIVAL ABSORPTION: Absorbed ${createdFranchises.size} ${rivalLeague.name} clubs ($teamNames)! +\$${tvBoost}M/yr Permanent TV Boost ($ownerHit% Owner Approval)."

        val updatedRival = rivalLeague.copy(
            isActive = false,
            capital = 0L,
            hype = 0,
            poachedPlayers = emptyList(),
            permanentTvRevenueBoostMillions = rivalLeague.permanentTvRevenueBoostMillions + tvBoost,
            hasResolvedAbsorptionEvent = true,
            absorbedTeamNames = rivalLeague.absorbedTeamNames + createdFranchises.map { it.teamFullName },
            activeAbsorptionNegotiation = null,
            lastOffseasonPoachSummary = headline,
            lastActionFeedback = headline,
            historyLog = (listOf(headline) + rivalLeague.historyLog).take(16)
        )

        return RivalAbsorptionOutcome(
            success = true,
            absorbed = true,
            message = headline,
            updatedRivalLeague = updatedRival,
            absorbedFranchises = createdFranchises,
            updatedCities = workingCities,
            updatedFreeAgentPool = updatedFaPool,
            ownerApprovalDelta = ownerHit,
            permanentTvBoostMillions = tvBoost,
            fanbaseDeltaMillions = fanReachGain,
            headline = headline
        )
    }

    fun applyRivalWatchAction(
        rivalLeague: RivalLeague,
        action: RivalWatchAction,
        currentCashMillions: Long,
        freeAgentPool: List<FreeAgentPlayer>
    ): RivalActionOutcome {
        if (!rivalLeague.isActive) {
            return RivalActionOutcome(
                success = false,
                message = "${rivalLeague.name} has already folded and its players have returned.",
                updatedRivalLeague = rivalLeague,
                updatedFreeAgentPool = freeAgentPool
            )
        }
        if (currentCashMillions < action.cashCostMillions) {
            return RivalActionOutcome(
                success = false,
                message = "Need \$${action.cashCostMillions}M Commissioner Cash to execute ${action.title}.",
                updatedRivalLeague = rivalLeague,
                updatedFreeAgentPool = freeAgentPool
            )
        }

        val effectiveCapitalDrain = when (action) {
            RivalWatchAction.PROPOSE_MERGER -> if (rivalLeague.capital <= 50L) rivalLeague.capital else action.capitalDrainMillions
            else -> action.capitalDrainMillions
        }
        val nextCapital = (rivalLeague.capital - effectiveCapitalDrain).coerceAtLeast(0L)
        val nextHype = (rivalLeague.hype - action.hypeDrain).coerceIn(0, 100)
        val updatedBlacklist = if (action == RivalWatchAction.BLACKLIST_DEFECTORS) {
            rivalLeague.blacklistedPlayerIds + rivalLeague.poachedPlayers.map { it.id }
        } else {
            rivalLeague.blacklistedPlayerIds
        }
        val nextMergerAttempts = if (action == RivalWatchAction.PROPOSE_MERGER) {
            rivalLeague.mergerAttemptsCount + 1
        } else {
            rivalLeague.mergerAttemptsCount
        }

        if (nextCapital <= 0L) {
            val returnedCount = rivalLeague.poachedPlayers.size
            val foldHeadline = if (action == RivalWatchAction.PROPOSE_MERGER) {
                "MERGER & FOLD COMPLETE: ${rivalLeague.name} folded into league jurisdiction (\$0M capital left); $returnedCount poached player(s) returned to Free Agency!"
            } else {
                "RIVAL LEAGUE FOLDED: ${action.title} exhausted ${rivalLeague.name}'s capital to \$0M; $returnedCount poached player(s) returned to Free Agency!"
            }
            val (foldedRival, restoredPool) = foldRivalLeagueInternal(
                rivalLeague = rivalLeague.copy(
                    capital = 0L,
                    hype = 0,
                    blacklistedPlayerIds = updatedBlacklist,
                    mergerAttemptsCount = nextMergerAttempts
                ),
                freeAgentPool = freeAgentPool,
                reasonHeadline = foldHeadline
            )
            return RivalActionOutcome(
                success = true,
                message = foldHeadline,
                updatedRivalLeague = foldedRival,
                updatedFreeAgentPool = restoredPool,
                cashDeltaMillions = -action.cashCostMillions,
                ownerApprovalDelta = action.ownerApprovalDelta,
                unionSatisfactionDelta = action.unionSatisfactionDelta,
                strikeRiskDelta = action.strikeRiskDelta,
                fanbaseDeltaMillions = action.fanbaseDeltaMillions,
                didFoldRivalLeague = true,
                returnedPlayersCount = returnedCount,
                headline = foldHeadline
            )
        }

        val actionSummary = "${action.title}: ${rivalLeague.name} capital down \$$effectiveCapitalDrain M to \$$nextCapital M, hype $nextHype/100."
        val updatedRival = rivalLeague.copy(
            capital = nextCapital,
            hype = nextHype,
            blacklistedPlayerIds = updatedBlacklist,
            mergerAttemptsCount = nextMergerAttempts,
            lastActionFeedback = actionSummary,
            historyLog = (listOf(actionSummary) + rivalLeague.historyLog).take(16)
        )
        return RivalActionOutcome(
            success = true,
            message = actionSummary,
            updatedRivalLeague = updatedRival,
            updatedFreeAgentPool = freeAgentPool,
            cashDeltaMillions = -action.cashCostMillions,
            ownerApprovalDelta = action.ownerApprovalDelta,
            unionSatisfactionDelta = action.unionSatisfactionDelta,
            strikeRiskDelta = action.strikeRiskDelta,
            fanbaseDeltaMillions = action.fanbaseDeltaMillions,
            didFoldRivalLeague = false,
            returnedPlayersCount = 0,
            headline = "RIVAL WATCH (${action.badgeTag}): $actionSummary"
        )
    }

    fun calculateRivalLeverage(capital: Long, hype: Int): Int {
        if (capital <= 0L && hype <= 0) return 0
        val capScore = (capital.coerceIn(0L, 180L).toDouble() / 150.0) * 50.0
        val hypeScore = hype.coerceIn(0, 100) * 0.50
        return (capScore + hypeScore).roundToInt().coerceIn(0, 100)
    }

    fun resolveHistoricalOutcomeType(proposal: MergerNegotiationProposal): HistoricalMergerOutcomeType {
        if (proposal.terms == MergerTerms.HEAVY_EXPANSION_FEE_RECLAIM_DRAFT) {
            return HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION
        }
        return when (proposal.scope) {
            MergerScope.TOP_4_TEAMS -> HistoricalMergerOutcomeType.NBA_SELECTIVE_ABSORPTION
            MergerScope.TWO_SEPARATE_CIRCUITS -> HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE
            MergerScope.ALL_TEAMS -> HistoricalMergerOutcomeType.AFL_NFL_EQUAL_MERGER
        }
    }

    fun evaluateMergerProposal(
        rivalLeague: RivalLeague,
        proposal: MergerNegotiationProposal
    ): MergerAiEvaluation {
        val leverage = calculateRivalLeverage(rivalLeague.capital, rivalLeague.hype)
        val projected = resolveHistoricalOutcomeType(proposal)
        val harshBlocked = proposal.terms.isHarsh && leverage > 40
        val selectiveBlocked = !proposal.terms.isHarsh &&
            proposal.scope == MergerScope.TOP_4_TEAMS &&
            leverage > 82

        return when {
            !rivalLeague.isActive -> MergerAiEvaluation(
                rivalLeverage = 0,
                willAccept = false,
                projectedOutcome = projected,
                rejectionReason = "${rivalLeague.name} has already folded or merged.",
                stanceHeadline = "Rival Inactive"
            )
            harshBlocked -> MergerAiEvaluation(
                rivalLeverage = leverage,
                willAccept = false,
                projectedOutcome = projected,
                rejectionReason = "${rivalLeague.name} rejected harsh buyout & reclaim terms (Leverage $leverage/100 > 40 threshold). Drain their capital/hype or switch to Equal Partners.",
                stanceHeadline = "WILL REJECT (Leverage $leverage > 40)"
            )
            selectiveBlocked -> MergerAiEvaluation(
                rivalLeverage = leverage,
                willAccept = false,
                projectedOutcome = projected,
                rejectionReason = "With $leverage/100 leverage (>82), ${rivalLeague.name} refuses to leave partner clubs behind. Offer All Teams or weaken them first.",
                stanceHeadline = "WILL REJECT (Selective Cut at $leverage Lev)"
            )
            else -> MergerAiEvaluation(
                rivalLeverage = leverage,
                willAccept = true,
                projectedOutcome = projected,
                rejectionReason = null,
                stanceHeadline = "WILL ACCEPT (${projected.title})"
            )
        }
    }

    fun executeHistoricalMergerNegotiation(
        rivalLeague: RivalLeague,
        proposal: MergerNegotiationProposal,
        existingFranchises: List<Franchise>,
        existingCities: List<MarketCity>,
        ruleBook: LeagueRuleBook,
        freeAgentPool: List<FreeAgentPlayer>,
        sportType: SportType,
        seasonYear: Int
    ): HistoricalMergerOutcome {
        val evaluation = evaluateMergerProposal(rivalLeague, proposal)
        if (!rivalLeague.isActive) {
            return HistoricalMergerOutcome(
                success = false,
                accepted = false,
                rivalLeverage = 0,
                outcomeType = null,
                message = "${rivalLeague.name} is already inactive.",
                headline = "${rivalLeague.name} is already inactive.",
                updatedRivalLeague = rivalLeague,
                updatedExistingFranchises = existingFranchises,
                updatedCities = existingCities,
                updatedFreeAgentPool = freeAgentPool
            )
        }

        if (!evaluation.willAccept) {
            val rejectMsg = evaluation.rejectionReason
                ?: "${rivalLeague.name} walked away from the merger table."
            val updatedRival = rivalLeague.copy(
                hype = (rivalLeague.hype + 2).coerceAtMost(100),
                mergerAttemptsCount = rivalLeague.mergerAttemptsCount + 1,
                lastActionFeedback = rejectMsg,
                historyLog = (listOf("MERGER REJECTED: $rejectMsg") + rivalLeague.historyLog).take(16)
            )
            return HistoricalMergerOutcome(
                success = true,
                accepted = false,
                rivalLeverage = evaluation.rivalLeverage,
                outcomeType = evaluation.projectedOutcome,
                message = rejectMsg,
                headline = "MERGER TALKS STALLED: $rejectMsg",
                updatedRivalLeague = updatedRival,
                updatedExistingFranchises = existingFranchises,
                updatedCities = existingCities,
                updatedFreeAgentPool = freeAgentPool
            )
        }

        val outcomeType = evaluation.projectedOutcome
        val teamCountToAdd = when (outcomeType) {
            HistoricalMergerOutcomeType.AFL_NFL_EQUAL_MERGER -> 6
            HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE -> 4
            HistoricalMergerOutcomeType.NBA_SELECTIVE_ABSORPTION -> 5
            HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION -> 3
        }

        val occupiedNames = existingFranchises.map { it.cityName.lowercase() }.toMutableSet()
        val openCities = existingCities
            .filter { !it.hasFranchise && it.name.lowercase() !in occupiedNames }
            .sortedByDescending { it.populationMillions }

        val candidates = mutableListOf<RivalFranchiseCandidate>()
        openCities.take(teamCountToAdd).forEachIndexed { idx, city ->
            occupiedNames.add(city.name.lowercase())
            val colorPair = rivalColors[idx % rivalColors.size]
            val nick = rivalNicknames[idx % rivalNicknames.size]
            val starName = rivalLeague.poachedPlayers.getOrNull(idx)?.name
                ?: fallbackMarketSeeds[idx % fallbackMarketSeeds.size].starName
            candidates.add(
                RivalFranchiseCandidate(
                    id = "rival_merger_${city.id}_$seasonYear",
                    cityId = city.id,
                    cityName = city.name,
                    nickname = nick,
                    colorHex = colorPair.first,
                    secondaryColorHex = colorPair.second,
                    rosterRating = (86 - (idx % 5)).coerceIn(79, 88),
                    fanBaseMillions = ((city.populationMillions * 0.40) * 10.0).roundToInt() / 10.0,
                    marketPopulationMillions = city.populationMillions,
                    stadiumCapacity = city.arenaCapacity,
                    arenaName = "${city.name} Union Arena",
                    localSponsorRevenueMillions = (city.populationMillions * 4.8).roundToLong().coerceIn(14L, 36L),
                    annualBroadcastContributionMillions = (12L + (city.populationMillions * 1.4).roundToLong()).coerceIn(10L, 20L),
                    signatureStarName = starName,
                    isSelected = true
                )
            )
        }

        var seedIdx = 0
        while (candidates.size < teamCountToAdd && seedIdx < fallbackMarketSeeds.size) {
            val seed = fallbackMarketSeeds[seedIdx++]
            if (seed.cityName.lowercase() in occupiedNames) continue
            occupiedNames.add(seed.cityName.lowercase())
            val idx = candidates.size
            candidates.add(
                RivalFranchiseCandidate(
                    id = "rival_merger_${seed.cityId}_$seasonYear",
                    cityId = seed.cityId,
                    cityName = seed.cityName,
                    nickname = seed.nickname,
                    colorHex = seed.colorHex,
                    secondaryColorHex = seed.secondaryHex,
                    rosterRating = (85 - (idx % 5)).coerceIn(78, 87),
                    fanBaseMillions = ((seed.populationMillions * 0.40) * 10.0).roundToInt() / 10.0,
                    marketPopulationMillions = seed.populationMillions,
                    stadiumCapacity = seed.stadiumCapacity,
                    arenaName = seed.arenaName,
                    localSponsorRevenueMillions = (seed.populationMillions * 4.8).roundToLong().coerceIn(14L, 34L),
                    annualBroadcastContributionMillions = (11L + (seed.populationMillions * 1.4).roundToLong()).coerceIn(10L, 19L),
                    signatureStarName = rivalLeague.poachedPlayers.getOrNull(idx)?.name ?: seed.starName,
                    isSelected = true
                )
            )
        }

        // Handle poached stars and dispersal rosters per historical outcome
        var workingExistingFranchises = existingFranchises
        val returnedToOldTeamLogs = mutableListOf<String>()
        val remainingPoached = rivalLeague.poachedPlayers.toMutableList()
        val dispersedPlayers = mutableListOf<FreeAgentPlayer>()

        if (outcomeType == HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION) {
            // Return poached stars directly back to their old clubs' rosters (or FA pool if old club absent)
            val unmatchedPool = mutableListOf<FreeAgentPlayer>()
            remainingPoached.forEach { star ->
                val targetIndex = workingExistingFranchises.indexOfFirst { f ->
                    f.teamFullName.equals(star.formerFranchiseName, ignoreCase = true) ||
                        star.formerFranchiseName.contains(f.cityName, ignoreCase = true) ||
                        star.formerFranchiseName.contains(f.nickname, ignoreCase = true)
                }.let { found ->
                    if (found >= 0) found else if (workingExistingFranchises.isNotEmpty()) 0 else -1
                }
                if (targetIndex >= 0) {
                    val targetTeam = workingExistingFranchises[targetIndex]
                    val reclaimedRosterPlayer = RosterPlayer(
                        id = "reclaim_${star.id}_$seasonYear",
                        name = star.name,
                        franchiseId = targetTeam.id,
                        position = star.position,
                        overallRating = star.overallRating,
                        age = star.age,
                        salaryMillions = star.askingSalaryMillions.coerceIn(5L, 42L),
                        contractYearsRemaining = star.preferredYears.coerceIn(1, 5),
                        archetype = star.archetype,
                        depthOrder = 0,
                        isStarter = true
                    )
                    val updatedRoster = (listOf(reclaimedRosterPlayer) + targetTeam.roster.filterNot { it.name == star.name })
                        .mapIndexed { i, p -> p.copy(depthOrder = i, isStarter = i < 5) }
                    val updatedTeam = targetTeam.copy(
                        roster = updatedRoster,
                        rosterRating = maxOf(targetTeam.rosterRating, star.overallRating.coerceAtMost(92)),
                        annualPayrollMillions = (targetTeam.annualPayrollMillions + reclaimedRosterPlayer.salaryMillions).coerceAtLeast(50L)
                    )
                    workingExistingFranchises = workingExistingFranchises.toMutableList().apply {
                        set(targetIndex, updatedTeam)
                    }
                    returnedToOldTeamLogs.add("${star.name} -> ${targetTeam.teamFullName}")
                } else {
                    unmatchedPool.add(star)
                }
            }
            remainingPoached.clear()
            remainingPoached.addAll(unmatchedPool)
        } else if (outcomeType == HistoricalMergerOutcomeType.NBA_SELECTIVE_ABSORPTION) {
            // Dispersal draft pool from the folded rival franchises (2-3 folded teams -> 3 dispersed veterans)
            val dispersalSeeds = listOf(
                Triple("Jaxon Pierce", "SF", 83),
                Triple("Nolan Barrett", "PG", 81),
                Triple("Devonte King", "C", 80)
            )
            dispersalSeeds.forEachIndexed { idx, (name, pos, ovr) ->
                val dispersalId = "dispersal_${seasonYear}_$idx"
                if (freeAgentPool.none { it.id == dispersalId }) {
                    dispersedPlayers.add(
                        FreeAgentPlayer(
                            id = dispersalId,
                            name = name,
                            position = pos,
                            overallRating = ovr,
                            age = 26 + idx,
                            archetype = "Dispersal Draft Veteran",
                            experienceYears = 5 + idx,
                            askingSalaryMillions = (12L - idx * 2L).coerceAtLeast(6L),
                            preferredYears = 3,
                            formerFranchiseName = "${rivalLeague.name} Dispersal",
                            bioTag = "Folded Rival Roster Dispersal"
                        )
                    )
                }
            }
        }

        // Materialize added Franchise objects
        var workingCities = existingCities
        val existingCityIds = existingCities.map { it.id }.toMutableSet()
        val existingCityNames = existingCities.associateBy { it.name.lowercase() }.toMutableMap()
        val addedFranchises = mutableListOf<Franchise>()

        candidates.forEachIndexed { idx, cand ->
            val matchedCity = existingCityNames[cand.cityName.lowercase()]
            val resolvedCityId = matchedCity?.id ?: cand.cityId
            if (matchedCity != null) {
                workingCities = workingCities.map { city ->
                    if (city.id == matchedCity.id) city.copy(hasFranchise = true) else city
                }
            } else if (resolvedCityId !in existingCityIds) {
                existingCityIds.add(resolvedCityId)
                val isMontreal = cand.cityName.equals("Montreal", ignoreCase = true)
                val newCity = MarketCity(
                    id = resolvedCityId,
                    name = cand.cityName,
                    country = if (isMontreal) "Canada" else "USA",
                    region = if (cand.cityName in setOf("San Diego", "Austin")) "West" else "East",
                    populationMillions = cand.marketPopulationMillions,
                    tier = if (cand.marketPopulationMillions >= 3.0) MarketTier.TIER_1_MEGA else MarketTier.HIGH_GROWTH_SUNBELT,
                    annualGrowthRatePct = 2.3,
                    sportsAppetite = 82,
                    medianIncomeK = 74,
                    isInternational = isMontreal,
                    hasFranchise = true,
                    expansionFeeMillions = 50L,
                    arenaName = cand.arenaName,
                    arenaCapacity = cand.stadiumCapacity
                )
                workingCities = workingCities + newCity
                existingCityNames[cand.cityName.lowercase()] = newCity
            }

            val cityObj = existingCityNames[cand.cityName.lowercase()] ?: workingCities.first()
            val owner = OwnerGovernanceEngine.buildExpansionOwnershipGroup(
                city = cityObj,
                ownershipType = if (idx % 2 == 0) OwnershipType.MEDIA_MOGUL else OwnershipType.TECH_BILLIONAIRE,
                existingFranchises = workingExistingFranchises + addedFranchises
            )
            val defaultAlign = InitialLeagueData.getGeographicAlignment(
                cityName = cand.cityName,
                enabledConferences = ruleBook.enabledConferences,
                enabledDivisions = ruleBook.enabledDivisions
            )
            // MLB Dual-Circuit Truce places incoming rival clubs into the separate opposing circuit (Western)
            val (conf, div) = if (outcomeType == HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE) {
                val westDiv = ruleBook.enabledDivisions.firstOrNull { it.conference == Conference.WESTERN }
                    ?: Division.PACIFIC
                Conference.WESTERN to westDiv
            } else {
                defaultAlign
            }

            val teamId = "team_merger_${resolvedCityId}_$seasonYear"
            val generatedRoster = TradeEngine.generateDefaultRosterForFranchise(
                teamId,
                cand.cityName,
                sportType,
                cand.rosterRating
            ).toMutableList()

            if (outcomeType != HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION &&
                remainingPoached.isNotEmpty() &&
                generatedRoster.isNotEmpty()
            ) {
                val starFa = remainingPoached.removeAt(0)
                generatedRoster[0] = generatedRoster[0].copy(
                    id = "pl_merged_${starFa.id}",
                    name = starFa.name,
                    position = starFa.position,
                    overallRating = starFa.overallRating.coerceAtLeast(generatedRoster[0].overallRating),
                    age = starFa.age,
                    salaryMillions = starFa.askingSalaryMillions.coerceIn(6L, 28L),
                    isStarter = true,
                    depthOrder = 0
                )
            }

            val (inferredMarketTier, inferredRegion) = TravelFatigueMarketEngine.inferMarketTierAndRegion(
                cityName = cand.cityName,
                conference = conf,
                division = div,
                fanBaseMillions = cand.fanBaseMillions,
                isInternational = cityObj.isInternational,
                marketTierHint = cityObj.tier
            )
            addedFranchises.add(
                Franchise(
                    id = teamId,
                    cityId = resolvedCityId,
                    cityName = cand.cityName,
                    nickname = cand.nickname,
                    colorHex = cand.colorHex,
                    secondaryColorHex = cand.secondaryColorHex,
                    ownership = owner,
                    conference = conf,
                    division = div,
                    rosterRating = cand.rosterRating,
                    fanBaseMillions = cand.fanBaseMillions,
                    fanMorale = 84,
                    fanLoyalty = 80,
                    stadiumCapacity = cand.stadiumCapacity,
                    stadiumAge = 5,
                    stadiumCondition = 90,
                    ticketPrice = 80,
                    annualPayrollMillions = generatedRoster.sumOf { it.salaryMillions }.coerceAtLeast(62L),
                    localSponsorRevenueMillions = cand.localSponsorRevenueMillions,
                    roster = generatedRoster,
                    draftPicks = TradeEngine.generateDefaultDraftPicksForFranchise(
                        teamId,
                        cand.teamFullName,
                        seasonYear
                    ),
                    marketTier = inferredMarketTier,
                    region = inferredRegion,
                    fatigue = 0
                )
            )
        }

        val existingPoolIds = freeAgentPool.map { it.id }.toSet()
        val returningPoolAdditions = (remainingPoached + dispersedPlayers).filter { it.id !in existingPoolIds }
        val updatedFaPool = (freeAgentPool + returningPoolAdditions).sortedByDescending { it.overallRating }

        val cashDelta = if (outcomeType == HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION) 75L else 0L
        val tvMultPct = if (outcomeType == HistoricalMergerOutcomeType.AFL_NFL_EQUAL_MERGER) 40 else 0
        val ownerDelta = when (outcomeType) {
            HistoricalMergerOutcomeType.AFL_NFL_EQUAL_MERGER -> -20
            HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE -> 0
            HistoricalMergerOutcomeType.NBA_SELECTIVE_ABSORPTION -> 10
            HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION -> 5
        }
        val fanSentimentDelta = if (outcomeType == HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE) 15 else 0
        val unionDelta = if (outcomeType == HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION) -15 else 0
        val strikeDelta = if (outcomeType == HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION) 8 else -4
        val fanbaseDelta = ((addedFranchises.sumOf { it.fanBaseMillions }) * 10.0).roundToInt() / 10.0

        val headline = when (outcomeType) {
            HistoricalMergerOutcomeType.AFL_NFL_EQUAL_MERGER ->
                "AFL-NFL EQUAL MERGER: Added all ${addedFranchises.size} ${rivalLeague.name} clubs! +40% TV Revenue locked, -20% Owner Approval."
            HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE ->
                "MLB DUAL-CIRCUIT TRUCE: Preserved separate conferences & circuit rules with a Joint Championship (+${addedFranchises.size} circuit clubs, +15 Fan Sentiment)!"
            HistoricalMergerOutcomeType.NBA_SELECTIVE_ABSORPTION ->
                "NBA SELECTIVE ABSORPTION: Added top ${addedFranchises.size} rival clubs & dispersed ${dispersedPlayers.size} folded-roster stars to Free Agency (+10% Owner Approval)!"
            HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION ->
                "NHL-WHA PREDATORY ANNEXATION: Annexed top ${addedFranchises.size} clubs for +\$${cashDelta}M fee, reclaimed ${returnedToOldTeamLogs.size} star(s) to old teams (-15% Union Happiness)!"
        }

        val updatedRival = rivalLeague.copy(
            isActive = false,
            capital = 0L,
            hype = 0,
            poachedPlayers = emptyList(),
            mergerAttemptsCount = rivalLeague.mergerAttemptsCount + 1,
            hasResolvedAbsorptionEvent = true,
            absorbedTeamNames = rivalLeague.absorbedTeamNames + addedFranchises.map { it.teamFullName },
            activeAbsorptionNegotiation = null,
            lastMergerOutcomeType = outcomeType,
            dualCircuitTruceActive = outcomeType == HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE,
            activeFlightRiskAlerts = emptyList(),
            lastOffseasonPoachSummary = headline,
            lastActionFeedback = headline,
            historyLog = (listOf(headline) + rivalLeague.historyLog).take(16)
        )

        return HistoricalMergerOutcome(
            success = true,
            accepted = true,
            rivalLeverage = evaluation.rivalLeverage,
            outcomeType = outcomeType,
            message = headline,
            headline = headline,
            updatedRivalLeague = updatedRival,
            addedFranchises = addedFranchises,
            updatedExistingFranchises = workingExistingFranchises,
            returnedPoachedPlayersToOldTeams = returnedToOldTeamLogs,
            dispersedPoolPlayers = dispersedPlayers,
            updatedCities = workingCities,
            updatedFreeAgentPool = updatedFaPool,
            cashDeltaMillions = cashDelta,
            tvRevenueMultiplierPct = tvMultPct,
            ownerApprovalDelta = ownerDelta,
            fanSentimentDelta = fanSentimentDelta,
            unionHappinessDelta = unionDelta,
            strikeRiskDelta = strikeDelta,
            fanbaseDeltaMillions = fanbaseDelta,
            keepSeparateConferencesAndRules = outcomeType == HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE
        )
    }

    private fun foldRivalLeagueInternal(
        rivalLeague: RivalLeague,
        freeAgentPool: List<FreeAgentPlayer>,
        reasonHeadline: String
    ): Pair<RivalLeague, List<FreeAgentPlayer>> {
        val existingIds = freeAgentPool.map { it.id }.toSet()
        val returningPlayers = rivalLeague.poachedPlayers.filter { it.id !in existingIds }
        val restoredPool = (freeAgentPool + returningPlayers).sortedByDescending { it.overallRating }
        val foldedRival = rivalLeague.copy(
            isActive = false,
            capital = 0L,
            hype = 0,
            poachedPlayers = emptyList(),
            activeAbsorptionNegotiation = null,
            activeGenerationalPoachAttempt = null,
            activeFlightRiskAlerts = emptyList(),
            lastOffseasonPoachSummary = reasonHeadline,
            lastActionFeedback = reasonHeadline,
            historyLog = (listOf(reasonHeadline) + rivalLeague.historyLog).take(16)
        )
        return foldedRival to restoredPool
    }

    fun evaluateGenerationalPoachPreDraft(
        rivalLeague: RivalLeague,
        prospects: List<RookieProspect>,
        seasonYear: Int
    ): GenerationalRivalPoachAttempt? {
        if (!rivalLeague.isActive || rivalLeague.capital < 15L) return null
        if (rivalLeague.activeGenerationalPoachAttempt != null) return rivalLeague.activeGenerationalPoachAttempt
        val wonderkid = prospects.firstOrNull {
            it.isGenerational && "${it.id}_pre" !in rivalLeague.resolvedGenerationalPoachIds
        } ?: return null

        val rivalOffer = (28L + (rivalLeague.hype / 6)).coerceIn(28L, 46L)
        val counterCost = (12L + (rivalLeague.hype / 12)).coerceIn(12L, 20L)
        return GenerationalRivalPoachAttempt(
            id = "gen_poach_pre_${wonderkid.id}_$seasonYear",
            prospectOrPlayerId = wonderkid.id,
            playerName = wonderkid.name,
            position = wonderkid.position,
            archetype = wonderkid.archetype,
            overallRating = wonderkid.overallRating,
            age = wonderkid.age,
            mediaHype = wonderkid.mediaHype,
            window = GenerationalPoachWindow.PRE_ROOKIE_CONTRACT,
            seasonYear = seasonYear,
            incumbentFranchiseId = null,
            incumbentFranchiseName = null,
            rivalOfferMillions = rivalOffer,
            counterCostMillions = counterCost,
            headline = "${rivalLeague.name} Targets ${wonderkid.name} Before Draft!",
            description = "${rivalLeague.name} wired a \$${rivalOffer}M/yr pre-rookie breakaway contract to generational wonderkid ${wonderkid.name} (${wonderkid.archetype}, ${wonderkid.overallRating} OVR, Hype ${wonderkid.mediaHype}). Approve a \$${counterCost}M Rookie NIL & Guarantee match to keep them in the draft pool, or risk losing them to the rival circuit."
        )
    }

    fun evaluateGenerationalPoachPostRookieContract(
        rivalLeague: RivalLeague,
        franchises: List<Franchise>,
        expiringPlayerIds: List<String>,
        seasonYear: Int
    ): GenerationalRivalPoachAttempt? {
        if (!rivalLeague.isActive || rivalLeague.capital < 15L) return null
        if (rivalLeague.activeGenerationalPoachAttempt != null) return rivalLeague.activeGenerationalPoachAttempt
        if (expiringPlayerIds.isEmpty()) return null
        val expiringSet = expiringPlayerIds.toSet()

        val match = franchises.asSequence()
            .flatMap { team -> team.roster.map { player -> player to team } }
            .firstOrNull { (player, _) ->
                player.id in expiringSet &&
                    player.isGenerational &&
                    "${player.id}_post" !in rivalLeague.resolvedGenerationalPoachIds
            } ?: return null

        val (star, team) = match
        val rivalOffer = (38L + (rivalLeague.hype / 5)).coerceIn(38L, 62L)
        val counterCost = (18L + (star.overallRating - 88).coerceAtLeast(0)).coerceIn(18L, 30L)
        return GenerationalRivalPoachAttempt(
            id = "gen_poach_post_${star.id}_$seasonYear",
            prospectOrPlayerId = star.id,
            playerName = star.name,
            position = star.position,
            archetype = star.archetype,
            overallRating = star.overallRating,
            age = star.age,
            mediaHype = star.mediaHype,
            window = GenerationalPoachWindow.POST_ROOKIE_CONTRACT,
            seasonYear = seasonYear,
            incumbentFranchiseId = team.id,
            incumbentFranchiseName = team.teamFullName,
            rivalOfferMillions = rivalOffer,
            counterCostMillions = counterCost,
            headline = "Rookie Deal Over: ${rivalLeague.name} Swoops For ${star.name}!",
            description = "With ${star.name}'s rookie contract expired, ${rivalLeague.name} tabled a \$${rivalOffer}M/yr supermax offer to pry the ${star.overallRating}-OVR ${star.archetype} from ${team.teamFullName}. Fund a \$${counterCost}M Supermax Retention Exemption or lose a Generational Icon!"
        )
    }

    fun resolveGenerationalPoachAttempt(
        rivalLeague: RivalLeague,
        attempt: GenerationalRivalPoachAttempt,
        matchAndRetain: Boolean,
        franchises: List<Franchise>,
        freeAgentPool: List<FreeAgentPlayer>
    ): GenerationalPoachResolutionOutcome {
        val resolvedKey = when (attempt.window) {
            GenerationalPoachWindow.PRE_ROOKIE_CONTRACT -> "${attempt.prospectOrPlayerId}_pre"
            GenerationalPoachWindow.POST_ROOKIE_CONTRACT -> "${attempt.prospectOrPlayerId}_post"
        }

        if (matchAndRetain) {
            val updatedFranchises = if (attempt.window == GenerationalPoachWindow.POST_ROOKIE_CONTRACT &&
                attempt.incumbentFranchiseId != null
            ) {
                franchises.map { team ->
                    if (team.id != attempt.incumbentFranchiseId) team
                    else {
                        val nextRoster = team.roster.map { p ->
                            if (p.id != attempt.prospectOrPlayerId) p
                            else p.copy(
                                contractYearsRemaining = 5,
                                isRookieContract = false,
                                salaryMillions = maxOf(p.salaryMillions, (attempt.rivalOfferMillions * 0.85).roundToInt().toLong())
                            )
                        }
                        team.copy(
                            roster = nextRoster,
                            annualPayrollMillions = nextRoster.sumOf { it.salaryMillions }
                        )
                    }
                }
            } else {
                franchises
            }

            val nextCapital = (rivalLeague.capital - 10L).coerceAtLeast(5L)
            val nextHype = (rivalLeague.hype - 4).coerceIn(15, 100)
            val msg = if (attempt.window == GenerationalPoachWindow.PRE_ROOKIE_CONTRACT) {
                "RETAINED PROSPECT: Matched ${rivalLeague.name}'s raid with \$${attempt.counterCostMillions}M rookie guarantee—${attempt.playerName} stays in the Draft Pool!"
            } else {
                "SUPERMAX LOCKED: ${attempt.incumbentFranchiseName ?: "Incumbent team"} retained Generational Icon ${attempt.playerName} on a 5-year supermax (-\$${attempt.counterCostMillions}M league subsidy)."
            }
            val updatedRival = rivalLeague.copy(
                capital = nextCapital,
                hype = nextHype,
                activeGenerationalPoachAttempt = null,
                resolvedGenerationalPoachIds = rivalLeague.resolvedGenerationalPoachIds + resolvedKey,
                lastActionFeedback = msg,
                historyLog = (listOf(msg) + rivalLeague.historyLog).take(16)
            )
            return GenerationalPoachResolutionOutcome(
                retainedInParentLeague = true,
                updatedRivalLeague = updatedRival,
                removedProspectId = null,
                updatedFranchises = updatedFranchises,
                updatedFreeAgentPool = freeAgentPool,
                cashDeltaMillions = -attempt.counterCostMillions,
                fanSentimentDelta = +4,
                ownerApprovalDelta = +3,
                unionSatisfactionDelta = +4,
                headline = msg,
                defectionMilestone = null,
                retainedTeamId = attempt.incumbentFranchiseId,
                retainedPlayerId = attempt.prospectOrPlayerId
            )
        }

        // Poach succeeds: move generational star into RivalLeague.poachedPlayers
        val poachedEntry = FreeAgentPlayer(
            id = attempt.prospectOrPlayerId,
            name = attempt.playerName,
            position = attempt.position,
            overallRating = attempt.overallRating,
            age = attempt.age,
            archetype = attempt.archetype,
            experienceYears = if (attempt.window == GenerationalPoachWindow.PRE_ROOKIE_CONTRACT) 0 else 4,
            askingSalaryMillions = attempt.rivalOfferMillions,
            preferredYears = 4,
            formerFranchiseName = attempt.incumbentFranchiseName ?: "Draft Class ${attempt.seasonYear}",
            bioTag = "Generational Breakaway Signing (${attempt.archetype})"
        )
        val updatedFranchises = if (attempt.window == GenerationalPoachWindow.POST_ROOKIE_CONTRACT &&
            attempt.incumbentFranchiseId != null
        ) {
            franchises.map { team ->
                if (team.id != attempt.incumbentFranchiseId) team
                else {
                    val remaining = team.roster.filterNot { it.id == attempt.prospectOrPlayerId }
                        .mapIndexed { idx, rp -> rp.copy(depthOrder = idx, isStarter = idx < 5) }
                    val topAvg = remaining.sortedByDescending { it.overallRating }.take(5).map { it.overallRating }.average()
                    val refreshedOvr = if (topAvg.isNaN()) team.rosterRating else topAvg.roundToInt().coerceIn(68, 96)
                    team.copy(
                        roster = remaining,
                        rosterRating = refreshedOvr,
                        annualPayrollMillions = remaining.sumOf { it.salaryMillions }
                    )
                }
            }
        } else {
            franchises
        }
        val cleanedPool = freeAgentPool.filterNot { it.id == attempt.prospectOrPlayerId }
        val nextRivalCapital = (rivalLeague.capital - 20L).coerceAtLeast(10L)
        val nextRivalHype = (rivalLeague.hype + 15).coerceIn(0, 100)
        val msg = "GENERATIONAL DEFECTION: ${rivalLeague.name} poached ${attempt.playerName} (${attempt.archetype}, ${attempt.overallRating} OVR) on a \$${attempt.rivalOfferMillions}M/yr deal! Rival Hype surges to $nextRivalHype."
        val updatedRival = rivalLeague.copy(
            capital = nextRivalCapital,
            hype = nextRivalHype,
            poachedPlayers = (listOf(poachedEntry) + rivalLeague.poachedPlayers.filterNot { it.id == poachedEntry.id }),
            lastPoachedSeasonYear = attempt.seasonYear,
            totalPoachesCount = rivalLeague.totalPoachesCount + 1,
            activeGenerationalPoachAttempt = null,
            resolvedGenerationalPoachIds = rivalLeague.resolvedGenerationalPoachIds + resolvedKey,
            lastOffseasonPoachSummary = msg,
            lastActionFeedback = msg,
            historyLog = (listOf(msg) + rivalLeague.historyLog).take(16)
        )
        val milestone = PlayerCareerMilestone(
            id = "ms_gen_defect_${attempt.prospectOrPlayerId}_${attempt.seasonYear}",
            year = attempt.seasonYear,
            type = MilestoneType.RIVAL_DEFECTION,
            title = "Signed Generational Breakaway Deal (${rivalLeague.name})",
            detail = "Accepted \$${attempt.rivalOfferMillions}M/yr offer to jump to ${rivalLeague.name} (${attempt.window.label}).",
            teamName = "${rivalLeague.name} Select",
            leagueName = rivalLeague.name
        )
        return GenerationalPoachResolutionOutcome(
            retainedInParentLeague = false,
            updatedRivalLeague = updatedRival,
            removedProspectId = if (attempt.window == GenerationalPoachWindow.PRE_ROOKIE_CONTRACT) attempt.prospectOrPlayerId else null,
            updatedFranchises = updatedFranchises,
            updatedFreeAgentPool = cleanedPool,
            cashDeltaMillions = 0L,
            fanSentimentDelta = -6,
            ownerApprovalDelta = -5,
            unionSatisfactionDelta = +2,
            headline = msg,
            defectionMilestone = milestone,
            retainedTeamId = null,
            retainedPlayerId = attempt.prospectOrPlayerId
        )
    }

    const val FLIGHT_RISK_MORALE_THRESHOLD = 40

    fun applyStarMoraleImpact(
        franchises: List<Franchise>,
        rivalLeague: RivalLeague,
        targetPlayerIds: Set<String> = emptySet(),
        targetPlayerNames: Set<String> = emptySet(),
        targetFranchiseIds: Set<String> = emptySet(),
        moraleDelta: Int,
        triggerSource: FlightRiskTriggerSource,
        triggerSummary: String,
        seasonYear: Int,
        weekNumber: Int
    ): FlightRiskImpactResult {
        if (franchises.isEmpty() || moraleDelta == 0) {
            return FlightRiskImpactResult(franchises, rivalLeague, emptyList(), emptyList())
        }
        val normalizedNames = targetPlayerNames.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val matchExplicitPlayers = targetPlayerIds.isNotEmpty() || normalizedNames.isNotEmpty()
        val touchedPlayerIds = mutableSetOf<String>()

        val updatedFranchises = franchises.map { team ->
            val teamTargeted = targetFranchiseIds.isEmpty() || team.id in targetFranchiseIds
            if (!teamTargeted && !matchExplicitPlayers) {
                team
            } else {
                val topTeamStarIds = if (!matchExplicitPlayers && team.id in targetFranchiseIds) {
                    team.roster
                        .filter { !it.isRetired }
                        .sortedByDescending { it.overallRating }
                        .take(1)
                        .map { it.id }
                        .toSet()
                } else {
                    emptySet()
                }

                var changed = false
                val updatedRoster = team.roster.map { player ->
                    val playerMatches = when {
                        matchExplicitPlayers -> {
                            (player.id in targetPlayerIds || player.name.trim().lowercase() in normalizedNames) &&
                                (targetFranchiseIds.isEmpty() || team.id in targetFranchiseIds)
                        }
                        team.id in targetFranchiseIds -> player.id in topTeamStarIds
                        else -> false
                    }
                    if (playerMatches && !player.isRetired) {
                        val nextMorale = (player.morale + moraleDelta).coerceIn(0, 100)
                        changed = true
                        touchedPlayerIds.add(player.id)
                        player.copy(morale = nextMorale)
                    } else {
                        player
                    }
                }
                if (changed) team.copy(roster = updatedRoster) else team
            }
        }

        if (!rivalLeague.isActive) {
            return FlightRiskImpactResult(updatedFranchises, rivalLeague, emptyList(), emptyList())
        }

        val existingByPlayerId = rivalLeague.activeFlightRiskAlerts.associateBy { it.playerId }.toMutableMap()
        val newlyFlagged = mutableListOf<StarFlightRiskAlert>()
        val headlines = mutableListOf<String>()

        updatedFranchises.forEach { team ->
            val topTwoIds = team.roster.filter { !it.isRetired }
                .sortedByDescending { it.overallRating }
                .take(2)
                .map { it.id }
                .toSet()
            team.roster.forEach { player ->
                val isStar = !player.isRetired && (player.overallRating >= 80 || player.id in topTwoIds)
                if (isStar && player.morale < FLIGHT_RISK_MORALE_THRESHOLD) {
                    val existing = existingByPlayerId[player.id]
                    if (existing == null) {
                        val rivalOffer = (player.salaryMillions * 1.35).roundToLong().coerceIn(22L, 48L)
                        val interventionCost = (5L + (player.overallRating - 78).coerceAtLeast(0) / 3).coerceIn(5L, 12L)
                        val alert = StarFlightRiskAlert(
                            id = "flight_risk_${player.id}_y${seasonYear}_w$weekNumber",
                            playerId = player.id,
                            playerName = player.name,
                            position = player.position,
                            overallRating = player.overallRating,
                            age = player.age,
                            morale = player.morale,
                            franchiseId = team.id,
                            franchiseName = team.teamFullName,
                            triggerSource = triggerSource,
                            triggerSummary = triggerSummary,
                            rivalOfferMillions = rivalOffer,
                            interventionCostMillions = interventionCost,
                            weeksUntilDefection = 1,
                            seasonYear = seasonYear,
                            weekNumber = weekNumber
                        )
                        existingByPlayerId[player.id] = alert
                        newlyFlagged.add(alert)
                        headlines.add("FLIGHT RISK ALERT: ${team.teamFullName} star ${player.name} (${player.overallRating} OVR) hit ${player.morale} morale after ${triggerSource.label} — ${rivalLeague.name} preparing \$${rivalOffer}M/yr poach unless intervened!")
                    } else if (player.id in touchedPlayerIds) {
                        existingByPlayerId[player.id] = existing.copy(
                            morale = player.morale,
                            triggerSource = triggerSource,
                            triggerSummary = triggerSummary
                        )
                    }
                }
            }
        }

        val updatedRival = if (newlyFlagged.isNotEmpty() || existingByPlayerId.values.toList() != rivalLeague.activeFlightRiskAlerts) {
            val combinedAlerts = existingByPlayerId.values.toList()
            val topHeadline = headlines.firstOrNull() ?: rivalLeague.lastActionFeedback
            rivalLeague.copy(
                activeFlightRiskAlerts = combinedAlerts,
                lastActionFeedback = topHeadline,
                historyLog = (headlines + rivalLeague.historyLog).take(16)
            )
        } else {
            rivalLeague
        }

        return FlightRiskImpactResult(
            updatedFranchises = updatedFranchises,
            updatedRivalLeague = updatedRival,
            newlyFlaggedAlerts = newlyFlagged,
            headlines = headlines
        )
    }

    fun interveneFlightRisk(
        rivalLeague: RivalLeague,
        alertId: String,
        retainWithIntervention: Boolean,
        currentCashMillions: Long,
        franchises: List<Franchise>,
        playerCareers: Map<String, PlayerCareerProfile>,
        seasonYear: Int
    ): FlightRiskInterventionOutcome {
        val alert = rivalLeague.activeFlightRiskAlerts.firstOrNull { it.id == alertId || it.playerId == alertId }
            ?: return FlightRiskInterventionOutcome(
                success = false,
                intervened = false,
                message = "Flight Risk alert is no longer active.",
                updatedFranchises = franchises,
                updatedRivalLeague = rivalLeague,
                updatedPlayerCareers = playerCareers,
                headline = "Flight Risk alert already resolved."
            )

        val remainingAlerts = rivalLeague.activeFlightRiskAlerts.filterNot { it.id == alert.id }

        if (retainWithIntervention) {
            val useCashSummit = currentCashMillions >= alert.interventionCostMillions
            val cashSpent = if (useCashSummit) alert.interventionCostMillions else 0L
            val ownerDelta = if (useCashSummit) 1 else -3
            val unionDelta = if (useCashSummit) 4 else 2
            val fanDelta = 2

            val updatedFranchises = franchises.map { team ->
                if (team.id != alert.franchiseId && team.roster.none { it.id == alert.playerId }) {
                    team
                } else {
                    team.copy(
                        roster = team.roster.map { rp ->
                            if (rp.id == alert.playerId) {
                                rp.copy(morale = maxOf(rp.morale + 32, 68).coerceIn(65, 92))
                            } else rp
                        }
                    )
                }
            }
            val msg = if (useCashSummit) {
                "FLIGHT RISK DEFUSED: Commissioner funded a \$${cashSpent}M Star Peace Summit — ${alert.playerName} morale restored and remains with ${alert.franchiseName}!"
            } else {
                "FLIGHT RISK DEFUSED: Commissioner brokered an emergency Union Conciliation Pact — ${alert.playerName} stays with ${alert.franchiseName} (-3 Owner Approval)."
            }
            val updatedRival = rivalLeague.copy(
                hype = (rivalLeague.hype - 3).coerceIn(10, 100),
                activeFlightRiskAlerts = remainingAlerts,
                lastActionFeedback = msg,
                historyLog = (listOf(msg) + rivalLeague.historyLog).take(16)
            )
            return FlightRiskInterventionOutcome(
                success = true,
                intervened = true,
                message = msg,
                updatedFranchises = updatedFranchises,
                updatedRivalLeague = updatedRival,
                updatedPlayerCareers = playerCareers,
                cashDeltaMillions = -cashSpent,
                unionSatisfactionDelta = unionDelta,
                ownerApprovalDelta = ownerDelta,
                fanSentimentDelta = fanDelta,
                headline = msg
            )
        }

        // Defection chosen (or un-intervened walkout)
        val defection = executeSingleFlightRiskDefection(
            alert = alert,
            rivalLeague = rivalLeague.copy(activeFlightRiskAlerts = remainingAlerts),
            franchises = franchises,
            playerCareers = playerCareers,
            seasonYear = seasonYear
        )
        return FlightRiskInterventionOutcome(
            success = true,
            intervened = false,
            message = defection.headline,
            updatedFranchises = defection.updatedFranchises,
            updatedRivalLeague = defection.updatedRivalLeague,
            updatedPlayerCareers = defection.updatedPlayerCareers,
            cashDeltaMillions = 0L,
            unionSatisfactionDelta = 2,
            ownerApprovalDelta = -5,
            fanSentimentDelta = -6,
            headline = defection.headline
        )
    }

    fun processPendingFlightRiskDefections(
        rivalLeague: RivalLeague,
        franchises: List<Franchise>,
        playerCareers: Map<String, PlayerCareerProfile>,
        seasonYear: Int,
        weekNumber: Int
    ): FlightRiskWeeklyTickOutcome {
        if (!rivalLeague.isActive) {
            return FlightRiskWeeklyTickOutcome(
                updatedFranchises = franchises,
                updatedRivalLeague = if (rivalLeague.activeFlightRiskAlerts.isEmpty()) rivalLeague else rivalLeague.copy(activeFlightRiskAlerts = emptyList()),
                updatedPlayerCareers = playerCareers,
                defectedPlayers = emptyList(),
                headlines = emptyList()
            )
        }

        var workingFranchises = franchises
        var workingRival = rivalLeague
        var workingCareers = playerCareers
        val defectedPlayers = mutableListOf<FreeAgentPlayer>()
        val headlines = mutableListOf<String>()
        val survivingAlerts = mutableListOf<StarFlightRiskAlert>()

        rivalLeague.activeFlightRiskAlerts.forEach { alert ->
            val ownerTeam = workingFranchises.firstOrNull { team -> team.roster.any { it.id == alert.playerId } }
            val livePlayer = ownerTeam?.roster?.firstOrNull { it.id == alert.playerId }
            if (ownerTeam == null || livePlayer == null || livePlayer.isRetired || livePlayer.morale >= FLIGHT_RISK_MORALE_THRESHOLD) {
                // Player left, retired, or already recovered morale >= 40
            } else {
                val nextCountdown = alert.weeksUntilDefection - 1
                if (nextCountdown <= 0) {
                    val outcome = executeSingleFlightRiskDefection(
                        alert = alert.copy(morale = livePlayer.morale, franchiseId = ownerTeam.id, franchiseName = ownerTeam.teamFullName),
                        rivalLeague = workingRival,
                        franchises = workingFranchises,
                        playerCareers = workingCareers,
                        seasonYear = seasonYear
                    )
                    workingFranchises = outcome.updatedFranchises
                    workingRival = outcome.updatedRivalLeague
                    workingCareers = outcome.updatedPlayerCareers
                    defectedPlayers.add(outcome.defectedPlayer)
                    headlines.add(outcome.headline)
                } else {
                    survivingAlerts.add(alert.copy(morale = livePlayer.morale, weeksUntilDefection = nextCountdown))
                }
            }
        }

        val flaggedIds = survivingAlerts.map { it.playerId }.toSet()
        val defectedIds = defectedPlayers.map { it.id }.toSet()
        val newlyFlagged = mutableListOf<StarFlightRiskAlert>()

        // Catch any unflagged < 40 morale stars who were not yet alerted
        workingFranchises.forEach { team ->
            val topTwoIds = team.roster.filter { !it.isRetired }
                .sortedByDescending { it.overallRating }
                .take(2)
                .map { it.id }
                .toSet()
            team.roster.forEach { player ->
                val isStar = !player.isRetired && (player.overallRating >= 80 || player.id in topTwoIds)
                if (isStar && player.morale < FLIGHT_RISK_MORALE_THRESHOLD && player.id !in flaggedIds && player.id !in defectedIds) {
                    val rivalOffer = (player.salaryMillions * 1.35).roundToLong().coerceIn(22L, 48L)
                    val interventionCost = (5L + (player.overallRating - 78).coerceAtLeast(0) / 3).coerceIn(5L, 12L)
                    val newAlert = StarFlightRiskAlert(
                        id = "flight_risk_${player.id}_y${seasonYear}_w$weekNumber",
                        playerId = player.id,
                        playerName = player.name,
                        position = player.position,
                        overallRating = player.overallRating,
                        age = player.age,
                        morale = player.morale,
                        franchiseId = team.id,
                        franchiseName = team.teamFullName,
                        triggerSource = FlightRiskTriggerSource.FINE,
                        triggerSummary = "Sustained star dissatisfaction (Morale ${player.morale}/100)",
                        rivalOfferMillions = rivalOffer,
                        interventionCostMillions = interventionCost,
                        weeksUntilDefection = 1,
                        seasonYear = seasonYear,
                        weekNumber = weekNumber
                    )
                    survivingAlerts.add(newAlert)
                    newlyFlagged.add(newAlert)
                    headlines.add("FLIGHT RISK ALERT: ${team.teamFullName} star ${player.name} (${player.overallRating} OVR, ${player.morale} Morale) is flirting with ${workingRival.name}!")
                }
            }
        }

        workingRival = workingRival.copy(
            activeFlightRiskAlerts = survivingAlerts.distinctBy { it.playerId }
        )

        return FlightRiskWeeklyTickOutcome(
            updatedFranchises = workingFranchises,
            updatedRivalLeague = workingRival,
            updatedPlayerCareers = workingCareers,
            defectedPlayers = defectedPlayers,
            newlyFlaggedAlerts = newlyFlagged,
            headlines = headlines
        )
    }

    private data class SingleDefectionOutcome(
        val updatedFranchises: List<Franchise>,
        val updatedRivalLeague: RivalLeague,
        val updatedPlayerCareers: Map<String, PlayerCareerProfile>,
        val defectedPlayer: FreeAgentPlayer,
        val headline: String
    )

    private fun executeSingleFlightRiskDefection(
        alert: StarFlightRiskAlert,
        rivalLeague: RivalLeague,
        franchises: List<Franchise>,
        playerCareers: Map<String, PlayerCareerProfile>,
        seasonYear: Int
    ): SingleDefectionOutcome {
        var matchedPlayer: RosterPlayer? = null
        var matchedTeamName = alert.franchiseName

        val updatedFranchises = franchises.map { team ->
            val target = team.roster.firstOrNull { it.id == alert.playerId }
            if (target == null) {
                team
            } else {
                matchedPlayer = target
                matchedTeamName = team.teamFullName
                val remaining = team.roster.filterNot { it.id == target.id }
                    .mapIndexed { idx, rp -> rp.copy(depthOrder = idx, isStarter = idx < 5) }
                val topAvg = remaining.sortedByDescending { it.overallRating }.take(5).map { it.overallRating }.average()
                val refreshedOvr = if (topAvg.isNaN()) team.rosterRating else topAvg.roundToInt().coerceIn(68, 96)
                team.copy(
                    roster = remaining,
                    rosterRating = refreshedOvr,
                    annualPayrollMillions = remaining.sumOf { it.salaryMillions }.coerceAtLeast(25L)
                )
            }
        }

        val playerOvr = matchedPlayer?.overallRating ?: alert.overallRating
        val playerAge = matchedPlayer?.age ?: alert.age
        val playerPos = matchedPlayer?.position ?: alert.position
        val playerArchetype = matchedPlayer?.archetype ?: "Disgruntled Franchise Star"

        val defectedFa = FreeAgentPlayer(
            id = alert.playerId,
            name = alert.playerName,
            position = playerPos,
            overallRating = playerOvr,
            age = playerAge,
            archetype = playerArchetype,
            experienceYears = (playerAge - 20).coerceIn(1, 14),
            askingSalaryMillions = alert.rivalOfferMillions,
            preferredYears = 3,
            formerFranchiseName = matchedTeamName,
            bioTag = "Flight-Risk Defector (${alert.triggerSource.label})"
        )

        val nextPoached = (listOf(defectedFa) + rivalLeague.poachedPlayers.filterNot { it.id == defectedFa.id })
        val nextHype = (rivalLeague.hype + 8).coerceIn(10, 100)
        val spend = (alert.rivalOfferMillions * 0.45).roundToLong().coerceIn(6L, 20L)
        val nextCapital = (rivalLeague.capital - spend).coerceAtLeast(10L)
        val msg = "STAR DEFECTION: ${alert.playerName} (${playerOvr} OVR) walked out on $matchedTeamName after ${alert.triggerSource.label} and signed a \$${alert.rivalOfferMillions}M/yr deal with ${rivalLeague.name}!"

        val updatedRival = rivalLeague.copy(
            capital = nextCapital,
            hype = nextHype,
            poachedPlayers = nextPoached,
            lastPoachedSeasonYear = seasonYear,
            totalPoachesCount = rivalLeague.totalPoachesCount + 1,
            activeFlightRiskAlerts = rivalLeague.activeFlightRiskAlerts.filterNot { it.id == alert.id || it.playerId == alert.playerId },
            lastOffseasonPoachSummary = msg,
            lastActionFeedback = msg,
            historyLog = (listOf(msg) + rivalLeague.historyLog).take(16)
        )

        val milestone = PlayerCareerMilestone(
            id = "ms_flight_defect_${alert.playerId}_y${seasonYear}_w${alert.weekNumber}",
            year = seasonYear,
            week = alert.weekNumber,
            type = MilestoneType.RIVAL_DEFECTION,
            title = "Defected to ${rivalLeague.name} (Flight Risk)",
            detail = "Left $matchedTeamName (${alert.triggerSource.label}, Morale ${alert.morale}) on a \$${alert.rivalOfferMillions}M/yr rival contract.",
            teamName = "${rivalLeague.name} Select",
            leagueName = rivalLeague.name
        )
        val (careerFranchises, updatedCareers) = PlayerCareerEngine.logMilestone(
            careers = playerCareers,
            franchises = updatedFranchises,
            playerId = alert.playerId,
            playerName = alert.playerName,
            milestone = milestone,
            markInRivalLeague = true
        )

        return SingleDefectionOutcome(
            updatedFranchises = careerFranchises,
            updatedRivalLeague = updatedRival,
            updatedPlayerCareers = updatedCareers,
            defectedPlayer = defectedFa,
            headline = msg
        )
    }
}
