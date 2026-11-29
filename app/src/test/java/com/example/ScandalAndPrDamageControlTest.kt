package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.BroadcastContract
import com.example.model.BroadcastDealsState
import com.example.model.BroadcastPlatform
import com.example.model.LaborUnionAgreement
import com.example.model.LeagueScandalEngine
import com.example.model.LeagueScandalInterventionChoice
import com.example.model.LeagueSimulationEngine
import com.example.model.LeagueSponsorContract
import com.example.model.LeagueSponsorPerkType
import com.example.model.LeagueSponsorSlotType
import com.example.model.LeagueSponsorsState
import com.example.model.PrDamageActionType
import com.example.model.PrDamageControlEngine
import com.example.model.PrDamageControlState
import com.example.model.SponsorScandalSensitivity
import com.example.model.SportType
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScandalAndPrDamageControlTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun randomLeagueScandalImpactsSponsorStabilityAndInterveningRestoresWhileStonewallPenalizes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LeagueRepository(context).clearPrefsSync()
        val vm = LeagueViewModel(context as Application)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // Sign a high-sensitivity Betting sponsor + moderate Beverage sponsor
        vm.openLeagueSponsorSlotOffers(LeagueSponsorSlotType.BETTING)
        val highBetting = vm.uiState.value.leagueSponsors.activeOfferSession!!.offers
            .last { it.scandalSensitivity.isHigh }
        assertTrue(vm.signLeagueSponsorOffer(highBetting.id).success)

        vm.openLeagueSponsorSlotOffers(LeagueSponsorSlotType.BEVERAGE)
        val modBev = vm.uiState.value.leagueSponsors.activeOfferSession!!.offers
            .first { it.scandalSensitivity == SponsorScandalSensitivity.MODERATE }
        assertTrue(vm.signLeagueSponsorOffer(modBev.id).success)

        val preBettingStability = vm.uiState.value.leagueSponsors.betting!!.stabilityScore
        val preBevStability = vm.uiState.value.leagueSponsors.beverage!!.stabilityScore

        // Trigger a random League Scandal incident
        val incident = vm.triggerRandomLeagueScandalNow(Random(17))
        assertNotNull(incident)
        assertNotNull(vm.uiState.value.leagueSponsors.activeLeagueScandal)
        assertEquals(2, vm.uiState.value.leagueSponsors.activeLeagueScandal!!.weeksUntilPenalty)

        val rattledBetting = vm.uiState.value.leagueSponsors.betting!!
        val rattledBev = vm.uiState.value.leagueSponsors.beverage!!
        assertTrue("Betting stability must drop after league scandal", rattledBetting.stabilityScore < preBettingStability)
        assertTrue("Beverage stability must drop after league scandal", rattledBev.stabilityScore < preBevStability)
        assertTrue("High-sensitivity sponsor must receive morality warning", rattledBetting.hasMoralityWarning)

        // Path A: Commissioner intervenes via Independent Audit & Sanctions -> clears incident & restores stability
        val preCash = vm.uiState.value.cashReservesMillions
        val interveneOutcome = vm.resolveLeagueScandalIncident(LeagueScandalInterventionChoice.AUDIT_AND_SANCTIONS)
        assertTrue(interveneOutcome.success)
        assertFalse(interveneOutcome.penaltyApplied)
        assertNull(vm.uiState.value.leagueSponsors.activeLeagueScandal)
        assertEquals(preCash - LeagueScandalInterventionChoice.AUDIT_AND_SANCTIONS.cashCostMillions, vm.uiState.value.cashReservesMillions)
        assertTrue(vm.uiState.value.leagueSponsors.betting!!.stabilityScore > rattledBetting.stabilityScore)
        assertFalse(vm.uiState.value.leagueSponsors.betting!!.hasMoralityWarning)

        // Path B: Trigger another scandal and decline intervention -> immediate payout penalty
        val secondIncident = vm.triggerRandomLeagueScandalNow(Random(99))
        assertNotNull(secondIncident)
        val payoutBeforeStonewall = vm.uiState.value.leagueSponsors.betting!!.payout
        val stonewallOutcome = vm.resolveLeagueScandalIncident(LeagueScandalInterventionChoice.STONEWALL_IGNORE)
        assertTrue(stonewallOutcome.success)
        assertTrue(stonewallOutcome.penaltyApplied)
        assertNull(vm.uiState.value.leagueSponsors.activeLeagueScandal)

        val postStonewallBetting = vm.uiState.value.leagueSponsors.betting
        assertTrue(
            "Stonewalling must either cut sponsor payout or trigger pullout",
            postStonewallBetting == null || postStonewallBetting.payout < payoutBeforeStonewall
        )

        // Path C: Countdown tick expires after 2 unaddressed weeks in engine
        val sponsorsWithWarning = LeagueSponsorsState(
            apparel = LeagueSponsorContract(
                id = "c_app",
                slotType = LeagueSponsorSlotType.APPAREL,
                name = "ApexStride",
                payout = 30L,
                yearsLeft = 2,
                perkType = LeagueSponsorPerkType.MERCH_BOOST,
                scandalSensitivity = SponsorScandalSensitivity.HIGH
            )
        )
        val (scandalState, _) = LeagueScandalEngine.generateRandomLeagueScandal(
            sponsorsState = sponsorsWithWarning,
            franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL),
            sportType = SportType.BASKETBALL,
            seasonYear = 2026,
            week = 4,
            random = Random(3)
        )
        val tick1 = LeagueScandalEngine.tickScandalCountdownOnAdvanceWeek(scandalState, 2026, 5)!!
        assertFalse(tick1.penaltyApplied)
        assertEquals(1, tick1.updatedSponsorsState.activeLeagueScandal!!.weeksUntilPenalty)

        val tick2 = LeagueScandalEngine.tickScandalCountdownOnAdvanceWeek(tick1.updatedSponsorsState, 2026, 6)!!
        assertTrue("Second unaddressed week must trigger sponsor penalty", tick2.penaltyApplied)
        assertNull(tick2.updatedSponsorsState.activeLeagueScandal)
        assertTrue(tick2.updatedSponsorsState.apparel!!.payout < 30L)
    }

    @Test
    fun allFivePrActionsApplyExactModifiersStadiumPenaltyDiminishingReturnsAndSponsorRuleBlock() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LeagueRepository(context)
        repo.clearPrefsSync()
        val vm = LeagueViewModel(context as Application)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val initialOwners = vm.uiState.value.ownerApprovalRating
        val initialCash = vm.uiState.value.cashReservesMillions
        val initialMorale = vm.uiState.value.franchises.first().fanMorale

        // 1) Cap Ticket & Concession Prices: +14 Fan Sentiment, -10 Owner Approval, -20% stadium revenue this season
        val capOutcome = vm.executePrDamageControlAction(PrDamageActionType.CAP_TICKET_CONCESSION_PRICES)
        assertTrue(capOutcome.success)
        assertEquals(14, capOutcome.sentimentGainApplied)
        assertEquals(-10, capOutcome.ownerApprovalDelta)
        assertEquals((initialOwners - 10).coerceIn(0, 100), vm.uiState.value.ownerApprovalRating)
        assertTrue(vm.uiState.value.prDamageControlState.ticketConcessionCapActiveThisSeason)
        assertEquals((initialMorale + 14).coerceIn(0, 100), vm.uiState.value.franchises.first().fanMorale)

        // Verify -20% stadium revenue impact in LeagueSimulationEngine
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val broadcast = BroadcastContract("bc_pr", "Apex TV", BroadcastPlatform.HYBRID_SYNDICATE, 80L, 3, 1.0)
        val union = LaborUnionAgreement()
        val normalRev = LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = franchises,
            activeBroadcast = broadcast,
            unionAgreement = union,
            broadcastDeals = BroadcastDealsState(),
            ticketConcessionCapActive = false
        )
        val cappedRev = LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = franchises,
            activeBroadcast = broadcast,
            unionAgreement = union,
            broadcastDeals = BroadcastDealsState(),
            ticketConcessionCapActive = true
        )
        assertTrue(
            "Ticket & concession cap must reduce annual league revenue by ~20% of stadium share",
            cappedRev.annualLeagueRevenueMillions < normalRev.annualLeagueRevenueMillions
        )

        // 2) Free Broadcast Weekend: +8 Fan Sentiment, -$5M League Cash
        val freeBcOutcome = vm.executePrDamageControlAction(PrDamageActionType.FREE_BROADCAST_WEEKEND)
        assertTrue(freeBcOutcome.success)
        assertEquals(8, freeBcOutcome.sentimentGainApplied)
        assertEquals(-5L, freeBcOutcome.cashDeltaMillions)
        assertEquals(initialCash - 5L, vm.uiState.value.cashReservesMillions)

        // 3) Publicly Blame Owners: +7 Fan Sentiment, -15 Owner Approval
        val ownersBeforeBlame = vm.uiState.value.ownerApprovalRating
        val blameOutcome = vm.executePrDamageControlAction(PrDamageActionType.PUBLICLY_BLAME_OWNERS)
        assertTrue(blameOutcome.success)
        assertEquals(7, blameOutcome.sentimentGainApplied)
        assertEquals(-15, blameOutcome.ownerApprovalDelta)
        assertEquals((ownersBeforeBlame - 15).coerceIn(0, 100), vm.uiState.value.ownerApprovalRating)

        // 4) Charity & Youth Tour: +4 Fan Sentiment, -$2M League Cash, clears sponsor morality warnings
        vm.openLeagueSponsorSlotOffers(LeagueSponsorSlotType.TECH)
        val techHighOffer = vm.uiState.value.leagueSponsors.activeOfferSession!!.offers
            .last { it.scandalSensitivity.isHigh }
        assertTrue(vm.signLeagueSponsorOffer(techHighOffer.id).success)
        assertNotNull(vm.triggerRandomLeagueScandalNow(Random(5)))
        assertTrue(vm.uiState.value.leagueSponsors.tech!!.hasMoralityWarning)

        val cashBeforeCharity = vm.uiState.value.cashReservesMillions
        val charityOutcome = vm.executePrDamageControlAction(PrDamageActionType.CHARITY_AND_YOUTH_TOUR)
        assertTrue(charityOutcome.success)
        assertEquals(4, charityOutcome.sentimentGainApplied)
        assertEquals(-2L, charityOutcome.cashDeltaMillions)
        assertEquals(cashBeforeCharity - 2L, vm.uiState.value.cashReservesMillions)
        assertTrue(charityOutcome.clearedMoralityWarningsCount >= 1)
        assertFalse(vm.uiState.value.leagueSponsors.tech!!.hasMoralityWarning)
        assertNull(vm.uiState.value.leagueSponsors.activeLeagueScandal)

        // 5) Emergency Apology Press Conference: blocked when Fan Sentiment >= 25
        val highSentimentApology = vm.executePrDamageControlAction(PrDamageActionType.EMERGENCY_APOLOGY_PRESS_CONFERENCE)
        assertFalse("Emergency Apology must be blocked when Fan Sentiment >= 25", highSentimentApology.success)

        // Verify Emergency Apology succeeds once when Fan Sentiment < 25, grants +8, and blocks sponsor rules for 1 year
        val emergencyEngineOutcome = PrDamageControlEngine.executeAction(
            prState = PrDamageControlState(),
            sponsorsState = vm.uiState.value.leagueSponsors,
            actionType = PrDamageActionType.EMERGENCY_APOLOGY_PRESS_CONFERENCE,
            currentFanSentiment = 20,
            cashReservesMillions = 50L,
            currentYear = vm.uiState.value.currentYear,
            currentWeek = vm.uiState.value.currentWeek
        )
        assertTrue(emergencyEngineOutcome.success)
        assertEquals(8, emergencyEngineOutcome.sentimentGainApplied)
        assertTrue(emergencyEngineOutcome.updatedPrState.emergencyApologyUsedThisSeason)
        assertTrue(emergencyEngineOutcome.updatedPrState.isSponsorRulePassingBlocked(vm.uiState.value.currentYear))

        // Second Emergency Apology same season must be rejected
        val secondSameSeason = PrDamageControlEngine.executeAction(
            prState = emergencyEngineOutcome.updatedPrState.advanceTurn(),
            sponsorsState = vm.uiState.value.leagueSponsors,
            actionType = PrDamageActionType.EMERGENCY_APOLOGY_PRESS_CONFERENCE,
            currentFanSentiment = 18,
            cashReservesMillions = 50L,
            currentYear = vm.uiState.value.currentYear,
            currentWeek = vm.uiState.value.currentWeek + 1
        )
        assertFalse("Emergency Apology must be once per season", secondSameSeason.success)

        // Diminishing returns when same PR action used twice within 3 turns
        val firstFreeBc = PrDamageControlEngine.executeAction(
            prState = PrDamageControlState(),
            sponsorsState = LeagueSponsorsState(),
            actionType = PrDamageActionType.FREE_BROADCAST_WEEKEND,
            currentFanSentiment = 60,
            cashReservesMillions = 50L,
            currentYear = 2026,
            currentWeek = 1
        )
        assertTrue(firstFreeBc.success)
        assertFalse(firstFreeBc.wasDiminished)
        assertEquals(8, firstFreeBc.sentimentGainApplied)

        // Advance 1 turn (cooldown clears, still within 3-turn diminishing window)
        val oneTurnLaterState = firstFreeBc.updatedPrState.advanceTurn()
        val repeatedWithinThreeTurns = PrDamageControlEngine.executeAction(
            prState = oneTurnLaterState,
            sponsorsState = LeagueSponsorsState(),
            actionType = PrDamageActionType.FREE_BROADCAST_WEEKEND,
            currentFanSentiment = 65,
            cashReservesMillions = 45L,
            currentYear = 2026,
            currentWeek = 2
        )
        assertTrue(repeatedWithinThreeTurns.success)
        assertTrue("Repeat within 3 turns must apply diminishing returns", repeatedWithinThreeTurns.wasDiminished)
        assertEquals(4, repeatedWithinThreeTurns.sentimentGainApplied)

        // Verify rule blocking inside ViewModel.voteOnSponsorRuleDemand when Emergency Apology is active
        val ruleDemand = techHighOffer.ruleDemand
        assertNotNull(ruleDemand)
        val blockedState = PrDamageControlEngine.executeAction(
            prState = PrDamageControlState(),
            sponsorsState = vm.uiState.value.leagueSponsors,
            actionType = PrDamageActionType.EMERGENCY_APOLOGY_PRESS_CONFERENCE,
            currentFanSentiment = 22,
            cashReservesMillions = 50L,
            currentYear = vm.uiState.value.currentYear,
            currentWeek = vm.uiState.value.currentWeek
        )
        assertTrue(blockedState.success)
        // Lower ViewModel sentiment indirectly isn't needed if we set prState via repo or test via Fan Sentiment < 25
        // Test through repository round-trip + full ViewModel reload so emergency apology state is live in ViewModel
        repo.savePrDamageControlState(blockedState.updatedPrState)
        val vmReloaded = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(vmReloaded.uiState.value.prDamageControlState.isSponsorRulePassingBlocked(vmReloaded.uiState.value.currentYear))
        val blockedVote = vmReloaded.voteOnSponsorRuleDemand(ruleDemand!!.ruleId, approve = true)
        assertFalse("Passing new sponsor rules must be blocked for 1 year after Emergency Apology", blockedVote.success)
        assertFalse(blockedVote.passed)
    }

    @Test
    fun fanSentimentMeterOpensPrDamageControlModalAndDeploysAction() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LeagueRepository(context).clearPrefsSync()
        val vm = LeagueViewModel(context as Application)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.setContent {
            MyApplicationTheme {
                MainAppContent(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Scroll home dashboard until Fan Sentiment meter's PR Control button is visible & tap it
        composeTestRule.onNodeWithTag("home_screen_content")
            .performScrollToNode(hasTestTag("dashboard_metric_fan_sentiment"))
        composeTestRule.onNodeWithTag("btn_open_pr_damage_control")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("modal_pr_damage_control").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pr_action_card_CAP_TICKET_CONCESSION_PRICES").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pr_actions_list")
            .performScrollToNode(hasTestTag("pr_action_card_FREE_BROADCAST_WEEKEND"))
        composeTestRule.onNodeWithTag("pr_action_card_FREE_BROADCAST_WEEKEND").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_pr_action_FREE_BROADCAST_WEEKEND")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        // Cooldown makes Free Broadcast Weekend disabled immediately until next turn
        composeTestRule.onNodeWithTag("btn_pr_action_FREE_BROADCAST_WEEKEND").assertIsNotEnabled()

        // Scroll down to Emergency Apology Press Conference (disabled because initial sentiment >= 25)
        composeTestRule.onNodeWithTag("pr_actions_list")
            .performScrollToNode(hasTestTag("pr_action_card_EMERGENCY_APOLOGY_PRESS_CONFERENCE"))
        composeTestRule.onNodeWithTag("btn_pr_action_EMERGENCY_APOLOGY_PRESS_CONFERENCE")
            .performScrollTo()
            .assertIsNotEnabled()

        composeTestRule.onNodeWithTag("btn_close_pr_damage_control").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("modal_pr_damage_control").assertDoesNotExist()
    }
}
