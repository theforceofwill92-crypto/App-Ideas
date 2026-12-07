package com.example.model

import com.example.data.InitialLeagueData
import kotlin.math.roundToInt
import kotlin.random.Random

enum class CurrencySqueezeChoice(
    val title: String,
    val badge: String,
    val summary: String
) {
    COVER_FROM_FX_RESERVE(
        title = "Subsidize via League FX Stabilization Fund",
        badge = "League Covers Gap • +4 Intl Owner",
        summary = "Absorb the exchange-rate shortfall directly from Commissioner cash reserves so non-US rosters stay intact."
    ),
    GRANT_FX_CAP_WAIVER(
        title = "Issue Temporary FX Cap Exemption",
        badge = "$0 Cash • +3 Union • -3 Domestic Owners",
        summary = "Grant affected non-US clubs temporary cap room above USD thresholds for this season without spending league cash."
    ),
    ENFORCE_HARD_USD_CONVERSION(
        title = "Enforce Hard USD Cap Conversion",
        badge = "$0 Cash • -6 Morale on Non-US Clubs",
        summary = "Force non-US owners to cover payroll gaps locally, straining club morale and raising rival-league flight risk."
    )
}

data class CurrencyExchangeSqueezeEvent(
    val id: String,
    val seasonYear: Int,
    val weekNumber: Int,
    val affectedFranchiseIds: List<String>,
    val affectedTeamNames: List<String>,
    val currencySummary: String,
    val fxSwingPct: Int,
    val payrollGapMillions: Long,
    val headline: String,
    val isResolved: Boolean = false,
    val chosenChoice: CurrencySqueezeChoice? = null,
    val resolutionSummary: String = ""
)

enum class BorderDelayChoice(
    val title: String,
    val badge: String,
    val summary: String
) {
    EXPEDITE_DIPLOMATIC_CHARTER(
        title = "Expedite Diplomatic Customs Clearance",
        badge = "-$2M Cash • Clear Full Lineup",
        summary = "Pay priority port-of-entry and charter clearance fees to rush passports & gear through customs with zero lineup loss."
    ),
    GRANT_24H_TRAVEL_WAIVER(
        title = "Grant 24-Hour Travel Buffer Window",
        badge = "-$1M TV Fee • +6 Travel Fatigue",
        summary = "Push tip-off back 24 hours so players clear customs legally, incurring minor broadcast fee & overnight fatigue."
    ),
    PLAY_SHORTHANDED_SLOT(
        title = "Enforce Original Broadcast Slot",
        badge = "$0 Cash • +12 Fatigue • -4 Morale",
        summary = "Keep the scheduled broadcast window; the delayed visiting club arrives exhausted right before kickoff."
    )
}

data class BorderVisaCustomsDelayEvent(
    val id: String,
    val seasonYear: Int,
    val weekNumber: Int,
    val matchId: String,
    val matchupTitle: String,
    val travelingFranchiseId: String,
    val travelingFranchiseName: String,
    val originCountry: String,
    val destinationCountry: String,
    val checkpointLabel: String,
    val delayedPlayersSummary: String,
    val headline: String,
    val isResolved: Boolean = false,
    val chosenChoice: BorderDelayChoice? = null,
    val resolutionSummary: String = ""
)

data class InternationalOperationsState(
    val activeCurrencySqueeze: CurrencyExchangeSqueezeEvent? = null,
    val activeBorderDelayEvent: BorderVisaCustomsDelayEvent? = null,
    val currencySqueezeTriggeredYear: Int? = null,
    val lastBorderDelayYear: Int = 0,
    val lastBorderDelayWeek: Int = 0,
    val totalFxSubsidiesSpentMillions: Long = 0L,
    val totalCustomsExpeditesSpentMillions: Long = 0L,
    val eventHistory: List<String> = emptyList(),
    val lastSummary: String = "Cross-border currency & visa operations clear."
)

data class CrossBorderResolutionOutcome(
    val updatedState: InternationalOperationsState,
    val updatedFranchises: List<Franchise>,
    val cashDeltaMillions: Long,
    val ownerApprovalDelta: Int,
    val unionSatisfactionDelta: Int,
    val fanSentimentDelta: Int,
    val headline: String
)

object InternationalOperationsEngine {

    private val cityCountryLookup: Map<String, String> by lazy {
        (InitialLeagueData.getDefaultCities() + InitialLeagueData.getProspectiveMarketPool())
            .associate { it.name.trim().lowercase() to it.country }
    }

    fun resolveFranchiseCountry(
        franchise: Franchise,
        cities: List<MarketCity> = emptyList()
    ): String {
        val byId = cities.firstOrNull { it.id == franchise.cityId }?.country?.trim()
        if (!byId.isNullOrBlank()) return byId
        val byName = cities.firstOrNull { it.name.equals(franchise.cityName, ignoreCase = true) }?.country?.trim()
        if (!byName.isNullOrBlank()) return byName
        val fromStatic = cityCountryLookup[franchise.cityName.trim().lowercase()]
        if (!fromStatic.isNullOrBlank()) return fromStatic

        return when (franchise.resolvedContinentBloc) {
            TravelFatigueMarketEngine.CONTINENT_EUROPE -> "Europe"
            TravelFatigueMarketEngine.CONTINENT_SOUTH_AMERICA -> "South America"
            TravelFatigueMarketEngine.CONTINENT_ASIA_OCEANIA -> "Asia-Pacific"
            else -> "USA"
        }
    }

    fun isNonUsFranchise(
        franchise: Franchise,
        cities: List<MarketCity> = emptyList()
    ): Boolean {
        val country = resolveFranchiseCountry(franchise, cities)
        return !country.equals("USA", ignoreCase = true) &&
            !country.equals("United States", ignoreCase = true)
    }

    fun currencyCodeForCountry(country: String): String = when (country.trim().lowercase()) {
        "canada" -> "CAD"
        "mexico" -> "MXN"
        "united kingdom", "uk", "england", "scotland" -> "GBP"
        "france", "germany", "spain", "italy", "ireland", "netherlands", "belgium", "austria", "portugal" -> "EUR"
        "sweden" -> "SEK"
        "denmark" -> "DKK"
        "poland" -> "PLN"
        "czech republic" -> "CZK"
        "turkey", "türkiye" -> "TRY"
        "japan" -> "JPY"
        "south korea", "korea" -> "KRW"
        "china", "hong kong" -> "CNY"
        "australia" -> "AUD"
        "new zealand" -> "NZD"
        "singapore" -> "SGD"
        "brazil" -> "BRL"
        "argentina" -> "ARS"
        "colombia" -> "COP"
        "chile" -> "CLP"
        "peru" -> "PEN"
        else -> "FX"
    }

    fun evaluateSeasonalCurrencyExchangeSqueeze(
        opsState: InternationalOperationsState,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        seasonYear: Int,
        weekNumber: Int,
        forceTrigger: Boolean = false,
        random: Random = Random(seasonYear * 313 + weekNumber * 17)
    ): InternationalOperationsState {
        if (opsState.currencySqueezeTriggeredYear == seasonYear || opsState.activeCurrencySqueeze != null) {
            return opsState
        }
        if (!forceTrigger && weekNumber !in 2..10) {
            return opsState
        }
        val nonUsTeams = franchises.filter { isNonUsFranchise(it, cities) }
        if (nonUsTeams.isEmpty()) return opsState

        val fxSwingPct = random.nextInt(8, 16)
        val totalPayrollMillions = nonUsTeams.sumOf { it.annualPayrollMillions.coerceAtLeast(15L) }
        val gapMillions = ((totalPayrollMillions * fxSwingPct) / 100.0)
            .roundToInt()
            .toLong()
            .coerceIn(4L, 24L)
        val currencyCodes = nonUsTeams
            .map { currencyCodeForCountry(resolveFranchiseCountry(it, cities)) }
            .distinct()
            .joinToString("/")
        val teamNames = nonUsTeams.map { it.teamFullName }
        val headline = "CURRENCY EXCHANGE SQUEEZE ($currencyCodes -$fxSwingPct%): ${nonUsTeams.size} non-US club(s) face a $${gapMillions}M USD payroll cap gap!"

        val event = CurrencyExchangeSqueezeEvent(
            id = "fx_squeeze_${seasonYear}_w$weekNumber",
            seasonYear = seasonYear,
            weekNumber = weekNumber,
            affectedFranchiseIds = nonUsTeams.map { it.id },
            affectedTeamNames = teamNames,
            currencySummary = "$currencyCodes down $fxSwingPct% vs USD",
            fxSwingPct = fxSwingPct,
            payrollGapMillions = gapMillions,
            headline = headline
        )
        return opsState.copy(
            activeCurrencySqueeze = event,
            currencySqueezeTriggeredYear = seasonYear,
            lastSummary = headline
        )
    }

    fun evaluateWeeklyBorderVisaCustomsDelay(
        opsState: InternationalOperationsState,
        weekMatches: List<GameMatch>,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        seasonYear: Int,
        weekNumber: Int,
        forceTrigger: Boolean = false
    ): InternationalOperationsState {
        if (opsState.activeBorderDelayEvent != null) return opsState
        if (!forceTrigger &&
            opsState.lastBorderDelayYear == seasonYear &&
            (weekNumber - opsState.lastBorderDelayWeek) < 3
        ) {
            return opsState
        }
        val byId = franchises.associateBy { it.id }
        val crossBorderMatch = weekMatches.firstOrNull { m ->
            val home = byId[m.homeTeamId] ?: return@firstOrNull false
            val away = byId[m.awayTeamId] ?: return@firstOrNull false
            val homeCountry = resolveFranchiseCountry(home, cities)
            val awayCountry = resolveFranchiseCountry(away, cities)
            !homeCountry.equals(awayCountry, ignoreCase = true) &&
                (isNonUsFranchise(home, cities) || isNonUsFranchise(away, cities))
        } ?: return opsState

        val home = byId[crossBorderMatch.homeTeamId] ?: return opsState
        val away = byId[crossBorderMatch.awayTeamId] ?: return opsState
        val homeCountry = resolveFranchiseCountry(home, cities)
        val awayCountry = resolveFranchiseCountry(away, cities)
        val travelingTeam = away
        val originCountry = awayCountry
        val destCountry = homeCountry
        val checkpointLabel = when {
            setOf(originCountry.lowercase(), destCountry.lowercase()) == setOf("usa", "canada") ->
                "US–Canada Port-of-Entry Customs"
            setOf(originCountry.lowercase(), destCountry.lowercase()) == setOf("usa", "mexico") ->
                "US–Mexico Charter & Work-Visa Desk"
            else -> "$originCountry → $destCountry International Customs & Visa Desk"
        }
        val starNames = travelingTeam.roster
            .sortedByDescending { it.overallRating }
            .take(2)
            .joinToString(" & ") { it.name }
            .ifBlank { "Starting travel squad" }
        val matchupTitle = "${away.teamFullName} @ ${home.teamFullName}"
        val headline = "BORDER VISA / CUSTOMS DELAY ($checkpointLabel): ${travelingTeam.teamFullName} ($starNames) held ahead of $matchupTitle!"

        val event = BorderVisaCustomsDelayEvent(
            id = "border_delay_${seasonYear}_w${weekNumber}_${crossBorderMatch.id}",
            seasonYear = seasonYear,
            weekNumber = weekNumber,
            matchId = crossBorderMatch.id,
            matchupTitle = matchupTitle,
            travelingFranchiseId = travelingTeam.id,
            travelingFranchiseName = travelingTeam.teamFullName,
            originCountry = originCountry,
            destinationCountry = destCountry,
            checkpointLabel = checkpointLabel,
            delayedPlayersSummary = starNames,
            headline = headline
        )
        return opsState.copy(
            activeBorderDelayEvent = event,
            lastBorderDelayYear = seasonYear,
            lastBorderDelayWeek = weekNumber,
            lastSummary = headline
        )
    }

    fun resolveCurrencyExchangeSqueeze(
        opsState: InternationalOperationsState,
        franchises: List<Franchise>,
        choice: CurrencySqueezeChoice
    ): CrossBorderResolutionOutcome {
        val active = opsState.activeCurrencySqueeze
            ?: return CrossBorderResolutionOutcome(
                updatedState = opsState,
                updatedFranchises = franchises,
                cashDeltaMillions = 0L,
                ownerApprovalDelta = 0,
                unionSatisfactionDelta = 0,
                fanSentimentDelta = 0,
                headline = "No active currency exchange squeeze."
            )
        val affectedSet = active.affectedFranchiseIds.toSet()
        val gap = active.payrollGapMillions
        var cashDelta = 0L
        var ownerDelta = 0
        var unionDelta = 0
        var fanDelta = 0
        val updatedFranchises = when (choice) {
            CurrencySqueezeChoice.COVER_FROM_FX_RESERVE -> {
                cashDelta = -gap
                ownerDelta = 4
                unionDelta = 3
                fanDelta = 2
                franchises.map { team ->
                    if (team.id in affectedSet) {
                        team.copy(
                            teamMorale = (team.teamMorale + 3).coerceIn(5, 100),
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval + 4).coerceIn(5, 100)
                            )
                        )
                    } else team
                }
            }
            CurrencySqueezeChoice.GRANT_FX_CAP_WAIVER -> {
                cashDelta = 0L
                ownerDelta = -2
                unionDelta = 3
                fanDelta = 1
                franchises.map { team ->
                    if (team.id in affectedSet) {
                        team.copy(
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval + 2).coerceIn(5, 100)
                            )
                        )
                    } else {
                        team.copy(
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval - 2).coerceIn(5, 100)
                            )
                        )
                    }
                }
            }
            CurrencySqueezeChoice.ENFORCE_HARD_USD_CONVERSION -> {
                cashDelta = 0L
                ownerDelta = -4
                unionDelta = -4
                fanDelta = -3
                franchises.map { team ->
                    if (team.id in affectedSet) {
                        team.copy(
                            teamMorale = (team.teamMorale - 6).coerceIn(5, 100),
                            fanMorale = (team.fanMorale - 4).coerceIn(5, 100),
                            roster = team.roster.map { p ->
                                p.copy(morale = (p.morale - 6).coerceIn(5, 100))
                            },
                            ownership = team.ownership.copy(
                                ownerApproval = (team.ownership.ownerApproval - 5).coerceIn(5, 100)
                            )
                        )
                    } else team
                }
            }
        }
        val summary = "FX SQUEEZE RESOLVED (${choice.title}): ${active.currencySummary} (${active.affectedTeamNames.size} non-US clubs)."
        val updatedState = opsState.copy(
            activeCurrencySqueeze = null,
            totalFxSubsidiesSpentMillions = opsState.totalFxSubsidiesSpentMillions + if (cashDelta < 0L) -cashDelta else 0L,
            eventHistory = (listOf(summary) + opsState.eventHistory).take(20),
            lastSummary = summary
        )
        return CrossBorderResolutionOutcome(
            updatedState = updatedState,
            updatedFranchises = updatedFranchises,
            cashDeltaMillions = cashDelta,
            ownerApprovalDelta = ownerDelta,
            unionSatisfactionDelta = unionDelta,
            fanSentimentDelta = fanDelta,
            headline = summary
        )
    }

    fun resolveBorderVisaCustomsDelay(
        opsState: InternationalOperationsState,
        franchises: List<Franchise>,
        choice: BorderDelayChoice
    ): CrossBorderResolutionOutcome {
        val active = opsState.activeBorderDelayEvent
            ?: return CrossBorderResolutionOutcome(
                updatedState = opsState,
                updatedFranchises = franchises,
                cashDeltaMillions = 0L,
                ownerApprovalDelta = 0,
                unionSatisfactionDelta = 0,
                fanSentimentDelta = 0,
                headline = "No active border visa/customs delay."
            )
        var cashDelta = 0L
        var ownerDelta = 0
        var unionDelta = 0
        var fanDelta = 0
        val updatedFranchises = when (choice) {
            BorderDelayChoice.EXPEDITE_DIPLOMATIC_CHARTER -> {
                cashDelta = -2L
                ownerDelta = 2
                unionDelta = 2
                fanDelta = 1
                franchises.map { team ->
                    if (team.id == active.travelingFranchiseId) {
                        team.copy(fatigue = (team.fatigue - 2).coerceIn(0, 100))
                    } else team
                }
            }
            BorderDelayChoice.GRANT_24H_TRAVEL_WAIVER -> {
                cashDelta = -1L
                ownerDelta = 0
                unionDelta = 1
                fanDelta = 0
                franchises.map { team ->
                    if (team.id == active.travelingFranchiseId) {
                        team.copy(fatigue = (team.fatigue + 6).coerceIn(0, 100))
                    } else team
                }
            }
            BorderDelayChoice.PLAY_SHORTHANDED_SLOT -> {
                cashDelta = 0L
                ownerDelta = -3
                unionDelta = -3
                fanDelta = -2
                franchises.map { team ->
                    if (team.id == active.travelingFranchiseId) {
                        team.copy(
                            fatigue = (team.fatigue + 12).coerceIn(0, 100),
                            teamMorale = (team.teamMorale - 4).coerceIn(5, 100),
                            fanLoyalty = (team.fanLoyalty - 3).coerceIn(5, 100)
                        )
                    } else team
                }
            }
        }
        val summary = "BORDER CLEARANCE (${choice.title}): ${active.travelingFranchiseName} cleared ${active.checkpointLabel}."
        val updatedState = opsState.copy(
            activeBorderDelayEvent = null,
            totalCustomsExpeditesSpentMillions = opsState.totalCustomsExpeditesSpentMillions + if (cashDelta < 0L) -cashDelta else 0L,
            eventHistory = (listOf(summary) + opsState.eventHistory).take(20),
            lastSummary = summary
        )
        return CrossBorderResolutionOutcome(
            updatedState = updatedState,
            updatedFranchises = updatedFranchises,
            cashDeltaMillions = cashDelta,
            ownerApprovalDelta = ownerDelta,
            unionSatisfactionDelta = unionDelta,
            fanSentimentDelta = fanDelta,
            headline = summary
        )
    }
}
