package com.example.game

import com.example.data.GameCatalog
import com.example.data.OnlineRacer
import com.example.data.OwnedCar
import com.example.data.PowerUpType
import com.example.data.RaceConfig
import com.example.data.RaceOutcome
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
    val carModelId: String,
    val paintHex: String,
    val rimHex: String,
    val underglowHex: String,
    val liveryIndex: Int,
    var maxSpeedMs: Float,
    var accelRate: Float,
    var gripFactor: Float,
    var maxIntegrity: Float
) {
    var totalDistance: Float = 0f
    var lateral: Float = 0f // -1..1
    var speedMs: Float = 0f
    var steeringInput: Float = 0f
    var driftSlip: Float = 0f
    var integrity: Float = maxIntegrity
    var lap: Int = 1
    var finished: Boolean = false
    var finishTimeMs: Long = 0L

    // Power-up status
    var nitroTimer: Float = 0f
    var shieldTimer: Float = 0f
    var stunTimer: Float = 0f
    var slowTimer: Float = 0f
    var bargeFlash: Float = 0f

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
    var dirSign: Float, // +1 forward, -1 backward
    var speedMs: Float,
    var life: Float,
    var targetId: String? = null
)

class MineEntity(
    val ownerId: String,
    val type: PowerUpType, // MINE or SHOCK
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
    var maxLife: Float
)

data class TargetReticleHud(
    val screenX: Float, // 0..1
    val screenY: Float, // 0..1
    val distanceM: Int,
    val label: String
)

data class RaceHudSnapshot(
    val countdownValue: Int = 3, // 3,2,1,0(GO),-1(racing)
    val speedKmh: Int = 0,
    val position: Int = 1,
    val totalRacers: Int = 6,
    val lap: Int = 1,
    val totalLaps: Int = 2,
    val integrityRatio: Float = 1f,
    val nitroActive: Boolean = false,
    val shieldActive: Boolean = false,
    val driftActive: Boolean = false,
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
    val paused: Boolean = false,
    val finished: Boolean = false,
    val outcome: RaceOutcome? = null,
    val onlineCount: Int = 1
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

    val player: RacerEntity
    val slots = ArrayList<PowerUpSlot>()
    var activeSlotIndex: Int = 0

    // Player inputs updated from UI thread
    @Volatile var steerLeftHeld: Boolean = false
    @Volatile var steerRightHeld: Boolean = false
    @Volatile var driftHeld: Boolean = false
    @Volatile var tiltSteerValue: Float = 0f // -1..1
    @Volatile var useTiltControls: Boolean = false
    @Volatile var isPaused: Boolean = false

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

    // Projected reticles pushed by OpenGL renderer
    @Volatile var latestReticles: List<TargetReticleHud> = emptyList()

    var outcome: RaceOutcome? = null
        private set

    init {
        val stats = GameCatalog.effectiveStats(config.carSpec, config.ownedCar)
        player = RacerEntity(
            id = playerUid,
            name = config.playerName,
            isPlayer = true,
            isRemoteOnline = false,
            carModelId = config.carSpec.id,
            paintHex = config.ownedCar.paintHex,
            rimHex = config.ownedCar.rimHex,
            underglowHex = config.ownedCar.underglowHex,
            liveryIndex = config.ownedCar.liveryIndex.toInt(),
            maxSpeedMs = 46f + (stats[0] * 0.30f),
            accelRate = 18f + (stats[1] * 0.14f),
            gripFactor = 2.0f + (stats[2] * 0.014f),
            maxIntegrity = 90f + stats[3] * 0.6f
        )
        player.totalDistance = 6f
        player.lateral = 0f
        racers.add(player)

        // Populate AI opponents (fewer if online human racers join later)
        val aiNames = listOf("K. Mercer", "V. Vega", "R. Kage", "N. Sato", "M. Cross")
        val aiColors = listOf(
            Triple("#FF1E8A", "#FFFFFF", "#00E5FF"),
            Triple("#FF9E00", "#182032", "#FF3358"),
            Triple("#9C4DFF", "#00E5FF", "#9C4DFF"),
            Triple("#00E676", "#182032", "#00E676"),
            Triple("#F4F7FF", "#FF1E8A", "#FF9E00")
        )
        val aiModels = GameCatalog.cars
        val aiCount = if (config.onlineRoomId != null) 3 else 5
        for (i in 0 until aiCount) {
            val model = aiModels[(i + 1) % aiModels.size]
            val ai = RacerEntity(
                id = "ai_$i",
                name = aiNames[i],
                isPlayer = false,
                isRemoteOnline = false,
                carModelId = model.id,
                paintHex = aiColors[i].first,
                rimHex = aiColors[i].second,
                underglowHex = aiColors[i].third,
                liveryIndex = (i % 3) + 1,
                maxSpeedMs = player.maxSpeedMs * (0.91f + i * 0.018f),
                accelRate = player.accelRate * 0.94f,
                gripFactor = 2.6f,
                maxIntegrity = 110f
            )
            val row = (i + 1) / 2
            val col = if (i % 2 == 0) -0.45f else 0.45f
            ai.totalDistance = 12f + row * 9f
            ai.lateral = col
            ai.aiTargetLane = col
            ai.aiSkill = 0.88f + i * 0.032f
            racers.add(ai)
        }
    }

    fun syncRemoteRacers(remoteList: List<OnlineRacer>) {
        val seenIds = HashSet<String>()
        for (r in remoteList) {
            if (r.userId == playerUid) continue
            seenIds.add(r.userId)
            val existing = racers.firstOrNull { it.id == r.userId }
            if (existing == null) {
                val spec = GameCatalog.carById(r.carModelId)
                val ent = RacerEntity(
                    id = r.userId,
                    name = r.displayName,
                    isPlayer = false,
                    isRemoteOnline = true,
                    carModelId = spec.id,
                    paintHex = r.paintHex,
                    rimHex = r.rimHex,
                    underglowHex = r.underglowHex,
                    liveryIndex = 1,
                    maxSpeedMs = 80f,
                    accelRate = 28f,
                    gripFactor = 3.0f,
                    maxIntegrity = 120f
                )
                ent.totalDistance = r.progress.toFloat() * track.totalLength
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

        // Countdown phase
        if (!raceStarted) {
            countdownTimer -= dt
            val beepNum = countdownTimer.toInt().coerceAtLeast(0)
            if (beepNum < lastCountdownBeep && beepNum in 0..3) {
                lastCountdownBeep = beepNum
                audio.playCountdown(go = beepNum == 0)
            }
            if (countdownTimer <= 0f) {
                raceStarted = true
            }
            updateParticles(dt)
            audio.updateEngine(0.05f, false, false, false, paused = false)
            return
        }

        if (!player.finished) {
            elapsedMs += (dt * 1000f).toLong()
        }

        // Cooldowns on power-up spawns
        val toRemove = ArrayList<Int>()
        for ((k, v) in spawnCooldowns) {
            val next = v - dt
            if (next <= 0f) toRemove.add(k) else spawnCooldowns[k] = next
        }
        toRemove.forEach { spawnCooldowns.remove(it) }

        // Update all racers
        for (r in racers) {
            if (r.isRemoteOnline) {
                // Smooth interpolation for internet multiplayer rivals
                r.totalDistance += (r.remoteTargetDist - r.totalDistance) * (dt * 8f).coerceAtMost(1f)
                r.lateral += (r.remoteTargetLateral - r.lateral) * (dt * 8f).coerceAtMost(1f)
                r.speedMs += (r.remoteTargetSpeed - r.speedMs) * (dt * 8f).coerceAtMost(1f)
                r.lap = (1 + (r.totalDistance / track.totalLength).toInt()).coerceIn(1, config.laps)
                if (r.shieldTimer > 0f) r.shieldTimer -= dt
                continue
            }
            if (r.nitroTimer > 0f) r.nitroTimer = (r.nitroTimer - dt).coerceAtLeast(0f)
            if (r.shieldTimer > 0f) r.shieldTimer = (r.shieldTimer - dt).coerceAtLeast(0f)
            if (r.stunTimer > 0f) r.stunTimer = (r.stunTimer - dt).coerceAtLeast(0f)
            if (r.slowTimer > 0f) r.slowTimer = (r.slowTimer - dt).coerceAtLeast(0f)
            if (r.bargeFlash > 0f) r.bargeFlash = (r.bargeFlash - dt).coerceAtLeast(0f)

            val trackSample = track.sampleAtDistance(r.totalDistance)

            if (r.isPlayer) {
                val targetSteer = if (useTiltControls) {
                    tiltSteerValue.coerceIn(-1f, 1f)
                } else {
                    (if (steerRightHeld) 1f else 0f) - (if (steerLeftHeld) 1f else 0f)
                }
                r.steeringInput += (targetSteer - r.steeringInput) * (dt * 12f).coerceAtMost(1f)

                val drifting = driftHeld && r.speedMs > 20f && !player.finished
                if (drifting) {
                    r.driftSlip += (r.steeringInput * 0.48f - r.driftSlip) * (dt * 8f).coerceAtMost(1f)
                    if (abs(r.steeringInput) > 0.2f) {
                        driftComboBuffer += dt * r.speedMs * 2.2f
                        if (Random.nextFloat() < 0.55f) {
                            spawnWheelSpark(r, 0.9f, 0.72f, 0.25f)
                        }
                    }
                } else {
                    if (driftComboBuffer >= 45f) {
                        val pts = driftComboBuffer.toInt()
                        driftScore += pts
                        addFanBonus("DÉRAPAGE", pts)
                    }
                    driftComboBuffer = 0f
                    r.driftSlip *= (1f - dt * 9f).coerceAtLeast(0f)
                }
            } else {
                updateAiSteering(r, dt)
            }

            // Speed envelope with nitro / stun / slow / drift
            var targetMax = r.maxSpeedMs
            if (r.nitroTimer > 0f) targetMax *= 1.38f
            if (r.slowTimer > 0f) targetMax *= 0.62f
            if (r.stunTimer > 0f) targetMax *= 0.35f
            if (!r.isPlayer && !r.finished) {
                // Rubber-banding keeps Blur packs intense & exciting
                val gap = player.totalDistance - r.totalDistance
                targetMax *= when {
                    gap > 85f -> 1.15f
                    gap < -95f -> 0.86f
                    else -> r.aiSkill
                }
            }
            if (r.finished) targetMax *= 0.45f

            val accelMult = if (r.nitroTimer > 0f) 2.2f else 1.0f
            val brakeDecel = if (r.isPlayer && driftHeld && abs(r.steeringInput) < 0.2f) 22f else 0f
            if (brakeDecel > 0f) {
                r.speedMs = (r.speedMs - brakeDecel * dt).coerceAtLeast(18f)
            } else if (r.speedMs < targetMax) {
                r.speedMs = (r.speedMs + r.accelRate * accelMult * dt).coerceAtMost(targetMax)
            } else {
                r.speedMs += (targetMax - r.speedMs) * (dt * 3.5f).coerceAtMost(1f)
            }

            // Advance along spline
            r.totalDistance += r.speedMs * dt

            // Lateral steering + centrifugal drift force from track curvature
            val latSpeed = (if (r.isPlayer && driftHeld) 2.35f else 1.85f) * (r.gripFactor / 2.6f)
            val centrifugal = -trackSample.curvature * (r.speedMs / 100f) * 0.45f
            r.lateral += (r.steeringInput * latSpeed + centrifugal) * dt

            // Barrier collision clamp with sparks
            var playerScraping = false
            if (r.lateral > 0.94f || r.lateral < -0.94f) {
                r.lateral = r.lateral.coerceIn(-0.94f, 0.94f)
                r.speedMs *= 0.985f
                if (r.isPlayer) {
                    playerScraping = true
                    shakeIntensity = maxOf(shakeIntensity, 0.14f)
                    spawnWheelSpark(r, 0f, 0.9f, 1f)
                }
            }
            if (r.isPlayer) {
                audio.updateEngine(
                    speedRatio = (r.speedMs / r.maxSpeedMs).coerceIn(0f, 1.38f),
                    nitroActive = r.nitroTimer > 0f,
                    drifting = driftHeld && abs(r.steeringInput) > 0.2f && r.speedMs > 20f,
                    wallScrape = playerScraping,
                    paused = false
                )
            }

            // Check boost pads
            val dMod = modDist(r.totalDistance)
            for (pad in track.boostPads) {
                if (abs(dMod - pad.s) < 6f && abs(r.lateral - pad.lane) < 0.26f) {
                    if (r.nitroTimer < 0.8f) {
                        r.nitroTimer = 1.0f
                        if (r.isPlayer) {
                            audio.playNitro()
                            shakeIntensity = maxOf(shakeIntensity, 0.28f)
                            addFanBonus("BOOST", 100)
                        }
                    }
                }
            }

            // Check power-up pickups (player collects into 3-slot deck!)
            if (r.isPlayer && slots.size < 3 && !r.finished) {
                for (sp in track.powerUpSpawns) {
                    if (spawnCooldowns.containsKey(sp.id)) continue
                    if (abs(dMod - sp.s) < 5.5f && abs(r.lateral - sp.lane) < 0.25f) {
                        slots.add(PowerUpSlot(sp.type, sp.type.maxCharges))
                        spawnCooldowns[sp.id] = 6.0f
                        audio.playPickup()
                        addFanBonus(sp.type.label.uppercase(), 75)
                        val p = track.worldPos(r.totalDistance, r.lateral, 1.2f)
                        spawnBurst(p, PowerUpType.NITRO.hexColor.toRgb(), 10)
                        break
                    }
                }
            }

            // Emit nitro exhaust flame particles
            if (r.nitroTimer > 0f && Random.nextFloat() < 0.8f) {
                val p = track.worldPos(r.totalDistance - 2.3f, r.lateral, 0.5f)
                particles.add(
                    ParticleEntity(p.x, p.y, p.z, (Random.nextFloat() - 0.5f) * 2f, 0.8f, (Random.nextFloat() - 0.5f) * 2f, 0f, 0.92f, 1f, 0.55f, 0.25f, 0.25f)
                )
            }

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

        // Car-to-car physical bumping
        handleCarCollisions()

        // Projectiles & mines
        updateProjectiles(dt)
        updateMines(dt)
        updateParticles(dt)
    }

    fun triggerPowerUp(reverse: Boolean = false) {
        if (!raceStarted || isPaused || player.finished || slots.isEmpty()) return
        val idx = activeSlotIndex.coerceIn(0, slots.lastIndex)
        val slot = slots[idx]
        val dir = if (reverse && slot.type.canFireRear) -1f else 1f

        when (slot.type) {
            PowerUpType.NITRO -> {
                player.nitroTimer = 2.6f
                player.speedMs += 14f
                shakeIntensity = maxOf(shakeIntensity, 0.5f)
                audio.playNitro()
                addFanBonus("NITRO", 120)
            }
            PowerUpType.SHIELD -> {
                player.shieldTimer = 6.5f
                audio.playShield()
                addFanBonus("BOUCLIER", 90)
            }
            PowerUpType.REPAIR -> {
                player.integrity = (player.integrity + player.maxIntegrity * 0.45f).coerceAtMost(player.maxIntegrity)
                audio.playRepair()
                addFanBonus("RÉPARATION", 100)
                spawnBurst(track.worldPos(player.totalDistance, player.lateral, 1.2f), floatArrayOf(0f, 0.95f, 0.45f), 14)
            }
            PowerUpType.BARGE -> {
                player.bargeFlash = 0.6f
                val p = track.worldPos(player.totalDistance, player.lateral, 0.9f)
                shockwavePos = p
                shockwaveTimer = 0.55f
                shockwaveColor = floatArrayOf(1f, 0.62f, 0f)
                shakeIntensity = maxOf(shakeIntensity, 0.72f)
                audio.playBarge()
                var hits = 0
                for (r in racers) {
                    if (r.isPlayer) continue
                    if (abs(r.totalDistance - player.totalDistance) < 28f) {
                        damageRacer(r, 34f, pushLateral = if (r.lateral >= player.lateral) 0.6f else -0.6f)
                        hits++
                    }
                }
                if (hits > 0) addFanBonus("ONDE x$hits", 220 * hits)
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
                        speedMs = player.speedMs + 55f,
                        life = 5.5f,
                        targetId = if (dir > 0f) target?.id else null
                    )
                )
                audio.playShunt()
                addFanBonus("SHUNT", 100)
            }
            PowerUpType.BOLT -> {
                projectiles.add(
                    ProjectileEntity(
                        ownerId = player.id,
                        type = PowerUpType.BOLT,
                        totalDist = player.totalDistance + dir * 4f,
                        lateral = player.lateral,
                        dirSign = dir,
                        speedMs = player.speedMs + 92f,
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
                addFanBonus("ORAGE EMP", 180)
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
        if (activeSlotIndex == index) {
            triggerPowerUp(reverse = false)
        } else {
            activeSlotIndex = index
        }
    }

    fun findTargetAhead(source: RacerEntity): RacerEntity? =
        racers.filter { !it.isPlayer && it.totalDistance > source.totalDistance + 3f && it.totalDistance < source.totalDistance + 160f }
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
            driftActive = driftHeld && abs(player.steeringInput) > 0.2f && player.speedMs > 20f,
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
            paused = isPaused,
            finished = player.finished,
            outcome = outcome,
            onlineCount = racers.count { it.isRemoteOnline } + 1
        )
    }

    private fun updateAiSteering(r: RacerEntity, dt: Float) {
        r.aiLaneTimer -= dt
        if (r.aiLaneTimer <= 0f) {
            r.aiLaneTimer = 1.6f + Random.nextFloat() * 2.2f
            r.aiTargetLane = (Random.nextFloat() - 0.5f) * 1.4f
        }
        val diff = r.aiTargetLane - r.lateral
        r.steeringInput = (diff * 2.2f).coerceIn(-0.85f, 0.85f)
    }

    private fun handleCarCollisions() {
        for (i in racers.indices) {
            for (j in i + 1 until racers.size) {
                val a = racers[i]
                val b = racers[j]
                val dd = abs(a.totalDistance - b.totalDistance)
                val dl = abs(a.lateral - b.lateral)
                if (dd < 4.5f && dl < 0.27f) {
                    val push = if (a.lateral < b.lateral) -0.14f else 0.14f
                    a.lateral = (a.lateral + push).coerceIn(-0.92f, 0.92f)
                    b.lateral = (b.lateral - push).coerceIn(-0.92f, 0.92f)
                    if (a.isPlayer || b.isPlayer) {
                        shakeIntensity = maxOf(shakeIntensity, 0.35f)
                        audio.playImpact()
                        val mid = track.worldPos((a.totalDistance + b.totalDistance) * 0.5f, (a.lateral + b.lateral) * 0.5f, 0.8f)
                        spawnBurst(mid, floatArrayOf(1f, 0.82f, 0.25f), 8)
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
                if (target != null) {
                    pr.lateral += (target.lateral - pr.lateral) * (dt * 7.5f).coerceAtMost(1f)
                }
            }
            var hit = false
            for (r in racers) {
                if (r.id == pr.ownerId) continue
                if (abs(r.totalDistance - pr.totalDist) < 6.0f && abs(r.lateral - pr.lateral) < 0.32f) {
                    val dmg = if (pr.type == PowerUpType.SHUNT) 36f else 18f
                    damageRacer(r, dmg, pushLateral = (Random.nextFloat() - 0.5f) * 0.8f)
                    if (pr.ownerId == player.id) {
                        addFanBonus(if (pr.type == PowerUpType.SHUNT) "IMPACT SHUNT" else "TOUCHE!", 180)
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
                if (r.id == m.ownerId && m.life > 25f) continue
                if (abs(r.totalDistance - m.totalDist) < 4.5f && abs(r.lateral - m.lateral) < 0.28f) {
                    damageRacer(r, if (m.type == PowerUpType.SHOCK) 24f else 38f, pushLateral = 0f)
                    if (m.ownerId == player.id && !r.isPlayer) {
                        addFanBonus(if (m.type == PowerUpType.SHOCK) "ZAP EMP!" else "MINE!", 220)
                    }
                    detonated = true
                    break
                }
            }
            if (detonated || m.life <= 0f) it.remove()
        }
    }

    private fun damageRacer(r: RacerEntity, amount: Float, pushLateral: Float) {
        val p = track.worldPos(r.totalDistance, r.lateral, 1.0f)
        if (r.shieldTimer > 0f) {
            spawnBurst(p, floatArrayOf(0.45f, 0.92f, 1f), 10)
            if (r.isPlayer) audio.playShieldDeflect()
            return
        }
        r.integrity = (r.integrity - amount).coerceAtLeast(15f)
        r.slowTimer = 1.6f
        r.stunTimer = 0.45f
        r.lateral = (r.lateral + pushLateral).coerceIn(-0.90f, 0.90f)
        spawnBurst(p, floatArrayOf(1f, 0.15f, 0.48f), 14)
        shockwavePos = p
        shockwaveTimer = 0.35f
        shockwaveColor = floatArrayOf(1f, 0.12f, 0.54f)
        if (r.isPlayer) {
            shakeIntensity = maxOf(shakeIntensity, 0.65f)
            impactFlash = 0.65f
            audio.playImpact()
        } else if (r.integrity <= 22f) {
            takedowns++
            audio.playTakedown()
            addFanBonus("DESTRUCTION !", 400)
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
                ParticleEntity(pos.x, pos.y, pos.z, cos(ang) * spd, 2f + Random.nextFloat() * 9f, sin(ang) * spd, rgb[0], rgb[1], rgb[2], 0.48f, 0.55f, 0.55f)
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
                p.vy -= 14f * dt
            }
        }
    }

    private fun addFanBonus(label: String, pts: Int) {
        fanScore += pts
        fanPopupText = "$label +$pts"
        fanPopupTimer = 1.6f
    }

    private fun modDist(d: Float): Float {
        var m = d % track.totalLength
        if (m < 0f) m += track.totalLength
        return m
    }

    private fun buildOutcome(pos: Int): RaceOutcome {
        val ev = config.eventDef
        val posBonus = when (pos) {
            1 -> 1.0f
            2 -> 0.72f
            3 -> 0.52f
            else -> 0.32f
        }
        val baseCredits = ev?.rewardCredits ?: 1400
        val baseFans = ev?.rewardFans ?: 500
        val baseXp = ev?.rewardXp ?: 260
        return RaceOutcome(
            position = pos,
            totalRacers = racers.size,
            raceTimeMs = elapsedMs.coerceAtLeast(1500L),
            fansEarned = (baseFans * posBonus).toInt() + (fanScore / 2),
            creditsEarned = (baseCredits * posBonus).toInt() + (takedowns * 150),
            xpEarned = (baseXp * posBonus).toInt(),
            takedowns = takedowns,
            driftScore = driftScore,
            config = config
        )
    }

    private fun Long.toRgb(): FloatArray = floatArrayOf(
        ((this shr 16) and 0xFF) / 255f,
        ((this shr 8) and 0xFF) / 255f,
        (this and 0xFF) / 255f
    )
}
