package com.example.model

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.random.Random

object TradeEngine {

    fun generateDefaultRosterForFranchise(
        franchiseId: String,
        cityName: String,
        sportType: SportType,
        baseRating: Int,
        playerMakeup: PlayerMakeup = PlayerMakeup.MIXED_COED,
        seedYear: Int = 2026,
        salaryScaleFactor: Double = 1.0
    ): List<RosterPlayer> {
        val random = Random(franchiseId.hashCode())
        val positions = sportType.starterPositions
        val archetypes = sportType.archetypes

        // 5 Starters (indices 0..4) + 3 Bench Rotation Reserves (indices 5..7)
        val benchPositions = sportType.benchDepthPositions
        val rosterSlots = positions.mapIndexed { idx, p -> Triple(idx, p, true) } +
            benchPositions.mapIndexed { bIdx, p -> Triple(5 + bIdx, p, false) }

        return rosterSlots.map { (index, pos, starter) ->
            val ratingOffset = when (index) {
                0 -> random.nextInt(3, 7) // Star Player
                1 -> random.nextInt(1, 4) // Secondary Co-Star
                2 -> random.nextInt(-2, 2) // Starting Contributor
                3 -> random.nextInt(-4, 0) // Solid Starter
                4 -> random.nextInt(-5, -1) // 5th Starter
                5 -> random.nextInt(-6, -2) // Sixth Man / Top Guard Backup
                6 -> random.nextInt(-8, -3) // Rotation Wing/Forward Backup
                else -> random.nextInt(-10, -4) // Frontcourt / Depth Reserve
            }
            val rating = (baseRating + ratingOffset).coerceIn(67, 95)
            val age = random.nextInt(21, 34)
            val rawSalary = when {
                rating >= 90 -> random.nextLong(32L, 44L)
                rating >= 85 -> random.nextLong(22L, 31L)
                rating >= 80 -> random.nextLong(14L, 21L)
                rating >= 75 -> random.nextLong(7L, 13L)
                else -> random.nextLong(4L, 7L)
            }
            val salary = (rawSalary * salaryScaleFactor).roundToLong().coerceAtLeast(1L)
            val contractYears = random.nextInt(1, 5)
            val fPool = ProceduralNamePools.firstNamesFor(playerMakeup)
            val fn = if (playerMakeup == PlayerMakeup.MIXED_COED) {
                val chosen = if (index % 2 == 0) ProceduralNamePools.maleFirstNames else ProceduralNamePools.femaleFirstNames
                chosen[(random.nextInt(chosen.size) + index * 2) % chosen.size]
            } else {
                fPool[(random.nextInt(fPool.size) + index * 2) % fPool.size]
            }
            val ln = ProceduralNamePools.lastNames[(random.nextInt(ProceduralNamePools.lastNames.size) + kotlin.math.abs(franchiseId.hashCode()) + index) % ProceduralNamePools.lastNames.size]

            val draftYear = (seedYear - (age - 20).coerceIn(0, 14)).coerceAtLeast(seedYear - 14)
            val draftPick = when {
                rating >= 90 -> ((abs(franchiseId.hashCode() + index) % 5) + 1)
                rating >= 84 -> ((abs(franchiseId.hashCode() + index) % 12) + 3)
                rating >= 78 -> ((abs(franchiseId.hashCode() + index) % 22) + 10)
                else -> ((abs(franchiseId.hashCode() + index) % 30) + 25)
            }

            RosterPlayer(
                id = "player_${franchiseId}_$index",
                name = "$fn $ln",
                franchiseId = franchiseId,
                position = pos,
                overallRating = rating,
                age = age,
                salaryMillions = salary,
                contractYearsRemaining = contractYears,
                archetype = archetypes[(index + random.nextInt(archetypes.size)) % archetypes.size],
                depthOrder = index,
                isStarter = starter,
                activeInjury = null,
                draftYear = draftYear,
                draftPick = draftPick
            )
        }
    }

    fun generateDefaultDraftPicksForFranchise(
        franchiseId: String,
        franchiseName: String,
        currentYear: Int
    ): List<DraftPick> {
        val picks = mutableListOf<DraftPick>()
        for (yearOffset in 0..2) {
            val pickYear = currentYear + yearOffset
            picks.add(
                DraftPick(
                    id = "pick_${franchiseId}_${pickYear}_r1",
                    year = pickYear,
                    round = 1,
                    originalFranchiseId = franchiseId,
                    originalFranchiseName = franchiseName,
                    currentFranchiseId = franchiseId,
                    isProtected = yearOffset == 2,
                    protectionDescription = if (yearOffset == 2) "Top-3 Protected" else "Unprotected"
                )
            )
            picks.add(
                DraftPick(
                    id = "pick_${franchiseId}_${pickYear}_r2",
                    year = pickYear,
                    round = 2,
                    originalFranchiseId = franchiseId,
                    originalFranchiseName = franchiseName,
                    currentFranchiseId = franchiseId,
                    isProtected = false,
                    protectionDescription = "Unprotected"
                )
            )
        }
        return picks
    }

    fun calculateFairnessScore(teamAValue: Int, teamBValue: Int): Int {
        if (teamAValue <= 0 && teamBValue <= 0) return 50
        val maxVal = maxOf(teamAValue, teamBValue).toDouble()
        val minVal = minOf(teamAValue, teamBValue).toDouble()
        if (maxVal == 0.0) return 50
        val ratio = minVal / maxVal
        return (ratio * 100).roundToInt().coerceIn(10, 100)
    }

    fun isSalaryCapCompliant(
        salaryA: Long,
        salaryB: Long,
        strictnessPct: Int
    ): Boolean {
        if (salaryA == 0L && salaryB == 0L) return true
        val multiplier = strictnessPct.toDouble() / 100.0
        val maxDiff = maxOf(salaryA, salaryB)
        val minDiff = minOf(salaryA, salaryB)
        if (minDiff == 0L) {
            return maxDiff <= 8L // Allowance for minor absorptions
        }
        return (maxDiff.toDouble() <= minDiff.toDouble() * multiplier + 5.0)
    }

    fun calculateLivePayrollMillions(franchise: Franchise): Long {
        val rosterSum = franchise.roster.sumOf { it.salaryMillions }
        return if (rosterSum > 0L) rosterSum else franchise.annualPayrollMillions
    }

    fun validateTradeLegality(
        teamA: Franchise,
        teamB: Franchise,
        teamASendsPlayers: List<RosterPlayer>,
        teamASendsPicks: List<DraftPick>,
        teamBSendsPlayers: List<RosterPlayer>,
        teamBSendsPicks: List<DraftPick>,
        unionAgreement: LaborUnionAgreement,
        tradeRules: TradeRules,
        capStrictness: SalaryCapStrictness = SalaryCapStrictness.PROGRESSIVE_LUXURY_TAX
    ): TradeLegalityValidation {
        val violations = mutableListOf<String>()
        if (teamA.id == teamB.id) {
            violations.add("Cannot trade with the same franchise.")
        }
        if (teamASendsPlayers.isEmpty() && teamASendsPicks.isEmpty()) {
            violations.add("${teamA.teamFullName} must include at least one player or draft pick.")
        }
        if (teamBSendsPlayers.isEmpty() && teamBSendsPicks.isEmpty()) {
            violations.add("${teamB.teamFullName} must include at least one player or draft pick.")
        }
        if (!tradeRules.allowDraftPickTrading && (teamASendsPicks.isNotEmpty() || teamBSendsPicks.isNotEmpty())) {
            violations.add("League trade rules currently prohibit trading future draft picks.")
        }

        val salaryOutA = teamASendsPlayers.sumOf { it.salaryMillions }
        val salaryInA = teamBSendsPlayers.sumOf { it.salaryMillions }
        val salaryOutB = salaryInA
        val salaryInB = salaryOutA

        val cap = unionAgreement.salaryCapMillions
        val isFreeMarket = capStrictness == SalaryCapStrictness.UNRESTRICTED_MARKET ||
            unionAgreement.salaryCapType == SalaryCapType.FREE_MARKET
        val isHardCap = capStrictness == SalaryCapStrictness.STRICT_HARD_CAP ||
            unionAgreement.salaryCapType == SalaryCapType.HARD_CAP

        fun evaluateTeamCap(
            team: Franchise,
            outgoing: Long,
            incoming: Long
        ): TeamCapSpaceImpact {
            val prePayroll = calculateLivePayrollMillions(team)
            val postPayroll = (prePayroll - outgoing + incoming).coerceAtLeast(0L)
            val capBefore = cap - prePayroll
            val capAfter = cap - postPayroll
            val netAdded = incoming - outgoing

            if (isFreeMarket) {
                return TeamCapSpaceImpact(
                    franchiseId = team.id,
                    franchiseName = team.teamFullName,
                    salaryCapMillions = cap,
                    preTradePayrollMillions = prePayroll,
                    outgoingSalaryMillions = outgoing,
                    incomingSalaryMillions = incoming,
                    postTradePayrollMillions = postPayroll,
                    capSpaceBeforeMillions = capBefore,
                    capSpaceAfterMillions = capAfter,
                    isCapSpaceLegal = true,
                    violationReason = null
                )
            }

            if (isHardCap) {
                val legal = postPayroll <= cap || netAdded <= 0L
                val reason = if (!legal) {
                    val overage = (postPayroll - cap).coerceAtLeast(netAdded)
                    "${team.teamFullName} lacks salary cap space under \$${cap}M Hard Cap: available space is \$${capBefore.coerceAtLeast(0L)}M, post-trade payroll \$${postPayroll}M (\$${overage}M over cap)."
                } else null
                return TeamCapSpaceImpact(
                    franchiseId = team.id,
                    franchiseName = team.teamFullName,
                    salaryCapMillions = cap,
                    preTradePayrollMillions = prePayroll,
                    outgoingSalaryMillions = outgoing,
                    incomingSalaryMillions = incoming,
                    postTradePayrollMillions = postPayroll,
                    capSpaceBeforeMillions = capBefore,
                    capSpaceAfterMillions = capAfter,
                    isCapSpaceLegal = legal,
                    violationReason = reason
                )
            }

            // Soft Cap + Luxury Tax validation:
            // 1. If post-trade payroll stays at or under the Salary Cap, team uses cap space cleanly -> LEGAL.
            // 2. If post-trade payroll exceeds the Salary Cap, incoming salary must fit within
            //    available pre-trade cap space + salary matching allowance AND stay below Luxury Tax Apron.
            val taxApronBuffer = if (capStrictness == SalaryCapStrictness.PROGRESSIVE_LUXURY_TAX) 55L else 70L
            val hardApronCeiling = maxOf(unionAgreement.luxuryTaxThresholdMillions, cap + 16L) + taxApronBuffer
            val capSpaceRoom = capBefore.coerceAtLeast(0L)
            val matchingLimit = ((outgoing * tradeRules.salaryMatchingStrictnessPct.toDouble() / 100.0) + 5.0).toLong()
            val maxLegalIncoming = capSpaceRoom + matchingLimit

            val (legal, reason) = when {
                postPayroll <= cap -> true to null
                netAdded <= 0L -> true to null
                postPayroll > hardApronCeiling -> false to
                    "${team.teamFullName} breaches Luxury Tax Apron (\$${postPayroll}M > \$${hardApronCeiling}M ceiling; Cap Space: \$${capBefore.coerceAtLeast(0L)}M)."
                incoming > maxLegalIncoming -> false to
                    "${team.teamFullName} lacks cap space (\$${capSpaceRoom}M free) for \$${incoming}M incoming vs \$${outgoing}M outgoing (Max allowed: \$${maxLegalIncoming}M)."
                else -> true to null
            }

            return TeamCapSpaceImpact(
                franchiseId = team.id,
                franchiseName = team.teamFullName,
                salaryCapMillions = cap,
                preTradePayrollMillions = prePayroll,
                outgoingSalaryMillions = outgoing,
                incomingSalaryMillions = incoming,
                postTradePayrollMillions = postPayroll,
                capSpaceBeforeMillions = capBefore,
                capSpaceAfterMillions = capAfter,
                isCapSpaceLegal = legal,
                violationReason = reason
            )
        }

        val impactA = evaluateTeamCap(teamA, salaryOutA, salaryInA)
        val impactB = evaluateTeamCap(teamB, salaryOutB, salaryInB)

        impactA.violationReason?.let { violations.add(it) }
        impactB.violationReason?.let { violations.add(it) }

        val capSpaceOk = impactA.isCapSpaceLegal && impactB.isCapSpaceLegal
        val fitsPureCapSpace = impactA.postTradePayrollMillions <= cap && impactB.postTradePayrollMillions <= cap
        val salaryMatchingOk = isFreeMarket || fitsPureCapSpace || capSpaceOk ||
            isSalaryCapCompliant(salaryOutA, salaryInA, tradeRules.salaryMatchingStrictnessPct)

        val assetOk = teamA.id != teamB.id &&
            (teamASendsPlayers.isNotEmpty() || teamASendsPicks.isNotEmpty()) &&
            (teamBSendsPlayers.isNotEmpty() || teamBSendsPicks.isNotEmpty()) &&
            (tradeRules.allowDraftPickTrading || (teamASendsPicks.isEmpty() && teamBSendsPicks.isEmpty()))

        val isLegal = violations.isEmpty() && capSpaceOk && assetOk
        val summary = if (isLegal) {
            "Cap-Legal Trade: ${teamA.nickname} post-trade payroll \$${impactA.postTradePayrollMillions}M • ${teamB.nickname} post-trade payroll \$${impactB.postTradePayrollMillions}M (Cap \$${cap}M)."
        } else {
            violations.firstOrNull() ?: "Trade fails league salary cap space legality."
        }

        return TradeLegalityValidation(
            isLegal = isLegal,
            isSalaryMatchingCompliant = salaryMatchingOk,
            isCapSpaceCompliant = capSpaceOk,
            isAssetRuleCompliant = assetOk,
            teamAImpact = impactA,
            teamBImpact = impactB,
            violations = violations,
            summaryMessage = summary
        )
    }

    fun generateRealisticTradeOffer(
        week: Int,
        franchises: List<Franchise>,
        tradeRules: TradeRules
    ): TradeProposal? {
        if (franchises.size < 2) return null

        val sortedByRecord = franchises.sortedByDescending { it.winPct }
        val buyer = sortedByRecord.firstOrNull { it.roster.isNotEmpty() } ?: franchises[0]
        val seller = sortedByRecord.lastOrNull { it.id != buyer.id && it.roster.isNotEmpty() }
            ?: franchises.firstOrNull { it.id != buyer.id } ?: return null

        // Prefer players actively listed on the Seller's Trade Block or sought by Buyer
        val buyerTargetsOnSeller = seller.roster.filter { it.id in buyer.seekingPlayerIds }
        val sellerBlockPlayers = seller.tradeBlockPlayers
        val starPlayer = buyerTargetsOnSeller.maxByOrNull { it.overallRating }
            ?: sellerBlockPlayers.maxByOrNull { it.overallRating }
            ?: seller.roster.maxByOrNull { it.overallRating }
            ?: return null

        // Buyer offers a player from its Trade Block (or seller's target) or a young prospect + draft pick(s)
        val sellerTargetsOnBuyer = buyer.roster.filter { it.id in seller.seekingPlayerIds && it.id != starPlayer.id }
        val buyerBlockCandidates = buyer.tradeBlockPlayers.filter { it.id != starPlayer.id }
        val youngProspect = sellerTargetsOnBuyer.firstOrNull()
            ?: buyerBlockCandidates.minByOrNull { abs(it.tradeValue - starPlayer.tradeValue) }
            ?: buyer.roster.filter { it.id != starPlayer.id }.minByOrNull { it.age }
            ?: buyer.roster.firstOrNull()
            ?: return null

        val orderedPicks = buyer.draftPicks.filter { !it.isForfeited }.sortedWith(compareBy<DraftPick> { it.year }.thenBy { it.round })
        val pick1 = orderedPicks.firstOrNull { it.round == 1 } ?: DraftPick(
            id = "pick_${buyer.id}_${week}_r1",
            year = 2027,
            round = 1,
            originalFranchiseId = buyer.id,
            originalFranchiseName = buyer.teamFullName,
            currentFranchiseId = buyer.id
        )

        val pick2 = orderedPicks.firstOrNull { it.round == 2 && it.id != pick1.id }

        val teamASendsPlayers = listOf(youngProspect)
        val teamASendsPicks = listOfNotNull(pick1, pick2)
        val teamBSendsPlayers = listOf(starPlayer)
        val teamBSendsPicks = emptyList<DraftPick>()

        val aVal = teamASendsPlayers.sumOf { it.tradeValue } + teamASendsPicks.sumOf { it.tradeValue }
        val bVal = teamBSendsPlayers.sumOf { it.tradeValue }
        val fairness = calculateFairnessScore(aVal, bVal)

        val salaryCapCompliant = isSalaryCapCompliant(
            teamASendsPlayers.sumOf { it.salaryMillions },
            teamBSendsPlayers.sumOf { it.salaryMillions },
            tradeRules.salaryMatchingStrictnessPct
        )

        val id = "trade_${buyer.id}_${seller.id}_w${week}_${System.currentTimeMillis() % 10000}"

        return TradeProposal(
            id = id,
            weekProposed = week,
            teamAId = buyer.id,
            teamAName = buyer.teamFullName,
            teamBId = seller.id,
            teamBName = seller.teamFullName,
            teamASendsPlayers = teamASendsPlayers,
            teamASendsPicks = teamASendsPicks,
            teamASendsCashMillions = 0L,
            teamBSendsPlayers = teamBSendsPlayers,
            teamBSendsPicks = teamBSendsPicks,
            teamBSendsCashMillions = 0L,
            status = TradeStatus.PENDING_REVIEW,
            rationaleTeamA = "Contender pushing for championship glory; acquires ${starPlayer.name} (${starPlayer.overallRating} OVR ${starPlayer.position}) to bolster postseason rotation.",
            rationaleTeamB = "Rebuilding club stockpiling assets; acquires ${youngProspect.name} (${youngProspect.age} yo, ${youngProspect.overallRating} OVR) plus future draft capital.",
            fairnessScore = fairness,
            salaryCapCompliant = salaryCapCompliant,
            commissionerReviewNotes = "Balanced buyer-seller dynamic. Requires commissioner ratification."
        )
    }

    fun evaluateAiTradeAcceptance(
        proposal: TradeProposal,
        respondingTeamId: String
    ): Pair<Boolean, String> {
        val aVal = proposal.teamATotalTradeValue
        val bVal = proposal.teamBTotalTradeValue

        val incomingValueForB = aVal
        val outgoingValueForB = bVal

        val ratio = if (outgoingValueForB > 0) incomingValueForB.toDouble() / outgoingValueForB.toDouble() else 1.0

        return when {
            !proposal.salaryCapCompliant -> false to "Trade rejected: Proposed player salaries violate the league's luxury tax & cap-matching rules."
            ratio < 0.75 -> false to "Trade rejected: The asset value offered is insufficient for the talent and draft capital requested (Value deficit: ${(100 - (ratio * 100)).toInt()}%)."
            proposal.teamBSendsPlayers.any { it.overallRating >= 90 } && proposal.teamASendsPicks.none { it.round == 1 } ->
                false to "Trade rejected: General Manager insists on at least one Future 1st Round Pick when moving a franchise superstar."
            else -> true to "Trade terms accepted: Value evaluation aligns with franchise strategic goals."
        }
    }

    fun getPositionsForSport(sportType: SportType): List<String> = sportType.starterPositions

    private data class OwnedCandidatePlayer(
        val ownerFranchiseId: String,
        val player: RosterPlayer
    )

    fun seedTradeBlocksForLeague(franchises: List<Franchise>): List<Franchise> {
        if (franchises.size < 2) return franchises
        val needsSeeding = franchises.any { it.tradeBlockListings.isEmpty() && it.seekingPlayerIds.isEmpty() && it.roster.isNotEmpty() }
        if (!needsSeeding) return franchises

        val rebuildPool = franchises.flatMap { f ->
            f.roster.asSequence()
                .filter { it.age <= 25 && it.overallRating >= 76 }
                .map { OwnedCandidatePlayer(f.id, it) }
        }.sortedByDescending { it.player.overallRating }

        val contenderPool = franchises.flatMap { f ->
            f.roster.asSequence()
                .filter { it.overallRating >= 81 && !it.isMedicallyOut }
                .map { OwnedCandidatePlayer(f.id, it) }
        }.sortedByDescending { it.player.overallRating }

        return franchises.map { team ->
            if (team.tradeBlockListings.isNotEmpty() || team.seekingPlayerIds.isNotEmpty()) {
                team
            } else {
                buildAutoTradeBlockInternal(team, rebuildPool, contenderPool)
            }
        }
    }

    fun buildAutoTradeBlockForTeam(
        team: Franchise,
        allFranchises: List<Franchise>
    ): Franchise {
        if (team.roster.isEmpty()) return team
        val rebuildPool = allFranchises.asSequence()
            .filter { it.id != team.id }
            .flatMap { f -> f.roster.asSequence().filter { it.age <= 25 && it.overallRating >= 76 }.map { OwnedCandidatePlayer(f.id, it) } }
            .sortedByDescending { it.player.overallRating }
            .toList()
        val contenderPool = allFranchises.asSequence()
            .filter { it.id != team.id }
            .flatMap { f -> f.roster.asSequence().filter { it.overallRating >= 81 && !it.isMedicallyOut }.map { OwnedCandidatePlayer(f.id, it) } }
            .sortedByDescending { it.player.overallRating }
            .toList()
        return buildAutoTradeBlockInternal(team, rebuildPool, contenderPool)
    }

    private fun buildAutoTradeBlockInternal(
        team: Franchise,
        preSortedRebuildPool: List<OwnedCandidatePlayer>,
        preSortedContenderPool: List<OwnedCandidatePlayer>
    ): Franchise {
        if (team.roster.isEmpty()) return team
        val isRebuilding = team.rosterRating < 81 || team.winPct < 0.48

        // Pick 2 trade-block candidates per team:
        // - Rebuilding teams dangle highest-paid veterans or expiring deals for draft capital
        // - Contenders shop bench reserves / mid-tier contracts for a win-now upgrade
        val candidateListings = if (isRebuilding) {
            val vet = team.roster.maxWithOrNull(compareBy<RosterPlayer> { it.age }.thenBy { it.salaryMillions })
            val expiring = team.roster.asSequence()
                .filter { it.id != vet?.id }
                .minWithOrNull(compareBy<RosterPlayer> { it.contractYearsRemaining }.thenByDescending { it.overallRating })
            listOfNotNull(
                vet?.let {
                    TradeBlockListing(
                        playerId = it.id,
                        askingPriority = TradeAskingPriority.FUTURE_DRAFT_CAPITAL,
                        askingNote = "Seeking 1st Round Pick or ascending young core piece"
                    )
                },
                expiring?.let {
                    TradeBlockListing(
                        playerId = it.id,
                        askingPriority = TradeAskingPriority.YOUNG_PROSPECT,
                        askingNote = "Expiring rotation contributor available for youth"
                    )
                }
            )
        } else {
            val benchChip = team.roster.asSequence().filter { !it.isStarter }.maxByOrNull { it.tradeValue }
            val redundantPiece = team.roster.asSequence()
                .filter { it.id != benchChip?.id }
                .sortedBy { it.overallRating }
                .drop(1)
                .firstOrNull()
            listOfNotNull(
                benchChip?.let {
                    TradeBlockListing(
                        playerId = it.id,
                        askingPriority = TradeAskingPriority.CONTENDER_UPGRADE,
                        askingNote = "Packaged with draft equity for proven playoff starter"
                    )
                },
                redundantPiece?.let {
                    TradeBlockListing(
                        playerId = it.id,
                        askingPriority = TradeAskingPriority.CAP_RELIEF,
                        askingNote = "Available for positional depth or cap flexibility"
                    )
                }
            )
        }

        // Identify weakest starting position to seek
        val weakestStarterPos = team.roster.asSequence().filter { it.isStarter }.minByOrNull { it.overallRating }?.position
            ?: team.roster.minByOrNull { it.overallRating }?.position
        val secondaryNeedPos = team.roster.groupBy { it.position }
            .minByOrNull { (_, list) -> list.maxOfOrNull { it.overallRating } ?: 0 }?.key

        val seekingPositions = listOfNotNull(weakestStarterPos, secondaryNeedPos).distinct().take(2)
        val seekingPosSet = seekingPositions.toHashSet()

        // Pick top 2 rival players matching seekingPositions first, then top overall from pre-sorted pool
        val sourcePool = if (isRebuilding) preSortedRebuildPool else preSortedContenderPool
        val targetPlayers = ArrayList<RosterPlayer>(2)
        for (entry in sourcePool) {
            if (entry.ownerFranchiseId != team.id && entry.player.position in seekingPosSet) {
                targetPlayers.add(entry.player)
                if (targetPlayers.size == 2) break
            }
        }
        if (targetPlayers.size < 2) {
            for (entry in sourcePool) {
                if (entry.ownerFranchiseId != team.id && entry.player.position !in seekingPosSet) {
                    targetPlayers.add(entry.player)
                    if (targetPlayers.size == 2) break
                }
            }
        }

        return team.copy(
            tradeBlockListings = candidateListings,
            seekingPlayerIds = targetPlayers.map { it.id },
            seekingPositions = seekingPositions
        )
    }

    fun syncTradeBlocksAfterTrade(franchises: List<Franchise>): List<Franchise> {
        val allRosterIds = franchises.flatMap { t -> t.roster.map { it.id } }.toSet()
        return franchises.map { team ->
            val ownedIds = team.roster.map { it.id }.toSet()
            val cleanedListings = team.tradeBlockListings.filter { it.playerId in ownedIds }
            val cleanedSeeking = team.seekingPlayerIds.filter { it in allRosterIds && it !in ownedIds }
            team.copy(
                tradeBlockListings = cleanedListings,
                seekingPlayerIds = cleanedSeeking
            )
        }
    }

    fun buildMatchmakingRecommendations(
        franchises: List<Franchise>,
        seasonStats: Map<String, PlayerSeasonStats>,
        tradeRules: TradeRules
    ): List<TradeBlockMatch> {
        val matches = mutableListOf<TradeBlockMatch>()
        val seenPairs = mutableSetOf<String>()
        val blockPlayersByTeam = franchises.associate { it.id to it.tradeBlockPlayers }
        val blockIdsByTeam = franchises.associate { f ->
            f.id to f.tradeBlockListings.mapTo(HashSet()) { it.playerId }
        }
        val seekingIdsByTeam = franchises.associate { it.id to it.seekingPlayerIds.toHashSet() }
        val seekingPosByTeam = franchises.associate { it.id to it.seekingPositions.toHashSet() }

        for (teamA in franchises) {
            val blockA = blockPlayersByTeam[teamA.id].orEmpty()
            if (blockA.isEmpty()) continue
            val seekIdsA = seekingIdsByTeam[teamA.id].orEmpty()
            val seekPosA = seekingPosByTeam[teamA.id].orEmpty()

            for (teamB in franchises) {
                if (teamB.id <= teamA.id) continue
                val blockB = blockPlayersByTeam[teamB.id].orEmpty()
                val blockIdsB = blockIdsByTeam[teamB.id].orEmpty()
                val seekIdsB = seekingIdsByTeam[teamB.id].orEmpty()
                val seekPosB = seekingPosByTeam[teamB.id].orEmpty()

                val offerA = blockA.firstOrNull { it.id in seekIdsB || it.position in seekPosB }
                    ?: blockA.firstOrNull() ?: continue
                val targetB = teamB.roster.firstOrNull {
                    it.id in seekIdsA || (it.id in blockIdsB && it.position in seekPosA)
                } ?: blockB.firstOrNull() ?: continue

                val key = "${teamA.id}_${teamB.id}_${offerA.id}_${targetB.id}"
                if (!seenPairs.add(key)) continue

                val fairness = calculateFairnessScore(offerA.tradeValue, targetB.tradeValue)
                val capOk = isSalaryCapCompliant(
                    offerA.salaryMillions,
                    targetB.salaryMillions,
                    tradeRules.salaryMatchingStrictnessPct
                )

                val mutualMatch = (offerA.id in seekIdsB || offerA.position in seekPosB) &&
                    (targetB.id in seekIdsA || targetB.id in blockIdsB)

                val score = fairness + (if (mutualMatch) 20 else 0) + (if (capOk) 10 else -15)
                val statA = seasonStats[offerA.id]
                val statB = seasonStats[targetB.id]
                val summaryA = if (statA != null && statA.gamesPlayed > 0) "${statA.ppg} PPG" else "${offerA.overallRating} OVR"
                val summaryB = if (statB != null && statB.gamesPlayed > 0) "${statB.ppg} PPG" else "${targetB.overallRating} OVR"

                matches.add(
                    TradeBlockMatch(
                        id = key,
                        teamA = teamA,
                        teamB = teamB,
                        teamAOfferedPlayer = offerA,
                        teamBTargetPlayer = targetB,
                        fairnessScore = fairness,
                        salaryCapCompliant = capOk,
                        isMutualInterest = mutualMatch,
                        matchScore = score,
                        fitHeadline = if (mutualMatch) {
                            "Mutual Fit: ${teamA.nickname} (${offerA.position} • $summaryA) ⇄ ${teamB.nickname} (${targetB.position} • $summaryB)"
                        } else {
                            "Block Proposal: ${offerA.name} ($summaryA) for ${targetB.name} ($summaryB)"
                        }
                    )
                )
            }
        }

        return matches.sortedByDescending { it.matchScore }.take(12)
    }

    fun transferPickForTrade(
        pick: DraftPick,
        fromTeam: Franchise,
        toTeam: Franchise,
        week: Int,
        tradeId: String
    ): DraftPick = pick.copy(
        currentFranchiseId = toTeam.id,
        acquiredFromFranchiseId = fromTeam.id,
        acquiredFromFranchiseName = fromTeam.teamFullName,
        acquiredInWeek = week,
        acquiredTradeId = tradeId
    )

    fun rollDraftPicksForNewSeason(
        franchises: List<Franchise>,
        finishedYear: Int,
        nextYear: Int,
        deferredSlots: List<DraftOrderSlot> = emptyList()
    ): List<Franchise> {
        // Identify any Top-3 protected Round 1 picks that were retained by the original team in finishedYear;
        // their obligation defers to nextYear Round 1 Unprotected!
        val deferralMap = mutableMapOf<String, String>() // originalFranchiseId -> holderFranchiseId
        franchises.forEach { holder ->
            holder.draftPicks
                .filter { it.year == finishedYear && it.round == 1 && it.originalFranchiseId != holder.id }
                .forEach { finishedPick ->
                    val wasDeferred = deferredSlots.any {
                        it.retainedDueToProtection && it.originalFranchiseId == finishedPick.originalFranchiseId && it.round == 1
                    }
                    if (wasDeferred) {
                        deferralMap[finishedPick.originalFranchiseId] = holder.id
                    }
                }
        }

        // First strip finishedYear picks, and resolve deferred nextYear picks if applicable
        val workingPicksByTeam = franchises.associate { team ->
            team.id to team.draftPicks.filter { it.year > finishedYear && !it.isForfeited }.toMutableList()
        }.toMutableMap()

        val franchiseNameById = franchises.associate { it.id to it.teamFullName }
        deferralMap.forEach { (origTeamId, recipientTeamId) ->
            val origList = workingPicksByTeam[origTeamId] ?: return@forEach
            val recipientList = workingPicksByTeam[recipientTeamId] ?: return@forEach
            val nextYearR1Idx = origList.indexOfFirst { it.year == nextYear && it.round == 1 && it.originalFranchiseId == origTeamId }
            val origName = franchiseNameById[origTeamId] ?: origTeamId
            if (nextYearR1Idx >= 0) {
                val moved = origList.removeAt(nextYearR1Idx)
                recipientList.add(
                    moved.copy(
                        currentFranchiseId = recipientTeamId,
                        isProtected = false,
                        protectionDescription = "Unprotected (Rollover from $finishedYear)",
                        acquiredFromFranchiseId = origTeamId,
                        acquiredFromFranchiseName = origName,
                        deferredFromYear = finishedYear
                    )
                )
            }
        }

        // Ensure every franchise has a rolling 3-year window (nextYear..nextYear+2) for any unowned slots
        val allClaimedOrigYearRound = workingPicksByTeam.values.flatten()
            .map { Triple(it.originalFranchiseId, it.year, it.round) }
            .toSet()

        return franchises.map { team ->
            val list = workingPicksByTeam[team.id]?.toMutableList() ?: mutableListOf()
            for (yOffset in 0..2) {
                val targetYear = nextYear + yOffset
                for (round in 1..2) {
                    val key = Triple(team.id, targetYear, round)
                    if (key !in allClaimedOrigYearRound && list.none { it.originalFranchiseId == team.id && it.year == targetYear && it.round == round }) {
                        val isTop3Prot = (round == 1 && yOffset == 2)
                        list.add(
                            DraftPick(
                                id = "pick_${team.id}_${targetYear}_r$round",
                                year = targetYear,
                                round = round,
                                originalFranchiseId = team.id,
                                originalFranchiseName = team.teamFullName,
                                currentFranchiseId = team.id,
                                isProtected = isTop3Prot,
                                protectionDescription = if (isTop3Prot) "Top-3 Protected" else "Unprotected"
                            )
                        )
                    }
                }
            }
            team.copy(
                draftPicks = list.sortedWith(compareBy<DraftPick> { it.year }.thenBy { it.round }.thenBy { it.originalFranchiseName })
            )
        }
    }

    fun buildTradedPickLedger(
        franchises: List<Franchise>,
        currentYear: Int,
        activeSession: OffSeasonSession? = null,
        latestCompletedOffSeason: OffSeasonSession? = null
    ): List<TradedPickLedgerEntry> {
        val franchiseMap = franchises.associateBy { it.id }

        // Estimate current-year slot per original team from active lottery or inverse standings
        val projectedSlotByOrigId: Map<String, Int> = if (activeSession != null && activeSession.lotteryResults.isNotEmpty()) {
            activeSession.lotteryResults.associate { it.franchiseId to it.finalDraftPick }
        } else {
            franchises.sortedWith(
                compareBy<Franchise> { it.winPct }
                    .thenBy { it.pointsFor - it.pointsAgainst }
                    .thenBy { it.rosterRating }
            ).mapIndexed { idx, team -> team.id to (idx + 1) }.toMap()
        }

        val draftRecords = (activeSession?.draftPicks.orEmpty() + latestCompletedOffSeason?.draftPicks.orEmpty())
            .associateBy { it.sourcePickId }

        val entries = mutableListOf<TradedPickLedgerEntry>()
        val seenIds = mutableSetOf<String>()

        franchises.forEach { holder ->
            holder.draftPicks
                .filter { !it.isForfeited && (it.currentFranchiseId != it.originalFranchiseId || it.deferredFromYear != null) }
                .forEach { pick ->
                    seenIds.add(pick.id)
                    val fromId = pick.acquiredFromFranchiseId ?: pick.originalFranchiseId
                    val fromName = pick.acquiredFromFranchiseName
                        ?: franchiseMap[fromId]?.teamFullName
                        ?: pick.originalFranchiseName
                    val toName = franchiseMap[pick.currentFranchiseId]?.teamFullName ?: holder.teamFullName

                    val exercisedRecord = draftRecords[pick.id]
                    val deferredSlot = activeSession?.draftOrderSlots?.find {
                        it.sourcePickId == pick.id && it.retainedDueToProtection
                    }

                    val status = when {
                        exercisedRecord != null -> TradedPickStatus.EXERCISED_IN_DRAFT
                        deferredSlot != null || pick.deferredFromYear != null -> TradedPickStatus.PROTECTION_DEFERRED
                        else -> TradedPickStatus.PENDING_CONVEYANCE
                    }

                    val outcomeSummary = when {
                        exercisedRecord != null ->
                            "Pick #${exercisedRecord.pickNumber} (R${exercisedRecord.round}): Drafted ${exercisedRecord.playerName} (${exercisedRecord.position}, ${exercisedRecord.overallRating} OVR)"
                        deferredSlot != null ->
                            deferredSlot.tradeSummaryNote
                        pick.deferredFromYear != null ->
                            "Converted from ${pick.deferredFromYear} Top-3 protected obligation"
                        else -> ""
                    }

                    val projSlot = if (pick.year == currentYear && pick.round == 1) {
                        projectedSlotByOrigId[pick.originalFranchiseId]
                    } else null

                    entries.add(
                        TradedPickLedgerEntry(
                            pickId = pick.id,
                            year = pick.year,
                            round = pick.round,
                            originalFranchiseId = pick.originalFranchiseId,
                            originalFranchiseName = pick.originalFranchiseName,
                            fromFranchiseId = fromId,
                            fromFranchiseName = fromName,
                            toFranchiseId = pick.currentFranchiseId,
                            toFranchiseName = toName,
                            weekTraded = pick.acquiredInWeek,
                            isProtected = pick.isProtected,
                            protectionDescription = pick.protectionDescription,
                            deferredFromYear = pick.deferredFromYear,
                            projectedSlot = projSlot,
                            status = status,
                            outcomeSummary = outcomeSummary
                        )
                    )
                }
        }

        // Also surface already-exercised traded picks from recent off-seasons after rolling forward
        listOfNotNull(activeSession, latestCompletedOffSeason).forEach { session ->
            session.draftPicks
                .filter { it.acquiredViaTrade }
                .forEach { rec ->
                    val key = rec.sourcePickId.ifBlank { "exercised_${session.year}_r${rec.round}_p${rec.pickNumber}_${rec.originalFranchiseId}" }
                    if (key !in seenIds) {
                        seenIds.add(key)
                        entries.add(
                            TradedPickLedgerEntry(
                                pickId = key,
                                year = session.year,
                                round = rec.round,
                                originalFranchiseId = rec.originalFranchiseId,
                                originalFranchiseName = rec.originalFranchiseName,
                                fromFranchiseId = rec.originalFranchiseId,
                                fromFranchiseName = rec.originalFranchiseName,
                                toFranchiseId = rec.franchiseId,
                                toFranchiseName = rec.franchiseName,
                                weekTraded = null,
                                isProtected = false,
                                protectionDescription = "Conveyed",
                                projectedSlot = rec.pickNumber,
                                status = TradedPickStatus.EXERCISED_IN_DRAFT,
                                outcomeSummary = "Pick #${rec.pickNumber} (R${rec.round}): Drafted ${rec.playerName} (${rec.position}, ${rec.overallRating} OVR)"
                            )
                        )
                    }
                }
        }

        return entries.sortedWith(
            compareBy<TradedPickLedgerEntry> { it.status.ordinal }
                .thenBy { it.year }
                .thenBy { it.round }
                .thenBy { it.projectedSlot ?: 99 }
        )
    }
}

data class TradeBlockMatch(
    val id: String,
    val teamA: Franchise,
    val teamB: Franchise,
    val teamAOfferedPlayer: RosterPlayer,
    val teamBTargetPlayer: RosterPlayer,
    val fairnessScore: Int,
    val salaryCapCompliant: Boolean,
    val isMutualInterest: Boolean,
    val matchScore: Int,
    val fitHeadline: String
)

data class TeamCapSpaceImpact(
    val franchiseId: String,
    val franchiseName: String,
    val salaryCapMillions: Long,
    val preTradePayrollMillions: Long,
    val outgoingSalaryMillions: Long,
    val incomingSalaryMillions: Long,
    val postTradePayrollMillions: Long,
    val capSpaceBeforeMillions: Long,
    val capSpaceAfterMillions: Long,
    val isCapSpaceLegal: Boolean,
    val violationReason: String? = null
)

data class TradeLegalityValidation(
    val isLegal: Boolean,
    val isSalaryMatchingCompliant: Boolean,
    val isCapSpaceCompliant: Boolean,
    val isAssetRuleCompliant: Boolean,
    val teamAImpact: TeamCapSpaceImpact,
    val teamBImpact: TeamCapSpaceImpact,
    val violations: List<String>,
    val summaryMessage: String
)

