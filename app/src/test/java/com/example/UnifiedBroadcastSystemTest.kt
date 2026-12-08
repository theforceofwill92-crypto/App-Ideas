package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.model.BroadcastBiddingEngine
import com.example.model.BroadcastDealSlotType
import com.example.ui.screens.BroadcastNegotiationsScreen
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
class UnifiedBroadcastSystemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun signingBroadcastDealStopsWarRoomAndBackgroundBiddingUntilReopened() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)

        val leadOfferId = vm.uiState.value.broadcastBiddingSession.offers.first().id
        val signed = vm.acceptBroadcastOffer(leadOfferId)
        assertTrue(signed)

        val lockedState = vm.uiState.value
        assertTrue(lockedState.broadcastBiddingSession.isBiddingStopped)
        assertNotNull(lockedState.broadcastBiddingSession.biddingStoppedReason)

        // Running round bidding while active deal locks desk must be a no-op
        val roundBefore = lockedState.broadcastBiddingSession.biddingRound
        val payoutBefore = lockedState.broadcastBiddingSession.offers.first().annualPayoutMillions
        val afterBlockedRound = vm.runBroadcastBiddingRound()
        assertEquals(roundBefore, afterBlockedRound.biddingRound)
        assertEquals(payoutBefore, afterBlockedRound.offers.first().annualPayoutMillions)

        // Automatic week % 3 == 0 background bidding guard returns false while deals cover portfolio
        assertFalse(
            BroadcastBiddingEngine.shouldRunAutomaticBackgroundBidding(
                session = lockedState.broadcastBiddingSession,
                activeBroadcast = lockedState.activeBroadcast,
                broadcastDeals = lockedState.broadcastDeals
            )
        )

        // Advance to Week 3 via simulation — periodic rival bids must NOT increment while locked
        val periodicBefore = lockedState.broadcastBiddingSession.periodicBidsReceivedCount
        vm.advanceWeek()
        vm.advanceWeek()
        vm.advanceWeek()
        assertEquals(periodicBefore, vm.uiState.value.broadcastBiddingSession.periodicBidsReceivedCount)

        // Expiring a portfolio slot unlocks bidding cleanly and focuses the 3-bid slot auction
        vm.expireBroadcastDealSlotForAuction(BroadcastDealSlotType.CABLE_PACKAGE)
        val reopened = vm.uiState.value
        assertNull(reopened.broadcastDeals.cablePackage)
        assertFalse(reopened.broadcastBiddingSession.isBiddingStopped)
        assertEquals(BroadcastDealSlotType.CABLE_PACKAGE, reopened.broadcastBiddingSession.focusedSlotType)
        assertEquals(3, reopened.broadcastDeals.activeAuctionSession?.offers?.size)
        assertEquals(3, reopened.broadcastDeals.activeAuctionSession?.biddingSession?.offers?.size)
    }

    @Test
    fun slotAuctionSupportsRoundBiddingAndTermSlidersBeforeSigning() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)

        vm.expireBroadcastDealSlotForAuction(BroadcastDealSlotType.STREAMING_EXCLUSIVE)
        val initialAuction = vm.uiState.value.broadcastDeals.activeAuctionSession!!
        val initialBidding = initialAuction.biddingSession!!
        val offerId = initialBidding.offers.first().id
        val baseAnnual = initialBidding.offers.first().annualPayoutMillions

        vm.runSlotAuctionBiddingRound()
        val round2Session = vm.uiState.value.broadcastDeals.activeAuctionSession!!.biddingSession!!
        assertEquals(2, round2Session.biddingRound)
        assertTrue(round2Session.offers.first().annualPayoutMillions >= baseAnnual)

        vm.updateSlotAuctionOfferStructure(
            offerId = offerId,
            termYears = 6,
            lumpSumBonusMillions = 30L,
            annualPayoutMillions = round2Session.offers.first().annualPayoutMillions + 5L,
            currentPatience = 75,
            executiveNote = "Extended to 6 years with +$30M upfront.",
            markCountered = true
        )

        val cashBefore = vm.uiState.value.cashReservesMillions
        assertTrue(vm.signMediaRightsAuctionOffer(offerId))
        val after = vm.uiState.value
        assertEquals(6, after.broadcastDeals.streamingExclusive?.yearsRemaining)
        assertEquals(cashBefore + 30L, after.cashReservesMillions)
        assertTrue(after.broadcastBiddingSession.isBiddingStopped)
    }

    @Test
    fun warRoomDisplaysPortfolioSlotsAndStopsBiddingWhenDealActive() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)

        composeTestRule.setContent {
            val uiState by vm.uiState.collectAsState()
            MyApplicationTheme {
                BroadcastNegotiationsScreen(uiState = uiState, viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("broadcast_portfolio_slot_selector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("slot_pill_flagshipNetwork").assertIsDisplayed()

        // Selecting an active portfolio slot inside War Room shows DEAL ACTIVE • BIDDING STOPPED and disables controls
        composeTestRule.onNodeWithTag("slot_pill_streamingExclusive").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("banner_bidding_stopped_active_deal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_run_bidding_round").assertIsNotEnabled()

        // Opt out right from War Room -> unlocks 3-bid slot bidding inline!
        composeTestRule.onNodeWithTag("btn_unlock_slot_bidding")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(3, vm.uiState.value.broadcastDeals.activeAuctionSession?.offers?.size)
        composeTestRule.onNodeWithTag("btn_run_bidding_round")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(2, vm.uiState.value.broadcastDeals.activeAuctionSession?.biddingSession?.biddingRound)
    }
}
