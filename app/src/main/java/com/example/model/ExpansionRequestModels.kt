package com.example.model

import kotlin.math.roundToLong

enum class ExpansionApplicationStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    DECLINED("Declined")
}

enum class ExpansionArenaTier(
    val displayName: String,
    val capacity: Int,
    val buildCostMillions: Long,
    val sponsorBoostMillions: Long,
    val readinessSummary: String
) {
    BOUTIQUE_MODERN(
        displayName = "Boutique Modern Bowl",
        capacity = 18500,
        buildCostMillions = 18L,
        sponsorBoostMillions = 6L,
        readinessSummary = "18,500-seat Boutique Modern Bowl (Commissioned)"
    ),
    PREMIER_ARENA(
        displayName = "Premier Metro Arena",
        capacity = 21500,
        buildCostMillions = 32L,
        sponsorBoostMillions = 12L,
        readinessSummary = "21,500-seat Premier Metro Arena (Commissioned)"
    ),
    MEGAPLEX_DOME(
        displayName = "Global Megaplex Dome",
        capacity = 24500,
        buildCostMillions = 48L,
        sponsorBoostMillions = 20L,
        readinessSummary = "24,500-seat Global Megaplex Dome (Commissioned)"
    )
}

data class MarketCostBenefitAnalysis(
    val cityId: String,
    val cityName: String,
    val upfrontArenaBuildCostMillions: Long,
    val expansionBuyInFeeMillions: Long,
    val totalCapitalOutlayMillions: Long,
    val projectedAnnualRevenueMillions: Long,
    val projectedAnnualOperatingCostMillions: Long,
    val projectedNetAnnualBenefitMillions: Long,
    val paybackYears: Double,
    val fiveYearRoiPct: Double,
    val cbaGrade: String,
    val recommendationNote: String,
    val hasConstructedArena: Boolean
)

data class ExpansionRequestImpact(
    val currentLeagueMarketReachMillions: Double,
    val projectedMarketReachGainMillions: Double,
    val projectedMarketReachGainPct: Double,
    val projectedPostApprovalMarketReachMillions: Double,
    val currentAnnualLeagueRevenueMillions: Long,
    val projectedAnnualBroadcastUpliftMillions: Long,
    val projectedAnnualLocalSponsorRevenueMillions: Long,
    val projectedAnnualGateRevenueMillions: Long,
    val projectedAnnualRevenueGainMillions: Long,
    val projectedAnnualRevenueGainPct: Double,
    val projectedPostApprovalAnnualRevenueMillions: Long,
    val immediateExpansionFeeMillions: Long,
    val projectedValuationUpliftMillions: Long,
    val perTeamBroadcastDilutionNote: String
)

data class ExpansionRequest(
    val id: String,
    val city: MarketCity,
    val proposedNickname: String,
    val brandColorHex: Long,
    val secondaryColorHex: Long = FranchiseIdentityEngine.defaultSecondaryFor(brandColorHex),
    val ownershipType: OwnershipType,
    val ownerArchetype: OwnerArchetype,
    val ownershipGroupName: String,
    val ownerFullName: String,
    val bidSummary: String,
    val arenaPlanSummary: String,
    val requestedYear: Int,
    val requestedWeek: Int,
    val status: ExpansionApplicationStatus = ExpansionApplicationStatus.PENDING,
    val decisionNotes: String = "",
    val impact: ExpansionRequestImpact
)

object ExpansionRequestEngine {

    private val defaultNicknamesByCityId = mapOf(
        "city_london" to "Monarchs",
        "city_tokyo" to "Shoguns",
        "city_mexico" to "Aztecas",
        "city_berlin" to "Eagles",
        "city_toronto" to "Northmen",
        "city_vancouver" to "Cascadia",
        "city_atlanta" to "Phoenix",
        "city_nashville" to "Sounds",
        "city_paris" to "Lumiere",
        "city_prospect_boston" to "Minutemen",
        "city_prospect_sf" to "Founders",
        "city_prospect_miami" to "Flamingos",
        "city_prospect_phoenix" to "Suns",
        "city_prospect_sd" to "Breakers",
        "city_prospect_philly" to "Liberty",
        "city_prospect_charlotte" to "Crowns",
        "city_prospect_slc" to "Peaks",
        "city_prospect_portland" to "Pioneers",
        "city_prospect_sa" to "Guardians",
        "city_prospect_kc" to "Royals",
        "city_prospect_dallas" to "Mavericks",
        "city_prospect_houston" to "Comets",
        "city_prospect_washington" to "Monuments",
        "city_prospect_denver" to "Summit",
        "city_prospect_detroit" to "Forge",
        "city_prospect_minneapolis" to "Northstars",
        "city_prospect_cleveland" to "Rockers",
        "city_prospect_pittsburgh" to "Ironclads",
        "city_prospect_baltimore" to "Clippers",
        "city_prospect_tampa" to "Corsairs",
        "city_prospect_cincinnati" to "Riverboats",
        "city_prospect_stlouis" to "Spirits",
        "city_prospect_indianapolis" to "Racers",
        "city_prospect_milwaukee" to "Admirals",
        "city_prospect_neworleans" to "Brass",
        "city_prospect_orlando" to "Solar",
        "city_prospect_columbus" to "Aviators",
        "city_prospect_buffalo" to "Blizzard",
        "city_prospect_jacksonville" to "Gators",
        "city_prospect_greenbay" to "Norsemen",
        "city_prospect_memphis" to "Pharaohs",
        "city_prospect_okc" to "Twisters",
        "city_prospect_sacramento" to "Goldminers",
        "city_prospect_raleigh" to "Oaks",
        "city_prospect_sanjose" to "Quakes",
        "city_prospect_hartford" to "Whalers",
        "city_prospect_calgary" to "Stampeders",
        "city_prospect_edmonton" to "Aurora",
        "city_prospect_ottawa" to "Capitals",
        "city_prospect_winnipeg" to "Voyageurs",
        "city_prospect_hamilton" to "Ironmen",
        "city_prospect_regina" to "Roughriders",
        "city_prospect_montreal" to "Royals",
        "city_prospect_monterrey" to "Sultans",
        "city_prospect_guadalajara" to "Jaguars",
        "city_prospect_tijuana" to "Frontera",
        "city_prospect_puebla" to "Angels",
        "city_prospect_manchester" to "Citizens",
        "city_prospect_liverpool" to "Mersey",
        "city_prospect_glasgow" to "Thistles",
        "city_prospect_milan" to "Vipers",
        "city_prospect_turin" to "Toro",
        "city_prospect_naples" to "Partenopei",
        "city_prospect_dortmund" to "Borussia",
        "city_prospect_frankfurt" to "Main",
        "city_prospect_hamburg" to "Hanseatics",
        "city_prospect_marseille" to "Phocaeans",
        "city_prospect_lyon" to "Lions",
        "city_prospect_lisbon" to "Navigators",
        "city_prospect_porto" to "Dragons",
        "city_prospect_athens" to "Olympians",
        "city_prospect_istanbul" to "Bosphorus",
        "city_prospect_brussels" to "Eurostars",
        "city_prospect_vienna" to "Danube",
        "city_prospect_stockholm" to "Crowns",
        "city_prospect_copenhagen" to "Vikings",
        "city_prospect_warsaw" to "Hussars",
        "city_prospect_lima" to "Incas",
        "city_prospect_medellin" to "Verdolagas",
        "city_prospect_montevideo" to "Celeste",
        "city_prospect_belohorizonte" to "Miners",
        "city_prospect_portoalegre" to "Gauchos",
        "city_prospect_salvador" to "Bahia",
        "city_prospect_curitiba" to "Parana",
        "city_prospect_rosario" to "Canallas",
        "city_prospect_cordoba" to "Matadores",
        "city_prospect_quito" to "Equinox",
        "city_prospect_guayaquil" to "Pacifico",
        "city_prospect_asuncion" to "Guarani",
        "city_prospect_shanghai" to "Sharks",
        "city_prospect_beijing" to "Emperors",
        "city_prospect_guangzhou" to "Tigers",
        "city_prospect_shenzhen" to "Leopards",
        "city_prospect_hongkong" to "Dragons",
        "city_prospect_osaka" to "Buffaloes",
        "city_prospect_mumbai" to "Monsoon",
        "city_prospect_delhi" to "Capitals",
        "city_prospect_bengaluru" to "Challengers",
        "city_prospect_jakarta" to "Garudas",
        "city_prospect_bangkok" to "Elephants",
        "city_prospect_taipei" to "Braves",
        "city_prospect_hcmc" to "Rising",
        "city_prospect_kualalumpur" to "Harimau",
        "city_prospect_busan" to "Giants",
        "city_prospect_riyadh" to "Falcons",
        "city_prospect_doha" to "Oryx",
        "city_prospect_auckland" to "Breakers"
    )

    private val archetypeRotation = listOf(
        OwnerArchetype.GLOBAL_EXPANSIONIST,
        OwnerArchetype.BROADCAST_SHOWMAN,
        OwnerArchetype.PLAYERS_FIRST_PATRON,
        OwnerArchetype.ANALYTICS_VISIONARY,
        OwnerArchetype.COMMUNITY_STEWARD
    )

    private val ownershipRotation = listOf(
        OwnershipType.SOVEREIGN_SYNDICATE,
        OwnershipType.TECH_BILLIONAIRE,
        OwnershipType.MEDIA_MOGUL,
        OwnershipType.PRIVATE_EQUITY,
        OwnershipType.COMMUNITY_TRUST
    )

    fun computeMarketReachGainMillions(city: MarketCity): Double {
        val raw = (city.populationMillions * 0.35) +
            (city.sportsAppetite / 250.0) +
            if (city.isInternational) 0.5 else 0.1
        return (Math.round(raw.coerceAtLeast(0.5) * 10.0) / 10.0)
    }

    fun computeLocalSponsorRevenueMillions(city: MarketCity): Long {
        return (city.populationMillions * city.tier.mediaMultiplier * 3.8)
            .roundToLong()
            .coerceAtLeast(city.localSponsorDepthMillions.coerceAtLeast(18L))
    }

    fun computeAnnualBroadcastUpliftMillions(city: MarketCity): Long {
        val intlBonus = if (city.isInternational) 12.0 else 5.0
        val digitalFactor = city.digitalStreamingIndex * 0.08
        val marketFeeFactor = city.expansionFeeMillions * 0.12
        return (intlBonus + digitalFactor + marketFeeFactor).roundToLong().coerceAtLeast(8L)
    }

    fun computeAnnualGateRevenueMillions(city: MarketCity): Long {
        val estimatedTicketPrice = 60.0 + (city.medianIncomeK * 0.25)
        val attendanceFactor = (city.sportsAppetite / 100.0).coerceIn(0.65, 0.99)
        val rawGate = (city.arenaCapacity * attendanceFactor * estimatedTicketPrice * 8.0) / 1_000_000.0
        return rawGate.roundToLong().coerceAtLeast(6L)
    }

    fun estimateCurrentAnnualLeagueRevenueMillions(
        franchises: List<Franchise>,
        activeBroadcast: BroadcastContract,
        activeSponsorship: ActiveLeagueSponsorship
    ): Long {
        val broadcastAnnual = activeBroadcast.annualPayoutMillions
        val sponsorAnnual = franchises.sumOf {
            it.localSponsorRevenueMillions.toDouble() + it.facilities.annualSuitePremiumMillions
        }.roundToLong()
        val gateAnnual = franchises.sumOf { team ->
            val occ = (team.fanLoyalty / 100.0).coerceIn(0.55, 0.98)
            ((team.stadiumCapacity * occ * team.ticketPrice * 8.0) / 1_000_000.0)
                .roundToLong()
                .coerceAtLeast(4L)
        }
        val leagueSponsorAnnual = activeSponsorship.annualPayoutMillions
        return (broadcastAnnual + sponsorAnnual + gateAnnual + leagueSponsorAnnual).coerceAtLeast(20L)
    }

    fun evaluateImpact(
        city: MarketCity,
        currentFranchises: List<Franchise>,
        activeBroadcast: BroadcastContract,
        activeSponsorship: ActiveLeagueSponsorship,
        currentMarketReachMillions: Double
    ): ExpansionRequestImpact {
        val safeReach = currentMarketReachMillions.coerceAtLeast(1.0)
        val reachGain = computeMarketReachGainMillions(city)
        val reachGainPct = Math.round(((reachGain / safeReach) * 100.0) * 10.0) / 10.0
        val postReach = Math.round((safeReach + reachGain) * 10.0) / 10.0

        val currentAnnualRev = estimateCurrentAnnualLeagueRevenueMillions(
            franchises = currentFranchises,
            activeBroadcast = activeBroadcast,
            activeSponsorship = activeSponsorship
        )
        val broadcastUplift = computeAnnualBroadcastUpliftMillions(city)
        val localSponsor = computeLocalSponsorRevenueMillions(city)
        val annualGate = computeAnnualGateRevenueMillions(city)
        val totalRevGain = broadcastUplift + localSponsor + annualGate
        val revGainPct = Math.round(((totalRevGain.toDouble() / currentAnnualRev.toDouble()) * 100.0) * 10.0) / 10.0
        val postAnnualRev = currentAnnualRev + totalRevGain

        val teamCount = currentFranchises.size.coerceAtLeast(1)
        val beforeBroadcastShare = Math.round((activeBroadcast.annualPayoutMillions.toDouble() / teamCount) * 10.0) / 10.0
        val afterBroadcastShare = Math.round(((activeBroadcast.annualPayoutMillions + broadcastUplift).toDouble() / (teamCount + 1)) * 10.0) / 10.0
        val shareDelta = Math.round((afterBroadcastShare - beforeBroadcastShare) * 10.0) / 10.0
        val dilutionNote = if (shareDelta >= 0.0) {
            "Per-team national TV share improves +\$${shareDelta}M/yr (${teamCount + 1}-way split offset by rights escalator)."
        } else {
            "Per-team national TV split shifts ${shareDelta}M/yr initially, offset by +\$${city.expansionFeeMillions}M fee payout."
        }

        return ExpansionRequestImpact(
            currentLeagueMarketReachMillions = Math.round(safeReach * 10.0) / 10.0,
            projectedMarketReachGainMillions = reachGain,
            projectedMarketReachGainPct = reachGainPct,
            projectedPostApprovalMarketReachMillions = postReach,
            currentAnnualLeagueRevenueMillions = currentAnnualRev,
            projectedAnnualBroadcastUpliftMillions = broadcastUplift,
            projectedAnnualLocalSponsorRevenueMillions = localSponsor,
            projectedAnnualGateRevenueMillions = annualGate,
            projectedAnnualRevenueGainMillions = totalRevGain,
            projectedAnnualRevenueGainPct = revGainPct,
            projectedPostApprovalAnnualRevenueMillions = postAnnualRev,
            immediateExpansionFeeMillions = city.expansionFeeMillions,
            projectedValuationUpliftMillions = city.expansionFeeMillions * 2L,
            perTeamBroadcastDilutionNote = dilutionNote
        )
    }

    fun buildRequestForCity(
        city: MarketCity,
        franchises: List<Franchise>,
        activeBroadcast: BroadcastContract,
        activeSponsorship: ActiveLeagueSponsorship,
        currentMarketReachMillions: Double,
        seasonYear: Int,
        week: Int,
        indexSeed: Int = 0
    ): ExpansionRequest {
        val hashIdx = kotlin.math.abs(city.id.hashCode()) + indexSeed
        val nickname = defaultNicknamesByCityId[city.id]
            ?: listOf("Stallions", "Monarchs", "Titans", "Voyagers", "Guardians", "Legends")[hashIdx % 6]
        val ownershipType = if (city.isInternational) {
            OwnershipType.SOVEREIGN_SYNDICATE
        } else {
            ownershipRotation[hashIdx % ownershipRotation.size]
        }
        val archetype = if (city.isInternational) {
            OwnerArchetype.GLOBAL_EXPANSIONIST
        } else {
            archetypeRotation[hashIdx % archetypeRotation.size]
        }
        val palette = FranchiseIdentityEngine.brandColorPalette
        val colorHex = palette[hashIdx % palette.size].hex
        val secondaryColorHex = palette[(hashIdx + 7) % palette.size].hex
            .let { if (it == colorHex) FranchiseIdentityEngine.defaultSecondaryFor(colorHex) else it }
        val previewOwnership = OwnerGovernanceEngine.buildExpansionOwnershipGroup(
            city = city,
            ownershipType = ownershipType,
            existingFranchises = franchises,
            preferredArchetype = archetype,
            customOwnerName = null
        )

        val impact = evaluateImpact(
            city = city,
            currentFranchises = franchises,
            activeBroadcast = activeBroadcast,
            activeSponsorship = activeSponsorship,
            currentMarketReachMillions = currentMarketReachMillions
        )

        val gatewayTag = if (city.isInternational) "international flagship" else "${city.region} high-growth"
        val bidSummary = "${city.investorGroupProfile} proposes an expansion charter for the ${city.name} $nickname " +
            "with \$${city.expansionFeeMillions}M capital commitment into a $gatewayTag territory (${city.populationMillions}M metro)."
        val arenaPlanSummary = "${city.arenaName} (${city.arenaCapacity} seats) — ${city.arenaReadinessStatus}."

        return ExpansionRequest(
            id = "req_${city.id}_y${seasonYear}_w$week",
            city = city,
            proposedNickname = nickname,
            brandColorHex = colorHex,
            secondaryColorHex = secondaryColorHex,
            ownershipType = ownershipType,
            ownerArchetype = previewOwnership.primaryOwner.archetype,
            ownershipGroupName = previewOwnership.name,
            ownerFullName = previewOwnership.primaryOwner.fullName,
            bidSummary = bidSummary,
            arenaPlanSummary = arenaPlanSummary,
            requestedYear = seasonYear,
            requestedWeek = week,
            status = ExpansionApplicationStatus.PENDING,
            impact = impact
        )
    }

    fun seedInitialRequests(
        cities: List<MarketCity>,
        franchises: List<Franchise>,
        activeBroadcast: BroadcastContract,
        activeSponsorship: ActiveLeagueSponsorship,
        currentMarketReachMillions: Double = 18.2,
        seasonYear: Int = 2026,
        week: Int = 1
    ): List<ExpansionRequest> {
        val candidates = cities
            .filter { !it.hasFranchise }
            .sortedByDescending { it.overallViabilityScore }
            .take(4)

        return candidates.mapIndexed { idx, city ->
            buildRequestForCity(
                city = city,
                franchises = franchises,
                activeBroadcast = activeBroadcast,
                activeSponsorship = activeSponsorship,
                currentMarketReachMillions = currentMarketReachMillions,
                seasonYear = seasonYear,
                week = week,
                indexSeed = idx
            )
        }
    }

    fun recalculateImpacts(
        requests: List<ExpansionRequest>,
        franchises: List<Franchise>,
        activeBroadcast: BroadcastContract,
        activeSponsorship: ActiveLeagueSponsorship,
        currentMarketReachMillions: Double
    ): List<ExpansionRequest> {
        return requests.map { req ->
            req.copy(
                impact = evaluateImpact(
                    city = req.city,
                    currentFranchises = franchises,
                    activeBroadcast = activeBroadcast,
                    activeSponsorship = activeSponsorship,
                    currentMarketReachMillions = currentMarketReachMillions
                )
            )
        }
    }

    fun analyzeMarketCostBenefit(
        city: MarketCity,
        franchises: List<Franchise>,
        activeBroadcast: BroadcastContract,
        activeSponsorship: ActiveLeagueSponsorship
    ): MarketCostBenefitAnalysis {
        val estimatedArenaCost = if (city.hasBuiltExpansionArena && city.arenaBuildCostSpentMillions > 0L) {
            city.arenaBuildCostSpentMillions
        } else {
            when (city.tier) {
                MarketTier.TIER_1_MEGA, MarketTier.INTERNATIONAL_GATEWAY -> ExpansionArenaTier.PREMIER_ARENA.buildCostMillions
                MarketTier.HIGH_GROWTH_SUNBELT, MarketTier.TECH_INNOVATION_HUB, MarketTier.REGIONAL_HEARTLAND -> ExpansionArenaTier.BOUTIQUE_MODERN.buildCostMillions
            }
        }

        val broadcastUplift = computeAnnualBroadcastUpliftMillions(city)
        val localSponsor = computeLocalSponsorRevenueMillions(city)
        val gateRevenue = computeAnnualGateRevenueMillions(city)
        val annualRevenue = broadcastUplift + localSponsor + gateRevenue

        val safeTeams = franchises.size.coerceAtLeast(1)
        val broadcastSplitDilution = ((activeBroadcast.annualPayoutMillions.toDouble() / safeTeams) -
            (activeBroadcast.annualPayoutMillions.toDouble() / (safeTeams + 1))).roundToLong().coerceAtLeast(1L)
        val sponsorLoad = ((activeSponsorship.annualPayoutMillions * 0.04) + (city.competingMajorTeamsCount * 2.5)).roundToLong()
        val travelAndOpsCost = (if (city.isInternational) 12L else 7L) + broadcastSplitDilution + sponsorLoad
        val netAnnualBenefit = (annualRevenue - travelAndOpsCost).coerceAtLeast(4L)

        val capitalBasis = estimatedArenaCost.coerceAtLeast(10L)
        val totalCapitalOutlay = if (city.hasBuiltExpansionArena) 0L else estimatedArenaCost
        val paybackYears = (Math.round((capitalBasis.toDouble() / netAnnualBenefit.toDouble()) * 10.0) / 10.0)
            .coerceIn(0.4, 15.0)
        val fiveYearNetValue = (netAnnualBenefit * 5L) + city.expansionFeeMillions - capitalBasis
        val fiveYearRoiPct = Math.round(((fiveYearNetValue.toDouble() / capitalBasis.toDouble()) * 100.0) * 10.0) / 10.0

        val cbaGrade = when {
            fiveYearRoiPct >= 260.0 && netAnnualBenefit >= 28L -> "A+"
            fiveYearRoiPct >= 190.0 && netAnnualBenefit >= 22L -> "A"
            fiveYearRoiPct >= 130.0 -> "B+"
            fiveYearRoiPct >= 75.0 -> "B"
            else -> "C"
        }

        val recommendationNote = buildString {
            if (city.hasBuiltExpansionArena) {
                append("${city.expansionArenaTierName.ifBlank { city.arenaName }} already funded. ")
            } else {
                append("Requires \$${estimatedArenaCost}M arena outlay (${paybackYears}y payback). ")
            }
            append("Generates +\$${netAnnualBenefit}M/yr net surplus vs \$${travelAndOpsCost}M/yr travel & TV dilution cost.")
        }

        return MarketCostBenefitAnalysis(
            cityId = city.id,
            cityName = city.name,
            upfrontArenaBuildCostMillions = estimatedArenaCost,
            expansionBuyInFeeMillions = city.expansionFeeMillions,
            totalCapitalOutlayMillions = totalCapitalOutlay,
            projectedAnnualRevenueMillions = annualRevenue,
            projectedAnnualOperatingCostMillions = travelAndOpsCost,
            projectedNetAnnualBenefitMillions = netAnnualBenefit,
            paybackYears = paybackYears,
            fiveYearRoiPct = fiveYearRoiPct,
            cbaGrade = cbaGrade,
            recommendationNote = recommendationNote,
            hasConstructedArena = city.hasBuiltExpansionArena
        )
    }
}
