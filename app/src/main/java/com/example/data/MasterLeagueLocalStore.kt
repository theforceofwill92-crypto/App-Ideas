package com.example.data

import android.content.Context
import com.example.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Android SharedPreferences JSON localStore implementing localStorage persistence
 * for MASTER_LEAGUE_SCHEMA active state and the Hall of Commissioners archive.
 */
class MasterLeagueLocalStore(context: Context) {

    private val appContext = context.applicationContext ?: context
    private val prefs by lazy {
        appContext.getSharedPreferences(MASTER_LEAGUE_SCHEMA.PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _hallOfCommissioners = MutableStateFlow<List<HallOfCommissionersEntry>>(emptyList())
    val hallOfCommissionersFlow: StateFlow<List<HallOfCommissionersEntry>> = _hallOfCommissioners.asStateFlow()

    init {
        _hallOfCommissioners.value = readHallOfCommissionersFromStorage()
    }

    fun saveActiveSchemaSnapshot(snapshot: MasterLeagueSchemaSnapshot) {
        val obj = JSONObject().apply {
            put("schemaVersion", snapshot.schemaVersion)
            put("runId", snapshot.runId)
            put("commissionerName", snapshot.commissionerName)
            put("leagueName", snapshot.leagueName)
            put("sportType", snapshot.sportType.name)
            put("playerMakeup", snapshot.playerMakeup.name)
            put("startingEra", snapshot.startingEra.name)
            put("commissionerArchetype", snapshot.commissionerArchetype.name)
            put("currentYear", snapshot.currentYear)
            put("currentWeek", snapshot.currentWeek)
            put("totalWeeks", snapshot.totalWeeks)
            put("regularSeasonWeeks", snapshot.regularSeasonWeeks)
            put("seasonPhase", snapshot.seasonPhase.name)
            put("salaryCapMillions", snapshot.salaryCapMillions)
            put("cashReservesMillions", snapshot.cashReservesMillions)
            put("leagueValuationMillions", snapshot.leagueValuationMillions)
            put("ownerApprovalRating", snapshot.ownerApprovalRating)
            put("unionSatisfaction", snapshot.unionSatisfaction)
            put("fanSentimentScore", snapshot.fanSentimentScore)
            put("sponsorTrustScore", snapshot.sponsorTrustScore)
            put("enabledConferences", JSONArray(snapshot.enabledConferences.map { it.name }))
            put("playoffSeriesFormat", snapshot.playoffSeriesFormat.name)
            put("rivalLeagueActive", snapshot.rivalLeagueActive)
            put("franchisesCount", snapshot.franchisesCount)
            put("updatedAtTimestamp", snapshot.updatedAtTimestamp)
        }
        prefs.edit().putString(MASTER_LEAGUE_SCHEMA.KEY_ACTIVE_STATE, obj.toString()).apply()
    }

    fun loadActiveSchemaSnapshot(): MasterLeagueSchemaSnapshot? {
        val raw = prefs.getString(MASTER_LEAGUE_SCHEMA.KEY_ACTIVE_STATE, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val confArr = obj.optJSONArray("enabledConferences")
            val confs = if (confArr != null) {
                (0 until confArr.length()).mapNotNull { idx ->
                    runCatching { Conference.valueOf(confArr.optString(idx)) }.getOrNull()
                }.ifEmpty { listOf(Conference.EASTERN, Conference.WESTERN) }
            } else listOf(Conference.EASTERN, Conference.WESTERN)

            MasterLeagueSchemaSnapshot(
                schemaVersion = obj.optInt("schemaVersion", MASTER_LEAGUE_SCHEMA.VERSION),
                runId = obj.optString("runId", "run_default"),
                commissionerName = obj.optString("commissionerName", "Commissioner Sterling"),
                leagueName = obj.optString("leagueName", "Apex Premier League"),
                sportType = runCatching { SportType.valueOf(obj.optString("sportType")) }.getOrDefault(SportType.BASKETBALL),
                playerMakeup = runCatching { PlayerMakeup.valueOf(obj.optString("playerMakeup")) }.getOrDefault(PlayerMakeup.MIXED_COED),
                startingEra = runCatching { StartingEra.valueOf(obj.optString("startingEra")) }.getOrDefault(StartingEra.MODERN_STREAMING_ERA),
                commissionerArchetype = runCatching { CommissionerArchetype.valueOf(obj.optString("commissionerArchetype")) }.getOrDefault(CommissionerArchetype.MEDIA_MOGUL),
                currentYear = obj.optInt("currentYear", 2026),
                currentWeek = obj.optInt("currentWeek", 1),
                totalWeeks = obj.optInt("totalWeeks", 20),
                regularSeasonWeeks = obj.optInt("regularSeasonWeeks", 18),
                seasonPhase = runCatching { SeasonPhase.valueOf(obj.optString("seasonPhase")) }.getOrDefault(SeasonPhase.REGULAR_SEASON),
                salaryCapMillions = obj.optLong("salaryCapMillions", 150L),
                cashReservesMillions = obj.optLong("cashReservesMillions", 95L),
                leagueValuationMillions = obj.optLong("leagueValuationMillions", 420L),
                ownerApprovalRating = obj.optInt("ownerApprovalRating", 84),
                unionSatisfaction = obj.optInt("unionSatisfaction", 75),
                fanSentimentScore = obj.optInt("fanSentimentScore", 76),
                sponsorTrustScore = obj.optInt("sponsorTrustScore", 80),
                enabledConferences = confs,
                playoffSeriesFormat = runCatching { PlayoffSeriesFormat.valueOf(obj.optString("playoffSeriesFormat")) }
                    .getOrDefault(PlayoffSeriesFormat.BEST_OF_7_SERIES),
                rivalLeagueActive = obj.optBoolean("rivalLeagueActive", false),
                franchisesCount = obj.optInt("franchisesCount", 6),
                updatedAtTimestamp = obj.optLong("updatedAtTimestamp", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            null
        }
    }

    fun upsertHallOfCommissionersRun(entry: HallOfCommissionersEntry): List<HallOfCommissionersEntry> {
        val current = readHallOfCommissionersFromStorage().toMutableList()
        val existingIdx = current.indexOfFirst { it.id == entry.id }
        if (existingIdx >= 0) {
            current[existingIdx] = entry
        } else {
            current.add(0, entry)
        }
        val trimmed = current.sortedByDescending { it.savedAtTimestamp }.take(30)
        writeHallOfCommissionersToStorage(trimmed)
        _hallOfCommissioners.value = trimmed
        return trimmed
    }

    fun deleteHallOfCommissionersRun(entryId: String): List<HallOfCommissionersEntry> {
        val updated = readHallOfCommissionersFromStorage().filterNot { it.id == entryId }
        writeHallOfCommissionersToStorage(updated)
        _hallOfCommissioners.value = updated
        return updated
    }

    fun getHallOfCommissionersRuns(): List<HallOfCommissionersEntry> {
        val loaded = readHallOfCommissionersFromStorage()
        _hallOfCommissioners.value = loaded
        return loaded
    }

    private fun readHallOfCommissionersFromStorage(): List<HallOfCommissionersEntry> {
        val raw = prefs.getString(MASTER_LEAGUE_SCHEMA.KEY_HALL_OF_COMMISSIONERS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                HallOfCommissionersEntry(
                    id = obj.optString("id", "hof_run_$idx"),
                    commissionerName = obj.optString("commissionerName", "Commissioner Sterling"),
                    leagueName = obj.optString("leagueName", "Apex Premier League"),
                    sportType = runCatching { SportType.valueOf(obj.optString("sportType")) }.getOrDefault(SportType.BASKETBALL),
                    playerMakeup = runCatching { PlayerMakeup.valueOf(obj.optString("playerMakeup")) }.getOrDefault(PlayerMakeup.MIXED_COED),
                    startingEra = runCatching { StartingEra.valueOf(obj.optString("startingEra")) }.getOrDefault(StartingEra.MODERN_STREAMING_ERA),
                    archetype = runCatching { CommissionerArchetype.valueOf(obj.optString("archetype")) }.getOrDefault(CommissionerArchetype.MEDIA_MOGUL),
                    startYear = obj.optInt("startYear", 2026),
                    endYear = obj.optInt("endYear", 2026),
                    currentWeek = obj.optInt("currentWeek", 1),
                    seasonsServed = obj.optInt("seasonsServed", 0),
                    lastChampionName = obj.optString("lastChampionName", "In Progress"),
                    championshipsAwarded = obj.optInt("championshipsAwarded", 0),
                    peakValuationMillions = obj.optLong("peakValuationMillions", 420L),
                    finalCashMillions = obj.optLong("finalCashMillions", 95L),
                    legacyPoints = obj.optInt("legacyPoints", 120),
                    legacyTierTitle = obj.optString("legacyTierTitle", "Interim Custodian"),
                    outcomeStatus = obj.optString("outcomeStatus", "Saved Commissioner Run"),
                    savedAtTimestamp = obj.optLong("savedAtTimestamp", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeHallOfCommissionersToStorage(entries: List<HallOfCommissionersEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("commissionerName", e.commissionerName)
                    put("leagueName", e.leagueName)
                    put("sportType", e.sportType.name)
                    put("playerMakeup", e.playerMakeup.name)
                    put("startingEra", e.startingEra.name)
                    put("archetype", e.archetype.name)
                    put("startYear", e.startYear)
                    put("endYear", e.endYear)
                    put("currentWeek", e.currentWeek)
                    put("seasonsServed", e.seasonsServed)
                    put("lastChampionName", e.lastChampionName)
                    put("championshipsAwarded", e.championshipsAwarded)
                    put("peakValuationMillions", e.peakValuationMillions)
                    put("finalCashMillions", e.finalCashMillions)
                    put("legacyPoints", e.legacyPoints)
                    put("legacyTierTitle", e.legacyTierTitle)
                    put("outcomeStatus", e.outcomeStatus)
                    put("savedAtTimestamp", e.savedAtTimestamp)
                }
            )
        }
        prefs.edit().putString(MASTER_LEAGUE_SCHEMA.KEY_HALL_OF_COMMISSIONERS, arr.toString()).apply()
    }
}
