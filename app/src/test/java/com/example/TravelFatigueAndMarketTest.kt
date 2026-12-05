package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.screens.FranchiseRevenueCard
import com.example.ui.screens.FranchisesScreen
import com.example.ui.screens.LeagueRulesScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TravelFatigueAndMarketTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>() as Application
        context.getSharedPreferences("apex_league_settings", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun initialFranchisesHaveMarketTierRegionAndZeroFatigue() {
        val teams = InitialLeagueData.getInitialFranchises()
        val ny = teams.first { it.id == "team_nyc" }
        val la = teams.first { it.id == "team_la" }
        val chi = teams.first { it.id == "team_chicago" }
        val atx = teams.first { it.id == "team_austin" }
        val vegas = teams.first { it.id == "team_vegas" }
        val sea = teams.first { it.id == "team_seattle" }

        assertEquals(3, ny.marketTier)
        assertEquals("East", ny.region)
        assertEquals(3, la.marketTier)
        assertEquals("West", la.region)
        assertEquals(2, chi.marketTier)
        assertEquals("Central", chi.region)
        assertEquals(1, atx.marketTier)
        assertEquals("Central", atx.region)
        assertEquals(1, vegas.marketTier)
        assertEquals("West", vegas.region)
        assertEquals(2, sea.marketTier)
        assertEquals("West", sea.region)
        assertTrue(teams.all { it.fatigue == 0 })

        val (londonTier, londonRegion) = TravelFatigueMarketEngine.inferMarketTierAndRegion(
            cityName = "London",
            conference = Conference.EUROPEAN,
            division = Division.WEST_EUROPE,
            isInternational = true
        )
        assertEquals(3, londonTier)
        assertEquals("International", londonRegion)
    }

    @Test
    fun weeklyFatigueMathAppliesShortRestCrossRegionInternationalNormalRestAndBye() {
        val neutralCoach = HeadCoach(
            id = "test_neutral_coach",
            name = "Test Coach",
            scheme = CoachingScheme.PACE_AND_SPACE
        )
        val homeEast = InitialLeagueData.getInitialFranchises().first { it.id == "team_nyc" }
            .copy(region = "East", fatigue = 30, headCoach = neutralCoach)
        val awayWest = InitialLeagueData.getInitialFranchises().first { it.id == "team_la" }
            .copy(region = "West", fatigue = 30, headCoach = neutralCoach)
        val sameRegionAway = InitialLeagueData.getInitialFranchises().first { it.id == "team_chicago" }
            .copy(region = "East", fatigue = 30, headCoach = neutralCoach)
        val byeTeam = InitialLeagueData.getInitialFranchises().first { it.id == "team_austin" }
            .copy(region = "Central", fatigue = 50, headCoach = neutralCoach)
        val intlTeam = InitialLeagueData.getInitialFranchises().first { it.id == "team_vegas" }
            .copy(region = "International", fatigue = 20, headCoach = neutralCoach)

        // Short rest (<5d) + Cross-region away: home gets +15 (45), away gets +15 + 10 = +25 (55)
        val shortCrossMatch = GameMatch(
            id = "m_short_cross",
            week = 3,
            homeTeamId = homeEast.id,
            awayTeamId = awayWest.id,
            restDays = 4
        )
        // Normal rest (>=5d) + Same region away: sameRegionAway gets -10 (20)
        // Wait: test international showcase on a separate match for intlTeam vs sameRegionAway
        val intlMatch = GameMatch(
            id = "m_intl",
            week = 3,
            homeTeamId = sameRegionAway.id,
            awayTeamId = intlTeam.id,
            restDays = 7,
            isInternationalShowcase = true
        )

        val result = TravelFatigueMarketEngine.applyWeeklyFatigueUpdates(
            franchises = listOf(homeEast, awayWest, sameRegionAway, byeTeam, intlTeam),
            playedMatches = listOf(shortCrossMatch, intlMatch)
        )
        val byId = result.updatedFranchises.associateBy { it.id }

        // homeEast: 30 + 15 (short rest) = 45
        assertEquals(45, byId[homeEast.id]!!.fatigue)
        // awayWest: 30 + 15 (short rest) + 10 (cross-region away West->East) = 55
        assertEquals(55, byId[awayWest.id]!!.fatigue)
        // sameRegionAway: 30 - 10 (normal rest) + 25 (international showcase) = 45
        assertEquals(45, byId[sameRegionAway.id]!!.fatigue)
        // intlTeam: 20 - 10 (normal rest) + 10 (cross-region away International->East) + 25 (international) = 45
        assertEquals(45, byId[intlTeam.id]!!.fatigue)
        // byeTeam: 50 - 35 (bye week) = 15
        assertEquals(15, byId[byeTeam.id]!!.fatigue)

        // Normal rest same-region solo check: -10
        val normalHome = homeEast.copy(fatigue = 40)
        val normalAway = sameRegionAway.copy(fatigue = 40)
        val normalRes = TravelFatigueMarketEngine.applyWeeklyFatigueUpdates(
            franchises = listOf(normalHome, normalAway),
            playedMatches = listOf(GameMatch("m_norm", 4, normalHome.id, normalAway.id, restDays = 7))
        )
        assertEquals(30, normalRes.updatedFranchises[0].fatigue)
        assertEquals(30, normalRes.updatedFranchises[1].fatigue)
    }

    @Test
    fun highFatigueOver65AppliesFourPercentMatchPenaltyAndDoublesInjuryOdds() {
        val baseTeam = InitialLeagueData.getInitialFranchises().first { it.id == "team_nyc" }
        val boundary65 = baseTeam.copy(fatigue = 65)
        val fatigued66 = baseTeam.copy(fatigue = 66)

        val (base65, hobbled65) = InjuryEngine.computeMatchInjuryChances(
            team = boundary65,
            ruleMultiplier = 1.0,
            isFlexedTeam = false
        )
        val (base66, hobbled66) = InjuryEngine.computeMatchInjuryChances(
            team = fatigued66,
            ruleMultiplier = 1.0,
            isFlexedTeam = false
        )

        assertEquals(base65 * 2, base66)
        assertEquals(hobbled65 * 2, hobbled66)

        // Verify -4% match performance penalty across controlled simulations when home fatigue > 65
        val freshHome = baseTeam.copy(id = "h", rosterRating = 85, fatigue = 10, fanMorale = 80)
        val freshAway = InitialLeagueData.getInitialFranchises().first { it.id == "team_la" }
            .copy(id = "a", rosterRating = 85, fatigue = 10, fanMorale = 80)
        val tiredHome = freshHome.copy(fatigue = 80)

        var freshHomeMarginTotal = 0
        var tiredHomeMarginTotal = 0
        val sampleMatch = GameMatch("m_perf", 1, "h", "a", restDays = 7)
        val ruleBook = LeagueRuleBook()
        val cities = InitialLeagueData.getDefaultCities()
        repeat(120) {
            val freshOut = LeagueSimulationEngine.simulateRegularSeasonMatches(
                week = 1,
                sport = SportType.BASKETBALL,
                ruleBook = ruleBook,
                matchesToPlay = listOf(sampleMatch),
                updatedFranchises = mutableListOf(freshHome.copy(), freshAway.copy()),
                rivalries = emptyList(),
                cities = cities
            ).first()
            freshHomeMarginTotal += (freshOut.homeScore - freshOut.awayScore)

            val tiredOut = LeagueSimulationEngine.simulateRegularSeasonMatches(
                week = 1,
                sport = SportType.BASKETBALL,
                ruleBook = ruleBook,
                matchesToPlay = listOf(sampleMatch),
                updatedFranchises = mutableListOf(tiredHome.copy(), freshAway.copy()),
                rivalries = emptyList(),
                cities = cities
            ).first()
            tiredHomeMarginTotal += (tiredOut.homeScore - tiredOut.awayScore)
        }
        assertTrue(
            "Fatigued (>65) home scoring margin ($tiredHomeMarginTotal) should be noticeably lower than fresh ($freshHomeMarginTotal)",
            tiredHomeMarginTotal < freshHomeMarginTotal
        )
    }

    @Test
    fun marketTierScalesLocalStadiumAndRsnRevenueAndFreeAgentAttractiveness() {
        val baseTeam = InitialLeagueData.getInitialFranchises().first { it.id == "team_chicago" }
            .copy(
                wins = 8,
                losses = 4,
                fanLoyalty = 75,
                fanMorale = 75,
                stadiumCondition = 80,
                ticketPrice = 80,
                stadiumCapacity = 20000,
                localSponsorRevenueMillions = 30L
            )
        val broadcast = InitialLeagueData.getInitialBroadcastDeals()[0]
        val smallStmt = baseTeam.copy(marketTier = 1).calculateFinancialStatement(activeBroadcast = broadcast, totalTeams = 6)
        val midStmt = baseTeam.copy(marketTier = 2).calculateFinancialStatement(activeBroadcast = broadcast, totalTeams = 6)
        val bigStmt = baseTeam.copy(marketTier = 3).calculateFinancialStatement(activeBroadcast = broadcast, totalTeams = 6)

        assertEquals(0.65, smallStmt.marketRevenueMultiplier, 0.001)
        assertEquals(1.0, midStmt.marketRevenueMultiplier, 0.001)
        assertEquals(1.5, bigStmt.marketRevenueMultiplier, 0.001)

        assertTrue(smallStmt.ticketRevenueMillions < midStmt.ticketRevenueMillions)
        assertTrue(midStmt.ticketRevenueMillions < bigStmt.ticketRevenueMillions)
        assertTrue(smallStmt.broadcastRevenueMillions < midStmt.broadcastRevenueMillions)
        assertTrue(midStmt.broadcastRevenueMillions < bigStmt.broadcastRevenueMillions)
        assertTrue(smallStmt.localSponsorRevenueMillions < midStmt.localSponsorRevenueMillions)
        assertTrue(midStmt.localSponsorRevenueMillions < bigStmt.localSponsorRevenueMillions)

        val starFa = FreeAgencyEngine.generateInitialFreeAgentPool(SportType.BASKETBALL, 2026)
            .first()
            .copy(overallRating = 88, askingSalaryMillions = 20L)
        val smallOdds = TeamReputationEngine.evaluateFreeAgentSigningOdds(
            franchise = baseTeam.copy(marketTier = 1),
            freeAgent = starFa,
            salaryCapMillions = 110L
        )
        val midOdds = TeamReputationEngine.evaluateFreeAgentSigningOdds(
            franchise = baseTeam.copy(marketTier = 2),
            freeAgent = starFa,
            salaryCapMillions = 110L
        )
        val bigOdds = TeamReputationEngine.evaluateFreeAgentSigningOdds(
            franchise = baseTeam.copy(marketTier = 3),
            freeAgent = starFa,
            salaryCapMillions = 110L
        )

        assertTrue("Big-market FA odds (${bigOdds.likelihoodPct}%) should beat mid (${midOdds.likelihoodPct}%)", bigOdds.likelihoodPct > midOdds.likelihoodPct)
        assertTrue("Mid-market FA odds (${midOdds.likelihoodPct}%) should beat small (${smallOdds.likelihoodPct}%)", midOdds.likelihoodPct > smallOdds.likelihoodPct)
    }

    @Test
    fun revenueSharingAndSalaryCapVotesCreateRivalSmallAndBigMarketOwnerFactions() {
        val teams = InitialLeagueData.getInitialFranchises()
        val revShareRule = InitialLeagueData.getDefaultLeagueRules().first { it.id == "rule_revenue_sharing" }

        // Enacting Revenue Sharing: Small-market owners support (+), Big-market owners oppose (-)
        val revVote = OwnerGovernanceEngine.evaluateRuleToggleVote(
            franchises = teams,
            rule = revShareRule,
            targetEnacted = true,
            year = 2026,
            week = 4
        )
        val ballotsById = revVote.ballots.associateBy { it.franchiseId }
        assertEquals(VoteChoice.APPROVE, ballotsById["team_austin"]!!.choice)
        assertEquals(VoteChoice.APPROVE, ballotsById["team_vegas"]!!.choice)
        assertEquals(VoteChoice.OPPOSE, ballotsById["team_nyc"]!!.choice)
        assertEquals(VoteChoice.OPPOSE, ballotsById["team_la"]!!.choice)

        val reacted = OwnerGovernanceEngine.applyApprovalReactions(teams, revVote)
        val factions = OwnerGovernanceEngine.computeFactionApprovals(reacted)
        assertTrue(
            "Small market approval (${factions.smallMarketApproval}) vs big market (${factions.bigMarketApproval}) should diverge when small approves and big opposes",
            factions.smallMarketApproval != factions.bigMarketApproval
        )

        // Repealing Salary Cap & switching to Unrestricted Market: Big markets approve, Small markets oppose
        val salaryCapRule = InitialLeagueData.getDefaultLeagueRules().first { it.id == "rule_salary_cap" }
        val capRepealVote = OwnerGovernanceEngine.evaluateRuleToggleVote(
            franchises = teams,
            rule = salaryCapRule,
            targetEnacted = false,
            year = 2026,
            week = 5
        )
        val capById = capRepealVote.ballots.associateBy { it.franchiseId }
        assertEquals(VoteChoice.APPROVE, capById["team_nyc"]!!.choice)
        assertEquals(VoteChoice.OPPOSE, capById["team_austin"]!!.choice)
        assertEquals(VoteChoice.OPPOSE, capById["team_vegas"]!!.choice)

        val freeMarketCba = LaborUnionAgreement(
            playerRevenueSharePct = 50,
            salaryCapType = SalaryCapType.FREE_MARKET,
            salaryCapMillions = 140L
        )
        val cbaVote = OwnerGovernanceEngine.evaluateCbaVote(
            franchises = teams,
            proposedAgreement = freeMarketCba,
            year = 2026,
            week = 5
        )
        val cbaById = cbaVote.ballots.associateBy { it.franchiseId }
        assertEquals(VoteChoice.APPROVE, cbaById["team_nyc"]!!.choice)
        assertEquals(VoteChoice.OPPOSE, cbaById["team_austin"]!!.choice)
        assertTrue(
            "Big-market owner alignment (${cbaById["team_nyc"]!!.alignmentScore}) should exceed small-market (${cbaById["team_vegas"]!!.alignmentScore}) on Free Market CBA",
            cbaById["team_nyc"]!!.alignmentScore > cbaById["team_vegas"]!!.alignmentScore
        )
    }

    @Test
    fun repositoryPersistsMarketTierRegionFatigueRestDaysAndFactionApprovals() {
        val repo = LeagueRepository(context)
        val teams = InitialLeagueData.getInitialFranchises().map {
            when (it.id) {
                "team_nyc" -> it.copy(fatigue = 72)
                "team_austin" -> it.copy(fatigue = 18)
                else -> it
            }
        }
        val json = repo.serializeFranchises(teams)
        val restored = repo.deserializeFranchises(json, 2026).associateBy { it.id }

        assertEquals(3, restored["team_nyc"]!!.marketTier)
        assertEquals("East", restored["team_nyc"]!!.region)
        assertEquals(72, restored["team_nyc"]!!.fatigue)
        assertEquals(1, restored["team_austin"]!!.marketTier)
        assertEquals("Central", restored["team_austin"]!!.region)
        assertEquals(18, restored["team_austin"]!!.fatigue)

        val plan = SeasonSchedulePlan(
            targetYear = 2026,
            regularSeasonWeeks = 14,
            slots = listOf(
                ScheduledGameSlot("s_short", 2, "team_nyc", "team_la", restDays = 4)
            )
        )
        repo.saveSeasonScheduleState(SeasonScheduleState(activeSeasonSchedule = plan))
        val loadedSchedule = repo.loadSeasonScheduleState()
        assertEquals(4, loadedSchedule?.activeSeasonSchedule?.slots?.first()?.restDays)

        repo.saveMarketOwnerApprovals(smallMarketApproval = 89, bigMarketApproval = 63)
        assertEquals(89 to 63, repo.loadMarketOwnerApprovals())
    }

    @Test
    fun franchisesScreenDisplaysMarketTierRegionAndHighFatigue() {
        val viewModel = LeagueViewModel(context)
        val nyTired = InitialLeagueData.getInitialFranchises().first { it.id == "team_nyc" }.copy(fatigue = 74)
        val atxSmall = InitialLeagueData.getInitialFranchises().first { it.id == "team_austin" }.copy(fatigue = 15)
        val uiState = LeagueUiState(
            franchises = listOf(nyTired, atxSmall),
            smallMarketApproval = 88,
            bigMarketApproval = 62
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                FranchisesScreen(uiState = uiState, viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("franchises_screen_content")
            .performScrollToNode(hasTestTag("badge_market_tier_team_nyc"))
        composeTestRule.onNodeWithTag("badge_market_tier_team_nyc").assertExists()
        composeTestRule.onNodeWithTag("badge_region_team_nyc").assertExists()
        composeTestRule.onNodeWithTag("badge_high_fatigue_team_nyc").assertExists()
        composeTestRule.onNodeWithTag("franchises_screen_content")
            .performScrollToNode(hasTestTag("fatigue_meter_team_nyc"))
        composeTestRule.onNodeWithTag("fatigue_meter_team_nyc").assertExists()
    }

    @Test
    fun leagueRulesScreenDisplaysSmallAndBigMarketOwnerApprovals() {
        val viewModel = LeagueViewModel(context)
        val uiState = LeagueUiState(
            franchises = InitialLeagueData.getInitialFranchises(),
            smallMarketApproval = 88,
            bigMarketApproval = 62
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                LeagueRulesScreen(uiState = uiState, viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("league_rules_screen_content")
            .performScrollToNode(hasTestTag("metric_small_market_approval"))
        composeTestRule.onNodeWithTag("metric_small_market_approval").assertExists()
        composeTestRule.onNodeWithTag("metric_big_market_approval").assertExists()
    }

    @Test
    fun financesScreenDisplaysMarketTierRevenueMultiplier() {
        val atxSmall = InitialLeagueData.getInitialFranchises().first { it.id == "team_austin" }.copy(fatigue = 15)
        val stmt = atxSmall.calculateFinancialStatement(
            activeBroadcast = InitialLeagueData.getInitialBroadcastDeals()[0],
            totalTeams = 6
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                LazyColumn {
                    item {
                        FranchiseRevenueCard(
                            franchise = atxSmall,
                            statement = stmt,
                            onAdjustTicketPrice = {},
                            onViewStatement = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("badge_finance_market_tier_team_austin").assertExists()
    }
}
