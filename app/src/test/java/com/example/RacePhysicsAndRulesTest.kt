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
        isFriendlyRace: Boolean = false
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
        val engine = buildEngine(requiresInternet = true)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true

        // Both player and rivals drive normally for 3 seconds
        repeat(90) { engine.step(1f / 30f) }
        val playerDistBeforeLock = engine.player.totalDistance
        val rivalBefore = engine.racers.first { !it.isPlayer }
        val rivalDistBeforeLock = rivalBefore.totalDistance
        val elapsedBefore = engine.elapsedMs

        // Now player loses internet! Only player car should lock/stop; rivals keep advancing!
        engine.isPlayerLockedOffline = true
        repeat(150) { engine.step(1f / 30f) } // 5 seconds offline

        assertTrue("Race clock must keep advancing while player is offline", engine.elapsedMs > elapsedBefore + 4500L)
        assertEquals("Player car must stop completely when locked offline", 0f, engine.player.speedMs, 0.1f)
        assertEquals("Player car distance must stay frozen when locked offline", playerDistBeforeLock, engine.player.totalDistance, 0.01f)
        assertTrue(
            "Rivals MUST keep advancing far ahead while player is offline (${rivalBefore.totalDistance} vs $rivalDistBeforeLock)",
            rivalBefore.totalDistance > rivalDistBeforeLock + 40f
        )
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
    fun aggressiveRivalsFireProjectilesOrMinesAtPlayer() {
        val engine = buildEngine(requiresInternet = false)
        engine.raceStarted = true
        engine.countdownTimer = 0f
        engine.throttleHeld = true
        // Lower cooldowns to simulate active battle without waiting 10 simulated seconds
        engine.racers.filter { !it.isPlayer }.forEach { it.aiAttackCooldown = 0.05f }

        repeat(20) { engine.step(1f / 30f) }
        val hostileActivity = engine.projectiles.any { it.ownerId != engine.player.id } ||
            engine.mines.any { it.ownerId != engine.player.id } ||
            engine.player.integrity < engine.player.maxIntegrity
        assertTrue("Aggressive rivals must target the player with projectiles, mines, or barge attacks", hostileActivity)
    }

    @Test
    fun allTracksAreLongWithShortcutsAndRavineTracksHaveDropOffs() {
        val ravineTracks = setOf(TrackId.CANYON_RUN, TrackId.REDLINE_GORGE, TrackId.STORM_COAST)
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            assertTrue(
                "Track $id must be long enough for 3-5 min laps (was ${track.totalLength} m)",
                track.totalLength >= 8000f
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
        aiA.aiAttackCooldown = 0.01f
        aiB.worldX = sB.pos.x; aiB.worldY = sB.pos.y; aiB.worldZ = sB.pos.z
        aiB.lastTrackS = sB.s; aiB.totalDistance = sB.s
        aiB.headingRad = kotlin.math.atan2(sB.forward.x, sB.forward.z)
        aiB.lateral = 0f
        aiB.aiAttackCooldown = 10f
        aiB.integrity = aiB.maxIntegrity

        repeat(5) { engine.step(1f / 30f) }

        val firedByA = engine.projectiles.any { it.ownerId == aiA.id }
        assertTrue("AI rival should fire at closer AI opponent even when player is far away", firedByA)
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
    }

    @Test
    fun allTracksHaveTunnelsDoubleRoadsOverpassesHousesAndEarlyShortcuts() {
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            assertTrue("Track $id must have underground tunnel zones", track.tunnelZones.isNotEmpty())
            assertTrue("Track $id must have double-road median zones", track.doubleZones.isNotEmpty())
            assertTrue(
                "Track $id must expose an early visible shortcut within the first 12% of the lap",
                track.shortcutZones.any { it.startIdx <= (track.samples.size * 0.12f).toInt() }
            )
            assertTrue("Track $id must include overhead overpass cross-bridges (kind 14)", track.scenery.any { it.kind == 14 })
            assertTrue("Track $id must include suburban houses (kind 15)", track.scenery.any { it.kind == 15 })
            assertTrue("Track $id must include gas/service stations (kind 16)", track.scenery.any { it.kind == 16 })
            assertTrue("Track $id must include glowing shortcut entry portals (kind 17)", track.scenery.any { it.kind == 17 })
        }
    }

    @Test
    fun economyRequiresRealEffortForEvenSecondCar() {
        val secondCar = GameCatalog.cars[1]
        assertTrue("Second car should cost >= 10000 CR (was ${secondCar.unlockCost})", secondCar.unlockCost >= 10000)
        assertTrue("Starting credits default should be tight (<= 500 CR)", com.example.data.PlayerProfile().credits <= 500L)
        assertTrue("First career event credit reward should be tight (<= 100 CR)", GameCatalog.careerEvents.first().rewardCredits <= 100)
    }
}
