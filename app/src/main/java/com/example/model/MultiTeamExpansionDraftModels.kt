package com.example.model

import com.example.data.InitialLeagueData
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class ExpansionProtectionRulePreset(
    val title: String,
    val badge: String,
    val protectionLimit: Int,
    val expansionFeeMultiplier: Double,
    val ownerApprovalDelta: Int,
    val fanSentimentDelta: Int,
    val feeImpactLabel: String,
    val governanceImpactLabel: String,
    val summary: String,
    val accentColorHex: Long
) {
    GENEROUS(
        title = "Generous Expansion Rules",
        badge = "Protect 7 • +20% Fee",
        protectionLimit = 7,
        expansionFeeMultiplier = 1.20,
        ownerApprovalDelta = -12,
        fanSentimentDelta = 0,
        feeImpactLabel = "+20% Expansion Fee",
        governanceImpactLabel = "-12 Owner Approval",
        summary = "Existing clubs protect only their top 7 players, exposing rotation talent in exchange for a +20% expansion fee premium (-12 Owner Approval).",
        accentColorHex = 0xFF06B6D4
    ),
    BALANCED(
        title = "Balanced Rules",
        badge = "Protect 10 • Standard",
        protectionLimit = 10,
        expansionFeeMultiplier = 1.00,
        ownerApprovalDelta = 0,
        fanSentimentDelta = 0,
        feeImpactLabel = "Standard Fee (0%)",
        governanceImpactLabel = "Neutral Approvals",
        summary = "Standard league charter protecting each club's top 10 organizational players with zero fee premium or governance backlash.",
        accentColorHex = 0xFFFFB800
    ),
    OWNER_FRIENDLY(
        title = "Owner-Friendly Rules",
        badge = "Protect 14 • +10 Owners",
        protectionLimit = 14,
        expansionFeeMultiplier = 1.00,
        ownerApprovalDelta = 10,
        fanSentimentDelta = -6,
        feeImpactLabel = "Standard Fee (0%)",
        governanceImpactLabel = "+10 Owner Approval • -6 Fan Sentiment",
        summary = "Incumbent owners lock down 14 players per club (+10 Owner Approval), limiting expansion star power (-6 Fan Sentiment).",
        accentColorHex = 0xFF10B981
    )
}

data class MultiTeamExpansionEntryRequest(
    val targetCityId: String,
    val nickname: String,
    val brandColorHex: Long,
    val secondaryColorHex: Long? = null,
    val ownershipType: OwnershipType,
    val preferredArchetype: OwnerArchetype? = null,
    val customOwnerName: String? = null
)

data class MultiTeamExpansionTeamConfig(
    val city: MarketCity,
    val nickname: String,
    val brandColorHex: Long,
    val secondaryColorHex: Long,
    val ownershipType: OwnershipType,
    val ownerArchetype: OwnerArchetype,
    val ownerFullName: String,
    val baseFeeMillions: Long,
    val adjustedFeeMillions: Long,
    val draftOrderIndex: Int
) {
    val fullName: String
        get() = "${city.name} $nickname"
}

data class MultiTeamExpansionPick(
    val overallPickNumber: Int,
    val round: Int,
    val pickInRound: Int,
    val expansionTeamCityId: String,
    val expansionTeamName: String,
    val player: ExpansionDraftPlayer
)

enum class MultiTeamExpansionPhase(val label: String) {
    RULE_SELECTION("Protection Rules"),
    SNAKE_DRAFT("10-Round Snake Draft"),
    SUMMARY("Draft Summary")
}

data class MultiTeamExpansionDraftSession(
    val expansionTeams: List<MultiTeamExpansionTeamConfig>,
    val selectedRulePreset: ExpansionProtectionRulePreset = ExpansionProtectionRulePreset.BALANCED,
    val protectionLimit: Int = selectedRulePreset.protectionLimit,
    val maxLossesPerTeam: Int = MultiTeamExpansionDraftEngine.MAX_LOSSES_PER_TEAM,
    val totalRounds: Int = MultiTeamExpansionDraftEngine.TOTAL_SNAKE_ROUNDS,
    val currentRound: Int = 1,
    val phase: MultiTeamExpansionPhase = MultiTeamExpansionPhase.RULE_SELECTION,
    val protectedPlayersByTeam: Map<String, List<ExpansionDraftPlayer>> = emptyMap(),
    val unprotectedPool: List<ExpansionDraftPlayer> = emptyList(),
    val supplementalFreeAgentPool: List<ExpansionDraftPlayer> = emptyList(),
    val lossesByTeamId: Map<String, Int> = emptyMap(),
    val removedCappedTeamIds: Set<String> = emptySet(),
    val draftPicks: List<MultiTeamExpansionPick> = emptyList()
) {
    val isCompleted: Boolean
        get() = phase == MultiTeamExpansionPhase.SUMMARY

    val totalAdjustedFeesMillions: Long
        get() = expansionTeams.sumOf { it.adjustedFeeMillions }

    val totalExpectedPicks: Int
        get() = expansionTeams.size * totalRounds

    val currentRoundPickCount: Int
        get() = draftPicks.count { it.round == currentRound }

    val currentTeamOnClock: MultiTeamExpansionTeamConfig?
        get() = if (phase == MultiTeamExpansionPhase.SNAKE_DRAFT) {
            snakeOrderForRound(currentRound).getOrNull(currentRoundPickCount)
        } else {
            null
        }

    fun snakeOrderForRound(round: Int): List<MultiTeamExpansionTeamConfig> =
        if (round % 2 == 1) expansionTeams else expansionTeams.reversed()

    fun picksForExpansionTeam(cityId: String): List<MultiTeamExpansionPick> =
        draftPicks.filter { it.expansionTeamCityId == cityId }

    fun topPicksForExpansionTeam(cityId: String, limit: Int = 3): List<MultiTeamExpansionPick> =
        picksForExpansionTeam(cityId)
            .sortedWith(
                compareByDescending<MultiTeamExpansionPick> { it.player.overallRating }
                    .thenBy { it.overallPickNumber }
            )
            .take(limit)

    fun averageOvrForExpansionTeam(cityId: String): Int {
        val picks = picksForExpansionTeam(cityId)
        return if (picks.isEmpty()) 75 else picks.map { it.player.overallRating }.average().roundToInt()
    }

    fun totalPayrollForExpansionTeam(cityId: String): Long =
        picksForExpansionTeam(cityId).sumOf { it.player.salaryMillions.roundToLong().coerceAtLeast(2L) }

    fun lossesForTeam(teamId: String): Int = lossesByTeamId[teamId] ?: 0

    fun isExistingTeamCapped(teamId: String): Boolean = lossesForTeam(teamId) >= maxLossesPerTeam
}

object MultiTeamExpansionDraftEngine {
    const val MIN_EXPANSION_TEAMS = 2
    const val MAX_EXPANSION_TEAMS = 4
    const val TOTAL_SNAKE_ROUNDS = 10
    const val MAX_LOSSES_PER_TEAM = 2
    const val MIN_PROTECTION_LIMIT = 5
    const val MAX_PROTECTION_LIMIT = 15
    const val MIN_LOSSES_PER_TEAM = 1
    const val MAX_LOSSES_PER_TEAM_CAP = 5
    const val DEFAULT_ORG_DEPTH_FLOOR = 18

    private val reserveFirstNames = listOf(
        "Evan", "Nolan", "Cole", "Trevor", "Miles", "Aiden", "Lukas", "Trey",
        "Bryce", "Kieran", "Gavin", "Jalen", "Seth", "Omar", "Nico", "Garrett",
        "Callum", "Hector", "Dante", "Bennett"
    )
    private val reserveLastNames = listOf(
        "porter", "Benson", "Keller", "Gallagher", "Finley", "Holloway", "Vargas",
        "Donovan", "Fletcher", "McBride", "Santana", "whitaker", "Cross", "delgado",
        "brennan", "Harmon", "Sutton", "Okafor", "Lindholm", "kovalenko"
    ).map { it.replaceFirstChar { c -> c.uppercase() } }

    data class PoolBuildResult(
        val protectedPlayersByTeam: Map<String, List<ExpansionDraftPlayer>>,
        val unprotectedPool: List<ExpansionDraftPlayer>,
        val supplementalFreeAgentPool: List<ExpansionDraftPlayer>
    )

    fun calculateAdjustedFee(
        baseFeeMillions: Long,
        preset: ExpansionProtectionRulePreset
    ): Long = (baseFeeMillions.toDouble() * preset.expansionFeeMultiplier).roundToLong()

    fun createSession(
        entries: List<MultiTeamExpansionEntryRequest>,
        cities: List<MarketCity>,
        existingFranchises: List<Franchise>,
        minorState: MinorLeagueState,
        freeAgentPool: List<FreeAgentPlayer>,
        sportType: SportType,
        initialPreset: ExpansionProtectionRulePreset = ExpansionProtectionRulePreset.BALANCED,
        minOrgDepthPerTeam: Int = DEFAULT_ORG_DEPTH_FLOOR,
        customProtectionLimit: Int? = null,
        customMaxLossesPerTeam: Int? = null
    ): MultiTeamExpansionDraftSession? {
        if (entries.size !in MIN_EXPANSION_TEAMS..MAX_EXPANSION_TEAMS) return null
        val distinctCityIds = entries.map { it.targetCityId }.distinct()
        if (distinctCityIds.size != entries.size) return null

        val resolvedProtectionLimit = (customProtectionLimit ?: initialPreset.protectionLimit)
            .coerceIn(MIN_PROTECTION_LIMIT, MAX_PROTECTION_LIMIT)
        val resolvedMaxLosses = (customMaxLossesPerTeam ?: MAX_LOSSES_PER_TEAM)
            .coerceIn(MIN_LOSSES_PER_TEAM, MAX_LOSSES_PER_TEAM_CAP)

        val configs = entries.mapIndexed { idx, entry ->
            val city = cities.find { it.id == entry.targetCityId } ?: return null
            if (city.hasFranchise) return null
            val (resolvedPrimary, resolvedSecondary) = FranchiseIdentityEngine.normalizeColorPair(
                entry.brandColorHex,
                entry.secondaryColorHex
            )
            val previewOwner = OwnerGovernanceEngine.buildExpansionOwnershipGroup(
                city = city,
                ownershipType = entry.ownershipType,
                existingFranchises = existingFranchises,
                preferredArchetype = entry.preferredArchetype,
                customOwnerName = entry.customOwnerName
            )
            MultiTeamExpansionTeamConfig(
                city = city,
                nickname = entry.nickname.trim().ifEmpty { "${city.name} Expansion" },
                brandColorHex = resolvedPrimary,
                secondaryColorHex = resolvedSecondary,
                ownershipType = entry.ownershipType,
                ownerArchetype = previewOwner.primaryOwner.archetype,
                ownerFullName = previewOwner.primaryOwner.fullName,
                baseFeeMillions = city.expansionFeeMillions,
                adjustedFeeMillions = calculateAdjustedFee(city.expansionFeeMillions, initialPreset),
                draftOrderIndex = idx
            )
        }

        val pools = buildProtectionPools(
            existingFranchises = existingFranchises,
            minorState = minorState,
            freeAgentPool = freeAgentPool,
            sportType = sportType,
            protectionLimit = resolvedProtectionLimit,
            requiredTotalPicks = configs.size * TOTAL_SNAKE_ROUNDS,
            minOrgDepthPerTeam = minOrgDepthPerTeam
        )

        return MultiTeamExpansionDraftSession(
            expansionTeams = configs,
            selectedRulePreset = initialPreset,
            protectionLimit = resolvedProtectionLimit,
            maxLossesPerTeam = resolvedMaxLosses,
            totalRounds = TOTAL_SNAKE_ROUNDS,
            currentRound = 1,
            phase = MultiTeamExpansionPhase.RULE_SELECTION,
            protectedPlayersByTeam = pools.protectedPlayersByTeam,
            unprotectedPool = pools.unprotectedPool,
            supplementalFreeAgentPool = pools.supplementalFreeAgentPool,
            lossesByTeamId = existingFranchises.associate { it.id to 0 },
            removedCappedTeamIds = emptySet(),
            draftPicks = emptyList()
        )
    }

    fun selectProtectionRule(
        session: MultiTeamExpansionDraftSession,
        preset: ExpansionProtectionRulePreset,
        existingFranchises: List<Franchise>,
        minorState: MinorLeagueState,
        freeAgentPool: List<FreeAgentPlayer>,
        sportType: SportType,
        minOrgDepthPerTeam: Int = DEFAULT_ORG_DEPTH_FLOOR
    ): MultiTeamExpansionDraftSession {
        if (session.phase != MultiTeamExpansionPhase.RULE_SELECTION) return session
        val pools = buildProtectionPools(
            existingFranchises = existingFranchises,
            minorState = minorState,
            freeAgentPool = freeAgentPool,
            sportType = sportType,
            protectionLimit = preset.protectionLimit,
            requiredTotalPicks = session.expansionTeams.size * session.totalRounds,
            minOrgDepthPerTeam = minOrgDepthPerTeam
        )
        val updatedTeams = session.expansionTeams.map { cfg ->
            cfg.copy(adjustedFeeMillions = calculateAdjustedFee(cfg.baseFeeMillions, preset))
        }
        return session.copy(
            expansionTeams = updatedTeams,
            selectedRulePreset = preset,
            protectionLimit = preset.protectionLimit,
            protectedPlayersByTeam = pools.protectedPlayersByTeam,
            unprotectedPool = pools.unprotectedPool,
            supplementalFreeAgentPool = pools.supplementalFreeAgentPool,
            lossesByTeamId = existingFranchises.associate { it.id to 0 },
            removedCappedTeamIds = emptySet()
        )
    }

    fun updateDraftConfiguration(
        session: MultiTeamExpansionDraftSession,
        protectionLimit: Int? = null,
        maxLossesPerTeam: Int? = null,
        existingFranchises: List<Franchise>,
        minorState: MinorLeagueState,
        freeAgentPool: List<FreeAgentPlayer>,
        sportType: SportType,
        minOrgDepthPerTeam: Int = DEFAULT_ORG_DEPTH_FLOOR
    ): MultiTeamExpansionDraftSession {
        if (session.phase != MultiTeamExpansionPhase.RULE_SELECTION) return session
        val nextProtectionLimit = (protectionLimit ?: session.protectionLimit)
            .coerceIn(MIN_PROTECTION_LIMIT, MAX_PROTECTION_LIMIT)
        val nextMaxLosses = (maxLossesPerTeam ?: session.maxLossesPerTeam)
            .coerceIn(MIN_LOSSES_PER_TEAM, MAX_LOSSES_PER_TEAM_CAP)

        if (nextProtectionLimit == session.protectionLimit) {
            return session.copy(maxLossesPerTeam = nextMaxLosses)
        }

        val pools = buildProtectionPools(
            existingFranchises = existingFranchises,
            minorState = minorState,
            freeAgentPool = freeAgentPool,
            sportType = sportType,
            protectionLimit = nextProtectionLimit,
            requiredTotalPicks = session.expansionTeams.size * session.totalRounds,
            minOrgDepthPerTeam = minOrgDepthPerTeam
        )
        return session.copy(
            protectionLimit = nextProtectionLimit,
            maxLossesPerTeam = nextMaxLosses,
            protectedPlayersByTeam = pools.protectedPlayersByTeam,
            unprotectedPool = pools.unprotectedPool,
            supplementalFreeAgentPool = pools.supplementalFreeAgentPool,
            lossesByTeamId = existingFranchises.associate { it.id to 0 },
            removedCappedTeamIds = emptySet()
        )
    }

    fun startSnakeDraft(session: MultiTeamExpansionDraftSession): MultiTeamExpansionDraftSession {
        if (session.phase != MultiTeamExpansionPhase.RULE_SELECTION) return session
        return session.copy(
            phase = MultiTeamExpansionPhase.SNAKE_DRAFT,
            currentRound = 1
        )
    }

    fun buildProtectionPools(
        existingFranchises: List<Franchise>,
        minorState: MinorLeagueState,
        freeAgentPool: List<FreeAgentPlayer>,
        sportType: SportType,
        protectionLimit: Int,
        requiredTotalPicks: Int = MAX_EXPANSION_TEAMS * TOTAL_SNAKE_ROUNDS,
        minOrgDepthPerTeam: Int = DEFAULT_ORG_DEPTH_FLOOR
    ): PoolBuildResult {
        val protectedByTeam = mutableMapOf<String, List<ExpansionDraftPlayer>>()
        val sharedUnprotected = mutableListOf<ExpansionDraftPlayer>()
        val positions = sportType.starterPositions
        val archetypes = sportType.archetypes
        val affiliatesByParent = minorState.affiliates.associateBy { it.parentFranchiseId }

        existingFranchises.forEach { team ->
            val teamPlayers = mutableListOf<ExpansionDraftPlayer>()

            // 1. Active franchise roster players
            team.roster.forEachIndexed { idx, rp ->
                val roleLabel = if (rp.isStarter) "Starter" else "Rotation"
                teamPlayers.add(
                    ExpansionDraftPlayer(
                        id = "exp_roster_${team.id}_${rp.id}",
                        name = rp.name,
                        position = rp.position,
                        overallRating = rp.overallRating,
                        age = rp.age,
                        salaryMillions = rp.salaryMillions.toDouble().coerceAtLeast(2.0),
                        sourceTeamId = team.id,
                        sourceTeamName = team.teamFullName,
                        archetype = rp.archetype.ifBlank { archetypes[idx % archetypes.size] },
                        isProtected = false,
                        keyTrait = "$roleLabel • ${rp.contractYearsRemaining}y deal",
                        sourceType = ExpansionDraftSourceType.EXISTING_ROSTER,
                        sourcePlayerId = rp.id,
                        contractYearsRemaining = rp.contractYearsRemaining
                    )
                )
            }

            // 2. Minor-league affiliate prospects belonging to this franchise
            val affiliate = affiliatesByParent[team.id]
            affiliate?.supplementalProspects?.forEach { sp ->
                teamPlayers.add(
                    ExpansionDraftPlayer(
                        id = "exp_minor_${team.id}_${sp.id}",
                        name = sp.name,
                        position = sp.position,
                        overallRating = sp.overallRating,
                        age = sp.age,
                        salaryMillions = sp.salaryMillions.coerceAtLeast(2.0),
                        sourceTeamId = team.id,
                        sourceTeamName = team.teamFullName,
                        archetype = sp.archetype,
                        isProtected = false,
                        keyTrait = "Affiliate Prospect • 2y ELC",
                        sourceType = ExpansionDraftSourceType.EXISTING_ROSTER,
                        sourcePlayerId = sp.id,
                        contractYearsRemaining = 2
                    )
                )
            }

            // 3. Organizational two-way/reserve depth so 7/10/14 protection tiers all expose meaningful pools
            if (teamPlayers.size < minOrgDepthPerTeam) {
                val seedBase = team.id.hashCode() and 0x7FFF
                val minActiveOvr = team.roster.minOfOrNull { it.overallRating } ?: 75
                var slot = 0
                while (teamPlayers.size < minOrgDepthPerTeam) {
                    val fName = reserveFirstNames[Math.floorMod(seedBase + slot * 3, reserveFirstNames.size)]
                    val lName = reserveLastNames[Math.floorMod(seedBase * 2 + slot * 5, reserveLastNames.size)]
                    val pos = positions[Math.floorMod(seedBase + slot, positions.size)]
                    val ovr = (minActiveOvr - 2 - Math.floorMod(slot, 7)).coerceIn(66, 75)
                    val reserveId = "exp_org_${team.id}_$slot"
                    teamPlayers.add(
                        ExpansionDraftPlayer(
                            id = reserveId,
                            name = "$fName $lName",
                            position = pos,
                            overallRating = ovr,
                            age = 21 + Math.floorMod(seedBase + slot, 7),
                            salaryMillions = (2.0 + (ovr - 66) * 0.35).let { Math.round(it * 10.0) / 10.0 },
                            sourceTeamId = team.id,
                            sourceTeamName = team.teamFullName,
                            archetype = archetypes[Math.floorMod(seedBase + slot, archetypes.size)],
                            isProtected = false,
                            keyTrait = "Org Reserve • Two-Way",
                            sourceType = ExpansionDraftSourceType.EXISTING_ROSTER,
                            sourcePlayerId = reserveId,
                            contractYearsRemaining = 2
                        )
                    )
                    slot++
                }
            }

            // Protect each existing team's top-rated players up to protectionLimit
            val sortedOrg = teamPlayers.sortedWith(
                compareByDescending<ExpansionDraftPlayer> { it.overallRating }
                    .thenByDescending { it.id.startsWith("exp_roster_") }
                    .thenBy { it.name }
            )
            val safeLimit = protectionLimit.coerceAtLeast(0)
            val protectedList = sortedOrg.take(safeLimit).map { it.copy(isProtected = true) }
            val unprotectedList = sortedOrg.drop(safeLimit).map { it.copy(isProtected = false) }

            protectedByTeam[team.id] = protectedList
            sharedUnprotected.addAll(unprotectedList)
        }

        val sortedUnprotected = sharedUnprotected.sortedWith(
            compareByDescending<ExpansionDraftPlayer> { it.overallRating }
                .thenBy { it.name }
                .thenBy { it.sourceTeamId }
        )

        // Supplemental free agents used only if unprotectedPool becomes empty (e.g. all teams hit 2-loss cap)
        val baseFreeAgents = if (freeAgentPool.isNotEmpty()) {
            freeAgentPool
        } else {
            FreeAgencyEngine.generateInitialFreeAgentPool(sportType, 2026)
        }
        val supplementalFa = baseFreeAgents.map { fa ->
            ExpansionDraftPlayer(
                id = "exp_fa_${fa.id}",
                name = fa.name,
                position = fa.position,
                overallRating = fa.overallRating,
                age = fa.age,
                salaryMillions = fa.askingSalaryMillions.toDouble().coerceAtLeast(2.0),
                sourceTeamId = "free_agency_pool",
                sourceTeamName = if (fa.formerFranchiseName.isNotBlank()) "FA • ex-${fa.formerFranchiseName}" else "Free Agency Pool",
                archetype = fa.archetype,
                isProtected = false,
                keyTrait = fa.bioTag.ifBlank { "${fa.experienceYears}y Vet • ${fa.preferredYears}y Ask" },
                sourceType = ExpansionDraftSourceType.FREE_AGENCY_POOL,
                sourcePlayerId = fa.id,
                contractYearsRemaining = fa.preferredYears
            )
        }.toMutableList()

        // Guarantee enough supplemental players to complete 10 full rounds even after all existing clubs hit maxLossesPerTeam
        var overflowIdx = 0
        while (supplementalFa.size < requiredTotalPicks + 10) {
            val fName = reserveFirstNames[(overflowIdx * 7 + 3) % reserveFirstNames.size]
            val lName = reserveLastNames[(overflowIdx * 11 + 5) % reserveLastNames.size]
            val pos = positions[overflowIdx % positions.size]
            val ovr = (75 - (overflowIdx % 8)).coerceIn(66, 76)
            val faId = "exp_supp_fa_$overflowIdx"
            supplementalFa.add(
                ExpansionDraftPlayer(
                    id = faId,
                    name = "$fName $lName",
                    position = pos,
                    overallRating = ovr,
                    age = 22 + (overflowIdx % 7),
                    salaryMillions = 2.5 + (ovr - 66) * 0.3,
                    sourceTeamId = "free_agency_pool",
                    sourceTeamName = "International / FA Pool",
                    archetype = archetypes[overflowIdx % archetypes.size],
                    isProtected = false,
                    keyTrait = "Expansion Supplemental FA",
                    sourceType = ExpansionDraftSourceType.FREE_AGENCY_POOL,
                    sourcePlayerId = faId,
                    contractYearsRemaining = 2
                )
            )
            overflowIdx++
        }

        return PoolBuildResult(
            protectedPlayersByTeam = protectedByTeam,
            unprotectedPool = sortedUnprotected,
            supplementalFreeAgentPool = supplementalFa.sortedByDescending { it.overallRating }
        )
    }

    fun pickPlayerForCurrentTurn(
        session: MultiTeamExpansionDraftSession,
        playerId: String? = null
    ): MultiTeamExpansionDraftSession {
        if (session.phase != MultiTeamExpansionPhase.SNAKE_DRAFT) return session
        val onClock = session.currentTeamOnClock ?: return session

        val chosen = if (playerId != null) {
            session.unprotectedPool.find { it.id == playerId && !session.isExistingTeamCapped(it.sourceTeamId) }
                ?: session.supplementalFreeAgentPool.find { it.id == playerId }
        } else {
            chooseBestCandidateForTeam(session, onClock)
        } ?: return session

        val overallPick = session.draftPicks.size + 1
        val pickInRound = session.currentRoundPickCount + 1
        val draftedCopy = chosen.copy(isDrafted = true)
        val newPick = MultiTeamExpansionPick(
            overallPickNumber = overallPick,
            round = session.currentRound,
            pickInRound = pickInRound,
            expansionTeamCityId = onClock.city.id,
            expansionTeamName = onClock.fullName,
            player = draftedCopy
        )

        var nextLosses = session.lossesByTeamId
        var nextCappedIds = session.removedCappedTeamIds
        var nextUnprotected = session.unprotectedPool.filterNot { it.id == chosen.id }
        val nextSuppFa = session.supplementalFreeAgentPool.filterNot { it.id == chosen.id }

        if (chosen.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER &&
            chosen.sourceTeamId != "free_agency_pool"
        ) {
            val updatedCount = (session.lossesByTeamId[chosen.sourceTeamId] ?: 0) + 1
            nextLosses = session.lossesByTeamId + (chosen.sourceTeamId to updatedCount)
            if (updatedCount >= session.maxLossesPerTeam) {
                // Immediately remove all remaining players belonging to this capped team from unprotectedPool
                nextUnprotected = nextUnprotected.filterNot { it.sourceTeamId == chosen.sourceTeamId }
                nextCappedIds = session.removedCappedTeamIds + chosen.sourceTeamId
            }
        }

        val updatedPicks = session.draftPicks + newPick
        val roundFinished = pickInRound >= session.expansionTeams.size
        val draftFinished = roundFinished && session.currentRound >= session.totalRounds

        val nextPhase = if (draftFinished) MultiTeamExpansionPhase.SUMMARY else MultiTeamExpansionPhase.SNAKE_DRAFT
        val nextRound = when {
            draftFinished -> session.totalRounds
            roundFinished -> session.currentRound + 1
            else -> session.currentRound
        }

        return session.copy(
            currentRound = nextRound,
            phase = nextPhase,
            unprotectedPool = nextUnprotected,
            supplementalFreeAgentPool = nextSuppFa,
            lossesByTeamId = nextLosses,
            removedCappedTeamIds = nextCappedIds,
            draftPicks = updatedPicks
        )
    }

    fun simNextRound(session: MultiTeamExpansionDraftSession): MultiTeamExpansionDraftSession {
        if (session.phase != MultiTeamExpansionPhase.SNAKE_DRAFT) return session
        val targetRound = session.currentRound
        var current = session
        while (current.phase == MultiTeamExpansionPhase.SNAKE_DRAFT && current.currentRound == targetRound) {
            val updated = pickPlayerForCurrentTurn(current, playerId = null)
            if (updated == current) break
            current = updated
        }
        return current
    }

    fun simAll(session: MultiTeamExpansionDraftSession): MultiTeamExpansionDraftSession {
        var current = session
        if (current.phase == MultiTeamExpansionPhase.RULE_SELECTION) {
            current = startSnakeDraft(current)
        }
        var guard = 0
        while (current.phase == MultiTeamExpansionPhase.SNAKE_DRAFT && guard < 100) {
            val updated = simNextRound(current)
            if (updated == current) break
            current = updated
            guard++
        }
        return current
    }

    private fun chooseBestCandidateForTeam(
        session: MultiTeamExpansionDraftSession,
        team: MultiTeamExpansionTeamConfig
    ): ExpansionDraftPlayer? {
        val eligibleUnprotected = session.unprotectedPool.filterNot {
            it.sourceType == ExpansionDraftSourceType.EXISTING_ROSTER && session.isExistingTeamCapped(it.sourceTeamId)
        }
        if (eligibleUnprotected.isNotEmpty()) {
            val existingPositions = session.picksForExpansionTeam(team.city.id).map { it.player.position }.groupingBy { it }.eachCount()
            return eligibleUnprotected.maxWithOrNull(
                compareBy<ExpansionDraftPlayer> { it.overallRating }
                    .thenByDescending { if ((existingPositions[it.position] ?: 0) < 2) 1 else 0 }
                    .thenBy { -it.age }
            )
        }
        return session.supplementalFreeAgentPool.firstOrNull()
    }
}
