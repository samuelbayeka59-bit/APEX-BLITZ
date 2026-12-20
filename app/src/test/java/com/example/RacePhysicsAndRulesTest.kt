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
}
