package com.example.data

object GameCatalog {
    val cars: List<CarSpec> = listOf(
        CarSpec(
            id = "apex_gtr",
            name = "APEX GT-R",
            category = "Rue",
            bodyStyle = BodyStyle.COUPE_GT,
            unlockCost = 0,
            unlockFans = 0,
            baseSpeed = 68f,
            baseAccel = 72f,
            baseHandling = 74f,
            baseArmor = 70f,
            baseNitro = 70f,
            defaultPaint = "#00E5FF",
            defaultRim = "#E5EEFF",
            defaultUnderglow = "#FF1E8A"
        ),
        CarSpec(
            id = "drift_s15",
            name = "RONIN S15",
            category = "Drift",
            bodyStyle = BodyStyle.DRIFT_COUPE,
            unlockCost = 2500,
            unlockFans = 250,
            baseSpeed = 72f,
            baseAccel = 79f,
            baseHandling = 88f,
            baseArmor = 62f,
            baseNitro = 78f,
            defaultPaint = "#FF3358",
            defaultRim = "#F4F7FF",
            defaultUnderglow = "#FF9E00"
        ),
        CarSpec(
            id = "rally_evo",
            name = "STRADA EVO",
            category = "Rallye",
            bodyStyle = BodyStyle.RALLY_HATCH,
            unlockCost = 3800,
            unlockFans = 450,
            baseSpeed = 73f,
            baseAccel = 84f,
            baseHandling = 85f,
            baseArmor = 80f,
            baseNitro = 75f,
            defaultPaint = "#3B82F6",
            defaultRim = "#FACC15",
            defaultUnderglow = "#00E5FF"
        ),
        CarSpec(
            id = "vortex_sv",
            name = "VORTEX SV",
            category = "Sport",
            bodyStyle = BodyStyle.HYPER_WEDGE,
            unlockCost = 4500,
            unlockFans = 600,
            baseSpeed = 78f,
            baseAccel = 79f,
            baseHandling = 80f,
            baseArmor = 64f,
            baseNitro = 82f,
            defaultPaint = "#FF1E8A",
            defaultRim = "#182032",
            defaultUnderglow = "#00E5FF"
        ),
        CarSpec(
            id = "atlas_suv",
            name = "TITAN 4X4",
            category = "Blindé",
            bodyStyle = BodyStyle.ARMORED_SUV,
            unlockCost = 6200,
            unlockFans = 1000,
            baseSpeed = 71f,
            baseAccel = 76f,
            baseHandling = 66f,
            baseArmor = 98f,
            baseNitro = 72f,
            defaultPaint = "#1E293B",
            defaultRim = "#FF9E00",
            defaultUnderglow = "#00E676"
        ),
        CarSpec(
            id = "fury_x1",
            name = "FURY X1",
            category = "Combat",
            bodyStyle = BodyStyle.MUSCLE_BEAST,
            unlockCost = 7000,
            unlockFans = 1400,
            baseSpeed = 77f,
            baseAccel = 85f,
            baseHandling = 70f,
            baseArmor = 91f,
            baseNitro = 84f,
            defaultPaint = "#FF9E00",
            defaultRim = "#F5F7FA",
            defaultUnderglow = "#FF3358"
        ),
        CarSpec(
            id = "spectre_r8",
            name = "SPECTRE R8",
            category = "Super",
            bodyStyle = BodyStyle.CYBER_GT,
            unlockCost = 11000,
            unlockFans = 2600,
            baseSpeed = 85f,
            baseAccel = 85f,
            baseHandling = 87f,
            baseArmor = 75f,
            baseNitro = 88f,
            defaultPaint = "#9C4DFF",
            defaultRim = "#00E5FF",
            defaultUnderglow = "#9C4DFF"
        ),
        CarSpec(
            id = "valkyrie_z",
            name = "VALKYRIE Z",
            category = "Hyper",
            bodyStyle = BodyStyle.PROTO_X,
            unlockCost = 16500,
            unlockFans = 4200,
            baseSpeed = 92f,
            baseAccel = 91f,
            baseHandling = 90f,
            baseArmor = 79f,
            baseNitro = 92f,
            defaultPaint = "#00E676",
            defaultRim = "#141B2D",
            defaultUnderglow = "#00E676"
        ),
        CarSpec(
            id = "formula_x",
            name = "APEX F1-X",
            category = "Formule",
            bodyStyle = BodyStyle.FORMULA_OPEN,
            unlockCost = 20500,
            unlockFans = 5400,
            baseSpeed = 97f,
            baseAccel = 96f,
            baseHandling = 98f,
            baseArmor = 68f,
            baseNitro = 95f,
            defaultPaint = "#FACC15",
            defaultRim = "#182032",
            defaultUnderglow = "#00E5FF"
        ),
        CarSpec(
            id = "phantom_rs",
            name = "PHANTOM RS",
            category = "Élite",
            bodyStyle = BodyStyle.TRACK_MONSTER,
            unlockCost = 24000,
            unlockFans = 6500,
            baseSpeed = 98f,
            baseAccel = 96f,
            baseHandling = 95f,
            baseArmor = 89f,
            baseNitro = 98f,
            defaultPaint = "#F4F7FF",
            defaultRim = "#FF1E8A",
            defaultUnderglow = "#00E5FF"
        )
    )

    val tracks: List<TrackDef> = listOf(
        TrackDef(TrackId.NEON_BAY, difficulty = 1, defaultLaps = 2, trackLengthM = 2800, ambientTheme = 0),
        TrackDef(TrackId.METRO_TUNNEL, difficulty = 1, defaultLaps = 2, trackLengthM = 2950, ambientTheme = 4),
        TrackDef(TrackId.SKY_BRIDGE, difficulty = 2, defaultLaps = 2, trackLengthM = 3200, ambientTheme = 5),
        TrackDef(TrackId.CANYON_RUN, difficulty = 2, defaultLaps = 2, trackLengthM = 3100, ambientTheme = 1),
        TrackDef(TrackId.SOLAR_DESERT, difficulty = 2, defaultLaps = 2, trackLengthM = 3300, ambientTheme = 6),
        TrackDef(TrackId.MIDNIGHT_DOCKS, difficulty = 3, defaultLaps = 3, trackLengthM = 3350, ambientTheme = 2),
        TrackDef(TrackId.STORM_COAST, difficulty = 3, defaultLaps = 3, trackLengthM = 3450, ambientTheme = 7),
        TrackDef(TrackId.REDLINE_GORGE, difficulty = 4, defaultLaps = 3, trackLengthM = 3600, ambientTheme = 3)
    )

    val careerEvents: List<CareerEventDef> = listOf(
        // Chapter 1: Rue Néon & Métro
        CareerEventDef("ev_neon_1", 1, "Rue Néon", "Éveil Nocturne", TrackId.NEON_BAY, EventType.RACE, 2, 0, 1200, 450, 220, 95),
        CareerEventDef("ev_neon_2", 1, "Rue Néon", "Galerie Souterraine", TrackId.METRO_TUNNEL, EventType.DESTRUCTION, 2, 250, 1600, 580, 270, 98),
        CareerEventDef("ev_neon_3", 1, "Rue Néon", "Duel : K. Mercer", TrackId.SKY_BRIDGE, EventType.BOSS, 2, 600, 2400, 850, 400, 92),
        // Chapter 2: Canyon & Désert
        CareerEventDef("ev_canyon_1", 2, "Canyon Crépuscule", "Virage Solaire", TrackId.CANYON_RUN, EventType.RACE, 2, 900, 2100, 780, 350, 108),
        CareerEventDef("ev_canyon_2", 2, "Canyon Crépuscule", "Mirage Doré", TrackId.SOLAR_DESERT, EventType.TIME_ATTACK, 2, 1300, 2600, 950, 420, 100),
        CareerEventDef("ev_canyon_3", 2, "Canyon Crépuscule", "Duel : V. Vega", TrackId.CANYON_RUN, EventType.BOSS, 3, 1800, 3600, 1250, 540, 145),
        // Chapter 3: Docks & Orage
        CareerEventDef("ev_docks_1", 3, "Docks Minuit", "Chicane du Port", TrackId.MIDNIGHT_DOCKS, EventType.RACE, 3, 2400, 3400, 1200, 520, 155),
        CareerEventDef("ev_docks_2", 3, "Docks Minuit", "Tempête Côtière", TrackId.STORM_COAST, EventType.DESTRUCTION, 3, 3000, 4100, 1500, 650, 160),
        CareerEventDef("ev_docks_3", 3, "Docks Minuit", "Duel : R. Kage", TrackId.STORM_COAST, EventType.BOSS, 3, 3800, 5400, 1900, 800, 148),
        // Chapter 4: Ligne Rouge
        CareerEventDef("ev_redline_1", 4, "Ligne Rouge", "Sommets Électriques", TrackId.REDLINE_GORGE, EventType.RACE, 3, 4600, 5000, 1800, 760, 162),
        CareerEventDef("ev_redline_2", 4, "Ligne Rouge", "Viaduc Infini", TrackId.SKY_BRIDGE, EventType.TIME_ATTACK, 3, 5500, 6200, 2250, 940, 150),
        CareerEventDef("ev_redline_3", 4, "Ligne Rouge", "Finale : Apex King", TrackId.REDLINE_GORGE, EventType.BOSS, 3, 6500, 9800, 3600, 1450, 146)
    )

    val paintPalette: List<String> = listOf(
        "#00E5FF", "#FF1E8A", "#FF9E00", "#9C4DFF",
        "#00E676", "#FF3358", "#F4F7FF", "#1E293B",
        "#3B82F6", "#FACC15"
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

    fun upgradeCost(currentLevel: Int): Int = when (currentLevel) {
        1 -> 900
        2 -> 1800
        3 -> 3200
        4 -> 5200
        else -> 0
    }

    /** Returns [speed, accel, handling, armor, nitro] */
    fun effectiveStats(spec: CarSpec, owned: OwnedCar): FloatArray {
        val speed = (spec.baseSpeed + (owned.engineLevel - 1) * 4.5f + (owned.turboLevel - 1) * 2.0f).coerceAtMost(118f)
        val accel = (spec.baseAccel + (owned.turboLevel - 1) * 5.0f + (owned.engineLevel - 1) * 1.8f).coerceAtMost(118f)
        val handling = (spec.baseHandling + (owned.handlingLevel - 1) * 5.5f).coerceAtMost(118f)
        val armor = (spec.baseArmor + (owned.armorLevel - 1) * 6.0f).coerceAtMost(120f)
        val nitro = (spec.baseNitro + (owned.turboLevel - 1) * 4.5f).coerceAtMost(118f)
        return floatArrayOf(speed, accel, handling, armor, nitro)
    }

    fun topSpeedKmh(stats: FloatArray): Int = (195f + stats[0] * 1.85f).toInt()
    fun zeroToHundredSec(stats: FloatArray): String {
        val s = (4.8f - stats[1] * 0.025f).coerceIn(1.7f, 4.5f)
        return String.format("%.1fs", s)
    }

    fun levelFromXp(xp: Long): Long = (1L + (xp / 650L)).coerceIn(1L, 100L)
}
