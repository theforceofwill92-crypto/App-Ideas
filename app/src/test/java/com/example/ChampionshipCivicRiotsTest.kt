package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.ActiveCivicRiotCrisis
import com.example.model.AllStarRedesignState
import com.example.model.BroadcastContract
import com.example.model.ChampionshipCivicRiotsEngine
import com.example.model.CivicRiotCrisisChoiceId
import com.example.model.CivicRiotCrisisState
import com.example.model.CommissionerArchetype
import com.example.model.GameMatch
import com.example.model.LaborUnionAgreement
import com.example.model.LeagueRuleBook
import com.example.model.LeagueSimulationEngine
import com.example.model.NewGameSetupConfig
import com.example.model.OffSeasonSession
import com.example.model.OffSeasonStep
import com.example.model.PlayerMakeup
import com.example.model.PlayoffSeriesFormat
import com.example.model.PlayoffSeriesState
import com.example.model.PlayoffSystemEngine
import com.example.model.PlayoffSystemState
import com.example.model.SeasonPhase
import com.example.model.SportType
import com.example.model.StartingEra
import com.example.ui.components.ChampionshipCivicRiotsModal
import com.example.ui.screens.OffSeasonSummitScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel
import kotlin.math.roundToLong
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChampionshipCivicRiotsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun triggerSelectsNeutralSiteHostOrRunnerUpAndDetectsGame7OrUpset() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.FOOTBALL)
        val champion = franchises[1].copy(wins = 10, losses = 6, rosterRating = 82)
        val runnerUp = franchises[0].copy(wins = 14, losses = 2, rosterRating = 90)
        val cities = InitialLeagueData.getDefaultCities()
        val hostBids = PlayoffSystemEngine.generateHostCityBids(
            cities = cities,
            franchises = franchises,
            seasonYear = 2027,
            sportType = SportType.FOOTBALL
        )
        val selectedBid = hostBids.first()
        val playoffState = PlayoffSystemState(
            seriesFormat = PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL,
            hostCityBids = hostBids,
            selectedHostBidId = selectedBid.id,
            hostCityBidSeasonYear = 2027
        )
        val game7Series = PlayoffSeriesState(
            seriesId = "finals_g7",
            roundName = "Championship Finals",
            roundIndex = 4,
            higherSeedId = runnerUp.id,
            higherSeedName = runnerUp.teamFullName,
            lowerSeedId = champion.id,
            lowerSeedName = champion.teamFullName,
            higherSeedWins = 3,
            lowerSeedWins = 4,
            isComplete = true,
            winnerTeamId = champion.id,
            game7JackpotTriggered = true
        )
        val finalsMatch = GameMatch(
            id = "finals_match_g7",
            week = 22,
            homeTeamId = runnerUp.id,
            awayTeamId = champion.id,
            isPlayed = true,
            homeScore = 98,
            awayScore = 101
        )

        assertTrue(ChampionshipCivicRiotsEngine.isFinalsGame7OrUpset(champion, runnerUp, finalsMatch, game7Series))

        val neutralTrigger = ChampionshipCivicRiotsEngine.evaluatePostChampionshipTrigger(
            state = CivicRiotCrisisState(),
            champion = champion,
            runnerUp = runnerUp,
            finalsMatch = finalsMatch,
            finalsSeries = game7Series,
            playoffSystemState = playoffState,
            cities = cities,
            seasonYear = 2027,
            forceTrigger = true,
            preferNeutralSiteHost = true
        )
        assertTrue(neutralTrigger.triggered)
        val neutralCrisis = neutralTrigger.updatedState.activeCrisis!!
        assertEquals(ChampionshipCivicRiotsEngine.EVENT_ID, neutralCrisis.id)
        assertEquals(1, neutralCrisis.stage)
        assertTrue(neutralCrisis.isNeutralSiteHostCity)
        assertTrue(neutralCrisis.isGame7OrUpset)
        assertEquals(selectedBid.cityName, neutralCrisis.riotCity)
        assertEquals(3, neutralCrisis.threatenedHostCities.size)

        val homeCityTrigger = ChampionshipCivicRiotsEngine.evaluatePostChampionshipTrigger(
            state = CivicRiotCrisisState(),
            champion = champion,
            runnerUp = runnerUp,
            finalsMatch = finalsMatch,
            finalsSeries = game7Series,
            playoffSystemState = playoffState,
            cities = cities,
            seasonYear = 2027,
            forceTrigger = true,
            preferNeutralSiteHost = false
        )
        assertTrue(homeCityTrigger.triggered)
        assertFalse(homeCityTrigger.updatedState.activeCrisis!!.isNeutralSiteHostCity)
        assertEquals(runnerUp.cityName, homeCityTrigger.updatedState.activeCrisis!!.riotCity)
    }

    @Test
    fun act1PledgeAndDenyApplyExpectedCashTrustAndSentimentDeltas() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Commish Riot Test",
                leagueName = "Apex Finals League",
                sportType = SportType.BASKETBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
            )
        )

        val trig = vm.triggerChampionshipCivicRiotsNow(forceTrigger = true, preferNeutralSiteHost = false)
        assertTrue(trig.triggered)
        assertEquals(ChampionshipCivicRiotsEngine.EVENT_ID, vm.uiState.value.activeCrisis?.id)
        assertEquals(1, vm.uiState.value.activeCrisis?.stage)

        val cashBefore = vm.uiState.value.cashReservesMillions
        val trustBefore = vm.uiState.value.sponsorTrustScore
        val outcomePledge = vm.resolveCivicRiotCrisisChoice(CivicRiotCrisisChoiceId.ACT1_PLEDGE_10M_RELIEF)
        assertTrue(outcomePledge.success)
        assertEquals(-10L, outcomePledge.cashDeltaMillions)
        assertEquals(10, outcomePledge.sponsorTrustDelta)
        assertEquals(6, outcomePledge.fanSentimentDelta)
        assertEquals(cashBefore - 10L, vm.uiState.value.cashReservesMillions)
        assertEquals((trustBefore + 10).coerceIn(0, 100), vm.uiState.value.sponsorTrustScore)
        assertEquals(2, vm.uiState.value.activeCrisis?.stage)
        assertTrue(vm.uiState.value.civicRiotCrisisState.isHostBiddingBoycottActive)

        // Verify Act 1 Deny Liability preserves cash and penalizes sponsor trust & fan sentiment
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val denyInputState = ChampionshipCivicRiotsEngine.evaluatePostChampionshipTrigger(
            state = CivicRiotCrisisState(),
            champion = franchises[0],
            runnerUp = franchises[1],
            finalsMatch = null,
            finalsSeries = null,
            playoffSystemState = PlayoffSystemState(),
            cities = InitialLeagueData.getDefaultCities(),
            seasonYear = 2026,
            forceTrigger = true
        ).updatedState
        val denyOutcome = ChampionshipCivicRiotsEngine.resolveChoice(
            state = denyInputState,
            choice = CivicRiotCrisisChoiceId.ACT1_DENY_LIABILITY,
            franchises = franchises,
            ruleBook = LeagueRuleBook(),
            allStarState = AllStarRedesignState(),
            playoffSystemState = PlayoffSystemState(),
            cities = InitialLeagueData.getDefaultCities(),
            sportType = SportType.BASKETBALL,
            seasonYear = 2026
        )
        assertTrue(denyOutcome.success)
        assertEquals(0L, denyOutcome.cashDeltaMillions)
        assertEquals(-12, denyOutcome.sponsorTrustDelta)
        assertEquals(-10, denyOutcome.fanSentimentDelta)
        assertEquals(2, denyOutcome.updatedState.activeCrisis?.stage)
    }

    @Test
    fun act2CoverCostsRestoresHostBiddingAndBoostsBigMarketApproval() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Host Safeguard",
                leagueName = "Premier Showcase League",
                sportType = SportType.FOOTBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
            )
        )

        vm.triggerChampionshipCivicRiotsNow(forceTrigger = true, preferNeutralSiteHost = true)
        vm.resolveCivicRiotCrisisChoice(CivicRiotCrisisChoiceId.ACT1_PLEDGE_10M_RELIEF)

        val cashBeforeAct2 = vm.uiState.value.cashReservesMillions
        val bigMarketBefore = vm.uiState.value.bigMarketApproval
        val act2Outcome = vm.resolveCivicRiotCrisisChoice(CivicRiotCrisisChoiceId.ACT2_COVER_SECURITY_COSTS)

        assertTrue(act2Outcome.success)
        assertEquals(-12L, act2Outcome.cashDeltaMillions)
        assertEquals(8, act2Outcome.bigMarketApprovalDelta)
        assertEquals(cashBeforeAct2 - 12L, vm.uiState.value.cashReservesMillions)
        assertFalse(vm.uiState.value.civicRiotCrisisState.isHostBiddingBoycottActive)
        assertEquals(3, vm.uiState.value.activeCrisis?.stage)
        assertTrue(vm.uiState.value.bigMarketApproval >= bigMarketBefore)
    }

    @Test
    fun act2RefuseAndBlacklistLocksOutHostCityForTenYearsFromPlayoffsAndAllStar() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Blacklist Enforcer",
                leagueName = "Hardline Sports League",
                sportType = SportType.FOOTBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.INTEGRITY_TRADITIONALIST
            )
        )

        vm.triggerChampionshipCivicRiotsNow(forceTrigger = true, preferNeutralSiteHost = true)
        val riotCity = vm.uiState.value.activeCrisis!!.riotCity
        val riotCityId = vm.uiState.value.activeCrisis!!.riotCityId
        val triggerYear = vm.uiState.value.currentYear
        vm.resolveCivicRiotCrisisChoice(CivicRiotCrisisChoiceId.ACT1_DENY_LIABILITY)

        val cashBeforeBlacklist = vm.uiState.value.cashReservesMillions
        val act2Blacklist = vm.resolveCivicRiotCrisisChoice(CivicRiotCrisisChoiceId.ACT2_REFUSE_AND_BLACKLIST)

        assertTrue(act2Blacklist.success)
        assertEquals(0L, act2Blacklist.cashDeltaMillions)
        assertEquals(-15, act2Blacklist.fanSentimentDelta)
        assertEquals(cashBeforeBlacklist, vm.uiState.value.cashReservesMillions)
        assertEquals(3, vm.uiState.value.activeCrisis?.stage)

        val crisisState = vm.uiState.value.civicRiotCrisisState
        assertTrue(crisisState.isCityBlacklisted(riotCity, riotCityId, triggerYear))
        assertTrue(crisisState.isCityBlacklisted(riotCity, riotCityId, triggerYear + 9))
        assertFalse(crisisState.isCityBlacklisted(riotCity, riotCityId, triggerYear + 10))

        // Blacklisted city is excluded from generated Super Bowl / Neutral-Site host bids
        val futureBids = PlayoffSystemEngine.generateHostCityBids(
            cities = vm.uiState.value.cities,
            franchises = vm.uiState.value.franchises,
            seasonYear = triggerYear + 1,
            sportType = SportType.FOOTBALL,
            blacklistedCities = crisisState.activeBlacklistedKeysForYear(triggerYear + 1)
        )
        assertTrue(futureBids.none { it.cityName.equals(riotCity, ignoreCase = true) })

        // Attempting to pick the blacklisted city for All-Star Weekend must be rejected
        val allStarBefore = vm.uiState.value.allStarRedesignState.hostCityId
        val cityEntity = vm.uiState.value.cities.firstOrNull {
            it.id == riotCityId || it.name.equals(riotCity, ignoreCase = true)
        }
        if (cityEntity != null && allStarBefore != cityEntity.id) {
            vm.selectAllStarHostCity(cityEntity.id)
            assertEquals(allStarBefore, vm.uiState.value.allStarRedesignState.hostCityId)
        }
    }

    @Test
    fun act3StrictSecurityMandateReducesPlayoffConcessionRevenueByEightPercentAndCutsRiotOdds() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Security Mandate",
                leagueName = "Protected Finals League",
                sportType = SportType.BASKETBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.INTEGRITY_TRADITIONALIST
            )
        )

        vm.triggerChampionshipCivicRiotsNow(forceTrigger = true, preferNeutralSiteHost = false)
        vm.resolveCivicRiotCrisisChoice(CivicRiotCrisisChoiceId.ACT1_PLEDGE_10M_RELIEF)
        vm.resolveCivicRiotCrisisChoice(CivicRiotCrisisChoiceId.ACT2_COVER_SECURITY_COSTS)
        assertEquals(3, vm.uiState.value.activeCrisis?.stage)

        val trustBeforeAct3 = vm.uiState.value.sponsorTrustScore
        val act3Outcome = vm.resolveCivicRiotCrisisChoice(CivicRiotCrisisChoiceId.ACT3_STRICT_SECURITY_MANDATE)

        assertTrue(act3Outcome.success)
        assertEquals(12, act3Outcome.sponsorTrustDelta)
        assertEquals(ChampionshipCivicRiotsEngine.STRICT_CROWD_PLAYOFF_GATE_MULTIPLIER, act3Outcome.playoffConcessionMultiplier, 0.0001)
        assertEquals((trustBeforeAct3 + 12).coerceIn(0, 100), vm.uiState.value.sponsorTrustScore)
        assertEquals(0.15, vm.uiState.value.civicRiotCrisisState.futureRiotOddsMultiplier, 0.0001)
        assertTrue(vm.uiState.value.civicRiotCrisisState.strictCrowdMandateEnacted)
        assertNull(vm.uiState.value.activeCrisis)
        assertEquals(1, vm.uiState.value.civicRiotCrisisState.resolvedArcCount)
        assertTrue(
            vm.uiState.value.ruleBook.rules.any {
                it.id == ChampionshipCivicRiotsEngine.STRICT_FINALS_CROWD_RULE_ID &&
                    it.name == ChampionshipCivicRiotsEngine.STRICT_FINALS_CROWD_RULE_TITLE &&
                    it.isEnacted
            }
        )

        // Verify -8% playoff gate/concession reduction in both PlayoffSystemEngine and LeagueSimulationEngine
        val franchises = vm.uiState.value.franchises
        val samplePlayed = (1..25).map { idx ->
            GameMatch(
                id = "po_gate_$idx",
                week = 19 + (idx % 3),
                homeTeamId = franchises[idx % 4].id,
                awayTeamId = franchises[(idx + 1) % 4].id,
                isPlayed = true,
                homeScore = 104,
                awayScore = 98,
                seriesId = "ser_1"
            )
        }
        val gateBaseline = PlayoffSystemEngine.awardBestOf7HomeGates(
            franchises = franchises,
            playedMatches = samplePlayed,
            seriesList = emptyList(),
            finalsSecurityMandateActive = false
        )
        val gateMandated = PlayoffSystemEngine.awardBestOf7HomeGates(
            franchises = franchises,
            playedMatches = samplePlayed,
            seriesList = emptyList(),
            finalsSecurityMandateActive = true
        )
        assertEquals(100L, gateBaseline.totalGateRevenueMillions)
        assertEquals(92L, gateMandated.totalGateRevenueMillions)
        assertEquals(0.92, gateMandated.playoffConcessionMultiplier, 0.0001)

        val defaultBroadcast = InitialLeagueData.getInitialBroadcastDeals().first()
        val revBaseline = LeagueSimulationEngine.calculatePlayoffRoundRevenue(
            seasonYear = 2026,
            week = 20,
            roundLabel = "Finals",
            franchises = franchises,
            activeBroadcast = defaultBroadcast,
            unionAgreement = LaborUnionAgreement(),
            rivalryTicketBonusMillions = 100.0,
            facilityValuationGainMillions = 0L,
            finalsSecurityMandateActive = false
        )
        val revMandated = LeagueSimulationEngine.calculatePlayoffRoundRevenue(
            seasonYear = 2026,
            week = 20,
            roundLabel = "Finals",
            franchises = franchises,
            activeBroadcast = defaultBroadcast,
            unionAgreement = LaborUnionAgreement(),
            rivalryTicketBonusMillions = 100.0,
            facilityValuationGainMillions = 0L,
            finalsSecurityMandateActive = true
        )
        assertEquals(25.0, revBaseline.rivalryGateShareMillions, 0.001)
        assertEquals((25.0 * 0.92), revMandated.rivalryGateShareMillions, 0.001)

        // Verify Act 3 Local Municipalities alternative retains 100% revenue, applies -6 sponsorTrust, keeps odds at 1.0x
        val localInputState = CivicRiotCrisisState(
            activeCrisis = ActiveCivicRiotCrisis(
                stage = 3,
                riotCity = "Chicago",
                riotCityId = "city_chi"
            )
        )
        val localOutcome = ChampionshipCivicRiotsEngine.resolveChoice(
            state = localInputState,
            choice = CivicRiotCrisisChoiceId.ACT3_LOCAL_MUNICIPALITIES,
            franchises = franchises,
            ruleBook = LeagueRuleBook(),
            allStarState = AllStarRedesignState(),
            playoffSystemState = PlayoffSystemState(),
            cities = InitialLeagueData.getDefaultCities(),
            sportType = SportType.BASKETBALL,
            seasonYear = 2026
        )
        assertTrue(localOutcome.success)
        assertEquals(-6, localOutcome.sponsorTrustDelta)
        assertEquals(1.0, localOutcome.playoffConcessionMultiplier, 0.0001)
        assertEquals(1.0, localOutcome.updatedState.futureRiotOddsMultiplier, 0.0001)
        assertNull(localOutcome.updatedState.activeCrisis)
    }

    @Test
    fun civicRiotCrisisStatePersistsThroughRepositoryAndRendersModalAndOffseasonPanel() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val repo = LeagueRepository(context)
        runBlocking { repo.resetLeague() }

        val persisted = CivicRiotCrisisState(
            activeCrisis = ActiveCivicRiotCrisis(
                stage = 3,
                riotCity = "Miami",
                riotCityId = "city_mia",
                isNeutralSiteHostCity = true,
                isGame7OrUpset = true,
                finalsSummaryLabel = "Game 7 Finals (Apex Sharks vs Miami Heatwave)",
                threatenedHostCities = listOf("Las Vegas", "Dallas", "Phoenix"),
                triggerYear = 2028
            ),
            futureRiotOddsMultiplier = 0.15,
            blacklistedHostCitiesUntilYear = mapOf("miami" to 2038),
            isHostBiddingBoycottActive = false,
            strictCrowdMandateEnacted = true,
            triggeredSeasonYears = setOf(2028),
            resolvedArcCount = 1,
            lastSummary = "Test summary"
        )
        repo.saveCivicRiotCrisisState(persisted)
        val loaded = repo.loadCivicRiotCrisisState()
        assertNotNull(loaded)
        assertEquals("Miami", loaded!!.activeCrisis?.riotCity)
        assertEquals(3, loaded.activeCrisis?.stage)
        assertEquals(2038, loaded.blacklistedHostCitiesUntilYear["miami"])
        assertEquals(0.15, loaded.futureRiotOddsMultiplier, 0.0001)

        // Render bottom-sheet ChampionshipCivicRiotsModal directly
        composeTestRule.setContent {
            MyApplicationTheme {
                ChampionshipCivicRiotsModal(
                    crisis = persisted.activeCrisis!!.copy(stage = 2),
                    cashReservesMillions = 90L,
                    onSelectChoice = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("civic_riot_crisis_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_civic_riot_act2_cover").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_civic_riot_act2_blacklist").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun offseasonRulesCommitteeRendersStage3CivicRiotMandatePanel() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        val stage3Crisis = ActiveCivicRiotCrisis(
            stage = 3,
            riotCity = "Boston",
            riotCityId = "city_bos",
            isNeutralSiteHostCity = false,
            isGame7OrUpset = true,
            triggerYear = 2027
        )
        val uiState = LeagueUiState(
            seasonPhase = SeasonPhase.OFF_SEASON,
            currentYear = 2027,
            franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL),
            cities = InitialLeagueData.getDefaultCities(),
            activeOffSeasonSession = OffSeasonSession(
                year = 2027,
                currentStep = OffSeasonStep.RULES_COMMITTEE,
                isCompleted = false
            ),
            civicRiotCrisisState = CivicRiotCrisisState(activeCrisis = stage3Crisis)
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                OffSeasonSummitScreen(
                    uiState = uiState,
                    viewModel = vm
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("panel_offseason_civic_riot_mandate").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_offseason_civic_riot_mandate").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_offseason_civic_riot_local").performScrollTo().assertIsDisplayed()
    }
}
