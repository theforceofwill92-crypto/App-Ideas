package com.example.model

/**
 * Travel Fatigue & Team Market Engine.
 *
 * Manages:
 * 1. Market tiers (1 = Small [0.65x], 2 = Mid [1.0x], 3 = Big [1.5x]) for local stadium/RSN revenue,
 *    free-agent attractiveness, and Small-Market vs Big-Market Owner Governance factions.
 * 2. Geographic regions ('East', 'Central', 'West', 'International') and weekly travel fatigue (0-100):
 *    - +15 for short-rest games (< 5 days rest)
 *    - +10 for cross-region away games
 *    - +25 for international games
 *    - -10 on normal rest (>= 5 days rest)
 *    - -35 on bye weeks
 *    - Fatigue > 65 triggers a -4% match performance penalty and doubles injury odds.
 */
object TravelFatigueMarketEngine {

    const val MARKET_TIER_SMALL = 1
    const val MARKET_TIER_MID = 2
    const val MARKET_TIER_BIG = 3

    const val REGION_EAST = "East"
    const val REGION_CENTRAL = "Central"
    const val REGION_WEST = "West"
    const val REGION_INTERNATIONAL = "International"

    const val CONTINENT_NORTH_AMERICA = "NorthAmerica"
    const val CONTINENT_EUROPE = "Europe"
    const val CONTINENT_SOUTH_AMERICA = "SouthAmerica"
    const val CONTINENT_ASIA_OCEANIA = "AsiaOceania"

    val VALID_CONTINENT_BLOCS = listOf(
        CONTINENT_NORTH_AMERICA,
        CONTINENT_EUROPE,
        CONTINENT_SOUTH_AMERICA,
        CONTINENT_ASIA_OCEANIA
    )

    const val TZ_ET = "ET"
    const val TZ_CT = "CT"
    const val TZ_MT = "MT"
    const val TZ_PT = "PT"
    const val TZ_WET = "WET"
    const val TZ_CET = "CET"
    const val TZ_EET = "EET"
    const val TZ_ART = "ART"
    const val TZ_COT = "COT"
    const val TZ_JST = "JST"
    const val TZ_SGT = "SGT"
    const val TZ_AEST = "AEST"

    val VALID_REGIONS = listOf(REGION_EAST, REGION_CENTRAL, REGION_WEST, REGION_INTERNATIONAL)

    const val SHORT_REST_DAYS_THRESHOLD = 5
    const val DEFAULT_NORMAL_REST_DAYS = 7
    const val SHORT_REST_FATIGUE_DELTA = 15
    const val NORMAL_REST_FATIGUE_DELTA = -10
    const val CROSS_REGION_AWAY_FATIGUE_DELTA = 10
    const val INTERNATIONAL_GAME_FATIGUE_DELTA = 25
    const val BYE_WEEK_FATIGUE_DELTA = -35

    const val HIGH_FATIGUE_THRESHOLD = 65
    const val HIGH_FATIGUE_PERFORMANCE_MULTIPLIER = 0.96
    const val HIGH_FATIGUE_INJURY_MULTIPLIER = 2

    const val SMALL_MARKET_REVENUE_MULTIPLIER = 0.65
    const val MID_MARKET_REVENUE_MULTIPLIER = 1.0
    const val BIG_MARKET_REVENUE_MULTIPLIER = 1.5

    fun normalizeMarketTier(tier: Int): Int = tier.coerceIn(MARKET_TIER_SMALL, MARKET_TIER_BIG)

    fun marketTierLabel(marketTier: Int): String = when (normalizeMarketTier(marketTier)) {
        MARKET_TIER_SMALL -> "Small Market"
        MARKET_TIER_BIG -> "Big Market"
        else -> "Mid Market"
    }

    fun marketTierBadge(marketTier: Int): String = when (normalizeMarketTier(marketTier)) {
        MARKET_TIER_SMALL -> "Small (0.65x)"
        MARKET_TIER_BIG -> "Big (1.5x)"
        else -> "Mid (1.0x)"
    }

    fun localRevenueMultiplierForTier(marketTier: Int): Double = when (normalizeMarketTier(marketTier)) {
        MARKET_TIER_SMALL -> SMALL_MARKET_REVENUE_MULTIPLIER
        MARKET_TIER_BIG -> BIG_MARKET_REVENUE_MULTIPLIER
        else -> MID_MARKET_REVENUE_MULTIPLIER
    }

    fun freeAgentAttractivenessDelta(marketTier: Int, playerOverallRating: Int = 78): Int =
        when (normalizeMarketTier(marketTier)) {
            MARKET_TIER_BIG -> if (playerOverallRating >= 82) 12 else 8
            MARKET_TIER_SMALL -> if (playerOverallRating >= 82) -10 else -6
            else -> 0
        }

    fun inferContinentBloc(
        cityName: String,
        country: String = "",
        conference: Conference = Conference.EASTERN
    ): String {
        val cityLower = cityName.trim().lowercase()
        val countryLower = country.trim().lowercase()
        return when {
            cityLower in setOf(
                "london", "paris", "berlin", "madrid", "rome", "amsterdam", "dublin",
                "munich", "barcelona", "prague", "reykjavik", "milan", "athens", "lisbon",
                "manchester", "liverpool", "glasgow", "turin", "naples", "dortmund",
                "frankfurt", "hamburg", "marseille", "lyon", "porto", "istanbul",
                "brussels", "vienna", "stockholm", "copenhagen", "warsaw"
            ) || countryLower in setOf(
                "united kingdom", "uk", "england", "scotland", "france", "germany", "spain", "italy",
                "netherlands", "ireland", "czech republic", "iceland", "greece", "portugal",
                "turkey", "türkiye", "belgium", "austria", "sweden", "denmark", "poland"
            ) -> CONTINENT_EUROPE

            cityLower in setOf(
                "são paulo", "sao paulo", "rio de janeiro", "buenos aires", "bogotá", "bogota",
                "santiago", "lima", "medellín", "medellin", "montevideo", "belo horizonte",
                "porto alegre", "salvador", "curitiba", "rosario", "córdoba", "cordoba",
                "quito", "guayaquil", "asunción", "asuncion"
            ) || countryLower in setOf(
                "brazil", "argentina", "colombia", "chile", "peru", "uruguay", "ecuador", "paraguay"
            ) -> CONTINENT_SOUTH_AMERICA

            cityLower in setOf(
                "tokyo", "seoul", "sydney", "melbourne", "singapore", "dubai", "manila",
                "auckland", "osaka", "taipei", "jakarta", "bangkok", "shanghai", "mumbai",
                "beijing", "guangzhou", "shenzhen", "hong kong", "delhi", "bengaluru",
                "ho chi minh city", "kuala lumpur", "busan", "riyadh", "doha"
            ) || countryLower in setOf(
                "japan", "south korea", "korea", "australia", "singapore", "uae",
                "united arab emirates", "philippines", "new zealand", "taiwan",
                "indonesia", "thailand", "china", "hong kong", "india", "vietnam",
                "malaysia", "saudi arabia", "qatar"
            ) -> CONTINENT_ASIA_OCEANIA

            cityLower in setOf(
                "mexico city", "monterrey", "guadalajara", "tijuana", "puebla", "cancun",
                "toronto", "montreal", "vancouver", "calgary", "ottawa", "edmonton",
                "winnipeg", "halifax", "hamilton", "quebec city",
                "new york", "los angeles", "chicago", "austin", "las vegas", "seattle",
                "boston", "philadelphia", "miami", "atlanta", "charlotte", "orlando",
                "washington", "baltimore", "brooklyn", "pittsburgh", "tampa", "jacksonville",
                "raleigh", "buffalo", "hartford", "virginia beach",
                "detroit", "cleveland", "indianapolis", "indiana", "milwaukee", "minneapolis",
                "green bay", "st. louis", "kansas city", "dallas", "houston", "san antonio", "nashville",
                "memphis", "new orleans", "oklahoma city", "omaha", "columbus", "cincinnati",
                "louisville", "san francisco", "san jose", "portland", "denver", "phoenix", "san diego",
                "salt lake city", "sacramento", "fresno", "honolulu", "albuquerque", "boise",
                "el paso", "tucson", "anchorage", "regina"
            ) || countryLower in setOf("usa", "united states", "canada", "mexico") -> CONTINENT_NORTH_AMERICA

            conference == Conference.EUROPEAN -> CONTINENT_EUROPE
            conference == Conference.SOUTH_AMERICAN -> CONTINENT_SOUTH_AMERICA
            conference == Conference.ASIA_OCEANIA -> CONTINENT_ASIA_OCEANIA
            else -> CONTINENT_NORTH_AMERICA
        }
    }

    fun inferTimeZoneBelt(
        cityName: String,
        continentBloc: String = inferContinentBloc(cityName)
    ): String {
        val cityLower = cityName.trim().lowercase()
        return when (cityLower) {
            "new york", "boston", "philadelphia", "miami", "atlanta", "charlotte", "orlando",
            "washington", "baltimore", "brooklyn", "pittsburgh", "tampa", "jacksonville",
            "raleigh", "buffalo", "hartford", "virginia beach",
            "toronto", "montreal", "ottawa", "halifax", "hamilton", "quebec city",
            "indianapolis", "indiana", "detroit", "cleveland", "columbus",
            "cincinnati", "louisville" -> TZ_ET

            "chicago", "milwaukee", "minneapolis", "green bay", "st. louis", "kansas city", "austin",
            "dallas", "houston", "san antonio", "nashville", "memphis", "new orleans",
            "oklahoma city", "omaha", "winnipeg", "regina",
            "mexico city", "monterrey", "guadalajara", "puebla", "cancun" -> TZ_CT

            "denver", "phoenix", "salt lake city", "calgary", "edmonton",
            "albuquerque", "boise", "el paso", "tucson" -> TZ_MT

            "los angeles", "san francisco", "san jose", "las vegas", "seattle", "portland",
            "san diego", "sacramento", "fresno", "vancouver", "tijuana",
            "honolulu", "anchorage" -> TZ_PT

            "london", "dublin", "lisbon", "reykjavik", "manchester", "liverpool", "glasgow", "porto" -> TZ_WET
            "paris", "berlin", "madrid", "rome", "amsterdam", "munich", "barcelona",
            "prague", "milan", "turin", "naples", "dortmund", "frankfurt", "hamburg",
            "marseille", "lyon", "brussels", "vienna", "stockholm", "copenhagen", "warsaw" -> TZ_CET
            "athens", "istanbul" -> TZ_EET

            "buenos aires", "são paulo", "sao paulo", "rio de janeiro", "santiago",
            "montevideo", "belo horizonte", "porto alegre", "salvador", "curitiba",
            "rosario", "córdoba", "cordoba", "asunción", "asuncion" -> TZ_ART
            "bogotá", "bogota", "lima", "medellín", "medellin", "quito", "guayaquil" -> TZ_COT

            "tokyo", "seoul", "osaka", "busan" -> TZ_JST
            "singapore", "manila", "taipei", "shanghai", "beijing", "guangzhou", "shenzhen",
            "hong kong", "jakarta", "bangkok", "dubai", "mumbai", "delhi", "bengaluru",
            "ho chi minh city", "kuala lumpur", "riyadh", "doha" -> TZ_SGT
            "sydney", "melbourne", "auckland" -> TZ_AEST

            else -> when (continentBloc) {
                CONTINENT_EUROPE -> TZ_CET
                CONTINENT_SOUTH_AMERICA -> TZ_ART
                CONTINENT_ASIA_OCEANIA -> TZ_JST
                else -> TZ_ET
            }
        }
    }

    fun coastalNaAttachmentDivisionIds(continentBloc: String): List<String> = when (continentBloc) {
        CONTINENT_EUROPE, CONTINENT_SOUTH_AMERICA -> listOf("ATLANTIC", "SOUTHEAST", "METRO_EAST")
        CONTINENT_ASIA_OCEANIA -> listOf("PACIFIC", "NORTHWEST", "MOUNTAIN_WEST")
        else -> emptyList()
    }

    fun normalizeRegion(
        rawRegion: String?,
        cityName: String = "",
        conference: Conference = Conference.EASTERN,
        isInternationalHint: Boolean = false
    ): String {
        val inferredBloc = inferContinentBloc(cityName, conference = conference)
        val trimmed = rawRegion?.trim().orEmpty()
        VALID_REGIONS.firstOrNull { it.equals(trimmed, ignoreCase = true) }?.let { matched ->
            if (!(inferredBloc == CONTINENT_NORTH_AMERICA && matched == REGION_INTERNATIONAL)) {
                return matched
            }
        }
        if ((isInternationalHint || conference.isContinentalInternational) &&
            inferredBloc != CONTINENT_NORTH_AMERICA
        ) {
            return REGION_INTERNATIONAL
        }

        return when (cityName.trim().lowercase()) {
            "london", "tokyo", "paris", "berlin", "madrid", "rome", "milan", "sydney",
            "melbourne", "singapore", "manila", "seoul", "são paulo", "sao paulo",
            "rio de janeiro", "buenos aires", "bogotá", "bogota", "santiago",
            "dubai", "mumbai", "amsterdam", "dublin", "munich", "barcelona",
            "prague", "reykjavik", "athens", "lisbon", "lima", "auckland",
            "osaka", "taipei", "jakarta", "bangkok", "shanghai",
            "manchester", "liverpool", "glasgow", "turin", "naples", "dortmund",
            "frankfurt", "hamburg", "marseille", "lyon", "porto", "istanbul",
            "brussels", "vienna", "stockholm", "copenhagen", "warsaw",
            "medellín", "medellin", "montevideo", "belo horizonte", "porto alegre",
            "salvador", "curitiba", "rosario", "córdoba", "cordoba", "quito",
            "guayaquil", "asunción", "asuncion", "beijing", "guangzhou", "shenzhen",
            "hong kong", "delhi", "bengaluru", "ho chi minh city", "kuala lumpur",
            "busan", "riyadh", "doha" -> REGION_INTERNATIONAL

            "new york", "boston", "philadelphia", "miami", "atlanta", "charlotte", "orlando",
            "washington", "baltimore", "brooklyn", "pittsburgh", "tampa", "jacksonville",
            "raleigh", "buffalo", "hartford", "virginia beach",
            "toronto", "montreal", "ottawa", "halifax", "hamilton", "quebec city" -> REGION_EAST

            "chicago", "detroit", "cleveland", "indiana", "indianapolis", "milwaukee", "minneapolis",
            "green bay", "st. louis", "kansas city", "austin", "dallas", "houston", "san antonio", "nashville",
            "memphis", "new orleans", "oklahoma city", "omaha", "columbus", "cincinnati", "louisville",
            "winnipeg", "regina", "mexico city", "monterrey", "guadalajara", "puebla", "cancun" -> REGION_CENTRAL

            "los angeles", "san francisco", "san jose", "las vegas", "seattle", "portland", "denver",
            "phoenix", "san diego", "salt lake city", "sacramento", "fresno", "honolulu",
            "albuquerque", "boise", "el paso", "tucson", "vancouver", "calgary",
            "edmonton", "tijuana", "anchorage" -> REGION_WEST

            else -> when (conference) {
                Conference.EASTERN -> REGION_EAST
                Conference.WESTERN -> REGION_WEST
                else -> if (inferredBloc == CONTINENT_NORTH_AMERICA) REGION_EAST else REGION_INTERNATIONAL
            }
        }
    }

    fun inferMarketTierAndRegion(
        cityName: String,
        conference: Conference = Conference.EASTERN,
        division: Division = Division.ATLANTIC,
        fanBaseMillions: Double = 2.5,
        isInternational: Boolean = false,
        marketTierHint: MarketTier? = null,
        initialValuationMillions: Long? = null
    ): Pair<Int, String> {
        val bloc = inferContinentBloc(cityName, conference = conference)
        val region = normalizeRegion(
            rawRegion = null,
            cityName = cityName,
            conference = conference,
            isInternationalHint = isInternational && bloc != CONTINENT_NORTH_AMERICA
        )
        val cityLower = cityName.trim().lowercase()
        val inferredTier = when {
            cityLower in setOf(
                "new york", "los angeles", "london", "tokyo", "paris", "madrid",
                "mexico city", "toronto", "são paulo", "sao paulo", "dubai", "shanghai"
            ) -> MARKET_TIER_BIG
            cityLower in setOf(
                "las vegas", "austin", "boise", "albuquerque", "salt lake city",
                "memphis", "san antonio", "portland", "calgary", "omaha", "louisville"
            ) -> MARKET_TIER_SMALL
            marketTierHint == MarketTier.TIER_1_MEGA || marketTierHint == MarketTier.INTERNATIONAL_GATEWAY -> MARKET_TIER_BIG
            marketTierHint == MarketTier.REGIONAL_HEARTLAND -> MARKET_TIER_SMALL
            initialValuationMillions != null && initialValuationMillions >= 420L -> MARKET_TIER_BIG
            initialValuationMillions != null && initialValuationMillions < 230L -> MARKET_TIER_SMALL
            fanBaseMillions >= 3.3 -> MARKET_TIER_BIG
            fanBaseMillions < 2.2 -> MARKET_TIER_SMALL
            division == Division.CENTRAL -> MARKET_TIER_MID
            else -> MARKET_TIER_MID
        }
        return inferredTier to region
    }

    data class FatigueUpdateBreakdown(
        val franchiseId: String,
        val teamName: String,
        val previousFatigue: Int,
        val delta: Int,
        val newFatigue: Int,
        val reason: String
    )

    data class WeeklyFatigueSimulationResult(
        val updatedFranchises: List<Franchise>,
        val breakdowns: List<FatigueUpdateBreakdown>,
        val headlines: List<String>
    )

    fun computeMatchFatigueDelta(
        team: Franchise,
        match: GameMatch,
        opponent: Franchise?,
        isGeographicallyMismatched: Boolean = false
    ): Pair<Int, String> {
        val reasons = mutableListOf<String>()
        var delta = 0

        if (match.restDays < SHORT_REST_DAYS_THRESHOLD) {
            delta += SHORT_REST_FATIGUE_DELTA
            reasons.add("Short rest (${match.restDays}d < 5d): +$SHORT_REST_FATIGUE_DELTA")
        } else {
            delta += NORMAL_REST_FATIGUE_DELTA
            reasons.add("Normal rest (${match.restDays}d): $NORMAL_REST_FATIGUE_DELTA")
        }

        val oppRegion = opponent?.region
        if (team.id == match.awayTeamId &&
            oppRegion != null &&
            !team.region.equals(oppRegion, ignoreCase = true)
        ) {
            delta += CROSS_REGION_AWAY_FATIGUE_DELTA
            reasons.add("Cross-region away (${team.region}→$oppRegion): +$CROSS_REGION_AWAY_FATIGUE_DELTA")
        }

        val involvesInternational = match.isInternationalShowcase ||
            team.region.equals(REGION_INTERNATIONAL, ignoreCase = true) ||
            (oppRegion?.equals(REGION_INTERNATIONAL, ignoreCase = true) == true)
        if (involvesInternational) {
            delta += INTERNATIONAL_GAME_FATIGUE_DELTA
            reasons.add("International game: +$INTERNATIONAL_GAME_FATIGUE_DELTA")
        }

        if (isGeographicallyMismatched) {
            delta += RealignmentPlayoffEngine.GEO_MISMATCH_WEEKLY_FATIGUE_PENALTY
            reasons.add("Division geo mismatch: +${RealignmentPlayoffEngine.GEO_MISMATCH_WEEKLY_FATIGUE_PENALTY}")
        }

        val coachFatigueDelta = HeadCoachEngine.weeklyFatigueDelta(team)
        if (coachFatigueDelta != 0) {
            delta += coachFatigueDelta
            val sign = if (coachFatigueDelta > 0) "+" else ""
            reasons.add("${team.headCoach.scheme.displayName} coach: $sign$coachFatigueDelta")
        }

        return delta to reasons.joinToString(" • ")
    }

    fun applyWeeklyFatigueUpdates(
        franchises: List<Franchise>,
        playedMatches: List<GameMatch>,
        mismatchedTeamIds: Set<String> = emptySet()
    ): WeeklyFatigueSimulationResult {
        if (franchises.isEmpty()) {
            return WeeklyFatigueSimulationResult(emptyList(), emptyList(), emptyList())
        }
        val byId = franchises.associateBy { it.id }
        val matchByTeamId = mutableMapOf<String, GameMatch>()
        playedMatches.forEach { m ->
            matchByTeamId[m.homeTeamId] = m
            matchByTeamId[m.awayTeamId] = m
        }

        val breakdowns = mutableListOf<FatigueUpdateBreakdown>()
        val headlines = mutableListOf<String>()

        val updated = franchises.map { team ->
            val isMismatched = team.id in mismatchedTeamIds
            val match = matchByTeamId[team.id]
            val (delta, reason) = if (match == null) {
                val coachDelta = HeadCoachEngine.weeklyFatigueDelta(team)
                val baseDelta = BYE_WEEK_FATIGUE_DELTA +
                    (if (isMismatched) RealignmentPlayoffEngine.GEO_MISMATCH_WEEKLY_FATIGUE_PENALTY else 0) +
                    coachDelta
                val parts = mutableListOf("Bye week recovery: $BYE_WEEK_FATIGUE_DELTA")
                if (isMismatched) {
                    parts.add("Division geo mismatch: +${RealignmentPlayoffEngine.GEO_MISMATCH_WEEKLY_FATIGUE_PENALTY}")
                }
                if (coachDelta != 0) {
                    val sign = if (coachDelta > 0) "+" else ""
                    parts.add("${team.headCoach.scheme.displayName} coach: $sign$coachDelta")
                }
                baseDelta to parts.joinToString(" • ")
            } else {
                val oppId = if (match.homeTeamId == team.id) match.awayTeamId else match.homeTeamId
                computeMatchFatigueDelta(team, match, byId[oppId], isGeographicallyMismatched = isMismatched)
            }
            val prev = team.fatigue.coerceIn(0, 100)
            val next = (prev + delta).coerceIn(0, 100)
            breakdowns.add(
                FatigueUpdateBreakdown(
                    franchiseId = team.id,
                    teamName = team.teamFullName,
                    previousFatigue = prev,
                    delta = delta,
                    newFatigue = next,
                    reason = reason
                )
            )
            if (next > HIGH_FATIGUE_THRESHOLD && prev <= HIGH_FATIGUE_THRESHOLD) {
                headlines.add(
                    "FATIGUE REDLINE: ${team.teamFullName} hit $next/100 travel fatigue ($reason) — -4% match perf & 2x injury odds!"
                )
            }
            team.copy(fatigue = next)
        }

        return WeeklyFatigueSimulationResult(
            updatedFranchises = updated,
            breakdowns = breakdowns,
            headlines = headlines
        )
    }

    fun applyByeRecoveryAll(franchises: List<Franchise>): List<Franchise> =
        franchises.map { team ->
            team.copy(fatigue = (team.fatigue + BYE_WEEK_FATIGUE_DELTA).coerceIn(0, 100))
        }
}
