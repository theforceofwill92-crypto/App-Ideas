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
import com.example.data.MasterLeagueLocalStore
import com.example.model.*
import com.example.ui.components.BoxScoreModal
import com.example.ui.components.CommissionerFiredGameOverScreen
import com.example.ui.components.CrisisDirectorStorylineBottomSheet
import com.example.ui.components.HallOfCommissionersModal
import com.example.ui.components.LegacyScorePlaqueModal
import com.example.ui.components.LeagueNewsComponent
import com.example.ui.components.SuccessorSelectionBottomSheetModal
import com.example.ui.screens.CrisisEventsScreen
import com.example.ui.screens.JobSecurityLegacyScreen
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
class CrisisDirectorAndEndOfCareerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var repository: LeagueRepository

    private val defaultBroadcast = BroadcastContract(
        id = "bc_test",
        partnerName = "Apex Network",
        platform = BroadcastPlatform.GLOBAL_STREAMER,
        annualPayoutMillions = 85L,
        yearsRemaining = 3,
        reachMultiplier = 1.4
    )

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext<Context>() as Application
        app.getSharedPreferences("apex_league_settings", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("master_league_local_store", Context.MODE_PRIVATE).edit().clear().commit()
        repository = LeagueRepository(app)
        repository.clearPrefsSync()
    }

    @Test
    fun brawlInTheStandsThreeActFlowResolvesCleanlyAcrossAllFinalVerdicts() {
        val teams = InitialLeagueData.getInitialFranchises()
        val cities = InitialLeagueData.getInitialCities()
        val sentiment = FanSentimentEngine.createInitialState(SportType.BASKETBALL, "Apex League", teams, 2026)

        val (started, headline1) = CrisisDirectorEngine.triggerArc(
            state = CrisisDirectorState(),
            arcType = CrisisDirectorArcType.BRAWL_IN_THE_STANDS,
            franchises = teams,
            cities = cities,
            seasonYear = 2026,
            weekNumber = 5,
            sportType = SportType.BASKETBALL
        )
        assertNotNull(started.activeArc)
        assertEquals(1, started.activeArc?.currentStage)
        assertTrue(headline1!!.contains("Brawl", ignoreCase = true))

        val act1 = CrisisDirectorEngine.resolveChoice(
            state = started,
            choice = CrisisDirectorChoiceId.BRAWL_A1_INDEFINITE_HOLD,
            franchises = teams,
            cities = cities,
            unionAgreement = LaborUnionAgreement(),
            fanSentimentState = sentiment,
            freeAgentPool = emptyList(),
            seasonPlayedMatches = emptyList(),
            pendingExpansionRequests = emptyList(),
            activeBroadcast = defaultBroadcast,
            activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
            seasonYear = 2026,
            weekNumber = 5,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex League"
        )
        assertTrue(act1.success)
        assertFalse(act1.completedArc)
        assertEquals(2, act1.updatedState.activeArc?.currentStage)

        val act2 = CrisisDirectorEngine.resolveChoice(
            state = act1.updatedState,
            choice = CrisisDirectorChoiceId.BRAWL_A2_JOINT_SECURITY_SUMMIT,
            franchises = act1.updatedFranchises,
            cities = act1.updatedCities,
            unionAgreement = act1.updatedUnion,
            fanSentimentState = act1.updatedFanSentiment,
            freeAgentPool = act1.updatedFreeAgentPool,
            seasonPlayedMatches = act1.updatedSeasonPlayedMatches,
            pendingExpansionRequests = act1.updatedPendingExpansionRequests,
            activeBroadcast = defaultBroadcast,
            activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
            seasonYear = 2026,
            weekNumber = 6,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex League"
        )
        assertTrue(act2.success)
        assertEquals(3, act2.updatedState.activeArc?.currentStage)

        val seasonBan = CrisisDirectorEngine.resolveChoice(
            state = act2.updatedState,
            choice = CrisisDirectorChoiceId.BRAWL_A3_SEASON_BAN,
            franchises = act2.updatedFranchises,
            cities = act2.updatedCities,
            unionAgreement = act2.updatedUnion,
            fanSentimentState = act2.updatedFanSentiment,
            freeAgentPool = act2.updatedFreeAgentPool,
            seasonPlayedMatches = act2.updatedSeasonPlayedMatches,
            pendingExpansionRequests = act2.updatedPendingExpansionRequests,
            activeBroadcast = defaultBroadcast,
            activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
            seasonYear = 2026,
            weekNumber = 7,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex League"
        )
        assertTrue(seasonBan.completedArc)
        assertNull(seasonBan.updatedState.activeArc)
        val bannedStar = seasonBan.updatedFranchises
            .first { it.id == act2.updatedState.activeArc!!.targetFranchiseId }
            .roster.first { it.id == act2.updatedState.activeArc!!.targetPlayerId }
        assertTrue(bannedStar.suspendedGamesRemaining >= 18)

        val alcoholCutoff = CrisisDirectorEngine.resolveChoice(
            state = act2.updatedState,
            choice = CrisisDirectorChoiceId.BRAWL_A3_ARENA_ALCOHOL_CUTOFFS,
            franchises = act2.updatedFranchises,
            cities = act2.updatedCities,
            unionAgreement = act2.updatedUnion,
            fanSentimentState = act2.updatedFanSentiment,
            freeAgentPool = act2.updatedFreeAgentPool,
            seasonPlayedMatches = act2.updatedSeasonPlayedMatches,
            pendingExpansionRequests = act2.updatedPendingExpansionRequests,
            activeBroadcast = defaultBroadcast,
            activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
            seasonYear = 2026,
            weekNumber = 7,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex League"
        )
        assertTrue(alcoholCutoff.completedArc)
        assertEquals(-8L, alcoholCutoff.cashDeltaMillions)
        assertTrue(alcoholCutoff.headline.contains("Alcohol", ignoreCase = true))
    }

    @Test
    fun sportsGamblingCombinatorialGeneratorInjectsInspectableAnomalyAndSupportsLifetimeBan() {
        val teams = InitialLeagueData.getInitialFranchises()
        val cities = InitialLeagueData.getInitialCities()
        val sentiment = FanSentimentEngine.createInitialState(SportType.BASKETBALL, "Apex League", teams, 2026)

        val anomalies = (1..8).map { seed ->
            CrisisDirectorEngine.triggerArc(
                state = CrisisDirectorState(),
                arcType = CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL,
                franchises = teams,
                cities = cities,
                seasonYear = 2026 + seed,
                weekNumber = 4 + seed,
                sportType = SportType.BASKETBALL,
                random = Random(seed * 31)
            ).first.activeArc!!.gamblingAnomaly!!
        }
        assertTrue(anomalies.all { it.flaggedMetricSummary.isNotBlank() && it.anomalyTypeLabel.isNotBlank() })
        assertTrue(anomalies.map { it.anomalyTypeLabel }.distinct().size >= 2)

        val (started, _) = CrisisDirectorEngine.triggerArc(
            state = CrisisDirectorState(),
            arcType = CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL,
            franchises = teams,
            cities = cities,
            seasonYear = 2026,
            weekNumber = 8,
            sportType = SportType.BASKETBALL,
            random = Random(42)
        )
        val a1 = CrisisDirectorEngine.resolveChoice(
            state = started,
            choice = CrisisDirectorChoiceId.GAMBLE_A1_FREEZE_AND_AUDIT,
            franchises = teams,
            cities = cities,
            unionAgreement = LaborUnionAgreement(),
            fanSentimentState = sentiment,
            freeAgentPool = emptyList(),
            seasonPlayedMatches = emptyList(),
            pendingExpansionRequests = emptyList(),
            activeBroadcast = defaultBroadcast,
            activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
            seasonYear = 2026,
            weekNumber = 8,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex League"
        )
        val a2 = CrisisDirectorEngine.resolveChoice(
            state = a1.updatedState,
            choice = CrisisDirectorChoiceId.GAMBLE_A2_PUBLIC_DOSSIER,
            franchises = a1.updatedFranchises,
            cities = a1.updatedCities,
            unionAgreement = a1.updatedUnion,
            fanSentimentState = a1.updatedFanSentiment,
            freeAgentPool = a1.updatedFreeAgentPool,
            seasonPlayedMatches = a1.updatedSeasonPlayedMatches,
            pendingExpansionRequests = a1.updatedPendingExpansionRequests,
            activeBroadcast = defaultBroadcast,
            activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
            seasonYear = 2026,
            weekNumber = 9,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex League"
        )
        val a3 = CrisisDirectorEngine.resolveChoice(
            state = a2.updatedState,
            choice = CrisisDirectorChoiceId.GAMBLE_A3_LIFETIME_BAN,
            franchises = a2.updatedFranchises,
            cities = a2.updatedCities,
            unionAgreement = a2.updatedUnion,
            fanSentimentState = a2.updatedFanSentiment,
            freeAgentPool = a2.updatedFreeAgentPool,
            seasonPlayedMatches = a2.updatedSeasonPlayedMatches,
            pendingExpansionRequests = a2.updatedPendingExpansionRequests,
            activeBroadcast = defaultBroadcast,
            activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
            seasonYear = 2026,
            weekNumber = 10,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex League"
        )
        assertTrue(a3.completedArc)
        assertTrue(started.activeArc!!.targetPlayerId in a3.updatedState.permanentlyBannedPlayerIds)
        val targetPlayer = a3.updatedFranchises
            .first { it.id == started.activeArc!!.targetFranchiseId }
            .roster.first { it.id == started.activeArc!!.targetPlayerId }
        assertTrue(targetPlayer.isRetired)
        assertTrue(targetPlayer.suspendedGamesRemaining >= 999)
    }

    @Test
    fun podcastMeltdownMidnightMovingVansAndRareDisasterDraftExecuteCoreOutcomes() {
        val teams = InitialLeagueData.getInitialFranchises()
        val cities = InitialLeagueData.getInitialCities()
        val sentiment = FanSentimentEngine.createInitialState(SportType.BASKETBALL, "Apex League", teams, 2026)

        // e) Scorched-Earth Podcast -> Live TV booth texts -> Trade Amnesty moves player to Free Agency
        val (podStart, _) = CrisisDirectorEngine.triggerArc(
            state = CrisisDirectorState(),
            arcType = CrisisDirectorArcType.SCORCHED_EARTH_PODCAST,
            franchises = teams,
            cities = cities,
            seasonYear = 2026,
            weekNumber = 6,
            sportType = SportType.BASKETBALL
        )
        val pod1 = CrisisDirectorEngine.resolveChoice(
            podStart, CrisisDirectorChoiceId.PODCAST_A1_FINE_MEDIA_GAG,
            teams, cities, LaborUnionAgreement(), sentiment, emptyList(), emptyList(), emptyList(),
            defaultBroadcast, InitialLeagueData.getDefaultActiveSponsorship(), 2026, 6, SportType.BASKETBALL, "Apex League"
        )
        val pod2 = CrisisDirectorEngine.resolveChoice(
            pod1.updatedState, CrisisDirectorChoiceId.PODCAST_A2_UPHOLD_FACILITY_BAR,
            pod1.updatedFranchises, pod1.updatedCities, pod1.updatedUnion, pod1.updatedFanSentiment,
            pod1.updatedFreeAgentPool, emptyList(), emptyList(),
            defaultBroadcast, InitialLeagueData.getDefaultActiveSponsorship(), 2026, 7, SportType.BASKETBALL, "Apex League"
        )
        val pod3 = CrisisDirectorEngine.resolveChoice(
            pod2.updatedState, CrisisDirectorChoiceId.PODCAST_A3_MANDATE_TRADE_AMNESTY,
            pod2.updatedFranchises, pod2.updatedCities, pod2.updatedUnion, pod2.updatedFanSentiment,
            pod2.updatedFreeAgentPool, emptyList(), emptyList(),
            defaultBroadcast, InitialLeagueData.getDefaultActiveSponsorship(), 2026, 8, SportType.BASKETBALL, "Apex League"
        )
        assertTrue(pod3.completedArc)
        assertTrue(pod3.updatedFreeAgentPool.any { it.id == "fa_podcast_${podStart.activeArc!!.targetPlayerId}" })

        // f) Midnight Moving Vans -> Heritage Name Split + Congressional Expansion Promise
        val (vanStart, _) = CrisisDirectorEngine.triggerArc(
            state = CrisisDirectorState(),
            arcType = CrisisDirectorArcType.MIDNIGHT_MOVING_VANS,
            franchises = teams,
            cities = cities,
            seasonYear = 2027,
            weekNumber = 4,
            sportType = SportType.FOOTBALL
        )
        val vanArc = vanStart.activeArc!!
        val van1 = CrisisDirectorEngine.resolveChoice(
            vanStart, CrisisDirectorChoiceId.VANS_A1_EMERGENCY_INJUNCTION,
            teams, cities, LaborUnionAgreement(), sentiment, emptyList(), emptyList(), emptyList(),
            defaultBroadcast, InitialLeagueData.getDefaultActiveSponsorship(), 2027, 4, SportType.FOOTBALL, "Apex League"
        )
        val van2 = CrisisDirectorEngine.resolveChoice(
            van1.updatedState, CrisisDirectorChoiceId.VANS_A2_HERITAGE_NAME_SPLIT,
            van1.updatedFranchises, van1.updatedCities, van1.updatedUnion, van1.updatedFanSentiment,
            emptyList(), emptyList(), van1.updatedPendingExpansionRequests,
            defaultBroadcast, InitialLeagueData.getDefaultActiveSponsorship(), 2027, 5, SportType.FOOTBALL, "Apex League"
        )
        assertEquals(vanArc.heritageNicknameRetained, van2.updatedState.heritageRetainedNameByCityId[vanArc.vacatedCityId])
        val movedTeam = van2.updatedFranchises.first { it.id == vanArc.targetFranchiseId }
        assertEquals(vanArc.destinationCityId, movedTeam.cityId)
        assertEquals(vanArc.relocatedNewNickname, movedTeam.nickname)

        val van3 = CrisisDirectorEngine.resolveChoice(
            van2.updatedState, CrisisDirectorChoiceId.VANS_A3_CONGRESSIONAL_EXPANSION_PROMISE,
            van2.updatedFranchises, van2.updatedCities, van2.updatedUnion, van2.updatedFanSentiment,
            emptyList(), emptyList(), van2.updatedPendingExpansionRequests,
            defaultBroadcast, InitialLeagueData.getDefaultActiveSponsorship(), 2027, 6, SportType.FOOTBALL, "Apex League"
        )
        assertTrue(van3.completedArc)
        assertEquals(vanArc.vacatedCityId, van3.updatedState.congressionalExpansionPromiseCityId)
        assertTrue(van3.updatedPendingExpansionRequests.any {
            it.city.id == vanArc.vacatedCityId && it.proposedNickname == vanArc.heritageNicknameRetained
        })

        // h) Rare Disaster Draft & Medical Emergency -> Solemn protocol + Top-5 protection + Tabloid muting
        val (disStart, _) = CrisisDirectorEngine.triggerArc(
            state = CrisisDirectorState(),
            arcType = CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY,
            franchises = teams,
            cities = cities,
            seasonYear = 2028,
            weekNumber = 3,
            sportType = SportType.BASKETBALL
        )
        assertTrue(disStart.isSolemnMedicalProtocolActive)
        val top5IdsBeforeByDonor: Map<String, Set<String>> = teams
            .filter { it.id != disStart.activeArc!!.targetFranchiseId }
            .associate { t -> t.id to t.roster.sortedByDescending { it.overallRating }.take(5).map { it.id }.toSet() }
        val dis1 = CrisisDirectorEngine.resolveChoice(
            disStart, CrisisDirectorChoiceId.DISASTER_A1_SOLEMN_PROTOCOL,
            teams, cities, LaborUnionAgreement(), sentiment, emptyList(), emptyList(), emptyList(),
            defaultBroadcast, InitialLeagueData.getDefaultActiveSponsorship(), 2028, 3, SportType.BASKETBALL, "Apex League"
        )
        val dis2 = CrisisDirectorEngine.resolveChoice(
            dis1.updatedState, CrisisDirectorChoiceId.DISASTER_A2_CONVENE_DISASTER_DRAFT,
            dis1.updatedFranchises, dis1.updatedCities, dis1.updatedUnion, dis1.updatedFanSentiment,
            emptyList(), emptyList(), emptyList(),
            defaultBroadcast, InitialLeagueData.getDefaultActiveSponsorship(), 2028, 4, SportType.BASKETBALL, "Apex League"
        )
        top5IdsBeforeByDonor.forEach { (donorId, protectedSet) ->
            val donorAfter = dis2.updatedFranchises.first { it.id == donorId }
            val stillOnDonor = donorAfter.roster.map { it.id }.toSet()
            assertTrue("Top-5 protected players must stay on donor $donorId", stillOnDonor.containsAll(protectedSet))
        }
        val mutedSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = sentiment,
            category = FanDecisionCategory.CRISIS_RULING,
            decisionTitle = "Solemn Review",
            decisionSummary = "Tabloid clickbait rumor",
            casualDelta = 0,
            dieHardDelta = 2,
            franchiseName = disStart.activeArc!!.targetFranchiseName,
            cityName = disStart.activeArc!!.vacatedCityName,
            sportType = SportType.BASKETBALL,
            seasonYear = 2028,
            weekNumber = 3,
            muteTabloidHeadlines = true
        )
        assertFalse(mutedSentiment.newspaperHeadlines.first().headline.startsWith("TABLOID", ignoreCase = true))
        assertTrue(FanSentimentEngine.isTabloidHeadline("GOSSIP RUMOR: Star trashes coach on podcast"))
    }

    @Test
    fun endOfCareerChecksAllFiveFiringConditionsStrictlyAtThresholds() {
        val teams = InitialLeagueData.getInitialFranchises()
        val healthyUnion = LaborUnionAgreement(consecutiveLockoutSeasons = 1)
        val cleanRec = LeagueReceivershipState()

        // Safe baseline at boundaries -> null
        assertNull(
            EndOfCareerEngine.evaluateSeasonalFiringConditions(
                leagueName = "Apex",
                seasonYear = 2028,
                ownerApprovalRating = 20,
                cashReservesMillions = -25L,
                unionAgreement = healthyUnion,
                receivershipState = cleanRec,
                franchises = teams,
                leagueIntegrityScore = 20
            )
        )

        // 1. ownerApproval < 20
        val f1 = EndOfCareerEngine.evaluateSeasonalFiringConditions(
            leagueName = "Apex", seasonYear = 2028,
            ownerApprovalRating = 19, cashReservesMillions = 50L,
            unionAgreement = healthyUnion, receivershipState = cleanRec, franchises = teams, leagueIntegrityScore = 70
        )
        assertEquals(FiringConditionReason.OWNER_APPROVAL_COLLAPSE, f1?.reason)

        // 2. leagueCash < -25
        val f2 = EndOfCareerEngine.evaluateSeasonalFiringConditions(
            leagueName = "Apex", seasonYear = 2028,
            ownerApprovalRating = 70, cashReservesMillions = -26L,
            unionAgreement = healthyUnion, receivershipState = cleanRec, franchises = teams, leagueIntegrityScore = 70
        )
        assertEquals(FiringConditionReason.LEAGUE_CASH_INSOLVENCY, f2?.reason)

        // 3. 2-year lockout
        val f3 = EndOfCareerEngine.evaluateSeasonalFiringConditions(
            leagueName = "Apex", seasonYear = 2028,
            ownerApprovalRating = 70, cashReservesMillions = 50L,
            unionAgreement = LaborUnionAgreement(consecutiveLockoutSeasons = 2),
            receivershipState = cleanRec, franchises = teams, leagueIntegrityScore = 70
        )
        assertEquals(FiringConditionReason.TWO_YEAR_LOCKOUT, f3?.reason)

        // 4. conflictMeter >= 100
        val f4 = EndOfCareerEngine.evaluateSeasonalFiringConditions(
            leagueName = "Apex", seasonYear = 2028,
            ownerApprovalRating = 70, cashReservesMillions = 50L,
            unionAgreement = healthyUnion,
            receivershipState = LeagueReceivershipState(
                recordsByFranchiseId = mapOf(
                    teams.first().id to FranchiseReceivershipRecord(
                        franchiseId = teams.first().id,
                        franchiseName = teams.first().teamFullName,
                        reason = ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL,
                        startedYear = 2027,
                        startedWeek = 4,
                        conflictMeter = 100.0
                    )
                )
            ),
            franchises = teams,
            leagueIntegrityScore = 70,
            hasPendingTribunal = false
        )
        assertEquals(FiringConditionReason.CONFLICT_OF_INTEREST_BREACH, f4?.reason)

        // 5. integrity collapse (< 20)
        val f5 = EndOfCareerEngine.evaluateSeasonalFiringConditions(
            leagueName = "Apex", seasonYear = 2028,
            ownerApprovalRating = 70, cashReservesMillions = 50L,
            unionAgreement = healthyUnion, receivershipState = cleanRec, franchises = teams, leagueIntegrityScore = 19
        )
        assertEquals(FiringConditionReason.INTEGRITY_COLLAPSE, f5?.reason)
    }

    @Test
    fun crisisDirectorUiInspectsGamblingAnomalyInBoxScoreAndCompletesArc() {
        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        vm.createNewCustomLeague("Forensic Test League", SportType.BASKETBALL, CommissionerBackground.ANTITRUST_ATTORNEY)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.setContent {
            val state by vm.uiState.collectAsState()
            MyApplicationTheme {
                CrisisEventsScreen(uiState = state, viewModel = vm)
                if (state.crisisDirectorState.activeArc != null && state.selectedBoxScoreMatch == null) {
                    CrisisDirectorStorylineBottomSheet(
                        state = state.crisisDirectorState,
                        cashReservesMillions = state.cashReservesMillions,
                        onInspectGamblingBoxScore = { vm.inspectGamblingAnomalyBoxScore() },
                        onSelectChoice = { vm.resolveCrisisDirectorChoice(it) }
                    )
                }
                val matchForBox = state.selectedBoxScoreMatch
                val boxScore = matchForBox?.boxScore
                if (matchForBox != null && boxScore != null) {
                    val activeAnomaly = state.crisisDirectorState.activeArc?.gamblingAnomaly
                        ?: state.crisisDirectorState.gamblingAnomalies.firstOrNull { it.matchId == matchForBox.id }
                    BoxScoreModal(
                        match = matchForBox,
                        boxScore = boxScore,
                        anomaly = activeAnomaly,
                        onDismiss = { vm.openBoxScoreModal(null) }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("crisis_events_list")
            .performScrollToNode(hasTestTag("card_crisis_director_deck"))
        composeTestRule.onNodeWithTag("btn_launch_crisis_d").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("crisis_director_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_gambling_anomaly_preview").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_inspect_gambling_box_score").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("box_score_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("banner_box_score_anomaly").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_close_box_score").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_crisis_choice_gamble_a1_freeze_and_audit").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_crisis_choice_gamble_a2_public_dossier").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_crisis_choice_gamble_a3_prop_bet_ban").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertNull(vm.uiState.value.crisisDirectorState.activeArc)
        assertEquals(1, vm.uiState.value.crisisDirectorState.resolvedLogs.size)

        val reloaded = repository.loadCrisisDirectorState()
        assertNotNull(reloaded)
        assertEquals(1, reloaded!!.resolvedLogs.size)
        assertEquals(1, reloaded.gamblingAnomalies.size)
    }

    @Test
    fun retirementAt30SeasonsAppointsSuccessorSavesLegacyPlaqueAndCleanlyResetsDynasty() {
        val baseVm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        baseVm.createNewCustomLeague("Thirty Year Dynasty", SportType.FOOTBALL, CommissionerBackground.MARKETING_MAVEN)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        repository.saveEndOfCareerState(EndOfCareerState(seasonsCompleted = 30, startYear = 2026))

        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(30, vm.uiState.value.endOfCareerState.seasonsCompleted)
        assertTrue(vm.uiState.value.endOfCareerState.canAnnounceRetirement)

        composeTestRule.setContent {
            val state by vm.uiState.collectAsState()
            val plaques by vm.legacyPlaques.collectAsState()
            MyApplicationTheme {
                JobSecurityLegacyScreen(uiState = state, viewModel = vm)
                if (state.endOfCareerState.showSuccessorSelectionModal) {
                    SuccessorSelectionBottomSheetModal(
                        leagueName = state.leagueName,
                        commissionerName = state.commissionerName,
                        seasonsCompleted = state.endOfCareerState.seasonsCompleted,
                        candidates = state.endOfCareerState.successorCandidates,
                        onConfirmSuccessor = { vm.confirmRetirementSuccessor(it) },
                        onDismiss = { vm.dismissSuccessorSelectionModal() }
                    )
                }
                state.endOfCareerState.activeLegacyPlaque?.let { plaque ->
                    LegacyScorePlaqueModal(
                        plaque = plaque,
                        onStartNewDynasty = { vm.startNewDynastyCleanReset() },
                        onDismiss = { vm.dismissLegacyPlaque() }
                    )
                }
                if (state.showHallOfCommissionersModal) {
                    HallOfCommissionersModal(
                        entries = emptyList(),
                        activeCommissionerName = state.commissionerName,
                        activeLeagueName = state.leagueName,
                        onSaveCurrentRun = {},
                        onDeleteRun = {},
                        onDismiss = { vm.openHallOfCommissionersModal(false) },
                        legacyPlaques = plaques
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("job_security_lazy_column")
            .performScrollToNode(hasTestTag("card_retirement_status"))
        composeTestRule.onNodeWithTag("btn_announce_retirement").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("modal_successor_selection").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_select_successor_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_select_successor_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_select_successor_2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_confirm_successor").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("modal_legacy_score_plaque").assertIsDisplayed()
        composeTestRule.onNodeWithTag("text_legacy_plaque_score").performScrollTo().assertIsDisplayed()

        val savedPlaques = MasterLeagueLocalStore(app).loadLegacyScorePlaques()
        assertEquals(1, savedPlaques.size)
        val plaque = savedPlaques.first()
        assertTrue(plaque.legacyScore0To1000 in 0..1000)
        assertEquals(30, plaque.seasonsCompleted)

        composeTestRule.onNodeWithTag("btn_plaque_start_new_dynasty").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.showNewLeagueDialog)

        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Fresh Commissioner",
                leagueName = "Rebooted League",
                sportType = SportType.HOCKEY,
                playerMakeup = PlayerMakeup.MIXED_COED,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.INTEGRITY_TRADITIONALIST
            )
        )
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(vm.uiState.value.endOfCareerState.isFired)
        assertFalse(vm.uiState.value.endOfCareerState.isRetired)
        assertEquals(0, vm.uiState.value.endOfCareerState.seasonsCompleted)
    }

    @Test
    fun gameOverScreenRendersFiringConditionAndTriggersStartNewDynasty() {
        var resetClicked = false
        val outcome = FiredOutcome(
            reason = FiringConditionReason.LEAGUE_CASH_INSOLVENCY,
            headline = "Apex Declared Insolvency (-\$30M)",
            detailSummary = "Cash dropped below -\$25M threshold.",
            seasonYear = 2029,
            triggerMetricLabel = "Cash -\$30M (< -\$25M)"
        )
        composeTestRule.setContent {
            MyApplicationTheme {
                CommissionerFiredGameOverScreen(
                    leagueName = "Apex League",
                    commissionerName = "Commissioner Vance",
                    seasonYear = 2029,
                    seasonsCompleted = 3,
                    firedOutcome = outcome,
                    fallbackSummaryHeadline = null,
                    onStartNewDynasty = { resetClicked = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("screen_commissioner_game_over").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_start_new_dynasty").performScrollTo().performClick()
        assertTrue(resetClicked)
    }

    @Test
    fun solemnMedicalProtocolMutesTabloidBannerInNewsAndSentimentScreens() {
        val baseState = LeagueUiState(
            crisisDirectorState = CrisisDirectorState(
                isSolemnMedicalProtocolActive = true,
                solemnProtocolHeadline = "SOLEMN PROTOCOL ACTIVE: Tabloid headlines muted."
            ),
            recentNews = listOf(
                "TABLOID RUMOR: Star blasts coach on viral podcast!",
                "League releases official medical solidarity fund update."
            )
        )
        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.setContent {
            MyApplicationTheme {
                LeagueNewsComponent(uiState = baseState, viewModel = vm)
            }
        }
        composeTestRule.onNodeWithTag("banner_news_solemn_protocol").assertIsDisplayed()
        composeTestRule.onNodeWithText("TABLOID RUMOR: Star blasts coach on viral podcast!", substring = true)
            .assertDoesNotExist()
    }
}
