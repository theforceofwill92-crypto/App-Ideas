package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.data.InitialLeagueData
import com.example.model.*
import com.example.ui.screens.RealignmentPlayoffsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RealignmentPlayoffsTest {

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

    private fun newViewModel(): LeagueViewModel {
        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return vm
    }

    @Test
    fun divisionCount4_6_8AndInternationalConferencesWithDivisionIdPersist() {
        val vm = newViewModel()

        // Default is 2 conferences + 6 divisions, every team has a matching divisionId
        assertEquals(6, vm.uiState.value.realignmentPlayoffState.divisions.size)
        assertTrue(vm.uiState.value.franchises.all { it.divisionId.isNotBlank() })

        // Switch to 4 divisions
        vm.setTotalDivisionCount(4)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(4, vm.uiState.value.realignmentPlayoffState.targetDivisionCount)
        assertEquals(4, vm.uiState.value.realignmentPlayoffState.divisions.size)
        val valid4Ids = vm.uiState.value.realignmentPlayoffState.divisions.map { it.id }.toSet()
        assertTrue(vm.uiState.value.franchises.all { it.divisionId in valid4Ids })

        // Switch to 8 divisions + enable European conference
        vm.setTotalDivisionCount(8)
        vm.toggleInternationalConferenceInRealignment(Conference.EUROPEAN, enable = true)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(8, vm.uiState.value.realignmentPlayoffState.divisions.size)
        assertTrue(Conference.EUROPEAN in vm.uiState.value.realignmentPlayoffState.enabledConferences)
        assertTrue(vm.uiState.value.realignmentPlayoffState.divisions.any { it.conference == Conference.EUROPEAN })

        // Verify persistence via repository
        val repo = DatabaseModule.provideLeagueRepository(app)
        val loaded = repo.loadRealignmentPlayoffState()
        assertNotNull(loaded)
        assertEquals(8, loaded!!.first.divisions.size)
        assertTrue(Conference.EUROPEAN in loaded.first.enabledConferences)
    }

    @Test
    fun geographicMismatchAppliesOwnerApprovalAndWeeklyFatigueAndAutoAlignFixes() {
        val vm = newViewModel()
        val nycBefore = vm.uiState.value.franchises.first { it.id == "team_nyc" }
        val initialApproval = nycBefore.ownership.ownerApproval
        assertEquals(TravelFatigueMarketEngine.REGION_EAST, nycBefore.region)

        // Move New York (East) into PACIFIC (expects West) -> triggers Geo Mismatch
        vm.reassignFranchiseToDivisionId("team_nyc", "PACIFIC")
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val afterMove = vm.uiState.value
        val nycMismatch = afterMove.franchises.first { it.id == "team_nyc" }
        assertEquals("PACIFIC", nycMismatch.divisionId)
        assertEquals(initialApproval - 8, nycMismatch.ownership.ownerApproval)
        assertTrue(
            afterMove.realignmentPlayoffState.warnings.any {
                it.type == RealignmentWarningType.GEOGRAPHIC_MISMATCH && it.franchiseId == "team_nyc"
            }
        )

        // Check weekly fatigue engine adds +10 for geographically mismatched teams
        val sampleMatches = afterMove.currentWeekMatches
        val mismatchedSet = afterMove.realignmentPlayoffState.mismatchedTeamIds
        assertTrue("team_nyc" in mismatchedSet)

        val withoutMismatch = TravelFatigueMarketEngine.applyWeeklyFatigueUpdates(
            franchises = afterMove.franchises,
            playedMatches = sampleMatches,
            mismatchedTeamIds = emptySet()
        ).breakdowns.first { it.franchiseId == "team_nyc" }.delta

        val withMismatch = TravelFatigueMarketEngine.applyWeeklyFatigueUpdates(
            franchises = afterMove.franchises,
            playedMatches = sampleMatches,
            mismatchedTeamIds = mismatchedSet
        ).breakdowns.first { it.franchiseId == "team_nyc" }.delta

        assertEquals(withoutMismatch + 10, withMismatch)

        // Auto-Align by Geography fixes mismatch and restores Owner Approval
        vm.autoAlignByGeography()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val fixedNyc = vm.uiState.value.franchises.first { it.id == "team_nyc" }
        assertEquals("ATLANTIC", fixedNyc.divisionId)
        assertEquals(initialApproval, fixedNyc.ownership.ownerApproval)
        assertTrue(vm.uiState.value.realignmentPlayoffState.warnings.none { it.franchiseId == "team_nyc" })
    }

    @Test
    fun historicRivalSeparationWarnsAndAppliesMinus5FanSentiment() {
        val vm = newViewModel()
        val beforeFanMorale = vm.uiState.value.franchises.first().fanMorale
        val beforeBlendedSentiment = vm.uiState.value.fanSentimentState.blendedSentimentScore

        // Separate LA Vipers and Las Vegas (historic PACIFIC rivals) by moving Vegas to NORTHWEST (both West region, so ONLY rival separation triggers)
        vm.reassignFranchiseToDivisionId("team_vegas", "NORTHWEST")
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val afterSep = vm.uiState.value
        assertTrue(
            afterSep.realignmentPlayoffState.warnings.any {
                it.type == RealignmentWarningType.HISTORIC_RIVAL_SEPARATED
            }
        )
        assertEquals(beforeFanMorale - 5, afterSep.franchises.first().fanMorale)
        assertTrue(afterSep.fanSentimentState.blendedSentimentScore < beforeBlendedSentiment)

        // Moving Vegas back to PACIFIC reunites rivals and clears the warning
        vm.reassignFranchiseToDivisionId("team_vegas", "PACIFIC")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(
            vm.uiState.value.realignmentPlayoffState.warnings.none {
                it.type == RealignmentWarningType.HISTORIC_RIVAL_SEPARATED
            }
        )
        assertEquals(beforeFanMorale, vm.uiState.value.franchises.first().fanMorale)
    }

    @Test
    fun playoffFormatPresetsConfigureSeedsByesTvCashAndSentimentModifiers() {
        val vm = newViewModel()
        val baseSentiment = vm.uiState.value.fanSentimentState.blendedSentimentScore
        val baseOwnerApproval = vm.uiState.value.ownerApprovalRating
        val baseUnion = vm.uiState.value.unionAgreement.unionSatisfaction

        // 1) Division Winners Only -> low TV cash (0.65x), +Purist Fan Sentiment, 0 byes
        vm.selectPlayoffFormatPreset(PlayoffFormatPreset.DIVISION_WINNERS_ONLY)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val divOnlyState = vm.uiState.value
        assertEquals(PlayoffFormatPreset.DIVISION_WINNERS_ONLY, divOnlyState.realignmentPlayoffState.selectedPlayoffPreset)
        assertEquals(0, divOnlyState.ruleBook.playoffRules.firstRoundByesCount)
        assertTrue(divOnlyState.fanSentimentState.blendedSentimentScore > baseSentiment)

        val divOnlyRev = LeagueSimulationEngine.calculatePlayoffRoundRevenue(
            seasonYear = 2026,
            week = 15,
            roundLabel = "Semifinals",
            franchises = divOnlyState.franchises,
            activeBroadcast = divOnlyState.activeBroadcast,
            unionAgreement = divOnlyState.unionAgreement,
            rivalryTicketBonusMillions = 4.0,
            facilityValuationGainMillions = 0L,
            playoffTvMultiplier = PlayoffFormatPreset.DIVISION_WINNERS_ONLY.playoffTvMultiplier
        )

        // 2) Standard Wild Card -> #1 & #2 seeds get first-round byes
        vm.selectPlayoffFormatPreset(PlayoffFormatPreset.STANDARD_WILD_CARD)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val stdRules = vm.uiState.value.ruleBook.playoffRules
        assertEquals(2, stdRules.firstRoundByesCount)
        val stdSeeds = calculatePlayoffSeeds(vm.uiState.value.franchises, stdRules)
        assertTrue(stdSeeds[0].hasBye)
        assertTrue(stdSeeds[1].hasBye)
        assertFalse(stdSeeds[2].hasBye)

        val stdRev = LeagueSimulationEngine.calculatePlayoffRoundRevenue(
            seasonYear = 2026,
            week = 15,
            roundLabel = "Semifinals",
            franchises = vm.uiState.value.franchises,
            activeBroadcast = vm.uiState.value.activeBroadcast,
            unionAgreement = vm.uiState.value.unionAgreement,
            rivalryTicketBonusMillions = 4.0,
            facilityValuationGainMillions = 0L,
            playoffTvMultiplier = PlayoffFormatPreset.STANDARD_WILD_CARD.playoffTvMultiplier
        )

        // 3) Expanded 14-Team Bracket -> +25% Playoff TV rev, +Owner Approval, -6 Union Happiness
        vm.selectPlayoffFormatPreset(PlayoffFormatPreset.EXPANDED_14_TEAM_BRACKET)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val expState = vm.uiState.value
        assertEquals(14, expState.ruleBook.playoffRules.fieldSize)
        assertEquals((baseOwnerApproval + 6).coerceIn(5, 100), expState.ownerApprovalRating)
        assertEquals((baseUnion - 6).coerceIn(5, 100), expState.unionAgreement.unionSatisfaction)

        val expRev = LeagueSimulationEngine.calculatePlayoffRoundRevenue(
            seasonYear = 2026,
            week = 15,
            roundLabel = "Global Opening Round",
            franchises = expState.franchises,
            activeBroadcast = expState.activeBroadcast,
            unionAgreement = expState.unionAgreement,
            rivalryTicketBonusMillions = 4.0,
            facilityValuationGainMillions = 0L,
            playoffTvMultiplier = PlayoffFormatPreset.EXPANDED_14_TEAM_BRACKET.playoffTvMultiplier
        )

        assertTrue(divOnlyRev.weeklyBroadcastRevenueMillions < stdRev.weeklyBroadcastRevenueMillions)
        assertEquals(
            stdRev.weeklyBroadcastRevenueMillions * 1.25,
            expRev.weeklyBroadcastRevenueMillions,
            0.01
        )
    }

    @Test
    fun scheduleGeneratorPrioritizes2xDivisionIdThenConferenceThenInterleague() {
        // Build an 8-team, 4-division (2 per division), 2-conference league over 14 weeks
        val base = InitialLeagueData.getInitialFranchises()
        val extraCities = InitialLeagueData.getDefaultCities()
        val chicagoDivMate = base[0].copy(
            id = "team_det",
            cityId = "city_det",
            cityName = "Detroit",
            nickname = "Forge",
            conference = Conference.EASTERN,
            division = Division.CENTRAL,
            divisionId = "CENTRAL",
            region = TravelFatigueMarketEngine.REGION_CENTRAL
        )
        val austinDivMate = base[0].copy(
            id = "team_dal",
            cityId = "city_dal",
            cityName = "Dallas",
            nickname = "Outlaws",
            conference = Conference.WESTERN,
            division = Division.SOUTHWEST,
            divisionId = "SOUTHWEST",
            region = TravelFatigueMarketEngine.REGION_CENTRAL
        )
        val bostonAtlMate = base[0].copy(
            id = "team_bos",
            cityId = "city_bos",
            cityName = "Boston",
            nickname = "Minutemen",
            conference = Conference.EASTERN,
            division = Division.ATLANTIC,
            divisionId = "ATLANTIC",
            region = TravelFatigueMarketEngine.REGION_EAST
        )
        val miamiCentral = base[3].copy(division = Division.ATLANTIC, divisionId = "ATLANTIC")
        val teams = listOf(
            base[0].copy(divisionId = "ATLANTIC"),
            bostonAtlMate,
            base[2].copy(divisionId = "CENTRAL"),
            chicagoDivMate,
            base[1].copy(divisionId = "PACIFIC"),
            base[5].copy(divisionId = "PACIFIC"),
            base[4].copy(divisionId = "SOUTHWEST"),
            austinDivMate
        )

        val plan = ScheduleCalendarEngine.generateFullSeasonSchedule(
            targetYear = 2027,
            regularSeasonWeeks = 14,
            franchises = teams,
            rivalries = emptyList(),
            cities = extraCities,
            sportType = SportType.BASKETBALL
        )
        assertFalse(plan.hasValidationErrors)

        val pairCounts = mutableMapOf<Pair<String, String>, Int>()
        plan.slots.forEach { s ->
            val key = if (s.homeTeamId < s.awayTeamId) s.homeTeamId to s.awayTeamId else s.awayTeamId to s.homeTeamId
            pairCounts[key] = (pairCounts[key] ?: 0) + 1
        }

        val sameDivCounts = mutableListOf<Int>()
        val sameConfCounts = mutableListOf<Int>()
        val interleagueCounts = mutableListOf<Int>()
        for (i in teams.indices) {
            for (j in i + 1 until teams.size) {
                val a = teams[i]
                val b = teams[j]
                val key = if (a.id < b.id) a.id to b.id else b.id to a.id
                val c = pairCounts[key] ?: 0
                when {
                    a.divisionId == b.divisionId -> sameDivCounts.add(c)
                    a.conference == b.conference -> sameConfCounts.add(c)
                    else -> interleagueCounts.add(c)
                }
            }
        }

        // Every same-divisionId pair must meet at least 2x
        assertTrue("Expected every division pair >= 2x games, got $sameDivCounts", sameDivCounts.all { it >= 2 })
        assertTrue(sameDivCounts.average() >= sameConfCounts.average())
        assertTrue(sameConfCounts.average() >= interleagueCounts.average())
    }

    @Test
    fun realignmentAndPlayoffsScreenInteractiveControlsWorkEndToEnd() {
        val vm = newViewModel()
        composeTestRule.setContent {
            val state by vm.uiState.collectAsState()
            MyApplicationTheme {
                RealignmentPlayoffsScreen(uiState = state, viewModel = vm)
            }
        }

        composeTestRule.onNodeWithTag("realignment_playoffs_screen").assertExists()

        // Switch to 4 Divisions -> 8 Divisions -> 6 Divisions
        composeTestRule.onNodeWithTag("chip_division_count_4").performClick()
        composeTestRule.waitForIdle()
        assertEquals(4, vm.uiState.value.realignmentPlayoffState.divisions.size)

        composeTestRule.onNodeWithTag("chip_division_count_8").performClick()
        composeTestRule.waitForIdle()
        assertEquals(8, vm.uiState.value.realignmentPlayoffState.divisions.size)

        composeTestRule.onNodeWithTag("chip_division_count_6").performClick()
        composeTestRule.waitForIdle()
        assertEquals(6, vm.uiState.value.realignmentPlayoffState.divisions.size)

        // Select Expanded 14-Team Bracket preset card
        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("card_playoff_format_selector"))
        composeTestRule.onNodeWithTag("card_playoff_preset_expanded_14_team_bracket")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            PlayoffFormatPreset.EXPANDED_14_TEAM_BRACKET,
            vm.uiState.value.realignmentPlayoffState.selectedPlayoffPreset
        )

        // Reassign team_nyc to PACIFIC via dialog to trigger warning banner
        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("division_card_atlantic"))
        composeTestRule.onNodeWithTag("btn_reassign_team_team_nyc")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_pick_division_PACIFIC")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("card_realignment_warnings"))
        composeTestRule.onNodeWithTag("warning_item_warn_geo_team_nyc")
            .performScrollTo()
            .assertExists()

        // Tap Auto-Align by Geography to resolve warning
        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("card_realignment_structure"))
        composeTestRule.onNodeWithTag("btn_auto_align_by_geography")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("card_realignment_warnings"))
        composeTestRule.onNodeWithTag("banner_alignment_clean")
            .performScrollTo()
            .assertExists()
    }
}
