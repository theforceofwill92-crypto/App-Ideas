package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.model.*
import com.example.ui.components.EndorsementCrisisModal
import com.example.ui.components.RsnCrisisModal
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BranchingStorylineCrisesTest {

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

    private fun sampleSponsorsWithApparel(
        sensitivity: SponsorScandalSensitivity = SponsorScandalSensitivity.HIGH
    ): LeagueSponsorsState {
        val contract = LeagueSponsorContract(
            id = "spon_apparel_test",
            slotType = LeagueSponsorSlotType.APPAREL,
            name = "ApexStride Performance",
            payout = 25L,
            yearsLeft = 3,
            perkType = LeagueSponsorPerkType.MERCH_BOOST,
            scandalSensitivity = sensitivity
        )
        return LeagueSponsorsState(apparel = contract)
    }

    @Test
    fun sneakerRevoltTriggersOnlyWhenApparelOrBeverageActiveAndRespectsPreventFlag() {
        val teams = InitialLeagueData.getInitialFranchises()
        // Only tech/betting active -> must NOT trigger
        val techOnlySponsors = LeagueSponsorsState(
            tech = LeagueSponsorContract(
                id = "spon_tech",
                slotType = LeagueSponsorSlotType.TECH,
                name = "Aether AI Cloud",
                payout = 24L,
                yearsLeft = 2,
                perkType = LeagueSponsorPerkType.INTEGRITY_TECH,
                scandalSensitivity = SponsorScandalSensitivity.MODERATE
            )
        )
        val noTriggerEval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = EndorsementCrisisState(),
            leagueSponsors = techOnlySponsors,
            franchises = teams,
            seasonYear = 2026,
            week = 6,
            regularSeasonWeeks = 16
        )
        assertEquals(0, noTriggerEval.updatedState.stage)
        assertNull(noTriggerEval.updatedState.activeStage)

        // Apparel active -> triggers Stage 1 with top star name
        val apparelSponsors = sampleSponsorsWithApparel()
        val (expectedTopStar, expectedCoStars) = EndorsementCrisisEngine.resolveTopStarAndCoStars(teams)
        val stage1Eval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = EndorsementCrisisState(),
            leagueSponsors = apparelSponsors,
            franchises = teams,
            seasonYear = 2026,
            week = 6,
            regularSeasonWeeks = 16
        )
        assertEquals(1, stage1Eval.updatedState.stage)
        assertEquals(1, stage1Eval.updatedState.activeStage)
        assertEquals(expectedTopStar, stage1Eval.updatedState.starName)
        assertEquals(3, stage1Eval.updatedState.coStarNames.size)
        assertEquals(expectedCoStars, stage1Eval.updatedState.coStarNames)

        // preventFutureClashes = true blocks re-triggering in subsequent seasons
        val preventedEval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = EndorsementCrisisState(preventFutureClashes = true),
            leagueSponsors = apparelSponsors,
            franchises = teams,
            seasonYear = 2027,
            week = 6,
            regularSeasonWeeks = 16
        )
        assertEquals(0, preventedEval.updatedState.stage)
        assertNull(preventedEval.updatedState.activeStage)
    }

    @Test
    fun sneakerRevoltStage1IgnoreTriggersSponsorUltimatumAndStage2InTwoWeeks() {
        val teams = InitialLeagueData.getInitialFranchises()
        val sponsors = sampleSponsorsWithApparel(SponsorScandalSensitivity.LOW)
        val unionBefore = LaborUnionAgreement(unionSatisfaction = 70)
        val sentimentBefore = FanSentimentEngine.createInitialState(SportType.BASKETBALL, "Apex", teams, 2026)

        val stage1Eval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = EndorsementCrisisState(),
            leagueSponsors = sponsors,
            franchises = teams,
            seasonYear = 2026,
            week = 6,
            regularSeasonWeeks = 16
        )
        val ignoreOutcome = EndorsementCrisisEngine.resolveChoice(
            state = stage1Eval.updatedState,
            choice = EndorsementCrisisPath.IGNORE_INCIDENT,
            leagueSponsors = sponsors,
            franchises = teams,
            unionAgreement = unionBefore,
            fanSentimentState = sentimentBefore,
            seasonYear = 2026,
            week = 6,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertTrue(ignoreOutcome.success)
        assertEquals(74, ignoreOutcome.updatedUnion.unionSatisfaction) // +4 Union Happiness
        assertEquals(8, ignoreOutcome.updatedState.stage2DueWeek)
        assertTrue(ignoreOutcome.updatedState.triggerSponsorUltimatumOnStage2)

        // Week 7: too early
        val week7Eval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = ignoreOutcome.updatedState,
            leagueSponsors = ignoreOutcome.updatedSponsorsState,
            franchises = teams,
            seasonYear = 2026,
            week = 7,
            regularSeasonWeeks = 16
        )
        assertEquals(1, week7Eval.updatedState.stage)
        assertNull(week7Eval.triggeredUltimatum)

        // Week 8 (+2 weeks): Stage 2 AND angry Sponsor Ultimatum fire!
        val week8Eval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = week7Eval.updatedState,
            leagueSponsors = week7Eval.updatedSponsorsState,
            franchises = teams,
            seasonYear = 2026,
            week = 8,
            regularSeasonWeeks = 16
        )
        assertEquals(2, week8Eval.updatedState.stage)
        assertEquals(2, week8Eval.updatedState.activeStage)
        assertNotNull("Ignoring Stage 1 must trigger angry Sponsor Ultimatum 2 weeks later", week8Eval.triggeredUltimatum)
        assertNotNull(week8Eval.updatedSponsorsState.activeUltimatum)
    }

    @Test
    fun sneakerRevoltAllStage1Stage2AndStage3BranchesApplyExactEffects() {
        val teams = InitialLeagueData.getInitialFranchises()
        val sponsors = sampleSponsorsWithApparel()
        val union = LaborUnionAgreement(unionSatisfaction = 75)
        val sentiment = FanSentimentEngine.createInitialState(SportType.BASKETBALL, "Apex", teams, 2026)

        // Stage 1: Fine & Warn Star -> -6 Union, -4 Fan Sentiment, keeps sponsor happy
        val s1 = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = EndorsementCrisisState(),
            leagueSponsors = sponsors,
            franchises = teams,
            seasonYear = 2026,
            week = 6,
            regularSeasonWeeks = 16
        ).updatedState
        val fineRes = EndorsementCrisisEngine.resolveChoice(
            state = s1,
            choice = EndorsementCrisisPath.FINE_AND_WARN,
            leagueSponsors = sponsors,
            franchises = teams,
            unionAgreement = union,
            fanSentimentState = sentiment,
            seasonYear = 2026,
            week = 6,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(69, fineRes.updatedUnion.unionSatisfaction)
        assertEquals(teams.first().fanMorale - 4, fineRes.updatedFranchises.first().fanMorale)
        assertFalse(fineRes.updatedState.triggerSponsorUltimatumOnStage2)

        // Trigger Stage 2
        val s2 = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = fineRes.updatedState,
            leagueSponsors = fineRes.updatedSponsorsState,
            franchises = fineRes.updatedFranchises,
            seasonYear = 2026,
            week = 8,
            regularSeasonWeeks = 16
        ).updatedState
        assertEquals(2, s2.activeStage)

        // Stage 2 Option 1: Strict Arena Gear Ban (-12 Union, -8 Fan, $0 lost)
        val gearBanRes = EndorsementCrisisEngine.resolveChoice(
            state = s2,
            choice = EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN,
            leagueSponsors = fineRes.updatedSponsorsState,
            franchises = fineRes.updatedFranchises,
            unionAgreement = fineRes.updatedUnion,
            fanSentimentState = fineRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 8,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(69 - 12, gearBanRes.updatedUnion.unionSatisfaction)
        assertEquals(fineRes.updatedFranchises.first().fanMorale - 8, gearBanRes.updatedFranchises.first().fanMorale)
        assertEquals(0L, gearBanRes.cashDeltaMillions)
        assertTrue(gearBanRes.updatedState.pendingOffseasonStage3)

        // Stage 2 Option 2: Carve-Out Compromise (-$6M, neutral Union/Fans)
        val carveOutRes = EndorsementCrisisEngine.resolveChoice(
            state = s2,
            choice = EndorsementCrisisPath.CARVE_OUT_COMPROMISE,
            leagueSponsors = fineRes.updatedSponsorsState,
            franchises = fineRes.updatedFranchises,
            unionAgreement = fineRes.updatedUnion,
            fanSentimentState = fineRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 8,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(-6L, carveOutRes.cashDeltaMillions)
        assertEquals(fineRes.updatedUnion.unionSatisfaction, carveOutRes.updatedUnion.unionSatisfaction)
        assertEquals(fineRes.updatedFranchises.first().fanMorale, carveOutRes.updatedFranchises.first().fanMorale)

        // Stage 2 Option 3: Void Sponsor Exclusivity (cancels sponsor, -15 Owner, +15 Union)
        val voidRes = EndorsementCrisisEngine.resolveChoice(
            state = s2,
            choice = EndorsementCrisisPath.VOID_SPONSOR_EXCLUSIVITY,
            leagueSponsors = fineRes.updatedSponsorsState,
            franchises = fineRes.updatedFranchises,
            unionAgreement = fineRes.updatedUnion,
            fanSentimentState = fineRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 8,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertNull(voidRes.updatedSponsorsState.apparel)
        assertEquals(-15, voidRes.ownerApprovalDelta)
        assertEquals(fineRes.updatedUnion.unionSatisfaction + 15, voidRes.updatedUnion.unionSatisfaction)

        // Offseason Stage 3 Entry
        val s3 = EndorsementCrisisEngine.evaluateOffseasonEntry(gearBanRes.updatedState)
        assertEquals(3, s3.stage)
        assertEquals(3, s3.activeStage)

        // Stage 3 Option 1: Superstar Royalty Pool (-$10M, +15% merch, prevents future clashes)
        val royaltyRes = EndorsementCrisisEngine.resolveChoice(
            state = s3,
            choice = EndorsementCrisisPath.SUPERSTAR_ROYALTY_POOL,
            leagueSponsors = gearBanRes.updatedSponsorsState,
            franchises = gearBanRes.updatedFranchises,
            unionAgreement = gearBanRes.updatedUnion,
            fanSentimentState = gearBanRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 20,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(-10L, royaltyRes.cashDeltaMillions)
        assertEquals(15, royaltyRes.updatedState.merchRevenueBoostPct)
        assertTrue(royaltyRes.updatedState.preventFutureClashes)

        val broadcast = InitialLeagueData.getInitialBroadcastDeals()[0]
        val baseMerch = teams.first().calculateFinancialStatement(broadcast, teams.size, merchBoostPct = 0).merchandiseRevenueMillions
        val boostedMerch = teams.first().calculateFinancialStatement(broadcast, teams.size, merchBoostPct = 15).merchandiseRevenueMillions
        assertTrue("Superstar Royalty Pool +15% merch must increase merch revenue ($boostedMerch > $baseMerch)", boostedMerch > baseMerch)

        // Stage 3 Option 2: Strict Corporate Bylaws (+20% sponsor bids, -5 permanent Union Happiness)
        val bylawsRes = EndorsementCrisisEngine.resolveChoice(
            state = s3,
            choice = EndorsementCrisisPath.STRICT_CORPORATE_BYLAWS,
            leagueSponsors = gearBanRes.updatedSponsorsState,
            franchises = gearBanRes.updatedFranchises,
            unionAgreement = gearBanRes.updatedUnion,
            fanSentimentState = gearBanRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 20,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(20, bylawsRes.updatedState.futureSponsorBidsBoostPct)
        assertEquals(5, bylawsRes.updatedState.permanentUnionHappinessPenalty)
        assertEquals(gearBanRes.updatedUnion.unionSatisfaction - 5, bylawsRes.updatedUnion.unionSatisfaction)

        val baseBids = LeagueSponsorsEngine.generateOffersForSlot(
            slotType = LeagueSponsorSlotType.BEVERAGE,
            seasonYear = 2027,
            bidBoostPct = 0,
            random = kotlin.random.Random(42)
        )
        val boostedBids = LeagueSponsorsEngine.generateOffersForSlot(
            slotType = LeagueSponsorSlotType.BEVERAGE,
            seasonYear = 2027,
            bidBoostPct = 20,
            random = kotlin.random.Random(42)
        )
        assertTrue("Bylaws +20% boost should raise total bid payouts", boostedBids.sumOf { it.payout } > baseBids.sumOf { it.payout })
    }

    @Test
    fun rsnCollapseSelectsFiveSmallMarketTeamsAndAppliesAllThreeActs() {
        val baseTeams = InitialLeagueData.getInitialFranchises()
        val extraTeams = InitialLeagueData.getDefaultCities().filter { !it.hasFranchise }.take(4).mapIndexed { idx, city ->
            baseTeams[idx % baseTeams.size].copy(
                id = "exp_team_$idx",
                cityId = city.id,
                cityName = city.name,
                nickname = "Club$idx",
                fanBaseMillions = city.populationMillions * 0.5
            )
        }
        val allTeams = baseTeams + extraTeams
        val cities = InitialLeagueData.getDefaultCities()
        val union = LaborUnionAgreement(unionSatisfaction = 75, salaryCapMillions = 140L)
        val sentiment = FanSentimentEngine.createInitialState(SportType.BASKETBALL, "Apex", allTeams, 2026)

        // Stage 1 triggers mid-season with 5 small-market teams
        val (s1State, headline1) = RsnCrisisEngine.evaluateRegularSeasonWeek(
            state = RsnCrisisState(),
            franchises = allTeams,
            cities = cities,
            seasonYear = 2026,
            week = 7,
            regularSeasonWeeks = 16
        )
        assertNotNull(headline1)
        assertEquals(1, s1State.stage)
        assertEquals(1, s1State.activeStage)
        assertEquals(5, s1State.affectedTeams.size)
        assertTrue(s1State.bigMarketTeams.isNotEmpty())

        // Stage 1: Refuse Aid drops small market owner approval
        val refuseRes = RsnCrisisEngine.resolveChoice(
            state = s1State,
            choice = RsnCrisisPath.REFUSE_AID,
            franchises = allTeams,
            unionAgreement = union,
            fanSentimentState = sentiment,
            seasonYear = 2026,
            week = 7,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        val smallId = s1State.affectedTeams.first()
        val smallBefore = allTeams.first { it.id == smallId }.ownership.ownerApproval
        assertTrue(refuseRes.updatedFranchises.first { it.id == smallId }.ownership.ownerApproval < smallBefore)

        // Stage 1: Bridge Loan (-$15M cash, +Small Market Owner Approval)
        val bridgeRes = RsnCrisisEngine.resolveChoice(
            state = s1State,
            choice = RsnCrisisPath.BRIDGE_LOAN,
            franchises = allTeams,
            unionAgreement = union,
            fanSentimentState = sentiment,
            seasonYear = 2026,
            week = 7,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(-15L, bridgeRes.cashDeltaMillions)
        assertTrue(bridgeRes.updatedFranchises.first { it.id == smallId }.ownership.ownerApproval > smallBefore)
        assertEquals(9, bridgeRes.updatedState.stage2DueWeek)

        // 2 weeks later -> Stage 2 ('RSN Chapter 11 Bankruptcy')
        val (s2State, headline2) = RsnCrisisEngine.evaluateRegularSeasonWeek(
            state = bridgeRes.updatedState,
            franchises = bridgeRes.updatedFranchises,
            cities = cities,
            seasonYear = 2026,
            week = 9,
            regularSeasonWeeks = 16
        )
        assertNotNull(headline2)
        assertEquals(2, s2State.stage)
        assertEquals(2, s2State.activeStage)

        // Stage 2 Option 1: Free League App (+12 Fan Sentiment, -$20M revenue)
        val freeAppRes = RsnCrisisEngine.resolveChoice(
            state = s2State,
            choice = RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP,
            franchises = bridgeRes.updatedFranchises,
            unionAgreement = union,
            fanSentimentState = bridgeRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 9,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(-20L, freeAppRes.cashDeltaMillions)
        assertEquals(-20L, freeAppRes.updatedState.annualRevenueAdjustmentMillions)
        assertEquals(bridgeRes.updatedFranchises.first().fanMorale + 12, freeAppRes.updatedFranchises.first().fanMorale)

        // Stage 2 Option 2: Tech Streamer (-8 Fan Sentiment, +$15M recovered)
        val streamerRes = RsnCrisisEngine.resolveChoice(
            state = s2State,
            choice = RsnCrisisPath.SELL_TO_TECH_STREAMER,
            franchises = bridgeRes.updatedFranchises,
            unionAgreement = union,
            fanSentimentState = bridgeRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 9,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(15L, streamerRes.cashDeltaMillions)
        assertEquals(bridgeRes.updatedFranchises.first().fanMorale - 8, streamerRes.updatedFranchises.first().fanMorale)

        // Stage 2 Option 3: Free Local Antenna TV (+6 Fan Sentiment, -$10M revenue)
        val antennaRes = RsnCrisisEngine.resolveChoice(
            state = s2State,
            choice = RsnCrisisPath.MOVE_TO_FREE_ANTENNA_TV,
            franchises = bridgeRes.updatedFranchises,
            unionAgreement = union,
            fanSentimentState = bridgeRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 9,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(-10L, antennaRes.cashDeltaMillions)
        assertEquals(bridgeRes.updatedFranchises.first().fanMorale + 6, antennaRes.updatedFranchises.first().fanMorale)

        // Stage 3 Offseason ('The Revenue Hole')
        val s3State = RsnCrisisEngine.evaluateOffseasonEntry(freeAppRes.updatedState)
        assertEquals(3, s3State.stage)
        assertEquals(3, s3State.activeStage)

        // Stage 3 Option 1: Force Big-Market Revenue Sharing (-15 Big Market Owner Approval, stabilizes Cap)
        val bigId = s3State.bigMarketTeams.first()
        val bigBefore = freeAppRes.updatedFranchises.first { it.id == bigId }.ownership.ownerApproval
        val shareRes = RsnCrisisEngine.resolveChoice(
            state = s3State,
            choice = RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING,
            franchises = freeAppRes.updatedFranchises,
            unionAgreement = union,
            fanSentimentState = freeAppRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 20,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(bigBefore - 15, shareRes.updatedFranchises.first { it.id == bigId }.ownership.ownerApproval)
        assertTrue(shareRes.updatedState.salaryCapStabilized)
        assertEquals(union.salaryCapMillions, shareRes.updatedUnion.salaryCapMillions)

        // Stage 3 Option 2: Let Salary Cap Drop (-12 Players Union Happiness, lowers Cap)
        val dropRes = RsnCrisisEngine.resolveChoice(
            state = s3State,
            choice = RsnCrisisPath.LET_SALARY_CAP_DROP,
            franchises = freeAppRes.updatedFranchises,
            unionAgreement = union,
            fanSentimentState = freeAppRes.updatedFanSentiment,
            seasonYear = 2026,
            week = 20,
            regularSeasonWeeks = 16,
            sportType = SportType.BASKETBALL,
            leagueName = "Apex"
        )
        assertEquals(union.unionSatisfaction - 12, dropRes.updatedUnion.unionSatisfaction)
        assertTrue(dropRes.updatedUnion.salaryCapMillions < union.salaryCapMillions)
        assertFalse(dropRes.updatedState.salaryCapStabilized)
    }

    @Test
    fun repositoryPersistsAndLoadsBothStorylineStates() {
        val endorsement = EndorsementCrisisState(
            stage = 2,
            starName = "Marcus Vance",
            path = EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN,
            activeStage = 2,
            affectedSlot = LeagueSponsorSlotType.BEVERAGE,
            affectedSponsorName = "VoltRush Energy",
            coStarNames = listOf("Star A", "Star B", "Star C"),
            triggerSeasonYear = 2026,
            stage2DueWeek = 8,
            merchRevenueBoostPct = 15,
            futureSponsorBidsBoostPct = 20,
            preventFutureClashes = true,
            permanentUnionHappinessPenalty = 5
        )
        val rsn = RsnCrisisState(
            stage = 2,
            affectedTeams = listOf("t1", "t2", "t3", "t4", "t5"),
            pathChosen = RsnCrisisPath.SEIZE_FOR_FREE_LEAGUE_APP,
            affectedTeamNames = listOf("Team 1", "Team 2", "Team 3", "Team 4", "Team 5"),
            bigMarketTeams = listOf("t6", "t7"),
            activeStage = 2,
            triggerSeasonYear = 2026,
            stage2DueWeek = 9,
            annualRevenueAdjustmentMillions = -20L,
            salaryCapStabilized = true
        )

        repository.saveEndorsementCrisisState(endorsement)
        repository.saveRsnCrisisState(rsn)

        val loadedEndorsement = repository.loadEndorsementCrisisState()
        val loadedRsn = repository.loadRsnCrisisState()

        assertNotNull(loadedEndorsement)
        assertEquals(endorsement, loadedEndorsement)
        assertNotNull(loadedRsn)
        assertEquals(rsn, loadedRsn)
    }

    @Test
    fun endorsementCrisisModalRendersChoicesAndDispatchesSelection() {
        var pickedEndorsement: EndorsementCrisisPath? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                EndorsementCrisisModal(
                    state = EndorsementCrisisState(
                        stage = 1,
                        activeStage = 1,
                        starName = "Darius Sterling",
                        affectedSponsorName = "ApexStride Performance"
                    ),
                    cashReservesMillions = 95L,
                    onSelectChoice = { pickedEndorsement = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("endorsement_crisis_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_endorse_fine_and_warn").performClick()
        assertEquals(EndorsementCrisisPath.FINE_AND_WARN, pickedEndorsement)
    }

    @Test
    fun rsnCrisisModalRendersChoicesAndDispatchesSelection() {
        var pickedRsn: RsnCrisisPath? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                RsnCrisisModal(
                    state = RsnCrisisState(
                        stage = 3,
                        activeStage = 3,
                        affectedTeams = listOf("t1", "t2", "t3", "t4", "t5"),
                        affectedTeamNames = listOf("Austin", "Memphis", "Boise", "Tulsa", "Omaha")
                    ),
                    cashReservesMillions = 80L,
                    currentSalaryCapMillions = 140L,
                    onSelectChoice = { pickedRsn = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rsn_crisis_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_rsn_revenue_sharing").performClick()
        assertEquals(RsnCrisisPath.FORCE_BIG_MARKET_REVENUE_SHARING, pickedRsn)
    }
}
