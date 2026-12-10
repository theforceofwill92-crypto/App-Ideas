package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.model.CommissionerArchetype
import com.example.model.MilestoneType
import com.example.model.NewGameSetupConfig
import com.example.model.PlayerMakeup
import com.example.model.RetaliationCrisisChoiceId
import com.example.model.RetaliationCrisisEngine
import com.example.model.SportType
import com.example.model.StartingEra
import com.example.ui.components.BoxScoreModal
import com.example.ui.components.RetaliationPowderKegModal
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RetaliationPowderKegTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun preventiveSuspensionSkipsAct2WithPhysicalSportScalingAndResolvesInOffseason() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Commish Test",
                leagueName = "Northern Hockey Shield",
                sportType = SportType.HOCKEY,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.INTEGRITY_TRADITIONALIST
            )
        )

        // Advance into Week 6 (Mid-season Weeks 5..14 window)
        repeat(5) {
            if (vm.uiState.value.retaliationCrisisState.activeCrisis == null) {
                advanceWeekClearingUnrelatedModals(vm)
            }
        }

        if (vm.uiState.value.retaliationCrisisState.activeCrisis == null) {
            val triggered = vm.triggerRetaliationPowderKegNow(forceTrigger = true)
            assertTrue(triggered.triggered)
        }

        val crisis1 = vm.uiState.value.activeCrisis!!
        assertEquals(RetaliationCrisisEngine.EVENT_ID, crisis1.id)
        assertEquals(1, crisis1.stage)
        assertTrue(crisis1.rematchWeek in 6..18)
        // Superstars injured for 3 weeks on opposing squad
        val injuredStar = vm.uiState.value.franchises
            .flatMap { it.roster }
            .firstOrNull { it.id == crisis1.injuredStarId }
        assertNotNull(injuredStar?.activeInjury)
        assertEquals(3, injuredStar?.activeInjury?.weeksRemaining)

        // Hockey should scale -5 fanSentiment by 1.5x => -8
        val trustBefore = vm.uiState.value.sponsorTrustScore
        val outcome1 = vm.resolveRetaliationCrisisChoice(RetaliationCrisisChoiceId.ACT1_HEAVY_SUSPENSION)
        assertTrue(outcome1.success)
        assertEquals(-8, outcome1.fanSentimentDelta)
        assertEquals(8, outcome1.sponsorTrustDelta)
        assertEquals((trustBefore + 8).coerceIn(0, 100), vm.uiState.value.sponsorTrustScore)

        val crisisAfter = vm.uiState.value.activeCrisis!!
        assertTrue(crisisAfter.prevented)
        assertEquals(3, crisisAfter.stage)

        // Even when rematch week plays out, Act 2 MUST NOT fire because prevented == true
        val weekDiff = (crisisAfter.rematchWeek - vm.uiState.value.currentWeek + 2).coerceAtLeast(1)
        repeat(weekDiff) {
            advanceWeekClearingUnrelatedModals(vm)
        }
        assertEquals(3, vm.uiState.value.activeCrisis?.stage)

        // Offseason Stage 3 reform: Zero-Tolerance Bylaws adds rule & cuts future odds by 80%
        val trustBeforeRule = vm.uiState.value.sponsorTrustScore
        val outcome3 = vm.resolveRetaliationCrisisChoice(RetaliationCrisisChoiceId.ACT3_ZERO_TOLERANCE_BYLAWS)
        assertTrue(outcome3.success)
        assertEquals(-9, outcome3.fanSentimentDelta) // -6 * 1.5
        assertEquals(10, outcome3.sponsorTrustDelta)
        assertEquals((trustBeforeRule + 10).coerceIn(0, 100), vm.uiState.value.sponsorTrustScore)
        assertTrue(
            vm.uiState.value.ruleBook.rules.any {
                it.name == RetaliationCrisisEngine.ZERO_TOLERANCE_RULE_TITLE && it.isEnacted
            }
        )
        assertEquals(0.20, vm.uiState.value.retaliationCrisisState.futureRetaliationOddsMultiplier, 0.001)
        assertNull(vm.uiState.value.activeCrisis)
    }

    @Test
    fun minorFineTriggersRematchBrawlWithBoxScoreNoteTvHypeCareerSuspensionAndSafetyCzar() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Commish Test",
                leagueName = "Gridiron Football Alliance",
                sportType = SportType.FOOTBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
            )
        )

        repeat(5) {
            if (vm.uiState.value.retaliationCrisisState.activeCrisis == null) {
                advanceWeekClearingUnrelatedModals(vm)
            }
        }
        if (vm.uiState.value.retaliationCrisisState.activeCrisis == null) {
            assertTrue(vm.triggerRetaliationPowderKegNow(forceTrigger = true).triggered)
        }

        val initialCrisis = vm.uiState.value.activeCrisis!!
        val unionBefore = vm.uiState.value.unionAgreement.unionSatisfaction
        val outcome1 = vm.resolveRetaliationCrisisChoice(RetaliationCrisisChoiceId.ACT1_MINOR_FINE)
        assertTrue(outcome1.success)
        assertEquals(9, outcome1.fanSentimentDelta) // +6 * 1.5 in Football
        assertEquals(5, outcome1.unionHappinessDelta)
        assertEquals((unionBefore + 5).coerceIn(0, 100), vm.uiState.value.unionAgreement.unionSatisfaction)
        assertFalse(vm.uiState.value.activeCrisis!!.prevented)

        // Verify rematch slot got +15 hypeBonus
        val slotPlan = vm.uiState.value.seasonScheduleState.activeSeasonSchedule
        val targetTeams = setOf(initialCrisis.aggressorTeamId, initialCrisis.injuredTeamId)
        val hypedSlot = slotPlan?.slots?.firstOrNull {
            it.week == initialCrisis.rematchWeek && setOf(it.homeTeamId, it.awayTeamId) == targetTeams
        }
        if (hypedSlot != null) {
            assertTrue(hypedSlot.hypeBonus >= 15)
        }

        // Advance up to and through rematch week; ensure Stage 2 brawl fires automatically
        var safety = 0
        while (vm.uiState.value.activeCrisis?.stage == 1 && safety < 14) {
            advanceWeekClearingUnrelatedModals(vm)
            safety++
        }
        val stage2Crisis = vm.uiState.value.activeCrisis!!
        assertEquals(2, stage2Crisis.stage)
        assertEquals(RetaliationCrisisEngine.BRAWL_BOX_SCORE_NOTE, stage2Crisis.brawlBoxScoreNote)
        assertTrue(stage2Crisis.tvHypeBoostApplied)

        val rematchMatch = vm.uiState.value.currentSeasonPlayedMatches.firstOrNull {
            it.id == stage2Crisis.rematchGameId ||
                (it.week == stage2Crisis.rematchWeek && setOf(it.homeTeamId, it.awayTeamId) == targetTeams)
        }
        assertNotNull(rematchMatch)
        assertEquals(RetaliationCrisisEngine.BRAWL_BOX_SCORE_NOTE, rematchMatch?.boxScore?.brawlIncidentNote)

        // Render BoxScoreModal to verify UI shows brawl banner cleanly
        composeTestRule.setContent {
            MyApplicationTheme {
                BoxScoreModal(
                    match = rematchMatch!!,
                    boxScore = rematchMatch.boxScore!!,
                    onPlayerClick = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("banner_box_score_brawl")
            .assertIsDisplayed()

        // Act 2 Choice A: Indefinite Rest-of-Season Suspension + $2M Fine -> Career Suspension logged
        val cashBefore = vm.uiState.value.cashReservesMillions
        val outcome2 = vm.resolveRetaliationCrisisChoice(RetaliationCrisisChoiceId.ACT2_INDEFINITE_BAN)
        assertTrue(outcome2.success)
        assertEquals(12, outcome2.fanSentimentDelta) // +8 * 1.5
        assertEquals(15, outcome2.sponsorTrustDelta)
        assertEquals(-15, outcome2.unionHappinessDelta)
        assertEquals(cashBefore + 2L, vm.uiState.value.cashReservesMillions)
        val enforcerProfile = vm.uiState.value.playerCareers[stage2Crisis.enforcerPlayerId]
        assertTrue(enforcerProfile?.milestones?.any { it.type == MilestoneType.SUSPENSION } == true)
        assertEquals(3, vm.uiState.value.activeCrisis?.stage)

        // Act 3 Choice B: Independent Safety Czar -> -$4M cash, neutral fan/union, -60% odds
        val cashBeforeCzar = vm.uiState.value.cashReservesMillions
        val outcome3 = vm.resolveRetaliationCrisisChoice(RetaliationCrisisChoiceId.ACT3_INDEPENDENT_SAFETY_CZAR)
        assertTrue(outcome3.success)
        assertEquals(0, outcome3.fanSentimentDelta)
        assertEquals(0, outcome3.unionHappinessDelta)
        assertEquals(-4L, outcome3.cashDeltaMillions)
        assertEquals(cashBeforeCzar - 4L, vm.uiState.value.cashReservesMillions)
        assertEquals(0.40, vm.uiState.value.retaliationCrisisState.futureRetaliationOddsMultiplier, 0.001)
        assertNull(vm.uiState.value.activeCrisis)
    }

    @Test
    fun standardFightingBanInAct2TriggersSponsorMoralityWarningAndUiModalRenders() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val franchises = InitialLeagueData.getInitialFranchises()
        val stateAfterTrigger = RetaliationCrisisEngine.evaluateMidSeasonTrigger(
            state = com.example.model.RetaliationCrisisState(),
            franchises = franchises,
            rivalries = emptyList(),
            scheduleState = com.example.model.SeasonScheduleState(),
            sportType = SportType.BASKETBALL,
            seasonYear = 2026,
            week = 6,
            regularSeasonWeeks = 18,
            forceTrigger = true
        )
        assertTrue(stateAfterTrigger.triggered)
        val crisisStage2 = stateAfterTrigger.updatedState.activeCrisis!!.copy(
            stage = 2,
            prevented = false,
            brawlBoxScoreNote = RetaliationCrisisEngine.BRAWL_BOX_SCORE_NOTE
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                RetaliationPowderKegModal(
                    crisis = crisisStage2,
                    cashReservesMillions = 100L,
                    onSelectChoice = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("retaliation_crisis_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_retaliation_act2_indefinite_ban")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_retaliation_act2_standard_ban")
            .performScrollTo()
            .assertIsDisplayed()

        val resolution = RetaliationCrisisEngine.resolveChoice(
            state = stateAfterTrigger.updatedState.copy(activeCrisis = crisisStage2),
            choice = RetaliationCrisisChoiceId.ACT2_STANDARD_BAN,
            franchises = stateAfterTrigger.updatedFranchises,
            ruleBook = com.example.model.LeagueRuleBook(),
            unionAgreement = com.example.model.LaborUnionAgreement(),
            sponsorsState = com.example.model.LeagueSponsorsState(),
            scheduleState = com.example.model.SeasonScheduleState(),
            currentWeekMatches = emptyList(),
            careers = emptyMap(),
            seasonYear = 2026,
            week = 9,
            leagueName = "Apex Premier League"
        )
        assertTrue(resolution.success)
        assertEquals(-18, resolution.fanSentimentDelta) // 1.0x in Basketball
        assertEquals(-15, resolution.sponsorTrustDelta)
        assertTrue(resolution.updatedState.sponsorMoralityWarningTriggered)
        assertTrue(
            resolution.updatedSponsorsState.allActiveContracts().all { !it.moralityWarningReason.isNullOrBlank() } ||
                resolution.updatedSponsorsState.lastSummary.contains("Morality Warning", ignoreCase = true)
        )
    }

    private fun advanceWeekClearingUnrelatedModals(vm: LeagueViewModel) {
        vm.uiState.value.activeDilemma?.let {
            vm.resolveDilemma(0)
        }
        if (vm.uiState.value.seasonScheduleState.activeFlexDemand != null) {
            vm.resolveNetworkFlexDemand(approve = false, simulateWeekAfter = false)
        }
        if (vm.uiState.value.endorsementCrisis.isModalActive) {
            when (vm.uiState.value.endorsementCrisis.activeStage) {
                1 -> vm.resolveEndorsementCrisisChoice(com.example.model.EndorsementCrisisPath.FINE_AND_WARN)
                2 -> vm.resolveEndorsementCrisisChoice(com.example.model.EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN)
                else -> vm.resolveEndorsementCrisisChoice(com.example.model.EndorsementCrisisPath.SUPERSTAR_ROYALTY_POOL)
            }
        }
        if (vm.uiState.value.rsnCrisis.isModalActive) {
            when (vm.uiState.value.rsnCrisis.activeStage) {
                1 -> vm.resolveRsnCrisisChoice(com.example.model.RsnCrisisPath.REFUSE_AID)
                2 -> vm.resolveRsnCrisisChoice(com.example.model.RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP)
                else -> vm.resolveRsnCrisisChoice(com.example.model.RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING)
            }
        }
        vm.uiState.value.crisisDirectorState.activeArc?.let { arc ->
            val choice = com.example.model.CrisisDirectorChoiceId.entries.firstOrNull {
                it.arcType == arc.arcType && it.stageNumber == arc.currentStage
            }
            if (choice != null) vm.resolveCrisisDirectorChoice(choice)
        }
        vm.uiState.value.extendedNettingCrisisState.activeCrisis?.let { netCrisis ->
            when (netCrisis.stage) {
                1 -> vm.resolveExtendedNettingCrisisChoice(com.example.model.ExtendedNettingCrisisChoiceId.ACT1_SAFETY_ADVISORY_MEDICAL_FUND)
                2 -> vm.resolveExtendedNettingCrisisChoice(com.example.model.ExtendedNettingCrisisChoiceId.ACT2_KEEP_NETTING_OPTIONAL)
                else -> vm.resolveExtendedNettingCrisisChoice(com.example.model.ExtendedNettingCrisisChoiceId.ACT3_LIABILITY_WAIVERS_WARNINGS)
            }
        }
        if (vm.uiState.value.receivershipState.activeTakeoverCrisis != null) {
            vm.assumeLeagueReceivership()
        }
        if (vm.uiState.value.receivershipState.activeBlockbusterVeto != null) {
            vm.resolveBlockbusterVeto(com.example.model.BlockbusterVetoChoice.APPROVE_TRADE)
        }
        if (vm.uiState.value.receivershipState.activeSaleAuction != null) {
            vm.resolveFranchiseSaleAuction(com.example.model.FranchiseSaleBuyerType.entries.first())
        }
        if (vm.uiState.value.receivershipState.activeTribunal != null) {
            vm.resolveOwnerNoConfidenceTribunal(com.example.model.TribunalResolutionChoice.SURVIVE_VOTE)
        }
        vm.advanceWeek()
    }
}
