package com.example.data

object GameCatalog {
    // 50 distinct vehicles with fixed real performance (no performance upgrades — buy better cars!).
    // The original 10 car IDs are preserved untouched for Firestore save compatibility.
    val cars: List<CarSpec> = listOf(
        // === TIER 1: DÉBUTANT (authentic dark metallic motorsport colors!) ===
        CarSpec("apex_gtr", "KARTOS S1", "Débutant", BodyStyle.RALLY_HATCH, 0, 0, 38f, 34f, 46f, 42f, 35f, "#14264A", "#7A8698", "#00E5FF"),
        CarSpec("canyon_civic", "VORTEX COMPACT", "Débutant", BodyStyle.RALLY_HATCH, 4500, 0, 42f, 38f, 49f, 44f, 38f, "#2B323D", "#151A22", "#3B82F6"),
        CarSpec("metro_polo", "NOVA CITY 1.6", "Débutant", BodyStyle.RALLY_HATCH, 6200, 0, 44f, 41f, 51f, 46f, 40f, "#6E2A14", "#151A22", "#FF9E00"),
        CarSpec("strada_coupe", "STRADA 200", "Débutant", BodyStyle.COUPE_GT, 8500, 0, 47f, 43f, 52f, 48f, 42f, "#0D3B2A", "#687382", "#00E676"),
        CarSpec("drift_s15", "KAIRO S15", "Rue", BodyStyle.DRIFT_COUPE, 11500, 0, 50f, 48f, 56f, 48f, 47f, "#4A1538", "#7A8698", "#FF1E8A"),
        CarSpec("rally_evo", "TORQUE EVO IX", "Rue", BodyStyle.RALLY_HATCH, 14000, 0, 52f, 54f, 60f, 58f, 50f, "#16336B", "#9E7E1E", "#00E5FF"),
        CarSpec("breeze_miata", "SOLARIS MX", "Rue", BodyStyle.DRIFT_COUPE, 16500, 0, 54f, 52f, 64f, 44f, 49f, "#6B111A", "#687382", "#FF3358"),
        CarSpec("bravo_gt", "MONZA GT-S", "Rue", BodyStyle.COUPE_GT, 19500, 0, 57f, 53f, 58f, 52f, 52f, "#5C4710", "#182032", "#FF9E00"),
        CarSpec("kodiak_4x4", "KODIAK TRAIL", "Tout-Terrain", BodyStyle.ARMORED_SUV, 23000, 0, 55f, 51f, 54f, 74f, 50f, "#1F262E", "#5A6573", "#00E676"),
        CarSpec("tokyo_rx", "SHINOBI RX", "Rue", BodyStyle.DRIFT_COUPE, 26500, 0, 59f, 57f, 65f, 49f, 55f, "#34184E", "#7A8698", "#9C4DFF"),

        // === TIER 2: SPORT ===
        CarSpec("vortex_sv", "VORTEX SV", "Sport", BodyStyle.HYPER_WEDGE, 31000, 0, 62f, 59f, 64f, 54f, 58f, "#4D1234", "#151A22", "#00E5FF"),
        CarSpec("atlas_suv", "ATLAS V8 TITAN", "SUV Blindé", BodyStyle.ARMORED_SUV, 36000, 0, 60f, 58f, 57f, 84f, 56f, "#1C232B", "#8C5418", "#00E676"),
        CarSpec("muscle_gt500", "RONIN GT500", "Muscle", BodyStyle.MUSCLE_BEAST, 41000, 0, 65f, 64f, 56f, 68f, 61f, "#731118", "#182032", "#FF9E00"),
        CarSpec("coupe_m4", "VALK M4 COMP", "Sport", BodyStyle.COUPE_GT, 46000, 0, 66f, 65f, 67f, 59f, 62f, "#122E4D", "#687382", "#00E5FF"),
        CarSpec("nismo_z", "FUJIN Z-PRO", "Sport", BodyStyle.COUPE_GT, 52000, 0, 68f, 66f, 69f, 58f, 64f, "#2F3540", "#7E1118", "#FF3358"),
        CarSpec("charger_srt", "HAVOC HEMI", "Muscle", BodyStyle.MUSCLE_BEAST, 58000, 0, 70f, 68f, 55f, 75f, 65f, "#11161F", "#9E7E1E", "#FF9E00"),
        CarSpec("rally_wrx", "TEMPEST STI", "Rallye", BodyStyle.RALLY_HATCH, 64000, 0, 67f, 70f, 73f, 65f, 66f, "#132B5C", "#A88820", "#00E5FF"),
        CarSpec("alpha_giulia", "CORSA V6", "Sport", BodyStyle.COUPE_GT, 71000, 0, 71f, 69f, 72f, 60f, 67f, "#641016", "#687382", "#FF3358"),
        CarSpec("suprema_a90", "SHOGUN A90", "Sport", BodyStyle.DRIFT_COUPE, 78000, 0, 73f, 71f, 74f, 60f, 70f, "#6E3A0F", "#182032", "#FF9E00"),
        CarSpec("defender_x", "IRONCLAD G63", "SUV Blindé", BodyStyle.ARMORED_SUV, 85000, 0, 69f, 67f, 62f, 90f, 68f, "#121820", "#8A6D22", "#00E5FF"),

        // === TIER 3: SUPER SPORT ===
        CarSpec("spectre_r8", "SPECTRE R8", "Muscle", BodyStyle.MUSCLE_BEAST, 94000, 0, 76f, 74f, 68f, 78f, 72f, "#5C2A10", "#182032", "#FF3358"),
        CarSpec("viper_acr", "VIPER VENOM", "Super", BodyStyle.COUPE_GT, 104000, 0, 78f, 76f, 75f, 66f, 74f, "#0C3823", "#7A8698", "#00E676"),
        CarSpec("porsche_gt3", "KRONOS GT3", "Super", BodyStyle.TRACK_MONSTER, 115000, 0, 79f, 78f, 82f, 65f, 76f, "#353C47", "#151A22", "#00E5FF"),
        CarSpec("amg_gtr", "VALHALLA GTR", "Super", BodyStyle.COUPE_GT, 126000, 0, 80f, 79f, 77f, 71f, 77f, "#0B3B2B", "#151A22", "#00E676"),
        CarSpec("huracan_evo", "TORMENTA EVO", "Super", BodyStyle.HYPER_WEDGE, 138000, 0, 82f, 81f, 80f, 67f, 79f, "#6E5210", "#151A22", "#FF9E00"),
        CarSpec("f8_tributo", "SCUDERIA F8", "Super", BodyStyle.HYPER_WEDGE, 150000, 0, 83f, 82f, 83f, 64f, 80f, "#7E1118", "#687382", "#FF3358"),
        CarSpec("mc_720s", "AERO 720X", "Super", BodyStyle.HYPER_WEDGE, 162000, 0, 84f, 83f, 84f, 63f, 82f, "#7C3214", "#151A22", "#00E5FF"),
        CarSpec("nsx_type_s", "AKIRA NSX", "Super", BodyStyle.CYBER_GT, 174000, 0, 82f, 85f, 83f, 68f, 83f, "#142952", "#687382", "#00E5FF"),
        CarSpec("ford_gt_lm", "LEMANS GT", "Track", BodyStyle.PROTO_X, 186000, 0, 85f, 83f, 85f, 66f, 84f, "#12244A", "#7A8698", "#FF1E8A"),
        CarSpec("corvette_z06", "STINGRAY Z06", "Super", BodyStyle.MUSCLE_BEAST, 198000, 0, 84f, 84f, 79f, 74f, 82f, "#232830", "#7E1118", "#FF3358"),

        // === TIER 4: HYPERCAR ===
        CarSpec("fury_x1", "FURY X1", "Hyper", BodyStyle.PROTO_X, 212000, 0, 87f, 86f, 86f, 72f, 85f, "#3B184B", "#00E5FF", "#9C4DFF"),
        CarSpec("urus_perf", "BEHEMOTH RS", "Hyper SUV", BodyStyle.ARMORED_SUV, 226000, 0, 83f, 85f, 74f, 94f, 84f, "#1E242B", "#8C6D1E", "#FF9E00"),
        CarSpec("svj_road", "TEMPESTA SVJ", "Hyper", BodyStyle.HYPER_WEDGE, 240000, 0, 88f, 87f, 85f, 70f, 87f, "#0F3D29", "#151A22", "#00E676"),
        CarSpec("sf90_strad", "INFERNO SF90", "Hyper", BodyStyle.HYPER_WEDGE, 255000, 0, 89f, 89f, 86f, 69f, 88f, "#6E0F15", "#8A6D22", "#FF9E00"),
        CarSpec("p1_gtr", "ECLIPSE P1", "Hyper", BodyStyle.TRACK_MONSTER, 270000, 0, 90f, 88f, 89f, 68f, 89f, "#732C12", "#151A22", "#00E5FF"),
        CarSpec("laferrari_ap", "MONARCH AP", "Hyper", BodyStyle.PROTO_X, 285000, 0, 90f, 90f, 88f, 68f, 90f, "#5C0D12", "#151A22", "#FF3358"),
        CarSpec("porsche_918", "HYBRID 918X", "Hyper", BodyStyle.CYBER_GT, 300000, 0, 89f, 92f, 89f, 72f, 90f, "#434C59", "#00E676", "#00E5FF"),
        CarSpec("huayra_bc", "ZEPHYR BC", "Hyper", BodyStyle.PROTO_X, 315000, 0, 91f, 89f, 90f, 70f, 91f, "#18334D", "#8A6D22", "#00E5FF"),
        CarSpec("agera_rs", "VALHALLA RS", "Hyper", BodyStyle.HYPER_WEDGE, 330000, 0, 93f, 91f, 88f, 71f, 92f, "#282F38", "#FF1E8A", "#00E5FF"),
        CarSpec("chiron_ss", "TITAN 1600", "Hyper", BodyStyle.CYBER_GT, 345000, 0, 95f, 92f, 86f, 82f, 92f, "#101E3F", "#38BDF8", "#00E5FF"),

        // === TIER 5: ÉLITE & FORMULE ===
        CarSpec("valkyrie_z", "VALKYRIE Z", "Cyber", BodyStyle.CYBER_GT, 360000, 0, 93f, 94f, 91f, 76f, 93f, "#0D3B2A", "#151A22", "#00E676"),
        CarSpec("jesko_abs", "FENRIR 500", "Élite", BodyStyle.HYPER_WEDGE, 378000, 0, 97f, 93f, 91f, 72f, 95f, "#2B323D", "#8C3A14", "#FF9E00"),
        CarSpec("bolide_x", "METEOR R", "Track", BodyStyle.TRACK_MONSTER, 395000, 0, 96f, 95f, 94f, 74f, 95f, "#0E2845", "#151A22", "#00E5FF"),
        CarSpec("aston_valk", "VALK PRO AMR", "Track", BodyStyle.PROTO_X, 412000, 0, 95f, 95f, 96f, 70f, 94f, "#0B3622", "#9E7E1E", "#00E676"),
        CarSpec("lotus_evija", "VOLT EVIJA", "Cyber", BodyStyle.CYBER_GT, 428000, 0, 96f, 98f, 92f, 73f, 96f, "#192029", "#7A8698", "#00E5FF"),
        CarSpec("rimac_nev", "ION NEVERA", "Cyber", BodyStyle.CYBER_GT, 444000, 0, 97f, 99f, 91f, 78f, 96f, "#102C4A", "#687382", "#00E5FF"),
        CarSpec("senna_gtr", "LEGEND GTR", "Track", BodyStyle.TRACK_MONSTER, 456000, 0, 95f, 96f, 98f, 72f, 95f, "#6E1016", "#687382", "#FF1E8A"),
        CarSpec("f1_silver", "SILVER ARROW F1", "Formule", BodyStyle.FORMULA_OPEN, 468000, 0, 98f, 98f, 99f, 64f, 97f, "#434C59", "#00E5FF", "#00E5FF"),
        CarSpec("formula_x", "APEX F1-X", "Formule", BodyStyle.FORMULA_OPEN, 475000, 0, 99f, 98f, 100f, 66f, 98f, "#151A22", "#8A6D22", "#00E5FF"),
        CarSpec("phantom_rs", "PHANTOM RS", "Élite", BodyStyle.TRACK_MONSTER, 480000, 0, 100f, 99f, 98f, 88f, 100f, "#11161F", "#FF1E8A", "#00E5FF")
    )

    val tracks: List<TrackDef> = listOf(
        TrackDef(TrackId.NEON_BAY, difficulty = 1, defaultLaps = 2, trackLengthM = 11200, ambientTheme = 0),
        TrackDef(TrackId.CANYON_RUN, difficulty = 2, defaultLaps = 2, trackLengthM = 11800, ambientTheme = 1),
        TrackDef(TrackId.SOLAR_DESERT, difficulty = 2, defaultLaps = 2, trackLengthM = 12400, ambientTheme = 6),
        TrackDef(TrackId.METRO_TUNNEL, difficulty = 2, defaultLaps = 2, trackLengthM = 11600, ambientTheme = 4),
        TrackDef(TrackId.SKY_BRIDGE, difficulty = 2, defaultLaps = 2, trackLengthM = 13200, ambientTheme = 5),
        TrackDef(TrackId.MIDNIGHT_DOCKS, difficulty = 3, defaultLaps = 2, trackLengthM = 12600, ambientTheme = 2),
        TrackDef(TrackId.STORM_COAST, difficulty = 3, defaultLaps = 2, trackLengthM = 13600, ambientTheme = 7),
        TrackDef(TrackId.REDLINE_GORGE, difficulty = 4, defaultLaps = 3, trackLengthM = 14200, ambientTheme = 3)
    )

    // Much tighter economy — players earn steadily and must race many events to buy upper-tier cars!
    val careerEvents: List<CareerEventDef> = listOf(
        CareerEventDef("ev_neon_1", 1, "Rue Néon", "Éveil Nocturne", TrackId.NEON_BAY, EventType.RACE, 2, 0, 160, 80, 120, 360),
        CareerEventDef("ev_neon_2", 1, "Rue Néon", "Galerie Souterraine", TrackId.METRO_TUNNEL, EventType.DESTRUCTION, 2, 120, 210, 110, 150, 380),
        CareerEventDef("ev_neon_3", 1, "Rue Néon", "Duel : K. Mercer", TrackId.SKY_BRIDGE, EventType.BOSS, 2, 260, 300, 160, 210, 390),
        CareerEventDef("ev_canyon_1", 2, "Canyon Crépuscule", "Virage Solaire", TrackId.CANYON_RUN, EventType.RACE, 2, 420, 260, 140, 180, 370),
        CareerEventDef("ev_canyon_2", 2, "Canyon Crépuscule", "Mirage Doré", TrackId.SOLAR_DESERT, EventType.TIME_ATTACK, 2, 600, 320, 180, 220, 360),
        CareerEventDef("ev_canyon_3", 2, "Canyon Crépuscule", "Duel : V. Vega", TrackId.CANYON_RUN, EventType.BOSS, 2, 820, 420, 240, 290, 385),
        CareerEventDef("ev_docks_1", 3, "Docks Minuit", "Chicane du Port", TrackId.MIDNIGHT_DOCKS, EventType.RACE, 2, 1080, 380, 210, 260, 395),
        CareerEventDef("ev_docks_2", 3, "Docks Minuit", "Tempête Côtière", TrackId.STORM_COAST, EventType.DESTRUCTION, 2, 1380, 460, 260, 310, 410),
        CareerEventDef("ev_docks_3", 3, "Docks Minuit", "Duel : R. Kage", TrackId.STORM_COAST, EventType.BOSS, 2, 1700, 560, 320, 360, 420),
        CareerEventDef("ev_redline_1", 4, "Ligne Rouge", "Sommets Électriques", TrackId.REDLINE_GORGE, EventType.RACE, 2, 2100, 520, 300, 350, 425),
        CareerEventDef("ev_redline_2", 4, "Ligne Rouge", "Viaduc Infini", TrackId.SKY_BRIDGE, EventType.TIME_ATTACK, 2, 2600, 620, 380, 420, 410),
        CareerEventDef("ev_redline_3", 4, "Ligne Rouge", "Finale : Apex King", TrackId.REDLINE_GORGE, EventType.BOSS, 3, 3200, 950, 600, 600, 590)
    )

    val paintPalette: List<String> = listOf(
        "#11161F", "#14264A", "#7E1118", "#0D3B2A",
        "#2B323D", "#3B184B", "#7C3214", "#16336B",
        "#1E242B", "#5C4710", "#4A1538", "#5A6573"
    )

    val rimPalette: List<String> = listOf(
        "#E5EEFF", "#182032", "#00E5FF", "#FF1E8A", "#FF9E00", "#D4AF37"
    )

    val underglowPalette: List<String> = listOf(
        "#FF1E8A", "#00E5FF", "#9C4DFF", "#00E676", "#FF9E00", "#FF3358"
    )

    val liveryNames: List<String> = listOf("Pure", "Bande", "Double", "Apex")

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

    fun upgradeCost(currentLevel: Int): Int = 0

    fun levelFromXp(xp: Long): Long = (1L + (xp / 900L)).coerceIn(1L, 100L)
}
