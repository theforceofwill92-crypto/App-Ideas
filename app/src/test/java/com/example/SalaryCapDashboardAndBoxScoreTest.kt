package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.components.BoxScoreModal
import com.example.ui.screens.FinancesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.StandingsScheduleScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.*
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
class SalaryCapDashboardAndBoxScoreTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application
    private lateinit var repository: LeagueRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>() as Application
        context.getSharedPreferences("apex_league_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        repository = DatabaseModule.provideLeagueRepository(context)
        kotlinx.coroutines.runBlocking { repository.resetLeague() }
    }

    @Test
    fun salaryCapDashboardSnapshotIdentifiesCompliantApproachingAndExceedingFranchises() {
        val base = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).take(4)
        val franchises = listOf(
            base[0].copy(annualPayrollMillions = 112L), // Over luxury tax (102M)
            base[1].copy(annualPayrollMillions = 88L),  // Over cap (80M), under tax (102M)
            base[2].copy(annualPayrollMillions = 74L),  // Approaching (>= 88% of 80M = 70.4M)
            base[3].copy(annualPayrollMillions = 60L)   // Under cap compliant
        )
        val union = LaborUnionAgreement(
            salaryCapMillions = 80L,
            luxuryTaxThresholdMillions = 102L
        )
        val ruleBook = LeagueRuleBook(salaryCapStrictness = SalaryCapStrictness.MODERATE_SOFT_CAP)

        val snapshot = SalaryCapDashboardEngine.buildSnapshot(
            franchises = franchises,
            unionAgreement = union,
            ruleBook = ruleBook
        )

        assertEquals(2, snapshot.exceedingCount)
        assertEquals(1, snapshot.approachingCount)
        assertEquals(1, snapshot.underCapCount)
        assertEquals(334L, snapshot.totalPayrollMillions)
        assertEquals(26L, snapshot.totalCapSpaceMillions)

        val statusesById = snapshot.teams.associate { it.franchise.id to it.status }
        assertEquals(CapComplianceStatus.OVER_LUXURY_TAX, statusesById[base[0].id])
        assertEquals(CapComplianceStatus.OVER_CAP, statusesById[base[1].id])
        assertEquals(CapComplianceStatus.APPROACHING_LIMIT, statusesById[base[2].id])
        assertEquals(CapComplianceStatus.UNDER_CAP, statusesById[base[3].id])
        assertTrue(snapshot.totalEstimatedTaxPoolMillions > 0L)
    }

    @Test
    fun visualSalaryCapDashboardRendersAndFiltersTeamsInFinancesCapsTab() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val initial = vm.uiState.value.franchises
        val updated = initial.mapIndexed { idx, team ->
            when (idx) {
                0 -> team.copy(annualPayrollMillions = 115L) // Exceeding Tax
                1 -> team.copy(annualPayrollMillions = 74L)  // Approaching (>=88% of 80M)
                else -> team.copy(annualPayrollMillions = 62L) // Compliant
            }
        }
        updated.forEach { team ->
            val delta = team.annualPayrollMillions - initial.first { it.id == team.id }.annualPayrollMillions
            if (delta != 0L) vm.adjustFranchisePayrollDirective(team.id, delta)
        }
        vm.openSalaryCapDashboard()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val capSnap = SalaryCapDashboardEngine.buildSnapshot(
            franchises = vm.uiState.value.franchises,
            unionAgreement = vm.uiState.value.unionAgreement,
            ruleBook = vm.uiState.value.ruleBook
        )
        assertEquals(1, capSnap.exceedingCount)
        assertEquals(1, capSnap.approachingCount)

        composeTestRule.setContent {
            val uiState by vm.uiState.collectAsState()
            MyApplicationTheme {
                FinancesScreen(
                    uiState = uiState,
                    viewModel = vm
                )
            }
        }

        composeTestRule.onNodeWithTag("finances_screen_content").performScrollToNode(hasTestTag("card_visual_salary_cap_dashboard"))
        composeTestRule.onNodeWithTag("card_visual_salary_cap_dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("salary_cap_visual_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("badge_cap_exceeding_alert").assertIsDisplayed()

        // Filter to Exceeding only -> team 0 shown, team 1 & team 2 hidden from ledger
        composeTestRule.onNodeWithTag("chip_cap_filter_EXCEEDING").performScrollTo()
        composeTestRule.onNodeWithTag("chip_cap_filter_EXCEEDING").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("finances_screen_content").performScrollToNode(hasTestTag("team_salary_cap_card_${updated[0].id}"))
        composeTestRule.onNodeWithTag("team_salary_cap_card_${updated[0].id}").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("team_salary_cap_card_${updated[1].id}").assertCountEquals(0)

        // Filter to Approaching -> scroll back up to dashboard controls, click Approaching chip, verify team 1 shown
        composeTestRule.onNodeWithTag("finances_screen_content").performScrollToNode(hasTestTag("card_salary_cap_controls"))
        composeTestRule.onNodeWithTag("finances_screen_content").performScrollToNode(hasTestTag("card_visual_salary_cap_dashboard"))
        composeTestRule.onNodeWithTag("chip_cap_filter_APPROACHING").performScrollTo()
        composeTestRule.onNodeWithTag("chip_cap_filter_APPROACHING").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("finances_screen_content").performScrollToNode(hasTestTag("team_salary_cap_card_${updated[1].id}"))
        composeTestRule.onNodeWithTag("team_salary_cap_card_${updated[1].id}").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("team_salary_cap_card_${updated[0].id}").assertCountEquals(0)
    }

    @Test
    fun boxScoreEngineProducesExactPeriodAndPlayerScoreSumsAcrossAllFourSports() {
        val sports = listOf(SportType.BASKETBALL, SportType.FOOTBALL, SportType.SOCCER, SportType.BASEBALL, SportType.HOCKEY)
        sports.forEach { sport ->
            val franchises = InitialLeagueData.getInitialFranchises(sport).toMutableList()
            franchises[0] = franchises[0].copy(fatigue = 80) // High fatigue penalty applied
            val cities = InitialLeagueData.getDefaultCities()
            val ruleBook = LeagueRuleBook(rules = InitialLeagueData.getDefaultLeagueRules())
            val committee = RuleCommitteeEngine.createDefaultState(sport)
            val commMods = RuleCommitteeEngine.computeSimulationModifiers(committee, sport)

            val weekMatches = LeagueSimulationEngine.generateMatchesForWeek(
                week = 1,
                teams = franchises,
                sport = sport,
                rivalries = emptyList(),
                cities = cities
            )
            val simulated = LeagueSimulationEngine.simulateRegularSeasonMatches(
                week = 1,
                sport = sport,
                ruleBook = ruleBook,
                matchesToPlay = weekMatches,
                updatedFranchises = franchises,
                rivalries = emptyList(),
                cities = cities,
                committeeModifiers = commMods,
                seasonYear = 2026
            )

            assertTrue("Sport $sport should simulate matches", simulated.isNotEmpty())
            simulated.forEach { match ->
                val box = match.boxScore
                assertNotNull("Match ${match.id} for $sport must have boxScore", box)
                box!!

                // 1. Period-by-period line scores must sum strictly to final team scores
                assertEquals(
                    "$sport away period sum must equal awayScore",
                    match.awayScore,
                    box.periods.sumOf { it.awayScore }
                )
                assertEquals(
                    "$sport home period sum must equal homeScore",
                    match.homeScore,
                    box.periods.sumOf { it.homeScore }
                )

                // 2. Top 8-10 players per team
                assertTrue(
                    "$sport awayPlayers (${box.awayPlayers.size}) must be 8..10",
                    box.awayPlayers.size in 8..10
                )
                assertTrue(
                    "$sport homePlayers (${box.homePlayers.size}) must be 8..10",
                    box.homePlayers.size in 8..10
                )

                // 3. Individual player primary scoring contributions must sum strictly to team final score
                val awayPlayerTotal = box.awayPlayers.sumOf { it.primaryTeamScoreContribution(sport) }
                val homePlayerTotal = box.homePlayers.sumOf { it.primaryTeamScoreContribution(sport) }
                assertEquals("$sport away player points/goals must sum strictly to awayScore", match.awayScore, awayPlayerTotal)
                assertEquals("$sport home player points/goals must sum strictly to homeScore", match.homeScore, homePlayerTotal)

                if (sport == SportType.BASKETBALL) {
                    box.homePlayers.forEach { p ->
                        val twoMade = p.fgMade - p.threeMade
                        assertEquals("Basketball shot math 3*3PT + 2*2PT + FT == PTS", p.points, p.threeMade * 3 + twoMade * 2 + p.ftMade)
                    }
                }

                // 4. Attendance & Game MVP
                assertTrue("Attendance should be realistic > 5000", box.attendance >= 5_000)
                assertTrue("MVP name should be populated", box.gameMvpPlayerName.isNotBlank())
                assertTrue("MVP stat summary should be populated", box.gameMvpStatSummary.isNotBlank())
            }
        }
    }

    @Test
    fun simulationSavesBoxScoresForEntireCurrentSeasonAndPersistsThroughRepository() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        if (vm.uiState.value.seasonPhase == SeasonPhase.PRE_SEASON) {
            vm.advanceWeek()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        // Simulate 2 regular season weeks cleanly (resolving any dilemma/flex modal if triggered)
        repeat(2) {
            val st = vm.uiState.value
            if (st.activeDilemma != null) vm.resolveDilemma(0)
            if (st.seasonScheduleState.activeFlexDemand != null) vm.resolveNetworkFlexDemand(approve = true)
            vm.advanceWeek()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        val state = vm.uiState.value
        assertTrue("Current week matches should carry boxScores", state.currentWeekMatches.all { !it.isPlayed || it.boxScore != null })
        assertTrue(
            "Current season archive should retain played games across multiple weeks",
            state.currentSeasonPlayedMatches.size >= state.currentWeekMatches.count { it.isPlayed }
        )
        state.currentSeasonPlayedMatches.forEach { m ->
            val box = m.boxScore
            assertNotNull("Archived match ${m.id} must retain boxScore", box)
            assertEquals(m.homeScore, box!!.homePlayers.sumOf { it.primaryTeamScoreContribution(state.sportType) })
            assertEquals(m.awayScore, box.awayPlayers.sumOf { it.primaryTeamScoreContribution(state.sportType) })
        }

        val loaded = repository.loadSeasonBoxScoreMatches(state.currentYear)
        assertNotNull("Repository should persist season box score matches", loaded)
        assertEquals(state.currentSeasonPlayedMatches.size, loaded!!.third.size)
        assertNotNull(loaded.third.first().boxScore)
    }

    @Test
    fun clickingCompletedScoreOpensBoxScoreModalWithLineScoreAttendanceMvpToggleAndStickyColumn() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        if (vm.uiState.value.seasonPhase == SeasonPhase.PRE_SEASON) {
            vm.advanceWeek()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        vm.advanceWeek()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val playedMatch = vm.uiState.value.currentWeekMatches.first { it.isPlayed && it.boxScore != null }
        val box = playedMatch.boxScore!!

        composeTestRule.setContent {
            val uiState by vm.uiState.collectAsState()
            MyApplicationTheme {
                HomeScreen(
                    uiState = uiState,
                    viewModel = vm
                )
                uiState.selectedBoxScoreMatch?.let { selected ->
                    selected.boxScore?.let { b ->
                        BoxScoreModal(
                            match = selected,
                            boxScore = b,
                            onDismiss = { vm.openBoxScoreModal(null) }
                        )
                    }
                }
            }
        }

        // Scroll to completed game score on HomeScreen and click it
        composeTestRule.onNodeWithTag("home_screen_content").performScrollToNode(hasTestTag("btn_match_box_score_${playedMatch.id}"))
        composeTestRule.onNodeWithTag("btn_match_box_score_${playedMatch.id}").performClick()
        composeTestRule.waitForIdle()

        // Verify BoxScoreModal contents
        composeTestRule.onNodeWithTag("box_score_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("text_box_score_attendance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("badge_game_mvp").assertIsDisplayed()
        composeTestRule.onNodeWithTag("box_score_line_score").assertIsDisplayed()
        composeTestRule.onNodeWithTag("box_score_sticky_player_col").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("box_score_stats_scroll").performScrollTo().assertIsDisplayed()

        // Verify Home players displayed initially, then toggle to Away players
        composeTestRule.onNodeWithText(box.homePlayers.first().playerName).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_box_score_away").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(box.awayPlayers.first().playerName).performScrollTo().assertIsDisplayed()

        // Dismiss cleanly
        composeTestRule.onNodeWithTag("btn_close_box_score").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithTag("box_score_modal").assertCountEquals(0)
    }

    @Test
    fun standingsScreenDisplaysSeasonArchiveScoresClickableToOpenBoxScore() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        if (vm.uiState.value.seasonPhase == SeasonPhase.PRE_SEASON) {
            vm.advanceWeek()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        vm.advanceWeek()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val archivedMatch = vm.uiState.value.currentSeasonPlayedMatches.first { it.isPlayed }

        composeTestRule.setContent {
            val uiState by vm.uiState.collectAsState()
            MyApplicationTheme {
                StandingsScheduleScreen(
                    uiState = uiState,
                    viewModel = vm
                )
            }
        }

        composeTestRule.onNodeWithTag("standings_screen_content").performScrollToNode(hasTestTag("btn_archive_box_score_${archivedMatch.id}"))
        composeTestRule.onNodeWithTag("btn_archive_box_score_${archivedMatch.id}").performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(archivedMatch.id, vm.uiState.value.selectedBoxScoreMatch?.id)
        assertNotNull(vm.uiState.value.selectedBoxScoreMatch?.boxScore)
    }

    @Test
    fun regularSeasonAppliesAsymmetricHomeConferenceRulesAndUsageDrivenBoxScores() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).toMutableList()
        val cities = InitialLeagueData.getDefaultCities()
        val ruleBook = LeagueRuleBook(rules = InitialLeagueData.getDefaultLeagueRules())
        val playoffSystemState = PlayoffSystemState(asymmetricConferenceRulesEnabled = true)

        val eastHome = franchises.first { it.conference == Conference.EASTERN }
        val westAway = franchises.first { it.conference == Conference.WESTERN }
        val match = GameMatch(
            id = "match_asym_reg_1",
            week = 1,
            homeTeamId = eastHome.id,
            awayTeamId = westAway.id
        )

        val simulated = LeagueSimulationEngine.simulateRegularSeasonMatches(
            week = 1,
            sport = SportType.BASKETBALL,
            ruleBook = ruleBook,
            matchesToPlay = listOf(match),
            updatedFranchises = franchises,
            rivalries = emptyList(),
            cities = cities,
            seasonYear = 2026,
            playoffSystemState = playoffSystemState
        ).first()

        assertTrue(simulated.isPlayed)
        assertTrue(simulated.conferenceRuleNote.orEmpty().contains("EAST Home Rules"))
        val box = simulated.boxScore!!
        assertEquals(simulated.homeScore, box.homePlayers.sumOf { it.points })
        assertEquals(simulated.awayScore, box.awayPlayers.sumOf { it.points })
        val topUsageAvg = box.homePlayers.sortedByDescending { it.usageRatePct }.take(3).map { it.points }.average()
        val lowUsageAvg = box.homePlayers.sortedBy { it.usageRatePct }.take(3).map { it.points }.average()
        assertTrue("Higher usageRatePct players should outscore lowest usage players ($topUsageAvg vs $lowUsageAvg)", topUsageAvg >= lowUsageAvg)
    }
}
