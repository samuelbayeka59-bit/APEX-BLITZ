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
    NEON_BAY("Baie Néon", "Autoroute côtière nocturne", "Nuit", listOf("Pont", "Tunnel"), true, true, false, quickRaceFree = true),
    CANYON_RUN("Canyon Crépuscule", "Virages en épingle au coucher du soleil", "Crépuscule", listOf("Tunnel", "Falaise"), true, false, false, quickRaceFree = true),
    SOLAR_DESERT("Autoroute Solaire", "Ligne droite désertique dorée", "Jour", listOf("Panneaux", "Marché"), false, true, false, quickRaceFree = true),
    MIDNIGHT_DOCKS("Docks Minuit", "Zone portuaire industrielle", "Minuit", listOf("Pont", "Pluie"), false, true, true, quickRaceFree = false),
    REDLINE_GORGE("Gorge Ligne Rouge", "Descente alpine haute vitesse", "Soir", listOf("Tunnel", "Pont"), true, true, false, quickRaceFree = false),
    METRO_TUNNEL("Tunnel Métro", "Galeries souterraines illuminées", "Souterrain", listOf("Grand Tunnel", "Marché"), true, false, false, quickRaceFree = false),
    SKY_BRIDGE("Pont Suspendu", "Viaduc géant au-dessus de l'océan", "Aube", listOf("Grand Pont", "Mer"), false, true, false, quickRaceFree = false),
    STORM_COAST("Côte Orageuse", "Corniche sous la pluie et l'orage", "Orage", listOf("Pluie", "Tunnel", "Pont"), true, true, true, quickRaceFree = false);

    companion object {
        fun fromRaw(raw: String): TrackId = entries.firstOrNull { it.name == raw } ?: NEON_BAY
    }
}

enum class PowerUpType(
    val label: String,
    val shortLabel: String,
    val hexColor: Long,
    val maxCharges: Int,
    val canFireRear: Boolean
) {
    NITRO("Nitro", "NTR", 0xFF00E5FF, 1, false),
    SHUNT("Missile", "MSL", 0xFFFF1E8A, 1, true),
    BOLT("Éclair", "BLT", 0xFFB366FF, 3, true),
    BARGE("Onde", "OND", 0xFFFF9E00, 1, false),
    MINE("Mine", "MIN", 0xFFFF3358, 1, true),
    SHIELD("Bouclier", "SHD", 0xFF7CE8FF, 1, false),
    REPAIR("Réparation", "REP", 0xFF00E676, 1, false),
    SHOCK("Orage EMP", "EMP", 0xFFFFEA00, 1, false)
}

enum class EventType(val label: String) {
    RACE("Course"),
    DESTRUCTION("Destruction"),
    TIME_ATTACK("Chrono"),
    BOSS("Duel Boss")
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
    val chapter: Int,          // 1..4
    val chapterName: String,
    val title: String,
    val trackId: TrackId,
    val type: EventType,
    val laps: Int,
    val requiredFans: Int,
    val rewardCredits: Int,
    val rewardFans: Int,
    val rewardXp: Int,
    val targetTimeSec: Int
)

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
    val credits: Long = 3500L,
    val fans: Long = 0L,
    val xp: Long = 0L,
    val level: Long = 1L,
    val wins: Long = 0L,
    val racesPlayed: Long = 0L,
    val selectedCarId: String = "apex_gtr",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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

data class RaceStandingEntry(
    val position: Int,
    val name: String,
    val carName: String,
    val isPlayer: Boolean,
    val timeMs: Long,
    val gapMs: Long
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
    val requiresInternet: Boolean = false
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
