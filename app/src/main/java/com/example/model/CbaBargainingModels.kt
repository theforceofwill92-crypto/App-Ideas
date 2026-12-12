package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Immutable
data class LockoutState(
    val active: Boolean = false,
    val stage: Int = 0, // 0 = none, 1 = Preseason Canceled, 2 = Half-Season Canceled, 3 = Full Season & Playoffs Canceled
    val consecutiveCanceledSeasons: Int = 0
) {
    val concessionBonusPct: Int
        get() = (stage.coerceIn(0, 3)) * 8

    val stageTitle: String
        get() = when {
            !active || stage <= 0 -> "Labor Peace"
            stage == 1 -> "Stage 1: Preseason Canceled"
            stage == 2 -> "Stage 2: Half-Season Canceled"
            else -> "Stage 3: Full Season & Playoffs Canceled"
        }
}

enum class CbaRevenueSplitOption(
    val id: String,
    val label: String,
    val playerSharePct: Int,
    val ownerDelta: Int,
    val unionDelta: Int,
    val capMultiplier: Double,
    val summary: String
) {
    PLAYERS_45_OWNERS_55(
        id = "bri_45_55",
        label = "45% Players / 55% Owners",
        playerSharePct = 45,
        ownerDelta = +15,
        unionDelta = -18,
        capMultiplier = 0.95,
        summary = "+15 Owners • -18 Union • 0.95x Salary Cap"
    ),
    EVEN_50_50(
        id = "bri_50_50",
        label = "50% / 50% Even Split",
        playerSharePct = 50,
        ownerDelta = 0,
        unionDelta = 0,
        capMultiplier = 1.0,
        summary = "Neutral • 1.0x Salary Cap"
    ),
    PLAYERS_53_OWNERS_47(
        id = "bri_53_47",
        label = "53% Players / 47% Owners",
        playerSharePct = 53,
        ownerDelta = -15,
        unionDelta = +18,
        capMultiplier = 1.10,
        summary = "-15 Owners • +18 Union • 1.1x Salary Cap"
    )
}

enum class CbaCapStructureOption(
    val id: String,
    val label: String,
    val smallMarketDelta: Int,
    val bigMarketDelta: Int,
    val unionDelta: Int,
    val salaryCapType: SalaryCapType,
    val strictness: SalaryCapStrictness,
    val summary: String
) {
    STRICT_HARD_CAP(
        id = "cap_hard",
        label = "Strict Hard Cap",
        smallMarketDelta = +18,
        bigMarketDelta = -4,
        unionDelta = -15,
        salaryCapType = SalaryCapType.HARD_CAP,
        strictness = SalaryCapStrictness.STRICT_HARD_CAP,
        summary = "+18 Small Markets • -4 Big Markets • -15 Union"
    ),
    SOFT_CAP_LUXURY_TAX(
        id = "cap_soft_tax",
        label = "Soft Cap + Luxury Tax",
        smallMarketDelta = -2,
        bigMarketDelta = +10,
        unionDelta = +6,
        salaryCapType = SalaryCapType.SOFT_CAP_LUXURY_TAX,
        strictness = SalaryCapStrictness.PROGRESSIVE_LUXURY_TAX,
        summary = "-2 Small Markets • +10 Big Markets • +6 Union"
    ),
    NO_CAP(
        id = "cap_none",
        label = "No Cap",
        smallMarketDelta = -25,
        bigMarketDelta = +15,
        unionDelta = +20,
        salaryCapType = SalaryCapType.FREE_MARKET,
        strictness = SalaryCapStrictness.UNRESTRICTED_MARKET,
        summary = "-25 Small Markets • +15 Big Markets • +20 Union"
    )
}

enum class CbaScheduleRestOption(
    val id: String,
    val label: String,
    val ownerDelta: Int,
    val unionDelta: Int,
    val cashDeltaMillions: Long,
    val byeWeeksPerTeam: Int,
    val summary: String
) {
    UNRESTRICTED_TV_FLEXING(
        id = "sched_tv_flex",
        label = "Unrestricted TV Flexing",
        ownerDelta = +10,
        unionDelta = -12,
        cashDeltaMillions = 10L,
        byeWeeksPerTeam = 1,
        summary = "+10 Owners • -12 Union • +$10M Cash • 1 Bye"
    ),
    NOTICE_14_DAY_INTL_BYES(
        id = "sched_notice_14",
        label = "14-Day Notice & Intl Byes",
        ownerDelta = 0,
        unionDelta = +6,
        cashDeltaMillions = 0L,
        byeWeeksPerTeam = 1,
        summary = "+6 Union • 1 Bye • International Travel Guardrail"
    ),
    SECOND_BYE_AND_FLEX_CAP(
        id = "sched_second_bye",
        label = "2nd Bye Week & Flex Cap",
        ownerDelta = -6,
        unionDelta = +15,
        cashDeltaMillions = 12L,
        byeWeeksPerTeam = 2,
        summary = "-6 Owners • +15 Union • +$12M TV Cash • 2 Byes"
    )
}

enum class CbaDisciplineEndorsementsOption(
    val id: String,
    val label: String,
    val ownerDelta: Int,
    val unionDelta: Int,
    val sponsorTrustDelta: Int,
    val summary: String
) {
    FULL_COMMISH_AUTHORITY(
        id = "disc_commish",
        label = "Full Commish Authority",
        ownerDelta = +8,
        unionDelta = -12,
        sponsorTrustDelta = +10,
        summary = "+8 Owners • -12 Union • +10 Sponsor Trust"
    ),
    NEUTRAL_ARBITRATION(
        id = "disc_arbitration",
        label = "Neutral Arbitration",
        ownerDelta = 0,
        unionDelta = +8,
        sponsorTrustDelta = -4,
        summary = "+8 Union • -4 Sponsors • Independent Tribunal"
    ),
    FREE_SHOE_PODCAST_RIGHTS(
        id = "disc_free_rights",
        label = "Free Shoe/Podcast Rights",
        ownerDelta = -6,
        unionDelta = +14,
        sponsorTrustDelta = -12,
        summary = "-6 Owners • +14 Union • -12 Sponsors"
    )
}

@Immutable
data class CbaBargainingSelections(
    val revenueSplit: CbaRevenueSplitOption = CbaRevenueSplitOption.EVEN_50_50,
    val capStructure: CbaCapStructureOption = CbaCapStructureOption.SOFT_CAP_LUXURY_TAX,
    val scheduleRest: CbaScheduleRestOption = CbaScheduleRestOption.NOTICE_14_DAY_INTL_BYES,
    val disciplineEndorsements: CbaDisciplineEndorsementsOption = CbaDisciplineEndorsementsOption.NEUTRAL_ARBITRATION
)

@Immutable
data class CbaApprovalPreview(
    val ownerScore: Int,
    val unionScore: Int,
    val concessionBonus: Int,
    val projectedSmallMarketApproval: Int,
    val projectedBigMarketApproval: Int,
    val smallMarketDelta: Int,
    val bigMarketDelta: Int,
    val unionDelta: Int,
    val sponsorTrustDelta: Int,
    val cashDeltaMillions: Long,
    val projectedSalaryCapMillions: Long,
    val byeWeeksPerTeam: Int,
    val canRatify: Boolean
)

@Immutable
data class CbaRatificationOutcome(
    val ratified: Boolean,
    val selections: CbaBargainingSelections,
    val preview: CbaApprovalPreview,
    val updatedUnion: LaborUnionAgreement,
    val updatedRuleBook: LeagueRuleBook,
    val updatedFranchises: List<Franchise>,
    val updatedSmallMarketApproval: Int,
    val updatedBigMarketApproval: Int,
    val updatedOwnerApproval: Int,
    val updatedSponsorTrustScore: Int,
    val cashDeltaMillions: Long,
    val updatedLockoutState: LockoutState,
    val cbaYearsLeft: Int,
    val headline: String
)

@Immutable
data class LockoutEscalationOutcome(
    val nextLockoutState: LockoutState,
    val stageApplied: Int,
    val seasonCanceled: Boolean,
    val triggersCatastrophicFiring: Boolean,
    val cashDeltaMillions: Long,
    val fanSentimentDelta: Int,
    val rivalHypeDelta: Int,
    val nextSalaryCapMillions: Long,
    val updatedLuxuryTaxMillions: Long,
    val headline: String
)

object CbaBargainingEngine {

    const val RATIFICATION_THRESHOLD = 50
    const val STANDARD_CBA_TERM_YEARS = 5

    fun computeApprovalPreview(
        selections: CbaBargainingSelections,
        smallMarketApproval: Int,
        bigMarketApproval: Int,
        unionHappiness: Int,
        lockoutState: LockoutState,
        currentSalaryCapMillions: Long,
        minCapFloorMillions: Long = 10L
    ): CbaApprovalPreview {
        val concession = lockoutState.concessionBonusPct

        val smallClauseDelta = selections.revenueSplit.ownerDelta +
            selections.capStructure.smallMarketDelta +
            selections.scheduleRest.ownerDelta +
            selections.disciplineEndorsements.ownerDelta

        val bigClauseDelta = selections.revenueSplit.ownerDelta +
            selections.capStructure.bigMarketDelta +
            selections.scheduleRest.ownerDelta +
            selections.disciplineEndorsements.ownerDelta

        val unionClauseDelta = selections.revenueSplit.unionDelta +
            selections.capStructure.unionDelta +
            selections.scheduleRest.unionDelta +
            selections.disciplineEndorsements.unionDelta

        val projectedSmall = (smallMarketApproval + smallClauseDelta + concession).coerceIn(0, 100)
        val projectedBig = (bigMarketApproval + bigClauseDelta + concession).coerceIn(0, 100)

        val avgBaseOwners = (smallMarketApproval + bigMarketApproval) / 2.0
        val avgClauseOwners = (smallClauseDelta + bigClauseDelta) / 2.0
        val ownerScore = (avgBaseOwners + avgClauseOwners + concession).roundToInt().coerceIn(0, 100)
        val unionScore = (unionHappiness + unionClauseDelta + concession).coerceIn(0, 100)

        val projectedCap = (currentSalaryCapMillions * selections.revenueSplit.capMultiplier)
            .roundToLong()
            .coerceAtLeast(minCapFloorMillions)

        return CbaApprovalPreview(
            ownerScore = ownerScore,
            unionScore = unionScore,
            concessionBonus = concession,
            projectedSmallMarketApproval = projectedSmall,
            projectedBigMarketApproval = projectedBig,
            smallMarketDelta = smallClauseDelta,
            bigMarketDelta = bigClauseDelta,
            unionDelta = unionClauseDelta,
            sponsorTrustDelta = selections.disciplineEndorsements.sponsorTrustDelta,
            cashDeltaMillions = selections.scheduleRest.cashDeltaMillions,
            projectedSalaryCapMillions = projectedCap,
            byeWeeksPerTeam = selections.scheduleRest.byeWeeksPerTeam,
            canRatify = ownerScore >= RATIFICATION_THRESHOLD && unionScore >= RATIFICATION_THRESHOLD
        )
    }

    fun ratifyFiveYearCba(
        selections: CbaBargainingSelections,
        smallMarketApproval: Int,
        bigMarketApproval: Int,
        currentOwnerApproval: Int,
        currentSponsorTrust: Int,
        currentUnion: LaborUnionAgreement,
        currentRuleBook: LeagueRuleBook,
        franchises: List<Franchise>,
        lockoutState: LockoutState,
        startingEra: StartingEra
    ): CbaRatificationOutcome {
        val minCapFloor = (startingEra.initialSalaryCapMillions / 2L).coerceAtLeast(8L)
        val preview = computeApprovalPreview(
            selections = selections,
            smallMarketApproval = smallMarketApproval,
            bigMarketApproval = bigMarketApproval,
            unionHappiness = currentUnion.unionSatisfaction,
            lockoutState = lockoutState,
            currentSalaryCapMillions = currentUnion.salaryCapMillions,
            minCapFloorMillions = minCapFloor
        )
        if (!preview.canRatify) {
            return CbaRatificationOutcome(
                ratified = false,
                selections = selections,
                preview = preview,
                updatedUnion = currentUnion,
                updatedRuleBook = currentRuleBook,
                updatedFranchises = franchises,
                updatedSmallMarketApproval = smallMarketApproval,
                updatedBigMarketApproval = bigMarketApproval,
                updatedOwnerApproval = currentOwnerApproval,
                updatedSponsorTrustScore = currentSponsorTrust,
                cashDeltaMillions = 0L,
                updatedLockoutState = lockoutState,
                cbaYearsLeft = 0,
                headline = "Ratification blocked: both Owner (${preview.ownerScore}%) and Union (${preview.unionScore}%) approval must reach 50%+."
            )
        }

        val capRatio = if (currentUnion.salaryCapMillions > 0L) {
            preview.projectedSalaryCapMillions.toDouble() / currentUnion.salaryCapMillions.toDouble()
        } else 1.0
        val nextTaxThreshold = (currentUnion.luxuryTaxThresholdMillions * capRatio)
            .roundToLong()
            .coerceAtLeast(preview.projectedSalaryCapMillions + 4L)

        val updatedFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
            franchises = franchises,
            delta = (preview.smallMarketDelta + preview.bigMarketDelta) / 2 + preview.concessionBonus,
            smallMarketDelta = preview.smallMarketDelta + preview.concessionBonus,
            bigMarketDelta = preview.bigMarketDelta + preview.concessionBonus
        )
        val factionAfter = OwnerGovernanceEngine.computeFactionApprovals(
            franchises = updatedFranchises,
            fallbackApproval = preview.ownerScore
        )

        val nextRulesList = currentRuleBook.rules.map { rule ->
            when (rule.id) {
                "rule_salary_cap" -> rule.copy(
                    isEnacted = selections.capStructure != CbaCapStructureOption.NO_CAP
                )
                "rule_second_bye_week" -> rule.copy(
                    isEnacted = selections.scheduleRest.byeWeeksPerTeam >= 2
                )
                else -> rule
            }
        }
        val nextRuleBook = currentRuleBook.copy(
            rules = nextRulesList,
            salaryCapStrictness = selections.capStructure.strictness,
            byeWeeksPerTeam = selections.scheduleRest.byeWeeksPerTeam
        )

        val nextUnion = currentUnion.copy(
            unionSatisfaction = preview.unionScore.coerceIn(5, 100),
            strikeRisk = (currentUnion.strikeRisk - 25).coerceIn(4, 90),
            playerRevenueSharePct = selections.revenueSplit.playerSharePct,
            salaryCapType = selections.capStructure.salaryCapType,
            salaryCapMillions = preview.projectedSalaryCapMillions,
            luxuryTaxThresholdMillions = nextTaxThreshold,
            cbaYearsRemaining = STANDARD_CBA_TERM_YEARS,
            isLockoutActive = false,
            lockoutWeeksLost = 0,
            consecutiveLockoutSeasons = 0
        )

        val nextSponsorTrust = (currentSponsorTrust + preview.sponsorTrustDelta).coerceIn(5, 100)
        val clearedLockout = LockoutState(
            active = false,
            stage = 0,
            consecutiveCanceledSeasons = 0
        )

        val headline = "5-YEAR CBA RATIFIED: ${selections.revenueSplit.label} • ${selections.capStructure.label} " +
            "(Cap \$${preview.projectedSalaryCapMillions}M) • ${selections.scheduleRest.label} • ${selections.disciplineEndorsements.label}!"

        return CbaRatificationOutcome(
            ratified = true,
            selections = selections,
            preview = preview,
            updatedUnion = nextUnion,
            updatedRuleBook = nextRuleBook,
            updatedFranchises = updatedFranchises,
            updatedSmallMarketApproval = factionAfter.smallMarketApproval,
            updatedBigMarketApproval = factionAfter.bigMarketApproval,
            updatedOwnerApproval = factionAfter.overallApproval,
            updatedSponsorTrustScore = nextSponsorTrust,
            cashDeltaMillions = preview.cashDeltaMillions,
            updatedLockoutState = clearedLockout,
            cbaYearsLeft = STANDARD_CBA_TERM_YEARS,
            headline = headline
        )
    }

    fun escalateLockoutStage(
        lockoutState: LockoutState,
        currentSalaryCapMillions: Long,
        currentLuxuryTaxMillions: Long,
        rivalLeagueIsActive: Boolean,
        minCapFloorMillions: Long = 8L
    ): LockoutEscalationOutcome {
        val targetStage = when {
            !lockoutState.active || lockoutState.stage <= 0 -> 1
            lockoutState.stage == 1 -> 2
            else -> 3
        }

        return when (targetStage) {
            1 -> LockoutEscalationOutcome(
                nextLockoutState = lockoutState.copy(active = true, stage = 1),
                stageApplied = 1,
                seasonCanceled = false,
                triggersCatastrophicFiring = false,
                cashDeltaMillions = -10L,
                fanSentimentDelta = -10,
                rivalHypeDelta = 0,
                nextSalaryCapMillions = currentSalaryCapMillions,
                updatedLuxuryTaxMillions = currentLuxuryTaxMillions,
                headline = "LOCKOUT STAGE 1 (PRESEASON CANCELED): Training camps shuttered (-10 Fans, -\$10M Cash, +8% Concession Bonus unlocked)."
            )
            2 -> {
                val rivalBoost = if (rivalLeagueIsActive) 25 else 0
                val rivalTag = if (rivalBoost > 0) ", Rival League Hype +25" else ""
                LockoutEscalationOutcome(
                    nextLockoutState = lockoutState.copy(active = true, stage = 2),
                    stageApplied = 2,
                    seasonCanceled = false,
                    triggersCatastrophicFiring = false,
                    cashDeltaMillions = -35L,
                    fanSentimentDelta = -20,
                    rivalHypeDelta = rivalBoost,
                    nextSalaryCapMillions = currentSalaryCapMillions,
                    updatedLuxuryTaxMillions = currentLuxuryTaxMillions,
                    headline = "LOCKOUT STAGE 2 (HALF-SEASON CANCELED): National TV partners withhold rights payments (-20 Fans, -\$35M Cash$rivalTag, +16% Concession Bonus)."
                )
            }
            else -> {
                val nextCanceled = lockoutState.consecutiveCanceledSeasons + 1
                val droppedCap = (currentSalaryCapMillions * 0.85)
                    .roundToLong()
                    .coerceAtLeast(minCapFloorMillions)
                val droppedTax = (currentLuxuryTaxMillions * 0.85)
                    .roundToLong()
                    .coerceAtLeast(droppedCap + 2L)
                val firesCommish = nextCanceled >= EndOfCareerEngine.CONSECUTIVE_LOCKOUT_MAX_SEASONS
                LockoutEscalationOutcome(
                    nextLockoutState = LockoutState(
                        active = true,
                        stage = 3,
                        consecutiveCanceledSeasons = nextCanceled
                    ),
                    stageApplied = 3,
                    seasonCanceled = true,
                    triggersCatastrophicFiring = firesCommish,
                    cashDeltaMillions = 0L,
                    fanSentimentDelta = -30,
                    rivalHypeDelta = 0,
                    nextSalaryCapMillions = droppedCap,
                    updatedLuxuryTaxMillions = droppedTax,
                    headline = if (firesCommish) {
                        "CATASTROPHIC LABOR WAR: $nextCanceled consecutive seasons & playoffs canceled! Board & Sponsors terminate Commissioner immediately."
                    } else {
                        "LOCKOUT STAGE 3 (FULL SEASON & PLAYOFFS CANCELED): Championship canceled, Salary Cap dropped 15% to \$${droppedCap}M (-30 Fans, +24% Concession Bonus)."
                    }
                )
            }
        }
    }
}
