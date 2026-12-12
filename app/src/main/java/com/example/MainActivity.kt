package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.data.DatabaseModule
import com.example.model.DashboardSnackbarEvent
import com.example.model.OffSeasonStep
import com.example.ui.components.BlockbusterTradeVetoModal
import com.example.ui.components.CbaBargainingSummitModal
import com.example.ui.components.ChampionshipCivicRiotsModal
import com.example.ui.components.ExtendedStadiumNettingModal
import com.example.ui.components.CommissionerFiredGameOverScreen
import com.example.ui.components.CrisisDirectorStorylineBottomSheet
import com.example.ui.components.DashboardSnackbarEffect
import com.example.ui.components.DashboardSnackbarHost
import com.example.ui.components.DebugEventTesterBottomSheet
import com.example.ui.components.DilemmaDialog
import com.example.ui.components.DraftLotteryNightModal
import com.example.ui.components.EndorsementCrisisModal
import com.example.ui.components.FranchiseManagementModal
import com.example.ui.components.FranchiseSaleAuctionModal
import com.example.ui.components.HalftimeAdAuctionModal
import com.example.ui.components.HallOfCommissionersModal
import com.example.ui.components.InterimOwnerModal
import com.example.ui.components.LaborUnionNegotiationOverlay
import com.example.ui.components.LeagueTakeoverCrisisModal
import com.example.ui.components.LegacyScorePlaqueModal
import com.example.ui.components.MediaRightsAuctionModal
import com.example.ui.components.NamingRightsOfferModal
import com.example.ui.components.NetworkFlexDemandModal
import com.example.ui.components.NewLeagueDialog
import com.example.ui.components.OwnerNoConfidenceTribunalModal
import com.example.ui.components.PrDamageControlModal
import com.example.ui.components.RelocationVoteModal
import com.example.ui.components.RetaliationPowderKegModal
import com.example.ui.components.RivalAbsorptionNegotiationModal
import com.example.ui.components.RivalMergerNegotiationModal
import com.example.ui.components.RivalWatchModal
import com.example.ui.components.RsnCrisisModal
import com.example.ui.components.SponsorBankruptcyScandalModal
import com.example.ui.components.SuccessorSelectionBottomSheetModal
import com.example.ui.screens.*
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.LeagueViewModel
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val viewModel: LeagueViewModel by viewModels {
        DatabaseModule.provideLeagueViewModelFactory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppContent(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContent(viewModel: LeagueViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val persistedFranchises by viewModel.persistedFranchises.collectAsStateWithLifecycle()
    val hallOfCommissioners by viewModel.hallOfCommissioners.collectAsStateWithLifecycle()
    val legacyPlaques by viewModel.legacyPlaques.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeSnackbarAlert by remember { mutableStateOf<DashboardSnackbarEvent?>(null) }

    DashboardSnackbarEffect(
        viewModel = viewModel,
        snackbarHostState = snackbarHostState,
        onActiveAlertChange = { activeSnackbarAlert = it }
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (uiState.endOfCareerState.isFired || uiState.receivershipState.isFiredForConflictOfInterest) {
            CommissionerFiredGameOverScreen(
                leagueName = uiState.leagueName,
                commissionerName = uiState.commissionerName,
                seasonYear = uiState.currentYear,
                seasonsCompleted = uiState.endOfCareerState.seasonsCompleted,
                firedOutcome = uiState.endOfCareerState.firedOutcome,
                fallbackSummaryHeadline = uiState.receivershipState.firedSummaryHeadline,
                onStartNewDynasty = { viewModel.startNewDynastyCleanReset() }
            )
            if (uiState.showNewLeagueDialog) {
                NewGameSetupScreen(
                    initialCommissionerName = uiState.commissionerName,
                    initialLeagueName = uiState.leagueName,
                    savedRunsCount = hallOfCommissioners.size,
                    onDismiss = { viewModel.toggleNewLeagueDialog(false) },
                    onOpenHallOfCommissioners = { viewModel.openHallOfCommissionersModal(true) },
                    onCreateLeague = { config ->
                        viewModel.startNewLeagueGame(config)
                    }
                )
            }

            if (uiState.showHallOfCommissionersModal) {
                HallOfCommissionersModal(
                    entries = hallOfCommissioners,
                    activeCommissionerName = uiState.commissionerName,
                    activeLeagueName = uiState.leagueName,
                    onSaveCurrentRun = { viewModel.saveCurrentRunToHallOfCommissioners() },
                    onDeleteRun = { runId -> viewModel.deleteHallOfCommissionersRun(runId) },
                    onDismiss = { viewModel.openHallOfCommissionersModal(false) },
                    legacyPlaques = legacyPlaques
                )
            }
            return@Box
        }

        ActiveScreenContent(
            uiState = uiState,
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
            activeSnackbarAlert = activeSnackbarAlert
        )

        if (uiState.showDraftLotteryNightModal) {
            val activeNight = uiState.activeOffSeasonSession?.draftLotteryNight
                ?: uiState.latestCompletedOffSeason?.draftLotteryNight
            if (activeNight != null) {
                DraftLotteryNightModal(
                    nightSession = activeNight,
                    isReviewMode = uiState.activeOffSeasonSession == null,
                    onRevealNext = { viewModel.revealNextDraftLotteryPick() },
                    onSkipAll = { viewModel.skipDraftLotteryNight() },
                    onRespinLottery = { viewModel.respinDraftLotteryNight() },
                    onConfirmAndClose = { viewModel.confirmDraftLotteryNight() },
                    onDismiss = { viewModel.openDraftLotteryNight(false) }
                )
            }
        }

        uiState.activeBoardVoteModal?.let { voteModal ->
            com.example.ui.components.BoardOfGovernorsVoteDialog(
                voteResult = voteModal,
                onDismiss = { viewModel.dismissBoardVoteModal() },
                onExecutiveOverride = if (!voteModal.passed) {
                    { viewModel.overrideLastVetoedVote() }
                } else null
            )
        }

        uiState.stadiumDealState.activeRelocationVote?.let { voteState ->
            RelocationVoteModal(
                voteState = voteState,
                onSelectCity = { cityId -> viewModel.selectRelocationVoteCity(cityId) },
                onApproveRelocation = { viewModel.resolveRelocationVote(approve = true) },
                onVetoRelocation = { viewModel.resolveRelocationVote(approve = false) }
            )
        }

        if (uiState.stadiumDealState.activeRelocationVote == null) {
            uiState.stadiumDealState.activeBankruptcyScandal?.let { scandal ->
                SponsorBankruptcyScandalModal(
                    scandal = scandal,
                    onPickReplacement = { viewModel.acknowledgeSponsorBankruptcyScandal() }
                )
            }
        }

        if (uiState.stadiumDealState.activeRelocationVote == null &&
            uiState.stadiumDealState.activeBankruptcyScandal == null
        ) {
            uiState.stadiumDealState.activeNamingRightsOffer?.let { session ->
                NamingRightsOfferModal(
                    session = session,
                    onSelectSponsor = { offerId -> viewModel.selectNamingRightsOffer(offerId) }
                )
            }
        }

        uiState.rivalLeague.activeAbsorptionNegotiation?.let { negotiationEvent ->
            RivalAbsorptionNegotiationModal(
                event = negotiationEvent,
                onToggleCandidate = { candId -> viewModel.toggleRivalAbsorptionCandidate(candId) },
                onAcceptAbsorption = { viewModel.resolveRivalAbsorptionNegotiation(acceptAbsorption = true) },
                onRejectMerger = { viewModel.resolveRivalAbsorptionNegotiation(acceptAbsorption = false) }
            )
        }

        if (uiState.stadiumDealState.activeRelocationVote == null &&
            uiState.stadiumDealState.activeBankruptcyScandal == null &&
            uiState.stadiumDealState.activeNamingRightsOffer == null &&
            uiState.rivalLeague.activeAbsorptionNegotiation == null &&
            !uiState.endorsementCrisis.isModalActive &&
            !uiState.rsnCrisis.isModalActive
        ) {
            uiState.leagueSponsors.activeUltimatum?.let { ultimatum ->
                SponsorUltimatumModal(
                    ultimatum = ultimatum,
                    onEnforceMaxPenalty = { viewModel.resolveSponsorUltimatum(enforceMaxPenalty = true) },
                    onLetSponsorPullOut = { viewModel.resolveSponsorUltimatum(enforceMaxPenalty = false) }
                )
            }
        }

        if (uiState.endorsementCrisis.isModalActive) {
            EndorsementCrisisModal(
                state = uiState.endorsementCrisis,
                cashReservesMillions = uiState.cashReservesMillions,
                onSelectChoice = { choice -> viewModel.resolveEndorsementCrisisChoice(choice) }
            )
        } else if (uiState.rsnCrisis.isModalActive) {
            RsnCrisisModal(
                state = uiState.rsnCrisis,
                cashReservesMillions = uiState.cashReservesMillions,
                currentSalaryCapMillions = uiState.unionAgreement.salaryCapMillions,
                onSelectChoice = { choice -> viewModel.resolveRsnCrisisChoice(choice) }
            )
        } else if (uiState.crisisDirectorState.activeArc != null && uiState.selectedBoxScoreMatch == null) {
            CrisisDirectorStorylineBottomSheet(
                state = uiState.crisisDirectorState,
                cashReservesMillions = uiState.cashReservesMillions,
                onInspectGamblingBoxScore = { viewModel.inspectGamblingAnomalyBoxScore() },
                onSelectChoice = { choice -> viewModel.resolveCrisisDirectorChoice(choice) }
            )
        } else {
            val activeCivicRiot = uiState.civicRiotCrisisState.activeCrisis
            val activeExtendedNetting = uiState.extendedNettingCrisisState.activeCrisis
            val activeRetal = uiState.retaliationCrisisState.activeCrisis
            val inRulesCommitteeStep = uiState.showOffSeasonScreen &&
                uiState.activeOffSeasonSession?.currentStep == OffSeasonStep.RULES_COMMITTEE
            if (activeCivicRiot != null &&
                activeCivicRiot.shouldPresentModalNow &&
                uiState.selectedBoxScoreMatch == null &&
                !(inRulesCommitteeStep && activeCivicRiot.stage == 3)
            ) {
                ChampionshipCivicRiotsModal(
                    crisis = activeCivicRiot,
                    cashReservesMillions = uiState.cashReservesMillions,
                    onSelectChoice = { choice -> viewModel.resolveCivicRiotCrisisChoice(choice) }
                )
            } else if (activeExtendedNetting != null &&
                activeExtendedNetting.shouldPresentModalNow &&
                uiState.selectedBoxScoreMatch == null &&
                !(inRulesCommitteeStep && activeExtendedNetting.stage == 3)
            ) {
                ExtendedStadiumNettingModal(
                    crisis = activeExtendedNetting,
                    cashReservesMillions = uiState.cashReservesMillions,
                    onSelectChoice = { choice -> viewModel.resolveExtendedNettingCrisisChoice(choice) }
                )
            } else if (activeRetal != null &&
                activeRetal.shouldPresentModalNow &&
                uiState.selectedBoxScoreMatch == null &&
                !(uiState.showOffSeasonScreen && activeRetal.stage == 3)
            ) {
                RetaliationPowderKegModal(
                    crisis = activeRetal,
                    cashReservesMillions = uiState.cashReservesMillions,
                    onInspectRematchBoxScore = { viewModel.inspectRetaliationRematchBoxScore() },
                    onSelectChoice = { choice -> viewModel.resolveRetaliationCrisisChoice(choice) }
                )
            }
        }

        if (uiState.showFranchiseManagementModal) {
            FranchiseManagementModal(
                availableCities = uiState.cities,
                enabledConferences = uiState.ruleBook.effectiveConferences(uiState.franchises),
                persistedFranchiseCount = persistedFranchises.size.coerceAtLeast(uiState.franchises.size),
                onDismiss = { viewModel.openFranchiseManagementModal(false) },
                onAddFranchise = { name, city, initialVal, conf, colorHex ->
                    viewModel.addManagedFranchise(
                        franchiseName = name,
                        cityName = city,
                        initialValuationMillions = initialVal,
                        conferenceOverride = conf,
                        primaryColorHex = colorHex
                    )
                }
            )
        }

        if (uiState.showPrDamageControlModal) {
            val avgMorale = if (uiState.franchises.isNotEmpty()) {
                uiState.franchises.map { it.fanMorale }.average()
            } else 75.0
            val avgLoyalty = if (uiState.franchises.isNotEmpty()) {
                uiState.franchises.map { it.fanLoyalty }.average()
            } else 75.0
            val currentSentiment = ((avgMorale * 0.55) + (avgLoyalty * 0.45)).roundToInt().coerceIn(0, 100)
            PrDamageControlModal(
                prState = uiState.prDamageControlState,
                sponsorsState = uiState.leagueSponsors,
                currentFanSentiment = currentSentiment,
                ownerApprovalRating = uiState.ownerApprovalRating,
                cashReservesMillions = uiState.cashReservesMillions,
                currentYear = uiState.currentYear,
                onExecuteAction = { actionType -> viewModel.executePrDamageControlAction(actionType) },
                onDismiss = { viewModel.openPrDamageControlModal(false) }
            )
        }

        uiState.seasonScheduleState.activeFlexDemand?.let { flexDemand ->
            NetworkFlexDemandModal(
                demand = flexDemand,
                networkSatisfaction = uiState.broadcastDeals.networkSatisfaction,
                onApproveFlex = { viewModel.resolveNetworkFlexDemand(approve = true) },
                onVetoFlex = { viewModel.resolveNetworkFlexDemand(approve = false) }
            )
        }

        if (!uiState.showPrDamageControlModal &&
            !uiState.showOffSeasonScreen &&
            !uiState.showBroadcastNegotiationsScreen &&
            uiState.seasonScheduleState.activeFlexDemand == null &&
            uiState.stadiumDealState.activeRelocationVote == null &&
            uiState.stadiumDealState.activeBankruptcyScandal == null &&
            uiState.stadiumDealState.activeNamingRightsOffer == null &&
            uiState.rivalLeague.activeAbsorptionNegotiation == null
        ) {
            uiState.broadcastDeals.activeAuctionSession?.let { auctionSession ->
                MediaRightsAuctionModal(
                    session = auctionSession,
                    isSlotLockedByActiveDeal = uiState.broadcastDeals.getSlot(auctionSession.slotType) != null,
                    onRunBiddingRound = { viewModel.runSlotAuctionBiddingRound() },
                    onAdjustOfferTerms = { offerId, termYears, bonus, annual, patience, note ->
                        viewModel.updateSlotAuctionOfferStructure(
                            offerId = offerId,
                            termYears = termYears,
                            lumpSumBonusMillions = bonus,
                            annualPayoutMillions = annual,
                            currentPatience = patience,
                            executiveNote = note,
                            markCountered = true
                        )
                    },
                    onSignOffer = { offerId -> viewModel.signMediaRightsAuctionOffer(offerId) },
                    onDismiss = { viewModel.dismissMediaRightsAuction() }
                )
            }
        }

        uiState.playoffSystemState.activeHalftimeAdEvent?.let { halftimeEvent ->
            if (!uiState.endorsementCrisis.isModalActive &&
                !uiState.rsnCrisis.isModalActive &&
                uiState.receivershipState.activeTribunal == null
            ) {
                HalftimeAdAuctionModal(
                    event = halftimeEvent,
                    onSelectChoice = { choice -> viewModel.resolveHalftimeAdAuction(choice) }
                )
            }
        }

        uiState.selectedBoxScoreMatch?.let { boxMatch ->
            boxMatch.boxScore?.let { box ->
                com.example.ui.components.BoxScoreModal(
                    match = boxMatch,
                    boxScore = box,
                    onPlayerClick = { id, name -> viewModel.openPlayerCareerModal(id, name) },
                    onDismiss = { viewModel.openBoxScoreModal(null) },
                    anomaly = uiState.crisisDirectorState.anomalyForMatch(boxMatch.id)
                )
            }
        }

        uiState.selectedPlayerCareerProfile?.let { profile ->
            com.example.ui.components.PlayerCareerModal(
                profile = profile,
                sportType = uiState.sportType,
                countRivalLeagueSeasons = uiState.countRivalLeagueSeasonsInHof,
                onDismiss = { viewModel.closePlayerCareerModal() }
            )
        }

        val activeTribunal = uiState.receivershipState.activeTribunal
        val interimTargetId = uiState.receivershipState.showInterimOwnerFranchiseId
        val interimFranchise = interimTargetId?.let { id ->
            uiState.franchises.firstOrNull { it.id == id && it.isLeagueOwned }
        }
        if (activeTribunal != null) {
            OwnerNoConfidenceTribunalModal(
                tribunal = activeTribunal,
                cashReservesMillions = uiState.cashReservesMillions,
                onResolve = { choice -> viewModel.resolveOwnerNoConfidenceTribunal(choice) }
            )
        } else if (interimFranchise != null) {
            InterimOwnerModal(
                franchise = interimFranchise,
                record = uiState.receivershipState.recordsByFranchiseId[interimFranchise.id],
                cashReservesMillions = uiState.cashReservesMillions,
                fullSeasonWeeks = uiState.ruleBook.regularSeasonWeeks,
                activeBlockbusterVeto = uiState.receivershipState.activeBlockbusterVeto,
                onSlashPayroll = { viewModel.slashReceivershipPayroll(interimFranchise.id) },
                onAppointBlindTrust = { viewModel.appointIndependentBlindTrust(interimFranchise.id) },
                onRecuseFromDraftLottery = { viewModel.recuseFromDraftLottery(interimFranchise.id) },
                onTriggerPoachCheck = { viewModel.triggerBlockbusterPoachForTeam(interimFranchise.id) },
                onResolveBlockbusterVeto = { choice -> viewModel.resolveBlockbusterVeto(choice) },
                onOpenSaleAuction = { viewModel.openSaleAuctionForTeam(interimFranchise.id) },
                onDismiss = { viewModel.openInterimOwnerModal(null) }
            )
        } else if (uiState.receivershipState.activeSaleAuction != null) {
            uiState.receivershipState.activeSaleAuction?.let { auction ->
                FranchiseSaleAuctionModal(
                    auction = auction,
                    onSelectRelocationCity = { cityId -> viewModel.selectAuctionRelocationCity(cityId) },
                    onSelectBuyer = { buyer -> viewModel.resolveFranchiseSaleAuction(buyer) }
                )
            }
        } else if (uiState.receivershipState.activeBlockbusterVeto != null &&
            !uiState.endorsementCrisis.isModalActive &&
            !uiState.rsnCrisis.isModalActive
        ) {
            uiState.receivershipState.activeBlockbusterVeto?.let { veto ->
                BlockbusterTradeVetoModal(
                    event = veto,
                    onSelectChoice = { choice -> viewModel.resolveBlockbusterVeto(choice) }
                )
            }
        } else if (uiState.receivershipState.activeTakeoverCrisis != null &&
            !uiState.endorsementCrisis.isModalActive &&
            !uiState.rsnCrisis.isModalActive &&
            uiState.stadiumDealState.activeRelocationVote == null &&
            uiState.rivalLeague.activeAbsorptionNegotiation == null
        ) {
            uiState.receivershipState.activeTakeoverCrisis?.let { crisis ->
                LeagueTakeoverCrisisModal(
                    event = crisis,
                    cashReservesMillions = uiState.cashReservesMillions,
                    onAssumeReceivership = { viewModel.assumeLeagueReceivership() }
                )
            }
        }

        if (uiState.showNewLeagueDialog) {
            NewGameSetupScreen(
                initialCommissionerName = uiState.commissionerName,
                initialLeagueName = uiState.leagueName,
                savedRunsCount = hallOfCommissioners.size,
                onDismiss = { viewModel.toggleNewLeagueDialog(false) },
                onOpenHallOfCommissioners = { viewModel.openHallOfCommissionersModal(true) },
                onCreateLeague = { config ->
                    viewModel.startNewLeagueGame(config)
                }
            )
        }

        if (uiState.endOfCareerState.showSuccessorSelectionModal) {
            SuccessorSelectionBottomSheetModal(
                leagueName = uiState.leagueName,
                commissionerName = uiState.commissionerName,
                seasonsCompleted = uiState.endOfCareerState.seasonsCompleted,
                candidates = uiState.endOfCareerState.successorCandidates,
                onConfirmSuccessor = { candidateId -> viewModel.confirmRetirementSuccessor(candidateId) },
                onDismiss = { viewModel.dismissSuccessorSelectionModal() }
            )
        }

        uiState.endOfCareerState.activeLegacyPlaque?.let { plaque ->
            LegacyScorePlaqueModal(
                plaque = plaque,
                onStartNewDynasty = { viewModel.startNewDynastyCleanReset() },
                onDismiss = { viewModel.dismissLegacyPlaque() }
            )
        }

        if (uiState.showHallOfCommissionersModal) {
            HallOfCommissionersModal(
                entries = hallOfCommissioners,
                activeCommissionerName = uiState.commissionerName,
                activeLeagueName = uiState.leagueName,
                onSaveCurrentRun = { viewModel.saveCurrentRunToHallOfCommissioners() },
                onDeleteRun = { runId -> viewModel.deleteHallOfCommissionersRun(runId) },
                onDismiss = { viewModel.openHallOfCommissionersModal(false) },
                legacyPlaques = legacyPlaques
            )
        }

        if (uiState.showCbaBargainingSummit &&
            !uiState.endOfCareerState.isFired &&
            !uiState.receivershipState.isFiredForConflictOfInterest
        ) {
            val minCapFloor = (uiState.startingEra.initialSalaryCapMillions / 2L).coerceAtLeast(8L)
            CbaBargainingSummitModal(
                seasonYear = uiState.currentYear,
                cbaYearsLeft = uiState.cbaYearsLeft,
                lockoutState = uiState.lockoutState,
                selections = uiState.cbaSelections,
                smallMarketApproval = uiState.smallMarketApproval,
                bigMarketApproval = uiState.bigMarketApproval,
                unionHappiness = uiState.unionAgreement.unionSatisfaction,
                currentSalaryCapMillions = uiState.unionAgreement.salaryCapMillions,
                minCapFloorMillions = minCapFloor,
                cashReservesMillions = uiState.cashReservesMillions,
                sponsorTrustScore = uiState.sponsorTrustScore,
                rivalLeagueIsActive = uiState.rivalLeague.isActive,
                lastFeedbackMessage = uiState.lastCbaSummitMessage,
                onSelectRevenueSplit = { viewModel.updateCbaRevenueSplit(it) },
                onSelectCapStructure = { viewModel.updateCbaCapStructure(it) },
                onSelectScheduleRest = { viewModel.updateCbaScheduleRest(it) },
                onSelectDisciplineEndorsements = { viewModel.updateCbaDisciplineEndorsements(it) },
                onRatifyFiveYearCba = { viewModel.ratifyFiveYearCbaSummit() },
                onEscalateLockout = { viewModel.escalateLockoutInSummit() },
                onDismiss = { viewModel.openCbaBargainingSummit(false) }
            )
        }

        if (uiState.showDebugDrawer) {
            val inspectorJson = remember(
                uiState.currentYear,
                uiState.currentWeek,
                uiState.cashReservesMillions,
                uiState.ownerApprovalRating,
                uiState.smallMarketApproval,
                uiState.bigMarketApproval,
                uiState.unionAgreement.unionSatisfaction,
                uiState.sponsorTrustScore,
                uiState.leagueIntegrityScore,
                uiState.rivalLeague,
                uiState.endorsementCrisis,
                uiState.rsnCrisis,
                uiState.crisisDirectorState,
                uiState.civicRiotCrisisState,
                uiState.extendedNettingCrisisState,
                uiState.retaliationCrisisState,
                uiState.receivershipState,
                uiState.internationalOperationsState,
                uiState.activeDilemma,
                uiState.endOfCareerState.seasonsCompleted,
                uiState.cbaYearsLeft,
                uiState.lockoutState
            ) {
                viewModel.buildDebugStateInspectorJson(uiState)
            }
            DebugEventTesterBottomSheet(
                inspectorJson = inspectorJson,
                lastStatusMessage = uiState.lastDebugActionStatus,
                onLaunchCrisis = { option -> viewModel.forceTriggerDebugCrisis(option) },
                onAddLeagueCash100M = { viewModel.debugAddLeagueCash(100L) },
                onSetCashNegative30M = { viewModel.debugSetCashNegativeThirtyAndTestBankruptcy() },
                onSpawnHighHypeRivalLeague = { viewModel.debugSpawnActiveHighHypeRivalLeague() },
                onOpenMergerModal = { viewModel.debugOpenFourOutcomeMergerModal() },
                onInjectGenerationalProspect = { viewModel.debugInjectGenerationalProspectIntoNextDraft() },
                onTriggerCrossBorderEvent = { viewModel.debugTriggerCrossBorderCurrencyOrVisaEvent() },
                onSetAllApprovalsToFifteen = { viewModel.debugSetAllApprovalMetersToFifteenAndTestMutiny() },
                onFastForwardToSeason30Offseason = { viewModel.debugFastForwardToSeason30Offseason() },
                onTriggerCbaSummit = { viewModel.debugTriggerCbaSummit() },
                onClearActiveCrisis = { viewModel.clearAllActiveCrisesForDebug() },
                onDismiss = { viewModel.openDebugDrawer(false) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveScreenContent(
    uiState: com.example.viewmodel.LeagueUiState,
    viewModel: LeagueViewModel,
    snackbarHostState: SnackbarHostState,
    activeSnackbarAlert: DashboardSnackbarEvent?
) {
    if (uiState.showRealignmentPlayoffsScreen) {
        RealignmentPlayoffsScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showBroadcastNegotiationsScreen) {
        BroadcastNegotiationsScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showSponsorshipNegotiationsScreen) {
        CorporateSponsorNegotiationsScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showLeagueSponsorsScreen) {
        LeagueSponsorsScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showAllStarRedesignScreen) {
        AllStarRedesignScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showOfficiatingScreen) {
        OfficiatingHubScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showRuleCommitteeScreen) {
        RuleCommitteeScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showDisciplinaryDeskScreen) {
        DisciplinaryDeskScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showCrisisEventsScreen) {
        CrisisEventsScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showScheduleCalendarScreen) {
        ScheduleCalendarScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showBoardroomMeetingScreen) {
        BoardroomMeetingScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showJobSecurityLegacyScreen) {
        JobSecurityLegacyScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showFanSentimentScreen) {
        FanSentimentScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showLaborUnionScreen) {
        LaborUnionNegotiationsScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.activeMultiTeamExpansionDraft != null) {
        MultiTeamExpansionDraftScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.activeExpansionDraftSession != null) {
        ExpansionDraftScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showExpansionRequestsScreen) {
        ExpansionRequestsScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showOffSeasonScreen) {
        OffSeasonSummitScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showDraftScoutingScreen) {
        DraftScoutingScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showTradeDeskScreen) {
        TradeDeskScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showRecordBookScreen || uiState.showTrophyCabinetScreen) {
        RecordBookScreen(
            uiState = uiState,
            viewModel = viewModel,
            initialSection = if (uiState.showTrophyCabinetScreen) 1 else uiState.recordBookInitialSection
        )
        return
    }

    if (uiState.showDepthChartScreen) {
        DepthChartScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showTradeBlockScreen) {
        TradeBlockScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showRivalryHubScreen) {
        RivalryHubScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showFacilityHubScreen) {
        FacilityHubScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showFreeAgencyPoolScreen) {
        FreeAgencyPoolScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showMinorLeagueScreen) {
        MinorLeagueScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    if (uiState.showLeagueSettingsScreen) {
        CommissionerSettingsScreen(uiState = uiState, viewModel = viewModel)
        return
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("main_scaffold"),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            DashboardSnackbarHost(
                hostState = snackbarHostState,
                currentAlert = activeSnackbarAlert
            )
        },
        topBar = {
            var dashboardLeagueTapCount by remember { mutableIntStateOf(0) }
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_apex_logo),
                            contentDescription = "Apex League Crest",
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("app_bar_crest")
                        )
                        Column(
                            modifier = Modifier
                                .clickable {
                                    val nextCount = dashboardLeagueTapCount + 1
                                    if (nextCount >= 5) {
                                        dashboardLeagueTapCount = 0
                                        viewModel.openDebugDrawer(true)
                                    } else {
                                        dashboardLeagueTapCount = nextCount
                                    }
                                }
                                .testTag("dashboard_league_name_header")
                        ) {
                            Text(
                                text = uiState.leagueName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Commissioner's Desk • ${uiState.sportType.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldPrimary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.openLeagueSettings() },
                        modifier = Modifier.testTag("btn_open_league_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Commissioner Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleNewLeagueDialog(true) },
                        modifier = Modifier.testTag("btn_new_league")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddCircleOutline,
                            contentDescription = "New League",
                            tint = GoldPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier
                    .testTag("bottom_nav_bar")
                    .windowInsetsPadding(WindowInsets.navigationBars),
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.setSelectedTab(0) },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Desk") },
                    label = { Text("Desk", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("nav_tab_desk")
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.setSelectedTab(1) },
                    icon = { Icon(Icons.Default.Shield, contentDescription = "Teams") },
                    label = { Text("Teams", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("nav_tab_teams")
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == 2,
                    onClick = { viewModel.setSelectedTab(2) },
                    icon = { Icon(Icons.Default.Public, contentDescription = "Markets") },
                    label = { Text("Markets", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("nav_tab_markets")
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == 3,
                    onClick = { viewModel.setSelectedTab(3) },
                    icon = { Icon(Icons.Default.MonetizationOn, contentDescription = "Finances") },
                    label = { Text("Finances", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("nav_tab_finances")
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == 4,
                    onClick = { viewModel.setSelectedTab(4) },
                    icon = { Icon(Icons.Default.Gavel, contentDescription = "Rules") },
                    label = { Text("Rules", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("nav_tab_rules")
                )
                NavigationBarItem(
                    selected = uiState.selectedTab == 5,
                    onClick = { viewModel.setSelectedTab(5) },
                    icon = { Icon(Icons.Default.EmojiEvents, contentDescription = "Standings") },
                    label = { Text("Table", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("nav_tab_standings")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState.selectedTab) {
                0 -> HomeScreen(uiState = uiState, viewModel = viewModel)
                1 -> FranchisesScreen(uiState = uiState, viewModel = viewModel)
                2 -> MarketsScreen(uiState = uiState, viewModel = viewModel)
                3 -> FinancesScreen(uiState = uiState, viewModel = viewModel)
                4 -> LeagueRulesScreen(uiState = uiState, viewModel = viewModel)
                5 -> StandingsScheduleScreen(uiState = uiState, viewModel = viewModel)
            }

            uiState.activeDilemma?.let { dilemma ->
                DilemmaDialog(
                    dilemma = dilemma,
                    onChoiceSelected = { choiceIndex ->
                        viewModel.resolveDilemma(choiceIndex)
                    }
                )
            }

            uiState.activeLaborNegotiationOverlay?.let { session ->
                LaborUnionNegotiationOverlay(
                    session = session,
                    onSelectChoice = { choiceId -> viewModel.resolveLaborNegotiationChoice(choiceId) },
                    onDismiss = { viewModel.dismissLaborNegotiationOverlay() },
                    onOpenCbaTable = {
                        viewModel.dismissLaborNegotiationOverlay()
                        viewModel.openLaborUnionScreen(true)
                    }
                )
            }

            if (uiState.showRivalWatchModal) {
                RivalWatchModal(
                    rivalLeague = uiState.rivalLeague,
                    cashReservesMillions = uiState.cashReservesMillions,
                    ownerApprovalRating = uiState.ownerApprovalRating,
                    unionHappinessPct = uiState.unionAgreement.unionSatisfaction,
                    freeAgentPoolSize = uiState.freeAgentPool.size,
                    onExecuteAction = { action -> viewModel.performRivalWatchAction(action) },
                    onOpenMergerNegotiation = { viewModel.openMergerNegotiationModal(true) },
                    onResolveGenerationalPoach = { match -> viewModel.resolveGenerationalRivalPoach(match) },
                    onResolveFlightRiskAlert = { alertId, retain -> viewModel.resolveStarFlightRiskAlert(alertId, retain) },
                    onDismiss = { viewModel.openRivalWatchModal(false) }
                )
            }

            if (uiState.showMergerNegotiationModal) {
                RivalMergerNegotiationModal(
                    rivalLeague = uiState.rivalLeague,
                    rejectionFeedback = uiState.lastMergerRejectionFeedback,
                    onSubmitProposal = { proposal -> viewModel.submitHistoricalMergerProposal(proposal) },
                    onDismiss = { viewModel.openMergerNegotiationModal(false) }
                )
            }
        }
    }
}
