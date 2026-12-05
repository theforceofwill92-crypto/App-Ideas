package com.example

import com.example.data.InitialLeagueData
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class PlayoffSystemTest {

    @Test
    fun `committee vote switches between single elimination super bowl and best of 7`() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val initialState = PlayoffSystemState()
        val initialRules = PlayoffRules(fieldSize = 6)

        val toBestOf7 = PlayoffSystemEngine.votePlayoffFormatInCommittee(
            currentState = initialState,
            currentPlayoffRules = initialRules,
            targetFormat = PlayoffSeriesFormat.BEST_OF_7_SERIES,
            seasonYear = 2027,
            franchises = franchises,
            unionSatisfaction = 75
        )
        assertEquals(PlayoffSeriesFormat.BEST_OF_7_SERIES, toBestOf7.updatedState.seriesFormat)
        assertEquals(PlayoffSeriesFormat.BEST_OF_7_SERIES, toBestOf7.updatedPlayoffRules.seriesFormat)
        assertEquals(1, toBestOf7.updatedState.pastVotes.size)

        val backToSingleElim = PlayoffSystemEngine.votePlayoffFormatInCommittee(
            currentState = toBestOf7.updatedState,
            currentPlayoffRules = toBestOf7.updatedPlayoffRules,
            targetFormat = PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL,
            seasonYear = 2028,
            franchises = franchises,
            unionSatisfaction = 75
        )
        assertEquals(PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL, backToSingleElim.updatedState.seriesFormat)
        assertEquals(PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL, backToSingleElim.updatedPlayoffRules.seriesFormat)
    }

    @Test
    fun `generates 6 host city bids spanning dome cold weather and international archetypes`() {
        val cities = InitialLeagueData.getDefaultCities()
        val franchises = InitialLeagueData.getInitialFranchises(SportType.FOOTBALL)
        val bids = PlayoffSystemEngine.generateHostCityBids(
            seasonYear = 2027,
            cities = cities,
            franchises = franchises,
            sportType = SportType.FOOTBALL,
            random = Random(42)
        )
        assertEquals(6, bids.size)
        assertEquals(2, bids.count { it.archetype == SuperBowlHostArchetype.DOME_RESORT })
        assertEquals(2, bids.count { it.archetype == SuperBowlHostArchetype.COLD_WEATHER_LEGACY })
        assertEquals(2, bids.count { it.archetype == SuperBowlHostArchetype.INTERNATIONAL })
        assertTrue(bids.filter { it.archetype == SuperBowlHostArchetype.DOME_RESORT }.all { it.cashBonusMillions == 25L })
        assertTrue(bids.filter { it.archetype == SuperBowlHostArchetype.COLD_WEATHER_LEGACY }.all { it.cashBonusMillions == 10L && it.snowGameChancePct == 25 })
        assertTrue(bids.filter { it.archetype == SuperBowlHostArchetype.INTERNATIONAL }.all { it.cashBonusMillions == 35L && it.travelFatiguePenalty == 15 })
    }

    @Test
    fun `halftime ad auction delivers 15M high stakes with controversy option vs 4M safe`() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.FOOTBALL)
        val home = franchises[0]
        val away = franchises[1]
        val event = PlayoffSystemEngine.buildHalftimeAdAuctionEvent(
            seasonYear = 2027,
            hostBid = null,
            home = home,
            away = away
        )
        val stateWithEvent = PlayoffSystemState(activeHalftimeAdEvent = event)

        val riskyControversy = PlayoffSystemEngine.resolveHalftimeAdAuction(
            currentState = stateWithEvent,
            choice = HalftimeAdAuctionChoice.HIGH_STAKES_AD_AUCTION,
            forceControversyRoll = true
        )
        assertEquals(15L, riskyControversy.tvCashGainedMillions)
        assertTrue(riskyControversy.controversyTriggered)
        assertTrue(riskyControversy.integrityDelta < 0)
        assertNull(riskyControversy.updatedState.activeHalftimeAdEvent)

        val safeOutcome = PlayoffSystemEngine.resolveHalftimeAdAuction(
            currentState = stateWithEvent,
            choice = HalftimeAdAuctionChoice.SAFE_FAMILY_BROADCAST
        )
        assertEquals(4L, safeOutcome.tvCashGainedMillions)
        assertFalse(safeOutcome.controversyTriggered)
        assertTrue(safeOutcome.integrityDelta > 0)
    }

    @Test
    fun `best of 7 pattern 2-2-1-1-1 gate revenue fatigue and game 7 jackpot work accurately`() {
        val homePattern = (1..7).map { PlayoffSystemEngine.isHigherSeedHome(it) }
        assertEquals(listOf(true, true, false, false, true, false, true), homePattern)

        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val high = franchises[0].copy(fatigue = 20)
        val low = franchises[1].copy(fatigue = 20)
        val series = PlayoffSeriesState(
            seriesId = "ser_test",
            roundName = "Championship Finals",
            roundIndex = 2,
            higherSeedId = high.id,
            higherSeedName = high.teamFullName,
            lowerSeedId = low.id,
            lowerSeedName = low.teamFullName,
            higherSeedWins = 3,
            lowerSeedWins = 3,
            nextGameNumber = 7
        )
        val matchG6 = GameMatch(
            id = "g6",
            week = 30,
            homeTeamId = low.id,
            awayTeamId = high.id,
            homeScore = 104,
            awayScore = 99,
            isPlayed = true,
            roundName = "Championship Finals • Game 6",
            seriesId = series.seriesId,
            seriesGameNumber = 6
        )

        val fatigued = PlayoffSystemEngine.applyBestOf7GameFatigue(
            franchises = listOf(high, low),
            playedMatches = listOf(matchG6)
        )
        assertTrue(fatigued.first { it.id == high.id }.fatigue > 20)
        assertTrue(fatigued.first { it.id == low.id }.fatigue > 20)

        val gateOutcome = PlayoffSystemEngine.awardBestOf7HomeGates(
            franchises = fatigued,
            playedMatches = listOf(matchG6),
            seriesList = listOf(series)
        )
        assertEquals(4L, gateOutcome.totalGateRevenueMillions)
        assertEquals(4L, gateOutcome.updatedSeries.first().totalHomeGateMillions)

        val jackpot = PlayoffSystemEngine.checkGame7RatingsJackpots(
            seriesList = gateOutcome.updatedSeries,
            seasonYear = 2027
        )
        assertEquals(8L, jackpot.totalTvBonusMillions)
        assertEquals(8, jackpot.totalFanSentimentBonus)
        assertEquals(1, jackpot.triggeredAlerts.size)
        assertTrue(jackpot.updatedSeries.first().game7JackpotTriggered)
    }
}
