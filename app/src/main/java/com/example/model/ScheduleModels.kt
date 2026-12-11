package com.example.model

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.random.Random

enum class GameBroadcastSlot(
    val key: String,
    val displayName: String,
    val shortBadge: String,
    val accentHex: Long
) {
    REGIONAL(
        key = "regional",
        displayName = "Regional Broadcast",
        shortBadge = "REGIONAL",
        accentHex = 0xFF64748B
    ),
    PRIME_TIME(
        key = "primeTime",
        displayName = "Prime Time",
        shortBadge = "PRIME TIME",
        accentHex = 0xFFF59E0B
    ),
    STREAMING(
        key = "streaming",
        displayName = "Streaming Showcase",
        shortBadge = "STREAMING",
        accentHex = 0xFF06B6D4
    );

    companion object {
        fun fromKey(raw: String?): GameBroadcastSlot =
            entries.firstOrNull {
                it.key.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: REGIONAL
    }
}

enum class HolidayTentpole(
    val displayName: String,
    val shortBadge: String,
    val description: String,
    val tvBonusMillions: Double,
    val gateMultiplier: Double,
    val moraleBonus: Int,
    val defaultProgressFraction: Double
) {
    NONE(
        displayName = "Standard Slate",
        shortBadge = "Regular",
        description = "Standard regular-season league broadcast window.",
        tvBonusMillions = 0.0,
        gateMultiplier = 1.0,
        moraleBonus = 0,
        defaultProgressFraction = 0.5
    ),
    OPENING_NIGHT(
        displayName = "Opening Night Primetime",
        shortBadge = "Opening Night",
        description = "Nationally televised season-opening banner & rivalry showcase.",
        tvBonusMillions = 3.5,
        gateMultiplier = 1.28,
        moraleBonus = 3,
        defaultProgressFraction = 0.0
    ),
    THANKSGIVING_SLATE(
        displayName = "Thanksgiving Harvest Classic",
        shortBadge = "Thanksgiving",
        description = "Holiday tripleheader anchored by historic regional rivalries.",
        tvBonusMillions = 4.2,
        gateMultiplier = 1.32,
        moraleBonus = 3,
        defaultProgressFraction = 0.36
    ),
    CHRISTMAS_SHOWCASE(
        displayName = "Christmas Day Marquee",
        shortBadge = "Christmas Day",
        description = "Crown-jewel holiday national broadcast commanding peak ad rates.",
        tvBonusMillions = 5.5,
        gateMultiplier = 1.40,
        moraleBonus = 4,
        defaultProgressFraction = 0.58
    ),
    NEW_YEAR_CLASSIC(
        displayName = "New Year's Winter Derby",
        shortBadge = "New Year's",
        description = "Landmark New Year's holiday spectacle with elevated gate & viewership.",
        tvBonusMillions = 4.5,
        gateMultiplier = 1.34,
        moraleBonus = 3,
        defaultProgressFraction = 0.68
    ),
    MLK_HERITAGE_DAY(
        displayName = "Heritage & Unity Classic",
        shortBadge = "Heritage Day",
        description = "High-profile national holiday showcase spotlighting marquee stars.",
        tvBonusMillions = 3.8,
        gateMultiplier = 1.26,
        moraleBonus = 3,
        defaultProgressFraction = 0.78
    ),
    RIVALRY_FINALE(
        displayName = "Holiday Rivalry Finale",
        shortBadge = "Rivalry Finale",
        description = "Playoff-seeding regular season closing slate of fierce rivalries.",
        tvBonusMillions = 4.8,
        gateMultiplier = 1.36,
        moraleBonus = 4,
        defaultProgressFraction = 1.0
    );

    companion object {
        val selectableHolidays: List<HolidayTentpole>
            get() = values().filter { it != NONE }
    }
}

data class InternationalVenue(
    val id: String,
    val cityName: String,
    val country: String,
    val venueName: String,
    val regionLabel: String,
    val tvBonusMillions: Double,
    val gateMultiplier: Double,
    val fanbaseGainMillions: Double,
    val travelFatigueLoad: Int
) {
    val shortLabel: String
        get() = "$cityName Global Series"

    val fullVenueLabel: String
        get() = "$cityName ($venueName)"

    val continentBloc: String
        get() = TravelFatigueMarketEngine.inferContinentBloc(cityName, country)

    val isNonNorthAmerica: Boolean
        get() = continentBloc != TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA
}

object InternationalVenueCatalog {
    val allVenues: List<InternationalVenue> = listOf(
        InternationalVenue(
            id = "intl_london",
            cityName = "London",
            country = "United Kingdom",
            venueName = "Wembley / The O2",
            regionLabel = "Europe",
            tvBonusMillions = 4.2,
            gateMultiplier = 1.34,
            fanbaseGainMillions = 0.42,
            travelFatigueLoad = 4
        ),
        InternationalVenue(
            id = "intl_tokyo",
            cityName = "Tokyo",
            country = "Japan",
            venueName = "Tokyo Dome",
            regionLabel = "Asia-Pacific",
            tvBonusMillions = 5.0,
            gateMultiplier = 1.32,
            fanbaseGainMillions = 0.50,
            travelFatigueLoad = 6
        ),
        InternationalVenue(
            id = "intl_mexico_city",
            cityName = "Mexico City",
            country = "Mexico",
            venueName = "Arena CDMX",
            regionLabel = "Latin America",
            tvBonusMillions = 3.6,
            gateMultiplier = 1.28,
            fanbaseGainMillions = 0.38,
            travelFatigueLoad = 2
        ),
        InternationalVenue(
            id = "intl_paris",
            cityName = "Paris",
            country = "France",
            venueName = "Accor Arena",
            regionLabel = "Europe",
            tvBonusMillions = 4.0,
            gateMultiplier = 1.30,
            fanbaseGainMillions = 0.39,
            travelFatigueLoad = 4
        ),
        InternationalVenue(
            id = "intl_munich",
            cityName = "Munich",
            country = "Germany",
            venueName = "Allianz / SAP Garden",
            regionLabel = "Europe",
            tvBonusMillions = 3.5,
            gateMultiplier = 1.29,
            fanbaseGainMillions = 0.34,
            travelFatigueLoad = 4
        ),
        InternationalVenue(
            id = "intl_sao_paulo",
            cityName = "Sao Paulo",
            country = "Brazil",
            venueName = "Allianz Parque",
            regionLabel = "South America",
            tvBonusMillions = 4.1,
            gateMultiplier = 1.31,
            fanbaseGainMillions = 0.44,
            travelFatigueLoad = 5
        ),
        InternationalVenue(
            id = "intl_sydney",
            cityName = "Sydney",
            country = "Australia",
            venueName = "Qudos Bank Arena",
            regionLabel = "Oceania",
            tvBonusMillions = 3.4,
            gateMultiplier = 1.26,
            fanbaseGainMillions = 0.32,
            travelFatigueLoad = 7
        ),
        InternationalVenue(
            id = "intl_montreal",
            cityName = "Montreal",
            country = "Canada",
            venueName = "Bell Centre",
            regionLabel = "North America",
            tvBonusMillions = 2.6,
            gateMultiplier = 1.22,
            fanbaseGainMillions = 0.24,
            travelFatigueLoad = 1
        )
    )

    fun findById(venueId: String?): InternationalVenue? =
        if (venueId.isNullOrBlank()) null else allVenues.firstOrNull { it.id == venueId }
}

data class ScheduledGameSlot(
    val id: String,
    val week: Int,
    val homeTeamId: String,
    val awayTeamId: String,
    val holidayTentpole: HolidayTentpole = HolidayTentpole.NONE,
    val isMarqueeRivalry: Boolean = false,
    val rivalryTitle: String? = null,
    val internationalVenueId: String? = null,
    val internationalVenueLabel: String? = null,
    val broadcastSlot: GameBroadcastSlot = GameBroadcastSlot.REGIONAL,
    val restDays: Int = TravelFatigueMarketEngine.DEFAULT_NORMAL_REST_DAYS,
    val hypeBonus: Int = 0
) {
    val broadcastSlotKey: String
        get() = broadcastSlot.key

    fun dynamicHypeScore(franchises: List<Franchise>): Int =
        (ScheduleCalendarEngine.computeDynamicHypeScore(homeTeamId, awayTeamId, franchises) + hypeBonus).coerceIn(1, 100)

    val isHolidayGame: Boolean
        get() = holidayTentpole != HolidayTentpole.NONE

    val isInternationalGame: Boolean
        get() = !internationalVenueId.isNullOrBlank()

    val projectedTvBonusMillions: Double
        get() {
            val hol = if (isHolidayGame) holidayTentpole.tvBonusMillions else 0.0
            val intl = InternationalVenueCatalog.findById(internationalVenueId)?.tvBonusMillions ?: 0.0
            val marquee = if (isMarqueeRivalry) 1.5 else 0.0
            return Math.round((hol + intl + marquee) * 10.0) / 10.0
        }

    val projectedGateMultiplier: Double
        get() {
            val holMult = if (isHolidayGame) holidayTentpole.gateMultiplier else 1.0
            val intlMult = InternationalVenueCatalog.findById(internationalVenueId)?.gateMultiplier ?: 1.0
            val marqueeAdd = if (isMarqueeRivalry) 0.12 else 0.0
            return Math.round((maxOf(holMult, intlMult) + marqueeAdd) * 100.0) / 100.0
        }

    val projectedFanReachGainMillions: Double
        get() {
            val intlReach = InternationalVenueCatalog.findById(internationalVenueId)?.fanbaseGainMillions ?: 0.0
            val holReach = if (isHolidayGame) 0.08 else 0.0
            return Math.round((intlReach + holReach) * 100.0) / 100.0
        }

    fun toGameMatch(
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        flexedTeamIds: Set<String> = emptySet()
    ): GameMatch {
        val venue = InternationalVenueCatalog.findById(internationalVenueId)
        val effectiveVenueLabel = venue?.fullVenueLabel ?: internationalVenueLabel
        val liveHype = (ScheduleCalendarEngine.computeDynamicHypeScore(homeTeamId, awayTeamId, franchises) + hypeBonus).coerceIn(1, 100)
        val isFlexed = homeTeamId in flexedTeamIds || awayTeamId in flexedTeamIds
        val base = GameMatch(
            id = "match_w${week}_${homeTeamId}_${awayTeamId}",
            week = week,
            homeTeamId = homeTeamId,
            awayTeamId = awayTeamId,
            rivalryTitle = rivalryTitle,
            ticketRevenueMultiplier = projectedGateMultiplier,
            moraleMultiplier = if (isHolidayGame || isMarqueeRivalry) 1.12 else 1.0,
            holidayTentpoleLabel = if (isHolidayGame) holidayTentpole.displayName else null,
            isHolidayMarquee = isHolidayGame,
            internationalVenueLabel = effectiveVenueLabel,
            isInternationalShowcase = isInternationalGame,
            scheduleBroadcastBonusMillions = projectedTvBonusMillions,
            scheduleGlobalReachGainMillions = projectedFanReachGainMillions,
            broadcastSlot = broadcastSlot,
            hypeScore = liveHype,
            isFlexedGame = isFlexed,
            restDays = restDays
        )
        val annotated = RivalryEngine.annotateMatchesWithRivalries(
            matches = listOf(base),
            franchises = franchises,
            rivalries = rivalries,
            cities = cities,
            isPlayoffs = false
        ).first()
        return annotated.copy(
            rivalryTitle = annotated.rivalryTitle ?: rivalryTitle,
            ticketRevenueMultiplier = Math.round(maxOf(annotated.ticketRevenueMultiplier, projectedGateMultiplier) * 100.0) / 100.0,
            holidayTentpoleLabel = if (isHolidayGame) holidayTentpole.displayName else null,
            isHolidayMarquee = isHolidayGame,
            internationalVenueLabel = effectiveVenueLabel,
            isInternationalShowcase = isInternationalGame,
            scheduleBroadcastBonusMillions = projectedTvBonusMillions,
            scheduleGlobalReachGainMillions = projectedFanReachGainMillions,
            broadcastSlot = broadcastSlot,
            hypeScore = liveHype,
            isFlexedGame = isFlexed,
            restDays = restDays
        )
    }
}

enum class ScheduleApprovalStatus(val label: String) {
    DRAFT_IN_PROGRESS("Draft — Awaiting Submission"),
    APPROVED_BY_BOARD("Board Approved"),
    APPROVED_BY_OVERRIDE("Enacted via Executive Override"),
    REJECTED_REVISION_REQUIRED("Board Vetoed — Revise")
}

data class SeasonSchedulePlan(
    val targetYear: Int,
    val regularSeasonWeeks: Int = 14,
    val slots: List<ScheduledGameSlot> = emptyList(),
    val approvalStatus: ScheduleApprovalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS,
    val lastVoteSummary: String = "Draft pending submission to Board of Governors.",
    val conflictWarnings: List<String> = emptyList(),
    val hasValidationErrors: Boolean = false,
    val byeWeeksPerTeam: Int = 0,
    val overriddenAutoIntlByeSlots: Set<String> = emptySet()
) {
    val gamesPerTeam: Int
        get() = (regularSeasonWeeks - byeWeeksPerTeam.coerceIn(0, 2)).coerceAtLeast(1)

    val isApproved: Boolean
        get() = approvalStatus == ScheduleApprovalStatus.APPROVED_BY_BOARD ||
            approvalStatus == ScheduleApprovalStatus.APPROVED_BY_OVERRIDE

    val holidayShowcaseCount: Int
        get() = slots.count { it.isHolidayGame }

    val internationalGameCount: Int
        get() = slots.count { it.isInternationalGame }

    val marqueeRivalryCount: Int
        get() = slots.count { it.isMarqueeRivalry }

    val projectedBroadcastBonusMillions: Double
        get() = Math.round(slots.sumOf { it.projectedTvBonusMillions } * 10.0) / 10.0

    val projectedGlobalReachGainMillions: Double
        get() = Math.round(slots.sumOf { it.projectedFanReachGainMillions } * 100.0) / 100.0

    fun slotsForWeek(week: Int): List<ScheduledGameSlot> =
        slots.filter { it.week == week }

    fun playingTeamIdsForWeek(week: Int): Set<String> =
        slots.asSequence()
            .filter { it.week == week }
            .flatMap { sequenceOf(it.homeTeamId, it.awayTeamId) }
            .toSet()

    fun byeTeamIdsForWeek(week: Int, franchises: List<Franchise>): List<String> {
        if (week !in 1..regularSeasonWeeks || slotsForWeek(week).isEmpty()) return emptyList()
        val playing = playingTeamIdsForWeek(week)
        return franchises.map { it.id }.filter { it !in playing }
    }

    fun byeTeamsForWeek(week: Int, franchises: List<Franchise>): List<Franchise> {
        if (week !in 1..regularSeasonWeeks || slotsForWeek(week).isEmpty()) return emptyList()
        val playing = playingTeamIdsForWeek(week)
        return franchises.filter { it.id !in playing }
    }

    fun byeWeeksForTeam(teamId: String): List<Int> =
        (1..regularSeasonWeeks).filter { wk ->
            val wkSlots = slotsForWeek(wk)
            wkSlots.isNotEmpty() && wkSlots.none { it.homeTeamId == teamId || it.awayTeamId == teamId }
        }

    fun isPostInternationalBye(teamId: String, week: Int): Boolean {
        if (week <= 1) return false
        val playedNonNaIntlPrevWeek = slots.any { slot ->
            slot.week == week - 1 &&
                slot.isInternationalGame &&
                (slot.homeTeamId == teamId || slot.awayTeamId == teamId) &&
                (InternationalVenueCatalog.findById(slot.internationalVenueId)?.isNonNorthAmerica == true) &&
                "${slot.id}_$teamId" !in overriddenAutoIntlByeSlots
        }
        if (!playedNonNaIntlPrevWeek) return false
        return slotsForWeek(week).none { it.homeTeamId == teamId || it.awayTeamId == teamId }
    }
}

data class NetworkFlexDemand(
    val id: String,
    val seasonYear: Int,
    val week: Int,
    val regularSeasonWeeks: Int,
    val nationalSlotId: String,
    val nationalBroadcastSlot: GameBroadcastSlot,
    val nationalHomeTeamId: String,
    val nationalAwayTeamId: String,
    val nationalMatchupTitle: String,
    val nationalHomeRecord: String,
    val nationalAwayRecord: String,
    val nationalHypeScore: Int,
    val regionalSlotId: String,
    val regionalBroadcastSlot: GameBroadcastSlot = GameBroadcastSlot.REGIONAL,
    val regionalHomeTeamId: String,
    val regionalAwayTeamId: String,
    val regionalMatchupTitle: String,
    val regionalHomeRecord: String,
    val regionalAwayRecord: String,
    val regionalHypeScore: Int,
    val headline: String,
    val description: String
) {
    val flexedTeamIds: Set<String>
        get() = setOf(nationalHomeTeamId, nationalAwayTeamId, regionalHomeTeamId, regionalAwayTeamId)
}

data class NetworkFlexResolutionRecord(
    val id: String,
    val seasonYear: Int,
    val week: Int,
    val approved: Boolean,
    val swappedToSlot: GameBroadcastSlot,
    val promotedMatchupTitle: String,
    val demotedMatchupTitle: String,
    val summary: String
)

data class SeasonScheduleState(
    val upcomingPlan: SeasonSchedulePlan? = null,
    val activeSeasonSchedule: SeasonSchedulePlan? = null,
    val pastSeasonPlans: List<SeasonSchedulePlan> = emptyList(),
    val activeFlexDemand: NetworkFlexDemand? = null,
    val flexEvaluatedWeeks: Set<String> = emptySet(),
    val pendingFlexInjuryTeamIds: Set<String> = emptySet(),
    val pendingTvPayoutDeductionMillions: Long = 0L,
    val flexHistory: List<NetworkFlexResolutionRecord> = emptyList()
)

object ScheduleCalendarEngine {

    val ALLOWED_SEASON_LENGTHS: List<Int> = listOf(14, 16, 18, 20, 22)

    fun allStarWeekFor(regularSeasonWeeks: Int): Int {
        val clamped = regularSeasonWeeks.coerceIn(14, 24)
        return (clamped / 2).coerceIn(4, clamped - 2)
    }

    fun totalWeeksFor(regularSeasonWeeks: Int): Int = regularSeasonWeeks.coerceIn(14, 24) + 2

    fun recommendedWeekForHoliday(tentpole: HolidayTentpole, regularSeasonWeeks: Int): Int {
        val clamped = regularSeasonWeeks.coerceIn(14, 24)
        return when (tentpole) {
            HolidayTentpole.NONE -> 1
            HolidayTentpole.OPENING_NIGHT -> 1
            HolidayTentpole.RIVALRY_FINALE -> clamped
            else -> ((clamped * tentpole.defaultProgressFraction).roundToLong().toInt()).coerceIn(2, clamped - 1)
        }
    }

    fun validByeWeeksRange(regularSeasonWeeks: Int): IntRange {
        val weeks = regularSeasonWeeks.coerceIn(14, 24)
        val firstAllowed = 5
        val lastAllowed = (weeks - 3).coerceAtLeast(firstAllowed)
        return firstAllowed..lastAllowed
    }

    private fun Franchise.isBigMarketForBye(): Boolean =
        normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_BIG

    private fun Franchise.isGenerationalForBye(): Boolean =
        roster.any { it.isGenerational } || permanentGenerationalHypeBonus > 0

    fun generateScheduleWithByes(
        targetYear: Int,
        gamesPerTeam: Int,
        byeWeeksPerTeam: Int = 1,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        sportType: SportType
    ): SeasonSchedulePlan {
        val normalizedByes = byeWeeksPerTeam.coerceIn(0, 2)
        val totalCalendarWeeks = (gamesPerTeam + normalizedByes).coerceIn(14, 24)
        return generateFullSeasonSchedule(
            targetYear = targetYear,
            regularSeasonWeeks = totalCalendarWeeks,
            franchises = franchises,
            rivalries = rivalries,
            cities = cities,
            sportType = sportType,
            byeWeeksPerTeam = normalizedByes
        )
    }

    fun generateFullSeasonSchedule(
        targetYear: Int,
        regularSeasonWeeks: Int,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        sportType: SportType,
        byeWeeksPerTeam: Int = 0
    ): SeasonSchedulePlan {
        val weeks = regularSeasonWeeks.coerceIn(14, 24)
        val clampedByes = byeWeeksPerTeam.coerceIn(0, 2)
        if (franchises.size < 2) {
            return SeasonSchedulePlan(
                targetYear = targetYear,
                regularSeasonWeeks = weeks,
                slots = emptyList(),
                approvalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS,
                byeWeeksPerTeam = clampedByes
            )
        }

        val defaultIntlWeek = (allStarWeekFor(weeks) - 2).coerceIn(5, (weeks - 4).coerceAtLeast(5))
        val defaultIntlPair = if (clampedByes > 0) {
            pickInternationalPairForAutoBye(franchises, rivalries)
        } else null

        val forcedByesByWeek: Map<Int, Set<String>> = if (clampedByes > 0 && defaultIntlPair != null) {
            val autoByeWk = defaultIntlWeek + 1
            if (autoByeWk in validByeWeeksRange(weeks)) {
                mapOf(autoByeWk to setOf(defaultIntlPair.first, defaultIntlPair.second))
            } else emptyMap()
        } else emptyMap()

        val pinnedMatchByWeek: Map<Int, Pair<String, String>> = if (clampedByes > 0 && defaultIntlPair != null) {
            mapOf(defaultIntlWeek to defaultIntlPair)
        } else emptyMap()

        val byeSchedule = if (clampedByes > 0) {
            computeBalancedByeAssignments(
                weeks = weeks,
                byeWeeksPerTeam = clampedByes,
                franchises = franchises,
                forcedByesByWeek = forcedByesByWeek,
                targetYear = targetYear
            )
        } else {
            emptyMap()
        }

        val allSlots = generatePrioritizedSeasonSlots(
            targetYear = targetYear,
            weeks = weeks,
            franchises = franchises,
            byeSchedule = byeSchedule,
            pinnedMatchByWeek = pinnedMatchByWeek
        )

        // Seed 2 automatic Holiday Marquee Rivalry games + 1 non-NorthAmerica International Showcase game
        val seededSlots = seedSignatureMarqueeSlates(
            slots = allSlots,
            regularSeasonWeeks = weeks,
            franchises = franchises,
            rivalries = rivalries,
            sportType = sportType,
            preferredIntlWeek = if (clampedByes > 0) defaultIntlWeek else null,
            preferredIntlPair = if (clampedByes > 0) defaultIntlPair else null
        )

        return validateAndRecompute(
            plan = SeasonSchedulePlan(
                targetYear = targetYear,
                regularSeasonWeeks = weeks,
                slots = seededSlots,
                approvalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS,
                lastVoteSummary = if (clampedByes > 0) {
                    "Draft generated ($weeks weeks • ${weeks - clampedByes}G + $clampedByes Bye): balanced middle-season byes & auto post-Intl rest."
                } else {
                    "Draft generated ($weeks weeks): 2x same-division matchups prioritized, then conference & interleague."
                },
                byeWeeksPerTeam = clampedByes
            ),
            franchises = franchises,
            unionAgreement = LaborUnionAgreement()
        )
    }

    private fun pickInternationalPairForAutoBye(
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>
    ): Pair<String, String>? {
        if (franchises.size < 2) return null
        val nonBigPair = franchises.filter { !it.isBigMarketForBye() && !it.isGenerationalForBye() }
        if (nonBigPair.size >= 2) {
            return nonBigPair[0].id to nonBigPair[1].id
        }
        val first = franchises.minByOrNull { (if (it.isBigMarketForBye()) 2 else 0) + (if (it.isGenerationalForBye()) 2 else 0) }
            ?: franchises[0]
        val second = franchises
            .filter { it.id != first.id }
            .minByOrNull { (if (it.isBigMarketForBye()) 2 else 0) + (if (it.isGenerationalForBye()) 2 else 0) }
            ?: franchises[1]
        return first.id to second.id
    }

    private fun computeBalancedByeAssignments(
        weeks: Int,
        byeWeeksPerTeam: Int,
        franchises: List<Franchise>,
        forcedByesByWeek: Map<Int, Set<String>> = emptyMap(),
        targetYear: Int = 2026
    ): Map<Int, Set<String>> {
        val clampedByes = byeWeeksPerTeam.coerceIn(0, 2)
        if (clampedByes == 0 || franchises.size < 4) return emptyMap()
        val validWeeks = validByeWeeksRange(weeks).toList()
        if (validWeeks.isEmpty()) return emptyMap()

        val teamById = franchises.associateBy { it.id }
        val totalTeams = franchises.size
        val isEvenTeamCount = totalTeams % 2 == 0
        val totalSlotsNeeded = totalTeams * clampedByes

        // Pick active bye weeks spaced evenly across valid middle weeks, always respecting forced weeks
        val forcedWeeks = forcedByesByWeek.keys.filter { it in validWeeks }
        val unitSize = if (isEvenTeamCount) 2 else 1
        val totalUnitsNeeded = (totalSlotsNeeded + unitSize - 1) / unitSize
        val targetActiveWeekCount = minOf(maxOf(totalUnitsNeeded, forcedWeeks.size), validWeeks.size)

        val selectedActiveWeeks = mutableSetOf<Int>()
        selectedActiveWeeks.addAll(forcedWeeks)
        if (selectedActiveWeeks.size < targetActiveWeekCount) {
            val remainingSlots = targetActiveWeekCount - selectedActiveWeeks.size
            val candidatePool = validWeeks.filter { it !in selectedActiveWeeks }
            if (candidatePool.isNotEmpty() && remainingSlots > 0) {
                for (i in 0 until remainingSlots) {
                    val idx = if (remainingSlots == 1) {
                        candidatePool.size / 2
                    } else {
                        ((i * (candidatePool.size - 1).coerceAtLeast(0)) / (remainingSlots - 1).coerceAtLeast(1))
                            .coerceIn(0, candidatePool.lastIndex)
                    }
                    var pickIdx = idx
                    while (candidatePool[pickIdx] in selectedActiveWeeks && pickIdx < candidatePool.lastIndex) {
                        pickIdx++
                    }
                    while (candidatePool[pickIdx] in selectedActiveWeeks && pickIdx > 0) {
                        pickIdx--
                    }
                    selectedActiveWeeks.add(candidatePool[pickIdx])
                }
            }
        }
        val activeWeeksSorted = selectedActiveWeeks.sorted()

        val weekCapacity = mutableMapOf<Int, Int>().withDefault { 0 }
        activeWeeksSorted.forEach { w ->
            val forcedCount = forcedByesByWeek[w]?.size ?: 0
            val roundedForced = if (isEvenTeamCount && forcedCount % 2 != 0) forcedCount + 1 else forcedCount
            weekCapacity[w] = maxOf(unitSize, roundedForced)
        }
        var currentTotalCap = weekCapacity.values.sum()
        var expandCursor = 0
        while (currentTotalCap < totalSlotsNeeded && activeWeeksSorted.isNotEmpty()) {
            val w = activeWeeksSorted[expandCursor % activeWeeksSorted.size]
            val delta = minOf(unitSize, if (isEvenTeamCount) 2 else (totalSlotsNeeded - currentTotalCap))
            weekCapacity[w] = weekCapacity.getValue(w) + delta
            currentTotalCap += delta
            expandCursor++
        }
        // If total capacity slightly overshoots totalSlotsNeeded due to even rounding, trim evenly from unforced weeks
        var shrinkCursor = activeWeeksSorted.lastIndex
        while (currentTotalCap > totalSlotsNeeded && shrinkCursor >= 0) {
            val w = activeWeeksSorted[shrinkCursor]
            val forcedCount = forcedByesByWeek[w]?.size ?: 0
            val curr = weekCapacity.getValue(w)
            if (curr - unitSize >= forcedCount && curr - unitSize >= 0) {
                weekCapacity[w] = curr - unitSize
                currentTotalCap -= unitSize
            }
            shrinkCursor--
        }

        val assignedByWeek = mutableMapOf<Int, MutableSet<String>>()
        activeWeeksSorted.forEach { assignedByWeek[it] = mutableSetOf() }
        val assignedWeeksForTeam = mutableMapOf<String, MutableList<Int>>()
        franchises.forEach { assignedWeeksForTeam[it.id] = mutableListOf() }

        // 1. Place forced automatic post-international bye teams first
        forcedByesByWeek.forEach { (wk, forcedIds) ->
            if (wk in validWeeks) {
                val bucket = assignedByWeek.getOrPut(wk) { mutableSetOf() }
                forcedIds.forEach { id ->
                    if (id in teamById && assignedWeeksForTeam[id]!!.size < clampedByes) {
                        bucket.add(id)
                        assignedWeeksForTeam[id]!!.add(wk)
                    }
                }
            }
        }

        // 2. Assign remaining bye round slots using MRV (Big-Market & Generational teams first)
        val splitPoint = validWeeks[validWeeks.size / 2]
        for (round in 0 until clampedByes) {
            val teamsNeedingRound = franchises
                .filter { assignedWeeksForTeam[it.id]!!.size <= round }
                .sortedWith(
                    compareByDescending<Franchise> { it.isBigMarketForBye() }
                        .thenByDescending { it.isGenerationalForBye() }
                        .thenBy { ((it.id.hashCode() + targetYear + round * 13) and 0x7FFFFFFF) }
                )

            for (team in teamsNeedingRound) {
                val alreadyAssigned = assignedWeeksForTeam[team.id]!!
                val candidates = activeWeeksSorted.filter { w ->
                    w !in alreadyAssigned &&
                        assignedByWeek.getValue(w).size < weekCapacity.getValue(w)
                }.ifEmpty {
                    validWeeks.filter { w -> w !in alreadyAssigned }
                }
                if (candidates.isEmpty()) continue

                val isBig = team.isBigMarketForBye()
                val isGen = team.isGenerationalForBye()

                val bestWeek = candidates.minByOrNull { w ->
                    val existingInWeek = assignedByWeek.getValue(w).mapNotNull { teamById[it] }
                    val bigCollision = if (isBig && existingInWeek.any { it.isBigMarketForBye() }) 1_000_000 else 0
                    val genCollision = if (isGen && existingInWeek.any { it.isGenerationalForBye() }) 1_000_000 else 0
                    val sameTeamClosePenalty = alreadyAssigned.minOfOrNull { prevW ->
                        val dist = abs(w - prevW)
                        when {
                            dist <= 1 -> 50_000
                            dist == 2 -> 12_000
                            dist == 3 -> 2_000
                            else -> 0
                        }
                    } ?: 0
                    val halfBalancePenalty = if (clampedByes == 2) {
                        if (alreadyAssigned.isEmpty() && round == 0 && w >= splitPoint) 400
                        else if (round == 1 && alreadyAssigned.any { it < splitPoint } && w < splitPoint) 6_000
                        else if (round == 1 && alreadyAssigned.any { it >= splitPoint } && w >= splitPoint) 6_000
                        else 0
                    } else 0
                    val fillRatioPenalty = assignedByWeek.getValue(w).size * 150
                    bigCollision + genCollision + sameTeamClosePenalty + halfBalancePenalty + fillRatioPenalty
                } ?: continue

                assignedByWeek.getOrPut(bestWeek) { mutableSetOf() }.add(team.id)
                alreadyAssigned.add(bestWeek)
            }
        }

        // Guarantee even count in every week when totalTeams is even
        if (isEvenTeamCount) {
            val oddWeeks = assignedByWeek.entries.filter { it.value.size % 2 != 0 }.map { it.key }.sorted()
            var pairIdx = 0
            while (pairIdx + 1 < oddWeeks.size) {
                val wFrom = oddWeeks[pairIdx + 1]
                val wTo = oddWeeks[pairIdx]
                val candidateTeam = assignedByWeek[wFrom]?.firstOrNull { tid ->
                    tid !in assignedByWeek.getValue(wTo) &&
                        forcedByesByWeek[wFrom]?.contains(tid) != true
                }
                if (candidateTeam != null) {
                    assignedByWeek[wFrom]?.remove(candidateTeam)
                    assignedByWeek[wTo]?.add(candidateTeam)
                }
                pairIdx += 2
            }
        }

        return assignedByWeek.filterValues { it.isNotEmpty() }.mapValues { it.value.toSet() }
    }

    private fun generatePrioritizedSeasonSlots(
        targetYear: Int,
        weeks: Int,
        franchises: List<Franchise>,
        startWeek: Int = 1,
        existingSlots: List<ScheduledGameSlot> = emptyList(),
        byeSchedule: Map<Int, Set<String>> = emptyMap(),
        pinnedMatchByWeek: Map<Int, Pair<String, String>> = emptyMap()
    ): List<ScheduledGameSlot> {
        val allIds = franchises.map { it.id }
        if (allIds.size < 2) return emptyList()

        val teamById = franchises.associateBy { it.id }

        val pairPlayCount = mutableMapOf<Pair<String, String>, Int>()
        val lastPlayedWeek = mutableMapOf<Pair<String, String>, Int>()
        val lastHomeByPair = mutableMapOf<Pair<String, String>, String>()
        val homeCount = mutableMapOf<String, Int>().withDefault { 0 }
        val awayCount = mutableMapOf<String, Int>().withDefault { 0 }
        val byeCount = mutableMapOf<String, Int>().withDefault { 0 }
        val lastByeWeek = mutableMapOf<String, Int>()

        fun pairKey(a: String, b: String): Pair<String, String> = if (a < b) a to b else b to a

        existingSlots.sortedBy { it.week }.forEach { slot ->
            val key = pairKey(slot.homeTeamId, slot.awayTeamId)
            pairPlayCount[key] = (pairPlayCount[key] ?: 0) + 1
            lastPlayedWeek[key] = maxOf(lastPlayedWeek[key] ?: 0, slot.week)
            lastHomeByPair[key] = slot.homeTeamId
            homeCount[slot.homeTeamId] = homeCount.getValue(slot.homeTeamId) + 1
            awayCount[slot.awayTeamId] = awayCount.getValue(slot.awayTeamId) + 1
        }

        fun scoreEdge(u: String, v: String, week: Int): Long {
            if (u == "BYE" || v == "BYE") {
                val real = if (u == "BYE") v else u
                val byes = byeCount.getValue(real)
                val backToBackBye = if (lastByeWeek[real] == week - 1) 40_000L else 0L
                return -20_000L - (byes * 50_000L) - backToBackBye
            }
            val tA = teamById[u] ?: return -100_000L
            val tB = teamById[v] ?: return -100_000L
            val divA = tA.divisionId.ifBlank { tA.division.name }
            val divB = tB.divisionId.ifBlank { tB.division.name }
            val sameDiv = divA == divB
            val sameConf = tA.conference == tB.conference
            val key = pairKey(u, v)
            val count = pairPlayCount[key] ?: 0
            val tierScore = when {
                sameDiv && count == 0 -> 120_000L
                sameDiv && count == 1 -> 95_000L
                sameConf && count == 0 -> 45_000L
                sameConf && count == 1 -> 28_000L
                !sameConf && count == 0 -> 14_000L
                sameDiv -> 7_000L - (count * 2_200L)
                sameConf -> 3_500L - (count * 2_200L)
                else -> 1_200L - (count * 2_200L)
            }
            val backToBackPenalty = if (lastPlayedWeek[key] == week - 1) -10_000L else 0L
            val jitter = (((u.hashCode() * 31 + v.hashCode() + week * 17 + targetYear) and 0x7FFFFFFF) % 37).toLong()
            return tierScore + backToBackPenalty + jitter
        }

        val allSlots = mutableListOf<ScheduledGameSlot>()
        for (week in startWeek..weeks) {
            val preAssignedByes = byeSchedule[week].orEmpty()
            val weekActiveIds = allIds.filter { it !in preAssignedByes }.toMutableList()
            val pinned = pinnedMatchByWeek[week]?.takeIf { (pA, pB) ->
                pA in weekActiveIds && pB in weekActiveIds && pA != pB
            }
            if (pinned != null) {
                weekActiveIds.remove(pinned.first)
                weekActiveIds.remove(pinned.second)
            }

            if (weekActiveIds.size % 2 != 0) weekActiveIds.add("BYE")
            val n = weekActiveIds.size

            // Build candidate pairs sorted by priority score
            val candidatePairs = mutableListOf<Triple<String, String, Long>>()
            for (i in 0 until n) {
                for (j in i + 1 until n) {
                    candidatePairs.add(Triple(weekActiveIds[i], weekActiveIds[j], scoreEdge(weekActiveIds[i], weekActiveIds[j], week)))
                }
            }
            candidatePairs.sortByDescending { it.third }

            val used = mutableSetOf<String>()
            val matching = mutableListOf<Pair<String, String>>()
            for ((u, v, _) in candidatePairs) {
                if (u !in used && v !in used) {
                    used.add(u)
                    used.add(v)
                    matching.add(u to v)
                }
            }

            // 2-opt local optimization to maximize weekly matching priority score
            var improved = true
            var pass = 0
            while (improved && pass < 40) {
                improved = false
                pass++
                outer@ for (i in 0 until matching.size) {
                    for (j in i + 1 until matching.size) {
                        val (a, b) = matching[i]
                        val (c, d) = matching[j]
                        val currScore = scoreEdge(a, b, week) + scoreEdge(c, d, week)
                        val opt1Score = scoreEdge(a, c, week) + scoreEdge(b, d, week)
                        val opt2Score = scoreEdge(a, d, week) + scoreEdge(b, c, week)
                        if (opt1Score > currScore && opt1Score >= opt2Score) {
                            matching[i] = a to c
                            matching[j] = b to d
                            improved = true
                            break@outer
                        } else if (opt2Score > currScore) {
                            matching[i] = a to d
                            matching[j] = b to c
                            improved = true
                            break@outer
                        }
                    }
                }
            }

            val weekPairs = (listOfNotNull(pinned) + matching.filter { it.first != "BYE" && it.second != "BYE" })
            matching.firstOrNull { it.first == "BYE" || it.second == "BYE" }?.let { byePair ->
                val byeTeam = if (byePair.first == "BYE") byePair.second else byePair.first
                byeCount[byeTeam] = byeCount.getValue(byeTeam) + 1
                lastByeWeek[byeTeam] = week
            }
            preAssignedByes.forEach { tid ->
                byeCount[tid] = byeCount.getValue(tid) + 1
                lastByeWeek[tid] = week
            }

            // Order marquee games first for broadcast assignment (same division/conference highlight -> Prime Time)
            val orderedPairs = weekPairs.sortedByDescending { (a, b) -> scoreEdge(a, b, week) }
            val totalGames = orderedPairs.size
            orderedPairs.forEachIndexed { gameIndex, (a, b) ->
                val key = pairKey(a, b)
                val prevHome = lastHomeByPair[key]
                val aHomeBias = homeCount.getValue(a) - awayCount.getValue(a)
                val bHomeBias = homeCount.getValue(b) - awayCount.getValue(b)
                val homeId: String
                val awayId: String
                when {
                    prevHome == a -> {
                        homeId = b
                        awayId = a
                    }
                    prevHome == b -> {
                        homeId = a
                        awayId = b
                    }
                    aHomeBias <= bHomeBias -> {
                        homeId = a
                        awayId = b
                    }
                    else -> {
                        homeId = b
                        awayId = a
                    }
                }
                pairPlayCount[key] = (pairPlayCount[key] ?: 0) + 1
                lastPlayedWeek[key] = week
                lastHomeByPair[key] = homeId
                homeCount[homeId] = homeCount.getValue(homeId) + 1
                awayCount[awayId] = awayCount.getValue(awayId) + 1

                val assignedSlot = when {
                    gameIndex == 0 -> GameBroadcastSlot.PRIME_TIME
                    gameIndex == 1 && franchises.size >= 6 -> GameBroadcastSlot.STREAMING
                    else -> GameBroadcastSlot.REGIONAL
                }
                val assignedRestDays = if (week > 1 && week % 2 == 0 && gameIndex == (week % totalGames.coerceAtLeast(1))) {
                    4
                } else {
                    TravelFatigueMarketEngine.DEFAULT_NORMAL_REST_DAYS
                }
                allSlots.add(
                    ScheduledGameSlot(
                        id = "slot_y${targetYear}_w${week}_$gameIndex",
                        week = week,
                        homeTeamId = homeId,
                        awayTeamId = awayId,
                        broadcastSlot = assignedSlot,
                        restDays = assignedRestDays
                    )
                )
            }
        }
        return allSlots
    }

    private fun seedSignatureMarqueeSlates(
        slots: List<ScheduledGameSlot>,
        regularSeasonWeeks: Int,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        sportType: SportType,
        preferredIntlWeek: Int? = null,
        preferredIntlPair: Pair<String, String>? = null
    ): List<ScheduledGameSlot> {
        val mutable = slots.toMutableList()
        val topRivalry = rivalries.maxByOrNull { it.intensity }

        // 1. Opening Night Marquee (Week 1)
        val w1Idx = if (topRivalry != null) {
            mutable.indexOfFirst {
                it.week == 1 && (
                    (it.homeTeamId == topRivalry.teamAId && it.awayTeamId == topRivalry.teamBId) ||
                        (it.homeTeamId == topRivalry.teamBId && it.awayTeamId == topRivalry.teamAId)
                    )
            }.takeIf { it >= 0 } ?: mutable.indexOfFirst { it.week == 1 }
        } else {
            mutable.indexOfFirst { it.week == 1 }
        }
        if (w1Idx >= 0) {
            val slot = mutable[w1Idx]
            val prevPrimeIdx = mutable.indexOfFirst { it.week == 1 && it.broadcastSlot == GameBroadcastSlot.PRIME_TIME }
            if (prevPrimeIdx >= 0 && prevPrimeIdx != w1Idx) {
                mutable[prevPrimeIdx] = mutable[prevPrimeIdx].copy(broadcastSlot = slot.broadcastSlot)
            }
            val home = franchises.find { it.id == slot.homeTeamId }
            val away = franchises.find { it.id == slot.awayTeamId }
            mutable[w1Idx] = slot.copy(
                holidayTentpole = HolidayTentpole.OPENING_NIGHT,
                isMarqueeRivalry = true,
                broadcastSlot = GameBroadcastSlot.PRIME_TIME,
                rivalryTitle = topRivalry?.takeIf {
                    (it.teamAId == slot.homeTeamId && it.teamBId == slot.awayTeamId) ||
                        (it.teamBId == slot.homeTeamId && it.teamAId == slot.awayTeamId)
                }?.rivalryName ?: "Opening Night Rivalry: ${home?.nickname ?: "Home"} vs ${away?.nickname ?: "Away"}"
            )
        }

        // 2. Christmas / Midseason Holiday Showcase
        val holidayWeek = recommendedWeekForHoliday(HolidayTentpole.CHRISTMAS_SHOWCASE, regularSeasonWeeks)
        val holIdx = mutable.indexOfFirst { it.week == holidayWeek && !it.isHolidayGame }
        if (holIdx >= 0) {
            val slot = mutable[holIdx]
            val prevPrimeIdx = mutable.indexOfFirst { it.week == holidayWeek && it.broadcastSlot == GameBroadcastSlot.PRIME_TIME }
            if (prevPrimeIdx >= 0 && prevPrimeIdx != holIdx) {
                mutable[prevPrimeIdx] = mutable[prevPrimeIdx].copy(broadcastSlot = slot.broadcastSlot)
            }
            val home = franchises.find { it.id == slot.homeTeamId }
            val away = franchises.find { it.id == slot.awayTeamId }
            val matchedRiv = rivalries.firstOrNull {
                (it.teamAId == slot.homeTeamId && it.teamBId == slot.awayTeamId) ||
                    (it.teamBId == slot.homeTeamId && it.teamAId == slot.awayTeamId)
            }
            mutable[holIdx] = slot.copy(
                holidayTentpole = HolidayTentpole.CHRISTMAS_SHOWCASE,
                isMarqueeRivalry = true,
                broadcastSlot = GameBroadcastSlot.PRIME_TIME,
                rivalryTitle = matchedRiv?.rivalryName ?: "Christmas Primetime: ${home?.cityName ?: ""} vs ${away?.cityName ?: ""}"
            )
        }

        // 3. International Showcase Game (Non-NorthAmerica continent bloc by default)
        val intlWeek = preferredIntlWeek ?: (allStarWeekFor(regularSeasonWeeks) - 2).coerceIn(2, regularSeasonWeeks - 1)
        val defaultVenue = when (sportType) {
            SportType.FOOTBALL, SportType.SOCCER -> InternationalVenueCatalog.allVenues[0] // London (Europe)
            SportType.BASKETBALL -> InternationalVenueCatalog.allVenues[3] // Paris (Europe)
            SportType.BASEBALL -> InternationalVenueCatalog.allVenues[1] // Tokyo Dome (AsiaOceania)
            SportType.HOCKEY -> InternationalVenueCatalog.allVenues[4] // Munich (Europe)
        }
        val intlIdx = preferredIntlPair?.let { (pA, pB) ->
            mutable.indexOfFirst { s ->
                s.week == intlWeek &&
                    ((s.homeTeamId == pA && s.awayTeamId == pB) || (s.homeTeamId == pB && s.awayTeamId == pA))
            }.takeIf { it >= 0 }
        } ?: mutable.indexOfFirst { it.week == intlWeek && !it.isHolidayGame }
            .takeIf { it >= 0 } ?: mutable.indexOfFirst { it.week == intlWeek }
        if (intlIdx >= 0) {
            val slot = mutable[intlIdx]
            mutable[intlIdx] = slot.copy(
                internationalVenueId = defaultVenue.id,
                internationalVenueLabel = defaultVenue.fullVenueLabel
            )
        }

        return mutable
    }

    fun resizeScheduleForSeasonLength(
        plan: SeasonSchedulePlan,
        newRegularSeasonWeeks: Int,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        unionAgreement: LaborUnionAgreement,
        newByeWeeksPerTeam: Int? = null
    ): SeasonSchedulePlan {
        val targetWeeks = newRegularSeasonWeeks.coerceIn(14, 24)
        val effectiveByes = (newByeWeeksPerTeam ?: plan.byeWeeksPerTeam).coerceIn(0, 2)
        if (targetWeeks == plan.regularSeasonWeeks &&
            effectiveByes == plan.byeWeeksPerTeam &&
            plan.slots.isNotEmpty()
        ) {
            return validateAndRecompute(plan, franchises, unionAgreement)
        }

        if (effectiveByes > 0 && effectiveByes != plan.byeWeeksPerTeam) {
            val reg = generateFullSeasonSchedule(
                targetYear = plan.targetYear,
                regularSeasonWeeks = targetWeeks,
                franchises = franchises,
                rivalries = rivalries,
                cities = emptyList(),
                sportType = SportType.BASKETBALL,
                byeWeeksPerTeam = effectiveByes
            )
            val resetStatus = if (plan.isApproved) ScheduleApprovalStatus.DRAFT_IN_PROGRESS else plan.approvalStatus
            return validateAndRecompute(
                plan = reg.copy(
                    approvalStatus = resetStatus,
                    lastVoteSummary = "Calendar updated to $targetWeeks weeks ($effectiveByes Bye Weeks/team) — submit for Board approval."
                ),
                franchises = franchises,
                unionAgreement = unionAgreement
            )
        }

        val kept = plan.slots.filter { it.week <= targetWeeks }.toMutableList()
        if (targetWeeks > plan.regularSeasonWeeks) {
            kept.addAll(
                generatePrioritizedSeasonSlots(
                    targetYear = plan.targetYear,
                    weeks = targetWeeks,
                    franchises = franchises,
                    startWeek = plan.regularSeasonWeeks + 1,
                    existingSlots = kept
                )
            )
        }

        // Migrate any RIVALRY_FINALE game previously on old final week to the new final week
        if (targetWeeks > plan.regularSeasonWeeks) {
            val oldFinaleSlotIdx = kept.indexOfFirst { it.holidayTentpole == HolidayTentpole.RIVALRY_FINALE && it.week == plan.regularSeasonWeeks }
            val newFinaleIdx = kept.indexOfFirst { it.week == targetWeeks }
            if (oldFinaleSlotIdx >= 0 && newFinaleIdx >= 0) {
                val oldSlot = kept[oldFinaleSlotIdx]
                val newSlot = kept[newFinaleIdx]
                kept[oldFinaleSlotIdx] = oldSlot.copy(holidayTentpole = HolidayTentpole.NONE, isMarqueeRivalry = false, rivalryTitle = null)
                kept[newFinaleIdx] = newSlot.copy(
                    holidayTentpole = HolidayTentpole.RIVALRY_FINALE,
                    isMarqueeRivalry = true,
                    rivalryTitle = oldSlot.rivalryTitle ?: "Season Finale Showdown"
                )
            }
        }

        val resetStatus = if (plan.isApproved) ScheduleApprovalStatus.DRAFT_IN_PROGRESS else plan.approvalStatus
        return validateAndRecompute(
            plan = plan.copy(
                regularSeasonWeeks = targetWeeks,
                byeWeeksPerTeam = effectiveByes,
                slots = kept,
                approvalStatus = resetStatus,
                lastVoteSummary = "Calendar resized to $targetWeeks regular season weeks — submit for Board approval."
            ),
            franchises = franchises,
            unionAgreement = unionAgreement
        )
    }

    fun flipHomeAway(
        plan: SeasonSchedulePlan,
        slotId: String,
        franchises: List<Franchise>,
        unionAgreement: LaborUnionAgreement
    ): SeasonSchedulePlan {
        val updated = plan.slots.map { slot ->
            if (slot.id == slotId) {
                slot.copy(homeTeamId = slot.awayTeamId, awayTeamId = slot.homeTeamId)
            } else slot
        }
        return validateAndRecompute(
            plan = plan.copy(
                slots = updated,
                approvalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS
            ),
            franchises = franchises,
            unionAgreement = unionAgreement
        )
    }

    fun swapMatchupTeam(
        plan: SeasonSchedulePlan,
        slotId: String,
        replaceHome: Boolean,
        newTeamId: String,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        unionAgreement: LaborUnionAgreement
    ): SeasonSchedulePlan {
        val target = plan.slots.firstOrNull { it.id == slotId } ?: return plan
        val oldTeamId = if (replaceHome) target.homeTeamId else target.awayTeamId
        val otherTeamInSlot = if (replaceHome) target.awayTeamId else target.homeTeamId
        if (newTeamId == oldTeamId || newTeamId == otherTeamInSlot) return plan

        // Find if newTeamId is already scheduled in another slot this same week and swap cleanly
        val siblingSlot = plan.slots.firstOrNull {
            it.week == target.week && it.id != slotId && (it.homeTeamId == newTeamId || it.awayTeamId == newTeamId)
        }

        val updated = plan.slots.map { slot ->
            when (slot.id) {
                slotId -> {
                    val nextHome = if (replaceHome) newTeamId else slot.homeTeamId
                    val nextAway = if (replaceHome) slot.awayTeamId else newTeamId
                    val riv = rivalries.firstOrNull {
                        (it.teamAId == nextHome && it.teamBId == nextAway) ||
                            (it.teamBId == nextHome && it.teamAId == nextAway)
                    }
                    val homeName = franchises.find { it.id == nextHome }?.cityName ?: "Home"
                    val awayName = franchises.find { it.id == nextAway }?.cityName ?: "Away"
                    slot.copy(
                        homeTeamId = nextHome,
                        awayTeamId = nextAway,
                        rivalryTitle = when {
                            riv != null -> riv.rivalryName
                            slot.isHolidayGame -> "${slot.holidayTentpole.shortBadge}: $homeName vs $awayName"
                            else -> slot.rivalryTitle
                        }
                    )
                }
                siblingSlot?.id -> {
                    if (slot.homeTeamId == newTeamId) {
                        slot.copy(homeTeamId = oldTeamId)
                    } else {
                        slot.copy(awayTeamId = oldTeamId)
                    }
                }
                else -> slot
            }
        }
        return validateAndRecompute(
            plan = plan.copy(
                slots = updated,
                approvalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS
            ),
            franchises = franchises,
            unionAgreement = unionAgreement
        )
    }

    fun moveMatchToWeek(
        plan: SeasonSchedulePlan,
        slotId: String,
        targetWeek: Int,
        franchises: List<Franchise>,
        unionAgreement: LaborUnionAgreement
    ): SeasonSchedulePlan {
        val clampedWeek = targetWeek.coerceIn(1, plan.regularSeasonWeeks)
        val source = plan.slots.firstOrNull { it.id == slotId } ?: return plan
        if (source.week == clampedWeek) return plan

        val sourceWeek = source.week
        val slotForHome = plan.slots.firstOrNull {
            it.week == clampedWeek && (it.homeTeamId == source.homeTeamId || it.awayTeamId == source.homeTeamId)
        }
        val slotForAway = plan.slots.firstOrNull {
            it.week == clampedWeek && (it.homeTeamId == source.awayTeamId || it.awayTeamId == source.awayTeamId)
        }

        val updated: List<ScheduledGameSlot> = when {
            // Same slot in targetWeek already pairs both teams: swap weeks cleanly
            slotForHome != null && slotForHome.id == slotForAway?.id -> {
                plan.slots.map { slot ->
                    when (slot.id) {
                        source.id -> slot.copy(week = clampedWeek)
                        slotForHome.id -> slot.copy(week = sourceWeek)
                        else -> slot
                    }
                }
            }
            // Both teams play different opponents C and D in targetWeek:
            // targetWeek gets source (A vs B) + slotForAway repurposed as (C vs D)
            // sourceWeek gets slotForHome (A vs C) and C's former sourceWeek slot replaces C with B -> (B vs E)
            slotForHome != null && slotForAway != null -> {
                val partnerC = if (slotForHome.homeTeamId == source.homeTeamId) slotForHome.awayTeamId else slotForHome.homeTeamId
                val partnerD = if (slotForAway.homeTeamId == source.awayTeamId) slotForAway.awayTeamId else slotForAway.homeTeamId
                val sourceWeekSlotForC = plan.slots.firstOrNull {
                    it.week == sourceWeek && it.id != source.id && (it.homeTeamId == partnerC || it.awayTeamId == partnerC)
                }
                plan.slots.map { slot ->
                    when (slot.id) {
                        source.id -> slot.copy(week = clampedWeek)
                        slotForAway.id -> slot.copy(
                            homeTeamId = partnerC,
                            awayTeamId = partnerD,
                            rivalryTitle = if (slot.isHolidayGame) "${slot.holidayTentpole.shortBadge} Matchup" else null
                        )
                        slotForHome.id -> slot.copy(week = sourceWeek)
                        sourceWeekSlotForC?.id -> {
                            val nextHome = if (slot.homeTeamId == partnerC) source.awayTeamId else slot.homeTeamId
                            val nextAway = if (slot.awayTeamId == partnerC) source.awayTeamId else slot.awayTeamId
                            slot.copy(
                                homeTeamId = nextHome,
                                awayTeamId = nextAway,
                                rivalryTitle = if (slot.isHolidayGame) "${slot.holidayTentpole.shortBadge} Matchup" else null
                            )
                        }
                        else -> slot
                    }
                }
            }
            // Only homeTeam has a game in targetWeek (awayTeam had a bye in targetWeek)
            slotForHome != null -> {
                val partnerC = if (slotForHome.homeTeamId == source.homeTeamId) slotForHome.awayTeamId else slotForHome.homeTeamId
                val sourceWeekSlotForC = plan.slots.firstOrNull {
                    it.week == sourceWeek && it.id != source.id && (it.homeTeamId == partnerC || it.awayTeamId == partnerC)
                }
                plan.slots.map { slot ->
                    when (slot.id) {
                        source.id -> slot.copy(week = clampedWeek)
                        slotForHome.id -> slot.copy(week = sourceWeek)
                        sourceWeekSlotForC?.id -> {
                            val nextHome = if (slot.homeTeamId == partnerC) source.awayTeamId else slot.homeTeamId
                            val nextAway = if (slot.awayTeamId == partnerC) source.awayTeamId else slot.awayTeamId
                            slot.copy(homeTeamId = nextHome, awayTeamId = nextAway)
                        }
                        else -> slot
                    }
                }
            }
            // Only awayTeam has a game in targetWeek (homeTeam had a bye in targetWeek)
            slotForAway != null -> {
                val partnerD = if (slotForAway.homeTeamId == source.awayTeamId) slotForAway.awayTeamId else slotForAway.homeTeamId
                val sourceWeekSlotForD = plan.slots.firstOrNull {
                    it.week == sourceWeek && it.id != source.id && (it.homeTeamId == partnerD || it.awayTeamId == partnerD)
                }
                plan.slots.map { slot ->
                    when (slot.id) {
                        source.id -> slot.copy(week = clampedWeek)
                        slotForAway.id -> slot.copy(week = sourceWeek)
                        sourceWeekSlotForD?.id -> {
                            val nextHome = if (slot.homeTeamId == partnerD) source.homeTeamId else slot.homeTeamId
                            val nextAway = if (slot.awayTeamId == partnerD) source.homeTeamId else slot.awayTeamId
                            slot.copy(homeTeamId = nextHome, awayTeamId = nextAway)
                        }
                        else -> slot
                    }
                }
            }
            else -> {
                val swapCandidate = plan.slots.firstOrNull { it.week == clampedWeek && !it.isHolidayGame && !it.isInternationalGame }
                    ?: plan.slots.firstOrNull { it.week == clampedWeek }
                plan.slots.map { slot ->
                    when {
                        slot.id == source.id -> slot.copy(week = clampedWeek)
                        swapCandidate != null && slot.id == swapCandidate.id -> slot.copy(week = sourceWeek)
                        else -> slot
                    }
                }
            }
        }
        val overriddenKeys = plan.overriddenAutoIntlByeSlots.toMutableSet()
        listOf(source.homeTeamId, source.awayTeamId).forEach { tid ->
            if (plan.isPostInternationalBye(tid, clampedWeek)) {
                plan.slots.firstOrNull { s ->
                    s.week == clampedWeek - 1 &&
                        s.isInternationalGame &&
                        (s.homeTeamId == tid || s.awayTeamId == tid)
                }?.let { intlSlot ->
                    overriddenKeys.add("${intlSlot.id}_$tid")
                }
            }
        }
        return validateAndRecompute(
            plan = plan.copy(
                slots = updated,
                overriddenAutoIntlByeSlots = overriddenKeys,
                approvalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS
            ),
            franchises = franchises,
            unionAgreement = unionAgreement
        )
    }

    fun setHolidayMarqueeOnSlot(
        plan: SeasonSchedulePlan,
        slotId: String,
        tentpole: HolidayTentpole,
        customRivalryTitle: String? = null,
        promoteAsMarqueeRivalry: Boolean = tentpole != HolidayTentpole.NONE,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        unionAgreement: LaborUnionAgreement
    ): SeasonSchedulePlan {
        val updated = plan.slots.map { slot ->
            if (slot.id == slotId) {
                val home = franchises.find { it.id == slot.homeTeamId }
                val away = franchises.find { it.id == slot.awayTeamId }
                val matchedRiv = rivalries.firstOrNull {
                    (it.teamAId == slot.homeTeamId && it.teamBId == slot.awayTeamId) ||
                        (it.teamBId == slot.homeTeamId && it.teamAId == slot.awayTeamId)
                }
                val nextTitle = when {
                    tentpole == HolidayTentpole.NONE -> matchedRiv?.rivalryName
                    !customRivalryTitle.isNullOrBlank() -> customRivalryTitle
                    matchedRiv != null -> matchedRiv.rivalryName
                    else -> "${tentpole.shortBadge} Showdown: ${home?.nickname ?: "Home"} vs ${away?.nickname ?: "Away"}"
                }
                slot.copy(
                    holidayTentpole = tentpole,
                    isMarqueeRivalry = tentpole != HolidayTentpole.NONE && promoteAsMarqueeRivalry,
                    rivalryTitle = nextTitle
                )
            } else slot
        }
        return validateAndRecompute(
            plan = plan.copy(
                slots = updated,
                approvalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS
            ),
            franchises = franchises,
            unionAgreement = unionAgreement
        )
    }

    fun assignInternationalVenueToSlot(
        plan: SeasonSchedulePlan,
        slotId: String,
        venueId: String?,
        franchises: List<Franchise>,
        unionAgreement: LaborUnionAgreement
    ): SeasonSchedulePlan {
        val venue = InternationalVenueCatalog.findById(venueId)
        val targetSlot = plan.slots.firstOrNull { it.id == slotId }
        val updatedSlots = plan.slots.map { slot ->
            if (slot.id == slotId) {
                slot.copy(
                    internationalVenueId = venue?.id,
                    internationalVenueLabel = venue?.fullVenueLabel
                )
            } else slot
        }
        var workingPlan = plan.copy(
            slots = updatedSlots,
            approvalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS
        )

        // Automatic International Bye: when a non-NorthAmerica showcase is placed, assign both clubs
        // a bye week immediately afterward (week + 1) unless already overridden or outside regular slate
        if (targetSlot != null &&
            venue != null &&
            venue.isNonNorthAmerica &&
            plan.byeWeeksPerTeam > 0
        ) {
            val autoByeWeek = targetSlot.week + 1
            val validWindow = validByeWeeksRange(plan.regularSeasonWeeks)
            if (autoByeWeek in validWindow) {
                val nonOverridden = listOf(targetSlot.homeTeamId, targetSlot.awayTeamId).filter { tid ->
                    "${targetSlot.id}_$tid" !in plan.overriddenAutoIntlByeSlots
                }
                if (nonOverridden.isNotEmpty()) {
                    workingPlan = applyAutoPostIntlByeAssignment(
                        plan = workingPlan,
                        intlSlot = targetSlot.copy(
                            internationalVenueId = venue.id,
                            internationalVenueLabel = venue.fullVenueLabel
                        ),
                        autoByeWeek = autoByeWeek,
                        franchises = franchises
                    )
                }
            }
        }

        return validateAndRecompute(
            plan = workingPlan,
            franchises = franchises,
            unionAgreement = unionAgreement
        )
    }

    private fun applyAutoPostIntlByeAssignment(
        plan: SeasonSchedulePlan,
        intlSlot: ScheduledGameSlot,
        autoByeWeek: Int,
        franchises: List<Franchise>
    ): SeasonSchedulePlan {
        val weeks = plan.regularSeasonWeeks
        val byePerTeam = plan.byeWeeksPerTeam.coerceIn(1, 2)
        val homeId = intlSlot.homeTeamId
        val awayId = intlSlot.awayTeamId

        // Preserve any other active international / holiday showcase pins across weeks
        val forcedByes = mutableMapOf<Int, MutableSet<String>>()
        forcedByes.getOrPut(autoByeWeek) { mutableSetOf() }.addAll(listOf(homeId, awayId))

        // Preserve auto-byes of existing non-NA international games if they don't conflict with intlSlot week
        plan.slots.filter {
            it.id != intlSlot.id &&
                it.isInternationalGame &&
                (InternationalVenueCatalog.findById(it.internationalVenueId)?.isNonNorthAmerica == true)
        }.forEach { otherIntl ->
            val wk = otherIntl.week + 1
            if (wk in validByeWeeksRange(weeks) && wk != intlSlot.week) {
                val bucket = forcedByes.getOrPut(wk) { mutableSetOf() }
                if ("${otherIntl.id}_${otherIntl.homeTeamId}" !in plan.overriddenAutoIntlByeSlots) {
                    bucket.add(otherIntl.homeTeamId)
                }
                if ("${otherIntl.id}_${otherIntl.awayTeamId}" !in plan.overriddenAutoIntlByeSlots) {
                    bucket.add(otherIntl.awayTeamId)
                }
            }
        }

        val pinnedMatchByWeek = mutableMapOf<Int, Pair<String, String>>()
        pinnedMatchByWeek[intlSlot.week] = homeId to awayId

        val balancedByes = computeBalancedByeAssignments(
            weeks = weeks,
            byeWeeksPerTeam = byePerTeam,
            franchises = franchises,
            forcedByesByWeek = forcedByes.mapValues { it.value.toSet() },
            targetYear = plan.targetYear
        )

        val rebuiltSlots = generatePrioritizedSeasonSlots(
            targetYear = plan.targetYear,
            weeks = weeks,
            franchises = franchises,
            byeSchedule = balancedByes,
            pinnedMatchByWeek = pinnedMatchByWeek
        ).toMutableList()

        // Re-apply special slot metadata (Intl venue + Holidays) onto matching slots
        val intlIdx = rebuiltSlots.indexOfFirst {
            it.week == intlSlot.week &&
                ((it.homeTeamId == homeId && it.awayTeamId == awayId) ||
                    (it.homeTeamId == awayId && it.awayTeamId == homeId))
        }
        if (intlIdx >= 0) {
            rebuiltSlots[intlIdx] = rebuiltSlots[intlIdx].copy(
                homeTeamId = homeId,
                awayTeamId = awayId,
                internationalVenueId = intlSlot.internationalVenueId,
                internationalVenueLabel = intlSlot.internationalVenueLabel,
                holidayTentpole = intlSlot.holidayTentpole,
                isMarqueeRivalry = intlSlot.isMarqueeRivalry,
                rivalryTitle = intlSlot.rivalryTitle
            )
        }
        // Carry over prior Holiday marquees onto week slots cleanly
        plan.slots.filter { it.id != intlSlot.id && it.isHolidayGame }.forEach { hol ->
            val idx = rebuiltSlots.indexOfFirst {
                it.week == hol.week && !it.isHolidayGame &&
                    ((it.homeTeamId == hol.homeTeamId && it.awayTeamId == hol.awayTeamId) ||
                        (it.homeTeamId == hol.awayTeamId && it.awayTeamId == hol.homeTeamId))
            }.takeIf { it >= 0 } ?: rebuiltSlots.indexOfFirst { it.week == hol.week && !it.isHolidayGame }
            if (idx >= 0) {
                rebuiltSlots[idx] = rebuiltSlots[idx].copy(
                    holidayTentpole = hol.holidayTentpole,
                    isMarqueeRivalry = hol.isMarqueeRivalry,
                    rivalryTitle = hol.rivalryTitle
                )
            }
        }

        return plan.copy(
            slots = rebuiltSlots,
            lastVoteSummary = "International Showcase set at ${intlSlot.internationalVenueLabel}: both teams automatically assigned Week $autoByeWeek Bye."
        )
    }

    fun validateAndRecompute(
        plan: SeasonSchedulePlan,
        franchises: List<Franchise>,
        unionAgreement: LaborUnionAgreement
    ): SeasonSchedulePlan {
        val warnings = mutableListOf<String>()
        var hasErrors = false

        val teamNames = franchises.associate { it.id to it.teamFullName }

        for (w in 1..plan.regularSeasonWeeks) {
            val weekSlots = plan.slots.filter { it.week == w }
            if (weekSlots.isEmpty() && franchises.size >= 2) {
                hasErrors = true
                warnings.add("Week $w has zero scheduled games.")
                continue
            }
            val seen = mutableSetOf<String>()
            weekSlots.forEach { slot ->
                if (slot.homeTeamId == slot.awayTeamId) {
                    hasErrors = true
                    warnings.add("Week $w: ${teamNames[slot.homeTeamId] ?: slot.homeTeamId} is scheduled against itself.")
                }
                if (!seen.add(slot.homeTeamId)) {
                    hasErrors = true
                    warnings.add("Week $w conflict: ${teamNames[slot.homeTeamId] ?: slot.homeTeamId} is double-booked.")
                }
                if (!seen.add(slot.awayTeamId)) {
                    hasErrors = true
                    warnings.add("Week $w conflict: ${teamNames[slot.awayTeamId] ?: slot.awayTeamId} is double-booked.")
                }
            }
        }

        val intlCount = plan.slots.count { it.isInternationalGame }
        if (intlCount > 1 && !unionAgreement.mandatoryPrivateCharterFlights) {
            warnings.add("CBA Advisory: $intlCount international games scheduled without Mandatory Private Charters (+Players Union fatigue risk).")
        }
        if (plan.regularSeasonWeeks >= 20 && !unionAgreement.maxBackToBackGamesLimit) {
            warnings.add("Workload Advisory: ${plan.regularSeasonWeeks}-week slate without Back-to-Back Limits elevates player injury/strike pressure.")
        }

        return plan.copy(
            conflictWarnings = warnings.distinct(),
            hasValidationErrors = hasErrors
        )
    }

    const val FLEX_WINDOW_WEEKS = 4
    const val FLEX_LOW_NATIONAL_HYPE_THRESHOLD = 45
    const val FLEX_HIGH_REGIONAL_HYPE_THRESHOLD = 75
    const val FLEX_INJURY_RISK_BONUS_PCT = 10
    const val FLEX_NETWORK_SATISFACTION_GAIN = 8
    const val FLEX_APPROVE_UNION_DELTA = -4
    const val FLEX_APPROVE_FAN_SENTIMENT_DELTA = -3
    const val FLEX_VETO_UNION_DELTA = +3
    const val FLEX_VETO_TV_PAYOUT_PENALTY_MILLIONS = 3L

    fun computeDynamicHypeScore(
        homeTeamId: String,
        awayTeamId: String,
        franchises: List<Franchise>
    ): Int {
        val home = franchises.find { it.id == homeTeamId }
        val away = franchises.find { it.id == awayTeamId }
        return computeDynamicHypeScore(home, away)
    }

    fun computeDynamicHypeScore(
        homeTeam: Franchise?,
        awayTeam: Franchise?
    ): Int {
        if (homeTeam == null || awayTeam == null) return 50
        val genBoost = maxOf(
            homeTeam.permanentGenerationalHypeBonus,
            awayTeam.permanentGenerationalHypeBonus,
            if (homeTeam.roster.any { it.isGenerational } || awayTeam.roster.any { it.isGenerational }) 15 else 0
        ) + maxOf(homeTeam.tvHypeBonus, awayTeam.tvHypeBonus)
        val homeGames = homeTeam.wins + homeTeam.losses
        val awayGames = awayTeam.wins + awayTeam.losses
        if (homeGames == 0 && awayGames == 0) return (55 + genBoost).coerceIn(5, 99)
        val homePct = if (homeGames > 0) homeTeam.wins.toDouble() / homeGames else 0.5
        val awayPct = if (awayGames > 0) awayTeam.wins.toDouble() / awayGames else 0.5
        val avgPct = (homePct + awayPct) / 2.0
        val diff = abs(homePct - awayPct)
        val lowPct = minOf(homePct, awayPct)
        val winBase = 10.0 + (avgPct * 84.0)
        val matchupModifier = when {
            lowPct >= 0.55 -> 10.0 - (diff * 6.0)
            lowPct >= 0.45 && avgPct >= 0.55 -> 6.0 - (diff * 5.0)
            avgPct <= 0.35 -> -8.0
            diff >= 0.45 -> -6.0
            else -> (1.0 - diff) * 3.0
        }
        return (winBase + matchupModifier + genBoost).roundToInt().coerceIn(5, 99)
    }

    fun isWithinFlexWindow(week: Int, regularSeasonWeeks: Int): Boolean {
        val reg = regularSeasonWeeks.coerceIn(14, 24)
        val startFlexWeek = (reg - FLEX_WINDOW_WEEKS + 1).coerceAtLeast(1)
        return week in startFlexWeek..reg
    }

    fun evaluateNetworkFlexDemand(
        scheduleState: SeasonScheduleState,
        currentYear: Int,
        currentWeek: Int,
        regularSeasonWeeks: Int,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry> = emptyList()
    ): NetworkFlexDemand? {
        if (!isWithinFlexWindow(currentWeek, regularSeasonWeeks)) return null
        val weekKey = "${currentYear}_w${currentWeek}"
        if (weekKey in scheduleState.flexEvaluatedWeeks) return null
        val plan = scheduleState.activeSeasonSchedule ?: return null
        val weekSlots = plan.slotsForWeek(currentWeek)
        if (weekSlots.size < 2) return null

        val scored = weekSlots.map { slot ->
            slot to computeDynamicHypeScore(slot.homeTeamId, slot.awayTeamId, franchises)
        }
        val lowNational = scored
            .filter { (slot, hype) ->
                (slot.broadcastSlot == GameBroadcastSlot.PRIME_TIME ||
                    slot.broadcastSlot == GameBroadcastSlot.STREAMING) &&
                    hype < FLEX_LOW_NATIONAL_HYPE_THRESHOLD
            }
            .minByOrNull { it.second }
            ?: return null

        val highRegional = scored
            .filter { (slot, hype) ->
                slot.broadcastSlot == GameBroadcastSlot.REGIONAL &&
                    hype > FLEX_HIGH_REGIONAL_HYPE_THRESHOLD
            }
            .maxByOrNull { it.second }
            ?: return null

        val natSlot = lowNational.first
        val natHype = lowNational.second
        val regSlot = highRegional.first
        val regHype = highRegional.second

        val natHome = franchises.find { it.id == natSlot.homeTeamId }
        val natAway = franchises.find { it.id == natSlot.awayTeamId }
        val regHome = franchises.find { it.id == regSlot.homeTeamId }
        val regAway = franchises.find { it.id == regSlot.awayTeamId }

        val natTitle = "${natHome?.teamFullName ?: natSlot.homeTeamId} vs ${natAway?.teamFullName ?: natSlot.awayTeamId}"
        val regTitle = "${regHome?.teamFullName ?: regSlot.homeTeamId} vs ${regAway?.teamFullName ?: regSlot.awayTeamId}"
        val natHomeRec = natHome?.let { "${it.wins}-${it.losses}" } ?: "0-0"
        val natAwayRec = natAway?.let { "${it.wins}-${it.losses}" } ?: "0-0"
        val regHomeRec = regHome?.let { "${it.wins}-${it.losses}" } ?: "0-0"
        val regAwayRec = regAway?.let { "${it.wins}-${it.losses}" } ?: "0-0"
        val genStar = listOfNotNull(regHome, regAway)
            .flatMap { it.roster }
            .firstOrNull { it.isGenerational }
        val spotlightReason = if (genStar != null) {
            "features Generational Icon ${genStar.name} (${genStar.archetype}) & must-see TV buzz"
        } else {
            "features a marquee playoff race"
        }

        return NetworkFlexDemand(
            id = "flex_${currentYear}_w${currentWeek}_${natSlot.id}_${regSlot.id}",
            seasonYear = currentYear,
            week = currentWeek,
            regularSeasonWeeks = regularSeasonWeeks.coerceIn(14, 24),
            nationalSlotId = natSlot.id,
            nationalBroadcastSlot = natSlot.broadcastSlot,
            nationalHomeTeamId = natSlot.homeTeamId,
            nationalAwayTeamId = natSlot.awayTeamId,
            nationalMatchupTitle = natTitle,
            nationalHomeRecord = natHomeRec,
            nationalAwayRecord = natAwayRec,
            nationalHypeScore = natHype,
            regionalSlotId = regSlot.id,
            regionalBroadcastSlot = regSlot.broadcastSlot,
            regionalHomeTeamId = regSlot.homeTeamId,
            regionalAwayTeamId = regSlot.awayTeamId,
            regionalMatchupTitle = regTitle,
            regionalHomeRecord = regHomeRec,
            regionalAwayRecord = regAwayRec,
            regionalHypeScore = regHype,
            headline = "Week $currentWeek Network Flex Demand (${natSlot.broadcastSlot.displayName})",
            description = "Broadcast partners are demanding a late-season flex before Week $currentWeek kicks off: $natTitle (${natSlot.broadcastSlot.key}, Hype $natHype) is dragging national ratings below 45 while $regTitle (regional, Hype $regHype) $spotlightReason."
        )
    }

    fun applyNetworkFlexDecision(
        scheduleState: SeasonScheduleState,
        demand: NetworkFlexDemand,
        approve: Boolean
    ): SeasonScheduleState {
        val weekKey = "${demand.seasonYear}_w${demand.week}"
        val plan = scheduleState.activeSeasonSchedule
        val updatedPlan = if (approve && plan != null) {
            val swappedSlots = plan.slots.map { slot ->
                when (slot.id) {
                    demand.nationalSlotId -> slot.copy(broadcastSlot = demand.regionalBroadcastSlot)
                    demand.regionalSlotId -> slot.copy(broadcastSlot = demand.nationalBroadcastSlot)
                    else -> slot
                }
            }
            plan.copy(slots = swappedSlots)
        } else {
            plan
        }
        val summary = if (approve) {
            "APPROVED W${demand.week} FLEX: Swapped ${demand.regionalMatchupTitle} into ${demand.nationalBroadcastSlot.key} (Hype ${demand.regionalHypeScore}); +$FLEX_NETWORK_SATISFACTION_GAIN Network Satisfaction, +$FLEX_INJURY_RISK_BONUS_PCT% injury risk, $FLEX_APPROVE_UNION_DELTA Union, $FLEX_APPROVE_FAN_SENTIMENT_DELTA Fan Sentiment."
        } else {
            "VETOED W${demand.week} FLEX: Kept ${demand.nationalMatchupTitle} in ${demand.nationalBroadcastSlot.key}; +$FLEX_VETO_UNION_DELTA Union Happiness, -\$$FLEX_VETO_TV_PAYOUT_PENALTY_MILLIONS" + "M TV payout penalty."
        }
        val record = NetworkFlexResolutionRecord(
            id = "flex_res_${demand.seasonYear}_w${demand.week}",
            seasonYear = demand.seasonYear,
            week = demand.week,
            approved = approve,
            swappedToSlot = demand.nationalBroadcastSlot,
            promotedMatchupTitle = demand.regionalMatchupTitle,
            demotedMatchupTitle = demand.nationalMatchupTitle,
            summary = summary
        )
        return scheduleState.copy(
            activeSeasonSchedule = updatedPlan,
            activeFlexDemand = null,
            flexEvaluatedWeeks = scheduleState.flexEvaluatedWeeks + weekKey,
            pendingFlexInjuryTeamIds = if (approve) {
                scheduleState.pendingFlexInjuryTeamIds + demand.flexedTeamIds
            } else {
                scheduleState.pendingFlexInjuryTeamIds
            },
            pendingTvPayoutDeductionMillions = if (!approve) {
                scheduleState.pendingTvPayoutDeductionMillions + FLEX_VETO_TV_PAYOUT_PENALTY_MILLIONS
            } else {
                scheduleState.pendingTvPayoutDeductionMillions
            },
            flexHistory = (listOf(record) + scheduleState.flexHistory).take(24)
        )
    }

    fun buildWeekMatchesFromPlan(
        plan: SeasonSchedulePlan?,
        week: Int,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        sportType: SportType,
        flexedTeamIds: Set<String> = emptySet()
    ): List<GameMatch> {
        val weekSlots = plan?.slotsForWeek(week).orEmpty()
        if (weekSlots.isNotEmpty()) {
            val mapped = weekSlots.map { it.toGameMatch(franchises, rivalries, cities, flexedTeamIds) }
            if (mapped.isNotEmpty()) return mapped
        }
        return LeagueSimulationEngine.generateMatchesForWeek(
            week = week,
            teams = franchises,
            sport = sportType,
            rivalries = rivalries,
            cities = cities
        ).map { match ->
            if (match.homeTeamId in flexedTeamIds || match.awayTeamId in flexedTeamIds) {
                match.copy(isFlexedGame = true)
            } else match
        }
    }
}
