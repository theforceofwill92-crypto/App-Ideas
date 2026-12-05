package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.components.GenerationalRivalPoachAlertCard
import com.example.ui.components.PlayerCareerModal
import com.example.ui.screens.TankAThonFrenzyCard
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
class GenerationalProspectTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application
    private lateinit var repository: LeagueRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>() as Application
        context.getSharedPreferences("apex_league_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        repository = DatabaseModule.provideLeagueRepository(context)
        kotlinx.coroutines.runBlocking { repository.resetLeague() }
    }

    @Test
    fun generationalProspectSpawnsAroundEighteenPercentAndHasLegendaryAttributes() {
        val allowedArchetypes = setOf("The Chosen One", "The Unicorn", "The Prodigy")

        // Deterministic forced generational prospect
        val forcedClass = DraftClassGenerator.generateProceduralClass(
            year = 2027,
            poolSize = 18,
            sportType = SportType.BASKETBALL,
            seed = 777L,
            forceGenerational = true
        )
        val top = forcedClass.first()
        assertTrue("Top prospect should be generational", top.isGenerational)
        assertEquals(1, top.consensusRank)
        assertEquals(90, top.mediaHype)
        assertTrue("Archetype '${top.archetype}' must be legendary", top.archetype in allowedArchetypes)
        assertTrue("Age should be young prodigy (19-20)", top.age in 19..20)
        assertTrue("Potential should be 97+", top.potentialRating >= 97)
        assertFalse("Rank 2 should not be generational", forcedClass[1].isGenerational)

        // Statistical 18% check across 400 independent procedural draft classes
        var generationalCount = 0
        val trials = 400
        for (i in 1..trials) {
            val pool = DraftClassGenerator.generateProceduralClass(
                year = 2026 + (i % 20),
                poolSize = 10,
                sportType = SportType.BASKETBALL,
                seed = i * 9973L,
                forceGenerational = null
            )
            if (pool.first().isGenerational) {
                generationalCount++
            }
        }
        val rate = generationalCount.toDouble() / trials
        assertTrue(
            "Expected ~18% generational spawn rate over $trials drafts, got ${(rate * 100)}%",
            rate in 0.12..0.25
        )
    }

    @Test
    fun tankAThonFrenzyFlattenAndStandardOddsUpdateApprovalsAndFanSentiment() {
        val viewModel = LeagueViewModel(context)
        viewModel.createNewCustomLeague("Apex Test League", SportType.BASKETBALL, CommissionerBackground.MARKETING_MAVEN)

        // Enter offseason with generational prospect forced
        val genPool = DraftClassGenerator.generateProceduralClass(
            year = 2026,
            poolSize = 18,
            sportType = SportType.BASKETBALL,
            seed = 4242L,
            forceGenerational = true
        )
        val franchises = viewModel.uiState.value.franchises
        val session = OffSeasonEngine.createOffSeasonSession(
            year = 2026,
            franchises = franchises,
            sportType = SportType.BASKETBALL,
            ruleBook = viewModel.uiState.value.ruleBook,
            initialParity = 75,
            autoCompleteDraft = false,
            preGeneratedProspectPool = genPool
        )
        assertNotNull("Tank-a-Thon Frenzy event should trigger when generational prospect enters", session.tankAThonEvent)
        assertFalse(session.tankAThonEvent!!.isResolved)

        // 1. Test Flatten Odds (+8 Fan Sentiment, -8 Small Market Owner Approval)
        val baseSmall = OwnerGovernanceEngine.computeFactionApprovals(franchises, 75).smallMarketApproval
        val flattenRes = OffSeasonEngine.resolveTankAThonChoice(
            session = session,
            franchises = franchises,
            choice = TankAThonChoice.FLATTEN_ODDS
        )
        assertNotNull(flattenRes)
        val afterFlattenSmall = OwnerGovernanceEngine.computeFactionApprovals(flattenRes!!.updatedFranchises, 75).smallMarketApproval
        assertEquals(8, flattenRes.fanSentimentDelta)
        assertEquals(-8, flattenRes.smallMarketApprovalDelta)
        assertEquals(baseSmall - 8, afterFlattenSmall)
        assertTrue(flattenRes.updatedSession.tankAThonEvent!!.isResolved)
        assertEquals(TankAThonChoice.FLATTEN_ODDS, flattenRes.updatedSession.tankAThonEvent!!.chosenOption)
        // Verify odds flattened meaningfully compared to standard weighted lottery odds
        val maxOriginalOdds = session.lotteryResults.maxOf { it.lotteryOddsPct }
        val maxFlattenedOdds = flattenRes.updatedSession.lotteryResults.maxOf { it.lotteryOddsPct }
        assertTrue(
            "Flattened lottery odds ($maxFlattenedOdds%) should compress top odds below original ($maxOriginalOdds%)",
            maxFlattenedOdds <= 18.0 && maxFlattenedOdds < maxOriginalOdds
        )

        // 2. Test Keep Standard Odds (+6 Small Market Approval, -5 Fan Sentiment)
        val standardRes = OffSeasonEngine.resolveTankAThonChoice(
            session = session,
            franchises = franchises,
            choice = TankAThonChoice.KEEP_STANDARD_ODDS
        )
        assertNotNull(standardRes)
        val afterStandardSmall = OwnerGovernanceEngine.computeFactionApprovals(standardRes!!.updatedFranchises, 75).smallMarketApproval
        assertEquals(-5, standardRes.fanSentimentDelta)
        assertEquals(6, standardRes.smallMarketApprovalDelta)
        assertEquals(baseSmall + 6, afterStandardSmall)

        // 3. Verify ViewModel generation of generational class updates rival pre-draft poach state cleanly
        viewModel.generateProceduralDraftClass(seed = 888L, forceGenerational = true)
        val vmState = viewModel.uiState.value
        assertTrue(vmState.upcomingDraftClass.any { it.isGenerational })
        assertNotNull("Active rival league should launch pre-draft poach attempt", vmState.rivalLeague.activeGenerationalPoachAttempt)
        val beforeSentiment = vmState.fanSentimentState.casualSentimentScore
        assertTrue(beforeSentiment > 0)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun draftingGenerationalProspectGrantsPermanent15HypeBoostAndDrivesFlexDemand() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val baseHome = franchises[0].copy(wins = 7, losses = 3, permanentGenerationalHypeBonus = 0)
        val baseAway = franchises[1].copy(wins = 6, losses = 4, permanentGenerationalHypeBonus = 0)
        val boostedHome = baseHome.copy(permanentGenerationalHypeBonus = 15)

        val baseHype = ScheduleCalendarEngine.computeDynamicHypeScore(baseHome, baseAway)
        val boostedHype = ScheduleCalendarEngine.computeDynamicHypeScore(boostedHome, baseAway)
        assertEquals(baseHype + 15, boostedHype)
        assertTrue("Non-generational hype ($baseHype) is below Flex threshold 75", baseHype <= 75)
        assertTrue("Boosted hype ($boostedHype) clears Flex threshold (>75)", boostedHype > 75)

        // Verify NetworkFlexDemand triggers because generational team pushes regional game > 75
        val coldNatHome = franchises[2].copy(wins = 1, losses = 9, permanentGenerationalHypeBonus = 0)
        val coldNatAway = franchises[3].copy(wins = 2, losses = 8, permanentGenerationalHypeBonus = 0)
        val flexTeams = listOf(boostedHome, baseAway, coldNatHome, coldNatAway) + franchises.drop(4)
        val week12Slots = listOf(
            ScheduledGameSlot(
                id = "slot_nat",
                week = 12,
                homeTeamId = coldNatHome.id,
                awayTeamId = coldNatAway.id,
                broadcastSlot = GameBroadcastSlot.PRIME_TIME
            ),
            ScheduledGameSlot(
                id = "slot_reg",
                week = 12,
                homeTeamId = boostedHome.id,
                awayTeamId = baseAway.id,
                broadcastSlot = GameBroadcastSlot.REGIONAL
            )
        )
        val scheduleState = SeasonScheduleState(
            activeSeasonSchedule = SeasonSchedulePlan(
                targetYear = 2026,
                regularSeasonWeeks = 14,
                slots = week12Slots,
                approvalStatus = ScheduleApprovalStatus.APPROVED_BY_BOARD
            )
        )
        val demand = ScheduleCalendarEngine.evaluateNetworkFlexDemand(
            scheduleState = scheduleState,
            currentYear = 2026,
            currentWeek = 12,
            regularSeasonWeeks = 14,
            franchises = flexTeams
        )
        assertNotNull("TV networks should demand Flex for generational team's regional game", demand)
        assertEquals("slot_reg", demand!!.regionalSlotId)
        assertEquals(boostedHype, demand.regionalHypeScore)

        // Verify ViewModel pickProspectForManagedFranchise sets permanentGenerationalHypeBonus = 15
        val viewModel = LeagueViewModel(context)
        viewModel.createNewCustomLeague("Hype League", SportType.BASKETBALL, CommissionerBackground.MARKETING_MAVEN)
        viewModel.generateProceduralDraftClass(seed = 1234L, forceGenerational = true)
        val wonderkid = viewModel.uiState.value.upcomingDraftClass.first { it.isGenerational }
        val (ok, msg) = viewModel.pickProspectForManagedFranchise(wonderkid.id)
        assertTrue(msg, ok)

        val managedAfter = viewModel.uiState.value.managedFranchise!!
        assertEquals(15, managedAfter.permanentGenerationalHypeBonus)
        val draftedRookie = managedAfter.roster.firstOrNull { it.isGenerational }
        assertNotNull(draftedRookie)
        assertEquals(90, draftedRookie!!.mediaHype)
        assertTrue(draftedRookie.isRookieContract)
    }

    @Test
    fun generationalProspectAcceleratesTo96PlusByAge22AndExpiresRookieContract() {
        var wonderkid = RosterPlayer(
            id = "gen_2026_1",
            name = "Victor Sterling",
            franchiseId = "team_ny",
            position = "C",
            overallRating = 87,
            potentialRating = 99,
            age = 19,
            salaryMillions = 9L,
            contractYearsRemaining = 3,
            archetype = "The Unicorn",
            draftYear = 2026,
            draftPick = 1,
            isGenerational = true,
            mediaHype = 90,
            isRookieContract = true
        )

        // Simulate 3 offseasons: 19->20 (yr1), 20->21 (yr2), 21->22 (yr3 rookie deal expires)
        for (yr in 2026..2028) {
            val (progressed, change) = PlayerCareerEngine.applyOffseasonAgeProgression(
                player = wonderkid,
                seasonYear = yr,
                random = Random(yr.toLong()),
                allowRetirement = false
            )
            assertFalse(progressed.isRetired)
            assertTrue(change.tierLabel.contains("Generational"))
            wonderkid = progressed
        }

        assertEquals(22, wonderkid.age)
        assertTrue("Generational star should hit 96+ OVR by age 22, got ${wonderkid.overallRating}", wonderkid.overallRating >= 96)
        assertEquals("3-year rookie contract should reach 0 years remaining", 0, wonderkid.contractYearsRemaining)
    }

    @Test
    fun activeRivalLeagueAttemptsGenerationalPoachPreAndPostRookieContract() {
        val rival = RivalLeagueEngine.createDefaultRivalLeague(SportType.BASKETBALL).copy(
            isActive = true,
            capital = 120L,
            hype = 72
        )
        val genPool = DraftClassGenerator.generateProceduralClass(
            year = 2027,
            poolSize = 18,
            sportType = SportType.BASKETBALL,
            seed = 555L,
            forceGenerational = true
        )
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)

        // 1. Pre-Draft Poach Attempt & Allow Rival Poach
        val preAttempt = RivalLeagueEngine.evaluateGenerationalPoachPreDraft(rival, genPool, 2027)
        assertNotNull("Active rival should attempt pre-draft poach", preAttempt)
        assertEquals(GenerationalPoachWindow.PRE_ROOKIE_CONTRACT, preAttempt!!.window)

        val poachOutcome = RivalLeagueEngine.resolveGenerationalPoachAttempt(
            rivalLeague = rival.copy(activeGenerationalPoachAttempt = preAttempt),
            attempt = preAttempt,
            matchAndRetain = false,
            franchises = franchises,
            freeAgentPool = emptyList()
        )
        assertFalse(poachOutcome.retainedInParentLeague)
        assertEquals(preAttempt.prospectOrPlayerId, poachOutcome.removedProspectId)
        assertTrue(poachOutcome.updatedRivalLeague.poachedPlayers.any { it.id == preAttempt.prospectOrPlayerId })
        assertNotNull(poachOutcome.defectionMilestone)
        assertEquals(MilestoneType.RIVAL_DEFECTION, poachOutcome.defectionMilestone!!.type)

        // 2. Post-Rookie-Contract Poach Attempt & Counter/Retain
        val targetTeam = franchises[0]
        val expiringWonderkid = RosterPlayer(
            id = "gen_star_post",
            name = "Zion Vance",
            franchiseId = targetTeam.id,
            position = "PF",
            overallRating = 97,
            potentialRating = 99,
            age = 22,
            salaryMillions = 9L,
            contractYearsRemaining = 0,
            archetype = "The Chosen One",
            isGenerational = true,
            mediaHype = 90,
            isRookieContract = true
        )
        val updatedTeams = franchises.mapIndexed { idx, team ->
            if (idx == 0) team.copy(roster = listOf(expiringWonderkid) + team.roster) else team
        }

        val postAttempt = RivalLeagueEngine.evaluateGenerationalPoachPostRookieContract(
            rivalLeague = rival,
            franchises = updatedTeams,
            expiringPlayerIds = listOf(expiringWonderkid.id),
            seasonYear = 2030
        )
        assertNotNull("Active rival should attempt post-rookie-contract poach", postAttempt)
        assertEquals(GenerationalPoachWindow.POST_ROOKIE_CONTRACT, postAttempt!!.window)
        assertEquals(targetTeam.id, postAttempt.incumbentFranchiseId)

        val retainOutcome = RivalLeagueEngine.resolveGenerationalPoachAttempt(
            rivalLeague = rival.copy(activeGenerationalPoachAttempt = postAttempt),
            attempt = postAttempt,
            matchAndRetain = true,
            franchises = updatedTeams,
            freeAgentPool = emptyList()
        )
        assertTrue(retainOutcome.retainedInParentLeague)
        assertNull(retainOutcome.removedProspectId)
        val retainedPlayer = retainOutcome.updatedFranchises[0].roster.first { it.id == expiringWonderkid.id }
        assertEquals(5, retainedPlayer.contractYearsRemaining)
        assertFalse(retainedPlayer.isRookieContract)
    }

    @Test
    fun tankAThonCardRespondsToClicks() {
        var selectedChoice: TankAThonChoice? = null
        val frenzy = TankAThonFrenzyEvent(
            id = "tank_2026",
            seasonYear = 2026,
            prospectId = "gen_ui_1",
            prospectName = "Luka Prodigy",
            prospectPosition = "PG",
            prospectArchetype = "The Prodigy",
            mediaHype = 90
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                TankAThonFrenzyCard(
                    event = frenzy,
                    isReviewMode = false,
                    onSelectChoice = { selectedChoice = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("card_tank_a_thon_frenzy").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_tankathon_flatten_odds").performClick()
        assertEquals(TankAThonChoice.FLATTEN_ODDS, selectedChoice)
    }

    @Test
    fun rivalPoachCardRespondsToClicks() {
        var poachDecision: Boolean? = null
        val poachAttempt = GenerationalRivalPoachAttempt(
            id = "poach_ui_1",
            prospectOrPlayerId = "gen_ui_1",
            playerName = "Luka Prodigy",
            position = "PG",
            archetype = "The Prodigy",
            overallRating = 88,
            age = 20,
            mediaHype = 90,
            window = GenerationalPoachWindow.PRE_ROOKIE_CONTRACT,
            seasonYear = 2026,
            rivalOfferMillions = 36L,
            counterCostMillions = 16L,
            headline = "Rival League Targets Luka Prodigy!",
            description = "Breakaway contract offered."
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                GenerationalRivalPoachAlertCard(
                    attempt = poachAttempt,
                    onMatchAndRetain = { poachDecision = true },
                    onAllowRivalPoach = { poachDecision = false }
                )
            }
        }

        composeTestRule.onNodeWithTag("card_rival_generational_poach").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_poach_counter_retain").performClick()
        assertEquals(true, poachDecision)
    }

    @Test
    fun playerCareerModalShowsGenerationalIconBadge() {
        val profile = PlayerCareerProfile(
            playerId = "gen_ui_1",
            playerName = "Luka Prodigy",
            position = "PG",
            archetype = "The Prodigy",
            draftYear = 2026,
            draftPick = 1,
            age = 22,
            currentOverall = 97,
            peakOverall = 97,
            currentTeamId = "team_ny",
            currentTeamName = "New York Titans",
            isGenerational = true,
            mediaHype = 90
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                PlayerCareerModal(
                    profile = profile,
                    sportType = SportType.BASKETBALL,
                    countRivalLeagueSeasons = false,
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("badge_generational_icon").assertIsDisplayed()
        composeTestRule.onNodeWithText("Generational Icon").assertIsDisplayed()
    }
}
