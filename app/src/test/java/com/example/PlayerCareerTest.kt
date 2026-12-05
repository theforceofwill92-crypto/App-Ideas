package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.DatabaseModule
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.components.BoxScoreModal
import com.example.ui.components.LeagueNewsComponent
import com.example.ui.components.PlayerCareerModal
import com.example.ui.screens.RecordBookScreen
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
class PlayerCareerTest {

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
    fun initialCharterPlayersReceiveDraftYearDraftPickAgeLogsAndMilestones() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val (seededFranchises, profiles) = PlayerCareerEngine.seedInitialCareerProfiles(
            franchises = franchises,
            sportType = SportType.BASKETBALL,
            currentYear = 2026
        )

        val allPlayers = seededFranchises.flatMap { it.roster }
        assertTrue("Expected charter roster players", allPlayers.isNotEmpty())
        allPlayers.forEach { p ->
            assertTrue("draftYear must be set", p.draftYear in 2010..2026)
            assertTrue("draftPick must be > 0", p.draftPick > 0)
            assertTrue("age must be realistic", p.age >= 19)
            assertTrue("milestones must include DRAFTED", p.milestones.any { it.type == MilestoneType.DRAFTED })
            assertTrue("playerCareers map must contain ${p.id}", profiles.containsKey(p.id))
        }
    }

    @Test
    fun offseasonAgeProgressionFollowsAgeTiersAndRetirementOddsAfter34() {
        val youth = RosterPlayer(
            id = "p_youth",
            name = "Young Phenom",
            franchiseId = "team_ny",
            position = "PG",
            overallRating = 78,
            age = 21,
            salaryMillions = 8L,
            contractYearsRemaining = 3,
            potentialRating = 88
        )
        val prime = RosterPlayer(
            id = "p_prime",
            name = "Prime Star",
            franchiseId = "team_ny",
            position = "SF",
            overallRating = 89,
            age = 26,
            salaryMillions = 24L,
            contractYearsRemaining = 4,
            potentialRating = 89
        )
        val vet = RosterPlayer(
            id = "p_vet",
            name = "Veteran Legend",
            franchiseId = "team_ny",
            position = "C",
            overallRating = 86,
            age = 33,
            salaryMillions = 20L,
            contractYearsRemaining = 2,
            potentialRating = 86
        )
        val elder = RosterPlayer(
            id = "p_elder",
            name = "Iron Elder",
            franchiseId = "team_ny",
            position = "PF",
            overallRating = 82,
            age = 38,
            salaryMillions = 12L,
            contractYearsRemaining = 1,
            potentialRating = 86
        )

        val (youthAfter, youthDelta) = PlayerCareerEngine.applyOffseasonAgeProgression(youth, 2026, Random(42))
        assertEquals(22, youthAfter.age)
        assertTrue("Youth 19-23 must gain +2 to +4 OVR", youthDelta.ovrDelta in 2..4)
        assertEquals(78 + youthDelta.ovrDelta, youthAfter.overallRating)
        assertFalse(youthAfter.isRetired)

        val (primeAfter, primeDelta) = PlayerCareerEngine.applyOffseasonAgeProgression(prime, 2026, Random(42))
        assertEquals(27, primeAfter.age)
        assertEquals(0, primeDelta.ovrDelta)
        assertEquals(89, primeAfter.overallRating)
        assertFalse(primeAfter.isRetired)

        val (vetAfter, vetDelta) = PlayerCareerEngine.applyOffseasonAgeProgression(vet, 2026, Random(42))
        assertEquals(34, vetAfter.age)
        assertTrue("Player 30+ must lose -2 to -4 OVR", vetDelta.ovrDelta in -4..-2)
        assertEquals(0.0, PlayerCareerEngine.retirementProbabilityForAge(34), 0.0001)
        assertFalse("Age 33-34 has 0% retirement odds", vetAfter.isRetired)

        assertTrue(PlayerCareerEngine.retirementProbabilityForAge(35) > 0.0)
        assertTrue(
            PlayerCareerEngine.retirementProbabilityForAge(39) >
                PlayerCareerEngine.retirementProbabilityForAge(35)
        )
        // Verify elder can retire across seeds
        val retiredAny = (1..20).any { seed ->
            PlayerCareerEngine.applyOffseasonAgeProgression(elder, 2026, Random(seed)).first.isRetired
        }
        assertTrue("Player over 34 must have rising retirement chance", retiredAny)
    }

    @Test
    fun seasonEndAppendsCompactLogsAndMilestonesIncludingMvpChampionshipAndRivalDefection() {
        val baseFranchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).take(2)
        val champion = baseFranchises[0]
        val mvpPlayer = champion.roster.first()
        val seasonStats = mapOf(
            mvpPlayer.id to PlayerSeasonStats(
                playerId = mvpPlayer.id,
                playerName = mvpPlayer.name,
                franchiseId = champion.id,
                franchiseName = champion.teamFullName,
                position = mvpPlayer.position,
                seasonYear = 2026,
                overallRating = mvpPlayer.overallRating,
                gamesPlayed = 14,
                playoffGamesPlayed = 4,
                totalPoints = 540,
                totalRebounds = 140,
                totalAssists = 162,
                totalStealsBlocks = 42,
                bestGamePoints = 48
            )
        )
        val ceremony = YearlyAwardsCeremony(
            year = 2026,
            hostCity = "New York",
            ceremonyTitle = "2026 Apex Honors",
            awards = listOf(
                YearlyAwardWinner(
                    id = "aw_mvp_2026",
                    year = 2026,
                    awardType = AnnualAwardType.LEAGUE_MVP,
                    winnerName = mvpPlayer.name,
                    position = mvpPlayer.position,
                    franchiseId = champion.id,
                    franchiseName = champion.teamFullName,
                    primaryStatLine = "30.0 PPG • 9.0 APG",
                    supportingNarrative = "Dominant MVP campaign.",
                    scoreValue = 98.0
                )
            )
        )
        val rivalStar = FreeAgentPlayer(
            id = "rival_star_1",
            name = "Marcus Defector",
            position = "SG",
            overallRating = 90,
            age = 27,
            archetype = "Scorer",
            experienceYears = 6,
            askingSalaryMillions = 24L,
            preferredYears = 3,
            formerFranchiseName = "Los Angeles",
            bioTag = "All-League Guard"
        )
        val rivalLeague = RivalLeague(
            name = "Continental Hoops Union",
            isActive = true,
            poachedPlayers = listOf(rivalStar)
        )

        val (updatedFranchises, updatedCareers) = PlayerCareerEngine.appendSeasonEndLogsAndMilestones(
            seasonYear = 2026,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex Premier League",
            franchises = baseFranchises,
            seasonStats = seasonStats,
            awardsCeremony = ceremony,
            champion = champion,
            rivalLeague = rivalLeague,
            existingCareers = emptyMap()
        )

        val champMvp = updatedFranchises.first().roster.first()
        val mvpLog2026 = champMvp.seasonLogs.find { it.year == 2026 && !it.isRivalLeague }
        assertNotNull("Compact season log must be appended", mvpLog2026)
        assertEquals(champion.teamFullName, mvpLog2026!!.teamName)
        assertEquals("Apex Premier League", mvpLog2026.leagueName)
        assertEquals(18, mvpLog2026.gamesPlayed)
        assertEquals(540, mvpLog2026.stats.points)
        assertTrue(mvpLog2026.awards.contains(AnnualAwardType.LEAGUE_MVP.displayTitle))
        assertTrue(mvpLog2026.awards.contains("League Champion"))

        assertTrue(champMvp.milestones.any { it.type == MilestoneType.MVP && it.year == 2026 })
        assertTrue(champMvp.milestones.any { it.type == MilestoneType.CHAMPIONSHIP && it.year == 2026 })

        val rivalProfile = updatedCareers[rivalStar.id]
        assertNotNull("Rival league player must have career profile", rivalProfile)
        assertTrue(rivalProfile!!.seasonLogs.any { it.year == 2026 && it.isRivalLeague && it.leagueName == "Continental Hoops Union" })
    }

    @Test
    fun threeSeasonWaitingRuleAndCommissionerRivalLeagueRulingControlHofInduction() {
        val borderlineLegend = PlayerCareerProfile(
            playerId = "leg_rival_1",
            playerName = "Julian Crossover",
            position = "PG",
            archetype = "Playmaker",
            draftYear = 2014,
            draftPick = 4,
            age = 37,
            currentOverall = 77,
            peakOverall = 86,
            currentTeamId = "team_ny",
            currentTeamName = "New York Titans",
            isRetired = true,
            retiredYear = 2026,
            seasonLogs = listOf(
                PlayerSeasonLogEntry(
                    year = 2023,
                    teamName = "New York Titans",
                    leagueName = "Apex Premier League",
                    gamesPlayed = 16,
                    stats = PlayerSeasonStatsSnapshot(points = 360, rebounds = 70, assists = 130)
                ),
                PlayerSeasonLogEntry(
                    year = 2024,
                    teamName = "Rebel Select",
                    leagueName = "World Rebel League",
                    gamesPlayed = 18,
                    stats = PlayerSeasonStatsSnapshot(points = 560, rebounds = 95, assists = 170),
                    awards = listOf("MVP"),
                    isRivalLeague = true
                ),
                PlayerSeasonLogEntry(
                    year = 2025,
                    teamName = "Rebel Select",
                    leagueName = "World Rebel League",
                    gamesPlayed = 18,
                    stats = PlayerSeasonStatsSnapshot(points = 580, rebounds = 100, assists = 180),
                    awards = listOf("League Champion"),
                    isRivalLeague = true
                )
            )
        )
        val profiles = mapOf(borderlineLegend.playerId to borderlineLegend)

        // Totals toggle check
        val totalsExcluded = borderlineLegend.careerTotals(countRivalLeagueSeasons = false)
        val totalsIncluded = borderlineLegend.careerTotals(countRivalLeagueSeasons = true)
        assertEquals(360, totalsExcluded.totalPoints)
        assertEquals(1, totalsExcluded.seasonsPlayed)
        assertEquals(1500, totalsIncluded.totalPoints)
        assertEquals(3, totalsIncluded.seasonsPlayed)

        // Wait < 3 seasons (2028 is only 2 seasons after 2026): must NOT induct even if eligible
        val (inductedYear2028, _) = PlayerCareerEngine.evaluateThreeYearHallOfFameInductions(
            profiles = profiles,
            currentYear = 2028,
            countRivalLeagueSeasons = true,
            existingHallOfFame = emptyList(),
            sportType = SportType.BASKETBALL
        )
        assertTrue("Must wait 3 seasons after retirement before induction", inductedYear2028.isEmpty())

        // Year 2029 (3 seasons after 2026) with Rival League EXCLUDED -> fails HoF cutoff
        val (inductedExcluded, _) = PlayerCareerEngine.evaluateThreeYearHallOfFameInductions(
            profiles = profiles,
            currentYear = 2029,
            countRivalLeagueSeasons = false,
            existingHallOfFame = emptyList(),
            sportType = SportType.BASKETBALL
        )
        assertTrue("Excluding rival seasons leaves too few stats/awards for HoF", inductedExcluded.isEmpty())

        // Year 2029 with Rival League INCLUDED -> inducted!
        val (inductedIncluded, updatedProfiles) = PlayerCareerEngine.evaluateThreeYearHallOfFameInductions(
            profiles = profiles,
            currentYear = 2029,
            countRivalLeagueSeasons = true,
            existingHallOfFame = emptyList(),
            sportType = SportType.BASKETBALL
        )
        assertEquals(1, inductedIncluded.size)
        assertEquals("Julian Crossover", inductedIncluded.first().name)
        assertEquals(2029, inductedIncluded.first().inductionYear)
        assertTrue(updatedProfiles[borderlineLegend.playerId]!!.isHallOfFamer)
        assertTrue(updatedProfiles[borderlineLegend.playerId]!!.milestones.any { it.type == MilestoneType.HALL_OF_FAME })
    }

    @Test
    fun clickingPlayerInBoxScoreModalOpensPlayerCareerModal() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val teamA = vm.uiState.value.franchises[0]
        val teamB = vm.uiState.value.franchises[1]
        val star = teamA.roster.first()
        val sampleBox = GameBoxScore(
            matchId = "m_test_box",
            seasonYear = 2026,
            week = 1,
            sportType = SportType.BASKETBALL,
            homeTeamId = teamA.id,
            homeTeamName = teamA.teamFullName,
            awayTeamId = teamB.id,
            awayTeamName = teamB.teamFullName,
            homeScore = 112,
            awayScore = 104,
            attendance = 18900,
            venueLabel = "${teamA.cityName} Arena",
            periods = listOf(PeriodLineScore("Q1", 28, 25)),
            homePlayers = listOf(
                BoxScorePlayerStat(
                    playerId = star.id,
                    playerName = star.name,
                    position = star.position,
                    overallRating = star.overallRating,
                    isStarter = true,
                    usageRatePct = 28.0,
                    minutesOrToi = 36,
                    points = 112,
                    rebounds = 9,
                    assists = 8
                )
            ),
            awayPlayers = emptyList(),
            gameMvpPlayerId = star.id,
            gameMvpPlayerName = star.name,
            gameMvpTeamId = teamA.id,
            gameMvpTeamName = teamA.teamFullName,
            gameMvpStatSummary = "34 PTS • 9 REB • 8 AST"
        )
        val match = GameMatch(
            id = "m_test_box",
            week = 1,
            homeTeamId = teamA.id,
            awayTeamId = teamB.id,
            homeScore = 112,
            awayScore = 104,
            isPlayed = true,
            boxScore = sampleBox
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                val state by vm.uiState.collectAsState()
                BoxScoreModal(
                    match = match,
                    boxScore = sampleBox,
                    onPlayerClick = { id, name -> vm.openPlayerCareerModal(id, name) },
                    onDismiss = {}
                )
                state.selectedPlayerCareerProfile?.let { profile ->
                    PlayerCareerModal(
                        profile = profile,
                        sportType = state.sportType,
                        countRivalLeagueSeasons = state.countRivalLeagueSeasonsInHof,
                        onDismiss = { vm.closePlayerCareerModal() }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("btn_box_player_${star.id}").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertNotNull("selectedPlayerCareerProfile should be set", vm.uiState.value.selectedPlayerCareerProfile)

        composeTestRule.onNodeWithTag("player_career_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("player_career_totals_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("player_career_season_logs_table").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("player_career_milestones_list").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_close_player_career_modal").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithTag("player_career_modal").assertCountEquals(0)
    }

    @Test
    fun clickingPlayerChipInNewsCardOpensPlayerCareerModal() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val star = vm.uiState.value.franchises.first().roster.first()
        vm.addNews("RECORD WATCH: ${star.name} drops 52 points in a thrilling overtime victory!")

        composeTestRule.setContent {
            MyApplicationTheme {
                val state by vm.uiState.collectAsState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    LeagueNewsComponent(uiState = state, viewModel = vm)
                }
                state.selectedPlayerCareerProfile?.let { profile ->
                    PlayerCareerModal(
                        profile = profile,
                        sportType = state.sportType,
                        countRivalLeagueSeasons = state.countRivalLeagueSeasonsInHof,
                        onDismiss = { vm.closePlayerCareerModal() }
                    )
                }
            }
        }

        composeTestRule.onAllNodesWithTag("card_news_item").onFirst().performScrollTo()
        composeTestRule.onNodeWithTag("btn_news_player_${star.id}").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertNotNull("selectedPlayerCareerProfile should be set from news click", vm.uiState.value.selectedPlayerCareerProfile)

        composeTestRule.onNodeWithTag("player_career_modal").assertIsDisplayed()
        composeTestRule.onNode(
            hasText(star.name, substring = true) and hasAnyAncestor(hasTestTag("player_career_modal"))
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag("player_career_totals_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("player_career_season_logs_table").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("player_career_milestones_list").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun recordBookAndHallOfFameScreenSupportsAllTimeLeadersAndRivalLeagueRulingToggle() {
        val vm = LeagueViewModel(context)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        composeTestRule.setContent {
            MyApplicationTheme {
                val state by vm.uiState.collectAsState()
                RecordBookScreen(uiState = state, viewModel = vm)
            }
        }

        composeTestRule.onNodeWithText("Record Book & Hall of Fame").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chip_all_time_leaders").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("All-Time Career Leaders").assertIsDisplayed()

        composeTestRule.onNodeWithTag("tab_rb_hall_of_fame").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_hof_rival_league_ruling").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_hof_count_rival_seasons").performClick()
        composeTestRule.waitForIdle()

        assertTrue("Commissioner ruling switch should toggle countRivalLeagueSeasonsInHof", vm.uiState.value.countRivalLeagueSeasonsInHof)
    }
}
