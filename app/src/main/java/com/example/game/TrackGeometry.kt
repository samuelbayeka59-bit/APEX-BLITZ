package com.example.game

import com.example.data.PowerUpType
import com.example.data.TrackId
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-5f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 1f)
    }
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
}

data class TrackSample(
    val s: Float,         // arc distance from start
    val pos: Vec3,        // centerline 3D position
    val forward: Vec3,    // unit tangent
    val right: Vec3,      // unit right vector (tilted by bank)
    val up: Vec3,         // unit up vector
    val curvature: Float, // signed turn rate
    val bank: Float       // radians
)

data class BoostPadDef(
    val s: Float,
    val lane: Float       // -1..1
)

data class PowerUpSpawn(
    val id: Int,
    val s: Float,
    val lane: Float,      // -0.7, 0.0, 0.7
    val type: PowerUpType
)

data class SceneryProp(
    val pos: Vec3,
    val yaw: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val colorRgb: FloatArray,
    val accentRgb: FloatArray,
    val kind: Int // 0 = skyscraper, 1 = canyon mesa, 2 = gantry arch, 3 = dock crane/container
)

class TrackGeometry(val trackId: TrackId) {
    val roadHalfWidth: Float = 9.5f
    val samples: List<TrackSample>
    val totalLength: Float
    val boostPads: List<BoostPadDef>
    val powerUpSpawns: List<PowerUpSpawn>
    val scenery: List<SceneryProp>
    val minimapPoints: List<Pair<Float, Float>>

    init {
        val controlPts = buildControlPoints(trackId)
        val rawSamples = ArrayList<Vec3>()
        val n = controlPts.size
        val subDivs = 14
        for (i in 0 until n) {
            val p0 = controlPts[(i - 1 + n) % n]
            val p1 = controlPts[i]
            val p2 = controlPts[(i + 1) % n]
            val p3 = controlPts[(i + 2) % n]
            for (j in 0 until subDivs) {
                val t = j.toFloat() / subDivs
                rawSamples.add(catmullRom(p0, p1, p2, p3, t))
            }
        }

        val count = rawSamples.size
        val built = ArrayList<TrackSample>(count)
        var accS = 0f
        for (i in 0 until count) {
            val prev = rawSamples[(i - 1 + count) % count]
            val curr = rawSamples[i]
            val next = rawSamples[(i + 1) % count]
            if (i > 0) accS += (curr - prev).length()
            val forward = (next - prev).normalized()
            val fPrev = (curr - prev).normalized()
            val fNext = (next - curr).normalized()
            val dAng = atan2(fNext.x, fNext.z) - atan2(fPrev.x, fPrev.z)
            var wrapped = dAng
            while (wrapped > PI) wrapped -= (2 * PI).toFloat()
            while (wrapped < -PI) wrapped += (2 * PI).toFloat()
            val curvature = wrapped * 18f
            val bank = (curvature * 0.22f).coerceIn(-0.18f, 0.18f)

            val worldUp = Vec3(0f, 1f, 0f)
            val baseRight = forward.cross(worldUp).normalized()
            val baseUp = baseRight.cross(forward).normalized()
            val right = (baseRight * cos(bank) + baseUp * sin(bank)).normalized()
            val up = right.cross(forward).normalized()

            built.add(TrackSample(accS, curr, forward, right, up, curvature, bank))
        }
        val closingDist = (rawSamples.first() - rawSamples.last()).length()
        totalLength = accS + closingDist
        samples = built

        // Generate minimap normalized points (0..1)
        val minX = samples.minOf { it.pos.x }
        val maxX = samples.maxOf { it.pos.x }
        val minZ = samples.minOf { it.pos.z }
        val maxZ = samples.maxOf { it.pos.z }
        val span = maxOf(maxX - minX, maxZ - minZ).coerceAtLeast(1f)
        val offX = (span - (maxX - minX)) * 0.5f
        val offZ = (span - (maxZ - minZ)) * 0.5f
        minimapPoints = samples.filterIndexed { idx, _ -> idx % 3 == 0 }.map {
            Pair((it.pos.x - minX + offX) / span, (it.pos.z - minZ + offZ) / span)
        }

        // Boost pads evenly placed along straights/sweeps
        val pads = ArrayList<BoostPadDef>()
        val padCount = 9
        for (i in 0 until padCount) {
            val s = ((i + 0.45f) / padCount) * totalLength
            val lane = when (i % 3) {
                0 -> -0.45f
                1 -> 0.0f
                else -> 0.45f
            }
            pads.add(BoostPadDef(s, lane))
        }
        boostPads = pads

        // Blur-style 3-lane glowing power-up rows!
        val spawns = ArrayList<PowerUpSpawn>()
        val rowCount = 10
        val pool = PowerUpType.entries
        var idGen = 1
        for (r in 0 until rowCount) {
            val s = ((r + 0.25f) / rowCount) * totalLength
            val lanes = listOf(-0.62f, 0f, 0.62f)
            lanes.forEachIndexed { laneIdx, lane ->
                val type = pool[(r * 3 + laneIdx) % pool.size]
                spawns.add(PowerUpSpawn(idGen++, s, lane, type))
            }
        }
        powerUpSpawns = spawns

        // Trackside 3D scenery (skyscrapers, canyon mesas, gantry arches, dock cranes)
        scenery = buildScenery(trackId, samples)
    }

    fun sampleAtDistance(distance: Float): TrackSample {
        var d = distance % totalLength
        if (d < 0f) d += totalLength
        var low = 0
        var high = samples.size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (samples[mid].s <= d) low = mid + 1 else high = mid - 1
        }
        val idx0 = high.coerceIn(0, samples.size - 1)
        val idx1 = (idx0 + 1) % samples.size
        val a = samples[idx0]
        val b = samples[idx1]
        val segLen = if (idx1 == 0) totalLength - a.s else (b.s - a.s)
        val t = if (segLen > 1e-4f) ((d - a.s) / segLen).coerceIn(0f, 1f) else 0f

        val pos = a.pos * (1f - t) + b.pos * t
        val forward = (a.forward * (1f - t) + b.forward * t).normalized()
        val right = (a.right * (1f - t) + b.right * t).normalized()
        val up = right.cross(forward).normalized()
        val curv = a.curvature * (1f - t) + b.curvature * t
        val bank = a.bank * (1f - t) + b.bank * t
        return TrackSample(d, pos, forward, right, up, curv, bank)
    }

    fun worldPos(distance: Float, lateralOffset: Float, heightOffset: Float = 0f): Vec3 {
        val sample = sampleAtDistance(distance)
        return sample.pos + sample.right * (lateralOffset * roadHalfWidth) + sample.up * heightOffset
    }

    private fun catmullRom(p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3, t: Float): Vec3 {
        val t2 = t * t
        val t3 = t2 * t
        val x = 0.5f * ((2f * p1.x) + (-p0.x + p2.x) * t + (2f * p0.x - 5f * p1.x + 4f * p2.x - p3.x) * t2 + (-p0.x + 3f * p1.x - 3f * p2.x + p3.x) * t3)
        val y = 0.5f * ((2f * p1.y) + (-p0.y + p2.y) * t + (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * t2 + (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * t3)
        val z = 0.5f * ((2f * p1.z) + (-p0.z + p2.z) * t + (2f * p0.z - 5f * p1.z + 4f * p2.z - p3.z) * t2 + (-p0.z + 3f * p1.z - 3f * p2.z + p3.z) * t3)
        return Vec3(x, y, z)
    }

    private fun buildControlPoints(id: TrackId): List<Vec3> = when (id) {
        TrackId.NEON_BAY -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(0f, 1.5f, 130f),
            Vec3(35f, 4f, 250f),
            Vec3(120f, 8f, 310f),
            Vec3(220f, 5f, 270f),
            Vec3(275f, 0f, 175f),
            Vec3(240f, -2f, 65f),
            Vec3(170f, 1f, -25f),
            Vec3(145f, 4f, -125f),
            Vec3(65f, 2f, -180f),
            Vec3(-18f, 0f, -125f)
        )
        TrackId.CANYON_RUN -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(10f, 6f, 120f),
            Vec3(85f, 14f, 210f),
            Vec3(45f, 18f, 310f),
            Vec3(-55f, 12f, 345f),
            Vec3(-120f, 4f, 250f),
            Vec3(-65f, -3f, 160f),
            Vec3(-135f, -5f, 65f),
            Vec3(-105f, -2f, -45f),
            Vec3(-25f, 1f, -110f)
        )
        TrackId.MIDNIGHT_DOCKS -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(0f, 0f, 150f),
            Vec3(65f, 1f, 260f),
            Vec3(180f, 2f, 260f),
            Vec3(240f, 4f, 160f),
            Vec3(185f, 2f, 70f),
            Vec3(250f, 0f, -30f),
            Vec3(200f, -1f, -145f),
            Vec3(80f, 0f, -155f),
            Vec3(10f, 0f, -95f)
        )
        TrackId.REDLINE_GORGE -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(0f, 8f, 155f),
            Vec3(75f, 16f, 280f),
            Vec3(185f, 12f, 325f),
            Vec3(265f, 4f, 230f),
            Vec3(210f, -2f, 115f),
            Vec3(275f, -6f, -10f),
            Vec3(195f, -4f, -140f),
            Vec3(75f, 2f, -185f),
            Vec3(-25f, 3f, -115f)
        )
    }

    private fun buildScenery(id: TrackId, pts: List<TrackSample>): List<SceneryProp> {
        val list = ArrayList<SceneryProp>()
        var seed = when (id) {
            TrackId.NEON_BAY -> 17
            TrackId.CANYON_RUN -> 31
            TrackId.MIDNIGHT_DOCKS -> 47
            TrackId.REDLINE_GORGE -> 63
        }
        fun nextRand(): Float {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            return (seed % 10000) / 10000f
        }

        // Start/finish + periodic neon gantry arches
        for (i in pts.indices step 22) {
            val s = pts[i]
            val yaw = atan2(s.forward.x, s.forward.z)
            val accent = if (i == 0) floatArrayOf(1f, 1f, 1f)
            else if ((i / 22) % 2 == 0) floatArrayOf(0f, 0.9f, 1f)
            else floatArrayOf(1f, 0.12f, 0.54f)
            list.add(
                SceneryProp(
                    pos = s.pos,
                    yaw = yaw,
                    width = roadHalfWidth * 2.15f,
                    height = 8.5f,
                    depth = 1.6f,
                    colorRgb = floatArrayOf(0.08f, 0.11f, 0.18f),
                    accentRgb = accent,
                    kind = 2
                )
            )
        }

        // Side buildings / canyon rocks / dock containers
        for (i in pts.indices step 4) {
            val s = pts[i]
            val yaw = atan2(s.forward.x, s.forward.z)
            for (side in listOf(-1f, 1f)) {
                val dist = roadHalfWidth + 8.5f + nextRand() * 14f
                val p = s.pos + s.right * (side * dist)
                when (id) {
                    TrackId.NEON_BAY -> {
                        val h = 18f + nextRand() * 48f
                        val w = 7f + nextRand() * 8f
                        val d = 8f + nextRand() * 9f
                        val neon = if (side < 0f) floatArrayOf(0f, 0.9f, 1f) else floatArrayOf(1f, 0.12f, 0.54f)
                        val tone = 0.06f + nextRand() * 0.07f
                        list.add(
                            SceneryProp(
                                pos = Vec3(p.x, p.y - 2f, p.z),
                                yaw = yaw,
                                width = w,
                                height = h,
                                depth = d,
                                colorRgb = floatArrayOf(tone, tone * 1.25f, tone * 1.9f),
                                accentRgb = neon,
                                kind = 0
                            )
                        )
                    }
                    TrackId.CANYON_RUN -> {
                        val h = 14f + nextRand() * 34f
                        val w = 10f + nextRand() * 14f
                        val d = 10f + nextRand() * 14f
                        val warm = 0.18f + nextRand() * 0.16f
                        list.add(
                            SceneryProp(
                                pos = Vec3(p.x, p.y - 3f, p.z),
                                yaw = yaw + nextRand() * 0.6f,
                                width = w,
                                height = h,
                                depth = d,
                                colorRgb = floatArrayOf(warm * 1.25f, warm * 0.62f, warm * 0.55f),
                                accentRgb = if (side < 0f) floatArrayOf(1f, 0.62f, 0f) else floatArrayOf(0f, 0.9f, 1f),
                                kind = 1
                            )
                        )
                    }
                    TrackId.MIDNIGHT_DOCKS -> {
                        val h = 8f + nextRand() * 24f
                        val w = 6f + nextRand() * 6f
                        val d = 11f + nextRand() * 8f
                        val accent = if (nextRand() > 0.5f) floatArrayOf(1f, 0.58f, 0f) else floatArrayOf(0f, 0.9f, 1f)
                        list.add(
                            SceneryProp(
                                pos = Vec3(p.x, p.y - 1.5f, p.z),
                                yaw = yaw,
                                width = w,
                                height = h,
                                depth = d,
                                colorRgb = floatArrayOf(0.09f, 0.13f, 0.17f),
                                accentRgb = accent,
                                kind = 3
                            )
                        )
                    }
                    TrackId.REDLINE_GORGE -> {
                        val h = 16f + nextRand() * 40f
                        val w = 9f + nextRand() * 11f
                        val d = 9f + nextRand() * 12f
                        list.add(
                            SceneryProp(
                                pos = Vec3(p.x, p.y - 3f, p.z),
                                yaw = yaw + nextRand() * 0.5f,
                                width = w,
                                height = h,
                                depth = d,
                                colorRgb = floatArrayOf(0.14f, 0.08f, 0.16f),
                                accentRgb = if (side < 0f) floatArrayOf(1f, 0.2f, 0.35f) else floatArrayOf(0f, 0.9f, 1f),
                                kind = 1
                            )
                        )
                    }
                }
            }
        }
        return list
    }
}
