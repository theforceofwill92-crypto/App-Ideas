package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.data.LeagueRepository
import com.example.data.MasterLeagueLocalStore
import com.example.model.*
import com.example.ui.components.HallOfCommissionersModal
import com.example.ui.screens.NewGameSetupScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MasterLeagueSetupTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(MASTER_LEAGUE_SCHEMA.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        DatabaseModule.provideLeagueRepository(app).clearPrefsSync()
    }

    @Test
    fun `all five sports apply correct season length playoff format and box score stats`() {
        val vm = LeagueViewModel(app, LeagueRepository(app))

        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Alex Mercer",
                leagueName = "Diamond Classic",
                sportType = SportType.BASEBALL,
                playerMakeup = PlayerMakeup.MIXED_COED,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.INTEGRITY_TRADITIONALIST
            )
        )

        val baseballState = vm.uiState.value
        assertEquals(22, baseballState.ruleBook.regularSeasonWeeks)
        assertEquals(PlayoffSeriesFormat.BEST_OF_7_SERIES, baseballState.playoffSystemState.seriesFormat)
        assertEquals(PlayoffSeriesFormat.BEST_OF_7_SERIES, baseballState.ruleBook.playoffRules.seriesFormat)
        val home = baseballState.franchises[0]
        val away = baseballState.franchises[1]
        assertTrue(home.roster.all { it.position in SportType.BASEBALL.starterPositions.toSet() })

        val sampleMatch = baseballState.currentWeekMatches.first()
        val box = BoxScoreEngine.generateGameBoxScore(
            match = sampleMatch.copy(homeScore = 6, awayScore = 4, isPlayed = true),
            home = home,
            away = away,
            sportType = SportType.BASEBALL,
            ruleBook = baseballState.ruleBook,
            seasonYear = baseballState.currentYear
        )
        assertTrue(box.periods.size in 9..10)
        assertTrue(box.homePlayers.any { it.atBats > 0 || it.inningsPitchedTenths > 0 })

        // Verify remaining 4 sports season weeks & default playoff format
        assertEquals(17, SportType.FOOTBALL.defaultSeasonWeeks)
        assertEquals(PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL, SportType.FOOTBALL.defaultPlayoffFormat)
        assertEquals(20, SportType.SOCCER.defaultSeasonWeeks)
        assertEquals(PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL, SportType.SOCCER.defaultPlayoffFormat)
        assertEquals(18, SportType.BASKETBALL.defaultSeasonWeeks)
        assertEquals(PlayoffSeriesFormat.BEST_OF_7_SERIES, SportType.BASKETBALL.defaultPlayoffFormat)
        assertEquals(18, SportType.HOCKEY.defaultSeasonWeeks)
        assertEquals(PlayoffSeriesFormat.BEST_OF_7_SERIES, SportType.HOCKEY.defaultPlayoffFormat)
    }

    @Test
    fun `player makeup filters procedural name pools across rosters draft and free agency`() {
        val vm = LeagueViewModel(app, LeagueRepository(app))

        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Nadia Vance",
                leagueName = "Women's Premier",
                sportType = SportType.BASKETBALL,
                playerMakeup = PlayerMakeup.WOMEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.LABOR_DIPLOMAT
            )
        )

        val womenState = vm.uiState.value
        val femaleFirsts = ProceduralNamePools.femaleFirstNames.toSet()
        val maleOnlyFirsts = ProceduralNamePools.maleFirstNames.toSet() - femaleFirsts

        val rosterFirstNames = womenState.franchises.flatMap { f -> f.roster.map { it.name.substringBefore(" ") } }
        val draftFirstNames = womenState.upcomingDraftClass.map { it.name.substringBefore(" ") }
        val faFirstNames = womenState.freeAgentPool.map { it.name.substringBefore(" ") }

        assertTrue(rosterFirstNames.all { it in femaleFirsts })
        assertTrue(draftFirstNames.all { it in femaleFirsts })
        assertTrue(faFirstNames.all { it in femaleFirsts })
        assertTrue(rosterFirstNames.none { it in maleOnlyFirsts })

        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Marcus Sterling",
                leagueName = "Men's Gridiron",
                sportType = SportType.FOOTBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.CABLE_BOOM_1990S,
                commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
            )
        )

        val menState = vm.uiState.value
        val maleFirsts = ProceduralNamePools.maleFirstNames.toSet()
        val femaleOnlyFirsts = femaleFirsts - maleFirsts
        assertTrue(menState.franchises.flatMap { f -> f.roster.map { it.name.substringBefore(" ") } }.none { it in femaleOnlyFirsts })
        assertEquals(1995, menState.currentYear)
        assertEquals(45L, menState.unionAgreement.salaryCapMillions)
        assertFalse(menState.rivalLeague.isActive)
    }

    @Test
    fun `eras archetypes and localStorage persistence plus hall of commissioners work end to end`() {
        val vm = LeagueViewModel(app, LeagueRepository(app))

        // 1970s Merger Wars + Media Mogul
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Walter Briggs",
                leagueName = "Heritage Football League",
                sportType = SportType.FOOTBALL,
                playerMakeup = PlayerMakeup.MEN,
                startingEra = StartingEra.MERGER_WARS_1970S,
                commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
            )
        )

        val state1976 = vm.uiState.value
        assertEquals(1976, state1976.currentYear)
        assertEquals(12L, state1976.unionAgreement.salaryCapMillions)
        assertTrue(state1976.rivalLeague.isActive)
        assertEquals(75L, state1976.cashReservesMillions) // 55M era + 20M Media Mogul
        assertEquals(95, state1976.ownerApprovalRating) // 80 + 15
        assertEquals(65, state1976.unionAgreement.unionSatisfaction) // 75 - 10

        val store = MasterLeagueLocalStore(app)
        val persistedSnapshot = store.loadActiveSchemaSnapshot()
        assertNotNull(persistedSnapshot)
        assertEquals("Walter Briggs", persistedSnapshot!!.commissionerName)
        assertEquals(StartingEra.MERGER_WARS_1970S, persistedSnapshot.startingEra)
        assertEquals(12L, persistedSnapshot.salaryCapMillions)

        vm.saveCurrentRunToHallOfCommissioners("Retired Legend")
        assertTrue(vm.hallOfCommissioners.value.any { it.commissionerName == "Walter Briggs" && it.leagueName == "Heritage Football League" })

        // Global Super-League (2035, $300M cap, Overseas Conferences active) + Labor Diplomat
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Elena Torres",
                leagueName = "World Hoops Association",
                sportType = SportType.BASKETBALL,
                playerMakeup = PlayerMakeup.MIXED_COED,
                startingEra = StartingEra.GLOBAL_SUPER_LEAGUE,
                commissionerArchetype = CommissionerArchetype.LABOR_DIPLOMAT
            )
        )

        val state2035 = vm.uiState.value
        assertEquals(2035, state2035.currentYear)
        assertEquals(300L, state2035.unionAgreement.salaryCapMillions)
        assertTrue(Conference.EUROPEAN in state2035.ruleBook.enabledConferences)
        assertTrue(Conference.ASIA_OCEANIA in state2035.ruleBook.enabledConferences)
        assertTrue(Conference.SOUTH_AMERICAN in state2035.ruleBook.enabledConferences)
        assertEquals(10, state2035.franchises.size)
        assertEquals(90, state2035.unionAgreement.unionSatisfaction) // 75 + 15
        assertEquals(70, state2035.ownerApprovalRating) // 80 - 10
        assertEquals(86, state2035.fanSentimentState.casualSentimentScore) // 76 + 10

        // Integrity Traditionalist (+15 Sponsors, +10 Fans)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Judge Harlan",
                leagueName = "Classic Nine",
                sportType = SportType.BASEBALL,
                playerMakeup = PlayerMakeup.WOMEN,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.INTEGRITY_TRADITIONALIST
            )
        )
        val stateTrad = vm.uiState.value
        assertEquals(95, stateTrad.sponsorTrustScore) // 80 + 15
        assertEquals(86, stateTrad.fanSentimentState.casualSentimentScore) // 76 + 10
    }

    @Test
    fun `new game setup screen and hall of commissioners modal render and submit config`() {
        var submittedConfig: NewGameSetupConfig? = null
        var hallOpened = false

        composeTestRule.setContent {
            MyApplicationTheme {
                NewGameSetupScreen(
                    savedRunsCount = 2,
                    onDismiss = {},
                    onOpenHallOfCommissioners = { hallOpened = true },
                    onCreateLeague = { submittedConfig = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("commissioner_name_input").performTextReplacement("Jordan Bell")
        composeTestRule.onNodeWithTag("league_name_input").performTextReplacement("Global Diamond League")
        composeTestRule.onNodeWithTag("btn_hall_of_commissioners").performClick()
        assertTrue(hallOpened)

        composeTestRule.onNodeWithTag("new_game_setup_screen")
            .performScrollToNode(hasTestTag("sport_choice_BASEBALL"))
        composeTestRule.onNodeWithTag("sport_choice_BASEBALL").performClick()

        composeTestRule.onNodeWithTag("new_game_setup_screen")
            .performScrollToNode(hasTestTag("makeup_choice_WOMEN"))
        composeTestRule.onNodeWithTag("makeup_choice_WOMEN").performClick()

        composeTestRule.onNodeWithTag("new_game_setup_screen")
            .performScrollToNode(hasTestTag("era_choice_GLOBAL_SUPER_LEAGUE"))
        composeTestRule.onNodeWithTag("era_choice_GLOBAL_SUPER_LEAGUE").performClick()

        composeTestRule.onNodeWithTag("new_game_setup_screen")
            .performScrollToNode(hasTestTag("archetype_choice_INTEGRITY_TRADITIONALIST"))
        composeTestRule.onNodeWithTag("archetype_choice_INTEGRITY_TRADITIONALIST").performClick()

        composeTestRule.onNodeWithTag("confirm_create_league_button").performClick()

        assertNotNull(submittedConfig)
        assertEquals("Jordan Bell", submittedConfig!!.commissionerName)
        assertEquals("Global Diamond League", submittedConfig!!.leagueName)
        assertEquals(SportType.BASEBALL, submittedConfig!!.sportType)
        assertEquals(PlayerMakeup.WOMEN, submittedConfig!!.playerMakeup)
        assertEquals(StartingEra.GLOBAL_SUPER_LEAGUE, submittedConfig!!.startingEra)
        assertEquals(CommissionerArchetype.INTEGRITY_TRADITIONALIST, submittedConfig!!.commissionerArchetype)
    }

    @Test
    fun `hall of commissioners modal displays archived entries`() {
        val sampleEntry = HallOfCommissionersEntry(
            id = "run_test_1",
            commissionerName = "Claire Sterling",
            leagueName = "Super Gridiron",
            sportType = SportType.FOOTBALL,
            playerMakeup = PlayerMakeup.MIXED_COED,
            startingEra = StartingEra.MERGER_WARS_1970S,
            archetype = CommissionerArchetype.MEDIA_MOGUL,
            startYear = 1976,
            endYear = 1984,
            currentWeek = 17,
            seasonsServed = 8,
            lastChampionName = "Austin Outlaws",
            championshipsAwarded = 8,
            peakValuationMillions = 680L,
            finalCashMillions = 140L,
            legacyPoints = 940,
            legacyTierTitle = "Golden Era Architect",
            outcomeStatus = "Retired Champion"
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                HallOfCommissionersModal(
                    entries = listOf(sampleEntry),
                    activeCommissionerName = "Current Commish",
                    activeLeagueName = "Apex League",
                    onSaveCurrentRun = {},
                    onDeleteRun = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("modal_hall_of_commissioners").assertIsDisplayed()
        composeTestRule.onNodeWithText("Claire Sterling").assertIsDisplayed()
        composeTestRule.onNodeWithText("Super Gridiron • 1976–1984").assertIsDisplayed()
        composeTestRule.onNodeWithText("Retired Champion").assertIsDisplayed()
    }
}
