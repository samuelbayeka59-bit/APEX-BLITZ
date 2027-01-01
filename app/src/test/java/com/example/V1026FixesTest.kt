package com.example

import com.example.data.CareerMode
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.RaceConfig
import com.example.data.TrackId
import com.example.game.AudioEngine
import com.example.game.CitySpeedBumpSpec
import com.example.game.MeshBuilder
import com.example.game.RaceEngine
import com.example.game.TrackGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class V1026FixesTest {

    @Test
    fun preRaceLoadingTipIndexNeverOverflowsNegative() {
        val tipsCount = 5
        val modes = listOf("ÉLIMINATION", "AMICAL", "EN LIGNE", "COURSE RAPIDE") +
            CareerMode.entries.map { it.label.uppercase() }
        for (track in TrackId.entries) {
            for (mode in modes) {
                val h1 = track.label.hashCode().toLong() and 0x7FFFFFFFL
                val h2 = mode.hashCode().toLong() and 0x7FFFFFFFL
                val idx = ((h1 + h2) % tipsCount.toLong()).toInt()
                assertTrue("Tip index out of bounds for ${track.label} / $mode: $idx", idx in 0 until tipsCount)
            }
        }
    }

    @Test
    fun careerCatalogRetainsAll750EventsAcrossAll50Sectors() {
        assertEquals("Expected 5 modes x 50 sectors x 3 events = 750 total events", 750, GameCatalog.careerEvents.size)
        for (mode in CareerMode.entries) {
            val modeEvents = GameCatalog.careerEvents.filter { it.mode == mode }
            assertEquals("Mode ${mode.name} should have 150 events", 150, modeEvents.size)
            for (sector in 1..50) {
                val secCount = modeEvents.count { it.chapter == sector }
                assertEquals("Mode ${mode.name} sector S$sector should have 3 events", 3, secCount)
            }
        }
    }

    @Test
    fun allTracksLaunchCleanlyWith30RacersAndElimination() {
        val carSpec = GameCatalog.cars.first()
        val owned = OwnedCar(carModelId = carSpec.id)
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            val ev = GameCatalog.careerEvents.first { it.trackId == id }
            val engine = RaceEngine(
                config = RaceConfig(
                    trackId = id,
                    laps = ev.laps,
                    carSpec = carSpec,
                    ownedCar = owned,
                    playerName = "Tester",
                    isElimination = true,
                    totalRacersCount = 30,
                    eventDef = ev
                ),
                track = track,
                audio = AudioEngine(),
                playerUid = "test_uid"
            )
            assertEquals(30, engine.racersSnapshot().size)
            repeat(60) { engine.step(1f / 60f) }
            assertTrue("Player worldX must stay finite on $id", engine.racersSnapshot().first().worldX.isFinite())
        }
    }

    @Test
    fun curveChevronsHaveExplicitTurnDirectionAndHorizontalGeometry() {
        var leftCount = 0
        var rightCount = 0
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            val chevrons = track.scenery.filter { it.kind == 8 }
            assertTrue("Track $id should have curve chevron signs", chevrons.isNotEmpty())
            for (prop in chevrons) {
                assertTrue("Chevron turnDir must be -1 or +1", prop.turnDir == -1 || prop.turnDir == 1)
                if (prop.turnDir < 0) leftCount++ else rightCount++
            }
            val mesh = MeshBuilder.buildSceneryMesh(track)
            assertTrue("Scenery mesh must be non-empty on $id", mesh.vertexCount > 0)
            for (v in 0 until mesh.buffer.limit()) {
                assertTrue("Non-finite vertex in scenery mesh of $id", mesh.buffer.get(v).isFinite())
            }
        }
        assertTrue("Expected both left and right curve chevrons across tracks", leftCount > 0 && rightCount > 0)
    }

    @Test
    fun citySpeedBumpsFormRealConsecutiveCurvedHumps() {
        assertEquals(3, CitySpeedBumpSpec.BUMP_OFFSETS_M.size)
        for (offset in CitySpeedBumpSpec.BUMP_OFFSETS_M) {
            val edgeH = CitySpeedBumpSpec.heightAtDistance(TrackId.NEON_BAY, offset)
            val peakH = CitySpeedBumpSpec.heightAtDistance(TrackId.NEON_BAY, offset + CitySpeedBumpSpec.BUMP_LENGTH_M * 0.5f)
            assertTrue("Edge height should start near 0m, was $edgeH", abs(edgeH) < 0.02f)
            assertTrue("Peak height should reach curved bump height >= 0.50m, was $peakH", peakH >= 0.50f)
        }
        assertEquals(0f, CitySpeedBumpSpec.heightAtDistance(TrackId.CANYON_RUN, 40f), 0.001f)
    }

    @Test
    fun allFourMenuMusicArrangementsAreGenuinelyDistinct() {
        val engine = AudioEngine()
        val tracks = AudioEngine.MenuMusicTrack.entries.map { engine.menuArrangement(it) }
        assertEquals("Each menu must have a unique genre", 4, tracks.map { it.genre }.toSet().size)
        assertEquals("Each menu must have a unique BPM", 4, tracks.map { it.bpm }.toSet().size)
        assertEquals("Each menu must have a unique synth voice", 4, tracks.map { it.synthVoice }.toSet().size)
        assertEquals("Each menu must have a unique chord progression", 4, tracks.map { it.chordRoots.toList() }.toSet().size)
        assertEquals("Each menu must have a unique bass pattern", 4, tracks.map { it.bassPattern.toList() }.toSet().size)
        assertEquals("Each menu must have a unique lead melody", 4, tracks.map { it.leadMelody.toList() }.toSet().size)
        val kickPatterns = tracks.map { it.kickSteps.toList() }.toSet()
        assertTrue("Expected distinct drum kick grooves across menus", kickPatterns.size >= 3)
        assertFalse(
            "Garage chill kick should differ from Home four-on-the-floor",
            engine.menuArrangement(AudioEngine.MenuMusicTrack.GARAGE).kickSteps.contentEquals(
                engine.menuArrangement(AudioEngine.MenuMusicTrack.HOME).kickSteps
            )
        )
    }
}
