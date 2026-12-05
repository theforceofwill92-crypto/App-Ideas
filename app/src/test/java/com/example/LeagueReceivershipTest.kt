package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.components.BlockbusterTradeVetoModal
import com.example.ui.components.FiredForConflictGameOverScreen
import com.example.ui.components.FranchiseSaleAuctionModal
import com.example.ui.components.InterimOwnerModal
import com.example.ui.components.LeagueTakeoverCrisisModal
import com.example.ui.components.OwnerNoConfidenceTribunalModal
import com.example.ui.screens.FranchisesScreen
import com.example.ui.theme.MyApplicationTheme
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
@Config(sdk = [34])
class LeagueReceivershipTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application
    private lateinit var repository: LeagueRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>() as Application
        context.getSharedPreferences("apex_league_data", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("apex_league_settings", Context.MODE_PRIVATE).edit().clear().commit()
        repository = DatabaseModule.provideLeagueRepository(context)
        kotlinx.coroutines.runBlocking { repository.resetLeague() }
    }

    @Test
    fun takeoverCrisisAndWeeklyDrainAndSlashPayrollWorkEndToEnd() {
        val teams = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val cities = InitialLeagueData.getDefaultCities()
        val smallTeam = teams.first { it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL }

        val (crisisState, crisisHeadline) = LeagueReceivershipEngine.triggerTakeoverCrisis(
            state = LeagueReceivershipState(),
            franchises = teams,
            reason = ReceivershipTriggerReason.RSN_COLLAPSE_BANKRUPTCY,
            seasonYear = 2026,
            weekNumber = 5,
            preferredFranchiseId = smallTeam.id
        )
        assertNotNull(crisisHeadline)
        assertNotNull(crisisState.activeTakeoverCrisis)
        assertEquals(smallTeam.id, crisisState.activeTakeoverCrisis!!.franchiseId)

        // Assuming receivership sets isLeagueOwned = true and creates 8-12 week record
        val (recState, ownedTeams, assumeHeadline) = LeagueReceivershipEngine.assumeReceivership(
            state = crisisState,
            franchises = teams,
            seasonYear = 2026,
            weekNumber = 5,
            targetWeeksOverride = 8,
            random = Random(12)
        )
        assertNotNull(assumeHeadline)
        assertNull(recState.activeTakeoverCrisis)
        val takenOverTeam = ownedTeams.first { it.id == smallTeam.id }
        assertTrue(takenOverTeam.isLeagueOwned)

        // Week 1 tick before Slash Payroll: -$1M cash, -2 Owner Approval
        val privateOwnerBefore = ownedTeams.first { !it.isLeagueOwned }.ownership.ownerApproval
        val tick1 = LeagueReceivershipEngine.tickWeeklyReceivership(
            state = recState,
            franchises = ownedTeams,
            cities = cities,
            seasonYear = 2026,
            weekNumber = 6,
            random = Random(99)
        )
        assertEquals(1L, tick1.weeklyCashLossMillions)
        assertEquals(-2, tick1.ownerApprovalDelta)
        val privateOwnerAfter = tick1.updatedFranchises.first { !it.isLeagueOwned }.ownership.ownerApproval
        assertEquals(privateOwnerBefore - 2, privateOwnerAfter)
        assertEquals(1, tick1.updatedState.recordsByFranchiseId[smallTeam.id]!!.weeksInReceivership)

        // Slash Payroll stops weekly $1M loss and cuts sale value by -15%
        val (slashedState, slashedTeams, slashHeadline) = LeagueReceivershipEngine.slashPayroll(
            state = tick1.updatedState,
            franchises = tick1.updatedFranchises,
            franchiseId = smallTeam.id
        )
        assertNotNull(slashHeadline)
        assertTrue(slashedState.recordsByFranchiseId[smallTeam.id]!!.payrollSlashed)
        assertEquals(0.85, slashedState.recordsByFranchiseId[smallTeam.id]!!.saleValueMultiplier, 0.001)
        assertTrue(slashedTeams.first { it.id == smallTeam.id }.annualPayrollMillions < takenOverTeam.annualPayrollMillions)

        // Next week tick after Slash Payroll -> $0M cash loss, still -2 Owner Approval conflict drain
        val tick2 = LeagueReceivershipEngine.tickWeeklyReceivership(
            state = slashedState,
            franchises = slashedTeams,
            cities = cities,
            seasonYear = 2026,
            weekNumber = 7,
            random = Random(99)
        )
        assertEquals(0L, tick2.weeklyCashLossMillions)
        assertEquals(-2, tick2.ownerApprovalDelta)
    }

    @Test
    fun blockbusterTradeVetoPreservesValueAndAppliesPenalties() {
        val teams = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).mapIndexed { idx, team ->
            if (idx == 0) team.copy(marketTier = TravelFatigueMarketEngine.MARKET_TIER_SMALL)
            else if (idx == 1) team.copy(marketTier = TravelFatigueMarketEngine.MARKET_TIER_BIG)
            else team
        }
        val (_, crisisTeams, _) = LeagueReceivershipEngine.assumeReceivership(
            state = LeagueReceivershipEngine.triggerTakeoverCrisis(
                state = LeagueReceivershipState(),
                franchises = teams,
                reason = ReceivershipTriggerReason.STADIUM_FAILURE_DEFAULT,
                seasonYear = 2026,
                weekNumber = 4,
                preferredFranchiseId = teams[0].id
            ).first,
            franchises = teams,
            seasonYear = 2026,
            weekNumber = 4,
            targetWeeksOverride = 9
        ).let { (st, fr, hl) -> Triple(st, fr, hl) }

        val vetoEvent = LeagueReceivershipEngine.buildBlockbusterPoachEvent(
            receivershipTeam = crisisTeams[0],
            franchises = crisisTeams,
            seasonYear = 2026,
            weekNumber = 6
        )
        assertNotNull(vetoEvent)
        val pendingState = LeagueReceivershipState(
            recordsByFranchiseId = mapOf(
                crisisTeams[0].id to FranchiseReceivershipRecord(
                    franchiseId = crisisTeams[0].id,
                    franchiseName = crisisTeams[0].teamFullName,
                    reason = ReceivershipTriggerReason.STADIUM_FAILURE_DEFAULT,
                    startedYear = 2026,
                    startedWeek = 4,
                    weeksInReceivership = 2,
                    auctionTargetWeeks = 9
                )
            ),
            activeBlockbusterVeto = vetoEvent
        )

        val unionBefore = LaborUnionAgreement(unionSatisfaction = 72)
        val bigMarketBefore = crisisTeams[1].ownership.ownerApproval
        val vetoed = LeagueReceivershipEngine.resolveBlockbusterVeto(
            state = pendingState,
            franchises = crisisTeams,
            unionAgreement = unionBefore,
            choice = BlockbusterVetoChoice.VETO_TRADE
        )
        assertNull(vetoed.updatedState.activeBlockbusterVeto)
        assertEquals(1.0, vetoed.updatedState.recordsByFranchiseId[crisisTeams[0].id]!!.saleValueMultiplier, 0.001)
        assertEquals(62, vetoed.updatedUnion.unionSatisfaction) // -10 Union Happiness
        assertEquals(bigMarketBefore - 10, vetoed.updatedFranchises[1].ownership.ownerApproval) // -10 Big Market Approval
    }

    @Test
    fun saleAuctionTriggersAfterTargetWeeksAndSupportsAllThreeBuyers() {
        val teams = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val cities = InitialLeagueData.getDefaultCities()
        val smallTeam = teams.first { it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL }

        val (crisisState, _) = LeagueReceivershipEngine.triggerTakeoverCrisis(
            state = LeagueReceivershipState(),
            franchises = teams,
            reason = ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL,
            seasonYear = 2026,
            weekNumber = 1,
            preferredFranchiseId = smallTeam.id
        )
        var (recState, ownedTeams, _) = LeagueReceivershipEngine.assumeReceivership(
            state = crisisState,
            franchises = teams,
            seasonYear = 2026,
            weekNumber = 1,
            targetWeeksOverride = 8
        )

        repeat(8) { wk ->
            val tick = LeagueReceivershipEngine.tickWeeklyReceivership(
                state = recState,
                franchises = ownedTeams,
                cities = cities,
                seasonYear = 2026,
                weekNumber = wk + 2,
                random = Random(100)
            )
            recState = tick.updatedState
            ownedTeams = tick.updatedFranchises
        }
        val auction = recState.activeSaleAuction
        assertNotNull("Sale auction must open after 8 target weeks", auction)
        assertTrue(auction!!.relocationCityOptions.isNotEmpty())

        // Buyer 1: Local Buyer -> $280M, +15 Fan Sentiment, stays in city
        val localOutcome = LeagueReceivershipEngine.resolveFranchiseSaleAuction(
            state = recState,
            franchises = ownedTeams,
            cities = cities,
            ruleBook = LeagueRuleBook(),
            buyer = FranchiseSaleBuyerType.LOCAL_BUYER
        )
        assertTrue(localOutcome.success)
        assertEquals(280L, localOutcome.cashProceedsMillions)
        assertEquals(15, localOutcome.fanSentimentDelta)
        assertNull(localOutcome.relocatedTeamId)
        assertFalse(localOutcome.updatedFranchises.first { it.id == smallTeam.id }.isLeagueOwned)

        // Buyer 2: Relocation Tycoon -> $450M, +15 Owner Approval, moves team to new city
        val relocOutcome = LeagueReceivershipEngine.resolveFranchiseSaleAuction(
            state = recState,
            franchises = ownedTeams,
            cities = cities,
            ruleBook = LeagueRuleBook(),
            buyer = FranchiseSaleBuyerType.RELOCATION_TYCOON
        )
        assertTrue(relocOutcome.success)
        assertEquals(450L, relocOutcome.cashProceedsMillions)
        assertEquals(15, relocOutcome.ownerApprovalDelta)
        assertEquals(smallTeam.id, relocOutcome.relocatedTeamId)
        val movedTeam = relocOutcome.updatedFranchises.first { it.id == smallTeam.id }
        assertNotEquals(smallTeam.cityId, movedTeam.cityId)
        assertFalse(movedTeam.isLeagueOwned)

        // Buyer 3: Aggressive Tech Billionaire -> $380M, +TV Hype, high future scandal risk
        val techOutcome = LeagueReceivershipEngine.resolveFranchiseSaleAuction(
            state = recState,
            franchises = ownedTeams,
            cities = cities,
            ruleBook = LeagueRuleBook(),
            buyer = FranchiseSaleBuyerType.AGGRESSIVE_TECH_BILLIONAIRE
        )
        assertTrue(techOutcome.success)
        assertEquals(380L, techOutcome.cashProceedsMillions)
        val techTeam = techOutcome.updatedFranchises.first { it.id == smallTeam.id }
        assertFalse(techTeam.isLeagueOwned)
        assertTrue(techTeam.tvHypeBonus >= LeagueReceivershipEngine.TECH_BILLIONAIRE_TV_HYPE_BONUS)
        assertTrue(techTeam.ownerScandalRisk >= LeagueReceivershipEngine.TECH_BILLIONAIRE_SCANDAL_RISK)

        // Verify tvHypeBonus visibly elevates schedule hypeScore
        val otherTeam = techOutcome.updatedFranchises.first { it.id != smallTeam.id }
        val baseTeam = smallTeam.copy(tvHypeBonus = 0)
        val baseHype = ScheduleCalendarEngine.computeDynamicHypeScore(
            homeTeam = baseTeam,
            awayTeam = otherTeam
        )
        val boostedHype = ScheduleCalendarEngine.computeDynamicHypeScore(
            homeTeam = techTeam,
            awayTeam = otherTeam
        )
        assertTrue("TV hype bonus must boost game hypeScore", boostedHype > baseHype)
    }

    @Test
    fun repositoryRoundTripPersistsReceivershipFieldsAndState() {
        val teams = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).mapIndexed { i, f ->
            if (i == 0) f.copy(isLeagueOwned = true, ownerScandalRisk = 61, tvHypeBonus = 12) else f
        }
        val restoredTeams = repository.deserializeFranchises(repository.serializeFranchises(teams))
        assertTrue(restoredTeams[0].isLeagueOwned)
        assertEquals(61, restoredTeams[0].ownerScandalRisk)
        assertEquals(12, restoredTeams[0].tvHypeBonus)
        assertFalse(restoredTeams[1].isLeagueOwned)

        val state = LeagueReceivershipState(
            recordsByFranchiseId = mapOf(
                teams[0].id to FranchiseReceivershipRecord(
                    franchiseId = teams[0].id,
                    franchiseName = teams[0].teamFullName,
                    reason = ReceivershipTriggerReason.RSN_COLLAPSE_BANKRUPTCY,
                    startedYear = 2026,
                    startedWeek = 5,
                    weeksInReceivership = 4,
                    auctionTargetWeeks = 10,
                    payrollSlashed = true,
                    saleValueMultiplier = 0.85,
                    cumulativeOperatingLossMillions = 34L,
                    poachCheckAttempted = true
                )
            ),
            triggeredReasonYears = setOf("RSN_COLLAPSE_BANKRUPTCY_y2026"),
            lastHeadline = "Test persisted headline"
        )
        repository.saveLeagueReceivershipState(state)
        val loaded = repository.loadLeagueReceivershipState()
        assertNotNull(loaded)
        assertEquals(state.lastHeadline, loaded!!.lastHeadline)
        assertEquals(state.triggeredReasonYears, loaded.triggeredReasonYears)
        val rec = loaded.recordsByFranchiseId[teams[0].id]
        assertNotNull(rec)
        assertTrue(rec!!.payrollSlashed)
        assertEquals(4, rec.weeksInReceivership)
        assertEquals(0.85, rec.saleValueMultiplier, 0.001)
    }

    @Test
    fun viewModelAndUiDisplayInterimOwnerAndSaleAuctionFlows() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val targetTeam = vm.uiState.value.franchises.first {
            it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL
        }
        val cashBefore = vm.uiState.value.cashReservesMillions
        assertTrue(vm.triggerTakeoverCrisis(ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL, targetTeam.id))

        composeTestRule.setContent {
            MyApplicationTheme {
                val state by vm.uiState.collectAsState()
                FranchisesScreen(uiState = state, viewModel = vm)

                val interimTeam = state.receivershipState.showInterimOwnerFranchiseId?.let { id ->
                    state.franchises.firstOrNull { it.id == id && it.isLeagueOwned }
                }
                if (interimTeam != null) {
                    InterimOwnerModal(
                        franchise = interimTeam,
                        record = state.receivershipState.recordsByFranchiseId[interimTeam.id],
                        cashReservesMillions = state.cashReservesMillions,
                        fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                        activeBlockbusterVeto = state.receivershipState.activeBlockbusterVeto,
                        onSlashPayroll = { vm.slashReceivershipPayroll(interimTeam.id) },
                        onAppointBlindTrust = { vm.appointIndependentBlindTrust(interimTeam.id) },
                        onRecuseFromDraftLottery = { vm.recuseFromDraftLottery(interimTeam.id) },
                        onTriggerPoachCheck = { vm.triggerBlockbusterPoachForTeam(interimTeam.id) },
                        onResolveBlockbusterVeto = { vm.resolveBlockbusterVeto(it) },
                        onOpenSaleAuction = { vm.openSaleAuctionForTeam(interimTeam.id) },
                        onDismiss = { vm.openInterimOwnerModal(null) }
                    )
                }
                state.receivershipState.activeSaleAuction?.let { auction ->
                    FranchiseSaleAuctionModal(
                        auction = auction,
                        onSelectRelocationCity = { vm.selectAuctionRelocationCity(it) },
                        onSelectBuyer = { vm.resolveFranchiseSaleAuction(it) }
                    )
                }
                state.receivershipState.activeBlockbusterVeto?.takeIf { interimTeam == null }?.let { veto ->
                    BlockbusterTradeVetoModal(
                        event = veto,
                        onSelectChoice = { vm.resolveBlockbusterVeto(it) }
                    )
                }
                state.receivershipState.activeTakeoverCrisis?.let { crisis ->
                    LeagueTakeoverCrisisModal(
                        event = crisis,
                        cashReservesMillions = state.cashReservesMillions,
                        onAssumeReceivership = { vm.assumeLeagueReceivership(targetWeeksOverride = 8) }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Takeover crisis modal displayed -> click Assume League Receivership (-$30M)
        composeTestRule.onNodeWithTag("modal_league_takeover_crisis").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_assume_receivership").performClick()
        composeTestRule.waitForIdle()
        assertEquals(cashBefore - 30L, vm.uiState.value.cashReservesMillions)
        assertTrue(vm.uiState.value.franchises.first { it.id == targetTeam.id }.isLeagueOwned)

        // 2. Interim Owner button appears on that franchise card -> click to open InterimOwnerModal
        composeTestRule.onNodeWithTag("franchises_screen_content")
            .performScrollToNode(hasTestTag("btn_interim_owner_${targetTeam.id}"))
        composeTestRule.onNodeWithTag("btn_interim_owner_${targetTeam.id}")
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("modal_interim_owner").assertIsDisplayed()

        // Slash Payroll + trigger Blockbuster Trade Veto inside Interim Owner Desk
        composeTestRule.onNodeWithTag("btn_interim_slash_payroll").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.receivershipState.recordsByFranchiseId[targetTeam.id]!!.payrollSlashed)

        composeTestRule.onNodeWithTag("btn_interim_poach_check").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_blockbuster_trade_veto").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_veto_blockbuster_trade").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_close_interim_owner").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Advance weeks until Franchise Sale Auction triggers at 8 weeks (resolving any regular-season blocker along the way)
        var guard = 0
        while (vm.uiState.value.receivershipState.activeSaleAuction == null && guard < 16) {
            val s = vm.uiState.value
            when {
                s.activeDilemma != null -> vm.resolveDilemma(0)
                s.seasonScheduleState.activeFlexDemand != null -> vm.resolveNetworkFlexDemand(approve = true)
                s.endorsementCrisis.isModalActive -> {
                    val path = EndorsementCrisisPath.entries.first { it.stageNumber == (s.endorsementCrisis.activeStage ?: 1) }
                    vm.resolveEndorsementCrisisChoice(path)
                }
                s.rsnCrisis.isModalActive -> {
                    val path = RsnCrisisPath.entries.first { it.stageNumber == (s.rsnCrisis.activeStage ?: 1) }
                    vm.resolveRsnCrisisChoice(path)
                }
                else -> vm.advanceWeek()
            }
            guard++
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("modal_franchise_sale_auction").assertIsDisplayed()
        composeTestRule.onAllNodesWithTag("btn_auction_buyer_local_buyer").assertCountEquals(1)
        composeTestRule.onAllNodesWithTag("btn_auction_buyer_relocation_tycoon").assertCountEquals(1)
        composeTestRule.onAllNodesWithTag("btn_auction_buyer_aggressive_tech_billionaire").assertCountEquals(1)

        // Select Local Buyer -> $280M * 0.85 = $238M proceeds and exits receivership
        composeTestRule.onNodeWithTag("btn_auction_buyer_local_buyer")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertFalse(vm.uiState.value.franchises.first { it.id == targetTeam.id }.isLeagueOwned)
        assertNull(vm.uiState.value.receivershipState.activeSaleAuction)
    }

    @Test
    fun conflictMeterEscalationsBlindTrustAndLotteryRecusalWorkAccurately() {
        val teams = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).mapIndexed { idx, team ->
            when (idx) {
                0 -> team.copy(
                    wins = 1,
                    losses = 15,
                    pointsFor = 900,
                    pointsAgainst = 1200,
                    rosterRating = 68,
                    marketTier = TravelFatigueMarketEngine.MARKET_TIER_SMALL
                )
                1 -> team.copy(marketTier = TravelFatigueMarketEngine.MARKET_TIER_BIG)
                else -> team
            }
        }
        val cities = InitialLeagueData.getDefaultCities()
        val (crisisState, _) = LeagueReceivershipEngine.triggerTakeoverCrisis(
            state = LeagueReceivershipState(),
            franchises = teams,
            reason = ReceivershipTriggerReason.RSN_COLLAPSE_BANKRUPTCY,
            seasonYear = 2026,
            weekNumber = 1,
            preferredFranchiseId = teams[0].id
        )
        var (recState, ownedTeams, _) = LeagueReceivershipEngine.assumeReceivership(
            state = crisisState,
            franchises = teams,
            seasonYear = 2026,
            weekNumber = 1,
            targetWeeksOverride = 12
        )

        // +1.5/wk baseline tick
        val tick1 = LeagueReceivershipEngine.tickWeeklyReceivership(
            state = recState,
            franchises = ownedTeams,
            cities = cities,
            seasonYear = 2026,
            weekNumber = 2,
            random = Random(99)
        )
        recState = tick1.updatedState
        ownedTeams = tick1.updatedFranchises
        assertEquals(1.5, ownedTeams[0].conflictMeter, 0.001)
        assertEquals(1, ownedTeams[0].weeksHeld)

        // +6 win
        val winRes = LeagueReceivershipEngine.recordGameWinConflicts(recState, ownedTeams, listOf(ownedTeams[0].id))
        recState = winRes.first
        ownedTeams = winRes.second
        assertEquals(7.5, ownedTeams[0].conflictMeter, 0.001)

        // +8 prime-time TV flex
        val flexRes = LeagueReceivershipEngine.recordPrimeTimeFlexConflict(recState, ownedTeams, setOf(ownedTeams[0].id))
        recState = flexRes.first
        ownedTeams = flexRes.second
        assertEquals(15.5, ownedTeams[0].conflictMeter, 0.001)

        // +15 trade veto
        val vetoRes = LeagueReceivershipEngine.recordTradeVetoConflict(recState, ownedTeams, setOf(ownedTeams[0].id, ownedTeams[1].id))
        recState = vetoRes.first
        ownedTeams = vetoRes.second
        assertEquals(30.5, ownedTeams[0].conflictMeter, 0.001)
        assertEquals(0.0, ownedTeams[1].conflictMeter, 0.001)

        // +20 top-3 Draft Lottery pick
        val top3Lottery = listOf(
            DraftLotteryResult(
                franchiseId = ownedTeams[0].id,
                franchiseName = ownedTeams[0].teamFullName,
                conference = ownedTeams[0].conference,
                regularSeasonWinPct = 0.250,
                preLotterySeed = 1,
                finalDraftPick = 2,
                lotteryOddsPct = 24.0,
                spotMovement = -1
            )
        )
        val lotRes = LeagueReceivershipEngine.applyDraftLotteryConflictIfTop3(recState, ownedTeams, top3Lottery, 2026)
        recState = lotRes.first
        ownedTeams = lotRes.second
        assertEquals(50.5, ownedTeams[0].conflictMeter, 0.001)

        // Appoint Independent Blind Trust (-$4M cash, halves weekly growth to +0.75/wk)
        val trustOutcome = LeagueReceivershipEngine.appointIndependentBlindTrust(recState, ownedTeams, ownedTeams[0].id, 60L)
        assertTrue(trustOutcome.success)
        assertEquals(4L, trustOutcome.cashCostMillions)
        recState = trustOutcome.updatedState
        ownedTeams = trustOutcome.updatedFranchises
        assertTrue(ownedTeams[0].hasBlindTrust)

        val tick2 = LeagueReceivershipEngine.tickWeeklyReceivership(
            state = recState,
            franchises = ownedTeams,
            cities = cities,
            seasonYear = 2026,
            weekNumber = 3,
            random = Random(99)
        )
        recState = tick2.updatedState
        ownedTeams = tick2.updatedFranchises
        assertEquals(51.25, ownedTeams[0].conflictMeter, 0.001)
        assertEquals(2, ownedTeams[0].weeksHeld)

        // Recuse from Draft Lottery (-12 conflict, caps draft pick at #5)
        val recuseOutcome = LeagueReceivershipEngine.recuseFromDraftLottery(recState, ownedTeams, ownedTeams[0].id)
        assertTrue(recuseOutcome.success)
        ownedTeams = recuseOutcome.updatedFranchises
        assertTrue(ownedTeams[0].recusedFromDraftLottery)
        assertEquals(39.25, ownedTeams[0].conflictMeter, 0.001)

        val offseasonSession = OffSeasonEngine.createOffSeasonSession(
            year = 2027,
            franchises = ownedTeams,
            sportType = SportType.BASKETBALL,
            ruleBook = LeagueRuleBook(),
            initialParity = 75,
            autoCompleteDraft = false
        )
        val recusedTeamPick = offseasonSession.lotteryResults.first { it.franchiseId == ownedTeams[0].id }.finalDraftPick
        assertTrue("Recused league-owned team must be capped at pick #5 or later (got #$recusedTeamPick)", recusedTeamPick >= 5)
    }

    @Test
    fun tribunalSurvivalLossBribeAndPersistenceWorkEndToEnd() {
        val teams = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val cities = InitialLeagueData.getDefaultCities()
        val ownedId = teams[0].id

        // Case A: High Big & Small Market owner approvals + weeksHeld > 16 -> survives vote
        val highApprovalTeams = teams.mapIndexed { idx, team ->
            if (idx == 0) {
                team.copy(isLeagueOwned = true, conflictMeter = 82.0, weeksHeld = 17, marketTier = TravelFatigueMarketEngine.MARKET_TIER_SMALL)
            } else {
                team.copy(
                    marketTier = if (idx % 2 == 0) TravelFatigueMarketEngine.MARKET_TIER_SMALL else TravelFatigueMarketEngine.MARKET_TIER_BIG,
                    ownership = team.ownership.copy(ownerApproval = 92)
                )
            }
        }
        val baseState = LeagueReceivershipState(
            recordsByFranchiseId = mapOf(
                ownedId to FranchiseReceivershipRecord(
                    franchiseId = ownedId,
                    franchiseName = highApprovalTeams[0].teamFullName,
                    reason = ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL,
                    startedYear = 2026,
                    startedWeek = 1,
                    weeksInReceivership = 17,
                    auctionTargetWeeks = 10,
                    conflictMeter = 82.0,
                    weeksHeld = 17
                )
            )
        )
        val (surviveTribunalState, surviveHeadline) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
            state = baseState,
            franchises = highApprovalTeams,
            cashReservesMillions = 80L,
            fullSeasonWeeks = 16,
            seasonYear = 2027,
            weekNumber = 1
        )
        assertNotNull(surviveHeadline)
        assertNotNull(surviveTribunalState.activeTribunal)
        assertTrue(surviveTribunalState.activeTribunal!!.survivedVote)

        val surviveOutcome = LeagueReceivershipEngine.resolveNoConfidenceTribunal(
            state = surviveTribunalState,
            franchises = highApprovalTeams,
            cities = cities,
            choice = TribunalResolutionChoice.SURVIVE_VOTE,
            cashReservesMillions = 80L,
            seasonYear = 2027,
            weekNumber = 1
        )
        assertTrue(surviveOutcome.success)
        assertFalse(surviveOutcome.firedForConflict)
        assertNotNull(surviveOutcome.updatedState.activeSaleAuction)

        // Case B: Low Big & Small Market approvals + conflictMeter >= 100 -> loses vote -> $25M bribe forces immediate sale
        val lowApprovalTeams = teams.mapIndexed { idx, team ->
            if (idx == 0) {
                team.copy(isLeagueOwned = true, conflictMeter = 100.0, weeksHeld = 6)
            } else {
                team.copy(
                    marketTier = if (idx % 2 == 0) TravelFatigueMarketEngine.MARKET_TIER_SMALL else TravelFatigueMarketEngine.MARKET_TIER_BIG,
                    ownership = team.ownership.copy(ownerApproval = 48)
                )
            }
        }
        val (lostTribunalState, _) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
            state = baseState,
            franchises = lowApprovalTeams,
            cashReservesMillions = 60L,
            fullSeasonWeeks = 16,
            seasonYear = 2026,
            weekNumber = 6
        )
        val lostTribunal = lostTribunalState.activeTribunal!!
        assertFalse(lostTribunal.survivedVote)
        assertTrue(lostTribunal.canAffordBribe)

        // Persistence round-trip check for tribunal + conflict fields
        val restoredTeams = repository.deserializeFranchises(
            repository.serializeFranchises(
                listOf(lowApprovalTeams[0].copy(hasBlindTrust = true, recusedFromDraftLottery = true))
            )
        )
        assertEquals(100.0, restoredTeams[0].conflictMeter, 0.001)
        assertEquals(6, restoredTeams[0].weeksHeld)
        assertTrue(restoredTeams[0].hasBlindTrust)
        assertTrue(restoredTeams[0].recusedFromDraftLottery)

        repository.saveLeagueReceivershipState(lostTribunalState)
        val loadedTribunalState = repository.loadLeagueReceivershipState()
        assertNotNull(loadedTribunalState?.activeTribunal)
        assertEquals(lostTribunal.franchiseId, loadedTribunalState!!.activeTribunal!!.franchiseId)
        assertFalse(loadedTribunalState.activeTribunal!!.survivedVote)

        val bribeOutcome = LeagueReceivershipEngine.resolveNoConfidenceTribunal(
            state = lostTribunalState,
            franchises = lowApprovalTeams,
            cities = cities,
            choice = TribunalResolutionChoice.EMERGENCY_BRIBE,
            cashReservesMillions = 60L,
            seasonYear = 2026,
            weekNumber = 6
        )
        assertTrue(bribeOutcome.success)
        assertEquals(-25L, bribeOutcome.cashDeltaMillions)
        assertTrue(bribeOutcome.forcedImmediateAuction)
        assertNotNull(bribeOutcome.updatedState.activeSaleAuction)

        // Case C: Accept Dismissal -> Fired for Conflict of Interest Game Over state
        val firedOutcome = LeagueReceivershipEngine.resolveNoConfidenceTribunal(
            state = lostTribunalState,
            franchises = lowApprovalTeams,
            cities = cities,
            choice = TribunalResolutionChoice.ACCEPT_DISMISSAL,
            cashReservesMillions = 10L,
            seasonYear = 2026,
            weekNumber = 6
        )
        assertTrue(firedOutcome.success)
        assertTrue(firedOutcome.firedForConflict)
        assertTrue(firedOutcome.updatedState.isFiredForConflictOfInterest)
    }

    @Test
    fun tribunalAndInterimGovernanceUiFlowsWorkEndToEnd() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val smallTeam = vm.uiState.value.franchises.first {
            it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL
        }
        assertTrue(vm.triggerTakeoverCrisis(ReceivershipTriggerReason.RSN_COLLAPSE_BANKRUPTCY, smallTeam.id))
        vm.assumeLeagueReceivership(targetWeeksOverride = 10)
        vm.openInterimOwnerModal(smallTeam.id)

        val activeVmHolder = androidx.compose.runtime.mutableStateOf(vm)

        composeTestRule.setContent {
            val currentVm = activeVmHolder.value
            MyApplicationTheme {
                val state by currentVm.uiState.collectAsState()
                if (state.receivershipState.isFiredForConflictOfInterest) {
                    FiredForConflictGameOverScreen(
                        leagueName = state.leagueName,
                        seasonYear = state.currentYear,
                        summaryHeadline = state.receivershipState.firedSummaryHeadline,
                        onStartNewLeague = { currentVm.toggleNewLeagueDialog(true) }
                    )
                } else {
                    FranchisesScreen(uiState = state, viewModel = currentVm)
                    val activeTribunal = state.receivershipState.activeTribunal
                    val interimTeam = state.receivershipState.showInterimOwnerFranchiseId?.let { id ->
                        state.franchises.firstOrNull { it.id == id && it.isLeagueOwned }
                    }
                    if (activeTribunal != null) {
                        OwnerNoConfidenceTribunalModal(
                            tribunal = activeTribunal,
                            cashReservesMillions = state.cashReservesMillions,
                            onResolve = { currentVm.resolveOwnerNoConfidenceTribunal(it) }
                        )
                    } else if (interimTeam != null) {
                        InterimOwnerModal(
                            franchise = interimTeam,
                            record = state.receivershipState.recordsByFranchiseId[interimTeam.id],
                            cashReservesMillions = state.cashReservesMillions,
                            fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                            activeBlockbusterVeto = state.receivershipState.activeBlockbusterVeto,
                            onSlashPayroll = { currentVm.slashReceivershipPayroll(interimTeam.id) },
                            onAppointBlindTrust = { currentVm.appointIndependentBlindTrust(interimTeam.id) },
                            onRecuseFromDraftLottery = { currentVm.recuseFromDraftLottery(interimTeam.id) },
                            onTriggerPoachCheck = { currentVm.triggerBlockbusterPoachForTeam(interimTeam.id) },
                            onResolveBlockbusterVeto = { currentVm.resolveBlockbusterVeto(it) },
                            onOpenSaleAuction = { currentVm.openSaleAuctionForTeam(interimTeam.id) },
                            onDismiss = { currentVm.openInterimOwnerModal(null) }
                        )
                    }
                    state.receivershipState.activeSaleAuction?.let { auction ->
                        FranchiseSaleAuctionModal(
                            auction = auction,
                            onSelectRelocationCity = { currentVm.selectAuctionRelocationCity(it) },
                            onSelectBuyer = { currentVm.resolveFranchiseSaleAuction(it) }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Interim Owner modal shows Conflict Meter, Blind Trust, and Draft Lottery Recusal buttons
        composeTestRule.onNodeWithTag("modal_interim_owner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conflict_meter_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_appoint_blind_trust").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.franchises.first { it.id == smallTeam.id }.hasBlindTrust)

        composeTestRule.onNodeWithTag("btn_recuse_draft_lottery").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.franchises.first { it.id == smallTeam.id }.recusedFromDraftLottery)
        composeTestRule.onNodeWithTag("btn_close_interim_owner").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // 2. Persist a lost Owner Vote of No Confidence tribunal & test $25M Emergency Bribe -> Forced Franchise Sale Auction
        val lowApprovalTeams = vm.uiState.value.franchises.map { team ->
            if (team.id == smallTeam.id) team.copy(conflictMeter = 100.0, weeksHeld = 8)
            else team.copy(ownership = team.ownership.copy(ownerApproval = 55))
        }
        val (lostTribunalState, _) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
            state = vm.uiState.value.receivershipState,
            franchises = lowApprovalTeams,
            cashReservesMillions = vm.uiState.value.cashReservesMillions,
            fullSeasonWeeks = vm.uiState.value.ruleBook.regularSeasonWeeks,
            seasonYear = vm.uiState.value.currentYear,
            weekNumber = vm.uiState.value.currentWeek
        )
        assertNotNull(lostTribunalState.activeTribunal)
        assertFalse(lostTribunalState.activeTribunal!!.survivedVote)

        kotlinx.coroutines.runBlocking {
            repository.saveLeagueReceivershipState(lostTribunalState)
        }
        val bribeVm = LeagueViewModel(context)
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            bribeVm.uiState.value.receivershipState.activeTribunal != null
        }
        val cashBeforeBribe = bribeVm.uiState.value.cashReservesMillions
        activeVmHolder.value = bribeVm
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("modal_owner_no_confidence_tribunal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_tribunal_dividend_bribe").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(cashBeforeBribe - 25L, bribeVm.uiState.value.cashReservesMillions)
        composeTestRule.onNodeWithTag("modal_franchise_sale_auction").assertIsDisplayed()

        // 3. Persist lost tribunal again & test Accept Removal -> Fired for Conflict of Interest Game Over -> Start New League
        kotlinx.coroutines.runBlocking {
            repository.saveLeagueReceivershipState(lostTribunalState)
        }
        val firedVm = LeagueViewModel(context)
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            firedVm.uiState.value.receivershipState.activeTribunal != null
        }
        activeVmHolder.value = firedVm
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("modal_owner_no_confidence_tribunal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_tribunal_accept_dismissal").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertTrue(firedVm.uiState.value.receivershipState.isFiredForConflictOfInterest)
        composeTestRule.onNodeWithTag("screen_fired_for_conflict_of_interest").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_fired_start_new_league").performClick()
        composeTestRule.waitForIdle()
        assertTrue(firedVm.uiState.value.showNewLeagueDialog)
    }
}
