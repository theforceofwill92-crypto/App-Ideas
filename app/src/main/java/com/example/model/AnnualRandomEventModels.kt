package com.example.model

import kotlin.random.Random

enum class AnnualEventCategory(val displayName: String) {
    CRISIS_EVENT("Crisis Event"),
    CRISIS_STORYLINE("Crisis Storyline"),
    LEAGUE_SCANDAL("League Scandal")
}

enum class AnnualStorylineType(
    val eventKey: String,
    val displayTitle: String,
    val subtitle: String
) {
    ENDORSEMENT_REVOLT(
        eventKey = "storyline:ENDORSEMENT_REVOLT",
        displayTitle = "The Sneaker & Sponsor Revolt",
        subtitle = "3-Act Endorsement & Ambush Marketing Storyline"
    ),
    RSN_COLLAPSE(
        eventKey = "storyline:RSN_COLLAPSE",
        displayTitle = "The RSN Cable Collapse",
        subtitle = "3-Act Regional Broadcast Bankruptcy Storyline"
    )
}

data class AnnualRandomEventCatalogEntry(
    val key: String,
    val category: AnnualEventCategory,
    val title: String,
    val subtitle: String,
    val crisisArchetype: CrisisArchetype? = null,
    val storylineType: AnnualStorylineType? = null,
    val scandalTemplateKey: String? = null
)

data class AnnualRandomEventRecord(
    val seasonYear: Int,
    val weekNumber: Int,
    val category: AnnualEventCategory,
    val eventKey: String,
    val title: String
)

data class AnnualRandomEventState(
    val plannedYear: Int = 0,
    val plannedTriggerWeek: Int = 0, // Random week 1..4 for plannedYear
    val triggeredInYear: Int = 0, // Set to seasonYear once fired -> max 1 per year
    val lastSeasonYear: Int = 0,
    val lastSeasonEventKey: String? = null, // Exact event key from previous season to block back-to-back repeat
    val lastTriggeredEventKey: String? = null,
    val lastTriggeredEventTitle: String? = null,
    val lastTriggeredCategory: AnnualEventCategory? = null,
    val lastTriggeredWeek: Int = 0,
    val history: List<AnnualRandomEventRecord> = emptyList(),
    val lastSummary: String = "Early-season random event window (Weeks 1–4) armed."
) {
    fun hasTriggeredForSeason(year: Int): Boolean = triggeredInYear >= year
}

data class AnnualRandomEventEvaluationResult(
    val triggered: Boolean,
    val selectedCategory: AnnualEventCategory? = null,
    val selectedEventKey: String? = null,
    val selectedTitle: String? = null,
    val headline: String? = null,
    val updatedAnnualState: AnnualRandomEventState,
    val updatedCrisisState: CrisisSystemState,
    val triggeredDilemma: CommissionerDilemma? = null,
    val updatedSponsorsState: LeagueSponsorsState,
    val triggeredScandal: LeagueScandalIncident? = null,
    val updatedEndorsementCrisis: EndorsementCrisisState,
    val updatedRsnCrisis: RsnCrisisState,
    val triggeredUltimatum: SponsorUltimatumEvent? = null
)

object AnnualRandomEventEngine {
    const val WINDOW_START_WEEK = 1
    const val WINDOW_END_WEEK = 4

    fun crisisKey(archetype: CrisisArchetype): String = "crisis:${archetype.name}"

    fun storylineKey(type: AnnualStorylineType): String = type.eventKey

    fun scandalKey(templateKey: String): String = "scandal:$templateKey"

    fun allCatalogEntries(): List<AnnualRandomEventCatalogEntry> {
        val crisisEntries = CrisisArchetype.values().map { arch ->
            AnnualRandomEventCatalogEntry(
                key = crisisKey(arch),
                category = AnnualEventCategory.CRISIS_EVENT,
                title = arch.displayTitle,
                subtitle = arch.categoryLabel,
                crisisArchetype = arch
            )
        }
        val storylineEntries = AnnualStorylineType.entries.map { storyline ->
            AnnualRandomEventCatalogEntry(
                key = storyline.eventKey,
                category = AnnualEventCategory.CRISIS_STORYLINE,
                title = storyline.displayTitle,
                subtitle = storyline.subtitle,
                storylineType = storyline
            )
        }
        val scandalEntries = LeagueScandalEngine.allScandalTemplates().map { tpl ->
            AnnualRandomEventCatalogEntry(
                key = scandalKey(tpl.key),
                category = AnnualEventCategory.LEAGUE_SCANDAL,
                title = tpl.title,
                subtitle = tpl.severity.label,
                scandalTemplateKey = tpl.key
            )
        }
        return crisisEntries + storylineEntries + scandalEntries
    }

    fun ensureSeasonPlan(
        state: AnnualRandomEventState,
        seasonYear: Int,
        random: Random = Random.Default
    ): AnnualRandomEventState {
        if (state.plannedYear == seasonYear && state.plannedTriggerWeek in WINDOW_START_WEEK..WINDOW_END_WEEK) {
            return state
        }
        val chosenWeek = random.nextInt(WINDOW_START_WEEK, WINDOW_END_WEEK + 1)
        return state.copy(
            plannedYear = seasonYear,
            plannedTriggerWeek = chosenWeek,
            lastSummary = "Season $seasonYear early-season watch armed (random window Weeks $WINDOW_START_WEEK–$WINDOW_END_WEEK)."
        )
    }

    fun backToBackExcludedKey(state: AnnualRandomEventState, seasonYear: Int): String? {
        return if (state.lastSeasonYear == seasonYear - 1 && !state.lastSeasonEventKey.isNullOrBlank()) {
            state.lastSeasonEventKey
        } else {
            null
        }
    }

    fun eligibleCandidates(
        annualState: AnnualRandomEventState,
        seasonYear: Int,
        franchises: List<Franchise>,
        crisisState: CrisisSystemState,
        hasActiveDilemma: Boolean,
        sponsorsState: LeagueSponsorsState,
        endorsementCrisis: EndorsementCrisisState,
        rsnCrisis: RsnCrisisState
    ): List<AnnualRandomEventCatalogEntry> {
        if (franchises.isEmpty()) return emptyList()

        val backToBackKey = backToBackExcludedKey(annualState, seasonYear)
        val activeBranchArchetypes = crisisState.scheduledBranches.map { it.archetype }.toSet()

        val eligibleRaw = allCatalogEntries().filter { entry ->
            when (entry.category) {
                AnnualEventCategory.CRISIS_EVENT -> {
                    val arch = entry.crisisArchetype ?: return@filter false
                    !hasActiveDilemma && arch !in activeBranchArchetypes
                }
                AnnualEventCategory.CRISIS_STORYLINE -> {
                    when (entry.storylineType) {
                        AnnualStorylineType.ENDORSEMENT_REVOLT -> {
                            !endorsementCrisis.isModalActive &&
                                !endorsementCrisis.preventFutureClashes &&
                                !endorsementCrisis.pendingOffseasonStage3 &&
                                endorsementCrisis.stage == 0 &&
                                seasonYear !in endorsementCrisis.completedSeasonYears &&
                                EndorsementCrisisEngine.eligibleSponsorContract(sponsorsState) != null
                        }
                        AnnualStorylineType.RSN_COLLAPSE -> {
                            !rsnCrisis.isModalActive &&
                                !rsnCrisis.pendingOffseasonStage3 &&
                                rsnCrisis.stage == 0 &&
                                seasonYear !in rsnCrisis.completedSeasonYears
                        }
                        null -> false
                    }
                }
                AnnualEventCategory.LEAGUE_SCANDAL -> {
                    sponsorsState.activeLeagueScandal == null
                }
            }
        }

        val withoutBackToBack = if (backToBackKey != null) {
            eligibleRaw.filterNot { it.key == backToBackKey }
        } else {
            eligibleRaw
        }
        return withoutBackToBack.ifEmpty { eligibleRaw }
    }

    fun evaluateRegularSeasonWeek(
        annualState: AnnualRandomEventState,
        seasonYear: Int,
        week: Int,
        regularSeasonWeeks: Int,
        sportType: SportType,
        franchises: List<Franchise>,
        cities: List<MarketCity>,
        activeBroadcast: BroadcastContract,
        activeSponsorship: ActiveLeagueSponsorship,
        leagueIntegrityScore: Int,
        unionAgreement: LaborUnionAgreement,
        officiatingState: OfficiatingState,
        crisisState: CrisisSystemState,
        existingDilemmaThisWeek: CommissionerDilemma?,
        sponsorsState: LeagueSponsorsState,
        endorsementCrisis: EndorsementCrisisState,
        rsnCrisis: RsnCrisisState,
        random: Random = Random.Default,
        forcedCategory: AnnualEventCategory? = null
    ): AnnualRandomEventEvaluationResult {
        val planned = ensureSeasonPlan(annualState, seasonYear, random)

        fun noTrigger(nextAnnual: AnnualRandomEventState = planned): AnnualRandomEventEvaluationResult =
            AnnualRandomEventEvaluationResult(
                triggered = false,
                updatedAnnualState = nextAnnual,
                updatedCrisisState = crisisState,
                triggeredDilemma = existingDilemmaThisWeek,
                updatedSponsorsState = sponsorsState,
                triggeredScandal = null,
                updatedEndorsementCrisis = endorsementCrisis,
                updatedRsnCrisis = rsnCrisis
            )

        // Strictly once per year, strictly inside Weeks 1..4 of regular season
        if (planned.triggeredInYear >= seasonYear) {
            return noTrigger()
        }
        if (week !in WINDOW_START_WEEK..WINDOW_END_WEEK) {
            return noTrigger()
        }
        if (week < planned.plannedTriggerWeek) {
            return noTrigger()
        }

        val pool = eligibleCandidates(
            annualState = planned,
            seasonYear = seasonYear,
            franchises = franchises,
            crisisState = crisisState,
            hasActiveDilemma = existingDilemmaThisWeek != null,
            sponsorsState = sponsorsState,
            endorsementCrisis = endorsementCrisis,
            rsnCrisis = rsnCrisis
        )
        if (pool.isEmpty()) {
            val deferred = if (week < WINDOW_END_WEEK) {
                planned.copy(plannedTriggerWeek = week + 1)
            } else planned
            return noTrigger(deferred)
        }

        val byCategory = pool.groupBy { it.category }
        val chosenCategory = if (forcedCategory != null && byCategory[forcedCategory]?.isNotEmpty() == true) {
            forcedCategory
        } else {
            val availableCategories = byCategory.keys.sortedBy { it.ordinal }
            availableCategories[random.nextInt(availableCategories.size)]
        }
        val categoryEntries = byCategory[chosenCategory].orEmpty()
        val chosenEntry = categoryEntries[random.nextInt(categoryEntries.size)]

        var nextCrisisState = crisisState
        var nextDilemma = existingDilemmaThisWeek
        var nextSponsorsState = sponsorsState
        var triggeredScandal: LeagueScandalIncident? = null
        var nextEndorsement = endorsementCrisis
        var nextRsn = rsnCrisis
        var triggeredUltimatum: SponsorUltimatumEvent? = null
        var headline: String
        var resolvedTitle = chosenEntry.title

        when (chosenEntry.category) {
            AnnualEventCategory.CRISIS_EVENT -> {
                val arch = chosenEntry.crisisArchetype ?: return noTrigger()
                val (updatedCrisis, dilemma) = CrisisEngine.triggerFreshCrisis(
                    crisisState = crisisState,
                    sportType = sportType,
                    franchises = franchises,
                    activeBroadcast = activeBroadcast,
                    activeSponsorship = activeSponsorship,
                    cities = cities,
                    leagueIntegrityScore = leagueIntegrityScore,
                    unionAgreement = unionAgreement,
                    officiatingState = officiatingState,
                    seasonYear = seasonYear,
                    week = week,
                    preferredArchetype = arch,
                    random = random
                )
                if (dilemma == null) return noTrigger()
                nextCrisisState = updatedCrisis
                nextDilemma = dilemma
                resolvedTitle = dilemma.title
                headline = "CRISIS ALERT [Stage ${dilemma.stageNumber}/${dilemma.totalStages}]: ${dilemma.title}"
            }

            AnnualEventCategory.CRISIS_STORYLINE -> {
                val storyline = chosenEntry.storylineType ?: return noTrigger()
                when (storyline) {
                    AnnualStorylineType.ENDORSEMENT_REVOLT -> {
                        val eval = EndorsementCrisisEngine.evaluateRegularSeasonWeek(
                            state = endorsementCrisis,
                            leagueSponsors = sponsorsState,
                            franchises = franchises,
                            seasonYear = seasonYear,
                            week = week,
                            regularSeasonWeeks = regularSeasonWeeks,
                            forceTriggerStage1 = true,
                            allowAutoTriggerStage1 = false
                        )
                        if (!eval.updatedState.isModalActive) return noTrigger()
                        nextEndorsement = eval.updatedState
                        nextSponsorsState = eval.updatedSponsorsState
                        triggeredUltimatum = eval.triggeredUltimatum
                        resolvedTitle = AnnualStorylineType.ENDORSEMENT_REVOLT.displayTitle
                        headline = eval.headline ?: "THE SNEAKER & SPONSOR REVOLT (ACT I) erupted in Week $week!"
                    }
                    AnnualStorylineType.RSN_COLLAPSE -> {
                        val (updatedRsn, rsnHeadline) = RsnCrisisEngine.evaluateRegularSeasonWeek(
                            state = rsnCrisis,
                            franchises = franchises,
                            cities = cities,
                            seasonYear = seasonYear,
                            week = week,
                            regularSeasonWeeks = regularSeasonWeeks,
                            avoidSameWeekOverlap = false,
                            forceTriggerStage1 = true,
                            allowAutoTriggerStage1 = false
                        )
                        if (!updatedRsn.isModalActive) return noTrigger()
                        nextRsn = updatedRsn
                        resolvedTitle = AnnualStorylineType.RSN_COLLAPSE.displayTitle
                        headline = rsnHeadline ?: "THE RSN CABLE COLLAPSE (ACT I) erupted in Week $week!"
                    }
                }
            }

            AnnualEventCategory.LEAGUE_SCANDAL -> {
                val (afterScandal, incident) = LeagueScandalEngine.generateRandomLeagueScandal(
                    sponsorsState = sponsorsState,
                    franchises = franchises,
                    sportType = sportType,
                    seasonYear = seasonYear,
                    week = week,
                    random = random,
                    preferredTemplateKey = chosenEntry.scandalTemplateKey
                )
                nextSponsorsState = afterScandal
                triggeredScandal = incident
                resolvedTitle = incident.title
                headline = "LEAGUE SCANDAL (${incident.severity.label}): ${incident.title} — ${incident.summary} Intervene within ${incident.weeksUntilPenalty}w to protect sponsors!"
            }
        }

        val record = AnnualRandomEventRecord(
            seasonYear = seasonYear,
            weekNumber = week,
            category = chosenEntry.category,
            eventKey = chosenEntry.key,
            title = resolvedTitle
        )
        val updatedAnnual = planned.copy(
            triggeredInYear = seasonYear,
            lastSeasonYear = seasonYear,
            lastSeasonEventKey = chosenEntry.key,
            lastTriggeredEventKey = chosenEntry.key,
            lastTriggeredEventTitle = resolvedTitle,
            lastTriggeredCategory = chosenEntry.category,
            lastTriggeredWeek = week,
            history = (listOf(record) + planned.history).take(25),
            lastSummary = "Y$seasonYear W$week [${chosenEntry.category.displayName}]: $resolvedTitle"
        )

        return AnnualRandomEventEvaluationResult(
            triggered = true,
            selectedCategory = chosenEntry.category,
            selectedEventKey = chosenEntry.key,
            selectedTitle = resolvedTitle,
            headline = headline,
            updatedAnnualState = updatedAnnual,
            updatedCrisisState = nextCrisisState,
            triggeredDilemma = nextDilemma,
            updatedSponsorsState = nextSponsorsState,
            triggeredScandal = triggeredScandal,
            updatedEndorsementCrisis = nextEndorsement,
            updatedRsnCrisis = nextRsn,
            triggeredUltimatum = triggeredUltimatum
        )
    }
}
