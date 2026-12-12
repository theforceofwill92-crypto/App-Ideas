package com.example.data

import android.content.Context
import androidx.core.content.edit
import androidx.room.Room
import androidx.room.withTransaction
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class LeagueRepository(
    context: Context,
    private val db: AppDatabase
) {

    constructor(context: Context) : this(
        context = context,
        db = DatabaseModule.provideDatabase(context)
    )

    private val appContext = context.applicationContext ?: context

    private val dao = DatabaseModule.provideLeagueDao(db)
    private val leagueStateDao = DatabaseModule.provideLeagueStateDao(db)
    private val revenueHistoryDao = DatabaseModule.provideLeagueRevenueHistoryDao(db)
    private val leagueStandingDao = DatabaseModule.provideLeagueStandingDao(db)
    private val franchiseDao = DatabaseModule.provideFranchiseDao(db)
    private val financialRecordDao = DatabaseModule.provideFinancialRecordDao(db)
    private val leagueSettingsDao = DatabaseModule.provideLeagueSettingsDao(db)
    private val faPrefs by lazy {
        appContext.getSharedPreferences("apex_free_agency_prefs", Context.MODE_PRIVATE)
    }
    private val settingsPrefs by lazy {
        appContext.getSharedPreferences("apex_league_settings_prefs", Context.MODE_PRIVATE)
    }
    private val minorPrefs by lazy {
        appContext.getSharedPreferences("apex_minor_league_prefs", Context.MODE_PRIVATE)
    }

    val leagueSaveFlow: Flow<LeagueSaveEntity?> = dao.getLeagueSaveFlow()
    val leagueStateFlow: Flow<LeagueState?> = leagueStateDao.getLeagueStateFlow()
    val fiveYearRevenueHistoryFlow: Flow<List<LeagueRevenueHistoryEntity>> =
        revenueHistoryDao.getLastFiveYearsRevenueFlow().map { list ->
            list.sortedBy { it.seasonYear }
        }
    val liveStandingsFlow: Flow<List<LeagueStandingEntity>> = leagueStandingDao.getLiveStandingsFlow()
    val franchisesFlow: Flow<List<FranchiseEntity>> = franchiseDao.getAllFranchisesFlow()
    val financialRecordsFlow: Flow<List<FinancialRecordEntity>> = financialRecordDao.getAllFinancialRecordsFlow()
    val leagueSettingsEntityFlow: Flow<LeagueSettingsEntity?> = leagueSettingsDao.getLeagueSettingsFlow()

    suspend fun loadLeague(): LeagueSaveEntity? = withContext(Dispatchers.IO) {
        dao.getLeagueSave()
    }

    suspend fun loadLeagueState(): LeagueState? = withContext(Dispatchers.IO) {
        leagueStateDao.getLeagueState()
    }

    suspend fun saveLeagueState(state: LeagueState) = withContext(Dispatchers.IO) {
        leagueStateDao.upsertLeagueState(state)
    }

    suspend fun loadFiveYearRevenueHistory(): List<LeagueRevenueHistoryEntity> = withContext(Dispatchers.IO) {
        revenueHistoryDao.getLastFiveYearsRevenue().sortedBy { it.seasonYear }
    }

    suspend fun upsertAnnualRevenueRecord(record: LeagueRevenueHistoryEntity) = withContext(Dispatchers.IO) {
        revenueHistoryDao.upsertAnnualRevenue(record)
    }

    suspend fun upsertAnnualRevenueRecords(records: List<LeagueRevenueHistoryEntity>) = withContext(Dispatchers.IO) {
        revenueHistoryDao.upsertAllAnnualRevenues(records)
    }

    fun computeBroadcastTvStreamingSplit(
        platform: BroadcastPlatform,
        broadcastTotalMillions: Long,
        yearsBackFromCurrent: Int = 0
    ): Pair<Long, Long> {
        val safeTotal = broadcastTotalMillions.coerceAtLeast(0L)
        val baseStreamingShare = when (platform) {
            BroadcastPlatform.GLOBAL_STREAMER -> 0.72
            BroadcastPlatform.HYBRID_SYNDICATE -> 0.48
            BroadcastPlatform.LINEAR_CABLE -> 0.30
            BroadcastPlatform.FREE_TO_AIR -> 0.18
        }
        val historicalAdj = (yearsBackFromCurrent * 0.035).coerceIn(0.0, 0.16)
        val streamingShare = (baseStreamingShare - historicalAdj).coerceIn(0.12, 0.78)
        val streamingRev = kotlin.math.round(safeTotal * streamingShare).toLong().coerceIn(0L, safeTotal)
        val tvRev = (safeTotal - streamingRev).coerceAtLeast(0L)
        return tvRev to streamingRev
    }

    fun buildCurrentYearRevenueRecord(
        currentYear: Int,
        leagueValuationMillions: Long,
        unionAgreement: LaborUnionAgreement,
        activeBroadcast: BroadcastContract,
        franchises: List<Franchise>,
        championName: String = "In Progress",
        leagueSponsors: LeagueSponsorsState = LeagueSponsorsState(),
        ticketConcessionCapActive: Boolean = false,
        broadcastDeals: BroadcastDealsState = BroadcastDealsState(),
        precomputedProjection: LeagueSimulationEngine.AnnualRevenueAndCapProjection? = null
    ): LeagueRevenueHistoryEntity {
        val proj = precomputedProjection ?: LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = franchises,
            activeBroadcast = activeBroadcast,
            unionAgreement = unionAgreement,
            leagueSponsors = leagueSponsors,
            ticketConcessionCapActive = ticketConcessionCapActive,
            broadcastDeals = broadcastDeals
        )
        val sponsorAnnual = franchises.sumOf { it.localSponsorRevenueMillions.coerceAtLeast(0L) } +
            leagueSponsors.totalAnnualPayoutMillions
        val (baseTvRev, baseStreamRev) = computeBroadcastTvStreamingSplit(
            platform = activeBroadcast.platform,
            broadcastTotalMillions = activeBroadcast.annualPayoutMillions,
            yearsBackFromCurrent = 0
        )
        val slotTvRev = (broadcastDeals.flagshipNetwork?.annualPayoutMillions ?: 0L) +
            (broadcastDeals.cablePackage?.annualPayoutMillions ?: 0L)
        val slotStreamRev = broadcastDeals.streamingExclusive?.annualPayoutMillions ?: 0L
        val tvRev = baseTvRev + slotTvRev
        val streamRev = baseStreamRev + slotStreamRev
        val totalBroadcastRev = activeBroadcast.annualPayoutMillions + broadcastDeals.totalAnnualPayoutMillions
        return LeagueRevenueHistoryEntity(
            seasonYear = currentYear,
            totalRevenueMillions = proj.annualLeagueRevenueMillions,
            broadcastRevenueMillions = totalBroadcastRev,
            sponsorRevenueMillions = sponsorAnnual,
            namingRightsRevenueMillions = proj.totalNamingRightsRevenueMillions,
            valuationMillions = leagueValuationMillions,
            franchiseCount = franchises.size,
            championName = championName,
            tvBroadcastRevenueMillions = tvRev,
            streamingBroadcastRevenueMillions = streamRev
        )
    }

    fun buildFiveYearRevenueRecords(
        currentYear: Int,
        leagueValuationMillions: Long,
        unionAgreement: LaborUnionAgreement,
        activeBroadcast: BroadcastContract,
        franchises: List<Franchise>,
        history: List<LeagueValuationHistory>,
        existingByYear: Map<Int, LeagueRevenueHistoryEntity> = emptyMap(),
        leagueSponsors: LeagueSponsorsState = LeagueSponsorsState(),
        ticketConcessionCapActive: Boolean = false,
        broadcastDeals: BroadcastDealsState = BroadcastDealsState(),
        precomputedProjection: LeagueSimulationEngine.AnnualRevenueAndCapProjection? = null
    ): List<LeagueRevenueHistoryEntity> {
        val currentYearRecord = buildCurrentYearRevenueRecord(
            currentYear = currentYear,
            leagueValuationMillions = leagueValuationMillions,
            unionAgreement = unionAgreement,
            activeBroadcast = activeBroadcast,
            franchises = franchises,
            championName = history.firstOrNull { it.year == currentYear }?.championName ?: "In Progress",
            leagueSponsors = leagueSponsors,
            ticketConcessionCapActive = ticketConcessionCapActive,
            broadcastDeals = broadcastDeals,
            precomputedProjection = precomputedProjection
        )
        val historicalRecords = history.distinctBy { it.year }.mapNotNull { h ->
            if (h.year == currentYear) {
                currentYearRecord.copy(
                    championName = h.championName,
                    valuationMillions = h.valuationMillions,
                    totalRevenueMillions = maxOf(h.totalRevenueMillions, currentYearRecord.totalRevenueMillions)
                )
            } else {
                val existing = existingByYear[h.year]
                val bRev = existing?.broadcastRevenueMillions ?: (h.totalRevenueMillions * 0.42).toLong()
                val yearsBack = (currentYear - h.year).coerceAtLeast(0)
                val (defaultTv, defaultStream) = computeBroadcastTvStreamingSplit(
                    platform = activeBroadcast.platform,
                    broadcastTotalMillions = bRev,
                    yearsBackFromCurrent = yearsBack
                )
                LeagueRevenueHistoryEntity(
                    seasonYear = h.year,
                    totalRevenueMillions = h.totalRevenueMillions,
                    broadcastRevenueMillions = bRev,
                    sponsorRevenueMillions = existing?.sponsorRevenueMillions ?: (h.totalRevenueMillions * 0.48).toLong(),
                    namingRightsRevenueMillions = existing?.namingRightsRevenueMillions ?: (h.totalRevenueMillions * 0.10).toLong(),
                    valuationMillions = h.valuationMillions,
                    franchiseCount = existing?.franchiseCount ?: franchises.size,
                    championName = h.championName,
                    tvBroadcastRevenueMillions = existing?.tvBroadcastRevenueMillions?.takeIf { it > 0L } ?: defaultTv,
                    streamingBroadcastRevenueMillions = existing?.streamingBroadcastRevenueMillions?.takeIf { it > 0L } ?: defaultStream
                )
            }
        }
        return (historicalRecords + currentYearRecord)
            .associateBy { it.seasonYear }
            .values
            .sortedBy { it.seasonYear }
            .takeLast(5)
    }

    fun buildStandingEntities(
        franchises: List<Franchise>,
        seasonYear: Int,
        currentWeek: Int
    ): List<LeagueStandingEntity> = franchises.map { f ->
        LeagueStandingEntity(
            franchiseId = f.id,
            cityName = f.cityName,
            nickname = f.nickname,
            teamFullName = f.teamFullName,
            conferenceName = f.conference.displayName,
            divisionName = f.division.displayName,
            colorHex = f.colorHex,
            secondaryColorHex = f.secondaryColorHex,
            wins = f.wins,
            losses = f.losses,
            pointsFor = f.pointsFor,
            pointsAgainst = f.pointsAgainst,
            pointDifferential = f.pointsFor - f.pointsAgainst,
            winPct = f.winPct,
            seasonYear = seasonYear,
            currentWeek = currentWeek
        )
    }.sortedWith(
        compareByDescending<LeagueStandingEntity> { it.winPct }
            .thenByDescending { it.pointDifferential }
            .thenByDescending { it.wins }
            .thenBy { it.teamFullName }
    )

    suspend fun syncLiveStandings(
        franchises: List<Franchise>,
        seasonYear: Int,
        currentWeek: Int
    ) = withContext(Dispatchers.IO) {
        leagueStandingDao.replaceStandings(buildStandingEntities(franchises, seasonYear, currentWeek))
    }

    suspend fun upsertStandingEntities(standings: List<LeagueStandingEntity>) = withContext(Dispatchers.IO) {
        leagueStandingDao.replaceStandings(standings)
    }

    suspend fun loadLiveStandings(): List<LeagueStandingEntity> = withContext(Dispatchers.IO) {
        leagueStandingDao.getAllStandings()
    }

    fun buildFranchiseEntity(franchise: Franchise): FranchiseEntity = FranchiseEntity(
        franchiseId = franchise.id,
        cityId = franchise.cityId,
        cityName = franchise.cityName,
        nickname = franchise.nickname,
        teamFullName = franchise.teamFullName,
        conferenceName = franchise.conference.displayName,
        divisionName = franchise.division.displayName,
        colorHex = franchise.colorHex,
        secondaryColorHex = franchise.secondaryColorHex,
        rosterRating = franchise.rosterRating,
        fanBaseMillions = franchise.fanBaseMillions,
        fanMorale = franchise.fanMorale,
        fanLoyalty = franchise.fanLoyalty,
        teamMorale = franchise.teamMorale,
        reputationScore = franchise.reputationScore,
        wins = franchise.wins,
        losses = franchise.losses,
        pointsFor = franchise.pointsFor,
        pointsAgainst = franchise.pointsAgainst,
        championships = franchise.championships,
        annualPayrollMillions = franchise.annualPayrollMillions,
        localSponsorRevenueMillions = franchise.localSponsorRevenueMillions,
        ticketPrice = franchise.ticketPrice,
        stadiumCapacity = franchise.stadiumCapacity,
        stadiumAge = franchise.stadiumAge,
        stadiumCondition = franchise.stadiumCondition,
        stadiumSponsorName = franchise.stadium.sponsorName,
        stadiumSponsorTier = franchise.stadium.sponsorTier,
        stadiumSponsorYearsLeft = franchise.stadium.sponsorYearsLeft,
        stadiumNamingRightsRevenue = franchise.stadium.namingRightsRevenue,
        initialValuationMillions = franchise.initialValuationMillions ?: 0L,
        relocationCount = franchise.relocationCount,
        lowSpendingSeasons = franchise.lowSpendingSeasons,
        payloadJson = serializeFranchises(listOf(franchise))
    )

    fun buildFranchiseEntities(franchises: List<Franchise>): List<FranchiseEntity> =
        franchises.map { buildFranchiseEntity(it) }

    suspend fun syncFranchises(franchises: List<Franchise>) = withContext(Dispatchers.IO) {
        franchiseDao.replaceAllFranchises(buildFranchiseEntities(franchises))
    }

    suspend fun upsertFranchiseEntity(entity: FranchiseEntity) = withContext(Dispatchers.IO) {
        franchiseDao.insertFranchise(entity)
    }

    suspend fun loadFranchiseEntities(): List<FranchiseEntity> = withContext(Dispatchers.IO) {
        franchiseDao.getAllFranchises()
    }

    suspend fun deleteFranchiseEntityById(franchiseId: String) = withContext(Dispatchers.IO) {
        franchiseDao.deleteFranchiseById(franchiseId)
    }

    fun buildFinancialRecordEntity(
        snapshot: FinancialSnapshot,
        seasonYear: Int,
        leagueSponsorsRevenueMillions: Float = 0f,
        namingRightsRevenueMillions: Float = 0f,
        recordType: String = "WEEKLY_SNAPSHOT"
    ): FinancialRecordEntity = FinancialRecordEntity(
        seasonYear = seasonYear,
        weekNumber = snapshot.weekNumber,
        periodLabel = snapshot.periodLabel,
        recordType = recordType,
        broadcastRevenueMillions = snapshot.broadcastRevenue,
        sponsorshipRevenueMillions = snapshot.sponsorshipRevenue,
        leagueSponsorsRevenueMillions = leagueSponsorsRevenueMillions,
        namingRightsRevenueMillions = namingRightsRevenueMillions,
        expansionFeeRevenueMillions = snapshot.expansionFeeRevenue,
        luxuryTaxRevenueMillions = snapshot.luxuryTaxRevenue,
        totalRevenueMillions = snapshot.totalRevenue,
        operationsExpenseMillions = snapshot.operationsExpense,
        marketingExpenseMillions = snapshot.marketingExpense,
        welfareAndGrantsExpenseMillions = snapshot.welfareAndGrantsExpense,
        totalExpensesMillions = snapshot.totalExpenses,
        netCashFlowMillions = snapshot.netCashFlow,
        cashReservesMillions = snapshot.cashReserves,
        leagueValuationMillions = snapshot.valuation
    )

    suspend fun insertFinancialRecord(record: FinancialRecordEntity): Long = withContext(Dispatchers.IO) {
        financialRecordDao.insertFinancialRecord(record)
    }

    suspend fun syncSeasonFinancialRecords(
        seasonYear: Int,
        snapshots: List<FinancialSnapshot>,
        leagueSponsorsRevenueMillions: Float = 0f,
        namingRightsRevenueMillions: Float = 0f
    ) = withContext(Dispatchers.IO) {
        val entities = snapshots.map { snap ->
            buildFinancialRecordEntity(
                snapshot = snap,
                seasonYear = seasonYear,
                leagueSponsorsRevenueMillions = leagueSponsorsRevenueMillions,
                namingRightsRevenueMillions = namingRightsRevenueMillions
            )
        }
        financialRecordDao.replaceSeasonFinancialRecords(seasonYear, entities)
    }

    suspend fun loadAllFinancialRecords(): List<FinancialRecordEntity> = withContext(Dispatchers.IO) {
        financialRecordDao.getAllFinancialRecords()
    }

    suspend fun deleteFinancialRecordById(id: Long) = withContext(Dispatchers.IO) {
        financialRecordDao.deleteFinancialRecordById(id)
    }

    fun buildLeagueSettingsJson(ruleBook: LeagueRuleBook): String {
        val obj = JSONObject().apply {
            put("overtimeFormat", ruleBook.overtimeFormat.name)
            put("rosterSizeRule", ruleBook.rosterSizeRule.name)
            put("salaryCapStrictness", ruleBook.salaryCapStrictness.name)
            put("injuryFrequency", ruleBook.injuryFrequency.name)
            put("gameLength", ruleBook.gameLength.name)
            put("antiDopingPolicy", ruleBook.antiDopingPolicy.name)
            put("antiTamperingGamblingPolicy", ruleBook.antiTamperingGamblingPolicy.name)
            put("draftParity", ruleBook.draftParity.name)
            put("instantReplayEnabled", ruleBook.instantReplayEnabled)
            put("shotClockFastPace", ruleBook.shotClockFastPace)
            put("regularSeasonWeeks", ruleBook.regularSeasonWeeks)
            put("byeWeeksPerTeam", ruleBook.byeWeeksPerTeam)
            val enactedObj = JSONObject()
            ruleBook.rules.forEach { r ->
                enactedObj.put(r.id, r.isEnacted)
            }
            put("rulesEnactedMap", enactedObj)
        }
        return obj.toString()
    }

    fun buildLeagueSettingsEntity(
        leagueName: String,
        sportType: SportType,
        commissionerBackground: CommissionerBackground,
        unionAgreement: LaborUnionAgreement,
        ruleBook: LeagueRuleBook
    ): LeagueSettingsEntity = LeagueSettingsEntity(
        id = 1,
        leagueName = leagueName,
        sportType = sportType.name,
        commissionerBackground = commissionerBackground.name,
        salaryCapType = unionAgreement.salaryCapType.name,
        salaryCapStrictness = ruleBook.salaryCapStrictness.name,
        salaryCapMillions = unionAgreement.salaryCapMillions,
        overtimeFormat = ruleBook.overtimeFormat.name,
        rosterSizeRule = ruleBook.rosterSizeRule.name,
        injuryFrequency = ruleBook.injuryFrequency.name,
        gameLength = ruleBook.gameLength.name,
        antiDopingPolicy = ruleBook.antiDopingPolicy.name,
        antiTamperingGamblingPolicy = ruleBook.antiTamperingGamblingPolicy.name,
        draftParity = ruleBook.draftParity.name,
        instantReplayEnabled = ruleBook.instantReplayEnabled,
        shotClockFastPace = ruleBook.shotClockFastPace,
        regularSeasonWeeks = ruleBook.regularSeasonWeeks,
        tradeDeadlineWeek = ruleBook.tradeRules.tradeDeadlineWeek,
        ruleBookJson = buildLeagueSettingsJson(ruleBook)
    )

    suspend fun saveLeagueSettingsToRoom(settings: LeagueSettingsEntity) = withContext(Dispatchers.IO) {
        leagueSettingsDao.insertOrUpdateLeagueSettings(settings)
    }

    suspend fun loadLeagueSettingsFromRoom(): LeagueSettingsEntity? = withContext(Dispatchers.IO) {
        leagueSettingsDao.getLeagueSettings()
    }

    fun buildLeagueStateSnapshot(
        leagueName: String,
        currentYear: Int,
        currentWeek: Int,
        seasonPhase: SeasonPhase,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        unionAgreement: LaborUnionAgreement,
        activeBroadcast: BroadcastContract,
        franchises: List<Franchise>,
        leagueSponsors: LeagueSponsorsState = LeagueSponsorsState(),
        ticketConcessionCapActive: Boolean = false,
        broadcastDeals: BroadcastDealsState = BroadcastDealsState(),
        precomputedProjection: LeagueSimulationEngine.AnnualRevenueAndCapProjection? = null
    ): LeagueState {
        val revenueProjection = precomputedProjection ?: LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = franchises,
            activeBroadcast = activeBroadcast,
            unionAgreement = unionAgreement,
            leagueSponsors = leagueSponsors,
            ticketConcessionCapActive = ticketConcessionCapActive,
            broadcastDeals = broadcastDeals
        )
        val sponsorAnnual = franchises.sumOf { it.localSponsorRevenueMillions.coerceAtLeast(0L) } +
            leagueSponsors.totalAnnualPayoutMillions
        val isUnionActive = !unionAgreement.isLockoutActive
        val unionStatus = when {
            unionAgreement.isLockoutActive -> "Owner Lockout Active"
            unionAgreement.strikeRisk >= 50 -> "Critical Strike Threat"
            unionAgreement.cbaYearsRemaining <= 1 -> "CBA Expiring Soon"
            else -> "Active CBA Accord"
        }
        return LeagueState(
            id = 1,
            leagueName = leagueName,
            currentYear = currentYear,
            currentWeek = currentWeek,
            seasonPhase = seasonPhase.name,
            totalRevenueMillions = revenueProjection.annualLeagueRevenueMillions,
            cashReservesMillions = cashReservesMillions,
            leagueValuationMillions = leagueValuationMillions,
            annualBroadcastRevenueMillions = activeBroadcast.annualPayoutMillions + broadcastDeals.totalAnnualPayoutMillions,
            annualSponsorRevenueMillions = sponsorAnnual,
            annualNamingRightsRevenueMillions = revenueProjection.totalNamingRightsRevenueMillions,
            franchiseCount = franchises.size,
            isLaborUnionActive = isUnionActive,
            isLockoutActive = unionAgreement.isLockoutActive,
            laborUnionStatus = unionStatus,
            cbaYearsRemaining = unionAgreement.cbaYearsRemaining,
            unionSatisfaction = unionAgreement.unionSatisfaction,
            strikeRisk = unionAgreement.strikeRisk,
            salaryCapMillions = unionAgreement.salaryCapMillions
        )
    }

    suspend fun saveLeague(
        leagueName: String,
        sportType: SportType,
        commissionerBackground: CommissionerBackground,
        currentYear: Int,
        currentWeek: Int,
        seasonPhase: SeasonPhase,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        leagueIntegrityScore: Int,
        competitiveParityScore: Int,
        unionAgreement: LaborUnionAgreement,
        activeBroadcast: BroadcastContract,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        campaigns: List<MarketingCampaign>,
        history: List<LeagueValuationHistory>,
        newsFeed: List<String>,
        freeAgentPool: List<FreeAgentPlayer>? = null,
        freeAgentSignings: List<FreeAgentSigningTransaction>? = null,
        ruleBook: LeagueRuleBook? = null,
        leagueSponsors: LeagueSponsorsState = LeagueSponsorsState(),
        financialSnapshots: List<FinancialSnapshot>? = null,
        ticketConcessionCapActive: Boolean = false,
        broadcastDeals: BroadcastDealsState = BroadcastDealsState()
    ) = withContext(Dispatchers.IO) {
        // Precompute CPU-heavy JSON & projection payloads once outside the SQLite transaction lock
        val luxuryBoxMult = ExtendedNettingCrisisEngine.luxuryBoxRevenueMultiplier(ruleBook ?: LeagueRuleBook())
        val revenueProjection = LeagueSimulationEngine.calculateAnnualLeagueRevenueAndNextCap(
            franchises = franchises,
            activeBroadcast = activeBroadcast,
            unionAgreement = unionAgreement,
            leagueSponsors = leagueSponsors,
            ticketConcessionCapActive = ticketConcessionCapActive,
            broadcastDeals = broadcastDeals,
            luxuryBoxRevenueMultiplier = luxuryBoxMult
        )
        val entity = LeagueSaveEntity(
            id = 1,
            leagueName = leagueName,
            sportType = sportType.name,
            commissionerBackground = commissionerBackground.name,
            currentYear = currentYear,
            currentWeek = currentWeek,
            seasonPhase = seasonPhase.name,
            cashReservesMillions = cashReservesMillions,
            leagueValuationMillions = leagueValuationMillions,
            leagueIntegrityScore = leagueIntegrityScore,
            competitiveParityScore = competitiveParityScore,
            unionSatisfaction = unionAgreement.unionSatisfaction,
            strikeRisk = unionAgreement.strikeRisk,
            playerRevenueSharePct = unionAgreement.playerRevenueSharePct,
            salaryCapType = unionAgreement.salaryCapType.name,
            salaryCapMillions = unionAgreement.salaryCapMillions,
            activeBroadcastName = activeBroadcast.partnerName,
            activeBroadcastPlatform = activeBroadcast.platform.name,
            activeBroadcastPayoutMillions = activeBroadcast.annualPayoutMillions,
            activeBroadcastYearsRemaining = activeBroadcast.yearsRemaining,
            franchisesJson = serializeFranchises(franchises),
            citiesJson = serializeCities(cities),
            campaignsJson = serializeCampaigns(campaigns),
            historyJson = serializeHistory(history),
            newsFeedJson = serializeStringList(newsFeed)
        )
        val leagueState = buildLeagueStateSnapshot(
            leagueName = leagueName,
            currentYear = currentYear,
            currentWeek = currentWeek,
            seasonPhase = seasonPhase,
            cashReservesMillions = cashReservesMillions,
            leagueValuationMillions = leagueValuationMillions,
            unionAgreement = unionAgreement,
            activeBroadcast = activeBroadcast,
            franchises = franchises,
            leagueSponsors = leagueSponsors,
            ticketConcessionCapActive = ticketConcessionCapActive,
            broadcastDeals = broadcastDeals,
            precomputedProjection = revenueProjection
        )
        val standingEntities = buildStandingEntities(franchises, currentYear, currentWeek)
        val franchiseEntities = buildFranchiseEntities(franchises)
        val finRecords = financialSnapshots?.let { snaps ->
            val namingPerWeek = (franchises.sumOf { it.stadium.namingRightsRevenue.coerceAtLeast(0L) } / 16f)
            val leagueSponPerWeek = (leagueSponsors.totalAnnualPayoutMillions / 16f)
            snaps.map { snap ->
                buildFinancialRecordEntity(
                    snapshot = snap,
                    seasonYear = currentYear,
                    leagueSponsorsRevenueMillions = leagueSponPerWeek,
                    namingRightsRevenueMillions = namingPerWeek
                )
            }
        }
        val effectiveRuleBook = ruleBook ?: loadLeagueSettings() ?: LeagueRuleBook(rules = InitialLeagueData.getDefaultLeagueRules())
        val settingsEntity = buildLeagueSettingsEntity(
            leagueName = leagueName,
            sportType = sportType,
            commissionerBackground = commissionerBackground,
            unionAgreement = unionAgreement,
            ruleBook = effectiveRuleBook
        )

        db.withTransaction {
            dao.saveLeague(entity)
            leagueStateDao.upsertLeagueState(leagueState)
            val recordsToPersist = buildFiveYearRevenueRecords(
                currentYear = currentYear,
                leagueValuationMillions = leagueValuationMillions,
                unionAgreement = unionAgreement,
                activeBroadcast = activeBroadcast,
                franchises = franchises,
                history = history,
                existingByYear = revenueHistoryDao.getLastFiveYearsRevenue().associateBy { it.seasonYear },
                leagueSponsors = leagueSponsors,
                ticketConcessionCapActive = ticketConcessionCapActive,
                broadcastDeals = broadcastDeals,
                precomputedProjection = revenueProjection
            )
            revenueHistoryDao.upsertAllAnnualRevenues(recordsToPersist)
            leagueStandingDao.replaceStandings(standingEntities)
            franchiseDao.replaceAllFranchises(franchiseEntities)
            if (finRecords != null) {
                financialRecordDao.replaceSeasonFinancialRecords(currentYear, finRecords)
            }
            leagueSettingsDao.insertOrUpdateLeagueSettings(settingsEntity)
        }
        if (freeAgentPool != null || freeAgentSignings != null) {
            saveFreeAgencyState(
                pool = freeAgentPool ?: emptyList(),
                transactions = freeAgentSignings ?: emptyList()
            )
        }
        if (ruleBook != null) {
            saveLeagueSettings(ruleBook)
        }
    }

    fun clearPrefsSync() {
        faPrefs.edit { clear() }
        settingsPrefs.edit { clear() }
        minorPrefs.edit { clear() }
    }

    suspend fun resetLeague() = withContext(Dispatchers.IO) {
        db.withTransaction {
            dao.deleteLeagueSave()
            leagueStateDao.deleteLeagueState()
            revenueHistoryDao.clearRevenueHistory()
            leagueStandingDao.clearStandings()
            franchiseDao.clearFranchises()
            financialRecordDao.clearFinancialRecords()
            leagueSettingsDao.deleteLeagueSettingsByDefaultId()
        }
        clearPrefsSync()
    }

    fun saveBoardVoteHistory(votes: List<BoardVoteResult>) {
        val arr = JSONArray()
        votes.take(30).forEach { vote ->
            val ballotsArr = JSONArray()
            vote.ballots.forEach { b ->
                ballotsArr.put(
                    JSONObject().apply {
                        put("franchiseId", b.franchiseId)
                        put("teamName", b.teamName)
                        put("ownershipGroupName", b.ownershipGroupName)
                        put("ownerId", b.owner.id)
                        put("ownerName", b.owner.fullName)
                        put("ownerRole", b.owner.roleTitle)
                        put("ownerBio", b.owner.backgroundBio)
                        put("ownerArchetype", b.owner.archetype.name)
                        put("choice", b.choice.name)
                        put("alignmentScore", b.alignmentScore)
                        put("rationale", b.rationale)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", vote.id)
                    put("proposalTitle", vote.proposalTitle)
                    put("proposalSummary", vote.proposalSummary)
                    put("category", vote.category.name)
                    put("ballots", ballotsArr)
                    put("yesVotes", vote.yesVotes)
                    put("noVotes", vote.noVotes)
                    put("abstainVotes", vote.abstainVotes)
                    put("totalVotes", vote.totalVotes)
                    put("passed", vote.passed)
                    put("enactedViaCommissionerOverride", vote.enactedViaCommissionerOverride)
                    put("year", vote.year)
                    put("week", vote.week)
                }
            )
        }
        settingsPrefs.edit { putString("board_vote_history_json", arr.toString()) }
    }

    fun loadBoardVoteHistory(): List<BoardVoteResult> {
        val json = settingsPrefs.getString("board_vote_history_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(json)
            val result = mutableListOf<BoardVoteResult>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val ballotsArr = obj.optJSONArray("ballots") ?: JSONArray()
                val ballots = mutableListOf<OwnerBallot>()
                for (j in 0 until ballotsArr.length()) {
                    val bObj = ballotsArr.optJSONObject(j) ?: continue
                    val arch = runCatching {
                        OwnerArchetype.valueOf(bObj.optString("ownerArchetype"))
                    }.getOrDefault(OwnerArchetype.ANALYTICS_VISIONARY)
                    val choice = runCatching {
                        VoteChoice.valueOf(bObj.optString("choice"))
                    }.getOrDefault(VoteChoice.APPROVE)
                    ballots.add(
                        OwnerBallot(
                            franchiseId = bObj.optString("franchiseId"),
                            teamName = bObj.optString("teamName"),
                            ownershipGroupName = bObj.optString("ownershipGroupName"),
                            owner = FranchiseOwner(
                                id = bObj.optString("ownerId", "owner_$j"),
                                fullName = bObj.optString("ownerName", "Governor"),
                                roleTitle = bObj.optString("ownerRole", "Principal Governor"),
                                backgroundBio = bObj.optString("ownerBio", ""),
                                archetype = arch
                            ),
                            choice = choice,
                            alignmentScore = bObj.optInt("alignmentScore", 0),
                            rationale = bObj.optString("rationale", "")
                        )
                    )
                }
                result.add(
                    BoardVoteResult(
                        id = obj.optString("id"),
                        proposalTitle = obj.optString("proposalTitle"),
                        proposalSummary = obj.optString("proposalSummary"),
                        category = runCatching {
                            GovernanceProposalCategory.valueOf(obj.optString("category"))
                        }.getOrDefault(GovernanceProposalCategory.RULE_CHANGE),
                        ballots = ballots,
                        yesVotes = obj.optInt("yesVotes", 0),
                        noVotes = obj.optInt("noVotes", 0),
                        abstainVotes = obj.optInt("abstainVotes", 0),
                        totalVotes = obj.optInt("totalVotes", ballots.size),
                        passed = obj.optBoolean("passed", false),
                        enactedViaCommissionerOverride = obj.optBoolean("enactedViaCommissionerOverride", false),
                        year = obj.optInt("year", 2026),
                        week = obj.optInt("week", 1)
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAllStarRedesignState(state: AllStarRedesignState) {
        val incObj = JSONObject()
        state.incentives.forEach { incObj.put(it.id, it.isEnabled) }
        val evObj = JSONObject()
        state.sideEvents.forEach { evObj.put(it.id, it.isSelected) }
        val recapArr = JSONArray()
        state.recapHistory.take(10).forEach { r ->
            recapArr.put(
                JSONObject().apply {
                    put("seasonYear", r.seasonYear)
                    put("formatType", r.formatType.name)
                    put("hostCityName", r.hostCityName)
                    put("headline", r.headline)
                    put("matchupScoreSummary", r.matchupScoreSummary)
                    put("mvpPlayerName", r.mvpPlayerName)
                    put("mvpTeamName", r.mvpTeamName)
                    put("mvpStatLine", r.mvpStatLine)
                    put("actualViewersMillions", r.actualViewersMillions)
                    put("viewershipRatingScore", r.viewershipRatingScore)
                    put("playerEffortGrade", r.playerEffortGrade)
                    put("playerEffortScore", r.playerEffortScore)
                    put("netRevenueMillions", r.netRevenueMillions)
                    put("fanbaseGainMillions", r.fanbaseGainMillions)
                    put("isDressRehearsal", r.isDressRehearsal)
                }
            )
        }
        val root = JSONObject().apply {
            put("selectedFormat", state.selectedFormat.name)
            put("hostCityId", state.hostCityId)
            put("hostCityName", state.hostCityName)
            put("consecutiveSameFormatYears", state.consecutiveSameFormatYears)
            put("isRedesignedAndPromoted", state.isRedesignedAndPromoted)
            put("incentivesMap", incObj)
            put("sideEventsMap", evObj)
            put("recapHistory", recapArr)
        }
        settingsPrefs.edit { putString("all_star_redesign_json", root.toString()) }
    }

    fun loadAllStarRedesignState(cities: List<MarketCity>): AllStarRedesignState? {
        val json = settingsPrefs.getString("all_star_redesign_json", null) ?: return null
        return try {
            val obj = JSONObject(json)
            val base = AllStarEngine.createDefaultState(cities)
            val fmt = runCatching {
                AllStarFormatType.valueOf(obj.optString("selectedFormat", base.selectedFormat.name))
            }.getOrDefault(base.selectedFormat)
            val incObj = obj.optJSONObject("incentivesMap")
            val updatedIncentives = base.incentives.map { inc ->
                if (incObj != null && incObj.has(inc.id)) inc.copy(isEnabled = incObj.optBoolean(inc.id, inc.isEnabled)) else inc
            }
            val evObj = obj.optJSONObject("sideEventsMap")
            val updatedEvents = base.sideEvents.map { ev ->
                if (evObj != null && evObj.has(ev.id)) ev.copy(isSelected = evObj.optBoolean(ev.id, ev.isSelected)) else ev
            }
            val recapArr = obj.optJSONArray("recapHistory") ?: JSONArray()
            val recaps = mutableListOf<AllStarShowcaseRecap>()
            for (i in 0 until recapArr.length()) {
                val rObj = recapArr.optJSONObject(i) ?: continue
                recaps.add(
                    AllStarShowcaseRecap(
                        seasonYear = rObj.optInt("seasonYear", 2026),
                        formatType = runCatching { AllStarFormatType.valueOf(rObj.optString("formatType")) }.getOrDefault(fmt),
                        hostCityName = rObj.optString("hostCityName", base.hostCityName),
                        headline = rObj.optString("headline", ""),
                        matchupScoreSummary = rObj.optString("matchupScoreSummary", ""),
                        mvpPlayerName = rObj.optString("mvpPlayerName", ""),
                        mvpTeamName = rObj.optString("mvpTeamName", ""),
                        mvpStatLine = rObj.optString("mvpStatLine", ""),
                        actualViewersMillions = rObj.optDouble("actualViewersMillions", 8.0),
                        viewershipRatingScore = rObj.optInt("viewershipRatingScore", 70),
                        playerEffortGrade = rObj.optString("playerEffortGrade", "B"),
                        playerEffortScore = rObj.optInt("playerEffortScore", 70),
                        netRevenueMillions = rObj.optLong("netRevenueMillions", 15L),
                        fanbaseGainMillions = rObj.optDouble("fanbaseGainMillions", 1.2),
                        isDressRehearsal = rObj.optBoolean("isDressRehearsal", false)
                    )
                )
            }
            AllStarRedesignState(
                selectedFormat = fmt,
                incentives = updatedIncentives,
                sideEvents = updatedEvents,
                hostCityId = obj.optString("hostCityId", base.hostCityId),
                hostCityName = obj.optString("hostCityName", base.hostCityName),
                consecutiveSameFormatYears = obj.optInt("consecutiveSameFormatYears", base.consecutiveSameFormatYears),
                isRedesignedAndPromoted = obj.optBoolean("isRedesignedAndPromoted", false),
                lastRecap = recaps.firstOrNull(),
                recapHistory = recaps
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveOfficiatingState(state: OfficiatingState) {
        val refsArr = JSONArray()
        state.referees.forEach { ref ->
            refsArr.put(
                JSONObject().apply {
                    put("id", ref.id)
                    put("name", ref.name)
                    put("yearsExperience", ref.yearsExperience)
                    put("tier", ref.tier.name)
                    put("archetype", ref.archetype.name)
                    put("accuracyRating", ref.accuracyRating)
                    put("composureRating", ref.composureRating)
                    put("fatigueLevel", ref.fatigueLevel)
                    put("blownCallsSeason", ref.blownCallsSeason)
                    put("gamesOfficiatedSeason", ref.gamesOfficiatedSeason)
                    put("isRestedOrBenched", ref.isRestedOrBenched)
                    put("benchWeeksRemaining", ref.benchWeeksRemaining)
                    put("isUnionSteward", ref.isUnionSteward)
                }
            )
        }
        val assignArr = JSONArray()
        state.assignments.forEach { a ->
            assignArr.put(
                JSONObject().apply {
                    put("matchId", a.matchId)
                    put("week", a.week)
                    put("homeTeamId", a.homeTeamId)
                    put("awayTeamId", a.awayTeamId)
                    put("matchupTitle", a.matchupTitle)
                    put("leadRefereeId", a.leadRefereeId)
                    put("leadRefereeName", a.leadRefereeName)
                    put("isMarqueeOrRivalry", a.isMarqueeOrRivalry)
                    put("stakesLabel", a.stakesLabel)
                    put("projectedBlownCallRiskPct", a.projectedBlownCallRiskPct)
                }
            )
        }
        val techArr = JSONArray()
        state.techCatalog.forEach { t ->
            techArr.put(
                JSONObject().apply {
                    put("type", t.type.name)
                    put("isInstalled", t.isInstalled)
                    t.installedYear?.let { put("installedYear", it) }
                }
            )
        }
        val incArr = JSONArray()
        state.incidents.take(20).forEach { inc ->
            incArr.put(
                JSONObject().apply {
                    put("id", inc.id)
                    put("week", inc.week)
                    put("seasonYear", inc.seasonYear)
                    put("matchId", inc.matchId)
                    put("matchupTitle", inc.matchupTitle)
                    put("finalScoreSummary", inc.finalScoreSummary)
                    put("offendingRefereeId", inc.offendingRefereeId)
                    put("offendingRefereeName", inc.offendingRefereeName)
                    put("affectedTeamId", inc.affectedTeamId)
                    put("affectedTeamName", inc.affectedTeamName)
                    put("benefitingTeamName", inc.benefitingTeamName)
                    put("callDescription", inc.callDescription)
                    put("severity", inc.severity.name)
                    put("fanOutragePct", inc.fanOutragePct)
                    put("integrityDamage", inc.integrityDamage)
                    put("isResolved", inc.isResolved)
                    inc.chosenResponseTitle?.let { put("chosenResponseTitle", it) }
                    inc.resolutionHeadline?.let { put("resolutionHeadline", it) }
                }
            )
        }
        val unionObj = JSONObject().apply {
            put("unionSatisfaction", state.unionState.unionSatisfaction)
            put("lockoutRisk", state.unionState.lockoutRisk)
            put("annualRetainerMillions", state.unionState.annualRetainerMillions)
            put("perGameBonusK", state.unionState.perGameBonusK)
            put("cbaYearsRemaining", state.unionState.cbaYearsRemaining)
            put("mandatoryRestThreshold", state.unionState.mandatoryRestThreshold)
            put("workloadProtectionActive", state.unionState.workloadProtectionActive)
            put("publicDisciplineProtection", state.unionState.publicDisciplineProtection)
            put("replacementRefsActive", state.unionState.replacementRefsActive)
        }
        val root = JSONObject().apply {
            put("referees", refsArr)
            put("assignments", assignArr)
            put("unionState", unionObj)
            put("techCatalog", techArr)
            put("incidents", incArr)
            put("leagueCallAccuracyPct", state.leagueCallAccuracyPct)
            put("totalCallsAudited", state.totalCallsAudited)
            put("totalBlownCalls", state.totalBlownCalls)
            put("lastAuditHeadline", state.lastAuditHeadline)
        }
        settingsPrefs.edit { putString("officiating_state_json", root.toString()) }
    }

    fun loadOfficiatingState(franchises: List<Franchise>, currentWeek: Int, matches: List<GameMatch>): OfficiatingState? {
        val json = settingsPrefs.getString("officiating_state_json", null) ?: return null
        return try {
            val root = JSONObject(json)
            val base = OfficiatingEngine.createDefaultState(franchises, currentWeek, matches)
            val refsArr = root.optJSONArray("referees")
            val refs = if (refsArr != null && refsArr.length() > 0) {
                (0 until refsArr.length()).mapNotNull { i ->
                    val o = refsArr.optJSONObject(i) ?: return@mapNotNull null
                    RefereeProfile(
                        id = o.optString("id", "ref_$i"),
                        name = o.optString("name", "Official $i"),
                        yearsExperience = o.optInt("yearsExperience", 5),
                        tier = runCatching { RefereeTier.valueOf(o.optString("tier")) }.getOrDefault(RefereeTier.SENIOR_OFFICIAL),
                        archetype = runCatching { RefereeArchetype.valueOf(o.optString("archetype")) }.getOrDefault(RefereeArchetype.BY_THE_BOOK),
                        accuracyRating = o.optInt("accuracyRating", 82),
                        composureRating = o.optInt("composureRating", 82),
                        fatigueLevel = o.optInt("fatigueLevel", 15),
                        blownCallsSeason = o.optInt("blownCallsSeason", 0),
                        gamesOfficiatedSeason = o.optInt("gamesOfficiatedSeason", 0),
                        isRestedOrBenched = o.optBoolean("isRestedOrBenched", false),
                        benchWeeksRemaining = o.optInt("benchWeeksRemaining", 0),
                        isUnionSteward = o.optBoolean("isUnionSteward", false)
                    )
                }
            } else base.referees

            val assignArr = root.optJSONArray("assignments")
            val assignments = if (assignArr != null && assignArr.length() > 0) {
                (0 until assignArr.length()).mapNotNull { i ->
                    val o = assignArr.optJSONObject(i) ?: return@mapNotNull null
                    RefereeAssignment(
                        matchId = o.optString("matchId"),
                        week = o.optInt("week", currentWeek),
                        homeTeamId = o.optString("homeTeamId"),
                        awayTeamId = o.optString("awayTeamId"),
                        matchupTitle = o.optString("matchupTitle"),
                        leadRefereeId = o.optString("leadRefereeId"),
                        leadRefereeName = o.optString("leadRefereeName"),
                        isMarqueeOrRivalry = o.optBoolean("isMarqueeOrRivalry", false),
                        stakesLabel = o.optString("stakesLabel", "Regular Slate"),
                        projectedBlownCallRiskPct = o.optInt("projectedBlownCallRiskPct", 14)
                    )
                }
            } else base.assignments

            val uObj = root.optJSONObject("unionState")
            val union = if (uObj != null) {
                RefereeUnionState(
                    unionSatisfaction = uObj.optInt("unionSatisfaction", 72),
                    lockoutRisk = uObj.optInt("lockoutRisk", 18),
                    annualRetainerMillions = uObj.optLong("annualRetainerMillions", 8L),
                    perGameBonusK = uObj.optInt("perGameBonusK", 15),
                    cbaYearsRemaining = uObj.optInt("cbaYearsRemaining", 2),
                    mandatoryRestThreshold = uObj.optInt("mandatoryRestThreshold", 65),
                    workloadProtectionActive = uObj.optBoolean("workloadProtectionActive", true),
                    publicDisciplineProtection = uObj.optBoolean("publicDisciplineProtection", false),
                    replacementRefsActive = uObj.optBoolean("replacementRefsActive", false)
                )
            } else base.unionState

            val techArr = root.optJSONArray("techCatalog")
            val techByType = mutableMapOf<OfficiatingTechType, Pair<Boolean, Int?>>()
            if (techArr != null) {
                for (i in 0 until techArr.length()) {
                    val o = techArr.optJSONObject(i) ?: continue
                    val t = runCatching { OfficiatingTechType.valueOf(o.optString("type")) }.getOrNull() ?: continue
                    val yr = if (o.has("installedYear")) o.optInt("installedYear") else null
                    techByType[t] = o.optBoolean("isInstalled", false) to yr
                }
            }
            val techCatalog = base.techCatalog.map { item ->
                val savedItem = techByType[item.type]
                if (savedItem != null) item.copy(isInstalled = savedItem.first, installedYear = savedItem.second) else item
            }

            val incArr = root.optJSONArray("incidents") ?: JSONArray()
            val incidents = (0 until incArr.length()).mapNotNull { i ->
                val o = incArr.optJSONObject(i) ?: return@mapNotNull null
                BlownCallIncident(
                    id = o.optString("id"),
                    week = o.optInt("week", 1),
                    seasonYear = o.optInt("seasonYear", 2026),
                    matchId = o.optString("matchId"),
                    matchupTitle = o.optString("matchupTitle"),
                    finalScoreSummary = o.optString("finalScoreSummary"),
                    offendingRefereeId = o.optString("offendingRefereeId"),
                    offendingRefereeName = o.optString("offendingRefereeName"),
                    affectedTeamId = o.optString("affectedTeamId"),
                    affectedTeamName = o.optString("affectedTeamName"),
                    benefitingTeamName = o.optString("benefitingTeamName"),
                    callDescription = o.optString("callDescription"),
                    severity = runCatching { BlownCallSeverity.valueOf(o.optString("severity")) }.getOrDefault(BlownCallSeverity.MODERATE),
                    fanOutragePct = o.optInt("fanOutragePct", 45),
                    integrityDamage = o.optInt("integrityDamage", 4),
                    isResolved = o.optBoolean("isResolved", false),
                    chosenResponseTitle = o.optString("chosenResponseTitle", "").ifBlank { null },
                    resolutionHeadline = o.optString("resolutionHeadline", "").ifBlank { null }
                )
            }

            OfficiatingState(
                referees = refs,
                assignments = assignments,
                unionState = union,
                techCatalog = techCatalog,
                incidents = incidents,
                leagueCallAccuracyPct = root.optDouble("leagueCallAccuracyPct", 92.8),
                totalCallsAudited = root.optInt("totalCallsAudited", 180),
                totalBlownCalls = root.optInt("totalBlownCalls", 13),
                lastAuditHeadline = root.optString("lastAuditHeadline", base.lastAuditHeadline)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveRuleCommitteeState(state: RuleCommitteeState) {
        val proposalsArr = JSONArray()
        state.proposals.forEach { p ->
            proposalsArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("sportType", p.sportType.name)
                    put("title", p.title)
                    put("categoryLabel", p.categoryLabel)
                    put("sponsorName", p.sponsorName)
                    put("focusLever", p.focusLever.name)
                    put("summary", p.summary)
                    put("simulationEffectSummary", p.simulationEffectSummary)
                    put("proPerspective", p.proPerspective)
                    put("contraPerspective", p.contraPerspective)
                    put("scoringDeltaPerTeam", p.scoringDeltaPerTeam)
                    put("varianceDelta", p.varianceDelta)
                    put("injuryRiskMultiplier", p.injuryRiskMultiplier)
                    put("closeGameSwingPct", p.closeGameSwingPct)
                    put("convertDrawsToShootout", p.convertDrawsToShootout)
                    put("suppressBlownCallSwing", p.suppressBlownCallSwing)
                    put("underdogBoost", p.underdogBoost)
                    put("defenseStatMultiplier", p.defenseStatMultiplier)
                    put("reboundStatMultiplier", p.reboundStatMultiplier)
                    put("integrityDelta", p.integrityDelta)
                    put("parityDelta", p.parityDelta)
                    put("fanAppealDelta", p.fanAppealDelta)
                    put("unionHappinessDelta", p.unionHappinessDelta)
                    put("annualTvBonusMillions", p.annualTvBonusMillions)
                    put("dieHardFanSentimentDelta", p.dieHardFanSentimentDelta)
                    put("casualFanSentimentDelta", p.casualFanSentimentDelta)
                    if (p.targetByeWeeksPerTeam != null) {
                        put("targetByeWeeksPerTeam", p.targetByeWeeksPerTeam)
                    }
                    put("status", p.status.name)
                    put("committeeVotesFor", p.committeeVotesFor)
                    put("committeeVotesAgainst", p.committeeVotesAgainst)
                    put("committeeReviewNote", p.committeeReviewNote)
                    put("isCustomProposal", p.isCustomProposal)
                }
            )
        }
        val logsArr = JSONArray()
        state.impactLogs.take(24).forEach { log ->
            logsArr.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("seasonYear", log.seasonYear)
                    put("weekNumber", log.weekNumber)
                    put("sportType", log.sportType.name)
                    put("activeRulesCount", log.activeRulesCount)
                    put("activeRuleTitles", JSONArray(log.activeRuleTitles))
                    put("measuredAvgCombinedScore", log.measuredAvgCombinedScore)
                    put("sportBaselineCombinedScore", log.sportBaselineCombinedScore)
                    put("closeOrOvertimeGamesCount", log.closeOrOvertimeGamesCount)
                    put("injuriesOccurredCount", log.injuriesOccurredCount)
                    put("featuredImpactHeadline", log.featuredImpactHeadline)
                }
            )
        }
        val root = JSONObject().apply {
            put("sportType", state.sportType.name)
            put("committeeApprovalRating", state.committeeApprovalRating)
            put("proposals", proposalsArr)
            put("impactLogs", logsArr)
        }
        settingsPrefs.edit { putString("rule_committee_state_json", root.toString()) }
    }

    fun loadRuleCommitteeState(expectedSport: SportType): RuleCommitteeState? {
        val json = settingsPrefs.getString("rule_committee_state_json", null) ?: return null
        return try {
            val root = JSONObject(json)
            val savedSport = runCatching {
                SportType.valueOf(root.optString("sportType", expectedSport.name))
            }.getOrDefault(expectedSport)
            if (savedSport != expectedSport) return null

            val base = RuleCommitteeEngine.createDefaultState(expectedSport)
            val propArr = root.optJSONArray("proposals") ?: JSONArray()
            val proposals = if (propArr.length() > 0) {
                (0 until propArr.length()).mapNotNull { i ->
                    val o = propArr.optJSONObject(i) ?: return@mapNotNull null
                    SportRuleAmendment(
                        id = o.optString("id"),
                        sportType = expectedSport,
                        title = o.optString("title"),
                        categoryLabel = o.optString("categoryLabel", "Competition"),
                        sponsorName = o.optString("sponsorName", "Rule Committee"),
                        focusLever = runCatching {
                            RuleCommitteeFocusLever.valueOf(o.optString("focusLever"))
                        }.getOrDefault(RuleCommitteeFocusLever.OFFENSIVE_TEMPO),
                        summary = o.optString("summary"),
                        simulationEffectSummary = o.optString("simulationEffectSummary"),
                        proPerspective = o.optString("proPerspective"),
                        contraPerspective = o.optString("contraPerspective"),
                        scoringDeltaPerTeam = o.optDouble("scoringDeltaPerTeam", 0.0),
                        varianceDelta = o.optInt("varianceDelta", 0),
                        injuryRiskMultiplier = o.optDouble("injuryRiskMultiplier", 1.0),
                        closeGameSwingPct = o.optInt("closeGameSwingPct", 0),
                        convertDrawsToShootout = o.optBoolean("convertDrawsToShootout", false),
                        suppressBlownCallSwing = o.optBoolean("suppressBlownCallSwing", false),
                        underdogBoost = o.optInt("underdogBoost", 0),
                        defenseStatMultiplier = o.optDouble("defenseStatMultiplier", 1.0),
                        reboundStatMultiplier = o.optDouble("reboundStatMultiplier", 1.0),
                        integrityDelta = o.optInt("integrityDelta", 0),
                        parityDelta = o.optInt("parityDelta", 0),
                        fanAppealDelta = o.optInt("fanAppealDelta", 0),
                        unionHappinessDelta = o.optInt("unionHappinessDelta", 0),
                        annualTvBonusMillions = o.optLong("annualTvBonusMillions", 0L),
                        dieHardFanSentimentDelta = o.optInt("dieHardFanSentimentDelta", 0),
                        casualFanSentimentDelta = o.optInt("casualFanSentimentDelta", 0),
                        targetByeWeeksPerTeam = if (o.has("targetByeWeeksPerTeam")) o.optInt("targetByeWeeksPerTeam") else null,
                        status = runCatching {
                            SportRuleProposalStatus.valueOf(o.optString("status"))
                        }.getOrDefault(SportRuleProposalStatus.PROPOSED_DOCKET),
                        committeeVotesFor = o.optInt("committeeVotesFor", 0),
                        committeeVotesAgainst = o.optInt("committeeVotesAgainst", 0),
                        committeeReviewNote = o.optString("committeeReviewNote", ""),
                        isCustomProposal = o.optBoolean("isCustomProposal", false)
                    )
                }.let { loaded ->
                    if (loaded.none { it.id == RuleCommitteeEngine.MANDATE_SECOND_BYE_WEEK_RULE_ID }) {
                        loaded + RuleCommitteeEngine.mandateSecondByeWeekProposal(expectedSport)
                    } else {
                        loaded
                    }
                }
            } else base.proposals

            val logArr = root.optJSONArray("impactLogs") ?: JSONArray()
            val logs = (0 until logArr.length()).mapNotNull { i ->
                val o = logArr.optJSONObject(i) ?: return@mapNotNull null
                val titlesArr = o.optJSONArray("activeRuleTitles") ?: JSONArray()
                val titles = (0 until titlesArr.length()).mapNotNull { idx -> titlesArr.optString(idx) }
                RuleSimulationImpactLog(
                    id = o.optString("id"),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    sportType = expectedSport,
                    activeRulesCount = o.optInt("activeRulesCount", 0),
                    activeRuleTitles = titles,
                    measuredAvgCombinedScore = o.optDouble("measuredAvgCombinedScore", RuleCommitteeEngine.sportBaselineCombinedScore(expectedSport)),
                    sportBaselineCombinedScore = o.optDouble("sportBaselineCombinedScore", RuleCommitteeEngine.sportBaselineCombinedScore(expectedSport)),
                    closeOrOvertimeGamesCount = o.optInt("closeOrOvertimeGamesCount", 0),
                    injuriesOccurredCount = o.optInt("injuriesOccurredCount", 0),
                    featuredImpactHeadline = o.optString("featuredImpactHeadline", "")
                )
            }

            base.copy(
                proposals = proposals,
                impactLogs = logs,
                committeeApprovalRating = root.optInt("committeeApprovalRating", 82)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveDisciplinaryState(state: DisciplinaryDeskState) {
        val root = JSONObject().apply {
            put("sportType", state.sportType.name)
            put("precedentConsistencyScore", state.precedentConsistencyScore)
            put("totalFinesCollectedThousands", state.totalFinesCollectedThousands)
            put("totalSuspensionsIssuedGames", state.totalSuspensionsIssuedGames)
            put("landmarkPrecedentsCount", state.landmarkPrecedentsCount)
            put("nextCaseSequence", state.nextCaseSequence)

            val precArr = JSONArray()
            state.precedents.forEach { std ->
                precArr.put(
                    JSONObject().apply {
                        put("category", std.category.name)
                        put("benchmarkGames", std.benchmarkGames)
                        put("benchmarkFineThousands", std.benchmarkFineThousands)
                        put("repeatOffenderMultiplier", std.repeatOffenderMultiplier)
                        put("posture", std.posture.name)
                        put("priorRulingsCount", std.priorRulingsCount)
                        put("lastCaseCitation", std.lastCaseCitation)
                        put("landmarkNote", std.landmarkNote)
                    }
                )
            }
            put("precedents", precArr)

            val incArr = JSONArray()
            state.incidents.take(80).forEach { inc ->
                incArr.put(
                    JSONObject().apply {
                        put("id", inc.id)
                        put("caseCode", inc.caseCode)
                        put("sportType", inc.sportType.name)
                        put("category", inc.category.name)
                        put("severity", inc.severity.name)
                        put("playerId", inc.playerId)
                        put("playerName", inc.playerName)
                        put("playerPosition", inc.playerPosition)
                        put("playerOverall", inc.playerOverall)
                        put("franchiseId", inc.franchiseId)
                        put("franchiseName", inc.franchiseName)
                        put("franchiseColorHex", inc.franchiseColorHex)
                        put("opponentName", inc.opponentName)
                        put("seasonYear", inc.seasonYear)
                        put("weekNumber", inc.weekNumber)
                        put("priorOffensesCount", inc.priorOffensesCount)
                        put("incidentTitle", inc.incidentTitle)
                        put("incidentSummary", inc.incidentSummary)
                        put("evidenceSummary", inc.evidenceSummary)
                        put("precedentCitation", inc.precedentCitation)
                        put("recommendedGames", inc.recommendedGames)
                        put("recommendedFineThousands", inc.recommendedFineThousands)
                        put("status", inc.status.name)
                        inc.appealBrief?.let { put("appealBrief", it) }
                        inc.ruling?.let { r ->
                            put(
                                "ruling",
                                JSONObject().apply {
                                    put("suspensionGames", r.suspensionGames)
                                    put("fineThousands", r.fineThousands)
                                    put("issuedYear", r.issuedYear)
                                    put("issuedWeek", r.issuedWeek)
                                    put("setNewPrecedent", r.setNewPrecedent)
                                    put("alignmentTier", r.alignmentTier.name)
                                    put("deviationSummary", r.deviationSummary)
                                    put("consistencyDelta", r.consistencyDelta)
                                    put("appealRiskPct", r.appealRiskPct)
                                    put("commissionerNote", r.commissionerNote)
                                    put("appealOutcomeSummary", r.appealOutcomeSummary)
                                }
                            )
                        }
                    }
                )
            }
            put("incidents", incArr)
        }
        settingsPrefs.edit { putString("disciplinary_desk_state_json", root.toString()) }
    }

    fun loadDisciplinaryState(
        expectedSport: SportType,
        ruleBook: LeagueRuleBook = LeagueRuleBook()
    ): DisciplinaryDeskState? {
        val json = settingsPrefs.getString("disciplinary_desk_state_json", null) ?: return null
        return try {
            val root = JSONObject(json)
            val savedSport = runCatching {
                SportType.valueOf(root.optString("sportType", expectedSport.name))
            }.getOrDefault(expectedSport)
            if (savedSport != expectedSport) return null

            val defaultPrecedents = DisciplinaryEngine.createDefaultPrecedents(ruleBook)
            val precArr = root.optJSONArray("precedents") ?: JSONArray()
            val precedents = if (precArr.length() > 0) {
                (0 until precArr.length()).mapNotNull { i ->
                    val o = precArr.optJSONObject(i) ?: return@mapNotNull null
                    val cat = runCatching { DisciplinaryCategory.valueOf(o.optString("category")) }.getOrNull()
                        ?: return@mapNotNull null
                    PrecedentStandard(
                        category = cat,
                        benchmarkGames = o.optInt("benchmarkGames", cat.defaultGames),
                        benchmarkFineThousands = o.optInt("benchmarkFineThousands", cat.defaultFineThousands),
                        repeatOffenderMultiplier = o.optDouble("repeatOffenderMultiplier", 1.5),
                        posture = runCatching { PrecedentPosture.valueOf(o.optString("posture")) }.getOrDefault(PrecedentPosture.BALANCED),
                        priorRulingsCount = o.optInt("priorRulingsCount", 2),
                        lastCaseCitation = o.optString("lastCaseCitation", "Charter Standard"),
                        landmarkNote = o.optString("landmarkNote", "")
                    )
                }.ifEmpty { defaultPrecedents }
            } else defaultPrecedents

            val incArr = root.optJSONArray("incidents") ?: JSONArray()
            val incidents = (0 until incArr.length()).mapNotNull { i ->
                val o = incArr.optJSONObject(i) ?: return@mapNotNull null
                val cat = runCatching { DisciplinaryCategory.valueOf(o.optString("category")) }
                    .getOrDefault(DisciplinaryCategory.FLAGRANT_FOUL)
                val sev = runCatching { InfractionSeverity.valueOf(o.optString("severity")) }
                    .getOrDefault(InfractionSeverity.MODERATE)
                val status = runCatching { DisciplinaryStatus.valueOf(o.optString("status")) }
                    .getOrDefault(DisciplinaryStatus.PENDING_HEARING)
                val rObj = o.optJSONObject("ruling")
                val ruling = rObj?.let { r ->
                    DisciplinaryRuling(
                        suspensionGames = r.optInt("suspensionGames", 0),
                        fineThousands = r.optInt("fineThousands", 0),
                        issuedYear = r.optInt("issuedYear", 2026),
                        issuedWeek = r.optInt("issuedWeek", 1),
                        setNewPrecedent = r.optBoolean("setNewPrecedent", false),
                        alignmentTier = runCatching { PrecedentAlignmentTier.valueOf(r.optString("alignmentTier")) }
                            .getOrDefault(PrecedentAlignmentTier.ALIGNED),
                        deviationSummary = r.optString("deviationSummary", ""),
                        consistencyDelta = r.optInt("consistencyDelta", 0),
                        appealRiskPct = r.optInt("appealRiskPct", 10),
                        commissionerNote = r.optString("commissionerNote", ""),
                        appealOutcomeSummary = r.optString("appealOutcomeSummary", "")
                    )
                }
                DisciplinaryIncident(
                    id = o.optString("id"),
                    caseCode = o.optString("caseCode", "CASE-2026"),
                    sportType = expectedSport,
                    category = cat,
                    severity = sev,
                    playerId = o.optString("playerId"),
                    playerName = o.optString("playerName"),
                    playerPosition = o.optString("playerPosition", "F"),
                    playerOverall = o.optInt("playerOverall", 78),
                    franchiseId = o.optString("franchiseId"),
                    franchiseName = o.optString("franchiseName"),
                    franchiseColorHex = o.optLong("franchiseColorHex", 0xFFF59E0B),
                    opponentName = o.optString("opponentName", "League Rival"),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    priorOffensesCount = o.optInt("priorOffensesCount", 0),
                    incidentTitle = o.optString("incidentTitle"),
                    incidentSummary = o.optString("incidentSummary"),
                    evidenceSummary = o.optString("evidenceSummary"),
                    precedentCitation = o.optString("precedentCitation"),
                    recommendedGames = o.optInt("recommendedGames", cat.defaultGames),
                    recommendedFineThousands = o.optInt("recommendedFineThousands", cat.defaultFineThousands),
                    status = status,
                    ruling = ruling,
                    appealBrief = o.optString("appealBrief", "").ifBlank { null }
                )
            }

            DisciplinaryDeskState(
                sportType = expectedSport,
                incidents = incidents,
                precedents = precedents,
                precedentConsistencyScore = root.optInt("precedentConsistencyScore", 86).coerceIn(20, 100),
                totalFinesCollectedThousands = root.optLong("totalFinesCollectedThousands", 0L),
                totalSuspensionsIssuedGames = root.optInt("totalSuspensionsIssuedGames", 0),
                landmarkPrecedentsCount = root.optInt("landmarkPrecedentsCount", 0),
                nextCaseSequence = root.optInt("nextCaseSequence", 104)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveCrisisState(state: CrisisSystemState) {
        val root = JSONObject().apply {
            state.lastTriggeredArcId?.let { put("lastTriggeredArcId", it) }
            put("completedArcIds", JSONArray(state.completedArcIds.toList()))

            val schedArr = JSONArray()
            state.scheduledBranches.forEach { b ->
                schedArr.put(
                    JSONObject().apply {
                        put("id", b.id)
                        put("arcId", b.arcId)
                        put("archetype", b.archetype.name)
                        put("followUpNodeId", b.followUpNodeId)
                        put("triggerYear", b.triggerYear)
                        put("triggerWeek", b.triggerWeek)
                        put("stageNumber", b.stageNumber)
                        put("totalStages", b.totalStages)
                        put("teaserLabel", b.teaserLabel)
                        put("priorDecisionLabel", b.priorDecisionLabel)
                        b.targetFranchiseId?.let { put("targetFranchiseId", it) }
                        b.targetFranchiseName?.let { put("targetFranchiseName", it) }
                        b.targetPlayerId?.let { put("targetPlayerId", it) }
                        b.targetPlayerName?.let { put("targetPlayerName", it) }
                    }
                )
            }
            put("scheduledBranches", schedArr)

            val histArr = JSONArray()
            state.resolvedHistory.take(40).forEach { rec ->
                histArr.put(
                    JSONObject().apply {
                        put("id", rec.id)
                        put("arcId", rec.arcId)
                        put("archetype", rec.archetype.name)
                        put("stageNumber", rec.stageNumber)
                        put("totalStages", rec.totalStages)
                        put("seasonYear", rec.seasonYear)
                        put("weekNumber", rec.weekNumber)
                        put("title", rec.title)
                        put("chosenLabel", rec.chosenLabel)
                        put("narrativeOutcome", rec.narrativeOutcome)
                        put("consequenceTags", JSONArray(rec.consequenceTags))
                        put("affectedEntityLabel", rec.affectedEntityLabel)
                        rec.spawnedBranchTeaser?.let { put("spawnedBranchTeaser", it) }
                    }
                )
            }
            put("resolvedHistory", histArr)
        }
        settingsPrefs.edit { putString("crisis_narrative_state_json", root.toString()) }
    }

    fun loadCrisisState(): CrisisSystemState? {
        val json = settingsPrefs.getString("crisis_narrative_state_json", null) ?: return null
        return try {
            val root = JSONObject(json)
            val completedArr = root.optJSONArray("completedArcIds") ?: JSONArray()
            val completed = (0 until completedArr.length()).mapNotNull { i ->
                completedArr.optString(i).takeIf { it.isNotBlank() }
            }.toSet()

            val schedArr = root.optJSONArray("scheduledBranches") ?: JSONArray()
            val branches = (0 until schedArr.length()).mapNotNull { i ->
                val o = schedArr.optJSONObject(i) ?: return@mapNotNull null
                val arch = runCatching {
                    CrisisArchetype.valueOf(o.optString("archetype"))
                }.getOrDefault(CrisisArchetype.SPORTSBOOK_INTEGRITY)
                ScheduledCrisisBranch(
                    id = o.optString("id"),
                    arcId = o.optString("arcId"),
                    archetype = arch,
                    followUpNodeId = o.optString("followUpNodeId"),
                    triggerYear = o.optInt("triggerYear", 2026),
                    triggerWeek = o.optInt("triggerWeek", 2),
                    stageNumber = o.optInt("stageNumber", 2),
                    totalStages = o.optInt("totalStages", 3),
                    teaserLabel = o.optString("teaserLabel", ""),
                    priorDecisionLabel = o.optString("priorDecisionLabel", ""),
                    targetFranchiseId = o.optString("targetFranchiseId", "").ifBlank { null },
                    targetFranchiseName = o.optString("targetFranchiseName", "").ifBlank { null },
                    targetPlayerId = o.optString("targetPlayerId", "").ifBlank { null },
                    targetPlayerName = o.optString("targetPlayerName", "").ifBlank { null }
                )
            }

            val histArr = root.optJSONArray("resolvedHistory") ?: JSONArray()
            val history = (0 until histArr.length()).mapNotNull { i ->
                val o = histArr.optJSONObject(i) ?: return@mapNotNull null
                val arch = runCatching {
                    CrisisArchetype.valueOf(o.optString("archetype"))
                }.getOrDefault(CrisisArchetype.SPORTSBOOK_INTEGRITY)
                val tagsArr = o.optJSONArray("consequenceTags") ?: JSONArray()
                val tags = (0 until tagsArr.length()).mapNotNull { idx ->
                    tagsArr.optString(idx).takeIf { it.isNotBlank() }
                }
                ResolvedCrisisRecord(
                    id = o.optString("id"),
                    arcId = o.optString("arcId"),
                    archetype = arch,
                    stageNumber = o.optInt("stageNumber", 1),
                    totalStages = o.optInt("totalStages", 3),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    title = o.optString("title"),
                    chosenLabel = o.optString("chosenLabel"),
                    narrativeOutcome = o.optString("narrativeOutcome"),
                    consequenceTags = tags,
                    affectedEntityLabel = o.optString("affectedEntityLabel", ""),
                    spawnedBranchTeaser = o.optString("spawnedBranchTeaser", "").ifBlank { null }
                )
            }

            CrisisSystemState(
                scheduledBranches = branches,
                resolvedHistory = history,
                completedArcIds = completed,
                lastTriggeredArcId = root.optString("lastTriggeredArcId", "").ifBlank { null }
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveFreeAgencyState(
        pool: List<FreeAgentPlayer>,
        transactions: List<FreeAgentSigningTransaction>
    ) {
        faPrefs.edit {
            putString("fa_pool_json", serializeFreeAgents(pool))
            putString("fa_tx_json", serializeFreeAgentTransactions(transactions))
        }
    }

    fun loadFreeAgencyState(): Pair<List<FreeAgentPlayer>, List<FreeAgentSigningTransaction>>? {
        val poolJson = faPrefs.getString("fa_pool_json", null) ?: return null
        val txJson = faPrefs.getString("fa_tx_json", "[]") ?: "[]"
        return deserializeFreeAgents(poolJson) to deserializeFreeAgentTransactions(txJson)
    }

    fun saveLeagueSettings(ruleBook: LeagueRuleBook) {
        val obj = JSONObject().apply {
            put("overtimeFormat", ruleBook.overtimeFormat.name)
            put("rosterSizeRule", ruleBook.rosterSizeRule.name)
            put("salaryCapStrictness", ruleBook.salaryCapStrictness.name)
            put("injuryFrequency", ruleBook.injuryFrequency.name)
            put("gameLength", ruleBook.gameLength.name)
            put("antiDopingPolicy", ruleBook.antiDopingPolicy.name)
            put("antiTamperingGamblingPolicy", ruleBook.antiTamperingGamblingPolicy.name)
            put("draftParity", ruleBook.draftParity.name)
            put("instantReplayEnabled", ruleBook.instantReplayEnabled)
            put("shotClockFastPace", ruleBook.shotClockFastPace)
            put("regularSeasonWeeks", ruleBook.regularSeasonWeeks)
            put("byeWeeksPerTeam", ruleBook.byeWeeksPerTeam)
            val enactedObj = JSONObject()
            val defaultRuleIds = InitialLeagueData.getDefaultLeagueRules().map { it.id }.toSet()
            val customRulesArr = JSONArray()
            ruleBook.rules.forEach { r ->
                enactedObj.put(r.id, r.isEnacted)
                if (r.id !in defaultRuleIds) {
                    customRulesArr.put(
                        JSONObject().apply {
                            put("id", r.id)
                            put("name", r.name)
                            put("category", r.category.name)
                            put("summary", r.summary)
                            put("isEnacted", r.isEnacted)
                            put("parityImpact", r.parityImpact)
                            put("scoringTempoModifier", r.scoringTempoModifier)
                            put("integrityImpact", r.integrityImpact)
                            put("fanAppealModifier", r.fanAppealModifier)
                            put("smallMarketBenefitRating", r.smallMarketBenefitRating)
                            put("description", r.description)
                            put("enactedEffect", r.enactedEffect)
                            put("repealedEffect", r.repealedEffect)
                            put("proPerspective", r.proPerspective)
                            put("contraPerspective", r.contraPerspective)
                        }
                    )
                }
            }
            put("rulesEnactedMap", enactedObj)
            put("customRules", customRulesArr)
        }
        settingsPrefs.edit {
            putString("rule_settings_json", obj.toString())
        }
    }

    fun loadLeagueSettings(baseRuleBook: LeagueRuleBook = LeagueRuleBook(rules = InitialLeagueData.getDefaultLeagueRules())): LeagueRuleBook? {
        val json = settingsPrefs.getString("rule_settings_json", null) ?: return null
        return try {
            val obj = JSONObject(json)
            val overtime = runCatching {
                OvertimeFormat.valueOf(obj.optString("overtimeFormat", baseRuleBook.overtimeFormat.name))
            }.getOrDefault(baseRuleBook.overtimeFormat)
            val roster = runCatching {
                RosterSizeRule.valueOf(obj.optString("rosterSizeRule", baseRuleBook.rosterSizeRule.name))
            }.getOrDefault(baseRuleBook.rosterSizeRule)
            val strictness = runCatching {
                SalaryCapStrictness.valueOf(obj.optString("salaryCapStrictness", baseRuleBook.salaryCapStrictness.name))
            }.getOrDefault(baseRuleBook.salaryCapStrictness)
            val injuryFreq = runCatching {
                InjuryFrequencyRule.valueOf(obj.optString("injuryFrequency", baseRuleBook.injuryFrequency.name))
            }.getOrDefault(baseRuleBook.injuryFrequency)
            val gameLen = runCatching {
                GameLengthRule.valueOf(obj.optString("gameLength", baseRuleBook.gameLength.name))
            }.getOrDefault(baseRuleBook.gameLength)
            val antiDoping = runCatching {
                PolicyStrictness.valueOf(obj.optString("antiDopingPolicy", baseRuleBook.antiDopingPolicy.name))
            }.getOrDefault(baseRuleBook.antiDopingPolicy)
            val antiGambling = runCatching {
                PolicyStrictness.valueOf(obj.optString("antiTamperingGamblingPolicy", baseRuleBook.antiTamperingGamblingPolicy.name))
            }.getOrDefault(baseRuleBook.antiTamperingGamblingPolicy)
            val draftParity = runCatching {
                DraftParitySystem.valueOf(obj.optString("draftParity", baseRuleBook.draftParity.name))
            }.getOrDefault(baseRuleBook.draftParity)
            val replay = obj.optBoolean("instantReplayEnabled", baseRuleBook.instantReplayEnabled)
            val shotClock = obj.optBoolean("shotClockFastPace", baseRuleBook.shotClockFastPace)
            val regularSeasonWeeks = obj.optInt("regularSeasonWeeks", baseRuleBook.regularSeasonWeeks).coerceIn(14, 24)
            val byeWeeksPerTeam = obj.optInt("byeWeeksPerTeam", baseRuleBook.byeWeeksPerTeam).coerceIn(0, 2)
            val enactedObj = obj.optJSONObject("rulesEnactedMap")
            val sourceRules = baseRuleBook.rules.ifEmpty { InitialLeagueData.getDefaultLeagueRules() }
            val mappedDefaultRules = if (enactedObj != null) {
                sourceRules.map { rule ->
                    if (enactedObj.has(rule.id)) {
                        rule.copy(isEnacted = enactedObj.optBoolean(rule.id, rule.isEnacted))
                    } else rule
                }
            } else sourceRules
            val existingIds = mappedDefaultRules.map { it.id }.toMutableSet()
            val customArr = obj.optJSONArray("customRules")
            val extraRules = if (customArr != null) {
                (0 until customArr.length()).mapNotNull { i ->
                    val rObj = customArr.optJSONObject(i) ?: return@mapNotNull null
                    val rId = rObj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    if (rId in existingIds) return@mapNotNull null
                    existingIds.add(rId)
                    LeagueRule(
                        id = rId,
                        name = rObj.optString("name", "Sponsor Mandate Rule"),
                        category = runCatching { RuleCategory.valueOf(rObj.optString("category")) }
                            .getOrDefault(RuleCategory.FINANCIAL_PARITY),
                        summary = rObj.optString("summary", ""),
                        isEnacted = if (enactedObj?.has(rId) == true) {
                            enactedObj.optBoolean(rId, rObj.optBoolean("isEnacted", true))
                        } else {
                            rObj.optBoolean("isEnacted", true)
                        },
                        parityImpact = rObj.optInt("parityImpact", 0),
                        scoringTempoModifier = rObj.optInt("scoringTempoModifier", 0),
                        integrityImpact = rObj.optInt("integrityImpact", 0),
                        fanAppealModifier = rObj.optInt("fanAppealModifier", 0),
                        smallMarketBenefitRating = rObj.optInt("smallMarketBenefitRating", 3),
                        description = rObj.optString("description", ""),
                        enactedEffect = rObj.optString("enactedEffect", ""),
                        repealedEffect = rObj.optString("repealedEffect", ""),
                        proPerspective = rObj.optString("proPerspective", ""),
                        contraPerspective = rObj.optString("contraPerspective", "")
                    )
                }
            } else emptyList()
            val updatedRules = mappedDefaultRules + extraRules

            baseRuleBook.copy(
                rules = updatedRules,
                overtimeFormat = overtime,
                rosterSizeRule = roster,
                salaryCapStrictness = strictness,
                injuryFrequency = injuryFreq,
                gameLength = gameLen,
                antiDopingPolicy = antiDoping,
                antiTamperingGamblingPolicy = antiGambling,
                draftParity = draftParity,
                instantReplayEnabled = replay,
                shotClockFastPace = shotClock,
                regularSeasonWeeks = regularSeasonWeeks
            )
        } catch (_: Exception) {
            null
        }
    }

    // JSON Serializers
    fun serializeFranchises(list: List<Franchise>): String {
        val array = JSONArray()
        list.forEach { f ->
            val obj = JSONObject().apply {
                put("id", f.id)
                put("cityId", f.cityId)
                put("cityName", f.cityName)
                put("nickname", f.nickname)
                put("colorHex", f.colorHex)
                put("secondaryColorHex", f.secondaryColorHex)
                put("rosterRating", f.rosterRating)
                put("fanBaseMillions", f.fanBaseMillions)
                put("fanMorale", f.fanMorale)
                put("teamMorale", f.teamMorale)
                put("stadiumCapacity", f.stadiumCapacity)
                put("stadiumAge", f.stadiumAge)
                put("stadiumCondition", f.stadiumCondition)
                put("stadiumSponsorName", f.stadium.sponsorName ?: "")
                put("stadiumSponsorTier", f.stadium.sponsorTier)
                put("stadiumSponsorYearsLeft", f.stadium.sponsorYearsLeft)
                put("stadiumNamingRightsRevenue", f.stadium.namingRightsRevenue)
                f.initialValuationMillions?.let { put("initialValuationMillions", it) }
                put("marketTier", f.normalizedMarketTier)
                put("region", f.region)
                put("continentBloc", f.continentBloc)
                put("timeZoneBelt", f.timeZoneBelt)
                put("fatigue", f.fatigue.coerceIn(0, 100))
                put("relocationCount", f.relocationCount)
                put("lowSpendingSeasons", f.lowSpendingSeasons)
                put("reputationScore", f.reputationScore)
                put("lastReputationNote", f.lastReputationNote)
                put("permanentGenerationalHypeBonus", f.permanentGenerationalHypeBonus)
                put("headCoach", JSONObject().apply {
                    put("id", f.headCoach.id)
                    put("name", f.headCoach.name)
                    put("scheme", f.headCoach.scheme.name)
                    put("reputation", f.headCoach.reputation)
                    put("scandalRisk", f.headCoach.scandalRisk)
                    put("yearsWithTeam", f.headCoach.yearsWithTeam)
                    put("isSuspended", f.headCoach.isSuspended)
                    put("suspendedGamesRemaining", f.headCoach.suspendedGamesRemaining)
                })
                put("isLeagueOwned", f.isLeagueOwned)
                put("ownerScandalRisk", f.ownerScandalRisk)
                put("tvHypeBonus", f.tvHypeBonus)
                put("conflictMeter", f.conflictMeter)
                put("weeksHeld", f.weeksHeld)
                put("hasBlindTrust", f.hasBlindTrust)
                put("recusedFromDraftLottery", f.recusedFromDraftLottery)
                put("ticketPrice", f.ticketPrice)
                put("annualPayrollMillions", f.annualPayrollMillions)
                put("localSponsorRevenueMillions", f.localSponsorRevenueMillions)
                put("wins", f.wins)
                put("losses", f.losses)
                put("pointsFor", f.pointsFor)
                put("pointsAgainst", f.pointsAgainst)
                put("championships", f.championships)
                put("conference", f.conference.name)
                put("division", f.division.name)
                put("divisionId", f.divisionId.ifBlank { f.division.name })
                put("ownerGroupId", f.ownership.id)
                put("ownerName", f.ownership.name)
                put("ownerType", f.ownership.type.name)
                put("ownerNetWorth", f.ownership.netWorthBillions)
                put("ownerApproval", f.ownership.ownerApproval)
                put("primaryOwnerId", f.ownership.primaryOwner.id)
                put("primaryOwnerName", f.ownership.primaryOwner.fullName)
                put("primaryOwnerRole", f.ownership.primaryOwner.roleTitle)
                put("primaryOwnerBio", f.ownership.primaryOwner.backgroundBio)
                put("primaryOwnerArchetype", f.ownership.primaryOwner.archetype.name)
                put("primaryOwnerSeatWeight", f.ownership.primaryOwner.seatWeight)
                put("fanLoyalty", f.fanLoyalty)
                f.activeFranchiseCampaign?.let { camp ->
                    put("activeCampaignType", camp.type.name)
                    put("activeCampaignWeeks", camp.remainingWeeks)
                    put("activeCampaignGained", camp.totalLoyaltyGained)
                }
                put("facilityStadiumTier", f.facilities.stadiumTier)
                put("facilityTrainingTier", f.facilities.trainingTier)
                put("facilitySuitesTier", f.facilities.luxurySuitesTier)
                put("facilityInvested", f.facilities.cumulativeInvestedMillions)
                put("facilityAccumulatedValue", f.facilities.accumulatedFacilityValueMillions)
                put("facilityCompletedCount", f.facilities.completedUpgradesCount)
                val projectsArray = JSONArray()
                f.facilities.ongoingProjects.forEach { proj ->
                    projectsArray.put(
                        JSONObject().apply {
                            put("id", proj.id)
                            put("franchiseId", proj.franchiseId)
                            put("type", proj.type.name)
                            put("targetTier", proj.targetTier)
                            put("projectName", proj.projectName)
                            put("costMillions", proj.costMillions)
                            put("totalWeeks", proj.totalWeeks)
                            put("remainingWeeks", proj.remainingWeeks)
                            put("seatingCapacityGain", proj.seatingCapacityGain)
                            put("annualSponsorGainMillions", proj.annualSponsorGainMillions)
                            put("rosterOvrGain", proj.rosterOvrGain)
                            put("valuationBoostMillions", proj.valuationBoostMillions)
                            put("loyaltyGain", proj.loyaltyGain)
                        }
                    )
                }
                put("facilityProjects", projectsArray)
                val rosterArray = JSONArray()
                f.roster.forEach { p ->
                    rosterArray.put(
                        JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("franchiseId", p.franchiseId)
                            put("position", p.position)
                            put("overallRating", p.overallRating)
                            put("potentialRating", p.potentialRating)
                            put("age", p.age)
                            put("salaryMillions", p.salaryMillions)
                            put("contractYearsRemaining", p.contractYearsRemaining)
                            put("archetype", p.archetype)
                            put("depthOrder", p.depthOrder)
                            put("isStarter", p.isStarter)
                            put("isAssignedToMinorLeague", p.isAssignedToMinorLeague)
                            put("minorLeagueOvrProgress", p.minorLeagueOvrProgress)
                            put("suspendedGamesRemaining", p.suspendedGamesRemaining)
                            put("draftYear", p.draftYear)
                            put("draftPick", p.draftPick)
                            put("isRetired", p.isRetired)
                            p.retiredYear?.let { put("retiredYear", it) }
                            put("isGenerational", p.isGenerational)
                            put("mediaHype", p.mediaHype)
                            put("isRookieContract", p.isRookieContract)
                            put("morale", p.morale)
                            put("jerseyNumber", p.jerseyNumber)
                            put("seasonLogs", serializeSeasonLogsJsonArray(p.seasonLogs))
                            put("milestones", serializeMilestonesJsonArray(p.milestones))
                        }
                    )
                }
                put("roster", rosterArray)
                val picksArray = JSONArray()
                f.draftPicks.forEach { pk ->
                    picksArray.put(
                        JSONObject().apply {
                            put("id", pk.id)
                            put("year", pk.year)
                            put("round", pk.round)
                            put("originalFranchiseId", pk.originalFranchiseId)
                            put("originalFranchiseName", pk.originalFranchiseName)
                            put("currentFranchiseId", pk.currentFranchiseId)
                            put("isProtected", pk.isProtected)
                            put("protectionDescription", pk.protectionDescription)
                            pk.acquiredFromFranchiseId?.let { put("acquiredFromFranchiseId", it) }
                            pk.acquiredFromFranchiseName?.let { put("acquiredFromFranchiseName", it) }
                            pk.acquiredInWeek?.let { put("acquiredInWeek", it) }
                            pk.acquiredTradeId?.let { put("acquiredTradeId", it) }
                            pk.deferredFromYear?.let { put("deferredFromYear", it) }
                            put("isForfeited", pk.isForfeited)
                        }
                    )
                }
                put("draftPicks", picksArray)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun deserializeFranchises(json: String, fallbackYear: Int = 2026): List<Franchise> {
        if (json.isBlank()) return InitialLeagueData.getInitialFranchises()
        return try {
            val list = mutableListOf<Franchise>()
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val fId = obj.optString("id", "").ifBlank { "franchise_$i" }
                val fNickname = obj.optString("nickname", "Club $i").ifBlank { "Club $i" }
                val cityName = obj.optString("cityName", "Metro City").ifBlank { "Metro City" }
                val ownerGroupId = obj.optString("ownerGroupId", "").ifBlank { "own_$fId" }
                val ownerGroupName = obj.optString("ownerName", "Ownership Group").ifBlank { "Ownership Group" }
                val ownerType = try { OwnershipType.valueOf(obj.optString("ownerType", "")) } catch (e: Exception) { OwnershipType.TECH_BILLIONAIRE }
                val fallbackOwner = OwnerGovernanceEngine.defaultOwnerForGroup(ownerGroupId, ownerGroupName, ownerType)
                val restoredPrimaryOwner = if (obj.has("primaryOwnerName") && obj.has("primaryOwnerArchetype")) {
                    val restoredArch = runCatching {
                        OwnerArchetype.valueOf(obj.optString("primaryOwnerArchetype", fallbackOwner.archetype.name))
                    }.getOrDefault(fallbackOwner.archetype)
                    FranchiseOwner(
                        id = obj.optString("primaryOwnerId", fallbackOwner.id),
                        fullName = obj.optString("primaryOwnerName", fallbackOwner.fullName),
                        roleTitle = obj.optString("primaryOwnerRole", fallbackOwner.roleTitle),
                        backgroundBio = obj.optString("primaryOwnerBio", fallbackOwner.backgroundBio),
                        archetype = restoredArch,
                        seatWeight = obj.optInt("primaryOwnerSeatWeight", 1).coerceAtLeast(1)
                    )
                } else {
                    fallbackOwner
                }
                val owner = OwnershipGroup(
                    id = ownerGroupId,
                    name = ownerGroupName,
                    type = ownerType,
                    netWorthBillions = obj.optDouble("ownerNetWorth", 5.0),
                    ownerApproval = obj.optInt("ownerApproval", 80),
                    primaryOwner = restoredPrimaryOwner
                )
                val defaultGeo = InitialLeagueData.getGeographicAlignment(cityName)
                val conf = try {
                    Conference.valueOf(obj.optString("conference", defaultGeo.first.name))
                } catch (e: Exception) {
                    defaultGeo.first
                }
                val div = try {
                    Division.valueOf(obj.optString("division", defaultGeo.second.name))
                } catch (e: Exception) {
                    defaultGeo.second
                }
                val ongoingProjects = mutableListOf<FacilityProject>()
                val projectsArray = obj.optJSONArray("facilityProjects")
                if (projectsArray != null) {
                    for (pIdx in 0 until projectsArray.length()) {
                        val pObj = projectsArray.optJSONObject(pIdx) ?: continue
                        val fType = try {
                            FacilityType.valueOf(pObj.optString("type", FacilityType.STADIUM_SEATING.name))
                        } catch (_: Exception) {
                            FacilityType.STADIUM_SEATING
                        }
                        ongoingProjects.add(
                            FacilityProject(
                                id = pObj.optString("id", "proj_${pIdx}"),
                                franchiseId = pObj.optString("franchiseId", fId),
                                type = fType,
                                targetTier = pObj.optInt("targetTier", 2),
                                projectName = pObj.optString("projectName", fType.title),
                                costMillions = pObj.optLong("costMillions", 15L),
                                totalWeeks = pObj.optInt("totalWeeks", 2),
                                remainingWeeks = pObj.optInt("remainingWeeks", 1),
                                seatingCapacityGain = pObj.optInt("seatingCapacityGain", 0),
                                annualSponsorGainMillions = pObj.optLong("annualSponsorGainMillions", 0L),
                                rosterOvrGain = pObj.optInt("rosterOvrGain", 0),
                                valuationBoostMillions = pObj.optLong("valuationBoostMillions", 20L),
                                loyaltyGain = pObj.optInt("loyaltyGain", 1)
                            )
                        )
                    }
                }
                val restoredFacilities = FranchiseFacilities(
                    stadiumTier = obj.optInt("facilityStadiumTier", 1).coerceIn(1, 5),
                    trainingTier = obj.optInt("facilityTrainingTier", 1).coerceIn(1, 5),
                    luxurySuitesTier = obj.optInt("facilitySuitesTier", 1).coerceIn(1, 5),
                    cumulativeInvestedMillions = obj.optLong("facilityInvested", 0L),
                    accumulatedFacilityValueMillions = obj.optLong("facilityAccumulatedValue", 0L),
                    ongoingProjects = ongoingProjects,
                    completedUpgradesCount = obj.optInt("facilityCompletedCount", 0)
                )
                val primaryHex = obj.optLong("colorHex", 0xFF1D428AL)
                val secondaryHex = obj.optLong(
                    "secondaryColorHex",
                    FranchiseIdentityEngine.defaultSecondaryFor(primaryHex)
                ).let {
                    if (it == primaryHex) FranchiseIdentityEngine.defaultSecondaryFor(primaryHex) else it
                }
                val fanBaseVal = obj.optDouble("fanBaseMillions", 4.5).let { if (it.isNaN()) 4.5 else it }
                val fRating = obj.optInt("rosterRating", 78).coerceIn(40, 99)
                val initVal = obj.optLong("initialValuationMillions", 0L).takeIf { it > 0L }
                val (fallbackTier, fallbackRegion) = TravelFatigueMarketEngine.inferMarketTierAndRegion(
                    cityName = cityName,
                    conference = conf,
                    division = div,
                    fanBaseMillions = fanBaseVal,
                    isInternational = conf.isContinentalInternational,
                    initialValuationMillions = initVal
                )
                val restoredMarketTier = if (obj.has("marketTier")) {
                    TravelFatigueMarketEngine.normalizeMarketTier(obj.optInt("marketTier", fallbackTier))
                } else fallbackTier
                val restoredRegion = if (obj.has("region")) {
                    TravelFatigueMarketEngine.normalizeRegion(
                        rawRegion = obj.optString("region", fallbackRegion),
                        cityName = cityName,
                        conference = conf
                    )
                } else fallbackRegion
                val restoredBloc = obj.optString(
                    "continentBloc",
                    TravelFatigueMarketEngine.inferContinentBloc(cityName, conference = conf)
                ).ifBlank { TravelFatigueMarketEngine.inferContinentBloc(cityName, conference = conf) }
                val restoredTz = obj.optString(
                    "timeZoneBelt",
                    TravelFatigueMarketEngine.inferTimeZoneBelt(cityName, restoredBloc)
                ).ifBlank { TravelFatigueMarketEngine.inferTimeZoneBelt(cityName, restoredBloc) }
                val restoredFatigue = obj.optInt("fatigue", 0).coerceIn(0, 100)
                list.add(
                    Franchise(
                        id = fId,
                        cityId = obj.optString("cityId", "city_$i"),
                        cityName = cityName,
                        nickname = fNickname,
                        colorHex = primaryHex,
                        secondaryColorHex = secondaryHex,
                        ownership = owner,
                        conference = conf,
                        division = div,
                        divisionId = obj.optString("divisionId", div.name).ifBlank { div.name },
                        rosterRating = fRating,
                        fanBaseMillions = fanBaseVal,
                        fanMorale = obj.optInt("fanMorale", 75),
                        teamMorale = obj.optInt("teamMorale", 78).coerceIn(10, 99),
                        stadiumCapacity = obj.optInt("stadiumCapacity", 19500),
                        stadiumAge = obj.optInt("stadiumAge", 14).coerceAtLeast(0),
                        stadiumCondition = obj.optInt("stadiumCondition", 78).coerceIn(0, 100),
                        stadium = TeamStadium(
                            sponsorName = obj.optString("stadiumSponsorName", "").takeIf { it.isNotBlank() },
                            sponsorTier = obj.optInt("stadiumSponsorTier", 0).coerceIn(0, 3),
                            sponsorYearsLeft = obj.optInt("stadiumSponsorYearsLeft", 0).coerceAtLeast(0),
                            namingRightsRevenue = obj.optLong("stadiumNamingRightsRevenue", 0L).coerceAtLeast(0L)
                        ),
                        relocationCount = obj.optInt("relocationCount", 0).coerceAtLeast(0),
                        lowSpendingSeasons = obj.optInt("lowSpendingSeasons", 0).coerceAtLeast(0),
                        reputationScore = obj.optInt("reputationScore", 78).coerceIn(10, 99),
                        lastReputationNote = obj.optString(
                            "lastReputationNote",
                            "Balanced ownership investment and market stability."
                        ),
                        initialValuationMillions = initVal,
                        marketTier = restoredMarketTier,
                        region = restoredRegion,
                        continentBloc = restoredBloc,
                        timeZoneBelt = restoredTz,
                        fatigue = restoredFatigue,
                        permanentGenerationalHypeBonus = obj.optInt("permanentGenerationalHypeBonus", 0).coerceAtLeast(0),
                        headCoach = obj.optJSONObject("headCoach")?.let { hc ->
                            HeadCoach(
                                id = hc.optString("id", "coach_$fId"),
                                name = hc.optString("name", "Head Coach"),
                                scheme = CoachingScheme.fromKey(hc.optString("scheme", "PACE_AND_SPACE")),
                                reputation = hc.optInt("reputation", 75).coerceIn(15, 99),
                                scandalRisk = hc.optInt("scandalRisk", 20).coerceIn(5, 95),
                                yearsWithTeam = hc.optInt("yearsWithTeam", 1).coerceAtLeast(1),
                                isSuspended = hc.optBoolean("isSuspended", false),
                                suspendedGamesRemaining = hc.optInt("suspendedGamesRemaining", 0).coerceAtLeast(0)
                            )
                        } ?: HeadCoachEngine.defaultCoachFor(fId, fRating),
                        isLeagueOwned = obj.optBoolean("isLeagueOwned", false),
                        ownerScandalRisk = obj.optInt("ownerScandalRisk", 18).coerceIn(0, 99),
                        tvHypeBonus = obj.optInt("tvHypeBonus", 0).coerceAtLeast(0),
                        conflictMeter = obj.optDouble("conflictMeter", 0.0).let { if (it.isNaN()) 0.0 else it.coerceIn(0.0, 100.0) },
                        weeksHeld = obj.optInt("weeksHeld", 0).coerceAtLeast(0),
                        hasBlindTrust = obj.optBoolean("hasBlindTrust", false),
                        recusedFromDraftLottery = obj.optBoolean("recusedFromDraftLottery", false),
                        ticketPrice = obj.optInt("ticketPrice", 85),
                        annualPayrollMillions = obj.optLong("annualPayrollMillions", 110L),
                        localSponsorRevenueMillions = obj.optLong("localSponsorRevenueMillions", 24L),
                        wins = obj.optInt("wins", 0),
                        losses = obj.optInt("losses", 0),
                        pointsFor = obj.optInt("pointsFor", 0),
                        pointsAgainst = obj.optInt("pointsAgainst", 0),
                        championships = obj.optInt("championships", 0),
                        fanLoyalty = obj.optInt("fanLoyalty", 75),
                        activeFranchiseCampaign = obj.optString("activeCampaignType", "").takeIf { it.isNotBlank() }?.let { typeName ->
                            try {
                                ActiveFranchiseCampaign(
                                    type = FranchiseMarketingCampaignType.valueOf(typeName),
                                    remainingWeeks = obj.optInt("activeCampaignWeeks", 1),
                                    totalLoyaltyGained = obj.optInt("activeCampaignGained", 0)
                                )
                            } catch (_: Exception) { null }
                        },
                        facilities = restoredFacilities,
                        roster = run {
                            val rosterArray = obj.optJSONArray("roster")
                            if (rosterArray != null && rosterArray.length() > 0) {
                                (0 until rosterArray.length()).mapNotNull { rIdx ->
                                    val pObj = rosterArray.optJSONObject(rIdx) ?: return@mapNotNull null
                                    val ovr = pObj.optInt("overallRating", 75)
                                    RosterPlayer(
                                        id = pObj.optString("id", "player_${fId}_$rIdx"),
                                        name = pObj.optString("name", "Roster Player"),
                                        franchiseId = pObj.optString("franchiseId", fId),
                                        position = pObj.optString("position", "SG"),
                                        overallRating = ovr,
                                        potentialRating = pObj.optInt("potentialRating", (ovr + 6).coerceIn(ovr, 99)).coerceIn(ovr, 99),
                                        age = pObj.optInt("age", 25),
                                        salaryMillions = pObj.optLong("salaryMillions", 5L),
                                        contractYearsRemaining = pObj.optInt("contractYearsRemaining", 1),
                                        archetype = pObj.optString("archetype", "Rotation Contributor"),
                                        depthOrder = pObj.optInt("depthOrder", rIdx),
                                        isStarter = pObj.optBoolean("isStarter", rIdx < 5),
                                        isAssignedToMinorLeague = pObj.optBoolean("isAssignedToMinorLeague", false),
                                        minorLeagueOvrProgress = pObj.optInt("minorLeagueOvrProgress", 0),
                                        suspendedGamesRemaining = pObj.optInt("suspendedGamesRemaining", 0),
                                        draftYear = pObj.optInt("draftYear", (fallbackYear - (pObj.optInt("age", 25) - 20).coerceIn(0, 14)).coerceAtLeast(2012)),
                                        draftPick = pObj.optInt("draftPick", 0),
                                        seasonLogs = deserializeSeasonLogsJsonArray(pObj.optJSONArray("seasonLogs")),
                                        milestones = deserializeMilestonesJsonArray(pObj.optJSONArray("milestones")),
                                        isRetired = pObj.optBoolean("isRetired", false),
                                        retiredYear = if (pObj.has("retiredYear")) pObj.optInt("retiredYear") else null,
                                        isGenerational = pObj.optBoolean("isGenerational", false),
                                        mediaHype = pObj.optInt("mediaHype", 55),
                                        isRookieContract = pObj.optBoolean("isRookieContract", false),
                                        morale = pObj.optInt("morale", 78).coerceIn(0, 100),
                                        jerseyNumber = pObj.optInt("jerseyNumber", 0).coerceIn(0, 99)
                                    )
                                }
                            } else {
                                TradeEngine.generateDefaultRosterForFranchise(fId, cityName, SportType.BASKETBALL, fRating)
                            }
                        },
                        draftPicks = run {
                            val picksArray = obj.optJSONArray("draftPicks")
                            val fFullName = "$cityName $fNickname"
                            if (picksArray != null && picksArray.length() > 0) {
                                (0 until picksArray.length()).mapNotNull { pkIdx ->
                                    val pkObj = picksArray.optJSONObject(pkIdx) ?: return@mapNotNull null
                                    DraftPick(
                                        id = pkObj.optString("id", "pick_${fId}_${fallbackYear}_$pkIdx"),
                                        year = pkObj.optInt("year", fallbackYear),
                                        round = pkObj.optInt("round", 1),
                                        originalFranchiseId = pkObj.optString("originalFranchiseId", fId),
                                        originalFranchiseName = pkObj.optString("originalFranchiseName", fFullName),
                                        currentFranchiseId = pkObj.optString("currentFranchiseId", fId),
                                        isProtected = pkObj.optBoolean("isProtected", false),
                                        protectionDescription = pkObj.optString("protectionDescription", "Unprotected"),
                                        acquiredFromFranchiseId = pkObj.optString("acquiredFromFranchiseId", "").ifBlank { null },
                                        acquiredFromFranchiseName = pkObj.optString("acquiredFromFranchiseName", "").ifBlank { null },
                                        acquiredInWeek = if (pkObj.has("acquiredInWeek")) pkObj.optInt("acquiredInWeek") else null,
                                        acquiredTradeId = pkObj.optString("acquiredTradeId", "").ifBlank { null },
                                        deferredFromYear = if (pkObj.has("deferredFromYear")) pkObj.optInt("deferredFromYear") else null,
                                        isForfeited = pkObj.optBoolean("isForfeited", false)
                                    )
                                }
                            } else {
                                TradeEngine.generateDefaultDraftPicksForFranchise(fId, fFullName, fallbackYear)
                            }
                        }
                    )
                )
            }
            if (list.isEmpty()) InitialLeagueData.getInitialFranchises() else list
        } catch (_: Exception) {
            InitialLeagueData.getInitialFranchises()
        }
    }

    private fun serializeCities(list: List<MarketCity>): String {
        val array = JSONArray()
        list.forEach { c ->
            val obj = JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("country", c.country)
                put("region", c.region)
                put("populationMillions", c.populationMillions)
                put("tier", c.tier.name)
                put("annualGrowthRatePct", c.annualGrowthRatePct)
                put("sportsAppetite", c.sportsAppetite)
                put("medianIncomeK", c.medianIncomeK)
                put("isInternational", c.isInternational)
                put("hasFranchise", c.hasFranchise)
                put("expansionFeeMillions", c.expansionFeeMillions)
                put("digitalStreamingIndex", c.digitalStreamingIndex)
                put("localSponsorDepthMillions", c.localSponsorDepthMillions)
                put("arenaName", c.arenaName)
                put("arenaCapacity", c.arenaCapacity)
                put("competingMajorTeamsCount", c.competingMajorTeamsCount)
                put("arenaReadinessStatus", c.arenaReadinessStatus)
                put("investorGroupProfile", c.investorGroupProfile)
                put("hasBuiltExpansionArena", c.hasBuiltExpansionArena)
                put("arenaBuildCostSpentMillions", c.arenaBuildCostSpentMillions)
                put("expansionArenaTierName", c.expansionArenaTierName)
                put("continentBloc", c.continentBloc)
                put("timeZoneBelt", c.timeZoneBelt)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun deserializeCities(json: String): List<MarketCity> {
        if (json.isBlank()) return InitialLeagueData.getDefaultCities()
        return try {
            val list = mutableListOf<MarketCity>()
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val restoredName = obj.optString("name", "Market $i").ifBlank { "Market $i" }
                val restoredCountry = obj.optString("country", "USA")
                val restoredBloc = obj.optString("continentBloc", "").ifBlank {
                    TravelFatigueMarketEngine.inferContinentBloc(restoredName, restoredCountry)
                }
                val restoredTz = obj.optString("timeZoneBelt", "").ifBlank {
                    TravelFatigueMarketEngine.inferTimeZoneBelt(restoredName, restoredBloc)
                }
                list.add(
                    MarketCity(
                        id = obj.optString("id", "city_$i").ifBlank { "city_$i" },
                        name = restoredName,
                        country = restoredCountry,
                        region = obj.optString("region", "East"),
                        populationMillions = obj.optDouble("populationMillions", 2.5).let { if (it.isNaN()) 2.5 else it },
                        tier = try { MarketTier.valueOf(obj.optString("tier", "")) } catch (e: Exception) { MarketTier.TIER_1_MEGA },
                        annualGrowthRatePct = obj.optDouble("annualGrowthRatePct", 2.0).let { if (it.isNaN()) 2.0 else it },
                        sportsAppetite = obj.optInt("sportsAppetite", 75),
                        medianIncomeK = obj.optInt("medianIncomeK", 70),
                        isInternational = obj.optBoolean("isInternational", false),
                        hasFranchise = obj.optBoolean("hasFranchise", false),
                        expansionFeeMillions = obj.optLong("expansionFeeMillions", 250L),
                        digitalStreamingIndex = obj.optInt("digitalStreamingIndex", 86),
                        localSponsorDepthMillions = obj.optLong("localSponsorDepthMillions", 38L),
                        arenaName = obj.optString("arenaName", "Metropolitan Arena"),
                        arenaCapacity = obj.optInt("arenaCapacity", 21000),
                        competingMajorTeamsCount = obj.optInt("competingMajorTeamsCount", 2),
                        arenaReadinessStatus = obj.optString("arenaReadinessStatus", "Turnkey Modern Arena"),
                        investorGroupProfile = obj.optString("investorGroupProfile", "Regional Investment Consortium"),
                        hasBuiltExpansionArena = obj.optBoolean("hasBuiltExpansionArena", false),
                        arenaBuildCostSpentMillions = obj.optLong("arenaBuildCostSpentMillions", 0L),
                        expansionArenaTierName = obj.optString("expansionArenaTierName", ""),
                        continentBloc = restoredBloc,
                        timeZoneBelt = restoredTz
                    )
                )
            }
            if (list.isEmpty()) InitialLeagueData.getDefaultCities() else list
        } catch (_: Exception) {
            InitialLeagueData.getDefaultCities()
        }
    }

    private fun serializeCampaigns(list: List<MarketingCampaign>): String {
        val array = JSONArray()
        list.forEach { c ->
            val obj = JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("description", c.description)
                put("costMillions", c.costMillions)
                put("fanGrowthPct", c.fanGrowthPct)
                put("durationWeeks", c.durationWeeks)
                put("targetSegment", c.targetSegment)
                put("isInternational", c.isInternational)
                put("isActive", c.isActive)
                put("remainingWeeks", c.remainingWeeks)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun deserializeCampaigns(json: String): List<MarketingCampaign> {
        if (json.isBlank()) return InitialLeagueData.getMarketingCampaignCatalog()
        return try {
            val list = mutableListOf<MarketingCampaign>()
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(
                    MarketingCampaign(
                        id = obj.optString("id", "camp_$i").ifBlank { "camp_$i" },
                        title = obj.optString("title", "League Campaign"),
                        description = obj.optString("description", ""),
                        costMillions = obj.optLong("costMillions", 10L),
                        fanGrowthPct = obj.optDouble("fanGrowthPct", 2.0).let { if (it.isNaN()) 2.0 else it },
                        durationWeeks = obj.optInt("durationWeeks", 4),
                        targetSegment = obj.optString("targetSegment", "National"),
                        isInternational = obj.optBoolean("isInternational", false),
                        isActive = obj.optBoolean("isActive", false),
                        remainingWeeks = obj.optInt("remainingWeeks", 0)
                    )
                )
            }
            if (list.isEmpty()) InitialLeagueData.getMarketingCampaignCatalog() else list
        } catch (_: Exception) {
            InitialLeagueData.getMarketingCampaignCatalog()
        }
    }

    private fun serializeHistory(list: List<LeagueValuationHistory>): String {
        val array = JSONArray()
        list.forEach { h ->
            val obj = JSONObject().apply {
                put("year", h.year)
                put("valuationMillions", h.valuationMillions)
                put("totalRevenueMillions", h.totalRevenueMillions)
                put("championName", h.championName)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun deserializeHistory(json: String): List<LeagueValuationHistory> {
        if (json.isBlank()) return emptyList()
        return try {
            val list = mutableListOf<LeagueValuationHistory>()
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(
                    LeagueValuationHistory(
                        year = obj.optInt("year", 2026),
                        valuationMillions = obj.optLong("valuationMillions", 1000L),
                        totalRevenueMillions = obj.optLong("totalRevenueMillions", 200L),
                        championName = obj.optString("championName", "Champion")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeStringList(list: List<String>): String {
        val array = JSONArray()
        list.forEach { array.put(it) }
        return array.toString()
    }

    fun deserializeStringList(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return try {
            val list = mutableListOf<String>()
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val value = array.optString(i, "")
                if (value.isNotBlank()) list.add(value)
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeFreeAgents(list: List<FreeAgentPlayer>): String {
        val array = JSONArray()
        list.forEach { fa ->
            array.put(
                JSONObject().apply {
                    put("id", fa.id)
                    put("name", fa.name)
                    put("position", fa.position)
                    put("overallRating", fa.overallRating)
                    put("age", fa.age)
                    put("archetype", fa.archetype)
                    put("experienceYears", fa.experienceYears)
                    put("askingSalaryMillions", fa.askingSalaryMillions)
                    put("preferredYears", fa.preferredYears)
                    put("formerFranchiseName", fa.formerFranchiseName)
                    put("bioTag", fa.bioTag)
                }
            )
        }
        return array.toString()
    }

    fun deserializeFreeAgents(json: String): List<FreeAgentPlayer> {
        if (json.isBlank()) return emptyList()
        return try {
            val list = mutableListOf<FreeAgentPlayer>()
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(
                    FreeAgentPlayer(
                        id = obj.optString("id", "fa_$i"),
                        name = obj.optString("name", "Free Agent"),
                        position = obj.optString("position", "PG"),
                        overallRating = obj.optInt("overallRating", 75),
                        age = obj.optInt("age", 26),
                        archetype = obj.optString("archetype", "Rotation Contributor"),
                        experienceYears = obj.optInt("experienceYears", 4),
                        askingSalaryMillions = obj.optLong("askingSalaryMillions", 5L),
                        preferredYears = obj.optInt("preferredYears", 2),
                        formerFranchiseName = obj.optString("formerFranchiseName", "Free Agent Pool"),
                        bioTag = obj.optString("bioTag", "Depth Specialist")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeFreeAgentTransactions(list: List<FreeAgentSigningTransaction>): String {
        val array = JSONArray()
        list.forEach { tx ->
            array.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("playerId", tx.playerId)
                    put("playerName", tx.playerName)
                    put("position", tx.position)
                    put("overallRating", tx.overallRating)
                    put("age", tx.age)
                    put("archetype", tx.archetype)
                    put("franchiseId", tx.franchiseId)
                    put("franchiseName", tx.franchiseName)
                    put("salaryMillions", tx.salaryMillions)
                    put("contractYears", tx.contractYears)
                    put("contractTypeLabel", tx.contractTypeLabel)
                    put("reason", tx.reason)
                    put("week", tx.week)
                    put("seasonYear", tx.seasonYear)
                    put("isAutoSigned", tx.isAutoSigned)
                }
            )
        }
        return array.toString()
    }

    fun deserializeFreeAgentTransactions(json: String): List<FreeAgentSigningTransaction> {
        if (json.isBlank()) return emptyList()
        return try {
            val list = mutableListOf<FreeAgentSigningTransaction>()
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(
                    FreeAgentSigningTransaction(
                        id = obj.optString("id", "tx_$i"),
                        playerId = obj.optString("playerId", ""),
                        playerName = obj.optString("playerName", ""),
                        position = obj.optString("position", "PG"),
                        overallRating = obj.optInt("overallRating", 75),
                        age = obj.optInt("age", 26),
                        archetype = obj.optString("archetype", ""),
                        franchiseId = obj.optString("franchiseId", ""),
                        franchiseName = obj.optString("franchiseName", ""),
                        salaryMillions = obj.optLong("salaryMillions", 4L),
                        contractYears = obj.optInt("contractYears", 1),
                        contractTypeLabel = obj.optString("contractTypeLabel", "Standard Contract"),
                        reason = obj.optString("reason", "Depth chart fill"),
                        week = obj.optInt("week", 1),
                        seasonYear = obj.optInt("seasonYear", 2026),
                        isAutoSigned = obj.optBoolean("isAutoSigned", true)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMinorLeagueState(state: MinorLeagueState) {
        minorPrefs.edit {
            putString("minor_state_json", serializeMinorLeagueState(state))
        }
    }

    fun loadMinorLeagueState(): MinorLeagueState? {
        val json = minorPrefs.getString("minor_state_json", null) ?: return null
        return deserializeMinorLeagueState(json)
    }

    fun serializeMinorLeagueState(state: MinorLeagueState): String {
        val root = JSONObject().apply {
            put("leagueName", state.leagueName)
            put("playoffFieldSize", state.playoffFieldSize)
            put("playoffChampionAffiliateId", state.playoffChampionAffiliateId ?: "")
            put("playoffChampionName", state.playoffChampionName ?: "")
            put("playoffRunnerUpName", state.playoffRunnerUpName ?: "")
            put("lastSyncedParentTeamCount", state.lastSyncedParentTeamCount)
            put("manualOptOutIds", JSONArray(state.manualParentBenchOptOutIds.toList()))

            val affArr = JSONArray()
            state.affiliates.forEach { aff ->
                affArr.put(JSONObject().apply {
                    put("id", aff.id)
                    put("parentFranchiseId", aff.parentFranchiseId)
                    put("parentFranchiseName", aff.parentFranchiseName)
                    put("cityId", aff.cityId)
                    put("cityName", aff.cityName)
                    put("nickname", aff.nickname)
                    put("colorHex", aff.colorHex)
                    put("conference", aff.conference.name)
                    put("division", aff.division.name)
                    put("marketTierLabel", aff.marketTierLabel)
                    put("arenaName", aff.arenaName)
                    put("arenaCapacity", aff.arenaCapacity)
                    put("populationMillions", aff.populationMillions)
                    put("ticketPrice", aff.ticketPrice)
                    put("fanBaseThousands", aff.fanBaseThousands)
                    put("fanLoyalty", aff.fanLoyalty)
                    put("marketAppetite", aff.marketAppetite)
                    put("wins", aff.wins)
                    put("losses", aff.losses)
                    put("pointsFor", aff.pointsFor)
                    put("pointsAgainst", aff.pointsAgainst)
                    put("championships", aff.championships)
                    put("isExpansionAffiliate", aff.isExpansionAffiliate)
                    put("foundedYear", aff.foundedYear)
                    put("ovrBreakthroughsThisSeason", aff.ovrBreakthroughsThisSeason)
                    put("finances", JSONObject().apply {
                        put("ticketRevenueMillions", aff.finances.ticketRevenueMillions)
                        put("localSponsorMillions", aff.finances.localSponsorMillions)
                        put("streamingRevenueMillions", aff.finances.streamingRevenueMillions)
                        put("parentSubsidyMillions", aff.finances.parentSubsidyMillions)
                        put("payrollCostMillions", aff.finances.payrollCostMillions)
                        put("operationsAndTravelMillions", aff.finances.operationsAndTravelMillions)
                        put("gamesHosted", aff.finances.gamesHosted)
                        put("cumulativeAttendance", aff.finances.cumulativeAttendance)
                        put("affiliateValuationMillions", aff.finances.affiliateValuationMillions)
                    })
                    val spArr = JSONArray()
                    aff.supplementalProspects.forEach { sp ->
                        spArr.put(JSONObject().apply {
                            put("id", sp.id)
                            put("affiliateId", sp.affiliateId)
                            put("name", sp.name)
                            put("position", sp.position)
                            put("overallRating", sp.overallRating)
                            put("age", sp.age)
                            put("archetype", sp.archetype)
                            put("salaryMillions", sp.salaryMillions)
                        })
                    }
                    put("supplementalProspects", spArr)
                })
            }
            put("affiliates", affArr)

            fun serializeMatchList(matches: List<MinorLeagueMatch>): JSONArray {
                val arr = JSONArray()
                matches.forEach { m ->
                    arr.put(JSONObject().apply {
                        put("id", m.id)
                        put("week", m.week)
                        put("homeAffiliateId", m.homeAffiliateId)
                        put("homeAffiliateName", m.homeAffiliateName)
                        put("awayAffiliateId", m.awayAffiliateId)
                        put("awayAffiliateName", m.awayAffiliateName)
                        put("homeScore", m.homeScore)
                        put("awayScore", m.awayScore)
                        put("attendance", m.attendance)
                        put("gateRevenueMillions", m.gateRevenueMillions)
                        put("isPlayed", m.isPlayed)
                        put("isPlayoff", m.isPlayoff)
                        put("roundName", m.roundName)
                        put("topPerformerSummary", m.topPerformerSummary)
                    })
                }
                return arr
            }
            put("currentWeekMatches", serializeMatchList(state.currentWeekMatches))
            put("playoffMatches", serializeMatchList(state.playoffMatches))

            val statsArr = JSONArray()
            state.playerStats.values.forEach { st ->
                statsArr.put(JSONObject().apply {
                    put("playerId", st.playerId)
                    put("playerName", st.playerName)
                    put("position", st.position)
                    put("affiliateId", st.affiliateId)
                    put("affiliateName", st.affiliateName)
                    put("parentFranchiseId", st.parentFranchiseId)
                    put("parentFranchiseName", st.parentFranchiseName)
                    put("isParentDepthPlayer", st.isParentDepthPlayer)
                    put("overallRating", st.overallRating)
                    put("age", st.age)
                    put("gamesPlayed", st.gamesPlayed)
                    put("totalPrimaryStat", st.totalPrimaryStat)
                    put("totalSecondaryStat", st.totalSecondaryStat)
                    put("totalTertiaryStat", st.totalTertiaryStat)
                    put("totalDefenseStat", st.totalDefenseStat)
                    put("playoffPrimaryStat", st.playoffPrimaryStat)
                    put("devXp", st.devXp)
                    put("ovrGainsEarned", st.ovrGainsEarned)
                })
            }
            put("playerStats", statsArr)

            val weeklyArr = JSONArray()
            state.weeklyAwards.forEach { w ->
                weeklyArr.put(JSONObject().apply {
                    put("week", w.week)
                    put("seasonYear", w.seasonYear)
                    put("playerId", w.playerId)
                    put("playerName", w.playerName)
                    put("position", w.position)
                    put("affiliateName", w.affiliateName)
                    put("parentFranchiseName", w.parentFranchiseName)
                    put("statSummary", w.statSummary)
                    put("impactScore", w.impactScore)
                })
            }
            put("weeklyAwards", weeklyArr)

            fun serializeAwards(list: List<MinorLeagueAward>): JSONArray {
                val arr = JSONArray()
                list.forEach { a ->
                    arr.put(JSONObject().apply {
                        put("id", a.id)
                        put("year", a.year)
                        put("type", a.type.name)
                        put("playerId", a.playerId)
                        put("playerName", a.playerName)
                        put("position", a.position)
                        put("affiliateId", a.affiliateId)
                        put("affiliateName", a.affiliateName)
                        put("parentFranchiseName", a.parentFranchiseName)
                        put("statLine", a.statLine)
                        put("narrative", a.narrative)
                    })
                }
                return arr
            }
            put("annualAwards", serializeAwards(state.annualAwards))

            val pastArr = JSONArray()
            state.pastSeasons.forEach { s ->
                pastArr.put(JSONObject().apply {
                    put("year", s.year)
                    put("leagueName", s.leagueName)
                    put("affiliatesCount", s.affiliatesCount)
                    put("playoffFieldSize", s.playoffFieldSize)
                    put("championAffiliateId", s.championAffiliateId)
                    put("championAffiliateName", s.championAffiliateName)
                    put("championParentName", s.championParentName)
                    put("runnerUpAffiliateName", s.runnerUpAffiliateName)
                    put("totalAttendance", s.totalAttendance)
                    put("circuitRevenueMillions", s.circuitRevenueMillions)
                    put("awards", serializeAwards(s.awards))
                })
            }
            put("pastSeasons", pastArr)
        }
        return root.toString()
    }

    fun deserializeMinorLeagueState(json: String): MinorLeagueState? {
        if (json.isBlank()) return null
        return try {
            val root = JSONObject(json)
            val optOutSet = mutableSetOf<String>()
            val optArr = root.optJSONArray("manualOptOutIds")
            if (optArr != null) {
                for (i in 0 until optArr.length()) {
                    optOutSet.add(optArr.optString(i))
                }
            }

            val affiliates = mutableListOf<MinorLeagueAffiliate>()
            val affArr = root.optJSONArray("affiliates")
            if (affArr != null) {
                for (i in 0 until affArr.length()) {
                    val obj = affArr.optJSONObject(i) ?: continue
                    val finObj = obj.optJSONObject("finances")
                    val finances = if (finObj != null) {
                        MinorAffiliateFinances(
                            ticketRevenueMillions = finObj.optDouble("ticketRevenueMillions", 0.0),
                            localSponsorMillions = finObj.optDouble("localSponsorMillions", 0.0),
                            streamingRevenueMillions = finObj.optDouble("streamingRevenueMillions", 0.0),
                            parentSubsidyMillions = finObj.optDouble("parentSubsidyMillions", 0.0),
                            payrollCostMillions = finObj.optDouble("payrollCostMillions", 0.0),
                            operationsAndTravelMillions = finObj.optDouble("operationsAndTravelMillions", 0.0),
                            gamesHosted = finObj.optInt("gamesHosted", 0),
                            cumulativeAttendance = finObj.optInt("cumulativeAttendance", 0),
                            affiliateValuationMillions = finObj.optDouble("affiliateValuationMillions", 18.0)
                        )
                    } else MinorAffiliateFinances()

                    val spList = mutableListOf<MinorAffiliateProspect>()
                    val spArr = obj.optJSONArray("supplementalProspects")
                    if (spArr != null) {
                        for (j in 0 until spArr.length()) {
                            val spObj = spArr.optJSONObject(j) ?: continue
                            spList.add(
                                MinorAffiliateProspect(
                                    id = spObj.optString("id"),
                                    affiliateId = spObj.optString("affiliateId"),
                                    name = spObj.optString("name"),
                                    position = spObj.optString("position"),
                                    overallRating = spObj.optInt("overallRating", 70),
                                    age = spObj.optInt("age", 20),
                                    archetype = spObj.optString("archetype"),
                                    salaryMillions = spObj.optDouble("salaryMillions", 0.2)
                                )
                            )
                        }
                    }

                    affiliates.add(
                        MinorLeagueAffiliate(
                            id = obj.optString("id"),
                            parentFranchiseId = obj.optString("parentFranchiseId"),
                            parentFranchiseName = obj.optString("parentFranchiseName"),
                            cityId = obj.optString("cityId"),
                            cityName = obj.optString("cityName"),
                            nickname = obj.optString("nickname"),
                            colorHex = obj.optLong("colorHex", 0xFF3B82F6),
                            conference = runCatching { Conference.valueOf(obj.optString("conference")) }.getOrDefault(Conference.EASTERN),
                            division = runCatching { Division.valueOf(obj.optString("division")) }.getOrDefault(Division.ATLANTIC),
                            marketTierLabel = obj.optString("marketTierLabel", "Tier-2 Feeder Hub"),
                            arenaName = obj.optString("arenaName", "Civic Arena"),
                            arenaCapacity = obj.optInt("arenaCapacity", 6500),
                            populationMillions = obj.optDouble("populationMillions", 1.0),
                            ticketPrice = obj.optInt("ticketPrice", 24),
                            fanBaseThousands = obj.optInt("fanBaseThousands", 120),
                            fanLoyalty = obj.optInt("fanLoyalty", 72),
                            marketAppetite = obj.optInt("marketAppetite", 78),
                            wins = obj.optInt("wins", 0),
                            losses = obj.optInt("losses", 0),
                            pointsFor = obj.optInt("pointsFor", 0),
                            pointsAgainst = obj.optInt("pointsAgainst", 0),
                            championships = obj.optInt("championships", 0),
                            isExpansionAffiliate = obj.optBoolean("isExpansionAffiliate", false),
                            foundedYear = obj.optInt("foundedYear", 2026),
                            finances = finances,
                            supplementalProspects = spList,
                            ovrBreakthroughsThisSeason = obj.optInt("ovrBreakthroughsThisSeason", 0)
                        )
                    )
                }
            }

            fun parseMatches(arr: JSONArray?): List<MinorLeagueMatch> {
                if (arr == null) return emptyList()
                val res = mutableListOf<MinorLeagueMatch>()
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    res.add(
                        MinorLeagueMatch(
                            id = m.optString("id"),
                            week = m.optInt("week", 1),
                            homeAffiliateId = m.optString("homeAffiliateId"),
                            homeAffiliateName = m.optString("homeAffiliateName"),
                            awayAffiliateId = m.optString("awayAffiliateId"),
                            awayAffiliateName = m.optString("awayAffiliateName"),
                            homeScore = m.optInt("homeScore", 0),
                            awayScore = m.optInt("awayScore", 0),
                            attendance = m.optInt("attendance", 0),
                            gateRevenueMillions = m.optDouble("gateRevenueMillions", 0.0),
                            isPlayed = m.optBoolean("isPlayed", false),
                            isPlayoff = m.optBoolean("isPlayoff", false),
                            roundName = m.optString("roundName", ""),
                            topPerformerSummary = m.optString("topPerformerSummary", "")
                        )
                    )
                }
                return res
            }

            val statsMap = mutableMapOf<String, MinorLeaguePlayerStat>()
            val statsArr = root.optJSONArray("playerStats")
            if (statsArr != null) {
                for (i in 0 until statsArr.length()) {
                    val s = statsArr.optJSONObject(i) ?: continue
                    val pId = s.optString("playerId")
                    if (pId.isNotBlank()) {
                        statsMap[pId] = MinorLeaguePlayerStat(
                            playerId = pId,
                            playerName = s.optString("playerName"),
                            position = s.optString("position"),
                            affiliateId = s.optString("affiliateId"),
                            affiliateName = s.optString("affiliateName"),
                            parentFranchiseId = s.optString("parentFranchiseId"),
                            parentFranchiseName = s.optString("parentFranchiseName"),
                            isParentDepthPlayer = s.optBoolean("isParentDepthPlayer", true),
                            overallRating = s.optInt("overallRating", 72),
                            age = s.optInt("age", 22),
                            gamesPlayed = s.optInt("gamesPlayed", 0),
                            totalPrimaryStat = s.optInt("totalPrimaryStat", 0),
                            totalSecondaryStat = s.optInt("totalSecondaryStat", 0),
                            totalTertiaryStat = s.optInt("totalTertiaryStat", 0),
                            totalDefenseStat = s.optInt("totalDefenseStat", 0),
                            playoffPrimaryStat = s.optInt("playoffPrimaryStat", 0),
                            devXp = s.optInt("devXp", 0),
                            ovrGainsEarned = s.optInt("ovrGainsEarned", 0)
                        )
                    }
                }
            }

            val weeklyAwards = mutableListOf<MinorLeagueWeeklyAward>()
            val weeklyArr = root.optJSONArray("weeklyAwards")
            if (weeklyArr != null) {
                for (i in 0 until weeklyArr.length()) {
                    val w = weeklyArr.optJSONObject(i) ?: continue
                    weeklyAwards.add(
                        MinorLeagueWeeklyAward(
                            week = w.optInt("week", 1),
                            seasonYear = w.optInt("seasonYear", 2026),
                            playerId = w.optString("playerId"),
                            playerName = w.optString("playerName"),
                            position = w.optString("position"),
                            affiliateName = w.optString("affiliateName"),
                            parentFranchiseName = w.optString("parentFranchiseName"),
                            statSummary = w.optString("statSummary"),
                            impactScore = w.optInt("impactScore", 0)
                        )
                    )
                }
            }

            fun parseAwards(arr: JSONArray?): List<MinorLeagueAward> {
                if (arr == null) return emptyList()
                val res = mutableListOf<MinorLeagueAward>()
                for (i in 0 until arr.length()) {
                    val a = arr.optJSONObject(i) ?: continue
                    res.add(
                        MinorLeagueAward(
                            id = a.optString("id"),
                            year = a.optInt("year", 2026),
                            type = runCatching { MinorLeagueAwardType.valueOf(a.optString("type")) }.getOrDefault(MinorLeagueAwardType.MINOR_MVP),
                            playerId = a.optString("playerId"),
                            playerName = a.optString("playerName"),
                            position = a.optString("position"),
                            affiliateId = a.optString("affiliateId"),
                            affiliateName = a.optString("affiliateName"),
                            parentFranchiseName = a.optString("parentFranchiseName"),
                            statLine = a.optString("statLine"),
                            narrative = a.optString("narrative")
                        )
                    )
                }
                return res
            }

            val pastSeasons = mutableListOf<MinorLeagueSeasonArchive>()
            val pastArr = root.optJSONArray("pastSeasons")
            if (pastArr != null) {
                for (i in 0 until pastArr.length()) {
                    val p = pastArr.optJSONObject(i) ?: continue
                    pastSeasons.add(
                        MinorLeagueSeasonArchive(
                            year = p.optInt("year", 2026),
                            leagueName = p.optString("leagueName", "Apex G-Circuit"),
                            affiliatesCount = p.optInt("affiliatesCount", 6),
                            playoffFieldSize = p.optInt("playoffFieldSize", 4),
                            championAffiliateId = p.optString("championAffiliateId"),
                            championAffiliateName = p.optString("championAffiliateName"),
                            championParentName = p.optString("championParentName"),
                            runnerUpAffiliateName = p.optString("runnerUpAffiliateName"),
                            totalAttendance = p.optInt("totalAttendance", 0),
                            circuitRevenueMillions = p.optDouble("circuitRevenueMillions", 0.0),
                            awards = parseAwards(p.optJSONArray("awards"))
                        )
                    )
                }
            }

            MinorLeagueState(
                leagueName = root.optString("leagueName", "Apex G-Circuit"),
                affiliates = affiliates,
                currentWeekMatches = parseMatches(root.optJSONArray("currentWeekMatches")),
                playoffMatches = parseMatches(root.optJSONArray("playoffMatches")),
                playoffFieldSize = root.optInt("playoffFieldSize", 4),
                playoffChampionAffiliateId = root.optString("playoffChampionAffiliateId", "").ifBlank { null },
                playoffChampionName = root.optString("playoffChampionName", "").ifBlank { null },
                playoffRunnerUpName = root.optString("playoffRunnerUpName", "").ifBlank { null },
                playerStats = statsMap,
                weeklyAwards = weeklyAwards,
                annualAwards = parseAwards(root.optJSONArray("annualAwards")),
                pastSeasons = pastSeasons,
                manualParentBenchOptOutIds = optOutSet,
                lastSyncedParentTeamCount = root.optInt("lastSyncedParentTeamCount", affiliates.size)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveSeasonScheduleState(state: SeasonScheduleState) {
        fun planToJson(plan: SeasonSchedulePlan): JSONObject = JSONObject().apply {
            put("targetYear", plan.targetYear)
            put("regularSeasonWeeks", plan.regularSeasonWeeks)
            put("byeWeeksPerTeam", plan.byeWeeksPerTeam)
            put("overriddenAutoIntlByeSlots", JSONArray(plan.overriddenAutoIntlByeSlots.toList()))
            put("approvalStatus", plan.approvalStatus.name)
            put("lastVoteSummary", plan.lastVoteSummary)
            put("hasValidationErrors", plan.hasValidationErrors)
            val warningsArr = JSONArray()
            plan.conflictWarnings.forEach { warningsArr.put(it) }
            put("conflictWarnings", warningsArr)
            val slotsArr = JSONArray()
            plan.slots.forEach { s ->
                slotsArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("week", s.week)
                        put("homeTeamId", s.homeTeamId)
                        put("awayTeamId", s.awayTeamId)
                        put("holidayTentpole", s.holidayTentpole.name)
                        put("isMarqueeRivalry", s.isMarqueeRivalry)
                        put("rivalryTitle", s.rivalryTitle ?: "")
                        put("internationalVenueId", s.internationalVenueId ?: "")
                        put("internationalVenueLabel", s.internationalVenueLabel ?: "")
                        put("broadcastSlot", s.broadcastSlot.key)
                        put("restDays", s.restDays)
                        put("hypeBonus", s.hypeBonus)
                    }
                )
            }
            put("slots", slotsArr)
        }

        val root = JSONObject().apply {
            state.upcomingPlan?.let { put("upcomingPlan", planToJson(it)) }
            state.activeSeasonSchedule?.let { put("activeSeasonSchedule", planToJson(it)) }
            val pastArr = JSONArray()
            state.pastSeasonPlans.take(6).forEach { pastArr.put(planToJson(it)) }
            put("pastSeasonPlans", pastArr)
            put("flexEvaluatedWeeks", JSONArray(state.flexEvaluatedWeeks.toList()))
            put("pendingFlexInjuryTeamIds", JSONArray(state.pendingFlexInjuryTeamIds.toList()))
            put("pendingTvPayoutDeductionMillions", state.pendingTvPayoutDeductionMillions)
            state.activeFlexDemand?.let { d ->
                put(
                    "activeFlexDemand",
                    JSONObject().apply {
                        put("id", d.id)
                        put("seasonYear", d.seasonYear)
                        put("week", d.week)
                        put("regularSeasonWeeks", d.regularSeasonWeeks)
                        put("nationalSlotId", d.nationalSlotId)
                        put("nationalBroadcastSlot", d.nationalBroadcastSlot.key)
                        put("nationalHomeTeamId", d.nationalHomeTeamId)
                        put("nationalAwayTeamId", d.nationalAwayTeamId)
                        put("nationalMatchupTitle", d.nationalMatchupTitle)
                        put("nationalHomeRecord", d.nationalHomeRecord)
                        put("nationalAwayRecord", d.nationalAwayRecord)
                        put("nationalHypeScore", d.nationalHypeScore)
                        put("regionalSlotId", d.regionalSlotId)
                        put("regionalBroadcastSlot", d.regionalBroadcastSlot.key)
                        put("regionalHomeTeamId", d.regionalHomeTeamId)
                        put("regionalAwayTeamId", d.regionalAwayTeamId)
                        put("regionalMatchupTitle", d.regionalMatchupTitle)
                        put("regionalHomeRecord", d.regionalHomeRecord)
                        put("regionalAwayRecord", d.regionalAwayRecord)
                        put("regionalHypeScore", d.regionalHypeScore)
                        put("headline", d.headline)
                        put("description", d.description)
                    }
                )
            }
            val histArr = JSONArray()
            state.flexHistory.take(24).forEach { r ->
                histArr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("seasonYear", r.seasonYear)
                        put("week", r.week)
                        put("approved", r.approved)
                        put("swappedToSlot", r.swappedToSlot.key)
                        put("promotedMatchupTitle", r.promotedMatchupTitle)
                        put("demotedMatchupTitle", r.demotedMatchupTitle)
                        put("summary", r.summary)
                    }
                )
            }
            put("flexHistory", histArr)
        }
        settingsPrefs.edit { putString("season_schedule_state_json", root.toString()) }
    }

    fun loadSeasonScheduleState(): SeasonScheduleState? {
        val raw = settingsPrefs.getString("season_schedule_state_json", null) ?: return null
        return try {
            fun jsonToPlan(obj: JSONObject?): SeasonSchedulePlan? {
                if (obj == null) return null
                val slots = mutableListOf<ScheduledGameSlot>()
                val slotsArr = obj.optJSONArray("slots") ?: JSONArray()
                var anyExplicitSlot = false
                for (i in 0 until slotsArr.length()) {
                    val sObj = slotsArr.optJSONObject(i) ?: continue
                    val rivTitle = sObj.optString("rivalryTitle", "").ifBlank { null }
                    val intlId = sObj.optString("internationalVenueId", "").ifBlank { null }
                    val intlLabel = sObj.optString("internationalVenueLabel", "").ifBlank { null }
                    val rawBroadcastSlot = sObj.optString("broadcastSlot", "")
                    if (rawBroadcastSlot.isNotBlank()) anyExplicitSlot = true
                    slots.add(
                        ScheduledGameSlot(
                            id = sObj.optString("id"),
                            week = sObj.optInt("week", 1),
                            homeTeamId = sObj.optString("homeTeamId"),
                            awayTeamId = sObj.optString("awayTeamId"),
                            holidayTentpole = runCatching {
                                HolidayTentpole.valueOf(sObj.optString("holidayTentpole"))
                            }.getOrDefault(HolidayTentpole.NONE),
                            isMarqueeRivalry = sObj.optBoolean("isMarqueeRivalry", false),
                            rivalryTitle = rivTitle,
                            internationalVenueId = intlId,
                            internationalVenueLabel = intlLabel,
                            broadcastSlot = GameBroadcastSlot.fromKey(rawBroadcastSlot),
                            restDays = sObj.optInt("restDays", TravelFatigueMarketEngine.DEFAULT_NORMAL_REST_DAYS),
                            hypeBonus = sObj.optInt("hypeBonus", 0)
                        )
                    )
                }
                val normalizedSlots = if (!anyExplicitSlot && slots.isNotEmpty()) {
                    slots.groupBy { it.week }.values.flatMap { weekSlots ->
                        weekSlots.mapIndexed { idx, slot ->
                            val fallbackSlot = when {
                                idx == 0 -> GameBroadcastSlot.PRIME_TIME
                                idx == 1 && weekSlots.size >= 3 -> GameBroadcastSlot.STREAMING
                                else -> GameBroadcastSlot.REGIONAL
                            }
                            slot.copy(broadcastSlot = fallbackSlot)
                        }
                    }
                } else slots
                val warnings = mutableListOf<String>()
                val warnArr = obj.optJSONArray("conflictWarnings")
                if (warnArr != null) {
                    for (i in 0 until warnArr.length()) {
                        warnArr.optString(i)?.takeIf { it.isNotBlank() }?.let { warnings.add(it) }
                    }
                }
                val overriddenArr = obj.optJSONArray("overriddenAutoIntlByeSlots")
                val overriddenSet = mutableSetOf<String>()
                if (overriddenArr != null) {
                    for (i in 0 until overriddenArr.length()) {
                        overriddenArr.optString(i)?.takeIf { it.isNotBlank() }?.let { overriddenSet.add(it) }
                    }
                }
                return SeasonSchedulePlan(
                    targetYear = obj.optInt("targetYear", 2026),
                    regularSeasonWeeks = obj.optInt("regularSeasonWeeks", 14).coerceIn(14, 24),
                    slots = normalizedSlots,
                    approvalStatus = runCatching {
                        ScheduleApprovalStatus.valueOf(obj.optString("approvalStatus"))
                    }.getOrDefault(ScheduleApprovalStatus.DRAFT_IN_PROGRESS),
                    lastVoteSummary = obj.optString("lastVoteSummary", ""),
                    conflictWarnings = warnings,
                    hasValidationErrors = obj.optBoolean("hasValidationErrors", false),
                    byeWeeksPerTeam = obj.optInt("byeWeeksPerTeam", 0).coerceIn(0, 2),
                    overriddenAutoIntlByeSlots = overriddenSet
                )
            }

            val root = JSONObject(raw)
            val upcoming = jsonToPlan(root.optJSONObject("upcomingPlan"))
            val active = jsonToPlan(root.optJSONObject("activeSeasonSchedule"))
            val past = mutableListOf<SeasonSchedulePlan>()
            val pastArr = root.optJSONArray("pastSeasonPlans")
            if (pastArr != null) {
                for (i in 0 until pastArr.length()) {
                    jsonToPlan(pastArr.optJSONObject(i))?.let { past.add(it) }
                }
            }
            val evaluatedWeeks = mutableSetOf<String>()
            root.optJSONArray("flexEvaluatedWeeks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i)?.takeIf { it.isNotBlank() }?.let { evaluatedWeeks.add(it) }
                }
            }
            val pendingInjuryIds = mutableSetOf<String>()
            root.optJSONArray("pendingFlexInjuryTeamIds")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i)?.takeIf { it.isNotBlank() }?.let { pendingInjuryIds.add(it) }
                }
            }
            val activeDemand = root.optJSONObject("activeFlexDemand")?.let { d ->
                NetworkFlexDemand(
                    id = d.optString("id"),
                    seasonYear = d.optInt("seasonYear", 2026),
                    week = d.optInt("week", 1),
                    regularSeasonWeeks = d.optInt("regularSeasonWeeks", 14),
                    nationalSlotId = d.optString("nationalSlotId"),
                    nationalBroadcastSlot = GameBroadcastSlot.fromKey(d.optString("nationalBroadcastSlot")),
                    nationalHomeTeamId = d.optString("nationalHomeTeamId"),
                    nationalAwayTeamId = d.optString("nationalAwayTeamId"),
                    nationalMatchupTitle = d.optString("nationalMatchupTitle"),
                    nationalHomeRecord = d.optString("nationalHomeRecord"),
                    nationalAwayRecord = d.optString("nationalAwayRecord"),
                    nationalHypeScore = d.optInt("nationalHypeScore", 30),
                    regionalSlotId = d.optString("regionalSlotId"),
                    regionalBroadcastSlot = GameBroadcastSlot.fromKey(d.optString("regionalBroadcastSlot")),
                    regionalHomeTeamId = d.optString("regionalHomeTeamId"),
                    regionalAwayTeamId = d.optString("regionalAwayTeamId"),
                    regionalMatchupTitle = d.optString("regionalMatchupTitle"),
                    regionalHomeRecord = d.optString("regionalHomeRecord"),
                    regionalAwayRecord = d.optString("regionalAwayRecord"),
                    regionalHypeScore = d.optInt("regionalHypeScore", 80),
                    headline = d.optString("headline"),
                    description = d.optString("description")
                )
            }
            val flexHist = mutableListOf<NetworkFlexResolutionRecord>()
            root.optJSONArray("flexHistory")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val r = arr.optJSONObject(i) ?: continue
                    flexHist.add(
                        NetworkFlexResolutionRecord(
                            id = r.optString("id"),
                            seasonYear = r.optInt("seasonYear", 2026),
                            week = r.optInt("week", 1),
                            approved = r.optBoolean("approved", true),
                            swappedToSlot = GameBroadcastSlot.fromKey(r.optString("swappedToSlot")),
                            promotedMatchupTitle = r.optString("promotedMatchupTitle"),
                            demotedMatchupTitle = r.optString("demotedMatchupTitle"),
                            summary = r.optString("summary")
                        )
                    )
                }
            }
            SeasonScheduleState(
                upcomingPlan = upcoming,
                activeSeasonSchedule = active,
                pastSeasonPlans = past,
                activeFlexDemand = activeDemand,
                flexEvaluatedWeeks = evaluatedWeeks,
                pendingFlexInjuryTeamIds = pendingInjuryIds,
                pendingTvPayoutDeductionMillions = root.optLong("pendingTvPayoutDeductionMillions", 0L),
                flexHistory = flexHist
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveJobSecurityLegacyState(state: JobSecurityLegacyState) {
        fun reportToJson(r: StakeholderPillarReport): JSONObject = JSONObject().apply {
            put("pillar", r.pillar.name)
            put("score", r.score)
            put("statusLabel", r.statusLabel)
            put("headlineDriver", r.headlineDriver)
            put("positiveDrivers", JSONArray(r.positiveDrivers))
            put("riskDrivers", JSONArray(r.riskDrivers))
        }

        fun breakdownToJson(b: StakeholderScoreBreakdown): JSONObject = JSONObject().apply {
            put("ownersReport", reportToJson(b.ownersReport))
            put("playersReport", reportToJson(b.playersReport))
            put("fansReport", reportToJson(b.fansReport))
            put("mediaReport", reportToJson(b.mediaReport))
            put("compositeApprovalScore", b.compositeApprovalScore)
            put("projectedJobSecurityScore", b.projectedJobSecurityScore)
            put("activeRiskAlerts", JSONArray(b.activeRiskAlerts))
            put("backgroundPerkNote", b.backgroundPerkNote)
        }

        fun reviewToJson(rev: AnnualPerformanceReview): JSONObject = JSONObject().apply {
            put("id", rev.id)
            put("seasonYear", rev.seasonYear)
            put("ownersScore", rev.ownersScore)
            put("playersScore", rev.playersScore)
            put("fansScore", rev.fansScore)
            put("mediaScore", rev.mediaScore)
            put("compositeApprovalScore", rev.compositeApprovalScore)
            put("overallGrade", rev.overallGrade.name)
            put("jobSecurityBefore", rev.jobSecurityBefore)
            put("jobSecurityAfter", rev.jobSecurityAfter)
            put("jobSecurityDelta", rev.jobSecurityDelta)
            put("legacyPointsAwarded", rev.legacyPointsAwarded)
            put("legacyTotalAfter", rev.legacyTotalAfter)
            put("contractAction", rev.contractAction.name)
            put("leagueValuationSnapshotMillions", rev.leagueValuationSnapshotMillions)
            put("cashSnapshotMillions", rev.cashSnapshotMillions)
            put("fanbaseSnapshotMillions", rev.fanbaseSnapshotMillions)
            put("championTeamName", rev.championTeamName)
            put("strategicMandateNextYear", rev.strategicMandateNextYear)
            rev.commissionerResponseChosen?.let { put("commissionerResponseChosen", it.name) }
            put("isRatified", rev.isRatified)
            val verdictsArr = JSONArray()
            rev.verdicts.forEach { v ->
                verdictsArr.put(
                    JSONObject().apply {
                        put("pillar", v.pillar.name)
                        put("representativeName", v.representativeName)
                        put("representativeTitle", v.representativeTitle)
                        put("score", v.score)
                        put("gradeLetter", v.gradeLetter)
                        put("quote", v.quote)
                        put("keyFactors", JSONArray(v.keyFactors))
                    }
                )
            }
            put("verdicts", verdictsArr)
        }

        val root = JSONObject().apply {
            put("jobSecurityScore", state.jobSecurityScore)
            put("legacyPoints", state.legacyPoints)
            put("contractYearsRemaining", state.contractYearsRemaining)
            put("seasonsServed", state.seasonsServed)
            put("extensionsEarned", state.extensionsEarned)
            put("warningsIssued", state.warningsIssued)
            put("lastUpdateHeadline", state.lastUpdateHeadline)
            put("latestBreakdown", breakdownToJson(state.latestBreakdown))
            state.pendingAnnualReview?.let { put("pendingAnnualReview", reviewToJson(it)) }
            val histArr = JSONArray()
            state.reviewHistory.take(20).forEach { histArr.put(reviewToJson(it)) }
            put("reviewHistory", histArr)
            put("unlockedMilestonesCount", state.unlockedMilestonesCount)
            put("recordBroadcastAnnualMillions", state.recordBroadcastAnnualMillions)
            put("consecutiveLockoutFreeSeasons", state.consecutiveLockoutFreeSeasons)
            put("maxConsecutiveChampionStreak", state.maxConsecutiveChampionStreak)
            state.dynastyTeamName?.let { put("dynastyTeamName", it) }
            val msArr = JSONArray()
            state.milestones.forEach { m ->
                msArr.put(
                    JSONObject().apply {
                        put("id", m.id.name)
                        put("currentProgress", m.currentProgress)
                        put("isUnlocked", m.isUnlocked)
                        m.unlockedYear?.let { put("unlockedYear", it) }
                        put("progressNote", m.progressNote)
                    }
                )
            }
            put("milestones", msArr)
        }
        settingsPrefs.edit { putString("job_security_legacy_state_json", root.toString()) }
    }

    fun loadJobSecurityLegacyState(
        fallbackInput: CommissionerPerformanceInput? = null
    ): JobSecurityLegacyState? {
        val raw = settingsPrefs.getString("job_security_legacy_state_json", null) ?: return null
        return try {
            fun jsonArrayToStrings(arr: JSONArray?): List<String> {
                if (arr == null) return emptyList()
                return (0 until arr.length()).mapNotNull { i ->
                    arr.optString(i).takeIf { it.isNotBlank() }
                }
            }

            fun jsonToReport(obj: JSONObject?, defaultPillar: StakeholderPillar): StakeholderPillarReport? {
                if (obj == null) return null
                val pillar = runCatching { StakeholderPillar.valueOf(obj.optString("pillar")) }
                    .getOrDefault(defaultPillar)
                return StakeholderPillarReport(
                    pillar = pillar,
                    score = obj.optInt("score", 75).coerceIn(10, 99),
                    statusLabel = obj.optString("statusLabel", "Supportive"),
                    headlineDriver = obj.optString("headlineDriver", "Steady governance"),
                    positiveDrivers = jsonArrayToStrings(obj.optJSONArray("positiveDrivers")),
                    riskDrivers = jsonArrayToStrings(obj.optJSONArray("riskDrivers"))
                )
            }

            fun jsonToBreakdown(obj: JSONObject?): StakeholderScoreBreakdown? {
                if (obj == null) return null
                val owners = jsonToReport(obj.optJSONObject("ownersReport"), StakeholderPillar.OWNERS) ?: return null
                val players = jsonToReport(obj.optJSONObject("playersReport"), StakeholderPillar.PLAYERS) ?: return null
                val fans = jsonToReport(obj.optJSONObject("fansReport"), StakeholderPillar.FANS) ?: return null
                val media = jsonToReport(obj.optJSONObject("mediaReport"), StakeholderPillar.MEDIA) ?: return null
                return StakeholderScoreBreakdown(
                    ownersReport = owners,
                    playersReport = players,
                    fansReport = fans,
                    mediaReport = media,
                    compositeApprovalScore = obj.optInt("compositeApprovalScore", 75).coerceIn(10, 99),
                    projectedJobSecurityScore = obj.optInt("projectedJobSecurityScore", 75).coerceIn(10, 99),
                    activeRiskAlerts = jsonArrayToStrings(obj.optJSONArray("activeRiskAlerts")),
                    backgroundPerkNote = obj.optString("backgroundPerkNote", "")
                )
            }

            fun jsonToReview(obj: JSONObject?): AnnualPerformanceReview? {
                if (obj == null) return null
                val verdictsArr = obj.optJSONArray("verdicts") ?: JSONArray()
                val verdicts = (0 until verdictsArr.length()).mapNotNull { i ->
                    val vo = verdictsArr.optJSONObject(i) ?: return@mapNotNull null
                    val pillar = runCatching { StakeholderPillar.valueOf(vo.optString("pillar")) }
                        .getOrDefault(StakeholderPillar.OWNERS)
                    StakeholderReviewVerdict(
                        pillar = pillar,
                        representativeName = vo.optString("representativeName", "Board Committee"),
                        representativeTitle = vo.optString("representativeTitle", "Governor"),
                        score = vo.optInt("score", 75),
                        gradeLetter = vo.optString("gradeLetter", "B"),
                        quote = vo.optString("quote", ""),
                        keyFactors = jsonArrayToStrings(vo.optJSONArray("keyFactors"))
                    )
                }
                val respName = obj.optString("commissionerResponseChosen", "")
                val respChoice = if (respName.isNotBlank()) {
                    runCatching { ReviewResponseChoice.valueOf(respName) }.getOrNull()
                } else null
                return AnnualPerformanceReview(
                    id = obj.optString("id"),
                    seasonYear = obj.optInt("seasonYear", 2026),
                    ownersScore = obj.optInt("ownersScore", 75),
                    playersScore = obj.optInt("playersScore", 75),
                    fansScore = obj.optInt("fansScore", 75),
                    mediaScore = obj.optInt("mediaScore", 75),
                    compositeApprovalScore = obj.optInt("compositeApprovalScore", 75),
                    overallGrade = runCatching { PerformanceReviewGrade.valueOf(obj.optString("overallGrade")) }
                        .getOrDefault(PerformanceReviewGrade.B),
                    jobSecurityBefore = obj.optInt("jobSecurityBefore", 75),
                    jobSecurityAfter = obj.optInt("jobSecurityAfter", 75),
                    jobSecurityDelta = obj.optInt("jobSecurityDelta", 0),
                    legacyPointsAwarded = obj.optInt("legacyPointsAwarded", 50),
                    legacyTotalAfter = obj.optInt("legacyTotalAfter", 170),
                    contractAction = runCatching { CommissionerContractAction.valueOf(obj.optString("contractAction")) }
                        .getOrDefault(CommissionerContractAction.MANDATE_RENEWED),
                    leagueValuationSnapshotMillions = obj.optLong("leagueValuationSnapshotMillions", 420L),
                    cashSnapshotMillions = obj.optLong("cashSnapshotMillions", 95L),
                    fanbaseSnapshotMillions = obj.optDouble("fanbaseSnapshotMillions", 18.2),
                    championTeamName = obj.optString("championTeamName", "League Champion TBD"),
                    verdicts = verdicts,
                    strategicMandateNextYear = obj.optString("strategicMandateNextYear", ""),
                    commissionerResponseChosen = respChoice,
                    isRatified = obj.optBoolean("isRatified", false)
                )
            }

            val root = JSONObject(raw)
            val fallbackBreakdown = fallbackInput?.let { JobSecurityLegacyEngine.evaluateStakeholders(it) }
            val breakdown = jsonToBreakdown(root.optJSONObject("latestBreakdown"))
                ?: fallbackBreakdown
                ?: return null
            val pending = jsonToReview(root.optJSONObject("pendingAnnualReview"))
            val histArr = root.optJSONArray("reviewHistory") ?: JSONArray()
            val history = (0 until histArr.length()).mapNotNull { i ->
                jsonToReview(histArr.optJSONObject(i))
            }

            val msArr = root.optJSONArray("milestones") ?: JSONArray()
            val restoredMilestones = (0 until msArr.length()).mapNotNull { i ->
                val mo = msArr.optJSONObject(i) ?: return@mapNotNull null
                val mId = runCatching { LeagueLegacyMilestoneId.valueOf(mo.optString("id")) }.getOrNull()
                    ?: return@mapNotNull null
                LeagueLegacyMilestone(
                    id = mId,
                    currentProgress = mo.optInt("currentProgress", 0),
                    isUnlocked = mo.optBoolean("isUnlocked", false),
                    unlockedYear = if (mo.has("unlockedYear")) mo.optInt("unlockedYear") else null,
                    progressNote = mo.optString("progressNote", "")
                )
            }

            JobSecurityLegacyState(
                jobSecurityScore = root.optInt("jobSecurityScore", 78).coerceIn(10, 99),
                legacyPoints = root.optInt("legacyPoints", 120).coerceAtLeast(0),
                contractYearsRemaining = root.optInt("contractYearsRemaining", 3).coerceAtLeast(1),
                seasonsServed = root.optInt("seasonsServed", 0).coerceAtLeast(0),
                extensionsEarned = root.optInt("extensionsEarned", 0).coerceAtLeast(0),
                warningsIssued = root.optInt("warningsIssued", 0).coerceAtLeast(0),
                latestBreakdown = breakdown,
                pendingAnnualReview = pending,
                reviewHistory = history,
                lastUpdateHeadline = root.optString(
                    "lastUpdateHeadline",
                    "Board mandate restored from league ledger."
                ),
                milestones = restoredMilestones,
                unlockedMilestonesCount = root.optInt("unlockedMilestonesCount", restoredMilestones.count { it.isUnlocked }),
                recordBroadcastAnnualMillions = root.optLong("recordBroadcastAnnualMillions", 65L),
                consecutiveLockoutFreeSeasons = root.optInt("consecutiveLockoutFreeSeasons", 0),
                maxConsecutiveChampionStreak = root.optInt("maxConsecutiveChampionStreak", 0),
                dynastyTeamName = root.optString("dynastyTeamName", "").ifBlank { null }
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveRivalLeague(rivalLeague: RivalLeague) {
        val root = JSONObject().apply {
            put("isActive", rivalLeague.isActive)
            put("name", rivalLeague.name)
            put("capital", rivalLeague.capital)
            put("hype", rivalLeague.hype)
            put("poachedPlayersJson", serializeFreeAgents(rivalLeague.poachedPlayers))
            put("sportType", rivalLeague.sportType.name)
            put("blacklistedPlayerIds", JSONArray(rivalLeague.blacklistedPlayerIds.toList()))
            put("lastPoachedSeasonYear", rivalLeague.lastPoachedSeasonYear)
            put("totalPoachesCount", rivalLeague.totalPoachesCount)
            put("mergerAttemptsCount", rivalLeague.mergerAttemptsCount)
            put("seasonsSurvived", rivalLeague.seasonsSurvived)
            put("highHypeSeasonsCount", rivalLeague.highHypeSeasonsCount)
            put("permanentTvRevenueBoostMillions", rivalLeague.permanentTvRevenueBoostMillions)
            put("hasResolvedAbsorptionEvent", rivalLeague.hasResolvedAbsorptionEvent)
            put("absorbedTeamNames", JSONArray(rivalLeague.absorbedTeamNames))
            rivalLeague.lastMergerOutcomeType?.let { put("lastMergerOutcomeType", it.name) }
            put("dualCircuitTruceActive", rivalLeague.dualCircuitTruceActive)
            rivalLeague.activeAbsorptionNegotiation?.let { ev ->
                val candArr = JSONArray()
                ev.candidateTeams.forEach { c ->
                    candArr.put(JSONObject().apply {
                        put("id", c.id)
                        put("cityId", c.cityId)
                        put("cityName", c.cityName)
                        put("nickname", c.nickname)
                        put("colorHex", c.colorHex)
                        put("secondaryColorHex", c.secondaryColorHex)
                        put("rosterRating", c.rosterRating)
                        put("fanBaseMillions", c.fanBaseMillions)
                        put("marketPopulationMillions", c.marketPopulationMillions)
                        put("stadiumCapacity", c.stadiumCapacity)
                        put("arenaName", c.arenaName)
                        put("localSponsorRevenueMillions", c.localSponsorRevenueMillions)
                        put("annualBroadcastContributionMillions", c.annualBroadcastContributionMillions)
                        put("signatureStarName", c.signatureStarName)
                        put("isSelected", c.isSelected)
                    })
                }
                put("activeAbsorptionNegotiation", JSONObject().apply {
                    put("id", ev.id)
                    put("rivalLeagueName", ev.rivalLeagueName)
                    put("sportType", ev.sportType.name)
                    put("seasonYear", ev.seasonYear)
                    put("seasonsSurvived", ev.seasonsSurvived)
                    put("rivalHypeSnapshot", ev.rivalHypeSnapshot)
                    put("rivalCapitalSnapshot", ev.rivalCapitalSnapshot)
                    put("baseTvBoostMillions", ev.baseTvBoostMillions)
                    put("ownerApprovalHitPerTeam", ev.ownerApprovalHitPerTeam)
                    put("headline", ev.headline)
                    put("description", ev.description)
                    put("candidateTeams", candArr)
                })
            }
            rivalLeague.activeGenerationalPoachAttempt?.let { gp ->
                put("activeGenerationalPoachAttempt", JSONObject().apply {
                    put("id", gp.id)
                    put("prospectOrPlayerId", gp.prospectOrPlayerId)
                    put("playerName", gp.playerName)
                    put("position", gp.position)
                    put("archetype", gp.archetype)
                    put("overallRating", gp.overallRating)
                    put("age", gp.age)
                    put("mediaHype", gp.mediaHype)
                    put("window", gp.window.name)
                    put("seasonYear", gp.seasonYear)
                    gp.incumbentFranchiseId?.let { put("incumbentFranchiseId", it) }
                    gp.incumbentFranchiseName?.let { put("incumbentFranchiseName", it) }
                    put("rivalOfferMillions", gp.rivalOfferMillions)
                    put("counterCostMillions", gp.counterCostMillions)
                    put("headline", gp.headline)
                    put("description", gp.description)
                })
            }
            put("resolvedGenerationalPoachIds", JSONArray(rivalLeague.resolvedGenerationalPoachIds.toList()))
            val flightArr = JSONArray()
            rivalLeague.activeFlightRiskAlerts.forEach { fr ->
                flightArr.put(JSONObject().apply {
                    put("id", fr.id)
                    put("playerId", fr.playerId)
                    put("playerName", fr.playerName)
                    put("position", fr.position)
                    put("overallRating", fr.overallRating)
                    put("age", fr.age)
                    put("morale", fr.morale)
                    put("franchiseId", fr.franchiseId)
                    put("franchiseName", fr.franchiseName)
                    put("triggerSource", fr.triggerSource.name)
                    put("triggerSummary", fr.triggerSummary)
                    put("rivalOfferMillions", fr.rivalOfferMillions)
                    put("interventionCostMillions", fr.interventionCostMillions)
                    put("weeksUntilDefection", fr.weeksUntilDefection)
                    put("seasonYear", fr.seasonYear)
                    put("weekNumber", fr.weekNumber)
                })
            }
            put("activeFlightRiskAlerts", flightArr)
            put("lastOffseasonPoachSummary", rivalLeague.lastOffseasonPoachSummary)
            put("lastActionFeedback", rivalLeague.lastActionFeedback)
            put("historyLog", JSONArray(rivalLeague.historyLog.take(16)))
        }
        settingsPrefs.edit { putString("rival_league_state_json", root.toString()) }
    }

    fun loadRivalLeague(): RivalLeague? {
        val raw = settingsPrefs.getString("rival_league_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val sport = runCatching { SportType.valueOf(root.optString("sportType")) }
                .getOrDefault(SportType.BASKETBALL)
            val poachedJson = root.optString("poachedPlayersJson", "[]")
            val poachedPlayers = deserializeFreeAgents(poachedJson)
            val blacklistArr = root.optJSONArray("blacklistedPlayerIds") ?: JSONArray()
            val blacklisted = (0 until blacklistArr.length()).mapNotNull { i ->
                blacklistArr.optString(i).takeIf { it.isNotBlank() }
            }.toSet()
            val histArr = root.optJSONArray("historyLog") ?: JSONArray()
            val historyLog = (0 until histArr.length()).mapNotNull { i ->
                histArr.optString(i).takeIf { it.isNotBlank() }
            }
            val absorbedArr = root.optJSONArray("absorbedTeamNames") ?: JSONArray()
            val absorbedTeamNames = (0 until absorbedArr.length()).mapNotNull { i ->
                absorbedArr.optString(i).takeIf { it.isNotBlank() }
            }
            val negotiationObj = root.optJSONObject("activeAbsorptionNegotiation")
            val activeNegotiation = negotiationObj?.let { evObj ->
                val evSport = runCatching { SportType.valueOf(evObj.optString("sportType")) }
                    .getOrDefault(sport)
                val candArr = evObj.optJSONArray("candidateTeams") ?: JSONArray()
                val candidates = (0 until candArr.length()).mapNotNull { i ->
                    val c = candArr.optJSONObject(i) ?: return@mapNotNull null
                    RivalFranchiseCandidate(
                        id = c.optString("id"),
                        cityId = c.optString("cityId"),
                        cityName = c.optString("cityName"),
                        nickname = c.optString("nickname"),
                        colorHex = c.optLong("colorHex", 0xFFD97706L),
                        secondaryColorHex = c.optLong("secondaryColorHex", 0xFF1E293BL),
                        rosterRating = c.optInt("rosterRating", 82),
                        fanBaseMillions = c.optDouble("fanBaseMillions", 1.1),
                        marketPopulationMillions = c.optDouble("marketPopulationMillions", 2.4),
                        stadiumCapacity = c.optInt("stadiumCapacity", 20000),
                        arenaName = c.optString("arenaName", "Civic Pavilion"),
                        localSponsorRevenueMillions = c.optLong("localSponsorRevenueMillions", 18L),
                        annualBroadcastContributionMillions = c.optLong("annualBroadcastContributionMillions", 14L),
                        signatureStarName = c.optString("signatureStarName", "Franchise Ace"),
                        isSelected = c.optBoolean("isSelected", true)
                    )
                }
                if (candidates.isEmpty()) null else RivalAbsorptionNegotiationEvent(
                    id = evObj.optString("id"),
                    rivalLeagueName = evObj.optString("rivalLeagueName", RivalLeagueEngine.defaultNameForSport(evSport)),
                    sportType = evSport,
                    seasonYear = evObj.optInt("seasonYear", 2028),
                    seasonsSurvived = evObj.optInt("seasonsSurvived", 3),
                    rivalHypeSnapshot = evObj.optInt("rivalHypeSnapshot", 74),
                    rivalCapitalSnapshot = evObj.optLong("rivalCapitalSnapshot", 85L),
                    candidateTeams = candidates,
                    baseTvBoostMillions = evObj.optLong("baseTvBoostMillions", 26L),
                    ownerApprovalHitPerTeam = evObj.optInt("ownerApprovalHitPerTeam", 5),
                    headline = evObj.optString("headline"),
                    description = evObj.optString("description")
                )
            }
            RivalLeague(
                isActive = root.optBoolean("isActive", true),
                name = root.optString("name", RivalLeagueEngine.defaultNameForSport(sport)),
                capital = root.optLong("capital", 120L).coerceAtLeast(0L),
                hype = root.optInt("hype", 58).coerceIn(0, 100),
                poachedPlayers = poachedPlayers,
                sportType = sport,
                blacklistedPlayerIds = blacklisted,
                lastPoachedSeasonYear = root.optInt("lastPoachedSeasonYear", 0),
                totalPoachesCount = root.optInt("totalPoachesCount", poachedPlayers.size),
                mergerAttemptsCount = root.optInt("mergerAttemptsCount", 0),
                seasonsSurvived = root.optInt("seasonsSurvived", 0).coerceAtLeast(0),
                highHypeSeasonsCount = root.optInt("highHypeSeasonsCount", 0).coerceAtLeast(0),
                permanentTvRevenueBoostMillions = root.optLong("permanentTvRevenueBoostMillions", 0L).coerceAtLeast(0L),
                hasResolvedAbsorptionEvent = root.optBoolean("hasResolvedAbsorptionEvent", false),
                absorbedTeamNames = absorbedTeamNames,
                activeAbsorptionNegotiation = activeNegotiation,
                lastMergerOutcomeType = root.optString("lastMergerOutcomeType", "").takeIf { it.isNotBlank() }?.let { rawType ->
                    runCatching { HistoricalMergerOutcomeType.valueOf(rawType) }.getOrNull()
                },
                dualCircuitTruceActive = root.optBoolean("dualCircuitTruceActive", false),
                activeGenerationalPoachAttempt = root.optJSONObject("activeGenerationalPoachAttempt")?.let { gpObj ->
                    val win = runCatching {
                        GenerationalPoachWindow.valueOf(gpObj.optString("window"))
                    }.getOrDefault(GenerationalPoachWindow.PRE_ROOKIE_CONTRACT)
                    GenerationalRivalPoachAttempt(
                        id = gpObj.optString("id"),
                        prospectOrPlayerId = gpObj.optString("prospectOrPlayerId"),
                        playerName = gpObj.optString("playerName"),
                        position = gpObj.optString("position", "PG"),
                        archetype = gpObj.optString("archetype", "The Chosen One"),
                        overallRating = gpObj.optInt("overallRating", 88),
                        age = gpObj.optInt("age", 20),
                        mediaHype = gpObj.optInt("mediaHype", 90),
                        window = win,
                        seasonYear = gpObj.optInt("seasonYear", 2026),
                        incumbentFranchiseId = gpObj.optString("incumbentFranchiseId", "").takeIf { it.isNotBlank() },
                        incumbentFranchiseName = gpObj.optString("incumbentFranchiseName", "").takeIf { it.isNotBlank() },
                        rivalOfferMillions = gpObj.optLong("rivalOfferMillions", 34L),
                        counterCostMillions = gpObj.optLong("counterCostMillions", 16L),
                        headline = gpObj.optString("headline"),
                        description = gpObj.optString("description")
                    )
                },
                resolvedGenerationalPoachIds = (root.optJSONArray("resolvedGenerationalPoachIds") ?: JSONArray()).let { arr ->
                    (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }.toSet()
                },
                activeFlightRiskAlerts = (root.optJSONArray("activeFlightRiskAlerts") ?: JSONArray()).let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        val fr = arr.optJSONObject(i) ?: return@mapNotNull null
                        val src = runCatching {
                            FlightRiskTriggerSource.valueOf(fr.optString("triggerSource"))
                        }.getOrDefault(FlightRiskTriggerSource.FINE)
                        StarFlightRiskAlert(
                            id = fr.optString("id"),
                            playerId = fr.optString("playerId"),
                            playerName = fr.optString("playerName"),
                            position = fr.optString("position", "PG"),
                            overallRating = fr.optInt("overallRating", 84),
                            age = fr.optInt("age", 25),
                            morale = fr.optInt("morale", 35),
                            franchiseId = fr.optString("franchiseId"),
                            franchiseName = fr.optString("franchiseName"),
                            triggerSource = src,
                            triggerSummary = fr.optString("triggerSummary"),
                            rivalOfferMillions = fr.optLong("rivalOfferMillions", 28L),
                            interventionCostMillions = fr.optLong("interventionCostMillions", 8L),
                            weeksUntilDefection = fr.optInt("weeksUntilDefection", 1),
                            seasonYear = fr.optInt("seasonYear", 2026),
                            weekNumber = fr.optInt("weekNumber", 1)
                        )
                    }
                },
                lastOffseasonPoachSummary = root.optString("lastOffseasonPoachSummary", ""),
                lastActionFeedback = root.optString("lastActionFeedback", ""),
                historyLog = historyLog
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveStadiumDealState(state: StadiumDealState) {
        val root = JSONObject().apply {
            put("lastTickedSeasonYear", state.lastTickedSeasonYear)
            put("lastDecisionSummary", state.lastDecisionSummary)
            put("historyLog", JSONArray(state.historyLog.take(20)))
            state.activeUltimatum?.let { u ->
                put("activeUltimatum", ultimatumToJson(u))
            }
            val queueArr = JSONArray()
            state.pendingUltimatumQueue.forEach { queueArr.put(ultimatumToJson(it)) }
            put("pendingUltimatumQueue", queueArr)
            state.activeRelocationVote?.let { v ->
                put("activeRelocationVote", JSONObject().apply {
                    put("id", v.id)
                    put("ultimatumId", v.ultimatumId)
                    put("franchiseId", v.franchiseId)
                    put("franchiseName", v.franchiseName)
                    put("currentCityId", v.currentCityId)
                    put("currentCityName", v.currentCityName)
                    put("ownerName", v.ownerName)
                    put("ownershipGroupName", v.ownershipGroupName)
                    put("franchiseColorHex", v.franchiseColorHex)
                    put("seasonYear", v.seasonYear)
                    put("stadiumAge", v.stadiumAge)
                    put("stadiumCondition", v.stadiumCondition)
                    put("selectedCityId", v.selectedCityId)
                    val dealsArr = JSONArray()
                    v.cityDeals.forEach { d ->
                        dealsArr.put(JSONObject().apply {
                            put("cityId", d.cityId)
                            put("cityName", d.cityName)
                            put("region", d.region)
                            put("isInternational", d.isInternational)
                            put("populationMillions", d.populationMillions)
                            put("arenaName", d.arenaName)
                            put("newStadiumCapacity", d.newStadiumCapacity)
                            put("publicContributionPct", d.publicContributionPct)
                            put("newFacilityValueMillions", d.newFacilityValueMillions)
                            put("relocationFeeMillions", d.relocationFeeMillions)
                            put("projectedSponsorRevenueMillions", d.projectedSponsorRevenueMillions)
                            put("projectedFanBaseMillions", d.projectedFanBaseMillions)
                            put("dealPitch", d.dealPitch)
                        })
                    }
                    put("cityDeals", dealsArr)
                })
            }
            state.activeNamingRightsOffer?.let { o ->
                put("activeNamingRightsOffer", namingOfferSessionToJson(o))
            }
            val nrQueueArr = JSONArray()
            state.pendingNamingRightsQueue.forEach { nrQueueArr.put(namingOfferSessionToJson(it)) }
            put("pendingNamingRightsQueue", nrQueueArr)
            state.activeBankruptcyScandal?.let { s ->
                put("activeBankruptcyScandal", scandalEventToJson(s))
            }
            val scQueueArr = JSONArray()
            state.pendingBankruptcyScandalQueue.forEach { scQueueArr.put(scandalEventToJson(it)) }
            put("pendingBankruptcyScandalQueue", scQueueArr)
        }
        settingsPrefs.edit { putString("stadium_deal_state_json", root.toString()) }
    }

    fun loadStadiumDealState(): StadiumDealState? {
        val raw = settingsPrefs.getString("stadium_deal_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val activeUlt = root.optJSONObject("activeUltimatum")?.let { jsonToUltimatum(it) }
            val qArr = root.optJSONArray("pendingUltimatumQueue") ?: JSONArray()
            val queue = (0 until qArr.length()).mapNotNull { i ->
                qArr.optJSONObject(i)?.let { jsonToUltimatum(it) }
            }
            val voteObj = root.optJSONObject("activeRelocationVote")?.let { v ->
                val dArr = v.optJSONArray("cityDeals") ?: JSONArray()
                val deals = (0 until dArr.length()).mapNotNull { i ->
                    val d = dArr.optJSONObject(i) ?: return@mapNotNull null
                    RelocationDealOffer(
                        cityId = d.optString("cityId"),
                        cityName = d.optString("cityName"),
                        region = d.optString("region"),
                        isInternational = d.optBoolean("isInternational", false),
                        populationMillions = d.optDouble("populationMillions", 2.0),
                        arenaName = d.optString("arenaName", "Municipal Arena"),
                        newStadiumCapacity = d.optInt("newStadiumCapacity", 21000),
                        publicContributionPct = d.optInt("publicContributionPct", 75),
                        newFacilityValueMillions = d.optLong("newFacilityValueMillions", 420L),
                        relocationFeeMillions = d.optLong("relocationFeeMillions", 15L),
                        projectedSponsorRevenueMillions = d.optLong("projectedSponsorRevenueMillions", 32L),
                        projectedFanBaseMillions = d.optDouble("projectedFanBaseMillions", 2.0),
                        dealPitch = d.optString("dealPitch", "")
                    )
                }
                RelocationVoteState(
                    id = v.optString("id"),
                    ultimatumId = v.optString("ultimatumId"),
                    franchiseId = v.optString("franchiseId"),
                    franchiseName = v.optString("franchiseName"),
                    currentCityId = v.optString("currentCityId"),
                    currentCityName = v.optString("currentCityName"),
                    ownerName = v.optString("ownerName"),
                    ownershipGroupName = v.optString("ownershipGroupName"),
                    franchiseColorHex = v.optLong("franchiseColorHex", 0xFFF59E0BL),
                    seasonYear = v.optInt("seasonYear", 2026),
                    stadiumAge = v.optInt("stadiumAge", 26),
                    stadiumCondition = v.optInt("stadiumCondition", 46),
                    cityDeals = deals,
                    selectedCityId = v.optString("selectedCityId", deals.firstOrNull()?.cityId ?: "")
                )
            }
            val activeNamingOffer = root.optJSONObject("activeNamingRightsOffer")?.let { jsonToNamingOfferSession(it) }
            val nrQArr = root.optJSONArray("pendingNamingRightsQueue") ?: JSONArray()
            val namingQueue = (0 until nrQArr.length()).mapNotNull { i ->
                nrQArr.optJSONObject(i)?.let { jsonToNamingOfferSession(it) }
            }
            val activeScandal = root.optJSONObject("activeBankruptcyScandal")?.let { jsonToScandalEvent(it) }
            val scQArr = root.optJSONArray("pendingBankruptcyScandalQueue") ?: JSONArray()
            val scandalQueue = (0 until scQArr.length()).mapNotNull { i ->
                scQArr.optJSONObject(i)?.let { jsonToScandalEvent(it) }
            }
            val histArr = root.optJSONArray("historyLog") ?: JSONArray()
            val hist = (0 until histArr.length()).mapNotNull { i -> histArr.optString(i).takeIf { it.isNotBlank() } }
            StadiumDealState(
                activeUltimatum = activeUlt,
                pendingUltimatumQueue = queue,
                activeRelocationVote = voteObj,
                activeNamingRightsOffer = activeNamingOffer,
                pendingNamingRightsQueue = namingQueue,
                activeBankruptcyScandal = activeScandal,
                pendingBankruptcyScandalQueue = scandalQueue,
                lastTickedSeasonYear = root.optInt("lastTickedSeasonYear", 0),
                lastDecisionSummary = root.optString("lastDecisionSummary", "Monitoring municipal arena leases and stadium conditions across all franchises."),
                historyLog = hist
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun namingOfferSessionToJson(s: NamingRightsOfferSession): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("franchiseId", s.franchiseId)
        put("franchiseName", s.franchiseName)
        put("cityName", s.cityName)
        put("franchiseColorHex", s.franchiseColorHex)
        put("seasonYear", s.seasonYear)
        put("triggerReason", s.triggerReason.name)
        put("previousSponsorName", s.previousSponsorName ?: "")
        put("teamWins", s.teamWins)
        put("teamLosses", s.teamLosses)
        put("scandalPrDrain", s.scandalPrDrain)
        val offersArr = JSONArray()
        s.offers.forEach { o ->
            offersArr.put(JSONObject().apply {
                put("id", o.id)
                put("sponsorName", o.sponsorName)
                put("tier", o.tier)
                put("termYears", o.termYears)
                put("annualRevenueMillions", o.annualRevenueMillions)
                put("scandalRiskPct", o.scandalRiskPct)
                put("requiresWinningRecord", o.requiresWinningRecord)
                put("isEligible", o.isEligible)
                put("ineligibilityReason", o.ineligibilityReason ?: "")
                put("tagline", o.tagline)
                put("tierTitle", o.tierTitle)
                put("riskSummary", o.riskSummary)
            })
        }
        put("offers", offersArr)
    }

    private fun jsonToNamingOfferSession(obj: JSONObject): NamingRightsOfferSession {
        val reason = try {
            NamingRightsTriggerReason.valueOf(obj.optString("triggerReason", NamingRightsTriggerReason.NEW_STADIUM_BUILT.name))
        } catch (_: Exception) {
            NamingRightsTriggerReason.NEW_STADIUM_BUILT
        }
        val offersArr = obj.optJSONArray("offers") ?: JSONArray()
        val offers = (0 until offersArr.length()).mapNotNull { i ->
            val o = offersArr.optJSONObject(i) ?: return@mapNotNull null
            NamingRightsSponsorOffer(
                id = o.optString("id"),
                sponsorName = o.optString("sponsorName"),
                tier = o.optInt("tier", 1),
                termYears = o.optInt("termYears", 3),
                annualRevenueMillions = o.optLong("annualRevenueMillions", 5L),
                scandalRiskPct = o.optInt("scandalRiskPct", 0),
                requiresWinningRecord = o.optBoolean("requiresWinningRecord", false),
                isEligible = o.optBoolean("isEligible", true),
                ineligibilityReason = o.optString("ineligibilityReason", "").takeIf { it.isNotBlank() },
                tagline = o.optString("tagline", ""),
                tierTitle = o.optString("tierTitle", ""),
                riskSummary = o.optString("riskSummary", "")
            )
        }
        return NamingRightsOfferSession(
            id = obj.optString("id"),
            franchiseId = obj.optString("franchiseId"),
            franchiseName = obj.optString("franchiseName"),
            cityName = obj.optString("cityName"),
            franchiseColorHex = obj.optLong("franchiseColorHex", 0xFFF59E0BL),
            seasonYear = obj.optInt("seasonYear", 2026),
            triggerReason = reason,
            previousSponsorName = obj.optString("previousSponsorName", "").takeIf { it.isNotBlank() },
            teamWins = obj.optInt("teamWins", 0),
            teamLosses = obj.optInt("teamLosses", 0),
            offers = offers,
            scandalPrDrain = obj.optInt("scandalPrDrain", 0)
        )
    }

    private fun scandalEventToJson(e: SponsorBankruptcyScandalEvent): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("franchiseId", e.franchiseId)
        put("franchiseName", e.franchiseName)
        put("cityName", e.cityName)
        put("bankruptSponsorName", e.bankruptSponsorName)
        put("lostAnnualRevenueMillions", e.lostAnnualRevenueMillions)
        put("seasonYear", e.seasonYear)
        put("leaguePrDrain", e.leaguePrDrain)
        put("fanMoraleDrain", e.fanMoraleDrain)
        put("headline", e.headline)
        put("description", e.description)
    }

    private fun jsonToScandalEvent(obj: JSONObject): SponsorBankruptcyScandalEvent = SponsorBankruptcyScandalEvent(
        id = obj.optString("id"),
        franchiseId = obj.optString("franchiseId"),
        franchiseName = obj.optString("franchiseName"),
        cityName = obj.optString("cityName"),
        bankruptSponsorName = obj.optString("bankruptSponsorName"),
        lostAnnualRevenueMillions = obj.optLong("lostAnnualRevenueMillions", 20L),
        seasonYear = obj.optInt("seasonYear", 2026),
        leaguePrDrain = obj.optInt("leaguePrDrain", 9),
        fanMoraleDrain = obj.optInt("fanMoraleDrain", 4),
        headline = obj.optString("headline"),
        description = obj.optString("description")
    )

    private fun ultimatumToJson(u: StadiumUltimatumEvent): JSONObject = JSONObject().apply {
        put("id", u.id)
        put("franchiseId", u.franchiseId)
        put("franchiseName", u.franchiseName)
        put("cityName", u.cityName)
        put("ownerName", u.ownerName)
        put("ownershipGroupName", u.ownershipGroupName)
        put("franchiseColorHex", u.franchiseColorHex)
        put("stadiumAge", u.stadiumAge)
        put("stadiumCondition", u.stadiumCondition)
        put("stadiumCapacity", u.stadiumCapacity)
        put("seasonYear", u.seasonYear)
        put("subsidyCostMillions", u.subsidyCostMillions)
        put("headline", u.headline)
        put("description", u.description)
    }

    private fun jsonToUltimatum(o: JSONObject): StadiumUltimatumEvent = StadiumUltimatumEvent(
        id = o.optString("id"),
        franchiseId = o.optString("franchiseId"),
        franchiseName = o.optString("franchiseName"),
        cityName = o.optString("cityName"),
        ownerName = o.optString("ownerName"),
        ownershipGroupName = o.optString("ownershipGroupName"),
        franchiseColorHex = o.optLong("franchiseColorHex", 0xFFF59E0BL),
        stadiumAge = o.optInt("stadiumAge", 26),
        stadiumCondition = o.optInt("stadiumCondition", 46),
        stadiumCapacity = o.optInt("stadiumCapacity", 20000),
        seasonYear = o.optInt("seasonYear", 2026),
        subsidyCostMillions = o.optLong("subsidyCostMillions", 28L),
        headline = o.optString("headline"),
        description = o.optString("description")
    )

    fun saveFanSentimentState(state: FanSentimentState) {
        val root = JSONObject().apply {
            put("casualSentimentScore", state.casualSentimentScore)
            put("dieHardSentimentScore", state.dieHardSentimentScore)
            put("lastCasualDelta", state.lastCasualDelta)
            put("lastDieHardDelta", state.lastDieHardDelta)
            put("lastPulseNote", state.lastPulseNote)

            val socialArr = JSONArray()
            state.socialFeed.take(30).forEach { post ->
                socialArr.put(JSONObject().apply {
                    put("id", post.id)
                    put("handle", post.handle)
                    put("displayName", post.displayName)
                    put("segment", post.segment.name)
                    put("tone", post.tone.name)
                    put("body", post.body)
                    put("hashtags", JSONArray(post.hashtags))
                    put("likesCount", post.likesCount)
                    put("repostsCount", post.repostsCount)
                    put("timestampLabel", post.timestampLabel)
                    put("category", post.category.name)
                    put("sentimentDelta", post.sentimentDelta)
                })
            }
            put("socialFeed", socialArr)

            val radioArr = JSONArray()
            state.radioSegments.take(16).forEach { seg ->
                radioArr.put(JSONObject().apply {
                    put("id", seg.id)
                    put("showName", seg.showName)
                    put("hostNames", seg.hostNames)
                    put("callerName", seg.callerName)
                    put("callerCity", seg.callerCity)
                    put("callerSegment", seg.callerSegment.name)
                    put("segmentTitle", seg.segmentTitle)
                    put("hostTake", seg.hostTake)
                    put("callerQuote", seg.callerQuote)
                    put("casualApprovalPct", seg.casualApprovalPct)
                    put("dieHardApprovalPct", seg.dieHardApprovalPct)
                    put("heatednessScore", seg.heatednessScore)
                    put("tone", seg.tone.name)
                    put("timestampLabel", seg.timestampLabel)
                    put("category", seg.category.name)
                })
            }
            put("radioSegments", radioArr)

            val paperArr = JSONArray()
            state.newspaperHeadlines.take(16).forEach { item ->
                paperArr.put(JSONObject().apply {
                    put("id", item.id)
                    put("publicationName", item.publicationName)
                    put("sectionKicker", item.sectionKicker)
                    put("headline", item.headline)
                    put("subheadline", item.subheadline)
                    put("byline", item.byline)
                    put("leadParagraph", item.leadParagraph)
                    put("tone", item.tone.name)
                    put("timestampLabel", item.timestampLabel)
                    put("category", item.category.name)
                    put("relatedEntity", item.relatedEntity ?: "")
                })
            }
            put("newspaperHeadlines", paperArr)

            val recArr = JSONArray()
            state.decisionReactions.take(24).forEach { rec ->
                recArr.put(JSONObject().apply {
                    put("id", rec.id)
                    put("category", rec.category.name)
                    put("decisionTitle", rec.decisionTitle)
                    put("summary", rec.summary)
                    put("casualDelta", rec.casualDelta)
                    put("dieHardDelta", rec.dieHardDelta)
                    put("casualScoreAfter", rec.casualScoreAfter)
                    put("dieHardScoreAfter", rec.dieHardScoreAfter)
                    put("timestampLabel", rec.timestampLabel)
                })
            }
            put("decisionReactions", recArr)
        }
        settingsPrefs.edit { putString("fan_sentiment_state_json", root.toString()) }
    }

    fun loadFanSentimentState(): FanSentimentState? {
        val raw = settingsPrefs.getString("fan_sentiment_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val socialArr = root.optJSONArray("socialFeed") ?: JSONArray()
            val socialFeed = (0 until socialArr.length()).mapNotNull { i ->
                val o = socialArr.optJSONObject(i) ?: return@mapNotNull null
                val hashArr = o.optJSONArray("hashtags") ?: JSONArray()
                val hashtags = (0 until hashArr.length()).mapNotNull { j ->
                    hashArr.optString(j).takeIf { it.isNotBlank() }
                }
                SocialMediaPostItem(
                    id = o.optString("id"),
                    handle = o.optString("handle", "@LeagueFan"),
                    displayName = o.optString("displayName", "Fan"),
                    segment = runCatching { FanSegmentType.valueOf(o.optString("segment")) }.getOrDefault(FanSegmentType.CASUAL),
                    tone = runCatching { MediaReactionTone.valueOf(o.optString("tone")) }.getOrDefault(MediaReactionTone.ANALYTICAL),
                    body = o.optString("body"),
                    hashtags = hashtags,
                    likesCount = o.optInt("likesCount", 100),
                    repostsCount = o.optInt("repostsCount", 25),
                    timestampLabel = o.optString("timestampLabel", "S2026 • W1"),
                    category = runCatching { FanDecisionCategory.valueOf(o.optString("category")) }.getOrDefault(FanDecisionCategory.WEEKLY_SIM),
                    sentimentDelta = o.optInt("sentimentDelta", 0)
                )
            }
            val radioArr = root.optJSONArray("radioSegments") ?: JSONArray()
            val radioSegments = (0 until radioArr.length()).mapNotNull { i ->
                val o = radioArr.optJSONObject(i) ?: return@mapNotNull null
                SportsTalkRadioSegment(
                    id = o.optString("id"),
                    showName = o.optString("showName", "Sports Talk 104.3 FM"),
                    hostNames = o.optString("hostNames", "Marcus & Coach Ray"),
                    callerName = o.optString("callerName", "Caller"),
                    callerCity = o.optString("callerCity", "Metro"),
                    callerSegment = runCatching { FanSegmentType.valueOf(o.optString("callerSegment")) }.getOrDefault(FanSegmentType.DIE_HARD),
                    segmentTitle = o.optString("segmentTitle"),
                    hostTake = o.optString("hostTake"),
                    callerQuote = o.optString("callerQuote"),
                    casualApprovalPct = o.optInt("casualApprovalPct", 74),
                    dieHardApprovalPct = o.optInt("dieHardApprovalPct", 76),
                    heatednessScore = o.optInt("heatednessScore", 50),
                    tone = runCatching { MediaReactionTone.valueOf(o.optString("tone")) }.getOrDefault(MediaReactionTone.DEBATE),
                    timestampLabel = o.optString("timestampLabel", "S2026 • W1"),
                    category = runCatching { FanDecisionCategory.valueOf(o.optString("category")) }.getOrDefault(FanDecisionCategory.WEEKLY_SIM)
                )
            }
            val paperArr = root.optJSONArray("newspaperHeadlines") ?: JSONArray()
            val newspaperHeadlines = (0 until paperArr.length()).mapNotNull { i ->
                val o = paperArr.optJSONObject(i) ?: return@mapNotNull null
                NewspaperHeadlineItem(
                    id = o.optString("id"),
                    publicationName = o.optString("publicationName", "THE NATIONAL SPORTS CHRONICLE"),
                    sectionKicker = o.optString("sectionKicker", "FRONT PAGE"),
                    headline = o.optString("headline"),
                    subheadline = o.optString("subheadline"),
                    byline = o.optString("byline"),
                    leadParagraph = o.optString("leadParagraph"),
                    tone = runCatching { MediaReactionTone.valueOf(o.optString("tone")) }.getOrDefault(MediaReactionTone.ANALYTICAL),
                    timestampLabel = o.optString("timestampLabel", "S2026 • W1"),
                    category = runCatching { FanDecisionCategory.valueOf(o.optString("category")) }.getOrDefault(FanDecisionCategory.WEEKLY_SIM),
                    relatedEntity = o.optString("relatedEntity").takeIf { it.isNotBlank() }
                )
            }
            val recArr = root.optJSONArray("decisionReactions") ?: JSONArray()
            val decisionReactions = (0 until recArr.length()).mapNotNull { i ->
                val o = recArr.optJSONObject(i) ?: return@mapNotNull null
                FanDecisionReactionRecord(
                    id = o.optString("id"),
                    category = runCatching { FanDecisionCategory.valueOf(o.optString("category")) }.getOrDefault(FanDecisionCategory.WEEKLY_SIM),
                    decisionTitle = o.optString("decisionTitle"),
                    summary = o.optString("summary"),
                    casualDelta = o.optInt("casualDelta", 0),
                    dieHardDelta = o.optInt("dieHardDelta", 0),
                    casualScoreAfter = o.optInt("casualScoreAfter", 74),
                    dieHardScoreAfter = o.optInt("dieHardScoreAfter", 76),
                    timestampLabel = o.optString("timestampLabel", "S2026 • W1")
                )
            }

            FanSentimentState(
                casualSentimentScore = root.optInt("casualSentimentScore", 74).coerceIn(10, 100),
                dieHardSentimentScore = root.optInt("dieHardSentimentScore", 76).coerceIn(10, 100),
                lastCasualDelta = root.optInt("lastCasualDelta", 0),
                lastDieHardDelta = root.optInt("lastDieHardDelta", 0),
                socialFeed = socialFeed,
                radioSegments = radioSegments,
                newspaperHeadlines = newspaperHeadlines,
                decisionReactions = decisionReactions,
                lastPulseNote = root.optString("lastPulseNote", "Fan sentiment restored.")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveDashboardTrends(trends: List<DashboardTrendPoint>) {
        val arr = JSONArray()
        trends.takeLast(24).forEach { pt ->
            arr.put(JSONObject().apply {
                put("id", pt.id)
                put("periodLabel", pt.periodLabel)
                put("seasonYear", pt.seasonYear)
                put("weekNumber", pt.weekNumber)
                put("leagueValuationMillions", pt.leagueValuationMillions)
                put("cashReservesMillions", pt.cashReservesMillions)
                put("financialGrowthPct", pt.financialGrowthPct.toDouble())
                put("fanSentimentPct", pt.fanSentimentPct)
                put("avgMoralePct", pt.avgMoralePct)
                put("avgLoyaltyPct", pt.avgLoyaltyPct)
                put("totalFanbaseMillions", pt.totalFanbaseMillions)
                put("leagueRevenueMillions", pt.leagueRevenueMillions)
                put("tvBroadcastRating", pt.tvBroadcastRating)
                put("playerSatisfactionPct", pt.playerSatisfactionPct)
            })
        }
        settingsPrefs.edit { putString("dashboard_trends_json", arr.toString()) }
    }

    fun loadDashboardTrends(): List<DashboardTrendPoint> {
        val raw = settingsPrefs.getString("dashboard_trends_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                DashboardTrendPoint(
                    id = o.optString("id"),
                    periodLabel = o.optString("periodLabel", "W1"),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    leagueValuationMillions = o.optLong("leagueValuationMillions", 420L),
                    cashReservesMillions = o.optLong("cashReservesMillions", 95L),
                    financialGrowthPct = o.optDouble("financialGrowthPct", 0.0).toFloat(),
                    fanSentimentPct = o.optInt("fanSentimentPct", 75),
                    avgMoralePct = o.optInt("avgMoralePct", 75),
                    avgLoyaltyPct = o.optInt("avgLoyaltyPct", 75),
                    totalFanbaseMillions = o.optDouble("totalFanbaseMillions", 18.2),
                    leagueRevenueMillions = o.optLong("leagueRevenueMillions", 8L),
                    tvBroadcastRating = o.optDouble("tvBroadcastRating", 4.2),
                    playerSatisfactionPct = o.optInt("playerSatisfactionPct", 78)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    data class LaborCbaExtendedSnapshot(
        val cbaYearsRemaining: Int,
        val isLockoutActive: Boolean,
        val lockoutWeeksLost: Int,
        val lastLockoutSeasonYear: Int,
        val negotiatedRosterRule: RosterSizeRule,
        val mandatoryPrivateCharterFlights: Boolean,
        val maxBackToBackGamesLimit: Boolean,
        val independentConcussionProtocol: Boolean,
        val advancedHybridTurfMandate: Boolean,
        val postCareerTransitionFundMillions: Long,
        val fiveStarHotelSingleRooms: Boolean,
        val minPlayerSalaryK: Long,
        val playerHealthWelfareMillions: Long,
        val luxuryTaxThresholdMillions: Long = 102L,
        val rookieScaleMultiplierPct: Int = 100,
        val maxContractCapPct: Int = 30,
        val consecutiveLockoutSeasons: Int = 0,
        val lockoutStage: Int = 0
    )

    fun saveManagedFranchiseId(franchiseId: String?) {
        settingsPrefs.edit { putString("managed_franchise_id", franchiseId ?: "") }
    }

    fun loadManagedFranchiseId(): String? {
        return settingsPrefs.getString("managed_franchise_id", null)?.takeIf { it.isNotBlank() }
    }

    fun saveLaborCbaExtendedState(union: LaborUnionAgreement, lockoutStage: Int = 0) {
        val root = JSONObject().apply {
            put("cbaYearsRemaining", union.cbaYearsRemaining)
            put("isLockoutActive", union.isLockoutActive)
            put("lockoutWeeksLost", union.lockoutWeeksLost)
            put("lastLockoutSeasonYear", union.lastLockoutSeasonYear)
            put("consecutiveLockoutSeasons", union.consecutiveLockoutSeasons)
            put("lockoutStage", lockoutStage.coerceIn(0, 3))
            put("negotiatedRosterRule", union.negotiatedRosterRule.name)
            put("mandatoryPrivateCharterFlights", union.mandatoryPrivateCharterFlights)
            put("maxBackToBackGamesLimit", union.maxBackToBackGamesLimit)
            put("independentConcussionProtocol", union.independentConcussionProtocol)
            put("advancedHybridTurfMandate", union.advancedHybridTurfMandate)
            put("postCareerTransitionFundMillions", union.postCareerTransitionFundMillions)
            put("fiveStarHotelSingleRooms", union.fiveStarHotelSingleRooms)
            put("minPlayerSalaryK", union.minPlayerSalaryK)
            put("playerHealthWelfareMillions", union.playerHealthWelfareMillions)
            put("luxuryTaxThresholdMillions", union.luxuryTaxThresholdMillions)
            put("rookieScaleMultiplierPct", union.rookieScaleMultiplierPct)
            put("maxContractCapPct", union.maxContractCapPct)
        }
        settingsPrefs.edit { putString("labor_cba_extended_json", root.toString()) }
    }

    fun loadLaborCbaExtendedState(): LaborCbaExtendedSnapshot? {
        val raw = settingsPrefs.getString("labor_cba_extended_json", null) ?: return null
        return try {
            val o = JSONObject(raw)
            val isLockout = o.optBoolean("isLockoutActive", false)
            LaborCbaExtendedSnapshot(
                cbaYearsRemaining = o.optInt("cbaYearsRemaining", 5).coerceIn(0, 10),
                isLockoutActive = isLockout,
                lockoutWeeksLost = o.optInt("lockoutWeeksLost", 0).coerceAtLeast(0),
                lastLockoutSeasonYear = o.optInt("lastLockoutSeasonYear", 0),
                consecutiveLockoutSeasons = o.optInt("consecutiveLockoutSeasons", 0).coerceAtLeast(0),
                lockoutStage = o.optInt("lockoutStage", if (isLockout) 1 else 0).coerceIn(0, 3),
                negotiatedRosterRule = runCatching { RosterSizeRule.valueOf(o.optString("negotiatedRosterRule")) }
                    .getOrDefault(RosterSizeRule.STANDARD_15),
                mandatoryPrivateCharterFlights = o.optBoolean("mandatoryPrivateCharterFlights", true),
                maxBackToBackGamesLimit = o.optBoolean("maxBackToBackGamesLimit", true),
                independentConcussionProtocol = o.optBoolean("independentConcussionProtocol", true),
                advancedHybridTurfMandate = o.optBoolean("advancedHybridTurfMandate", false),
                postCareerTransitionFundMillions = o.optLong("postCareerTransitionFundMillions", 5L),
                fiveStarHotelSingleRooms = o.optBoolean("fiveStarHotelSingleRooms", true),
                minPlayerSalaryK = o.optLong("minPlayerSalaryK", 650L),
                playerHealthWelfareMillions = o.optLong("playerHealthWelfareMillions", 15L),
                luxuryTaxThresholdMillions = o.optLong("luxuryTaxThresholdMillions", 102L),
                rookieScaleMultiplierPct = o.optInt("rookieScaleMultiplierPct", 100),
                maxContractCapPct = o.optInt("maxContractCapPct", 30)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveBroadcastExclusivityState(
        contract: BroadcastContract,
        session: BroadcastBiddingSession
    ) {
        val root = JSONObject().apply {
            put("hasExclusivity", contract.hasExclusivity)
            put("exclusivityLostPenaltyPct", contract.exclusivityLostPenaltyPct)
            put("networkScope", contract.networkScope.name)
            put("reachMultiplier", contract.reachMultiplier)
            put("bonusPerPlayoffGameMillions", contract.bonusPerPlayoffGameMillions)
            put("biddingRound", session.biddingRound)
            put("exclusivityRoundsTotal", session.exclusivityRoundsTotal)
            put("exclusivityRoundsRemaining", session.exclusivityRoundsRemaining)
            put("exclusivityExpired", session.exclusivityExpired)
            put("lastPeriodicBidWeek", session.lastPeriodicBidWeek)
            put("periodicBidsReceivedCount", session.periodicBidsReceivedCount)
            put("lastEscalationSummary", session.lastEscalationSummary ?: "")
            put("selectedOfferId", session.selectedOfferId ?: "")
            put("isBiddingStopped", session.isBiddingStopped)
            put("biddingStoppedReason", session.biddingStoppedReason ?: "")
            put("focusedSlotType", session.focusedSlotType?.name ?: "")
            put("auctionLog", JSONArray(session.auctionLog.take(15)))
        }
        settingsPrefs.edit { putString("broadcast_exclusivity_json", root.toString()) }
    }

    fun applyLoadedBroadcastExclusivity(
        baseContract: BroadcastContract,
        bidders: List<NetworkBidder>,
        teamCount: Int,
        playerRevenueSharePct: Int,
        fanbaseMillions: Double,
        currentYear: Int
    ): Pair<BroadcastContract, BroadcastBiddingSession?> {
        val raw = settingsPrefs.getString("broadcast_exclusivity_json", null) ?: return baseContract to null
        return try {
            val o = JSONObject(raw)
            val restoredContract = baseContract.copy(
                hasExclusivity = o.optBoolean("hasExclusivity", true),
                exclusivityLostPenaltyPct = o.optInt("exclusivityLostPenaltyPct", 0),
                networkScope = runCatching { NetworkScope.valueOf(o.optString("networkScope")) }
                    .getOrDefault(baseContract.networkScope),
                reachMultiplier = o.optDouble("reachMultiplier", baseContract.reachMultiplier),
                bonusPerPlayoffGameMillions = o.optLong("bonusPerPlayoffGameMillions", baseContract.bonusPerPlayoffGameMillions)
            )
            var session = BroadcastBiddingEngine.createInitialSession(
                bidders = bidders,
                currentContract = restoredContract,
                teamCount = teamCount,
                playerRevenueSharePct = playerRevenueSharePct,
                currentFanbaseMillions = fanbaseMillions,
                currentYear = currentYear
            )
            val roundsRemaining = o.optInt("exclusivityRoundsRemaining", 3).coerceIn(0, 5)
            val expired = o.optBoolean("exclusivityExpired", false)
            if (expired) {
                session = BroadcastBiddingEngine.applyExclusivityExpiryPenalty(
                    session = session,
                    currentContract = restoredContract,
                    teamCount = teamCount,
                    playerRevenueSharePct = playerRevenueSharePct,
                    currentFanbaseMillions = fanbaseMillions,
                    currentYear = currentYear
                )
            }
            val logArr = o.optJSONArray("auctionLog") ?: JSONArray()
            val logs = (0 until logArr.length()).mapNotNull { idx -> logArr.optString(idx).takeIf { it.isNotBlank() } }
            val focusedSlot = o.optString("focusedSlotType").takeIf { it.isNotBlank() }?.let { rawSlot ->
                runCatching { BroadcastDealSlotType.valueOf(rawSlot) }.getOrNull()
            }
            val restoredSession = session.copy(
                biddingRound = o.optInt("biddingRound", 1).coerceAtLeast(1),
                exclusivityRoundsTotal = o.optInt("exclusivityRoundsTotal", 3).coerceAtLeast(1),
                exclusivityRoundsRemaining = roundsRemaining,
                exclusivityExpired = expired,
                lastPeriodicBidWeek = o.optInt("lastPeriodicBidWeek", 0),
                periodicBidsReceivedCount = o.optInt("periodicBidsReceivedCount", 0),
                lastEscalationSummary = o.optString("lastEscalationSummary").takeIf { it.isNotBlank() },
                selectedOfferId = o.optString("selectedOfferId").takeIf { it.isNotBlank() } ?: session.selectedOfferId,
                isBiddingStopped = o.optBoolean("isBiddingStopped", false),
                biddingStoppedReason = o.optString("biddingStoppedReason").takeIf { it.isNotBlank() },
                focusedSlotType = focusedSlot,
                auctionLog = logs.ifEmpty { session.auctionLog }
            )
            restoredContract to restoredSession
        } catch (_: Exception) {
            baseContract to null
        }
    }

    fun saveLeagueSponsorsState(state: LeagueSponsorsState) {
        val root = JSONObject().apply {
            put("lastSummary", state.lastSummary)
            state.apparel?.let { put("apparel", leagueSponsorContractToJson(it)) }
            state.beverage?.let { put("beverage", leagueSponsorContractToJson(it)) }
            state.tech?.let { put("tech", leagueSponsorContractToJson(it)) }
            state.betting?.let { put("betting", leagueSponsorContractToJson(it)) }
            state.activeUltimatum?.let { put("activeUltimatum", sponsorUltimatumToJson(it)) }
            val qArr = JSONArray()
            state.pendingUltimatumQueue.forEach { qArr.put(sponsorUltimatumToJson(it)) }
            put("pendingUltimatumQueue", qArr)
            val voteArr = JSONArray()
            state.pendingOffseasonRuleVotes.forEach { voteArr.put(offseasonRuleVoteToJson(it)) }
            put("pendingOffseasonRuleVotes", voteArr)
            state.activeBreachWarning?.let { put("activeBreachWarning", sponsorBreachWarningToJson(it)) }
            val breachHistArr = JSONArray()
            state.breachWarningHistory.forEach { breachHistArr.put(sponsorBreachWarningToJson(it)) }
            put("breachWarningHistory", breachHistArr)
            put("expiredSlotNotices", JSONArray(state.expiredSlotNotices))
            state.activeLeagueScandal?.let { put("activeLeagueScandal", leagueScandalToJson(it)) }
            val scHistArr = JSONArray()
            state.scandalHistory.forEach { scHistArr.put(leagueScandalToJson(it)) }
            put("scandalHistory", scHistArr)
        }
        settingsPrefs.edit { putString("league_sponsors_state_json", root.toString()) }
    }

    fun loadLeagueSponsorsState(): LeagueSponsorsState? {
        val raw = settingsPrefs.getString("league_sponsors_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val qArr = root.optJSONArray("pendingUltimatumQueue") ?: JSONArray()
            val queue = (0 until qArr.length()).mapNotNull { i ->
                qArr.optJSONObject(i)?.let { jsonToSponsorUltimatum(it) }
            }
            val voteArr = root.optJSONArray("pendingOffseasonRuleVotes") ?: JSONArray()
            val votes = (0 until voteArr.length()).mapNotNull { i ->
                voteArr.optJSONObject(i)?.let { jsonToOffseasonRuleVote(it) }
            }
            val breachHistArr = root.optJSONArray("breachWarningHistory") ?: JSONArray()
            val breachHist = (0 until breachHistArr.length()).mapNotNull { i ->
                breachHistArr.optJSONObject(i)?.let { jsonToSponsorBreachWarning(it) }
            }
            val expArr = root.optJSONArray("expiredSlotNotices") ?: JSONArray()
            val exp = (0 until expArr.length()).mapNotNull { i -> expArr.optString(i).takeIf { it.isNotBlank() } }
            val scHistArr = root.optJSONArray("scandalHistory") ?: JSONArray()
            val scHist = (0 until scHistArr.length()).mapNotNull { i ->
                scHistArr.optJSONObject(i)?.let { jsonToLeagueScandal(it) }
            }
            LeagueSponsorsState(
                apparel = root.optJSONObject("apparel")?.let { jsonToLeagueSponsorContract(it, LeagueSponsorSlotType.APPAREL) },
                beverage = root.optJSONObject("beverage")?.let { jsonToLeagueSponsorContract(it, LeagueSponsorSlotType.BEVERAGE) },
                tech = root.optJSONObject("tech")?.let { jsonToLeagueSponsorContract(it, LeagueSponsorSlotType.TECH) },
                betting = root.optJSONObject("betting")?.let { jsonToLeagueSponsorContract(it, LeagueSponsorSlotType.BETTING) },
                activeUltimatum = root.optJSONObject("activeUltimatum")?.let { jsonToSponsorUltimatum(it) },
                pendingUltimatumQueue = queue,
                pendingOffseasonRuleVotes = votes,
                activeBreachWarning = root.optJSONObject("activeBreachWarning")?.let { jsonToSponsorBreachWarning(it) },
                breachWarningHistory = breachHist,
                expiredSlotNotices = exp,
                activeLeagueScandal = root.optJSONObject("activeLeagueScandal")?.let { jsonToLeagueScandal(it) },
                scandalHistory = scHist,
                lastSummary = root.optString("lastSummary", "4 official league sponsor slots.")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun leagueSponsorContractToJson(c: LeagueSponsorContract): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("slotType", c.slotType.name)
        put("name", c.name)
        put("payout", c.payout)
        put("yearsLeft", c.yearsLeft)
        put("perkType", c.perkType.name)
        put("scandalSensitivity", c.scandalSensitivity.name)
        put("tagline", c.tagline)
        put("stabilityScore", c.stabilityScore)
        put("hasMoralityWarning", c.hasMoralityWarning)
        c.moralityWarningReason?.let { put("moralityWarningReason", it) }
        put("upfrontBonusMillions", c.upfrontBonusMillions)
        put("reputationImpact", c.reputationImpact)
        put("appliedTacticsSummary", c.appliedTacticsSummary)
        c.ruleDemand?.let { d ->
            put(
                "ruleDemand",
                JSONObject().apply {
                    put("ruleId", d.ruleId)
                    put("ruleName", d.ruleName)
                    put("bonusPayout", d.bonusPayout)
                    put("fanPenalty", d.fanPenalty)
                    put("unionPenalty", d.unionPenalty)
                    put("summary", d.summary)
                    put("status", d.status.name)
                }
            )
        }
    }

    private fun jsonToLeagueSponsorContract(obj: JSONObject, fallbackSlot: LeagueSponsorSlotType): LeagueSponsorContract {
        val demandObj = obj.optJSONObject("ruleDemand")
        val demand = demandObj?.let { d ->
            SponsorRuleDemand(
                ruleId = d.optString("ruleId"),
                ruleName = d.optString("ruleName"),
                bonusPayout = d.optLong("bonusPayout", 0L),
                fanPenalty = d.optInt("fanPenalty", 0),
                unionPenalty = d.optInt("unionPenalty", 0),
                summary = d.optString("summary", ""),
                status = runCatching { SponsorRuleDemandStatus.valueOf(d.optString("status")) }
                    .getOrDefault(SponsorRuleDemandStatus.QUEUED_FOR_OFFSEASON)
            )
        }
        return LeagueSponsorContract(
            id = obj.optString("id"),
            slotType = runCatching { LeagueSponsorSlotType.valueOf(obj.optString("slotType")) }
                .getOrDefault(fallbackSlot),
            name = obj.optString("name"),
            payout = obj.optLong("payout", 10L),
            yearsLeft = obj.optInt("yearsLeft", 2),
            perkType = runCatching { LeagueSponsorPerkType.valueOf(obj.optString("perkType")) }
                .getOrDefault(LeagueSponsorPerkType.COMMERCIAL_REACH),
            scandalSensitivity = runCatching { SponsorScandalSensitivity.valueOf(obj.optString("scandalSensitivity")) }
                .getOrDefault(SponsorScandalSensitivity.MODERATE),
            tagline = obj.optString("tagline", ""),
            ruleDemand = demand,
            stabilityScore = obj.optInt("stabilityScore", 100).coerceIn(0, 100),
            hasMoralityWarning = obj.optBoolean("hasMoralityWarning", false),
            moralityWarningReason = obj.optString("moralityWarningReason").takeIf { it.isNotBlank() },
            upfrontBonusMillions = obj.optLong("upfrontBonusMillions", 0L),
            reputationImpact = obj.optInt("reputationImpact", 0),
            appliedTacticsSummary = obj.optString("appliedTacticsSummary", "")
        )
    }

    private fun offseasonRuleVoteToJson(v: OffseasonSponsorRuleVoteItem): JSONObject = JSONObject().apply {
        put("ruleId", v.ruleId)
        put("ruleName", v.ruleName)
        put("bonusPayout", v.bonusPayout)
        put("fanPenalty", v.fanPenalty)
        put("unionPenalty", v.unionPenalty)
        put("summary", v.summary)
        put("slotType", v.slotType.name)
        put("sponsorName", v.sponsorName)
        put("targetOffseasonYear", v.targetOffseasonYear)
    }

    private fun jsonToOffseasonRuleVote(obj: JSONObject): OffseasonSponsorRuleVoteItem = OffseasonSponsorRuleVoteItem(
        ruleId = obj.optString("ruleId"),
        ruleName = obj.optString("ruleName"),
        bonusPayout = obj.optLong("bonusPayout", 0L),
        fanPenalty = obj.optInt("fanPenalty", 0),
        unionPenalty = obj.optInt("unionPenalty", 0),
        summary = obj.optString("summary", ""),
        slotType = runCatching { LeagueSponsorSlotType.valueOf(obj.optString("slotType")) }
            .getOrDefault(LeagueSponsorSlotType.APPAREL),
        sponsorName = obj.optString("sponsorName", ""),
        targetOffseasonYear = obj.optInt("targetOffseasonYear", 2026)
    )

    private fun sponsorBreachWarningToJson(w: SponsorBreachWarning): JSONObject = JSONObject().apply {
        put("id", w.id)
        put("slotType", w.slotType.name)
        put("sponsorName", w.sponsorName)
        put("ruleId", w.ruleId)
        put("ruleName", w.ruleName)
        put("breachReason", w.breachReason)
        put("originalPayoutMillions", w.originalPayoutMillions)
        put("reducedPayoutMillions", w.reducedPayoutMillions)
        put("forfeitedBonusMillions", w.forfeitedBonusMillions)
        put("title", w.title)
        put("message", w.message)
        put("seasonYear", w.seasonYear)
        put("weekNumber", w.weekNumber)
    }

    private fun jsonToSponsorBreachWarning(obj: JSONObject): SponsorBreachWarning = SponsorBreachWarning(
        id = obj.optString("id"),
        slotType = runCatching { LeagueSponsorSlotType.valueOf(obj.optString("slotType")) }
            .getOrDefault(LeagueSponsorSlotType.APPAREL),
        sponsorName = obj.optString("sponsorName", ""),
        ruleId = obj.optString("ruleId", ""),
        ruleName = obj.optString("ruleName", ""),
        breachReason = obj.optString("breachReason", ""),
        originalPayoutMillions = obj.optLong("originalPayoutMillions", 20L),
        reducedPayoutMillions = obj.optLong("reducedPayoutMillions", 10L),
        forfeitedBonusMillions = obj.optLong("forfeitedBonusMillions", 0L),
        title = obj.optString("title", "Sponsor Breach Warning"),
        message = obj.optString("message", ""),
        seasonYear = obj.optInt("seasonYear", 2026),
        weekNumber = obj.optInt("weekNumber", 1)
    )

    private fun sponsorUltimatumToJson(u: SponsorUltimatumEvent): JSONObject = JSONObject().apply {
        put("id", u.id)
        put("slotType", u.slotType.name)
        put("sponsorName", u.sponsorName)
        put("sponsorPayoutMillions", u.sponsorPayoutMillions)
        put("scandalSensitivity", u.scandalSensitivity.name)
        put("scandalSourceTitle", u.scandalSourceTitle)
        put("scandalSummary", u.scandalSummary)
        put("relatedIncidentId", u.relatedIncidentId ?: "")
        put("relatedPlayerName", u.relatedPlayerName ?: "")
        put("relatedFranchiseId", u.relatedFranchiseId ?: "")
        put("relatedFranchiseName", u.relatedFranchiseName ?: "")
        put("requiredMaxSuspensionGames", u.requiredMaxSuspensionGames)
        put("requiredMaxFineThousands", u.requiredMaxFineThousands)
        put("seasonYear", u.seasonYear)
        put("weekNumber", u.weekNumber)
    }

    private fun jsonToSponsorUltimatum(obj: JSONObject): SponsorUltimatumEvent = SponsorUltimatumEvent(
        id = obj.optString("id"),
        slotType = runCatching { LeagueSponsorSlotType.valueOf(obj.optString("slotType")) }
            .getOrDefault(LeagueSponsorSlotType.APPAREL),
        sponsorName = obj.optString("sponsorName"),
        sponsorPayoutMillions = obj.optLong("sponsorPayoutMillions", 20L),
        scandalSensitivity = runCatching { SponsorScandalSensitivity.valueOf(obj.optString("scandalSensitivity")) }
            .getOrDefault(SponsorScandalSensitivity.HIGH),
        scandalSourceTitle = obj.optString("scandalSourceTitle"),
        scandalSummary = obj.optString("scandalSummary"),
        relatedIncidentId = obj.optString("relatedIncidentId").takeIf { it.isNotBlank() },
        relatedPlayerName = obj.optString("relatedPlayerName").takeIf { it.isNotBlank() },
        relatedFranchiseId = obj.optString("relatedFranchiseId").takeIf { it.isNotBlank() },
        relatedFranchiseName = obj.optString("relatedFranchiseName").takeIf { it.isNotBlank() },
        requiredMaxSuspensionGames = obj.optInt("requiredMaxSuspensionGames", 10),
        requiredMaxFineThousands = obj.optInt("requiredMaxFineThousands", 250),
        seasonYear = obj.optInt("seasonYear", 2026),
        weekNumber = obj.optInt("weekNumber", 1)
    )

    private fun leagueScandalToJson(s: LeagueScandalIncident): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("title", s.title)
        put("summary", s.summary)
        put("severity", s.severity.name)
        put("affectedSlots", JSONArray(s.affectedSlots.map { it.name }))
        put("affectedSponsorNames", JSONArray(s.affectedSponsorNames))
        put("stabilityDropApplied", s.stabilityDropApplied)
        put("weeksUntilPenalty", s.weeksUntilPenalty)
        put("seasonYear", s.seasonYear)
        put("weekNumber", s.weekNumber)
        put("implicatedFranchiseName", s.implicatedFranchiseName ?: "")
        put("isResolved", s.isResolved)
        put("penaltyApplied", s.penaltyApplied)
        put("resolutionSummary", s.resolutionSummary ?: "")
    }

    private fun jsonToLeagueScandal(obj: JSONObject): LeagueScandalIncident {
        val slotsArr = obj.optJSONArray("affectedSlots") ?: JSONArray()
        val slots = (0 until slotsArr.length()).mapNotNull { idx ->
            runCatching { LeagueSponsorSlotType.valueOf(slotsArr.optString(idx)) }.getOrNull()
        }
        val namesArr = obj.optJSONArray("affectedSponsorNames") ?: JSONArray()
        val names = (0 until namesArr.length()).mapNotNull { idx ->
            namesArr.optString(idx).takeIf { it.isNotBlank() }
        }
        return LeagueScandalIncident(
            id = obj.optString("id"),
            title = obj.optString("title"),
            summary = obj.optString("summary"),
            severity = runCatching { LeagueScandalSeverity.valueOf(obj.optString("severity")) }
                .getOrDefault(LeagueScandalSeverity.MODERATE),
            affectedSlots = slots,
            affectedSponsorNames = names,
            stabilityDropApplied = obj.optInt("stabilityDropApplied", 0),
            weeksUntilPenalty = obj.optInt("weeksUntilPenalty", 2),
            seasonYear = obj.optInt("seasonYear", 2026),
            weekNumber = obj.optInt("weekNumber", 1),
            implicatedFranchiseName = obj.optString("implicatedFranchiseName").takeIf { it.isNotBlank() },
            isResolved = obj.optBoolean("isResolved", false),
            penaltyApplied = obj.optBoolean("penaltyApplied", false),
            resolutionSummary = obj.optString("resolutionSummary").takeIf { it.isNotBlank() }
        )
    }

    fun savePrDamageControlState(state: PrDamageControlState) {
        val root = JSONObject().apply {
            put("totalTurnsElapsed", state.totalTurnsElapsed)
            put("ticketConcessionCapActiveThisSeason", state.ticketConcessionCapActiveThisSeason)
            put("emergencyApologyUsedThisSeason", state.emergencyApologyUsedThisSeason)
            put("sponsorRulesBlockedUntilYear", state.sponsorRulesBlockedUntilYear)
            put("lastActionNote", state.lastActionNote)
            val trackersObj = JSONObject()
            state.actionTrackers.forEach { (type, tr) ->
                trackersObj.put(
                    type.name,
                    JSONObject().apply {
                        put("cooldownTurnsRemaining", tr.cooldownTurnsRemaining)
                        put("diminishingReturnsTurnsRemaining", tr.diminishingReturnsTurnsRemaining)
                        put("usesWithinWindow", tr.usesWithinWindow)
                        put("lastUsedTurn", tr.lastUsedTurn ?: -1)
                        put("totalUsesAllTime", tr.totalUsesAllTime)
                    }
                )
            }
            put("actionTrackers", trackersObj)
            val histArr = JSONArray()
            state.actionHistory.forEach { entry ->
                histArr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("actionType", entry.actionType.name)
                        put("seasonYear", entry.seasonYear)
                        put("weekNumber", entry.weekNumber)
                        put("turnNumber", entry.turnNumber)
                        put("sentimentGainApplied", entry.sentimentGainApplied)
                        put("wasDiminished", entry.wasDiminished)
                        put("summary", entry.summary)
                    }
                )
            }
            put("actionHistory", histArr)
        }
        settingsPrefs.edit { putString("pr_damage_control_json", root.toString()) }
    }

    fun loadPrDamageControlState(): PrDamageControlState? {
        val raw = settingsPrefs.getString("pr_damage_control_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val trackersObj = root.optJSONObject("actionTrackers")
            val trackers = PrDamageActionType.entries.associateWith { type ->
                val tObj = trackersObj?.optJSONObject(type.name)
                if (tObj != null) {
                    val lastTurn = tObj.optInt("lastUsedTurn", -1)
                    PrActionTracking(
                        actionType = type,
                        cooldownTurnsRemaining = tObj.optInt("cooldownTurnsRemaining", 0),
                        diminishingReturnsTurnsRemaining = tObj.optInt("diminishingReturnsTurnsRemaining", 0),
                        usesWithinWindow = tObj.optInt("usesWithinWindow", 0),
                        lastUsedTurn = if (lastTurn >= 0) lastTurn else null,
                        totalUsesAllTime = tObj.optInt("totalUsesAllTime", 0)
                    )
                } else {
                    PrActionTracking(actionType = type)
                }
            }
            val histArr = root.optJSONArray("actionHistory") ?: JSONArray()
            val history = (0 until histArr.length()).mapNotNull { idx ->
                val o = histArr.optJSONObject(idx) ?: return@mapNotNull null
                val actType = runCatching { PrDamageActionType.valueOf(o.optString("actionType")) }.getOrNull()
                    ?: return@mapNotNull null
                PrActionLogEntry(
                    id = o.optString("id"),
                    actionType = actType,
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    turnNumber = o.optInt("turnNumber", 1),
                    sentimentGainApplied = o.optInt("sentimentGainApplied", actType.baseFanSentimentGain),
                    wasDiminished = o.optBoolean("wasDiminished", false),
                    summary = o.optString("summary", "")
                )
            }
            PrDamageControlState(
                totalTurnsElapsed = root.optInt("totalTurnsElapsed", 1).coerceAtLeast(1),
                actionTrackers = trackers,
                ticketConcessionCapActiveThisSeason = root.optBoolean("ticketConcessionCapActiveThisSeason", false),
                emergencyApologyUsedThisSeason = root.optBoolean("emergencyApologyUsedThisSeason", false),
                sponsorRulesBlockedUntilYear = root.optInt("sponsorRulesBlockedUntilYear", 0),
                actionHistory = history,
                lastActionNote = root.optString(
                    "lastActionNote",
                    "PR Damage Control ready — intervene quickly when scandals threaten Fan Sentiment or sponsors."
                )
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveBroadcastDealsState(state: BroadcastDealsState) {
        val root = JSONObject().apply {
            state.flagshipNetwork?.let { put("flagshipNetwork", broadcastSlotDealToJson(it)) }
            state.cablePackage?.let { put("cablePackage", broadcastSlotDealToJson(it)) }
            state.streamingExclusive?.let { put("streamingExclusive", broadcastSlotDealToJson(it)) }
            put("expiredSlotQueue", JSONArray(state.expiredSlotQueue.map { it.name }))
            state.activeAuctionSession?.let { s ->
                put(
                    "activeAuctionSession",
                    JSONObject().apply {
                        put("id", s.id)
                        put("slotType", s.slotType.name)
                        put("seasonYear", s.seasonYear)
                        put("triggeredByExpiration", s.triggeredByExpiration)
                        val offersArr = JSONArray()
                        s.offers.forEach { o ->
                            offersArr.put(
                                JSONObject().apply {
                                    put("id", o.id)
                                    put("slotType", o.slotType.name)
                                    put("partnerName", o.partnerName)
                                    put("archetype", o.archetype.name)
                                    put("annualPayoutMillions", o.annualPayoutMillions)
                                    put("termYears", o.termYears)
                                    put("fanSentimentModifier", o.fanSentimentModifier)
                                    put("annualGrowthRatePct", o.annualGrowthRatePct)
                                    put("tagline", o.tagline)
                                    put("tradeoffNote", o.tradeoffNote)
                                }
                            )
                        }
                        put("offers", offersArr)
                    }
                )
            }
            state.activeStreamCrashEvent?.let { put("activeStreamCrashEvent", streamCrashEventToJson(it)) }
            val crashHistArr = JSONArray()
            state.streamCrashHistory.forEach { crashHistArr.put(streamCrashEventToJson(it)) }
            put("streamCrashHistory", crashHistArr)
            put("streamCrashCheckedSeasonYear", state.streamCrashCheckedSeasonYear)
            put("networkSatisfaction", state.networkSatisfaction)
            put("lastSummary", state.lastSummary)
        }
        settingsPrefs.edit { putString("broadcast_deals_state_json", root.toString()) }
    }

    fun loadBroadcastDealsState(): BroadcastDealsState? {
        val raw = settingsPrefs.getString("broadcast_deals_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val queueArr = root.optJSONArray("expiredSlotQueue") ?: JSONArray()
            val queue = (0 until queueArr.length()).mapNotNull { idx ->
                runCatching { BroadcastDealSlotType.valueOf(queueArr.optString(idx)) }.getOrNull()
            }
            val sessionObj = root.optJSONObject("activeAuctionSession")
            val session = sessionObj?.let { s ->
                val slot = runCatching { BroadcastDealSlotType.valueOf(s.optString("slotType")) }
                    .getOrDefault(BroadcastDealSlotType.FLAGSHIP_NETWORK)
                val offersArr = s.optJSONArray("offers") ?: JSONArray()
                val offers = (0 until offersArr.length()).mapNotNull { idx ->
                    val o = offersArr.optJSONObject(idx) ?: return@mapNotNull null
                    val arch = runCatching { BroadcastArchetype.valueOf(o.optString("archetype")) }
                        .getOrDefault(BroadcastArchetype.OVER_THE_AIR_NETWORK)
                    MediaRightsAuctionOffer(
                        id = o.optString("id"),
                        slotType = runCatching { BroadcastDealSlotType.valueOf(o.optString("slotType")) }
                            .getOrDefault(slot),
                        partnerName = o.optString("partnerName"),
                        archetype = arch,
                        annualPayoutMillions = o.optLong("annualPayoutMillions", 30L),
                        termYears = o.optInt("termYears", 3),
                        fanSentimentModifier = o.optInt("fanSentimentModifier", arch.fanSentimentModifier),
                        annualGrowthRatePct = o.optInt("annualGrowthRatePct", arch.annualGrowthRatePct),
                        tagline = o.optString("tagline", ""),
                        tradeoffNote = o.optString("tradeoffNote", "")
                    )
                }
                if (offers.isEmpty()) null else MediaRightsAuctionSession(
                    id = s.optString("id"),
                    slotType = slot,
                    offers = offers,
                    seasonYear = s.optInt("seasonYear", 2026),
                    triggeredByExpiration = s.optBoolean("triggeredByExpiration", false),
                    biddingSession = BroadcastBiddingEngine.createSlotSession(
                        slotType = slot,
                        slotOffers = offers,
                        currentYear = s.optInt("seasonYear", 2026)
                    )
                )
            }
            val crashHistArr = root.optJSONArray("streamCrashHistory") ?: JSONArray()
            val crashHist = (0 until crashHistArr.length()).mapNotNull { idx ->
                crashHistArr.optJSONObject(idx)?.let { jsonToStreamCrashEvent(it) }
            }
            BroadcastDealsState(
                flagshipNetwork = root.optJSONObject("flagshipNetwork")?.let {
                    jsonToBroadcastSlotDeal(it, BroadcastDealSlotType.FLAGSHIP_NETWORK)
                },
                cablePackage = root.optJSONObject("cablePackage")?.let {
                    jsonToBroadcastSlotDeal(it, BroadcastDealSlotType.CABLE_PACKAGE)
                },
                streamingExclusive = root.optJSONObject("streamingExclusive")?.let {
                    jsonToBroadcastSlotDeal(it, BroadcastDealSlotType.STREAMING_EXCLUSIVE)
                },
                expiredSlotQueue = queue,
                activeAuctionSession = session,
                activeStreamCrashEvent = root.optJSONObject("activeStreamCrashEvent")?.let {
                    jsonToStreamCrashEvent(it)
                },
                streamCrashHistory = crashHist,
                streamCrashCheckedSeasonYear = root.optInt("streamCrashCheckedSeasonYear", 0),
                networkSatisfaction = root.optInt("networkSatisfaction", 72).coerceIn(0, 100),
                lastSummary = root.optString(
                    "lastSummary",
                    "3 broadcast rights slots active across Flagship, Cable & Streaming."
                )
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun broadcastSlotDealToJson(d: BroadcastSlotDeal): JSONObject = JSONObject().apply {
        put("id", d.id)
        put("slotType", d.slotType.name)
        put("partnerName", d.partnerName)
        put("archetype", d.archetype.name)
        put("annualPayoutMillions", d.annualPayoutMillions)
        put("startingPayoutMillions", d.startingPayoutMillions)
        put("yearsRemaining", d.yearsRemaining)
        put("totalTermYears", d.totalTermYears)
        put("fanSentimentModifier", d.fanSentimentModifier)
        put("annualGrowthRatePct", d.annualGrowthRatePct)
        put("signedYear", d.signedYear)
        put("tagline", d.tagline)
    }

    private fun jsonToBroadcastSlotDeal(obj: JSONObject, fallbackSlot: BroadcastDealSlotType): BroadcastSlotDeal {
        val arch = runCatching { BroadcastArchetype.valueOf(obj.optString("archetype")) }
            .getOrDefault(BroadcastArchetype.OVER_THE_AIR_NETWORK)
        val payout = obj.optLong("annualPayoutMillions", 30L)
        val years = obj.optInt("yearsRemaining", 2)
        return BroadcastSlotDeal(
            id = obj.optString("id"),
            slotType = runCatching { BroadcastDealSlotType.valueOf(obj.optString("slotType")) }
                .getOrDefault(fallbackSlot),
            partnerName = obj.optString("partnerName"),
            archetype = arch,
            annualPayoutMillions = payout,
            startingPayoutMillions = obj.optLong("startingPayoutMillions", payout),
            yearsRemaining = years,
            totalTermYears = obj.optInt("totalTermYears", years),
            fanSentimentModifier = obj.optInt("fanSentimentModifier", arch.fanSentimentModifier),
            annualGrowthRatePct = obj.optInt("annualGrowthRatePct", arch.annualGrowthRatePct),
            signedYear = obj.optInt("signedYear", 2026),
            tagline = obj.optString("tagline", "")
        )
    }

    private fun streamCrashEventToJson(e: PlayoffStreamCrashEvent): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("seasonYear", e.seasonYear)
        put("roundName", e.roundName)
        put("streamingPartnerName", e.streamingPartnerName)
        put("title", e.title)
        put("summary", e.summary)
        put("initialFanSentimentHit", e.initialFanSentimentHit)
        put("isResolved", e.isResolved)
        e.resolutionSummary?.let { put("resolutionSummary", it) }
    }

    private fun jsonToStreamCrashEvent(obj: JSONObject): PlayoffStreamCrashEvent = PlayoffStreamCrashEvent(
        id = obj.optString("id"),
        seasonYear = obj.optInt("seasonYear", 2026),
        roundName = obj.optString("roundName", "Playoffs"),
        streamingPartnerName = obj.optString("streamingPartnerName", "Streaming Partner"),
        title = obj.optString("title", "Playoff Stream Crash"),
        summary = obj.optString("summary", ""),
        initialFanSentimentHit = obj.optInt("initialFanSentimentHit", -6),
        isResolved = obj.optBoolean("isResolved", false),
        resolutionSummary = obj.optString("resolutionSummary").takeIf { it.isNotBlank() }
    )

    fun saveEndorsementCrisisState(state: EndorsementCrisisState) {
        val root = JSONObject().apply {
            put("stage", state.stage)
            put("starName", state.starName)
            state.path?.let { put("path", it.name) }
            state.activeStage?.let { put("activeStage", it) }
            state.affectedSlot?.let { put("affectedSlot", it.name) }
            put("affectedSponsorName", state.affectedSponsorName)
            put("coStarNames", JSONArray(state.coStarNames))
            put("triggerSeasonYear", state.triggerSeasonYear)
            put("stage2DueWeek", state.stage2DueWeek)
            put("triggerSponsorUltimatumOnStage2", state.triggerSponsorUltimatumOnStage2)
            put("pendingOffseasonStage3", state.pendingOffseasonStage3)
            put("completedSeasonYears", JSONArray(state.completedSeasonYears.toList()))
            put("merchRevenueBoostPct", state.merchRevenueBoostPct)
            put("futureSponsorBidsBoostPct", state.futureSponsorBidsBoostPct)
            put("preventFutureClashes", state.preventFutureClashes)
            put("permanentUnionHappinessPenalty", state.permanentUnionHappinessPenalty)
            put("lastSummary", state.lastSummary)
        }
        settingsPrefs.edit { putString("endorsement_crisis_state_json", root.toString()) }
    }

    fun loadEndorsementCrisisState(): EndorsementCrisisState? {
        val raw = settingsPrefs.getString("endorsement_crisis_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val coStarsArr = root.optJSONArray("coStarNames") ?: JSONArray()
            val coStars = (0 until coStarsArr.length()).mapNotNull { idx ->
                coStarsArr.optString(idx).takeIf { it.isNotBlank() }
            }
            val yearsArr = root.optJSONArray("completedSeasonYears") ?: JSONArray()
            val years = (0 until yearsArr.length()).map { idx -> yearsArr.optInt(idx) }.filter { it > 0 }.toSet()
            val activeStageVal = if (root.has("activeStage") && !root.isNull("activeStage")) {
                root.optInt("activeStage")
            } else null
            EndorsementCrisisState(
                stage = root.optInt("stage", 0),
                starName = root.optString("starName", ""),
                path = root.optString("path").takeIf { it.isNotBlank() }?.let { p ->
                    runCatching { EndorsementCrisisPath.valueOf(p) }.getOrNull()
                },
                activeStage = activeStageVal,
                affectedSlot = root.optString("affectedSlot").takeIf { it.isNotBlank() }?.let { s ->
                    runCatching { LeagueSponsorSlotType.valueOf(s) }.getOrNull()
                },
                affectedSponsorName = root.optString("affectedSponsorName", ""),
                coStarNames = coStars,
                triggerSeasonYear = root.optInt("triggerSeasonYear", 0),
                stage2DueWeek = root.optInt("stage2DueWeek", 0),
                triggerSponsorUltimatumOnStage2 = root.optBoolean("triggerSponsorUltimatumOnStage2", false),
                pendingOffseasonStage3 = root.optBoolean("pendingOffseasonStage3", false),
                completedSeasonYears = years,
                merchRevenueBoostPct = root.optInt("merchRevenueBoostPct", 0),
                futureSponsorBidsBoostPct = root.optInt("futureSponsorBidsBoostPct", 0),
                preventFutureClashes = root.optBoolean("preventFutureClashes", false),
                permanentUnionHappinessPenalty = root.optInt("permanentUnionHappinessPenalty", 0),
                lastSummary = root.optString("lastSummary", "No active sneaker or apparel revolt.")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveRsnCrisisState(state: RsnCrisisState) {
        val root = JSONObject().apply {
            put("stage", state.stage)
            put("affectedTeams", JSONArray(state.affectedTeams))
            state.pathChosen?.let { put("pathChosen", it.name) }
            put("affectedTeamNames", JSONArray(state.affectedTeamNames))
            put("bigMarketTeams", JSONArray(state.bigMarketTeams))
            state.activeStage?.let { put("activeStage", it) }
            put("triggerSeasonYear", state.triggerSeasonYear)
            put("stage2DueWeek", state.stage2DueWeek)
            put("pendingOffseasonStage3", state.pendingOffseasonStage3)
            put("completedSeasonYears", JSONArray(state.completedSeasonYears.toList()))
            put("annualRevenueAdjustmentMillions", state.annualRevenueAdjustmentMillions)
            put("salaryCapStabilized", state.salaryCapStabilized)
            put("salaryCapDropMillions", state.salaryCapDropMillions)
            put("lastSummary", state.lastSummary)
        }
        settingsPrefs.edit { putString("rsn_crisis_state_json", root.toString()) }
    }

    fun loadRsnCrisisState(): RsnCrisisState? {
        val raw = settingsPrefs.getString("rsn_crisis_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            fun readStrList(key: String): List<String> {
                val arr = root.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
            }
            val yearsArr = root.optJSONArray("completedSeasonYears") ?: JSONArray()
            val years = (0 until yearsArr.length()).map { idx -> yearsArr.optInt(idx) }.filter { it > 0 }.toSet()
            val activeStageVal = if (root.has("activeStage") && !root.isNull("activeStage")) {
                root.optInt("activeStage")
            } else null
            RsnCrisisState(
                stage = root.optInt("stage", 0),
                affectedTeams = readStrList("affectedTeams"),
                pathChosen = root.optString("pathChosen").takeIf { it.isNotBlank() }?.let { p ->
                    runCatching { RsnCrisisPath.valueOf(p) }.getOrNull()
                },
                affectedTeamNames = readStrList("affectedTeamNames"),
                bigMarketTeams = readStrList("bigMarketTeams"),
                activeStage = activeStageVal,
                triggerSeasonYear = root.optInt("triggerSeasonYear", 0),
                stage2DueWeek = root.optInt("stage2DueWeek", 0),
                pendingOffseasonStage3 = root.optBoolean("pendingOffseasonStage3", false),
                completedSeasonYears = years,
                annualRevenueAdjustmentMillions = root.optLong("annualRevenueAdjustmentMillions", 0L),
                salaryCapStabilized = root.optBoolean("salaryCapStabilized", false),
                salaryCapDropMillions = root.optLong("salaryCapDropMillions", 0L),
                lastSummary = root.optString("lastSummary", "Regional Sports Network carriage remains stable.")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveRetaliationCrisisState(state: RetaliationCrisisState) {
        val root = JSONObject().apply {
            state.activeCrisis?.let { c ->
                put(
                    "activeCrisis",
                    JSONObject().apply {
                        put("id", c.id)
                        put("title", c.title)
                        put("stage", c.stage)
                        put("prevented", c.prevented)
                        put("isAwaitingRematch", c.isAwaitingRematch)
                        put("isAwaitingOffseason", c.isAwaitingOffseason)
                        put("rematchGameId", c.rematchGameId)
                        put("rematchWeek", c.rematchWeek)
                        put("rematchMatchupTitle", c.rematchMatchupTitle)
                        put("aggressorPlayerId", c.aggressorPlayerId)
                        put("aggressorPlayerName", c.aggressorPlayerName)
                        put("aggressorTeamId", c.aggressorTeamId)
                        put("aggressorTeamName", c.aggressorTeamName)
                        put("injuredStarId", c.injuredStarId)
                        put("injuredStarName", c.injuredStarName)
                        put("injuredTeamId", c.injuredTeamId)
                        put("injuredTeamName", c.injuredTeamName)
                        put("enforcerPlayerId", c.enforcerPlayerId)
                        put("enforcerPlayerName", c.enforcerPlayerName)
                        put("brawlBoxScoreNote", c.brawlBoxScoreNote)
                        put("tvHypeBoostApplied", c.tvHypeBoostApplied)
                        put("sportType", c.sportType.name)
                        put("triggerYear", c.triggerYear)
                        put("triggerWeek", c.triggerWeek)
                    }
                )
            }
            put("futureRetaliationOddsMultiplier", state.futureRetaliationOddsMultiplier)
            put("triggeredSeasonYears", JSONArray(state.triggeredSeasonYears.toList()))
            put("zeroToleranceRuleEnacted", state.zeroToleranceRuleEnacted)
            put("safetyCzarFunded", state.safetyCzarFunded)
            put("sponsorMoralityWarningTriggered", state.sponsorMoralityWarningTriggered)
            put("resolvedArcCount", state.resolvedArcCount)
            put("lastSummary", state.lastSummary)
        }
        settingsPrefs.edit { putString("retaliation_crisis_state_json", root.toString()) }
    }

    fun loadRetaliationCrisisState(): RetaliationCrisisState? {
        val raw = settingsPrefs.getString("retaliation_crisis_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val cObj = root.optJSONObject("activeCrisis")
            val active = if (cObj != null) {
                ActiveRetaliationCrisis(
                    id = cObj.optString("id", RetaliationCrisisEngine.EVENT_ID),
                    title = cObj.optString("title", "The Retaliation Powder Keg"),
                    stage = cObj.optInt("stage", 1),
                    prevented = cObj.optBoolean("prevented", false),
                    isAwaitingRematch = cObj.optBoolean("isAwaitingRematch", false),
                    isAwaitingOffseason = cObj.optBoolean("isAwaitingOffseason", false),
                    rematchGameId = cObj.optString("rematchGameId"),
                    rematchWeek = cObj.optInt("rematchWeek", 8),
                    rematchMatchupTitle = cObj.optString("rematchMatchupTitle", ""),
                    aggressorPlayerId = cObj.optString("aggressorPlayerId"),
                    aggressorPlayerName = cObj.optString("aggressorPlayerName"),
                    aggressorTeamId = cObj.optString("aggressorTeamId"),
                    aggressorTeamName = cObj.optString("aggressorTeamName"),
                    injuredStarId = cObj.optString("injuredStarId"),
                    injuredStarName = cObj.optString("injuredStarName"),
                    injuredTeamId = cObj.optString("injuredTeamId"),
                    injuredTeamName = cObj.optString("injuredTeamName"),
                    enforcerPlayerId = cObj.optString("enforcerPlayerId"),
                    enforcerPlayerName = cObj.optString("enforcerPlayerName"),
                    brawlBoxScoreNote = cObj.optString("brawlBoxScoreNote", ""),
                    tvHypeBoostApplied = cObj.optBoolean("tvHypeBoostApplied", false),
                    sportType = runCatching { SportType.valueOf(cObj.optString("sportType")) }.getOrDefault(SportType.BASKETBALL),
                    triggerYear = cObj.optInt("triggerYear", 2026),
                    triggerWeek = cObj.optInt("triggerWeek", 6)
                )
            } else null
            val yearsArr = root.optJSONArray("triggeredSeasonYears") ?: JSONArray()
            val years = (0 until yearsArr.length()).map { idx -> yearsArr.optInt(idx) }.filter { it > 0 }.toSet()
            RetaliationCrisisState(
                activeCrisis = active,
                futureRetaliationOddsMultiplier = root.optDouble("futureRetaliationOddsMultiplier", 1.0),
                triggeredSeasonYears = years,
                zeroToleranceRuleEnacted = root.optBoolean("zeroToleranceRuleEnacted", false),
                safetyCzarFunded = root.optBoolean("safetyCzarFunded", false),
                sponsorMoralityWarningTriggered = root.optBoolean("sponsorMoralityWarningTriggered", false),
                resolvedArcCount = root.optInt("resolvedArcCount", 0),
                lastSummary = root.optString("lastSummary", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveCivicRiotCrisisState(state: CivicRiotCrisisState) {
        val root = JSONObject().apply {
            state.activeCrisis?.let { c ->
                put(
                    "activeCrisis",
                    JSONObject().apply {
                        put("id", c.id)
                        put("title", c.title)
                        put("stage", c.stage)
                        put("riotCity", c.riotCity)
                        put("riotCityId", c.riotCityId)
                        put("isNeutralSiteHostCity", c.isNeutralSiteHostCity)
                        put("isGame7OrUpset", c.isGame7OrUpset)
                        put("championTeamId", c.championTeamId)
                        put("championTeamName", c.championTeamName)
                        put("runnerUpTeamId", c.runnerUpTeamId)
                        put("runnerUpTeamName", c.runnerUpTeamName)
                        put("finalsSummaryLabel", c.finalsSummaryLabel)
                        put("threatenedHostCities", JSONArray(c.threatenedHostCities))
                        put("pledgedReliefAct1", c.pledgedReliefAct1)
                        put("hostBlacklistedInAct2", c.hostBlacklistedInAct2)
                        put("mayorBillMillions", c.mayorBillMillions)
                        put("triggerYear", c.triggerYear)
                    }
                )
            }
            put("futureRiotOddsMultiplier", state.futureRiotOddsMultiplier)
            put(
                "blacklistedHostCitiesUntilYear",
                JSONObject().apply {
                    state.blacklistedHostCitiesUntilYear.forEach { (k, v) -> put(k, v) }
                }
            )
            put("isHostBiddingBoycottActive", state.isHostBiddingBoycottActive)
            put("threatenedHostCities", JSONArray(state.threatenedHostCities))
            put("strictCrowdMandateEnacted", state.strictCrowdMandateEnacted)
            put("triggeredSeasonYears", JSONArray(state.triggeredSeasonYears.toList()))
            put("resolvedArcCount", state.resolvedArcCount)
            put("lastSummary", state.lastSummary)
        }
        settingsPrefs.edit { putString("civic_riot_crisis_state_json", root.toString()) }
    }

    fun loadCivicRiotCrisisState(): CivicRiotCrisisState? {
        val raw = settingsPrefs.getString("civic_riot_crisis_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val cObj = root.optJSONObject("activeCrisis")
            val active = if (cObj != null) {
                val cThreatArr = cObj.optJSONArray("threatenedHostCities") ?: JSONArray()
                val cThreatened = (0 until cThreatArr.length()).mapNotNull { idx ->
                    cThreatArr.optString(idx).takeIf { it.isNotBlank() }
                }
                ActiveCivicRiotCrisis(
                    id = cObj.optString("id", ChampionshipCivicRiotsEngine.EVENT_ID),
                    title = cObj.optString("title", ChampionshipCivicRiotsEngine.EVENT_TITLE),
                    stage = cObj.optInt("stage", 1),
                    riotCity = cObj.optString("riotCity", "Host City"),
                    riotCityId = cObj.optString("riotCityId", ""),
                    isNeutralSiteHostCity = cObj.optBoolean("isNeutralSiteHostCity", false),
                    isGame7OrUpset = cObj.optBoolean("isGame7OrUpset", false),
                    championTeamId = cObj.optString("championTeamId", ""),
                    championTeamName = cObj.optString("championTeamName", ""),
                    runnerUpTeamId = cObj.optString("runnerUpTeamId", ""),
                    runnerUpTeamName = cObj.optString("runnerUpTeamName", ""),
                    finalsSummaryLabel = cObj.optString("finalsSummaryLabel", ""),
                    threatenedHostCities = cThreatened,
                    pledgedReliefAct1 = cObj.optBoolean("pledgedReliefAct1", false),
                    hostBlacklistedInAct2 = cObj.optBoolean("hostBlacklistedInAct2", false),
                    mayorBillMillions = cObj.optLong("mayorBillMillions", ChampionshipCivicRiotsEngine.MAYOR_DEMAND_MILLIONS),
                    triggerYear = cObj.optInt("triggerYear", 2026)
                )
            } else null

            val blacklistObj = root.optJSONObject("blacklistedHostCitiesUntilYear")
            val blacklistMap = buildMap {
                if (blacklistObj != null) {
                    val keys = blacklistObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val until = blacklistObj.optInt(key, 0)
                        if (until > 0) put(key, until)
                    }
                }
            }
            val threatArr = root.optJSONArray("threatenedHostCities") ?: JSONArray()
            val threatened = (0 until threatArr.length()).mapNotNull { idx ->
                threatArr.optString(idx).takeIf { it.isNotBlank() }
            }
            val yearsArr = root.optJSONArray("triggeredSeasonYears") ?: JSONArray()
            val years = (0 until yearsArr.length()).map { idx -> yearsArr.optInt(idx) }.filter { it > 0 }.toSet()

            CivicRiotCrisisState(
                activeCrisis = active,
                futureRiotOddsMultiplier = root.optDouble("futureRiotOddsMultiplier", 1.0),
                blacklistedHostCitiesUntilYear = blacklistMap,
                isHostBiddingBoycottActive = root.optBoolean("isHostBiddingBoycottActive", false),
                threatenedHostCities = threatened,
                strictCrowdMandateEnacted = root.optBoolean("strictCrowdMandateEnacted", false),
                triggeredSeasonYears = years,
                resolvedArcCount = root.optInt("resolvedArcCount", 0),
                lastSummary = root.optString("lastSummary", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveExtendedNettingCrisisState(state: ExtendedNettingCrisisState) {
        val root = JSONObject().apply {
            state.activeCrisis?.let { c ->
                put(
                    "activeCrisis",
                    JSONObject().apply {
                        put("id", c.id)
                        put("title", c.title)
                        put("stage", c.stage)
                        put("sportType", c.sportType.name)
                        put("hazardText", c.hazardText)
                        put("broadcastMatchupTitle", c.broadcastMatchupTitle)
                        put("broadcastNetworkName", c.broadcastNetworkName)
                        put("victimTeamId", c.victimTeamId)
                        put("victimTeamName", c.victimTeamName)
                        put("victimCityName", c.victimCityName)
                        put("incidentNarrative", c.incidentNarrative)
                        put("triggerYear", c.triggerYear)
                        put("triggerWeek", c.triggerWeek)
                        put("stage2DueWeek", c.stage2DueWeek)
                        put("isAwaitingAct2Delay", c.isAwaitingAct2Delay)
                        put("isAwaitingOffseason", c.isAwaitingOffseason)
                        put("isRepeatScandal", c.isRepeatScandal)
                        put("fundedMedicalAdvisoryAct1", c.fundedMedicalAdvisoryAct1)
                        put("retrofitPaidByOwnersAct2", c.retrofitPaidByOwnersAct2)
                        put("subsidizedFromLeagueCashAct2", c.subsidizedFromLeagueCashAct2)
                    }
                )
            }
            put("spectatorInjuryEliminated", state.spectatorInjuryEliminated)
            put("mandatoryNettingRuleEnacted", state.mandatoryNettingRuleEnacted)
            put("repeatScandalArmed", state.repeatScandalArmed)
            put("repeatScandalChancePct", state.repeatScandalChancePct)
            put("lastIncidentYear", state.lastIncidentYear)
            put("lastIncidentWeek", state.lastIncidentWeek)
            put("triggeredSeasonYears", JSONArray(state.triggeredSeasonYears.toList()))
            put("resolvedArcCount", state.resolvedArcCount)
            put("repeatScandalCount", state.repeatScandalCount)
            put("lastSummary", state.lastSummary)
        }
        settingsPrefs.edit { putString("extended_netting_crisis_state_json", root.toString()) }
    }

    fun loadExtendedNettingCrisisState(): ExtendedNettingCrisisState? {
        val raw = settingsPrefs.getString("extended_netting_crisis_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val cObj = root.optJSONObject("activeCrisis")
            val active = if (cObj != null) {
                val parsedSport = try {
                    SportType.valueOf(cObj.optString("sportType", SportType.BASKETBALL.name))
                } catch (_: Exception) {
                    SportType.BASKETBALL
                }
                ActiveExtendedNettingCrisis(
                    id = cObj.optString("id", ExtendedNettingCrisisEngine.EVENT_ID),
                    title = cObj.optString("title", ExtendedNettingCrisisEngine.EVENT_TITLE),
                    stage = cObj.optInt("stage", 1),
                    sportType = parsedSport,
                    hazardText = cObj.optString(
                        "hazardText",
                        ExtendedNettingCrisisEngine.hazardPhrase(parsedSport)
                    ),
                    broadcastMatchupTitle = cObj.optString("broadcastMatchupTitle", ""),
                    broadcastNetworkName = cObj.optString("broadcastNetworkName", "National Showcase TV"),
                    victimTeamId = cObj.optString("victimTeamId", ""),
                    victimTeamName = cObj.optString("victimTeamName", ""),
                    victimCityName = cObj.optString("victimCityName", ""),
                    incidentNarrative = cObj.optString("incidentNarrative", ""),
                    triggerYear = cObj.optInt("triggerYear", 2026),
                    triggerWeek = cObj.optInt("triggerWeek", 6),
                    stage2DueWeek = cObj.optInt("stage2DueWeek", 8),
                    isAwaitingAct2Delay = cObj.optBoolean("isAwaitingAct2Delay", false),
                    isAwaitingOffseason = cObj.optBoolean("isAwaitingOffseason", false),
                    isRepeatScandal = cObj.optBoolean("isRepeatScandal", false),
                    fundedMedicalAdvisoryAct1 = cObj.optBoolean("fundedMedicalAdvisoryAct1", false),
                    retrofitPaidByOwnersAct2 = cObj.optBoolean("retrofitPaidByOwnersAct2", false),
                    subsidizedFromLeagueCashAct2 = cObj.optBoolean("subsidizedFromLeagueCashAct2", false)
                )
            } else null

            val yearsArr = root.optJSONArray("triggeredSeasonYears") ?: JSONArray()
            val years = (0 until yearsArr.length()).map { idx -> yearsArr.optInt(idx) }.filter { it > 0 }.toSet()

            ExtendedNettingCrisisState(
                activeCrisis = active,
                spectatorInjuryEliminated = root.optBoolean("spectatorInjuryEliminated", false),
                mandatoryNettingRuleEnacted = root.optBoolean("mandatoryNettingRuleEnacted", false),
                repeatScandalArmed = root.optBoolean("repeatScandalArmed", false),
                repeatScandalChancePct = root.optInt("repeatScandalChancePct", ExtendedNettingCrisisEngine.REPEAT_SCANDAL_CHANCE_PCT),
                lastIncidentYear = root.optInt("lastIncidentYear", 0),
                lastIncidentWeek = root.optInt("lastIncidentWeek", 0),
                triggeredSeasonYears = years,
                resolvedArcCount = root.optInt("resolvedArcCount", 0),
                repeatScandalCount = root.optInt("repeatScandalCount", 0),
                lastSummary = root.optString("lastSummary", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveMarketOwnerApprovals(smallMarketApproval: Int, bigMarketApproval: Int) {
        settingsPrefs.edit {
            putInt("small_market_approval_rating", smallMarketApproval.coerceIn(0, 100))
            putInt("big_market_approval_rating", bigMarketApproval.coerceIn(0, 100))
        }
    }

    fun loadMarketOwnerApprovals(): Pair<Int, Int>? {
        if (!settingsPrefs.contains("small_market_approval_rating") ||
            !settingsPrefs.contains("big_market_approval_rating")
        ) return null
        val small = settingsPrefs.getInt("small_market_approval_rating", 84).coerceIn(0, 100)
        val big = settingsPrefs.getInt("big_market_approval_rating", 84).coerceIn(0, 100)
        return small to big
    }

    fun saveAnnualRandomEventState(state: AnnualRandomEventState) {
        val root = JSONObject().apply {
            put("plannedYear", state.plannedYear)
            put("plannedTriggerWeek", state.plannedTriggerWeek)
            put("triggeredInYear", state.triggeredInYear)
            put("lastSeasonYear", state.lastSeasonYear)
            state.lastSeasonEventKey?.let { put("lastSeasonEventKey", it) }
            state.lastTriggeredEventKey?.let { put("lastTriggeredEventKey", it) }
            state.lastTriggeredEventTitle?.let { put("lastTriggeredEventTitle", it) }
            state.lastTriggeredCategory?.let { put("lastTriggeredCategory", it.name) }
            put("lastTriggeredWeek", state.lastTriggeredWeek)
            put("lastSummary", state.lastSummary)
            val histArr = JSONArray()
            state.history.forEach { rec ->
                histArr.put(
                    JSONObject().apply {
                        put("seasonYear", rec.seasonYear)
                        put("weekNumber", rec.weekNumber)
                        put("category", rec.category.name)
                        put("eventKey", rec.eventKey)
                        put("title", rec.title)
                    }
                )
            }
            put("history", histArr)
        }
        settingsPrefs.edit { putString("annual_random_event_state_json", root.toString()) }
    }

    fun loadAnnualRandomEventState(): AnnualRandomEventState? {
        val raw = settingsPrefs.getString("annual_random_event_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val histArr = root.optJSONArray("history") ?: JSONArray()
            val history = (0 until histArr.length()).mapNotNull { idx ->
                val o = histArr.optJSONObject(idx) ?: return@mapNotNull null
                val cat = runCatching { AnnualEventCategory.valueOf(o.optString("category")) }
                    .getOrNull() ?: return@mapNotNull null
                AnnualRandomEventRecord(
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    category = cat,
                    eventKey = o.optString("eventKey", ""),
                    title = o.optString("title", "")
                )
            }
            AnnualRandomEventState(
                plannedYear = root.optInt("plannedYear", 0),
                plannedTriggerWeek = root.optInt("plannedTriggerWeek", 0),
                triggeredInYear = root.optInt("triggeredInYear", 0),
                lastSeasonYear = root.optInt("lastSeasonYear", 0),
                lastSeasonEventKey = root.optString("lastSeasonEventKey").takeIf { it.isNotBlank() },
                lastTriggeredEventKey = root.optString("lastTriggeredEventKey").takeIf { it.isNotBlank() },
                lastTriggeredEventTitle = root.optString("lastTriggeredEventTitle").takeIf { it.isNotBlank() },
                lastTriggeredCategory = root.optString("lastTriggeredCategory").takeIf { it.isNotBlank() }?.let { c ->
                    runCatching { AnnualEventCategory.valueOf(c) }.getOrNull()
                },
                lastTriggeredWeek = root.optInt("lastTriggeredWeek", 0),
                history = history,
                lastSummary = root.optString("lastSummary", "Early-season random event window (Weeks 1–4) armed.")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveSeasonBoxScoreMatches(
        seasonYear: Int,
        currentWeekMatches: List<GameMatch>,
        playoffMatches: List<GameMatch>,
        seasonPlayedMatches: List<GameMatch>
    ) {
        val root = JSONObject().apply {
            put("seasonYear", seasonYear)
            put("currentWeekMatches", serializeGameMatches(currentWeekMatches))
            put("playoffMatches", serializeGameMatches(playoffMatches))
            put("seasonPlayedMatches", serializeGameMatches(seasonPlayedMatches))
        }
        settingsPrefs.edit { putString("season_box_scores_json", root.toString()) }
    }

    fun loadSeasonBoxScoreMatches(expectedSeasonYear: Int): Triple<List<GameMatch>, List<GameMatch>, List<GameMatch>>? {
        val raw = settingsPrefs.getString("season_box_scores_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            if (root.optInt("seasonYear", -1) != expectedSeasonYear) return null
            val currentWeek = parseGameMatches(root.optJSONArray("currentWeekMatches"))
            val playoffs = parseGameMatches(root.optJSONArray("playoffMatches"))
            val archive = parseGameMatches(root.optJSONArray("seasonPlayedMatches"))
            Triple(currentWeek, playoffs, archive)
        } catch (_: Exception) {
            null
        }
    }

    private fun serializeGameMatches(matches: List<GameMatch>): JSONArray {
        val arr = JSONArray()
        matches.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("week", m.week)
                put("homeTeamId", m.homeTeamId)
                put("awayTeamId", m.awayTeamId)
                put("homeScore", m.homeScore)
                put("awayScore", m.awayScore)
                put("isPlayed", m.isPlayed)
                put("highlightStory", m.highlightStory)
                put("roundName", m.roundName)
                put("rivalryId", m.rivalryId ?: "")
                put("rivalryTitle", m.rivalryTitle ?: "")
                put("rivalryIntensity", m.rivalryIntensity)
                put("ticketRevenueMultiplier", m.ticketRevenueMultiplier)
                put("moraleMultiplier", m.moraleMultiplier)
                put("rivalryBonusTicketMillions", m.rivalryBonusTicketMillions)
                put("ruleImpactNote", m.ruleImpactNote)
                put("holidayTentpoleLabel", m.holidayTentpoleLabel ?: "")
                put("isHolidayMarquee", m.isHolidayMarquee)
                put("internationalVenueLabel", m.internationalVenueLabel ?: "")
                put("isInternationalShowcase", m.isInternationalShowcase)
                put("scheduleBroadcastBonusMillions", m.scheduleBroadcastBonusMillions)
                put("scheduleGlobalReachGainMillions", m.scheduleGlobalReachGainMillions)
                put("broadcastSlot", m.broadcastSlot.key)
                put("hypeScore", m.hypeScore)
                put("isFlexedGame", m.isFlexedGame)
                put("restDays", m.restDays)
                m.seriesId?.let { put("seriesId", it) }
                m.seriesGameNumber?.let { put("seriesGameNumber", it) }
                m.weatherCondition?.let { put("weatherCondition", it) }
                m.conferenceRuleNote?.let { put("conferenceRuleNote", it) }
                m.boxScore?.let { put("boxScore", serializeGameBoxScore(it)) }
            })
        }
        return arr
    }

    private fun parseGameMatches(arr: JSONArray?): List<GameMatch> {
        if (arr == null) return emptyList()
        val list = mutableListOf<GameMatch>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                GameMatch(
                    id = o.optString("id"),
                    week = o.optInt("week", 1),
                    homeTeamId = o.optString("homeTeamId"),
                    awayTeamId = o.optString("awayTeamId"),
                    homeScore = o.optInt("homeScore", 0),
                    awayScore = o.optInt("awayScore", 0),
                    isPlayed = o.optBoolean("isPlayed", false),
                    highlightStory = o.optString("highlightStory", ""),
                    roundName = o.optString("roundName", ""),
                    rivalryId = o.optString("rivalryId").takeIf { it.isNotBlank() },
                    rivalryTitle = o.optString("rivalryTitle").takeIf { it.isNotBlank() },
                    rivalryIntensity = o.optInt("rivalryIntensity", 0),
                    ticketRevenueMultiplier = o.optDouble("ticketRevenueMultiplier", 1.0),
                    moraleMultiplier = o.optDouble("moraleMultiplier", 1.0),
                    rivalryBonusTicketMillions = o.optDouble("rivalryBonusTicketMillions", 0.0),
                    ruleImpactNote = o.optString("ruleImpactNote", ""),
                    holidayTentpoleLabel = o.optString("holidayTentpoleLabel").takeIf { it.isNotBlank() },
                    isHolidayMarquee = o.optBoolean("isHolidayMarquee", false),
                    internationalVenueLabel = o.optString("internationalVenueLabel").takeIf { it.isNotBlank() },
                    isInternationalShowcase = o.optBoolean("isInternationalShowcase", false),
                    scheduleBroadcastBonusMillions = o.optDouble("scheduleBroadcastBonusMillions", 0.0),
                    scheduleGlobalReachGainMillions = o.optDouble("scheduleGlobalReachGainMillions", 0.0),
                    broadcastSlot = GameBroadcastSlot.fromKey(o.optString("broadcastSlot")),
                    hypeScore = o.optInt("hypeScore", 55),
                    isFlexedGame = o.optBoolean("isFlexedGame", false),
                    restDays = o.optInt("restDays", TravelFatigueMarketEngine.DEFAULT_NORMAL_REST_DAYS),
                    seriesId = o.optString("seriesId", "").takeIf { it.isNotBlank() },
                    seriesGameNumber = o.optInt("seriesGameNumber", -1).takeIf { it > 0 },
                    weatherCondition = o.optString("weatherCondition", "").takeIf { it.isNotBlank() },
                    conferenceRuleNote = o.optString("conferenceRuleNote", "").takeIf { it.isNotBlank() },
                    boxScore = parseGameBoxScore(o.optJSONObject("boxScore"))
                )
            )
        }
        return list
    }

    private fun serializeGameBoxScore(box: GameBoxScore): JSONObject = JSONObject().apply {
        put("matchId", box.matchId)
        put("sportType", box.sportType.name)
        put("seasonYear", box.seasonYear)
        put("week", box.week)
        put("isPlayoffs", box.isPlayoffs)
        put("roundName", box.roundName)
        put("awayTeamId", box.awayTeamId)
        put("awayTeamName", box.awayTeamName)
        put("awayScore", box.awayScore)
        put("homeTeamId", box.homeTeamId)
        put("homeTeamName", box.homeTeamName)
        put("homeScore", box.homeScore)
        put("attendance", box.attendance)
        put("venueLabel", box.venueLabel)
        put("gameMvpPlayerId", box.gameMvpPlayerId)
        put("gameMvpPlayerName", box.gameMvpPlayerName)
        put("gameMvpTeamId", box.gameMvpTeamId)
        put("gameMvpTeamName", box.gameMvpTeamName)
        put("gameMvpStatSummary", box.gameMvpStatSummary)
        put("offensiveModifierNote", box.offensiveModifierNote)
        put("brawlIncidentNote", box.brawlIncidentNote)
        put("homeFatigueApplied", box.homeFatigueApplied)
        put("awayFatigueApplied", box.awayFatigueApplied)

        val periodsArr = JSONArray()
        box.periods.forEach { p ->
            periodsArr.put(JSONObject().apply {
                put("label", p.label)
                put("awayScore", p.awayScore)
                put("homeScore", p.homeScore)
                put("isOvertime", p.isOvertime)
            })
        }
        put("periods", periodsArr)
        put("awayPlayers", serializeBoxPlayers(box.awayPlayers))
        put("homePlayers", serializeBoxPlayers(box.homePlayers))
    }

    private fun serializeBoxPlayers(players: List<BoxScorePlayerStat>): JSONArray {
        val arr = JSONArray()
        players.forEach { p ->
            arr.put(JSONObject().apply {
                put("playerId", p.playerId)
                put("playerName", p.playerName)
                put("position", p.position)
                put("overallRating", p.overallRating)
                put("isStarter", p.isStarter)
                put("usageRatePct", p.usageRatePct)
                put("minutesOrToi", p.minutesOrToi)
                put("points", p.points)
                put("rebounds", p.rebounds)
                put("assists", p.assists)
                put("steals", p.steals)
                put("blocks", p.blocks)
                put("turnovers", p.turnovers)
                put("fgMade", p.fgMade)
                put("fgAttempted", p.fgAttempted)
                put("threeMade", p.threeMade)
                put("threeAttempted", p.threeAttempted)
                put("ftMade", p.ftMade)
                put("ftAttempted", p.ftAttempted)
                put("plusMinus", p.plusMinus)
                put("passingYards", p.passingYards)
                put("rushingYards", p.rushingYards)
                put("receivingYards", p.receivingYards)
                put("receptions", p.receptions)
                put("touchdowns", p.touchdowns)
                put("tackles", p.tackles)
                put("sacks", p.sacks)
                put("interceptions", p.interceptions)
                put("fieldGoalsMade", p.fieldGoalsMade)
                put("extraPointsMade", p.extraPointsMade)
                put("goals", p.goals)
                put("shots", p.shots)
                put("shotsOnTarget", p.shotsOnTarget)
                put("keyPasses", p.keyPasses)
                put("saves", p.saves)
                put("hits", p.hits)
                put("penaltyMinutes", p.penaltyMinutes)
                put("statSummary", p.statSummary)
            })
        }
        return arr
    }

    private fun parseGameBoxScore(o: JSONObject?): GameBoxScore? {
        if (o == null) return null
        val sport = runCatching { SportType.valueOf(o.optString("sportType")) }.getOrDefault(SportType.BASKETBALL)
        val periodsArr = o.optJSONArray("periods") ?: JSONArray()
        val periods = (0 until periodsArr.length()).mapNotNull { idx ->
            val p = periodsArr.optJSONObject(idx) ?: return@mapNotNull null
            PeriodLineScore(
                label = p.optString("label", "P${idx + 1}"),
                awayScore = p.optInt("awayScore", 0),
                homeScore = p.optInt("homeScore", 0),
                isOvertime = p.optBoolean("isOvertime", false)
            )
        }
        return GameBoxScore(
            matchId = o.optString("matchId"),
            sportType = sport,
            seasonYear = o.optInt("seasonYear", 2026),
            week = o.optInt("week", 1),
            isPlayoffs = o.optBoolean("isPlayoffs", false),
            roundName = o.optString("roundName", ""),
            awayTeamId = o.optString("awayTeamId"),
            awayTeamName = o.optString("awayTeamName"),
            awayScore = o.optInt("awayScore", 0),
            homeTeamId = o.optString("homeTeamId"),
            homeTeamName = o.optString("homeTeamName"),
            homeScore = o.optInt("homeScore", 0),
            periods = periods,
            attendance = o.optInt("attendance", 18000),
            venueLabel = o.optString("venueLabel", "Arena"),
            gameMvpPlayerId = o.optString("gameMvpPlayerId"),
            gameMvpPlayerName = o.optString("gameMvpPlayerName"),
            gameMvpTeamId = o.optString("gameMvpTeamId"),
            gameMvpTeamName = o.optString("gameMvpTeamName"),
            gameMvpStatSummary = o.optString("gameMvpStatSummary"),
            offensiveModifierNote = o.optString("offensiveModifierNote", ""),
            brawlIncidentNote = o.optString("brawlIncidentNote", ""),
            homeFatigueApplied = o.optInt("homeFatigueApplied", 0),
            awayFatigueApplied = o.optInt("awayFatigueApplied", 0),
            awayPlayers = parseBoxPlayers(o.optJSONArray("awayPlayers")),
            homePlayers = parseBoxPlayers(o.optJSONArray("homePlayers"))
        )
    }

    private fun parseBoxPlayers(arr: JSONArray?): List<BoxScorePlayerStat> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val p = arr.optJSONObject(idx) ?: return@mapNotNull null
            BoxScorePlayerStat(
                playerId = p.optString("playerId"),
                playerName = p.optString("playerName"),
                position = p.optString("position"),
                overallRating = p.optInt("overallRating", 75),
                isStarter = p.optBoolean("isStarter", false),
                usageRatePct = p.optDouble("usageRatePct", 10.0),
                minutesOrToi = p.optInt("minutesOrToi", 20),
                points = p.optInt("points", 0),
                rebounds = p.optInt("rebounds", 0),
                assists = p.optInt("assists", 0),
                steals = p.optInt("steals", 0),
                blocks = p.optInt("blocks", 0),
                turnovers = p.optInt("turnovers", 0),
                fgMade = p.optInt("fgMade", 0),
                fgAttempted = p.optInt("fgAttempted", 0),
                threeMade = p.optInt("threeMade", 0),
                threeAttempted = p.optInt("threeAttempted", 0),
                ftMade = p.optInt("ftMade", 0),
                ftAttempted = p.optInt("ftAttempted", 0),
                plusMinus = p.optInt("plusMinus", 0),
                passingYards = p.optInt("passingYards", 0),
                rushingYards = p.optInt("rushingYards", 0),
                receivingYards = p.optInt("receivingYards", 0),
                receptions = p.optInt("receptions", 0),
                touchdowns = p.optInt("touchdowns", 0),
                tackles = p.optInt("tackles", 0),
                sacks = p.optInt("sacks", 0),
                interceptions = p.optInt("interceptions", 0),
                fieldGoalsMade = p.optInt("fieldGoalsMade", 0),
                extraPointsMade = p.optInt("extraPointsMade", 0),
                goals = p.optInt("goals", 0),
                shots = p.optInt("shots", 0),
                shotsOnTarget = p.optInt("shotsOnTarget", 0),
                keyPasses = p.optInt("keyPasses", 0),
                saves = p.optInt("saves", 0),
                hits = p.optInt("hits", 0),
                penaltyMinutes = p.optInt("penaltyMinutes", 0),
                statSummary = p.optString("statSummary", "")
            )
        }
    }

    fun saveRealignmentPlayoffState(
        state: RealignmentPlayoffState,
        playoffRules: PlayoffRules
    ) {
        val obj = JSONObject().apply {
            put("targetDivisionCount", RealignmentPlayoffEngine.normalizeTargetDivisionCount(state.targetDivisionCount))
            put("selectedPlayoffPreset", state.selectedPlayoffPreset.name)
            put("appliedPlayoffPreset", state.appliedPlayoffPreset.name)
            put("enabledConferences", JSONArray(state.enabledConferences.map { it.name }))
            put("geoMismatchPenalizedTeamIds", JSONArray(state.geoMismatchPenalizedTeamIds.toList()))
            put("separatedRivalryPenalizedIds", JSONArray(state.separatedRivalryPenalizedIds.toList()))
            put(
                "divisions",
                JSONArray().apply {
                    state.divisions.forEach { d ->
                        put(
                            JSONObject().apply {
                                put("id", d.id)
                                put("name", d.name)
                                put("shortCode", d.shortCode)
                                put("conference", d.conference.name)
                                put("expectedRegions", JSONArray(d.expectedRegions.toList()))
                                put("legacyDivision", d.legacyDivision.name)
                            }
                        )
                    }
                }
            )
            put(
                "playoffRules",
                JSONObject().apply {
                    put("fieldSize", playoffRules.fieldSize)
                    put("qualificationMode", playoffRules.qualificationMode.name)
                    put("divisionWinnersAutoBerth", playoffRules.divisionWinnersAutoBerth)
                    put("seedingMethod", playoffRules.seedingMethod.name)
                    put("firstRoundByesCount", playoffRules.firstRoundByesCount)
                    put("playInTournamentEnabled", playoffRules.playInTournamentEnabled)
                    put("seriesFormat", playoffRules.seriesFormat.name)
                }
            )
        }
        settingsPrefs.edit {
            putString("realignment_playoff_state_json", obj.toString())
        }
    }

    fun loadRealignmentPlayoffState(): Pair<RealignmentPlayoffState, PlayoffRules>? {
        val raw = settingsPrefs.getString("realignment_playoff_state_json", null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val divCount = RealignmentPlayoffEngine.normalizeTargetDivisionCount(obj.optInt("targetDivisionCount", 6))
            val selectedPreset = runCatching {
                PlayoffFormatPreset.valueOf(obj.optString("selectedPlayoffPreset", PlayoffFormatPreset.STANDARD_WILD_CARD.name))
            }.getOrDefault(PlayoffFormatPreset.STANDARD_WILD_CARD)
            val appliedPreset = runCatching {
                PlayoffFormatPreset.valueOf(obj.optString("appliedPlayoffPreset", selectedPreset.name))
            }.getOrDefault(selectedPreset)

            val confsArr = obj.optJSONArray("enabledConferences")
            val confs = if (confsArr != null && confsArr.length() > 0) {
                (0 until confsArr.length()).mapNotNull { idx ->
                    runCatching { Conference.valueOf(confsArr.optString(idx)) }.getOrNull()
                }.toSet() + Conference.EASTERN + Conference.WESTERN
            } else {
                setOf(Conference.EASTERN, Conference.WESTERN)
            }

            val geoIdsArr = obj.optJSONArray("geoMismatchPenalizedTeamIds")
            val geoIds = if (geoIdsArr != null) {
                (0 until geoIdsArr.length()).mapNotNull { idx -> geoIdsArr.optString(idx).takeIf { it.isNotBlank() } }.toSet()
            } else emptySet()

            val rivIdsArr = obj.optJSONArray("separatedRivalryPenalizedIds")
            val rivIds = if (rivIdsArr != null) {
                (0 until rivIdsArr.length()).mapNotNull { idx -> rivIdsArr.optString(idx).takeIf { it.isNotBlank() } }.toSet()
            } else emptySet()

            val divsArr = obj.optJSONArray("divisions")
            val parsedDivisions = if (divsArr != null && divsArr.length() > 0) {
                (0 until divsArr.length()).mapNotNull { idx ->
                    val dObj = divsArr.optJSONObject(idx) ?: return@mapNotNull null
                    val conf = runCatching { Conference.valueOf(dObj.optString("conference")) }.getOrNull() ?: return@mapNotNull null
                    val leg = runCatching { Division.valueOf(dObj.optString("legacyDivision")) }.getOrDefault(Division.ATLANTIC)
                    val regArr = dObj.optJSONArray("expectedRegions")
                    val regs = if (regArr != null) {
                        (0 until regArr.length()).mapNotNull { rIdx -> regArr.optString(rIdx).takeIf { it.isNotBlank() } }.toSet()
                    } else emptySet()
                    LeagueDivision(
                        id = dObj.optString("id", leg.name),
                        name = dObj.optString("name", leg.displayName),
                        shortCode = dObj.optString("shortCode", leg.shortCode),
                        conference = conf,
                        expectedRegions = regs.ifEmpty { setOf(TravelFatigueMarketEngine.REGION_EAST) },
                        legacyDivision = leg
                    )
                }
            } else {
                RealignmentPlayoffEngine.buildDivisionsFor(divCount, confs)
            }

            val prObj = obj.optJSONObject("playoffRules")
            val parsedRules = if (prObj != null) {
                PlayoffRules(
                    fieldSize = prObj.optInt("fieldSize", 6).coerceIn(2, 14),
                    qualificationMode = runCatching {
                        PlayoffQualificationMode.valueOf(prObj.optString("qualificationMode"))
                    }.getOrDefault(PlayoffQualificationMode.CONFERENCE_SPLIT),
                    divisionWinnersAutoBerth = prObj.optBoolean("divisionWinnersAutoBerth", true),
                    seedingMethod = runCatching {
                        PlayoffSeedingMethod.valueOf(prObj.optString("seedingMethod"))
                    }.getOrDefault(PlayoffSeedingMethod.DIVISION_WINNERS_FIRST),
                    firstRoundByesCount = prObj.optInt("firstRoundByesCount", 2).coerceIn(0, 6),
                    playInTournamentEnabled = prObj.optBoolean("playInTournamentEnabled", false),
                    seriesFormat = runCatching {
                        PlayoffSeriesFormat.valueOf(
                            prObj.optString("seriesFormat", PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL.name)
                        )
                    }.getOrDefault(PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL)
                )
            } else {
                selectedPreset.toPlayoffRules(parsedDivisions.size, 6)
            }

            val state = RealignmentPlayoffState(
                enabledConferences = confs,
                targetDivisionCount = divCount,
                divisions = parsedDivisions,
                selectedPlayoffPreset = selectedPreset,
                geoMismatchPenalizedTeamIds = geoIds,
                separatedRivalryPenalizedIds = rivIds,
                appliedPlayoffPreset = appliedPreset
            )
            state to parsedRules
        } catch (_: Exception) {
            null
        }
    }

    data class PersistedCareerArchive(
        val playerCareers: Map<String, PlayerCareerProfile>,
        val hallOfFame: List<HallOfFameInductee>,
        val recordBook: LeagueRecordBook?,
        val countRivalLeagueSeasonsInHof: Boolean
    )

    private fun serializeSeasonLogsJsonArray(logs: List<PlayerSeasonLogEntry>): JSONArray =
        JSONArray().apply {
            logs.forEach { log ->
                put(
                    JSONObject().apply {
                        put("year", log.year)
                        put("teamName", log.teamName)
                        put("leagueName", log.leagueName)
                        put("gamesPlayed", log.gamesPlayed)
                        put("isRivalLeague", log.isRivalLeague)
                        put("isTaintedSeason", log.isTaintedSeason)
                        log.taintReason?.let { put("taintReason", it) }
                        put("awards", JSONArray(log.awards))
                        put(
                            "stats",
                            JSONObject().apply {
                                put("points", log.stats.points)
                                put("rebounds", log.stats.rebounds)
                                put("assists", log.stats.assists)
                                put("stealsBlocks", log.stats.stealsBlocks)
                                put("bestGamePoints", log.stats.bestGamePoints)
                            }
                        )
                    }
                )
            }
        }

    private fun deserializeSeasonLogsJsonArray(arr: JSONArray?): List<PlayerSeasonLogEntry> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val statsObj = o.optJSONObject("stats")
            val awardsArr = o.optJSONArray("awards")
            val awards = if (awardsArr != null) {
                (0 until awardsArr.length()).mapNotNull { aIdx -> awardsArr.optString(aIdx).takeIf { it.isNotBlank() } }
            } else emptyList()
            PlayerSeasonLogEntry(
                year = o.optInt("year", 2026),
                teamName = o.optString("teamName", ""),
                leagueName = o.optString("leagueName", "Apex Premier League"),
                gamesPlayed = o.optInt("gamesPlayed", 14),
                stats = PlayerSeasonStatsSnapshot(
                    points = statsObj?.optInt("points", 0) ?: 0,
                    rebounds = statsObj?.optInt("rebounds", 0) ?: 0,
                    assists = statsObj?.optInt("assists", 0) ?: 0,
                    stealsBlocks = statsObj?.optInt("stealsBlocks", 0) ?: 0,
                    bestGamePoints = statsObj?.optInt("bestGamePoints", 0) ?: 0
                ),
                awards = awards,
                isRivalLeague = o.optBoolean("isRivalLeague", false),
                isTaintedSeason = o.optBoolean("isTaintedSeason", false),
                taintReason = o.optString("taintReason", "").takeIf { it.isNotBlank() }
            )
        }
    }

    private fun serializeMilestonesJsonArray(milestones: List<PlayerCareerMilestone>): JSONArray =
        JSONArray().apply {
            milestones.forEach { ms ->
                put(
                    JSONObject().apply {
                        put("id", ms.id)
                        put("year", ms.year)
                        ms.week?.let { put("week", it) }
                        put("type", ms.type.name)
                        put("title", ms.title)
                        put("detail", ms.detail)
                        put("teamName", ms.teamName)
                        put("leagueName", ms.leagueName)
                    }
                )
            }
        }

    private fun deserializeMilestonesJsonArray(arr: JSONArray?): List<PlayerCareerMilestone> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val msType = runCatching { MilestoneType.valueOf(o.optString("type", MilestoneType.DRAFTED.name)) }
                .getOrDefault(MilestoneType.DRAFTED)
            PlayerCareerMilestone(
                id = o.optString("id", "ms_$idx"),
                year = o.optInt("year", 2026),
                week = if (o.has("week")) o.optInt("week") else null,
                type = msType,
                title = o.optString("title", ""),
                detail = o.optString("detail", ""),
                teamName = o.optString("teamName", ""),
                leagueName = o.optString("leagueName", "Apex Premier League")
            )
        }
    }

    fun savePlayerCareerArchive(
        playerCareers: Map<String, PlayerCareerProfile>,
        hallOfFame: List<HallOfFameInductee>,
        recordBook: LeagueRecordBook,
        countRivalLeagueSeasonsInHof: Boolean
    ) {
        val root = JSONObject().apply {
            put("countRivalLeagueSeasonsInHof", countRivalLeagueSeasonsInHof)
            put(
                "playerCareers",
                JSONArray().apply {
                    playerCareers.values.forEach { prof ->
                        put(
                            JSONObject().apply {
                                put("playerId", prof.playerId)
                                put("playerName", prof.playerName)
                                put("position", prof.position)
                                put("archetype", prof.archetype)
                                put("draftYear", prof.draftYear)
                                put("draftPick", prof.draftPick)
                                put("age", prof.age)
                                put("currentOverall", prof.currentOverall)
                                put("peakOverall", prof.peakOverall)
                                put("currentTeamId", prof.currentTeamId)
                                put("currentTeamName", prof.currentTeamName)
                                put("currentLeagueName", prof.currentLeagueName)
                                put("isRetired", prof.isRetired)
                                prof.retiredYear?.let { put("retiredYear", it) }
                                put("isHallOfFamer", prof.isHallOfFamer)
                                prof.hallOfFameInductionYear?.let { put("hallOfFameInductionYear", it) }
                                put("inRivalLeague", prof.inRivalLeague)
                                put("isGenerational", prof.isGenerational)
                                put("mediaHype", prof.mediaHype)
                                put("seasonLogs", serializeSeasonLogsJsonArray(prof.seasonLogs))
                                put("milestones", serializeMilestonesJsonArray(prof.milestones))
                            }
                        )
                    }
                }
            )
            put(
                "hallOfFame",
                JSONArray().apply {
                    hallOfFame.forEach { h ->
                        put(
                            JSONObject().apply {
                                put("id", h.id)
                                put("playerId", h.playerId)
                                put("name", h.name)
                                put("inductionYear", h.inductionYear)
                                put("position", h.position)
                                put("primaryFranchiseId", h.primaryFranchiseId)
                                put("primaryFranchiseName", h.primaryFranchiseName)
                                put("careerPoints", h.careerPoints)
                                put("careerRebounds", h.careerRebounds)
                                put("careerAssists", h.careerAssists)
                                put("gamesPlayed", h.gamesPlayed)
                                put("championships", h.championships)
                                put("weeklyHonors", h.weeklyHonors)
                                put("peakRating", h.peakRating)
                                put("legacyTier", h.legacyTier)
                                put("bio", h.bio)
                                put("inductionQuote", h.inductionQuote)
                            }
                        )
                    }
                }
            )
            fun recordEntriesToJson(entries: List<RecordEntry>) = JSONArray().apply {
                entries.forEach { r ->
                    put(
                        JSONObject().apply {
                            put("id", r.id)
                            put("category", r.category.name)
                            put("recordTitle", r.recordTitle)
                            put("holderName", r.holderName)
                            put("teamName", r.teamName)
                            put("valueDisplay", r.valueDisplay)
                            put("numericValue", r.numericValue)
                            put("contextLabel", r.contextLabel)
                            put("isActiveEraRecord", r.isActiveEraRecord)
                            put("isPlayoffRecord", r.isPlayoffRecord)
                            put("isVoided", r.isVoided)
                            r.voidReason?.let { put("voidReason", it) }
                        }
                    )
                }
            }
            put(
                "recordBook",
                JSONObject().apply {
                    put("playerGameRecords", recordEntriesToJson(recordBook.playerGameRecords))
                    put("playerSeasonRecords", recordEntriesToJson(recordBook.playerSeasonRecords))
                    put("playerCareerRecords", recordEntriesToJson(recordBook.playerCareerRecords))
                    put("franchiseGameRecords", recordEntriesToJson(recordBook.franchiseGameRecords))
                    put("franchiseSeasonRecords", recordEntriesToJson(recordBook.franchiseSeasonRecords))
                    put("recentRecordBrokenAlerts", JSONArray(recordBook.recentRecordBrokenAlerts))
                }
            )
        }
        settingsPrefs.edit { putString("player_career_archive_json", root.toString()) }
    }

    fun loadPlayerCareerArchive(): PersistedCareerArchive? {
        val raw = settingsPrefs.getString("player_career_archive_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val countRival = root.optBoolean("countRivalLeagueSeasonsInHof", false)
            val careersArr = root.optJSONArray("playerCareers")
            val careersMap = linkedMapOf<String, PlayerCareerProfile>()
            if (careersArr != null) {
                for (i in 0 until careersArr.length()) {
                    val o = careersArr.optJSONObject(i) ?: continue
                    val pId = o.optString("playerId", "").ifBlank { continue }
                    careersMap[pId] = PlayerCareerProfile(
                        playerId = pId,
                        playerName = o.optString("playerName", "Player"),
                        position = o.optString("position", "G"),
                        archetype = o.optString("archetype", "Two-Way Star"),
                        draftYear = o.optInt("draftYear", 2024),
                        draftPick = o.optInt("draftPick", 0),
                        age = o.optInt("age", 25),
                        currentOverall = o.optInt("currentOverall", 78),
                        peakOverall = o.optInt("peakOverall", 80),
                        currentTeamId = o.optString("currentTeamId", ""),
                        currentTeamName = o.optString("currentTeamName", "Free Agent"),
                        currentLeagueName = o.optString("currentLeagueName", "Apex Premier League"),
                        isRetired = o.optBoolean("isRetired", false),
                        retiredYear = if (o.has("retiredYear")) o.optInt("retiredYear") else null,
                        isHallOfFamer = o.optBoolean("isHallOfFamer", false),
                        hallOfFameInductionYear = if (o.has("hallOfFameInductionYear")) o.optInt("hallOfFameInductionYear") else null,
                        inRivalLeague = o.optBoolean("inRivalLeague", false),
                        isGenerational = o.optBoolean("isGenerational", false),
                        mediaHype = o.optInt("mediaHype", 55),
                        seasonLogs = deserializeSeasonLogsJsonArray(o.optJSONArray("seasonLogs")),
                        milestones = deserializeMilestonesJsonArray(o.optJSONArray("milestones"))
                    )
                }
            }
            val hofArr = root.optJSONArray("hallOfFame")
            val hofList = if (hofArr != null) {
                (0 until hofArr.length()).mapNotNull { i ->
                    val o = hofArr.optJSONObject(i) ?: return@mapNotNull null
                    HallOfFameInductee(
                        id = o.optString("id", "hof_$i"),
                        playerId = o.optString("playerId", ""),
                        name = o.optString("name", ""),
                        inductionYear = o.optInt("inductionYear", 2026),
                        position = o.optString("position", "G"),
                        primaryFranchiseId = o.optString("primaryFranchiseId", ""),
                        primaryFranchiseName = o.optString("primaryFranchiseName", ""),
                        careerPoints = o.optInt("careerPoints", 0),
                        careerRebounds = o.optInt("careerRebounds", 0),
                        careerAssists = o.optInt("careerAssists", 0),
                        gamesPlayed = o.optInt("gamesPlayed", 0),
                        championships = o.optInt("championships", 0),
                        weeklyHonors = o.optInt("weeklyHonors", 0),
                        peakRating = o.optInt("peakRating", 88),
                        legacyTier = o.optString("legacyTier", "Hall of Fame Legend"),
                        bio = o.optString("bio", ""),
                        inductionQuote = o.optString("inductionQuote", "")
                    )
                }
            } else emptyList()

            fun jsonToRecordEntries(arr: JSONArray?): List<RecordEntry> {
                if (arr == null) return emptyList()
                return (0 until arr.length()).mapNotNull { idx ->
                    val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val cat = runCatching { RecordCategory.valueOf(o.optString("category")) }
                        .getOrDefault(RecordCategory.PLAYER_GAME)
                    RecordEntry(
                        id = o.optString("id", "rec_$idx"),
                        category = cat,
                        recordTitle = o.optString("recordTitle", ""),
                        holderName = o.optString("holderName", ""),
                        teamName = o.optString("teamName", ""),
                        valueDisplay = o.optString("valueDisplay", ""),
                        numericValue = o.optDouble("numericValue", 0.0),
                        contextLabel = o.optString("contextLabel", ""),
                        isActiveEraRecord = o.optBoolean("isActiveEraRecord", false),
                        isPlayoffRecord = o.optBoolean("isPlayoffRecord", false),
                        isVoided = o.optBoolean("isVoided", false),
                        voidReason = o.optString("voidReason", "").takeIf { it.isNotBlank() }
                    )
                }
            }
            val rbObj = root.optJSONObject("recordBook")
            val recordBook = if (rbObj != null) {
                val alertsArr = rbObj.optJSONArray("recentRecordBrokenAlerts")
                val alerts = if (alertsArr != null) {
                    (0 until alertsArr.length()).mapNotNull { idx -> alertsArr.optString(idx).takeIf { it.isNotBlank() } }
                } else emptyList()
                LeagueRecordBook(
                    playerGameRecords = jsonToRecordEntries(rbObj.optJSONArray("playerGameRecords")),
                    playerSeasonRecords = jsonToRecordEntries(rbObj.optJSONArray("playerSeasonRecords")),
                    playerCareerRecords = jsonToRecordEntries(rbObj.optJSONArray("playerCareerRecords")),
                    franchiseGameRecords = jsonToRecordEntries(rbObj.optJSONArray("franchiseGameRecords")),
                    franchiseSeasonRecords = jsonToRecordEntries(rbObj.optJSONArray("franchiseSeasonRecords")),
                    recentRecordBrokenAlerts = alerts
                )
            } else null

            PersistedCareerArchive(
                playerCareers = careersMap,
                hallOfFame = hofList,
                recordBook = recordBook,
                countRivalLeagueSeasonsInHof = countRival
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveHeadCoachingState(state: HeadCoachingSystemState) {
        val root = JSONObject().apply {
            put("lastScandalTriggeredYear", state.lastScandalTriggeredYear)
            put("sponsorTrustBonusScore", state.sponsorTrustBonusScore)
            put("lastHeadline", state.lastHeadline)
            put("deferredRuleIdsForOffseason", JSONArray(state.deferredRuleIdsForOffseason))
            put("loopholeTriggeredRuleIds", JSONArray(state.loopholeTriggeredRuleIds.toList()))
            state.activeRuleLoophole?.let { ev ->
                put("activeRuleLoophole", serializeLoopholeEvent(ev))
            }
            state.activeCoachingScandal?.let { sc ->
                put("activeCoachingScandal", serializeScandalEvent(sc))
            }
            put("loopholeHistory", JSONArray().apply {
                state.loopholeHistory.forEach { put(serializeLoopholeEvent(it)) }
            })
            put("scandalHistory", JSONArray().apply {
                state.scandalHistory.forEach { put(serializeScandalEvent(it)) }
            })
            put("lastOffseasonTurnover", JSONArray().apply {
                state.lastOffseasonTurnover.forEach { tr ->
                    put(JSONObject().apply {
                        put("franchiseId", tr.franchiseId)
                        put("franchiseName", tr.franchiseName)
                        put("teamRecord", tr.teamRecord)
                        put("winPct", tr.winPct)
                        put("firedCoachName", tr.firedCoachName)
                        put("firedCoachScheme", tr.firedCoachScheme.name)
                        put("firedCoachReputation", tr.firedCoachReputation)
                        put("wasRotatedFromPool", tr.wasRotatedFromPool)
                        put("headline", tr.headline)
                        put("hiredCoach", JSONObject().apply {
                            put("id", tr.hiredCoach.id)
                            put("name", tr.hiredCoach.name)
                            put("scheme", tr.hiredCoach.scheme.name)
                            put("reputation", tr.hiredCoach.reputation)
                            put("scandalRisk", tr.hiredCoach.scandalRisk)
                            put("yearsWithTeam", tr.hiredCoach.yearsWithTeam)
                            put("isSuspended", tr.hiredCoach.isSuspended)
                            put("suspendedGamesRemaining", tr.hiredCoach.suspendedGamesRemaining)
                        })
                    })
                }
            })
        }
        settingsPrefs.edit { putString("head_coaching_state_json", root.toString()) }
    }

    fun loadHeadCoachingState(): HeadCoachingSystemState? {
        val raw = settingsPrefs.getString("head_coaching_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val deferredArr = root.optJSONArray("deferredRuleIdsForOffseason")
            val deferredList = if (deferredArr != null) {
                (0 until deferredArr.length()).mapNotNull { deferredArr.optString(it).takeIf { s -> s.isNotBlank() } }
            } else emptyList()
            val triggeredArr = root.optJSONArray("loopholeTriggeredRuleIds")
            val triggeredSet = if (triggeredArr != null) {
                (0 until triggeredArr.length()).mapNotNull { triggeredArr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
            } else emptySet()
            val loopholeHistoryArr = root.optJSONArray("loopholeHistory")
            val loopholeHistory = if (loopholeHistoryArr != null) {
                (0 until loopholeHistoryArr.length()).mapNotNull { loopholeHistoryArr.optJSONObject(it)?.let(::deserializeLoopholeEvent) }
            } else emptyList()
            val scandalHistoryArr = root.optJSONArray("scandalHistory")
            val scandalHistory = if (scandalHistoryArr != null) {
                (0 until scandalHistoryArr.length()).mapNotNull { scandalHistoryArr.optJSONObject(it)?.let(::deserializeScandalEvent) }
            } else emptyList()
            val turnoverArr = root.optJSONArray("lastOffseasonTurnover")
            val turnovers = if (turnoverArr != null) {
                (0 until turnoverArr.length()).mapNotNull { idx ->
                    val o = turnoverArr.optJSONObject(idx) ?: return@mapNotNull null
                    val hc = o.optJSONObject("hiredCoach") ?: return@mapNotNull null
                    CoachTurnoverRecord(
                        franchiseId = o.optString("franchiseId", ""),
                        franchiseName = o.optString("franchiseName", ""),
                        teamRecord = o.optString("teamRecord", "0-0"),
                        winPct = o.optDouble("winPct", 0.5),
                        firedCoachName = o.optString("firedCoachName", ""),
                        firedCoachScheme = CoachingScheme.fromKey(o.optString("firedCoachScheme")),
                        firedCoachReputation = o.optInt("firedCoachReputation", 72),
                        hiredCoach = HeadCoach(
                            id = hc.optString("id", "coach_hired_$idx"),
                            name = hc.optString("name", "Head Coach"),
                            scheme = CoachingScheme.fromKey(hc.optString("scheme")),
                            reputation = hc.optInt("reputation", 74),
                            scandalRisk = hc.optInt("scandalRisk", 20),
                            yearsWithTeam = hc.optInt("yearsWithTeam", 1),
                            isSuspended = hc.optBoolean("isSuspended", false),
                            suspendedGamesRemaining = hc.optInt("suspendedGamesRemaining", 0)
                        ),
                        wasRotatedFromPool = o.optBoolean("wasRotatedFromPool", false),
                        headline = o.optString("headline", "")
                    )
                }
            } else emptyList()

            HeadCoachingSystemState(
                activeRuleLoophole = root.optJSONObject("activeRuleLoophole")?.let(::deserializeLoopholeEvent),
                activeCoachingScandal = root.optJSONObject("activeCoachingScandal")?.let(::deserializeScandalEvent),
                loopholeHistory = loopholeHistory,
                scandalHistory = scandalHistory,
                deferredRuleIdsForOffseason = deferredList,
                loopholeTriggeredRuleIds = triggeredSet,
                lastScandalTriggeredYear = root.optInt("lastScandalTriggeredYear", 0),
                lastOffseasonTurnover = turnovers,
                sponsorTrustBonusScore = root.optInt("sponsorTrustBonusScore", 0),
                lastHeadline = root.optString("lastHeadline", "Head coaching staffs active across all franchises.")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun serializeLoopholeEvent(ev: CoachRuleLoopholeEvent): JSONObject = JSONObject().apply {
        put("id", ev.id)
        put("ruleId", ev.ruleId)
        put("ruleTitle", ev.ruleTitle)
        put("exploitDetail", ev.exploitDetail)
        put("coachId", ev.coachId)
        put("coachName", ev.coachName)
        put("coachScheme", ev.coachScheme.name)
        put("franchiseId", ev.franchiseId)
        put("franchiseName", ev.franchiseName)
        put("seasonYear", ev.seasonYear)
        put("weekNumber", ev.weekNumber)
        put("isResolved", ev.isResolved)
        ev.chosenAction?.let { put("chosenAction", it.name) }
        put("resolutionNote", ev.resolutionNote)
    }

    private fun deserializeLoopholeEvent(o: JSONObject): CoachRuleLoopholeEvent = CoachRuleLoopholeEvent(
        id = o.optString("id", ""),
        ruleId = o.optString("ruleId", ""),
        ruleTitle = o.optString("ruleTitle", ""),
        exploitDetail = o.optString("exploitDetail", ""),
        coachId = o.optString("coachId", ""),
        coachName = o.optString("coachName", ""),
        coachScheme = CoachingScheme.fromKey(o.optString("coachScheme")),
        franchiseId = o.optString("franchiseId", ""),
        franchiseName = o.optString("franchiseName", ""),
        seasonYear = o.optInt("seasonYear", 2026),
        weekNumber = o.optInt("weekNumber", 1),
        isResolved = o.optBoolean("isResolved", false),
        chosenAction = o.optString("chosenAction", "").takeIf { it.isNotBlank() }?.let {
            runCatching { RuleLoopholeChoice.valueOf(it) }.getOrNull()
        },
        resolutionNote = o.optString("resolutionNote", "")
    )

    private fun serializeScandalEvent(sc: CoachingScandalEvent): JSONObject = JSONObject().apply {
        put("id", sc.id)
        put("scandalType", sc.scandalType.name)
        put("headline", sc.headline)
        put("description", sc.description)
        put("coachId", sc.coachId)
        put("coachName", sc.coachName)
        put("coachScheme", sc.coachScheme.name)
        put("scandalRiskAtTrigger", sc.scandalRiskAtTrigger)
        put("franchiseId", sc.franchiseId)
        put("franchiseName", sc.franchiseName)
        put("seasonYear", sc.seasonYear)
        put("weekNumber", sc.weekNumber)
        put("isResolved", sc.isResolved)
        sc.chosenAction?.let { put("chosenAction", it.name) }
        put("resolutionNote", sc.resolutionNote)
    }

    private fun deserializeScandalEvent(o: JSONObject): CoachingScandalEvent = CoachingScandalEvent(
        id = o.optString("id", ""),
        scandalType = runCatching { CoachingScandalType.valueOf(o.optString("scandalType")) }
            .getOrDefault(CoachingScandalType.SIGN_STEALING),
        headline = o.optString("headline", ""),
        description = o.optString("description", ""),
        coachId = o.optString("coachId", ""),
        coachName = o.optString("coachName", ""),
        coachScheme = CoachingScheme.fromKey(o.optString("coachScheme")),
        scandalRiskAtTrigger = o.optInt("scandalRiskAtTrigger", 30),
        franchiseId = o.optString("franchiseId", ""),
        franchiseName = o.optString("franchiseName", ""),
        seasonYear = o.optInt("seasonYear", 2026),
        weekNumber = o.optInt("weekNumber", 1),
        isResolved = o.optBoolean("isResolved", false),
        chosenAction = o.optString("chosenAction", "").takeIf { it.isNotBlank() }?.let {
            runCatching { CoachingScandalChoice.valueOf(it) }.getOrNull()
        },
        resolutionNote = o.optString("resolutionNote", "")
    )

    fun saveLeagueReceivershipState(state: LeagueReceivershipState) {
        val root = JSONObject().apply {
            put("lastHeadline", state.lastHeadline)
            put("isFiredForConflictOfInterest", state.isFiredForConflictOfInterest)
            state.firedSummaryHeadline?.let { put("firedSummaryHeadline", it) }
            state.showInterimOwnerFranchiseId?.let { put("showInterimOwnerFranchiseId", it) }
            put("triggeredReasonYears", JSONArray(state.triggeredReasonYears.toList()))
            put("lotteryConflictAppliedYears", JSONArray(state.lotteryConflictAppliedYears.toList()))
            put("saleHistory", JSONArray(state.saleHistory))
            state.activeTakeoverCrisis?.let { crisis ->
                put("activeTakeoverCrisis", JSONObject().apply {
                    put("id", crisis.id)
                    put("franchiseId", crisis.franchiseId)
                    put("franchiseName", crisis.franchiseName)
                    put("cityName", crisis.cityName)
                    put("ownerName", crisis.ownerName)
                    put("reason", crisis.reason.name)
                    put("seasonYear", crisis.seasonYear)
                    put("weekNumber", crisis.weekNumber)
                    put("upfrontTakeoverCostMillions", crisis.upfrontTakeoverCostMillions)
                    put("weeklyOperatingLossMillions", crisis.weeklyOperatingLossMillions)
                    put("weeklyOwnerApprovalDrain", crisis.weeklyOwnerApprovalDrain)
                    put("headline", crisis.headline)
                    put("description", crisis.description)
                })
            }
            val recArray = JSONArray()
            state.recordsByFranchiseId.values.forEach { rec ->
                recArray.put(JSONObject().apply {
                    put("franchiseId", rec.franchiseId)
                    put("franchiseName", rec.franchiseName)
                    put("reason", rec.reason.name)
                    put("startedYear", rec.startedYear)
                    put("startedWeek", rec.startedWeek)
                    put("weeksInReceivership", rec.weeksInReceivership)
                    put("auctionTargetWeeks", rec.auctionTargetWeeks)
                    put("payrollSlashed", rec.payrollSlashed)
                    put("saleValueMultiplier", rec.saleValueMultiplier)
                    put("cumulativeOperatingLossMillions", rec.cumulativeOperatingLossMillions)
                    put("poachCheckAttempted", rec.poachCheckAttempted)
                    put("conflictMeter", rec.conflictMeter)
                    put("weeksHeld", rec.weeksHeld)
                    put("hasBlindTrust", rec.hasBlindTrust)
                    put("recusedFromDraftLottery", rec.recusedFromDraftLottery)
                })
            }
            put("records", recArray)
            state.activeBlockbusterVeto?.let { veto ->
                put("activeBlockbusterVeto", JSONObject().apply {
                    put("id", veto.id)
                    put("receivershipFranchiseId", veto.receivershipFranchiseId)
                    put("receivershipFranchiseName", veto.receivershipFranchiseName)
                    put("starPlayerId", veto.starPlayerId)
                    put("starPlayerName", veto.starPlayerName)
                    put("starPlayerPosition", veto.starPlayerPosition)
                    put("starPlayerOvr", veto.starPlayerOvr)
                    put("poachingFranchiseId", veto.poachingFranchiseId)
                    put("poachingFranchiseName", veto.poachingFranchiseName)
                    put("seasonYear", veto.seasonYear)
                    put("weekNumber", veto.weekNumber)
                    put("offerSummary", veto.offerSummary)
                    put("headline", veto.headline)
                })
            }
            state.activeSaleAuction?.let { auction ->
                put("activeSaleAuction", JSONObject().apply {
                    put("id", auction.id)
                    put("franchiseId", auction.franchiseId)
                    put("franchiseName", auction.franchiseName)
                    put("currentCityId", auction.currentCityId)
                    put("currentCityName", auction.currentCityName)
                    put("weeksInReceivership", auction.weeksInReceivership)
                    put("saleValueMultiplier", auction.saleValueMultiplier)
                    put("payrollSlashed", auction.payrollSlashed)
                    auction.selectedRelocationCityId?.let { put("selectedRelocationCityId", it) }
                    put("seasonYear", auction.seasonYear)
                    put("weekNumber", auction.weekNumber)
                    val cityArr = JSONArray()
                    auction.relocationCityOptions.forEach { opt ->
                        cityArr.put(JSONObject().apply {
                            put("cityId", opt.cityId)
                            put("cityName", opt.cityName)
                            put("regionLabel", opt.regionLabel)
                            put("populationMillions", opt.populationMillions)
                            put("arenaCapacity", opt.arenaCapacity)
                        })
                    }
                    put("relocationCityOptions", cityArr)
                })
            }
            state.activeTribunal?.let { t ->
                put("activeTribunal", JSONObject().apply {
                    put("id", t.id)
                    put("franchiseId", t.franchiseId)
                    put("franchiseName", t.franchiseName)
                    put("triggerReasonHeadline", t.triggerReasonHeadline)
                    put("conflictMeterAtTrigger", t.conflictMeterAtTrigger)
                    put("weeksHeldAtTrigger", t.weeksHeldAtTrigger)
                    put("fullSeasonWeeks", t.fullSeasonWeeks)
                    put("smallMarketApproval", t.smallMarketApproval)
                    put("bigMarketApproval", t.bigMarketApproval)
                    put("votesToRetain", t.votesToRetain)
                    put("votesToFire", t.votesToFire)
                    put("totalVotingOwners", t.totalVotingOwners)
                    put("survivalScore", t.survivalScore)
                    put("thresholdScore", t.thresholdScore)
                    put("survivedVote", t.survivedVote)
                    put("canAffordBribe", t.canAffordBribe)
                    put("bribeCostMillions", t.bribeCostMillions)
                    put("seasonYear", t.seasonYear)
                    put("weekNumber", t.weekNumber)
                })
            }
        }
        settingsPrefs.edit { putString("league_receivership_state_json", root.toString()) }
    }

    fun loadLeagueReceivershipState(): LeagueReceivershipState? {
        val raw = settingsPrefs.getString("league_receivership_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val crisisObj = root.optJSONObject("activeTakeoverCrisis")
            val crisis = crisisObj?.let { o ->
                LeagueTakeoverCrisisEvent(
                    id = o.optString("id", ""),
                    franchiseId = o.optString("franchiseId", ""),
                    franchiseName = o.optString("franchiseName", ""),
                    cityName = o.optString("cityName", ""),
                    ownerName = o.optString("ownerName", ""),
                    reason = runCatching {
                        ReceivershipTriggerReason.valueOf(o.optString("reason"))
                    }.getOrDefault(ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    upfrontTakeoverCostMillions = o.optLong("upfrontTakeoverCostMillions", LeagueReceivershipEngine.TAKEOVER_COST_MILLIONS),
                    weeklyOperatingLossMillions = o.optLong("weeklyOperatingLossMillions", LeagueReceivershipEngine.WEEKLY_OPERATING_LOSS_MILLIONS),
                    weeklyOwnerApprovalDrain = o.optInt("weeklyOwnerApprovalDrain", LeagueReceivershipEngine.WEEKLY_OWNER_APPROVAL_DRAIN),
                    headline = o.optString("headline", ""),
                    description = o.optString("description", "")
                )
            }
            val recordsMap = mutableMapOf<String, FranchiseReceivershipRecord>()
            val recArr = root.optJSONArray("records")
            if (recArr != null) {
                for (i in 0 until recArr.length()) {
                    val o = recArr.optJSONObject(i) ?: continue
                    val fId = o.optString("franchiseId", "").ifBlank { continue }
                    recordsMap[fId] = FranchiseReceivershipRecord(
                        franchiseId = fId,
                        franchiseName = o.optString("franchiseName", ""),
                        reason = runCatching {
                            ReceivershipTriggerReason.valueOf(o.optString("reason"))
                        }.getOrDefault(ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL),
                        startedYear = o.optInt("startedYear", 2026),
                        startedWeek = o.optInt("startedWeek", 1),
                        weeksInReceivership = o.optInt("weeksInReceivership", 0),
                        auctionTargetWeeks = o.optInt("auctionTargetWeeks", 10),
                        payrollSlashed = o.optBoolean("payrollSlashed", false),
                        saleValueMultiplier = o.optDouble("saleValueMultiplier", 1.0),
                        cumulativeOperatingLossMillions = o.optLong("cumulativeOperatingLossMillions", LeagueReceivershipEngine.TAKEOVER_COST_MILLIONS),
                        poachCheckAttempted = o.optBoolean("poachCheckAttempted", false),
                        conflictMeter = o.optDouble("conflictMeter", 0.0).let { if (it.isNaN()) 0.0 else it.coerceIn(0.0, 100.0) },
                        weeksHeld = o.optInt("weeksHeld", o.optInt("weeksInReceivership", 0)).coerceAtLeast(0),
                        hasBlindTrust = o.optBoolean("hasBlindTrust", false),
                        recusedFromDraftLottery = o.optBoolean("recusedFromDraftLottery", false)
                    )
                }
            }
            val vetoObj = root.optJSONObject("activeBlockbusterVeto")
            val veto = vetoObj?.let { o ->
                BlockbusterTradeVetoEvent(
                    id = o.optString("id", ""),
                    receivershipFranchiseId = o.optString("receivershipFranchiseId", ""),
                    receivershipFranchiseName = o.optString("receivershipFranchiseName", ""),
                    starPlayerId = o.optString("starPlayerId", ""),
                    starPlayerName = o.optString("starPlayerName", ""),
                    starPlayerPosition = o.optString("starPlayerPosition", ""),
                    starPlayerOvr = o.optInt("starPlayerOvr", 85),
                    poachingFranchiseId = o.optString("poachingFranchiseId", ""),
                    poachingFranchiseName = o.optString("poachingFranchiseName", ""),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    offerSummary = o.optString("offerSummary", ""),
                    headline = o.optString("headline", "")
                )
            }
            val auctionObj = root.optJSONObject("activeSaleAuction")
            val auction = auctionObj?.let { o ->
                val cityArr = o.optJSONArray("relocationCityOptions")
                val options = if (cityArr != null) {
                    (0 until cityArr.length()).mapNotNull { idx ->
                        val cObj = cityArr.optJSONObject(idx) ?: return@mapNotNull null
                        RelocationBuyerCityOption(
                            cityId = cObj.optString("cityId", ""),
                            cityName = cObj.optString("cityName", ""),
                            regionLabel = cObj.optString("regionLabel", ""),
                            populationMillions = cObj.optDouble("populationMillions", 2.0),
                            arenaCapacity = cObj.optInt("arenaCapacity", 20000)
                        )
                    }
                } else emptyList()
                FranchiseSaleAuctionSession(
                    id = o.optString("id", ""),
                    franchiseId = o.optString("franchiseId", ""),
                    franchiseName = o.optString("franchiseName", ""),
                    currentCityId = o.optString("currentCityId", ""),
                    currentCityName = o.optString("currentCityName", ""),
                    weeksInReceivership = o.optInt("weeksInReceivership", 8),
                    saleValueMultiplier = o.optDouble("saleValueMultiplier", 1.0),
                    payrollSlashed = o.optBoolean("payrollSlashed", false),
                    selectedRelocationCityId = o.optString("selectedRelocationCityId", "").takeIf { it.isNotBlank() },
                    relocationCityOptions = options,
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1)
                )
            }
            val tribunalObj = root.optJSONObject("activeTribunal")
            val tribunal = tribunalObj?.let { o ->
                OwnerNoConfidenceTribunal(
                    id = o.optString("id", ""),
                    franchiseId = o.optString("franchiseId", ""),
                    franchiseName = o.optString("franchiseName", ""),
                    triggerReasonHeadline = o.optString("triggerReasonHeadline", ""),
                    conflictMeterAtTrigger = o.optDouble("conflictMeterAtTrigger", 100.0).let { if (it.isNaN()) 100.0 else it },
                    weeksHeldAtTrigger = o.optInt("weeksHeldAtTrigger", 17),
                    fullSeasonWeeks = o.optInt("fullSeasonWeeks", 16),
                    smallMarketApproval = o.optInt("smallMarketApproval", 50),
                    bigMarketApproval = o.optInt("bigMarketApproval", 50),
                    votesToRetain = o.optInt("votesToRetain", 4),
                    votesToFire = o.optInt("votesToFire", 7),
                    totalVotingOwners = o.optInt("totalVotingOwners", 11),
                    survivalScore = o.optInt("survivalScore", 40),
                    thresholdScore = o.optInt("thresholdScore", LeagueReceivershipEngine.TRIBUNAL_SURVIVAL_THRESHOLD),
                    survivedVote = o.optBoolean("survivedVote", false),
                    canAffordBribe = o.optBoolean("canAffordBribe", true),
                    bribeCostMillions = o.optLong("bribeCostMillions", LeagueReceivershipEngine.EMERGENCY_DIVIDEND_BRIBE_MILLIONS),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1)
                )
            }
            val triggeredArr = root.optJSONArray("triggeredReasonYears")
            val triggeredSet = if (triggeredArr != null) {
                (0 until triggeredArr.length()).mapNotNull { triggeredArr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
            } else emptySet()
            val lotteryYearsArr = root.optJSONArray("lotteryConflictAppliedYears")
            val lotteryYearsSet = if (lotteryYearsArr != null) {
                (0 until lotteryYearsArr.length()).map { lotteryYearsArr.optInt(it, -1) }.filter { it > 0 }.toSet()
            } else emptySet()
            val historyArr = root.optJSONArray("saleHistory")
            val saleHistory = if (historyArr != null) {
                (0 until historyArr.length()).mapNotNull { historyArr.optString(it).takeIf { s -> s.isNotBlank() } }
            } else emptyList()
            LeagueReceivershipState(
                activeTakeoverCrisis = crisis,
                recordsByFranchiseId = recordsMap,
                activeBlockbusterVeto = veto,
                activeSaleAuction = auction,
                activeTribunal = tribunal,
                isFiredForConflictOfInterest = root.optBoolean("isFiredForConflictOfInterest", false),
                firedSummaryHeadline = root.optString("firedSummaryHeadline", "").takeIf { it.isNotBlank() },
                showInterimOwnerFranchiseId = root.optString("showInterimOwnerFranchiseId", "").takeIf { it.isNotBlank() },
                triggeredReasonYears = triggeredSet,
                lotteryConflictAppliedYears = lotteryYearsSet,
                saleHistory = saleHistory,
                lastHeadline = root.optString("lastHeadline", "All member franchises are privately capitalized.")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun savePlayoffSystemState(state: PlayoffSystemState) {
        val root = JSONObject().apply {
            put("seriesFormat", state.seriesFormat.name)
            put("asymmetricConferenceRulesEnabled", state.asymmetricConferenceRulesEnabled)
            state.selectedHostBidId?.let { put("selectedHostBidId", it) }
            put("hostCityBidSeasonYear", state.hostCityBidSeasonYear)
            put("superBowlByeWeeksRemaining", state.superBowlByeWeeksRemaining)
            state.superBowlByeCompletedForYear?.let { put("superBowlByeCompletedForYear", it) }
            state.halftimeChoiceResolved?.let { put("halftimeChoiceResolved", it.name) }
            put("halftimeControversyTriggered", state.halftimeControversyTriggered)
            put("lastSuperBowlSnowGame", state.lastSuperBowlSnowGame)
            put("totalPlayoffGateMillionsThisSeason", state.totalPlayoffGateMillionsThisSeason)
            put("totalPlayoffTvJackpotMillionsThisSeason", state.totalPlayoffTvJackpotMillionsThisSeason)
            put("lastSummary", state.lastSummary)

            val bidsArr = JSONArray()
            state.hostCityBids.forEach { b ->
                bidsArr.put(JSONObject().apply {
                    put("id", b.id)
                    put("seasonYear", b.seasonYear)
                    put("cityId", b.cityId)
                    put("cityName", b.cityName)
                    put("country", b.country)
                    put("stadiumName", b.stadiumName)
                    put("capacity", b.capacity)
                    put("archetype", b.archetype.name)
                    put("cashBonusMillions", b.cashBonusMillions)
                    put("snowGameChancePct", b.snowGameChancePct)
                    put("travelFatiguePenalty", b.travelFatiguePenalty)
                    put("hospitalityScore", b.hospitalityScore)
                    put("turfAndClimateFactor", b.turfAndClimateFactor)
                    put("bidPitch", b.bidPitch)
                })
            }
            put("hostCityBids", bidsArr)

            state.activeHalftimeAdEvent?.let { h ->
                put("activeHalftimeAdEvent", JSONObject().apply {
                    put("id", h.id)
                    put("seasonYear", h.seasonYear)
                    put("hostCityName", h.hostCityName)
                    put("stadiumName", h.stadiumName)
                    put("homeTeamId", h.homeTeamId)
                    put("homeTeamName", h.homeTeamName)
                    put("awayTeamId", h.awayTeamId)
                    put("awayTeamName", h.awayTeamName)
                    put("artistHeadline", h.artistHeadline)
                    put("adInventoryPitch", h.adInventoryPitch)
                    put("isResolved", h.isResolved)
                    h.chosenOption?.let { put("chosenOption", it.name) }
                    put("controversyTriggered", h.controversyTriggered)
                    put("resolutionSummary", h.resolutionSummary)
                })
            }

            val seriesArr = JSONArray()
            state.activeSeries.forEach { s ->
                seriesArr.put(JSONObject().apply {
                    put("seriesId", s.seriesId)
                    put("roundName", s.roundName)
                    put("roundIndex", s.roundIndex)
                    put("higherSeedId", s.higherSeedId)
                    put("higherSeedName", s.higherSeedName)
                    put("lowerSeedId", s.lowerSeedId)
                    put("lowerSeedName", s.lowerSeedName)
                    put("higherSeedWins", s.higherSeedWins)
                    put("lowerSeedWins", s.lowerSeedWins)
                    put("nextGameNumber", s.nextGameNumber)
                    put("isComplete", s.isComplete)
                    s.winnerTeamId?.let { put("winnerTeamId", it) }
                    s.loserTeamId?.let { put("loserTeamId", it) }
                    put("game7JackpotTriggered", s.game7JackpotTriggered)
                    put("totalHomeGateMillions", s.totalHomeGateMillions)
                    put("gameMatchIds", JSONArray(s.gameMatchIds))
                    put("homePattern", s.homePattern.name)
                })
            }
            put("activeSeries", seriesArr)

            state.activeGame7JackpotAlert?.let { g7 ->
                put("activeGame7JackpotAlert", JSONObject().apply {
                    put("id", g7.id)
                    put("seasonYear", g7.seasonYear)
                    put("seriesId", g7.seriesId)
                    put("roundName", g7.roundName)
                    put("matchupTitle", g7.matchupTitle)
                    put("tvBonusMillions", g7.tvBonusMillions)
                    put("fanSentimentGain", g7.fanSentimentGain)
                    put("headline", g7.headline)
                })
            }

            val votesArr = JSONArray()
            state.pastVotes.forEach { v ->
                votesArr.put(JSONObject().apply {
                    put("seasonYear", v.seasonYear)
                    put("selectedFormat", v.selectedFormat.name)
                    put("votesFor", v.votesFor)
                    put("votesAgainst", v.votesAgainst)
                    put("passed", v.passed)
                    put("summary", v.summary)
                })
            }
            put("pastVotes", votesArr)
        }
        settingsPrefs.edit { putString("playoff_system_state_json", root.toString()) }
    }

    fun loadPlayoffSystemState(): PlayoffSystemState? {
        val raw = settingsPrefs.getString("playoff_system_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val format = runCatching {
                PlayoffSeriesFormat.valueOf(
                    root.optString("seriesFormat", PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL.name)
                )
            }.getOrDefault(PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL)

            val bidsArr = root.optJSONArray("hostCityBids")
            val bids = if (bidsArr != null) {
                (0 until bidsArr.length()).mapNotNull { i ->
                    val b = bidsArr.optJSONObject(i) ?: return@mapNotNull null
                    val arch = runCatching {
                        SuperBowlHostArchetype.valueOf(b.optString("archetype"))
                    }.getOrDefault(SuperBowlHostArchetype.DOME_RESORT)
                    SuperBowlHostBid(
                        id = b.optString("id", ""),
                        seasonYear = b.optInt("seasonYear", 2026),
                        cityId = b.optString("cityId", ""),
                        cityName = b.optString("cityName", ""),
                        country = b.optString("country", "United States"),
                        stadiumName = b.optString("stadiumName", ""),
                        capacity = b.optInt("capacity", 65000),
                        archetype = arch,
                        cashBonusMillions = b.optLong("cashBonusMillions", arch.cashBonusMillions),
                        snowGameChancePct = b.optInt("snowGameChancePct", arch.snowGameChancePct),
                        travelFatiguePenalty = b.optInt("travelFatiguePenalty", arch.travelFatiguePenalty),
                        hospitalityScore = b.optInt("hospitalityScore", 85),
                        turfAndClimateFactor = b.optString("turfAndClimateFactor", ""),
                        bidPitch = b.optString("bidPitch", "")
                    )
                }
            } else emptyList()

            val hObj = root.optJSONObject("activeHalftimeAdEvent")
            val halftimeEv = hObj?.let { o ->
                HalftimeAdAuctionEvent(
                    id = o.optString("id", ""),
                    seasonYear = o.optInt("seasonYear", 2026),
                    hostCityName = o.optString("hostCityName", ""),
                    stadiumName = o.optString("stadiumName", ""),
                    homeTeamId = o.optString("homeTeamId", ""),
                    homeTeamName = o.optString("homeTeamName", ""),
                    awayTeamId = o.optString("awayTeamId", ""),
                    awayTeamName = o.optString("awayTeamName", ""),
                    artistHeadline = o.optString("artistHeadline", ""),
                    adInventoryPitch = o.optString("adInventoryPitch", ""),
                    isResolved = o.optBoolean("isResolved", false),
                    chosenOption = o.optString("chosenOption", "").takeIf { it.isNotBlank() }?.let {
                        runCatching { HalftimeAdAuctionChoice.valueOf(it) }.getOrNull()
                    },
                    controversyTriggered = o.optBoolean("controversyTriggered", false),
                    resolutionSummary = o.optString("resolutionSummary", "")
                )
            }

            val seriesArr = root.optJSONArray("activeSeries")
            val activeSeries = if (seriesArr != null) {
                (0 until seriesArr.length()).mapNotNull { i ->
                    val s = seriesArr.optJSONObject(i) ?: return@mapNotNull null
                    val matchIdsArr = s.optJSONArray("gameMatchIds")
                    val matchIds = if (matchIdsArr != null) {
                        (0 until matchIdsArr.length()).mapNotNull { idx -> matchIdsArr.optString(idx).takeIf { it.isNotBlank() } }
                    } else emptyList()
                    PlayoffSeriesState(
                        seriesId = s.optString("seriesId", ""),
                        roundName = s.optString("roundName", ""),
                        roundIndex = s.optInt("roundIndex", 1),
                        higherSeedId = s.optString("higherSeedId", ""),
                        higherSeedName = s.optString("higherSeedName", ""),
                        lowerSeedId = s.optString("lowerSeedId", ""),
                        lowerSeedName = s.optString("lowerSeedName", ""),
                        higherSeedWins = s.optInt("higherSeedWins", 0),
                        lowerSeedWins = s.optInt("lowerSeedWins", 0),
                        nextGameNumber = s.optInt("nextGameNumber", 1),
                        isComplete = s.optBoolean("isComplete", false),
                        winnerTeamId = s.optString("winnerTeamId", "").takeIf { it.isNotBlank() },
                        loserTeamId = s.optString("loserTeamId", "").takeIf { it.isNotBlank() },
                        game7JackpotTriggered = s.optBoolean("game7JackpotTriggered", false),
                        totalHomeGateMillions = s.optLong("totalHomeGateMillions", 0L),
                        gameMatchIds = matchIds,
                        homePattern = runCatching {
                            SeriesHomePattern.valueOf(s.optString("homePattern", SeriesHomePattern.PATTERN_2_2_1_1_1.name))
                        }.getOrDefault(SeriesHomePattern.PATTERN_2_2_1_1_1)
                    )
                }
            } else emptyList()

            val g7Obj = root.optJSONObject("activeGame7JackpotAlert")
            val g7Alert = g7Obj?.let { o ->
                Game7JackpotAlert(
                    id = o.optString("id", ""),
                    seasonYear = o.optInt("seasonYear", 2026),
                    seriesId = o.optString("seriesId", ""),
                    roundName = o.optString("roundName", ""),
                    matchupTitle = o.optString("matchupTitle", ""),
                    tvBonusMillions = o.optLong("tvBonusMillions", PlayoffSystemEngine.GAME_7_TV_BONUS_MILLIONS),
                    fanSentimentGain = o.optInt("fanSentimentGain", PlayoffSystemEngine.GAME_7_FAN_SENTIMENT_BONUS),
                    headline = o.optString("headline", "")
                )
            }

            val votesArr = root.optJSONArray("pastVotes")
            val pastVotes = if (votesArr != null) {
                (0 until votesArr.length()).mapNotNull { i ->
                    val v = votesArr.optJSONObject(i) ?: return@mapNotNull null
                    val vf = runCatching {
                        PlayoffSeriesFormat.valueOf(v.optString("selectedFormat"))
                    }.getOrDefault(PlayoffSeriesFormat.SINGLE_ELIMINATION_SUPER_BOWL)
                    PlayoffFormatVoteRecord(
                        seasonYear = v.optInt("seasonYear", 2026),
                        selectedFormat = vf,
                        votesFor = v.optInt("votesFor", 8),
                        votesAgainst = v.optInt("votesAgainst", 4),
                        passed = v.optBoolean("passed", true),
                        summary = v.optString("summary", "")
                    )
                }
            } else emptyList()

            PlayoffSystemState(
                seriesFormat = format,
                asymmetricConferenceRulesEnabled = root.optBoolean("asymmetricConferenceRulesEnabled", false),
                conferenceRuleProfiles = PlayoffSystemEngine.defaultConferenceRuleProfiles(),
                hostCityBids = bids,
                selectedHostBidId = root.optString("selectedHostBidId", "").takeIf { it.isNotBlank() },
                hostCityBidSeasonYear = root.optInt("hostCityBidSeasonYear", 2026),
                superBowlByeWeeksRemaining = root.optInt("superBowlByeWeeksRemaining", 0),
                superBowlByeCompletedForYear = root.optInt("superBowlByeCompletedForYear", -1).takeIf { it > 0 },
                activeHalftimeAdEvent = halftimeEv,
                halftimeChoiceResolved = root.optString("halftimeChoiceResolved", "").takeIf { it.isNotBlank() }?.let {
                    runCatching { HalftimeAdAuctionChoice.valueOf(it) }.getOrNull()
                },
                halftimeControversyTriggered = root.optBoolean("halftimeControversyTriggered", false),
                lastSuperBowlSnowGame = root.optBoolean("lastSuperBowlSnowGame", false),
                activeSeries = activeSeries,
                activeGame7JackpotAlert = g7Alert,
                totalPlayoffGateMillionsThisSeason = root.optLong("totalPlayoffGateMillionsThisSeason", 0L),
                totalPlayoffTvJackpotMillionsThisSeason = root.optLong("totalPlayoffTvJackpotMillionsThisSeason", 0L),
                pastVotes = pastVotes,
                lastSummary = root.optString("lastSummary", "Single-Elimination + Neutral-Site Super Bowl active.")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveWorldChampionshipState(state: WorldChampionshipState) {
        val root = JSONObject().apply {
            put("selectedFormat", state.selectedFormat.name)
            put("selectedBroadcastTimeZone", state.selectedBroadcastTimeZone.name)
            put("isIntercontinentalEnabled", state.isIntercontinentalEnabled)
            put("stage", state.stage.name)
            state.selectedHostCityLabel?.let { put("selectedHostCityLabel", it) }
            state.worldChampionId?.let { put("worldChampionId", it) }
            state.worldChampionName?.let { put("worldChampionName", it) }
            state.worldRunnerUpName?.let { put("worldRunnerUpName", it) }
            put("globalBroadcastRevenueMillions", state.globalBroadcastRevenueMillions)
            put("lastWorldSummary", state.lastWorldSummary)
            val regArr = JSONArray()
            state.regionalChampions.forEach { r ->
                regArr.put(JSONObject().apply {
                    put("regionKey", r.regionKey)
                    put("regionLabel", r.regionLabel)
                    put("conference", r.conference.name)
                    put("franchiseId", r.franchiseId)
                    put("franchiseName", r.franchiseName)
                    put("wins", r.wins)
                    put("losses", r.losses)
                    put("rosterRating", r.rosterRating)
                })
            }
            put("regionalChampions", regArr)
        }
        settingsPrefs.edit { putString("world_championship_state_json", root.toString()) }
    }

    fun loadWorldChampionshipState(): WorldChampionshipState? {
        val raw = settingsPrefs.getString("world_championship_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val regArr = root.optJSONArray("regionalChampions")
            val regChamps = if (regArr != null) {
                (0 until regArr.length()).mapNotNull { i ->
                    val o = regArr.optJSONObject(i) ?: return@mapNotNull null
                    val conf = runCatching { Conference.valueOf(o.optString("conference")) }.getOrDefault(Conference.EASTERN)
                    RegionalChampionRecord(
                        regionKey = o.optString("regionKey", ""),
                        regionLabel = o.optString("regionLabel", ""),
                        conference = conf,
                        franchiseId = o.optString("franchiseId", ""),
                        franchiseName = o.optString("franchiseName", ""),
                        wins = o.optInt("wins", 0),
                        losses = o.optInt("losses", 0),
                        rosterRating = o.optInt("rosterRating", 75)
                    )
                }
            } else emptyList()
            WorldChampionshipState(
                selectedFormat = runCatching {
                    WorldChampionshipFormat.valueOf(root.optString("selectedFormat"))
                }.getOrDefault(WorldChampionshipFormat.NEUTRAL_SITE_WORLD_SUPER_BOWL),
                selectedBroadcastTimeZone = runCatching {
                    GlobalBroadcastTimeZone.valueOf(root.optString("selectedBroadcastTimeZone"))
                }.getOrDefault(GlobalBroadcastTimeZone.GLOBAL_SIMULCAST_ROTATION),
                isIntercontinentalEnabled = root.optBoolean("isIntercontinentalEnabled", false),
                stage = runCatching {
                    WorldChampionshipStage.valueOf(root.optString("stage"))
                }.getOrDefault(WorldChampionshipStage.INACTIVE),
                regionalChampions = regChamps,
                selectedHostCityLabel = root.optString("selectedHostCityLabel", "").takeIf { it.isNotBlank() },
                worldChampionId = root.optString("worldChampionId", "").takeIf { it.isNotBlank() },
                worldChampionName = root.optString("worldChampionName", "").takeIf { it.isNotBlank() },
                worldRunnerUpName = root.optString("worldRunnerUpName", "").takeIf { it.isNotBlank() },
                globalBroadcastRevenueMillions = root.optLong("globalBroadcastRevenueMillions", 0L),
                lastWorldSummary = root.optString(
                    "lastWorldSummary",
                    "When North American and Overseas conferences are active, regional playoffs unite in a World Championship."
                )
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveInternationalOperationsState(state: InternationalOperationsState) {
        val root = JSONObject().apply {
            state.currencySqueezeTriggeredYear?.let { put("currencySqueezeTriggeredYear", it) }
            put("lastBorderDelayYear", state.lastBorderDelayYear)
            put("lastBorderDelayWeek", state.lastBorderDelayWeek)
            put("totalFxSubsidiesSpentMillions", state.totalFxSubsidiesSpentMillions)
            put("totalCustomsExpeditesSpentMillions", state.totalCustomsExpeditesSpentMillions)
            put("eventHistory", JSONArray(state.eventHistory))
            put("lastSummary", state.lastSummary)
            state.activeCurrencySqueeze?.let { fx ->
                put("activeCurrencySqueeze", JSONObject().apply {
                    put("id", fx.id)
                    put("seasonYear", fx.seasonYear)
                    put("weekNumber", fx.weekNumber)
                    put("affectedFranchiseIds", JSONArray(fx.affectedFranchiseIds))
                    put("affectedTeamNames", JSONArray(fx.affectedTeamNames))
                    put("currencySummary", fx.currencySummary)
                    put("fxSwingPct", fx.fxSwingPct)
                    put("payrollGapMillions", fx.payrollGapMillions)
                    put("headline", fx.headline)
                    put("isResolved", fx.isResolved)
                })
            }
            state.activeBorderDelayEvent?.let { bd ->
                put("activeBorderDelayEvent", JSONObject().apply {
                    put("id", bd.id)
                    put("seasonYear", bd.seasonYear)
                    put("weekNumber", bd.weekNumber)
                    put("matchId", bd.matchId)
                    put("matchupTitle", bd.matchupTitle)
                    put("travelingFranchiseId", bd.travelingFranchiseId)
                    put("travelingFranchiseName", bd.travelingFranchiseName)
                    put("originCountry", bd.originCountry)
                    put("destinationCountry", bd.destinationCountry)
                    put("checkpointLabel", bd.checkpointLabel)
                    put("delayedPlayersSummary", bd.delayedPlayersSummary)
                    put("headline", bd.headline)
                    put("isResolved", bd.isResolved)
                })
            }
        }
        settingsPrefs.edit { putString("international_operations_state_json", root.toString()) }
    }

    fun loadInternationalOperationsState(): InternationalOperationsState? {
        val raw = settingsPrefs.getString("international_operations_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val fxObj = root.optJSONObject("activeCurrencySqueeze")
            val fxEvent = fxObj?.let { o ->
                val fIdsArr = o.optJSONArray("affectedFranchiseIds")
                val fNamesArr = o.optJSONArray("affectedTeamNames")
                CurrencyExchangeSqueezeEvent(
                    id = o.optString("id", ""),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    affectedFranchiseIds = if (fIdsArr != null) (0 until fIdsArr.length()).mapNotNull { fIdsArr.optString(it).takeIf { s -> s.isNotBlank() } } else emptyList(),
                    affectedTeamNames = if (fNamesArr != null) (0 until fNamesArr.length()).mapNotNull { fNamesArr.optString(it).takeIf { s -> s.isNotBlank() } } else emptyList(),
                    currencySummary = o.optString("currencySummary", ""),
                    fxSwingPct = o.optInt("fxSwingPct", 10),
                    payrollGapMillions = o.optLong("payrollGapMillions", 8L),
                    headline = o.optString("headline", ""),
                    isResolved = o.optBoolean("isResolved", false)
                )
            }
            val bdObj = root.optJSONObject("activeBorderDelayEvent")
            val bdEvent = bdObj?.let { o ->
                BorderVisaCustomsDelayEvent(
                    id = o.optString("id", ""),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    matchId = o.optString("matchId", ""),
                    matchupTitle = o.optString("matchupTitle", ""),
                    travelingFranchiseId = o.optString("travelingFranchiseId", ""),
                    travelingFranchiseName = o.optString("travelingFranchiseName", ""),
                    originCountry = o.optString("originCountry", ""),
                    destinationCountry = o.optString("destinationCountry", ""),
                    checkpointLabel = o.optString("checkpointLabel", ""),
                    delayedPlayersSummary = o.optString("delayedPlayersSummary", ""),
                    headline = o.optString("headline", ""),
                    isResolved = o.optBoolean("isResolved", false)
                )
            }
            val histArr = root.optJSONArray("eventHistory")
            val history = if (histArr != null) {
                (0 until histArr.length()).mapNotNull { histArr.optString(it).takeIf { s -> s.isNotBlank() } }
            } else emptyList()
            InternationalOperationsState(
                activeCurrencySqueeze = fxEvent,
                activeBorderDelayEvent = bdEvent,
                currencySqueezeTriggeredYear = root.optInt("currencySqueezeTriggeredYear", -1).takeIf { it > 0 },
                lastBorderDelayYear = root.optInt("lastBorderDelayYear", 0),
                lastBorderDelayWeek = root.optInt("lastBorderDelayWeek", 0),
                totalFxSubsidiesSpentMillions = root.optLong("totalFxSubsidiesSpentMillions", 0L),
                totalCustomsExpeditesSpentMillions = root.optLong("totalCustomsExpeditesSpentMillions", 0L),
                eventHistory = history,
                lastSummary = root.optString("lastSummary", "Cross-border currency & visa operations clear.")
            )
        } catch (_: Exception) {
            null
        }
    }

    // ==================== CRISIS DIRECTOR & END OF CAREER PERSISTENCE ====================

    private fun anomalyToJson(a: GamblingBoxScoreAnomaly): JSONObject = JSONObject().apply {
        put("id", a.id)
        put("matchId", a.matchId)
        put("matchupTitle", a.matchupTitle)
        put("seasonYear", a.seasonYear)
        put("weekNumber", a.weekNumber)
        put("suspectPlayerId", a.suspectPlayerId)
        put("suspectPlayerName", a.suspectPlayerName)
        put("suspectTeamId", a.suspectTeamId)
        put("suspectTeamName", a.suspectTeamName)
        put("anomalyTypeLabel", a.anomalyTypeLabel)
        put("periodWindowLabel", a.periodWindowLabel)
        put("marketSignalLabel", a.marketSignalLabel)
        put("minutesPlayed", a.minutesPlayed)
        put("pointsScored", a.pointsScored)
        put("turnoversRecorded", a.turnoversRecorded)
        put("freeThrowsSummary", a.freeThrowsSummary)
        put("flaggedMetricSummary", a.flaggedMetricSummary)
        put("forensicNote", a.forensicNote)
    }

    private fun anomalyFromJson(o: JSONObject): GamblingBoxScoreAnomaly = GamblingBoxScoreAnomaly(
        id = o.optString("id", ""),
        matchId = o.optString("matchId", ""),
        matchupTitle = o.optString("matchupTitle", ""),
        seasonYear = o.optInt("seasonYear", 2026),
        weekNumber = o.optInt("weekNumber", 1),
        suspectPlayerId = o.optString("suspectPlayerId", ""),
        suspectPlayerName = o.optString("suspectPlayerName", ""),
        suspectTeamId = o.optString("suspectTeamId", ""),
        suspectTeamName = o.optString("suspectTeamName", ""),
        anomalyTypeLabel = o.optString("anomalyTypeLabel", ""),
        periodWindowLabel = o.optString("periodWindowLabel", ""),
        marketSignalLabel = o.optString("marketSignalLabel", ""),
        minutesPlayed = o.optInt("minutesPlayed", 2),
        pointsScored = o.optInt("pointsScored", 0),
        turnoversRecorded = o.optInt("turnoversRecorded", 0),
        freeThrowsSummary = o.optString("freeThrowsSummary", ""),
        flaggedMetricSummary = o.optString("flaggedMetricSummary", ""),
        forensicNote = o.optString("forensicNote", "")
    )

    fun saveCrisisDirectorState(state: CrisisDirectorState) {
        val root = JSONObject().apply {
            put("isSolemnMedicalProtocolActive", state.isSolemnMedicalProtocolActive)
            state.solemnProtocolHeadline?.let { put("solemnProtocolHeadline", it) }
            put("solemnProtocolSeasonYear", state.solemnProtocolSeasonYear)
            put("solemnProtocolStartWeek", state.solemnProtocolStartWeek)
            state.congressionalExpansionPromiseCityId?.let { put("congressionalExpansionPromiseCityId", it) }
            state.congressionalExpansionPromiseCityName?.let { put("congressionalExpansionPromiseCityName", it) }
            put("lastHeadline", state.lastHeadline)

            val heritageObj = JSONObject()
            state.heritageRetainedNameByCityId.forEach { (k, v) -> heritageObj.put(k, v) }
            put("heritageRetainedNameByCityId", heritageObj)

            put("permanentlyBannedPlayerIds", JSONArray(state.permanentlyBannedPlayerIds.toList()))

            val anomArr = JSONArray()
            state.gamblingAnomalies.take(12).forEach { anomArr.put(anomalyToJson(it)) }
            put("gamblingAnomalies", anomArr)

            val yearsObj = JSONObject()
            state.completedArcYears.forEach { (k, v) -> yearsObj.put(k, v) }
            put("completedArcYears", yearsObj)

            val logsArr = JSONArray()
            state.resolvedLogs.take(30).forEach { entry ->
                logsArr.put(JSONObject().apply {
                    put("id", entry.id)
                    put("arcType", entry.arcType.name)
                    put("seasonYear", entry.seasonYear)
                    put("weekNumber", entry.weekNumber)
                    put("summary", entry.summary)
                    put("integrityDelta", entry.integrityDelta)
                    put("cashDeltaMillions", entry.cashDeltaMillions)
                })
            }
            put("resolvedLogs", logsArr)

            state.activeArc?.let { arc ->
                put("activeArc", JSONObject().apply {
                    put("id", arc.id)
                    put("arcType", arc.arcType.name)
                    put("currentStage", arc.currentStage)
                    put("startedYear", arc.startedYear)
                    put("startedWeek", arc.startedWeek)
                    put("targetFranchiseId", arc.targetFranchiseId)
                    put("targetFranchiseName", arc.targetFranchiseName)
                    put("secondaryFranchiseId", arc.secondaryFranchiseId)
                    put("secondaryFranchiseName", arc.secondaryFranchiseName)
                    put("targetPlayerId", arc.targetPlayerId)
                    put("targetPlayerName", arc.targetPlayerName)
                    put("destinationCityId", arc.destinationCityId)
                    put("destinationCityName", arc.destinationCityName)
                    put("vacatedCityId", arc.vacatedCityId)
                    put("vacatedCityName", arc.vacatedCityName)
                    put("heritageNicknameRetained", arc.heritageNicknameRetained)
                    put("relocatedNewNickname", arc.relocatedNewNickname)
                    put("headline", arc.headline)
                    put("act1Summary", arc.act1Summary)
                    put("act2Summary", arc.act2Summary)
                    put("act3Summary", arc.act3Summary)
                    put("isSolemnProtocolActive", arc.isSolemnProtocolActive)
                    put("chosenHistory", JSONArray(arc.chosenHistory.map { it.name }))
                    arc.gamblingAnomaly?.let { put("gamblingAnomaly", anomalyToJson(it)) }
                })
            }
        }
        settingsPrefs.edit { putString("crisis_director_state_json", root.toString()) }
    }

    fun loadCrisisDirectorState(): CrisisDirectorState? {
        val raw = settingsPrefs.getString("crisis_director_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val heritageObj = root.optJSONObject("heritageRetainedNameByCityId")
            val heritageMap = buildMap<String, String> {
                heritageObj?.keys()?.forEach { k -> put(k, heritageObj.optString(k, "")) }
            }
            val bannedArr = root.optJSONArray("permanentlyBannedPlayerIds")
            val bannedSet = buildSet<String> {
                if (bannedArr != null) {
                    for (i in 0 until bannedArr.length()) {
                        bannedArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
            val anomArr = root.optJSONArray("gamblingAnomalies")
            val anoms = if (anomArr != null) {
                (0 until anomArr.length()).mapNotNull { i -> anomArr.optJSONObject(i)?.let { anomalyFromJson(it) } }
            } else emptyList()
            val yearsObj = root.optJSONObject("completedArcYears")
            val yearsMap = buildMap<String, Int> {
                yearsObj?.keys()?.forEach { k -> put(k, yearsObj.optInt(k, 0)) }
            }
            val logsArr = root.optJSONArray("resolvedLogs")
            val logs = if (logsArr != null) {
                (0 until logsArr.length()).mapNotNull { i ->
                    logsArr.optJSONObject(i)?.let { o ->
                        val arcType = runCatching { CrisisDirectorArcType.valueOf(o.optString("arcType")) }
                            .getOrNull() ?: return@let null
                        CrisisDirectorLogEntry(
                            id = o.optString("id", ""),
                            arcType = arcType,
                            seasonYear = o.optInt("seasonYear", 2026),
                            weekNumber = o.optInt("weekNumber", 1),
                            summary = o.optString("summary", ""),
                            integrityDelta = o.optInt("integrityDelta", 0),
                            cashDeltaMillions = o.optLong("cashDeltaMillions", 0L)
                        )
                    }
                }
            } else emptyList()

            val arcObj = root.optJSONObject("activeArc")
            val activeArc = arcObj?.let { o ->
                val arcType = runCatching { CrisisDirectorArcType.valueOf(o.optString("arcType")) }.getOrNull()
                    ?: return@let null
                val choicesArr = o.optJSONArray("chosenHistory")
                val chosenList = if (choicesArr != null) {
                    (0 until choicesArr.length()).mapNotNull { idx ->
                        runCatching { CrisisDirectorChoiceId.valueOf(choicesArr.optString(idx)) }.getOrNull()
                    }
                } else emptyList()
                ActiveCrisisDirectorArc(
                    id = o.optString("id", ""),
                    arcType = arcType,
                    currentStage = o.optInt("currentStage", 1).coerceIn(1, 3),
                    startedYear = o.optInt("startedYear", 2026),
                    startedWeek = o.optInt("startedWeek", 1),
                    targetFranchiseId = o.optString("targetFranchiseId", ""),
                    targetFranchiseName = o.optString("targetFranchiseName", ""),
                    secondaryFranchiseId = o.optString("secondaryFranchiseId", ""),
                    secondaryFranchiseName = o.optString("secondaryFranchiseName", ""),
                    targetPlayerId = o.optString("targetPlayerId", ""),
                    targetPlayerName = o.optString("targetPlayerName", ""),
                    destinationCityId = o.optString("destinationCityId", ""),
                    destinationCityName = o.optString("destinationCityName", ""),
                    vacatedCityId = o.optString("vacatedCityId", ""),
                    vacatedCityName = o.optString("vacatedCityName", ""),
                    heritageNicknameRetained = o.optString("heritageNicknameRetained", ""),
                    relocatedNewNickname = o.optString("relocatedNewNickname", ""),
                    headline = o.optString("headline", ""),
                    act1Summary = o.optString("act1Summary", ""),
                    act2Summary = o.optString("act2Summary", ""),
                    act3Summary = o.optString("act3Summary", ""),
                    gamblingAnomaly = o.optJSONObject("gamblingAnomaly")?.let { anomalyFromJson(it) },
                    chosenHistory = chosenList,
                    isSolemnProtocolActive = o.optBoolean("isSolemnProtocolActive", false)
                )
            }

            CrisisDirectorState(
                activeArc = activeArc,
                isSolemnMedicalProtocolActive = root.optBoolean("isSolemnMedicalProtocolActive", false),
                solemnProtocolHeadline = root.optString("solemnProtocolHeadline", "").takeIf { it.isNotBlank() },
                solemnProtocolSeasonYear = root.optInt("solemnProtocolSeasonYear", 0),
                solemnProtocolStartWeek = root.optInt("solemnProtocolStartWeek", 0),
                congressionalExpansionPromiseCityId = root.optString("congressionalExpansionPromiseCityId", "").takeIf { it.isNotBlank() },
                congressionalExpansionPromiseCityName = root.optString("congressionalExpansionPromiseCityName", "").takeIf { it.isNotBlank() },
                heritageRetainedNameByCityId = heritageMap,
                permanentlyBannedPlayerIds = bannedSet,
                gamblingAnomalies = anoms,
                completedArcYears = yearsMap,
                resolvedLogs = logs,
                lastHeadline = root.optString("lastHeadline", "Crisis Director desk monitoring integrity, broadcasts & locker rooms.")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveEndOfCareerState(state: EndOfCareerState) {
        val root = JSONObject().apply {
            put("seasonsCompleted", state.seasonsCompleted)
            put("startYear", state.startYear)
            put("isFired", state.isFired)
            put("isRetired", state.isRetired)
            put("showSuccessorSelectionModal", state.showSuccessorSelectionModal)
            state.firedOutcome?.let { f ->
                put("firedOutcome", JSONObject().apply {
                    put("reason", f.reason.name)
                    put("headline", f.headline)
                    put("detailSummary", f.detailSummary)
                    put("seasonYear", f.seasonYear)
                    put("triggerMetricLabel", f.triggerMetricLabel)
                })
            }
            state.selectedSuccessor?.let { s ->
                put("selectedSuccessor", JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("title", s.title)
                    put("archetypeTag", s.archetypeTag)
                    put("visionSummary", s.visionSummary)
                    put("projectedValuationBoostPct", s.projectedValuationBoostPct)
                    put("projectedIntegrityDelta", s.projectedIntegrityDelta)
                    put("projectedUnionDelta", s.projectedUnionDelta)
                    put("quote", s.quote)
                })
            }
            state.activeLegacyPlaque?.let { p ->
                put("activeLegacyPlaque", JSONObject().apply {
                    put("id", p.id)
                    put("commissionerName", p.commissionerName)
                    put("leagueName", p.leagueName)
                    put("sportType", p.sportType.name)
                    put("seasonsCompleted", p.seasonsCompleted)
                    put("startYear", p.startYear)
                    put("endYear", p.endYear)
                    put("legacyScore0To1000", p.legacyScore0To1000)
                    put("legacyTierTitle", p.legacyTierTitle)
                    put("gradeLetter", p.gradeLetter)
                    put("successorName", p.successorName)
                    put("successorTitle", p.successorTitle)
                    put("championshipsAwarded", p.championshipsAwarded)
                    put("peakValuationMillions", p.peakValuationMillions)
                    put("crisesResolvedCount", p.crisesResolvedCount)
                    put("longevityScore", p.longevityScore)
                    put("valuationScore", p.valuationScore)
                    put("integrityScore", p.integrityScore)
                    put("stabilityScore", p.stabilityScore)
                    put("inscribedAtTimestamp", p.inscribedAtTimestamp)
                })
            }
        }
        settingsPrefs.edit { putString("end_of_career_state_json", root.toString()) }
    }

    fun loadEndOfCareerState(): EndOfCareerState? {
        val raw = settingsPrefs.getString("end_of_career_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val firedOutcome = root.optJSONObject("firedOutcome")?.let { f ->
                val reason = runCatching { FiringConditionReason.valueOf(f.optString("reason")) }
                    .getOrDefault(FiringConditionReason.CONFLICT_OF_INTEREST_BREACH)
                FiredOutcome(
                    reason = reason,
                    headline = f.optString("headline", ""),
                    detailSummary = f.optString("detailSummary", ""),
                    seasonYear = f.optInt("seasonYear", 2026),
                    triggerMetricLabel = f.optString("triggerMetricLabel", "")
                )
            }
            val selectedSuccessor = root.optJSONObject("selectedSuccessor")?.let { s ->
                SuccessorCandidate(
                    id = s.optString("id", ""),
                    name = s.optString("name", ""),
                    title = s.optString("title", ""),
                    archetypeTag = s.optString("archetypeTag", ""),
                    visionSummary = s.optString("visionSummary", ""),
                    projectedValuationBoostPct = s.optInt("projectedValuationBoostPct", 0),
                    projectedIntegrityDelta = s.optInt("projectedIntegrityDelta", 0),
                    projectedUnionDelta = s.optInt("projectedUnionDelta", 0),
                    quote = s.optString("quote", "")
                )
            }
            val plaque = root.optJSONObject("activeLegacyPlaque")?.let { p ->
                LegacyScorePlaqueRecord(
                    id = p.optString("id", ""),
                    commissionerName = p.optString("commissionerName", ""),
                    leagueName = p.optString("leagueName", ""),
                    sportType = runCatching { SportType.valueOf(p.optString("sportType")) }.getOrDefault(SportType.BASKETBALL),
                    seasonsCompleted = p.optInt("seasonsCompleted", 30),
                    startYear = p.optInt("startYear", 2026),
                    endYear = p.optInt("endYear", 2056),
                    legacyScore0To1000 = p.optInt("legacyScore0To1000", 500),
                    legacyTierTitle = p.optString("legacyTierTitle", ""),
                    gradeLetter = p.optString("gradeLetter", "B"),
                    successorName = p.optString("successorName", ""),
                    successorTitle = p.optString("successorTitle", ""),
                    championshipsAwarded = p.optInt("championshipsAwarded", 0),
                    peakValuationMillions = p.optLong("peakValuationMillions", 420L),
                    crisesResolvedCount = p.optInt("crisesResolvedCount", 0),
                    longevityScore = p.optInt("longevityScore", 125),
                    valuationScore = p.optInt("valuationScore", 125),
                    integrityScore = p.optInt("integrityScore", 125),
                    stabilityScore = p.optInt("stabilityScore", 125),
                    inscribedAtTimestamp = p.optLong("inscribedAtTimestamp", 0L)
                )
            }
            EndOfCareerState(
                seasonsCompleted = root.optInt("seasonsCompleted", 0),
                startYear = root.optInt("startYear", 2026),
                isFired = root.optBoolean("isFired", false),
                firedOutcome = firedOutcome,
                isRetired = root.optBoolean("isRetired", false),
                showSuccessorSelectionModal = root.optBoolean("showSuccessorSelectionModal", false),
                selectedSuccessor = selectedSuccessor,
                activeLegacyPlaque = plaque
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun serializeSimpleRosterPlayer(p: RosterPlayer): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("franchiseId", p.franchiseId)
        put("position", p.position)
        put("overallRating", p.overallRating)
        put("age", p.age)
        put("salaryMillions", p.salaryMillions)
        put("contractYearsRemaining", p.contractYearsRemaining)
        put("archetype", p.archetype)
        put("morale", p.morale)
    }

    private fun deserializeSimpleRosterPlayer(o: JSONObject): RosterPlayer = RosterPlayer(
        id = o.optString("id"),
        name = o.optString("name"),
        franchiseId = o.optString("franchiseId"),
        position = o.optString("position", "F"),
        overallRating = o.optInt("overallRating", 78),
        age = o.optInt("age", 26),
        salaryMillions = o.optLong("salaryMillions", 10L),
        contractYearsRemaining = o.optInt("contractYearsRemaining", 2),
        archetype = o.optString("archetype", "All-Around"),
        morale = o.optInt("morale", 78)
    )

    private fun serializeSimpleDraftPick(p: DraftPick): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("year", p.year)
        put("round", p.round)
        put("originalFranchiseId", p.originalFranchiseId)
        put("originalFranchiseName", p.originalFranchiseName)
        put("currentFranchiseId", p.currentFranchiseId)
        put("isProtected", p.isProtected)
        put("protectionDescription", p.protectionDescription)
    }

    private fun deserializeSimpleDraftPick(o: JSONObject): DraftPick = DraftPick(
        id = o.optString("id"),
        year = o.optInt("year", 2027),
        round = o.optInt("round", 1),
        originalFranchiseId = o.optString("originalFranchiseId"),
        originalFranchiseName = o.optString("originalFranchiseName"),
        currentFranchiseId = o.optString("currentFranchiseId"),
        isProtected = o.optBoolean("isProtected", false),
        protectionDescription = o.optString("protectionDescription", "Unprotected")
    )

    private fun serializeTradeProposalJson(tp: TradeProposal): JSONObject = JSONObject().apply {
        put("id", tp.id)
        put("weekProposed", tp.weekProposed)
        put("teamAId", tp.teamAId)
        put("teamAName", tp.teamAName)
        put("teamBId", tp.teamBId)
        put("teamBName", tp.teamBName)
        put("teamASendsPlayers", JSONArray().apply { tp.teamASendsPlayers.forEach { put(serializeSimpleRosterPlayer(it)) } })
        put("teamASendsPicks", JSONArray().apply { tp.teamASendsPicks.forEach { put(serializeSimpleDraftPick(it)) } })
        put("teamASendsCashMillions", tp.teamASendsCashMillions)
        put("teamBSendsPlayers", JSONArray().apply { tp.teamBSendsPlayers.forEach { put(serializeSimpleRosterPlayer(it)) } })
        put("teamBSendsPicks", JSONArray().apply { tp.teamBSendsPicks.forEach { put(serializeSimpleDraftPick(it)) } })
        put("teamBSendsCashMillions", tp.teamBSendsCashMillions)
        put("status", tp.status.name)
        put("rationaleTeamA", tp.rationaleTeamA)
        put("rationaleTeamB", tp.rationaleTeamB)
        put("fairnessScore", tp.fairnessScore)
        put("salaryCapCompliant", tp.salaryCapCompliant)
        put("commissionerReviewNotes", tp.commissionerReviewNotes)
    }

    private fun deserializeTradeProposalJson(o: JSONObject): TradeProposal {
        val aPlayersArr = o.optJSONArray("teamASendsPlayers") ?: JSONArray()
        val aPicksArr = o.optJSONArray("teamASendsPicks") ?: JSONArray()
        val bPlayersArr = o.optJSONArray("teamBSendsPlayers") ?: JSONArray()
        val bPicksArr = o.optJSONArray("teamBSendsPicks") ?: JSONArray()
        return TradeProposal(
            id = o.optString("id"),
            weekProposed = o.optInt("weekProposed", 1),
            teamAId = o.optString("teamAId"),
            teamAName = o.optString("teamAName"),
            teamBId = o.optString("teamBId"),
            teamBName = o.optString("teamBName"),
            teamASendsPlayers = (0 until aPlayersArr.length()).mapNotNull { i -> aPlayersArr.optJSONObject(i)?.let(::deserializeSimpleRosterPlayer) },
            teamASendsPicks = (0 until aPicksArr.length()).mapNotNull { i -> aPicksArr.optJSONObject(i)?.let(::deserializeSimpleDraftPick) },
            teamASendsCashMillions = o.optLong("teamASendsCashMillions", 0L),
            teamBSendsPlayers = (0 until bPlayersArr.length()).mapNotNull { i -> bPlayersArr.optJSONObject(i)?.let(::deserializeSimpleRosterPlayer) },
            teamBSendsPicks = (0 until bPicksArr.length()).mapNotNull { i -> bPicksArr.optJSONObject(i)?.let(::deserializeSimpleDraftPick) },
            teamBSendsCashMillions = o.optLong("teamBSendsCashMillions", 0L),
            status = runCatching { TradeStatus.valueOf(o.optString("status")) }.getOrDefault(TradeStatus.PENDING_REVIEW),
            rationaleTeamA = o.optString("rationaleTeamA", ""),
            rationaleTeamB = o.optString("rationaleTeamB", ""),
            fairnessScore = o.optInt("fairnessScore", 80),
            salaryCapCompliant = o.optBoolean("salaryCapCompliant", true),
            commissionerReviewNotes = o.optString("commissionerReviewNotes", "")
        )
    }

    fun saveTradeDeadlineFrenzyState(state: TradeDeadlineFrenzyState) {
        val rumorsArr = JSONArray()
        state.rumorTicker.take(18).forEach { r ->
            rumorsArr.put(JSONObject().apply {
                put("id", r.id)
                put("week", r.week)
                put("heat", r.heat.name)
                put("reporterHandle", r.reporterHandle)
                put("headline", r.headline)
                put("sourceFranchiseId", r.sourceFranchiseId)
                put("targetFranchiseId", r.targetFranchiseId)
                put("featuredPlayerName", r.featuredPlayerName)
                put("featuredPlayerRating", r.featuredPlayerRating)
                put("timestampLabel", r.timestampLabel)
            })
        }
        val demandsArr = JSONArray()
        state.superstarDemands.take(12).forEach { d ->
            demandsArr.put(JSONObject().apply {
                put("id", d.id)
                put("seasonYear", d.seasonYear)
                put("weekIssued", d.weekIssued)
                put("playerId", d.playerId)
                put("playerName", d.playerName)
                put("playerPosition", d.playerPosition)
                put("playerOverallRating", d.playerOverallRating)
                put("playerAge", d.playerAge)
                put("playerSalaryMillions", d.playerSalaryMillions)
                put("currentFranchiseId", d.currentFranchiseId)
                put("currentFranchiseName", d.currentFranchiseName)
                put("preferredDestinationIds", JSONArray(d.preferredDestinationIds))
                put("preferredDestinationNames", JSONArray(d.preferredDestinationNames))
                put("demandReason", d.demandReason.name)
                put("publicStatement", d.publicStatement)
                put("urgencyLevel", d.urgencyLevel)
                put("status", d.status.name)
                d.suggestedBlockbusterProposal?.let { put("suggestedBlockbusterProposal", serializeTradeProposalJson(it)) }
                d.resolutionNote?.let { put("resolutionNote", it) }
            })
        }
        val root = JSONObject().apply {
            put("isFrenzyActive", state.isFrenzyActive)
            put("frenzyWaveCount", state.frenzyWaveCount)
            put("hoursRemainingInWindow", state.hoursRemainingInWindow)
            put("rumorTicker", rumorsArr)
            put("superstarDemands", demandsArr)
            put("lastFrenzyHeadline", state.lastFrenzyHeadline)
            put("triggeredDemandSeasonYears", JSONArray(state.triggeredDemandSeasonYears.toList()))
        }
        settingsPrefs.edit { putString("trade_deadline_frenzy_json", root.toString()) }
    }

    fun loadTradeDeadlineFrenzyState(): TradeDeadlineFrenzyState? {
        val raw = settingsPrefs.getString("trade_deadline_frenzy_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val rumorsArr = root.optJSONArray("rumorTicker") ?: JSONArray()
            val rumors = (0 until rumorsArr.length()).mapNotNull { i ->
                val o = rumorsArr.optJSONObject(i) ?: return@mapNotNull null
                TradeRumorItem(
                    id = o.optString("id"),
                    week = o.optInt("week", 1),
                    heat = runCatching { TradeRumorHeat.valueOf(o.optString("heat")) }.getOrDefault(TradeRumorHeat.WHISPER),
                    reporterHandle = o.optString("reporterHandle", "@WireInsider"),
                    headline = o.optString("headline"),
                    sourceFranchiseId = o.optString("sourceFranchiseId"),
                    targetFranchiseId = o.optString("targetFranchiseId"),
                    featuredPlayerName = o.optString("featuredPlayerName"),
                    featuredPlayerRating = o.optInt("featuredPlayerRating", 82),
                    timestampLabel = o.optString("timestampLabel", "WIRE")
                )
            }
            val demandsArr = root.optJSONArray("superstarDemands") ?: JSONArray()
            val demands = (0 until demandsArr.length()).mapNotNull { i ->
                val o = demandsArr.optJSONObject(i) ?: return@mapNotNull null
                val destIds = o.optJSONArray("preferredDestinationIds")?.let { arr ->
                    (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
                }.orEmpty()
                val destNames = o.optJSONArray("preferredDestinationNames")?.let { arr ->
                    (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
                }.orEmpty()
                SuperstarTradeDemand(
                    id = o.optString("id"),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekIssued = o.optInt("weekIssued", 1),
                    playerId = o.optString("playerId"),
                    playerName = o.optString("playerName"),
                    playerPosition = o.optString("playerPosition", "F"),
                    playerOverallRating = o.optInt("playerOverallRating", 88),
                    playerAge = o.optInt("playerAge", 26),
                    playerSalaryMillions = o.optLong("playerSalaryMillions", 28L),
                    currentFranchiseId = o.optString("currentFranchiseId"),
                    currentFranchiseName = o.optString("currentFranchiseName"),
                    preferredDestinationIds = destIds,
                    preferredDestinationNames = destNames,
                    demandReason = runCatching { TradeDemandReason.valueOf(o.optString("demandReason")) }
                        .getOrDefault(TradeDemandReason.CHAMPIONSHIP_WINDOW),
                    publicStatement = o.optString("publicStatement"),
                    urgencyLevel = o.optInt("urgencyLevel", 2),
                    status = runCatching { SuperstarDemandStatus.valueOf(o.optString("status")) }
                        .getOrDefault(SuperstarDemandStatus.ACTIVE),
                    suggestedBlockbusterProposal = o.optJSONObject("suggestedBlockbusterProposal")?.let(::deserializeTradeProposalJson),
                    resolutionNote = o.optString("resolutionNote", "").takeIf { it.isNotBlank() }
                )
            }
            val yearsArr = root.optJSONArray("triggeredDemandSeasonYears") ?: JSONArray()
            val yearsSet = (0 until yearsArr.length()).map { i -> yearsArr.optInt(i) }.toSet()
            TradeDeadlineFrenzyState(
                isFrenzyActive = root.optBoolean("isFrenzyActive", false),
                frenzyWaveCount = root.optInt("frenzyWaveCount", 0),
                hoursRemainingInWindow = root.optInt("hoursRemainingInWindow", 72),
                rumorTicker = rumors,
                superstarDemands = demands,
                lastFrenzyHeadline = root.optString("lastFrenzyHeadline", "Trade wire quiet ahead of mid-season deadline window."),
                triggeredDemandSeasonYears = yearsSet
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun serializeBoardroomUltimatum(g: BoardroomUltimatumGoal): JSONObject = JSONObject().apply {
        put("id", g.id)
        put("seasonYear", g.seasonYear)
        put("quarter", g.quarter.name)
        put("issuingOwnerName", g.issuingOwnerName)
        put("issuingFranchiseName", g.issuingFranchiseName)
        put("issuingArchetype", g.issuingArchetype.name)
        put("title", g.title)
        put("description", g.description)
        put("metric", g.metric.name)
        put("targetValue", g.targetValue)
        put("baselineValue", g.baselineValue)
        put("dueSeasonYear", g.dueSeasonYear)
        put("dueQuarter", g.dueQuarter.name)
        put("dueWeek", g.dueWeek)
        put("rewardOwnerApprovalDelta", g.rewardOwnerApprovalDelta)
        put("rewardSecurityDelta", g.rewardSecurityDelta)
        put("rewardLegacyPoints", g.rewardLegacyPoints)
        put("penaltyOwnerApprovalDelta", g.penaltyOwnerApprovalDelta)
        put("penaltySecurityDelta", g.penaltySecurityDelta)
        put("status", g.status.name)
        g.resolvedValue?.let { put("resolvedValue", it) }
        put("isSoftened", g.isSoftened)
    }

    private fun deserializeBoardroomUltimatum(o: JSONObject): BoardroomUltimatumGoal = BoardroomUltimatumGoal(
        id = o.optString("id"),
        seasonYear = o.optInt("seasonYear", 2026),
        quarter = runCatching { BoardroomQuarter.valueOf(o.optString("quarter")) }.getOrDefault(BoardroomQuarter.Q1),
        issuingOwnerName = o.optString("issuingOwnerName", "Governor"),
        issuingFranchiseName = o.optString("issuingFranchiseName", "Franchise"),
        issuingArchetype = runCatching { OwnerArchetype.valueOf(o.optString("issuingArchetype")) }
            .getOrDefault(OwnerArchetype.FISCAL_HAWK),
        title = o.optString("title"),
        description = o.optString("description"),
        metric = runCatching { BoardroomUltimatumMetric.valueOf(o.optString("metric")) }
            .getOrDefault(BoardroomUltimatumMetric.CASH_RESERVES),
        targetValue = o.optInt("targetValue", 50),
        baselineValue = o.optInt("baselineValue", 40),
        dueSeasonYear = o.optInt("dueSeasonYear", 2026),
        dueQuarter = runCatching { BoardroomQuarter.valueOf(o.optString("dueQuarter")) }.getOrDefault(BoardroomQuarter.Q2),
        dueWeek = o.optInt("dueWeek", 8),
        rewardOwnerApprovalDelta = o.optInt("rewardOwnerApprovalDelta", 4),
        rewardSecurityDelta = o.optInt("rewardSecurityDelta", 4),
        rewardLegacyPoints = o.optInt("rewardLegacyPoints", 20),
        penaltyOwnerApprovalDelta = o.optInt("penaltyOwnerApprovalDelta", -8),
        penaltySecurityDelta = o.optInt("penaltySecurityDelta", -7),
        status = runCatching { BoardroomUltimatumStatus.valueOf(o.optString("status")) }
            .getOrDefault(BoardroomUltimatumStatus.ACTIVE),
        resolvedValue = if (o.has("resolvedValue")) o.optInt("resolvedValue") else null,
        isSoftened = o.optBoolean("isSoftened", false)
    )

    private fun serializeBoardroomSession(s: QuarterlyBoardroomSession): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("seasonYear", s.seasonYear)
        put("quarter", s.quarter.name)
        put("weekConvened", s.weekConvened)
        put("isContractRenewalVoteRequired", s.isContractRenewalVoteRequired)
        put("selectedPitch", s.selectedPitch.name)
        put("ballots", JSONArray().apply {
            s.ballots.forEach { b ->
                put(JSONObject().apply {
                    put("franchiseId", b.franchiseId)
                    put("teamFullName", b.teamFullName)
                    put("ownershipGroupName", b.ownershipGroupName)
                    put("ownerName", b.ownerName)
                    put("ownerRoleTitle", b.ownerRoleTitle)
                    put("archetype", b.archetype.name)
                    put("marketTier", b.marketTier)
                    put("ownerApprovalSnapshot", b.ownerApprovalSnapshot)
                    put("confidenceScore", b.confidenceScore)
                    put("vote", b.vote.name)
                    put("proposedTermYears", b.proposedTermYears)
                    put("rationale", b.rationale)
                })
            }
        })
        put("proposedUltimatums", JSONArray().apply {
            s.proposedUltimatums.forEach { put(serializeBoardroomUltimatum(it)) }
        })
        s.verdict?.let { put("verdict", it.name) }
        put("yesVotes", s.yesVotes)
        put("noVotes", s.noVotes)
        put("abstainVotes", s.abstainVotes)
        put("isResolved", s.isResolved)
        put("executiveSummary", s.executiveSummary)
    }

    private fun deserializeBoardroomSession(o: JSONObject): QuarterlyBoardroomSession {
        val ballotsArr = o.optJSONArray("ballots") ?: JSONArray()
        val ballots = (0 until ballotsArr.length()).mapNotNull { i ->
            val b = ballotsArr.optJSONObject(i) ?: return@mapNotNull null
            BoardroomOwnerBallot(
                franchiseId = b.optString("franchiseId"),
                teamFullName = b.optString("teamFullName"),
                ownershipGroupName = b.optString("ownershipGroupName"),
                ownerName = b.optString("ownerName"),
                ownerRoleTitle = b.optString("ownerRoleTitle", "Managing Governor"),
                archetype = runCatching { OwnerArchetype.valueOf(b.optString("archetype")) }
                    .getOrDefault(OwnerArchetype.FISCAL_HAWK),
                marketTier = b.optString("marketTier", "Mid"),
                ownerApprovalSnapshot = b.optInt("ownerApprovalSnapshot", 75),
                confidenceScore = b.optInt("confidenceScore", 70),
                vote = runCatching { VoteChoice.valueOf(b.optString("vote")) }.getOrDefault(VoteChoice.APPROVE),
                proposedTermYears = b.optInt("proposedTermYears", 2),
                rationale = b.optString("rationale")
            )
        }
        val ultArr = o.optJSONArray("proposedUltimatums") ?: JSONArray()
        val ults = (0 until ultArr.length()).mapNotNull { i ->
            ultArr.optJSONObject(i)?.let(::deserializeBoardroomUltimatum)
        }
        val verdictStr = o.optString("verdict", "").takeIf { it.isNotBlank() }
        return QuarterlyBoardroomSession(
            id = o.optString("id"),
            seasonYear = o.optInt("seasonYear", 2026),
            quarter = runCatching { BoardroomQuarter.valueOf(o.optString("quarter")) }.getOrDefault(BoardroomQuarter.Q1),
            weekConvened = o.optInt("weekConvened", 1),
            isContractRenewalVoteRequired = o.optBoolean("isContractRenewalVoteRequired", true),
            selectedPitch = runCatching { BoardroomPitchStrategy.valueOf(o.optString("selectedPitch")) }
                .getOrDefault(BoardroomPitchStrategy.FISCAL_STEWARDSHIP),
            ballots = ballots,
            proposedUltimatums = ults,
            verdict = verdictStr?.let { runCatching { BoardroomContractVerdict.valueOf(it) }.getOrNull() },
            yesVotes = o.optInt("yesVotes", 0),
            noVotes = o.optInt("noVotes", 0),
            abstainVotes = o.optInt("abstainVotes", 0),
            isResolved = o.optBoolean("isResolved", false),
            executiveSummary = o.optString("executiveSummary", "")
        )
    }

    fun saveQuarterlyBoardroomState(state: QuarterlyBoardroomState) {
        val root = JSONObject().apply {
            state.pendingMeeting?.let { put("pendingMeeting", serializeBoardroomSession(it)) }
            put("activeUltimatums", JSONArray().apply {
                state.activeUltimatums.forEach { put(serializeBoardroomUltimatum(it)) }
            })
            put("completedUltimatums", JSONArray().apply {
                state.completedUltimatums.take(30).forEach { put(serializeBoardroomUltimatum(it)) }
            })
            put("meetingHistory", JSONArray().apply {
                state.meetingHistory.take(24).forEach { put(serializeBoardroomSession(it)) }
            })
            put("boardProbationActive", state.boardProbationActive)
            put("lastConvenedQuarterKey", state.lastConvenedQuarterKey)
            put("lastBoardroomHeadline", state.lastBoardroomHeadline)
        }
        settingsPrefs.edit { putString("quarterly_boardroom_state_json", root.toString()) }
    }

    fun loadQuarterlyBoardroomState(): QuarterlyBoardroomState? {
        val raw = settingsPrefs.getString("quarterly_boardroom_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val activeArr = root.optJSONArray("activeUltimatums") ?: JSONArray()
            val completedArr = root.optJSONArray("completedUltimatums") ?: JSONArray()
            val historyArr = root.optJSONArray("meetingHistory") ?: JSONArray()
            QuarterlyBoardroomState(
                pendingMeeting = root.optJSONObject("pendingMeeting")?.let(::deserializeBoardroomSession),
                activeUltimatums = (0 until activeArr.length()).mapNotNull { i ->
                    activeArr.optJSONObject(i)?.let(::deserializeBoardroomUltimatum)
                },
                completedUltimatums = (0 until completedArr.length()).mapNotNull { i ->
                    completedArr.optJSONObject(i)?.let(::deserializeBoardroomUltimatum)
                },
                meetingHistory = (0 until historyArr.length()).mapNotNull { i ->
                    historyArr.optJSONObject(i)?.let(::deserializeBoardroomSession)
                },
                boardProbationActive = root.optBoolean("boardProbationActive", false),
                lastConvenedQuarterKey = root.optString("lastConvenedQuarterKey", ""),
                lastBoardroomHeadline = root.optString(
                    "lastBoardroomHeadline",
                    "Board of Governors quarterly meeting cycle initialized (Q1–Q4)."
                )
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveMedicalInsuranceState(state: MedicalInsuranceState) {
        val claimsArr = JSONArray()
        state.claims.take(60).forEach { c ->
            claimsArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("injuryId", c.injuryId)
                    put("seasonYear", c.seasonYear)
                    put("weekNumber", c.weekNumber)
                    put("franchiseId", c.franchiseId)
                    put("franchiseName", c.franchiseName)
                    put("playerId", c.playerId)
                    put("playerName", c.playerName)
                    put("playerOverall", c.playerOverall)
                    put("salaryMillions", c.salaryMillions)
                    put("injuryDisplayName", c.injuryDisplayName)
                    put("severityLabel", c.severityLabel)
                    put("weeksOut", c.weeksOut)
                    put("coverageTier", c.coverageTier.name)
                    put("payoutMillions", c.payoutMillions)
                    put("isStarPlayer", c.isStarPlayer)
                    put("isAutoClaim", c.isAutoClaim)
                }
            )
        }
        val root = JSONObject().apply {
            put("selectedTier", state.selectedTier.name)
            put("autoFileClaims", state.autoFileClaims)
            put("totalPayoutsCollectedMillions", state.totalPayoutsCollectedMillions)
            put("totalPremiumsPaidMillions", state.totalPremiumsPaidMillions)
            put("lastMedicalHeadline", state.lastMedicalHeadline)
            put("claims", claimsArr)
        }
        settingsPrefs.edit { putString("medical_insurance_state_json", root.toString()) }
    }

    fun loadMedicalInsuranceState(): MedicalInsuranceState? {
        val raw = settingsPrefs.getString("medical_insurance_state_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val claimsArr = root.optJSONArray("claims") ?: JSONArray()
            val claims = (0 until claimsArr.length()).mapNotNull { i ->
                val o = claimsArr.optJSONObject(i) ?: return@mapNotNull null
                InsuranceClaimRecord(
                    id = o.optString("id"),
                    injuryId = o.optString("injuryId"),
                    seasonYear = o.optInt("seasonYear", 2026),
                    weekNumber = o.optInt("weekNumber", 1),
                    franchiseId = o.optString("franchiseId"),
                    franchiseName = o.optString("franchiseName"),
                    playerId = o.optString("playerId"),
                    playerName = o.optString("playerName"),
                    playerOverall = o.optInt("playerOverall", 75),
                    salaryMillions = o.optLong("salaryMillions", 10L),
                    injuryDisplayName = o.optString("injuryDisplayName"),
                    severityLabel = o.optString("severityLabel"),
                    weeksOut = o.optInt("weeksOut", 1),
                    coverageTier = runCatching {
                        MedicalInsuranceTier.valueOf(o.optString("coverageTier"))
                    }.getOrDefault(MedicalInsuranceTier.STANDARD_LEAGUE_POOL),
                    payoutMillions = o.optLong("payoutMillions", 1L),
                    isStarPlayer = o.optBoolean("isStarPlayer", false),
                    isAutoClaim = o.optBoolean("isAutoClaim", true)
                )
            }
            MedicalInsuranceState(
                selectedTier = runCatching {
                    MedicalInsuranceTier.valueOf(root.optString("selectedTier"))
                }.getOrDefault(MedicalInsuranceTier.STANDARD_LEAGUE_POOL),
                autoFileClaims = root.optBoolean("autoFileClaims", true),
                claims = claims,
                totalPayoutsCollectedMillions = root.optLong("totalPayoutsCollectedMillions", 0L),
                totalPremiumsPaidMillions = root.optLong("totalPremiumsPaidMillions", 0L),
                lastMedicalHeadline = root.optString(
                    "lastMedicalHeadline",
                    "League Medical Pool active — qualifying star & long-term injuries covered."
                )
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveTrophyCabinetHistory(
        champions: List<ChampionshipTrophyRecord>,
        retiredJerseys: List<RetiredJerseyRecord>
    ) {
        val champsArr = JSONArray()
        champions.take(80).forEach { rec ->
            champsArr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("seasonYear", rec.seasonYear)
                    put("sportType", rec.sportType.name)
                    put("championFranchiseId", rec.championFranchiseId)
                    put("championTeamName", rec.championTeamName)
                    put("runnerUpFranchiseId", rec.runnerUpFranchiseId)
                    put("runnerUpTeamName", rec.runnerUpTeamName)
                    put("teamColorHex", rec.teamColorHex)
                    put("secondaryColorHex", rec.secondaryColorHex)
                    put("regularSeasonRecord", rec.regularSeasonRecord)
                    put("seriesSummary", rec.seriesSummary)
                    rec.finalsMvpPlayerId?.let { put("finalsMvpPlayerId", it) }
                    put("finalsMvpName", rec.finalsMvpName)
                    put("finalsMvpStatsSummary", rec.finalsMvpStatsSummary)
                    put("headline", rec.headline)
                    put("valuationMillions", rec.valuationMillions)
                }
            )
        }
        val jerseysArr = JSONArray()
        retiredJerseys.take(160).forEach { j ->
            jerseysArr.put(
                JSONObject().apply {
                    put("id", j.id)
                    put("jerseyNumber", j.jerseyNumber)
                    put("playerId", j.playerId)
                    put("playerName", j.playerName)
                    put("position", j.position)
                    put("peakOverall", j.peakOverall)
                    put("franchiseId", j.franchiseId)
                    put("franchiseName", j.franchiseName)
                    put("teamColorHex", j.teamColorHex)
                    put("secondaryColorHex", j.secondaryColorHex)
                    put("retiredYear", j.retiredYear)
                    put("championshipsWon", j.championshipsWon)
                    put("seasonsPlayed", j.seasonsPlayed)
                    put("accoladeSummary", j.accoladeSummary)
                    put("ceremonyHeadline", j.ceremonyHeadline)
                    put("isHallOfFamer", j.isHallOfFamer)
                    put("isAutoRetired", j.isAutoRetired)
                }
            )
        }
        val root = JSONObject().apply {
            put("champions", champsArr)
            put("retiredJerseys", jerseysArr)
        }
        settingsPrefs.edit { putString("trophy_cabinet_history_json", root.toString()) }
    }

    fun loadTrophyCabinetHistory(): Pair<List<ChampionshipTrophyRecord>, List<RetiredJerseyRecord>>? {
        val raw = settingsPrefs.getString("trophy_cabinet_history_json", null) ?: return null
        return try {
            val root = JSONObject(raw)
            val champsArr = root.optJSONArray("champions") ?: JSONArray()
            val champs = (0 until champsArr.length()).mapNotNull { i ->
                val o = champsArr.optJSONObject(i) ?: return@mapNotNull null
                ChampionshipTrophyRecord(
                    id = o.optString("id"),
                    seasonYear = o.optInt("seasonYear", 2026),
                    sportType = runCatching { SportType.valueOf(o.optString("sportType")) }
                        .getOrDefault(SportType.BASKETBALL),
                    championFranchiseId = o.optString("championFranchiseId"),
                    championTeamName = o.optString("championTeamName"),
                    runnerUpFranchiseId = o.optString("runnerUpFranchiseId"),
                    runnerUpTeamName = o.optString("runnerUpTeamName"),
                    teamColorHex = o.optLong("teamColorHex", 0xFFEAB308L),
                    secondaryColorHex = o.optLong("secondaryColorHex", 0xFF1E293BL),
                    regularSeasonRecord = o.optString("regularSeasonRecord", ""),
                    seriesSummary = o.optString("seriesSummary", ""),
                    finalsMvpPlayerId = o.optString("finalsMvpPlayerId", "").takeIf { it.isNotBlank() },
                    finalsMvpName = o.optString("finalsMvpName", "Finals MVP"),
                    finalsMvpStatsSummary = o.optString("finalsMvpStatsSummary", ""),
                    headline = o.optString("headline", ""),
                    valuationMillions = o.optLong("valuationMillions", 420L)
                )
            }
            val jerseysArr = root.optJSONArray("retiredJerseys") ?: JSONArray()
            val jerseys = (0 until jerseysArr.length()).mapNotNull { i ->
                val o = jerseysArr.optJSONObject(i) ?: return@mapNotNull null
                RetiredJerseyRecord(
                    id = o.optString("id"),
                    jerseyNumber = o.optInt("jerseyNumber", 1).coerceIn(1, 99),
                    playerId = o.optString("playerId"),
                    playerName = o.optString("playerName"),
                    position = o.optString("position", "G"),
                    peakOverall = o.optInt("peakOverall", 85),
                    franchiseId = o.optString("franchiseId"),
                    franchiseName = o.optString("franchiseName"),
                    teamColorHex = o.optLong("teamColorHex", 0xFF1D428AL),
                    secondaryColorHex = o.optLong("secondaryColorHex", 0xFFF59E0BL),
                    retiredYear = o.optInt("retiredYear", 2026),
                    championshipsWon = o.optInt("championshipsWon", 0),
                    seasonsPlayed = o.optInt("seasonsPlayed", 1),
                    accoladeSummary = o.optString("accoladeSummary", ""),
                    ceremonyHeadline = o.optString("ceremonyHeadline", ""),
                    isHallOfFamer = o.optBoolean("isHallOfFamer", false),
                    isAutoRetired = o.optBoolean("isAutoRetired", true)
                )
            }
            champs to jerseys
        } catch (_: Exception) {
            null
        }
    }
}




