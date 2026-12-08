package com.example.model

import kotlin.random.Random

data class FranchiseBrandColor(
    val id: String,
    val name: String,
    val hex: Long
)

object FranchiseIdentityEngine {

    val brandColorPalette: List<FranchiseBrandColor> = listOf(
        // Blues (12)
        FranchiseBrandColor("color_midnight_navy", "Midnight Navy", 0xFF0F172AL),
        FranchiseBrandColor("color_admiral_blue", "Admiral Blue", 0xFF172554L),
        FranchiseBrandColor("color_deep_royal", "Deep Royal", 0xFF1E3A8AL),
        FranchiseBrandColor("color_electric_blue", "Electric Blue", 0xFF2563EBL),
        FranchiseBrandColor("color_sapphire_rush", "Sapphire Rush", 0xFF0369A1L),
        FranchiseBrandColor("color_pacific_blue", "Pacific Blue", 0xFF0284C7L),
        FranchiseBrandColor("color_cerulean_sky", "Cerulean Sky", 0xFF0EA5E9L),
        FranchiseBrandColor("color_powder_blue", "Powder Blue", 0xFF60A5FAL),
        FranchiseBrandColor("color_glacier_blue", "Glacier Blue", 0xFF7DD3FCL),
        FranchiseBrandColor("color_cyan_pulse", "Cyan Pulse", 0xFF06B6D4L),
        FranchiseBrandColor("color_arctic_aqua", "Arctic Aqua", 0xFF22D3EEL),
        FranchiseBrandColor("color_periwinkle_storm", "Periwinkle Storm", 0xFF818CF8L),

        // Greens (11)
        FranchiseBrandColor("color_deep_evergreen", "Deep Evergreen", 0xFF064E3BL),
        FranchiseBrandColor("color_miami_aqua", "Miami Aqua", 0xFF008080L),
        FranchiseBrandColor("color_harbor_teal", "Harbor Teal", 0xFF0D9488L),
        FranchiseBrandColor("color_emerald_green", "Emerald Green", 0xFF059669L),
        FranchiseBrandColor("color_forest_pine", "Forest Pine", 0xFF15803DL),
        FranchiseBrandColor("color_kelly_green", "Kelly Green", 0xFF16A34AL),
        FranchiseBrandColor("color_seafoam_jade", "Seafoam Jade", 0xFF34D399L),
        FranchiseBrandColor("color_ice_mint", "Ice Mint", 0xFF5EEAD4L),
        FranchiseBrandColor("color_olive_tactical", "Olive Tactical", 0xFF4D7C0FL),
        FranchiseBrandColor("color_volt_lime", "Volt Lime", 0xFF84CC16L),
        FranchiseBrandColor("color_neon_chartreuse", "Neon Chartreuse", 0xFFA3E635L),

        // Golds & Warm Ambers/Oranges (11)
        FranchiseBrandColor("color_vintage_cream", "Vintage Cream", 0xFFFEF3C7L),
        FranchiseBrandColor("color_canary_yellow", "Canary Yellow", 0xFFFDE047L),
        FranchiseBrandColor("color_championship_gold", "Championship Gold", 0xFFFACC15L),
        FranchiseBrandColor("color_saffron_gold", "Saffron Gold", 0xFFEAB308L),
        FranchiseBrandColor("color_electric_amber", "Electric Amber", 0xFFF59E0BL),
        FranchiseBrandColor("color_vegas_bronze", "Vegas Bronze", 0xFFD97706L),
        FranchiseBrandColor("color_burnished_gold", "Burnished Gold", 0xFFB45309L),
        FranchiseBrandColor("color_tangerine_blast", "Tangerine Blast", 0xFFFB923CL),
        FranchiseBrandColor("color_blazing_orange", "Blazing Orange", 0xFFEA580CL),
        FranchiseBrandColor("color_burnt_orange", "Burnt Orange", 0xFFC2410CL),
        FranchiseBrandColor("color_terracotta_clay", "Terracotta Clay", 0xFF9A3412L),

        // Reds (6)
        FranchiseBrandColor("color_oxblood_maroon", "Oxblood Maroon", 0xFF4C0519L),
        FranchiseBrandColor("color_burgundy_wine", "Burgundy Wine", 0xFF991B1BL),
        FranchiseBrandColor("color_cardinal_red", "Cardinal Red", 0xFFB91C1CL),
        FranchiseBrandColor("color_crimson_red", "Crimson Red", 0xFFDC2626L),
        FranchiseBrandColor("color_flame_vermilion", "Flame Vermilion", 0xFFEF4444L),
        FranchiseBrandColor("color_scarlet_rose", "Scarlet Rose", 0xFFE11D48L),

        // Pinks (7)
        FranchiseBrandColor("color_sunset_coral", "Sunset Coral", 0xFFFB7185L),
        FranchiseBrandColor("color_cherry_blush", "Cherry Blush", 0xFFF472B6L),
        FranchiseBrandColor("color_miami_pink", "Miami Pink", 0xFFEC4899L),
        FranchiseBrandColor("color_magenta_flare", "Magenta Flare", 0xFFDB2777L),
        FranchiseBrandColor("color_raspberry_plum", "Raspberry Plum", 0xFF9D174DL),
        FranchiseBrandColor("color_hot_fuchsia", "Hot Fuchsia", 0xFFD946EFL),
        FranchiseBrandColor("color_orchid_pink", "Orchid Pink", 0xFFF0ABFCL),

        // Purples (8)
        FranchiseBrandColor("color_deep_plum", "Deep Plum", 0xFF3B0764L),
        FranchiseBrandColor("color_imperial_purple", "Imperial Purple", 0xFF581C87L),
        FranchiseBrandColor("color_ultraviolet_blue", "Ultraviolet Blue", 0xFF3730A3L),
        FranchiseBrandColor("color_indigo_surge", "Indigo Surge", 0xFF4F46E5L),
        FranchiseBrandColor("color_violet_neon", "Violet Neon", 0xFF7C3AEDL),
        FranchiseBrandColor("color_majestic_violet", "Majestic Violet", 0xFF8B5CF6L),
        FranchiseBrandColor("color_royal_amethyst", "Royal Amethyst", 0xFF9333EAL),
        FranchiseBrandColor("color_electric_lavender", "Electric Lavender", 0xFFC084FCL),

        // Metallic Neutrals (11)
        FranchiseBrandColor("color_espresso_umber", "Espresso Umber", 0xFF451A03L),
        FranchiseBrandColor("color_saddle_brown", "Saddle Brown", 0xFF713F12L),
        FranchiseBrandColor("color_heritage_copper", "Heritage Copper", 0xFF78350FL),
        FranchiseBrandColor("color_sandstone_tan", "Sandstone Tan", 0xFFD6B48AL),
        FranchiseBrandColor("color_onyx_black", "Onyx Black", 0xFF111827L),
        FranchiseBrandColor("color_charcoal_iron", "Charcoal Iron", 0xFF334155L),
        FranchiseBrandColor("color_graphite_smoke", "Graphite Smoke", 0xFF475569L),
        FranchiseBrandColor("color_steel_slate", "Steel Slate", 0xFF64748BL),
        FranchiseBrandColor("color_champagne_pewter", "Champagne Pewter", 0xFFA8A29EL),
        FranchiseBrandColor("color_platinum_silver", "Platinum Silver", 0xFFCBD5E1L),
        FranchiseBrandColor("color_frost_white", "Frost White", 0xFFF8FAFCL)
    )

    private val cityThemedNicknames: Map<String, List<String>> = mapOf(
        "london" to listOf("Monarchs", "Royals", "Lions", "Sovereigns", "Knights"),
        "tokyo" to listOf("Shoguns", "Samurai", "Kitsune", "Rising", "Ronin"),
        "mexico city" to listOf("Aztecas", "Jaguars", "Condors", "Sol", "Diablos"),
        "monterrey" to listOf("Sultans", "Regios", "Condors", "Lancers"),
        "berlin" to listOf("Eagles", "Vanguards", "Bears", "Ironclads"),
        "toronto" to listOf("Northmen", "Huskies", "Timberwolves", "Sentinels"),
        "vancouver" to listOf("Cascadia", "Grizzlies", "Mariners", "Orcas"),
        "calgary" to listOf("Stampeders", "Outlaws", "Ranchers", "Wranglers"),
        "atlanta" to listOf("Phoenix", "Firebirds", "Peaches", "Vanguards"),
        "nashville" to listOf("Sounds", "Outlaws", "Rhythm", "Strings"),
        "paris" to listOf("Lumiere", "Etoile", "Musketeers", "Monarchs"),
        "boston" to listOf("Minutemen", "Patriots", "Harbormen", "Mariners"),
        "san francisco" to listOf("Founders", "Fog", "Goldminers", "Admirals"),
        "miami" to listOf("Flamingos", "Tides", "Corsairs", "Hurricanes"),
        "phoenix" to listOf("Scorpions", "Coyotes", "Sidewinders", "Suns"),
        "san diego" to listOf("Breakers", "Admirals", "Mariners", "Surf"),
        "philadelphia" to listOf("Liberty", "Minutemen", "Founders", "Bellringers"),
        "charlotte" to listOf("Crowns", "Monarchs", "Hornets", "Aviators"),
        "salt lake city" to listOf("Peaks", "Avalanche", "Pioneers", "Mountaineers"),
        "portland" to listOf("Pioneers", "Trailblazers", "Timberwolves", "Lumberjacks"),
        "san antonio" to listOf("Guardians", "Rangers", "Mustangs", "Spurs"),
        "kansas city" to listOf("Royals", "Monarchs", "Wranglers", "Cyclones"),
        "seoul" to listOf("Tigers", "Dragons", "Guardians", "Emperors"),
        "sydney" to listOf("Harbor", "Mariners", "Sharks", "Southern Cross"),
        "melbourne" to listOf("Rangers", "Victors", "Southern Stars", "Brigade"),
        "singapore" to listOf("Merlions", "Griffins", "Voyagers", "Tigers"),
        "manila" to listOf("Typhoons", "Eagles", "Voyagers", "Archipelago"),
        "são paulo" to listOf("Imperials", "Jaguars", "Toucans", "Paulistas"),
        "rio de janeiro" to listOf("Samba", "Condors", "Corsairs", "Tides"),
        "buenos aires" to listOf("Condors", "Gauchos", "Pampas", "Stallions"),
        "denver" to listOf("Avalanche", "Summit", "Mountaineers", "Outlaws"),
        "dallas" to listOf("Mavericks", "Mustangs", "Wranglers", "Rangers"),
        "houston" to listOf("Comets", "Voyagers", "Astronauts", "Barons"),
        "washington" to listOf("Monuments", "Capitals", "Sentinels", "Generals"),
        "detroit" to listOf("Forge", "Motors", "Ironclads", "Brigade"),
        "minneapolis" to listOf("Northstars", "Timberwolves", "Voyagers", "Lakes"),
        "cleveland" to listOf("Rockers", "Ironmen", "Erie", "Founders"),
        "pittsburgh" to listOf("Ironclads", "Forge", "Three Rivers", "Rivermen"),
        "baltimore" to listOf("Harbormen", "Ironclads", "Clippers", "Admirals"),
        "tampa" to listOf("Corsairs", "Storm", "Brigade", "Tides"),
        "cincinnati" to listOf("Riverboats", "Crown", "Royals", "Founders"),
        "st. louis" to listOf("Archers", "Spirits", "Monarchs", "Rivermen"),
        "indianapolis" to listOf("Racers", "Pacers", "Checkered", "Crossroads"),
        "milwaukee" to listOf("Millers", "Brewers", "Northmen", "Admirals"),
        "new orleans" to listOf("Brass", "Creoles", "Bayou", "Pelicans"),
        "orlando" to listOf("Solar", "Voyagers", "Astronauts", "Magic"),
        "columbus" to listOf("Aviators", "Explorers", "Capitals", "Union"),
        "buffalo" to listOf("Blizzard", "Bisons", "Niagara", "Ironclads"),
        "jacksonville" to listOf("Gators", "Admirals", "Sharks", "Corsairs"),
        "green bay" to listOf("Norsemen", "Blizzard", "Lumberjacks", "Founders"),
        "memphis" to listOf("Blues", "Pharaohs", "Rhythm", "Hounds"),
        "oklahoma city" to listOf("Thunderbirds", "Twisters", "Bisons", "Outlaws"),
        "sacramento" to listOf("Goldminers", "Capitals", "Monarchs", "Pioneers"),
        "raleigh" to listOf("Oaks", "Tempest", "Aviators", "Vanguards"),
        "san jose" to listOf("Quakes", "Sharks", "Cyber", "Silicon"),
        "hartford" to listOf("Whalers", "Colonials", "Charter", "Minutemen"),
        "edmonton" to listOf("Aurora", "Klondike", "Northmen", "Drillers"),
        "ottawa" to listOf("Capitals", "Senators", "Mounties", "Voyageurs"),
        "winnipeg" to listOf("Blizzard", "Jets", "Northmen", "Prairie"),
        "hamilton" to listOf("Steeltown", "Forge", "Ironmen", "Tigers"),
        "regina" to listOf("Roughriders", "Prairie", "Mounties", "Wheat Kings"),
        "montreal" to listOf("Royals", "Voyageurs", "Sovereigns", "Mounties"),
        "guadalajara" to listOf("Chivas", "Jaguars", "Tapatios", "Condors"),
        "tijuana" to listOf("Xolos", "Frontera", "Corsairs", "Sol"),
        "puebla" to listOf("Camoteros", "Angels", "Sovereigns", "Volcanos"),
        "manchester" to listOf("Citizens", "United", "Cottonmills", "Monarchs"),
        "liverpool" to listOf("Mersey", "Reds", "Harbormen", "Mariners"),
        "glasgow" to listOf("Celtics", "Rangers", "Thistles", "Highlanders"),
        "milan" to listOf("Rossoneri", "Inter", "Vipers", "Lombards"),
        "turin" to listOf("Bianconeri", "Toro", "Alpines", "Sovereigns"),
        "naples" to listOf("Partenopei", "Vesuvio", "Azzurri", "Corsairs"),
        "dortmund" to listOf("Borussia", "Westphalia", "Ironclads", "Founders"),
        "frankfurt" to listOf("Eagles", "Main", "Barons", "Vanguards"),
        "hamburg" to listOf("Hanseatics", "Mariners", "Harbormen", "Pirates"),
        "marseille" to listOf("Olympique", "Phocaeans", "Corsairs", "Mistral"),
        "lyon" to listOf("Lions", "Olympique", "Lumiere", "Gaule"),
        "lisbon" to listOf("Eagles", "Lions", "Navigators", "Admirals"),
        "porto" to listOf("Dragons", "Douro", "Mariners", "Conquerors"),
        "athens" to listOf("Olympians", "Titans", "Spartans", "Athenians"),
        "istanbul" to listOf("Bosphorus", "Lions", "Eagles", "Ottomans"),
        "brussels" to listOf("Royals", "Diables", "Eurostars", "Monarchs"),
        "vienna" to listOf("Danube", "Imperials", "Violets", "Capitals"),
        "stockholm" to listOf("Nordics", "Vikings", "Crowns", "Archipelago"),
        "copenhagen" to listOf("Lions", "Mermaid", "Vikings", "Harbormen"),
        "warsaw" to listOf("Legions", "Eagles", "Vistula", "Hussars"),
        "lima" to listOf("Incas", "Condors", "Alianza", "Andes"),
        "medellín" to listOf("Verdolagas", "Paisas", "Mountain", "Condors"),
        "montevideo" to listOf("Celeste", "Carboneros", "Bolso", "Gauchos"),
        "belo horizonte" to listOf("Roosters", "Cruzeiro", "Miners", "Condors"),
        "porto alegre" to listOf("Tricolor", "Colorados", "Gauchos", "Pampas"),
        "salvador" to listOf("Bahia", "Corsairs", "Sol", "Samba"),
        "curitiba" to listOf("Hurricanes", "Pines", "Parana", "Vanguards"),
        "rosario" to listOf("Canallas", "Leprosos", "Parana", "Gauchos"),
        "córdoba" to listOf("Matadores", "Piratas", "Sierra", "Condors"),
        "quito" to listOf("Altos", "Condors", "Equinox", "Pichincha"),
        "guayaquil" to listOf("Idolos", "Electricos", "Pacifico", "Mariners"),
        "asunción" to listOf("Decanos", "Cyclones", "Guarani", "Sol"),
        "shanghai" to listOf("Sharks", "Dragons", "Bund", "Tigers"),
        "beijing" to listOf("Ducks", "Emperors", "Dragons", "Guardians"),
        "guangzhou" to listOf("Tigers", "Lions", "Pearl", "Dragons"),
        "shenzhen" to listOf("Aviators", "Leopards", "Cyber", "Surge"),
        "hong kong" to listOf("Dragons", "Harbor", "Typhoons", "Phoenix"),
        "osaka" to listOf("Tigers", "Buffaloes", "Shoguns", "Ronin"),
        "mumbai" to listOf("Indians", "Titans", "Monsoon", "Mariners"),
        "delhi" to listOf("Capitals", "Tigers", "Sovereigns", "Royals"),
        "bengaluru" to listOf("Challengers", "Cyber", "Tigers", "Blues"),
        "jakarta" to listOf("Garudas", "Tigers", "Archipelago", "Storm"),
        "bangkok" to listOf("Elephants", "Kings", "Tigers", "Lotus"),
        "taipei" to listOf("Braves", "Dragons", "Typhoons", "Leopards"),
        "ho chi minh city" to listOf("Dragons", "Heat", "Saigon", "Rising"),
        "kuala lumpur" to listOf("Tigers", "Harimau", "Petronas", "Royals"),
        "busan" to listOf("Giants", "Mariners", "Port", "Dragons"),
        "riyadh" to listOf("Crescents", "Falcons", "Desert", "Royals"),
        "doha" to listOf("Pearls", "Falcons", "Oryx", "Sovereigns"),
        "auckland" to listOf("Breakers", "Kiwis", "Harbor", "Mariners")
    )

    private val sportThemedNicknames: Map<SportType, List<String>> = mapOf(
        SportType.BASKETBALL to listOf(
            "Surge", "Hoopsters", "Flight", "Phantoms", "Raptors", "Suns", "Reign", "Crowns"
        ),
        SportType.FOOTBALL to listOf(
            "Dreadnoughts", "Brigade", "Stallions", "Outlaws", "Centurions", "Sentinels", "Gladiators", "Wolverines"
        ),
        SportType.SOCCER to listOf(
            "United", "Athletic", "Sporting", "Dynamo", "Wanderers", "Rovers", "Olympique", "Rangers"
        ),
        SportType.BASEBALL to listOf(
            "Sluggers", "Monarchs", "Pilots", "Red Sox", "Blues", "Barons", "Aces", "Mariners"
        ),
        SportType.HOCKEY to listOf(
            "Avalanche", "Timberwolves", "Kodiak", "Grizzlies", "Northmen", "Tempest", "Icebreakers", "Huskies"
        )
    )

    private val universalRealisticNicknames: List<String> = listOf(
        "Monarchs", "Vanguards", "Stallions", "Sentinels", "Raptors", "Comets",
        "Avalanche", "Outlaws", "Admirals", "Cyclones", "Corsairs", "Griffins",
        "Timberwolves", "Thunderbirds", "Reign", "Dragons", "Mavericks", "Spartans",
        "Phantoms", "Knights", "Barracudas", "Voyagers", "Founders", "Guardians",
        "Trailblazers", "Express", "Huskies", "Condors", "Ocelots", "Wolverines",
        "Scorpions", "Brigade", "Kodiak", "Minutemen", "Tempest", "Grizzlies",
        "Falcons", "Pioneers", "Gladiators", "Dreadnoughts", "Renegades", "Phoenix",
        "Royals", "Surge", "Mustangs", "Strikers", "Wolves", "Centurions",
        "Hurricanes", "Crusaders", "Tornadoes", "Mariners", "Barons", "Captains",
        "Imperials", "Aviators", "Harbormen", "Highlanders", "Lancers", "Rangers"
    )

    fun colorNameFor(hex: Long): String =
        brandColorPalette.find { it.hex == hex }?.name ?: "Custom Color"

    fun isLightColor(hex: Long): Boolean {
        val r = ((hex shr 16) and 0xFF) / 255.0
        val g = ((hex shr 8) and 0xFF) / 255.0
        val b = (hex and 0xFF) / 255.0
        val luminance = (0.299 * r) + (0.587 * g) + (0.114 * b)
        return luminance > 0.68
    }

    fun defaultSecondaryFor(primaryHex: Long): Long {
        val preferredMatches = mapOf(
            0xFF1E3A8AL to 0xFFF59E0BL, // Deep Royal -> Electric Amber
            0xFF7C3AEDL to 0xFFFACC15L, // Violet Neon -> Championship Gold
            0xFFDC2626L to 0xFF111827L, // Crimson Red -> Onyx Black
            0xFFF59E0BL to 0xFF0F172AL, // Electric Amber -> Midnight Navy
            0xFF059669L to 0xFFD97706L, // Emerald Green -> Vegas Bronze
            0xFF0284C7L to 0xFF84CC16L, // Pacific Blue -> Volt Lime
            0xFF06B6D4L to 0xFF0F172AL, // Cyan Pulse -> Midnight Navy
            0xFF8B5CF6L to 0xFFF8FAFC   // Frost White accent
        )
        val mapped = preferredMatches[primaryHex]
        if (mapped != null && mapped != primaryHex) return mapped
        return if (isLightColor(primaryHex)) {
            if (primaryHex != 0xFF0F172AL) 0xFF0F172AL else 0xFF1E3A8AL
        } else {
            if (primaryHex != 0xFFFACC15L) 0xFFFACC15L else 0xFFF8FAFC
        }
    }

    fun normalizeColorPair(primaryHex: Long, secondaryHex: Long?): Pair<Long, Long> {
        val chosenPrimary = primaryHex
        val candidateSecondary = secondaryHex ?: defaultSecondaryFor(chosenPrimary)
        val chosenSecondary = if (candidateSecondary == chosenPrimary) {
            defaultSecondaryFor(chosenPrimary)
        } else {
            candidateSecondary
        }
        return chosenPrimary to chosenSecondary
    }

    fun generateRandomColorPair(
        currentPrimaryHex: Long? = null,
        currentSecondaryHex: Long? = null,
        random: Random = Random.Default
    ): Pair<Long, Long> {
        val primaryPool = brandColorPalette.filter { it.hex != currentPrimaryHex }
        val primary = primaryPool.random(random).hex
        val secondaryPool = brandColorPalette.filter {
            it.hex != primary && !(it.hex == currentSecondaryHex && primary == currentPrimaryHex)
        }
        val secondary = secondaryPool.random(random).hex
        return primary to secondary
    }

    fun generateRandomRealisticNickname(
        city: MarketCity? = null,
        existingFranchises: List<Franchise> = emptyList(),
        sportType: SportType = SportType.BASKETBALL,
        excludeNickname: String? = null,
        random: Random = Random.Default
    ): String {
        val taken = existingFranchises.map { it.nickname.trim().lowercase() }.toSet()
        val excluded = excludeNickname?.trim()?.lowercase()
        val cityKey = city?.name?.trim()?.lowercase()
        val citySuggestions = if (cityKey != null) cityThemedNicknames[cityKey].orEmpty() else emptyList()
        val sportSuggestions = sportThemedNicknames[sportType].orEmpty()

        val combinedPool = (citySuggestions + sportSuggestions + universalRealisticNicknames)
            .distinct()
            .filter { cand ->
                val norm = cand.trim().lowercase()
                norm !in taken && (excluded == null || norm != excluded)
            }

        if (combinedPool.isNotEmpty()) {
            // Favor city-specific options early while keeping full realistic variety across clicks
            val weighted = if (citySuggestions.any { it.trim().lowercase() !in taken && it.trim().lowercase() != excluded }) {
                val freshCity = citySuggestions.filter {
                    val norm = it.trim().lowercase()
                    norm !in taken && norm != excluded
                }
                if (random.nextFloat() < 0.45f) freshCity else combinedPool
            } else {
                combinedPool
            }
            return weighted.random(random)
        }

        val fallback = universalRealisticNicknames.filter { it.trim().lowercase() != excluded }
        return if (fallback.isNotEmpty()) fallback.random(random) else "Vanguards"
    }
}
