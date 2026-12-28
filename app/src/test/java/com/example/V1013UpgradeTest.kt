package com.example

import com.example.data.AdSlot
import com.example.data.AdSlotCatalog
import com.example.data.CareerMode
import com.example.data.GameCatalog
import com.example.data.RaceStandingEntry
import com.example.data.TrackId
import com.example.game.RaceFinishRules
import com.example.game.TrackGeometry
import com.example.util.AppLocale
import com.example.util.AppStrings
import com.example.util.V1013Strings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class V1013UpgradeTest {

    @Test
    fun fiftyFreeTexturesAvailable() {
        assertEquals(50, GameCatalog.liveryNames.size)
        assertTrue(GameCatalog.liveryNames.all { it.isNotBlank() })
    }

    @Test
    fun allFiveCareerModeTabsHaveDistinctLabels() {
        val frLabels = CareerMode.entries.map { AppStrings.forCode("fr").careerModeLabel(it.idPrefix) }.toSet()
        val enLabels = CareerMode.entries.map { AppStrings.forCode("en").careerModeLabel(it.idPrefix) }.toSet()
        assertEquals("French career mode labels must all differ", CareerMode.entries.size, frLabels.size)
        assertEquals("English career mode labels must all differ", CareerMode.entries.size, enLabels.size)
    }

    @Test
    fun allTwentyLanguagesPresentInV1013Strings() {
        assertEquals(20, AppLocale.supportedLanguages.size)
        AppLocale.supportedLanguages.forEach { lang ->
            val tx = V1013Strings.forLang(lang.code)
            assertTrue("Missing settingsTitle for ${lang.code}", tx.settingsTitle.isNotBlank())
            assertTrue("Missing privacyPolicy for ${lang.code}", tx.privacyPolicy.isNotBlank())
            assertTrue("Missing eliminationLabel for ${lang.code}", tx.eliminationLabel.isNotBlank())
            assertTrue("Missing searchDriverHint for ${lang.code}", tx.searchDriverHint.isNotBlank())
        }
    }

    @Test
    fun careerOpponentCountScalesProgressivelyAndIncludesElimination() {
        val storyEvents = GameCatalog.careerEvents.filter { it.mode == CareerMode.HISTOIRE }
        val early = storyEvents.filter { it.chapter in 1..5 }
        val late = storyEvents.filter { it.chapter in 45..50 }
        assertTrue("Early career should have <= 12 rivals", early.any { it.totalRacers <= 12 })
        assertTrue("Late career should scale up toward 20–30 rivals", late.any { it.totalRacers >= 20 })

        val elimEvents = GameCatalog.careerEvents.filter { it.mode == CareerMode.ELIMINATION }
        assertTrue("Elimination mode must include survival K.O. events", elimEvents.any { it.isElimination })
    }

    @Test
    fun allFifteenCircuitsHaveDistinctSilhouettesAndSafeClearance() {
        val tracks = TrackId.entries.map { TrackGeometry(it) }
        assertEquals(15, tracks.size)

        // Normalized centerlines to verify circuits are genuinely distinct shapes
        fun normalizedShape(t: TrackGeometry): List<Pair<Float, Float>> {
            val xs = t.samples.map { it.pos.x }
            val zs = t.samples.map { it.pos.z }
            val minX = xs.minOrNull() ?: 0f
            val maxX = xs.maxOrNull() ?: 1f
            val minZ = zs.minOrNull() ?: 0f
            val maxZ = zs.maxOrNull() ?: 1f
            val span = maxOf(maxX - minX, maxZ - minZ, 1f)
            val cx = (minX + maxX) * 0.5f
            val cz = (minZ + maxZ) * 0.5f
            val step = (t.samples.size / 24).coerceAtLeast(1)
            return (0 until 24).map { i ->
                val s = t.samples[(i * step) % t.samples.size]
                ((s.pos.x - cx) / span) to ((s.pos.z - cz) / span)
            }
        }

        val shapes = tracks.associate { it.trackId to normalizedShape(it) }
        for (i in tracks.indices) {
            val t = tracks[i]
            // No NaNs and strictly above void-rescue water level across main track & branches
            assertTrue("${t.trackId} has NaN sample", t.samples.all {
                it.pos.x.isFinite() && it.pos.y.isFinite() && it.pos.z.isFinite()
            })
            val minDeckY = t.samples.minOf { it.pos.y }
            assertTrue(
                "${t.trackId} main deck too close to waterLevelY (minY=$minDeckY, water=${t.waterLevelY})",
                minDeckY >= t.waterLevelY + 4f
            )
            t.branches.forEach { br ->
                val minBranchY = br.samples.minOfOrNull { it.pos.y } ?: minDeckY
                assertTrue(
                    "${t.trackId} underground branch too close to waterLevelY (minBranchY=$minBranchY, water=${t.waterLevelY})",
                    minBranchY >= t.waterLevelY + 4f
                )
            }

            for (j in i + 1 until tracks.size) {
                val other = tracks[j]
                val sA = shapes[t.trackId]!!
                val sB = shapes[other.trackId]!!
                val avgDist = sA.indices.map { k ->
                    val dx = sA[k].first - sB[k].first
                    val dz = sA[k].second - sB[k].second
                    sqrt((dx * dx + dz * dz).toDouble())
                }.average()
                assertTrue(
                    "Circuits ${t.trackId} and ${other.trackId} silhouettes are too similar (avgDist=$avgDist)",
                    avgDist > 0.04
                )
            }
        }
    }

    @Test
    fun onlineFinishRulesLockContinueFiveSecondsAndRevealProgressively() {
        assertFalse(RaceFinishRules.isContinueEnabled(isOnlineRace = true, finishElapsedSec = 0f))
        assertEquals(5, RaceFinishRules.continueSecondsRemaining(isOnlineRace = true, finishElapsedSec = 0f))
        assertFalse(RaceFinishRules.isContinueEnabled(isOnlineRace = true, finishElapsedSec = 4.9f))
        assertTrue(RaceFinishRules.isContinueEnabled(isOnlineRace = true, finishElapsedSec = 5.0f))
        assertTrue(RaceFinishRules.isContinueEnabled(isOnlineRace = false, finishElapsedSec = 0f))

        val rows = listOf(
            RaceStandingEntry(position = 1, name = "Player", carName = "Valkyrie", timeMs = 60_000L, gapMs = 0L, isPlayer = true),
            RaceStandingEntry(position = 2, name = "BotA", carName = "Zenith", timeMs = 62_500L, gapMs = 2_500L, isPlayer = false),
            RaceStandingEntry(position = 3, name = "BotB", carName = "Mirage", timeMs = 66_000L, gapMs = 6_000L, isPlayer = false)
        )
        val atStart = RaceFinishRules.visibleStandings(rows, isOnlineRace = true, finishElapsedSec = 0.0f)
        val atMid = RaceFinishRules.visibleStandings(rows, isOnlineRace = true, finishElapsedSec = 3.0f)
        val atEnd = RaceFinishRules.visibleStandings(rows, isOnlineRace = true, finishElapsedSec = 10.0f)

        assertEquals(1, atStart.size)
        assertEquals(2, atMid.size)
        assertEquals(3, atEnd.size)
        assertEquals(3, RaceFinishRules.visibleStandings(rows, isOnlineRace = false, finishElapsedSec = 0f).size)
    }

    @Test
    fun adSlotCatalogDefaultsOwnAppAndHonorsRemoteOverrideOrDisable() {
        val now = 1_700_000_000_000L
        val defaultSlot = AdSlotCatalog.resolveSlot(emptyMap(), TrackId.NEON_BAY, AdSlotCatalog.PLACEMENT_ROADSIDE, 0, now)
        assertNotNull("Default billboard should display own-app animated ad", defaultSlot)
        assertTrue(defaultSlot!!.isPermanentOwnApp)

        val remoteVideo = AdSlot(
            slotId = "NEON_BAY_roadside_0",
            sponsorId = "sponsor_demo",
            sponsorName = "Demo Sponsor",
            videoUrl = "https://cdn.example.com/ad.mp4",
            active = true,
            expiresAtEpochMs = now + 60_000L
        )
        val resolved = AdSlotCatalog.resolveSlot(mapOf(remoteVideo.slotId to remoteVideo), TrackId.NEON_BAY, AdSlotCatalog.PLACEMENT_ROADSIDE, 0, now)
        assertEquals("sponsor_demo", resolved?.sponsorId)
        assertTrue(resolved?.hasRemoteVideo() == true)

        val disabled = AdSlot(
            slotId = "NEON_BAY_roadside_0",
            sponsorId = "DISABLED",
            active = false
        )
        assertNull(AdSlotCatalog.resolveSlot(mapOf(disabled.slotId to disabled), TrackId.NEON_BAY, AdSlotCatalog.PLACEMENT_ROADSIDE, 0, now))
    }

    @Test
    fun allFifteenTracksHaveZeroTerrainOrTunnelClipping() {
        val solidBuildingKinds = setOf(0, 7, 11, 12, 27, 28, 29)
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            val pts = track.samples

            // 1) Main tunnel zones must NOT overlap bridges or branch junction openings
            for (tz in track.tunnelZones) {
                for (i in tz.startIdx..tz.endIdx) {
                    val s = pts[i]
                    assertFalse("${id}: tunnel sample $i overlaps bridge", s.onBridge)
                    assertEquals("${id}: tunnel sample $i overlaps open branch junction", 0, s.shortcutSide)
                }
            }

            // 2) Banking must be leveled to 0 at every open branch/tunnel junction so decks meet flush
            for (i in pts.indices) {
                val s = pts[i]
                if (s.shortcutSide != 0) {
                    assertTrue(
                        "${id}: sample $i at branch/tunnel junction has un-leveled bank=${s.bank}",
                        kotlin.math.abs(s.bank) < 1e-4f
                    )
                }
            }

            // 3) Every underground tunnel branch ramp must descend/ascend smoothly (no vertical cliff/step)
            for (br in track.branches) {
                for (k in 0 until br.samples.size - 1) {
                    val dy = kotlin.math.abs(br.samples[k + 1].pos.y - br.samples[k].pos.y)
                    assertTrue(
                        "${id}/${br.name}: vertical jump dy=$dy between branch samples $k and ${k + 1}",
                        dy < 3.5f
                    )
                }
            }

            // 4) ZERO sculpted mountains or solid buildings may penetrate ANY main road, tunnel mouth, or branch!
            for (prop in track.scenery) {
                val footprint = when (prop.kind) {
                    1 -> TrackGeometry.mountainMaxHorizontalRadius(prop.width, prop.depth)
                    in solidBuildingKinds -> kotlin.math.hypot(prop.width, prop.depth) * 0.56f
                    else -> continue
                }
                val vertWindow = if (prop.kind == 1) maxOf(prop.height + 16f, 48f) else 34f
                val mainPad = if (prop.kind == 1) 6.0f else 3.5f
                val branchPad = if (prop.kind == 1) 5.5f else 3.0f

                for (k in pts.indices) {
                    val mp = pts[k].pos
                    val dx = prop.pos.x - mp.x
                    val dz = prop.pos.z - mp.z
                    val req = track.roadHalfWidth + footprint + mainPad
                    if (dx * dx + dz * dz < req * req) {
                        assertTrue(
                            "${id}: prop kind=${prop.kind} clips main road at sample $k (dist=${sqrt((dx * dx + dz * dz).toDouble())}, req=$req, yDiff=${kotlin.math.abs(prop.pos.y - mp.y)})",
                            kotlin.math.abs(prop.pos.y - mp.y) >= vertWindow
                        )
                    }
                }
                for (br in track.branches) {
                    val req = br.roadHalfWidth + footprint + branchPad
                    for (bpSample in br.samples) {
                        val bp = bpSample.pos
                        val dx = prop.pos.x - bp.x
                        val dz = prop.pos.z - bp.z
                        if (dx * dx + dz * dz < req * req) {
                            assertTrue(
                                "${id}/${br.name}: prop kind=${prop.kind} clips branch (dist=${sqrt((dx * dx + dz * dz).toDouble())}, req=$req)",
                                kotlin.math.abs(prop.pos.y - bp.y) >= vertWindow
                            )
                        }
                    }
                }
            }
        }
    }
}

