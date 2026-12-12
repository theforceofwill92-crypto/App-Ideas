package com.example.model

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Compact season-level statistical snapshot stored inside [PlayerSeasonLogEntry].
 */
data class PlayerSeasonStatsSnapshot(
    val points: Int = 0,
    val rebounds: Int = 0,
    val assists: Int = 0,
    val stealsBlocks: Int = 0,
    val bestGamePoints: Int = 0
) {
    fun ppg(gamesPlayed: Int): Double =
        if (gamesPlayed <= 0) 0.0 else ((points.toDouble() / gamesPlayed) * 10.0).roundToInt() / 10.0

    fun rpg(gamesPlayed: Int): Double =
        if (gamesPlayed <= 0) 0.0 else ((rebounds.toDouble() / gamesPlayed) * 10.0).roundToInt() / 10.0

    fun apg(gamesPlayed: Int): Double =
        if (gamesPlayed <= 0) 0.0 else ((assists.toDouble() / gamesPlayed) * 10.0).roundToInt() / 10.0
}

/**
 * Compact season log appended at the end of every season (Parent League or Rival League).
 */
data class PlayerSeasonLogEntry(
    val year: Int,
    val teamName: String,
    val leagueName: String,
    val gamesPlayed: Int,
    val stats: PlayerSeasonStatsSnapshot,
    val awards: List<String> = emptyList(),
    val isRivalLeague: Boolean = false,
    val isTaintedSeason: Boolean = false,
    val taintReason: String? = null
)

enum class MilestoneType(val badge: String, val accentHex: Long) {
    DRAFTED("DRAFTED", 0xFF3B82F6),
    MVP("MVP", 0xFFF59E0B),
    FINALS_MVP("FINALS MVP", 0xFF10B981),
    SCORING_CHAMPION("SCORING TITLE", 0xFFEF4444),
    ALL_LEAGUE("ALL-LEAGUE", 0xFF06B6D4),
    CHAMPIONSHIP("CHAMPION", 0xFFEAB308),
    RIVAL_DEFECTION("RIVAL DEFECTION", 0xFFEC4899),
    SUSPENSION("SUSPENDED", 0xFFDC2626),
    RECORD_BREAKING_GAME("RECORD GAME", 0xFF8B5CF6),
    RETIREMENT("RETIRED", 0xFF64748B),
    HALL_OF_FAME("HALL OF FAME", 0xFFF59E0B)
}

data class PlayerCareerMilestone(
    val id: String,
    val year: Int,
    val week: Int? = null,
    val type: MilestoneType,
    val title: String,
    val detail: String,
    val teamName: String = "",
    val leagueName: String = "Apex Premier League"
)

data class PlayerCareerTotalsSummary(
    val seasonsPlayed: Int,
    val gamesPlayed: Int,
    val totalPoints: Int,
    val totalRebounds: Int,
    val totalAssists: Int,
    val totalStealsBlocks: Int,
    val championships: Int,
    val mvpCount: Int,
    val awardsCount: Int,
    val ppg: Double,
    val rpg: Double,
    val apg: Double,
    val rivalSeasonsIncluded: Int,
    val rivalSeasonsExcluded: Int
)

/**
 * Unified, persistent career dossier for any player across active rosters,
 * free agency, rival leagues, retirement, and the Hall of Fame.
 */
data class PlayerCareerProfile(
    val playerId: String,
    val playerName: String,
    val position: String,
    val archetype: String = "Two-Way Star",
    val draftYear: Int,
    val draftPick: Int,
    val age: Int,
    val currentOverall: Int,
    val peakOverall: Int,
    val currentTeamId: String = "",
    val currentTeamName: String = "Free Agent",
    val currentLeagueName: String = "Apex Premier League",
    val isRetired: Boolean = false,
    val retiredYear: Int? = null,
    val isHallOfFamer: Boolean = false,
    val hallOfFameInductionYear: Int? = null,
    val inRivalLeague: Boolean = false,
    val isGenerational: Boolean = false,
    val mediaHype: Int = 55,
    val seasonLogs: List<PlayerSeasonLogEntry> = emptyList(),
    val milestones: List<PlayerCareerMilestone> = emptyList()
) {
    val draftPedigreeLabel: String
        get() = if (draftPick > 0) "$draftYear • Pick #$draftPick" else "$draftYear • Undrafted"

    fun filteredSeasonLogs(countRivalLeagueSeasons: Boolean): List<PlayerSeasonLogEntry> =
        if (countRivalLeagueSeasons) seasonLogs else seasonLogs.filter { !it.isRivalLeague }

    fun careerTotals(countRivalLeagueSeasons: Boolean): PlayerCareerTotalsSummary {
        val eligibleLogs = filteredSeasonLogs(countRivalLeagueSeasons)
        val rivalIncluded = eligibleLogs.count { it.isRivalLeague }
        val rivalExcluded = seasonLogs.count { it.isRivalLeague } - rivalIncluded
        val games = eligibleLogs.sumOf { it.gamesPlayed }
        val pts = eligibleLogs.sumOf { it.stats.points }
        val reb = eligibleLogs.sumOf { it.stats.rebounds }
        val ast = eligibleLogs.sumOf { it.stats.assists }
        val def = eligibleLogs.sumOf { it.stats.stealsBlocks }
        val champMilestones = milestones.count { it.type == MilestoneType.CHAMPIONSHIP }
        val champAwardLogs = eligibleLogs.count { log -> log.awards.any { it.equals("League Champion", ignoreCase = true) } }
        val totalChamps = maxOf(champMilestones, champAwardLogs)
        val mvpCount = maxOf(
            milestones.count { it.type == MilestoneType.MVP },
            eligibleLogs.count { log -> log.awards.any { it.equals("MVP", ignoreCase = true) || it.equals("League MVP", ignoreCase = true) } }
        )
        val allAwardsCount = eligibleLogs.sumOf { it.awards.size }

        return PlayerCareerTotalsSummary(
            seasonsPlayed = eligibleLogs.size,
            gamesPlayed = games,
            totalPoints = pts,
            totalRebounds = reb,
            totalAssists = ast,
            totalStealsBlocks = def,
            championships = totalChamps,
            mvpCount = mvpCount,
            awardsCount = allAwardsCount,
            ppg = if (games <= 0) 0.0 else ((pts.toDouble() / games) * 10.0).roundToInt() / 10.0,
            rpg = if (games <= 0) 0.0 else ((reb.toDouble() / games) * 10.0).roundToInt() / 10.0,
            apg = if (games <= 0) 0.0 else ((ast.toDouble() / games) * 10.0).roundToInt() / 10.0,
            rivalSeasonsIncluded = rivalIncluded,
            rivalSeasonsExcluded = rivalExcluded.coerceAtLeast(0)
        )
    }
}

data class AgeProgressionChange(
    val playerId: String,
    val playerName: String,
    val franchiseId: String,
    val franchiseName: String,
    val oldAge: Int,
    val newAge: Int,
    val oldOverall: Int,
    val newOverall: Int,
    val ovrDelta: Int,
    val tierLabel: String,
    val retired: Boolean
)

data class AllTimeCareerLeaderRow(
    val rank: Int,
    val playerId: String,
    val playerName: String,
    val position: String,
    val teamName: String,
    val statusBadge: String,
    val seasonsPlayed: Int,
    val gamesPlayed: Int,
    val totalPoints: Int,
    val totalRebounds: Int,
    val totalAssists: Int,
    val championships: Int,
    val mvpCount: Int,
    val ppg: Double,
    val hasRivalSeasons: Boolean,
    val rivalSeasonsCounted: Boolean
)

data class HofWaitingCandidate(
    val playerId: String,
    val playerName: String,
    val position: String,
    val primaryTeamName: String,
    val retiredYear: Int,
    val eligibleYear: Int,
    val yearsWaiting: Int,
    val yearsRemaining: Int,
    val hofScore: Double,
    val qualifiesUnderCurrentRuling: Boolean,
    val totals: PlayerCareerTotalsSummary,
    val peakOverall: Int
)

data class OffseasonCareerRolloverResult(
    val updatedFranchises: List<Franchise>,
    val updatedCareers: Map<String, PlayerCareerProfile>,
    val retiredPlayers: List<RetiredPlayer>,
    val newHallOfFameInductees: List<HallOfFameInductee>,
    val progressionChanges: List<AgeProgressionChange>,
    val headlines: List<String>,
    val expiringGenerationalRookieIds: List<String> = emptyList()
)

data class PlayerReferenceLink(
    val playerId: String,
    val playerName: String,
    val teamName: String = ""
)

object PlayerCareerEngine {

    const val HOF_WAITING_YEARS = 3

    fun retirementProbabilityForAge(age: Int): Double = when {
        age <= 34 -> 0.0
        age == 35 -> 0.18
        age == 36 -> 0.32
        age == 37 -> 0.48
        age == 38 -> 0.65
        age == 39 -> 0.82
        else -> 0.94
    }

    /**
     * Applies the offseason age-progression check to a single player:
     * - Ages 19-23: gain +2 to +4 OVR
     * - Ages 24-29: stay at peak (+0)
     * - Ages 30+: lose -2 to -4 OVR (with rising retirement odds after age 34)
     */
    fun applyOffseasonAgeProgression(
        player: RosterPlayer,
        seasonYear: Int,
        random: Random = Random.Default,
        allowRetirement: Boolean = true,
        coachScheme: CoachingScheme? = null
    ): Pair<RosterPlayer, AgeProgressionChange> {
        val nextAge = (player.age + 1).coerceAtLeast(19)
        val devBonus = if (coachScheme == CoachingScheme.PLAYER_DEVELOPER &&
            player.age < HeadCoachEngine.PLAYER_DEVELOPER_AGE_CAP
        ) {
            HeadCoachEngine.PLAYER_DEVELOPER_EXTRA_GROWTH
        } else 0
        val rawNextOvr = if (player.isGenerational) {
            when {
                nextAge <= 20 -> maxOf(player.overallRating + random.nextInt(4, 6) + devBonus, 91)
                nextAge == 21 -> maxOf(player.overallRating + random.nextInt(3, 6) + devBonus, 94)
                nextAge == 22 -> maxOf(player.overallRating + random.nextInt(3, 6) + devBonus, 96)
                player.age <= 23 -> maxOf(player.overallRating + random.nextInt(1, 3) + devBonus, 96)
                player.age in 24..29 -> player.overallRating
                else -> player.overallRating - random.nextInt(2, 5)
            }
        } else {
            val delta = when {
                player.age in 19..23 -> random.nextInt(2, 5) + devBonus // +2..+4 base, +1 Player Developer
                player.age in 24..29 -> 0
                player.age >= 30 -> -random.nextInt(2, 5) // -2, -3, or -4
                else -> 1 + devBonus
            }
            player.overallRating + delta
        }
        val nextOvr = rawNextOvr.coerceIn(58, 99)
        val ovrDelta = nextOvr - player.overallRating
        val devSuffix = if (devBonus > 0) " • Coach Dev +$devBonus" else ""
        val tierLabel = when {
            player.isGenerational && player.age in 19..23 -> "Generational Surge (+$ovrDelta)$devSuffix"
            player.isGenerational && player.age in 24..29 -> "Generational Prime (0)"
            player.age in 19..23 -> "Ascending Youth (+$ovrDelta)$devSuffix"
            player.age in 24..29 -> "Prime Peak (0)"
            else -> "Veteran Decline ($ovrDelta)"
        }
        val retireProb = if (allowRetirement) retirementProbabilityForAge(player.age) else 0.0
        val shouldRetire = retireProb > 0.0 && random.nextDouble() < retireProb
        val nextContractYears = if (player.isRookieContract && player.contractYearsRemaining > 0) {
            (player.contractYearsRemaining - 1).coerceAtLeast(0)
        } else {
            player.contractYearsRemaining
        }

        val updatedPlayer = if (shouldRetire) {
            player.copy(
                overallRating = nextOvr,
                isRetired = true,
                retiredYear = seasonYear
            )
        } else {
            player.copy(
                age = nextAge,
                overallRating = nextOvr,
                potentialRating = maxOf(player.potentialRating, nextOvr),
                contractYearsRemaining = nextContractYears
            )
        }

        val change = AgeProgressionChange(
            playerId = player.id,
            playerName = player.name,
            franchiseId = player.franchiseId,
            franchiseName = "",
            oldAge = player.age,
            newAge = if (shouldRetire) player.age else nextAge,
            oldOverall = player.overallRating,
            newOverall = nextOvr,
            ovrDelta = ovrDelta,
            tierLabel = tierLabel,
            retired = shouldRetire
        )
        return updatedPlayer to change
    }

    /**
     * Ensures every active roster player, free agent, rival league star, and inaugural HoF legend
     * has complete draftYear, draftPick, age, charter seasonLogs[], and starter milestones[].
     */
    fun seedInitialCareerProfiles(
        franchises: List<Franchise>,
        sportType: SportType,
        currentYear: Int,
        leagueName: String = "Apex Premier League",
        freeAgents: List<FreeAgentPlayer> = emptyList(),
        rivalLeague: RivalLeague? = null,
        inauguralHof: List<HallOfFameInductee> = emptyList(),
        existingProfiles: Map<String, PlayerCareerProfile> = emptyMap()
    ): Pair<List<Franchise>, Map<String, PlayerCareerProfile>> {
        val profiles = existingProfiles.toMutableMap()

        val updatedFranchises = franchises.map { team ->
            val updatedRoster = team.roster.mapIndexed { idx, rawPlayer ->
                val existing = profiles[rawPlayer.id]
                val seededPlayer = populateRosterPlayerCareerFields(
                    player = rawPlayer,
                    franchiseName = team.teamFullName,
                    leagueName = leagueName,
                    sportType = sportType,
                    currentYear = currentYear,
                    rosterIndex = idx,
                    existingProfile = existing
                )
                val currentPeak = maxOf(
                    existing?.peakOverall ?: seededPlayer.overallRating,
                    seededPlayer.overallRating
                )
                val mergedLogs = mergeSeasonLogs(existing?.seasonLogs.orEmpty(), seededPlayer.seasonLogs)
                val mergedMilestones = mergeMilestones(existing?.milestones.orEmpty(), seededPlayer.milestones)

                profiles[seededPlayer.id] = PlayerCareerProfile(
                    playerId = seededPlayer.id,
                    playerName = seededPlayer.name,
                    position = seededPlayer.position,
                    archetype = seededPlayer.archetype,
                    draftYear = seededPlayer.draftYear,
                    draftPick = seededPlayer.draftPick,
                    age = seededPlayer.age,
                    currentOverall = seededPlayer.overallRating,
                    peakOverall = currentPeak,
                    currentTeamId = team.id,
                    currentTeamName = team.teamFullName,
                    currentLeagueName = leagueName,
                    isRetired = seededPlayer.isRetired,
                    retiredYear = seededPlayer.retiredYear,
                    isHallOfFamer = existing?.isHallOfFamer ?: false,
                    hallOfFameInductionYear = existing?.hallOfFameInductionYear,
                    inRivalLeague = false,
                    isGenerational = seededPlayer.isGenerational || (existing?.isGenerational == true),
                    mediaHype = maxOf(seededPlayer.mediaHype, existing?.mediaHype ?: 55),
                    seasonLogs = mergedLogs,
                    milestones = mergedMilestones
                )
                seededPlayer.copy(
                    seasonLogs = mergedLogs,
                    milestones = mergedMilestones
                )
            }
            team.copy(roster = updatedRoster)
        }

        // Seed free agents
        freeAgents.forEach { fa ->
            if (!profiles.containsKey(fa.id)) {
                val draftYear = (currentYear - (fa.age - 20).coerceIn(1, 14)).coerceAtLeast(2012)
                val draftPick = ((abs(fa.id.hashCode()) % 45) + 1)
                val logs = buildHistoricalCharterLogs(
                    playerId = fa.id,
                    rating = fa.overallRating,
                    position = fa.position,
                    age = fa.age,
                    teamName = fa.formerFranchiseName,
                    leagueName = leagueName,
                    sportType = sportType,
                    currentYear = currentYear,
                    draftYear = draftYear
                )
                val draftMilestone = PlayerCareerMilestone(
                    id = "ms_draft_${fa.id}",
                    year = draftYear,
                    type = MilestoneType.DRAFTED,
                    title = "Drafted #$draftPick Overall ($draftYear)",
                    detail = "Selected #$draftPick overall as a ${fa.archetype} prospect.",
                    teamName = fa.formerFranchiseName,
                    leagueName = leagueName
                )
                profiles[fa.id] = PlayerCareerProfile(
                    playerId = fa.id,
                    playerName = fa.name,
                    position = fa.position,
                    archetype = fa.archetype,
                    draftYear = draftYear,
                    draftPick = draftPick,
                    age = fa.age,
                    currentOverall = fa.overallRating,
                    peakOverall = fa.overallRating,
                    currentTeamId = "",
                    currentTeamName = "Free Agent (${fa.formerFranchiseName})",
                    currentLeagueName = leagueName,
                    seasonLogs = logs,
                    milestones = listOf(draftMilestone)
                )
            }
        }

        // Seed rival league poached players
        if (rivalLeague != null) {
            val rivalTeamId = "rival_${rivalLeague.name.lowercase().replace(" ", "_")}"
            rivalLeague.poachedPlayers.forEach { rp ->
                val existing = profiles[rp.id]
                if (existing == null) {
                    val draftYear = (currentYear - (rp.age - 20).coerceIn(1, 14)).coerceAtLeast(2012)
                    val draftPick = ((abs(rp.id.hashCode()) % 30) + 1)
                    val logs = buildHistoricalCharterLogs(
                        playerId = rp.id,
                        rating = rp.overallRating,
                        position = rp.position,
                        age = rp.age,
                        teamName = rp.formerFranchiseName,
                        leagueName = leagueName,
                        sportType = sportType,
                        currentYear = currentYear,
                        draftYear = draftYear
                    )
                    profiles[rp.id] = PlayerCareerProfile(
                        playerId = rp.id,
                        playerName = rp.name,
                        position = rp.position,
                        archetype = rp.archetype,
                        draftYear = draftYear,
                        draftPick = draftPick,
                        age = rp.age,
                        currentOverall = rp.overallRating,
                        peakOverall = rp.overallRating,
                        currentTeamId = rivalTeamId,
                        currentTeamName = "${rivalLeague.name} Select",
                        currentLeagueName = rivalLeague.name,
                        inRivalLeague = true,
                        seasonLogs = logs,
                        milestones = listOf(
                            PlayerCareerMilestone(
                                id = "ms_draft_${rp.id}",
                                year = draftYear,
                                type = MilestoneType.DRAFTED,
                                title = "Drafted #$draftPick Overall ($draftYear)",
                                detail = "Entered pro ranks at Pick #$draftPick.",
                                teamName = rp.formerFranchiseName,
                                leagueName = leagueName
                            ),
                            PlayerCareerMilestone(
                                id = "ms_rival_${rp.id}_$currentYear",
                                year = currentYear,
                                type = MilestoneType.RIVAL_DEFECTION,
                                title = "Defected to ${rivalLeague.name}",
                                detail = "Signed marquee rival contract jumping from $leagueName.",
                                teamName = "${rivalLeague.name} Select",
                                leagueName = rivalLeague.name
                            )
                        )
                    )
                }
            }
        }

        // Seed inaugural Hall of Fame legends so clicking them opens rich career tables
        inauguralHof.forEach { hof ->
            val key = hof.playerId.ifBlank { hof.id }
            if (!profiles.containsKey(key)) {
                val retiredYr = (hof.inductionYear - HOF_WAITING_YEARS).coerceAtLeast(2015)
                val draftYr = (retiredYr - 12).coerceAtLeast(2005)
                val draftPick = ((abs(key.hashCode()) % 12) + 1)
                val seasons = 12
                val gpPerSeason = (hof.gamesPlayed / seasons).coerceAtLeast(14)
                val ptsPerSeason = (hof.careerPoints / seasons).coerceAtLeast(12)
                val rebPerSeason = (hof.careerRebounds / seasons).coerceAtLeast(8)
                val astPerSeason = (hof.careerAssists / seasons).coerceAtLeast(6)

                val logs = (0 until seasons).map { sIdx ->
                    val yr = draftYr + sIdx
                    val curve = when {
                        sIdx <= 2 -> 0.82 + (sIdx * 0.08)
                        sIdx in 3..8 -> 1.08
                        else -> 0.90 - ((sIdx - 8) * 0.05)
                    }.coerceAtLeast(0.65)
                    val awards = buildList {
                        if (sIdx == 4 || (hof.weeklyHonors >= 15 && sIdx == 6)) add("All-League First Team")
                        if (sIdx == 5 && hof.championships >= 2) add("MVP")
                        if (sIdx in 5 until (5 + hof.championships).coerceAtMost(seasons)) add("League Champion")
                    }
                    PlayerSeasonLogEntry(
                        year = yr,
                        teamName = hof.primaryFranchiseName,
                        leagueName = leagueName,
                        gamesPlayed = gpPerSeason,
                        stats = PlayerSeasonStatsSnapshot(
                            points = (ptsPerSeason * curve).roundToInt(),
                            rebounds = (rebPerSeason * curve).roundToInt(),
                            assists = (astPerSeason * curve).roundToInt(),
                            stealsBlocks = (gpPerSeason * 1.9).roundToInt(),
                            bestGamePoints = ((ptsPerSeason * curve) / gpPerSeason * 1.75).roundToInt().coerceAtLeast(2)
                        ),
                        awards = awards,
                        isRivalLeague = false
                    )
                }

                val milestones = mutableListOf(
                    PlayerCareerMilestone(
                        id = "ms_draft_$key",
                        year = draftYr,
                        type = MilestoneType.DRAFTED,
                        title = "Drafted #$draftPick Overall ($draftYr)",
                        detail = "Franchise cornerstone drafted by ${hof.primaryFranchiseName}.",
                        teamName = hof.primaryFranchiseName,
                        leagueName = leagueName
                    ),
                    PlayerCareerMilestone(
                        id = "ms_retire_$key",
                        year = retiredYr,
                        type = MilestoneType.RETIREMENT,
                        title = "Retired After $seasons Seasons",
                        detail = "Hung up the jersey with ${hof.peakRating} Peak OVR and ${hof.careerPoints} career points.",
                        teamName = hof.primaryFranchiseName,
                        leagueName = leagueName
                    ),
                    PlayerCareerMilestone(
                        id = "ms_hof_$key",
                        year = hof.inductionYear,
                        type = MilestoneType.HALL_OF_FAME,
                        title = "Inducted into Hall of Fame (${hof.inductionYear})",
                        detail = "${hof.legacyTier} — ${hof.bio}",
                        teamName = hof.primaryFranchiseName,
                        leagueName = leagueName
                    )
                )
                repeat(hof.championships.coerceAtMost(4)) { cIdx ->
                    milestones.add(
                        PlayerCareerMilestone(
                            id = "ms_champ_${key}_$cIdx",
                            year = (draftYr + 5 + cIdx).coerceAtMost(retiredYr),
                            type = MilestoneType.CHAMPIONSHIP,
                            title = "$leagueName Champion",
                            detail = "Captured championship ring #${cIdx + 1} with ${hof.primaryFranchiseName}.",
                            teamName = hof.primaryFranchiseName,
                            leagueName = leagueName
                        )
                    )
                }

                profiles[key] = PlayerCareerProfile(
                    playerId = key,
                    playerName = hof.name,
                    position = hof.position,
                    archetype = hof.legacyTier,
                    draftYear = draftYr,
                    draftPick = draftPick,
                    age = 37,
                    currentOverall = (hof.peakRating - 9).coerceAtLeast(74),
                    peakOverall = hof.peakRating,
                    currentTeamId = hof.primaryFranchiseId,
                    currentTeamName = hof.primaryFranchiseName,
                    currentLeagueName = leagueName,
                    isRetired = true,
                    retiredYear = retiredYr,
                    isHallOfFamer = true,
                    hallOfFameInductionYear = hof.inductionYear,
                    inRivalLeague = false,
                    seasonLogs = logs,
                    milestones = milestones.sortedBy { it.year }
                )
            }
        }

        return updatedFranchises to profiles
    }

    private fun populateRosterPlayerCareerFields(
        player: RosterPlayer,
        franchiseName: String,
        leagueName: String,
        sportType: SportType,
        currentYear: Int,
        rosterIndex: Int,
        existingProfile: PlayerCareerProfile?
    ): RosterPlayer {
        val yearsPro = (player.age - 20).coerceIn(0, 14)
        val computedDraftYear = existingProfile?.draftYear
            ?: if (player.draftYear in 1990..currentYear + 1 && player.draftPick > 0) player.draftYear
            else (currentYear - yearsPro).coerceAtLeast(2012)
        val computedDraftPick = existingProfile?.draftPick?.takeIf { it > 0 }
            ?: if (player.draftPick > 0) player.draftPick
            else when {
                player.overallRating >= 90 -> ((abs(player.id.hashCode()) % 5) + 1)
                player.overallRating >= 84 -> ((abs(player.id.hashCode()) % 12) + 3)
                player.overallRating >= 78 -> ((abs(player.id.hashCode()) % 22) + 10)
                else -> ((abs(player.id.hashCode()) % 30) + 25)
            }

        val logs = if (player.seasonLogs.isNotEmpty()) {
            player.seasonLogs
        } else if (existingProfile != null && existingProfile.seasonLogs.isNotEmpty()) {
            existingProfile.seasonLogs
        } else {
            buildHistoricalCharterLogs(
                playerId = player.id,
                rating = player.overallRating,
                position = player.position,
                age = player.age,
                teamName = franchiseName,
                leagueName = leagueName,
                sportType = sportType,
                currentYear = currentYear,
                draftYear = computedDraftYear
            )
        }

        val milestones = if (player.milestones.isNotEmpty()) {
            player.milestones
        } else if (existingProfile != null && existingProfile.milestones.isNotEmpty()) {
            existingProfile.milestones
        } else {
            val base = mutableListOf(
                PlayerCareerMilestone(
                    id = "ms_draft_${player.id}",
                    year = computedDraftYear,
                    type = MilestoneType.DRAFTED,
                    title = "Drafted #$computedDraftPick Overall ($computedDraftYear)",
                    detail = "Selected #$computedDraftPick overall out of college by $franchiseName.",
                    teamName = franchiseName,
                    leagueName = leagueName
                )
            )
            if (player.overallRating >= 90 && player.age >= 26 && rosterIndex == 0) {
                base.add(
                    PlayerCareerMilestone(
                        id = "ms_allleague_charter_${player.id}",
                        year = (currentYear - 1).coerceAtLeast(computedDraftYear),
                        type = MilestoneType.ALL_LEAGUE,
                        title = "All-League Charter Honoree",
                        detail = "Recognized among the premier stars entering $currentYear.",
                        teamName = franchiseName,
                        leagueName = leagueName
                    )
                )
            }
            base
        }

        return player.copy(
            draftYear = computedDraftYear,
            draftPick = computedDraftPick,
            seasonLogs = logs,
            milestones = milestones
        )
    }

    private fun buildHistoricalCharterLogs(
        playerId: String,
        rating: Int,
        position: String,
        age: Int,
        teamName: String,
        leagueName: String,
        sportType: SportType,
        currentYear: Int,
        draftYear: Int
    ): List<PlayerSeasonLogEntry> {
        val priorSeasons = (currentYear - draftYear).coerceIn(0, 4)
        if (priorSeasons <= 0) return emptyList()
        val rand = Random(playerId.hashCode())
        return (0 until priorSeasons).map { offset ->
            val yr = currentYear - priorSeasons + offset
            val gp = when (sportType) {
                SportType.BASKETBALL -> rand.nextInt(14, 17)
                SportType.FOOTBALL -> rand.nextInt(14, 17)
                SportType.SOCCER -> rand.nextInt(15, 18)
                SportType.BASEBALL -> rand.nextInt(18, 22)
                SportType.HOCKEY -> rand.nextInt(15, 18)
            }
            val seasonFactor = 0.86 + (offset * 0.06) + (rand.nextDouble() * 0.08)
            val basePpg = when (sportType) {
                SportType.BASKETBALL -> (rating - 64).coerceAtLeast(6) * 0.92 * seasonFactor
                SportType.FOOTBALL -> (rating - 70).coerceAtLeast(3) * 0.45 * seasonFactor
                SportType.SOCCER -> ((rating - 68).coerceAtLeast(2) * 0.055) * seasonFactor
                SportType.BASEBALL -> ((rating - 68).coerceAtLeast(3) * 0.085) * seasonFactor
                SportType.HOCKEY -> ((rating - 68).coerceAtLeast(2) * 0.075) * seasonFactor
            }
            val pts = (basePpg * gp).roundToInt().coerceAtLeast(if (sportType == SportType.SOCCER) 2 else 10)
            val reb = (gp * (if (position in listOf("C", "PF", "RB", "CB", "D", "EDGE")) 7.4 else 3.8) * seasonFactor).roundToInt()
            val ast = (gp * (if (position in listOf("PG", "CAM", "QB", "WNG")) 6.4 else 2.8) * seasonFactor).roundToInt()
            val def = (gp * (1.4 + (rating - 75).coerceAtLeast(0) * 0.12)).roundToInt()
            val awards = if (rating >= 90 && offset == priorSeasons - 1 && age >= 25) {
                listOf("All-League Selection")
            } else emptyList()

            PlayerSeasonLogEntry(
                year = yr,
                teamName = teamName,
                leagueName = leagueName,
                gamesPlayed = gp,
                stats = PlayerSeasonStatsSnapshot(
                    points = pts,
                    rebounds = reb,
                    assists = ast,
                    stealsBlocks = def,
                    bestGamePoints = ((pts.toDouble() / gp) * 1.65).roundToInt().coerceAtLeast(1)
                ),
                awards = awards,
                isRivalLeague = false
            )
        }
    }

    /**
     * Appends compact season-end logs { year, teamName, leagueName, gamesPlayed, stats, awards }
     * for both Parent League roster players and Rival League poached stars, and records
     * MVP / Finals MVP / Championship / All-League / Scoring Title milestones.
     */
    fun appendSeasonEndLogsAndMilestones(
        seasonYear: Int,
        sportType: SportType,
        leagueName: String,
        franchises: List<Franchise>,
        seasonStats: Map<String, PlayerSeasonStats>,
        awardsCeremony: YearlyAwardsCeremony?,
        champion: Franchise?,
        rivalLeague: RivalLeague?,
        existingCareers: Map<String, PlayerCareerProfile>
    ): Pair<List<Franchise>, Map<String, PlayerCareerProfile>> {
        val profiles = existingCareers.toMutableMap()
        val awardsByPlayerId = mutableMapOf<String, MutableList<String>>()
        val milestonesByPlayerId = mutableMapOf<String, MutableList<PlayerCareerMilestone>>()

        fun addAward(playerId: String, label: String, milestone: PlayerCareerMilestone?) {
            awardsByPlayerId.getOrPut(playerId) { mutableListOf() }.let { list ->
                if (label !in list) list.add(label)
            }
            if (milestone != null) {
                milestonesByPlayerId.getOrPut(playerId) { mutableListOf() }.add(milestone)
            }
        }

        val allRosterPlayersByName = franchises.flatMap { f -> f.roster.map { it to f } }
        val allRosterPlayersById = allRosterPlayersByName.associate { it.first.id to it }

        // Map ceremony awards to players
        awardsCeremony?.awards?.forEach { award ->
            val matched = seasonStats.values.find {
                it.playerName.equals(award.winnerName, ignoreCase = true) && it.franchiseId == award.franchiseId
            } ?: allRosterPlayersByName.find {
                it.first.name.equals(award.winnerName, ignoreCase = true) && it.second.id == award.franchiseId
            }?.let { (p, f) ->
                PlayerSeasonStats(
                    playerId = p.id,
                    playerName = p.name,
                    franchiseId = f.id,
                    franchiseName = f.teamFullName,
                    position = p.position,
                    seasonYear = seasonYear
                )
            }
            if (matched != null) {
                val msType = when (award.awardType) {
                    AnnualAwardType.LEAGUE_MVP -> MilestoneType.MVP
                    AnnualAwardType.FINALS_MVP -> MilestoneType.FINALS_MVP
                    AnnualAwardType.SCORING_CHAMPION -> MilestoneType.SCORING_CHAMPION
                    else -> MilestoneType.ALL_LEAGUE
                }
                addAward(
                    playerId = matched.playerId,
                    label = award.awardType.displayTitle,
                    milestone = PlayerCareerMilestone(
                        id = "ms_${award.awardType.name.lowercase()}_${seasonYear}_${matched.playerId}",
                        year = seasonYear,
                        type = msType,
                        title = "${seasonYear} ${award.awardType.displayTitle}",
                        detail = award.primaryStatLine,
                        teamName = award.franchiseName,
                        leagueName = leagueName
                    )
                )
            }
        }

        awardsCeremony?.allLeagueFirstTeam?.forEach { firstTeamPlayer ->
            addAward(
                playerId = firstTeamPlayer.playerId,
                label = "All-League First Team",
                milestone = PlayerCareerMilestone(
                    id = "ms_allleague_${seasonYear}_${firstTeamPlayer.playerId}",
                    year = seasonYear,
                    type = MilestoneType.ALL_LEAGUE,
                    title = "$seasonYear All-League First Team",
                    detail = "${firstTeamPlayer.ppg} PPG • ${firstTeamPlayer.rpg} RPG • ${firstTeamPlayer.apg} APG",
                    teamName = firstTeamPlayer.franchiseName,
                    leagueName = leagueName
                )
            )
        }

        if (champion != null) {
            champion.roster.forEach { champPlayer ->
                addAward(
                    playerId = champPlayer.id,
                    label = "League Champion",
                    milestone = PlayerCareerMilestone(
                        id = "ms_champ_${seasonYear}_${champPlayer.id}",
                        year = seasonYear,
                        type = MilestoneType.CHAMPIONSHIP,
                        title = "$seasonYear $leagueName Champion",
                        detail = "Won championship ring with ${champion.teamFullName}.",
                        teamName = champion.teamFullName,
                        leagueName = leagueName
                    )
                )
            }
        }

        // 1. Update every active franchise roster player
        val updatedFranchises = franchises.map { team ->
            val teamGamesFallback = (team.wins + team.losses).coerceAtLeast(14)
            val updatedRoster = team.roster.mapIndexed { idx, rawPlayer ->
                val p = populateRosterPlayerCareerFields(
                    player = rawPlayer,
                    franchiseName = team.teamFullName,
                    leagueName = leagueName,
                    sportType = sportType,
                    currentYear = seasonYear,
                    rosterIndex = idx,
                    existingProfile = profiles[rawPlayer.id]
                )
                val stat = seasonStats[p.id]
                val gp = stat?.totalAppearances ?: teamGamesFallback
                val snapshot = if (stat != null) {
                    PlayerSeasonStatsSnapshot(
                        points = stat.totalPoints,
                        rebounds = stat.totalRebounds,
                        assists = stat.totalAssists,
                        stealsBlocks = stat.totalStealsBlocks,
                        bestGamePoints = stat.bestGamePoints
                    )
                } else {
                    synthesizeFallbackSnapshot(p, gp, sportType, idx)
                }
                val awardsForSeason = awardsByPlayerId[p.id].orEmpty().distinct()
                val newEntry = PlayerSeasonLogEntry(
                    year = seasonYear,
                    teamName = team.teamFullName,
                    leagueName = leagueName,
                    gamesPlayed = gp,
                    stats = snapshot,
                    awards = awardsForSeason,
                    isRivalLeague = false
                )

                val existingProfile = profiles[p.id]
                val baseLogs = mergeSeasonLogs(existingProfile?.seasonLogs.orEmpty(), p.seasonLogs)
                val updatedLogs = upsertSeasonLog(baseLogs, newEntry)
                val addedMilestones = milestonesByPlayerId[p.id].orEmpty()
                val updatedMilestones = mergeMilestones(
                    mergeMilestones(existingProfile?.milestones.orEmpty(), p.milestones),
                    addedMilestones
                )

                val peak = maxOf(existingProfile?.peakOverall ?: p.overallRating, p.overallRating)
                profiles[p.id] = PlayerCareerProfile(
                    playerId = p.id,
                    playerName = p.name,
                    position = p.position,
                    archetype = p.archetype,
                    draftYear = p.draftYear,
                    draftPick = p.draftPick,
                    age = p.age,
                    currentOverall = p.overallRating,
                    peakOverall = peak,
                    currentTeamId = team.id,
                    currentTeamName = team.teamFullName,
                    currentLeagueName = leagueName,
                    isRetired = p.isRetired,
                    retiredYear = p.retiredYear,
                    isHallOfFamer = existingProfile?.isHallOfFamer ?: false,
                    hallOfFameInductionYear = existingProfile?.hallOfFameInductionYear,
                    inRivalLeague = false,
                    isGenerational = p.isGenerational || (existingProfile?.isGenerational == true),
                    mediaHype = maxOf(p.mediaHype, existingProfile?.mediaHype ?: 55),
                    seasonLogs = updatedLogs,
                    milestones = updatedMilestones
                )

                p.copy(
                    seasonLogs = updatedLogs,
                    milestones = updatedMilestones
                )
            }
            team.copy(roster = updatedRoster)
        }

        // 2. Append compact Rival League season logs for active rival-league poached players
        if (rivalLeague != null && rivalLeague.isActive && !rivalLeague.dualCircuitTruceActive) {
            val rivalRand = Random(seasonYear * 73 + rivalLeague.name.hashCode())
            val rivalTeamId = "rival_${rivalLeague.name.lowercase().replace(" ", "_")}"
            rivalLeague.poachedPlayers.forEachIndexed { idx, rp ->
                val existingProfile = profiles[rp.id]
                val draftYear = existingProfile?.draftYear ?: (seasonYear - (rp.age - 20).coerceIn(1, 14)).coerceAtLeast(2012)
                val draftPick = existingProfile?.draftPick ?: ((abs(rp.id.hashCode()) % 30) + 1)
                val gp = 16
                val rivalMult = 1.04 + ((rp.overallRating - 80).coerceAtLeast(0) * 0.015)
                val basePts = when (sportType) {
                    SportType.BASKETBALL -> ((rp.overallRating - 62).coerceAtLeast(10) * rivalMult * gp).roundToInt()
                    SportType.FOOTBALL -> ((rp.overallRating - 68).coerceAtLeast(5) * 0.55 * gp).roundToInt()
                    SportType.SOCCER -> ((rp.overallRating - 66).coerceAtLeast(4) * 0.08 * gp).roundToInt()
                    SportType.BASEBALL -> ((rp.overallRating - 66).coerceAtLeast(4) * 0.12 * gp).roundToInt()
                    SportType.HOCKEY -> ((rp.overallRating - 66).coerceAtLeast(4) * 0.11 * gp).roundToInt()
                }
                val rivalAwards = if (idx == 0 || rp.overallRating >= 86) listOf("${rivalLeague.name} All-Star") else emptyList()
                val rivalLog = PlayerSeasonLogEntry(
                    year = seasonYear,
                    teamName = "${rivalLeague.name} Select",
                    leagueName = rivalLeague.name,
                    gamesPlayed = gp,
                    stats = PlayerSeasonStatsSnapshot(
                        points = basePts,
                        rebounds = (gp * (if (rp.position in listOf("C", "PF", "RB", "D")) 8.2 else 4.6)).roundToInt(),
                        assists = (gp * (if (rp.position in listOf("PG", "CAM", "QB", "WNG")) 7.0 else 3.5)).roundToInt(),
                        stealsBlocks = (gp * 2.1).roundToInt(),
                        bestGamePoints = ((basePts.toDouble() / gp) * 1.6 + rivalRand.nextInt(1, 6)).roundToInt()
                    ),
                    awards = rivalAwards,
                    isRivalLeague = true
                )
                val baseProfile = existingProfile ?: PlayerCareerProfile(
                    playerId = rp.id,
                    playerName = rp.name,
                    position = rp.position,
                    archetype = rp.archetype,
                    draftYear = draftYear,
                    draftPick = draftPick,
                    age = rp.age,
                    currentOverall = rp.overallRating,
                    peakOverall = rp.overallRating,
                    currentTeamId = rivalTeamId,
                    currentTeamName = "${rivalLeague.name} Select",
                    currentLeagueName = rivalLeague.name,
                    inRivalLeague = true
                )
                val updatedLogs = upsertSeasonLog(baseProfile.seasonLogs, rivalLog)
                profiles[rp.id] = baseProfile.copy(
                    currentOverall = rp.overallRating,
                    peakOverall = maxOf(baseProfile.peakOverall, rp.overallRating),
                    currentTeamName = "${rivalLeague.name} Select",
                    currentLeagueName = rivalLeague.name,
                    inRivalLeague = true,
                    seasonLogs = updatedLogs
                )
            }
        }

        return updatedFranchises to profiles
    }

    /**
     * Runs full offseason player career progression:
     * 1) Ensures season-end logs & awards are persisted for finishedYear
     * 2) Runs age-progression (+2..+4 youth, 0 peak, -2..-4 decline) & age 34+ retirement checks
     * 3) Records RETIREMENT milestones & creates RetiredPlayer entries
     * 4) Logs DRAFTED milestones for newly drafted rookies
     * 5) Inducts eligible retired legends who have waited >= 3 seasons after retirement
     */
    fun runOffseasonRollover(
        finishedYear: Int,
        nextYear: Int,
        sportType: SportType,
        leagueName: String,
        franchises: List<Franchise>,
        seasonStats: Map<String, PlayerSeasonStats>,
        awardsCeremony: YearlyAwardsCeremony?,
        champion: Franchise?,
        rivalLeague: RivalLeague?,
        draftPicks: List<DraftPickRecord>,
        existingCareers: Map<String, PlayerCareerProfile>,
        existingHallOfFame: List<HallOfFameInductee>,
        countRivalLeagueSeasons: Boolean,
        random: Random = Random.Default
    ): OffseasonCareerRolloverResult {
        // 1. Season-end logs & major award/championship milestones
        val (loggedFranchises, loggedCareers) = appendSeasonEndLogsAndMilestones(
            seasonYear = finishedYear,
            sportType = sportType,
            leagueName = leagueName,
            franchises = franchises,
            seasonStats = seasonStats,
            awardsCeremony = awardsCeremony,
            champion = champion,
            rivalLeague = rivalLeague,
            existingCareers = existingCareers
        )

        val profiles = loggedCareers.toMutableMap()
        val retiredList = mutableListOf<RetiredPlayer>()
        val changes = mutableListOf<AgeProgressionChange>()
        val headlines = mutableListOf<String>()
        val expiringGenerationalRookieIds = mutableListOf<String>()

        // 2. Age progression & retirements across every franchise
        val progressedFranchises = loggedFranchises.map { team ->
            val survivingPlayers = mutableListOf<RosterPlayer>()
            var retiredOnTeam = 0
            team.roster.forEach { player ->
                val canRetireSafely = (team.roster.size - retiredOnTeam) > 6
                val (progressed, rawChange) = applyOffseasonAgeProgression(
                    player = player,
                    seasonYear = finishedYear,
                    random = random,
                    allowRetirement = canRetireSafely,
                    coachScheme = team.headCoach.effectiveScheme
                )
                if (progressed.isRetired) retiredOnTeam++
                if (!progressed.isRetired &&
                    player.isGenerational &&
                    player.isRookieContract &&
                    progressed.contractYearsRemaining == 0
                ) {
                    expiringGenerationalRookieIds.add(player.id)
                }
                val change = rawChange.copy(franchiseName = team.teamFullName)
                changes.add(change)

                val currentProfile = profiles[player.id]
                val peak = maxOf(currentProfile?.peakOverall ?: player.overallRating, progressed.overallRating)

                if (progressed.isRetired) {
                    val retireMilestone = PlayerCareerMilestone(
                        id = "ms_retire_${player.id}_$finishedYear",
                        year = finishedYear,
                        type = MilestoneType.RETIREMENT,
                        title = "Retired at Age ${player.age} ($finishedYear)",
                        detail = "Concluded career with ${team.teamFullName} (${progressed.overallRating} final OVR, $peak peak OVR).",
                        teamName = team.teamFullName,
                        leagueName = leagueName
                    )
                    val mergedMilestones = mergeMilestones(
                        currentProfile?.milestones ?: progressed.milestones,
                        listOf(retireMilestone)
                    )
                    val updatedProfile = (currentProfile ?: PlayerCareerProfile(
                        playerId = player.id,
                        playerName = player.name,
                        position = player.position,
                        archetype = player.archetype,
                        draftYear = player.draftYear,
                        draftPick = player.draftPick,
                        age = player.age,
                        currentOverall = progressed.overallRating,
                        peakOverall = peak,
                        currentTeamId = team.id,
                        currentTeamName = team.teamFullName,
                        currentLeagueName = leagueName,
                        seasonLogs = progressed.seasonLogs
                    )).copy(
                        age = player.age,
                        currentOverall = progressed.overallRating,
                        peakOverall = peak,
                        isRetired = true,
                        retiredYear = finishedYear,
                        milestones = mergedMilestones
                    )
                    profiles[player.id] = updatedProfile

                    val totals = updatedProfile.careerTotals(countRivalLeagueSeasons)
                    val legacyTier = when {
                        totals.championships >= 2 || peak >= 90 || totals.mvpCount >= 1 -> "Hall of Fame First Ballot"
                        peak >= 85 || totals.seasonsPlayed >= 6 -> "Ring of Honor Legend"
                        else -> "Franchise Veteran"
                    }
                    retiredList.add(
                        RetiredPlayer(
                            id = player.id,
                            name = player.name,
                            position = player.position,
                            teamId = team.id,
                            teamName = team.teamFullName,
                            age = player.age,
                            yearsActive = totals.seasonsPlayed.coerceAtLeast(1),
                            peakRating = peak,
                            finalRating = progressed.overallRating,
                            championships = totals.championships,
                            legacyTier = legacyTier,
                            teamRatingPenalty = if (player.overallRating >= 84) 3 else 1,
                            capFreedMillions = player.salaryMillions
                        )
                    )
                    headlines.add("RETIREMENT WATCH: ${player.name} (${team.teamFullName}, Age ${player.age}) announces retirement after $finishedYear campaign.")
                } else {
                    val existing = currentProfile
                    val surgeMilestones = if (progressed.isGenerational && progressed.overallRating >= 96 && player.overallRating < 96) {
                        listOf(
                            PlayerCareerMilestone(
                                id = "ms_gen_96_${player.id}_$finishedYear",
                                year = finishedYear,
                                type = MilestoneType.ALL_LEAGUE,
                                title = "Generational Icon Reaches ${progressed.overallRating} OVR",
                                detail = "${player.name} (${player.archetype}) surged to superstar 96+ status by age ${progressed.age}.",
                                teamName = team.teamFullName,
                                leagueName = leagueName
                            )
                        )
                    } else emptyList()
                    val mergedSurgedMilestones = mergeMilestones(
                        existing?.milestones ?: progressed.milestones,
                        surgeMilestones
                    )
                    profiles[player.id] = (existing ?: PlayerCareerProfile(
                        playerId = player.id,
                        playerName = player.name,
                        position = player.position,
                        archetype = player.archetype,
                        draftYear = progressed.draftYear,
                        draftPick = progressed.draftPick,
                        age = progressed.age,
                        currentOverall = progressed.overallRating,
                        peakOverall = peak,
                        currentTeamId = team.id,
                        currentTeamName = team.teamFullName,
                        currentLeagueName = leagueName,
                        isGenerational = progressed.isGenerational,
                        mediaHype = progressed.mediaHype,
                        seasonLogs = progressed.seasonLogs,
                        milestones = mergedSurgedMilestones
                    )).copy(
                        age = progressed.age,
                        currentOverall = progressed.overallRating,
                        peakOverall = peak,
                        currentTeamId = team.id,
                        currentTeamName = team.teamFullName,
                        isGenerational = progressed.isGenerational || (existing?.isGenerational == true),
                        mediaHype = maxOf(progressed.mediaHype, existing?.mediaHype ?: 55),
                        milestones = mergedSurgedMilestones
                    )
                    survivingPlayers.add(progressed.copy(milestones = mergedSurgedMilestones))
                }
            }

            // Re-index depth order after retirements & refresh team roster rating
            val reindexed = survivingPlayers.mapIndexed { idx, rp ->
                rp.copy(depthOrder = idx, isStarter = idx < 5)
            }
            val avgTop = reindexed.sortedByDescending { it.overallRating }.take(5).map { it.overallRating }.average()
            val refreshedTeamRating = if (avgTop.isNaN()) team.rosterRating else avgTop.roundToInt().coerceIn(68, 96)
            team.copy(
                roster = reindexed,
                rosterRating = refreshedTeamRating,
                annualPayrollMillions = reindexed.sumOf { it.salaryMillions }
            )
        }

        // Age rival-league & free-agent profiles as well
        profiles.keys.toList().forEach { key ->
            val prof = profiles[key] ?: return@forEach
            val onRoster = progressedFranchises.any { t -> t.roster.any { it.id == key } }
            if (!onRoster && !prof.isRetired) {
                val delta = when {
                    prof.age in 19..23 -> random.nextInt(2, 5)
                    prof.age in 24..29 -> 0
                    prof.age >= 30 -> -random.nextInt(2, 5)
                    else -> 0
                }
                val newOvr = (prof.currentOverall + delta).coerceIn(58, 99)
                val shouldRetire = prof.age >= 35 && random.nextDouble() < retirementProbabilityForAge(prof.age)
                if (shouldRetire) {
                    val retireMs = PlayerCareerMilestone(
                        id = "ms_retire_${prof.playerId}_$finishedYear",
                        year = finishedYear,
                        type = MilestoneType.RETIREMENT,
                        title = "Retired at Age ${prof.age} ($finishedYear)",
                        detail = "Retired while competing in ${prof.currentLeagueName}.",
                        teamName = prof.currentTeamName,
                        leagueName = prof.currentLeagueName
                    )
                    profiles[key] = prof.copy(
                        currentOverall = newOvr,
                        peakOverall = maxOf(prof.peakOverall, newOvr),
                        isRetired = true,
                        retiredYear = finishedYear,
                        milestones = mergeMilestones(prof.milestones, listOf(retireMs))
                    )
                } else {
                    profiles[key] = prof.copy(
                        age = prof.age + 1,
                        currentOverall = newOvr,
                        peakOverall = maxOf(prof.peakOverall, newOvr)
                    )
                }
            }
        }

        // 3. Register drafted rookies into playerCareers
        draftPicks.forEach { pick ->
            val rp = pick.draftedPlayer ?: return@forEach
            val draftMs = PlayerCareerMilestone(
                id = "ms_draft_${rp.id}",
                year = pick.draftedPlayer.draftYear,
                type = MilestoneType.DRAFTED,
                title = "Drafted #${pick.pickNumber} Overall (${pick.draftedPlayer.draftYear})",
                detail = "Selected in Round ${pick.round} (#${pick.pickNumber}) by ${pick.franchiseName} out of ${pick.origin}.",
                teamName = pick.franchiseName,
                leagueName = leagueName
            )
            profiles[rp.id] = PlayerCareerProfile(
                playerId = rp.id,
                playerName = rp.name,
                position = rp.position,
                archetype = rp.archetype,
                draftYear = rp.draftYear,
                draftPick = pick.pickNumber,
                age = rp.age,
                currentOverall = rp.overallRating,
                peakOverall = rp.overallRating,
                currentTeamId = pick.franchiseId,
                currentTeamName = pick.franchiseName,
                currentLeagueName = leagueName,
                isGenerational = rp.isGenerational,
                mediaHype = rp.mediaHype,
                seasonLogs = rp.seasonLogs,
                milestones = mergeMilestones(rp.milestones, listOf(draftMs))
            )
        }

        // 4. Evaluate 3-season post-retirement Hall of Fame inductions for the new league year
        val (hofNewInductees, hofUpdatedCareers) = evaluateThreeYearHallOfFameInductions(
            profiles = profiles,
            currentYear = nextYear,
            countRivalLeagueSeasons = countRivalLeagueSeasons,
            existingHallOfFame = existingHallOfFame,
            sportType = sportType
        )
        if (hofNewInductees.isNotEmpty()) {
            headlines.add("HALL OF FAME CLASS OF $nextYear: ${hofNewInductees.joinToString(", ") { it.name }} inducted 3+ seasons after retirement!")
        }

        return OffseasonCareerRolloverResult(
            updatedFranchises = progressedFranchises,
            updatedCareers = hofUpdatedCareers,
            retiredPlayers = retiredList,
            newHallOfFameInductees = hofNewInductees,
            progressionChanges = changes,
            headlines = headlines,
            expiringGenerationalRookieIds = expiringGenerationalRookieIds
        )
    }

    fun calculateHofScore(profile: PlayerCareerProfile, countRivalLeagueSeasons: Boolean): Double {
        val totals = profile.careerTotals(countRivalLeagueSeasons)
        val peakBonus = (profile.peakOverall - 78).coerceAtLeast(0) * 3.5
        val pointsWeight = totals.totalPoints / 60.0
        val gamesBonus = totals.gamesPlayed * 0.15
        val ringBonus = totals.championships * 18.0
        val mvpBonus = totals.mvpCount * 24.0
        val honorBonus = totals.awardsCount * 6.0
        return ((peakBonus + pointsWeight + gamesBonus + ringBonus + mvpBonus + honorBonus) * 10.0).roundToInt() / 10.0
    }

    fun isHofWorthy(profile: PlayerCareerProfile, countRivalLeagueSeasons: Boolean): Boolean {
        val totals = profile.careerTotals(countRivalLeagueSeasons)
        if (totals.gamesPlayed < 20 && profile.peakOverall < 86) return false
        val score = calculateHofScore(profile, countRivalLeagueSeasons)
        return score >= 52.0 ||
            totals.championships >= 2 ||
            totals.mvpCount >= 1 ||
            (profile.peakOverall >= 88 && totals.seasonsPlayed >= 3)
    }

    /**
     * Inducts retired legends who have been retired at least 3 seasons (`currentYear - retiredYear >= 3`)
     * and meet Hall of Fame criteria under the Commissioner's Rival League seasons ruling.
     */
    fun evaluateThreeYearHallOfFameInductions(
        profiles: Map<String, PlayerCareerProfile>,
        currentYear: Int,
        countRivalLeagueSeasons: Boolean,
        existingHallOfFame: List<HallOfFameInductee>,
        sportType: SportType
    ): Pair<List<HallOfFameInductee>, Map<String, PlayerCareerProfile>> {
        val existingIds = existingHallOfFame.map { it.playerId }.toSet()
        val updated = profiles.toMutableMap()
        val newlyInducted = mutableListOf<HallOfFameInductee>()

        profiles.values
            .filter {
                it.isRetired &&
                    !it.isHallOfFamer &&
                    it.retiredYear != null &&
                    (currentYear - it.retiredYear) >= HOF_WAITING_YEARS &&
                    it.playerId !in existingIds
            }
            .sortedByDescending { calculateHofScore(it, countRivalLeagueSeasons) }
            .forEach { candidate ->
                if (isHofWorthy(candidate, countRivalLeagueSeasons)) {
                    val totals = candidate.careerTotals(countRivalLeagueSeasons)
                    val rivalNote = if (countRivalLeagueSeasons && totals.rivalSeasonsIncluded > 0) {
                        " (incl. ${totals.rivalSeasonsIncluded} Rival League season(s))"
                    } else ""
                    val legacyTier = when {
                        totals.mvpCount >= 1 || totals.championships >= 2 || candidate.peakOverall >= 92 ->
                            "Unanimous 3-Year Ballot Immortal"
                        else -> "Apex Hall of Fame Legend"
                    }
                    val inductee = HallOfFameInductee(
                        id = "hof_${currentYear}_${candidate.playerId}",
                        playerId = candidate.playerId,
                        name = candidate.playerName,
                        inductionYear = currentYear,
                        position = candidate.position,
                        primaryFranchiseId = candidate.currentTeamId.ifBlank { "team_ny" },
                        primaryFranchiseName = candidate.currentTeamName,
                        careerPoints = totals.totalPoints,
                        careerRebounds = totals.totalRebounds,
                        careerAssists = totals.totalAssists,
                        gamesPlayed = totals.gamesPlayed,
                        championships = totals.championships,
                        weeklyHonors = totals.awardsCount,
                        peakRating = candidate.peakOverall,
                        legacyTier = legacyTier,
                        bio = "${candidate.draftPedigreeLabel} • ${totals.seasonsPlayed} seasons$rivalNote, ${totals.totalPoints} career PTS, ${totals.championships}x Champion.",
                        inductionQuote = "Three seasons after stepping away from ${sportType.displayName}, the legacy stands eternal."
                    )
                    newlyInducted.add(inductee)

                    val hofMs = PlayerCareerMilestone(
                        id = "ms_hof_${candidate.playerId}_$currentYear",
                        year = currentYear,
                        type = MilestoneType.HALL_OF_FAME,
                        title = "Inducted into Hall of Fame ($currentYear)",
                        detail = "Enshrined ${currentYear - (candidate.retiredYear ?: currentYear)} seasons post-retirement$rivalNote.",
                        teamName = candidate.currentTeamName,
                        leagueName = candidate.currentLeagueName
                    )
                    updated[candidate.playerId] = candidate.copy(
                        isHallOfFamer = true,
                        hallOfFameInductionYear = currentYear,
                        milestones = mergeMilestones(candidate.milestones, listOf(hofMs))
                    )
                }
            }

        return newlyInducted to updated
    }

    fun buildHofWaitingRoom(
        profiles: Map<String, PlayerCareerProfile>,
        currentYear: Int,
        countRivalLeagueSeasons: Boolean
    ): List<HofWaitingCandidate> {
        return profiles.values
            .filter { it.isRetired && !it.isHallOfFamer && it.retiredYear != null }
            .map { prof ->
                val retYear = prof.retiredYear ?: currentYear
                val waiting = (currentYear - retYear).coerceAtLeast(0)
                val remaining = (HOF_WAITING_YEARS - waiting).coerceAtLeast(0)
                val totals = prof.careerTotals(countRivalLeagueSeasons)
                HofWaitingCandidate(
                    playerId = prof.playerId,
                    playerName = prof.playerName,
                    position = prof.position,
                    primaryTeamName = prof.currentTeamName,
                    retiredYear = retYear,
                    eligibleYear = retYear + HOF_WAITING_YEARS,
                    yearsWaiting = waiting,
                    yearsRemaining = remaining,
                    hofScore = calculateHofScore(prof, countRivalLeagueSeasons),
                    qualifiesUnderCurrentRuling = isHofWorthy(prof, countRivalLeagueSeasons),
                    totals = totals,
                    peakOverall = prof.peakOverall
                )
            }
            .sortedWith(
                compareBy<HofWaitingCandidate> { it.yearsRemaining }
                    .thenByDescending { it.hofScore }
            )
    }

    fun buildAllTimeCareerLeaders(
        profiles: Map<String, PlayerCareerProfile>,
        countRivalLeagueSeasons: Boolean,
        limit: Int = 30
    ): List<AllTimeCareerLeaderRow> {
        return profiles.values
            .mapNotNull { prof ->
                val totals = prof.careerTotals(countRivalLeagueSeasons)
                if (totals.gamesPlayed <= 0 && prof.seasonLogs.isEmpty()) return@mapNotNull null
                val statusBadge = when {
                    prof.isHallOfFamer -> "HOF '${(prof.hallOfFameInductionYear ?: 2026) % 100}"
                    prof.isRetired -> "RETIRED"
                    prof.inRivalLeague -> "RIVAL LG"
                    else -> "ACTIVE"
                }
                AllTimeCareerLeaderRow(
                    rank = 0,
                    playerId = prof.playerId,
                    playerName = prof.playerName,
                    position = prof.position,
                    teamName = prof.currentTeamName,
                    statusBadge = statusBadge,
                    seasonsPlayed = totals.seasonsPlayed,
                    gamesPlayed = totals.gamesPlayed,
                    totalPoints = totals.totalPoints,
                    totalRebounds = totals.totalRebounds,
                    totalAssists = totals.totalAssists,
                    championships = totals.championships,
                    mvpCount = totals.mvpCount,
                    ppg = totals.ppg,
                    hasRivalSeasons = prof.seasonLogs.any { it.isRivalLeague },
                    rivalSeasonsCounted = countRivalLeagueSeasons
                )
            }
            .sortedWith(
                compareByDescending<AllTimeCareerLeaderRow> { it.totalPoints }
                    .thenByDescending { it.championships }
                    .thenByDescending { it.ppg }
            )
            .take(limit)
            .mapIndexed { idx, row -> row.copy(rank = idx + 1) }
    }

    fun logMilestone(
        careers: Map<String, PlayerCareerProfile>,
        franchises: List<Franchise>,
        playerId: String,
        playerName: String = "",
        milestone: PlayerCareerMilestone,
        markInRivalLeague: Boolean = false
    ): Pair<List<Franchise>, Map<String, PlayerCareerProfile>> {
        val updatedCareers = careers.toMutableMap()
        val rosterPlayer = franchises.asSequence().flatMap { f -> f.roster.map { it to f } }
            .firstOrNull { (p, _) -> p.id == playerId || (playerName.isNotBlank() && p.name.equals(playerName, ignoreCase = true)) }

        val targetId = rosterPlayer?.first?.id ?: playerId
        val existingProfile = updatedCareers[targetId]
        if (existingProfile != null) {
            updatedCareers[targetId] = existingProfile.copy(
                inRivalLeague = existingProfile.inRivalLeague || markInRivalLeague,
                currentLeagueName = if (markInRivalLeague && milestone.leagueName.isNotBlank()) milestone.leagueName else existingProfile.currentLeagueName,
                currentTeamName = if (markInRivalLeague && milestone.teamName.isNotBlank()) milestone.teamName else existingProfile.currentTeamName,
                milestones = mergeMilestones(existingProfile.milestones, listOf(milestone))
            )
        } else if (playerName.isNotBlank()) {
            updatedCareers[targetId] = PlayerCareerProfile(
                playerId = targetId,
                playerName = playerName,
                position = rosterPlayer?.first?.position ?: "G",
                archetype = rosterPlayer?.first?.archetype ?: "Star",
                draftYear = rosterPlayer?.first?.draftYear ?: milestone.year,
                draftPick = rosterPlayer?.first?.draftPick ?: 1,
                age = rosterPlayer?.first?.age ?: 24,
                currentOverall = rosterPlayer?.first?.overallRating ?: 80,
                peakOverall = rosterPlayer?.first?.overallRating ?: 80,
                currentTeamId = rosterPlayer?.second?.id ?: "",
                currentTeamName = milestone.teamName.ifBlank { rosterPlayer?.second?.teamFullName ?: "League" },
                currentLeagueName = milestone.leagueName,
                inRivalLeague = markInRivalLeague,
                milestones = listOf(milestone)
            )
        }

        val updatedFranchises = if (rosterPlayer != null) {
            franchises.map { team ->
                if (team.id != rosterPlayer.second.id) team
                else team.copy(
                    roster = team.roster.map { p ->
                        if (p.id != targetId) p
                        else p.copy(milestones = mergeMilestones(p.milestones, listOf(milestone)))
                    }
                )
            }
        } else franchises

        return updatedFranchises to updatedCareers
    }

    fun syncSuspensionMilestones(
        beforeFranchises: List<Franchise>,
        afterFranchises: List<Franchise>,
        careers: Map<String, PlayerCareerProfile>,
        seasonYear: Int,
        week: Int,
        leagueName: String,
        reasonPrefix: String = "League Disciplinary Suspension"
    ): Pair<List<Franchise>, Map<String, PlayerCareerProfile>> {
        val beforeById = beforeFranchises.flatMap { it.roster }.associateBy { it.id }
        var curFranchises = afterFranchises
        var curCareers = careers

        afterFranchises.forEach { team ->
            team.roster.forEach { player ->
                val prevSusp = beforeById[player.id]?.suspendedGamesRemaining ?: 0
                if (player.suspendedGamesRemaining > prevSusp && player.suspendedGamesRemaining > 0) {
                    val ms = PlayerCareerMilestone(
                        id = "ms_susp_${player.id}_${seasonYear}_w${week}_${player.suspendedGamesRemaining}",
                        year = seasonYear,
                        week = week,
                        type = MilestoneType.SUSPENSION,
                        title = "${player.suspendedGamesRemaining}-Game Suspension (W$week, $seasonYear)",
                        detail = "$reasonPrefix: ${player.suspendedGamesRemaining} games suspended while with ${team.teamFullName}.",
                        teamName = team.teamFullName,
                        leagueName = leagueName
                    )
                    val (nextFranchises, nextCareers) = logMilestone(
                        careers = curCareers,
                        franchises = curFranchises,
                        playerId = player.id,
                        playerName = player.name,
                        milestone = ms
                    )
                    curFranchises = nextFranchises
                    curCareers = nextCareers
                }
            }
        }
        return curFranchises to curCareers
    }

    fun syncRecordBreakingMilestones(
        beforeBook: LeagueRecordBook,
        afterBook: LeagueRecordBook,
        weekStats: List<PlayerGameStatLine>,
        seasonStats: Map<String, PlayerSeasonStats>,
        franchises: List<Franchise>,
        careers: Map<String, PlayerCareerProfile>,
        seasonYear: Int,
        week: Int,
        leagueName: String
    ): Pair<List<Franchise>, Map<String, PlayerCareerProfile>> {
        var curFranchises = franchises
        var curCareers = careers

        val beforeGame = beforeBook.playerGameRecords.associateBy { it.id }
        afterBook.playerGameRecords.forEach { rec ->
            val prev = beforeGame[rec.id]
            if (rec.isActiveEraRecord && (prev == null || prev.numericValue != rec.numericValue || prev.holderName != rec.holderName)) {
                val stat = weekStats.find { it.playerName.equals(rec.holderName, ignoreCase = true) }
                if (stat != null) {
                    val ms = PlayerCareerMilestone(
                        id = "ms_rec_${rec.id}_${seasonYear}_w${week}_${stat.playerId}",
                        year = seasonYear,
                        week = week,
                        type = MilestoneType.RECORD_BREAKING_GAME,
                        title = "Broke ${rec.recordTitle}: ${rec.valueDisplay}",
                        detail = "Set all-time single-game mark (${rec.valueDisplay}) for ${stat.franchiseName} vs ${stat.opponentName}.",
                        teamName = stat.franchiseName,
                        leagueName = leagueName
                    )
                    val (f, c) = logMilestone(curCareers, curFranchises, stat.playerId, stat.playerName, ms)
                    curFranchises = f
                    curCareers = c
                }
            }
        }

        val beforeSeason = beforeBook.playerSeasonRecords.associateBy { it.id }
        afterBook.playerSeasonRecords.forEach { rec ->
            val prev = beforeSeason[rec.id]
            if (rec.isActiveEraRecord && (prev == null || prev.holderName != rec.holderName || (prev.numericValue != rec.numericValue && !prev.isActiveEraRecord))) {
                val stat = seasonStats.values.find { it.playerName.equals(rec.holderName, ignoreCase = true) }
                if (stat != null) {
                    val ms = PlayerCareerMilestone(
                        id = "ms_rec_${rec.id}_${seasonYear}_${stat.playerId}",
                        year = seasonYear,
                        week = week,
                        type = MilestoneType.RECORD_BREAKING_GAME,
                        title = "New ${rec.recordTitle}: ${rec.valueDisplay}",
                        detail = "Surpassed league single-season benchmark (${rec.valueDisplay}) with ${stat.franchiseName}.",
                        teamName = stat.franchiseName,
                        leagueName = leagueName
                    )
                    val (f, c) = logMilestone(curCareers, curFranchises, stat.playerId, stat.playerName, ms)
                    curFranchises = f
                    curCareers = c
                }
            }
        }

        return curFranchises to curCareers
    }

    fun resolveProfileForLookup(
        playerId: String?,
        playerName: String?,
        careers: Map<String, PlayerCareerProfile>,
        franchises: List<Franchise>,
        hallOfFame: List<HallOfFameInductee>,
        sportType: SportType,
        currentYear: Int
    ): PlayerCareerProfile? {
        if (!playerId.isNullOrBlank()) {
            careers[playerId]?.let { return it }
        }
        if (!playerName.isNullOrBlank()) {
            careers.values.find { it.playerName.equals(playerName, ignoreCase = true) }?.let { return it }
        }
        // Fallback: synthesize from active roster or HoF list
        val rosterMatch = franchises.asSequence().flatMap { f -> f.roster.map { it to f } }
            .firstOrNull { (p, _) ->
                (!playerId.isNullOrBlank() && p.id == playerId) ||
                    (!playerName.isNullOrBlank() && p.name.equals(playerName, ignoreCase = true))
            }
        if (rosterMatch != null) {
            val (p, f) = rosterMatch
            val seeded = populateRosterPlayerCareerFields(
                player = p,
                franchiseName = f.teamFullName,
                leagueName = "Apex Premier League",
                sportType = sportType,
                currentYear = currentYear,
                rosterIndex = p.depthOrder,
                existingProfile = null
            )
            return PlayerCareerProfile(
                playerId = seeded.id,
                playerName = seeded.name,
                position = seeded.position,
                archetype = seeded.archetype,
                draftYear = seeded.draftYear,
                draftPick = seeded.draftPick,
                age = seeded.age,
                currentOverall = seeded.overallRating,
                peakOverall = seeded.overallRating,
                currentTeamId = f.id,
                currentTeamName = f.teamFullName,
                isRetired = seeded.isRetired,
                retiredYear = seeded.retiredYear,
                isGenerational = seeded.isGenerational,
                mediaHype = seeded.mediaHype,
                seasonLogs = seeded.seasonLogs,
                milestones = seeded.milestones
            )
        }
        val hofMatch = hallOfFame.firstOrNull {
            (!playerId.isNullOrBlank() && (it.playerId == playerId || it.id == playerId)) ||
                (!playerName.isNullOrBlank() && it.name.equals(playerName, ignoreCase = true))
        }
        if (hofMatch != null) {
            val (_, seededMap) = seedInitialCareerProfiles(
                franchises = emptyList(),
                sportType = sportType,
                currentYear = currentYear,
                inauguralHof = listOf(hofMatch)
            )
            return seededMap.values.firstOrNull()
        }
        return null
    }

    fun findMentionedPlayersInText(
        text: String,
        careers: Map<String, PlayerCareerProfile>,
        franchises: List<Franchise>
    ): List<PlayerReferenceLink> {
        if (text.isBlank()) return emptyList()
        val seenIds = mutableSetOf<String>()
        val candidates = mutableListOf<PlayerReferenceLink>()
        franchises.forEach { team ->
            team.roster.forEach { p ->
                if (seenIds.add(p.id)) {
                    candidates.add(PlayerReferenceLink(p.id, p.name, team.teamFullName))
                }
            }
        }
        careers.values.forEach { prof ->
            if (seenIds.add(prof.playerId)) {
                candidates.add(PlayerReferenceLink(prof.playerId, prof.playerName, prof.currentTeamName))
            }
        }
        return candidates
            .filter { ref -> ref.playerName.length >= 4 && text.contains(ref.playerName, ignoreCase = true) }
            .distinctBy { it.playerName.lowercase() }
            .take(4)
    }

    private fun synthesizeFallbackSnapshot(
        player: RosterPlayer,
        gamesPlayed: Int,
        sportType: SportType,
        idx: Int
    ): PlayerSeasonStatsSnapshot {
        val basePpg = when (sportType) {
            SportType.BASKETBALL -> (player.overallRating - 62).coerceAtLeast(8).toDouble() + if (idx == 0) 3.5 else 0.0
            SportType.FOOTBALL -> ((player.overallRating - 70).coerceAtLeast(4) * 0.65)
            SportType.SOCCER -> ((player.overallRating - 70).coerceAtLeast(3) * 0.07)
            SportType.BASEBALL -> ((player.overallRating - 68).coerceAtLeast(3) * 0.085)
            SportType.HOCKEY -> ((player.overallRating - 70).coerceAtLeast(3) * 0.09)
        }
        val pts = (basePpg * gamesPlayed).roundToInt()
        val reb = (gamesPlayed * (if (player.position in listOf("C", "PF", "RB", "CB", "D")) 8.4 else 4.2)).roundToInt()
        val ast = (gamesPlayed * (if (player.position in listOf("PG", "CAM", "QB", "WNG")) 6.8 else 3.0)).roundToInt()
        val def = (gamesPlayed * (1.6 + (player.overallRating - 75).coerceAtLeast(0) * 0.14)).roundToInt()
        return PlayerSeasonStatsSnapshot(
            points = pts,
            rebounds = reb,
            assists = ast,
            stealsBlocks = def,
            bestGamePoints = (basePpg * 1.55).roundToInt().coerceAtLeast(1)
        )
    }

    private fun upsertSeasonLog(
        existing: List<PlayerSeasonLogEntry>,
        entry: PlayerSeasonLogEntry
    ): List<PlayerSeasonLogEntry> {
        val filtered = existing.filterNot {
            it.year == entry.year && it.leagueName.equals(entry.leagueName, ignoreCase = true)
        }
        return (filtered + entry).sortedBy { it.year }
    }

    private fun mergeSeasonLogs(
        primary: List<PlayerSeasonLogEntry>,
        secondary: List<PlayerSeasonLogEntry>
    ): List<PlayerSeasonLogEntry> {
        val byKey = linkedMapOf<Pair<Int, String>, PlayerSeasonLogEntry>()
        secondary.forEach { byKey[it.year to it.leagueName.lowercase()] = it }
        primary.forEach { byKey[it.year to it.leagueName.lowercase()] = it }
        return byKey.values.sortedBy { it.year }
    }

    private fun mergeMilestones(
        primary: List<PlayerCareerMilestone>,
        secondary: List<PlayerCareerMilestone>
    ): List<PlayerCareerMilestone> {
        val byId = linkedMapOf<String, PlayerCareerMilestone>()
        primary.forEach { byId[it.id] = it }
        secondary.forEach { if (!byId.containsKey(it.id)) byId[it.id] = it }
        return byId.values.sortedWith(
            compareBy<PlayerCareerMilestone> { it.year }.thenBy { it.week ?: 0 }
        )
    }
}
