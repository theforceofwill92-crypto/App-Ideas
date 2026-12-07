package com.example.model

import com.example.data.InitialLeagueData
import kotlin.math.roundToLong
import kotlin.random.Random

enum class ReceivershipTriggerReason(val label: String) {
    RSN_COLLAPSE_BANKRUPTCY("RSN Collapse Insolvency"),
    STADIUM_FAILURE_DEFAULT("Stadium Financing Collapse"),
    OWNER_SCANDAL_REMOVAL("Owner Misconduct & Removal")
}

enum class BlockbusterVetoChoice(val title: String, val impactTag: String) {
    VETO_TRADE(
        title = "Veto Poaching Trade",
        impactTag = "Preserves Sale Value • -10 Union • -10 Big Market"
    ),
    APPROVE_TRADE(
        title = "Approve Star Fire-Sale",
        impactTag = "-15% Sale Value • +4 Big Market • Star Departs"
    )
}

enum class FranchiseSaleBuyerType(
    val title: String,
    val basePriceMillions: Long,
    val badgeText: String,
    val summary: String,
    val ownerArchetype: OwnerArchetype,
    val ownershipType: OwnershipType
) {
    LOCAL_BUYER(
        title = "Local Civic Consortium",
        basePriceMillions = 280L,
        badgeText = "$280M • +15 Fan Sentiment",
        summary = "Hometown ownership syndicate committed to keeping the club anchored locally and rebuilding fan trust.",
        ownerArchetype = OwnerArchetype.COMMUNITY_STEWARD,
        ownershipType = OwnershipType.COMMUNITY_TRUST
    ),
    RELOCATION_TYCOON(
        title = "Relocation Infrastructure Tycoon",
        basePriceMillions = 450L,
        badgeText = "$450M • +15 Owner Approval • Relocates",
        summary = "Top-dollar bid contingent on moving the franchise to a hungry expansion market with a brand-new arena.",
        ownerArchetype = OwnerArchetype.GLOBAL_EXPANSIONIST,
        ownershipType = OwnershipType.PRIVATE_EQUITY
    ),
    AGGRESSIVE_TECH_BILLIONAIRE(
        title = "Aggressive Tech Billionaire",
        basePriceMillions = 380L,
        badgeText = "$380M • +TV Hype • High Scandal Risk",
        summary = "Splashy disruptor promising prime-time hype and digital distribution, but carrying elevated future scandal risk.",
        ownerArchetype = OwnerArchetype.ANALYTICS_VISIONARY,
        ownershipType = OwnershipType.TECH_BILLIONAIRE
    )
}

enum class TribunalResolutionChoice(val title: String, val badge: String) {
    SURVIVE_VOTE(
        title = "Claim Tribunal Acquittal & Order Divestment",
        badge = "Coalition Held • Opens Sale Auction"
    ),
    EMERGENCY_BRIBE(
        title = "Pay $25M Emergency Owner Dividend Bribe",
        badge = "-$25M League Cash • Barely Survive & Force Immediate Sale"
    ),
    ACCEPT_DISMISSAL(
        title = "Step Down (Fired for Conflict of Interest)",
        badge = "Game Over • End Commissioner Tenure"
    )
}

data class OwnerNoConfidenceTribunal(
    val id: String,
    val franchiseId: String,
    val franchiseName: String,
    val triggerReasonHeadline: String,
    val conflictMeterAtTrigger: Double,
    val weeksHeldAtTrigger: Int,
    val fullSeasonWeeks: Int,
    val smallMarketApproval: Int,
    val bigMarketApproval: Int,
    val votesToRetain: Int,
    val votesToFire: Int,
    val totalVotingOwners: Int,
    val survivalScore: Int,
    val thresholdScore: Int = LeagueReceivershipEngine.TRIBUNAL_SURVIVAL_THRESHOLD,
    val survivedVote: Boolean,
    val canAffordBribe: Boolean,
    val bribeCostMillions: Long = LeagueReceivershipEngine.EMERGENCY_DIVIDEND_BRIBE_MILLIONS,
    val seasonYear: Int,
    val weekNumber: Int
)

data class TribunalResolutionOutcome(
    val success: Boolean,
    val updatedState: LeagueReceivershipState,
    val updatedFranchises: List<Franchise>,
    val cashDeltaMillions: Long,
    val ownerApprovalDelta: Int,
    val forcedImmediateAuction: Boolean,
    val firedForConflict: Boolean,
    val headline: String
)

data class BlindTrustOutcome(
    val success: Boolean,
    val updatedState: LeagueReceivershipState,
    val updatedFranchises: List<Franchise>,
    val cashCostMillions: Long,
    val headline: String
)

data class LotteryRecusalOutcome(
    val success: Boolean,
    val updatedState: LeagueReceivershipState,
    val updatedFranchises: List<Franchise>,
    val headline: String
)

data class LeagueTakeoverCrisisEvent(
    val id: String,
    val franchiseId: String,
    val franchiseName: String,
    val cityName: String,
    val ownerName: String,
    val reason: ReceivershipTriggerReason,
    val seasonYear: Int,
    val weekNumber: Int,
    val upfrontTakeoverCostMillions: Long = LeagueReceivershipEngine.TAKEOVER_COST_MILLIONS,
    val weeklyOperatingLossMillions: Long = LeagueReceivershipEngine.WEEKLY_OPERATING_LOSS_MILLIONS,
    val weeklyOwnerApprovalDrain: Int = LeagueReceivershipEngine.WEEKLY_OWNER_APPROVAL_DRAIN,
    val headline: String,
    val description: String
)

data class FranchiseReceivershipRecord(
    val franchiseId: String,
    val franchiseName: String,
    val reason: ReceivershipTriggerReason,
    val startedYear: Int,
    val startedWeek: Int,
    val weeksInReceivership: Int = 0,
    val auctionTargetWeeks: Int = 10,
    val payrollSlashed: Boolean = false,
    val saleValueMultiplier: Double = 1.0,
    val cumulativeOperatingLossMillions: Long = LeagueReceivershipEngine.TAKEOVER_COST_MILLIONS,
    val poachCheckAttempted: Boolean = false,
    val conflictMeter: Double = 0.0,
    val weeksHeld: Int = 0,
    val hasBlindTrust: Boolean = false,
    val recusedFromDraftLottery: Boolean = false
) {
    val saleValuePct: Int
        get() = (saleValueMultiplier * 100.0).roundToLong().toInt().coerceIn(50, 120)
}

data class BlockbusterTradeVetoEvent(
    val id: String,
    val receivershipFranchiseId: String,
    val receivershipFranchiseName: String,
    val starPlayerId: String,
    val starPlayerName: String,
    val starPlayerPosition: String,
    val starPlayerOvr: Int,
    val poachingFranchiseId: String,
    val poachingFranchiseName: String,
    val seasonYear: Int,
    val weekNumber: Int,
    val offerSummary: String,
    val headline: String
)

data class RelocationBuyerCityOption(
    val cityId: String,
    val cityName: String,
    val regionLabel: String,
    val populationMillions: Double,
    val arenaCapacity: Int
)

data class FranchiseSaleAuctionSession(
    val id: String,
    val franchiseId: String,
    val franchiseName: String,
    val currentCityId: String,
    val currentCityName: String,
    val weeksInReceivership: Int,
    val saleValueMultiplier: Double,
    val payrollSlashed: Boolean,
    val selectedRelocationCityId: String?,
    val relocationCityOptions: List<RelocationBuyerCityOption>,
    val seasonYear: Int,
    val weekNumber: Int
) {
    fun effectivePriceMillions(buyer: FranchiseSaleBuyerType): Long =
        (buyer.basePriceMillions * saleValueMultiplier).roundToLong().coerceAtLeast(150L)
}

data class LeagueReceivershipState(
    val activeTakeoverCrisis: LeagueTakeoverCrisisEvent? = null,
    val recordsByFranchiseId: Map<String, FranchiseReceivershipRecord> = emptyMap(),
    val activeBlockbusterVeto: BlockbusterTradeVetoEvent? = null,
    val activeSaleAuction: FranchiseSaleAuctionSession? = null,
    val activeTribunal: OwnerNoConfidenceTribunal? = null,
    val isFiredForConflictOfInterest: Boolean = false,
    val firedSummaryHeadline: String? = null,
    val showInterimOwnerFranchiseId: String? = null,
    val triggeredReasonYears: Set<String> = emptySet(),
    val lotteryConflictAppliedYears: Set<Int> = emptySet(),
    val saleHistory: List<String> = emptyList(),
    val lastHeadline: String = "All member franchises are privately capitalized."
) {
    val hasActiveReceivership: Boolean
        get() = recordsByFranchiseId.isNotEmpty()
}

data class ReceivershipTickResult(
    val updatedState: LeagueReceivershipState,
    val updatedFranchises: List<Franchise>,
    val weeklyCashLossMillions: Long,
    val ownerApprovalDelta: Int,
    val headlines: List<String>,
    val openedAuction: FranchiseSaleAuctionSession? = null,
    val triggeredVeto: BlockbusterTradeVetoEvent? = null
)

data class ReceivershipSaleOutcome(
    val success: Boolean,
    val updatedState: LeagueReceivershipState,
    val updatedFranchises: List<Franchise>,
    val updatedCities: List<MarketCity>,
    val cashProceedsMillions: Long,
    val fanSentimentDelta: Int,
    val ownerApprovalDelta: Int,
    val relocatedTeamId: String?,
    val destinationCityName: String?,
    val headline: String
)

object LeagueReceivershipEngine {
    const val TAKEOVER_COST_MILLIONS = 30L
    const val WEEKLY_OPERATING_LOSS_MILLIONS = 1L
    const val WEEKLY_OWNER_APPROVAL_DRAIN = -2
    const val SLASH_PAYROLL_VALUE_MULTIPLIER = 0.85 // -15% sale value
    const val STAR_POACH_VALUE_MULTIPLIER = 0.85   // -15% sale value if star poached
    const val MIN_AUCTION_WEEKS = 8
    const val MAX_AUCTION_WEEKS = 12
    const val VETO_UNION_DELTA = -10
    const val VETO_BIG_MARKET_DELTA = -10
    const val LOCAL_BUYER_FAN_DELTA = 15
    const val RELOCATION_TYCOON_OWNER_DELTA = 15
    const val TECH_BILLIONAIRE_TV_HYPE_BONUS = 12
    const val TECH_BILLIONAIRE_SCANDAL_RISK = 58

    const val WEEKLY_CONFLICT_BASE = 1.5
    const val WEEKLY_CONFLICT_BLIND_TRUST = 0.75
    const val GAME_WIN_CONFLICT_DELTA = 6.0
    const val PRIME_TIME_FLEX_CONFLICT_DELTA = 8.0
    const val TRADE_VETO_CONFLICT_DELTA = 15.0
    const val TOP3_LOTTERY_CONFLICT_DELTA = 20.0
    const val BLIND_TRUST_COST_MILLIONS = 4L
    const val RECUSE_LOTTERY_CONFLICT_DELTA = -12.0
    const val EMERGENCY_DIVIDEND_BRIBE_MILLIONS = 25L
    const val TRIBUNAL_SURVIVAL_THRESHOLD = 60

    private fun clampConflict(value: Double): Double =
        (kotlin.math.round(value.coerceIn(0.0, 100.0) * 100.0) / 100.0)

    private fun syncRecordAndFranchiseConflict(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        franchiseId: String,
        newConflict: Double,
        newWeeksHeld: Int? = null,
        newBlindTrust: Boolean? = null,
        newRecused: Boolean? = null
    ): Pair<LeagueReceivershipState, List<Franchise>> {
        val clamped = clampConflict(newConflict)
        val updatedFranchises = franchises.map { team ->
            if (team.id == franchiseId) {
                team.copy(
                    conflictMeter = clamped,
                    weeksHeld = newWeeksHeld ?: team.weeksHeld,
                    hasBlindTrust = newBlindTrust ?: team.hasBlindTrust,
                    recusedFromDraftLottery = newRecused ?: team.recusedFromDraftLottery
                )
            } else team
        }
        val existingRec = state.recordsByFranchiseId[franchiseId]
        val nextRecords = if (existingRec != null) {
            state.recordsByFranchiseId + (
                franchiseId to existingRec.copy(
                    conflictMeter = clamped,
                    weeksHeld = newWeeksHeld ?: existingRec.weeksHeld,
                    hasBlindTrust = newBlindTrust ?: existingRec.hasBlindTrust,
                    recusedFromDraftLottery = newRecused ?: existingRec.recusedFromDraftLottery
                )
            )
        } else {
            state.recordsByFranchiseId
        }
        return state.copy(recordsByFranchiseId = nextRecords) to updatedFranchises
    }

    fun triggerTakeoverCrisis(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        reason: ReceivershipTriggerReason,
        seasonYear: Int,
        weekNumber: Int,
        preferredFranchiseId: String? = null
    ): Pair<LeagueReceivershipState, String?> {
        if (state.activeTakeoverCrisis != null || state.activeSaleAuction != null || state.activeTribunal != null) {
            return state to null
        }
        val seasonKey = "${reason.name}_y$seasonYear"
        if (seasonKey in state.triggeredReasonYears) {
            return state to null
        }

        val candidates = franchises.filter { !it.isLeagueOwned }
        if (candidates.isEmpty()) return state to null

        val target = preferredFranchiseId?.let { id -> candidates.firstOrNull { it.id == id } }
            ?: candidates
                .filter { it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL }
                .minByOrNull { it.fanBaseMillions }
            ?: candidates.minByOrNull { it.normalizedMarketTier * 1000.0 + it.fanBaseMillions }
            ?: return state to null

        val reasonText = when (reason) {
            ReceivershipTriggerReason.RSN_COLLAPSE_BANKRUPTCY ->
                "Regional cable collapse wiped out local media cashflow, leaving ${target.ownership.name} insolvent and unable to meet payroll."
            ReceivershipTriggerReason.STADIUM_FAILURE_DEFAULT ->
                "Failure to secure municipal stadium financing pushed ${target.ownership.name} into default on arena debt obligations."
            ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL ->
                "An ownership governance scandal forced the Board of Governors to strip voting control from ${target.ownership.primaryOwner.fullName}."
        }
        val headline = "LEAGUE TAKEOVER CRISIS: ${target.teamFullName} entering receivership (${reason.label})!"
        val event = LeagueTakeoverCrisisEvent(
            id = "takeover_${target.id}_y${seasonYear}_w$weekNumber",
            franchiseId = target.id,
            franchiseName = target.teamFullName,
            cityName = target.cityName,
            ownerName = target.ownership.primaryOwner.fullName,
            reason = reason,
            seasonYear = seasonYear,
            weekNumber = weekNumber,
            headline = headline,
            description = "$reasonText Assuming league receivership requires \$$TAKEOVER_COST_MILLIONS M from League Reserve Cash and incurs -\$$WEEKLY_OPERATING_LOSS_MILLIONS M/wk & -2 Owner Approval/wk until sold."
        )
        return state.copy(
            activeTakeoverCrisis = event,
            triggeredReasonYears = state.triggeredReasonYears + seasonKey,
            lastHeadline = headline
        ) to headline
    }

    fun maybeTriggerOwnerScandalTakeover(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        seasonYear: Int,
        weekNumber: Int,
        random: Random = Random.Default
    ): Pair<LeagueReceivershipState, String?> {
        if (state.activeTakeoverCrisis != null || state.activeSaleAuction != null || state.activeTribunal != null || state.hasActiveReceivership) {
            return state to null
        }
        val highRiskCandidates = franchises
            .filter { !it.isLeagueOwned && it.ownerScandalRisk >= 45 }
        if (highRiskCandidates.isEmpty()) return state to null

        val highestRisk = highRiskCandidates
            .maxByOrNull {
                it.ownerScandalRisk + if (it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL) 10 else 0
            } ?: return state to null
        val triggerChance = when {
            highestRisk.ownerScandalRisk >= 55 -> 14
            weekNumber in 4..12 -> 6
            else -> 0
        }
        if (triggerChance <= 0 || random.nextInt(100) >= triggerChance) return state to null

        return triggerTakeoverCrisis(
            state = state,
            franchises = franchises,
            reason = ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL,
            seasonYear = seasonYear,
            weekNumber = weekNumber,
            preferredFranchiseId = highestRisk.id
        )
    }

    fun assumeReceivership(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        seasonYear: Int,
        weekNumber: Int,
        targetWeeksOverride: Int? = null,
        random: Random = Random.Default
    ): Triple<LeagueReceivershipState, List<Franchise>, String?> {
        val crisis = state.activeTakeoverCrisis ?: return Triple(state, franchises, null)
        val auctionWeeks = (targetWeeksOverride ?: random.nextInt(MIN_AUCTION_WEEKS, MAX_AUCTION_WEEKS + 1))
            .coerceIn(MIN_AUCTION_WEEKS, MAX_AUCTION_WEEKS)
        val updatedFranchises = franchises.map { team ->
            if (team.id == crisis.franchiseId) {
                team.copy(
                    isLeagueOwned = true,
                    conflictMeter = 0.0,
                    weeksHeld = 0,
                    hasBlindTrust = false,
                    recusedFromDraftLottery = false,
                    ownership = team.ownership.copy(
                        name = "League Receivership Trust",
                        primaryOwner = team.ownership.primaryOwner.copy(
                            fullName = "League Interim Office",
                            roleTitle = "Court-Appointed Receiver"
                        )
                    )
                )
            } else team
        }
        val record = FranchiseReceivershipRecord(
            franchiseId = crisis.franchiseId,
            franchiseName = crisis.franchiseName,
            reason = crisis.reason,
            startedYear = seasonYear,
            startedWeek = weekNumber,
            weeksInReceivership = 0,
            auctionTargetWeeks = auctionWeeks,
            conflictMeter = 0.0,
            weeksHeld = 0,
            hasBlindTrust = false,
            recusedFromDraftLottery = false
        )
        val headline = "LEAGUE RECEIVERSHIP ASSUMED: Paid \$$TAKEOVER_COST_MILLIONS M reserve buyout to stabilize ${crisis.franchiseName}; Franchise Sale Auction targeted in $auctionWeeks weeks."
        val nextState = state.copy(
            activeTakeoverCrisis = null,
            recordsByFranchiseId = state.recordsByFranchiseId + (crisis.franchiseId to record),
            lastHeadline = headline
        )
        return Triple(nextState, updatedFranchises, headline)
    }

    fun tickWeeklyReceivership(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        seasonYear: Int,
        weekNumber: Int,
        random: Random = Random.Default
    ): ReceivershipTickResult {
        val leagueOwnedFranchises = franchises.filter { it.isLeagueOwned }
        if (state.recordsByFranchiseId.isEmpty() && leagueOwnedFranchises.isEmpty()) {
            return ReceivershipTickResult(
                updatedState = state,
                updatedFranchises = franchises,
                weeklyCashLossMillions = 0L,
                ownerApprovalDelta = 0,
                headlines = emptyList()
            )
        }

        var cashLoss = 0L
        var approvalDelta = 0
        val headlines = mutableListOf<String>()
        val nextRecords = state.recordsByFranchiseId.toMutableMap()
        var nextAuction = state.activeSaleAuction
        var nextVeto = state.activeBlockbusterVeto
        val updatedConflictByTeam = mutableMapOf<String, Pair<Double, Int>>()

        val ownedIds = (state.recordsByFranchiseId.keys + leagueOwnedFranchises.map { it.id }).distinct()
        for (fId in ownedIds) {
            val team = franchises.firstOrNull { it.id == fId }
            val rec = nextRecords[fId]
            if (team == null || !team.isLeagueOwned) {
                nextRecords.remove(fId)
                continue
            }
            val effectiveRec = rec ?: FranchiseReceivershipRecord(
                franchiseId = team.id,
                franchiseName = team.teamFullName,
                reason = ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL,
                startedYear = seasonYear,
                startedWeek = weekNumber,
                weeksInReceivership = team.weeksHeld,
                auctionTargetWeeks = 10,
                conflictMeter = team.conflictMeter,
                weeksHeld = team.weeksHeld,
                hasBlindTrust = team.hasBlindTrust,
                recusedFromDraftLottery = team.recusedFromDraftLottery
            )

            val wkLoss = if (effectiveRec.payrollSlashed) 0L else WEEKLY_OPERATING_LOSS_MILLIONS
            cashLoss += wkLoss
            approvalDelta += WEEKLY_OWNER_APPROVAL_DRAIN
            val nextWeeks = effectiveRec.weeksInReceivership + 1
            val nextWeeksHeld = team.weeksHeld + 1
            val weeklyConflictStep = if (team.hasBlindTrust) WEEKLY_CONFLICT_BLIND_TRUST else WEEKLY_CONFLICT_BASE
            val nextConflict = clampConflict(team.conflictMeter + weeklyConflictStep)
            updatedConflictByTeam[fId] = nextConflict to nextWeeksHeld

            var updatedRec = effectiveRec.copy(
                weeksInReceivership = nextWeeks,
                weeksHeld = nextWeeksHeld,
                conflictMeter = nextConflict,
                hasBlindTrust = team.hasBlindTrust,
                recusedFromDraftLottery = team.recusedFromDraftLottery,
                cumulativeOperatingLossMillions = effectiveRec.cumulativeOperatingLossMillions + wkLoss
            )

            if (nextWeeks >= effectiveRec.auctionTargetWeeks && nextAuction == null) {
                nextAuction = buildSaleAuctionSession(
                    franchise = team.copy(conflictMeter = nextConflict, weeksHeld = nextWeeksHeld),
                    record = updatedRec,
                    cities = cities,
                    seasonYear = seasonYear,
                    weekNumber = weekNumber
                )
                headlines.add("FRANCHISE SALE AUCTION OPEN: 3 finalist buyers bidding for league-owned ${team.teamFullName}!")
            } else if (!updatedRec.poachCheckAttempted &&
                nextVeto == null &&
                nextWeeks in 2 until effectiveRec.auctionTargetWeeks &&
                random.nextInt(100) < 35
            ) {
                val veto = buildBlockbusterPoachEvent(
                    receivershipTeam = team,
                    franchises = franchises,
                    seasonYear = seasonYear,
                    weekNumber = weekNumber
                )
                if (veto != null) {
                    nextVeto = veto
                    updatedRec = updatedRec.copy(poachCheckAttempted = true)
                    headlines.add(veto.headline)
                }
            }
            nextRecords[fId] = updatedRec
        }

        val updatedFranchises = franchises.map { team ->
            val conflictUpdate = updatedConflictByTeam[team.id]
            when {
                team.isLeagueOwned && conflictUpdate != null -> {
                    team.copy(
                        conflictMeter = conflictUpdate.first,
                        weeksHeld = conflictUpdate.second
                    )
                }
                !team.isLeagueOwned && approvalDelta != 0 -> {
                    team.copy(
                        ownership = team.ownership.copy(
                            ownerApproval = (team.ownership.ownerApproval + approvalDelta).coerceIn(5, 100)
                        )
                    )
                }
                else -> team
            }
        }

        if (cashLoss > 0L) {
            headlines.add("RECEIVERSHIP CARRY COST: -\$$cashLoss M League Cash & $approvalDelta Owner Approval (conflict-of-interest complaints).")
        }

        val nextState = state.copy(
            recordsByFranchiseId = nextRecords,
            activeSaleAuction = nextAuction,
            activeBlockbusterVeto = nextVeto,
            lastHeadline = headlines.firstOrNull() ?: state.lastHeadline
        )
        return ReceivershipTickResult(
            updatedState = nextState,
            updatedFranchises = updatedFranchises,
            weeklyCashLossMillions = cashLoss,
            ownerApprovalDelta = approvalDelta,
            headlines = headlines,
            openedAuction = nextAuction.takeIf { state.activeSaleAuction == null },
            triggeredVeto = nextVeto.takeIf { state.activeBlockbusterVeto == null }
        )
    }

    fun recordGameWinConflicts(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        winningTeamIds: List<String>
    ): Triple<LeagueReceivershipState, List<Franchise>, List<String>> {
        if (winningTeamIds.isEmpty()) return Triple(state, franchises, emptyList())
        var nextState = state
        var nextFranchises = franchises
        val headlines = mutableListOf<String>()
        val winsById = winningTeamIds.groupingBy { it }.eachCount()

        winsById.forEach { (teamId, winCount) ->
            val team = nextFranchises.firstOrNull { it.id == teamId } ?: return@forEach
            if (!team.isLeagueOwned) return@forEach
            val delta = GAME_WIN_CONFLICT_DELTA * winCount
            val (syncedState, syncedFranchises) = syncRecordAndFranchiseConflict(
                state = nextState,
                franchises = nextFranchises,
                franchiseId = team.id,
                newConflict = team.conflictMeter + delta
            )
            nextState = syncedState
            nextFranchises = syncedFranchises
            val updatedConflict = nextFranchises.first { it.id == team.id }.conflictMeter
            val headline = "CONFLICT WATCH: League-owned ${team.teamFullName} won (+${delta.toInt()} Conflict -> ${updatedConflict.toInt()}/100)."
            nextState = nextState.copy(lastHeadline = headline)
            headlines.add(headline)
        }
        return Triple(nextState, nextFranchises, headlines)
    }

    fun recordPrimeTimeFlexConflict(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        promotedTeamIds: Set<String>
    ): Triple<LeagueReceivershipState, List<Franchise>, List<String>> {
        if (promotedTeamIds.isEmpty()) return Triple(state, franchises, emptyList())
        var nextState = state
        var nextFranchises = franchises
        val headlines = mutableListOf<String>()

        promotedTeamIds.forEach { teamId ->
            val team = nextFranchises.firstOrNull { it.id == teamId } ?: return@forEach
            if (!team.isLeagueOwned) return@forEach
            val (syncedState, syncedFranchises) = syncRecordAndFranchiseConflict(
                state = nextState,
                franchises = nextFranchises,
                franchiseId = team.id,
                newConflict = team.conflictMeter + PRIME_TIME_FLEX_CONFLICT_DELTA
            )
            nextState = syncedState
            nextFranchises = syncedFranchises
            val updatedConflict = nextFranchises.first { it.id == team.id }.conflictMeter
            val headline = "PRIME-TIME CONFLICT: Flexing league-owned ${team.teamFullName} into prime time spiked Conflict +${PRIME_TIME_FLEX_CONFLICT_DELTA.toInt()} (${updatedConflict.toInt()}/100)."
            nextState = nextState.copy(lastHeadline = headline)
            headlines.add(headline)
        }
        return Triple(nextState, nextFranchises, headlines)
    }

    fun recordTradeVetoConflict(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        involvedTeamIds: Set<String>
    ): Triple<LeagueReceivershipState, List<Franchise>, List<String>> {
        if (involvedTeamIds.isEmpty()) return Triple(state, franchises, emptyList())
        var nextState = state
        var nextFranchises = franchises
        val headlines = mutableListOf<String>()

        involvedTeamIds.forEach { teamId ->
            val team = nextFranchises.firstOrNull { it.id == teamId } ?: return@forEach
            if (!team.isLeagueOwned) return@forEach
            val (syncedState, syncedFranchises) = syncRecordAndFranchiseConflict(
                state = nextState,
                franchises = nextFranchises,
                franchiseId = team.id,
                newConflict = team.conflictMeter + TRADE_VETO_CONFLICT_DELTA
            )
            nextState = syncedState
            nextFranchises = syncedFranchises
            val updatedConflict = nextFranchises.first { it.id == team.id }.conflictMeter
            val headline = "TRADE VETO CONFLICT: Vetoing deal involving league-owned ${team.teamFullName} spiked Conflict +${TRADE_VETO_CONFLICT_DELTA.toInt()} (${updatedConflict.toInt()}/100)."
            nextState = nextState.copy(lastHeadline = headline)
            headlines.add(headline)
        }
        return Triple(nextState, nextFranchises, headlines)
    }

    fun applyDraftLotteryConflictIfTop3(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        lotteryResults: List<DraftLotteryResult>,
        seasonYear: Int
    ): Triple<LeagueReceivershipState, List<Franchise>, List<String>> {
        if (seasonYear in state.lotteryConflictAppliedYears || lotteryResults.isEmpty()) {
            return Triple(state, franchises, emptyList())
        }
        var nextState = state
        var nextFranchises = franchises
        val headlines = mutableListOf<String>()

        lotteryResults
            .filter { it.finalDraftPick in 1..3 }
            .forEach { entry ->
                val team = nextFranchises.firstOrNull { it.id == entry.franchiseId } ?: return@forEach
                if (!team.isLeagueOwned || team.recusedFromDraftLottery) return@forEach
                val (syncedState, syncedFranchises) = syncRecordAndFranchiseConflict(
                    state = nextState,
                    franchises = nextFranchises,
                    franchiseId = team.id,
                    newConflict = team.conflictMeter + TOP3_LOTTERY_CONFLICT_DELTA
                )
                nextState = syncedState
                nextFranchises = syncedFranchises
                val updatedConflict = nextFranchises.first { it.id == team.id }.conflictMeter
                val headline = "LOTTERY OPTICS FIRESTORM: League-owned ${team.teamFullName} landed Pick #${entry.finalDraftPick} (+${TOP3_LOTTERY_CONFLICT_DELTA.toInt()} Conflict -> ${updatedConflict.toInt()}/100)!"
                nextState = nextState.copy(lastHeadline = headline)
                headlines.add(headline)
            }

        nextState = nextState.copy(
            lotteryConflictAppliedYears = nextState.lotteryConflictAppliedYears + seasonYear
        )
        return Triple(nextState, nextFranchises, headlines)
    }

    fun appointIndependentBlindTrust(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        franchiseId: String,
        cashReservesMillions: Long
    ): BlindTrustOutcome {
        val team = franchises.firstOrNull { it.id == franchiseId }
            ?: return BlindTrustOutcome(false, state, franchises, 0L, "Franchise not found.")
        if (!team.isLeagueOwned) {
            return BlindTrustOutcome(false, state, franchises, 0L, "${team.teamFullName} is not under league receivership.")
        }
        if (team.hasBlindTrust) {
            return BlindTrustOutcome(false, state, franchises, 0L, "An Independent Blind Trust is already governing ${team.teamFullName}.")
        }
        if (cashReservesMillions < BLIND_TRUST_COST_MILLIONS) {
            return BlindTrustOutcome(false, state, franchises, 0L, "Need at least \$$BLIND_TRUST_COST_MILLIONS M League Reserve Cash to appoint an Independent Blind Trust.")
        }

        val (syncedState, syncedFranchises) = syncRecordAndFranchiseConflict(
            state = state,
            franchises = franchises,
            franchiseId = franchiseId,
            newConflict = team.conflictMeter,
            newBlindTrust = true
        )
        val headline = "BLIND TRUST APPOINTED: Retained independent trustees for ${team.teamFullName} (-\$$BLIND_TRUST_COST_MILLIONS M League Cash; weekly conflict growth halved to +0.75/wk)."
        return BlindTrustOutcome(
            success = true,
            updatedState = syncedState.copy(lastHeadline = headline),
            updatedFranchises = syncedFranchises,
            cashCostMillions = BLIND_TRUST_COST_MILLIONS,
            headline = headline
        )
    }

    fun recuseFromDraftLottery(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        franchiseId: String
    ): LotteryRecusalOutcome {
        val team = franchises.firstOrNull { it.id == franchiseId }
            ?: return LotteryRecusalOutcome(false, state, franchises, "Franchise not found.")
        if (!team.isLeagueOwned) {
            return LotteryRecusalOutcome(false, state, franchises, "${team.teamFullName} is not under league receivership.")
        }
        if (team.recusedFromDraftLottery) {
            return LotteryRecusalOutcome(false, state, franchises, "${team.teamFullName} has already recused from the Draft Lottery.")
        }

        val (syncedState, syncedFranchises) = syncRecordAndFranchiseConflict(
            state = state,
            franchises = franchises,
            franchiseId = franchiseId,
            newConflict = team.conflictMeter + RECUSE_LOTTERY_CONFLICT_DELTA,
            newRecused = true
        )
        val updatedConflict = syncedFranchises.first { it.id == franchiseId }.conflictMeter
        val headline = "DRAFT LOTTERY RECUSAL: ${team.teamFullName} recused from top-4 lottery odds (-12 Conflict -> ${updatedConflict.toInt()}/100; pick capped at #5)."
        return LotteryRecusalOutcome(
            success = true,
            updatedState = syncedState.copy(lastHeadline = headline),
            updatedFranchises = syncedFranchises,
            headline = headline
        )
    }

    fun evaluateTribunalTriggerIfNeeded(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        cashReservesMillions: Long,
        fullSeasonWeeks: Int,
        seasonYear: Int,
        weekNumber: Int
    ): Pair<LeagueReceivershipState, String?> {
        if (state.activeTribunal != null || state.isFiredForConflictOfInterest) {
            return state to null
        }
        val seasonLength = fullSeasonWeeks.coerceAtLeast(1)
        val triggeredTeam = franchises
            .filter { it.isLeagueOwned }
            .firstOrNull { it.conflictMeter >= 100.0 || it.weeksHeld > seasonLength }
            ?: return state to null

        val privateOwners = franchises.filter { !it.isLeagueOwned }
        val overallAvg = if (privateOwners.isNotEmpty()) {
            privateOwners.map { it.ownership.ownerApproval }.average()
        } else 75.0
        val smallOwners = privateOwners.filter { it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL }
        val bigOwners = privateOwners.filter { it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_BIG }

        val smallApproval = if (smallOwners.isNotEmpty()) {
            smallOwners.map { it.ownership.ownerApproval }.average().roundToLong().toInt()
        } else {
            overallAvg.roundToLong().toInt()
        }
        val bigApproval = if (bigOwners.isNotEmpty()) {
            bigOwners.map { it.ownership.ownerApproval }.average().roundToLong().toInt()
        } else {
            overallAvg.roundToLong().toInt()
        }

        val combinedCoalition = (smallApproval + bigApproval) / 2.0
        val conflictPenalty = (triggeredTeam.conflictMeter / 100.0) * 18.0
        val durationPenalty = if (triggeredTeam.weeksHeld > seasonLength) 6.0 else 0.0
        val survivalScore = (combinedCoalition - conflictPenalty - durationPenalty).roundToLong().toInt().coerceIn(0, 100)
        val survivedVote = survivalScore >= TRIBUNAL_SURVIVAL_THRESHOLD

        val totalVoters = privateOwners.size.coerceAtLeast(1)
        val majorityNeeded = (totalVoters / 2) + 1
        var retainVotes = privateOwners.count { owner ->
            val effectiveApproval = owner.ownership.ownerApproval - conflictPenalty - durationPenalty
            effectiveApproval >= TRIBUNAL_SURVIVAL_THRESHOLD
        }
        if (survivedVote && retainVotes < majorityNeeded) {
            retainVotes = majorityNeeded.coerceAtMost(totalVoters)
        } else if (!survivedVote && retainVotes >= majorityNeeded) {
            retainVotes = (majorityNeeded - 1).coerceAtLeast(0)
        }
        val fireVotes = (totalVoters - retainVotes).coerceAtLeast(0)

        val reasonText = when {
            triggeredTeam.conflictMeter >= 100.0 ->
                "Conflict Meter hit 100/100 on league-owned ${triggeredTeam.teamFullName}!"
            else ->
                "League held ${triggeredTeam.teamFullName} for ${triggeredTeam.weeksHeld} weeks (exceeding 1 full $seasonLength-week season)!"
        }
        val headline = "OWNER VOTE OF NO CONFIDENCE: $reasonText"
        val tribunal = OwnerNoConfidenceTribunal(
            id = "tribunal_${triggeredTeam.id}_y${seasonYear}_w$weekNumber",
            franchiseId = triggeredTeam.id,
            franchiseName = triggeredTeam.teamFullName,
            triggerReasonHeadline = reasonText,
            conflictMeterAtTrigger = triggeredTeam.conflictMeter,
            weeksHeldAtTrigger = triggeredTeam.weeksHeld,
            fullSeasonWeeks = seasonLength,
            smallMarketApproval = smallApproval,
            bigMarketApproval = bigApproval,
            votesToRetain = retainVotes,
            votesToFire = fireVotes,
            totalVotingOwners = totalVoters,
            survivalScore = survivalScore,
            thresholdScore = TRIBUNAL_SURVIVAL_THRESHOLD,
            survivedVote = survivedVote,
            canAffordBribe = cashReservesMillions >= EMERGENCY_DIVIDEND_BRIBE_MILLIONS,
            bribeCostMillions = EMERGENCY_DIVIDEND_BRIBE_MILLIONS,
            seasonYear = seasonYear,
            weekNumber = weekNumber
        )

        return state.copy(
            activeTribunal = tribunal,
            activeSaleAuction = null,
            activeTakeoverCrisis = null,
            activeBlockbusterVeto = null,
            showInterimOwnerFranchiseId = null,
            lastHeadline = headline
        ) to headline
    }

    fun resolveNoConfidenceTribunal(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        choice: TribunalResolutionChoice,
        cashReservesMillions: Long,
        seasonYear: Int,
        weekNumber: Int
    ): TribunalResolutionOutcome {
        val tribunal = state.activeTribunal
            ?: return TribunalResolutionOutcome(
                success = false,
                updatedState = state,
                updatedFranchises = franchises,
                cashDeltaMillions = 0L,
                ownerApprovalDelta = 0,
                forcedImmediateAuction = false,
                firedForConflict = false,
                headline = "No Owner Vote of No Confidence tribunal active."
            )

        return when (choice) {
            TribunalResolutionChoice.SURVIVE_VOTE -> {
                if (!tribunal.survivedVote) {
                    return TribunalResolutionOutcome(
                        success = false,
                        updatedState = state,
                        updatedFranchises = franchises,
                        cashDeltaMillions = 0L,
                        ownerApprovalDelta = 0,
                        forcedImmediateAuction = false,
                        firedForConflict = false,
                        headline = "You lost the No Confidence vote (${tribunal.votesToRetain}-${tribunal.votesToFire}). Pay the \$25M dividend bribe or step down."
                    )
                }
                val (syncedState, syncedFranchises) = syncRecordAndFranchiseConflict(
                    state = state,
                    franchises = franchises,
                    franchiseId = tribunal.franchiseId,
                    newConflict = 60.0
                )
                val targetTeam = syncedFranchises.firstOrNull { it.id == tribunal.franchiseId }
                val rec = syncedState.recordsByFranchiseId[tribunal.franchiseId]
                val auction = if (targetTeam != null && rec != null) {
                    buildSaleAuctionSession(targetTeam, rec, cities, seasonYear, weekNumber)
                } else null
                val headline = "TRIBUNAL SURVIVED (${tribunal.votesToRetain}-${tribunal.votesToFire}): Board retained Commissioner on condition of immediate Franchise Sale Auction for ${tribunal.franchiseName}."
                TribunalResolutionOutcome(
                    success = true,
                    updatedState = syncedState.copy(
                        activeTribunal = null,
                        activeSaleAuction = auction,
                        lastHeadline = headline
                    ),
                    updatedFranchises = syncedFranchises,
                    cashDeltaMillions = 0L,
                    ownerApprovalDelta = 0,
                    forcedImmediateAuction = auction != null,
                    firedForConflict = false,
                    headline = headline
                )
            }

            TribunalResolutionChoice.EMERGENCY_BRIBE -> {
                if (cashReservesMillions < EMERGENCY_DIVIDEND_BRIBE_MILLIONS) {
                    return TribunalResolutionOutcome(
                        success = false,
                        updatedState = state,
                        updatedFranchises = franchises,
                        cashDeltaMillions = 0L,
                        ownerApprovalDelta = 0,
                        forcedImmediateAuction = false,
                        firedForConflict = false,
                        headline = "Insufficient League Reserve Cash (\$$EMERGENCY_DIVIDEND_BRIBE_MILLIONS M required) for the emergency owner dividend."
                    )
                }
                val (syncedState, syncedFranchisesBase) = syncRecordAndFranchiseConflict(
                    state = state,
                    franchises = franchises,
                    franchiseId = tribunal.franchiseId,
                    newConflict = 70.0
                )
                val boostedFranchises = syncedFranchisesBase.map { team ->
                    if (!team.isLeagueOwned) {
                        team.copy(
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval + 5).coerceIn(5, 100)
                            )
                        )
                    } else team
                }
                val targetTeam = boostedFranchises.firstOrNull { it.id == tribunal.franchiseId }
                val rec = syncedState.recordsByFranchiseId[tribunal.franchiseId] ?: targetTeam?.let {
                    FranchiseReceivershipRecord(
                        franchiseId = it.id,
                        franchiseName = it.teamFullName,
                        reason = ReceivershipTriggerReason.OWNER_SCANDAL_REMOVAL,
                        startedYear = seasonYear,
                        startedWeek = weekNumber,
                        weeksInReceivership = it.weeksHeld,
                        auctionTargetWeeks = it.weeksHeld.coerceAtLeast(8),
                        conflictMeter = 70.0,
                        weeksHeld = it.weeksHeld,
                        hasBlindTrust = it.hasBlindTrust,
                        recusedFromDraftLottery = it.recusedFromDraftLottery
                    )
                }
                val auction = if (targetTeam != null && rec != null) {
                    buildSaleAuctionSession(targetTeam, rec, cities, seasonYear, weekNumber)
                } else null
                val headline = "EMERGENCY \$25M DIVIDEND PAID: Barely survived the No Confidence vote—forced immediate Franchise Sale Auction for ${tribunal.franchiseName}!"
                TribunalResolutionOutcome(
                    success = true,
                    updatedState = syncedState.copy(
                        activeTribunal = null,
                        activeSaleAuction = auction,
                        lastHeadline = headline
                    ),
                    updatedFranchises = boostedFranchises,
                    cashDeltaMillions = -EMERGENCY_DIVIDEND_BRIBE_MILLIONS,
                    ownerApprovalDelta = 5,
                    forcedImmediateAuction = auction != null,
                    firedForConflict = false,
                    headline = headline
                )
            }

            TribunalResolutionChoice.ACCEPT_DISMISSAL -> {
                val summary = "FIRED FOR CONFLICT OF INTEREST: Board of Governors voted ${tribunal.votesToFire}-${tribunal.votesToRetain} to remove Commissioner over ${tribunal.franchiseName} (Conflict ${tribunal.conflictMeterAtTrigger.toInt()}/100, Held ${tribunal.weeksHeldAtTrigger}w)."
                TribunalResolutionOutcome(
                    success = true,
                    updatedState = state.copy(
                        activeTribunal = null,
                        activeSaleAuction = null,
                        isFiredForConflictOfInterest = true,
                        firedSummaryHeadline = summary,
                        lastHeadline = summary
                    ),
                    updatedFranchises = franchises,
                    cashDeltaMillions = 0L,
                    ownerApprovalDelta = 0,
                    forcedImmediateAuction = false,
                    firedForConflict = true,
                    headline = summary
                )
            }
        }
    }

    fun slashPayroll(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        franchiseId: String
    ): Triple<LeagueReceivershipState, List<Franchise>, String?> {
        val rec = state.recordsByFranchiseId[franchiseId] ?: return Triple(state, franchises, null)
        if (rec.payrollSlashed) {
            return Triple(state, franchises, "Payroll has already been slashed for ${rec.franchiseName}.")
        }
        val updatedRec = rec.copy(
            payrollSlashed = true,
            saleValueMultiplier = (rec.saleValueMultiplier * SLASH_PAYROLL_VALUE_MULTIPLIER).coerceIn(0.5, 1.0)
        )
        val updatedFranchises = franchises.map { team ->
            if (team.id == franchiseId) {
                team.copy(
                    annualPayrollMillions = (team.annualPayrollMillions * 0.80).roundToLong().coerceAtLeast(35L),
                    teamMorale = (team.teamMorale - 6).coerceIn(15, 99)
                )
            } else team
        }
        val headline = "INTERIM PAYROLL SLASHED: Stopped -\$1M/wk cash burn on ${rec.franchiseName}, but franchise sale value dropped -15%."
        val nextState = state.copy(
            recordsByFranchiseId = state.recordsByFranchiseId + (franchiseId to updatedRec),
            lastHeadline = headline
        )
        return Triple(nextState, updatedFranchises, headline)
    }

    fun buildBlockbusterPoachEvent(
        receivershipTeam: Franchise,
        franchises: List<Franchise>,
        seasonYear: Int,
        weekNumber: Int
    ): BlockbusterTradeVetoEvent? {
        val bigMarketPoacher = franchises
            .filter { !it.isLeagueOwned && it.id != receivershipTeam.id }
            .sortedByDescending { it.normalizedMarketTier * 100 + it.fanBaseMillions }
            .firstOrNull()
            ?: return null
        val star = receivershipTeam.roster
            .filter { !it.isRetired }
            .maxByOrNull { it.overallRating }
            ?: return null

        val headline = "BLOCKBUSTER TRADE POACH: Big-market ${bigMarketPoacher.teamFullName} trying to poach ${star.name} (${star.overallRating} OVR) from league-owned ${receivershipTeam.teamFullName}!"
        return BlockbusterTradeVetoEvent(
            id = "veto_${receivershipTeam.id}_${star.id}_y${seasonYear}_w$weekNumber",
            receivershipFranchiseId = receivershipTeam.id,
            receivershipFranchiseName = receivershipTeam.teamFullName,
            starPlayerId = star.id,
            starPlayerName = star.name,
            starPlayerPosition = star.position,
            starPlayerOvr = star.overallRating,
            poachingFranchiseId = bigMarketPoacher.id,
            poachingFranchiseName = bigMarketPoacher.teamFullName,
            seasonYear = seasonYear,
            weekNumber = weekNumber,
            offerSummary = "${bigMarketPoacher.teamFullName} offered expiring filler + late 2nd rounders for ${star.name} (${star.overallRating} OVR ${star.position}).",
            headline = headline
        )
    }

    fun resolveBlockbusterVeto(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        unionAgreement: LaborUnionAgreement,
        choice: BlockbusterVetoChoice
    ): QuadrupleVetoResult {
        val veto = state.activeBlockbusterVeto
            ?: return QuadrupleVetoResult(state, franchises, unionAgreement, 0, "No blockbuster trade veto pending.")
        val rec = state.recordsByFranchiseId[veto.receivershipFranchiseId]

        return when (choice) {
            BlockbusterVetoChoice.VETO_TRADE -> {
                val franchisesAfterApproval = franchises.map { team ->
                    if (!team.isLeagueOwned && team.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_BIG) {
                        team.copy(
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval + VETO_BIG_MARKET_DELTA).coerceIn(5, 100)
                            )
                        )
                    } else team
                }
                val receivershipTeam = franchisesAfterApproval.firstOrNull { it.id == veto.receivershipFranchiseId }
                val (syncedState, syncedFranchises) = if (receivershipTeam != null) {
                    syncRecordAndFranchiseConflict(
                        state = state,
                        franchises = franchisesAfterApproval,
                        franchiseId = receivershipTeam.id,
                        newConflict = receivershipTeam.conflictMeter + TRADE_VETO_CONFLICT_DELTA
                    )
                } else {
                    state to franchisesAfterApproval
                }
                val updatedUnion = unionAgreement.copy(
                    unionSatisfaction = (unionAgreement.unionSatisfaction + VETO_UNION_DELTA).coerceIn(10, 100),
                    strikeRisk = (unionAgreement.strikeRisk + 5).coerceIn(0, 100)
                )
                val updatedConflict = syncedFranchises.firstOrNull { it.id == veto.receivershipFranchiseId }?.conflictMeter ?: 0.0
                val headline = "COMMISSIONER VETO: Blocked ${veto.poachingFranchiseName} from poaching ${veto.starPlayerName}, preserving ${veto.receivershipFranchiseName}'s sale value (-10 Union, -10 Big Market Approval, +15 Conflict -> ${updatedConflict.toInt()}/100)."
                val nextState = syncedState.copy(
                    activeBlockbusterVeto = null,
                    lastHeadline = headline
                )
                QuadrupleVetoResult(nextState, syncedFranchises, updatedUnion, VETO_BIG_MARKET_DELTA, headline)
            }

            BlockbusterVetoChoice.APPROVE_TRADE -> {
                var poachedStar: RosterPlayer? = null
                val stripped = franchises.map { team ->
                    if (team.id == veto.receivershipFranchiseId) {
                        poachedStar = team.roster.firstOrNull { it.id == veto.starPlayerId }
                        val remaining = team.roster.filterNot { it.id == veto.starPlayerId }
                        val avgRating = if (remaining.isNotEmpty()) remaining.map { it.overallRating }.average().toInt() else team.rosterRating - 6
                        team.copy(
                            roster = remaining,
                            rosterRating = avgRating.coerceIn(55, 99),
                            fanMorale = (team.fanMorale - 8).coerceIn(10, 99)
                        )
                    } else team
                }
                val finalFranchises = stripped.map { team ->
                    if (team.id == veto.poachingFranchiseId && poachedStar != null) {
                        val moved = poachedStar!!.copy(franchiseId = team.id, isStarter = true, depthOrder = 0)
                        val newRoster = (listOf(moved) + team.roster)
                        team.copy(
                            roster = newRoster,
                            rosterRating = (newRoster.map { it.overallRating }.average().toInt()).coerceIn(60, 99),
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval + 4).coerceIn(5, 100)
                            )
                        )
                    } else team
                }
                val nextRecords = if (rec != null) {
                    val updatedRec = rec.copy(
                        saleValueMultiplier = (rec.saleValueMultiplier * STAR_POACH_VALUE_MULTIPLIER).coerceIn(0.5, 1.0)
                    )
                    state.recordsByFranchiseId + (rec.franchiseId to updatedRec)
                } else state.recordsByFranchiseId
                val headline = "FIRE-SALE APPROVED: ${veto.starPlayerName} dealt to ${veto.poachingFranchiseName}; ${veto.receivershipFranchiseName} sale value dropped -15%."
                val nextState = state.copy(
                    activeBlockbusterVeto = null,
                    recordsByFranchiseId = nextRecords,
                    lastHeadline = headline
                )
                QuadrupleVetoResult(nextState, finalFranchises, unionAgreement, 2, headline)
            }
        }
    }

    data class QuadrupleVetoResult(
        val updatedState: LeagueReceivershipState,
        val updatedFranchises: List<Franchise>,
        val updatedUnion: LaborUnionAgreement,
        val ownerApprovalDelta: Int,
        val headline: String
    )

    fun buildSaleAuctionSession(
        franchise: Franchise,
        record: FranchiseReceivershipRecord,
        cities: List<MarketCity>,
        seasonYear: Int,
        weekNumber: Int
    ): FranchiseSaleAuctionSession {
        val candidatePool = cities
            .filter { !it.hasFranchise && it.id != franchise.cityId }
            .ifEmpty { InitialLeagueData.getProspectiveMarketPool().filter { it.id != franchise.cityId } }
        val options = candidatePool
            .sortedWith(compareByDescending<MarketCity> { it.overallViabilityScore }.thenByDescending { it.populationMillions })
            .take(4)
            .map { city ->
                RelocationBuyerCityOption(
                    cityId = city.id,
                    cityName = city.name,
                    regionLabel = city.region,
                    populationMillions = city.populationMillions,
                    arenaCapacity = city.arenaCapacity.coerceAtLeast(20000)
                )
            }
        return FranchiseSaleAuctionSession(
            id = "auction_${franchise.id}_y${seasonYear}_w$weekNumber",
            franchiseId = franchise.id,
            franchiseName = franchise.teamFullName,
            currentCityId = franchise.cityId,
            currentCityName = franchise.cityName,
            weeksInReceivership = record.weeksInReceivership,
            saleValueMultiplier = record.saleValueMultiplier,
            payrollSlashed = record.payrollSlashed,
            selectedRelocationCityId = options.firstOrNull()?.cityId,
            relocationCityOptions = options,
            seasonYear = seasonYear,
            weekNumber = weekNumber
        )
    }

    fun resolveFranchiseSaleAuction(
        state: LeagueReceivershipState,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        ruleBook: LeagueRuleBook,
        buyer: FranchiseSaleBuyerType,
        selectedRelocationCityIdOverride: String? = null
    ): ReceivershipSaleOutcome {
        val auction = state.activeSaleAuction
            ?: return ReceivershipSaleOutcome(
                success = false,
                updatedState = state,
                updatedFranchises = franchises,
                updatedCities = cities,
                cashProceedsMillions = 0L,
                fanSentimentDelta = 0,
                ownerApprovalDelta = 0,
                relocatedTeamId = null,
                destinationCityName = null,
                headline = "No active Franchise Sale Auction."
            )
        val team = franchises.firstOrNull { it.id == auction.franchiseId }
            ?: return ReceivershipSaleOutcome(
                success = false,
                updatedState = state.copy(activeSaleAuction = null),
                updatedFranchises = franchises,
                updatedCities = cities,
                cashProceedsMillions = 0L,
                fanSentimentDelta = 0,
                ownerApprovalDelta = 0,
                relocatedTeamId = null,
                destinationCityName = null,
                headline = "Target franchise not found."
            )

        val saleProceeds = auction.effectivePriceMillions(buyer)
        var fanDelta = 0
        var ownerDelta = 0
        var relocatedTeamId: String? = null
        var destinationCityName: String? = null
        var updatedCities = cities

        val updatedFranchises = franchises.map { item ->
            when {
                item.id == team.id -> {
                    when (buyer) {
                        FranchiseSaleBuyerType.LOCAL_BUYER -> {
                            fanDelta = LOCAL_BUYER_FAN_DELTA
                            val newOwner = FranchiseOwner(
                                id = "owner_civic_${team.id}_${auction.seasonYear}",
                                fullName = "Civic Stewardship Group",
                                roleTitle = "Managing Civic Governor",
                                backgroundBio = "Local business coalition preserving ${team.cityName} basketball heritage.",
                                archetype = OwnerArchetype.COMMUNITY_STEWARD
                            )
                            item.copy(
                                isLeagueOwned = false,
                                conflictMeter = 0.0,
                                weeksHeld = 0,
                                hasBlindTrust = false,
                                recusedFromDraftLottery = false,
                                ownerScandalRisk = 12,
                                fanMorale = (item.fanMorale + LOCAL_BUYER_FAN_DELTA).coerceIn(10, 100),
                                fanLoyalty = (item.fanLoyalty + LOCAL_BUYER_FAN_DELTA).coerceIn(10, 100),
                                ownership = item.ownership.copy(
                                    name = "Local Civic Consortium",
                                    type = OwnershipType.COMMUNITY_TRUST,
                                    netWorthBillions = 4.2,
                                    ownerApproval = 86,
                                    primaryOwner = newOwner
                                )
                            )
                        }

                        FranchiseSaleBuyerType.RELOCATION_TYCOON -> {
                            ownerDelta = RELOCATION_TYCOON_OWNER_DELTA
                            val targetCityId = selectedRelocationCityIdOverride
                                ?.takeIf { id -> auction.relocationCityOptions.any { it.cityId == id } }
                                ?: auction.selectedRelocationCityId
                                ?: auction.relocationCityOptions.firstOrNull()?.cityId
                            val chosenOpt = auction.relocationCityOptions.firstOrNull { it.cityId == targetCityId }
                            val destCity = chosenOpt?.let { opt -> cities.firstOrNull { it.id == opt.cityId } }
                            val destName = chosenOpt?.cityName ?: destCity?.name ?: "Seattle"
                            val destId = chosenOpt?.cityId ?: destCity?.id ?: item.cityId
                            val (relocConf, relocDiv) = InitialLeagueData.getGeographicAlignment(
                                cityName = destName,
                                enabledConferences = ruleBook.enabledConferences,
                                enabledDivisions = ruleBook.enabledDivisions
                            )
                            if (destId != item.cityId) {
                                relocatedTeamId = item.id
                                destinationCityName = destName
                                updatedCities = cities.map { c ->
                                    when (c.id) {
                                        destId -> c.copy(hasFranchise = true)
                                        item.cityId -> c.copy(hasFranchise = false)
                                        else -> c
                                    }
                                }
                            }
                            val newOwner = FranchiseOwner(
                                id = "owner_tycoon_${team.id}_${auction.seasonYear}",
                                fullName = "Sterling Vance",
                                roleTitle = "Relocation Majority Owner",
                                backgroundBio = "Arena development magnate financing flagship venues in top expansion markets.",
                                archetype = OwnerArchetype.GLOBAL_EXPANSIONIST
                            )
                            val destBloc = TravelFatigueMarketEngine.inferContinentBloc(
                                cityName = destName,
                                country = destCity?.country.orEmpty(),
                                conference = relocConf
                            )
                            val destTz = TravelFatigueMarketEngine.inferTimeZoneBelt(destName, destBloc)
                            val destRegion = TravelFatigueMarketEngine.normalizeRegion(
                                rawRegion = destCity?.region,
                                cityName = destName,
                                conference = relocConf,
                                isInternationalHint = destCity?.isInternational ?: false
                            )
                            item.copy(
                                cityId = destId,
                                cityName = destName,
                                conference = relocConf,
                                division = relocDiv,
                                divisionId = relocDiv.name,
                                region = destRegion,
                                continentBloc = destBloc,
                                timeZoneBelt = destTz,
                                isLeagueOwned = false,
                                conflictMeter = 0.0,
                                weeksHeld = 0,
                                hasBlindTrust = false,
                                recusedFromDraftLottery = false,
                                ownerScandalRisk = 24,
                                stadiumAge = 0,
                                stadiumCondition = 100,
                                stadiumCapacity = chosenOpt?.arenaCapacity ?: 21500,
                                relocationCount = item.relocationCount + 1,
                                fanBaseMillions = ((chosenOpt?.populationMillions ?: 2.4) * 0.55).coerceAtLeast(1.4),
                                fanMorale = 84,
                                ownership = item.ownership.copy(
                                    name = "Relocation Infrastructure Partners",
                                    type = OwnershipType.PRIVATE_EQUITY,
                                    netWorthBillions = 8.5,
                                    ownerApproval = 90,
                                    primaryOwner = newOwner
                                )
                            )
                        }

                        FranchiseSaleBuyerType.AGGRESSIVE_TECH_BILLIONAIRE -> {
                            val newOwner = FranchiseOwner(
                                id = "owner_tech_${team.id}_${auction.seasonYear}",
                                fullName = "Kaelen Mercer",
                                roleTitle = "Founder & Aggressive Governor",
                                backgroundBio = "High-profile tech disruptor turning every broadcast into prime-time spectacle—with volatility risk.",
                                archetype = OwnerArchetype.ANALYTICS_VISIONARY
                            )
                            item.copy(
                                isLeagueOwned = false,
                                conflictMeter = 0.0,
                                weeksHeld = 0,
                                hasBlindTrust = false,
                                recusedFromDraftLottery = false,
                                tvHypeBonus = item.tvHypeBonus + TECH_BILLIONAIRE_TV_HYPE_BONUS,
                                ownerScandalRisk = TECH_BILLIONAIRE_SCANDAL_RISK,
                                ownership = item.ownership.copy(
                                    name = "Apex Ventures Syndicate",
                                    type = OwnershipType.TECH_BILLIONAIRE,
                                    netWorthBillions = 19.4,
                                    ownerApproval = 84,
                                    primaryOwner = newOwner
                                )
                            )
                        }
                    }
                }

                buyer == FranchiseSaleBuyerType.RELOCATION_TYCOON -> {
                    item.copy(
                        ownership = item.ownership.copy(
                            ownerApproval = (item.ownership.ownerApproval + RELOCATION_TYCOON_OWNER_DELTA).coerceIn(5, 100)
                        )
                    )
                }

                buyer == FranchiseSaleBuyerType.LOCAL_BUYER -> {
                    item.copy(
                        fanMorale = (item.fanMorale + 5).coerceIn(10, 100)
                    )
                }

                else -> item
            }
        }

        val headline = when (buyer) {
            FranchiseSaleBuyerType.LOCAL_BUYER ->
                "FRANCHISE SOLD (LOCAL BUYER): ${team.teamFullName} sold for \$${saleProceeds}M to Local Civic Consortium (+15 Fan Sentiment, club stays in ${team.cityName})."
            FranchiseSaleBuyerType.RELOCATION_TYCOON ->
                "FRANCHISE SOLD (RELOCATION TYCOON): ${team.nickname} sold for \$${saleProceeds}M and relocated to ${destinationCityName ?: "a new city"} (+15 Owner Approval)."
            FranchiseSaleBuyerType.AGGRESSIVE_TECH_BILLIONAIRE ->
                "FRANCHISE SOLD (TECH BILLIONAIRE): ${team.teamFullName} sold for \$${saleProceeds}M to Kaelen Mercer (+TV Hype Boost, elevated future scandal risk)."
        }

        val nextRecords = state.recordsByFranchiseId - team.id
        val nextShowModal = if (state.showInterimOwnerFranchiseId == team.id) null else state.showInterimOwnerFranchiseId
        val nextState = state.copy(
            recordsByFranchiseId = nextRecords,
            activeSaleAuction = null,
            activeTribunal = null,
            activeBlockbusterVeto = state.activeBlockbusterVeto?.takeUnless { it.receivershipFranchiseId == team.id },
            showInterimOwnerFranchiseId = nextShowModal,
            saleHistory = (listOf(headline) + state.saleHistory).take(20),
            lastHeadline = headline
        )

        return ReceivershipSaleOutcome(
            success = true,
            updatedState = nextState,
            updatedFranchises = updatedFranchises,
            updatedCities = updatedCities,
            cashProceedsMillions = saleProceeds,
            fanSentimentDelta = fanDelta,
            ownerApprovalDelta = ownerDelta,
            relocatedTeamId = relocatedTeamId,
            destinationCityName = destinationCityName,
            headline = headline
        )
    }
}
