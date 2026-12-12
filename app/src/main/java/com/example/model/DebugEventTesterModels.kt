package com.example.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Catalog of all 12 on-demand 3-Act Crisis Director & storyline triggers exposed in the
 * Debug & Event Tester Drawer.
 */
enum class DebugCrisisOption(
    val id: String,
    val label: String,
    val categoryBadge: String,
    val description: String
) {
    RSN_BANKRUPTCY(
        id = "rsn_bankruptcy",
        label = "RSN Cable Collapse",
        categoryBadge = "MEDIA",
        description = "Regional sports network payment default -> League App vs. Streamer sale."
    ),
    SNEAKER_REVOLT(
        id = "sneaker_revolt",
        label = "Star Shoe/Sponsor Ambush",
        categoryBadge = "SPONSOR",
        description = "Superstar covers official league logo -> Fine vs. carve-out vs. royalty pool."
    ),
    BRAWL_IN_STANDS(
        id = "brawl_in_stands",
        label = "Malice-Style Fan Brawl",
        categoryBadge = "SECURITY",
        description = "Player charges lower-bowl seating -> Season ban vs. arbitration vs. alcohol cutoffs."
    ),
    GAMBLING_SCANDAL(
        id = "gambling_scandal",
        label = "Combinatorial Scandal + Flagged Box Score Anomaly",
        categoryBadge = "INTEGRITY",
        description = "Suspicious betting spike + inspectable box-score anomaly -> Ban or prop-bet ban."
    ),
    SCORCHED_EARTH_PODCAST(
        id = "scorched_earth_podcast",
        label = "Veteran Star Podcast Meltdown & Facility Lockout",
        categoryBadge = "LOCKER ROOM",
        description = "Star torches head coach on viral podcast -> Facility bar -> Live TV booth texts."
    ),
    MIDNIGHT_RELOCATION(
        id = "midnight_relocation",
        label = "Midnight Moving Vans Escape",
        categoryBadge = "RELOCATION",
        description = "Rogue owner flees at 2 AM -> Heritage Name Split -> Congressional expansion promise."
    ),
    LEAGUE_RECEIVERSHIP(
        id = "league_receivership",
        label = "Seize a Bankrupt Team + Tick Conflict Meter",
        categoryBadge = "RECEIVERSHIP",
        description = "Assume emergency league ownership & manage 1-year conflictMeter tribunal risk."
    ),
    RETALIATION_POWDER_KEG(
        id = "retaliation_powder_keg",
        label = "Cheap Shot -> Rematch Sucker Punch",
        categoryBadge = "RIVALRY",
        description = "Preventable mid-season cheap hit before upcoming scheduled rematch."
    ),
    CHAMPIONSHIP_RIOTS(
        id = "championship_riots",
        label = "Post-Finals Civic Riots",
        categoryBadge = "FINALS",
        description = "Downtown riot fallout after Finals -> Relief fund, Mayor demand & host bids."
    ),
    EXTENDED_NETTING(
        id = "extended_netting",
        label = "Spectator Safety & Protective Netting",
        categoryBadge = "SAFETY",
        description = "Sport-adapted spectator injury -> Luxury box renewal pushback & arena retrofits."
    ),
    DISASTER_DRAFT(
        id = "disaster_draft",
        label = "Rare Contingency Draft",
        categoryBadge = "SOLEMN",
        description = "Solemn protocol muting tabloids + Top-5 protected Rare Contingency Disaster Draft."
    ),
    MEDICAL_EMERGENCY(
        id = "medical_emergency",
        label = "Live Broadcast Cardiac/Medical Crisis",
        categoryBadge = "SOLEMN",
        description = "On-air medical emergency activating Solemn League Protocol & player safety trust."
    ),
    REPLACEMENT_REFS(
        id = "replacement_refs",
        label = "Referee Lockout & Blown Call",
        categoryBadge = "OFFICIATING",
        description = "Ref union strike -> Prime-time blown call -> Centralized Replay Command Center."
    ),
    PARTY_YACHT_SCANDAL(
        id = "party_yacht_scandal",
        label = "Bye-Week Tabloid Scandal",
        categoryBadge = "TABLOID PR",
        description = "8 contender stars on luxury yacht -> Sponsor freeze -> Personal Conduct Policy."
    ),
    SUPERTEAM_TAMPERING(
        id = "superteam_tampering",
        label = "Free-Agency Collusion Coup",
        categoryBadge = "TAMPERING",
        description = "3 stars unite on pay cuts -> Fine $10M & strip 1st-round pick -> Supermax/2nd-Apron."
    ),
    PED_RECORD_SCANDAL(
        id = "ped_record_scandal",
        label = "PED Leak & Record-Book Taint",
        categoryBadge = "INTEGRITY",
        description = "Bio-lab raid names 18 stars -> Flag Career Card TAINTED & void record -> Blood passport."
    );

    companion object {
        fun fromId(id: String): DebugCrisisOption? =
            entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
    }
}

/**
 * Lightweight projection used to format the Debug State Inspector JSON cleanly.
 */
data class DebugStateInspectorInput(
    val leagueName: String,
    val sportType: SportType,
    val seasonYear: Int,
    val currentWeek: Int,
    val seasonPhase: SeasonPhase,
    val cashReservesMillions: Long,
    val seasonsCompleted: Int,
    val canAnnounceRetirement: Boolean,
    val ownerApprovalRating: Int,
    val smallMarketApproval: Int,
    val bigMarketApproval: Int,
    val unionSatisfaction: Int,
    val sponsorTrustScore: Int,
    val fanSentimentCasual: Int,
    val fanSentimentDieHard: Int,
    val leagueIntegrityScore: Int,
    val rivalLeague: RivalLeague,
    val endorsementCrisis: EndorsementCrisisState,
    val rsnCrisis: RsnCrisisState,
    val crisisDirectorState: CrisisDirectorState,
    val civicRiotCrisisState: CivicRiotCrisisState,
    val extendedNettingCrisisState: ExtendedNettingCrisisState,
    val retaliationCrisisState: RetaliationCrisisState,
    val receivershipState: LeagueReceivershipState,
    val internationalOperationsState: InternationalOperationsState,
    val activeDilemma: CommissionerDilemma?,
    val cbaYearsLeft: Int = 5,
    val lockoutState: LockoutState = LockoutState()
)

object DebugStateInspectorFormatter {

    fun buildInspectorJson(input: DebugStateInspectorInput): String {
        val root = JSONObject().apply {
            put("league", JSONObject().apply {
                put("name", input.leagueName)
                put("sport", input.sportType.name.lowercase())
                put("year", input.seasonYear)
                put("week", input.currentWeek)
                put("phase", input.seasonPhase.name)
                put("leagueCashMillions", input.cashReservesMillions)
                put("seasonsCompleted", input.seasonsCompleted)
                put("canAnnounceRetirement", input.canAnnounceRetirement)
                put("cbaYearsLeft", input.cbaYearsLeft)
            })
            put("lockoutState", JSONObject().apply {
                put("active", input.lockoutState.active)
                put("stage", input.lockoutState.stage)
                put("consecutiveCanceledSeasons", input.lockoutState.consecutiveCanceledSeasons)
            })
            put("activeCrisis", buildActiveCrisisJson(input))
            put("rivalLeague", JSONObject().apply {
                put("isActive", input.rivalLeague.isActive)
                put("name", input.rivalLeague.name)
                put("capitalMillions", input.rivalLeague.capital)
                put("hype", input.rivalLeague.hype)
                put("seasonsSurvived", input.rivalLeague.seasonsSurvived)
                put("highHypeSeasonsCount", input.rivalLeague.highHypeSeasonsCount)
                put("poachedPlayersCount", input.rivalLeague.poachedPlayers.size)
                put("hasResolvedAbsorptionEvent", input.rivalLeague.hasResolvedAbsorptionEvent)
                put("absorptionModalOpen", input.rivalLeague.activeAbsorptionNegotiation != null)
            })
            put("approvalMeters", JSONObject().apply {
                put("ownerApproval", input.ownerApprovalRating)
                put("smallMarketApproval", input.smallMarketApproval)
                put("bigMarketApproval", input.bigMarketApproval)
                put("unionSatisfaction", input.unionSatisfaction)
                put("sponsorTrust", input.sponsorTrustScore)
                put("fanSentimentCasual", input.fanSentimentCasual)
                put("fanSentimentDieHard", input.fanSentimentDieHard)
                put("leagueIntegrity", input.leagueIntegrityScore)
                val maxConflict = input.receivershipState.recordsByFranchiseId.values.maxOfOrNull { it.conflictMeter } ?: 0.0
                put("receivershipConflictMeter", maxConflict)
            })
            put("internationalEvents", JSONObject().apply {
                put("activeCurrencySqueeze", input.internationalOperationsState.activeCurrencySqueeze?.currencySummary ?: JSONObject.NULL)
                put("activeBorderDelay", input.internationalOperationsState.activeBorderDelayEvent?.matchupTitle ?: JSONObject.NULL)
            })
        }
        return root.toString(2)
    }

    private fun buildActiveCrisisJson(input: DebugStateInspectorInput): Any {
        val activeEntries = mutableListOf<JSONObject>()

        if (input.endorsementCrisis.isModalActive) {
            activeEntries.add(JSONObject().apply {
                put("id", "sneaker_revolt")
                put("stage", input.endorsementCrisis.stage)
                put("star", input.endorsementCrisis.starName)
                put("sponsor", input.endorsementCrisis.affectedSponsorName)
                put("summary", input.endorsementCrisis.lastSummary)
            })
        }
        if (input.rsnCrisis.isModalActive) {
            activeEntries.add(JSONObject().apply {
                put("id", "rsn_bankruptcy")
                put("stage", input.rsnCrisis.stage)
                put("affectedTeams", JSONArray(input.rsnCrisis.affectedTeamNames))
                put("summary", input.rsnCrisis.lastSummary)
            })
        }
        input.crisisDirectorState.activeArc?.let { arc ->
            activeEntries.add(JSONObject().apply {
                put("id", arc.arcType.name.lowercase())
                put("stage", arc.currentStage)
                put("targetFranchise", arc.targetFranchiseName)
                put("targetPlayer", arc.targetPlayerName)
                put("solemnProtocol", arc.isSolemnProtocolActive)
                put("headline", arc.headline)
            })
        }
        input.civicRiotCrisisState.activeCrisis?.let { riot ->
            activeEntries.add(JSONObject().apply {
                put("id", riot.id)
                put("stage", riot.stage)
                put("riotCity", riot.riotCity)
                put("isNeutralSite", riot.isNeutralSiteHostCity)
                put("summary", riot.finalsSummaryLabel)
            })
        }
        input.extendedNettingCrisisState.activeCrisis?.let { netting ->
            activeEntries.add(JSONObject().apply {
                put("id", netting.id)
                put("stage", netting.stage)
                put("victimTeam", netting.victimTeamName)
                put("hazard", netting.hazardText)
                put("narrative", netting.incidentNarrative)
            })
        }
        input.retaliationCrisisState.activeCrisis?.let { ret ->
            activeEntries.add(JSONObject().apply {
                put("id", ret.id)
                put("stage", ret.stage)
                put("prevented", ret.prevented)
                put("aggressorTeam", ret.aggressorTeamName)
                put("injuredStar", ret.injuredStarName)
                put("rematchGameId", ret.rematchGameId)
                put("rematchWeek", ret.rematchWeek)
            })
        }
        input.receivershipState.activeTakeoverCrisis?.let { rec ->
            val maxConflict = input.receivershipState.recordsByFranchiseId.values.maxOfOrNull { it.conflictMeter } ?: 0.0
            activeEntries.add(JSONObject().apply {
                put("id", "league_receivership")
                put("stage", 1)
                put("franchise", rec.franchiseName)
                put("conflictMeter", maxConflict)
                put("headline", rec.headline)
            })
        }
        input.receivershipState.activeTribunal?.let { trib ->
            activeEntries.add(JSONObject().apply {
                put("id", "receivership_tribunal")
                put("conflictMeter", trib.conflictMeterAtTrigger)
                put("headline", trib.triggerReasonHeadline)
            })
        }
        input.activeDilemma?.let { dil ->
            activeEntries.add(JSONObject().apply {
                put("id", "dilemma_${dil.id}")
                put("title", dil.title)
            })
        }

        return when (activeEntries.size) {
            0 -> JSONObject.NULL
            1 -> activeEntries.first()
            else -> JSONArray(activeEntries)
        }
    }
}
