package com.example.data

import com.example.R
import kotlin.random.Random

/**
 * Provides:
 * - Exactly 10 fixed recognizable AI pilot names for Quick Race & Career modes.
 * - 10,000+ unique realistic human nicknames/abbreviations/first names for World Online matchmaking.
 * - Mapping from each TrackId to its dedicated photographic artwork drawable.
 */
object RacerNameGenerator {

    // Exactly 10 fixed AI names for offline/solo modes (Quick Race & Career)
    val fixedAiNames: List<String> = listOf(
        "K. Mercer",
        "V. Vega",
        "R. Kage",
        "N. Sato",
        "M. Cross",
        "L. Vance",
        "S. Drago",
        "E. Nova",
        "T. Koda",
        "D. Steel"
    )

    // Large combinatorial pools yielding well over 10,000+ distinct natural player pseudonyms
    private val standaloneHandles = listOf(
        "The Impact", "Flash", "Joseph", "DKS", "Kev", "Samuel", "Shadow", "Vortex",
        "Nyx", "Marcus", "Yanis", "Tarek", "Omar", "David", "Daniel", "Patrick",
        "Cedric", "Junior", "Isaac", "Gabriel", "Nathan", "Enzo", "Lucas", "Mateo",
        "Noah", "Leo", "Adam", "Mael", "Rayan", "Ibrahim", "Moussa", "Koffi", "Didier",
        "Axel", "Bruno", "Fabrice", "Lionel", "Olivier", "Romain", "Thierry", "Serge",
        "Youssef", "Karim", "Samir", "Benoit", "Franck", "Herve", "Sonia", "Sarah",
        "Chloe", "Ines", "Nadia", "Amine", "Bilal", "Zack", "Momo", "Sami", "Hugo",
        "Theo", "Alex", "Jordan", "Dylan", "Bryan", "Kevin", "Jason", "Chris", "Steve",
        "Mike", "Tony", "Rico", "Max", "Blaze", "Ghost", "Raven", "Falcon", "Cobra",
        "Wolf", "Titan", "Bolt", "Storm", "Spike", "Ace", "Drift", "Nitro", "Turbo",
        "Rider", "King", "Boss", "Spark", "Pulse", "Venom", "Fury", "Sonic", "Jet",
        "Rogue", "Maverick", "Striker", "Clutch", "Apex", "Zero", "Kairo", "Soren",
        "Dante", "Ezio", "Kratos", "Zola", "Koba", "Malik", "Tariq", "Femi", "Tunde",
        "Ayo", "Seyi", "Chidi", "Emeka", "Nabil", "Walid", "Reda", "Sofiane", "Mehdi"
    )

    private val prefixes = listOf(
        "The", "Mr", "DJ", "Pro", "Big", "Lil", "Top", "Real", "Dark", "Fast", "Red",
        "Blue", "Gold", "Ice", "Hot", "Sky", "Air", "Neo", "X", "Z", "El", "La", "Dr",
        "K", "M", "S", "J", "D", "R", "T", "V", "N", "B", "C", "A", "P", "L", "F", "G"
    )

    private val roots = listOf(
        "Impact", "Flash", "Speed", "Drift", "Nitro", "Turbo", "Viper", "Wolf", "Lion",
        "Tiger", "Hawk", "Eagle", "Cobra", "Fox", "Shark", "Storm", "Bolt", "Fire",
        "Frost", "Night", "Ghost", "Blade", "Steel", "Crown", "Star", "Moon", "Sun",
        "Wave", "Pulse", "Flow", "Rush", "Zoom", "Beat", "Vibe", "King", "Boss", "Ace",
        "Hero", "Legend", "Pilot", "Racer", "Driver", "Wheel", "Track", "Street", "Road",
        "City", "Port", "Peak", "Nova", "Aura", "Echo", "Onyx", "Jade", "Ruby", "Zero",
        "One", "Max", "Ray", "Kev", "Sam", "Joe", "Leo", "Ben", "Tom", "Dan", "Luc",
        "Nico", "Momo", "Sami", "Yani", "Taro", "Koda", "Vega", "Sato", "Rico", "Diaz",
        "Babi", "Kin", "Dakar", "Lagos", "Abj", "Casa", "Lyon", "Paris", "Mtp", "Toul",
        "DKS", "KMS", "NXR", "GTR", "AMG", "RS", "GT", "XR", "VX", "FX", "SK", "JD",
        "MK", "TL", "BR", "CR", "FR", "PN", "SN", "DR", "ZP", "KL", "MN", "PR", "TR"
    )

    private val suffixes = listOf(
        "", "", "", "", "7", "9", "10", "11", "13", "21", "23", "24", "27", "33", "44",
        "55", "69", "77", "88", "91", "93", "94", "95", "99", "01", "07", "08", "09",
        "225", "243", "221", "237", "212", "213", "216", "234", "242", "241", "GT", "RS",
        "PRO", "VIP", "TV", "DZ", "FR", "SN", "CI", "CD", "CM", "X", "Z", "Jr", "SR"
    )

    private val firstNames = listOf(
        "Joseph", "Samuel", "Emmanuel", "Christian", "Franck", "Patrick", "Michel",
        "Olivier", "Laurent", "Eric", "Bruno", "Alain", "Jean", "Paul", "Marc", "Pierre",
        "Lucas", "Hugo", "Louis", "Arthur", "Enzo", "Nathan", "Ethan", "Yanis", "Ibrahim",
        "Ismael", "Moussa", "Oumar", "Mamadou", "Bakary", "Cheikh", "Amadou", "Souleymane",
        "Karim", "Youssef", "Hamza", "Ayoub", "Anas", "Mehdi", "Rayan", "Nabil", "Fares",
        "David", "Daniel", "Jonathan", "Benjamin", "Kevin", "Jordan", "Dylan", "Bryan",
        "Sarah", "Amina", "Fatima", "Mariam", "Kenza", "Ines", "Lea", "Camille", "Emma",
        "Chloe", "Manon", "Nadia", "Grace", "Esther", "Ruth", "Deborah", "Rachel", "Naomi"
    )

    private val lastInitials = "ABCDEFGHJKLMNPRSTVWYZ"

    /**
     * Generates a deterministic batch of [count] unique realistic human nicknames
     * drawn from a space of 10,000+ distinct combinations.
     */
    fun generateUniqueOnlineNames(count: Int, seed: Long = System.nanoTime()): List<String> {
        val rng = Random(seed)
        val result = LinkedHashSet<String>()
        var guard = 0
        while (result.size < count && guard < count * 20) {
            guard++
            val candidate = when (rng.nextInt(5)) {
                0 -> standaloneHandles[rng.nextInt(standaloneHandles.size)]
                1 -> "${prefixes[rng.nextInt(prefixes.size)]} ${roots[rng.nextInt(roots.size)]}"
                2 -> {
                    val fn = firstNames[rng.nextInt(firstNames.size)]
                    if (rng.nextBoolean()) "$fn ${lastInitials[rng.nextInt(lastInitials.length)]}."
                    else "${fn}${suffixes[rng.nextInt(suffixes.size)]}"
                }
                3 -> {
                    val a = roots[rng.nextInt(roots.size)]
                    val s = suffixes[rng.nextInt(suffixes.size)]
                    if (rng.nextFloat() < 0.45f) "${a}_$s".trimEnd('_') else "$a$s"
                }
                else -> {
                    val p = prefixes[rng.nextInt(prefixes.size)]
                    val r = roots[rng.nextInt(roots.size)]
                    val s = suffixes[rng.nextInt(suffixes.size)]
                    "$p$r$s"
                }
            }.trim().take(20)
            if (candidate.length >= 3) result.add(candidate)
        }
        return result.toList()
    }

    fun trackDrawableRes(trackId: TrackId): Int = when (trackId) {
        TrackId.NEON_BAY -> R.drawable.img_track_neon_bay
        TrackId.CANYON_RUN -> R.drawable.img_track_canyon_run
        TrackId.MIDNIGHT_DOCKS -> R.drawable.img_track_midnight_docks
        TrackId.REDLINE_GORGE -> R.drawable.img_track_redline_gorge
        TrackId.METRO_TUNNEL -> R.drawable.img_track_metro_tunnel
        TrackId.SKY_BRIDGE -> R.drawable.img_track_sky_bridge
        TrackId.SOLAR_DESERT -> R.drawable.img_track_solar_desert
        TrackId.STORM_COAST -> R.drawable.img_track_storm_coast
        TrackId.SAKURA_PASS -> R.drawable.img_track_sakura_pass_1797928142180
        TrackId.EMERALD_JUNGLE -> R.drawable.img_track_emerald_jungle_1797928142637
        TrackId.HIGHWAY_SIERRA -> R.drawable.img_track_solar_desert
        TrackId.ALPINE_SNOW -> R.drawable.img_track_redline_gorge
        TrackId.REDWOOD_FOREST -> R.drawable.img_track_emerald_jungle_1797928142637
        TrackId.CONTAINER_PORT -> R.drawable.img_track_midnight_docks
        TrackId.SUNSET_SUBURBS -> R.drawable.img_track_neon_bay
        TrackId.CORAL_BEACH -> R.drawable.img_track_coral_beach
    }
}
