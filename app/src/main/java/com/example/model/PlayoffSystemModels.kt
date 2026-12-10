package com.example.model

import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.random.Random

enum class PlayoffSeriesFormat(
    val displayName: String,
    val shortBadge: String,
    val description: String
) {
    SINGLE_ELIMINATION_SUPER_BOWL(
        displayName = "Single-Elimination + Neutral-Site Super Bowl",
        shortBadge = "Neutral Super Bowl",
        description = "Sudden-death single-elimination bracket culminating in a 2-week Bye, Halftime Ad Auction & Commissioner-selected Neutral-Site Super Bowl."
    ),
    BEST_OF_7_SERIES(
        displayName = "Best-of-7 Series (2-2-1-1-1)",
        shortBadge = "Best-of-7 (2-2-1-1-1)",
        description = "7-game series using a 2-2-1-1-1 home rotation, asymmetric conference home rules, $4M home gate checks, Game 7 TV jackpots & cumulative fatigue."
    )
}

enum class SuperBowlHostArchetype(
    val title: String,
    val badge: String,
    val cashBonusMillions: Long,
    val snowGameChancePct: Int,
    val travelFatiguePenalty: Int,
    val perkSummary: String,
    val accentHex: Long
) {
    DOME_RESORT(
        title = "Dome Resort City",
        badge = "Dome Resort",
        cashBonusMillions = 25L,
        snowGameChancePct = 0,
        travelFatiguePenalty = 0,
        perkSummary = "+$25M Cash • Climate-Controlled Turf",
        accentHex = 0xFFFFB800
    ),
    COLD_WEATHER_LEGACY(
        title = "Cold-Weather Legacy City",
        badge = "Cold-Weather Legacy",
        cashBonusMillions = 10L,
        snowGameChancePct = 25,
        travelFatiguePenalty = 0,
        perkSummary = "+$10M Cash • 25% Snow-Game Box Modifier",
        accentHex = 0xFF06B6D4
    ),
    INTERNATIONAL(
        title = "International City",
        badge = "International Global",
        cashBonusMillions = 35L,
        snowGameChancePct = 0,
        travelFatiguePenalty = 15,
        perkSummary = "+$35M Cash • +15 Team Fatigue",
        accentHex = 0xFF10B981
    )
}

data class SuperBowlHostBid(
    val id: String,
    val seasonYear: Int,
    val cityId: String,
    val cityName: String,
    val country: String,
    val stadiumName: String,
    val capacity: Int,
    val archetype: SuperBowlHostArchetype,
    val cashBonusMillions: Long = archetype.cashBonusMillions,
    val snowGameChancePct: Int = archetype.snowGameChancePct,
    val travelFatiguePenalty: Int = archetype.travelFatiguePenalty,
    val hospitalityScore: Int = 85,
    val turfAndClimateFactor: String = "",
    val bidPitch: String = ""
)

enum class HalftimeAdAuctionChoice(
    val title: String,
    val tvCashMillions: Long,
    val controversyRiskPct: Int,
    val badge: String,
    val summary: String
) {
    HIGH_STAKES_AD_AUCTION(
        title = "High-Stakes Ad Blitz & Megastar Show",
        tvCashMillions = 15L,
        controversyRiskPct = 15,
        badge = "+$15M TV Cash • 15% Controversy Risk",
        summary = "Auction every 30-second commercial pod to aggressive bidders with an edgy headline performance (+$15M TV cash, 15% sponsor backlash chance)."
    ),
    SAFE_FAMILY_BROADCAST(
        title = "Safe Family-Friendly Broadcast",
        tvCashMillions = 4L,
        controversyRiskPct = 0,
        badge = "+$4M TV Cash • 0% Controversy Risk",
        summary = "Run vetted blue-chip spots and an approved heritage tribute (+$4M TV cash, +2 Integrity & zero sponsor fallout)."
    )
}

data class HalftimeAdAuctionEvent(
    val id: String,
    val seasonYear: Int,
    val hostCityName: String,
    val stadiumName: String,
    val homeTeamId: String,
    val homeTeamName: String,
    val awayTeamId: String,
    val awayTeamName: String,
    val artistHeadline: String,
    val adInventoryPitch: String,
    val isResolved: Boolean = false,
    val chosenOption: HalftimeAdAuctionChoice? = null,
    val controversyTriggered: Boolean = false,
    val resolutionSummary: String = ""
)

data class HalftimeAdAuctionOutcome(
    val updatedState: PlayoffSystemState,
    val tvCashGainedMillions: Long,
    val controversyTriggered: Boolean,
    val integrityDelta: Int,
    val fanSentimentDelta: Int,
    val ownerApprovalDelta: Int,
    val headline: String
)

data class ConferenceRuleProfile(
    val conference: Conference,
    val ruleTitle: String,
    val ruleSummary: String,
    val scoringDeltaPerTeam: Double,
    val defenseStatMultiplier: Double,
    val reboundStatMultiplier: Double,
    val tempoTag: String
)

enum class SeriesHomePattern(
    val code: String,
    val description: String
) {
    PATTERN_2_2_1_1_1(
        code = "2-2-1-1-1",
        description = "Higher Seed hosts Games 1, 2, 5, 7 • Lower Seed hosts Games 3, 4, 6"
    ),
    PATTERN_2_3_2(
        code = "2-3-2",
        description = "Higher Seed hosts Games 1, 2, 6, 7 • Lower Seed hosts Games 3, 4, 5 (Intercontinental Travel Saver)"
    )
}

data class PlayoffSeriesState(
    val seriesId: String,
    val roundName: String,
    val roundIndex: Int,
    val higherSeedId: String,
    val higherSeedName: String,
    val lowerSeedId: String,
    val lowerSeedName: String,
    val higherSeedWins: Int = 0,
    val lowerSeedWins: Int = 0,
    val nextGameNumber: Int = 1,
    val isComplete: Boolean = false,
    val winnerTeamId: String? = null,
    val loserTeamId: String? = null,
    val game7JackpotTriggered: Boolean = false,
    val totalHomeGateMillions: Long = 0L,
    val gameMatchIds: List<String> = emptyList(),
    val homePattern: SeriesHomePattern = SeriesHomePattern.PATTERN_2_2_1_1_1
) {
    val isHigherSeedHomeNext: Boolean
        get() = when (homePattern) {
            SeriesHomePattern.PATTERN_2_2_1_1_1 -> PlayoffSystemEngine.isHigherSeedHome(nextGameNumber)
            SeriesHomePattern.PATTERN_2_3_2 -> WorldChampionshipEngine.isHigherSeedHome232(nextGameNumber)
        }

    val currentHomeTeamId: String
        get() = if (isHigherSeedHomeNext) higherSeedId else lowerSeedId

    val currentAwayTeamId: String
        get() = if (isHigherSeedHomeNext) lowerSeedId else higherSeedId

    val seriesScoreLabel: String
        get() = "$higherSeedWins - $lowerSeedWins"

    fun leaderLabel(): String = when {
        winnerTeamId == higherSeedId -> "$higherSeedName wins $higherSeedWins-$lowerSeedWins"
        winnerTeamId == lowerSeedId -> "$lowerSeedName wins $lowerSeedWins-$higherSeedWins"
        higherSeedWins == lowerSeedWins -> "Series tied $higherSeedWins-$lowerSeedWins"
        higherSeedWins > lowerSeedWins -> "$higherSeedName leads $higherSeedWins-$lowerSeedWins"
        else -> "$lowerSeedName leads $lowerSeedWins-$higherSeedWins"
    }
}

data class Game7JackpotAlert(
    val id: String,
    val seasonYear: Int,
    val seriesId: String,
    val roundName: String,
    val matchupTitle: String,
    val tvBonusMillions: Long = PlayoffSystemEngine.GAME_7_TV_BONUS_MILLIONS,
    val fanSentimentGain: Int = PlayoffSystemEngine.GAME_7_FAN_SENTIMENT_BONUS,
    val headline: String
)

data class PlayoffFormatVoteRecord(
    val seasonYear: Int,
    val selectedFormat: PlayoffSeriesFormat,
    val votesFor: Int,
    val votesAgainst: Int,
    val passed: Boolean = true,
    val summary: String
)

data class PlayoffSystemState(
    val seriesFormat: PlayoffSeriesFormat = PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL,
    val asymmetricConferenceRulesEnabled: Boolean = false,
    val conferenceRuleProfiles: List<ConferenceRuleProfile> = PlayoffSystemEngine.defaultConferenceRuleProfiles(),
    val hostCityBids: List<SuperBowlHostBid> = emptyList(),
    val selectedHostBidId: String? = null,
    val hostCityBidSeasonYear: Int = 2026,
    val superBowlByeWeeksRemaining: Int = 0,
    val superBowlByeCompletedForYear: Int? = null,
    val activeHalftimeAdEvent: HalftimeAdAuctionEvent? = null,
    val halftimeChoiceResolved: HalftimeAdAuctionChoice? = null,
    val halftimeControversyTriggered: Boolean = false,
    val lastSuperBowlSnowGame: Boolean = false,
    val activeSeries: List<PlayoffSeriesState> = emptyList(),
    val activeGame7JackpotAlert: Game7JackpotAlert? = null,
    val totalPlayoffGateMillionsThisSeason: Long = 0L,
    val totalPlayoffTvJackpotMillionsThisSeason: Long = 0L,
    val pastVotes: List<PlayoffFormatVoteRecord> = emptyList(),
    val lastSummary: String = "Single-Elimination + Neutral-Site Super Bowl active."
) {
    val selectedHostBid: SuperBowlHostBid?
        get() = hostCityBids.find { it.id == selectedHostBidId } ?: hostCityBids.firstOrNull()
}

data class HostCityBidCandidate(
    val cityId: String,
    val cityName: String,
    val country: String,
    val stadiumName: String,
    val capacity: Int,
    val archetype: SuperBowlHostArchetype,
    val hospitalityScore: Int,
    val turfFactor: String,
    val pitch: String
)

data class PlayoffFormatVoteOutcome(
    val updatedState: PlayoffSystemState,
    val updatedPlayoffRules: PlayoffRules,
    val record: PlayoffFormatVoteRecord,
    val ownerApprovalDelta: Int,
    val fanSentimentDelta: Int,
    val unionSatisfactionDelta: Int,
    val headline: String
)

data class SuperBowlHostResult(
    val hostBid: SuperBowlHostBid?,
    val hostCashBonusMillions: Long,
    val snowGameTriggered: Boolean,
    val snowScoringMultiplier: Double,
    val snowDefenseMultiplier: Double,
    val snowReboundMultiplier: Double,
    val internationalFatigueApplied: Int,
    val updatedFranchises: List<Franchise>,
    val venueLabel: String,
    val weatherLabel: String,
    val headline: String
)

data class BestOf7GateOutcome(
    val updatedFranchises: List<Franchise>,
    val totalGateRevenueMillions: Long,
    val homeGamesPlayedCount: Int,
    val homeOwnerApprovalGain: Int,
    val updatedSeries: List<PlayoffSeriesState>,
    val headlines: List<String>,
    val playoffConcessionMultiplier: Double = 1.0
)

data class Game7JackpotOutcome(
    val updatedSeries: List<PlayoffSeriesState>,
    val triggeredAlerts: List<Game7JackpotAlert>,
    val totalTvBonusMillions: Long,
    val totalFanSentimentBonus: Int,
    val headlines: List<String>
)

object PlayoffSystemEngine {

    const val BEST_OF_7_HOME_GATE_MILLIONS = 4L
    const val BEST_OF_7_HOME_OWNER_APPROVAL_BONUS = 2
    const val GAME_7_TV_BONUS_MILLIONS = 8L
    const val GAME_7_FAN_SENTIMENT_BONUS = 8
    const val SUPER_BOWL_BYE_WEEKS = 2

    private val domeResortPool = listOf(
        HostCityBidCandidate(
            cityId = "city_lv",
            cityName = "Las Vegas",
            country = "United States",
            stadiumName = "Mojave Apex Dome",
            capacity = 68500,
            archetype = SuperBowlHostArchetype.DOME_RESORT,
            hospitalityScore = 97,
            turfFactor = "Climate-Controlled 72°F Retractable Dome • Zero Weather Variance",
            pitch = "Strip luxury suites, corporate hospitality blitz & guaranteed +$25M league payout."
        ),
        HostCityBidCandidate(
            cityId = "city_mia",
            cityName = "Miami",
            country = "United States",
            stadiumName = "Biscayne Bay Resort Pavilion",
            capacity = 66200,
            archetype = SuperBowlHostArchetype.DOME_RESORT,
            hospitalityScore = 95,
            turfFactor = "Covered Sun Canopy Dome • 76°F Coastal Resort Climate",
            pitch = "South Beach VIP corporate village guaranteeing +$25M championship cash."
        ),
        HostCityBidCandidate(
            cityId = "city_dal",
            cityName = "Dallas",
            country = "United States",
            stadiumName = "Lone Star Megadome",
            capacity = 78000,
            archetype = SuperBowlHostArchetype.DOME_RESORT,
            hospitalityScore = 92,
            turfFactor = "Enclosed Halo-Screen Dome • Fast Indoor Hybrid Turf",
            pitch = "Mega-capacity luxury suites and corporate sponsor showcases (+$25M cash)."
        ),
        HostCityBidCandidate(
            cityId = "city_phx",
            cityName = "Phoenix",
            country = "United States",
            stadiumName = "Sonoran Oasis Dome",
            capacity = 64800,
            archetype = SuperBowlHostArchetype.DOME_RESORT,
            hospitalityScore = 91,
            turfFactor = "Retractable Desert Dome • Dry 73°F Championship Conditions",
            pitch = "Resort golf-and-gala week with guaranteed +$25M host cash distribution."
        )
    )

    private val coldWeatherPool = listOf(
        HostCityBidCandidate(
            cityId = "city_chi",
            cityName = "Chicago",
            country = "United States",
            stadiumName = "Lakeshore Heritage Bowl",
            capacity = 63500,
            archetype = SuperBowlHostArchetype.COLD_WEATHER_LEGACY,
            hospitalityScore = 84,
            turfFactor = "Open-Air Lakefront Turf • 25% Snow-Game Blizzard Chance",
            pitch = "Historic championship cathedral offering +$10M host cash & rugged winter spectacle."
        ),
        HostCityBidCandidate(
            cityId = "city_nyc",
            cityName = "New York",
            country = "United States",
            stadiumName = "Empire Memorial Field",
            capacity = 74000,
            archetype = SuperBowlHostArchetype.COLD_WEATHER_LEGACY,
            hospitalityScore = 89,
            turfFactor = "Open-Air Northern Stadium • 25% Snow-Game Box Modifier",
            pitch = "Media-capital legacy showcase with +$10M cash and authentic winter grit."
        ),
        HostCityBidCandidate(
            cityId = "city_bos",
            cityName = "Boston",
            country = "United States",
            stadiumName = "Beacon Historic Grounds",
            capacity = 61800,
            archetype = SuperBowlHostArchetype.COLD_WEATHER_LEGACY,
            hospitalityScore = 86,
            turfFactor = "Open-Air New England Bowl • 25% Snow-Game Blizzard Risk",
            pitch = "Purist heritage championship atmosphere (+$10M cash, winter weather edge)."
        ),
        HostCityBidCandidate(
            cityId = "city_den",
            cityName = "Denver",
            country = "United States",
            stadiumName = "Mile High Summit Stadium",
            capacity = 69400,
            archetype = SuperBowlHostArchetype.COLD_WEATHER_LEGACY,
            hospitalityScore = 85,
            turfFactor = "High-Altitude Open Air • 25% Alpine Snowstorm Risk",
            pitch = "Classic mountain bowl offering +$10M cash and dramatic cold-weather stakes."
        )
    )

    private val internationalPool = listOf(
        HostCityBidCandidate(
            cityId = "city_lon",
            cityName = "London",
            country = "United Kingdom",
            stadiumName = "Thames Imperial Stadium",
            capacity = 82000,
            archetype = SuperBowlHostArchetype.INTERNATIONAL,
            hospitalityScore = 96,
            turfFactor = "Transatlantic Charter Showcase • +15 Travel Fatigue to Finalists",
            pitch = "Massive European TV & sovereign hospitality package (+$35M cash, +15 team fatigue)."
        ),
        HostCityBidCandidate(
            cityId = "city_mex",
            cityName = "Mexico City",
            country = "Mexico",
            stadiumName = "Estadio Metropolitano Azteca",
            capacity = 84500,
            archetype = SuperBowlHostArchetype.INTERNATIONAL,
            hospitalityScore = 90,
            turfFactor = "7,200ft Altitude Global Bowl • +15 Fatigue to Both Finalists",
            pitch = "Latin America megastadium sellout guaranteeing +$35M cash (+15 team fatigue)."
        ),
        HostCityBidCandidate(
            cityId = "city_tok",
            cityName = "Tokyo",
            country = "Japan",
            stadiumName = "Pacific Imperial Dome",
            capacity = 71000,
            archetype = SuperBowlHostArchetype.INTERNATIONAL,
            hospitalityScore = 94,
            turfFactor = "Transpacific Long-Haul • +15 Travel Fatigue to Finalists",
            pitch = "Blockbuster Asia-Pacific sponsor summit (+$35M cash, +15 team fatigue)."
        ),
        HostCityBidCandidate(
            cityId = "city_mun",
            cityName = "Munich",
            country = "Germany",
            stadiumName = "Bavaria Apex Arena",
            capacity = 75000,
            archetype = SuperBowlHostArchetype.INTERNATIONAL,
            hospitalityScore = 93,
            turfFactor = "European Global Showcase • +15 Travel Fatigue to Finalists",
            pitch = "Premier continental corporate showcase (+$35M cash, +15 team fatigue)."
        )
    )

    fun isHigherSeedHome(gameNumber: Int): Boolean = when (gameNumber) {
        1, 2, 5, 7 -> true
        else -> false // 3, 4, 6 -> lower seed
    }

    fun homePatternDescription(): String = "2-2-1-1-1 (Higher Seed: G1, G2, G5, G7 • Lower Seed: G3, G4, G6)"

    fun defaultConferenceRuleProfiles(): List<ConferenceRuleProfile> = listOf(
        ConferenceRuleProfile(
            conference = Conference.EASTERN,
            ruleTitle = "Eastern Paint & Physicality Code",
            ruleSummary = "Physical half-court defense & hand-checking tolerance (-4.0 PPG tempo, +18% defensive stats, +12% rebounds).",
            scoringDeltaPerTeam = -4.0,
            defenseStatMultiplier = 1.18,
            reboundStatMultiplier = 1.12,
            tempoTag = "Physical Half-Court"
        ),
        ConferenceRuleProfile(
            conference = Conference.WESTERN,
            ruleTitle = "Western Designated Scorer & Space Code",
            ruleSummary = "High-tempo perimeter spacing & fast-break bonus (+5.0 PPG tempo, -6% defense attrition).",
            scoringDeltaPerTeam = 5.0,
            defenseStatMultiplier = 0.94,
            reboundStatMultiplier = 1.0,
            tempoTag = "Up-Tempo Pace"
        ),
        ConferenceRuleProfile(
            conference = Conference.EUROPEAN,
            ruleTitle = "European Continuous Flow Rules",
            ruleSummary = "20-second reset & live-rim rebound rules (+2.0 PPG tempo, +6% defense, +5% rebounds).",
            scoringDeltaPerTeam = 2.0,
            defenseStatMultiplier = 1.06,
            reboundStatMultiplier = 1.05,
            tempoTag = "Euro Flow"
        ),
        ConferenceRuleProfile(
            conference = Conference.SOUTH_AMERICAN,
            ruleTitle = "South American Creative Attack Code",
            ruleSummary = "Expanded offensive isolation zones (+3.5 PPG tempo).",
            scoringDeltaPerTeam = 3.5,
            defenseStatMultiplier = 0.98,
            reboundStatMultiplier = 1.02,
            tempoTag = "Creative Attack"
        ),
        ConferenceRuleProfile(
            conference = Conference.ASIA_OCEANIA,
            ruleTitle = "Asia-Oceania Hybrid Speed Rules",
            ruleSummary = "Accelerated transition rules & perimeter bonus (+3.0 PPG tempo, +4% defense).",
            scoringDeltaPerTeam = 3.0,
            defenseStatMultiplier = 1.04,
            reboundStatMultiplier = 1.03,
            tempoTag = "Hybrid Speed"
        )
    )

    fun resolveHomeConferenceRule(
        homeTeam: Franchise,
        ruleBook: LeagueRuleBook,
        playoffSystemState: PlayoffSystemState
    ): ConferenceRuleProfile? {
        val asymmetricActive = playoffSystemState.asymmetricConferenceRulesEnabled ||
            ruleBook.isRuleEnacted("rule_dual_circuit_truce")
        if (!asymmetricActive) return null
        return playoffSystemState.conferenceRuleProfiles.find { it.conference == homeTeam.conference }
            ?: defaultConferenceRuleProfiles().find { it.conference == homeTeam.conference }
    }

    fun generateHostCityBids(
        seasonYear: Int,
        cities: List<MarketCity> = emptyList(),
        franchises: List<Franchise> = emptyList(),
        sportType: SportType = SportType.BASKETBALL,
        random: Random = Random(seasonYear * 7919 + sportType.ordinal * 131 + 17),
        blacklistedCities: Set<String> = emptySet()
    ): List<SuperBowlHostBid> {
        val cityByName = cities.associateBy { it.name.lowercase() }
        val franchiseByCity = franchises.associateBy { it.cityName.lowercase() }
        val normalizedBlacklist = blacklistedCities.map { it.trim().lowercase() }.toSet()

        fun isAllowed(cand: HostCityBidCandidate): Boolean {
            if (normalizedBlacklist.isEmpty()) return true
            val liveCityId = cityByName[cand.cityName.lowercase()]?.id?.lowercase()
            return cand.cityName.lowercase() !in normalizedBlacklist &&
                cand.cityId.lowercase() !in normalizedBlacklist &&
                (liveCityId == null || liveCityId !in normalizedBlacklist)
        }

        fun pickTwo(pool: List<HostCityBidCandidate>, offsetSeed: Int): List<HostCityBidCandidate> {
            val eligible = pool.filter(::isAllowed)
            val source = if (eligible.isNotEmpty()) eligible else pool
            val rotated = source.indices.map { i -> source[(i + offsetSeed) % source.size] }
            return rotated.take(minOf(2, rotated.size))
        }

        val offset = ((seasonYear - 2026).coerceAtLeast(0) + random.nextInt(0, 4))
        val chosenCandidates = pickTwo(domeResortPool, offset) +
            pickTwo(coldWeatherPool, offset + 1) +
            pickTwo(internationalPool, offset)

        return chosenCandidates.mapIndexed { idx, cand ->
            val liveCity = cityByName[cand.cityName.lowercase()]
            val liveTeam = franchiseByCity[cand.cityName.lowercase()]
            val capacityBonus = when {
                liveTeam != null && liveTeam.stadiumCapacity >= 24000 -> 4000
                liveCity != null && liveCity.populationMillions >= 5.0 -> 3500
                else -> 0
            }
            val dynamicCapacity = (cand.capacity + capacityBonus).coerceIn(58000, 92000)
            val incomeFactor = ((liveCity?.medianIncomeK ?: 82) - 70).coerceIn(-6, 10) / 2
            val dynamicHospitality = (cand.hospitalityScore + incomeFactor).coerceIn(78, 99)
            val liveStadiumName = liveTeam?.stadium?.sponsorName?.takeIf { it.isNotBlank() }?.let {
                "$it ${if (cand.archetype == SuperBowlHostArchetype.DOME_RESORT) "Dome" else "Stadium"}"
            } ?: cand.stadiumName

            SuperBowlHostBid(
                id = "sb_bid_${seasonYear}_${cand.cityId}_$idx",
                seasonYear = seasonYear,
                cityId = liveCity?.id ?: cand.cityId,
                cityName = cand.cityName,
                country = liveCity?.country ?: cand.country,
                stadiumName = liveStadiumName,
                capacity = dynamicCapacity,
                archetype = cand.archetype,
                cashBonusMillions = cand.archetype.cashBonusMillions,
                snowGameChancePct = cand.archetype.snowGameChancePct,
                travelFatiguePenalty = cand.archetype.travelFatiguePenalty,
                hospitalityScore = dynamicHospitality,
                turfAndClimateFactor = cand.turfFactor,
                bidPitch = cand.pitch
            )
        }
    }

    fun ensureHostBidsForSeason(
        state: PlayoffSystemState,
        seasonYear: Int,
        cities: List<MarketCity>,
        franchises: List<Franchise>,
        sportType: SportType,
        blacklistedCities: Set<String> = emptySet()
    ): PlayoffSystemState {
        val normalizedBlacklist = blacklistedCities.map { it.trim().lowercase() }.toSet()
        val hasBlacklistedBid = normalizedBlacklist.isNotEmpty() && state.hostCityBids.any { bid ->
            bid.cityName.lowercase() in normalizedBlacklist || bid.cityId.lowercase() in normalizedBlacklist
        }
        if (state.hostCityBids.isNotEmpty() && !hasBlacklistedBid && state.hostCityBidSeasonYear == seasonYear) {
            val selectedValid = state.selectedHostBidId?.let { id -> state.hostCityBids.any { it.id == id } } == true
            return if (selectedValid) state else state.copy(selectedHostBidId = state.hostCityBids.first().id)
        }
        val freshBids = generateHostCityBids(
            seasonYear = seasonYear,
            cities = cities,
            franchises = franchises,
            sportType = sportType,
            blacklistedCities = normalizedBlacklist
        )
        val preservedSelection = state.selectedHostBidId?.takeIf { selId -> freshBids.any { it.id == selId } }
        return state.copy(
            hostCityBids = freshBids,
            selectedHostBidId = preservedSelection ?: freshBids.firstOrNull()?.id,
            hostCityBidSeasonYear = seasonYear
        )
    }

    fun votePlayoffFormatInCommittee(
        currentState: PlayoffSystemState,
        currentPlayoffRules: PlayoffRules,
        targetFormat: PlayoffSeriesFormat,
        seasonYear: Int,
        franchises: List<Franchise>,
        unionSatisfaction: Int
    ): PlayoffFormatVoteOutcome {
        val totalOwners = franchises.size.coerceAtLeast(6)
        val highMarketCount = franchises.count { it.normalizedMarketTier >= TravelFatigueMarketEngine.MARKET_TIER_MID }.coerceAtLeast(2)
        val votesFor = when (targetFormat) {
            PlayoffSeriesFormat.BEST_OF_7_SERIES -> (totalOwners / 2 + 2).coerceIn(4, totalOwners)
            PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL -> (totalOwners - (highMarketCount / 3)).coerceIn(4, totalOwners)
        }
        val votesAgainst = (totalOwners - votesFor).coerceAtLeast(0)
        val ownerApprovalDelta = when (targetFormat) {
            PlayoffSeriesFormat.BEST_OF_7_SERIES -> 4
            PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL -> 2
        }
        val fanSentimentDelta = when (targetFormat) {
            PlayoffSeriesFormat.BEST_OF_7_SERIES -> 3
            PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL -> 5
        }
        val unionDelta = when (targetFormat) {
            PlayoffSeriesFormat.BEST_OF_7_SERIES -> -2 // heavier playoff fatigue workload
            PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL -> 2
        }
        val summary = "Rules Committee ratified ${targetFormat.displayName} ($votesFor-$votesAgainst owner/union vote) for Season $seasonYear postseason."
        val record = PlayoffFormatVoteRecord(
            seasonYear = seasonYear,
            selectedFormat = targetFormat,
            votesFor = votesFor,
            votesAgainst = votesAgainst,
            passed = true,
            summary = summary
        )
        val updatedRules = currentPlayoffRules.copy(seriesFormat = targetFormat)
        val updatedState = currentState.copy(
            seriesFormat = targetFormat,
            pastVotes = (listOf(record) + currentState.pastVotes).take(12),
            lastSummary = summary
        )
        return PlayoffFormatVoteOutcome(
            updatedState = updatedState,
            updatedPlayoffRules = updatedRules,
            record = record,
            ownerApprovalDelta = ownerApprovalDelta,
            fanSentimentDelta = fanSentimentDelta,
            unionSatisfactionDelta = if (unionSatisfaction + unionDelta < 10) 0 else unionDelta,
            headline = "RULES COMMITTEE VOTE: $summary"
        )
    }

    fun buildHalftimeAdAuctionEvent(
        seasonYear: Int,
        hostBid: SuperBowlHostBid?,
        home: Franchise,
        away: Franchise
    ): HalftimeAdAuctionEvent {
        val artists = listOf(
            "Nova Eclipse & Neon Brass Collective",
            "Orion Vance Live Orchestra",
            "Valkyrie Synth & Stadium Choir",
            "Apex Horizon Megastar Ensemble"
        )
        val hostCity = hostBid?.cityName ?: home.cityName
        val stadium = hostBid?.stadiumName ?: "${home.cityName} Championship Stadium"
        return HalftimeAdAuctionEvent(
            id = "halftime_${seasonYear}_${home.id}_${away.id}",
            seasonYear = seasonYear,
            hostCityName = hostCity,
            stadiumName = stadium,
            homeTeamId = home.id,
            homeTeamName = home.teamFullName,
            awayTeamId = away.id,
            awayTeamName = away.teamFullName,
            artistHeadline = artists[seasonYear % artists.size],
            adInventoryPitch = "Prime 30-second Championship Halftime commercial pods are commanding record network bids in $hostCity.",
            isResolved = false
        )
    }

    fun resolveHalftimeAdAuction(
        currentState: PlayoffSystemState,
        choice: HalftimeAdAuctionChoice,
        forceControversyRoll: Boolean? = null,
        random: Random = Random.Default
    ): HalftimeAdAuctionOutcome {
        val active = currentState.activeHalftimeAdEvent
        val controversyTriggered = when (choice) {
            HalftimeAdAuctionChoice.HIGH_STAKES_AD_AUCTION ->
                forceControversyRoll ?: (random.nextInt(100) < choice.controversyRiskPct)
            HalftimeAdAuctionChoice.SAFE_FAMILY_BROADCAST -> false
        }
        val tvCash = choice.tvCashMillions
        val integrityDelta = when {
            choice == HalftimeAdAuctionChoice.SAFE_FAMILY_BROADCAST -> 2
            controversyTriggered -> -6
            else -> 0
        }
        val fanSentimentDelta = when {
            choice == HalftimeAdAuctionChoice.SAFE_FAMILY_BROADCAST -> 2
            controversyTriggered -> -5
            else -> 2
        }
        val ownerDelta = when {
            choice == HalftimeAdAuctionChoice.HIGH_STAKES_AD_AUCTION && !controversyTriggered -> 3
            controversyTriggered -> -2
            else -> 1
        }
        val cityLabel = active?.hostCityName ?: currentState.selectedHostBid?.cityName ?: "Host City"
        val summary = when {
            choice == HalftimeAdAuctionChoice.HIGH_STAKES_AD_AUCTION && controversyTriggered ->
                "HALFTIME AD CONTROVERSY ($cityLabel): High-stakes broadcast pulled in +$${tvCash}M TV cash, but an unvetted ad sparked immediate sponsor outrage (-6 Integrity, -5 Fan Sentiment)!"
            choice == HalftimeAdAuctionChoice.HIGH_STAKES_AD_AUCTION ->
                "HALFTIME AD JACKPOT ($cityLabel): High-stakes ad auction delivered +$${tvCash}M TV cash with clean execution!"
            else ->
                "SAFE HALFTIME BROADCAST ($cityLabel): Family-friendly showcase earned +$${tvCash}M TV cash and strengthened Sponsor Trust (+2 Integrity)."
        }

        val resolvedEvent = active?.copy(
            isResolved = true,
            chosenOption = choice,
            controversyTriggered = controversyTriggered,
            resolutionSummary = summary
        )
        val updatedState = currentState.copy(
            activeHalftimeAdEvent = null,
            halftimeChoiceResolved = choice,
            halftimeControversyTriggered = controversyTriggered,
            lastSummary = resolvedEvent?.resolutionSummary ?: summary
        )
        return HalftimeAdAuctionOutcome(
            updatedState = updatedState,
            tvCashGainedMillions = tvCash,
            controversyTriggered = controversyTriggered,
            integrityDelta = integrityDelta,
            fanSentimentDelta = fanSentimentDelta,
            ownerApprovalDelta = ownerDelta,
            headline = summary
        )
    }

    fun applySuperBowlHostPreGameModifiers(
        hostBid: SuperBowlHostBid?,
        franchises: List<Franchise>,
        homeTeamId: String,
        awayTeamId: String,
        forceSnowRoll: Boolean? = null,
        random: Random = Random.Default
    ): SuperBowlHostResult {
        if (hostBid == null) {
            val home = franchises.find { it.id == homeTeamId }
            return SuperBowlHostResult(
                hostBid = null,
                hostCashBonusMillions = 0L,
                snowGameTriggered = false,
                snowScoringMultiplier = 1.0,
                snowDefenseMultiplier = 1.0,
                snowReboundMultiplier = 1.0,
                internationalFatigueApplied = 0,
                updatedFranchises = franchises,
                venueLabel = home?.stadium?.sponsorName?.let { "$it (${home.cityName})" } ?: "Neutral Championship Stadium",
                weatherLabel = "Clear Dome",
                headline = "Neutral-Site Championship Super Bowl kicks off!"
            )
        }

        val snowTriggered = if (hostBid.snowGameChancePct > 0) {
            forceSnowRoll ?: (random.nextInt(100) < hostBid.snowGameChancePct)
        } else false

        val intlFatigue = if (hostBid.archetype == SuperBowlHostArchetype.INTERNATIONAL) {
            hostBid.travelFatiguePenalty.coerceAtLeast(15)
        } else 0

        val updatedFranchises = if (intlFatigue > 0) {
            franchises.map { team ->
                if (team.id == homeTeamId || team.id == awayTeamId) {
                    team.copy(fatigue = (team.fatigue + intlFatigue).coerceIn(0, 100))
                } else team
            }
        } else franchises

        val venueLabel = "${hostBid.stadiumName} (${hostBid.cityName})"
        val weatherLabel = when {
            snowTriggered -> "Heavy Snow Blizzard (-14% Scoring, +25% Defense/Grit)"
            hostBid.archetype == SuperBowlHostArchetype.DOME_RESORT -> "Climate-Controlled Dome"
            hostBid.archetype == SuperBowlHostArchetype.INTERNATIONAL -> "International Showcase (+${intlFatigue} Fatigue)"
            else -> "Crisp Open-Air Winter"
        }

        val headline = when {
            snowTriggered ->
                "BLIZZARD SUPER BOWL IN ${hostBid.cityName.uppercase()}: +$${hostBid.cashBonusMillions}M host payout; heavy snow triggers defensive box-score grinder!"
            intlFatigue > 0 ->
                "GLOBAL SUPER BOWL IN ${hostBid.cityName.uppercase()}: +$${hostBid.cashBonusMillions}M international windfall; finalists endure +$intlFatigue travel fatigue!"
            else ->
                "DOME SUPER BOWL IN ${hostBid.cityName.uppercase()}: +$${hostBid.cashBonusMillions}M resort payout locked at ${hostBid.stadiumName}!"
        }

        return SuperBowlHostResult(
            hostBid = hostBid,
            hostCashBonusMillions = hostBid.cashBonusMillions,
            snowGameTriggered = snowTriggered,
            snowScoringMultiplier = if (snowTriggered) 0.86 else 1.0,
            snowDefenseMultiplier = if (snowTriggered) 1.25 else 1.0,
            snowReboundMultiplier = if (snowTriggered) 1.20 else 1.0,
            internationalFatigueApplied = intlFatigue,
            updatedFranchises = updatedFranchises,
            venueLabel = venueLabel,
            weatherLabel = weatherLabel,
            headline = headline
        )
    }

    fun buildSeriesForRound(
        roundName: String,
        roundIndex: Int,
        week: Int,
        matchups: List<Pair<Franchise, Franchise>>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        ruleBook: LeagueRuleBook,
        playoffSystemState: PlayoffSystemState,
        allFranchises: List<Franchise>,
        homePattern: SeriesHomePattern = SeriesHomePattern.PATTERN_2_2_1_1_1
    ): Pair<List<PlayoffSeriesState>, List<GameMatch>> {
        val seriesList = mutableListOf<PlayoffSeriesState>()
        val openingGames = mutableListOf<GameMatch>()

        matchups.forEachIndexed { idx, (higherSeed, lowerSeed) ->
            val seriesId = "ser_${roundIndex}_${higherSeed.id}_vs_${lowerSeed.id}"
            val gameId = "po_${seriesId}_g1"
            val confRule = resolveHomeConferenceRule(higherSeed, ruleBook, playoffSystemState)
            val rawGame = GameMatch(
                id = gameId,
                week = week,
                homeTeamId = higherSeed.id, // Game 1 is Higher Seed Home in both 2-2-1-1-1 and 2-3-2
                awayTeamId = lowerSeed.id,
                roundName = "$roundName • Game 1",
                seriesId = seriesId,
                seriesGameNumber = 1,
                conferenceRuleNote = confRule?.let { "${higherSeed.conference.shortCode} Home Rules: ${it.ruleTitle}" } ?: ""
            )
            openingGames.add(rawGame)
            seriesList.add(
                PlayoffSeriesState(
                    seriesId = seriesId,
                    roundName = roundName,
                    roundIndex = roundIndex,
                    higherSeedId = higherSeed.id,
                    higherSeedName = higherSeed.teamFullName,
                    lowerSeedId = lowerSeed.id,
                    lowerSeedName = lowerSeed.teamFullName,
                    higherSeedWins = 0,
                    lowerSeedWins = 0,
                    nextGameNumber = 1,
                    isComplete = false,
                    gameMatchIds = listOf(gameId),
                    homePattern = homePattern
                )
            )
        }

        val annotated = RivalryEngine.annotateMatchesWithRivalries(
            matches = openingGames,
            franchises = allFranchises,
            rivalries = rivalries,
            cities = cities,
            isPlayoffs = true
        )
        return seriesList to annotated
    }

    fun buildNextGameForSeries(
        series: PlayoffSeriesState,
        nextWeek: Int,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        ruleBook: LeagueRuleBook,
        playoffSystemState: PlayoffSystemState
    ): GameMatch? {
        if (series.isComplete || series.nextGameNumber > 7) return null
        val homeId = series.currentHomeTeamId
        val awayId = series.currentAwayTeamId
        val homeTeam = franchises.find { it.id == homeId } ?: return null
        val confRule = resolveHomeConferenceRule(homeTeam, ruleBook, playoffSystemState)
        val raw = GameMatch(
            id = "po_${series.seriesId}_g${series.nextGameNumber}",
            week = nextWeek,
            homeTeamId = homeId,
            awayTeamId = awayId,
            roundName = "${series.roundName} • Game ${series.nextGameNumber}",
            seriesId = series.seriesId,
            seriesGameNumber = series.nextGameNumber,
            conferenceRuleNote = confRule?.let { "${homeTeam.conference.shortCode} Home Rules: ${it.ruleTitle}" } ?: ""
        )
        return RivalryEngine.annotateMatchesWithRivalries(
            matches = listOf(raw),
            franchises = franchises,
            rivalries = rivalries,
            cities = cities,
            isPlayoffs = true
        ).firstOrNull() ?: raw
    }

    /**
     * Accumulates teamFatigue on every team participating in a Best-of-7 game
     * (+6 base short-rest playoff wear, +2/+4 on travel venue switches; idle teams waiting on another series recover -6).
     */
    fun applyBestOf7GameFatigue(
        franchises: List<Franchise>,
        playedMatches: List<GameMatch>,
        mismatchedTeamIds: Set<String> = emptySet(),
        seriesList: List<PlayoffSeriesState> = emptyList()
    ): List<Franchise> {
        val playedByTeam = mutableMapOf<String, GameMatch>()
        playedMatches.filter { it.isPlayed }.forEach { m ->
            playedByTeam[m.homeTeamId] = m
            playedByTeam[m.awayTeamId] = m
        }
        val seriesById = seriesList.associateBy { it.seriesId }
        return franchises.map { team ->
            val match = playedByTeam[team.id]
            if (match == null) {
                // Waiting team gets mild recovery between series
                team.copy(fatigue = (team.fatigue - 6).coerceIn(0, 100))
            } else {
                val gameNum = match.seriesGameNumber ?: 1
                val pattern = match.seriesId?.let { seriesById[it]?.homePattern } ?: SeriesHomePattern.PATTERN_2_2_1_1_1
                val venueSwitchTravel = when (pattern) {
                    SeriesHomePattern.PATTERN_2_3_2 -> if (gameNum in listOf(3, 6)) 4 else 0
                    SeriesHomePattern.PATTERN_2_2_1_1_1 -> if (gameNum in listOf(3, 5, 6, 7)) 2 else 0
                }
                val coachAdj = when (team.headCoach.effectiveScheme) {
                    CoachingScheme.GRIND_IT_OUT -> -1
                    CoachingScheme.HARDLINER -> 3
                    else -> 0
                }
                val mismatch = if (team.id in mismatchedTeamIds) 3 else 0
                val netGain = (6 + venueSwitchTravel + coachAdj + mismatch).coerceAtLeast(4)
                team.copy(fatigue = (team.fatigue + netGain).coerceIn(0, 100))
            }
        }
    }

    /**
     * Awards $4M home gate revenue per home game and +2 Owner Approval to the home franchise.
     */
    fun awardBestOf7HomeGates(
        franchises: List<Franchise>,
        playedMatches: List<GameMatch>,
        seriesList: List<PlayoffSeriesState>,
        finalsSecurityMandateActive: Boolean = false
    ): BestOf7GateOutcome {
        val gateMultiplier = if (finalsSecurityMandateActive) {
            ChampionshipCivicRiotsEngine.STRICT_CROWD_PLAYOFF_GATE_MULTIPLIER
        } else {
            1.0
        }
        val homeGamesCountByTeam = mutableMapOf<String, Int>()
        val gateBySeriesId = mutableMapOf<String, Long>()
        var totalHomeGames = 0
        playedMatches.filter { it.isPlayed }.forEach { m ->
            totalHomeGames++
            homeGamesCountByTeam[m.homeTeamId] = (homeGamesCountByTeam[m.homeTeamId] ?: 0) + 1
            m.seriesId?.let { sid ->
                val perGameGate = (BEST_OF_7_HOME_GATE_MILLIONS * gateMultiplier).roundToLong().coerceAtLeast(1L)
                gateBySeriesId[sid] = (gateBySeriesId[sid] ?: 0L) + perGameGate
            }
        }
        val totalGate = (totalHomeGames * BEST_OF_7_HOME_GATE_MILLIONS * gateMultiplier).roundToLong()
        val headlines = mutableListOf<String>()
        val updatedFranchises = franchises.map { team ->
            val homeCount = homeGamesCountByTeam[team.id] ?: 0
            if (homeCount <= 0) {
                team
            } else {
                val teamGate = (homeCount * BEST_OF_7_HOME_GATE_MILLIONS * gateMultiplier).roundToLong()
                val approvalGain = homeCount * BEST_OF_7_HOME_OWNER_APPROVAL_BONUS
                val mandateNote = if (finalsSecurityMandateActive) " (-8% Finals Security Alcohol/Crowd Mandate)" else ""
                headlines.add("PLAYOFF GATE WINDFALL: ${team.teamFullName} earned +$${teamGate}M home gate revenue (+$approvalGain Owner Approval)$mandateNote.")
                team.copy(
                    ownership = team.ownership.copy(
                        ownerApproval = (team.ownership.ownerApproval + approvalGain).coerceIn(5, 100)
                    )
                )
            }
        }
        val updatedSeries = seriesList.map { s ->
            val addGate = gateBySeriesId[s.seriesId] ?: 0L
            if (addGate > 0L) s.copy(totalHomeGateMillions = s.totalHomeGateMillions + addGate) else s
        }
        return BestOf7GateOutcome(
            updatedFranchises = updatedFranchises,
            totalGateRevenueMillions = totalGate,
            homeGamesPlayedCount = totalHomeGames,
            homeOwnerApprovalGain = if (totalHomeGames > 0) BEST_OF_7_HOME_OWNER_APPROVAL_BONUS else 0,
            updatedSeries = updatedSeries,
            headlines = headlines,
            playoffConcessionMultiplier = gateMultiplier
        )
    }

    /**
     * Checks whether any Best-of-7 series just hit 3-3 and triggers 'Game 7 Ratings Jackpot'
     * (+$8M TV bonus and +8 Fan Sentiment).
     */
    fun checkGame7RatingsJackpots(
        seriesList: List<PlayoffSeriesState>,
        seasonYear: Int
    ): Game7JackpotOutcome {
        val alerts = mutableListOf<Game7JackpotAlert>()
        val headlines = mutableListOf<String>()
        var totalTv = 0L
        var totalSentiment = 0

        val updated = seriesList.map { s ->
            if (!s.isComplete &&
                s.higherSeedWins == 3 &&
                s.lowerSeedWins == 3 &&
                !s.game7JackpotTriggered
            ) {
                val matchup = "${s.higherSeedName} vs ${s.lowerSeedName}"
                val headline = "GAME 7 RATINGS JACKPOT ($matchup): Series tied 3-3! +$${GAME_7_TV_BONUS_MILLIONS}M TV bonus & +$GAME_7_FAN_SENTIMENT_BONUS Fan Sentiment unlocked!"
                alerts.add(
                    Game7JackpotAlert(
                        id = "g7_${seasonYear}_${s.seriesId}",
                        seasonYear = seasonYear,
                        seriesId = s.seriesId,
                        roundName = s.roundName,
                        matchupTitle = matchup,
                        tvBonusMillions = GAME_7_TV_BONUS_MILLIONS,
                        fanSentimentGain = GAME_7_FAN_SENTIMENT_BONUS,
                        headline = headline
                    )
                )
                headlines.add(headline)
                totalTv += GAME_7_TV_BONUS_MILLIONS
                totalSentiment += GAME_7_FAN_SENTIMENT_BONUS
                s.copy(game7JackpotTriggered = true)
            } else {
                s
            }
        }
        return Game7JackpotOutcome(
            updatedSeries = updated,
            triggeredAlerts = alerts,
            totalTvBonusMillions = totalTv,
            totalFanSentimentBonus = totalSentiment,
            headlines = headlines
        )
    }

    fun formatPercent(value: Int): String = "$value%"
    fun roundToOneDecimal(value: Double): Double = (value * 10.0).roundToInt() / 10.0
}
