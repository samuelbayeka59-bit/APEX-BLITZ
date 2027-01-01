package com.example

import com.example.data.BodyStyle
import com.example.data.GameCatalog
import com.example.data.MatchmakingSeat
import com.example.data.OwnedCar
import com.example.data.RaceConfig
import com.example.data.TrackId
import com.example.game.AudioEngine
import com.example.game.MeshBuilder
import com.example.game.RaceEngine
import com.example.game.TrackGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RacePhysicsAndRulesTest {

    private fun buildEngine(
        requiresInternet: Boolean = true,
        preAssignedRivals: List<MatchmakingSeat> = emptyList(),
        isFriendlyRace: Boolean = false,
        onlineRoomId: String? = null
    ): RaceEngine {
        val carSpec = GameCatalog.cars.first()
        val ownedCar = OwnedCar(
            carModelId = carSpec.id,
            paintHex = "#D91E26",
            rimHex = "#E2E8F0",
            underglowHex = "#FFFFFF",
            liveryIndex = 0
        )
        val config = RaceConfig(
            trackId = TrackId.NEON_BAY,
            laps = 2,
            carSpec = carSpec,
            ownedCar = ownedCar,
            playerName = "TestDriver",
            onlineRoomId = onlineRoomId,
            isFriendlyRace = isFriendlyRace,
            totalRacersCount = 10,
            preAssignedRivals = preAssignedRivals,
            requiresInternet = requiresInternet
        )
        val track = TrackGeometry(TrackId.NEON_BAY)
        val audio = AudioEngine().apply { isMuted = true }
        return RaceEngine(config, track, audio, "player_uid_1")
    }

    @Test
    fun gradualLaunchStartsSlowAndBuildsProgressively() {
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = true)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true

        assertEquals(0f, engine.player.speedMs, 0.001f)

        // Advance 1.0 second (30 ticks of 1/30s)
        repeat(30) { engine.step(1f / 30f) }
        val speedAfter1sKmh = engine.player.speedMs * 3.6f
        assertTrue("1s speed should be calm & progressive (was $speedAfter1sKmh km/h)", speedAfter1sKmh in 5f..35f)

        // Advance 2.0 more seconds (total 3.0s, still on the opening straight before curve)
        repeat(60) { engine.step(1f / 30f) }
        val speedAfter3sKmh = engine.player.speedMs * 3.6f
        assertTrue("3s speed should climb smoothly higher than 1s ($speedAfter3sKmh vs $speedAfter1sKmh)", speedAfter3sKmh > speedAfter1sKmh + 25f)
        assertTrue("Starter car speed stays realistic under 220 km/h (was $speedAfter3sKmh)", speedAfter3sKmh < 220f)
    }

    @Test
    fun plantedSteeringHasZeroDriftSlipAndWheelsSpinForward() {
        val engine = buildEngine(requiresInternet = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true
        engine.steerRightHeld = true
        engine.driftHeld = false

        repeat(45) { engine.step(1f / 30f) }

        assertEquals("Normal steering must not slide sideways (driftSlip == 0)", 0f, engine.player.driftSlip, 0.001f)
        assertTrue("Steering right should move lateral position right (> 0)", engine.player.lateral > 0.1f)
        assertTrue("Steering input should be positive when turning right", engine.player.steeringInput > 0.5f)
        assertTrue("Wheels must visibly spin forward as car rolls", engine.player.wheelSpinRad > 1f)
    }

    @Test
    fun rivalsKeepAdvancingDuringPlayerOfflineLockout() {
        val engine = buildEngine(requiresInternet = true, onlineRoomId = "room_test_1")
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true

        // Both player and rivals drive normally for 3 seconds
        repeat(90) { engine.step(1f / 30f) }
        val playerDistBeforeLock = engine.player.totalDistance
        val rivalBefore = engine.racers.first { !it.isPlayer }
        val rivalDistBeforeLock = rivalBefore.totalDistance
        val elapsedBefore = engine.elapsedMs

        // Now player loses internet in an online race! Only player car stops; rivals keep advancing!
        engine.isPlayerLockedOffline = true
        repeat(150) { engine.step(1f / 30f) } // 5 seconds offline

        assertTrue("Race clock must keep advancing in online race while player is offline", engine.elapsedMs > elapsedBefore + 4500L)
        assertEquals("Player car must stop completely when locked offline", 0f, engine.player.speedMs, 0.1f)
        assertEquals("Player car distance must stay frozen when locked offline", playerDistBeforeLock, engine.player.totalDistance, 0.01f)
        assertTrue(
            "Online rivals MUST keep advancing ahead while player is offline (${rivalBefore.totalDistance} vs $rivalDistBeforeLock)",
            rivalBefore.totalDistance > rivalDistBeforeLock + 40f
        )
    }

    @Test
    fun soloOfflineFreezesRivalsAndElapsedClock() {
        val engine = buildEngine(requiresInternet = true, onlineRoomId = null)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true

        repeat(90) { engine.step(1f / 30f) }
        val playerDistBefore = engine.player.totalDistance
        val rivalBefore = engine.racers.first { !it.isPlayer }
        val rivalDistBefore = rivalBefore.totalDistance
        val elapsedBefore = engine.elapsedMs

        engine.isPlayerLockedOffline = true
        repeat(120) { engine.step(1f / 30f) }

        assertEquals("Solo elapsed clock must freeze when offline", elapsedBefore, engine.elapsedMs)
        assertEquals("Solo player distance must stay frozen when offline", playerDistBefore, engine.player.totalDistance, 0.01f)
        assertEquals("Solo rival distance must stay frozen when offline", rivalDistBefore, rivalBefore.totalDistance, 0.01f)
    }

    @Test
    fun forfeitOfflinePlacesPlayerLastAndClearsLockFlag() {
        val engine = buildEngine(requiresInternet = true)
        engine.raceStarted = true
        engine.isPlayerLockedOffline = true
        repeat(30) { engine.step(1f / 30f) }

        engine.forfeitOffline()
        val snap = engine.snapshot()
        val outcome = snap.outcome

        assertTrue(snap.finished)
        assertFalse(engine.isPlayerLockedOffline)
        assertNotNull(outcome)
        assertTrue(outcome?.forfeitedOffline == true)
        assertEquals(engine.racers.size, outcome?.position)
    }

    @Test
    fun noAutoSteerDrivingStraightKeepsHeadingConstant() {
        val engine = buildEngine(requiresInternet = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true
        engine.steerLeftHeld = false
        engine.steerRightHeld = false

        val initialHeading = engine.player.headingRad
        // Drive straight for 2 seconds without touching steering (before any curved corner wall hit)
        repeat(60) { engine.step(1f / 30f) }

        assertEquals("Steering input must stay zero when untouched", 0f, engine.player.steeringInput, 0.001f)
        assertEquals("Car must NOT auto-steer when player lets go", initialHeading, engine.player.headingRad, 0.02f)
    }

    @Test
    fun solidCarCollisionSeparatesOverlappingCars() {
        val engine = buildEngine(requiresInternet = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f

        val a = engine.player
        val b = engine.racers.first { !it.isPlayer }
        // Place cars overlapping side-by-side at the same track position
        b.worldX = a.worldX + 0.6f
        b.worldZ = a.worldZ
        b.velX = -6f
        b.velZ = 20f
        a.velX = 6f
        a.velZ = 20f
        a.speedMs = 21f
        b.speedMs = 21f

        val beforeDist = kotlin.math.hypot((b.worldX - a.worldX).toDouble(), (b.worldZ - a.worldZ).toDouble()).toFloat()
        engine.step(1f / 60f)
        val afterDist = kotlin.math.hypot((b.worldX - a.worldX).toDouble(), (b.worldZ - a.worldZ).toDouble()).toFloat()

        assertTrue("Solid collision MUST separate overlapping cars (before=$beforeDist, after=$afterDist)", afterDist > beforeDist + 0.8f)
    }

    @Test
    fun allBodyStylesHaveValidSeparateWheelLayouts() {
        for (style in BodyStyle.entries) {
            val wl = MeshBuilder.carWheelLayout(style)
            assertTrue("wheelZ > 0 for $style", wl.wheelZ > 1.0f)
            assertTrue("wheelX > 0 for $style", wl.wheelX > 0.7f)
            assertTrue("wheelR > 0 for $style", wl.wheelR > 0.25f)
            assertTrue("rearR >= wheelR for $style", wl.rearR >= wl.wheelR)
            assertTrue("frontW > 0 for $style", wl.frontW > 0.2f)
            assertTrue("rearW >= frontW for $style", wl.rearW >= wl.frontW)
        }
    }

    @Test
    fun pickupSoundIsSilentNoOp() {
        val audio = AudioEngine().apply {
            isMuted = false
            sfxMuted = false
        }
        // Should return immediately without crashing or allocating audio tracks
        audio.playPickup()
    }

    @Test
    fun carDoesNotAccelerateWithoutThrottle() {
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = true)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = false

        repeat(90) { engine.step(1f / 30f) }

        assertEquals("Car must stay stopped when GAZ pedal is not held", 0f, engine.player.speedMs, 0.001f)
    }

    @Test
    fun joystickSteeringTurnsCarAndReturnsZero() {
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = true)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true
        engine.useJoystickControls = true
        engine.joystickSteerValue = -0.8f

        repeat(45) { engine.step(1f / 30f) }
        assertTrue("Left joystick input should steer left (negative lateral)", engine.player.lateral < -0.05f)
        assertTrue("Steering input should be negative", engine.player.steeringInput < -0.4f)

        engine.joystickSteerValue = 0f
        repeat(30) { engine.step(1f / 30f) }
        assertEquals("Releasing joystick returns steering input to 0", 0f, engine.player.steeringInput, 0.05f)
    }

    @Test
    fun bankedRoadSurfaceHeightAndPitchMatchTrack() {
        val track = TrackGeometry(TrackId.NEON_BAY)
        val banked = track.samples.maxByOrNull { kotlin.math.abs(it.bank) }!!
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = true)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true

        val latM = 7.0f
        val expectedY = banked.pos.y + banked.right.y * latM
        val p = banked.pos + banked.right * latM
        engine.player.worldX = p.x
        engine.player.worldZ = p.z
        engine.player.lastTrackS = banked.s
        engine.step(1f / 60f)

        assertEquals("Car Y must match banked road edge elevation (no ground clipping)", expectedY, engine.player.worldY, 0.25f)
        val expectedPitch = kotlin.math.asin(banked.forward.y.coerceIn(-0.62f, 0.62f))
        assertEquals("Car pitch must match road slope", expectedPitch, engine.player.worldPitchRad, 0.05f)
    }

    @Test
    fun fifteenOriginalWeaponsExistAndRivalsStartEmptyHanded() {
        assertEquals("Apex Blitz must have exactly 15 original weapons/power-ups (5 Base + 10 Legendary)", 15, com.example.data.PowerUpType.entries.size)
        assertEquals("Exactly 5 Base power-ups required", 5, com.example.data.PowerUpType.basePowers.size)
        assertEquals("Exactly 10 Legendary power-ups required", 10, com.example.data.PowerUpType.legendaryPowers.size)
        val names = com.example.data.PowerUpType.entries.map { it.name }.toSet()
        for (oldBlur in listOf("SHUNT", "BOLT", "BARGE", "NITRO", "MINE", "SHIELD", "REPAIR", "SHOCK")) {
            assertFalse("Old Blur weapon $oldBlur must be replaced", oldBlur in names)
        }

        val engine = buildEngine(requiresInternet = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true
        // Clear track pickups so we prove empty-handed AI cannot cheat and fire weapons!
        engine.racers.filter { !it.isPlayer }.forEach {
            assertTrue("Rival ${it.name} must start with 0 weapons!", it.aiSlots.isEmpty())
            it.aiAttackCooldown = 0.01f
        }
        repeat(15) { engine.step(1f / 30f) }
        val cheated = engine.projectiles.any { it.ownerId != engine.player.id } ||
            engine.mines.any { it.ownerId != engine.player.id } ||
            engine.arcBeams.isNotEmpty()
        assertFalse("Empty-handed rivals must NEVER fire cheating weapons!", cheated)
    }

    @Test
    fun aggressiveRivalsFireOnlyPickedUpWeaponsAndConsumeThem() {
        val engine = buildEngine(requiresInternet = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true
        val shooter = engine.racers.first { !it.isPlayer }
        // Place shooter cleanly right behind player with a picked-up PLASMA_LANCE
        val sBehind = TrackGeometry(TrackId.NEON_BAY).sampleAtDistance(engine.player.totalDistance - 24f)
        shooter.worldX = sBehind.pos.x; shooter.worldY = sBehind.pos.y; shooter.worldZ = sBehind.pos.z
        shooter.totalDistance = engine.player.totalDistance - 24f
        shooter.lastTrackS = sBehind.s
        shooter.aiSlots.add(com.example.game.PowerUpSlot(com.example.data.PowerUpType.PLASMA_LANCE, 1))
        shooter.aiAttackCooldown = 0.01f

        repeat(10) { engine.step(1f / 30f) }
        val fired = engine.projectiles.any { it.ownerId == shooter.id } ||
            engine.player.integrity < engine.player.maxIntegrity ||
            engine.player.burnTimer > 0f
        assertTrue("Rival holding a picked-up weapon must fire it aggressively", fired)
        assertTrue("Rival must consume its weapon slot after firing", shooter.aiSlots.isEmpty())
    }

    @Test
    fun allTracksAreLongWithShortcutsAndRavineTracksHaveDropOffs() {
        val ravineTracks = setOf(TrackId.CANYON_RUN, TrackId.REDLINE_GORGE, TrackId.STORM_COAST)
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            assertTrue(
                "Track $id must be crisp and halved in length (>= 3800 m, was ${track.totalLength} m)",
                track.totalLength >= 3800f
            )
            assertTrue(
                "Track $id must define shortcut zones",
                track.shortcutZones.isNotEmpty()
            )
            if (id in ravineTracks) {
                assertTrue(
                    "Ravine track $id must define cliffside ravine zones",
                    track.ravineZones.isNotEmpty()
                )
            }
        }
    }

    @Test
    fun armorBarIsReinforcedAgainstHits() {
        val engine = buildEngine(requiresInternet = false)
        assertTrue("Player maxIntegrity should be reinforced (>= 220f, was ${engine.player.maxIntegrity})", engine.player.maxIntegrity >= 220f)
        val rival = engine.racers.first { !it.isPlayer }
        assertTrue("Rival maxIntegrity should be reinforced (>= 200f, was ${rival.maxIntegrity})", rival.maxIntegrity >= 200f)
    }

    @Test
    fun aiRivalsAttackClosestOpponentIncludingOtherAi() {
        val track = TrackGeometry(TrackId.NEON_BAY)
        val carSpec = GameCatalog.cars.first()
        val ownedCar = OwnedCar(
            carModelId = carSpec.id,
            paintHex = "#14264A",
            rimHex = "#E2E8F0",
            underglowHex = "#FFFFFF",
            liveryIndex = 0
        )
        val config = RaceConfig(
            trackId = TrackId.NEON_BAY,
            laps = 1,
            carSpec = carSpec,
            ownedCar = ownedCar,
            playerName = "TestDriver",
            isFriendlyRace = false,
            totalRacersCount = 3,
            requiresInternet = false
        )
        val engine = RaceEngine(config, track, AudioEngine().apply { isMuted = true }, "player_uid_1")
        engine.raceStarted = true
        engine.countdownTimer = 0f

        val aiA = engine.racers.first { !it.isPlayer }
        val aiB = engine.racers.first { !it.isPlayer && it.id != aiA.id }

        // Move player far away so aiA's closest opponent is unambiguously aiB
        val farSample = track.sampleAtDistance(track.totalLength * 0.5f)
        engine.player.worldX = farSample.pos.x
        engine.player.worldY = farSample.pos.y
        engine.player.worldZ = farSample.pos.z
        engine.player.lastTrackS = farSample.s
        engine.player.totalDistance = farSample.s

        val sA = track.sampleAtDistance(120f)
        val sB = track.sampleAtDistance(148f)
        aiA.worldX = sA.pos.x; aiA.worldY = sA.pos.y; aiA.worldZ = sA.pos.z
        aiA.lastTrackS = sA.s; aiA.totalDistance = sA.s
        aiA.headingRad = kotlin.math.atan2(sA.forward.x, sA.forward.z)
        aiA.lateral = 0f
        aiA.aiSlots.add(com.example.game.PowerUpSlot(com.example.data.PowerUpType.PLASMA_LANCE, 1))
        aiA.aiAttackCooldown = 0.01f
        aiB.worldX = sB.pos.x; aiB.worldY = sB.pos.y; aiB.worldZ = sB.pos.z
        aiB.lastTrackS = sB.s; aiB.totalDistance = sB.s
        aiB.headingRad = kotlin.math.atan2(sB.forward.x, sB.forward.z)
        aiB.lateral = 0f
        aiB.aiAttackCooldown = 10f
        aiB.integrity = aiB.maxIntegrity

        repeat(5) { engine.step(1f / 30f) }

        val firedByA = engine.projectiles.any { it.ownerId == aiA.id }
        assertTrue("AI rival holding PLASMA_LANCE should fire at closer AI opponent even when player is far away", firedByA)
        assertTrue("AI rival should consume its picked-up weapon slot after firing", aiA.aiSlots.isEmpty())
    }

    @Test
    fun drivingOffRavineEdgeTriggersExplosionWreck() {
        val track = TrackGeometry(TrackId.CANYON_RUN)
        val ravineSample = track.samples.first { it.ravineSide != 0 }
        val carSpec = GameCatalog.cars.first()
        val ownedCar = OwnedCar(
            carModelId = carSpec.id,
            paintHex = "#14264A",
            rimHex = "#E2E8F0",
            underglowHex = "#FFFFFF",
            liveryIndex = 0
        )
        val config = RaceConfig(
            trackId = TrackId.CANYON_RUN,
            laps = 1,
            carSpec = carSpec,
            ownedCar = ownedCar,
            playerName = "TestDriver",
            isFriendlyRace = true,
            totalRacersCount = 2,
            requiresInternet = false
        )
        val engine = RaceEngine(config, track, AudioEngine().apply { isMuted = true }, "player_uid_1")
        engine.raceStarted = true
        engine.countdownTimer = 0f

        val beyondEdge = track.roadHalfWidth + 2.2f
        val flatRight = com.example.game.Vec3(ravineSample.right.x, 0f, ravineSample.right.z).normalized()
        val offPos = ravineSample.pos + flatRight * (ravineSample.ravineSide * beyondEdge)
        engine.player.worldX = offPos.x
        engine.player.worldY = offPos.y
        engine.player.worldZ = offPos.z
        engine.player.lastTrackS = ravineSample.s
        engine.player.speedMs = 20f

        engine.step(1f / 30f)

        assertTrue("Falling off ravine edge must trigger wreck explosion timer", engine.player.wreckTimer > 0f)
        assertEquals("Falling off ravine edge must zero integrity before respawn", 0f, engine.player.integrity, 0.01f)
        assertTrue("Wreck explosion MUST spawn real fire flames (kind 1)", engine.particles.any { it.kind == 1 })
        assertTrue("Wreck explosion MUST spawn thick rising smoke (kind 0)", engine.particles.any { it.kind == 0 })
    }

    @Test
    fun carCollisionNearWallNeverPushesCarThroughConcreteBarrier() {
        val track = TrackGeometry(TrackId.NEON_BAY)
        val straightIdx = track.samples.indexOfFirst { s ->
            !s.inDoubleRoad && s.shortcutSide == 0 && s.ravineSide == 0 && kotlin.math.abs(s.bank) < 0.05f &&
                track.branches.none { kotlin.math.abs(s.s - it.entryS) < 150f || kotlin.math.abs(s.s - it.exitS) < 150f }
        }
        val straightSample = track.samples[straightIdx]
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f

        val flatRight = com.example.game.Vec3(straightSample.right.x, 0f, straightSample.right.z).normalized()
        val flatFwd = com.example.game.Vec3(straightSample.forward.x, 0f, straightSample.forward.z).normalized()
        val a = engine.player
        val b = engine.racers.first { !it.isPlayer }

        // Wedge player against right wall and ram b straight into player from the left
        val posA = straightSample.pos + flatRight * (track.roadHalfWidth - 1.6f)
        val posB = straightSample.pos + flatRight * (track.roadHalfWidth - 2.6f)
        a.worldX = posA.x; a.worldY = posA.y; a.worldZ = posA.z; a.lastTrackS = straightSample.s
        a.headingRad = kotlin.math.atan2(flatFwd.x, flatFwd.z)
        b.worldX = posB.x; b.worldY = posB.y; b.worldZ = posB.z; b.lastTrackS = straightSample.s
        b.headingRad = kotlin.math.atan2(flatFwd.x, flatFwd.z)
        b.velX = flatRight.x * 20f; b.velZ = flatRight.z * 20f

        engine.step(1f / 30f)

        val projA = track.projectOntoTrack(a.worldX, a.worldZ, a.lastTrackS)
        assertTrue(
            "Post-collision containment MUST prevent car from clipping inside concrete wall (lat=${projA.lateralMeters}, hw=${track.roadHalfWidth})",
            kotlin.math.abs(projA.lateralMeters) <= track.roadHalfWidth - 1.38f
        )
    }

    @Test
    fun allTracksHaveTunnelsDoubleRoadsRealBranchesAndEarlyForks() {
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            assertTrue("Track $id must have underground tunnel zones", track.tunnelZones.isNotEmpty())
            assertTrue("Track $id must have double-road median zones", track.doubleZones.isNotEmpty())
            assertTrue("Track $id must have at least 3 separate BranchRoutes (was ${track.branches.size})", track.branches.size >= 3)
            assertTrue(
                "Track $id must expose an early visible branch within the first 12% of the lap",
                track.branches.any { it.entryIdx <= (track.samples.size * 0.12f).toInt() }
            )
            assertTrue(
                "Track $id must include at least one UNDERGROUND_TUNNEL branch",
                track.branches.any { it.kind == com.example.game.BranchKind.UNDERGROUND_TUNNEL }
            )
            assertTrue(
                "Track $id must include glowing branch fork/merge portal arches (kind 17)",
                track.scenery.any { it.kind == 17 }
            )
            for (br in track.branches) {
                var maxSep = 0f
                for (bs in br.samples) {
                    var bestDistSq = Float.MAX_VALUE
                    for (ms in track.samples) {
                        val dx = bs.pos.x - ms.pos.x
                        val dy = bs.pos.y - ms.pos.y
                        val dz = bs.pos.z - ms.pos.z
                        val d2 = dx * dx + dy * dy + dz * dz
                        if (d2 < bestDistSq) bestDistSq = d2
                    }
                    val dist = kotlin.math.sqrt(bestDistSq)
                    if (dist > maxSep) maxSep = dist
                }
                assertTrue(
                    "Branch ${br.name} on $id must physically diverge >= 10m from main road (maxSep=$maxSep)",
                    maxSep >= 10f
                )
            }
        }
    }

    @Test
    fun allTracksHaveDistinctModernSceneryProfiles() {
        val neon = TrackGeometry(TrackId.NEON_BAY).scenery.map { it.kind }.toSet()
        val canyon = TrackGeometry(TrackId.CANYON_RUN).scenery.map { it.kind }.toSet()
        val docks = TrackGeometry(TrackId.MIDNIGHT_DOCKS).scenery.map { it.kind }.toSet()
        val desert = TrackGeometry(TrackId.SOLAR_DESERT).scenery.map { it.kind }.toSet()
        val alpine = TrackGeometry(TrackId.REDLINE_GORGE).scenery.map { it.kind }.toSet()
        val coast = TrackGeometry(TrackId.STORM_COAST).scenery.map { it.kind }.toSet()
        val sakura = TrackGeometry(TrackId.SAKURA_PASS).scenery.map { it.kind }.toSet()
        val jungle = TrackGeometry(TrackId.EMERALD_JUNGLE).scenery.map { it.kind }.toSet()

        assertTrue("NEON_BAY should feature overhead glass skywalks (kind 21) and palms (kind 20)", 21 in neon && 20 in neon)
        assertTrue("CANYON_RUN should feature sculpted sandstone mesas (kind 1) and NO roadside houses (kind 7/15)", 1 in canyon && 7 !in canyon && 15 !in canyon)
        assertTrue("MIDNIGHT_DOCKS should feature twilight trees (kind 4) and distant skyline towers (kind 0)", 4 in docks && 0 in docks)
        assertTrue("SOLAR_DESERT should feature Saguaro cacti (kind 25), wind turbines (kind 18), and mesas (kind 1) with NO houses", 25 in desert && 18 in desert && 1 in desert && 7 !in desert)
        assertTrue("REDLINE_GORGE should feature alpine evergreens (kind 4) and snow-capped peaks (kind 1)", 4 in alpine && 1 in alpine)
        assertTrue("STORM_COAST should feature a coastal lighthouse (kind 19)", 19 in coast)
        assertTrue("SAKURA_PASS should feature vermilion torii gates (kind 22) and cherry blossoms (kind 23)", 22 in sakura && 23 in sakura)
        assertTrue("EMERALD_JUNGLE should feature mossy stone viaduct arches (kind 26) and rainforest canopy trees (kind 24)", 26 in jungle && 24 in jungle)

        val signatures = TrackId.entries.map { id ->
            TrackGeometry(id).scenery.map { it.kind }.toSet()
        }.toSet()
        assertTrue("Tracks should have distinct scenery kind combinations (unique=${signatures.size})", signatures.size >= 6)
    }

    @Test
    fun sixteenDistinctTracksWithCoralBeachFreeInQuickRace() {
        assertEquals("App must expose 16 race locations", 16, TrackId.entries.size)
        val freeTracks = TrackId.entries.filter { it.quickRaceFree }
        assertEquals("4 tracks must be unlocked in Quick Race (was $freeTracks)", 4, freeTracks.size)
        assertTrue(TrackId.SAKURA_PASS in TrackId.entries)
        assertTrue(TrackId.EMERALD_JUNGLE in TrackId.entries)
        assertTrue(TrackId.HIGHWAY_SIERRA in TrackId.entries)
        assertTrue(TrackId.ALPINE_SNOW in TrackId.entries)
        assertTrue(TrackId.REDWOOD_FOREST in TrackId.entries)
        assertTrue(TrackId.CONTAINER_PORT in TrackId.entries)
        assertTrue(TrackId.SUNSET_SUBURBS in TrackId.entries)
        assertTrue(TrackId.CORAL_BEACH in TrackId.entries)

        for (id in TrackId.entries) {
            val kinds = TrackGeometry(id).scenery.map { it.kind }.toSet()
            assertTrue("Track $id must spawn roadside brand billboards (kind 10)", 10 in kinds)
        }
        val suburbs = TrackGeometry(TrackId.SUNSET_SUBURBS).scenery.map { it.kind }.toSet()
        val port = TrackGeometry(TrackId.CONTAINER_PORT).scenery.map { it.kind }.toSet()
        assertTrue("SUNSET_SUBURBS must contain residential houses (kind 27)", 27 in suburbs)
        assertTrue("CONTAINER_PORT must contain stacked shipping containers (kind 28) and warehouses (kind 29)", 28 in port && 29 in port)
    }

    @Test
    fun finishCinematicTimeAdvancesInSlowMotion() {
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.player.finished = true
        val before = engine.finishCinematicTime
        engine.step(0.05f)
        assertTrue("finishCinematicTime must advance once player finishes", engine.finishCinematicTime > before)
        assertTrue("finishCinematicTime must be reflected in HUD snapshot", engine.snapshot().finishCinematicTime > 0f)
    }

    @Test
    fun doubleRoadCenterMedianBlocksCarsSolidly() {
        val track = TrackGeometry(TrackId.NEON_BAY)
        val medSample = track.samples.first { it.inDoubleRoad && !it.onBridge }
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = true)
        engine.raceStarted = true
        engine.countdownTimer = 0f

        val flatRight = com.example.game.Vec3(medSample.right.x, 0f, medSample.right.z).normalized()
        val flatFwd = com.example.game.Vec3(medSample.forward.x, 0f, medSample.forward.z).normalized()
        val posNearMedian = medSample.pos + flatRight * 0.25f
        engine.player.worldX = posNearMedian.x
        engine.player.worldY = posNearMedian.y
        engine.player.worldZ = posNearMedian.z
        engine.player.lastTrackS = medSample.s
        engine.player.prevMainLatSign = 1f
        engine.player.headingRad = kotlin.math.atan2(flatFwd.x, flatFwd.z)
        engine.player.velX = flatFwd.x * 16f - flatRight.x * 8f
        engine.player.velZ = flatFwd.z * 16f - flatRight.z * 8f
        engine.player.speedMs = 18f

        engine.step(1f / 30f)

        val afterProj = track.projectOntoTrack(engine.player.worldX, engine.player.worldZ, engine.player.lastTrackS)
        assertTrue(
            "Double-road concrete median MUST block car from crossing center (lat=${afterProj.lateralMeters})",
            kotlin.math.abs(afterProj.lateralMeters) >= TrackGeometry.DOUBLE_ROAD_MEDIAN_HALF_WIDTH + 0.95f
        )
    }

    @Test
    fun undergroundBranchSwitchesActiveRouteAndLowersElevation() {
        val track = TrackGeometry(TrackId.NEON_BAY)
        val ugBranch = track.branches.first { it.kind == com.example.game.BranchKind.UNDERGROUND_TUNNEL }
        val entryMain = track.samples[ugBranch.entryIdx + 1]
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = true)
        engine.raceStarted = true
        engine.countdownTimer = 0f

        val flatRight = com.example.game.Vec3(entryMain.right.x, 0f, entryMain.right.z).normalized()
        val flatFwd = com.example.game.Vec3(entryMain.forward.x, 0f, entryMain.forward.z).normalized()
        val mouthPos = entryMain.pos + flatRight * (ugBranch.sideSign * (track.roadHalfWidth - 0.6f))
        engine.player.worldX = mouthPos.x
        engine.player.worldY = mouthPos.y
        engine.player.worldZ = mouthPos.z
        engine.player.lastTrackS = entryMain.s
        engine.player.headingRad = kotlin.math.atan2(flatFwd.x, flatFwd.z)
        engine.player.velX = flatFwd.x * 15f
        engine.player.velZ = flatFwd.z * 15f
        engine.player.speedMs = 15f

        engine.step(1f / 30f)
        assertEquals("Player entering underground mouth must switch onto BranchRoute", ugBranch.id, engine.player.activeBranchId)

        // Move midway along the underground branch and confirm worldY tracks below entry elevation
        val midSample = ugBranch.samples[ugBranch.samples.size / 2]
        engine.player.worldX = midSample.pos.x
        engine.player.worldZ = midSample.pos.z
        engine.player.branchS = midSample.s
        engine.player.velX = midSample.forward.x * 12f
        engine.player.velZ = midSample.forward.z * 12f
        engine.player.speedMs = 12f

        engine.step(1f / 30f)
        assertTrue(
            "Underground branch must lower car Y well below main entry elevation (carY=${engine.player.worldY}, entryY=${entryMain.pos.y})",
            engine.player.worldY < entryMain.pos.y - 4f
        )
    }

    @Test
    fun economyRequiresRealEffortForEvenSecondCar() {
        val secondCar = GameCatalog.cars[1]
        assertTrue("Second car should cost >= 10000 CR (was ${secondCar.unlockCost})", secondCar.unlockCost >= 10000)
        assertTrue("Starting credits default should be tight (<= 500 CR)", com.example.data.PlayerProfile().credits <= 500L)
        val firstReward = GameCatalog.careerEvents.first().rewardCredits
        assertTrue("First career event should reward ~400..700 CR so ~20 wins buys car #2 (was $firstReward)", firstReward in 400..700)
        assertEquals("5 Career modes must exist", 5, com.example.data.CareerMode.entries.size)
        assertTrue("30-racer career events must exist", GameCatalog.careerEvents.any { it.totalRacers == 30 })
        assertEquals("Top car must be Class S", com.example.data.CarClass.S, GameCatalog.carClass(GameCatalog.cars.last()))
    }

    @Test
    fun strictCollinearTargetingRejectsFlankAndRearOnForwardTap() {
        val track = TrackGeometry(TrackId.NEON_BAY)
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f

        val base = track.sampleAtDistance(120f)
        val flatFwd = com.example.game.Vec3(base.forward.x, 0f, base.forward.z).normalized()
        val flatRight = com.example.game.Vec3(base.right.x, 0f, base.right.z).normalized()
        val heading = kotlin.math.atan2(flatFwd.x, flatFwd.z)

        val p = engine.player
        p.worldX = base.pos.x; p.worldY = base.pos.y; p.worldZ = base.pos.z
        p.lastTrackS = base.s; p.totalDistance = base.s
        p.headingRad = heading; p.lateral = 0f

        val rivals = engine.racers.filter { !it.isPlayer }
        // Push everyone far away first
        val far = track.sampleAtDistance(track.totalLength * 0.5f)
        rivals.forEach {
            it.worldX = far.pos.x; it.worldY = far.pos.y; it.worldZ = far.pos.z
            it.totalDistance = far.s; it.lastTrackS = far.s; it.lateral = 0f
        }

        val flank = rivals[0]
        val rear = rivals[1]
        val aligned = rivals[2]

        // Flank rival: ahead slightly, but far off to the right lane
        val flankPos = base.pos + flatFwd * 22f + flatRight * 9f
        flank.worldX = flankPos.x; flank.worldY = flankPos.y; flank.worldZ = flankPos.z
        flank.totalDistance = base.s + 22f; flank.lateral = 0.8f

        // Rear rival: directly behind player
        val rearPos = base.pos - flatFwd * 22f
        rear.worldX = rearPos.x; rear.worldY = rearPos.y; rear.worldZ = rearPos.z
        rear.totalDistance = base.s - 22f; rear.lateral = 0f

        assertEquals(
            "Forward tap must reject flank and rear rivals",
            null,
            engine.findStrictlyAlignedTarget(p, forward = true, maxDist = 120f)
        )
        assertEquals(
            "Rear tap must lock straight-behind rival",
            rear.id,
            engine.findStrictlyAlignedTarget(p, forward = false, maxDist = 120f)?.id
        )

        // Now place aligned rival dead ahead
        val aheadPos = base.pos + flatFwd * 28f
        aligned.worldX = aheadPos.x; aligned.worldY = aheadPos.y; aligned.worldZ = aheadPos.z
        aligned.totalDistance = base.s + 28f; aligned.lateral = 0.05f

        assertEquals(
            "Forward tap must lock dead-ahead aligned rival",
            aligned.id,
            engine.findStrictlyAlignedTarget(p, forward = true, maxDist = 120f)?.id
        )
    }

    @Test
    fun solidSceneryPropsStayClearOfMainRoadSurface() {
        val solidKinds = setOf(0, 1, 3, 4, 5, 6, 7, 11, 12, 15, 16, 18, 19, 20, 23, 24, 25)
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            val minClear = track.roadHalfWidth + 4f
            for (prop in track.scenery) {
                if (prop.kind !in solidKinds) continue
                var bestDist = Float.MAX_VALUE
                for (ms in track.samples) {
                    val dx = prop.pos.x - ms.pos.x
                    val dz = prop.pos.z - ms.pos.z
                    val d = kotlin.math.hypot(dx.toDouble(), dz.toDouble()).toFloat()
                    if (d < bestDist) bestDist = d
                }
                assertTrue(
                    "Solid prop kind=${prop.kind} on $id must stay >= $minClear m from road center (was $bestDist m)",
                    bestDist >= minClear
                )
            }
        }
    }

    @Test
    fun allTracksHaveCleanTunnelsAndContinuousBranchApproaches() {
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            for (i in track.samples.indices) {
                val s = track.samples[i]
                assertTrue(
                    "Track $id idx=$i cannot be both inTunnel and onBridge",
                    !(s.inTunnel && s.onBridge)
                )
                assertTrue(
                    "Track $id idx=$i cannot have median inside tunnel",
                    !(s.inTunnel && s.inDoubleRoad)
                )
                assertTrue(
                    "Track $id idx=$i cannot have tunnel wall across open branch mouth",
                    !(s.inTunnel && s.shortcutSide != 0)
                )
            }
            for (br in track.branches) {
                val eMain = track.samples[br.entryIdx]
                val xMain = track.samples[br.exitIdx]
                val bStart = br.samples.first()
                val bEnd = br.samples.last()
                assertTrue(
                    "Branch ${br.name} on $id entry Y gap too large (startY=${bStart.pos.y}, mainY=${eMain.pos.y})",
                    kotlin.math.abs(bStart.pos.y - eMain.pos.y) <= 0.8f
                )
                assertTrue(
                    "Branch ${br.name} on $id exit Y gap too large (endY=${bEnd.pos.y}, mainY=${xMain.pos.y})",
                    kotlin.math.abs(bEnd.pos.y - xMain.pos.y) <= 0.8f
                )
            }
        }
    }

    @Test
    fun newPowerUpsRepairKitAndAegisShieldWorkCorrectly() {
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = true)
        engine.raceStarted = true
        engine.countdownTimer = 0f

        engine.player.integrity = 60f
        engine.player.shieldTimer = 0f
        engine.slots.clear()
        engine.slots.add(com.example.game.PowerUpSlot(com.example.data.PowerUpType.REPAIR_KIT, 1))
        engine.activeSlotIndex = 0
        engine.triggerPowerUp(reverse = false)

        assertTrue("REPAIR_KIT must restore player integrity above 60f (was ${engine.player.integrity})", engine.player.integrity > 60f)
        assertTrue("REPAIR_KIT must consume its slot", engine.slots.isEmpty())

        engine.slots.add(com.example.game.PowerUpSlot(com.example.data.PowerUpType.AEGIS_SHIELD, 1))
        engine.activeSlotIndex = 0
        engine.triggerPowerUp(reverse = false)

        assertTrue("AEGIS_SHIELD must activate protective dome timer (was ${engine.player.shieldTimer})", engine.player.shieldTimer > 3f)
        assertTrue("AEGIS_SHIELD must consume its slot", engine.slots.isEmpty())
    }

    @Test
    fun allTracksHaveDiverseShortcutTypesAndDramaticElevation() {
        assertEquals(
            "BranchKind should define 6 distinct shortcut/route types",
            6,
            com.example.game.BranchKind.entries.size
        )
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            val kinds = track.branches.map { it.kind }.toSet()
            assertTrue(
                "Track $id must feature at least 4 distinct shortcut kinds (found ${kinds.size}: $kinds)",
                kinds.size >= 4
            )
            val minY = track.samples.minOf { it.pos.y }
            val maxY = track.samples.maxOf { it.pos.y }
            val swing = maxY - minY
            assertTrue(
                "Track $id must have dramatic elevation variation >= 18m (found ${swing}m)",
                swing >= 18f
            )
        }
    }

    @Test
    fun rankingAcrossBranchMatchesMainRoadAndNoFalseThreatForRivalsAhead() {
        val track = TrackGeometry(TrackId.SKY_BRIDGE)
        val carSpec = GameCatalog.cars.first()
        val ownedCar = OwnedCar(
            carModelId = carSpec.id,
            paintHex = "#14264A",
            rimHex = "#E2E8F0",
            underglowHex = "#FFFFFF",
            liveryIndex = 0
        )
        val config = RaceConfig(
            trackId = TrackId.SKY_BRIDGE,
            laps = 2,
            carSpec = carSpec,
            ownedCar = ownedCar,
            playerName = "TestDriver",
            isFriendlyRace = false,
            totalRacersCount = 3,
            requiresInternet = false
        )
        val engine = RaceEngine(config, track, AudioEngine().apply { isMuted = true }, "player_uid_1")
        engine.raceStarted = true
        engine.countdownTimer = 0f

        val branch = track.branches.first()
        val rivals = engine.racers.filter { !it.isPlayer }
        val rivalAhead = rivals[0]
        val otherRival = rivals.getOrNull(1)

        // Place player cleanly at branch entry mouth with an intentionally inflated totalDistance check guard
        val entryMain = track.samples[branch.entryIdx + 1]
        val flatRight = com.example.game.Vec3(entryMain.right.x, 0f, entryMain.right.z).normalized()
        val flatFwd = com.example.game.Vec3(entryMain.forward.x, 0f, entryMain.forward.z).normalized()
        val mouthPos = entryMain.pos + flatRight * (branch.sideSign * (track.roadHalfWidth - 0.6f))
        engine.player.worldX = mouthPos.x
        engine.player.worldY = mouthPos.y
        engine.player.worldZ = mouthPos.z
        engine.player.lastTrackS = entryMain.s
        engine.player.totalDistance = entryMain.s
        engine.player.headingRad = kotlin.math.atan2(flatFwd.x, flatFwd.z)
        engine.player.velX = flatFwd.x * 16f
        engine.player.velZ = flatFwd.z * 16f
        engine.player.speedMs = 16f

        // Place armed rival visibly 30m AHEAD of the player's actual entry position on the main road
        val aheadS = (entryMain.s + 30f) % track.totalLength
        val aheadSample = track.sampleAtDistance(aheadS)
        rivalAhead.worldX = aheadSample.pos.x
        rivalAhead.worldY = aheadSample.pos.y
        rivalAhead.worldZ = aheadSample.pos.z
        rivalAhead.lastTrackS = aheadS
        rivalAhead.totalDistance = aheadS
        rivalAhead.lateral = 0f
        rivalAhead.aiSlots.add(com.example.game.PowerUpSlot(com.example.data.PowerUpType.PLASMA_LANCE, 1))
        rivalAhead.aiAttackCooldown = 10f

        // Place second rival far behind so only rivalAhead is ahead
        if (otherRival != null) {
            val behindS = (branch.entryS - 180f + track.totalLength) % track.totalLength
            val behindSample = track.sampleAtDistance(behindS)
            otherRival.worldX = behindSample.pos.x
            otherRival.worldY = behindSample.pos.y
            otherRival.worldZ = behindSample.pos.z
            otherRival.lastTrackS = behindS
            otherRival.totalDistance = behindS
            otherRival.aiAttackCooldown = 10f
        }

        engine.step(1f / 30f)
        assertEquals("Player entering mouth should attach to branch", branch.id, engine.player.activeBranchId)
        assertTrue(
            "Player at branch entry MUST stay ranked behind rival visibly ahead on main road (pos=${engine.computePosition(engine.player)}, playerDist=${engine.player.totalDistance}, rivalDist=${rivalAhead.totalDistance})",
            engine.computePosition(engine.player) >= 2
        )
        assertFalse(
            "DANGER warning MUST NOT fire for an armed rival visibly ahead of the player",
            engine.snapshot().incomingThreat
        )

        // Move player to middle of branch, keep rival genuinely 30m ahead of that midpoint's real corridor position
        val midSample = branch.samples[branch.samples.size / 2]
        val midMainS = (branch.entryS + 0.5f * branch.mainSpanDist) % track.totalLength
        val midProjS = track.projectOntoTrack(midSample.pos.x, midSample.pos.z, midMainS).s
        val midAheadS = (midProjS + 30f) % track.totalLength
        val midAheadPt = track.sampleAtDistance(midAheadS)
        rivalAhead.worldX = midAheadPt.pos.x
        rivalAhead.worldY = midAheadPt.pos.y
        rivalAhead.worldZ = midAheadPt.pos.z
        rivalAhead.lastTrackS = midAheadS
        rivalAhead.totalDistance = midAheadS

        engine.player.worldX = midSample.pos.x
        engine.player.worldZ = midSample.pos.z
        engine.player.branchS = midSample.s
        engine.player.velX = midSample.forward.x * 14f
        engine.player.velZ = midSample.forward.z * 14f
        engine.player.speedMs = 14f

        engine.step(1f / 30f)
        assertTrue(
            "Player mid-branch MUST stay ranked behind rival visibly ahead (pos=${engine.computePosition(engine.player)}, playerDist=${engine.player.totalDistance}, rivalDist=${rivalAhead.totalDistance})",
            engine.computePosition(engine.player) >= 2
        )

        // Place rival strictly ahead past exit and confirm merge exit stays synchronized
        val exitAheadS = (branch.exitS + 20f) % track.totalLength
        val exitAheadPt = track.sampleAtDistance(exitAheadS)
        rivalAhead.worldX = exitAheadPt.pos.x
        rivalAhead.worldY = exitAheadPt.pos.y
        rivalAhead.worldZ = exitAheadPt.pos.z
        rivalAhead.lastTrackS = exitAheadS
        rivalAhead.totalDistance = exitAheadS

        val exitSample = branch.samples[branch.samples.size - 2]
        engine.player.worldX = exitSample.pos.x
        engine.player.worldZ = exitSample.pos.z
        engine.player.branchS = exitSample.s
        engine.player.velX = exitSample.forward.x * 15f
        engine.player.velZ = exitSample.forward.z * 15f
        engine.player.speedMs = 15f

        engine.step(1f / 30f)
        assertEquals("Player exiting branch should return to main circuit (-1)", -1, engine.player.activeBranchId)
        assertTrue(
            "Player after exiting branch MUST still rank behind rival ahead (pos=${engine.computePosition(engine.player)})",
            engine.computePosition(engine.player) >= 2
        )
        assertFalse(
            "DANGER warning MUST NOT fire after branch exit when rival is ahead",
            engine.snapshot().incomingThreat
        )
    }

    @Test
    fun allTracksBuildCompactMeshesWithoutOverflowOrHang() {
        val carSpec = GameCatalog.cars.first()
        val ownedCar = OwnedCar(
            carModelId = carSpec.id,
            paintHex = "#D91E26",
            rimHex = "#E2E8F0",
            underglowHex = "#FFFFFF",
            liveryIndex = 0
        )
        val audio = AudioEngine().apply { isMuted = true }
        val overBudget = mutableListOf<String>()
        for (trackId in TrackId.entries) {
            val t0 = System.nanoTime()
            val track = TrackGeometry(trackId)
            val trackMesh = MeshBuilder.buildTrackMesh(track)
            val structMesh = MeshBuilder.buildStructuresMesh(track)
            val sceneryMesh = MeshBuilder.buildSceneryMesh(track)
            val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
            val totalVerts = trackMesh.vertexCount + structMesh.vertexCount + sceneryMesh.vertexCount
            val memMb = (totalVerts * 44L) / (1024.0 * 1024.0)
            println("TRACK_MESH $trackId samples=${track.samples.size} props=${track.scenery.size} trackV=${trackMesh.vertexCount} structV=${structMesh.vertexCount} sceneryV=${sceneryMesh.vertexCount} totalV=$totalVerts memMB=${"%.1f".format(memMb)} ms=$elapsedMs")
            // Verify DESTRUCTION / race engine initializes and steps cleanly on every track
            val event = GameCatalog.careerEvents.firstOrNull { it.trackId == trackId }
            val cfg = RaceConfig(
                trackId = trackId,
                laps = 2,
                carSpec = carSpec,
                ownedCar = ownedCar,
                eventDef = event,
                playerName = "TestDriver",
                totalRacersCount = event?.totalRacers ?: 10,
                requiresInternet = false
            )
            val engine = RaceEngine(cfg, track, audio, "test_uid")
            engine.raceStarted = true
            engine.countdownTimer = 0f
            engine.throttleHeld = true
            repeat(10) { engine.step(1f / 30f) }
            assertTrue("Track $trackId player Y must stay finite", engine.player.worldY.isFinite())
            if (totalVerts >= 350_000) {
                overBudget.add("$trackId=$totalVerts(${"%.1f".format(memMb)}MB)")
            }
        }
        assertTrue("Tracks over 350k total vertices: $overBudget", overBudget.isEmpty())
    }

    @Test
    fun powerUpStrictCapInvariantAndLegendaryPrices() {
        val maxBaseLvl5 = com.example.data.PowerUpType.basePowers.maxOf { it.capacityAtLevel(5) }
        val minLegendaryLvl1 = com.example.data.PowerUpType.legendaryPowers.minOf { it.capacityAtLevel(1) }
        assertTrue(
            "Max BASE power at Lvl 5 ($maxBaseLvl5) must stay strictly below min LEGENDARY power at Lvl 1 ($minLegendaryLvl1)",
            maxBaseLvl5 < minLegendaryLvl1
        )
        for (base in com.example.data.PowerUpType.basePowers) {
            assertEquals("Base power $base must be free", 0, base.unlockCost)
            assertTrue("Base power $base capacity must increase per level", base.capacityAtLevel(5) > base.capacityAtLevel(1))
        }
        for (leg in com.example.data.PowerUpType.legendaryPowers) {
            assertTrue("Legendary power $leg unlock cost must be 15k..25k CR (was ${leg.unlockCost})", leg.unlockCost in 15000..25000)
            assertTrue("Legendary power $leg capacity must increase per level", leg.capacityAtLevel(5) > leg.capacityAtLevel(1))
        }
    }

    @Test
    fun adSlotCatalogRendersBlackForEmptyOrExpiredAndKeepsOwnAppBranding() {
        val now = 1_000_000L
        // Permanent own-app slot stays active
        val own = com.example.data.AdSlotCatalog.resolveSlot(
            remoteSlots = emptyMap(),
            trackId = TrackId.NEON_BAY,
            placement = com.example.data.AdSlotCatalog.PLACEMENT_OVERHEAD_CENTER,
            slotIndex = 0,
            nowMs = now
        )
        assertNotNull("Permanent Atelier TV slot must remain active", own)
        assertTrue(own!!.isPermanentOwnApp)

        // v1.0.1.3: Empty sponsor slot falls back to active own-app animated branding
        val emptySlot = com.example.data.AdSlotCatalog.resolveSlot(
            remoteSlots = emptyMap(),
            trackId = TrackId.NEON_BAY,
            placement = com.example.data.AdSlotCatalog.PLACEMENT_ROADSIDE,
            slotIndex = 1,
            nowMs = now
        )
        assertNotNull("Empty sponsor slot should default to own-app animated ad in v1.0.1.3", emptySlot)
        assertTrue(emptySlot!!.isPermanentOwnApp)

        // Expired remote ad slot falls back to active own-app animated branding
        val expiredRemote = mapOf(
            "NEON_BAY_roadside_1" to com.example.data.AdSlot(
                id = "NEON_BAY_roadside_1",
                slotId = "NEON_BAY_roadside_1",
                placement = com.example.data.AdSlotCatalog.PLACEMENT_ROADSIDE,
                trackScope = "NEON_BAY",
                slotIndex = 1,
                active = true,
                sponsorName = "Old Sponsor",
                expiresAtEpochMs = now - 1L
            )
        )
        val expiredResolved = com.example.data.AdSlotCatalog.resolveSlot(
            remoteSlots = expiredRemote,
            trackId = TrackId.NEON_BAY,
            placement = com.example.data.AdSlotCatalog.PLACEMENT_ROADSIDE,
            slotIndex = 1,
            nowMs = now
        )
        assertNotNull("Expired sponsor slot should fall back to own-app animated ad", expiredResolved)
        assertTrue(expiredResolved!!.isPermanentOwnApp)

        // Explicitly disabled remote slot still returns null -> pure black screen
        val disabledRemote = mapOf(
            "NEON_BAY_roadside_1" to com.example.data.AdSlot(
                id = "NEON_BAY_roadside_1",
                slotId = "NEON_BAY_roadside_1",
                placement = com.example.data.AdSlotCatalog.PLACEMENT_ROADSIDE,
                trackScope = "NEON_BAY",
                slotIndex = 1,
                active = false,
                sponsorId = "DISABLED"
            )
        )
        assertEquals(
            "Explicitly disabled slot must resolve to null (black screen)",
            null,
            com.example.data.AdSlotCatalog.resolveSlot(
                remoteSlots = disabledRemote,
                trackId = TrackId.NEON_BAY,
                placement = com.example.data.AdSlotCatalog.PLACEMENT_ROADSIDE,
                slotIndex = 1,
                nowMs = now
            )
        )

        // Active non-expired remote ad slot resolves cleanly
        val liveRemote = mapOf(
            "NEON_BAY_roadside_1" to com.example.data.AdSlot(
                id = "NEON_BAY_roadside_1",
                slotId = "NEON_BAY_roadside_1",
                placement = com.example.data.AdSlotCatalog.PLACEMENT_ROADSIDE,
                trackScope = "NEON_BAY",
                slotIndex = 1,
                active = true,
                sponsorName = "Live Sponsor",
                imageUrl = "https://example.com/ad.png",
                expiresAtEpochMs = now + 60_000L
            )
        )
        val resolved = com.example.data.AdSlotCatalog.resolveSlot(
            remoteSlots = liveRemote,
            trackId = TrackId.NEON_BAY,
            placement = com.example.data.AdSlotCatalog.PLACEMENT_ROADSIDE,
            slotIndex = 1,
            nowMs = now
        )
        assertEquals("Live Sponsor", resolved?.sponsorName)
    }

    @Test
    fun cryoLockFreezesThreeSecondsAndPowerCutSkidsFiveSecondsAndPhaseProtects() {
        val engine = buildEngine(requiresInternet = false, isFriendlyRace = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f

        val rival = engine.racers.first { !it.isPlayer }
        // Move other grid rivals out of forward lock-on range so assertions target `rival` deterministically
        for (other in engine.racers) {
            if (other.id != engine.player.id && other.id != rival.id) {
                other.totalDistance = engine.player.totalDistance - 250f
                other.worldX = engine.player.worldX - 300f
                other.worldZ = engine.player.worldZ - 300f
            }
        }
        // Place rival directly along the player's heading vector 22m ahead
        val fx = kotlin.math.sin(engine.player.headingRad)
        val fz = kotlin.math.cos(engine.player.headingRad)
        val ahead = TrackGeometry(TrackId.NEON_BAY).sampleAtDistance(engine.player.totalDistance + 22f)
        rival.worldX = engine.player.worldX + fx * 22f
        rival.worldY = ahead.pos.y
        rival.worldZ = engine.player.worldZ + fz * 22f
        rival.totalDistance = engine.player.totalDistance + 22f
        rival.lastTrackS = ahead.s
        rival.speedMs = 24f

        // Test CRYO_LOCK -> 3s freeze
        engine.slots.clear()
        engine.slots.add(com.example.game.PowerUpSlot(com.example.data.PowerUpType.CRYO_LOCK, 1))
        engine.activeSlotIndex = 0
        engine.triggerPowerUp(reverse = false)
        assertTrue("CRYO_LOCK must freeze rival for ~3s (was ${rival.freezeTimer})", rival.freezeTimer >= 2.8f)

        // Test POWER_CUT -> 5s electrical blackout
        engine.slots.add(com.example.game.PowerUpSlot(com.example.data.PowerUpType.POWER_CUT, 1))
        engine.activeSlotIndex = 0
        engine.triggerPowerUp(reverse = false)
        assertTrue("POWER_CUT must disable rival electronics for ~5s (was ${rival.powerCutTimer})", rival.powerCutTimer >= 4.8f)

        // Test PHASE_SHIFT -> activates ghost invulnerability timer
        engine.slots.add(com.example.game.PowerUpSlot(com.example.data.PowerUpType.PHASE_SHIFT, 1))
        engine.activeSlotIndex = 0
        engine.triggerPowerUp(reverse = false)
        assertTrue("PHASE_SHIFT must activate phaseTimer on player", engine.player.phaseTimer > 1.5f)
        assertTrue("HUD snapshot must report phaseActive=true", engine.snapshot().phaseActive)
    }

    @Test
    fun notificationPoolsHaveTwelveVariedMessagesAndAntiRepeatAndAppStringsResolve() {
        val allLangs = com.example.util.AppLocale.supportedLanguages.map { it.code }
        assertEquals("App must expose all 20 supported languages", 20, allLangs.size)
        for (lang in allLangs) {
            val pool = com.example.util.NotificationHelper.poolFor(lang)
            assertEquals("Notification pool for $lang must contain 12 messages", 12, pool.size)
            assertEquals("All titles for $lang must be distinct", 12, pool.map { it.first }.toSet().size)
            for (last in 0 until pool.size) {
                val next = com.example.util.NotificationHelper.pickNextIndex(pool.size, last, seed = last.toLong())
                assertTrue("pickNextIndex must never repeat lastIndex=$last for $lang", next != last)
            }
            val strings = com.example.util.AppStrings.forCode(lang)
            assertEquals("AppStrings.forCode($lang) must match exact langCode", lang, strings.langCode)
            assertTrue("shopTitle blank for $lang", strings.shopTitle.isNotBlank())
            assertTrue("careerTierName blank for $lang", strings.careerTierName(0).isNotBlank())
            for (p in com.example.data.PowerUpType.entries) {
                assertTrue("powerUpName blank for $p/$lang", GameCatalog.powerUpName(p, lang).isNotBlank())
                assertTrue("powerUpDescription blank for $p/$lang", GameCatalog.powerUpDescription(p, lang).isNotBlank())
            }
        }
        assertEquals("Power-Up Shop", com.example.util.AppStrings.forCode("en").shopTitle.let { if (it.equals("POWER-UP SHOP", true)) "Power-Up Shop" else it })
    }
}
