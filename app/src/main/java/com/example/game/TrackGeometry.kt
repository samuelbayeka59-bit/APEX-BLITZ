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
    val curvature: Float, // signed turn rate (+ = left turn, - = right turn)
    val bank: Float,      // radians
    val inTunnel: Boolean = false,
    val onBridge: Boolean = false,
    val shortcutSide: Int = 0, // -1 left shortcut open, +1 right shortcut open, 0 closed
    val ravineSide: Int = 0,   // -1 left cliff drop-off, +1 right cliff drop-off, 0 safe wall
    val inDoubleRoad: Boolean = false
)

data class BoostPadDef(
    val s: Float,
    val lane: Float       // -1..1
)

data class PowerUpSpawn(
    val id: Int,
    val s: Float,
    val lane: Float,      // -0.62, 0.0, 0.62
    val type: PowerUpType
)

data class BreakablePropDef(
    val id: Int,
    val s: Float,
    val lane: Float,      // roadside -0.84 or 0.84 (cones/barrels)
    val isBarrel: Boolean // true = red/amber barrel, false = traffic cone
)

data class StructureZone(
    val startIdx: Int,
    val endIdx: Int
)

data class SideZone(
    val startIdx: Int,
    val endIdx: Int,
    val sideSign: Int // -1 left, +1 right
)

data class SceneryProp(
    val pos: Vec3,
    val yaw: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val colorRgb: FloatArray,
    val accentRgb: FloatArray,
    val kind: Int // 0=skyscraper, 1=canyon mesa, 2=gantry arch, 3=dock crane/container, 4=pine tree, 5=solar array, 6=market stall, 7=lit house/shop, 8=chevron, 9=floodlight, 10=billboard, 11=harbor crane, 12=rural field/farmhouse, 13=lower overpass road crossing
)

class TrackGeometry(val trackId: TrackId) {
    val roadHalfWidth: Float = 11.2f
    val samples: List<TrackSample>
    val totalLength: Float
    val boostPads: List<BoostPadDef>
    val powerUpSpawns: List<PowerUpSpawn>
    val breakables: List<BreakablePropDef>
    val scenery: List<SceneryProp>
    val tunnelZones: List<StructureZone>
    val bridgeZones: List<StructureZone>
    val shortcutZones: List<SideZone>
    val ravineZones: List<SideZone>
    val doubleZones: List<StructureZone>
    val minimapPoints: List<Pair<Float, Float>>
    val waterLevelY: Float

    init {
        val rawCtrl = buildControlPoints(trackId)
        val xzScale = when (trackId) {
            TrackId.NEON_BAY -> 9.0f
            TrackId.METRO_TUNNEL -> 9.3f
            TrackId.CANYON_RUN -> 9.5f
            TrackId.SOLAR_DESERT -> 9.8f
            TrackId.MIDNIGHT_DOCKS -> 10.0f
            TrackId.SKY_BRIDGE -> 10.4f
            TrackId.STORM_COAST -> 10.8f
            TrackId.REDLINE_GORGE -> 11.2f
        }
        val controlPts = rawCtrl.map { Vec3(it.x * xzScale, it.y * 2.4f, it.z * xzScale) }
        val rawSamples = ArrayList<Vec3>()
        val n = controlPts.size
        val subDivs = 26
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
        val tunnels = buildTunnelZones(trackId, count)
        val bridges = buildBridgeZones(trackId, count)
        val shortcuts = buildShortcutZones(trackId, count)
        val ravines = buildRavineZones(trackId, count)
        val doubles = buildDoubleRoadZones(trackId, count)
        tunnelZones = tunnels
        bridgeZones = bridges
        shortcutZones = shortcuts
        ravineZones = ravines
        doubleZones = doubles

        fun idxIn(idx: Int, zones: List<StructureZone>): Boolean =
            zones.any { idx in it.startIdx..it.endIdx }

        fun sideIn(idx: Int, zones: List<SideZone>): Int =
            zones.firstOrNull { idx in it.startIdx..it.endIdx }?.sideSign ?: 0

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
            val curvature = wrapped * 16f
            val bank = (curvature * 0.18f).coerceIn(-0.14f, 0.14f)

            val worldUp = Vec3(0f, 1f, 0f)
            val baseRight = forward.cross(worldUp).normalized()
            val baseUp = baseRight.cross(forward).normalized()
            val right = (baseRight * cos(bank) + baseUp * sin(bank)).normalized()
            val up = right.cross(forward).normalized()

            built.add(
                TrackSample(
                    s = accS,
                    pos = curr,
                    forward = forward,
                    right = right,
                    up = up,
                    curvature = curvature,
                    bank = bank,
                    inTunnel = idxIn(i, tunnels),
                    onBridge = idxIn(i, bridges),
                    shortcutSide = sideIn(i, shortcuts),
                    ravineSide = sideIn(i, ravines),
                    inDoubleRoad = idxIn(i, doubles)
                )
            )
        }
        val closingDist = (rawSamples.first() - rawSamples.last()).length()
        totalLength = accS + closingDist
        samples = built

        val minY = samples.minOf { it.pos.y }
        waterLevelY = when (trackId) {
            TrackId.SKY_BRIDGE -> minY - 12f
            TrackId.STORM_COAST -> minY - 9f
            TrackId.MIDNIGHT_DOCKS -> minY - 7f
            else -> minY - 14f
        }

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

        // Ground boost pads intentionally removed per realism redesign
        boostPads = emptyList()

        // Tactical Blur-style pickup zones spread across the long 3-5 min lap (12 zones per lap)
        val spawns = ArrayList<PowerUpSpawn>()
        val rowCount = 12
        val pool = PowerUpType.entries
        var idGen = 1
        for (r in 0 until rowCount) {
            val s = ((r + 0.35f) / rowCount) * totalLength
            val lanes = listOf(-0.62f, 0f, 0.62f)
            lanes.forEachIndexed { laneIdx, lane ->
                val type = pool[(r * 3 + laneIdx) % pool.size]
                spawns.add(PowerUpSpawn(idGen++, s, lane, type))
            }
        }
        powerUpSpawns = spawns

        // Destructible roadside barrels & cones along the full extended circuit
        val props = ArrayList<BreakablePropDef>()
        var bId = 1
        for (i in 0 until 48) {
            val baseS = ((i + 0.6f) / 48f) * totalLength
            val side = if (i % 2 == 0) -0.86f else 0.86f
            props.add(BreakablePropDef(bId++, baseS, side, isBarrel = (i % 3 != 0)))
        }
        breakables = props

        scenery = buildScenery(trackId, samples)
    }

    private fun buildTunnelZones(id: TrackId, count: Int): List<StructureZone> = when (id) {
        TrackId.NEON_BAY -> listOf(
            StructureZone((count * 0.16f).toInt(), (count * 0.24f).toInt()),
            StructureZone((count * 0.62f).toInt(), (count * 0.74f).toInt())
        )
        TrackId.CANYON_RUN -> listOf(
            StructureZone((count * 0.34f).toInt(), (count * 0.46f).toInt()),
            StructureZone((count * 0.74f).toInt(), (count * 0.80f).toInt())
        )
        TrackId.MIDNIGHT_DOCKS -> listOf(
            StructureZone((count * 0.58f).toInt(), (count * 0.68f).toInt())
        )
        TrackId.REDLINE_GORGE -> listOf(
            StructureZone((count * 0.24f).toInt(), (count * 0.36f).toInt()),
            StructureZone((count * 0.68f).toInt(), (count * 0.76f).toInt())
        )
        TrackId.METRO_TUNNEL -> listOf(
            StructureZone((count * 0.06f).toInt(), (count * 0.40f).toInt()),
            StructureZone((count * 0.54f).toInt(), (count * 0.86f).toInt())
        )
        TrackId.SKY_BRIDGE -> listOf(
            StructureZone((count * 0.49f).toInt(), (count * 0.57f).toInt())
        )
        TrackId.SOLAR_DESERT -> listOf(
            StructureZone((count * 0.66f).toInt(), (count * 0.74f).toInt())
        )
        TrackId.STORM_COAST -> listOf(
            StructureZone((count * 0.52f).toInt(), (count * 0.66f).toInt())
        )
    }

    private fun buildBridgeZones(id: TrackId, count: Int): List<StructureZone> = when (id) {
        TrackId.NEON_BAY -> listOf(
            StructureZone((count * 0.28f).toInt(), (count * 0.40f).toInt()),
            StructureZone((count * 0.80f).toInt(), (count * 0.90f).toInt())
        )
        TrackId.CANYON_RUN -> listOf(StructureZone((count * 0.64f).toInt(), (count * 0.72f).toInt()))
        TrackId.MIDNIGHT_DOCKS -> listOf(
            StructureZone((count * 0.22f).toInt(), (count * 0.38f).toInt()),
            StructureZone((count * 0.72f).toInt(), (count * 0.84f).toInt())
        )
        TrackId.REDLINE_GORGE -> listOf(StructureZone((count * 0.54f).toInt(), (count * 0.66f).toInt()))
        TrackId.METRO_TUNNEL -> listOf(StructureZone((count * 0.43f).toInt(), (count * 0.51f).toInt()))
        TrackId.SKY_BRIDGE -> listOf(
            StructureZone((count * 0.10f).toInt(), (count * 0.46f).toInt()),
            StructureZone((count * 0.60f).toInt(), (count * 0.89f).toInt())
        )
        TrackId.SOLAR_DESERT -> listOf(StructureZone((count * 0.30f).toInt(), (count * 0.44f).toInt()))
        TrackId.STORM_COAST -> listOf(StructureZone((count * 0.12f).toInt(), (count * 0.34f).toInt()))
    }

    /** Double-road split highway segments with raised central median divider! */
    private fun buildDoubleRoadZones(id: TrackId, count: Int): List<StructureZone> = when (id) {
        TrackId.NEON_BAY -> listOf(
            StructureZone((count * 0.01f).toInt(), (count * 0.06f).toInt()),
            StructureZone((count * 0.44f).toInt(), (count * 0.56f).toInt())
        )
        TrackId.MIDNIGHT_DOCKS -> listOf(
            StructureZone((count * 0.02f).toInt(), (count * 0.09f).toInt()),
            StructureZone((count * 0.42f).toInt(), (count * 0.54f).toInt())
        )
        TrackId.SOLAR_DESERT -> listOf(
            StructureZone((count * 0.02f).toInt(), (count * 0.10f).toInt()),
            StructureZone((count * 0.48f).toInt(), (count * 0.58f).toInt())
        )
        else -> listOf(
            StructureZone((count * 0.02f).toInt(), (count * 0.08f).toInt()),
            StructureZone((count * 0.50f).toInt(), (count * 0.58f).toInt())
        )
    }

    /** Multiple frequent, unmistakable Blur-style shortcut bypasses starting early in EVERY lap! */
    private fun buildShortcutZones(id: TrackId, count: Int): List<SideZone> = when (id) {
        TrackId.NEON_BAY -> listOf(
            SideZone((count * 0.03f).toInt(), (count * 0.09f).toInt(), 1),
            SideZone((count * 0.25f).toInt(), (count * 0.31f).toInt(), -1),
            SideZone((count * 0.41f).toInt(), (count * 0.48f).toInt(), 1),
            SideZone((count * 0.54f).toInt(), (count * 0.60f).toInt(), -1),
            SideZone((count * 0.91f).toInt(), (count * 0.96f).toInt(), 1)
        )
        TrackId.CANYON_RUN -> listOf(
            SideZone((count * 0.04f).toInt(), (count * 0.10f).toInt(), -1),
            SideZone((count * 0.14f).toInt(), (count * 0.21f).toInt(), 1),
            SideZone((count * 0.50f).toInt(), (count * 0.58f).toInt(), 1),
            SideZone((count * 0.72f).toInt(), (count * 0.78f).toInt(), -1)
        )
        TrackId.SOLAR_DESERT -> listOf(
            SideZone((count * 0.04f).toInt(), (count * 0.11f).toInt(), 1),
            SideZone((count * 0.18f).toInt(), (count * 0.25f).toInt(), -1),
            SideZone((count * 0.55f).toInt(), (count * 0.63f).toInt(), 1),
            SideZone((count * 0.78f).toInt(), (count * 0.86f).toInt(), -1)
        )
        TrackId.METRO_TUNNEL -> listOf(
            SideZone((count * 0.03f).toInt(), (count * 0.09f).toInt(), 1),
            SideZone((count * 0.18f).toInt(), (count * 0.26f).toInt(), -1),
            SideZone((count * 0.60f).toInt(), (count * 0.68f).toInt(), 1),
            SideZone((count * 0.87f).toInt(), (count * 0.94f).toInt(), -1)
        )
        TrackId.MIDNIGHT_DOCKS -> listOf(
            SideZone((count * 0.03f).toInt(), (count * 0.10f).toInt(), -1),
            SideZone((count * 0.42f).toInt(), (count * 0.50f).toInt(), 1),
            SideZone((count * 0.85f).toInt(), (count * 0.93f).toInt(), -1)
        )
        TrackId.REDLINE_GORGE -> listOf(
            SideZone((count * 0.04f).toInt(), (count * 0.11f).toInt(), 1),
            SideZone((count * 0.39f).toInt(), (count * 0.47f).toInt(), -1),
            SideZone((count * 0.70f).toInt(), (count * 0.77f).toInt(), 1)
        )
        TrackId.SKY_BRIDGE -> listOf(
            SideZone((count * 0.03f).toInt(), (count * 0.09f).toInt(), 1),
            SideZone((count * 0.50f).toInt(), (count * 0.58f).toInt(), -1),
            SideZone((count * 0.90f).toInt(), (count * 0.96f).toInt(), 1)
        )
        TrackId.STORM_COAST -> listOf(
            SideZone((count * 0.04f).toInt(), (count * 0.10f).toInt(), -1),
            SideZone((count * 0.37f).toInt(), (count * 0.44f).toInt(), -1),
            SideZone((count * 0.70f).toInt(), (count * 0.78f).toInt(), 1)
        )
    }

    /** Mountain & coastal cliffside ravines where losing control plunges off the road and explodes! */
    private fun buildRavineZones(id: TrackId, count: Int): List<SideZone> = when (id) {
        TrackId.CANYON_RUN -> listOf(
            SideZone((count * 0.22f).toInt(), (count * 0.33f).toInt(), 1),
            SideZone((count * 0.82f).toInt(), (count * 0.92f).toInt(), -1)
        )
        TrackId.REDLINE_GORGE -> listOf(
            SideZone((count * 0.19f).toInt(), (count * 0.23f).toInt(), 1),
            SideZone((count * 0.80f).toInt(), (count * 0.92f).toInt(), 1)
        )
        TrackId.STORM_COAST -> listOf(
            SideZone((count * 0.46f).toInt(), (count * 0.51f).toInt(), 1),
            SideZone((count * 0.81f).toInt(), (count * 0.91f).toInt(), -1)
        )
        else -> emptyList()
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
        return TrackSample(
            d, pos, forward, right, up, curv, bank,
            a.inTunnel || b.inTunnel,
            a.onBridge || b.onBridge,
            if (t < 0.5f) a.shortcutSide else b.shortcutSide,
            if (t < 0.5f) a.ravineSide else b.ravineSide,
            a.inDoubleRoad || b.inDoubleRoad
        )
    }

    fun worldPos(distance: Float, lateralOffset: Float, heightOffset: Float = 0f): Vec3 {
        val sample = sampleAtDistance(distance)
        return sample.pos + sample.right * (lateralOffset * roadHalfWidth) + sample.up * heightOffset
    }

    data class TrackProjection(
        val s: Float,
        val lateralNorm: Float, // -1..+1 relative to roadHalfWidth (may exceed ±1 outside barrier)
        val lateralMeters: Float,
        val sample: TrackSample
    )

    /** Fast local projection of a world (x, z) point onto the track centerline for true manual driving physics. */
    fun projectOntoTrack(worldX: Float, worldZ: Float, hintDist: Float): TrackProjection {
        val n = samples.size
        var h = hintDist % totalLength
        if (h < 0f) h += totalLength
        val approxIdx = ((h / totalLength) * n).toInt().coerceIn(0, n - 1)
        val searchHalf = 26

        var bestIdx = approxIdx
        var bestDistSq = Float.MAX_VALUE
        for (offset in -searchHalf..searchHalf) {
            val idx = ((approxIdx + offset) % n + n) % n
            val p = samples[idx].pos
            val dx = worldX - p.x
            val dz = worldZ - p.z
            val d2 = dx * dx + dz * dz
            if (d2 < bestDistSq) {
                bestDistSq = d2
                bestIdx = idx
            }
        }
        // Fallback full scan only if car jumped very far from hint
        if (bestDistSq > 6400f) {
            for (i in 0 until n) {
                val p = samples[i].pos
                val dx = worldX - p.x
                val dz = worldZ - p.z
                val d2 = dx * dx + dz * dz
                if (d2 < bestDistSq) {
                    bestDistSq = d2
                    bestIdx = i
                }
            }
        }

        val a = samples[bestIdx]
        val next = samples[(bestIdx + 1) % n]
        val segLen = ((if (bestIdx == n - 1) totalLength - a.s else next.s - a.s)).coerceAtLeast(0.5f)
        val flatFwd = Vec3(a.forward.x, 0f, a.forward.z).normalized()
        val relX = worldX - a.pos.x
        val relZ = worldZ - a.pos.z
        val along = (relX * flatFwd.x + relZ * flatFwd.z).coerceIn(-segLen, segLen)
        val sDist = ((a.s + along) % totalLength + totalLength) % totalLength
        val interp = sampleAtDistance(sDist)
        val flatRight = Vec3(interp.right.x, 0f, interp.right.z).normalized()
        val latMeters = (worldX - interp.pos.x) * flatRight.x + (worldZ - interp.pos.z) * flatRight.z
        return TrackProjection(
            s = sDist,
            lateralNorm = latMeters / roadHalfWidth,
            lateralMeters = latMeters,
            sample = interp
        )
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
            Vec3(0f, 2f, 130f),
            Vec3(35f, 6f, 250f),
            Vec3(120f, 10f, 310f),
            Vec3(220f, 6f, 270f),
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
            Vec3(65f, 4f, 260f),
            Vec3(180f, 7f, 260f),
            Vec3(240f, 5f, 160f),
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
        TrackId.METRO_TUNNEL -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(0f, -3f, 145f),
            Vec3(40f, -6f, 280f),
            Vec3(145f, -5f, 345f),
            Vec3(255f, -2f, 280f),
            Vec3(290f, 2f, 150f),
            Vec3(215f, -2f, 40f),
            Vec3(195f, -6f, -95f),
            Vec3(100f, -4f, -175f),
            Vec3(10f, 0f, -120f)
        )
        TrackId.SKY_BRIDGE -> listOf(
            Vec3(0f, 4f, 0f),
            Vec3(0f, 10f, 175f),
            Vec3(35f, 14f, 345f),
            Vec3(150f, 12f, 420f),
            Vec3(275f, 6f, 355f),
            Vec3(325f, 4f, 200f),
            Vec3(295f, 10f, 35f),
            Vec3(215f, 12f, -110f),
            Vec3(95f, 8f, -175f),
            Vec3(12f, 4f, -110f)
        )
        TrackId.SOLAR_DESERT -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(0f, 2f, 170f),
            Vec3(55f, 6f, 325f),
            Vec3(175f, 11f, 360f),
            Vec3(285f, 8f, 265f),
            Vec3(315f, 2f, 125f),
            Vec3(250f, -1f, -20f),
            Vec3(165f, 2f, -135f),
            Vec3(55f, 4f, -165f),
            Vec3(-15f, 1f, -100f)
        )
        TrackId.STORM_COAST -> listOf(
            Vec3(0f, 2f, 0f),
            Vec3(12f, 6f, 145f),
            Vec3(95f, 12f, 265f),
            Vec3(205f, 8f, 295f),
            Vec3(285f, 3f, 200f),
            Vec3(245f, -2f, 75f),
            Vec3(270f, 0f, -55f),
            Vec3(180f, 3f, -160f),
            Vec3(65f, 6f, -165f),
            Vec3(-20f, 2f, -105f)
        )
    }

    private fun buildScenery(id: TrackId, pts: List<TrackSample>): List<SceneryProp> {
        val list = ArrayList<SceneryProp>()
        var seed = 17 + id.ordinal * 31
        fun nextRand(): Float {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            return (seed % 10000) / 10000f
        }

        // Start/finish grand truss gantry + periodic highway overhead sign gantries (skip inside tunnels)
        for (i in pts.indices step 20) {
            val s = pts[i]
            if (i != 0 && (s.inTunnel || s.onBridge)) continue
            val yaw = atan2(s.forward.x, s.forward.z)
            val accent = when {
                i == 0 -> floatArrayOf(1f, 0.2f, 0.2f)
                (i / 20) % 2 == 0 -> floatArrayOf(0f, 0.88f, 1f)
                else -> floatArrayOf(1f, 0.56f, 0.12f)
            }
            list.add(
                SceneryProp(
                    pos = s.pos,
                    yaw = yaw,
                    width = roadHalfWidth * 2.15f,
                    height = if (i == 0) 9.8f else 8.8f,
                    depth = if (i == 0) 2.4f else 1.6f,
                    colorRgb = floatArrayOf(0.11f, 0.13f, 0.19f),
                    accentRgb = accent,
                    kind = 2
                )
            )
            // Twin stadium floodlight towers framing start/finish & major highway gantries
            if (!s.inTunnel && !s.onBridge && (i == 0 || i % 40 == 0)) {
                for (side in listOf(-1f, 1f)) {
                    val fPos = s.pos + s.right * (side * (roadHalfWidth + 6.5f))
                    list.add(
                        SceneryProp(
                            Vec3(fPos.x, fPos.y - 0.5f, fPos.z),
                            yaw + (if (side < 0f) 0.45f else -0.45f),
                            5.2f, 17.5f, 1.4f,
                            floatArrayOf(0.22f, 0.25f, 0.30f),
                            floatArrayOf(1.0f, 0.94f, 0.78f),
                            9
                        )
                    )
                }
            }
        }

        // Crisp Blur-style outer-corner glowing chevron boards guiding the eye into turns!
        for (i in pts.indices step 2) {
            val s = pts[i]
            if (s.inTunnel) continue
            if (kotlin.math.abs(s.curvature) > 0.26f) {
                val outerSide = if (s.curvature > 0f) 1f else -1f
                val cp = s.pos + s.right * (outerSide * (roadHalfWidth + 1.25f))
                val yaw = atan2(s.forward.x, s.forward.z) + (if (outerSide > 0f) -0.25f else 0.25f)
                val chevronColor = when (id) {
                    TrackId.SOLAR_DESERT, TrackId.CANYON_RUN -> floatArrayOf(1.0f, 0.65f, 0.05f)
                    TrackId.REDLINE_GORGE -> floatArrayOf(1.0f, 0.20f, 0.42f)
                    else -> floatArrayOf(1.0f, 0.86f, 0.08f)
                }
                list.add(
                    SceneryProp(
                        Vec3(cp.x, cp.y + 0.15f, cp.z), yaw, 2.2f, 1.8f, 0.25f,
                        floatArrayOf(0.06f, 0.07f, 0.09f), chevronColor, 8
                    )
                )
            }
        }

        // Iconic harbor giant shipping cranes arching beside/over MIDNIGHT_DOCKS & STORM_COAST
        if (id == TrackId.MIDNIGHT_DOCKS || id == TrackId.STORM_COAST) {
            val craneStep = if (id == TrackId.MIDNIGHT_DOCKS) 18 else 28
            for (i in 8 until pts.size step craneStep) {
                val s = pts[i]
                if (s.inTunnel) continue
                val side = if ((i / craneStep) % 2 == 0) -1f else 1f
                val cp = s.pos + s.right * (side * (roadHalfWidth + 13.5f))
                val yaw = atan2(s.forward.x, s.forward.z)
                val craneCol = if (id == TrackId.MIDNIGHT_DOCKS) floatArrayOf(0.86f, 0.38f, 0.10f) else floatArrayOf(0.88f, 0.68f, 0.12f)
                list.add(
                    SceneryProp(
                        Vec3(cp.x, cp.y - 1.0f, cp.z), yaw, 7.5f, 29f, 16f,
                        craneCol, floatArrayOf(1.0f, 0.88f, 0.56f), 11
                    )
                )
            }
        }

        // Illuminated city & sponsor billboards lining avenues across all tracks
        for (i in 6 until pts.size step 11) {
            val s = pts[i]
            if (s.inTunnel || s.onBridge) continue
            val side = if ((i / 11) % 2 == 0) -1f else 1f
            val bp = s.pos + s.right * (side * (roadHalfWidth + 8.5f))
            val yaw = atan2(s.forward.x, s.forward.z) + (if (side < 0f) 0.35f else -0.35f)
            val boardAccent = when ((i / 11) % 4) {
                0 -> floatArrayOf(0.0f, 0.88f, 1.0f)
                1 -> floatArrayOf(1.0f, 0.18f, 0.56f)
                2 -> floatArrayOf(1.0f, 0.72f, 0.08f)
                else -> floatArrayOf(0.18f, 0.96f, 0.56f)
            }
            list.add(
                SceneryProp(
                    Vec3(bp.x, bp.y - 0.5f, bp.z), yaw, 9.5f, 11.2f, 0.65f,
                    floatArrayOf(0.07f, 0.10f, 0.16f), boardAccent, 10
                )
            )
        }

        // Multi-level overpass cross-roads running underneath elevated bridge zones!
        for (zone in bridgeZones) {
            val midIdx = ((zone.startIdx + zone.endIdx) / 2).coerceIn(0, pts.lastIndex)
            val s = pts[midIdx]
            val lowerPos = Vec3(s.pos.x, (s.pos.y - 12.5f).coerceAtLeast(waterLevelY + 2f), s.pos.z)
            val crossYaw = atan2(s.right.x, s.right.z)
            list.add(
                SceneryProp(
                    pos = lowerPos,
                    yaw = crossYaw,
                    width = 16f,
                    height = 0.6f,
                    depth = 165f,
                    colorRgb = floatArrayOf(0.09f, 0.10f, 0.13f),
                    accentRgb = floatArrayOf(1.0f, 0.78f, 0.28f),
                    kind = 13
                )
            )
        }

        // Elevated highway OVERPASSES crossing DIRECTLY ABOVE the player's road (multi-level cities like Blur!)
        val overSteps = listOf(0.05f, 0.22f, 0.38f, 0.57f, 0.79f, 0.94f)
        for (frac in overSteps) {
            val idx = (pts.size * frac).toInt().coerceIn(2, pts.lastIndex - 2)
            val s = pts[idx]
            if (s.inTunnel || s.onBridge) continue
            val crossYaw = atan2(s.right.x, s.right.z)
            val deckPos = Vec3(s.pos.x, s.pos.y + 10.6f, s.pos.z)
            list.add(
                SceneryProp(
                    pos = deckPos,
                    yaw = crossYaw,
                    width = 14.5f,
                    height = 10.6f,
                    depth = 140f,
                    colorRgb = floatArrayOf(0.20f, 0.22f, 0.27f),
                    accentRgb = floatArrayOf(1.0f, 0.80f, 0.28f),
                    kind = 14
                )
            )
        }

        // Glowing Shortcut Entry Arch Portals right at the start of EVERY shortcut bypass!
        for (sc in shortcutZones) {
            val s = pts[sc.startIdx.coerceIn(0, pts.lastIndex)]
            val yaw = atan2(s.forward.x, s.forward.z)
            val archPos = s.pos + s.right * (sc.sideSign * (roadHalfWidth + 4.3f))
            list.add(
                SceneryProp(
                    pos = archPos,
                    yaw = yaw,
                    width = 8.8f,
                    height = 6.8f,
                    depth = 1.6f,
                    colorRgb = floatArrayOf(0.07f, 0.14f, 0.22f),
                    accentRgb = floatArrayOf(0.0f, 0.95f, 1.0f),
                    kind = 17
                )
            )
            // Mid-shortcut glowing arrow beacon arch
            val midS = pts[((sc.startIdx + sc.endIdx) / 2).coerceIn(0, pts.lastIndex)]
            val midYaw = atan2(midS.forward.x, midS.forward.z)
            val midPos = midS.pos + midS.right * (sc.sideSign * (roadHalfWidth + 4.3f))
            list.add(
                SceneryProp(
                    pos = midPos,
                    yaw = midYaw,
                    width = 8.8f,
                    height = 6.2f,
                    depth = 1.1f,
                    colorRgb = floatArrayOf(0.09f, 0.14f, 0.20f),
                    accentRgb = floatArrayOf(1.0f, 0.72f, 0.08f),
                    kind = 17
                )
            )
        }

        // Rich DENSE roadside districts interpolated between segments (~18m spacing instead of ~90m!)
        // Districts rotate every ~20% of the lap so the scenery constantly changes and never bores the player!
        val houseWallColors = listOf(
            floatArrayOf(0.76f, 0.42f, 0.28f), // warm terracotta
            floatArrayOf(0.82f, 0.76f, 0.64f), // sunlit cream
            floatArrayOf(0.32f, 0.46f, 0.62f), // coastal slate blue
            floatArrayOf(0.72f, 0.62f, 0.34f), // ochre stucco
            floatArrayOf(0.38f, 0.52f, 0.40f), // sage green
            floatArrayOf(0.66f, 0.28f, 0.32f)  // brick red
        )
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            if (a.inTunnel || a.onBridge) continue
            val district = ((i.toFloat() / pts.size) * 5f).toInt().coerceIn(0, 4)

            // 2 sub-slots per segment -> dense continuous neighborhood/city streets!
            for (sub in 0..1) {
                val t = sub * 0.5f
                val sPos = a.pos * (1f - t) + b.pos * t
                val sRight = (a.right * (1f - t) + b.right * t).normalized()
                val sFwd = (a.forward * (1f - t) + b.forward * t).normalized()
                val yaw = atan2(sFwd.x, sFwd.z)

                for (side in listOf(-1f, 1f)) {
                    // Keep shortcut bypass & ravine cliffside open with clear sightline!
                    if (a.shortcutSide != 0 && a.shortcutSide == side.toInt()) continue
                    if (a.ravineSide != 0 && a.ravineSide == side.toInt()) continue
                    val roll = nextRand()

                    // Periodic roadside glowing gas/service station in urban/commercial stretches
                    if (sub == 0 && i % 16 == 4 && side > 0f) {
                        val gPos = sPos + sRight * (side * (roadHalfWidth + 13.5f))
                        val stationAccent = if ((i / 16) % 2 == 0) floatArrayOf(0.95f, 0.22f, 0.18f) else floatArrayOf(0.0f, 0.85f, 1.0f)
                        list.add(
                            SceneryProp(
                                Vec3(gPos.x, gPos.y - 0.4f, gPos.z), yaw, 13f, 6.2f, 18f,
                                floatArrayOf(0.86f, 0.88f, 0.90f), stationAccent, 16
                            )
                        )
                        continue
                    }

                    // Choose rich varied buildings based on the current district biome!
                    when (district) {
                        0 -> {
                            // Quartier Résidentiel: colorful suburban pitched-roof houses + front gardens + trees
                            if (roll < 0.72f) {
                                val hDist = roadHalfWidth + 10.5f + nextRand() * 6.5f
                                val hp = sPos + sRight * (side * hDist)
                                val wallCol = houseWallColors[((i + sub) + (if (side > 0f) 2 else 0)) % houseWallColors.size]
                                val roofTint = if (nextRand() > 0.5f) floatArrayOf(0.48f, 0.18f, 0.14f) else floatArrayOf(0.20f, 0.22f, 0.26f)
                                list.add(
                                    SceneryProp(
                                        Vec3(hp.x, hp.y - 0.4f, hp.z), yaw, 9.2f + nextRand() * 3.5f, 6.2f + nextRand() * 3.2f, 9.8f + nextRand() * 3.5f,
                                        wallCol, roofTint, 15
                                    )
                                )
                            } else {
                                val tp = sPos + sRight * (side * (roadHalfWidth + 7.5f + nextRand() * 4f))
                                list.add(
                                    SceneryProp(
                                        Vec3(tp.x, tp.y - 0.5f, tp.z), yaw, 4.4f, 9f + nextRand() * 6f, 4.4f,
                                        floatArrayOf(0.10f, 0.36f, 0.16f), floatArrayOf(0.32f, 0.20f, 0.11f), 4
                                    )
                                )
                            }
                        }
                        1 -> {
                            // Centre-ville Néon: tall glass skyscrapers + bustling street market stalls & lit corner shops
                            if (roll < 0.42f) {
                                val dDist = roadHalfWidth + 14.5f + nextRand() * 14f
                                val dp = sPos + sRight * (side * dDist)
                                val h = 24f + nextRand() * 54f
                                val tone = 0.09f + nextRand() * 0.09f
                                val neon = if (side < 0f) floatArrayOf(0f, 0.9f, 1f) else floatArrayOf(1f, 0.18f, 0.54f)
                                list.add(
                                    SceneryProp(
                                        Vec3(dp.x, dp.y - 2f, dp.z), yaw, 10f + nextRand() * 8f, h, 10f + nextRand() * 9f,
                                        floatArrayOf(tone, tone * 1.25f, tone * 1.8f), neon, 0
                                    )
                                )
                            } else if (roll < 0.72f) {
                                val hp = sPos + sRight * (side * (roadHalfWidth + 10.2f + nextRand() * 4.5f))
                                val wallTone = 0.22f + nextRand() * 0.16f
                                val shopGlow = if (nextRand() > 0.5f) floatArrayOf(1.0f, 0.74f, 0.32f) else floatArrayOf(0.18f, 0.86f, 1.0f)
                                list.add(
                                    SceneryProp(
                                        Vec3(hp.x, hp.y - 0.8f, hp.z), yaw, 8.8f + nextRand() * 4f, 8.5f + nextRand() * 8.5f, 8.5f + nextRand() * 4f,
                                        floatArrayOf(wallTone * 1.15f, wallTone * 1.05f, wallTone * 1.18f), shopGlow, 7
                                    )
                                )
                            } else {
                                val mp = sPos + sRight * (side * (roadHalfWidth + 6.8f + nextRand() * 2.5f))
                                val awning = when ((i + if (side > 0f) 1 else 0) % 4) {
                                    0 -> floatArrayOf(0.88f, 0.22f, 0.18f)
                                    1 -> floatArrayOf(0.12f, 0.64f, 0.80f)
                                    2 -> floatArrayOf(0.95f, 0.64f, 0.10f)
                                    else -> floatArrayOf(0.20f, 0.74f, 0.42f)
                                }
                                list.add(
                                    SceneryProp(
                                        Vec3(mp.x, mp.y - 0.4f, mp.z), yaw, 5.4f, 4.6f, 6.2f,
                                        floatArrayOf(0.38f, 0.24f, 0.16f), awning, 6
                                    )
                                )
                            }
                        }
                        2 -> {
                            // Faubourg Commerçant: mix of lit brick shops, colorful houses & trees
                            if (roll < 0.46f) {
                                val hp = sPos + sRight * (side * (roadHalfWidth + 10.5f + nextRand() * 5.5f))
                                val wallCol = houseWallColors[(i + (if (side > 0f) 1 else 3)) % houseWallColors.size]
                                list.add(
                                    SceneryProp(
                                        Vec3(hp.x, hp.y - 0.4f, hp.z), yaw, 9.5f + nextRand() * 3f, 6.8f + nextRand() * 3f, 9.5f + nextRand() * 3f,
                                        wallCol, floatArrayOf(0.24f, 0.20f, 0.18f), 15
                                    )
                                )
                            } else if (roll < 0.82f) {
                                val hp = sPos + sRight * (side * (roadHalfWidth + 11.2f + nextRand() * 5f))
                                val shopGlow = if (side < 0f) floatArrayOf(1.0f, 0.78f, 0.34f) else floatArrayOf(0.25f, 0.88f, 0.96f)
                                list.add(
                                    SceneryProp(
                                        Vec3(hp.x, hp.y - 0.8f, hp.z), yaw, 9.2f, 9.2f + nextRand() * 6f, 9.2f,
                                        floatArrayOf(0.30f, 0.28f, 0.32f), shopGlow, 7
                                    )
                                )
                            } else {
                                val tp = sPos + sRight * (side * (roadHalfWidth + 7.4f + nextRand() * 3f))
                                list.add(
                                    SceneryProp(
                                        Vec3(tp.x, tp.y - 0.5f, tp.z), yaw, 4.6f, 10f + nextRand() * 6f, 4.6f,
                                        floatArrayOf(0.08f, 0.32f, 0.15f), floatArrayOf(0.32f, 0.18f, 0.10f), 4
                                    )
                                )
                            }
                        }
                        3 -> {
                            // Campagne / Champs / Fermes: open green/golden fields, barns, farmhouses & trees
                            if (roll < 0.42f) {
                                val fp = sPos + sRight * (side * (roadHalfWidth + 14.5f + nextRand() * 8f))
                                val fieldCol = if (id == TrackId.SOLAR_DESERT) floatArrayOf(0.62f, 0.48f, 0.24f) else floatArrayOf(0.18f, 0.40f, 0.14f)
                                list.add(
                                    SceneryProp(
                                        Vec3(fp.x, fp.y - 0.4f, fp.z), yaw, 20f, 5.2f, 22f,
                                        fieldCol, floatArrayOf(0.56f, 0.22f, 0.16f), 12
                                    )
                                )
                            } else if (roll < 0.72f) {
                                val tp = sPos + sRight * (side * (roadHalfWidth + 8.5f + nextRand() * 12f))
                                list.add(
                                    SceneryProp(
                                        Vec3(tp.x, tp.y - 0.6f, tp.z), yaw, 4.8f, 11f + nextRand() * 8f, 4.8f,
                                        floatArrayOf(0.08f, 0.30f, 0.14f), floatArrayOf(0.32f, 0.18f, 0.10f), 4
                                    )
                                )
                            } else if (id == TrackId.SOLAR_DESERT) {
                                val sp = sPos + sRight * (side * (roadHalfWidth + 12f + nextRand() * 8f))
                                list.add(
                                    SceneryProp(
                                        Vec3(sp.x, sp.y - 0.5f, sp.z), yaw, 9.5f, 5.5f, 7.5f,
                                        floatArrayOf(0.08f, 0.28f, 0.56f), floatArrayOf(1f, 0.85f, 0.3f), 5
                                    )
                                )
                            } else {
                                val mp = sPos + sRight * (side * (roadHalfWidth + 16f + nextRand() * 12f))
                                val warm = 0.26f + nextRand() * 0.16f
                                list.add(
                                    SceneryProp(
                                        Vec3(mp.x, mp.y - 2f, mp.z), yaw + nextRand() * 0.5f, 12f + nextRand() * 10f, 18f + nextRand() * 32f, 12f + nextRand() * 10f,
                                        floatArrayOf(warm * 1.2f, warm * 0.68f, warm * 0.48f), floatArrayOf(1f, 0.65f, 0.1f), 1
                                    )
                                )
                            }
                        }
                        else -> {
                            // Quartier Docks / Industrie / Skyline Mix
                            if (roll < 0.36f) {
                                val cp = sPos + sRight * (side * (roadHalfWidth + 12.0f + nextRand() * 8f))
                                val cCol = when ((i + sub) % 3) {
                                    0 -> floatArrayOf(0.68f, 0.18f, 0.16f)
                                    1 -> floatArrayOf(0.12f, 0.32f, 0.56f)
                                    else -> floatArrayOf(0.72f, 0.48f, 0.12f)
                                }
                                list.add(
                                    SceneryProp(Vec3(cp.x, cp.y - 0.8f, cp.z), yaw, 6.5f, 8f + nextRand() * 14f, 11f, cCol, floatArrayOf(1f, 0.72f, 0.1f), 3)
                                )
                            } else if (roll < 0.68f) {
                                val dp = sPos + sRight * (side * (roadHalfWidth + 14.5f + nextRand() * 12f))
                                val tone = 0.10f + nextRand() * 0.09f
                                list.add(
                                    SceneryProp(
                                        Vec3(dp.x, dp.y - 2f, dp.z), yaw, 9.5f + nextRand() * 6f, 22f + nextRand() * 42f, 9.5f + nextRand() * 7f,
                                        floatArrayOf(tone, tone * 1.15f, tone * 1.55f), floatArrayOf(0f, 0.88f, 1f), 0
                                    )
                                )
                            } else {
                                val hp = sPos + sRight * (side * (roadHalfWidth + 10.5f + nextRand() * 4.5f))
                                val wallCol = houseWallColors[(i + sub) % houseWallColors.size]
                                list.add(
                                    SceneryProp(
                                        Vec3(hp.x, hp.y - 0.4f, hp.z), yaw, 8.8f, 6.5f + nextRand() * 2.5f, 9.0f,
                                        wallCol, floatArrayOf(0.20f, 0.22f, 0.25f), 15
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        return list
    }
}
