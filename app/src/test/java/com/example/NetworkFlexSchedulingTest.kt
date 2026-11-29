package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.components.NetworkFlexDemandModal
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueUiState
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class NetworkFlexSchedulingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>() as Application
        context.getSharedPreferences("apex_league_settings", Context.MODE_PRIVATE).edit().clear().commit()
        LeagueRepository(context).saveSeasonScheduleState(SeasonScheduleState())
    }

    @Test
    fun scheduledGamesHaveBroadcastSlotsAndDynamicHypeScore() {
        val teams = InitialLeagueData.getInitialFranchises()
        val cities = InitialLeagueData.getDefaultCities()
        val rivalries = RivalryEngine.seedInitialRivalries(teams, cities, 2026)

        val plan = ScheduleCalendarEngine.generateFullSeasonSchedule(
            targetYear = 2026,
            regularSeasonWeeks = 14,
            franchises = teams,
            rivalries = rivalries,
            cities = cities,
            sportType = SportType.BASKETBALL
        )

        for (wk in 1..14) {
            val weekSlots = plan.slotsForWeek(wk)
            assertTrue("Week $wk should have primeTime", weekSlots.any { it.broadcastSlot == GameBroadcastSlot.PRIME_TIME && it.broadcastSlotKey == "primeTime" })
            assertTrue("Week $wk should have streaming", weekSlots.any { it.broadcastSlot == GameBroadcastSlot.STREAMING && it.broadcastSlotKey == "streaming" })
            assertTrue("Week $wk should have regional", weekSlots.any { it.broadcastSlot == GameBroadcastSlot.REGIONAL && it.broadcastSlotKey == "regional" })
        }

        // Dynamic hype score scales strictly from the two teams' current win records
        val contenderA = teams[0].copy(wins = 10, losses = 1)
        val contenderB = teams[1].copy(wins = 9, losses = 2)
        val cellarA = teams[2].copy(wins = 1, losses = 10)
        val cellarB = teams[3].copy(wins = 2, losses = 9)

        val contenderHype = ScheduleCalendarEngine.computeDynamicHypeScore(contenderA, contenderB)
        val cellarHype = ScheduleCalendarEngine.computeDynamicHypeScore(cellarA, cellarB)

        assertTrue("Contenders matchup ($contenderHype) should exceed 75", contenderHype > 75)
        assertTrue("Cellar matchup ($cellarHype) should be below 45", cellarHype < 45)
        assertTrue("Contender hype should exceed cellar hype", contenderHype > cellarHype)
    }

    @Test
    fun networkFlexTriggersOnlyInLastFourRegularSeasonWeeksWhenCriteriaMet() {
        val baseTeams = InitialLeagueData.getInitialFranchises()
        // Teams 0 & 1 = strong contenders (> 75 hype); Teams 2 & 3 = cellar dwellers (< 45 hype)
        val teams = baseTeams.mapIndexed { idx, team ->
            when (idx) {
                0 -> team.copy(wins = 10, losses = 1)
                1 -> team.copy(wins = 9, losses = 2)
                2 -> team.copy(wins = 1, losses = 10)
                3 -> team.copy(wins = 2, losses = 9)
                else -> team.copy(wins = 5, losses = 6)
            }
        }
        val t0 = teams[0].id
        val t1 = teams[1].id
        val t2 = teams[2].id
        val t3 = teams[3].id
        val t4 = teams[4].id
        val t5 = teams[5].id

        val w10Prime = ScheduledGameSlot("s_w10_p", 10, t2, t3, broadcastSlot = GameBroadcastSlot.PRIME_TIME)
        val w10Reg = ScheduledGameSlot("s_w10_r", 10, t0, t1, broadcastSlot = GameBroadcastSlot.REGIONAL)

        val w11Prime = ScheduledGameSlot("s_w11_p", 11, t2, t3, broadcastSlot = GameBroadcastSlot.PRIME_TIME)
        val w11Reg = ScheduledGameSlot("s_w11_r", 11, t0, t1, broadcastSlot = GameBroadcastSlot.REGIONAL)

        val w12Stream = ScheduledGameSlot("s_w12_s", 12, t2, t3, broadcastSlot = GameBroadcastSlot.STREAMING)
        val w12Prime = ScheduledGameSlot("s_w12_p", 12, t4, t5, broadcastSlot = GameBroadcastSlot.PRIME_TIME)
        val w12Reg = ScheduledGameSlot("s_w12_r", 12, t0, t1, broadcastSlot = GameBroadcastSlot.REGIONAL)

        val plan = SeasonSchedulePlan(
            targetYear = 2026,
            regularSeasonWeeks = 14,
            slots = listOf(w10Prime, w10Reg, w11Prime, w11Reg, w12Stream, w12Prime, w12Reg),
            approvalStatus = ScheduleApprovalStatus.APPROVED_BY_BOARD
        )
        val schedState = SeasonScheduleState(activeSeasonSchedule = plan)

        // Week 10 is NOT in last 4 weeks of a 14-week season (weeks 11..14)
        val w10Demand = ScheduleCalendarEngine.evaluateNetworkFlexDemand(
            scheduleState = schedState,
            currentYear = 2026,
            currentWeek = 10,
            regularSeasonWeeks = 14,
            franchises = teams
        )
        assertNull("Flex should not trigger before last 4 regular-season weeks", w10Demand)

        // Week 11 (first of last 4 weeks) WITH low primeTime + high regional -> triggers!
        val w11Demand = ScheduleCalendarEngine.evaluateNetworkFlexDemand(
            scheduleState = schedState,
            currentYear = 2026,
            currentWeek = 11,
            regularSeasonWeeks = 14,
            franchises = teams
        )
        assertNotNull("Flex should trigger in week 11 for low-hype primeTime vs high-hype regional", w11Demand)
        assertEquals(GameBroadcastSlot.PRIME_TIME, w11Demand!!.nationalBroadcastSlot)
        assertTrue(w11Demand.nationalHypeScore < 45)
        assertTrue(w11Demand.regionalHypeScore > 75)

        // Week 12 WITH low streaming + high regional -> triggers!
        val w12Demand = ScheduleCalendarEngine.evaluateNetworkFlexDemand(
            scheduleState = schedState,
            currentYear = 2026,
            currentWeek = 12,
            regularSeasonWeeks = 14,
            franchises = teams
        )
        assertNotNull("Flex should trigger in week 12 for low-hype streaming vs high-hype regional", w12Demand)
        assertEquals(GameBroadcastSlot.STREAMING, w12Demand!!.nationalBroadcastSlot)
    }

    @Test
    fun approveFlexSwapsSlotsBoostsNetworkSatAndAppliesInjuryUnionAndSentimentEffects() {
        val vm = createFlexReadyViewModel(targetWeek = 11, nationalSlot = GameBroadcastSlot.PRIME_TIME)
        val before = vm.uiState.value
        val netSatBefore = before.broadcastDeals.networkSatisfaction
        val unionBefore = before.unionAgreement.unionSatisfaction
        val moraleBefore = before.franchises.first().fanMorale
        val loyaltyBefore = before.franchises.first().fanLoyalty

        // Trigger pre-week flex modal
        vm.advanceWeek()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val paused = vm.uiState.value
        assertEquals("Week should not advance while Flex modal is open", 11, paused.currentWeek)
        val demand = paused.seasonScheduleState.activeFlexDemand
        assertNotNull("Network Flex Demand modal should be active", demand)

        // Approve Flex without auto-advancing first to verify exact pre-sim mutations
        vm.resolveNetworkFlexDemand(approve = true, simulateWeekAfter = false)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val afterApprove = vm.uiState.value
        assertNull(afterApprove.seasonScheduleState.activeFlexDemand)
        val updatedW11 = afterApprove.seasonScheduleState.activeSeasonSchedule!!.slotsForWeek(11)
        val swappedNational = updatedW11.first { it.id == demand!!.nationalSlotId }
        val swappedRegional = updatedW11.first { it.id == demand!!.regionalSlotId }

        assertEquals(GameBroadcastSlot.REGIONAL, swappedNational.broadcastSlot)
        assertEquals(GameBroadcastSlot.PRIME_TIME, swappedRegional.broadcastSlot)
        assertEquals(netSatBefore + ScheduleCalendarEngine.FLEX_NETWORK_SATISFACTION_GAIN, afterApprove.broadcastDeals.networkSatisfaction)
        assertEquals(unionBefore - 4, afterApprove.unionAgreement.unionSatisfaction)
        assertEquals(moraleBefore - 3, afterApprove.franchises.first().fanMorale)
        assertEquals(loyaltyBefore - 3, afterApprove.franchises.first().fanLoyalty)
        assertEquals(demand!!.flexedTeamIds, afterApprove.seasonScheduleState.pendingFlexInjuryTeamIds)

        // Verify +10% injury chance calculation and empirical simulation bump for flexed teams
        val sampleTeam = afterApprove.franchises.first().copy(
            facilities = afterApprove.franchises.first().facilities.copy(trainingTier = 1)
        )
        val (normalBase, normalHobbled) = InjuryEngine.computeMatchInjuryChances(sampleTeam, ruleMultiplier = 1.0, isFlexedTeam = false)
        val (flexBase, flexHobbled) = InjuryEngine.computeMatchInjuryChances(sampleTeam, ruleMultiplier = 1.0, isFlexedTeam = true)
        assertEquals(normalBase + 10, flexBase)
        assertEquals(normalHobbled + 10, flexHobbled)

        // Simulate Week 11 now and verify pending injury flags clear after simulation
        vm.advanceWeek()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(12, vm.uiState.value.currentWeek)
        assertTrue(vm.uiState.value.seasonScheduleState.pendingFlexInjuryTeamIds.isEmpty())
    }

    @Test
    fun vetoFlexKeepsSlotsGrantsUnionHappinessAndDeductsThreeMillionTvPayout() {
        val vm = createFlexReadyViewModel(targetWeek = 12, nationalSlot = GameBroadcastSlot.STREAMING)
        val before = vm.uiState.value
        val unionBefore = before.unionAgreement.unionSatisfaction
        val cashBefore = before.cashReservesMillions

        // Baseline weekly broadcast payout without penalty
        val baselineRev = vm.coreSimulationViewModel.calculateWeeklyRevenue(
            state = before,
            franchises = before.franchises,
            rivalryTicketBonusMillions = 0.0,
            fanGrowthBonusPct = 0.0,
            facilityValuationGainMillions = 0L,
            tvPayoutDeductionMillions = 0.0
        )

        vm.advanceWeek()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val demand = vm.uiState.value.seasonScheduleState.activeFlexDemand
        assertNotNull(demand)

        vm.resolveNetworkFlexDemand(approve = false, simulateWeekAfter = false)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val afterVeto = vm.uiState.value
        val w12Slots = afterVeto.seasonScheduleState.activeSeasonSchedule!!.slotsForWeek(12)
        assertEquals(GameBroadcastSlot.STREAMING, w12Slots.first { it.id == demand!!.nationalSlotId }.broadcastSlot)
        assertEquals(GameBroadcastSlot.REGIONAL, w12Slots.first { it.id == demand!!.regionalSlotId }.broadcastSlot)
        assertEquals(unionBefore + 3, afterVeto.unionAgreement.unionSatisfaction)
        assertEquals(cashBefore - 3L, afterVeto.cashReservesMillions)
        assertEquals(3L, afterVeto.seasonScheduleState.pendingTvPayoutDeductionMillions)

        // Now simulate Week 12 and confirm the $3M TV payout deduction is logged in revenue breakdown & cleared
        vm.advanceWeek()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val afterSim = vm.uiState.value
        assertEquals(13, afterSim.currentWeek)
        assertEquals(0L, afterSim.seasonScheduleState.pendingTvPayoutDeductionMillions)
        val breakdown = afterSim.lastRevenueBreakdown
        assertNotNull(breakdown)
        assertEquals(3.0, breakdown!!.tvPayoutDeductionMillions, 0.01)
        assertTrue(
            "Weekly broadcast revenue (${breakdown.weeklyBroadcastRevenueMillions}) should be ~\$3M below baseline (${baselineRev.weeklyBroadcastRevenueMillions})",
            breakdown.weeklyBroadcastRevenueMillions <= baselineRev.weeklyBroadcastRevenueMillions - 2.9
        )
    }

    @Test
    fun repositoryPersistsBroadcastSlotsNetworkSatisfactionAndFlexState() {
        val repo = LeagueRepository(context)
        val teams = InitialLeagueData.getInitialFranchises()
        val slotA = ScheduledGameSlot("s1", 11, teams[0].id, teams[1].id, broadcastSlot = GameBroadcastSlot.PRIME_TIME)
        val slotB = ScheduledGameSlot("s2", 11, teams[2].id, teams[3].id, broadcastSlot = GameBroadcastSlot.STREAMING)
        val slotC = ScheduledGameSlot("s3", 11, teams[4].id, teams[5].id, broadcastSlot = GameBroadcastSlot.REGIONAL)

        val state = SeasonScheduleState(
            activeSeasonSchedule = SeasonSchedulePlan(
                targetYear = 2026,
                regularSeasonWeeks = 14,
                slots = listOf(slotA, slotB, slotC),
                approvalStatus = ScheduleApprovalStatus.APPROVED_BY_BOARD
            ),
            flexEvaluatedWeeks = setOf("2026_w11"),
            pendingFlexInjuryTeamIds = setOf(teams[0].id, teams[1].id),
            pendingTvPayoutDeductionMillions = 3L,
            flexHistory = listOf(
                NetworkFlexResolutionRecord(
                    id = "res_1",
                    seasonYear = 2026,
                    week = 11,
                    approved = true,
                    swappedToSlot = GameBroadcastSlot.PRIME_TIME,
                    promotedMatchupTitle = "Matchup A",
                    demotedMatchupTitle = "Matchup B",
                    summary = "Swapped cleanly"
                )
            )
        )
        val deals = BroadcastDealsEngine.createInitialDealsState(2026).withNetworkSatisfactionDelta(8)

        repo.saveSeasonScheduleState(state)
        repo.saveBroadcastDealsState(deals)

        val loadedState = repo.loadSeasonScheduleState()
        val loadedDeals = repo.loadBroadcastDealsState()

        assertNotNull(loadedState)
        assertNotNull(loadedDeals)
        assertEquals(80, loadedDeals!!.networkSatisfaction)
        val reloadedSlots = loadedState!!.activeSeasonSchedule!!.slotsForWeek(11)
        assertEquals(GameBroadcastSlot.PRIME_TIME, reloadedSlots.first { it.id == "s1" }.broadcastSlot)
        assertEquals(GameBroadcastSlot.STREAMING, reloadedSlots.first { it.id == "s2" }.broadcastSlot)
        assertEquals(GameBroadcastSlot.REGIONAL, reloadedSlots.first { it.id == "s3" }.broadcastSlot)
        assertTrue("2026_w11" in loadedState.flexEvaluatedWeeks)
        assertEquals(3L, loadedState.pendingTvPayoutDeductionMillions)
        assertEquals(setOf(teams[0].id, teams[1].id), loadedState.pendingFlexInjuryTeamIds)
        assertEquals(1, loadedState.flexHistory.size)
    }

    @Test
    fun networkFlexDemandModalRendersAndApprovingUpdatesState() {
        val vm = createFlexReadyViewModel(targetWeek = 11, nationalSlot = GameBroadcastSlot.PRIME_TIME)
        vm.advanceWeek()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.setContent {
            val uiState by vm.uiState.collectAsState()
            MyApplicationTheme {
                uiState.seasonScheduleState.activeFlexDemand?.let { demand ->
                    NetworkFlexDemandModal(
                        demand = demand,
                        networkSatisfaction = uiState.broadcastDeals.networkSatisfaction,
                        onApproveFlex = { vm.resolveNetworkFlexDemand(approve = true) },
                        onVetoFlex = { vm.resolveNetworkFlexDemand(approve = false) }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("network_flex_demand_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("flex_card_national_game").assertIsDisplayed()
        composeTestRule.onNodeWithTag("flex_card_regional_game").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_approve_network_flex").performScrollTo().assertIsDisplayed().performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()

        assertNull(vm.uiState.value.seasonScheduleState.activeFlexDemand)
        assertEquals(12, vm.uiState.value.currentWeek)
        assertEquals(80, vm.uiState.value.broadcastDeals.networkSatisfaction)
    }

    private fun createFlexReadyViewModel(
        targetWeek: Int,
        nationalSlot: GameBroadcastSlot
    ): LeagueViewModel {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val field = LeagueViewModel::class.java.getDeclaredField("_uiState")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val stateFlow = field.get(vm) as kotlinx.coroutines.flow.MutableStateFlow<LeagueUiState>
        val base = stateFlow.value
        val updatedTeams = base.franchises.mapIndexed { idx, team ->
            when (idx) {
                0 -> team.copy(wins = 10, losses = 1)
                1 -> team.copy(wins = 9, losses = 2)
                2 -> team.copy(wins = 1, losses = 10)
                3 -> team.copy(wins = 2, losses = 9)
                else -> team.copy(wins = 5, losses = 6)
            }
        }
        val t0 = updatedTeams[0].id
        val t1 = updatedTeams[1].id
        val t2 = updatedTeams[2].id
        val t3 = updatedTeams[3].id
        val remaining = updatedTeams.drop(4)

        val natSlot = ScheduledGameSlot("flex_nat_w$targetWeek", targetWeek, t2, t3, broadcastSlot = nationalSlot)
        val regSlot = ScheduledGameSlot("flex_reg_w$targetWeek", targetWeek, t0, t1, broadcastSlot = GameBroadcastSlot.REGIONAL)
        val extraSlots = remaining.chunked(2).mapIndexed { idx, pair ->
            ScheduledGameSlot(
                id = "flex_extra_w${targetWeek}_$idx",
                week = targetWeek,
                homeTeamId = pair[0].id,
                awayTeamId = pair.getOrNull(1)?.id ?: t0,
                broadcastSlot = if (nationalSlot == GameBroadcastSlot.PRIME_TIME && idx == 0) GameBroadcastSlot.STREAMING else GameBroadcastSlot.REGIONAL
            )
        }
        val allWeekSlots = listOf(natSlot, regSlot) + extraSlots
        val existingPlan = base.seasonScheduleState.activeSeasonSchedule!!
        val patchedPlan = existingPlan.copy(
            slots = existingPlan.slots.filter { it.week != targetWeek } + allWeekSlots
        )
        val weekMatches = ScheduleCalendarEngine.buildWeekMatchesFromPlan(
            plan = patchedPlan,
            week = targetWeek,
            franchises = updatedTeams,
            rivalries = base.rivalries,
            cities = base.cities,
            sportType = base.sportType
        )
        stateFlow.value = base.copy(
            currentWeek = targetWeek,
            seasonPhase = SeasonPhase.REGULAR_SEASON,
            franchises = updatedTeams,
            currentWeekMatches = weekMatches,
            seasonScheduleState = base.seasonScheduleState.copy(
                activeSeasonSchedule = patchedPlan,
                activeFlexDemand = null,
                flexEvaluatedWeeks = emptySet(),
                pendingFlexInjuryTeamIds = emptySet(),
                pendingTvPayoutDeductionMillions = 0L
            ),
            activeDilemma = null
        )
        vm.coreSimulationViewModel.syncFromLeagueState(stateFlow.value)
        return vm
    }
}
