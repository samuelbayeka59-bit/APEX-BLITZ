package com.example.game

import com.example.data.BodyStyle
import com.example.data.EventType
import com.example.data.GameCatalog
import com.example.data.OnlineRacer
import com.example.data.PowerUpType
import com.example.data.RaceConfig
import com.example.data.RaceOutcome
import com.example.data.RaceStandingEntry
import com.example.data.RacerNameGenerator
import com.example.data.TimeOfDayWeather
import com.example.data.TrackId
import com.example.util.HapticKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

enum class AiPersonality {
    PRUDENT,
    AGRESSIF,
    RAPIDE,
    TECHNIQUE,
    EQUILIBRE
}

data class PowerUpSlot(
    val type: PowerUpType,
    val charges: Int
)

class RacerEntity(
    val id: String,
    val name: String,
    val isPlayer: Boolean,
    val isRemoteOnline: Boolean,
    val isBot: Boolean,
    val carModelId: String,
    val paintHex: String,
    val rimHex: String,
    val underglowHex: String,
    val liveryIndex: Int,
    var maxSpeedMs: Float,
    var accelRate: Float,
    var gripFactor: Float,
    var maxIntegrity: Float,
    var nitroBoostBonus: Float = 1.0f
) {
    // True world-space vehicle state (ZERO rail-snapping or auto-steering!)
    var worldX: Float = 0f
    var worldZ: Float = 0f
    var velX: Float = 0f
    var velZ: Float = 0f
    var headingRad: Float = 0f
    var steerAngleRad: Float = 0f
    var lastTrackS: Float = 0f
    var activeBranchId: Int = -1 // -1 = main circuit, >0 = active BranchRoute.id
    var branchS: Float = 0f
    var prevMainLatSign: Float = 1f
    var worldY: Float = 0f
    var worldPitchRad: Float = 0f
    var worldBankRad: Float = 0f

    var totalDistance: Float = 0f
    var lateral: Float = 0f // -1 (LEFT) .. +1 (RIGHT)
    var speedMs: Float = 0f
    var steeringInput: Float = 0f
    var driftSlip: Float = 0f
    var integrity: Float = maxIntegrity
    var lap: Int = 1
    var finished: Boolean = false
    var eliminated: Boolean = false
    var finishTimeMs: Long = 0L

    // Damage & wreck state
    var hitFlash: Float = 0f
    var wreckTimer: Float = 0f
    var damageWobble: Float = 0f
    var lastHitCooldown: Float = 0f
    var damageDeform: Float = 0f
    var leftDoorDetached: Boolean = false
    var rightDoorDetached: Boolean = false
    var leftDoorDetachedAtMs: Long = 0L
    var rightDoorDetachedAtMs: Long = 0L

    // Power-up status
    var nitroTimer: Float = 0f
    var shieldTimer: Float = 0f
    var stunTimer: Float = 0f
    var slowTimer: Float = 0f
    var burnTimer: Float = 0f
    var freezeTimer: Float = 0f      // CRYO_LOCK: 3.0s complete freeze (zero speed/steer)
    var powerCutTimer: Float = 0f    // POWER_CUT: 5.0s electrical blackout (erratic skidding/sway)
    var gravityTimer: Float = 0f     // GRAVITY_WELL: heavy drag slowing rival for 4.0s
    var phaseTimer: Float = 0f       // PHASE_SHIFT: ghost invulnerability + speed surge
    var bargeFlash: Float = 0f
    var slipstreamActive: Boolean = false
    var brakingNow: Boolean = false
    var wheelSpinRad: Float = 0f
    var wreckSpinSeed: Float = 1f

    // Dynamic chassis suspension & vehicle class handling
    var bodyStyle: BodyStyle = BodyStyle.COUPE_GT
    var prevSpeedMs: Float = 0f
    var suspPitchDeg: Float = 0f
    var suspRollDeg: Float = 0f
    var massFactor: Float = 1.0f

    // Stunt / broken-bridge jump physics & landing squash animation
    var airborne: Boolean = false
    var airVelY: Float = 0f
    var airOffsetY: Float = 0f
    var airPitchDeg: Float = 0f
    var landingBounce: Float = 0f
    var activeJumpGapEndS: Float = -1f

    // Remote interpolation targets
    var remoteTargetDist: Float = 0f
    var remoteTargetLateral: Float = 0f
    var remoteTargetSpeed: Float = 0f

    // AI parameters (ZERO cheating: AI starts with empty slots and must pick up pods on track!)
    var aiTargetLane: Float = 0f
    var aiLaneTimer: Float = 1.5f
    var aiSkill: Float = 1f
    var aiPersonality: AiPersonality = AiPersonality.EQUILIBRE
    var aiAttackCooldown: Float = 12f + Random.nextFloat() * 7f
    var aiNitroCooldown: Float = 2.5f + Random.nextFloat() * 3.0f
    var aiWantsBranchId: Int = -1
    var aiMistakeTimer: Float = 0f
    var aiMistakeSeverity: Float = 0f
    var aiMistakeCooldown: Float = 9f + Random.nextFloat() * 9f
    val aiSlots = ArrayList<PowerUpSlot>()
}

class ProjectileEntity(
    val ownerId: String,
    val type: PowerUpType,
    var totalDist: Float,
    var lateral: Float,
    var dirSign: Float,
    var speedMs: Float,
    var life: Float,
    var targetId: String? = null,
    var hasRetargeted: Boolean = false,
    var activeBranchId: Int = -1
)

class MineEntity(
    val ownerId: String,
    val type: PowerUpType,
    val totalDist: Float,
    val lateral: Float,
    var life: Float
)

class ArcBeamEntity(
    val x1: Float, val y1: Float, val z1: Float,
    val x2: Float, val y2: Float, val z2: Float,
    val r: Float, val g: Float, val b: Float,
    var life: Float,
    val maxLife: Float
)

class ParticleEntity(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var r: Float, var g: Float, var b: Float,
    var size: Float,
    var life: Float,
    var maxLife: Float,
    var gravity: Float = 14f,
    var kind: Int = 0, // 0 = thick billowing smoke, 1 = fiery flame/glow, 2 = bright spark streak
    var alpha: Float = 0.35f,
    var growRate: Float = 0f
)

data class TargetReticleHud(
    val screenX: Float,
    val screenY: Float,
    val distanceM: Int,
    val label: String
)

data class NameTagHud(
    val screenX: Float,
    val screenY: Float,
    val name: String,
    val isPlayer: Boolean,
    val isRemote: Boolean,
    val weaponShort: String? = null,
    val weaponColorHex: Long = 0xFF00E5FF,
    val weaponColors: List<Long> = emptyList()
)

data class RaceHudSnapshot(
    val countdownValue: Int = 3,
    val speedKmh: Int = 0,
    val position: Int = 1,
    val totalRacers: Int = 10,
    val lap: Int = 1,
    val totalLaps: Int = 2,
    val progressPct: Int = 0,
    val integrityRatio: Float = 1f,
    val nitroActive: Boolean = false,
    val shieldActive: Boolean = false,
    val frozenActive: Boolean = false,
    val powerCutActive: Boolean = false,
    val phaseActive: Boolean = false,
    val driftActive: Boolean = false,
    val slipstreamActive: Boolean = false,
    val inTunnel: Boolean = false,
    val onBridge: Boolean = false,
    val isWrecked: Boolean = false,
    val slots: List<PowerUpSlot> = emptyList(),
    val activeSlotIndex: Int = 0,
    val fanPopup: String? = null,
    val fanScore: Int = 0,
    val driftScore: Int = 0,
    val takedowns: Int = 0,
    val elapsedMs: Long = 0L,
    val bestLapMs: Long = 0L,
    val lastLapMs: Long = 0L,
    val isWetTrack: Boolean = false,
    val isDesertTrack: Boolean = false,
    val overtakeActive: Boolean = false,
    val incomingThreat: Boolean = false,
    val wrongWay: Boolean = false,
    val impactFlash: Float = 0f,
    val racersMinimap: List<Triple<Float, Float, Boolean>> = emptyList(),
    val reticles: List<TargetReticleHud> = emptyList(),
    val nameTags: List<NameTagHud> = emptyList(),
    val paused: Boolean = false,
    val finished: Boolean = false,
    val finishCinematicTime: Float = 0f,
    val isElimination: Boolean = false,
    val eliminationCountdownSec: Int = 10,
    val activeRacersCount: Int = 10,
    val eliminatedName: String? = null,
    val playerEliminated: Boolean = false,
    val botStickerSeq: Long = 0L,
    val botStickerSender: String? = null,
    val botStickerId: Int = 0,
    val outcome: RaceOutcome? = null
)

class RaceEngine(
    val config: RaceConfig,
    private val track: TrackGeometry,
    private val audio: AudioEngine,
    private val playerUid: String
) {
    private val stateLock = Any()
    private val pendingHaptics = ArrayDeque<HapticKind>()

    val racers = ArrayList<RacerEntity>()
    val projectiles = ArrayList<ProjectileEntity>()
    val mines = ArrayList<MineEntity>()
    val arcBeams = ArrayList<ArcBeamEntity>()
    val particles = ArrayList<ParticleEntity>()
    val spawnCooldowns = HashMap<Int, Float>()
    val activeSpawns: List<PowerUpSpawn> = if (config.isElimination) track.eliminationPowerUpSpawns else track.powerUpSpawns
    val destroyedProps = HashSet<Int>()

    private fun emitHaptic(kind: HapticKind) {
        synchronized(pendingHaptics) {
            if (pendingHaptics.size < 24) pendingHaptics.addLast(kind)
        }
    }

    fun consumeHaptics(): List<HapticKind> {
        synchronized(pendingHaptics) {
            if (pendingHaptics.isEmpty()) return emptyList()
            val out = pendingHaptics.toList()
            pendingHaptics.clear()
            return out
        }
    }

    fun racersSnapshot(): List<RacerEntity> = synchronized(stateLock) { racers.toList() }
    fun projectilesSnapshot(): List<ProjectileEntity> = synchronized(stateLock) { projectiles.toList() }
    fun minesSnapshot(): List<MineEntity> = synchronized(stateLock) { mines.toList() }
    fun arcBeamsSnapshot(): List<ArcBeamEntity> = synchronized(stateLock) { arcBeams.toList() }
    fun particlesSnapshot(): List<ParticleEntity> = synchronized(stateLock) { particles.toList() }
    fun spawnCooldownsSnapshot(): Set<Int> = synchronized(stateLock) { spawnCooldowns.keys.toHashSet() }
    fun destroyedPropsSnapshot(): Set<Int> = synchronized(stateLock) { destroyedProps.toHashSet() }

    val player: RacerEntity
    val slots = ArrayList<PowerUpSlot>()
    var activeSlotIndex: Int = 0

    // Player inputs updated from UI thread
    @Volatile var steerLeftHeld: Boolean = false
    @Volatile var steerRightHeld: Boolean = false
    @Volatile var throttleHeld: Boolean = false
    @Volatile var brakeHeld: Boolean = false
    @Volatile var driftHeld: Boolean = false
    @Volatile var tiltSteerValue: Float = 0f
    @Volatile var joystickSteerValue: Float = 0f
    @Volatile var useTiltControls: Boolean = false
    @Volatile var useJoystickControls: Boolean = false
    @Volatile var isPaused: Boolean = false
    @Volatile var isPlayerLockedOffline: Boolean = false

    // Race clocks & juice
    var elapsedMs: Long = 0L
    private var raceClockMs: Long = 0L
    var countdownTimer: Float = 3.2f
    private var lastCountdownBeep: Int = 4
    var raceStarted: Boolean = false
    var worldTime: Float = 0f
    var finishCinematicTime: Float = 0f
    var shakeIntensity: Float = 0f
    var impactFlash: Float = 0f
    var shockwaveTimer: Float = 0f
    var shockwavePos: Vec3 = Vec3(0f, 0f, 0f)
    var shockwaveColor: FloatArray = floatArrayOf(1f, 0.62f, 0f)

    // Scoring & dynamic race telemetry
    var fanScore: Int = 0
    var driftScore: Int = 0
    var driftComboBuffer: Float = 0f
    var takedowns: Int = 0
    var fanPopupText: String? = null
    private var fanPopupTimer: Float = 0f
    private var slipstreamCharge: Float = 0f
    val isWetTrack: Boolean = if (config.weatherOverride == TimeOfDayWeather.AUTO) config.trackId.hasRain else config.weatherOverride.isRain
    val isStormTrack: Boolean = config.weatherOverride == TimeOfDayWeather.STORM
    val isDesertTrack: Boolean = !isWetTrack && (
        config.trackId == TrackId.SOLAR_DESERT ||
            config.trackId == TrackId.CANYON_RUN ||
            config.trackId == TrackId.HIGHWAY_SIERRA
        )
    private var currentLapStartMs: Long = 0L
    var bestLapMs: Long = 0L
    var lastLapMs: Long = 0L
    private var prevPlayerPos: Int = 10
    var overtakeTimer: Float = 0f
    var nearPassIntensity: Float = 0f
    private var overtakeSfxCooldown: Float = 0f

    // Elimination survival mode (10s K.O. countdown until 1 survivor remains)
    var eliminationTimer: Float = 10.0f
    private var lastEliminatedName: String? = null
    private var lastEliminatedBannerTimer: Float = 0f

    // Realistic online bot sticker activity
    private var botStickerTimer: Float = 7.5f + Random.nextFloat() * 6.5f
    private var botStickerSeq: Long = 0L
    private var botStickerSender: String? = null
    private var botStickerId: Int = 0

    @Volatile var latestReticles: List<TargetReticleHud> = emptyList()
    @Volatile var latestNameTags: List<NameTagHud> = emptyList()

    var outcome: RaceOutcome? = null
        private set

    init {
        if (config.isTutorial) {
            slots.add(PowerUpSlot(PowerUpType.HYPER_SURGE, charges = 2))
            slots.add(PowerUpSlot(PowerUpType.MAGMA_TRAP, charges = 2))
            activeSlotIndex = 0
            countdownTimer = 0.25f
        }
        val stats = GameCatalog.effectiveStats(config.carSpec, config.ownedCar)
        val nitroStat = if (stats.size > 4) stats[4] else 60f
        player = RacerEntity(
            id = playerUid,
            name = config.playerName,
            isPlayer = true,
            isRemoteOnline = false,
            isBot = false,
            carModelId = config.carSpec.id,
            paintHex = config.ownedCar.paintHex,
            rimHex = config.ownedCar.rimHex,
            underglowHex = config.ownedCar.underglowHex,
            liveryIndex = config.ownedCar.liveryIndex.toInt(),
            // Gradual realistic street-to-hypercar speed & torque (starts calm from 0 km/h)
            maxSpeedMs = 29f + (stats[0] * 0.34f),
            accelRate = 3.9f + (stats[1] * 0.048f),
            gripFactor = 2.40f + (stats[2] * 0.016f),
            maxIntegrity = 220f + stats[3] * 1.6f,
            nitroBoostBonus = 0.75f + (nitroStat / 100f) * 0.42f
        )
        player.bodyStyle = config.carSpec.bodyStyle
        player.massFactor = massForBodyStyle(config.carSpec.bodyStyle)
        player.totalDistance = 6f
        player.lateral = 0f
        placeOnTrackWorld(player)
        racers.add(player)

        // Friendly mode ("Amical"): ZERO bots! Only player + real accepted friends synced via Firestore.
        if (!config.isFriendlyRace) {
            val aiColors = listOf(
                Triple("#D91E5B", "#FFFFFF", "#00E5FF"),
                Triple("#E88200", "#182032", "#FF3358"),
                Triple("#7E3AF2", "#E5EEFF", "#9C4DFF"),
                Triple("#059669", "#182032", "#00E676"),
                Triple("#E2E8F0", "#1E293B", "#FF9E00"),
                Triple("#2563EB", "#FACC15", "#00E5FF"),
                Triple("#DC2626", "#F4F7FF", "#FF3358"),
                Triple("#CA8A04", "#182032", "#FF9E00"),
                Triple("#334155", "#00E5FF", "#00E676")
            )
            val rivalPool = GameCatalog.cars.filter { it.id != config.carSpec.id }.ifEmpty { GameCatalog.cars }

            if (config.preAssignedRivals.isNotEmpty()) {
                // World online matchmaking: clearly mixed human-like tiers (Faible, Normal, Fort)
                val skillTiers = floatArrayOf(0.76f, 0.80f, 0.84f, 0.88f, 0.91f, 0.94f, 0.97f, 1.00f, 1.02f)
                val rngOrder = kotlin.random.Random(config.raceSessionId.hashCode().toLong())
                val shuffledTiers = skillTiers.toMutableList().apply { shuffle(rngOrder) }
                val sortedCars = GameCatalog.cars.sortedBy { it.baseSpeed + it.baseAccel }
                config.preAssignedRivals.take(9).forEachIndexed { i, seat ->
                    val tierSkill = shuffledTiers[i % shuffledTiers.size]
                    val spec = if (seat.isReal) {
                        GameCatalog.carById(seat.carModelId)
                    } else {
                        // Mix real beginner cars through hypercars matching the rival's skill tier
                        val carBandIdx = (((tierSkill - 0.78f) / 0.22f) * (sortedCars.size - 1))
                            .toInt()
                            .coerceIn(0, sortedCars.lastIndex)
                        val jitter = ((i % 3) - 1)
                        sortedCars[(carBandIdx + jitter).coerceIn(0, sortedCars.lastIndex)]
                    }
                    val colTriple = aiColors[i % aiColors.size]
                    val ent = RacerEntity(
                        id = seat.id,
                        name = seat.displayName,
                        isPlayer = false,
                        isRemoteOnline = seat.isReal,
                        isBot = !seat.isReal,
                        carModelId = spec.id,
                        paintHex = seat.paintHex.ifBlank { colTriple.first },
                        rimHex = colTriple.second,
                        underglowHex = colTriple.third,
                        liveryIndex = (i * 7 + 3) % GameCatalog.liveryNames.size,
                        maxSpeedMs = 30.5f + (spec.baseSpeed * 0.34f).coerceIn(12f, 36f),
                        accelRate = 4.0f + (spec.baseAccel * 0.049f),
                        gripFactor = 2.95f,
                        maxIntegrity = 215f
                    )
                    val row = (i + 1) / 2
                    val col = when (i % 3) {
                        0 -> -0.52f
                        1 -> 0.52f
                        else -> 0.0f
                    }
                    ent.bodyStyle = spec.bodyStyle
                    ent.massFactor = massForBodyStyle(spec.bodyStyle)
                    ent.aiPersonality = when {
                        config.isElimination -> AiPersonality.AGRESSIF
                        tierSkill >= 0.94f -> AiPersonality.RAPIDE
                        tierSkill <= 0.82f -> AiPersonality.PRUDENT
                        else -> AiPersonality.entries[i % AiPersonality.entries.size]
                    }
                    ent.totalDistance = 11f + row * 8.2f
                    ent.lateral = col
                    ent.aiTargetLane = col
                    ent.aiSkill = tierSkill
                    placeOnTrackWorld(ent)
                    racers.add(ent)
                }
            } else {
                // Quick Race & Career: progressive difficulty scaling by Career Sector (1..50)!
                val aiCount = (config.totalRacersCount.coerceIn(2, 30) - 1)
                val fixedNames = RacerNameGenerator.fixedAiNames
                val careerDef = config.eventDef
                val sector = careerDef?.chapter ?: 1
                val sectorProgress = ((sector - 1) / 49f).coerceIn(0f, 1f)
                val seedBase = (config.trackId.ordinal * 7 + (careerDef?.id?.hashCode() ?: 3)) and 0x7FFFFFFF
                // Sort cars from weakest to strongest so higher sectors genuinely demand faster cars!
                val sortedCars = GameCatalog.cars.sortedBy { it.baseSpeed + it.baseAccel }
                val minTierIdx = if (careerDef != null) ((sortedCars.size - 10) * sectorProgress).toInt().coerceIn(0, (sortedCars.size - 6).coerceAtLeast(0)) else 0
                val strongRivalCount = if (careerDef != null) (3 + (sectorProgress * 9f).toInt()).coerceIn(3, aiCount) else 4
                val isBossEvent = careerDef?.type == EventType.BOSS

                for (i in 0 until aiCount) {
                    val isStrongRival = i >= (aiCount - strongRivalCount)
                    val model = if (careerDef != null) {
                        val bandStart = if (isStrongRival) (minTierIdx + 3).coerceAtMost(sortedCars.lastIndex) else minTierIdx
                        val bandSpan = (sortedCars.size - bandStart).coerceAtLeast(1)
                        sortedCars[(bandStart + ((seedBase + i * 3) % bandSpan)).coerceIn(0, sortedCars.lastIndex)]
                    } else {
                        rivalPool[(seedBase + i * 5) % rivalPool.size]
                    }

                    // True car-class parity: rivals race at their car's REAL top speed limit from the green light!
                    // Superior cars stay faster unless they make a genuine mistake or get hit by power-ups.
                    val aiMaxSpeed: Float
                    val aiAccel: Float
                    val aiSkillVal: Float
                    val aiPersonalityVal: AiPersonality
                    val modelMaxMs = 30.5f + (model.baseSpeed * 0.34f).coerceIn(10f, 36f)
                    val modelAccel = 4.0f + (model.baseAccel * 0.049f)
                    if (careerDef != null) {
                        val elimBoost = if (config.isElimination) 0.02f else 0f
                        // Progressive sector scaling (1..50) without nerfing superior classes below Class D
                        val sectorMult = 0.94f + sectorProgress * 0.08f + (if (isBossEvent && i == aiCount - 1) 0.03f else 0f) + elimBoost
                        val rankSpread = 0.95f + (i.toFloat() / aiCount.coerceAtLeast(1)) * 0.06f
                        aiMaxSpeed = (modelMaxMs * sectorMult * rankSpread).coerceIn(31f, 68f)
                        aiAccel = (modelAccel * sectorMult * rankSpread).coerceIn(4.2f, 10.6f)
                        aiSkillVal = (0.87f + sectorProgress * 0.13f + (i * 0.003f)).coerceIn(0.86f, 1.00f)
                        aiPersonalityVal = when {
                            config.isElimination -> AiPersonality.AGRESSIF
                            isBossEvent && i == aiCount - 1 -> AiPersonality.RAPIDE
                            i % 3 == 0 -> AiPersonality.RAPIDE
                            i % 3 == 1 -> AiPersonality.TECHNIQUE
                            i % 5 == 4 -> AiPersonality.AGRESSIF
                            else -> AiPersonality.EQUILIBRE
                        }
                    } else {
                        // Quick Race: each rival drives its own car's true speed limit, mixed skills
                        val skillTiers = floatArrayOf(0.86f, 0.90f, 0.94f, 0.97f, 1.00f)
                        aiMaxSpeed = modelMaxMs
                        aiAccel = modelAccel
                        aiSkillVal = skillTiers[i % skillTiers.size]
                        aiPersonalityVal = when {
                            config.isElimination -> AiPersonality.AGRESSIF
                            i % 3 == 0 -> AiPersonality.RAPIDE
                            i % 3 == 1 -> AiPersonality.TECHNIQUE
                            else -> AiPersonality.EQUILIBRE
                        }
                    }

                    val ent = RacerEntity(
                        id = "ai_$i",
                        name = fixedNames[i % fixedNames.size],
                        isPlayer = false,
                        isRemoteOnline = false,
                        isBot = true,
                        carModelId = model.id,
                        paintHex = model.defaultPaint.ifBlank { aiColors[i % aiColors.size].first },
                        rimHex = model.defaultRim,
                        underglowHex = model.defaultUnderglow,
                        liveryIndex = (seedBase + i * 7) % GameCatalog.liveryNames.size,
                        maxSpeedMs = aiMaxSpeed,
                        accelRate = aiAccel,
                        gripFactor = 2.75f + (if (careerDef != null) sectorProgress * 0.35f else 0f),
                        maxIntegrity = 215f + (if (careerDef != null) sectorProgress * 80f else 0f)
                    )
                    val row = (i + 1) / 2
                    val col = when (i % 3) {
                        0 -> -0.52f
                        1 -> 0.52f
                        else -> 0.0f
                    }
                    ent.bodyStyle = model.bodyStyle
                    ent.massFactor = massForBodyStyle(model.bodyStyle)
                    ent.aiPersonality = aiPersonalityVal
                    ent.aiAttackCooldown = if (config.isElimination) 3.5f + Random.nextFloat() * 3.0f else 12f + Random.nextFloat() * 7f
                    ent.totalDistance = 11f + row * 8.2f
                    ent.lateral = col
                    ent.aiTargetLane = col
                    ent.aiSkill = aiSkillVal
                    placeOnTrackWorld(ent)
                    racers.add(ent)
                }
            }
        }
        prevPlayerPos = racers.size
    }

    private fun massForBodyStyle(style: BodyStyle): Float = when (style) {
        BodyStyle.ARMORED_SUV -> 1.42f
        BodyStyle.MUSCLE_BEAST -> 1.18f
        BodyStyle.TRACK_MONSTER -> 1.06f
        BodyStyle.RALLY_HATCH -> 0.96f
        BodyStyle.DRIFT_COUPE -> 0.94f
        BodyStyle.HYPER_WEDGE, BodyStyle.CYBER_GT -> 0.92f
        BodyStyle.PROTO_X -> 0.86f
        BodyStyle.FORMULA_OPEN -> 0.78f
        BodyStyle.COUPE_GT -> 1.0f
    }

    private fun placeOnTrackWorld(r: RacerEntity) {
        val s = track.sampleAtDistance(r.totalDistance)
        val effHalfW = track.roadHalfWidth * cos(s.bank).coerceAtLeast(0.75f)
        val latMeters = (r.lateral * effHalfW).coerceIn(-(effHalfW - 1.45f), effHalfW - 1.45f)
        val p = s.pos + s.right * latMeters
        r.worldX = p.x
        r.worldZ = p.z
        r.worldY = computeRoadSurfaceY(s.s, latMeters)
        r.worldPitchRad = computeRoadPitch(s.s, latMeters)
        r.worldBankRad = s.bank
        r.headingRad = atan2(s.forward.x, s.forward.z)
        r.steerAngleRad = 0f
        r.velX = sin(r.headingRad) * r.speedMs
        r.velZ = cos(r.headingRad) * r.speedMs
        r.activeBranchId = -1
        r.branchS = 0f
        r.prevMainLatSign = if (r.lateral >= 0f) 1f else -1f
        r.lastTrackS = modDist(r.totalDistance)
    }

    /** Exact 3D deck height from horizontal offset latMeters (prevents sinking on steep banked turns). */
    private fun bankedHeightAt(sample: TrackSample, latMeters: Float): Float {
        val horizRight = sqrt(sample.right.x * sample.right.x + sample.right.z * sample.right.z).coerceAtLeast(0.5f)
        return sample.pos.y + sample.right.y * (latMeters / horizRight)
    }

    /** 5-point suspension height with safety cushion so bumpers/chassis never dip below sloped crests or dips! */
    private fun computeRoadSurfaceY(sDist: Float, latMeters: Float): Float {
        val sc = track.sampleAtDistance(sDist)
        val sf1 = track.sampleAtDistance(sDist + 1.2f)
        val sf2 = track.sampleAtDistance(sDist + 2.4f)
        val sb1 = track.sampleAtDistance(sDist - 1.2f)
        val sb2 = track.sampleAtDistance(sDist - 2.4f)
        val yc = bankedHeightAt(sc, latMeters)
        val yf1 = bankedHeightAt(sf1, latMeters)
        val yf2 = bankedHeightAt(sf2, latMeters)
        val yb1 = bankedHeightAt(sb1, latMeters)
        val yb2 = bankedHeightAt(sb2, latMeters)
        val baseSurface = maxOf(yc, (yf1 + yb1) * 0.5f, (yf2 + yb2) * 0.5f) + 0.08f
        if (track.jumpGapZones.isNotEmpty()) {
            val idx0 = track.sampleIndexAtDistance(sDist)
            val gapZone = track.jumpGapAtIndex(idx0)
            if (gapZone != null) {
                // Match real sunken concrete recovery bed drawn in MeshBuilder (-4.2m, climbing back up on final segment!)
                val dropDepth = 4.2f
                return if (idx0 == gapZone.endIdx - 1) {
                    val s0 = track.samples[idx0].s
                    val nextIdx = (idx0 + 1) % track.samples.size
                    val s1 = if (nextIdx == 0) track.totalLength else track.samples[nextIdx].s
                    val normD = ((sDist % track.totalLength) + track.totalLength) % track.totalLength
                    val frac = ((normD - s0) / (s1 - s0).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
                    baseSurface - dropDepth * (1f - frac)
                } else {
                    baseSurface - dropDepth
                }
            }
        }
        return baseSurface + track.jumpRampElevationAtDistance(sDist)
    }

    private fun computeRoadPitch(sDist: Float, latMeters: Float): Float {
        val sf = track.sampleAtDistance(sDist + 2.0f)
        val sb = track.sampleAtDistance(sDist - 2.0f)
        val yf = bankedHeightAt(sf, latMeters)
        val yb = bankedHeightAt(sb, latMeters)
        return kotlin.math.asin(((yf - yb) / 4.0f).coerceIn(-0.62f, 0.62f))
    }

    private fun computeBranchSurfaceY(branch: BranchRoute, sDist: Float, latMeters: Float): Float {
        val sc = track.sampleBranchAtDistance(branch, sDist)
        val sf1 = track.sampleBranchAtDistance(branch, (sDist + 1.2f).coerceAtMost(branch.totalLength))
        val sf2 = track.sampleBranchAtDistance(branch, (sDist + 2.4f).coerceAtMost(branch.totalLength))
        val sb1 = track.sampleBranchAtDistance(branch, (sDist - 1.2f).coerceAtLeast(0f))
        val sb2 = track.sampleBranchAtDistance(branch, (sDist - 2.4f).coerceAtLeast(0f))
        val yc = bankedHeightAt(sc, latMeters)
        val yf1 = bankedHeightAt(sf1, latMeters)
        val yf2 = bankedHeightAt(sf2, latMeters)
        val yb1 = bankedHeightAt(sb1, latMeters)
        val yb2 = bankedHeightAt(sb2, latMeters)
        return maxOf(yc, (yf1 + yb1) * 0.5f, (yf2 + yb2) * 0.5f) + 0.14f
    }

    private fun computeBranchPitch(branch: BranchRoute, sDist: Float, latMeters: Float): Float {
        val sf = track.sampleBranchAtDistance(branch, (sDist + 2.0f).coerceAtMost(branch.totalLength))
        val sb = track.sampleBranchAtDistance(branch, (sDist - 2.0f).coerceAtLeast(0f))
        val yf = bankedHeightAt(sf, latMeters)
        val yb = bankedHeightAt(sb, latMeters)
        return kotlin.math.asin(((yf - yb) / 4.0f).coerceIn(-0.62f, 0.62f))
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI.toFloat()) r -= (2f * PI.toFloat())
        while (r < -PI.toFloat()) r += (2f * PI.toFloat())
        return r
    }

    /** Replaces AI bots with real remote humans from Firestore while keeping the grid at exactly 10 racers. */
    fun syncRemoteRacers(remoteList: List<OnlineRacer>) {
        synchronized(stateLock) {
            for (r in remoteList) {
                if (r.userId == playerUid) continue
                val existing = racers.firstOrNull { it.id == r.userId }
                if (existing == null) {
                    // Swap out the last AI bot so total grid stays 10!
                    val botToReplace = racers.lastOrNull { it.isBot }
                    if (botToReplace != null) racers.remove(botToReplace)

                    val spec = GameCatalog.carById(r.carModelId)
                    val ent = RacerEntity(
                        id = r.userId,
                        name = r.displayName,
                        isPlayer = false,
                        isRemoteOnline = true,
                        isBot = false,
                        carModelId = spec.id,
                        paintHex = r.paintHex,
                        rimHex = r.rimHex,
                        underglowHex = r.underglowHex,
                        liveryIndex = 1,
                        maxSpeedMs = 82f,
                        accelRate = 28f,
                        gripFactor = 3.0f,
                        maxIntegrity = 120f
                    )
                    ent.totalDistance = (r.progress.toFloat() * track.totalLength).coerceAtLeast(0f)
                    ent.remoteTargetDist = ent.totalDistance
                    ent.lateral = r.lateralOffset.toFloat()
                    ent.remoteTargetLateral = ent.lateral
                    ent.speedMs = (r.speedKmh / 3.6).toFloat()
                    ent.remoteTargetSpeed = ent.speedMs
                    ent.shieldTimer = if (r.shieldActive) 2.5f else 0f
                    ent.finished = r.finished
                    ent.finishTimeMs = r.finishTimeMs
                    placeOnTrackWorld(ent)
                    racers.add(ent)
                } else if (existing.isRemoteOnline) {
                    existing.remoteTargetDist = r.progress.toFloat() * track.totalLength
                    existing.remoteTargetLateral = r.lateralOffset.toFloat()
                    existing.remoteTargetSpeed = (r.speedKmh / 3.6).toFloat()
                    existing.shieldTimer = if (r.shieldActive) 1.5f else 0f
                    existing.finished = r.finished
                    existing.finishTimeMs = r.finishTimeMs
                }
            }
        }
    }

    fun step(rawDt: Float) {
        synchronized(stateLock) {
            stepLocked(rawDt)
        }
    }

    private fun stepLocked(rawDt: Float) {
        val baseDt = rawDt.coerceIn(0.001f, 0.05f)
        val dt = if (player.finished) {
            finishCinematicTime += baseDt
            // Dramatic slow-motion finish line crossing (0.36x easing smoothly back to normal speed)
            val timeScale = when {
                finishCinematicTime < 1.35f -> 0.36f
                finishCinematicTime < 2.60f -> 0.36f + ((finishCinematicTime - 1.35f) / 1.25f) * 0.64f
                else -> 1.0f
            }
            baseDt * timeScale
        } else {
            baseDt
        }
        val isLiveMultiplayer = config.onlineRoomId != null
        if (isPaused && !isLiveMultiplayer) {
            audio.updateEngine(0f, false, false, false, paused = true)
            return
        }
        // Offline lockout strictly blocks ALL player controls!
        if (isPlayerLockedOffline) {
            throttleHeld = false
            brakeHeld = false
            driftHeld = false
            steerLeftHeld = false
            steerRightHeld = false
            joystickSteerValue = 0f
            tiltSteerValue = 0f
            player.steeringInput = 0f
            player.driftSlip = 0f
            player.speedMs = 0f
            player.velX = 0f
            player.velZ = 0f
            player.brakingNow = false
            audio.updateEngine(0f, false, false, false, paused = true)
            // Solo modes (Quick Race & Career) freeze the ENTIRE race while offline!
            if (!isLiveMultiplayer) {
                return
            }
        }
        val playerPausedLive = isPaused && isLiveMultiplayer
        worldTime += dt

        shakeIntensity = (shakeIntensity - dt * 2.8f).coerceAtLeast(0f)
        impactFlash = (impactFlash - dt * 3.2f).coerceAtLeast(0f)
        if (shockwaveTimer > 0f) shockwaveTimer = (shockwaveTimer - dt).coerceAtLeast(0f)
        if (fanPopupTimer > 0f) {
            fanPopupTimer -= dt
            if (fanPopupTimer <= 0f) fanPopupText = null
        }

        if (!raceStarted) {
            countdownTimer -= dt
            val beepNum = countdownTimer.toInt().coerceAtLeast(0)
            if (beepNum < lastCountdownBeep && beepNum in 0..3) {
                lastCountdownBeep = beepNum
                audio.playCountdown(go = beepNum == 0)
                emitHaptic(if (beepNum == 0) HapticKind.COUNTDOWN_GO else HapticKind.COUNTDOWN_TICK)
            }
            if (countdownTimer <= 0f) raceStarted = true
            updateParticles(dt)
            audio.updateEngine(0.05f, false, false, false, paused = false)
            return
        }

        raceClockMs += (dt * 1000f).toLong()
        if (!player.finished) elapsedMs += (dt * 1000f).toLong()

        // Elimination / Survival 10-second K.O. rule: explode last-place active racer until 1 survivor wins!
        if (lastEliminatedBannerTimer > 0f) {
            lastEliminatedBannerTimer = (lastEliminatedBannerTimer - dt).coerceAtLeast(0f)
            if (lastEliminatedBannerTimer <= 0f) lastEliminatedName = null
        }
        if (config.isElimination && !player.finished && !isPlayerLockedOffline) {
            val active = racers.filter { !it.eliminated && !it.finished }
            if (active.size <= 1) {
                player.finished = true
                player.finishTimeMs = elapsedMs.coerceAtLeast(1500L)
                audio.playVictory()
                outcome = buildOutcome(1)
            } else {
                eliminationTimer -= dt
                if (eliminationTimer <= 0f) {
                    eliminationTimer = 10.0f
                    val victim = active.minByOrNull { it.totalDistance }
                    if (victim != null) {
                        val elimPos = active.size
                        victim.eliminated = true
                        victim.finished = true
                        victim.finishTimeMs = elapsedMs.coerceAtLeast(1500L)
                        victim.integrity = 0f
                        victim.wreckTimer = 2.4f
                        victim.speedMs = 0f
                        lastEliminatedName = victim.name
                        lastEliminatedBannerTimer = 2.6f
                        val vp = Vec3(victim.worldX, victim.worldY + 0.8f, victim.worldZ)
                        spawnFireExplosion(vp, scale = 1.5f)
                        shockwavePos = vp
                        shockwaveTimer = 0.7f
                        shockwaveColor = floatArrayOf(1f, 0.25f, 0.1f)
                        if (victim.isPlayer) {
                            shakeIntensity = 1.0f
                            impactFlash = 0.95f
                            audio.playDefeat()
                            outcome = buildOutcome(elimPos)
                        } else {
                            audio.playTakedown()
                            addFanBonus("K.O. ${victim.name} !", 140)
                            val remaining = racers.count { !it.eliminated && !it.finished }
                            if (remaining <= 1 && !player.eliminated) {
                                player.finished = true
                                player.finishTimeMs = elapsedMs.coerceAtLeast(1500L)
                                audio.playVictory()
                                outcome = buildOutcome(1)
                            }
                        }
                    }
                }
            }
        }

        // Periodic realistic bot stickers during public online races
        if (config.onlineRoomId != null && !config.isFriendlyRace && !player.finished) {
            botStickerTimer -= dt
            if (botStickerTimer <= 0f) {
                botStickerTimer = 9.0f + Random.nextFloat() * 10.0f
                val botCandidates = racers.filter { it.isBot && !it.eliminated && !it.finished }
                if (botCandidates.isNotEmpty()) {
                    val sender = botCandidates[Random.nextInt(botCandidates.size)]
                    botStickerSeq++
                    botStickerSender = sender.name
                    botStickerId = Random.nextInt(0, 10)
                }
            }
        }

        val toRemove = ArrayList<Int>()
        for ((k, v) in spawnCooldowns) {
            val next = v - dt
            if (next <= 0f) toRemove.add(k) else spawnCooldowns[k] = next
        }
        toRemove.forEach { spawnCooldowns.remove(it) }

        for (r in racers) {
            if (r.hitFlash > 0f) r.hitFlash = (r.hitFlash - dt * 4f).coerceAtLeast(0f)
            if (r.lastHitCooldown > 0f) r.lastHitCooldown = (r.lastHitCooldown - dt).coerceAtLeast(0f)
            if (r.damageWobble > 0f) r.damageWobble = (r.damageWobble - dt * 1.8f).coerceAtLeast(0f)

            if (r.eliminated) {
                if (r.wreckTimer > 0f) {
                    r.wreckTimer -= dt
                    emitDamageSmoke(r, dt)
                }
                continue
            }

            if (r.isRemoteOnline) {
                if (!r.finished && r.remoteTargetSpeed > 0.2f) {
                    r.remoteTargetDist += r.remoteTargetSpeed * dt
                }
                val distDiff = r.remoteTargetDist - r.totalDistance
                // Snap cleanly only on huge desync; otherwise glide smoothly between 950ms updates
                if (abs(distDiff) > 45f) {
                    r.totalDistance = r.remoteTargetDist
                } else {
                    r.totalDistance += distDiff * (dt * 5.2f).coerceAtMost(1f)
                }
                r.lateral += (r.remoteTargetLateral - r.lateral) * (dt * 5.2f).coerceAtMost(1f)
                r.speedMs += (r.remoteTargetSpeed - r.speedMs) * (dt * 5.2f).coerceAtMost(1f)
                placeOnTrackWorld(r)
                r.wheelSpinRad += (r.speedMs * dt) / 0.37f
                r.lap = (1 + (r.totalDistance / track.totalLength).toInt()).coerceIn(1, config.laps)
                if (r.shieldTimer > 0f) r.shieldTimer -= dt
                continue
            }

            // Online/Friendly offline wait: player car stays completely stopped while rivals keep racing!
            if (r.isPlayer && isPlayerLockedOffline) {
                r.speedMs = 0f
                r.velX = 0f
                r.velZ = 0f
                r.steeringInput = 0f
                r.driftSlip = 0f
                r.brakingNow = false
                continue
            }

            // Wrecked fiery tumble & skid cooldown (NO frozen black block!)
            if (r.wreckTimer > 0f) {
                r.wreckTimer -= dt
                r.speedMs *= (1f - dt * 1.9f).coerceAtLeast(0f)
                r.velX *= (1f - dt * 1.9f).coerceAtLeast(0f)
                r.velZ *= (1f - dt * 1.9f).coerceAtLeast(0f)
                r.worldX += r.velX * dt
                r.worldZ += r.velZ * dt
                r.wheelSpinRad += (r.speedMs * dt) / 0.37f
                // Keep tumbling wreck on top of the road surface (never sinking below ground!)
                val activeBr = if (r.activeBranchId > 0) track.branches.firstOrNull { it.id == r.activeBranchId } else null
                if (activeBr != null) {
                    val bp = track.projectOntoBranch(activeBr, r.worldX, r.worldZ)
                    val clampedB = bp.lateralMeters.coerceIn(-activeBr.roadHalfWidth + 1.3f, activeBr.roadHalfWidth - 1.3f)
                    r.worldY = computeBranchSurfaceY(activeBr, bp.s, clampedB)
                } else {
                    val wp = track.projectOntoTrack(r.worldX, r.worldZ, r.lastTrackS)
                    val inRav = wp.sample.ravineSide != 0 && abs(wp.lateralMeters) > track.roadHalfWidth + 1.4f
                    if (!inRav) {
                        val clampedM = wp.lateralMeters.coerceIn(-track.roadHalfWidth + 1.3f, track.roadHalfWidth - 1.3f)
                        r.worldY = computeRoadSurfaceY(wp.s, clampedM)
                    }
                }
                if (r.wreckTimer <= 0f) {
                    r.integrity = r.maxIntegrity * 0.72f
                    r.burnTimer = 0f
                    r.shieldTimer = 2.4f
                    r.speedMs = 15f
                    r.airborne = false
                    r.airVelY = 0f
                    r.airOffsetY = 0f
                    r.airPitchDeg = 0f
                    r.landingBounce = 0f
                    r.lateral = if (r.activeBranchId < 0 && track.sampleAtDistance(r.lastTrackS).inDoubleRoad) 0.50f else 0f
                    placeOnTrackWorld(r)
                    if (r.isPlayer) addFanBonus("RELANCE", 0)
                }
                emitDamageSmoke(r, dt)
                continue
            }

            if (r.nitroTimer > 0f) r.nitroTimer = (r.nitroTimer - dt).coerceAtLeast(0f)
            if (r.shieldTimer > 0f) r.shieldTimer = (r.shieldTimer - dt).coerceAtLeast(0f)
            if (r.stunTimer > 0f) r.stunTimer = (r.stunTimer - dt).coerceAtLeast(0f)
            if (r.slowTimer > 0f) r.slowTimer = (r.slowTimer - dt).coerceAtLeast(0f)
            if (r.burnTimer > 0f) r.burnTimer = (r.burnTimer - dt).coerceAtLeast(0f)
            if (r.freezeTimer > 0f) r.freezeTimer = (r.freezeTimer - dt).coerceAtLeast(0f)
            if (r.powerCutTimer > 0f) r.powerCutTimer = (r.powerCutTimer - dt).coerceAtLeast(0f)
            if (r.gravityTimer > 0f) r.gravityTimer = (r.gravityTimer - dt).coerceAtLeast(0f)
            if (r.phaseTimer > 0f) r.phaseTimer = (r.phaseTimer - dt).coerceAtLeast(0f)
            if (r.bargeFlash > 0f) r.bargeFlash = (r.bargeFlash - dt).coerceAtLeast(0f)
            r.brakingNow = false

            // CRYO_LOCK complete 3.0s freeze: car stops dead and cannot steer or accelerate
            if (r.freezeTimer > 0f) {
                r.steeringInput = 0f
                r.steerAngleRad = 0f
                r.driftSlip = 0f
                r.speedMs = (r.speedMs - 38f * dt).coerceAtLeast(0f)
                r.velX *= (1f - dt * 8f).coerceAtLeast(0f)
                r.velZ *= (1f - dt * 8f).coerceAtLeast(0f)
                if (Random.nextFloat() < 0.25f && particles.size < 300) {
                    spawnBurst(Vec3(r.worldX, r.worldY + 0.9f, r.worldZ), floatArrayOf(0.55f, 0.94f, 1.0f), 2)
                }
                continue
            }

            val isDriftingNow: Boolean
            val playerBrakingInput = r.isPlayer && (brakeHeld || driftHeld)
            if (r.isPlayer) {
                val targetSteer = when {
                    useTiltControls -> tiltSteerValue.coerceIn(-1f, 1f)
                    useJoystickControls -> joystickSteerValue.coerceIn(-1f, 1f)
                    else -> (if (steerRightHeld) 1f else 0f) - (if (steerLeftHeld) 1f else 0f)
                }
                // Smooth, lower-sensitivity manual steering across buttons, tilt, and joystick for precise control
                val steerResp = if (abs(targetSteer) > 0.05f) 4.8f else 8.4f
                r.steeringInput += (targetSteer - r.steeringInput) * (dt * steerResp).coerceAtMost(1f)
                if (abs(targetSteer) < 0.01f && abs(r.steeringInput) < 0.01f) r.steeringInput = 0f

                isDriftingNow = playerBrakingInput && r.speedMs > 16f && abs(r.steeringInput) > 0.18f && !player.finished
                r.brakingNow = playerBrakingInput
                if (isDriftingNow) {
                    r.driftSlip += (r.steeringInput * 0.24f - r.driftSlip) * (dt * 7f).coerceAtMost(1f)
                    driftComboBuffer += dt * r.speedMs * 2.5f
                    if (Random.nextFloat() < 0.45f) spawnTireSmoke(r)
                    if (Random.nextFloat() < 0.35f) spawnWheelSpark(r, 1f, 0.78f, 0.25f)
                } else {
                    if (driftComboBuffer >= 42f) {
                        val pts = driftComboBuffer.toInt()
                        driftScore += pts
                        addFanBonus("DÉRAPAGE", pts)
                    }
                    driftComboBuffer = 0f
                    r.driftSlip *= (1f - dt * 14f).coerceAtLeast(0f)
                    if (abs(r.driftSlip) < 0.005f) r.driftSlip = 0f
                }
            } else {
                isDriftingNow = false
                updateAiSteering(r, dt)
                updateAiCombat(r, dt)
            }

            // Slipstream / drafting bonus behind any car ahead!
            r.slipstreamActive = racers.any { other ->
                other.id != r.id && other.wreckTimer <= 0f &&
                    other.totalDistance > r.totalDistance + 6f &&
                    other.totalDistance - r.totalDistance < 32f &&
                    abs(other.lateral - r.lateral) < 0.24f
            }
            if (r.isPlayer && r.slipstreamActive && !r.finished) {
                slipstreamCharge += dt
                if (slipstreamCharge > 1.8f) {
                    slipstreamCharge = 0f
                    addFanBonus("ASPIRATION", 90)
                }
            } else if (r.isPlayer) {
                slipstreamCharge = (slipstreamCharge - dt * 2f).coerceAtLeast(0f)
            }

            var targetMax = r.maxSpeedMs
            if (r.nitroTimer > 0f) targetMax *= 1.32f + 0.12f * r.nitroBoostBonus
            if (r.phaseTimer > 0f) targetMax *= 1.28f
            if (r.slipstreamActive) targetMax *= 1.11f
            if (r.slowTimer > 0f) targetMax *= 0.64f
            if (r.gravityTimer > 0f) targetMax *= 0.42f
            if (r.powerCutTimer > 0f) targetMax *= 0.72f
            if (r.stunTimer > 0f) targetMax *= 0.35f
            if (!r.isPlayer && !r.finished && !isPlayerLockedOffline) {
                val gap = player.totalDistance - r.totalDistance
                val aiLookSample = track.sampleAtDistance(r.lastTrackS + (18f + r.speedMs * 0.42f).coerceIn(18f, 38f))
                val curveAbs = abs(aiLookSample.curvature)
                // Competitive corner carry: rivals race hard through curves to stay on pace for the win
                val curveCaution = when (r.aiPersonality) {
                    AiPersonality.PRUDENT -> 0.88f
                    AiPersonality.EQUILIBRE -> 0.72f
                    AiPersonality.AGRESSIF -> 0.62f
                    AiPersonality.TECHNIQUE -> 0.48f
                    AiPersonality.RAPIDE -> 0.58f
                }
                val cornerMult = (1f - (curveAbs - 0.18f).coerceAtLeast(0f) * 0.28f * curveCaution).coerceIn(0.88f, 1f)
                // Relentless fair pace cap: NEVER slows down to wait for the player, NEVER cheats above 1.00f!
                val rubberMult = computeAiSpeedMultiplier(r.aiSkill, gap)
                // Tight pack battle intensity when fighting ANY rival (including the player!)
                val nearRival = racers.any { other ->
                    other.id != r.id && other.wreckTimer <= 0f &&
                        abs(other.totalDistance - r.totalDistance) < 20f
                }
                val packPush = if (nearRival) (0.98f + 0.03f * sin(elapsedMs * 0.0018f + r.id.hashCode() * 0.37f)) else 1.0f
                // Realistic human-like driving mistake deceleration (overshoot / wall brush)
                var mistakeMult = 1.0f
                if (r.aiMistakeTimer > 0f) {
                    r.aiMistakeTimer = (r.aiMistakeTimer - dt).coerceAtLeast(0f)
                    mistakeMult = (1.0f - r.aiMistakeSeverity).coerceIn(0.76f, 0.94f)
                } else {
                    r.aiMistakeCooldown = (r.aiMistakeCooldown - dt).coerceAtLeast(0f)
                }
                targetMax *= rubberMult * cornerMult * packPush * mistakeMult
                // AI eagerly uses collected Nitro on clean stretches to overtake or hold the lead!
                r.aiNitroCooldown = (r.aiNitroCooldown - dt).coerceAtLeast(0f)
                val leaderDist = racers.maxOfOrNull { if (!it.finished && it.wreckTimer <= 0f) it.totalDistance else Float.NEGATIVE_INFINITY } ?: r.totalDistance
                val chaserClose = racers.any { other ->
                    other.id != r.id && !other.finished && other.wreckTimer <= 0f &&
                        (r.totalDistance - other.totalDistance) in 2f..60f
                }
                val elimPanic = config.isElimination && racers.count { !it.eliminated && !it.finished && it.totalDistance < r.totalDistance } <= 2
                if (elimPanic && !r.finished) {
                    // Panic surge when close to being exploded in Elimination mode!
                    targetMax *= 1.02f
                }
                if (r.aiNitroCooldown <= 0f && r.nitroTimer <= 0f && curveAbs < 0.24f && (elimPanic || r.totalDistance < leaderDist - 2f || chaserClose)) {
                    val nitroIdx = r.aiSlots.indexOfFirst { it.type == PowerUpType.HYPER_SURGE }
                    if (nitroIdx >= 0) {
                        val slot = r.aiSlots[nitroIdx]
                        fireWeapon(r, slot.type, reverse = false)
                        if (slot.charges > 1) r.aiSlots[nitroIdx] = slot.copy(charges = slot.charges - 1)
                        else r.aiSlots.removeAt(nitroIdx)
                        r.aiNitroCooldown = if (config.isElimination) 1.6f + Random.nextFloat() * 1.2f else 2.5f + Random.nextFloat() * 1.7f
                    }
                }
            } else if (!r.isPlayer && !r.finished && isPlayerLockedOffline) {
                // Keep racing at full natural pace while the disconnected player waits!
                targetMax *= r.aiSkill.coerceIn(0.90f, 1.00f)
            }
            if (r.finished) targetMax *= 0.45f

            val styleBrakeMult = when (r.bodyStyle) {
                BodyStyle.FORMULA_OPEN, BodyStyle.PROTO_X -> 1.24f
                BodyStyle.HYPER_WEDGE, BodyStyle.TRACK_MONSTER -> 1.14f
                BodyStyle.ARMORED_SUV -> 0.84f
                BodyStyle.MUSCLE_BEAST -> 0.92f
                else -> 1.0f
            }
            val wetBrakeMult = if (isStormTrack) 0.80f else if (isWetTrack) 0.86f else 1.0f
            val accelMult = if (r.nitroTimer > 0f) 1.55f else if (r.slipstreamActive) 1.18f else 1.0f
            val playerWantsAccel = !r.isPlayer || (!r.finished && !playerPausedLive && (throttleHeld || r.nitroTimer > 0f))
            val brakeDecel = if (r.isPlayer && !playerPausedLive && playerBrakingInput && abs(r.steeringInput) < 0.22f) {
                22f * styleBrakeMult * wetBrakeMult
            } else 0f
            if (brakeDecel > 0f) {
                r.speedMs = (r.speedMs - brakeDecel * dt).coerceAtLeast(0f)
            } else if (!playerWantsAccel) {
                // Realistic engine braking & rolling resistance when player releases ACCÉLÉRER pedal!
                val coastDecel = 5.8f + r.speedMs * 0.08f
                r.speedMs = (r.speedMs - coastDecel * dt).coerceAtLeast(0f)
            } else if (r.speedMs < targetMax) {
                // Realistic progressive torque curve: calm roll-off from 0 km/h, builds smoothly through gears
                val rpmRatio = (r.speedMs / targetMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val torqueFactor = (0.38f + 0.62f * (1f - rpmRatio * 0.45f)).coerceIn(0.32f, 0.96f)
                r.speedMs = (r.speedMs + r.accelRate * accelMult * torqueFactor * dt).coerceAtMost(targetMax)
            } else {
                r.speedMs += (targetMax - r.speedMs) * (dt * 2.8f).coerceAtMost(1f)
            }

            // Dynamic spring-damped suspension weight transfer (squat on accel/nitro, dive on brake, lean in corners!)
            val accelNow = ((r.speedMs - r.prevSpeedMs) / dt.coerceAtLeast(0.001f)).coerceIn(-35f, 35f)
            r.prevSpeedMs = r.speedMs
            val targetSuspPitch = (-accelNow * 0.14f + (if (r.nitroTimer > 0f) -1.6f else 0f) + (if (r.brakingNow) 2.2f else 0f)).coerceIn(-4.2f, 4.4f)
            val cornerLoad = (r.steeringInput * (r.speedMs / 36f).coerceIn(0f, 1.4f)) / r.massFactor.coerceAtLeast(0.8f)
            val targetSuspRoll = (cornerLoad * 3.2f).coerceIn(-5.0f, 5.0f)
            val suspLerp = (dt * 9.0f).coerceAtMost(1f)
            r.suspPitchDeg += (targetSuspPitch - r.suspPitchDeg) * suspLerp
            r.suspRollDeg += (targetSuspRoll - r.suspRollDeg) * suspLerp

            // POWER_CUT (5.0s electrical blackout): inject erratic steering oscillation & skid loss!
            val effectiveSteerInput = if (r.powerCutTimer > 0f) {
                val sway = sin(elapsedMs * 0.011f + r.worldZ * 0.09f) * 0.85f
                val flicker = cos(elapsedMs * 0.023f + r.worldX * 0.11f) * 0.35f
                (r.steeringInput * 0.45f + sway + flicker).coerceIn(-1f, 1f)
            } else {
                r.steeringInput
            }
            val maxSteerAngle = 0.28f
            val speedDamp = 1f + (r.speedMs / 52f)
            val effMaxSteer = (maxSteerAngle / speedDamp) * (r.gripFactor / 2.6f).coerceIn(0.85f, 1.25f)
            r.steerAngleRad = effectiveSteerInput * effMaxSteer

            // Bicycle model yaw rate: positive steeringInput = RIGHT = decreases headingRad in OpenGL coords
            // (TrackGeometry.baseRight = forward x up = (-cos(h), 0, sin(h))!)
            val wheelbaseM = 2.85f
            val yawRate = if (r.speedMs > 0.3f) {
                val rawRate = (r.speedMs / wheelbaseM) * tan(r.steerAngleRad)
                val driftBoost = when {
                    r.powerCutTimer > 0f -> 1.55f
                    isDriftingNow -> 1.32f
                    else -> 1.0f
                }
                (rawRate * driftBoost).coerceIn(-1.95f, 1.95f)
            } else 0f
            r.headingRad = wrapAngle(r.headingRad - yawRate * dt)

            val fwdX = sin(r.headingRad)
            val fwdZ = cos(r.headingRad)
            val rightX = -cos(r.headingRad)
            val rightZ = sin(r.headingRad)

            // Differentiated tire grip by BodyStyle and weather (rain/storm genuinely lower lateral grip!)
            val styleGripMult = when (r.bodyStyle) {
                BodyStyle.FORMULA_OPEN, BodyStyle.PROTO_X -> 1.24f
                BodyStyle.TRACK_MONSTER, BodyStyle.HYPER_WEDGE -> 1.12f
                BodyStyle.RALLY_HATCH -> if (isWetTrack) 1.18f else 1.02f
                BodyStyle.DRIFT_COUPE -> 0.84f
                BodyStyle.MUSCLE_BEAST -> 0.86f
                BodyStyle.ARMORED_SUV -> 0.90f
                else -> 1.0f
            }
            val weatherGripMult = when {
                isStormTrack && r.bodyStyle != BodyStyle.RALLY_HATCH -> 0.72f
                isWetTrack && r.bodyStyle != BodyStyle.RALLY_HATCH -> 0.80f
                isWetTrack -> 0.90f
                else -> 1.0f
            }
            val targetVx = fwdX * r.speedMs
            val targetVz = fwdZ * r.speedMs
            val vFwd = r.velX * fwdX + r.velZ * fwdZ
            val vLat = r.velX * rightX + r.velZ * rightZ
            val baseGrip = if (isDriftingNow) (3.8f * weatherGripMult) else (11.5f * (r.gripFactor / 2.6f) * styleGripMult * weatherGripMult)
            val gripRate = if (r.powerCutTimer > 0f) (baseGrip * 0.24f) else baseGrip
            val newVFwd = vFwd + ((r.speedMs - vFwd) * (dt * 7.5f).coerceAtMost(1f))
            val newVLat = vLat * (1f - (gripRate * dt).coerceAtMost(0.95f))
            r.velX = fwdX * newVFwd + rightX * newVLat
            r.velZ = fwdZ * newVFwd + rightZ * newVLat
            if (r.speedMs < 0.05f && abs(newVFwd) < 0.1f) {
                r.velX = 0f; r.velZ = 0f
            } else if (newVFwd < 0.5f && r.speedMs > 1f) {
                r.velX = targetVx * 0.5f + r.velX * 0.5f
                r.velZ = targetVz * 0.5f + r.velZ * 0.5f
            }

            r.worldX += r.velX * dt
            r.worldZ += r.velZ * dt
            r.wheelSpinRad += (r.speedMs * dt) / 0.37f

            // Weather surface tire particles: rain water spray, desert dust, or CORAL_BEACH sand & realistic water splashes!
            val sampleCur = track.sampleAtDistance(r.lastTrackS)
            val trackProgFrac = (r.lastTrackS / track.totalLength.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val inCoralWater = r.activeBranchId == 0 && CoralBeachWaterSpec.isInShallowWater(
                track.trackId, trackProgFrac, r.lateral, sampleCur.onBridge, sampleCur.inTunnel
            )
            if (inCoralWater && r.speedMs > 8f) {
                // Realistic gentle water drag proportional to how deep in the lagoon edge the car drives
                val depthFrac = ((r.lateral - CoralBeachWaterSpec.WATER_EDGE_NORM) / (1f - CoralBeachWaterSpec.WATER_EDGE_NORM)).coerceIn(0f, 1f)
                r.speedMs *= (1f - (0.04f + 0.10f * depthFrac) * dt).coerceAtLeast(0.85f)
                if (particles.size < 310 && Random.nextFloat() < (if (r.isPlayer) 0.92f else 0.45f)) {
                    spawnBeachWaterSplash(r, depthFrac)
                }
            } else if (r.speedMs > 15f && particles.size < 270 && Random.nextFloat() < (if (r.isPlayer) 0.55f else 0.22f)) {
                if (!sampleCur.inTunnel) {
                    if (isWetTrack) {
                        spawnSurfaceSpray(r, 0.78f, 0.86f, 0.96f, 0.28f)
                    } else if (isDesertTrack || CoralBeachWaterSpec.isBeachProgress(track.trackId, trackProgFrac)) {
                        val isBeach = track.trackId == TrackId.CORAL_BEACH
                        spawnSurfaceSpray(r, if (isBeach) 0.92f else 0.82f, if (isBeach) 0.80f else 0.64f, if (isBeach) 0.56f else 0.42f, 0.28f)
                    }
                }
            }

            var playerScraping = false
            val activeBranch = if (r.activeBranchId > 0) track.branches.firstOrNull { it.id == r.activeBranchId } else null

            if (activeBranch != null) {
                val bp = track.projectOntoBranch(activeBranch, r.worldX, r.worldZ)
                r.branchS = bp.s
                // Anchor totalDistance strictly to the exact projected track progress along this branch corridor (zero jump or drift!)
                val branchMainS = branchMainProgressS(activeBranch, bp.s, r.worldX, r.worldZ)
                r.totalDistance = syncTotalDistToTrackS(r.totalDistance, branchMainS)
                r.lastTrackS = branchMainS
                val clampedLatB = bp.lateralMeters.coerceIn(-activeBranch.roadHalfWidth + 1.15f, activeBranch.roadHalfWidth - 1.15f)
                r.worldY = computeBranchSurfaceY(activeBranch, bp.s, clampedLatB)
                r.worldPitchRad = computeBranchPitch(activeBranch, bp.s, clampedLatB)
                r.worldBankRad = 0f
                r.lateral = bp.lateralNorm.coerceIn(-1.2f, 1.2f)

                val wallLimB = activeBranch.roadHalfWidth - 1.48f
                if (abs(bp.lateralMeters) > wallLimB) {
                    val bFrac = (bp.s / activeBranch.totalLength.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val openSide = (bFrac < 0.14f || bFrac > 0.86f) &&
                        ((bp.lateralMeters > 0f && activeBranch.sideSign < 0) || (bp.lateralMeters < 0f && activeBranch.sideSign > 0))
                    if (!openSide || abs(bp.lateralMeters) > activeBranch.roadHalfWidth + 6.5f) {
                        val sideSign = if (bp.lateralMeters > 0f) 1f else -1f
                        val flatRight = Vec3(bp.sample.right.x, 0f, bp.sample.right.z).normalized()
                        val flatFwd = Vec3(bp.sample.forward.x, 0f, bp.sample.forward.z).normalized()
                        val pen = abs(bp.lateralMeters) - (if (openSide) activeBranch.roadHalfWidth + 6.5f else wallLimB)
                        r.worldX -= flatRight.x * (pen * sideSign)
                        r.worldZ -= flatRight.z * (pen * sideSign)
                        val vIntoWall = (r.velX * flatRight.x + r.velZ * flatRight.z) * sideSign
                        if (vIntoWall > 0f) {
                            r.velX -= flatRight.x * (vIntoWall * 1.22f * sideSign)
                            r.velZ -= flatRight.z * (vIntoWall * 1.22f * sideSign)
                            val wallYaw = atan2(flatFwd.x, flatFwd.z)
                            val angErr = wrapAngle(wallYaw - r.headingRad)
                            r.headingRad = wrapAngle(r.headingRad + angErr * (dt * 6.5f).coerceAtMost(0.55f))
                            spawnSparkBurst(Vec3(r.worldX + flatRight.x * sideSign, r.worldY + 0.45f, r.worldZ + flatRight.z * sideSign), 4)
                            if (r.isPlayer) playerScraping = true
                        }
                    }
                }

                // Exit merge back onto main road cleanly at the merge ramp (and force-merge at end so car can NEVER drive into the void!)
                if (bp.s >= activeBranch.totalLength - 14f) {
                    val mergeProj = track.projectOntoTrack(r.worldX, r.worldZ, activeBranch.exitS)
                    val targetMainY = computeRoadSurfaceY(mergeProj.s, mergeProj.lateralMeters.coerceIn(-track.roadHalfWidth, track.roadHalfWidth))
                    val bankTolExit = maxOf(3.2f, track.roadHalfWidth * abs(sin(mergeProj.sample.bank)) + 2.0f)
                    if (abs(r.worldY - targetMainY) <= bankTolExit || bp.s >= activeBranch.totalLength - 2f) {
                        r.activeBranchId = -1
                        r.branchS = 0f
                        r.aiWantsBranchId = -1
                        r.lastTrackS = mergeProj.s
                        r.totalDistance = syncTotalDistToTrackS(r.totalDistance, mergeProj.s)
                        r.worldY = if (abs(r.worldY - targetMainY) <= bankTolExit) {
                            r.worldY + (targetMainY - r.worldY) * 0.5f
                        } else {
                            targetMainY
                        }
                        r.prevMainLatSign = activeBranch.sideSign.toFloat()
                        if (r.isPlayer) addFanBonus("RETOUR ROUTE", 60)
                    }
                }
            } else {
                // Project true world (x, z) back onto main track centerline
                val prevTrackS = r.lastTrackS
                val proj = track.projectOntoTrack(r.worldX, r.worldZ, r.lastTrackS)
                var ds = proj.s - r.lastTrackS
                if (ds < -track.totalLength * 0.5f) ds += track.totalLength
                if (ds > track.totalLength * 0.5f) ds -= track.totalLength
                // Guard against start-line negative jitter resetting lap counts
                r.totalDistance = (r.totalDistance + ds).coerceAtLeast(0f)
                r.lastTrackS = proj.s
                val effHalfW = track.roadHalfWidth * cos(proj.sample.bank).coerceAtLeast(0.75f)
                val clampedLatM = proj.lateralMeters.coerceIn(-effHalfW, effHalfW)
                val groundY = computeRoadSurfaceY(proj.s, clampedLatM)

                // Landing squash decay
                if (r.landingBounce > 0f) {
                    r.landingBounce = (r.landingBounce - dt * 3.6f).coerceAtLeast(0f)
                }

                // Stunt / broken-bridge jump physics (exact arc-length binary search synced with MeshBuilder!)
                val prevIdx = track.sampleIndexAtDistance(prevTrackS)
                val curIdx = track.sampleIndexAtDistance(proj.s)
                if (r.airborne) {
                    r.airOffsetY += r.airVelY * dt
                    r.airVelY -= 21.0f * dt
                    r.airPitchDeg = (-r.airVelY * 1.35f).coerceIn(-18f, 22f)
                    if (r.airOffsetY <= 0f) {
                        val gapOnLand = track.jumpGapAtIndex(curIdx)
                        r.airborne = false
                        r.airVelY = 0f
                        r.airOffsetY = 0f
                        r.airPitchDeg = 0f
                        if (gapOnLand != null && r.wreckTimer <= 0f) {
                            // Short jump — physically drops onto real sunken lower ground & slows down so player climbs back up!
                            r.landingBounce = 1.0f
                            r.speedMs *= 0.42f
                            r.velX *= 0.42f
                            r.velZ *= 0.42f
                            r.worldY = groundY
                            spawnSparkBurst(Vec3(r.worldX, groundY + 0.3f, r.worldZ), 10)
                            if (r.isPlayer) {
                                shakeIntensity = maxOf(shakeIntensity, 0.78f)
                                impactFlash = 0.42f
                                audio.playImpact(heavy = true)
                                addFanBonus("ATTERRISSAGE COURT", 0)
                            }
                        } else {
                            r.landingBounce = 1.0f
                            r.worldY = groundY
                            if (r.isPlayer && r.speedMs > 20f) {
                                shakeIntensity = maxOf(shakeIntensity, 0.30f)
                                audio.playImpact()
                                addFanBonus("SAUT PARFAIT !", 120)
                            }
                        }
                    } else {
                        val curGapAir = track.jumpGapAtIndex(curIdx)
                        val deckAirBase = if (curGapAir != null) groundY + 4.2f else groundY
                        r.worldY = maxOf(groundY, deckAirBase + r.airOffsetY)
                    }
                } else {
                    val curGap = track.jumpGapAtIndex(curIdx)
                    val crossedRampIntoGap = curGap != null && (prevIdx in curGap.launchRampIdx until curGap.startIdx || track.launchRampAtIndex(prevIdx) != null)
                    if (crossedRampIntoGap) {
                        r.airborne = true
                        r.airOffsetY = curGap.rampHeight + 0.16f
                        // True speed-proportional jump launch (slow approach = low short hop, fast approach = high soaring jump, NO air ceiling!)
                        r.airVelY = (r.speedMs * 0.36f).coerceIn(0.8f, 32.0f)
                        r.airPitchDeg = (-r.airVelY * 1.15f).coerceIn(-22f, 20f)
                        r.activeJumpGapEndS = track.samples.getOrNull(curGap.endIdx)?.s ?: proj.s
                        r.worldY = groundY + 4.2f + r.airOffsetY
                        if (r.isPlayer && r.speedMs > 18f) {
                            addFanBonus("ENVOL !", 80)
                        }
                    } else if (curGap != null && r.wreckTimer <= 0f) {
                        // On real sunken recovery bed inside broken bridge — cap speed gently as player climbs back up!
                        val maxClimbSpeed = (r.maxSpeedMs * 0.48f).coerceAtLeast(14f)
                        if (r.speedMs > maxClimbSpeed) {
                            val damp = 1f - (dt * 2.4f).coerceAtMost(0.5f)
                            r.speedMs *= damp
                            r.velX *= damp
                            r.velZ *= damp
                        }
                        r.worldY = groundY
                        r.airPitchDeg = if (curIdx == curGap.endIdx - 1) -12f else 0f
                    } else {
                        // Real 3D curved city speed bumps (dos d'âne): ride up each boss & hop repeatedly at speed!
                        var bumpHopY = 0f
                        if (CitySpeedBumpSpec.isCityBumpTrack(config.trackId) && !proj.sample.onBridge && !proj.sample.inTunnel) {
                            val u = CitySpeedBumpSpec.activeBumpPhase(config.trackId, proj.s)
                            if (u >= 0f) {
                                val baseBumpH = CitySpeedBumpSpec.heightAtDistance(config.trackId, proj.s)
                                // Speed-amplified airborne hop over the crest of each boss ("sautes et sautes")
                                val speedFactor = ((r.speedMs - 10f) / 48f).coerceIn(0f, 1.0f)
                                val dynamicBounce = sin(u * PI.toFloat()) * (0.28f + speedFactor * 0.62f)
                                bumpHopY = baseBumpH + dynamicBounce
                                val slopePitch = cos(u * PI.toFloat()) * (4.2f + speedFactor * 5.2f)
                                r.suspPitchDeg = (r.suspPitchDeg + slopePitch * dt * 10f).coerceIn(-11f, 11f)
                                r.airPitchDeg = (slopePitch * 0.85f).coerceIn(-9f, 9f)
                                if (r.isPlayer && r.lastHitCooldown <= 0f && r.speedMs > 14f && u in 0.15f..0.72f) {
                                    shakeIntensity = maxOf(shakeIntensity, 0.18f + speedFactor * 0.16f)
                                    r.lastHitCooldown = 0.24f
                                }
                            } else {
                                r.airPitchDeg = 0f
                            }
                        } else {
                            r.airPitchDeg = 0f
                        }
                        r.worldY = groundY + bumpHopY
                    }
                }
                r.worldPitchRad = computeRoadPitch(proj.s, clampedLatM)
                r.worldBankRad = proj.sample.bank
                r.lateral = (proj.lateralMeters / effHalfW).coerceIn(-1.2f, 1.2f)

                val sideInt = if (proj.lateralMeters >= 0f) 1 else -1
                val inShortcutOpening = proj.sample.shortcutSide != 0 && proj.sample.shortcutSide == sideInt
                val inRavineOpening = proj.sample.ravineSide != 0 && proj.sample.ravineSide == sideInt

                // Strict BranchRoute mouth entry (ZERO magnetic pull: car must genuinely steer into opening & align heading!)
                if (inShortcutOpening && abs(proj.lateralMeters) > effHalfW - 0.90f) {
                    val matchBranch = track.branches.firstOrNull { br ->
                        val dsEntry = abs(proj.s - br.entryS)
                        val wrappedDs = minOf(dsEntry, track.totalLength - dsEntry)
                        val entryWindow = (br.totalLength * 0.06f).coerceIn(22f, 44f)
                        br.sideSign == sideInt && wrappedDs < entryWindow
                    }
                    if (matchBranch != null) {
                        val bp = track.projectOntoBranch(matchBranch, r.worldX, r.worldZ)
                        val brSample = track.sampleBranchAtDistance(matchBranch, bp.s)
                        val carFwdX = sin(r.headingRad)
                        val carFwdZ = cos(r.headingRad)
                        val brHorizLen = sqrt(brSample.forward.x * brSample.forward.x + brSample.forward.z * brSample.forward.z).coerceAtLeast(1e-4f)
                        val headingDot = carFwdX * (brSample.forward.x / brHorizLen) + carFwdZ * (brSample.forward.z / brHorizLen)
                        val entryWindow = (matchBranch.totalLength * 0.06f).coerceIn(22f, 44f)
                        val targetY = computeBranchSurfaceY(matchBranch, bp.s, bp.lateralMeters.coerceIn(-matchBranch.roadHalfWidth + 1.15f, matchBranch.roadHalfWidth - 1.15f))
                        val heightTol = if (matchBranch.kind == BranchKind.ELEVATED_BYPASS) 1.4f else 2.2f
                        val headingOk = if (matchBranch.kind == BranchKind.ELEVATED_BYPASS) headingDot > 0.78f else headingDot > 0.62f
                        if (bp.s < minOf(entryWindow, matchBranch.totalLength * 0.09f) && abs(r.worldY - targetY) <= heightTol && headingOk) {
                            r.activeBranchId = matchBranch.id
                            r.branchS = bp.s
                            val branchMainS = branchMainProgressS(matchBranch, bp.s, r.worldX, r.worldZ)
                            r.totalDistance = syncTotalDistToTrackS(r.totalDistance, branchMainS)
                            r.lastTrackS = branchMainS
                            if (r.isPlayer) {
                                val label = when (matchBranch.kind) {
                                    BranchKind.UNDERGROUND_TUNNEL -> "SOUS-SOL !"
                                    BranchKind.ELEVATED_BYPASS -> "VIADUC !"
                                    BranchKind.SHORTCUT_CHORD -> "RACCOURCI !"
                                    BranchKind.CANYON_CUT -> "OFF-ROAD !"
                                    BranchKind.JUMP_RAMP -> "SAUT EXPRESS !"
                                    BranchKind.SPLIT_HIGHWAY -> "VOIE EXPRESS !"
                                }
                                addFanBonus(label, 160)
                            }
                        }
                    }
                }

                // --- SOLID COLLISION ON DOUBLE-ROAD CENTER CONCRETE MEDIAN ---
                if (r.activeBranchId < 0 && proj.sample.inDoubleRoad && !proj.sample.onBridge) {
                    val carHalfW = 1.25f
                    val medianLimit = TrackGeometry.DOUBLE_ROAD_MEDIAN_HALF_WIDTH + carHalfW
                    if (abs(proj.lateralMeters) < medianLimit) {
                        val pushSign = if (abs(proj.lateralMeters) > 0.08f) {
                            if (proj.lateralMeters >= 0f) 1f else -1f
                        } else {
                            r.prevMainLatSign
                        }
                        val flatRight = Vec3(proj.sample.right.x, 0f, proj.sample.right.z).normalized()
                        val flatFwd = Vec3(proj.sample.forward.x, 0f, proj.sample.forward.z).normalized()
                        val pen = medianLimit - abs(proj.lateralMeters)
                        r.worldX += flatRight.x * (pen * pushSign)
                        r.worldZ += flatRight.z * (pen * pushSign)
                        r.lateral = (pushSign * (medianLimit / effHalfW)).coerceIn(-1.2f, 1.2f)

                        val vIntoMed = -(r.velX * flatRight.x + r.velZ * flatRight.z) * pushSign
                        if (vIntoMed > 0f) {
                            val bounce = 0.28f
                            r.velX += flatRight.x * (vIntoMed * (1f + bounce) * pushSign)
                            r.velZ += flatRight.z * (vIntoMed * (1f + bounce) * pushSign)
                            val wallYaw = atan2(flatFwd.x, flatFwd.z)
                            val angErr = wrapAngle(wallYaw - r.headingRad)
                            r.headingRad = wrapAngle(r.headingRad + angErr * (dt * 7.5f).coerceAtMost(0.55f))
                            if (r.lastHitCooldown <= 0f && vIntoMed > 5.0f) {
                                r.speedMs *= 0.84f
                                applyDamage(r, 3.0f, pushLateral = 0f, isWall = true)
                                r.lastHitCooldown = 0.55f
                                if (r.isPlayer) {
                                    shakeIntensity = maxOf(shakeIntensity, 0.28f)
                                    audio.playImpact()
                                }
                            }
                            spawnSparkBurst(Vec3(r.worldX - flatRight.x * pushSign * 0.9f, r.worldY + 0.45f, r.worldZ - flatRight.z * pushSign * 0.9f), 5)
                        }
                        if (r.isPlayer) playerScraping = true
                    } else {
                        r.prevMainLatSign = if (proj.lateralMeters >= 0f) 1f else -1f
                    }
                } else if (abs(proj.lateralMeters) > 1.8f) {
                    r.prevMainLatSign = if (proj.lateralMeters >= 0f) 1f else -1f
                }

                // Outer wall / cliff ravine checks (only while still on main track!)
                if (r.activeBranchId < 0) {
                    val hasEntryHere = inShortcutOpening && track.branches.any { br ->
                        val dsEntry = abs(proj.s - br.entryS)
                        val entryWindow = (br.totalLength * 0.06f).coerceIn(22f, 44f)
                        br.sideSign == sideInt && minOf(dsEntry, track.totalLength - dsEntry) < entryWindow
                    }
                    val wallLimitMeters = when {
                        inRavineOpening -> Float.MAX_VALUE
                        hasEntryHere -> effHalfW + 1.2f
                        else -> effHalfW - 1.50f
                    }
                    if (inRavineOpening && abs(proj.lateralMeters) > effHalfW + 1.4f) {
                        r.worldY = proj.sample.pos.y - 6.0f
                        if (r.wreckTimer <= 0f) {
                            r.integrity = 0f
                            r.wreckTimer = 1.95f
                            r.wreckSpinSeed = if (Random.nextBoolean()) 1f else -1f
                            val p = Vec3(r.worldX, proj.sample.pos.y, r.worldZ)
                            spawnFireExplosion(p, scale = 1.35f)
                            shockwavePos = p
                            shockwaveTimer = 0.65f
                            shockwaveColor = floatArrayOf(1f, 0.42f, 0.05f)
                            if (r.isPlayer) {
                                shakeIntensity = 1.0f
                                impactFlash = 0.95f
                                audio.playTakedown()
                                addFanBonus("CHUTE RAVIN !", 0)
                            } else {
                                takedowns++
                            }
                        }
                    } else if (abs(proj.lateralMeters) > wallLimitMeters) {
                        val sideSign = if (proj.lateralMeters > 0f) 1f else -1f
                        val flatRight = Vec3(proj.sample.right.x, 0f, proj.sample.right.z).normalized()
                        val flatFwd = Vec3(proj.sample.forward.x, 0f, proj.sample.forward.z).normalized()
                        val pen = abs(proj.lateralMeters) - wallLimitMeters
                        r.worldX -= flatRight.x * (pen * sideSign)
                        r.worldZ -= flatRight.z * (pen * sideSign)
                        r.lateral = (sideSign * (wallLimitMeters / effHalfW)).coerceIn(-1.4f, 1.4f)

                        val vIntoWall = (r.velX * flatRight.x + r.velZ * flatRight.z) * sideSign
                        if (vIntoWall > 0f) {
                            val impactRatio = (vIntoWall / r.speedMs.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            val bounce = 0.24f
                            r.velX -= flatRight.x * (vIntoWall * (1f + bounce) * sideSign)
                            r.velZ -= flatRight.z * (vIntoWall * (1f + bounce) * sideSign)
                            val wallYaw = atan2(flatFwd.x, flatFwd.z)
                            val angErr = wrapAngle(wallYaw - r.headingRad)
                            r.headingRad = wrapAngle(r.headingRad + angErr * (dt * (5.5f + impactRatio * 7f)).coerceAtMost(0.55f))

                            if (r.lastHitCooldown <= 0f && vIntoWall > 6.5f) {
                                val hardImpact = impactRatio > 0.62f && vIntoWall > 16.0f
                                r.speedMs *= if (hardImpact) 0.68f else 0.88f
                                applyDamage(r, if (hardImpact) 6f else 2.2f, pushLateral = 0f, isWall = true)
                                r.lastHitCooldown = 0.62f
                                if (r.isPlayer) {
                                    shakeIntensity = maxOf(shakeIntensity, if (hardImpact) 0.48f else 0.20f)
                                    emitHaptic(if (hardImpact) HapticKind.HIT else HapticKind.COLLISION)
                                    audio.playImpact(heavy = hardImpact)
                                }
                            } else {
                                r.speedMs *= (1f - dt * 0.7f).coerceAtLeast(0.94f)
                            }
                            spawnSparkBurst(Vec3(r.worldX + flatRight.x * sideSign, r.worldY + 0.45f, r.worldZ + flatRight.z * sideSign), if (vIntoWall > 8f) 6 else 2)
                        }
                        if (r.isPlayer) playerScraping = true
                    }
                }
            }
            if (r.isPlayer) {
                audio.updateEngine(
                    speedRatio = (r.speedMs / r.maxSpeedMs).coerceIn(0f, 1.35f),
                    nitroActive = r.nitroTimer > 0f,
                    drifting = isDriftingNow,
                    wallScrape = playerScraping,
                    paused = false
                )
            }

            val dMod = modDist(r.totalDistance)

            // Destructible roadside barrels & cones
            for (bp in track.breakables) {
                if (destroyedProps.contains(bp.id)) continue
                if (abs(dMod - bp.s) < 3.6f && abs(r.lateral - bp.lane) < 0.18f) {
                    destroyedProps.add(bp.id)
                    val wp = track.worldPos(bp.s, bp.lane, 0.7f)
                    val col = if (bp.isBarrel) floatArrayOf(1f, 0.35f, 0.1f) else floatArrayOf(1f, 0.75f, 0.2f)
                    spawnBurst(wp, col, 12)
                    if (r.isPlayer) {
                        shakeIntensity = maxOf(shakeIntensity, 0.22f)
                        audio.playImpact()
                        addFanBonus(if (bp.isBarrel) "BARIL !" else "CÔNE !", if (bp.isBarrel) 50 else 25)
                    }
                }
            }

            // FAIR weapon pickups: pass straight through powers you do NOT own/unlock (no swap, no cooldown!).
            val targetBag = if (r.isPlayer) slots else r.aiSlots
            if (config.eventDef?.noPowerUps != true && targetBag.size < 3 && !r.finished && !r.isRemoteOnline && r.activeBranchId < 0) {
                val pickupCooldown = 2.0f
                val unlocked = if (r.isPlayer) config.unlockedPowerUps.ifEmpty { PowerUpType.basePowers.toSet() } else null
                for (sp in activeSpawns) {
                    if (spawnCooldowns.containsKey(sp.id)) continue
                    if (abs(dMod - sp.s) < 6.8f && abs(r.lateral - sp.lane) < 0.34f) {
                        if (r.isPlayer && unlocked != null && sp.type !in unlocked) {
                            // Player does not own this power-up: drive straight through without taking or consuming it!
                            continue
                        }
                        val grantedType = sp.type
                        targetBag.add(PowerUpSlot(grantedType, grantedType.maxCharges))
                        spawnCooldowns[sp.id] = pickupCooldown
                        val p = track.worldPos(sp.s, sp.lane, 1.3f)
                        spawnBurst(p, grantedType.hexColor.toRgb(), 10)
                        if (r.isPlayer) {
                            audio.playPickup()
                            emitHaptic(HapticKind.PICKUP)
                            addFanBonus(grantedType.label.uppercase(), 75)
                        }
                        break
                    }
                }
            }

            // Blazing Hyper Surge exhaust / golden ram aura particles
            if (r.nitroTimer > 0f && Random.nextFloat() < 0.85f && particles.size < 300) {
                val fx = sin(r.headingRad)
                val fz = cos(r.headingRad)
                particles.add(
                    ParticleEntity(
                        x = r.worldX - fx * 2.45f + (Random.nextFloat() - 0.5f) * 0.55f,
                        y = r.worldY + 0.45f,
                        z = r.worldZ - fz * 2.45f + (Random.nextFloat() - 0.5f) * 0.55f,
                        vx = -fx * 4.5f + (Random.nextFloat() - 0.5f) * 1.6f,
                        vy = 0.6f + Random.nextFloat() * 0.9f,
                        vz = -fz * 4.5f + (Random.nextFloat() - 0.5f) * 1.6f,
                        r = 1.0f, g = 0.86f, b = 0.14f,
                        size = 0.50f,
                        life = 0.22f,
                        maxLife = 0.22f,
                        gravity = -0.8f,
                        kind = 1,
                        alpha = 0.72f,
                        growRate = 1.1f
                    )
                )
            }

            // Progressive damage, burning magma & fiery wreck smoke/flames!
            emitDamageSmoke(r, dt)

            // Lap timing, personal best lap & finish check (Elimination mode has no fixed lap limit!)
            val newLap = 1 + (r.totalDistance / track.totalLength).toInt()
            if (r.isPlayer && !r.finished && newLap > r.lap && (config.isElimination || newLap <= config.laps)) {
                val lapDuration = (elapsedMs - currentLapStartMs).coerceAtLeast(1000L)
                lastLapMs = lapDuration
                currentLapStartMs = elapsedMs
                if (bestLapMs == 0L || lapDuration < bestLapMs) {
                    bestLapMs = lapDuration
                    audio.playBestLap()
                    addFanBonus("MEILLEUR TOUR !", 200)
                }
            }
            if (!config.isElimination && newLap > config.laps && !r.finished) {
                r.finished = true
                r.finishTimeMs = if (r.isPlayer) elapsedMs else raceClockMs.coerceAtLeast(1500L)
                r.lap = config.laps
                if (r.isPlayer) {
                    val finalLapDur = (elapsedMs - currentLapStartMs).coerceAtLeast(1000L)
                    lastLapMs = finalLapDur
                    if (bestLapMs == 0L || finalLapDur < bestLapMs) bestLapMs = finalLapDur
                    val pos = computePosition(r)
                    if (pos <= 3) audio.playVictory() else audio.playDefeat()
                    outcome = buildOutcome(pos)
                }
            } else {
                r.lap = if (config.isElimination) newLap.coerceAtLeast(1) else newLap.coerceIn(1, config.laps)
            }
        }

        // Track live overtake banner, Doppler whoosh & near-pass proximity camera punch
        if (overtakeTimer > 0f) overtakeTimer = (overtakeTimer - dt).coerceAtLeast(0f)
        if (overtakeSfxCooldown > 0f) overtakeSfxCooldown = (overtakeSfxCooldown - dt).coerceAtLeast(0f)
        if (raceStarted && !player.finished && !isPlayerLockedOffline) {
            val curPos = computePosition(player)
            if (curPos < prevPlayerPos) {
                overtakeTimer = 1.6f
                addFanBonus("DÉPASSEMENT !", 100 * (prevPlayerPos - curPos))
                if (overtakeSfxCooldown <= 0f) {
                    audio.playOvertakeWhoosh()
                    overtakeSfxCooldown = 1.1f
                }
            }
            prevPlayerPos = curPos
            val closestClose = racers.any { other ->
                !other.isPlayer && other.wreckTimer <= 0f &&
                    abs(other.totalDistance - player.totalDistance) < 9.5f &&
                    abs(other.lateral - player.lateral) < 0.55f
            }
            val targetPass = if (closestClose && player.speedMs > 24f) 1.0f else 0.0f
            nearPassIntensity += (targetPass - nearPassIntensity) * (dt * 7.5f).coerceAtMost(1f)
        } else {
            nearPassIntensity = 0f
        }

        handleCarCollisions()
        // Post-collision strict containment pass so car bumps or weapon shoves NEVER push anyone into walls or medians!
        for (r in racers) {
            if (r.isRemoteOnline || r.wreckTimer > 0f || (r.isPlayer && isPlayerLockedOffline)) continue
            enforceTrackBoundaries(r)
        }
        updateProjectiles(dt)
        updateMines(dt)
        updateArcBeams(dt)
        updateParticles(dt)
    }

    private fun enforceTrackBoundaries(r: RacerEntity) {
        val activeBranch = if (r.activeBranchId > 0) track.branches.firstOrNull { it.id == r.activeBranchId } else null
        if (activeBranch != null) {
            val bp = track.projectOntoBranch(activeBranch, r.worldX, r.worldZ)
            val wallLimB = activeBranch.roadHalfWidth - 1.38f
            val bFrac = (bp.s / activeBranch.totalLength.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val openSide = (bFrac < 0.14f || bFrac > 0.86f) &&
                ((bp.lateralMeters > 0f && activeBranch.sideSign < 0) || (bp.lateralMeters < 0f && activeBranch.sideSign > 0))
            if (!openSide && abs(bp.lateralMeters) > wallLimB) {
                val sideSign = if (bp.lateralMeters > 0f) 1f else -1f
                val flatRight = Vec3(bp.sample.right.x, 0f, bp.sample.right.z).normalized()
                val pen = abs(bp.lateralMeters) - wallLimB
                r.worldX -= flatRight.x * (pen * sideSign)
                r.worldZ -= flatRight.z * (pen * sideSign)
            }
            val clampedLatB = bp.lateralMeters.coerceIn(-wallLimB, wallLimB)
            r.worldY = computeBranchSurfaceY(activeBranch, bp.s, clampedLatB)
            return
        }

        val proj = track.projectOntoTrack(r.worldX, r.worldZ, r.lastTrackS)
        val effHalfW = track.roadHalfWidth * cos(proj.sample.bank).coerceAtLeast(0.75f)
        val sideInt = if (proj.lateralMeters >= 0f) 1 else -1
        val inShortcutOpening = proj.sample.shortcutSide != 0 && proj.sample.shortcutSide == sideInt &&
            track.branches.any { br ->
                val dsEntry = abs(proj.s - br.entryS)
                val dsExit = abs(proj.s - br.exitS)
                val entryWindow = (br.totalLength * 0.06f).coerceIn(22f, 44f)
                br.sideSign == sideInt && (minOf(dsEntry, track.totalLength - dsEntry) < entryWindow || minOf(dsExit, track.totalLength - dsExit) < entryWindow)
            }
        val inRavineOpening = proj.sample.ravineSide != 0 && proj.sample.ravineSide == sideInt
        val flatRight = Vec3(proj.sample.right.x, 0f, proj.sample.right.z).normalized()

        if (proj.sample.inDoubleRoad && !proj.sample.onBridge) {
            val medianLimit = TrackGeometry.DOUBLE_ROAD_MEDIAN_HALF_WIDTH + 1.25f
            if (abs(proj.lateralMeters) < medianLimit) {
                val pushSign = if (abs(proj.lateralMeters) > 0.08f) {
                    if (proj.lateralMeters >= 0f) 1f else -1f
                } else r.prevMainLatSign
                val pen = medianLimit - abs(proj.lateralMeters)
                r.worldX += flatRight.x * (pen * pushSign)
                r.worldZ += flatRight.z * (pen * pushSign)
            }
        }
        val wallLim = when {
            inRavineOpening -> Float.MAX_VALUE
            inShortcutOpening -> effHalfW + 1.6f
            else -> effHalfW - 1.45f
        }
        if (abs(proj.lateralMeters) > wallLim) {
            val sideSign = if (proj.lateralMeters > 0f) 1f else -1f
            val pen = abs(proj.lateralMeters) - wallLim
            r.worldX -= flatRight.x * (pen * sideSign)
            r.worldZ -= flatRight.z * (pen * sideSign)
        }
        if (!r.airborne && (!inRavineOpening || abs(proj.lateralMeters) <= effHalfW + 1.4f)) {
            val clampedM = proj.lateralMeters.coerceIn(-effHalfW + 1.2f, effHalfW - 1.2f)
            r.worldY = computeRoadSurfaceY(proj.s, clampedM)
        }
        // Global void-rescue safety net: never leave an active car stuck below the road or far off-map in empty space!
        if (!r.airborne && r.wreckTimer <= 0f) {
            val roadFloorY = proj.sample.pos.y
            val offMapVoid = (!inRavineOpening && abs(proj.lateralMeters) > effHalfW + 14f) ||
                r.worldY < track.waterLevelY + 1.5f ||
                (!inRavineOpening && r.worldY < roadFloorY - 5.5f)
            if (offMapVoid) {
                r.lateral = if (proj.sample.inDoubleRoad) 0.50f else 0f
                placeOnTrackWorld(r)
            }
        }
    }

    private fun emitDamageSmoke(r: RacerEntity, dt: Float) {
        val ratio = (r.integrity / r.maxIntegrity).coerceIn(0f, 1f)
        val isBurning = r.burnTimer > 0f
        if (ratio > 0.65f && r.wreckTimer <= 0f && !isBurning) return
        if (particles.size > 330) return
        val prob = when {
            r.wreckTimer > 0f -> 1.0f
            isBurning -> 0.85f
            ratio < 0.35f -> 0.50f
            else -> 0.22f
        }
        val spawnCount = if (r.wreckTimer > 0f) 3 else if (isBurning) 2 else 1
        if (Random.nextFloat() < prob * (dt * 60f).coerceAtMost(1.4f)) {
            val fx = sin(r.headingRad)
            val fz = cos(r.headingRad)
            repeat(spawnCount) { idx ->
                val rx = r.worldX + fx * (Random.nextFloat() * 2.0f - 0.5f) + (Random.nextFloat() - 0.5f) * 1.1f
                val rz = r.worldZ + fz * (Random.nextFloat() * 2.0f - 0.5f) + (Random.nextFloat() - 0.5f) * 1.1f
                val isFlame = (r.wreckTimer > 0f || isBurning || ratio < 0.35f) && (idx % 2 == 0)
                if (isFlame) {
                    val hotCore = Random.nextFloat() < 0.35f
                    particles.add(
                        ParticleEntity(
                            x = rx, y = r.worldY + 0.65f + Random.nextFloat() * 0.55f, z = rz,
                            vx = -fx * 1.4f + (Random.nextFloat() - 0.5f) * 2.2f,
                            vy = 2.4f + Random.nextFloat() * 2.8f,
                            vz = -fz * 1.4f + (Random.nextFloat() - 0.5f) * 2.2f,
                            r = 1.0f,
                            g = if (hotCore) 0.86f else 0.32f + Random.nextFloat() * 0.26f,
                            b = if (hotCore) 0.25f else 0.04f,
                            size = if (r.wreckTimer > 0f) 1.05f + Random.nextFloat() * 0.65f else 0.58f + Random.nextFloat() * 0.30f,
                            life = 0.34f + Random.nextFloat() * 0.16f,
                            maxLife = 0.50f,
                            gravity = -2.2f,
                            kind = 1,
                            alpha = if (r.wreckTimer > 0f) 0.88f else 0.72f,
                            growRate = 1.4f
                        )
                    )
                } else {
                    val g = if (r.wreckTimer > 0f || isBurning) 0.12f + Random.nextFloat() * 0.12f else 0.26f + Random.nextFloat() * 0.14f
                    particles.add(
                        ParticleEntity(
                            x = rx, y = r.worldY + 1.05f + Random.nextFloat() * 0.6f, z = rz,
                            vx = -fx * 1.2f + (Random.nextFloat() - 0.5f) * 1.8f,
                            vy = 2.6f + Random.nextFloat() * 2.2f,
                            vz = -fz * 1.2f + (Random.nextFloat() - 0.5f) * 1.8f,
                            r = g, g = g, b = g + 0.02f,
                            size = if (r.wreckTimer > 0f) 1.25f + Random.nextFloat() * 0.75f else 0.62f + Random.nextFloat() * 0.30f,
                            life = if (r.wreckTimer > 0f) 1.15f + Random.nextFloat() * 0.55f else 0.72f,
                            maxLife = 1.7f,
                            gravity = -2.0f,
                            kind = 0,
                            alpha = if (r.wreckTimer > 0f) 0.58f else if (r.isPlayer) 0.28f else 0.34f,
                            growRate = 2.2f
                        )
                    )
                }
            }
        }
    }

    fun triggerPowerUp(reverse: Boolean = false) {
        synchronized(stateLock) {
            if (!raceStarted || isPaused || isPlayerLockedOffline || player.finished || player.wreckTimer > 0f || slots.isEmpty()) return
            val idx = activeSlotIndex.coerceIn(0, slots.lastIndex)
            val slot = slots[idx]
            fireWeapon(player, slot.type, reverse = reverse)
            if (slot.charges > 1) {
                slots[idx] = slot.copy(charges = slot.charges - 1)
            } else {
                slots.removeAt(idx)
                activeSlotIndex = activeSlotIndex.coerceIn(0, (slots.size - 1).coerceAtLeast(0))
            }
        }
    }

    /** True when two racers have direct line-of-sight unobstructed by tunnel or underground-branch concrete walls. */
    internal fun sameTunnelVisibility(a: RacerEntity, b: RacerEntity): Boolean {
        val aBranch = a.activeBranchId
        val bBranch = b.activeBranchId
        if (aBranch == bBranch) {
            if (aBranch > 0) return true
            val sa = track.sampleAtDistance(a.lastTrackS).inTunnel
            val sb = track.sampleAtDistance(b.lastTrackS).inTunnel
            return if (sa == sb) true else abs(a.totalDistance - b.totalDistance) < 22f
        }
        // Different branch/main tubes: block shots through walls except right at shared portal mouth
        val brId = if (aBranch > 0) aBranch else bBranch
        val br = track.branches.firstOrNull { it.id == brId } ?: return false
        val brS = if (aBranch > 0) a.branchS else b.branchS
        return (brS < 22f || brS > br.totalLength - 22f) && abs(a.worldY - b.worldY) < 2.2f
    }

    /**
     * Strict collinear targeting: forward taps ONLY lock targets straight ahead of the car's nose
     * and in the same narrow lane corridor (dot >= 0.86) without crossing tunnel walls!
     */
    fun findStrictlyAlignedTarget(
        attacker: RacerEntity,
        forward: Boolean,
        maxDist: Float,
        maxLatDiff: Float = 0.42f
    ): RacerEntity? {
        val dirSign = if (forward) 1f else -1f
        val fwdX = sin(attacker.headingRad) * dirSign
        val fwdZ = cos(attacker.headingRad) * dirSign
        return racers
            .filter {
                it.id != attacker.id && !it.finished && it.wreckTimer <= 0f && !(it.isPlayer && isPlayerLockedOffline) &&
                    sameTunnelVisibility(attacker, it)
            }
            .filter { cand ->
                val dx = cand.worldX - attacker.worldX
                val dz = cand.worldZ - attacker.worldZ
                val dist = sqrt(dx * dx + dz * dz)
                if (dist < 3.5f || dist > maxDist) return@filter false
                val dot = (dx * fwdX + dz * fwdZ) / dist
                val signedProgress = cand.totalDistance - attacker.totalDistance
                val dirMatches = if (forward) signedProgress > 2.5f else signedProgress < -2.5f
                dot >= 0.86f && dirMatches && abs(cand.lateral - attacker.lateral) <= maxLatDiff
            }
            .minByOrNull { abs(it.totalDistance - attacker.totalDistance) }
    }

    private fun powerScale(attacker: RacerEntity, type: PowerUpType): Float {
        if (!attacker.isPlayer) return 1.0f
        val lvl = config.powerUpLevels[type] ?: 1
        return (type.capacityAtLevel(lvl) / type.baseCapacity.coerceAtLeast(1f)).coerceIn(1.0f, 1.45f)
    }

    private fun isShielded(r: RacerEntity): Boolean = r.shieldTimer > 0f || r.phaseTimer > 0f

    private fun deflectByShield(r: RacerEntity) {
        val p = Vec3(r.worldX, r.worldY + 0.9f, r.worldZ)
        spawnBurst(p, floatArrayOf(0.45f, 0.92f, 1f), 10)
        if (r.isPlayer) {
            audio.playShieldDeflect()
            emitHaptic(HapticKind.SHIELD)
            addFanBonus("BOUCLIER BLOQUÉ !", 80)
        }
    }

    /** Shared aggressive weapon execution for both player and AI (zero cheating difference!). */
    internal fun fireWeapon(attacker: RacerEntity, type: PowerUpType, reverse: Boolean) {
        val dir = if (reverse && type.canFireRear) -1f else 1f
        val isForward = dir > 0f
        val scale = powerScale(attacker, type)
        val atkPos = Vec3(attacker.worldX, attacker.worldY + 1.15f, attacker.worldZ)
        val fx = sin(attacker.headingRad) * dir
        val fz = cos(attacker.headingRad) * dir
        when (type) {
            PowerUpType.ARC_VOLT -> {
                val primary = findStrictlyAlignedTarget(
                    attacker = attacker,
                    forward = isForward,
                    maxDist = if (isForward) 125f else 90f,
                    maxLatDiff = 0.48f
                )
                if (primary != null) {
                    val pPos = Vec3(primary.worldX, primary.worldY + 1.15f, primary.worldZ)
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, pPos.x, pPos.y, pPos.z, 0.05f, 0.92f, 1.0f, 0.42f, 0.42f))
                    if (isShielded(primary)) {
                        deflectByShield(primary)
                    } else {
                        val bvb = !config.isElimination && !attacker.isPlayer && !primary.isPlayer
                        spawnBurst(pPos, floatArrayOf(0.05f, 0.92f, 1.0f), 14)
                        primary.stunTimer = maxOf(primary.stunTimer, if (bvb) 0.25f else 0.65f)
                        primary.slowTimer = maxOf(primary.slowTimer, if (bvb) 0.85f else 1.8f)
                        applyDamage(primary, 26f, pushLateral = (if (Random.nextBoolean()) 0.35f else -0.35f), isWall = false, isBotVsBot = bvb)
                        if (attacker.isPlayer) {
                            audio.playEmpShock()
                            emitHaptic(HapticKind.FIRE)
                            addFanBonus("ARC ÉLECTRIQUE !", 190)
                        }
                    }
                } else {
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, atkPos.x + fx * 38f, atkPos.y, atkPos.z + fz * 38f, 0.05f, 0.92f, 1.0f, 0.25f, 0.25f))
                    if (attacker.isPlayer) {
                        audio.playBolt()
                        emitHaptic(HapticKind.FIRE)
                        addFanBonus("ARC TIRÉ", 0)
                    }
                }
            }
            PowerUpType.PLASMA_LANCE -> {
                // Aggressive long-range homing plasma bolt (dodgeable speed, auto-acquires any visible rival!)
                val target = findStrictlyAlignedTarget(
                    attacker = attacker,
                    forward = isForward,
                    maxDist = if (isForward) 240f else 150f,
                    maxLatDiff = 0.85f
                ) ?: racers
                    .filter {
                        it.id != attacker.id && !it.finished && it.wreckTimer <= 0f &&
                            !(it.isPlayer && isPlayerLockedOffline) &&
                            sameTunnelVisibility(attacker, it) &&
                            (if (isForward) it.totalDistance > attacker.totalDistance + 3f else it.totalDistance < attacker.totalDistance - 3f)
                    }
                    .minByOrNull { abs(it.totalDistance - attacker.totalDistance) }
                projectiles.add(
                    ProjectileEntity(
                        ownerId = attacker.id,
                        type = PowerUpType.PLASMA_LANCE,
                        totalDist = attacker.totalDistance + dir * 4.5f,
                        lateral = attacker.lateral,
                        dirSign = dir,
                        speedMs = attacker.speedMs + 36f,
                        life = 8.5f,
                        targetId = target?.id,
                        activeBranchId = attacker.activeBranchId
                    )
                )
                if (attacker.isPlayer) {
                    audio.playShunt()
                    emitHaptic(HapticKind.FIRE)
                    addFanBonus("PLASMA !", 120)
                }
            }
            PowerUpType.VORTEX_SLAM -> {
                attacker.bargeFlash = 0.7f
                shockwavePos = Vec3(attacker.worldX, attacker.worldY + 0.85f, attacker.worldZ)
                shockwaveTimer = 0.65f
                shockwaveColor = floatArrayOf(0.70f, 0.35f, 1.0f)
                var hits = 0
                for (r in racers) {
                    if (r.id == attacker.id || r.wreckTimer > 0f || (r.isPlayer && isPlayerLockedOffline) || !sameTunnelVisibility(attacker, r)) continue
                    if (abs(r.totalDistance - attacker.totalDistance) < 34f) {
                        val rPos = Vec3(r.worldX, r.worldY + 1.15f, r.worldZ)
                        arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, rPos.x, rPos.y, rPos.z, 0.76f, 0.38f, 1.0f, 0.45f, 0.45f))
                        if (isShielded(r)) {
                            deflectByShield(r)
                        } else {
                            val bvb = !config.isElimination && !attacker.isPlayer && !r.isPlayer
                            r.stunTimer = maxOf(r.stunTimer, if (bvb) 0.20f else 0.55f)
                            applyDamage(r, 42f, pushLateral = if (r.lateral >= attacker.lateral) 0.78f else -0.78f, isWall = false, isBotVsBot = bvb)
                            hits++
                        }
                    }
                }
                if (attacker.isPlayer) {
                    shakeIntensity = maxOf(shakeIntensity, 0.82f)
                    audio.playBarge()
                    emitHaptic(HapticKind.HIT)
                    if (hits > 0) addFanBonus("ONDE DE CHOC x$hits", 250 * hits)
                    else addFanBonus("ONDE DE CHOC", 0)
                }
            }
            PowerUpType.MAGMA_TRAP -> {
                mines.add(
                    MineEntity(
                        ownerId = attacker.id,
                        type = PowerUpType.MAGMA_TRAP,
                        totalDist = attacker.totalDistance - 4.8f,
                        lateral = attacker.lateral.coerceIn(-0.80f, 0.80f),
                        life = 28f
                    )
                )
                if (attacker.isPlayer) {
                    audio.playMineDrop()
                    emitHaptic(HapticKind.FIRE)
                    addFanBonus("PIÈGE FEU POSÉ", 90)
                }
            }
            PowerUpType.HYPER_SURGE -> {
                attacker.nitroTimer = 3.2f * attacker.nitroBoostBonus
                attacker.speedMs += 18f
                shockwavePos = Vec3(attacker.worldX, attacker.worldY + 0.8f, attacker.worldZ)
                shockwaveTimer = 0.40f
                shockwaveColor = floatArrayOf(1.0f, 0.90f, 0.08f)
                if (attacker.isPlayer) {
                    shakeIntensity = maxOf(shakeIntensity, 0.58f)
                    audio.playNitro()
                    emitHaptic(HapticKind.NITRO)
                    addFanBonus("SURCHARGE !", 140)
                }
            }
            PowerUpType.REPAIR_KIT -> {
                attacker.integrity = (attacker.integrity + attacker.maxIntegrity * 0.45f).coerceAtMost(attacker.maxIntegrity)
                attacker.burnTimer = 0f
                attacker.slowTimer = 0f
                attacker.stunTimer = 0f
                spawnBurst(atkPos, floatArrayOf(0.12f, 0.95f, 0.56f), 16)
                shockwavePos = Vec3(attacker.worldX, attacker.worldY + 0.8f, attacker.worldZ)
                shockwaveTimer = 0.42f
                shockwaveColor = floatArrayOf(0.12f, 0.95f, 0.56f)
                if (attacker.isPlayer) {
                    audio.playPickup()
                    emitHaptic(HapticKind.REPAIR)
                    addFanBonus("RÉPARATION +45%", 110)
                }
            }
            PowerUpType.AEGIS_SHIELD -> {
                attacker.shieldTimer = maxOf(attacker.shieldTimer, 5.5f)
                spawnBurst(atkPos, floatArrayOf(0.18f, 0.88f, 1.0f), 14)
                if (attacker.isPlayer) {
                    audio.playShieldDeflect()
                    emitHaptic(HapticKind.SHIELD)
                    addFanBonus("BOUCLIER ÉLECTRIQUE", 110)
                }
            }
            PowerUpType.CRYO_PULSE -> {
                val target = findStrictlyAlignedTarget(
                    attacker = attacker,
                    forward = isForward,
                    maxDist = if (isForward) 140f else 100f,
                    maxLatDiff = 0.52f
                )
                if (target != null) {
                    val tPos = Vec3(target.worldX, target.worldY + 1.15f, target.worldZ)
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, tPos.x, tPos.y, tPos.z, 0.45f, 0.88f, 1.0f, 0.48f, 0.48f))
                    if (isShielded(target)) {
                        deflectByShield(target)
                    } else {
                        val bvb = !config.isElimination && !attacker.isPlayer && !target.isPlayer
                        spawnBurst(tPos, floatArrayOf(0.55f, 0.94f, 1.0f), 16)
                        target.slowTimer = maxOf(target.slowTimer, if (bvb) 1.2f else 3.2f)
                        target.stunTimer = maxOf(target.stunTimer, if (bvb) 0.15f else 0.40f)
                        applyDamage(target, 20f, pushLateral = 0f, isWall = false, isBotVsBot = bvb)
                        if (attacker.isPlayer) {
                            audio.playEmpShock()
                            emitHaptic(HapticKind.FIRE)
                            addFanBonus("CIBLE GELÉE !", 180)
                        }
                    }
                } else {
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, atkPos.x + fx * 42f, atkPos.y, atkPos.z + fz * 42f, 0.45f, 0.88f, 1.0f, 0.30f, 0.30f))
                    if (attacker.isPlayer) {
                        audio.playBolt()
                        emitHaptic(HapticKind.FIRE)
                        addFanBonus("CRYO TIRÉ", 0)
                    }
                }
            }
            PowerUpType.RAIL_STRIKE -> {
                val target = findStrictlyAlignedTarget(
                    attacker = attacker,
                    forward = isForward,
                    maxDist = 190f,
                    maxLatDiff = 0.40f
                )
                if (target != null) {
                    val tPos = Vec3(target.worldX, target.worldY + 1.15f, target.worldZ)
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, tPos.x, tPos.y, tPos.z, 1.0f, 0.96f, 0.72f, 0.46f, 0.46f))
                    if (isShielded(target)) {
                        deflectByShield(target)
                    } else {
                        val bvb = !config.isElimination && !attacker.isPlayer && !target.isPlayer
                        spawnFireExplosion(tPos, scale = 0.95f)
                        target.burnTimer = maxOf(target.burnTimer, 1.8f)
                        applyDamage(target, 48f, pushLateral = if (Random.nextBoolean()) 0.42f else -0.42f, isWall = false, isBotVsBot = bvb)
                        if (attacker.isPlayer) {
                            shakeIntensity = maxOf(shakeIntensity, 0.72f)
                            audio.playShunt()
                            emitHaptic(HapticKind.HIT)
                            addFanBonus("CANON RAIL !", 280)
                        }
                    }
                } else {
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, atkPos.x + fx * 64f, atkPos.y, atkPos.z + fz * 64f, 1.0f, 0.96f, 0.72f, 0.30f, 0.30f))
                    if (attacker.isPlayer) {
                        audio.playShunt()
                        emitHaptic(HapticKind.FIRE)
                        addFanBonus("RAIL TIRÉ", 0)
                    }
                }
            }
            PowerUpType.SHOCK_MINE -> {
                mines.add(
                    MineEntity(
                        ownerId = attacker.id,
                        type = PowerUpType.SHOCK_MINE,
                        totalDist = attacker.totalDistance - 4.8f,
                        lateral = attacker.lateral.coerceIn(-0.80f, 0.80f),
                        life = 32f * scale
                    )
                )
                if (attacker.isPlayer) {
                    audio.playMineDrop()
                    emitHaptic(HapticKind.FIRE)
                    addFanBonus("MINE IEM POSÉE", 95)
                }
            }
            PowerUpType.GRAVITY_WELL -> {
                shockwavePos = Vec3(attacker.worldX, attacker.worldY + 0.85f, attacker.worldZ)
                shockwaveTimer = 0.78f
                shockwaveColor = floatArrayOf(0.49f, 0.30f, 1.0f)
                var pulled = 0
                for (r in racers) {
                    if (r.id == attacker.id || r.wreckTimer > 0f || r.phaseTimer > 0f || (r.isPlayer && isPlayerLockedOffline) || !sameTunnelVisibility(attacker, r)) continue
                    if (abs(r.totalDistance - attacker.totalDistance) < 52f * scale) {
                        val rPos = Vec3(r.worldX, r.worldY + 1.15f, r.worldZ)
                        arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, rPos.x, rPos.y, rPos.z, 0.49f, 0.30f, 1.0f, 0.60f, 0.60f))
                        if (isShielded(r)) {
                            deflectByShield(r)
                        } else {
                            val bvb = !config.isElimination && !attacker.isPlayer && !r.isPlayer
                            r.gravityTimer = maxOf(r.gravityTimer, if (bvb) 1.2f * scale else 4.0f * scale)
                            r.slowTimer = maxOf(r.slowTimer, if (bvb) 1.2f else 4.0f)
                            applyDamage(r, 22f * scale, pushLateral = (attacker.lateral - r.lateral) * 0.35f, isWall = false, isBotVsBot = bvb)
                            pulled++
                        }
                    }
                }
                if (attacker.isPlayer) {
                    shakeIntensity = maxOf(shakeIntensity, 0.62f)
                    audio.playBarge()
                    emitHaptic(HapticKind.FIRE)
                    addFanBonus(if (pulled > 0) "GRAVITÉ x$pulled" else "PUITS GRAV.", 210 * pulled.coerceAtLeast(0))
                }
            }
            PowerUpType.PHASE_SHIFT -> {
                attacker.phaseTimer = maxOf(attacker.phaseTimer, 4.2f * scale)
                attacker.shieldTimer = maxOf(attacker.shieldTimer, 4.2f * scale)
                attacker.freezeTimer = 0f
                attacker.powerCutTimer = 0f
                attacker.gravityTimer = 0f
                attacker.slowTimer = 0f
                attacker.stunTimer = 0f
                attacker.speedMs += 16f * scale
                spawnBurst(atkPos, floatArrayOf(0.52f, 1.0f, 1.0f), 16)
                shockwavePos = Vec3(attacker.worldX, attacker.worldY + 0.85f, attacker.worldZ)
                shockwaveTimer = 0.50f
                shockwaveColor = floatArrayOf(0.52f, 1.0f, 1.0f)
                if (attacker.isPlayer) {
                    audio.playNitro()
                    emitHaptic(HapticKind.NITRO)
                    addFanBonus("PHASE FANTÔME", 170)
                }
            }
            PowerUpType.CRYO_LOCK -> {
                // Complete 3.0s hard freeze — rival stops dead and cannot move or steer!
                val target = findStrictlyAlignedTarget(
                    attacker = attacker,
                    forward = isForward,
                    maxDist = 175f * scale,
                    maxLatDiff = 0.58f
                ) ?: racers
                    .filter { it.id != attacker.id && !it.finished && it.wreckTimer <= 0f && it.phaseTimer <= 0f && !(it.isPlayer && isPlayerLockedOffline) && sameTunnelVisibility(attacker, it) }
                    .filter { if (isForward) it.totalDistance > attacker.totalDistance else it.totalDistance < attacker.totalDistance }
                    .minByOrNull { abs(it.totalDistance - attacker.totalDistance) }
                if (target != null && abs(target.totalDistance - attacker.totalDistance) < 185f) {
                    val tPos = Vec3(target.worldX, target.worldY + 1.15f, target.worldZ)
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, tPos.x, tPos.y, tPos.z, 0.0f, 0.90f, 1.0f, 0.65f, 0.65f))
                    if (isShielded(target)) {
                        deflectByShield(target)
                    } else {
                        val bvb = !config.isElimination && !attacker.isPlayer && !target.isPlayer
                        spawnBurst(tPos, floatArrayOf(0.65f, 0.96f, 1.0f), 22)
                        target.freezeTimer = maxOf(target.freezeTimer, if (bvb) 0.9f else 3.0f)
                        target.nitroTimer = 0f
                        applyDamage(target, 28f * scale, pushLateral = 0f, isWall = false, isBotVsBot = bvb)
                        if (attacker.isPlayer) {
                            audio.playEmpShock()
                            emitHaptic(HapticKind.HIT)
                            addFanBonus("GEL TOTAL 3S !", 300)
                        }
                    }
                } else {
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, atkPos.x + fx * 55f, atkPos.y, atkPos.z + fz * 55f, 0.0f, 0.90f, 1.0f, 0.35f, 0.35f))
                    if (attacker.isPlayer) {
                        audio.playBolt()
                        emitHaptic(HapticKind.FIRE)
                    }
                }
            }
            PowerUpType.POWER_CUT -> {
                // 5.0s electrical blackout — rival loses balance and skids wildly!
                val target = findStrictlyAlignedTarget(
                    attacker = attacker,
                    forward = isForward,
                    maxDist = 175f * scale,
                    maxLatDiff = 0.60f
                ) ?: racers
                    .filter { it.id != attacker.id && !it.finished && it.wreckTimer <= 0f && it.phaseTimer <= 0f && !(it.isPlayer && isPlayerLockedOffline) && sameTunnelVisibility(attacker, it) }
                    .minByOrNull { abs(it.totalDistance - attacker.totalDistance) }
                if (target != null && abs(target.totalDistance - attacker.totalDistance) < 185f) {
                    val tPos = Vec3(target.worldX, target.worldY + 1.15f, target.worldZ)
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, tPos.x, tPos.y, tPos.z, 1.0f, 0.43f, 0.0f, 0.58f, 0.58f))
                    if (isShielded(target)) {
                        deflectByShield(target)
                    } else {
                        val bvb = !config.isElimination && !attacker.isPlayer && !target.isPlayer
                        spawnBurst(tPos, floatArrayOf(1.0f, 0.43f, 0.0f), 20)
                        target.powerCutTimer = maxOf(target.powerCutTimer, if (bvb) 1.5f else 5.0f)
                        target.nitroTimer = 0f
                        applyDamage(target, 26f * scale, pushLateral = if (Random.nextBoolean()) 0.45f else -0.45f, isWall = false, isBotVsBot = bvb)
                        if (attacker.isPlayer) {
                            audio.playEmpShock()
                            emitHaptic(HapticKind.HIT)
                            addFanBonus("PANNE ÉLEC 5S !", 320)
                        }
                    }
                } else {
                    arcBeams.add(ArcBeamEntity(atkPos.x, atkPos.y, atkPos.z, atkPos.x + fx * 50f, atkPos.y, atkPos.z + fz * 50f, 1.0f, 0.43f, 0.0f, 0.35f, 0.35f))
                    if (attacker.isPlayer) {
                        audio.playBolt()
                        emitHaptic(HapticKind.FIRE)
                    }
                }
            }
            PowerUpType.VOLT_STORM -> {
                // Chain lightning hitting up to 3 nearby rivals, spinning them & draining nitro!
                val victims = racers
                    .filter { it.id != attacker.id && !it.finished && it.wreckTimer <= 0f && it.phaseTimer <= 0f && !(it.isPlayer && isPlayerLockedOffline) && sameTunnelVisibility(attacker, it) }
                    .filter { abs(it.totalDistance - attacker.totalDistance) < 120f * scale }
                    .sortedBy { abs(it.totalDistance - attacker.totalDistance) }
                    .take(3)
                var prev = atkPos
                for (v in victims) {
                    val vPos = Vec3(v.worldX, v.worldY + 1.15f, v.worldZ)
                    arcBeams.add(ArcBeamEntity(prev.x, prev.y, prev.z, vPos.x, vPos.y, vPos.z, 1.0f, 0.92f, 0.23f, 0.55f, 0.55f))
                    if (isShielded(v)) {
                        deflectByShield(v)
                    } else {
                        val bvb = !config.isElimination && !attacker.isPlayer && !v.isPlayer
                        spawnBurst(vPos, floatArrayOf(1.0f, 0.92f, 0.23f), 14)
                        v.stunTimer = maxOf(v.stunTimer, if (bvb) 0.25f else 0.9f)
                        v.slowTimer = maxOf(v.slowTimer, if (bvb) 0.9f else 2.5f)
                        v.nitroTimer = 0f
                        applyDamage(v, 36f * scale, pushLateral = if (Random.nextBoolean()) 0.62f else -0.62f, isWall = false, isBotVsBot = bvb)
                    }
                    prev = vPos
                }
                shockwavePos = Vec3(attacker.worldX, attacker.worldY + 0.85f, attacker.worldZ)
                shockwaveTimer = 0.65f
                shockwaveColor = floatArrayOf(1.0f, 0.92f, 0.23f)
                if (attacker.isPlayer) {
                    shakeIntensity = maxOf(shakeIntensity, 0.78f)
                    audio.playEmpShock()
                    emitHaptic(HapticKind.HIT)
                    addFanBonus(if (victims.isNotEmpty()) "ORAGE x${victims.size} !" else "ORAGE VOLT", 260 * victims.size)
                }
            }
        }
    }

    fun swapActiveSlot() {
        synchronized(stateLock) {
            if (slots.size <= 1) return
            activeSlotIndex = (activeSlotIndex + 1) % slots.size
        }
    }

    fun selectSlot(index: Int) {
        synchronized(stateLock) {
            if (index !in slots.indices) return
            if (activeSlotIndex == index) triggerPowerUp(reverse = false)
            else activeSlotIndex = index
        }
    }

    fun findTargetAhead(source: RacerEntity): RacerEntity? =
        synchronized(stateLock) {
            findStrictlyAlignedTarget(source, forward = true, maxDist = 160f, maxLatDiff = 0.48f)
        }

    private fun branchMainProgressS(branch: BranchRoute, branchS: Float, worldX: Float, worldZ: Float): Float {
        val frac = (branchS / branch.totalLength.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val estMainS = modDist(branch.entryS - 18f + frac * (branch.mainSpanDist + 36f))
        return track.projectOntoTrack(worldX, worldZ, estMainS).s
    }

    private fun syncTotalDistToTrackS(currentTotalDist: Float, targetTrackS: Float): Float {
        val len = track.totalLength.coerceAtLeast(1f)
        val curMod = modDist(currentTotalDist)
        var delta = targetTrackS - curMod
        if (delta < -len * 0.5f) delta += len
        if (delta > len * 0.5f) delta -= len
        return (currentTotalDist + delta).coerceAtLeast(0f)
    }

    fun computePosition(target: RacerEntity): Int = synchronized(stateLock) {
        1 + racers.count { other ->
            if (other.id == target.id) false
            else if (target.finished && other.finished) {
                other.finishTimeMs in 1 until target.finishTimeMs
            } else {
                // Use exact synchronized progress distance (with tight 0.15m tie threshold so a car visually ahead ALWAYS ranks ahead!)
                other.totalDistance > target.totalDistance + 0.15f
            }
        }
    }

    fun snapshot(): RaceHudSnapshot = synchronized(stateLock) {
        val threat = mines.any { it.ownerId != player.id && it.totalDist > player.totalDistance + 2f && it.totalDist - player.totalDistance < 44f } ||
            projectiles.any { it.ownerId != player.id && abs(it.totalDist - player.totalDistance) < 52f && abs(it.lateral - player.lateral) < 0.55f } ||
            racers.any {
                !it.isPlayer && !it.finished && it.wreckTimer <= 0f && it.aiSlots.isNotEmpty() &&
                    (player.totalDistance - it.totalDistance) in 6f..42f && abs(it.lateral - player.lateral) < 0.45f
            }
        val minimap = racers.map { r ->
            val ratio = (modDist(r.totalDistance) / track.totalLength)
            val idx = (ratio * (track.minimapPoints.size - 1)).toInt().coerceIn(0, track.minimapPoints.lastIndex)
            val pt = track.minimapPoints[idx]
            Triple(pt.first, pt.second, r.isPlayer)
        }
        val pSample = track.sampleAtDistance(player.totalDistance)
        return RaceHudSnapshot(
            countdownValue = if (raceStarted) -1 else countdownTimer.toInt().coerceIn(0, 3),
            speedKmh = (player.speedMs * 3.6f).toInt(),
            position = computePosition(player),
            totalRacers = racers.size,
            lap = player.lap,
            totalLaps = config.laps,
            progressPct = ((player.totalDistance / (track.totalLength * config.laps).coerceAtLeast(1f)) * 100f).toInt().coerceIn(0, 100),
            integrityRatio = (player.integrity / player.maxIntegrity).coerceIn(0f, 1f),
            nitroActive = player.nitroTimer > 0f,
            shieldActive = player.shieldTimer > 0f,
            frozenActive = player.freezeTimer > 0f,
            powerCutActive = player.powerCutTimer > 0f,
            phaseActive = player.phaseTimer > 0f,
            driftActive = (driftHeld || brakeHeld) && abs(player.steeringInput) > 0.18f && player.speedMs > 16f,
            slipstreamActive = player.slipstreamActive,
            inTunnel = pSample.inTunnel,
            onBridge = pSample.onBridge,
            isWrecked = player.wreckTimer > 0f,
            slots = slots.toList(),
            activeSlotIndex = activeSlotIndex.coerceIn(0, (slots.size - 1).coerceAtLeast(0)),
            fanPopup = fanPopupText,
            fanScore = fanScore,
            driftScore = driftScore,
            takedowns = takedowns,
            elapsedMs = elapsedMs,
            bestLapMs = bestLapMs,
            lastLapMs = lastLapMs,
            isWetTrack = isWetTrack,
            isDesertTrack = isDesertTrack,
            overtakeActive = overtakeTimer > 0f,
            incomingThreat = threat,
            impactFlash = impactFlash,
            racersMinimap = minimap,
            reticles = latestReticles,
            nameTags = latestNameTags,
            paused = isPaused,
            finished = player.finished,
            finishCinematicTime = finishCinematicTime,
            isElimination = config.isElimination,
            eliminationCountdownSec = kotlin.math.ceil(eliminationTimer.toDouble()).toInt().coerceIn(0, 10),
            activeRacersCount = racers.count { !it.eliminated },
            eliminatedName = lastEliminatedName,
            playerEliminated = player.eliminated,
            botStickerSeq = botStickerSeq,
            botStickerSender = botStickerSender,
            botStickerId = botStickerId,
            outcome = outcome
        )
    }

    /** Called when internet fails to reconnect within 60 seconds during Career or Online races. */
    fun forfeitOffline() {
        synchronized(stateLock) {
            if (player.finished) return
            player.finished = true
            player.finishTimeMs = elapsedMs.coerceAtLeast(1500L)
            isPaused = false
            isPlayerLockedOffline = false
            val lastPos = racers.size.coerceAtLeast(1)
            val standings = buildStandings(forfeitedLast = true)
            outcome = RaceOutcome(
                position = lastPos,
                totalRacers = racers.size,
                raceTimeMs = elapsedMs.coerceAtLeast(1500L),
                fansEarned = 0,
                creditsEarned = 0,
                xpEarned = 0,
                takedowns = takedowns,
                driftScore = driftScore,
                config = config,
                standings = standings,
                forfeitedOffline = true
            )
        }
    }

    private fun updateAiSteering(r: RacerEntity, dt: Float) {
        val activeBranch = if (r.activeBranchId > 0) track.branches.firstOrNull { it.id == r.activeBranchId } else null
        if (activeBranch != null) {
            val lookSample = track.sampleBranchAtDistance(activeBranch, (r.branchS + 20f).coerceAtMost(activeBranch.totalLength))
            val targetPt = lookSample.pos + lookSample.right * (r.aiTargetLane * activeBranch.roadHalfWidth * 0.35f)
            val desiredYaw = atan2(targetPt.x - r.worldX, targetPt.z - r.worldZ)
            val angErr = wrapAngle(desiredYaw - r.headingRad)
            r.steeringInput += ((-angErr * 2.6f).coerceIn(-1f, 1f) - r.steeringInput) * (dt * 9.0f).coerceAtMost(1f)
            return
        }

        // Occasionally steer into an approaching real BranchRoute so rivals genuinely split & rejoin!
        val nearBranch = track.branches.firstOrNull { br ->
            val delta = br.entryS - r.lastTrackS
            delta in 2f..55f
        }
        if (nearBranch != null && r.aiWantsBranchId < 0 && Random.nextFloat() < 0.015f) {
            r.aiWantsBranchId = nearBranch.id
        }
        val targetPt: Vec3
        val lookDist = (18f + r.speedMs * 0.42f).coerceIn(18f, 36f)
        val lookSample = track.sampleAtDistance(r.lastTrackS + lookDist)
        if (nearBranch != null && r.aiWantsBranchId == nearBranch.id) {
            targetPt = nearBranch.samples[1].pos
        } else {
        // Grab power-up pods only when close to the racing line (or wider in Elimination), so rivals don't lose race pace chasing far pods
        val podMaxSlots = if (config.isElimination) 3 else 2
        val podLatTol = if (config.isElimination) 0.78f else 0.42f
        val huntPod = if (config.eventDef?.noPowerUps != true && r.aiSlots.size < podMaxSlots) {
            activeSpawns.firstOrNull { sp ->
                if (spawnCooldowns.containsKey(sp.id)) return@firstOrNull false
                var ds = sp.s - r.lastTrackS
                if (ds < -track.totalLength * 0.5f) ds += track.totalLength
                val tol = if (sp.type == PowerUpType.PLASMA_LANCE) 0.92f else podLatTol
                ds in 6f..52f && abs(sp.lane - r.lateral) < tol
            }
        } else null
        // Solo high-speed racing & strict anti-clumping: avoid sticking to ANY rival or rubbing doors!
        val sideBySide = racers.firstOrNull { other ->
            other.id != r.id && other.wreckTimer <= 0f &&
                abs(other.totalDistance - r.totalDistance) < 12f &&
                abs(other.lateral - r.lateral) < 0.56f
        }
        val aheadBlocker = racers.firstOrNull { other ->
            other.id != r.id && other.wreckTimer <= 0f &&
                (other.totalDistance - r.totalDistance) in 2.5f..36f &&
                abs(other.lateral - r.lateral) < 0.48f
        }
        r.aiLaneTimer -= dt
        if (sideBySide != null) {
            // Immediately repel laterally away from adjacent cars so bots NEVER clump or ram blindly
            val away = if (r.lateral >= sideBySide.lateral) 0.72f else -0.72f
            r.aiTargetLane = (r.lateral + away).coerceIn(-0.88f, 0.88f)
            r.aiLaneTimer = 0.45f
        } else if (aheadBlocker != null) {
            // Clean solo passing line with generous clearance
            r.aiTargetLane = if (aheadBlocker.lateral >= 0f) {
                (aheadBlocker.lateral - 0.78f).coerceIn(-0.88f, 0.88f)
            } else {
                (aheadBlocker.lateral + 0.78f).coerceIn(-0.88f, 0.88f)
            }
            r.aiLaneTimer = 0.55f
        } else if (huntPod != null) {
            r.aiTargetLane = huntPod.lane.coerceIn(-0.84f, 0.84f)
            r.aiLaneTimer = 0.35f
        } else if (r.aiLaneTimer <= 0f) {
            r.aiLaneTimer = when (r.aiPersonality) {
                AiPersonality.AGRESSIF -> 0.85f + Random.nextFloat() * 0.9f
                AiPersonality.RAPIDE -> 1.05f + Random.nextFloat() * 1.1f
                AiPersonality.TECHNIQUE -> 1.15f + Random.nextFloat() * 1.2f
                AiPersonality.PRUDENT -> 1.50f + Random.nextFloat() * 1.4f
                AiPersonality.EQUILIBRE -> 1.15f + Random.nextFloat() * 1.2f
            }
            val apexLane = (-lookSample.curvature * 1.25f).coerceIn(-0.78f, 0.78f)
            // No-power races: solo spread-out lines so everyone races cleanly for Top 3
            val soloSpread = if (config.eventDef?.noPowerUps == true) {
                ((r.id.hashCode() % 5) - 2) * 0.24f
            } else {
                (Random.nextFloat() - 0.5f) * 0.44f
            }
            r.aiTargetLane = when {
                abs(lookSample.curvature) > 0.12f -> apexLane
                r.aiPersonality == AiPersonality.PRUDENT -> apexLane * 0.6f
                else -> (apexLane + soloSpread).coerceIn(-0.82f, 0.82f)
            }
            // Occasional human-like corner overshoot (sometimes, not always — lets skilled Class D win on clean laps!)
            val mistakeChance = if (abs(lookSample.curvature) > 0.18f) 0.10f else 0.03f
            if (r.aiMistakeTimer <= 0f && r.aiMistakeCooldown <= 0f && Random.nextFloat() < mistakeChance) {
                r.aiMistakeTimer = 0.95f + Random.nextFloat() * 0.95f
                r.aiMistakeSeverity = 0.12f + Random.nextFloat() * 0.12f
                r.aiMistakeCooldown = 8.5f + Random.nextFloat() * 8.5f
                val driftWide = if (lookSample.curvature >= 0f) -0.48f else 0.48f
                r.aiTargetLane = (r.aiTargetLane + driftWide).coerceIn(-0.88f, 0.88f)
            }
        }
        // Keep AI strictly inside left or right carriageway when inside or approaching a double-road median!
        val laneSafe = if (lookSample.inDoubleRoad && !lookSample.onBridge && abs(r.aiTargetLane) < 0.42f) {
            if (r.aiTargetLane >= 0f) 0.52f else -0.52f
        } else {
            r.aiTargetLane
        }
        targetPt = lookSample.pos + lookSample.right * (laneSafe * track.roadHalfWidth)
        }
        val desiredYaw = atan2(targetPt.x - r.worldX, targetPt.z - r.worldZ)
        val angErr = wrapAngle(desiredYaw - r.headingRad)
        val targetSteer = (-angErr * 2.5f).coerceIn(-1f, 1f)
        r.steeringInput += (targetSteer - r.steeringInput) * (dt * 8.5f).coerceAtMost(1f)
    }

    /**
     * RACING-FIRST tactical AI (ZERO cheating!):
     * Rivals prioritize winning (speed/nitro/defense) and only fire offensive weapons opportunistically
     * on close rivals contesting position — with much longer cooldowns outside Elimination mode.
     */
    private fun updateAiCombat(r: RacerEntity, dt: Float) {
        if (!raceStarted || r.finished || r.wreckTimer > 0f) return
        if (r.aiSlots.isEmpty()) return
        r.aiAttackCooldown -= dt
        if (r.aiAttackCooldown > 0f) return

        val target = racers
            .filter { it.id != r.id && !it.finished && it.wreckTimer <= 0f && !(it.isPlayer && isPlayerLockedOffline) }
            .minByOrNull { abs(it.totalDistance - r.totalDistance) }
            ?: run {
                r.aiAttackCooldown = 1.5f
                return
            }

        val gapAhead = r.totalDistance - target.totalDistance // > 0 means attacker is ahead of target
        val latDiff = abs(r.lateral - target.lateral)

        // Prioritize speed & survival items first so rivals focus on winning the race!
        val utilityIdx = r.aiSlots.indexOfFirst { slot ->
            when (slot.type) {
                PowerUpType.HYPER_SURGE -> gapAhead < -6f || gapAhead in 2f..55f
                PowerUpType.REPAIR_KIT -> r.integrity < r.maxIntegrity * 0.65f
                PowerUpType.AEGIS_SHIELD -> r.shieldTimer <= 0f && (r.integrity < r.maxIntegrity * 0.80f || abs(gapAhead) < 28f)
                PowerUpType.PHASE_SHIFT -> r.integrity < r.maxIntegrity * 0.68f || abs(gapAhead) < 22f
                else -> false
            }
        }
        val offensiveIdx = if (utilityIdx < 0) {
            r.aiSlots.indexOfFirst { slot ->
                when (slot.type) {
                    PowerUpType.VORTEX_SLAM -> abs(gapAhead) < 20f
                    PowerUpType.MAGMA_TRAP, PowerUpType.SHOCK_MINE -> gapAhead in 6f..42f
                    PowerUpType.ARC_VOLT, PowerUpType.CRYO_PULSE -> gapAhead in -55f..-6f || gapAhead in 6f..40f
                    PowerUpType.PLASMA_LANCE -> abs(gapAhead) < 110f
                    PowerUpType.RAIL_STRIKE -> gapAhead in -85f..-6f || gapAhead in 6f..55f
                    PowerUpType.GRAVITY_WELL -> abs(gapAhead) < 30f
                    PowerUpType.CRYO_LOCK, PowerUpType.POWER_CUT -> gapAhead in -70f..-6f || gapAhead in 6f..45f
                    PowerUpType.VOLT_STORM -> abs(gapAhead) < 48f
                    else -> false
                }
            }
        } else -1

        val chosenIdx = if (utilityIdx >= 0) utilityIdx else offensiveIdx
        if (chosenIdx < 0) {
            r.aiAttackCooldown = if (config.isElimination) 0.55f else 1.15f
            return
        }
        val slot = r.aiSlots[chosenIdx]
        val isUtility = utilityIdx >= 0
        val fireReverse = slot.type.canFireRear && gapAhead > 6f
        fireWeapon(r, slot.type, reverse = fireReverse)
        if (slot.charges > 1) {
            r.aiSlots[chosenIdx] = slot.copy(charges = slot.charges - 1)
        } else {
            r.aiSlots.removeAt(chosenIdx)
        }
        // Tactical pacing: racing comes first! Offensive shots are infrequent outside Elimination mode.
        r.aiAttackCooldown = when {
            isUtility -> if (config.isElimination) 1.0f + Random.nextFloat() * 0.6f else 1.6f + Random.nextFloat() * 1.0f
            config.isElimination -> if (latDiff < 0.55f) 1.8f + Random.nextFloat() * 1.1f else 2.4f + Random.nextFloat() * 1.3f
            else -> 4.8f + Random.nextFloat() * 3.8f
        }
    }

    /**
     * SOLID 2-CIRCLE WORLD-SPACE ELASTIC COLLISION RESOLUTION:
     * Cars physically push apart, exchange momentum along the contact normal, and emit crisp metal sparks.
     * Never pass through or saturate solid orange!
     */
    private fun handleCarCollisions() {
        val bumperOffset = 1.18f
        val bumperRadius = 1.08f
        val minDist = bumperRadius * 2f
        val minDistSq = minDist * minDist
        val restitution = 0.35f

        for (i in racers.indices) {
            val a = racers[i]
            if (a.wreckTimer > 0f || a.phaseTimer > 0f) continue
            val afx = sin(a.headingRad); val afz = cos(a.headingRad)

            for (j in i + 1 until racers.size) {
                val b = racers[j]
                if (b.wreckTimer > 0f || b.phaseTimer > 0f) continue
                // Fast bounding-box pre-filter keeps 30-car grid collisions silky smooth
                if (abs(a.worldX - b.worldX) > 7.5f || abs(a.worldZ - b.worldZ) > 7.5f) continue
                val bfx = sin(b.headingRad); val bfz = cos(b.headingRad)

                var hitNx = 0f
                var hitNz = 0f
                var maxOverlap = 0f
                var contactX = 0f
                var contactZ = 0f

                for (sa in -1..1 step 2) {
                    val ax = a.worldX + afx * (bumperOffset * sa)
                    val az = a.worldZ + afz * (bumperOffset * sa)
                    for (sb in -1..1 step 2) {
                        val bx = b.worldX + bfx * (bumperOffset * sb)
                        val bz = b.worldZ + bfz * (bumperOffset * sb)
                        val dx = bx - ax
                        val dz = bz - az
                        val d2 = dx * dx + dz * dz
                        if (d2 < minDistSq) {
                            val d = sqrt(d2.coerceAtLeast(0.0001f))
                            val ov = minDist - d
                            if (ov > maxOverlap) {
                                maxOverlap = ov
                                hitNx = dx / d
                                hitNz = dz / d
                                contactX = (ax + bx) * 0.5f
                                contactZ = (az + bz) * 0.5f
                            }
                        }
                    }
                }

                if (maxOverlap > 0.001f) {
                    // Positional separation so cars stay strictly solid and never overlap
                    val sep = maxOverlap * 0.52f
                    if (!a.isRemoteOnline && !(a.isPlayer && isPlayerLockedOffline)) {
                        a.worldX -= hitNx * sep
                        a.worldZ -= hitNz * sep
                    }
                    if (!b.isRemoteOnline && !(b.isPlayer && isPlayerLockedOffline)) {
                        b.worldX += hitNx * sep
                        b.worldZ += hitNz * sep
                    }

                    // Elastic impulse velocity transfer along contact normal
                    val rvx = b.velX - a.velX
                    val rvz = b.velZ - a.velZ
                    val vn = rvx * hitNx + rvz * hitNz
                    if (vn < 0f) {
                        val impulse = -(1f + restitution) * vn * 0.5f
                        if (!a.isRemoteOnline && !isShielded(a)) {
                            a.velX -= hitNx * impulse
                            a.velZ -= hitNz * impulse
                            a.speedMs = sqrt(a.velX * a.velX + a.velZ * a.velZ)
                        }
                        if (!b.isRemoteOnline && !isShielded(b)) {
                            b.velX += hitNx * impulse
                            b.velZ += hitNz * impulse
                            b.speedMs = sqrt(b.velX * b.velX + b.velZ * b.velZ)
                        }

                        if (a.lastHitCooldown <= 0f && b.lastHitCooldown <= 0f && (-vn > 2.6f || a.nitroTimer > 0f || b.nitroTimer > 0f)) {
                            val aRam = a.nitroTimer > 0f
                            val bRam = b.nitroTimer > 0f
                            val relDmg = 1.8f + (-vn).coerceAtLeast(0f) * 0.16f
                            applyDamage(a, if (bRam) 28f else relDmg * 0.7f, pushLateral = if (bRam) -0.55f else 0f, isWall = !bRam)
                            applyDamage(b, if (aRam) 28f else relDmg, pushLateral = if (aRam) 0.55f else 0f, isWall = !aRam)
                            if (aRam || bRam) {
                                arcBeams.add(ArcBeamEntity(a.worldX, a.worldY + 1f, a.worldZ, b.worldX, b.worldY + 1f, b.worldZ, 1f, 0.90f, 0.16f, 0.28f, 0.28f))
                                if (a.isPlayer && aRam && !isShielded(b)) addFanBonus("IMPACT SURCHARGE !", 180)
                                if (b.isPlayer && bRam && !isShielded(a)) addFanBonus("IMPACT SURCHARGE !", 180)
                            }
                            a.lastHitCooldown = 0.55f
                            b.lastHitCooldown = 0.55f
                            spawnSparkBurst(Vec3(contactX, (a.worldY + b.worldY) * 0.5f + 0.65f, contactZ), if (aRam || bRam) 14 else 8)
                            if ((a.isPlayer && !isShielded(a)) || (b.isPlayer && !isShielded(b))) {
                                shakeIntensity = maxOf(shakeIntensity, if (aRam || bRam) 0.72f else ((-vn) * 0.04f).coerceIn(0.18f, 0.52f))
                                audio.playImpact(heavy = aRam || bRam || -vn > 14f)
                                emitHaptic(if (aRam || bRam) HapticKind.HIT else HapticKind.COLLISION)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val it = projectiles.iterator()
        var closestChasingPlayer = Float.MAX_VALUE
        while (it.hasNext()) {
            val pr = it.next()
            pr.life -= dt
            pr.totalDist += pr.speedMs * pr.dirSign * dt
            val prSample = track.sampleAtDistance(pr.totalDist)
            // Find or re-acquire valid target (respecting tunnel walls!)
            var target = pr.targetId?.let { tid -> racers.firstOrNull { r -> r.id == tid && !r.finished && r.wreckTimer <= 0f } }
            if (target == null && !pr.hasRetargeted) {
                val reacquired = racers
                    .filter {
                        it.id != pr.ownerId && !it.finished && it.wreckTimer <= 0f &&
                            it.activeBranchId == pr.activeBranchId &&
                            (if (pr.dirSign > 0f) it.totalDistance > pr.totalDist - 8f else it.totalDistance < pr.totalDist + 8f)
                    }
                    .minByOrNull { abs(it.totalDistance - pr.totalDist) }
                if (reacquired != null) {
                    target = reacquired
                    pr.targetId = reacquired.id
                    pr.hasRetargeted = true
                }
            }
            if (target != null) {
                // Slightly softer tracking rate (4.8f) makes incoming bolts genuinely dodgeable with crisp steering!
                pr.lateral += (target.lateral - pr.lateral) * (dt * 4.8f).coerceAtMost(1f)
                if (target.isPlayer && pr.ownerId != player.id && pr.type == PowerUpType.PLASMA_LANCE) {
                    val distToPlayer = abs(target.totalDistance - pr.totalDist)
                    if (distToPlayer < 140f) closestChasingPlayer = minOf(closestChasingPlayer, distToPlayer)
                }
            }
            // Detonate bolt harmlessly against tunnel/branch wall if it runs far outside lane bounds
            if (abs(pr.lateral) > 1.06f) {
                val wp = prSample.pos + prSample.right * (pr.lateral.coerceIn(-1f, 1f) * track.roadHalfWidth) + prSample.up * 1.1f
                spawnSparkBurst(wp, 10)
                it.remove()
                continue
            }
            var hit = false
            for (r in racers) {
                if (r.id == pr.ownerId || r.wreckTimer > 0f || r.phaseTimer > 0f) continue
                if (r.activeBranchId != pr.activeBranchId) continue
                val rInTunnel = if (r.activeBranchId > 0) true else track.sampleAtDistance(r.lastTrackS).inTunnel
                val prInTunnel = if (pr.activeBranchId > 0) true else prSample.inTunnel
                if (rInTunnel != prInTunnel && abs(r.totalDistance - pr.totalDist) > 18f) continue
                if (abs(r.totalDistance - pr.totalDist) < 6.2f && abs(r.lateral - pr.lateral) < 0.34f) {
                    val dmg = if (pr.type == PowerUpType.PLASMA_LANCE) 34f else 18f
                    if (isShielded(r)) {
                        deflectByShield(r)
                    } else {
                        val bvb = !config.isElimination && pr.ownerId != player.id && !r.isPlayer
                        r.burnTimer = maxOf(r.burnTimer, if (bvb) 0.8f else 2.0f)
                        spawnFireExplosion(Vec3(r.worldX, r.worldY + 0.9f, r.worldZ), scale = 0.85f)
                        applyDamage(r, dmg, pushLateral = (Random.nextFloat() - 0.5f) * 0.9f, isWall = false, isBotVsBot = bvb)
                        if (pr.ownerId == player.id) {
                            addFanBonus("IMPACT PLASMA !", 220)
                        }
                    }
                    hit = true
                    break
                }
            }
            if (hit || pr.life <= 0f) it.remove()
        }
        if (closestChasingPlayer < 140f && raceStarted && !player.finished) {
            val prox = (1f - closestChasingPlayer / 140f).coerceIn(0f, 1f)
            audio.playPlasmaPursuit(prox)
        }
    }

    private fun updateMines(dt: Float) {
        val it = mines.iterator()
        while (it.hasNext()) {
            val m = it.next()
            m.life -= dt
            var detonated = false
            for (r in racers) {
                if (r.wreckTimer > 0f || r.phaseTimer > 0f) continue
                if (r.id == m.ownerId && m.life > 25f) continue
                if (abs(r.totalDistance - m.totalDist) < 4.9f && abs(r.lateral - m.lateral) < 0.32f) {
                    if (isShielded(r)) {
                        deflectByShield(r)
                    } else if (m.type == PowerUpType.SHOCK_MINE) {
                        val bvb = !config.isElimination && m.ownerId != player.id && !r.isPlayer
                        r.stunTimer = maxOf(r.stunTimer, if (bvb) 0.30f else 1.15f)
                        r.slowTimer = maxOf(r.slowTimer, if (bvb) 0.90f else 2.6f)
                        spawnBurst(Vec3(r.worldX, r.worldY + 0.9f, r.worldZ), floatArrayOf(0.05f, 0.92f, 1.0f), 16)
                        applyDamage(r, 24f, pushLateral = (Random.nextFloat() - 0.5f) * 0.55f, isWall = false, isBotVsBot = bvb)
                        if (m.ownerId == player.id && !r.isPlayer) {
                            addFanBonus("PIÈGE IEM !", 230)
                        }
                    } else {
                        val bvb = !config.isElimination && m.ownerId != player.id && !r.isPlayer
                        r.burnTimer = maxOf(r.burnTimer, if (bvb) 1.0f else 2.8f)
                        spawnFireExplosion(Vec3(r.worldX, r.worldY + 0.85f, r.worldZ), scale = 1.0f)
                        applyDamage(r, 32f, pushLateral = (Random.nextFloat() - 0.5f) * 0.65f, isWall = false, isBotVsBot = bvb)
                        if (m.ownerId == player.id && !r.isPlayer) {
                            addFanBonus("BRÛLURE MAGMA !", 240)
                        }
                    }
                    detonated = true
                    break
                }
            }
            if (detonated || m.life <= 0f) it.remove()
        }
    }

    private fun updateArcBeams(dt: Float) {
        val it = arcBeams.iterator()
        while (it.hasNext()) {
            val ab = it.next()
            ab.life -= dt
            if (ab.life <= 0f) it.remove()
        }
    }

    private fun applyDamage(
        r: RacerEntity,
        amount: Float,
        pushLateral: Float,
        isWall: Boolean,
        isBotVsBot: Boolean = false
    ) {
        val p = Vec3(r.worldX, r.worldY + 0.9f, r.worldZ)
        if (isShielded(r)) {
            deflectByShield(r)
            return
        }
        val effectiveAmount = if (isBotVsBot && !isWall) amount * 0.45f else amount
        r.integrity = if (isBotVsBot && !isWall) {
            (r.integrity - effectiveAmount).coerceAtLeast(r.maxIntegrity * 0.22f)
        } else {
            (r.integrity - effectiveAmount).coerceAtLeast(0f)
        }
        // Progressive realistic body deformation & door detachment as integrity drops
        val hpRatio = (r.integrity / r.maxIntegrity.coerceAtLeast(1f)).coerceIn(0f, 1f)
        r.damageDeform = maxOf(r.damageDeform, (1f - hpRatio).coerceIn(0f, 1f))
        if (!r.leftDoorDetached && hpRatio < 0.58f) {
            r.leftDoorDetached = true
            r.leftDoorDetachedAtMs = elapsedMs
        }
        if (!r.rightDoorDetached && hpRatio < 0.36f) {
            r.rightDoorDetached = true
            r.rightDoorDetachedAtMs = elapsedMs
        }
        r.hitFlash = 1.0f
        r.damageWobble = (r.damageWobble + 0.85f).coerceAtMost(1.8f)
        if (!isWall) {
            r.slowTimer = maxOf(r.slowTimer, if (isBotVsBot) 0.70f else 1.45f)
            r.stunTimer = maxOf(r.stunTimer, if (isBotVsBot) 0.16f else 0.35f)
            val s = track.sampleAtDistance(r.lastTrackS)
            val flatRight = Vec3(s.right.x, 0f, s.right.z).normalized()
            val shoveM = pushLateral * (if (isBotVsBot) 2.6f else 4.5f)
            r.velX += flatRight.x * shoveM * 2.2f
            r.velZ += flatRight.z * shoveM * 2.2f
            r.worldX += flatRight.x * shoveM * 0.35f
            r.worldZ += flatRight.z * shoveM * 0.35f
            r.lateral = (r.lateral + pushLateral * (if (isBotVsBot) 0.55f else 1f)).coerceIn(-0.90f, 0.90f)
            shockwavePos = p
            shockwaveTimer = 0.36f
            shockwaveColor = floatArrayOf(1f, 0.32f, 0.12f)
            spawnBurst(p, floatArrayOf(1f, 0.45f, 0.12f), 14)
        }

        if (r.isPlayer) {
            if (!isWall) {
                shakeIntensity = maxOf(shakeIntensity, 0.65f)
                impactFlash = 0.65f
                audio.playImpact()
                emitHaptic(HapticKind.HIT)
            }
        }
        // TRUE FIERY EXPLOSION at 0 HP (layered fireballs, thick rising smoke, embers, tumble)!
        if (r.integrity <= 0f && r.wreckTimer <= 0f) {
            r.wreckTimer = 1.95f
            r.burnTimer = 2.2f
            r.wreckSpinSeed = if (Random.nextBoolean()) 1f else -1f
            spawnFireExplosion(p, scale = 1.45f)
            shockwavePos = p
            shockwaveTimer = 0.72f
            shockwaveColor = floatArrayOf(1f, 0.50f, 0.06f)
            if (r.isPlayer) {
                shakeIntensity = 1.0f
                impactFlash = 0.95f
                audio.playTakedown()
                emitHaptic(HapticKind.WRECK)
                addFanBonus("EXPLOSION !", 0)
            } else {
                takedowns++
                audio.playTakedown()
                emitHaptic(HapticKind.HIT)
                addFanBonus("EXPLOSION RIVALE !", 450)
            }
        }
    }

    private fun spawnFireExplosion(pos: Vec3, scale: Float = 1.0f) {
        val room = (340 - particles.size).coerceAtLeast(0)
        if (room <= 0) return
        val fireCount = minOf((22 * scale).toInt(), room / 2)
        val smokeCount = minOf((16 * scale).toInt(), room / 3)
        val sparkCount = minOf((18 * scale).toInt(), room - fireCount - smokeCount).coerceAtLeast(0)

        // Bright white-gold core + orange/red layered fireball puffs
        repeat(fireCount) { i ->
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = (1.5f + Random.nextFloat() * 8.5f) * scale
            val hot = i < fireCount / 3
            particles.add(
                ParticleEntity(
                    x = pos.x + (Random.nextFloat() - 0.5f) * 1.1f * scale,
                    y = pos.y + (Random.nextFloat() - 0.2f) * 0.9f * scale,
                    z = pos.z + (Random.nextFloat() - 0.5f) * 1.1f * scale,
                    vx = cos(ang) * spd,
                    vy = (1.8f + Random.nextFloat() * 6.0f) * scale,
                    vz = sin(ang) * spd,
                    r = 1.0f,
                    g = if (hot) 0.90f else 0.28f + Random.nextFloat() * 0.34f,
                    b = if (hot) 0.38f else 0.04f,
                    size = (1.1f + Random.nextFloat() * 0.95f) * scale,
                    life = 0.42f + Random.nextFloat() * 0.34f,
                    maxLife = 0.76f,
                    gravity = -2.2f,
                    kind = 1,
                    alpha = 0.95f,
                    growRate = 2.8f * scale
                )
            )
        }
        // Thick rising billowing dark charcoal smoke plumes
        repeat(smokeCount) {
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = (1.0f + Random.nextFloat() * 5.0f) * scale
            val shade = 0.10f + Random.nextFloat() * 0.14f
            particles.add(
                ParticleEntity(
                    x = pos.x + (Random.nextFloat() - 0.5f) * 1.5f * scale,
                    y = pos.y + 0.5f + Random.nextFloat() * 1.1f * scale,
                    z = pos.z + (Random.nextFloat() - 0.5f) * 1.5f * scale,
                    vx = cos(ang) * spd,
                    vy = (2.8f + Random.nextFloat() * 4.5f) * scale,
                    vz = sin(ang) * spd,
                    r = shade, g = shade, b = shade + 0.02f,
                    size = (1.6f + Random.nextFloat() * 1.1f) * scale,
                    life = 1.35f + Random.nextFloat() * 0.75f,
                    maxLife = 2.1f,
                    gravity = -1.6f,
                    kind = 0,
                    alpha = 0.68f,
                    growRate = 2.6f * scale
                )
            )
        }
        // Incandescent flying metal debris sparks
        repeat(sparkCount) {
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = (7f + Random.nextFloat() * 16f) * scale
            particles.add(
                ParticleEntity(
                    x = pos.x, y = pos.y + 0.4f, z = pos.z,
                    vx = cos(ang) * spd,
                    vy = (4f + Random.nextFloat() * 10f) * scale,
                    vz = sin(ang) * spd,
                    r = 1.0f, g = 0.76f + Random.nextFloat() * 0.22f, b = 0.18f,
                    size = 0.26f * scale,
                    life = 0.42f + Random.nextFloat() * 0.30f,
                    maxLife = 0.72f,
                    gravity = 16f,
                    kind = 2,
                    alpha = 0.98f,
                    growRate = 0f
                )
            )
        }
    }

    private fun spawnSurfaceSpray(r: RacerEntity, cr: Float, cg: Float, cb: Float, alpha: Float) {
        val fx = sin(r.headingRad)
        val fz = cos(r.headingRad)
        val rx = -cos(r.headingRad)
        val rz = sin(r.headingRad)
        val side = if (Random.nextBoolean()) -0.95f else 0.95f
        particles.add(
            ParticleEntity(
                x = r.worldX - fx * 1.65f + rx * side,
                y = r.worldY + 0.16f,
                z = r.worldZ - fz * 1.65f + rz * side,
                vx = -fx * 3.8f + rx * side * 1.1f + (Random.nextFloat() - 0.5f) * 1.0f,
                vy = 0.75f + Random.nextFloat() * 0.85f,
                vz = -fz * 3.8f + rz * side * 1.1f + (Random.nextFloat() - 0.5f) * 1.0f,
                r = cr, g = cg, b = cb,
                size = 0.65f + Random.nextFloat() * 0.45f,
                life = 0.34f + Random.nextFloat() * 0.22f,
                maxLife = 0.56f,
                gravity = 1.6f,
                kind = 0,
                alpha = alpha,
                growRate = 2.0f
            )
        )
    }

    /** Realistic billowing turquoise/white sea-water splash bursts thrown upward & outward when wheels hit Coral Beach surf. */
    private fun spawnBeachWaterSplash(r: RacerEntity, depthFrac: Float) {
        val room = (325 - particles.size).coerceAtLeast(0)
        val count = (2 + (depthFrac * 3f).toInt()).coerceAtMost(room)
        if (count <= 0) return
        val fx = sin(r.headingRad)
        val fz = cos(r.headingRad)
        val rx = -cos(r.headingRad)
        val rz = sin(r.headingRad)
        val speedScale = (r.speedMs / 45f).coerceIn(0.45f, 1.55f)
        repeat(count) { i ->
            val side = if (i % 2 == 0) 1.05f else -0.65f
            val isFoam = i % 2 == 0
            particles.add(
                ParticleEntity(
                    x = r.worldX + fx * (Random.nextFloat() * 1.4f - 0.6f) + rx * side,
                    y = r.worldY + 0.16f,
                    z = r.worldZ + fz * (Random.nextFloat() * 1.4f - 0.6f) + rz * side,
                    vx = rx * (side * (3.2f + Random.nextFloat() * 3.8f) * speedScale) - fx * (2.5f + Random.nextFloat() * 2.5f),
                    vy = (4.2f + Random.nextFloat() * 4.8f) * speedScale,
                    vz = rz * (side * (3.2f + Random.nextFloat() * 3.8f) * speedScale) - fz * (2.5f + Random.nextFloat() * 2.5f),
                    r = if (isFoam) 0.96f else 0.24f,
                    g = if (isFoam) 0.99f else 0.86f,
                    b = 1.0f,
                    size = (if (isFoam) 0.56f else 0.42f) + Random.nextFloat() * 0.28f,
                    life = 0.52f + Random.nextFloat() * 0.28f,
                    maxLife = 0.78f,
                    gravity = 11.5f,
                    kind = if (isFoam) 0 else 2,
                    alpha = if (isFoam) 0.78f else 0.68f,
                    growRate = 2.4f
                )
            )
        }
    }

    private fun spawnTireSmoke(r: RacerEntity) {
        if (particles.size > 165) return
        val fx = sin(r.headingRad)
        val fz = cos(r.headingRad)
        val rx = -cos(r.headingRad)
        val rz = sin(r.headingRad)
        val side = if (Random.nextBoolean()) 0.78f else -0.78f
        particles.add(
            ParticleEntity(
                x = r.worldX - fx * 1.45f + rx * side,
                y = r.worldY + 0.18f,
                z = r.worldZ - fz * 1.45f + rz * side,
                vx = (Random.nextFloat() - 0.5f) * 0.8f,
                vy = 0.65f + Random.nextFloat() * 0.5f,
                vz = (Random.nextFloat() - 0.5f) * 0.8f,
                r = 0.76f, g = 0.78f, b = 0.82f,
                size = 0.42f,
                life = 0.48f,
                maxLife = 0.48f,
                gravity = -0.8f,
                kind = 0,
                alpha = 0.26f,
                growRate = 1.65f
            )
        )
    }

    private fun spawnWheelSpark(r: RacerEntity, cr: Float, cg: Float, cb: Float) {
        if (particles.size > 180) return
        val fx = sin(r.headingRad)
        val fz = cos(r.headingRad)
        val rx = -cos(r.headingRad)
        val rz = sin(r.headingRad)
        val side = if (r.steeringInput > 0) -0.95f else 0.95f
        particles.add(
            ParticleEntity(
                x = r.worldX - fx * 1.35f + rx * side,
                y = r.worldY + 0.22f,
                z = r.worldZ - fz * 1.35f + rz * side,
                vx = -fx * 5f + (Random.nextFloat() - 0.5f) * 4f,
                vy = 1.2f + Random.nextFloat() * 2.5f,
                vz = -fz * 5f + (Random.nextFloat() - 0.5f) * 4f,
                r = cr, g = cg, b = cb,
                size = 0.18f,
                life = 0.22f,
                maxLife = 0.22f,
                gravity = 12f,
                kind = 2,
                alpha = 0.92f,
                growRate = 0f
            )
        )
    }

    private fun spawnSparkBurst(pos: Vec3, count: Int) {
        val room = (180 - particles.size).coerceAtLeast(0)
        repeat(minOf(count, room)) {
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = 4f + Random.nextFloat() * 11f
            particles.add(
                ParticleEntity(
                    x = pos.x, y = pos.y, z = pos.z,
                    vx = cos(ang) * spd,
                    vy = 1.5f + Random.nextFloat() * 5.5f,
                    vz = sin(ang) * spd,
                    r = 1.0f, g = 0.80f + Random.nextFloat() * 0.18f, b = 0.25f,
                    size = 0.19f,
                    life = 0.24f,
                    maxLife = 0.24f,
                    gravity = 14f,
                    kind = 2,
                    alpha = 0.95f,
                    growRate = 0f
                )
            )
        }
    }

    private fun spawnBurst(pos: Vec3, rgb: FloatArray, count: Int) {
        val room = (185 - particles.size).coerceAtLeast(0)
        repeat(minOf(count, room)) { idx ->
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = 2.5f + Random.nextFloat() * 9.5f
            val isSpark = idx % 2 == 0
            particles.add(
                ParticleEntity(
                    x = pos.x, y = pos.y, z = pos.z,
                    vx = cos(ang) * spd,
                    vy = 1.5f + Random.nextFloat() * 6.5f,
                    vz = sin(ang) * spd,
                    r = rgb[0], g = rgb[1], b = rgb[2],
                    size = if (isSpark) 0.22f else 0.56f,
                    life = if (isSpark) 0.26f else 0.45f,
                    maxLife = if (isSpark) 0.26f else 0.45f,
                    gravity = if (isSpark) 12f else -1.5f,
                    kind = if (isSpark) 2 else 1,
                    alpha = if (isSpark) 0.92f else 0.55f,
                    growRate = if (isSpark) 0f else 1.2f
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) {
                it.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                p.vy -= p.gravity * dt
                if (p.growRate > 0f) p.size += p.growRate * dt
            }
        }
    }

    private fun addFanBonus(label: String, pts: Int) {
        fanScore += pts
        fanPopupText = if (pts > 0) "$label +$pts" else label
        fanPopupTimer = 1.6f
    }

    private fun modDist(d: Float): Float {
        var m = d % track.totalLength
        if (m < 0f) m += track.totalLength
        return m
    }

    fun liveStandings(): List<RaceStandingEntry> = synchronized(stateLock) {
        buildStandings(forfeitedLast = false)
    }

    private fun buildStandings(forfeitedLast: Boolean = false): List<RaceStandingEntry> {
        val ordered = racers.sortedWith { a, b ->
            when {
                forfeitedLast && a.isPlayer -> 1
                forfeitedLast && b.isPlayer -> -1
                a.finished && b.finished -> a.finishTimeMs.compareTo(b.finishTimeMs)
                a.finished -> -1
                b.finished -> 1
                else -> b.totalDistance.compareTo(a.totalDistance)
            }
        }
        val totalRaceDist = (track.totalLength * config.laps.coerceAtLeast(1)).coerceAtLeast(500f)
        val leaderFinishTime = ordered.firstOrNull { it.finished && it.finishTimeMs > 0L }?.finishTimeMs ?: 0L
        return ordered.mapIndexed { idx, r ->
            val carName = GameCatalog.carById(r.carModelId).name
            val isActuallyFinished = r.finished && r.finishTimeMs > 0L
            val tMs = if (isActuallyFinished) {
                r.finishTimeMs
            } else if (elapsedMs > 1000L && r.totalDistance > 5f) {
                val remDist = (totalRaceDist - r.totalDistance).coerceAtLeast(0f)
                val estSpeed = maxOf(r.speedMs.coerceAtLeast(0f), (r.totalDistance / (elapsedMs / 1000f)).coerceAtLeast(32f))
                (elapsedMs + ((remDist / estSpeed) * 1000f).toLong()).coerceAtLeast(elapsedMs)
            } else {
                0L
            }
            val gapMs = if (idx == 0 || tMs <= 0L || leaderFinishTime <= 0L) 0L else {
                (tMs - leaderFinishTime).coerceAtLeast(0L)
            }
            RaceStandingEntry(
                position = idx + 1,
                name = r.name,
                carName = carName,
                isPlayer = r.isPlayer,
                timeMs = tMs,
                gapMs = gapMs,
                finished = isActuallyFinished
            )
        }
    }

    private fun buildOutcome(pos: Int): RaceOutcome {
        val ev = config.eventDef
        val isQuickRace = ev == null && config.onlineRoomId == null && !config.isFriendlyRace
        val posBonus = when (pos) {
            1 -> 1.0f
            2 -> 0.72f
            3 -> 0.52f
            4, 5 -> 0.36f
            else -> 0.22f
        }
        // Balanced rewarding economy: ~20 wins lets the player purchase their 2nd car (12,000 CR) without endless grinding
        val baseCredits = when {
            ev != null -> ev.rewardCredits
            config.onlineRoomId != null && !config.isFriendlyRace -> 780
            config.isFriendlyRace -> 240
            else -> 580
        }
        val baseFans = when {
            ev != null -> ev.rewardFans
            config.onlineRoomId != null && !config.isFriendlyRace -> 260
            config.isFriendlyRace -> 65
            else -> 65
        }
        val baseXp = when {
            ev != null -> ev.rewardXp
            config.onlineRoomId != null && !config.isFriendlyRace -> 210
            config.isFriendlyRace -> 70
            else -> 75
        }
        val tdBonus = if (isQuickRace) takedowns * 40 else takedowns * 65
        return RaceOutcome(
            position = pos,
            totalRacers = racers.size,
            raceTimeMs = elapsedMs.coerceAtLeast(1500L),
            fansEarned = (baseFans * posBonus).toInt() + (fanScore / 6),
            creditsEarned = (baseCredits * posBonus).toInt() + tdBonus,
            xpEarned = (baseXp * posBonus).toInt(),
            takedowns = takedowns,
            driftScore = driftScore,
            config = config,
            standings = buildStandings(forfeitedLast = false),
            forfeitedOffline = false
        )
    }

    private fun Long.toRgb(): FloatArray = floatArrayOf(
        ((this shr 16) and 0xFF) / 255f,
        ((this shr 8) and 0xFF) / 255f,
        (this and 0xFF) / 255f
    )

    companion object {
        /**
         * Relentless fair AI pace multiplier:
         * - NEVER brakes down to wait for the player when AI earns a lead (if you cruise or lack a good car/powers, you lose!).
         * - NEVER exceeds 1.00f so rivals never magically double speed to teleport past a maxed player.
         */
        internal fun computeAiSpeedMultiplier(aiSkill: Float, gapBehindPlayer: Float): Float {
            val cappedSkill = aiSkill.coerceIn(0.76f, 1.02f)
            return when {
                gapBehindPlayer > 65f -> (cappedSkill + 0.02f).coerceAtMost(1.02f)
                else -> cappedSkill
            }
        }
    }
}
