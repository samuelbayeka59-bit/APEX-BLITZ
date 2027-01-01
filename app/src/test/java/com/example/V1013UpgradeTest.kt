package com.example

import com.example.data.AdSlot
import com.example.data.AdSlotCatalog
import com.example.data.CareerMode
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.PowerUpType
import com.example.data.RaceConfig
import com.example.data.RaceStandingEntry
import com.example.data.TrackId
import com.example.game.AudioEngine
import com.example.game.NameTagHud
import com.example.game.RaceEngine
import com.example.game.RaceFinishRules
import com.example.game.TrackGeometry
import com.example.util.AppLocale
import com.example.util.AppStrings
import com.example.util.EngagementJobService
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
        assertEquals(16, tracks.size)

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
    fun onlineFinishRulesLockContinueFiveSecondsAndRevealOnlyActualFinishers() {
        assertFalse(RaceFinishRules.isContinueEnabled(isOnlineRace = true, finishElapsedSec = 0f))
        assertEquals(5, RaceFinishRules.continueSecondsRemaining(isOnlineRace = true, finishElapsedSec = 0f))
        assertFalse(RaceFinishRules.isContinueEnabled(isOnlineRace = true, finishElapsedSec = 4.9f))
        assertTrue(RaceFinishRules.isContinueEnabled(isOnlineRace = true, finishElapsedSec = 5.0f))
        assertTrue(RaceFinishRules.isContinueEnabled(isOnlineRace = false, finishElapsedSec = 0f))

        val rowsPartial = listOf(
            RaceStandingEntry(position = 1, name = "Player", carName = "Valkyrie", timeMs = 60_000L, gapMs = 0L, isPlayer = true, finished = true),
            RaceStandingEntry(position = 2, name = "BotA", carName = "Zenith", timeMs = 62_500L, gapMs = 2_500L, isPlayer = false, finished = true),
            RaceStandingEntry(position = 3, name = "BotB", carName = "Mirage", timeMs = 0L, gapMs = 0L, isPlayer = false, finished = false)
        )
        // Even after 12 seconds, an unfinished racer must NOT be auto-filled!
        val shownOnline = RaceFinishRules.visibleStandings(rowsPartial, isOnlineRace = true, finishElapsedSec = 12.0f)
        assertEquals(2, shownOnline.size)
        assertTrue(shownOnline.none { it.name == "BotB" })

        val rowsAllDone = rowsPartial.map { if (it.name == "BotB") it.copy(timeMs = 68_000L, gapMs = 8_000L, finished = true) else it }
        assertEquals(3, RaceFinishRules.visibleStandings(rowsAllDone, isOnlineRace = true, finishElapsedSec = 12.0f).size)
        assertEquals(3, RaceFinishRules.visibleStandings(rowsPartial, isOnlineRace = false, finishElapsedSec = 0f).size)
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

    @Test
    fun shieldedRacerTakesZeroEffectsFromAllOffensiveWeapons() {
        val track = TrackGeometry(TrackId.SOLAR_DESERT)
        val carSpec = GameCatalog.cars.first()
        val engine = RaceEngine(
            config = RaceConfig(
                trackId = TrackId.SOLAR_DESERT,
                laps = 2,
                carSpec = carSpec,
                ownedCar = OwnedCar(carModelId = carSpec.id),
                playerName = "Tester",
                totalRacersCount = 3
            ),
            track = track,
            audio = AudioEngine(),
            playerUid = "test_uid"
        )
        val attacker = engine.racers.first { !it.isPlayer }
        val victim = engine.player

        // Place attacker directly behind victim with clear lane alignment
        victim.totalDistance = 100f
        victim.lateral = 0f
        attacker.totalDistance = 88f
        attacker.lateral = 0f

        val startIntegrity = victim.integrity
        victim.shieldTimer = 6.0f
        victim.nitroTimer = 3.0f

        val offensiveTypes = listOf(
            PowerUpType.ARC_VOLT,
            PowerUpType.VORTEX_SLAM,
            PowerUpType.CRYO_PULSE,
            PowerUpType.RAIL_STRIKE,
            PowerUpType.GRAVITY_WELL,
            PowerUpType.CRYO_LOCK,
            PowerUpType.POWER_CUT,
            PowerUpType.VOLT_STORM
        )
        for (weapon in offensiveTypes) {
            engine.fireWeapon(attacker, weapon, reverse = false)
            assertEquals("Shield must block HP loss for $weapon", startIntegrity, victim.integrity, 0.001f)
            assertEquals("Shield must block stun for $weapon", 0f, victim.stunTimer, 0.001f)
            assertEquals("Shield must block slow for $weapon", 0f, victim.slowTimer, 0.001f)
            assertEquals("Shield must block freeze for $weapon", 0f, victim.freezeTimer, 0.001f)
            assertEquals("Shield must block burn for $weapon", 0f, victim.burnTimer, 0.001f)
            assertEquals("Shield must block powerCut for $weapon", 0f, victim.powerCutTimer, 0.001f)
            assertEquals("Shield must block gravity for $weapon", 0f, victim.gravityTimer, 0.001f)
            assertTrue("Shield must preserve active nitro against $weapon", victim.nitroTimer > 0f)
        }
    }

    @Test
    fun aiLateRaceSpeedCapNeverExceedsFairLimit() {
        for (skill in listOf(0.78f, 0.84f, 0.92f, 0.99f, 1.25f)) {
            for (gap in listOf(-150f, -50f, 0f, 80f, 200f)) {
                val mult = RaceEngine.computeAiSpeedMultiplier(skill, gap)
                assertTrue("AI multiplier $mult exceeded 1.02f cap (skill=$skill, gap=$gap)", mult <= 1.02f)
                assertTrue("AI multiplier $mult must stay >= 0.74f (skill=$skill, gap=$gap)", mult >= 0.74f)
            }
        }
        // Leading AI must keep full pace instead of slowing down for a cruising player
        assertEquals(0.96f, RaceEngine.computeAiSpeedMultiplier(0.96f, -150f), 0.001f)
        // Beginner online skill tier must remain noticeably slower than pro tier
        assertEquals(0.78f, RaceEngine.computeAiSpeedMultiplier(0.78f, 0f), 0.001f)
    }

    @Test
    fun eliminationTimerCountsDownFromTenAndResetsAfterKo() {
        val track = TrackGeometry(TrackId.NEON_BAY)
        val carSpec = GameCatalog.cars.first()
        val engine = RaceEngine(
            config = RaceConfig(
                trackId = TrackId.NEON_BAY,
                laps = 2,
                carSpec = carSpec,
                ownedCar = OwnedCar(carModelId = carSpec.id),
                playerName = "Tester",
                totalRacersCount = 4,
                isElimination = true
            ),
            track = track,
            audio = AudioEngine(),
            playerUid = "test_uid"
        )
        engine.raceStarted = true
        engine.countdownTimer = -1f
        // Ensure player is ahead so an AI gets eliminated
        engine.player.totalDistance = 500f
        engine.racers.filter { !it.isPlayer }.forEachIndexed { idx, r ->
            r.totalDistance = 100f + idx * 50f
        }
        assertEquals(10.0f, engine.eliminationTimer, 0.01f)
        repeat(80) { engine.step(0.05f) } // 4.0s
        assertTrue("Timer should count down toward 0 (got ${engine.eliminationTimer})", engine.eliminationTimer in 5.8f..6.2f)
        // Advance past 0s to trigger KO and clean reset back to 10.0s
        repeat(128) { engine.step(0.05f) } // +6.4s
        assertEquals("One rival should be eliminated at 0s", 1, engine.racers.count { it.eliminated })
        assertTrue("Timer must restart at ~10s after elimination (got ${engine.eliminationTimer})", engine.eliminationTimer > 9.0f)
    }

    @Test
    fun frenchExitLabelAndPowerBarColorsAndAllTrackBillboardsAreReady() {
        assertEquals("Abandonner", AppStrings.forCode("fr").raceExit)
        val tag = NameTagHud(
            screenX = 0.5f,
            screenY = 0.4f,
            name = "Rival",
            isPlayer = false,
            isRemote = false,
            weaponColors = listOf(0xFF00E5FF, 0xFFFFC42E, 0xFFFF3B30)
        )
        assertEquals(3, tag.weaponColors.size)
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            assertTrue("$id must have roadside billboards", track.scenery.any { it.kind == 10 })
            assertTrue("$id must have overhead TV arches", track.scenery.any { it.kind == 30 })
            assertTrue("$id must have stadium LED perimeter boards", track.scenery.any { it.kind == 31 })
        }
    }

    @Test
    fun backgroundConnectJobConfiguredAndMountainSnakeContrastsNeighborhood() {
        assertTrue(EngagementJobService.CONNECT_JOB_ID > 0)
        assertFalse(EngagementJobService.isAppInForeground)

        val sakura = TrackGeometry(TrackId.SAKURA_PASS)
        val sierra = TrackGeometry(TrackId.HIGHWAY_SIERRA)
        val gorge = TrackGeometry(TrackId.REDLINE_GORGE)
        val suburbs = TrackGeometry(TrackId.SUNSET_SUBURBS)

        fun elevRange(t: TrackGeometry): Float =
            t.samples.maxOf { it.pos.y } - t.samples.minOf { it.pos.y }

        fun avgAbsCurvature(t: TrackGeometry): Double =
            t.samples.map { kotlin.math.abs(it.curvature).toDouble() }.average()

        val suburbsRange = elevRange(suburbs)
        assertTrue("SAKURA_PASS must climb/descend far more than SUNSET_SUBURBS", elevRange(sakura) > suburbsRange * 1.4f)
        assertTrue("REDLINE_GORGE must climb/descend far more than SUNSET_SUBURBS", elevRange(gorge) > suburbsRange * 1.4f)
        assertTrue("HIGHWAY_SIERRA must climb/descend far more than SUNSET_SUBURBS", elevRange(sierra) > suburbsRange * 1.3f)
        assertTrue(
            "SAKURA_PASS must be markedly windier than SUNSET_SUBURBS (${avgAbsCurvature(sakura)} vs ${avgAbsCurvature(suburbs)})",
            avgAbsCurvature(sakura) > avgAbsCurvature(suburbs) * 1.15
        )
    }

    @Test
    fun elevatedStadiumBoardsSeparateContactButtonsAndSolarDesertTunnelClean() {
        assertEquals("Contacts & Support", V1013Strings.forLang("fr").contactUs)
        assertEquals("Nous contacter", V1013Strings.emailUsLabel("fr"))
        assertEquals("Contact & Support", V1013Strings.forLang("en").contactUs)
        assertEquals("Contact Us", V1013Strings.emailUsLabel("en"))

        val solar = TrackGeometry(TrackId.SOLAR_DESERT)
        val mirage = solar.branches.first { it.name == "LIGNE MIRAGE" }
        val mainTunnel = solar.tunnelZones.first()
        assertTrue(
            "SOLAR_DESERT LIGNE MIRAGE exitIdx (${mirage.exitIdx}) must finish before Main Tunnel startIdx (${mainTunnel.startIdx})",
            mirage.exitIdx < mainTunnel.startIdx
        )

        for (id in TrackId.entries) {
            val t = TrackGeometry(id)
            val boards = t.scenery.filter { it.kind == 31 }
            assertTrue("$id must have stadium boards", boards.isNotEmpty())
            assertTrue("$id stadium boards must be tall & readable above guardrails", boards.all { it.height >= 2.5f })
        }
    }

    @Test
    fun v1024TrackLengthsEliminationPodsLegalConsentAndUnownedPowerPassThrough() {
        // 1) All 20 languages have legal consent & tattoo header labels
        assertEquals(20, AppLocale.supportedLanguages.size)
        AppLocale.supportedLanguages.forEach { lang ->
            val lc = V1013Strings.legalConsent(lang.code)
            assertTrue("Missing privacy link text for ${lang.code}", lc.privacy.isNotBlank())
            assertTrue("Missing terms link text for ${lang.code}", lc.terms.isNotBlank())
            assertTrue("Missing error text for ${lang.code}", lc.mustAcceptError.isNotBlank())
            assertTrue("Missing tattoo header for ${lang.code}", V1013Strings.tattooHeaderLabel(lang.code).isNotBlank())
        }

        // 2) Shortened routes (max 3 min/lap at 200 km/h == 10,000 m) & dense elimination pods
        for (id in TrackId.entries) {
            val t = TrackGeometry(id)
            assertTrue("$id lap length ${t.totalLength}m must stay under 10,000m (3 min @ 200 km/h)", t.totalLength <= 10_000f)
            assertTrue(
                "$id elimination spawns (${t.eliminationPowerUpSpawns.size}) must exceed standard (${t.powerUpSpawns.size})",
                t.eliminationPowerUpSpawns.size > t.powerUpSpawns.size
            )
        }

        // 3) Global leaderboard bots flag disabled (real players only)
        assertFalse(com.example.data.GameRepository.INCLUDE_LEADERBOARD_BOTS)

        // 4) Rearview mirror aspect ratio keeps image natural (not ultra-wide stretched)
        assertTrue(com.example.game.Race3DRenderer.MIRROR_HEIGHT_RATIO >= 0.35f)

        // 5) Player drives straight through unowned power-up pods (no swap, no cooldown)
        val track = TrackGeometry(TrackId.NEON_BAY)
        val carSpec = GameCatalog.cars.first()
        val unownedSpawn = track.powerUpSpawns.first { it.type !in PowerUpType.basePowers }
        val engine = RaceEngine(
            config = RaceConfig(
                trackId = TrackId.NEON_BAY,
                laps = 2,
                carSpec = carSpec,
                ownedCar = OwnedCar(carModelId = carSpec.id),
                playerName = "Tester",
                totalRacersCount = 2,
                unlockedPowerUps = PowerUpType.basePowers.toSet()
            ),
            track = track,
            audio = AudioEngine(),
            playerUid = "test_uid"
        )
        engine.raceStarted = true
        engine.countdownTimer = -1f
        val spSample = track.sampleAtDistance(unownedSpawn.s)
        val spPos = track.worldPos(unownedSpawn.s, unownedSpawn.lane, 0f)
        engine.player.worldX = spPos.x
        engine.player.worldZ = spPos.z
        engine.player.lastTrackS = spSample.s
        engine.player.totalDistance = spSample.s
        engine.player.lateral = unownedSpawn.lane
        engine.player.speedMs = 20f
        engine.step(0.016f)
        assertTrue("Unowned power-up must NOT be picked up or swapped", engine.slots.isEmpty())
        assertFalse("Unowned power-up pod must NOT go on cooldown", engine.spawnCooldowns.containsKey(unownedSpawn.id))
    }
}

