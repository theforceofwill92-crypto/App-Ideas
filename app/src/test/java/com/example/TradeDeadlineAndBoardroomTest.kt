package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.model.*
import com.example.ui.screens.BoardroomMeetingScreen
import com.example.ui.screens.TradeDeskScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TradeDeadlineAndBoardroomTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createFreshViewModel(sport: SportType = SportType.BASKETBALL): LeagueViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        return LeagueViewModel(context).apply {
            startNewLeagueGame(
                NewGameSetupConfig(
                    commissionerName = "Tester Commish",
                    leagueName = "Apex Test League",
                    sportType = sport,
                    playerMakeup = PlayerMakeup.MIXED_COED,
                    startingEra = StartingEra.MODERN_STREAMING_ERA,
                    commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
                )
            )
        }
    }

    @Test
    fun midSeasonTradeDeadlineFrenzyGeneratesRumorsAndSuperstarDemand() {
        val vm = createFreshViewModel()

        // Advance cleanly through regular season weeks up to Week 10 (frenzy starts at deadlineWeek - 2 = Week 8)
        var guard = 0
        while (vm.uiState.value.currentWeek < 10 && guard < 36) {
            guard++
            val s = vm.uiState.value
            if (s.activeDilemma != null) vm.resolveDilemma(0)
            if (s.seasonScheduleState.activeFlexDemand != null) vm.resolveNetworkFlexDemand(approve = true, simulateWeekAfter = false)
            if (s.endorsementCrisis.isModalActive ||
                s.rsnCrisis.isModalActive ||
                s.crisisDirectorState.activeArc != null ||
                s.activeCrisis != null ||
                s.receivershipState.activeTakeoverCrisis != null ||
                s.receivershipState.activeBlockbusterVeto != null ||
                s.receivershipState.activeSaleAuction != null ||
                s.receivershipState.activeTribunal != null
            ) {
                vm.clearAllActiveCrisesForDebug()
            }
            if (s.boardroomState.pendingMeeting != null) vm.callBoardroomRenewalVote()
            vm.advanceWeek()
        }

        val stateAtMidSeason = vm.uiState.value
        assertTrue(
            "Expected mid-season trade deadline frenzy to activate by Week 10 (week=${stateAtMidSeason.currentWeek}, phase=${stateAtMidSeason.seasonPhase})",
            stateAtMidSeason.tradeDeadlineFrenzyState.isFrenzyActive ||
                stateAtMidSeason.tradeDeadlineFrenzyState.rumorTicker.isNotEmpty()
        )
        assertTrue(
            "Expected live rumor ticker entries (week=${stateAtMidSeason.currentWeek})",
            stateAtMidSeason.tradeDeadlineFrenzyState.rumorTicker.isNotEmpty()
        )
        assertTrue(
            "Expected sudden superstar trade demand during deadline frenzy (week=${stateAtMidSeason.currentWeek}, phase=${stateAtMidSeason.seasonPhase}, totalDemands=${stateAtMidSeason.tradeDeadlineFrenzyState.superstarDemands.size})",
            stateAtMidSeason.tradeDeadlineFrenzyState.activeDemands.isNotEmpty()
        )

        val demand = stateAtMidSeason.tradeDeadlineFrenzyState.activeDemands.first()
        val sellerId = demand.currentFranchiseId
        val playerId = demand.playerId
        val resolution = vm.resolveSuperstarTradeDemand(demand.id, SuperstarDemandResolutionChoice.BROKER_BLOCKBUSTER)
        assertNotNull("Expected blockbuster resolution to succeed", resolution)

        val postTradeState = vm.uiState.value
        val updatedSeller = postTradeState.franchises.first { it.id == sellerId }
        assertFalse(
            "Demanded superstar should move off seller roster after BROKER_BLOCKBUSTER",
            updatedSeller.roster.any { it.id == playerId }
        )
        assertTrue(
            "Demanded superstar should appear on a buyer roster",
            postTradeState.franchises.any { it.id != sellerId && it.roster.any { p -> p.id == playerId } }
        )
    }

    @Test
    fun manualDeadlineRushTamperingProbeAndTradeMachinePrefillWork() {
        val vm = createFreshViewModel()
        val rush = vm.simulateTradeDeadlineRush()

        assertTrue(rush.updatedState.isFrenzyActive)
        assertTrue(rush.updatedState.rumorTicker.isNotEmpty())
        val demand = vm.uiState.value.tradeDeadlineFrenzyState.activeDemands.firstOrNull()
        assertNotNull("Deadline rush should issue a sudden superstar demand", demand)

        // Prefill Trade Machine from the superstar demand
        vm.openSuperstarDemandInTradeMachine(demand!!)
        assertTrue(vm.uiState.value.showTradeDeskScreen)
        assertEquals(demand.playerId, vm.uiState.value.prefilledTradeMachineSetup?.playerBId)

        // Resolve via Anti-Tampering Probe
        val cashBefore = vm.uiState.value.cashReservesMillions
        val integrityBefore = vm.uiState.value.leagueIntegrityScore
        val result = vm.resolveSuperstarTradeDemand(demand.id, SuperstarDemandResolutionChoice.INVESTIGATE_TAMPERING)
        assertNotNull(result)
        assertEquals(cashBefore + 4L, vm.uiState.value.cashReservesMillions)
        assertEquals((integrityBefore + 5).coerceIn(0, 100), vm.uiState.value.leagueIntegrityScore)
        assertTrue(vm.uiState.value.tradeDeadlineFrenzyState.activeDemands.isEmpty())
    }

    @Test
    fun quarterlyBoardroomVotePitchSoftenAndUltimatumEvaluationWork() {
        val vm = createFreshViewModel()
        val session = vm.conveneQuarterlyBoardroomNow(BoardroomQuarter.Q2)

        assertEquals(vm.uiState.value.franchises.size, session.ballots.size)
        assertTrue("Expected owners to issue measurable ultimatums", session.proposedUltimatums.isNotEmpty())

        // Switch pitch strategy and verify executive summary + ballots update
        vm.selectBoardroomPitch(BoardroomPitchStrategy.RATINGS_EXPANSION)
        assertEquals(
            BoardroomPitchStrategy.RATINGS_EXPANSION,
            vm.uiState.value.boardroomState.pendingMeeting?.selectedPitch
        )

        // Negotiate softer target on first ultimatum
        val firstGoal = session.proposedUltimatums.first()
        vm.softenPendingBoardroomUltimatum(firstGoal.id)
        val softenedGoal = vm.uiState.value.boardroomState.pendingMeeting?.proposedUltimatums?.first { it.id == firstGoal.id }
        assertTrue("Ultimatum should be marked softened", softenedGoal?.isSoftened == true)

        // Call roll-call contract renewal vote
        val legacyBefore = vm.uiState.value.jobSecurityLegacyState.legacyPoints
        val voteOutcome = vm.callBoardroomRenewalVote()
        assertNotNull(voteOutcome)
        assertTrue(
            "Strong starting approval should renew commissioner contract",
            voteOutcome!!.verdict == BoardroomContractVerdict.RENEWED_MULTI_YEAR ||
                voteOutcome.verdict == BoardroomContractVerdict.RENEWED_ONE_YEAR
        )
        assertTrue(vm.uiState.value.jobSecurityLegacyState.legacyPoints >= legacyBefore)
        assertTrue(vm.uiState.value.boardroomState.activeUltimatums.isNotEmpty())
        assertTrue(vm.uiState.value.boardroomState.meetingHistory.isNotEmpty())

        // Verify Ultimatum evaluation awards completion when target metric is exceeded
        val activeUlt = vm.uiState.value.boardroomState.activeUltimatums.first()
        val highCash = if (activeUlt.metric == BoardroomUltimatumMetric.CASH_RESERVES) activeUlt.targetValue.toLong() + 20L else vm.uiState.value.cashReservesMillions
        val highVal = if (activeUlt.metric == BoardroomUltimatumMetric.LEAGUE_VALUATION) activeUlt.targetValue.toLong() + 30L else vm.uiState.value.leagueValuationMillions
        val eval = QuarterlyBoardroomEngine.evaluateQuarterTick(
            current = vm.uiState.value.boardroomState,
            seasonYear = vm.uiState.value.currentYear,
            week = vm.uiState.value.currentWeek + 1,
            seasonPhase = SeasonPhase.REGULAR_SEASON,
            regularSeasonWeeks = vm.uiState.value.ruleBook.regularSeasonWeeks,
            franchises = vm.uiState.value.franchises,
            cashReservesMillions = highCash,
            leagueValuationMillions = highVal,
            ownerApprovalRating = 98,
            unionStrikeRisk = 5,
            competitiveParityScore = 95,
            leagueIntegrityScore = 98,
            fanSentimentAvg = 95,
            contractYearsRemaining = 3,
            jobSecurityScore = 90
        )
        assertTrue(
            "Exceeding board targets should mark ultimatum completed",
            eval.newlyCompletedUltimatums.any { it.id == activeUlt.id }
        )
        assertTrue(eval.ownerApprovalDelta > 0)
    }

    @Test
    fun repositoryPersistsTradeDeadlineFrenzyAndQuarterlyBoardroomStates() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val repo = DatabaseModule.provideLeagueRepository(context)
        val vm = createFreshViewModel()

        vm.simulateTradeDeadlineRush()
        vm.conveneQuarterlyBoardroomNow(BoardroomQuarter.Q3)

        val savedFrenzy = vm.uiState.value.tradeDeadlineFrenzyState
        val savedBoard = vm.uiState.value.boardroomState

        repo.saveTradeDeadlineFrenzyState(savedFrenzy)
        repo.saveQuarterlyBoardroomState(savedBoard)

        val restoredFrenzy = repo.loadTradeDeadlineFrenzyState()
        val restoredBoard = repo.loadQuarterlyBoardroomState()

        assertNotNull(restoredFrenzy)
        assertNotNull(restoredBoard)
        assertEquals(savedFrenzy.rumorTicker.size, restoredFrenzy!!.rumorTicker.size)
        assertEquals(savedFrenzy.superstarDemands.size, restoredFrenzy.superstarDemands.size)
        assertEquals(savedBoard.pendingMeeting?.id, restoredBoard!!.pendingMeeting?.id)
        assertEquals(savedBoard.pendingMeeting?.proposedUltimatums?.size, restoredBoard.pendingMeeting?.proposedUltimatums?.size)
    }

    @Test
    fun tradeDeskAndBoardroomScreensRenderAndRespondToInteractions() {
        val vm = createFreshViewModel()

        composeTestRule.setContent {
            val state = vm.uiState.collectAsState().value
            MyApplicationTheme {
                if (state.showBoardroomMeetingScreen) {
                    BoardroomMeetingScreen(uiState = state, viewModel = vm)
                } else {
                    TradeDeskScreen(uiState = state, viewModel = vm)
                }
            }
        }

        // 1. Trade Desk renders Rumor Ticker and Deadline Rush spawns Superstar Demand Card
        composeTestRule.onNodeWithTag("card_trade_rumor_ticker").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_simulate_deadline_rush").performClick()
        composeTestRule.waitForIdle()

        val demandId = vm.uiState.value.tradeDeadlineFrenzyState.activeDemands.first().id
        composeTestRule.onNodeWithTag("list_pending_trades")
            .performScrollToNode(hasTestTag("card_superstar_trade_demand_$demandId"))
        composeTestRule.onNodeWithTag("card_superstar_trade_demand_$demandId").assertIsDisplayed()
        composeTestRule.onNodeWithTag("list_pending_trades")
            .performScrollToNode(hasTestTag("btn_demand_enforce_$demandId"))
        composeTestRule.onNodeWithTag("btn_demand_enforce_$demandId")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.tradeDeadlineFrenzyState.activeDemands.isEmpty())

        // 2. Boardroom Meeting Screen convenes meeting, switches pitch, executes roll-call vote, and shows ultimatums tab
        vm.openBoardroomMeetingScreen(true)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("boardroom_meeting_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("boardroom_lazy_column")
            .performScrollToNode(hasTestTag("btn_convene_boardroom_now"))
        composeTestRule.onNodeWithTag("btn_convene_boardroom_now").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("boardroom_lazy_column")
            .performScrollToNode(hasTestTag("btn_boardroom_pitch_RATINGS_EXPANSION"))
        composeTestRule.onNodeWithTag("btn_boardroom_pitch_RATINGS_EXPANSION").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            BoardroomPitchStrategy.RATINGS_EXPANSION,
            vm.uiState.value.boardroomState.pendingMeeting?.selectedPitch
        )

        composeTestRule.onNodeWithTag("boardroom_lazy_column")
            .performScrollToNode(hasTestTag("btn_call_boardroom_vote"))
        composeTestRule.onNodeWithTag("btn_call_boardroom_vote").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tab_boardroom_ultimatums").performClick()
        composeTestRule.waitForIdle()
        val activeUltId = vm.uiState.value.boardroomState.activeUltimatums.first().id
        composeTestRule.onNodeWithTag("boardroom_lazy_column")
            .performScrollToNode(hasTestTag("card_boardroom_ultimatum_$activeUltId"))
        composeTestRule.onNodeWithTag("card_boardroom_ultimatum_$activeUltId").assertIsDisplayed()

        composeTestRule.onNodeWithTag("tab_boardroom_history").performClick()
        composeTestRule.waitForIdle()
        val historyId = vm.uiState.value.boardroomState.meetingHistory.first().id
        composeTestRule.onNodeWithTag("card_boardroom_history_$historyId").assertIsDisplayed()
    }
}
