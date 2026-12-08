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
    val hasValidationErrors: Boolean = false
) {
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
        val clamped = regularSeasonWeeks.coerceIn(14, 22)
        return (clamped / 2).coerceIn(4, clamped - 2)
    }

    fun totalWeeksFor(regularSeasonWeeks: Int): Int = regularSeasonWeeks.coerceIn(14, 22) + 2

    fun recommendedWeekForHoliday(tentpole: HolidayTentpole, regularSeasonWeeks: Int): Int {
        val clamped = regularSeasonWeeks.coerceIn(14, 22)
        return when (tentpole) {
            HolidayTentpole.NONE -> 1
            HolidayTentpole.OPENING_NIGHT -> 1
            HolidayTentpole.RIVALRY_FINALE -> clamped
            else -> ((clamped * tentpole.defaultProgressFraction).roundToLong().toInt()).coerceIn(2, clamped - 1)
        }
    }

    fun generateFullSeasonSchedule(
        targetYear: Int,
        regularSeasonWeeks: Int,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>,
        cities: List<MarketCity>,
        sportType: SportType
    ): SeasonSchedulePlan {
        val weeks = regularSeasonWeeks.coerceIn(14, 22)
        if (franchises.size < 2) {
            return SeasonSchedulePlan(
                targetYear = targetYear,
                regularSeasonWeeks = weeks,
                slots = emptyList(),
                approvalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS
            )
        }

        val allSlots = generatePrioritizedSeasonSlots(
            targetYear = targetYear,
            weeks = weeks,
            franchises = franchises
        )

        // Seed 2 automatic Holiday Marquee Rivalry games + 1 International Showcase game
        val seededSlots = seedSignatureMarqueeSlates(
            slots = allSlots,
            regularSeasonWeeks = weeks,
            franchises = franchises,
            rivalries = rivalries,
            sportType = sportType
        )

        return validateAndRecompute(
            plan = SeasonSchedulePlan(
                targetYear = targetYear,
                regularSeasonWeeks = weeks,
                slots = seededSlots,
                approvalStatus = ScheduleApprovalStatus.DRAFT_IN_PROGRESS,
                lastVoteSummary = "Draft generated ($weeks weeks): 2x same-division matchups prioritized, then conference & interleague."
            ),
            franchises = franchises,
            unionAgreement = LaborUnionAgreement()
        )
    }

    private fun generatePrioritizedSeasonSlots(
        targetYear: Int,
        weeks: Int,
        franchises: List<Franchise>,
        startWeek: Int = 1,
        existingSlots: List<ScheduledGameSlot> = emptyList()
    ): List<ScheduledGameSlot> {
        val ids = franchises.map { it.id }.toMutableList()
        if (ids.size < 2) return emptyList()

        val teamById = franchises.associateBy { it.id }
        val hasBye = ids.size % 2 != 0
        if (hasBye) ids.add("BYE")
        val n = ids.size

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
            // Build candidate pairs sorted by priority score
            val candidatePairs = mutableListOf<Triple<String, String, Long>>()
            for (i in 0 until n) {
                for (j in i + 1 until n) {
                    candidatePairs.add(Triple(ids[i], ids[j], scoreEdge(ids[i], ids[j], week)))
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

            val weekPairs = matching.filter { it.first != "BYE" && it.second != "BYE" }
            matching.firstOrNull { it.first == "BYE" || it.second == "BYE" }?.let { byePair ->
                val byeTeam = if (byePair.first == "BYE") byePair.second else byePair.first
                byeCount[byeTeam] = byeCount.getValue(byeTeam) + 1
                lastByeWeek[byeTeam] = week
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
        sportType: SportType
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

        // 3. International Showcase Game
        val intlWeek = (allStarWeekFor(regularSeasonWeeks) - 2).coerceIn(2, regularSeasonWeeks - 1)
        val defaultVenue = when (sportType) {
            SportType.FOOTBALL, SportType.SOCCER -> InternationalVenueCatalog.allVenues[0] // London
            SportType.BASKETBALL -> InternationalVenueCatalog.allVenues[3] // Paris
            SportType.BASEBALL -> InternationalVenueCatalog.allVenues[4] // Tokyo Dome Showcase
            SportType.HOCKEY -> InternationalVenueCatalog.allVenues[7] // Montreal / International
        }
        val intlIdx = mutable.indexOfFirst { it.week == intlWeek && !it.isHolidayGame }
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
        unionAgreement: LaborUnionAgreement
    ): SeasonSchedulePlan {
        val targetWeeks = newRegularSeasonWeeks.coerceIn(14, 22)
        if (targetWeeks == plan.regularSeasonWeeks && plan.slots.isNotEmpty()) {
            return validateAndRecompute(plan, franchises, unionAgreement)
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
        return validateAndRecompute(
            plan = plan.copy(
                slots = updated,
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
        val updated = plan.slots.map { slot ->
            if (slot.id == slotId) {
                slot.copy(
                    internationalVenueId = venue?.id,
                    internationalVenueLabel = venue?.fullVenueLabel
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
        val reg = regularSeasonWeeks.coerceIn(14, 22)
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
            regularSeasonWeeks = regularSeasonWeeks.coerceIn(14, 22),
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
