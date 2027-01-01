package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TimeOfDayWeather(val label: String, val isRain: Boolean) {
    AUTO("Automatique", false),
    DAY("Jour ensoleillé", false),
    DAWN("Aube dorée", false),
    DUSK("Crépuscule", false),
    NIGHT("Nuit urbaine", false),
    RAIN("Pluie", true),
    STORM("Orage intense", true)
}

enum class TrackId(
    val label: String,
    val subtitle: String,
    val timeLabel: String,
    val featureTags: List<String>,
    val hasTunnel: Boolean,
    val hasBridge: Boolean,
    val hasRain: Boolean,
    val quickRaceFree: Boolean = false
) {
    NEON_BAY("Baie Côtière", "Autoroute urbaine ensoleillée et palmiers", "Soleil", listOf("Tours", "Viaduc", "5 Accès"), true, true, false, quickRaceFree = true),
    CANYON_RUN("Canyon Rouge", "Mesas de grès sculptées et épingles", "Soleil", listOf("Mesas", "Tunnel", "5 Accès"), true, false, false, quickRaceFree = true),
    REDLINE_GORGE("Col Alpin", "Route enneigée, sapins blancs et flocons", "Neige", listOf("Neige", "EXIT", "5 Accès"), true, true, false, quickRaceFree = true),
    SOLAR_DESERT("Autoroute Dorée", "Coucher de soleil, cactus et mesas", "Crépuscule", listOf("Désert", "Pont", "5 Accès"), false, true, false, quickRaceFree = false),
    MIDNIGHT_DOCKS("Pont Crépuscule", "Arche métallique à câbles sous les étoiles", "Nuit claire", listOf("Arche", "Port", "5 Accès"), false, true, false, quickRaceFree = false),
    METRO_TUNNEL("Tunnel Métro", "Galeries souterraines illuminées néon", "Souterrain", listOf("Tunnels", "Double voie", "5 Accès"), true, false, false, quickRaceFree = false),
    SKY_BRIDGE("Pont Suspendu", "Viaduc océanique géant au lever du jour", "Aube", listOf("Océan", "Viaduc", "5 Accès"), false, true, false, quickRaceFree = false),
    STORM_COAST("Côte Orageuse", "Corniche marine sous la pluie et les éclairs", "Orage", listOf("Pluie", "Phare", "5 Accès"), true, true, true, quickRaceFree = false),
    SAKURA_PASS("Col Sakura", "Cerisiers en fleurs et portiques torii à l'aube", "Aube", listOf("Sakura", "Torii", "5 Accès"), true, true, false, quickRaceFree = false),
    EMERALD_JUNGLE("Viaduc Émeraude", "Gorge tropicale, ruines et arches moussues", "Tropical", listOf("Jungle", "Viaduc", "5 Accès"), true, true, false, quickRaceFree = false),
    HIGHWAY_SIERRA("Sierra Ensoleillée", "Autoroute de montagne, crêtes rocheuses et virages larges", "Soleil", listOf("Montagnes", "Panneaux", "5 Accès"), true, true, false, quickRaceFree = false),
    ALPINE_SNOW("Sommet Blanc", "Route de montagne enneigée, sapins et chalets alpins", "Neige", listOf("Neige", "Forêt", "5 Accès"), true, true, false, quickRaceFree = false),
    REDWOOD_FOREST("Forêt des Séquoias", "Grandes courbes boisées parmi des sapins géants", "Clairière", listOf("Forêt", "Chalets", "5 Accès"), true, true, false, quickRaceFree = false),
    CONTAINER_PORT("Zone Conteneurs", "Terminaux industriels, conteneurs et hangars logistiques", "Port", listOf("Conteneurs", "Hangars", "5 Accès"), true, true, false, quickRaceFree = false),
    SUNSET_SUBURBS("Quartier Soleil", "Avenues résidentielles, villas, jardins et pont métro", "Jour", listOf("Maisons", "Quartiers", "5 Accès"), true, true, false, quickRaceFree = false),
    CORAL_BEACH("Plage Corail", "Route côtière vers plage de sable doré, eau turquoise et couloirs de sortie", "Soleil", listOf("Plage", "Eau", "5 Accès"), true, true, false, quickRaceFree = true);

    companion object {
        fun fromRaw(raw: String): TrackId = entries.firstOrNull { it.name == raw } ?: NEON_BAY
    }
}

enum class PowerUpTier {
    BASE,
    LEGENDARY
}

enum class PowerUpType(
    val label: String,
    val shortLabel: String,
    val hexColor: Long,
    val maxCharges: Int,
    val canFireRear: Boolean,
    val tier: PowerUpTier,
    val unlockCost: Int,
    val baseCapacity: Float,
    val stepGain: Float,
    val upgradeBaseCost: Int,
    val maxLevel: Int = 5
) {
    // 5 BASE powers (free on track, max lvl 5 capacity <= 59f — strictly below every lvl 1 Legendary >= 64f!)
    REPAIR_KIT("Réparation", "REP", 0xFF00E676, 1, false, PowerUpTier.BASE, 0, 40f, 4f, 600),
    ARC_VOLT("Arc Électrique", "ARC", 0xFF00E5FF, 2, true, PowerUpTier.BASE, 0, 41f, 4f, 600),
    MAGMA_TRAP("Piège Feu", "FEU", 0xFFFF6D00, 1, true, PowerUpTier.BASE, 0, 42f, 4f, 650),
    AEGIS_SHIELD("Bouclier Élec", "BCL", 0xFF38BDF8, 1, false, PowerUpTier.BASE, 0, 43f, 4f, 650),
    HYPER_SURGE("Surcharge", "SRG", 0xFFFFEA00, 1, false, PowerUpTier.BASE, 0, 44f, 3.5f, 700),

    // 5 existing powers promoted to LEGENDARY (15,000 - 19,500 CR = ~15+ well-won races)
    PLASMA_LANCE("Plasma", "PLS", 0xFFFF2D55, 1, true, PowerUpTier.LEGENDARY, 15000, 64f, 6f, 1600),
    SHOCK_MINE("Mine IEM", "IEM", 0xFFE879F9, 1, true, PowerUpTier.LEGENDARY, 16000, 65f, 6f, 1650),
    VORTEX_SLAM("Onde de Choc", "OND", 0xFFB366FF, 1, false, PowerUpTier.LEGENDARY, 16500, 66f, 6.5f, 1750),
    CRYO_PULSE("Impulsion Cryo", "CRY", 0xFF67E8F9, 1, true, PowerUpTier.LEGENDARY, 17500, 68f, 6.5f, 1850),
    RAIL_STRIKE("Tir Rail", "RAL", 0xFFFFAB00, 2, false, PowerUpTier.LEGENDARY, 19500, 72f, 7f, 2100),

    // 5 NEW LEGENDARY powers requested (18,500 - 25,000 CR)
    GRAVITY_WELL("Ancre Gravité", "GRV", 0xFF818CF8, 1, true, PowerUpTier.LEGENDARY, 18500, 70f, 6.5f, 2000),
    PHASE_SHIFT("Spectre Phase", "PHS", 0xFF2DD4BF, 1, false, PowerUpTier.LEGENDARY, 21000, 74f, 6.5f, 2200),
    CRYO_LOCK("Gel Cryo 3s", "GEL", 0xFF38BDF8, 1, true, PowerUpTier.LEGENDARY, 22000, 76f, 6f, 2400),
    POWER_CUT("Coupure Élec 5s", "ELC", 0xFFF43F5E, 1, true, PowerUpTier.LEGENDARY, 24000, 78f, 5.5f, 2500),
    VOLT_STORM("Tempête Volt", "VLT", 0xFFFACC15, 1, false, PowerUpTier.LEGENDARY, 25000, 80f, 5f, 2600);

    val isBase: Boolean get() = tier == PowerUpTier.BASE
    val isLegendary: Boolean get() = tier == PowerUpTier.LEGENDARY

    fun capacityAtLevel(level: Int): Float {
        val lvl = level.coerceIn(1, maxLevel)
        return baseCapacity + (lvl - 1) * stepGain
    }

    fun upgradeCostFrom(currentLevel: Int): Int {
        if (currentLevel >= maxLevel) return 0
        return upgradeBaseCost * currentLevel.coerceIn(1, maxLevel - 1)
    }

    companion object {
        val basePowers: List<PowerUpType> by lazy { entries.filter { it.isBase } }
        val legendaryPowers: List<PowerUpType> by lazy { entries.filter { it.isLegendary } }
        val defaultUnlockedIds: List<String> by lazy { basePowers.map { it.name } }
    }
}

enum class EventType(val label: String) {
    RACE("Course"),
    DESTRUCTION("Destruction"),
    TIME_ATTACK("Chrono"),
    BOSS("Duel Boss")
}

enum class CarClass(val shortLabel: String, val label: String, val hexColor: Long) {
    D("D", "Classe D", 0xFF94A3B8),
    C("C", "Classe C", 0xFF22C55E),
    B("B", "Classe B", 0xFF38BDF8),
    A("A", "Classe A", 0xFFF59E0B),
    S("S", "Classe S", 0xFFFF2D55)
}

enum class CareerMode(
    val idPrefix: String,
    val label: String,
    val subtitle: String,
    val accentHex: Long
) {
    HISTOIRE("ev", "Histoire", "Campagne complète • 50 secteurs", 0xFF00E5FF),
    SPRINT_PUR("sp", "Sprint Pur", "Sans pouvoirs • Top 3 qualifié", 0xFFFF4D6D),
    ELIMINATION("el", "Destruction", "K.O. & combats intensifs", 0xFFB366FF),
    GRILLE_30("g30", "Grille 30J", "30 pilotes simultanés", 0xFFFFB020),
    LEGENDES("lg", "Légendes", "Défis ultimes • 3 tours", 0xFF00E676)
}

enum class ControlMode(val label: String) {
    TOUCH("Boutons G/D"),
    JOYSTICK("Joystick"),
    TILT("Inclinaison")
}

enum class BodyStyle {
    COUPE_GT,
    HYPER_WEDGE,
    MUSCLE_BEAST,
    PROTO_X,
    CYBER_GT,
    TRACK_MONSTER,
    DRIFT_COUPE,
    RALLY_HATCH,
    ARMORED_SUV,
    FORMULA_OPEN
}

data class CarSpec(
    val id: String,
    val name: String,
    val category: String,
    val bodyStyle: BodyStyle,
    val unlockCost: Int,
    val unlockFans: Int,
    val baseSpeed: Float,      // 0..100
    val baseAccel: Float,      // 0..100
    val baseHandling: Float,   // 0..100
    val baseArmor: Float,      // 0..100
    val baseNitro: Float,      // 0..100
    val defaultPaint: String,
    val defaultRim: String,
    val defaultUnderglow: String
)

data class TrackDef(
    val id: TrackId,
    val difficulty: Int,       // 1..4
    val defaultLaps: Int,
    val trackLengthM: Int,
    val ambientTheme: Int      // 0=night harbor, 1=dusk canyon, 2=midnight docks, 3=alpine sunset, 4=metro, 5=sky bridge, 6=solar day, 7=storm coast
)

data class CareerEventDef(
    val id: String,
    val chapter: Int,          // 1..50 (Secteur)
    val tierName: String,
    val chapterName: String,
    val title: String,
    val trackId: TrackId,
    val type: EventType,
    val laps: Int,
    val requiredFans: Int,
    val rewardCredits: Int,
    val rewardFans: Int,
    val rewardXp: Int,
    val targetTimeSec: Int,
    val star1Label: String = "Terminer la course",
    val star2Label: String = "Finir sur le podium (Top 3)",
    val star3Label: String = "Remporter la 1re place",
    val star2MaxPos: Int = 3,
    val star3Takedowns: Int = 0,
    val star3DriftScore: Int = 0,
    val mustFinishFirst: Boolean = false,
    val noPowerUps: Boolean = false,
    val mode: CareerMode = CareerMode.HISTOIRE,
    val totalRacers: Int = 10,
    val isElimination: Boolean = false
) {
    fun evaluateStarFlags(outcome: RaceOutcome): Triple<Boolean, Boolean, Boolean> {
        if (outcome.forfeitedOffline) return Triple(false, false, false)
        if (noPowerUps) {
            // New no-power rule: only Top 3 qualify (1st = 1★, 2nd = 2★, 3rd = 3★)
            return when (outcome.position) {
                1 -> Triple(true, false, false)
                2 -> Triple(true, true, false)
                3 -> Triple(true, true, true)
                else -> Triple(false, false, false)
            }
        }
        val s1 = true
        val s2 = when (type) {
            EventType.TIME_ATTACK -> (outcome.raceTimeMs / 1000L) <= targetTimeSec.toLong() || outcome.position <= star2MaxPos
            else -> outcome.position <= star2MaxPos
        }
        val s3 = when {
            star3Takedowns > 0 -> outcome.position <= 2 && outcome.takedowns >= star3Takedowns
            star3DriftScore > 0 -> outcome.position <= 2 && outcome.driftScore >= star3DriftScore
            type == EventType.TIME_ATTACK -> outcome.position == 1 && (outcome.raceTimeMs / 1000L) <= targetTimeSec.toLong()
            else -> outcome.position == 1
        }
        return Triple(s1, s2, s3)
    }

    fun evaluateStars(outcome: RaceOutcome): Long {
        val (s1, s2, s3) = evaluateStarFlags(outcome)
        var total = 0L
        if (s1) total++
        if (s2) total++
        if (s3) total++
        return total
    }
}

@Keep
@IgnoreExtraProperties
data class NexusAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nexusId: String = "",
    val displayName: String = "Pilote Nexus",
    val email: String = "",
    val createdFromGame: String = "apex_blitz",
    val linkedGames: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nexusId: String = "",
    val gamePlayerId: String = "",
    val displayName: String = "Pilote",
    val credits: Long = 250L,
    val fans: Long = 0L,
    val xp: Long = 0L,
    val level: Long = 1L,
    val wins: Long = 0L,
    val racesPlayed: Long = 0L,
    val selectedCarId: String = "apex_gtr",
    val unlockedPowerUps: List<String> = PowerUpType.defaultUnlockedIds,
    val powerUpLevels: Map<String, Long> = emptyMap(),
    @ServerTimestamp val lastRewardAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isPowerUpUnlocked(type: PowerUpType): Boolean =
        type.isBase || unlockedPowerUps.contains(type.name)

    fun powerUpLevel(type: PowerUpType): Int =
        (powerUpLevels[type.name] ?: 1L).toInt().coerceIn(1, type.maxLevel)

    fun unlockedPowerUpTypes(): List<PowerUpType> =
        PowerUpType.entries.filter { isPowerUpUnlocked(it) }
}

@Keep
@IgnoreExtraProperties
data class AdSlot(
    @DocumentId val id: String = "",
    val slotId: String = "",
    val placement: String = "roadside", // roadside | overhead_center | stadium_edge
    val trackScope: String = "ALL", // ALL or TrackId.name
    val slotIndex: Long = 0L,
    val active: Boolean = false,
    val isPermanentOwnApp: Boolean = false,
    val sponsorName: String = "",
    val sponsorId: String = "",
    val imageUrl: String = "",
    val videoUrl: String = "",
    val expiresAtEpochMs: Long? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasRemoteVideo(): Boolean = videoUrl.trim().startsWith("https://", ignoreCase = true)
    fun hasRemoteImage(): Boolean = imageUrl.trim().startsWith("https://", ignoreCase = true)

    fun isCurrentlyActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!active) return false
        if (isPermanentOwnApp) return true
        if (expiresAtEpochMs != null && expiresAtEpochMs <= nowMs) return false
        return hasRemoteImage() || hasRemoteVideo()
    }
}

@Keep
@IgnoreExtraProperties
data class OwnedCar(
    @DocumentId val id: String = "",
    val userId: String = "",
    val carModelId: String = "apex_gtr",
    val paintHex: String = "#00E5FF",
    val rimHex: String = "#E5EEFF",
    val underglowHex: String = "#FF1E8A",
    val liveryIndex: Long = 0L,
    val engineLevel: Long = 1L,
    val turboLevel: Long = 1L,
    val armorLevel: Long = 1L,
    val handlingLevel: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CareerResult(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val bestPosition: Long = 6L,
    val bestTimeMs: Long = 0L,
    val stars: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlineRoom(
    @DocumentId val id: String = "",
    val roomName: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val trackId: String = TrackId.NEON_BAY.name,
    val laps: Long = 2L,
    val maxPlayers: Long = 4L,
    val status: String = "waiting",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val startedAt: Timestamp? = null,
    val winnerUid: String? = null,
    val winnerName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlineRacer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val displayName: String = "Pilote",
    val carModelId: String = "apex_gtr",
    val paintHex: String = "#00E5FF",
    val rimHex: String = "#E5EEFF",
    val underglowHex: String = "#FF1E8A",
    val progress: Double = 0.0,
    val lap: Long = 1L,
    val lateralOffset: Double = 0.0,
    val speedKmh: Double = 0.0,
    val heading: Double = 0.0,
    val shieldActive: Boolean = false,
    val finished: Boolean = false,
    val finishTimeMs: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Pilote",
    val fans: Long = 0L,
    val wins: Long = 0L,
    val level: Long = 1L,
    val carName: String = "APEX GT-R",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendCode(
    @DocumentId val id: String = "",
    val code: String = "",
    val ownerUid: String = "",
    val ownerName: String = "Pilote",
    val gamePlayerId: String = "",
    val carName: String = "APEX GT-R",
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val friendUid: String = "",
    val friendName: String = "Pilote",
    val friendCode: String = "",
    val friendCarName: String = "APEX GT-R",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendInvite(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val roomName: String = "",
    val fromUid: String = "",
    val fromName: String = "Pilote",
    val toUid: String = "",
    val trackId: String = TrackId.NEON_BAY.name,
    val laps: Long = 2L,
    val status: String = "pending", // pending, accepted, declined
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomEmote(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "Pilote",
    val roomId: String = "",
    val stickerId: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GlobalAnnouncement(
    @DocumentId val id: String = "",
    val title: String = "Apex Blitz",
    val body: String = "",
    val active: Boolean = true,
    val version: Long = 1L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RaceStandingEntry(
    val position: Int,
    val name: String,
    val carName: String,
    val isPlayer: Boolean,
    val timeMs: Long,
    val gapMs: Long,
    val finished: Boolean = true
)

data class MatchmakingSeat(
    val id: String,
    val displayName: String,
    val carModelId: String,
    val carName: String,
    val paintHex: String,
    val isReal: Boolean
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class RaceConfig(
    val trackId: TrackId,
    val laps: Int,
    val carSpec: CarSpec,
    val ownedCar: OwnedCar,
    val eventDef: CareerEventDef? = null,
    val onlineRoomId: String? = null,
    val isOnlineHost: Boolean = false,
    val onlineMemberUids: List<String> = emptyList(),
    val playerName: String = "Pilote",
    val isFriendlyRace: Boolean = false,
    val totalRacersCount: Int = 10,
    val weatherOverride: TimeOfDayWeather = TimeOfDayWeather.AUTO,
    val preAssignedRivals: List<MatchmakingSeat> = emptyList(),
    val requiresInternet: Boolean = false,
    val raceSessionId: Long = 0L,
    val unlockedPowerUps: Set<PowerUpType> = PowerUpType.basePowers.toSet(),
    val powerUpLevels: Map<PowerUpType, Int> = emptyMap(),
    val isElimination: Boolean = false,
    val isTutorial: Boolean = false
)

data class RaceOutcome(
    val position: Int,
    val totalRacers: Int,
    val raceTimeMs: Long,
    val fansEarned: Int,
    val creditsEarned: Int,
    val xpEarned: Int,
    val takedowns: Int,
    val driftScore: Int,
    val config: RaceConfig,
    val standings: List<RaceStandingEntry> = emptyList(),
    val forfeitedOffline: Boolean = false
)
