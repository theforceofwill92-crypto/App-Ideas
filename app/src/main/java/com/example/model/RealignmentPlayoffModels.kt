package com.example.model

import com.example.data.InitialLeagueData
import kotlin.math.roundToInt

enum class DivisionCountPreset(
    val count: Int,
    val label: String,
    val subtitle: String
) {
    FOUR(4, "4 Divisions", "Compact 4-division structure with deeper division schedules"),
    SIX(6, "6 Divisions", "Classic 6-division league balance"),
    EIGHT(8, "8 Divisions", "Expanded 8-division pods for larger/global leagues");

    companion object {
        fun fromCount(count: Int): DivisionCountPreset = when {
            count <= 4 -> FOUR
            count >= 8 -> EIGHT
            else -> SIX
        }
    }
}

enum class PlayoffFormatPreset(
    val id: String,
    val title: String,
    val badge: String,
    val summary: String,
    val tvCashLabel: String,
    val playoffTvMultiplier: Double,
    val fanSentimentDelta: Int,
    val puristDieHardBonus: Int,
    val ownerApprovalDelta: Int,
    val unionHappinessDelta: Int,
    val accentColorHex: Long
) {
    DIVISION_WINNERS_ONLY(
        id = "preset_division_winners_only",
        title = "Division Winners Only",
        badge = "Purist Traditional",
        summary = "Only division champions qualify with zero wild cards. Low playoff TV payouts, but traditionalist fans love the regular-season stakes.",
        tvCashLabel = "Low TV Cash (-35%)",
        playoffTvMultiplier = 0.65,
        fanSentimentDelta = 6,
        puristDieHardBonus = 9,
        ownerApprovalDelta = -2,
        unionHappinessDelta = 0,
        accentColorHex = 0xFF06B6D4
    ),
    STANDARD_WILD_CARD(
        id = "preset_standard_wild_card",
        title = "Standard Wild Card",
        badge = "Balanced Format",
        summary = "Division winners plus wild-card contenders; top #1 and #2 seeds earn coveted first-round byes with balanced TV cash and hype.",
        tvCashLabel = "Balanced TV & Hype",
        playoffTvMultiplier = 1.0,
        fanSentimentDelta = 0,
        puristDieHardBonus = 0,
        ownerApprovalDelta = 0,
        unionHappinessDelta = 0,
        accentColorHex = 0xFFFFB800
    ),
    EXPANDED_14_TEAM_BRACKET(
        id = "preset_expanded_14_team",
        title = "Expanded 14-Team Bracket",
        badge = "+25% Playoff TV",
        summary = "14 teams battle in an expanded postseason (seeds #1/#2 get opening byes). +25% Playoff TV revenue & owner cheer, -6 Union Happiness.",
        tvCashLabel = "+25% Playoff TV Rev",
        playoffTvMultiplier = 1.25,
        fanSentimentDelta = 0,
        puristDieHardBonus = -2,
        ownerApprovalDelta = 6,
        unionHappinessDelta = -6,
        accentColorHex = 0xFF10B981
    );

    fun toPlayoffRules(
        activeDivisionCount: Int,
        teamCount: Int,
        seriesFormat: PlayoffSeriesFormat = PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL
    ): PlayoffRules {
        val safeDivs = activeDivisionCount.coerceAtLeast(2)
        return when (this) {
            DIVISION_WINNERS_ONLY -> PlayoffRules(
                fieldSize = safeDivs,
                qualificationMode = PlayoffQualificationMode.DIVISION_CHAMPIONS_SHOWCASE,
                divisionWinnersAutoBerth = true,
                seedingMethod = PlayoffSeedingMethod.DIVISION_WINNERS_FIRST,
                firstRoundByesCount = 0,
                playInTournamentEnabled = false,
                seriesFormat = seriesFormat
            )
            STANDARD_WILD_CARD -> {
                val standardSize = if (teamCount >= 16) 10 else 6
                PlayoffRules(
                    fieldSize = standardSize,
                    qualificationMode = PlayoffQualificationMode.CONFERENCE_SPLIT,
                    divisionWinnersAutoBerth = true,
                    seedingMethod = PlayoffSeedingMethod.DIVISION_WINNERS_FIRST,
                    firstRoundByesCount = 2,
                    playInTournamentEnabled = false,
                    seriesFormat = seriesFormat
                )
            }
            EXPANDED_14_TEAM_BRACKET -> PlayoffRules(
                fieldSize = 14,
                qualificationMode = PlayoffQualificationMode.CONFERENCE_CHAMPIONS_WILD_CARD,
                divisionWinnersAutoBerth = true,
                seedingMethod = PlayoffSeedingMethod.DIVISION_WINNERS_FIRST,
                firstRoundByesCount = 2,
                playInTournamentEnabled = true,
                seriesFormat = seriesFormat
            )
        }
    }
}

data class LeagueDivision(
    val id: String,
    val name: String,
    val shortCode: String,
    val conference: Conference,
    val expectedRegions: Set<String>,
    val legacyDivision: Division
)

enum class RealignmentWarningType(val label: String) {
    GEOGRAPHIC_MISMATCH("Geographic Mismatch"),
    HISTORIC_RIVAL_SEPARATED("Historic Rivals Separated"),
    OVERSEAS_COASTAL_TRAVEL("Overseas Travel Warning")
}

data class RealignmentWarning(
    val id: String,
    val type: RealignmentWarningType,
    val franchiseId: String,
    val secondaryFranchiseId: String? = null,
    val title: String,
    val description: String,
    val penaltySummary: String
)

data class RealignmentPlayoffState(
    val enabledConferences: Set<Conference> = setOf(Conference.EASTERN, Conference.WESTERN),
    val targetDivisionCount: Int = 6,
    val divisions: List<LeagueDivision> = RealignmentPlayoffEngine.buildDivisionsFor(
        targetDivisionCount = 6,
        enabledConferences = setOf(Conference.EASTERN, Conference.WESTERN)
    ),
    val selectedPlayoffPreset: PlayoffFormatPreset = PlayoffFormatPreset.STANDARD_WILD_CARD,
    val warnings: List<RealignmentWarning> = emptyList(),
    val geoMismatchPenalizedTeamIds: Set<String> = emptySet(),
    val separatedRivalryPenalizedIds: Set<String> = emptySet(),
    val appliedPlayoffPreset: PlayoffFormatPreset = PlayoffFormatPreset.STANDARD_WILD_CARD
) {
    val mismatchedTeamIds: Set<String>
        get() = warnings.filter { it.type == RealignmentWarningType.GEOGRAPHIC_MISMATCH }
            .map { it.franchiseId }
            .toSet()

    val separatedRivalryIds: Set<String>
        get() = warnings.filter { it.type == RealignmentWarningType.HISTORIC_RIVAL_SEPARATED }
            .map { it.id.removePrefix("warn_riv_") }
            .toSet()
}

object RealignmentPlayoffEngine {

    const val GEO_MISMATCH_WEEKLY_FATIGUE_PENALTY = 10
    const val GEO_MISMATCH_OWNER_APPROVAL_PENALTY = 8
    const val RIVAL_SEPARATED_FAN_SENTIMENT_PENALTY = 5

    private val naFourDivisions = listOf(
        LeagueDivision(
            id = "ATLANTIC",
            name = "Atlantic Division",
            shortCode = "ATL",
            conference = Conference.EASTERN,
            expectedRegions = setOf(TravelFatigueMarketEngine.REGION_EAST),
            legacyDivision = Division.ATLANTIC
        ),
        LeagueDivision(
            id = "CENTRAL",
            name = "Central Division",
            shortCode = "CEN",
            conference = Conference.EASTERN,
            expectedRegions = setOf(TravelFatigueMarketEngine.REGION_CENTRAL),
            legacyDivision = Division.CENTRAL
        ),
        LeagueDivision(
            id = "SOUTHWEST",
            name = "Southwest Division",
            shortCode = "SW",
            conference = Conference.WESTERN,
            expectedRegions = setOf(
                TravelFatigueMarketEngine.REGION_CENTRAL,
                TravelFatigueMarketEngine.REGION_WEST
            ),
            legacyDivision = Division.SOUTHWEST
        ),
        LeagueDivision(
            id = "PACIFIC",
            name = "Pacific Division",
            shortCode = "PAC",
            conference = Conference.WESTERN,
            expectedRegions = setOf(TravelFatigueMarketEngine.REGION_WEST),
            legacyDivision = Division.PACIFIC
        )
    )

    private val naSixDivisions = listOf(
        LeagueDivision(
            id = "ATLANTIC",
            name = "Atlantic Division",
            shortCode = "ATL",
            conference = Conference.EASTERN,
            expectedRegions = setOf(TravelFatigueMarketEngine.REGION_EAST),
            legacyDivision = Division.ATLANTIC
        ),
        LeagueDivision(
            id = "CENTRAL",
            name = "Central Division",
            shortCode = "CEN",
            conference = Conference.EASTERN,
            expectedRegions = setOf(TravelFatigueMarketEngine.REGION_CENTRAL),
            legacyDivision = Division.CENTRAL
        ),
        LeagueDivision(
            id = "SOUTHEAST",
            name = "Southeast Division",
            shortCode = "SE",
            conference = Conference.EASTERN,
            expectedRegions = setOf(
                TravelFatigueMarketEngine.REGION_EAST,
                TravelFatigueMarketEngine.REGION_CENTRAL
            ),
            legacyDivision = Division.SOUTHEAST
        ),
        LeagueDivision(
            id = "PACIFIC",
            name = "Pacific Division",
            shortCode = "PAC",
            conference = Conference.WESTERN,
            expectedRegions = setOf(TravelFatigueMarketEngine.REGION_WEST),
            legacyDivision = Division.PACIFIC
        ),
        LeagueDivision(
            id = "SOUTHWEST",
            name = "Southwest Division",
            shortCode = "SW",
            conference = Conference.WESTERN,
            expectedRegions = setOf(
                TravelFatigueMarketEngine.REGION_CENTRAL,
                TravelFatigueMarketEngine.REGION_WEST
            ),
            legacyDivision = Division.SOUTHWEST
        ),
        LeagueDivision(
            id = "NORTHWEST",
            name = "Northwest Division",
            shortCode = "NW",
            conference = Conference.WESTERN,
            expectedRegions = setOf(TravelFatigueMarketEngine.REGION_WEST),
            legacyDivision = Division.NORTHWEST
        )
    )

    private val naEightDivisions = naSixDivisions + listOf(
        LeagueDivision(
            id = "METRO_EAST",
            name = "Metro East Division",
            shortCode = "MET",
            conference = Conference.EASTERN,
            expectedRegions = setOf(TravelFatigueMarketEngine.REGION_EAST),
            legacyDivision = Division.ATLANTIC
        ),
        LeagueDivision(
            id = "MOUNTAIN_WEST",
            name = "Mountain West Division",
            shortCode = "MTN",
            conference = Conference.WESTERN,
            expectedRegions = setOf(
                TravelFatigueMarketEngine.REGION_WEST,
                TravelFatigueMarketEngine.REGION_CENTRAL
            ),
            legacyDivision = Division.NORTHWEST
        )
    )

    private fun intlDivisionsForConference(conf: Conference): List<LeagueDivision> = when (conf) {
        Conference.EUROPEAN -> listOf(
            LeagueDivision(
                id = "WEST_EUROPE",
                name = "West Europe Division",
                shortCode = "WEU",
                conference = Conference.EUROPEAN,
                expectedRegions = setOf(TravelFatigueMarketEngine.REGION_INTERNATIONAL),
                legacyDivision = Division.WEST_EUROPE
            ),
            LeagueDivision(
                id = "CENTRAL_NORTH_EUROPE",
                name = "Central-North Europe Division",
                shortCode = "CNE",
                conference = Conference.EUROPEAN,
                expectedRegions = setOf(TravelFatigueMarketEngine.REGION_INTERNATIONAL),
                legacyDivision = Division.CENTRAL_NORTH_EUROPE
            ),
            LeagueDivision(
                id = "MEDITERRANEAN",
                name = "Mediterranean Division",
                shortCode = "MED",
                conference = Conference.EUROPEAN,
                expectedRegions = setOf(TravelFatigueMarketEngine.REGION_INTERNATIONAL),
                legacyDivision = Division.MEDITERRANEAN
            )
        )
        Conference.SOUTH_AMERICAN -> listOf(
            LeagueDivision(
                id = "ATLANTIC_BRAZIL",
                name = "Atlantic Brazil Division",
                shortCode = "BRZ",
                conference = Conference.SOUTH_AMERICAN,
                expectedRegions = setOf(TravelFatigueMarketEngine.REGION_INTERNATIONAL),
                legacyDivision = Division.ATLANTIC_BRAZIL
            ),
            LeagueDivision(
                id = "SOUTHERN_CONE",
                name = "Southern Cone Division",
                shortCode = "CON",
                conference = Conference.SOUTH_AMERICAN,
                expectedRegions = setOf(TravelFatigueMarketEngine.REGION_INTERNATIONAL),
                legacyDivision = Division.SOUTHERN_CONE
            ),
            LeagueDivision(
                id = "ANDEAN_NORTH",
                name = "Andean & North SA Division",
                shortCode = "AND",
                conference = Conference.SOUTH_AMERICAN,
                expectedRegions = setOf(TravelFatigueMarketEngine.REGION_INTERNATIONAL),
                legacyDivision = Division.ANDEAN_NORTH
            )
        )
        Conference.ASIA_OCEANIA -> listOf(
            LeagueDivision(
                id = "EAST_ASIA",
                name = "East Asia Division",
                shortCode = "EAS",
                conference = Conference.ASIA_OCEANIA,
                expectedRegions = setOf(TravelFatigueMarketEngine.REGION_INTERNATIONAL),
                legacyDivision = Division.EAST_ASIA
            ),
            LeagueDivision(
                id = "OCEANIA",
                name = "Oceania Division",
                shortCode = "OCE",
                conference = Conference.ASIA_OCEANIA,
                expectedRegions = setOf(TravelFatigueMarketEngine.REGION_INTERNATIONAL),
                legacyDivision = Division.OCEANIA
            ),
            LeagueDivision(
                id = "INDO_PACIFIC",
                name = "Indo-Pacific Division",
                shortCode = "IPC",
                conference = Conference.ASIA_OCEANIA,
                expectedRegions = setOf(TravelFatigueMarketEngine.REGION_INTERNATIONAL),
                legacyDivision = Division.INDO_PACIFIC
            )
        )
        else -> emptyList()
    }

    fun normalizeTargetDivisionCount(count: Int): Int = when {
        count <= 4 -> 4
        count >= 8 -> 8
        else -> 6
    }

    fun buildDivisionsFor(
        targetDivisionCount: Int,
        enabledConferences: Set<Conference>
    ): List<LeagueDivision> {
        val target = normalizeTargetDivisionCount(targetDivisionCount)
        val activeConfs = (enabledConferences + Conference.EASTERN + Conference.WESTERN)
            .distinctBy { it.name }
            .sortedBy { it.ordinal }
        val intlConfs = activeConfs.filter { it.isContinentalInternational }

        if (intlConfs.isEmpty()) {
            return when (target) {
                4 -> naFourDivisions
                8 -> naEightDivisions
                else -> naSixDivisions
            }
        }

        val result = mutableListOf<LeagueDivision>()
        when (target) {
            4 -> {
                // Guarantee East, Central, West, and active International representation within 4 divisions
                if (intlConfs.size == 1) {
                    result.add(naFourDivisions[0]) // ATLANTIC (East)
                    result.add(naFourDivisions[1]) // CENTRAL (Central)
                    result.add(naFourDivisions[3]) // PACIFIC (West)
                    result.add(intlDivisionsForConference(intlConfs.first()).first())
                } else {
                    result.add(
                        naFourDivisions[0].copy(
                            expectedRegions = setOf(
                                TravelFatigueMarketEngine.REGION_EAST,
                                TravelFatigueMarketEngine.REGION_CENTRAL
                            )
                        )
                    )
                    result.add(
                        naFourDivisions[3].copy(
                            expectedRegions = setOf(
                                TravelFatigueMarketEngine.REGION_WEST,
                                TravelFatigueMarketEngine.REGION_CENTRAL
                            )
                        )
                    )
                    intlConfs.take(2).forEach { c ->
                        result.add(intlDivisionsForConference(c).first())
                    }
                    // If all 3 continental conferences are active, replace/expand only up to 4 when user explicitly picked 4;
                    // however keep all 3 intl accessible if <= 4 slots -> ensure at least 1 NA East & West + Intl
                    if (intlConfs.size >= 3) {
                        val combinedIntl = intlDivisionsForConference(intlConfs[2]).first()
                        result[result.lastIndex] = result.last().copy(
                            name = "${result.last().shortCode}/${combinedIntl.shortCode} Global"
                        )
                    }
                }
            }
            6 -> {
                // 3-4 NA divisions + 2-3 Intl divisions = 6 total divisions
                when (intlConfs.size) {
                    1 -> {
                        result.addAll(naFourDivisions)
                        result.addAll(intlDivisionsForConference(intlConfs.first()).take(2))
                    }
                    2 -> {
                        result.addAll(naFourDivisions)
                        intlConfs.forEach { result.add(intlDivisionsForConference(it).first()) }
                    }
                    else -> {
                        result.add(naFourDivisions[0]) // ATLANTIC (East)
                        result.add(naFourDivisions[1]) // CENTRAL (Central)
                        result.add(naFourDivisions[3]) // PACIFIC (West)
                        intlConfs.take(3).forEach { result.add(intlDivisionsForConference(it).first()) }
                    }
                }
            }
            else -> {
                // 8 total divisions
                when (intlConfs.size) {
                    1 -> {
                        result.addAll(naSixDivisions)
                        result.addAll(intlDivisionsForConference(intlConfs.first()).take(2))
                    }
                    2 -> {
                        result.addAll(naSixDivisions)
                        intlConfs.forEach { result.add(intlDivisionsForConference(it).first()) }
                    }
                    else -> {
                        // 5 NA + 3 Intl = 8
                        result.addAll(naFourDivisions)
                        result.add(naSixDivisions[2]) // SOUTHEAST
                        intlConfs.take(3).forEach { result.add(intlDivisionsForConference(it).first()) }
                    }
                }
            }
        }
        return result.distinctBy { it.id }.take(target)
    }

    fun buildInitialState(
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        enabledConferences: Set<Conference> = setOf(Conference.EASTERN, Conference.WESTERN),
        targetDivisionCount: Int = 6,
        selectedPlayoffPreset: PlayoffFormatPreset = PlayoffFormatPreset.STANDARD_WILD_CARD,
        existingState: RealignmentPlayoffState? = null
    ): RealignmentPlayoffState {
        val confs = (enabledConferences + Conference.EASTERN + Conference.WESTERN + franchises.map { it.conference }).toSet()
        val divisions = buildDivisionsFor(targetDivisionCount, confs)
        val base = RealignmentPlayoffState(
            enabledConferences = confs,
            targetDivisionCount = normalizeTargetDivisionCount(targetDivisionCount),
            divisions = divisions,
            selectedPlayoffPreset = selectedPlayoffPreset,
            geoMismatchPenalizedTeamIds = existingState?.geoMismatchPenalizedTeamIds ?: emptySet(),
            separatedRivalryPenalizedIds = existingState?.separatedRivalryPenalizedIds ?: emptySet(),
            appliedPlayoffPreset = existingState?.appliedPlayoffPreset ?: selectedPlayoffPreset
        )
        return base.copy(
            warnings = evaluateWarnings(franchises, divisions, confs, rivalries)
        )
    }

    fun expectedTimeZoneBelts(divisionId: String): Set<String> = when (divisionId) {
        "ATLANTIC", "METRO_EAST" -> setOf(TravelFatigueMarketEngine.TZ_ET)
        "SOUTHEAST" -> setOf(TravelFatigueMarketEngine.TZ_ET, TravelFatigueMarketEngine.TZ_CT)
        "CENTRAL" -> setOf(TravelFatigueMarketEngine.TZ_CT, TravelFatigueMarketEngine.TZ_ET)
        "SOUTHWEST" -> setOf(TravelFatigueMarketEngine.TZ_CT, TravelFatigueMarketEngine.TZ_MT)
        "MOUNTAIN_WEST" -> setOf(TravelFatigueMarketEngine.TZ_MT, TravelFatigueMarketEngine.TZ_PT, TravelFatigueMarketEngine.TZ_CT)
        "NORTHWEST", "PACIFIC" -> setOf(TravelFatigueMarketEngine.TZ_PT, TravelFatigueMarketEngine.TZ_MT)
        "WEST_EUROPE" -> setOf(TravelFatigueMarketEngine.TZ_WET, TravelFatigueMarketEngine.TZ_CET)
        "CENTRAL_NORTH_EUROPE", "MEDITERRANEAN" -> setOf(TravelFatigueMarketEngine.TZ_CET, TravelFatigueMarketEngine.TZ_EET, TravelFatigueMarketEngine.TZ_WET)
        "ATLANTIC_BRAZIL", "SOUTHERN_CONE" -> setOf(TravelFatigueMarketEngine.TZ_ART)
        "ANDEAN_NORTH" -> setOf(TravelFatigueMarketEngine.TZ_COT, TravelFatigueMarketEngine.TZ_ART)
        "EAST_ASIA" -> setOf(TravelFatigueMarketEngine.TZ_JST, TravelFatigueMarketEngine.TZ_SGT)
        "OCEANIA" -> setOf(TravelFatigueMarketEngine.TZ_AEST)
        "INDO_PACIFIC" -> setOf(TravelFatigueMarketEngine.TZ_SGT, TravelFatigueMarketEngine.TZ_JST)
        else -> emptySet()
    }

    fun blocToContinentalConference(continentBloc: String): Conference? = when (continentBloc) {
        TravelFatigueMarketEngine.CONTINENT_EUROPE -> Conference.EUROPEAN
        TravelFatigueMarketEngine.CONTINENT_SOUTH_AMERICA -> Conference.SOUTH_AMERICAN
        TravelFatigueMarketEngine.CONTINENT_ASIA_OCEANIA -> Conference.ASIA_OCEANIA
        else -> null
    }

    fun recommendedConferencesForAutoAlign(
        franchises: List<Franchise>,
        currentConfs: Set<Conference> = setOf(Conference.EASTERN, Conference.WESTERN)
    ): Set<Conference> {
        val baseNa = setOf(Conference.EASTERN, Conference.WESTERN)
        val overseasTeams = franchises.filter { it.resolvedContinentBloc != TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA }
        if (overseasTeams.size < 4) {
            return baseNa
        }
        val neededOverseasConfs = overseasTeams.mapNotNull { blocToContinentalConference(it.resolvedContinentBloc) }.toSet()
        return baseNa + neededOverseasConfs
    }

    fun isTeamGeographicallyMismatched(
        team: Franchise,
        division: LeagueDivision,
        enabledConferences: Set<Conference>,
        allFranchises: List<Franchise> = emptyList()
    ): Boolean {
        val bloc = team.resolvedContinentBloc
        val normRegion = TravelFatigueMarketEngine.normalizeRegion(
            rawRegion = if (bloc == TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA &&
                team.region.equals(TravelFatigueMarketEngine.REGION_INTERNATIONAL, ignoreCase = true)
            ) null else team.region,
            cityName = team.cityName,
            conference = if (bloc == TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA) Conference.EASTERN else team.conference,
            isInternationalHint = false
        )
        if (bloc == TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA) {
            // Overseas Conferences are strictly for continentBloc != 'NorthAmerica'
            if (division.conference.isContinentalInternational) return true
            if (normRegion !in division.expectedRegions) return true
            val tz = team.resolvedTimeZoneBelt
            val expectedTzs = expectedTimeZoneBelts(division.id)
            if (expectedTzs.isNotEmpty() && tz !in expectedTzs) {
                // Allow Central teams in Central/Southwest/Southeast only where region matches,
                // but flag East ET in West/Pacific or West PT in East/Atlantic.
                if (tz == TravelFatigueMarketEngine.TZ_ET && division.conference == Conference.WESTERN) return true
                if (tz == TravelFatigueMarketEngine.TZ_PT && division.conference == Conference.EASTERN) return true
            }
            return false
        }

        val overseasCount = allFranchises.count { it.resolvedContinentBloc != TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA }
        val coastalDivIds = TravelFatigueMarketEngine.coastalNaAttachmentDivisionIds(bloc)
        val idealCoastalConf = if (bloc == TravelFatigueMarketEngine.CONTINENT_ASIA_OCEANIA) Conference.WESTERN else Conference.EASTERN

        // Fewer than 4 overseas clubs attach to coastal North American divisions with a travel warning
        if (overseasCount in 1..3) {
            if (division.conference.isContinentalInternational) return true
            return division.id !in coastalDivIds && division.conference != idealCoastalConf
        }

        val intlConfsActive = enabledConferences.filter { it.isContinentalInternational }
        if (intlConfsActive.isNotEmpty()) {
            val idealConf = blocToContinentalConference(bloc) ?: InitialLeagueData.getTargetContinentalConference(team.cityName)
            if (idealConf in intlConfsActive) {
                return division.conference != idealConf
            }
            return !division.conference.isContinentalInternational
        }
        return division.id !in coastalDivIds && division.conference != idealCoastalConf
    }

    fun isHistoricRivalry(rivalry: TeamRivalry): Boolean =
        rivalry.isActiveRivalry && (
            RivalryOrigin.DIVISIONAL_COMPETITION in rivalry.origins ||
                rivalry.divisionalPoints >= 20 ||
                rivalry.intensity >= 50
            )

    fun evaluateWarnings(
        franchises: List<Franchise>,
        divisions: List<LeagueDivision>,
        enabledConferences: Set<Conference>,
        rivalries: List<TeamRivalry>
    ): List<RealignmentWarning> {
        val byDivId = divisions.associateBy { it.id }
        val byTeamId = franchises.associateBy { it.id }
        val list = mutableListOf<RealignmentWarning>()
        val overseasCount = franchises.count { it.resolvedContinentBloc != TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA }

        franchises.forEach { team ->
            val teamDivId = team.divisionId.ifBlank { team.division.name }
            val div = byDivId[teamDivId] ?: divisions.firstOrNull { it.legacyDivision == team.division }
            if (div != null && isTeamGeographicallyMismatched(team, div, enabledConferences, franchises)) {
                val extraHint = if (team.resolvedContinentBloc == TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA && div.conference.isContinentalInternational) {
                    "North America clubs cannot join Overseas Conferences."
                } else if (team.resolvedContinentBloc != TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA && overseasCount in 1..3) {
                    "With <4 overseas teams, attach ${team.cityName} (${team.resolvedContinentBloc}) to a coastal NA division."
                } else {
                    "${team.cityName} (${team.region}, ${team.resolvedTimeZoneBelt}) is placed in ${div.name} (${div.conference.shortCode})."
                }
                list.add(
                    RealignmentWarning(
                        id = "warn_geo_${team.id}",
                        type = RealignmentWarningType.GEOGRAPHIC_MISMATCH,
                        franchiseId = team.id,
                        title = "${team.teamFullName} out of geographic alignment",
                        description = extraHint,
                        penaltySummary = "+$GEO_MISMATCH_WEEKLY_FATIGUE_PENALTY weekly fatigue • -$GEO_MISMATCH_OWNER_APPROVAL_PENALTY Owner Approval"
                    )
                )
            } else if (team.resolvedContinentBloc != TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA &&
                overseasCount in 1..3 &&
                div != null &&
                !div.conference.isContinentalInternational
            ) {
                list.add(
                    RealignmentWarning(
                        id = "warn_overseas_${team.id}",
                        type = RealignmentWarningType.OVERSEAS_COASTAL_TRAVEL,
                        franchiseId = team.id,
                        title = "${team.teamFullName}: Coastal NA Attachment Travel Warning",
                        description = "Only $overseasCount overseas team(s) (< 4 required for Overseas Conferences). ${team.cityName} (${team.resolvedContinentBloc}, ${team.resolvedTimeZoneBelt}) is attached to ${div.name}.",
                        penaltySummary = "Long-haul transoceanic travel warning • Add ${4 - overseasCount} more overseas team(s) to unlock Overseas Conferences"
                    )
                )
            }
        }

        val seenPairs = mutableSetOf<String>()
        rivalries.filter { isHistoricRivalry(it) }.forEach { riv ->
            val teamA = byTeamId[riv.teamAId] ?: return@forEach
            val teamB = byTeamId[riv.teamBId] ?: return@forEach
            val key = listOf(teamA.id, teamB.id).sorted().joinToString("_")
            if (!seenPairs.add(key)) return@forEach
            val divA = teamA.divisionId.ifBlank { teamA.division.name }
            val divB = teamB.divisionId.ifBlank { teamB.division.name }
            if (divA != divB) {
                list.add(
                    RealignmentWarning(
                        id = "warn_riv_${riv.id}",
                        type = RealignmentWarningType.HISTORIC_RIVAL_SEPARATED,
                        franchiseId = teamA.id,
                        secondaryFranchiseId = teamB.id,
                        title = "Historic rivalry split: ${riv.rivalryName}",
                        description = "${teamA.teamFullName} ($divA) and ${teamB.teamFullName} ($divB) were separated into different divisions.",
                        penaltySummary = "-$RIVAL_SEPARATED_FAN_SENTIMENT_PENALTY Fan Sentiment"
                    )
                )
            }
        }

        return list
    }

    fun findBestGeographicDivision(
        team: Franchise,
        divisions: List<LeagueDivision>,
        enabledConferences: Set<Conference>,
        franchises: List<Franchise> = emptyList(),
        rivalries: List<TeamRivalry> = emptyList(),
        currentAssignments: Map<String, LeagueDivision> = emptyMap()
    ): LeagueDivision {
        if (divisions.isEmpty()) {
            return LeagueDivision(
                id = team.division.name,
                name = team.division.displayName,
                shortCode = team.division.shortCode,
                conference = team.conference,
                expectedRegions = setOf(team.region),
                legacyDivision = team.division
            )
        }
        val isNa = team.resolvedContinentBloc == TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA
        val candidateDivisions = if (isNa) {
            divisions.filter { !it.conference.isContinentalInternational }.ifEmpty { divisions }
        } else {
            divisions
        }
        val (idealConf, idealLegacyDiv) = InitialLeagueData.getGeographicAlignment(
            cityName = team.cityName,
            enabledConferences = enabledConferences,
            enabledDivisions = candidateDivisions.map { it.legacyDivision }.toSet()
        )
        val nonMismatched = candidateDivisions.filter {
            !isTeamGeographicallyMismatched(team, it, enabledConferences, franchises)
        }
        val pool = nonMismatched.ifEmpty { candidateDivisions }

        // Keep historic rivals together whenever a non-mismatched division holds their rival
        val partnerIds = rivalries.filter { isHistoricRivalry(it) && it.involves(team.id) }
            .mapNotNull { it.opponentIdOf(team.id) }
        val rivalDivs = partnerIds.mapNotNull { currentAssignments[it] }.toSet()
        val tz = team.resolvedTimeZoneBelt
        val coastalDivIds = TravelFatigueMarketEngine.coastalNaAttachmentDivisionIds(team.resolvedContinentBloc)

        return pool.maxWithOrNull(
            compareBy<LeagueDivision>(
                { if (it in rivalDivs) 1 else 0 },
                { if (tz in expectedTimeZoneBelts(it.id)) 1 else 0 },
                { if (!it.conference.isContinentalInternational && it.id in coastalDivIds) 1 else 0 },
                { if (it.id == idealLegacyDiv.name) 1 else 0 },
                { if (it.legacyDivision == idealLegacyDiv) 1 else 0 },
                { if (it.conference == idealConf) 1 else 0 },
                { -currentAssignments.values.count { assigned -> assigned.id == it.id } },
                { -it.id.hashCode() }
            )
        ) ?: candidateDivisions.first()
    }

    fun autoAlignByGeography(
        franchises: List<Franchise>,
        divisions: List<LeagueDivision>,
        enabledConferences: Set<Conference>,
        rivalries: List<TeamRivalry>
    ): List<Franchise> {
        if (divisions.isEmpty()) return franchises
        val assignments = mutableMapOf<String, LeagueDivision>()
        // Assign rivalry anchors first so pairs cluster cleanly into the same geographic / time-zone division
        val rivalTeamIds = rivalries.filter { isHistoricRivalry(it) }
            .flatMap { listOf(it.teamAId, it.teamBId) }
            .toSet()
        val ordered = franchises.sortedByDescending { if (it.id in rivalTeamIds) 1 else 0 }
        ordered.forEach { team ->
            val best = findBestGeographicDivision(
                team = team,
                divisions = divisions,
                enabledConferences = enabledConferences,
                franchises = franchises,
                rivalries = rivalries,
                currentAssignments = assignments
            )
            assignments[team.id] = best
        }
        return franchises.map { team ->
            val div = assignments[team.id] ?: divisions.first()
            val bloc = team.resolvedContinentBloc
            val normalizedRegion = if (bloc == TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA) {
                TravelFatigueMarketEngine.normalizeRegion(
                    rawRegion = team.region.takeUnless { it.equals(TravelFatigueMarketEngine.REGION_INTERNATIONAL, ignoreCase = true) },
                    cityName = team.cityName,
                    conference = div.conference,
                    isInternationalHint = false
                )
            } else {
                team.region
            }
            team.copy(
                divisionId = div.id,
                division = div.legacyDivision,
                conference = div.conference,
                region = normalizedRegion,
                continentBloc = bloc,
                timeZoneBelt = team.resolvedTimeZoneBelt
            )
        }
    }

    fun rebalanceTeamsIntoDivisions(
        franchises: List<Franchise>,
        divisions: List<LeagueDivision>,
        enabledConferences: Set<Conference>,
        rivalries: List<TeamRivalry>
    ): List<Franchise> {
        if (divisions.isEmpty()) return franchises
        val byDivId = divisions.associateBy { it.id }
        val validAssignments = mutableMapOf<String, LeagueDivision>()
        franchises.forEach { team ->
            val existing = byDivId[team.divisionId]
            if (existing != null && !isTeamGeographicallyMismatched(team, existing, enabledConferences, franchises)) {
                validAssignments[team.id] = existing
            }
        }
        franchises.forEach { team ->
            if (team.id !in validAssignments) {
                validAssignments[team.id] = findBestGeographicDivision(
                    team = team,
                    divisions = divisions,
                    enabledConferences = enabledConferences,
                    franchises = franchises,
                    rivalries = rivalries,
                    currentAssignments = validAssignments
                )
            }
        }
        return franchises.map { team ->
            val div = validAssignments[team.id] ?: divisions.first()
            val bloc = team.resolvedContinentBloc
            val normalizedRegion = if (bloc == TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA) {
                TravelFatigueMarketEngine.normalizeRegion(
                    rawRegion = team.region.takeUnless { it.equals(TravelFatigueMarketEngine.REGION_INTERNATIONAL, ignoreCase = true) },
                    cityName = team.cityName,
                    conference = div.conference,
                    isInternationalHint = false
                )
            } else {
                team.region
            }
            team.copy(
                divisionId = div.id,
                division = div.legacyDivision,
                conference = div.conference,
                region = normalizedRegion,
                continentBloc = bloc,
                timeZoneBelt = team.resolvedTimeZoneBelt
            )
        }
    }

    fun resolvePlayoffTvMultiplier(
        playoffRules: PlayoffRules,
        selectedPreset: PlayoffFormatPreset?
    ): Double {
        if (selectedPreset != null) return selectedPreset.playoffTvMultiplier
        return when {
            playoffRules.fieldSize >= 14 -> PlayoffFormatPreset.EXPANDED_14_TEAM_BRACKET.playoffTvMultiplier
            !playoffRules.divisionWinnersAutoBerth || playoffRules.wildCardsCount == 0 ->
                PlayoffFormatPreset.DIVISION_WINNERS_ONLY.playoffTvMultiplier
            else -> PlayoffFormatPreset.STANDARD_WILD_CARD.playoffTvMultiplier
        }
    }

    fun inferPresetFromRules(rules: PlayoffRules): PlayoffFormatPreset = when {
        rules.fieldSize >= 14 -> PlayoffFormatPreset.EXPANDED_14_TEAM_BRACKET
        rules.qualificationMode == PlayoffQualificationMode.DIVISION_CHAMPIONS_SHOWCASE &&
            rules.firstRoundByesCount == 0 &&
            !rules.playInTournamentEnabled -> PlayoffFormatPreset.DIVISION_WINNERS_ONLY
        else -> PlayoffFormatPreset.STANDARD_WILD_CARD
    }
}
