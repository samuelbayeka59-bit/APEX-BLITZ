package com.example.data

object GameCatalog {
    // 50 distinct vehicles with fixed real performance (no performance upgrades — buy better cars!).
    // The original 10 car IDs are preserved untouched for Firestore save compatibility.
    val cars: List<CarSpec> = listOf(
        // === TIER 1: DÉBUTANT (vivid authentic motorsport paint colors + tougher progression pricing!) ===
        CarSpec("apex_gtr", "KARTOS S1", "Débutant", BodyStyle.RALLY_HATCH, 0, 0, 38f, 34f, 46f, 42f, 35f, "#1D4ED8", "#7A8698", "#00E5FF"),
        CarSpec("canyon_civic", "VORTEX COMPACT", "Débutant", BodyStyle.RALLY_HATCH, 12000, 0, 42f, 38f, 49f, 44f, 38f, "#C81E1E", "#151A22", "#3B82F6"),
        CarSpec("metro_polo", "NOVA CITY 1.6", "Débutant", BodyStyle.RALLY_HATCH, 18500, 0, 44f, 41f, 51f, 46f, 40f, "#D95D00", "#151A22", "#FF9E00"),
        CarSpec("strada_coupe", "STRADA 200", "Débutant", BodyStyle.COUPE_GT, 26000, 0, 47f, 43f, 52f, 48f, 42f, "#0F7A4A", "#687382", "#00E676"),
        CarSpec("drift_s15", "KAIRO S15", "Rue", BodyStyle.DRIFT_COUPE, 34000, 0, 50f, 48f, 56f, 48f, 47f, "#9D174D", "#7A8698", "#FF1E8A"),
        CarSpec("rally_evo", "TORQUE EVO IX", "Rue", BodyStyle.RALLY_HATCH, 42000, 0, 52f, 54f, 60f, 58f, 50f, "#1E40AF", "#C89B1E", "#00E5FF"),
        CarSpec("breeze_miata", "SOLARIS MX", "Rue", BodyStyle.DRIFT_COUPE, 50000, 0, 54f, 52f, 64f, 44f, 49f, "#B91C1C", "#687382", "#FF3358"),
        CarSpec("bravo_gt", "MONZA GT-S", "Rue", BodyStyle.COUPE_GT, 58000, 0, 57f, 53f, 58f, 52f, 52f, "#C28E0E", "#182032", "#FF9E00"),
        CarSpec("kodiak_4x4", "KODIAK TRAIL", "Tout-Terrain", BodyStyle.ARMORED_SUV, 66000, 0, 55f, 51f, 54f, 74f, 50f, "#2F4858", "#5A6573", "#00E676"),
        CarSpec("tokyo_rx", "SHINOBI RX", "Rue", BodyStyle.DRIFT_COUPE, 74000, 0, 59f, 57f, 65f, 49f, 55f, "#6D28D9", "#7A8698", "#9C4DFF"),

        // === TIER 2: SPORT ===
        CarSpec("vortex_sv", "VORTEX SV", "Sport", BodyStyle.HYPER_WEDGE, 88000, 0, 62f, 59f, 64f, 54f, 58f, "#BE185D", "#151A22", "#00E5FF"),
        CarSpec("atlas_suv", "ATLAS V8 TITAN", "SUV Blindé", BodyStyle.ARMORED_SUV, 102000, 0, 60f, 58f, 57f, 84f, 56f, "#334155", "#B45309", "#00E676"),
        CarSpec("muscle_gt500", "RONIN GT500", "Muscle", BodyStyle.MUSCLE_BEAST, 118000, 0, 65f, 64f, 56f, 68f, 61f, "#B91C1C", "#182032", "#FF9E00"),
        CarSpec("coupe_m4", "VALK M4 COMP", "Sport", BodyStyle.COUPE_GT, 134000, 0, 66f, 65f, 67f, 59f, 62f, "#0369A1", "#687382", "#00E5FF"),
        CarSpec("nismo_z", "FUJIN Z-PRO", "Sport", BodyStyle.COUPE_GT, 150000, 0, 68f, 66f, 69f, 58f, 64f, "#475569", "#B91C1C", "#FF3358"),
        CarSpec("charger_srt", "HAVOC HEMI", "Muscle", BodyStyle.MUSCLE_BEAST, 166000, 0, 70f, 68f, 55f, 75f, 65f, "#1E293B", "#C89B1E", "#FF9E00"),
        CarSpec("rally_wrx", "TEMPEST STI", "Rallye", BodyStyle.RALLY_HATCH, 182000, 0, 67f, 70f, 73f, 65f, 66f, "#1D4ED8", "#EAB308", "#00E5FF"),
        CarSpec("alpha_giulia", "CORSA V6", "Sport", BodyStyle.COUPE_GT, 198000, 0, 71f, 69f, 72f, 60f, 67f, "#991B1B", "#687382", "#FF3358"),
        CarSpec("suprema_a90", "SHOGUN A90", "Sport", BodyStyle.DRIFT_COUPE, 214000, 0, 73f, 71f, 74f, 60f, 70f, "#C2410C", "#182032", "#FF9E00"),
        CarSpec("defender_x", "IRONCLAD G63", "SUV Blindé", BodyStyle.ARMORED_SUV, 232000, 0, 69f, 67f, 62f, 90f, 68f, "#1F2937", "#CA8A04", "#00E5FF"),

        // === TIER 3: SUPER SPORT ===
        CarSpec("spectre_r8", "SPECTRE R8", "Muscle", BodyStyle.MUSCLE_BEAST, 255000, 0, 76f, 74f, 68f, 78f, 72f, "#B45309", "#182032", "#FF3358"),
        CarSpec("viper_acr", "VIPER VENOM", "Super", BodyStyle.COUPE_GT, 280000, 0, 78f, 76f, 75f, 66f, 74f, "#15803D", "#7A8698", "#00E676"),
        CarSpec("porsche_gt3", "KRONOS GT3", "Super", BodyStyle.TRACK_MONSTER, 308000, 0, 79f, 78f, 82f, 65f, 76f, "#0E7490", "#151A22", "#00E5FF"),
        CarSpec("amg_gtr", "VALHALLA GTR", "Super", BodyStyle.COUPE_GT, 336000, 0, 80f, 79f, 77f, 71f, 77f, "#047857", "#151A22", "#00E676"),
        CarSpec("huracan_evo", "TORMENTA EVO", "Super", BodyStyle.HYPER_WEDGE, 366000, 0, 82f, 81f, 80f, 67f, 79f, "#CA8A04", "#151A22", "#FF9E00"),
        CarSpec("f8_tributo", "SCUDERIA F8", "Super", BodyStyle.HYPER_WEDGE, 396000, 0, 83f, 82f, 83f, 64f, 80f, "#DC2626", "#687382", "#FF3358"),
        CarSpec("mc_720s", "AERO 720X", "Super", BodyStyle.HYPER_WEDGE, 428000, 0, 84f, 83f, 84f, 63f, 82f, "#EA580C", "#151A22", "#00E5FF"),
        CarSpec("nsx_type_s", "AKIRA NSX", "Super", BodyStyle.CYBER_GT, 460000, 0, 82f, 85f, 83f, 68f, 83f, "#2563EB", "#687382", "#00E5FF"),
        CarSpec("ford_gt_lm", "LEMANS GT", "Track", BodyStyle.PROTO_X, 492000, 0, 85f, 83f, 85f, 66f, 84f, "#1E3A8A", "#7A8698", "#FF1E8A"),
        CarSpec("corvette_z06", "STINGRAY Z06", "Super", BodyStyle.MUSCLE_BEAST, 526000, 0, 84f, 84f, 79f, 74f, 82f, "#374151", "#B91C1C", "#FF3358"),

        // === TIER 4: HYPERCAR ===
        CarSpec("fury_x1", "FURY X1", "Hyper", BodyStyle.PROTO_X, 565000, 0, 87f, 86f, 86f, 72f, 85f, "#7E22CE", "#00E5FF", "#9C4DFF"),
        CarSpec("urus_perf", "BEHEMOTH RS", "Hyper SUV", BodyStyle.ARMORED_SUV, 605000, 0, 83f, 85f, 74f, 94f, 84f, "#A16207", "#151A22", "#FF9E00"),
        CarSpec("svj_road", "TEMPESTA SVJ", "Hyper", BodyStyle.HYPER_WEDGE, 645000, 0, 88f, 87f, 85f, 70f, 87f, "#16A34A", "#151A22", "#00E676"),
        CarSpec("sf90_strad", "INFERNO SF90", "Hyper", BodyStyle.HYPER_WEDGE, 690000, 0, 89f, 89f, 86f, 69f, 88f, "#B91C1C", "#CA8A04", "#FF9E00"),
        CarSpec("p1_gtr", "ECLIPSE P1", "Hyper", BodyStyle.TRACK_MONSTER, 735000, 0, 90f, 88f, 89f, 68f, 89f, "#D97706", "#151A22", "#00E5FF"),
        CarSpec("laferrari_ap", "MONARCH AP", "Hyper", BodyStyle.PROTO_X, 780000, 0, 90f, 90f, 88f, 68f, 90f, "#991B1B", "#151A22", "#FF3358"),
        CarSpec("porsche_918", "HYBRID 918X", "Hyper", BodyStyle.CYBER_GT, 825000, 0, 89f, 92f, 89f, 72f, 90f, "#4B5563", "#00E676", "#00E5FF"),
        CarSpec("huayra_bc", "ZEPHYR BC", "Hyper", BodyStyle.PROTO_X, 875000, 0, 91f, 89f, 90f, 70f, 91f, "#0F766E", "#CA8A04", "#00E5FF"),
        CarSpec("agera_rs", "VALHALLA RS", "Hyper", BodyStyle.HYPER_WEDGE, 925000, 0, 93f, 91f, 88f, 71f, 92f, "#334155", "#FF1E8A", "#00E5FF"),
        CarSpec("chiron_ss", "TITAN 1600", "Hyper", BodyStyle.CYBER_GT, 980000, 0, 95f, 92f, 86f, 82f, 92f, "#1D4ED8", "#38BDF8", "#00E5FF"),

        // === TIER 5: ÉLITE & FORMULE ===
        CarSpec("valkyrie_z", "VALKYRIE Z", "Cyber", BodyStyle.CYBER_GT, 1050000, 0, 93f, 94f, 91f, 76f, 93f, "#059669", "#151A22", "#00E676"),
        CarSpec("jesko_abs", "FENRIR 500", "Élite", BodyStyle.HYPER_WEDGE, 1120000, 0, 97f, 93f, 91f, 72f, 95f, "#D95D00", "#151A22", "#FF9E00"),
        CarSpec("bolide_x", "METEOR R", "Track", BodyStyle.TRACK_MONSTER, 1190000, 0, 96f, 95f, 94f, 74f, 95f, "#0284C7", "#151A22", "#00E5FF"),
        CarSpec("aston_valk", "VALK PRO AMR", "Track", BodyStyle.PROTO_X, 1260000, 0, 95f, 95f, 96f, 70f, 94f, "#047857", "#C89B1E", "#00E676"),
        CarSpec("lotus_evija", "VOLT EVIJA", "Cyber", BodyStyle.CYBER_GT, 1340000, 0, 96f, 98f, 92f, 73f, 96f, "#1E293B", "#7A8698", "#00E5FF"),
        CarSpec("rimac_nev", "ION NEVERA", "Cyber", BodyStyle.CYBER_GT, 1420000, 0, 97f, 99f, 91f, 78f, 96f, "#1D4ED8", "#687382", "#00E5FF"),
        CarSpec("senna_gtr", "LEGEND GTR", "Track", BodyStyle.TRACK_MONSTER, 1500000, 0, 95f, 96f, 98f, 72f, 95f, "#B91C1C", "#687382", "#FF1E8A"),
        CarSpec("f1_silver", "SILVER ARROW F1", "Formule", BodyStyle.FORMULA_OPEN, 1560000, 0, 98f, 98f, 99f, 64f, 97f, "#64748B", "#00E5FF", "#00E5FF"),
        CarSpec("formula_x", "APEX F1-X", "Formule", BodyStyle.FORMULA_OPEN, 1620000, 0, 99f, 98f, 100f, 66f, 98f, "#111827", "#CA8A04", "#00E5FF"),
        CarSpec("phantom_rs", "PHANTOM RS", "Élite", BodyStyle.TRACK_MONSTER, 1680000, 0, 100f, 99f, 98f, 88f, 100f, "#7C3AED", "#FF1E8A", "#00E5FF")
    )

    val tracks: List<TrackDef> = listOf(
        TrackDef(TrackId.NEON_BAY, difficulty = 1, defaultLaps = 2, trackLengthM = 5800, ambientTheme = 0),
        TrackDef(TrackId.CANYON_RUN, difficulty = 2, defaultLaps = 2, trackLengthM = 6200, ambientTheme = 1),
        TrackDef(TrackId.REDLINE_GORGE, difficulty = 3, defaultLaps = 2, trackLengthM = 6700, ambientTheme = 3),
        TrackDef(TrackId.SOLAR_DESERT, difficulty = 2, defaultLaps = 2, trackLengthM = 6400, ambientTheme = 6),
        TrackDef(TrackId.METRO_TUNNEL, difficulty = 2, defaultLaps = 2, trackLengthM = 6100, ambientTheme = 4),
        TrackDef(TrackId.SKY_BRIDGE, difficulty = 2, defaultLaps = 2, trackLengthM = 6800, ambientTheme = 5),
        TrackDef(TrackId.MIDNIGHT_DOCKS, difficulty = 3, defaultLaps = 2, trackLengthM = 6300, ambientTheme = 2),
        TrackDef(TrackId.STORM_COAST, difficulty = 3, defaultLaps = 2, trackLengthM = 6600, ambientTheme = 7),
        TrackDef(TrackId.SAKURA_PASS, difficulty = 3, defaultLaps = 2, trackLengthM = 6500, ambientTheme = 8),
        TrackDef(TrackId.EMERALD_JUNGLE, difficulty = 4, defaultLaps = 2, trackLengthM = 6700, ambientTheme = 9),
        TrackDef(TrackId.HIGHWAY_SIERRA, difficulty = 2, defaultLaps = 2, trackLengthM = 6400, ambientTheme = 1),
        TrackDef(TrackId.ALPINE_SNOW, difficulty = 3, defaultLaps = 2, trackLengthM = 6500, ambientTheme = 3),
        TrackDef(TrackId.REDWOOD_FOREST, difficulty = 3, defaultLaps = 2, trackLengthM = 6200, ambientTheme = 9),
        TrackDef(TrackId.CONTAINER_PORT, difficulty = 3, defaultLaps = 2, trackLengthM = 6000, ambientTheme = 2),
        TrackDef(TrackId.SUNSET_SUBURBS, difficulty = 2, defaultLaps = 2, trackLengthM = 5900, ambientTheme = 0),
        TrackDef(TrackId.CORAL_BEACH, difficulty = 1, defaultLaps = 2, trackLengthM = 6100, ambientTheme = 0)
    )

    val careerTierNames: List<String> = listOf(
        "Division Rookie",
        "Ligue Urbaine",
        "Circuit Pro",
        "Classe GT Mondiale",
        "Légendes Apex"
    )

    val stickers: List<Pair<String, String>> = listOf(
        "😂" to "Bien essayé !",
        "😭" to "Aïe !",
        "👏" to "Bravo !",
        "🔥" to "En feu !",
        "🏆" to "Champion !",
        "⚡" to "Trop rapide !",
        "💀" to "Détruit !",
        "😎" to "Facile !",
        "👋" to "Salut !",
        "😱" to "Incroyable !"
    )

    // 5 distinct Career Modes × 50 Sectors × 3 Events each (preserving starter IDs for HISTOIRE!)
    val careerEvents: List<CareerEventDef> = buildList {
        val sectorThemes = listOf(
            "Baie Côtière", "Canyon Rouge", "Col Alpin", "Autoroute Dorée", "Tunnel Métro",
            "Viaduc Océan", "Docks Crépuscule", "Côte Orageuse", "Col Sakura", "Viaduc Émeraude",
            "Sierra Ensoleillée", "Sommet Blanc", "Forêt des Séquoias", "Zone Conteneurs", "Quartier Soleil",
            "Plage Corail"
        )
        val stagePrefixes = listOf(
            "Sprint", "Tourbillon", "Chasse", "Épreuve", "Coupe", "Défi", "Assaut", "Finale", "Blitz", "Grand Prix"
        )
        val rivals = listOf(
            "K. Mercer", "V. Vega", "R. Kage", "L. Vance", "S. Moreau", "T. Tanaka",
            "D. Cross", "N. Kovacs", "M. Silva", "Apex King"
        )
        val trackCycle = listOf(
            TrackId.NEON_BAY, TrackId.CANYON_RUN, TrackId.REDLINE_GORGE, TrackId.SOLAR_DESERT, TrackId.METRO_TUNNEL,
            TrackId.SKY_BRIDGE, TrackId.MIDNIGHT_DOCKS, TrackId.STORM_COAST, TrackId.SAKURA_PASS, TrackId.EMERALD_JUNGLE,
            TrackId.HIGHWAY_SIERRA, TrackId.ALPINE_SNOW, TrackId.REDWOOD_FOREST, TrackId.CONTAINER_PORT, TrackId.SUNSET_SUBURBS,
            TrackId.CORAL_BEACH
        )

        for (mode in CareerMode.entries) {
            val modeOffset = mode.ordinal * 3
            for (sector in 1..50) {
                val tierIdx = ((sector - 1) / 10).coerceIn(0, 4)
                val tierName = careerTierNames[tierIdx]
                val baseTrack = trackCycle[(sector - 1 + modeOffset) % trackCycle.size]
                val altTrack = trackCycle[(sector + 2 + modeOffset) % trackCycle.size]
                val bossTrack = trackCycle[(sector + 4 + modeOffset) % trackCycle.size]
                val roman = if (sector > 10) "I".repeat(((sector - 1) / 10).coerceAtMost(4)) else ""
                val sectorName = "${sectorThemes[(sector - 1 + modeOffset) % sectorThemes.size]} $roman".trim()
                val reqFans = if (sector == 1) 0 else (sector - 1) * 145
                // Rewarding economy: ~20 wins easily buys the 2nd car (12 000 CR)
                val modeMult = 1f + mode.ordinal * 0.14f
                val baseCredits = ((480 + (sector - 1) * 85) * modeMult).toInt()
                val baseFans = (60 + (sector - 1) * 18)
                val baseXp = (110 + (sector - 1) * 28)
                val lapsMain = when {
                    mode == CareerMode.LEGENDES -> 3
                    sector >= 38 -> 3
                    else -> 2
                }
                val id1: String
                val id2: String
                val id3: String
                if (mode == CareerMode.HISTOIRE) {
                    id1 = when (sector) {
                        1 -> "ev_neon_1"; 2 -> "ev_canyon_1"; 3 -> "ev_docks_1"; 4 -> "ev_redline_1"
                        else -> "ev_s${sector.toString().padStart(2, '0')}_1"
                    }
                    id2 = when (sector) {
                        1 -> "ev_neon_2"; 2 -> "ev_canyon_2"; 3 -> "ev_docks_2"; 4 -> "ev_redline_2"
                        else -> "ev_s${sector.toString().padStart(2, '0')}_2"
                    }
                    id3 = when (sector) {
                        1 -> "ev_neon_3"; 2 -> "ev_canyon_3"; 3 -> "ev_docks_3"; 4 -> "ev_redline_3"
                        else -> "ev_s${sector.toString().padStart(2, '0')}_3"
                    }
                } else {
                    val p = mode.idPrefix
                    val s = sector.toString().padStart(2, '0')
                    id1 = "${p}_s${s}_1"
                    id2 = "${p}_s${s}_2"
                    id3 = "${p}_s${s}_3"
                }

                val targetSec = (385 - tierIdx * 16 + if (lapsMain == 3) 140 else 0).coerceAtLeast(280)
                val driftGoal = 120 + tierIdx * 65
                val koGoal = (if (mode == CareerMode.ELIMINATION) 2 + tierIdx / 2 else 1 + tierIdx / 2).coerceAtMost(4)
                val baseGrid = when {
                    sector >= 38 -> 30
                    sector >= 24 -> 20
                    sector >= 11 -> 15
                    else -> 10
                }
                val racersForEvent1 = if (mode == CareerMode.GRILLE_30 || (sector % 10 == 0 && mode == CareerMode.HISTOIRE)) 30 else baseGrid
                val racersForEvent2 = if (mode == CareerMode.GRILLE_30) 30 else baseGrid
                val racersForEvent3 = if (mode == CareerMode.GRILLE_30 || sector == 50) 30 else baseGrid
                val elim1 = (mode == CareerMode.ELIMINATION) || (mode == CareerMode.HISTOIRE && sector % 5 == 0)
                val elim2 = (mode == CareerMode.ELIMINATION)

                val pureRace1 = when (mode) {
                    CareerMode.SPRINT_PUR -> true
                    CareerMode.HISTOIRE -> (sector % 5 == 0)
                    else -> false
                }
                add(
                    CareerEventDef(
                        id = id1,
                        chapter = sector,
                        tierName = tierName,
                        chapterName = sectorName,
                        title = "${stagePrefixes[(sector - 1 + modeOffset) % stagePrefixes.size]} • ${baseTrack.label}",
                        trackId = baseTrack,
                        type = if (mode == CareerMode.ELIMINATION) EventType.DESTRUCTION else EventType.RACE,
                        laps = lapsMain,
                        requiredFans = reqFans,
                        rewardCredits = baseCredits + if (pureRace1) 120 else 0,
                        rewardFans = baseFans + if (racersForEvent1 == 30) 35 else 0,
                        rewardXp = baseXp + if (pureRace1) 40 else 0,
                        targetTimeSec = targetSec,
                        star1Label = if (pureRace1) "1er: 1★ (Top 3 qualifié)" else "Terminer la course",
                        star2Label = if (pureRace1) "2e: 2★ • Sans pouvoirs" else "Finir Top 3",
                        star3Label = if (pureRace1) "3e: 3★ • Sans pouvoirs" else if (racersForEvent1 == 30) "Battre les 29 rivaux (1er)" else "Remporter la 1re place",
                        star2MaxPos = 3,
                        mustFinishFirst = false,
                        noPowerUps = pureRace1,
                        mode = mode,
                        totalRacers = racersForEvent1,
                        isElimination = elim1
                    )
                )

                val isDestruct = (mode == CareerMode.ELIMINATION) || (mode != CareerMode.SPRINT_PUR && sector % 2 == 1)
                val pureEvent2 = (mode == CareerMode.SPRINT_PUR)
                add(
                    CareerEventDef(
                        id = id2,
                        chapter = sector,
                        tierName = tierName,
                        chapterName = sectorName,
                        title = if (isDestruct) "Impact • ${altTrack.label}" else "Chrono • ${altTrack.label}",
                        trackId = altTrack,
                        type = if (isDestruct) EventType.DESTRUCTION else EventType.TIME_ATTACK,
                        laps = lapsMain,
                        requiredFans = reqFans + 45,
                        rewardCredits = baseCredits + 110,
                        rewardFans = baseFans + 25,
                        rewardXp = baseXp + 32,
                        targetTimeSec = targetSec - 15,
                        star1Label = if (pureEvent2) "1er: 1★ (Top 3 qualifié)" else "Terminer la course",
                        star2Label = if (pureEvent2) "2e: 2★ • Sans pouvoirs" else if (isDestruct) "Finir Top 3" else "Sous ${targetSec - 15}s ou Top 3",
                        star3Label = if (pureEvent2) "3e: 3★ • Sans pouvoirs" else if (isDestruct) "Top 2 + $koGoal K.O." else "1er + Dérapage $driftGoal pts",
                        star2MaxPos = 3,
                        star3Takedowns = if (isDestruct) koGoal else 0,
                        star3DriftScore = if (isDestruct) 0 else driftGoal,
                        mustFinishFirst = false,
                        noPowerUps = pureEvent2,
                        mode = mode,
                        totalRacers = racersForEvent2,
                        isElimination = elim2
                    )
                )

                val bossName = rivals[(sector - 1 + modeOffset) % rivals.size]
                val pureBoss = (mode == CareerMode.SPRINT_PUR || (mode == CareerMode.LEGENDES && sector % 5 == 0) || sector == 50)
                add(
                    CareerEventDef(
                        id = id3,
                        chapter = sector,
                        tierName = tierName,
                        chapterName = sectorName,
                        title = if (sector == 50) "Finale Mondiale : Apex King" else "Duel : $bossName",
                        trackId = bossTrack,
                        type = EventType.BOSS,
                        laps = if (sector % 10 == 0 || mode == CareerMode.LEGENDES) 3 else lapsMain,
                        requiredFans = reqFans + 95,
                        rewardCredits = baseCredits + 240 + if (pureBoss) 130 else 0,
                        rewardFans = baseFans + 55 + if (pureBoss) 25 else 0,
                        rewardXp = baseXp + 75 + if (pureBoss) 30 else 0,
                        targetTimeSec = targetSec,
                        star1Label = if (pureBoss) "1er: 1★ (Top 3 qualifié)" else "Terminer le duel",
                        star2Label = if (pureBoss) "2e: 2★ • Sans pouvoirs" else "Finir Top 2",
                        star3Label = if (pureBoss) "3e: 3★ • Sans pouvoirs" else "Battre $bossName (1er)",
                        star2MaxPos = if (pureBoss) 3 else 2,
                        mustFinishFirst = false,
                        noPowerUps = pureBoss,
                        mode = mode,
                        totalRacers = racersForEvent3
                    )
                )
            }
        }
    }

    val paintPalette: List<String> = listOf(
        "#C81E1E", "#1D4ED8", "#0F7A4A", "#D95D00",
        "#CA8A04", "#6D28D9", "#9D174D", "#0E7490",
        "#1E293B", "#475569", "#047857", "#B45309"
    )

    val rimPalette: List<String> = listOf(
        "#E5EEFF", "#182032", "#00E5FF", "#FF1E8A", "#FF9E00", "#D4AF37"
    )

    val underglowPalette: List<String> = listOf(
        "#FF1E8A", "#00E5FF", "#9C4DFF", "#00E676", "#FF9E00", "#FF3358"
    )

    /** 50 free artistic racing tattoos / vinyl decals available in the Garage for every car. */
    val liveryNames: List<String> = listOf(
        "Pure", "Dragon Feu", "Flamme Tribale", "Requin Tigre", "Kanji 07",
        "Crâne Cyber", "Foudre GT", "Carpe Koï", "Vague Sakura", "Crocs Vipère",
        "Ailes Phénix", "Damier Drift", "Griffe Loup", "Apex #01", "Blitz #99",
        "Scorpion Or", "Katana", "Cobra Noir", "Tigre Blanc", "Dragon Néon",
        "Éclair Cyan", "Panthère", "Faucon", "Kraken", "Tornade",
        "Comète", "Flamme Bleue", "Samouraï", "Valkyrie", "Cerbère",
        "Dragon Or", "Flamme Néon", "Requin Cyber", "Kanji Ryu", "Crâne Feu",
        "Foudre Violet", "Koï Doré", "Sakura Nuit", "Vipère Toxique", "Phénix Azur",
        "Damier Pro", "Griffe Sang", "Apex #77", "Blitz #24", "Scorpion Néon",
        "Lame Ombre", "Cobra Or", "Tigre Feu", "Ailes Cyber", "Légende X"
    )

    fun carById(id: String): CarSpec = cars.firstOrNull { it.id == id } ?: cars.first()

    fun trackById(id: TrackId): TrackDef = tracks.firstOrNull { it.id == id } ?: tracks.first()

    /** Returns fixed [speed, accel, handling, armor, nitro] directly from the vehicle model (no upgrades). */
    fun effectiveStats(spec: CarSpec, @Suppress("UNUSED_PARAMETER") owned: OwnedCar? = null): FloatArray =
        floatArrayOf(spec.baseSpeed, spec.baseAccel, spec.baseHandling, spec.baseArmor, spec.baseNitro)

    fun topSpeedKmh(stats: FloatArray): Int = (155f + stats[0] * 2.15f).toInt()
    fun zeroToHundredSec(stats: FloatArray): String {
        val s = (7.2f - stats[1] * 0.048f).coerceIn(1.9f, 6.8f)
        return String.format("%.1fs", s)
    }

    fun carClass(spec: CarSpec): CarClass {
        val avg = (spec.baseSpeed + spec.baseAccel + spec.baseHandling) / 3f
        return when {
            avg >= 86f -> CarClass.S
            avg >= 72f -> CarClass.A
            avg >= 58f -> CarClass.B
            avg >= 46f -> CarClass.C
            else -> CarClass.D
        }
    }

    fun perfRating(spec: CarSpec): Int =
        ((spec.baseSpeed + spec.baseAccel + spec.baseHandling + spec.baseArmor + spec.baseNitro) / 5.0 * 9.8).toInt().coerceIn(220, 999)

    fun upgradeCost(currentLevel: Int): Int = 0

    fun levelFromXp(xp: Long): Long = (1L + (xp / 900L)).coerceIn(1L, 100L)

    fun powerUpUpgradeCost(type: PowerUpType, currentLevel: Int): Int = type.upgradeCostFrom(currentLevel)

    fun powerUpScaleFactor(type: PowerUpType, level: Int): Float =
        (type.capacityAtLevel(level) / type.baseCapacity.coerceAtLeast(1f)).coerceIn(1.0f, 1.45f)

    fun powerUpName(type: PowerUpType, langCode: String): String {
        val extra = PowerUpTranslations.name(type, langCode)
        if (extra.isNotEmpty()) return extra
        return when (langCode.lowercase()) {
        "en" -> when (type) {
            PowerUpType.REPAIR_KIT -> "Repair Kit"
            PowerUpType.ARC_VOLT -> "Arc Volt"
            PowerUpType.MAGMA_TRAP -> "Magma Trap"
            PowerUpType.AEGIS_SHIELD -> "Aegis Shield"
            PowerUpType.HYPER_SURGE -> "Hyper Surge"
            PowerUpType.PLASMA_LANCE -> "Plasma Lance"
            PowerUpType.SHOCK_MINE -> "EMP Mine"
            PowerUpType.VORTEX_SLAM -> "Vortex Slam"
            PowerUpType.CRYO_PULSE -> "Cryo Pulse"
            PowerUpType.RAIL_STRIKE -> "Rail Cannon"
            PowerUpType.GRAVITY_WELL -> "Gravity Well"
            PowerUpType.PHASE_SHIFT -> "Phase Shift"
            PowerUpType.CRYO_LOCK -> "Cryo Lock 3s"
            PowerUpType.POWER_CUT -> "Power Cut 5s"
            PowerUpType.VOLT_STORM -> "Volt Storm"
        }
        "es" -> when (type) {
            PowerUpType.REPAIR_KIT -> "Kit Reparación"
            PowerUpType.ARC_VOLT -> "Arco Eléctrico"
            PowerUpType.MAGMA_TRAP -> "Trampa Magma"
            PowerUpType.AEGIS_SHIELD -> "Escudo Aegis"
            PowerUpType.HYPER_SURGE -> "Hiper Impulso"
            PowerUpType.PLASMA_LANCE -> "Lanza Plasma"
            PowerUpType.SHOCK_MINE -> "Mina PEM"
            PowerUpType.VORTEX_SLAM -> "Onda Vórtice"
            PowerUpType.CRYO_PULSE -> "Pulso Crio"
            PowerUpType.RAIL_STRIKE -> "Cañón Rail"
            PowerUpType.GRAVITY_WELL -> "Pozo Gravedad"
            PowerUpType.PHASE_SHIFT -> "Fase Fantasma"
            PowerUpType.CRYO_LOCK -> "Hielo Total 3s"
            PowerUpType.POWER_CUT -> "Corte Eléc. 5s"
            PowerUpType.VOLT_STORM -> "Tormenta Volt"
        }
        else -> when (type) {
            PowerUpType.REPAIR_KIT -> "Kit Réparation"
            PowerUpType.ARC_VOLT -> "Arc Électrique"
            PowerUpType.MAGMA_TRAP -> "Piège Magma"
            PowerUpType.AEGIS_SHIELD -> "Bouclier Aegis"
            PowerUpType.HYPER_SURGE -> "Hyper Nitro"
            PowerUpType.PLASMA_LANCE -> "Lance Plasma"
            PowerUpType.SHOCK_MINE -> "Mine IEM"
            PowerUpType.VORTEX_SLAM -> "Onde Vortex"
            PowerUpType.CRYO_PULSE -> "Onde Cryo"
            PowerUpType.RAIL_STRIKE -> "Canon Rail"
            PowerUpType.GRAVITY_WELL -> "Puits Gravité"
            PowerUpType.PHASE_SHIFT -> "Phase Fantôme"
            PowerUpType.CRYO_LOCK -> "Gel Total 3s"
            PowerUpType.POWER_CUT -> "Panne Élec. 5s"
            PowerUpType.VOLT_STORM -> "Orage Volt"
        }
    }
    }

    fun powerUpDescription(type: PowerUpType, langCode: String): String {
        val extra = PowerUpTranslations.description(type, langCode)
        if (extra.isNotEmpty()) return extra
        return when (langCode.lowercase()) {
        "en" -> when (type) {
            PowerUpType.REPAIR_KIT -> "Restores chassis integrity & clears burns."
            PowerUpType.ARC_VOLT -> "Zaps & slows an aligned rival."
            PowerUpType.MAGMA_TRAP -> "Drops a burning fire trap behind you."
            PowerUpType.AEGIS_SHIELD -> "Blocks incoming hits & weapons."
            PowerUpType.HYPER_SURGE -> "Extreme speed boost with ramming aura."
            PowerUpType.PLASMA_LANCE -> "Homing high-damage plasma missile."
            PowerUpType.SHOCK_MINE -> "EMP mine that stuns & slows pursuers."
            PowerUpType.VORTEX_SLAM -> "Shockwave blasting all nearby rivals."
            PowerUpType.CRYO_PULSE -> "Chills rival speed & steering control."
            PowerUpType.RAIL_STRIKE -> "Instant long-range piercing beam."
            PowerUpType.GRAVITY_WELL -> "Drags & heavily slows nearby cars (4s)."
            PowerUpType.PHASE_SHIFT -> "Ghost invulnerability + surge boost."
            PowerUpType.CRYO_LOCK -> "Freezes target completely for 3.0s!"
            PowerUpType.POWER_CUT -> "Cuts rival power: erratic skidding 5.0s!"
            PowerUpType.VOLT_STORM -> "Chain lightning hits 3 rivals & drains nitro."
        }
        "es" -> when (type) {
            PowerUpType.REPAIR_KIT -> "Restaura integridad y apaga el fuego."
            PowerUpType.ARC_VOLT -> "Electrocuta y frena a un rival alineado."
            PowerUpType.MAGMA_TRAP -> "Deja una trampa de fuego detrás de ti."
            PowerUpType.AEGIS_SHIELD -> "Bloquea golpes y armas entrantes."
            PowerUpType.HYPER_SURGE -> "Impulso extremo con aura de impacto."
            PowerUpType.PLASMA_LANCE -> "Misil de plasma guiado de alto daño."
            PowerUpType.SHOCK_MINE -> "Mina PEM que aturde a perseguidores."
            PowerUpType.VORTEX_SLAM -> "Onda expansiva que golpea rivales cercanos."
            PowerUpType.CRYO_PULSE -> "Enfría y frena el control del rival."
            PowerUpType.RAIL_STRIKE -> "Rayo perforador de largo alcance."
            PowerUpType.GRAVITY_WELL -> "Arrastra y frena autos cercanos (4s)."
            PowerUpType.PHASE_SHIFT -> "Fase fantasma invulnerable + turbo."
            PowerUpType.CRYO_LOCK -> "¡Congela al rival totalmente 3.0s!"
            PowerUpType.POWER_CUT -> "¡Corte eléctrico: derrape loco 5.0s!"
            PowerUpType.VOLT_STORM -> "Rayos en cadena a 3 rivales sin nitro."
        }
        else -> when (type) {
            PowerUpType.REPAIR_KIT -> "Répare la carrosserie et éteint le feu."
            PowerUpType.ARC_VOLT -> "Électrocute et ralentit un rival aligné."
            PowerUpType.MAGMA_TRAP -> "Pose un piège de feu brûlant derrière."
            PowerUpType.AEGIS_SHIELD -> "Bloque les impacts et attaques reçues."
            PowerUpType.HYPER_SURGE -> "Boost extrême avec aura d'éperonnage."
            PowerUpType.PLASMA_LANCE -> "Missile plasma guidé à gros dégâts."
            PowerUpType.SHOCK_MINE -> "Mine IEM paralysant les poursuivants."
            PowerUpType.VORTEX_SLAM -> "Onde de choc repoussant les rivaux."
            PowerUpType.CRYO_PULSE -> "Ralentit fortement un rival visé."
            PowerUpType.RAIL_STRIKE -> "Tir perforant instantané longue portée."
            PowerUpType.GRAVITY_WELL -> "Ralentit lourdement autour de vous (4s)."
            PowerUpType.PHASE_SHIFT -> "Fantôme invulnérable + boost rapide."
            PowerUpType.CRYO_LOCK -> "Gèle complètement l'ennemi pendant 3s !"
            PowerUpType.POWER_CUT -> "Coupe l'élec. : dérapage fou 5s !"
            PowerUpType.VOLT_STORM -> "Foudre sur 3 rivaux + nitro vidée."
        }
    }
    }
}
