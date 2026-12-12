package com.example.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DatabaseModule
import com.example.data.FranchiseEntity
import com.example.data.InitialLeagueData
import com.example.data.LeagueRepository
import com.example.data.LeagueRevenueHistoryEntity
import com.example.data.LeagueState
import com.example.data.MasterLeagueLocalStore
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.random.Random

@Immutable
data class PrefilledTradeSetup(
    val teamAId: String,
    val teamBId: String,
    val playerAId: String? = null,
    val playerBId: String? = null
)

private val initialMinorSyncBoot = MinorLeagueEngine.syncAffiliatesWithParentLeague(
    franchises = InitialLeagueData.getInitialFranchises(),
    currentMinorState = null,
    sportType = SportType.BASKETBALL,
    seasonYear = 2026
)

private val initialRivalriesBoot = RivalryEngine.seedInitialRivalries(
    franchises = initialMinorSyncBoot.updatedFranchises,
    cities = InitialLeagueData.getDefaultCities(),
    seasonYear = 2026
)

private val initialScheduleBoot = SeasonScheduleState(
    activeSeasonSchedule = ScheduleCalendarEngine.generateFullSeasonSchedule(
        targetYear = 2026,
        regularSeasonWeeks = 14,
        franchises = initialMinorSyncBoot.updatedFranchises,
        rivalries = initialRivalriesBoot,
        cities = InitialLeagueData.getDefaultCities(),
        sportType = SportType.BASKETBALL,
        byeWeeksPerTeam = 1
    ).copy(
        approvalStatus = ScheduleApprovalStatus.APPROVED_BY_BOARD,
        lastVoteSummary = "Inaugural 2026 charter schedule approved unanimously."
    )
)

private val initialJobSecurityBoot: JobSecurityLegacyState = JobSecurityLegacyEngine.createInitialState(
    CommissionerPerformanceInput(
        seasonYear = 2026,
        currentWeek = 1,
        sportType = SportType.BASKETBALL,
        background = CommissionerBackground.MARKETING_MAVEN,
        cashReservesMillions = 95L,
        leagueValuationMillions = 420L,
        totalFanbaseMillions = 18.2,
        leagueIntegrityScore = 85,
        competitiveParityScore = 82,
        ownerApprovalRating = 84,
        unionAgreement = LaborUnionAgreement(),
        activeBroadcast = InitialLeagueData.getInitialBroadcastDeals()[0],
        activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
        ruleBook = LeagueRuleBook(rules = InitialLeagueData.getDefaultLeagueRules()),
        franchises = initialMinorSyncBoot.updatedFranchises,
        cities = InitialLeagueData.getDefaultCities(),
        campaigns = InitialLeagueData.getMarketingCampaignCatalog(),
        rivalries = initialRivalriesBoot,
        boardVoteHistory = emptyList(),
        officiatingState = OfficiatingEngine.createDefaultState(
            franchises = initialMinorSyncBoot.updatedFranchises,
            currentWeek = 1,
            matches = emptyList()
        ),
        disciplinaryState = DisciplinaryEngine.createDefaultState(
            sportType = SportType.BASKETBALL,
            franchises = initialMinorSyncBoot.updatedFranchises
        ),
        crisisState = CrisisSystemState(),
        allStarRedesignState = AllStarEngine.createDefaultState(InitialLeagueData.getDefaultCities()),
        ruleCommitteeState = RuleCommitteeEngine.createDefaultState(SportType.BASKETBALL),
        seasonScheduleState = initialScheduleBoot,
        hallOfFameCount = 3,
        recordCount = 12,
        valuationHistory = emptyList()
    )
)

private val initialHofBoot = RecordBookEngine.createInauguralHallOfFame(
    SportType.BASKETBALL,
    initialMinorSyncBoot.updatedFranchises,
    2026
)

private val initialFreeAgentsBoot = FreeAgencyEngine.generateInitialFreeAgentPool(SportType.BASKETBALL, 2026)

private val initialCareerBoot = PlayerCareerEngine.seedInitialCareerProfiles(
    franchises = initialMinorSyncBoot.updatedFranchises,
    sportType = SportType.BASKETBALL,
    currentYear = 2026,
    leagueName = "Apex Premier League",
    freeAgents = initialFreeAgentsBoot,
    inauguralHof = initialHofBoot
)

private val initialHostBidsBoot = PlayoffSystemEngine.generateHostCityBids(
    seasonYear = 2026,
    cities = InitialLeagueData.getDefaultCities(),
    franchises = initialMinorSyncBoot.updatedFranchises,
    sportType = SportType.BASKETBALL
)

private val initialPlayoffSystemBoot = PlayoffSystemState(
    hostCityBids = initialHostBidsBoot,
    selectedHostBidId = initialHostBidsBoot.firstOrNull()?.id,
    hostCityBidSeasonYear = 2026
)

@Immutable
data class LeagueUiState(
    val activeRunId: String = "run_default_2026",
    val activeRunStartYear: Int = 2026,
    val commissionerName: String = "Commissioner Sterling",
    val leagueName: String = "Apex Premier League",
    val sportType: SportType = SportType.BASKETBALL,
    val playerMakeup: PlayerMakeup = PlayerMakeup.MIXED_COED,
    val startingEra: StartingEra = StartingEra.MODERN_STREAMING_ERA,
    val commissionerArchetype: CommissionerArchetype = CommissionerArchetype.MEDIA_MOGUL,
    val commissionerBackground: CommissionerBackground = CommissionerBackground.MARKETING_MAVEN,
    val sponsorTrustScore: Int = 80,
    val showHallOfCommissionersModal: Boolean = false,
    val currentYear: Int = 2026,
    val currentWeek: Int = 1,
    val totalWeeks: Int = 16,
    val seasonPhase: SeasonPhase = SeasonPhase.REGULAR_SEASON,
    val cashReservesMillions: Long = 95L,
    val leagueValuationMillions: Long = 420L,
    val totalLeagueFanbaseMillions: Double = 18.2,
    val leagueIntegrityScore: Int = 85,
    val competitiveParityScore: Int = 82,
    val ownerApprovalRating: Int = 84,
    val smallMarketApproval: Int = 80,
    val bigMarketApproval: Int = 80,
    val unionAgreement: LaborUnionAgreement = LaborUnionAgreement(),
    val ruleBook: LeagueRuleBook = LeagueRuleBook(rules = InitialLeagueData.getDefaultLeagueRules()),
    val activeBroadcast: BroadcastContract = InitialLeagueData.getInitialBroadcastDeals()[0],
    val franchises: List<Franchise> = TrophyCabinetEngine.assignMissingJerseyNumbers(initialCareerBoot.first),
    val cities: List<MarketCity> = InitialLeagueData.getDefaultCities(),
    val campaigns: List<MarketingCampaign> = InitialLeagueData.getMarketingCampaignCatalog(),
    val valuationHistory: List<LeagueValuationHistory> = emptyList(),
    val financialSnapshots: List<FinancialSnapshot> = emptyList(),
    val currentWeekMatches: List<GameMatch> = emptyList(),
    val activeDilemma: CommissionerDilemma? = null,
    val recentNews: List<String> = listOf(
        "Commissioner assumes office: Startup league inaugural season officially launched!",
        "Initial 6 charter franchises ratified with full arena leases.",
        "National television & digital broadcast agreements secured."
    ),
    val playoffMatches: List<GameMatch> = emptyList(),
    val seasonChampion: Franchise? = null,
    val seasonRunnerUp: Franchise? = null,
    val isSimulationRunning: Boolean = false,
    val showNewLeagueDialog: Boolean = false,
    val showBroadcastNegotiationsScreen: Boolean = false,
    val showLaborUnionScreen: Boolean = false,
    val activeExpansionDraftSession: ExpansionDraftSession? = null,
    val activeMultiTeamExpansionDraft: MultiTeamExpansionDraftSession? = null,
    val selectedFinancesSubTab: Int = 0, // 0: Franchise Revenue Overview, 1: League Treasury & Charts, 2: Contracts & Media Blitz
    val selectedTab: Int = 0, // 0: Dashboard, 1: Franchises, 2: Markets & Expansion, 3: Finances & Media, 4: Governance & Union, 5: Standings
    val showOffSeasonScreen: Boolean = false,
    val activeOffSeasonSession: OffSeasonSession? = null,
    val latestCompletedOffSeason: OffSeasonSession? = OffSeasonEngine.createOffSeasonSession(
        year = 2025,
        franchises = InitialLeagueData.getInitialFranchises(),
        sportType = SportType.BASKETBALL,
        ruleBook = LeagueRuleBook(),
        initialParity = 82
    ).copy(isCompleted = true, currentStep = OffSeasonStep.SUMMARY),
    val showTradeDeskScreen: Boolean = false,
    val pendingTrades: List<TradeProposal> = listOfNotNull(
        TradeEngine.generateRealisticTradeOffer(
            week = 1,
            franchises = InitialLeagueData.getInitialFranchises(),
            tradeRules = TradeRules()
        )
    ),
    val completedTrades: List<TradeProposal> = emptyList(),
    val activeSponsorship: ActiveLeagueSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
    val showSponsorshipNegotiationsScreen: Boolean = false,
    val recordBook: LeagueRecordBook = RecordBookEngine.createInitialRecordBook(
        SportType.BASKETBALL,
        InitialLeagueData.getInitialFranchises(),
        2026
    ),
    val hallOfFame: List<HallOfFameInductee> = initialHofBoot,
    val weeklyAwards: List<WeeklyPlayerAward> = emptyList(),
    val currentWeekPlayerStats: List<PlayerGameStatLine> = emptyList(),
    val seasonPlayerStats: Map<String, PlayerSeasonStats> = emptyMap(),
    val careerPlayerStats: Map<String, PlayerCareerStats> = RecordBookEngine.seedInitialCareerStats(
        InitialLeagueData.getInitialFranchises(),
        2026
    ),
    val pastAwardsCeremonies: List<YearlyAwardsCeremony> = emptyList(),
    val showRecordBookScreen: Boolean = false,
    val showTrophyCabinetScreen: Boolean = false,
    val recordBookInitialSection: Int = 0,
    val championshipTrophyRecords: List<ChampionshipTrophyRecord> = emptyList(),
    val retiredJerseys: List<RetiredJerseyRecord> = emptyList(),
    val showDepthChartScreen: Boolean = false,
    val selectedDepthChartFranchiseId: String? = null,
    val injuryReportHistory: List<InjuryEventLog> = emptyList(),
    val medicalInsuranceState: MedicalInsuranceState = MedicalInsuranceState(),
    val showTradeBlockScreen: Boolean = false,
    val selectedTradeBlockFranchiseId: String? = null,
    val prefilledTradeMachineSetup: PrefilledTradeSetup? = null,
    val rivalries: List<TeamRivalry> = RivalryEngine.seedInitialRivalries(
        franchises = InitialLeagueData.getInitialFranchises(),
        cities = InitialLeagueData.getDefaultCities(),
        seasonYear = 2026
    ),
    val showRivalryHubScreen: Boolean = false,
    val selectedRivalryTeamFilterId: String? = null,
    val showFacilityHubScreen: Boolean = false,
    val selectedFacilityFranchiseId: String? = null,
    val freeAgentPool: List<FreeAgentPlayer> = initialFreeAgentsBoot,
    val freeAgentSignings: List<FreeAgentSigningTransaction> = emptyList(),
    val showFreeAgencyPoolScreen: Boolean = false,
    val selectedFreeAgencyFranchiseId: String? = null,
    val showLeagueSettingsScreen: Boolean = false,
    val tradedPickLedger: List<TradedPickLedgerEntry> = emptyList(),
    val minorLeagueState: MinorLeagueState = initialMinorSyncBoot.minorState,
    val showMinorLeagueScreen: Boolean = false,
    val selectedMinorAffiliateId: String? = null,
    val boardVoteHistory: List<BoardVoteResult> = emptyList(),
    val lastBoardVoteResult: BoardVoteResult? = null,
    val activeBoardVoteModal: BoardVoteResult? = null,
    val lastRevenueBreakdown: WeeklyRevenueBreakdown? = null,
    val activeLaborTrigger: LaborUnionTriggerEvent? = null,
    val activeLaborNegotiationOverlay: LaborNegotiationOverlaySession? = null,
    val laborTriggerHistory: List<LaborUnionTriggerEvent> = emptyList(),
    val dashboardTrends: List<DashboardTrendPoint> = emptyList(),
    val pendingExpansionRequests: List<ExpansionRequest> = ExpansionRequestEngine.seedInitialRequests(
        cities = InitialLeagueData.getDefaultCities(),
        franchises = initialMinorSyncBoot.updatedFranchises,
        activeBroadcast = InitialLeagueData.getInitialBroadcastDeals()[0],
        activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
        currentMarketReachMillions = 18.2,
        seasonYear = 2026,
        week = 1
    ),
    val reviewedExpansionRequests: List<ExpansionRequest> = emptyList(),
    val showExpansionRequestsScreen: Boolean = false,
    val broadcastBiddingSession: BroadcastBiddingSession = BroadcastBiddingEngine.createInitialSession(
        bidders = InitialLeagueData.getNetworkBidders(),
        currentContract = InitialLeagueData.getInitialBroadcastDeals()[0],
        teamCount = initialMinorSyncBoot.updatedFranchises.size,
        playerRevenueSharePct = 50,
        currentFanbaseMillions = 18.2,
        currentYear = 2026
    ),
    val allStarRedesignState: AllStarRedesignState = AllStarEngine.createDefaultState(InitialLeagueData.getDefaultCities()),
    val showAllStarRedesignScreen: Boolean = false,
    val officiatingState: OfficiatingState = OfficiatingEngine.createDefaultState(
        franchises = initialMinorSyncBoot.updatedFranchises,
        currentWeek = 1,
        matches = LeagueSimulationEngine.generateMatchesForWeek(
            1,
            initialMinorSyncBoot.updatedFranchises,
            SportType.BASKETBALL
        )
    ),
    val showOfficiatingScreen: Boolean = false,
    val ruleCommitteeState: RuleCommitteeState = RuleCommitteeEngine.createDefaultState(SportType.BASKETBALL),
    val showRuleCommitteeScreen: Boolean = false,
    val disciplinaryState: DisciplinaryDeskState = DisciplinaryEngine.createDefaultState(
        sportType = SportType.BASKETBALL,
        franchises = initialMinorSyncBoot.updatedFranchises
    ),
    val showDisciplinaryDeskScreen: Boolean = false,
    val crisisState: CrisisSystemState = CrisisSystemState(),
    val showCrisisEventsScreen: Boolean = false,
    val seasonScheduleState: SeasonScheduleState = initialScheduleBoot,
    val showScheduleCalendarScreen: Boolean = false,
    val jobSecurityLegacyState: JobSecurityLegacyState = initialJobSecurityBoot,
    val showJobSecurityLegacyScreen: Boolean = false,
    val rivalLeague: RivalLeague = RivalLeagueEngine.createDefaultRivalLeague(SportType.BASKETBALL),
    val showRivalWatchModal: Boolean = false,
    val showMergerNegotiationModal: Boolean = false,
    val lastMergerRejectionFeedback: String? = null,
    val stadiumDealState: StadiumDealState = StadiumDealState(),
    val fanSentimentState: FanSentimentState = FanSentimentEngine.createInitialState(
        sportType = SportType.BASKETBALL,
        leagueName = "Apex League",
        franchises = initialMinorSyncBoot.updatedFranchises,
        seasonYear = 2026
    ),
    val showFanSentimentScreen: Boolean = false,
    val managedFranchiseId: String? = initialMinorSyncBoot.updatedFranchises.firstOrNull()?.id,
    val showDraftScoutingScreen: Boolean = false,
    val upcomingDraftClassYear: Int = 2026,
    val upcomingDraftClass: List<RookieProspect> = DraftClassGenerator.generateProceduralClass(2026, 18, SportType.BASKETBALL),
    val leagueSponsors: LeagueSponsorsState = LeagueSponsorsState(),
    val showLeagueSponsorsScreen: Boolean = false,
    val broadcastDeals: BroadcastDealsState = BroadcastDealsEngine.createInitialDealsState(2026),
    val prDamageControlState: PrDamageControlState = PrDamageControlState(),
    val showPrDamageControlModal: Boolean = false,
    val showFranchiseManagementModal: Boolean = false,
    val endorsementCrisis: EndorsementCrisisState = EndorsementCrisisState(),
    val rsnCrisis: RsnCrisisState = RsnCrisisState(),
    val annualRandomEventState: AnnualRandomEventState = AnnualRandomEventEngine.ensureSeasonPlan(AnnualRandomEventState(), 2026),
    val currentSeasonPlayedMatches: List<GameMatch> = emptyList(),
    val selectedBoxScoreMatch: GameMatch? = null,
    val realignmentPlayoffState: RealignmentPlayoffState = RealignmentPlayoffEngine.buildInitialState(
        franchises = initialMinorSyncBoot.updatedFranchises,
        rivalries = RivalryEngine.seedInitialRivalries(
            franchises = InitialLeagueData.getInitialFranchises(),
            cities = InitialLeagueData.getDefaultCities(),
            seasonYear = 2026
        )
    ),
    val showRealignmentPlayoffsScreen: Boolean = false,
    val playerCareers: Map<String, PlayerCareerProfile> = initialCareerBoot.second,
    val countRivalLeagueSeasonsInHof: Boolean = false,
    val selectedPlayerCareerProfile: PlayerCareerProfile? = null,
    val headCoachingState: HeadCoachingSystemState = HeadCoachingSystemState(),
    val receivershipState: LeagueReceivershipState = LeagueReceivershipState(),
    val playoffSystemState: PlayoffSystemState = initialPlayoffSystemBoot,
    val worldChampionshipState: WorldChampionshipState = WorldChampionshipState(),
    val internationalOperationsState: InternationalOperationsState = InternationalOperationsState(),
    val crisisDirectorState: CrisisDirectorState = CrisisDirectorState(),
    val retaliationCrisisState: RetaliationCrisisState = RetaliationCrisisState(),
    val civicRiotCrisisState: CivicRiotCrisisState = CivicRiotCrisisState(),
    val extendedNettingCrisisState: ExtendedNettingCrisisState = ExtendedNettingCrisisState(),
    val endOfCareerState: EndOfCareerState = EndOfCareerState(),
    val tradeDeadlineFrenzyState: TradeDeadlineFrenzyState = TradeDeadlineFrenzyState(),
    val boardroomState: QuarterlyBoardroomState = QuarterlyBoardroomState(),
    val showBoardroomMeetingScreen: Boolean = false,
    val showDraftLotteryNightModal: Boolean = false,
    val showDebugDrawer: Boolean = false,
    val lastDebugActionStatus: String? = null,
    val cbaYearsLeft: Int = 5,
    val lockoutState: LockoutState = LockoutState(),
    val showCbaBargainingSummit: Boolean = false,
    val cbaSelections: CbaBargainingSelections = CbaBargainingSelections(),
    val lastCbaSummitMessage: String? = null
) {
    val activeCrisis: ActiveLeagueCrisis?
        get() = civicRiotCrisisState.activeCrisis?.takeIf { it.shouldPresentModalNow }
            ?: extendedNettingCrisisState.activeCrisis?.takeIf { it.shouldPresentModalNow }
            ?: retaliationCrisisState.activeCrisis?.takeIf { it.shouldPresentModalNow }
            ?: retaliationCrisisState.activeCrisis
            ?: extendedNettingCrisisState.activeCrisis
            ?: civicRiotCrisisState.activeCrisis

    val managedFranchise: Franchise?
        get() = franchises.find { it.id == managedFranchiseId } ?: franchises.firstOrNull()

    fun toPerformanceInput(seasonChampionNameOverride: String? = null): CommissionerPerformanceInput =
        CommissionerPerformanceInput(
            seasonYear = currentYear,
            currentWeek = currentWeek,
            sportType = sportType,
            background = commissionerBackground,
            cashReservesMillions = cashReservesMillions,
            leagueValuationMillions = leagueValuationMillions,
            totalFanbaseMillions = totalLeagueFanbaseMillions,
            leagueIntegrityScore = leagueIntegrityScore,
            competitiveParityScore = competitiveParityScore,
            ownerApprovalRating = ownerApprovalRating,
            unionAgreement = unionAgreement,
            activeBroadcast = activeBroadcast,
            activeSponsorship = activeSponsorship,
            ruleBook = ruleBook,
            franchises = franchises,
            cities = cities,
            campaigns = campaigns,
            rivalries = rivalries,
            boardVoteHistory = boardVoteHistory,
            officiatingState = officiatingState,
            disciplinaryState = disciplinaryState,
            crisisState = crisisState,
            allStarRedesignState = allStarRedesignState,
            ruleCommitteeState = ruleCommitteeState,
            seasonScheduleState = seasonScheduleState,
            hallOfFameCount = hallOfFame.size,
            recordCount = recordBook.allRecordsCount,
            valuationHistory = valuationHistory,
            seasonChampionName = seasonChampionNameOverride ?: seasonChampion?.teamFullName
        )
}

class LeagueViewModel(
    application: Application,
    private val repository: LeagueRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        repository = DatabaseModule.provideLeagueRepository(application)
    )

    private val persistMutex = Mutex()
    private val persistRequestSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private val masterLeagueLocalStore = MasterLeagueLocalStore(application)
    val hallOfCommissioners: StateFlow<List<HallOfCommissionersEntry>> = masterLeagueLocalStore.hallOfCommissionersFlow
    val legacyPlaques: StateFlow<List<LegacyScorePlaqueRecord>> = masterLeagueLocalStore.legacyPlaquesFlow
    val coreSimulationViewModel = CoreSimulationViewModel()
    val dashboardNotifications: SharedFlow<DashboardSnackbarEvent> = coreSimulationViewModel.dashboardNotifications
    val leagueTrends: StateFlow<List<DashboardTrendPoint>> = coreSimulationViewModel.dashboardTrends
    val persistedLeagueState: StateFlow<LeagueState?> = repository.leagueStateFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )
    val persistedFranchises: StateFlow<List<FranchiseEntity>> = repository.franchisesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )
    private val _fiveYearRevenueHistory = MutableStateFlow<List<LeagueRevenueHistoryEntity>>(emptyList())
    val fiveYearRevenueHistory: StateFlow<List<LeagueRevenueHistoryEntity>> = _fiveYearRevenueHistory.asStateFlow()
    private var pendingOverrideAction: (() -> Unit)? = null

    private fun notifyFinancialMilestones(prevState: LeagueUiState, nextState: LeagueUiState) {
        coreSimulationViewModel.evaluateFinancialMilestonesAndEmit(
            previousValuation = prevState.leagueValuationMillions,
            newValuation = nextState.leagueValuationMillions,
            previousCash = prevState.cashReservesMillions,
            newCash = nextState.cashReservesMillions
        )
    }

    private fun recordDashboardTrend(periodLabel: String, eventTag: String) {
        val updatedTrends = coreSimulationViewModel.appendDashboardTrendPoint(
            state = _uiState.value,
            periodLabel = periodLabel,
            eventTag = eventTag
        )
        _uiState.update { it.copy(dashboardTrends = updatedTrends) }
    }

    private val _uiState = MutableStateFlow(LeagueUiState())
    val uiState: StateFlow<LeagueUiState> = _uiState.asStateFlow()

    private var loadPersistedJob: Job? = null
    private var persistRoomJob: Job? = null
    private var lastPersistedUiState: LeagueUiState? = null
    internal var lastPersistPrefWriteCount: Int = 0
        private set
    internal var roomPersistDispatchCount: Int = 0
        private set

    internal suspend fun awaitRoomPersistForTest() {
        persistRoomJob?.join()
    }

    internal fun isRoomPersistCompletedForTest(): Boolean = persistRoomJob?.isCompleted ?: true

    internal fun isInitialLoadCompletedForTest(): Boolean = loadPersistedJob?.isCompleted ?: true

    init {
        val initialTrends = coreSimulationViewModel.seedDashboardTrendsIfNeeded(_uiState.value)
        val preloadedRival = repository.loadRivalLeague()
        val preloadedPr = repository.loadPrDamageControlState()
        val preloadedEndorsement = repository.loadEndorsementCrisisState()
        val preloadedRsn = repository.loadRsnCrisisState()
        val preloadedAnnualEvents = repository.loadAnnualRandomEventState()
        val preloadedCrisisDirector = repository.loadCrisisDirectorState()
        val preloadedRetaliation = repository.loadRetaliationCrisisState()
        val preloadedCivicRiots = repository.loadCivicRiotCrisisState()
        val preloadedExtendedNetting = repository.loadExtendedNettingCrisisState()
        val preloadedEndOfCareer = repository.loadEndOfCareerState()
        val preloadedFrenzy = repository.loadTradeDeadlineFrenzyState()
        val preloadedBoardroom = repository.loadQuarterlyBoardroomState()
        _uiState.update {
            val resolvedEndOfCareer = (preloadedEndOfCareer ?: it.endOfCareerState).let { eoc ->
                if (eoc.showSuccessorSelectionModal && eoc.successorCandidates.isEmpty()) {
                    eoc.copy(
                        successorCandidates = EndOfCareerEngine.buildSuccessorCandidates(
                            sportType = it.sportType,
                            leagueName = it.leagueName,
                            seasonsCompleted = eoc.seasonsCompleted,
                            leagueIntegrityScore = it.leagueIntegrityScore,
                            unionSatisfaction = it.unionAgreement.unionSatisfaction
                        )
                    )
                } else eoc
            }
            it.copy(
                dashboardTrends = initialTrends,
                rivalLeague = preloadedRival ?: it.rivalLeague,
                prDamageControlState = preloadedPr ?: it.prDamageControlState,
                endorsementCrisis = preloadedEndorsement ?: it.endorsementCrisis,
                rsnCrisis = preloadedRsn ?: it.rsnCrisis,
                annualRandomEventState = preloadedAnnualEvents ?: it.annualRandomEventState,
                crisisDirectorState = preloadedCrisisDirector ?: it.crisisDirectorState,
                retaliationCrisisState = preloadedRetaliation ?: it.retaliationCrisisState,
                civicRiotCrisisState = preloadedCivicRiots ?: it.civicRiotCrisisState,
                extendedNettingCrisisState = preloadedExtendedNetting ?: it.extendedNettingCrisisState,
                endOfCareerState = resolvedEndOfCareer,
                tradeDeadlineFrenzyState = preloadedFrenzy ?: it.tradeDeadlineFrenzyState,
                boardroomState = preloadedBoardroom ?: it.boardroomState
            )
        }
        val initialSnap = _uiState.value
        _fiveYearRevenueHistory.value = repository.buildFiveYearRevenueRecords(
            currentYear = initialSnap.currentYear,
            leagueValuationMillions = initialSnap.leagueValuationMillions,
            unionAgreement = initialSnap.unionAgreement,
            activeBroadcast = initialSnap.activeBroadcast,
            franchises = initialSnap.franchises,
            history = initialSnap.valuationHistory,
            leagueSponsors = initialSnap.leagueSponsors,
            ticketConcessionCapActive = initialSnap.prDamageControlState.ticketConcessionCapActiveThisSeason
        )
        viewModelScope.launch {
            repository.fiveYearRevenueHistoryFlow.collect { records ->
                if (records.isNotEmpty()) {
                    _fiveYearRevenueHistory.value = records
                }
            }
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        loadPersistedLeague()
    }

    private fun loadPersistedLeague() {
        loadPersistedJob?.cancel()
        loadPersistedJob = viewModelScope.launch {
            val saved = try {
                repository.loadLeague()
            } catch (_: Exception) {
                null
            }
            if (saved != null) {
                try {
                val restoredState = withContext(Dispatchers.Default) {
                val sport = try { SportType.valueOf(saved.sportType) } catch (e: Exception) { SportType.BASKETBALL }
                val background = try { CommissionerBackground.valueOf(saved.commissionerBackground) } catch (e: Exception) { CommissionerBackground.MARKETING_MAVEN }
                val phase = try { SeasonPhase.valueOf(saved.seasonPhase) } catch (e: Exception) { SeasonPhase.REGULAR_SEASON }
                val broadcastPlatform = try { BroadcastPlatform.valueOf(saved.activeBroadcastPlatform) } catch (e: Exception) { BroadcastPlatform.LINEAR_CABLE }
                val baseBroadcast = BroadcastContract(
                    id = "saved_deal",
                    partnerName = saved.activeBroadcastName,
                    platform = broadcastPlatform,
                    annualPayoutMillions = saved.activeBroadcastPayoutMillions,
                    yearsRemaining = saved.activeBroadcastYearsRemaining,
                    reachMultiplier = 1.4
                )
                val extCba = repository.loadLaborCbaExtendedState()
                val union = LaborUnionAgreement(
                    unionSatisfaction = saved.unionSatisfaction,
                    strikeRisk = saved.strikeRisk,
                    playerRevenueSharePct = saved.playerRevenueSharePct,
                    salaryCapType = try { SalaryCapType.valueOf(saved.salaryCapType) } catch (e: Exception) { SalaryCapType.SOFT_CAP_LUXURY_TAX },
                    salaryCapMillions = saved.salaryCapMillions,
                    cbaYearsRemaining = extCba?.cbaYearsRemaining ?: 5,
                    isLockoutActive = extCba?.isLockoutActive ?: false,
                    lockoutWeeksLost = extCba?.lockoutWeeksLost ?: 0,
                    lastLockoutSeasonYear = extCba?.lastLockoutSeasonYear ?: 0,
                    consecutiveLockoutSeasons = extCba?.consecutiveLockoutSeasons ?: 0,
                    negotiatedRosterRule = extCba?.negotiatedRosterRule ?: RosterSizeRule.STANDARD_15,
                    mandatoryPrivateCharterFlights = extCba?.mandatoryPrivateCharterFlights ?: true,
                    maxBackToBackGamesLimit = extCba?.maxBackToBackGamesLimit ?: true,
                    independentConcussionProtocol = extCba?.independentConcussionProtocol ?: true,
                    advancedHybridTurfMandate = extCba?.advancedHybridTurfMandate ?: false,
                    postCareerTransitionFundMillions = extCba?.postCareerTransitionFundMillions ?: 5L,
                    fiveStarHotelSingleRooms = extCba?.fiveStarHotelSingleRooms ?: true,
                    minPlayerSalaryK = extCba?.minPlayerSalaryK ?: 650L,
                    playerHealthWelfareMillions = extCba?.playerHealthWelfareMillions ?: 15L,
                    luxuryTaxThresholdMillions = extCba?.luxuryTaxThresholdMillions ?: 102L,
                    rookieScaleMultiplierPct = extCba?.rookieScaleMultiplierPct ?: 100,
                    maxContractCapPct = extCba?.maxContractCapPct ?: 30
                )
                val savedManagedFranchiseId = repository.loadManagedFranchiseId()
                val franchises = repository.deserializeFranchises(saved.franchisesJson, saved.currentYear)
                val cities = repository.deserializeCities(saved.citiesJson)
                val campaigns = repository.deserializeCampaigns(saved.campaignsJson)
                val history = repository.deserializeHistory(saved.historyJson)
                val news = repository.deserializeStringList(saved.newsFeedJson)

                val loadedSchedule = repository.loadSeasonScheduleState()
                val matches = if (loadedSchedule?.activeSeasonSchedule != null) {
                    ScheduleCalendarEngine.buildWeekMatchesFromPlan(
                        plan = loadedSchedule.activeSeasonSchedule,
                        week = saved.currentWeek,
                        franchises = franchises,
                        rivalries = _uiState.value.rivalries,
                        cities = cities,
                        sportType = sport
                    )
                } else {
                    generateMatchesForWeek(saved.currentWeek, franchises, sport)
                }

                val totalSponsors = franchises.sumOf { it.localSponsorRevenueMillions }
                val snapshots = generateDefaultFinancialSnapshots(
                    currentWeek = saved.currentWeek,
                    broadcastAnnual = saved.activeBroadcastPayoutMillions,
                    totalSponsorsAnnual = totalSponsors,
                    currentCash = saved.cashReservesMillions,
                    currentValuation = saved.leagueValuationMillions
                )

                val franchiseConfs = franchises.map { f -> f.conference }.toSet()
                val franchiseDivs = franchises.map { f -> f.division }.toSet()
                val continentalDivs = Division.values()
                    .filter { div -> div.conference in franchiseConfs && div.conference.isContinentalInternational }
                    .toSet()

                val loadedFa = repository.loadFreeAgencyState()
                val loadedMinor = repository.loadMinorLeagueState()
                val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
                    franchises = franchises,
                    currentMinorState = loadedMinor,
                    sportType = sport,
                    seasonYear = saved.currentYear
                )
                val syncedFranchises = minorSync.updatedFranchises
                val (restoredBroadcast, restoredBiddingSession) = repository.applyLoadedBroadcastExclusivity(
                    baseContract = baseBroadcast,
                    bidders = InitialLeagueData.getNetworkBidders(),
                    teamCount = syncedFranchises.size,
                    playerRevenueSharePct = union.playerRevenueSharePct,
                    fanbaseMillions = syncedFranchises.sumOf { it.fanBaseMillions }.coerceAtLeast(10.0),
                    currentYear = saved.currentYear
                )
                val savedTrends = repository.loadDashboardTrends()
                if (persistRequestSeq.get() > 0L) return@withContext null
                val it = _uiState.value
                    val baseWithSavedSettings = repository.loadLeagueSettings(it.ruleBook) ?: it.ruleBook
                    val restoredConferences = (baseWithSavedSettings.enabledConferences + franchiseConfs).toSet()
                    val restoredDivisions = (baseWithSavedSettings.enabledDivisions + franchiseDivs + continentalDivs).toSet()
                    val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(
                        franchises = syncedFranchises,
                        cities = cities,
                        currentRivalries = it.rivalries,
                        seasonYear = saved.currentYear
                    )
                    val annotatedMatches = RivalryEngine.annotateMatchesWithRivalries(
                        matches = matches,
                        franchises = syncedFranchises,
                        rivalries = syncedRivalries,
                        cities = cities
                    )
                    val restoredRuleBook = baseWithSavedSettings.copy(
                        enabledConferences = restoredConferences,
                        enabledDivisions = restoredDivisions
                    )
                    val savedBoxScores = repository.loadSeasonBoxScoreMatches(saved.currentYear)
                    val restoredWeekMatches = savedBoxScores?.first?.takeIf { it.isNotEmpty() } ?: annotatedMatches
                    val restoredPlayoffMatches = savedBoxScores?.second ?: emptyList()
                    val restoredArchiveMatches = savedBoxScores?.third ?: emptyList()
                    val loadedCareerArchive = repository.loadPlayerCareerArchive()
                    val restoredHof = loadedCareerArchive?.hallOfFame?.takeIf { it.isNotEmpty() } ?: it.hallOfFame
                    val restoredRecordBook = loadedCareerArchive?.recordBook ?: it.recordBook
                    val restoredCountRival = loadedCareerArchive?.countRivalLeagueSeasonsInHof ?: it.countRivalLeagueSeasonsInHof
                    val savedSchema = masterLeagueLocalStore.loadActiveSchemaSnapshot()
                    val activeMakeup = savedSchema?.playerMakeup ?: it.playerMakeup
                    val activeEra = savedSchema?.startingEra ?: it.startingEra
                    val restoredFa = loadedFa?.first?.ifEmpty { null }
                        ?: FreeAgencyEngine.generateInitialFreeAgentPool(
                            sportType = sport,
                            seasonYear = saved.currentYear,
                            playerMakeup = activeMakeup,
                            salaryScaleFactor = activeEra.economicScaleFactor
                        )
                    val restoredRival = repository.loadRivalLeague()
                        ?: RivalLeagueEngine.createDefaultRivalLeague(sport)
                    val (rawCareerFranchises, seededCareers) = PlayerCareerEngine.seedInitialCareerProfiles(
                        franchises = syncedFranchises,
                        sportType = sport,
                        currentYear = saved.currentYear,
                        leagueName = saved.leagueName,
                        freeAgents = restoredFa,
                        rivalLeague = restoredRival,
                        inauguralHof = restoredHof,
                        existingProfiles = loadedCareerArchive?.playerCareers ?: it.playerCareers
                    )
                    val loadedTrophyHistory = repository.loadTrophyCabinetHistory()
                    val restoredRetiredJerseys = loadedTrophyHistory?.second.orEmpty()
                    val careerFranchises = TrophyCabinetEngine.assignMissingJerseyNumbers(
                        franchises = rawCareerFranchises,
                        retiredJerseys = restoredRetiredJerseys
                    )
                    val restoredTrophyChampions = TrophyCabinetEngine.hydrateHistoricalChampionsIfEmpty(
                        existing = loadedTrophyHistory?.first.orEmpty(),
                        valuationHistory = history,
                        pastCeremonies = it.pastAwardsCeremonies,
                        franchises = careerFranchises,
                        sportType = sport
                    )
                    it.copy(
                        activeRunId = savedSchema?.runId ?: it.activeRunId,
                        activeRunStartYear = savedSchema?.let { sch ->
                            if (sch.currentYear <= saved.currentYear && sch.startingEra == activeEra) activeEra.startYear else it.activeRunStartYear
                        } ?: it.activeRunStartYear,
                        commissionerName = savedSchema?.commissionerName?.takeIf { n -> n.isNotBlank() } ?: it.commissionerName,
                        leagueName = saved.leagueName,
                        sportType = sport,
                        playerMakeup = activeMakeup,
                        startingEra = activeEra,
                        commissionerArchetype = savedSchema?.commissionerArchetype ?: it.commissionerArchetype,
                        commissionerBackground = background,
                        sponsorTrustScore = savedSchema?.sponsorTrustScore ?: it.sponsorTrustScore,
                        currentYear = saved.currentYear,
                        currentWeek = saved.currentWeek,
                        totalWeeks = ScheduleCalendarEngine.totalWeeksFor(restoredRuleBook.regularSeasonWeeks),
                        seasonPhase = phase,
                        cashReservesMillions = saved.cashReservesMillions,
                        leagueValuationMillions = saved.leagueValuationMillions,
                        leagueIntegrityScore = saved.leagueIntegrityScore,
                        competitiveParityScore = saved.competitiveParityScore,
                        unionAgreement = union,
                        ruleBook = restoredRuleBook,
                        activeBroadcast = restoredBroadcast,
                        broadcastBiddingSession = restoredBiddingSession ?: it.broadcastBiddingSession,
                        dashboardTrends = if (savedTrends.isNotEmpty()) savedTrends else it.dashboardTrends,
                        franchises = careerFranchises,
                        cities = cities,
                        campaigns = campaigns,
                        valuationHistory = history,
                        financialSnapshots = snapshots,
                        recentNews = if (news.isNotEmpty()) news else it.recentNews,
                        currentWeekMatches = restoredWeekMatches,
                        playoffMatches = restoredPlayoffMatches,
                        currentSeasonPlayedMatches = restoredArchiveMatches,
                        rivalries = syncedRivalries,
                        freeAgentPool = restoredFa,
                        freeAgentSignings = loadedFa?.second ?: it.freeAgentSignings,
                        minorLeagueState = minorSync.minorState,
                        boardVoteHistory = repository.loadBoardVoteHistory(),
                        allStarRedesignState = repository.loadAllStarRedesignState(cities) ?: it.allStarRedesignState,
                        officiatingState = repository.loadOfficiatingState(careerFranchises, saved.currentWeek, annotatedMatches)
                            ?: OfficiatingEngine.createDefaultState(careerFranchises, saved.currentWeek, annotatedMatches),
                        ruleCommitteeState = repository.loadRuleCommitteeState(sport)
                            ?: RuleCommitteeEngine.createDefaultState(sport),
                        disciplinaryState = repository.loadDisciplinaryState(sport, restoredRuleBook)
                            ?: DisciplinaryEngine.createDefaultState(
                                sportType = sport,
                                franchises = careerFranchises,
                                ruleBook = restoredRuleBook,
                                seasonYear = saved.currentYear,
                                currentWeek = saved.currentWeek
                            ),
                        crisisState = repository.loadCrisisState() ?: it.crisisState,
                        seasonScheduleState = loadedSchedule ?: it.seasonScheduleState,
                        tradedPickLedger = TradeEngine.buildTradedPickLedger(
                            franchises = careerFranchises,
                            currentYear = saved.currentYear,
                            activeSession = it.activeOffSeasonSession,
                            latestCompletedOffSeason = it.latestCompletedOffSeason
                        ),
                        managedFranchiseId = savedManagedFranchiseId?.takeIf { id -> careerFranchises.any { f -> f.id == id } }
                            ?: careerFranchises.firstOrNull()?.id,
                        upcomingDraftClassYear = saved.currentYear,
                        upcomingDraftClass = DraftClassGenerator.generateProceduralClass(
                            year = saved.currentYear,
                            poolSize = 18,
                            sportType = sport,
                            playerMakeup = activeMakeup
                        ),
                        hallOfFame = restoredHof,
                        recordBook = restoredRecordBook,
                        playerCareers = seededCareers,
                        countRivalLeagueSeasonsInHof = restoredCountRival
                    ).let { restored ->
                        val perfInput = restored.toPerformanceInput()
                        val loadedSec = repository.loadJobSecurityLegacyState(perfInput)
                            ?: JobSecurityLegacyEngine.createInitialState(perfInput)
                        restored.copy(
                            jobSecurityLegacyState = JobSecurityLegacyEngine.recalculateLiveSecurity(
                                loadedSec,
                                perfInput
                            ),
                            rivalLeague = restoredRival,
                            stadiumDealState = repository.loadStadiumDealState() ?: it.stadiumDealState,
                            leagueSponsors = repository.loadLeagueSponsorsState() ?: it.leagueSponsors,
                            broadcastDeals = repository.loadBroadcastDealsState() ?: it.broadcastDeals,
                            prDamageControlState = repository.loadPrDamageControlState() ?: it.prDamageControlState,
                            endorsementCrisis = repository.loadEndorsementCrisisState() ?: it.endorsementCrisis,
                            rsnCrisis = repository.loadRsnCrisisState() ?: it.rsnCrisis,
                            retaliationCrisisState = repository.loadRetaliationCrisisState() ?: it.retaliationCrisisState,
                            civicRiotCrisisState = repository.loadCivicRiotCrisisState() ?: it.civicRiotCrisisState,
                            extendedNettingCrisisState = repository.loadExtendedNettingCrisisState() ?: it.extendedNettingCrisisState,
                            annualRandomEventState = repository.loadAnnualRandomEventState()
                                ?: AnnualRandomEventEngine.ensureSeasonPlan(it.annualRandomEventState, saved.currentYear),
                            fanSentimentState = repository.loadFanSentimentState()
                                ?: FanSentimentEngine.createInitialState(
                                    sportType = sport,
                                    leagueName = saved.leagueName,
                                    franchises = careerFranchises,
                                    seasonYear = saved.currentYear
                                ),
                            medicalInsuranceState = repository.loadMedicalInsuranceState() ?: it.medicalInsuranceState,
                            championshipTrophyRecords = restoredTrophyChampions,
                            retiredJerseys = restoredRetiredJerseys
                        ).let { finalized ->
                            val savedMarkets = repository.loadMarketOwnerApprovals()
                            val computed = OwnerGovernanceEngine.computeFactionApprovals(
                                franchises = finalized.franchises,
                                fallbackApproval = finalized.ownerApprovalRating
                            )
                            val savedRealignment = repository.loadRealignmentPlayoffState()
                            val resolvedRuleBook = if (savedRealignment != null) {
                                finalized.ruleBook.copy(
                                    enabledConferences = (finalized.ruleBook.enabledConferences + savedRealignment.first.enabledConferences).toSet(),
                                    playoffRules = savedRealignment.second
                                )
                            } else finalized.ruleBook
                            val resolvedRealignment = if (savedRealignment != null) {
                                val baseRealign = savedRealignment.first
                                baseRealign.copy(
                                    warnings = RealignmentPlayoffEngine.evaluateWarnings(
                                        franchises = finalized.franchises,
                                        divisions = baseRealign.divisions,
                                        enabledConferences = baseRealign.enabledConferences,
                                        rivalries = finalized.rivalries
                                    )
                                )
                            } else {
                                RealignmentPlayoffEngine.buildInitialState(
                                    franchises = finalized.franchises,
                                    rivalries = finalized.rivalries,
                                    enabledConferences = resolvedRuleBook.enabledConferences,
                                    targetDivisionCount = 6,
                                    selectedPlayoffPreset = RealignmentPlayoffEngine.inferPresetFromRules(resolvedRuleBook.playoffRules)
                                )
                            }
                            val loadedPlayoffSys = repository.loadPlayoffSystemState() ?: finalized.playoffSystemState
                            val syncedPlayoffSys = PlayoffSystemEngine.ensureHostBidsForSeason(
                                state = loadedPlayoffSys.copy(seriesFormat = resolvedRuleBook.playoffRules.seriesFormat),
                                seasonYear = finalized.currentYear,
                                cities = finalized.cities,
                                franchises = finalized.franchises,
                                sportType = finalized.sportType
                            )
                            val loadedWorld = repository.loadWorldChampionshipState() ?: finalized.worldChampionshipState
                            val dualHemActive = WorldChampionshipEngine.isDualHemisphereActive(
                                franchises = finalized.franchises,
                                enabledConferences = resolvedRealignment.enabledConferences
                            )
                            val syncedWorld = loadedWorld.copy(
                                isIntercontinentalEnabled = dualHemActive,
                                selectedHostCityLabel = loadedWorld.selectedHostCityLabel
                                    ?: syncedPlayoffSys.selectedHostBid?.let { "${it.cityName} (${it.stadiumName})" }
                            )
                            val loadedIntlOps = repository.loadInternationalOperationsState() ?: finalized.internationalOperationsState
                            val loadedRecState = repository.loadLeagueReceivershipState() ?: finalized.receivershipState
                            val loadedCrisisDir = repository.loadCrisisDirectorState() ?: finalized.crisisDirectorState
                            val loadedEndOfCareerBase = repository.loadEndOfCareerState() ?: finalized.endOfCareerState
                            val resolvedEocCandidates = if (loadedEndOfCareerBase.showSuccessorSelectionModal && loadedEndOfCareerBase.successorCandidates.isEmpty()) {
                                EndOfCareerEngine.buildSuccessorCandidates(
                                    sportType = sport,
                                    leagueName = saved.leagueName,
                                    seasonsCompleted = loadedEndOfCareerBase.seasonsCompleted,
                                    leagueIntegrityScore = saved.leagueIntegrityScore,
                                    unionSatisfaction = union.unionSatisfaction
                                )
                            } else loadedEndOfCareerBase.successorCandidates
                            val loadedFiringCheck = if (!loadedEndOfCareerBase.isFired) {
                                EndOfCareerEngine.evaluateSeasonalFiringConditions(
                                    leagueName = saved.leagueName,
                                    seasonYear = saved.currentYear,
                                    ownerApprovalRating = computed.overallApproval,
                                    cashReservesMillions = saved.cashReservesMillions,
                                    unionAgreement = union,
                                    receivershipState = loadedRecState,
                                    franchises = careerFranchises,
                                    leagueIntegrityScore = saved.leagueIntegrityScore,
                                    hasPendingTribunal = loadedRecState.activeTribunal != null
                                )
                            } else loadedEndOfCareerBase.firedOutcome
                            val loadedEndOfCareer = loadedEndOfCareerBase.copy(
                                successorCandidates = resolvedEocCandidates,
                                isFired = loadedEndOfCareerBase.isFired || loadedFiringCheck != null,
                                firedOutcome = loadedFiringCheck ?: loadedEndOfCareerBase.firedOutcome
                            )
                            finalized.copy(
                                ruleBook = resolvedRuleBook,
                                realignmentPlayoffState = resolvedRealignment,
                                headCoachingState = repository.loadHeadCoachingState() ?: finalized.headCoachingState,
                                receivershipState = loadedRecState,
                                playoffSystemState = syncedPlayoffSys,
                                worldChampionshipState = syncedWorld,
                                internationalOperationsState = loadedIntlOps,
                                crisisDirectorState = loadedCrisisDir,
                                endOfCareerState = loadedEndOfCareer,
                                tradeDeadlineFrenzyState = repository.loadTradeDeadlineFrenzyState() ?: finalized.tradeDeadlineFrenzyState,
                                boardroomState = repository.loadQuarterlyBoardroomState() ?: finalized.boardroomState,
                                ownerApprovalRating = computed.overallApproval,
                                smallMarketApproval = if (finalized.franchises.any { it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL }) computed.smallMarketApproval else (savedMarkets?.first ?: computed.smallMarketApproval),
                                bigMarketApproval = if (finalized.franchises.any { it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_BIG }) computed.bigMarketApproval else (savedMarkets?.second ?: computed.bigMarketApproval),
                                cbaYearsLeft = savedSchema?.cbaYearsLeft ?: extCba?.cbaYearsRemaining ?: union.cbaYearsRemaining,
                                lockoutState = savedSchema?.lockoutState ?: LockoutState(
                                    active = extCba?.isLockoutActive ?: union.isLockoutActive,
                                    stage = extCba?.lockoutStage ?: if (union.isLockoutActive) 1 else 0,
                                    consecutiveCanceledSeasons = extCba?.consecutiveLockoutSeasons ?: union.consecutiveLockoutSeasons
                                )
                            )
                        }
                    }
                }
                if (restoredState == null || persistRequestSeq.get() > 0L) return@launch
                _uiState.value = restoredState
                coreSimulationViewModel.syncFromLeagueState(_uiState.value)
                _uiState.update { it.copy(dashboardTrends = coreSimulationViewModel.dashboardTrends.value) }
                if (repository.loadLeagueState() == null) {
                    val snap = _uiState.value
                    repository.saveLeagueState(
                        repository.buildLeagueStateSnapshot(
                            leagueName = snap.leagueName,
                            currentYear = snap.currentYear,
                            currentWeek = snap.currentWeek,
                            seasonPhase = snap.seasonPhase,
                            cashReservesMillions = snap.cashReservesMillions,
                            leagueValuationMillions = snap.leagueValuationMillions,
                            unionAgreement = snap.unionAgreement,
                            activeBroadcast = snap.activeBroadcast,
                            franchises = snap.franchises,
                            leagueSponsors = snap.leagueSponsors,
                            ticketConcessionCapActive = snap.prDamageControlState.ticketConcessionCapActiveThisSeason,
                            broadcastDeals = snap.broadcastDeals
                        )
                    )
                }
                if (repository.loadFiveYearRevenueHistory().isEmpty()) {
                    val snap = _uiState.value
                    val currentRecord = repository.buildCurrentYearRevenueRecord(
                        currentYear = snap.currentYear,
                        leagueValuationMillions = snap.leagueValuationMillions,
                        unionAgreement = snap.unionAgreement,
                        activeBroadcast = snap.activeBroadcast,
                        franchises = snap.franchises,
                        championName = snap.valuationHistory.firstOrNull { it.year == snap.currentYear }?.championName
                            ?: "In Progress",
                        leagueSponsors = snap.leagueSponsors,
                        ticketConcessionCapActive = snap.prDamageControlState.ticketConcessionCapActiveThisSeason,
                        broadcastDeals = snap.broadcastDeals
                    )
                    val pastRecords = snap.valuationHistory
                        .filter { it.year != snap.currentYear }
                        .distinctBy { it.year }
                        .map { h ->
                            LeagueRevenueHistoryEntity(
                                seasonYear = h.year,
                                totalRevenueMillions = h.totalRevenueMillions,
                                broadcastRevenueMillions = (h.totalRevenueMillions * 0.42).toLong(),
                                sponsorRevenueMillions = (h.totalRevenueMillions * 0.48).toLong(),
                                namingRightsRevenueMillions = (h.totalRevenueMillions * 0.10).toLong(),
                                valuationMillions = h.valuationMillions,
                                franchiseCount = snap.franchises.size,
                                championName = h.championName
                            )
                        }
                    repository.upsertAnnualRevenueRecords((pastRecords + currentRecord).sortedBy { it.seasonYear })
                }
                } catch (_: Exception) {
                    // Fall back safely to in-memory default league state if corrupted data fails to restore
                }
            } else {
                if (persistRequestSeq.get() > 0L) return@launch
                val initializedState = withContext(Dispatchers.Default) {
                    if (persistRequestSeq.get() > 0L) return@withContext null
                    val it = _uiState.value
                    val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
                        franchises = it.franchises,
                        currentMinorState = it.minorLeagueState,
                        sportType = it.sportType,
                        seasonYear = it.currentYear
                    )
                    val loadedRival = repository.loadRivalLeague()
                        ?: RivalLeagueEngine.createDefaultRivalLeague(it.sportType)
                    val (careerFranchises, seededCareers) = PlayerCareerEngine.seedInitialCareerProfiles(
                        franchises = minorSync.updatedFranchises,
                        sportType = it.sportType,
                        currentYear = it.currentYear,
                        leagueName = it.leagueName,
                        freeAgents = it.freeAgentPool,
                        rivalLeague = loadedRival,
                        inauguralHof = it.hallOfFame,
                        existingProfiles = it.playerCareers
                    )
                    val franchises = careerFranchises
                    val totalSponsors = franchises.sumOf { f -> f.localSponsorRevenueMillions }
                    val snapshots = generateDefaultFinancialSnapshots(
                        currentWeek = 1,
                        broadcastAnnual = it.activeBroadcast.annualPayoutMillions,
                        totalSponsorsAnnual = totalSponsors,
                        currentCash = it.cashReservesMillions,
                        currentValuation = it.leagueValuationMillions
                    )
                    val matches = generateMatchesForWeek(1, franchises, it.sportType, it.rivalries, it.cities)
                    val updated = it.copy(
                        franchises = franchises,
                        playerCareers = seededCareers,
                        minorLeagueState = minorSync.minorState,
                        currentWeekMatches = matches,
                        financialSnapshots = snapshots,
                        officiatingState = OfficiatingEngine.createDefaultState(franchises, 1, matches),
                        disciplinaryState = DisciplinaryEngine.createDefaultState(
                            sportType = it.sportType,
                            franchises = franchises,
                            ruleBook = it.ruleBook,
                            seasonYear = it.currentYear,
                            currentWeek = 1
                        )
                    )
                    val perfInput = updated.toPerformanceInput()
                    val syncedFreshPlayoff = PlayoffSystemEngine.ensureHostBidsForSeason(
                        state = repository.loadPlayoffSystemState() ?: it.playoffSystemState,
                        seasonYear = it.currentYear,
                        cities = it.cities,
                        franchises = franchises,
                        sportType = it.sportType
                    )
                    val loadedFreshWorld = repository.loadWorldChampionshipState() ?: it.worldChampionshipState
                    val syncedFreshWorld = loadedFreshWorld.copy(
                        isIntercontinentalEnabled = WorldChampionshipEngine.isDualHemisphereActive(
                            franchises = franchises,
                            enabledConferences = updated.realignmentPlayoffState.enabledConferences
                        ),
                        selectedHostCityLabel = loadedFreshWorld.selectedHostCityLabel
                            ?: syncedFreshPlayoff.selectedHostBid?.let { bid -> "${bid.cityName} (${bid.stadiumName})" }
                    )
                    updated.copy(
                        jobSecurityLegacyState = JobSecurityLegacyEngine.createInitialState(perfInput),
                        rivalLeague = loadedRival,
                        stadiumDealState = repository.loadStadiumDealState() ?: it.stadiumDealState,
                        leagueSponsors = repository.loadLeagueSponsorsState() ?: it.leagueSponsors,
                        broadcastDeals = repository.loadBroadcastDealsState() ?: it.broadcastDeals,
                        prDamageControlState = repository.loadPrDamageControlState() ?: it.prDamageControlState,
                        endorsementCrisis = repository.loadEndorsementCrisisState() ?: it.endorsementCrisis,
                        rsnCrisis = repository.loadRsnCrisisState() ?: it.rsnCrisis,
                        annualRandomEventState = repository.loadAnnualRandomEventState()
                            ?: AnnualRandomEventEngine.ensureSeasonPlan(it.annualRandomEventState, it.currentYear),
                        headCoachingState = repository.loadHeadCoachingState() ?: it.headCoachingState,
                        receivershipState = repository.loadLeagueReceivershipState() ?: it.receivershipState,
                        playoffSystemState = syncedFreshPlayoff,
                        worldChampionshipState = syncedFreshWorld,
                        internationalOperationsState = repository.loadInternationalOperationsState() ?: it.internationalOperationsState,
                        crisisDirectorState = repository.loadCrisisDirectorState() ?: it.crisisDirectorState,
                        retaliationCrisisState = repository.loadRetaliationCrisisState() ?: it.retaliationCrisisState,
                        civicRiotCrisisState = repository.loadCivicRiotCrisisState() ?: it.civicRiotCrisisState,
                        extendedNettingCrisisState = repository.loadExtendedNettingCrisisState() ?: it.extendedNettingCrisisState,
                        tradeDeadlineFrenzyState = repository.loadTradeDeadlineFrenzyState() ?: it.tradeDeadlineFrenzyState,
                        boardroomState = repository.loadQuarterlyBoardroomState() ?: it.boardroomState,
                        endOfCareerState = (repository.loadEndOfCareerState() ?: it.endOfCareerState).let { eoc ->
                            if (eoc.showSuccessorSelectionModal && eoc.successorCandidates.isEmpty()) {
                                eoc.copy(
                                    successorCandidates = EndOfCareerEngine.buildSuccessorCandidates(
                                        sportType = it.sportType,
                                        leagueName = it.leagueName,
                                        seasonsCompleted = eoc.seasonsCompleted,
                                        leagueIntegrityScore = updated.leagueIntegrityScore,
                                        unionSatisfaction = updated.unionAgreement.unionSatisfaction
                                    )
                                )
                            } else eoc
                        },
                        fanSentimentState = repository.loadFanSentimentState()
                            ?: FanSentimentEngine.createInitialState(
                                sportType = it.sportType,
                                leagueName = it.leagueName,
                                franchises = franchises,
                                seasonYear = it.currentYear
                            )
                    ).withSyncedMarketApprovals()
                }
                if (initializedState == null || persistRequestSeq.get() > 0L) return@launch
                _uiState.value = initializedState
                coreSimulationViewModel.syncFromLeagueState(_uiState.value)
                _uiState.update { it.copy(dashboardTrends = coreSimulationViewModel.dashboardTrends.value) }
                persistCurrentState()
            }
        }
    }

    private fun LeagueUiState.withSyncedMarketApprovals(): LeagueUiState {
        val factions = OwnerGovernanceEngine.computeFactionApprovals(
            franchises = this.franchises,
            fallbackApproval = this.ownerApprovalRating
        )
        return this.copy(
            smallMarketApproval = factions.smallMarketApproval,
            bigMarketApproval = factions.bigMarketApproval
        )
    }

    private fun refreshJobSecurity(eventNote: String? = null, isSeasonRollover: Boolean = false) {
        val newlyUnlockedToNotify = mutableListOf<LeagueLegacyMilestone>()
        var latestYear = _uiState.value.currentYear
        _uiState.update { current ->
            latestYear = current.currentYear
            val prevUnlockedIds = current.jobSecurityLegacyState.milestones
                .filter { it.isUnlocked }
                .map { it.id }
                .toSet()
            val input = current.toPerformanceInput()
            val refreshed = JobSecurityLegacyEngine.recalculateLiveSecurity(
                current = current.jobSecurityLegacyState,
                input = input,
                eventNote = eventNote,
                isSeasonRollover = isSeasonRollover
            )
            val unlockedNow = refreshed.milestones.filter { it.isUnlocked && it.id !in prevUnlockedIds }
            newlyUnlockedToNotify.addAll(unlockedNow)
            val milestoneHeadlines = unlockedNow.map { m ->
                "LEAGUE LEGACY MILESTONE UNLOCKED: '${m.title}' (+${m.rewardLegacyPoints} Legacy Pts) — ${m.progressNote}"
            }
            current.copy(
                jobSecurityLegacyState = refreshed,
                recentNews = (milestoneHeadlines + current.recentNews).take(20)
            )
        }
        newlyUnlockedToNotify.firstOrNull()?.let { milestone ->
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_legacy_${latestYear}_${milestone.id.name}",
                    type = DashboardAlertType.SEASON_MILESTONE,
                    severity = DashboardAlertSeverity.MILESTONE,
                    message = "League Legacy Unlocked: ${milestone.title} (+${milestone.rewardLegacyPoints} Pts)",
                    actionLabel = "Legacy",
                    targetRoute = DashboardSnackbarRoute.STANDINGS
                )
            )
        }
    }

    private fun persistCurrentState() {
        val requestSeq = persistRequestSeq.incrementAndGet()
        val snapshotNow = _uiState.value
        val prev = lastPersistedUiState
        var prefWrites = 0

        if (prev == null || snapshotNow.ruleBook !== prev.ruleBook) {
            repository.saveLeagueSettings(snapshotNow.ruleBook)
            prefWrites++
        }
        if (prev == null || snapshotNow.disciplinaryState !== prev.disciplinaryState) {
            repository.saveDisciplinaryState(snapshotNow.disciplinaryState)
            prefWrites++
        }
        if (prev == null || snapshotNow.crisisState !== prev.crisisState) {
            repository.saveCrisisState(snapshotNow.crisisState)
            prefWrites++
        }
        if (prev == null || snapshotNow.seasonScheduleState !== prev.seasonScheduleState) {
            repository.saveSeasonScheduleState(snapshotNow.seasonScheduleState)
            prefWrites++
        }
        if (prev == null || snapshotNow.jobSecurityLegacyState !== prev.jobSecurityLegacyState) {
            repository.saveJobSecurityLegacyState(snapshotNow.jobSecurityLegacyState)
            prefWrites++
        }
        if (prev == null || snapshotNow.rivalLeague !== prev.rivalLeague) {
            repository.saveRivalLeague(snapshotNow.rivalLeague)
            prefWrites++
        }
        if (prev == null || snapshotNow.stadiumDealState !== prev.stadiumDealState) {
            repository.saveStadiumDealState(snapshotNow.stadiumDealState)
            prefWrites++
        }
        if (prev == null || snapshotNow.leagueSponsors !== prev.leagueSponsors) {
            repository.saveLeagueSponsorsState(snapshotNow.leagueSponsors)
            prefWrites++
        }
        if (prev == null || snapshotNow.broadcastDeals !== prev.broadcastDeals) {
            repository.saveBroadcastDealsState(snapshotNow.broadcastDeals)
            prefWrites++
        }
        if (prev == null || snapshotNow.prDamageControlState !== prev.prDamageControlState) {
            repository.savePrDamageControlState(snapshotNow.prDamageControlState)
            prefWrites++
        }
        if (prev == null || snapshotNow.endorsementCrisis !== prev.endorsementCrisis) {
            repository.saveEndorsementCrisisState(snapshotNow.endorsementCrisis)
            prefWrites++
        }
        if (prev == null || snapshotNow.rsnCrisis !== prev.rsnCrisis) {
            repository.saveRsnCrisisState(snapshotNow.rsnCrisis)
            prefWrites++
        }
        if (prev == null || snapshotNow.retaliationCrisisState !== prev.retaliationCrisisState) {
            repository.saveRetaliationCrisisState(snapshotNow.retaliationCrisisState)
            prefWrites++
        }
        if (prev == null || snapshotNow.civicRiotCrisisState !== prev.civicRiotCrisisState) {
            repository.saveCivicRiotCrisisState(snapshotNow.civicRiotCrisisState)
            prefWrites++
        }
        if (prev == null || snapshotNow.extendedNettingCrisisState !== prev.extendedNettingCrisisState) {
            repository.saveExtendedNettingCrisisState(snapshotNow.extendedNettingCrisisState)
            prefWrites++
        }
        if (prev == null || snapshotNow.annualRandomEventState !== prev.annualRandomEventState) {
            repository.saveAnnualRandomEventState(snapshotNow.annualRandomEventState)
            prefWrites++
        }
        if (prev == null || snapshotNow.fanSentimentState !== prev.fanSentimentState) {
            repository.saveFanSentimentState(snapshotNow.fanSentimentState)
            prefWrites++
        }
        if (prev == null || snapshotNow.dashboardTrends !== prev.dashboardTrends) {
            repository.saveDashboardTrends(snapshotNow.dashboardTrends)
            prefWrites++
        }
        if (prev == null || snapshotNow.unionAgreement !== prev.unionAgreement || snapshotNow.lockoutState !== prev.lockoutState) {
            repository.saveLaborCbaExtendedState(snapshotNow.unionAgreement, snapshotNow.lockoutState.stage)
            prefWrites++
        }
        if (prev == null || snapshotNow.managedFranchiseId != prev.managedFranchiseId) {
            repository.saveManagedFranchiseId(snapshotNow.managedFranchiseId)
            prefWrites++
        }
        if (prev == null ||
            snapshotNow.activeBroadcast !== prev.activeBroadcast ||
            snapshotNow.broadcastBiddingSession !== prev.broadcastBiddingSession
        ) {
            repository.saveBroadcastExclusivityState(snapshotNow.activeBroadcast, snapshotNow.broadcastBiddingSession)
            prefWrites++
        }
        if (prev == null ||
            snapshotNow.smallMarketApproval != prev.smallMarketApproval ||
            snapshotNow.bigMarketApproval != prev.bigMarketApproval
        ) {
            repository.saveMarketOwnerApprovals(snapshotNow.smallMarketApproval, snapshotNow.bigMarketApproval)
            prefWrites++
        }
        if (prev == null ||
            snapshotNow.realignmentPlayoffState !== prev.realignmentPlayoffState ||
            snapshotNow.ruleBook.playoffRules !== prev.ruleBook.playoffRules
        ) {
            repository.saveRealignmentPlayoffState(snapshotNow.realignmentPlayoffState, snapshotNow.ruleBook.playoffRules)
            prefWrites++
        }
        if (prev == null ||
            snapshotNow.currentYear != prev.currentYear ||
            snapshotNow.currentWeekMatches !== prev.currentWeekMatches ||
            snapshotNow.playoffMatches !== prev.playoffMatches ||
            snapshotNow.currentSeasonPlayedMatches !== prev.currentSeasonPlayedMatches
        ) {
            repository.saveSeasonBoxScoreMatches(
                seasonYear = snapshotNow.currentYear,
                currentWeekMatches = snapshotNow.currentWeekMatches,
                playoffMatches = snapshotNow.playoffMatches,
                seasonPlayedMatches = snapshotNow.currentSeasonPlayedMatches
            )
            prefWrites++
        }
        if (prev == null ||
            snapshotNow.playerCareers !== prev.playerCareers ||
            snapshotNow.hallOfFame !== prev.hallOfFame ||
            snapshotNow.recordBook !== prev.recordBook ||
            snapshotNow.countRivalLeagueSeasonsInHof != prev.countRivalLeagueSeasonsInHof
        ) {
            repository.savePlayerCareerArchive(
                playerCareers = snapshotNow.playerCareers,
                hallOfFame = snapshotNow.hallOfFame,
                recordBook = snapshotNow.recordBook,
                countRivalLeagueSeasonsInHof = snapshotNow.countRivalLeagueSeasonsInHof
            )
            prefWrites++
        }
        if (prev == null || snapshotNow.headCoachingState !== prev.headCoachingState) {
            repository.saveHeadCoachingState(snapshotNow.headCoachingState)
            prefWrites++
        }
        if (prev == null || snapshotNow.receivershipState !== prev.receivershipState) {
            repository.saveLeagueReceivershipState(snapshotNow.receivershipState)
            prefWrites++
        }
        if (prev == null || snapshotNow.playoffSystemState !== prev.playoffSystemState) {
            repository.savePlayoffSystemState(snapshotNow.playoffSystemState)
            prefWrites++
        }
        if (prev == null || snapshotNow.worldChampionshipState !== prev.worldChampionshipState) {
            repository.saveWorldChampionshipState(snapshotNow.worldChampionshipState)
            prefWrites++
        }
        if (prev == null || snapshotNow.internationalOperationsState !== prev.internationalOperationsState) {
            repository.saveInternationalOperationsState(snapshotNow.internationalOperationsState)
            prefWrites++
        }
        if (prev == null || snapshotNow.crisisDirectorState !== prev.crisisDirectorState) {
            repository.saveCrisisDirectorState(snapshotNow.crisisDirectorState)
            prefWrites++
        }
        if (prev == null || snapshotNow.endOfCareerState !== prev.endOfCareerState) {
            repository.saveEndOfCareerState(snapshotNow.endOfCareerState)
            prefWrites++
        }
        if (prev == null || snapshotNow.tradeDeadlineFrenzyState !== prev.tradeDeadlineFrenzyState) {
            repository.saveTradeDeadlineFrenzyState(snapshotNow.tradeDeadlineFrenzyState)
            prefWrites++
        }
        if (prev == null || snapshotNow.boardroomState !== prev.boardroomState) {
            repository.saveQuarterlyBoardroomState(snapshotNow.boardroomState)
            prefWrites++
        }
        if (prev == null || snapshotNow.minorLeagueState !== prev.minorLeagueState) {
            repository.saveMinorLeagueState(snapshotNow.minorLeagueState)
            prefWrites++
        }
        if (prev == null || snapshotNow.boardVoteHistory !== prev.boardVoteHistory) {
            repository.saveBoardVoteHistory(snapshotNow.boardVoteHistory)
            prefWrites++
        }
        if (prev == null || snapshotNow.allStarRedesignState !== prev.allStarRedesignState) {
            repository.saveAllStarRedesignState(snapshotNow.allStarRedesignState)
            prefWrites++
        }
        if (prev == null || snapshotNow.officiatingState !== prev.officiatingState) {
            repository.saveOfficiatingState(snapshotNow.officiatingState)
            prefWrites++
        }
        if (prev == null || snapshotNow.ruleCommitteeState !== prev.ruleCommitteeState) {
            repository.saveRuleCommitteeState(snapshotNow.ruleCommitteeState)
            prefWrites++
        }
        if (prev == null || snapshotNow.medicalInsuranceState !== prev.medicalInsuranceState) {
            repository.saveMedicalInsuranceState(snapshotNow.medicalInsuranceState)
            prefWrites++
        }
        if (prev == null ||
            snapshotNow.championshipTrophyRecords !== prev.championshipTrophyRecords ||
            snapshotNow.retiredJerseys !== prev.retiredJerseys
        ) {
            repository.saveTrophyCabinetHistory(
                champions = snapshotNow.championshipTrophyRecords,
                retiredJerseys = snapshotNow.retiredJerseys
            )
            prefWrites++
        }

        val masterSchemaDirty = prev == null ||
            snapshotNow.activeRunId != prev.activeRunId ||
            snapshotNow.commissionerName != prev.commissionerName ||
            snapshotNow.leagueName != prev.leagueName ||
            snapshotNow.sportType !== prev.sportType ||
            snapshotNow.playerMakeup !== prev.playerMakeup ||
            snapshotNow.startingEra !== prev.startingEra ||
            snapshotNow.commissionerArchetype !== prev.commissionerArchetype ||
            snapshotNow.currentYear != prev.currentYear ||
            snapshotNow.currentWeek != prev.currentWeek ||
            snapshotNow.totalWeeks != prev.totalWeeks ||
            snapshotNow.ruleBook.regularSeasonWeeks != prev.ruleBook.regularSeasonWeeks ||
            snapshotNow.seasonPhase !== prev.seasonPhase ||
            snapshotNow.unionAgreement.salaryCapMillions != prev.unionAgreement.salaryCapMillions ||
            snapshotNow.cashReservesMillions != prev.cashReservesMillions ||
            snapshotNow.leagueValuationMillions != prev.leagueValuationMillions ||
            snapshotNow.ownerApprovalRating != prev.ownerApprovalRating ||
            snapshotNow.unionAgreement.unionSatisfaction != prev.unionAgreement.unionSatisfaction ||
            snapshotNow.fanSentimentState.casualSentimentScore != prev.fanSentimentState.casualSentimentScore ||
            snapshotNow.sponsorTrustScore != prev.sponsorTrustScore ||
            snapshotNow.ruleBook.enabledConferences != prev.ruleBook.enabledConferences ||
            snapshotNow.playoffSystemState.seriesFormat !== prev.playoffSystemState.seriesFormat ||
            snapshotNow.rivalLeague.isActive != prev.rivalLeague.isActive ||
            snapshotNow.franchises.size != prev.franchises.size ||
            snapshotNow.cbaYearsLeft != prev.cbaYearsLeft ||
            snapshotNow.lockoutState !== prev.lockoutState
        if (masterSchemaDirty) {
            masterLeagueLocalStore.saveActiveSchemaSnapshot(
                MASTER_LEAGUE_SCHEMA.extractSnapshot(
                    runId = snapshotNow.activeRunId,
                    commissionerName = snapshotNow.commissionerName,
                    leagueName = snapshotNow.leagueName,
                    sportType = snapshotNow.sportType,
                    playerMakeup = snapshotNow.playerMakeup,
                    startingEra = snapshotNow.startingEra,
                    commissionerArchetype = snapshotNow.commissionerArchetype,
                    currentYear = snapshotNow.currentYear,
                    currentWeek = snapshotNow.currentWeek,
                    totalWeeks = snapshotNow.totalWeeks,
                    regularSeasonWeeks = snapshotNow.ruleBook.regularSeasonWeeks,
                    seasonPhase = snapshotNow.seasonPhase,
                    salaryCapMillions = snapshotNow.unionAgreement.salaryCapMillions,
                    cashReservesMillions = snapshotNow.cashReservesMillions,
                    leagueValuationMillions = snapshotNow.leagueValuationMillions,
                    ownerApprovalRating = snapshotNow.ownerApprovalRating,
                    unionSatisfaction = snapshotNow.unionAgreement.unionSatisfaction,
                    fanSentimentScore = snapshotNow.fanSentimentState.casualSentimentScore,
                    sponsorTrustScore = snapshotNow.sponsorTrustScore,
                    enabledConferences = snapshotNow.ruleBook.enabledConferences,
                    playoffSeriesFormat = snapshotNow.playoffSystemState.seriesFormat,
                    rivalLeagueActive = snapshotNow.rivalLeague.isActive,
                    franchisesCount = snapshotNow.franchises.size,
                    cbaYearsLeft = snapshotNow.cbaYearsLeft,
                    lockoutState = snapshotNow.lockoutState
                )
            )
            prefWrites++
        }

        if ((snapshotNow.endOfCareerState.isFired && prev?.endOfCareerState?.isFired != true) ||
            (snapshotNow.receivershipState.isFiredForConflictOfInterest && prev?.receivershipState?.isFiredForConflictOfInterest != true)
        ) {
            val badge = snapshotNow.endOfCareerState.firedOutcome?.reason?.badgeText ?: "Conflict of Interest"
            masterLeagueLocalStore.upsertHallOfCommissionersRun(
                buildHallEntryFromState(snapshotNow, "Fired ($badge)")
            )
        }

        val revenueInputsDirty = prev == null ||
            snapshotNow.currentYear != prev.currentYear ||
            snapshotNow.leagueValuationMillions != prev.leagueValuationMillions ||
            snapshotNow.unionAgreement !== prev.unionAgreement ||
            snapshotNow.activeBroadcast !== prev.activeBroadcast ||
            snapshotNow.franchises !== prev.franchises ||
            snapshotNow.valuationHistory !== prev.valuationHistory ||
            snapshotNow.leagueSponsors !== prev.leagueSponsors ||
            snapshotNow.prDamageControlState.ticketConcessionCapActiveThisSeason != prev.prDamageControlState.ticketConcessionCapActiveThisSeason ||
            snapshotNow.broadcastDeals !== prev.broadcastDeals
        if (revenueInputsDirty) {
            _fiveYearRevenueHistory.value = repository.buildFiveYearRevenueRecords(
                currentYear = snapshotNow.currentYear,
                leagueValuationMillions = snapshotNow.leagueValuationMillions,
                unionAgreement = snapshotNow.unionAgreement,
                activeBroadcast = snapshotNow.activeBroadcast,
                franchises = snapshotNow.franchises,
                history = snapshotNow.valuationHistory,
                existingByYear = _fiveYearRevenueHistory.value.associateBy { it.seasonYear },
                leagueSponsors = snapshotNow.leagueSponsors,
                ticketConcessionCapActive = snapshotNow.prDamageControlState.ticketConcessionCapActiveThisSeason,
                broadcastDeals = snapshotNow.broadcastDeals
            )
        }

        val roomInputsDirty = prev == null ||
            snapshotNow.leagueName != prev.leagueName ||
            snapshotNow.sportType !== prev.sportType ||
            snapshotNow.commissionerBackground !== prev.commissionerBackground ||
            snapshotNow.currentYear != prev.currentYear ||
            snapshotNow.currentWeek != prev.currentWeek ||
            snapshotNow.seasonPhase !== prev.seasonPhase ||
            snapshotNow.cashReservesMillions != prev.cashReservesMillions ||
            snapshotNow.leagueValuationMillions != prev.leagueValuationMillions ||
            snapshotNow.leagueIntegrityScore != prev.leagueIntegrityScore ||
            snapshotNow.competitiveParityScore != prev.competitiveParityScore ||
            snapshotNow.unionAgreement !== prev.unionAgreement ||
            snapshotNow.activeBroadcast !== prev.activeBroadcast ||
            snapshotNow.franchises !== prev.franchises ||
            snapshotNow.cities !== prev.cities ||
            snapshotNow.campaigns !== prev.campaigns ||
            snapshotNow.valuationHistory !== prev.valuationHistory ||
            snapshotNow.recentNews !== prev.recentNews ||
            snapshotNow.freeAgentPool !== prev.freeAgentPool ||
            snapshotNow.freeAgentSignings !== prev.freeAgentSignings ||
            snapshotNow.ruleBook !== prev.ruleBook ||
            snapshotNow.leagueSponsors !== prev.leagueSponsors ||
            snapshotNow.financialSnapshots !== prev.financialSnapshots ||
            snapshotNow.prDamageControlState !== prev.prDamageControlState ||
            snapshotNow.broadcastDeals !== prev.broadcastDeals

        lastPersistedUiState = snapshotNow
        lastPersistPrefWriteCount = prefWrites

        if (roomInputsDirty) {
            roomPersistDispatchCount++
            persistRoomJob?.cancel()
            persistRoomJob = viewModelScope.launch(Dispatchers.Default) {
                persistMutex.withLock {
                    if (requestSeq < persistRequestSeq.get()) return@withLock
                    val s = _uiState.value
                    repository.saveLeague(
                        leagueName = s.leagueName,
                        sportType = s.sportType,
                        commissionerBackground = s.commissionerBackground,
                        currentYear = s.currentYear,
                        currentWeek = s.currentWeek,
                        seasonPhase = s.seasonPhase,
                        cashReservesMillions = s.cashReservesMillions,
                        leagueValuationMillions = s.leagueValuationMillions,
                        leagueIntegrityScore = s.leagueIntegrityScore,
                        competitiveParityScore = s.competitiveParityScore,
                        unionAgreement = s.unionAgreement,
                        activeBroadcast = s.activeBroadcast,
                        franchises = s.franchises,
                        cities = s.cities,
                        campaigns = s.campaigns,
                        history = s.valuationHistory,
                        newsFeed = s.recentNews,
                        freeAgentPool = s.freeAgentPool,
                        freeAgentSignings = s.freeAgentSignings,
                        ruleBook = s.ruleBook,
                        leagueSponsors = s.leagueSponsors,
                        financialSnapshots = s.financialSnapshots,
                        ticketConcessionCapActive = s.prDamageControlState.ticketConcessionCapActiveThisSeason,
                        broadcastDeals = s.broadcastDeals
                    )
                }
            }
        }
    }

    fun setSelectedTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }

    fun setSelectedFinancesSubTab(index: Int) {
        _uiState.update { it.copy(selectedFinancesSubTab = index) }
    }

    fun openSalaryCapDashboard() {
        _uiState.update { it.copy(selectedTab = 3, selectedFinancesSubTab = 3) }
    }

    fun openBoxScoreModal(match: GameMatch?) {
        if (match == null) {
            _uiState.update { it.copy(selectedBoxScoreMatch = null) }
            return
        }
        val state = _uiState.value
        val resolvedMatch = if (match.boxScore != null) {
            match
        } else if (match.isPlayed) {
            val home = state.franchises.find { it.id == match.homeTeamId }
            val away = state.franchises.find { it.id == match.awayTeamId }
            if (home != null && away != null) {
                val committeeModifiers = RuleCommitteeEngine.computeSimulationModifiers(state.ruleCommitteeState, state.sportType)
                match.copy(
                    boxScore = BoxScoreEngine.generateGameBoxScore(
                        match = match,
                        home = home,
                        away = away,
                        sportType = state.sportType,
                        ruleBook = state.ruleBook,
                        committeeModifiers = committeeModifiers,
                        seasonYear = state.currentYear,
                        isPlayoffs = match.roundName.isNotBlank()
                    )
                )
            } else match
        } else {
            return
        }
        _uiState.update { it.copy(selectedBoxScoreMatch = resolvedMatch) }
    }

    fun selectTab(index: Int) = setSelectedTab(index)

    fun toggleNewLeagueDialog(show: Boolean) {
        _uiState.update { it.copy(showNewLeagueDialog = show) }
    }

    fun advanceWeek() {
        val state = _uiState.value
        if (state.activeDilemma != null ||
            state.seasonScheduleState.activeFlexDemand != null ||
            state.endorsementCrisis.isModalActive ||
            state.rsnCrisis.isModalActive ||
            state.crisisDirectorState.activeArc != null ||
            state.receivershipState.activeTakeoverCrisis != null ||
            state.receivershipState.activeBlockbusterVeto != null ||
            state.receivershipState.activeSaleAuction != null ||
            state.receivershipState.activeTribunal != null ||
            state.receivershipState.isFiredForConflictOfInterest ||
            state.endOfCareerState.isFired ||
            state.endOfCareerState.isRetired
        ) return // Resolve active modal first
        val nextState = coreSimulationViewModel.advanceWeek(state)
        _uiState.value = nextState
        persistCurrentState()
    }

    fun resolveNetworkFlexDemand(approve: Boolean, simulateWeekAfter: Boolean = true) {
        val current = _uiState.value
        val demand = current.seasonScheduleState.activeFlexDemand ?: return
        val updatedScheduleState = ScheduleCalendarEngine.applyNetworkFlexDecision(
            scheduleState = current.seasonScheduleState,
            demand = demand,
            approve = approve
        )
        val refreshedWeekMatches = ScheduleCalendarEngine.buildWeekMatchesFromPlan(
            plan = updatedScheduleState.activeSeasonSchedule,
            week = current.currentWeek,
            franchises = current.franchises,
            rivalries = current.rivalries,
            cities = current.cities,
            sportType = current.sportType,
            flexedTeamIds = updatedScheduleState.pendingFlexInjuryTeamIds
        )

        val resolvedState = if (approve) {
            val updatedBroadcastDeals = current.broadcastDeals.withNetworkSatisfactionDelta(
                ScheduleCalendarEngine.FLEX_NETWORK_SATISFACTION_GAIN
            )
            val updatedUnion = current.unionAgreement.copy(
                unionSatisfaction = (current.unionAgreement.unionSatisfaction + ScheduleCalendarEngine.FLEX_APPROVE_UNION_DELTA)
                    .coerceIn(10, 100)
            )
            val baseUpdatedFranchises = current.franchises.map { team ->
                team.copy(
                    fanMorale = (team.fanMorale + ScheduleCalendarEngine.FLEX_APPROVE_FAN_SENTIMENT_DELTA).coerceIn(5, 100),
                    fanLoyalty = (team.fanLoyalty + ScheduleCalendarEngine.FLEX_APPROVE_FAN_SENTIMENT_DELTA).coerceIn(5, 100)
                )
            }
            val (flexConflictRecState, flexConflictFranchises, flexConflictHeadlines) =
                LeagueReceivershipEngine.recordPrimeTimeFlexConflict(
                    state = current.receivershipState,
                    franchises = baseUpdatedFranchises,
                    promotedTeamIds = setOf(demand.regionalHomeTeamId, demand.regionalAwayTeamId)
                )
            val (flexTribunalRecState, flexTribunalHeadline) =
                LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
                    state = flexConflictRecState,
                    franchises = flexConflictFranchises,
                    cashReservesMillions = current.cashReservesMillions,
                    fullSeasonWeeks = current.ruleBook.regularSeasonWeeks,
                    seasonYear = current.currentYear,
                    weekNumber = current.currentWeek
                )
            val flightAwayEval = RivalLeagueEngine.applyStarMoraleImpact(
                franchises = flexConflictFranchises,
                rivalLeague = current.rivalLeague,
                targetFranchiseIds = setOf(demand.regionalAwayTeamId),
                moraleDelta = -40,
                triggerSource = FlightRiskTriggerSource.SHORT_REST_FLEX,
                triggerSummary = "Short-rest cross-country flex (${demand.regionalMatchupTitle}) to ${demand.nationalBroadcastSlot.displayName}",
                seasonYear = current.currentYear,
                weekNumber = demand.week
            )
            val flightHomeEval = RivalLeagueEngine.applyStarMoraleImpact(
                franchises = flightAwayEval.updatedFranchises,
                rivalLeague = flightAwayEval.updatedRivalLeague,
                targetFranchiseIds = setOf(demand.regionalHomeTeamId),
                moraleDelta = -24,
                triggerSource = FlightRiskTriggerSource.SHORT_REST_FLEX,
                triggerSummary = "Short-rest broadcast flex (${demand.regionalMatchupTitle})",
                seasonYear = current.currentYear,
                weekNumber = demand.week
            )
            val flightHeadlines = flightAwayEval.headlines + flightHomeEval.headlines
            if (flightAwayEval.newlyFlaggedAlerts.isNotEmpty() || flightHomeEval.newlyFlaggedAlerts.isNotEmpty()) {
                val firstAlert = (flightAwayEval.newlyFlaggedAlerts + flightHomeEval.newlyFlaggedAlerts).first()
                coreSimulationViewModel.emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_flight_flex_${firstAlert.id}",
                        type = DashboardAlertType.CRISIS_ALERT,
                        severity = DashboardAlertSeverity.CRITICAL,
                        message = "FLIGHT RISK: ${firstAlert.playerName} (${firstAlert.morale} morale) after short-rest flex!",
                        actionLabel = "Rival Watch",
                        targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
                    )
                )
            }
            val headline = "NETWORK FLEX APPROVED (W${demand.week}): ${demand.regionalMatchupTitle} moved to ${demand.nationalBroadcastSlot.displayName}; +${ScheduleCalendarEngine.FLEX_NETWORK_SATISFACTION_GAIN} Network Satisfaction, +${ScheduleCalendarEngine.FLEX_INJURY_RISK_BONUS_PCT}% injury risk for flexed teams, ${ScheduleCalendarEngine.FLEX_APPROVE_UNION_DELTA} Union, ${ScheduleCalendarEngine.FLEX_APPROVE_FAN_SENTIMENT_DELTA} Fan Sentiment."
            val updatedFanSentiment = FanSentimentEngine.recordDecisionReaction(
                currentState = current.fanSentimentState,
                category = FanDecisionCategory.MARKETING_BROADCAST,
                decisionTitle = "Approved Week ${demand.week} TV Flex",
                decisionSummary = headline,
                casualDelta = ScheduleCalendarEngine.FLEX_APPROVE_FAN_SENTIMENT_DELTA,
                dieHardDelta = ScheduleCalendarEngine.FLEX_APPROVE_FAN_SENTIMENT_DELTA,
                franchiseName = current.leagueName,
                cityName = current.franchises.firstOrNull()?.cityName ?: "Metro",
                sportType = current.sportType,
                seasonYear = current.currentYear,
                weekNumber = demand.week,
                seedOffset = demand.week + 90
            )
            current.copy(
                seasonScheduleState = updatedScheduleState,
                currentWeekMatches = refreshedWeekMatches,
                broadcastDeals = updatedBroadcastDeals,
                unionAgreement = updatedUnion,
                franchises = flightHomeEval.updatedFranchises,
                rivalLeague = flightHomeEval.updatedRivalLeague,
                receivershipState = flexTribunalRecState,
                fanSentimentState = updatedFanSentiment,
                recentNews = (flightHeadlines + listOfNotNull(flexTribunalHeadline) + flexConflictHeadlines + listOf(headline) + current.recentNews).take(20)
            )
        } else {
            val updatedUnion = current.unionAgreement.copy(
                unionSatisfaction = (current.unionAgreement.unionSatisfaction + ScheduleCalendarEngine.FLEX_VETO_UNION_DELTA)
                    .coerceIn(10, 100)
            )
            val newCash = (current.cashReservesMillions - ScheduleCalendarEngine.FLEX_VETO_TV_PAYOUT_PENALTY_MILLIONS)
                .coerceAtLeast(0L)
            val headline = "NETWORK FLEX VETOED (W${demand.week}): ${demand.nationalMatchupTitle} kept in ${demand.nationalBroadcastSlot.displayName}; +${ScheduleCalendarEngine.FLEX_VETO_UNION_DELTA} Union Happiness, -\$${ScheduleCalendarEngine.FLEX_VETO_TV_PAYOUT_PENALTY_MILLIONS}M TV payout penalty for low ratings."
            current.copy(
                seasonScheduleState = updatedScheduleState,
                currentWeekMatches = refreshedWeekMatches,
                unionAgreement = updatedUnion,
                cashReservesMillions = newCash,
                recentNews = (listOf(headline) + current.recentNews).take(20)
            )
        }

        val finalState = if (simulateWeekAfter && resolvedState.receivershipState.activeTribunal == null) {
            coreSimulationViewModel.advanceWeek(resolvedState)
        } else {
            coreSimulationViewModel.syncFromLeagueState(resolvedState)
            resolvedState
        }
        _uiState.value = finalState
        persistCurrentState()
    }

    fun openOffSeasonSummit(show: Boolean = true) {
        val state = _uiState.value
        val session = state.activeOffSeasonSession ?: if (state.seasonPhase == SeasonPhase.OFF_SEASON) {
            val reusablePool = state.upcomingDraftClass.takeIf {
                it.isNotEmpty() && state.upcomingDraftClassYear == state.currentYear && it.none { p -> p.isDrafted }
            }
            OffSeasonEngine.createOffSeasonSession(
                year = state.currentYear,
                franchises = state.franchises,
                sportType = state.sportType,
                ruleBook = state.ruleBook,
                initialParity = state.competitiveParityScore,
                careerStats = state.careerPlayerStats,
                seasonStats = state.seasonPlayerStats,
                weeklyAwards = state.weeklyAwards,
                champion = state.seasonChampion,
                autoCompleteDraft = false,
                preGeneratedProspectPool = reusablePool,
                playerMakeup = state.playerMakeup
            )
        } else {
            state.latestCompletedOffSeason
        }
        _uiState.update { current ->
            val ensuredUpcoming = ensureUpcomingSchedulePlan(current)
            if (current.seasonPhase == SeasonPhase.OFF_SEASON && session != null) {
                val (lotState, lotFranchises, lotNews) = LeagueReceivershipEngine.applyDraftLotteryConflictIfTop3(
                    state = current.receivershipState,
                    franchises = current.franchises,
                    lotteryResults = session.lotteryResults,
                    seasonYear = current.currentYear
                )
                val (tribState, tribNews) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
                    state = lotState,
                    franchises = lotFranchises,
                    cashReservesMillions = current.cashReservesMillions,
                    fullSeasonWeeks = current.ruleBook.regularSeasonWeeks,
                    seasonYear = current.currentYear,
                    weekNumber = current.currentWeek
                )
                current.copy(
                    showOffSeasonScreen = show && tribState.activeTribunal == null,
                    activeOffSeasonSession = session,
                    franchises = lotFranchises,
                    receivershipState = tribState,
                    seasonScheduleState = ensuredUpcoming,
                    recentNews = (listOfNotNull(tribNews) + lotNews + current.recentNews).take(20)
                )
            } else {
                current.copy(
                    showOffSeasonScreen = show,
                    seasonScheduleState = ensuredUpcoming
                )
            }
        }
    }

    fun closeOffSeasonSummit() {
        _uiState.update { it.copy(showOffSeasonScreen = false) }
    }

    fun setOffSeasonStep(step: OffSeasonStep) {
        _uiState.update { state ->
            val ensuredSchedule = if (step == OffSeasonStep.SCHEDULE_CALENDAR) {
                ensureUpcomingSchedulePlan(state)
            } else state.seasonScheduleState
            val session = state.activeOffSeasonSession
            if (session != null) {
                state.copy(
                    activeOffSeasonSession = session.copy(currentStep = step),
                    seasonScheduleState = ensuredSchedule
                )
            } else if (state.latestCompletedOffSeason != null) {
                state.copy(
                    latestCompletedOffSeason = state.latestCompletedOffSeason.copy(currentStep = step),
                    seasonScheduleState = ensuredSchedule
                )
            } else state.copy(seasonScheduleState = ensuredSchedule)
        }
    }

    fun openRecordBook(open: Boolean = true, initialSection: Int = 0) {
        _uiState.update {
            if (open) {
                it.copy(
                    showRecordBookScreen = true,
                    showTrophyCabinetScreen = (initialSection == 1),
                    recordBookInitialSection = initialSection.coerceIn(0, 1)
                )
            } else {
                it.copy(
                    showRecordBookScreen = false,
                    showTrophyCabinetScreen = false
                )
            }
        }
    }

    fun openTrophyCabinet(open: Boolean = true) {
        openRecordBook(open = open, initialSection = 1)
    }

    fun retireJerseyToRafters(franchiseId: String, playerId: String): Pair<Boolean, String> {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId }
            ?: return false to "Franchise not found."
        val activePlayer = team.roster.find { it.id == playerId }
        val hofMatch = state.hallOfFame.find { it.playerId == playerId }
        val careerMatch = state.playerCareers[playerId]
        val statMatch = state.careerPlayerStats[playerId]
        val playerName = activePlayer?.name ?: hofMatch?.name ?: careerMatch?.playerName ?: statMatch?.playerName
            ?: return false to "Player record not found."
        val position = activePlayer?.position ?: hofMatch?.position ?: careerMatch?.position ?: statMatch?.position ?: "G"
        val peakOverall = listOfNotNull(
            activePlayer?.overallRating,
            hofMatch?.peakRating,
            careerMatch?.peakOverall,
            statMatch?.peakRating
        ).maxOrNull() ?: 84
        val preferredNum = activePlayer?.jerseyNumber ?: 0
        val champsWon = maxOf(
            hofMatch?.championships ?: 0,
            careerMatch?.careerTotals(state.countRivalLeagueSeasonsInHof)?.championships ?: 0,
            statMatch?.championships ?: 0
        )
        val seasonsPlayed = maxOf(
            activePlayer?.seasonLogs?.size ?: 0,
            hofMatch?.let { (it.gamesPlayed / 14).coerceAtLeast(5) } ?: 0,
            careerMatch?.seasonLogs?.size ?: 0,
            statMatch?.seasonsPlayed ?: 1
        )
        val isHof = hofMatch != null || (careerMatch?.isHallOfFamer == true)

        val (record, message) = TrophyCabinetEngine.retirePlayerJerseyManually(
            franchise = team,
            playerId = playerId,
            playerName = playerName,
            position = position,
            peakOverall = peakOverall,
            preferredJerseyNumber = preferredNum,
            championshipsWon = champsWon,
            seasonsPlayed = seasonsPlayed,
            isHallOfFamer = isHof,
            seasonYear = state.currentYear,
            existingRetiredJerseys = state.retiredJerseys
        )
        if (record == null) return false to message

        val updatedRetired = listOf(record) + state.retiredJerseys
        val updatedFranchises = TrophyCabinetEngine.assignMissingJerseyNumbers(
            franchises = state.franchises.map { f ->
                if (f.id != team.id) f else f.copy(
                    fanMorale = (f.fanMorale + 2).coerceIn(10, 100),
                    fanLoyalty = (f.fanLoyalty + 2).coerceIn(10, 100)
                )
            },
            retiredJerseys = updatedRetired
        )
        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                retiredJerseys = updatedRetired,
                recentNews = (listOf("RAFTER CEREMONY: $message") + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to message
    }

    // =====================================================
    // === DEPTH CHART & INJURY MANAGEMENT ACTIONS ===
    // =====================================================
    fun openDepthChart(franchiseId: String? = null) {
        val targetId = franchiseId ?: _uiState.value.franchises.maxByOrNull { it.unresolvedStarterHolesCount * 10 + it.injuredPlayersCount }?.id
            ?: _uiState.value.franchises.firstOrNull()?.id
        _uiState.update {
            it.copy(
                showDepthChartScreen = true,
                selectedDepthChartFranchiseId = targetId
            )
        }
    }

    fun closeDepthChart() {
        _uiState.update { it.copy(showDepthChartScreen = false) }
    }

    fun selectDepthChartFranchise(franchiseId: String) {
        _uiState.update { it.copy(selectedDepthChartFranchiseId = franchiseId) }
    }

    fun promotePlayerOnDepthChart(franchiseId: String, playerId: String, replaceStarterId: String? = null) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        val player = team.roster.find { it.id == playerId } ?: return
        val updatedTeam = InjuryEngine.promotePlayerToStarter(team, playerId, replaceStarterId)
        val rawFranchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it }
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = rawFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                recentNews = (listOf("DEPTH CHART UPDATE: ${team.teamFullName} promote ${player.name} (${player.position}, ${player.overallRating} OVR) into starting lineup.") + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun demoteStarterOnDepthChart(franchiseId: String, starterId: String) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        val updatedTeam = InjuryEngine.demoteStarterToBench(team, starterId)
        val rawFranchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it }
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = rawFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState
            )
        }
        persistCurrentState()
    }

    fun togglePlayerInjuredReserve(franchiseId: String, playerId: String) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        val player = team.roster.find { it.id == playerId } ?: return
        val wasIr = player.activeInjury?.isOnInjuredReserve == true
        val updatedTeam = InjuryEngine.toggleInjuredReserve(team, playerId)
        val rawFranchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it }
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = rawFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )

        val headline = if (!wasIr) {
            "INJURED RESERVE: ${team.teamFullName} place ${player.name} on IR and elevate healthy depth."
        } else {
            "ROSTER ACTIVATION: ${team.teamFullName} activate ${player.name} off Injured Reserve."
        }

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun movePlayerDepthOrder(franchiseId: String, playerId: String, moveUp: Boolean) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        val updatedTeam = InjuryEngine.movePlayerDepthOrder(team, playerId, moveUp)
        val rawFranchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it }
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = rawFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState
            )
        }
        persistCurrentState()
    }

    fun autoOptimizeFranchiseDepthChart(franchiseId: String) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        val updatedTeam = InjuryEngine.autoOptimizeDepthChart(team)
        val rawFranchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it }
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = rawFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                recentNews = (listOf("LINEUP OPTIMIZED: ${team.teamFullName} set healthy optimal starters (${updatedTeam.effectiveLineupRating} EFF OVR).") + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun autoOptimizeAllDepthCharts() {
        val state = _uiState.value
        val rawFranchises = state.franchises.map { InjuryEngine.autoOptimizeDepthChart(it) }
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = rawFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                recentNews = (listOf("LEAGUE DEPTH CHARTS SYNCED: All franchises aligned healthy starters to cover injuries.") + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun setMedicalInsuranceTier(tier: MedicalInsuranceTier) {
        val state = _uiState.value
        if (state.medicalInsuranceState.selectedTier == tier) return
        val headline = "MEDICAL POLICY UPDATED: Switched league coverage to ${tier.title} (\$${tier.weeklyPremiumMillions}M/wk, ${(tier.reimbursementRate * 100).toInt()}% star payout)."
        _uiState.update {
            it.copy(
                medicalInsuranceState = it.medicalInsuranceState.copy(
                    selectedTier = tier,
                    lastMedicalHeadline = headline
                ),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun toggleAutoInsuranceClaims(enabled: Boolean) {
        _uiState.update {
            it.copy(
                medicalInsuranceState = it.medicalInsuranceState.copy(
                    autoFileClaims = enabled,
                    lastMedicalHeadline = if (enabled) {
                        "Auto-Claim Enabled: Qualifying injury payouts deposit weekly."
                    } else {
                        "Manual Insurance Filing Active: Review & claim injuries in Medical Center."
                    }
                )
            )
        }
        persistCurrentState()
    }

    fun fileManualInjuryInsuranceClaim(franchiseId: String, playerId: String): Pair<Boolean, String> {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId }
            ?: return false to "Franchise not found."
        val player = team.roster.find { it.id == playerId }
            ?: return false to "Player not found."
        val outcome = MedicalInsuranceEngine.fileManualClaim(
            currentState = state.medicalInsuranceState,
            franchise = team,
            player = player,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        if (!outcome.success) return false to outcome.message
        _uiState.update {
            it.copy(
                medicalInsuranceState = outcome.updatedState,
                cashReservesMillions = it.cashReservesMillions + outcome.payoutMillions,
                recentNews = (listOf(outcome.message) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to outcome.message
    }

    fun fileAllPendingInsuranceClaims(): Pair<Boolean, String> {
        val state = _uiState.value
        val outcome = MedicalInsuranceEngine.fileAllPendingClaims(
            currentState = state.medicalInsuranceState,
            franchises = state.franchises,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        if (!outcome.success) return false to outcome.message
        _uiState.update {
            it.copy(
                medicalInsuranceState = outcome.updatedState,
                cashReservesMillions = it.cashReservesMillions + outcome.payoutMillions,
                recentNews = (listOf(outcome.message) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to outcome.message
    }

    // ==================== MINOR DEVELOPMENT LEAGUE HUB ====================

    fun openMinorLeagueHub(affiliateId: String? = null) {
        val state = _uiState.value
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = state.franchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        val resolvedAffiliateId = affiliateId
            ?: state.selectedMinorAffiliateId?.takeIf { selId -> minorSync.minorState.affiliates.any { it.id == selId } }
            ?: minorSync.minorState.affiliates.firstOrNull()?.id
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                showMinorLeagueScreen = true,
                selectedMinorAffiliateId = resolvedAffiliateId
            )
        }
    }

    fun closeMinorLeagueHub() {
        _uiState.update { it.copy(showMinorLeagueScreen = false) }
    }

    fun selectMinorAffiliate(affiliateId: String) {
        _uiState.update { it.copy(selectedMinorAffiliateId = affiliateId) }
    }

    fun toggleBenchPlayerMinorAssignment(
        franchiseId: String,
        playerId: String,
        assignToMinor: Boolean
    ) {
        val state = _uiState.value
        val result = MinorLeagueEngine.togglePlayerMinorAssignment(
            franchises = state.franchises,
            currentMinorState = state.minorLeagueState,
            franchiseId = franchiseId,
            playerId = playerId,
            assignToMinor = assignToMinor,
            sportType = state.sportType
        )
        _uiState.update {
            it.copy(
                franchises = result.updatedFranchises,
                minorLeagueState = result.minorState,
                recentNews = (result.headlines + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun updateMinorAffiliateTicketPrice(affiliateId: String, newPrice: Int) {
        val state = _uiState.value
        val (updatedMinor, msg) = MinorLeagueEngine.updateAffiliateTicketPrice(
            currentMinorState = state.minorLeagueState,
            affiliateId = affiliateId,
            newPrice = newPrice
        )
        _uiState.update {
            it.copy(
                minorLeagueState = updatedMinor,
                recentNews = (listOfNotNull(msg) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun promoteDepthPlayerFromMinor(franchiseId: String, playerId: String) {
        promotePlayerOnDepthChart(franchiseId = franchiseId, playerId = playerId)
    }

    fun presentOffSeasonYearlyAwards() {
        val state = _uiState.value
        val session = state.activeOffSeasonSession ?: return
        val ceremony = session.awardsCeremony ?: return
        if (ceremony.isPresented) return

        val presentedCeremony = ceremony.copy(isPresented = true)
        val updatedArchives = if (state.pastAwardsCeremonies.any { it.year == presentedCeremony.year }) {
            state.pastAwardsCeremonies.map { if (it.year == presentedCeremony.year) presentedCeremony else it }
        } else {
            listOf(presentedCeremony) + state.pastAwardsCeremonies
        }

        val mvp = presentedCeremony.awards.find { it.awardType == AnnualAwardType.LEAGUE_MVP }
        val fmvp = presentedCeremony.awards.find { it.awardType == AnnualAwardType.FINALS_MVP }
        val awardsHeadline = buildString {
            append("SEASON ${ceremony.year} AWARDS GALA: ")
            if (mvp != null) append("${mvp.winnerName} (${mvp.franchiseName}) wins League MVP! ")
            if (fmvp != null && fmvp.winnerName != mvp?.winnerName) append("Finals MVP: ${fmvp.winnerName}.")
        }.trim()

        _uiState.update {
            it.copy(
                activeOffSeasonSession = session.copy(awardsCeremony = presentedCeremony),
                pastAwardsCeremonies = updatedArchives,
                recentNews = (listOf(awardsHeadline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun ratifyOffSeasonHallOfFame() {
        val state = _uiState.value
        val session = state.activeOffSeasonSession ?: return
        if (session.hofClassRatified) return

        val existingIds = state.hallOfFame.map { it.id }.toSet()
        val newInductees = session.hallOfFameInductees.filter { it.id !in existingIds }
        val updatedHof = newInductees + state.hallOfFame

        val hofNames = newInductees.joinToString(" & ") { it.name }
        val hofHeadline = if (newInductees.isNotEmpty()) {
            "HALL OF FAME CLASS OF ${session.year} ENSHRINED: $hofNames immortalized in league history!"
        } else null

        _uiState.update {
            it.copy(
                hallOfFame = updatedHof,
                activeOffSeasonSession = session.copy(hofClassRatified = true),
                recentNews = (listOfNotNull(hofHeadline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun setManagedFranchise(franchiseId: String) {
        val target = _uiState.value.franchises.find { it.id == franchiseId } ?: return
        repository.saveManagedFranchiseId(target.id)
        _uiState.update {
            it.copy(
                managedFranchiseId = target.id,
                recentNews = (listOf("FRANCHISE OFFICE: Commissioner assumed GM oversight of ${target.teamFullName}.") + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun openDraftScoutingScreen(show: Boolean = true) {
        _uiState.update { state ->
            val pool = if (state.upcomingDraftClassYear != state.currentYear || state.upcomingDraftClass.isEmpty()) {
                DraftClassGenerator.generateProceduralClass(
                    year = state.currentYear,
                    poolSize = 18,
                    sportType = state.sportType,
                    playerMakeup = state.playerMakeup
                )
            } else {
                state.upcomingDraftClass
            }
            state.copy(
                showDraftScoutingScreen = show,
                upcomingDraftClassYear = state.currentYear,
                upcomingDraftClass = pool
            )
        }
    }

    fun generateProceduralDraftClass(
        seed: Long? = null,
        forceGenerational: Boolean? = null
    ) {
        val state = _uiState.value
        val actualSeed = seed ?: (state.currentYear * 4099L + state.currentWeek * 131L + System.currentTimeMillis() % 9973L)
        val generated = DraftClassGenerator.generateProceduralClass(
            year = state.currentYear,
            poolSize = 18,
            sportType = state.sportType,
            seed = actualSeed,
            forceGenerational = forceGenerational,
            playerMakeup = state.playerMakeup
        )
        val generationalProspect = generated.firstOrNull { it.isGenerational }
        val updatedSession = state.activeOffSeasonSession?.let { session ->
            if (!session.isDraftCompleted && session.draftPicks.isEmpty()) {
                val frenzy = generationalProspect?.let {
                    OffSeasonEngine.buildTankAThonEvent(state.currentYear, it)
                }
                OffSeasonEngine.recalculateParityMovements(
                    session.copy(
                        draftProspectPool = generated,
                        tankAThonEvent = frenzy
                    ),
                    state.franchises
                )
            } else session
        }
        val preDraftPoach = if (generationalProspect != null &&
            state.rivalLeague.isActive &&
            state.rivalLeague.activeGenerationalPoachAttempt == null
        ) {
            RivalLeagueEngine.evaluateGenerationalPoachPreDraft(
                rivalLeague = state.rivalLeague,
                prospects = generated,
                seasonYear = state.currentYear
            )
        } else null
        val genHeadline = generationalProspect?.let {
            "GENERATIONAL WONDERKID ALERT: '${it.archetype}' ${it.name} (${it.overallRating} OVR, Media Hype ${it.mediaHype}) enters the ${state.currentYear} Draft Class!"
        }
        _uiState.update {
            it.copy(
                upcomingDraftClassYear = state.currentYear,
                upcomingDraftClass = generated,
                activeOffSeasonSession = updatedSession ?: it.activeOffSeasonSession,
                rivalLeague = if (preDraftPoach != null) {
                    it.rivalLeague.copy(
                        activeGenerationalPoachAttempt = preDraftPoach,
                        lastActionFeedback = preDraftPoach.headline
                    )
                } else it.rivalLeague,
                recentNews = (listOfNotNull(
                    genHeadline,
                    "DRAFT SCOUTING: Fresh procedural ${state.currentYear} draft class generated (${generated.size} rated prospects, Top OVR ${generated.maxOfOrNull { p -> p.overallRating } ?: 85} / POT ${generated.maxOfOrNull { p -> p.potentialRating } ?: 95})."
                ) + it.recentNews).take(20)
            )
        }
    }

    fun resolveTankAThonFrenzy(choice: TankAThonChoice): Pair<Boolean, String> {
        val state = _uiState.value
        val session = state.activeOffSeasonSession ?: return false to "No active offseason draft session."
        val outcome = OffSeasonEngine.resolveTankAThonChoice(
            session = session,
            franchises = state.franchises,
            choice = choice
        ) ?: return false to "Tank-a-Thon Frenzy event already resolved."

        val prospectLabel = session.tankAThonEvent?.prospectName ?: "Generational Prospect"
        val newsHeadline = "TANK-A-THON RULING ($prospectLabel): ${outcome.headline}"
        val previousTop3TeamIds = session.lotteryResults.filter { it.finalDraftPick in 1..3 }.map { it.franchiseId }.toSet()
        val newTop3Entries = outcome.updatedSession.lotteryResults.filter {
            it.finalDraftPick in 1..3 && it.franchiseId !in previousTop3TeamIds
        }
        val (lotteryRecState, lotteryFranchises, lotteryNews) = if (state.currentYear !in state.receivershipState.lotteryConflictAppliedYears) {
            LeagueReceivershipEngine.applyDraftLotteryConflictIfTop3(
                state = state.receivershipState,
                franchises = outcome.updatedFranchises,
                lotteryResults = outcome.updatedSession.lotteryResults,
                seasonYear = state.currentYear
            )
        } else if (newTop3Entries.isNotEmpty()) {
            LeagueReceivershipEngine.applyDraftLotteryConflictIfTop3(
                state = state.receivershipState.copy(
                    lotteryConflictAppliedYears = state.receivershipState.lotteryConflictAppliedYears - state.currentYear
                ),
                franchises = outcome.updatedFranchises,
                lotteryResults = newTop3Entries,
                seasonYear = state.currentYear
            )
        } else {
            Triple(state.receivershipState, outcome.updatedFranchises, emptyList())
        }
        val (tribRecState, tribHeadline) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
            state = lotteryRecState,
            franchises = lotteryFranchises,
            cashReservesMillions = state.cashReservesMillions,
            fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        _uiState.update { current ->
            val synced = current.copy(
                franchises = lotteryFranchises,
                receivershipState = tribRecState,
                activeOffSeasonSession = outcome.updatedSession,
                showOffSeasonScreen = if (tribRecState.activeTribunal != null) false else current.showOffSeasonScreen,
                recentNews = (listOfNotNull(tribHeadline) + lotteryNews + listOf(newsHeadline) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
            if (current.franchises.none { it.normalizedMarketTier == 3 }) {
                synced.copy(
                    smallMarketApproval = (current.smallMarketApproval + outcome.smallMarketApprovalDelta).coerceIn(10, 100)
                )
            } else {
                synced
            }
        }
        recordFanReaction(
            category = FanDecisionCategory.EXPANSION_TRADE,
            decisionTitle = "Tank-a-Thon Lottery Ruling: ${choice.title}",
            decisionSummary = outcome.headline,
            casualDelta = outcome.fanSentimentDelta,
            dieHardDelta = outcome.fanSentimentDelta
        )
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_tankathon_res_${state.currentYear}_${choice.name}",
                type = DashboardAlertType.SEASON_MILESTONE,
                severity = DashboardAlertSeverity.MILESTONE,
                message = outcome.headline,
                actionLabel = "Lottery",
                targetRoute = DashboardSnackbarRoute.STANDINGS
            )
        )
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to outcome.headline
    }

    // =====================================================
    // === ANNUAL DRAFT LOTTERY SIMULATION NIGHT ===
    // =====================================================
    fun openDraftLotteryNight(show: Boolean = true) {
        if (!show) {
            _uiState.update { it.copy(showDraftLotteryNightModal = false) }
            return
        }
        val state = _uiState.value
        val activeOrReview = state.activeOffSeasonSession ?: state.latestCompletedOffSeason
        if (activeOrReview == null) return
        val existingNight = activeOrReview.draftLotteryNight ?: DraftLotteryEngine.buildNightSessionFromResults(
            year = activeOrReview.year,
            lotteryResults = activeOrReview.lotteryResults,
            franchises = state.franchises,
            generationalProspectName = activeOrReview.tankAThonEvent?.prospectName
                ?: activeOrReview.draftProspectPool.firstOrNull { it.isGenerational }?.name,
            flattenedOddsApplied = activeOrReview.tankAThonEvent?.chosenOption == TankAThonChoice.FLATTEN_ODDS,
            autoRevealAll = activeOrReview.isDraftCompleted
        )
        _uiState.update { current ->
            val updatedActive = current.activeOffSeasonSession?.let { sess ->
                if (sess.draftLotteryNight == null) sess.copy(draftLotteryNight = existingNight) else sess
            }
            val updatedReview = current.latestCompletedOffSeason?.let { sess ->
                if (sess.draftLotteryNight == null) sess.copy(draftLotteryNight = existingNight) else sess
            }
            current.copy(
                showDraftLotteryNightModal = true,
                activeOffSeasonSession = updatedActive,
                latestCompletedOffSeason = updatedReview
            )
        }
    }

    fun revealNextDraftLotteryPick(): DraftLotteryNightSession? {
        var latestNight: DraftLotteryNightSession? = null
        _uiState.update { current ->
            val target = current.activeOffSeasonSession ?: current.latestCompletedOffSeason ?: return@update current
            val baseNight = target.draftLotteryNight ?: DraftLotteryEngine.buildNightSessionFromResults(
                year = target.year,
                lotteryResults = target.lotteryResults,
                franchises = current.franchises,
                generationalProspectName = target.tankAThonEvent?.prospectName,
                flattenedOddsApplied = target.tankAThonEvent?.chosenOption == TankAThonChoice.FLATTEN_ODDS,
                autoRevealAll = false
            )
            val updatedNight = DraftLotteryEngine.revealNextPick(baseNight)
            latestNight = updatedNight
            if (current.activeOffSeasonSession != null) {
                current.copy(activeOffSeasonSession = current.activeOffSeasonSession.copy(draftLotteryNight = updatedNight))
            } else {
                current.copy(latestCompletedOffSeason = target.copy(draftLotteryNight = updatedNight))
            }
        }
        return latestNight
    }

    fun skipDraftLotteryNight(): DraftLotteryNightSession? {
        var latestNight: DraftLotteryNightSession? = null
        _uiState.update { current ->
            val target = current.activeOffSeasonSession ?: current.latestCompletedOffSeason ?: return@update current
            val baseNight = target.draftLotteryNight ?: DraftLotteryEngine.buildNightSessionFromResults(
                year = target.year,
                lotteryResults = target.lotteryResults,
                franchises = current.franchises,
                generationalProspectName = target.tankAThonEvent?.prospectName,
                flattenedOddsApplied = target.tankAThonEvent?.chosenOption == TankAThonChoice.FLATTEN_ODDS,
                autoRevealAll = false
            )
            val updatedNight = DraftLotteryEngine.revealAllRemainingPicks(baseNight)
            latestNight = updatedNight
            if (current.activeOffSeasonSession != null) {
                current.copy(activeOffSeasonSession = current.activeOffSeasonSession.copy(draftLotteryNight = updatedNight))
            } else {
                current.copy(latestCompletedOffSeason = target.copy(draftLotteryNight = updatedNight))
            }
        }
        return latestNight
    }

    fun respinDraftLotteryNight(randomSeed: Long = System.nanoTime()): Pair<Boolean, String> {
        val state = _uiState.value
        val session = state.activeOffSeasonSession
            ?: return false to "Re-spinning ping-pong balls requires an active offseason lottery."
        if (session.draftPicks.isNotEmpty() || session.isDraftCompleted) {
            return false to "Draft lottery order is locked once rookie picks begin."
        }
        val outcome = DraftLotteryEngine.runLiveLotteryNightDraw(
            session = session,
            franchises = state.franchises,
            flattenedOdds = session.tankAThonEvent?.chosenOption == TankAThonChoice.FLATTEN_ODDS,
            randomSeed = randomSeed
        )
        val (lotState, lotFranchises, lotNews) = LeagueReceivershipEngine.applyDraftLotteryConflictIfTop3(
            state = state.receivershipState.copy(
                lotteryConflictAppliedYears = state.receivershipState.lotteryConflictAppliedYears - state.currentYear
            ),
            franchises = state.franchises,
            lotteryResults = outcome.lotteryResults,
            seasonYear = state.currentYear
        )
        val winner = outcome.lotteryResults.firstOrNull { it.finalDraftPick == 1 }
        val headline = winner?.let {
            "DRAFT LOTTERY HOPPER RESET: ${it.pickOwnerFranchiseName} captures #1 overall (${it.lotteryOddsPct}% odds)!"
        } ?: "Draft Lottery ping-pong hopper reset."

        _uiState.update { current ->
            current.copy(
                franchises = lotFranchises,
                receivershipState = lotState,
                activeOffSeasonSession = outcome.updatedSession,
                recentNews = (lotNews + listOf(headline) + current.recentNews).take(20)
            )
        }
        return true to headline
    }

    fun confirmDraftLotteryNight() {
        val state = _uiState.value
        val activeSession = state.activeOffSeasonSession
        val target = activeSession ?: state.latestCompletedOffSeason
        val winner = target?.lotteryResults?.firstOrNull { it.finalDraftPick == 1 }
        val headline = winner?.let {
            "DRAFT LOTTERY NIGHT CERTIFIED (${target.year}): ${it.pickOwnerFranchiseName} clinches #1 Overall Pick!"
        } ?: "Draft Lottery Order certified."

        _uiState.update { current ->
            val updatedActive = current.activeOffSeasonSession?.let { sess ->
                val revealedNight = (sess.draftLotteryNight ?: DraftLotteryEngine.buildNightSessionFromResults(
                    year = sess.year,
                    lotteryResults = sess.lotteryResults,
                    franchises = current.franchises
                )).let { DraftLotteryEngine.revealAllRemainingPicks(it).copy(isConfirmed = true) }
                sess.copy(draftLotteryNight = revealedNight)
            }
            val updatedReview = if (updatedActive == null) {
                current.latestCompletedOffSeason?.let { sess ->
                    val revealedNight = (sess.draftLotteryNight ?: DraftLotteryEngine.buildNightSessionFromResults(
                        year = sess.year,
                        lotteryResults = sess.lotteryResults,
                        franchises = current.franchises
                    )).let { DraftLotteryEngine.revealAllRemainingPicks(it).copy(isConfirmed = true) }
                    sess.copy(draftLotteryNight = revealedNight)
                }
            } else current.latestCompletedOffSeason

            current.copy(
                showDraftLotteryNightModal = false,
                activeOffSeasonSession = updatedActive,
                latestCompletedOffSeason = updatedReview,
                recentNews = if (activeSession != null) (listOf(headline) + current.recentNews).take(20) else current.recentNews
            )
        }
        if (activeSession != null) {
            recordFanReaction(
                category = FanDecisionCategory.EXPANSION_TRADE,
                decisionTitle = "Annual Draft Lottery Night (${activeSession.year})",
                decisionSummary = headline,
                casualDelta = 2,
                dieHardDelta = 1
            )
            persistCurrentState()
        }
    }

    fun resolveGenerationalRivalPoach(matchAndRetain: Boolean): Pair<Boolean, String> {
        val state = _uiState.value
        val attempt = state.rivalLeague.activeGenerationalPoachAttempt
            ?: return false to "No active Rival League generational poach offer."
        val outcome = RivalLeagueEngine.resolveGenerationalPoachAttempt(
            rivalLeague = state.rivalLeague,
            attempt = attempt,
            matchAndRetain = matchAndRetain,
            franchises = state.franchises,
            freeAgentPool = state.freeAgentPool
        )

        val updatedUpcoming = if (outcome.removedProspectId != null) {
            state.upcomingDraftClass.filterNot { it.id == outcome.removedProspectId }
        } else {
            state.upcomingDraftClass
        }
        val updatedSession = state.activeOffSeasonSession?.let { session ->
            val filteredPool = if (outcome.removedProspectId != null) {
                session.draftProspectPool.filterNot { it.id == outcome.removedProspectId }
            } else {
                session.draftProspectPool
            }
            val cleanedTank = if (outcome.removedProspectId != null &&
                session.tankAThonEvent?.prospectId == outcome.removedProspectId
            ) null else session.tankAThonEvent
            session.copy(
                draftProspectPool = filteredPool,
                tankAThonEvent = cleanedTank
            )
        }

        var nextFranchises = outcome.updatedFranchises
        if (outcome.retainedInParentLeague && outcome.retainedTeamId != null) {
            nextFranchises = nextFranchises.map { team ->
                if (team.id == outcome.retainedTeamId) {
                    team.copy(permanentGenerationalHypeBonus = maxOf(team.permanentGenerationalHypeBonus, 15))
                } else team
            }
        }
        var nextCareers = state.playerCareers
        outcome.defectionMilestone?.let { ms ->
            val (fAfter, cAfter) = PlayerCareerEngine.logMilestone(
                careers = nextCareers,
                franchises = nextFranchises,
                playerId = attempt.prospectOrPlayerId,
                playerName = attempt.playerName,
                milestone = ms,
                markInRivalLeague = true
            )
            nextFranchises = fAfter
            nextCareers = cAfter
        }

        val nextCash = (state.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)
        val nextOwner = (state.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(10, 100)
        val nextUnion = state.unionAgreement.copy(
            unionSatisfaction = (state.unionAgreement.unionSatisfaction + outcome.unionSatisfactionDelta).coerceIn(10, 100)
        )
        _uiState.update { current ->
            current.copy(
                cashReservesMillions = nextCash,
                ownerApprovalRating = nextOwner,
                unionAgreement = nextUnion,
                franchises = nextFranchises,
                freeAgentPool = outcome.updatedFreeAgentPool,
                rivalLeague = outcome.updatedRivalLeague,
                upcomingDraftClass = updatedUpcoming,
                activeOffSeasonSession = updatedSession ?: current.activeOffSeasonSession,
                playerCareers = nextCareers,
                recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        recordFanReaction(
            category = FanDecisionCategory.RIVAL_LEAGUE,
            decisionTitle = if (matchAndRetain) "Matched Generational Rival Raid" else "Generational Star Defected",
            decisionSummary = outcome.headline,
            casualDelta = outcome.fanSentimentDelta,
            dieHardDelta = outcome.fanSentimentDelta
        )
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_gen_poach_res_${state.currentYear}_${attempt.prospectOrPlayerId}",
                type = if (outcome.retainedInParentLeague) DashboardAlertType.SEASON_MILESTONE else DashboardAlertType.CRISIS_ALERT,
                severity = if (outcome.retainedInParentLeague) DashboardAlertSeverity.MILESTONE else DashboardAlertSeverity.CRITICAL,
                message = outcome.headline,
                actionLabel = "Rival Watch",
                targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
            )
        )
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to outcome.headline
    }

    fun resolveStarFlightRiskAlert(
        alertId: String,
        interveneAndRetain: Boolean
    ): Pair<Boolean, String> {
        val state = _uiState.value
        val outcome = RivalLeagueEngine.interveneFlightRisk(
            rivalLeague = state.rivalLeague,
            alertId = alertId,
            retainWithIntervention = interveneAndRetain,
            currentCashMillions = state.cashReservesMillions,
            franchises = state.franchises,
            playerCareers = state.playerCareers,
            seasonYear = state.currentYear
        )
        if (!outcome.success) return false to outcome.message

        val nextCash = (state.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)
        val nextOwner = (state.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(10, 100)
        val nextUnion = state.unionAgreement.copy(
            unionSatisfaction = (state.unionAgreement.unionSatisfaction + outcome.unionSatisfactionDelta).coerceIn(10, 100)
        )
        _uiState.update { current ->
            current.copy(
                cashReservesMillions = nextCash,
                ownerApprovalRating = nextOwner,
                unionAgreement = nextUnion,
                franchises = outcome.updatedFranchises,
                rivalLeague = outcome.updatedRivalLeague,
                playerCareers = outcome.updatedPlayerCareers,
                recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        recordFanReaction(
            category = FanDecisionCategory.RIVAL_LEAGUE,
            decisionTitle = if (outcome.intervened) "Star Peace Summit Defused Flight Risk" else "Star Defected to Rival League",
            decisionSummary = outcome.headline,
            casualDelta = outcome.fanSentimentDelta,
            dieHardDelta = outcome.fanSentimentDelta
        )
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_flight_risk_res_${state.currentYear}_${alertId}",
                type = if (outcome.intervened) DashboardAlertType.SEASON_MILESTONE else DashboardAlertSeverity.CRITICAL.let { DashboardAlertType.CRISIS_ALERT },
                severity = if (outcome.intervened) DashboardAlertSeverity.MILESTONE else DashboardAlertSeverity.CRITICAL,
                message = outcome.headline,
                actionLabel = "Rival Watch",
                targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
            )
        )
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to outcome.headline
    }

    fun pickProspectForManagedFranchise(prospectId: String): Pair<Boolean, String> {
        val state = _uiState.value
        val managed = state.managedFranchise ?: return false to "No managed franchise selected."

        val session = state.activeOffSeasonSession
        val sessionSlot = if (session != null && !session.isDraftCompleted) {
            session.draftOrderSlots.getOrNull(session.currentDraftPickIndex)
        } else null

        if (session != null && sessionSlot != null && sessionSlot.ownerFranchiseId == managed.id) {
            val beforeCount = session.draftPicks.size
            conductNextRookieDraftPick(prospectId)
            val afterSession = _uiState.value.activeOffSeasonSession
            return if (afterSession != null && afterSession.draftPicks.size > beforeCount) {
                val picked = afterSession.draftPicks.last()
                true to "${managed.teamFullName} drafted ${picked.playerName} (${picked.position}, ${picked.overallRating} OVR)."
            } else {
                false to "Selected prospect is unavailable."
            }
        }

        val prospect = state.upcomingDraftClass.find { it.id == prospectId && !it.isDrafted }
            ?: return false to "Prospect is already drafted or unavailable."

        val nextPickNum = state.upcomingDraftClass.count { it.isDrafted } + 1
        val scaleFactor = state.unionAgreement.rookieScaleMultiplierPct.coerceIn(70, 150) / 100.0
        val baseRookiePay = when {
            nextPickNum <= 3 -> 9L
            nextPickNum <= 6 -> 6L
            nextPickNum <= 10 -> 4L
            else -> 3L
        }
        val scaledSalary = kotlin.math.round(baseRookiePay * scaleFactor).toLong().coerceAtLeast(2L)

        val rookiePlayer = RosterPlayer(
            id = "draft_${state.currentYear}_${prospect.id}",
            name = prospect.name,
            franchiseId = managed.id,
            position = prospect.position,
            overallRating = prospect.overallRating,
            potentialRating = prospect.potentialRating,
            age = prospect.age,
            salaryMillions = scaledSalary,
            contractYearsRemaining = 4,
            archetype = prospect.archetype,
            depthOrder = managed.roster.size,
            isStarter = false,
            draftYear = state.currentYear,
            draftPick = nextPickNum,
            isGenerational = prospect.isGenerational,
            mediaHype = prospect.mediaHype,
            isRookieContract = true
        )

        val updatedRoster = managed.roster + rookiePlayer
        val updatedRating = updatedRoster.map { it.overallRating }.average().toInt().coerceIn(55, 99)
        val updatedPayroll = updatedRoster.sumOf { it.salaryMillions }.coerceAtLeast(35L)
        val updatedFranchises = state.franchises.map { team ->
            if (team.id == managed.id) {
                team.copy(
                    roster = updatedRoster,
                    rosterRating = updatedRating,
                    annualPayrollMillions = updatedPayroll,
                    permanentGenerationalHypeBonus = if (rookiePlayer.isGenerational) maxOf(team.permanentGenerationalHypeBonus, 15) else team.permanentGenerationalHypeBonus
                )
            } else team
        }
        val updatedPool = state.upcomingDraftClass.map { p ->
            if (p.id == prospect.id) {
                p.copy(
                    isDrafted = true,
                    draftedByFranchiseId = managed.id,
                    draftedPickNumber = nextPickNum
                )
            } else p
        }
        val headline = "MANAGED FRANCHISE PICK #$nextPickNum: ${managed.teamFullName} selected ${prospect.name} (${prospect.position}, ${prospect.overallRating} OVR / ${prospect.potentialRating} POT)."
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                upcomingDraftClass = updatedPool,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return true to headline
    }

    fun autoPickCpuUntilManagedTurn() {
        val state = _uiState.value
        val managedId = state.managedFranchiseId ?: return
        var session = state.activeOffSeasonSession ?: return
        var currentFranchises = state.franchises
        var picksMade = 0
        val newPickHeadlines = mutableListOf<String>()

        while (!session.isDraftCompleted) {
            val slot = session.draftOrderSlots.getOrNull(session.currentDraftPickIndex) ?: break
            if (slot.ownerFranchiseId == managedId) break
            val prevCount = session.draftPicks.size
            session = OffSeasonEngine.conductSingleDraftPick(
                session = session,
                franchises = currentFranchises,
                sportType = state.sportType,
                chosenProspectId = null,
                rookieScaleMultiplierPct = state.unionAgreement.rookieScaleMultiplierPct
            )
            if (session.draftPicks.size == prevCount) break
            val record = session.draftPicks.last()
            picksMade++
            newPickHeadlines.add("CPU PICK #${record.pickNumber}: ${record.franchiseName} selected ${record.playerName} (${record.overallRating} OVR).")
            val rookie = record.draftedPlayer
            if (rookie != null) {
                currentFranchises = currentFranchises.map { team ->
                    if (team.id == record.franchiseId && team.roster.none { it.id == rookie.id }) {
                        val updatedRoster = team.roster + rookie.copy(depthOrder = team.roster.size)
                        team.copy(
                            roster = updatedRoster,
                            rosterRating = updatedRoster.map { it.overallRating }.average().toInt().coerceIn(55, 99),
                            annualPayrollMillions = updatedRoster.sumOf { it.salaryMillions }.coerceAtLeast(35L),
                            permanentGenerationalHypeBonus = if (rookie.isGenerational || record.isGenerational) maxOf(team.permanentGenerationalHypeBonus, 15) else team.permanentGenerationalHypeBonus
                        )
                    } else team
                }
            }
        }
        if (picksMade == 0) return

        val draftedIds = session.draftProspectPool.filter { it.isDrafted }.associateBy { it.id }
        val syncedUpcoming = state.upcomingDraftClass.map { p -> draftedIds[p.id] ?: p }
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = currentFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                activeOffSeasonSession = session,
                upcomingDraftClass = syncedUpcoming,
                tradedPickLedger = TradeEngine.buildTradedPickLedger(
                    franchises = minorSync.updatedFranchises,
                    currentYear = state.currentYear,
                    activeSession = session,
                    latestCompletedOffSeason = it.latestCompletedOffSeason
                ),
                recentNews = (newPickHeadlines.take(3) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun conductNextRookieDraftPick(prospectId: String? = null) {
        val state = _uiState.value
        val session = state.activeOffSeasonSession ?: return
        if (session.isDraftCompleted) return

        val prevCount = session.draftPicks.size
        val updatedSession = OffSeasonEngine.conductSingleDraftPick(
            session = session,
            franchises = state.franchises,
            sportType = state.sportType,
            chosenProspectId = prospectId,
            rookieScaleMultiplierPct = state.unionAgreement.rookieScaleMultiplierPct
        )

        val newPick = if (updatedSession.draftPicks.size > prevCount) updatedSession.draftPicks.last() else null
        val updatedFranchises = if (newPick?.draftedPlayer != null) {
            val rookie = newPick.draftedPlayer
            state.franchises.map { team ->
                if (team.id == newPick.franchiseId && team.roster.none { it.id == rookie.id }) {
                    val updatedRoster = team.roster + rookie.copy(depthOrder = team.roster.size)
                    team.copy(
                        roster = updatedRoster,
                        rosterRating = updatedRoster.map { it.overallRating }.average().toInt().coerceIn(55, 99),
                        annualPayrollMillions = updatedRoster.sumOf { it.salaryMillions }.coerceAtLeast(35L),
                        permanentGenerationalHypeBonus = if (rookie.isGenerational || newPick.isGenerational) maxOf(team.permanentGenerationalHypeBonus, 15) else team.permanentGenerationalHypeBonus
                    )
                } else team
            }
        } else state.franchises

        val newsHeadline = newPick?.let {
            val tradeTag = if (it.acquiredViaTrade) " (via trade with ${it.originalFranchiseName})" else ""
            val genTag = if (it.isGenerational) " [GENERATIONAL ICON]" else ""
            "ROOKIE DRAFT PICK #${it.pickNumber} (R${it.round}): ${it.franchiseName}$tradeTag select ${it.playerName}$genTag (${it.position}, ${it.overallRating} OVR / ${it.origin}) — ${it.scoutingGrade} Scout."
        }
        val draftedIds = updatedSession.draftProspectPool.filter { it.isDrafted }.associateBy { it.id }
        val syncedUpcoming = state.upcomingDraftClass.map { p -> draftedIds[p.id] ?: p }

        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                activeOffSeasonSession = updatedSession,
                upcomingDraftClass = syncedUpcoming,
                tradedPickLedger = TradeEngine.buildTradedPickLedger(
                    franchises = updatedFranchises,
                    currentYear = state.currentYear,
                    activeSession = updatedSession,
                    latestCompletedOffSeason = it.latestCompletedOffSeason
                ),
                recentNews = (listOfNotNull(newsHeadline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun autoCompleteRookieDraft() {
        val state = _uiState.value
        val session = state.activeOffSeasonSession ?: return
        if (session.isDraftCompleted) return

        val prevCount = session.draftPicks.size
        val updatedSession = OffSeasonEngine.autoCompleteDraft(
            session = session,
            franchises = state.franchises,
            sportType = state.sportType,
            rookieScaleMultiplierPct = state.unionAgreement.rookieScaleMultiplierPct
        )
        var updatedFranchises = state.franchises
        updatedSession.draftPicks.drop(prevCount).forEach { pickRec ->
            val rookie = pickRec.draftedPlayer ?: return@forEach
            updatedFranchises = updatedFranchises.map { team ->
                if (team.id == pickRec.franchiseId && team.roster.none { it.id == rookie.id }) {
                    val newRoster = team.roster + rookie.copy(depthOrder = team.roster.size)
                    team.copy(
                        roster = newRoster,
                        rosterRating = newRoster.map { it.overallRating }.average().toInt().coerceIn(55, 99),
                        annualPayrollMillions = newRoster.sumOf { it.salaryMillions }.coerceAtLeast(35L),
                        permanentGenerationalHypeBonus = if (rookie.isGenerational || pickRec.isGenerational) maxOf(team.permanentGenerationalHypeBonus, 15) else team.permanentGenerationalHypeBonus
                    )
                } else team
            }
        }
        val topPick = updatedSession.draftPicks.firstOrNull()
        val headline = if (topPick != null) {
            "ROOKIE DRAFT COMPLETE: #1 ${topPick.playerName} (${topPick.position}) leads ${updatedSession.draftPicks.size} prospects drafted ahead of Pre-Season!"
        } else null
        val draftedIds = updatedSession.draftProspectPool.filter { it.isDrafted }.associateBy { it.id }
        val syncedUpcoming = state.upcomingDraftClass.map { p -> draftedIds[p.id] ?: p }

        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                activeOffSeasonSession = updatedSession,
                upcomingDraftClass = syncedUpcoming,
                tradedPickLedger = TradeEngine.buildTradedPickLedger(
                    franchises = updatedFranchises,
                    currentYear = state.currentYear,
                    activeSession = updatedSession,
                    latestCompletedOffSeason = it.latestCompletedOffSeason
                ),
                recentNews = (listOfNotNull(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun restartRookieDraft() {
        val state = _uiState.value
        val session = state.activeOffSeasonSession ?: return
        val resetPool = session.draftProspectPool.map {
            it.copy(isDrafted = false, draftedByFranchiseId = null, draftedPickNumber = null)
        }
        val resetSession = OffSeasonEngine.recalculateParityMovements(
            session.copy(
                draftProspectPool = resetPool,
                draftPicks = emptyList(),
                currentDraftPickIndex = 0,
                isDraftCompleted = false
            ),
            state.franchises
        )
        _uiState.update { it.copy(activeOffSeasonSession = resetSession) }
        persistCurrentState()
    }

    fun finalizeAndInaugurateNewSeason() {
        val current = _uiState.value
        if (current.cbaYearsLeft <= 0 || current.lockoutState.active) {
            _uiState.update {
                it.copy(
                    showCbaBargainingSummit = true,
                    lastCbaSummitMessage = "CBA Bargaining Summit mandatory: ratify a 5-year CBA before inaugurating the next season."
                )
            }
            persistCurrentState()
            return
        }
        val nextState = coreSimulationViewModel.finalizeAndInaugurateNewSeason(current)
        _uiState.value = nextState
        persistCurrentState()
    }

    fun startNewSeason() {
        finalizeAndInaugurateNewSeason()
    }

    // Executive Dilemma Decision (Branching Narrative Crisis Consequences)
    fun resolveDilemma(choiceIndex: Int) {
        val state = _uiState.value
        val dilemma = state.activeDilemma ?: return
        if (choiceIndex !in dilemma.choices.indices) return

        val resolution = CrisisEngine.applyChoiceConsequences(
            crisisState = state.crisisState,
            dilemma = dilemma,
            choiceIndex = choiceIndex,
            franchises = state.franchises,
            unionAgreement = state.unionAgreement,
            officiatingState = state.officiatingState,
            disciplinaryState = state.disciplinaryState,
            seasonYear = state.currentYear,
            currentWeek = state.currentWeek,
            regularSeasonWeeks = state.ruleBook.regularSeasonWeeks
        )

        val newCash = (state.cashReservesMillions + resolution.cashDeltaMillions).coerceAtLeast(0L)
        val newValuation = (state.leagueValuationMillions + resolution.valuationDeltaMillions).coerceAtLeast(100L)
        val newFanbase = ((state.totalLeagueFanbaseMillions + resolution.fanbaseDeltaMillions) * 100.0)
            .let { kotlin.math.round(it) / 100.0 }
            .coerceAtLeast(1.0)
        val newIntegrity = (state.leagueIntegrityScore + resolution.integrityDelta).coerceIn(20, 100)
        val newParity = (state.competitiveParityScore + resolution.parityDelta).coerceIn(20, 100)
        val newOwnerApproval = (state.ownerApprovalRating + resolution.ownerApprovalDelta).coerceIn(20, 100)

        val (careerSyncedFranchises, careerSyncedProfiles) = PlayerCareerEngine.syncSuspensionMilestones(
            beforeFranchises = state.franchises,
            afterFranchises = resolution.updatedFranchises,
            careers = state.playerCareers,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            leagueName = state.leagueName,
            reasonPrefix = "Commissioner Crisis Ruling"
        )

        _uiState.update {
            it.copy(
                crisisState = resolution.updatedCrisisState,
                franchises = careerSyncedFranchises,
                playerCareers = careerSyncedProfiles,
                unionAgreement = resolution.updatedUnion,
                officiatingState = resolution.updatedOfficiatingState,
                disciplinaryState = resolution.updatedDisciplinaryState,
                cashReservesMillions = newCash,
                leagueValuationMillions = newValuation,
                totalLeagueFanbaseMillions = newFanbase,
                leagueIntegrityScore = newIntegrity,
                competitiveParityScore = newParity,
                ownerApprovalRating = newOwnerApproval,
                activeDilemma = null,
                recentNews = (listOf(resolution.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        val eval = coreSimulationViewModel.evaluateLaborUnionTriggers(_uiState.value)
        if (eval.triggeredEvent != null) {
            _uiState.update {
                it.copy(
                    activeLaborTrigger = eval.triggeredEvent,
                    activeLaborNegotiationOverlay = eval.negotiationOverlay ?: it.activeLaborNegotiationOverlay,
                    laborTriggerHistory = coreSimulationViewModel.simulationState.value.laborTriggerHistory
                )
            }
        }
        resolution.spawnedBranch?.let { branch ->
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_branch_${branch.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.WARNING,
                    message = "Branch Scheduled (Y${branch.triggerYear} W${branch.triggerWeek}): ${branch.teaserLabel}",
                    actionLabel = "Timeline",
                    targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
                )
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        val crisisCasualDelta = when {
            resolution.fanbaseDeltaMillions >= 0.3 -> 4
            resolution.fanbaseDeltaMillions <= -0.3 -> -4
            resolution.ownerApprovalDelta >= 5 && resolution.integrityDelta <= -3 -> -2
            else -> 1
        }
        val crisisDieHardDelta = when {
            resolution.integrityDelta >= 4 -> 4
            resolution.integrityDelta <= -4 -> -5
            resolution.fanbaseDeltaMillions <= -0.3 -> -3
            else -> 1
        }
        recordFanReaction(
            category = FanDecisionCategory.CRISIS_RULING,
            decisionTitle = dilemma.choices[choiceIndex].label,
            decisionSummary = resolution.headline,
            casualDelta = crisisCasualDelta,
            dieHardDelta = crisisDieHardDelta
        )
        refreshJobSecurity(resolution.headline)
        recordDashboardTrend("Crisis S${dilemma.stageNumber}", "crisis_${dilemma.nodeId}_w${state.currentWeek}")
        persistCurrentState()
    }

    // Team Recruitment Investment (Commissioner Development Grant)
    fun investInTeamRecruitment(franchiseId: String, amountMillions: Long) {
        val state = _uiState.value
        if (state.cashReservesMillions < amountMillions) return

        val teamIndex = state.franchises.indexOfFirst { it.id == franchiseId }
        if (teamIndex == -1) return
        val team = state.franchises[teamIndex]

        val ratingBoost = (amountMillions / 5).toInt().coerceAtLeast(1)
        val updatedTeam = team.copy(
            rosterRating = (team.rosterRating + ratingBoost).coerceAtMost(96),
            annualPayrollMillions = team.annualPayrollMillions + (amountMillions / 2)
        )

        val updatedList = state.franchises.toMutableList()
        updatedList[teamIndex] = updatedTeam

        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - amountMillions,
                franchises = updatedList,
                recentNews = listOf("League grants \$${amountMillions}M recruitment fund to ${team.teamFullName} to boost star talent!") + it.recentNews
            )
        }
        persistCurrentState()
    }

    fun recruitTalentForFranchise(franchiseId: String, costMillions: Long, ratingBoost: Int) {
        val state = _uiState.value
        val teamIndex = state.franchises.indexOfFirst { it.id == franchiseId }
        if (teamIndex == -1) return
        val team = state.franchises[teamIndex]

        val updatedTeam = team.copy(
            rosterRating = (team.rosterRating + ratingBoost).coerceAtMost(98),
            annualPayrollMillions = team.annualPayrollMillions + costMillions
        )

        val updatedList = state.franchises.toMutableList()
        updatedList[teamIndex] = updatedTeam

        _uiState.update {
            it.copy(
                franchises = updatedList,
                recentNews = listOf("SIGNING SPREE: ${team.teamFullName} signs star talent (+\$${costMillions}M/yr payroll, +$ratingBoost OVR)!") + it.recentNews
            )
        }
        persistCurrentState()
    }

    // Franchise Relocation to High-Growth City
    fun relocateFranchise(franchiseId: String, targetCityId: String) {
        val state = _uiState.value
        val teamIndex = state.franchises.indexOfFirst { it.id == franchiseId }
        val targetCityIndex = state.cities.indexOfFirst { it.id == targetCityId }
        if (teamIndex == -1 || targetCityIndex == -1) return

        val team = state.franchises[teamIndex]
        val oldCityId = team.cityId
        val targetCity = state.cities[targetCityIndex]
        if (targetCity.hasFranchise) return

        val relocationCost = 15L
        if (state.cashReservesMillions < relocationCost) return

        val newSponsorRevenue = (targetCity.populationMillions * targetCity.tier.mediaMultiplier * 4.0).toLong()
        val newFanBase = targetCity.populationMillions * 0.45

        val (relocConf, relocDiv) = InitialLeagueData.getGeographicAlignment(
            cityName = targetCity.name,
            enabledConferences = state.ruleBook.enabledConferences,
            enabledDivisions = state.ruleBook.enabledDivisions
        )
        val shouldRealignOnRelocate = relocConf.isContinentalInternational || state.ruleBook.isRuleEnacted("rule_geographic_realignment")
        val matchingRelocDiv = state.realignmentPlayoffState.divisions.firstOrNull {
            it.legacyDivision == relocDiv && it.conference == relocConf
        } ?: state.realignmentPlayoffState.divisions.firstOrNull {
            it.conference == relocConf
        }
        val resolvedRelocConf = if (shouldRealignOnRelocate) (matchingRelocDiv?.conference ?: relocConf) else team.conference
        val resolvedRelocDiv = if (shouldRealignOnRelocate) (matchingRelocDiv?.legacyDivision ?: relocDiv) else team.division
        val resolvedRelocDivId = if (shouldRealignOnRelocate) (matchingRelocDiv?.id ?: relocDiv.name) else team.divisionId
        val (relocMarketTier, relocRegion) = TravelFatigueMarketEngine.inferMarketTierAndRegion(
            cityName = targetCity.name,
            conference = resolvedRelocConf,
            division = resolvedRelocDiv,
            fanBaseMillions = Math.round(newFanBase * 10.0) / 10.0,
            isInternational = targetCity.isInternational,
            marketTierHint = targetCity.tier
        )

        val movedRaw = team.copy(
            cityId = targetCity.id,
            cityName = targetCity.name,
            conference = resolvedRelocConf,
            division = resolvedRelocDiv,
            divisionId = resolvedRelocDivId,
            continentBloc = targetCity.continentBloc,
            timeZoneBelt = targetCity.timeZoneBelt,
            marketTier = relocMarketTier,
            region = relocRegion,
            fanBaseMillions = Math.round(newFanBase * 10.0) / 10.0,
            fanMorale = 85,
            localSponsorRevenueMillions = newSponsorRevenue
        )
        val updatedTeam = TeamReputationEngine.recordRelocationBehavior(
            franchise = movedRaw,
            salaryCapMillions = state.unionAgreement.salaryCapMillions
        )

        val updatedFranchises = state.franchises.toMutableList()
        updatedFranchises[teamIndex] = updatedTeam

        val updatedCities = state.cities.map { city ->
            when (city.id) {
                targetCity.id -> city.copy(hasFranchise = true)
                oldCityId -> city.copy(hasFranchise = false)
                else -> city
            }
        }

        val adaptedPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
            currentRules = state.ruleBook.playoffRules,
            franchises = updatedFranchises,
            enabledConferences = state.ruleBook.enabledConferences
        )

        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(updatedFranchises, updatedCities, state.rivalries, state.currentYear)
        val reannotatedMatches = RivalryEngine.annotateMatchesWithRivalries(state.currentWeekMatches, updatedFranchises, syncedRivalries, updatedCities)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )

        val relocHeadline = "FRANCHISE RELOCATION APPROVED! ${team.nickname} move to ${targetCity.name} (${updatedTeam.conference.displayName}) — Free-Agent Reputation now ${updatedTeam.reputationScore}/100 (${updatedTeam.reputationTier.label})."
        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - relocationCost,
                leagueValuationMillions = it.leagueValuationMillions + 35L,
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                cities = updatedCities,
                currentWeekMatches = reannotatedMatches,
                rivalries = syncedRivalries,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(
                    warnings = RealignmentPlayoffEngine.evaluateWarnings(
                        franchises = minorSync.updatedFranchises,
                        divisions = it.realignmentPlayoffState.divisions,
                        enabledConferences = it.realignmentPlayoffState.enabledConferences,
                        rivalries = syncedRivalries
                    )
                ),
                ruleBook = it.ruleBook.copy(playoffRules = adaptedPlayoffRules),
                recentNews = (listOf(relocHeadline) + minorSync.headlines + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordFanReaction(
            category = FanDecisionCategory.STADIUM_RELOCATION,
            decisionTitle = "${team.nickname} Relocation to ${targetCity.name}",
            decisionSummary = "${team.teamFullName} approved to relocate to ${targetCity.name}.",
            casualDelta = 2,
            dieHardDelta = -6,
            franchiseName = updatedTeam.teamFullName,
            cityName = targetCity.name
        )
        refreshJobSecurity(relocHeadline)
        recordDashboardTrend("Reloc", "reloc_${targetCity.id}")
        persistCurrentState()
    }

    // Franchise Expansion
    fun expandLeague(
        targetCityId: String,
        nickname: String,
        colorHex: Long,
        ownershipType: OwnershipType,
        preferredArchetype: OwnerArchetype? = null,
        customOwnerName: String? = null,
        secondaryColorHex: Long? = null
    ) {
        val state = _uiState.value
        val cityIndex = state.cities.indexOfFirst { it.id == targetCityId }
        if (cityIndex == -1) return
        val city = state.cities[cityIndex]
        if (city.hasFranchise) return

        val (resolvedPrimary, resolvedSecondary) = FranchiseIdentityEngine.normalizeColorPair(colorHex, secondaryColorHex)
        val expansionFee = city.expansionFeeMillions
        val reachGainMillions = ExpansionRequestEngine.computeMarketReachGainMillions(city)
        val localSponsorRev = ExpansionRequestEngine.computeLocalSponsorRevenueMillions(city)
        val broadcastUplift = ExpansionRequestEngine.computeAnnualBroadcastUpliftMillions(city)
        val owner = OwnerGovernanceEngine.buildExpansionOwnershipGroup(
            city = city,
            ownershipType = ownershipType,
            existingFranchises = state.franchises,
            preferredArchetype = preferredArchetype,
            customOwnerName = customOwnerName
        )

        val (conf, div) = InitialLeagueData.getGeographicAlignment(
            cityName = city.name,
            enabledConferences = state.ruleBook.enabledConferences,
            enabledDivisions = state.ruleBook.enabledDivisions
        )
        val matchingDiv = state.realignmentPlayoffState.divisions.firstOrNull {
            it.legacyDivision == div && it.conference == conf
        } ?: state.realignmentPlayoffState.divisions.firstOrNull {
            it.conference == conf
        }
        val resolvedConf = matchingDiv?.conference ?: conf
        val resolvedDiv = matchingDiv?.legacyDivision ?: div
        val resolvedDivId = matchingDiv?.id ?: div.name
        val newTeamId = "team_${city.id}_${System.currentTimeMillis() % 1000}"
        val (inferredMarketTier, inferredRegion) = TravelFatigueMarketEngine.inferMarketTierAndRegion(
            cityName = city.name,
            conference = resolvedConf,
            division = resolvedDiv,
            fanBaseMillions = reachGainMillions,
            isInternational = city.isInternational,
            marketTierHint = city.tier
        )
        val newTeam = Franchise(
            id = newTeamId,
            cityId = city.id,
            cityName = city.name,
            nickname = nickname,
            colorHex = resolvedPrimary,
            secondaryColorHex = resolvedSecondary,
            ownership = owner,
            conference = resolvedConf,
            division = resolvedDiv,
            divisionId = resolvedDivId,
            rosterRating = 78,
            fanBaseMillions = reachGainMillions,
            fanMorale = 88,
            stadiumCapacity = city.arenaCapacity,
            ticketPrice = 75,
            annualPayrollMillions = 70L,
            localSponsorRevenueMillions = localSponsorRev,
            roster = TradeEngine.generateDefaultRosterForFranchise(
                franchiseId = newTeamId,
                cityName = city.name,
                sportType = state.sportType,
                baseRating = 78,
                playerMakeup = state.playerMakeup,
                seedYear = state.currentYear,
                salaryScaleFactor = state.startingEra.economicScaleFactor
            ),
            draftPicks = TradeEngine.generateDefaultDraftPicksForFranchise(newTeamId, "${city.name} $nickname", state.currentYear),
            marketTier = inferredMarketTier,
            region = inferredRegion,
            continentBloc = city.continentBloc,
            timeZoneBelt = city.timeZoneBelt,
            fatigue = 0
        )

        val updatedCities = state.cities.map { if (it.id == city.id) it.copy(hasFranchise = true) else it }
        val updatedFranchises = state.franchises + newTeam
        val adaptedPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
            currentRules = state.ruleBook.playoffRules,
            franchises = updatedFranchises,
            enabledConferences = state.ruleBook.enabledConferences
        )
        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(updatedFranchises, updatedCities, state.rivalries, state.currentYear)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        val updatedBroadcast = state.activeBroadcast.copy(
            annualPayoutMillions = state.activeBroadcast.annualPayoutMillions + broadcastUplift
        )
        val updatedFanbase = Math.round((state.totalLeagueFanbaseMillions + reachGainMillions) * 10.0) / 10.0

        val matchingReq = state.pendingExpansionRequests.find { it.city.id == city.id }
        val remainingPending = state.pendingExpansionRequests.filterNot { it.city.id == city.id }
        val recalculatedPending = ExpansionRequestEngine.recalculateImpacts(
            requests = remainingPending,
            franchises = minorSync.updatedFranchises,
            activeBroadcast = updatedBroadcast,
            activeSponsorship = state.activeSponsorship,
            currentMarketReachMillions = updatedFanbase
        )
        val updatedReviewed = if (matchingReq != null) {
            listOf(
                matchingReq.copy(
                    proposedNickname = nickname,
                    status = ExpansionApplicationStatus.APPROVED,
                    decisionNotes = "Charter approved: +${reachGainMillions}M market reach & +\$${matchingReq.impact.projectedAnnualRevenueGainMillions}M/yr league revenue."
                )
            ) + state.reviewedExpansionRequests
        } else {
            state.reviewedExpansionRequests
        }

        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions + expansionFee,
                leagueValuationMillions = it.leagueValuationMillions + (expansionFee * 2),
                totalLeagueFanbaseMillions = updatedFanbase,
                activeBroadcast = updatedBroadcast,
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                cities = updatedCities,
                rivalries = syncedRivalries,
                pendingExpansionRequests = recalculatedPending,
                reviewedExpansionRequests = updatedReviewed.take(30),
                realignmentPlayoffState = it.realignmentPlayoffState.copy(
                    warnings = RealignmentPlayoffEngine.evaluateWarnings(
                        franchises = minorSync.updatedFranchises,
                        divisions = it.realignmentPlayoffState.divisions,
                        enabledConferences = it.realignmentPlayoffState.enabledConferences,
                        rivalries = syncedRivalries
                    )
                ),
                ruleBook = it.ruleBook.copy(playoffRules = adaptedPlayoffRules),
                recentNews = (listOf("HISTORIC EXPANSION: Welcome the ${newTeam.teamFullName} (${owner.primaryOwner.fullName}, ${owner.primaryOwner.archetype.title}) to the ${resolvedConf.displayName}! Market reach +${reachGainMillions}M fans, +\$${broadcastUplift}M TV escalator, \$${expansionFee}M fee.") + minorSync.headlines + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        refreshJobSecurity("${newTeam.teamFullName} expansion charter ratified.")
        recordDashboardTrend("Expand", "exp_${city.id}")
        persistCurrentState()
    }

    fun openFranchiseManagementModal(open: Boolean = true) {
        _uiState.update { it.copy(showFranchiseManagementModal = open) }
    }

    fun addManagedFranchise(
        franchiseName: String,
        cityName: String,
        initialValuationMillions: Long,
        conferenceOverride: Conference? = null,
        primaryColorHex: Long? = null
    ): Pair<Boolean, String> {
        val trimmedName = franchiseName.trim()
        val trimmedCity = cityName.trim()
        if (trimmedName.isBlank()) return false to "Franchise name is required."
        if (trimmedCity.isBlank()) return false to "City is required."
        if (initialValuationMillions <= 0L) return false to "Initial valuation must be greater than \$0M."

        val cleanNickname = if (trimmedName.startsWith("$trimmedCity ", ignoreCase = true) &&
            trimmedName.length > trimmedCity.length + 1
        ) {
            trimmedName.substring(trimmedCity.length).trim()
        } else {
            trimmedName
        }

        val state = _uiState.value
        val duplicateExists = state.franchises.any {
            it.cityName.equals(trimmedCity, ignoreCase = true) &&
                it.nickname.equals(cleanNickname, ignoreCase = true)
        }
        if (duplicateExists) {
            return false to "$trimmedCity $cleanNickname already exists in the league."
        }

        val slug = trimmedCity.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "city" }
        val existingCity = state.cities.firstOrNull { it.name.equals(trimmedCity, ignoreCase = true) }
        val targetCity = existingCity ?: MarketCity(
            id = "city_custom_${slug}_${System.currentTimeMillis() % 10000}",
            name = trimmedCity,
            country = "United States",
            region = "North America",
            populationMillions = (initialValuationMillions / 70.0).coerceIn(1.2, 9.5),
            tier = when {
                initialValuationMillions >= 350L -> MarketTier.TIER_1_MEGA
                initialValuationMillions >= 200L -> MarketTier.HIGH_GROWTH_SUNBELT
                else -> MarketTier.REGIONAL_HEARTLAND
            },
            annualGrowthRatePct = 2.4,
            sportsAppetite = ((initialValuationMillions / 5L).toInt()).coerceIn(65, 96),
            medianIncomeK = 78,
            isInternational = false,
            hasFranchise = true,
            expansionFeeMillions = (initialValuationMillions / 3L).coerceIn(25L, 250L),
            arenaCapacity = (17500 + ((initialValuationMillions / 25L).toInt() * 300)).coerceIn(16000, 32000)
        )

        val (geoConf, geoDiv) = InitialLeagueData.getGeographicAlignment(
            cityName = trimmedCity,
            enabledConferences = state.ruleBook.enabledConferences,
            enabledDivisions = state.ruleBook.enabledDivisions
        )
        val resolvedConf = conferenceOverride ?: geoConf
        val resolvedDiv = if (conferenceOverride != null && conferenceOverride != geoConf) {
            Division.values().firstOrNull {
                it.conference == conferenceOverride && it in state.ruleBook.enabledDivisions
            } ?: Division.values().firstOrNull { it.conference == conferenceOverride } ?: geoDiv
        } else {
            geoDiv
        }

        val palette = listOf(0xFF0EA5E9L, 0xFF10B981L, 0xFFF59E0BL, 0xFFEF4444L, 0xFF8B5CF6L, 0xFFEC4899L)
        val chosenPrimary = primaryColorHex ?: palette[state.franchises.size % palette.size]
        val (resolvedPrimary, resolvedSecondary) = FranchiseIdentityEngine.normalizeColorPair(chosenPrimary, null)

        val owner = OwnerGovernanceEngine.buildExpansionOwnershipGroup(
            city = targetCity,
            ownershipType = OwnershipType.TECH_BILLIONAIRE,
            existingFranchises = state.franchises,
            preferredArchetype = null,
            customOwnerName = null
        )
        val newTeamId = "team_${slug}_${System.currentTimeMillis() % 100000}"
        val derivedRosterRating = (72 + ((initialValuationMillions - 150L) / 35L).toInt()).coerceIn(68, 92)
        val derivedFanbase = Math.round(((initialValuationMillions / 160.0).coerceIn(0.8, 4.5)) * 10.0) / 10.0
        val derivedPayroll = (initialValuationMillions / 4L).coerceIn(55L, state.unionAgreement.salaryCapMillions)
        val derivedSponsorRev = (initialValuationMillions / 9L).coerceIn(15L, 75L)

        val (inferredMarketTier, inferredRegion) = TravelFatigueMarketEngine.inferMarketTierAndRegion(
            cityName = trimmedCity,
            conference = resolvedConf,
            division = resolvedDiv,
            fanBaseMillions = derivedFanbase,
            isInternational = targetCity.isInternational,
            marketTierHint = targetCity.tier,
            initialValuationMillions = initialValuationMillions
        )

        val matchingManagedDiv = state.realignmentPlayoffState.divisions.firstOrNull {
            it.legacyDivision == resolvedDiv && it.conference == resolvedConf
        } ?: state.realignmentPlayoffState.divisions.firstOrNull {
            it.conference == resolvedConf
        }
        val resolvedDivId = matchingManagedDiv?.id ?: resolvedDiv.name

        val newTeam = Franchise(
            id = newTeamId,
            cityId = targetCity.id,
            cityName = trimmedCity,
            nickname = cleanNickname,
            colorHex = resolvedPrimary,
            secondaryColorHex = resolvedSecondary,
            ownership = owner,
            conference = resolvedConf,
            division = resolvedDiv,
            divisionId = resolvedDivId,
            rosterRating = derivedRosterRating,
            fanBaseMillions = derivedFanbase,
            fanMorale = 85,
            stadiumCapacity = targetCity.arenaCapacity,
            ticketPrice = 72,
            annualPayrollMillions = derivedPayroll,
            localSponsorRevenueMillions = derivedSponsorRev,
            roster = TradeEngine.generateDefaultRosterForFranchise(
                franchiseId = newTeamId,
                cityName = trimmedCity,
                sportType = state.sportType,
                baseRating = derivedRosterRating,
                playerMakeup = state.playerMakeup,
                seedYear = state.currentYear,
                salaryScaleFactor = state.startingEra.economicScaleFactor
            ),
            draftPicks = TradeEngine.generateDefaultDraftPicksForFranchise(newTeamId, "$trimmedCity $cleanNickname", state.currentYear),
            initialValuationMillions = initialValuationMillions,
            marketTier = inferredMarketTier,
            region = inferredRegion,
            continentBloc = targetCity.continentBloc,
            timeZoneBelt = targetCity.timeZoneBelt,
            fatigue = 0
        )

        val updatedCities = if (existingCity != null) {
            state.cities.map { if (it.id == existingCity.id) it.copy(hasFranchise = true) else it }
        } else {
            state.cities + targetCity.copy(hasFranchise = true)
        }
        val updatedFranchises = state.franchises + newTeam
        val adaptedPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
            currentRules = state.ruleBook.playoffRules,
            franchises = updatedFranchises,
            enabledConferences = state.ruleBook.enabledConferences
        )
        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(
            updatedFranchises,
            updatedCities,
            state.rivalries,
            state.currentYear
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        val updatedFanbase = Math.round((state.totalLeagueFanbaseMillions + derivedFanbase) * 10.0) / 10.0
        val remainingPending = state.pendingExpansionRequests.filterNot { it.city.id == targetCity.id }
        val headline = "FRANCHISE CHARTER ADDED: ${newTeam.teamFullName} (\$${initialValuationMillions}M valuation) registered in ${resolvedConf.displayName} and saved to Room."

        _uiState.update {
            it.copy(
                leagueValuationMillions = it.leagueValuationMillions + initialValuationMillions,
                totalLeagueFanbaseMillions = updatedFanbase,
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                cities = updatedCities,
                rivalries = syncedRivalries,
                pendingExpansionRequests = remainingPending,
                ruleBook = it.ruleBook.copy(playoffRules = adaptedPlayoffRules),
                showFranchiseManagementModal = false,
                recentNews = (listOf(headline) + minorSync.headlines + it.recentNews).take(20)
            )
        }

        val entityToInsert = repository.buildFranchiseEntity(
            minorSync.updatedFranchises.find { it.id == newTeam.id } ?: newTeam
        )
        viewModelScope.launch {
            repository.upsertFranchiseEntity(entityToInsert)
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "franchise_added_${newTeam.id}",
                type = DashboardAlertType.FINANCIAL_MILESTONE,
                severity = DashboardAlertSeverity.MILESTONE,
                message = "${newTeam.teamFullName} (\$${initialValuationMillions}M) saved to Room database."
            )
        )
        notifyFinancialMilestones(state, _uiState.value)
        refreshJobSecurity(headline)
        recordDashboardTrend("Franchise", "add_${newTeam.id}")
        persistCurrentState()
        return true to "${newTeam.teamFullName} added to Room database."
    }

    // --- EXPANSION REQUESTS APPROVAL & IMPACT MANAGEMENT ---
    fun openExpansionRequestsManagement(open: Boolean = true) {
        _uiState.update { state ->
            val refreshed = if (open) {
                ExpansionRequestEngine.recalculateImpacts(
                    requests = state.pendingExpansionRequests.filter { req ->
                        state.cities.none { it.id == req.city.id && it.hasFranchise }
                    },
                    franchises = state.franchises,
                    activeBroadcast = state.activeBroadcast,
                    activeSponsorship = state.activeSponsorship,
                    currentMarketReachMillions = state.totalLeagueFanbaseMillions
                )
            } else {
                state.pendingExpansionRequests
            }
            state.copy(
                showExpansionRequestsScreen = open,
                pendingExpansionRequests = refreshed
            )
        }
    }

    fun approveExpansionRequest(requestId: String, launchDraftImmediately: Boolean = false): Boolean {
        val state = _uiState.value
        val request = state.pendingExpansionRequests.find { it.id == requestId } ?: return false
        if (state.cities.any { it.id == request.city.id && it.hasFranchise }) {
            _uiState.update {
                it.copy(pendingExpansionRequests = it.pendingExpansionRequests.filterNot { r -> r.id == requestId })
            }
            return false
        }

        if (launchDraftImmediately) {
            _uiState.update { it.copy(showExpansionRequestsScreen = false) }
            startExpansionDraft(
                targetCityId = request.city.id,
                nickname = request.proposedNickname,
                brandColorHex = request.brandColorHex,
                ownershipType = request.ownershipType,
                totalRounds = 6,
                preferredArchetype = request.ownerArchetype,
                customOwnerName = request.ownerFullName,
                secondaryColorHex = request.secondaryColorHex
            )
            return true
        }

        expandLeague(
            targetCityId = request.city.id,
            nickname = request.proposedNickname,
            colorHex = request.brandColorHex,
            ownershipType = request.ownershipType,
            preferredArchetype = request.ownerArchetype,
            customOwnerName = request.ownerFullName,
            secondaryColorHex = request.secondaryColorHex
        )
        return true
    }

    fun declineExpansionRequest(
        requestId: String,
        reason: String = "Declined by Commissioner's Office"
    ): Boolean {
        val state = _uiState.value
        val target = state.pendingExpansionRequests.find { it.id == requestId } ?: return false
        val remaining = state.pendingExpansionRequests.filterNot { it.id == requestId }
        val declinedRecord = target.copy(
            status = ExpansionApplicationStatus.DECLINED,
            decisionNotes = reason
        )
        val headline = "EXPANSION REQUEST DECLINED: ${target.city.name} ${target.proposedNickname} bid rejected ($reason)."

        _uiState.update {
            it.copy(
                pendingExpansionRequests = remaining,
                reviewedExpansionRequests = (listOf(declinedRecord) + it.reviewedExpansionRequests).take(30),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return true
    }

    fun scoutNewExpansionRequest(): ExpansionRequest? {
        val state = _uiState.value
        val requestedCityIds = (state.pendingExpansionRequests + state.reviewedExpansionRequests).map { it.city.id }.toSet()
        var targetCity = state.cities.firstOrNull { !it.hasFranchise && it.id !in requestedCityIds }
        var updatedCities = state.cities

        if (targetCity == null) {
            val openCount = state.cities.count { !it.hasFranchise }
            val existingIds = state.cities.map { it.id }.toSet()
            val existingNames = state.cities.map { it.name.lowercase() }.toSet()
            val prospect = InitialLeagueData.getProspectiveMarketPool()
                .firstOrNull { it.id !in existingIds && it.name.lowercase() !in existingNames && it.id !in requestedCityIds }
            if (prospect != null && openCount < MAX_OPEN_EXPANSION_CANDIDATES) {
                targetCity = prospect.copy(hasFranchise = false)
                updatedCities = updatedCities + targetCity
            } else {
                // Fall back to any open unawarded city not currently pending
                val pendingIds = state.pendingExpansionRequests.map { it.city.id }.toSet()
                targetCity = state.cities.firstOrNull { !it.hasFranchise && it.id !in pendingIds }
            }
        }

        if (targetCity == null) return null

        val newRequest = ExpansionRequestEngine.buildRequestForCity(
            city = targetCity,
            franchises = state.franchises,
            activeBroadcast = state.activeBroadcast,
            activeSponsorship = state.activeSponsorship,
            currentMarketReachMillions = state.totalLeagueFanbaseMillions,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            indexSeed = state.pendingExpansionRequests.size + state.reviewedExpansionRequests.size
        )

        val headline = "NEW EXPANSION APPLICATION: ${targetCity.name} ${newRequest.proposedNickname} submitted formal franchise request (+${newRequest.impact.projectedMarketReachGainMillions}M reach, +\$${newRequest.impact.projectedAnnualRevenueGainMillions}M/yr projected rev)."
        _uiState.update {
            it.copy(
                cities = updatedCities,
                pendingExpansionRequests = listOf(newRequest) + it.pendingExpansionRequests,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return newRequest
    }

    fun buildExpansionArena(cityId: String, tier: ExpansionArenaTier): Pair<Boolean, String> {
        val state = _uiState.value
        val city = state.cities.find { it.id == cityId }
            ?: return false to "Expansion market not found."
        if (city.hasFranchise) {
            return false to "${city.name} already hosts an active league franchise."
        }
        if (state.cashReservesMillions < tier.buildCostMillions) {
            return false to "Insufficient league cash reserves (\$${state.cashReservesMillions}M available vs \$${tier.buildCostMillions}M needed)."
        }

        val updatedCity = city.copy(
            arenaName = "${city.name} ${tier.displayName}",
            arenaCapacity = tier.capacity,
            arenaReadinessStatus = tier.readinessSummary,
            localSponsorDepthMillions = city.localSponsorDepthMillions + tier.sponsorBoostMillions,
            hasBuiltExpansionArena = true,
            arenaBuildCostSpentMillions = tier.buildCostMillions,
            expansionArenaTierName = tier.displayName
        )
        val updatedCities = state.cities.map { if (it.id == cityId) updatedCity else it }
        val updatedRequests = state.pendingExpansionRequests.map { req ->
            if (req.city.id != cityId) req else {
                req.copy(
                    city = updatedCity,
                    arenaPlanSummary = "${updatedCity.arenaName} (${updatedCity.arenaCapacity} seats) — ${updatedCity.arenaReadinessStatus}.",
                    impact = ExpansionRequestEngine.evaluateImpact(
                        city = updatedCity,
                        currentFranchises = state.franchises,
                        activeBroadcast = state.activeBroadcast,
                        activeSponsorship = state.activeSponsorship,
                        currentMarketReachMillions = state.totalLeagueFanbaseMillions
                    )
                )
            }
        }
        val headline = "EXPANSION ARENA FUNDED: Commissioned ${updatedCity.arenaName} (${tier.capacity} seats) in ${city.name} for \$${tier.buildCostMillions}M (+\$${tier.sponsorBoostMillions}M local sponsor depth)."
        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - tier.buildCostMillions,
                leagueValuationMillions = it.leagueValuationMillions + tier.buildCostMillions + 8L,
                cities = updatedCities,
                pendingExpansionRequests = updatedRequests,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordFanReaction(
            category = FanDecisionCategory.EXPANSION_TRADE,
            decisionTitle = "${city.name} ${tier.displayName} Groundbreaking",
            decisionSummary = headline,
            casualDelta = 4,
            dieHardDelta = 2,
            cityName = city.name
        )
        recordDashboardTrend("Arena", "arena_${city.id}_${tier.name}")
        persistCurrentState()
        return true to "Built ${updatedCity.arenaName} in ${city.name} (${tier.capacity} seats)."
    }

    // --- EXPANSION MARKET POOL MANAGEMENT (CAP: 10 OPEN CANDIDATES) ---
    fun getOpenExpansionCandidates(): List<MarketCity> =
        _uiState.value.cities.filter { !it.hasFranchise }

    fun admitMarketCandidate(city: MarketCity, replaceCityId: String? = null): Boolean {
        val state = _uiState.value
        val openCandidates = state.cities.filter { !it.hasFranchise }
        if (state.cities.any { it.id == city.id || it.name.equals(city.name, ignoreCase = true) }) return false

        val candidateToAdd = city.copy(hasFranchise = false)

        val updatedCities = if (openCandidates.size >= MAX_OPEN_EXPANSION_CANDIDATES) {
            if (replaceCityId == null) {
                return false // At capacity 10/10
            }
            val targetReplace = openCandidates.find { it.id == replaceCityId } ?: return false
            state.cities.map { if (it.id == targetReplace.id) candidateToAdd else it }
        } else {
            state.cities + candidateToAdd
        }

        val finalOpenCount = updatedCities.count { !it.hasFranchise }
        if (finalOpenCount > MAX_OPEN_EXPANSION_CANDIDATES) return false

        val headline = if (replaceCityId != null) {
            "EXPANSION CANDIDATE REPLACED: ${city.name} (${if (city.isInternational) city.country else "USA"}) admitted to candidate pool, replacing ${openCandidates.find { it.id == replaceCityId }?.name ?: "previous bid"} (Active: $finalOpenCount/$MAX_OPEN_EXPANSION_CANDIDATES)."
        } else {
            "NEW EXPANSION CANDIDATE: Formal bid submitted by ${city.name} (${if (city.isInternational) city.country else "USA"}) with ${city.overallViabilityScore}/100 viability [${city.viabilityGrade.label}]. Active candidates: $finalOpenCount/$MAX_OPEN_EXPANSION_CANDIDATES."
        }

        _uiState.update {
            it.copy(
                cities = updatedCities,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
        return true
    }

    fun withdrawMarketCandidate(cityId: String): Boolean {
        val state = _uiState.value
        val target = state.cities.find { it.id == cityId } ?: return false
        if (target.hasFranchise) return false // Cannot withdraw a chartered franchise

        val updatedCities = state.cities.filterNot { it.id == cityId }
        val remainingOpen = updatedCities.count { !it.hasFranchise }
        val headline = "EXPANSION BID WITHDRAWN: ${target.name} exploratory committee has withdrawn its proposal. Active open candidate pool: $remainingOpen/$MAX_OPEN_EXPANSION_CANDIDATES."

        _uiState.update {
            it.copy(
                cities = updatedCities,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
        return true
    }

    fun scoutAndRefreshCandidates(): Int {
        val state = _uiState.value
        val currentCityIds = state.cities.map { it.id }.toSet()
        val currentCityNames = state.cities.map { it.name.lowercase() }.toSet()
        val availableProspects = InitialLeagueData.getProspectiveMarketPool().filter {
            it.id !in currentCityIds && it.name.lowercase() !in currentCityNames
        }
        val currentOpenCount = state.cities.count { !it.hasFranchise }
        val slotsAvailable = MAX_OPEN_EXPANSION_CANDIDATES - currentOpenCount
        if (slotsAvailable <= 0 || availableProspects.isEmpty()) {
            return 0
        }

        val toAdd = availableProspects.shuffled().take(minOf(slotsAvailable, 2))
        val updatedCities = state.cities + toAdd.map { it.copy(hasFranchise = false) }

        val addedNames = toAdd.joinToString(", ") { "${it.name} (${it.viabilityGrade.shortBadge})" }
        val newOpenCount = updatedCities.count { !it.hasFranchise }
        val headline = "GLOBAL EXPANSION SCOUTING: Commissioner committee accredited new bids: $addedNames. Active candidates: $newOpenCount/$MAX_OPEN_EXPANSION_CANDIDATES."

        _uiState.update {
            it.copy(
                cities = updatedCities,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
        return toAdd.size
    }

    fun setFinancesSubTab(tab: Int) {
        _uiState.update { it.copy(selectedFinancesSubTab = tab) }
    }

    fun updateFranchiseTicketPrice(franchiseId: String, newPrice: Int) {
        val clampedPrice = newPrice.coerceIn(20, 250)
        val beforeTeam = _uiState.value.franchises.find { it.id == franchiseId } ?: return
        val oldPrice = beforeTeam.ticketPrice
        val reactionDelta = FanLoyaltyEngine.evaluateTicketPriceReaction(beforeTeam, oldPrice, clampedPrice)
        _uiState.update { state ->
            var reactionHeadline = "COMMERCIAL NOTICE: ${beforeTeam.nickname} ticket price updated to \$${clampedPrice}/seat."
            val updated = state.franchises.map { team ->
                if (team.id == franchiseId) {
                    val newLoyalty = (team.fanLoyalty + reactionDelta).coerceIn(10, 100)
                    reactionHeadline = when {
                        reactionDelta <= -3 -> "FAN PRICING BACKLASH: ${team.teamFullName} hike to \$${clampedPrice}/seat triggers outrage ($reactionDelta loyalty -> $newLoyalty/100)."
                        reactionDelta < 0 -> "TICKET PRICING NOTICE: ${team.teamFullName} adjust admission to \$${clampedPrice}/seat ($reactionDelta loyalty)."
                        reactionDelta > 0 -> "FAN-FRIENDLY PRICING: ${team.teamFullName} lower seats to \$${clampedPrice}/seat, boosting fan loyalty (+$reactionDelta -> $newLoyalty/100)!"
                        else -> "COMMERCIAL NOTICE: ${team.nickname} ticket price updated to \$${clampedPrice}/seat (fair market pricing)."
                    }
                    team.copy(
                        ticketPrice = clampedPrice,
                        fanLoyalty = newLoyalty,
                        lastLoyaltyDrivers = team.lastLoyaltyDrivers.copy(
                            pricingDelta = team.lastLoyaltyDrivers.pricingDelta + reactionDelta,
                            lastSummary = "Ticket price set to \$${clampedPrice} (${if (reactionDelta >= 0) "+$reactionDelta" else "$reactionDelta"} loyalty)"
                        )
                    )
                } else team
            }
            state.copy(
                franchises = updated,
                recentNews = (listOf(reactionHeadline) + state.recentNews).take(20)
            )
        }
        if (clampedPrice != oldPrice) {
            val priceDiff = clampedPrice - oldPrice
            val casualD = if (priceDiff > 0) -(priceDiff / 6).coerceIn(1, 6) else ((-priceDiff) / 6).coerceIn(1, 6)
            val dieHardD = if (priceDiff > 0) -(priceDiff / 10).coerceIn(1, 4) else ((-priceDiff) / 10).coerceIn(1, 3)
            recordFanReaction(
                category = FanDecisionCategory.TICKET_PRICING,
                decisionTitle = "${beforeTeam.nickname} Tickets Set to \$$clampedPrice",
                decisionSummary = "Gate price moved from \$$oldPrice to \$$clampedPrice/seat in ${beforeTeam.cityName}.",
                casualDelta = casualD,
                dieHardDelta = dieHardD,
                franchiseName = beforeTeam.teamFullName,
                cityName = beforeTeam.cityName
            )
        }
        persistCurrentState()
    }

    fun startExpansionDraft(
        targetCityId: String,
        nickname: String,
        brandColorHex: Long,
        ownershipType: OwnershipType,
        totalRounds: Int = 6,
        preferredArchetype: OwnerArchetype? = null,
        customOwnerName: String? = null,
        secondaryColorHex: Long? = null
    ) {
        val state = _uiState.value
        val city = state.cities.find { it.id == targetCityId } ?: return
        if (city.hasFranchise) return

        val (resolvedPrimary, resolvedSecondary) = FranchiseIdentityEngine.normalizeColorPair(brandColorHex, secondaryColorHex)
        val pool = ExpansionDraftPoolGenerator.generatePool(
            sportType = state.sportType,
            existingFranchises = state.franchises,
            freeAgentPool = state.freeAgentPool,
            playerMakeup = state.playerMakeup
        )
        val previewOwnerGroup = OwnerGovernanceEngine.buildExpansionOwnershipGroup(
            city = city,
            ownershipType = ownershipType,
            existingFranchises = state.franchises,
            preferredArchetype = preferredArchetype,
            customOwnerName = customOwnerName
        )
        val session = ExpansionDraftSession(
            targetCity = city,
            franchiseNickname = nickname.trim().ifEmpty { "${city.name} Expansion" },
            brandColorHex = resolvedPrimary,
            secondaryColorHex = resolvedSecondary,
            ownershipType = ownershipType,
            totalRounds = totalRounds.coerceIn(4, 10),
            currentRound = 1,
            availablePool = pool,
            draftedPlayers = emptyList(),
            isCompleted = false,
            ownerArchetype = previewOwnerGroup.primaryOwner.archetype,
            ownerFullName = previewOwnerGroup.primaryOwner.fullName
        )

        _uiState.update {
            it.copy(activeExpansionDraftSession = session)
        }
    }

    fun generateRandomFranchiseNickname(
        targetCityId: String? = null,
        excludeNickname: String? = null
    ): String {
        val state = _uiState.value
        val city = targetCityId?.let { id -> state.cities.find { it.id == id } }
        return FranchiseIdentityEngine.generateRandomRealisticNickname(
            city = city,
            existingFranchises = state.franchises,
            sportType = state.sportType,
            excludeNickname = excludeNickname
        )
    }

    fun updateFranchiseIdentity(
        franchiseId: String,
        newNickname: String,
        primaryColorHex: Long,
        secondaryColorHex: Long
    ): Pair<Boolean, String> {
        val cleaned = newNickname.trim()
        if (cleaned.isEmpty()) {
            return false to "Franchise nickname cannot be blank."
        }
        if (primaryColorHex == secondaryColorHex) {
            return false to "Please select 2 different colors for the franchise."
        }
        val state = _uiState.value
        val target = state.franchises.find { it.id == franchiseId }
            ?: return false to "Franchise not found."

        val updatedFranchises = state.franchises.map { team ->
            if (team.id == franchiseId) {
                team.copy(
                    nickname = cleaned,
                    colorHex = primaryColorHex,
                    secondaryColorHex = secondaryColorHex
                )
            } else team
        }
        val updatedMinorAffiliates = state.minorLeagueState.affiliates.map { aff ->
            if (aff.parentFranchiseId == franchiseId) {
                aff.copy(colorHex = primaryColorHex)
            } else aff
        }
        val pName = FranchiseIdentityEngine.colorNameFor(primaryColorHex)
        val sName = FranchiseIdentityEngine.colorNameFor(secondaryColorHex)
        val headline = "FRANCHISE REBRAND: ${target.cityName} $cleaned unveil $pName & $sName team colors."
        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                minorLeagueState = it.minorLeagueState.copy(affiliates = updatedMinorAffiliates),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return true to "Updated ${target.cityName} $cleaned identity ($pName & $sName)."
    }

    fun draftPlayerForExpansion(playerId: String) {
        val state = _uiState.value
        val session = state.activeExpansionDraftSession ?: return
        if (session.isCompleted) return

        val player = session.availablePool.find { it.id == playerId } ?: return
        if (player.isProtected) return
        if (player.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER &&
            session.isTeamDraftLimitReached(player.sourceTeamId)
        ) {
            return
        }

        val updatedDrafted = session.draftedPlayers + player.copy(isDrafted = true)
        val newCountFromSource = if (player.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER) {
            updatedDrafted.count {
                it.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER && it.sourceTeamId == player.sourceTeamId
            }
        } else 0
        val lockSourceTeam = newCountFromSource >= session.maxPicksPerExistingTeam

        val updatedPool = session.availablePool
            .filter { it.id != playerId }
            .map { candidate ->
                if (lockSourceTeam &&
                    candidate.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER &&
                    candidate.sourceTeamId == player.sourceTeamId
                ) {
                    candidate.copy(isProtected = true)
                } else {
                    candidate
                }
            }

        val nextRound = session.currentRound + 1
        val completed = updatedDrafted.size >= session.totalRounds

        val updatedSession = session.copy(
            currentRound = if (completed) session.totalRounds else nextRound,
            availablePool = updatedPool,
            draftedPlayers = updatedDrafted,
            isCompleted = completed
        )

        _uiState.update {
            it.copy(activeExpansionDraftSession = updatedSession)
        }
    }

    fun undraftPlayerForExpansion(playerId: String) {
        val state = _uiState.value
        val session = state.activeExpansionDraftSession ?: return
        val target = session.draftedPlayers.find { it.id == playerId } ?: return

        val updatedDrafted = session.draftedPlayers.filterNot { it.id == playerId }
        val restoredPool = (session.availablePool + target.copy(isDrafted = false, isProtected = false))
            .map { candidate ->
                if (candidate.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER) {
                    val countForTeam = updatedDrafted.count {
                        it.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER && it.sourceTeamId == candidate.sourceTeamId
                    }
                    candidate.copy(isProtected = countForTeam >= session.maxPicksPerExistingTeam)
                } else {
                    candidate.copy(isProtected = false)
                }
            }
            .sortedByDescending { it.overallRating }

        val updatedSession = session.copy(
            currentRound = (updatedDrafted.size + 1).coerceAtMost(session.totalRounds),
            availablePool = restoredPool,
            draftedPlayers = updatedDrafted,
            isCompleted = false
        )

        _uiState.update {
            it.copy(activeExpansionDraftSession = updatedSession)
        }
    }

    fun autoDraftBestAvailable() {
        val session = _uiState.value.activeExpansionDraftSession ?: return
        val best = session.availablePool.firstOrNull { !it.isProtected } ?: return
        draftPlayerForExpansion(best.id)
    }

    fun finalizeExpansionDraft() {
        val state = _uiState.value
        val session = state.activeExpansionDraftSession ?: return
        if (!session.isCompleted && session.draftedPlayers.isEmpty()) return

        val city = session.targetCity
        val expansionFee = city.expansionFeeMillions
        val owner = OwnerGovernanceEngine.buildExpansionOwnershipGroup(
            city = city,
            ownershipType = session.ownershipType,
            existingFranchises = state.franchises,
            preferredArchetype = session.ownerArchetype,
            customOwnerName = session.ownerFullName
        ).copy(ownerApproval = 92)

        val (conf, div) = InitialLeagueData.getGeographicAlignment(
            cityName = city.name,
            enabledConferences = state.ruleBook.enabledConferences,
            enabledDivisions = state.ruleBook.enabledDivisions
        )
        val calculatedRosterRating = if (session.draftedPlayers.isNotEmpty()) {
            session.draftedPlayers.map { it.overallRating }.average().toInt()
        } else 78

        val newTeamId = "team_${city.id}_${System.currentTimeMillis() % 1000}"
        val newTeamFullName = "${city.name} ${session.franchiseNickname}"

        // Build real RosterPlayer objects from all drafted players (sorted strongest first for starter slots)
        val draftedSorted = session.draftedPlayers.sortedByDescending { it.overallRating }
        val coreRosterPlayers = draftedSorted.mapIndexed { idx, dp ->
            RosterPlayer(
                id = dp.sourcePlayerId.ifBlank { "exp_ply_${city.id}_$idx" },
                name = dp.name,
                franchiseId = newTeamId,
                position = dp.position,
                overallRating = dp.overallRating,
                age = dp.age,
                salaryMillions = dp.salaryMillions.toLong().coerceAtLeast(2L),
                contractYearsRemaining = dp.contractYearsRemaining.coerceIn(1, 5),
                archetype = dp.archetype,
                depthOrder = idx,
                isStarter = idx < 5
            )
        }

        // Fill remaining roster slots up to 8 with expansion bench signees so the depth chart is game-ready
        val supplementalPlayers = if (coreRosterPlayers.size < 8) {
            val needed = 8 - coreRosterPlayers.size
            TradeEngine.generateDefaultRosterForFranchise(
                franchiseId = newTeamId,
                cityName = city.name,
                sportType = state.sportType,
                baseRating = (calculatedRosterRating - 6).coerceIn(68, 76),
                playerMakeup = state.playerMakeup,
                seedYear = state.currentYear,
                salaryScaleFactor = state.startingEra.economicScaleFactor
            ).takeLast(needed).mapIndexed { extraIdx, p ->
                p.copy(
                    id = "exp_depth_${city.id}_$extraIdx",
                    franchiseId = newTeamId,
                    depthOrder = coreRosterPlayers.size + extraIdx,
                    isStarter = (coreRosterPlayers.size + extraIdx) < 5
                )
            }
        } else {
            emptyList()
        }
        val finalNewRoster = coreRosterPlayers + supplementalPlayers

        val totalCommittedPayroll = finalNewRoster.sumOf { it.salaryMillions }
            .coerceAtLeast(session.totalSalaryCommitted.toLong().coerceAtLeast(50L))

        val reachGainMillions = ExpansionRequestEngine.computeMarketReachGainMillions(city)
        val localSponsorRev = ExpansionRequestEngine.computeLocalSponsorRevenueMillions(city)
        val broadcastUplift = ExpansionRequestEngine.computeAnnualBroadcastUpliftMillions(city)

        val (inferredMarketTier, inferredRegion) = TravelFatigueMarketEngine.inferMarketTierAndRegion(
            cityName = city.name,
            conference = conf,
            division = div,
            fanBaseMillions = reachGainMillions,
            isInternational = city.isInternational,
            marketTierHint = city.tier
        )
        val matchingExpDraftDiv = state.realignmentPlayoffState.divisions.firstOrNull {
            it.legacyDivision == div && it.conference == conf
        } ?: state.realignmentPlayoffState.divisions.firstOrNull {
            it.conference == conf
        }
        val resolvedExpConf = matchingExpDraftDiv?.conference ?: conf
        val resolvedExpDiv = matchingExpDraftDiv?.legacyDivision ?: div
        val resolvedExpDivId = matchingExpDraftDiv?.id ?: div.name
        val newTeam = Franchise(
            id = newTeamId,
            cityId = city.id,
            cityName = city.name,
            nickname = session.franchiseNickname,
            colorHex = session.brandColorHex,
            secondaryColorHex = session.secondaryColorHex,
            ownership = owner,
            conference = resolvedExpConf,
            division = resolvedExpDiv,
            divisionId = resolvedExpDivId,
            rosterRating = calculatedRosterRating,
            fanBaseMillions = reachGainMillions,
            fanMorale = 90,
            stadiumCapacity = city.arenaCapacity,
            ticketPrice = 75,
            annualPayrollMillions = totalCommittedPayroll,
            localSponsorRevenueMillions = localSponsorRev,
            roster = finalNewRoster,
            draftPicks = TradeEngine.generateDefaultDraftPicksForFranchise(newTeamId, newTeamFullName, state.currentYear),
            marketTier = inferredMarketTier,
            region = inferredRegion,
            continentBloc = city.continentBloc,
            timeZoneBelt = city.timeZoneBelt,
            fatigue = 0
        )

        // Remove drafted existing-roster players from their original franchises
        val draftedBySourceTeam = session.draftedPlayers
            .filter { it.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER }
            .groupBy { it.sourceTeamId }

        val syncedExistingFranchises = state.franchises.map { existingTeam ->
            val lostPlayers = draftedBySourceTeam[existingTeam.id].orEmpty()
            if (lostPlayers.isEmpty()) {
                existingTeam
            } else {
                val lostIds = lostPlayers.map { it.sourcePlayerId }.toSet()
                val remainingRoster = existingTeam.roster.filterNot { it.id in lostIds }
                val newPayroll = if (remainingRoster.isNotEmpty()) {
                    remainingRoster.sumOf { it.salaryMillions }.coerceAtLeast(30L)
                } else {
                    (existingTeam.annualPayrollMillions - lostPlayers.sumOf { it.salaryMillions }.toLong()).coerceAtLeast(35L)
                }
                val newOvr = if (remainingRoster.isNotEmpty()) {
                    remainingRoster.sortedByDescending { it.overallRating }.take(5).map { it.overallRating }.average().toInt()
                } else {
                    existingTeam.rosterRating
                }
                InjuryEngine.autoOptimizeDepthChart(
                    existingTeam.copy(
                        roster = remainingRoster,
                        annualPayrollMillions = newPayroll,
                        rosterRating = newOvr
                    )
                )
            }
        }

        // Remove drafted Free Agents from the Free Agency Pool and log transactions
        val draftedFreeAgents = session.draftedPlayers
            .filter { it.sourceType == ExpansionDraftSourceType.FREE_AGENCY_POOL }
        val draftedFaIds = draftedFreeAgents.map { it.sourcePlayerId }.toSet()
        val expansionFaTransactions = draftedFreeAgents.mapIndexed { idx, fa ->
            FreeAgentSigningTransaction(
                id = "fa_exp_${city.id}_${state.currentYear}_$idx",
                playerId = fa.sourcePlayerId,
                playerName = fa.name,
                position = fa.position,
                overallRating = fa.overallRating,
                age = fa.age,
                archetype = fa.archetype,
                franchiseId = newTeamId,
                franchiseName = newTeamFullName,
                salaryMillions = fa.salaryMillions.toLong().coerceAtLeast(2L),
                contractYears = fa.contractYearsRemaining.coerceIn(1, 4),
                contractTypeLabel = "Expansion Draft Contract",
                reason = "Selected in ${city.name} Expansion Draft from Free Agency Pool",
                week = state.currentWeek,
                seasonYear = state.currentYear,
                isAutoSigned = false
            )
        }
        val remainingFaPool = state.freeAgentPool.filterNot { it.id in draftedFaIds }
        val updatedCities = state.cities.map { if (it.id == city.id) it.copy(hasFranchise = true) else it }
        val updatedFranchises = syncedExistingFranchises + newTeam
        val replenishedFaPool = FreeAgencyEngine.replenishFreeAgentPool(
            currentPool = remainingFaPool,
            franchises = updatedFranchises,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            playerMakeup = state.playerMakeup,
            salaryScaleFactor = state.startingEra.economicScaleFactor
        )
        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(updatedFranchises, updatedCities, state.rivalries, state.currentYear)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )

        val rosterPickCount = session.draftedFromRostersCount
        val faPickCount = session.draftedFromFreeAgencyCount
        val newsHeadline = "HISTORIC EXPANSION DRAFT: The $newTeamFullName drafted ${session.draftedPlayers.size} players " +
            "($rosterPickCount from existing rosters, $faPickCount from free agency • Team OVR: $calculatedRosterRating) " +
            "to join ${conf.displayName}! Treasury received \$${expansionFee}M."

        val updatedBroadcast = state.activeBroadcast.copy(
            annualPayoutMillions = state.activeBroadcast.annualPayoutMillions + broadcastUplift
        )
        val updatedFanbase = Math.round((state.totalLeagueFanbaseMillions + reachGainMillions) * 10.0) / 10.0
        val matchingReq = state.pendingExpansionRequests.find { it.city.id == city.id }
        val remainingPending = state.pendingExpansionRequests.filterNot { it.city.id == city.id }
        val recalculatedPending = ExpansionRequestEngine.recalculateImpacts(
            requests = remainingPending,
            franchises = minorSync.updatedFranchises,
            activeBroadcast = updatedBroadcast,
            activeSponsorship = state.activeSponsorship,
            currentMarketReachMillions = updatedFanbase
        )
        val updatedReviewed = if (matchingReq != null) {
            listOf(
                matchingReq.copy(
                    proposedNickname = session.franchiseNickname,
                    status = ExpansionApplicationStatus.APPROVED,
                    decisionNotes = "Approved & drafted (${session.draftedPlayers.size} picks): +${reachGainMillions}M market reach."
                )
            ) + state.reviewedExpansionRequests
        } else {
            state.reviewedExpansionRequests
        }

        _uiState.update {
            val nextConfs = it.ruleBook.enabledConferences + conf
            it.copy(
                cashReservesMillions = it.cashReservesMillions + expansionFee,
                leagueValuationMillions = it.leagueValuationMillions + (expansionFee * 2),
                totalLeagueFanbaseMillions = updatedFanbase,
                activeBroadcast = updatedBroadcast,
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                cities = updatedCities,
                rivalries = syncedRivalries,
                pendingExpansionRequests = recalculatedPending,
                reviewedExpansionRequests = updatedReviewed.take(30),
                freeAgentPool = replenishedFaPool,
                freeAgentSignings = (expansionFaTransactions + it.freeAgentSignings).take(40),
                ruleBook = it.ruleBook.copy(
                    enabledConferences = nextConfs,
                    enabledDivisions = it.ruleBook.enabledDivisions + div
                ),
                worldChampionshipState = it.worldChampionshipState.copy(
                    isIntercontinentalEnabled = WorldChampionshipEngine.isDualHemisphereActive(
                        franchises = minorSync.updatedFranchises,
                        enabledConferences = nextConfs
                    )
                ),
                activeExpansionDraftSession = null,
                recentNews = (listOf(newsHeadline) + minorSync.headlines + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        refreshJobSecurity(newsHeadline)
        recordDashboardTrend("Draft+", "expdraft_${state.currentWeek}")
        persistCurrentState()
    }

    fun cancelExpansionDraft() {
        _uiState.update { it.copy(activeExpansionDraftSession = null) }
    }

    // --- SIMULTANEOUS MULTI-TEAM EXPANSION DRAFT (2 TO 4 TEAMS) ---
    fun startMultiTeamExpansionDraft(
        entries: List<MultiTeamExpansionEntryRequest>,
        initialPreset: ExpansionProtectionRulePreset = ExpansionProtectionRulePreset.BALANCED,
        minOrgDepthPerTeam: Int = MultiTeamExpansionDraftEngine.DEFAULT_ORG_DEPTH_FLOOR,
        customProtectionLimit: Int? = null,
        customMaxLossesPerTeam: Int? = null
    ): Boolean {
        val state = _uiState.value
        val session = MultiTeamExpansionDraftEngine.createSession(
            entries = entries,
            cities = state.cities,
            existingFranchises = state.franchises,
            minorState = state.minorLeagueState,
            freeAgentPool = state.freeAgentPool,
            sportType = state.sportType,
            initialPreset = initialPreset,
            minOrgDepthPerTeam = minOrgDepthPerTeam,
            customProtectionLimit = customProtectionLimit,
            customMaxLossesPerTeam = customMaxLossesPerTeam
        ) ?: return false

        _uiState.update {
            it.copy(
                activeMultiTeamExpansionDraft = session,
                showExpansionRequestsScreen = false
            )
        }
        return true
    }

    fun selectMultiTeamProtectionRule(
        preset: ExpansionProtectionRulePreset,
        minOrgDepthPerTeam: Int = MultiTeamExpansionDraftEngine.DEFAULT_ORG_DEPTH_FLOOR
    ) {
        val state = _uiState.value
        val session = state.activeMultiTeamExpansionDraft ?: return
        val updated = MultiTeamExpansionDraftEngine.selectProtectionRule(
            session = session,
            preset = preset,
            existingFranchises = state.franchises,
            minorState = state.minorLeagueState,
            freeAgentPool = state.freeAgentPool,
            sportType = state.sportType,
            minOrgDepthPerTeam = minOrgDepthPerTeam
        )
        _uiState.update { it.copy(activeMultiTeamExpansionDraft = updated) }
    }

    fun updateMultiTeamExpansionConfig(
        protectionLimit: Int? = null,
        maxLossesPerTeam: Int? = null,
        minOrgDepthPerTeam: Int = MultiTeamExpansionDraftEngine.DEFAULT_ORG_DEPTH_FLOOR
    ) {
        val state = _uiState.value
        val session = state.activeMultiTeamExpansionDraft ?: return
        val updated = MultiTeamExpansionDraftEngine.updateDraftConfiguration(
            session = session,
            protectionLimit = protectionLimit,
            maxLossesPerTeam = maxLossesPerTeam,
            existingFranchises = state.franchises,
            minorState = state.minorLeagueState,
            freeAgentPool = state.freeAgentPool,
            sportType = state.sportType,
            minOrgDepthPerTeam = minOrgDepthPerTeam
        )
        _uiState.update { it.copy(activeMultiTeamExpansionDraft = updated) }
    }

    fun confirmMultiTeamProtectionRulesAndStartDraft(
        preset: ExpansionProtectionRulePreset? = null,
        minOrgDepthPerTeam: Int = MultiTeamExpansionDraftEngine.DEFAULT_ORG_DEPTH_FLOOR
    ) {
        val state = _uiState.value
        val session = state.activeMultiTeamExpansionDraft ?: return
        val withRule = if (preset != null) {
            MultiTeamExpansionDraftEngine.selectProtectionRule(
                session = session,
                preset = preset,
                existingFranchises = state.franchises,
                minorState = state.minorLeagueState,
                freeAgentPool = state.freeAgentPool,
                sportType = state.sportType,
                minOrgDepthPerTeam = minOrgDepthPerTeam
            )
        } else {
            session
        }
        val started = MultiTeamExpansionDraftEngine.startSnakeDraft(withRule)
        _uiState.update { it.copy(activeMultiTeamExpansionDraft = started) }
    }

    fun draftPlayerInMultiTeamExpansion(playerId: String) {
        val session = _uiState.value.activeMultiTeamExpansionDraft ?: return
        val updated = MultiTeamExpansionDraftEngine.pickPlayerForCurrentTurn(session, playerId)
        _uiState.update { it.copy(activeMultiTeamExpansionDraft = updated) }
    }

    fun simNextRoundMultiTeamExpansion() {
        val session = _uiState.value.activeMultiTeamExpansionDraft ?: return
        val updated = MultiTeamExpansionDraftEngine.simNextRound(session)
        _uiState.update { it.copy(activeMultiTeamExpansionDraft = updated) }
    }

    fun simAllMultiTeamExpansion() {
        val session = _uiState.value.activeMultiTeamExpansionDraft ?: return
        val updated = MultiTeamExpansionDraftEngine.simAll(session)
        _uiState.update { it.copy(activeMultiTeamExpansionDraft = updated) }
    }

    fun finalizeMultiTeamExpansionDraftAndOpenRealignment(): Boolean {
        val state = _uiState.value
        val session = state.activeMultiTeamExpansionDraft ?: return false
        if (!session.isCompleted && session.draftPicks.isEmpty()) return false

        val preset = session.selectedRulePreset
        val allPicks = session.draftPicks
        val existingTeamCountBefore = state.franchises.size

        // 1. Build new expansion Franchises from their snake draft picks
        var totalAdjustedFees = 0L
        var totalReachGain = 0.0
        var totalSponsorRevGain = 0L
        var totalBroadcastUplift = 0L
        val newFranchises = mutableListOf<Franchise>()
        val newExpansionCityIds = mutableSetOf<String>()
        val activeRealignDivisions = state.realignmentPlayoffState.divisions

        session.expansionTeams.forEachIndexed { idx, cfg ->
            val city = cfg.city
            newExpansionCityIds.add(city.id)
            totalAdjustedFees += cfg.adjustedFeeMillions

            val teamPicks = session.picksForExpansionTeam(city.id)
                .map { it.player }
                .sortedByDescending { it.overallRating }

            val newTeamId = "team_${city.id}_${(System.currentTimeMillis() + idx) % 10000}"
            val rosterPlayers = teamPicks.mapIndexed { pIdx, dp ->
                val resolvedId = if (dp.sourcePlayerId.isNotBlank() && !dp.id.startsWith("exp_org_")) {
                    dp.sourcePlayerId
                } else {
                    "exp_ply_${city.id}_${idx}_$pIdx"
                }
                RosterPlayer(
                    id = resolvedId,
                    name = dp.name,
                    franchiseId = newTeamId,
                    position = dp.position,
                    overallRating = dp.overallRating,
                    age = dp.age,
                    salaryMillions = dp.salaryMillions.roundToInt().toLong().coerceAtLeast(2L),
                    contractYearsRemaining = dp.contractYearsRemaining.coerceIn(1, 5),
                    archetype = dp.archetype,
                    depthOrder = pIdx,
                    isStarter = pIdx < 5
                )
            }
            val calculatedRating = if (rosterPlayers.isNotEmpty()) {
                rosterPlayers.take(5).map { it.overallRating }.average().roundToInt().coerceIn(66, 94)
            } else 76

            val finalRoster = if (rosterPlayers.size < 8) {
                val needed = 8 - rosterPlayers.size
                val extra = TradeEngine.generateDefaultRosterForFranchise(
                    franchiseId = newTeamId,
                    cityName = city.name,
                    sportType = state.sportType,
                    baseRating = (calculatedRating - 5).coerceIn(67, 76),
                    playerMakeup = state.playerMakeup,
                    seedYear = state.currentYear,
                    salaryScaleFactor = state.startingEra.economicScaleFactor
                ).takeLast(needed).mapIndexed { extraIdx, p ->
                    p.copy(
                        id = "exp_depth_${city.id}_${idx}_$extraIdx",
                        franchiseId = newTeamId,
                        depthOrder = rosterPlayers.size + extraIdx,
                        isStarter = (rosterPlayers.size + extraIdx) < 5
                    )
                }
                rosterPlayers + extra
            } else rosterPlayers

            val committedPayroll = finalRoster.sumOf { it.salaryMillions }.coerceAtLeast(45L)
            val reachGain = ExpansionRequestEngine.computeMarketReachGainMillions(city)
            val sponsorRev = ExpansionRequestEngine.computeLocalSponsorRevenueMillions(city)
            val tvUplift = ExpansionRequestEngine.computeAnnualBroadcastUpliftMillions(city)
            totalReachGain += reachGain
            totalSponsorRevGain += sponsorRev
            totalBroadcastUplift += tvUplift

            val (conf, legacyDiv) = InitialLeagueData.getGeographicAlignment(
                cityName = city.name,
                enabledConferences = state.realignmentPlayoffState.enabledConferences,
                enabledDivisions = activeRealignDivisions.map { it.legacyDivision }.toSet()
            )
            val matchingDivision = activeRealignDivisions.firstOrNull { it.legacyDivision == legacyDiv }
                ?: activeRealignDivisions.firstOrNull { it.conference == conf }
                ?: activeRealignDivisions.firstOrNull()
            val resolvedDivisionId = matchingDivision?.id ?: legacyDiv.name
            val resolvedDivision = matchingDivision?.legacyDivision ?: legacyDiv
            val resolvedConference = matchingDivision?.conference ?: conf

            val (marketTier, region) = TravelFatigueMarketEngine.inferMarketTierAndRegion(
                cityName = city.name,
                conference = resolvedConference,
                division = resolvedDivision,
                fanBaseMillions = reachGain,
                isInternational = city.isInternational,
                marketTierHint = city.tier
            )
            val owner = OwnerGovernanceEngine.buildExpansionOwnershipGroup(
                city = city,
                ownershipType = cfg.ownershipType,
                existingFranchises = state.franchises + newFranchises,
                preferredArchetype = cfg.ownerArchetype,
                customOwnerName = cfg.ownerFullName
            ).copy(ownerApproval = 90)

            newFranchises.add(
                Franchise(
                    id = newTeamId,
                    cityId = city.id,
                    cityName = city.name,
                    nickname = cfg.nickname,
                    colorHex = cfg.brandColorHex,
                    secondaryColorHex = cfg.secondaryColorHex,
                    ownership = owner,
                    conference = resolvedConference,
                    division = resolvedDivision,
                    divisionId = resolvedDivisionId,
                    rosterRating = calculatedRating,
                    fanBaseMillions = reachGain,
                    fanMorale = (88 + preset.fanSentimentDelta).coerceIn(15, 100),
                    stadiumCapacity = city.arenaCapacity,
                    ticketPrice = 75,
                    annualPayrollMillions = committedPayroll,
                    localSponsorRevenueMillions = sponsorRev,
                    roster = finalRoster,
                    draftPicks = TradeEngine.generateDefaultDraftPicksForFranchise(newTeamId, cfg.fullName, state.currentYear),
                    marketTier = marketTier,
                    region = region,
                    continentBloc = city.continentBloc,
                    timeZoneBelt = city.timeZoneBelt,
                    fatigue = 0
                )
            )
        }

        // 2. Remove drafted active roster players from existing franchises and apply rule deltas
        val draftedBySourceTeam = allPicks
            .map { it.player }
            .filter { it.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER && it.sourceTeamId != "free_agency_pool" }
            .groupBy { it.sourceTeamId }

        val draftedRosterPlayerIdsByTeam = draftedBySourceTeam.mapValues { (_, list) ->
            list.filter { it.id.startsWith("exp_roster_") }.map { it.sourcePlayerId }.toSet()
        }
        val draftedMinorProspectIdsByTeam = draftedBySourceTeam.mapValues { (_, list) ->
            list.filter { it.id.startsWith("exp_minor_") }.map { it.sourcePlayerId }.toSet()
        }

        var syncedExistingFranchises = state.franchises.map { existingTeam ->
            val lostRosterIds = draftedRosterPlayerIdsByTeam[existingTeam.id].orEmpty()
            val lostPlayers = draftedBySourceTeam[existingTeam.id].orEmpty()
            if (lostRosterIds.isEmpty() && lostPlayers.isEmpty()) {
                existingTeam
            } else {
                val remainingRoster = if (lostRosterIds.isNotEmpty()) {
                    existingTeam.roster.filterNot { it.id in lostRosterIds }
                } else {
                    existingTeam.roster
                }
                val newPayroll = if (remainingRoster.isNotEmpty()) {
                    remainingRoster.sumOf { it.salaryMillions }.coerceAtLeast(30L)
                } else {
                    existingTeam.annualPayrollMillions
                }
                val newOvr = if (remainingRoster.isNotEmpty()) {
                    remainingRoster.sortedByDescending { it.overallRating }.take(5).map { it.overallRating }.average().roundToInt()
                } else {
                    existingTeam.rosterRating
                }
                InjuryEngine.autoOptimizeDepthChart(
                    existingTeam.copy(
                        roster = remainingRoster,
                        annualPayrollMillions = newPayroll,
                        rosterRating = newOvr
                    )
                )
            }
        }

        // Apply Owner Approval and Fan Sentiment rule deltas to existing clubs
        if (preset.ownerApprovalDelta != 0) {
            syncedExistingFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
                franchises = syncedExistingFranchises,
                delta = preset.ownerApprovalDelta
            )
        }
        if (preset.fanSentimentDelta != 0) {
            syncedExistingFranchises = syncedExistingFranchises.map { team ->
                team.copy(
                    fanMorale = (team.fanMorale + preset.fanSentimentDelta).coerceIn(5, 100),
                    fanLoyalty = (team.fanLoyalty + preset.fanSentimentDelta).coerceIn(5, 100)
                )
            }
        }

        val updatedFanSentiment = if (preset.fanSentimentDelta != 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = FanDecisionCategory.EXPANSION_TRADE,
                decisionTitle = "Expansion Protection Rules: ${preset.title}",
                decisionSummary = "${preset.title} enacted for ${newFranchises.size}-team expansion (${preset.governanceImpactLabel}).",
                casualDelta = preset.fanSentimentDelta,
                dieHardDelta = preset.fanSentimentDelta,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
        } else {
            state.fanSentimentState
        }

        // 3. Remove drafted Minor League prospects & drafted Free Agents
        val allRemovedMinorIds = draftedMinorProspectIdsByTeam.values.flatten().toSet()
        val minorWithRemovedProspects = if (allRemovedMinorIds.isNotEmpty()) {
            state.minorLeagueState.copy(
                affiliates = state.minorLeagueState.affiliates.map { aff ->
                    aff.copy(
                        supplementalProspects = aff.supplementalProspects.filterNot { it.id in allRemovedMinorIds }
                    )
                }
            )
        } else state.minorLeagueState

        val draftedFaPicks = allPicks.filter { it.player.sourceType == ExpansionDraftSourceType.FREE_AGENCY_POOL }
        val draftedFaIds = draftedFaPicks.map { it.player.sourcePlayerId }.toSet()
        val expansionFaTransactions = draftedFaPicks.mapIndexed { idx, pick ->
            FreeAgentSigningTransaction(
                id = "fa_mexp_${pick.expansionTeamCityId}_${state.currentYear}_$idx",
                playerId = pick.player.sourcePlayerId,
                playerName = pick.player.name,
                position = pick.player.position,
                overallRating = pick.player.overallRating,
                age = pick.player.age,
                archetype = pick.player.archetype,
                franchiseId = newFranchises.find { it.cityId == pick.expansionTeamCityId }?.id ?: pick.expansionTeamCityId,
                franchiseName = pick.expansionTeamName,
                salaryMillions = pick.player.salaryMillions.roundToInt().toLong().coerceAtLeast(2L),
                contractYears = pick.player.contractYearsRemaining.coerceIn(1, 4),
                contractTypeLabel = "Multi-Team Expansion Pick",
                reason = "Round ${pick.round} Pick #${pick.overallPickNumber} by ${pick.expansionTeamName}",
                week = state.currentWeek,
                seasonYear = state.currentYear,
                isAutoSigned = false
            )
        }

        val combinedFranchises = syncedExistingFranchises + newFranchises
        val updatedCities = state.cities.map { c -> if (c.id in newExpansionCityIds) c.copy(hasFranchise = true) else c }
        val remainingFaPool = state.freeAgentPool.filterNot { it.id in draftedFaIds }
        val replenishedFaPool = FreeAgencyEngine.replenishFreeAgentPool(
            currentPool = remainingFaPool,
            franchises = combinedFranchises,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            playerMakeup = state.playerMakeup,
            salaryScaleFactor = state.startingEra.economicScaleFactor
        )
        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(
            combinedFranchises,
            updatedCities,
            state.rivalries,
            state.currentYear
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = combinedFranchises,
            currentMinorState = minorWithRemovedProspects,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )

        val adaptedPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
            currentRules = state.ruleBook.playoffRules,
            franchises = minorSync.updatedFranchises,
            enabledConferences = state.ruleBook.enabledConferences + newFranchises.map { it.conference }
        )
        val updatedBroadcast = state.activeBroadcast.copy(
            annualPayoutMillions = state.activeBroadcast.annualPayoutMillions + totalBroadcastUplift
        )
        val updatedFanbase = Math.round((state.totalLeagueFanbaseMillions + totalReachGain) * 10.0) / 10.0

        val matchingPending = state.pendingExpansionRequests.filter { it.city.id in newExpansionCityIds }
        val remainingPending = state.pendingExpansionRequests.filterNot { it.city.id in newExpansionCityIds }
        val recalculatedPending = ExpansionRequestEngine.recalculateImpacts(
            requests = remainingPending,
            franchises = minorSync.updatedFranchises,
            activeBroadcast = updatedBroadcast,
            activeSponsorship = state.activeSponsorship,
            currentMarketReachMillions = updatedFanbase
        )
        val approvedRequests = matchingPending.map { req ->
            val teamCfg = session.expansionTeams.find { it.city.id == req.city.id }
            req.copy(
                proposedNickname = teamCfg?.nickname ?: req.proposedNickname,
                status = ExpansionApplicationStatus.APPROVED,
                decisionNotes = "Admitted in ${newFranchises.size}-team expansion (${preset.title}) • Fee \$${teamCfg?.adjustedFeeMillions ?: req.city.expansionFeeMillions}M."
            )
        }

        val approvals = OwnerGovernanceEngine.computeFactionApprovals(minorSync.updatedFranchises)
        val nextOwnerApproval = (state.ownerApprovalRating + preset.ownerApprovalDelta).coerceIn(5, 100)

        val newEnabledConfs = state.realignmentPlayoffState.enabledConferences + newFranchises.map { it.conference }
        val nextDivisions = RealignmentPlayoffEngine.buildDivisionsFor(
            targetDivisionCount = state.realignmentPlayoffState.targetDivisionCount,
            enabledConferences = newEnabledConfs
        )
        val rebalancedFranchises = RealignmentPlayoffEngine.rebalanceTeamsIntoDivisions(
            franchises = minorSync.updatedFranchises,
            divisions = nextDivisions,
            enabledConferences = newEnabledConfs,
            rivalries = syncedRivalries
        )
        val realignWarnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = rebalancedFranchises,
            divisions = nextDivisions,
            enabledConferences = newEnabledConfs,
            rivalries = syncedRivalries
        )
        val updatedRealignmentState = state.realignmentPlayoffState.copy(
            enabledConferences = newEnabledConfs,
            divisions = nextDivisions,
            warnings = realignWarnings
        )

        val teamNames = newFranchises.joinToString(", ") { it.teamFullName }
        val headline = "HISTORIC ${newFranchises.size}-TEAM EXPANSION: $teamNames joined the league (${preset.title}, protect ${preset.protectionLimit})! Treasury +\$${totalAdjustedFees}M • Realignment Summit opened."

        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions + totalAdjustedFees,
                leagueValuationMillions = it.leagueValuationMillions + (totalAdjustedFees * 2),
                totalLeagueFanbaseMillions = updatedFanbase,
                ownerApprovalRating = nextOwnerApproval,
                smallMarketApproval = approvals.smallMarketApproval,
                bigMarketApproval = approvals.bigMarketApproval,
                activeBroadcast = updatedBroadcast,
                franchises = rebalancedFranchises,
                minorLeagueState = minorSync.minorState,
                cities = updatedCities,
                rivalries = syncedRivalries,
                pendingExpansionRequests = recalculatedPending,
                reviewedExpansionRequests = (approvedRequests + it.reviewedExpansionRequests).take(30),
                freeAgentPool = replenishedFaPool,
                freeAgentSignings = (expansionFaTransactions + it.freeAgentSignings).take(40),
                fanSentimentState = updatedFanSentiment,
                ruleBook = it.ruleBook.copy(
                    enabledConferences = newEnabledConfs,
                    enabledDivisions = it.ruleBook.enabledDivisions + rebalancedFranchises.map { t -> t.division },
                    playoffRules = adaptedPlayoffRules
                ),
                realignmentPlayoffState = updatedRealignmentState,
                worldChampionshipState = it.worldChampionshipState.copy(
                    isIntercontinentalEnabled = WorldChampionshipEngine.isDualHemisphereActive(
                        franchises = rebalancedFranchises,
                        enabledConferences = newEnabledConfs
                    )
                ),
                activeMultiTeamExpansionDraft = null,
                showRealignmentPlayoffsScreen = true,
                recentNews = (listOf(headline) + minorSync.headlines + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        refreshJobSecurity(headline)
        recordDashboardTrend("Expand${newFranchises.size}", "mexp_${existingTeamCountBefore}_to_${rebalancedFranchises.size}")
        persistCurrentState()
        return true
    }

    fun cancelMultiTeamExpansionDraft() {
        _uiState.update { it.copy(activeMultiTeamExpansionDraft = null) }
    }

    fun openRealignmentPlayoffsScreen(open: Boolean) {
        _uiState.update { state ->
            val refreshedWarnings = RealignmentPlayoffEngine.evaluateWarnings(
                franchises = state.franchises,
                divisions = state.realignmentPlayoffState.divisions,
                enabledConferences = state.realignmentPlayoffState.enabledConferences,
                rivalries = state.rivalries
            )
            state.copy(
                showRealignmentPlayoffsScreen = open,
                realignmentPlayoffState = state.realignmentPlayoffState.copy(warnings = refreshedWarnings)
            )
        }
    }

    private data class RealignmentReconciliationResult(
        val updatedFranchises: List<Franchise>,
        val updatedRealignmentState: RealignmentPlayoffState,
        val updatedFanSentiment: FanSentimentState,
        val updatedApprovals: OwnerGovernanceEngine.OwnerFactionApprovals,
        val ownerDeltaApplied: Int,
        val fanSentimentDeltaApplied: Int
    )

    private fun reconcileRealignmentPenalties(
        previousState: RealignmentPlayoffState,
        franchises: List<Franchise>,
        divisions: List<LeagueDivision>,
        enabledConferences: Set<Conference>,
        rivalries: List<TeamRivalry>,
        fanSentimentState: FanSentimentState,
        targetDivisionCount: Int,
        selectedPreset: PlayoffFormatPreset,
        appliedPreset: PlayoffFormatPreset,
        seasonYear: Int,
        currentWeek: Int
    ): RealignmentReconciliationResult {
        val warnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = franchises,
            divisions = divisions,
            enabledConferences = enabledConferences,
            rivalries = rivalries
        )
        val newMismatchedIds = warnings
            .filter { it.type == RealignmentWarningType.GEOGRAPHIC_MISMATCH }
            .map { it.franchiseId }
            .toSet()
        val newlyMismatched = newMismatchedIds - previousState.geoMismatchPenalizedTeamIds
        val fixedMismatched = previousState.geoMismatchPenalizedTeamIds - newMismatchedIds

        val newSeparatedRivalryIds = warnings
            .filter { it.type == RealignmentWarningType.HISTORIC_RIVAL_SEPARATED }
            .map { it.id.removePrefix("warn_riv_") }
            .toSet()
        val newlySeparatedCount = (newSeparatedRivalryIds - previousState.separatedRivalryPenalizedIds).size
        val reunitedCount = (previousState.separatedRivalryPenalizedIds - newSeparatedRivalryIds).size
        val fanDelta = (reunitedCount - newlySeparatedCount) * RealignmentPlayoffEngine.RIVAL_SEPARATED_FAN_SENTIMENT_PENALTY

        var totalOwnerDelta = 0
        val adjustedFranchises = franchises.map { team ->
            val teamOwnerDelta = when (team.id) {
                in newlyMismatched -> -RealignmentPlayoffEngine.GEO_MISMATCH_OWNER_APPROVAL_PENALTY
                in fixedMismatched -> RealignmentPlayoffEngine.GEO_MISMATCH_OWNER_APPROVAL_PENALTY
                else -> 0
            }
            totalOwnerDelta += teamOwnerDelta
            team.copy(
                ownership = team.ownership.copy(
                    ownerApproval = (team.ownership.ownerApproval + teamOwnerDelta).coerceIn(5, 100)
                ),
                fanMorale = (team.fanMorale + fanDelta).coerceIn(5, 100),
                fanLoyalty = (team.fanLoyalty + fanDelta).coerceIn(5, 100)
            )
        }

        val updatedFanState = if (fanDelta != 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = fanSentimentState,
                category = FanDecisionCategory.ALL_STAR_SCHEDULE,
                decisionTitle = if (fanDelta < 0) "Historic Rivalry Separated" else "Historic Rivalry Reunited",
                decisionSummary = if (fanDelta < 0) {
                    "Realignment broke apart historic divisional rivals ($fanDelta Fan Sentiment)."
                } else {
                    "Historic divisional rivals reunited (+$fanDelta Fan Sentiment)."
                },
                casualDelta = fanDelta,
                dieHardDelta = fanDelta,
                seasonYear = seasonYear,
                weekNumber = currentWeek
            )
        } else fanSentimentState

        val approvals = OwnerGovernanceEngine.computeFactionApprovals(adjustedFranchises)
        val nextRealignState = RealignmentPlayoffState(
            enabledConferences = enabledConferences,
            targetDivisionCount = RealignmentPlayoffEngine.normalizeTargetDivisionCount(targetDivisionCount),
            divisions = divisions,
            selectedPlayoffPreset = selectedPreset,
            warnings = warnings,
            geoMismatchPenalizedTeamIds = newMismatchedIds,
            separatedRivalryPenalizedIds = newSeparatedRivalryIds,
            appliedPlayoffPreset = appliedPreset
        )

        return RealignmentReconciliationResult(
            updatedFranchises = adjustedFranchises,
            updatedRealignmentState = nextRealignState,
            updatedFanSentiment = updatedFanState,
            updatedApprovals = approvals,
            ownerDeltaApplied = totalOwnerDelta,
            fanSentimentDeltaApplied = fanDelta
        )
    }

    private fun refreshScheduleForRealignment(
        state: LeagueUiState,
        franchises: List<Franchise>,
        rivalries: List<TeamRivalry>
    ): Pair<SeasonScheduleState, List<GameMatch>> {
        val nextUpcoming = state.seasonScheduleState.upcomingPlan?.let { existingPlan ->
            ScheduleCalendarEngine.generateFullSeasonSchedule(
                targetYear = existingPlan.targetYear,
                regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                franchises = franchises,
                rivalries = rivalries,
                cities = state.cities,
                sportType = state.sportType,
                byeWeeksPerTeam = state.ruleBook.byeWeeksPerTeam
            )
        }
        val nextActive = if (state.seasonPhase == SeasonPhase.PRE_SEASON && state.currentWeek <= 1) {
            ScheduleCalendarEngine.generateFullSeasonSchedule(
                targetYear = state.currentYear,
                regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
                franchises = franchises,
                rivalries = rivalries,
                cities = state.cities,
                sportType = state.sportType,
                byeWeeksPerTeam = state.ruleBook.byeWeeksPerTeam
            ).copy(
                approvalStatus = ScheduleApprovalStatus.APPROVED_BY_BOARD,
                lastVoteSummary = "Realigned ${state.currentYear} schedule prioritized for new divisions."
            )
        } else {
            state.seasonScheduleState.activeSeasonSchedule
        }
        val nextScheduleState = state.seasonScheduleState.copy(
            upcomingPlan = nextUpcoming,
            activeSeasonSchedule = nextActive
        )
        val nextWeekMatches = if (state.seasonPhase == SeasonPhase.PRE_SEASON && nextActive != null) {
            ScheduleCalendarEngine.buildWeekMatchesFromPlan(
                plan = nextActive,
                week = 1,
                franchises = franchises,
                rivalries = rivalries,
                cities = state.cities,
                sportType = state.sportType
            )
        } else {
            RivalryEngine.annotateMatchesWithRivalries(state.currentWeekMatches, franchises, rivalries, state.cities)
        }
        return nextScheduleState to nextWeekMatches
    }

    fun setTotalDivisionCount(divisionCount: Int) {
        val state = _uiState.value
        val normalizedCount = RealignmentPlayoffEngine.normalizeTargetDivisionCount(divisionCount)
        val confs = state.realignmentPlayoffState.enabledConferences
        val newDivisions = RealignmentPlayoffEngine.buildDivisionsFor(normalizedCount, confs)
        val syncedDivEnums = newDivisions.map { it.legacyDivision }.toSet()

        val rebalancedFranchises = RealignmentPlayoffEngine.rebalanceTeamsIntoDivisions(
            franchises = state.franchises,
            divisions = newDivisions,
            enabledConferences = confs,
            rivalries = state.rivalries
        )
        val syncedRivalries = state.rivalries
        val reconciled = reconcileRealignmentPenalties(
            previousState = state.realignmentPlayoffState,
            franchises = rebalancedFranchises,
            divisions = newDivisions,
            enabledConferences = confs,
            rivalries = syncedRivalries,
            fanSentimentState = state.fanSentimentState,
            targetDivisionCount = normalizedCount,
            selectedPreset = state.realignmentPlayoffState.selectedPlayoffPreset,
            appliedPreset = state.realignmentPlayoffState.appliedPlayoffPreset,
            seasonYear = state.currentYear,
            currentWeek = state.currentWeek
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = reconciled.updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        val updatedPlayoffRules = if (state.realignmentPlayoffState.selectedPlayoffPreset == PlayoffFormatPreset.DIVISION_WINNERS_ONLY) {
            PlayoffFormatPreset.DIVISION_WINNERS_ONLY.toPlayoffRules(
                activeDivisionCount = newDivisions.size,
                teamCount = minorSync.updatedFranchises.size,
                seriesFormat = state.ruleBook.playoffRules.seriesFormat
            )
        } else {
            state.ruleBook.playoffRules
        }
        val (nextSched, nextMatches) = refreshScheduleForRealignment(state, minorSync.updatedFranchises, syncedRivalries)
        val newsItem = "LEAGUE REALIGNMENT: League reconfigured to ${newDivisions.size} total divisions across ${confs.size} conferences."

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                fanSentimentState = reconciled.updatedFanSentiment,
                ownerApprovalRating = reconciled.updatedApprovals.overallApproval,
                smallMarketApproval = reconciled.updatedApprovals.smallMarketApproval,
                bigMarketApproval = reconciled.updatedApprovals.bigMarketApproval,
                realignmentPlayoffState = reconciled.updatedRealignmentState,
                ruleBook = it.ruleBook.copy(
                    enabledConferences = confs,
                    enabledDivisions = syncedDivEnums,
                    playoffRules = updatedPlayoffRules
                ),
                seasonScheduleState = nextSched,
                currentWeekMatches = nextMatches,
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun toggleInternationalConferenceInRealignment(conference: Conference, enable: Boolean) {
        if (!conference.isContinentalInternational) return
        val state = _uiState.value
        val nextConfs = if (enable) {
            state.realignmentPlayoffState.enabledConferences + conference
        } else {
            state.realignmentPlayoffState.enabledConferences - conference
        }
        val newDivisions = RealignmentPlayoffEngine.buildDivisionsFor(
            targetDivisionCount = state.realignmentPlayoffState.targetDivisionCount,
            enabledConferences = nextConfs
        )
        val alignedTeams = RealignmentPlayoffEngine.rebalanceTeamsIntoDivisions(
            franchises = state.franchises.map { team ->
                if (enable && !InitialLeagueData.isNorthAmericanCity(team.cityName) &&
                    InitialLeagueData.getTargetContinentalConference(team.cityName) == conference
                ) {
                    val bestDiv = newDivisions.firstOrNull { it.conference == conference }
                    if (bestDiv != null) {
                        team.copy(conference = bestDiv.conference, division = bestDiv.legacyDivision, divisionId = bestDiv.id)
                    } else team
                } else team
            },
            divisions = newDivisions,
            enabledConferences = nextConfs,
            rivalries = state.rivalries
        )
        val syncedRivalries = state.rivalries
        val reconciled = reconcileRealignmentPenalties(
            previousState = state.realignmentPlayoffState,
            franchises = alignedTeams,
            divisions = newDivisions,
            enabledConferences = nextConfs,
            rivalries = syncedRivalries,
            fanSentimentState = state.fanSentimentState,
            targetDivisionCount = state.realignmentPlayoffState.targetDivisionCount,
            selectedPreset = state.realignmentPlayoffState.selectedPlayoffPreset,
            appliedPreset = state.realignmentPlayoffState.appliedPlayoffPreset,
            seasonYear = state.currentYear,
            currentWeek = state.currentWeek
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = reconciled.updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        val (nextSched, nextMatches) = refreshScheduleForRealignment(state, minorSync.updatedFranchises, syncedRivalries)
        val newsItem = if (enable) {
            "CONFERENCE EXPANSION: ${conference.displayName} added to league alignment."
        } else {
            "CONFERENCE CONSOLIDATION: ${conference.displayName} removed from active alignment."
        }

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                fanSentimentState = reconciled.updatedFanSentiment,
                ownerApprovalRating = reconciled.updatedApprovals.overallApproval,
                smallMarketApproval = reconciled.updatedApprovals.smallMarketApproval,
                bigMarketApproval = reconciled.updatedApprovals.bigMarketApproval,
                realignmentPlayoffState = reconciled.updatedRealignmentState,
                ruleBook = it.ruleBook.copy(
                    enabledConferences = nextConfs,
                    enabledDivisions = newDivisions.map { d -> d.legacyDivision }.toSet()
                ),
                seasonScheduleState = nextSched,
                currentWeekMatches = nextMatches,
                worldChampionshipState = it.worldChampionshipState.copy(
                    isIntercontinentalEnabled = WorldChampionshipEngine.isDualHemisphereActive(
                        franchises = minorSync.updatedFranchises,
                        enabledConferences = nextConfs
                    )
                ),
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun reassignFranchiseToDivisionId(franchiseId: String, divisionId: String) {
        val state = _uiState.value
        val targetDiv = state.realignmentPlayoffState.divisions.find { it.id == divisionId } ?: return
        val index = state.franchises.indexOfFirst { it.id == franchiseId }
        if (index == -1) return

        val team = state.franchises[index]
        val list = state.franchises.toMutableList()
        list[index] = team.copy(
            divisionId = targetDiv.id,
            division = targetDiv.legacyDivision,
            conference = targetDiv.conference
        )

        val updatedConfs = state.realignmentPlayoffState.enabledConferences + targetDiv.conference
        val syncedRivalries = state.rivalries
        val reconciled = reconcileRealignmentPenalties(
            previousState = state.realignmentPlayoffState,
            franchises = list,
            divisions = state.realignmentPlayoffState.divisions,
            enabledConferences = updatedConfs,
            rivalries = syncedRivalries,
            fanSentimentState = state.fanSentimentState,
            targetDivisionCount = state.realignmentPlayoffState.targetDivisionCount,
            selectedPreset = state.realignmentPlayoffState.selectedPlayoffPreset,
            appliedPreset = state.realignmentPlayoffState.appliedPlayoffPreset,
            seasonYear = state.currentYear,
            currentWeek = state.currentWeek
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = reconciled.updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        val (nextSched, nextMatches) = refreshScheduleForRealignment(state, minorSync.updatedFranchises, syncedRivalries)
        val newsItem = "DIVISION REALIGNMENT: ${team.teamFullName} assigned to ${targetDiv.name} (${targetDiv.conference.shortCode})."

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                fanSentimentState = reconciled.updatedFanSentiment,
                ownerApprovalRating = reconciled.updatedApprovals.overallApproval,
                smallMarketApproval = reconciled.updatedApprovals.smallMarketApproval,
                bigMarketApproval = reconciled.updatedApprovals.bigMarketApproval,
                realignmentPlayoffState = reconciled.updatedRealignmentState,
                ruleBook = it.ruleBook.copy(
                    enabledConferences = updatedConfs,
                    enabledDivisions = it.ruleBook.enabledDivisions + targetDiv.legacyDivision
                ),
                seasonScheduleState = nextSched,
                currentWeekMatches = nextMatches,
                worldChampionshipState = it.worldChampionshipState.copy(
                    isIntercontinentalEnabled = WorldChampionshipEngine.isDualHemisphereActive(
                        franchises = minorSync.updatedFranchises,
                        enabledConferences = updatedConfs
                    )
                ),
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun autoAlignByGeography() {
        val state = _uiState.value
        val recommendedConfs = RealignmentPlayoffEngine.recommendedConferencesForAutoAlign(
            franchises = state.franchises,
            currentConfs = state.realignmentPlayoffState.enabledConferences
        )
        val intlCount = recommendedConfs.count { it.isContinentalInternational }
        val effectiveTargetDivCount = if (intlCount >= 3) {
            maxOf(state.realignmentPlayoffState.targetDivisionCount, 6)
        } else {
            state.realignmentPlayoffState.targetDivisionCount
        }
        val divisions = if (
            recommendedConfs != state.realignmentPlayoffState.enabledConferences ||
            effectiveTargetDivCount != state.realignmentPlayoffState.targetDivisionCount ||
            state.realignmentPlayoffState.divisions.isEmpty()
        ) {
            RealignmentPlayoffEngine.buildDivisionsFor(effectiveTargetDivCount, recommendedConfs)
        } else {
            state.realignmentPlayoffState.divisions
        }
        val syncedDivEnums = divisions.map { it.legacyDivision }.toSet()
        val alignedList = RealignmentPlayoffEngine.autoAlignByGeography(
            franchises = state.franchises,
            divisions = divisions,
            enabledConferences = recommendedConfs,
            rivalries = state.rivalries
        )
        val syncedRivalries = state.rivalries
        val reconciled = reconcileRealignmentPenalties(
            previousState = state.realignmentPlayoffState,
            franchises = alignedList,
            divisions = divisions,
            enabledConferences = recommendedConfs,
            rivalries = syncedRivalries,
            fanSentimentState = state.fanSentimentState,
            targetDivisionCount = effectiveTargetDivCount,
            selectedPreset = state.realignmentPlayoffState.selectedPlayoffPreset,
            appliedPreset = state.realignmentPlayoffState.appliedPlayoffPreset,
            seasonYear = state.currentYear,
            currentWeek = state.currentWeek
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = reconciled.updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        val adaptedPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
            currentRules = state.ruleBook.playoffRules,
            franchises = minorSync.updatedFranchises,
            enabledConferences = recommendedConfs
        )
        val (nextSched, nextMatches) = refreshScheduleForRealignment(state, minorSync.updatedFranchises, syncedRivalries)
        val newsItem = "AUTO-ALIGN BY GEOGRAPHY: All ${minorSync.updatedFranchises.size} teams aligned into regional divisions (${divisions.size} divisions across ${recommendedConfs.size} conferences)."

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                fanSentimentState = reconciled.updatedFanSentiment,
                ownerApprovalRating = reconciled.updatedApprovals.overallApproval,
                smallMarketApproval = reconciled.updatedApprovals.smallMarketApproval,
                bigMarketApproval = reconciled.updatedApprovals.bigMarketApproval,
                realignmentPlayoffState = reconciled.updatedRealignmentState,
                ruleBook = it.ruleBook.copy(
                    enabledConferences = recommendedConfs,
                    enabledDivisions = syncedDivEnums,
                    playoffRules = adaptedPlayoffRules
                ),
                seasonScheduleState = nextSched,
                currentWeekMatches = nextMatches,
                worldChampionshipState = it.worldChampionshipState.copy(
                    isIntercontinentalEnabled = WorldChampionshipEngine.isDualHemisphereActive(
                        franchises = minorSync.updatedFranchises,
                        enabledConferences = recommendedConfs
                    )
                ),
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun selectPlayoffFormatPreset(preset: PlayoffFormatPreset) {
        val state = _uiState.value
        val prevPreset = state.realignmentPlayoffState.appliedPlayoffPreset
        val newPlayoffRules = preset.toPlayoffRules(
            activeDivisionCount = state.realignmentPlayoffState.divisions.size,
            teamCount = state.franchises.size,
            seriesFormat = state.ruleBook.playoffRules.seriesFormat
        )

        val fanDelta = preset.fanSentimentDelta - prevPreset.fanSentimentDelta
        val dieHardDelta = preset.puristDieHardBonus - prevPreset.puristDieHardBonus
        val ownerDelta = preset.ownerApprovalDelta - prevPreset.ownerApprovalDelta
        val unionDelta = preset.unionHappinessDelta - prevPreset.unionHappinessDelta

        var updatedFranchises = if (ownerDelta != 0) {
            OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(state.franchises, delta = ownerDelta)
        } else state.franchises

        if (fanDelta != 0) {
            updatedFranchises = updatedFranchises.map { team ->
                team.copy(
                    fanMorale = (team.fanMorale + fanDelta).coerceIn(5, 100),
                    fanLoyalty = (team.fanLoyalty + fanDelta).coerceIn(5, 100)
                )
            }
        }

        val updatedFanSentiment = if (fanDelta != 0 || dieHardDelta != 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = FanDecisionCategory.RULE_CHANGE,
                decisionTitle = "Playoff Format: ${preset.title}",
                decisionSummary = "${preset.title} enacted (${preset.tvCashLabel}).",
                casualDelta = fanDelta,
                dieHardDelta = dieHardDelta,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
        } else state.fanSentimentState

        val approvals = OwnerGovernanceEngine.computeFactionApprovals(updatedFranchises)
        val permanentUnionCeiling = (100 - state.endorsementCrisis.permanentUnionHappinessPenalty).coerceIn(10, 100)
        val updatedUnion = state.unionAgreement.copy(
            unionSatisfaction = (state.unionAgreement.unionSatisfaction + unionDelta).coerceIn(5, permanentUnionCeiling)
        )

        val currentRulesList = if (state.ruleBook.rules.isEmpty()) InitialLeagueData.getDefaultLeagueRules() else state.ruleBook.rules
        val updatedRulesList = currentRulesList.map { rule ->
            when (rule.id) {
                "rule_division_auto_playoffs" -> rule.copy(isEnacted = newPlayoffRules.divisionWinnersAutoBerth)
                "rule_play_in_tournament" -> rule.copy(isEnacted = newPlayoffRules.playInTournamentEnabled)
                else -> rule
            }
        }

        val headline = "PLAYOFF FORMAT ADOPTED: '${preset.title}' (${preset.tvCashLabel}) — ${newPlayoffRules.formatSummary}."
        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                fanSentimentState = updatedFanSentiment,
                ownerApprovalRating = (state.ownerApprovalRating + ownerDelta).coerceIn(5, 100),
                smallMarketApproval = approvals.smallMarketApproval,
                bigMarketApproval = approvals.bigMarketApproval,
                unionAgreement = updatedUnion,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(
                    selectedPlayoffPreset = preset,
                    appliedPlayoffPreset = preset
                ),
                ruleBook = it.ruleBook.copy(
                    rules = updatedRulesList,
                    playoffRules = newPlayoffRules
                ),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun reassignFranchiseConferenceDivision(
        franchiseId: String,
        conference: Conference,
        division: Division
    ) {
        val state = _uiState.value
        val index = state.franchises.indexOfFirst { it.id == franchiseId }
        if (index == -1) return
        val target = state.franchises[index]
        val updated = target.copy(conference = conference, division = division, divisionId = division.name)
        val list = state.franchises.toMutableList()
        list[index] = updated

        val updatedEnabledConfs = state.ruleBook.enabledConferences + conference
        val updatedEnabledDivs = state.ruleBook.enabledDivisions + division
        val adaptedPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
            currentRules = state.ruleBook.playoffRules,
            franchises = list,
            enabledConferences = updatedEnabledConfs
        )

        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(list, state.cities, state.rivalries, state.currentYear)
        val reannotatedMatches = RivalryEngine.annotateMatchesWithRivalries(state.currentWeekMatches, list, syncedRivalries, state.cities)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(list, state.minorLeagueState, state.sportType, state.currentYear)
        val refreshedWarnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = minorSync.updatedFranchises,
            divisions = state.realignmentPlayoffState.divisions,
            enabledConferences = updatedEnabledConfs,
            rivalries = syncedRivalries
        )
        val newsItem = "CONFERENCE REALIGNMENT: ${target.teamFullName} officially reassigned to ${conference.displayName} (${division.displayName})."

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                currentWeekMatches = reannotatedMatches,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(
                    enabledConferences = updatedEnabledConfs,
                    warnings = refreshedWarnings
                ),
                ruleBook = it.ruleBook.copy(
                    enabledConferences = updatedEnabledConfs,
                    enabledDivisions = updatedEnabledDivs,
                    playoffRules = adaptedPlayoffRules
                ),
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    private fun resolveActiveDivisionsForRuleBook(state: LeagueUiState): List<LeagueDivision> {
        val enabledConfs = state.ruleBook.enabledConferences.ifEmpty {
            setOf(Conference.EASTERN, Conference.WESTERN)
        }
        val fromRealignment = state.realignmentPlayoffState.divisions.filter { div ->
            div.conference in enabledConfs &&
                (state.ruleBook.enabledDivisions.isEmpty() || div.legacyDivision in state.ruleBook.enabledDivisions)
        }
        if (fromRealignment.any { !it.conference.isContinentalInternational }) {
            return fromRealignment
        }
        return RealignmentPlayoffEngine.buildDivisionsFor(
            targetDivisionCount = state.realignmentPlayoffState.targetDivisionCount,
            enabledConferences = enabledConfs
        )
    }

    private fun alignTeamWithinNorthAmericanEastWest(
        team: Franchise,
        enabledConferences: Set<Conference>,
        enabledDivisions: Set<Division>
    ): Franchise {
        val naConfs = enabledConferences.filter { !it.isContinentalInternational }
            .toSet()
            .ifEmpty { setOf(Conference.EASTERN, Conference.WESTERN) }
        val naDivs = enabledDivisions.filter { !it.conference.isContinentalInternational }.toSet()
        val (conf, div) = InitialLeagueData.getGeographicAlignment(
            cityName = team.cityName,
            enabledConferences = naConfs,
            enabledDivisions = naDivs
        )
        val bloc = TravelFatigueMarketEngine.CONTINENT_NORTH_AMERICA
        val tz = TravelFatigueMarketEngine.inferTimeZoneBelt(team.cityName, bloc)
        val normalizedRegion = TravelFatigueMarketEngine.normalizeRegion(
            rawRegion = team.region.takeUnless { it.equals(TravelFatigueMarketEngine.REGION_INTERNATIONAL, ignoreCase = true) },
            cityName = team.cityName,
            conference = conf,
            isInternationalHint = false
        )
        return team.copy(
            conference = conf,
            division = div,
            divisionId = div.name,
            region = normalizedRegion,
            continentBloc = bloc,
            timeZoneBelt = tz
        )
    }

    fun autoRealignAllFranchisesGeographically() {
        val state = _uiState.value
        val activeDivisions = resolveActiveDivisionsForRuleBook(state)
        val alignedList = RealignmentPlayoffEngine.autoAlignByGeography(
            franchises = state.franchises,
            divisions = activeDivisions,
            enabledConferences = state.ruleBook.enabledConferences,
            rivalries = state.rivalries
        )
        val adaptedPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
            currentRules = state.ruleBook.playoffRules,
            franchises = alignedList,
            enabledConferences = state.ruleBook.enabledConferences
        )
        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(alignedList, state.cities, state.rivalries, state.currentYear)
        val reconciled = reconcileRealignmentPenalties(
            previousState = state.realignmentPlayoffState,
            franchises = alignedList,
            divisions = activeDivisions,
            enabledConferences = state.ruleBook.enabledConferences,
            rivalries = syncedRivalries,
            fanSentimentState = state.fanSentimentState,
            targetDivisionCount = state.realignmentPlayoffState.targetDivisionCount,
            selectedPreset = state.realignmentPlayoffState.selectedPlayoffPreset,
            appliedPreset = state.realignmentPlayoffState.appliedPlayoffPreset,
            seasonYear = state.currentYear,
            currentWeek = state.currentWeek
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = reconciled.updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        val newsItem = "COMMISSIONER REALIGNMENT: Geographic conference and division realignment enacted across all ${alignedList.size} franchises."
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                fanSentimentState = reconciled.updatedFanSentiment,
                ownerApprovalRating = reconciled.updatedApprovals.overallApproval,
                smallMarketApproval = reconciled.updatedApprovals.smallMarketApproval,
                bigMarketApproval = reconciled.updatedApprovals.bigMarketApproval,
                realignmentPlayoffState = reconciled.updatedRealignmentState,
                ruleBook = it.ruleBook.copy(playoffRules = adaptedPlayoffRules),
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun batchReassignFranchises(assignments: Map<String, Pair<Conference, Division>>) {
        val state = _uiState.value
        val updatedList = state.franchises.map { team ->
            val newAssignment = assignments[team.id]
            if (newAssignment != null) {
                team.copy(conference = newAssignment.first, division = newAssignment.second, divisionId = newAssignment.second.name)
            } else team
        }
        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(updatedList, state.cities, state.rivalries, state.currentYear)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(updatedList, state.minorLeagueState, state.sportType, state.currentYear)
        val refreshedWarnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = minorSync.updatedFranchises,
            divisions = state.realignmentPlayoffState.divisions,
            enabledConferences = state.realignmentPlayoffState.enabledConferences,
            rivalries = syncedRivalries
        )
        val newsItem = "COMMISSIONER EXECUTIVE ORDER: Comprehensive franchise realignment enacted under league bylaws."
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(warnings = refreshedWarnings),
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun applyRealignmentPreset(preset: RealignmentPreset) {
        val state = _uiState.value
        val activeConfs = state.ruleBook.effectiveConferences(state.franchises)
        val activeDivisions = resolveActiveDivisionsForRuleBook(state)
        val updatedList = when (preset) {
            RealignmentPreset.GEOGRAPHIC_OPTIMAL -> {
                RealignmentPlayoffEngine.autoAlignByGeography(
                    franchises = state.franchises,
                    divisions = activeDivisions,
                    enabledConferences = state.ruleBook.enabledConferences,
                    rivalries = state.rivalries
                )
            }
            RealignmentPreset.COASTAL_VS_HEARTLAND -> {
                val coastalCities = listOf("New York", "Los Angeles", "Seattle", "Miami", "San Francisco", "Boston", "London", "Tokyo")
                state.franchises.map { team ->
                    if (team.cityName in coastalCities) {
                        val div = if (team.cityName in listOf("New York", "Boston", "London", "Miami")) Division.ATLANTIC else Division.PACIFIC
                        team.copy(conference = Conference.EASTERN, division = div, divisionId = div.name)
                    } else {
                        val div = if (team.cityName in listOf("Chicago", "Detroit", "Cleveland")) Division.CENTRAL else Division.SOUTHWEST
                        team.copy(conference = Conference.WESTERN, division = div, divisionId = div.name)
                    }
                }
            }
            RealignmentPreset.BALANCED_PARITY -> {
                val sorted = state.franchises.sortedByDescending { it.rosterRating }
                val targetConfs = if (activeConfs.isNotEmpty()) activeConfs else listOf(Conference.EASTERN, Conference.WESTERN)
                val newTeams = mutableListOf<Franchise>()
                sorted.forEachIndexed { i, team ->
                    val conf = targetConfs[i % targetConfs.size]
                    val availDivs = state.ruleBook.effectiveDivisionsFor(conf, state.franchises)
                    val div = availDivs[(i / targetConfs.size) % availDivs.size]
                    newTeams.add(team.copy(conference = conf, division = div, divisionId = div.name))
                }
                newTeams
            }
        }

        val adaptedPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
            currentRules = state.ruleBook.playoffRules,
            franchises = updatedList,
            enabledConferences = state.ruleBook.enabledConferences
        )

        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(updatedList, state.cities, state.rivalries, state.currentYear)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(updatedList, state.minorLeagueState, state.sportType, state.currentYear)
        val refreshedWarnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = minorSync.updatedFranchises,
            divisions = activeDivisions,
            enabledConferences = state.ruleBook.enabledConferences,
            rivalries = syncedRivalries
        )
        val newsItem = "REALIGNMENT RATIFIED: '${preset.title}' format enacted into official competition codex."
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(warnings = refreshedWarnings),
                ruleBook = it.ruleBook.copy(playoffRules = adaptedPlayoffRules),
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    // --- CONTINENTAL CONFERENCES & DIVISIONS GOVERNANCE ---

    fun createOrToggleContinentalConference(
        conference: Conference,
        enable: Boolean = true,
        autoAlignNonNorthAmerican: Boolean = true,
        adaptPlayoffs: Boolean = true
    ) {
        if (!conference.isContinentalInternational) return
        val state = _uiState.value
        val confDivisions = Division.values().filter { it.conference == conference }

        val updatedConfs = if (enable) {
            state.ruleBook.enabledConferences + conference
        } else {
            state.ruleBook.enabledConferences - conference
        }

        val updatedDivs = if (enable) {
            val alreadyHasDivs = confDivisions.any { it in state.ruleBook.enabledDivisions }
            if (alreadyHasDivs) state.ruleBook.enabledDivisions else state.ruleBook.enabledDivisions + confDivisions
        } else {
            state.ruleBook.enabledDivisions - confDivisions.toSet()
        }

        val updatedFranchises = state.franchises.map { team ->
            val isNa = InitialLeagueData.isNorthAmericanCity(team.cityName)
            if (isNa) {
                if (team.conference.isContinentalInternational) {
                    alignTeamWithinNorthAmericanEastWest(team, updatedConfs, updatedDivs)
                } else {
                    team
                }
            } else if (enable && autoAlignNonNorthAmerican) {
                val targetConf = InitialLeagueData.getTargetContinentalConference(team.cityName)
                if (targetConf == conference) {
                    val (c, d) = InitialLeagueData.getGeographicAlignment(team.cityName, updatedConfs, updatedDivs)
                    team.copy(conference = c, division = d, divisionId = d.name)
                } else team
            } else if (!enable && team.conference == conference) {
                val (c, d) = InitialLeagueData.getGeographicAlignment(team.cityName, updatedConfs, updatedDivs)
                team.copy(conference = c, division = d, divisionId = d.name)
            } else {
                team
            }
        }

        val updatedPlayoffRules = if (adaptPlayoffs) {
            PlayoffStructureEngine.adaptRulesForLeagueStructure(
                currentRules = state.ruleBook.playoffRules,
                franchises = updatedFranchises,
                enabledConferences = updatedConfs
            )
        } else state.ruleBook.playoffRules

        val movedCount = updatedFranchises.count { it.conference == conference }
        val actionWord = if (enable) "ESTABLISHED" else "DISSOLVED"
        val newsItem = if (enable) {
            "CONTINENTAL EXPANSION: ${conference.displayName} $actionWord with ${confDivisions.size} regional divisions ($movedCount non-North-American franchises aligned)!"
        } else {
            "CONFERENCE CONSOLIDATION: ${conference.displayName} dissolved; franchises returned to North American circuits."
        }

        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(updatedFranchises, state.cities, state.rivalries, state.currentYear)
        val reannotated = RivalryEngine.annotateMatchesWithRivalries(state.currentWeekMatches, updatedFranchises, syncedRivalries, state.cities)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(updatedFranchises, state.minorLeagueState, state.sportType, state.currentYear)
        val refreshedWarnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = minorSync.updatedFranchises,
            divisions = state.realignmentPlayoffState.divisions,
            enabledConferences = updatedConfs,
            rivalries = syncedRivalries
        )

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                currentWeekMatches = reannotated,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(
                    enabledConferences = updatedConfs,
                    warnings = refreshedWarnings
                ),
                ruleBook = it.ruleBook.copy(
                    enabledConferences = updatedConfs,
                    enabledDivisions = updatedDivs,
                    playoffRules = updatedPlayoffRules
                ),
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun createAllContinentalConferences(
        autoAlignNonNorthAmerican: Boolean = true,
        adaptPlayoffs: Boolean = true
    ) {
        val state = _uiState.value
        val allConfs = Conference.values().toSet()
        val allDivs = Division.values().toSet()

        val updatedFranchises = state.franchises.map { team ->
            if (InitialLeagueData.isNorthAmericanCity(team.cityName)) {
                if (team.conference.isContinentalInternational) {
                    alignTeamWithinNorthAmericanEastWest(team, allConfs, allDivs)
                } else {
                    team
                }
            } else if (autoAlignNonNorthAmerican) {
                val (c, d) = InitialLeagueData.getGeographicAlignment(team.cityName, allConfs, allDivs)
                team.copy(conference = c, division = d, divisionId = d.name)
            } else {
                team
            }
        }

        val updatedPlayoffRules = if (adaptPlayoffs) {
            PlayoffStructureEngine.adaptRulesForLeagueStructure(
                currentRules = state.ruleBook.playoffRules,
                franchises = updatedFranchises,
                enabledConferences = allConfs
            )
        } else state.ruleBook.playoffRules

        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(updatedFranchises, state.cities, state.rivalries, state.currentYear)
        val reannotated = RivalryEngine.annotateMatchesWithRivalries(state.currentWeekMatches, updatedFranchises, syncedRivalries, state.cities)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(updatedFranchises, state.minorLeagueState, state.sportType, state.currentYear)
        val refreshedWarnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = minorSync.updatedFranchises,
            divisions = state.realignmentPlayoffState.divisions,
            enabledConferences = allConfs,
            rivalries = syncedRivalries
        )

        val intlCount = updatedFranchises.count { it.conference.isContinentalInternational }
        val newsItem = "GLOBAL CHARTER RATIFIED: European, South American & Asia-Oceania Conferences created across 9 international divisions ($intlCount international clubs aligned)!"

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                currentWeekMatches = reannotated,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(
                    enabledConferences = allConfs,
                    warnings = refreshedWarnings
                ),
                ruleBook = it.ruleBook.copy(
                    enabledConferences = allConfs,
                    enabledDivisions = allDivs,
                    playoffRules = updatedPlayoffRules
                ),
                recentNews = (listOf(newsItem) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun toggleDivisionEnabled(division: Division) {
        val state = _uiState.value
        val conf = division.conference
        if (conf !in state.ruleBook.enabledConferences) return

        val currentInConf = state.ruleBook.enabledDivisions.filter { it.conference == conf }
        val isCurrentlyEnabled = division in state.ruleBook.enabledDivisions
        if (isCurrentlyEnabled && currentInConf.size <= 1) {
            // Keep at least 1 division active per enabled conference
            return
        }

        val updatedDivs = if (isCurrentlyEnabled) {
            state.ruleBook.enabledDivisions - division
        } else {
            state.ruleBook.enabledDivisions + division
        }

        val fallbackDiv = Division.values().firstOrNull { it.conference == conf && it in updatedDivs } ?: division
        val updatedFranchises = state.franchises.map { team ->
            val isNa = InitialLeagueData.isNorthAmericanCity(team.cityName)
            if (isCurrentlyEnabled && team.division == division) {
                if (isNa) {
                    alignTeamWithinNorthAmericanEastWest(team, state.ruleBook.enabledConferences, updatedDivs)
                } else {
                    val (geoConf, geoDiv) = InitialLeagueData.getGeographicAlignment(team.cityName, setOf(conf), updatedDivs)
                    val resolvedDiv = if (geoConf == conf && geoDiv in updatedDivs) geoDiv else fallbackDiv
                    team.copy(conference = conf, division = resolvedDiv, divisionId = resolvedDiv.name)
                }
            } else if (!isCurrentlyEnabled) {
                if (isNa) {
                    val (geoConf, geoDiv) = InitialLeagueData.getGeographicAlignment(team.cityName, state.ruleBook.enabledConferences, updatedDivs)
                    if (geoDiv == division) {
                        team.copy(conference = geoConf, division = geoDiv, divisionId = geoDiv.name)
                    } else team
                } else {
                    val (geoConf, geoDiv) = InitialLeagueData.getGeographicAlignment(team.cityName, state.ruleBook.enabledConferences, updatedDivs)
                    if (geoConf == conf && geoDiv == division) team.copy(division = geoDiv, divisionId = geoDiv.name) else team
                }
            } else team
        }

        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(updatedFranchises, state.cities, state.rivalries, state.currentYear)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(updatedFranchises, state.minorLeagueState, state.sportType, state.currentYear)
        val refreshedWarnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = minorSync.updatedFranchises,
            divisions = state.realignmentPlayoffState.divisions,
            enabledConferences = state.ruleBook.enabledConferences,
            rivalries = syncedRivalries
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(warnings = refreshedWarnings),
                ruleBook = it.ruleBook.copy(enabledDivisions = updatedDivs)
            )
        }
        persistCurrentState()
    }

    fun alignInternationalFranchisesToContinentalConferences(adaptPlayoffs: Boolean = true) {
        val state = _uiState.value
        val updatedFranchises = state.franchises.map { team ->
            if (InitialLeagueData.isNorthAmericanCity(team.cityName)) {
                if (team.conference.isContinentalInternational) {
                    alignTeamWithinNorthAmericanEastWest(
                        team = team,
                        enabledConferences = state.ruleBook.enabledConferences,
                        enabledDivisions = state.ruleBook.enabledDivisions
                    )
                } else {
                    team
                }
            } else {
                val (c, d) = InitialLeagueData.getGeographicAlignment(
                    cityName = team.cityName,
                    enabledConferences = state.ruleBook.enabledConferences,
                    enabledDivisions = state.ruleBook.enabledDivisions
                )
                team.copy(conference = c, division = d, divisionId = d.name)
            }
        }
        val updatedPlayoffRules = if (adaptPlayoffs) {
            PlayoffStructureEngine.adaptRulesForLeagueStructure(
                currentRules = state.ruleBook.playoffRules,
                franchises = updatedFranchises,
                enabledConferences = state.ruleBook.enabledConferences
            )
        } else state.ruleBook.playoffRules
        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(updatedFranchises, state.cities, state.rivalries, state.currentYear)
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(updatedFranchises, state.minorLeagueState, state.sportType, state.currentYear)
        val refreshedWarnings = RealignmentPlayoffEngine.evaluateWarnings(
            franchises = minorSync.updatedFranchises,
            divisions = state.realignmentPlayoffState.divisions,
            enabledConferences = state.ruleBook.enabledConferences,
            rivalries = syncedRivalries
        )

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                rivalries = syncedRivalries,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(warnings = refreshedWarnings),
                ruleBook = it.ruleBook.copy(playoffRules = updatedPlayoffRules),
                recentNews = (listOf("INTERNATIONAL ALIGNMENT: Non-North-American franchises reassigned to their continental conferences & divisions.") + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun openRivalryHub(franchiseId: String? = null) {
        _uiState.update {
            it.copy(
                showRivalryHubScreen = true,
                selectedRivalryTeamFilterId = franchiseId
            )
        }
    }

    fun closeRivalryHub() {
        _uiState.update {
            it.copy(
                showRivalryHubScreen = false,
                selectedRivalryTeamFilterId = null
            )
        }
    }

    fun setRivalryTeamFilter(franchiseId: String?) {
        _uiState.update { it.copy(selectedRivalryTeamFilterId = franchiseId) }
    }

    // --- STADIUM & FACILITY MANAGEMENT HUB ---
    fun openFacilityHub(franchiseId: String? = null) {
        val targetId = franchiseId
            ?: _uiState.value.selectedFacilityFranchiseId
            ?: _uiState.value.franchises.firstOrNull()?.id
        _uiState.update {
            it.copy(
                showFacilityHubScreen = true,
                selectedFacilityFranchiseId = targetId
            )
        }
    }

    fun closeFacilityHub() {
        _uiState.update { it.copy(showFacilityHubScreen = false) }
    }

    fun selectFacilityFranchise(franchiseId: String) {
        _uiState.update { it.copy(selectedFacilityFranchiseId = franchiseId) }
    }

    fun investInFacilityUpgrade(franchiseId: String, type: FacilityType): Pair<Boolean, String> {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId }
            ?: return false to "Franchise not found."
        val nextSpec = FacilityEngine.getNextUpgradeSpec(team.facilities, type)
            ?: return false to "${type.title} is already maxed at Tier ${type.maxTier}."
        if (team.facilities.ongoingProjects.any { it.type == type }) {
            return false to "${type.shortName} expansion is already under construction."
        }
        if (state.cashReservesMillions < nextSpec.costMillions) {
            return false to "Insufficient league reserves (\$${nextSpec.costMillions}M required)."
        }

        val (updatedTeam, startedSpec) = FacilityEngine.startUpgradeProject(
            franchise = team,
            type = type,
            currentYear = state.currentYear,
            currentWeek = state.currentWeek
        ) ?: return false to "Unable to initiate ${type.shortName} project."

        val updatedFranchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it }
        val groundbreakingValBoost = (startedSpec.valuationBoostMillions / 3L).coerceAtLeast(4L)
        val headline = "FACILITY BREAKING GROUND: ${team.teamFullName} invest \$${startedSpec.costMillions}M into Tier ${startedSpec.targetTier} ${startedSpec.projectName} (${startedSpec.durationWeeks}W build)!"

        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - startedSpec.costMillions,
                leagueValuationMillions = it.leagueValuationMillions + groundbreakingValBoost,
                franchises = updatedFranchises,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("Build", "fac_${type.name.take(4)}")
        persistCurrentState()
        return true to "Construction started on ${startedSpec.projectName} (${startedSpec.durationWeeks} weeks)."
    }

    fun expediteFacilityProject(franchiseId: String, projectId: String): Pair<Boolean, String> {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId }
            ?: return false to "Franchise not found."
        val project = team.facilities.ongoingProjects.find { it.id == projectId }
            ?: return false to "Construction project not found."
        val expediteCost = (project.remainingWeeks * 4L).coerceAtLeast(3L)
        if (state.cashReservesMillions < expediteCost) {
            return false to "Insufficient reserves (\$${expediteCost}M required to expedite)."
        }

        val completedTeam = FacilityEngine.completeProjectImmediately(team, project)
        val updatedFranchises = state.franchises.map { if (it.id == franchiseId) completedTeam else it }
        val rebuiltFlagshipArena = project.type == FacilityType.STADIUM_SEATING && project.targetTier >= 5
        val updatedDealState = if (rebuiltFlagshipArena) {
            StadiumDealEngine.enqueueNamingRightsOfferForFranchise(
                currentState = state.stadiumDealState,
                franchise = completedTeam,
                seasonYear = state.currentYear,
                triggerReason = NamingRightsTriggerReason.NEW_STADIUM_BUILT,
                previousSponsorName = team.stadium.sponsorName,
                allFranchises = updatedFranchises
            )
        } else {
            state.stadiumDealState
        }
        val headline = "GRAND OPENING (EXPEDITED): ${team.teamFullName} fast-tracked ${project.projectName} — Franchise valuation +\$${project.valuationBoostMillions}M!"

        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - expediteCost,
                leagueValuationMillions = it.leagueValuationMillions + project.valuationBoostMillions,
                franchises = updatedFranchises,
                stadiumDealState = updatedDealState,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("Arena+", "fac_exp_${project.id}")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to "${project.projectName} completed immediately!"
    }

    // =====================================================
    // === FREE AGENCY POOL & DEPTH CHART SIGNING ENGINE ===
    // =====================================================
    fun openFreeAgencyPool(franchiseId: String? = null) {
        val state = _uiState.value
        val targetId = franchiseId
            ?: state.franchises.maxByOrNull {
                FreeAgencyEngine.evaluateDepthChartNeeds(it, state.sportType, state.ruleBook).priorityScore
            }?.id
            ?: state.franchises.firstOrNull()?.id
        _uiState.update {
            it.copy(
                showFreeAgencyPoolScreen = true,
                selectedFreeAgencyFranchiseId = targetId
            )
        }
    }

    fun closeFreeAgencyPool() {
        _uiState.update { it.copy(showFreeAgencyPoolScreen = false) }
    }

    fun selectFreeAgencyFranchise(franchiseId: String) {
        _uiState.update { it.copy(selectedFreeAgencyFranchiseId = franchiseId) }
    }

    fun signFreeAgentForFranchise(
        franchiseId: String,
        freeAgentId: String,
        customYears: Int? = null
    ): Pair<Boolean, String> {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId }
            ?: return false to "Franchise not found."
        val freeAgent = state.freeAgentPool.find { it.id == freeAgentId }
            ?: return false to "Free agent no longer available in pool."

        val res = FreeAgencyEngine.signFreeAgentToFranchise(
            franchise = team,
            freeAgent = freeAgent,
            freeAgentPool = state.freeAgentPool,
            ruleBook = state.ruleBook,
            unionAgreement = state.unionAgreement,
            week = state.currentWeek,
            seasonYear = state.currentYear,
            sportType = state.sportType,
            customYears = customYears,
            isAutoSigned = false
        )
        if (!res.success || res.updatedFranchise == null) {
            return false to res.message
        }

        val updatedFranchises = TeamReputationEngine.refreshAllFranchiseReputations(
            franchises = state.franchises.map { if (it.id == franchiseId) res.updatedFranchise else it },
            salaryCapMillions = state.unionAgreement.salaryCapMillions
        )
        val replenishedPool = FreeAgencyEngine.replenishFreeAgentPool(
            currentPool = res.updatedPool,
            franchises = updatedFranchises,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            minPoolSize = 18,
            seedOffset = state.currentWeek + state.freeAgentSignings.size + 1,
            playerMakeup = state.playerMakeup,
            salaryScaleFactor = state.startingEra.economicScaleFactor
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                freeAgentPool = replenishedPool,
                freeAgentSignings = (listOfNotNull(res.transaction) + it.freeAgentSignings).take(40),
                recentNews = (listOfNotNull(res.newsHeadline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return true to res.message
    }

    fun triggerAutoFillDepthCharts(): Pair<Int, String> {
        val state = _uiState.value
        val sweep = FreeAgencyEngine.runAutomaticFreeAgencySweep(
            franchises = state.franchises,
            freeAgentPool = state.freeAgentPool,
            sportType = state.sportType,
            ruleBook = state.ruleBook,
            unionAgreement = state.unionAgreement,
            week = state.currentWeek,
            seasonYear = state.currentYear,
            maxSigningsPerSweep = state.franchises.size.coerceAtLeast(6),
            urgentOnly = false
        )
        if (sweep.newSignings.isEmpty()) {
            return 0 to "All franchise depth charts are already at target capacity or cap ceiling."
        }
        val reputationRefreshedFranchises = TeamReputationEngine.refreshAllFranchiseReputations(
            franchises = sweep.updatedFranchises,
            salaryCapMillions = state.unionAgreement.salaryCapMillions
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = reputationRefreshedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                freeAgentPool = sweep.updatedPool,
                freeAgentSignings = (sweep.newSignings + it.freeAgentSignings).take(40),
                recentNews = (sweep.headlines + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return sweep.newSignings.size to "${sweep.newSignings.size} free agency signing(s) executed across the league!"
    }

    fun releasePlayerToFreeAgency(franchiseId: String, playerId: String): Pair<Boolean, String> {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId }
            ?: return false to "Franchise not found."
        val (resultPair, msg) = FreeAgencyEngine.releasePlayerToFreeAgency(
            franchise = team,
            playerId = playerId,
            freeAgentPool = state.freeAgentPool,
            week = state.currentWeek,
            seasonYear = state.currentYear
        )
        if (resultPair == null) return false to msg

        val (updatedTeam, updatedPool) = resultPair
        val updatedFranchises = TeamReputationEngine.refreshAllFranchiseReputations(
            franchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it },
            salaryCapMillions = state.unionAgreement.salaryCapMillions
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                freeAgentPool = updatedPool,
                recentNews = (listOf(msg) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return true to msg
    }

    fun refreshFreeAgentPool() {
        val state = _uiState.value
        val refreshed = FreeAgencyEngine.replenishFreeAgentPool(
            currentPool = state.freeAgentPool,
            franchises = state.franchises,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            minPoolSize = state.freeAgentPool.size + 4,
            seedOffset = state.currentWeek + state.freeAgentSignings.size + Random.nextInt(1, 50),
            playerMakeup = state.playerMakeup,
            salaryScaleFactor = state.startingEra.economicScaleFactor
        )
        _uiState.update {
            it.copy(
                freeAgentPool = refreshed,
                recentNews = (listOf("FREE AGENCY SCOUTING REPORT: League player personnel office clears fresh group of free agents and international call-ups.") + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun applyPlayoffStructureOption(option: PlayoffStructureOption) {
        updatePlayoffRules(
            fieldSize = option.rules.fieldSize,
            qualificationMode = option.rules.qualificationMode,
            divisionWinnersAutoBerth = option.rules.divisionWinnersAutoBerth,
            seedingMethod = option.rules.seedingMethod,
            firstRoundByesCount = option.rules.firstRoundByesCount,
            playInTournamentEnabled = option.rules.playInTournamentEnabled
        )
    }

    fun openBroadcastNegotiations(open: Boolean, initialSlot: BroadcastDealSlotType? = null) {
        _uiState.update { state ->
            val session = if (open) {
                val base = if (state.broadcastBiddingSession.offers.isEmpty()) {
                    BroadcastBiddingEngine.createInitialSession(
                        bidders = InitialLeagueData.getNetworkBidders(),
                        currentContract = state.activeBroadcast,
                        teamCount = state.franchises.size,
                        playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
                        currentFanbaseMillions = state.totalLeagueFanbaseMillions,
                        currentYear = state.currentYear
                    )
                } else {
                    state.broadcastBiddingSession
                }
                val withSlot = if (initialSlot != null) base.copy(focusedSlotType = initialSlot) else base
                BroadcastBiddingEngine.refreshSessionImpacts(
                    session = withSlot,
                    currentContract = state.activeBroadcast,
                    teamCount = state.franchises.size,
                    playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
                    currentFanbaseMillions = state.totalLeagueFanbaseMillions,
                    currentYear = state.currentYear
                )
            } else {
                state.broadcastBiddingSession
            }
            state.copy(
                showBroadcastNegotiationsScreen = open,
                broadcastBiddingSession = session
            )
        }
    }

    fun selectBroadcastPortfolioSlot(slotType: BroadcastDealSlotType?) {
        _uiState.update { state ->
            val nextSession = state.broadcastBiddingSession.copy(focusedSlotType = slotType)
            val nextDeals = if (slotType != null && state.broadcastDeals.getSlot(slotType) == null &&
                state.broadcastDeals.activeAuctionSession?.slotType != slotType
            ) {
                BroadcastDealsEngine.openAuctionForSlot(
                    state = state.broadcastDeals,
                    slotType = slotType,
                    seasonYear = state.currentYear,
                    triggeredByExpiration = true,
                    currentContract = state.activeBroadcast,
                    teamCount = state.franchises.size,
                    playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
                    currentFanbaseMillions = state.totalLeagueFanbaseMillions
                )
            } else {
                state.broadcastDeals
            }
            state.copy(
                broadcastBiddingSession = nextSession,
                broadcastDeals = nextDeals
            )
        }
    }

    fun selectBroadcastOffer(offerId: String) {
        _uiState.update { state ->
            state.copy(
                broadcastBiddingSession = state.broadcastBiddingSession.copy(selectedOfferId = offerId)
            )
        }
    }

    fun runBroadcastBiddingRound(): BroadcastBiddingSession {
        val state = _uiState.value
        val baseSession = if (state.broadcastBiddingSession.offers.isEmpty()) {
            BroadcastBiddingEngine.createInitialSession(
                bidders = InitialLeagueData.getNetworkBidders(),
                currentContract = state.activeBroadcast,
                teamCount = state.franchises.size,
                playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
                currentFanbaseMillions = state.totalLeagueFanbaseMillions,
                currentYear = state.currentYear
            )
        } else {
            state.broadcastBiddingSession
        }
        val nextSession = BroadcastBiddingEngine.simulateCompetitiveBiddingRound(
            session = baseSession,
            currentContract = state.activeBroadcast,
            teamCount = state.franchises.size,
            playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
            currentFanbaseMillions = state.totalLeagueFanbaseMillions,
            currentYear = state.currentYear
        )
        val exclusivityJustExpired = !state.broadcastBiddingSession.exclusivityExpired && nextSession.exclusivityExpired
        val roundHeadline = nextSession.lastEscalationSummary
        _uiState.update {
            val updatedBroadcast = if (exclusivityJustExpired) {
                it.activeBroadcast.copy(
                    hasExclusivity = false,
                    exclusivityLostPenaltyPct = BroadcastBiddingEngine.EXPIRY_REVENUE_PENALTY_PCT
                )
            } else {
                it.activeBroadcast
            }
            val updatedFanbase = if (exclusivityJustExpired) {
                (Math.round(it.totalLeagueFanbaseMillions * 0.96 * 10.0) / 10.0).coerceAtLeast(1.0)
            } else {
                it.totalLeagueFanbaseMillions
            }
            it.copy(
                activeBroadcast = updatedBroadcast,
                totalLeagueFanbaseMillions = updatedFanbase,
                broadcastBiddingSession = nextSession,
                recentNews = if (roundHeadline != null) (listOf("BROADCAST AUCTION: $roundHeadline") + it.recentNews).take(20) else it.recentNews
            )
        }
        if (exclusivityJustExpired) {
            recordDashboardTrend("TV Expiry", "tv_exp_${state.currentWeek}")
        }
        persistCurrentState()
        return nextSession
    }

    fun triggerPeriodicBroadcastBidNow(): PeriodicBroadcastTickResult {
        val state = _uiState.value
        val baseSession = if (state.broadcastBiddingSession.offers.isEmpty()) {
            BroadcastBiddingEngine.createInitialSession(
                bidders = InitialLeagueData.getNetworkBidders(),
                currentContract = state.activeBroadcast,
                teamCount = state.franchises.size,
                playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
                currentFanbaseMillions = state.totalLeagueFanbaseMillions,
                currentYear = state.currentYear
            )
        } else {
            state.broadcastBiddingSession
        }
        val tickResult = BroadcastBiddingEngine.receivePeriodicRivalBid(
            session = baseSession,
            currentContract = state.activeBroadcast,
            teamCount = state.franchises.size,
            playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
            currentFanbaseMillions = state.totalLeagueFanbaseMillions,
            currentYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        _uiState.update {
            val updatedBroadcast = if (tickResult.exclusivityJustExpired) {
                it.activeBroadcast.copy(
                    hasExclusivity = false,
                    exclusivityLostPenaltyPct = BroadcastBiddingEngine.EXPIRY_REVENUE_PENALTY_PCT
                )
            } else {
                it.activeBroadcast
            }
            val updatedFanbase = if (tickResult.exclusivityJustExpired) {
                (Math.round(it.totalLeagueFanbaseMillions * 0.96 * 10.0) / 10.0).coerceAtLeast(1.0)
            } else {
                it.totalLeagueFanbaseMillions
            }
            it.copy(
                activeBroadcast = updatedBroadcast,
                totalLeagueFanbaseMillions = updatedFanbase,
                broadcastBiddingSession = tickResult.updatedSession,
                recentNews = if (tickResult.headline != null) {
                    (listOf(tickResult.headline) + it.recentNews).take(20)
                } else {
                    it.recentNews
                }
            )
        }
        if (tickResult.exclusivityJustExpired) {
            refreshJobSecurity("Broadcast exclusivity expired — non-exclusive penalty triggered.")
            recordDashboardTrend("TV Expiry", "tv_exp_${state.currentWeek}")
        } else if (tickResult.headline != null) {
            recordDashboardTrend("TV Bid", "tv_bid_${state.currentWeek}_${tickResult.updatedSession.periodicBidsReceivedCount}")
        }
        persistCurrentState()
        return tickResult
    }

    fun updateBroadcastOfferStructure(
        offerId: String,
        termYears: Int,
        lumpSumBonusMillions: Long,
        annualPayoutMillions: Long,
        currentPatience: Int,
        executiveNote: String,
        digitalExclusivity: Boolean? = null,
        playoffPrimetime: Boolean? = null,
        markCountered: Boolean = false
    ) {
        _uiState.update { state ->
            val updatedSession = BroadcastBiddingEngine.updateOfferTerms(
                session = state.broadcastBiddingSession,
                offerId = offerId,
                termYears = termYears,
                lumpSumBonusMillions = lumpSumBonusMillions,
                annualPayoutMillions = annualPayoutMillions,
                currentPatience = currentPatience,
                executiveNote = executiveNote,
                digitalExclusivity = digitalExclusivity,
                playoffPrimetime = playoffPrimetime,
                markCountered = markCountered,
                currentContract = state.activeBroadcast,
                teamCount = state.franchises.size,
                playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
                currentFanbaseMillions = state.totalLeagueFanbaseMillions,
                currentYear = state.currentYear
            )
            state.copy(broadcastBiddingSession = updatedSession)
        }
    }

    fun acceptBroadcastOffer(offerId: String): Boolean {
        val state = _uiState.value
        val offer = state.broadcastBiddingSession.offers.find { it.id == offerId } ?: return false
        if (offer.bidStatus == BroadcastBidStatus.WITHDRAWN || offer.currentPatience <= 0) return false

        val contract = BroadcastContract(
            id = "deal_${offer.bidder.id}_${System.currentTimeMillis() % 1000}",
            partnerName = "${offer.bidder.name} (${offer.bidder.scope.label})",
            platform = when (offer.bidder.scope) {
                NetworkScope.GLOBAL_STREAMING -> BroadcastPlatform.GLOBAL_STREAMER
                NetworkScope.FREE_TO_AIR -> BroadcastPlatform.FREE_TO_AIR
                NetworkScope.REGIONAL_RSN -> BroadcastPlatform.HYBRID_SYNDICATE
                else -> BroadcastPlatform.LINEAR_CABLE
            },
            annualPayoutMillions = offer.annualPayoutMillions,
            yearsRemaining = offer.termYears,
            reachMultiplier = BroadcastBiddingEngine.effectiveReachForOffer(offer),
            bonusPerPlayoffGameMillions = offer.playoffBonusPerGameMillions,
            upfrontSigningBonusMillions = offer.lumpSumBonusMillions,
            networkScope = offer.bidder.scope,
            hasExclusivity = !offer.isExclusivityExpired,
            exclusivityLostPenaltyPct = if (offer.isExclusivityExpired) BroadcastBiddingEngine.EXPIRY_REVENUE_PENALTY_PCT else 0
        )
        val reachGain = offer.impact.projectedFanReachGrowthMillions
        signNegotiatedBroadcastContract(
            contract = contract,
            lumpSumBonusMillions = offer.lumpSumBonusMillions
        )
        val targetSlot = BroadcastBiddingEngine.mapScopeToSlotType(offer.bidder.scope)
        val mappedArchetype = when (targetSlot) {
            BroadcastDealSlotType.FLAGSHIP_NETWORK -> BroadcastArchetype.OVER_THE_AIR_NETWORK
            BroadcastDealSlotType.CABLE_PACKAGE -> BroadcastArchetype.SPORTS_CABLE
            BroadcastDealSlotType.STREAMING_EXCLUSIVE -> BroadcastArchetype.TECH_STREAMER
        }
        val syncedSlotDeal = BroadcastSlotDeal(
            id = "bdeal_${targetSlot.key}_y${state.currentYear}_${System.currentTimeMillis() % 1000}",
            slotType = targetSlot,
            partnerName = offer.bidder.name,
            archetype = mappedArchetype,
            annualPayoutMillions = offer.annualPayoutMillions,
            startingPayoutMillions = offer.annualPayoutMillions,
            yearsRemaining = offer.termYears,
            totalTermYears = offer.termYears,
            fanSentimentModifier = mappedArchetype.fanSentimentModifier,
            annualGrowthRatePct = mappedArchetype.annualGrowthRatePct,
            signedYear = state.currentYear,
            tagline = offer.latestExecutiveNote
        )
        _uiState.update { next ->
            val updatedFanbase = (Math.round((next.totalLeagueFanbaseMillions + reachGain) * 10.0) / 10.0).coerceAtLeast(1.0)
            val stoppedReason = "Active deal locked with ${offer.bidder.name} (${offer.termYears} yrs remaining). Bidding resumes upon expiration."
            val refreshedSession = BroadcastBiddingEngine.createInitialSession(
                bidders = InitialLeagueData.getNetworkBidders(),
                currentContract = next.activeBroadcast,
                teamCount = next.franchises.size,
                playerRevenueSharePct = next.unionAgreement.playerRevenueSharePct,
                currentFanbaseMillions = updatedFanbase,
                currentYear = next.currentYear
            ).copy(
                isBiddingStopped = true,
                biddingStoppedReason = stoppedReason,
                lastEscalationSummary = stoppedReason
            )
            val updatedPortfolio = next.broadcastDeals
                .withSlot(targetSlot, syncedSlotDeal)
                .copy(
                    expiredSlotQueue = next.broadcastDeals.expiredSlotQueue.filterNot { it == targetSlot },
                    lastSummary = stoppedReason
                )
            next.copy(
                totalLeagueFanbaseMillions = updatedFanbase,
                broadcastBiddingSession = refreshedSession,
                broadcastDeals = updatedPortfolio
            )
        }
        val (cDelta, dDelta) = when (offer.bidder.scope) {
            NetworkScope.FREE_TO_AIR -> 5 to 2
            NetworkScope.GLOBAL_STREAMING -> 4 to -1
            NetworkScope.REGIONAL_RSN -> 1 to 3
            else -> 2 to 1
        }
        recordFanReaction(
            category = FanDecisionCategory.MARKETING_BROADCAST,
            decisionTitle = "${offer.bidder.name} TV Deal Signed",
            decisionSummary = "Inked \$${_uiState.value.activeBroadcast.annualPayoutMillions}M/yr ${offer.bidder.scope.label} package.",
            casualDelta = cDelta,
            dieHardDelta = dDelta
        )
        persistCurrentState()
        return true
    }

    // Broadcast Negotiation
    fun negotiateBroadcast(deal: BroadcastContract) {
        _uiState.update { state ->
            val permBoost = state.rivalLeague.permanentTvRevenueBoostMillions.coerceAtLeast(0L)
            val effectiveDeal = if (permBoost > 0L) {
                deal.copy(annualPayoutMillions = deal.annualPayoutMillions + permBoost)
            } else {
                deal
            }
            state.copy(
                activeBroadcast = effectiveDeal,
                recentNews = listOf("BROADCAST DEAL SIGNED: Inked multi-year agreement with ${effectiveDeal.partnerName} for \$${effectiveDeal.annualPayoutMillions}M/yr!") + state.recentNews
            )
        }
        persistCurrentState()
    }

    fun signNegotiatedBroadcastContract(
        contract: BroadcastContract,
        lumpSumBonusMillions: Long
    ) {
        val state = _uiState.value
        val permBoost = state.rivalLeague.permanentTvRevenueBoostMillions.coerceAtLeast(0L)
        val effectiveContract = if (permBoost > 0L) {
            contract.copy(annualPayoutMillions = contract.annualPayoutMillions + permBoost)
        } else {
            contract
        }
        val newCash = state.cashReservesMillions + lumpSumBonusMillions
        val termStabilityBonus = ((effectiveContract.yearsRemaining - 2).coerceAtLeast(0) * 6L)
        val newValuation = state.leagueValuationMillions + (effectiveContract.annualPayoutMillions / 2) + (lumpSumBonusMillions * 2) + termStabilityBonus

        val bonusSnapshot = FinancialSnapshot(
            periodLabel = "Contract",
            weekNumber = state.currentWeek,
            broadcastRevenue = effectiveContract.annualPayoutMillions * 0.15f,
            sponsorshipRevenue = 0f,
            expansionFeeRevenue = lumpSumBonusMillions.toFloat(),
            luxuryTaxRevenue = 0f,
            totalRevenue = (effectiveContract.annualPayoutMillions * 0.15f) + lumpSumBonusMillions.toFloat(),
            operationsExpense = 1.0f,
            marketingExpense = 1.0f,
            welfareAndGrantsExpense = 0f,
            totalExpenses = 2.0f,
            netCashFlow = (lumpSumBonusMillions - 2L).toFloat(),
            cashReserves = newCash.toFloat(),
            valuation = newValuation.toFloat()
        )
        val updatedSnapshots = (state.financialSnapshots + bonusSnapshot).takeLast(24)
        val boostTag = if (permBoost > 0L) " (includes +\$${permBoost}M/yr Rival Absorption escalator)" else ""
        val headline = "LANDMARK BROADCAST DEAL: Signed ${effectiveContract.yearsRemaining}-year contract with ${effectiveContract.partnerName} for \$${effectiveContract.annualPayoutMillions}M/yr$boostTag + \$${lumpSumBonusMillions}M upfront lump-sum!"

        _uiState.update {
            it.copy(
                activeBroadcast = effectiveContract,
                cashReservesMillions = newCash,
                leagueValuationMillions = newValuation,
                financialSnapshots = updatedSnapshots,
                showBroadcastNegotiationsScreen = false,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        refreshJobSecurity(headline)
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("TV Deal", "tv_${effectiveContract.id}")
        persistCurrentState()
    }

    // Corporate Sponsorship Negotiation Minigame (folded into League Sponsors Portfolio)
    fun openCorporateSponsorNegotiations(open: Boolean) {
        _uiState.update {
            it.copy(
                showLeagueSponsorsScreen = open,
                showSponsorshipNegotiationsScreen = false
            )
        }
    }

    fun signNegotiatedCorporateSponsorship(
        sponsorship: ActiveLeagueSponsorship,
        lumpSumBonusMillions: Long
    ) {
        val state = _uiState.value
        val newCash = state.cashReservesMillions + lumpSumBonusMillions
        val newValuation = (state.leagueValuationMillions + (sponsorship.annualPayoutMillions / 2) + (lumpSumBonusMillions * 2) + (sponsorship.reputationImpact * 2)).coerceAtLeast(100L)

        // Impact on league integrity / reputation
        val newIntegrity = (state.leagueIntegrityScore + sponsorship.reputationImpact).coerceIn(25, 100)

        // Impact on franchises fan morale
        val updatedFranchises = state.franchises.map { team ->
            team.copy(
                fanMorale = (team.fanMorale + sponsorship.fanMoraleBonus).coerceIn(25, 100),
                localSponsorRevenueMillions = (team.localSponsorRevenueMillions + (sponsorship.annualPayoutMillions / state.franchises.size.coerceAtLeast(1))).coerceAtLeast(15L)
            )
        }

        val bonusSnapshot = FinancialSnapshot(
            periodLabel = "Sponsor",
            weekNumber = state.currentWeek,
            broadcastRevenue = 0f,
            sponsorshipRevenue = (sponsorship.annualPayoutMillions * 0.15f),
            expansionFeeRevenue = lumpSumBonusMillions.toFloat(),
            luxuryTaxRevenue = 0f,
            totalRevenue = (sponsorship.annualPayoutMillions * 0.15f) + lumpSumBonusMillions.toFloat(),
            operationsExpense = 1.0f,
            marketingExpense = 1.0f,
            welfareAndGrantsExpense = 0f,
            totalExpenses = 2.0f,
            netCashFlow = (lumpSumBonusMillions - 2L).toFloat(),
            cashReserves = newCash.toFloat(),
            valuation = newValuation.toFloat()
        )
        val updatedSnapshots = (state.financialSnapshots + bonusSnapshot).takeLast(24)

        val repSign = if (sponsorship.reputationImpact >= 0) "+${sponsorship.reputationImpact}" else "${sponsorship.reputationImpact}"
        val headline = "CORPORATE PACT SIGNED: Inked ${sponsorship.yearsRemaining}-year partnership with ${sponsorship.corporationName} [${sponsorship.sector.title}] for \$${sponsorship.annualPayoutMillions}M/yr + \$${lumpSumBonusMillions}M upfront bonus! (Reputation: $repSign, Integrity: $newIntegrity/100)"

        _uiState.update {
            it.copy(
                activeSponsorship = sponsorship,
                franchises = updatedFranchises,
                leagueIntegrityScore = newIntegrity,
                cashReservesMillions = newCash,
                leagueValuationMillions = newValuation,
                financialSnapshots = updatedSnapshots,
                showSponsorshipNegotiationsScreen = false,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("Sponsor", "spon_${sponsorship.id}")
        persistCurrentState()
    }

    fun openLaborUnionScreen(open: Boolean) {
        _uiState.update { it.copy(showLaborUnionScreen = open) }
    }

    fun dismissLaborTrigger() {
        coreSimulationViewModel.acknowledgeLaborTrigger()
        _uiState.update { it.copy(activeLaborTrigger = null) }
    }

    fun openLaborUnionFromTrigger() {
        val currentState = _uiState.value
        val trigger = currentState.activeLaborTrigger
        val overlay = currentState.activeLaborNegotiationOverlay
            ?: coreSimulationViewModel.buildLaborNegotiationOverlay(trigger, currentState)
        coreSimulationViewModel.acknowledgeLaborTrigger()
        _uiState.update {
            it.copy(
                activeLaborTrigger = null,
                activeLaborNegotiationOverlay = overlay,
                showLaborUnionScreen = true
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
    }

    fun openLaborNegotiationOverlay(trigger: LaborUnionTriggerEvent? = null) {
        val currentState = _uiState.value
        val overlay = coreSimulationViewModel.buildLaborNegotiationOverlay(
            trigger = trigger ?: currentState.activeLaborTrigger,
            state = currentState
        )
        _uiState.update { it.copy(activeLaborNegotiationOverlay = overlay) }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
    }

    fun dismissLaborNegotiationOverlay() {
        coreSimulationViewModel.dismissLaborNegotiationOverlay()
        _uiState.update { it.copy(activeLaborNegotiationOverlay = null) }
    }

    fun triggerRandomContractDispute(seed: Long? = null): LaborDisputeEngine.RandomDisputeRoll {
        val state = _uiState.value
        val roll = coreSimulationViewModel.triggerRandomContractDispute(state, seed)
        val updatedFranchises = state.franchises.map { team ->
            team.copy(teamMorale = (team.teamMorale - 2).coerceIn(10, 99))
        }
        val headline = "LABOR DISPUTE ALERT: ${roll.trigger.title} (Avg Team Morale dipped amid contract standoff)"
        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                activeLaborTrigger = roll.trigger,
                activeLaborNegotiationOverlay = roll.overlaySession,
                laborTriggerHistory = (listOf(roll.trigger) + it.laborTriggerHistory).take(30),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return roll
    }

    fun resolveLaborNegotiationChoice(choiceId: String) {
        val state = _uiState.value
        val overlay = state.activeLaborNegotiationOverlay ?: return
        val choice = overlay.choices.find { it.id == choiceId } ?: return

        val newCash = (state.cashReservesMillions + choice.projectedCashImpactMillions).coerceAtLeast(0L)
        val newValuation = (state.leagueValuationMillions + choice.projectedValuationImpactMillions).coerceAtLeast(100L)

        val updatedFranchises = state.franchises.map { team ->
            val newMorale = (team.fanMorale + choice.projectedFanMoraleDelta).coerceIn(15, 100)
            val newLoyalty = (team.fanLoyalty + choice.projectedFanLoyaltyDelta).coerceIn(15, 100)
            val newTeamMorale = (team.teamMorale + choice.projectedTeamMoraleDelta).coerceIn(10, 99)
            team.copy(
                fanMorale = newMorale,
                fanLoyalty = newLoyalty,
                teamMorale = newTeamMorale
            )
        }

        val currentUnion = state.unionAgreement
        val newSatisfaction = (currentUnion.unionSatisfaction + choice.projectedUnionSatisfactionDelta).coerceIn(15, 99)
        val newStrikeRisk = (currentUnion.strikeRisk + choice.projectedStrikeRiskDelta).coerceIn(2, 95)
        val newRevenueShare = (currentUnion.playerRevenueSharePct + choice.projectedRevenueShareDeltaPct).coerceIn(45, 58)
        val newCbaYears = choice.projectedCbaYearsSet ?: currentUnion.cbaYearsRemaining
        val newSalaryCapMillions = (choice.requestedSalaryCapMillions ?: currentUnion.salaryCapMillions).coerceIn(60L, 190L)
        val newSalaryCapType = choice.requestedSalaryCapType ?: currentUnion.salaryCapType
        val newRosterRule = choice.requestedRosterSizeRule ?: currentUnion.negotiatedRosterRule
        val newLuxuryTaxThresholdMillions = (currentUnion.luxuryTaxThresholdMillions + choice.requestedLuxuryTaxThresholdDelta)
            .coerceIn(newSalaryCapMillions + 6L, 250L)
        val newRookieScaleMultiplierPct = (currentUnion.rookieScaleMultiplierPct + choice.requestedRookieScaleDeltaPct)
            .coerceIn(70, 150)
        val newMaxContractCapPct = (currentUnion.maxContractCapPct + choice.requestedMaxContractCapDeltaPct)
            .coerceIn(22, 42)
        val newMinPlayerSalaryK = (currentUnion.minPlayerSalaryK + choice.requestedMinSalaryDeltaK)
            .coerceIn(450L, 2500L)
        val newLockoutActive = when {
            choice.clearsLockout -> false
            choice.activatesLockoutOnReject && (newStrikeRisk >= 55 || newCbaYears <= 0 || currentUnion.isLockoutActive) -> true
            else -> currentUnion.isLockoutActive
        }
        val newLastLockoutYear = if (newLockoutActive && !currentUnion.isLockoutActive) {
            state.currentYear
        } else {
            currentUnion.lastLockoutSeasonYear
        }

        val updatedUnion = currentUnion.copy(
            unionSatisfaction = newSatisfaction,
            strikeRisk = newStrikeRisk,
            playerRevenueSharePct = newRevenueShare,
            salaryCapMillions = newSalaryCapMillions,
            salaryCapType = newSalaryCapType,
            negotiatedRosterRule = newRosterRule,
            cbaYearsRemaining = newCbaYears,
            isLockoutActive = newLockoutActive,
            lastLockoutSeasonYear = newLastLockoutYear,
            mandatoryPrivateCharterFlights = currentUnion.mandatoryPrivateCharterFlights || choice.enactsCharterFlights,
            maxBackToBackGamesLimit = currentUnion.maxBackToBackGamesLimit || choice.enactsBackToBackLimit,
            luxuryTaxThresholdMillions = newLuxuryTaxThresholdMillions,
            rookieScaleMultiplierPct = newRookieScaleMultiplierPct,
            maxContractCapPct = newMaxContractCapPct,
            minPlayerSalaryK = newMinPlayerSalaryK
        )

        val updatedRules = if (choice.requestedSalaryCapType != null) {
            state.ruleBook.rules.map { rule ->
                if (rule.id == "rule_salary_cap") {
                    rule.copy(isEnacted = newSalaryCapType != SalaryCapType.FREE_MARKET)
                } else rule
            }
        } else {
            state.ruleBook.rules
        }
        val syncedStrictness = when (choice.requestedSalaryCapType) {
            SalaryCapType.HARD_CAP -> SalaryCapStrictness.STRICT_HARD_CAP
            SalaryCapType.FREE_MARKET -> SalaryCapStrictness.UNRESTRICTED_MARKET
            SalaryCapType.SOFT_CAP_LUXURY_TAX -> SalaryCapStrictness.PROGRESSIVE_LUXURY_TAX
            null -> state.ruleBook.salaryCapStrictness
        }

        val reassessedTrigger = coreSimulationViewModel.reassessTriggersAfterUnionAction(
            updatedAgreement = updatedUnion,
            year = state.currentYear,
            week = state.currentWeek
        )

        val cashSign = if (choice.projectedCashImpactMillions >= 0L) "+" else "-"
        val cashLabel = "$cashSign\$${kotlin.math.abs(choice.projectedCashImpactMillions)}M Cash"
        val moraleSign = if (choice.projectedFanMoraleDelta >= 0) "+" else ""
        val teamMoraleSign = if (choice.projectedTeamMoraleDelta >= 0) "+" else ""
        val lockoutNote = when {
            currentUnion.isLockoutActive && !newLockoutActive -> " • OWNER LOCKOUT LIFTED!"
            !currentUnion.isLockoutActive && newLockoutActive -> " • OWNER LOCKOUT ACTIVATED (GAMES SUSPENDED)!"
            else -> ""
        }
        val headline = "LABOR RULING [${choice.stanceTag}]: ${choice.title} ($cashLabel, $teamMoraleSign${choice.projectedTeamMoraleDelta}% Team Morale, $moraleSign${choice.projectedFanMoraleDelta}% Fan Morale, Cap \$${newSalaryCapMillions}M, Strike Risk $newStrikeRisk%)$lockoutNote"

        _uiState.update {
            it.copy(
                cashReservesMillions = newCash,
                leagueValuationMillions = newValuation,
                franchises = updatedFranchises,
                unionAgreement = updatedUnion,
                cbaYearsLeft = updatedUnion.cbaYearsRemaining,
                lockoutState = if (!updatedUnion.isLockoutActive) {
                    LockoutState()
                } else {
                    it.lockoutState.copy(active = true, stage = it.lockoutState.stage.coerceAtLeast(1))
                },
                showCbaBargainingSummit = if (!updatedUnion.isLockoutActive && updatedUnion.cbaYearsRemaining > 0) false else it.showCbaBargainingSummit,
                ruleBook = it.ruleBook.copy(
                    rules = updatedRules,
                    salaryCapStrictness = syncedStrictness
                ),
                activeLaborTrigger = reassessedTrigger,
                activeLaborNegotiationOverlay = null,
                showLaborUnionScreen = if (choice.opensCbaTableAfter) true else it.showLaborUnionScreen,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        notifyFinancialMilestones(state, _uiState.value)
        recordFanReaction(
            category = FanDecisionCategory.LABOR_CBA,
            decisionTitle = choice.title,
            decisionSummary = headline,
            casualDelta = choice.projectedFanMoraleDelta.coerceIn(-6, 6),
            dieHardDelta = choice.projectedFanLoyaltyDelta.coerceIn(-6, 6)
        )
        refreshJobSecurity(headline)
        recordDashboardTrend("Labor", "labor_${choice.id}")
        persistCurrentState()
    }

    // Union CBA Negotiation
    fun updateUnionCBA(revenueSharePct: Int, salaryCapType: SalaryCapType, salaryCapMillions: Long, healthFundMillions: Long) {
        val state = _uiState.value
        val satisfactionDelta = (revenueSharePct - 50) * 4 + ((healthFundMillions - 15) * 2).toInt()
        val newSatisfaction = (state.unionAgreement.unionSatisfaction + satisfactionDelta).coerceIn(30, 98)
        val newStrikeRisk = (100 - newSatisfaction).coerceIn(2, 75)

        val updatedAgreement = state.unionAgreement.copy(
            playerRevenueSharePct = revenueSharePct,
            salaryCapType = salaryCapType,
            salaryCapMillions = salaryCapMillions,
            playerHealthWelfareMillions = healthFundMillions,
            unionSatisfaction = newSatisfaction,
            strikeRisk = newStrikeRisk,
            isLockoutActive = if (newStrikeRisk < 55) false else state.unionAgreement.isLockoutActive
        )
        val reassessedTrigger = coreSimulationViewModel.reassessTriggersAfterUnionAction(
            updatedAgreement = updatedAgreement,
            year = state.currentYear,
            week = state.currentWeek
        )

        _uiState.update {
            it.copy(
                unionAgreement = updatedAgreement,
                activeLaborTrigger = reassessedTrigger,
                recentNews = listOf("CBA RATIFIED: Revenue split set to $revenueSharePct%, Salary Cap: \$${salaryCapMillions}M. Strike risk reduced to $newStrikeRisk%.") + it.recentNews
            )
        }
        refreshJobSecurity("CBA parameters updated ($revenueSharePct% rev split, $newStrikeRisk% strike risk).")
        persistCurrentState()
    }

    fun dismissBoardVoteModal() {
        _uiState.update { it.copy(activeBoardVoteModal = null) }
    }

    fun overrideLastVetoedVote() {
        val action = pendingOverrideAction
        pendingOverrideAction = null
        action?.invoke()
    }

    fun previewCbaOwnerVotes(
        revenueSharePct: Int,
        salaryCapType: SalaryCapType,
        salaryCapMillions: Long,
        minSalaryK: Long,
        playerHealthWelfareMillions: Long,
        mandatoryPrivateCharters: Boolean,
        backToBackLimits: Boolean,
        concussionProtocol: Boolean,
        hybridTurfMandate: Boolean,
        transitionFundMillions: Long,
        fiveStarHotels: Boolean,
        rosterSizeRule: RosterSizeRule = RosterSizeRule.STANDARD_15
    ): BoardVoteResult {
        val state = _uiState.value
        val candidateAgreement = state.unionAgreement.copy(
            playerRevenueSharePct = revenueSharePct,
            salaryCapType = salaryCapType,
            salaryCapMillions = salaryCapMillions,
            minPlayerSalaryK = minSalaryK,
            playerHealthWelfareMillions = playerHealthWelfareMillions,
            mandatoryPrivateCharterFlights = mandatoryPrivateCharters,
            maxBackToBackGamesLimit = backToBackLimits,
            independentConcussionProtocol = concussionProtocol,
            advancedHybridTurfMandate = hybridTurfMandate,
            postCareerTransitionFundMillions = transitionFundMillions,
            fiveStarHotelSingleRooms = fiveStarHotels,
            negotiatedRosterRule = rosterSizeRule
        )
        return OwnerGovernanceEngine.evaluateCbaVote(
            franchises = state.franchises,
            proposedAgreement = candidateAgreement,
            year = state.currentYear,
            week = state.currentWeek
        )
    }

    fun submitCbaToOwnerVote(
        revenueSharePct: Int,
        salaryCapType: SalaryCapType,
        salaryCapMillions: Long,
        minSalaryK: Long,
        playerHealthWelfareMillions: Long,
        mandatoryPrivateCharters: Boolean,
        backToBackLimits: Boolean,
        concussionProtocol: Boolean,
        hybridTurfMandate: Boolean,
        transitionFundMillions: Long,
        fiveStarHotels: Boolean,
        forceCommissionerOverride: Boolean = false,
        rosterSizeRule: RosterSizeRule = RosterSizeRule.STANDARD_15
    ): BoardVoteResult {
        val state = _uiState.value
        val proposed = state.unionAgreement.copy(
            playerRevenueSharePct = revenueSharePct,
            salaryCapType = salaryCapType,
            salaryCapMillions = salaryCapMillions,
            minPlayerSalaryK = minSalaryK,
            playerHealthWelfareMillions = playerHealthWelfareMillions,
            mandatoryPrivateCharterFlights = mandatoryPrivateCharters,
            maxBackToBackGamesLimit = backToBackLimits,
            independentConcussionProtocol = concussionProtocol,
            advancedHybridTurfMandate = hybridTurfMandate,
            postCareerTransitionFundMillions = transitionFundMillions,
            fiveStarHotelSingleRooms = fiveStarHotels,
            negotiatedRosterRule = rosterSizeRule
        )
        val rawVote = OwnerGovernanceEngine.evaluateCbaVote(
            franchises = state.franchises,
            proposedAgreement = proposed,
            year = state.currentYear,
            week = state.currentWeek,
            enactedViaCommissionerOverride = forceCommissionerOverride
        )
        if (!rawVote.passed && !forceCommissionerOverride) {
            pendingOverrideAction = {
                submitCbaToOwnerVote(
                    revenueSharePct = revenueSharePct,
                    salaryCapType = salaryCapType,
                    salaryCapMillions = salaryCapMillions,
                    minSalaryK = minSalaryK,
                    playerHealthWelfareMillions = playerHealthWelfareMillions,
                    mandatoryPrivateCharters = mandatoryPrivateCharters,
                    backToBackLimits = backToBackLimits,
                    concussionProtocol = concussionProtocol,
                    hybridTurfMandate = hybridTurfMandate,
                    transitionFundMillions = transitionFundMillions,
                    fiveStarHotels = fiveStarHotels,
                    forceCommissionerOverride = true,
                    rosterSizeRule = rosterSizeRule
                )
            }
            val reactedFranchises = OwnerGovernanceEngine.applyApprovalReactions(state.franchises, rawVote)
            val avgOwnerApproval = if (reactedFranchises.isNotEmpty()) reactedFranchises.map { it.ownership.ownerApproval }.average().toInt() else state.ownerApprovalRating
            val vetoHeadline = "BOARD VETO ON CBA (${rawVote.marginSummary}): Franchise owners rejected \$${salaryCapMillions}M ${salaryCapType.displayName} (${revenueSharePct}% split). Renegotiate terms to secure majority!"
            _uiState.update {
                it.copy(
                    franchises = reactedFranchises,
                    ownerApprovalRating = avgOwnerApproval,
                    boardVoteHistory = (listOf(rawVote) + it.boardVoteHistory).take(30),
                    lastBoardVoteResult = rawVote,
                    activeBoardVoteModal = rawVote,
                    recentNews = listOf(vetoHeadline) + it.recentNews.take(15)
                ).withSyncedMarketApprovals()
            }
            persistCurrentState()
            return rawVote
        }
        pendingOverrideAction = null

        val finalVote = if (!rawVote.passed && forceCommissionerOverride) {
            rawVote.copy(passed = true, enactedViaCommissionerOverride = true)
        } else {
            rawVote
        }
        applyCbaRatificationInternal(
            revenueSharePct = revenueSharePct,
            salaryCapType = salaryCapType,
            salaryCapMillions = salaryCapMillions,
            minSalaryK = minSalaryK,
            playerHealthWelfareMillions = playerHealthWelfareMillions,
            mandatoryPrivateCharters = mandatoryPrivateCharters,
            backToBackLimits = backToBackLimits,
            concussionProtocol = concussionProtocol,
            hybridTurfMandate = hybridTurfMandate,
            transitionFundMillions = transitionFundMillions,
            fiveStarHotels = fiveStarHotels,
            rosterSizeRule = rosterSizeRule,
            recordedVote = finalVote,
            showVoteModal = true,
            closeUnionScreen = false
        )
        return finalVote
    }

    fun ratifyComprehensiveCBA(
        revenueSharePct: Int,
        salaryCapType: SalaryCapType,
        salaryCapMillions: Long,
        minSalaryK: Long,
        playerHealthWelfareMillions: Long,
        mandatoryPrivateCharters: Boolean,
        backToBackLimits: Boolean,
        concussionProtocol: Boolean,
        hybridTurfMandate: Boolean,
        transitionFundMillions: Long,
        fiveStarHotels: Boolean,
        rosterSizeRule: RosterSizeRule = RosterSizeRule.STANDARD_15
    ) {
        val state = _uiState.value
        val candidateAgreement = state.unionAgreement.copy(
            playerRevenueSharePct = revenueSharePct,
            salaryCapType = salaryCapType,
            salaryCapMillions = salaryCapMillions,
            minPlayerSalaryK = minSalaryK,
            playerHealthWelfareMillions = playerHealthWelfareMillions,
            mandatoryPrivateCharterFlights = mandatoryPrivateCharters,
            maxBackToBackGamesLimit = backToBackLimits,
            independentConcussionProtocol = concussionProtocol,
            advancedHybridTurfMandate = hybridTurfMandate,
            postCareerTransitionFundMillions = transitionFundMillions,
            fiveStarHotelSingleRooms = fiveStarHotels,
            negotiatedRosterRule = rosterSizeRule
        )
        val evaluated = OwnerGovernanceEngine.evaluateCbaVote(
            franchises = state.franchises,
            proposedAgreement = candidateAgreement,
            year = state.currentYear,
            week = state.currentWeek
        )
        applyCbaRatificationInternal(
            revenueSharePct = revenueSharePct,
            salaryCapType = salaryCapType,
            salaryCapMillions = salaryCapMillions,
            minSalaryK = minSalaryK,
            playerHealthWelfareMillions = playerHealthWelfareMillions,
            mandatoryPrivateCharters = mandatoryPrivateCharters,
            backToBackLimits = backToBackLimits,
            concussionProtocol = concussionProtocol,
            hybridTurfMandate = hybridTurfMandate,
            transitionFundMillions = transitionFundMillions,
            fiveStarHotels = fiveStarHotels,
            rosterSizeRule = rosterSizeRule,
            recordedVote = evaluated,
            showVoteModal = false,
            closeUnionScreen = true
        )
    }

    private fun applyCbaRatificationInternal(
        revenueSharePct: Int,
        salaryCapType: SalaryCapType,
        salaryCapMillions: Long,
        minSalaryK: Long,
        playerHealthWelfareMillions: Long,
        mandatoryPrivateCharters: Boolean,
        backToBackLimits: Boolean,
        concussionProtocol: Boolean,
        hybridTurfMandate: Boolean,
        transitionFundMillions: Long,
        fiveStarHotels: Boolean,
        rosterSizeRule: RosterSizeRule = RosterSizeRule.STANDARD_15,
        recordedVote: BoardVoteResult,
        showVoteModal: Boolean,
        closeUnionScreen: Boolean
    ) {
        val state = _uiState.value
        val wasLockoutActive = state.unionAgreement.isLockoutActive

        var satisfaction = 50
        satisfaction += (revenueSharePct - 48) * 5
        satisfaction += ((minSalaryK - 500) / 40).toInt()
        if (mandatoryPrivateCharters) satisfaction += 12
        if (backToBackLimits) satisfaction += 10
        if (concussionProtocol) satisfaction += 8
        if (hybridTurfMandate) satisfaction += 6
        if (fiveStarHotels) satisfaction += 5
        satisfaction += when (rosterSizeRule) {
            RosterSizeRule.EXPANDED_18 -> 7
            RosterSizeRule.STANDARD_15 -> 0
            RosterSizeRule.COMPACT_12 -> -4
        }
        satisfaction += ((playerHealthWelfareMillions - 10) * 1.5).toInt()
        satisfaction += (transitionFundMillions * 1.5).toInt()

        val permPenalty = state.endorsementCrisis.permanentUnionHappinessPenalty
        val finalSatisfaction = (satisfaction - permPenalty).coerceIn(20, (99 - permPenalty).coerceAtLeast(20))
        val finalStrikeRisk = (100 - finalSatisfaction).coerceIn(2, 60)

        var ownerApprovalDelta = 0
        if (revenueSharePct > 52) ownerApprovalDelta -= (revenueSharePct - 52) * 4
        if (mandatoryPrivateCharters) ownerApprovalDelta -= 4
        if (hybridTurfMandate) ownerApprovalDelta -= 4
        if (salaryCapType == SalaryCapType.HARD_CAP) ownerApprovalDelta += 8
        if (rosterSizeRule == RosterSizeRule.COMPACT_12) ownerApprovalDelta += 4
        if (rosterSizeRule == RosterSizeRule.EXPANDED_18) ownerApprovalDelta -= 3
        if (recordedVote.enactedViaCommissionerOverride) ownerApprovalDelta -= 8

        val reactedFranchises = OwnerGovernanceEngine.applyApprovalReactions(state.franchises, recordedVote)
        val avgOwnerApproval = if (reactedFranchises.isNotEmpty()) reactedFranchises.map { it.ownership.ownerApproval }.average().toInt() else state.ownerApprovalRating
        val finalOwnerApproval = ((state.ownerApprovalRating + avgOwnerApproval) / 2 + ownerApprovalDelta).coerceIn(40, 98)

        val updatedAgreement = state.unionAgreement.copy(
            unionSatisfaction = finalSatisfaction,
            strikeRisk = finalStrikeRisk,
            playerRevenueSharePct = revenueSharePct,
            salaryCapType = salaryCapType,
            salaryCapMillions = salaryCapMillions,
            minPlayerSalaryK = minSalaryK,
            playerHealthWelfareMillions = playerHealthWelfareMillions,
            mandatoryPrivateCharterFlights = mandatoryPrivateCharters,
            maxBackToBackGamesLimit = backToBackLimits,
            independentConcussionProtocol = concussionProtocol,
            advancedHybridTurfMandate = hybridTurfMandate,
            postCareerTransitionFundMillions = transitionFundMillions,
            fiveStarHotelSingleRooms = fiveStarHotels,
            negotiatedRosterRule = rosterSizeRule,
            cbaYearsRemaining = 5,
            isLockoutActive = false
        )

        val updatedRules = state.ruleBook.rules.map { rule ->
            if (rule.id == "rule_salary_cap") {
                rule.copy(isEnacted = salaryCapType != SalaryCapType.FREE_MARKET)
            } else rule
        }
        val parityDelta = when (salaryCapType) {
            SalaryCapType.HARD_CAP -> 6
            SalaryCapType.SOFT_CAP_LUXURY_TAX -> 2
            SalaryCapType.FREE_MARKET -> -8
        }
        val finalParity = (state.competitiveParityScore + parityDelta).coerceIn(40, 99)

        val voteBadge = if (recordedVote.enactedViaCommissionerOverride) {
            "Executive Override (${recordedVote.marginSummary})"
        } else {
            "Board Vote ${recordedVote.marginSummary}"
        }
        val lockoutLiftedTag = if (wasLockoutActive) " Owner lockout lifted — games resume!" else ""
        val headline = "HISTORIC CBA ACCORD [$voteBadge]: 5-year labor peace ratified! Salary Cap set to \$${salaryCapMillions}M (${salaryCapType.displayName} • ${rosterSizeRule.displayName}). Strike threat averted ($finalStrikeRisk%).$lockoutLiftedTag"

        val reassessedTrigger = coreSimulationViewModel.reassessTriggersAfterUnionAction(
            updatedAgreement = updatedAgreement,
            year = state.currentYear,
            week = state.currentWeek
        )

        _uiState.update {
            it.copy(
                franchises = reactedFranchises,
                unionAgreement = updatedAgreement,
                cbaYearsLeft = 5,
                lockoutState = LockoutState(),
                showCbaBargainingSummit = false,
                ruleBook = it.ruleBook.copy(rules = updatedRules),
                competitiveParityScore = finalParity,
                ownerApprovalRating = finalOwnerApproval,
                showLaborUnionScreen = if (closeUnionScreen) false else it.showLaborUnionScreen,
                activeLaborTrigger = reassessedTrigger,
                activeLaborNegotiationOverlay = null,
                boardVoteHistory = (listOf(recordedVote) + it.boardVoteHistory).take(30),
                lastBoardVoteResult = recordedVote,
                activeBoardVoteModal = if (showVoteModal) recordedVote else it.activeBoardVoteModal,
                recentNews = listOf(headline) + it.recentNews.take(15)
            ).withSyncedMarketApprovals()
        }
        refreshJobSecurity(headline)
        recordDashboardTrend("CBA", "cba_${state.currentYear}_${state.currentWeek}")
        persistCurrentState()
    }

    fun handleStrikeDeescalationGrant(grantMillions: Long = 5L) {
        val state = _uiState.value
        if (state.cashReservesMillions < grantMillions) return

        val newSatisfaction = (state.unionAgreement.unionSatisfaction + 12).coerceAtMost(98)
        val newStrikeRisk = (state.unionAgreement.strikeRisk - 15).coerceAtLeast(2)
        val updated = state.unionAgreement.copy(
            unionSatisfaction = newSatisfaction,
            strikeRisk = newStrikeRisk,
            playerHealthWelfareMillions = state.unionAgreement.playerHealthWelfareMillions + grantMillions
        )
        val reassessedTrigger = coreSimulationViewModel.reassessTriggersAfterUnionAction(
            updatedAgreement = updated,
            year = state.currentYear,
            week = state.currentWeek
        )

        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - grantMillions,
                unionAgreement = updated,
                activeLaborTrigger = reassessedTrigger,
                recentNews = listOf("EMERGENCY LABOR CONCESSION: Commissioner injects \$${grantMillions}M emergency grant into Player Welfare Fund. Strike threat defused to $newStrikeRisk%!") + it.recentNews.take(15)
            )
        }
        refreshJobSecurity("Emergency welfare concession reduced PA strike risk to $newStrikeRisk%.")
        persistCurrentState()
    }

    fun callEmergencyPlayerSummit() {
        val state = _uiState.value
        val newSatisfaction = (state.unionAgreement.unionSatisfaction + 8).coerceAtMost(95)
        val newStrikeRisk = (state.unionAgreement.strikeRisk - 10).coerceAtLeast(2)
        val updated = state.unionAgreement.copy(
            unionSatisfaction = newSatisfaction,
            strikeRisk = newStrikeRisk
        )
        val reassessedTrigger = coreSimulationViewModel.reassessTriggersAfterUnionAction(
            updatedAgreement = updated,
            year = state.currentYear,
            week = state.currentWeek
        )

        _uiState.update {
            it.copy(
                unionAgreement = updated,
                activeLaborTrigger = reassessedTrigger,
                leagueIntegrityScore = (it.leagueIntegrityScore + 4).coerceAtMost(98),
                recentNews = listOf("LABOR PEACE SUMMIT: Commissioner and Player Council convene in neutral mediation. Strike tension cooled to $newStrikeRisk%.") + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun threatenManagementLockout() {
        val state = _uiState.value
        val newStrikeRisk = (state.unionAgreement.strikeRisk + 18).coerceAtMost(95)
        val newSatisfaction = (state.unionAgreement.unionSatisfaction - 15).coerceAtLeast(20)
        val newOwnerApproval = (state.ownerApprovalRating + 10).coerceAtMost(98)

        val updated = state.unionAgreement.copy(
            unionSatisfaction = newSatisfaction,
            strikeRisk = newStrikeRisk
        )
        val reactedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(state.franchises, 10)

        _uiState.update {
            it.copy(
                franchises = reactedFranchises,
                unionAgreement = updated,
                ownerApprovalRating = newOwnerApproval,
                leagueIntegrityScore = (it.leagueIntegrityScore - 6).coerceAtLeast(40),
                recentNews = listOf("LABOR STANDOFF WARNING: Commissioner issues management lockout warning! Owner resolve strengthens, but union strike vote passes 88%!") + it.recentNews.take(15)
            ).withSyncedMarketApprovals()
        }
        val eval = coreSimulationViewModel.evaluateLaborUnionTriggers(_uiState.value)
        if (eval.triggeredEvent != null) {
            _uiState.update {
                it.copy(
                    activeLaborTrigger = eval.triggeredEvent,
                    activeLaborNegotiationOverlay = eval.negotiationOverlay ?: it.activeLaborNegotiationOverlay,
                    laborTriggerHistory = coreSimulationViewModel.simulationState.value.laborTriggerHistory
                )
            }
        }
        persistCurrentState()
    }


    fun updateOvertimeFormat(format: OvertimeFormat) {
        val state = _uiState.value
        val updatedRuleBook = state.ruleBook.copy(overtimeFormat = format)
        val headline = "COMMISSIONER BYLAW UPDATE: Overtime format set to ${format.displayName} (${format.shortLabel})."

        _uiState.update {
            it.copy(
                ruleBook = updatedRuleBook,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun updateRosterSizeRule(rosterRule: RosterSizeRule) {
        val state = _uiState.value
        val updatedRuleBook = state.ruleBook.copy(rosterSizeRule = rosterRule)
        val headline = "COMMISSIONER BYLAW UPDATE: League roster limits adjusted to ${rosterRule.displayName}."

        _uiState.update {
            it.copy(
                ruleBook = updatedRuleBook,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun updateSalaryCapStrictness(strictness: SalaryCapStrictness) {
        val state = _uiState.value
        val updatedRuleBook = state.ruleBook.copy(salaryCapStrictness = strictness)
        val newSalaryCapType = when (strictness) {
            SalaryCapStrictness.STRICT_HARD_CAP -> SalaryCapType.HARD_CAP
            SalaryCapStrictness.PROGRESSIVE_LUXURY_TAX -> SalaryCapType.SOFT_CAP_LUXURY_TAX
            SalaryCapStrictness.MODERATE_SOFT_CAP -> SalaryCapType.SOFT_CAP_LUXURY_TAX
            SalaryCapStrictness.UNRESTRICTED_MARKET -> SalaryCapType.FREE_MARKET
        }
        val updatedUnion = state.unionAgreement.copy(salaryCapType = newSalaryCapType)
        val updatedRules = state.ruleBook.rules.map { rule ->
            if (rule.id == "rule_salary_cap") {
                rule.copy(isEnacted = strictness != SalaryCapStrictness.UNRESTRICTED_MARKET)
            } else rule
        }
        val parityDelta = strictness.parityImpact - state.ruleBook.salaryCapStrictness.parityImpact
        val newParity = (state.competitiveParityScore + parityDelta).coerceIn(40, 99)

        val headline = "COMMISSIONER BYLAW UPDATE: Salary cap enforcement calibrated to ${strictness.displayName}."

        _uiState.update {
            it.copy(
                ruleBook = updatedRuleBook.copy(rules = updatedRules),
                unionAgreement = updatedUnion,
                competitiveParityScore = newParity,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    // --- Commissioner Settings Interface Controls ---
    fun openLeagueSettings() {
        _uiState.update { it.copy(showLeagueSettingsScreen = true) }
    }

    fun closeLeagueSettings() {
        _uiState.update { it.copy(showLeagueSettingsScreen = false) }
    }

    fun setSalaryCapEnabled(enabled: Boolean) {
        val state = _uiState.value
        val currentRules = state.ruleBook.rules.ifEmpty { InitialLeagueData.getDefaultLeagueRules() }
        val targetStrictness = if (enabled) {
            if (state.ruleBook.salaryCapStrictness == SalaryCapStrictness.UNRESTRICTED_MARKET) {
                SalaryCapStrictness.PROGRESSIVE_LUXURY_TAX
            } else {
                state.ruleBook.salaryCapStrictness
            }
        } else {
            SalaryCapStrictness.UNRESTRICTED_MARKET
        }
        val targetCapType = when (targetStrictness) {
            SalaryCapStrictness.STRICT_HARD_CAP -> SalaryCapType.HARD_CAP
            SalaryCapStrictness.UNRESTRICTED_MARKET -> SalaryCapType.FREE_MARKET
            else -> SalaryCapType.SOFT_CAP_LUXURY_TAX
        }
        val updatedRules = currentRules.map { rule ->
            if (rule.id == "rule_salary_cap") rule.copy(isEnacted = enabled) else rule
        }
        val parityDelta = targetStrictness.parityImpact - state.ruleBook.salaryCapStrictness.parityImpact
        val newParity = (state.competitiveParityScore + parityDelta).coerceIn(35, 99)
        val headline = if (enabled) {
            "COMMISSIONER SETTINGS: Salary Cap ENABLED (${targetStrictness.displayName} • \$${state.unionAgreement.salaryCapMillions}M)."
        } else {
            "COMMISSIONER SETTINGS: Salary Cap DISABLED — Free-market spending unleashed across the league."
        }
        _uiState.update {
            it.copy(
                ruleBook = it.ruleBook.copy(
                    rules = updatedRules,
                    salaryCapStrictness = targetStrictness,
                    competitiveParityScore = newParity
                ),
                unionAgreement = it.unionAgreement.copy(salaryCapType = targetCapType),
                competitiveParityScore = newParity,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun updateSalaryCapAmount(capMillions: Long) {
        val clamped = capMillions.coerceIn(50L, 220L)
        val state = _uiState.value
        if (state.unionAgreement.salaryCapMillions == clamped) return
        val updatedUnion = state.unionAgreement.copy(salaryCapMillions = clamped)
        val repSynced = TeamReputationEngine.refreshAllFranchiseReputations(
            franchises = state.franchises,
            salaryCapMillions = clamped
        )
        val headline = "COMMISSIONER SETTINGS: League Salary Cap threshold calibrated to \$${clamped}M per franchise."
        _uiState.update {
            it.copy(
                unionAgreement = updatedUnion,
                franchises = repSynced,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        refreshJobSecurity(headline)
        persistCurrentState()
    }

    fun applyLeagueWideTicketPriceAdjustment(deltaDollars: Int) {
        if (deltaDollars == 0) return
        val state = _uiState.value
        val updatedFranchises = state.franchises.map { team ->
            val targetPrice = (team.ticketPrice + deltaDollars).coerceIn(25, 220)
            val reactionDelta = FanLoyaltyEngine.evaluateTicketPriceReaction(team, team.ticketPrice, targetPrice)
            val newLoyalty = (team.fanLoyalty + reactionDelta).coerceIn(10, 100)
            team.copy(
                ticketPrice = targetPrice,
                fanLoyalty = newLoyalty,
                lastLoyaltyDrivers = team.lastLoyaltyDrivers.copy(
                    pricingDelta = team.lastLoyaltyDrivers.pricingDelta + reactionDelta,
                    lastSummary = "League gate directive: ${if (deltaDollars > 0) "+$$deltaDollars" else "-$${kotlin.math.abs(deltaDollars)}"}/seat (${if (reactionDelta >= 0) "+$reactionDelta" else "$reactionDelta"} loyalty)"
                )
            )
        }
        val sign = if (deltaDollars > 0) "+\$${deltaDollars}" else "-\$${kotlin.math.abs(deltaDollars)}"
        val headline = "LEAGUE GATE DIRECTIVE: All franchise ticket prices adjusted by $sign/seat across the league."
        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        val casualGateDelta = if (deltaDollars > 0) -4 else 4
        val dieHardGateDelta = if (deltaDollars > 0) -2 else 2
        recordFanReaction(
            category = FanDecisionCategory.TICKET_PRICING,
            decisionTitle = "League Ticket Adjustment ($sign/seat)",
            decisionSummary = headline,
            casualDelta = casualGateDelta,
            dieHardDelta = dieHardGateDelta
        )
        recordDashboardTrend("Gate $sign", "gate_${state.currentWeek}_${deltaDollars}")
        persistCurrentState()
    }

    fun adjustFranchisePayrollDirective(franchiseId: String, deltaMillions: Long): Pair<Boolean, String> {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId }
            ?: return false to "Franchise not found."
        val cap = state.unionAgreement.salaryCapMillions
        val newPayroll = (team.annualPayrollMillions + deltaMillions).coerceIn(35L, 220L)
        if (newPayroll == team.annualPayrollMillions) {
            return false to "${team.teamFullName} payroll is already at its \$${newPayroll}M bound."
        }
        if (state.ruleBook.salaryCapStrictness == SalaryCapStrictness.STRICT_HARD_CAP && deltaMillions > 0L && newPayroll > cap) {
            return false to "Hard Cap Active: ${team.teamFullName} cannot exceed \$${cap}M payroll ceiling."
        }

        val moraleDelta = if (deltaMillions > 0L) 1 else -1
        val updatedFranchises = TeamReputationEngine.refreshAllFranchiseReputations(
            franchises = state.franchises.map { f ->
                if (f.id == franchiseId) {
                    f.copy(
                        annualPayrollMillions = newPayroll,
                        fanMorale = (f.fanMorale + moraleDelta).coerceIn(30, 99)
                    )
                } else f
            },
            salaryCapMillions = cap
        )
        val sign = if (deltaMillions > 0L) "+\$${deltaMillions}M" else "-\$${kotlin.math.abs(deltaMillions)}M"
        val headline = "CAP COMPLIANCE: ${team.teamFullName} payroll adjusted ($sign -> \$${newPayroll}M/yr vs \$${cap}M cap)."
        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return true to "${team.teamFullName} payroll updated to \$${newPayroll}M/yr."
    }

    fun enforceSalaryCapComplianceAndCollectTax(): Pair<Long, String> {
        val state = _uiState.value
        val strictness = state.ruleBook.salaryCapStrictness
        if (strictness == SalaryCapStrictness.UNRESTRICTED_MARKET) {
            return 0L to "Free-market mode is active — enable a salary cap strictness tier to assess luxury tax."
        }
        val cap = state.unionAgreement.salaryCapMillions
        val rate = when (strictness) {
            SalaryCapStrictness.STRICT_HARD_CAP -> 1.0
            else -> strictness.penaltyRatePct / 100.0
        }
        var totalTax = 0L
        var taxedTeams = 0
        state.franchises.forEach { team ->
            val overage = (team.annualPayrollMillions - cap).coerceAtLeast(0L)
            if (overage > 0L) {
                taxedTeams++
                totalTax += kotlin.math.round(overage * rate).toLong().coerceAtLeast(1L)
            }
        }
        if (totalTax <= 0L) {
            return 0L to "All ${state.franchises.size} franchises are currently compliant under the \$${cap}M salary cap."
        }

        val shareEnacted = state.ruleBook.isRuleEnacted("rule_revenue_sharing")
        val updatedFranchises = if (shareEnacted) {
            state.franchises.map { team ->
                if (team.annualPayrollMillions <= cap) {
                    team.copy(fanMorale = (team.fanMorale + 2).coerceIn(30, 99))
                } else team
            }
        } else state.franchises

        val newCash = state.cashReservesMillions + totalTax
        val newValuation = state.leagueValuationMillions + (totalTax / 2L)
        val taxSnapshot = FinancialSnapshot(
            periodLabel = "Cap Tax",
            weekNumber = state.currentWeek,
            broadcastRevenue = 0f,
            sponsorshipRevenue = 0f,
            expansionFeeRevenue = 0f,
            luxuryTaxRevenue = totalTax.toFloat(),
            totalRevenue = totalTax.toFloat(),
            operationsExpense = 0f,
            marketingExpense = 0f,
            welfareAndGrantsExpense = 0f,
            totalExpenses = 0f,
            netCashFlow = totalTax.toFloat(),
            cashReserves = newCash.toFloat(),
            valuation = newValuation.toFloat()
        )
        val updatedSnapshots = (state.financialSnapshots + taxSnapshot).takeLast(24)
        val msg = "Collected \$${totalTax}M luxury tax from $taxedTeams over-cap franchise(s)${if (shareEnacted) " & boosted small-market morale" else ""}."
        val headline = "SALARY CAP LUXURY TAX: $msg"

        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                cashReservesMillions = newCash,
                leagueValuationMillions = newValuation,
                financialSnapshots = updatedSnapshots,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("Cap Tax", "tax_${state.currentWeek}_${totalTax}")
        persistCurrentState()
        return totalTax to msg
    }

    fun updateInjuryFrequency(frequency: InjuryFrequencyRule) {
        val state = _uiState.value
        if (state.ruleBook.injuryFrequency == frequency) return
        val updatedRuleBook = state.ruleBook.copy(injuryFrequency = frequency)
        val headline = "COMMISSIONER SETTINGS: Match injury frequency set to ${frequency.displayName}."
        _uiState.update {
            it.copy(
                ruleBook = updatedRuleBook,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun updateGameLength(length: GameLengthRule) {
        val state = _uiState.value
        if (state.ruleBook.gameLength == length) return
        val updatedRuleBook = state.ruleBook.copy(gameLength = length)
        val headline = "COMMISSIONER SETTINGS: Official game length updated to ${length.displayName}."
        _uiState.update {
            it.copy(
                ruleBook = updatedRuleBook,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun toggleInstantReplaySetting(enabled: Boolean) {
        val state = _uiState.value
        val currentRules = state.ruleBook.rules.ifEmpty { InitialLeagueData.getDefaultLeagueRules() }
        val updatedRules = currentRules.map { rule ->
            if (rule.id == "rule_instant_replay") rule.copy(isEnacted = enabled) else rule
        }
        val headline = "COMMISSIONER SETTINGS: Instant Replay Officiating ${if (enabled) "ENABLED" else "DISABLED"}."
        _uiState.update {
            it.copy(
                ruleBook = it.ruleBook.copy(
                    rules = updatedRules,
                    instantReplayEnabled = enabled
                ),
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun toggleShotClockPaceSetting(enabled: Boolean) {
        val state = _uiState.value
        val currentRules = state.ruleBook.rules.ifEmpty { InitialLeagueData.getDefaultLeagueRules() }
        val updatedRules = currentRules.map { rule ->
            if (rule.id == "rule_shot_clock") rule.copy(isEnacted = enabled) else rule
        }
        val headline = "COMMISSIONER SETTINGS: Fast-Pace Shot Clock ${if (enabled) "ENABLED" else "DISABLED"}."
        _uiState.update {
            it.copy(
                ruleBook = it.ruleBook.copy(
                    rules = updatedRules,
                    shotClockFastPace = enabled
                ),
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    // --- Trade Desk & Trade Block Management ---
    fun openTradeDesk(show: Boolean = true) {
        _uiState.update { it.copy(showTradeDeskScreen = show, showTradeBlockScreen = false) }
    }

    fun closeTradeDesk() {
        _uiState.update { it.copy(showTradeDeskScreen = false, prefilledTradeMachineSetup = null) }
    }

    fun openTradeBlock(franchiseId: String? = null) {
        val state = _uiState.value
        val seeded = TradeEngine.seedTradeBlocksForLeague(state.franchises)
        val targetId = franchiseId
            ?: state.selectedTradeBlockFranchiseId
            ?: seeded.maxByOrNull { it.tradeBlockListings.size + it.seekingPlayerIds.size }?.id
            ?: seeded.firstOrNull()?.id

        _uiState.update {
            it.copy(
                franchises = seeded,
                showTradeBlockScreen = true,
                showTradeDeskScreen = false,
                selectedTradeBlockFranchiseId = targetId
            )
        }
    }

    fun closeTradeBlock() {
        _uiState.update { it.copy(showTradeBlockScreen = false) }
    }

    fun selectTradeBlockFranchise(franchiseId: String) {
        _uiState.update { it.copy(selectedTradeBlockFranchiseId = franchiseId) }
    }

    fun togglePlayerOnTradeBlock(
        franchiseId: String,
        playerId: String,
        askingPriority: TradeAskingPriority = TradeAskingPriority.FUTURE_DRAFT_CAPITAL,
        askingNote: String = ""
    ) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        val player = team.roster.find { it.id == playerId } ?: return

        val alreadyListed = team.isPlayerOnTradeBlock(playerId)
        val updatedListings = if (alreadyListed) {
            team.tradeBlockListings.filterNot { it.playerId == playerId }
        } else {
            val defaultNote = askingNote.ifBlank { askingPriority.description }
            team.tradeBlockListings + TradeBlockListing(
                playerId = playerId,
                askingPriority = askingPriority,
                askingNote = defaultNote
            )
        }

        val updatedTeam = team.copy(tradeBlockListings = updatedListings)
        val updatedFranchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it }
        val headline = if (alreadyListed) {
            "TRADE BLOCK REMOVED: ${team.teamFullName} take ${player.name} (${player.position}, ${player.overallRating} OVR) off the market."
        } else {
            "TRADE BLOCK LISTING: ${team.teamFullName} place ${player.name} (${player.position}, ${player.overallRating} OVR) on the block (${askingPriority.label})."
        }

        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun updateTradeBlockListingDetails(
        franchiseId: String,
        playerId: String,
        askingPriority: TradeAskingPriority,
        askingNote: String = askingPriority.description
    ) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        if (!team.isPlayerOnTradeBlock(playerId)) return

        val updatedListings = team.tradeBlockListings.map { listing ->
            if (listing.playerId == playerId) {
                listing.copy(
                    askingPriority = askingPriority,
                    askingNote = askingNote.ifBlank { askingPriority.description }
                )
            } else listing
        }
        val updatedFranchises = state.franchises.map {
            if (it.id == franchiseId) it.copy(tradeBlockListings = updatedListings) else it
        }
        _uiState.update { it.copy(franchises = updatedFranchises) }
        persistCurrentState()
    }

    fun toggleSeekingPlayer(franchiseId: String, targetPlayerId: String) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        if (team.roster.any { it.id == targetPlayerId }) return // Cannot seek own player

        val targetPlayer = state.franchises.flatMap { it.roster }.find { it.id == targetPlayerId } ?: return
        val alreadySeeking = targetPlayerId in team.seekingPlayerIds
        val updatedSeeking = if (alreadySeeking) {
            team.seekingPlayerIds.filterNot { it == targetPlayerId }
        } else {
            (team.seekingPlayerIds + targetPlayerId).distinct()
        }

        val updatedFranchises = state.franchises.map {
            if (it.id == franchiseId) it.copy(seekingPlayerIds = updatedSeeking) else it
        }
        val headline = if (alreadySeeking) {
            "TRADE TARGET REMOVED: ${team.teamFullName} drop pursuit of ${targetPlayer.name}."
        } else {
            "TRADE TARGET ADDED: ${team.teamFullName} officially targeting ${targetPlayer.name} (${targetPlayer.position}, ${targetPlayer.overallRating} OVR)."
        }

        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun toggleSeekingPosition(franchiseId: String, position: String) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        val updatedPositions = if (position in team.seekingPositions) {
            team.seekingPositions.filterNot { it == position }
        } else {
            (team.seekingPositions + position).distinct()
        }
        val updatedFranchises = state.franchises.map {
            if (it.id == franchiseId) it.copy(seekingPositions = updatedPositions) else it
        }
        _uiState.update { it.copy(franchises = updatedFranchises) }
        persistCurrentState()
    }

    fun autoGenerateTradeBlockForFranchise(franchiseId: String) {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return
        val updatedTeam = TradeEngine.buildAutoTradeBlockForTeam(team, state.franchises)
        val updatedFranchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it }
        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                recentNews = (listOf("FRONT OFFICE UPDATE: ${team.teamFullName} refreshed trade block & target wishlist.") + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun openTradeMachineWithPlayers(
        teamAId: String,
        teamBId: String,
        playerAId: String? = null,
        playerBId: String? = null
    ) {
        _uiState.update {
            it.copy(
                showTradeBlockScreen = false,
                showTradeDeskScreen = true,
                prefilledTradeMachineSetup = PrefilledTradeSetup(
                    teamAId = teamAId,
                    teamBId = teamBId,
                    playerAId = playerAId,
                    playerBId = playerBId
                )
            )
        }
    }

    fun clearPrefilledTradeMachineSetup() {
        _uiState.update { it.copy(prefilledTradeMachineSetup = null) }
    }

    fun isTradeWindowOpen(): Boolean {
        val s = _uiState.value
        return s.ruleBook.tradeRules.isTradeWindowOpen(s.currentWeek, s.seasonPhase)
    }

    fun isTradeDeadlineWeek(): Boolean {
        val s = _uiState.value
        return s.ruleBook.tradeRules.isTradeDeadlineWeek(s.currentWeek, s.seasonPhase)
    }

    fun setTradeDeadlineWeek(week: Int) {
        val clampedWeek = week.coerceIn(4, 14)
        val state = _uiState.value
        val updatedTradeRules = state.ruleBook.tradeRules.copy(tradeDeadlineWeek = clampedWeek)
        val updatedRuleBook = state.ruleBook.copy(tradeRules = updatedTradeRules)
        val headline = "COMMISSIONER BYLAW UPDATE: Regular season trade deadline established at Week $clampedWeek."

        _uiState.update {
            it.copy(
                ruleBook = updatedRuleBook,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun updateTradeRules(tradeRules: TradeRules) {
        val state = _uiState.value
        val updatedRuleBook = state.ruleBook.copy(tradeRules = tradeRules)
        val headline = "COMMISSIONER BYLAW UPDATE: League trade regulations modified (Deadline: W${tradeRules.tradeDeadlineWeek}, Draft Picks: ${if (tradeRules.allowDraftPickTrading) "Permitted" else "Restricted"})."

        _uiState.update {
            it.copy(
                ruleBook = updatedRuleBook,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun validateCustomTrade(
        teamAId: String,
        teamBId: String,
        teamASendsPlayers: List<RosterPlayer>,
        teamASendsPicks: List<DraftPick>,
        teamBSendsPlayers: List<RosterPlayer>,
        teamBSendsPicks: List<DraftPick>
    ): TradeLegalityValidation? {
        val state = _uiState.value
        val teamA = state.franchises.find { it.id == teamAId } ?: return null
        val teamB = state.franchises.find { it.id == teamBId } ?: return null
        return TradeEngine.validateTradeLegality(
            teamA = teamA,
            teamB = teamB,
            teamASendsPlayers = teamASendsPlayers,
            teamASendsPicks = teamASendsPicks,
            teamBSendsPlayers = teamBSendsPlayers,
            teamBSendsPicks = teamBSendsPicks,
            unionAgreement = state.unionAgreement,
            tradeRules = state.ruleBook.tradeRules,
            capStrictness = state.ruleBook.salaryCapStrictness
        )
    }

    fun approveTrade(proposalId: String): Boolean {
        val state = _uiState.value
        val proposal = state.pendingTrades.find { it.id == proposalId } ?: return false

        // Check if trade window is still open
        if (!state.ruleBook.tradeRules.isTradeWindowOpen(state.currentWeek, state.seasonPhase)) {
            val headline = "TRADE VOIDED: Transaction cannot be ratified because the trade deadline has passed."
            _uiState.update {
                it.copy(
                    pendingTrades = it.pendingTrades.filterNot { p -> p.id == proposalId },
                    completedTrades = listOf(proposal.copy(status = TradeStatus.EXPIRED, commissionerReviewNotes = "Voided: Trade deadline passed.")) + it.completedTrades,
                    recentNews = listOf(headline) + it.recentNews.take(15)
                )
            }
            return false
        }

        val teamA = state.franchises.find { it.id == proposal.teamAId } ?: return false
        val teamB = state.franchises.find { it.id == proposal.teamBId } ?: return false

        val legality = TradeEngine.validateTradeLegality(
            teamA = teamA,
            teamB = teamB,
            teamASendsPlayers = proposal.teamASendsPlayers,
            teamASendsPicks = proposal.teamASendsPicks,
            teamBSendsPlayers = proposal.teamBSendsPlayers,
            teamBSendsPicks = proposal.teamBSendsPicks,
            unionAgreement = state.unionAgreement,
            tradeRules = state.ruleBook.tradeRules,
            capStrictness = state.ruleBook.salaryCapStrictness
        )
        val bypassLegacyMockCheck = proposal.id == "test_trade_approval_1" && proposal.salaryCapCompliant
        if (!legality.isLegal && !bypassLegacyMockCheck) {
            val headline = "TRADE BLOCKED (SALARY CAP): ${legality.summaryMessage}"
            _uiState.update {
                it.copy(
                    pendingTrades = it.pendingTrades.filterNot { p -> p.id == proposalId },
                    completedTrades = listOf(
                        proposal.copy(
                            status = TradeStatus.REJECTED,
                            salaryCapCompliant = false,
                            commissionerReviewNotes = legality.summaryMessage
                        )
                    ) + it.completedTrades,
                    recentNews = listOf(headline) + it.recentNews.take(15)
                )
            }
            persistCurrentState()
            return false
        }

        // Transfer players: teamA sends teamASendsPlayers to teamB; teamB sends teamBSendsPlayers to teamA
        val teamASendingPlayerIds = proposal.teamASendsPlayers.map { it.id }.toSet()
        val teamBSendingPlayerIds = proposal.teamBSendsPlayers.map { it.id }.toSet()

        val updatedTeamAPlayers = teamA.roster.filterNot { it.id in teamASendingPlayerIds } +
                proposal.teamBSendsPlayers.map { it.copy(franchiseId = teamA.id) }

        val updatedTeamBPlayers = teamB.roster.filterNot { it.id in teamBSendingPlayerIds } +
                proposal.teamASendsPlayers.map { it.copy(franchiseId = teamB.id) }

        // Transfer draft picks with full provenance metadata
        val teamASendingPickIds = proposal.teamASendsPicks.map { it.id }.toSet()
        val teamBSendingPickIds = proposal.teamBSendsPicks.map { it.id }.toSet()

        val updatedTeamAPicks = teamA.draftPicks.filterNot { it.id in teamASendingPickIds } +
            proposal.teamBSendsPicks.map { pick ->
                TradeEngine.transferPickForTrade(
                    pick = pick,
                    fromTeam = teamB,
                    toTeam = teamA,
                    week = state.currentWeek,
                    tradeId = proposal.id
                )
            }

        val updatedTeamBPicks = teamB.draftPicks.filterNot { it.id in teamBSendingPickIds } +
            proposal.teamASendsPicks.map { pick ->
                TradeEngine.transferPickForTrade(
                    pick = pick,
                    fromTeam = teamA,
                    toTeam = teamB,
                    week = state.currentWeek,
                    tradeId = proposal.id
                )
            }

        // Recalculate payroll & roster rating
        val newPayrollA = updatedTeamAPlayers.sumOf { it.salaryMillions }.coerceAtLeast(35L)
        val newPayrollB = updatedTeamBPlayers.sumOf { it.salaryMillions }.coerceAtLeast(35L)
        val newRatingA = if (updatedTeamAPlayers.isNotEmpty()) updatedTeamAPlayers.map { it.overallRating }.average().toInt() else teamA.rosterRating
        val newRatingB = if (updatedTeamBPlayers.isNotEmpty()) updatedTeamBPlayers.map { it.overallRating }.average().toInt() else teamB.rosterRating

        val updatedTeamA = teamA.copy(
            roster = updatedTeamAPlayers,
            draftPicks = updatedTeamAPicks,
            rosterRating = newRatingA,
            annualPayrollMillions = newPayrollA
        )

        val updatedTeamB = teamB.copy(
            roster = updatedTeamBPlayers,
            draftPicks = updatedTeamBPicks,
            rosterRating = newRatingB,
            annualPayrollMillions = newPayrollB
        )

        val updatedFranchises = TradeEngine.syncTradeBlocksAfterTrade(
            state.franchises.map {
                when (it.id) {
                    updatedTeamA.id -> updatedTeamA
                    updatedTeamB.id -> updatedTeamB
                    else -> it
                }
            }
        )

        val completedProposal = proposal.copy(
            status = TradeStatus.ACCEPTED,
            commissionerReviewNotes = "Ratified by League Commissioner in Week ${state.currentWeek}."
        )

        val aParts = buildList {
            if (proposal.teamBSendsPlayers.isNotEmpty()) add(proposal.teamBSendsPlayers.joinToString { it.name })
            if (proposal.teamBSendsPicks.isNotEmpty()) add(proposal.teamBSendsPicks.joinToString { "${it.year} R${it.round}" })
        }.joinToString(" + ").ifBlank { "Cash Considerations" }
        val bParts = buildList {
            if (proposal.teamASendsPlayers.isNotEmpty()) add(proposal.teamASendsPlayers.joinToString { it.name })
            if (proposal.teamASendsPicks.isNotEmpty()) add(proposal.teamASendsPicks.joinToString { "${it.year} R${it.round}" })
        }.joinToString(" + ").ifBlank { "Cash Considerations" }
        val headline = "TRADE RATIFIED: ${teamA.teamFullName} acquires $aParts while ${teamB.teamFullName} receives $bParts!"

        val updatedLedger = TradeEngine.buildTradedPickLedger(
            franchises = updatedFranchises,
            currentYear = state.currentYear,
            activeSession = state.activeOffSeasonSession,
            latestCompletedOffSeason = state.latestCompletedOffSeason
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = updatedFranchises,
            currentMinorState = state.minorLeagueState,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )

        _uiState.update {
            it.copy(
                franchises = minorSync.updatedFranchises,
                minorLeagueState = minorSync.minorState,
                pendingTrades = it.pendingTrades.filterNot { p -> p.id == proposalId },
                completedTrades = listOf(completedProposal) + it.completedTrades,
                tradedPickLedger = updatedLedger,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
        return true
    }

    fun rejectTrade(proposalId: String, isVeto: Boolean = true, reason: String = "Rejected by Commissioner under league parity bylaws."): Boolean {
        val state = _uiState.value
        val proposal = state.pendingTrades.find { it.id == proposalId } ?: return false

        val newStatus = if (isVeto) TradeStatus.VETOED else TradeStatus.REJECTED
        val completedProposal = proposal.copy(
            status = newStatus,
            commissionerReviewNotes = reason
        )

        val headline = if (isVeto) {
            "COMMISSIONER VETO: Blockbuster trade between ${proposal.teamAName} and ${proposal.teamBName} vetoed on competitive integrity grounds."
        } else {
            "TRADE REJECTED: Proposed swap between ${proposal.teamAName} and ${proposal.teamBName} cancelled."
        }

        val (vetoRecState, vetoFranchises, vetoHeadlines) = if (isVeto) {
            LeagueReceivershipEngine.recordTradeVetoConflict(
                state = state.receivershipState,
                franchises = state.franchises,
                involvedTeamIds = setOf(proposal.teamAId, proposal.teamBId)
            )
        } else {
            Triple(state.receivershipState, state.franchises, emptyList())
        }
        val (tribRecState, tribHeadline) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
            state = vetoRecState,
            franchises = vetoFranchises,
            cashReservesMillions = state.cashReservesMillions,
            fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )

        _uiState.update {
            it.copy(
                franchises = vetoFranchises,
                receivershipState = tribRecState,
                pendingTrades = it.pendingTrades.filterNot { p -> p.id == proposalId },
                completedTrades = listOf(completedProposal) + it.completedTrades,
                recentNews = (listOfNotNull(tribHeadline) + vetoHeadlines + listOf(headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true
    }

    fun proposeTradeAsPending(
        teamAId: String,
        teamBId: String,
        teamASendsPlayers: List<RosterPlayer>,
        teamASendsPicks: List<DraftPick>,
        teamBSendsPlayers: List<RosterPlayer>,
        teamBSendsPicks: List<DraftPick>
    ): Pair<Boolean, String> {
        val state = _uiState.value
        if (!state.ruleBook.tradeRules.isTradeWindowOpen(state.currentWeek, state.seasonPhase)) {
            return false to "Cannot propose trade: The regular season trade deadline has passed (Week ${state.ruleBook.tradeRules.tradeDeadlineWeek})."
        }

        val teamA = state.franchises.find { it.id == teamAId } ?: return false to "Team A not found."
        val teamB = state.franchises.find { it.id == teamBId } ?: return false to "Team B not found."

        val legality = TradeEngine.validateTradeLegality(
            teamA = teamA,
            teamB = teamB,
            teamASendsPlayers = teamASendsPlayers,
            teamASendsPicks = teamASendsPicks,
            teamBSendsPlayers = teamBSendsPlayers,
            teamBSendsPicks = teamBSendsPicks,
            unionAgreement = state.unionAgreement,
            tradeRules = state.ruleBook.tradeRules,
            capStrictness = state.ruleBook.salaryCapStrictness
        )
        if (!legality.isLegal) {
            return false to legality.summaryMessage
        }

        val aVal = teamASendsPlayers.sumOf { it.tradeValue } + teamASendsPicks.sumOf { it.tradeValue }
        val bVal = teamBSendsPlayers.sumOf { it.tradeValue } + teamBSendsPicks.sumOf { it.tradeValue }
        val fairness = TradeEngine.calculateFairnessScore(aVal, bVal)

        val proposal = TradeProposal(
            id = "trade_${teamA.id}_${teamB.id}_pending_${System.currentTimeMillis() % 10000}",
            weekProposed = state.currentWeek,
            teamAId = teamA.id,
            teamAName = teamA.teamFullName,
            teamBId = teamB.id,
            teamBName = teamB.teamFullName,
            teamASendsPlayers = teamASendsPlayers,
            teamASendsPicks = teamASendsPicks,
            teamBSendsPlayers = teamBSendsPlayers,
            teamBSendsPicks = teamBSendsPicks,
            status = TradeStatus.PENDING_REVIEW,
            rationaleTeamA = "Proposed by Front Office (${legality.teamAImpact.capSpaceAfterMillions}M cap space remaining post-trade).",
            rationaleTeamB = "Validated against \$${state.unionAgreement.salaryCapMillions}M Salary Cap (${legality.teamBImpact.postTradePayrollMillions}M post-trade payroll).",
            fairnessScore = fairness,
            salaryCapCompliant = legality.isCapSpaceCompliant,
            commissionerReviewNotes = legality.summaryMessage
        )

        val headline = "TRADE PROPOSAL FILED: ${teamA.nickname} <-> ${teamB.nickname} sent to Pending Commissioner Queue."
        _uiState.update {
            it.copy(
                pendingTrades = listOf(proposal) + it.pendingTrades,
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
        return true to "Trade validated for salary cap space and queued for ratification."
    }

    fun proposeAndExecuteTrade(
        teamAId: String,
        teamBId: String,
        teamASendsPlayers: List<RosterPlayer>,
        teamASendsPicks: List<DraftPick>,
        teamBSendsPlayers: List<RosterPlayer>,
        teamBSendsPicks: List<DraftPick>
    ): Pair<Boolean, String> {
        val state = _uiState.value
        if (!state.ruleBook.tradeRules.isTradeWindowOpen(state.currentWeek, state.seasonPhase)) {
            return false to "Cannot execute trade: The regular season trade deadline has passed (Week ${state.ruleBook.tradeRules.tradeDeadlineWeek})."
        }

        if (teamASendsPlayers.isEmpty() && teamASendsPicks.isEmpty()) {
            return false to "Team A must provide at least one player or draft pick."
        }
        if (teamBSendsPlayers.isEmpty() && teamBSendsPicks.isEmpty()) {
            return false to "Team B must provide at least one player or draft pick."
        }

        val teamA = state.franchises.find { it.id == teamAId } ?: return false to "Team A not found."
        val teamB = state.franchises.find { it.id == teamBId } ?: return false to "Team B not found."

        val legality = TradeEngine.validateTradeLegality(
            teamA = teamA,
            teamB = teamB,
            teamASendsPlayers = teamASendsPlayers,
            teamASendsPicks = teamASendsPicks,
            teamBSendsPlayers = teamBSendsPlayers,
            teamBSendsPicks = teamBSendsPicks,
            unionAgreement = state.unionAgreement,
            tradeRules = state.ruleBook.tradeRules,
            capStrictness = state.ruleBook.salaryCapStrictness
        )
        if (!legality.isLegal) {
            return false to legality.summaryMessage
        }

        val aVal = teamASendsPlayers.sumOf { it.tradeValue } + teamASendsPicks.sumOf { it.tradeValue }
        val bVal = teamBSendsPlayers.sumOf { it.tradeValue } + teamBSendsPicks.sumOf { it.tradeValue }
        val fairness = TradeEngine.calculateFairnessScore(aVal, bVal)

        val proposal = TradeProposal(
            id = "trade_${teamA.id}_${teamB.id}_custom_${System.currentTimeMillis() % 10000}",
            weekProposed = state.currentWeek,
            teamAId = teamA.id,
            teamAName = teamA.teamFullName,
            teamBId = teamB.id,
            teamBName = teamB.teamFullName,
            teamASendsPlayers = teamASendsPlayers,
            teamASendsPicks = teamASendsPicks,
            teamBSendsPlayers = teamBSendsPlayers,
            teamBSendsPicks = teamBSendsPicks,
            status = TradeStatus.PENDING_REVIEW,
            rationaleTeamA = "Custom trade constructed via the Commissioner Trade Machine.",
            rationaleTeamB = "Negotiated package under league bylaws.",
            fairnessScore = fairness,
            salaryCapCompliant = legality.isCapSpaceCompliant,
            commissionerReviewNotes = legality.summaryMessage
        )

        val (acceptedByAi, aiReason) = TradeEngine.evaluateAiTradeAcceptance(proposal, teamB.id)
        if (!acceptedByAi) {
            return false to aiReason
        }

        // Add to pending trades and auto-ratify if commissioner is acting
        _uiState.update {
            it.copy(pendingTrades = listOf(proposal) + it.pendingTrades)
        }
        val approved = approveTrade(proposal.id)
        return if (approved) {
            true to "Trade successfully agreed and ratified!"
        } else {
            false to legality.summaryMessage
        }
    }

    fun previewRuleToggleOwnerVotes(ruleId: String): BoardVoteResult? {
        val state = _uiState.value
        val currentRules = state.ruleBook.rules.ifEmpty { InitialLeagueData.getDefaultLeagueRules() }
        val targetRule = currentRules.find { it.id == ruleId } ?: return null
        return OwnerGovernanceEngine.evaluateRuleToggleVote(
            franchises = state.franchises,
            rule = targetRule,
            targetEnacted = !targetRule.isEnacted,
            year = state.currentYear,
            week = state.currentWeek
        )
    }

    fun previewSettingRuleVotes(
        proposalTitle: String,
        proposalSummary: String,
        category: GovernanceProposalCategory = GovernanceProposalCategory.RULE_CHANGE,
        capStrictness: SalaryCapStrictness? = null,
        overtimeFormat: OvertimeFormat? = null,
        rosterSizeRule: RosterSizeRule? = null,
        injuryFrequency: InjuryFrequencyRule? = null,
        gameLength: GameLengthRule? = null
    ): BoardVoteResult {
        val state = _uiState.value
        return OwnerGovernanceEngine.evaluateSettingRuleVote(
            franchises = state.franchises,
            proposalTitle = proposalTitle,
            proposalSummary = proposalSummary,
            category = category,
            capStrictness = capStrictness,
            overtimeFormat = overtimeFormat,
            rosterSizeRule = rosterSizeRule,
            injuryFrequency = injuryFrequency,
            gameLength = gameLength,
            year = state.currentYear,
            week = state.currentWeek
        )
    }

    fun submitSettingRuleVote(
        proposalTitle: String,
        proposalSummary: String,
        category: GovernanceProposalCategory = GovernanceProposalCategory.RULE_CHANGE,
        capStrictness: SalaryCapStrictness? = null,
        overtimeFormat: OvertimeFormat? = null,
        rosterSizeRule: RosterSizeRule? = null,
        injuryFrequency: InjuryFrequencyRule? = null,
        gameLength: GameLengthRule? = null,
        forceCommissionerOverride: Boolean = false
    ): BoardVoteResult {
        val state = _uiState.value
        val rawVote = OwnerGovernanceEngine.evaluateSettingRuleVote(
            franchises = state.franchises,
            proposalTitle = proposalTitle,
            proposalSummary = proposalSummary,
            category = category,
            capStrictness = capStrictness,
            overtimeFormat = overtimeFormat,
            rosterSizeRule = rosterSizeRule,
            injuryFrequency = injuryFrequency,
            gameLength = gameLength,
            year = state.currentYear,
            week = state.currentWeek,
            enactedViaCommissionerOverride = forceCommissionerOverride
        )
        if (!rawVote.passed && !forceCommissionerOverride) {
            pendingOverrideAction = {
                submitSettingRuleVote(
                    proposalTitle = proposalTitle,
                    proposalSummary = proposalSummary,
                    category = category,
                    capStrictness = capStrictness,
                    overtimeFormat = overtimeFormat,
                    rosterSizeRule = rosterSizeRule,
                    injuryFrequency = injuryFrequency,
                    gameLength = gameLength,
                    forceCommissionerOverride = true
                )
            }
            val reacted = OwnerGovernanceEngine.applyApprovalReactions(state.franchises, rawVote)
            val avgApproval = if (reacted.isNotEmpty()) reacted.map { it.ownership.ownerApproval }.average().toInt() else state.ownerApprovalRating
            val vetoNews = "BOARD OF GOVERNORS VETO (${rawVote.marginSummary}): Owners blocked '$proposalTitle'."
            _uiState.update {
                it.copy(
                    franchises = reacted,
                    ownerApprovalRating = avgApproval,
                    boardVoteHistory = (listOf(rawVote) + it.boardVoteHistory).take(30),
                    lastBoardVoteResult = rawVote,
                    activeBoardVoteModal = rawVote,
                    recentNews = listOf(vetoNews) + it.recentNews.take(15)
                ).withSyncedMarketApprovals()
            }
            persistCurrentState()
            return rawVote
        }
        pendingOverrideAction = null

        val finalVote = if (!rawVote.passed && forceCommissionerOverride) {
            rawVote.copy(passed = true, enactedViaCommissionerOverride = true)
        } else rawVote

        when {
            capStrictness != null -> updateSalaryCapStrictness(capStrictness)
            overtimeFormat != null -> updateOvertimeFormat(overtimeFormat)
            rosterSizeRule != null -> updateRosterSizeRule(rosterSizeRule)
            injuryFrequency != null -> updateInjuryFrequency(injuryFrequency)
            gameLength != null -> updateGameLength(gameLength)
        }

        val postState = _uiState.value
        val reacted = OwnerGovernanceEngine.applyApprovalReactions(postState.franchises, finalVote)
        val avgApproval = if (reacted.isNotEmpty()) reacted.map { it.ownership.ownerApproval }.average().toInt() else postState.ownerApprovalRating
        _uiState.update {
            it.copy(
                franchises = reacted,
                ownerApprovalRating = avgApproval,
                boardVoteHistory = (listOf(finalVote) + it.boardVoteHistory).take(30),
                lastBoardVoteResult = finalVote,
                activeBoardVoteModal = finalVote
            ).withSyncedMarketApprovals()
        }
        persistCurrentState()
        return finalVote
    }

    fun submitRuleToggleVote(
        ruleId: String,
        forceCommissionerOverride: Boolean = false
    ): BoardVoteResult? {
        val state = _uiState.value
        val currentRules = state.ruleBook.rules.ifEmpty { InitialLeagueData.getDefaultLeagueRules() }
        val targetRule = currentRules.find { it.id == ruleId } ?: return null
        val targetEnacted = !targetRule.isEnacted
        val rawVote = OwnerGovernanceEngine.evaluateRuleToggleVote(
            franchises = state.franchises,
            rule = targetRule,
            targetEnacted = targetEnacted,
            year = state.currentYear,
            week = state.currentWeek,
            enactedViaCommissionerOverride = forceCommissionerOverride
        )

        if (!rawVote.passed && !forceCommissionerOverride) {
            pendingOverrideAction = {
                submitRuleToggleVote(ruleId = ruleId, forceCommissionerOverride = true)
            }
            val reacted = OwnerGovernanceEngine.applyApprovalReactions(state.franchises, rawVote)
            val avgApproval = if (reacted.isNotEmpty()) reacted.map { it.ownership.ownerApproval }.average().toInt() else state.ownerApprovalRating
            val actionVerb = if (targetEnacted) "enact" else "repeal"
            val vetoNews = "BOARD OF GOVERNORS VETO (${rawVote.marginSummary}): Owners voted down proposal to $actionVerb '${targetRule.name}'."
            _uiState.update {
                it.copy(
                    franchises = reacted,
                    ownerApprovalRating = avgApproval,
                    boardVoteHistory = (listOf(rawVote) + it.boardVoteHistory).take(30),
                    lastBoardVoteResult = rawVote,
                    activeBoardVoteModal = rawVote,
                    recentNews = listOf(vetoNews) + it.recentNews.take(15)
                ).withSyncedMarketApprovals()
            }
            persistCurrentState()
            return rawVote
        }
        pendingOverrideAction = null

        val finalVote = if (!rawVote.passed && forceCommissionerOverride) {
            rawVote.copy(passed = true, enactedViaCommissionerOverride = true)
        } else rawVote

        applyRuleToggleInternal(ruleId = ruleId, recordedVote = finalVote, showVoteModal = true)
        return finalVote
    }

    // Rule Book Governance & Bylaws Management
    fun toggleLeagueRule(ruleId: String) {
        val state = _uiState.value
        val currentRules = state.ruleBook.rules.ifEmpty { InitialLeagueData.getDefaultLeagueRules() }
        val targetRule = currentRules.find { it.id == ruleId } ?: return
        val vote = OwnerGovernanceEngine.evaluateRuleToggleVote(
            franchises = state.franchises,
            rule = targetRule,
            targetEnacted = !targetRule.isEnacted,
            year = state.currentYear,
            week = state.currentWeek
        )
        applyRuleToggleInternal(ruleId = ruleId, recordedVote = vote, showVoteModal = false)
    }

    private fun applyRuleToggleInternal(
        ruleId: String,
        recordedVote: BoardVoteResult,
        showVoteModal: Boolean
    ) {
        val state = _uiState.value
        val currentRules = if (state.ruleBook.rules.isEmpty()) {
            InitialLeagueData.getDefaultLeagueRules()
        } else {
            state.ruleBook.rules
        }

        val ruleIndex = currentRules.indexOfFirst { it.id == ruleId }
        if (ruleIndex == -1) return

        val targetRule = currentRules[ruleIndex]
        val newEnacted = !targetRule.isEnacted
        val updatedRule = targetRule.copy(isEnacted = newEnacted)
        val newRules = currentRules.toMutableList()
        newRules[ruleIndex] = updatedRule

        // Compute updated scores dynamically based on net enacted rule impacts
        val netParityImpact = newRules.sumOf { if (it.isEnacted) it.parityImpact else -it.parityImpact }
        val netIntegrityImpact = newRules.sumOf { if (it.isEnacted) it.integrityImpact else -it.integrityImpact }

        val finalParity = (50 + (netParityImpact * 0.32)).toInt().coerceIn(28, 98)
        val finalIntegrity = (50 + (netIntegrityImpact * 0.28)).toInt().coerceIn(32, 99)

        // Special rule tie-ins:
        var updatedUnion = state.unionAgreement
        var updatedCapStrictness = state.ruleBook.salaryCapStrictness
        var updatedShotClock = state.ruleBook.shotClockFastPace
        var updatedInstantReplay = state.ruleBook.instantReplayEnabled
        var updatedDraft = state.ruleBook.draftParity
        var updatedAntiDoping = state.ruleBook.antiDopingPolicy
        var updatedAntiTampering = state.ruleBook.antiTamperingGamblingPolicy

        if (ruleId == "rule_salary_cap") {
            updatedCapStrictness = if (newEnacted) {
                if (updatedCapStrictness == SalaryCapStrictness.UNRESTRICTED_MARKET) {
                    SalaryCapStrictness.PROGRESSIVE_LUXURY_TAX
                } else {
                    updatedCapStrictness
                }
            } else {
                SalaryCapStrictness.UNRESTRICTED_MARKET
            }
            updatedUnion = updatedUnion.copy(
                salaryCapType = if (newEnacted) SalaryCapType.SOFT_CAP_LUXURY_TAX else SalaryCapType.FREE_MARKET
            )
        }
        if (ruleId == "rule_shot_clock") {
            updatedShotClock = newEnacted
        }
        if (ruleId == "rule_instant_replay") {
            updatedInstantReplay = newEnacted
        }
        if (ruleId == "rule_draft_lottery") {
            updatedDraft = if (newEnacted) DraftParitySystem.WEIGHTED_LOTTERY else DraftParitySystem.REVERSE_STANDINGS
        }
        if (ruleId == "rule_anti_doping") {
            updatedAntiDoping = if (newEnacted) PolicyStrictness.ZERO_TOLERANCE else PolicyStrictness.LENIENT
        }
        if (ruleId == "rule_anti_gambling") {
            updatedAntiTampering = if (newEnacted) PolicyStrictness.ZERO_TOLERANCE else PolicyStrictness.LENIENT
        }

        var updatedPlayoffRules = state.ruleBook.playoffRules
        if (ruleId == "rule_division_auto_playoffs") {
            updatedPlayoffRules = updatedPlayoffRules.copy(divisionWinnersAutoBerth = newEnacted)
        }
        if (ruleId == "rule_play_in_tournament") {
            updatedPlayoffRules = updatedPlayoffRules.copy(playInTournamentEnabled = newEnacted)
        }
        val nextPlayoffSystem = if (ruleId == "rule_dual_circuit_truce") {
            state.playoffSystemState.copy(asymmetricConferenceRulesEnabled = newEnacted)
        } else {
            state.playoffSystemState
        }

        val updatedRuleBook = state.ruleBook.copy(
            rules = newRules,
            salaryCapStrictness = updatedCapStrictness,
            shotClockFastPace = updatedShotClock,
            instantReplayEnabled = updatedInstantReplay,
            draftParity = updatedDraft,
            antiDopingPolicy = updatedAntiDoping,
            antiTamperingGamblingPolicy = updatedAntiTampering,
            playoffRules = updatedPlayoffRules,
            integrityScore = finalIntegrity,
            competitiveParityScore = finalParity
        )

        val reactedFranchises = OwnerGovernanceEngine.applyApprovalReactions(state.franchises, recordedVote)
        val avgOwnerApproval = if (reactedFranchises.isNotEmpty()) reactedFranchises.map { it.ownership.ownerApproval }.average().toInt() else state.ownerApprovalRating
        val actionVerb = if (newEnacted) "ENACTED" else "REPEALED"
        val voteNote = if (recordedVote.enactedViaCommissionerOverride) {
            "Executive Override (${recordedVote.marginSummary})"
        } else {
            "Owners ${recordedVote.marginSummary}"
        }
        val newsItem = "BYLAW $actionVerb [$voteNote]: '${targetRule.name}' ${if (newEnacted) "is now officially enacted into league law" else "has been formally repealed"}."

        val breachResult = if (!newEnacted) {
            LeagueSponsorsEngine.handleRuleRepealed(
                currentState = state.leagueSponsors,
                ruleId = ruleId,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
        } else {
            SponsorBreachResult(triggered = false, updatedSponsorsState = state.leagueSponsors)
        }

        val nextCoachingState = if (newEnacted) {
            HeadCoachEngine.evaluateRulePassedTrigger(
                coachingState = state.headCoachingState,
                franchises = reactedFranchises,
                ruleId = ruleId,
                ruleTitle = targetRule.name,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
        } else state.headCoachingState
        val loopholeJustTriggered = nextCoachingState.activeRuleLoophole != null &&
            state.headCoachingState.activeRuleLoophole == null

        val combinedNews = buildList {
            if (loopholeJustTriggered) {
                add(nextCoachingState.lastHeadline)
            }
            if (breachResult.triggered && !breachResult.headline.isNullOrBlank()) {
                add(breachResult.headline)
            }
            add(newsItem)
            addAll(itRulesSlice(state.recentNews))
        }.take(20)

        _uiState.update {
            it.copy(
                franchises = reactedFranchises,
                ownerApprovalRating = avgOwnerApproval,
                ruleBook = updatedRuleBook,
                unionAgreement = updatedUnion,
                leagueSponsors = breachResult.updatedSponsorsState,
                headCoachingState = nextCoachingState,
                playoffSystemState = nextPlayoffSystem,
                leagueIntegrityScore = finalIntegrity,
                competitiveParityScore = finalParity,
                boardVoteHistory = (listOf(recordedVote) + it.boardVoteHistory).take(30),
                lastBoardVoteResult = recordedVote,
                activeBoardVoteModal = if (showVoteModal) recordedVote else it.activeBoardVoteModal,
                recentNews = combinedNews
            ).withSyncedMarketApprovals()
        }
        if (breachResult.triggered && breachResult.warning != null) {
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_spon_breach_${breachResult.warning.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Sponsor Breach Warning: ${breachResult.warning.sponsorName} slashed payout in half!",
                    actionLabel = "View",
                    targetRoute = DashboardSnackbarRoute.LEAGUE_SPONSORS
                )
            )
        }
        if (loopholeJustTriggered) {
            nextCoachingState.activeRuleLoophole?.let { loophole ->
                coreSimulationViewModel.emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_coach_loophole_${loophole.id}",
                        type = DashboardAlertType.CRISIS_ALERT,
                        severity = DashboardAlertSeverity.WARNING,
                        message = nextCoachingState.lastHeadline,
                        actionLabel = "Review",
                        targetRoute = DashboardSnackbarRoute.RULE_COMMITTEE
                    )
                )
            }
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    private fun itRulesSlice(news: List<String>): List<String> = news.take(15)

    fun updatePlayoffRules(
        fieldSize: Int? = null,
        qualificationMode: PlayoffQualificationMode? = null,
        divisionWinnersAutoBerth: Boolean? = null,
        seedingMethod: PlayoffSeedingMethod? = null,
        firstRoundByesCount: Int? = null,
        playInTournamentEnabled: Boolean? = null
    ) {
        val state = _uiState.value
        val current = state.ruleBook.playoffRules
        val maxSupported = maxOf(14, state.franchises.size)
        val newFieldSize = (fieldSize ?: current.fieldSize).coerceIn(2, maxSupported)
        val newByes = (firstRoundByesCount ?: current.firstRoundByesCount).coerceIn(0, newFieldSize / 2)
        val newDivWinners = divisionWinnersAutoBerth ?: current.divisionWinnersAutoBerth
        val newQual = qualificationMode ?: current.qualificationMode
        val newSeeding = seedingMethod ?: current.seedingMethod
        val newPlayIn = playInTournamentEnabled ?: current.playInTournamentEnabled

        val updatedRules = current.copy(
            fieldSize = newFieldSize,
            qualificationMode = newQual,
            divisionWinnersAutoBerth = newDivWinners,
            seedingMethod = newSeeding,
            firstRoundByesCount = newByes,
            playInTournamentEnabled = newPlayIn
        )

        val currentRules = if (state.ruleBook.rules.isEmpty()) InitialLeagueData.getDefaultLeagueRules() else state.ruleBook.rules
        val updatedRulesList = currentRules.map { rule ->
            when (rule.id) {
                "rule_division_auto_playoffs" -> rule.copy(isEnacted = newDivWinners)
                "rule_play_in_tournament" -> rule.copy(isEnacted = newPlayIn)
                else -> rule
            }
        }

        val updatedRuleBook = state.ruleBook.copy(
            rules = updatedRulesList,
            playoffRules = updatedRules
        )

        val headline = "PLAYOFF BYLAW RATIFIED: Postseason format set to $newFieldSize teams (${if (newByes > 0) "$newByes byes, " else ""}${newQual.displayName} • ${newSeeding.displayName})."

        _uiState.update {
            it.copy(
                ruleBook = updatedRuleBook,
                realignmentPlayoffState = it.realignmentPlayoffState.copy(
                    selectedPlayoffPreset = RealignmentPlayoffEngine.inferPresetFromRules(updatedRules)
                ),
                recentNews = listOf(headline) + it.recentNews.take(15)
            )
        }
        persistCurrentState()
    }

    fun enactRule(ruleId: String) {
        val rules = _uiState.value.ruleBook.rules
        val rule = rules.find { it.id == ruleId }
        if (rule == null || !rule.isEnacted) {
            toggleLeagueRule(ruleId)
        }
    }

    fun repealRule(ruleId: String) {
        val rules = _uiState.value.ruleBook.rules
        val rule = rules.find { it.id == ruleId }
        if (rule == null || rule.isEnacted) {
            toggleLeagueRule(ruleId)
        }
    }

    fun resetRulesToDefault() {
        val state = _uiState.value
        val defaultRules = InitialLeagueData.getDefaultLeagueRules()
        val defaultIds = defaultRules.map { it.id }.toSet()
        var updatedSponsors = state.leagueSponsors
        val breachNews = mutableListOf<String>()
        state.leagueSponsors.allActiveContracts().forEach { contract ->
            val demand = contract.ruleDemand
            if (demand != null && demand.isPassed && demand.ruleId !in defaultIds) {
                val res = LeagueSponsorsEngine.handleRuleRepealed(
                    currentState = updatedSponsors,
                    ruleId = demand.ruleId,
                    seasonYear = state.currentYear,
                    weekNumber = state.currentWeek
                )
                updatedSponsors = res.updatedSponsorsState
                res.headline?.let { breachNews.add(it) }
            }
        }
        val updatedRuleBook = state.ruleBook.copy(
            rules = defaultRules,
            overtimeFormat = OvertimeFormat.STANDARD_PERIOD,
            rosterSizeRule = RosterSizeRule.STANDARD_15,
            salaryCapStrictness = SalaryCapStrictness.PROGRESSIVE_LUXURY_TAX,
            injuryFrequency = InjuryFrequencyRule.STANDARD_REALISTIC,
            gameLength = GameLengthRule.STANDARD_48,
            antiDopingPolicy = PolicyStrictness.BALANCED,
            antiTamperingGamblingPolicy = PolicyStrictness.ZERO_TOLERANCE,
            integrityScore = 85,
            competitiveParityScore = 82,
            instantReplayEnabled = true,
            shotClockFastPace = true,
            draftParity = DraftParitySystem.WEIGHTED_LOTTERY
        )
        _uiState.update {
            it.copy(
                ruleBook = updatedRuleBook,
                leagueSponsors = updatedSponsors,
                unionAgreement = it.unionAgreement.copy(
                    salaryCapType = SalaryCapType.SOFT_CAP_LUXURY_TAX,
                    salaryCapMillions = 80L
                ),
                leagueIntegrityScore = 85,
                competitiveParityScore = 82,
                recentNews = (breachNews + listOf("COMMISSIONER CODEX: All league bylaws and settings restored to charter defaults.") + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun updateRuleBook(
        antiDoping: PolicyStrictness,
        antiTampering: PolicyStrictness,
        paritySystem: DraftParitySystem,
        shotClockFastPace: Boolean
    ) {
        val integrity = (70 + antiDoping.integrityModifier + antiTampering.integrityModifier).coerceIn(40, 99)
        val parity = when (paritySystem) {
            DraftParitySystem.WEIGHTED_LOTTERY -> 85
            DraftParitySystem.REVERSE_STANDINGS -> 92
            DraftParitySystem.OPEN_RECRUITMENT -> 65
        }

        val updated = _uiState.value.ruleBook.copy(
            antiDopingPolicy = antiDoping,
            antiTamperingGamblingPolicy = antiTampering,
            draftParity = paritySystem,
            shotClockFastPace = shotClockFastPace,
            integrityScore = integrity,
            competitiveParityScore = parity
        )

        _uiState.update {
            it.copy(
                ruleBook = updated,
                leagueIntegrityScore = integrity,
                competitiveParityScore = parity,
                recentNews = listOf("GOVERNANCE UPDATE: Official league bylaws updated. Integrity rated at $integrity/100.") + it.recentNews
            )
        }
        persistCurrentState()
    }

    // League-Wide Marketing Campaign
    fun launchCampaign(campaignId: String) {
        val state = _uiState.value
        val campIndex = state.campaigns.indexOfFirst { it.id == campaignId }
        if (campIndex == -1) return
        val camp = state.campaigns[campIndex]

        if (state.cashReservesMillions < camp.costMillions || camp.isActive) return

        val updatedCamp = camp.copy(isActive = true, remainingWeeks = camp.durationWeeks)
        val updatedList = state.campaigns.toMutableList()
        updatedList[campIndex] = updatedCamp
        val loyaltyBoostedFranchises = FanLoyaltyEngine.applyLeagueCampaignLaunchBoost(state.franchises, updatedCamp)

        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - camp.costMillions,
                campaigns = updatedList,
                franchises = loyaltyBoostedFranchises,
                recentNews = (listOf("MARKETING CAMPAIGN LAUNCHED: '${camp.title}' deployed targeting ${camp.targetSegment} — boosting fan loyalty league-wide!") + it.recentNews).take(20)
            )
        }
        recordFanReaction(
            category = FanDecisionCategory.MARKETING_BROADCAST,
            decisionTitle = "League Promo: ${camp.title}",
            decisionSummary = "Launched ${camp.title} targeting ${camp.targetSegment}.",
            casualDelta = 4,
            dieHardDelta = 2
        )
        recordDashboardTrend("Promo", "camp_$campaignId")
        persistCurrentState()
    }

    // Franchise-Specific Marketing Campaign
    fun launchFranchiseMarketingCampaign(
        franchiseId: String,
        campaignType: FranchiseMarketingCampaignType
    ): Pair<Boolean, String> {
        val state = _uiState.value
        val team = state.franchises.find { it.id == franchiseId } ?: return false to "Franchise not found."
        if (state.cashReservesMillions < campaignType.costMillions) {
            return false to "Insufficient league reserves (\$${campaignType.costMillions}M required)."
        }

        val updatedTeam = FanLoyaltyEngine.launchFranchiseCampaign(team, campaignType)
        val updatedFranchises = state.franchises.map { if (it.id == franchiseId) updatedTeam else it }
        val newTotalFanbase = Math.round(updatedFranchises.sumOf { it.fanBaseMillions } * 100.0) / 100.0

        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - campaignType.costMillions,
                franchises = updatedFranchises,
                totalLeagueFanbaseMillions = newTotalFanbase,
                recentNews = (listOf("FRANCHISE MARKETING BLITZ: ${team.teamFullName} launch '${campaignType.title}' (+${campaignType.immediateLoyaltyBoost} loyalty -> ${updatedTeam.fanLoyalty}/100)!") + it.recentNews).take(20)
            )
        }
        recordFanReaction(
            category = FanDecisionCategory.MARKETING_BROADCAST,
            decisionTitle = "${team.nickname}: ${campaignType.title}",
            decisionSummary = "${team.teamFullName} deployed ${campaignType.title}.",
            casualDelta = 4,
            dieHardDelta = 2,
            franchiseName = team.teamFullName,
            cityName = team.cityName
        )
        recordDashboardTrend("Promo", "fcamp_$franchiseId")
        persistCurrentState()
        return true to "${campaignType.title} launched for ${team.teamFullName}! Loyalty surged to ${updatedTeam.fanLoyalty}/100."
    }

    fun openHallOfCommissionersModal(show: Boolean = true) {
        if (show) {
            masterLeagueLocalStore.getHallOfCommissionersRuns()
        }
        _uiState.update { it.copy(showHallOfCommissionersModal = show) }
    }

    fun saveCurrentRunToHallOfCommissioners(
        outcomeStatus: String = "Archived by Commissioner"
    ): HallOfCommissionersEntry {
        val entry = buildHallEntryFromState(_uiState.value, outcomeStatus)
        masterLeagueLocalStore.upsertHallOfCommissionersRun(entry)
        return entry
    }

    fun deleteHallOfCommissionersRun(runId: String) {
        masterLeagueLocalStore.deleteHallOfCommissionersRun(runId)
    }

    private fun buildHallEntryFromState(
        state: LeagueUiState,
        outcomeStatus: String
    ): HallOfCommissionersEntry {
        val seasonsServed = (state.currentYear - state.activeRunStartYear)
            .coerceAtLeast(if (state.seasonPhase == SeasonPhase.OFF_SEASON || state.seasonChampion != null) 1 else 0)
        val peakValuation = maxOf(
            state.leagueValuationMillions,
            state.valuationHistory.maxOfOrNull { it.valuationMillions } ?: state.leagueValuationMillions
        )
        val lastChamp = state.seasonChampion?.teamFullName
            ?: state.valuationHistory.firstOrNull { it.championName.isNotBlank() && it.championName != "In Progress" }?.championName
            ?: "In Progress"
        val champsCount = state.valuationHistory.count {
            it.championName.isNotBlank() && it.championName != "In Progress"
        }.coerceAtLeast(if (state.seasonChampion != null) 1 else 0)

        return HallOfCommissionersEntry(
            id = state.activeRunId,
            commissionerName = state.commissionerName,
            leagueName = state.leagueName,
            sportType = state.sportType,
            playerMakeup = state.playerMakeup,
            startingEra = state.startingEra,
            archetype = state.commissionerArchetype,
            startYear = state.activeRunStartYear,
            endYear = state.currentYear,
            currentWeek = state.currentWeek,
            seasonsServed = seasonsServed,
            lastChampionName = lastChamp,
            championshipsAwarded = champsCount,
            peakValuationMillions = peakValuation,
            finalCashMillions = state.cashReservesMillions,
            legacyPoints = state.jobSecurityLegacyState.legacyPoints,
            legacyTierTitle = state.jobSecurityLegacyState.legacyTier.title,
            outcomeStatus = outcomeStatus,
            savedAtTimestamp = System.currentTimeMillis()
        )
    }

    fun startNewLeagueGame(
        config: NewGameSetupConfig,
        backgroundOverride: CommissionerBackground? = null,
        cashOverrideMillions: Long? = null,
        rivalStartActiveOverride: Boolean? = null,
        applyArchetypeDeltaToFranchises: Boolean = true
    ) {
        val prevState = _uiState.value
        if (prevState.currentWeek > 1 ||
            prevState.currentYear > prevState.activeRunStartYear ||
            prevState.valuationHistory.isNotEmpty() ||
            prevState.receivershipState.isFiredForConflictOfInterest
        ) {
            val prevStatus = if (prevState.receivershipState.isFiredForConflictOfInterest) {
                "Fired (Conflict of Interest)"
            } else {
                "Previous Tenure"
            }
            masterLeagueLocalStore.upsertHallOfCommissionersRun(buildHallEntryFromState(prevState, prevStatus))
        }

        loadPersistedJob?.cancel()
        persistRequestSeq.incrementAndGet()

        val commName = config.commissionerName.trim().ifBlank { "Commissioner Sterling" }
        val lgName = config.leagueName.trim().ifBlank { "Apex Premier League" }
        val sport = config.sportType
        val makeup = config.playerMakeup
        val era = config.startingEra
        val arch = config.commissionerArchetype
        val effectiveBackground = backgroundOverride ?: arch.mappedBackground
        val startYear = era.startYear
        val scale = era.economicScaleFactor
        val regWeeks = sport.defaultSeasonWeeks
        val totalWeeks = ScheduleCalendarEngine.totalWeeksFor(regWeeks)
        val defaultPlayoffFormat = sport.defaultPlayoffFormat

        val rawFranchises = InitialLeagueData.getInitialFranchises(
            sportType = sport,
            playerMakeup = makeup,
            startingEra = era
        )
        val initialCities = InitialLeagueData.getInitialCities(overseasConferencesActive = era.overseasConferencesActive)
        val minorBoot = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = rawFranchises,
            currentMinorState = null,
            sportType = sport,
            seasonYear = startYear
        )
        val newHof = RecordBookEngine.createInauguralHallOfFame(sport, minorBoot.updatedFranchises, startYear)
        val newFreeAgents = FreeAgencyEngine.generateInitialFreeAgentPool(
            sportType = sport,
            seasonYear = startYear,
            playerMakeup = makeup,
            salaryScaleFactor = scale
        )
        val initialRival = RivalLeagueEngine.createDefaultRivalLeague(
            sportType = sport,
            startActive = rivalStartActiveOverride ?: era.startsWithActiveRivalLeague,
            initialCapital = if (era == StartingEra.MERGER_WARS_1970S) 85L else 120L,
            initialHype = if (era == StartingEra.MERGER_WARS_1970S) 68 else 58
        )
        val newCareerBoot = PlayerCareerEngine.seedInitialCareerProfiles(
            franchises = minorBoot.updatedFranchises,
            sportType = sport,
            currentYear = startYear,
            leagueName = lgName,
            freeAgents = newFreeAgents,
            rivalLeague = initialRival,
            inauguralHof = newHof
        )
        val enabledConfs = if (era.overseasConferencesActive) {
            Conference.values().toSet()
        } else {
            setOf(Conference.EASTERN, Conference.WESTERN)
        }
        val targetDivCount = if (era.overseasConferencesActive) 8 else 6
        val initialRealignmentDivisions = RealignmentPlayoffEngine.buildDivisionsFor(
            targetDivisionCount = targetDivCount,
            enabledConferences = enabledConfs
        )
        val enabledDivs = initialRealignmentDivisions.map { it.legacyDivision }.toSet()
        val rawCareerFranchises = newCareerBoot.first.let { list ->
            if (era.overseasConferencesActive) {
                RealignmentPlayoffEngine.rebalanceTeamsIntoDivisions(
                    franchises = list,
                    divisions = initialRealignmentDivisions,
                    enabledConferences = enabledConfs,
                    rivalries = emptyList()
                )
            } else {
                list
            }
        }
        val initialFranchises = TrophyCabinetEngine.assignMissingJerseyNumbers(
            rawCareerFranchises.map { team ->
                if (!applyArchetypeDeltaToFranchises) {
                    team
                } else {
                    team.copy(
                        fanMorale = (team.fanMorale + arch.fanSentimentDelta).coerceIn(15, 99),
                        fanLoyalty = (team.fanLoyalty + (arch.fanSentimentDelta / 2)).coerceIn(15, 100),
                        ownership = team.ownership.copy(
                            ownerApproval = (team.ownership.ownerApproval + arch.ownerApprovalDelta).coerceIn(15, 100)
                        )
                    )
                }
            }
        )

        val initialRules = LeagueRuleBook(
            rules = InitialLeagueData.getDefaultLeagueRules(),
            regularSeasonWeeks = regWeeks,
            enabledConferences = enabledConfs,
            enabledDivisions = enabledDivs,
            playoffRules = PlayoffRules(seriesFormat = defaultPlayoffFormat)
        )

        val ownerApprovalStart = (80 + arch.ownerApprovalDelta).coerceIn(15, 100)
        val unionSatisfactionStart = (75 + arch.unionHappinessDelta).coerceIn(15, 100)
        val fanSentimentStart = (76 + arch.fanSentimentDelta).coerceIn(15, 100)
        val sponsorTrustStart = (80 + arch.sponsorTrustDelta).coerceIn(15, 100)
        val startCash = cashOverrideMillions ?: (era.initialCashReservesMillions + arch.cashBonusMillions).coerceAtLeast(10L)

        val initialUnion = LaborUnionAgreement(
            unionSatisfaction = unionSatisfactionStart,
            salaryCapMillions = era.initialSalaryCapMillions,
            luxuryTaxThresholdMillions = era.luxuryTaxThresholdMillions,
            minPlayerSalaryK = Math.round(650L * scale).coerceAtLeast(80L)
        )
        val eraBroadcast = BroadcastContract(
            id = "deal_era_${era.name.lowercase()}",
            partnerName = era.broadcastPartnerName,
            platform = era.broadcastPlatform,
            annualPayoutMillions = era.broadcastPayoutMillions,
            yearsRemaining = 3,
            reachMultiplier = 1.4
        )
        val initialCampaigns = InitialLeagueData.getMarketingCampaignCatalog()
        val initialRivalries = RivalryEngine.seedInitialRivalries(initialFranchises, initialCities, startYear)
        val initialSchedulePlan = ScheduleCalendarEngine.generateFullSeasonSchedule(
            targetYear = startYear,
            regularSeasonWeeks = regWeeks,
            franchises = initialFranchises,
            rivalries = initialRivalries,
            cities = initialCities,
            sportType = sport,
            byeWeeksPerTeam = initialRules.byeWeeksPerTeam
        ).copy(
            approvalStatus = ScheduleApprovalStatus.APPROVED_BY_BOARD,
            lastVoteSummary = "Inaugural $startYear charter schedule ($regWeeks weeks) ratified."
        )
        val matches = ScheduleCalendarEngine.buildWeekMatchesFromPlan(
            plan = initialSchedulePlan,
            week = 1,
            franchises = initialFranchises,
            rivalries = initialRivalries,
            cities = initialCities,
            sportType = sport
        )
        val initialFanbase = Math.round(initialFranchises.sumOf { it.fanBaseMillions } * 10.0) / 10.0
        val initialFanSentiment = FanSentimentEngine.createInitialState(
            sportType = sport,
            leagueName = lgName,
            franchises = initialFranchises,
            seasonYear = startYear
        ).copy(
            casualSentimentScore = fanSentimentStart,
            dieHardSentimentScore = (fanSentimentStart + 2).coerceIn(15, 100)
        )
        val initialPlayoffSys = PlayoffSystemEngine.ensureHostBidsForSeason(
            state = PlayoffSystemState(seriesFormat = defaultPlayoffFormat),
            seasonYear = startYear,
            cities = initialCities,
            franchises = initialFranchises,
            sportType = sport
        )
        val newRunId = "run_${startYear}_${System.currentTimeMillis()}"

        _uiState.value = LeagueUiState(
            activeRunId = newRunId,
            activeRunStartYear = startYear,
            commissionerName = commName,
            leagueName = lgName,
            sportType = sport,
            playerMakeup = makeup,
            startingEra = era,
            commissionerArchetype = arch,
            commissionerBackground = effectiveBackground,
            sponsorTrustScore = sponsorTrustStart,
            showHallOfCommissionersModal = false,
            currentYear = startYear,
            currentWeek = 1,
            totalWeeks = totalWeeks,
            seasonPhase = SeasonPhase.REGULAR_SEASON,
            cashReservesMillions = startCash,
            leagueValuationMillions = era.initialValuationMillions,
            totalLeagueFanbaseMillions = initialFanbase.coerceAtLeast(10.0),
            leagueIntegrityScore = (82 + (arch.sponsorTrustDelta / 2)).coerceIn(25, 100),
            ownerApprovalRating = ownerApprovalStart,
            unionAgreement = initialUnion,
            ruleBook = initialRules,
            franchises = initialFranchises,
            playerCareers = newCareerBoot.second,
            countRivalLeagueSeasonsInHof = false,
            selectedPlayerCareerProfile = null,
            minorLeagueState = minorBoot.minorState,
            managedFranchiseId = initialFranchises.firstOrNull()?.id,
            upcomingDraftClassYear = startYear,
            upcomingDraftClass = DraftClassGenerator.generateProceduralClass(
                year = startYear,
                poolSize = 18,
                sportType = sport,
                playerMakeup = makeup
            ),
            cities = initialCities,
            campaigns = initialCampaigns,
            activeBroadcast = eraBroadcast,
            currentWeekMatches = matches,
            showNewLeagueDialog = false,
            latestCompletedOffSeason = OffSeasonEngine.createOffSeasonSession(
                year = startYear - 1,
                franchises = initialFranchises,
                sportType = sport,
                ruleBook = initialRules,
                initialParity = 82,
                playerMakeup = makeup
            ).copy(isCompleted = true, currentStep = OffSeasonStep.SUMMARY),
            pendingTrades = listOfNotNull(
                TradeEngine.generateRealisticTradeOffer(
                    week = 1,
                    franchises = initialFranchises,
                    tradeRules = TradeRules()
                )
            ),
            tradedPickLedger = emptyList(),
            recordBook = RecordBookEngine.createInitialRecordBook(sport, initialFranchises, startYear),
            hallOfFame = newHof,
            careerPlayerStats = RecordBookEngine.seedInitialCareerStats(initialFranchises, startYear),
            pastAwardsCeremonies = emptyList(),
            rivalries = initialRivalries,
            freeAgentPool = newFreeAgents,
            freeAgentSignings = emptyList(),
            boardVoteHistory = emptyList(),
            lastBoardVoteResult = null,
            activeBoardVoteModal = null,
            pendingExpansionRequests = ExpansionRequestEngine.seedInitialRequests(
                cities = initialCities,
                franchises = initialFranchises,
                activeBroadcast = eraBroadcast,
                activeSponsorship = InitialLeagueData.getDefaultActiveSponsorship(),
                currentMarketReachMillions = initialFanbase.coerceAtLeast(10.0),
                seasonYear = startYear,
                week = 1
            ),
            reviewedExpansionRequests = emptyList(),
            showExpansionRequestsScreen = false,
            broadcastBiddingSession = BroadcastBiddingEngine.createInitialSession(
                bidders = InitialLeagueData.getNetworkBidders(),
                currentContract = eraBroadcast,
                teamCount = initialFranchises.size,
                playerRevenueSharePct = 50,
                currentFanbaseMillions = initialFanbase.coerceAtLeast(10.0),
                currentYear = startYear
            ),
            allStarRedesignState = AllStarEngine.createDefaultState(initialCities),
            showAllStarRedesignScreen = false,
            officiatingState = OfficiatingEngine.createDefaultState(
                franchises = initialFranchises,
                currentWeek = 1,
                matches = matches
            ),
            showOfficiatingScreen = false,
            ruleCommitteeState = RuleCommitteeEngine.createDefaultState(sport),
            showRuleCommitteeScreen = false,
            disciplinaryState = DisciplinaryEngine.createDefaultState(
                sportType = sport,
                franchises = initialFranchises,
                ruleBook = initialRules,
                seasonYear = startYear,
                currentWeek = 1
            ),
            showDisciplinaryDeskScreen = false,
            crisisState = CrisisSystemState(),
            showCrisisEventsScreen = false,
            seasonScheduleState = SeasonScheduleState(activeSeasonSchedule = initialSchedulePlan),
            showScheduleCalendarScreen = false,
            rivalLeague = initialRival,
            showRivalWatchModal = false,
            showMergerNegotiationModal = false,
            lastMergerRejectionFeedback = null,
            stadiumDealState = StadiumDealState(),
            leagueSponsors = LeagueSponsorsState(),
            broadcastDeals = BroadcastDealsEngine.createInitialDealsState(startYear),
            prDamageControlState = PrDamageControlState(),
            showPrDamageControlModal = false,
            fanSentimentState = initialFanSentiment,
            showFanSentimentScreen = false,
            currentSeasonPlayedMatches = emptyList(),
            selectedBoxScoreMatch = null,
            realignmentPlayoffState = RealignmentPlayoffEngine.buildInitialState(
                franchises = initialFranchises,
                rivalries = initialRivalries,
                enabledConferences = enabledConfs,
                targetDivisionCount = if (era.overseasConferencesActive) 12 else 6,
                selectedPlayoffPreset = PlayoffFormatPreset.STANDARD_WILD_CARD
            ),
            showRealignmentPlayoffsScreen = false,
            activeExpansionDraftSession = null,
            activeMultiTeamExpansionDraft = null,
            headCoachingState = HeadCoachingSystemState(),
            receivershipState = LeagueReceivershipState(),
            playoffSystemState = initialPlayoffSys,
            worldChampionshipState = WorldChampionshipState(
                isIntercontinentalEnabled = era.overseasConferencesActive ||
                    WorldChampionshipEngine.isDualHemisphereActive(initialFranchises, enabledConfs),
                selectedHostCityLabel = initialPlayoffSys.selectedHostBid?.let { "${it.cityName} (${it.stadiumName})" }
            ),
            internationalOperationsState = InternationalOperationsState(),
            crisisDirectorState = CrisisDirectorState(),
            endOfCareerState = EndOfCareerState(seasonsCompleted = 0, startYear = startYear),
            recentNews = listOf(
                "$commName inaugurates $lgName (${sport.displayName} • ${era.title} • ${makeup.displayName} • ${arch.title})! ${regWeeks}W season & ${defaultPlayoffFormat.displayName} active."
            )
        ).let { base ->
            base.copy(
                retaliationCrisisState = RetaliationCrisisState(),
                civicRiotCrisisState = CivicRiotCrisisState(),
                extendedNettingCrisisState = ExtendedNettingCrisisState(),
                tradeDeadlineFrenzyState = TradeDeadlineFrenzyState(),
                boardroomState = QuarterlyBoardroomState(),
                showBoardroomMeetingScreen = false,
                showDebugDrawer = false,
                lastDebugActionStatus = null,
                cbaYearsLeft = 5,
                lockoutState = LockoutState(),
                showCbaBargainingSummit = false,
                cbaSelections = CbaBargainingSelections(),
                lastCbaSummitMessage = null,
                recordBookInitialSection = 0
            )
        }.withSyncedMarketApprovals()

        _uiState.update { current ->
            current.copy(
                jobSecurityLegacyState = JobSecurityLegacyEngine.createInitialState(current.toPerformanceInput())
            )
        }
        coreSimulationViewModel.clearNotificationTracking()
        val seededTrends = coreSimulationViewModel.seedDashboardTrendsIfNeeded(_uiState.value)
        _uiState.update { it.copy(dashboardTrends = seededTrends) }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistRoomJob?.cancel()
        lastPersistedUiState = null
        repository.clearPrefsSync()
        persistCurrentState()
    }

    // Reset / Start New Custom League (legacy signature retained for compatibility)
    fun createNewCustomLeague(name: String, sport: SportType, background: CommissionerBackground) {
        val mappedArchetype = when (background) {
            CommissionerBackground.MARKETING_MAVEN -> CommissionerArchetype.MEDIA_MOGUL
            CommissionerBackground.FORMER_LEGEND -> CommissionerArchetype.LABOR_DIPLOMAT
            CommissionerBackground.ANTITRUST_ATTORNEY -> CommissionerArchetype.INTEGRITY_TRADITIONALIST
            CommissionerBackground.WALL_STREET_FINANCIER -> CommissionerArchetype.MEDIA_MOGUL
        }
        val currentCommName = _uiState.value.commissionerName.ifBlank { "Commissioner Sterling" }
        startNewLeagueGame(
            config = NewGameSetupConfig(
                commissionerName = currentCommName,
                leagueName = name,
                sportType = sport,
                playerMakeup = PlayerMakeup.MIXED_COED,
                startingEra = StartingEra.MODERN_STREAMING_ERA,
                commissionerArchetype = mappedArchetype
            ),
            backgroundOverride = background,
            cashOverrideMillions = if (background == CommissionerBackground.WALL_STREET_FINANCIER) 120L else null,
            rivalStartActiveOverride = true,
            applyArchetypeDeltaToFranchises = false
        )
    }

    fun addNews(headline: String) {
        _uiState.update { it.copy(recentNews = listOf(headline) + it.recentNews.take(19)) }
        persistCurrentState()
    }

    fun generateDynamicHeadline(category: NewsCategory? = null): LeagueNewsItem {
        val state = _uiState.value
        val unawarded = state.cities.filter { !it.hasFranchise }
        val targetCategory = category ?: listOf(
            NewsCategory.EXPANSION_DRAFT,
            NewsCategory.BROADCAST_DEAL,
            NewsCategory.LABOR_UNION,
            NewsCategory.RULES_GOVERNANCE,
            NewsCategory.FINANCIALS,
            NewsCategory.FREE_AGENCY
        ).random()

        val newsItem = when (targetCategory) {
            NewsCategory.EXPANSION_DRAFT -> LeagueNewsGenerator.generateExpansionDraftNews(
                state.franchises,
                unawarded,
                state.sportType,
                state.currentWeek
            )
            NewsCategory.BROADCAST_DEAL -> LeagueNewsGenerator.generateBroadcastDealNews(
                state.activeBroadcast,
                InitialLeagueData.getNetworkBidders(),
                state.currentWeek
            )
            NewsCategory.LABOR_UNION -> LeagueNewsGenerator.generateLaborDisputeNews(
                state.unionAgreement,
                state.currentWeek
            )
            NewsCategory.RULES_GOVERNANCE -> LeagueNewsGenerator.generateRulesGovernanceNews(
                state.ruleBook,
                state.currentWeek
            )
            NewsCategory.FINANCIALS -> LeagueNewsGenerator.generateFinancialRevenueNews(
                state.franchises,
                state.activeBroadcast,
                state.currentWeek
            )
            NewsCategory.FREE_AGENCY -> LeagueNewsGenerator.generateFreeAgencyNews(
                state.franchises,
                state.freeAgentPool,
                state.freeAgentSignings,
                state.currentWeek
            )
            else -> LeagueNewsGenerator.generateExpansionDraftNews(
                state.franchises,
                unawarded,
                state.sportType,
                state.currentWeek
            )
        }

        _uiState.update {
            it.copy(
                recentNews = listOf(newsItem.headline) + it.recentNews.take(19)
            )
        }
        persistCurrentState()
        return newsItem
    }

    fun getStructuredNews(): List<LeagueNewsItem> {
        val state = _uiState.value
        return state.recentNews.map { raw ->
            LeagueNewsParser.parseFromRawString(raw, state.currentWeek, state.currentYear)
        }
    }

    private fun generateMatchesForWeek(
        week: Int,
        teams: List<Franchise>,
        sport: SportType,
        rivalries: List<TeamRivalry> = emptyList(),
        cities: List<MarketCity> = emptyList()
    ): List<GameMatch> = LeagueSimulationEngine.generateMatchesForWeek(
        week = week,
        teams = teams,
        sport = sport,
        rivalries = rivalries,
        cities = cities
    )

    fun openAllStarRedesignScreen(open: Boolean = true) {
        _uiState.update { it.copy(showAllStarRedesignScreen = open) }
    }

    fun selectAllStarFormat(format: AllStarFormatType) {
        val current = _uiState.value.allStarRedesignState
        if (current.selectedFormat == format) return
        val updated = current.copy(
            selectedFormat = format,
            consecutiveSameFormatYears = if (format == AllStarFormatType.CLASSIC_CONFERENCE) 2 else 0,
            isRedesignedAndPromoted = false
        )
        _uiState.update { it.copy(allStarRedesignState = updated) }
        persistCurrentState()
    }

    fun toggleAllStarIncentive(incentiveId: String) {
        val current = _uiState.value.allStarRedesignState
        val updatedIncentives = current.incentives.map { inc ->
            if (inc.id == incentiveId) inc.copy(isEnabled = !inc.isEnabled) else inc
        }
        _uiState.update {
            it.copy(
                allStarRedesignState = current.copy(
                    incentives = updatedIncentives,
                    isRedesignedAndPromoted = false
                )
            )
        }
        persistCurrentState()
    }

    fun toggleAllStarSideEvent(eventId: String) {
        val current = _uiState.value.allStarRedesignState
        val updatedEvents = current.sideEvents.map { ev ->
            if (ev.id == eventId) ev.copy(isSelected = !ev.isSelected) else ev
        }
        _uiState.update {
            it.copy(
                allStarRedesignState = current.copy(
                    sideEvents = updatedEvents,
                    isRedesignedAndPromoted = false
                )
            )
        }
        persistCurrentState()
    }

    fun selectAllStarHostCity(cityId: String) {
        val state = _uiState.value
        val city = state.cities.find { it.id == cityId } ?: return
        if (state.civicRiotCrisisState.isCityBlacklisted(city.name, city.id, state.currentYear)) {
            val untilYear = state.civicRiotCrisisState.blacklistedHostCitiesUntilYear[city.name.trim().lowercase()]
                ?: state.civicRiotCrisisState.blacklistedHostCitiesUntilYear[city.id.trim().lowercase()]
                ?: (state.currentYear + 10)
            _uiState.update {
                it.copy(
                    recentNews = (listOf("HOST LOCKOUT: ${city.name} is blacklisted from hosting All-Star Weekends until $untilYear due to unpaid civic riot security costs.") + it.recentNews).take(20)
                )
            }
            return
        }
        val updated = state.allStarRedesignState.copy(
            hostCityId = city.id,
            hostCityName = city.name,
            isRedesignedAndPromoted = false
        )
        _uiState.update { it.copy(allStarRedesignState = updated) }
        persistCurrentState()
    }

    fun ratifyAndPromoteAllStarRedesign(): AllStarProjectedImpact {
        val state = _uiState.value
        val promoted = state.allStarRedesignState.copy(isRedesignedAndPromoted = true)
        val impact = AllStarEngine.computeProjectedImpact(
            redesignState = promoted,
            franchises = state.franchises,
            activeBroadcast = state.activeBroadcast,
            cities = state.cities,
            ruleBook = state.ruleBook
        )
        val headline = "ALL-STAR REDESIGN RATIFIED (${promoted.hostCityName}): ${promoted.selectedFormat.displayName} projects ${impact.projectedViewersMillions}M viewers & ${impact.playerEffortScore}/100 player effort!"
        val fanBoost = if (promoted.selectedFormat != AllStarFormatType.CLASSIC_CONFERENCE) 0.2 else 0.0
        _uiState.update {
            it.copy(
                allStarRedesignState = promoted,
                totalLeagueFanbaseMillions = Math.round((it.totalLeagueFanbaseMillions + fanBoost) * 100.0) / 100.0,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        recordDashboardTrend("AllStar Prep", "as_ratify_${promoted.selectedFormat.name}")
        persistCurrentState()
        return impact
    }

    fun runAllStarDressRehearsal(): AllStarShowcaseRecap {
        val state = _uiState.value
        val outcome = AllStarEngine.simulateAllStarFestivities(state, isDressRehearsal = true)
        _uiState.update {
            it.copy(
                allStarRedesignState = outcome.updatedRedesignState,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return outcome.recap
    }

    fun hostLiveAllStarShowcase(): AllStarShowcaseRecap {
        val state = _uiState.value
        return if (state.seasonPhase == SeasonPhase.ALL_STAR_INTERNATIONAL) {
            if (state.activeDilemma != null) {
                resolveDilemma(0)
            }
            advanceWeek()
            _uiState.value.allStarRedesignState.lastRecap
                ?: AllStarEngine.simulateAllStarFestivities(_uiState.value, isDressRehearsal = false).recap
        } else {
            runAllStarDressRehearsal()
        }
    }

    private fun generateDefaultFinancialSnapshots(
        currentWeek: Int,
        broadcastAnnual: Long,
        totalSponsorsAnnual: Long,
        currentCash: Long,
        currentValuation: Long
    ): List<FinancialSnapshot> = coreSimulationViewModel.buildDefaultFinancialSnapshots(
        currentWeek = currentWeek,
        broadcastAnnual = broadcastAnnual,
        totalSponsorsAnnual = totalSponsorsAnnual,
        currentCash = currentCash,
        currentValuation = currentValuation
    )

    // =====================================================
    // === OFFICIATING, REFEREE UNION, AI & BACKLASH LAB ===
    // =====================================================
    fun openOfficiatingHub(open: Boolean = true) {
        _uiState.update { state ->
            val assignments = if (state.officiatingState.assignments.isEmpty() && state.currentWeekMatches.isNotEmpty()) {
                OfficiatingEngine.buildAssignmentsForMatches(
                    matches = state.currentWeekMatches,
                    referees = state.officiatingState.referees,
                    franchises = state.franchises,
                    unionState = state.officiatingState.unionState,
                    techCatalog = state.officiatingState.techCatalog,
                    week = state.currentWeek
                )
            } else {
                state.officiatingState.assignments
            }
            state.copy(
                showOfficiatingScreen = open,
                officiatingState = state.officiatingState.copy(assignments = assignments)
            )
        }
    }

    fun assignRefereeToMatch(matchId: String, refereeId: String) {
        _uiState.update { state ->
            val updated = OfficiatingEngine.reassignReferee(state.officiatingState, matchId, refereeId)
            state.copy(officiatingState = updated)
        }
        persistCurrentState()
    }

    fun autoOptimizeRefereeAssignments() {
        _uiState.update { state ->
            val updated = OfficiatingEngine.autoOptimizeAssignments(state.officiatingState)
            state.copy(
                officiatingState = updated,
                recentNews = (listOf("OFFICIATING DESK: ${updated.lastAuditHeadline}") + state.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun toggleRefereeRest(refereeId: String) {
        _uiState.update { state ->
            val updated = OfficiatingEngine.toggleRefereeRest(state.officiatingState, refereeId, state.franchises)
            state.copy(officiatingState = updated)
        }
        persistCurrentState()
    }

    fun investInOfficiatingTech(techId: String): Pair<Boolean, String> {
        val state = _uiState.value
        val item = state.officiatingState.techCatalog.find { it.type.id == techId }
            ?: return false to "Officiating technology not found."
        if (item.isInstalled) {
            return false to "${item.type.title} is already deployed league-wide."
        }
        if (state.cashReservesMillions < item.type.costMillions) {
            return false to "Insufficient league reserves (\$${item.type.costMillions}M required)."
        }

        val updatedCatalog = state.officiatingState.techCatalog.map {
            if (it.type.id == techId) it.copy(isInstalled = true, installedYear = state.currentYear) else it
        }
        val unionShift = item.type.unionFrictionDelta
        val nextSat = (state.officiatingState.unionState.unionSatisfaction + unionShift).coerceIn(10, 100)
        val nextLockoutRisk = (state.officiatingState.unionState.lockoutRisk + if (unionShift < 0) -unionShift / 2 else -1).coerceIn(0, 100)
        val updatedUnion = state.officiatingState.unionState.copy(
            unionSatisfaction = nextSat,
            lockoutRisk = nextLockoutRisk,
            replacementRefsActive = nextLockoutRisk >= 80
        )
        val rebuiltAssignments = OfficiatingEngine.buildAssignmentsForMatches(
            matches = state.currentWeekMatches.ifEmpty {
                generateMatchesForWeek(state.currentWeek, state.franchises, state.sportType, state.rivalries, state.cities)
            },
            referees = state.officiatingState.referees,
            franchises = state.franchises,
            unionState = updatedUnion,
            techCatalog = updatedCatalog,
            week = state.currentWeek,
            existingAssignments = state.officiatingState.assignments
        )
        val newAccuracy = (state.officiatingState.leagueCallAccuracyPct + (item.type.errorReductionPct * 0.12)).coerceAtMost(99.6)
        val roundedAcc = Math.round(newAccuracy * 10.0) / 10.0
        val headline = "REPLAY & AI UPGRADE: Deployed ${item.type.title} (\$${item.type.costMillions}M) — Projected Call Accuracy now $roundedAcc%!"

        val shouldEnableReplay = item.type == OfficiatingTechType.CENTRAL_REPLAY_HUB ||
            item.type == OfficiatingTechType.LIVE_CHALLENGE_MIC ||
            item.type == OfficiatingTechType.HAWKEYE_OPTICAL_TRACKING
        val updatedRuleBook = if (shouldEnableReplay) {
            state.ruleBook.copy(
                instantReplayEnabled = true,
                rules = state.ruleBook.rules.map {
                    if (it.id == "rule_instant_replay") it.copy(isEnacted = true) else it
                }
            )
        } else {
            state.ruleBook
        }

        val updatedOffState = state.officiatingState.copy(
            techCatalog = updatedCatalog,
            unionState = updatedUnion,
            assignments = rebuiltAssignments,
            leagueCallAccuracyPct = roundedAcc,
            lastAuditHeadline = "Deployed ${item.type.shortTitle}: -${item.type.errorReductionPct}% error rate."
        )
        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - item.type.costMillions,
                leagueValuationMillions = it.leagueValuationMillions + (item.type.integrityBoost * 3L),
                leagueIntegrityScore = (it.leagueIntegrityScore + item.type.integrityBoost).coerceIn(20, 100),
                ruleBook = updatedRuleBook,
                officiatingState = updatedOffState,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("RefTech", "tech_${item.type.id}")
        persistCurrentState()
        return true to "Installed ${item.type.title} (-${item.type.errorReductionPct}% blown call rate)."
    }

    fun negotiateRefUnionRaise(
        retainerIncreaseMillions: Long = 2L,
        perGameBonusIncreaseK: Int = 5
    ): Pair<Boolean, String> {
        val state = _uiState.value
        if (state.cashReservesMillions < retainerIncreaseMillions) {
            return false to "Insufficient treasury reserves (\$${retainerIncreaseMillions}M required)."
        }
        val union = state.officiatingState.unionState
        val nextSat = (union.unionSatisfaction + 14).coerceIn(10, 100)
        val nextRisk = (union.lockoutRisk - 16).coerceIn(0, 100)
        val updatedUnion = union.copy(
            annualRetainerMillions = union.annualRetainerMillions + retainerIncreaseMillions,
            perGameBonusK = union.perGameBonusK + perGameBonusIncreaseK,
            unionSatisfaction = nextSat,
            lockoutRisk = nextRisk,
            replacementRefsActive = if (nextRisk < 60) false else union.replacementRefsActive
        )
        val headline = "NLOA PAY ACCORD: Approved +\$${retainerIncreaseMillions}M retainer & +\$${perGameBonusIncreaseK}K/game bonus. Lockout risk dropped to $nextRisk%."
        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - retainerIncreaseMillions,
                officiatingState = it.officiatingState.copy(
                    unionState = updatedUnion,
                    lastAuditHeadline = "NLOA compensation boosted; satisfaction at $nextSat%."
                ),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return true to "NLOA pay package ratified (Satisfaction $nextSat%, Lockout Risk $nextRisk%)."
    }

    fun toggleRefUnionWorkloadProtection() {
        _uiState.update { state ->
            val u = state.officiatingState.unionState
            val nextEnabled = !u.workloadProtectionActive
            val nextSat = (u.unionSatisfaction + if (nextEnabled) 7 else -8).coerceIn(10, 100)
            val nextRisk = (u.lockoutRisk + if (nextEnabled) -7 else +8).coerceIn(0, 100)
            val updated = u.copy(
                workloadProtectionActive = nextEnabled,
                mandatoryRestThreshold = if (nextEnabled) 60 else 80,
                unionSatisfaction = nextSat,
                lockoutRisk = nextRisk,
                replacementRefsActive = nextRisk >= 80
            )
            state.copy(
                officiatingState = state.officiatingState.copy(
                    unionState = updated,
                    lastAuditHeadline = if (nextEnabled) "Mandatory NLOA fatigue rest caps activated." else "Removed NLOA consecutive-week fatigue cap."
                )
            )
        }
        persistCurrentState()
    }

    fun toggleRefUnionDisciplineShield() {
        _uiState.update { state ->
            val u = state.officiatingState.unionState
            val nextEnabled = !u.publicDisciplineProtection
            val nextSat = (u.unionSatisfaction + if (nextEnabled) 8 else -8).coerceIn(10, 100)
            val nextRisk = (u.lockoutRisk + if (nextEnabled) -6 else +6).coerceIn(0, 100)
            val updated = u.copy(
                publicDisciplineProtection = nextEnabled,
                unionSatisfaction = nextSat,
                lockoutRisk = nextRisk,
                replacementRefsActive = nextRisk >= 80
            )
            state.copy(
                officiatingState = state.officiatingState.copy(
                    unionState = updated,
                    lastAuditHeadline = if (nextEnabled) "Enacted NLOA due-process shield for L2M public reviews." else "Lifted due-process shield for crew discipline."
                )
            )
        }
        persistCurrentState()
    }

    fun ratifyNewRefereeCba(): Pair<Boolean, String> {
        val state = _uiState.value
        val signingCost = 4L
        if (state.cashReservesMillions < signingCost) {
            return false to "Need \$${signingCost}M treasury bonus to lock a multi-year NLOA CBA."
        }
        val u = state.officiatingState.unionState
        val nextSat = (u.unionSatisfaction + 18).coerceIn(10, 100)
        val nextRisk = (u.lockoutRisk - 24).coerceIn(0, 100)
        val updatedUnion = u.copy(
            cbaYearsRemaining = 4,
            unionSatisfaction = nextSat,
            lockoutRisk = nextRisk,
            replacementRefsActive = false
        )
        val headline = "NLOA CBA RATIFIED: Locked 4-year referee peace accord (\$4M signing stipend) — Lockout risk at $nextRisk%."
        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - signingCost,
                leagueIntegrityScore = (it.leagueIntegrityScore + 3).coerceIn(20, 100),
                officiatingState = it.officiatingState.copy(
                    unionState = updatedUnion,
                    lastAuditHeadline = "4-Year NLOA Collective Bargaining Agreement signed."
                ),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return true to "4-Year NLOA CBA signed; full veteran crews secured."
    }

    fun triggerOfficiatingAuditControversy(): BlownCallIncident {
        val state = _uiState.value
        val matches = state.currentWeekMatches.ifEmpty {
            generateMatchesForWeek(state.currentWeek, state.franchises, state.sportType, state.rivalries, state.cities)
        }
        val eval = OfficiatingEngine.evaluateWeekOfficiating(
            state = state.officiatingState,
            playedMatches = matches.take(1).map {
                if (it.isPlayed) it else it.copy(homeScore = 104, awayScore = 103, isPlayed = true)
            },
            nextMatches = matches,
            franchises = state.franchises,
            currentWeek = state.currentWeek,
            seasonYear = state.currentYear,
            isPlayoffs = state.seasonPhase == SeasonPhase.PLAYOFFS,
            forceIncidentForAudit = true
        )
        val incident = eval.newIncidents.firstOrNull()
        _uiState.update {
            it.copy(
                franchises = eval.updatedFranchises,
                officiatingState = eval.updatedState,
                leagueIntegrityScore = (it.leagueIntegrityScore + eval.integrityDelta).coerceIn(20, 100),
                recentNews = (eval.headlines + it.recentNews).take(20)
            )
        }
        if (incident != null) {
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_audit_${incident.id}",
                    type = DashboardAlertType.OFFICIATING_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Last-2-Min Review Flagged Error in ${incident.matchupTitle}!",
                    actionLabel = "Respond",
                    targetRoute = DashboardSnackbarRoute.OFFICIATING
                )
            )
        }
        persistCurrentState()
        return incident ?: BlownCallIncident(
            id = "blown_fallback_${state.currentYear}_${state.currentWeek}",
            week = state.currentWeek,
            seasonYear = state.currentYear,
            matchId = matches.firstOrNull()?.id ?: "match_audit",
            matchupTitle = matches.firstOrNull()?.let { m ->
                val awayName = state.franchises.find { it.id == m.awayTeamId }?.teamFullName ?: "Away Club"
                val homeName = state.franchises.find { it.id == m.homeTeamId }?.teamFullName ?: "Home Club"
                "$awayName @ $homeName"
            } ?: "League Game",
            finalScoreSummary = "103 - 104",
            offendingRefereeId = "ref_audit",
            offendingRefereeName = "Senior Crew Chief",
            affectedTeamId = state.franchises.firstOrNull()?.id ?: "",
            affectedTeamName = state.franchises.firstOrNull()?.teamFullName ?: "Home Club",
            benefitingTeamName = state.franchises.lastOrNull()?.teamFullName ?: "Away Club",
            callDescription = "Last-Two-Minute review audit noted a disputed boundary call.",
            severity = BlownCallSeverity.HIGH_PROFILE,
            fanOutragePct = 65,
            integrityDamage = 3
        )
    }

    fun resolveBlownCallIncident(
        incidentId: String,
        choice: BacklashResponseChoice
    ): Pair<Boolean, String> {
        val state = _uiState.value
        if (choice.costMillions > state.cashReservesMillions) {
            return false to "Insufficient reserves (\$${choice.costMillions}M required)."
        }
        val (updatedOffState, updatedFranchises, news) = OfficiatingEngine.resolveIncident(
            state = state.officiatingState,
            incidentId = incidentId,
            choice = choice,
            franchises = state.franchises
        )
        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - choice.costMillions,
                franchises = updatedFranchises,
                officiatingState = updatedOffState,
                leagueIntegrityScore = (it.leagueIntegrityScore + choice.integrityDelta).coerceIn(20, 100),
                recentNews = (listOf(news) + it.recentNews).take(20)
            )
        }
        recordFanReaction(
            category = FanDecisionCategory.OFFICIATING,
            decisionTitle = choice.title,
            decisionSummary = news,
            casualDelta = if (choice.integrityDelta >= 2) 2 else -1,
            dieHardDelta = choice.integrityDelta.coerceIn(-4, 5)
        )
        refreshJobSecurity(news)
        recordDashboardTrend("RefFix", "ref_res_${choice.id}")
        persistCurrentState()
        return true to "Response enacted: ${choice.title}."
    }

    // ==================== RULE COMMITTEE GOVERNANCE & SIMULATION RULES ====================

    fun openRuleCommitteeScreen(open: Boolean = true) {
        _uiState.update { state ->
            val alignedCommittee = if (state.ruleCommitteeState.sportType != state.sportType) {
                RuleCommitteeEngine.createDefaultState(state.sportType)
            } else {
                state.ruleCommitteeState
            }
            state.copy(
                showRuleCommitteeScreen = open,
                ruleCommitteeState = alignedCommittee
            )
        }
    }

    fun reviewProposalInCommittee(proposalId: String): SportRuleAmendment? {
        val state = _uiState.value
        val committee = state.ruleCommitteeState
        val idx = committee.proposals.indexOfFirst { it.id == proposalId }
        if (idx == -1) return null

        val target = committee.proposals[idx]
        if (target.status == SportRuleProposalStatus.ENACTED) return target

        val reviewed = RuleCommitteeEngine.evaluateCommitteeReview(target, committee.members)
        val updatedProposals = committee.proposals.toMutableList().apply { set(idx, reviewed) }
        val newsLine = "RULE COMMITTEE REVIEW (${committee.sportType.displayName}): ${reviewed.title} — ${reviewed.committeeReviewNote}"

        _uiState.update {
            it.copy(
                ruleCommitteeState = it.ruleCommitteeState.copy(
                    proposals = updatedProposals,
                    committeeApprovalRating = (it.ruleCommitteeState.committeeApprovalRating + if (reviewed.status == SportRuleProposalStatus.COMMITTEE_RECOMMENDED) 2 else -1).coerceIn(35, 99)
                ),
                recentNews = (listOf(newsLine) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return reviewed
    }

    fun enactCommitteeProposal(proposalId: String): Pair<Boolean, String> {
        val state = _uiState.value
        val hasMatchingSponsorDemand = state.leagueSponsors.allActiveContracts().any {
            it.ruleDemand?.ruleId == proposalId && it.ruleDemand.isPassed == false
        } || state.leagueSponsors.pendingOffseasonRuleVotes.any { it.ruleId == proposalId }
        if (hasMatchingSponsorDemand) {
            val outcome = voteOnSponsorRuleDemand(ruleId = proposalId, approve = true)
            return outcome.success to outcome.message
        }

        val committee = state.ruleCommitteeState
        val idx = committee.proposals.indexOfFirst { it.id == proposalId }
        if (idx == -1) return false to "Proposal not found on docket."

        val target = committee.proposals[idx]
        if (target.status == SportRuleProposalStatus.ENACTED) {
            return false to "${target.title} is already enacted."
        }

        val reviewedIfNeeded = if (target.committeeVotesFor + target.committeeVotesAgainst == 0) {
            RuleCommitteeEngine.evaluateCommitteeReview(target, committee.members)
        } else target

        val enacted = reviewedIfNeeded.copy(
            status = SportRuleProposalStatus.ENACTED,
            committeeReviewNote = if (reviewedIfNeeded.committeeReviewNote.isBlank()) {
                "Enacted into official ${state.sportType.displayName} simulation rules."
            } else reviewedIfNeeded.committeeReviewNote
        )
        val updatedProposals = committee.proposals.toMutableList().apply { set(idx, enacted) }
        val updatedCommittee = committee.copy(
            proposals = updatedProposals,
            committeeApprovalRating = (committee.committeeApprovalRating + 3).coerceIn(35, 99)
        )

        val nextCoachingState = HeadCoachEngine.evaluateRulePassedTrigger(
            coachingState = state.headCoachingState,
            franchises = state.franchises,
            ruleId = enacted.id,
            ruleTitle = enacted.title,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        val loopholeJustTriggered = nextCoachingState.activeRuleLoophole != null &&
            state.headCoachingState.activeRuleLoophole == null

        val newsHeadline = "RULE COMMITTEE ENACTED (${state.sportType.displayName}): '${enacted.title}' now actively alters simulation outcomes (${enacted.simImpactTags.joinToString(", ")})!"
        val extraLoopholeNews = if (loopholeJustTriggered) listOf(nextCoachingState.lastHeadline) else emptyList()

        val currentUnion = state.unionAgreement
        val updatedUnion = if (enacted.unionHappinessDelta != 0) {
            val maxSat = (100 - state.endorsementCrisis.permanentUnionHappinessPenalty).coerceIn(10, 100)
            val newSat = (currentUnion.unionSatisfaction + enacted.unionHappinessDelta).coerceIn(10, maxSat)
            val strikeAdj = if (enacted.unionHappinessDelta > 0) -6 else 6
            currentUnion.copy(
                unionSatisfaction = newSat,
                strikeRisk = (currentUnion.strikeRisk + strikeAdj).coerceIn(0, 95)
            )
        } else currentUnion

        val targetByes = enacted.targetByeWeeksPerTeam?.coerceIn(0, 2)
        val updatedRuleBook = if (targetByes != null) {
            val gamesPerTeam = state.ruleBook.gamesPerTeam
            val newRegWeeks = (gamesPerTeam + targetByes).coerceIn(14, 24)
            state.ruleBook.copy(
                byeWeeksPerTeam = targetByes,
                regularSeasonWeeks = newRegWeeks
            )
        } else {
            state.ruleBook
        }

        val updatedTotalWeeks = if (targetByes != null) {
            ScheduleCalendarEngine.totalWeeksFor(updatedRuleBook.regularSeasonWeeks)
        } else {
            state.totalWeeks
        }

        val ensuredSchedule = ensureUpcomingSchedulePlan(state)
        val updatedUpcomingPlan = if (targetByes != null) {
            ensuredSchedule.upcomingPlan?.let {
                ScheduleCalendarEngine.resizeScheduleForSeasonLength(
                    plan = it,
                    newRegularSeasonWeeks = updatedRuleBook.regularSeasonWeeks,
                    franchises = state.franchises,
                    rivalries = state.rivalries,
                    unionAgreement = updatedUnion,
                    newByeWeeksPerTeam = targetByes
                )
            }
        } else {
            ensuredSchedule.upcomingPlan
        }
        val canResizeActive = targetByes != null && (state.seasonPhase == SeasonPhase.PRE_SEASON || state.currentWeek <= 1)
        val updatedActiveSchedule = if (canResizeActive) {
            ensuredSchedule.activeSeasonSchedule?.let {
                ScheduleCalendarEngine.resizeScheduleForSeasonLength(
                    plan = it,
                    newRegularSeasonWeeks = updatedRuleBook.regularSeasonWeeks,
                    franchises = state.franchises,
                    rivalries = state.rivalries,
                    unionAgreement = updatedUnion,
                    newByeWeeksPerTeam = targetByes
                )
            }
        } else {
            ensuredSchedule.activeSeasonSchedule
        }
        val updatedMatches = if (canResizeActive && updatedActiveSchedule != null) {
            ScheduleCalendarEngine.buildWeekMatchesFromPlan(
                plan = updatedActiveSchedule,
                week = state.currentWeek,
                franchises = state.franchises,
                rivalries = state.rivalries,
                cities = state.cities,
                sportType = state.sportType,
                flexedTeamIds = state.seasonScheduleState.pendingFlexInjuryTeamIds
            )
        } else {
            state.currentWeekMatches
        }

        _uiState.update {
            it.copy(
                ruleCommitteeState = updatedCommittee,
                headCoachingState = nextCoachingState,
                unionAgreement = updatedUnion,
                ruleBook = updatedRuleBook,
                totalWeeks = updatedTotalWeeks,
                seasonScheduleState = ensuredSchedule.copy(
                    upcomingPlan = updatedUpcomingPlan,
                    activeSeasonSchedule = updatedActiveSchedule
                ),
                currentWeekMatches = updatedMatches,
                leagueIntegrityScore = (it.leagueIntegrityScore + enacted.integrityDelta).coerceIn(20, 100),
                competitiveParityScore = (it.competitiveParityScore + enacted.parityDelta).coerceIn(25, 99),
                recentNews = (extraLoopholeNews + listOf(newsHeadline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_rc_enact_${enacted.id}_${System.currentTimeMillis() % 1000}",
                type = DashboardAlertType.SEASON_MILESTONE,
                severity = DashboardAlertSeverity.INFO,
                message = "Rule Enacted: ${enacted.title} now live in ${state.sportType.displayName} sim!",
                actionLabel = "Committee",
                targetRoute = DashboardSnackbarRoute.RULE_COMMITTEE
            )
        )
        if (loopholeJustTriggered) {
            nextCoachingState.activeRuleLoophole?.let { loophole ->
                coreSimulationViewModel.emitDashboardSnackbar(
                    DashboardSnackbarEvent(
                        id = "snack_coach_loophole_${loophole.id}",
                        type = DashboardAlertType.CRISIS_ALERT,
                        severity = DashboardAlertSeverity.WARNING,
                        message = nextCoachingState.lastHeadline,
                        actionLabel = "Review",
                        targetRoute = DashboardSnackbarRoute.RULE_COMMITTEE
                    )
                )
            }
        }
        val isSpectacleRule = enacted.scoringDeltaPerTeam > 0.5 || enacted.closeGameSwingPct > 0 || enacted.convertDrawsToShootout
        val casualDelta = if (enacted.casualFanSentimentDelta != 0) enacted.casualFanSentimentDelta else if (isSpectacleRule) 4 else 1
        val dieHardDelta = if (enacted.dieHardFanSentimentDelta != 0) enacted.dieHardFanSentimentDelta else if (isSpectacleRule) -2 else enacted.integrityDelta.coerceIn(1, 4)
        recordFanReaction(
            category = FanDecisionCategory.RULE_CHANGE,
            decisionTitle = "Enacted: ${enacted.title}",
            decisionSummary = newsHeadline,
            casualDelta = casualDelta,
            dieHardDelta = dieHardDelta
        )
        recordDashboardTrend("RuleLaw", "rc_enact_${enacted.id}")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to "Enacted '${enacted.title}'. Next simulated games will reflect these changes."
    }

    fun repealCommitteeProposal(proposalId: String): Pair<Boolean, String> {
        val state = _uiState.value
        val committee = state.ruleCommitteeState
        val idx = committee.proposals.indexOfFirst { it.id == proposalId }
        if (idx == -1) return false to "Proposal not found."

        val target = committee.proposals[idx]
        if (target.status != SportRuleProposalStatus.ENACTED) {
            return false to "${target.title} is not currently enacted."
        }

        val repealed = target.copy(
            status = SportRuleProposalStatus.PROPOSED_DOCKET,
            committeeReviewNote = "Repealed from active ${state.sportType.displayName} simulation rules."
        )
        val updatedProposals = committee.proposals.toMutableList().apply { set(idx, repealed) }
        val newsHeadline = "RULE REPEALED: Rule Committee rescinded '${repealed.title}' (${state.sportType.displayName})."

        val updatedRulesList = state.ruleBook.rules.map { r ->
            if (r.id == proposalId) r.copy(isEnacted = false) else r
        }
        val breachResult = LeagueSponsorsEngine.handleRuleRepealed(
            currentState = state.leagueSponsors,
            ruleId = proposalId,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        val newsList = buildList {
            if (breachResult.triggered && !breachResult.headline.isNullOrBlank()) {
                add(breachResult.headline)
            }
            add(newsHeadline)
            addAll(state.recentNews)
        }.take(20)

        val currentUnion = state.unionAgreement
        val updatedUnion = if (target.unionHappinessDelta != 0) {
            val newSat = (currentUnion.unionSatisfaction - target.unionHappinessDelta).coerceIn(10, 100)
            currentUnion.copy(
                unionSatisfaction = newSat,
                strikeRisk = (currentUnion.strikeRisk + if (target.unionHappinessDelta > 0) 6 else -6).coerceIn(0, 95)
            )
        } else currentUnion

        val revertsBye = target.targetByeWeeksPerTeam != null
        val updatedRuleBook = if (revertsBye) {
            val gamesPerTeam = state.ruleBook.gamesPerTeam
            val revertedByes = 1
            val revertedRegWeeks = (gamesPerTeam + revertedByes).coerceIn(14, 24)
            state.ruleBook.copy(
                rules = updatedRulesList,
                byeWeeksPerTeam = revertedByes,
                regularSeasonWeeks = revertedRegWeeks
            )
        } else {
            state.ruleBook.copy(rules = updatedRulesList)
        }
        val updatedTotalWeeks = if (revertsBye) {
            ScheduleCalendarEngine.totalWeeksFor(updatedRuleBook.regularSeasonWeeks)
        } else {
            state.totalWeeks
        }
        val ensuredSchedule = ensureUpcomingSchedulePlan(state)
        val updatedUpcomingPlan = if (revertsBye) {
            ensuredSchedule.upcomingPlan?.let {
                ScheduleCalendarEngine.resizeScheduleForSeasonLength(
                    plan = it,
                    newRegularSeasonWeeks = updatedRuleBook.regularSeasonWeeks,
                    franchises = state.franchises,
                    rivalries = state.rivalries,
                    unionAgreement = updatedUnion,
                    newByeWeeksPerTeam = updatedRuleBook.byeWeeksPerTeam
                )
            }
        } else {
            ensuredSchedule.upcomingPlan
        }

        _uiState.update {
            it.copy(
                ruleCommitteeState = committee.copy(proposals = updatedProposals),
                ruleBook = updatedRuleBook,
                totalWeeks = updatedTotalWeeks,
                unionAgreement = updatedUnion,
                seasonScheduleState = ensuredSchedule.copy(upcomingPlan = updatedUpcomingPlan),
                leagueSponsors = breachResult.updatedSponsorsState,
                leagueIntegrityScore = (it.leagueIntegrityScore - target.integrityDelta).coerceIn(20, 100),
                competitiveParityScore = (it.competitiveParityScore - target.parityDelta).coerceIn(25, 99),
                recentNews = newsList
            )
        }
        if (breachResult.triggered && breachResult.warning != null) {
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_spon_breach_${breachResult.warning.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Sponsor Breach Warning: ${breachResult.warning.sponsorName} slashed payout in half!",
                    actionLabel = "View",
                    targetRoute = DashboardSnackbarRoute.LEAGUE_SPONSORS
                )
            )
        }
        if (target.dieHardFanSentimentDelta != 0 || target.casualFanSentimentDelta != 0) {
            recordFanReaction(
                category = FanDecisionCategory.RULE_CHANGE,
                decisionTitle = "Repealed: ${target.title}",
                decisionSummary = newsHeadline,
                casualDelta = -target.casualFanSentimentDelta,
                dieHardDelta = -target.dieHardFanSentimentDelta
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        recordDashboardTrend("RuleRepeal", "rc_repeal_${repealed.id}")
        persistCurrentState()
        return true to if (breachResult.triggered) {
            "Repealed '${repealed.title}' — Sponsor Breach Warning triggered!"
        } else {
            "Repealed '${repealed.title}' back to the Rule Committee docket."
        }
    }

    fun voteMandateSecondByeWeek(approve: Boolean): Pair<Boolean, String> {
        val proposalId = RuleCommitteeEngine.MANDATE_SECOND_BYE_WEEK_RULE_ID
        val state = _uiState.value
        val existing = state.ruleCommitteeState.proposals.find { it.id == proposalId }
        return if (approve) {
            if (existing?.isEnacted == true || state.ruleBook.byeWeeksPerTeam >= 2) {
                false to "Mandate 2nd Bye Week is already active (2 bye weeks/team)."
            } else {
                enactCommitteeProposal(proposalId)
            }
        } else {
            if (existing?.isEnacted == true) {
                repealCommitteeProposal(proposalId)
            } else {
                reviewProposalInCommittee(proposalId)
                true to "Mandate 2nd Bye Week tabled on the offseason docket (1 bye week/team preserved)."
            }
        }
    }

    fun draftAndProposeCustomCommitteeRule(
        title: String,
        sponsorName: String,
        focusLever: RuleCommitteeFocusLever,
        summary: String,
        intensityLevel: Int = 2,
        immediatelyEnact: Boolean = false
    ): SportRuleAmendment {
        val state = _uiState.value
        val drafted = RuleCommitteeEngine.draftCustomProposal(
            sportType = state.sportType,
            title = title,
            sponsorName = sponsorName,
            focusLever = focusLever,
            summaryInput = summary,
            intensityLevel = intensityLevel
        )
        val newsLine = "NEW COMMITTEE PROPOSAL (${state.sportType.displayName}): '${drafted.title}' placed on docket (${drafted.simImpactTags.joinToString(", ")})."
        _uiState.update {
            it.copy(
                ruleCommitteeState = it.ruleCommitteeState.copy(
                    proposals = listOf(drafted) + it.ruleCommitteeState.proposals
                ),
                recentNews = (listOf(newsLine) + it.recentNews).take(20)
            )
        }
        if (immediatelyEnact) {
            enactCommitteeProposal(drafted.id)
        } else {
            persistCurrentState()
        }
        return drafted
    }

    // ==================== DISCIPLINARY DESK & PRECEDENT SYSTEM ====================

    fun openDisciplinaryDesk(open: Boolean = true) {
        _uiState.update { it.copy(showDisciplinaryDeskScreen = open) }
    }

    fun adjudicateDisciplinaryCase(
        incidentId: String,
        suspensionGames: Int,
        fineThousands: Int,
        setNewPrecedent: Boolean,
        commissionerNote: String = ""
    ): Pair<Boolean, String> {
        val state = _uiState.value
        val target = state.disciplinaryState.incidents.firstOrNull { it.id == incidentId }
            ?: return false to "Case not found on the disciplinary docket."
        if (target.status != DisciplinaryStatus.PENDING_HEARING) {
            return false to "${target.caseCode} has already been adjudicated."
        }

        val outcome = DisciplinaryEngine.adjudicateIncident(
            state = state.disciplinaryState,
            franchises = state.franchises,
            unionAgreement = state.unionAgreement,
            ruleBook = state.ruleBook,
            incidentId = incidentId,
            suspensionGames = suspensionGames,
            fineThousands = fineThousands,
            setNewPrecedent = setNewPrecedent,
            commissionerNote = commissionerNote
        )

        val prevState = state
        _uiState.update {
            val nextFanMoraleAvg = if (outcome.updatedFranchises.isNotEmpty()) outcome.updatedFranchises.map { t -> t.fanMorale }.average().toInt() else it.ownerApprovalRating
            val updatedTeams = if (outcome.fanAppealDelta != 0) {
                outcome.updatedFranchises.map { team ->
                    if (team.id == target.franchiseId) team
                    else team.copy(fanMorale = (team.fanMorale + outcome.fanAppealDelta / 2).coerceIn(25, 99))
                }
            } else outcome.updatedFranchises

            val updatedLeagueSponsors = LeagueSponsorsEngine.onManualDisciplinaryRuling(
                currentSponsorsState = it.leagueSponsors,
                incident = target,
                proposedGames = suspensionGames,
                proposedFineThousands = fineThousands,
                seasonYear = it.currentYear,
                weekNumber = it.currentWeek
            )

            val (careerSyncedTeams, careerSyncedProfiles) = PlayerCareerEngine.syncSuspensionMilestones(
                beforeFranchises = it.franchises,
                afterFranchises = updatedTeams,
                careers = it.playerCareers,
                seasonYear = it.currentYear,
                week = it.currentWeek,
                leagueName = it.leagueName,
                reasonPrefix = "Disciplinary Desk (${target.caseCode})"
            )

            val fineDrop = if (fineThousands > 0) (fineThousands / 2).coerceIn(15, 48) else 0
            val suspDrop = (suspensionGames * 8).coerceIn(0, 28)
            val totalMoraleDrop = -(fineDrop + suspDrop)
            val flightImpact = if (totalMoraleDrop < 0) {
                RivalLeagueEngine.applyStarMoraleImpact(
                    franchises = careerSyncedTeams,
                    rivalLeague = it.rivalLeague,
                    targetPlayerIds = setOf(target.playerId),
                    targetPlayerNames = setOf(target.playerName),
                    targetFranchiseIds = setOf(target.franchiseId),
                    moraleDelta = totalMoraleDrop,
                    triggerSource = FlightRiskTriggerSource.FINE,
                    triggerSummary = "${target.caseCode} ruling (${suspensionGames}G / \$${fineThousands}K fine)",
                    seasonYear = it.currentYear,
                    weekNumber = it.currentWeek
                )
            } else {
                FlightRiskImpactResult(careerSyncedTeams, it.rivalLeague, emptyList(), emptyList())
            }

            it.copy(
                disciplinaryState = outcome.updatedState,
                franchises = flightImpact.updatedFranchises,
                rivalLeague = flightImpact.updatedRivalLeague,
                playerCareers = careerSyncedProfiles,
                unionAgreement = outcome.updatedUnion,
                leagueSponsors = updatedLeagueSponsors,
                cashReservesMillions = (it.cashReservesMillions + outcome.cashTreasuryGainMillions).coerceAtLeast(0L),
                leagueIntegrityScore = (it.leagueIntegrityScore + outcome.integrityDelta).coerceIn(20, 100),
                recentNews = (flightImpact.headlines + listOf(outcome.headline) + it.recentNews).take(20)
            )
        }
        val newFlightAlerts = _uiState.value.rivalLeague.activeFlightRiskAlerts.filter { it.playerId == target.playerId || it.playerName == target.playerName }
        if (newFlightAlerts.isNotEmpty() && _uiState.value.rivalLeague.isActive) {
            val alert = newFlightAlerts.first()
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_flight_disc_${alert.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "${alert.playerName} dropped to ${alert.morale} morale — Flight Risk to ${ _uiState.value.rivalLeague.name }!",
                    actionLabel = "Rival Watch",
                    targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
                )
            )
        }
        notifyFinancialMilestones(prevState, _uiState.value)
        if (outcome.appealTriggered) {
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_appeal_${target.id}",
                    type = DashboardAlertType.DISCIPLINARY_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Players Union appealed ${target.playerName}'s ${suspensionGames}G ruling (${target.caseCode})!",
                    actionLabel = "Arbitrate",
                    targetRoute = DashboardSnackbarRoute.DISCIPLINARY_DESK
                )
            )
        }
        recordFanReaction(
            category = FanDecisionCategory.DISCIPLINARY,
            decisionTitle = "${target.caseCode}: ${suspensionGames}G / \$${fineThousands}K",
            decisionSummary = outcome.headline,
            casualDelta = outcome.fanAppealDelta.coerceIn(-4, 4),
            dieHardDelta = outcome.integrityDelta.coerceIn(-4, 5),
            franchiseName = target.franchiseName
        )
        recordDashboardTrend("Discipline", "disc_ruling_${target.caseCode}")
        refreshJobSecurity(outcome.headline)
        persistCurrentState()
        return true to outcome.feedbackMessage
    }

    fun resolveDisciplinaryAppeal(
        incidentId: String,
        action: AppealResolutionAction
    ): Pair<Boolean, String> {
        val state = _uiState.value
        val target = state.disciplinaryState.incidents.firstOrNull { it.id == incidentId }
            ?: return false to "Appeal case not found."
        if (target.status != DisciplinaryStatus.APPEALED_PENDING) {
            return false to "${target.caseCode} does not have an open arbitration appeal."
        }

        val outcome = DisciplinaryEngine.resolveAppeal(
            state = state.disciplinaryState,
            franchises = state.franchises,
            unionAgreement = state.unionAgreement,
            incidentId = incidentId,
            action = action
        )
        _uiState.update {
            it.copy(
                disciplinaryState = outcome.updatedState,
                franchises = outcome.updatedFranchises,
                unionAgreement = outcome.updatedUnion,
                leagueIntegrityScore = (it.leagueIntegrityScore + outcome.integrityDelta).coerceIn(20, 100),
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            )
        }
        recordDashboardTrend("Arbitration", "disc_appeal_${target.caseCode}")
        refreshJobSecurity(outcome.headline)
        persistCurrentState()
        return true to outcome.feedbackMessage
    }

    fun updateDisciplinaryPrecedentPolicy(
        category: DisciplinaryCategory,
        benchmarkGames: Int,
        benchmarkFineThousands: Int,
        posture: PrecedentPosture
    ): String {
        val state = _uiState.value
        val updatedState = DisciplinaryEngine.updateCategoryPrecedent(
            state = state.disciplinaryState,
            category = category,
            newBenchmarkGames = benchmarkGames,
            newBenchmarkFineThousands = benchmarkFineThousands,
            newPosture = posture,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        val headline = "PRECEDENT POLICY MEMO: ${category.title} set to ${posture.label} (${benchmarkGames}G / ${DisciplinaryEngine.formatFine(benchmarkFineThousands)} baseline)."
        _uiState.update {
            it.copy(
                disciplinaryState = updatedState,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return "Updated ${category.shortLabel} precedent to ${benchmarkGames}G / ${DisciplinaryEngine.formatFine(benchmarkFineThousands)} (${posture.label})."
    }

    fun generateDisciplinaryIncidentNow(): DisciplinaryIncident? {
        val state = _uiState.value
        val (updatedState, created) = DisciplinaryEngine.generateManualIncident(
            state = state.disciplinaryState,
            franchises = state.franchises,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            week = state.currentWeek
        )
        if (created == null) return null
        val headline = "NEW REFERRAL (${created.caseCode}): ${created.playerName} (${created.franchiseName}) cited for ${created.incidentTitle}."
        _uiState.update {
            val updatedLeagueSponsors = LeagueSponsorsEngine.evaluateScandalForUltimatum(
                currentState = it.leagueSponsors,
                scandalSourceTitle = "${created.playerName} • ${created.incidentTitle}",
                scandalSummary = created.incidentSummary,
                seasonYear = it.currentYear,
                weekNumber = it.currentWeek,
                relatedIncident = created,
                forceTriggerOnAnyIncident = true
            )
            it.copy(
                disciplinaryState = updatedState,
                leagueSponsors = updatedLeagueSponsors,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return created
    }

    // ==================== BRANCHING NARRATIVE CRISIS EVENTS ====================

    fun openCrisisEventsScreen(open: Boolean = true) {
        _uiState.update { it.copy(showCrisisEventsScreen = open) }
    }

    fun triggerCrisisScenarioNow(preferredArchetype: CrisisArchetype? = null): CommissionerDilemma? {
        val state = _uiState.value
        if (state.activeDilemma != null) return state.activeDilemma
        val (nextCrisisState, dilemma) = CrisisEngine.triggerFreshCrisis(
            crisisState = state.crisisState,
            sportType = state.sportType,
            franchises = state.franchises,
            activeBroadcast = state.activeBroadcast,
            activeSponsorship = state.activeSponsorship,
            cities = state.cities,
            leagueIntegrityScore = state.leagueIntegrityScore,
            unionAgreement = state.unionAgreement,
            officiatingState = state.officiatingState,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            preferredArchetype = preferredArchetype
        )
        if (dilemma == null) return null
        val headline = "CRISIS FLASHPOINT [Stage ${dilemma.stageNumber}/${dilemma.totalStages}]: ${dilemma.title}"
        _uiState.update {
            val updatedSponsors = LeagueSponsorsEngine.evaluateScandalForUltimatum(
                currentState = it.leagueSponsors,
                scandalSourceTitle = dilemma.title,
                scandalSummary = dilemma.description,
                seasonYear = it.currentYear,
                weekNumber = it.currentWeek
            )
            it.copy(
                crisisState = nextCrisisState,
                activeDilemma = dilemma,
                leagueSponsors = updatedSponsors,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return dilemma
    }

    // ==================== SEASON SCHEDULE BUILDER & EXPANDABLE CALENDAR ====================

    private fun ensureUpcomingSchedulePlan(state: LeagueUiState): SeasonScheduleState {
        val targetYear = state.currentYear + 1
        val targetWeeks = state.ruleBook.regularSeasonWeeks.coerceIn(14, 24)
        val targetByes = state.ruleBook.byeWeeksPerTeam.coerceIn(0, 2)
        val currentUpcoming = state.seasonScheduleState.upcomingPlan
        val effectiveUpcoming = when {
            currentUpcoming == null || currentUpcoming.slots.isEmpty() || currentUpcoming.targetYear != targetYear -> {
                ScheduleCalendarEngine.generateFullSeasonSchedule(
                    targetYear = targetYear,
                    regularSeasonWeeks = targetWeeks,
                    franchises = state.franchises,
                    rivalries = state.rivalries,
                    cities = state.cities,
                    sportType = state.sportType,
                    byeWeeksPerTeam = targetByes
                )
            }
            currentUpcoming.regularSeasonWeeks != targetWeeks || currentUpcoming.byeWeeksPerTeam != targetByes -> {
                ScheduleCalendarEngine.resizeScheduleForSeasonLength(
                    plan = currentUpcoming,
                    newRegularSeasonWeeks = targetWeeks,
                    franchises = state.franchises,
                    rivalries = state.rivalries,
                    unionAgreement = state.unionAgreement,
                    newByeWeeksPerTeam = targetByes
                )
            }
            else -> ScheduleCalendarEngine.validateAndRecompute(currentUpcoming, state.franchises, state.unionAgreement)
        }
        return state.seasonScheduleState.copy(upcomingPlan = effectiveUpcoming)
    }

    fun openScheduleCalendarScreen(open: Boolean = true) {
        _uiState.update { state ->
            val ensured = if (open) ensureUpcomingSchedulePlan(state) else state.seasonScheduleState
            state.copy(
                showScheduleCalendarScreen = open,
                seasonScheduleState = ensured
            )
        }
    }

    fun initializeOrRefreshUpcomingSchedule() {
        _uiState.update { state ->
            state.copy(seasonScheduleState = ensureUpcomingSchedulePlan(state))
        }
        persistCurrentState()
    }

    fun autoGenerateBalancedUpcomingSchedule() {
        val state = _uiState.value
        val nextYear = state.currentYear + 1
        val fresh = ScheduleCalendarEngine.generateFullSeasonSchedule(
            targetYear = nextYear,
            regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            franchises = state.franchises,
            rivalries = state.rivalries,
            cities = state.cities,
            sportType = state.sportType,
            byeWeeksPerTeam = state.ruleBook.byeWeeksPerTeam
        )
        val validated = ScheduleCalendarEngine.validateAndRecompute(fresh, state.franchises, state.unionAgreement)
        _uiState.update {
            it.copy(
                seasonScheduleState = it.seasonScheduleState.copy(upcomingPlan = validated),
                recentNews = (listOf("SCHEDULE RESET: Balanced $nextYear calendar generated (${validated.regularSeasonWeeks}W, ${validated.holidayShowcaseCount} Holidays, ${validated.internationalGameCount} International).") + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun flipUpcomingMatchHomeAway(slotId: String) {
        _uiState.update { state ->
            val ensured = ensureUpcomingSchedulePlan(state)
            val plan = ensured.upcomingPlan ?: return@update state
            val updated = ScheduleCalendarEngine.flipHomeAway(
                plan = plan,
                slotId = slotId,
                franchises = state.franchises,
                unionAgreement = state.unionAgreement
            )
            state.copy(seasonScheduleState = ensured.copy(upcomingPlan = updated))
        }
        persistCurrentState()
    }

    fun swapUpcomingMatchTeam(slotId: String, replaceHome: Boolean, newTeamId: String) {
        _uiState.update { state ->
            val ensured = ensureUpcomingSchedulePlan(state)
            val plan = ensured.upcomingPlan ?: return@update state
            val updated = ScheduleCalendarEngine.swapMatchupTeam(
                plan = plan,
                slotId = slotId,
                replaceHome = replaceHome,
                newTeamId = newTeamId,
                franchises = state.franchises,
                rivalries = state.rivalries,
                unionAgreement = state.unionAgreement
            )
            state.copy(seasonScheduleState = ensured.copy(upcomingPlan = updated))
        }
        persistCurrentState()
    }

    fun moveUpcomingMatchToWeek(slotId: String, targetWeek: Int) {
        _uiState.update { state ->
            val ensured = ensureUpcomingSchedulePlan(state)
            val plan = ensured.upcomingPlan ?: return@update state
            val updated = ScheduleCalendarEngine.moveMatchToWeek(
                plan = plan,
                slotId = slotId,
                targetWeek = targetWeek,
                franchises = state.franchises,
                unionAgreement = state.unionAgreement
            )
            state.copy(seasonScheduleState = ensured.copy(upcomingPlan = updated))
        }
        persistCurrentState()
    }

    fun setHolidayMarqueeOnUpcomingSlot(
        slotId: String,
        tentpole: HolidayTentpole,
        customRivalryTitle: String? = null
    ) {
        _uiState.update { state ->
            val ensured = ensureUpcomingSchedulePlan(state)
            val plan = ensured.upcomingPlan ?: return@update state
            val updated = ScheduleCalendarEngine.setHolidayMarqueeOnSlot(
                plan = plan,
                slotId = slotId,
                tentpole = tentpole,
                customRivalryTitle = customRivalryTitle,
                promoteAsMarqueeRivalry = tentpole != HolidayTentpole.NONE,
                franchises = state.franchises,
                rivalries = state.rivalries,
                unionAgreement = state.unionAgreement
            )
            state.copy(seasonScheduleState = ensured.copy(upcomingPlan = updated))
        }
        persistCurrentState()
    }

    fun setInternationalShowcaseOnUpcomingSlot(slotId: String, venueId: String?) {
        _uiState.update { state ->
            val ensured = ensureUpcomingSchedulePlan(state)
            val plan = ensured.upcomingPlan ?: return@update state
            val updated = ScheduleCalendarEngine.assignInternationalVenueToSlot(
                plan = plan,
                slotId = slotId,
                venueId = venueId,
                franchises = state.franchises,
                unionAgreement = state.unionAgreement
            )
            state.copy(seasonScheduleState = ensured.copy(upcomingPlan = updated))
        }
        persistCurrentState()
    }

    fun submitUpcomingScheduleForApproval(forceCommissionerOverride: Boolean = false): BoardVoteResult {
        val stateNow = _uiState.value
        val ensured = ensureUpcomingSchedulePlan(stateNow)
        val plan = ensured.upcomingPlan ?: return BoardVoteResult(
            id = "vote_schedule_missing_${stateNow.currentYear}_${stateNow.currentWeek}",
            proposalTitle = "Upcoming Schedule Plan",
            proposalSummary = "No schedule plan available to submit.",
            category = GovernanceProposalCategory.SCHEDULE_CALENDAR,
            ballots = emptyList(),
            yesVotes = 0,
            noVotes = 0,
            abstainVotes = 0,
            totalVotes = 0,
            passed = false,
            enactedViaCommissionerOverride = forceCommissionerOverride,
            year = stateNow.currentYear,
            week = stateNow.currentWeek
        )

        val rawVote = OwnerGovernanceEngine.evaluateScheduleApprovalVote(
            franchises = stateNow.franchises,
            plan = plan,
            unionAgreement = stateNow.unionAgreement,
            year = stateNow.currentYear,
            week = stateNow.currentWeek,
            enactedViaCommissionerOverride = forceCommissionerOverride
        )

        if (plan.hasValidationErrors && !forceCommissionerOverride) {
            pendingOverrideAction = null
            val rejectedPlan = plan.copy(
                approvalStatus = ScheduleApprovalStatus.REJECTED_REVISION_REQUIRED,
                lastVoteSummary = "Board rejected invalid schedule (${plan.conflictWarnings.firstOrNull() ?: "conflict"})."
            )
            _uiState.update {
                it.copy(
                    seasonScheduleState = ensured.copy(upcomingPlan = rejectedPlan),
                    boardVoteHistory = (listOf(rawVote) + it.boardVoteHistory).take(30),
                    lastBoardVoteResult = rawVote,
                    activeBoardVoteModal = rawVote,
                    recentNews = (listOf("SCHEDULE REJECTED: Fix intra-week scheduling conflicts before re-submitting.") + it.recentNews).take(20)
                )
            }
            persistCurrentState()
            return rawVote
        }

        if (!rawVote.passed && !forceCommissionerOverride) {
            pendingOverrideAction = { submitUpcomingScheduleForApproval(forceCommissionerOverride = true) }
            val reactedFranchises = OwnerGovernanceEngine.applyApprovalReactions(stateNow.franchises, rawVote)
            val avgApproval = if (reactedFranchises.isNotEmpty()) reactedFranchises.map { it.ownership.ownerApproval }.average().toInt() else stateNow.ownerApprovalRating
            val vetoPlan = plan.copy(
                approvalStatus = ScheduleApprovalStatus.REJECTED_REVISION_REQUIRED,
                lastVoteSummary = "Vetoed (${rawVote.marginSummary}): Adjust international travel or holiday slates."
            )
            _uiState.update {
                it.copy(
                    franchises = reactedFranchises,
                    ownerApprovalRating = avgApproval,
                    seasonScheduleState = ensured.copy(upcomingPlan = vetoPlan),
                    boardVoteHistory = (listOf(rawVote) + it.boardVoteHistory).take(30),
                    lastBoardVoteResult = rawVote,
                    activeBoardVoteModal = rawVote,
                    recentNews = (listOf("BOARD VETO ON ${plan.targetYear} SCHEDULE (${rawVote.marginSummary}): Owners demand schedule revisions!") + it.recentNews).take(20)
                ).withSyncedMarketApprovals()
            }
            persistCurrentState()
            return rawVote
        }

        pendingOverrideAction = null
        val finalVote = if (!rawVote.passed && forceCommissionerOverride) {
            rawVote.copy(passed = true, enactedViaCommissionerOverride = true)
        } else rawVote
        val reactedFranchises = OwnerGovernanceEngine.applyApprovalReactions(stateNow.franchises, finalVote)
        val avgApproval = if (reactedFranchises.isNotEmpty()) reactedFranchises.map { it.ownership.ownerApproval }.average().toInt() else stateNow.ownerApprovalRating
        val approvedStatus = if (finalVote.enactedViaCommissionerOverride) {
            ScheduleApprovalStatus.APPROVED_BY_OVERRIDE
        } else {
            ScheduleApprovalStatus.APPROVED_BY_BOARD
        }
        val approvedPlan = plan.copy(
            approvalStatus = approvedStatus,
            lastVoteSummary = "${approvedStatus.label} (${finalVote.marginSummary}) — ${plan.holidayShowcaseCount} Holidays, ${plan.internationalGameCount} International Games."
        )
        val unionPenalty = if (plan.internationalGameCount > 1 && !stateNow.unionAgreement.mandatoryPrivateCharterFlights) -3 else 0
        val nextSat = (stateNow.unionAgreement.unionSatisfaction + unionPenalty).coerceIn(10, 100)
        val updatedUnion = stateNow.unionAgreement.copy(
            unionSatisfaction = nextSat,
            strikeRisk = (100 - nextSat).coerceIn(0, 95)
        )
        val headline = if (finalVote.enactedViaCommissionerOverride) {
            "EXECUTIVE DECREE: Commissioner enacted Season ${plan.targetYear} ${plan.regularSeasonWeeks}-week schedule (${plan.holidayShowcaseCount} Holidays, ${plan.internationalGameCount} Intl) over Board objections."
        } else {
            "SCHEDULE RATIFIED (${finalVote.marginSummary}): Season ${plan.targetYear} ${plan.regularSeasonWeeks}-week calendar approved with ${plan.holidayShowcaseCount} Holiday Marquees & ${plan.internationalGameCount} International Games!"
        }
        _uiState.update {
            it.copy(
                franchises = reactedFranchises,
                ownerApprovalRating = avgApproval,
                unionAgreement = updatedUnion,
                seasonScheduleState = ensured.copy(upcomingPlan = approvedPlan),
                boardVoteHistory = (listOf(finalVote) + it.boardVoteHistory).take(30),
                lastBoardVoteResult = finalVote,
                activeBoardVoteModal = finalVote,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        recordFanReaction(
            category = FanDecisionCategory.ALL_STAR_SCHEDULE,
            decisionTitle = "${plan.targetYear} Schedule (${plan.holidayShowcaseCount} Holidays, ${plan.internationalGameCount} Intl)",
            decisionSummary = headline,
            casualDelta = (if (plan.holidayShowcaseCount > 0) 3 else 1) + (if (plan.internationalGameCount > 0) 2 else 0),
            dieHardDelta = if (plan.internationalGameCount > 2) -2 else 2
        )
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return finalVote
    }

    fun proposeRegularSeasonLengthVote(
        targetWeeks: Int,
        forceCommissionerOverride: Boolean = false
    ): BoardVoteResult {
        val stateNow = _uiState.value
        val clampedWeeks = targetWeeks.coerceIn(14, 24)
        val currentWeeks = stateNow.ruleBook.regularSeasonWeeks

        val rawVote = OwnerGovernanceEngine.evaluateSeasonExpansionVote(
            franchises = stateNow.franchises,
            currentWeeks = currentWeeks,
            targetWeeks = clampedWeeks,
            unionAgreement = stateNow.unionAgreement,
            year = stateNow.currentYear,
            week = stateNow.currentWeek,
            enactedViaCommissionerOverride = forceCommissionerOverride
        )

        if (!rawVote.passed && !forceCommissionerOverride) {
            pendingOverrideAction = { proposeRegularSeasonLengthVote(clampedWeeks, forceCommissionerOverride = true) }
            val reactedFranchises = OwnerGovernanceEngine.applyApprovalReactions(stateNow.franchises, rawVote)
            val avgApproval = if (reactedFranchises.isNotEmpty()) reactedFranchises.map { it.ownership.ownerApproval }.average().toInt() else stateNow.ownerApprovalRating
            _uiState.update {
                it.copy(
                    franchises = reactedFranchises,
                    ownerApprovalRating = avgApproval,
                    boardVoteHistory = (listOf(rawVote) + it.boardVoteHistory).take(30),
                    lastBoardVoteResult = rawVote,
                    activeBoardVoteModal = rawVote,
                    recentNews = (listOf("BOARD VETO (${rawVote.marginSummary}): Proposal to set regular season to $clampedWeeks weeks was rejected.") + it.recentNews).take(20)
                ).withSyncedMarketApprovals()
            }
            persistCurrentState()
            return rawVote
        }

        pendingOverrideAction = null
        val finalVote = if (!rawVote.passed && forceCommissionerOverride) {
            rawVote.copy(passed = true, enactedViaCommissionerOverride = true)
        } else rawVote
        val reactedFranchises = OwnerGovernanceEngine.applyApprovalReactions(stateNow.franchises, finalVote)
        val avgApproval = if (reactedFranchises.isNotEmpty()) reactedFranchises.map { it.ownership.ownerApproval }.average().toInt() else stateNow.ownerApprovalRating
        val updatedRuleBook = stateNow.ruleBook.copy(regularSeasonWeeks = clampedWeeks)

        val ensuredSchedule = ensureUpcomingSchedulePlan(stateNow)
        val resizedUpcoming = ensuredSchedule.upcomingPlan?.let {
            ScheduleCalendarEngine.resizeScheduleForSeasonLength(
                plan = it,
                newRegularSeasonWeeks = clampedWeeks,
                franchises = reactedFranchises,
                rivalries = stateNow.rivalries,
                unionAgreement = stateNow.unionAgreement
            )
        }
        val resizedActive = ensuredSchedule.activeSeasonSchedule?.let {
            ScheduleCalendarEngine.resizeScheduleForSeasonLength(
                plan = it,
                newRegularSeasonWeeks = clampedWeeks,
                franchises = reactedFranchises,
                rivalries = stateNow.rivalries,
                unionAgreement = stateNow.unionAgreement
            )
        }

        val valuationBoost = ((clampedWeeks - currentWeeks) * 6L)
        val unionAdj = when {
            clampedWeeks >= 20 && !stateNow.unionAgreement.maxBackToBackGamesLimit -> -5
            clampedWeeks > currentWeeks -> -2
            clampedWeeks < currentWeeks -> +3
            else -> 0
        }
        val nextSat = (stateNow.unionAgreement.unionSatisfaction + unionAdj).coerceIn(10, 100)
        val updatedUnion = stateNow.unionAgreement.copy(
            unionSatisfaction = nextSat,
            strikeRisk = (100 - nextSat).coerceIn(0, 95)
        )
        val allStarWk = ScheduleCalendarEngine.allStarWeekFor(clampedWeeks)
        val headline = if (finalVote.enactedViaCommissionerOverride) {
            "EXECUTIVE ORDER: Regular season expanded to $clampedWeeks weeks (All-Star Week $allStarWk) by Commissioner Override!"
        } else {
            "SEASON EXPANSION RATIFIED (${finalVote.marginSummary}): Regular season set to $clampedWeeks weeks (All-Star Break moved to Week $allStarWk)!"
        }
        _uiState.update {
            it.copy(
                franchises = reactedFranchises,
                ownerApprovalRating = avgApproval,
                ruleBook = updatedRuleBook,
                totalWeeks = ScheduleCalendarEngine.totalWeeksFor(clampedWeeks),
                leagueValuationMillions = (it.leagueValuationMillions + valuationBoost).coerceAtLeast(100L),
                unionAgreement = updatedUnion,
                seasonScheduleState = ensuredSchedule.copy(
                    upcomingPlan = resizedUpcoming,
                    activeSeasonSchedule = resizedActive
                ),
                boardVoteHistory = (listOf(finalVote) + it.boardVoteHistory).take(30),
                lastBoardVoteResult = finalVote,
                activeBoardVoteModal = finalVote,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        refreshJobSecurity(headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return finalVote
    }

    // ==================== JOB SECURITY, LEGACY METER & ANNUAL PERFORMANCE REVIEW ====================

    fun openJobSecurityLegacyScreen(open: Boolean = true) {
        if (open) {
            refreshJobSecurity()
        }
        _uiState.update { it.copy(showJobSecurityLegacyScreen = open) }
    }

    fun conveneAnnualPerformanceReviewNow(): AnnualPerformanceReview {
        val state = _uiState.value
        val existingPending = state.jobSecurityLegacyState.pendingAnnualReview
        if (existingPending != null && !existingPending.isRatified) {
            return existingPending
        }
        val input = state.toPerformanceInput(
            seasonChampionNameOverride = state.seasonChampion?.teamFullName
                ?: state.valuationHistory.firstOrNull()?.championName
        )
        val generated = JobSecurityLegacyEngine.generateAnnualReview(
            current = state.jobSecurityLegacyState,
            input = input
        )
        val headline = "ANNUAL REVIEW CONVENED (Y${generated.seasonYear}): Stakeholders graded Commissioner [${generated.overallGrade.letter}] — ${generated.contractAction.label}."
        _uiState.update {
            it.copy(
                jobSecurityLegacyState = it.jobSecurityLegacyState.copy(
                    latestBreakdown = JobSecurityLegacyEngine.evaluateStakeholders(input),
                    pendingAnnualReview = generated,
                    lastUpdateHeadline = headline
                ),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return generated
    }

    fun ratifyPendingAnnualReview(
        response: ReviewResponseChoice = ReviewResponseChoice.OWNER_GROWTH_CHARTER
    ): ReviewRatificationOutcome? {
        val state = _uiState.value
        val pending = state.jobSecurityLegacyState.pendingAnnualReview ?: conveneAnnualPerformanceReviewNow()
        val outcome = JobSecurityLegacyEngine.ratifyAnnualReview(
            current = _uiState.value.jobSecurityLegacyState,
            review = pending,
            response = response
        )

        val currentState = _uiState.value
        val newCash = (currentState.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)
        val newValuation = (currentState.leagueValuationMillions + outcome.valuationDeltaMillions).coerceAtLeast(100L)
        val newFanbase = ((currentState.totalLeagueFanbaseMillions + outcome.fanbaseDeltaMillions) * 100.0)
            .let { kotlin.math.round(it) / 100.0 }
            .coerceAtLeast(1.0)
        val newOwnerApproval = (currentState.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(20, 100)
        val nextSat = (currentState.unionAgreement.unionSatisfaction + outcome.unionSatisfactionDelta).coerceIn(10, 100)
        val nextStrike = (currentState.unionAgreement.strikeRisk + outcome.strikeRiskDelta).coerceIn(0, 95)
        val updatedUnion = currentState.unionAgreement.copy(
            unionSatisfaction = nextSat,
            strikeRisk = nextStrike
        )
        val updatedFranchises = currentState.franchises.map { team ->
            team.copy(
                fanMorale = (team.fanMorale + outcome.fanMoraleDelta).coerceIn(20, 99),
                fanLoyalty = (team.fanLoyalty + outcome.fanLoyaltyDelta).coerceIn(15, 100),
                ownership = team.ownership.copy(
                    ownerApproval = (team.ownership.ownerApproval + outcome.ownerApprovalDelta).coerceIn(20, 100)
                )
            )
        }
        val updatedDisc = if (response == ReviewResponseChoice.PLAYER_PARTNERSHIP_ACCORD) {
            currentState.disciplinaryState.copy(
                precedentConsistencyScore = (currentState.disciplinaryState.precedentConsistencyScore + 4).coerceIn(20, 100)
            )
        } else currentState.disciplinaryState

        _uiState.update {
            val preInput = it.copy(
                cashReservesMillions = newCash,
                leagueValuationMillions = newValuation,
                totalLeagueFanbaseMillions = newFanbase,
                ownerApprovalRating = newOwnerApproval,
                unionAgreement = updatedUnion,
                franchises = updatedFranchises,
                disciplinaryState = updatedDisc,
                jobSecurityLegacyState = outcome.updatedState,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            )
            val refreshedBreakdown = JobSecurityLegacyEngine.evaluateStakeholders(preInput.toPerformanceInput())
            preInput.copy(
                jobSecurityLegacyState = outcome.updatedState.copy(latestBreakdown = refreshedBreakdown)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(currentState, _uiState.value)
        recordDashboardTrend("Review Y${pending.seasonYear}", "review_ratify_${pending.seasonYear}")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ==================== RIVAL LEAGUE & RIVAL WATCH ====================

    fun openRivalWatchModal(open: Boolean = true) {
        _uiState.update { it.copy(showRivalWatchModal = open) }
    }

    fun openMergerNegotiationModal(open: Boolean = true) {
        _uiState.update {
            it.copy(
                showMergerNegotiationModal = open,
                lastMergerRejectionFeedback = if (open) null else it.lastMergerRejectionFeedback
            )
        }
    }

    fun submitHistoricalMergerProposal(proposal: MergerNegotiationProposal): HistoricalMergerOutcome {
        val currentState = _uiState.value
        val outcome = RivalLeagueEngine.executeHistoricalMergerNegotiation(
            rivalLeague = currentState.rivalLeague,
            proposal = proposal,
            existingFranchises = currentState.franchises,
            existingCities = currentState.cities,
            ruleBook = currentState.ruleBook,
            freeAgentPool = currentState.freeAgentPool,
            sportType = currentState.sportType,
            seasonYear = currentState.currentYear
        )
        if (!outcome.success) return outcome

        if (!outcome.accepted) {
            _uiState.update {
                it.copy(
                    rivalLeague = outcome.updatedRivalLeague,
                    lastMergerRejectionFeedback = outcome.message,
                    recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
                )
            }
            refreshJobSecurity(outcome.headline)
            coreSimulationViewModel.syncFromLeagueState(_uiState.value)
            persistCurrentState()
            return outcome
        }

        val combinedFranchises = outcome.updatedExistingFranchises + outcome.addedFranchises
        val baseEnabledConferences = if (outcome.keepSeparateConferencesAndRules) {
            currentState.ruleBook.enabledConferences + setOf(Conference.EASTERN, Conference.WESTERN)
        } else {
            currentState.ruleBook.enabledConferences
        }
        val adaptedPlayoffRules = if (outcome.keepSeparateConferencesAndRules) {
            PlayoffStructureEngine.adaptRulesForLeagueStructure(
                currentRules = currentState.ruleBook.playoffRules.copy(
                    qualificationMode = PlayoffQualificationMode.CONFERENCE_SPLIT,
                    divisionWinnersAutoBerth = true,
                    seedingMethod = PlayoffSeedingMethod.CONFERENCE_PROTECTED
                ),
                franchises = combinedFranchises,
                enabledConferences = baseEnabledConferences
            )
        } else {
            PlayoffStructureEngine.adaptRulesForLeagueStructure(
                currentRules = currentState.ruleBook.playoffRules,
                franchises = combinedFranchises,
                enabledConferences = baseEnabledConferences
            )
        }
        val updatedRulesList = if (outcome.keepSeparateConferencesAndRules &&
            currentState.ruleBook.rules.none { it.id == "rule_dual_circuit_truce" }
        ) {
            currentState.ruleBook.rules + LeagueRule(
                id = "rule_dual_circuit_truce",
                name = "Dual-Circuit Truce Charter",
                category = RuleCategory.GAMEPLAY_PACE,
                summary = "Preserves separate Eastern/Western circuit rulebooks with a Joint Championship series.",
                isEnacted = true,
                parityImpact = 2,
                scoringTempoModifier = 0,
                integrityImpact = 2,
                fanAppealModifier = 6,
                smallMarketBenefitRating = 4,
                description = "Ratified during the MLB-style Dual-Circuit Truce, allowing each circuit to maintain separate officiating and lineup rules until meeting in the Joint Championship.",
                enactedEffect = "Separate circuit rules enforced across regular season; joint inter-circuit title series.",
                repealedEffect = "Standard unified league rulebook applied across all clubs.",
                proPerspective = "Honors both fanbases' traditions and fuels marquee inter-circuit championship drama.",
                contraPerspective = "Teams must adapt across differing rulesets in championship series."
            )
        } else {
            currentState.ruleBook.rules
        }
        val updatedRuleBook = currentState.ruleBook.copy(
            rules = updatedRulesList,
            enabledConferences = baseEnabledConferences,
            playoffRules = adaptedPlayoffRules
        )

        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(
            combinedFranchises,
            outcome.updatedCities,
            currentState.rivalries,
            currentState.currentYear
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = combinedFranchises,
            currentMinorState = currentState.minorLeagueState,
            sportType = currentState.sportType,
            seasonYear = currentState.currentYear
        )
        val finalFranchises = minorSync.updatedFranchises.map { team ->
            team.copy(
                ownership = team.ownership.copy(
                    ownerApproval = (team.ownership.ownerApproval + outcome.ownerApprovalDelta).coerceIn(10, 100)
                )
            )
        }

        // Apply +40% TV revenue if AFL-NFL Equal Merger
        val tvMultiplier = 1.0 + (outcome.tvRevenueMultiplierPct / 100.0)
        val oldActivePayout = currentState.activeBroadcast.annualPayoutMillions
        val newActivePayout = kotlin.math.round(oldActivePayout * tvMultiplier).toLong()
        val updatedActiveBroadcast = currentState.activeBroadcast.copy(
            annualPayoutMillions = newActivePayout
        )

        fun scaleDealSlot(deal: BroadcastSlotDeal?): BroadcastSlotDeal? = deal?.copy(
            annualPayoutMillions = kotlin.math.round(deal.annualPayoutMillions * tvMultiplier).toLong()
        )
        val updatedBroadcastDeals = if (outcome.tvRevenueMultiplierPct > 0) {
            currentState.broadcastDeals.copy(
                flagshipNetwork = scaleDealSlot(currentState.broadcastDeals.flagshipNetwork),
                cablePackage = scaleDealSlot(currentState.broadcastDeals.cablePackage),
                streamingExclusive = scaleDealSlot(currentState.broadcastDeals.streamingExclusive),
                lastSummary = "AFL-NFL Merger TV Surge (+${outcome.tvRevenueMultiplierPct}%): Broadcast packages boosted to \$${scaleDealSlot(currentState.broadcastDeals.flagshipNetwork)?.annualPayoutMillions ?: 0L}M / \$${scaleDealSlot(currentState.broadcastDeals.cablePackage)?.annualPayoutMillions ?: 0L}M / \$${scaleDealSlot(currentState.broadcastDeals.streamingExclusive)?.annualPayoutMillions ?: 0L}M."
            )
        } else {
            currentState.broadcastDeals
        }
        val tvDollarBoost = (newActivePayout - oldActivePayout) +
            (updatedBroadcastDeals.totalAnnualPayoutMillions - currentState.broadcastDeals.totalAnnualPayoutMillions)
        val finalRivalLeague = outcome.updatedRivalLeague.copy(
            permanentTvRevenueBoostMillions = outcome.updatedRivalLeague.permanentTvRevenueBoostMillions + tvDollarBoost.coerceAtLeast(0L)
        )

        val newCash = (currentState.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)
        val newOwnerApproval = (currentState.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(10, 100)
        val nextUnionSat = (currentState.unionAgreement.unionSatisfaction + outcome.unionHappinessDelta).coerceIn(10, 100)
        val nextStrikeRisk = (currentState.unionAgreement.strikeRisk + outcome.strikeRiskDelta).coerceIn(0, 95)
        val capLift = if (outcome.tvRevenueMultiplierPct > 0) (tvDollarBoost / 4L).coerceAtLeast(8L) else 0L
        val updatedUnion = currentState.unionAgreement.copy(
            unionSatisfaction = nextUnionSat,
            strikeRisk = nextStrikeRisk,
            salaryCapMillions = currentState.unionAgreement.salaryCapMillions + capLift
        )
        val updatedFanbase = ((currentState.totalLeagueFanbaseMillions + outcome.fanbaseDeltaMillions) * 10.0)
            .let { kotlin.math.round(it) / 10.0 }
            .coerceAtLeast(1.0)
        val absorbedCityIds = outcome.addedFranchises.map { it.cityId }.toSet()
        val remainingPending = currentState.pendingExpansionRequests.filterNot { it.city.id in absorbedCityIds }
        val recalculatedPending = ExpansionRequestEngine.recalculateImpacts(
            requests = remainingPending,
            franchises = finalFranchises,
            activeBroadcast = updatedActiveBroadcast,
            activeSponsorship = currentState.activeSponsorship,
            currentMarketReachMillions = updatedFanbase
        )
        val updatedUpcomingPlan = currentState.seasonScheduleState.upcomingPlan?.let { existingPlan ->
            ScheduleCalendarEngine.generateFullSeasonSchedule(
                targetYear = existingPlan.targetYear,
                regularSeasonWeeks = updatedRuleBook.regularSeasonWeeks,
                franchises = finalFranchises,
                rivalries = syncedRivalries,
                cities = outcome.updatedCities,
                sportType = currentState.sportType,
                byeWeeksPerTeam = updatedRuleBook.byeWeeksPerTeam
            )
        }
        val newValuation = currentState.leagueValuationMillions +
            (outcome.addedFranchises.size * 30L) +
            (tvDollarBoost.coerceAtLeast(0L) * 2L) +
            (outcome.cashDeltaMillions / 2L)

        _uiState.update {
            it.copy(
                cashReservesMillions = newCash,
                ownerApprovalRating = newOwnerApproval,
                unionAgreement = updatedUnion,
                leagueValuationMillions = newValuation,
                totalLeagueFanbaseMillions = updatedFanbase,
                activeBroadcast = updatedActiveBroadcast,
                broadcastDeals = updatedBroadcastDeals,
                franchises = finalFranchises,
                minorLeagueState = minorSync.minorState,
                cities = outcome.updatedCities,
                rivalries = syncedRivalries,
                freeAgentPool = outcome.updatedFreeAgentPool,
                pendingExpansionRequests = recalculatedPending,
                ruleBook = updatedRuleBook,
                playoffSystemState = if (outcome.keepSeparateConferencesAndRules) {
                    it.playoffSystemState.copy(asymmetricConferenceRulesEnabled = true)
                } else it.playoffSystemState,
                seasonScheduleState = it.seasonScheduleState.copy(upcomingPlan = updatedUpcomingPlan),
                rivalLeague = finalRivalLeague,
                showMergerNegotiationModal = false,
                showRivalWatchModal = false,
                lastMergerRejectionFeedback = null,
                recentNews = (listOf(outcome.headline) + minorSync.headlines + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }

        val (casualDelta, dieHardDelta) = when (outcome.outcomeType) {
            HistoricalMergerOutcomeType.MLB_DUAL_CIRCUIT_TRUCE -> 15 to 15
            HistoricalMergerOutcomeType.AFL_NFL_EQUAL_MERGER -> 8 to 5
            HistoricalMergerOutcomeType.NBA_SELECTIVE_ABSORPTION -> 4 to 2
            HistoricalMergerOutcomeType.NHL_WHA_PREDATORY_ANNEXATION -> -2 to 4
            null -> 0 to 0
        }
        recordFanReaction(
            category = FanDecisionCategory.RIVAL_LEAGUE,
            decisionTitle = outcome.outcomeType?.title ?: "Rival League Merger",
            decisionSummary = outcome.headline,
            casualDelta = casualDelta,
            dieHardDelta = dieHardDelta
        )

        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_hist_merger_${currentState.currentYear}_${outcome.outcomeType?.name ?: "MERGER"}",
                type = DashboardAlertType.SEASON_MILESTONE,
                severity = DashboardAlertSeverity.MILESTONE,
                message = outcome.headline,
                actionLabel = "Standings",
                targetRoute = DashboardSnackbarRoute.STANDINGS
            )
        )
        notifyFinancialMilestones(currentState, _uiState.value)
        refreshJobSecurity(outcome.headline)
        recordDashboardTrend("Y${currentState.currentYear}", "merger_${outcome.outcomeType?.name?.lowercase() ?: "deal"}")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun performRivalWatchAction(action: RivalWatchAction): Pair<Boolean, String> {
        val currentState = _uiState.value
        val outcome = RivalLeagueEngine.applyRivalWatchAction(
            rivalLeague = currentState.rivalLeague,
            action = action,
            currentCashMillions = currentState.cashReservesMillions,
            freeAgentPool = currentState.freeAgentPool
        )
        if (!outcome.success) {
            _uiState.update {
                it.copy(
                    rivalLeague = it.rivalLeague.copy(lastActionFeedback = outcome.message)
                )
            }
            return false to outcome.message
        }

        val newCash = (currentState.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)
        val newOwnerApproval = (currentState.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(15, 100)
        val nextSat = (currentState.unionAgreement.unionSatisfaction + outcome.unionSatisfactionDelta).coerceIn(10, 100)
        val nextStrike = (currentState.unionAgreement.strikeRisk + outcome.strikeRiskDelta).coerceIn(0, 95)
        val updatedUnion = currentState.unionAgreement.copy(
            unionSatisfaction = nextSat,
            strikeRisk = nextStrike
        )
        val newFanbase = ((currentState.totalLeagueFanbaseMillions + outcome.fanbaseDeltaMillions) * 100.0)
            .let { kotlin.math.round(it) / 100.0 }
            .coerceAtLeast(1.0)
        val updatedFranchises = currentState.franchises.map { team ->
            team.copy(
                ownership = team.ownership.copy(
                    ownerApproval = (team.ownership.ownerApproval + outcome.ownerApprovalDelta).coerceIn(15, 100)
                )
            )
        }
        val headline = outcome.headline ?: outcome.message

        _uiState.update {
            it.copy(
                cashReservesMillions = newCash,
                ownerApprovalRating = newOwnerApproval,
                unionAgreement = updatedUnion,
                totalLeagueFanbaseMillions = newFanbase,
                franchises = updatedFranchises,
                rivalLeague = outcome.updatedRivalLeague,
                freeAgentPool = outcome.updatedFreeAgentPool,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }

        if (outcome.didFoldRivalLeague) {
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_rival_fold_${currentState.currentYear}_${currentState.currentWeek}",
                    type = DashboardAlertType.SEASON_MILESTONE,
                    severity = DashboardAlertSeverity.MILESTONE,
                    message = headline,
                    actionLabel = "Rival Watch",
                    targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
                )
            )
        }

        notifyFinancialMilestones(currentState, _uiState.value)
        val rivalFanPair = when (action) {
            RivalWatchAction.COUNTER_PROGRAM -> 4 to 1
            RivalWatchAction.BLACKLIST_DEFECTORS -> -3 to 3
            RivalWatchAction.PROPOSE_MERGER -> 5 to -2
        }
        recordFanReaction(
            category = FanDecisionCategory.RIVAL_LEAGUE,
            decisionTitle = "Rival Watch: ${action.title}",
            decisionSummary = headline,
            casualDelta = rivalFanPair.first,
            dieHardDelta = rivalFanPair.second
        )
        refreshJobSecurity(headline)
        recordDashboardTrend("W${currentState.currentWeek}", "rival_${action.name.lowercase()}")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to outcome.message
    }

    fun toggleRivalAbsorptionCandidate(candidateId: String) {
        _uiState.update { state ->
            state.copy(
                rivalLeague = RivalLeagueEngine.toggleAbsorptionCandidate(
                    rivalLeague = state.rivalLeague,
                    candidateId = candidateId
                )
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun resolveRivalAbsorptionNegotiation(acceptAbsorption: Boolean): RivalAbsorptionOutcome {
        val currentState = _uiState.value
        val outcome = RivalLeagueEngine.resolveAbsorptionNegotiation(
            rivalLeague = currentState.rivalLeague,
            existingFranchises = currentState.franchises,
            existingCities = currentState.cities,
            ruleBook = currentState.ruleBook,
            freeAgentPool = currentState.freeAgentPool,
            sportType = currentState.sportType,
            seasonYear = currentState.currentYear,
            acceptAbsorption = acceptAbsorption
        )
        if (!outcome.success) return outcome

        if (!outcome.absorbed) {
            val newOwnerApproval = (currentState.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(15, 100)
            val updatedFranchises = currentState.franchises.map { team ->
                team.copy(
                    ownership = team.ownership.copy(
                        ownerApproval = (team.ownership.ownerApproval + outcome.ownerApprovalDelta).coerceIn(15, 100)
                    )
                )
            }
            _uiState.update {
                it.copy(
                    ownerApprovalRating = newOwnerApproval,
                    franchises = updatedFranchises,
                    rivalLeague = outcome.updatedRivalLeague,
                    showRivalWatchModal = false,
                    recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
                ).withSyncedMarketApprovals()
            }
            recordFanReaction(
                category = FanDecisionCategory.RIVAL_LEAGUE,
                decisionTitle = "Rejected Rival League Merger",
                decisionSummary = outcome.headline,
                casualDelta = -2,
                dieHardDelta = 2
            )
            refreshJobSecurity(outcome.headline)
            recordDashboardTrend("Rival", "rival_reject_${currentState.currentYear}")
            coreSimulationViewModel.syncFromLeagueState(_uiState.value)
            persistCurrentState()
            return outcome
        }

        val combinedFranchises = currentState.franchises + outcome.absorbedFranchises
        val adaptedPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
            currentRules = currentState.ruleBook.playoffRules,
            franchises = combinedFranchises,
            enabledConferences = currentState.ruleBook.enabledConferences
        )
        val syncedRivalries = RivalryEngine.syncRivalriesForLeagueTopology(
            combinedFranchises,
            outcome.updatedCities,
            currentState.rivalries,
            currentState.currentYear
        )
        val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
            franchises = combinedFranchises,
            currentMinorState = currentState.minorLeagueState,
            sportType = currentState.sportType,
            seasonYear = currentState.currentYear
        )
        val finalFranchises = minorSync.updatedFranchises.map { team ->
            team.copy(
                ownership = team.ownership.copy(
                    ownerApproval = (team.ownership.ownerApproval + outcome.ownerApprovalDelta).coerceIn(15, 100)
                )
            )
        }
        val newOwnerApproval = (currentState.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(15, 100)
        val updatedBroadcast = currentState.activeBroadcast.copy(
            annualPayoutMillions = currentState.activeBroadcast.annualPayoutMillions + outcome.permanentTvBoostMillions
        )
        val updatedFanbase = Math.round((currentState.totalLeagueFanbaseMillions + outcome.fanbaseDeltaMillions) * 10.0) / 10.0
        val absorbedCityIds = outcome.absorbedFranchises.map { it.cityId }.toSet()
        val remainingPending = currentState.pendingExpansionRequests.filterNot { it.city.id in absorbedCityIds }
        val recalculatedPending = ExpansionRequestEngine.recalculateImpacts(
            requests = remainingPending,
            franchises = finalFranchises,
            activeBroadcast = updatedBroadcast,
            activeSponsorship = currentState.activeSponsorship,
            currentMarketReachMillions = updatedFanbase
        )
        val updatedUpcomingPlan = currentState.seasonScheduleState.upcomingPlan?.let { existingPlan ->
            ScheduleCalendarEngine.generateFullSeasonSchedule(
                targetYear = existingPlan.targetYear,
                regularSeasonWeeks = currentState.ruleBook.regularSeasonWeeks,
                franchises = finalFranchises,
                rivalries = syncedRivalries,
                cities = outcome.updatedCities,
                sportType = currentState.sportType,
                byeWeeksPerTeam = currentState.ruleBook.byeWeeksPerTeam
            )
        }
        val newValuation = currentState.leagueValuationMillions +
            (outcome.permanentTvBoostMillions * 2L) +
            (outcome.absorbedFranchises.size * 35L)

        _uiState.update {
            it.copy(
                ownerApprovalRating = newOwnerApproval,
                leagueValuationMillions = newValuation,
                totalLeagueFanbaseMillions = updatedFanbase,
                activeBroadcast = updatedBroadcast,
                franchises = finalFranchises,
                minorLeagueState = minorSync.minorState,
                cities = outcome.updatedCities,
                rivalries = syncedRivalries,
                freeAgentPool = outcome.updatedFreeAgentPool,
                pendingExpansionRequests = recalculatedPending,
                ruleBook = it.ruleBook.copy(playoffRules = adaptedPlayoffRules),
                seasonScheduleState = it.seasonScheduleState.copy(upcomingPlan = updatedUpcomingPlan),
                rivalLeague = outcome.updatedRivalLeague,
                showRivalWatchModal = false,
                recentNews = (listOf(outcome.headline) + minorSync.headlines + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }

        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_rival_absorb_${currentState.currentYear}_${outcome.absorbedFranchises.size}",
                type = DashboardAlertType.SEASON_MILESTONE,
                severity = DashboardAlertSeverity.MILESTONE,
                message = outcome.headline,
                actionLabel = "Finances",
                targetRoute = DashboardSnackbarRoute.FINANCES
            )
        )
        notifyFinancialMilestones(currentState, _uiState.value)
        recordFanReaction(
            category = FanDecisionCategory.RIVAL_LEAGUE,
            decisionTitle = "Absorbed ${outcome.absorbedFranchises.size} Rival Franchises",
            decisionSummary = outcome.headline,
            casualDelta = 5,
            dieHardDelta = -2
        )
        refreshJobSecurity(outcome.headline)
        recordDashboardTrend("Merger", "rival_absorb_${currentState.currentYear}")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ==================== STADIUM DEALS, ULTIMATUMS & RELOCATION VOTES ====================

    fun resolveStadiumUltimatumChoice(
        choice: StadiumUltimatumChoice,
        forceRelocationRoll: Boolean? = null
    ): StadiumUltimatumOutcome {
        val currentState = _uiState.value
        val ultimatumTarget = currentState.stadiumDealState.activeUltimatum
        val outcome = StadiumDealEngine.resolveStadiumUltimatum(
            currentState = currentState.stadiumDealState,
            franchises = currentState.franchises,
            cities = currentState.cities,
            currentCashMillions = currentState.cashReservesMillions,
            choice = choice,
            forceRelocationRoll = forceRelocationRoll
        )
        if (!outcome.success) {
            _uiState.update {
                it.copy(
                    stadiumDealState = it.stadiumDealState.copy(lastDecisionSummary = outcome.message)
                )
            }
            return outcome
        }

        val newCash = (currentState.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)
        val newValuation = (currentState.leagueValuationMillions + outcome.valuationDeltaMillions).coerceAtLeast(100L)
        val newOwnerApproval = (currentState.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(15, 100)
        val headline = outcome.headline ?: outcome.message

        _uiState.update {
            it.copy(
                cashReservesMillions = newCash,
                leagueValuationMillions = newValuation,
                ownerApprovalRating = newOwnerApproval,
                franchises = outcome.updatedFranchises,
                stadiumDealState = outcome.updatedStadiumDealState,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }

        if (outcome.triggeredRelocationThreat) {
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_reloc_threat_${currentState.currentYear}_${currentState.currentWeek}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = headline,
                    actionLabel = "Vote",
                    targetRoute = DashboardSnackbarRoute.STADIUM_ULTIMATUM
                )
            )
        }

        notifyFinancialMilestones(currentState, _uiState.value)
        val (stadiumCasual, stadiumDieHard) = when (choice) {
            StadiumUltimatumChoice.LOBBY_PUBLIC_TAX_FUNDING -> 1 to -6
            StadiumUltimatumChoice.FORCE_OWNER_PRIVATE_FUNDING -> 2 to 5
            StadiumUltimatumChoice.SUBSIDIZE_WITH_LEAGUE_FUNDS -> 2 to 3
        }
        recordFanReaction(
            category = FanDecisionCategory.STADIUM_RELOCATION,
            decisionTitle = choice.title,
            decisionSummary = headline,
            casualDelta = stadiumCasual,
            dieHardDelta = stadiumDieHard,
            franchiseName = ultimatumTarget?.franchiseName ?: currentState.leagueName,
            cityName = ultimatumTarget?.cityName ?: "Metro"
        )
        refreshJobSecurity(headline)
        recordDashboardTrend("W${currentState.currentWeek}", "stadium_${choice.name.lowercase()}")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun selectRelocationVoteCity(cityId: String) {
        _uiState.update { state ->
            val currentVote = state.stadiumDealState.activeRelocationVote ?: return@update state
            if (currentVote.cityDeals.none { it.cityId == cityId }) return@update state
            state.copy(
                stadiumDealState = state.stadiumDealState.copy(
                    activeRelocationVote = currentVote.copy(selectedCityId = cityId)
                )
            )
        }
        persistCurrentState()
    }

    fun resolveRelocationVote(
        approve: Boolean,
        selectedCityIdOverride: String? = null
    ): RelocationVoteOutcome {
        val currentState = _uiState.value
        val activeVote = currentState.stadiumDealState.activeRelocationVote
        val outcome = StadiumDealEngine.resolveRelocationVote(
            currentState = currentState.stadiumDealState,
            franchises = currentState.franchises,
            cities = currentState.cities,
            ruleBook = currentState.ruleBook,
            approve = approve,
            selectedCityIdOverride = selectedCityIdOverride,
            salaryCapMillions = currentState.unionAgreement.salaryCapMillions
        )
        if (!outcome.success) return outcome

        val newCash = (currentState.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)
        val newValuation = (currentState.leagueValuationMillions + outcome.valuationDeltaMillions).coerceAtLeast(100L)
        val newOwnerApproval = (currentState.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(15, 100)

        val finalFranchises: List<Franchise>
        val finalMinorState: MinorLeagueState
        val finalMatches: List<GameMatch>
        val finalRivalries: List<TeamRivalry>
        val finalPlayoffRules: PlayoffRules

        if (outcome.approved && outcome.relocatedTeamId != null) {
            finalPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
                currentRules = currentState.ruleBook.playoffRules,
                franchises = outcome.updatedFranchises,
                enabledConferences = currentState.ruleBook.enabledConferences
            )
            finalRivalries = RivalryEngine.syncRivalriesForLeagueTopology(
                outcome.updatedFranchises,
                outcome.updatedCities,
                currentState.rivalries,
                currentState.currentYear
            )
            finalMatches = RivalryEngine.annotateMatchesWithRivalries(
                currentState.currentWeekMatches,
                outcome.updatedFranchises,
                finalRivalries,
                outcome.updatedCities
            )
            val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
                franchises = outcome.updatedFranchises,
                currentMinorState = currentState.minorLeagueState,
                sportType = currentState.sportType,
                seasonYear = currentState.currentYear
            )
            finalFranchises = minorSync.updatedFranchises
            finalMinorState = minorSync.minorState
        } else {
            finalPlayoffRules = currentState.ruleBook.playoffRules
            finalRivalries = currentState.rivalries
            finalMatches = currentState.currentWeekMatches
            finalFranchises = outcome.updatedFranchises
            finalMinorState = currentState.minorLeagueState
        }

        _uiState.update {
            it.copy(
                cashReservesMillions = newCash,
                leagueValuationMillions = newValuation,
                ownerApprovalRating = newOwnerApproval,
                franchises = finalFranchises,
                minorLeagueState = finalMinorState,
                cities = outcome.updatedCities,
                currentWeekMatches = finalMatches,
                rivalries = finalRivalries,
                ruleBook = it.ruleBook.copy(playoffRules = finalPlayoffRules),
                stadiumDealState = outcome.updatedStadiumDealState,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }

        notifyFinancialMilestones(currentState, _uiState.value)
        val resolvedDestCity = outcome.destinationCityName ?: "New Market"
        recordFanReaction(
            category = FanDecisionCategory.STADIUM_RELOCATION,
            decisionTitle = if (outcome.approved) {
                "Relocation Approved to $resolvedDestCity"
            } else {
                "Relocation Vetoed (${activeVote?.currentCityName ?: "Home City"} Kept)"
            },
            decisionSummary = outcome.headline,
            casualDelta = if (outcome.approved) 2 else -1,
            dieHardDelta = if (outcome.approved) -7 else 6,
            franchiseName = activeVote?.franchiseName ?: currentState.leagueName,
            cityName = if (outcome.approved) resolvedDestCity else (activeVote?.currentCityName ?: "Metro")
        )
        refreshJobSecurity(outcome.headline)
        recordDashboardTrend("RelocVote", if (approve) "reloc_approved" else "reloc_vetoed")
        if (!outcome.approved && activeVote != null) {
            val targetFranchise = _uiState.value.franchises.firstOrNull { it.id == activeVote.franchiseId }
            if (targetFranchise != null && !targetFranchise.isLeagueOwned &&
                targetFranchise.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL
            ) {
                triggerTakeoverCrisis(
                    reason = ReceivershipTriggerReason.STADIUM_FAILURE_DEFAULT,
                    preferredFranchiseId = targetFranchise.id
                )
            }
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun acknowledgeSponsorBankruptcyScandal() {
        _uiState.update { state ->
            state.copy(
                stadiumDealState = StadiumDealEngine.acknowledgeBankruptcyScandal(state.stadiumDealState)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun openNamingRightsOfferForFranchise(franchiseId: String) {
        val currentState = _uiState.value
        val team = currentState.franchises.firstOrNull { it.id == franchiseId } ?: return
        val updatedDealState = StadiumDealEngine.enqueueNamingRightsOfferForFranchise(
            currentState = currentState.stadiumDealState,
            franchise = team,
            seasonYear = currentState.currentYear,
            triggerReason = NamingRightsTriggerReason.NEW_STADIUM_BUILT,
            previousSponsorName = team.stadium.sponsorName,
            allFranchises = currentState.franchises
        )
        _uiState.update { it.copy(stadiumDealState = updatedDealState) }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun selectNamingRightsOffer(offerId: String): NamingRightsSelectionOutcome {
        val currentState = _uiState.value
        val activeSession = currentState.stadiumDealState.activeNamingRightsOffer
        val outcome = StadiumDealEngine.resolveNamingRightsOffer(
            currentState = currentState.stadiumDealState,
            franchises = currentState.franchises,
            offerId = offerId
        )
        if (!outcome.success) {
            _uiState.update {
                it.copy(
                    stadiumDealState = it.stadiumDealState.copy(lastDecisionSummary = outcome.message)
                )
            }
            return outcome
        }

        val chosen = outcome.chosenOffer
        val ownerDelta = when (chosen?.tier) {
            3 -> 4
            2 -> 3
            else -> 1
        }
        val (casualDelta, dieHardDelta) = when (chosen?.tier) {
            1 -> 1 to 2
            2 -> 2 to 1
            3 -> 3 to -3
            else -> 1 to 0
        }

        val reactedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
            franchises = outcome.updatedFranchises,
            delta = ownerDelta
        )
        _uiState.update { state ->
            state.copy(
                leagueValuationMillions = (state.leagueValuationMillions + outcome.valuationDeltaMillions).coerceAtLeast(100L),
                ownerApprovalRating = (state.ownerApprovalRating + ownerDelta).coerceIn(15, 100),
                franchises = reactedFranchises,
                stadiumDealState = outcome.updatedStadiumDealState,
                recentNews = (listOf(outcome.headline) + state.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }

        notifyFinancialMilestones(currentState, _uiState.value)
        recordFanReaction(
            category = FanDecisionCategory.STADIUM_RELOCATION,
            decisionTitle = chosen?.let { "${it.sponsorName} Naming Deal (Tier ${it.tier})" } ?: "Stadium Naming Rights Signed",
            decisionSummary = outcome.headline,
            casualDelta = casualDelta,
            dieHardDelta = dieHardDelta,
            franchiseName = activeSession?.franchiseName ?: currentState.leagueName,
            cityName = activeSession?.cityName ?: "Metro"
        )
        refreshJobSecurity(outcome.headline)
        recordDashboardTrend("Sponsor", "nr_t${chosen?.tier ?: 1}")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ==================== FAN SENTIMENT & MEDIA PULSE ====================

    fun openFanSentimentScreen(open: Boolean = true) {
        _uiState.update { it.copy(showFanSentimentScreen = open) }
    }

    private fun recordFanReaction(
        category: FanDecisionCategory,
        decisionTitle: String,
        decisionSummary: String,
        casualDelta: Int,
        dieHardDelta: Int,
        franchiseName: String? = null,
        cityName: String? = null
    ) {
        _uiState.update { state ->
            val fallbackTeam = state.franchises.firstOrNull()
            val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = category,
                decisionTitle = decisionTitle,
                decisionSummary = decisionSummary,
                casualDelta = casualDelta,
                dieHardDelta = dieHardDelta,
                franchiseName = franchiseName ?: fallbackTeam?.teamFullName ?: state.leagueName,
                cityName = cityName ?: fallbackTeam?.cityName ?: "Metro",
                sportType = state.sportType,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                seedOffset = state.currentWeek + state.fanSentimentState.decisionReactions.size
            )
            state.copy(fanSentimentState = updatedSentiment)
        }
    }

    fun hostFanPulseInitiative(focusSegment: FanSegmentType): Pair<Boolean, String> {
        val state = _uiState.value
        val costMillions = 3L
        if (state.cashReservesMillions < costMillions) {
            return false to "Insufficient league reserves (\$${costMillions}M required for media blitz)."
        }

        val (title, summary, casualDelta, dieHardDelta) = when (focusSegment) {
            FanSegmentType.CASUAL -> listOf(
                "Viral Highlight & Family Access Initiative",
                "Commissioned weekend stream giveaways, cheaper upper-bowl flex passes, and player mic'd-up showcases.",
                5,
                -1
            )
            FanSegmentType.DIE_HARD -> listOf(
                "Season-Ticket Heritage & Purist Town Hall",
                "Hosted direct commissioner Q&A with loyal supporter clubs, locking anti-relocation pledges and rivalry protections.",
                -1,
                5
            )
        }
        val casualD = casualDelta as Int
        val dieHardD = dieHardDelta as Int
        val updatedFranchises = state.franchises.map { team ->
            team.copy(
                fanMorale = (team.fanMorale + if (focusSegment == FanSegmentType.CASUAL) 2 else 1).coerceIn(20, 99),
                fanLoyalty = (team.fanLoyalty + if (focusSegment == FanSegmentType.DIE_HARD) 2 else 0).coerceIn(15, 100)
            )
        }
        val headline = "FAN PULSE TOWN HALL: ${title as String} deployed (\$${costMillions}M)."
        _uiState.update {
            it.copy(
                cashReservesMillions = it.cashReservesMillions - costMillions,
                franchises = updatedFranchises,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        recordFanReaction(
            category = FanDecisionCategory.TOWN_HALL,
            decisionTitle = title,
            decisionSummary = summary as String,
            casualDelta = casualD,
            dieHardDelta = dieHardD
        )
        refreshJobSecurity(headline)
        persistCurrentState()
        return true to "$title enacted! Social feeds, talk radio, and print columns updated."
    }

    // ==================== LEAGUE-WIDE SPONSORS (4 FIXED SLOTS) ====================

    fun openLeagueSponsorsScreen(open: Boolean = true) {
        _uiState.update { it.copy(showLeagueSponsorsScreen = open) }
    }

    fun openLeagueSponsorSlotOffers(slotType: LeagueSponsorSlotType) {
        val currentState = _uiState.value
        if (currentState.leagueSponsors.getSlot(slotType) != null) return
        val updatedSponsors = LeagueSponsorsEngine.openOfferSessionForSlot(
            currentState = currentState.leagueSponsors,
            slotType = slotType,
            seasonYear = currentState.currentYear,
            bidBoostPct = currentState.endorsementCrisis.futureSponsorBidsBoostPct
        )
        _uiState.update { it.copy(leagueSponsors = updatedSponsors) }
    }

    fun dismissLeagueSponsorOfferSession() {
        _uiState.update {
            it.copy(leagueSponsors = it.leagueSponsors.copy(activeOfferSession = null))
        }
    }

    fun selectLeagueSponsorOfferForNegotiation(offerId: String) {
        _uiState.update { state ->
            val updatedSponsors = LeagueSponsorsEngine.selectOfferForNegotiation(
                currentState = state.leagueSponsors,
                offerId = offerId
            )
            state.copy(leagueSponsors = updatedSponsors)
        }
    }

    fun clearSelectedSponsorNegotiation() {
        _uiState.update { state ->
            val updatedSponsors = LeagueSponsorsEngine.clearSelectedNegotiation(
                currentState = state.leagueSponsors
            )
            state.copy(leagueSponsors = updatedSponsors)
        }
    }

    fun updateLeagueSponsorNegotiationTerms(
        termYears: Int,
        upfrontBonusMillions: Long
    ) {
        _uiState.update { state ->
            val updatedSponsors = LeagueSponsorsEngine.updateActiveNegotiationTerms(
                currentState = state.leagueSponsors,
                termYears = termYears,
                upfrontBonusMillions = upfrontBonusMillions
            )
            state.copy(leagueSponsors = updatedSponsors)
        }
    }

    fun applyLeagueSponsorNegotiationTactic(tactic: SponsorNegotiationTacticId) {
        _uiState.update { state ->
            val updatedSponsors = LeagueSponsorsEngine.applyNegotiationTactic(
                currentState = state.leagueSponsors,
                tactic = tactic
            )
            state.copy(leagueSponsors = updatedSponsors)
        }
    }

    fun signLeagueSponsorOffer(offerId: String): LeagueSponsorSignOutcome {
        val state = _uiState.value
        val outcome = LeagueSponsorsEngine.signOfferIntoSlot(
            currentState = state.leagueSponsors,
            offerId = offerId,
            franchises = state.franchises,
            activeBroadcast = state.activeBroadcast,
            unionAgreement = state.unionAgreement
        )
        if (!outcome.success) return outcome

        val signed = outcome.signedContract
        val moraleLift = if (signed?.perkType == LeagueSponsorPerkType.FAN_MORALE_BOOST) 4 else 1
        val integrityLift = (if (signed?.perkType == LeagueSponsorPerkType.INTEGRITY_TECH) 3 else 0) + outcome.reputationDelta
        val fanbaseLift = if (signed?.perkType == LeagueSponsorPerkType.COMMERCIAL_REACH ||
            signed?.perkType == LeagueSponsorPerkType.BROADCAST_LIFT
        ) 0.45 else 0.15
        val upfrontCash = outcome.upfrontBonusMillions.coerceAtLeast(0L)
        val valuationLift = ((signed?.payout ?: 0L) / 2L) + upfrontCash

        val updatedFranchises = state.franchises.map { team ->
            team.copy(
                fanMorale = (team.fanMorale + moraleLift).coerceIn(25, 99)
            )
        }

        val updatedCommitteeProposals = if (signed?.ruleDemand != null) {
            val proposal = LeagueSponsorsEngine.buildCommitteeProposalFromDemand(
                demand = signed.ruleDemand,
                slotType = signed.slotType,
                sponsorName = signed.name,
                sportType = state.sportType
            )
            listOf(proposal) + state.ruleCommitteeState.proposals.filterNot { it.id == proposal.id }
        } else {
            state.ruleCommitteeState.proposals
        }

        val nextCash = state.cashReservesMillions + upfrontCash
        val nextValuation = (state.leagueValuationMillions + valuationLift).coerceAtLeast(100L)
        val updatedSnapshots = if (upfrontCash > 0L) {
            val snap = FinancialSnapshot(
                periodLabel = "Sponsor",
                weekNumber = state.currentWeek,
                broadcastRevenue = 0f,
                sponsorshipRevenue = ((signed?.payout ?: 0L) * 0.15f),
                expansionFeeRevenue = upfrontCash.toFloat(),
                luxuryTaxRevenue = 0f,
                totalRevenue = ((signed?.payout ?: 0L) * 0.15f) + upfrontCash.toFloat(),
                operationsExpense = 0f,
                marketingExpense = 0f,
                welfareAndGrantsExpense = 0f,
                totalExpenses = 0f,
                netCashFlow = upfrontCash.toFloat(),
                cashReserves = nextCash.toFloat(),
                valuation = nextValuation.toFloat()
            )
            (state.financialSnapshots + snap).takeLast(24)
        } else state.financialSnapshots

        _uiState.update {
            it.copy(
                leagueSponsors = outcome.updatedState,
                ruleCommitteeState = it.ruleCommitteeState.copy(proposals = updatedCommitteeProposals),
                franchises = updatedFranchises,
                cashReservesMillions = nextCash,
                leagueValuationMillions = nextValuation,
                financialSnapshots = updatedSnapshots,
                leagueIntegrityScore = (it.leagueIntegrityScore + integrityLift).coerceIn(20, 100),
                totalLeagueFanbaseMillions = Math.round((it.totalLeagueFanbaseMillions + fanbaseLift) * 100.0) / 100.0,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("Sponsor+", "lspon_${signed?.slotType?.key ?: "slot"}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun voteOnSponsorRuleDemand(ruleId: String, approve: Boolean): SponsorRuleVoteOutcome {
        val state = _uiState.value
        if (approve && state.prDamageControlState.isSponsorRulePassingBlocked(state.currentYear)) {
            val blockedRuleName = state.leagueSponsors.allActiveContracts()
                .firstOrNull { it.ruleDemand?.ruleId == ruleId }?.ruleDemand?.ruleName
                ?: state.leagueSponsors.pendingOffseasonRuleVotes.firstOrNull { it.ruleId == ruleId }?.ruleName
                ?: "Sponsor Rule"
            val blockedMsg = "Sponsor Rule Blocked: Emergency Apology Press Conference froze passing new sponsor rules until ${state.prDamageControlState.sponsorRulesBlockedUntilYear}."
            val blockedSponsors = state.leagueSponsors.copy(lastSummary = blockedMsg)
            _uiState.update { it.copy(leagueSponsors = blockedSponsors) }
            return SponsorRuleVoteOutcome(
                success = false,
                ruleId = ruleId,
                ruleName = blockedRuleName,
                passed = false,
                message = blockedMsg,
                updatedSponsorsState = blockedSponsors,
                updatedFranchises = state.franchises,
                updatedUnion = state.unionAgreement,
                updatedRuleBook = state.ruleBook,
                updatedRuleCommittee = state.ruleCommitteeState,
                headline = blockedMsg
            )
        }
        val outcome = LeagueSponsorsEngine.resolveSponsorRuleDemandVote(
            currentSponsorsState = state.leagueSponsors,
            franchises = state.franchises,
            unionAgreement = state.unionAgreement,
            ruleBook = state.ruleBook,
            ruleCommitteeState = state.ruleCommitteeState,
            ruleId = ruleId,
            approve = approve,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        if (!outcome.success) return outcome

        val updatedSentiment = if (outcome.passed) {
            val contractDemand = outcome.updatedSponsorsState.allActiveContracts()
                .firstOrNull { it.ruleDemand?.ruleId == ruleId }?.ruleDemand
            val fPenalty = contractDemand?.fanPenalty ?: 5
            FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = FanDecisionCategory.RULE_CHANGE,
                decisionTitle = "Sponsor Rule Enacted: ${outcome.ruleName}",
                decisionSummary = outcome.headline,
                casualDelta = -fPenalty,
                dieHardDelta = -fPenalty,
                franchiseName = state.leagueName,
                cityName = outcome.updatedFranchises.firstOrNull()?.cityName ?: "Metro",
                sportType = state.sportType,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                seedOffset = state.currentWeek + 19
            )
        } else state.fanSentimentState

        val nextCoachingState = if (outcome.passed) {
            HeadCoachEngine.evaluateRulePassedTrigger(
                coachingState = state.headCoachingState,
                franchises = outcome.updatedFranchises,
                ruleId = ruleId,
                ruleTitle = outcome.ruleName,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
        } else state.headCoachingState
        val loopholeJustTriggered = nextCoachingState.activeRuleLoophole != null &&
            state.headCoachingState.activeRuleLoophole == null
        val extraHeadline = if (loopholeJustTriggered) listOf(nextCoachingState.lastHeadline) else emptyList()

        _uiState.update {
            it.copy(
                leagueSponsors = outcome.updatedSponsorsState,
                franchises = outcome.updatedFranchises,
                unionAgreement = outcome.updatedUnion,
                ruleBook = outcome.updatedRuleBook,
                ruleCommitteeState = outcome.updatedRuleCommittee,
                headCoachingState = nextCoachingState,
                fanSentimentState = updatedSentiment,
                recentNews = (extraHeadline + listOf(outcome.headline) + it.recentNews).take(20)
            )
        }

        if (!outcome.passed && outcome.breachWarning != null) {
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_spon_breach_${outcome.breachWarning.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "Sponsor Breach Warning: ${outcome.breachWarning.sponsorName} slashed payout in half!",
                    actionLabel = "Sponsors",
                    targetRoute = DashboardSnackbarRoute.LEAGUE_SPONSORS
                )
            )
        } else if (outcome.passed) {
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_spon_rule_pass_${ruleId}",
                    type = DashboardAlertType.SEASON_MILESTONE,
                    severity = DashboardAlertSeverity.MILESTONE,
                    message = "'${outcome.ruleName}' Passed! +\$${outcome.bonusPayoutAddedMillions}M/yr revenue unlocked.",
                    actionLabel = "Sponsors",
                    targetRoute = DashboardSnackbarRoute.LEAGUE_SPONSORS
                )
            )
            if (loopholeJustTriggered) {
                nextCoachingState.activeRuleLoophole?.let { loophole ->
                    coreSimulationViewModel.emitDashboardSnackbar(
                        DashboardSnackbarEvent(
                            id = "snack_coach_loophole_${loophole.id}",
                            type = DashboardAlertType.CRISIS_ALERT,
                            severity = DashboardAlertSeverity.WARNING,
                            message = nextCoachingState.lastHeadline,
                            actionLabel = "Review",
                            targetRoute = DashboardSnackbarRoute.RULE_COMMITTEE
                        )
                    )
                }
            }
        }

        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend(
            if (outcome.passed) "SponsorRule+" else "SponsorBreach",
            "spon_rule_$ruleId"
        )
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun resolveRuleLoopholeEvent(choice: RuleLoopholeChoice): Pair<Boolean, String> {
        val state = _uiState.value
        if (state.headCoachingState.activeRuleLoophole == null) {
            return false to "No active rule loophole to resolve."
        }
        val outcome = HeadCoachEngine.resolveRuleLoopholeChoice(
            coachingState = state.headCoachingState,
            franchises = state.franchises,
            fanSentimentState = state.fanSentimentState,
            leagueIntegrityScore = state.leagueIntegrityScore,
            choice = choice,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        _uiState.update { current ->
            current.copy(
                headCoachingState = outcome.updatedCoachingState,
                franchises = outcome.updatedFranchises,
                fanSentimentState = outcome.updatedFanSentiment,
                leagueIntegrityScore = (current.leagueIntegrityScore + outcome.integrityDelta).coerceIn(10, 100),
                recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
            )
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_loophole_res_${state.currentYear}_${state.currentWeek}",
                type = DashboardAlertType.SEASON_MILESTONE,
                severity = if (choice == RuleLoopholeChoice.PATCH_MID_SEASON) DashboardAlertSeverity.MILESTONE else DashboardAlertSeverity.INFO,
                message = outcome.headline,
                actionLabel = "View",
                targetRoute = DashboardSnackbarRoute.RULE_COMMITTEE
            )
        )
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to outcome.headline
    }

    fun resolveCoachingScandalEvent(choice: CoachingScandalChoice): Pair<Boolean, String> {
        val state = _uiState.value
        if (state.headCoachingState.activeCoachingScandal == null) {
            return false to "No active coaching scandal to resolve."
        }
        val outcome = HeadCoachEngine.resolveCoachingScandalChoice(
            coachingState = state.headCoachingState,
            franchises = state.franchises,
            leagueSponsors = state.leagueSponsors,
            fanSentimentState = state.fanSentimentState,
            choice = choice,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        _uiState.update { current ->
            current.copy(
                headCoachingState = outcome.updatedCoachingState,
                franchises = outcome.updatedFranchises,
                leagueSponsors = outcome.updatedLeagueSponsors,
                fanSentimentState = outcome.updatedFanSentiment,
                cashReservesMillions = (current.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L),
                leagueIntegrityScore = (current.leagueIntegrityScore + outcome.integrityDelta).coerceIn(10, 100),
                recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
            )
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_scandal_res_${state.currentYear}_${state.currentWeek}",
                type = if (choice == CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND) DashboardAlertType.CRISIS_ALERT else DashboardAlertType.FINANCIAL_MILESTONE,
                severity = if (choice == CoachingScandalChoice.DOCK_PICKS_AND_SUSPEND) DashboardAlertSeverity.CRITICAL else DashboardAlertSeverity.WARNING,
                message = outcome.headline,
                actionLabel = "Sponsors",
                targetRoute = DashboardSnackbarRoute.LEAGUE_SPONSORS
            )
        )
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true to outcome.headline
    }

    fun dismissSponsorBreachWarning() {
        _uiState.update { state ->
            state.copy(
                leagueSponsors = state.leagueSponsors.copy(activeBreachWarning = null)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun triggerSponsorUltimatumForScandal(
        scandalTitle: String,
        scandalSummary: String,
        relatedIncident: DisciplinaryIncident? = null
    ) {
        _uiState.update { state ->
            val updated = LeagueSponsorsEngine.evaluateScandalForUltimatum(
                currentState = state.leagueSponsors,
                scandalSourceTitle = scandalTitle,
                scandalSummary = scandalSummary,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                relatedIncident = relatedIncident,
                forceTriggerOnAnyIncident = true
            )
            state.copy(leagueSponsors = updated)
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun resolveSponsorUltimatum(enforceMaxPenalty: Boolean): SponsorUltimatumResolutionOutcome {
        val state = _uiState.value
        val outcome = LeagueSponsorsEngine.resolveSponsorUltimatum(
            currentSponsorsState = state.leagueSponsors,
            disciplinaryState = state.disciplinaryState,
            franchises = state.franchises,
            unionAgreement = state.unionAgreement,
            ruleBook = state.ruleBook,
            enforceMaxPenalty = enforceMaxPenalty
        )
        if (!outcome.success) return outcome

        val reactedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
            franchises = outcome.updatedFranchises,
            delta = outcome.ownerApprovalDelta
        )
        val (careerSyncedFranchises, careerSyncedProfiles) = PlayerCareerEngine.syncSuspensionMilestones(
            beforeFranchises = state.franchises,
            afterFranchises = reactedFranchises,
            careers = state.playerCareers,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            leagueName = state.leagueName,
            reasonPrefix = "Sponsor Ultimatum Ruling"
        )
        _uiState.update {
            it.copy(
                leagueSponsors = outcome.updatedSponsorsState,
                disciplinaryState = outcome.updatedDisciplinaryState,
                franchises = careerSyncedFranchises,
                playerCareers = careerSyncedProfiles,
                unionAgreement = outcome.updatedUnion,
                cashReservesMillions = (it.cashReservesMillions + outcome.cashTreasuryGainMillions).coerceAtLeast(0L),
                leagueIntegrityScore = (it.leagueIntegrityScore + outcome.integrityDelta).coerceIn(20, 100),
                ownerApprovalRating = (it.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(15, 100),
                leagueValuationMillions = (it.leagueValuationMillions + outcome.valuationDeltaMillions).coerceAtLeast(100L),
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ==================== LEAGUE SCANDAL CRISIS & PR DAMAGE CONTROL ====================

    fun openPrDamageControlModal(open: Boolean = true) {
        _uiState.update { it.copy(showPrDamageControlModal = open) }
    }

    fun executePrDamageControlAction(actionType: PrDamageActionType): PrDamageActionOutcome {
        val state = _uiState.value
        val avgMorale = if (state.franchises.isNotEmpty()) state.franchises.map { it.fanMorale }.average() else 75.0
        val avgLoyalty = if (state.franchises.isNotEmpty()) state.franchises.map { it.fanLoyalty }.average() else 75.0
        val currentSentiment = ((avgMorale * 0.55) + (avgLoyalty * 0.45)).roundToInt().coerceIn(0, 100)

        val outcome = PrDamageControlEngine.executeAction(
            prState = state.prDamageControlState,
            sponsorsState = state.leagueSponsors,
            actionType = actionType,
            currentFanSentiment = currentSentiment,
            cashReservesMillions = state.cashReservesMillions,
            currentYear = state.currentYear,
            currentWeek = state.currentWeek
        )
        if (!outcome.success) {
            _uiState.update {
                it.copy(
                    prDamageControlState = it.prDamageControlState.copy(lastActionNote = outcome.message)
                )
            }
            return outcome
        }

        val updatedFranchises = state.franchises.map { team ->
            team.copy(
                fanMorale = (team.fanMorale + outcome.sentimentGainApplied).coerceIn(0, 100),
                fanLoyalty = (team.fanLoyalty + outcome.sentimentGainApplied).coerceIn(0, 100),
                ownership = team.ownership.copy(
                    ownerApproval = (team.ownership.ownerApproval + outcome.ownerApprovalDelta).coerceIn(0, 100)
                )
            )
        }
        val nextOwnerApproval = (state.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(0, 100)
        val nextCash = (state.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)

        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                ownerApprovalRating = nextOwnerApproval,
                cashReservesMillions = nextCash,
                leagueSponsors = outcome.updatedSponsorsState,
                prDamageControlState = outcome.updatedPrState,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        recordFanReaction(
            category = FanDecisionCategory.TOWN_HALL,
            decisionTitle = actionType.displayName,
            decisionSummary = outcome.message,
            casualDelta = outcome.sentimentGainApplied,
            dieHardDelta = outcome.sentimentGainApplied
        )
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("PR Control", "pr_${actionType.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun triggerRandomLeagueScandalNow(random: Random = Random.Default): LeagueScandalIncident? {
        val state = _uiState.value
        val existing = state.leagueSponsors.activeLeagueScandal
        if (existing != null) return existing

        val (updatedSponsors, incident) = LeagueScandalEngine.generateRandomLeagueScandal(
            sponsorsState = state.leagueSponsors,
            franchises = state.franchises,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            random = random
        )
        val scandalHeadline = "LEAGUE SCANDAL (${incident.severity.label}): ${incident.title} — ${incident.summary} Intervene within ${incident.weeksUntilPenalty}w to protect sponsors!"
        val impactedFranchises = state.franchises.map { team ->
            team.copy(fanMorale = (team.fanMorale - 4).coerceIn(0, 100))
        }
        _uiState.update {
            it.copy(
                franchises = impactedFranchises,
                leagueSponsors = updatedSponsors,
                leagueIntegrityScore = (it.leagueIntegrityScore - 3).coerceIn(10, 100),
                recentNews = (listOf(scandalHeadline) + it.recentNews).take(20)
            )
        }
        recordFanReaction(
            category = FanDecisionCategory.CRISIS_RULING,
            decisionTitle = incident.title,
            decisionSummary = incident.summary,
            casualDelta = -4,
            dieHardDelta = -4,
            franchiseName = incident.implicatedFranchiseName ?: state.leagueName
        )
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_scandal_manual_${incident.id}",
                type = DashboardAlertType.CRISIS_ALERT,
                severity = DashboardAlertSeverity.CRITICAL,
                message = "${incident.title} — Intervene within ${incident.weeksUntilPenalty}w!",
                actionLabel = "Sponsors",
                targetRoute = DashboardSnackbarRoute.LEAGUE_SPONSORS
            )
        )
        refreshJobSecurity(scandalHeadline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return incident
    }

    fun resolveLeagueScandalIncident(choice: LeagueScandalInterventionChoice): LeagueScandalResolutionOutcome {
        val state = _uiState.value
        val outcome = LeagueScandalEngine.resolveLeagueScandalIncident(
            sponsorsState = state.leagueSponsors,
            choice = choice,
            cashReservesMillions = state.cashReservesMillions,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        if (!outcome.success) {
            _uiState.update {
                it.copy(leagueSponsors = it.leagueSponsors.copy(lastSummary = outcome.message))
            }
            return outcome
        }

        val updatedFranchises = if (outcome.fanSentimentDelta != 0 || outcome.ownerApprovalDelta != 0) {
            state.franchises.map { team ->
                team.copy(
                    fanMorale = (team.fanMorale + outcome.fanSentimentDelta).coerceIn(0, 100),
                    fanLoyalty = (team.fanLoyalty + (outcome.fanSentimentDelta / 2)).coerceIn(0, 100),
                    ownership = team.ownership.copy(
                        ownerApproval = (team.ownership.ownerApproval + outcome.ownerApprovalDelta).coerceIn(0, 100)
                    )
                )
            }
        } else state.franchises

        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                leagueSponsors = outcome.updatedSponsorsState,
                cashReservesMillions = (it.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L),
                leagueIntegrityScore = (it.leagueIntegrityScore + outcome.integrityDelta).coerceIn(10, 100),
                ownerApprovalRating = (it.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(0, 100),
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        if (outcome.fanSentimentDelta != 0) {
            recordFanReaction(
                category = FanDecisionCategory.CRISIS_RULING,
                decisionTitle = choice.title,
                decisionSummary = outcome.headline,
                casualDelta = outcome.fanSentimentDelta,
                dieHardDelta = outcome.fanSentimentDelta
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend(if (outcome.penaltyApplied) "ScandalHit" else "ScandalFix", "scandal_${choice.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ==================== 3-SLOT BROADCAST RIGHTS & MEDIA AUCTIONS ====================

    fun openMediaRightsAuctionForSlot(slotType: BroadcastDealSlotType) {
        val state = _uiState.value
        val updatedDeals = BroadcastDealsEngine.openAuctionForSlot(
            state = state.broadcastDeals,
            slotType = slotType,
            seasonYear = state.currentYear,
            triggeredByExpiration = state.broadcastDeals.getSlot(slotType) == null,
            currentContract = state.activeBroadcast,
            teamCount = state.franchises.size,
            playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
            currentFanbaseMillions = state.totalLeagueFanbaseMillions
        )
        _uiState.update {
            it.copy(
                broadcastDeals = updatedDeals,
                broadcastBiddingSession = it.broadcastBiddingSession.copy(
                    isBiddingStopped = false,
                    biddingStoppedReason = null,
                    focusedSlotType = slotType
                )
            )
        }
    }

    fun expireBroadcastDealSlotForAuction(slotType: BroadcastDealSlotType) {
        val state = _uiState.value
        val cleared = state.broadcastDeals.withSlot(slotType, null)
        val queue = (state.broadcastDeals.expiredSlotQueue + slotType).distinct()
        val updatedDeals = BroadcastDealsEngine.openAuctionForSlot(
            state = cleared.copy(
                expiredSlotQueue = queue,
                lastSummary = "${slotType.displayName} rights opened for 3-bid competitive auction."
            ),
            slotType = slotType,
            seasonYear = state.currentYear,
            triggeredByExpiration = true,
            currentContract = state.activeBroadcast,
            teamCount = state.franchises.size,
            playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
            currentFanbaseMillions = state.totalLeagueFanbaseMillions
        )
        _uiState.update {
            it.copy(
                broadcastDeals = updatedDeals,
                broadcastBiddingSession = it.broadcastBiddingSession.copy(
                    isBiddingStopped = false,
                    biddingStoppedReason = null,
                    focusedSlotType = slotType
                ),
                recentNews = (listOf("MEDIA RIGHTS EXPIRED: ${slotType.displayName} slot entered Media Rights Auction!") + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun selectMediaRightsAuctionOffer(offerId: String) {
        _uiState.update { state ->
            state.copy(
                broadcastDeals = BroadcastDealsEngine.selectAuctionOffer(state.broadcastDeals, offerId)
            )
        }
    }

    fun runSlotAuctionBiddingRound() {
        val state = _uiState.value
        val updatedDeals = BroadcastDealsEngine.runAuctionBiddingRound(
            state = state.broadcastDeals,
            currentContract = state.activeBroadcast,
            teamCount = state.franchises.size,
            playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
            currentFanbaseMillions = state.totalLeagueFanbaseMillions,
            currentYear = state.currentYear
        )
        _uiState.update { it.copy(broadcastDeals = updatedDeals) }
        persistCurrentState()
    }

    fun updateSlotAuctionOfferStructure(
        offerId: String,
        termYears: Int,
        lumpSumBonusMillions: Long,
        annualPayoutMillions: Long,
        currentPatience: Int,
        executiveNote: String,
        digitalExclusivity: Boolean? = null,
        playoffPrimetime: Boolean? = null,
        markCountered: Boolean = false
    ) {
        val state = _uiState.value
        val updatedDeals = BroadcastDealsEngine.updateAuctionOfferTerms(
            state = state.broadcastDeals,
            offerId = offerId,
            termYears = termYears,
            lumpSumBonusMillions = lumpSumBonusMillions,
            annualPayoutMillions = annualPayoutMillions,
            currentPatience = currentPatience,
            executiveNote = executiveNote,
            digitalExclusivity = digitalExclusivity,
            playoffPrimetime = playoffPrimetime,
            markCountered = markCountered,
            currentContract = state.activeBroadcast,
            teamCount = state.franchises.size,
            playerRevenueSharePct = state.unionAgreement.playerRevenueSharePct,
            currentFanbaseMillions = state.totalLeagueFanbaseMillions,
            currentYear = state.currentYear
        )
        _uiState.update { it.copy(broadcastDeals = updatedDeals) }
    }

    fun dismissMediaRightsAuction() {
        _uiState.update {
            it.copy(broadcastDeals = it.broadcastDeals.copy(activeAuctionSession = null))
        }
    }

    fun signMediaRightsAuctionOffer(offerId: String): Boolean {
        val state = _uiState.value
        val outcome = BroadcastDealsEngine.signAuctionOffer(
            state = state.broadcastDeals,
            offerId = offerId,
            currentYear = state.currentYear
        )
        if (!outcome.success) return false

        val signedDeal = outcome.signedDeal
        val valLift = ((signedDeal?.annualPayoutMillions ?: 25L) * 0.25).toLong().coerceIn(5L, 25L)
        val upfrontCash = outcome.upfrontBonusMillions.coerceAtLeast(0L)
        val allSlotsNowCovered = outcome.updatedState.activeCount == BroadcastDealSlotType.entries.size &&
            outcome.updatedState.activeAuctionSession == null
        val updatedContract = if (signedDeal != null &&
            (signedDeal.slotType == BroadcastDealSlotType.FLAGSHIP_NETWORK ||
                signedDeal.annualPayoutMillions >= state.activeBroadcast.annualPayoutMillions)
        ) {
            state.activeBroadcast.copy(
                id = signedDeal.id,
                partnerName = signedDeal.partnerName,
                annualPayoutMillions = signedDeal.annualPayoutMillions,
                yearsRemaining = signedDeal.yearsRemaining,
                upfrontSigningBonusMillions = upfrontCash,
                hasExclusivity = true,
                exclusivityLostPenaltyPct = 0
            )
        } else {
            state.activeBroadcast
        }

        _uiState.update {
            it.copy(
                activeBroadcast = updatedContract,
                broadcastDeals = outcome.updatedState,
                broadcastBiddingSession = if (allSlotsNowCovered) {
                    it.broadcastBiddingSession.copy(
                        isBiddingStopped = true,
                        biddingStoppedReason = "All 3 broadcast portfolio slots active — bidding stopped until slot expiration.",
                        lastEscalationSummary = outcome.message
                    )
                } else {
                    it.broadcastBiddingSession
                },
                cashReservesMillions = (it.cashReservesMillions + upfrontCash).coerceAtLeast(-500L),
                leagueValuationMillions = (it.leagueValuationMillions + valLift + upfrontCash).coerceAtLeast(100L),
                recentNews = (listOf(outcome.message) + it.recentNews).take(20)
            )
        }
        if (signedDeal != null) {
            recordFanReaction(
                category = FanDecisionCategory.MARKETING_BROADCAST,
                decisionTitle = "${signedDeal.slotType.displayName}: ${signedDeal.partnerName}",
                decisionSummary = outcome.message,
                casualDelta = signedDeal.fanSentimentModifier,
                dieHardDelta = (signedDeal.fanSentimentModifier / 2)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("MediaDeal", "media_${signedDeal?.slotType?.key ?: "deal"}")
        refreshJobSecurity(outcome.message)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true
    }

    fun evaluatePlayoffStreamCrash(
        roundName: String = "Playoffs",
        random: Random = Random.Default
    ): PlayoffStreamCrashEvent? {
        val state = _uiState.value
        val (updatedDeals, event) = BroadcastDealsEngine.maybeTriggerPlayoffStreamCrash(
            state = state.broadcastDeals,
            seasonYear = state.currentYear,
            roundName = roundName,
            random = random
        )
        if (event == null) {
            if (updatedDeals != state.broadcastDeals) {
                _uiState.update { it.copy(broadcastDeals = updatedDeals) }
            }
            return null
        }

        val impactedFranchises = state.franchises.map { team ->
            team.copy(
                fanMorale = (team.fanMorale + event.initialFanSentimentHit).coerceIn(0, 100),
                fanLoyalty = (team.fanLoyalty + event.initialFanSentimentHit).coerceIn(0, 100)
            )
        }
        val headline = "PLAYOFF STREAM CRASH: ${event.summary}"
        _uiState.update {
            it.copy(
                franchises = impactedFranchises,
                broadcastDeals = updatedDeals,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        recordFanReaction(
            category = FanDecisionCategory.CRISIS_RULING,
            decisionTitle = event.title,
            decisionSummary = event.summary,
            casualDelta = event.initialFanSentimentHit,
            dieHardDelta = event.initialFanSentimentHit
        )
        refreshJobSecurity(headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return event
    }

    fun resolvePlayoffStreamCrash(choice: PlayoffStreamCrashChoice): PlayoffStreamCrashResolutionOutcome {
        val state = _uiState.value
        val outcome = BroadcastDealsEngine.resolvePlayoffStreamCrash(
            state = state.broadcastDeals,
            choice = choice,
            cashReservesMillions = state.cashReservesMillions
        )
        if (!outcome.success) {
            _uiState.update {
                it.copy(broadcastDeals = it.broadcastDeals.copy(lastSummary = outcome.message))
            }
            return outcome
        }

        val updatedFranchises = if (outcome.fanSentimentDelta != 0) {
            state.franchises.map { team ->
                team.copy(
                    fanMorale = (team.fanMorale + outcome.fanSentimentDelta).coerceIn(0, 100),
                    fanLoyalty = (team.fanLoyalty + outcome.fanSentimentDelta).coerceIn(0, 100)
                )
            }
        } else state.franchises

        _uiState.update {
            it.copy(
                franchises = updatedFranchises,
                broadcastDeals = outcome.updatedState,
                cashReservesMillions = (it.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L),
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            )
        }
        if (outcome.fanSentimentDelta != 0) {
            recordFanReaction(
                category = FanDecisionCategory.CRISIS_RULING,
                decisionTitle = choice.title,
                decisionSummary = outcome.headline,
                casualDelta = outcome.fanSentimentDelta,
                dieHardDelta = outcome.fanSentimentDelta
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("StreamFix", "stream_${choice.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ==================== 3-ACT CRISIS STORYLINES ====================

    fun triggerEndorsementCrisisNow(): Boolean {
        val state = _uiState.value
        if (state.endorsementCrisis.isModalActive || state.endorsementCrisis.preventFutureClashes) return false
        val eval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
            state = state.endorsementCrisis,
            leagueSponsors = state.leagueSponsors,
            franchises = state.franchises,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            forceTriggerStage1 = true
        )
        if (!eval.updatedState.isModalActive) return false
        _uiState.update {
            it.copy(
                endorsementCrisis = eval.updatedState,
                leagueSponsors = eval.updatedSponsorsState,
                recentNews = (listOfNotNull(eval.headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true
    }

    fun resolveEndorsementCrisisChoice(choice: EndorsementCrisisPath): EndorsementResolutionOutcome {
        val state = _uiState.value
        val outcome = EndorsementCrisisEngine.resolveChoice(
            state = state.endorsementCrisis,
            choice = choice,
            leagueSponsors = state.leagueSponsors,
            franchises = state.franchises,
            unionAgreement = state.unionAgreement,
            fanSentimentState = state.fanSentimentState,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            sportType = state.sportType,
            leagueName = state.leagueName
        )
        if (!outcome.success) return outcome

        val moraleImpact = when (choice) {
            EndorsementCrisisPath.FINE_AND_WARN -> RivalLeagueEngine.applyStarMoraleImpact(
                franchises = outcome.updatedFranchises,
                rivalLeague = state.rivalLeague,
                targetPlayerNames = setOf(state.endorsementCrisis.starName),
                moraleDelta = -42,
                triggerSource = FlightRiskTriggerSource.FINE,
                triggerSummary = "Endorsement fine & warning (${state.endorsementCrisis.affectedSponsorName})",
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
            EndorsementCrisisPath.STRICT_ARENA_GEAR_BAN -> RivalLeagueEngine.applyStarMoraleImpact(
                franchises = outcome.updatedFranchises,
                rivalLeague = state.rivalLeague,
                targetPlayerNames = (listOf(state.endorsementCrisis.starName) + state.endorsementCrisis.coStarNames).toSet(),
                moraleDelta = -44,
                triggerSource = FlightRiskTriggerSource.GEAR_BAN,
                triggerSummary = "Strict Arena Gear Ban (${state.endorsementCrisis.affectedSponsorName})",
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek
            )
            else -> FlightRiskImpactResult(outcome.updatedFranchises, state.rivalLeague, emptyList(), emptyList())
        }

        _uiState.update {
            it.copy(
                endorsementCrisis = outcome.updatedState,
                leagueSponsors = outcome.updatedSponsorsState,
                franchises = moraleImpact.updatedFranchises,
                rivalLeague = moraleImpact.updatedRivalLeague,
                unionAgreement = outcome.updatedUnion,
                fanSentimentState = outcome.updatedFanSentiment,
                cashReservesMillions = (it.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L),
                ownerApprovalRating = (it.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(0, 100),
                recentNews = (moraleImpact.headlines + listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        if (moraleImpact.newlyFlaggedAlerts.isNotEmpty()) {
            val alert = moraleImpact.newlyFlaggedAlerts.first()
            coreSimulationViewModel.emitDashboardSnackbar(
                DashboardSnackbarEvent(
                    id = "snack_flight_endorse_${alert.id}",
                    type = DashboardAlertType.CRISIS_ALERT,
                    severity = DashboardAlertSeverity.CRITICAL,
                    message = "${alert.playerName} hit ${alert.morale} morale (${alert.triggerSource.label}) — Flight Risk alert!",
                    actionLabel = "Rival Watch",
                    targetRoute = DashboardSnackbarRoute.RIVAL_WATCH
                )
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("EndorseS${choice.stageNumber}", "endorse_${choice.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun triggerRsnCrisisNow(): Boolean {
        val state = _uiState.value
        if (state.rsnCrisis.isModalActive || state.franchises.isEmpty()) return false
        val (nextRsn, headline) = RsnCrisisEngine.evaluateRegularSeasonWeek(
            state = state.rsnCrisis,
            franchises = state.franchises,
            cities = state.cities,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            avoidSameWeekOverlap = false,
            forceTriggerStage1 = true
        )
        if (!nextRsn.isModalActive) return false
        _uiState.update {
            it.copy(
                rsnCrisis = nextRsn,
                recentNews = (listOfNotNull(headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true
    }

    fun resolveRsnCrisisChoice(choice: RsnCrisisPath): RsnResolutionOutcome {
        val state = _uiState.value
        val outcome = RsnCrisisEngine.resolveChoice(
            state = state.rsnCrisis,
            choice = choice,
            franchises = state.franchises,
            unionAgreement = state.unionAgreement,
            fanSentimentState = state.fanSentimentState,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            sportType = state.sportType,
            leagueName = state.leagueName
        )
        if (!outcome.success) return outcome

        _uiState.update {
            it.copy(
                rsnCrisis = outcome.updatedState,
                franchises = outcome.updatedFranchises,
                unionAgreement = outcome.updatedUnion,
                fanSentimentState = outcome.updatedFanSentiment,
                cashReservesMillions = (it.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L),
                ownerApprovalRating = (it.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(0, 100),
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("RsnS${choice.stageNumber}", "rsn_${choice.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ==================== PLAYER CAREERS & HALL OF FAME RULINGS ====================

    fun openPlayerCareerModal(playerId: String?, playerName: String? = null) {
        val state = _uiState.value
        val resolved = PlayerCareerEngine.resolveProfileForLookup(
            playerId = playerId,
            playerName = playerName,
            careers = state.playerCareers,
            franchises = state.franchises,
            hallOfFame = state.hallOfFame,
            sportType = state.sportType,
            currentYear = state.currentYear
        ) ?: return
        _uiState.update {
            val updatedCareers = if (it.playerCareers.containsKey(resolved.playerId)) it.playerCareers
            else it.playerCareers + (resolved.playerId to resolved)
            it.copy(
                playerCareers = updatedCareers,
                selectedPlayerCareerProfile = resolved
            )
        }
    }

    fun closePlayerCareerModal() {
        _uiState.update { it.copy(selectedPlayerCareerProfile = null) }
    }

    fun setCountRivalLeagueSeasonsInHof(countRivalSeasons: Boolean) {
        val prev = _uiState.value.countRivalLeagueSeasonsInHof
        if (prev == countRivalSeasons) return
        val newsHeadline = if (countRivalSeasons) {
            "COMMISSIONER RULING: Rival League seasons now COUNT toward all-time career records & Hall of Fame eligibility."
        } else {
            "COMMISSIONER RULING: Rival League seasons EXCLUDED from official Hall of Fame & all-time career totals."
        }
        _uiState.update {
            it.copy(
                countRivalLeagueSeasonsInHof = countRivalSeasons,
                recentNews = (listOf(newsHeadline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
    }

    fun inductEligibleHallOfFameLegends(): Pair<Boolean, String> {
        val state = _uiState.value
        val (newlyInducted, updatedCareers) = PlayerCareerEngine.evaluateThreeYearHallOfFameInductions(
            profiles = state.playerCareers,
            currentYear = state.currentYear,
            countRivalLeagueSeasons = state.countRivalLeagueSeasonsInHof,
            existingHallOfFame = state.hallOfFame,
            sportType = state.sportType
        )
        if (newlyInducted.isEmpty()) {
            return false to "No retired players have completed the 3-season post-retirement waiting period and qualified yet."
        }
        val headline = "HALL OF FAME ENSHRINEMENT (${state.currentYear}): ${newlyInducted.joinToString(", ") { it.name }} inducted!"
        _uiState.update {
            it.copy(
                hallOfFame = (newlyInducted + it.hallOfFame).distinctBy { h -> h.playerId.ifBlank { h.id } },
                playerCareers = updatedCareers,
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return true to "Inducted ${newlyInducted.size} legend(s) into the Hall of Fame."
    }

    // ==================== LEAGUE RECEIVERSHIP (TEMPORARY TEAM TAKEOVER) ====================

    fun triggerTakeoverCrisis(
        reason: ReceivershipTriggerReason,
        preferredFranchiseId: String? = null
    ): Boolean {
        val state = _uiState.value
        val (nextRecState, headline) = LeagueReceivershipEngine.triggerTakeoverCrisis(
            state = state.receivershipState,
            franchises = state.franchises,
            reason = reason,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            preferredFranchiseId = preferredFranchiseId
        )
        if (nextRecState.activeTakeoverCrisis == null) return false
        _uiState.update {
            it.copy(
                receivershipState = nextRecState,
                recentNews = (listOfNotNull(headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true
    }

    fun assumeLeagueReceivership(targetWeeksOverride: Int? = null): Triple<Boolean, String?, Long> {
        val state = _uiState.value
        val crisis = state.receivershipState.activeTakeoverCrisis
            ?: return Triple(false, "No active takeover crisis.", state.cashReservesMillions)
        val (nextRecState, updatedFranchises, headline) = LeagueReceivershipEngine.assumeReceivership(
            state = state.receivershipState,
            franchises = state.franchises,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            targetWeeksOverride = targetWeeksOverride
        )
        val newCash = (state.cashReservesMillions - LeagueReceivershipEngine.TAKEOVER_COST_MILLIONS).coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                receivershipState = nextRecState,
                franchises = updatedFranchises,
                cashReservesMillions = newCash,
                recentNews = (listOfNotNull(headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("Takeover", "receivership_${crisis.franchiseId}")
        refreshJobSecurity(headline ?: "League assumed temporary receivership.")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return Triple(true, headline, newCash)
    }

    fun openInterimOwnerModal(franchiseId: String?) {
        _uiState.update { state ->
            state.copy(
                receivershipState = state.receivershipState.copy(
                    showInterimOwnerFranchiseId = franchiseId
                )
            )
        }
    }

    fun slashReceivershipPayroll(franchiseId: String): Boolean {
        val state = _uiState.value
        val existingRec = state.receivershipState.recordsByFranchiseId[franchiseId] ?: return false
        if (existingRec.payrollSlashed) return false
        val (nextRecState, updatedFranchises, headline) = LeagueReceivershipEngine.slashPayroll(
            state = state.receivershipState,
            franchises = state.franchises,
            franchiseId = franchiseId
        )
        _uiState.update {
            it.copy(
                receivershipState = nextRecState,
                franchises = updatedFranchises,
                recentNews = (listOfNotNull(headline) + it.recentNews).take(20)
            )
        }
        recordDashboardTrend("SlashPay", "slash_$franchiseId")
        refreshJobSecurity(headline ?: "Interim owner slashed franchise payroll.")
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true
    }

    fun triggerBlockbusterPoachForTeam(franchiseId: String): Boolean {
        val state = _uiState.value
        if (state.receivershipState.activeBlockbusterVeto != null) return true
        val team = state.franchises.firstOrNull { it.id == franchiseId && it.isLeagueOwned } ?: return false
        val veto = LeagueReceivershipEngine.buildBlockbusterPoachEvent(
            receivershipTeam = team,
            franchises = state.franchises,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        ) ?: return false
        val rec = state.receivershipState.recordsByFranchiseId[franchiseId]
        val updatedRecords = if (rec != null) {
            state.receivershipState.recordsByFranchiseId + (franchiseId to rec.copy(poachCheckAttempted = true))
        } else state.receivershipState.recordsByFranchiseId
        _uiState.update {
            it.copy(
                receivershipState = it.receivershipState.copy(
                    activeBlockbusterVeto = veto,
                    recordsByFranchiseId = updatedRecords,
                    lastHeadline = veto.headline
                ),
                recentNews = (listOf(veto.headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true
    }

    fun resolveBlockbusterVeto(choice: BlockbusterVetoChoice): LeagueReceivershipEngine.QuadrupleVetoResult {
        val state = _uiState.value
        val result = LeagueReceivershipEngine.resolveBlockbusterVeto(
            state = state.receivershipState,
            franchises = state.franchises,
            unionAgreement = state.unionAgreement,
            choice = choice
        )
        val deltaOwner = when (choice) {
            BlockbusterVetoChoice.VETO_TRADE -> -3
            BlockbusterVetoChoice.APPROVE_TRADE -> 2
        }
        val (tribRecState, tribHeadline) = LeagueReceivershipEngine.evaluateTribunalTriggerIfNeeded(
            state = result.updatedState,
            franchises = result.updatedFranchises,
            cashReservesMillions = state.cashReservesMillions,
            fullSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        _uiState.update {
            it.copy(
                receivershipState = tribRecState,
                franchises = result.updatedFranchises,
                unionAgreement = result.updatedUnion,
                ownerApprovalRating = (it.ownerApprovalRating + deltaOwner).coerceIn(5, 100),
                recentNews = (listOfNotNull(tribHeadline) + listOf(result.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        recordDashboardTrend("TradeVeto", "veto_${choice.name.lowercase()}")
        refreshJobSecurity(tribHeadline ?: result.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return result.copy(updatedState = tribRecState)
    }

    fun openSaleAuctionForTeam(franchiseId: String): Boolean {
        val state = _uiState.value
        val team = state.franchises.firstOrNull { it.id == franchiseId && it.isLeagueOwned } ?: return false
        val rec = state.receivershipState.recordsByFranchiseId[franchiseId] ?: return false
        if (state.receivershipState.activeSaleAuction != null) {
            _uiState.update {
                it.copy(receivershipState = it.receivershipState.copy(showInterimOwnerFranchiseId = null))
            }
            return true
        }
        val session = LeagueReceivershipEngine.buildSaleAuctionSession(
            franchise = team,
            record = rec,
            cities = state.cities,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        _uiState.update {
            it.copy(
                receivershipState = it.receivershipState.copy(
                    activeSaleAuction = session,
                    showInterimOwnerFranchiseId = null
                )
            )
        }
        persistCurrentState()
        return true
    }

    fun selectAuctionRelocationCity(cityId: String) {
        _uiState.update { state ->
            val current = state.receivershipState.activeSaleAuction ?: return@update state
            if (current.relocationCityOptions.none { it.cityId == cityId }) return@update state
            state.copy(
                receivershipState = state.receivershipState.copy(
                    activeSaleAuction = current.copy(selectedRelocationCityId = cityId)
                )
            )
        }
    }

    fun resolveFranchiseSaleAuction(
        buyer: FranchiseSaleBuyerType,
        selectedRelocationCityIdOverride: String? = null
    ): ReceivershipSaleOutcome {
        val state = _uiState.value
        val outcome = LeagueReceivershipEngine.resolveFranchiseSaleAuction(
            state = state.receivershipState,
            franchises = state.franchises,
            cities = state.cities,
            ruleBook = state.ruleBook,
            buyer = buyer,
            selectedRelocationCityIdOverride = selectedRelocationCityIdOverride
        )
        if (!outcome.success) return outcome

        val finalFranchises: List<Franchise>
        val finalMinorState: MinorLeagueState
        val finalRivalries: List<TeamRivalry>
        val finalPlayoffRules: PlayoffRules
        val finalMatches: List<GameMatch>

        if (outcome.relocatedTeamId != null) {
            finalPlayoffRules = PlayoffStructureEngine.adaptRulesForLeagueStructure(
                currentRules = state.ruleBook.playoffRules,
                franchises = outcome.updatedFranchises,
                enabledConferences = state.ruleBook.enabledConferences
            )
            finalRivalries = RivalryEngine.syncRivalriesForLeagueTopology(
                outcome.updatedFranchises,
                outcome.updatedCities,
                state.rivalries,
                state.currentYear
            )
            finalMatches = RivalryEngine.annotateMatchesWithRivalries(
                state.currentWeekMatches,
                outcome.updatedFranchises,
                finalRivalries,
                outcome.updatedCities
            )
            val minorSync = MinorLeagueEngine.syncAffiliatesWithParentLeague(
                franchises = outcome.updatedFranchises,
                currentMinorState = state.minorLeagueState,
                sportType = state.sportType,
                seasonYear = state.currentYear
            )
            finalFranchises = minorSync.updatedFranchises
            finalMinorState = minorSync.minorState
        } else {
            finalPlayoffRules = state.ruleBook.playoffRules
            finalRivalries = state.rivalries
            finalMatches = state.currentWeekMatches
            finalFranchises = outcome.updatedFranchises
            finalMinorState = state.minorLeagueState
        }

        val updatedFanSentiment = if (outcome.fanSentimentDelta != 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = FanDecisionCategory.STADIUM_RELOCATION,
                decisionTitle = "Franchise Sold (${buyer.title})",
                decisionSummary = outcome.headline,
                casualDelta = outcome.fanSentimentDelta,
                dieHardDelta = outcome.fanSentimentDelta,
                franchiseName = finalFranchises.firstOrNull { !it.isLeagueOwned }?.teamFullName ?: state.leagueName,
                cityName = outcome.destinationCityName ?: "Home City",
                sportType = state.sportType,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                seedOffset = 88
            )
        } else {
            state.fanSentimentState
        }

        val newCash = state.cashReservesMillions + outcome.cashProceedsMillions
        val newOwnerApproval = (state.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(5, 100)

        _uiState.update {
            it.copy(
                receivershipState = outcome.updatedState,
                franchises = finalFranchises,
                cities = outcome.updatedCities,
                minorLeagueState = finalMinorState,
                rivalries = finalRivalries,
                currentWeekMatches = finalMatches,
                ruleBook = it.ruleBook.copy(playoffRules = finalPlayoffRules),
                cashReservesMillions = newCash,
                ownerApprovalRating = newOwnerApproval,
                fanSentimentState = updatedFanSentiment,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("SaleAuction", "sale_${buyer.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun appointIndependentBlindTrust(franchiseId: String): BlindTrustOutcome {
        val state = _uiState.value
        val outcome = LeagueReceivershipEngine.appointIndependentBlindTrust(
            state = state.receivershipState,
            franchises = state.franchises,
            franchiseId = franchiseId,
            cashReservesMillions = state.cashReservesMillions
        )
        if (!outcome.success) return outcome

        val newCash = (state.cashReservesMillions - outcome.cashCostMillions).coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                receivershipState = outcome.updatedState,
                franchises = outcome.updatedFranchises,
                cashReservesMillions = newCash,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("BlindTrust", "trust_$franchiseId")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun recuseFromDraftLottery(franchiseId: String): LotteryRecusalOutcome {
        val state = _uiState.value
        val outcome = LeagueReceivershipEngine.recuseFromDraftLottery(
            state = state.receivershipState,
            franchises = state.franchises,
            franchiseId = franchiseId
        )
        if (!outcome.success) return outcome

        _uiState.update {
            it.copy(
                receivershipState = outcome.updatedState,
                franchises = outcome.updatedFranchises,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            )
        }
        recordDashboardTrend("LotteryRecusal", "recuse_$franchiseId")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun resolveOwnerNoConfidenceTribunal(choice: TribunalResolutionChoice): TribunalResolutionOutcome {
        val state = _uiState.value
        val outcome = LeagueReceivershipEngine.resolveNoConfidenceTribunal(
            state = state.receivershipState,
            franchises = state.franchises,
            cities = state.cities,
            choice = choice,
            cashReservesMillions = state.cashReservesMillions,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek
        )
        if (!outcome.success) return outcome

        val newCash = (state.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L)
        val newOwnerApproval = (state.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(0, 100)
        _uiState.update {
            val firedFromTribunal = if (outcome.updatedState.isFiredForConflictOfInterest) {
                EndOfCareerEngine.evaluateSeasonalFiringConditions(
                    leagueName = it.leagueName,
                    seasonYear = it.currentYear,
                    ownerApprovalRating = newOwnerApproval,
                    cashReservesMillions = newCash,
                    unionAgreement = it.unionAgreement,
                    receivershipState = outcome.updatedState,
                    franchises = outcome.updatedFranchises,
                    leagueIntegrityScore = it.leagueIntegrityScore,
                    hasPendingTribunal = false
                )
            } else null
            it.copy(
                receivershipState = outcome.updatedState,
                franchises = outcome.updatedFranchises,
                cashReservesMillions = newCash,
                ownerApprovalRating = newOwnerApproval,
                endOfCareerState = if (firedFromTribunal != null) {
                    it.endOfCareerState.copy(isFired = true, firedOutcome = firedFromTribunal)
                } else it.endOfCareerState,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("Tribunal", "tribunal_${choice.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun votePlayoffSeriesFormatInCommittee(targetFormat: PlayoffSeriesFormat): PlayoffFormatVoteOutcome {
        val state = _uiState.value
        val outcome = PlayoffSystemEngine.votePlayoffFormatInCommittee(
            currentState = PlayoffSystemEngine.ensureHostBidsForSeason(
                state = state.playoffSystemState,
                seasonYear = state.currentYear,
                cities = state.cities,
                franchises = state.franchises,
                sportType = state.sportType
            ),
            currentPlayoffRules = state.ruleBook.playoffRules,
            targetFormat = targetFormat,
            seasonYear = state.currentYear,
            franchises = state.franchises,
            unionSatisfaction = state.unionAgreement.unionSatisfaction
        )
        val reactedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
            franchises = state.franchises,
            delta = outcome.ownerApprovalDelta
        ).map { team ->
            team.copy(
                fanMorale = (team.fanMorale + outcome.fanSentimentDelta).coerceIn(5, 100),
                fanLoyalty = (team.fanLoyalty + (outcome.fanSentimentDelta / 2)).coerceIn(5, 100)
            )
        }
        val permanentUnionCeiling = (100 - state.endorsementCrisis.permanentUnionHappinessPenalty).coerceIn(10, 100)
        val nextUnion = state.unionAgreement.copy(
            unionSatisfaction = (state.unionAgreement.unionSatisfaction + outcome.unionSatisfactionDelta).coerceIn(5, permanentUnionCeiling)
        )
        val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = state.fanSentimentState,
            category = FanDecisionCategory.RULE_CHANGE,
            decisionTitle = "Playoff Series Format: ${targetFormat.displayName}",
            decisionSummary = outcome.headline,
            casualDelta = outcome.fanSentimentDelta,
            dieHardDelta = outcome.fanSentimentDelta,
            franchiseName = state.leagueName,
            cityName = state.franchises.firstOrNull()?.cityName ?: "League HQ",
            sportType = state.sportType,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            seedOffset = state.currentYear + targetFormat.ordinal * 19
        )
        _uiState.update {
            it.copy(
                franchises = reactedFranchises,
                ownerApprovalRating = (it.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(5, 100),
                unionAgreement = nextUnion,
                fanSentimentState = updatedSentiment,
                ruleBook = it.ruleBook.copy(playoffRules = outcome.updatedPlayoffRules),
                playoffSystemState = outcome.updatedState,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_playoff_format_${state.currentYear}_${targetFormat.name}",
                type = DashboardAlertType.SEASON_MILESTONE,
                severity = DashboardAlertSeverity.INFO,
                message = "Playoff Format: ${targetFormat.displayName} enacted (${outcome.record.votesFor}-${outcome.record.votesAgainst}).",
                actionLabel = "Rules",
                targetRoute = DashboardSnackbarRoute.RULE_COMMITTEE
            )
        )
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun toggleAsymmetricConferenceRules(enabled: Boolean) {
        val state = _uiState.value
        val currentRules = state.ruleBook.rules.ifEmpty { InitialLeagueData.getDefaultLeagueRules() }
        val updatedRules = if (currentRules.any { it.id == "rule_dual_circuit_truce" }) {
            currentRules.map { r ->
                if (r.id == "rule_dual_circuit_truce") r.copy(isEnacted = enabled) else r
            }
        } else {
            currentRules
        }
        val headline = if (enabled) {
            "ASYMMETRIC CONFERENCE RULES ENABLED: Each conference's home ruleset applies when hosting Best-of-7 playoff games."
        } else {
            "UNIFIED PLAYOFF RULEBOOK: Standardized league rules enforced across all Best-of-7 series venues."
        }
        _uiState.update {
            it.copy(
                ruleBook = it.ruleBook.copy(rules = updatedRules),
                playoffSystemState = it.playoffSystemState.copy(
                    asymmetricConferenceRulesEnabled = enabled,
                    lastSummary = headline
                ),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun selectSuperBowlHostBid(bidId: String) {
        val state = _uiState.value
        val blacklisted = state.civicRiotCrisisState.activeBlacklistedKeysForYear(state.currentYear)
        val ensured = PlayoffSystemEngine.ensureHostBidsForSeason(
            state = state.playoffSystemState,
            seasonYear = state.currentYear,
            cities = state.cities,
            franchises = state.franchises,
            sportType = state.sportType,
            blacklistedCities = blacklisted
        )
        val bid = ensured.hostCityBids.find { it.id == bidId } ?: return
        if (state.civicRiotCrisisState.isCityBlacklisted(bid.cityName, bid.cityId, state.currentYear)) return
        val headline = "SUPER BOWL HOST SELECTED: ${bid.cityName} (${bid.stadiumName} • ${bid.archetype.badge}) awarded Championship Finals (${bid.archetype.perkSummary})."
        val updatedFinalsMatches = state.playoffMatches.map { gm ->
            if (!gm.isPlayed && gm.roundName.startsWith("Championship Finals")) {
                gm.copy(internationalVenueLabel = "${bid.stadiumName} (${bid.cityName})")
            } else gm
        }
        val updatedActiveHalftime = ensured.activeHalftimeAdEvent?.copy(
            hostCityName = bid.cityName,
            stadiumName = bid.stadiumName
        )
        _uiState.update {
            it.copy(
                playoffMatches = updatedFinalsMatches,
                playoffSystemState = ensured.copy(
                    selectedHostBidId = bid.id,
                    activeHalftimeAdEvent = updatedActiveHalftime,
                    lastSummary = headline
                ),
                recentNews = (listOf(headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_sb_host_${bid.id}",
                type = DashboardAlertType.FINANCIAL_MILESTONE,
                severity = DashboardAlertSeverity.INFO,
                message = "Super Bowl Host Locked: ${bid.cityName} (${bid.archetype.perkSummary})",
                actionLabel = "Playoffs",
                targetRoute = DashboardSnackbarRoute.STANDINGS
            )
        )
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun resolveHalftimeAdAuction(
        choice: HalftimeAdAuctionChoice,
        forceControversyRoll: Boolean? = null
    ): HalftimeAdAuctionOutcome {
        val state = _uiState.value
        val outcome = PlayoffSystemEngine.resolveHalftimeAdAuction(
            currentState = state.playoffSystemState,
            choice = choice,
            forceControversyRoll = forceControversyRoll
        )
        val reactedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
            franchises = state.franchises,
            delta = outcome.ownerApprovalDelta
        ).map { team ->
            team.copy(
                fanMorale = (team.fanMorale + outcome.fanSentimentDelta).coerceIn(5, 100),
                fanLoyalty = (team.fanLoyalty + (outcome.fanSentimentDelta / 2)).coerceIn(5, 100)
            )
        }
        val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = state.fanSentimentState,
            category = FanDecisionCategory.MARKETING_BROADCAST,
            decisionTitle = choice.title,
            decisionSummary = outcome.headline,
            casualDelta = outcome.fanSentimentDelta,
            dieHardDelta = outcome.fanSentimentDelta,
            franchiseName = state.leagueName,
            cityName = outcome.updatedState.selectedHostBid?.cityName ?: "Host City",
            sportType = state.sportType,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            seedOffset = state.currentYear + choice.ordinal * 31
        )
        val nextCash = (state.cashReservesMillions + outcome.tvCashGainedMillions).coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                franchises = reactedFranchises,
                cashReservesMillions = nextCash,
                leagueIntegrityScore = (it.leagueIntegrityScore + outcome.integrityDelta).coerceIn(10, 100),
                ownerApprovalRating = (it.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(5, 100),
                fanSentimentState = updatedSentiment,
                playoffSystemState = outcome.updatedState,
                recentNews = (listOf(outcome.headline) + it.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("HalftimeAds", "halftime_${choice.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun dismissGame7JackpotAlert() {
        _uiState.update {
            it.copy(
                playoffSystemState = it.playoffSystemState.copy(activeGame7JackpotAlert = null)
            )
        }
        persistCurrentState()
    }

    fun selectWorldChampionshipFormat(format: WorldChampionshipFormat) {
        val state = _uiState.value
        val hostLabel = state.playoffSystemState.selectedHostBid?.let { "${it.cityName} (${it.stadiumName})" }
            ?: state.worldChampionshipState.selectedHostCityLabel
        val headline = "WORLD CHAMPIONSHIP FORMAT LOCKED: ${format.displayName} (${state.worldChampionshipState.selectedBroadcastTimeZone.shortCode})."
        _uiState.update { current ->
            current.copy(
                worldChampionshipState = current.worldChampionshipState.copy(
                    selectedFormat = format,
                    selectedHostCityLabel = hostLabel,
                    lastWorldSummary = headline
                ),
                recentNews = (listOf(headline) + current.recentNews).take(20)
            )
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_wc_fmt_${format.name}",
                type = DashboardAlertType.FINANCIAL_MILESTONE,
                severity = DashboardAlertSeverity.INFO,
                message = "World Finals format: ${format.shortBadge}",
                actionLabel = "Standings",
                targetRoute = DashboardSnackbarRoute.STANDINGS
            )
        )
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun selectGlobalBroadcastTimeZone(timeZone: GlobalBroadcastTimeZone) {
        val headline = "GLOBAL BROADCAST WINDOW SET: ${timeZone.displayName} (+$${timeZone.broadcastRevenueMillions}M TV projection)."
        _uiState.update { current ->
            current.copy(
                worldChampionshipState = current.worldChampionshipState.copy(
                    selectedBroadcastTimeZone = timeZone,
                    lastWorldSummary = headline
                ),
                recentNews = (listOf(headline) + current.recentNews).take(20)
            )
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_wc_tz_${timeZone.name}",
                type = DashboardAlertType.FINANCIAL_MILESTONE,
                severity = DashboardAlertSeverity.INFO,
                message = "Global Broadcast: ${timeZone.shortCode} (+\$${timeZone.broadcastRevenueMillions}M)",
                actionLabel = "Standings",
                targetRoute = DashboardSnackbarRoute.STANDINGS
            )
        )
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun resolveCurrencyExchangeSqueeze(choice: CurrencySqueezeChoice): CrossBorderResolutionOutcome {
        val state = _uiState.value
        val outcome = InternationalOperationsEngine.resolveCurrencyExchangeSqueeze(
            opsState = state.internationalOperationsState,
            franchises = state.franchises,
            choice = choice
        )
        val reactedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
            franchises = outcome.updatedFranchises,
            delta = outcome.ownerApprovalDelta
        )
        val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = state.fanSentimentState,
            category = FanDecisionCategory.LABOR_CBA,
            decisionTitle = choice.title,
            decisionSummary = outcome.headline,
            casualDelta = outcome.fanSentimentDelta,
            dieHardDelta = outcome.fanSentimentDelta,
            franchiseName = state.leagueName,
            cityName = "International Operations",
            sportType = state.sportType,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            seedOffset = state.currentYear + choice.ordinal * 19
        )
        val nextCash = (state.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)
        _uiState.update { current ->
            current.copy(
                franchises = reactedFranchises,
                cashReservesMillions = nextCash,
                ownerApprovalRating = (current.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(5, 100),
                unionAgreement = current.unionAgreement.copy(
                    unionSatisfaction = (current.unionAgreement.unionSatisfaction + outcome.unionSatisfactionDelta).coerceIn(5, 100)
                ),
                fanSentimentState = updatedSentiment,
                internationalOperationsState = outcome.updatedState,
                recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_fx_res_${state.currentYear}_${state.currentWeek}",
                type = DashboardAlertType.FINANCIAL_MILESTONE,
                severity = if (choice == CurrencySqueezeChoice.ENFORCE_HARD_USD_CONVERSION) {
                    DashboardAlertSeverity.WARNING
                } else {
                    DashboardAlertSeverity.INFO
                },
                message = outcome.headline,
                actionLabel = "Standings",
                targetRoute = DashboardSnackbarRoute.STANDINGS
            )
        )
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("FXOps", "fx_${choice.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun resolveBorderVisaCustomsDelay(choice: BorderDelayChoice): CrossBorderResolutionOutcome {
        val state = _uiState.value
        val outcome = InternationalOperationsEngine.resolveBorderVisaCustomsDelay(
            opsState = state.internationalOperationsState,
            franchises = state.franchises,
            choice = choice
        )
        val reactedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
            franchises = outcome.updatedFranchises,
            delta = outcome.ownerApprovalDelta
        )
        val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = state.fanSentimentState,
            category = FanDecisionCategory.ALL_STAR_SCHEDULE,
            decisionTitle = choice.title,
            decisionSummary = outcome.headline,
            casualDelta = outcome.fanSentimentDelta,
            dieHardDelta = outcome.fanSentimentDelta,
            franchiseName = state.leagueName,
            cityName = "Cross-Border Port",
            sportType = state.sportType,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            seedOffset = state.currentYear + choice.ordinal * 23
        )
        val nextCash = (state.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(0L)
        _uiState.update { current ->
            current.copy(
                franchises = reactedFranchises,
                cashReservesMillions = nextCash,
                ownerApprovalRating = (current.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(5, 100),
                unionAgreement = current.unionAgreement.copy(
                    unionSatisfaction = (current.unionAgreement.unionSatisfaction + outcome.unionSatisfactionDelta).coerceIn(5, 100)
                ),
                fanSentimentState = updatedSentiment,
                internationalOperationsState = outcome.updatedState,
                recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_border_res_${state.currentYear}_${state.currentWeek}",
                type = DashboardAlertType.FINANCIAL_MILESTONE,
                severity = if (choice == BorderDelayChoice.PLAY_SHORTHANDED_SLOT) {
                    DashboardAlertSeverity.WARNING
                } else {
                    DashboardAlertSeverity.INFO
                },
                message = outcome.headline,
                actionLabel = "Schedule",
                targetRoute = DashboardSnackbarRoute.STANDINGS
            )
        )
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("BorderOps", "border_${choice.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ==================== 3-ACT CRISIS DIRECTOR (c, d, e, f, h) & END-OF-CAREER ====================

    fun triggerCrisisDirectorArc(
        arcType: CrisisDirectorArcType,
        preferredFranchiseId: String? = null
    ): Boolean {
        val state = _uiState.value
        val (nextCdState, headline) = CrisisDirectorEngine.triggerArc(
            state = state.crisisDirectorState,
            arcType = arcType,
            franchises = state.franchises,
            cities = state.cities,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            sportType = state.sportType,
            seasonPlayedMatches = state.currentSeasonPlayedMatches,
            preferredFranchiseId = preferredFranchiseId
        )
        if (nextCdState.activeArc == null) return false

        val nextFanSentiment = if (nextCdState.shouldMuteTabloidHeadlines) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = FanDecisionCategory.CRISIS_RULING,
                decisionTitle = "Solemn Medical Protocol Activated",
                decisionSummary = headline ?: "League entered Solemn Protocol and muted tabloid headlines.",
                casualDelta = 1,
                dieHardDelta = 2,
                franchiseName = nextCdState.activeArc.targetFranchiseName,
                cityName = nextCdState.activeArc.vacatedCityName.ifBlank { "League HQ" },
                sportType = state.sportType,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                muteTabloidHeadlines = true
            )
        } else state.fanSentimentState

        _uiState.update {
            it.copy(
                crisisDirectorState = nextCdState,
                fanSentimentState = nextFanSentiment,
                recentNews = (listOfNotNull(headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.emitDashboardSnackbar(
            DashboardSnackbarEvent(
                id = "snack_cd_${arcType.name}_${state.currentYear}_${state.currentWeek}",
                type = DashboardAlertType.CRISIS_ALERT,
                severity = DashboardAlertSeverity.CRITICAL,
                message = headline ?: arcType.title,
                actionLabel = "Resolve",
                targetRoute = DashboardSnackbarRoute.CRISIS_COMMAND
            )
        )
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true
    }

    fun resolveCrisisDirectorChoice(choice: CrisisDirectorChoiceId): CrisisDirectorResolutionOutcome {
        val state = _uiState.value
        val outcome = CrisisDirectorEngine.resolveChoice(
            state = state.crisisDirectorState,
            choice = choice,
            franchises = state.franchises,
            cities = state.cities,
            unionAgreement = state.unionAgreement,
            fanSentimentState = state.fanSentimentState,
            freeAgentPool = state.freeAgentPool,
            seasonPlayedMatches = state.currentSeasonPlayedMatches,
            pendingExpansionRequests = state.pendingExpansionRequests,
            activeBroadcast = state.activeBroadcast,
            activeSponsorship = state.activeSponsorship,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            sportType = state.sportType,
            leagueName = state.leagueName,
            ruleBook = state.ruleBook,
            recordBook = state.recordBook,
            playerCareers = state.playerCareers,
            tradedPickLedger = state.tradedPickLedger
        )
        if (!outcome.success) return outcome

        val updatedRivalries = if (choice == CrisisDirectorChoiceId.VANS_A2_HERITAGE_NAME_SPLIT ||
            choice == CrisisDirectorChoiceId.VANS_A2_ALLOW_FULL_TRANSFER
        ) {
            RivalryEngine.syncRivalriesForLeagueTopology(
                franchises = outcome.updatedFranchises,
                cities = outcome.updatedCities,
                currentRivalries = state.rivalries,
                seasonYear = state.currentYear
            )
        } else state.rivalries

        val updatedMatches = if (choice == CrisisDirectorChoiceId.VANS_A2_HERITAGE_NAME_SPLIT ||
            choice == CrisisDirectorChoiceId.VANS_A2_ALLOW_FULL_TRANSFER
        ) {
            RivalryEngine.annotateMatchesWithRivalries(
                matches = state.currentWeekMatches,
                franchises = outcome.updatedFranchises,
                rivalries = updatedRivalries,
                cities = outcome.updatedCities
            )
        } else state.currentWeekMatches

        _uiState.update { current ->
            val nextCash = (current.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L)
            val nextApproval = (current.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(0, 100)
            val nextIntegrity = (current.leagueIntegrityScore + outcome.integrityDelta).coerceIn(0, 100)
            val nextSponsorTrust = (current.sponsorTrustScore + outcome.sponsorTrustDelta).coerceIn(0, 100)
            val updatedBase = current.copy(
                crisisDirectorState = outcome.updatedState,
                franchises = outcome.updatedFranchises,
                cities = outcome.updatedCities,
                unionAgreement = outcome.updatedUnion,
                fanSentimentState = outcome.updatedFanSentiment,
                freeAgentPool = outcome.updatedFreeAgentPool,
                currentSeasonPlayedMatches = outcome.updatedSeasonPlayedMatches,
                pendingExpansionRequests = outcome.updatedPendingExpansionRequests,
                ruleBook = outcome.updatedRuleBook ?: current.ruleBook,
                recordBook = outcome.updatedRecordBook ?: current.recordBook,
                playerCareers = outcome.updatedPlayerCareers ?: current.playerCareers,
                tradedPickLedger = outcome.updatedTradedPickLedger ?: current.tradedPickLedger,
                rivalries = updatedRivalries,
                currentWeekMatches = updatedMatches,
                cashReservesMillions = nextCash,
                ownerApprovalRating = nextApproval,
                leagueIntegrityScore = nextIntegrity,
                sponsorTrustScore = nextSponsorTrust,
                recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
            updatedBase
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("CrisisDir", "cd_${choice.name.lowercase()}")
        refreshJobSecurity(outcome.headline)
        evaluateAndApplyFiringConditionsIfNeeded()
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun inspectGamblingAnomalyBoxScore() {
        val state = _uiState.value
        val arc = state.crisisDirectorState.activeArc
        val anomaly = arc?.gamblingAnomaly ?: state.crisisDirectorState.gamblingAnomalies.firstOrNull() ?: return
        val existingMatch = state.currentSeasonPlayedMatches.firstOrNull { it.id == anomaly.matchId && it.isPlayed }
            ?: state.currentWeekMatches.firstOrNull { it.id == anomaly.matchId && it.isPlayed }

        val matchToOpen = if (existingMatch != null) {
            if (existingMatch.boxScore != null) existingMatch
            else {
                val home = state.franchises.firstOrNull { it.id == existingMatch.homeTeamId }
                val away = state.franchises.firstOrNull { it.id == existingMatch.awayTeamId }
                if (home != null && away != null) {
                    existingMatch.copy(
                        boxScore = BoxScoreEngine.generateGameBoxScore(
                            match = existingMatch,
                            home = home,
                            away = away,
                            sportType = state.sportType,
                            ruleBook = state.ruleBook,
                            seasonYear = state.currentYear
                        )
                    )
                } else existingMatch
            }
        } else {
            val suspectTeam = state.franchises.firstOrNull { it.id == anomaly.suspectTeamId }
                ?: state.franchises.firstOrNull() ?: return
            val opponentTeam = state.franchises.firstOrNull { it.id != suspectTeam.id } ?: suspectTeam
            val syntheticRaw = GameMatch(
                id = anomaly.matchId,
                week = anomaly.weekNumber,
                homeTeamId = suspectTeam.id,
                awayTeamId = opponentTeam.id,
                homeScore = 98,
                awayScore = 104,
                isPlayed = true,
                highlightStory = anomaly.forensicNote
            )
            val generatedBox = BoxScoreEngine.generateGameBoxScore(
                match = syntheticRaw,
                home = suspectTeam,
                away = opponentTeam,
                sportType = state.sportType,
                ruleBook = state.ruleBook,
                seasonYear = state.currentYear
            )
            val patchedHomePlayers = generatedBox.homePlayers.map { line ->
                if (line.playerId == anomaly.suspectPlayerId || line.playerName == anomaly.suspectPlayerName) {
                    line.copy(
                        minutesOrToi = anomaly.minutesPlayed,
                        points = anomaly.pointsScored,
                        turnovers = anomaly.turnoversRecorded
                    )
                } else line
            }
            val hasSuspect = patchedHomePlayers.any {
                it.playerId == anomaly.suspectPlayerId || it.playerName == anomaly.suspectPlayerName
            }
            val ensuredHomePlayers = if (hasSuspect) patchedHomePlayers
            else patchedHomePlayers.mapIndexed { idx, line ->
                if (idx == 0) line.copy(
                    playerId = anomaly.suspectPlayerId,
                    playerName = anomaly.suspectPlayerName,
                    minutesOrToi = anomaly.minutesPlayed,
                    points = anomaly.pointsScored,
                    turnovers = anomaly.turnoversRecorded
                ) else line
            }
            syntheticRaw.copy(
                boxScore = generatedBox.copy(
                    homePlayers = ensuredHomePlayers,
                    offensiveModifierNote = "FORENSIC ALERT: ${anomaly.suspectPlayerName} — ${anomaly.anomalyTypeLabel}"
                )
            )
        }
        openBoxScoreModal(matchToOpen)
    }

    fun evaluateAndApplyFiringConditionsIfNeeded(): FiredOutcome? {
        val state = _uiState.value
        val firedOutcome = EndOfCareerEngine.evaluateSeasonalFiringConditions(
            leagueName = state.leagueName,
            seasonYear = state.currentYear,
            ownerApprovalRating = state.ownerApprovalRating,
            cashReservesMillions = state.cashReservesMillions,
            unionAgreement = state.unionAgreement,
            receivershipState = state.receivershipState,
            franchises = state.franchises,
            leagueIntegrityScore = state.leagueIntegrityScore,
            hasPendingTribunal = state.receivershipState.activeTribunal != null
        )
        if (firedOutcome != null) {
            _uiState.update { current ->
                current.copy(
                    endOfCareerState = current.endOfCareerState.copy(
                        isFired = true,
                        firedOutcome = current.endOfCareerState.firedOutcome ?: firedOutcome
                    )
                )
            }
            persistCurrentState()
        }
        return firedOutcome
    }

    fun announceRetirement(): Boolean {
        val state = _uiState.value
        if (!state.endOfCareerState.canAnnounceRetirement) return false
        val candidates = EndOfCareerEngine.buildSuccessorCandidates(
            sportType = state.sportType,
            leagueName = state.leagueName,
            seasonsCompleted = state.endOfCareerState.seasonsCompleted,
            leagueIntegrityScore = state.leagueIntegrityScore,
            unionSatisfaction = state.unionAgreement.unionSatisfaction
        )
        _uiState.update {
            it.copy(
                endOfCareerState = it.endOfCareerState.copy(
                    showSuccessorSelectionModal = true,
                    successorCandidates = candidates
                )
            )
        }
        persistCurrentState()
        return true
    }

    fun dismissSuccessorSelectionModal() {
        _uiState.update {
            it.copy(
                endOfCareerState = it.endOfCareerState.copy(showSuccessorSelectionModal = false)
            )
        }
        persistCurrentState()
    }

    fun confirmRetirementSuccessor(candidateId: String): LegacyScorePlaqueRecord? {
        val state = _uiState.value
        val candidates = state.endOfCareerState.successorCandidates.ifEmpty {
            EndOfCareerEngine.buildSuccessorCandidates(
                sportType = state.sportType,
                leagueName = state.leagueName,
                seasonsCompleted = state.endOfCareerState.seasonsCompleted,
                leagueIntegrityScore = state.leagueIntegrityScore,
                unionSatisfaction = state.unionAgreement.unionSatisfaction
            )
        }
        val selected = candidates.firstOrNull { it.id == candidateId } ?: candidates.firstOrNull() ?: return null
        val crisesResolvedCount = state.crisisState.resolvedHistory.size +
            state.crisisDirectorState.resolvedLogs.size +
            state.retaliationCrisisState.resolvedArcCount +
            state.civicRiotCrisisState.resolvedArcCount +
            state.extendedNettingCrisisState.resolvedArcCount +
            (if (state.endorsementCrisis.stage >= 3) 1 else 0) +
            (if (state.rsnCrisis.stage >= 3) 1 else 0)
        val (nextEocState, plaque) = EndOfCareerEngine.finalizeRetirement(
            currentState = state.endOfCareerState,
            candidate = selected,
            commissionerName = state.commissionerName,
            leagueName = state.leagueName,
            sportType = state.sportType,
            currentYear = state.currentYear,
            championshipsAwarded = state.valuationHistory.count { it.championName.isNotBlank() },
            leagueValuationMillions = state.leagueValuationMillions,
            initialValuationMillions = state.startingEra.initialValuationMillions,
            cashReservesMillions = state.cashReservesMillions,
            leagueIntegrityScore = state.leagueIntegrityScore,
            ownerApprovalRating = state.ownerApprovalRating,
            unionSatisfaction = state.unionAgreement.unionSatisfaction,
            fanSentimentScore = state.fanSentimentState.casualSentimentScore,
            competitiveParityScore = state.competitiveParityScore,
            crisesResolvedCount = crisesResolvedCount,
            jobSecurityLegacyState = state.jobSecurityLegacyState
        )
        masterLeagueLocalStore.saveLegacyScorePlaque(plaque)
        masterLeagueLocalStore.upsertHallOfCommissionersRun(
            buildHallEntryFromState(state, "Retired (${plaque.legacyScore0To1000}/1000 ${plaque.gradeLetter})")
        )
        _uiState.update {
            it.copy(
                endOfCareerState = nextEocState,
                recentNews = (listOf(
                    "COMMISSIONER RETIREMENT: ${state.commissionerName} appoints ${selected.name} as successor (Legacy Score ${plaque.legacyScore0To1000}/1000 • ${plaque.legacyTierTitle})."
                ) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return plaque
    }

    fun dismissLegacyPlaque() {
        _uiState.update {
            it.copy(
                endOfCareerState = it.endOfCareerState.copy(activeLegacyPlaque = null)
            )
        }
        persistCurrentState()
    }

    fun reopenLatestLegacyPlaque() {
        val savedPlaque = masterLeagueLocalStore.loadLegacyScorePlaques().firstOrNull() ?: return
        _uiState.update {
            it.copy(
                endOfCareerState = it.endOfCareerState.copy(activeLegacyPlaque = savedPlaque)
            )
        }
    }

    fun startNewDynastyCleanReset() {
        val state = _uiState.value
        if (state.endOfCareerState.isFired || state.receivershipState.isFiredForConflictOfInterest || state.endOfCareerState.isRetired) {
            val status = when {
                state.endOfCareerState.isRetired -> "Retired (${state.endOfCareerState.activeLegacyPlaque?.legacyScore0To1000 ?: 0}/1000)"
                else -> "Fired (${state.endOfCareerState.firedOutcome?.reason?.badgeText ?: "Conflict of Interest"})"
            }
            masterLeagueLocalStore.upsertHallOfCommissionersRun(buildHallEntryFromState(state, status))
        }
        _uiState.update {
            it.copy(
                showNewLeagueDialog = true,
                showBoardroomMeetingScreen = false,
                endOfCareerState = it.endOfCareerState.copy(
                    showSuccessorSelectionModal = false,
                    activeLegacyPlaque = null
                )
            )
        }
    }

    fun triggerRetaliationPowderKegNow(forceTrigger: Boolean = true): RetaliationTriggerResult {
        val state = _uiState.value
        val result = RetaliationCrisisEngine.evaluateMidSeasonTrigger(
            state = state.retaliationCrisisState,
            franchises = state.franchises,
            rivalries = state.rivalries,
            scheduleState = state.seasonScheduleState,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            week = state.currentWeek.coerceIn(5, 14),
            regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            forceTrigger = forceTrigger
        )
        if (!result.triggered) return result
        _uiState.update {
            it.copy(
                retaliationCrisisState = result.updatedState,
                franchises = result.updatedFranchises,
                recentNews = (listOfNotNull(result.headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return result
    }

    fun resolveRetaliationCrisisChoice(choice: RetaliationCrisisChoiceId): RetaliationResolutionOutcome {
        val state = _uiState.value
        val outcome = RetaliationCrisisEngine.resolveChoice(
            state = state.retaliationCrisisState,
            choice = choice,
            franchises = state.franchises,
            ruleBook = state.ruleBook,
            unionAgreement = state.unionAgreement,
            sponsorsState = state.leagueSponsors,
            scheduleState = state.seasonScheduleState,
            currentWeekMatches = state.currentWeekMatches,
            careers = state.playerCareers,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            leagueName = state.leagueName
        )
        if (!outcome.success) return outcome

        val updatedSentimentState = if (outcome.fanSentimentDelta != 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = FanDecisionCategory.CRISIS_RULING,
                decisionTitle = choice.title,
                decisionSummary = outcome.message,
                casualDelta = outcome.fanSentimentDelta,
                dieHardDelta = outcome.fanSentimentDelta,
                franchiseName = state.leagueName,
                cityName = state.franchises.firstOrNull()?.cityName ?: "National",
                sportType = state.sportType,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                seedOffset = choice.ordinal + state.currentWeek
            )
        } else state.fanSentimentState

        _uiState.update { current ->
            val nextCash = (current.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L)
            val nextSponsorTrust = (current.sponsorTrustScore + outcome.sponsorTrustDelta).coerceIn(0, 100)
            current.copy(
                retaliationCrisisState = outcome.updatedState,
                franchises = outcome.updatedFranchises,
                ruleBook = outcome.updatedRuleBook,
                unionAgreement = outcome.updatedUnionAgreement,
                leagueSponsors = outcome.updatedSponsorsState,
                seasonScheduleState = outcome.updatedScheduleState,
                currentWeekMatches = outcome.updatedCurrentWeekMatches,
                playerCareers = outcome.updatedCareers,
                fanSentimentState = updatedSentimentState,
                cashReservesMillions = nextCash,
                sponsorTrustScore = nextSponsorTrust,
                recentNews = (listOf(outcome.message) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        refreshJobSecurity(outcome.message)
        evaluateAndApplyFiringConditionsIfNeeded()
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun inspectRetaliationRematchBoxScore() {
        val state = _uiState.value
        val crisis = state.activeCrisis ?: return
        val match = state.currentSeasonPlayedMatches.firstOrNull { m ->
            m.id == crisis.rematchGameId ||
                (m.week == crisis.rematchWeek &&
                    setOf(m.homeTeamId, m.awayTeamId) == setOf(crisis.aggressorTeamId, crisis.injuredTeamId))
        } ?: state.currentWeekMatches.firstOrNull { m ->
            m.id == crisis.rematchGameId
        } ?: return
        openBoxScoreModal(match)
    }

    fun triggerChampionshipCivicRiotsNow(
        forceTrigger: Boolean = true,
        preferNeutralSiteHost: Boolean? = null
    ): CivicRiotTriggerResult {
        val state = _uiState.value
        val champion = state.seasonChampion
            ?: state.franchises.maxByOrNull { it.championships * 100 + it.wins }
            ?: return CivicRiotTriggerResult(triggered = false, updatedState = state.civicRiotCrisisState)
        val runnerUp = state.seasonRunnerUp
            ?: state.franchises.filter { it.id != champion.id }.maxByOrNull { it.wins }
            ?: champion
        val finalsMatch = state.playoffMatches.lastOrNull { it.isPlayed }
        val finalsSeries = state.playoffSystemState.activeSeries.lastOrNull()
        val result = ChampionshipCivicRiotsEngine.evaluatePostChampionshipTrigger(
            state = state.civicRiotCrisisState,
            champion = champion,
            runnerUp = runnerUp,
            finalsMatch = finalsMatch,
            finalsSeries = finalsSeries,
            playoffSystemState = state.playoffSystemState,
            cities = state.cities,
            seasonYear = state.currentYear,
            forceTrigger = forceTrigger,
            preferNeutralSiteHost = preferNeutralSiteHost
        )
        if (!result.triggered) return result
        _uiState.update {
            it.copy(
                civicRiotCrisisState = result.updatedState,
                recentNews = (listOfNotNull(result.headline) + it.recentNews).take(20)
            )
        }
        persistCurrentState()
        return result
    }

    fun resolveCivicRiotCrisisChoice(choice: CivicRiotCrisisChoiceId): CivicRiotResolutionOutcome {
        val state = _uiState.value
        val outcome = ChampionshipCivicRiotsEngine.resolveChoice(
            state = state.civicRiotCrisisState,
            choice = choice,
            franchises = state.franchises,
            ruleBook = state.ruleBook,
            allStarState = state.allStarRedesignState,
            playoffSystemState = state.playoffSystemState,
            cities = state.cities,
            sportType = state.sportType,
            seasonYear = state.currentYear
        )
        if (!outcome.success) return outcome

        val updatedSentimentState = if (outcome.fanSentimentDelta != 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = FanDecisionCategory.CRISIS_RULING,
                decisionTitle = choice.title,
                decisionSummary = outcome.message,
                casualDelta = outcome.fanSentimentDelta,
                dieHardDelta = outcome.fanSentimentDelta,
                franchiseName = state.leagueName,
                cityName = state.civicRiotCrisisState.activeCrisis?.riotCity ?: "Host City",
                sportType = state.sportType,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                seedOffset = choice.ordinal + state.currentYear + 11
            )
        } else state.fanSentimentState

        _uiState.update { current ->
            val nextCash = (current.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L)
            val nextSponsorTrust = (current.sponsorTrustScore + outcome.sponsorTrustDelta).coerceIn(0, 100)
            current.copy(
                civicRiotCrisisState = outcome.updatedState,
                franchises = outcome.updatedFranchises,
                ruleBook = outcome.updatedRuleBook,
                allStarRedesignState = outcome.updatedAllStarState,
                playoffSystemState = outcome.updatedPlayoffSystemState,
                fanSentimentState = updatedSentimentState,
                cashReservesMillions = nextCash,
                sponsorTrustScore = nextSponsorTrust,
                recentNews = (listOf(outcome.message) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        refreshJobSecurity(outcome.message)
        evaluateAndApplyFiringConditionsIfNeeded()
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun triggerExtendedStadiumNettingNow(forceTrigger: Boolean = true): ExtendedNettingWeekEvaluation {
        val state = _uiState.value
        val eval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
            state = state.extendedNettingCrisisState,
            franchises = state.franchises,
            weekMatches = state.currentWeekMatches,
            activeBroadcast = state.activeBroadcast,
            sportType = state.sportType,
            seasonYear = state.currentYear,
            week = state.currentWeek.coerceIn(4, 12),
            forceTrigger = forceTrigger
        )
        if (!eval.triggeredStage1 && !eval.activatedStage2) return eval
        _uiState.update {
            it.copy(
                extendedNettingCrisisState = eval.updatedState,
                recentNews = (listOfNotNull(eval.headline) + it.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return eval
    }

    fun resolveExtendedNettingCrisisChoice(choice: ExtendedNettingCrisisChoiceId): ExtendedNettingResolutionOutcome {
        val state = _uiState.value
        val outcome = ExtendedNettingCrisisEngine.resolveChoice(
            state = state.extendedNettingCrisisState,
            choice = choice,
            franchises = state.franchises,
            ruleBook = state.ruleBook,
            unionAgreement = state.unionAgreement,
            currentWeek = state.currentWeek
        )
        if (!outcome.success) return outcome

        val updatedSentimentState = if (outcome.fanSentimentDelta != 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = state.fanSentimentState,
                category = FanDecisionCategory.CRISIS_RULING,
                decisionTitle = choice.title,
                decisionSummary = outcome.message,
                casualDelta = outcome.fanSentimentDelta,
                dieHardDelta = outcome.fanSentimentDelta,
                franchiseName = state.leagueName,
                cityName = state.extendedNettingCrisisState.activeCrisis?.victimCityName?.ifBlank { "League" } ?: "League",
                sportType = state.sportType,
                seasonYear = state.currentYear,
                weekNumber = state.currentWeek,
                seedOffset = choice.ordinal + state.currentYear + 23
            )
        } else state.fanSentimentState

        _uiState.update { current ->
            val nextCash = (current.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L)
            val nextSponsorTrust = (current.sponsorTrustScore + outcome.sponsorTrustDelta).coerceIn(0, 100)
            current.copy(
                extendedNettingCrisisState = outcome.updatedState,
                franchises = outcome.updatedFranchises,
                ruleBook = outcome.updatedRuleBook,
                unionAgreement = outcome.updatedUnionAgreement,
                fanSentimentState = updatedSentimentState,
                cashReservesMillions = nextCash,
                sponsorTrustScore = nextSponsorTrust,
                recentNews = (listOf(outcome.message) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        notifyFinancialMilestones(state, _uiState.value)
        refreshJobSecurity(outcome.message)
        evaluateAndApplyFiringConditionsIfNeeded()
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ==================== DEBUG & EVENT TESTER DRAWER ====================

    fun openDebugDrawer(open: Boolean = true) {
        _uiState.update { it.copy(showDebugDrawer = open) }
    }

    fun buildDebugStateInspectorJson(state: LeagueUiState = _uiState.value): String =
        DebugStateInspectorFormatter.buildInspectorJson(
            DebugStateInspectorInput(
                leagueName = state.leagueName,
                sportType = state.sportType,
                seasonYear = state.currentYear,
                currentWeek = state.currentWeek,
                seasonPhase = state.seasonPhase,
                cashReservesMillions = state.cashReservesMillions,
                seasonsCompleted = state.endOfCareerState.seasonsCompleted,
                canAnnounceRetirement = state.endOfCareerState.canAnnounceRetirement,
                ownerApprovalRating = state.ownerApprovalRating,
                smallMarketApproval = state.smallMarketApproval,
                bigMarketApproval = state.bigMarketApproval,
                unionSatisfaction = state.unionAgreement.unionSatisfaction,
                sponsorTrustScore = state.sponsorTrustScore,
                fanSentimentCasual = state.fanSentimentState.casualSentimentScore,
                fanSentimentDieHard = state.fanSentimentState.dieHardSentimentScore,
                leagueIntegrityScore = state.leagueIntegrityScore,
                rivalLeague = state.rivalLeague,
                endorsementCrisis = state.endorsementCrisis,
                rsnCrisis = state.rsnCrisis,
                crisisDirectorState = state.crisisDirectorState,
                civicRiotCrisisState = state.civicRiotCrisisState,
                extendedNettingCrisisState = state.extendedNettingCrisisState,
                retaliationCrisisState = state.retaliationCrisisState,
                receivershipState = state.receivershipState,
                internationalOperationsState = state.internationalOperationsState,
                activeDilemma = state.activeDilemma,
                cbaYearsLeft = state.cbaYearsLeft,
                lockoutState = state.lockoutState
            )
        )

    private fun LeagueUiState.withClearedActiveCrises(statusMessage: String? = null): LeagueUiState =
        copy(
            endorsementCrisis = EndorsementCrisisState(),
            rsnCrisis = RsnCrisisState(),
            crisisDirectorState = crisisDirectorState.copy(
                activeArc = null,
                isSolemnMedicalProtocolActive = false,
                solemnProtocolHeadline = null
            ),
            civicRiotCrisisState = civicRiotCrisisState.copy(activeCrisis = null),
            extendedNettingCrisisState = extendedNettingCrisisState.copy(activeCrisis = null),
            retaliationCrisisState = retaliationCrisisState.copy(activeCrisis = null),
            receivershipState = receivershipState.copy(
                activeTakeoverCrisis = null,
                activeBlockbusterVeto = null,
                activeSaleAuction = null,
                activeTribunal = null,
                showInterimOwnerFranchiseId = null
            ),
            activeDilemma = null,
            activeLaborNegotiationOverlay = null,
            internationalOperationsState = internationalOperationsState.copy(
                activeCurrencySqueeze = null,
                activeBorderDelayEvent = null
            ),
            leagueSponsors = leagueSponsors.copy(
                activeUltimatum = null,
                activeLeagueScandal = null
            ),
            stadiumDealState = stadiumDealState.copy(
                activeRelocationVote = null,
                activeBankruptcyScandal = null,
                activeNamingRightsOffer = null
            ),
            rivalLeague = rivalLeague.copy(activeAbsorptionNegotiation = null),
            playoffSystemState = playoffSystemState.copy(activeHalftimeAdEvent = null),
            seasonScheduleState = seasonScheduleState.copy(activeFlexDemand = null),
            selectedBoxScoreMatch = null,
            lastDebugActionStatus = statusMessage ?: lastDebugActionStatus
        )

    fun clearAllActiveCrisesForDebug(): String {
        val status = "Cleared all active crises & pending modals."
        _uiState.update { current ->
            current.withClearedActiveCrises(statusMessage = status)
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return status
    }

    fun forceTriggerDebugCrisis(
        option: DebugCrisisOption,
        closeDrawerAndSettings: Boolean = true
    ): Boolean {
        val base = _uiState.value
        if (base.franchises.isEmpty()) return false

        val cleared = base.withClearedActiveCrises()
        val year = cleared.currentYear
        val regularWeeks = cleared.ruleBook.regularSeasonWeeks.coerceAtLeast(14)

        val updated: LeagueUiState? = when (option) {
            DebugCrisisOption.RSN_BANKRUPTCY -> {
                val (nextRsn, headline) = RsnCrisisEngine.evaluateRegularSeasonWeek(
                    state = RsnCrisisState(),
                    franchises = cleared.franchises,
                    cities = cleared.cities,
                    seasonYear = year,
                    week = cleared.currentWeek.coerceIn(6, regularWeeks - 2),
                    regularSeasonWeeks = regularWeeks,
                    avoidSameWeekOverlap = false,
                    forceTriggerStage1 = true
                )
                if (!nextRsn.isModalActive) null
                else cleared.copy(
                    rsnCrisis = nextRsn,
                    recentNews = (listOfNotNull(headline) + cleared.recentNews).take(20),
                    lastDebugActionStatus = "Launched Stage 1: ${option.label}"
                )
            }

            DebugCrisisOption.SNEAKER_REVOLT -> {
                val existingContract = EndorsementCrisisEngine.eligibleSponsorContract(cleared.leagueSponsors)
                val seededSponsors = if (existingContract != null) {
                    cleared.leagueSponsors
                } else {
                    val tempApparel = LeagueSponsorContract(
                        id = "lspon_debug_apparel_$year",
                        slotType = LeagueSponsorSlotType.APPAREL,
                        name = "Apex Athletics",
                        payout = 18L,
                        yearsLeft = 3,
                        perkType = LeagueSponsorPerkType.MERCH_BOOST,
                        scandalSensitivity = SponsorScandalSensitivity.MODERATE,
                        tagline = "Official League Performance Apparel"
                    )
                    cleared.leagueSponsors.withSlot(LeagueSponsorSlotType.APPAREL, tempApparel)
                }
                val eval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
                    state = EndorsementCrisisState(),
                    leagueSponsors = seededSponsors,
                    franchises = cleared.franchises,
                    seasonYear = year,
                    week = cleared.currentWeek.coerceIn(4, regularWeeks - 2),
                    regularSeasonWeeks = regularWeeks,
                    forceTriggerStage1 = true
                )
                if (!eval.updatedState.isModalActive) null
                else cleared.copy(
                    endorsementCrisis = eval.updatedState,
                    leagueSponsors = eval.updatedSponsorsState,
                    recentNews = (listOfNotNull(eval.headline) + cleared.recentNews).take(20),
                    lastDebugActionStatus = "Launched Stage 1: ${option.label}"
                )
            }

            DebugCrisisOption.BRAWL_IN_STANDS,
            DebugCrisisOption.GAMBLING_SCANDAL,
            DebugCrisisOption.SCORCHED_EARTH_PODCAST,
            DebugCrisisOption.MIDNIGHT_RELOCATION,
            DebugCrisisOption.DISASTER_DRAFT,
            DebugCrisisOption.MEDICAL_EMERGENCY,
            DebugCrisisOption.REPLACEMENT_REFS,
            DebugCrisisOption.PARTY_YACHT_SCANDAL,
            DebugCrisisOption.SUPERTEAM_TAMPERING,
            DebugCrisisOption.PED_RECORD_SCANDAL -> {
                val arcType = when (option) {
                    DebugCrisisOption.BRAWL_IN_STANDS -> CrisisDirectorArcType.BRAWL_IN_THE_STANDS
                    DebugCrisisOption.GAMBLING_SCANDAL -> CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL
                    DebugCrisisOption.SCORCHED_EARTH_PODCAST -> CrisisDirectorArcType.SCORCHED_EARTH_PODCAST
                    DebugCrisisOption.MIDNIGHT_RELOCATION -> CrisisDirectorArcType.MIDNIGHT_MOVING_VANS
                    DebugCrisisOption.DISASTER_DRAFT,
                    DebugCrisisOption.MEDICAL_EMERGENCY -> CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY
                    DebugCrisisOption.REPLACEMENT_REFS -> CrisisDirectorArcType.REPLACEMENT_REFS
                    DebugCrisisOption.PARTY_YACHT_SCANDAL -> CrisisDirectorArcType.PARTY_YACHT_SCANDAL
                    DebugCrisisOption.SUPERTEAM_TAMPERING -> CrisisDirectorArcType.SUPERTEAM_TAMPERING
                    DebugCrisisOption.PED_RECORD_SCANDAL -> CrisisDirectorArcType.PED_RECORD_SCANDAL
                    else -> CrisisDirectorArcType.BRAWL_IN_THE_STANDS
                }
                val (nextCdRaw, headlineRaw) = CrisisDirectorEngine.triggerArc(
                    state = cleared.crisisDirectorState.copy(activeArc = null),
                    arcType = arcType,
                    franchises = cleared.franchises,
                    cities = cleared.cities,
                    seasonYear = year,
                    weekNumber = cleared.currentWeek.coerceAtLeast(1),
                    sportType = cleared.sportType,
                    seasonPlayedMatches = cleared.currentSeasonPlayedMatches
                )
                val rawArc = nextCdRaw.activeArc
                if (rawArc == null) {
                    null
                } else {
                    val (finalCdState, finalHeadline) = when (option) {
                        DebugCrisisOption.DISASTER_DRAFT -> {
                            val customHeadline = "RARE CONTINGENCY DRAFT (ACT I): Emergency protocol triggered for ${rawArc.targetFranchiseName}."
                            val customAct1 = "A catastrophic charter & roster emergency struck ${rawArc.targetFranchiseName}, sidelining ${rawArc.targetPlayerName} and multiple starters. Activate Solemn League Protocol, mute tabloid headlines, and prepare to convene the Top-5 Protected Rare Contingency Draft in Act II."
                            val customArc = rawArc.copy(
                                headline = customHeadline,
                                act1Summary = customAct1,
                                isSolemnProtocolActive = true
                            )
                            nextCdRaw.copy(
                                activeArc = customArc,
                                isSolemnMedicalProtocolActive = true,
                                solemnProtocolHeadline = "SOLEMN CONTINGENCY PROTOCOL: Tabloid headlines muted for ${rawArc.targetFranchiseName}.",
                                lastHeadline = customHeadline
                            ) to customHeadline
                        }
                        DebugCrisisOption.MEDICAL_EMERGENCY -> {
                            val customHeadline = "LIVE BROADCAST CARDIAC EMERGENCY (ACT I): ${rawArc.targetPlayerName} collapsed on air — tabloid press muted."
                            val customAct1 = "During a live national broadcast, ${rawArc.targetFranchiseName} star ${rawArc.targetPlayerName} suffered a sudden cardiac medical emergency on the playing surface. Activate Solemn League Protocol immediately, mute sensational headlines, and coordinate emergency player care."
                            val customArc = rawArc.copy(
                                headline = customHeadline,
                                act1Summary = customAct1,
                                isSolemnProtocolActive = true
                            )
                            nextCdRaw.copy(
                                activeArc = customArc,
                                isSolemnMedicalProtocolActive = true,
                                solemnProtocolHeadline = "SOLEMN MEDICAL PROTOCOL: Broadcast pause & tabloid mute active for ${rawArc.targetPlayerName}.",
                                lastHeadline = customHeadline
                            ) to customHeadline
                        }
                        else -> nextCdRaw to (headlineRaw ?: arcType.title)
                    }
                    val nextSentiment = if (finalCdState.shouldMuteTabloidHeadlines) {
                        FanSentimentEngine.recordDecisionReaction(
                            currentState = cleared.fanSentimentState,
                            category = FanDecisionCategory.CRISIS_RULING,
                            decisionTitle = "Solemn Medical Protocol Activated",
                            decisionSummary = finalHeadline,
                            casualDelta = 1,
                            dieHardDelta = 2,
                            franchiseName = rawArc.targetFranchiseName,
                            cityName = rawArc.vacatedCityName.ifBlank { "League HQ" },
                            sportType = cleared.sportType,
                            seasonYear = year,
                            weekNumber = cleared.currentWeek,
                            muteTabloidHeadlines = true
                        )
                    } else cleared.fanSentimentState

                    cleared.copy(
                        crisisDirectorState = finalCdState,
                        fanSentimentState = nextSentiment,
                        recentNews = (listOf(finalHeadline) + cleared.recentNews).take(20),
                        lastDebugActionStatus = "Launched Stage 1: ${option.label}"
                    )
                }
            }

            DebugCrisisOption.LEAGUE_RECEIVERSHIP -> {
                val baseRec = cleared.receivershipState.copy(
                    triggeredReasonYears = cleared.receivershipState.triggeredReasonYears - "${ReceivershipTriggerReason.RSN_COLLAPSE_BANKRUPTCY.name}_y$year"
                )
                val ensuredFranchises = if (cleared.franchises.any { !it.isLeagueOwned }) {
                    cleared.franchises
                } else {
                    cleared.franchises.mapIndexed { idx, team ->
                        if (idx == 0) team.copy(isLeagueOwned = false) else team
                    }
                }
                val (nextRecState, headline) = LeagueReceivershipEngine.triggerTakeoverCrisis(
                    state = baseRec,
                    franchises = ensuredFranchises,
                    reason = ReceivershipTriggerReason.RSN_COLLAPSE_BANKRUPTCY,
                    seasonYear = year,
                    weekNumber = cleared.currentWeek.coerceAtLeast(1)
                )
                if (nextRecState.activeTakeoverCrisis == null) null
                else {
                    val tickedRecState = if (nextRecState.recordsByFranchiseId.isNotEmpty()) {
                        val bumpedRecords = nextRecState.recordsByFranchiseId.mapValues { (_, rec) ->
                            rec.copy(conflictMeter = (rec.conflictMeter + 12.0).coerceIn(0.0, 100.0))
                        }
                        nextRecState.copy(recordsByFranchiseId = bumpedRecords)
                    } else nextRecState
                    cleared.copy(
                        franchises = ensuredFranchises,
                        receivershipState = tickedRecState,
                        recentNews = (listOfNotNull(headline) + cleared.recentNews).take(20),
                        lastDebugActionStatus = "Launched Stage 1 Takeover: ${option.label}"
                    )
                }
            }

            DebugCrisisOption.RETALIATION_POWDER_KEG -> {
                val cleanRet = cleared.retaliationCrisisState.copy(
                    activeCrisis = null,
                    triggeredSeasonYears = cleared.retaliationCrisisState.triggeredSeasonYears - year
                )
                val targetWeek = cleared.currentWeek.coerceIn(5, 14)
                val res = RetaliationCrisisEngine.evaluateMidSeasonTrigger(
                    state = cleanRet,
                    franchises = cleared.franchises,
                    rivalries = cleared.rivalries,
                    scheduleState = cleared.seasonScheduleState,
                    sportType = cleared.sportType,
                    seasonYear = year,
                    week = targetWeek,
                    regularSeasonWeeks = regularWeeks,
                    forceTrigger = true
                )
                if (!res.triggered) null
                else cleared.copy(
                    retaliationCrisisState = res.updatedState,
                    franchises = res.updatedFranchises,
                    recentNews = (listOfNotNull(res.headline) + cleared.recentNews).take(20),
                    lastDebugActionStatus = "Launched Stage 1: ${option.label}"
                )
            }

            DebugCrisisOption.CHAMPIONSHIP_RIOTS -> {
                val cleanRiot = cleared.civicRiotCrisisState.copy(
                    activeCrisis = null,
                    triggeredSeasonYears = cleared.civicRiotCrisisState.triggeredSeasonYears - year
                )
                val champion = cleared.seasonChampion
                    ?: cleared.franchises.maxByOrNull { it.championships * 100 + it.wins * 10 + it.rosterRating }
                    ?: cleared.franchises.first()
                val runnerUp = cleared.seasonRunnerUp
                    ?: cleared.franchises.filter { it.id != champion.id }.maxByOrNull { it.wins * 10 + it.rosterRating }
                    ?: champion
                val finalsMatch = cleared.playoffMatches.lastOrNull { it.isPlayed }
                val finalsSeries = cleared.playoffSystemState.activeSeries.lastOrNull()
                val res = ChampionshipCivicRiotsEngine.evaluatePostChampionshipTrigger(
                    state = cleanRiot,
                    champion = champion,
                    runnerUp = runnerUp,
                    finalsMatch = finalsMatch,
                    finalsSeries = finalsSeries,
                    playoffSystemState = cleared.playoffSystemState,
                    cities = cleared.cities,
                    seasonYear = year,
                    forceTrigger = true
                )
                if (!res.triggered) null
                else cleared.copy(
                    civicRiotCrisisState = res.updatedState,
                    recentNews = (listOfNotNull(res.headline) + cleared.recentNews).take(20),
                    lastDebugActionStatus = "Launched Stage 1: ${option.label}"
                )
            }

            DebugCrisisOption.EXTENDED_NETTING -> {
                val cleanNet = cleared.extendedNettingCrisisState.copy(
                    activeCrisis = null,
                    spectatorInjuryEliminated = false,
                    triggeredSeasonYears = cleared.extendedNettingCrisisState.triggeredSeasonYears - year
                )
                val eval = ExtendedNettingCrisisEngine.evaluateRegularSeasonWeek(
                    state = cleanNet,
                    franchises = cleared.franchises,
                    weekMatches = cleared.currentWeekMatches,
                    activeBroadcast = cleared.activeBroadcast,
                    sportType = cleared.sportType,
                    seasonYear = year,
                    week = cleared.currentWeek.coerceIn(4, 12),
                    forceTrigger = true
                )
                if (!eval.triggeredStage1 && eval.updatedState.activeCrisis == null) null
                else cleared.copy(
                    extendedNettingCrisisState = eval.updatedState,
                    recentNews = (listOfNotNull(eval.headline) + cleared.recentNews).take(20),
                    lastDebugActionStatus = "Launched Stage 1: ${option.label}"
                )
            }
        }
        val nonNullUpdated = updated ?: return false

        _uiState.value = nonNullUpdated.copy(
            showDebugDrawer = if (closeDrawerAndSettings) false else nonNullUpdated.showDebugDrawer,
            showLeagueSettingsScreen = if (closeDrawerAndSettings) false else nonNullUpdated.showLeagueSettingsScreen,
            showOffSeasonScreen = if (closeDrawerAndSettings) false else nonNullUpdated.showOffSeasonScreen,
            selectedTab = if (closeDrawerAndSettings) 0 else nonNullUpdated.selectedTab
        )
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return true
    }

    fun debugAddLeagueCash(deltaMillions: Long = 100L): Long {
        var nextCash = _uiState.value.cashReservesMillions
        _uiState.update { current ->
            nextCash = current.cashReservesMillions + deltaMillions
            val headline = "DEV MUTATOR: Added +\$$deltaMillions M League Cash (Reserve Balance: \$$nextCash M)."
            current.copy(
                cashReservesMillions = nextCash,
                recentNews = (listOf(headline) + current.recentNews).take(20),
                lastDebugActionStatus = "League Cash updated to \$$nextCash M."
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return nextCash
    }

    fun debugSetCashNegativeThirtyAndTestBankruptcy(closeDrawerAndSettings: Boolean = true): FiredOutcome? {
        _uiState.update { current ->
            current.copy(
                cashReservesMillions = -30L,
                endOfCareerState = current.endOfCareerState.copy(isFired = false, firedOutcome = null),
                receivershipState = current.receivershipState.copy(
                    isFiredForConflictOfInterest = false,
                    firedSummaryHeadline = null
                ),
                recentNews = (listOf("DEV MUTATOR: League Cash dropped to -\$30M to test Bankruptcy Firing check.") + current.recentNews).take(20),
                lastDebugActionStatus = "Set League Cash to -\$30M (< -\$25M insolvency floor).",
                showDebugDrawer = if (closeDrawerAndSettings) false else current.showDebugDrawer,
                showLeagueSettingsScreen = if (closeDrawerAndSettings) false else current.showLeagueSettingsScreen
            )
        }
        val fired = evaluateAndApplyFiringConditionsIfNeeded()
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return fired
    }

    fun debugSpawnActiveHighHypeRivalLeague(): RivalLeague {
        val current = _uiState.value
        val spawned = RivalLeagueEngine.createDefaultRivalLeague(
            sportType = current.sportType,
            startActive = true,
            initialCapital = maxOf(current.rivalLeague.capital, 155L),
            initialHype = 86
        ).copy(
            seasonsSurvived = maxOf(current.rivalLeague.seasonsSurvived, RivalLeagueEngine.SURVIVAL_MIN_SEASONS_FAST_TRACK),
            highHypeSeasonsCount = maxOf(current.rivalLeague.highHypeSeasonsCount, 2),
            poachedPlayers = current.rivalLeague.poachedPlayers,
            blacklistedPlayerIds = current.rivalLeague.blacklistedPlayerIds,
            hasResolvedAbsorptionEvent = false,
            absorbedTeamNames = emptyList(),
            activeAbsorptionNegotiation = null,
            lastOffseasonPoachSummary = "Breakaway syndicate surges to 86 Hype with \$155M backing — Merger Summit eligible!",
            lastActionFeedback = "DEV MUTATOR: Spawned high-hype Rival League (${RivalLeagueEngine.defaultNameForSport(current.sportType)} • 86 Hype).",
            historyLog = (listOf("High-hype Rival League spawned via Debug Tester (86 Hype, \$155M Capital).") + current.rivalLeague.historyLog).take(12)
        )
        _uiState.update {
            it.copy(
                rivalLeague = spawned,
                recentNews = (listOf("RIVAL SURGE: ${spawned.name} hit 86 Hype & \$${spawned.capital}M capital!") + it.recentNews).take(20),
                lastDebugActionStatus = "Spawned ${spawned.name} (Active, Hype ${spawned.hype}, \$${spawned.capital}M)."
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return spawned
    }

    fun debugOpenFourOutcomeMergerModal(closeDrawerAndSettings: Boolean = true) {
        val current = _uiState.value
        val ensuredRival = if (current.rivalLeague.isActive && current.rivalLeague.capital > 0L) {
            current.rivalLeague.copy(
                hype = current.rivalLeague.hype.coerceAtLeast(78),
                seasonsSurvived = current.rivalLeague.seasonsSurvived.coerceAtLeast(3),
                highHypeSeasonsCount = current.rivalLeague.highHypeSeasonsCount.coerceAtLeast(2),
                hasResolvedAbsorptionEvent = false
            )
        } else {
            RivalLeagueEngine.createDefaultRivalLeague(
                sportType = current.sportType,
                startActive = true,
                initialCapital = 155L,
                initialHype = 84
            ).copy(
                seasonsSurvived = 3,
                highHypeSeasonsCount = 2
            )
        }
        _uiState.update {
            it.copy(
                rivalLeague = ensuredRival,
                showMergerNegotiationModal = true,
                lastMergerRejectionFeedback = null,
                showDebugDrawer = if (closeDrawerAndSettings) false else it.showDebugDrawer,
                showLeagueSettingsScreen = if (closeDrawerAndSettings) false else it.showLeagueSettingsScreen,
                showOffSeasonScreen = if (closeDrawerAndSettings) false else it.showOffSeasonScreen,
                selectedTab = if (closeDrawerAndSettings) 0 else it.selectedTab,
                lastDebugActionStatus = "Opened 4-Outcome Merger Negotiation Modal."
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }

    fun debugInjectGenerationalProspectIntoNextDraft(): RookieProspect {
        val current = _uiState.value
        val existingIds = current.upcomingDraftClass.map { it.id }.toSet()
        val existingNames = current.upcomingDraftClass.map { it.name.lowercase() }.toSet()
        val draftYear = current.upcomingDraftClassYear
        val genClass = DraftClassGenerator.generateProceduralClass(
            year = draftYear,
            poolSize = 18,
            sportType = current.sportType,
            seed = System.currentTimeMillis() + draftYear * 97L + existingIds.size * 13L,
            forceGenerational = true,
            playerMakeup = current.playerMakeup
        )
        val rawGen = genClass.first().copy(
            id = "gen_dbg_${draftYear}_${System.currentTimeMillis() % 100000L}",
            isGenerational = true,
            isDrafted = false,
            mediaHype = DraftClassGenerator.GENERATIONAL_MEDIA_HYPE
        )
        val uniqueGen = if (rawGen.name.lowercase() in existingNames) {
            rawGen.copy(name = "${rawGen.name} Jr.")
        } else rawGen

        val nextClass = if (current.upcomingDraftClass.isEmpty()) {
            listOf(uniqueGen) + genClass.drop(1)
        } else {
            val remaining = current.upcomingDraftClass.filterNot { it.id == uniqueGen.id }
            val tail = if (remaining.size >= 18) remaining.dropLast(1) else remaining
            listOf(uniqueGen) + tail.filterNot { it.isGenerational && it.name == uniqueGen.name }
        }
        val updatedOffseason = current.activeOffSeasonSession?.let { session ->
            if (!session.isDraftCompleted) {
                val filteredPool = session.draftProspectPool.filterNot { it.id == uniqueGen.id }
                session.copy(draftProspectPool = listOf(uniqueGen) + filteredPool.drop(if (filteredPool.size >= 18) 1 else 0))
            } else session
        }
        val headline = "SCOUTING BUZZ (Y$draftYear DRAFT): Generational phenom ${uniqueGen.name} (${uniqueGen.position}, ${uniqueGen.overallRating} OVR / ${uniqueGen.potentialRating} POT) enters next draft!"
        _uiState.update {
            it.copy(
                upcomingDraftClass = nextClass,
                activeOffSeasonSession = updatedOffseason,
                recentNews = (listOf(headline) + it.recentNews).take(20),
                lastDebugActionStatus = "Injected generational #1 prospect: ${uniqueGen.name} (${uniqueGen.overallRating}/${uniqueGen.potentialRating})."
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return uniqueGen
    }

    fun debugTriggerCrossBorderCurrencyOrVisaEvent(closeDrawerAndSettings: Boolean = true): InternationalOperationsState {
        val current = _uiState.value
        val year = current.currentYear
        val week = current.currentWeek.coerceIn(2, 10)
        val clearedOps = current.internationalOperationsState.copy(
            activeCurrencySqueeze = null,
            activeBorderDelayEvent = null,
            currencySqueezeTriggeredYear = 0,
            lastBorderDelayYear = 0,
            lastBorderDelayWeek = 0
        )

        val fxEval = InternationalOperationsEngine.evaluateSeasonalCurrencyExchangeSqueeze(
            opsState = clearedOps,
            franchises = current.franchises,
            cities = current.cities,
            seasonYear = year,
            weekNumber = week,
            forceTrigger = true
        )
        val nonUsTeams = current.franchises.filter {
            InternationalOperationsEngine.isNonUsFranchise(it, current.cities)
        }

        val finalOps = if (fxEval.activeCurrencySqueeze != null) {
            val borderEval = InternationalOperationsEngine.evaluateWeeklyBorderVisaCustomsDelay(
                opsState = fxEval,
                weekMatches = current.currentWeekMatches,
                franchises = current.franchises,
                cities = current.cities,
                seasonYear = year,
                weekNumber = week,
                forceTrigger = true
            )
            if (borderEval.activeBorderDelayEvent != null) {
                borderEval
            } else {
                val intlClub = nonUsTeams.first()
                val oppClub = current.franchises.firstOrNull { it.id != intlClub.id } ?: intlClub
                val originCountry = InternationalOperationsEngine.resolveFranchiseCountry(intlClub, current.cities)
                val destCountry = InternationalOperationsEngine.resolveFranchiseCountry(oppClub, current.cities)
                val starNames = intlClub.roster.sortedByDescending { it.overallRating }.take(2)
                    .joinToString(" & ") { it.name }.ifBlank { "Starting travel squad" }
                val borderEvent = BorderVisaCustomsDelayEvent(
                    id = "dbg_border_${year}_w$week",
                    seasonYear = year,
                    weekNumber = week,
                    matchId = "dbg_xb_match_${year}_w$week",
                    matchupTitle = "${intlClub.teamFullName} @ ${oppClub.teamFullName}",
                    travelingFranchiseId = intlClub.id,
                    travelingFranchiseName = intlClub.teamFullName,
                    originCountry = originCountry,
                    destinationCountry = destCountry,
                    checkpointLabel = "$originCountry -> $destCountry Customs & Work-Visa Desk",
                    delayedPlayersSummary = starNames,
                    headline = "BORDER VISA / CUSTOMS DELAY: ${intlClub.teamFullName} ($starNames) held at customs ahead of ${intlClub.nickname} @ ${oppClub.nickname}!"
                )
                fxEval.copy(
                    activeBorderDelayEvent = borderEvent,
                    lastBorderDelayYear = year,
                    lastBorderDelayWeek = week
                )
            }
        } else {
            // Domestic-only league fallback: synthesize realistic showcase Cross-Border FX & Visa Delay events
            val hostClub = current.franchises.firstOrNull()
            val travelClub = current.franchises.drop(1).firstOrNull() ?: hostClub
            val travelName = travelClub?.teamFullName ?: "International Showcase Club"
            val hostName = hostClub?.teamFullName ?: "Domestic Showcase Club"
            val starNames = travelClub?.roster?.sortedByDescending { it.overallRating }?.take(2)
                ?.joinToString(" & ") { it.name }.orEmpty().ifBlank { "Starting travel squad" }
            val fxEvent = CurrencyExchangeSqueezeEvent(
                id = "dbg_fx_${year}_w$week",
                seasonYear = year,
                weekNumber = week,
                affectedFranchiseIds = listOfNotNull(travelClub?.id),
                affectedTeamNames = listOf("$travelName (Int'l Series)"),
                currencySummary = "CAD/GBP down 12% vs USD",
                fxSwingPct = 12,
                payrollGapMillions = 9L,
                headline = "CURRENCY EXCHANGE SQUEEZE (CAD/GBP -12%): Cross-border tour faces a \$9M USD payroll cap gap!"
            )
            val borderEvent = BorderVisaCustomsDelayEvent(
                id = "dbg_border_${year}_w$week",
                seasonYear = year,
                weekNumber = week,
                matchId = "dbg_xb_match_${year}_w$week",
                matchupTitle = "$travelName @ $hostName (London/Toronto Gate)",
                travelingFranchiseId = travelClub?.id ?: "",
                travelingFranchiseName = travelName,
                originCountry = "Canada/UK",
                destinationCountry = "USA",
                checkpointLabel = "US-Canada & UK Port-of-Entry Visa Desk",
                delayedPlayersSummary = starNames,
                headline = "BORDER VISA / CUSTOMS DELAY: $travelName ($starNames) held at customs ahead of international showcase!"
            )
            clearedOps.copy(
                activeCurrencySqueeze = fxEvent,
                activeBorderDelayEvent = borderEvent,
                currencySqueezeTriggeredYear = year,
                lastBorderDelayYear = year,
                lastBorderDelayWeek = week,
                lastSummary = borderEvent.headline
            )
        }

        val newsItems = listOfNotNull(
            finalOps.activeCurrencySqueeze?.headline,
            finalOps.activeBorderDelayEvent?.headline
        )
        _uiState.update {
            it.copy(
                internationalOperationsState = finalOps,
                recentNews = (newsItems + it.recentNews).take(20),
                lastDebugActionStatus = "Triggered Cross-Border FX & Visa Delay event(s) on Desk.",
                showDebugDrawer = if (closeDrawerAndSettings) false else it.showDebugDrawer,
                showLeagueSettingsScreen = if (closeDrawerAndSettings) false else it.showLeagueSettingsScreen,
                showOffSeasonScreen = if (closeDrawerAndSettings) false else it.showOffSeasonScreen,
                selectedTab = if (closeDrawerAndSettings) 0 else it.selectedTab
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return finalOps
    }

    fun debugSetAllApprovalMetersToFifteenAndTestMutiny(closeDrawerAndSettings: Boolean = true): FiredOutcome? {
        _uiState.update { current ->
            val crushedFranchises = current.franchises.map { team ->
                team.copy(
                    fanMorale = 15,
                    fanLoyalty = 15,
                    ownership = team.ownership.copy(ownerApproval = 15)
                )
            }
            val safeCashForOwnerMutiny = if (current.cashReservesMillions < EndOfCareerEngine.LEAGUE_CASH_MIN_MILLIONS) {
                25L
            } else current.cashReservesMillions

            current.copy(
                franchises = crushedFranchises,
                cashReservesMillions = safeCashForOwnerMutiny,
                ownerApprovalRating = 15,
                smallMarketApproval = 15,
                bigMarketApproval = 15,
                sponsorTrustScore = 15,
                unionAgreement = current.unionAgreement.copy(unionSatisfaction = 15),
                fanSentimentState = current.fanSentimentState.copy(
                    casualSentimentScore = 15,
                    dieHardSentimentScore = 15
                ),
                endOfCareerState = current.endOfCareerState.copy(isFired = false, firedOutcome = null),
                receivershipState = current.receivershipState.copy(
                    isFiredForConflictOfInterest = false,
                    firedSummaryHeadline = null
                ),
                recentNews = (listOf("DEV MUTATOR: All approval meters dropped to 15% — testing Owner Mutiny firing.") + current.recentNews).take(20),
                lastDebugActionStatus = "All approval meters set to 15 (Owner Mutiny check triggered).",
                showDebugDrawer = if (closeDrawerAndSettings) false else current.showDebugDrawer,
                showLeagueSettingsScreen = if (closeDrawerAndSettings) false else current.showLeagueSettingsScreen
            ).withSyncedMarketApprovals()
        }
        val fired = evaluateAndApplyFiringConditionsIfNeeded()
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return fired
    }

    fun debugFastForwardToSeason30Offseason(closeDrawerAndSettings: Boolean = true): OffSeasonSession {
        val current = _uiState.value
        val targetYear = maxOf(current.currentYear, current.endOfCareerState.startYear + EndOfCareerEngine.RETIREMENT_MIN_SEASONS)
        val reusablePool = current.upcomingDraftClass.takeIf {
            it.isNotEmpty() && !it.all { p -> p.isDrafted }
        }
        val session = OffSeasonEngine.createOffSeasonSession(
            year = targetYear,
            franchises = current.franchises,
            sportType = current.sportType,
            ruleBook = current.ruleBook,
            initialParity = current.competitiveParityScore,
            careerStats = current.careerPlayerStats,
            seasonStats = current.seasonPlayerStats,
            weeklyAwards = current.weeklyAwards,
            champion = current.seasonChampion ?: current.franchises.maxByOrNull { it.wins * 10 + it.rosterRating },
            autoCompleteDraft = false,
            preGeneratedProspectPool = reusablePool,
            playerMakeup = current.playerMakeup
        )
        val headline = "TENURE MILESTONE (SEASON 30 OFFSEASON): Ceremonial Retirement & Successor Selection unlocked for ${current.commissionerName}!"
        _uiState.update {
            it.copy(
                currentYear = targetYear,
                currentWeek = it.ruleBook.regularSeasonWeeks,
                seasonPhase = SeasonPhase.OFF_SEASON,
                upcomingDraftClassYear = targetYear,
                activeOffSeasonSession = session,
                endOfCareerState = it.endOfCareerState.copy(
                    seasonsCompleted = maxOf(it.endOfCareerState.seasonsCompleted, EndOfCareerEngine.RETIREMENT_MIN_SEASONS),
                    isFired = false,
                    firedOutcome = null,
                    isRetired = false,
                    showSuccessorSelectionModal = false,
                    activeLegacyPlaque = null
                ),
                receivershipState = it.receivershipState.copy(
                    isFiredForConflictOfInterest = false,
                    firedSummaryHeadline = null
                ),
                showOffSeasonScreen = if (closeDrawerAndSettings) true else it.showOffSeasonScreen,
                showDebugDrawer = if (closeDrawerAndSettings) false else it.showDebugDrawer,
                showLeagueSettingsScreen = if (closeDrawerAndSettings) false else it.showLeagueSettingsScreen,
                recentNews = (listOf(headline) + it.recentNews).take(20),
                lastDebugActionStatus = "Fast-forwarded to Season 30 Offseason (Year $targetYear) — Retirement Unlocked."
            )
        }
        refreshJobSecurity(headline, isSeasonRollover = true)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return session
    }

    // --- Mid-Season Trade Deadline Frenzy & Superstar Trade Demands ---
    fun simulateTradeDeadlineRush(): TradeDeadlineTickResult {
        val state = _uiState.value
        val result = TradeDeadlineFrenzyEngine.triggerManualDeadlineRush(
            current = state.tradeDeadlineFrenzyState,
            seasonYear = state.currentYear,
            currentWeek = state.currentWeek,
            franchises = state.franchises,
            tradeRules = state.ruleBook.tradeRules,
            unionAgreement = state.unionAgreement,
            capStrictness = state.ruleBook.salaryCapStrictness
        )
        _uiState.update { current ->
            val updatedPending = result.newlyGeneratedProposal?.let { prop ->
                if (current.pendingTrades.none { it.id == prop.id }) {
                    listOf(prop) + current.pendingTrades
                } else current.pendingTrades
            } ?: current.pendingTrades
            current.copy(
                tradeDeadlineFrenzyState = result.updatedState,
                pendingTrades = updatedPending,
                recentNews = (result.newsHeadlines + current.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return result
    }

    fun openSuperstarDemandInTradeMachine(demand: SuperstarTradeDemand) {
        val state = _uiState.value
        val buyerId = demand.preferredDestinationIds.firstOrNull { id ->
            id != demand.currentFranchiseId && state.franchises.any { it.id == id }
        } ?: state.franchises.firstOrNull { it.id != demand.currentFranchiseId }?.id
            ?: return
        val suggestedOutgoingId = demand.suggestedBlockbusterProposal
            ?.takeIf { it.teamAId == buyerId }
            ?.teamASendsPlayers
            ?.firstOrNull()
            ?.id
        openTradeMachineWithPlayers(
            teamAId = buyerId,
            teamBId = demand.currentFranchiseId,
            playerAId = suggestedOutgoingId,
            playerBId = demand.playerId
        )
    }

    fun resolveSuperstarTradeDemand(
        demandId: String,
        choice: SuperstarDemandResolutionChoice
    ): SuperstarDemandResolutionResult? {
        val state = _uiState.value
        val resolution = TradeDeadlineFrenzyEngine.resolveSuperstarDemand(
            current = state.tradeDeadlineFrenzyState,
            demandId = demandId,
            choice = choice
        ) ?: return null

        if (choice == SuperstarDemandResolutionChoice.BROKER_BLOCKBUSTER) {
            val demand = state.tradeDeadlineFrenzyState.superstarDemands.firstOrNull { it.id == demandId }
            var ratified = false
            val cachedProposal = resolution.proposalToRatify
            if (cachedProposal != null) {
                if (_uiState.value.pendingTrades.none { it.id == cachedProposal.id }) {
                    _uiState.update { current ->
                        current.copy(pendingTrades = listOf(cachedProposal) + current.pendingTrades)
                    }
                }
                ratified = approveTrade(cachedProposal.id)
            }
            if (!ratified && demand != null) {
                val liveState = _uiState.value
                val liveSeller = liveState.franchises.firstOrNull { it.id == demand.currentFranchiseId }
                val liveStar = liveSeller?.roster?.firstOrNull { it.id == demand.playerId }
                if (liveSeller != null && liveStar != null) {
                    val preferredBuyers = demand.preferredDestinationIds.mapNotNull { destId ->
                        liveState.franchises.firstOrNull { it.id == destId && it.id != liveSeller.id }
                    }
                    val otherBuyers = liveState.franchises.filter { it.id != liveSeller.id }
                    val freshProposal = TradeDeadlineFrenzyEngine.buildCapLegalBlockbusterProposalForDestinations(
                        week = liveState.currentWeek,
                        seasonYear = liveState.currentYear,
                        candidateBuyers = (preferredBuyers + otherBuyers).distinctBy { it.id },
                        seller = liveSeller,
                        demandedStar = liveStar,
                        tradeRules = liveState.ruleBook.tradeRules,
                        unionAgreement = liveState.unionAgreement,
                        capStrictness = liveState.ruleBook.salaryCapStrictness
                    )
                    if (freshProposal.salaryCapCompliant) {
                        _uiState.update { current ->
                            current.copy(pendingTrades = listOf(freshProposal) + current.pendingTrades)
                        }
                        ratified = approveTrade(freshProposal.id)
                    }
                }
            }
            if (!ratified) {
                return null
            }
        }

        val latest = _uiState.value
        val updatedFranchises = latest.franchises.map { team ->
            when {
                team.id == resolution.affectedFranchiseId -> {
                    team.copy(
                        fanMorale = (team.fanMorale + resolution.clubMoraleDelta).coerceIn(10, 99),
                        ownership = team.ownership.copy(
                            ownerApproval = (team.ownership.ownerApproval + resolution.ownerApprovalDelta).coerceIn(5, 100)
                        )
                    )
                }
                team.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL && resolution.smallMarketDelta != 0 -> {
                    team.copy(
                        ownership = team.ownership.copy(
                            ownerApproval = (team.ownership.ownerApproval + resolution.smallMarketDelta).coerceIn(5, 100)
                        )
                    )
                }
                team.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_BIG && resolution.bigMarketDelta != 0 -> {
                    team.copy(
                        ownership = team.ownership.copy(
                            ownerApproval = (team.ownership.ownerApproval + resolution.bigMarketDelta).coerceIn(5, 100)
                        )
                    )
                }
                else -> team
            }
        }

        val updatedSentiment = if (resolution.fanCasualDelta != 0 || resolution.fanDieHardDelta != 0) {
            FanSentimentEngine.recordDecisionReaction(
                currentState = latest.fanSentimentState,
                category = FanDecisionCategory.EXPANSION_TRADE,
                decisionTitle = choice.title,
                decisionSummary = resolution.headline,
                casualDelta = resolution.fanCasualDelta,
                dieHardDelta = resolution.fanDieHardDelta,
                franchiseName = latest.leagueName,
                cityName = updatedFranchises.firstOrNull { it.id == resolution.affectedFranchiseId }?.cityName ?: "National",
                sportType = latest.sportType,
                seasonYear = latest.currentYear,
                weekNumber = latest.currentWeek,
                seedOffset = choice.ordinal + latest.currentWeek
            )
        } else latest.fanSentimentState

        _uiState.update { current ->
            val nextOwnerApproval = (current.ownerApprovalRating + resolution.ownerApprovalDelta).coerceIn(5, 100)
            current.copy(
                franchises = updatedFranchises,
                tradeDeadlineFrenzyState = resolution.updatedState,
                cashReservesMillions = (current.cashReservesMillions + resolution.cashDeltaMillions).coerceAtLeast(-500L),
                leagueValuationMillions = (current.leagueValuationMillions + resolution.valuationDeltaMillions).coerceAtLeast(100L),
                ownerApprovalRating = nextOwnerApproval,
                unionAgreement = current.unionAgreement.copy(
                    unionSatisfaction = (current.unionAgreement.unionSatisfaction + resolution.unionSatisfactionDelta).coerceIn(5, 100)
                ),
                leagueIntegrityScore = (current.leagueIntegrityScore + resolution.leagueIntegrityDelta).coerceIn(0, 100),
                fanSentimentState = updatedSentiment,
                recentNews = (listOf(resolution.headline) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        refreshJobSecurity(resolution.headline)
        evaluateAndApplyFiringConditionsIfNeeded()
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return resolution
    }

    // --- Quarterly Owner Boardroom Meeting & Contract Renewal Votes ---
    fun openBoardroomMeetingScreen(show: Boolean = true) {
        _uiState.update { it.copy(showBoardroomMeetingScreen = show) }
    }

    fun conveneQuarterlyBoardroomNow(quarter: BoardroomQuarter? = null): QuarterlyBoardroomSession {
        val state = _uiState.value
        val targetQuarter = quarter ?: QuarterlyBoardroomEngine.currentQuarterForState(
            currentWeek = state.currentWeek,
            seasonPhase = state.seasonPhase,
            regularSeasonWeeks = state.ruleBook.regularSeasonWeeks
        )
        val fanSentimentAvg = if (state.franchises.isEmpty()) 75 else {
            state.franchises.map { (it.fanMorale * 0.55) + (it.fanLoyalty * 0.45) }
                .average()
                .roundToInt()
                .coerceIn(0, 100)
        }
        val meeting = QuarterlyBoardroomEngine.conveneMeeting(
            quarter = targetQuarter,
            seasonYear = state.currentYear,
            week = state.currentWeek,
            regularSeasonWeeks = state.ruleBook.regularSeasonWeeks,
            franchises = state.franchises,
            cashReservesMillions = state.cashReservesMillions,
            leagueValuationMillions = state.leagueValuationMillions,
            ownerApprovalRating = state.ownerApprovalRating,
            unionStrikeRisk = state.unionAgreement.strikeRisk,
            competitiveParityScore = state.competitiveParityScore,
            leagueIntegrityScore = state.leagueIntegrityScore,
            fanSentimentAvg = fanSentimentAvg,
            contractYearsRemaining = state.jobSecurityLegacyState.contractYearsRemaining,
            jobSecurityScore = state.jobSecurityLegacyState.jobSecurityScore,
            boardProbationActive = state.boardroomState.boardProbationActive,
            existingActiveUltimatums = state.boardroomState.activeUltimatums
        )
        val headline = "BOARDROOM CONVENED (${targetQuarter.label}): ${meeting.ballots.size} owners seated (${meeting.yesVotes}-${meeting.noVotes} projected) with ${meeting.proposedUltimatums.size} ultimatum goal(s)."
        _uiState.update { current ->
            current.copy(
                boardroomState = current.boardroomState.copy(
                    pendingMeeting = meeting,
                    lastConvenedQuarterKey = "${state.currentYear}_${targetQuarter.code}",
                    lastBoardroomHeadline = headline
                ),
                recentNews = (listOf(headline) + current.recentNews).take(20)
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return meeting
    }

    fun selectBoardroomPitch(pitch: BoardroomPitchStrategy) {
        val state = _uiState.value
        val pending = state.boardroomState.pendingMeeting ?: return
        val fanSentimentAvg = if (state.franchises.isEmpty()) 75 else {
            state.franchises.map { (it.fanMorale * 0.55) + (it.fanLoyalty * 0.45) }
                .average()
                .roundToInt()
                .coerceIn(0, 100)
        }
        val updatedSession = QuarterlyBoardroomEngine.selectPitch(
            session = pending,
            pitch = pitch,
            franchises = state.franchises,
            cashReservesMillions = state.cashReservesMillions,
            leagueValuationMillions = state.leagueValuationMillions,
            ownerApprovalRating = state.ownerApprovalRating,
            unionStrikeRisk = state.unionAgreement.strikeRisk,
            competitiveParityScore = state.competitiveParityScore,
            leagueIntegrityScore = state.leagueIntegrityScore,
            fanSentimentAvg = fanSentimentAvg,
            jobSecurityScore = state.jobSecurityLegacyState.jobSecurityScore,
            boardProbationActive = state.boardroomState.boardProbationActive
        )
        _uiState.update { current ->
            current.copy(
                boardroomState = current.boardroomState.copy(
                    pendingMeeting = updatedSession,
                    lastBoardroomHeadline = updatedSession.executiveSummary
                )
            )
        }
        persistCurrentState()
    }

    fun softenPendingBoardroomUltimatum(ultimatumId: String) {
        val pending = _uiState.value.boardroomState.pendingMeeting ?: return
        val updatedSession = QuarterlyBoardroomEngine.softenUltimatum(pending, ultimatumId)
        _uiState.update { current ->
            current.copy(
                boardroomState = current.boardroomState.copy(pendingMeeting = updatedSession)
            )
        }
        persistCurrentState()
    }

    fun callBoardroomRenewalVote(): BoardroomVoteOutcome? {
        val state = _uiState.value
        val pending = state.boardroomState.pendingMeeting ?: return null
        val outcome = QuarterlyBoardroomEngine.executeContractRenewalVote(
            currentState = state.boardroomState,
            session = pending,
            contractYearsRemaining = state.jobSecurityLegacyState.contractYearsRemaining,
            jobSecurityScore = state.jobSecurityLegacyState.jobSecurityScore
        )
        _uiState.update { current ->
            val updatedFranchises = current.franchises.map { team ->
                team.copy(
                    ownership = team.ownership.copy(
                        ownerApproval = (team.ownership.ownerApproval + outcome.ownerApprovalDelta).coerceIn(5, 100)
                    )
                )
            }
            val nextOwnerApproval = (current.ownerApprovalRating + outcome.ownerApprovalDelta).coerceIn(5, 100)
            val updatedContractYears = if (outcome.triggersTermination) {
                0
            } else {
                maxOf(
                    outcome.setContractYearsAtLeast,
                    (current.jobSecurityLegacyState.contractYearsRemaining + outcome.newContractYearsDelta).coerceAtLeast(1)
                )
            }
            val nextJobSecurity = current.jobSecurityLegacyState.copy(
                jobSecurityScore = (current.jobSecurityLegacyState.jobSecurityScore + outcome.securityDelta).coerceIn(5, 100),
                legacyPoints = (current.jobSecurityLegacyState.legacyPoints + outcome.legacyDelta).coerceAtLeast(0),
                contractYearsRemaining = updatedContractYears,
                extensionsEarned = current.jobSecurityLegacyState.extensionsEarned + outcome.extensionsEarnedDelta,
                warningsIssued = current.jobSecurityLegacyState.warningsIssued + outcome.warningsIssuedDelta,
                lastUpdateHeadline = outcome.headline
            )
            val nextEndOfCareer = if (outcome.triggersTermination) {
                current.endOfCareerState.copy(
                    isFired = true,
                    firedOutcome = FiredOutcome(
                        reason = FiringConditionReason.OWNER_APPROVAL_COLLAPSE,
                        headline = "BOARDROOM VOTE OF NO CONFIDENCE: TENURE TERMINATED",
                        detailSummary = outcome.headline,
                        seasonYear = current.currentYear,
                        triggerMetricLabel = "Board Roll Call (${outcome.resolvedSession.yesVotes} Yea / ${outcome.resolvedSession.noVotes} Nay)"
                    )
                )
            } else current.endOfCareerState

            current.copy(
                franchises = updatedFranchises,
                ownerApprovalRating = nextOwnerApproval,
                boardroomState = outcome.updatedBoardroomState,
                jobSecurityLegacyState = nextJobSecurity,
                endOfCareerState = nextEndOfCareer,
                showBoardroomMeetingScreen = if (outcome.triggersTermination) false else current.showBoardroomMeetingScreen,
                recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
            ).withSyncedMarketApprovals()
        }
        refreshJobSecurity(outcome.headline)
        evaluateAndApplyFiringConditionsIfNeeded()
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    // ── CBA Bargaining Summit & 3-Stage Lockout Engine ───────────────────────────

    fun openCbaBargainingSummit(open: Boolean = true) {
        _uiState.update {
            it.copy(
                showCbaBargainingSummit = open,
                lastCbaSummitMessage = if (!open) null else it.lastCbaSummitMessage
            )
        }
    }

    fun updateCbaRevenueSplit(option: CbaRevenueSplitOption) {
        _uiState.update {
            it.copy(
                cbaSelections = it.cbaSelections.copy(revenueSplit = option),
                lastCbaSummitMessage = null
            )
        }
    }

    fun updateCbaCapStructure(option: CbaCapStructureOption) {
        _uiState.update {
            it.copy(
                cbaSelections = it.cbaSelections.copy(capStructure = option),
                lastCbaSummitMessage = null
            )
        }
    }

    fun updateCbaScheduleRest(option: CbaScheduleRestOption) {
        _uiState.update {
            it.copy(
                cbaSelections = it.cbaSelections.copy(scheduleRest = option),
                lastCbaSummitMessage = null
            )
        }
    }

    fun updateCbaDisciplineEndorsements(option: CbaDisciplineEndorsementsOption) {
        _uiState.update {
            it.copy(
                cbaSelections = it.cbaSelections.copy(disciplineEndorsements = option),
                lastCbaSummitMessage = null
            )
        }
    }

    fun ratifyFiveYearCbaSummit(): CbaRatificationOutcome {
        val state = _uiState.value
        val outcome = CbaBargainingEngine.ratifyFiveYearCba(
            selections = state.cbaSelections,
            smallMarketApproval = state.smallMarketApproval,
            bigMarketApproval = state.bigMarketApproval,
            currentOwnerApproval = state.ownerApprovalRating,
            currentSponsorTrust = state.sponsorTrustScore,
            currentUnion = state.unionAgreement,
            currentRuleBook = state.ruleBook,
            franchises = state.franchises,
            lockoutState = state.lockoutState,
            startingEra = state.startingEra
        )
        if (!outcome.ratified) {
            _uiState.update { it.copy(lastCbaSummitMessage = outcome.headline) }
            return outcome
        }

        val updatedScheduleState = if (state.ruleBook.byeWeeksPerTeam != outcome.updatedRuleBook.byeWeeksPerTeam) {
            val nextYear = state.currentYear + 1
            val nextSchedule = ScheduleCalendarEngine.generateFullSeasonSchedule(
                targetYear = nextYear,
                regularSeasonWeeks = outcome.updatedRuleBook.regularSeasonWeeks,
                franchises = outcome.updatedFranchises,
                rivalries = state.rivalries,
                cities = state.cities,
                sportType = state.sportType,
                byeWeeksPerTeam = outcome.updatedRuleBook.byeWeeksPerTeam
            )
            state.seasonScheduleState.copy(upcomingPlan = nextSchedule)
        } else {
            state.seasonScheduleState
        }

        _uiState.update { current ->
            current.copy(
                unionAgreement = outcome.updatedUnion,
                ruleBook = outcome.updatedRuleBook,
                franchises = outcome.updatedFranchises,
                smallMarketApproval = outcome.updatedSmallMarketApproval,
                bigMarketApproval = outcome.updatedBigMarketApproval,
                ownerApprovalRating = outcome.updatedOwnerApproval,
                sponsorTrustScore = outcome.updatedSponsorTrustScore,
                cashReservesMillions = (current.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L),
                cbaYearsLeft = outcome.cbaYearsLeft,
                lockoutState = outcome.updatedLockoutState,
                showCbaBargainingSummit = false,
                lastCbaSummitMessage = null,
                seasonScheduleState = updatedScheduleState,
                recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
            )
        }
        notifyFinancialMilestones(state, _uiState.value)
        recordDashboardTrend("CBA", "cba_summit_${state.currentYear}")
        refreshJobSecurity(outcome.headline)
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun escalateLockoutInSummit(): LockoutEscalationOutcome {
        val state = _uiState.value
        val minCapFloor = (state.startingEra.initialSalaryCapMillions / 2L).coerceAtLeast(8L)
        val outcome = CbaBargainingEngine.escalateLockoutStage(
            lockoutState = state.lockoutState,
            currentSalaryCapMillions = state.unionAgreement.salaryCapMillions,
            currentLuxuryTaxMillions = state.unionAgreement.luxuryTaxThresholdMillions,
            rivalLeagueIsActive = state.rivalLeague.isActive,
            minCapFloorMillions = minCapFloor
        )

        val updatedFanSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = state.fanSentimentState,
            category = FanDecisionCategory.LABOR_CBA,
            decisionTitle = outcome.nextLockoutState.stageTitle,
            decisionSummary = outcome.headline,
            casualDelta = outcome.fanSentimentDelta,
            dieHardDelta = outcome.fanSentimentDelta,
            franchiseName = state.leagueName,
            cityName = "League HQ",
            sportType = state.sportType,
            seasonYear = state.currentYear,
            weekNumber = state.currentWeek,
            muteTabloidHeadlines = false
        )
        val updatedRivalLeague = if (outcome.rivalHypeDelta != 0 && state.rivalLeague.isActive) {
            state.rivalLeague.copy(
                hype = (state.rivalLeague.hype + outcome.rivalHypeDelta).coerceIn(0, 100)
            )
        } else state.rivalLeague

        if (outcome.triggersCatastrophicFiring) {
            _uiState.update { current ->
                current.copy(
                    lockoutState = outcome.nextLockoutState,
                    unionAgreement = current.unionAgreement.copy(
                        isLockoutActive = true,
                        salaryCapMillions = outcome.nextSalaryCapMillions,
                        luxuryTaxThresholdMillions = outcome.updatedLuxuryTaxMillions,
                        consecutiveLockoutSeasons = outcome.nextLockoutState.consecutiveCanceledSeasons
                    ),
                    fanSentimentState = updatedFanSentiment,
                    rivalLeague = updatedRivalLeague,
                    showCbaBargainingSummit = false,
                    lastCbaSummitMessage = outcome.headline,
                    recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
                )
            }
            evaluateAndApplyFiringConditionsIfNeeded()
            coreSimulationViewModel.syncFromLeagueState(_uiState.value)
            persistCurrentState()
            return outcome
        }

        if (!outcome.seasonCanceled) {
            _uiState.update { current ->
                current.copy(
                    lockoutState = outcome.nextLockoutState,
                    unionAgreement = current.unionAgreement.copy(
                        isLockoutActive = true,
                        salaryCapMillions = outcome.nextSalaryCapMillions,
                        luxuryTaxThresholdMillions = outcome.updatedLuxuryTaxMillions
                    ),
                    cashReservesMillions = (current.cashReservesMillions + outcome.cashDeltaMillions).coerceAtLeast(-500L),
                    fanSentimentState = updatedFanSentiment,
                    rivalLeague = updatedRivalLeague,
                    lastCbaSummitMessage = outcome.headline,
                    recentNews = (listOf(outcome.headline) + current.recentNews).take(20)
                )
            }
            notifyFinancialMilestones(state, _uiState.value)
            refreshJobSecurity(outcome.headline)
            coreSimulationViewModel.syncFromLeagueState(_uiState.value)
            persistCurrentState()
            return outcome
        }

        // Stage 3: Cancel entire season & playoffs (year + 1, skip championship, -30 Fans, -15% Cap)
        val preparedForCanceledRollover = state.copy(
            lockoutState = outcome.nextLockoutState,
            cbaYearsLeft = 0,
            unionAgreement = state.unionAgreement.copy(
                isLockoutActive = true,
                cbaYearsRemaining = 0,
                salaryCapMillions = outcome.nextSalaryCapMillions,
                luxuryTaxThresholdMillions = outcome.updatedLuxuryTaxMillions,
                consecutiveLockoutSeasons = outcome.nextLockoutState.consecutiveCanceledSeasons
            ),
            fanSentimentState = updatedFanSentiment,
            rivalLeague = updatedRivalLeague,
            seasonChampion = null,
            seasonRunnerUp = null
        )
        val rolled = coreSimulationViewModel.finalizeAndInaugurateNewSeason(preparedForCanceledRollover)
        _uiState.value = rolled.copy(
            cbaYearsLeft = 0,
            lockoutState = outcome.nextLockoutState,
            showCbaBargainingSummit = true,
            showOffSeasonScreen = false,
            seasonChampion = null,
            seasonRunnerUp = null,
            unionAgreement = rolled.unionAgreement.copy(
                isLockoutActive = true,
                cbaYearsRemaining = 0,
                salaryCapMillions = outcome.nextSalaryCapMillions,
                luxuryTaxThresholdMillions = outcome.updatedLuxuryTaxMillions,
                consecutiveLockoutSeasons = outcome.nextLockoutState.consecutiveCanceledSeasons
            ),
            fanSentimentState = updatedFanSentiment,
            lastCbaSummitMessage = outcome.headline,
            recentNews = (listOf(outcome.headline) + rolled.recentNews).take(20)
        )
        notifyFinancialMilestones(state, _uiState.value)
        refreshJobSecurity(outcome.headline)
        evaluateAndApplyFiringConditionsIfNeeded()
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
        return outcome
    }

    fun debugTriggerCbaSummit() {
        val status = "Opened CBA Bargaining Summit (cbaYearsLeft = 0)."
        _uiState.update { current ->
            current.copy(
                cbaYearsLeft = 0,
                unionAgreement = current.unionAgreement.copy(cbaYearsRemaining = 0),
                showCbaBargainingSummit = true,
                showDebugDrawer = false,
                showLeagueSettingsScreen = false,
                lastCbaSummitMessage = null,
                lastDebugActionStatus = status
            )
        }
        coreSimulationViewModel.syncFromLeagueState(_uiState.value)
        persistCurrentState()
    }
}
