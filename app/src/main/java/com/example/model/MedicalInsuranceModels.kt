package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.roundToLong

enum class MedicalInsuranceTier(
    val title: String,
    val badgeLabel: String,
    val weeklyPremiumMillions: Long,
    val reimbursementRate: Double,
    val minWeeksRequired: Int,
    val aggravationReductionPct: Int,
    val description: String
) {
    BASIC_CATASTROPHIC(
        title = "Catastrophic Shield",
        badgeLabel = "BASIC",
        weeklyPremiumMillions = 1L,
        reimbursementRate = 0.45,
        minWeeksRequired = 4,
        aggravationReductionPct = 0,
        description = "Low \$1M/wk league premium; covers 45% salary relief on severe 4+ week injuries."
    ),
    STANDARD_LEAGUE_POOL(
        title = "League Medical Pool",
        badgeLabel = "STANDARD",
        weeklyPremiumMillions = 2L,
        reimbursementRate = 0.70,
        minWeeksRequired = 2,
        aggravationReductionPct = 10,
        description = "\$2M/wk premium; reimburses 70% prorated salary on 2+ week absences and trims aggravation risk by 10%."
    ),
    PREMIER_STAR_SHIELD(
        title = "Premier Star Protection",
        badgeLabel = "PREMIER",
        weeklyPremiumMillions = 4L,
        reimbursementRate = 0.95,
        minWeeksRequired = 1,
        aggravationReductionPct = 25,
        description = "\$4M/wk elite policy; covers 95% of star salary losses on 1+ week injuries and cuts aggravation odds 25%."
    )
}

@Immutable
data class InsuranceClaimRecord(
    val id: String,
    val injuryId: String,
    val seasonYear: Int,
    val weekNumber: Int,
    val franchiseId: String,
    val franchiseName: String,
    val playerId: String,
    val playerName: String,
    val playerOverall: Int,
    val salaryMillions: Long,
    val injuryDisplayName: String,
    val severityLabel: String,
    val weeksOut: Int,
    val coverageTier: MedicalInsuranceTier,
    val payoutMillions: Long,
    val isStarPlayer: Boolean,
    val isAutoClaim: Boolean
)

@Immutable
data class StarAvailabilityEntry(
    val playerId: String,
    val playerName: String,
    val position: String,
    val overallRating: Int,
    val statusLabel: String,
    val isUnavailable: Boolean,
    val isPlayingHurt: Boolean,
    val ovrImpact: Int
)

@Immutable
data class FranchiseMedicalImpactSummary(
    val franchiseId: String,
    val franchiseName: String,
    val teamColorHex: Long,
    val baseOvr: Int,
    val effectiveOvr: Int,
    val ovrPenalty: Int,
    val starPenaltyOvr: Int,
    val totalInjuredCount: Int,
    val startersOutCount: Int,
    val totalStarsCount: Int,
    val starsOutCount: Int,
    val starsHobbledCount: Int,
    val starStatuses: List<StarAvailabilityEntry>,
    val unavailableStarNames: List<String>,
    val hobbledStarNames: List<String>,
    val starAvailabilityStatus: String,
    val performanceImpactNote: String
)

@Immutable
data class MedicalInsuranceState(
    val selectedTier: MedicalInsuranceTier = MedicalInsuranceTier.STANDARD_LEAGUE_POOL,
    val autoFileClaims: Boolean = true,
    val claims: List<InsuranceClaimRecord> = emptyList(),
    val totalPayoutsCollectedMillions: Long = 0L,
    val totalPremiumsPaidMillions: Long = 0L,
    val lastMedicalHeadline: String = "League Medical Pool active — qualifying star & long-term injuries covered."
) {
    val netInsuranceBalanceMillions: Long
        get() = totalPayoutsCollectedMillions - totalPremiumsPaidMillions

    val claimedInjuryIds: Set<String>
        get() = claims.map { it.injuryId }.toSet()
}

data class WeeklyInsuranceProcessingResult(
    val updatedState: MedicalInsuranceState,
    val newClaims: List<InsuranceClaimRecord>,
    val payoutsThisWeekMillions: Long,
    val premiumPaidMillions: Long,
    val netCashAdjustmentMillions: Long,
    val headlines: List<String>
)

data class ManualClaimOutcome(
    val success: Boolean,
    val message: String,
    val updatedState: MedicalInsuranceState,
    val payoutMillions: Long = 0L
)

object MedicalInsuranceEngine {

    const val STAR_PLAYER_OVR_THRESHOLD = 84

    fun isStarPlayer(player: RosterPlayer, franchise: Franchise? = null): Boolean {
        if (player.overallRating >= STAR_PLAYER_OVR_THRESHOLD || player.isGenerational) return true
        if (franchise != null && franchise.roster.isNotEmpty()) {
            val topTwoIds = franchise.roster.sortedByDescending { it.overallRating }.take(2).map { it.id }.toSet()
            return player.id in topTwoIds && player.overallRating >= 78
        }
        return false
    }

    fun evaluateFranchiseMedicalImpact(franchise: Franchise): FranchiseMedicalImpactSummary {
        val baseOvr = (franchise.rosterRating + franchise.facilities.conditioningOvrBonus).coerceIn(52, 99)
        val effOvr = InjuryEngine.calculateDepthChartEffectiveRating(franchise)
        val ovrPenalty = (effOvr - baseOvr)
        val stars = InjuryEngine.getFranchiseStarPlayers(franchise)
        val unavailableStars = stars.filter { it.isUnavailableForGame }
        val hobbledStars = stars.filter { it.isInjured && !it.isUnavailableForGame }
        val starPenaltyOvr = InjuryEngine.calculateStarAvailabilityPenalty(franchise)

        val starStatuses = stars.map { star ->
            val ovrDrop = when {
                star.isUnavailableForGame -> -3
                star.isInjured -> (star.activeInjury?.type?.ovrPenalty ?: -2)
                else -> 0
            }
            StarAvailabilityEntry(
                playerId = star.id,
                playerName = star.name,
                position = star.position,
                overallRating = star.overallRating,
                statusLabel = star.healthStatusLabel,
                isUnavailable = star.isUnavailableForGame,
                isPlayingHurt = star.isInjured && !star.isUnavailableForGame,
                ovrImpact = ovrDrop
            )
        }

        val starStatusLabel = when {
            unavailableStars.size >= 2 -> "Crisis: ${unavailableStars.size} Stars Out"
            unavailableStars.size == 1 -> "Star Sidelined"
            hobbledStars.isNotEmpty() -> "Star Playing Hurt"
            else -> "Full Star Availability"
        }

        val holes = InjuryEngine.countUnresolvedStarterHoles(franchise)
        val note = when {
            holes > 0 -> "$holes unadjusted starter hole(s) + ${unavailableStars.size} star(s) out ($ovrPenalty OVR impact)"
            unavailableStars.isNotEmpty() -> "${unavailableStars.joinToString { it.name }} out (-$starPenaltyOvr star gravity • $ovrPenalty net OVR)"
            hobbledStars.isNotEmpty() -> "${hobbledStars.joinToString { it.name }} playing through injury ($ovrPenalty net OVR)"
            else -> "Core stars cleared at 100% strength"
        }

        return FranchiseMedicalImpactSummary(
            franchiseId = franchise.id,
            franchiseName = franchise.teamFullName,
            teamColorHex = franchise.colorHex,
            baseOvr = baseOvr,
            effectiveOvr = effOvr,
            ovrPenalty = ovrPenalty,
            starPenaltyOvr = starPenaltyOvr,
            totalInjuredCount = franchise.injuredPlayersCount,
            startersOutCount = holes,
            totalStarsCount = stars.size,
            starsOutCount = unavailableStars.size,
            starsHobbledCount = hobbledStars.size,
            starStatuses = starStatuses,
            unavailableStarNames = unavailableStars.map { it.name },
            hobbledStarNames = hobbledStars.map { it.name },
            starAvailabilityStatus = starStatusLabel,
            performanceImpactNote = note
        )
    }

    fun isInjuryEligibleForTier(
        injury: PlayerInjury,
        tier: MedicalInsuranceTier
    ): Boolean {
        if (injury.weeksRemaining <= 0 && injury.initialWeeks <= 0) return false
        val weeksSpan = maxOf(injury.initialWeeks, injury.weeksRemaining)
        if (weeksSpan >= tier.minWeeksRequired) return true
        return when (tier) {
            MedicalInsuranceTier.BASIC_CATASTROPHIC -> injury.type.severity == InjurySeverity.SEVERE
            MedicalInsuranceTier.STANDARD_LEAGUE_POOL -> injury.isOnInjuredReserve || !injury.type.severity.canPlayThrough
            MedicalInsuranceTier.PREMIER_STAR_SHIELD -> injury.type.severity != InjurySeverity.DAY_TO_DAY || weeksSpan >= 1
        }
    }

    fun calculateClaimPayoutMillions(
        player: RosterPlayer,
        weeksOut: Int,
        tier: MedicalInsuranceTier,
        isStar: Boolean
    ): Long {
        val inj = player.activeInjury
        val effectiveWeeks = maxOf(weeksOut, inj?.initialWeeks ?: 0, inj?.weeksRemaining ?: 0).coerceAtLeast(1)
        if (inj != null && !isInjuryEligibleForTier(inj, tier)) return 0L
        if (inj == null && effectiveWeeks < tier.minWeeksRequired) return 0L

        val weeklySalary = (player.salaryMillions.coerceAtLeast(4L).toDouble() / 16.0)
        val starBonusMultiplier = if (isStar) 1.35 else 1.0
        val raw = weeklySalary * effectiveWeeks * tier.reimbursementRate * starBonusMultiplier
        val maxCap = (player.salaryMillions.coerceAtLeast(4L) * 0.95).roundToLong().coerceAtLeast(1L)
        return raw.roundToLong().coerceIn(1L, maxCap)
    }

    fun findPendingEligibleClaims(
        currentState: MedicalInsuranceState,
        franchises: List<Franchise>
    ): List<Triple<Franchise, RosterPlayer, Long>> {
        val claimedIds = currentState.claimedInjuryIds
        val tier = currentState.selectedTier
        val pending = mutableListOf<Triple<Franchise, RosterPlayer, Long>>()
        franchises.forEach { team ->
            team.roster.forEach { player ->
                val inj = player.activeInjury ?: return@forEach
                if (inj.id in claimedIds) return@forEach
                if (!isInjuryEligibleForTier(inj, tier)) return@forEach
                val isStar = isStarPlayer(player, team)
                val payout = calculateClaimPayoutMillions(player, inj.initialWeeks, tier, isStar)
                if (payout > 0L) {
                    pending.add(Triple(team, player, payout))
                }
            }
        }
        return pending.sortedByDescending { it.third }
    }

    fun processWeeklyInsuranceAndReports(
        currentState: MedicalInsuranceState,
        updatedFranchises: List<Franchise>,
        newInjuryLogs: List<InjuryEventLog>,
        seasonYear: Int,
        weekNumber: Int,
        isPlayoffs: Boolean
    ): WeeklyInsuranceProcessingResult {
        val tier = currentState.selectedTier
        val premiumPaid = tier.weeklyPremiumMillions
        val existingClaimIds = currentState.claimedInjuryIds.toMutableSet()
        val newlyFiled = mutableListOf<InsuranceClaimRecord>()
        val headlines = mutableListOf<String>()

        if (currentState.autoFileClaims) {
            // Check new injuries and existing unclaimed IR/eligible injuries
            updatedFranchises.forEach { team ->
                team.roster.forEach { player ->
                    val inj = player.activeInjury ?: return@forEach
                    if (inj.id in existingClaimIds) return@forEach
                    if (!isInjuryEligibleForTier(inj, tier)) return@forEach
                    val isStar = isStarPlayer(player, team)
                    val payout = calculateClaimPayoutMillions(player, inj.initialWeeks, tier, isStar)
                    if (payout > 0L) {
                        val claim = InsuranceClaimRecord(
                            id = "claim_${seasonYear}_w${weekNumber}_${player.id}_${inj.id.takeLast(6)}",
                            injuryId = inj.id,
                            seasonYear = seasonYear,
                            weekNumber = weekNumber,
                            franchiseId = team.id,
                            franchiseName = team.teamFullName,
                            playerId = player.id,
                            playerName = player.name,
                            playerOverall = player.overallRating,
                            salaryMillions = player.salaryMillions,
                            injuryDisplayName = inj.type.displayName,
                            severityLabel = inj.type.severity.label,
                            weeksOut = inj.initialWeeks.coerceAtLeast(inj.weeksRemaining),
                            coverageTier = tier,
                            payoutMillions = payout,
                            isStarPlayer = isStar,
                            isAutoClaim = true
                        )
                        existingClaimIds.add(inj.id)
                        newlyFiled.add(claim)
                    }
                }
            }
        } else {
            val pendingCount = findPendingEligibleClaims(currentState, updatedFranchises).size
            if (pendingCount > 0 && newInjuryLogs.isNotEmpty()) {
                headlines.add(
                    "INSURANCE DESK (W$weekNumber): $pendingCount eligible injury claim(s) awaiting manual filing in Medical Center."
                )
            }
        }

        val payoutsTotal = newlyFiled.sumOf { it.payoutMillions }
        val netCash = payoutsTotal - premiumPaid
        if (newlyFiled.isNotEmpty()) {
            val lead = newlyFiled.maxByOrNull { it.payoutMillions }!!
            headlines.add(
                "INSURANCE PAYOUT (W$weekNumber): ${tier.title} reimbursed +\$${payoutsTotal}M across ${newlyFiled.size} claim(s) (Lead: ${lead.playerName} +\$${lead.payoutMillions}M)."
            )
        }

        val updatedClaims = (newlyFiled + currentState.claims).take(60)
        val lastHeadline = headlines.firstOrNull() ?: currentState.lastMedicalHeadline

        val nextState = currentState.copy(
            claims = updatedClaims,
            totalPayoutsCollectedMillions = currentState.totalPayoutsCollectedMillions + payoutsTotal,
            totalPremiumsPaidMillions = currentState.totalPremiumsPaidMillions + premiumPaid,
            lastMedicalHeadline = lastHeadline
        )

        return WeeklyInsuranceProcessingResult(
            updatedState = nextState,
            newClaims = newlyFiled,
            payoutsThisWeekMillions = payoutsTotal,
            premiumPaidMillions = premiumPaid,
            netCashAdjustmentMillions = netCash,
            headlines = headlines
        )
    }

    fun fileManualClaim(
        currentState: MedicalInsuranceState,
        franchise: Franchise,
        player: RosterPlayer,
        seasonYear: Int,
        weekNumber: Int
    ): ManualClaimOutcome {
        val inj = player.activeInjury
            ?: return ManualClaimOutcome(false, "${player.name} is currently healthy.", currentState)
        if (inj.id in currentState.claimedInjuryIds) {
            return ManualClaimOutcome(false, "Insurance claim already paid for ${player.name}'s ${inj.type.displayName}.", currentState)
        }
        val tier = currentState.selectedTier
        if (!isInjuryEligibleForTier(inj, tier)) {
            return ManualClaimOutcome(
                false,
                "${inj.type.displayName} (${inj.weeksRemaining}W) falls below ${tier.title} (${tier.minWeeksRequired}W min).",
                currentState
            )
        }
        val isStar = isStarPlayer(player, franchise)
        val payout = calculateClaimPayoutMillions(player, inj.initialWeeks, tier, isStar)
        if (payout <= 0L) {
            return ManualClaimOutcome(false, "Calculated reimbursement is \$0M under ${tier.title}.", currentState)
        }
        val claim = InsuranceClaimRecord(
            id = "claim_${seasonYear}_w${weekNumber}_${player.id}_${System.currentTimeMillis() % 10000}",
            injuryId = inj.id,
            seasonYear = seasonYear,
            weekNumber = weekNumber,
            franchiseId = franchise.id,
            franchiseName = franchise.teamFullName,
            playerId = player.id,
            playerName = player.name,
            playerOverall = player.overallRating,
            salaryMillions = player.salaryMillions,
            injuryDisplayName = inj.type.displayName,
            severityLabel = inj.type.severity.label,
            weeksOut = inj.initialWeeks.coerceAtLeast(inj.weeksRemaining),
            coverageTier = tier,
            payoutMillions = payout,
            isStarPlayer = isStar,
            isAutoClaim = false
        )
        val headline = "INSURANCE CLAIM PAID: Collected +\$${payout}M for ${player.name} (${franchise.nickname}, ${inj.type.displayName})."
        val nextState = currentState.copy(
            claims = (listOf(claim) + currentState.claims).take(60),
            totalPayoutsCollectedMillions = currentState.totalPayoutsCollectedMillions + payout,
            lastMedicalHeadline = headline
        )
        return ManualClaimOutcome(
            success = true,
            message = headline,
            updatedState = nextState,
            payoutMillions = payout
        )
    }

    fun fileAllPendingClaims(
        currentState: MedicalInsuranceState,
        franchises: List<Franchise>,
        seasonYear: Int,
        weekNumber: Int
    ): ManualClaimOutcome {
        val pending = findPendingEligibleClaims(currentState, franchises)
        if (pending.isEmpty()) {
            return ManualClaimOutcome(false, "No unclaimed eligible injuries match ${currentState.selectedTier.title}.", currentState)
        }
        var working = currentState
        var totalPayout = 0L
        var count = 0
        pending.forEach { (team, player, _) ->
            val res = fileManualClaim(working, team, player, seasonYear, weekNumber)
            if (res.success) {
                working = res.updatedState
                totalPayout += res.payoutMillions
                count++
            }
        }
        val msg = "INSURANCE SETTLEMENT: Filed $count pending claim(s) for +\$${totalPayout}M total reimbursement."
        return ManualClaimOutcome(
            success = count > 0,
            message = msg,
            updatedState = working.copy(lastMedicalHeadline = msg),
            payoutMillions = totalPayout
        )
    }
}
