package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.data.InitialLeagueData
import com.example.model.*
import com.example.ui.components.RivalMergerNegotiationModal
import com.example.ui.components.RivalWatchModal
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RivalMergerNegotiationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext<Context>() as Application
        app.getSharedPreferences("apex_league_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val repo = DatabaseModule.provideLeagueRepository(app)
        kotlinx.coroutines.runBlocking { repo.resetLeague() }
    }

    @Test
    fun rivalLeverageCalculationAndAiRejectionWhenLeverageOver40() {
        assertEquals(0, RivalLeagueEngine.calculateRivalLeverage(0L, 0))
        assertEquals(69, RivalLeagueEngine.calculateRivalLeverage(120L, 58))
        assertEquals(25, RivalLeagueEngine.calculateRivalLeverage(30L, 30))

        // Strong rival (leverage = 69 > 40) rejects Heavy Expansion Fee + Reclaim Draft
        val strongRival = RivalLeagueEngine.createDefaultRivalLeague(SportType.BASKETBALL).copy(
            capital = 120L,
            hype = 58
        )
        val harshProposal = MergerNegotiationProposal(
            scope = MergerScope.TOP_4_TEAMS,
            structure = MergerStructure.UNIFIED_LEAGUE,
            terms = MergerTerms.HEAVY_EXPANSION_FEE_RECLAIM_DRAFT
        )
        val evalStrong = RivalLeagueEngine.evaluateMergerProposal(strongRival, harshProposal)
        assertEquals(69, evalStrong.rivalLeverage)
        assertFalse(evalStrong.willAccept)
        assertNotNull(evalStrong.rejectionReason)

        val rejectedOutcome = RivalLeagueEngine.executeHistoricalMergerNegotiation(
            rivalLeague = strongRival,
            proposal = harshProposal,
            existingFranchises = InitialLeagueData.getInitialFranchises(),
            existingCities = InitialLeagueData.getDefaultCities(),
            ruleBook = LeagueRuleBook(rules = InitialLeagueData.getDefaultLeagueRules()),
            freeAgentPool = emptyList(),
            sportType = SportType.BASKETBALL,
            seasonYear = 2027
        )
        assertTrue(rejectedOutcome.success)
        assertFalse(rejectedOutcome.accepted)
        assertTrue(rejectedOutcome.updatedRivalLeague.isActive)

        // Weakened rival (leverage = 25 <= 40) accepts harsh NHL-WHA annexation
        val weakRival = strongRival.copy(capital = 30L, hype = 30)
        val evalWeak = RivalLeagueEngine.evaluateMergerProposal(weakRival, harshProposal)
        assertEquals(25, evalWeak.rivalLeverage)
        assertTrue(evalWeak.willAccept)
        assertEquals(HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION, evalWeak.projectedOutcome)
    }

    @Test
    fun aflNflEqualMergerAddsAllTeamsBoostsTv40PctAndCosts20OwnerApproval() {
        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val initialTeams = vm.uiState.value.franchises.size
        val initialBroadcastPayout = vm.uiState.value.activeBroadcast.annualPayoutMillions
        val initialSlotTotal = vm.uiState.value.broadcastDeals.totalAnnualPayoutMillions
        val initialOwnerApproval = vm.uiState.value.ownerApprovalRating

        val outcome = vm.submitHistoricalMergerProposal(
            MergerNegotiationProposal(
                scope = MergerScope.ALL_TEAMS,
                structure = MergerStructure.UNIFIED_LEAGUE,
                terms = MergerTerms.EQUAL_PARTNERS
            )
        )

        assertTrue(outcome.accepted)
        assertEquals(HistoricalMergerOutcomeType.AFL_NFL_EQUAL_MERGER, outcome.outcomeType)
        assertEquals(6, outcome.addedFranchises.size)

        val after = vm.uiState.value
        assertEquals(initialTeams + 6, after.franchises.size)
        assertFalse(after.rivalLeague.isActive)
        assertEquals(
            kotlin.math.round(initialBroadcastPayout * 1.40).toLong(),
            after.activeBroadcast.annualPayoutMillions
        )
        assertTrue(after.broadcastDeals.totalAnnualPayoutMillions > initialSlotTotal)
        assertEquals((initialOwnerApproval - 20).coerceIn(10, 100), after.ownerApprovalRating)
    }

    @Test
    fun mlbDualCircuitTrucePreservesSeparateConferencesRulesAndGrantsPlus15FanSentiment() {
        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val initialSentiment = vm.uiState.value.fanSentimentState.blendedSentimentScore
        val outcome = vm.submitHistoricalMergerProposal(
            MergerNegotiationProposal(
                scope = MergerScope.TWO_SEPARATE_CIRCUITS,
                structure = MergerStructure.SEPARATE_CONFERENCES_TITLE_GAME,
                terms = MergerTerms.EQUAL_PARTNERS
            )
        )

        assertTrue(outcome.accepted)
        assertEquals(HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE, outcome.outcomeType)
        assertTrue(outcome.keepSeparateConferencesAndRules)

        val after = vm.uiState.value
        assertTrue(after.rivalLeague.dualCircuitTruceActive)
        assertTrue(after.ruleBook.isRuleEnacted("rule_dual_circuit_truce"))
        assertEquals(PlayoffQualificationMode.CONFERENCE_SPLIT, after.ruleBook.playoffRules.qualificationMode)
        assertTrue(after.franchises.any { it.conference == Conference.EASTERN })
        assertTrue(after.franchises.any { it.conference == Conference.WESTERN })
        assertTrue(after.fanSentimentState.blendedSentimentScore >= initialSentiment + 10)
    }

    @Test
    fun nbaSelectiveAbsorptionAddsTop5TeamsDispersesRostersAndGrantsPlus10OwnerApproval() {
        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val initialTeams = vm.uiState.value.franchises.size
        val initialPoolSize = vm.uiState.value.freeAgentPool.size
        val initialOwnerApproval = vm.uiState.value.ownerApprovalRating

        val outcome = vm.submitHistoricalMergerProposal(
            MergerNegotiationProposal(
                scope = MergerScope.TOP_4_TEAMS,
                structure = MergerStructure.UNIFIED_LEAGUE,
                terms = MergerTerms.EQUAL_PARTNERS
            )
        )

        assertTrue(outcome.accepted)
        assertEquals(HistoricalMergerOutcomeType.NBA_SELECTIVE_ABSORPTION, outcome.outcomeType)
        assertEquals(5, outcome.addedFranchises.size)
        assertTrue(outcome.dispersedPoolPlayers.isNotEmpty())

        val after = vm.uiState.value
        assertEquals(initialTeams + 5, after.franchises.size)
        assertTrue(after.freeAgentPool.size >= initialPoolSize + outcome.dispersedPoolPlayers.size)
        assertEquals((initialOwnerApproval + 10).coerceIn(10, 100), after.ownerApprovalRating)
    }

    @Test
    fun nhlWhaPredatoryAnnexationReturnsPoachedStarsToOldTeamsGrantsCashAndCosts15Union() {
        val franchises = InitialLeagueData.getInitialFranchises()
        val poachedStar = FreeAgentPlayer(
            id = "poach_star_chi",
            name = "Devon Vance",
            position = "SF",
            overallRating = 90,
            age = 26,
            archetype = "Scorer",
            experienceYears = 5,
            askingSalaryMillions = 20L,
            preferredYears = 3,
            formerFranchiseName = "Chicago Titans",
            bioTag = "Poached Star"
        )
        val weakRival = RivalLeagueEngine.createDefaultRivalLeague(SportType.HOCKEY).copy(
            capital = 24L,
            hype = 28,
            poachedPlayers = listOf(poachedStar)
        )

        val outcome = RivalLeagueEngine.executeHistoricalMergerNegotiation(
            rivalLeague = weakRival,
            proposal = MergerNegotiationProposal(
                scope = MergerScope.TOP_4_TEAMS,
                structure = MergerStructure.UNIFIED_LEAGUE,
                terms = MergerTerms.HEAVY_EXPANSION_FEE_RECLAIM_DRAFT
            ),
            existingFranchises = franchises,
            existingCities = InitialLeagueData.getDefaultCities(),
            ruleBook = LeagueRuleBook(rules = InitialLeagueData.getDefaultLeagueRules()),
            freeAgentPool = emptyList(),
            sportType = SportType.HOCKEY,
            seasonYear = 2028
        )

        assertTrue(outcome.accepted)
        assertEquals(HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION, outcome.outcomeType)
        assertEquals(3, outcome.addedFranchises.size)
        assertEquals(75L, outcome.cashDeltaMillions)
        assertEquals(-15, outcome.unionHappinessDelta)
        assertEquals(1, outcome.returnedPoachedPlayersToOldTeams.size)
        assertTrue(outcome.returnedPoachedPlayersToOldTeams.first().contains("Chicago Titans"))

        val chicagoAfter = outcome.updatedExistingFranchises.first { it.cityName == "Chicago" }
        assertTrue(chicagoAfter.roster.any { it.name == "Devon Vance" })
    }

    @Test
    fun modalUiTogglesTermsShowsRejectionForStrongRivalAndCompletesViaEqualPartners() {
        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        vm.openRivalWatchModal(true)

        composeTestRule.setContent {
            val state by vm.uiState.collectAsState()
            MyApplicationTheme {
                if (state.showRivalWatchModal) {
                    RivalWatchModal(
                        rivalLeague = state.rivalLeague,
                        cashReservesMillions = state.cashReservesMillions,
                        ownerApprovalRating = state.ownerApprovalRating,
                        unionHappinessPct = state.unionAgreement.unionSatisfaction,
                        freeAgentPoolSize = state.freeAgentPool.size,
                        onExecuteAction = { vm.performRivalWatchAction(it) },
                        onOpenMergerNegotiation = { vm.openMergerNegotiationModal(true) },
                        onDismiss = { vm.openRivalWatchModal(false) }
                    )
                }
                if (state.showMergerNegotiationModal) {
                    RivalMergerNegotiationModal(
                        rivalLeague = state.rivalLeague,
                        rejectionFeedback = state.lastMergerRejectionFeedback,
                        onSubmitProposal = { vm.submitHistoricalMergerProposal(it) },
                        onDismiss = { vm.openMergerNegotiationModal(false) }
                    )
                }
            }
        }

        // Open Historical Merger Negotiation modal from RivalWatchModal
        composeTestRule.onNodeWithTag("btn_rival_action_PROPOSE_MERGER").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rival_merger_negotiation_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("text_merger_rival_leverage").assertTextEquals("69/100")

        // Select Harsh Terms -> AI rejects at Leverage 69 (> 40)
        composeTestRule.onNodeWithTag("btn_merger_terms_HEAVY_EXPANSION_FEE_RECLAIM_DRAFT").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("badge_merger_ai_stance").assertTextEquals("LIKELY REJECTED")
        composeTestRule.onNodeWithTag("btn_submit_merger_proposal").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("banner_merger_rejection").performScrollTo().assertIsDisplayed()
        assertTrue(vm.uiState.value.rivalLeague.isActive)

        // Switch to Two Separate Circuits + Separate Conferences + Equal Partners -> MLB Dual-Circuit Truce
        composeTestRule.onNodeWithTag("btn_merger_scope_TWO_SEPARATE_CIRCUITS").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_merger_structure_SEPARATE_CONFERENCES_TITLE_GAME").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_merger_terms_EQUAL_PARTNERS").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("text_projected_merger_outcome").performScrollTo().assertTextEquals("MLB Dual-Circuit Truce")

        composeTestRule.onNodeWithTag("btn_submit_merger_proposal").performClick()
        composeTestRule.waitForIdle()
        assertFalse(vm.uiState.value.rivalLeague.isActive)
        assertEquals(HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE, vm.uiState.value.rivalLeague.lastMergerOutcomeType)
    }
}
