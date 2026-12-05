package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.components.CoachRuleLoopholeAlertCard
import com.example.ui.components.CoachingScandalAlertCard
import com.example.ui.components.HeadCoachSummaryStrip
import com.example.ui.components.OffseasonCoachCarouselCard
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
class HeadCoachingTest {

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
    fun coachingSchemesApplyScoringFatigueAndWinOddsModifiersAccurately() {
        val baseFranchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val paceCoach = HeadCoach(
            id = "c_pace",
            name = "Coach Pace",
            scheme = CoachingScheme.PACE_AND_SPACE,
            reputation = 82,
            scandalRisk = 20
        )
        val grindCoach = HeadCoach(
            id = "c_grind",
            name = "Coach Grind",
            scheme = CoachingScheme.GRIND_IT_OUT,
            reputation = 80,
            scandalRisk = 15
        )
        val hardlinerCoach = HeadCoach(
            id = "c_hard",
            name = "Coach Hardliner",
            scheme = CoachingScheme.HARDLINER,
            reputation = 85,
            scandalRisk = 55
        )

        val paceTeam = baseFranchises[0].copy(
            headCoach = paceCoach,
            fatigue = 20,
            teamMorale = 75,
            region = TravelFatigueMarketEngine.REGION_EAST
        )
        val grindTeam = baseFranchises[1].copy(
            headCoach = grindCoach,
            fatigue = 20,
            teamMorale = 75,
            region = TravelFatigueMarketEngine.REGION_EAST
        )
        val hardTeam = HeadCoachEngine.assignCoachWithMoraleAdjustment(
            baseFranchises[2].copy(
                headCoach = paceCoach,
                teamMorale = 75,
                region = TravelFatigueMarketEngine.REGION_EAST
            ),
            hardlinerCoach
        )

        // 1. Pace & Space (+8% scoring), Grind-It-Out (-8% opponent scoring)
        val paceVsGrindMult = HeadCoachEngine.offensiveScoringMultiplier(paceTeam, grindTeam)
        assertEquals(1.08 * 0.92, paceVsGrindMult, 0.0001)

        val paceVsNeutralMult = HeadCoachEngine.offensiveScoringMultiplier(
            paceTeam,
            baseFranchises[3].copy(headCoach = paceCoach)
        )
        assertEquals(1.08, paceVsNeutralMult, 0.0001)

        // BoxScore modifier note includes scheme badges
        val boxNote = BoxScoreEngine.computeOffensiveModifierNote(
            sportType = SportType.BASKETBALL,
            ruleBook = LeagueRuleBook(),
            committeeModifiers = RuleCommitteeEngine.computeSimulationModifiers(RuleCommitteeState(), SportType.BASKETBALL),
            homeFatigue = 15,
            awayFatigue = 15,
            home = paceTeam,
            away = grindTeam
        )
        assertTrue("Box score note '$boxNote' should mention Pace & Space (+8% Scoring)", boxNote.contains("Pace & Space (+8% Scoring)"))
        assertTrue("Box score note '$boxNote' should mention Grind-It-Out (-8% Opp Scoring)", boxNote.contains("Grind-It-Out (-8% Opp Scoring)"))

        // 2. Fatigue deltas: Grind-It-Out (-6), Hardliner (+8)
        assertEquals(-6, HeadCoachEngine.weeklyFatigueDelta(grindTeam))
        assertEquals(8, HeadCoachEngine.weeklyFatigueDelta(hardTeam))
        val homeMatch = GameMatch(
            id = "m_coach_fat",
            week = 3,
            homeTeamId = hardTeam.id,
            awayTeamId = grindTeam.id
        )
        val (hardFatigueDelta, hardReason) = TravelFatigueMarketEngine.computeMatchFatigueDelta(
            team = hardTeam,
            match = homeMatch,
            opponent = grindTeam
        )
        assertTrue("Hardliner match reason '$hardReason' should mention Hardliner coach: +8", hardReason.contains("Hardliner coach: +8"))
        assertEquals(TravelFatigueMarketEngine.NORMAL_REST_FATIGUE_DELTA + 8, hardFatigueDelta)

        // 3. Hardliner morale penalty (-5) and +5% win odds bonus
        assertEquals(70, hardTeam.teamMorale)
        assertEquals(0.05, HeadCoachEngine.hardlinerWinOddsAdjustment(hardTeam, paceTeam), 0.0001)
        assertEquals(-0.05, HeadCoachEngine.hardlinerWinOddsAdjustment(paceTeam, hardTeam), 0.0001)
    }

    @Test
    fun playerDeveloperSchemeGrantsExtraAnnualGrowthOnlyUnderAge24() {
        val youngPlayer = RosterPlayer(
            id = "p_youth",
            name = "Jalen Prospect",
            franchiseId = "team_austin",
            position = "PG",
            overallRating = 76,
            potentialRating = 89,
            age = 21,
            salaryMillions = 4L,
            contractYearsRemaining = 2
        )
        val primePlayer = youngPlayer.copy(
            id = "p_prime",
            name = "Marcus Prime",
            age = 25,
            overallRating = 82
        )

        val (youthNoDev, _) = PlayerCareerEngine.applyOffseasonAgeProgression(
            player = youngPlayer,
            seasonYear = 2026,
            random = Random(99L),
            allowRetirement = false,
            coachScheme = CoachingScheme.PACE_AND_SPACE
        )
        val (youthWithDev, devChange) = PlayerCareerEngine.applyOffseasonAgeProgression(
            player = youngPlayer,
            seasonYear = 2026,
            random = Random(99L),
            allowRetirement = false,
            coachScheme = CoachingScheme.PLAYER_DEVELOPER
        )
        assertEquals(
            "Player Developer should add exactly +1 OVR growth for age < 24",
            youthNoDev.overallRating + 1,
            youthWithDev.overallRating
        )
        assertTrue(devChange.tierLabel.contains("Coach Dev +1"))

        val (primeNoDev, _) = PlayerCareerEngine.applyOffseasonAgeProgression(
            player = primePlayer,
            seasonYear = 2026,
            random = Random(99L),
            allowRetirement = false,
            coachScheme = CoachingScheme.PACE_AND_SPACE
        )
        val (primeWithDev, _) = PlayerCareerEngine.applyOffseasonAgeProgression(
            player = primePlayer,
            seasonYear = 2026,
            random = Random(99L),
            allowRetirement = false,
            coachScheme = CoachingScheme.PLAYER_DEVELOPER
        )
        assertEquals("Player >= 24 should receive no Player Developer extra growth", primeNoDev.overallRating, primeWithDev.overallRating)
    }

    @Test
    fun offseasonCarouselFiresBottom5TeamsAndRotatesReplacements() {
        val base = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).take(8)
        val rigged = base.mapIndexed { idx, team ->
            when (idx) {
                0 -> team.copy(wins = 2, losses = 12, pointsFor = 1100, pointsAgainst = 1350)
                1 -> team.copy(wins = 3, losses = 11, pointsFor = 1120, pointsAgainst = 1310)
                2 -> team.copy(wins = 4, losses = 10, pointsFor = 1150, pointsAgainst = 1280)
                3 -> team.copy(wins = 5, losses = 9, pointsFor = 1200, pointsAgainst = 1260)
                4 -> team.copy(wins = 6, losses = 8, pointsFor = 1220, pointsAgainst = 1240)
                5 -> team.copy(wins = 9, losses = 5, pointsFor = 1340, pointsAgainst = 1220)
                6 -> team.copy(wins = 11, losses = 3, pointsFor = 1410, pointsAgainst = 1180)
                else -> team.copy(wins = 13, losses = 1, pointsFor = 1480, pointsAgainst = 1140)
            }
        }

        val result = HeadCoachEngine.runOffseasonCoachingCarousel(
            franchises = rigged,
            seasonYear = 2026,
            random = Random(17L)
        )

        assertEquals(5, result.turnoverRecords.size)
        val firedIds = result.turnoverRecords.map { it.franchiseId }.toSet()
        val expectedBottom5 = rigged.take(5).map { it.id }.toSet()
        assertEquals("Bottom 5 teams by winPct must be fired", expectedBottom5, firedIds)

        // Ensure fired teams got new coaches (not same coach name)
        result.turnoverRecords.forEach { rec ->
            assertNotEquals(
                "Replacement coach should differ from fired coach ${rec.firedCoachName}",
                rec.firedCoachName,
                rec.hiredCoach.name
            )
            val updated = result.updatedFranchises.first { it.id == rec.franchiseId }
            assertEquals(rec.hiredCoach.name, updated.headCoach.name)
            assertEquals(1, updated.headCoach.yearsWithTeam)
        }

        // Top 3 retained their coaches with yearsWithTeam incremented
        rigged.drop(5).forEach { orig ->
            val retained = result.updatedFranchises.first { it.id == orig.id }
            assertEquals(orig.headCoach.name, retained.headCoach.name)
            assertEquals(orig.headCoach.yearsWithTeam + 1, retained.headCoach.yearsWithTeam)
        }
    }

    @Test
    fun rulePassedTriggersLoopholeEventAndResolutionUpdatesSentimentOrDefers() {
        val viewModel = LeagueViewModel(context)
        viewModel.createNewCustomLeague("Apex Coaching Test", SportType.BASKETBALL, CommissionerBackground.MARKETING_MAVEN)

        // All default rules start enacted; repeal two rules first so toggling them ON enacts new rules
        val firstRuleId = viewModel.uiState.value.ruleBook.rules[0].id
        val secondRuleId = viewModel.uiState.value.ruleBook.rules[1].id
        viewModel.toggleLeagueRule(firstRuleId)
        viewModel.toggleLeagueRule(secondRuleId)
        assertNull("Repealing rules must not trigger loophole event", viewModel.uiState.value.headCoachingState.activeRuleLoophole)

        // Enacting the first rule triggers 'Coach Exploits Rule Loophole'
        viewModel.toggleLeagueRule(firstRuleId)

        val triggered = viewModel.uiState.value.headCoachingState.activeRuleLoophole
        assertNotNull("Enacting a new rule should trigger 'Coach Exploits Rule Loophole'", triggered)
        assertEquals(firstRuleId, triggered!!.ruleId)

        val casualBefore = viewModel.uiState.value.fanSentimentState.casualSentimentScore
        val dieHardBefore = viewModel.uiState.value.fanSentimentState.dieHardSentimentScore
        val (ok, msg) = viewModel.resolveRuleLoopholeEvent(RuleLoopholeChoice.PATCH_MID_SEASON)
        assertTrue(msg, ok)

        val afterPatch = viewModel.uiState.value
        assertNull(afterPatch.headCoachingState.activeRuleLoophole)
        assertEquals(1, afterPatch.headCoachingState.loopholeHistory.size)
        assertEquals(
            "Mid-season patch should boost casual Fan Sentiment by +5",
            (casualBefore + 5).coerceIn(5, 100),
            afterPatch.fanSentimentState.casualSentimentScore
        )
        assertEquals(
            "Mid-season patch should boost die-hard Fan Sentiment by +5",
            (dieHardBefore + 5).coerceIn(5, 100),
            afterPatch.fanSentimentState.dieHardSentimentScore
        )

        // Now enact the second rule and choose Wait Until Offseason
        viewModel.toggleLeagueRule(secondRuleId)
        assertNotNull(viewModel.uiState.value.headCoachingState.activeRuleLoophole)
        val (okWait, _) = viewModel.resolveRuleLoopholeEvent(RuleLoopholeChoice.WAIT_UNTIL_OFFSEASON)
        assertTrue(okWait)
        assertTrue(
            "Deferred rule id should be tracked until offseason",
            secondRuleId in viewModel.uiState.value.headCoachingState.deferredRuleIdsForOffseason
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun coachingScandalDockPicksAndSuspendVersusMinorFine() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).mapIndexed { idx, team ->
            val nextYearPick = DraftPick(
                id = "pick_${team.id}_2027_r1",
                year = 2027,
                round = 1,
                originalFranchiseId = team.id,
                originalFranchiseName = team.teamFullName,
                currentFranchiseId = team.id
            )
            team.copy(
                wins = idx + 1,
                losses = 12 - idx,
                draftPicks = listOf(nextYearPick),
                headCoach = if (idx == 0) {
                    HeadCoach(
                        id = "coach_risky",
                        name = "Marty Holloway",
                        scheme = CoachingScheme.HARDLINER,
                        reputation = 78,
                        scandalRisk = 80
                    )
                } else team.headCoach
            )
        }

        val trigger = HeadCoachEngine.evaluateWeeklyCoachingScandal(
            coachingState = HeadCoachingSystemState(),
            franchises = franchises,
            seasonYear = 2027,
            weekNumber = 7,
            forceTrigger = true,
            random = Random(1L) // picks team 0 due to high scandalRisk weight
        )
        assertTrue(trigger.triggered)
        val event = trigger.event!!
        val targetTeamBefore = franchises.first { it.id == event.franchiseId }

        val apparelContract = LeagueSponsorsEngine
            .generateOffersForSlot(LeagueSponsorSlotType.APPAREL, 2027, random = Random(5L))
            .first()
            .toContract()
            .copy(stabilityScore = 75)
        val baseSponsors = LeagueSponsorsState(apparel = apparelContract)
        val initialStability = baseSponsors.apparel!!.stabilityScore
        val baseSentiment = FanSentimentEngine.createInitialState(
            sportType = SportType.BASKETBALL,
            leagueName = "Apex Test",
            franchises = franchises,
            seasonYear = 2027
        )

        // 1. Dock Draft Picks & Suspend Coach
        val dockOutcome = HeadCoachEngine.resolveCoachingScandalChoice(
            coachingState = trigger.updatedCoachingState,
            franchises = franchises,
            leagueSponsors = baseSponsors,
            fanSentimentState = baseSentiment,
            choice = CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND,
            sportType = SportType.BASKETBALL,
            seasonYear = 2027,
            weekNumber = 7
        )

        val sanctionedTeam = dockOutcome.updatedFranchises.first { it.id == event.franchiseId }
        assertTrue("Coach should be suspended", sanctionedTeam.headCoach.isSuspended)
        assertEquals(6, sanctionedTeam.headCoach.suspendedGamesRemaining)
        assertNull("Suspended coach loses active scheme perks", sanctionedTeam.headCoach.effectiveScheme)
        assertTrue("Draft pick must be flagged isForfeited", sanctionedTeam.draftPicks.any { it.isForfeited })
        assertEquals(
            "Team Fan Sentiment should drop -10",
            (targetTeamBefore.fanMorale - 10).coerceIn(10, 99),
            sanctionedTeam.fanMorale
        )
        assertEquals(
            "Sponsor Trust should rise +12",
            (initialStability + 12).coerceIn(10, 100),
            dockOutcome.updatedLeagueSponsors.apparel!!.stabilityScore
        )

        // Verify OffSeasonEngine.resolveDraftOrderFromPicks skips the forfeited pick
        val lottery = dockOutcome.updatedFranchises.mapIndexed { idx, team ->
            DraftLotteryResult(
                franchiseId = team.id,
                franchiseName = team.teamFullName,
                conference = team.conference,
                regularSeasonWinPct = team.winPct,
                preLotterySeed = idx + 1,
                lotteryOddsPct = 10.0,
                finalDraftPick = idx + 1,
                spotMovement = 0
            )
        }
        val orderRes = OffSeasonEngine.resolveDraftOrderFromPicks(2027, lottery, dockOutcome.updatedFranchises)
        assertFalse(
            "Forfeited R1 pick must be omitted from draft slots",
            orderRes.slots.any { it.round == 1 && it.originalFranchiseId == event.franchiseId }
        )

        // Verify suspension expires after 6 weekly ticks
        var rollingTeams = dockOutcome.updatedFranchises
        repeat(6) {
            rollingTeams = HeadCoachEngine.tickWeeklyCoachSuspensions(rollingTeams).first
        }
        val reinstated = rollingTeams.first { it.id == event.franchiseId }
        assertFalse("Coach should be reinstated after 6 ticks", reinstated.headCoach.isSuspended)
        assertEquals(0, reinstated.headCoach.suspendedGamesRemaining)
        assertNotNull(reinstated.headCoach.effectiveScheme)

        // 2. Issue Minor Fine
        val fineOutcome = HeadCoachEngine.resolveCoachingScandalChoice(
            coachingState = trigger.updatedCoachingState,
            franchises = franchises,
            leagueSponsors = baseSponsors,
            fanSentimentState = baseSentiment,
            choice = CoachingScandalChoice.ISSUE_MINOR_FINE,
            sportType = SportType.BASKETBALL,
            seasonYear = 2027,
            weekNumber = 7
        )
        val finedTeam = fineOutcome.updatedFranchises.first { it.id == event.franchiseId }
        assertFalse("Minor fine should not suspend coach", finedTeam.headCoach.isSuspended)
        assertFalse("Minor fine should not forfeit picks", finedTeam.draftPicks.any { it.isForfeited })
        assertEquals(2L, fineOutcome.cashDeltaMillions)
        assertEquals(
            "Minor fine drops Sponsor Trust by -6",
            (initialStability - 6).coerceIn(10, 100),
            fineOutcome.updatedLeagueSponsors.apparel!!.stabilityScore
        )
    }

    @Test
    fun coachingUiCardsRenderAndInvokeCallbacks() {
        val team = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).first()
        val loopholeEvent = CoachRuleLoopholeEvent(
            id = "loop_ui_1",
            ruleId = "rule_shot_clock",
            ruleTitle = "24-Second Shot Clock",
            exploitDetail = "Coach uncovered an administrative clock-reset loophole.",
            coachId = team.headCoach.id,
            coachName = team.headCoach.name,
            coachScheme = team.headCoach.scheme,
            franchiseId = team.id,
            franchiseName = team.teamFullName,
            seasonYear = 2026,
            weekNumber = 4
        )
        val scandalEvent = CoachingScandalEvent(
            id = "scan_ui_1",
            scandalType = CoachingScandalType.SIGN_STEALING,
            headline = "Sign-Stealing Investigation",
            description = "Unauthorized sideline video feeds discovered.",
            coachId = team.headCoach.id,
            coachName = team.headCoach.name,
            coachScheme = team.headCoach.scheme,
            scandalRiskAtTrigger = 52,
            franchiseId = team.id,
            franchiseName = team.teamFullName,
            seasonYear = 2026,
            weekNumber = 8
        )
        val turnover = CoachTurnoverRecord(
            franchiseId = team.id,
            franchiseName = team.teamFullName,
            teamRecord = "3-11",
            winPct = 0.214,
            firedCoachName = "Old Coach",
            firedCoachScheme = CoachingScheme.HARDLINER,
            firedCoachReputation = 74,
            hiredCoach = HeadCoach(
                id = "c_new",
                name = "Elena Navarro",
                scheme = CoachingScheme.PACE_AND_SPACE,
                reputation = 79,
                scandalRisk = 25
            ),
            wasRotatedFromPool = false,
            headline = "Turnover"
        )

        var chosenLoophole: RuleLoopholeChoice? = null
        var chosenScandal: CoachingScandalChoice? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    HeadCoachSummaryStrip(franchise = team)
                    CoachRuleLoopholeAlertCard(
                        event = loopholeEvent,
                        onSelectChoice = { chosenLoophole = it }
                    )
                    CoachingScandalAlertCard(
                        event = scandalEvent,
                        onSelectChoice = { chosenScandal = it }
                    )
                    OffseasonCoachCarouselCard(
                        turnovers = listOf(turnover),
                        seasonYear = 2026
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("coach_card_${team.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_coach_rule_loophole").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_loophole_patch_midseason").performScrollTo().performClick()
        assertEquals(RuleLoopholeChoice.PATCH_MID_SEASON, chosenLoophole)

        composeTestRule.onNodeWithTag("card_coaching_scandal").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_scandal_dock_suspend").performScrollTo().performClick()
        assertEquals(CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND, chosenScandal)

        composeTestRule.onNodeWithTag("card_offseason_coach_carousel").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("2026 COACHING CAROUSEL (BOTTOM 1 TEAMS)").performScrollTo().assertIsDisplayed()
    }
}
