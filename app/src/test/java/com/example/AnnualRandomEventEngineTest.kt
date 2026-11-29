package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.screens.CrisisEventsScreen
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
@Config(sdk = [34])
class AnnualRandomEventEngineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Application
    private lateinit var repository: LeagueRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>() as Application
        context.getSharedPreferences("apex_league_settings", Context.MODE_PRIVATE).edit().clear().commit()
        repository = LeagueRepository(context)
    }

    private fun sponsorsWithApparel(): LeagueSponsorsState = LeagueSponsorsState(
        apparel = LeagueSponsorContract(
            id = "spon_app_annual",
            slotType = LeagueSponsorSlotType.APPAREL,
            name = "ApexStride Performance",
            payout = 25L,
            yearsLeft = 3,
            perkType = LeagueSponsorPerkType.MERCH_BOOST,
            scandalSensitivity = SponsorScandalSensitivity.HIGH
        )
    )

    @Test
    fun triggersOncePerYearRandomlyWithinFirstFourWeeks() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val cities = InitialLeagueData.getDefaultCities()
        val broadcast = InitialLeagueData.getInitialBroadcastDeals()[0]
        val sponsorship = InitialLeagueData.getDefaultActiveSponsorship()
        val union = LaborUnionAgreement()
        val offState = OfficiatingEngine.createDefaultState(franchises, 1, emptyList())
        val sponsors = sponsorsWithApparel()

        val observedTriggerWeeks = mutableSetOf<Int>()
        val observedCategories = mutableSetOf<AnnualEventCategory>()

        for (seed in 1..40) {
            var annualState = AnnualRandomEventState()
            var crisisState = CrisisSystemState()
            var endorsementState = EndorsementCrisisState()
            var rsnState = RsnCrisisState()
            var sponsorState = sponsors
            val triggersThisSeason = mutableListOf<Int>()
            val rng = Random(seed)

            for (week in 1..16) {
                val res = AnnualRandomEventEngine.evaluateRegularSeasonWeek(
                    annualState = annualState,
                    seasonYear = 2026,
                    week = week,
                    regularSeasonWeeks = 16,
                    sportType = SportType.BASKETBALL,
                    franchises = franchises,
                    cities = cities,
                    activeBroadcast = broadcast,
                    activeSponsorship = sponsorship,
                    leagueIntegrityScore = 82,
                    unionAgreement = union,
                    officiatingState = offState,
                    crisisState = crisisState,
                    existingDilemmaThisWeek = null,
                    sponsorsState = sponsorState,
                    endorsementCrisis = endorsementState,
                    rsnCrisis = rsnState,
                    random = rng
                )
                annualState = res.updatedAnnualState
                crisisState = res.updatedCrisisState
                sponsorState = res.updatedSponsorsState
                endorsementState = res.updatedEndorsementCrisis
                rsnState = res.updatedRsnCrisis
                if (res.triggered) {
                    triggersThisSeason.add(week)
                    observedTriggerWeeks.add(week)
                    res.selectedCategory?.let { observedCategories.add(it) }
                }
            }

            assertEquals("Seed $seed must trigger strictly 1 annual event", 1, triggersThisSeason.size)
            assertTrue(
                "Seed $seed trigger week ${triggersThisSeason.first()} must be in Weeks 1..4",
                triggersThisSeason.first() in 1..4
            )
            assertTrue(annualState.hasTriggeredForSeason(2026))
        }

        assertEquals(
            "Random window should distribute triggers across all first 4 weeks",
            setOf(1, 2, 3, 4),
            observedTriggerWeeks
        )
        assertEquals(
            "Combined pool should select across Crisis Events, Crisis Storylines, and League Scandals",
            setOf(
                AnnualEventCategory.CRISIS_EVENT,
                AnnualEventCategory.CRISIS_STORYLINE,
                AnnualEventCategory.LEAGUE_SCANDAL
            ),
            observedCategories
        )
    }

    @Test
    fun neverRepeatsSameEventInBackToBackSeasonsAcrossThirtyConsecutiveYears() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val cities = InitialLeagueData.getDefaultCities()
        val broadcast = InitialLeagueData.getInitialBroadcastDeals()[0]
        val sponsorship = InitialLeagueData.getDefaultActiveSponsorship()
        val union = LaborUnionAgreement()
        val offState = OfficiatingEngine.createDefaultState(franchises, 1, emptyList())
        val sponsors = sponsorsWithApparel()

        var annualState = AnnualRandomEventState()
        val rng = Random(2026)
        var previousSeasonEventKey: String? = null
        val triggeredKeys = mutableListOf<String>()

        for (year in 2026..2060) {
            var triggersThisYear = 0
            var eventKeyThisYear: String? = null
            for (week in 1..16) {
                // Fresh non-blocked per-season containers so all 3 categories stay eligible each new year
                val res = AnnualRandomEventEngine.evaluateRegularSeasonWeek(
                    annualState = annualState,
                    seasonYear = year,
                    week = week,
                    regularSeasonWeeks = 16,
                    sportType = SportType.BASKETBALL,
                    franchises = franchises,
                    cities = cities,
                    activeBroadcast = broadcast,
                    activeSponsorship = sponsorship,
                    leagueIntegrityScore = 80,
                    unionAgreement = union,
                    officiatingState = offState,
                    crisisState = CrisisSystemState(),
                    existingDilemmaThisWeek = null,
                    sponsorsState = sponsors,
                    endorsementCrisis = EndorsementCrisisState(),
                    rsnCrisis = RsnCrisisState(),
                    random = rng
                )
                annualState = res.updatedAnnualState
                if (res.triggered) {
                    triggersThisYear++
                    eventKeyThisYear = res.selectedEventKey
                    assertTrue("Trigger week $week in $year must be within 1..4", week in 1..4)
                }
            }

            assertEquals("Year $year must trigger exactly once", 1, triggersThisYear)
            assertNotNull("Year $year must select an event key", eventKeyThisYear)
            if (previousSeasonEventKey != null) {
                assertNotEquals(
                    "Season $year must NEVER repeat previous season event ($previousSeasonEventKey)",
                    previousSeasonEventKey,
                    eventKeyThisYear
                )
            }
            previousSeasonEventKey = eventKeyThisYear
            triggeredKeys.add(eventKeyThisYear!!)
        }

        // Also directly test forced 1-to-1 exclusion in backToBackExcludedKey when category only has 1 eligible storyline
        val rsnLastYearState = AnnualRandomEventState(
            plannedYear = 2026,
            plannedTriggerWeek = 2,
            triggeredInYear = 2026,
            lastSeasonYear = 2026,
            lastSeasonEventKey = AnnualStorylineType.RSN_COLLAPSE.eventKey
        )
        val eligibleWithoutApparel = AnnualRandomEventEngine.eligibleCandidates(
            annualState = rsnLastYearState,
            seasonYear = 2027,
            franchises = franchises,
            crisisState = CrisisSystemState(),
            hasActiveDilemma = false,
            sponsorsState = LeagueSponsorsState(), // No apparel/beverage -> RSN is the only storyline, and it ran in 2026!
            endorsementCrisis = EndorsementCrisisState(),
            rsnCrisis = RsnCrisisState()
        )
        assertFalse(
            "RSN Collapse from 2026 must be excluded in 2027",
            eligibleWithoutApparel.any { it.key == AnnualStorylineType.RSN_COLLAPSE.eventKey }
        )

        // Verify in 2028 (after a different 2027 event), RSN Collapse is eligible again!
        val year2028Eligible = AnnualRandomEventEngine.eligibleCandidates(
            annualState = rsnLastYearState.copy(
                lastSeasonYear = 2027,
                lastSeasonEventKey = "crisis:SPORTSBOOK_INTEGRITY"
            ),
            seasonYear = 2028,
            franchises = franchises,
            crisisState = CrisisSystemState(),
            hasActiveDilemma = false,
            sponsorsState = LeagueSponsorsState(),
            endorsementCrisis = EndorsementCrisisState(),
            rsnCrisis = RsnCrisisState()
        )
        assertTrue(
            "RSN Collapse should become eligible again once an intervening season had another event",
            year2028Eligible.any { it.key == AnnualStorylineType.RSN_COLLAPSE.eventKey }
        )
    }

    @Test
    fun coreSimulationViewModelTriggersExactlyOneAnnualEventInWeeksOneToFourPerSeason() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        // If league starts in PRE_SEASON, advance into Regular Season Week 1; otherwise already at Regular Season Week 1
        if (vm.uiState.value.seasonPhase == SeasonPhase.PRE_SEASON) {
            vm.advanceWeek()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        assertEquals(SeasonPhase.REGULAR_SEASON, vm.uiState.value.seasonPhase)
        assertEquals(1, vm.uiState.value.currentWeek)

        val regWeeks = vm.uiState.value.ruleBook.regularSeasonWeeks
        var weeksSimulated = 0
        while (vm.uiState.value.seasonPhase == SeasonPhase.REGULAR_SEASON && weeksSimulated < regWeeks + 5) {
            // Clear any blocking modal/dilemma/flex so simulation keeps progressing across all 16 weeks
            val current = vm.uiState.value
            if (current.activeDilemma != null) {
                vm.resolveDilemma(0)
                Shadows.shadowOf(Looper.getMainLooper()).idle()
            } else if (current.endorsementCrisis.isModalActive) {
                val stage = current.endorsementCrisis.activeStage ?: current.endorsementCrisis.stage
                val choice = if (stage == 1) EndorsementCrisisPath.FINE_AND_WARN else EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN
                vm.resolveEndorsementCrisisChoice(choice)
                Shadows.shadowOf(Looper.getMainLooper()).idle()
            } else if (current.rsnCrisis.isModalActive) {
                val stage = current.rsnCrisis.activeStage ?: current.rsnCrisis.stage
                val choice = if (stage == 1) RsnCrisisPath.REFUSE_AID else RsnCrisisPath.SELL_TO_TECH_STREAMER
                vm.resolveRsnCrisisChoice(choice)
                Shadows.shadowOf(Looper.getMainLooper()).idle()
            } else if (current.seasonScheduleState.activeFlexDemand != null) {
                vm.resolveNetworkFlexDemand(approve = false)
                Shadows.shadowOf(Looper.getMainLooper()).idle()
            }
            vm.advanceWeek()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            weeksSimulated++
        }

        val postSeasonAnnual = vm.uiState.value.annualRandomEventState
        val year2026Records = postSeasonAnnual.history.filter { it.seasonYear == 2026 }
        assertEquals("Exactly 1 annual random event should be recorded for 2026", 1, year2026Records.size)
        assertTrue(
            "Recorded annual event week (${year2026Records.first().weekNumber}) must be in Weeks 1..4",
            year2026Records.first().weekNumber in 1..4
        )
        assertTrue(postSeasonAnnual.hasTriggeredForSeason(2026))
    }

    @Test
    fun repositoryPersistsAndRestoresAnnualRandomEventState() {
        val state = AnnualRandomEventState(
            plannedYear = 2027,
            plannedTriggerWeek = 3,
            triggeredInYear = 2026,
            lastSeasonYear = 2026,
            lastSeasonEventKey = "scandal:INSIDER_ODDS_WHISPER",
            lastTriggeredEventKey = "scandal:INSIDER_ODDS_WHISPER",
            lastTriggeredEventTitle = "League Scandal: Insider Odds & Referee Line Whisper",
            lastTriggeredCategory = AnnualEventCategory.LEAGUE_SCANDAL,
            lastTriggeredWeek = 2,
            history = listOf(
                AnnualRandomEventRecord(
                    seasonYear = 2026,
                    weekNumber = 2,
                    category = AnnualEventCategory.LEAGUE_SCANDAL,
                    eventKey = "scandal:INSIDER_ODDS_WHISPER",
                    title = "League Scandal: Insider Odds & Referee Line Whisper"
                )
            ),
            lastSummary = "Y2026 W2 [League Scandal]: Insider Odds & Referee Line Whisper"
        )

        repository.saveAnnualRandomEventState(state)
        val loaded = repository.loadAnnualRandomEventState()
        assertNotNull(loaded)
        assertEquals(state, loaded)
    }

    @Test
    fun crisisEventsScreenDisplaysAnnualRandomEventWatchCard() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.setContent {
            MyApplicationTheme {
                CrisisEventsScreen(
                    uiState = LeagueUiState(
                        currentYear = 2026,
                        currentWeek = 2,
                        annualRandomEventState = AnnualRandomEventState(
                            plannedYear = 2026,
                            plannedTriggerWeek = 2,
                            triggeredInYear = 2026,
                            lastSeasonYear = 2026,
                            lastSeasonEventKey = "storyline:RSN_COLLAPSE",
                            lastTriggeredEventKey = "storyline:RSN_COLLAPSE",
                            lastTriggeredEventTitle = "The RSN Cable Collapse",
                            lastTriggeredCategory = AnnualEventCategory.CRISIS_STORYLINE,
                            lastTriggeredWeek = 2,
                            history = listOf(
                                AnnualRandomEventRecord(
                                    seasonYear = 2026,
                                    weekNumber = 2,
                                    category = AnnualEventCategory.CRISIS_STORYLINE,
                                    eventKey = "storyline:RSN_COLLAPSE",
                                    title = "The RSN Cable Collapse"
                                )
                            )
                        )
                    ),
                    viewModel = vm
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("crisis_events_list")
            .performScrollToNode(hasTestTag("card_annual_random_event_watch"))
        composeTestRule.onNodeWithTag("card_annual_random_event_watch").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fired Y2026").assertIsDisplayed()
    }
}
