package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.ActiveExtendedNettingCrisis
import com.example.model.BroadcastContract
import com.example.model.BroadcastPlatform
import com.example.model.CommissionerArchetype
import com.example.model.ExtendedNettingCrisisChoiceId
import com.example.model.ExtendedNettingCrisisEngine
import com.example.model.ExtendedNettingCrisisState
import com.example.model.GameBroadcastSlot
import com.example.model.GameMatch
import com.example.model.LaborUnionAgreement
import com.example.model.LeagueRuleBook
import com.example.model.LeagueSimulationEngine
import com.example.model.NewGameSetupConfig
import com.example.model.OffSeasonSession
import com.example.model.OffSeasonStep
import com.example.model.PlayerMakeup
import com.example.model.SeasonPhase
import com.example.model.SportType
import com.example.model.StartingEra
import com.example.model.calculateFinancialStatement
import com.example.ui.components.ExtendedStadiumNettingModal
import com.example.ui.screens.OffSeasonSummitScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel
import kotlin.random.Random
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
class ExtendedStadiumNettingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FixedSequenceRandom(private val ints: List<Int>) : Random() {
        private var idx = 0
        override fun nextBits(bitCount: Int): Int = nextInt(1 shl bitCount)
        override fun nextInt(until: Int): Int {
            val value = ints.getOrElse(idx) { ints.lastOrNull() ?: 0 }
            idx++
            return value.coerceIn(0, (until - 1).coerceAtLeast(0))
        }
    }

    @Test
    fun sportDynamicHazardAdaptsToBaseballHockeyFootballAndBasketball() {
        assertEquals("110-mph foul ball", ExtendedNettingCrisisEngine.hazardPhrase(SportType.BASEBALL))
        assertEquals("slapshot puck over the glass", ExtendedNettingCrisisEngine.hazardPhrase(SportType.HOCKEY))
        assertEquals("sideline collision", ExtendedNettingCrisisEngine.hazardPhrase(SportType.FOOTBALL))
        assertEquals("sideline collision", ExtendedNettingCrisisEngine.hazardPhrase(SportType.BASKETBALL))

        val baseballFranchises = InitialLeagueData.getInitialFranchises(SportType.BASEBALL)
        val hockeyFranchises = InitialLeagueData.getInitialFranchises(SportType.HOCKEY)
        val footballFranchises = InitialLeagueData.getInitialFranchises(SportType.FOOTBALL)
        val broadcast = BroadcastContract(
            id = "nat_tv",
            partnerName = "Apex Sports Network",
            platform = BroadcastPlatform.LINEAR_CABLE,
            annualPayoutMillions = 120L,
            yearsRemaining = 4,
            reachMultiplier = 1.0
        )

        val baseballEval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = ExtendedNettingCrisisState(),
            franchises = baseballFranchises,
            weekMatches = emptyList(),
            activeBroadcast = broadcast,
            sportType = SportType.BASEBALL,
            seasonYear = 2026,
            week = 6,
            forceTrigger = true
        )
        assertTrue(baseballEval.triggeredStage1)
        assertEquals("110-mph foul ball", baseballEval.updatedState.activeCrisis?.hazardText)
        assertTrue(baseballEval.updatedState.activeCrisis!!.incidentNarrative.contains("110-mph foul ball"))

        val hockeyEval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = ExtendedNettingCrisisState(),
            franchises = hockeyFranchises,
            weekMatches = emptyList(),
            activeBroadcast = broadcast,
            sportType = SportType.HOCKEY,
            seasonYear = 2026,
            week = 6,
            forceTrigger = true
        )
        assertEquals("slapshot puck over the glass", hockeyEval.updatedState.activeCrisis?.hazardText)
        assertTrue(hockeyEval.updatedState.activeCrisis!!.incidentNarrative.contains("slapshot puck over the glass"))

        val footballEval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = ExtendedNettingCrisisState(),
            franchises = footballFranchises,
            weekMatches = emptyList(),
            activeBroadcast = broadcast,
            sportType = SportType.FOOTBALL,
            seasonYear = 2026,
            week = 6,
            forceTrigger = true
        )
        assertEquals("sideline collision", footballEval.updatedState.activeCrisis?.hazardText)
        assertTrue(footballEval.updatedState.activeCrisis!!.incidentNarrative.contains("sideline collision"))
    }

    @Test
    fun midSeasonTriggerRespectsWeeks4To12NationalBroadcastAndStage2WakesUpTwoWeeksLater() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASEBALL)
        val broadcast = InitialLeagueData.getInitialBroadcastDeals().first()
        val primeMatch = GameMatch(
            id = "prime_w7",
            week = 7,
            homeTeamId = franchises[2].id,
            awayTeamId = franchises[3].id,
            broadcastSlot = GameBroadcastSlot.PRIME_TIME,
            isPlayed = true,
            homeScore = 5,
            awayScore = 4
        )
        val regionalMatch = GameMatch(
            id = "reg_w7",
            week = 7,
            homeTeamId = franchises[0].id,
            awayTeamId = franchises[1].id,
            broadcastSlot = GameBroadcastSlot.REGIONAL,
            isPlayed = true,
            homeScore = 3,
            awayScore = 2
        )

        // Outside Weeks 4..12 must not trigger automatically
        val tooEarlyEval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = ExtendedNettingCrisisState(),
            franchises = franchises,
            weekMatches = listOf(regionalMatch, primeMatch),
            activeBroadcast = broadcast,
            sportType = SportType.BASEBALL,
            seasonYear = 2026,
            week = 3,
            random = FixedSequenceRandom(listOf(0)),
            forceTrigger = false
        )
        assertFalse(tooEarlyEval.triggeredStage1)
        assertNull(tooEarlyEval.updatedState.activeCrisis)

        // Week 7 with lucky roll triggers Stage 1 using the PRIME_TIME national broadcast game
        val triggerEval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = ExtendedNettingCrisisState(),
            franchises = franchises,
            weekMatches = listOf(regionalMatch, primeMatch),
            activeBroadcast = broadcast,
            sportType = SportType.BASEBALL,
            seasonYear = 2026,
            week = 7,
            random = FixedSequenceRandom(listOf(0)),
            forceTrigger = false
        )
        assertTrue(triggerEval.triggeredStage1)
        val stage1Crisis = triggerEval.updatedState.activeCrisis!!
        assertEquals(ExtendedNettingCrisisEngine.EVENT_ID, stage1Crisis.id)
        assertEquals(1, stage1Crisis.stage)
        assertEquals(franchises[2].id, stage1Crisis.victimTeamId)
        assertTrue(stage1Crisis.broadcastMatchupTitle.contains(franchises[3].teamFullName))
        assertTrue(stage1Crisis.shouldPresentModalNow)

        // Resolving Act 1 queues Stage 2 for triggerWeek + 2 (Week 9)
        val act1Outcome = ExtendedNettingCrisisEngine.resolveChoice(
            state = triggerEval.updatedState,
            choice = ExtendedNettingCrisisChoiceId.ACT1_SAFETY_ADVISORY_MEDICAL_FUND,
            franchises = franchises,
            ruleBook = LeagueRuleBook(),
            unionAgreement = LaborUnionAgreement(),
            currentWeek = 7
        )
        assertTrue(act1Outcome.success)
        assertEquals(2, act1Outcome.updatedState.activeCrisis?.stage)
        assertEquals(9, act1Outcome.updatedState.activeCrisis?.stage2DueWeek)
        assertTrue(act1Outcome.updatedState.activeCrisis!!.isAwaitingAct2Delay)
        assertFalse(act1Outcome.updatedState.activeCrisis!!.shouldPresentModalNow)

        // Week 8: still awaiting delay
        val week8Eval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = act1Outcome.updatedState,
            franchises = franchises,
            weekMatches = emptyList(),
            activeBroadcast = broadcast,
            sportType = SportType.BASEBALL,
            seasonYear = 2026,
            week = 8
        )
        assertFalse(week8Eval.activatedStage2)
        assertFalse(week8Eval.updatedState.activeCrisis!!.shouldPresentModalNow)

        // Week 9: two weeks later -> Stage 2 awakens!
        val week9Eval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = week8Eval.updatedState,
            franchises = franchises,
            weekMatches = emptyList(),
            activeBroadcast = broadcast,
            sportType = SportType.BASEBALL,
            seasonYear = 2026,
            week = 9
        )
        assertTrue(week9Eval.activatedStage2)
        assertFalse(week9Eval.updatedState.activeCrisis!!.isAwaitingAct2Delay)
        assertTrue(week9Eval.updatedState.activeCrisis!!.shouldPresentModalNow)
    }

    @Test
    fun act1ChoicesApplyExpectedCashUnionSentimentAndSponsorTrustDeltas() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Safety Lead",
                leagueName = "Diamond Classic League",
                sportType = SportType.BASEBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
            )
        )

        val trig = vm.triggerExtendedStadiumNettingNow(forceTrigger = true)
        assertTrue(trig.triggeredStage1)
        assertEquals(ExtendedNettingCrisisEngine.EVENT_ID, vm.uiState.value.activeCrisis?.id)
        assertEquals(1, vm.uiState.value.activeCrisis?.stage)
        assertEquals("110-mph foul ball", vm.uiState.value.activeCrisis?.hazardText)

        val cashBefore = vm.uiState.value.cashReservesMillions
        val unionBefore = vm.uiState.value.unionAgreement.unionSatisfaction
        val trustBefore = vm.uiState.value.sponsorTrustScore
        val act1Fund = vm.resolveExtendedNettingCrisisChoice(
            ExtendedNettingCrisisChoiceId.ACT1_SAFETY_ADVISORY_MEDICAL_FUND
        )
        assertTrue(act1Fund.success)
        assertEquals(-3L, act1Fund.cashDeltaMillions)
        assertEquals(10, act1Fund.unionHappinessDelta)
        assertEquals(8, act1Fund.fanSentimentDelta)
        assertEquals(8, act1Fund.sponsorTrustDelta)
        assertEquals(cashBefore - 3L, vm.uiState.value.cashReservesMillions)
        assertEquals((unionBefore + 10).coerceIn(0, 100), vm.uiState.value.unionAgreement.unionSatisfaction)
        assertEquals((trustBefore + 8).coerceIn(0, 100), vm.uiState.value.sponsorTrustScore)
        assertEquals(2, vm.uiState.value.activeCrisis?.stage)

        // Verify Act 1 Unavoidable Risk alternative directly on engine
        val franchises = InitialLeagueData.getInitialFranchises(SportType.HOCKEY)
        val stage1Hockey = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = ExtendedNettingCrisisState(),
            franchises = franchises,
            weekMatches = emptyList(),
            activeBroadcast = InitialLeagueData.getInitialBroadcastDeals().first(),
            sportType = SportType.HOCKEY,
            seasonYear = 2026,
            week = 6,
            forceTrigger = true
        ).updatedState
        val act1Risk = ExtendedNettingCrisisEngine.resolveChoice(
            state = stage1Hockey,
            choice = ExtendedNettingCrisisChoiceId.ACT1_UNAVOIDABLE_FRONT_ROW_RISK,
            franchises = franchises,
            ruleBook = LeagueRuleBook(),
            unionAgreement = LaborUnionAgreement(),
            currentWeek = 6
        )
        assertTrue(act1Risk.success)
        assertEquals(0L, act1Risk.cashDeltaMillions)
        assertEquals(-15, act1Risk.fanSentimentDelta)
        assertEquals(-12, act1Risk.sponsorTrustDelta)
        assertEquals(-8, act1Risk.unionHappinessDelta)
        assertEquals(2, act1Risk.updatedState.activeCrisis?.stage)
    }

    @Test
    fun act2MandateOwnersAndSubsidizeApplyApprovalsAndAdvanceToStage3() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Retrofit Boss",
                leagueName = "Ice Velocity League",
                sportType = SportType.HOCKEY,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.INTEGRITY_TRADITIONALIST
            )
        )

        vm.triggerExtendedStadiumNettingNow(forceTrigger = true)
        vm.resolveExtendedNettingCrisisChoice(ExtendedNettingCrisisChoiceId.ACT1_SAFETY_ADVISORY_MEDICAL_FUND)

        val trustBefore = vm.uiState.value.sponsorTrustScore
        val unionBefore = vm.uiState.value.unionAgreement.unionSatisfaction
        val smallBefore = vm.uiState.value.smallMarketApproval
        val bigBefore = vm.uiState.value.bigMarketApproval
        val cashBefore = vm.uiState.value.cashReservesMillions

        val mandateOutcome = vm.resolveExtendedNettingCrisisChoice(
            ExtendedNettingCrisisChoiceId.ACT2_MANDATE_OWNERS_PAY
        )
        assertTrue(mandateOutcome.success)
        assertEquals(0L, mandateOutcome.cashDeltaMillions)
        assertEquals(12, mandateOutcome.sponsorTrustDelta)
        assertEquals(10, mandateOutcome.unionHappinessDelta)
        assertEquals(-12, mandateOutcome.smallMarketApprovalDelta)
        assertEquals(-6, mandateOutcome.bigMarketApprovalDelta)
        assertEquals(cashBefore, vm.uiState.value.cashReservesMillions)
        assertEquals((trustBefore + 12).coerceIn(0, 100), vm.uiState.value.sponsorTrustScore)
        assertEquals((unionBefore + 10).coerceIn(0, 100), vm.uiState.value.unionAgreement.unionSatisfaction)
        assertTrue(vm.uiState.value.smallMarketApproval < smallBefore)
        assertTrue(vm.uiState.value.bigMarketApproval <= bigBefore)
        assertEquals(3, vm.uiState.value.activeCrisis?.stage)

        // Verify Act 2 Subsidize 100% from Reserves (-$15M, +8 small/big, +12 sponsorTrust)
        val franchises = InitialLeagueData.getInitialFranchises(SportType.HOCKEY)
        val stage2State = ExtendedNettingCrisisState(
            activeCrisis = ActiveExtendedNettingCrisis(stage = 2, sportType = SportType.HOCKEY)
        )
        val subOutcome = ExtendedNettingCrisisEngine.resolveChoice(
            state = stage2State,
            choice = ExtendedNettingCrisisChoiceId.ACT2_SUBSIDIZE_FROM_RESERVES,
            franchises = franchises,
            ruleBook = LeagueRuleBook(),
            unionAgreement = LaborUnionAgreement(),
            currentWeek = 8
        )
        assertTrue(subOutcome.success)
        assertEquals(-15L, subOutcome.cashDeltaMillions)
        assertEquals(8, subOutcome.smallMarketApprovalDelta)
        assertEquals(8, subOutcome.bigMarketApprovalDelta)
        assertEquals(12, subOutcome.sponsorTrustDelta)
        assertEquals(3, subOutcome.updatedState.activeCrisis?.stage)
    }

    @Test
    fun act2KeepNettingOptionalArms35PercentRepeatScandalRiskAndCanRetrigger() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Hands Off Commish",
                leagueName = "Gridiron Pro League",
                sportType = SportType.FOOTBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
            )
        )

        vm.triggerExtendedStadiumNettingNow(forceTrigger = true)
        vm.resolveExtendedNettingCrisisChoice(ExtendedNettingCrisisChoiceId.ACT1_UNAVOIDABLE_FRONT_ROW_RISK)

        val cashBefore = vm.uiState.value.cashReservesMillions
        val smallBefore = vm.uiState.value.smallMarketApproval
        val bigBefore = vm.uiState.value.bigMarketApproval
        val optOutcome = vm.resolveExtendedNettingCrisisChoice(
            ExtendedNettingCrisisChoiceId.ACT2_KEEP_NETTING_OPTIONAL
        )
        assertTrue(optOutcome.success)
        assertEquals(0L, optOutcome.cashDeltaMillions)
        assertEquals(-10, optOutcome.fanSentimentDelta)
        assertEquals(0, optOutcome.smallMarketApprovalDelta)
        assertEquals(0, optOutcome.bigMarketApprovalDelta)
        assertEquals(cashBefore, vm.uiState.value.cashReservesMillions)
        assertEquals(smallBefore, vm.uiState.value.smallMarketApproval)
        assertEquals(bigBefore, vm.uiState.value.bigMarketApproval)
        assertNull(vm.uiState.value.activeCrisis)
        assertTrue(vm.uiState.value.extendedNettingCrisisState.repeatScandalArmed)
        assertEquals(35, vm.uiState.value.extendedNettingCrisisState.repeatScandalChancePct)
        assertEquals(0.35, vm.uiState.value.extendedNettingCrisisState.repeatScandalProbability, 0.0001)

        // Roll >= 35 skips repeat scandal; roll < 35 triggers repeat scandal later in save
        val broadcast = InitialLeagueData.getInitialBroadcastDeals().first()
        val missEval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = vm.uiState.value.extendedNettingCrisisState,
            franchises = vm.uiState.value.franchises,
            weekMatches = emptyList(),
            activeBroadcast = broadcast,
            sportType = SportType.FOOTBALL,
            seasonYear = vm.uiState.value.currentYear + 1,
            week = 6,
            random = FixedSequenceRandom(listOf(35)),
            forceTrigger = false
        )
        assertFalse(missEval.triggeredStage1)
        assertTrue(missEval.updatedState.repeatScandalArmed)

        val repeatEval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = missEval.updatedState,
            franchises = vm.uiState.value.franchises,
            weekMatches = emptyList(),
            activeBroadcast = broadcast,
            sportType = SportType.FOOTBALL,
            seasonYear = vm.uiState.value.currentYear + 1,
            week = 7,
            random = FixedSequenceRandom(listOf(12)),
            forceTrigger = false
        )
        assertTrue(repeatEval.triggeredStage1)
        assertTrue(repeatEval.updatedState.activeCrisis!!.isRepeatScandal)
        assertEquals(1, repeatEval.updatedState.repeatScandalCount)
    }

    @Test
    fun act3MandatoryNettingEnactsRuleCutsLuxuryBoxRevenueBy3PercentAndEliminatesCrises() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Safety Architect",
                leagueName = "Apex Hoops Association",
                sportType = SportType.BASKETBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.INTEGRITY_TRADITIONALIST
            )
        )

        vm.triggerExtendedStadiumNettingNow(forceTrigger = true)
        vm.resolveExtendedNettingCrisisChoice(ExtendedNettingCrisisChoiceId.ACT1_SAFETY_ADVISORY_MEDICAL_FUND)
        vm.resolveExtendedNettingCrisisChoice(ExtendedNettingCrisisChoiceId.ACT2_SUBSIDIZE_FROM_RESERVES)
        assertEquals(3, vm.uiState.value.activeCrisis?.stage)

        val trustBefore = vm.uiState.value.sponsorTrustScore
        val franchisesWithSuites = vm.uiState.value.franchises.mapIndexed { idx, team ->
            if (idx == 0) team.copy(facilities = team.facilities.copy(luxurySuitesTier = 5)) else team
        }
        val broadcast = vm.uiState.value.activeBroadcast
        val baseTeamStmt = franchisesWithSuites.first().calculateFinancialStatement(
            activeBroadcast = broadcast,
            totalTeams = franchisesWithSuites.size,
            luxuryBoxRevenueMultiplier = 1.0
        )

        val act3Mandate = vm.resolveExtendedNettingCrisisChoice(
            ExtendedNettingCrisisChoiceId.ACT3_MANDATORY_INVISIBLE_MESH
        )
        assertTrue(act3Mandate.success)
        assertEquals(10, act3Mandate.sponsorTrustDelta)
        assertEquals(0.97, act3Mandate.luxuryBoxRevenueMultiplier, 0.0001)
        assertEquals((trustBefore + 10).coerceIn(0, 100), vm.uiState.value.sponsorTrustScore)
        assertNull(vm.uiState.value.activeCrisis)
        assertTrue(vm.uiState.value.extendedNettingCrisisState.spectatorInjuryEliminated)
        assertTrue(vm.uiState.value.extendedNettingCrisisState.mandatoryNettingRuleEnacted)
        assertFalse(vm.uiState.value.extendedNettingCrisisState.repeatScandalArmed)
        assertEquals(1, vm.uiState.value.extendedNettingCrisisState.resolvedArcCount)
        assertTrue(
            vm.uiState.value.ruleBook.rules.any {
                it.id == ExtendedNettingCrisisEngine.MANDATORY_NETTING_RULE_ID &&
                    it.name == ExtendedNettingCrisisEngine.MANDATORY_NETTING_RULE_TITLE &&
                    it.isEnacted
            }
        )

        // Future spectator-injury triggers are permanently eliminated even if forced
        val blockedFuture = vm.triggerExtendedStadiumNettingNow(forceTrigger = true)
        assertFalse(blockedFuture.triggeredStage1)
        assertNull(vm.uiState.value.activeCrisis)

        // Verify -3% luxury box revenue multiplier on franchise statement & league projection
        val enactedMultiplier = ExtendedNettingCrisisEngine.luxuryBoxRevenueMultiplier(vm.uiState.value.ruleBook)
        assertEquals(0.97, enactedMultiplier, 0.0001)
        val reducedTeamStmt = franchisesWithSuites.first().calculateFinancialStatement(
            activeBroadcast = broadcast,
            totalTeams = franchisesWithSuites.size,
            luxuryBoxRevenueMultiplier = enactedMultiplier
        )
        assertTrue(reducedTeamStmt.luxurySuiteRevenueMillions < baseTeamStmt.luxurySuiteRevenueMillions)
        val expectedLuxury = Math.round((baseTeamStmt.luxurySuiteRevenueMillions * 0.97) * 10.0) / 10.0
        assertEquals(expectedLuxury, reducedTeamStmt.luxurySuiteRevenueMillions, 0.15)

        val capBaseline = LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = franchisesWithSuites,
            activeBroadcast = broadcast,
            unionAgreement = vm.uiState.value.unionAgreement,
            luxuryBoxRevenueMultiplier = 1.0
        )
        val capReduced = LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = franchisesWithSuites,
            activeBroadcast = broadcast,
            unionAgreement = vm.uiState.value.unionAgreement,
            luxuryBoxRevenueMultiplier = enactedMultiplier
        )
        assertTrue(capReduced.annualLeagueRevenueMillions <= capBaseline.annualLeagueRevenueMillions)

        // Verify Act 3 Liability Waivers keeps 100% luxury box revenue & applies -8 sponsorTrust
        val waiverInput = ExtendedNettingCrisisState(
            activeCrisis = ActiveExtendedNettingCrisis(stage = 3, sportType = SportType.BASKETBALL)
        )
        val waiverOutcome = ExtendedNettingCrisisEngine.resolveChoice(
            state = waiverInput,
            choice = ExtendedNettingCrisisChoiceId.ACT3_LIABILITY_WAIVERS_WARNINGS,
            franchises = franchisesWithSuites,
            ruleBook = LeagueRuleBook(),
            unionAgreement = LaborUnionAgreement()
        )
        assertTrue(waiverOutcome.success)
        assertEquals(-8, waiverOutcome.sponsorTrustDelta)
        assertEquals(1.0, waiverOutcome.luxuryBoxRevenueMultiplier, 0.0001)
        assertFalse(waiverOutcome.updatedState.spectatorInjuryEliminated)
        assertNull(waiverOutcome.updatedState.activeCrisis)
    }

    @Test
    fun extendedNettingStatePersistsThroughRepositoryAndRendersModalAndOffseasonPanel() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val repo = LeagueRepository(context)
        runBlocking { repo.resetLeague() }

        val activeStage2 = ActiveExtendedNettingCrisis(
            stage = 2,
            sportType = SportType.BASEBALL,
            hazardText = "110-mph foul ball",
            broadcastMatchupTitle = "Boston Anchors at New York Titans",
            broadcastNetworkName = "Apex National TV",
            victimTeamId = "ny_titans",
            victimTeamName = "New York Titans",
            victimCityName = "New York",
            triggerYear = 2028,
            triggerWeek = 6,
            stage2DueWeek = 8,
            isAwaitingAct2Delay = false,
            fundedMedicalAdvisoryAct1 = true
        )
        val persisted = ExtendedNettingCrisisState(
            activeCrisis = activeStage2,
            spectatorInjuryEliminated = false,
            mandatoryNettingRuleEnacted = false,
            repeatScandalArmed = true,
            repeatScandalChancePct = 35,
            lastIncidentYear = 2028,
            lastIncidentWeek = 6,
            triggeredSeasonYears = setOf(2028),
            resolvedArcCount = 1,
            repeatScandalCount = 1,
            lastSummary = "Act 2 owner pushback in New York"
        )
        repo.saveExtendedNettingCrisisState(persisted)
        val loaded = repo.loadExtendedNettingCrisisState()
        assertNotNull(loaded)
        assertEquals(2, loaded!!.activeCrisis?.stage)
        assertEquals(SportType.BASEBALL, loaded.activeCrisis?.sportType)
        assertEquals("110-mph foul ball", loaded.activeCrisis?.hazardText)
        assertTrue(loaded.repeatScandalArmed)
        assertEquals(35, loaded.repeatScandalChancePct)

        // Render bottom-sheet ExtendedStadiumNettingModal (Stage 2: 3 choices)
        composeTestRule.setContent {
            MyApplicationTheme {
                ExtendedStadiumNettingModal(
                    crisis = loaded.activeCrisis!!,
                    cashReservesMillions = 85L,
                    onSelectChoice = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("extended_netting_crisis_modal").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("110-mph foul ball", substring = true).onFirst().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_netting_act2_mandate_owners").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_netting_act2_subsidize").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_netting_act2_optional").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun offseasonRulesCommitteeRendersStage3ExtendedNettingStandardsPanel() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        val stage3Crisis = ActiveExtendedNettingCrisis(
            stage = 3,
            sportType = SportType.HOCKEY,
            hazardText = ExtendedNettingCrisisEngine.hazardPhrase(SportType.HOCKEY),
            isAwaitingOffseason = false
        )
        val uiState = LeagueUiState(
            seasonPhase = SeasonPhase.OFF_SEASON,
            currentYear = 2028,
            sportType = SportType.HOCKEY,
            franchises = InitialLeagueData.getInitialFranchises(SportType.HOCKEY),
            cities = InitialLeagueData.getDefaultCities(),
            activeOffSeasonSession = OffSeasonSession(
                year = 2028,
                currentStep = OffSeasonStep.RULES_COMMITTEE,
                isCompleted = false
            ),
            extendedNettingCrisisState = ExtendedNettingCrisisState(activeCrisis = stage3Crisis)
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
        composeTestRule.onNodeWithTag("panel_offseason_extended_netting_standards").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_offseason_extended_netting_mandatory").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_offseason_extended_netting_waivers").performScrollTo().assertIsDisplayed()
    }
}
