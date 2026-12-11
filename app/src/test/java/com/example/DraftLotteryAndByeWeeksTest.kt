package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.model.*
import com.example.ui.components.DraftLotteryNightModal
import com.example.ui.components.TeamsOnByePillStrip
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.CoreSimulationViewModel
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
class DraftLotteryAndByeWeeksTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createFreshViewModel(sport: SportType = SportType.BASKETBALL): LeagueViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        return LeagueViewModel(context).apply {
            startNewLeagueGame(
                NewGameSetupConfig(
                    commissionerName = "Lottery Tester",
                    leagueName = "Apex Bye & Lottery League",
                    sportType = sport,
                    playerMakeup = PlayerMakeup.MIXED_COED,
                    startingEra = StartingEra.MODERN_STREAMING_ERA,
                    commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
                )
            )
        }
    }

    @Test
    fun draftLotteryNightAllocates1000CombosDrawsReverseOrderAndRevealsViaUi() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val table = DraftLotteryEngine.buildCombinationTable(franchises, flattenedOdds = false)
        assertEquals(franchises.size, table.size)
        assertEquals(1000, table.sumOf { it.combinationCount })
        assertEquals(0, table.first().startComboIndex)
        assertEquals(999, table.last().endComboIndexInclusive)

        val baseSession = OffSeasonEngine.createOffSeasonSession(
            year = 2026,
            franchises = franchises,
            sportType = SportType.BASKETBALL,
            ruleBook = LeagueRuleBook(rules = InitialLeagueData.getDefaultLeagueRules()),
            initialParity = 82
        )
        val outcome = DraftLotteryEngine.runLiveLotteryNightDraw(
            session = baseSession,
            franchises = franchises,
            randomSeed = 4242L
        )
        val draws = outcome.nightSession.draws
        assertEquals(franchises.size, draws.size)
        assertEquals(franchises.size, draws.first().pickNumber)
        assertEquals(1, draws.last().pickNumber)
        assertTrue(draws.all { it.drawnBalls.size == 4 && it.drawnBalls.distinct().size == 4 })
        assertTrue(draws.all { it.reactionItems.isNotEmpty() })

        val vm = createFreshViewModel()
        // Populate an off-season session to exercise modal reveal & confirm flow
        val openSession = outcome.updatedSession.copy(
            draftLotteryNight = outcome.nightSession.copy(revealedCount = 0, isComplete = false)
        )
        vm.openOffSeasonSummit(false)
        val revealedSessionState = androidx.compose.runtime.mutableStateOf(openSession.draftLotteryNight!!)
        composeTestRule.setContent {
            val currentSession by revealedSessionState
            MyApplicationTheme {
                DraftLotteryNightModal(
                    nightSession = currentSession,
                    onRevealNext = {
                        val next = (currentSession.revealedCount + 1).coerceAtMost(currentSession.totalPicks)
                        revealedSessionState.value = currentSession.copy(
                            revealedCount = next,
                            isComplete = next >= currentSession.totalPicks
                        )
                    },
                    onSkipAll = {
                        revealedSessionState.value = currentSession.copy(
                            revealedCount = currentSession.totalPicks,
                            isComplete = true
                        )
                    },
                    onRespinLottery = {},
                    onConfirmAndClose = {
                        revealedSessionState.value = currentSession.copy(isConfirmed = true)
                    },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dialog_draft_lottery_night").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_lottery_reveal_next").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, revealedSessionState.value.revealedCount)
        composeTestRule.onNodeWithTag("lottery_night_list")
            .performScrollToNode(hasTestTag("lottery_reaction_ticker"))
        composeTestRule.onNodeWithTag("lottery_reaction_ticker").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_lottery_skip_all").performClick()
        composeTestRule.waitForIdle()
        assertTrue(revealedSessionState.value.isComplete)
        assertEquals(franchises.size, revealedSessionState.value.revealedCount)

        composeTestRule.onNodeWithTag("btn_lottery_confirm_close").performClick()
        composeTestRule.waitForIdle()
        assertTrue(revealedSessionState.value.isConfirmed)
        vm.openOffSeasonSummit(false)
    }

    @Test
    fun scheduleWithByesRespectsMiddleWeeksMarketSeparationAndAutoIntlBye() {
        val base = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).mapIndexed { idx, team ->
            val forcedTier = when (idx) {
                0, 1 -> TravelFatigueMarketEngine.MARKET_TIER_BIG
                else -> TravelFatigueMarketEngine.MARKET_TIER_SMALL
            }
            val updatedRoster = if (idx == 2) {
                team.roster.mapIndexed { pIdx, p -> if (pIdx == 0) p.copy(isGenerational = true) else p }
            } else team.roster
            team.copy(marketTier = forcedTier, roster = updatedRoster)
        }
        val rivalries = RivalryEngine.seedInitialRivalries(base, InitialLeagueData.getDefaultCities(), 2026)

        val plan1 = ScheduleCalendarEngine.generateScheduleWithByes(
            targetYear = 2026,
            gamesPerTeam = 14,
            byeWeeksPerTeam = 1,
            franchises = base,
            rivalries = rivalries,
            cities = InitialLeagueData.getDefaultCities(),
            sportType = SportType.BASKETBALL
        )
        assertEquals(15, plan1.regularSeasonWeeks)
        assertEquals(1, plan1.byeWeeksPerTeam)

        // Verify no byes in Weeks 1..4 or final 3 weeks (13..15)
        for (wk in listOf(1, 2, 3, 4, 13, 14, 15)) {
            assertTrue(
                "Expected no byes in week $wk",
                plan1.byeTeamsForWeek(wk, base).isEmpty()
            )
        }

        // Verify each team has exactly 14 games + 1 bye and even number of teams on bye each week
        base.forEach { team ->
            val byeWeeks = (1..plan1.regularSeasonWeeks).filter { wk ->
                plan1.byeTeamsForWeek(wk, base).any { it.id == team.id }
            }
            assertEquals("Expected 1 bye week for ${team.teamFullName}", 1, byeWeeks.size)
        }
        for (wk in 5..12) {
            val byes = plan1.byeTeamsForWeek(wk, base)
            assertEquals("Expected even number of bye teams in W$wk", 0, byes.size % 2)
            assertTrue("Big market teams should not double-bye in W$wk", byes.count { it.normalizedMarketTier == 3 } <= 1)
            assertTrue("Generational teams should not double-bye in W$wk", byes.count { t -> t.roster.any { it.isGenerational } } <= 1)
        }

        // Verify International Showcase auto-assigns immediate post-Intl bye
        val intlSlots = plan1.slots.filter {
            it.isInternationalGame && (InternationalVenueCatalog.findById(it.internationalVenueId)?.isNonNorthAmerica == true)
        }
        assertTrue("Expected non-NorthAmerica international showcase slot", intlSlots.isNotEmpty())
        intlSlots.forEach { intlSlot ->
            val nextWk = intlSlot.week + 1
            assertTrue(plan1.isPostInternationalBye(intlSlot.homeTeamId, nextWk))
            assertTrue(plan1.isPostInternationalBye(intlSlot.awayTeamId, nextWk))
        }
    }

    @Test
    fun mandateSecondByeWeekRuleVoteAndByeWeekSimulationRecoveryWorkEndToEnd() {
        val vm = createFreshViewModel()
        val beforeRule = vm.uiState.value
        val beforeUnion = beforeRule.unionAgreement.unionSatisfaction
        val beforeDieHard = beforeRule.fanSentimentState.dieHardSentimentScore
        assertEquals(1, beforeRule.ruleBook.byeWeeksPerTeam)

        val (votePassed, resultMsg) = vm.voteMandateSecondByeWeek(approve = true)
        assertTrue("Expected Mandate 2nd Bye vote to pass: $resultMsg", votePassed)
        assertTrue(resultMsg.contains("2nd Bye", ignoreCase = true) || resultMsg.contains("Approved", ignoreCase = true))

        val afterRule = vm.uiState.value
        assertEquals(2, afterRule.ruleBook.byeWeeksPerTeam)
        assertEquals(beforeUnion + 12, afterRule.unionAgreement.unionSatisfaction)
        assertEquals(beforeDieHard - 4, afterRule.fanSentimentState.dieHardSentimentScore)
        val mods = RuleCommitteeEngine.computeSimulationModifiers(
            ruleBook = afterRule.ruleBook,
            sportType = afterRule.sportType,
            state = afterRule.ruleCommitteeState
        )
        assertEquals(12L, mods.annualTvInventoryBonusMillions)
        assertTrue(mods.injuryRiskMultiplier < 1.0)
        assertEquals(2, afterRule.seasonScheduleState.activeSeasonSchedule?.byeWeeksPerTeam)

        // Verify bye week simulation reduces fatigue by -35 and accelerates injury recovery by +1 week
        val coreSim = CoreSimulationViewModel()
        val teamA = afterRule.franchises[0]
        val injuredStar = teamA.roster.first().copy(
            activeInjury = PlayerInjury(
                id = "inj_bye_test",
                type = InjuryType.ANKLE_SPRAIN,
                initialWeeks = 4,
                weeksRemaining = 4,
                sustainedWeek = 4,
                sustainedOpponent = "Metro",
                gameContext = "Test sprain",
                isOnInjuredReserve = false
            )
        )
        val fatiguedByeTeam = teamA.copy(
            fatigue = 55,
            roster = listOf(injuredStar) + teamA.roster.drop(1)
        )
        val remainingTeams = afterRule.franchises.drop(1)
        // Schedule only teams excluding fatiguedByeTeam in Week 5
        val week5Matches = listOf(
            GameMatch(
                id = "m_bye_sim_1",
                week = 5,
                homeTeamId = remainingTeams[0].id,
                awayTeamId = remainingTeams[1].id
            )
        )
        val testState = afterRule.copy(
            currentWeek = 5,
            seasonPhase = SeasonPhase.REGULAR_SEASON,
            franchises = listOf(fatiguedByeTeam) + remainingTeams,
            currentWeekMatches = week5Matches
        )
        val postSim = coreSim.advanceWeek(testState)
        val updatedByeTeam = postSim.franchises.first { it.id == fatiguedByeTeam.id }
        assertEquals(20, updatedByeTeam.fatigue) // 55 - 35 = 20
        val recoveredWeeks = updatedByeTeam.roster.first { it.id == injuredStar.id }.activeInjury?.weeksRemaining ?: 0
        assertEquals(2, recoveredWeeks) // 4 - 1 (base week) - 1 (bye acceleration) = 2

        // Render TeamsOnByePillStrip Compose component
        composeTestRule.setContent {
            MyApplicationTheme {
                TeamsOnByePillStrip(
                    week = 5,
                    byeTeams = listOf(updatedByeTeam),
                    schedulePlan = afterRule.seasonScheduleState.activeSeasonSchedule
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("teams_on_bye_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bye_team_pill_${updatedByeTeam.id}").assertIsDisplayed()
        composeTestRule.onNodeWithText("-35 Fatigue • +1W Rehab").assertIsDisplayed()
    }
}
