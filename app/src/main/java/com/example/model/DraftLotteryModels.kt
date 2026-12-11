package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt
import kotlin.random.Random

@Immutable
enum class LotteryReactionSentiment {
    ECSTATIC,
    RELIEVED,
    FRUSTRATED,
    SHOCKED
}

@Immutable
data class DraftLotteryReactionItem(
    val id: String,
    val pickNumber: Int,
    val franchiseId: String,
    val franchiseName: String,
    val speakerRole: String, // "GM", "Owner", "Beat Reporter", "League Insider"
    val quote: String,
    val sentiment: LotteryReactionSentiment
)

@Immutable
data class DraftLotteryCombinationRange(
    val franchiseId: String,
    val franchiseName: String,
    val preLotterySeed: Int,
    val startComboIndex: Int,
    val endComboIndexInclusive: Int,
    val combinationCount: Int,
    val oddsPct: Double
)

@Immutable
data class DraftLotteryDrawStep(
    val pickNumber: Int,
    val drawnBalls: List<Int>, // 4 ping-pong balls in 1..14
    val winningCombinationCode: String,
    val franchiseId: String,
    val franchiseName: String,
    val pickOwnerFranchiseId: String,
    val pickOwnerFranchiseName: String,
    val isTradedPick: Boolean = false,
    val protectionOutcomeNote: String = "",
    val preLotterySeed: Int,
    val spotMovement: Int,
    val lotteryOddsPct: Double,
    val dramaTag: String,
    val reactionItems: List<DraftLotteryReactionItem>
)

@Immutable
data class DraftLotteryNightSession(
    val id: String,
    val seasonYear: Int,
    val draws: List<DraftLotteryDrawStep> = emptyList(), // Ordered reverse countdown: #N down to #1
    val combinationTable: List<DraftLotteryCombinationRange> = emptyList(),
    val revealedCount: Int = 0,
    val isComplete: Boolean = false,
    val isConfirmed: Boolean = false,
    val flattenedOddsApplied: Boolean = false,
    val generationalProspectName: String? = null,
    val lastDrawNote: String = ""
) {
    val totalPicks: Int
        get() = draws.size

    val revealedDraws: List<DraftLotteryDrawStep>
        get() = draws.take(revealedCount.coerceIn(0, draws.size))

    val latestRevealedDraw: DraftLotteryDrawStep?
        get() = revealedDraws.lastOrNull()

    val nextPickNumber: Int?
        get() = draws.getOrNull(revealedCount)?.pickNumber

    val allVisibleReactions: List<DraftLotteryReactionItem>
        get() = revealedDraws.asReversed().flatMap { it.reactionItems }

    val progressFraction: Float
        get() = if (draws.isEmpty()) 0f else revealedCount.toFloat() / draws.size.toFloat()
}

data class DraftLotteryNightExecutionOutcome(
    val updatedSession: OffSeasonSession,
    val nightSession: DraftLotteryNightSession,
    val lotteryResults: List<DraftLotteryResult>
)

object DraftLotteryEngine {

    private val allFourBallCombos: List<List<Int>> by lazy {
        val list = ArrayList<List<Int>>(1001)
        for (a in 1..11) {
            for (b in (a + 1)..12) {
                for (c in (b + 1)..13) {
                    for (d in (c + 1)..14) {
                        if (!(a == 11 && b == 12 && c == 13 && d == 14)) {
                            list.add(listOf(a, b, c, d))
                        }
                    }
                }
            }
        }
        list // Exactly 1000 valid 4-ball combinations
    }

    fun buildCombinationTable(
        franchisesBySeedAsc: List<Franchise>,
        flattenedOdds: Boolean
    ): List<DraftLotteryCombinationRange> {
        if (franchisesBySeedAsc.isEmpty()) return emptyList()
        val n = franchisesBySeedAsc.size
        val rawWeights = if (flattenedOdds) {
            List(n) { 1000 / n }
        } else {
            val baseWeights = listOf(240, 180, 140, 120, 100, 80, 60, 40, 20, 20)
            List(n) { idx -> baseWeights.getOrElse(idx) { 10 } }
        }
        val totalWeight = rawWeights.sum().coerceAtLeast(1)
        val scaledCounts = MutableList(n) { idx ->
            ((rawWeights[idx] * 1000.0) / totalWeight).roundToInt().coerceAtLeast(1)
        }
        var diff = 1000 - scaledCounts.sum()
        var cursor = 0
        while (diff != 0 && n > 0) {
            if (diff > 0) {
                scaledCounts[cursor % n] = scaledCounts[cursor % n] + 1
                diff--
            } else if (scaledCounts[cursor % n] > 1) {
                scaledCounts[cursor % n] = scaledCounts[cursor % n] - 1
                diff++
            }
            cursor++
        }

        val ranges = mutableListOf<DraftLotteryCombinationRange>()
        var start = 0
        franchisesBySeedAsc.forEachIndexed { idx, team ->
            val count = scaledCounts[idx]
            val end = start + count - 1
            val pct = kotlin.math.round((count / 10.0) * 10.0) / 10.0
            ranges.add(
                DraftLotteryCombinationRange(
                    franchiseId = team.id,
                    franchiseName = team.teamFullName,
                    preLotterySeed = idx + 1,
                    startComboIndex = start,
                    endComboIndexInclusive = end,
                    combinationCount = count,
                    oddsPct = pct
                )
            )
            start = end + 1
        }
        return ranges
    }

    /**
     * Generates a full ping-pong ball lottery night simulation matching the weighted/flattened
     * combination pool and produces synchronized [DraftLotteryResult] entries + reverse-order reveals.
     */
    fun runLiveLotteryNightDraw(
        session: OffSeasonSession,
        franchises: List<Franchise>,
        flattenedOdds: Boolean = session.tankAThonEvent?.chosenOption == TankAThonChoice.FLATTEN_ODDS,
        randomSeed: Long = System.nanoTime(),
        includeRound2Always: Boolean = false
    ): DraftLotteryNightExecutionOutcome {
        val sortedByWinAsc = franchises.sortedWith(
            compareBy<Franchise> { it.winPct }
                .thenBy { it.pointsFor - it.pointsAgainst }
                .thenBy { it.rosterRating }
        )
        val rng = Random(randomSeed)
        val combinationTable = buildCombinationTable(sortedByWinAsc, flattenedOdds)
        val topPickDrawsCount = minOf(4, sortedByWinAsc.size)
        val selectedSeedIndices = mutableListOf<Int>()
        val winningBallsBySeed = mutableMapOf<Int, List<Int>>()

        var guard = 0
        while (selectedSeedIndices.size < topPickDrawsCount && guard < 300) {
            guard++
            val comboIdx = rng.nextInt(allFourBallCombos.size)
            val matchedRange = combinationTable.firstOrNull {
                comboIdx in it.startComboIndex..it.endComboIndexInclusive
            } ?: continue
            val seedIdx = matchedRange.preLotterySeed - 1
            if (seedIdx !in selectedSeedIndices) {
                selectedSeedIndices.add(seedIdx)
                winningBallsBySeed[seedIdx] = allFourBallCombos[comboIdx]
            }
        }
        sortedByWinAsc.indices.forEach { idx ->
            if (idx !in selectedSeedIndices) {
                selectedSeedIndices.add(idx)
            }
        }

        // Enforce League Receivership Draft Lottery Recusal (league-owned & recused capped at #5+)
        if (selectedSeedIndices.size >= 5) {
            val recusedSeedIndices = selectedSeedIndices.filter { idx ->
                val team = sortedByWinAsc.getOrNull(idx)
                team != null && team.isLeagueOwned && team.recusedFromDraftLottery
            }
            if (recusedSeedIndices.isNotEmpty()) {
                val nonRecused = selectedSeedIndices.filterNot { it in recusedSeedIndices }.toMutableList()
                val insertAt = 4.coerceAtMost(nonRecused.size)
                nonRecused.addAll(insertAt, recusedSeedIndices)
                selectedSeedIndices.clear()
                selectedSeedIndices.addAll(nonRecused)
            }
        }

        val rawResults = sortedByWinAsc.mapIndexed { seedIdx, team ->
            val finalPick = selectedSeedIndices.indexOf(seedIdx) + 1
            val preSeed = seedIdx + 1
            val odds = combinationTable.getOrNull(seedIdx)?.oddsPct ?: 2.0
            DraftLotteryResult(
                franchiseId = team.id,
                franchiseName = team.teamFullName,
                conference = team.conference,
                regularSeasonWinPct = team.winPct,
                preLotterySeed = preSeed,
                lotteryOddsPct = odds,
                finalDraftPick = finalPick,
                spotMovement = preSeed - finalPick
            )
        }.sortedBy { it.finalDraftPick }

        val resolution = if (session.draftPicks.isEmpty()) {
            OffSeasonEngine.resolveDraftOrderFromPicks(
                year = session.year,
                sortedLottery = rawResults,
                franchises = franchises,
                includeRound2Always = includeRound2Always
            )
        } else null

        val finalLotteryResults = resolution?.updatedLotteryResults ?: rawResults
        val prospectName = session.tankAThonEvent?.prospectName
            ?: session.draftProspectPool.firstOrNull { it.isGenerational }?.name
        val nightSession = buildNightSessionFromResults(
            year = session.year,
            lotteryResults = finalLotteryResults,
            franchises = franchises,
            combinationTable = combinationTable,
            winningBallsBySeed = winningBallsBySeed,
            generationalProspectName = prospectName,
            flattenedOddsApplied = flattenedOdds,
            autoRevealAll = false
        )

        val updatedSession = session.copy(
            lotteryResults = finalLotteryResults,
            draftOrderSlots = resolution?.slots ?: session.draftOrderSlots,
            draftOrderFranchiseIds = resolution?.slots?.map { it.ownerFranchiseId } ?: session.draftOrderFranchiseIds,
            tradedPickAdjustments = resolution?.tradeAdjustments ?: session.tradedPickAdjustments,
            draftLotteryNight = nightSession
        )
        return DraftLotteryNightExecutionOutcome(
            updatedSession = updatedSession,
            nightSession = nightSession,
            lotteryResults = finalLotteryResults
        )
    }

    fun buildNightSessionFromResults(
        year: Int,
        lotteryResults: List<DraftLotteryResult>,
        franchises: List<Franchise>,
        combinationTable: List<DraftLotteryCombinationRange>? = null,
        winningBallsBySeed: Map<Int, List<Int>> = emptyMap(),
        generationalProspectName: String? = null,
        flattenedOddsApplied: Boolean = false,
        autoRevealAll: Boolean = false
    ): DraftLotteryNightSession {
        val sortedBySeed = franchises.sortedWith(
            compareBy<Franchise> { it.winPct }
                .thenBy { it.pointsFor - it.pointsAgainst }
                .thenBy { it.rosterRating }
        )
        val table = combinationTable ?: buildCombinationTable(sortedBySeed, flattenedOddsApplied)
        val franchiseMap = franchises.associateBy { it.id }

        // Reverse order (#N down to #1) for authentic TV countdown suspense
        val orderedDescending = lotteryResults.sortedByDescending { it.finalDraftPick }
        val drawSteps = orderedDescending.map { res ->
            val seedIdx = (res.preLotterySeed - 1).coerceAtLeast(0)
            val range = table.firstOrNull { it.franchiseId == res.franchiseId }
                ?: table.getOrNull(seedIdx)
            val balls = winningBallsBySeed[seedIdx] ?: run {
                val comboOffset = if (range != null) {
                    val span = (range.endComboIndexInclusive - range.startComboIndex + 1).coerceAtLeast(1)
                    range.startComboIndex + ((year * 37 + res.finalDraftPick * 13) % span)
                } else {
                    (year * 17 + res.finalDraftPick * 29) % allFourBallCombos.size
                }
                allFourBallCombos[comboOffset.coerceIn(0, allFourBallCombos.lastIndex)]
            }
            val codeStr = balls.joinToString("-") { it.toString().padStart(2, '0') }
            val origTeam = franchiseMap[res.franchiseId]
            val ownerTeam = franchiseMap[res.pickOwnerFranchiseId]
            val dramaTag = when {
                res.finalDraftPick == 1 && res.spotMovement >= 2 -> "MIRACLE #1 JUMP (+${res.spotMovement})"
                res.finalDraftPick == 1 -> "#1 OVERALL CROWN"
                res.spotMovement >= 2 -> "LOTTERY SURGE (+${res.spotMovement})"
                res.spotMovement <= -2 -> "LOTTERY SLIP (${res.spotMovement})"
                res.protectionOutcomeNote.contains("Protected", ignoreCase = true) -> "PROTECTION TRIGGERED"
                res.isTradedPick -> "TRADED PICK CONVEYS"
                else -> "HELD SEED"
            }

            val reactions = buildReactionsForDraw(
                year = year,
                result = res,
                origTeam = origTeam,
                ownerTeam = ownerTeam,
                ballsCode = codeStr,
                generationalProspectName = generationalProspectName
            )

            DraftLotteryDrawStep(
                pickNumber = res.finalDraftPick,
                drawnBalls = balls,
                winningCombinationCode = codeStr,
                franchiseId = res.franchiseId,
                franchiseName = res.franchiseName,
                pickOwnerFranchiseId = res.pickOwnerFranchiseId,
                pickOwnerFranchiseName = res.pickOwnerFranchiseName,
                isTradedPick = res.isTradedPick,
                protectionOutcomeNote = res.protectionOutcomeNote,
                preLotterySeed = res.preLotterySeed,
                spotMovement = res.spotMovement,
                lotteryOddsPct = res.lotteryOddsPct,
                dramaTag = dramaTag,
                reactionItems = reactions
            )
        }

        val initialReveal = if (autoRevealAll) drawSteps.size else 0
        return DraftLotteryNightSession(
            id = "lottery_night_$year",
            seasonYear = year,
            draws = drawSteps,
            combinationTable = table,
            revealedCount = initialReveal,
            isComplete = autoRevealAll && drawSteps.isNotEmpty(),
            isConfirmed = autoRevealAll,
            flattenedOddsApplied = flattenedOddsApplied,
            generationalProspectName = generationalProspectName,
            lastDrawNote = if (drawSteps.isEmpty()) {
                "No lottery clubs eligible."
            } else {
                "1,000 ping-pong ball combinations loaded for the $year Draft Lottery Night."
            }
        )
    }

    fun revealNextPick(night: DraftLotteryNightSession): DraftLotteryNightSession {
        if (night.isComplete || night.revealedCount >= night.draws.size) {
            return night.copy(isComplete = true)
        }
        val nextCount = (night.revealedCount + 1).coerceAtMost(night.draws.size)
        val step = night.draws[nextCount - 1]
        val completed = nextCount >= night.draws.size
        val note = "Pick #${step.pickNumber}: Balls [${step.winningCombinationCode}] award slot to ${step.pickOwnerFranchiseName}!"
        return night.copy(
            revealedCount = nextCount,
            isComplete = completed,
            lastDrawNote = note
        )
    }

    fun revealAllRemainingPicks(night: DraftLotteryNightSession): DraftLotteryNightSession {
        val topStep = night.draws.lastOrNull()
        val note = if (topStep != null) {
            "#1 Overall Locked: [${topStep.winningCombinationCode}] lands with ${topStep.pickOwnerFranchiseName}!"
        } else night.lastDrawNote
        return night.copy(
            revealedCount = night.draws.size,
            isComplete = true,
            lastDrawNote = note
        )
    }

    private fun buildReactionsForDraw(
        year: Int,
        result: DraftLotteryResult,
        origTeam: Franchise?,
        ownerTeam: Franchise?,
        ballsCode: String,
        generationalProspectName: String?
    ): List<DraftLotteryReactionItem> {
        val reactions = mutableListOf<DraftLotteryReactionItem>()
        val targetName = result.pickOwnerFranchiseName
        val prospectHook = generationalProspectName?.let { " with $it on the board" } ?: ""
        val marketTag = when ((ownerTeam ?: origTeam)?.normalizedMarketTier) {
            3 -> "Big-Market War Room"
            1 -> "Small-Market Front Office"
            else -> "Franchise War Room"
        }

        if (result.finalDraftPick == 1) {
            val jumpNote = if (result.spotMovement > 0) {
                "leaping +${result.spotMovement} spots on just ${result.lotteryOddsPct}% odds"
            } else {
                "cashing in their ${result.lotteryOddsPct}% top odds"
            }
            reactions.add(
                DraftLotteryReactionItem(
                    id = "react_${year}_p1_gm",
                    pickNumber = 1,
                    franchiseId = result.pickOwnerFranchiseId,
                    franchiseName = targetName,
                    speakerRole = "$marketTag • GM",
                    quote = "\"When ball combination [$ballsCode] dropped, our war room erupted — $jumpNote$prospectHook changes our next decade!\"",
                    sentiment = LotteryReactionSentiment.ECSTATIC
                )
            )
            if (result.isTradedPick) {
                reactions.add(
                    DraftLotteryReactionItem(
                        id = "react_${year}_p1_trade",
                        pickNumber = 1,
                        franchiseId = result.franchiseId,
                        franchiseName = result.franchiseName,
                        speakerRole = "Rival Beat Writer",
                        quote = "\"Devastating watch for ${result.franchiseName} fans — their traded pick jumped to #1 overall and goes straight to ${result.pickOwnerFranchiseName}.\"",
                        sentiment = LotteryReactionSentiment.SHOCKED
                    )
                )
            }
        } else if (result.finalDraftPick in 2..4 && result.spotMovement >= 2) {
            reactions.add(
                DraftLotteryReactionItem(
                    id = "react_${year}_p${result.finalDraftPick}_surge",
                    pickNumber = result.finalDraftPick,
                    franchiseId = result.pickOwnerFranchiseId,
                    franchiseName = targetName,
                    speakerRole = "$marketTag • Owner",
                    quote = "\"Unbelievable ping-pong luck on [$ballsCode]! Jumping +${result.spotMovement} spots into #${result.finalDraftPick} puts us in elite draft territory.\"",
                    sentiment = LotteryReactionSentiment.ECSTATIC
                )
            )
        } else if (result.spotMovement <= -2) {
            reactions.add(
                DraftLotteryReactionItem(
                    id = "react_${year}_p${result.finalDraftPick}_slip",
                    pickNumber = result.finalDraftPick,
                    franchiseId = result.franchiseId,
                    franchiseName = result.franchiseName,
                    speakerRole = "Fanbase Pulse",
                    quote = "\"Heartbreak in ${origTeam?.cityName ?: result.franchiseName}: sliding ${-result.spotMovement} spots to #${result.finalDraftPick} after a grueling rebuild year.\"",
                    sentiment = LotteryReactionSentiment.FRUSTRATED
                )
            )
        } else if (result.protectionOutcomeNote.contains("Protected", ignoreCase = true)) {
            reactions.add(
                DraftLotteryReactionItem(
                    id = "react_${year}_p${result.finalDraftPick}_prot",
                    pickNumber = result.finalDraftPick,
                    franchiseId = result.franchiseId,
                    franchiseName = result.franchiseName,
                    speakerRole = "League Cap Analyst",
                    quote = "\"Top-3 pick protection saves ${result.franchiseName} at #${result.finalDraftPick} — trade conveyance defers to ${year + 1}.\"",
                    sentiment = LotteryReactionSentiment.RELIEVED
                )
            )
        } else if (origTeam?.isLeagueOwned == true && origTeam.recusedFromDraftLottery && result.finalDraftPick >= 5) {
            reactions.add(
                DraftLotteryReactionItem(
                    id = "react_${year}_p${result.finalDraftPick}_recused",
                    pickNumber = result.finalDraftPick,
                    franchiseId = result.franchiseId,
                    franchiseName = result.franchiseName,
                    speakerRole = "Governance Desk",
                    quote = "\"Under Commissioner receivership recusal rules, league-run ${result.franchiseName} holds at #${result.finalDraftPick} to keep competitive optics clean.\"",
                    sentiment = LotteryReactionSentiment.RELIEVED
                )
            )
        } else if (result.finalDraftPick <= 6) {
            reactions.add(
                DraftLotteryReactionItem(
                    id = "react_${year}_p${result.finalDraftPick}_std",
                    pickNumber = result.finalDraftPick,
                    franchiseId = result.pickOwnerFranchiseId,
                    franchiseName = targetName,
                    speakerRole = "Front Office",
                    quote = "\"Slot #${result.finalDraftPick} locked via [$ballsCode] (${result.lotteryOddsPct}% odds). Big board prep shifts into high gear.\"",
                    sentiment = LotteryReactionSentiment.RELIEVED
                )
            )
        }
        return reactions
    }
}
