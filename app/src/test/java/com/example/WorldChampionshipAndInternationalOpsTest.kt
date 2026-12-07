package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.data.InitialLeagueData
import com.example.model.BorderDelayChoice
import com.example.model.Conference
import com.example.model.CurrencySqueezeChoice
import com.example.model.Franchise
import com.example.model.GameMatch
import com.example.model.GlobalBroadcastTimeZone
import com.example.model.InternationalOperationsEngine
import com.example.model.InternationalOperationsState
import com.example.model.LeagueRuleBook
import com.example.model.MarketCity
import com.example.model.PlayoffSeriesFormat
import com.example.model.PlayoffSystemState
import com.example.model.SeriesHomePattern
import com.example.model.SportType
import com.example.model.SuperBowlHostArchetype
import com.example.model.SuperBowlHostBid
import com.example.model.TravelFatigueMarketEngine
import com.example.model.WorldChampionshipEngine
import com.example.model.WorldChampionshipFormat
import com.example.model.WorldChampionshipStage
import com.example.model.WorldChampionshipState
import com.example.ui.components.BorderVisaCustomsDelayAlertCard
import com.example.ui.components.CurrencyExchangeSqueezeAlertCard
import com.example.ui.components.WorldChampionshipConfigCard
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorldChampionshipAndInternationalOpsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext<Context>() as Application
        app.getSharedPreferences("apex_league_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val repo = DatabaseModule.provideLeagueRepository(app)
        kotlinx.coroutines.runBlocking { repo.resetLeague() }
    }

    private fun buildDualHemisphereLeague(): Triple<List<Franchise>, List<MarketCity>, PlayoffSystemState> {
        val cities = InitialLeagueData.getDefaultCities() + InitialLeagueData.getProspectiveMarketPool()
        val baseNa = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).take(4).mapIndexed { idx, team ->
            team.copy(
                conference = if (idx % 2 == 0) Conference.EASTERN else Conference.WESTERN,
                wins = 55 - idx * 3,
                losses = 27 + idx * 3
            )
        }
        val londonCity = cities.first { it.name.equals("London", ignoreCase = true) }
        val madridCity = cities.firstOrNull { it.name.equals("Madrid", ignoreCase = true) } ?: londonCity
        val tokyoCity = cities.firstOrNull { it.name.equals("Tokyo", ignoreCase = true) } ?: londonCity
        val rioCity = cities.firstOrNull { it.name.contains("Sao Paulo", ignoreCase = true) || it.name.contains("Buenos", ignoreCase = true) } ?: londonCity

        val eu1 = baseNa[0].copy(
            id = "team_london",
            cityId = londonCity.id,
            cityName = londonCity.name,
            nickname = "Monarchs",
            conference = Conference.EUROPEAN,
            continentBloc = TravelFatigueMarketEngine.CONTINENT_EUROPE,
            wins = 54,
            losses = 28
        )
        val eu2 = baseNa[1].copy(
            id = "team_madrid",
            cityId = madridCity.id,
            cityName = madridCity.name,
            nickname = "Matadors",
            conference = Conference.EUROPEAN,
            continentBloc = TravelFatigueMarketEngine.CONTINENT_EUROPE,
            wins = 49,
            losses = 33
        )
        val ap1 = baseNa[2].copy(
            id = "team_tokyo",
            cityId = tokyoCity.id,
            cityName = tokyoCity.name,
            nickname = "Shoguns",
            conference = Conference.ASIA_OCEANIA,
            continentBloc = TravelFatigueMarketEngine.CONTINENT_ASIA_OCEANIA,
            wins = 51,
            losses = 31
        )
        val sa1 = baseNa[3].copy(
            id = "team_saopaulo",
            cityId = rioCity.id,
            cityName = rioCity.name,
            nickname = "Condors",
            conference = Conference.SOUTH_AMERICAN,
            continentBloc = TravelFatigueMarketEngine.CONTINENT_SOUTH_AMERICA,
            wins = 50,
            losses = 32
        )

        val hostBid = SuperBowlHostBid(
            id = "bid_wembley",
            seasonYear = 2027,
            cityId = londonCity.id,
            cityName = "London",
            country = "United Kingdom",
            stadiumName = "Wembley Global Bowl",
            capacity = 90000,
            archetype = SuperBowlHostArchetype.INTERNATIONAL,
            cashBonusMillions = 35L,
            hospitalityScore = 92,
            snowGameChancePct = 10,
            travelFatiguePenalty = 15,
            turfAndClimateFactor = "International Dome-Grade Pitch"
        )
        val playoffSys = PlayoffSystemState(
            seriesFormat = PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL,
            hostCityBids = listOf(hostBid),
            selectedHostBidId = hostBid.id
        )
        return Triple(baseNa + listOf(eu1, eu2, ap1, sa1), cities, playoffSys)
    }

    @Test
    fun worldChampionshipRunsRegionalPlayoffsFirstThenUnitesIn232AndFinalFourAndSuperBowl() {
        val naOnly = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).take(4)
        assertFalse(WorldChampionshipEngine.isDualHemisphereActive(naOnly, setOf(Conference.EASTERN, Conference.WESTERN)))

        val (franchises, cities, playoffSys) = buildDualHemisphereLeague()
        assertTrue(
            WorldChampionshipEngine.isDualHemisphereActive(
                franchises,
                setOf(Conference.EASTERN, Conference.WESTERN, Conference.EUROPEAN, Conference.ASIA_OCEANIA, Conference.SOUTH_AMERICAN)
            )
        )

        // Check 2-3-2 pattern: G1,G2,G6,G7 higher seed home; G3,G4,G5 lower seed home
        val pattern232 = (1..7).map { WorldChampionshipEngine.isHigherSeedHome232(it) }
        assertEquals(listOf(true, true, false, false, false, true, true), pattern232)

        // 1. Test 2-3-2 Best-of-7 World Finals after Regional Playoffs
        val kickoff232 = WorldChampionshipEngine.kickoffRegionalPlayoffs(
            week = 25,
            franchises = franchises,
            rivalries = emptyList(),
            cities = cities,
            ruleBook = LeagueRuleBook(),
            playoffSystemState = playoffSys,
            worldState = WorldChampionshipState(
                selectedFormat = WorldChampionshipFormat.BEST_OF_7_2_3_2,
                selectedBroadcastTimeZone = GlobalBroadcastTimeZone.ASIA_PACIFIC_JST
            )
        )
        assertEquals(WorldChampionshipStage.REGIONAL_PLAYOFFS, kickoff232.updatedWorldState.stage)
        assertTrue(kickoff232.initialMatches.all { WorldChampionshipEngine.isRegionalRoundName(it.roundName) })
        // Tokyo & Sao Paulo have 1 team each in this fixture -> auto regional champions while NA & Europe play regional rounds
        assertEquals(2, kickoff232.updatedWorldState.regionalChampions.size)

        // Play NA Semifinals + Europe Regional Finals
        val playedRegRound1 = kickoff232.initialMatches.map { m ->
            m.copy(isPlayed = true, homeScore = 112, awayScore = 98)
        }
        val advToNaFinal = WorldChampionshipEngine.advanceIntercontinentalPlayoffs(
            worldState = kickoff232.updatedWorldState,
            allMatchesSoFar = playedRegRound1,
            justPlayedMatches = playedRegRound1,
            activeSeries = emptyList(),
            franchises = franchises,
            rivalries = emptyList(),
            cities = cities,
            ruleBook = LeagueRuleBook(),
            playoffSystemState = playoffSys,
            nextWeek = 26
        )
        assertEquals(WorldChampionshipStage.REGIONAL_PLAYOFFS, advToNaFinal.updatedWorldState.stage)
        assertTrue(advToNaFinal.nextMatches.any { it.roundName.contains("NA Regional Finals") })
        assertEquals(3, advToNaFinal.updatedWorldState.regionalChampions.size)

        // Complete NA Regional Finals -> enters WORLD_SEMIFINALS (4 regional champions)
        val playedNaFinal = advToNaFinal.nextMatches.map { it.copy(isPlayed = true, homeScore = 109, awayScore = 101) }
        val advToWorldSemis = WorldChampionshipEngine.advanceIntercontinentalPlayoffs(
            worldState = advToNaFinal.updatedWorldState,
            allMatchesSoFar = playedRegRound1 + playedNaFinal,
            justPlayedMatches = playedNaFinal,
            activeSeries = emptyList(),
            franchises = franchises,
            rivalries = emptyList(),
            cities = cities,
            ruleBook = LeagueRuleBook(),
            playoffSystemState = playoffSys,
            nextWeek = 27
        )
        assertEquals(4, advToWorldSemis.updatedWorldState.regionalChampions.size)
        assertEquals(WorldChampionshipStage.WORLD_SEMIFINALS, advToWorldSemis.updatedWorldState.stage)
        assertEquals(2, advToWorldSemis.nextMatches.size)

        // Complete World Semis -> enters 2-3-2 Best-of-7 World Finals
        val playedWorldSemis = advToWorldSemis.nextMatches.map { it.copy(isPlayed = true, homeScore = 105, awayScore = 99) }
        val advTo232Finals = WorldChampionshipEngine.advanceIntercontinentalPlayoffs(
            worldState = advToWorldSemis.updatedWorldState,
            allMatchesSoFar = playedRegRound1 + playedNaFinal + playedWorldSemis,
            justPlayedMatches = playedWorldSemis,
            activeSeries = emptyList(),
            franchises = franchises,
            rivalries = emptyList(),
            cities = cities,
            ruleBook = LeagueRuleBook(),
            playoffSystemState = playoffSys,
            nextWeek = 28
        )
        assertEquals(WorldChampionshipStage.WORLD_FINALS, advTo232Finals.updatedWorldState.stage)
        assertEquals(1, advTo232Finals.nextSeries.size)
        val finalsSeries = advTo232Finals.nextSeries.first()
        assertEquals(SeriesHomePattern.PATTERN_2_3_2, finalsSeries.homePattern)
        // Simulate 4-win sweep directly in series state to verify crowning
        val finishedSeries = finalsSeries.copy(
            higherSeedWins = 4,
            lowerSeedWins = 1,
            nextGameNumber = 6,
            isComplete = true,
            winnerTeamId = finalsSeries.higherSeedId,
            loserTeamId = finalsSeries.lowerSeedId
        )
        val crowned232 = WorldChampionshipEngine.advanceIntercontinentalPlayoffs(
            worldState = advTo232Finals.updatedWorldState,
            allMatchesSoFar = emptyList(),
            justPlayedMatches = advTo232Finals.nextMatches.map { it.copy(isPlayed = true, homeScore = 110, awayScore = 95) },
            activeSeries = listOf(finishedSeries),
            franchises = franchises,
            rivalries = emptyList(),
            cities = cities,
            ruleBook = LeagueRuleBook(),
            playoffSystemState = playoffSys,
            nextWeek = 32
        )
        assertTrue(crowned232.worldBracketCompleted)
        assertEquals(WorldChampionshipStage.COMPLETED, crowned232.updatedWorldState.stage)
        assertEquals(finalsSeries.higherSeedName, crowned232.worldChampion?.teamFullName)

        // 2. Test Host-City Final Four + Neutral-Site World Super Bowl transitions from regional champions
        val advFinalFour = WorldChampionshipEngine.advanceIntercontinentalPlayoffs(
            worldState = advToNaFinal.updatedWorldState.copy(selectedFormat = WorldChampionshipFormat.HOST_CITY_FINAL_FOUR),
            allMatchesSoFar = playedRegRound1 + playedNaFinal,
            justPlayedMatches = playedNaFinal,
            activeSeries = emptyList(),
            franchises = franchises,
            rivalries = emptyList(),
            cities = cities,
            ruleBook = LeagueRuleBook(),
            playoffSystemState = playoffSys,
            nextWeek = 27
        )
        assertEquals(WorldChampionshipStage.WORLD_SEMIFINALS, advFinalFour.updatedWorldState.stage)
        assertTrue(advFinalFour.nextMatches.all { it.roundName == "World Final Four Semifinals" })
        assertTrue(advFinalFour.nextMatches.all { it.internationalVenueLabel?.contains("Wembley") == true })

        val advSuperBowl = WorldChampionshipEngine.advanceIntercontinentalPlayoffs(
            worldState = advToWorldSemis.updatedWorldState.copy(selectedFormat = WorldChampionshipFormat.NEUTRAL_SITE_WORLD_SUPER_BOWL),
            allMatchesSoFar = playedRegRound1 + playedNaFinal + playedWorldSemis,
            justPlayedMatches = playedWorldSemis,
            activeSeries = emptyList(),
            franchises = franchises,
            rivalries = emptyList(),
            cities = cities,
            ruleBook = LeagueRuleBook(),
            playoffSystemState = playoffSys,
            nextWeek = 28
        )
        assertEquals(WorldChampionshipStage.WORLD_FINALS, advSuperBowl.updatedWorldState.stage)
        assertTrue(advSuperBowl.enterWorldSuperBowlBye)
        assertEquals("World Super Bowl Finals", advSuperBowl.nextMatches.first().roundName)

        // 3. Test Global Broadcast Time-Zone bonus application
        val broadcastOutcome = WorldChampionshipEngine.applyGlobalBroadcastWindow(
            timeZone = GlobalBroadcastTimeZone.ASIA_PACIFIC_JST,
            franchises = franchises,
            participatingTeamIds = setOf(franchises.first().id, franchises.last().id)
        )
        assertEquals(18L, broadcastOutcome.tvCashMillions)
        assertEquals(0.70, broadcastOutcome.fanbaseGainMillions, 0.001)
    }

    @Test
    fun internationalOperationsTriggersFxSqueezeAndBorderDelaysForNonUsClubsOnly() {
        val cities = InitialLeagueData.getDefaultCities() + InitialLeagueData.getProspectiveMarketPool()
        val usOnlyTeams = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).take(4).mapIndexed { idx, team ->
            val usCity = cities.first { it.country == "USA" }
            team.copy(id = "us_$idx", cityId = usCity.id, cityName = usCity.name)
        }
        // US-only league never triggers FX squeeze or border delay
        val usFx = InternationalOperationsEngine.evaluateSeasonalCurrencyExchangeSqueeze(
            opsState = InternationalOperationsState(),
            franchises = usOnlyTeams,
            cities = cities,
            seasonYear = 2027,
            weekNumber = 4,
            forceTrigger = true
        )
        assertNull(usFx.activeCurrencySqueeze)

        val usOnlyMatch = GameMatch(
            id = "us_match",
            week = 4,
            homeTeamId = usOnlyTeams[0].id,
            awayTeamId = usOnlyTeams[1].id
        )
        val usBorder = InternationalOperationsEngine.evaluateWeeklyBorderVisaCustomsDelay(
            opsState = InternationalOperationsState(),
            weekMatches = listOf(usOnlyMatch),
            franchises = usOnlyTeams,
            cities = cities,
            seasonYear = 2027,
            weekNumber = 4,
            forceTrigger = true
        )
        assertNull(usBorder.activeBorderDelayEvent)

        // Add Toronto (Canada) and London (UK) non-US clubs
        val toronto = cities.first { it.name.equals("Toronto", ignoreCase = true) }
        val london = cities.first { it.name.equals("London", ignoreCase = true) }
        val torontoClub = usOnlyTeams[2].copy(
            id = "team_tor",
            cityId = toronto.id,
            cityName = toronto.name,
            nickname = "Northmen",
            annualPayrollMillions = 120L
        )
        val londonClub = usOnlyTeams[3].copy(
            id = "team_ldn",
            cityId = london.id,
            cityName = london.name,
            nickname = "Royals",
            annualPayrollMillions = 110L
        )
        val mixedLeague = listOf(usOnlyTeams[0], usOnlyTeams[1], torontoClub, londonClub)

        val fxState = InternationalOperationsEngine.evaluateSeasonalCurrencyExchangeSqueeze(
            opsState = InternationalOperationsState(),
            franchises = mixedLeague,
            cities = cities,
            seasonYear = 2027,
            weekNumber = 4,
            forceTrigger = true,
            random = Random(9)
        )
        val fxEvent = fxState.activeCurrencySqueeze
        assertNotNull(fxEvent)
        assertEquals(listOf("team_tor", "team_ldn"), fxEvent!!.affectedFranchiseIds)
        assertTrue(fxEvent.currencySummary.contains("CAD") && fxEvent.currencySummary.contains("GBP"))
        assertTrue(fxEvent.payrollGapMillions >= 4L)

        // Resolve FX Squeeze via Reserve Cover
        val fxResolved = InternationalOperationsEngine.resolveCurrencyExchangeSqueeze(
            opsState = fxState,
            franchises = mixedLeague,
            choice = CurrencySqueezeChoice.COVER_FROM_FX_RESERVE
        )
        assertNull(fxResolved.updatedState.activeCurrencySqueeze)
        assertEquals(-fxEvent.payrollGapMillions, fxResolved.cashDeltaMillions)
        assertTrue(fxResolved.ownerApprovalDelta > 0)

        // Trigger Cross-Border Visa/Customs Delay on Toronto @ US team
        val crossBorderMatch = GameMatch(
            id = "cb_match_1",
            week = 5,
            homeTeamId = usOnlyTeams[0].id,
            awayTeamId = torontoClub.id
        )
        val borderState = InternationalOperationsEngine.evaluateWeeklyBorderVisaCustomsDelay(
            opsState = fxResolved.updatedState,
            weekMatches = listOf(crossBorderMatch),
            franchises = mixedLeague,
            cities = cities,
            seasonYear = 2027,
            weekNumber = 5,
            forceTrigger = true
        )
        val borderEvent = borderState.activeBorderDelayEvent
        assertNotNull(borderEvent)
        assertTrue(borderEvent!!.checkpointLabel.contains("Canada", ignoreCase = true))
        assertEquals(torontoClub.id, borderEvent.travelingFranchiseId)

        // Resolve via Shorthanded broadcast slot -> checks fatigue + morale penalty
        val borderResolved = InternationalOperationsEngine.resolveBorderVisaCustomsDelay(
            opsState = borderState,
            franchises = mixedLeague,
            choice = BorderDelayChoice.PLAY_SHORTHANDED_SLOT
        )
        assertNull(borderResolved.updatedState.activeBorderDelayEvent)
        val delayedClubAfter = borderResolved.updatedFranchises.first { it.id == torontoClub.id }
        assertTrue(delayedClubAfter.fatigue >= torontoClub.fatigue + 12)
        assertTrue(delayedClubAfter.teamMorale < torontoClub.teamMorale)
    }

    @Test
    fun worldChampionshipAndCrossBorderComponentsRenderAndPersistSelections() {
        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val initialFx = InternationalOperationsEngine.evaluateSeasonalCurrencyExchangeSqueeze(
            opsState = InternationalOperationsState(),
            franchises = vm.uiState.value.franchises.mapIndexed { idx, f ->
                if (idx == 0) f.copy(cityId = "city_toronto", cityName = "Toronto") else f
            },
            cities = vm.uiState.value.cities,
            seasonYear = 2027,
            weekNumber = 3,
            forceTrigger = true
        ).activeCurrencySqueeze!!

        var selectedFmt: WorldChampionshipFormat? = null
        var selectedTz: GlobalBroadcastTimeZone? = null
        var resolvedFxChoice: CurrencySqueezeChoice? = null
        var resolvedBorderChoice: BorderDelayChoice? = null

        val sampleBorder = InternationalOperationsEngine.evaluateWeeklyBorderVisaCustomsDelay(
            opsState = InternationalOperationsState(),
            weekMatches = listOf(
                GameMatch(
                    id = "m_cb",
                    week = 4,
                    homeTeamId = vm.uiState.value.franchises[1].id,
                    awayTeamId = vm.uiState.value.franchises[0].id
                )
            ),
            franchises = vm.uiState.value.franchises.mapIndexed { idx, f ->
                if (idx == 0) f.copy(cityId = "city_toronto", cityName = "Toronto") else f
            },
            cities = vm.uiState.value.cities,
            seasonYear = 2027,
            weekNumber = 4,
            forceTrigger = true
        ).activeBorderDelayEvent!!

        composeTestRule.setContent {
            MyApplicationTheme {
                val state by vm.uiState.collectAsState()
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    WorldChampionshipConfigCard(
                        worldState = state.worldChampionshipState,
                        onSelectFormat = {
                            selectedFmt = it
                            vm.selectWorldChampionshipFormat(it)
                        },
                        onSelectBroadcastTimeZone = {
                            selectedTz = it
                            vm.selectGlobalBroadcastTimeZone(it)
                        }
                    )
                    CurrencyExchangeSqueezeAlertCard(
                        event = initialFx,
                        onSelectChoice = { resolvedFxChoice = it }
                    )
                    BorderVisaCustomsDelayAlertCard(
                        event = sampleBorder,
                        onSelectChoice = { resolvedBorderChoice = it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("card_world_championship_config").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_world_format_best_of_7_2_3_2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_global_tz_asia_pacific_jst").performScrollTo().performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(WorldChampionshipFormat.BEST_OF_7_2_3_2, selectedFmt)
        assertEquals(GlobalBroadcastTimeZone.ASIA_PACIFIC_JST, selectedTz)
        assertEquals(WorldChampionshipFormat.BEST_OF_7_2_3_2, vm.uiState.value.worldChampionshipState.selectedFormat)
        assertEquals(GlobalBroadcastTimeZone.ASIA_PACIFIC_JST, vm.uiState.value.worldChampionshipState.selectedBroadcastTimeZone)

        // Verify persisted via repository
        val repo = DatabaseModule.provideLeagueRepository(app)
        val reloadedWorld = repo.loadWorldChampionshipState()
        assertNotNull(reloadedWorld)
        assertEquals(WorldChampionshipFormat.BEST_OF_7_2_3_2, reloadedWorld!!.selectedFormat)
        assertEquals(GlobalBroadcastTimeZone.ASIA_PACIFIC_JST, reloadedWorld.selectedBroadcastTimeZone)

        composeTestRule.onNodeWithTag("card_currency_exchange_squeeze").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_fx_choice_cover_from_fx_reserve").performScrollTo().performClick()
        assertEquals(CurrencySqueezeChoice.COVER_FROM_FX_RESERVE, resolvedFxChoice)

        composeTestRule.onNodeWithTag("card_border_visa_delay").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_border_choice_expedite_diplomatic_charter").performScrollTo().performClick()
        assertEquals(BorderDelayChoice.EXPEDITE_DIPLOMATIC_CHARTER, resolvedBorderChoice)
    }
}
