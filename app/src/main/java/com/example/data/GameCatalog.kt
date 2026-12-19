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
            defaultPaint = "#00E5FF",
            defaultRim = "#E5EEFF",
            defaultUnderglow = "#FF1E8A"
        ),
        CarSpec(
            id = "vortex_sv",
            name = "VORTEX SV",
            category = "Sport",
            bodyStyle = BodyStyle.HYPER_WEDGE,
            unlockCost = 4500,
            unlockFans = 600,
            baseSpeed = 76f,
            baseAccel = 78f,
            baseHandling = 78f,
            baseArmor = 64f,
            defaultPaint = "#FF1E8A",
            defaultRim = "#182032",
            defaultUnderglow = "#00E5FF"
        ),
        CarSpec(
            id = "fury_x1",
            name = "FURY X1",
            category = "Combat",
            bodyStyle = BodyStyle.MUSCLE_BEAST,
            unlockCost = 7000,
            unlockFans = 1400,
            baseSpeed = 74f,
            baseAccel = 82f,
            baseHandling = 68f,
            baseArmor = 90f,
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
            baseSpeed = 84f,
            baseAccel = 84f,
            baseHandling = 86f,
            baseArmor = 74f,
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
            baseSpeed = 91f,
            baseAccel = 90f,
            baseHandling = 89f,
            baseArmor = 78f,
            defaultPaint = "#00E676",
            defaultRim = "#141B2D",
            defaultUnderglow = "#00E676"
        ),
        CarSpec(
            id = "phantom_rs",
            name = "PHANTOM RS",
            category = "Élite",
            bodyStyle = BodyStyle.TRACK_MONSTER,
            unlockCost = 24000,
            unlockFans = 6500,
            baseSpeed = 96f,
            baseAccel = 95f,
            baseHandling = 94f,
            baseArmor = 88f,
            defaultPaint = "#F4F7FF",
            defaultRim = "#FF1E8A",
            defaultUnderglow = "#00E5FF"
        )
    )

    val tracks: List<TrackDef> = listOf(
        TrackDef(TrackId.NEON_BAY, difficulty = 1, defaultLaps = 2, trackLengthM = 2800, ambientTheme = 0),
        TrackDef(TrackId.CANYON_RUN, difficulty = 2, defaultLaps = 2, trackLengthM = 3100, ambientTheme = 1),
        TrackDef(TrackId.MIDNIGHT_DOCKS, difficulty = 3, defaultLaps = 3, trackLengthM = 3350, ambientTheme = 2),
        TrackDef(TrackId.REDLINE_GORGE, difficulty = 4, defaultLaps = 3, trackLengthM = 3600, ambientTheme = 3)
    )

    val careerEvents: List<CareerEventDef> = listOf(
        // Chapter 1: Rue Néon
        CareerEventDef("ev_neon_1", 1, "Rue Néon", "Éveil Nocturne", TrackId.NEON_BAY, EventType.RACE, 2, 0, 1200, 450, 220, 95),
        CareerEventDef("ev_neon_2", 1, "Rue Néon", "Tempête de Plasma", TrackId.NEON_BAY, EventType.DESTRUCTION, 2, 250, 1500, 550, 260, 98),
        CareerEventDef("ev_neon_3", 1, "Rue Néon", "Duel : K. Mercer", TrackId.NEON_BAY, EventType.BOSS, 2, 600, 2200, 800, 380, 90),
        // Chapter 2: Canyon Crépuscule
        CareerEventDef("ev_canyon_1", 2, "Canyon Crépuscule", "Virage Solaire", TrackId.CANYON_RUN, EventType.RACE, 2, 900, 2000, 750, 340, 108),
        CareerEventDef("ev_canyon_2", 2, "Canyon Crépuscule", "Chrono du Col", TrackId.CANYON_RUN, EventType.TIME_ATTACK, 2, 1300, 2400, 900, 400, 100),
        CareerEventDef("ev_canyon_3", 2, "Canyon Crépuscule", "Duel : V. Vega", TrackId.CANYON_RUN, EventType.BOSS, 3, 1800, 3400, 1200, 520, 145),
        // Chapter 3: Docks Minuit
        CareerEventDef("ev_docks_1", 3, "Docks Minuit", "Chicane du Port", TrackId.MIDNIGHT_DOCKS, EventType.RACE, 3, 2400, 3200, 1150, 500, 155),
        CareerEventDef("ev_docks_2", 3, "Docks Minuit", "Fureur Industrielle", TrackId.MIDNIGHT_DOCKS, EventType.DESTRUCTION, 3, 3000, 3800, 1400, 620, 160),
        CareerEventDef("ev_docks_3", 3, "Docks Minuit", "Duel : R. Kage", TrackId.MIDNIGHT_DOCKS, EventType.BOSS, 3, 3800, 5200, 1850, 780, 148),
        // Chapter 4: Ligne Rouge
        CareerEventDef("ev_redline_1", 4, "Ligne Rouge", "Sommets Électriques", TrackId.REDLINE_GORGE, EventType.RACE, 3, 4600, 4800, 1750, 740, 162),
        CareerEventDef("ev_redline_2", 4, "Ligne Rouge", "Record Absolu", TrackId.REDLINE_GORGE, EventType.TIME_ATTACK, 3, 5500, 6000, 2200, 920, 150),
        CareerEventDef("ev_redline_3", 4, "Ligne Rouge", "Finale : Apex King", TrackId.REDLINE_GORGE, EventType.BOSS, 3, 6500, 9500, 3500, 1400, 146)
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

    fun effectiveStats(spec: CarSpec, owned: OwnedCar): FloatArray {
        val speed = (spec.baseSpeed + (owned.engineLevel - 1) * 4.5f + (owned.turboLevel - 1) * 2.0f).coerceAtMost(118f)
        val accel = (spec.baseAccel + (owned.turboLevel - 1) * 5.0f + (owned.engineLevel - 1) * 1.8f).coerceAtMost(118f)
        val handling = (spec.baseHandling + (owned.handlingLevel - 1) * 5.5f).coerceAtMost(118f)
        val armor = (spec.baseArmor + (owned.armorLevel - 1) * 6.0f).coerceAtMost(120f)
        return floatArrayOf(speed, accel, handling, armor)
    }

    fun levelFromXp(xp: Long): Long = (1L + (xp / 650L)).coerceIn(1L, 100L)
}
