package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.LeagueRepository
import com.example.model.LeagueSponsorSlotType
import com.example.model.SponsorNegotiationTacticId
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SponsorNegotiationFoldedTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun selectingSponsorBidTriggersMinigameAllowsAlteringBidAndPersistsNegotiatedContract() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LeagueRepository(context)
        repo.clearPrefsSync()

        val vm = LeagueViewModel(context as Application)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        vm.openLeagueSponsorsScreen(true)

        val initialCash = vm.uiState.value.cashReservesMillions
        val initialIntegrity = vm.uiState.value.leagueIntegrityScore

        composeTestRule.setContent {
            MyApplicationTheme {
                MainAppContent(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Open Apparel sponsorship auction (6 competing partner bids)
        composeTestRule.onNodeWithTag("sponsor_slot_card_apparel").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("modal_league_sponsor_offers").assertIsDisplayed()
        assertNull(vm.uiState.value.leagueSponsors.activeOfferSession?.activeNegotiation)

        // Selecting a bid triggers the Partner Negotiation Minigame immediately
        composeTestRule.onNodeWithTag("list_league_sponsor_offers")
            .performScrollToNode(hasTestTag("card_league_sponsor_offer_1"))
        composeTestRule.onNodeWithTag("card_league_sponsor_offer_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sponsor_bid_negotiation_minigame").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sponsor_executive_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reputation_impact_card").assertIsDisplayed()

        val openingNeg = vm.uiState.value.leagueSponsors.activeOfferSession?.activeNegotiation
        assertNotNull("Selecting a bid must populate activeNegotiation", openingNeg)
        val openingAnnual = openingNeg!!.originalAnnualPayoutMillions
        val openingTerm = openingNeg.originalTermYears
        val openingUpfront = openingNeg.baseUpfrontBonusMillions

        // Alter term length (+1Y if under max, otherwise -1Y) & upfront bonus (+$3M) + apply tactic via UI
        if (openingTerm < 5) {
            composeTestRule.onNodeWithTag("btn_sponsor_term_plus").performScrollTo().performClick()
        } else {
            composeTestRule.onNodeWithTag("btn_sponsor_term_minus").performScrollTo().performClick()
        }
        composeTestRule.onNodeWithTag("btn_sponsor_bonus_plus").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_tactic_jersey_crest").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val alteredNeg = vm.uiState.value.leagueSponsors.activeOfferSession?.activeNegotiation!!
        assertTrue(
            "Altered term (${alteredNeg.negotiatedTermYears}) must differ from opening ($openingTerm)",
            alteredNeg.negotiatedTermYears != openingTerm
        )
        assertTrue(
            "Altered upfront (${alteredNeg.negotiatedUpfrontBonusMillions}) must exceed opening ($openingUpfront)",
            alteredNeg.negotiatedUpfrontBonusMillions > openingUpfront
        )
        assertTrue(
            "Altered annual payout (${alteredNeg.negotiatedAnnualPayoutMillions}) should reflect tactic/term change from opening ($openingAnnual)",
            alteredNeg.negotiatedAnnualPayoutMillions != openingAnnual
        )
        assertTrue(
            SponsorNegotiationTacticId.JERSEY_CREST_EXCLUSIVITY in alteredNeg.appliedTactics
        )

        // Sign the altered deal
        composeTestRule.onNodeWithTag("btn_sign_league_sponsor").performClick()
        composeTestRule.waitForIdle()

        val signed = vm.uiState.value.leagueSponsors.apparel
        assertNotNull("Apparel contract must be signed", signed)
        assertEquals(alteredNeg.partnerName, signed!!.name)
        assertEquals(alteredNeg.negotiatedAnnualPayoutMillions, signed.payout)
        assertEquals(alteredNeg.negotiatedTermYears, signed.yearsLeft)
        assertEquals(alteredNeg.negotiatedUpfrontBonusMillions, signed.upfrontBonusMillions)
        assertEquals(alteredNeg.netReputationDelta, signed.reputationImpact)
        assertTrue(
            signed.appliedTacticsSummary.contains(SponsorNegotiationTacticId.JERSEY_CREST_EXCLUSIVITY.title)
        )

        // Verify treasury & league integrity updated from negotiated terms
        assertEquals(
            initialCash + alteredNeg.negotiatedUpfrontBonusMillions,
            vm.uiState.value.cashReservesMillions
        )
        assertEquals(
            (initialIntegrity + alteredNeg.netReputationDelta).coerceIn(20, 100),
            vm.uiState.value.leagueIntegrityScore
        )

        // Verify persistence through repository
        val persisted = repo.loadLeagueSponsorsState()?.apparel
        assertNotNull(persisted)
        assertEquals(signed.payout, persisted!!.payout)
        assertEquals(signed.yearsLeft, persisted.yearsLeft)
        assertEquals(signed.upfrontBonusMillions, persisted.upfrontBonusMillions)
        assertEquals(signed.reputationImpact, persisted.reputationImpact)
        assertEquals(signed.appliedTacticsSummary, persisted.appliedTacticsSummary)
    }

    @Test
    fun backNavigationClearsActiveNegotiationAndEsgTacticRestoresPatienceAndIntegrity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LeagueRepository(context).clearPrefsSync()

        val vm = LeagueViewModel(context as Application)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        vm.openLeagueSponsorsScreen(true)

        composeTestRule.setContent {
            MyApplicationTheme {
                MainAppContent(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        // Open Betting slot & tap top-tier bid (index 5)
        vm.openLeagueSponsorSlotOffers(LeagueSponsorSlotType.BETTING)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("list_league_sponsor_offers")
            .performScrollToNode(hasTestTag("card_league_sponsor_offer_5"))
        composeTestRule.onNodeWithTag("card_league_sponsor_offer_5").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("sponsor_bid_negotiation_minigame").assertIsDisplayed()
        val firstPartnerName = vm.uiState.value.leagueSponsors.activeOfferSession?.activeNegotiation?.partnerName
        assertNotNull(firstPartnerName)

        // Press Back inside minigame to return to the 6 competing bids
        composeTestRule.onNodeWithTag("btn_back_to_sponsor_bids").performClick()
        composeTestRule.waitForIdle()

        assertNull(vm.uiState.value.leagueSponsors.activeOfferSession?.activeNegotiation)
        composeTestRule.onNodeWithTag("list_league_sponsor_offers").assertIsDisplayed()

        // Select bid 0 instead, push upfront bonus high to lower patience, then apply ESG pledge
        composeTestRule.onNodeWithTag("list_league_sponsor_offers")
            .performScrollToNode(hasTestTag("card_league_sponsor_offer_0"))
        composeTestRule.onNodeWithTag("card_league_sponsor_offer_0").performClick()
        composeTestRule.waitForIdle()

        val initialRep = vm.uiState.value.leagueSponsors.activeOfferSession!!.activeNegotiation!!.netReputationDelta
        vm.updateLeagueSponsorNegotiationTerms(termYears = 2, upfrontBonusMillions = 54L)
        composeTestRule.waitForIdle()

        val stressedPatience = vm.uiState.value.leagueSponsors.activeOfferSession!!.activeNegotiation!!.patienceRating
        composeTestRule.onNodeWithTag("btn_tactic_esg_pledge").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val recovered = vm.uiState.value.leagueSponsors.activeOfferSession!!.activeNegotiation!!
        assertTrue("ESG pledge must restore patience ($stressedPatience -> ${recovered.patienceRating})", recovered.patienceRating > stressedPatience)
        assertTrue("ESG pledge must boost reputation (${initialRep} -> ${recovered.netReputationDelta})", recovered.netReputationDelta > initialRep)
    }

    @Test
    fun financesTabCardAndLegacyNavigationRouteIntoUnifiedSponsorsPortfolio() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LeagueRepository(context).clearPrefsSync()

        val vm = LeagueViewModel(context as Application)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // Verify legacy boardroom entrypoint now routes into unified League Sponsors screen
        vm.openCorporateSponsorNegotiations(true)
        assertTrue(vm.uiState.value.showLeagueSponsorsScreen)
        assertFalse(vm.uiState.value.showSponsorshipNegotiationsScreen)
        vm.openLeagueSponsorsScreen(false)

        composeTestRule.setContent {
            MyApplicationTheme {
                MainAppContent(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_tab_finances").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tab_commercial_deals").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("finances_screen_content")
            .performScrollToNode(hasTestTag("btn_finances_open_league_sponsors"))
        composeTestRule.onNodeWithTag("btn_finances_open_league_sponsors").performClick()
        composeTestRule.waitForIdle()

        assertTrue(vm.uiState.value.showLeagueSponsorsScreen)
        assertFalse(vm.uiState.value.showSponsorshipNegotiationsScreen)
        composeTestRule.onNodeWithTag("league_sponsors_screen").assertIsDisplayed()
    }
}
