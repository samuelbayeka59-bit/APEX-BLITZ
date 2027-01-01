package com.example

import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.RaceConfig
import com.example.data.TrackId
import com.example.game.AudioEngine
import com.example.game.GlMesh
import com.example.game.GlShaders
import com.example.game.MeshBuilder
import com.example.game.RaceEngine
import com.example.game.TrackGeometry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class TrackIntegrityAuditTest {

    private fun pointInTriXZ(
        px: Float, pz: Float,
        ax: Float, az: Float,
        bx: Float, bz: Float,
        cx: Float, cz: Float
    ): Pair<Float, Float>? {
        val v0x = cx - ax; val v0z = cz - az
        val v1x = bx - ax; val v1z = bz - az
        val v2x = px - ax; val v2z = pz - az
        val dot00 = v0x * v0x + v0z * v0z
        val dot01 = v0x * v1x + v0z * v1z
        val dot02 = v0x * v2x + v0z * v2z
        val dot11 = v1x * v1x + v1z * v1z
        val dot12 = v1x * v2x + v1z * v2z
        val denom = dot00 * dot11 - dot01 * dot01
        if (abs(denom) < 1e-2f) return null
        val inv = 1f / denom
        val u = (dot11 * dot02 - dot01 * dot12) * inv
        val v = (dot00 * dot12 - dot01 * dot02) * inv
        if (u >= 0f && v >= 0f && u + v <= 1f) return u to v
        return null
    }

    private fun collectForeignCoverings(
        track: TrackGeometry,
        meshName: String,
        mesh: GlMesh,
        hits: MutableList<String>
    ) {
        val buf = mesh.buffer
        val stride = GlMesh.FLOATS_PER_VERTEX
        val tris = mesh.vertexCount / 3
        val pts = track.samples

        for (t in 0 until tris) {
            val b0 = (t * 3) * stride
            val b1 = (t * 3 + 1) * stride
            val b2 = (t * 3 + 2) * stride
            val x0 = buf.get(b0); val y0 = buf.get(b0 + 1); val z0 = buf.get(b0 + 2)
            val x1 = buf.get(b1); val y1 = buf.get(b1 + 1); val z1 = buf.get(b1 + 2)
            val x2 = buf.get(b2); val y2 = buf.get(b2 + 1); val z2 = buf.get(b2 + 2)
            val minX = minOf(x0, x1, x2); val maxX = maxOf(x0, x1, x2)
            val minZ = minOf(z0, z1, z2); val maxZ = maxOf(z0, z1, z2)
            val minY = minOf(y0, y1, y2); val maxY = maxOf(y0, y1, y2)
            if (maxX - minX > 1000f && maxZ - minZ > 1000f) continue
            val ny = buf.get(b0 + 4)
            val em = buf.get(b0 + 10)

            for (i in pts.indices) {
                val s = pts[i]
                if (s.pos.x < minX - 7f || s.pos.x > maxX + 7f || s.pos.z < minZ - 7f || s.pos.z > maxZ + 7f) continue
                if (maxY < s.pos.y - 4f || minY > s.pos.y + 6.5f) continue
                if (track.jumpGapZones.any { i in (it.launchRampIdx - 2)..(it.endIdx + 2) }) continue
                val horizR = sqrt(s.right.x * s.right.x + s.right.z * s.right.z).coerceAtLeast(0.5f)
                for (lat in listOf(-4.5f, 0f, 4.5f)) {
                    val px = s.pos.x + (s.right.x / horizR) * lat
                    val pz = s.pos.z + (s.right.z / horizR) * lat
                    val surfY = s.pos.y + (s.right.y / horizR) * lat + track.jumpRampElevationAtDistance(s.s)
                    val uv = pointInTriXZ(px, pz, x0, z0, x1, z1, x2, z2) ?: continue
                    val d0r = (x0 - s.pos.x) * (s.right.x / horizR) + (z0 - s.pos.z) * (s.right.z / horizR)
                    val d1r = (x1 - s.pos.x) * (s.right.x / horizR) + (z1 - s.pos.z) * (s.right.z / horizR)
                    val d2r = (x2 - s.pos.x) * (s.right.x / horizR) + (z2 - s.pos.z) * (s.right.z / horizR)
                    if (minOf(d0r, d1r, d2r) > 10.2f || maxOf(d0r, d1r, d2r) < -10.2f) continue
                    val hitY = y0 + uv.first * (y2 - y0) + uv.second * (y1 - y0)
                    val dy = hitY - surfY
                    if (dy in 0.25f..5.5f) {
                        if (s.inDoubleRoad && !s.onBridge && lat == 0f && meshName == "track") continue
                        if (meshName == "track" && abs(ny) > 0.85f && dy < 0.85f && (em == -0.30f || em == -0.42f)) continue
                        // Intentional real 3D curved city speed bumps (dos d'âne) built from CitySpeedBumpSpec
                        val isBumpEm = em == com.example.game.CitySpeedBumpSpec.EMISSIVE_YELLOW ||
                            em == com.example.game.CitySpeedBumpSpec.EMISSIVE_BLACK
                        if (meshName == "track" &&
                            com.example.game.CitySpeedBumpSpec.isCityBumpTrack(track.trackId) &&
                            abs(ny) > 0.72f &&
                            dy <= com.example.game.CitySpeedBumpSpec.PEAK_HEIGHT_M + 0.14f &&
                            isBumpEm
                        ) continue
                        hits.add("${track.trackId} $meshName i=$i lat=$lat dy=${"%.2f".format(dy)} em=${"%.2f".format(em)} ny=${"%.2f".format(ny)}")
                        break
                    }
                }
            }
        }
    }

    @Test
    fun allTracksHaveZeroForeignBarriersAndFiniteVertices() {
        val hits = ArrayList<String>()
        for (id in TrackId.entries) {
            val t = TrackGeometry(id)
            val meshes = listOf(
                "track" to MeshBuilder.buildTrackMesh(t),
                "struct" to MeshBuilder.buildStructuresMesh(t),
                "scenery" to MeshBuilder.buildSceneryMesh(t)
            )
            for ((name, mesh) in meshes) {
                for (v in 0 until mesh.buffer.limit()) {
                    assertTrue("$id $name vertex float $v is not finite", mesh.buffer.get(v).isFinite())
                }
                collectForeignCoverings(t, name, mesh, hits)
            }
        }
        assertTrue("Unexpected foreign road coverings: $hits", hits.isEmpty())
    }

    @Test
    fun ledRibbonShaderUsesHighpAndCpuWrappedScrollPhase() {
        val frag = GlShaders.TEXTURED_FRAGMENT_SHADER
        assertTrue("Fragment shader must opt into highp precision when supported", frag.contains("GL_FRAGMENT_PRECISION_HIGH"))
        assertTrue("LED scroll must use full phrase span with CPU-wrapped phase", frag.contains("fract(vUV.x + uScrollOffset)"))
        assertFalse("LED scroll must not crop phrase with 0.42 factor", frag.contains("vUV.x * 0.42"))
        assertFalse("LED scroll must not accumulate raw unbounded uTime", frag.contains("uScrollOffset - uTime"))
    }

    @Test
    fun allTracksSimulateCleanlyWithoutNaNOrStalls() {
        val carSpec = GameCatalog.cars.first()
        val owned = OwnedCar(carModelId = carSpec.id)
        for (id in TrackId.entries) {
            val track = TrackGeometry(id)
            val engine = RaceEngine(
                config = RaceConfig(
                    trackId = id,
                    laps = 2,
                    carSpec = carSpec,
                    ownedCar = owned,
                    playerName = "Tester",
                    totalRacersCount = 6,
                    isElimination = (id == TrackId.STORM_COAST)
                ),
                track = track,
                audio = AudioEngine(),
                playerUid = "test_uid"
            )
            repeat(600) {
                engine.step(0.05f)
                val p = engine.player
                assertTrue("$id speed must stay finite", p.speedMs.isFinite())
                assertTrue("$id totalDistance must stay finite", p.totalDistance.isFinite())
                assertTrue("$id pos must stay finite", p.worldX.isFinite() && p.worldY.isFinite() && p.worldZ.isFinite())
            }
        }
    }

    private fun pointToTriDist(
        px: Float, py: Float, pz: Float,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float
    ): Float {
        val abx = bx - ax; val aby = by - ay; val abz = bz - az
        val acx = cx - ax; val acy = cy - ay; val acz = cz - az
        val apx = px - ax; val apy = py - ay; val apz = pz - az
        val d1 = abx * apx + aby * apy + abz * apz
        val d2 = acx * apx + acy * apy + acz * apz
        if (d1 <= 0f && d2 <= 0f) return sqrt(apx * apx + apy * apy + apz * apz)

        val bpx = px - bx; val bpy = py - by; val bpz = pz - bz
        val d3 = abx * bpx + aby * bpy + abz * bpz
        val d4 = acx * bpx + acy * bpy + acz * bpz
        if (d3 >= 0f && d4 <= d3) return sqrt(bpx * bpx + bpy * bpy + bpz * bpz)

        val vc = d1 * d4 - d3 * d2
        if (vc <= 0f && d1 >= 0f && d3 <= 0f) {
            val v = d1 / (d1 - d3)
            val dx = px - (ax + v * abx); val dy = py - (ay + v * aby); val dz = pz - (az + v * abz)
            return sqrt(dx * dx + dy * dy + dz * dz)
        }

        val cpx = px - cx; val cpy = py - cy; val cpz = pz - cz
        val d5 = abx * cpx + aby * cpy + abz * cpz
        val d6 = acx * cpx + acy * cpy + acz * cpz
        if (d6 >= 0f && d5 <= d6) return sqrt(cpx * cpx + cpy * cpy + cpz * cpz)

        val vb = d5 * d2 - d1 * d6
        if (vb <= 0f && d2 >= 0f && d6 <= 0f) {
            val w = d2 / (d2 - d6)
            val dx = px - (ax + w * acx); val dy = py - (ay + w * acy); val dz = pz - (az + w * acz)
            return sqrt(dx * dx + dy * dy + dz * dz)
        }

        val va = d3 * d6 - d5 * d4
        if (va <= 0f && (d4 - d3) >= 0f && (d5 - d6) >= 0f) {
            val w = (d4 - d3) / ((d4 - d3) + (d5 - d6))
            val dx = px - (bx + w * (cx - bx)); val dy = py - (by + w * (cy - by)); val dz = pz - (bz + w * (cz - bz))
            return sqrt(dx * dx + dy * dy + dz * dz)
        }

        val denom = 1f / (va + vb + vc)
        val v = vb * denom
        val w = vc * denom
        val dx = px - (ax + abx * v + acx * w)
        val dy = py - (ay + aby * v + acy * w)
        val dz = pz - (az + abz * v + acz * w)
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    @Test
    fun carTattooDecalsConformSkinTightToActualBodywork() {
        val f1 = MeshBuilder.buildCarTattooMeshes(com.example.data.BodyStyle.FORMULA_OPEN)
        assertTrue("FORMULA_OPEN should not attach door/hood tattoos", f1 == null)

        val stride = GlMesh.FLOATS_PER_VERTEX
        for (style in com.example.data.BodyStyle.entries) {
            if (style == com.example.data.BodyStyle.FORMULA_OPEN) continue
            val tattoos = MeshBuilder.buildCarTattooMeshes(style)
            assertTrue("$style tattoos must exist", tattoos != null)
            tattoos!!
            assertTrue("$style side vertices missing", tattoos.sideVertexCount > 0)
            assertTrue("$style top vertices missing", tattoos.topVertexCount > 0)

            val carMesh = MeshBuilder.buildCarMesh(
                style = style,
                paintHex = "#9933FF",
                rimHex = "#E5E7EB",
                underglowHex = "#00E5FF",
                liveryIndex = 1,
                includeWheels = false
            )
            val buf = carMesh.buffer
            val tris = carMesh.vertexCount / 3
            val wl = MeshBuilder.carWheelLayout(style)
            val maxDoorZ = wl.wheelZ - wl.wheelR - 0.05f

            fun checkBuffer(label: String, fb: java.nio.FloatBuffer, count: Int, checkWheelBay: Boolean) {
                var maxDist = 0f
                for (i in 0 until count) {
                    val base = i * 5
                    val x = fb.get(base)
                    val y = fb.get(base + 1)
                    val z = fb.get(base + 2)
                    assertTrue("$style $label v$i not finite", x.isFinite() && y.isFinite() && z.isFinite())
                    if (checkWheelBay) {
                        assertTrue(
                            "$style door decal v$i z=$z intrudes into wheel arch (limit ±$maxDoorZ)",
                            abs(z) <= maxDoorZ
                        )
                    }
                    var best = Float.MAX_VALUE
                    for (t in 0 until tris) {
                        val b0 = (t * 3) * stride
                        val b1 = (t * 3 + 1) * stride
                        val b2 = (t * 3 + 2) * stride
                        // Filter to car body painted loft triangles (emissive == -0.72f)
                        if (abs(buf.get(b0 + 10) - (-0.72f)) > 0.02f) continue
                        val d = pointToTriDist(
                            x, y, z,
                            buf.get(b0), buf.get(b0 + 1), buf.get(b0 + 2),
                            buf.get(b1), buf.get(b1 + 1), buf.get(b1 + 2),
                            buf.get(b2), buf.get(b2 + 1), buf.get(b2 + 2)
                        )
                        if (d < best) best = d
                    }
                    if (best > maxDist) maxDist = best
                }
                assertTrue(
                    "$style $label decals float too far from painted body: maxDist=${"%.4f".format(maxDist)}m",
                    maxDist <= 0.025f
                )
            }

            checkBuffer("side", tattoos.sideBuffer, tattoos.sideVertexCount, checkWheelBay = true)
            checkBuffer("top", tattoos.topBuffer, tattoos.topVertexCount, checkWheelBay = false)
        }
    }

    @Test
    fun jumpRampElevationMatchesExactArcLengthAndGarageHidesDriver() {
        val track = TrackGeometry(TrackId.SKY_BRIDGE)
        assertTrue("SKY_BRIDGE must contain a jump gap", track.jumpGapZones.isNotEmpty())
        val zone = track.jumpGapZones.first()
        val rampMidIdx = (zone.launchRampIdx + zone.startIdx) / 2
        val sampleS = track.samples[rampMidIdx].s
        val span = (zone.startIdx - zone.launchRampIdx).coerceAtLeast(1).toFloat()
        val tExpected = ((rampMidIdx - zone.launchRampIdx) / span).coerceIn(0f, 1f)
        val expectedElev = tExpected * tExpected * zone.rampHeight
        val actualElev = track.jumpRampElevationAtDistance(sampleS)
        assertTrue(
            "Jump ramp elevation mismatch at exact sample s=$sampleS: expected=$expectedElev actual=$actualElev",
            abs(actualElev - expectedElev) <= 0.12f
        )

        val withDriver = MeshBuilder.buildCarMesh(com.example.data.BodyStyle.COUPE_GT, "#FF2244", "#DDDDDD", "#00EEFF", 0, includeWheels = false, includeDriver = true)
        val noDriver = MeshBuilder.buildCarMesh(com.example.data.BodyStyle.COUPE_GT, "#FF2244", "#DDDDDD", "#00EEFF", 0, includeWheels = false, includeDriver = false)
        assertTrue("Garage car mesh without driver must have fewer vertices", noDriver.vertexCount < withDriver.vertexCount)

        assertTrue("Global leaderboard must contain ZERO bots", !com.example.data.GameRepository.INCLUDE_LEADERBOARD_BOTS)
        val maxMult = RaceEngine.computeAiSpeedMultiplier(1.0f, 200f)
        assertTrue("AI speed multiplier must stay fair <= 1.02f (got $maxMult)", maxMult <= 1.02f)
    }
}
