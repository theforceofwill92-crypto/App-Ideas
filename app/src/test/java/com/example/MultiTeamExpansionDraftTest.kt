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
import com.example.model.*
import com.example.ui.screens.MarketsScreen
import com.example.ui.screens.MultiTeamExpansionDraftScreen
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
import kotlin.math.roundToLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MultiTeamExpansionDraftTest {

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

    private fun sampleEntries(vm: LeagueViewModel, count: Int): List<MultiTeamExpansionEntryRequest> {
        val openCities = vm.uiState.value.cities.filter { !it.hasFranchise }.take(count)
        assertEquals(count, openCities.size)
        val nicknames = listOf("Monarchs", "Shoguns", "Aztecas", "Titans", "Voyagers", "Pioneers")
        val colors = listOf(0xFF1E3A8AL, 0xFF06B6D4L, 0xFF10B981L, 0xFF7C3AEDL, 0xFFF59E0BL, 0xFFEC4899L)
        return openCities.mapIndexed { idx, city ->
            MultiTeamExpansionEntryRequest(
                targetCityId = city.id,
                nickname = nicknames[idx % nicknames.size],
                brandColorHex = colors[idx % colors.size],
                ownershipType = OwnershipType.values()[idx % OwnershipType.values().size]
            )
        }
    }

    @Test
    fun enforces2To4TeamsAndProtectionLimitPoolSorting() {
        val vm = newViewModel()

        // 1 team or 5 teams must be rejected
        assertFalse(vm.startMultiTeamExpansionDraft(sampleEntries(vm, 1)))
        assertFalse(vm.startMultiTeamExpansionDraft(sampleEntries(vm, 5)))
        assertNull(vm.uiState.value.activeMultiTeamExpansionDraft)

        // 3 expansion teams start cleanly in RULE_SELECTION phase
        assertTrue(vm.startMultiTeamExpansionDraft(sampleEntries(vm, 3)))
        val sessionBalanced = vm.uiState.value.activeMultiTeamExpansionDraft!!
        assertEquals(MultiTeamExpansionPhase.RULE_SELECTION, sessionBalanced.phase)
        assertEquals(10, sessionBalanced.protectionLimit)
        assertEquals(2, sessionBalanced.maxLossesPerTeam)
        assertEquals(10, sessionBalanced.totalRounds)

        // Verify top protectionLimit (10) players per existing team are protected and rest are in unprotectedPool
        val existingTeamCount = vm.uiState.value.franchises.size
        assertEquals(existingTeamCount, sessionBalanced.protectedPlayersByTeam.size)
        sessionBalanced.protectedPlayersByTeam.forEach { (teamId, protectedList) ->
            assertEquals(10, protectedList.size)
            assertTrue(protectedList.all { it.isProtected })
            val unprotectedForTeam = sessionBalanced.unprotectedPool.filter { it.sourceTeamId == teamId }
            assertTrue(unprotectedForTeam.isNotEmpty())
            val minProtectedOvr = protectedList.minOf { it.overallRating }
            val maxUnprotectedOvr = unprotectedForTeam.maxOf { it.overallRating }
            assertTrue(
                "Protected players ($minProtectedOvr) must be >= unprotected ($maxUnprotectedOvr) for $teamId",
                minProtectedOvr >= maxUnprotectedOvr
            )
        }

        // Switch to Generous (7) -> smaller protected list, larger unprotectedPool, +20% fee
        vm.selectMultiTeamProtectionRule(ExpansionProtectionRulePreset.GENEROUS)
        val sessionGenerous = vm.uiState.value.activeMultiTeamExpansionDraft!!
        assertEquals(7, sessionGenerous.protectionLimit)
        assertTrue(sessionGenerous.protectedPlayersByTeam.values.all { it.size == 7 })
        assertTrue(sessionGenerous.unprotectedPool.size > sessionBalanced.unprotectedPool.size)
        sessionGenerous.expansionTeams.forEach { cfg ->
            assertEquals((cfg.baseFeeMillions * 1.20).roundToLong(), cfg.adjustedFeeMillions)
        }

        // Switch to Owner-Friendly (14) -> larger protected list, smaller unprotectedPool, standard fee
        vm.selectMultiTeamProtectionRule(ExpansionProtectionRulePreset.OWNER_FRIENDLY)
        val sessionOwnerFriendly = vm.uiState.value.activeMultiTeamExpansionDraft!!
        assertEquals(14, sessionOwnerFriendly.protectionLimit)
        assertTrue(sessionOwnerFriendly.protectedPlayersByTeam.values.all { it.size == 14 })
        assertTrue(sessionOwnerFriendly.unprotectedPool.size < sessionBalanced.unprotectedPool.size)
        sessionOwnerFriendly.expansionTeams.forEach { cfg ->
            assertEquals(cfg.baseFeeMillions, cfg.adjustedFeeMillions)
        }
    }

    @Test
    fun tenRoundSnakeDraftAndMaxLossesPerTeam2RemovesCappedTeamsFromPool() {
        val vm = newViewModel()
        val entries = sampleEntries(vm, 3)
        assertTrue(vm.startMultiTeamExpansionDraft(entries, ExpansionProtectionRulePreset.GENEROUS))
        vm.confirmMultiTeamProtectionRulesAndStartDraft()

        // Step Round 1 -> odd round order [0, 1, 2]
        vm.simNextRoundMultiTeamExpansion()
        val afterR1 = vm.uiState.value.activeMultiTeamExpansionDraft!!
        assertEquals(3, afterR1.draftPicks.size)
        assertEquals(2, afterR1.currentRound)
        assertEquals(entries.map { it.targetCityId }, afterR1.draftPicks.map { it.expansionTeamCityId })

        // Step Round 2 -> even round reverse snake order [2, 1, 0]
        vm.simNextRoundMultiTeamExpansion()
        val afterR2 = vm.uiState.value.activeMultiTeamExpansionDraft!!
        assertEquals(6, afterR2.draftPicks.size)
        assertEquals(3, afterR2.currentRound)
        val r2Order = afterR2.draftPicks.filter { it.round == 2 }.map { it.expansionTeamCityId }
        assertEquals(entries.map { it.targetCityId }.reversed(), r2Order)

        // Sim remaining rounds via Sim All -> completes all 10 rounds (30 total picks)
        vm.simAllMultiTeamExpansion()
        val completed = vm.uiState.value.activeMultiTeamExpansionDraft!!
        assertEquals(MultiTeamExpansionPhase.SUMMARY, completed.phase)
        assertTrue(completed.isCompleted)
        assertEquals(30, completed.draftPicks.size)

        // Verify odd rounds forward, even rounds reversed across all 10 rounds
        for (round in 1..10) {
            val roundIds = completed.draftPicks.filter { it.round == round }.map { it.expansionTeamCityId }
            val expected = if (round % 2 == 1) entries.map { it.targetCityId } else entries.map { it.targetCityId }.reversed()
            assertEquals("Snake order mismatch in round $round", expected, roundIds)
        }

        // Verify maxLossesPerTeam = 2 never exceeded and capped teams have zero remaining players in unprotectedPool
        val existingTeamIds = vm.uiState.value.franchises.map { it.id }
        existingTeamIds.forEach { teamId ->
            val losses = completed.lossesForTeam(teamId)
            assertTrue("Team $teamId lost $losses > 2 players", losses <= 2)
            if (losses >= 2) {
                assertTrue("Team $teamId should be marked capped", teamId in completed.removedCappedTeamIds)
                assertTrue(
                    "Capped team $teamId must have 0 remaining players in unprotectedPool",
                    completed.unprotectedPool.none { it.sourceTeamId == teamId }
                )
            }
        }
    }

    @Test
    fun generousAndOwnerFriendlyRulesApplyExactFeeApprovalAndFanSentimentAndTriggerRealignment() {
        // Test 1: Generous Rules (+20% fee, -12 Owner Approval)
        val vmGenerous = newViewModel()
        val baseCashG = vmGenerous.uiState.value.cashReservesMillions
        val baseApprovalG = vmGenerous.uiState.value.ownerApprovalRating
        val baseTeamCountG = vmGenerous.uiState.value.franchises.size
        val entriesG = sampleEntries(vmGenerous, 2)
        val expectedFeeG = entriesG.sumOf { e ->
            val baseFee = vmGenerous.uiState.value.cities.first { it.id == e.targetCityId }.expansionFeeMillions
            (baseFee * 1.20).roundToLong()
        }

        assertTrue(vmGenerous.startMultiTeamExpansionDraft(entriesG))
        vmGenerous.confirmMultiTeamProtectionRulesAndStartDraft(ExpansionProtectionRulePreset.GENEROUS)
        vmGenerous.simAllMultiTeamExpansion()
        assertTrue(vmGenerous.finalizeMultiTeamExpansionDraftAndOpenRealignment())
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val stateG = vmGenerous.uiState.value
        assertEquals(baseTeamCountG + 2, stateG.franchises.size)
        assertEquals(baseCashG + expectedFeeG, stateG.cashReservesMillions)
        assertEquals((baseApprovalG - 12).coerceIn(5, 100), stateG.ownerApprovalRating)
        assertNull(stateG.activeMultiTeamExpansionDraft)
        assertTrue("Realignment screen must open immediately after draft completion", stateG.showRealignmentPlayoffsScreen)

        // Reset and Test 2: Owner-Friendly Rules (+10 Owner Approval, -6 Fan Sentiment)
        setUp()
        val vmOwnerFriendly = newViewModel()
        val baseCashO = vmOwnerFriendly.uiState.value.cashReservesMillions
        val baseApprovalO = vmOwnerFriendly.uiState.value.ownerApprovalRating
        val baseFanScoreO = vmOwnerFriendly.uiState.value.fanSentimentState.blendedSentimentScore
        val entriesO = sampleEntries(vmOwnerFriendly, 4)
        val expectedFeeO = entriesO.sumOf { e ->
            vmOwnerFriendly.uiState.value.cities.first { it.id == e.targetCityId }.expansionFeeMillions
        }

        assertTrue(vmOwnerFriendly.startMultiTeamExpansionDraft(entriesO))
        vmOwnerFriendly.confirmMultiTeamProtectionRulesAndStartDraft(ExpansionProtectionRulePreset.OWNER_FRIENDLY)
        vmOwnerFriendly.simAllMultiTeamExpansion()
        assertTrue(vmOwnerFriendly.finalizeMultiTeamExpansionDraftAndOpenRealignment())
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val stateO = vmOwnerFriendly.uiState.value
        assertEquals(baseCashO + expectedFeeO, stateO.cashReservesMillions)
        assertEquals((baseApprovalO + 10).coerceIn(5, 100), stateO.ownerApprovalRating)
        assertTrue(
            "Fan sentiment score should drop from $baseFanScoreO after -6 penalty (was ${stateO.fanSentimentState.blendedSentimentScore})",
            stateO.fanSentimentState.blendedSentimentScore < baseFanScoreO
        )
        assertTrue(stateO.showRealignmentPlayoffsScreen)
    }

    @Test
    fun uiEndToEndMultiTeamExpansionDraftSummaryAndRealignmentTransition() {
        val vm = newViewModel()

        composeTestRule.setContent {
            val uiState by vm.uiState.collectAsState()
            MyApplicationTheme {
                when {
                    uiState.showRealignmentPlayoffsScreen -> RealignmentPlayoffsScreen(uiState = uiState, viewModel = vm)
                    uiState.activeMultiTeamExpansionDraft != null -> MultiTeamExpansionDraftScreen(uiState = uiState, viewModel = vm)
                    else -> MarketsScreen(uiState = uiState, viewModel = vm)
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Open 2-4 team expansion setup dialog from MarketsScreen
        composeTestRule.onNodeWithTag("btn_open_multi_team_expansion_setup").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dialog_multi_team_expansion_setup").assertIsDisplayed()

        // Add a 3rd open city so 3 expansion teams enter simultaneously
        val thirdOpenCity = vm.uiState.value.cities.filter { !it.hasFranchise }[2]
        composeTestRule.onNodeWithTag("multi_setup_city_${thirdOpenCity.id}").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_launch_multi_team_expansion_draft").performClick()
        composeTestRule.waitForIdle()

        // 2. Choose Generous Expansion Rules (protect 7, +20% Fee, -12 Owner Approval)
        composeTestRule.onNodeWithTag("multi_team_expansion_draft_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("multi_team_expansion_content")
            .performScrollToNode(hasTestTag("card_protection_rule_generous"))
        composeTestRule.onNodeWithTag("card_protection_rule_generous").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("multi_team_expansion_content")
            .performScrollToNode(hasTestTag("btn_lock_protection_rules_start_draft"))
        composeTestRule.onNodeWithTag("btn_lock_protection_rules_start_draft").performClick()
        composeTestRule.waitForIdle()

        // 3. Verify Snake Draft controls ("Sim Next Round" & "Sim All")
        composeTestRule.onNodeWithTag("multi_team_expansion_content")
            .performScrollToNode(hasTestTag("card_snake_draft_tracker"))
        composeTestRule.onNodeWithTag("card_snake_draft_tracker").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_sim_next_round_multi_expansion").performClick()
        composeTestRule.waitForIdle()
        assertEquals(3, vm.uiState.value.activeMultiTeamExpansionDraft?.draftPicks?.size)

        composeTestRule.onNodeWithTag("btn_sim_all_multi_expansion").performClick()
        composeTestRule.waitForIdle()

        // 4. Verify Summary Card displays all 3 expansion teams' top picks
        composeTestRule.onNodeWithTag("multi_team_expansion_content")
            .performScrollToNode(hasTestTag("card_multi_expansion_summary"))
        composeTestRule.onNodeWithTag("card_multi_expansion_summary").assertIsDisplayed()
        val openTop3 = vm.uiState.value.cities.filter { !it.hasFranchise }.take(3)
        openTop3.forEach { city ->
            composeTestRule.onNodeWithTag("multi_team_expansion_content")
                .performScrollToNode(hasTestTag("summary_team_${city.id}"))
            composeTestRule.onNodeWithTag("summary_team_${city.id}").assertIsDisplayed()
        }

        // 5. Complete & immediately trigger Offseason Realignment screen
        composeTestRule.onNodeWithTag("multi_team_expansion_content")
            .performScrollToNode(hasTestTag("btn_proceed_to_realignment_after_multi_draft"))
        composeTestRule.onNodeWithTag("btn_proceed_to_realignment_after_multi_draft").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("realignment_playoffs_screen").assertIsDisplayed()
    }

    @Test
    fun configurableProtectionLimitAndMaxLossesPerTeamAreEnforcedAcrossEngineAndUi() {
        val vm = newViewModel()
        assertTrue(vm.startMultiTeamExpansionDraft(sampleEntries(vm, 2)))

        composeTestRule.setContent {
            val state by vm.uiState.collectAsState()
            MyApplicationTheme {
                if (state.activeMultiTeamExpansionDraft != null) {
                    MultiTeamExpansionDraftScreen(uiState = state, viewModel = vm)
                }
            }
        }
        composeTestRule.waitForIdle()

        // Scroll to Custom Draft Charter Controls and decrease protectionLimit from 10 to 8, select maxLossesPerTeam = 1
        composeTestRule.onNodeWithTag("multi_team_expansion_content")
            .performScrollToNode(hasTestTag("card_custom_expansion_charter_limits"))
        composeTestRule.onNodeWithTag("btn_protection_limit_minus").performClick()
        composeTestRule.onNodeWithTag("btn_protection_limit_minus").performClick()
        composeTestRule.onNodeWithTag("btn_max_losses_1").performClick()
        composeTestRule.waitForIdle()

        val configuredSession = vm.uiState.value.activeMultiTeamExpansionDraft!!
        assertEquals(8, configuredSession.protectionLimit)
        assertEquals(1, configuredSession.maxLossesPerTeam)
        configuredSession.protectedPlayersByTeam.values.forEach { protectedList ->
            assertEquals(8, protectedList.size)
        }

        // Start snake draft and run all 10 rounds; no existing franchise may lose more than 1 player
        composeTestRule.onNodeWithTag("multi_team_expansion_content")
            .performScrollToNode(hasTestTag("btn_lock_protection_rules_start_draft"))
        composeTestRule.onNodeWithTag("btn_lock_protection_rules_start_draft").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("multi_team_expansion_content")
            .performScrollToNode(hasTestTag("card_snake_draft_tracker"))
        composeTestRule.onNodeWithTag("btn_sim_all_multi_expansion").performClick()
        composeTestRule.waitForIdle()

        val finished = vm.uiState.value.activeMultiTeamExpansionDraft!!
        assertEquals(MultiTeamExpansionPhase.SUMMARY, finished.phase)
        assertTrue(finished.lossesByTeamId.values.all { it <= 1 })
    }
}

