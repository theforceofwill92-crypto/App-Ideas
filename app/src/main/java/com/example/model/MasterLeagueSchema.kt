package com.example.model

import kotlin.math.abs
import kotlin.random.Random

/**
 * Core Player Makeup pool selector controlling procedural player, rookie draft,
 * free-agent, and retirement name generation across the league.
 */
enum class PlayerMakeup(
    val displayName: String,
    val badge: String,
    val description: String
) {
    MEN(
        displayName = "Men",
        badge = "Men's Pool",
        description = "Procedural rosters, rookies & free agents drawn from the Men's player name pool."
    ),
    WOMEN(
        displayName = "Women",
        badge = "Women's Pool",
        description = "Procedural rosters, rookies & free agents drawn from the Women's player name pool."
    ),
    MIXED_COED(
        displayName = "Mixed Co-Ed",
        badge = "Mixed Co-Ed",
        description = "Integrated co-ed rosters, draft classes & free agents blending Men's and Women's pools."
    )
}

/**
 * Historical & futuristic league launch eras setting start year, salary cap,
 * Rival League threat, and continental/overseas conference activation.
 */
enum class StartingEra(
    val title: String,
    val startYear: Int,
    val initialSalaryCapMillions: Long,
    val initialCashReservesMillions: Long,
    val initialValuationMillions: Long,
    val startsWithActiveRivalLeague: Boolean,
    val overseasConferencesActive: Boolean,
    val broadcastPartnerName: String,
    val broadcastPayoutMillions: Long,
    val broadcastPlatform: BroadcastPlatform,
    val badgeSummary: String,
    val description: String
) {
    MERGER_WARS_1970S(
        title = "1970s Merger Wars",
        startYear = 1976,
        initialSalaryCapMillions = 12L,
        initialCashReservesMillions = 55L,
        initialValuationMillions = 140L,
        startsWithActiveRivalLeague = true,
        overseasConferencesActive = false,
        broadcastPartnerName = "National Primetime Syndicate",
        broadcastPayoutMillions = 14L,
        broadcastPlatform = BroadcastPlatform.FREE_TO_AIR,
        badgeSummary = "1976 • $12M Cap • Active Rival League",
        description = "Fierce 1976 territory wars with an insurgent Rival League poaching stars under a tight $12M cap."
    ),
    CABLE_BOOM_1990S(
        title = "1990s Cable Boom",
        startYear = 1995,
        initialSalaryCapMillions = 45L,
        initialCashReservesMillions = 75L,
        initialValuationMillions = 260L,
        startsWithActiveRivalLeague = false,
        overseasConferencesActive = false,
        broadcastPartnerName = "Coast-to-Coast Cable Sports",
        broadcastPayoutMillions = 38L,
        broadcastPlatform = BroadcastPlatform.LINEAR_CABLE,
        badgeSummary = "1995 • $45M Cap • Cable Boom",
        description = "Explosive 1995 regional cable rights & merchandising boom with a $45M salary cap."
    ),
    MODERN_STREAMING_ERA(
        title = "Modern Streaming Era",
        startYear = 2026,
        initialSalaryCapMillions = 150L,
        initialCashReservesMillions = 95L,
        initialValuationMillions = 420L,
        startsWithActiveRivalLeague = false,
        overseasConferencesActive = false,
        broadcastPartnerName = "Apex Sports Network (Linear Cable)",
        broadcastPayoutMillions = 85L,
        broadcastPlatform = BroadcastPlatform.GLOBAL_STREAMER,
        badgeSummary = "2026 • $150M Cap • Streaming Era",
        description = "Contemporary 2026 sports ecosystem fueled by $150M cap economics and global streaming wars."
    ),
    GLOBAL_SUPER_LEAGUE(
        title = "Global Super-League",
        startYear = 2035,
        initialSalaryCapMillions = 300L,
        initialCashReservesMillions = 140L,
        initialValuationMillions = 780L,
        startsWithActiveRivalLeague = false,
        overseasConferencesActive = true,
        broadcastPartnerName = "OmniWorld Hologram Network",
        broadcastPayoutMillions = 195L,
        broadcastPlatform = BroadcastPlatform.GLOBAL_STREAMER,
        badgeSummary = "2035 • $300M Cap • NA + Overseas Active",
        description = "2035 transcontinental super-league with $300M cap & North American + Overseas conferences active."
    );

    val luxuryTaxThresholdMillions: Long
        get() = (initialSalaryCapMillions * 1.20).toLong().coerceAtLeast(initialSalaryCapMillions + 3L)

    /**
     * Scales charter franchise payroll/revenue baseline relative to the Modern Era ($150M cap reference)
     * so contracts and cash flow sit realistically inside each era's cap structure.
     */
    val economicScaleFactor: Double
        get() = when (this) {
            MERGER_WARS_1970S -> 0.14
            CABLE_BOOM_1990S -> 0.48
            MODERN_STREAMING_ERA -> 1.0
            GLOBAL_SUPER_LEAGUE -> 2.15
        }
}

/**
 * Commissioner starting archetypes with explicit stakeholder & treasury modifiers.
 */
enum class CommissionerArchetype(
    val title: String,
    val ownerApprovalDelta: Int,
    val cashBonusMillions: Long,
    val unionHappinessDelta: Int,
    val fanSentimentDelta: Int,
    val sponsorTrustDelta: Int,
    val mappedBackground: CommissionerBackground,
    val badgeSummary: String,
    val accentColorHex: Long,
    val description: String
) {
    MEDIA_MOGUL(
        title = "Media Mogul",
        ownerApprovalDelta = 15,
        cashBonusMillions = 20L,
        unionHappinessDelta = -10,
        fanSentimentDelta = 0,
        sponsorTrustDelta = 0,
        mappedBackground = CommissionerBackground.MARKETING_MAVEN,
        badgeSummary = "+15 Owners • +$20M Cash • -10 Union",
        accentColorHex = 0xFFD4AF37L,
        description = "Rainmaker TV executive who enters with booming Board support and extra treasury reserves, though players distrust your focus on rights over labor."
    ),
    LABOR_DIPLOMAT(
        title = "Labor Diplomat",
        ownerApprovalDelta = -10,
        cashBonusMillions = 0L,
        unionHappinessDelta = 15,
        fanSentimentDelta = 10,
        sponsorTrustDelta = 0,
        mappedBackground = CommissionerBackground.FORMER_LEGEND,
        badgeSummary = "+15 Union • +10 Fans • -10 Owners",
        accentColorHex = 0xFF10B981L,
        description = "Respected players' negotiator who commands fierce union peace and fan admiration while keeping hawkish governors on edge."
    ),
    INTEGRITY_TRADITIONALIST(
        title = "Integrity Traditionalist",
        ownerApprovalDelta = 0,
        cashBonusMillions = 0L,
        unionHappinessDelta = 0,
        fanSentimentDelta = 10,
        sponsorTrustDelta = 15,
        mappedBackground = CommissionerBackground.ANTITRUST_ATTORNEY,
        badgeSummary = "+15 Sponsors • +10 Fans",
        accentColorHex = 0xFF06B6D4L,
        description = "Guardianship-first constitutionalist whose spotless compliance draws blue-chip sponsor trust and loyal supporters."
    )
}

/**
 * Setup payload emitted from the mobile-first New Game Setup Screen.
 */
data class NewGameSetupConfig(
    val commissionerName: String,
    val leagueName: String,
    val sportType: SportType,
    val playerMakeup: PlayerMakeup,
    val startingEra: StartingEra,
    val commissionerArchetype: CommissionerArchetype
)

/**
 * Persisted Hall of Commissioners record representing a saved or completed commissioner run.
 */
data class HallOfCommissionersEntry(
    val id: String,
    val commissionerName: String,
    val leagueName: String,
    val sportType: SportType,
    val playerMakeup: PlayerMakeup,
    val startingEra: StartingEra,
    val archetype: CommissionerArchetype,
    val startYear: Int,
    val endYear: Int,
    val currentWeek: Int,
    val seasonsServed: Int,
    val lastChampionName: String = "In Progress",
    val championshipsAwarded: Int = 0,
    val peakValuationMillions: Long,
    val finalCashMillions: Long,
    val legacyPoints: Int,
    val legacyTierTitle: String,
    val outcomeStatus: String,
    val savedAtTimestamp: Long = System.currentTimeMillis()
)

/**
 * Formal MASTER_LEAGUE_SCHEMA snapshot capturing the canonical core state store shape
 * for localStorage-style persistence and state synchronization.
 */
data class MasterLeagueSchemaSnapshot(
    val schemaVersion: Int = MASTER_LEAGUE_SCHEMA.VERSION,
    val runId: String,
    val commissionerName: String,
    val leagueName: String,
    val sportType: SportType,
    val playerMakeup: PlayerMakeup,
    val startingEra: StartingEra,
    val commissionerArchetype: CommissionerArchetype,
    val currentYear: Int,
    val currentWeek: Int,
    val totalWeeks: Int,
    val regularSeasonWeeks: Int,
    val seasonPhase: SeasonPhase,
    val salaryCapMillions: Long,
    val cashReservesMillions: Long,
    val leagueValuationMillions: Long,
    val ownerApprovalRating: Int,
    val unionSatisfaction: Int,
    val fanSentimentScore: Int,
    val sponsorTrustScore: Int,
    val enabledConferences: List<Conference>,
    val playoffSeriesFormat: PlayoffSeriesFormat,
    val rivalLeagueActive: Boolean,
    val franchisesCount: Int,
    val cbaYearsLeft: Int = 5,
    val lockoutState: LockoutState = LockoutState(),
    val updatedAtTimestamp: Long = System.currentTimeMillis()
)

object MASTER_LEAGUE_SCHEMA {
    const val VERSION = 1
    const val PREFS_NAME = "master_league_schema_local_store"
    const val KEY_ACTIVE_STATE = "master_league_schema_v1"
    const val KEY_HALL_OF_COMMISSIONERS = "hall_of_commissioners_v1"
    const val KEY_LEGACY_PLAQUES = "legacy_score_plaques_v1"

    val CORE_SECTIONS = listOf(
        "identity" to "Commissioner, League Name, Sport, Player Makeup, Era, Archetype",
        "calendar" to "Season Year, Current Week, Regular Season Length, Playoff Format",
        "economics" to "Salary Cap, Reserve Cash, Enterprise Valuation, Era Scale",
        "governance" to "Owner Approval, Union Happiness, Fan Sentiment, Sponsor Trust, CBA & Lockout",
        "topology" to "Enabled Conferences, Franchises, Active Rival League",
        "legacy" to "Hall of Commissioners Saved Runs"
    )

    fun extractSnapshot(
        runId: String,
        commissionerName: String,
        leagueName: String,
        sportType: SportType,
        playerMakeup: PlayerMakeup,
        startingEra: StartingEra,
        commissionerArchetype: CommissionerArchetype,
        currentYear: Int,
        currentWeek: Int,
        totalWeeks: Int,
        regularSeasonWeeks: Int,
        seasonPhase: SeasonPhase,
        salaryCapMillions: Long,
        cashReservesMillions: Long,
        leagueValuationMillions: Long,
        ownerApprovalRating: Int,
        unionSatisfaction: Int,
        fanSentimentScore: Int,
        sponsorTrustScore: Int,
        enabledConferences: Set<Conference>,
        playoffSeriesFormat: PlayoffSeriesFormat,
        rivalLeagueActive: Boolean,
        franchisesCount: Int,
        cbaYearsLeft: Int = 5,
        lockoutState: LockoutState = LockoutState()
    ): MasterLeagueSchemaSnapshot = MasterLeagueSchemaSnapshot(
        schemaVersion = VERSION,
        runId = runId,
        commissionerName = commissionerName,
        leagueName = leagueName,
        sportType = sportType,
        playerMakeup = playerMakeup,
        startingEra = startingEra,
        commissionerArchetype = commissionerArchetype,
        currentYear = currentYear,
        currentWeek = currentWeek,
        totalWeeks = totalWeeks,
        regularSeasonWeeks = regularSeasonWeeks,
        seasonPhase = seasonPhase,
        salaryCapMillions = salaryCapMillions,
        cashReservesMillions = cashReservesMillions,
        leagueValuationMillions = leagueValuationMillions,
        ownerApprovalRating = ownerApprovalRating,
        unionSatisfaction = unionSatisfaction,
        fanSentimentScore = fanSentimentScore,
        sponsorTrustScore = sponsorTrustScore,
        enabledConferences = enabledConferences.toList(),
        playoffSeriesFormat = playoffSeriesFormat,
        rivalLeagueActive = rivalLeagueActive,
        franchisesCount = franchisesCount,
        cbaYearsLeft = cbaYearsLeft,
        lockoutState = lockoutState,
        updatedAtTimestamp = System.currentTimeMillis()
    )
}

/**
 * Centralized gender-filtered procedural name pools used by Roster, Draft, Free Agency,
 * Expansion Draft, and Retirements whenever a league specifies Men, Women, or Mixed Co-Ed.
 */
object ProceduralNamePools {

    val maleFirstNames: List<String> = listOf(
        "Marcus", "Donovan", "Tariq", "Lucas", "Mateo", "Darius", "Jalen", "Viktor",
        "Zion", "Caleb", "Kobe", "Nikola", "Luka", "Sandro", "Kendrick", "Devin",
        "Dante", "Malik", "Isaiah", "Giancarlo", "Tre", "Camden", "Rocco", "Kieran",
        "Xavier", "Enzo", "Bryce", "Tyson", "Kade", "Andre", "Hassan", "Milos",
        "Nolan", "Cedric", "Keegan", "Rafael", "Jonas", "Dominic", "Lamar", "Damon"
    )

    val femaleFirstNames: List<String> = listOf(
        "Elena", "Maya", "Chloe", "Nadia", "Zoe", "Amara", "Sienna", "Kira",
        "Aaliyah", "Sofia", "Hannah", "Talia", "Mila", "Simone", "Freya", "Camila",
        "Jada", "Lauren", "Elena", "Ariana", "Harper", "Kendra", "Brianna", "Naomi",
        "Claire", "Gabrielle", "Tessa", "Sabrina", "Skylar", "Nia", "Leila", "Valeria",
        "Anika", "Celine", "Morgan", "Kelsey", "Raquel", "Sydney", "Elena", "Avery"
    ).distinct()

    val lastNames: List<String> = listOf(
        "Vance", "Mercer", "Sterling", "Kowalski", "Santos", "Novak", "O'Connor",
        "Washington", "Dubois", "Alvarez", "Chen", "Katsaros", "Fontaine", "Thornton",
        "Lindqvist", "Castillo", "Moreno", "Blackwood", "Ramirez", "St. John", "Holloway",
        "Vaughn", "Prescott", "Diallo", "Kessler", "Gallagher", "Monroe", "Bellamy",
        "Callahan", "Delgado", "Kovacs", "Hargrove", "Nakamura", "Okafor", "Petrov",
        "Quintero", "Rutherford", "Sandoval", "Tavares", "Whitaker", "Vargas", "Brooks"
    )

    fun firstNamesFor(playerMakeup: PlayerMakeup): List<String> = when (playerMakeup) {
        PlayerMakeup.MEN -> maleFirstNames
        PlayerMakeup.WOMEN -> femaleFirstNames
        PlayerMakeup.MIXED_COED -> maleFirstNames.zip(femaleFirstNames).flatMap { (m, f) -> listOf(m, f) }
    }

    fun pickFirstName(playerMakeup: PlayerMakeup, index: Int, seed: Long = 0L): String {
        val pool = firstNamesFor(playerMakeup)
        val rawIdx = abs((seed + index * 7L).toInt()) % pool.size
        return pool[rawIdx]
    }

    fun pickLastName(index: Int, seed: Long = 0L): String {
        val rawIdx = abs((seed + index * 11L).toInt()) % lastNames.size
        return lastNames[rawIdx]
    }

    fun generateUniqueName(
        playerMakeup: PlayerMakeup,
        index: Int,
        random: Random,
        usedNames: MutableSet<String>
    ): String {
        val fPool = firstNamesFor(playerMakeup)
        var attempt = 0
        var fullName: String
        do {
            val fn = if (playerMakeup == PlayerMakeup.MIXED_COED && attempt == 0) {
                val chosenPool = if ((index + attempt) % 2 == 0) maleFirstNames else femaleFirstNames
                chosenPool[random.nextInt(chosenPool.size)]
            } else {
                fPool[random.nextInt(fPool.size)]
            }
            val ln = lastNames[random.nextInt(lastNames.size)]
            fullName = "$fn $ln"
            attempt++
        } while (!usedNames.add(fullName) && attempt < 40)
        if (!usedNames.contains(fullName)) {
            val suffix = if (playerMakeup == PlayerMakeup.WOMEN) "II" else "Jr."
            fullName = "${fPool[index % fPool.size]} ${lastNames[(index + 7) % lastNames.size]} $suffix"
            usedNames.add(fullName)
        }
        return fullName
    }
}
