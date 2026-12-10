package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.AnnualAwardType
import com.example.model.CommissionerArchetype
import com.example.model.CommissionerBackground
import com.example.model.FinancialSnapshot
import com.example.model.LaborUnionAgreement
import com.example.model.LeagueRuleBook
import com.example.model.NewGameSetupConfig
import com.example.model.PlayerMakeup
import com.example.model.PlayerSeasonStats
import com.example.model.RecordBookEngine
import com.example.model.SeasonPhase
import com.example.model.SportType
import com.example.model.StartingEra
import com.example.model.TradeBlockListing
import com.example.model.TradeEngine
import com.example.model.TradeRules
import com.example.model.WeeklyPlayerAward
import com.example.viewmodel.LeagueViewModel
import com.example.viewmodel.StandingsSortMode
import com.example.viewmodel.StandingsViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PerformanceOptimizationTest {

    @Test
    fun batchedRepositorySaveAndReloadPreservesAllEntitiesAcrossTransactions() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LeagueRepository(context)
        repo.resetLeague()

        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).mapIndexed { idx, f ->
            f.copy(
                wins = 20 - (idx % 8),
                losses = 4 + (idx % 8),
                pointsFor = 2400 + idx * 15,
                pointsAgainst = 2280 + idx * 10
            )
        }
        val broadcast = InitialLeagueData.getInitialBroadcastDeals().first()
        val union = LaborUnionAgreement(salaryCapMillions = 132L)
        val ruleBook = LeagueRuleBook(
            rules = InitialLeagueData.getDefaultLeagueRules(),
            regularSeasonWeeks = 16
        )
        val snapshots = listOf(
            FinancialSnapshot(
                periodLabel = "W1",
                weekNumber = 1,
                broadcastRevenue = 12f,
                sponsorshipRevenue = 6f,
                expansionFeeRevenue = 0f,
                luxuryTaxRevenue = 2f,
                totalRevenue = 20f,
                operationsExpense = 6f,
                marketingExpense = 1.5f,
                welfareAndGrantsExpense = 1.5f,
                totalExpenses = 9f,
                netCashFlow = 11f,
                cashReserves = 85f,
                valuation = 650f
            ),
            FinancialSnapshot(
                periodLabel = "W2",
                weekNumber = 2,
                broadcastRevenue = 13f,
                sponsorshipRevenue = 6.5f,
                expansionFeeRevenue = 0f,
                luxuryTaxRevenue = 2.5f,
                totalRevenue = 22f,
                operationsExpense = 6f,
                marketingExpense = 1.5f,
                welfareAndGrantsExpense = 1.5f,
                totalExpenses = 9f,
                netCashFlow = 13f,
                cashReserves = 98f,
                valuation = 675f
            )
        )

        repo.saveLeague(
            leagueName = "Apex Batched Perf League",
            sportType = SportType.BASKETBALL,
            commissionerBackground = CommissionerBackground.MARKETING_MAVEN,
            currentYear = 2028,
            currentWeek = 2,
            seasonPhase = SeasonPhase.REGULAR_SEASON,
            cashReservesMillions = 98L,
            leagueValuationMillions = 675L,
            leagueIntegrityScore = 89,
            competitiveParityScore = 82,
            unionAgreement = union,
            activeBroadcast = broadcast,
            franchises = franchises,
            cities = InitialLeagueData.getDefaultCities(),
            campaigns = InitialLeagueData.getMarketingCampaignCatalog(),
            history = emptyList(),
            newsFeed = listOf("Batched transaction complete"),
            ruleBook = ruleBook,
            financialSnapshots = snapshots
        )

        val loadedSave = repo.loadLeague()
        val loadedState = repo.loadLeagueState()
        val loadedStandings = repo.loadLiveStandings()
        val loadedFranchises = repo.loadFranchiseEntities()
        val loadedFinancials = repo.loadAllFinancialRecords()
        val loadedSettings = repo.loadLeagueSettingsFromRoom()

        assertNotNull(loadedSave)
        assertEquals("Apex Batched Perf League", loadedSave!!.leagueName)
        assertNotNull(loadedState)
        assertEquals(98L, loadedState!!.cashReservesMillions)
        assertEquals(franchises.size, loadedStandings.size)
        assertEquals(franchises.size, loadedFranchises.size)
        assertEquals(2, loadedFinancials.size)
        assertNotNull(loadedSettings)
        assertEquals(132L, loadedSettings!!.salaryCapMillions)
    }

    private fun pumpMainLooperUntil(timeoutMs: Long = 5000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20L)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    @Test
    fun standingsViewModelDeduplicatesIdenticalSyncAndAppliesSortAndFilter() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val repo = LeagueRepository(context)
        runBlocking { repo.resetLeague() }
        val standingsVm = StandingsViewModel(context, repo)

        val baseFranchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL)
        val updatedFranchises = baseFranchises.mapIndexed { idx, f ->
            when (idx) {
                0 -> f.copy(wins = 14, losses = 2, pointsFor = 1800, pointsAgainst = 1600)
                1 -> f.copy(wins = 12, losses = 4, pointsFor = 1950, pointsAgainst = 1550) // higher point diff (+400 vs +200)
                else -> f.copy(wins = 6, losses = 10, pointsFor = 1500, pointsAgainst = 1620)
            }
        }

        val collectorJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate).launch {
            standingsVm.liveStandings.collect {}
        }
        try {
            // Duplicate identical sync calls should be safely deduplicated without breaking live standings
            standingsVm.syncStandingsFromFranchises(updatedFranchises, seasonYear = 2027, currentWeek = 16)
            standingsVm.syncStandingsFromFranchises(updatedFranchises, seasonYear = 2027, currentWeek = 16)

            pumpMainLooperUntil { standingsVm.liveStandings.value.isNotEmpty() }
            val byWinPct = standingsVm.liveStandings.value
            assertTrue(byWinPct.isNotEmpty())
            assertEquals(updatedFranchises[0].id, byWinPct.first().franchiseId)

            standingsVm.setSortMode(StandingsSortMode.POINT_DIFF)
            pumpMainLooperUntil {
                standingsVm.liveStandings.value.firstOrNull()?.franchiseId == updatedFranchises[1].id
            }
            val byPointDiff = standingsVm.liveStandings.value
            assertEquals(updatedFranchises[1].id, byPointDiff.first().franchiseId)
            assertEquals(400, byPointDiff.first().pointDifferential)

            val targetConf = updatedFranchises.first().conference.displayName
            standingsVm.setConferenceFilter(targetConf)
            pumpMainLooperUntil {
                val list = standingsVm.liveStandings.value
                list.isNotEmpty() && list.all { s -> s.conferenceName == targetConf }
            }
            val filtered = standingsVm.liveStandings.value
            assertTrue(filtered.isNotEmpty())
            assertTrue(filtered.all { it.conferenceName == targetConf })
        } finally {
            collectorJob.cancel()
        }
    }

    @Test
    fun recordBookEngineIndexedPotwLookupMatchesYearlyAwardsScoring() {
        val franchises = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).take(4).mapIndexed { idx, f ->
            f.copy(wins = 15 - idx, losses = 3 + idx)
        }
        val team0 = franchises[0]
        val team1 = franchises[1]
        val p0 = team0.roster.first()
        val p1 = team1.roster.first()

        // Make p1 have slightly higher raw PPG, but give p0 multiple Player of the Week honors
        val seasonStats = mapOf(
            p0.id to PlayerSeasonStats(
                playerId = p0.id,
                playerName = p0.name,
                franchiseId = team0.id,
                franchiseName = team0.teamFullName,
                position = p0.position,
                seasonYear = 2027,
                gamesPlayed = 18,
                totalPoints = 486, // 27.0 ppg
                totalRebounds = 144, // 8.0 rpg
                totalAssists = 126, // 7.0 apg
                totalStealsBlocks = 36,
                overallRating = 93
            ),
            p1.id to PlayerSeasonStats(
                playerId = p1.id,
                playerName = p1.name,
                franchiseId = team1.id,
                franchiseName = team1.teamFullName,
                position = p1.position,
                seasonYear = 2027,
                gamesPlayed = 18,
                totalPoints = 504, // 28.0 ppg
                totalRebounds = 108, // 6.0 rpg
                totalAssists = 90, // 5.0 apg
                totalStealsBlocks = 24,
                overallRating = 91
            )
        )
        val weeklyAwards = (1..5).map { wk ->
            WeeklyPlayerAward(
                week = wk,
                seasonYear = 2027,
                playerId = p0.id,
                playerName = p0.name,
                franchiseId = team0.id,
                franchiseName = team0.teamFullName,
                position = p0.position,
                statLineSummary = "34 PTS • 9 REB • 8 AST",
                points = 34,
                rebounds = 9,
                assists = 8,
                impactScore = 52,
                opponentName = team1.teamFullName
            )
        }

        val ceremony = RecordBookEngine.computeYearlyAwards(
            year = 2027,
            sportType = SportType.BASKETBALL,
            franchises = franchises,
            seasonStats = seasonStats,
            weeklyAwards = weeklyAwards,
            champion = team0
        )

        val mvpWinner = ceremony.awards.firstOrNull { it.awardType == AnnualAwardType.LEAGUE_MVP }
        assertNotNull(mvpWinner)
        assertEquals(p0.name, mvpWinner!!.winnerName)
        assertTrue(ceremony.mvpFinalists.size >= 2)
        assertTrue(ceremony.mvpFinalists.first().mvpScore > ceremony.mvpFinalists[1].mvpScore)
    }

    @Test
    fun tradeEngineIndexedMatchmakingAndSyncPreserveLegalityAndBlockOwnership() {
        val base = InitialLeagueData.getInitialFranchises(SportType.BASKETBALL).take(4)
        val t0 = base[0]
        val t1 = base[1]
        val p0 = t0.roster.first()
        val p1 = t1.roster.first()

        val configured = base.mapIndexed { idx, f ->
            when (idx) {
                0 -> f.copy(
                    tradeBlockListings = listOf(TradeBlockListing(playerId = p0.id, askingNote = "First + Starter")),
                    seekingPlayerIds = listOf(p1.id),
                    seekingPositions = listOf(p1.position)
                )
                1 -> f.copy(
                    tradeBlockListings = listOf(TradeBlockListing(playerId = p1.id, askingNote = "Young Wing")),
                    seekingPlayerIds = listOf(p0.id),
                    seekingPositions = listOf(p0.position)
                )
                else -> f
            }
        }

        val matches = TradeEngine.buildMatchmakingRecommendations(
            franchises = configured,
            seasonStats = emptyMap(),
            tradeRules = TradeRules()
        )
        assertTrue(matches.isNotEmpty())
        assertTrue(matches.any { it.isMutualInterest })

        // Simulate p0 moving off t0's roster and verify syncTradeBlocksAfterTrade removes stale block listing & self-seeking
        val postTrade = configured.mapIndexed { idx, f ->
            when (idx) {
                0 -> f.copy(roster = f.roster.filterNot { it.id == p0.id } + p1.copy(franchiseId = f.id))
                1 -> f.copy(roster = f.roster.filterNot { it.id == p1.id } + p0.copy(franchiseId = f.id))
                else -> f
            }
        }
        val synced = TradeEngine.syncTradeBlocksAfterTrade(postTrade)
        assertFalse(synced[0].tradeBlockListings.any { it.playerId == p0.id })
        assertFalse(synced[0].seekingPlayerIds.contains(p1.id))
    }

    @Test
    fun leagueViewModelDirtyCheckPersistenceSurvivesFullReload() {
        val context = ApplicationProvider.getApplicationContext<Context>() as Application
        val vm = LeagueViewModel(context)
        vm.startNewLeagueGame(
            NewGameSetupConfig(
                commissionerName = "Perf Tester",
                leagueName = "Dirty Check Dynasty",
                sportType = SportType.BASKETBALL,
                playerMakeup = PlayerMakeup.MIXED_COED,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = CommissionerArchetype.MEDIA_MOGUL
            )
        )

        // Rapid UI tab transitions (no persisted model mutations) should remain smooth and accurate
        vm.selectTab(1)
        vm.selectTab(2)
        vm.selectTab(3)
        vm.selectTab(0)

        // Trigger a real league mutation and verify Room/Prefs reload matches identically
        val initialCash = vm.uiState.value.cashReservesMillions
        vm.advanceWeek()
        val weekAfter = vm.uiState.value.currentWeek
        val cashAfter = vm.uiState.value.cashReservesMillions
        val countAfter = vm.uiState.value.franchises.size

        pumpMainLooperUntil { vm.isRoomPersistCompletedForTest() }

        val reloadedVm = LeagueViewModel(context)
        pumpMainLooperUntil {
            reloadedVm.isInitialLoadCompletedForTest() &&
                reloadedVm.uiState.value.leagueName == "Dirty Check Dynasty"
        }

        assertEquals("Dirty Check Dynasty", reloadedVm.uiState.value.leagueName)
        assertEquals(weekAfter, reloadedVm.uiState.value.currentWeek)
        assertEquals(cashAfter, reloadedVm.uiState.value.cashReservesMillions)
        assertEquals(countAfter, reloadedVm.uiState.value.franchises.size)
        assertTrue(cashAfter >= initialCash || weekAfter > 1)
    }
}
