package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.components.RivalMergerNegotiationModal
import com.example.ui.components.RivalWatchModal
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RivalLeagueTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun samplePool(): List<FreeAgentPlayer> = listOf(
        FreeAgentPlayer("fa_1", "Marcus Sterling", "PG", 91, 26, "Floor General", 5, 22L, 3, "Boston Royals", "All-League Guard"),
        FreeAgentPlayer("fa_2", "Devon Vance", "SF", 88, 27, "Two-Way Wing", 6, 19L, 3, "Chicago Titans", "Lockdown Scorer"),
        FreeAgentPlayer("fa_3", "Tariq Boone", "C", 85, 25, "Rim Anchor", 4, 16L, 3, "Miami Sharks", "Double-Double Machine"),
        FreeAgentPlayer("fa_4", "Caleb Mercer", "SG", 79, 28, "Sharpshooter", 7, 9L, 2, "Denver Peaks", "Perimeter Threat"),
        FreeAgentPlayer("fa_5", "Julian Cruz", "PF", 73, 29, "Stretch Four", 8, 5L, 1, "Seattle Reign", "Veteran Glue Guy")
    )

    @Test
    fun offseasonPoachingTargetsOneToThreeHighRatedFreeAgentsBasedOnCapitalAndHype() {
        val pool = samplePool()

        // High capital & hype -> poaches 3 top-rated players
        val strongRival = RivalLeagueEngine.createDefaultRivalLeague(SportType.BASKETBALL).copy(
            capital = 140L,
            hype = 76
        )
        val highResult = RivalLeagueEngine.processOffseasonPoaching(
            rivalLeague = strongRival,
            freeAgentPool = pool,
            seasonYear = 2026
        )
        assertEquals(3, highResult.newlyPoachedPlayers.size)
        assertEquals(listOf("fa_1", "fa_2", "fa_3"), highResult.newlyPoachedPlayers.map { it.id })
        assertEquals(3, highResult.updatedRivalLeague.poachedPlayers.size)
        assertEquals(2, highResult.updatedFreeAgentPool.size)
        assertTrue(highResult.updatedFreeAgentPool.none { it.id in setOf("fa_1", "fa_2", "fa_3") })
        assertTrue(highResult.updatedRivalLeague.capital < strongRival.capital)
        assertTrue(highResult.updatedRivalLeague.hype >= strongRival.hype)

        // Same year repeat does not double-poach
        val repeatResult = RivalLeagueEngine.processOffseasonPoaching(
            rivalLeague = highResult.updatedRivalLeague,
            freeAgentPool = highResult.updatedFreeAgentPool,
            seasonYear = 2026
        )
        assertTrue(repeatResult.newlyPoachedPlayers.isEmpty())
        assertEquals(3, repeatResult.updatedRivalLeague.poachedPlayers.size)

        // Low capital & hype -> poaches 1 top-rated player
        val weakRival = RivalLeagueEngine.createDefaultRivalLeague(SportType.BASKETBALL).copy(
            capital = 30L,
            hype = 25
        )
        val lowResult = RivalLeagueEngine.processOffseasonPoaching(
            rivalLeague = weakRival,
            freeAgentPool = pool,
            seasonYear = 2027
        )
        assertEquals(1, lowResult.newlyPoachedPlayers.size)
        assertEquals("fa_1", lowResult.newlyPoachedPlayers.first().id)
        assertEquals(4, lowResult.updatedFreeAgentPool.size)
    }

    @Test
    fun rivalWatchActionsApplyExactTradeOffsAndFoldReturnsPoachedPlayers() {
        val initialPool = samplePool()
        val poached = RivalLeagueEngine.processOffseasonPoaching(
            rivalLeague = RivalLeagueEngine.createDefaultRivalLeague(SportType.BASKETBALL).copy(
                capital = 160L,
                hype = 70
            ),
            freeAgentPool = initialPool,
            seasonYear = 2026
        )
        assertEquals(3, poached.updatedRivalLeague.poachedPlayers.size)
        assertEquals(2, poached.updatedFreeAgentPool.size)
        assertEquals(90L, poached.updatedRivalLeague.capital)

        // 1. Blacklist Defectors: $0M cash, +7 Owner, -10 Union, drains capital & hype (90 -> 68)
        val afterBlacklist = RivalLeagueEngine.applyRivalWatchAction(
            rivalLeague = poached.updatedRivalLeague,
            action = RivalWatchAction.BLACKLIST_DEFECTORS,
            currentCashMillions = 80L,
            freeAgentPool = poached.updatedFreeAgentPool
        )
        assertTrue(afterBlacklist.success)
        assertFalse(afterBlacklist.didFoldRivalLeague)
        assertEquals(68L, afterBlacklist.updatedRivalLeague.capital)
        assertEquals(0L, afterBlacklist.cashDeltaMillions)
        assertEquals(7, afterBlacklist.ownerApprovalDelta)
        assertEquals(-10, afterBlacklist.unionSatisfactionDelta)
        assertTrue(afterBlacklist.updatedRivalLeague.blacklistedPlayerIds.containsAll(setOf("fa_1", "fa_2", "fa_3")))

        // 2. Counter-Program: -$12M cash, +4 Owner, +2 Union (68 -> 33)
        val afterCounter = RivalLeagueEngine.applyRivalWatchAction(
            rivalLeague = afterBlacklist.updatedRivalLeague,
            action = RivalWatchAction.COUNTER_PROGRAM,
            currentCashMillions = 80L,
            freeAgentPool = afterBlacklist.updatedFreeAgentPool
        )
        assertTrue(afterCounter.success)
        assertFalse(afterCounter.didFoldRivalLeague)
        assertEquals(33L, afterCounter.updatedRivalLeague.capital)
        assertEquals(-12L, afterCounter.cashDeltaMillions)
        assertEquals(4, afterCounter.ownerApprovalDelta)
        assertEquals(2, afterCounter.unionSatisfactionDelta)

        // Insufficient cash rejection check
        val rejected = RivalLeagueEngine.applyRivalWatchAction(
            rivalLeague = afterCounter.updatedRivalLeague,
            action = RivalWatchAction.PROPOSE_MERGER,
            currentCashMillions = 5L,
            freeAgentPool = afterCounter.updatedFreeAgentPool
        )
        assertFalse(rejected.success)

        // 3. Propose Merger folds remaining capital <= 50M (33 -> 0), isActive = false, players returned
        val afterMerger = RivalLeagueEngine.applyRivalWatchAction(
            rivalLeague = afterCounter.updatedRivalLeague,
            action = RivalWatchAction.PROPOSE_MERGER,
            currentCashMillions = 68L,
            freeAgentPool = afterCounter.updatedFreeAgentPool
        )
        assertTrue(afterMerger.success)
        assertTrue(afterMerger.didFoldRivalLeague)
        assertFalse(afterMerger.updatedRivalLeague.isActive)
        assertEquals(0L, afterMerger.updatedRivalLeague.capital)
        assertEquals(0, afterMerger.updatedRivalLeague.hype)
        assertTrue(afterMerger.updatedRivalLeague.poachedPlayers.isEmpty())
        assertEquals(5, afterMerger.updatedFreeAgentPool.size)
        assertEquals(-20L, afterMerger.cashDeltaMillions)
        assertEquals(-6, afterMerger.ownerApprovalDelta)
        assertEquals(9, afterMerger.unionSatisfactionDelta)
    }

    @Test
    fun repositoryPersistsAndLoadsRivalLeagueRoundTrip() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LeagueRepository(context)
        val poached = samplePool().take(2)
        val original = RivalLeagueEngine.createDefaultRivalLeague(SportType.HOCKEY).copy(
            isActive = true,
            capital = 74L,
            hype = 61,
            poachedPlayers = poached,
            blacklistedPlayerIds = setOf("fa_1"),
            lastPoachedSeasonYear = 2027,
            totalPoachesCount = 2,
            mergerAttemptsCount = 1,
            lastOffseasonPoachSummary = "Poached 2 stars",
            lastActionFeedback = "Counter-programmed TV slate"
        )
        repo.saveRivalLeague(original)
        val loaded = repo.loadRivalLeague()
        assertNotNull(loaded)
        assertEquals(original.name, loaded!!.name)
        assertEquals(original.capital, loaded.capital)
        assertEquals(original.hype, loaded.hype)
        assertEquals(original.isActive, loaded.isActive)
        assertEquals(2, loaded.poachedPlayers.size)
        assertEquals(setOf("fa_1"), loaded.blacklistedPlayerIds)
        assertEquals(2027, loaded.lastPoachedSeasonYear)
    }

    @Test
    fun rivalWatchModalExecutesThreeActionsAndFoldsLeagueEndToEnd() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("apex_league_data", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("apex_league_settings", Context.MODE_PRIVATE).edit().clear().commit()

        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // Run a season rollover to confirm ViewModel starts with active rival league
        val startState = vm.uiState.value
        assertTrue(startState.rivalLeague.isActive)
        assertEquals(120L, startState.rivalLeague.capital)

        val initialCash = startState.cashReservesMillions
        val initialOwner = startState.ownerApprovalRating
        val initialUnion = startState.unionAgreement.unionSatisfaction

        vm.openRivalWatchModal(true)
        assertTrue(vm.uiState.value.showRivalWatchModal)

        composeTestRule.setContent {
            MyApplicationTheme {
                val state by vm.uiState.collectAsState()
                if (state.showRivalWatchModal) {
                    RivalWatchModal(
                        rivalLeague = state.rivalLeague,
                        cashReservesMillions = state.cashReservesMillions,
                        ownerApprovalRating = state.ownerApprovalRating,
                        unionHappinessPct = state.unionAgreement.unionSatisfaction,
                        freeAgentPoolSize = state.freeAgentPool.size,
                        onExecuteAction = { action -> vm.performRivalWatchAction(action) },
                        onOpenMergerNegotiation = { vm.openMergerNegotiationModal(true) },
                        onDismiss = { vm.openRivalWatchModal(false) }
                    )
                }
                if (state.showMergerNegotiationModal) {
                    RivalMergerNegotiationModal(
                        rivalLeague = state.rivalLeague,
                        rejectionFeedback = state.lastMergerRejectionFeedback,
                        onSubmitProposal = { proposal -> vm.submitHistoricalMergerProposal(proposal) },
                        onDismiss = { vm.openMergerNegotiationModal(false) }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("rival_watch_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rival_capital_text").assertTextEquals("\$120M")

        // Execute Blacklist Defectors via UI button
        composeTestRule.onNodeWithTag("btn_rival_action_BLACKLIST_DEFECTORS")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(98L, vm.uiState.value.rivalLeague.capital)
        assertEquals((initialOwner + 7).coerceIn(15, 100), vm.uiState.value.ownerApprovalRating)
        assertEquals((initialUnion - 10).coerceIn(10, 100), vm.uiState.value.unionAgreement.unionSatisfaction)

        // Execute Counter-Program via UI button (-35M -> 63M)
        composeTestRule.onNodeWithTag("btn_rival_action_COUNTER_PROGRAM")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(63L, vm.uiState.value.rivalLeague.capital)
        assertEquals(initialCash - 12L, vm.uiState.value.cashReservesMillions)

        // Open Historical Merger Negotiation Modal via Propose Merger button and ratify AFL-NFL Equal Merger
        composeTestRule.onNodeWithTag("btn_rival_action_PROPOSE_MERGER")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rival_merger_negotiation_modal").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_submit_merger_proposal").performClick()
        composeTestRule.waitForIdle()

        assertFalse(vm.uiState.value.rivalLeague.isActive)
        assertEquals(0L, vm.uiState.value.rivalLeague.capital)
        assertEquals(HistoricalMergerOutcomeType.AFL_NFL_EQUAL_MERGER, vm.uiState.value.rivalLeague.lastMergerOutcomeType)
        assertFalse(vm.uiState.value.showMergerNegotiationModal)
        assertFalse(vm.uiState.value.showRivalWatchModal)
    }

    @Test
    fun lowMoraleFromFineGearBanAndShortRestTriggersFlightRiskAndInterventionOrDefection() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("apex_league_data", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("apex_league_settings", Context.MODE_PRIVATE).edit().clear().commit()

        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val team1 = vm.uiState.value.franchises[0]
        val team2 = vm.uiState.value.franchises[1]
        val star1 = team1.roster.maxBy { it.overallRating }
        val star2 = team2.roster.maxBy { it.overallRating }

        // 1. Trigger Flight Risk via FINE, GEAR_BAN, and SHORT_REST_FLEX when rivalLeague.isActive = true
        val afterFine = RivalLeagueEngine.applyStarMoraleImpact(
            franchises = vm.uiState.value.franchises,
            rivalLeague = vm.uiState.value.rivalLeague,
            targetPlayerIds = setOf(star1.id),
            moraleDelta = -45,
            triggerSource = FlightRiskTriggerSource.FINE,
            triggerSummary = "Heavy \$90K Commissioner fine",
            seasonYear = 2026,
            weekNumber = 2
        )
        assertEquals(1, afterFine.newlyFlaggedAlerts.size)
        assertEquals(FlightRiskTriggerSource.FINE, afterFine.newlyFlaggedAlerts.first().triggerSource)
        assertTrue(afterFine.newlyFlaggedAlerts.first().morale < 40)

        val afterGearBan = RivalLeagueEngine.applyStarMoraleImpact(
            franchises = afterFine.updatedFranchises,
            rivalLeague = afterFine.updatedRivalLeague,
            targetFranchiseIds = setOf(team2.id),
            moraleDelta = -44,
            triggerSource = FlightRiskTriggerSource.GEAR_BAN,
            triggerSummary = "Strict arena signature gear ban",
            seasonYear = 2026,
            weekNumber = 3
        )
        assertEquals(1, afterGearBan.newlyFlaggedAlerts.size)
        assertEquals(star2.id, afterGearBan.newlyFlaggedAlerts.first().playerId)
        assertEquals(FlightRiskTriggerSource.GEAR_BAN, afterGearBan.newlyFlaggedAlerts.first().triggerSource)

        // When rivalLeague is folded (isActive = false), morale drop does NOT create flight risk alerts
        val foldedResult = RivalLeagueEngine.applyStarMoraleImpact(
            franchises = vm.uiState.value.franchises,
            rivalLeague = vm.uiState.value.rivalLeague.copy(isActive = false),
            targetPlayerIds = setOf(star1.id),
            moraleDelta = -50,
            triggerSource = FlightRiskTriggerSource.SHORT_REST_FLEX,
            triggerSummary = "Short-rest TV flex",
            seasonYear = 2026,
            weekNumber = 3
        )
        assertTrue(foldedResult.newlyFlaggedAlerts.isEmpty())
        assertTrue(foldedResult.updatedRivalLeague.activeFlightRiskAlerts.isEmpty())

        // 2. Test ViewModel adjudicateDisciplinaryCase triggers Flight Risk Alert and RivalWatchModal intervenes
        val candidateCase1 = vm.uiState.value.disciplinaryState.pendingCases.firstOrNull { caseItem ->
            val team = vm.uiState.value.franchises.firstOrNull { it.id == caseItem.franchiseId }
            val player = team?.roster?.firstOrNull { it.id == caseItem.playerId }
            player != null && !player.isRetired && (player.overallRating >= 80 ||
                team.roster.sortedByDescending { it.overallRating }.take(2).any { it.id == player.id })
        } ?: vm.uiState.value.disciplinaryState.pendingCases.first()

        // Boost player to 85 OVR if needed? No, check first, and if pendingCases only has non-star, use resolveEndorsementCrisisChoice!
        val caseTeam = vm.uiState.value.franchises.first { it.id == candidateCase1.franchiseId }
        val casePlayer = caseTeam.roster.first { it.id == candidateCase1.playerId }
        val (ruledOk, _) = vm.adjudicateDisciplinaryCase(
            incidentId = candidateCase1.id,
            suspensionGames = 2.coerceAtMost(candidateCase1.category.maxGames),
            fineThousands = 120.coerceAtMost(candidateCase1.category.maxFineThousands),
            setNewPrecedent = false,
            commissionerNote = "Zero tolerance deterrent fine"
        )
        assertTrue(ruledOk)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // Also test GEAR_BAN via Endorsement Crisis on a guaranteed team top star -> enters activeFlightRiskAlerts
        if (vm.uiState.value.leagueSponsors.apparel == null && vm.uiState.value.leagueSponsors.beverage == null) {
            vm.openLeagueSponsorSlotOffers(LeagueSponsorSlotType.APPAREL)
            val offerId = vm.uiState.value.leagueSponsors.activeOfferSession!!.offers.first().id
            vm.signLeagueSponsorOffer(offerId)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        assertTrue(vm.triggerEndorsementCrisisNow())
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(vm.uiState.value.endorsementCrisis.isModalActive)
        vm.resolveEndorsementCrisisChoice(EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val alertedPlayer = vm.uiState.value.rivalLeague.activeFlightRiskAlerts.firstOrNull {
            it.triggerSource == FlightRiskTriggerSource.GEAR_BAN || it.playerId == casePlayer.id
        }
        assertNotNull("Expected heavily fined or gear-banned star in activeFlightRiskAlerts", alertedPlayer)
        val intervenedPlayerId = alertedPlayer!!.playerId
        val intervenedTeamId = alertedPlayer.franchiseId

        vm.openRivalWatchModal(true)
        composeTestRule.setContent {
            MyApplicationTheme {
                val state by vm.uiState.collectAsState()
                if (state.showRivalWatchModal) {
                    RivalWatchModal(
                        rivalLeague = state.rivalLeague,
                        cashReservesMillions = state.cashReservesMillions,
                        ownerApprovalRating = state.ownerApprovalRating,
                        unionHappinessPct = state.unionAgreement.unionSatisfaction,
                        freeAgentPoolSize = state.freeAgentPool.size,
                        onExecuteAction = { action -> vm.performRivalWatchAction(action) },
                        onOpenMergerNegotiation = { vm.openMergerNegotiationModal(true) },
                        onResolveGenerationalPoach = { match -> vm.resolveGenerationalRivalPoach(match) },
                        onResolveFlightRiskAlert = { id, retain -> vm.resolveStarFlightRiskAlert(id, retain) },
                        onDismiss = { vm.openRivalWatchModal(false) }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_flight_risk_$intervenedPlayerId")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_flight_risk_intervene_$intervenedPlayerId")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue(vm.uiState.value.rivalLeague.activeFlightRiskAlerts.none { it.playerId == intervenedPlayerId })
        val retainedStar = vm.uiState.value.franchises.first { it.id == intervenedTeamId }.roster.first { it.id == intervenedPlayerId }
        assertTrue("Expected morale restored >= 65 after intervention, got ${retainedStar.morale}", retainedStar.morale >= 65)

        // 3. Test SHORT_REST_FLEX impact and un-intervened defection upon advanceWeek()
        vm.openRivalWatchModal(false)
        val team3 = vm.uiState.value.franchises.first { it.id != intervenedTeamId }
        val star3 = team3.roster.maxBy { it.overallRating }

        // Simulate severe morale drop on star3 from Short-Rest Flex -> check weekly tick processes defection cleanly
        val shortRestAlertEval = RivalLeagueEngine.applyStarMoraleImpact(
            franchises = vm.uiState.value.franchises,
            rivalLeague = vm.uiState.value.rivalLeague,
            targetFranchiseIds = setOf(team3.id),
            moraleDelta = -45,
            triggerSource = FlightRiskTriggerSource.SHORT_REST_FLEX,
            triggerSummary = "Short-rest Prime Time flex demand",
            seasonYear = vm.uiState.value.currentYear,
            weekNumber = vm.uiState.value.currentWeek
        )
        assertTrue(shortRestAlertEval.newlyFlaggedAlerts.any { it.playerId == star3.id && it.triggerSource == FlightRiskTriggerSource.SHORT_REST_FLEX })

        val weekDefectionOutcome = RivalLeagueEngine.processPendingFlightRiskDefections(
            rivalLeague = shortRestAlertEval.updatedRivalLeague,
            franchises = shortRestAlertEval.updatedFranchises,
            playerCareers = vm.uiState.value.playerCareers,
            seasonYear = vm.uiState.value.currentYear,
            weekNumber = vm.uiState.value.currentWeek + 1
        )
        assertTrue(
            "Un-intervened flight risk star must defect to rivalLeague.poachedPlayers",
            weekDefectionOutcome.updatedRivalLeague.poachedPlayers.any { it.id == star3.id }
        )
        assertTrue(
            "Defected star should be removed from franchise roster",
            weekDefectionOutcome.updatedFranchises.first { it.id == team3.id }.roster.none { it.id == star3.id }
        )
        val careerProfile = weekDefectionOutcome.updatedPlayerCareers[star3.id]
        assertNotNull("Expected career profile recorded for defected star", careerProfile)
        assertTrue(careerProfile!!.milestones.any { it.type == MilestoneType.RIVAL_DEFECTION })
    }
}


