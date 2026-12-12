package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.model.*
import com.example.ui.components.CbaBargainingSummitModal
import com.example.ui.components.DebugEventTesterBottomSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RecordBookScreen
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CbaLockoutAndFourCrisesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createFreshViewModel(sport: SportType = SportType.BASKETBALL): LeagueViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        return LeagueViewModel(context).apply {
            startNewLeagueGame(
                NewGameSetupConfig(
                    commissionerName = "Commish Mercer",
                    leagueName = "Apex Labor League",
                    sportType = sport,
                    playerMakeup = PlayerMakeup.MIXED_COED,
                    startingEra = StartingEra.MODERN_STREAMING_ERA,
                    commissionerArchetype = CommissionerArchetype.LABOR_DIPLOMAT
                )
            )
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `cba summit blocks rollover on expiration and ratifies 4-clause agreement when both sides reach 50`() {
        val vm = createFreshViewModel()
        vm.debugTriggerCbaSummit()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(0, vm.uiState.value.cbaYearsLeft)
        assertTrue(vm.uiState.value.showCbaBargainingSummit)

        // Attempting to advance season while cbaYearsLeft == 0 keeps summit blocking
        val yearBefore = vm.uiState.value.currentYear
        vm.finalizeAndInaugurateNewSeason()
        assertEquals(yearBefore, vm.uiState.value.currentYear)
        assertTrue(vm.uiState.value.showCbaBargainingSummit)

        // Deadlock combination: hard-line owner terms should fail < 50% union approval
        vm.updateCbaRevenueSplit(CbaRevenueSplitOption.PLAYERS_45_OWNERS_55)
        vm.updateCbaCapStructure(CbaCapStructureOption.STRICT_HARD_CAP)
        vm.updateCbaScheduleRest(CbaScheduleRestOption.UNRESTRICTED_TV_FLEXING)
        vm.updateCbaDisciplineEndorsements(CbaDisciplineEndorsementsOption.FULL_COMMISH_AUTHORITY)
        val blocked = vm.ratifyFiveYearCbaSummit()
        assertFalse(blocked.ratified)
        assertTrue(vm.uiState.value.showCbaBargainingSummit)

        // Balanced/concession deal: 50/50 split + Soft Cap + 2nd Bye Week + Neutral Arbitration -> ratifies!
        val initialCap = vm.uiState.value.unionAgreement.salaryCapMillions
        val initialCash = vm.uiState.value.cashReservesMillions
        vm.updateCbaRevenueSplit(CbaRevenueSplitOption.PLAYERS_53_OWNERS_47)
        vm.updateCbaCapStructure(CbaCapStructureOption.SOFT_CAP_LUXURY_TAX)
        vm.updateCbaScheduleRest(CbaScheduleRestOption.SECOND_BYE_AND_FLEX_CAP)
        vm.updateCbaDisciplineEndorsements(CbaDisciplineEndorsementsOption.NEUTRAL_ARBITRATION)

        val ratified = vm.ratifyFiveYearCbaSummit()
        assertTrue(ratified.ratified)
        assertEquals(5, vm.uiState.value.cbaYearsLeft)
        assertFalse(vm.uiState.value.lockoutState.active)
        assertFalse(vm.uiState.value.showCbaBargainingSummit)
        assertEquals(2, vm.uiState.value.ruleBook.byeWeeksPerTeam)
        assertTrue(vm.uiState.value.unionAgreement.salaryCapMillions > initialCap)
        assertEquals(initialCash + 12L, vm.uiState.value.cashReservesMillions)
    }

    @Test
    fun `lockout escalates across 3 stages and triggers catastrophic labor war on 2nd consecutive canceled season`() {
        val vm = createFreshViewModel()
        vm.debugTriggerCbaSummit()
        val initialYear = vm.uiState.value.currentYear
        val initialCap = vm.uiState.value.unionAgreement.salaryCapMillions
        val initialCash = vm.uiState.value.cashReservesMillions

        // Stage 1: Preseason Canceled (-$10M, -10 Fans, +8% Concession Bonus)
        val stage1 = vm.escalateLockoutInSummit()
        assertEquals(1, stage1.stageApplied)
        assertFalse(stage1.seasonCanceled)
        assertTrue(vm.uiState.value.lockoutState.active)
        assertEquals(8, vm.uiState.value.lockoutState.concessionBonusPct)
        assertEquals(initialCash - 10L, vm.uiState.value.cashReservesMillions)

        // Stage 2: Half-Season Canceled (-$35M, -20 Fans, +16% Concession Bonus)
        val stage2 = vm.escalateLockoutInSummit()
        assertEquals(2, stage2.stageApplied)
        assertFalse(stage2.seasonCanceled)
        assertEquals(16, vm.uiState.value.lockoutState.concessionBonusPct)
        assertEquals(initialCash - 45L, vm.uiState.value.cashReservesMillions)

        // Stage 3 (1st canceled season): Year+1, championship skipped, cap -15%
        val stage3 = vm.escalateLockoutInSummit()
        assertEquals(3, stage3.stageApplied)
        assertTrue(stage3.seasonCanceled)
        assertFalse(stage3.triggersCatastrophicFiring)
        assertEquals(initialYear + 1, vm.uiState.value.currentYear)
        assertEquals(1, vm.uiState.value.lockoutState.consecutiveCanceledSeasons)
        assertEquals(24, vm.uiState.value.lockoutState.concessionBonusPct)
        assertTrue(vm.uiState.value.unionAgreement.salaryCapMillions < initialCap)
        assertTrue(vm.uiState.value.showCbaBargainingSummit)

        // Stage 3 again (2nd consecutive canceled season): Catastrophic Labor War Game Over
        val stage3Doom = vm.escalateLockoutInSummit()
        assertTrue(stage3Doom.triggersCatastrophicFiring)
        assertTrue(vm.uiState.value.endOfCareerState.isFired)
        assertEquals(
            FiringConditionReason.TWO_YEAR_LOCKOUT,
            vm.uiState.value.endOfCareerState.firedOutcome?.reason
        )
    }

    @Test
    fun `four new 3-act crisis storylines execute rules, pick forfeiture, and PED record tainting`() {
        val vm = createFreshViewModel()

        // 1. Replacement Refs -> Centralized Replay Review rule
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.REPLACEMENT_REFS))
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.REPLACE_A1_RIDE_OUT_STRIKE)
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.REPLACE_A2_SETTLE_TONIGHT)
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.REPLACE_A3_CENTRALIZED_REPLAY)
        assertTrue(
            vm.uiState.value.ruleBook.rules.any {
                it.id == "rule_centralized_replay_review" && it.isEnacted
            }
        )

        // 2. Party Yacht Scandal -> Personal Conduct Policy
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.PARTY_YACHT_SCANDAL))
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.YACHT_A1_FINE_PLAYERS)
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.YACHT_A2_CONDUCT_SEMINARS)
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.YACHT_A3_PERSONAL_CONDUCT_POLICY)
        assertTrue(
            vm.uiState.value.ruleBook.rules.any {
                it.id == "rule_personal_conduct_policy" && it.isEnacted
            }
        )

        // 3. Superteam Tampering -> Fine $10M & Strip 1st-Round Pick + Homegrown Supermax
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.SUPERTEAM_TAMPERING))
        val cashBeforeFine = vm.uiState.value.cashReservesMillions
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.TAMPER_A1_FREEZE_CONTRACTS)
        val act2Tamper = vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.TAMPER_A2_FINE_AND_STRIP_PICKS)
        assertTrue(act2Tamper.success)
        assertEquals(cashBeforeFine + 10L, vm.uiState.value.cashReservesMillions)
        val targetTamperId = vm.uiState.value.franchises.firstOrNull { f ->
            f.draftPicks.any { it.isForfeited && it.round == 1 }
        }?.id
        assertNotNull(targetTamperId)
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.TAMPER_A3_HOMEGROWN_SUPERMAX)
        assertTrue(
            vm.uiState.value.ruleBook.rules.any {
                it.id == "rule_homegrown_supermax" && it.isEnacted
            }
        )

        // 4. PED Record Scandal -> Taint Career Card + Void Single-Season Record
        assertTrue(vm.forceTriggerDebugCrisis(DebugCrisisOption.PED_RECORD_SCANDAL))
        val suspectId = vm.uiState.value.crisisDirectorState.activeArc?.targetPlayerId
        assertNotNull(suspectId)
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.PED_A1_SUSPEND_50_GAMES)
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.PED_A2_FLAG_AND_VOID_RECORD)
        vm.resolveCrisisDirectorChoice(CrisisDirectorChoiceId.PED_A3_OLYMPIC_BLOOD_PASSPORT)

        assertTrue(vm.uiState.value.playerCareers[suspectId]?.seasonLogs?.any { it.isTaintedSeason } == true)
        assertTrue(vm.uiState.value.recordBook.playerSeasonRecords.any { it.isVoided })
        assertTrue(
            vm.uiState.value.ruleBook.rules.any {
                it.id == "rule_olympic_ped_testing" && it.isEnacted
            }
        )
    }

    @Test
    fun `cba summit and debug drawer ui render clauses and ratify controls cleanly`() {
        val vm = createFreshViewModel()
        vm.openDebugDrawer(true)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.setContent {
            MyApplicationTheme {
                val state by vm.uiState.collectAsState()
                if (state.showDebugDrawer) {
                    DebugEventTesterBottomSheet(
                        inspectorJson = vm.buildDebugStateInspectorJson(state),
                        lastStatusMessage = state.lastDebugActionStatus,
                        onLaunchCrisis = { vm.forceTriggerDebugCrisis(it) },
                        onAddLeagueCash100M = { vm.debugAddLeagueCash(100L) },
                        onSetCashNegative30M = { vm.debugSetCashNegativeThirtyAndTestBankruptcy() },
                        onSpawnHighHypeRivalLeague = { vm.debugSpawnActiveHighHypeRivalLeague() },
                        onOpenMergerModal = { vm.debugOpenFourOutcomeMergerModal() },
                        onInjectGenerationalProspect = { vm.debugInjectGenerationalProspectIntoNextDraft() },
                        onTriggerCrossBorderEvent = { vm.debugTriggerCrossBorderCurrencyOrVisaEvent() },
                        onSetAllApprovalsToFifteen = { vm.debugSetAllApprovalMetersToFifteenAndTestMutiny() },
                        onFastForwardToSeason30Offseason = { vm.debugFastForwardToSeason30Offseason() },
                        onTriggerCbaSummit = { vm.debugTriggerCbaSummit() },
                        onClearActiveCrisis = { vm.clearAllActiveCrisesForDebug() },
                        onDismiss = { vm.openDebugDrawer(false) }
                    )
                }
                if (state.showCbaBargainingSummit) {
                    CbaBargainingSummitModal(
                        seasonYear = state.currentYear,
                        cbaYearsLeft = state.cbaYearsLeft,
                        lockoutState = state.lockoutState,
                        selections = state.cbaSelections,
                        smallMarketApproval = state.smallMarketApproval,
                        bigMarketApproval = state.bigMarketApproval,
                        unionHappiness = state.unionAgreement.unionSatisfaction,
                        currentSalaryCapMillions = state.unionAgreement.salaryCapMillions,
                        minCapFloorMillions = 8L,
                        cashReservesMillions = state.cashReservesMillions,
                        sponsorTrustScore = state.sponsorTrustScore,
                        rivalLeagueIsActive = state.rivalLeague.isActive,
                        lastFeedbackMessage = state.lastCbaSummitMessage,
                        onSelectRevenueSplit = { vm.updateCbaRevenueSplit(it) },
                        onSelectCapStructure = { vm.updateCbaCapStructure(it) },
                        onSelectScheduleRest = { vm.updateCbaScheduleRest(it) },
                        onSelectDisciplineEndorsements = { vm.updateCbaDisciplineEndorsements(it) },
                        onRatifyFiveYearCba = { vm.ratifyFiveYearCbaSummit() },
                        onEscalateLockout = { vm.escalateLockoutInSummit() },
                        onDismiss = { vm.openCbaBargainingSummit(false) }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("debug_drawer_scroll_list")
            .performScrollToNode(hasTestTag("btn_debug_trigger_cba_summit"))
        composeTestRule.onNodeWithTag("btn_debug_trigger_cba_summit").performClick()
        composeTestRule.waitForIdle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.onNodeWithTag("cba_bargaining_summit_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_cba_ratify_5yr").performScrollTo().assertIsEnabled()

        // Switch to deadlock clauses -> ratify disabled & escalate lockout shown
        composeTestRule.onNodeWithTag("cba_clause_bri_45_55").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("cba_clause_cap_hard").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("cba_clause_sched_tv_flex").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("cba_clause_disc_commish").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_cba_ratify_5yr").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("btn_cba_escalate_lockout").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `merged league archives unifies home entry point and bridges records hof trophies awards and jerseys`() {
        val vm = createFreshViewModel()
        val hofStar = vm.uiState.value.hallOfFame.first()
        val club = vm.uiState.value.franchises.first()
        val (retiredOk, _) = vm.retireJerseyToRafters(club.id, hofStar.playerId)
        assertTrue(retiredOk)

        // HomeScreen shows unified Archive action and removes separate Cabinet banner
        composeTestRule.setContent {
            MyApplicationTheme {
                val state by vm.uiState.collectAsState()
                if (state.showRecordBookScreen || state.showTrophyCabinetScreen) {
                    RecordBookScreen(
                        uiState = state,
                        viewModel = vm,
                        initialSection = if (state.showTrophyCabinetScreen) 1 else state.recordBookInitialSection
                    )
                } else {
                    HomeScreen(uiState = state, viewModel = vm)
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodesWithTag("btn_open_trophy_cabinet").assertCountEquals(0)
        composeTestRule.onNodeWithTag("home_screen_content")
            .performScrollToNode(hasTestTag("btn_open_record_book"))
        composeTestRule.onNodeWithTag("btn_open_record_book").performClick()
        composeTestRule.waitForIdle()

        // Unified screen renders Record Book & Hall of Fame + linked Retired badge
        composeTestRule.onNodeWithTag("record_book_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trophy_cabinet_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_rb_hall_of_fame").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("record_book_content")
            .performScrollToNode(hasText("RETIRED", substring = true))
        composeTestRule.onNodeWithText("RETIRED", substring = true).assertIsDisplayed()

        // Switch seamlessly to Trophy Cabinet & Jerseys inside the same unified screen
        composeTestRule.onNodeWithTag("mode_archive_trophy_cabinet").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tab_trophy_champions").assertIsDisplayed()

        // Unified Awards tab holds Commissioner Honors + Annual Gala + Weekly POTW filters
        composeTestRule.onNodeWithTag("tab_trophy_awards").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chip_awards_all").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chip_awards_gala").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chip_awards_potw").assertIsDisplayed()

        // Jerseys tab shows arena rafters and back closes both archive flags cleanly
        composeTestRule.onNodeWithTag("tab_trophy_jerseys").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("trophy_jerseys_list").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_close_record_book").performClick()
        composeTestRule.waitForIdle()
        assertFalse(vm.uiState.value.showRecordBookScreen)
        assertFalse(vm.uiState.value.showTrophyCabinetScreen)
    }
}
