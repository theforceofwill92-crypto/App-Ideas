package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.BroadcastArchetype
import com.example.model.BroadcastContract
import com.example.model.BroadcastDealSlotType
import com.example.model.BroadcastDealsEngine
import com.example.model.BroadcastDealsState
import com.example.model.BroadcastPlatform
import com.example.model.BroadcastSlotDeal
import com.example.model.LaborUnionAgreement
import com.example.model.LeagueSimulationEngine
import com.example.model.PlayoffStreamCrashChoice
import com.example.model.SportType
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.assertEquals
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
class BroadcastDealsSystemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun threeBroadcastSlotsAddToLeagueRevenueRaiseSalaryCapAndApplyOffseasonSentimentAndAppGrowth() {
        val initial = BroadcastDealsEngine.createInitialDealsState(2026)
        assertNotNull(initial.flagshipNetwork)
        assertNotNull(initial.cablePackage)
        assertNotNull(initial.streamingExclusive)
        assertEquals(3, initial.activeCount)
        // Flagship 36 + Cable 54 + Streaming 74 = 164M, Sentiment: +5 - 2 - 6 = -3
        assertEquals(164L, initial.totalAnnualPayoutMillions)
        assertEquals(-3, initial.combinedFanSentimentModifier)

        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val broadcast = BroadcastContract("bc_base", "Base TV", BroadcastPlatform.HYBRID_SYNDICATE, 100L, 4, 1.0)
        val union = LaborUnionAgreement(salaryCapMillions = 120L, luxuryTaxThresholdMillions = 148L)

        val baseline = LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = franchises,
            activeBroadcast = broadcast,
            unionAgreement = union,
            broadcastDeals = BroadcastDealsState()
        )
        val withThreeDeals = LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = franchises,
            activeBroadcast = broadcast,
            unionAgreement = union,
            broadcastDeals = initial
        )
        assertEquals(164L, withThreeDeals.totalBroadcastDealsRevenueMillions)
        assertEquals(
            baseline.annualLeagueRevenueMillions + 164L,
            withThreeDeals.annualLeagueRevenueMillions
        )
        assertTrue(
            "3-slot broadcast deals must raise next season's Salary Cap (${baseline.nextSalaryCapMillions} -> ${withThreeDeals.nextSalaryCapMillions})",
            withThreeDeals.nextSalaryCapMillions > baseline.nextSalaryCapMillions
        )

        // Verify League-Owned App compounds +20% per season, combined sentiment modifier is returned,
        // and 1-year Streaming Exclusive expires and opens Media Rights Auction automatically
        val withLeagueAppState = BroadcastDealsState(
            flagshipNetwork = BroadcastSlotDeal(
                id = "d1",
                slotType = BroadcastDealSlotType.FLAGSHIP_NETWORK,
                partnerName = "NPB",
                archetype = BroadcastArchetype.OVER_THE_AIR_NETWORK,
                annualPayoutMillions = 38L,
                yearsRemaining = 2
            ),
            cablePackage = BroadcastSlotDeal(
                id = "d2",
                slotType = BroadcastDealSlotType.CABLE_PACKAGE,
                partnerName = "Apex Pass Direct",
                archetype = BroadcastArchetype.LEAGUE_OWNED_APP,
                annualPayoutMillions = 20L,
                yearsRemaining = 4
            ),
            streamingExclusive = BroadcastSlotDeal(
                id = "d3",
                slotType = BroadcastDealSlotType.STREAMING_EXCLUSIVE,
                partnerName = "OmniStream Prime",
                archetype = BroadcastArchetype.TECH_STREAMER,
                annualPayoutMillions = 80L,
                yearsRemaining = 1
            )
        )
        // Combined modifier: +5 (OTA) +8 (League App) -6 (Streamer) = +7
        assertEquals(7, withLeagueAppState.combinedFanSentimentModifier)

        val offseason = BroadcastDealsEngine.advanceOffseasonDeals(
            state = withLeagueAppState,
            nextYear = 2027,
            random = Random(12)
        )
        assertEquals(7, offseason.appliedFanSentimentModifier)
        assertEquals(listOf(BroadcastDealSlotType.STREAMING_EXCLUSIVE), offseason.expiredSlots)
        assertNull("Expired streamingExclusive slot becomes null until auction deal signed", offseason.updatedState.streamingExclusive)
        assertEquals(
            "League-Owned App payout must grow +20% per season (20 -> 24)",
            24L,
            offseason.updatedState.cablePackage!!.annualPayoutMillions
        )
        assertNotNull("Expiration must automatically open Media Rights Auction", offseason.updatedState.activeAuctionSession)
        assertEquals(BroadcastDealSlotType.STREAMING_EXCLUSIVE, offseason.updatedState.activeAuctionSession!!.slotType)
        assertEquals(3, offseason.updatedState.activeAuctionSession!!.offers.size)
        assertTrue(offseason.updatedState.activeAuctionSession!!.triggeredByExpiration)

        // Verify repository persistence round-trip
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LeagueRepository(context)
        repo.clearPrefsSync()
        repo.saveBroadcastDealsState(offseason.updatedState)
        val reloaded = repo.loadBroadcastDealsState()
        assertNotNull(reloaded)
        assertEquals(24L, reloaded!!.cablePackage!!.annualPayoutMillions)
        assertEquals(BroadcastDealSlotType.STREAMING_EXCLUSIVE, reloaded.activeAuctionSession!!.slotType)
    }

    @Test
    fun playoffStreamCrashTriggersWithStreamingExclusiveAndResolvesCleanly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LeagueRepository(context).clearPrefsSync()
        val vm = LeagueViewModel(context as Application)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // Find a deterministic seed that produces nextInt(100) < 15
        val hitSeed = (0..500).first { seed -> Random(seed).nextInt(100) < BroadcastDealsEngine.STREAM_CRASH_CHANCE_PCT }
        val missSeed = (0..500).first { seed -> Random(seed).nextInt(100) >= BroadcastDealsEngine.STREAM_CRASH_CHANCE_PCT }

        val preMorale = vm.uiState.value.franchises.first().fanMorale
        val crash = vm.evaluatePlayoffStreamCrash(roundName = "Conference Finals", random = Random(hitSeed))
        assertNotNull("Seed hitting <15% with active streamingExclusive must trigger Playoff Stream Crash", crash)
        assertNotNull(vm.uiState.value.broadcastDeals.activeStreamCrashEvent)
        assertEquals((preMorale - 6).coerceIn(0, 100), vm.uiState.value.franchises.first().fanMorale)

        // Resolve with Fan Rebates & Simulcast (-$4M Cash, +4 Sentiment)
        val cashBefore = vm.uiState.value.cashReservesMillions
        val moraleDuringCrash = vm.uiState.value.franchises.first().fanMorale
        val resolution = vm.resolvePlayoffStreamCrash(PlayoffStreamCrashChoice.FAN_REBATES_SIMULCAST)
        assertTrue(resolution.success)
        assertNull(vm.uiState.value.broadcastDeals.activeStreamCrashEvent)
        assertEquals(cashBefore - 4L, vm.uiState.value.cashReservesMillions)
        assertEquals((moraleDuringCrash + 4).coerceIn(0, 100), vm.uiState.value.franchises.first().fanMorale)

        // Check miss seed + no-streamingExclusive guard in engine
        val noStreamState = BroadcastDealsState(streamingExclusive = null)
        val (_, neverCrash) = BroadcastDealsEngine.maybeTriggerPlayoffStreamCrash(
            state = noStreamState,
            seasonYear = 2028,
            roundName = "Finals",
            random = Random(hitSeed)
        )
        assertNull("Cannot crash if streamingExclusive is null", neverCrash)

        val (_, missCrash) = BroadcastDealsEngine.maybeTriggerPlayoffStreamCrash(
            state = BroadcastDealsEngine.createInitialDealsState(2028),
            seasonYear = 2028,
            roundName = "Finals",
            random = Random(missSeed)
        )
        assertNull("Roll >= 15% must not trigger Playoff Stream Crash", missCrash)
    }

    @Test
    fun financesTabTwoShowsBroadcastSlotsOpensMediaAuctionAndDisplaysMarketingBlitzButtons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LeagueRepository(context).clearPrefsSync()
        val vm = LeagueViewModel(context as Application)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // Navigate to Finances screen (tab 3)
        vm.selectTab(3)
        composeTestRule.setContent {
            MyApplicationTheme {
                MainAppContent(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Tab 2 (Broadcast & Deals)
        composeTestRule.onNodeWithTag("tab_commercial_deals").performClick()
        composeTestRule.waitForIdle()

        // Verify 3-slot Broadcast Deals overview is rendered and auction modal opens & signs
        composeTestRule.onNodeWithTag("finances_screen_content")
            .performScrollToNode(hasTestTag("broadcast_deals_slots_section"))
        composeTestRule.onNodeWithTag("broadcast_slot_card_flagshipNetwork")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("broadcast_slot_card_cablePackage")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("broadcast_slot_card_streamingExclusive")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_open_media_auction_streamingExclusive")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("modal_media_rights_auction").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_media_auction_offer_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("list_media_rights_offers")
            .performScrollToNode(hasTestTag("card_media_auction_offer_2"))
        composeTestRule.onNodeWithTag("card_media_auction_offer_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("list_media_rights_offers")
            .performScrollToNode(hasTestTag("card_media_auction_offer_1"))
        composeTestRule.onNodeWithTag("card_media_auction_offer_1")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithTag("btn_sign_media_auction_offer").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("modal_media_rights_auction").assertDoesNotExist()
        assertNotNull(vm.uiState.value.broadcastDeals.streamingExclusive)

        // Verify Fan Engagement & Marketing Blitz launch buttons are unobstructed and full-width-usable (>= 80.dp)
        composeTestRule.onNodeWithTag("finances_screen_content")
            .performScrollToNode(hasTestTag("campaign_card_mkt_youth_clinics"))
        composeTestRule.onNodeWithTag("btn_launch_mkt_youth_clinics")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertWidthIsAtLeast(80.dp)
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue(vm.uiState.value.campaigns.first { it.id == "mkt_youth_clinics" }.isActive)
    }

    @Test
    fun slotExclusiveOfferArchetypesAndDistinctPartnersAreEnforced() {
        val state = BroadcastDealsEngine.createInitialDealsState(2026)

        val expectedBySlot = mapOf(
            BroadcastDealSlotType.FLAGSHIP_NETWORK to BroadcastArchetype.OVER_THE_AIR_NETWORK,
            BroadcastDealSlotType.CABLE_PACKAGE to BroadcastArchetype.SPORTS_CABLE,
            BroadcastDealSlotType.STREAMING_EXCLUSIVE to BroadcastArchetype.TECH_STREAMER
        )

        expectedBySlot.forEach { (slotType, expectedArchetype) ->
            repeat(10) { seed ->
                val offers = BroadcastDealsEngine.generateOffersForSlot(
                    slotType = slotType,
                    seasonYear = 2027 + seed,
                    state = state,
                    random = Random(seed)
                )
                assertEquals(
                    "Slot $slotType must offer exactly 3 deals",
                    3,
                    offers.size
                )
                assertTrue(
                    "Slot $slotType must only contain $expectedArchetype offers",
                    offers.all { it.archetype == expectedArchetype && it.slotType == slotType }
                )
                assertEquals(
                    "Slot $slotType must offer 3 different partners",
                    3,
                    offers.map { it.partnerName }.distinct().size
                )
            }
        }
    }
}
