package com.example.model

import kotlin.math.roundToLong
import kotlin.random.Random

enum class BroadcastDealSlotType(
    val key: String,
    val displayName: String,
    val badgeText: String,
    val slotSubtitle: String,
    val accentHex: Long
) {
    FLAGSHIP_NETWORK(
        key = "flagshipNetwork",
        displayName = "Flagship Network",
        badgeText = "SLOT 1 • FLAGSHIP",
        slotSubtitle = "Sunday & Marquee National Primetime Package",
        accentHex = 0xFFF59E0B
    ),
    CABLE_PACKAGE(
        key = "cablePackage",
        displayName = "Cable Package",
        badgeText = "SLOT 2 • CABLE",
        slotSubtitle = "Weeknight Doubleheaders & Studio Analysis Slate",
        accentHex = 0xFF3B82F6
    ),
    STREAMING_EXCLUSIVE(
        key = "streamingExclusive",
        displayName = "Streaming Exclusive",
        badgeText = "SLOT 3 • STREAMING",
        slotSubtitle = "Digital Simulcast, Alt-Casts & Postseason Stream Tier",
        accentHex = 0xFF06B6D4
    )
}

enum class BroadcastArchetype(
    val displayName: String,
    val cashTierLabel: String,
    val fanSentimentModifier: Int,
    val annualGrowthRatePct: Int,
    val accentHex: Long,
    val badgeSummary: String
) {
    OVER_THE_AIR_NETWORK(
        displayName = "Over-the-Air Network",
        cashTierLabel = "Medium Cash",
        fanSentimentModifier = +5,
        annualGrowthRatePct = 0,
        accentHex = 0xFFF59E0B,
        badgeSummary = "Medium Cash • +5 Fan Sentiment"
    ),
    SPORTS_CABLE(
        displayName = "Sports Cable",
        cashTierLabel = "High Cash",
        fanSentimentModifier = -2,
        annualGrowthRatePct = 0,
        accentHex = 0xFF3B82F6,
        badgeSummary = "High Cash • -2 Fan Sentiment"
    ),
    TECH_STREAMER(
        displayName = "Tech Streamer",
        cashTierLabel = "Massive Cash",
        fanSentimentModifier = -6,
        annualGrowthRatePct = 0,
        accentHex = 0xFF06B6D4,
        badgeSummary = "Massive Cash • -6 Fan Sentiment"
    ),
    LEAGUE_OWNED_APP(
        displayName = "League-Owned App",
        cashTierLabel = "Low Cash (+20%/yr)",
        fanSentimentModifier = +8,
        annualGrowthRatePct = 20,
        accentHex = 0xFF10B981,
        badgeSummary = "Low Cash (+20%/season) • +8 Fan Sentiment"
    )
}

data class BroadcastSlotDeal(
    val id: String,
    val slotType: BroadcastDealSlotType,
    val partnerName: String,
    val archetype: BroadcastArchetype,
    val annualPayoutMillions: Long,
    val startingPayoutMillions: Long = annualPayoutMillions,
    val yearsRemaining: Int,
    val totalTermYears: Int = yearsRemaining,
    val fanSentimentModifier: Int = archetype.fanSentimentModifier,
    val annualGrowthRatePct: Int = archetype.annualGrowthRatePct,
    val signedYear: Int = 2026,
    val tagline: String = ""
)

data class MediaRightsAuctionOffer(
    val id: String,
    val slotType: BroadcastDealSlotType,
    val partnerName: String,
    val archetype: BroadcastArchetype,
    val annualPayoutMillions: Long,
    val termYears: Int,
    val fanSentimentModifier: Int = archetype.fanSentimentModifier,
    val annualGrowthRatePct: Int = archetype.annualGrowthRatePct,
    val tagline: String,
    val tradeoffNote: String
)

data class MediaRightsAuctionSession(
    val id: String,
    val slotType: BroadcastDealSlotType,
    val offers: List<MediaRightsAuctionOffer>,
    val seasonYear: Int,
    val triggeredByExpiration: Boolean = false,
    val biddingSession: BroadcastBiddingSession? = null
)

enum class PlayoffStreamCrashChoice(
    val title: String,
    val subtitle: String,
    val cashDeltaMillions: Long,
    val fanSentimentDelta: Int
) {
    FAN_REBATES_SIMULCAST(
        title = "Issue Fan Rebates & Simulcast",
        subtitle = "-\$4M League Cash • +4 Fan Sentiment • Restores emergency OTA mirror",
        cashDeltaMillions = -4L,
        fanSentimentDelta = +4
    ),
    DEMAND_SLA_REBATE(
        title = "Demand Carrier SLA Penalty",
        subtitle = "+\$3M League Cash • -2 Fan Sentiment • Forces streamer infrastructure rebate",
        cashDeltaMillions = +3L,
        fanSentimentDelta = -2
    ),
    ACKNOWLEDGE_AND_MONITOR(
        title = "Acknowledge & Monitor Capacity",
        subtitle = "\$0 Cash • Log incident & keep streaming feed active",
        cashDeltaMillions = 0L,
        fanSentimentDelta = 0
    )
}

data class PlayoffStreamCrashEvent(
    val id: String,
    val seasonYear: Int,
    val roundName: String,
    val streamingPartnerName: String,
    val title: String = "Playoff Stream Crash",
    val summary: String,
    val initialFanSentimentHit: Int = -6,
    val isResolved: Boolean = false,
    val resolutionSummary: String? = null
)

data class BroadcastDealsState(
    val flagshipNetwork: BroadcastSlotDeal? = null,
    val cablePackage: BroadcastSlotDeal? = null,
    val streamingExclusive: BroadcastSlotDeal? = null,
    val expiredSlotQueue: List<BroadcastDealSlotType> = emptyList(),
    val activeAuctionSession: MediaRightsAuctionSession? = null,
    val activeStreamCrashEvent: PlayoffStreamCrashEvent? = null,
    val streamCrashHistory: List<PlayoffStreamCrashEvent> = emptyList(),
    val streamCrashCheckedSeasonYear: Int = 0,
    val networkSatisfaction: Int = 72,
    val lastSummary: String = "3 broadcast rights packages active across Flagship, Cable & Streaming."
) {
    fun withNetworkSatisfactionDelta(delta: Int): BroadcastDealsState =
        copy(networkSatisfaction = (networkSatisfaction + delta).coerceIn(0, 100))

    fun getSlot(slotType: BroadcastDealSlotType): BroadcastSlotDeal? = when (slotType) {
        BroadcastDealSlotType.FLAGSHIP_NETWORK -> flagshipNetwork
        BroadcastDealSlotType.CABLE_PACKAGE -> cablePackage
        BroadcastDealSlotType.STREAMING_EXCLUSIVE -> streamingExclusive
    }

    fun withSlot(slotType: BroadcastDealSlotType, deal: BroadcastSlotDeal?): BroadcastDealsState = when (slotType) {
        BroadcastDealSlotType.FLAGSHIP_NETWORK -> copy(flagshipNetwork = deal)
        BroadcastDealSlotType.CABLE_PACKAGE -> copy(cablePackage = deal)
        BroadcastDealSlotType.STREAMING_EXCLUSIVE -> copy(streamingExclusive = deal)
    }

    fun allActiveDeals(): List<BroadcastSlotDeal> =
        listOfNotNull(flagshipNetwork, cablePackage, streamingExclusive)

    val activeCount: Int
        get() = allActiveDeals().size

    val hasAnyActiveDeal: Boolean
        get() = activeCount > 0

    val totalAnnualPayoutMillions: Long
        get() = allActiveDeals().sumOf { it.annualPayoutMillions.coerceAtLeast(0L) }

    val combinedFanSentimentModifier: Int
        get() = allActiveDeals().sumOf { it.fanSentimentModifier }

    val isStreamingExclusiveActive: Boolean
        get() = streamingExclusive != null
}

data class BroadcastDealsOffseasonOutcome(
    val updatedState: BroadcastDealsState,
    val appliedFanSentimentModifier: Int,
    val expiredSlots: List<BroadcastDealSlotType>,
    val growthNotes: List<String>,
    val headlines: List<String>
)

data class BroadcastSlotSignOutcome(
    val success: Boolean,
    val message: String,
    val signedDeal: BroadcastSlotDeal? = null,
    val upfrontBonusMillions: Long = 0L,
    val updatedState: BroadcastDealsState
)

data class PlayoffStreamCrashResolutionOutcome(
    val success: Boolean,
    val message: String,
    val updatedState: BroadcastDealsState,
    val cashDeltaMillions: Long = 0L,
    val fanSentimentDelta: Int = 0,
    val headline: String = message
)

object BroadcastDealsEngine {

    const val STREAM_CRASH_CHANCE_PCT = 15

    private data class PartnerTemplate(
        val name: String,
        val tagline: String
    )

    private val partnerTemplates: Map<BroadcastArchetype, List<PartnerTemplate>> = mapOf(
        BroadcastArchetype.OVER_THE_AIR_NETWORK to listOf(
            PartnerTemplate("National Prime Broadcast (NPB)", "Coast-to-coast free antenna access in 120M+ households"),
            PartnerTemplate("Continental Free Network (CFN)", "Sunday afternoon showcase & family tailgate reach"),
            PartnerTemplate("Liberty Public Television", "Zero-paywall civic broadcast blanket across every metro")
        ),
        BroadcastArchetype.SPORTS_CABLE to listOf(
            PartnerTemplate("Apex Sports Network (ASN)", "24/7 cable debate shows & weeknight studio doubleheaders"),
            PartnerTemplate("MetroGrid Sports Cable", "Premium bundle carriage fees & prime sports bar saturation"),
            PartnerTemplate("Titan Athletics Network", "High-carriage linear sports tier with heavy ad-inventory split")
        ),
        BroadcastArchetype.TECH_STREAMER to listOf(
            PartnerTemplate("OmniStream Prime", "Global 4K cloud streaming with massive subscriber acquisition cash"),
            PartnerTemplate("Hyperion+ Live", "Interactive tech-giant platform locking marquee games behind paywalls"),
            PartnerTemplate("NovaCloud Sports", "Worldwide digital exclusivity backed by Silicon Valley capital")
        ),
        BroadcastArchetype.LEAGUE_OWNED_APP to listOf(
            PartnerTemplate("Apex Pass Direct (League App)", "Direct-to-fan league subscription app compounding +20% payout/yr"),
            PartnerTemplate("LeagueVision+ D2C", "First-party commissioner streaming platform with zero blackout rules"),
            PartnerTemplate("Apex All-Access App", "Fan-first direct bundle scaling +20% per season as subs compound")
        )
    )

    fun createInitialDealsState(currentYear: Int = 2026): BroadcastDealsState {
        val flagship = BroadcastSlotDeal(
            id = "bdeal_flagship_init",
            slotType = BroadcastDealSlotType.FLAGSHIP_NETWORK,
            partnerName = "National Prime Broadcast (NPB)",
            archetype = BroadcastArchetype.OVER_THE_AIR_NETWORK,
            annualPayoutMillions = 36L,
            startingPayoutMillions = 36L,
            yearsRemaining = 2,
            totalTermYears = 2,
            fanSentimentModifier = BroadcastArchetype.OVER_THE_AIR_NETWORK.fanSentimentModifier,
            annualGrowthRatePct = 0,
            signedYear = currentYear,
            tagline = "Coast-to-coast free antenna access in 120M+ households"
        )
        val cable = BroadcastSlotDeal(
            id = "bdeal_cable_init",
            slotType = BroadcastDealSlotType.CABLE_PACKAGE,
            partnerName = "Apex Sports Network (ASN)",
            archetype = BroadcastArchetype.SPORTS_CABLE,
            annualPayoutMillions = 54L,
            startingPayoutMillions = 54L,
            yearsRemaining = 3,
            totalTermYears = 3,
            fanSentimentModifier = BroadcastArchetype.SPORTS_CABLE.fanSentimentModifier,
            annualGrowthRatePct = 0,
            signedYear = currentYear,
            tagline = "24/7 cable debate shows & weeknight studio doubleheaders"
        )
        val streaming = BroadcastSlotDeal(
            id = "bdeal_stream_init",
            slotType = BroadcastDealSlotType.STREAMING_EXCLUSIVE,
            partnerName = "OmniStream Prime",
            archetype = BroadcastArchetype.TECH_STREAMER,
            annualPayoutMillions = 74L,
            startingPayoutMillions = 74L,
            yearsRemaining = 1,
            totalTermYears = 1,
            fanSentimentModifier = BroadcastArchetype.TECH_STREAMER.fanSentimentModifier,
            annualGrowthRatePct = 0,
            signedYear = currentYear,
            tagline = "Global 4K cloud streaming with massive subscriber acquisition cash"
        )
        return BroadcastDealsState(
            flagshipNetwork = flagship,
            cablePackage = cable,
            streamingExclusive = streaming,
            lastSummary = "3 broadcast rights slots active (+\$164M/yr total • Net ${flagship.fanSentimentModifier + cable.fanSentimentModifier + streaming.fanSentimentModifier} Fan Sentiment/yr)."
        )
    }

    fun requiredArchetypeForSlot(slotType: BroadcastDealSlotType): BroadcastArchetype = when (slotType) {
        BroadcastDealSlotType.FLAGSHIP_NETWORK -> BroadcastArchetype.OVER_THE_AIR_NETWORK
        BroadcastDealSlotType.CABLE_PACKAGE -> BroadcastArchetype.SPORTS_CABLE
        BroadcastDealSlotType.STREAMING_EXCLUSIVE -> BroadcastArchetype.TECH_STREAMER
    }

    private fun payoutRangeForArchetype(archetype: BroadcastArchetype): LongRange = when (archetype) {
        BroadcastArchetype.OVER_THE_AIR_NETWORK -> 32L..46L
        BroadcastArchetype.SPORTS_CABLE -> 50L..66L
        BroadcastArchetype.TECH_STREAMER -> 72L..94L
        BroadcastArchetype.LEAGUE_OWNED_APP -> 18L..26L
    }

    fun generateOffersForSlot(
        slotType: BroadcastDealSlotType,
        seasonYear: Int,
        state: BroadcastDealsState,
        random: Random = Random.Default
    ): List<MediaRightsAuctionOffer> {
        val archetype = requiredArchetypeForSlot(slotType)
        val pool = partnerTemplates[archetype].orEmpty()
        val usedNames = state.allActiveDeals()
            .filter { it.slotType != slotType }
            .map { it.partnerName }
            .toSet()

        // Ensure 3 distinct partners of the slot's designated archetype
        val preferred = pool.filterNot { it.name in usedNames }.shuffled(random)
        val fallback = pool.filter { it.name in usedNames }.shuffled(random)
        val selectedPartners = (preferred + fallback).distinctBy { it.name }.take(3)

        val range = payoutRangeForArchetype(archetype)
        val span = (range.last - range.first).coerceAtLeast(3L)
        val third = (span / 3L).coerceAtLeast(1L)

        // Pair each distinct network with a distinct contract profile (short/high vs balanced vs long/steady)
        val tierProfiles = listOf(
            // High annual cash, shorter commitment
            (range.last - third).coerceAtLeast(range.first)..range.last to 2..3,
            // Balanced market rate & term
            (range.first + third).coerceAtMost(range.last)..(range.last - third).coerceAtLeast(range.first + third) to 3..4,
            // Long-term anchor deal
            range.first..(range.first + third).coerceAtMost(range.last) to 4..5
        ).shuffled(random)

        return selectedPartners.mapIndexed { idx, chosenTemplate ->
            val (payoutRange, termRange) = tierProfiles[idx % tierProfiles.size]
            val safeLow = minOf(payoutRange.first, payoutRange.last)
            val safeHigh = maxOf(payoutRange.first, payoutRange.last)
            val payout = random.nextLong(safeLow, safeHigh + 1)
            val term = random.nextInt(termRange.first, termRange.last + 1)
            val tradeoff = when (archetype) {
                BroadcastArchetype.OVER_THE_AIR_NETWORK ->
                    "Free broadcast reach boosts Fan Sentiment (+5/offseason) with steady medium rights cash."
                BroadcastArchetype.SPORTS_CABLE ->
                    "High cable carriage payout raises Salary Cap, but cord-cutter frustration trims Fan Sentiment (-2/offseason)."
                BroadcastArchetype.TECH_STREAMER ->
                    "Massive streaming rights windfall, but paywall friction (-6 Fan Sentiment) and 15%/yr Playoff Stream Crash risk."
                BroadcastArchetype.LEAGUE_OWNED_APP ->
                    "Starts at low \$${payout}M/yr cash and compounds +20% every season while delighting fans (+8 Fan Sentiment)."
            }
            MediaRightsAuctionOffer(
                id = "mra_${slotType.key}_${archetype.name.lowercase()}_y${seasonYear}_$idx",
                slotType = slotType,
                partnerName = chosenTemplate.name,
                archetype = archetype,
                annualPayoutMillions = payout,
                termYears = term,
                fanSentimentModifier = archetype.fanSentimentModifier,
                annualGrowthRatePct = archetype.annualGrowthRatePct,
                tagline = chosenTemplate.tagline,
                tradeoffNote = tradeoff
            )
        }
    }

    fun ensureSlotBiddingSession(
        session: MediaRightsAuctionSession,
        currentContract: BroadcastContract = BroadcastContract("bc_init", "Active Broadcast", BroadcastPlatform.LINEAR_CABLE, 65L, 3, 1.2),
        teamCount: Int = 12,
        playerRevenueSharePct: Int = 50,
        currentFanbaseMillions: Double = 24.0
    ): BroadcastBiddingSession {
        val existing = session.biddingSession
        if (existing != null && existing.offers.isNotEmpty()) return existing
        return BroadcastBiddingEngine.createSlotSession(
            slotType = session.slotType,
            slotOffers = session.offers,
            currentContract = currentContract,
            teamCount = teamCount,
            playerRevenueSharePct = playerRevenueSharePct,
            currentFanbaseMillions = currentFanbaseMillions,
            currentYear = session.seasonYear
        )
    }

    private fun syncSessionOffersWithBidding(
        session: MediaRightsAuctionSession,
        bidding: BroadcastBiddingSession
    ): MediaRightsAuctionSession {
        val offerById = bidding.offers.associateBy { it.id }
        val updatedOffers = session.offers.map { offer ->
            val negotiated = offerById[offer.id] ?: return@map offer
            offer.copy(
                annualPayoutMillions = negotiated.annualPayoutMillions,
                termYears = negotiated.termYears,
                tradeoffNote = if (negotiated.lumpSumBonusMillions > 0L) {
                    "${negotiated.bidder.name}: +\$${negotiated.lumpSumBonusMillions}M signing bonus • ${negotiated.latestExecutiveNote}"
                } else {
                    offer.tradeoffNote
                }
            )
        }
        return session.copy(offers = updatedOffers, biddingSession = bidding)
    }

    fun openAuctionForSlot(
        state: BroadcastDealsState,
        slotType: BroadcastDealSlotType,
        seasonYear: Int,
        triggeredByExpiration: Boolean = false,
        random: Random = Random.Default,
        currentContract: BroadcastContract = BroadcastContract("bc_init", "Active Broadcast", BroadcastPlatform.LINEAR_CABLE, 65L, 3, 1.2),
        teamCount: Int = 12,
        playerRevenueSharePct: Int = 50,
        currentFanbaseMillions: Double = 24.0
    ): BroadcastDealsState {
        val offers = generateOffersForSlot(
            slotType = slotType,
            seasonYear = seasonYear,
            state = state,
            random = random
        )
        val slotBidding = BroadcastBiddingEngine.createSlotSession(
            slotType = slotType,
            slotOffers = offers,
            currentContract = currentContract,
            teamCount = teamCount,
            playerRevenueSharePct = playerRevenueSharePct,
            currentFanbaseMillions = currentFanbaseMillions,
            currentYear = seasonYear
        )
        val session = MediaRightsAuctionSession(
            id = "auction_${slotType.key}_y${seasonYear}_${random.nextInt(1000, 9999)}",
            slotType = slotType,
            offers = offers,
            seasonYear = seasonYear,
            triggeredByExpiration = triggeredByExpiration,
            biddingSession = slotBidding
        )
        return state.copy(activeAuctionSession = session)
    }

    fun selectAuctionOffer(state: BroadcastDealsState, offerId: String): BroadcastDealsState {
        val session = state.activeAuctionSession ?: return state
        val bidding = ensureSlotBiddingSession(session).copy(selectedOfferId = offerId)
        return state.copy(activeAuctionSession = session.copy(biddingSession = bidding))
    }

    fun runAuctionBiddingRound(
        state: BroadcastDealsState,
        currentContract: BroadcastContract,
        teamCount: Int,
        playerRevenueSharePct: Int,
        currentFanbaseMillions: Double,
        currentYear: Int
    ): BroadcastDealsState {
        val session = state.activeAuctionSession ?: return state
        // Bidding is only allowed while this slot is open / not blocked by an active deal in force
        val existingSlotDeal = state.getSlot(session.slotType)
        if (existingSlotDeal != null && existingSlotDeal.yearsRemaining > 0) {
            return state.copy(
                lastSummary = "Bidding stopped on ${session.slotType.displayName}: ${existingSlotDeal.partnerName} deal is active (${existingSlotDeal.yearsRemaining}y left)."
            )
        }
        val baseBidding = ensureSlotBiddingSession(
            session = session,
            currentContract = currentContract,
            teamCount = teamCount,
            playerRevenueSharePct = playerRevenueSharePct,
            currentFanbaseMillions = currentFanbaseMillions
        )
        val nextBidding = BroadcastBiddingEngine.simulateCompetitiveBiddingRound(
            session = baseBidding,
            currentContract = currentContract,
            teamCount = teamCount,
            playerRevenueSharePct = playerRevenueSharePct,
            currentFanbaseMillions = currentFanbaseMillions,
            currentYear = currentYear
        )
        val syncedSession = syncSessionOffersWithBidding(session, nextBidding)
        return state.copy(
            activeAuctionSession = syncedSession,
            lastSummary = nextBidding.lastEscalationSummary ?: state.lastSummary
        )
    }

    fun updateAuctionOfferTerms(
        state: BroadcastDealsState,
        offerId: String,
        termYears: Int,
        lumpSumBonusMillions: Long,
        annualPayoutMillions: Long,
        currentPatience: Int,
        executiveNote: String,
        digitalExclusivity: Boolean? = null,
        playoffPrimetime: Boolean? = null,
        markCountered: Boolean = false,
        currentContract: BroadcastContract,
        teamCount: Int,
        playerRevenueSharePct: Int,
        currentFanbaseMillions: Double,
        currentYear: Int
    ): BroadcastDealsState {
        val session = state.activeAuctionSession ?: return state
        val baseBidding = ensureSlotBiddingSession(
            session = session,
            currentContract = currentContract,
            teamCount = teamCount,
            playerRevenueSharePct = playerRevenueSharePct,
            currentFanbaseMillions = currentFanbaseMillions
        )
        val nextBidding = BroadcastBiddingEngine.updateOfferTerms(
            session = baseBidding,
            offerId = offerId,
            termYears = termYears,
            lumpSumBonusMillions = lumpSumBonusMillions,
            annualPayoutMillions = annualPayoutMillions,
            currentPatience = currentPatience,
            executiveNote = executiveNote,
            digitalExclusivity = digitalExclusivity,
            playoffPrimetime = playoffPrimetime,
            markCountered = markCountered,
            currentContract = currentContract,
            teamCount = teamCount,
            playerRevenueSharePct = playerRevenueSharePct,
            currentFanbaseMillions = currentFanbaseMillions,
            currentYear = currentYear
        )
        val syncedSession = syncSessionOffersWithBidding(session, nextBidding)
        return state.copy(activeAuctionSession = syncedSession)
    }

    fun signAuctionOffer(
        state: BroadcastDealsState,
        offerId: String,
        currentYear: Int,
        random: Random = Random.Default
    ): BroadcastSlotSignOutcome {
        val session = state.activeAuctionSession
            ?: return BroadcastSlotSignOutcome(
                success = false,
                message = "No active Media Rights Auction session.",
                updatedState = state
            )
        val offer = session.offers.firstOrNull { it.id == offerId }
            ?: return BroadcastSlotSignOutcome(
                success = false,
                message = "Selected media offer was not found.",
                updatedState = state
            )
        val negotiatedOffer = session.biddingSession?.offers?.firstOrNull { it.id == offerId }
        if (negotiatedOffer != null && (negotiatedOffer.bidStatus == BroadcastBidStatus.WITHDRAWN || negotiatedOffer.currentPatience <= 0)) {
            return BroadcastSlotSignOutcome(
                success = false,
                message = "${offer.partnerName} withdrew from negotiations.",
                updatedState = state
            )
        }
        val finalAnnual = negotiatedOffer?.annualPayoutMillions ?: offer.annualPayoutMillions
        val finalTerm = negotiatedOffer?.termYears ?: offer.termYears
        val upfrontBonus = negotiatedOffer?.lumpSumBonusMillions ?: 0L

        val newDeal = BroadcastSlotDeal(
            id = "bdeal_${offer.slotType.key}_y${currentYear}_${random.nextInt(100, 999)}",
            slotType = offer.slotType,
            partnerName = offer.partnerName,
            archetype = offer.archetype,
            annualPayoutMillions = finalAnnual,
            startingPayoutMillions = finalAnnual,
            yearsRemaining = finalTerm,
            totalTermYears = finalTerm,
            fanSentimentModifier = offer.fanSentimentModifier,
            annualGrowthRatePct = offer.annualGrowthRatePct,
            signedYear = currentYear,
            tagline = offer.tagline
        )

        val remainingQueue = state.expiredSlotQueue.filterNot { it == offer.slotType }
        val updatedWithDeal = state.withSlot(offer.slotType, newDeal)
            .copy(expiredSlotQueue = remainingQueue)

        val nextState = if (remainingQueue.isNotEmpty()) {
            openAuctionForSlot(
                state = updatedWithDeal,
                slotType = remainingQueue.first(),
                seasonYear = currentYear,
                triggeredByExpiration = true,
                random = random
            )
        } else {
            updatedWithDeal.copy(activeAuctionSession = null)
        }

        val sentimentTag = if (newDeal.fanSentimentModifier >= 0) {
            "+${newDeal.fanSentimentModifier}"
        } else {
            "${newDeal.fanSentimentModifier}"
        }
        val growthNote = if (newDeal.annualGrowthRatePct > 0) " (+${newDeal.annualGrowthRatePct}%/yr growth)" else ""
        val bonusNote = if (upfrontBonus > 0L) " + \$${upfrontBonus}M Upfront" else ""
        val summary = "BROADCAST SIGNED (${offer.slotType.displayName}): ${newDeal.partnerName} (${newDeal.archetype.displayName}) for \$${newDeal.annualPayoutMillions}M/yr$growthNote$bonusNote • ${newDeal.yearsRemaining}Y • $sentimentTag Fan Sentiment."

        return BroadcastSlotSignOutcome(
            success = true,
            message = summary,
            signedDeal = newDeal,
            upfrontBonusMillions = upfrontBonus,
            updatedState = nextState.copy(lastSummary = summary)
        )
    }

    fun expireSlotNow(
        state: BroadcastDealsState,
        slotType: BroadcastDealSlotType,
        currentYear: Int,
        random: Random = Random.Default
    ): BroadcastDealsState {
        val cleared = state.withSlot(slotType, null)
        val queue = (state.expiredSlotQueue + slotType).distinct()
        return openAuctionForSlot(
            state = cleared.copy(
                expiredSlotQueue = queue,
                lastSummary = "${slotType.displayName} rights expired — Media Rights Auction opened."
            ),
            slotType = slotType,
            seasonYear = currentYear,
            triggeredByExpiration = true,
            random = random
        )
    }

    fun advanceOffseasonDeals(
        state: BroadcastDealsState,
        nextYear: Int,
        random: Random = Random.Default
    ): BroadcastDealsOffseasonOutcome {
        val combinedSentiment = state.combinedFanSentimentModifier
        val expiredSlots = mutableListOf<BroadcastDealSlotType>()
        val growthNotes = mutableListOf<String>()
        val headlines = mutableListOf<String>()

        var nextState = state
        BroadcastDealSlotType.entries.forEach { slot ->
            val currentDeal = state.getSlot(slot)
            if (currentDeal == null) {
                expiredSlots.add(slot)
            } else {
                val nextYears = currentDeal.yearsRemaining - 1
                if (nextYears <= 0) {
                    nextState = nextState.withSlot(slot, null)
                    expiredSlots.add(slot)
                    headlines.add("MEDIA RIGHTS EXPIRED: ${slot.displayName} deal with ${currentDeal.partnerName} concluded — auction open!")
                } else {
                    val grownPayout = if (currentDeal.archetype == BroadcastArchetype.LEAGUE_OWNED_APP || currentDeal.annualGrowthRatePct > 0) {
                        val pct = currentDeal.annualGrowthRatePct.coerceAtLeast(20)
                        val stepped = (currentDeal.annualPayoutMillions * (1.0 + pct / 100.0)).roundToLong()
                            .coerceAtLeast(currentDeal.annualPayoutMillions + 2L)
                        growthNotes.add("${currentDeal.partnerName} grew +$pct% (\$${currentDeal.annualPayoutMillions}M -> \$${stepped}M/yr)")
                        stepped
                    } else {
                        currentDeal.annualPayoutMillions
                    }
                    nextState = nextState.withSlot(
                        slot,
                        currentDeal.copy(
                            annualPayoutMillions = grownPayout,
                            yearsRemaining = nextYears
                        )
                    )
                }
            }
        }

        if (growthNotes.isNotEmpty()) {
            headlines.add("LEAGUE APP GROWTH (+20%): ${growthNotes.joinToString("; ")}.")
        }
        if (combinedSentiment != 0) {
            val sign = if (combinedSentiment > 0) "+$combinedSentiment" else "$combinedSentiment"
            headlines.add("OFFSEASON BROADCAST SENTIMENT: Active media mix shifted Fan Sentiment by $sign.")
        }

        val queue = expiredSlots.distinct()
        nextState = nextState.copy(
            expiredSlotQueue = queue,
            lastSummary = when {
                queue.isNotEmpty() -> "Media Rights Auction opened for ${queue.joinToString(", ") { it.displayName }}!"
                growthNotes.isNotEmpty() -> growthNotes.first()
                else -> "All 3 broadcast rights slots active (+\$${nextState.totalAnnualPayoutMillions}M/yr total)."
            }
        )

        if (queue.isNotEmpty()) {
            nextState = openAuctionForSlot(
                state = nextState,
                slotType = queue.first(),
                seasonYear = nextYear,
                triggeredByExpiration = true,
                random = random
            )
        }

        return BroadcastDealsOffseasonOutcome(
            updatedState = nextState,
            appliedFanSentimentModifier = combinedSentiment,
            expiredSlots = queue,
            growthNotes = growthNotes,
            headlines = headlines
        )
    }

    fun maybeTriggerPlayoffStreamCrash(
        state: BroadcastDealsState,
        seasonYear: Int,
        roundName: String,
        random: Random = Random.Default
    ): Pair<BroadcastDealsState, PlayoffStreamCrashEvent?> {
        val streamingDeal = state.streamingExclusive ?: return state to null
        if (state.activeStreamCrashEvent != null) return state to null
        if (state.streamCrashCheckedSeasonYear == seasonYear) return state to null

        val checkedState = state.copy(streamCrashCheckedSeasonYear = seasonYear)
        if (random.nextInt(100) >= STREAM_CRASH_CHANCE_PCT) {
            return checkedState to null
        }

        val event = PlayoffStreamCrashEvent(
            id = "stream_crash_y${seasonYear}_${random.nextInt(1000, 9999)}",
            seasonYear = seasonYear,
            roundName = roundName,
            streamingPartnerName = streamingDeal.partnerName,
            title = "Playoff Stream Crash",
            summary = "${streamingDeal.partnerName} CDN servers overloaded during $roundName crunch time, locking millions of subscribers out of the live stream and sparking Fan Sentiment backlash (-6)."
        )
        val updatedState = checkedState.copy(
            activeStreamCrashEvent = event,
            streamCrashHistory = (listOf(event) + checkedState.streamCrashHistory).take(15),
            lastSummary = "PLAYOFF STREAM CRASH: ${streamingDeal.partnerName} suffered a major outage during $roundName!"
        )
        return updatedState to event
    }

    fun resolvePlayoffStreamCrash(
        state: BroadcastDealsState,
        choice: PlayoffStreamCrashChoice,
        cashReservesMillions: Long
    ): PlayoffStreamCrashResolutionOutcome {
        val event = state.activeStreamCrashEvent
            ?: return PlayoffStreamCrashResolutionOutcome(
                success = false,
                message = "No active Playoff Stream Crash event.",
                updatedState = state
            )

        if (choice.cashDeltaMillions < 0L && cashReservesMillions < -choice.cashDeltaMillions) {
            return PlayoffStreamCrashResolutionOutcome(
                success = false,
                message = "Insufficient League Cash (\$${-choice.cashDeltaMillions}M required).",
                updatedState = state
            )
        }

        val resolved = event.copy(
            isResolved = true,
            resolutionSummary = "${choice.title} (Y${event.seasonYear} ${event.roundName})"
        )
        val nextHistory = state.streamCrashHistory.map { if (it.id == resolved.id) resolved else it }
        val headline = "STREAM CRASH RESPONSE: ${choice.title} resolved the ${event.streamingPartnerName} outage."

        return PlayoffStreamCrashResolutionOutcome(
            success = true,
            message = headline,
            updatedState = state.copy(
                activeStreamCrashEvent = null,
                streamCrashHistory = nextHistory,
                lastSummary = headline
            ),
            cashDeltaMillions = choice.cashDeltaMillions,
            fanSentimentDelta = choice.fanSentimentDelta,
            headline = headline
        )
    }
}
