package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.DatabaseModule
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.components.NewsCardItem
import com.example.ui.components.RechartsAreaChart
import com.example.ui.components.RechartsBarChart
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.CoreSimulationViewModel
import com.example.viewmodel.LeagueUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CrashFixRegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        DatabaseModule.resetForTesting()
    }

    @Test
    fun leagueRepositoryDeserializationSurvivesCorruptOrTruncatedJson() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        DatabaseModule.setTestDatabase(db)
        val repo = DatabaseModule.provideAppContainer(context).leagueRepository

        // Truncated/corrupted JSON must fall back cleanly instead of throwing JSONException
        val fallbackFranchises = repo.deserializeFranchises("{not_valid_json", 2026)
        assertTrue(fallbackFranchises.isNotEmpty())

        val partialFranchiseJson = """[{"id":"custom_1","cityName":"Seattle"}]"""
        val partialFranchises = repo.deserializeFranchises(partialFranchiseJson, 2026)
        assertEquals(1, partialFranchises.size)
        assertEquals("Seattle", partialFranchises.first().cityName)

        assertTrue(repo.deserializeCities("<<<corrupt>>>").isNotEmpty())
        assertTrue(repo.deserializeCampaigns("[{\"broken\"").isNotEmpty())
        assertTrue(repo.deserializeHistory("broken").isEmpty())
        assertTrue(repo.deserializeStringList("broken").isEmpty())
        assertTrue(repo.deserializeFreeAgents("broken").isEmpty())
        assertTrue(repo.deserializeFreeAgentTransactions("broken").isEmpty())
    }

    @Test
    fun playoffBracketAndAdvanceWeekSurviveEdgeTeamCountsAndMissingMatchRefs() {
        val allFranchises = InitialLeagueData.getInitialFranchises()
        val rules = PlayoffRules(fieldSize = 8, firstRoundByesCount = 1)
        val simVm = CoreSimulationViewModel()

        // 3-team & 5-team bracket generation should never throw IndexOutOfBoundsException
        val threeTeamBracket = LeagueSimulationEngine.buildInitialPlayoffBracket(
            week = 15,
            franchises = allFranchises.take(3),
            playoffRules = rules,
            rivalries = emptyList(),
            cities = emptyList()
        )
        assertNotNull(threeTeamBracket)
        assertEquals(1, threeTeamBracket!!.first.size)

        val fiveTeamBracket = LeagueSimulationEngine.buildInitialPlayoffBracket(
            week = 15,
            franchises = allFranchises.take(5),
            playoffRules = rules,
            rivalries = emptyList(),
            cities = emptyList()
        )
        assertNotNull(fiveTeamBracket)
        assertEquals(1, fiveTeamBracket!!.first.size)

        // Advance playoffs cleanly with a 5-team league (Wild Card -> Semis -> Finals)
        var state5 = LeagueUiState(
            franchises = allFranchises.take(5),
            currentWeek = 15,
            seasonPhase = SeasonPhase.PLAYOFFS,
            playoffMatches = fiveTeamBracket.first,
            ruleBook = LeagueRuleBook(playoffRules = rules)
        )
        repeat(4) {
            if (state5.seasonPhase == SeasonPhase.PLAYOFFS) {
                state5 = simVm.advanceWeek(state5)
            }
        }
        assertEquals(SeasonPhase.OFF_SEASON, state5.seasonPhase)

        // Missing franchise ID inside unplayed playoffMatches must not throw NPE/NoSuchElementException
        val ghostMatchState = LeagueUiState(
            franchises = allFranchises.take(4),
            currentWeek = 15,
            seasonPhase = SeasonPhase.PLAYOFFS,
            playoffMatches = listOf(
                GameMatch(
                    id = "ghost_match",
                    week = 15,
                    homeTeamId = "non_existent_home",
                    awayTeamId = "non_existent_away",
                    roundName = "Championship Finals"
                )
            )
        )
        val recoveredState = simVm.advanceWeek(ghostMatchState)
        assertNotNull(recoveredState)
    }

    @Test
    fun minorLeagueAdvancePlayoffRoundHandlesMissingAffiliateIdsSafely() {
        val franchises = InitialLeagueData.getInitialFranchises().take(4)
        val synced = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = franchises,
            currentMinorState = null,
            sportType = SportType.BASKETBALL,
            seasonYear = 2026
        )
        val ghostMinorState = synced.minorState.copy(
            playoffMatches = listOf(
                MinorLeagueMatch(
                    id = "min_ghost_1",
                    week = 15,
                    homeAffiliateId = "missing_aff_1",
                    homeAffiliateName = "Missing A",
                    awayAffiliateId = "missing_aff_2",
                    awayAffiliateName = "Missing B",
                    isPlayoff = true,
                    roundName = "Minor Finals"
                )
            )
        )
        val res = MinorLeagueEngine.advancePlayoffRound(
            currentMinorState = ghostMinorState,
            franchises = franchises,
            sportType = SportType.BASKETBALL,
            week = 15,
            seasonYear = 2026,
            completeAllRemainingRounds = true
        )
        assertNotNull(res.minorState)
    }

    private fun makeSnapshot(week: Int, label: String, cash: Float, rev: Float, exp: Float) =
        FinancialSnapshot(
            periodLabel = label,
            weekNumber = week,
            broadcastRevenue = rev * 0.5f,
            sponsorshipRevenue = rev * 0.5f,
            expansionFeeRevenue = 0f,
            luxuryTaxRevenue = 0f,
            totalRevenue = rev,
            operationsExpense = exp * 0.7f,
            marketingExpense = exp * 0.15f,
            welfareAndGrantsExpense = exp * 0.15f,
            totalExpenses = exp,
            netCashFlow = rev - exp,
            cashReserves = cash,
            valuation = 2000f + cash
        )

    @Test
    fun chartsDoNotCrashWhenDataShrinksWhileBarOrPointSelected() {
        val snapshotsState = mutableStateOf(
            listOf(
                makeSnapshot(1, "W1", 100f, 40f, 25f),
                makeSnapshot(2, "W2", 118f, 44f, 26f),
                makeSnapshot(3, "W3", 139f, 48f, 27f),
                makeSnapshot(4, "W4", 163f, 52f, 28f)
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                RechartsAreaChart(data = snapshotsState.value)
                RechartsBarChart(data = snapshotsState.value)
            }
        }

        // Tap both charts to select an index, then shrink the data list to 1 item
        composeTestRule.onNodeWithTag("recharts_area_chart").performClick()
        composeTestRule.onNodeWithTag("recharts_bar_chart").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.runOnUiThread {
            snapshotsState.value = listOf(
                makeSnapshot(1, "W1", 100f, 40f, 25f)
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recharts_area_chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recharts_bar_chart").assertIsDisplayed()
    }

    @Test
    fun newsCardWithDuplicateMentionedPlayerIdsRendersWithoutDuplicateKeyCrash() {
        val sampleNews = LeagueNewsItem(
            id = "news_dup_1",
            headline = "Star Guard Extends Contract",
            summary = "Top guard leads club into playoffs.",
            category = NewsCategory.FREE_AGENCY,
            impact = NewsImpact.MAJOR,
            timestampLabel = "Season 2026 • Week 4"
        )
        val duplicateMentions = listOf(
            PlayerReferenceLink(playerId = "p_dup", playerName = "Alex Mercer", teamName = "NYC"),
            PlayerReferenceLink(playerId = "p_dup", playerName = "Alex Mercer II", teamName = "LA")
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                NewsCardItem(
                    item = sampleNews,
                    onClick = {},
                    onExecuteAction = {},
                    mentionedPlayers = duplicateMentions
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_news_item").assertIsDisplayed()
    }
}
