package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.example.model.CommissionerArchetype
import com.example.model.CrisisDirectorArcType
import com.example.model.DebugCrisisOption
import com.example.model.FiringConditionReason
import com.example.model.NewGameSetupConfig
import com.example.model.PlayerMakeup
import com.example.model.RivalLeagueEngine
import com.example.model.SeasonPhase
import com.example.model.SportType
import com.example.model.StartingEra
import com.example.ui.components.DebugEventTesterBottomSheet
import com.example.ui.screens.CommissionerSettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import org.json.JSONObject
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
class DebugEventTesterDrawerTest {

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
    fun allTwelveDebugCrisesLaunchStage1CleanlyWithoutColliding() {
        val vm = createFreshViewModel(SportType.HOCKEY)

        // 1. rsn_bankruptcy
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.RSN_BANKRUPTCY))
        assertEquals(1, vm.uiState.value.rsnCrisis.activeStage)

        // 2. sneaker_revolt (must seed apparel sponsor if none active)
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.SNEAKER_REVOLT))
        assertFalse(vm.uiState.value.rsnCrisis.isModalActive)
        assertEquals(1, vm.uiState.value.endorsementCrisis.activeStage)

        // 3. brawl_in_stands
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.BRAWL_IN_STANDS))
        assertFalse(vm.uiState.value.endorsementCrisis.isModalActive)
        assertEquals(CrisisDirectorArcType.BRAWL_IN_THE_STANDS, vm.uiState.value.crisisDirectorState.activeArc?.arcType)
        assertEquals(1, vm.uiState.value.crisisDirectorState.activeArc?.currentStage)

        // 4. gambling_scandal + box score inspection
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.GAMBLING_SCANDAL))
        val gamblingArc = vm.uiState.value.crisisDirectorState.activeArc
        assertNotNull(gamblingArc)
        assertEquals(CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL, gamblingArc?.arcType)
        assertNotNull(gamblingArc?.gamblingAnomaly)
        vm.inspectGamblingAnomalyBoxScore()
        assertNotNull(vm.uiState.value.selectedBoxScoreMatch)

        // 5. scorched_earth_podcast
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.SCORCHED_EARTH_PODCAST))
        assertNull(vm.uiState.value.selectedBoxScoreMatch)
        assertEquals(CrisisDirectorArcType.SCORCHED_EARTH_PODCAST, vm.uiState.value.crisisDirectorState.activeArc?.arcType)

        // 6. midnight_relocation
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.MIDNIGHT_RELOCATION))
        assertEquals(CrisisDirectorArcType.MIDNIGHT_MOVING_VANS, vm.uiState.value.crisisDirectorState.activeArc?.arcType)

        // 7. league_receivership
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.LEAGUE_RECEIVERSHIP))
        assertNull(vm.uiState.value.crisisDirectorState.activeArc)
        assertNotNull(vm.uiState.value.receivershipState.activeTakeoverCrisis)

        // 8. retaliation_powder_keg
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.RETALIATION_POWDER_KEG))
        assertNull(vm.uiState.value.receivershipState.activeTakeoverCrisis)
        assertEquals(1, vm.uiState.value.retaliationCrisisState.activeCrisis?.stage)

        // 9. championship_riots
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.CHAMPIONSHIP_RIOTS))
        assertNull(vm.uiState.value.retaliationCrisisState.activeCrisis)
        assertEquals(1, vm.uiState.value.civicRiotCrisisState.activeCrisis?.stage)

        // 10. extended_netting
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.EXTENDED_NETTING))
        assertNull(vm.uiState.value.civicRiotCrisisState.activeCrisis)
        assertEquals(1, vm.uiState.value.extendedNettingCrisisState.activeCrisis?.stage)
        assertEquals("slapshot puck over the glass", vm.uiState.value.extendedNettingCrisisState.activeCrisis?.hazardText)

        // 11. disaster_draft
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.DISASTER_DRAFT))
        assertNull(vm.uiState.value.extendedNettingCrisisState.activeCrisis)
        assertEquals(CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY, vm.uiState.value.crisisDirectorState.activeArc?.arcType)
        assertTrue(vm.uiState.value.crisisDirectorState.isSolemnMedicalProtocolActive)
        assertTrue(vm.uiState.value.crisisDirectorState.activeArc?.headline?.contains("CONTINGENCY DRAFT") == true)

        // 12. medical_emergency
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.MEDICAL_EMERGENCY))
        assertEquals(CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY, vm.uiState.value.crisisDirectorState.activeArc?.arcType)
        assertTrue(vm.uiState.value.crisisDirectorState.isSolemnMedicalProtocolActive)
        assertTrue(vm.uiState.value.crisisDirectorState.activeArc?.headline?.contains("CARDIAC EMERGENCY") == true)

        // Clear Active Crisis removes everything
        vm.clearAllActiveCrisesForDebug()
        assertNull(vm.uiState.value.crisisDirectorState.activeArc)
        assertNull(vm.uiState.value.activeCrisis)
        assertFalse(vm.uiState.value.crisisDirectorState.isSolemnMedicalProtocolActive)
    }

    @Test
    fun economyAndStateMutatorsVerifyFiringMergerProspectCrossBorderAndSeason30Retirement() {
        val vm = createFreshViewModel(SportType.BASKETBALL)

        val startingCash = vm.uiState.value.cashReservesMillions
        val boostedCash = vm.debugAddLeagueCash(100L)
        assertEquals(startingCash + 100L, boostedCash)

        // Test -$30M Bankruptcy Firing
        val bankruptcyFired = vm.debugSetCashNegativeThirtyAndTestBankruptcy()
        assertNotNull(bankruptcyFired)
        assertEquals(FiringConditionReason.LEAGUE_CASH_INSOLVENCY, bankruptcyFired?.reason)
        assertTrue(vm.uiState.value.endOfCareerState.isFired)

        // Test Set All Approval Meters to 15 -> Owner Mutiny Firing
        val mutinyFired = vm.debugSetAllApprovalMetersToFifteenAndTestMutiny()
        assertNotNull(mutinyFired)
        assertEquals(FiringConditionReason.OWNER_APPROVAL_COLLAPSE, mutinyFired?.reason)
        assertEquals(15, vm.uiState.value.ownerApprovalRating)
        assertEquals(15, vm.uiState.value.smallMarketApproval)
        assertEquals(15, vm.uiState.value.bigMarketApproval)
        assertEquals(15, vm.uiState.value.unionAgreement.unionSatisfaction)
        assertEquals(15, vm.uiState.value.sponsorTrustScore)

        // Test Spawn Active Rival League & Open 4-Outcome Merger Modal
        val spawnedRival = vm.debugSpawnActiveHighHypeRivalLeague()
        assertTrue(spawnedRival.isActive)
        assertTrue(spawnedRival.hype >= 75)
        assertTrue(RivalLeagueEngine.isEligibleForAbsorptionNegotiation(spawnedRival))
        vm.debugOpenFourOutcomeMergerModal()
        assertTrue(vm.uiState.value.showMergerNegotiationModal)

        // Test Inject Generational Prospect
        val genProspect = vm.debugInjectGenerationalProspectIntoNextDraft()
        assertTrue(genProspect.isGenerational)
        assertEquals(genProspect.id, vm.uiState.value.upcomingDraftClass.first().id)
        assertTrue(vm.uiState.value.upcomingDraftClass.first().isGenerational)

        // Test Cross-Border Currency/Visa Event
        val intlOps = vm.debugTriggerCrossBorderCurrencyOrVisaEvent()
        assertNotNull(intlOps.activeCurrencySqueeze)
        assertNotNull(intlOps.activeBorderDelayEvent)

        // Test Fast-Forward to Season 30 Offseason + Retirement + Legacy Plaque
        val offSeason = vm.debugFastForwardToSeason30Offseason()
        assertEquals(SeasonPhase.OFF_SEASON, vm.uiState.value.seasonPhase)
        assertTrue(vm.uiState.value.endOfCareerState.seasonsCompleted >= 30)
        assertTrue(vm.uiState.value.endOfCareerState.canAnnounceRetirement)
        assertEquals(offSeason.year, vm.uiState.value.currentYear)
        assertTrue(vm.uiState.value.showOffSeasonScreen)

        assertTrue(vm.announceRetirement())
        val firstCandidateId = vm.uiState.value.endOfCareerState.successorCandidates.first().id
        val plaque = vm.confirmRetirementSuccessor(firstCandidateId)
        assertNotNull(plaque)
        assertTrue(plaque!!.legacyScore0To1000 in 0..1000)

        // Test Inspector JSON output contains activeCrisis, rivalLeague, approvalMeters
        val jsonObj = JSONObject(vm.buildDebugStateInspectorJson())
        assertTrue(jsonObj.has("activeCrisis"))
        assertTrue(jsonObj.has("rivalLeague"))
        assertTrue(jsonObj.has("approvalMeters"))
    }

    @Test
    fun settingsDevButtonAndFiveTapHeaderOpenDebugDrawer() {
        val vm = createFreshViewModel()

        composeTestRule.setContent {
            val state = vm.uiState.collectAsState().value
            MyApplicationTheme {
                CommissionerSettingsScreen(
                    uiState = state,
                    viewModel = vm
                )
            }
        }
        composeTestRule.waitForIdle()

        // Tap League Name header 4 times -> should NOT open yet
        repeat(4) {
            composeTestRule.onNodeWithTag("settings_league_name_header").performClick()
        }
        composeTestRule.waitForIdle()
        assertFalse(vm.uiState.value.showDebugDrawer)

        // 5th tap -> opens Debug Drawer!
        composeTestRule.onNodeWithTag("settings_league_name_header").performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.showDebugDrawer)

        // Close and reopen via '🛠️ Dev' button
        vm.openDebugDrawer(false)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_open_debug_drawer").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.showDebugDrawer)
    }

    @Test
    fun debugDrawerDisplaysAllSectionsAndExpandsJsonInspector() {
        val vm = createFreshViewModel()

        composeTestRule.setContent {
            MyApplicationTheme {
                DebugEventTesterBottomSheet(
                    inspectorJson = vm.buildDebugStateInspectorJson(),
                    lastStatusMessage = "Ready",
                    onLaunchCrisis = { vm.forceTriggerDebugCrisis(it) },
                    onAddLeagueCash100M = { vm.debugAddLeagueCash(100L) },
                    onSetCashNegative30M = { vm.debugSetCashNegativeThirtyAndTestBankruptcy() },
                    onSpawnHighHypeRivalLeague = { vm.debugSpawnActiveHighHypeRivalLeague() },
                    onOpenMergerModal = { vm.debugOpenFourOutcomeMergerModal() },
                    onInjectGenerationalProspect = { vm.debugInjectGenerationalProspectIntoNextDraft() },
                    onTriggerCrossBorderEvent = { vm.debugTriggerCrossBorderCurrencyOrVisaEvent() },
                    onSetAllApprovalsToFifteen = { vm.debugSetAllApprovalMetersToFifteenAndTestMutiny() },
                    onFastForwardToSeason30Offseason = { vm.debugFastForwardToSeason30Offseason() },
                    onClearActiveCrisis = { vm.clearAllActiveCrisesForDebug() },
                    onDismiss = { vm.openDebugDrawer(false) }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_debug_launch_crisis").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("debug_drawer_scroll_list").performScrollToIndex(2)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_debug_toggle_inspector").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("text_debug_inspector_json").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Clear Active Crisis").performScrollTo().assertIsDisplayed()
    }
}
