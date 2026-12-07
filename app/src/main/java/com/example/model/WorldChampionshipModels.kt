package com.example.model

import kotlin.random.Random

enum class WorldChampionshipFormat(
    val displayName: String,
    val shortBadge: String,
    val description: String,
    val accentHex: Long
) {
    NEUTRAL_SITE_WORLD_SUPER_BOWL(
        displayName = "Neutral-Site World Super Bowl",
        shortBadge = "World Super Bowl",
        description = "Regional champions collide in a single-game neutral-site World Championship with 2-week bye & Halftime Show auction.",
        accentHex = 0xFFFFB800
    ),
    BEST_OF_7_2_3_2(
        displayName = "2-3-2 Best-of-7 World Series",
        shortBadge = "2-3-2 Best-of-7",
        description = "Seven-game World Championship using a 2-3-2 home travel split (G1-G2, G6-G7 higher seed • G3-G5 overseas/opponent).",
        accentHex = 0xFF06B6D4
    ),
    HOST_CITY_FINAL_FOUR(
        displayName = "Host-City World Final Four",
        shortBadge = "Host Final Four",
        description = "Top 4 continental champions converge on one selected global host city for neutral-site Semifinals and World Final.",
        accentHex = 0xFF10B981
    )
}

enum class GlobalBroadcastTimeZone(
    val displayName: String,
    val shortCode: String,
    val broadcastRevenueMillions: Long,
    val globalFanbaseGainMillions: Double,
    val naFanSentimentBonus: Int,
    val overseasFanSentimentBonus: Int,
    val naTravelFatigueDelta: Int,
    val overseasTravelFatigueDelta: Int,
    val description: String
) {
    AMERICAS_PRIME_ET(
        displayName = "Americas Prime Time (8:00 PM ET)",
        shortCode = "ET Prime",
        broadcastRevenueMillions = 14L,
        globalFanbaseGainMillions = 0.25,
        naFanSentimentBonus = 4,
        overseasFanSentimentBonus = 0,
        naTravelFatigueDelta = 0,
        overseasTravelFatigueDelta = 4,
        description = "Maximizes US/Canada prime broadcast ad rates (+$14M TV, +4 NA sentiment); minor late-night window fatigue on overseas clubs."
    ),
    EUROPE_AFRICA_CET(
        displayName = "Europe & Atlantic Prime (8:00 PM CET)",
        shortCode = "CET Prime",
        broadcastRevenueMillions = 16L,
        globalFanbaseGainMillions = 0.50,
        naFanSentimentBonus = 1,
        overseasFanSentimentBonus = 5,
        naTravelFatigueDelta = 3,
        overseasTravelFatigueDelta = 0,
        description = "Unlocks European & UK prime-time audiences (+$16M TV, +0.5M fanbase, +5 Overseas sentiment)."
    ),
    ASIA_PACIFIC_JST(
        displayName = "Asia-Pacific Prime (8:00 PM JST)",
        shortCode = "JST Prime",
        broadcastRevenueMillions = 18L,
        globalFanbaseGainMillions = 0.70,
        naFanSentimentBonus = 1,
        overseasFanSentimentBonus = 6,
        naTravelFatigueDelta = 4,
        overseasTravelFatigueDelta = 0,
        description = "Surges Asia-Pacific streaming subscriptions (+$18M TV, +0.7M global fanbase, +6 Overseas hype)."
    ),
    GLOBAL_SIMULCAST_ROTATION(
        displayName = "Global Split Simulcast Window",
        shortCode = "Global Simulcast",
        broadcastRevenueMillions = 20L,
        globalFanbaseGainMillions = 0.85,
        naFanSentimentBonus = 3,
        overseasFanSentimentBonus = 4,
        naTravelFatigueDelta = 2,
        overseasTravelFatigueDelta = 2,
        description = "Coordinated multi-window global broadcast (+$20M TV, +0.85M global reach, balanced sentiment worldwide)."
    )
}

enum class WorldChampionshipStage(val label: String) {
    INACTIVE("Inactive"),
    REGIONAL_PLAYOFFS("Regional Playoffs"),
    WORLD_SEMIFINALS("World Semifinals"),
    WORLD_FINALS("World Championship Finals"),
    COMPLETED("World Champion Crowned")
}

data class RegionalChampionRecord(
    val regionKey: String,
    val regionLabel: String,
    val conference: Conference,
    val franchiseId: String,
    val franchiseName: String,
    val wins: Int,
    val losses: Int,
    val rosterRating: Int
)

data class WorldChampionshipState(
    val selectedFormat: WorldChampionshipFormat = WorldChampionshipFormat.NEUTRAL_SITE_WORLD_SUPER_BOWL,
    val selectedBroadcastTimeZone: GlobalBroadcastTimeZone = GlobalBroadcastTimeZone.GLOBAL_SIMULCAST_ROTATION,
    val isIntercontinentalEnabled: Boolean = false,
    val stage: WorldChampionshipStage = WorldChampionshipStage.INACTIVE,
    val regionalChampions: List<RegionalChampionRecord> = emptyList(),
    val selectedHostCityLabel: String? = null,
    val worldChampionId: String? = null,
    val worldChampionName: String? = null,
    val worldRunnerUpName: String? = null,
    val globalBroadcastRevenueMillions: Long = 0L,
    val lastWorldSummary: String = "When North American and Overseas conferences are active, regional playoffs unite in a World Championship."
)

data class WorldRegionalKickoffResult(
    val updatedWorldState: WorldChampionshipState,
    val initialMatches: List<GameMatch>,
    val initialSeries: List<PlayoffSeriesState>,
    val headline: String
)

data class WorldStageTransitionResult(
    val updatedWorldState: WorldChampionshipState,
    val nextMatches: List<GameMatch>,
    val nextSeries: List<PlayoffSeriesState>,
    val enterWorldSuperBowlBye: Boolean,
    val worldBracketCompleted: Boolean,
    val worldChampion: Franchise?,
    val worldRunnerUp: Franchise?,
    val headline: String
)

data class GlobalBroadcastBonusOutcome(
    val tvCashMillions: Long,
    val fanbaseGainMillions: Double,
    val updatedFranchises: List<Franchise>,
    val headline: String
)

object WorldChampionshipEngine {

    const val REGION_NA_KEY = "NORTH_AMERICA"

    private val recordComparator = compareByDescending<Franchise> { it.winPct }
        .thenByDescending { it.pointsFor - it.pointsAgainst }
        .thenByDescending { it.pointsFor }
        .thenByDescending { it.rosterRating }

    fun isHigherSeedHome232(gameNumber: Int): Boolean = gameNumber in setOf(1, 2, 6, 7)

    fun isDualHemisphereActive(
        franchises: List<Franchise>,
        enabledConferences: Set<Conference> = emptySet()
    ): Boolean {
        val hasNaClubs = franchises.any { !it.conference.isContinentalInternational }
        val hasOverseasClubs = franchises.any { it.conference.isContinentalInternational }
        if (!hasNaClubs || !hasOverseasClubs) return false
        return enabledConferences.isEmpty() ||
            (enabledConferences.any { !it.isContinentalInternational } &&
                enabledConferences.any { it.isContinentalInternational }) ||
            hasOverseasClubs
    }

    fun isRegionalRoundName(roundName: String): Boolean =
        roundName.contains("Regional", ignoreCase = true)

    fun isWorldRoundName(roundName: String): Boolean =
        roundName.startsWith("World ", ignoreCase = true)

    fun kickoffRegionalPlayoffs(
        week: Int,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        ruleBook: LeagueRuleBook,
        playoffSystemState: PlayoffSystemState,
        worldState: WorldChampionshipState
    ): WorldRegionalKickoffResult {
        val naTeams = franchises.filter { !it.conference.isContinentalInternational }.sortedWith(recordComparator)
        val overseasConfs = listOf(Conference.EUROPEAN, Conference.SOUTH_AMERICAN, Conference.ASIA_OCEANIA)
            .mapNotNull { conf ->
                val list = franchises.filter { it.conference == conf }.sortedWith(recordComparator)
                if (list.isNotEmpty()) conf to list else null
            }

        val autoChampions = mutableListOf<RegionalChampionRecord>()
        val openingMatchups = mutableListOf<Triple<String, Pair<Franchise, Franchise>, String>>()

        // North America regional bracket (top 4 -> Semis; 2-3 -> Final; 1 -> auto champion)
        when {
            naTeams.size >= 4 -> {
                openingMatchups.add(
                    Triple(
                        "NA Regional Semifinals",
                        naTeams[0] to naTeams[3],
                        "wc_reg_na_semi1"
                    )
                )
                openingMatchups.add(
                    Triple(
                        "NA Regional Semifinals",
                        naTeams[1] to naTeams[2],
                        "wc_reg_na_semi2"
                    )
                )
            }
            naTeams.size >= 2 -> {
                openingMatchups.add(
                    Triple(
                        "NA Regional Finals",
                        naTeams[0] to naTeams[1],
                        "wc_reg_na_finals"
                    )
                )
            }
            naTeams.size == 1 -> {
                val solo = naTeams.first()
                autoChampions.add(
                    RegionalChampionRecord(
                        regionKey = REGION_NA_KEY,
                        regionLabel = "North America",
                        conference = solo.conference,
                        franchiseId = solo.id,
                        franchiseName = solo.teamFullName,
                        wins = solo.wins,
                        losses = solo.losses,
                        rosterRating = solo.rosterRating
                    )
                )
            }
        }

        // Overseas regional conference brackets
        overseasConfs.forEach { (conf, teams) ->
            val regionLabel = conf.regionLabel
            when {
                overseasConfs.size == 1 && teams.size >= 4 -> {
                    openingMatchups.add(
                        Triple(
                            "$regionLabel Regional Semifinals",
                            teams[0] to teams[3],
                            "wc_reg_${conf.name.lowercase()}_semi1"
                        )
                    )
                    openingMatchups.add(
                        Triple(
                            "$regionLabel Regional Semifinals",
                            teams[1] to teams[2],
                            "wc_reg_${conf.name.lowercase()}_semi2"
                        )
                    )
                }
                teams.size >= 2 -> {
                    openingMatchups.add(
                        Triple(
                            "$regionLabel Regional Finals",
                            teams[0] to teams[1],
                            "wc_reg_${conf.name.lowercase()}_finals"
                        )
                    )
                }
                teams.size == 1 -> {
                    val solo = teams.first()
                    autoChampions.add(
                        RegionalChampionRecord(
                            regionKey = conf.name,
                            regionLabel = regionLabel,
                            conference = conf,
                            franchiseId = solo.id,
                            franchiseName = solo.teamFullName,
                            wins = solo.wins,
                            losses = solo.losses,
                            rosterRating = solo.rosterRating
                        )
                    )
                }
            }
        }

        val useSeries = playoffSystemState.seriesFormat == PlayoffSeriesFormat.BEST_OF_7_SERIES
        val generatedSeries = mutableListOf<PlayoffSeriesState>()
        val rawMatches = mutableListOf<GameMatch>()

        openingMatchups.forEach { (roundName, pair, matchId) ->
            val (high, low) = pair
            if (useSeries) {
                val (sList, mList) = PlayoffSystemEngine.buildSeriesForRound(
                    roundName = roundName,
                    roundIndex = 1,
                    week = week,
                    matchups = listOf(high to low),
                    rivalries = rivalries,
                    cities = cities,
                    ruleBook = ruleBook,
                    playoffSystemState = playoffSystemState,
                    allFranchises = franchises,
                    homePattern = SeriesHomePattern.PATTERN_2_2_1_1_1
                )
                generatedSeries.addAll(sList)
                rawMatches.addAll(mList)
            } else {
                val confRule = PlayoffSystemEngine.resolveHomeConferenceRule(high, ruleBook, playoffSystemState)
                rawMatches.add(
                    GameMatch(
                        id = matchId,
                        week = week,
                        homeTeamId = high.id,
                        awayTeamId = low.id,
                        roundName = roundName,
                        conferenceRuleNote = confRule?.let { "${high.conference.shortCode} Home Rules: ${it.ruleTitle}" } ?: ""
                    )
                )
            }
        }

        val annotated = RivalryEngine.annotateMatchesWithRivalries(
            matches = rawMatches,
            franchises = franchises,
            rivalries = rivalries,
            cities = cities,
            isPlayoffs = true
        )
        val regionLabels = (listOf("North America") + overseasConfs.map { it.first.regionLabel }).joinToString(" & ")
        val summary = "REGIONAL PLAYOFFS OPEN ($regionLabels): Champions advance to the ${worldState.selectedFormat.displayName} (${worldState.selectedBroadcastTimeZone.shortCode})."
        return WorldRegionalKickoffResult(
            updatedWorldState = worldState.copy(
                isIntercontinentalEnabled = true,
                stage = WorldChampionshipStage.REGIONAL_PLAYOFFS,
                regionalChampions = autoChampions,
                selectedHostCityLabel = playoffSystemState.selectedHostBid?.let { "${it.cityName} (${it.stadiumName})" },
                worldChampionId = null,
                worldChampionName = null,
                worldRunnerUpName = null,
                globalBroadcastRevenueMillions = 0L,
                lastWorldSummary = summary
            ),
            initialMatches = annotated,
            initialSeries = generatedSeries,
            headline = summary
        )
    }

    fun advanceIntercontinentalPlayoffs(
        worldState: WorldChampionshipState,
        allMatchesSoFar: List<GameMatch>,
        justPlayedMatches: List<GameMatch>,
        activeSeries: List<PlayoffSeriesState>,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        ruleBook: LeagueRuleBook,
        playoffSystemState: PlayoffSystemState,
        nextWeek: Int
    ): WorldStageTransitionResult {
        val teamById = franchises.associateBy { it.id }
        val hostBid = playoffSystemState.selectedHostBid
        val hostVenueLabel = hostBid?.let { "${it.stadiumName} (${it.cityName})" } ?: "Global Neutral Stadium"

        if (worldState.stage == WorldChampionshipStage.REGIONAL_PLAYOFFS) {
            val updatedRegionalChamps = worldState.regionalChampions.toMutableList()
            val newlyScheduledMatches = mutableListOf<GameMatch>()
            val newlyScheduledSeries = mutableListOf<PlayoffSeriesState>()
            val useRegionalSeries = playoffSystemState.seriesFormat == PlayoffSeriesFormat.BEST_OF_7_SERIES

            // Check newly completed Regional Finals (series or single-elim)
            val completedRegFinals = if (useRegionalSeries) {
                activeSeries.filter {
                    it.isComplete && it.roundName.contains("Regional Finals", ignoreCase = true)
                }.mapNotNull { ser ->
                    teamById[ser.winnerTeamId]?.let { winner -> ser.roundName to winner }
                }
            } else {
                justPlayedMatches.filter {
                    it.isPlayed && it.roundName.contains("Regional Finals", ignoreCase = true)
                }.mapNotNull { m ->
                    val wId = if (m.homeScore > m.awayScore) m.homeTeamId else m.awayTeamId
                    teamById[wId]?.let { winner -> m.roundName to winner }
                }
            }

            completedRegFinals.forEach { (rName, winner) ->
                val isNa = rName.startsWith("NA ", ignoreCase = true)
                val key = if (isNa) REGION_NA_KEY else winner.conference.name
                val label = if (isNa) "North America" else winner.conference.regionLabel
                if (updatedRegionalChamps.none { it.regionKey == key }) {
                    updatedRegionalChamps.add(
                        RegionalChampionRecord(
                            regionKey = key,
                            regionLabel = label,
                            conference = winner.conference,
                            franchiseId = winner.id,
                            franchiseName = winner.teamFullName,
                            wins = winner.wins,
                            losses = winner.losses,
                            rosterRating = winner.rosterRating
                        )
                    )
                }
            }

            // Check if any Regional Semifinals completed and still need their Regional Final
            val completedSemiGroups = if (useRegionalSeries) {
                activeSeries.filter {
                    it.isComplete && it.roundName.contains("Regional Semifinals", ignoreCase = true)
                }.groupBy { it.roundName }
            } else {
                justPlayedMatches.filter {
                    it.isPlayed && it.roundName.contains("Regional Semifinals", ignoreCase = true)
                }.groupBy { it.roundName }
            }

            completedSemiGroups.forEach { (semiName, entries) ->
                val targetFinalName = semiName.replace("Regional Semifinals", "Regional Finals", ignoreCase = true)
                val alreadyExists = allMatchesSoFar.any {
                    it.roundName.startsWith(targetFinalName, ignoreCase = true)
                }
                if (!alreadyExists) {
                    val winners = if (useRegionalSeries) {
                        @Suppress("UNCHECKED_CAST")
                        (entries as List<PlayoffSeriesState>).mapNotNull { teamById[it.winnerTeamId] }
                    } else {
                        @Suppress("UNCHECKED_CAST")
                        (entries as List<GameMatch>).mapNotNull { m ->
                            teamById[if (m.homeScore > m.awayScore) m.homeTeamId else m.awayTeamId]
                        }
                    }.distinctBy { it.id }.sortedWith(recordComparator)
                    if (winners.size >= 2) {
                        val h = winners[0]
                        val a = winners[1]
                        if (useRegionalSeries) {
                            val (sList, mList) = PlayoffSystemEngine.buildSeriesForRound(
                                roundName = targetFinalName,
                                roundIndex = 2,
                                week = nextWeek,
                                matchups = listOf(h to a),
                                rivalries = rivalries,
                                cities = cities,
                                ruleBook = ruleBook,
                                playoffSystemState = playoffSystemState,
                                allFranchises = franchises,
                                homePattern = SeriesHomePattern.PATTERN_2_2_1_1_1
                            )
                            newlyScheduledSeries.addAll(sList)
                            newlyScheduledMatches.addAll(mList)
                        } else {
                            val confRule = PlayoffSystemEngine.resolveHomeConferenceRule(h, ruleBook, playoffSystemState)
                            newlyScheduledMatches.add(
                                GameMatch(
                                    id = "wc_reg_fin_${targetFinalName.lowercase().replace(" ", "_")}",
                                    week = nextWeek,
                                    homeTeamId = h.id,
                                    awayTeamId = a.id,
                                    roundName = targetFinalName,
                                    conferenceRuleNote = confRule?.let { "${h.conference.shortCode} Home Rules: ${it.ruleTitle}" } ?: ""
                                )
                            )
                        }
                    }
                }
            }

            val unplayedExistingRegional = allMatchesSoFar.filter { !it.isPlayed && isRegionalRoundName(it.roundName) }
            val incompleteExistingSeries = activeSeries.filter { !it.isComplete }

            if (unplayedExistingRegional.isNotEmpty() || incompleteExistingSeries.isNotEmpty() || newlyScheduledMatches.isNotEmpty()) {
                val carryForwardSeries = if (useRegionalSeries) {
                    val nextOfIncomplete = incompleteExistingSeries.mapNotNull { s ->
                        PlayoffSystemEngine.buildNextGameForSeries(
                            series = s,
                            nextWeek = nextWeek,
                            franchises = franchises,
                            rivalries = rivalries,
                            cities = cities,
                            ruleBook = ruleBook,
                            playoffSystemState = playoffSystemState
                        )
                    }
                    newlyScheduledMatches.addAll(nextOfIncomplete)
                    val updatedIncomplete = incompleteExistingSeries.map { s ->
                        val ng = nextOfIncomplete.find { it.seriesId == s.seriesId }
                        if (ng != null) s.copy(gameMatchIds = (s.gameMatchIds + ng.id).distinct()) else s
                    }
                    updatedIncomplete + newlyScheduledSeries
                } else emptyList()

                val annotated = RivalryEngine.annotateMatchesWithRivalries(
                    matches = newlyScheduledMatches,
                    franchises = franchises,
                    rivalries = rivalries,
                    cities = cities,
                    isPlayoffs = true
                )
                val hl = if (newlyScheduledMatches.isNotEmpty()) {
                    "Regional Playoffs advance (${newlyScheduledMatches.first().roundName.substringBefore(" • ")})!"
                } else {
                    "Regional Playoffs continue!"
                }
                return WorldStageTransitionResult(
                    updatedWorldState = worldState.copy(
                        regionalChampions = updatedRegionalChamps,
                        lastWorldSummary = hl
                    ),
                    nextMatches = annotated,
                    nextSeries = carryForwardSeries,
                    enterWorldSuperBowlBye = false,
                    worldBracketCompleted = false,
                    worldChampion = null,
                    worldRunnerUp = null,
                    headline = hl
                )
            }

            // All regional champions are decided -> transition to World Championship!
            val champTeams = updatedRegionalChamps.mapNotNull { teamById[it.franchiseId] }
                .distinctBy { it.id }
                .sortedWith(recordComparator)
            return buildWorldKickoffFromChampions(
                worldState = worldState.copy(regionalChampions = updatedRegionalChamps),
                champTeams = champTeams,
                allFranchises = franchises,
                rivalries = rivalries,
                cities = cities,
                ruleBook = ruleBook,
                playoffSystemState = playoffSystemState,
                hostVenueLabel = hostVenueLabel,
                nextWeek = nextWeek
            )
        }

        if (worldState.stage == WorldChampionshipStage.WORLD_SEMIFINALS) {
            val semiWinners = justPlayedMatches.filter { it.isPlayed }.mapNotNull { m ->
                teamById[if (m.homeScore > m.awayScore) m.homeTeamId else m.awayTeamId]
            }.distinctBy { it.id }.sortedWith(recordComparator)
            val finalists = if (semiWinners.size >= 2) {
                semiWinners[0] to semiWinners[1]
            } else {
                val champs = worldState.regionalChampions.mapNotNull { teamById[it.franchiseId] }.sortedWith(recordComparator)
                val first = semiWinners.firstOrNull() ?: champs.first()
                val second = champs.firstOrNull { it.id != first.id } ?: franchises.first { it.id != first.id }
                first to second
            }
            val (high, low) = finalists
            return when (worldState.selectedFormat) {
                WorldChampionshipFormat.BEST_OF_7_2_3_2 -> {
                    val (seriesList, game1Matches) = PlayoffSystemEngine.buildSeriesForRound(
                        roundName = "World Championship Finals (2-3-2)",
                        roundIndex = 4,
                        week = nextWeek,
                        matchups = listOf(high to low),
                        rivalries = rivalries,
                        cities = cities,
                        ruleBook = ruleBook,
                        playoffSystemState = playoffSystemState,
                        allFranchises = franchises,
                        homePattern = SeriesHomePattern.PATTERN_2_3_2
                    )
                    val hl = "WORLD CHAMPIONSHIP (2-3-2 BEST-OF-7): ${high.teamFullName} vs ${low.teamFullName} tips off (${worldState.selectedBroadcastTimeZone.shortCode})!"
                    WorldStageTransitionResult(
                        updatedWorldState = worldState.copy(
                            stage = WorldChampionshipStage.WORLD_FINALS,
                            lastWorldSummary = hl
                        ),
                        nextMatches = game1Matches,
                        nextSeries = seriesList,
                        enterWorldSuperBowlBye = false,
                        worldBracketCompleted = false,
                        worldChampion = null,
                        worldRunnerUp = null,
                        headline = hl
                    )
                }
                WorldChampionshipFormat.HOST_CITY_FINAL_FOUR -> {
                    val finMatch = RivalryEngine.annotateMatchesWithRivalries(
                        matches = listOf(
                            GameMatch(
                                id = "world_final_four_championship",
                                week = nextWeek,
                                homeTeamId = high.id,
                                awayTeamId = low.id,
                                roundName = "World Final Four Championship",
                                internationalVenueLabel = hostVenueLabel
                            )
                        ),
                        franchises = franchises,
                        rivalries = rivalries,
                        cities = cities,
                        isPlayoffs = true
                    )
                    val hl = "HOST-CITY FINAL FOUR CHAMPIONSHIP ($hostVenueLabel): ${high.teamFullName} vs ${low.teamFullName}!"
                    WorldStageTransitionResult(
                        updatedWorldState = worldState.copy(
                            stage = WorldChampionshipStage.WORLD_FINALS,
                            selectedHostCityLabel = hostVenueLabel,
                            lastWorldSummary = hl
                        ),
                        nextMatches = finMatch,
                        nextSeries = emptyList(),
                        enterWorldSuperBowlBye = true,
                        worldBracketCompleted = false,
                        worldChampion = null,
                        worldRunnerUp = null,
                        headline = hl
                    )
                }
                WorldChampionshipFormat.NEUTRAL_SITE_WORLD_SUPER_BOWL -> {
                    val sbMatch = RivalryEngine.annotateMatchesWithRivalries(
                        matches = listOf(
                            GameMatch(
                                id = "world_super_bowl_finals",
                                week = nextWeek,
                                homeTeamId = high.id,
                                awayTeamId = low.id,
                                roundName = "World Super Bowl Finals",
                                internationalVenueLabel = hostVenueLabel
                            )
                        ),
                        franchises = franchises,
                        rivalries = rivalries,
                        cities = cities,
                        isPlayoffs = true
                    )
                    val hl = "WORLD SUPER BOWL ($hostVenueLabel): ${high.teamFullName} vs ${low.teamFullName} set after 2-week Bye!"
                    WorldStageTransitionResult(
                        updatedWorldState = worldState.copy(
                            stage = WorldChampionshipStage.WORLD_FINALS,
                            selectedHostCityLabel = hostVenueLabel,
                            lastWorldSummary = hl
                        ),
                        nextMatches = sbMatch,
                        nextSeries = emptyList(),
                        enterWorldSuperBowlBye = true,
                        worldBracketCompleted = false,
                        worldChampion = null,
                        worldRunnerUp = null,
                        headline = hl
                    )
                }
            }
        }

        // stage == WORLD_FINALS
        if (worldState.selectedFormat == WorldChampionshipFormat.BEST_OF_7_2_3_2) {
            val worldSeries = activeSeries.firstOrNull { !it.isComplete }
            if (worldSeries != null) {
                val nextGame = PlayoffSystemEngine.buildNextGameForSeries(
                    series = worldSeries,
                    nextWeek = nextWeek,
                    franchises = franchises,
                    rivalries = rivalries,
                    cities = cities,
                    ruleBook = ruleBook,
                    playoffSystemState = playoffSystemState
                )
                val updatedSeries = activeSeries.map { s ->
                    if (s.seriesId == worldSeries.seriesId && nextGame != null) {
                        s.copy(gameMatchIds = (s.gameMatchIds + nextGame.id).distinct())
                    } else s
                }
                val hl = "World Finals (2-3-2): ${worldSeries.leaderLabel()} • Next: Game ${worldSeries.nextGameNumber}"
                return WorldStageTransitionResult(
                    updatedWorldState = worldState.copy(lastWorldSummary = hl),
                    nextMatches = listOfNotNull(nextGame),
                    nextSeries = updatedSeries,
                    enterWorldSuperBowlBye = false,
                    worldBracketCompleted = false,
                    worldChampion = null,
                    worldRunnerUp = null,
                    headline = hl
                )
            }
            val finishedSeries = activeSeries.lastOrNull()
            val finMatch = justPlayedMatches.lastOrNull()
            val champ = teamById[finishedSeries?.winnerTeamId]
                ?: finMatch?.let { m -> teamById[if (m.homeScore > m.awayScore) m.homeTeamId else m.awayTeamId] }
            val runner = teamById[finishedSeries?.loserTeamId]
                ?: finMatch?.let { m -> teamById[if (m.homeScore > m.awayScore) m.awayTeamId else m.homeTeamId] }
            val hl = "WORLD CHAMPION CROWNED (2-3-2): ${champ?.teamFullName ?: "World Champion"} lift the Global Apex Trophy!"
            return WorldStageTransitionResult(
                updatedWorldState = worldState.copy(
                    stage = WorldChampionshipStage.COMPLETED,
                    worldChampionId = champ?.id,
                    worldChampionName = champ?.teamFullName,
                    worldRunnerUpName = runner?.teamFullName,
                    lastWorldSummary = hl
                ),
                nextMatches = emptyList(),
                nextSeries = emptyList(),
                enterWorldSuperBowlBye = false,
                worldBracketCompleted = true,
                worldChampion = champ,
                worldRunnerUp = runner,
                headline = hl
            )
        } else {
            val finMatch = justPlayedMatches.lastOrNull()
            val champ = finMatch?.let { m -> teamById[if (m.homeScore > m.awayScore) m.homeTeamId else m.awayTeamId] }
            val runner = finMatch?.let { m -> teamById[if (m.homeScore > m.awayScore) m.awayTeamId else m.homeTeamId] }
            val hl = "WORLD CHAMPION CROWNED (${worldState.selectedFormat.shortBadge}): ${champ?.teamFullName ?: "World Champion"} conquer the globe!"
            return WorldStageTransitionResult(
                updatedWorldState = worldState.copy(
                    stage = WorldChampionshipStage.COMPLETED,
                    worldChampionId = champ?.id,
                    worldChampionName = champ?.teamFullName,
                    worldRunnerUpName = runner?.teamFullName,
                    lastWorldSummary = hl
                ),
                nextMatches = emptyList(),
                nextSeries = emptyList(),
                enterWorldSuperBowlBye = false,
                worldBracketCompleted = true,
                worldChampion = champ,
                worldRunnerUp = runner,
                headline = hl
            )
        }
    }

    private fun buildWorldKickoffFromChampions(
        worldState: WorldChampionshipState,
        champTeams: List<Franchise>,
        allFranchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        ruleBook: LeagueRuleBook,
        playoffSystemState: PlayoffSystemState,
        hostVenueLabel: String,
        nextWeek: Int
    ): WorldStageTransitionResult {
        val sortedPool = allFranchises.sortedWith(recordComparator)
        val champIds = champTeams.map { it.id }.toSet()

        return when (worldState.selectedFormat) {
            WorldChampionshipFormat.HOST_CITY_FINAL_FOUR -> {
                val finalFourField = (champTeams + sortedPool.filter { it.id !in champIds })
                    .distinctBy { it.id }
                    .take(if (allFranchises.size >= 4) 4 else 2)
                if (finalFourField.size >= 4) {
                    val semiMatches = RivalryEngine.annotateMatchesWithRivalries(
                        matches = listOf(
                            GameMatch(
                                id = "world_ff_semi1",
                                week = nextWeek,
                                homeTeamId = finalFourField[0].id,
                                awayTeamId = finalFourField[3].id,
                                roundName = "World Final Four Semifinals",
                                internationalVenueLabel = hostVenueLabel
                            ),
                            GameMatch(
                                id = "world_ff_semi2",
                                week = nextWeek,
                                homeTeamId = finalFourField[1].id,
                                awayTeamId = finalFourField[2].id,
                                roundName = "World Final Four Semifinals",
                                internationalVenueLabel = hostVenueLabel
                            )
                        ),
                        franchises = allFranchises,
                        rivalries = rivalries,
                        cities = cities,
                        isPlayoffs = true
                    )
                    val hl = "HOST-CITY WORLD FINAL FOUR ($hostVenueLabel): Regional Champions unite (${finalFourField.joinToString(" • ") { it.nickname }})!"
                    WorldStageTransitionResult(
                        updatedWorldState = worldState.copy(
                            stage = WorldChampionshipStage.WORLD_SEMIFINALS,
                            selectedHostCityLabel = hostVenueLabel,
                            lastWorldSummary = hl
                        ),
                        nextMatches = semiMatches,
                        nextSeries = emptyList(),
                        enterWorldSuperBowlBye = false,
                        worldBracketCompleted = false,
                        worldChampion = null,
                        worldRunnerUp = null,
                        headline = hl
                    )
                } else {
                    val h = finalFourField[0]
                    val a = finalFourField.getOrNull(1) ?: sortedPool.first { it.id != h.id }
                    val fin = RivalryEngine.annotateMatchesWithRivalries(
                        matches = listOf(
                            GameMatch(
                                id = "world_final_four_championship",
                                week = nextWeek,
                                homeTeamId = h.id,
                                awayTeamId = a.id,
                                roundName = "World Final Four Championship",
                                internationalVenueLabel = hostVenueLabel
                            )
                        ),
                        franchises = allFranchises,
                        rivalries = rivalries,
                        cities = cities,
                        isPlayoffs = true
                    )
                    val hl = "HOST-CITY WORLD FINAL ($hostVenueLabel): ${h.teamFullName} vs ${a.teamFullName}!"
                    WorldStageTransitionResult(
                        updatedWorldState = worldState.copy(
                            stage = WorldChampionshipStage.WORLD_FINALS,
                            selectedHostCityLabel = hostVenueLabel,
                            lastWorldSummary = hl
                        ),
                        nextMatches = fin,
                        nextSeries = emptyList(),
                        enterWorldSuperBowlBye = true,
                        worldBracketCompleted = false,
                        worldChampion = null,
                        worldRunnerUp = null,
                        headline = hl
                    )
                }
            }
            WorldChampionshipFormat.BEST_OF_7_2_3_2 -> {
                if (champTeams.size >= 3) {
                    val semis = if (champTeams.size >= 4) {
                        listOf(champTeams[0] to champTeams[3], champTeams[1] to champTeams[2])
                    } else {
                        listOf(champTeams[1] to champTeams[2])
                    }
                    val semiMatches = RivalryEngine.annotateMatchesWithRivalries(
                        matches = semis.mapIndexed { idx, (h, a) ->
                            GameMatch(
                                id = "world_semi_${idx + 1}",
                                week = nextWeek,
                                homeTeamId = h.id,
                                awayTeamId = a.id,
                                roundName = "World Championship Semifinals"
                            )
                        },
                        franchises = allFranchises,
                        rivalries = rivalries,
                        cities = cities,
                        isPlayoffs = true
                    )
                    val hl = "WORLD CHAMPIONSHIP SEMIFINALS: Regional champions battle for the 2-3-2 World Finals!"
                    WorldStageTransitionResult(
                        updatedWorldState = worldState.copy(
                            stage = WorldChampionshipStage.WORLD_SEMIFINALS,
                            lastWorldSummary = hl
                        ),
                        nextMatches = semiMatches,
                        nextSeries = emptyList(),
                        enterWorldSuperBowlBye = false,
                        worldBracketCompleted = false,
                        worldChampion = null,
                        worldRunnerUp = null,
                        headline = hl
                    )
                } else {
                    val h = champTeams.getOrNull(0) ?: sortedPool[0]
                    val a = champTeams.getOrNull(1) ?: sortedPool.first { it.id != h.id }
                    val (seriesList, game1Matches) = PlayoffSystemEngine.buildSeriesForRound(
                        roundName = "World Championship Finals (2-3-2)",
                        roundIndex = 4,
                        week = nextWeek,
                        matchups = listOf(h to a),
                        rivalries = rivalries,
                        cities = cities,
                        ruleBook = ruleBook,
                        playoffSystemState = playoffSystemState,
                        allFranchises = allFranchises,
                        homePattern = SeriesHomePattern.PATTERN_2_3_2
                    )
                    val hl = "WORLD CHAMPIONSHIP (2-3-2 BEST-OF-7): ${h.teamFullName} vs ${a.teamFullName}!"
                    WorldStageTransitionResult(
                        updatedWorldState = worldState.copy(
                            stage = WorldChampionshipStage.WORLD_FINALS,
                            lastWorldSummary = hl
                        ),
                        nextMatches = game1Matches,
                        nextSeries = seriesList,
                        enterWorldSuperBowlBye = false,
                        worldBracketCompleted = false,
                        worldChampion = null,
                        worldRunnerUp = null,
                        headline = hl
                    )
                }
            }
            WorldChampionshipFormat.NEUTRAL_SITE_WORLD_SUPER_BOWL -> {
                if (champTeams.size >= 3) {
                    val semis = if (champTeams.size >= 4) {
                        listOf(champTeams[0] to champTeams[3], champTeams[1] to champTeams[2])
                    } else {
                        listOf(champTeams[1] to champTeams[2])
                    }
                    val semiMatches = RivalryEngine.annotateMatchesWithRivalries(
                        matches = semis.mapIndexed { idx, (h, a) ->
                            GameMatch(
                                id = "world_sb_semi_${idx + 1}",
                                week = nextWeek,
                                homeTeamId = h.id,
                                awayTeamId = a.id,
                                roundName = "World Championship Semifinals"
                            )
                        },
                        franchises = allFranchises,
                        rivalries = rivalries,
                        cities = cities,
                        isPlayoffs = true
                    )
                    val hl = "WORLD SEMIFINALS: Regional champions compete for a spot in the Neutral-Site World Super Bowl!"
                    WorldStageTransitionResult(
                        updatedWorldState = worldState.copy(
                            stage = WorldChampionshipStage.WORLD_SEMIFINALS,
                            selectedHostCityLabel = hostVenueLabel,
                            lastWorldSummary = hl
                        ),
                        nextMatches = semiMatches,
                        nextSeries = emptyList(),
                        enterWorldSuperBowlBye = false,
                        worldBracketCompleted = false,
                        worldChampion = null,
                        worldRunnerUp = null,
                        headline = hl
                    )
                } else {
                    val h = champTeams.getOrNull(0) ?: sortedPool[0]
                    val a = champTeams.getOrNull(1) ?: sortedPool.first { it.id != h.id }
                    val sbMatch = RivalryEngine.annotateMatchesWithRivalries(
                        matches = listOf(
                            GameMatch(
                                id = "world_super_bowl_finals",
                                week = nextWeek,
                                homeTeamId = h.id,
                                awayTeamId = a.id,
                                roundName = "World Super Bowl Finals",
                                internationalVenueLabel = hostVenueLabel
                            )
                        ),
                        franchises = allFranchises,
                        rivalries = rivalries,
                        cities = cities,
                        isPlayoffs = true
                    )
                    val hl = "NEUTRAL-SITE WORLD SUPER BOWL ($hostVenueLabel): ${h.teamFullName} vs ${a.teamFullName}!"
                    WorldStageTransitionResult(
                        updatedWorldState = worldState.copy(
                            stage = WorldChampionshipStage.WORLD_FINALS,
                            selectedHostCityLabel = hostVenueLabel,
                            lastWorldSummary = hl
                        ),
                        nextMatches = sbMatch,
                        nextSeries = emptyList(),
                        enterWorldSuperBowlBye = true,
                        worldBracketCompleted = false,
                        worldChampion = null,
                        worldRunnerUp = null,
                        headline = hl
                    )
                }
            }
        }
    }

    fun applyGlobalBroadcastWindow(
        timeZone: GlobalBroadcastTimeZone,
        franchises: List<Franchise>,
        participatingTeamIds: Set<String>
    ): GlobalBroadcastBonusOutcome {
        val updated = franchises.map { team ->
            val isNa = !team.conference.isContinentalInternational
            val sentimentGain = if (isNa) timeZone.naFanSentimentBonus else timeZone.overseasFanSentimentBonus
            val fatigueAdj = if (team.id in participatingTeamIds) {
                if (isNa) timeZone.naTravelFatigueDelta else timeZone.overseasTravelFatigueDelta
            } else 0
            team.copy(
                fanMorale = (team.fanMorale + sentimentGain).coerceIn(5, 100),
                fanLoyalty = (team.fanLoyalty + (sentimentGain / 2)).coerceIn(5, 100),
                fatigue = (team.fatigue + fatigueAdj).coerceIn(0, 100)
            )
        }
        val hl = "GLOBAL BROADCAST (${timeZone.shortCode}): +$${timeZone.broadcastRevenueMillions}M TV windfall & +${timeZone.globalFanbaseGainMillions}M worldwide viewers!"
        return GlobalBroadcastBonusOutcome(
            tvCashMillions = timeZone.broadcastRevenueMillions,
            fanbaseGainMillions = timeZone.globalFanbaseGainMillions,
            updatedFranchises = updated,
            headline = hl
        )
    }
}
