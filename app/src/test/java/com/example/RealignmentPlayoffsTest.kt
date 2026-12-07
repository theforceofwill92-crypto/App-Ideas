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
import com.example.ui.screens.RealignmentPlayoffsScreen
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
class RealignmentPlayoffsTest {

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

    private fun newViewModel(): LeagueViewModel {
        val vm = LeagueViewModel(app)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return vm
    }

    @Test
    fun divisionCount4_6_8AndInternationalConferencesWithDivisionIdPersist() {
        val vm = newViewModel()

        // Default is 2 conferences + 6 divisions, every team has a matching divisionId
        assertEquals(6, vm.uiState.value.realignmentPlayoffState.divisions.size)
        assertTrue(vm.uiState.value.franchises.all { it.divisionId.isNotBlank() })

        // Switch to 4 divisions
        vm.setTotalDivisionCount(4)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(4, vm.uiState.value.realignmentPlayoffState.targetDivisionCount)
        assertEquals(4, vm.uiState.value.realignmentPlayoffState.divisions.size)
        val valid4Ids = vm.uiState.value.realignmentPlayoffState.divisions.map { it.id }.toSet()
        assertTrue(vm.uiState.value.franchises.all { it.divisionId in valid4Ids })

        // Switch to 8 divisions + enable European conference
        vm.setTotalDivisionCount(8)
        vm.toggleInternationalConferenceInRealignment(Conference.EUROPEAN, enable = true)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(8, vm.uiState.value.realignmentPlayoffState.divisions.size)
        assertTrue(Conference.EUROPEAN in vm.uiState.value.realignmentPlayoffState.enabledConferences)
        assertTrue(vm.uiState.value.realignmentPlayoffState.divisions.any { it.conference == Conference.EUROPEAN })

        // Verify persistence via repository
        val repo = DatabaseModule.provideLeagueRepository(app)
        val loaded = repo.loadRealignmentPlayoffState()
        assertNotNull(loaded)
        assertEquals(8, loaded!!.first.divisions.size)
        assertTrue(Conference.EUROPEAN in loaded.first.enabledConferences)
    }

    @Test
    fun geographicMismatchAppliesOwnerApprovalAndWeeklyFatigueAndAutoAlignFixes() {
        val vm = newViewModel()
        val nycBefore = vm.uiState.value.franchises.first { it.id == "team_nyc" }
        val initialApproval = nycBefore.ownership.ownerApproval
        assertEquals(TravelFatigueMarketEngine.REGION_EAST, nycBefore.region)

        // Move New York (East) into PACIFIC (expects West) -> triggers Geo Mismatch
        vm.reassignFranchiseToDivisionId("team_nyc", "PACIFIC")
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val afterMove = vm.uiState.value
        val nycMismatch = afterMove.franchises.first { it.id == "team_nyc" }
        assertEquals("PACIFIC", nycMismatch.divisionId)
        assertEquals(initialApproval - 8, nycMismatch.ownership.ownerApproval)
        assertTrue(
            afterMove.realignmentPlayoffState.warnings.any {
                it.type == RealignmentWarningType.GEOGRAPHIC_MISMATCH && it.franchiseId == "team_nyc"
            }
        )

        // Check weekly fatigue engine adds +10 for geographically mismatched teams
        val sampleMatches = afterMove.currentWeekMatches
        val mismatchedSet = afterMove.realignmentPlayoffState.mismatchedTeamIds
        assertTrue("team_nyc" in mismatchedSet)

        val withoutMismatch = TravelFatigueMarketEngine.applyWeeklyFatigueUpdates(
            franchises = afterMove.franchises,
            playedMatches = sampleMatches,
            mismatchedTeamIds = emptySet()
        ).breakdowns.first { it.franchiseId == "team_nyc" }.delta

        val withMismatch = TravelFatigueMarketEngine.applyWeeklyFatigueUpdates(
            franchises = afterMove.franchises,
            playedMatches = sampleMatches,
            mismatchedTeamIds = mismatchedSet
        ).breakdowns.first { it.franchiseId == "team_nyc" }.delta

        assertEquals(withoutMismatch + 10, withMismatch)

        // Auto-Align by Geography fixes mismatch and restores Owner Approval
        vm.autoAlignByGeography()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val fixedNyc = vm.uiState.value.franchises.first { it.id == "team_nyc" }
        assertEquals("ATLANTIC", fixedNyc.divisionId)
        assertEquals(initialApproval, fixedNyc.ownership.ownerApproval)
        assertTrue(vm.uiState.value.realignmentPlayoffState.warnings.none { it.franchiseId == "team_nyc" })
    }

    @Test
    fun historicRivalSeparationWarnsAndAppliesMinus5FanSentiment() {
        val vm = newViewModel()
        val beforeFanMorale = vm.uiState.value.franchises.first().fanMorale
        val beforeBlendedSentiment = vm.uiState.value.fanSentimentState.blendedSentimentScore

        // Separate LA Vipers and Las Vegas (historic PACIFIC rivals) by moving Vegas to NORTHWEST (both West region, so ONLY rival separation triggers)
        vm.reassignFranchiseToDivisionId("team_vegas", "NORTHWEST")
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val afterSep = vm.uiState.value
        assertTrue(
            afterSep.realignmentPlayoffState.warnings.any {
                it.type == RealignmentWarningType.HISTORIC_RIVAL_SEPARATED
            }
        )
        assertEquals(beforeFanMorale - 5, afterSep.franchises.first().fanMorale)
        assertTrue(afterSep.fanSentimentState.blendedSentimentScore < beforeBlendedSentiment)

        // Moving Vegas back to PACIFIC reunites rivals and clears the warning
        vm.reassignFranchiseToDivisionId("team_vegas", "PACIFIC")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(
            vm.uiState.value.realignmentPlayoffState.warnings.none {
                it.type == RealignmentWarningType.HISTORIC_RIVAL_SEPARATED
            }
        )
        assertEquals(beforeFanMorale, vm.uiState.value.franchises.first().fanMorale)
    }

    @Test
    fun playoffFormatPresetsConfigureSeedsByesTvCashAndSentimentModifiers() {
        val vm = newViewModel()
        val baseSentiment = vm.uiState.value.fanSentimentState.blendedSentimentScore
        val baseOwnerApproval = vm.uiState.value.ownerApprovalRating
        val baseUnion = vm.uiState.value.unionAgreement.unionSatisfaction

        // 1) Division Winners Only -> low TV cash (0.65x), +Purist Fan Sentiment, 0 byes
        vm.selectPlayoffFormatPreset(PlayoffFormatPreset.DIVISION_WINNERS_ONLY)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val divOnlyState = vm.uiState.value
        assertEquals(PlayoffFormatPreset.DIVISION_WINNERS_ONLY, divOnlyState.realignmentPlayoffState.selectedPlayoffPreset)
        assertEquals(0, divOnlyState.ruleBook.playoffRules.firstRoundByesCount)
        assertTrue(divOnlyState.fanSentimentState.blendedSentimentScore > baseSentiment)

        val divOnlyRev = LeagueSimulationEngine.calculatePlayoffRoundRevenue(
            seasonYear = 2026,
            week = 15,
            roundLabel = "Semifinals",
            franchises = divOnlyState.franchises,
            activeBroadcast = divOnlyState.activeBroadcast,
            unionAgreement = divOnlyState.unionAgreement,
            rivalryTicketBonusMillions = 4.0,
            facilityValuationGainMillions = 0L,
            playoffTvMultiplier = PlayoffFormatPreset.DIVISION_WINNERS_ONLY.playoffTvMultiplier
        )

        // 2) Standard Wild Card -> #1 & #2 seeds get first-round byes
        vm.selectPlayoffFormatPreset(PlayoffFormatPreset.STANDARD_WILD_CARD)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val stdRules = vm.uiState.value.ruleBook.playoffRules
        assertEquals(2, stdRules.firstRoundByesCount)
        val stdSeeds = calculatePlayoffSeeds(vm.uiState.value.franchises, stdRules)
        assertTrue(stdSeeds[0].hasBye)
        assertTrue(stdSeeds[1].hasBye)
        assertFalse(stdSeeds[2].hasBye)

        val stdRev = LeagueSimulationEngine.calculatePlayoffRoundRevenue(
            seasonYear = 2026,
            week = 15,
            roundLabel = "Semifinals",
            franchises = vm.uiState.value.franchises,
            activeBroadcast = vm.uiState.value.activeBroadcast,
            unionAgreement = vm.uiState.value.unionAgreement,
            rivalryTicketBonusMillions = 4.0,
            facilityValuationGainMillions = 0L,
            playoffTvMultiplier = PlayoffFormatPreset.STANDARD_WILD_CARD.playoffTvMultiplier
        )

        // 3) Expanded 14-Team Bracket -> +25% Playoff TV rev, +Owner Approval, -6 Union Happiness
        vm.selectPlayoffFormatPreset(PlayoffFormatPreset.EXPANDED_14_TEAM_BRACKET)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val expState = vm.uiState.value
        assertEquals(14, expState.ruleBook.playoffRules.fieldSize)
        assertEquals((baseOwnerApproval + 6).coerceIn(5, 100), expState.ownerApprovalRating)
        assertEquals((baseUnion - 6).coerceIn(5, 100), expState.unionAgreement.unionSatisfaction)

        val expRev = LeagueSimulationEngine.calculatePlayoffRoundRevenue(
            seasonYear = 2026,
            week = 15,
            roundLabel = "Global Opening Round",
            franchises = expState.franchises,
            activeBroadcast = expState.activeBroadcast,
            unionAgreement = expState.unionAgreement,
            rivalryTicketBonusMillions = 4.0,
            facilityValuationGainMillions = 0L,
            playoffTvMultiplier = PlayoffFormatPreset.EXPANDED_14_TEAM_BRACKET.playoffTvMultiplier
        )

        assertTrue(divOnlyRev.weeklyBroadcastRevenueMillions < stdRev.weeklyBroadcastRevenueMillions)
        assertEquals(
            stdRev.weeklyBroadcastRevenueMillions * 1.25,
            expRev.weeklyBroadcastRevenueMillions,
            0.01
        )
    }

    @Test
    fun scheduleGeneratorPrioritizes2xDivisionIdThenConferenceThenInterleague() {
        // Build an 8-team, 4-division (2 per division), 2-conference league over 14 weeks
        val base = InitialLeagueData.getInitialFranchises()
        val extraCities = InitialLeagueData.getDefaultCities()
        val chicagoDivMate = base[0].copy(
            id = "team_det",
            cityId = "city_det",
            cityName = "Detroit",
            nickname = "Forge",
            conference = Conference.EASTERN,
            division = Division.CENTRAL,
            divisionId = "CENTRAL",
            region = TravelFatigueMarketEngine.REGION_CENTRAL
        )
        val austinDivMate = base[0].copy(
            id = "team_dal",
            cityId = "city_dal",
            cityName = "Dallas",
            nickname = "Outlaws",
            conference = Conference.WESTERN,
            division = Division.SOUTHWEST,
            divisionId = "SOUTHWEST",
            region = TravelFatigueMarketEngine.REGION_CENTRAL
        )
        val bostonAtlMate = base[0].copy(
            id = "team_bos",
            cityId = "city_bos",
            cityName = "Boston",
            nickname = "Minutemen",
            conference = Conference.EASTERN,
            division = Division.ATLANTIC,
            divisionId = "ATLANTIC",
            region = TravelFatigueMarketEngine.REGION_EAST
        )
        val miamiCentral = base[3].copy(division = Division.ATLANTIC, divisionId = "ATLANTIC")
        val teams = listOf(
            base[0].copy(divisionId = "ATLANTIC"),
            bostonAtlMate,
            base[2].copy(divisionId = "CENTRAL"),
            chicagoDivMate,
            base[1].copy(divisionId = "PACIFIC"),
            base[5].copy(divisionId = "PACIFIC"),
            base[4].copy(divisionId = "SOUTHWEST"),
            austinDivMate
        )

        val plan = ScheduleCalendarEngine.generateFullSeasonSchedule(
            targetYear = 2027,
            regularSeasonWeeks = 14,
            franchises = teams,
            rivalries = emptyList(),
            cities = extraCities,
            sportType = SportType.BASKETBALL
        )
        assertFalse(plan.hasValidationErrors)

        val pairCounts = mutableMapOf<Pair<String, String>, Int>()
        plan.slots.forEach { s ->
            val key = if (s.homeTeamId < s.awayTeamId) s.homeTeamId to s.awayTeamId else s.awayTeamId to s.homeTeamId
            pairCounts[key] = (pairCounts[key] ?: 0) + 1
        }

        val sameDivCounts = mutableListOf<Int>()
        val sameConfCounts = mutableListOf<Int>()
        val interleagueCounts = mutableListOf<Int>()
        for (i in teams.indices) {
            for (j in i + 1 until teams.size) {
                val a = teams[i]
                val b = teams[j]
                val key = if (a.id < b.id) a.id to b.id else b.id to a.id
                val c = pairCounts[key] ?: 0
                when {
                    a.divisionId == b.divisionId -> sameDivCounts.add(c)
                    a.conference == b.conference -> sameConfCounts.add(c)
                    else -> interleagueCounts.add(c)
                }
            }
        }

        // Every same-divisionId pair must meet at least 2x
        assertTrue("Expected every division pair >= 2x games, got $sameDivCounts", sameDivCounts.all { it >= 2 })
        assertTrue(sameDivCounts.average() >= sameConfCounts.average())
        assertTrue(sameConfCounts.average() >= interleagueCounts.average())
    }

    @Test
    fun realignmentAndPlayoffsScreenInteractiveControlsWorkEndToEnd() {
        val vm = newViewModel()
        composeTestRule.setContent {
            val state by vm.uiState.collectAsState()
            MyApplicationTheme {
                RealignmentPlayoffsScreen(uiState = state, viewModel = vm)
            }
        }

        composeTestRule.onNodeWithTag("realignment_playoffs_screen").assertExists()

        // Switch to 4 Divisions -> 8 Divisions -> 6 Divisions
        composeTestRule.onNodeWithTag("chip_division_count_4").performClick()
        composeTestRule.waitForIdle()
        assertEquals(4, vm.uiState.value.realignmentPlayoffState.divisions.size)

        composeTestRule.onNodeWithTag("chip_division_count_8").performClick()
        composeTestRule.waitForIdle()
        assertEquals(8, vm.uiState.value.realignmentPlayoffState.divisions.size)

        composeTestRule.onNodeWithTag("chip_division_count_6").performClick()
        composeTestRule.waitForIdle()
        assertEquals(6, vm.uiState.value.realignmentPlayoffState.divisions.size)

        // Select Expanded 14-Team Bracket preset card
        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("card_playoff_format_selector"))
        composeTestRule.onNodeWithTag("card_playoff_preset_expanded_14_team_bracket")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            PlayoffFormatPreset.EXPANDED_14_TEAM_BRACKET,
            vm.uiState.value.realignmentPlayoffState.selectedPlayoffPreset
        )

        // Reassign team_nyc to PACIFIC via dialog to trigger warning banner
        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("division_card_atlantic"))
        composeTestRule.onNodeWithTag("btn_reassign_team_team_nyc")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_pick_division_PACIFIC")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("card_realignment_warnings"))
        composeTestRule.onNodeWithTag("warning_item_warn_geo_team_nyc")
            .performScrollTo()
            .assertExists()

        // Tap Auto-Align by Geography to resolve warning
        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("card_realignment_structure"))
        composeTestRule.onNodeWithTag("btn_auto_align_by_geography")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("realignment_playoffs_screen")
            .performScrollToNode(hasTestTag("card_realignment_warnings"))
        composeTestRule.onNodeWithTag("banner_alignment_clean")
            .performScrollTo()
            .assertExists()
    }

    @Test
    fun continentBlocTimeZoneAndOverseasThresholdRulesWorkAccurately() {
        val vm = newViewModel()
        assertEquals(
            TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA,
            TravelFatigueMarketEngine.inferContinentBloc("Mexico City", "Mexico")
        )
        assertEquals(
            TravelFatigueMarketEngine.TZ_CT,
            TravelFatigueMarketEngine.inferTimeZoneBelt("Mexico City")
        )

        // Expand Mexico City -> classified NorthAmerica/CT, placed in NA division cleanly
        val pool = InitialLeagueData.getProspectiveMarketPool()
        val monterrey = pool.first { it.id == "city_prospect_monterrey" }
        assertEquals(TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA, monterrey.continentBloc)
        assertEquals(TravelFatigueMarketEngine.TZ_CT, monterrey.timeZoneBelt)
        vm.expandLeague("city_mexico", "Aztecs", 0xFF10B981, OwnershipType.MEDIA_MOGUL)
        val mexicoTeam = vm.uiState.value.franchises.first { it.cityName == "Mexico City" }
        assertEquals(TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA, mexicoTeam.resolvedContinentBloc)
        assertEquals(TravelFatigueMarketEngine.TZ_CT, mexicoTeam.resolvedTimeZoneBelt)
        assertFalse(mexicoTeam.conference.isContinentalInternational)

        // Add 2 overseas teams (< 4 overseas) -> auto-align attaches them to coastal NA divisions with travel warning and keeps Overseas Conferences off
        vm.expandLeague("city_london", "Monarchs", 0xFF8B5CF6, OwnershipType.PRIVATE_EQUITY)
        vm.expandLeague("city_tokyo", "Shoguns", 0xFF06B6D4, OwnershipType.TECH_BILLIONAIRE)
        vm.autoAlignByGeography()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val underThresholdState = vm.uiState.value
        assertEquals(
            setOf(Conference.EASTERN, Conference.WESTERN),
            underThresholdState.ruleBook.enabledConferences
        )
        val londonUnder = underThresholdState.franchises.first { it.cityName == "London" }
        val tokyoUnder = underThresholdState.franchises.first { it.cityName == "Tokyo" }
        assertEquals(Conference.EASTERN, londonUnder.conference)
        assertEquals(Conference.WESTERN, tokyoUnder.conference)
        assertTrue(
            underThresholdState.realignmentPlayoffState.warnings.any {
                it.type == RealignmentWarningType.OVERSEAS_COASTAL_TRAVEL && it.franchiseId == londonUnder.id
            }
        )
        assertTrue(
            underThresholdState.realignmentPlayoffState.warnings.any {
                it.type == RealignmentWarningType.OVERSEAS_COASTAL_TRAVEL && it.franchiseId == tokyoUnder.id
            }
        )

        // Add 2 more overseas teams (4 overseas total) -> auto-align activates needed Overseas Conferences strictly for overseas clubs while keeping NA clubs domestic
        val saoPaulo = pool.first { it.id == "city_prospect_saopaulo" }
        val sydney = pool.first { it.id == "city_prospect_sydney" }
        assertTrue(vm.admitMarketCandidate(saoPaulo))
        assertTrue(vm.admitMarketCandidate(sydney))
        vm.expandLeague(saoPaulo.id, "Condors", 0xFF10B981, OwnershipType.SOVEREIGN_SYNDICATE)
        vm.expandLeague(sydney.id, "Waves", 0xFF0EA5E9, OwnershipType.COMMUNITY_TRUST)
        vm.autoAlignByGeography()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val globalState = vm.uiState.value
        assertTrue(Conference.EUROPEAN in globalState.ruleBook.enabledConferences)
        assertTrue(Conference.SOUTH_AMERICAN in globalState.ruleBook.enabledConferences)
        assertTrue(Conference.ASIA_OCEANIA in globalState.ruleBook.enabledConferences)
        assertFalse(globalState.franchises.first { it.cityName == "Mexico City" }.conference.isContinentalInternational)
        assertEquals(Conference.EUROPEAN, globalState.franchises.first { it.cityName == "London" }.conference)
        assertEquals(Conference.SOUTH_AMERICAN, globalState.franchises.first { it.cityName == "São Paulo" }.conference)
        assertEquals(Conference.ASIA_OCEANIA, globalState.franchises.first { it.cityName == "Tokyo" }.conference)
        assertEquals(Conference.ASIA_OCEANIA, globalState.franchises.first { it.cityName == "Sydney" }.conference)
        assertTrue(globalState.realignmentPlayoffState.warnings.none { it.type == RealignmentWarningType.OVERSEAS_COASTAL_TRAVEL })
    }

    @Test
    fun allNorthAmericanCitiesAlwaysAlignToEastOrWestGeographicalDivisionsAcrossModes() {
        val sampleNaCities = listOf(
            "New York", "Boston", "Toronto", "Montreal", "Miami", "Atlanta",
            "Chicago", "Detroit", "Indianapolis", "New Orleans", "Austin", "Dallas",
            "Mexico City", "Monterrey", "Denver", "Calgary", "Edmonton",
            "Los Angeles", "Seattle", "Vancouver", "Sacramento", "Phoenix"
        )
        val baseTeam = InitialLeagueData.getInitialFranchises().first()
        val syntheticTeams = sampleNaCities.mapIndexed { idx, city ->
            // Intentionally seed some NA teams in mismatched/overseas state to verify auto-align repairs them
            baseTeam.copy(
                id = "na_team_$idx",
                cityId = "na_city_$idx",
                cityName = city,
                nickname = "Club$idx",
                conference = if (idx % 2 == 0) Conference.EUROPEAN else Conference.ASIA_OCEANIA,
                division = Division.WEST_EUROPE,
                divisionId = "WEST_EUROPE",
                region = TravelFatigueMarketEngine.REGION_INTERNATIONAL,
                continentBloc = TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA,
                timeZoneBelt = TravelFatigueMarketEngine.inferTimeZoneBelt(city, TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA)
            )
        }

        val allConfs = Conference.values().toSet()
        listOf(4, 6, 8).forEach { divCount ->
            listOf(setOf(Conference.EASTERN, Conference.WESTERN), allConfs).forEach { confs ->
                val divisions = RealignmentPlayoffEngine.buildDivisionsFor(divCount, confs)
                val aligned = RealignmentPlayoffEngine.autoAlignByGeography(
                    franchises = syntheticTeams,
                    divisions = divisions,
                    enabledConferences = confs,
                    rivalries = emptyList()
                )
                assertTrue(
                    "All NA teams must be placed in EASTERN or WESTERN (divCount=$divCount, confs=$confs)",
                    aligned.all { it.conference == Conference.EASTERN || it.conference == Conference.WESTERN }
                )
                assertTrue(
                    "No NA team may keep International region (divCount=$divCount)",
                    aligned.none { it.region.equals(TravelFatigueMarketEngine.REGION_INTERNATIONAL, ignoreCase = true) }
                )
                val warnings = RealignmentPlayoffEngine.evaluateWarnings(
                    franchises = aligned,
                    divisions = divisions,
                    enabledConferences = confs,
                    rivalries = emptyList()
                )
                assertTrue(
                    "Expected 0 GEOGRAPHIC_MISMATCH warnings for NA teams in divCount=$divCount confs=$confs, got $warnings",
                    warnings.none { it.type == RealignmentWarningType.GEOGRAPHIC_MISMATCH }
                )
            }
        }

        // Verify restricted enabledDivisions fallback preserves East/West geography cleanly
        val twoNaDivs = setOf(Division.ATLANTIC, Division.PACIFIC)
        val (nycConf, nycDiv) = InitialLeagueData.getGeographicAlignment("Montreal", enabledDivisions = twoNaDivs)
        assertEquals(Conference.EASTERN, nycConf)
        assertEquals(Division.ATLANTIC, nycDiv)

        val (vanConf, vanDiv) = InitialLeagueData.getGeographicAlignment("Vancouver", enabledDivisions = twoNaDivs)
        assertEquals(Conference.WESTERN, vanConf)
        assertEquals(Division.PACIFIC, vanDiv)

        val (mexConf, mexDiv) = InitialLeagueData.getGeographicAlignment("Mexico City", enabledDivisions = setOf(Division.ATLANTIC, Division.CENTRAL, Division.PACIFIC))
        assertEquals(Conference.EASTERN, mexConf)
        assertEquals(Division.CENTRAL, mexDiv)
    }

    @Test
    fun viewModelAutoRealignAndContinentalTogglesKeepNorthAmericanTeamsInEastWest() {
        val vm = newViewModel()
        val pool = InitialLeagueData.getProspectiveMarketPool()
        val monterrey = pool.first { it.id == "city_prospect_monterrey" }
        assertTrue(vm.admitMarketCandidate(monterrey))
        vm.expandLeague("city_toronto", "Huskies", 0xFF0EA5E9, OwnershipType.MEDIA_MOGUL)
        vm.expandLeague(monterrey.id, "Sultans", 0xFF10B981, OwnershipType.PRIVATE_EQUITY)
        vm.expandLeague("city_vancouver", "Orcas", 0xFF3B82F6, OwnershipType.TECH_BILLIONAIRE)

        // Intentionally misplace Toronto into EUROPEAN via manual override
        val toronto = vm.uiState.value.franchises.first { it.cityName == "Toronto" }
        vm.createAllContinentalConferences(autoAlignNonNorthAmerican = true, adaptPlayoffs = true)
        vm.reassignFranchiseConferenceDivision(toronto.id, Conference.EUROPEAN, Division.WEST_EUROPE)
        assertEquals(Conference.EUROPEAN, vm.uiState.value.franchises.first { it.id == toronto.id }.conference)

        // Running autoRealignAllFranchisesGeographically restores Toronto and places Monterrey/Vancouver in East/West
        vm.autoRealignAllFranchisesGeographically()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val stateAfter = vm.uiState.value
        val torontoAfter = stateAfter.franchises.first { it.cityName == "Toronto" }
        val monterreyAfter = stateAfter.franchises.first { it.cityName == "Monterrey" }
        val vancouverAfter = stateAfter.franchises.first { it.cityName == "Vancouver" }

        assertEquals(Conference.EASTERN, torontoAfter.conference)
        assertEquals(Division.ATLANTIC, torontoAfter.division)
        assertEquals(Conference.WESTERN, monterreyAfter.conference)
        assertEquals(Conference.WESTERN, vancouverAfter.conference)
        assertTrue(
            stateAfter.franchises.filter { InitialLeagueData.isNorthAmericanCity(it.cityName) }
                .all { it.conference == Conference.EASTERN || it.conference == Conference.WESTERN }
        )
    }

    @Test
    fun prospectiveMarketPoolHasUniqueIdsValidGeographyAndZeroRealignmentMismatchWarnings() {
        val defaults = InitialLeagueData.getDefaultCities()
        val pool = InitialLeagueData.getProspectiveMarketPool()

        assertEquals("Pool IDs must all be unique", pool.size, pool.map { it.id }.toSet().size)
        assertEquals(
            "Pool city names must all be unique",
            pool.size,
            pool.map { it.name.lowercase() }.toSet().size
        )
        val defaultIds = defaults.map { it.id }.toSet()
        val defaultNames = defaults.map { it.name.lowercase() }.toSet()
        assertTrue("Pool must not duplicate default city IDs", pool.none { it.id in defaultIds })
        assertTrue("Pool must not duplicate default city names", pool.none { it.name.lowercase() in defaultNames })

        // Verify newly added North American pro markets and international global football + Asian mega-cities
        val expectedCities = listOf(
            // North America
            "Dallas", "Houston", "Washington", "Denver", "Detroit", "Minneapolis", "Cleveland",
            "Pittsburgh", "Baltimore", "Tampa", "Cincinnati", "St. Louis", "Indianapolis",
            "Milwaukee", "New Orleans", "Orlando", "Columbus", "Buffalo", "Jacksonville",
            "Green Bay", "Memphis", "Oklahoma City", "Sacramento", "Raleigh", "San Jose",
            "Hartford", "Calgary", "Edmonton", "Ottawa", "Winnipeg", "Hamilton", "Regina",
            "Guadalajara", "Tijuana", "Puebla",
            // Europe
            "Manchester", "Liverpool", "Glasgow", "Milan", "Turin", "Naples", "Dortmund",
            "Frankfurt", "Hamburg", "Marseille", "Lyon", "Lisbon", "Porto", "Athens",
            "Istanbul", "Brussels", "Vienna", "Stockholm", "Copenhagen", "Warsaw",
            // South America
            "Lima", "Medellín", "Montevideo", "Belo Horizonte", "Porto Alegre", "Salvador",
            "Curitiba", "Rosario", "Córdoba", "Quito", "Guayaquil", "Asunción",
            // Asia & Oceania
            "Shanghai", "Beijing", "Guangzhou", "Shenzhen", "Hong Kong", "Osaka",
            "Mumbai", "Delhi", "Bengaluru", "Jakarta", "Bangkok", "Taipei",
            "Ho Chi Minh City", "Kuala Lumpur", "Busan", "Riyadh", "Doha", "Auckland"
        )
        val poolNames = pool.map { it.name }.toSet()
        expectedCities.forEach { cityName ->
            assertTrue("Expected expansion market '$cityName' in prospective pool", cityName in poolNames)
        }

        // Verify continent blocs, time zones, and zero geographic mismatch when aligned across all conferences
        val allConfs = Conference.values().toSet()
        val allDivSet = Division.values().toSet()
        val allDivs = RealignmentPlayoffEngine.buildDivisionsFor(15, allConfs)
        val baseTeam = InitialLeagueData.getInitialFranchises().first()

        val syntheticAllMarkets = pool.mapIndexed { idx, market ->
            assertTrue(
                "Market ${market.name} (${market.country}) has invalid continentBloc '${market.continentBloc}'",
                market.continentBloc in TravelFatigueMarketEngine.VALID_CONTINENT_BLOCS
            )
            assertTrue(
                "Market ${market.name} must have a non-blank timeZoneBelt",
                market.timeZoneBelt.isNotBlank()
            )
            val (conf, div) = InitialLeagueData.getGeographicAlignment(
                cityName = market.name,
                enabledConferences = allConfs,
                enabledDivisions = allDivSet
            )
            when (market.continentBloc) {
                TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA ->
                    assertTrue("${market.name} should align to East/West", conf == Conference.EASTERN || conf == Conference.WESTERN)
                TravelFatigueMarketEngine.CONTINENT_EUROPE ->
                    assertEquals("${market.name} should align to EUROPEAN", Conference.EUROPEAN, conf)
                TravelFatigueMarketEngine.CONTINENT_SOUTH_AMERICA ->
                    assertEquals("${market.name} should align to SOUTH_AMERICAN", Conference.SOUTH_AMERICAN, conf)
                TravelFatigueMarketEngine.CONTINENT_ASIA_OCEANIA ->
                    assertEquals("${market.name} should align to ASIA_OCEANIA", Conference.ASIA_OCEANIA, conf)
            }
            val (legacyConf, _) = InitialLeagueData.getGeographicAlignment(
                cityName = market.name,
                enabledConferences = setOf(Conference.EASTERN, Conference.WESTERN)
            )
            assertTrue(
                "Legacy alignment for ${market.name} must keep valid East/West conference",
                legacyConf in setOf(Conference.EASTERN, Conference.WESTERN)
            )
            assertTrue(
                "Generated nickname should be non-blank for ${market.id}",
                FranchiseIdentityEngine.generateRandomRealisticNickname(city = market).isNotBlank()
            )
            baseTeam.copy(
                id = "synth_team_$idx",
                cityId = market.id,
                cityName = market.name,
                nickname = "United$idx",
                conference = conf,
                division = div,
                divisionId = div.name,
                region = market.region,
                continentBloc = market.continentBloc,
                timeZoneBelt = market.timeZoneBelt
            )
        }

        val warnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = syntheticAllMarkets,
            divisions = allDivs,
            enabledConferences = allConfs,
            rivalries = emptyList()
        )
        assertTrue(
            "Expected 0 GEOGRAPHIC_MISMATCH warnings across all prospective markets, got: $warnings",
            warnings.none { it.type == RealignmentWarningType.GEOGRAPHIC_MISMATCH }
        )
        assertTrue(
            "Expected 0 OVERSEAS_COASTAL_TRAVEL warnings when all continental conferences are active, got: $warnings",
            warnings.none { it.type == RealignmentWarningType.OVERSEAS_COASTAL_TRAVEL }
        )
    }

    @Test
    fun scoutingDialogSearchAndRegionalFiltersFilterMarketsCleanly() {
        val vm = newViewModel()
        composeTestRule.setContent {
            val uiState by vm.uiState.collectAsState()
            MyApplicationTheme {
                com.example.ui.screens.MarketsScreen(uiState = uiState, viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_scout_new_markets").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("prospective_markets_dialog").assertIsDisplayed()

        // Filter to Europe and search Manchester
        composeTestRule.onNodeWithTag("prospect_filter_chips_row")
            .performScrollToNode(hasTestTag("filter_prospect_europe"))
        composeTestRule.onNodeWithTag("filter_prospect_europe").performClick()
        composeTestRule.onNodeWithTag("input_prospect_search").performTextInput("Manchester")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_prospect_city_prospect_manchester").assertIsDisplayed()

        // Clear search, switch to Asia-Oceania and search Shanghai
        composeTestRule.onNodeWithTag("btn_clear_prospect_search").performClick()
        composeTestRule.onNodeWithTag("prospect_filter_chips_row")
            .performScrollToNode(hasTestTag("filter_prospect_asia"))
        composeTestRule.onNodeWithTag("filter_prospect_asia").performClick()
        composeTestRule.onNodeWithTag("input_prospect_search").performTextInput("Shanghai")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_prospect_city_prospect_shanghai").assertIsDisplayed()

        // Verify empty state + reset filters
        composeTestRule.onNodeWithTag("btn_clear_prospect_search").performClick()
        composeTestRule.onNodeWithTag("input_prospect_search").performTextInput("AtlantisNonExistent")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("prospects_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_reset_prospect_filters").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("prospects_list").assertIsDisplayed()
    }
}

