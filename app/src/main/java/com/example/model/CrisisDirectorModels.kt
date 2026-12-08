package com.example.model

import kotlin.math.abs
import kotlin.random.Random

/**
 * Unified 8-storyline catalog covering all 3-Act Crisis Director modules (a-h).
 */
enum class CrisisDirectorStorylineId(
    val code: String,
    val title: String,
    val subtitle: String,
    val categoryTag: String
) {
    RSN_CABLE_BANKRUPTCY(
        code = "a",
        title = "RSN Cable Bankruptcy",
        subtitle = "Bridge loan -> League App vs. Streamer sale -> Revenue sharing",
        categoryTag = "MEDIA COLLAPSE"
    ),
    SNEAKER_SPONSOR_REVOLT(
        code = "b",
        title = "Sneaker & Sponsor Revolt",
        subtitle = "Star covers league logo -> Gear ban vs. Carve-out -> Royalty pool",
        categoryTag = "ENDORSEMENT"
    ),
    BRAWL_IN_THE_STANDS(
        code = "c",
        title = "Brawl in the Stands",
        subtitle = "Escalating arena altercation -> Season ban vs. Arbitration vs. Alcohol cutoffs",
        categoryTag = "ARENA SECURITY"
    ),
    SPORTS_GAMBLING_SCANDAL(
        code = "d",
        title = "Sports Gambling Scandal",
        subtitle = "Inspectable box-score anomalies -> Lifetime Ban vs. 1-Year Ban vs. Prop-Bet Ban",
        categoryTag = "INTEGRITY AUDIT"
    ),
    SCORCHED_EARTH_PODCAST(
        code = "e",
        title = "Scorched-Earth Podcast Meltdown",
        subtitle = "Star trashes coach -> Facility bar -> Live TV booth texts",
        categoryTag = "LOCKER ROOM"
    ),
    MIDNIGHT_MOVING_VANS(
        code = "f",
        title = "Midnight Moving Vans",
        subtitle = "Rogue owner flees overnight -> Heritage Name Split -> Congressional expansion promise",
        categoryTag = "FRANCHISE FLIGHT"
    ),
    LEAGUE_RECEIVERSHIP(
        code = "g",
        title = "League Receivership",
        subtitle = "League assumes distressed club with 1-year conflict meter & tribunal",
        categoryTag = "RECEIVERSHIP"
    ),
    RARE_DISASTER_MEDICAL_EMERGENCY(
        code = "h",
        title = "Disaster Draft & Medical Emergency",
        subtitle = "Solemn protocol muting tabloid headlines & emergency Disaster Draft",
        categoryTag = "SOLEMN PROTOCOL"
    )
}

/**
 * The 5 dedicated Crisis Director modular 3-Act storylines managed directly by [CrisisDirectorEngine]
 * (complements RSN [a], Endorsement [b], and Receivership [g] engines).
 */
enum class CrisisDirectorArcType(
    val storylineId: CrisisDirectorStorylineId,
    val title: String,
    val accentHex: Long,
    val act1Title: String,
    val act2Title: String,
    val act3Title: String
) {
    BRAWL_IN_THE_STANDS(
        storylineId = CrisisDirectorStorylineId.BRAWL_IN_THE_STANDS,
        title = "Brawl in the Stands",
        accentHex = 0xFFEF4444L,
        act1Title = "Act I: Arena Flashpoint",
        act2Title = "Act II: Civic & Union Blowback",
        act3Title = "Act III: Sentencing & Alcohol Policy"
    ),
    SPORTS_GAMBLING_SCANDAL(
        storylineId = CrisisDirectorStorylineId.SPORTS_GAMBLING_SCANDAL,
        title = "Sports Gambling Scandal",
        accentHex = 0xFFF59E0BL,
        act1Title = "Act I: Integrity Monitor Ping",
        act2Title = "Act II: Forensic Box-Score Audit",
        act3Title = "Act III: Disciplinary & Prop-Bet Verdict"
    ),
    SCORCHED_EARTH_PODCAST(
        storylineId = CrisisDirectorStorylineId.SCORCHED_EARTH_PODCAST,
        title = "Scorched-Earth Podcast Meltdown",
        accentHex = 0xFF8B5CF6L,
        act1Title = "Act I: Hot-Mic Podcast Eruption",
        act2Title = "Act II: Barred From Facility",
        act3Title = "Act III: Live TV Booth Texts"
    ),
    MIDNIGHT_MOVING_VANS(
        storylineId = CrisisDirectorStorylineId.MIDNIGHT_MOVING_VANS,
        title = "Midnight Moving Vans",
        accentHex = 0xFF06B6D4L,
        act1Title = "Act I: 2 AM Facility Departure",
        act2Title = "Act II: Heritage Name Split Ruling",
        act3Title = "Act III: Congressional Expansion Promise"
    ),
    RARE_DISASTER_MEDICAL_EMERGENCY(
        storylineId = CrisisDirectorStorylineId.RARE_DISASTER_MEDICAL_EMERGENCY,
        title = "Disaster Draft & Medical Emergency",
        accentHex = 0xFF64748BL,
        act1Title = "Act I: Solemn Protocol & Media Mute",
        act2Title = "Act II: Rare Disaster Draft",
        act3Title = "Act III: Player Medical Safety Trust"
    )
}

enum class CrisisDirectorChoiceId(
    val arcType: CrisisDirectorArcType,
    val stageNumber: Int,
    val title: String,
    val effectSummary: String
) {
    // c) Brawl in the Stands
    BRAWL_A1_INDEFINITE_HOLD(
        arcType = CrisisDirectorArcType.BRAWL_IN_THE_STANDS,
        stageNumber = 1,
        title = "Issue Indefinite Hold Pending Hearing",
        effectSummary = "+4 Integrity • +3 Owners • -6 Union • Freezes instigator immediately"
    ),
    BRAWL_A1_COOLING_OFF_FINE(
        arcType = CrisisDirectorArcType.BRAWL_IN_THE_STANDS,
        stageNumber = 1,
        title = "2-Game Cooling-Off & Emergency Security Audit",
        effectSummary = "-$3M Cash • +4 Union • -4 Integrity pressure • Delays disciplinary ruling"
    ),
    BRAWL_A2_PUBLIC_CONDEMNATION(
        arcType = CrisisDirectorArcType.BRAWL_IN_THE_STANDS,
        stageNumber = 2,
        title = "Zero-Tolerance Press Brief",
        effectSummary = "+5 Owners • +3 Integrity • -8 Union • -4 Casual Sentiment"
    ),
    BRAWL_A2_JOINT_SECURITY_SUMMIT(
        arcType = CrisisDirectorArcType.BRAWL_IN_THE_STANDS,
        stageNumber = 2,
        title = "Joint Union-Arena Security Compact",
        effectSummary = "-$5M Cash • +4 Union • +4 Die-Hard Sentiment"
    ),
    BRAWL_A3_SEASON_BAN(
        arcType = CrisisDirectorArcType.BRAWL_IN_THE_STANDS,
        stageNumber = 3,
        title = "Enforce Full Season Ban",
        effectSummary = "+12 Integrity • +6 Owners • -14 Union • -6 Casual Sentiment"
    ),
    BRAWL_A3_NEUTRAL_ARBITRATION(
        arcType = CrisisDirectorArcType.BRAWL_IN_THE_STANDS,
        stageNumber = 3,
        title = "Refer to Neutral Arbitration (5-Game Ban)",
        effectSummary = "+6 Union • +4 Integrity • -3 Owners • Balanced precedent"
    ),
    BRAWL_A3_ARENA_ALCOHOL_CUTOFFS(
        arcType = CrisisDirectorArcType.BRAWL_IN_THE_STANDS,
        stageNumber = 3,
        title = "Mandate Arena Alcohol Cutoffs & Fan Buffer",
        effectSummary = "-$8M Concessions Cash • +10 Die-Hard Sentiment • +8 Integrity • +4 Union"
    ),

    // d) Sports Gambling Scandal
    GAMBLE_A1_FREEZE_AND_AUDIT(
        arcType = CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL,
        stageNumber = 1,
        title = "Freeze Suspect & Subpoena Telemetry Logs",
        effectSummary = "-$4M Audit Cost • +6 Integrity • -5 Union • Secures box-score evidence"
    ),
    GAMBLE_A1_QUIET_REVIEW(
        arcType = CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL,
        stageNumber = 1,
        title = "Confidential Internal Review",
        effectSummary = "-$1M Cash • +3 Union • -4 Integrity • Risks public leak"
    ),
    GAMBLE_A2_PUBLIC_DOSSIER(
        arcType = CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL,
        stageNumber = 2,
        title = "Release Forensic Box-Score Dossier",
        effectSummary = "+8 Integrity • +6 Die-Hard Trust • -6 Casual Sentiment • -4 Owners"
    ),
    GAMBLE_A2_SEALED_TRIBUNAL(
        arcType = CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL,
        stageNumber = 2,
        title = "Closed-Door Owner-Union Tribunal",
        effectSummary = "+5 Owners • -6 Die-Hard Trust • -3 Integrity"
    ),
    GAMBLE_A3_LIFETIME_BAN(
        arcType = CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL,
        stageNumber = 3,
        title = "Lifetime Ban From League",
        effectSummary = "+18 Integrity • +10 Die-Hard • +6 Sponsor Trust • -12 Union • Permanent ban"
    ),
    GAMBLE_A3_ONE_YEAR_BAN(
        arcType = CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL,
        stageNumber = 3,
        title = "1-Year Ban & Integrity Probation",
        effectSummary = "+6 Integrity • +4 Union • -4 Die-Hard • Suspends suspect for 1 season"
    ),
    GAMBLE_A3_PROP_BET_BAN(
        arcType = CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL,
        stageNumber = 3,
        title = "Ban Single-Player Prop Markets Nationwide",
        effectSummary = "-$12M Cash • +14 Integrity • +8 Union • +6 Sponsor Trust • -5 Owners"
    ),

    // e) Scorched-Earth Podcast Meltdown
    PODCAST_A1_FINE_MEDIA_GAG(
        arcType = CrisisDirectorArcType.SCORCHED_EARTH_PODCAST,
        stageNumber = 1,
        title = "Fine Star & Enforce Locker-Room Conduct Order",
        effectSummary = "-6 Union • +4 Coach Stability • +3 Owners"
    ),
    PODCAST_A1_TEAM_MEDIATION(
        arcType = CrisisDirectorArcType.SCORCHED_EARTH_PODCAST,
        stageNumber = 1,
        title = "Broker Closed-Door Coach-Star Summit",
        effectSummary = "-$2M Cash • +3 Union • -3 Owners"
    ),
    PODCAST_A2_UPHOLD_FACILITY_BAR(
        arcType = CrisisDirectorArcType.SCORCHED_EARTH_PODCAST,
        stageNumber = 2,
        title = "Uphold Bar From Practice Facility",
        effectSummary = "-10 Union • +5 Owners • Suspends star 4 games while barred"
    ),
    PODCAST_A2_FORCE_REINSTATEMENT(
        arcType = CrisisDirectorArcType.SCORCHED_EARTH_PODCAST,
        stageNumber = 2,
        title = "Order Facility Reinstatement Under Probation",
        effectSummary = "+8 Union • -8 Owners • Tensions simmer before tip-off"
    ),
    PODCAST_A3_MANDATE_TRADE_AMNESTY(
        arcType = CrisisDirectorArcType.SCORCHED_EARTH_PODCAST,
        stageNumber = 3,
        title = "Approve Emergency Departure After Live TV Booth Texts",
        effectSummary = "+6 Integrity • +8 Team Morale • Moves star to Free Agency pool"
    ),
    PODCAST_A3_SUSPEND_WITHOUT_PAY(
        arcType = CrisisDirectorArcType.SCORCHED_EARTH_PODCAST,
        stageNumber = 3,
        title = "Multi-Week Unpaid Conduct Suspension",
        effectSummary = "+8 Owners • +6 Integrity • -10 Union • 6-game ban"
    ),
    PODCAST_A3_BACK_STAR_REPLACE_COACH(
        arcType = CrisisDirectorArcType.SCORCHED_EARTH_PODCAST,
        stageNumber = 3,
        title = "Back Superstar & Replace Head Coach",
        effectSummary = "+10 Union • +6 Casual Sentiment • -12 Owners • Changes team coach"
    ),

    // f) Midnight Moving Vans
    VANS_A1_EMERGENCY_INJUNCTION(
        arcType = CrisisDirectorArcType.MIDNIGHT_MOVING_VANS,
        stageNumber = 1,
        title = "File Emergency Court Injunction",
        effectSummary = "-$6M Legal Fee • +8 Die-Hard Sentiment • -10 Owners"
    ),
    VANS_A1_ROGUE_FINE(
        arcType = CrisisDirectorArcType.MIDNIGHT_MOVING_VANS,
        stageNumber = 1,
        title = "Issue $15M Rogue Relocation Penalty",
        effectSummary = "+$15M Cash • -8 Fan Sentiment • -6 Owners"
    ),
    VANS_A2_HERITAGE_NAME_SPLIT(
        arcType = CrisisDirectorArcType.MIDNIGHT_MOVING_VANS,
        stageNumber = 2,
        title = "Enact Heritage Name Split Charter",
        effectSummary = "+14 Die-Hard Sentiment • +10 Integrity • Historic name & banners stay in vacated city"
    ),
    VANS_A2_ALLOW_FULL_TRANSFER(
        arcType = CrisisDirectorArcType.MIDNIGHT_MOVING_VANS,
        stageNumber = 2,
        title = "Permit Owner to Keep Historic Name & Records",
        effectSummary = "+8 Owners • -14 Die-Hard Sentiment • -6 Integrity"
    ),
    VANS_A3_CONGRESSIONAL_EXPANSION_PROMISE(
        arcType = CrisisDirectorArcType.MIDNIGHT_MOVING_VANS,
        stageNumber = 3,
        title = "Sign Congressional Expansion Promise",
        effectSummary = "-$10M Escrow • +12 Integrity • +10 Die-Hard • Guarantees expansion slot for vacated city"
    ),
    VANS_A3_ANTITRUST_LOBBYING_FUND(
        arcType = CrisisDirectorArcType.MIDNIGHT_MOVING_VANS,
        stageNumber = 3,
        title = "Fund Antitrust Settlement Without Expansion Pledge",
        effectSummary = "-$18M Cash • +6 Owners • -6 Die-Hard Sentiment"
    ),

    // h) Rare Disaster Draft & Player Medical Emergency
    DISASTER_A1_SOLEMN_PROTOCOL(
        arcType = CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY,
        stageNumber = 1,
        title = "Enact Solemn Protocol & Mute Tabloid Headlines",
        effectSummary = "-$5M Gate Refund • +14 Die-Hard • +12 Integrity • Mutes tabloid gossip feeds"
    ),
    DISASTER_A1_MEMORIAL_PAUSE(
        arcType = CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY,
        stageNumber = 1,
        title = "72-Hour League Pause & Mute Tabloid Coverage",
        effectSummary = "-$8M Aid • +12 Casual • +14 Die-Hard • +12 Union • Mutes tabloid headlines"
    ),
    DISASTER_A2_CONVENE_DISASTER_DRAFT(
        arcType = CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY,
        stageNumber = 2,
        title = "Convene Rare Disaster Draft (Protect Top 5)",
        effectSummary = "+6 Integrity • +8 Union • Restocks stricken club cleanly from protected pools"
    ),
    DISASTER_A2_MEDICAL_CAP_EXCEPTION(
        arcType = CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY,
        stageNumber = 2,
        title = "Grant Emergency Disabled Player Exception",
        effectSummary = "-$10M League Relief • +8 Union • Restocks club via Emergency Free Agency"
    ),
    DISASTER_A3_LIFESAVING_TRUST(
        arcType = CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY,
        stageNumber = 3,
        title = "Establish Permanent Medical Screening & Family Trust",
        effectSummary = "-$6M Trust • +15 Integrity • +12 Union • +10 Die-Hard Sentiment"
    ),
    DISASTER_A3_CATASTROPHIC_INSURANCE(
        arcType = CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY,
        stageNumber = 3,
        title = "Ratify Shared Owner-Union Catastrophic Insurance Pool",
        effectSummary = "-$3M Cash • +8 Integrity • +8 Owners • +6 Union"
    )
}

/**
 * Combinatorial box-score anomaly metadata injected when a Sports Gambling Scandal triggers.
 */
data class GamblingBoxScoreAnomaly(
    val id: String,
    val matchId: String,
    val matchupTitle: String,
    val seasonYear: Int,
    val weekNumber: Int,
    val suspectPlayerId: String,
    val suspectPlayerName: String,
    val suspectTeamId: String,
    val suspectTeamName: String,
    val anomalyTypeLabel: String, // e.g. "2-Min Illness Exit", "Q4 Point-Shaving", "Late Intentional FT Misses"
    val periodWindowLabel: String, // e.g. "Q1 (09:58 rem)" or "Q4 Final 3:00"
    val marketSignalLabel: String, // e.g. "14x Unders Spike"
    val minutesPlayed: Int,
    val pointsScored: Int,
    val turnoversRecorded: Int,
    val freeThrowsSummary: String,
    val flaggedMetricSummary: String,
    val forensicNote: String
)

data class ActiveCrisisDirectorArc(
    val id: String,
    val arcType: CrisisDirectorArcType,
    val currentStage: Int = 1, // 1..3
    val startedYear: Int = 2026,
    val startedWeek: Int = 1,
    val targetFranchiseId: String = "",
    val targetFranchiseName: String = "",
    val secondaryFranchiseId: String = "",
    val secondaryFranchiseName: String = "",
    val targetPlayerId: String = "",
    val targetPlayerName: String = "",
    val destinationCityId: String = "",
    val destinationCityName: String = "",
    val vacatedCityId: String = "",
    val vacatedCityName: String = "",
    val heritageNicknameRetained: String = "",
    val relocatedNewNickname: String = "",
    val headline: String = "",
    val act1Summary: String = "",
    val act2Summary: String = "",
    val act3Summary: String = "",
    val gamblingAnomaly: GamblingBoxScoreAnomaly? = null,
    val chosenHistory: List<CrisisDirectorChoiceId> = emptyList(),
    val isSolemnProtocolActive: Boolean = false
)

data class CrisisDirectorLogEntry(
    val id: String,
    val arcType: CrisisDirectorArcType,
    val seasonYear: Int,
    val weekNumber: Int,
    val summary: String,
    val integrityDelta: Int,
    val cashDeltaMillions: Long
)

data class CrisisDirectorState(
    val activeArc: ActiveCrisisDirectorArc? = null,
    val isSolemnMedicalProtocolActive: Boolean = false,
    val solemnProtocolHeadline: String? = null,
    val solemnProtocolSeasonYear: Int = 0,
    val solemnProtocolStartWeek: Int = 0,
    val congressionalExpansionPromiseCityId: String? = null,
    val congressionalExpansionPromiseCityName: String? = null,
    val heritageRetainedNameByCityId: Map<String, String> = emptyMap(),
    val permanentlyBannedPlayerIds: Set<String> = emptySet(),
    val gamblingAnomalies: List<GamblingBoxScoreAnomaly> = emptyList(),
    val completedArcYears: Map<String, Int> = emptyMap(), // arcType.name -> lastYearCompleted
    val resolvedLogs: List<CrisisDirectorLogEntry> = emptyList(),
    val lastHeadline: String = "Crisis Director desk monitoring integrity, broadcasts & locker rooms."
) {
    val shouldMuteTabloidHeadlines: Boolean
        get() = isSolemnMedicalProtocolActive || activeArc?.isSolemnProtocolActive == true

    fun anomalyForMatch(matchId: String): GamblingBoxScoreAnomaly? =
        gamblingAnomalies.firstOrNull { it.matchId == matchId }
            ?: activeArc?.gamblingAnomaly?.takeIf { it.matchId == matchId }
}

data class CrisisDirectorResolutionOutcome(
    val success: Boolean,
    val completedArc: Boolean,
    val updatedState: CrisisDirectorState,
    val updatedFranchises: List<Franchise>,
    val updatedCities: List<MarketCity>,
    val updatedUnion: LaborUnionAgreement,
    val updatedFanSentiment: FanSentimentState,
    val updatedFreeAgentPool: List<FreeAgentPlayer>,
    val updatedSeasonPlayedMatches: List<GameMatch>,
    val updatedPendingExpansionRequests: List<ExpansionRequest>,
    val cashDeltaMillions: Long = 0L,
    val ownerApprovalDelta: Int = 0,
    val integrityDelta: Int = 0,
    val sponsorTrustDelta: Int = 0,
    val headline: String
)

object CrisisDirectorEngine {

    private val relocationNicknames = listOf(
        "Voyagers", "Pioneers", "Titans", "Outlaws", "Centurions", "Stallions", "Monarchs", "Brigade"
    )

    private val gamblingTemplates = listOf(
        Triple("2-Min Illness Exit", "Q1 (10:00 remaining)", "16x Prop Unders Volume"),
        Triple("Q4 Point-Shaving Anomaly", "Q4 Final 2:45", "11x Spread Flip Surge"),
        Triple("Deliberate Foul & FT Miss Cluster", "Q4 Final 4:10", "9x Live Line Spike")
    )

    fun triggerArc(
        state: CrisisDirectorState,
        arcType: CrisisDirectorArcType,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        seasonYear: Int,
        weekNumber: Int,
        sportType: SportType,
        seasonPlayedMatches: List<GameMatch> = emptyList(),
        preferredFranchiseId: String? = null,
        random: Random = Random.Default
    ): Pair<CrisisDirectorState, String?> {
        if (state.activeArc != null || franchises.isEmpty()) return state to null

        val primaryTeam = preferredFranchiseId?.let { id -> franchises.firstOrNull { it.id == id } }
            ?: when (arcType) {
                CrisisDirectorArcType.MIDNIGHT_MOVING_VANS ->
                    franchises.minByOrNull { it.stadiumCondition + it.fanMorale } ?: franchises.first()
                CrisisDirectorArcType.SCORCHED_EARTH_PODCAST ->
                    franchises.maxByOrNull { t -> t.roster.count { it.age >= 27 } * 10 + t.rosterRating } ?: franchises.first()
                else -> franchises.first()
            }
        val secondaryTeam = franchises.firstOrNull { it.id != primaryTeam.id } ?: primaryTeam

        val starPlayer = when (arcType) {
            CrisisDirectorArcType.SCORCHED_EARTH_PODCAST ->
                primaryTeam.roster.filter { it.age >= 27 && it.id !in state.permanentlyBannedPlayerIds && !it.isRetired }
                    .maxByOrNull { it.overallRating }
                    ?: primaryTeam.roster.maxByOrNull { it.overallRating }
            else ->
                primaryTeam.roster.filter { it.id !in state.permanentlyBannedPlayerIds && !it.isRetired }
                    .maxByOrNull { it.overallRating }
                    ?: primaryTeam.roster.firstOrNull()
        }
        val starId = starPlayer?.id ?: "crisis_player_${primaryTeam.id}"
        val starName = starPlayer?.name ?: "Marcus Vance"

        val openCity = cities.firstOrNull { !it.hasFranchise && it.id != primaryTeam.cityId }
            ?: cities.firstOrNull { it.id != primaryTeam.cityId }
        val destCityId = openCity?.id ?: "city_reloc_dest"
        val destCityName = openCity?.name ?: "Las Vegas"
        val destNickname = relocationNicknames[abs(seasonYear + weekNumber + primaryTeam.nickname.hashCode()) % relocationNicknames.size]

        var injectedAnomaly: GamblingBoxScoreAnomaly? = null
        var nextAnomalies = state.gamblingAnomalies
        if (arcType == CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL) {
            val targetMatch = seasonPlayedMatches.lastOrNull {
                it.isPlayed && it.boxScore != null &&
                    (it.homeTeamId == primaryTeam.id || it.awayTeamId == primaryTeam.id)
            } ?: seasonPlayedMatches.lastOrNull { it.isPlayed && it.boxScore != null }
            val matchTeam = if (targetMatch != null) {
                franchises.firstOrNull { it.id == targetMatch.homeTeamId }
                    ?: franchises.firstOrNull { it.id == targetMatch.awayTeamId }
                    ?: primaryTeam
            } else primaryTeam
            val matchPlayer = matchTeam.roster.firstOrNull { it.id !in state.permanentlyBannedPlayerIds && !it.isRetired } ?: starPlayer
            val pId = matchPlayer?.id ?: starId
            val pName = matchPlayer?.name ?: starName
            val tpl = gamblingTemplates[abs(seasonYear * 7 + weekNumber + random.nextInt(100)) % gamblingTemplates.size]
            val isIllnessExit = tpl.first.contains("Illness", ignoreCase = true)
            val mins = if (isIllnessExit) 2 else 31
            val pts = if (isIllnessExit) 0 else 6
            val tovs = if (isIllnessExit) 1 else 6
            val ftSummary = if (tpl.first.contains("FT", ignoreCase = true)) "1-6 FT (Q4 0-4)" else "0-2 FT"
            val flagged = if (isIllnessExit) {
                "2 MIN played -> abrupt illness exit after tip; prop unders settled +1,600%"
            } else {
                "$tovs TOV / $ftSummary in ${tpl.second}; unusual spread swing"
            }
            val anomaly = GamblingBoxScoreAnomaly(
                id = "anom_y${seasonYear}_w${weekNumber}_${pId}",
                matchId = targetMatch?.id ?: "synth_integrity_w${weekNumber}_y$seasonYear",
                matchupTitle = targetMatch?.let { "${it.awayTeamId} @ ${it.homeTeamId}" }
                    ?: "${secondaryTeam.nickname} @ ${matchTeam.nickname}",
                seasonYear = seasonYear,
                weekNumber = weekNumber,
                suspectPlayerId = pId,
                suspectPlayerName = pName,
                suspectTeamId = matchTeam.id,
                suspectTeamName = matchTeam.teamFullName,
                anomalyTypeLabel = tpl.first,
                periodWindowLabel = tpl.second,
                marketSignalLabel = tpl.third,
                minutesPlayed = mins,
                pointsScored = pts,
                turnoversRecorded = tovs,
                freeThrowsSummary = ftSummary,
                flaggedMetricSummary = flagged,
                forensicNote = "$pName ($sportType) flagged by integrity telemetry in ${tpl.second}: $flagged."
            )
            injectedAnomaly = anomaly
            nextAnomalies = (listOf(anomaly) + state.gamblingAnomalies).distinctBy { it.id }.take(12)
        }

        val isDisaster = arcType == CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY
        val (act1Summary, act2Summary, act3Summary, headline) = when (arcType) {
            CrisisDirectorArcType.BRAWL_IN_THE_STANDS -> listOf(
                "During ${primaryTeam.teamFullName} vs ${secondaryTeam.teamFullName}, $starName charged into lower-bowl seating, sparking a televised melee with multiple fan injuries.",
                "Security footage loops nonstop across cable networks. Union attorneys challenge immediate bans while arena operators demand stronger deterrence.",
                "Final sentencing and league-wide arena alcohol rules must balance player discipline, union peace, and matchday safety."
            ).let { Quad(it[0], it[1], it[2], "CRISIS DIRECTOR (ACT I): Brawl in the Stands erupts at ${primaryTeam.cityName} involving $starName!") }

            CrisisDirectorArcType.SPORTS_GAMBLING_SCANDAL -> listOf(
                "Integrity monitors flagged suspicious wagering patterns tied to ${injectedAnomaly?.suspectPlayerName ?: starName}: '${injectedAnomaly?.anomalyTypeLabel}' (${injectedAnomaly?.flaggedMetricSummary}).",
                "Box-score forensics isolate ${injectedAnomaly?.periodWindowLabel} irregularities (${injectedAnomaly?.marketSignalLabel}). Inspectors prepare evidence.",
                "Issue the definitive integrity sentence: Lifetime Ban, 1-Year Ban, or a League-Wide Prop-Bet Ban."
            ).let { Quad(it[0], it[1], it[2], "INTEGRITY ALERT (ACT I): Box-score anomaly detected for ${injectedAnomaly?.suspectPlayerName ?: starName} (${injectedAnomaly?.anomalyTypeLabel})!") }

            CrisisDirectorArcType.SCORCHED_EARTH_PODCAST -> listOf(
                "Veteran star $starName (${primaryTeam.teamFullName}) torched Coach ${primaryTeam.headCoach.name} on a viral 90-minute podcast, exposing locker-room fractures.",
                "${primaryTeam.teamFullName} security barred $starName from the practice facility this morning, prompting an immediate Union lock-out grievance.",
                "Halftime mayhem: barred from the bench, $starName is texting the live national TV broadcast booth mocking ${primaryTeam.headCoach.name}!"
            ).let { Quad(it[0], it[1], it[2], "LOCKER ROOM MELTDOWN (ACT I): $starName blasts Coach ${primaryTeam.headCoach.name} on scorched-earth podcast!") }

            CrisisDirectorArcType.MIDNIGHT_MOVING_VANS -> listOf(
                "Breaking at 2:15 AM: moving vans packed ${primaryTeam.teamFullName}'s offices and fled ${primaryTeam.cityName} overnight for $destCityName without Board approval!",
                "${primaryTeam.cityName} filed an emergency injunction seeking the historic '${primaryTeam.nickname}' nickname, banners, and colors while the owner rebrands in $destCityName.",
                "Senate Commerce leaders summon you to testify on antitrust exemptions unless you commit to restoring top-flight pro sports to ${primaryTeam.cityName}."
            ).let { Quad(it[0], it[1], it[2], "MIDNIGHT MOVING VANS (ACT I): Rogue owner packs ${primaryTeam.teamFullName} overnight bound for $destCityName!") }

            CrisisDirectorArcType.RARE_DISASTER_MEDICAL_EMERGENCY -> listOf(
                "A solemn player medical emergency struck ${primaryTeam.teamFullName} involving $starName. Activate Solemn League Protocol immediately and mute sensational tabloid headlines.",
                "With ${primaryTeam.teamFullName}'s active rotation depleted by the emergency, clubs must choose whether to convene a Rare Disaster Draft (top-5 protected) or issue emergency exceptions.",
                "Establish permanent league-wide medical screening, cardiac safeguards, and catastrophic family support before resuming standard coverage."
            ).let { Quad(it[0], it[1], it[2], "SOLEMN LEAGUE PROTOCOL: Medical emergency strikes ${primaryTeam.cityName} — tabloid headlines muted.") }
        }

        val arc = ActiveCrisisDirectorArc(
            id = "cd_${arcType.name.lowercase()}_y${seasonYear}_w$weekNumber",
            arcType = arcType,
            currentStage = 1,
            startedYear = seasonYear,
            startedWeek = weekNumber,
            targetFranchiseId = primaryTeam.id,
            targetFranchiseName = primaryTeam.teamFullName,
            secondaryFranchiseId = secondaryTeam.id,
            secondaryFranchiseName = secondaryTeam.teamFullName,
            targetPlayerId = injectedAnomaly?.suspectPlayerId ?: starId,
            targetPlayerName = injectedAnomaly?.suspectPlayerName ?: starName,
            destinationCityId = destCityId,
            destinationCityName = destCityName,
            vacatedCityId = primaryTeam.cityId,
            vacatedCityName = primaryTeam.cityName,
            heritageNicknameRetained = primaryTeam.nickname,
            relocatedNewNickname = destNickname,
            headline = headline,
            act1Summary = act1Summary,
            act2Summary = act2Summary,
            act3Summary = act3Summary,
            gamblingAnomaly = injectedAnomaly,
            isSolemnProtocolActive = isDisaster
        )

        val nextState = state.copy(
            activeArc = arc,
            isSolemnMedicalProtocolActive = state.isSolemnMedicalProtocolActive || isDisaster,
            solemnProtocolHeadline = if (isDisaster) {
                "SOLEMN PROTOCOL ACTIVE: Tabloid headlines muted in respect for ${primaryTeam.teamFullName} & $starName."
            } else state.solemnProtocolHeadline,
            solemnProtocolSeasonYear = if (isDisaster) seasonYear else state.solemnProtocolSeasonYear,
            solemnProtocolStartWeek = if (isDisaster) weekNumber else state.solemnProtocolStartWeek,
            gamblingAnomalies = nextAnomalies,
            lastHeadline = headline
        )
        return nextState to headline
    }

    fun choicesForStage(arc: ActiveCrisisDirectorArc): List<CrisisDirectorChoiceId> =
        CrisisDirectorChoiceId.entries.filter {
            it.arcType == arc.arcType && it.stageNumber == arc.currentStage
        }

    fun resolveChoice(
        state: CrisisDirectorState,
        choice: CrisisDirectorChoiceId,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        unionAgreement: LaborUnionAgreement,
        fanSentimentState: FanSentimentState,
        freeAgentPool: List<FreeAgentPlayer>,
        seasonPlayedMatches: List<GameMatch>,
        pendingExpansionRequests: List<ExpansionRequest>,
        activeBroadcast: BroadcastContract,
        activeSponsorship: ActiveLeagueSponsorship,
        seasonYear: Int,
        weekNumber: Int,
        sportType: SportType,
        leagueName: String
    ): CrisisDirectorResolutionOutcome {
        val arc = state.activeArc
        if (arc == null || choice.arcType != arc.arcType || choice.stageNumber != arc.currentStage) {
            return CrisisDirectorResolutionOutcome(
                success = false,
                completedArc = false,
                updatedState = state,
                updatedFranchises = franchises,
                updatedCities = cities,
                updatedUnion = unionAgreement,
                updatedFanSentiment = fanSentimentState,
                updatedFreeAgentPool = freeAgentPool,
                updatedSeasonPlayedMatches = seasonPlayedMatches,
                updatedPendingExpansionRequests = pendingExpansionRequests,
                headline = "No matching Crisis Director act available."
            )
        }

        var nextFranchises = franchises
        var nextCities = cities
        var nextUnion = unionAgreement
        var nextFreeAgents = freeAgentPool
        var nextPlayedMatches = seasonPlayedMatches
        var nextExpansionRequests = pendingExpansionRequests
        var nextState = state

        var cashDelta = 0L
        var ownerDelta = 0
        var integrityDelta = 0
        var sponsorDelta = 0
        var unionDelta = 0
        var casualDelta = 0
        var dieHardDelta = 0
        var headline = ""

        when (choice) {
            // c) Brawl in the Stands
            CrisisDirectorChoiceId.BRAWL_A1_INDEFINITE_HOLD -> {
                integrityDelta = 4; ownerDelta = 3; unionDelta = -6
                nextFranchises = suspendPlayerOnTeam(nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, 2)
                headline = "BRAWL ACT I: Placed ${arc.targetPlayerName} on indefinite hold pending tribunal."
            }
            CrisisDirectorChoiceId.BRAWL_A1_COOLING_OFF_FINE -> {
                cashDelta = -3L; unionDelta = 4; integrityDelta = -2
                headline = "BRAWL ACT I: Ordered 2-game cooling-off review & \$3M arena security audit."
            }
            CrisisDirectorChoiceId.BRAWL_A2_PUBLIC_CONDEMNATION -> {
                ownerDelta = 5; integrityDelta = 3; unionDelta = -8; casualDelta = -4
                headline = "BRAWL ACT II: Commissioner issued zero-tolerance press condemnation."
            }
            CrisisDirectorChoiceId.BRAWL_A2_JOINT_SECURITY_SUMMIT -> {
                cashDelta = -5L; unionDelta = 4; dieHardDelta = 4
                headline = "BRAWL ACT II: Joint Union-Arena Security Compact ratified (-\$5M)."
            }
            CrisisDirectorChoiceId.BRAWL_A3_SEASON_BAN -> {
                integrityDelta = 12; ownerDelta = 6; unionDelta = -14; casualDelta = -6
                nextFranchises = suspendPlayerOnTeam(nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, 18)
                headline = "BRAWL VERDICT: ${arc.targetPlayerName} handed full Season Ban (+12 Integrity, -14 Union)."
            }
            CrisisDirectorChoiceId.BRAWL_A3_NEUTRAL_ARBITRATION -> {
                unionDelta = 6; integrityDelta = 4; ownerDelta = -3
                nextFranchises = suspendPlayerOnTeam(nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, 5)
                headline = "BRAWL VERDICT: Neutral arbitration sets 5-game suspension (+6 Union, +4 Integrity)."
            }
            CrisisDirectorChoiceId.BRAWL_A3_ARENA_ALCOHOL_CUTOFFS -> {
                cashDelta = -8L; dieHardDelta = 10; integrityDelta = 8; unionDelta = 4
                headline = "BRAWL VERDICT: Enacted league-wide Arena Alcohol Cutoffs (-\$8M concessions, +10 Die-Hard)."
            }

            // d) Sports Gambling Scandal
            CrisisDirectorChoiceId.GAMBLE_A1_FREEZE_AND_AUDIT -> {
                cashDelta = -4L; integrityDelta = 6; unionDelta = -5
                arc.gamblingAnomaly?.let { anom ->
                    nextPlayedMatches = annotateMatchWithAnomaly(nextPlayedMatches, anom)
                }
                headline = "GAMBLING AUDIT (ACT I): Froze ${arc.targetPlayerName} and subpoenaed betting telemetry logs."
            }
            CrisisDirectorChoiceId.GAMBLE_A1_QUIET_REVIEW -> {
                cashDelta = -1L; unionDelta = 3; integrityDelta = -4
                arc.gamblingAnomaly?.let { anom ->
                    nextPlayedMatches = annotateMatchWithAnomaly(nextPlayedMatches, anom)
                }
                headline = "GAMBLING AUDIT (ACT I): Launched quiet internal review of ${arc.targetPlayerName}'s box-score split."
            }
            CrisisDirectorChoiceId.GAMBLE_A2_PUBLIC_DOSSIER -> {
                integrityDelta = 8; dieHardDelta = 6; casualDelta = -6; ownerDelta = -4
                headline = "GAMBLING AUDIT (ACT II): Released forensic box-score dossier exposing ${arc.gamblingAnomaly?.anomalyTypeLabel ?: "stat manipulation"}."
            }
            CrisisDirectorChoiceId.GAMBLE_A2_SEALED_TRIBUNAL -> {
                ownerDelta = 5; dieHardDelta = -6; integrityDelta = -3
                headline = "GAMBLING AUDIT (ACT II): Sealed tribunal sparks fan skepticism over box-score anomalies."
            }
            CrisisDirectorChoiceId.GAMBLE_A3_LIFETIME_BAN -> {
                integrityDelta = 18; dieHardDelta = 10; sponsorDelta = 6; unionDelta = -12
                nextFranchises = suspendPlayerOnTeam(
                    nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, games = 999, banPermanently = true, seasonYear = seasonYear
                )
                nextState = nextState.copy(permanentlyBannedPlayerIds = nextState.permanentlyBannedPlayerIds + arc.targetPlayerId)
                headline = "INTEGRITY VERDICT: ${arc.targetPlayerName} receives LIFETIME BAN (+18 Integrity, +10 Die-Hard)."
            }
            CrisisDirectorChoiceId.GAMBLE_A3_ONE_YEAR_BAN -> {
                integrityDelta = 6; unionDelta = 4; dieHardDelta = -4
                nextFranchises = suspendPlayerOnTeam(
                    nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, games = 20
                )
                headline = "INTEGRITY VERDICT: ${arc.targetPlayerName} suspended 1 full season (+6 Integrity, +4 Union)."
            }
            CrisisDirectorChoiceId.GAMBLE_A3_PROP_BET_BAN -> {
                cashDelta = -12L; integrityDelta = 14; unionDelta = 8; sponsorDelta = 6; ownerDelta = -5
                nextFranchises = suspendPlayerOnTeam(
                    nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, games = 8
                )
                headline = "INTEGRITY VERDICT: Nationwide Prop-Bet Ban enacted across sportsbook partners (-\$12M, +14 Integrity)."
            }

            // e) Scorched-Earth Podcast Meltdown
            CrisisDirectorChoiceId.PODCAST_A1_FINE_MEDIA_GAG -> {
                unionDelta = -6; ownerDelta = 3
                headline = "PODCAST ACT I: Fined ${arc.targetPlayerName} for coach-bashing podcast (+3 Owners, -6 Union)."
            }
            CrisisDirectorChoiceId.PODCAST_A1_TEAM_MEDIATION -> {
                cashDelta = -2L; unionDelta = 3; ownerDelta = -3
                headline = "PODCAST ACT I: Brokered emergency coach-star mediation session."
            }
            CrisisDirectorChoiceId.PODCAST_A2_UPHOLD_FACILITY_BAR -> {
                unionDelta = -10; ownerDelta = 5
                nextFranchises = suspendPlayerOnTeam(nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, 4)
                headline = "PODCAST ACT II: Upheld team decision barring ${arc.targetPlayerName} from facility."
            }
            CrisisDirectorChoiceId.PODCAST_A2_FORCE_REINSTATEMENT -> {
                unionDelta = 8; ownerDelta = -8
                headline = "PODCAST ACT II: Reinstated ${arc.targetPlayerName} under league probation (-8 Owners)."
            }
            CrisisDirectorChoiceId.PODCAST_A3_MANDATE_TRADE_AMNESTY -> {
                integrityDelta = 6; dieHardDelta = 5; casualDelta = -4
                val moved = movePlayerToFreeAgency(nextFranchises, nextFreeAgents, arc.targetFranchiseId, arc.targetPlayerId)
                nextFranchises = moved.first
                nextFreeAgents = moved.second
                headline = "PODCAST VERDICT: Live TV booth texts force immediate roster exit — ${arc.targetPlayerName} enters Free Agency."
            }
            CrisisDirectorChoiceId.PODCAST_A3_SUSPEND_WITHOUT_PAY -> {
                ownerDelta = 8; integrityDelta = 6; unionDelta = -10
                nextFranchises = suspendPlayerOnTeam(nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, 6)
                headline = "PODCAST VERDICT: 6-game unpaid conduct suspension after ${arc.targetPlayerName}'s live TV booth texts."
            }
            CrisisDirectorChoiceId.PODCAST_A3_BACK_STAR_REPLACE_COACH -> {
                unionDelta = 10; casualDelta = 6; ownerDelta = -12
                nextFranchises = nextFranchises.map { team ->
                    if (team.id == arc.targetFranchiseId) {
                        val freshCoach = team.headCoach.copy(
                            name = "Interim Coach Vance",
                            scheme = CoachingScheme.PLAYER_DEVELOPER,
                            reputation = (team.headCoach.reputation + 2).coerceIn(65, 95)
                        )
                        team.copy(headCoach = freshCoach, teamMorale = (team.teamMorale + 6).coerceIn(20, 99))
                    } else team
                }
                headline = "PODCAST VERDICT: Backed superstar ${arc.targetPlayerName}; ${arc.targetFranchiseName} names new head coach (-12 Owners)."
            }

            // f) Midnight Moving Vans
            CrisisDirectorChoiceId.VANS_A1_EMERGENCY_INJUNCTION -> {
                cashDelta = -6L; dieHardDelta = 8; ownerDelta = -10
                headline = "MOVING VANS ACT I: Filed court injunction halting overnight asset strip in ${arc.vacatedCityName}."
            }
            CrisisDirectorChoiceId.VANS_A1_ROGUE_FINE -> {
                cashDelta = 15L; casualDelta = -6; dieHardDelta = -8; ownerDelta = -6
                headline = "MOVING VANS ACT I: Levied \$15M unauthorized-move penalty against ${arc.targetFranchiseName}."
            }
            CrisisDirectorChoiceId.VANS_A2_HERITAGE_NAME_SPLIT -> {
                dieHardDelta = 14; integrityDelta = 10; ownerDelta = -6
                nextFranchises = nextFranchises.map { team ->
                    if (team.id == arc.targetFranchiseId) {
                        team.copy(
                            cityId = arc.destinationCityId,
                            cityName = arc.destinationCityName,
                            nickname = arc.relocatedNewNickname,
                            relocationCount = team.relocationCount + 1
                        )
                    } else team
                }
                nextCities = nextCities.map { city ->
                    when (city.id) {
                        arc.destinationCityId -> city.copy(hasFranchise = true)
                        arc.vacatedCityId -> city.copy(hasFranchise = false)
                        else -> city
                    }
                }
                nextState = nextState.copy(
                    heritageRetainedNameByCityId = nextState.heritageRetainedNameByCityId +
                        (arc.vacatedCityId to arc.heritageNicknameRetained)
                )
                headline = "HERITAGE NAME SPLIT: ${arc.vacatedCityName} retains '${arc.heritageNicknameRetained}' heritage & titles; relocated club rebrands as ${arc.destinationCityName} ${arc.relocatedNewNickname}!"
            }
            CrisisDirectorChoiceId.VANS_A2_ALLOW_FULL_TRANSFER -> {
                ownerDelta = 8; dieHardDelta = -14; integrityDelta = -6
                nextFranchises = nextFranchises.map { team ->
                    if (team.id == arc.targetFranchiseId) {
                        team.copy(
                            cityId = arc.destinationCityId,
                            cityName = arc.destinationCityName,
                            relocationCount = team.relocationCount + 1
                        )
                    } else team
                }
                nextCities = nextCities.map { city ->
                    when (city.id) {
                        arc.destinationCityId -> city.copy(hasFranchise = true)
                        arc.vacatedCityId -> city.copy(hasFranchise = false)
                        else -> city
                    }
                }
                headline = "MOVING VANS ACT II: Allowed owner to keep '${arc.heritageNicknameRetained}' identity in ${arc.destinationCityName} (-14 Die-Hard)."
            }
            CrisisDirectorChoiceId.VANS_A3_CONGRESSIONAL_EXPANSION_PROMISE -> {
                cashDelta = -10L; integrityDelta = 12; dieHardDelta = 10; casualDelta = 6
                nextState = nextState.copy(
                    congressionalExpansionPromiseCityId = arc.vacatedCityId,
                    congressionalExpansionPromiseCityName = arc.vacatedCityName
                )
                val restoredCity = nextCities.firstOrNull { it.id == arc.vacatedCityId }
                if (restoredCity != null && nextExpansionRequests.none { it.city.id == restoredCity.id }) {
                    val currentReach = nextCities.filter { it.hasFranchise }.sumOf { it.populationMillions }
                    val req = ExpansionRequestEngine.buildRequestForCity(
                        city = restoredCity.copy(hasFranchise = false),
                        franchises = nextFranchises,
                        activeBroadcast = activeBroadcast,
                        activeSponsorship = activeSponsorship,
                        currentMarketReachMillions = currentReach,
                        seasonYear = seasonYear,
                        week = weekNumber
                    ).copy(
                        proposedNickname = nextState.heritageRetainedNameByCityId[restoredCity.id]
                            ?: arc.heritageNicknameRetained
                    )
                    nextExpansionRequests = listOf(req) + nextExpansionRequests
                }
                headline = "CONGRESSIONAL PROMISE: Guaranteed priority expansion return to ${arc.vacatedCityName} preserving '${arc.heritageNicknameRetained}' heritage!"
            }
            CrisisDirectorChoiceId.VANS_A3_ANTITRUST_LOBBYING_FUND -> {
                cashDelta = -18L; ownerDelta = 6; dieHardDelta = -6
                headline = "MOVING VANS VERDICT: \$18M antitrust settlement closed inquiry without expansion pledge."
            }

            // h) Rare Disaster Draft & Player Medical Emergency
            CrisisDirectorChoiceId.DISASTER_A1_SOLEMN_PROTOCOL -> {
                cashDelta = -5L; dieHardDelta = 14; integrityDelta = 12; unionDelta = 10
                nextState = nextState.copy(
                    isSolemnMedicalProtocolActive = true,
                    solemnProtocolHeadline = "SOLEMN PROTOCOL: Tabloid headlines muted for ${arc.targetFranchiseName} & ${arc.targetPlayerName}."
                )
                headline = "SOLEMN PROTOCOL: Suspended showcase coverage and muted all tabloid headlines (+14 Die-Hard, +12 Integrity)."
            }
            CrisisDirectorChoiceId.DISASTER_A1_MEMORIAL_PAUSE -> {
                cashDelta = -8L; casualDelta = 12; dieHardDelta = 14; unionDelta = 12
                nextState = nextState.copy(
                    isSolemnMedicalProtocolActive = true,
                    solemnProtocolHeadline = "72-HOUR SOLEMN PAUSE: Tabloid headlines muted while medical aid mobilizes for ${arc.targetPlayerName}."
                )
                headline = "SOLEMN PAUSE: League paused 72h & muted tabloid press for ${arc.targetPlayerName}'s recovery (-\$8M aid)."
            }
            CrisisDirectorChoiceId.DISASTER_A2_CONVENE_DISASTER_DRAFT -> {
                integrityDelta = 6; unionDelta = 8
                val drafted = executeRareDisasterDraft(nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, weekNumber, sportType)
                nextFranchises = drafted.first
                headline = "RARE DISASTER DRAFT: Protected top-5 per club; ${arc.targetFranchiseName} drafted ${drafted.second.joinToString(", ")}."
            }
            CrisisDirectorChoiceId.DISASTER_A2_MEDICAL_CAP_EXCEPTION -> {
                cashDelta = -10L; unionDelta = 8
                val signed = replenishFromFreeAgents(nextFranchises, nextFreeAgents, arc.targetFranchiseId)
                nextFranchises = signed.first
                nextFreeAgents = signed.second
                headline = "MEDICAL EXCEPTION: Issued \$10M Disabled Player Relief and signed emergency free agents for ${arc.targetFranchiseName}."
            }
            CrisisDirectorChoiceId.DISASTER_A3_LIFESAVING_TRUST -> {
                cashDelta = -6L; integrityDelta = 15; unionDelta = 12; dieHardDelta = 10
                headline = "SOLEMN PROTOCOL HONORS: Permanent Cardiac/Medical Screening Trust established for players (-\$6M)."
            }
            CrisisDirectorChoiceId.DISASTER_A3_CATASTROPHIC_INSURANCE -> {
                cashDelta = -3L; integrityDelta = 8; ownerDelta = 8; unionDelta = 6
                headline = "SOLEMN PROTOCOL HONORS: Joint Owner-Union Catastrophic Medical Insurance Pool ratified."
            }
        }

        // Apply sentiment, union, and franchise morale impacts cleanly
        nextUnion = nextUnion.copy(
            unionSatisfaction = (nextUnion.unionSatisfaction + unionDelta).coerceIn(5, 100),
            strikeRisk = (nextUnion.strikeRisk - (unionDelta / 2)).coerceIn(0, 95)
        )
        val sentimentMorph = (casualDelta + dieHardDelta) / 2
        if (sentimentMorph != 0 || ownerDelta != 0) {
            nextFranchises = nextFranchises.map { team ->
                team.copy(
                    fanMorale = (team.fanMorale + casualDelta).coerceIn(5, 100),
                    fanLoyalty = (team.fanLoyalty + dieHardDelta).coerceIn(5, 100),
                    ownership = team.ownership.copy(
                        ownerApproval = (team.ownership.ownerApproval + ownerDelta).coerceIn(5, 100)
                    )
                )
            }
        }

        val updatedSentiment = FanSentimentEngine.recordDecisionReaction(
            currentState = fanSentimentState,
            category = FanDecisionCategory.CRISIS_RULING,
            decisionTitle = "${arc.arcType.title} (Act ${arc.currentStage})",
            decisionSummary = headline,
            casualDelta = casualDelta,
            dieHardDelta = dieHardDelta,
            franchiseName = arc.targetFranchiseName,
            cityName = arc.vacatedCityName.ifBlank { "League-Wide" },
            sportType = sportType,
            seasonYear = seasonYear,
            weekNumber = weekNumber,
            muteTabloidHeadlines = nextState.shouldMuteTabloidHeadlines
        )

        val isFinalStage = arc.currentStage >= 3
        val updatedArc = if (isFinalStage) null else arc.copy(
            currentStage = arc.currentStage + 1,
            chosenHistory = arc.chosenHistory + choice
        )
        val updatedLogs = if (isFinalStage) {
            (listOf(
                CrisisDirectorLogEntry(
                    id = arc.id,
                    arcType = arc.arcType,
                    seasonYear = seasonYear,
                    weekNumber = weekNumber,
                    summary = headline,
                    integrityDelta = integrityDelta,
                    cashDeltaMillions = cashDelta
                )
            ) + nextState.resolvedLogs).take(30)
        } else nextState.resolvedLogs

        val completedYears = if (isFinalStage) {
            nextState.completedArcYears + (arc.arcType.name to seasonYear)
        } else nextState.completedArcYears

        nextState = nextState.copy(
            activeArc = updatedArc,
            completedArcYears = completedYears,
            resolvedLogs = updatedLogs,
            lastHeadline = headline
        )

        return CrisisDirectorResolutionOutcome(
            success = true,
            completedArc = isFinalStage,
            updatedState = nextState,
            updatedFranchises = nextFranchises,
            updatedCities = nextCities,
            updatedUnion = nextUnion,
            updatedFanSentiment = updatedSentiment,
            updatedFreeAgentPool = nextFreeAgents,
            updatedSeasonPlayedMatches = nextPlayedMatches,
            updatedPendingExpansionRequests = nextExpansionRequests,
            cashDeltaMillions = cashDelta,
            ownerApprovalDelta = ownerDelta,
            integrityDelta = integrityDelta,
            sponsorTrustDelta = sponsorDelta,
            headline = headline
        )
    }

    private fun suspendPlayerOnTeam(
        franchises: List<Franchise>,
        teamId: String,
        playerId: String,
        games: Int,
        banPermanently: Boolean = false,
        seasonYear: Int = 2026
    ): List<Franchise> = franchises.map { team ->
        if (team.id != teamId) team
        else {
            val updatedRoster = team.roster.map { rp ->
                if (rp.id == playerId) {
                    rp.copy(
                        suspendedGamesRemaining = maxOf(rp.suspendedGamesRemaining, games),
                        isRetired = rp.isRetired || banPermanently,
                        retiredYear = if (banPermanently) (rp.retiredYear ?: seasonYear) else rp.retiredYear,
                        isStarter = if (banPermanently) false else rp.isStarter
                    )
                } else rp
            }
            team.copy(roster = updatedRoster)
        }
    }

    private fun movePlayerToFreeAgency(
        franchises: List<Franchise>,
        pool: List<FreeAgentPlayer>,
        teamId: String,
        playerId: String
    ): Pair<List<Franchise>, List<FreeAgentPlayer>> {
        var departed: RosterPlayer? = null
        val updatedTeams = franchises.map { team ->
            if (team.id != teamId) team
            else {
                val target = team.roster.firstOrNull { it.id == playerId }
                if (target != null) {
                    departed = target
                    val remaining = team.roster.filterNot { it.id == playerId }
                    team.copy(
                        roster = remaining,
                        annualPayrollMillions = (team.annualPayrollMillions - target.salaryMillions).coerceAtLeast(18L)
                    )
                } else team
            }
        }
        val movedFa = departed?.let { rp ->
            val clubName = franchises.firstOrNull { it.id == teamId }?.teamFullName ?: "Former Club"
            FreeAgentPlayer(
                id = "fa_podcast_${rp.id}",
                name = rp.name,
                position = rp.position,
                overallRating = rp.overallRating,
                age = rp.age,
                archetype = "Veteran Trade Demand",
                experienceYears = (rp.age - 19).coerceAtLeast(1),
                askingSalaryMillions = rp.salaryMillions.coerceAtLeast(4L),
                preferredYears = 2,
                formerFranchiseName = clubName,
                bioTag = "Scorched-earth trade demand departure from $clubName."
            )
        }
        val nextPool = if (movedFa != null) listOf(movedFa) + pool else pool
        return updatedTeams to nextPool
    }

    private fun executeRareDisasterDraft(
        franchises: List<Franchise>,
        strickenTeamId: String,
        strickenPlayerId: String,
        weekNumber: Int,
        sportType: SportType
    ): Pair<List<Franchise>, List<String>> {
        val draftedNames = mutableListOf<String>()
        val donorAdditions = mutableListOf<RosterPlayer>()
        var updatedTeams = franchises.map { team ->
            if (team.id == strickenTeamId) {
                // Mark stricken player unavailable/injured reserve
                val nextRoster = team.roster.map { rp ->
                    if (rp.id == strickenPlayerId) rp.copy(
                        activeInjury = PlayerInjury(
                            id = "solemn_med_${rp.id}_w$weekNumber",
                            type = InjuryType.ACHILLES_TEAR,
                            weeksRemaining = 24,
                            initialWeeks = 24,
                            sustainedWeek = weekNumber,
                            sustainedOpponent = "Solemn Medical Protocol",
                            gameContext = "Medical Emergency Reserve",
                            isOnInjuredReserve = true
                        ),
                        isStarter = false
                    ) else rp
                }
                team.copy(roster = nextRoster)
            } else if (donorAdditions.size < 3 && team.roster.size > 6) {
                // Top 5 players by rating remain protected; 6th+ unprotected contributor is eligible
                val sorted = team.roster.sortedByDescending { it.overallRating }
                val candidate = sorted.drop(5).firstOrNull()
                if (candidate != null) {
                    draftedNames.add(candidate.name)
                    donorAdditions.add(candidate.copy(franchiseId = strickenTeamId, isStarter = false))
                    team.copy(
                        roster = team.roster.filterNot { it.id == candidate.id },
                        annualPayrollMillions = (team.annualPayrollMillions - candidate.salaryMillions).coerceAtLeast(20L)
                    )
                } else team
            } else team
        }

        if (donorAdditions.isEmpty()) {
            donorAdditions.add(
                RosterPlayer(
                    id = "disaster_relief_${strickenTeamId}_1",
                    name = "Evan Callahan",
                    franchiseId = strickenTeamId,
                    position = if (sportType == SportType.SOCCER) "CM" else "SF",
                    overallRating = 77,
                    age = 25,
                    salaryMillions = 5L,
                    contractYearsRemaining = 2,
                    isStarter = true
                )
            )
            draftedNames.add("Evan Callahan")
        }

        updatedTeams = updatedTeams.map { team ->
            if (team.id != strickenTeamId) team
            else {
                val base = team.roster.size
                val indexed = donorAdditions.mapIndexed { i, rp ->
                    rp.copy(depthOrder = base + i, isStarter = i == 0)
                }
                val newRoster = team.roster + indexed
                team.copy(
                    roster = newRoster,
                    rosterRating = newRoster.map { it.overallRating }.average().toInt().coerceIn(55, 99),
                    annualPayrollMillions = team.annualPayrollMillions + indexed.sumOf { it.salaryMillions }
                )
            }
        }
        return updatedTeams to draftedNames
    }

    private fun replenishFromFreeAgents(
        franchises: List<Franchise>,
        pool: List<FreeAgentPlayer>,
        teamId: String
    ): Pair<List<Franchise>, List<FreeAgentPlayer>> {
        val signings = pool.take(2)
        if (signings.isEmpty()) return franchises to pool
        val signedIds = signings.map { it.id }.toSet()
        val updatedTeams = franchises.map { team ->
            if (team.id != teamId) team
            else {
                val additions = signings.mapIndexed { idx, fa ->
                    RosterPlayer(
                        id = "med_exc_${fa.id}",
                        name = fa.name,
                        franchiseId = team.id,
                        position = fa.position,
                        overallRating = fa.overallRating,
                        age = fa.age,
                        salaryMillions = fa.askingSalaryMillions.coerceAtMost(8L),
                        contractYearsRemaining = 2,
                        depthOrder = team.roster.size + idx,
                        isStarter = idx == 0
                    )
                }
                team.copy(roster = team.roster + additions)
            }
        }
        return updatedTeams to pool.filterNot { it.id in signedIds }
    }

    private fun annotateMatchWithAnomaly(
        matches: List<GameMatch>,
        anomaly: GamblingBoxScoreAnomaly
    ): List<GameMatch> = matches.map { m ->
        if (m.id != anomaly.matchId) m
        else {
            val box = m.boxScore ?: return@map m
            val patchRows = { rows: List<BoxScorePlayerStat> ->
                rows.map { p ->
                    if (p.playerId != anomaly.suspectPlayerId &&
                        !p.playerName.equals(anomaly.suspectPlayerName, ignoreCase = true)
                    ) p
                    else p.copy(
                        minutesOrToi = anomaly.minutesPlayed,
                        points = anomaly.pointsScored,
                        turnovers = anomaly.turnoversRecorded,
                        ftMade = if (anomaly.anomalyTypeLabel.contains("FT", ignoreCase = true)) 1 else p.ftMade,
                        ftAttempted = if (anomaly.anomalyTypeLabel.contains("FT", ignoreCase = true)) 6 else p.ftAttempted,
                        statSummary = "[ANOMALY: ${anomaly.anomalyTypeLabel}] ${anomaly.minutesPlayed} MIN • ${anomaly.pointsScored} PTS • ${anomaly.turnoversRecorded} TOV"
                    )
                }
            }
            val updatedBox = box.copy(
                awayPlayers = patchRows(box.awayPlayers),
                homePlayers = patchRows(box.homePlayers),
                offensiveModifierNote = listOfNotNull(
                    box.offensiveModifierNote.takeIf { it.isNotBlank() },
                    "INTEGRITY FLAG: ${anomaly.suspectPlayerName} — ${anomaly.anomalyTypeLabel} (${anomaly.periodWindowLabel})"
                ).joinToString(" • ")
            )
            m.copy(
                boxScore = updatedBox,
                highlightStory = "INTEGRITY ANOMALY: ${anomaly.suspectPlayerName} (${anomaly.flaggedMetricSummary})"
            )
        }
    }

    private data class Quad(val a: String, val b: String, val c: String, val d: String)
}
