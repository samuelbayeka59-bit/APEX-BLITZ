package com.example.game

import com.example.data.GameCatalog
import com.example.data.OnlineRacer
import com.example.data.PowerUpType
import com.example.data.RaceConfig
import com.example.data.RaceOutcome
import com.example.data.RaceStandingEntry
import com.example.data.RacerNameGenerator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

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
    var finishTimeMs: Long = 0L

    // Damage & wreck state
    var hitFlash: Float = 0f
    var wreckTimer: Float = 0f
    var damageWobble: Float = 0f
    var lastHitCooldown: Float = 0f

    // Power-up status
    var nitroTimer: Float = 0f
    var shieldTimer: Float = 0f
    var stunTimer: Float = 0f
    var slowTimer: Float = 0f
    var bargeFlash: Float = 0f
    var slipstreamActive: Boolean = false
    var brakingNow: Boolean = false
    var wheelSpinRad: Float = 0f

    // Remote interpolation targets
    var remoteTargetDist: Float = 0f
    var remoteTargetLateral: Float = 0f
    var remoteTargetSpeed: Float = 0f

    // AI parameters
    var aiTargetLane: Float = 0f
    var aiLaneTimer: Float = 1.5f
    var aiSkill: Float = 1f
    var aiAttackCooldown: Float = 3.0f + Random.nextFloat() * 4.5f
    var aiWantsBranchId: Int = -1
}

class ProjectileEntity(
    val ownerId: String,
    val type: PowerUpType,
    var totalDist: Float,
    var lateral: Float,
    var dirSign: Float,
    var speedMs: Float,
    var life: Float,
    var targetId: String? = null
)

class MineEntity(
    val ownerId: String,
    val type: PowerUpType,
    val totalDist: Float,
    val lateral: Float,
    var life: Float
)

class ParticleEntity(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var r: Float, var g: Float, var b: Float,
    var size: Float,
    var life: Float,
    var maxLife: Float,
    var gravity: Float = 14f,
    var kind: Int = 0, // 0 = soft wispy smoke, 1 = fiery ember/glow, 2 = bright spark streak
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
    val isRemote: Boolean
)

data class RaceHudSnapshot(
    val countdownValue: Int = 3,
    val speedKmh: Int = 0,
    val position: Int = 1,
    val totalRacers: Int = 10,
    val lap: Int = 1,
    val totalLaps: Int = 2,
    val integrityRatio: Float = 1f,
    val nitroActive: Boolean = false,
    val shieldActive: Boolean = false,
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
    val incomingThreat: Boolean = false,
    val wrongWay: Boolean = false,
    val impactFlash: Float = 0f,
    val racersMinimap: List<Triple<Float, Float, Boolean>> = emptyList(),
    val reticles: List<TargetReticleHud> = emptyList(),
    val nameTags: List<NameTagHud> = emptyList(),
    val paused: Boolean = false,
    val finished: Boolean = false,
    val outcome: RaceOutcome? = null
)

class RaceEngine(
    val config: RaceConfig,
    private val track: TrackGeometry,
    private val audio: AudioEngine,
    private val playerUid: String
) {
    val racers = ArrayList<RacerEntity>()
    val projectiles = ArrayList<ProjectileEntity>()
    val mines = ArrayList<MineEntity>()
    val particles = ArrayList<ParticleEntity>()
    val spawnCooldowns = HashMap<Int, Float>()
    val destroyedProps = HashSet<Int>()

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
    var countdownTimer: Float = 3.2f
    private var lastCountdownBeep: Int = 4
    var raceStarted: Boolean = false
    var worldTime: Float = 0f
    var shakeIntensity: Float = 0f
    var impactFlash: Float = 0f
    var shockwaveTimer: Float = 0f
    var shockwavePos: Vec3 = Vec3(0f, 0f, 0f)
    var shockwaveColor: FloatArray = floatArrayOf(1f, 0.62f, 0f)

    // Scoring
    var fanScore: Int = 0
    var driftScore: Int = 0
    var driftComboBuffer: Float = 0f
    var takedowns: Int = 0
    var fanPopupText: String? = null
    private var fanPopupTimer: Float = 0f
    private var slipstreamCharge: Float = 0f

    @Volatile var latestReticles: List<TargetReticleHud> = emptyList()
    @Volatile var latestNameTags: List<NameTagHud> = emptyList()

    var outcome: RaceOutcome? = null
        private set

    init {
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
                // World online matchmaking: use the exact pre-assigned seats (real + 10k-name seamless rivals)
                config.preAssignedRivals.take(9).forEachIndexed { i, seat ->
                    val spec = GameCatalog.carById(seat.carModelId)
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
                        liveryIndex = (i % 3) + 1,
                        maxSpeedMs = 29f + (spec.baseSpeed * 0.33f).coerceIn(11f, 34f),
                        accelRate = 3.8f + (spec.baseAccel * 0.046f),
                        gripFactor = 2.80f,
                        maxIntegrity = 210f
                    )
                    val row = (i + 1) / 2
                    val col = when (i % 3) {
                        0 -> -0.52f
                        1 -> 0.52f
                        else -> 0.0f
                    }
                    ent.totalDistance = 11f + row * 8.2f
                    ent.lateral = col
                    ent.aiTargetLane = col
                    ent.aiSkill = 0.86f + i * 0.019f
                    placeOnTrackWorld(ent)
                    racers.add(ent)
                }
            } else {
                // Quick Race & Career: exactly 10 fixed AI names + diverse cars from ALL 50 models!
                val aiCount = (config.totalRacersCount.coerceIn(2, 10) - 1)
                val fixedNames = RacerNameGenerator.fixedAiNames
                val seedBase = (config.trackId.ordinal * 7 + (config.eventDef?.id?.hashCode() ?: 3)).let { abs(it) }
                for (i in 0 until aiCount) {
                    val model = rivalPool[(seedBase + i * 5) % rivalPool.size]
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
                        liveryIndex = (i % 3) + 1,
                        maxSpeedMs = player.maxSpeedMs * (0.88f + i * 0.018f),
                        accelRate = player.accelRate * (0.90f + i * 0.015f),
                        gripFactor = 2.65f,
                        maxIntegrity = 210f
                    )
                    val row = (i + 1) / 2
                    val col = when (i % 3) {
                        0 -> -0.52f
                        1 -> 0.52f
                        else -> 0.0f
                    }
                    ent.totalDistance = 11f + row * 8.2f
                    ent.lateral = col
                    ent.aiTargetLane = col
                    ent.aiSkill = 0.86f + i * 0.019f
                    placeOnTrackWorld(ent)
                    racers.add(ent)
                }
            }
        }
    }

    private fun placeOnTrackWorld(r: RacerEntity) {
        val s = track.sampleAtDistance(r.totalDistance)
        val latMeters = (r.lateral * track.roadHalfWidth).coerceIn(-track.roadHalfWidth, track.roadHalfWidth)
        val p = s.pos + s.right * latMeters
        r.worldX = p.x
        r.worldZ = p.z
        r.worldY = p.y
        r.worldPitchRad = kotlin.math.asin(s.forward.y.coerceIn(-0.62f, 0.62f))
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

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI.toFloat()) r -= (2f * PI.toFloat())
        while (r < -PI.toFloat()) r += (2f * PI.toFloat())
        return r
    }

    /** Replaces AI bots with real remote humans from Firestore while keeping the grid at exactly 10 racers. */
    fun syncRemoteRacers(remoteList: List<OnlineRacer>) {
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

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        if (isPaused) {
            audio.updateEngine(0f, false, false, false, paused = true)
            return
        }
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
            }
            if (countdownTimer <= 0f) raceStarted = true
            updateParticles(dt)
            audio.updateEngine(0.05f, false, false, false, paused = false)
            return
        }

        if (!player.finished) elapsedMs += (dt * 1000f).toLong()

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

            if (r.isRemoteOnline) {
                r.totalDistance += (r.remoteTargetDist - r.totalDistance) * (dt * 8f).coerceAtMost(1f)
                r.lateral += (r.remoteTargetLateral - r.lateral) * (dt * 8f).coerceAtMost(1f)
                r.speedMs += (r.remoteTargetSpeed - r.speedMs) * (dt * 8f).coerceAtMost(1f)
                placeOnTrackWorld(r)
                r.wheelSpinRad += (r.speedMs * dt) / 0.37f
                r.lap = (1 + (r.totalDistance / track.totalLength).toInt()).coerceIn(1, config.laps)
                if (r.shieldTimer > 0f) r.shieldTimer -= dt
                continue
            }

            // When player loses connection, ONLY the player car halts; all rivals keep racing ahead!
            if (r.isPlayer && isPlayerLockedOffline) {
                r.speedMs = (r.speedMs * (1f - dt * 4f).coerceAtLeast(0f)).let { if (it < 0.25f) 0f else it }
                r.steeringInput *= (1f - dt * 6f).coerceAtLeast(0f)
                r.driftSlip = 0f
                r.wheelSpinRad += (r.speedMs * dt) / 0.37f
                r.brakingNow = r.speedMs > 1f
                audio.updateEngine(0f, false, false, false, paused = true)
                continue
            }

            // Wrecked respawn cooldown!
            if (r.wreckTimer > 0f) {
                r.wreckTimer -= dt
                r.speedMs *= (1f - dt * 5f).coerceAtLeast(0f)
                r.wheelSpinRad += (r.speedMs * dt) / 0.37f
                if (r.wreckTimer <= 0f) {
                    r.integrity = r.maxIntegrity * 0.65f
                    r.shieldTimer = 2.2f
                    r.speedMs = 14f
                    r.lateral = 0f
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
            if (r.bargeFlash > 0f) r.bargeFlash = (r.bargeFlash - dt).coerceAtLeast(0f)
            r.brakingNow = false

            val isDriftingNow: Boolean
            val playerBrakingInput = r.isPlayer && (brakeHeld || driftHeld)
            if (r.isPlayer) {
                val targetSteer = when {
                    useTiltControls -> tiltSteerValue.coerceIn(-1f, 1f)
                    useJoystickControls -> joystickSteerValue.coerceIn(-1f, 1f)
                    else -> (if (steerRightHeld) 1f else 0f) - (if (steerLeftHeld) 1f else 0f)
                }
                // Crisp manual steering wheel response (returns cleanly to 0 when released!)
                val steerResp = if (abs(targetSteer) > 0.05f) 9.5f else 11.5f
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
            if (r.slipstreamActive) targetMax *= 1.11f
            if (r.slowTimer > 0f) targetMax *= 0.64f
            if (r.stunTimer > 0f) targetMax *= 0.35f
            if (!r.isPlayer && !r.finished && !isPlayerLockedOffline) {
                val gap = player.totalDistance - r.totalDistance
                targetMax *= when {
                    gap > 85f -> 1.16f
                    gap < -95f -> 0.86f
                    else -> r.aiSkill
                }
            } else if (!r.isPlayer && !r.finished && isPlayerLockedOffline) {
                // Keep racing at full natural pace while the disconnected player waits!
                targetMax *= r.aiSkill.coerceAtLeast(0.95f)
            }
            if (r.finished) targetMax *= 0.45f

            val accelMult = if (r.nitroTimer > 0f) 1.55f else if (r.slipstreamActive) 1.18f else 1.0f
            val playerWantsAccel = !r.isPlayer || (!r.finished && (throttleHeld || r.nitroTimer > 0f))
            val brakeDecel = if (r.isPlayer && playerBrakingInput && abs(r.steeringInput) < 0.22f) 22f else 0f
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

            // TRUE WORLD-SPACE BICYCLE STEERING PHYSICS (Zero auto-following of track curves!)
            val maxSteerAngle = 0.44f
            val speedDamp = 1f + (r.speedMs / 62f)
            val effMaxSteer = (maxSteerAngle / speedDamp) * (r.gripFactor / 2.6f).coerceIn(0.85f, 1.25f)
            r.steerAngleRad = r.steeringInput * effMaxSteer

            // Bicycle model yaw rate: positive steeringInput = RIGHT = decreases headingRad in OpenGL coords
            // (TrackGeometry.baseRight = forward x up = (-cos(h), 0, sin(h))!)
            val wheelbaseM = 2.85f
            val yawRate = if (r.speedMs > 0.3f) {
                val rawRate = (r.speedMs / wheelbaseM) * tan(r.steerAngleRad)
                val driftBoost = if (isDriftingNow) 1.32f else 1.0f
                (rawRate * driftBoost).coerceIn(-1.95f, 1.95f)
            } else 0f
            r.headingRad = wrapAngle(r.headingRad - yawRate * dt)

            val fwdX = sin(r.headingRad)
            val fwdZ = cos(r.headingRad)
            val rightX = -cos(r.headingRad)
            val rightZ = sin(r.headingRad)

            // Forward drive + high lateral tire grip so car genuinely steers on asphalt instead of sliding!
            val targetVx = fwdX * r.speedMs
            val targetVz = fwdZ * r.speedMs
            val vFwd = r.velX * fwdX + r.velZ * fwdZ
            val vLat = r.velX * rightX + r.velZ * rightZ
            val gripRate = if (isDriftingNow) 3.8f else (11.5f * (r.gripFactor / 2.6f))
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

            var playerScraping = false
            val activeBranch = if (r.activeBranchId > 0) track.branches.firstOrNull { it.id == r.activeBranchId } else null

            if (activeBranch != null) {
                val bp = track.projectOntoBranch(activeBranch, r.worldX, r.worldZ)
                val dsBr = bp.s - r.branchS
                r.branchS = bp.s
                // Progress along main lap scales cleanly with the span this branch bypasses!
                r.totalDistance += (dsBr / activeBranch.totalLength.coerceAtLeast(1f)) * activeBranch.mainSpanDist
                r.lastTrackS = modDist(activeBranch.entryS + (bp.s / activeBranch.totalLength.coerceAtLeast(1f)) * activeBranch.mainSpanDist)
                val clampedLatB = bp.lateralMeters.coerceIn(-activeBranch.roadHalfWidth, activeBranch.roadHalfWidth)
                r.worldY = bp.sample.pos.y + bp.sample.right.y * clampedLatB
                r.worldPitchRad = kotlin.math.asin(bp.sample.forward.y.coerceIn(-0.62f, 0.62f))
                r.worldBankRad = 0f
                r.lateral = bp.lateralNorm.coerceIn(-1.2f, 1.2f)

                val wallLimB = activeBranch.roadHalfWidth - 1.10f
                if (abs(bp.lateralMeters) > wallLimB) {
                    val bFrac = (bp.s / activeBranch.totalLength.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val openSide = (bFrac < 0.14f || bFrac > 0.86f) &&
                        ((bp.lateralMeters > 0f && activeBranch.sideSign < 0) || (bp.lateralMeters < 0f && activeBranch.sideSign > 0))
                    if (!openSide) {
                        val sideSign = if (bp.lateralMeters > 0f) 1f else -1f
                        val flatRight = Vec3(bp.sample.right.x, 0f, bp.sample.right.z).normalized()
                        val flatFwd = Vec3(bp.sample.forward.x, 0f, bp.sample.forward.z).normalized()
                        val pen = abs(bp.lateralMeters) - wallLimB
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

                // Exit merge back onto main road!
                if (bp.s >= activeBranch.totalLength - 18f) {
                    r.activeBranchId = -1
                    r.branchS = 0f
                    r.aiWantsBranchId = -1
                    r.lastTrackS = activeBranch.exitS
                    r.prevMainLatSign = activeBranch.sideSign.toFloat()
                    if (r.isPlayer) addFanBonus("RETOUR ROUTE", 60)
                }
            } else {
                // Project true world (x, z) back onto main track centerline
                val proj = track.projectOntoTrack(r.worldX, r.worldZ, r.lastTrackS)
                var ds = proj.s - r.lastTrackS
                if (ds < -track.totalLength * 0.5f) ds += track.totalLength
                if (ds > track.totalLength * 0.5f) ds -= track.totalLength
                r.totalDistance += ds
                r.lastTrackS = proj.s
                val clampedLatM = proj.lateralMeters.coerceIn(-track.roadHalfWidth, track.roadHalfWidth)
                r.worldY = proj.sample.pos.y + proj.sample.right.y * clampedLatM
                r.worldPitchRad = kotlin.math.asin(proj.sample.forward.y.coerceIn(-0.62f, 0.62f))
                r.worldBankRad = proj.sample.bank
                r.lateral = proj.lateralNorm.coerceIn(-1.2f, 1.2f)

                val sideInt = if (proj.lateralMeters >= 0f) 1 else -1
                val inShortcutOpening = proj.sample.shortcutSide != 0 && proj.sample.shortcutSide == sideInt
                val inRavineOpening = proj.sample.ravineSide != 0 && proj.sample.ravineSide == sideInt

                // Check entry into ANY physically separate BranchRoute mouth!
                if (inShortcutOpening && abs(proj.lateralMeters) > track.roadHalfWidth - 1.4f) {
                    val matchBranch = track.branches.firstOrNull { br ->
                        br.sideSign == sideInt && abs(proj.s - br.entryS) < 95f
                    }
                    if (matchBranch != null) {
                        val bp = track.projectOntoBranch(matchBranch, r.worldX, r.worldZ)
                        if (bp.s < matchBranch.totalLength * 0.45f) {
                            r.activeBranchId = matchBranch.id
                            r.branchS = bp.s
                            if (r.isPlayer) {
                                val label = when (matchBranch.kind) {
                                    BranchKind.UNDERGROUND_TUNNEL -> "SOUS-SOL !"
                                    BranchKind.ELEVATED_BYPASS -> "VIADUC !"
                                    BranchKind.SHORTCUT_CHORD -> "RACCOURCI !"
                                }
                                addFanBonus(label, 160)
                            }
                        }
                    }
                }

                // --- SOLID COLLISION ON DOUBLE-ROAD CENTER CONCRETE MEDIAN ---
                if (r.activeBranchId < 0 && proj.sample.inDoubleRoad && !proj.sample.onBridge) {
                    val carHalfW = 1.02f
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
                        r.lateral = (pushSign * (medianLimit / track.roadHalfWidth)).coerceIn(-1.2f, 1.2f)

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
                    val wallLimitMeters = when {
                        inRavineOpening -> Float.MAX_VALUE
                        inShortcutOpening -> track.roadHalfWidth + 6.5f
                        else -> track.roadHalfWidth - 1.15f
                    }
                    if (inRavineOpening && abs(proj.lateralMeters) > track.roadHalfWidth + 1.4f) {
                        r.worldY = proj.sample.pos.y - 6.0f
                        if (r.wreckTimer <= 0f) {
                            r.integrity = 0f
                            r.wreckTimer = 1.8f
                            val p = Vec3(r.worldX, proj.sample.pos.y, r.worldZ)
                            spawnBurst(p, floatArrayOf(1f, 0.35f, 0.05f), 30)
                            shockwavePos = p
                            shockwaveTimer = 0.6f
                            shockwaveColor = floatArrayOf(1f, 0.35f, 0.05f)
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
                        r.lateral = (sideSign * (wallLimitMeters / track.roadHalfWidth)).coerceIn(-1.4f, 1.4f)

                        val vIntoWall = (r.velX * flatRight.x + r.velZ * flatRight.z) * sideSign
                        if (vIntoWall > 0f) {
                            val impactRatio = (vIntoWall / r.speedMs.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            val bounce = 0.22f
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
                                    shakeIntensity = maxOf(shakeIntensity, if (hardImpact) 0.42f else 0.16f)
                                    audio.playImpact()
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

            // Power-up pickups (ground boost pads removed per realism update)
            if (r.isPlayer && slots.size < 3 && !r.finished) {
                for (sp in track.powerUpSpawns) {
                    if (spawnCooldowns.containsKey(sp.id)) continue
                    if (abs(dMod - sp.s) < 5.5f && abs(r.lateral - sp.lane) < 0.25f) {
                        slots.add(PowerUpSlot(sp.type, sp.type.maxCharges))
                        spawnCooldowns[sp.id] = 6.0f
                        audio.playPickup()
                        addFanBonus(sp.type.label.uppercase(), 75)
                        val p = track.worldPos(r.totalDistance, r.lateral, 1.3f)
                        spawnBurst(p, sp.type.hexColor.toRgb(), 12)
                        break
                    }
                }
            }

            // Nitro exhaust plasma ember particles (soft glowing embers, zero blocky cubes!)
            if (r.nitroTimer > 0f && Random.nextFloat() < 0.75f && particles.size < 160) {
                val fx = sin(r.headingRad)
                val fz = cos(r.headingRad)
                particles.add(
                    ParticleEntity(
                        x = r.worldX - fx * 2.45f + (Random.nextFloat() - 0.5f) * 0.45f,
                        y = r.worldY + 0.42f,
                        z = r.worldZ - fz * 2.45f + (Random.nextFloat() - 0.5f) * 0.45f,
                        vx = -fx * 4f + (Random.nextFloat() - 0.5f) * 1.4f,
                        vy = 0.5f + Random.nextFloat() * 0.7f,
                        vz = -fz * 4f + (Random.nextFloat() - 0.5f) * 1.4f,
                        r = 0.15f, g = 0.85f, b = 1.0f,
                        size = 0.42f,
                        life = 0.18f,
                        maxLife = 0.18f,
                        gravity = 0f,
                        kind = 1,
                        alpha = 0.65f,
                        growRate = 0.9f
                    )
                )
            }

            // Progressive damage smoke & flames!
            emitDamageSmoke(r, dt)

            // Lap & finish check
            val newLap = 1 + (r.totalDistance / track.totalLength).toInt()
            if (newLap > config.laps && !r.finished) {
                r.finished = true
                r.finishTimeMs = elapsedMs
                r.lap = config.laps
                if (r.isPlayer) {
                    val pos = computePosition(r)
                    audio.playVictory()
                    outcome = buildOutcome(pos)
                }
            } else {
                r.lap = newLap.coerceIn(1, config.laps)
            }
        }

        handleCarCollisions()
        updateProjectiles(dt)
        updateMines(dt)
        updateParticles(dt)
    }

    private fun emitDamageSmoke(r: RacerEntity, dt: Float) {
        val ratio = (r.integrity / r.maxIntegrity).coerceIn(0f, 1f)
        if (ratio > 0.68f && r.wreckTimer <= 0f) return
        if (particles.size > 170) return
        val prob = when {
            r.wreckTimer > 0f -> 0.55f
            ratio < 0.35f -> 0.32f
            else -> 0.14f
        }
        if (Random.nextFloat() < prob * (dt * 60f).coerceAtMost(1.2f)) {
            val fx = sin(r.headingRad)
            val fz = cos(r.headingRad)
            val rx = r.worldX + fx * 1.15f + (Random.nextFloat() - 0.5f) * 0.6f
            val rz = r.worldZ + fz * 1.15f + (Random.nextFloat() - 0.5f) * 0.6f
            val isFlame = (ratio < 0.35f || r.wreckTimer > 0f) && Random.nextFloat() < 0.35f
            if (isFlame) {
                particles.add(
                    ParticleEntity(
                        x = rx, y = r.worldY + 0.95f, z = rz,
                        vx = -fx * 2f + (Random.nextFloat() - 0.5f) * 1.2f,
                        vy = 1.6f + Random.nextFloat() * 1.4f,
                        vz = -fz * 2f + (Random.nextFloat() - 0.5f) * 1.2f,
                        r = 1.0f, g = 0.45f + Random.nextFloat() * 0.30f, b = 0.08f,
                        size = 0.42f,
                        life = 0.24f,
                        maxLife = 0.24f,
                        gravity = -1.2f,
                        kind = 1,
                        alpha = 0.55f,
                        growRate = 0.8f
                    )
                )
            } else {
                val g = 0.22f + Random.nextFloat() * 0.14f
                particles.add(
                    ParticleEntity(
                        x = rx, y = r.worldY + 0.95f, z = rz,
                        vx = -fx * 1.5f + (Random.nextFloat() - 0.5f) * 1.0f,
                        vy = 1.8f + Random.nextFloat() * 1.2f,
                        vz = -fz * 1.5f + (Random.nextFloat() - 0.5f) * 1.0f,
                        r = g, g = g, b = g + 0.03f,
                        size = 0.52f,
                        life = 0.62f,
                        maxLife = 0.62f,
                        gravity = -1.4f,
                        kind = 0,
                        alpha = if (r.isPlayer) 0.24f else 0.30f,
                        growRate = 1.55f
                    )
                )
            }
        }
    }

    fun triggerPowerUp(reverse: Boolean = false) {
        if (!raceStarted || isPaused || player.finished || player.wreckTimer > 0f || slots.isEmpty()) return
        val idx = activeSlotIndex.coerceIn(0, slots.lastIndex)
        val slot = slots[idx]
        val dir = if (reverse && slot.type.canFireRear) -1f else 1f

        when (slot.type) {
            PowerUpType.NITRO -> {
                player.nitroTimer = 2.6f * player.nitroBoostBonus
                player.speedMs += 15f
                shakeIntensity = maxOf(shakeIntensity, 0.52f)
                audio.playNitro()
                addFanBonus("NITRO", 130)
            }
            PowerUpType.SHIELD -> {
                player.shieldTimer = 6.5f
                audio.playShield()
                addFanBonus("BOUCLIER", 90)
            }
            PowerUpType.REPAIR -> {
                player.integrity = (player.integrity + player.maxIntegrity * 0.55f).coerceAtMost(player.maxIntegrity)
                player.damageWobble = 0f
                audio.playRepair()
                addFanBonus("RÉPARATION", 100)
                spawnBurst(track.worldPos(player.totalDistance, player.lateral, 1.2f), floatArrayOf(0f, 0.95f, 0.45f), 16)
            }
            PowerUpType.BARGE -> {
                player.bargeFlash = 0.6f
                val p = track.worldPos(player.totalDistance, player.lateral, 0.9f)
                shockwavePos = p
                shockwaveTimer = 0.55f
                shockwaveColor = floatArrayOf(1f, 0.62f, 0f)
                shakeIntensity = maxOf(shakeIntensity, 0.75f)
                audio.playBarge()
                var hits = 0
                for (r in racers) {
                    if (r.isPlayer) continue
                    if (abs(r.totalDistance - player.totalDistance) < 30f) {
                        applyDamage(r, 38f, pushLateral = if (r.lateral >= player.lateral) 0.62f else -0.62f, isWall = false)
                        hits++
                    }
                }
                if (hits > 0) addFanBonus("ONDE x$hits", 240 * hits)
            }
            PowerUpType.SHUNT -> {
                val target = findTargetAhead(player)
                projectiles.add(
                    ProjectileEntity(
                        ownerId = player.id,
                        type = PowerUpType.SHUNT,
                        totalDist = player.totalDistance + dir * 4f,
                        lateral = player.lateral,
                        dirSign = dir,
                        speedMs = player.speedMs + 58f,
                        life = 5.5f,
                        targetId = if (dir > 0f) target?.id else null
                    )
                )
                audio.playShunt()
                addFanBonus("MISSILE", 100)
            }
            PowerUpType.BOLT -> {
                projectiles.add(
                    ProjectileEntity(
                        ownerId = player.id,
                        type = PowerUpType.BOLT,
                        totalDist = player.totalDistance + dir * 4f,
                        lateral = player.lateral,
                        dirSign = dir,
                        speedMs = player.speedMs + 95f,
                        life = 3.0f
                    )
                )
                audio.playBolt()
            }
            PowerUpType.MINE -> {
                mines.add(
                    MineEntity(
                        ownerId = player.id,
                        type = PowerUpType.MINE,
                        totalDist = player.totalDistance - 4.5f,
                        lateral = player.lateral,
                        life = 28f
                    )
                )
                audio.playMineDrop()
                addFanBonus("MINE POSÉE", 80)
            }
            PowerUpType.SHOCK -> {
                val leader = racers.filter { !it.isPlayer }.maxByOrNull { it.totalDistance }
                val baseDist = (leader?.totalDistance ?: (player.totalDistance + 95f)) + 30f
                for (lane in listOf(-0.6f, 0f, 0.6f)) {
                    mines.add(MineEntity(player.id, PowerUpType.SHOCK, baseDist, lane, life = 14f))
                }
                audio.playEmpShock()
                addFanBonus("ORAGE EMP", 190)
            }
        }

        if (slot.charges > 1) {
            slots[idx] = slot.copy(charges = slot.charges - 1)
        } else {
            slots.removeAt(idx)
            activeSlotIndex = activeSlotIndex.coerceIn(0, (slots.size - 1).coerceAtLeast(0))
        }
    }

    fun swapActiveSlot() {
        if (slots.size <= 1) return
        activeSlotIndex = (activeSlotIndex + 1) % slots.size
    }

    fun selectSlot(index: Int) {
        if (index !in slots.indices) return
        if (activeSlotIndex == index) triggerPowerUp(reverse = false)
        else activeSlotIndex = index
    }

    fun findTargetAhead(source: RacerEntity): RacerEntity? =
        racers.filter { !it.isPlayer && it.wreckTimer <= 0f && it.totalDistance > source.totalDistance + 4f && it.totalDistance < source.totalDistance + 160f }
            .minByOrNull { it.totalDistance - source.totalDistance }

    fun computePosition(target: RacerEntity): Int =
        1 + racers.count { it.totalDistance > target.totalDistance }

    fun snapshot(): RaceHudSnapshot {
        val threat = mines.any { it.ownerId != player.id && it.totalDist > player.totalDistance && it.totalDist - player.totalDistance < 45f } ||
            projectiles.any { it.ownerId != player.id && abs(it.totalDist - player.totalDistance) < 55f }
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
            integrityRatio = (player.integrity / player.maxIntegrity).coerceIn(0f, 1f),
            nitroActive = player.nitroTimer > 0f,
            shieldActive = player.shieldTimer > 0f,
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
            incomingThreat = threat,
            impactFlash = impactFlash,
            racersMinimap = minimap,
            reticles = latestReticles,
            nameTags = latestNameTags,
            paused = isPaused,
            finished = player.finished,
            outcome = outcome
        )
    }

    /** Called when internet fails to reconnect within 60 seconds during Career or Online races. */
    fun forfeitOffline() {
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
            r.aiLaneTimer -= dt
            if (r.aiLaneTimer <= 0f) {
                r.aiLaneTimer = 1.4f + Random.nextFloat() * 2.0f
                val distToPlayer = r.totalDistance - player.totalDistance
                r.aiTargetLane = if (!player.finished && !isPlayerLockedOffline && abs(distToPlayer) < 22f && Random.nextFloat() < 0.58f) {
                    (player.lateral + (Random.nextFloat() - 0.5f) * 0.25f).coerceIn(-0.78f, 0.78f)
                } else {
                    (Random.nextFloat() - 0.5f) * 1.25f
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
     * Authentic Blur-style pack combat:
     * AI rivals fight EVERY nearby car (other AI rivals AND the player!) — never ganging up solely on the player.
     */
    private fun updateAiCombat(r: RacerEntity, dt: Float) {
        if (!raceStarted || r.finished || r.wreckTimer > 0f) return
        r.aiAttackCooldown -= dt
        if (r.aiAttackCooldown > 0f) return

        // Pick closest living opponent (could be another AI rival OR the player!)
        val target = racers
            .filter { it.id != r.id && !it.finished && it.wreckTimer <= 0f && !(it.isPlayer && isPlayerLockedOffline) }
            .minByOrNull { abs(it.totalDistance - r.totalDistance) }
            ?: run {
                r.aiAttackCooldown = 1.5f
                return
            }

        val gapAhead = r.totalDistance - target.totalDistance // > 0 means attacker is ahead of target
        val latDiff = abs(r.lateral - target.lateral)
        val alreadyBusy = projectiles.count { it.ownerId != player.id } >= 4

        when {
            // Side-by-side: blast a BARGE shockwave at the nearest neighbor (AI or player!)
            abs(gapAhead) < 15f && latDiff < 0.72f -> {
                r.aiAttackCooldown = 6.2f + Random.nextFloat() * 4.8f
                r.bargeFlash = 0.55f
                val p = Vec3(r.worldX, r.worldY + 0.9f, r.worldZ)
                shockwavePos = p
                shockwaveTimer = 0.45f
                shockwaveColor = floatArrayOf(1f, 0.22f, 0.35f)
                val pushDir = if (target.lateral >= r.lateral) 0.55f else -0.55f
                applyDamage(target, 10f, pushLateral = pushDir, isWall = false)
                if (target.isPlayer) addFanBonus("ONDE RIVALE !", 0)
            }
            // Behind target: fire homing SHUNT missile or fast BOLT at target (AI or player!)
            gapAhead in -120f..-10f && !alreadyBusy -> {
                r.aiAttackCooldown = 5.4f + Random.nextFloat() * 4.8f
                val useMissile = Random.nextFloat() < 0.62f
                projectiles.add(
                    ProjectileEntity(
                        ownerId = r.id,
                        type = if (useMissile) PowerUpType.SHUNT else PowerUpType.BOLT,
                        totalDist = r.totalDistance + 4.5f,
                        lateral = r.lateral,
                        dirSign = 1f,
                        speedMs = r.speedMs + if (useMissile) 52f else 82f,
                        life = if (useMissile) 4.8f else 2.8f,
                        targetId = if (useMissile) target.id else null
                    )
                )
            }
            // Ahead of target: drop a MINE or EMP SHOCK trap in their lane!
            gapAhead in 10f..70f && mines.count { it.ownerId != player.id } < 6 -> {
                r.aiAttackCooldown = 6.0f + Random.nextFloat() * 5.0f
                val dropType = if (Random.nextFloat() < 0.72f) PowerUpType.MINE else PowerUpType.SHOCK
                mines.add(
                    MineEntity(
                        ownerId = r.id,
                        type = dropType,
                        totalDist = r.totalDistance - 4.5f,
                        lateral = (target.lateral + (Random.nextFloat() - 0.5f) * 0.28f).coerceIn(-0.75f, 0.75f),
                        life = 18f
                    )
                )
            }
            else -> {
                r.aiAttackCooldown = 1.4f
            }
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
            if (a.wreckTimer > 0f) continue
            val afx = sin(a.headingRad); val afz = cos(a.headingRad)

            for (j in i + 1 until racers.size) {
                val b = racers[j]
                if (b.wreckTimer > 0f) continue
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
                        if (!a.isRemoteOnline) {
                            a.velX -= hitNx * impulse
                            a.velZ -= hitNz * impulse
                            a.speedMs = sqrt(a.velX * a.velX + a.velZ * a.velZ)
                        }
                        if (!b.isRemoteOnline) {
                            b.velX += hitNx * impulse
                            b.velZ += hitNz * impulse
                            b.speedMs = sqrt(b.velX * b.velX + b.velZ * b.velZ)
                        }

                        if (a.lastHitCooldown <= 0f && b.lastHitCooldown <= 0f && -vn > 2.6f) {
                            val relDmg = 1.8f + (-vn) * 0.16f
                            applyDamage(a, relDmg * 0.7f, pushLateral = 0f, isWall = true)
                            applyDamage(b, relDmg, pushLateral = 0f, isWall = true)
                            a.lastHitCooldown = 0.55f
                            b.lastHitCooldown = 0.55f
                            spawnSparkBurst(Vec3(contactX, (a.worldY + b.worldY) * 0.5f + 0.65f, contactZ), 8)
                            if (a.isPlayer || b.isPlayer) {
                                shakeIntensity = maxOf(shakeIntensity, ((-vn) * 0.04f).coerceIn(0.18f, 0.52f))
                                audio.playImpact()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val pr = it.next()
            pr.life -= dt
            pr.totalDist += pr.speedMs * pr.dirSign * dt
            if (pr.targetId != null) {
                val target = racers.firstOrNull { r -> r.id == pr.targetId }
                if (target != null) pr.lateral += (target.lateral - pr.lateral) * (dt * 7.8f).coerceAtMost(1f)
            }
            var hit = false
            for (r in racers) {
                if (r.id == pr.ownerId || r.wreckTimer > 0f) continue
                if (abs(r.totalDistance - pr.totalDist) < 6.0f && abs(r.lateral - pr.lateral) < 0.32f) {
                    val dmg = if (pr.type == PowerUpType.SHUNT) 22f else 12f
                    applyDamage(r, dmg, pushLateral = (Random.nextFloat() - 0.5f) * 0.8f, isWall = false)
                    if (pr.ownerId == player.id) {
                        addFanBonus(if (pr.type == PowerUpType.SHUNT) "IMPACT MISSILE" else "TOUCHE!", 190)
                    }
                    hit = true
                    break
                }
            }
            if (hit || pr.life <= 0f) it.remove()
        }
    }

    private fun updateMines(dt: Float) {
        val it = mines.iterator()
        while (it.hasNext()) {
            val m = it.next()
            m.life -= dt
            var detonated = false
            for (r in racers) {
                if (r.wreckTimer > 0f) continue
                if (r.id == m.ownerId && m.life > 25f) continue
                if (abs(r.totalDistance - m.totalDist) < 4.6f && abs(r.lateral - m.lateral) < 0.28f) {
                    applyDamage(r, if (m.type == PowerUpType.SHOCK) 15f else 20f, pushLateral = 0f, isWall = false)
                    if (m.ownerId == player.id && !r.isPlayer) {
                        addFanBonus(if (m.type == PowerUpType.SHOCK) "ZAP EMP!" else "MINE!", 230)
                    }
                    detonated = true
                    break
                }
            }
            if (detonated || m.life <= 0f) it.remove()
        }
    }

    private fun applyDamage(r: RacerEntity, amount: Float, pushLateral: Float, isWall: Boolean) {
        val p = Vec3(r.worldX, r.worldY + 0.9f, r.worldZ)
        if (r.shieldTimer > 0f) {
            spawnBurst(p, floatArrayOf(0.45f, 0.92f, 1f), 8)
            if (r.isPlayer) audio.playShieldDeflect()
            return
        }
        r.integrity = (r.integrity - amount).coerceAtLeast(0f)
        r.hitFlash = 1.0f
        r.damageWobble = (r.damageWobble + 0.85f).coerceAtMost(1.8f)
        if (!isWall) {
            r.slowTimer = 1.45f
            r.stunTimer = 0.35f
            val s = track.sampleAtDistance(r.lastTrackS)
            val flatRight = Vec3(s.right.x, 0f, s.right.z).normalized()
            val shoveM = pushLateral * 4.5f
            r.velX += flatRight.x * shoveM * 2.2f
            r.velZ += flatRight.z * shoveM * 2.2f
            r.worldX += flatRight.x * shoveM * 0.4f
            r.worldZ += flatRight.z * shoveM * 0.4f
            r.lateral = (r.lateral + pushLateral).coerceIn(-0.90f, 0.90f)
            shockwavePos = p
            shockwaveTimer = 0.36f
            shockwaveColor = floatArrayOf(1f, 0.16f, 0.45f)
            spawnBurst(p, floatArrayOf(1f, 0.42f, 0.15f), 12)
        }

        if (r.isPlayer) {
            if (!isWall) {
                shakeIntensity = maxOf(shakeIntensity, 0.65f)
                impactFlash = 0.65f
                audio.playImpact()
            }
        }
        // WRECK explosion at 0 HP!
        if (r.integrity <= 0f && r.wreckTimer <= 0f) {
            r.wreckTimer = 1.65f
            spawnBurst(p, floatArrayOf(1f, 0.42f, 0.08f), 28)
            shockwavePos = p
            shockwaveTimer = 0.55f
            shockwaveColor = floatArrayOf(1f, 0.45f, 0.05f)
            if (r.isPlayer) {
                shakeIntensity = 1.0f
                impactFlash = 0.95f
                audio.playTakedown()
                addFanBonus("CARCASSE !", 0)
            } else {
                takedowns++
                audio.playTakedown()
                addFanBonus("DESTRUCTION !", 450)
            }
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
        val baseTime = elapsedMs.coerceAtLeast(1500L)
        val leaderDist = ordered.firstOrNull()?.totalDistance ?: player.totalDistance
        return ordered.mapIndexed { idx, r ->
            val carName = GameCatalog.carById(r.carModelId).name
            val estGap = if (idx == 0) 0L else {
                val distDiff = (leaderDist - r.totalDistance).coerceAtLeast(8f)
                ((distDiff / 44f) * 1000f).toLong().coerceAtLeast((idx * 650L))
            }
            val tMs = if (r.finished && r.finishTimeMs > 0L) r.finishTimeMs else baseTime + estGap
            RaceStandingEntry(
                position = idx + 1,
                name = r.name,
                carName = carName,
                isPlayer = r.isPlayer,
                timeMs = tMs,
                gapMs = if (idx == 0) 0L else estGap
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
        // Challenging economy: every new car requires real racing effort & podium finishes
        val baseCredits = when {
            ev != null -> ev.rewardCredits
            config.onlineRoomId != null && !config.isFriendlyRace -> 220
            config.isFriendlyRace -> 50
            else -> 35
        }
        val baseFans = when {
            ev != null -> ev.rewardFans
            config.onlineRoomId != null && !config.isFriendlyRace -> 240
            config.isFriendlyRace -> 50
            else -> 40
        }
        val baseXp = when {
            ev != null -> ev.rewardXp
            config.onlineRoomId != null && !config.isFriendlyRace -> 180
            config.isFriendlyRace -> 55
            else -> 42
        }
        val tdBonus = if (isQuickRace) takedowns * 5 else takedowns * 10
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
}
