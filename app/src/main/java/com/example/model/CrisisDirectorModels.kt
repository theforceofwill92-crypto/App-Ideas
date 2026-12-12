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
    ),
    REPLACEMENT_REFS(
        code = "i",
        title = "Referee Lockout & Blown Call",
        subtitle = "Ref union strike -> Prime-time blown call -> Centralized Replay Command Center",
        categoryTag = "OFFICIATING"
    ),
    PARTY_YACHT_SCANDAL(
        code = "j",
        title = "Bye-Week Tabloid Scandal",
        subtitle = "8 contender stars on luxury yacht -> Sponsor bonus freeze -> Personal Conduct Policy",
        categoryTag = "TABLOID PR"
    ),
    SUPERTEAM_TAMPERING(
        code = "k",
        title = "Free-Agency Collusion Coup",
        subtitle = "3 stars unite via pay cuts -> Small-market boycott -> Supermax / 2nd-Apron fix",
        categoryTag = "TAMPERING"
    ),
    PED_RECORD_SCANDAL(
        code = "l",
        title = "PED Leak & Record-Book Taint",
        subtitle = "Bio-lab raid names 18 stars -> Void tainted records -> Biological Passport testing",
        categoryTag = "INTEGRITY"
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
    ),
    REPLACEMENT_REFS(
        storylineId = CrisisDirectorStorylineId.REPLACEMENT_REFS,
        title = "Referee Lockout & Blown Call",
        accentHex = 0xFFF59E0BL,
        act1Title = "Act I: Ref Union Pension Walkout",
        act2Title = "Act II: Botched Prime-Time Final Call",
        act3Title = "Act III: Replay & Officiating Reform"
    ),
    PARTY_YACHT_SCANDAL(
        storylineId = CrisisDirectorStorylineId.PARTY_YACHT_SCANDAL,
        title = "Bye-Week Tabloid Scandal",
        accentHex = 0xFFEC4899L,
        act1Title = "Act I: Luxury Yacht Paparazzi Leak",
        act2Title = "Act II: Tier-1 Sponsor Bonus Freeze",
        act3Title = "Act III: Personal Conduct Charter"
    ),
    SUPERTEAM_TAMPERING(
        storylineId = CrisisDirectorStorylineId.SUPERTEAM_TAMPERING,
        title = "Free-Agency Collusion Coup",
        accentHex = 0xFF3B82F6L,
        act1Title = "Act I: Televised Pay-Cut Superteam",
        act2Title = "Act II: Small-Market Boycott Threat",
        act3Title = "Act III: Competitive Balance Countermeasure"
    ),
    PED_RECORD_SCANDAL(
        storylineId = CrisisDirectorStorylineId.PED_RECORD_SCANDAL,
        title = "PED Leak & Record-Book Taint",
        accentHex = 0xFFDC2626L,
        act1Title = "Act I: Federal Bio-Lab Raid Leak",
        act2Title = "Act II: Congress & Tainted Record Audit",
        act3Title = "Act III: Biological Passport Standard"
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
    ),

    // i) Referee Lockout & Blown Call ('replacement_refs')
    REPLACE_A1_RIDE_OUT_STRIKE(
        arcType = CrisisDirectorArcType.REPLACEMENT_REFS,
        stageNumber = 1,
        title = "Ride Out Strike With Amateur Replacement Refs",
        effectSummary = "+10 Owners • -8 Union • -4 Integrity • Keeps pension cash on balance sheet"
    ),
    REPLACE_A1_CAVE_TO_PENSION(
        arcType = CrisisDirectorArcType.REPLACEMENT_REFS,
        stageNumber = 1,
        title = "Cave Early & Fund Ref Pension Demand (-$12M)",
        effectSummary = "-$12M Cash • +8 Fans • +6 Integrity • Avoids replacement referee chaos"
    ),
    REPLACE_A2_SETTLE_TONIGHT(
        arcType = CrisisDirectorArcType.REPLACEMENT_REFS,
        stageNumber = 2,
        title = "Settle With Ref Union Tonight (-$18M)",
        effectSummary = "-$18M Cash • +12 Sponsor Trust • +8 Integrity • Reinstates regular crews"
    ),
    REPLACE_A2_DEFEND_CALL(
        arcType = CrisisDirectorArcType.REPLACEMENT_REFS,
        stageNumber = 2,
        title = "Defend the Botched Call Publicly",
        effectSummary = "-20 Fans • -15 Sponsor Trust • -10 Integrity • +4 Owners"
    ),
    REPLACE_A3_CENTRALIZED_REPLAY(
        arcType = CrisisDirectorArcType.REPLACEMENT_REFS,
        stageNumber = 3,
        title = "Mandate Centralized Replay Command Center (-$8M)",
        effectSummary = "-$8M Cash • +10 Sponsor Trust • +10 Integrity • Adds 'Centralized Replay Review' rule"
    ),
    REPLACE_A3_TRADITIONAL_OFFICIATING(
        arcType = CrisisDirectorArcType.REPLACEMENT_REFS,
        stageNumber = 3,
        title = "Keep Traditional On-Field Officiating",
        effectSummary = "+6 Owners • -6 Fans • -4 Sponsor Trust • Preserves human judgment calls"
    ),

    // j) Bye-Week Tabloid Scandal ('party_yacht_scandal')
    YACHT_A1_FINE_PLAYERS(
        arcType = CrisisDirectorArcType.PARTY_YACHT_SCANDAL,
        stageNumber = 1,
        title = "Fine All 8 Players $100k Each & Issue Reprimand",
        effectSummary = "+10 Sponsor Trust • -8 Union • +4 Integrity"
    ),
    YACHT_A1_TEAM_INTERNAL(
        arcType = CrisisDirectorArcType.PARTY_YACHT_SCANDAL,
        stageNumber = 1,
        title = "Let Contender Franchise Handle Internally",
        effectSummary = "+8 Union • -12 Sponsor Trust • -4 Integrity"
    ),
    YACHT_A2_CONDUCT_SEMINARS(
        arcType = CrisisDirectorArcType.PARTY_YACHT_SCANDAL,
        stageNumber = 2,
        title = "Mandate League-Wide Conduct Seminars (-$2M)",
        effectSummary = "-$2M Cash • +10 Sponsor Trust • +4 Integrity • Unfreezes Tier-1 bonuses"
    ),
    YACHT_A2_VILLAIN_RATINGS(
        arcType = CrisisDirectorArcType.PARTY_YACHT_SCANDAL,
        stageNumber = 2,
        title = "Lean Into Villain Prime-Time Ratings",
        effectSummary = "-10 Sponsor Trust • +8 Casual Fans • -4 Die-Hard Fans"
    ),
    YACHT_A3_PERSONAL_CONDUCT_POLICY(
        arcType = CrisisDirectorArcType.PARTY_YACHT_SCANDAL,
        stageNumber = 3,
        title = "Pass Strict Personal Conduct Policy",
        effectSummary = "+10 Sponsor Trust • -8 Union • +6 Integrity • Enacts conduct charter"
    ),
    YACHT_A3_PLAYER_AUTONOMY(
        arcType = CrisisDirectorArcType.PARTY_YACHT_SCANDAL,
        stageNumber = 3,
        title = "Protect Off-Field Player Autonomy",
        effectSummary = "+10 Union • -6 Sponsor Trust • +4 Owners"
    ),

    // k) Free-Agency Collusion Coup ('superteam_tampering')
    TAMPER_A1_FREEZE_CONTRACTS(
        arcType = CrisisDirectorArcType.SUPERTEAM_TAMPERING,
        stageNumber = 1,
        title = "Freeze Contracts for Tampering Investigation",
        effectSummary = "+14 Small Markets • -15 Big Markets • -12 Union • +6 Integrity"
    ),
    TAMPER_A1_APPROVE_DEALS(
        arcType = CrisisDirectorArcType.SUPERTEAM_TAMPERING,
        stageNumber = 1,
        title = "Approve Superteam Deals for Ratings",
        effectSummary = "+12 Big Markets • -16 Small Markets • +6 Casual Fans"
    ),
    TAMPER_A2_FINE_AND_STRIP_PICKS(
        arcType = CrisisDirectorArcType.SUPERTEAM_TAMPERING,
        stageNumber = 2,
        title = "Fine Big-Market Team $10M & Strip 1st-Round Pick",
        effectSummary = "+12 Small Markets • +$10M Cash • -12 Big Markets • Forfeits 1st-round draft pick"
    ),
    TAMPER_A2_CLEAR_TEAM(
        arcType = CrisisDirectorArcType.SUPERTEAM_TAMPERING,
        stageNumber = 2,
        title = "Clear Big-Market Team of Tampering",
        effectSummary = "+12 Union • +8 Fans • -12 Small Markets • +6 Big Markets"
    ),
    TAMPER_A3_HOMEGROWN_SUPERMAX(
        arcType = CrisisDirectorArcType.SUPERTEAM_TAMPERING,
        stageNumber = 3,
        title = "Enact 'Homegrown Supermax Exception'",
        effectSummary = "+15 Small Markets • +8 Union • +4 Parity • Rewards drafting clubs"
    ),
    TAMPER_A3_SECOND_APRON_TAX(
        arcType = CrisisDirectorArcType.SUPERTEAM_TAMPERING,
        stageNumber = 3,
        title = "Enact 'Punitive Second-Apron Luxury Tax'",
        effectSummary = "+12 Small Markets • -10 Union • -10 Big Markets • Hard payroll spending ceiling"
    ),

    // l) PED Leak & Record-Book Taint ('ped_record_scandal')
    PED_A1_SUSPEND_50_GAMES(
        arcType = CrisisDirectorArcType.PED_RECORD_SCANDAL,
        stageNumber = 1,
        title = "Suspend Implicated Stars 50 Games Immediately",
        effectSummary = "+14 Purist Fans • +12 Sponsor Trust • -16 Union • +10 Integrity"
    ),
    PED_A1_UNVERIFIED_LEAKS(
        arcType = CrisisDirectorArcType.PED_RECORD_SCANDAL,
        stageNumber = 1,
        title = "Refuse to Act on Unverified Bio-Lab Leaks",
        effectSummary = "-18 Fans • -14 Sponsor Trust • -10 Integrity • +6 Union"
    ),
    PED_A2_FLAG_AND_VOID_RECORD(
        arcType = CrisisDirectorArcType.PED_RECORD_SCANDAL,
        stageNumber = 2,
        title = "Flag Tainted Seasons & Void Single-Season Record",
        effectSummary = "+12 Fans • +10 Sponsor Trust • -12 Union • Marks Career Card TAINTED & voids record"
    ),
    PED_A2_HOF_VOTERS_DECIDE(
        arcType = CrisisDirectorArcType.PED_RECORD_SCANDAL,
        stageNumber = 2,
        title = "Let Hall of Fame Voters Decide Legacy",
        effectSummary = "+8 Union • -8 Fans • -4 Sponsor Trust"
    ),
    PED_A3_OLYMPIC_BLOOD_PASSPORT(
        arcType = CrisisDirectorArcType.PED_RECORD_SCANDAL,
        stageNumber = 3,
        title = "Enact 'Olympic-Style Random Blood & Biological Passport Testing'",
        effectSummary = "+15 Sponsor Trust • +10 Fans • -8 Union • +12 Integrity"
    ),
    PED_A3_STANDARD_TESTING(
        arcType = CrisisDirectorArcType.PED_RECORD_SCANDAL,
        stageNumber = 3,
        title = "Maintain Standard League Testing Protocol",
        effectSummary = "+6 Union • -6 Sponsor Trust"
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
    val updatedRuleBook: LeagueRuleBook? = null,
    val updatedRecordBook: LeagueRecordBook? = null,
    val updatedPlayerCareers: Map<String, PlayerCareerProfile>? = null,
    val updatedTradedPickLedger: List<TradedPickLedgerEntry>? = null,
    val cashDeltaMillions: Long = 0L,
    val ownerApprovalDelta: Int = 0,
    val smallMarketApprovalDelta: Int = 0,
    val bigMarketApprovalDelta: Int = 0,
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
                CrisisDirectorArcType.SUPERTEAM_TAMPERING ->
                    franchises.firstOrNull { it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_BIG }
                        ?: franchises.maxByOrNull { it.marketTier * 100 + it.rosterRating }
                        ?: franchises.first()
                CrisisDirectorArcType.PARTY_YACHT_SCANDAL ->
                    franchises.maxByOrNull { it.wins * 10 + it.rosterRating } ?: franchises.first()
                else -> franchises.first()
            }
        val secondaryTeam = when (arcType) {
            CrisisDirectorArcType.SUPERTEAM_TAMPERING ->
                franchises.firstOrNull { it.id != primaryTeam.id && it.normalizedMarketTier == TravelFatigueMarketEngine.MARKET_TIER_SMALL }
                    ?: franchises.firstOrNull { it.id != primaryTeam.id }
                    ?: primaryTeam
            else -> franchises.firstOrNull { it.id != primaryTeam.id } ?: primaryTeam
        }

        val starPlayer = when (arcType) {
            CrisisDirectorArcType.SCORCHED_EARTH_PODCAST ->
                primaryTeam.roster.filter { it.age >= 27 && it.id !in state.permanentlyBannedPlayerIds && !it.isRetired }
                    .maxByOrNull { it.overallRating }
                    ?: primaryTeam.roster.maxByOrNull { it.overallRating }
            CrisisDirectorArcType.PED_RECORD_SCANDAL ->
                franchises.flatMap { it.roster }
                    .filter { it.id !in state.permanentlyBannedPlayerIds && !it.isRetired }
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

            CrisisDirectorArcType.REPLACEMENT_REFS -> listOf(
                "The Referees Union walked out over pension guarantees hours before ${primaryTeam.teamFullName} vs ${secondaryTeam.teamFullName}, forcing an emergency call on replacement crews.",
                "Amateur replacement officials botched a blatant game-winning call in prime time! Broadcast partners and fans erupt as the Ref Union holds firm.",
                "With officiating credibility shaken, decide whether to invest \$8M in a Centralized Replay Command Center or retain traditional on-field officiating."
            ).let { Quad(it[0], it[1], it[2], "REFEREE LOCKOUT (ACT I): Officials union strikes over pensions — replacement crews on standby!") }

            CrisisDirectorArcType.PARTY_YACHT_SCANDAL -> listOf(
                "Tabloids leaked viral luxury-yacht photos from a bye-week trip featuring 8 ${primaryTeam.teamFullName} contenders led by $starName just days before national coverage.",
                "Tier-1 league sponsors threaten an immediate bonus freeze unless the Commissioner imposes visible off-field accountability.",
                "Establish the permanent bye-week standard: enact a Strict Personal Conduct Policy or safeguard players' off-field autonomy."
            ).let { Quad(it[0], it[1], it[2], "BYE-WEEK TABLOID SCANDAL (ACT I): 8 ${primaryTeam.nickname} players photographed on luxury yacht!") }

            CrisisDirectorArcType.SUPERTEAM_TAMPERING -> listOf(
                "On a shock prime-time TV special, three superstars led by $starName announced steep pay cuts to force a superteam union with ${primaryTeam.teamFullName}.",
                "Small-market governors led by ${secondaryTeam.teamFullName} threaten an immediate scheduling boycott over blatant collusion and tampering!",
                "Enact a structural competitive-balance guardrail so small-market franchises can retain homegrown icons without collusion raids."
            ).let { Quad(it[0], it[1], it[2], "FREE-AGENCY COLLUSION COUP (ACT I): 3 superstars take pay cuts on live TV to join ${primaryTeam.teamFullName}!") }

            CrisisDirectorArcType.PED_RECORD_SCANDAL -> listOf(
                "A federal bio-lab raid leaked client ledgers naming 18 active players—including record-chasing MVP candidate $starName (${primaryTeam.teamFullName}).",
                "Congress issues subpoenas and Hall of Fame stewards demand a ruling on whether single-season records and Career Cards from tainted campaigns stay valid.",
                "Close the scandal era permanently by choosing Olympic-style biological passport blood testing or retaining standard testing."
            ).let { Quad(it[0], it[1], it[2], "PED LEAK & RECORD TAINT (ACT I): Federal bio-lab raid implicates 18 players including $starName!") }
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
        leagueName: String,
        ruleBook: LeagueRuleBook = LeagueRuleBook(),
        recordBook: LeagueRecordBook = LeagueRecordBook(),
        playerCareers: Map<String, PlayerCareerProfile> = emptyMap(),
        tradedPickLedger: List<TradedPickLedgerEntry> = emptyList()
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
                updatedRuleBook = ruleBook,
                updatedRecordBook = recordBook,
                updatedPlayerCareers = playerCareers,
                updatedTradedPickLedger = tradedPickLedger,
                headline = "No matching Crisis Director act available."
            )
        }

        var nextFranchises = franchises
        var nextCities = cities
        var nextUnion = unionAgreement
        var nextFreeAgents = freeAgentPool
        var nextPlayedMatches = seasonPlayedMatches
        var nextExpansionRequests = pendingExpansionRequests
        var nextRuleBook = ruleBook
        var nextRecordBook = recordBook
        var nextPlayerCareers = playerCareers
        var nextTradedPickLedger = tradedPickLedger
        var nextState = state

        var cashDelta = 0L
        var ownerDelta = 0
        var smallMarketDelta = 0
        var bigMarketDelta = 0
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

            // i) Referee Lockout & Blown Call ('replacement_refs')
            CrisisDirectorChoiceId.REPLACE_A1_RIDE_OUT_STRIKE -> {
                ownerDelta = 10; unionDelta = -8; integrityDelta = -4
                headline = "REF LOCKOUT ACT I: Deployed amateur replacement officials across national broadcasts (+10 Owners)."
            }
            CrisisDirectorChoiceId.REPLACE_A1_CAVE_TO_PENSION -> {
                cashDelta = -12L; casualDelta = 8; dieHardDelta = 8; integrityDelta = 6; unionDelta = 6
                headline = "REF LOCKOUT ACT I: Funded Referee Union pension guarantees (-\$12M Cash, +8 Fans)."
            }
            CrisisDirectorChoiceId.REPLACE_A2_SETTLE_TONIGHT -> {
                cashDelta = -18L; sponsorDelta = 12; integrityDelta = 8
                headline = "REF LOCKOUT ACT II: Settled labor dispute overnight after blown prime-time call (-\$18M Cash, +12 Sponsors)."
            }
            CrisisDirectorChoiceId.REPLACE_A2_DEFEND_CALL -> {
                casualDelta = -20; dieHardDelta = -20; sponsorDelta = -15; integrityDelta = -10; ownerDelta = 4
                headline = "REF LOCKOUT ACT II: League defended botched prime-time call (-20 Fans, -15 Sponsors)."
            }
            CrisisDirectorChoiceId.REPLACE_A3_CENTRALIZED_REPLAY -> {
                cashDelta = -8L; sponsorDelta = 10; integrityDelta = 10
                nextRuleBook = upsertEnactedLeagueRule(
                    ruleBook = nextRuleBook,
                    newRule = LeagueRule(
                        id = "rule_centralized_replay_review",
                        name = "Centralized Replay Review",
                        category = RuleCategory.INTEGRITY_CONDUCT,
                        summary = "League HQ replay command center validates critical late-game calls in real time.",
                        isEnacted = true,
                        parityImpact = 4,
                        scoringTempoModifier = 0,
                        integrityImpact = 10,
                        fanAppealModifier = 6,
                        smallMarketBenefitRating = 4,
                        description = "Mandated after the Replacement Refs crisis to prevent prime-time officiating errors.",
                        enactedEffect = "+10 Integrity • Replay Command Center overrides blown final-minute calls.",
                        repealedEffect = "On-field crew retains final unreviewed authority.",
                        proPerspective = "Eliminates glaring blown calls in national broadcasts.",
                        contraPerspective = "Adds brief late-game broadcast pauses."
                    )
                ).copy(instantReplayEnabled = true)
                headline = "REPLAY REFORM: Mandated Centralized Replay Command Center (-\$8M Cash, +10 Sponsors, 'Centralized Replay Review' enacted)!"
            }
            CrisisDirectorChoiceId.REPLACE_A3_TRADITIONAL_OFFICIATING -> {
                ownerDelta = 6; casualDelta = -6; dieHardDelta = -6; sponsorDelta = -4
                headline = "OFFICIATING VERDICT: Kept traditional on-field officiating without centralized replay (+6 Owners, -6 Fans)."
            }

            // j) Bye-Week Tabloid Scandal ('party_yacht_scandal')
            CrisisDirectorChoiceId.YACHT_A1_FINE_PLAYERS -> {
                sponsorDelta = 10; unionDelta = -8; integrityDelta = 4
                headline = "YACHT SCANDAL ACT I: Fined all 8 ${arc.targetFranchiseName} players \$100k each (+10 Sponsors, -8 Union)."
            }
            CrisisDirectorChoiceId.YACHT_A1_TEAM_INTERNAL -> {
                unionDelta = 8; sponsorDelta = -12; integrityDelta = -4
                headline = "YACHT SCANDAL ACT I: Deferred discipline to ${arc.targetFranchiseName} internally (+8 Union, -12 Sponsors)."
            }
            CrisisDirectorChoiceId.YACHT_A2_CONDUCT_SEMINARS -> {
                cashDelta = -2L; sponsorDelta = 10; integrityDelta = 4
                headline = "YACHT SCANDAL ACT II: Mandated league-wide Conduct Seminars (-\$2M Cash, +10 Sponsors)."
            }
            CrisisDirectorChoiceId.YACHT_A2_VILLAIN_RATINGS -> {
                sponsorDelta = -10; casualDelta = 8; dieHardDelta = -4
                headline = "YACHT SCANDAL ACT II: Leaned into villain prime-time ratings (-10 Sponsors, +8 Casual Fans)."
            }
            CrisisDirectorChoiceId.YACHT_A3_PERSONAL_CONDUCT_POLICY -> {
                sponsorDelta = 10; unionDelta = -8; integrityDelta = 6
                nextRuleBook = upsertEnactedLeagueRule(
                    ruleBook = nextRuleBook,
                    newRule = LeagueRule(
                        id = "rule_personal_conduct_policy",
                        name = "Personal Conduct Policy",
                        category = RuleCategory.INTEGRITY_CONDUCT,
                        summary = "Enforces strict off-field & bye-week conduct standards with automatic sponsor-grade fines.",
                        isEnacted = true,
                        parityImpact = 2,
                        scoringTempoModifier = 0,
                        integrityImpact = 8,
                        fanAppealModifier = 2,
                        smallMarketBenefitRating = 3,
                        description = "Codifies commissioner disciplinary authority for bye-week & off-court tabloid incidents.",
                        enactedEffect = "+10 Sponsor Trust • Strict conduct fines apply across all clubs.",
                        repealedEffect = "Off-field player autonomy governed solely by club bylaws.",
                        proPerspective = "Protects Tier-1 blue-chip corporate partnerships.",
                        contraPerspective = "Players Union opposes morality-clause fines."
                    )
                )
                headline = "CONDUCT CHARTER: Enacted Strict Personal Conduct Policy (+10 Sponsors, -8 Union)."
            }
            CrisisDirectorChoiceId.YACHT_A3_PLAYER_AUTONOMY -> {
                unionDelta = 10; sponsorDelta = -6; ownerDelta = 4
                headline = "YACHT SCANDAL VERDICT: Protected off-field player autonomy (+10 Union, -6 Sponsors)."
            }

            // k) Free-Agency Collusion Coup ('superteam_tampering')
            CrisisDirectorChoiceId.TAMPER_A1_FREEZE_CONTRACTS -> {
                smallMarketDelta = 14; bigMarketDelta = -15; unionDelta = -12; integrityDelta = 6
                headline = "TAMPERING ACT I: Froze ${arc.targetFranchiseName}'s superteam contracts pending collusion audit (+14 Small, -15 Big, -12 Union)."
            }
            CrisisDirectorChoiceId.TAMPER_A1_APPROVE_DEALS -> {
                bigMarketDelta = 12; smallMarketDelta = -16; casualDelta = 6; dieHardDelta = -4
                headline = "TAMPERING ACT I: Approved pay-cut superteam deals for ratings (+12 Big, -16 Small Markets)."
            }
            CrisisDirectorChoiceId.TAMPER_A2_FINE_AND_STRIP_PICKS -> {
                smallMarketDelta = 12; cashDelta = 10L; bigMarketDelta = -12; integrityDelta = 8
                val forfeited = stripFirstRoundPick(nextFranchises, arc.targetFranchiseId)
                nextFranchises = forfeited.first
                if (forfeited.second != null) {
                    nextTradedPickLedger = TradeEngine.buildTradedPickLedger(
                        franchises = nextFranchises,
                        currentYear = seasonYear,
                        activeSession = null,
                        latestCompletedOffSeason = null
                    )
                }
                val pickNote = forfeited.second?.let { " & stripped ${it.year} Round 1 pick" } ?: " & stripped future 1st-round pick"
                headline = "TAMPERING ACT II: Fined ${arc.targetFranchiseName} \$10M$pickNote (+12 Small Markets, +\$10M Cash, -12 Big Markets)."
            }
            CrisisDirectorChoiceId.TAMPER_A2_CLEAR_TEAM -> {
                unionDelta = 12; casualDelta = 8; dieHardDelta = 8; smallMarketDelta = -12; bigMarketDelta = 6
                headline = "TAMPERING ACT II: Cleared ${arc.targetFranchiseName} of collusion (+12 Union, +8 Fans, -12 Small Markets)."
            }
            CrisisDirectorChoiceId.TAMPER_A3_HOMEGROWN_SUPERMAX -> {
                smallMarketDelta = 15; unionDelta = 8; integrityDelta = 4
                nextRuleBook = upsertEnactedLeagueRule(
                    ruleBook = nextRuleBook,
                    newRule = LeagueRule(
                        id = "rule_homegrown_supermax",
                        name = "Homegrown Supermax Exception",
                        category = RuleCategory.FINANCIAL_PARITY,
                        summary = "Allows drafting franchises to exceed cap ceilings on designated homegrown icons.",
                        isEnacted = true,
                        parityImpact = 10,
                        scoringTempoModifier = 0,
                        integrityImpact = 2,
                        fanAppealModifier = 6,
                        smallMarketBenefitRating = 5,
                        description = "Protects small-market clubs from superteam free-agency raids.",
                        enactedEffect = "+15 Small Market Approval • Drafting teams retain superstars without luxury-tax crunch.",
                        repealedEffect = "Uniform max salary across all bidders.",
                        proPerspective = "Keeps franchise icons in small markets.",
                        contraPerspective = "Reduces superstar mobility in marquee cities."
                    )
                )
                headline = "COMPETITIVE BALANCE: Enacted 'Homegrown Supermax Exception' (+15 Small Markets, +8 Union)!"
            }
            CrisisDirectorChoiceId.TAMPER_A3_SECOND_APRON_TAX -> {
                smallMarketDelta = 12; unionDelta = -10; bigMarketDelta = -10; integrityDelta = 4
                nextRuleBook = upsertEnactedLeagueRule(
                    ruleBook = nextRuleBook,
                    newRule = LeagueRule(
                        id = "rule_second_apron_tax",
                        name = "Punitive Second-Apron Luxury Tax",
                        category = RuleCategory.FINANCIAL_PARITY,
                        summary = "Freezes draft picks and trade exceptions for top-spending superteam payrolls.",
                        isEnacted = true,
                        parityImpact = 12,
                        scoringTempoModifier = 0,
                        integrityImpact = 4,
                        fanAppealModifier = 2,
                        smallMarketBenefitRating = 5,
                        description = "Deters superteam collusion via severe punitive payroll thresholds.",
                        enactedEffect = "+12 Small Markets • -10 Union • -10 Big Markets.",
                        repealedEffect = "Standard luxury tax multipliers remain.",
                        proPerspective = "Stops big-market payroll stacking.",
                        contraPerspective = "Depresses veteran mid-level contracts."
                    )
                )
                headline = "COMPETITIVE BALANCE: Enacted 'Punitive Second-Apron Luxury Tax' (+12 Small Markets, -10 Union, -10 Big Markets)!"
            }

            // l) PED Leak & Record-Book Taint ('ped_record_scandal')
            CrisisDirectorChoiceId.PED_A1_SUSPEND_50_GAMES -> {
                dieHardDelta = 14; casualDelta = 10; sponsorDelta = 12; unionDelta = -16; integrityDelta = 10
                nextFranchises = suspendPlayerOnTeam(nextFranchises, arc.targetFranchiseId, arc.targetPlayerId, games = 50)
                val (_, withSuspMilestone) = PlayerCareerEngine.logMilestone(
                    careers = nextPlayerCareers,
                    franchises = nextFranchises,
                    playerId = arc.targetPlayerId,
                    playerName = arc.targetPlayerName,
                    milestone = PlayerCareerMilestone(
                        id = "ms_ped_susp_${arc.targetPlayerId}_y${seasonYear}_w$weekNumber",
                        year = seasonYear,
                        week = weekNumber,
                        type = MilestoneType.SUSPENSION,
                        title = "50-Game PED Leak Suspension",
                        detail = "Suspended 50 games immediately following federal bio-lab leak.",
                        teamName = arc.targetFranchiseName,
                        leagueName = leagueName
                    )
                )
                nextPlayerCareers = withSuspMilestone
                headline = "PED SCANDAL ACT I: Suspended ${arc.targetPlayerName} 50 games immediately (+14 Purist Fans, +12 Sponsors, -16 Union)."
            }
            CrisisDirectorChoiceId.PED_A1_UNVERIFIED_LEAKS -> {
                casualDelta = -18; dieHardDelta = -18; sponsorDelta = -14; integrityDelta = -10; unionDelta = 6
                headline = "PED SCANDAL ACT I: Refused to suspend players on unverified leaks (-18 Fans, -14 Sponsors)."
            }
            CrisisDirectorChoiceId.PED_A2_FLAG_AND_VOID_RECORD -> {
                casualDelta = 12; dieHardDelta = 12; sponsorDelta = 10; unionDelta = -12; integrityDelta = 12
                val tainted = flagTaintedSeasonAndVoidRecord(
                    careers = nextPlayerCareers,
                    recordBook = nextRecordBook,
                    playerId = arc.targetPlayerId,
                    playerName = arc.targetPlayerName,
                    teamName = arc.targetFranchiseName,
                    leagueName = leagueName,
                    seasonYear = seasonYear
                )
                nextPlayerCareers = tainted.first
                nextRecordBook = tainted.second
                headline = "RECORD BOOK VERDICT: Flagged ${arc.targetPlayerName}'s Career Card TAINTED & voided single-season record (+12 Fans, +10 Sponsors, -12 Union)."
            }
            CrisisDirectorChoiceId.PED_A2_HOF_VOTERS_DECIDE -> {
                unionDelta = 8; casualDelta = -8; dieHardDelta = -8; sponsorDelta = -4
                headline = "PED SCANDAL ACT II: Left tainted stats intact for Hall of Fame voters (+8 Union, -8 Fans)."
            }
            CrisisDirectorChoiceId.PED_A3_OLYMPIC_BLOOD_PASSPORT -> {
                sponsorDelta = 15; casualDelta = 10; dieHardDelta = 10; unionDelta = -8; integrityDelta = 12
                nextRuleBook = upsertEnactedLeagueRule(
                    ruleBook = nextRuleBook,
                    newRule = LeagueRule(
                        id = "rule_olympic_ped_testing",
                        name = "Olympic-Style Biological Passport Testing",
                        category = RuleCategory.INTEGRITY_CONDUCT,
                        summary = "Random year-round blood draws and longitudinal biological passport auditing.",
                        isEnacted = true,
                        parityImpact = 4,
                        scoringTempoModifier = 0,
                        integrityImpact = 14,
                        fanAppealModifier = 8,
                        smallMarketBenefitRating = 3,
                        description = "Gold-standard anti-doping protocol enacted following the PED Bio-Lab Raid.",
                        enactedEffect = "+15 Sponsor Trust • +10 Fans • Strict year-round blood testing.",
                        repealedEffect = "Standard urine-panel testing schedule remains.",
                        proPerspective = "Restores complete record-book legitimacy.",
                        contraPerspective = "Intrusive year-round athlete monitoring."
                    )
                ).copy(antiDopingPolicy = PolicyStrictness.ZERO_TOLERANCE)
                headline = "ANTI-DOPING STANDARD: Enacted 'Olympic-Style Random Blood & Biological Passport Testing' (+15 Sponsors, +10 Fans, -8 Union)!"
            }
            CrisisDirectorChoiceId.PED_A3_STANDARD_TESTING -> {
                unionDelta = 6; sponsorDelta = -6
                headline = "PED SCANDAL VERDICT: Retained standard league drug testing protocol (+6 Union, -6 Sponsors)."
            }
        }

        // Apply sentiment, union, and franchise morale/market-tier owner approval impacts cleanly
        nextUnion = nextUnion.copy(
            unionSatisfaction = (nextUnion.unionSatisfaction + unionDelta).coerceIn(5, 100),
            strikeRisk = (nextUnion.strikeRisk - (unionDelta / 2)).coerceIn(0, 95)
        )
        if (casualDelta != 0 || dieHardDelta != 0) {
            nextFranchises = nextFranchises.map { team ->
                team.copy(
                    fanMorale = (team.fanMorale + casualDelta).coerceIn(5, 100),
                    fanLoyalty = (team.fanLoyalty + dieHardDelta).coerceIn(5, 100)
                )
            }
        }
        if (ownerDelta != 0 || smallMarketDelta != 0 || bigMarketDelta != 0) {
            nextFranchises = OwnerGovernanceEngine.applyLeagueOwnerApprovalDelta(
                franchises = nextFranchises,
                delta = ownerDelta,
                smallMarketDelta = smallMarketDelta,
                bigMarketDelta = bigMarketDelta
            )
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
            updatedRuleBook = nextRuleBook,
            updatedRecordBook = nextRecordBook,
            updatedPlayerCareers = nextPlayerCareers,
            updatedTradedPickLedger = nextTradedPickLedger,
            cashDeltaMillions = cashDelta,
            ownerApprovalDelta = ownerDelta,
            smallMarketApprovalDelta = smallMarketDelta,
            bigMarketApprovalDelta = bigMarketDelta,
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

    private fun upsertEnactedLeagueRule(
        ruleBook: LeagueRuleBook,
        newRule: LeagueRule
    ): LeagueRuleBook {
        val currentRules = ruleBook.rules
        val existingIdx = currentRules.indexOfFirst {
            it.id == newRule.id || it.name.equals(newRule.name, ignoreCase = true)
        }
        val nextRules = if (existingIdx >= 0) {
            currentRules.mapIndexed { idx, r ->
                if (idx == existingIdx) r.copy(isEnacted = true) else r
            }
        } else {
            currentRules + newRule.copy(isEnacted = true)
        }
        return ruleBook.copy(rules = nextRules)
    }

    private fun stripFirstRoundPick(
        franchises: List<Franchise>,
        teamId: String
    ): Pair<List<Franchise>, DraftPick?> {
        var strippedPick: DraftPick? = null
        val updated = franchises.map { team ->
            if (team.id != teamId) team
            else {
                val targetPick = team.draftPicks
                    .filter { it.round == 1 && !it.isForfeited }
                    .minByOrNull { it.year }
                if (targetPick != null) {
                    strippedPick = targetPick
                    team.copy(
                        draftPicks = team.draftPicks.map { pk ->
                            if (pk.id == targetPick.id) pk.copy(isForfeited = true) else pk
                        }
                    )
                } else team
            }
        }
        return updated to strippedPick
    }

    private fun flagTaintedSeasonAndVoidRecord(
        careers: Map<String, PlayerCareerProfile>,
        recordBook: LeagueRecordBook,
        playerId: String,
        playerName: String,
        teamName: String,
        leagueName: String,
        seasonYear: Int
    ): Pair<Map<String, PlayerCareerProfile>, LeagueRecordBook> {
        val existingProfile = careers[playerId]
        val nextCareers = if (existingProfile != null) {
            val updatedLogs = if (existingProfile.seasonLogs.isNotEmpty()) {
                val lastIdx = existingProfile.seasonLogs.lastIndex
                existingProfile.seasonLogs.mapIndexed { idx, log ->
                    if (idx == lastIdx) {
                        log.copy(
                            isTaintedSeason = true,
                            taintReason = "PED Tainted • Record Voided"
                        )
                    } else log
                }
            } else {
                listOf(
                    PlayerSeasonLogEntry(
                        year = seasonYear,
                        teamName = teamName,
                        leagueName = leagueName,
                        gamesPlayed = 14,
                        stats = PlayerSeasonStatsSnapshot(points = 380, rebounds = 110, assists = 85, bestGamePoints = 48),
                        awards = listOf("Record Chase (Voided)"),
                        isTaintedSeason = true,
                        taintReason = "PED Tainted • Record Voided"
                    )
                )
            }
            val ms = PlayerCareerMilestone(
                id = "ms_ped_tainted_${playerId}_y$seasonYear",
                year = seasonYear,
                type = MilestoneType.SUSPENSION,
                title = "Single-Season Record Voided (PED Taint)",
                detail = "Season flagged TAINTED & single-season statistical record voided following federal bio-lab inquiry.",
                teamName = teamName,
                leagueName = leagueName
            )
            careers + (playerId to existingProfile.copy(
                seasonLogs = updatedLogs,
                milestones = (listOf(ms) + existingProfile.milestones).distinctBy { it.id }
            ))
        } else {
            val synthetic = PlayerCareerProfile(
                playerId = playerId,
                playerName = playerName,
                position = "MVP",
                draftYear = seasonYear - 4,
                draftPick = 1,
                age = 26,
                currentOverall = 92,
                peakOverall = 94,
                currentTeamName = teamName,
                currentLeagueName = leagueName,
                seasonLogs = listOf(
                    PlayerSeasonLogEntry(
                        year = seasonYear,
                        teamName = teamName,
                        leagueName = leagueName,
                        gamesPlayed = 14,
                        stats = PlayerSeasonStatsSnapshot(points = 380, rebounds = 110, assists = 85, bestGamePoints = 48),
                        isTaintedSeason = true,
                        taintReason = "PED Tainted • Record Voided"
                    )
                ),
                milestones = listOf(
                    PlayerCareerMilestone(
                        id = "ms_ped_tainted_${playerId}_y$seasonYear",
                        year = seasonYear,
                        type = MilestoneType.SUSPENSION,
                        title = "Single-Season Record Voided (PED Taint)",
                        detail = "Season flagged TAINTED & single-season record voided.",
                        teamName = teamName,
                        leagueName = leagueName
                    )
                )
            )
            careers + (playerId to synthetic)
        }

        val matchingIdx = recordBook.playerSeasonRecords.indexOfFirst {
            it.holderName.contains(playerName, ignoreCase = true)
        }.takeIf { it >= 0 } ?: 0
        val updatedSeasonRecords = recordBook.playerSeasonRecords.mapIndexed { idx, rec ->
            if (idx == matchingIdx) {
                val baseHolder = rec.holderName.substringBefore(" [VOIDED]").ifBlank { playerName }
                rec.copy(
                    holderName = "$baseHolder [VOIDED]",
                    contextLabel = if (rec.contextLabel.contains("VOIDED")) rec.contextLabel else "${rec.contextLabel} • RECORD VOIDED",
                    isVoided = true,
                    voidReason = "PED Leak & Record-Book Taint ($seasonYear)"
                )
            } else rec
        }
        val nextAlerts = (listOf("RECORD VOIDED: $playerName's single-season milestone marked TAINTED after PED Leak.") +
            recordBook.recentRecordBrokenAlerts).take(10)
        val nextRecordBook = recordBook.copy(
            playerSeasonRecords = updatedSeasonRecords,
            recentRecordBrokenAlerts = nextAlerts
        )
        return nextCareers to nextRecordBook
    }

    private data class Quad(val a: String, val b: String, val c: String, val d: String)
}
