package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.abs

@Immutable
data class ChampionshipTrophyRecord(
    val id: String,
    val seasonYear: Int,
    val sportType: SportType,
    val championFranchiseId: String,
    val championTeamName: String,
    val runnerUpFranchiseId: String,
    val runnerUpTeamName: String,
    val teamColorHex: Long,
    val secondaryColorHex: Long,
    val regularSeasonRecord: String,
    val seriesSummary: String,
    val finalsMvpPlayerId: String? = null,
    val finalsMvpName: String,
    val finalsMvpStatsSummary: String,
    val headline: String,
    val valuationMillions: Long
)

@Immutable
data class DynastyStreakRecord(
    val id: String,
    val franchiseId: String,
    val franchiseName: String,
    val teamColorHex: Long,
    val secondaryColorHex: Long,
    val startYear: Int,
    val endYear: Int,
    val titlesCount: Int,
    val consecutiveCount: Int,
    val isActiveDynasty: Boolean,
    val streakTierLabel: String,
    val signatureCorePlayers: List<String>,
    val summary: String
)

enum class CommissionerAwardCategory(
    val label: String,
    val badgeColorHex: Long
) {
    EXECUTIVE_GRADE("Executive Review", 0xFF10B981),
    LEGACY_MILESTONE("Legacy Milestone", 0xFFF59E0B),
    SEASON_HONOR("Season Honor", 0xFF06B6D4),
    HALL_OF_FAME("Hall of Fame", 0xFF8B5CF6)
}

@Immutable
data class CommissionerAwardRecord(
    val id: String,
    val seasonYear: Int,
    val category: CommissionerAwardCategory,
    val awardType: String,
    val title: String,
    val recipientName: String,
    val teamOrContext: String,
    val detailSummary: String,
    val gradeOrValue: String,
    val isLegacyMilestone: Boolean = false
)

@Immutable
data class RetiredJerseyRecord(
    val id: String,
    val jerseyNumber: Int,
    val playerId: String,
    val playerName: String,
    val position: String,
    val peakOverall: Int,
    val franchiseId: String,
    val franchiseName: String,
    val teamColorHex: Long,
    val secondaryColorHex: Long,
    val retiredYear: Int,
    val championshipsWon: Int,
    val seasonsPlayed: Int,
    val accoladeSummary: String,
    val ceremonyHeadline: String,
    val isHallOfFamer: Boolean,
    val isAutoRetired: Boolean
)

@Immutable
data class RafterEligibilityCandidate(
    val playerId: String,
    val playerName: String,
    val position: String,
    val peakOverall: Int,
    val preferredJerseyNumber: Int,
    val franchiseId: String,
    val franchiseName: String,
    val championshipsWon: Int,
    val seasonsPlayed: Int,
    val isRetired: Boolean,
    val isHallOfFamer: Boolean,
    val accoladeLabel: String
)

data class AutoJerseyRetirementOutcome(
    val newlyRetiredJerseys: List<RetiredJerseyRecord>,
    val allRetiredJerseys: List<RetiredJerseyRecord>,
    val headlines: List<String>
)

object TrophyCabinetEngine {

    private val preferredPools = listOf(
        1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13, 14, 15, 17, 18, 20,
        21, 22, 23, 24, 25, 27, 28, 30, 31, 32, 33, 34, 35, 40, 42,
        44, 45, 50, 52, 55, 77, 88, 99, 6, 16, 19, 26, 29, 36, 37, 38,
        39, 41, 43, 46, 47, 48, 49, 51, 53, 54, 56, 57, 58, 59, 60, 61,
        62, 63, 64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 78,
        79, 80, 81, 82, 83, 84, 85, 86, 87, 89, 90, 91, 92, 93, 94, 95,
        96, 97, 98
    )

    fun resolvePreferredJerseyNumber(
        playerId: String,
        position: String,
        takenNumbers: Set<Int>
    ): Int {
        val posBoost = when (position.uppercase()) {
            "PG", "QB", "G" -> 1
            "SG", "WR", "F", "C", "RF" -> 11
            "SF", "RB", "M", "LW", "OF" -> 21
            "PF", "TE", "D", "RW", "1B", "3B" -> 31
            else -> 40
        }
        val seed = abs((playerId.hashCode() * 31) + posBoost)
        val poolSize = preferredPools.size
        for (offset in 0 until poolSize) {
            val candidate = preferredPools[(seed + offset) % poolSize]
            if (candidate !in takenNumbers) {
                return candidate
            }
        }
        for (n in 1..99) {
            if (n !in takenNumbers) return n
        }
        return ((seed % 99) + 1)
    }

    fun assignMissingJerseyNumbers(
        franchises: List<Franchise>,
        retiredJerseys: List<RetiredJerseyRecord> = emptyList()
    ): List<Franchise> {
        val retiredByFranchise = retiredJerseys.groupBy { it.franchiseId }
            .mapValues { (_, list) -> list.map { it.jerseyNumber }.toSet() }
        var anyModified = false
        val updated = franchises.map { team ->
            val retiredSet = retiredByFranchise[team.id].orEmpty()
            val taken = retiredSet.toMutableSet()
            // Preserve valid existing non-colliding jersey numbers first
            team.roster.forEach { p ->
                if (p.jerseyNumber in 1..99 && p.jerseyNumber !in retiredSet) {
                    taken.add(p.jerseyNumber)
                }
            }
            var teamChanged = false
            val seenOnTeam = retiredSet.toMutableSet()
            val updatedRoster = team.roster.map { player ->
                val currentNum = player.jerseyNumber
                if (currentNum in 1..99 && currentNum !in seenOnTeam) {
                    seenOnTeam.add(currentNum)
                    player
                } else {
                    val assigned = resolvePreferredJerseyNumber(
                        playerId = player.id,
                        position = player.position,
                        takenNumbers = taken + seenOnTeam
                    )
                    taken.add(assigned)
                    seenOnTeam.add(assigned)
                    teamChanged = true
                    anyModified = true
                    player.copy(jerseyNumber = assigned)
                }
            }
            if (teamChanged) team.copy(roster = updatedRoster) else team
        }
        return if (anyModified) updated else franchises
    }

    fun createChampionshipRecord(
        seasonYear: Int,
        sportType: SportType,
        champion: Franchise,
        runnerUp: Franchise,
        seriesSummary: String,
        awardsCeremony: YearlyAwardsCeremony?,
        valuationMillions: Long
    ): ChampionshipTrophyRecord {
        val fmvpWinner = awardsCeremony?.awards?.find { it.awardType == AnnualAwardType.FINALS_MVP }
        val fallbackStar = champion.roster.maxByOrNull { it.overallRating }
        val fmvpId = fallbackStar?.takeIf {
            fmvpWinner == null || it.name.equals(fmvpWinner.winnerName, ignoreCase = true)
        }?.id
        val fmvpName = fmvpWinner?.winnerName ?: fallbackStar?.name ?: "${champion.nickname} Captain"
        val fmvpStats = fmvpWinner?.primaryStatLine ?: fallbackStar?.let {
            "${it.overallRating} OVR • ${it.position}"
        } ?: "Championship Lead Performer"
        val regRecord = "${champion.wins}-${champion.losses}"
        return ChampionshipTrophyRecord(
            id = "trophy_${seasonYear}_${champion.id}",
            seasonYear = seasonYear,
            sportType = sportType,
            championFranchiseId = champion.id,
            championTeamName = champion.teamFullName,
            runnerUpFranchiseId = runnerUp.id,
            runnerUpTeamName = runnerUp.teamFullName,
            teamColorHex = champion.colorHex,
            secondaryColorHex = champion.secondaryColorHex,
            regularSeasonRecord = regRecord,
            seriesSummary = seriesSummary.ifBlank { "Finals Champions" },
            finalsMvpPlayerId = fmvpId,
            finalsMvpName = fmvpName,
            finalsMvpStatsSummary = fmvpStats,
            headline = "${champion.teamFullName} captured the $seasonYear ${sportType.displayName} Title over ${runnerUp.teamFullName} ($seriesSummary).",
            valuationMillions = valuationMillions
        )
    }

    fun hydrateHistoricalChampionsIfEmpty(
        existing: List<ChampionshipTrophyRecord>,
        valuationHistory: List<LeagueValuationHistory>,
        pastCeremonies: List<YearlyAwardsCeremony>,
        franchises: List<Franchise>,
        sportType: SportType
    ): List<ChampionshipTrophyRecord> {
        if (existing.isNotEmpty() || valuationHistory.isEmpty()) return existing
        val franchiseByName = franchises.associateBy { it.teamFullName.lowercase() }
        val ceremoniesByYear = pastCeremonies.associateBy { it.year }
        return valuationHistory
            .filter { it.championName.isNotBlank() && !it.championName.contains("In Progress", ignoreCase = true) }
            .distinctBy { it.year }
            .sortedByDescending { it.year }
            .map { vh ->
                val champTeam = franchiseByName[vh.championName.lowercase()]
                val ceremony = ceremoniesByYear[vh.year]
                val fmvp = ceremony?.awards?.find { it.awardType == AnnualAwardType.FINALS_MVP }
                ChampionshipTrophyRecord(
                    id = "trophy_hist_${vh.year}_${champTeam?.id ?: vh.championName.hashCode()}",
                    seasonYear = vh.year,
                    sportType = sportType,
                    championFranchiseId = champTeam?.id ?: "hist_${vh.year}",
                    championTeamName = vh.championName,
                    runnerUpFranchiseId = "",
                    runnerUpTeamName = "League Finalist",
                    teamColorHex = champTeam?.colorHex ?: 0xFFEAB308L,
                    secondaryColorHex = champTeam?.secondaryColorHex ?: 0xFF1E293BL,
                    regularSeasonRecord = "Season Archive",
                    seriesSummary = "Championship Winner",
                    finalsMvpPlayerId = null,
                    finalsMvpName = fmvp?.winnerName ?: "Finals MVP",
                    finalsMvpStatsSummary = fmvp?.primaryStatLine ?: "Postseason Honoree",
                    headline = "${vh.championName} won the ${vh.year} ${sportType.displayName} Championship.",
                    valuationMillions = vh.valuationMillions
                )
            }
    }

    fun computeDynastyStreaks(
        champions: List<ChampionshipTrophyRecord>,
        franchises: List<Franchise>
    ): List<DynastyStreakRecord> {
        val franchiseMap = franchises.associateBy { it.id }
        val sortedAsc = champions.distinctBy { it.seasonYear }.sortedBy { it.seasonYear }
        val latestSeasonYear = sortedAsc.maxOfOrNull { it.seasonYear } ?: 0
        val streaks = mutableListOf<DynastyStreakRecord>()
        val coveredTeamYears = mutableSetOf<Pair<String, Int>>()

        // 1. Consecutive championship streaks (2+ in a row)
        var idx = 0
        while (idx < sortedAsc.size) {
            val startRec = sortedAsc[idx]
            var endIdx = idx
            while (endIdx + 1 < sortedAsc.size &&
                sortedAsc[endIdx + 1].championFranchiseId == startRec.championFranchiseId &&
                sortedAsc[endIdx + 1].seasonYear == sortedAsc[endIdx].seasonYear + 1
            ) {
                endIdx++
            }
            val length = endIdx - idx + 1
            if (length >= 2) {
                val endRec = sortedAsc[endIdx]
                for (k in idx..endIdx) {
                    coveredTeamYears.add(sortedAsc[k].championFranchiseId to sortedAsc[k].seasonYear)
                }
                val team = franchiseMap[startRec.championFranchiseId]
                val core = (idx..endIdx).map { sortedAsc[it].finalsMvpName }
                    .distinct()
                    .ifEmpty { team?.roster?.sortedByDescending { it.overallRating }?.take(2)?.map { it.name }.orEmpty() }
                val tierLabel = when {
                    length >= 4 -> "All-Time Sports Empire (${length}-Peat)"
                    length == 3 -> "Three-Peat Dynasty"
                    else -> "Back-to-Back Champions"
                }
                val isActive = endRec.seasonYear >= latestSeasonYear
                streaks.add(
                    DynastyStreakRecord(
                        id = "dyn_consec_${startRec.championFranchiseId}_${startRec.seasonYear}_${endRec.seasonYear}",
                        franchiseId = startRec.championFranchiseId,
                        franchiseName = team?.teamFullName ?: startRec.championTeamName,
                        teamColorHex = team?.colorHex ?: startRec.teamColorHex,
                        secondaryColorHex = team?.secondaryColorHex ?: startRec.secondaryColorHex,
                        startYear = startRec.seasonYear,
                        endYear = endRec.seasonYear,
                        titlesCount = length,
                        consecutiveCount = length,
                        isActiveDynasty = isActive,
                        streakTierLabel = tierLabel,
                        signatureCorePlayers = core.take(3),
                        summary = "${team?.teamFullName ?: startRec.championTeamName} captured $length consecutive championships (${startRec.seasonYear}–${endRec.seasonYear})."
                    )
                )
            }
            idx = endIdx + 1
        }

        // 2. Non-consecutive Golden Era dynasties (2+ titles within 4 seasons for a franchise)
        sortedAsc.groupBy { it.championFranchiseId }.forEach { (franchiseId, recs) ->
            val uncov = recs.filter { (franchiseId to it.seasonYear) !in coveredTeamYears }
            if (uncov.size >= 2) {
                val firstYear = uncov.first().seasonYear
                val lastYear = uncov.last().seasonYear
                if (lastYear - firstYear <= 5) {
                    val sample = uncov.last()
                    val team = franchiseMap[franchiseId]
                    val core = uncov.map { it.finalsMvpName }.distinct().take(3)
                    streaks.add(
                        DynastyStreakRecord(
                            id = "dyn_era_${franchiseId}_${firstYear}_$lastYear",
                            franchiseId = franchiseId,
                            franchiseName = team?.teamFullName ?: sample.championTeamName,
                            teamColorHex = team?.colorHex ?: sample.teamColorHex,
                            secondaryColorHex = team?.secondaryColorHex ?: sample.secondaryColorHex,
                            startYear = firstYear,
                            endYear = lastYear,
                            titlesCount = uncov.size,
                            consecutiveCount = 1,
                            isActiveDynasty = lastYear >= latestSeasonYear - 1,
                            streakTierLabel = "Golden Era Dynasty (${uncov.size} Titles)",
                            signatureCorePlayers = core,
                            summary = "${team?.teamFullName ?: sample.championTeamName} dominated the $firstYear–$lastYear window with ${uncov.size} championships."
                        )
                    )
                }
            }
        }

        // 3. Charter Heritage Dynasties from franchise history (if a club already has 2+ pre-save titles not yet recorded in live timeline)
        val liveDynastyTeamIds = streaks.map { it.franchiseId }.toSet()
        val liveCountsByFranchise = sortedAsc.groupingBy { it.championFranchiseId }.eachCount()
        franchises
            .filter { it.championships >= 2 && it.id !in liveDynastyTeamIds && (liveCountsByFranchise[it.id] ?: 0) < it.championships }
            .sortedByDescending { it.championships }
            .forEach { club ->
                val core = club.roster.sortedByDescending { it.overallRating }.take(2).map { it.name }
                streaks.add(
                    DynastyStreakRecord(
                        id = "dyn_charter_${club.id}",
                        franchiseId = club.id,
                        franchiseName = club.teamFullName,
                        teamColorHex = club.colorHex,
                        secondaryColorHex = club.secondaryColorHex,
                        startYear = 0,
                        endYear = 0,
                        titlesCount = club.championships,
                        consecutiveCount = 0,
                        isActiveDynasty = false,
                        streakTierLabel = "Charter Heritage Dynasty (${club.championships}x)",
                        signatureCorePlayers = core,
                        summary = "${club.teamFullName} carry ${club.championships} all-time franchise championships into the modern cabinet."
                    )
                )
            }

        return streaks.sortedWith(
            compareByDescending<DynastyStreakRecord> { it.isActiveDynasty }
                .thenByDescending { it.consecutiveCount }
                .thenByDescending { it.titlesCount }
                .thenByDescending { it.endYear }
        )
    }

    fun buildCommissionerAwardsTimeline(
        pastCeremonies: List<YearlyAwardsCeremony>,
        jobSecurityLegacyState: JobSecurityLegacyState,
        hallOfFame: List<HallOfFameInductee>,
        currentYear: Int
    ): List<CommissionerAwardRecord> {
        val records = mutableListOf<CommissionerAwardRecord>()

        // 1. Annual Commissioner Executive Reviews
        jobSecurityLegacyState.reviewHistory.forEach { review ->
            records.add(
                CommissionerAwardRecord(
                    id = "comm_rev_${review.seasonYear}_${review.id}",
                    seasonYear = review.seasonYear,
                    category = CommissionerAwardCategory.EXECUTIVE_GRADE,
                    awardType = "Executive Grade ${review.overallGrade.letter}",
                    title = "${review.seasonYear} Commissioner Review: ${review.overallGrade.title}",
                    recipientName = "Grade ${review.overallGrade.letter} (${review.compositeApprovalScore}/100)",
                    teamOrContext = review.contractAction.label,
                    detailSummary = "Owners ${review.ownersScore} • Players ${review.playersScore} • Fans ${review.fansScore} • Media ${review.mediaScore}. ${review.strategicMandateNextYear}",
                    gradeOrValue = "${review.overallGrade.letter} • +${review.legacyPointsAwarded} LP",
                    isLegacyMilestone = false
                )
            )
        }

        // 2. Unlocked Commissioner Legacy Milestones
        jobSecurityLegacyState.milestones
            .filter { it.isUnlocked }
            .forEach { ms ->
                val yr = ms.unlockedYear ?: currentYear
                records.add(
                    CommissionerAwardRecord(
                        id = "comm_ms_${ms.id.name}",
                        seasonYear = yr,
                        category = CommissionerAwardCategory.LEGACY_MILESTONE,
                        awardType = "Legacy Plaque",
                        title = ms.title,
                        recipientName = "${ms.category.name.lowercase().replaceFirstChar { it.uppercase() }} Milestone",
                        teamOrContext = ms.progressNote.ifBlank { ms.description },
                        detailSummary = ms.description,
                        gradeOrValue = "+${ms.rewardLegacyPoints} LP",
                        isLegacyMilestone = true
                    )
                )
            }

        // 3. Yearly League Ceremonies (MVP, Finals MVP, Franchise of the Year, Scoring, DPOY)
        pastCeremonies.forEach { ceremony ->
            ceremony.awards.forEach { winner ->
                records.add(
                    CommissionerAwardRecord(
                        id = "cer_${ceremony.year}_${winner.id}",
                        seasonYear = ceremony.year,
                        category = CommissionerAwardCategory.SEASON_HONOR,
                        awardType = winner.awardType.badgeLabel,
                        title = "${ceremony.year} ${winner.awardType.displayTitle}",
                        recipientName = "${winner.winnerName} (${winner.position})",
                        teamOrContext = winner.franchiseName,
                        detailSummary = "${winner.primaryStatLine} — ${winner.supportingNarrative}",
                        gradeOrValue = winner.awardType.badgeLabel,
                        isLegacyMilestone = false
                    )
                )
            }
        }

        // 4. Hall of Fame Enshrinements
        hallOfFame.forEach { hof ->
            records.add(
                CommissionerAwardRecord(
                    id = "hof_award_${hof.id}",
                    seasonYear = hof.inductionYear,
                    category = CommissionerAwardCategory.HALL_OF_FAME,
                    awardType = "Hall of Fame",
                    title = "Hall of Fame Class of ${hof.inductionYear}",
                    recipientName = "${hof.name} (${hof.position})",
                    teamOrContext = "${hof.primaryFranchiseName} • ${hof.championships}x Champ",
                    detailSummary = hof.bio,
                    gradeOrValue = "${hof.peakRating} Peak",
                    isLegacyMilestone = false
                )
            )
        }

        return records.sortedWith(
            compareByDescending<CommissionerAwardRecord> { it.seasonYear }
                .thenBy { it.category.ordinal }
        )
    }

    fun evaluateAutoRetiredJerseysOnRollover(
        franchises: List<Franchise>,
        careerStats: Map<String, PlayerCareerStats>,
        hallOfFame: List<HallOfFameInductee>,
        existingRetiredJerseys: List<RetiredJerseyRecord>,
        retiredPlayers: List<RetiredPlayer>,
        seasonYear: Int
    ): AutoJerseyRetirementOutcome {
        if (retiredPlayers.isEmpty()) {
            return AutoJerseyRetirementOutcome(emptyList(), existingRetiredJerseys, emptyList())
        }
        val franchiseMap = franchises.associateBy { it.id }
        val hofPlayerIds = hallOfFame.map { it.playerId }.toSet()
        val rosterById = franchises.flatMap { it.roster }.associateBy { it.id }
        val alreadyRetiredKeys = existingRetiredJerseys.map { it.franchiseId to it.playerId }.toSet()
        val retiredNumsByFranchise = existingRetiredJerseys
            .groupBy { it.franchiseId }
            .mapValues { (_, list) -> list.map { it.jerseyNumber }.toMutableSet() }
            .toMutableMap()

        val candidates = retiredPlayers.filter { ret ->
            (ret.teamId to ret.id) !in alreadyRetiredKeys && (
                (ret.championships >= 1 && ret.peakRating >= 84) ||
                    ret.peakRating >= 88 ||
                    ret.yearsActive >= 6 ||
                    ret.id in hofPlayerIds
                )
        }.sortedWith(
            compareByDescending<RetiredPlayer> { it.id in hofPlayerIds }
                .thenByDescending { it.championships }
                .thenByDescending { it.peakRating }
                .thenByDescending { it.yearsActive }
        ).take(2)

        val newlyRetired = mutableListOf<RetiredJerseyRecord>()
        val headlines = mutableListOf<String>()

        candidates.forEach { ret ->
            val team = franchiseMap[ret.teamId] ?: return@forEach
            val takenForClub = retiredNumsByFranchise.getOrPut(team.id) { mutableSetOf() }
            val rosterMatch = rosterById[ret.id]
            val preferred = rosterMatch?.jerseyNumber?.takeIf { it in 1..99 && it !in takenForClub }
            val activeTeammateNums = team.roster.filter { it.id != ret.id && it.jerseyNumber in 1..99 }.map { it.jerseyNumber }.toSet()
            val numberToRetire = preferred ?: resolvePreferredJerseyNumber(
                playerId = ret.id,
                position = ret.position,
                takenNumbers = takenForClub + activeTeammateNums
            )
            takenForClub.add(numberToRetire)
            val stat = careerStats[ret.id]
            val isHof = ret.id in hofPlayerIds
            val champs = maxOf(ret.championships, stat?.championships ?: 0)
            val seasons = maxOf(ret.yearsActive, stat?.seasonsPlayed ?: ret.yearsActive)
            val headline = "${team.teamFullName} officially raised #$numberToRetire (${ret.name}) to the rafters after $seasons seasons!"
            val record = RetiredJerseyRecord(
                id = "jersey_${team.id}_${ret.id}_$seasonYear",
                jerseyNumber = numberToRetire,
                playerId = ret.id,
                playerName = ret.name,
                position = ret.position,
                peakOverall = ret.peakRating,
                franchiseId = team.id,
                franchiseName = team.teamFullName,
                teamColorHex = team.colorHex,
                secondaryColorHex = team.secondaryColorHex,
                retiredYear = seasonYear,
                championshipsWon = champs,
                seasonsPlayed = seasons,
                accoladeSummary = "${ret.peakRating} Peak OVR • ${champs}x Champion • $seasons Seasons",
                ceremonyHeadline = headline,
                isHallOfFamer = isHof,
                isAutoRetired = true
            )
            newlyRetired.add(record)
            headlines.add("RAFTER CEREMONY: $headline")
        }

        val combined = newlyRetired + existingRetiredJerseys
        return AutoJerseyRetirementOutcome(
            newlyRetiredJerseys = newlyRetired,
            allRetiredJerseys = combined,
            headlines = headlines
        )
    }

    fun retirePlayerJerseyManually(
        franchise: Franchise,
        playerId: String,
        playerName: String,
        position: String,
        peakOverall: Int,
        preferredJerseyNumber: Int,
        championshipsWon: Int,
        seasonsPlayed: Int,
        isHallOfFamer: Boolean,
        seasonYear: Int,
        existingRetiredJerseys: List<RetiredJerseyRecord>
    ): Pair<RetiredJerseyRecord?, String> {
        if (existingRetiredJerseys.any { it.franchiseId == franchise.id && it.playerId == playerId }) {
            return null to "$playerName already has a retired jersey hanging in ${franchise.teamFullName}'s rafters."
        }
        val retiredNumsForTeam = existingRetiredJerseys
            .filter { it.franchiseId == franchise.id }
            .map { it.jerseyNumber }
            .toSet()
        val chosenNumber = if (preferredJerseyNumber in 1..99 && preferredJerseyNumber !in retiredNumsForTeam) {
            preferredJerseyNumber
        } else {
            val teammateNums = franchise.roster.filter { it.id != playerId && it.jerseyNumber in 1..99 }
                .map { it.jerseyNumber }
                .toSet()
            resolvePreferredJerseyNumber(
                playerId = playerId,
                position = position,
                takenNumbers = retiredNumsForTeam + teammateNums
            )
        }
        val headline = "${franchise.teamFullName} immortalized #$chosenNumber $playerName in the arena rafters ($seasonYear)."
        val record = RetiredJerseyRecord(
            id = "jersey_manual_${franchise.id}_${playerId}_$seasonYear",
            jerseyNumber = chosenNumber,
            playerId = playerId,
            playerName = playerName,
            position = position,
            peakOverall = peakOverall,
            franchiseId = franchise.id,
            franchiseName = franchise.teamFullName,
            teamColorHex = franchise.colorHex,
            secondaryColorHex = franchise.secondaryColorHex,
            retiredYear = seasonYear,
            championshipsWon = championshipsWon,
            seasonsPlayed = seasonsPlayed.coerceAtLeast(1),
            accoladeSummary = "$peakOverall Peak OVR • ${championshipsWon}x Champion • ${seasonsPlayed.coerceAtLeast(1)} Seasons",
            ceremonyHeadline = headline,
            isHallOfFamer = isHallOfFamer,
            isAutoRetired = false
        )
        return record to headline
    }

    fun buildRafterEligibilityCandidates(
        franchises: List<Franchise>,
        hallOfFame: List<HallOfFameInductee>,
        playerCareers: Map<String, PlayerCareerProfile>,
        careerStats: Map<String, PlayerCareerStats>,
        retiredJerseys: List<RetiredJerseyRecord>
    ): List<RafterEligibilityCandidate> {
        val franchiseMap = franchises.associateBy { it.id }
        val retiredKeys = retiredJerseys.map { it.franchiseId to it.playerId }.toSet()
        val retiredNumsByTeam = retiredJerseys.groupBy { it.franchiseId }
            .mapValues { (_, list) -> list.map { it.jerseyNumber }.toMutableSet() }
        val candidates = mutableListOf<RafterEligibilityCandidate>()
        val seenIds = mutableSetOf<Pair<String, String>>()

        // 1. Hall of Fame greats not yet retired in rafters
        hallOfFame.forEach { hof ->
            val team = franchiseMap[hof.primaryFranchiseId]
                ?: franchises.find { it.teamFullName.equals(hof.primaryFranchiseName, ignoreCase = true) }
                ?: return@forEach
            val key = team.id to hof.playerId
            if (key !in retiredKeys && seenIds.add(key)) {
                val taken = retiredNumsByTeam[team.id].orEmpty()
                val num = resolvePreferredJerseyNumber(hof.playerId, hof.position, taken)
                candidates.add(
                    RafterEligibilityCandidate(
                        playerId = hof.playerId,
                        playerName = hof.name,
                        position = hof.position,
                        peakOverall = hof.peakRating,
                        preferredJerseyNumber = num,
                        franchiseId = team.id,
                        franchiseName = team.teamFullName,
                        championshipsWon = hof.championships,
                        seasonsPlayed = (hof.gamesPlayed / 14).coerceAtLeast(5),
                        isRetired = true,
                        isHallOfFamer = true,
                        accoladeLabel = "Hall of Fame • ${hof.championships}x Champ • ${hof.peakRating} Peak"
                    )
                )
            }
        }

        // 2. Retired career alumni with strong credentials
        playerCareers.values
            .filter { it.isRetired }
            .forEach { prof ->
                val team = franchiseMap[prof.currentTeamId]
                    ?: franchises.find { it.teamFullName.equals(prof.currentTeamName, ignoreCase = true) }
                    ?: franchises.firstOrNull { f -> prof.seasonLogs.any { s -> s.teamName.equals(f.teamFullName, ignoreCase = true) } }
                    ?: return@forEach
                val key = team.id to prof.playerId
                if (key !in retiredKeys && seenIds.add(key)) {
                    val stat = careerStats[prof.playerId]
                    val totals = prof.careerTotals(countRivalLeagueSeasons = false)
                    val peak = maxOf(prof.peakOverall, stat?.peakRating ?: 80)
                    val champs = maxOf(totals.championships, stat?.championships ?: 0)
                    val seasons = maxOf(totals.seasonsPlayed, prof.seasonLogs.size, stat?.seasonsPlayed ?: 1)
                    if (peak >= 82 || champs >= 1 || seasons >= 4) {
                        val taken = retiredNumsByTeam[team.id].orEmpty()
                        val num = resolvePreferredJerseyNumber(prof.playerId, prof.position, taken)
                        candidates.add(
                            RafterEligibilityCandidate(
                                playerId = prof.playerId,
                                playerName = prof.playerName,
                                position = prof.position,
                                peakOverall = peak,
                                preferredJerseyNumber = num,
                                franchiseId = team.id,
                                franchiseName = team.teamFullName,
                                championshipsWon = champs,
                                seasonsPlayed = seasons,
                                isRetired = true,
                                isHallOfFamer = prof.isHallOfFamer,
                                accoladeLabel = "Retired Alumnus • $peak Peak • ${champs}x Champ"
                            )
                        )
                    }
                }
            }

        // 3. Veteran franchise icons on current rosters (for instant commissioner ceremony tribute)
        franchises.forEach { team ->
            val icon = team.roster
                .filter { (team.id to it.id) !in retiredKeys }
                .sortedWith(
                    compareByDescending<RosterPlayer> { it.isRetired }
                        .thenByDescending { it.isGenerational }
                        .thenByDescending { it.overallRating }
                )
                .firstOrNull()
            if (icon != null) {
                val key = team.id to icon.id
                if (seenIds.add(key)) {
                    val stat = careerStats[icon.id]
                    val taken = retiredNumsByTeam[team.id].orEmpty()
                    val num = icon.jerseyNumber.takeIf { it in 1..99 && it !in taken }
                        ?: resolvePreferredJerseyNumber(icon.id, icon.position, taken)
                    val champs = maxOf(team.championships.coerceAtMost(2), stat?.championships ?: 0)
                    val seasons = maxOf(icon.seasonLogs.size, stat?.seasonsPlayed ?: (icon.age - 20).coerceAtLeast(1))
                    candidates.add(
                        RafterEligibilityCandidate(
                            playerId = icon.id,
                            playerName = icon.name,
                            position = icon.position,
                            peakOverall = maxOf(icon.overallRating, stat?.peakRating ?: icon.overallRating),
                            preferredJerseyNumber = num,
                            franchiseId = team.id,
                            franchiseName = team.teamFullName,
                            championshipsWon = champs,
                            seasonsPlayed = seasons,
                            isRetired = icon.isRetired,
                            isHallOfFamer = false,
                            accoladeLabel = "Franchise Cornerstone • ${icon.overallRating} OVR • ${icon.position}"
                        )
                    )
                }
            }
        }

        return candidates.sortedWith(
            compareByDescending<RafterEligibilityCandidate> { it.isHallOfFamer }
                .thenByDescending { it.isRetired }
                .thenByDescending { it.peakOverall }
                .thenByDescending { it.championshipsWon }
        )
    }
}
