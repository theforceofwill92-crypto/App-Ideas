package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.random.Random

enum class TradeRumorHeat(
    val label: String,
    val badgeHex: Long
) {
    WHISPER("WHISPER", 0xFF06B6D4),
    HEATING_UP("HEATING UP", 0xFFF59E0B),
    IMMINENT("IMMINENT", 0xFFEF4444),
    BLOCKBUSTER("BLOCKBUSTER", 0xFF8B5CF6)
}

enum class TradeDemandReason(
    val label: String,
    val quoteTemplate: String
) {
    CHAMPIONSHIP_WINDOW(
        label = "Title Contention Window",
        quoteTemplate = "I want to compete for a championship right now—front office patience has run out."
    ),
    LOCKER_ROOM_FRICTION(
        label = "Front Office Friction",
        quoteTemplate = "Our tactical direction and roster investment aren't aligned anymore. It's time for a fresh start."
    ),
    SMALL_MARKET_SPOTLIGHT(
        label = "Prime-Time Spotlight",
        quoteTemplate = "My camp has submitted a list of marquee contenders ahead of the trade deadline."
    ),
    CONTRACT_MAX_EXTENSION(
        label = "Extension Standoff",
        quoteTemplate = "Without a max extension commitment, moving me before the deadline serves both sides."
    )
}

enum class SuperstarDemandStatus(
    val label: String,
    val badgeHex: Long
) {
    ACTIVE("LIVE DEMAND", 0xFFEF4444),
    TRADED_TO_CONTENDER("TRADED TO CONTENDER", 0xFF10B981),
    TAMPERING_INVESTIGATED("TAMPERING FINED", 0xFFF59E0B),
    BLOCKED_FORCED_STAY("HELD BY CLUB", 0xFF3B82F6),
    EXPIRED_UNRESOLVED("DEADLINE PASSED", 0xFF64748B)
}

enum class SuperstarDemandResolutionChoice(
    val title: String,
    val badge: String,
    val summary: String
) {
    BROKER_BLOCKBUSTER(
        title = "Fast-Track Blockbuster Deal",
        badge = "RATIFY SWAP",
        summary = "Approve the star-to-contender package now (+Valuation, +TV & Fan Buzz, -Small Market Approval)."
    ),
    INVESTIGATE_TAMPERING(
        title = "Launch Anti-Tampering Probe",
        badge = "INTEGRITY FINES",
        summary = "Fine suitors +\$4M Cash, +4 Integrity, +3 Owner Approval, -4 Union Satisfaction."
    ),
    ENFORCE_CONTRACT(
        title = "Hold Firm & Enforce Contract",
        badge = "STAY PUT",
        summary = "Deny public demand precedent (+5 Owner Approval, -5 Union Happiness, -4 Club Fan Morale)."
    )
}

@Immutable
data class TradeRumorItem(
    val id: String,
    val week: Int,
    val heat: TradeRumorHeat,
    val reporterHandle: String,
    val headline: String,
    val sourceFranchiseId: String,
    val targetFranchiseId: String,
    val featuredPlayerName: String,
    val featuredPlayerRating: Int,
    val timestampLabel: String
)

@Immutable
data class SuperstarTradeDemand(
    val id: String,
    val seasonYear: Int,
    val weekIssued: Int,
    val playerId: String,
    val playerName: String,
    val playerPosition: String,
    val playerOverallRating: Int,
    val playerAge: Int,
    val playerSalaryMillions: Long,
    val currentFranchiseId: String,
    val currentFranchiseName: String,
    val preferredDestinationIds: List<String>,
    val preferredDestinationNames: List<String>,
    val demandReason: TradeDemandReason,
    val publicStatement: String,
    val urgencyLevel: Int = 2, // 1..3
    val status: SuperstarDemandStatus = SuperstarDemandStatus.ACTIVE,
    val suggestedBlockbusterProposal: TradeProposal? = null,
    val resolutionNote: String? = null
)

@Immutable
data class TradeDeadlineFrenzyState(
    val isFrenzyActive: Boolean = false,
    val frenzyWaveCount: Int = 0,
    val hoursRemainingInWindow: Int = 72,
    val rumorTicker: List<TradeRumorItem> = emptyList(),
    val superstarDemands: List<SuperstarTradeDemand> = emptyList(),
    val lastFrenzyHeadline: String = "Trade wire quiet ahead of mid-season deadline window.",
    val triggeredDemandSeasonYears: Set<Int> = emptySet()
) {
    val activeDemands: List<SuperstarTradeDemand>
        get() = superstarDemands.filter { it.status == SuperstarDemandStatus.ACTIVE }

    val countdownLabel: String
        get() = when {
            hoursRemainingInWindow <= 2 -> "FINAL HOUR BUZZER"
            hoursRemainingInWindow <= 12 -> "T-${hoursRemainingInWindow}H DEADLINE SPRINT"
            else -> "T-${hoursRemainingInWindow}H TO DEADLINE"
        }
}

data class TradeDeadlineTickResult(
    val updatedState: TradeDeadlineFrenzyState,
    val newlyGeneratedProposal: TradeProposal? = null,
    val newlyIssuedDemand: SuperstarTradeDemand? = null,
    val newsHeadlines: List<String> = emptyList()
)

data class SuperstarDemandResolutionResult(
    val updatedState: TradeDeadlineFrenzyState,
    val proposalToRatify: TradeProposal? = null,
    val cashDeltaMillions: Long = 0L,
    val valuationDeltaMillions: Long = 0L,
    val ownerApprovalDelta: Int = 0,
    val smallMarketDelta: Int = 0,
    val bigMarketDelta: Int = 0,
    val unionSatisfactionDelta: Int = 0,
    val leagueIntegrityDelta: Int = 0,
    val fanCasualDelta: Int = 0,
    val fanDieHardDelta: Int = 0,
    val affectedFranchiseId: String = "",
    val clubMoraleDelta: Int = 0,
    val headline: String
)

object TradeDeadlineFrenzyEngine {

    private val insiderHandles = listOf(
        "@WireInsider",
        "@DeadlinePulse",
        "@CapChronicle",
        "@LeagueScoops",
        "@FrontOfficeBeat"
    )

    fun isFrenzyWindow(
        currentWeek: Int,
        seasonPhase: SeasonPhase,
        tradeRules: TradeRules
    ): Boolean {
        val openOrPreDeadlineAllStar = tradeRules.isTradeWindowOpen(currentWeek, seasonPhase) ||
            (seasonPhase == SeasonPhase.ALL_STAR_INTERNATIONAL && currentWeek <= tradeRules.tradeDeadlineWeek)
        if (!openOrPreDeadlineAllStar) return false
        val frenzyStart = (tradeRules.tradeDeadlineWeek - 2).coerceAtLeast(1)
        return currentWeek >= frenzyStart
    }

    fun generateWeeklyRumors(
        week: Int,
        seasonYear: Int,
        franchises: List<Franchise>,
        tradeRules: TradeRules,
        hoursRemaining: Int,
        count: Int = 4,
        seedSalt: Int = 0
    ): List<TradeRumorItem> {
        if (franchises.size < 2) return emptyList()
        val rng = Random(seasonYear * 997 + week * 131 + seedSalt * 37 + franchises.size * 17)
        val sortedByRecord = franchises.filter { it.roster.isNotEmpty() }.sortedByDescending { it.winPct }
        if (sortedByRecord.size < 2) return emptyList()

        val contenders = sortedByRecord.take((sortedByRecord.size / 2).coerceAtLeast(1))
        val sellers = sortedByRecord.drop((sortedByRecord.size / 2).coerceAtLeast(1)).ifEmpty { sortedByRecord.takeLast(1) }

        val timeBadge = when {
            hoursRemaining <= 2 -> "DEADLINE -1H"
            hoursRemaining <= 12 -> "DEADLINE -${hoursRemaining}H"
            hoursRemaining <= 24 -> "DEADLINE -24H"
            else -> "WK $week WIRE"
        }

        val items = mutableListOf<TradeRumorItem>()
        for (i in 0 until count.coerceIn(1, 6)) {
            val seller = sellers[(i + rng.nextInt(sellers.size)) % sellers.size]
            val buyer = contenders.firstOrNull { it.id != seller.id }
                ?: sortedByRecord.first { it.id != seller.id }

            val candidate = when {
                i == 0 -> seller.tradeBlockPlayers.maxByOrNull { it.overallRating }
                    ?: seller.roster.maxByOrNull { it.overallRating }
                i % 2 == 1 -> seller.roster.minByOrNull { it.contractYearsRemaining }
                    ?: seller.roster.firstOrNull()
                else -> buyer.tradeBlockPlayers.firstOrNull()
                    ?: seller.roster.sortedByDescending { it.overallRating }.getOrNull(1)
                    ?: seller.roster.firstOrNull()
            } ?: continue

            val heat = when {
                candidate.overallRating >= 88 || hoursRemaining <= 6 -> if (i == 0) TradeRumorHeat.BLOCKBUSTER else TradeRumorHeat.IMMINENT
                week >= tradeRules.tradeDeadlineWeek - 1 -> if (i % 2 == 0) TradeRumorHeat.IMMINENT else TradeRumorHeat.HEATING_UP
                candidate.overallRating >= 82 -> TradeRumorHeat.HEATING_UP
                else -> TradeRumorHeat.WHISPER
            }

            val handle = insiderHandles[(i + week + seedSalt) % insiderHandles.size]
            val headline = when (heat) {
                TradeRumorHeat.BLOCKBUSTER ->
                    "${buyer.nickname} & ${seller.nickname} in advanced blockbuster talks centered on ${candidate.name} (${candidate.overallRating} OVR ${candidate.position})!"
                TradeRumorHeat.IMMINENT ->
                    "Sources: ${buyer.cityName} pressing hard before W${tradeRules.tradeDeadlineWeek} buzzer for ${seller.nickname}'s ${candidate.name} (\$${candidate.salaryMillions}M)."
                TradeRumorHeat.HEATING_UP ->
                    "Scouts spotted at ${seller.nickname} game—rival GMs inquiring on ${candidate.name} (${candidate.contractYearsRemaining}y deal remaining)."
                TradeRumorHeat.WHISPER ->
                    "League executives monitoring ${buyer.nickname}'s pursuit of ${candidate.position} depth as deadline countdown hits $timeBadge."
            }

            items.add(
                TradeRumorItem(
                    id = "rumor_${seasonYear}_w${week}_s${seedSalt}_$i",
                    week = week,
                    heat = heat,
                    reporterHandle = handle,
                    headline = headline,
                    sourceFranchiseId = seller.id,
                    targetFranchiseId = buyer.id,
                    featuredPlayerName = candidate.name,
                    featuredPlayerRating = candidate.overallRating,
                    timestampLabel = timeBadge
                )
            )
        }

        return items.sortedByDescending { it.heat.ordinal }
    }

    fun buildSuperstarTradeDemand(
        week: Int,
        seasonYear: Int,
        franchises: List<Franchise>,
        tradeRules: TradeRules,
        unionAgreement: LaborUnionAgreement,
        capStrictness: SalaryCapStrictness,
        existingDemandedPlayerIds: Set<String> = emptySet(),
        seedSalt: Int = 0
    ): SuperstarTradeDemand? {
        if (franchises.size < 2) return null
        val sortedByRecord = franchises.filter { it.roster.isNotEmpty() }.sortedByDescending { it.winPct }
        if (sortedByRecord.size < 2) return null

        // Target a star on a non-#1 seed / lower winPct club so contenders make believable suitors
        val candidatePool = sortedByRecord.drop(1)
            .flatMap { team ->
                team.roster
                    .filter { !it.isRetired && it.id !in existingDemandedPlayerIds }
                    .map { player -> team to player }
            }
            .ifEmpty {
                franchises.flatMap { team -> team.roster.filter { !it.isRetired }.map { team to it } }
            }

        val chosenPair = candidatePool
            .sortedWith(
                compareByDescending<Pair<Franchise, RosterPlayer>> { it.second.overallRating >= 85 }
                    .thenBy { it.first.winPct }
                    .thenByDescending { it.second.overallRating }
                    .thenBy { it.second.morale }
            )
            .drop(seedSalt % candidatePool.size.coerceAtLeast(1))
            .firstOrNull()
            ?: candidatePool.maxByOrNull { it.second.overallRating }
            ?: return null

        val seller = chosenPair.first
        val star = chosenPair.second

        val destinations = sortedByRecord
            .filter { it.id != seller.id && it.roster.isNotEmpty() }
            .sortedWith(
                compareByDescending<Franchise> { it.winPct }
                    .thenByDescending { it.fanBaseMillions }
            )
            .take(3)
        if (destinations.isEmpty()) return null
        val primaryBuyer = destinations.first()

        val reason = when {
            seller.winPct < 0.48 -> TradeDemandReason.CHAMPIONSHIP_WINDOW
            star.morale < 68 -> TradeDemandReason.LOCKER_ROOM_FRICTION
            seller.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL -> TradeDemandReason.SMALL_MARKET_SPOTLIGHT
            else -> TradeDemandReason.CONTRACT_MAX_EXTENSION
        }

        val blockbuster = buildCapLegalBlockbusterProposalForDestinations(
            week = week,
            seasonYear = seasonYear,
            candidateBuyers = (destinations + sortedByRecord.filter { it.id != seller.id }).distinctBy { it.id },
            seller = seller,
            demandedStar = star,
            tradeRules = tradeRules,
            unionAgreement = unionAgreement,
            capStrictness = capStrictness
        )

        val actualBuyerName = franchises.firstOrNull { it.id == blockbuster.teamAId }?.teamFullName
        val orderedDestNames = listOfNotNull(actualBuyerName)
            .plus(destinations.map { it.teamFullName })
            .distinct()
            .take(3)
        val orderedDestIds = listOf(blockbuster.teamAId)
            .plus(destinations.map { it.id })
            .distinct()
            .take(3)
        val destLabel = orderedDestNames.joinToString(", ") { full ->
            franchises.firstOrNull { it.teamFullName == full }?.nickname ?: full
        }
        return SuperstarTradeDemand(
            id = "demand_${seasonYear}_w${week}_${star.id}_$seedSalt",
            seasonYear = seasonYear,
            weekIssued = week,
            playerId = star.id,
            playerName = star.name,
            playerPosition = star.position,
            playerOverallRating = star.overallRating,
            playerAge = star.age,
            playerSalaryMillions = star.salaryMillions,
            currentFranchiseId = seller.id,
            currentFranchiseName = seller.teamFullName,
            preferredDestinationIds = orderedDestIds,
            preferredDestinationNames = orderedDestNames,
            demandReason = reason,
            publicStatement = "\"${reason.quoteTemplate}\" — ${star.name} (${star.overallRating} OVR) eyeing $destLabel before the Week ${tradeRules.tradeDeadlineWeek} deadline.",
            urgencyLevel = if (week >= tradeRules.tradeDeadlineWeek) 3 else 2,
            status = SuperstarDemandStatus.ACTIVE,
            suggestedBlockbusterProposal = blockbuster
        )
    }

    fun buildCapLegalBlockbusterProposalForDestinations(
        week: Int,
        seasonYear: Int,
        candidateBuyers: List<Franchise>,
        seller: Franchise,
        demandedStar: RosterPlayer,
        tradeRules: TradeRules,
        unionAgreement: LaborUnionAgreement,
        capStrictness: SalaryCapStrictness
    ): TradeProposal {
        val validBuyers = candidateBuyers.filter { it.id != seller.id && it.roster.isNotEmpty() }
        for (buyer in validBuyers) {
            val proposal = buildCapLegalBlockbusterProposal(
                week = week,
                seasonYear = seasonYear,
                buyer = buyer,
                seller = seller,
                demandedStar = demandedStar,
                tradeRules = tradeRules,
                unionAgreement = unionAgreement,
                capStrictness = capStrictness
            )
            if (proposal.salaryCapCompliant) return proposal
        }
        val fallbackBuyer = validBuyers.first()
        return buildCapLegalBlockbusterProposal(
            week = week,
            seasonYear = seasonYear,
            buyer = fallbackBuyer,
            seller = seller,
            demandedStar = demandedStar,
            tradeRules = tradeRules,
            unionAgreement = unionAgreement,
            capStrictness = capStrictness
        )
    }

    private fun buildCapLegalBlockbusterProposal(
        week: Int,
        seasonYear: Int,
        buyer: Franchise,
        seller: Franchise,
        demandedStar: RosterPlayer,
        tradeRules: TradeRules,
        unionAgreement: LaborUnionAgreement,
        capStrictness: SalaryCapStrictness
    ): TradeProposal {
        val availableBuyerPlayers = buyer.roster
            .filter { it.id != demandedStar.id && !it.isRetired }
            .sortedWith(
                compareBy<RosterPlayer> { abs(it.salaryMillions - demandedStar.salaryMillions) }
                    .thenBy { it.age }
            )

        val picks = if (tradeRules.allowDraftPickTrading) {
            buyer.draftPicks
                .filter { !it.isForfeited }
                .sortedWith(compareBy<DraftPick> { it.year }.thenBy { it.round })
                .take(if (demandedStar.overallRating >= 88) 2 else 1)
                .ifEmpty {
                    listOf(
                        DraftPick(
                            id = "pick_frenzy_${buyer.id}_${seasonYear + 1}_r1",
                            year = seasonYear + 1,
                            round = 1,
                            originalFranchiseId = buyer.id,
                            originalFranchiseName = buyer.teamFullName,
                            currentFranchiseId = buyer.id
                        )
                    )
                }
        } else emptyList()

        // Search single-player, two-player, and three-player combinations for a cap-legal match
        val candidatePackages = mutableListOf<List<RosterPlayer>>()
        val topPool = availableBuyerPlayers.take(8)
        for (p in topPool) {
            candidatePackages.add(listOf(p))
        }
        for (i in topPool.indices) {
            for (j in i + 1 until topPool.size) {
                candidatePackages.add(listOf(topPool[i], topPool[j]))
            }
        }
        val byDescSalary = availableBuyerPlayers.sortedByDescending { it.salaryMillions }
        if (byDescSalary.size >= 3) {
            candidatePackages.add(byDescSalary.take(3))
        }
        val cheapest = availableBuyerPlayers.minByOrNull { it.salaryMillions }
        if (cheapest != null) candidatePackages.add(listOf(cheapest))

        var chosenOutgoing = listOfNotNull(availableBuyerPlayers.firstOrNull())
        var foundLegal = false
        for (pkg in candidatePackages) {
            val check = TradeEngine.validateTradeLegality(
                teamA = buyer,
                teamB = seller,
                teamASendsPlayers = pkg,
                teamASendsPicks = picks,
                teamBSendsPlayers = listOf(demandedStar),
                teamBSendsPicks = emptyList(),
                unionAgreement = unionAgreement,
                tradeRules = tradeRules,
                capStrictness = capStrictness
            )
            if (check.isLegal) {
                chosenOutgoing = pkg
                foundLegal = true
                break
            }
        }

        val aVal = chosenOutgoing.sumOf { it.tradeValue } + picks.sumOf { it.tradeValue }
        val bVal = demandedStar.tradeValue
        val fairness = TradeEngine.calculateFairnessScore(aVal, bVal)

        return TradeProposal(
            id = "trade_demand_${buyer.id}_${seller.id}_w${week}_${abs(demandedStar.id.hashCode()) % 10000}",
            weekProposed = week,
            teamAId = buyer.id,
            teamAName = buyer.teamFullName,
            teamBId = seller.id,
            teamBName = seller.teamFullName,
            teamASendsPlayers = chosenOutgoing,
            teamASendsPicks = picks,
            teamASendsCashMillions = 0L,
            teamBSendsPlayers = listOf(demandedStar),
            teamBSendsPicks = emptyList(),
            teamBSendsCashMillions = 0L,
            status = TradeStatus.PENDING_REVIEW,
            rationaleTeamA = "Blockbuster deadline push: ${buyer.teamFullName} acquires unhappy star ${demandedStar.name} (${demandedStar.overallRating} OVR) for title run.",
            rationaleTeamB = "${seller.teamFullName} pivots off trade demand, landing ${chosenOutgoing.joinToString { it.name }} + draft equity.",
            fairnessScore = fairness,
            salaryCapCompliant = foundLegal,
            commissionerReviewNotes = "Triggered by ${demandedStar.name} Mid-Season Superstar Trade Demand."
        )
    }

    fun processWeeklyFrenzyTick(
        current: TradeDeadlineFrenzyState,
        seasonYear: Int,
        nextWeek: Int,
        nextPhase: SeasonPhase,
        franchises: List<Franchise>,
        tradeRules: TradeRules,
        unionAgreement: LaborUnionAgreement,
        capStrictness: SalaryCapStrictness
    ): TradeDeadlineTickResult {
        val windowOpenOrPreDeadlineAllStar = tradeRules.isTradeWindowOpen(nextWeek, nextPhase) ||
            (nextPhase == SeasonPhase.ALL_STAR_INTERNATIONAL && nextWeek <= tradeRules.tradeDeadlineWeek)
        if (!windowOpenOrPreDeadlineAllStar) {
            val expiredDemands = current.superstarDemands.map { d ->
                if (d.status == SuperstarDemandStatus.ACTIVE) {
                    d.copy(
                        status = SuperstarDemandStatus.EXPIRED_UNRESOLVED,
                        resolutionNote = "Trade deadline passed with star remaining on ${d.currentFranchiseName}."
                    )
                } else d
            }
            return TradeDeadlineTickResult(
                updatedState = current.copy(
                    isFrenzyActive = false,
                    hoursRemainingInWindow = 0,
                    superstarDemands = expiredDemands,
                    lastFrenzyHeadline = if (current.isFrenzyActive) {
                        "Trade deadline buzzer sounded—all pending deadline rumors closed."
                    } else current.lastFrenzyHeadline
                )
            )
        }

        val inFrenzy = isFrenzyWindow(nextWeek, nextPhase, tradeRules)
        val weeksLeft = (tradeRules.tradeDeadlineWeek - nextWeek).coerceAtLeast(0)
        val hoursLeft = when {
            weeksLeft == 0 -> 12
            weeksLeft == 1 -> 36
            weeksLeft == 2 -> 64
            else -> 72 + (weeksLeft - 2) * 24
        }

        val rumors = generateWeeklyRumors(
            week = nextWeek,
            seasonYear = seasonYear,
            franchises = franchises,
            tradeRules = tradeRules,
            hoursRemaining = hoursLeft,
            count = if (inFrenzy) 4 else 2,
            seedSalt = current.frenzyWaveCount
        )

        val news = mutableListOf<String>()
        var issuedDemand: SuperstarTradeDemand? = null
        val updatedDemands = current.superstarDemands.toMutableList()
        val updatedYears = current.triggeredDemandSeasonYears.toMutableSet()

        val triggerWeek = (tradeRules.tradeDeadlineWeek - 1).coerceAtLeast(2)
        if (inFrenzy &&
            nextWeek >= triggerWeek &&
            seasonYear !in updatedYears &&
            updatedDemands.none { it.status == SuperstarDemandStatus.ACTIVE && it.seasonYear == seasonYear }
        ) {
            val demand = buildSuperstarTradeDemand(
                week = nextWeek,
                seasonYear = seasonYear,
                franchises = franchises,
                tradeRules = tradeRules,
                unionAgreement = unionAgreement,
                capStrictness = capStrictness,
                existingDemandedPlayerIds = updatedDemands.map { it.playerId }.toSet(),
                seedSalt = current.frenzyWaveCount
            )
            if (demand != null) {
                issuedDemand = demand
                updatedDemands.add(0, demand)
                updatedYears.add(seasonYear)
                news.add(
                    "BREAKING TRADE DEMAND: ${demand.currentFranchiseName} star ${demand.playerName} (${demand.playerOverallRating} OVR) demands mid-season trade to ${demand.preferredDestinationNames.firstOrNull() ?: "a contender"}!"
                )
            }
        }

        if (inFrenzy && rumors.isNotEmpty()) {
            news.add("DEADLINE WIRE (${rumors.first().reporterHandle}): ${rumors.first().headline}")
        }

        val headline = issuedDemand?.let {
            "FRENZY ALERT: ${it.playerName} demanded out! ${rumors.size} live wire rumors pulsing."
        } ?: if (inFrenzy) {
            "MID-SEASON DEADLINE FRENZY ACTIVE: ${rumors.firstOrNull()?.headline ?: "Front offices working the phones."}"
        } else {
            "Early season trade wire: ${rumors.size} scouting whisper(s) logged."
        }

        return TradeDeadlineTickResult(
            updatedState = current.copy(
                isFrenzyActive = inFrenzy,
                frenzyWaveCount = current.frenzyWaveCount + 1,
                hoursRemainingInWindow = hoursLeft,
                rumorTicker = (rumors + current.rumorTicker).distinctBy { it.id }.take(18),
                superstarDemands = updatedDemands.take(12),
                lastFrenzyHeadline = headline,
                triggeredDemandSeasonYears = updatedYears
            ),
            newlyGeneratedProposal = issuedDemand?.suggestedBlockbusterProposal,
            newlyIssuedDemand = issuedDemand,
            newsHeadlines = news
        )
    }

    fun triggerManualDeadlineRush(
        current: TradeDeadlineFrenzyState,
        seasonYear: Int,
        currentWeek: Int,
        franchises: List<Franchise>,
        tradeRules: TradeRules,
        unionAgreement: LaborUnionAgreement,
        capStrictness: SalaryCapStrictness
    ): TradeDeadlineTickResult {
        val nextWave = current.frenzyWaveCount + 1
        val nextHours = (current.hoursRemainingInWindow - 12).coerceAtLeast(1)
        val freshRumors = generateWeeklyRumors(
            week = currentWeek,
            seasonYear = seasonYear,
            franchises = franchises,
            tradeRules = tradeRules,
            hoursRemaining = nextHours,
            count = 4,
            seedSalt = nextWave + 7
        )

        var newDemand: SuperstarTradeDemand? = null
        val updatedDemands = current.superstarDemands.toMutableList()
        if (updatedDemands.none { it.status == SuperstarDemandStatus.ACTIVE }) {
            newDemand = buildSuperstarTradeDemand(
                week = currentWeek,
                seasonYear = seasonYear,
                franchises = franchises,
                tradeRules = tradeRules,
                unionAgreement = unionAgreement,
                capStrictness = capStrictness,
                existingDemandedPlayerIds = updatedDemands.map { it.playerId }.toSet(),
                seedSalt = nextWave
            )
            if (newDemand != null) {
                updatedDemands.add(0, newDemand)
            }
        }

        val generatedProposal = newDemand?.suggestedBlockbusterProposal
            ?: TradeEngine.generateRealisticTradeOffer(currentWeek, franchises, tradeRules)

        val news = buildList {
            if (newDemand != null) {
                add("TRADE DEADLINE SHOCKWAVE: ${newDemand.playerName} (${newDemand.playerOverallRating} OVR) shocks ${newDemand.currentFranchiseName} with public trade demand!")
            }
            freshRumors.firstOrNull()?.let {
                add("DEADLINE RUSH (${it.reporterHandle}): ${it.headline}")
            }
        }

        return TradeDeadlineTickResult(
            updatedState = current.copy(
                isFrenzyActive = true,
                frenzyWaveCount = nextWave,
                hoursRemainingInWindow = nextHours,
                rumorTicker = (freshRumors + current.rumorTicker).distinctBy { it.id }.take(18),
                superstarDemands = updatedDemands.take(12),
                lastFrenzyHeadline = if (newDemand != null) {
                    "SHOCK TRADE DEMAND: ${newDemand.playerName} wants out before T-${nextHours}h deadline!"
                } else {
                    "Deadline Rush Wave #$nextWave: ${freshRumors.firstOrNull()?.headline ?: "New contender offers hitting the desk!"}"
                }
            ),
            newlyGeneratedProposal = generatedProposal,
            newlyIssuedDemand = newDemand,
            newsHeadlines = news
        )
    }

    fun resolveSuperstarDemand(
        current: TradeDeadlineFrenzyState,
        demandId: String,
        choice: SuperstarDemandResolutionChoice
    ): SuperstarDemandResolutionResult? {
        val demand = current.superstarDemands.firstOrNull { it.id == demandId } ?: return null
        val nextStatus = when (choice) {
            SuperstarDemandResolutionChoice.BROKER_BLOCKBUSTER -> SuperstarDemandStatus.TRADED_TO_CONTENDER
            SuperstarDemandResolutionChoice.INVESTIGATE_TAMPERING -> SuperstarDemandStatus.TAMPERING_INVESTIGATED
            SuperstarDemandResolutionChoice.ENFORCE_CONTRACT -> SuperstarDemandStatus.BLOCKED_FORCED_STAY
        }

        val note = when (choice) {
            SuperstarDemandResolutionChoice.BROKER_BLOCKBUSTER ->
                "Commissioner fast-tracked blockbuster trade to ${demand.preferredDestinationNames.firstOrNull() ?: "contender"}."
            SuperstarDemandResolutionChoice.INVESTIGATE_TAMPERING ->
                "Anti-tampering probe levied \$4M fine on back-channel suitors; integrity reinforced."
            SuperstarDemandResolutionChoice.ENFORCE_CONTRACT ->
                "Commissioner upheld club contract rights; ${demand.playerName} remains with ${demand.currentFranchiseName}."
        }

        val updatedList = current.superstarDemands.map {
            if (it.id == demandId) it.copy(status = nextStatus, resolutionNote = note) else it
        }
        val nextState = current.copy(
            superstarDemands = updatedList,
            lastFrenzyHeadline = note
        )

        return when (choice) {
            SuperstarDemandResolutionChoice.BROKER_BLOCKBUSTER -> SuperstarDemandResolutionResult(
                updatedState = nextState,
                proposalToRatify = demand.suggestedBlockbusterProposal,
                cashDeltaMillions = 3L,
                valuationDeltaMillions = 12L,
                ownerApprovalDelta = 0,
                smallMarketDelta = -4,
                bigMarketDelta = +5,
                unionSatisfactionDelta = +6,
                leagueIntegrityDelta = -1,
                fanCasualDelta = +7,
                fanDieHardDelta = +2,
                affectedFranchiseId = demand.currentFranchiseId,
                clubMoraleDelta = -3,
                headline = "BLOCKBUSTER DEADLINE DEAL: ${demand.playerName} (${demand.playerOverallRating} OVR) dealt from ${demand.currentFranchiseName} in ratings-boosting shakeup!"
            )
            SuperstarDemandResolutionChoice.INVESTIGATE_TAMPERING -> SuperstarDemandResolutionResult(
                updatedState = nextState,
                cashDeltaMillions = 4L,
                valuationDeltaMillions = 2L,
                ownerApprovalDelta = +3,
                smallMarketDelta = +5,
                bigMarketDelta = -2,
                unionSatisfactionDelta = -4,
                leagueIntegrityDelta = +5,
                fanCasualDelta = -1,
                fanDieHardDelta = +4,
                affectedFranchiseId = demand.currentFranchiseId,
                clubMoraleDelta = +2,
                headline = "TAMPERING PROBE RULING: League fines suitors \$4M over ${demand.playerName} back-channel leaks (+5 Integrity, +5 Small-Market Approval)."
            )
            SuperstarDemandResolutionChoice.ENFORCE_CONTRACT -> SuperstarDemandResolutionResult(
                updatedState = nextState,
                cashDeltaMillions = 0L,
                valuationDeltaMillions = 0L,
                ownerApprovalDelta = +5,
                smallMarketDelta = +6,
                bigMarketDelta = +3,
                unionSatisfactionDelta = -6,
                leagueIntegrityDelta = +3,
                fanCasualDelta = -2,
                fanDieHardDelta = +2,
                affectedFranchiseId = demand.currentFranchiseId,
                clubMoraleDelta = -4,
                headline = "CONTRACT MANDATE ENFORCED: Commissioner rejects ${demand.playerName}'s public trade demand (+5 Owner Approval, -6 Union Happiness)."
            )
        }
    }
}
