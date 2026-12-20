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
import kotlin.math.cos
import kotlin.math.sin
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
    var gravity: Float = 14f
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
    @Volatile var driftHeld: Boolean = false
    @Volatile var tiltSteerValue: Float = 0f
    @Volatile var useTiltControls: Boolean = false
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
            maxIntegrity = 90f + stats[3] * 0.78f,
            nitroBoostBonus = 0.75f + (nitroStat / 100f) * 0.42f
        )
        player.totalDistance = 6f
        player.lateral = 0f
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
                        maxIntegrity = 100f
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
                        maxIntegrity = 105f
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
                    racers.add(ent)
                }
            }
        }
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

            val trackSample = track.sampleAtDistance(r.totalDistance)

            if (r.isPlayer) {
                val targetSteer = if (useTiltControls) {
                    tiltSteerValue.coerceIn(-1f, 1f)
                } else {
                    (if (steerRightHeld) 1f else 0f) - (if (steerLeftHeld) 1f else 0f)
                }
                // Smooth, planted steering response
                r.steeringInput += (targetSteer - r.steeringInput) * (dt * 12f).coerceAtMost(1f)

                val drifting = driftHeld && r.speedMs > 18f && abs(r.steeringInput) > 0.18f && !player.finished
                r.brakingNow = driftHeld
                if (drifting) {
                    r.driftSlip += (r.steeringInput * 0.36f - r.driftSlip) * (dt * 7f).coerceAtMost(1f)
                    driftComboBuffer += dt * r.speedMs * 2.5f
                    if (Random.nextFloat() < 0.65f) spawnWheelSpark(r, 1f, 0.78f, 0.25f)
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
                updateAiSteering(r, dt)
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
                    gap > 90f -> 1.14f
                    gap < -95f -> 0.85f
                    else -> r.aiSkill
                }
            } else if (!r.isPlayer && !r.finished && isPlayerLockedOffline) {
                // Keep racing at full natural pace while the disconnected player waits!
                targetMax *= r.aiSkill.coerceAtLeast(0.95f)
            }
            if (r.finished) targetMax *= 0.45f

            val accelMult = if (r.nitroTimer > 0f) 1.55f else if (r.slipstreamActive) 1.18f else 1.0f
            val brakeDecel = if (r.isPlayer && driftHeld && abs(r.steeringInput) < 0.18f) 18f else 0f
            if (brakeDecel > 0f) {
                r.speedMs = (r.speedMs - brakeDecel * dt).coerceAtLeast(4f)
            } else if (r.speedMs < targetMax) {
                // Realistic progressive torque curve: calm roll-off from 0 km/h, builds smoothly through gears
                val rpmRatio = (r.speedMs / targetMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val torqueFactor = (0.38f + 0.62f * (1f - rpmRatio * 0.45f)).coerceIn(0.32f, 0.96f)
                r.speedMs = (r.speedMs + r.accelRate * accelMult * torqueFactor * dt).coerceAtMost(targetMax)
            } else {
                r.speedMs += (targetMax - r.speedMs) * (dt * 2.8f).coerceAtMost(1f)
            }

            r.totalDistance += r.speedMs * dt
            r.wheelSpinRad += (r.speedMs * dt) / 0.37f

            // Planted rolling grip: tires track cleanly where you steer (zero ice sliding!)
            val latSpeed = (if (r.isPlayer && driftHeld) 1.95f else 1.55f) * (r.gripFactor / 2.6f)
            val centrifugal = trackSample.curvature * (r.speedMs / 135f) * 0.22f
            r.lateral += (r.steeringInput * latSpeed + centrifugal) * dt

            // Manual steering consequence: hitting a guardrail slams & stalls the car sharply!
            var playerScraping = false
            if (r.lateral > 0.94f || r.lateral < -0.94f) {
                val hardImpact = abs(r.steeringInput) < 0.1f && abs(trackSample.curvature) > 0.18f
                r.lateral = r.lateral.coerceIn(-0.94f, 0.94f)
                if (r.lastHitCooldown <= 0f && r.speedMs > 12f) {
                    // Heavy crash stalls speed steeply toward near-stop if rammed directly
                    r.speedMs *= if (hardImpact) 0.28f else 0.58f
                    applyDamage(r, if (hardImpact) 12f else 5.5f, pushLateral = 0f, isWall = true)
                    r.lastHitCooldown = 0.55f
                    if (r.isPlayer) {
                        shakeIntensity = maxOf(shakeIntensity, if (hardImpact) 0.58f else 0.26f)
                        audio.playImpact()
                    }
                } else {
                    r.speedMs *= (1f - dt * 1.4f).coerceAtLeast(0.85f)
                }
                if (r.isPlayer) {
                    playerScraping = true
                    spawnWheelSpark(r, 1f, 0.72f, 0.2f)
                }
            }
            if (r.isPlayer) {
                audio.updateEngine(
                    speedRatio = (r.speedMs / r.maxSpeedMs).coerceIn(0f, 1.35f),
                    nitroActive = r.nitroTimer > 0f,
                    drifting = driftHeld && abs(r.steeringInput) > 0.18f && r.speedMs > 18f,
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

            // Nitro exhaust flame particles
            if (r.nitroTimer > 0f && Random.nextFloat() < 0.85f) {
                val p = track.worldPos(r.totalDistance - 2.3f, r.lateral, 0.45f)
                particles.add(
                    ParticleEntity(p.x, p.y, p.z, (Random.nextFloat() - 0.5f) * 2.2f, 0.9f, (Random.nextFloat() - 0.5f) * 2.2f, 0f, 0.92f, 1f, 0.55f, 0.24f, 0.24f, gravity = 0f)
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
        if (ratio > 0.72f && r.wreckTimer <= 0f) return
        val prob = when {
            r.wreckTimer > 0f -> 0.95f
            ratio < 0.35f -> 0.75f
            else -> 0.35f
        }
        if (Random.nextFloat() < prob * (dt * 60f).coerceAtMost(1.5f)) {
            val hood = track.worldPos(r.totalDistance + 1.3f, r.lateral, 1.05f)
            val isFlame = (ratio < 0.40f || r.wreckTimer > 0f) && Random.nextFloat() < 0.55f
            val (cr, cg, cb) = if (isFlame) {
                Triple(1.0f, 0.42f + Random.nextFloat() * 0.35f, 0.08f)
            } else {
                val g = 0.16f + Random.nextFloat() * 0.14f
                Triple(g, g, g)
            }
            particles.add(
                ParticleEntity(
                    hood.x + (Random.nextFloat() - 0.5f) * 0.9f,
                    hood.y,
                    hood.z + (Random.nextFloat() - 0.5f) * 0.9f,
                    (Random.nextFloat() - 0.5f) * 1.8f,
                    2.6f + Random.nextFloat() * 2.5f,
                    (Random.nextFloat() - 0.5f) * 1.8f,
                    cr, cg, cb,
                    if (isFlame) 0.52f else 0.75f,
                    if (isFlame) 0.35f else 0.75f,
                    if (isFlame) 0.35f else 0.75f,
                    gravity = -2.2f
                )
            )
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
            driftActive = driftHeld && abs(player.steeringInput) > 0.18f && player.speedMs > 18f,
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
        r.aiLaneTimer -= dt
        if (r.aiLaneTimer <= 0f) {
            r.aiLaneTimer = 1.5f + Random.nextFloat() * 2.1f
            r.aiTargetLane = (Random.nextFloat() - 0.5f) * 1.45f
        }
        val diff = r.aiTargetLane - r.lateral
        r.steeringInput = (diff * 2.2f).coerceIn(-0.85f, 0.85f)
    }

    private fun handleCarCollisions() {
        for (i in racers.indices) {
            for (j in i + 1 until racers.size) {
                val a = racers[i]
                val b = racers[j]
                if (a.wreckTimer > 0f || b.wreckTimer > 0f) continue
                val dd = abs(a.totalDistance - b.totalDistance)
                val dl = abs(a.lateral - b.lateral)
                if (dd < 4.6f && dl < 0.25f) {
                    val push = if (a.lateral < b.lateral) -0.15f else 0.15f
                    a.lateral = (a.lateral + push).coerceIn(-0.92f, 0.92f)
                    b.lateral = (b.lateral - push).coerceIn(-0.92f, 0.92f)
                    if (a.lastHitCooldown <= 0f && b.lastHitCooldown <= 0f) {
                        val relDmg = 5f + abs(a.speedMs - b.speedMs) * 0.35f
                        applyDamage(a, relDmg * 0.7f, pushLateral = 0f, isWall = true)
                        applyDamage(b, relDmg, pushLateral = 0f, isWall = true)
                        a.lastHitCooldown = 0.55f
                        b.lastHitCooldown = 0.55f
                        val mid = track.worldPos((a.totalDistance + b.totalDistance) * 0.5f, (a.lateral + b.lateral) * 0.5f, 0.9f)
                        spawnBurst(mid, floatArrayOf(1f, 0.82f, 0.25f), 10)
                        if (a.isPlayer || b.isPlayer) {
                            shakeIntensity = maxOf(shakeIntensity, 0.38f)
                            audio.playImpact()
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
                    val dmg = if (pr.type == PowerUpType.SHUNT) 42f else 22f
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
                    applyDamage(r, if (m.type == PowerUpType.SHOCK) 28f else 44f, pushLateral = 0f, isWall = false)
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
        val p = track.worldPos(r.totalDistance, r.lateral, 1.0f)
        if (r.shieldTimer > 0f) {
            spawnBurst(p, floatArrayOf(0.45f, 0.92f, 1f), 10)
            if (r.isPlayer) audio.playShieldDeflect()
            return
        }
        r.integrity = (r.integrity - amount).coerceAtLeast(0f)
        r.hitFlash = 1.0f
        r.damageWobble = (r.damageWobble + 0.85f).coerceAtMost(1.8f)
        if (!isWall) {
            r.slowTimer = 1.45f
            r.stunTimer = 0.35f
            r.lateral = (r.lateral + pushLateral).coerceIn(-0.90f, 0.90f)
            shockwavePos = p
            shockwaveTimer = 0.36f
            shockwaveColor = floatArrayOf(1f, 0.16f, 0.45f)
            spawnBurst(p, floatArrayOf(1f, 0.35f, 0.15f), 16)
        } else {
            // Flying metal debris shards!
            spawnBurst(p, floatArrayOf(0.85f, 0.72f, 0.32f), 6)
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

    private fun spawnWheelSpark(r: RacerEntity, cr: Float, cg: Float, cb: Float) {
        val p = track.worldPos(r.totalDistance - 1.5f, r.lateral + (if (r.steeringInput > 0) -0.1f else 0.1f), 0.3f)
        particles.add(
            ParticleEntity(p.x, p.y, p.z, (Random.nextFloat() - 0.5f) * 6f, 1.5f + Random.nextFloat() * 3f, (Random.nextFloat() - 0.5f) * 6f, cr, cg, cb, 0.32f, 0.32f, 0.32f)
        )
    }

    private fun spawnBurst(pos: Vec3, rgb: FloatArray, count: Int) {
        repeat(count) {
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = 4f + Random.nextFloat() * 14f
            particles.add(
                ParticleEntity(pos.x, pos.y, pos.z, cos(ang) * spd, 2.5f + Random.nextFloat() * 10f, sin(ang) * spd, rgb[0], rgb[1], rgb[2], 0.46f, 0.55f, 0.55f)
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
        // Tight economy: Quick Race pays very little; players progress via Career & Online
        val baseCredits = when {
            ev != null -> ev.rewardCredits
            config.onlineRoomId != null && !config.isFriendlyRace -> 420
            config.isFriendlyRace -> 80
            else -> 42
        }
        val baseFans = when {
            ev != null -> ev.rewardFans
            config.onlineRoomId != null && !config.isFriendlyRace -> 320
            config.isFriendlyRace -> 60
            else -> 45
        }
        val baseXp = when {
            ev != null -> ev.rewardXp
            config.onlineRoomId != null && !config.isFriendlyRace -> 240
            config.isFriendlyRace -> 70
            else -> 50
        }
        val tdBonus = if (isQuickRace) takedowns * 8 else takedowns * 25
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
