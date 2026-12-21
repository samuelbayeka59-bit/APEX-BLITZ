package com.example.game

import com.example.data.PowerUpType
import com.example.data.TrackId
import kotlin.math.PI
import kotlin.math.abs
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
    val shortcutSide: Int = 0, // -1 left branch junction open, +1 right branch junction open, 0 closed
    val ravineSide: Int = 0,   // -1 left cliff drop-off, +1 right cliff drop-off, 0 safe wall
    val inDoubleRoad: Boolean = false
)

enum class BranchKind {
    SHORTCUT_CHORD,     // Physically splits away from the main road across a corner / alley / plaza
    UNDERGROUND_TUNNEL, // Dives down concrete ramps underneath the main road / city blocks in a lit tunnel
    ELEVATED_BYPASS     // Rises onto an elevated concrete expressway viaduct splitting away & rejoining
}

data class BranchRoute(
    val id: Int,
    val name: String,
    val entryIdx: Int,
    val exitIdx: Int,
    val sideSign: Int, // -1 left departure, +1 right departure
    val kind: BranchKind,
    val roadHalfWidth: Float,
    val samples: List<TrackSample>,
    val totalLength: Float,
    val entryS: Float,
    val exitS: Float,
    val mainSpanDist: Float
)

data class BoostPadDef(
    val s: Float,
    val lane: Float
)

data class PowerUpSpawn(
    val id: Int,
    val s: Float,
    val lane: Float,
    val type: PowerUpType
)

data class BreakablePropDef(
    val id: Int,
    val s: Float,
    val lane: Float,
    val isBarrel: Boolean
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
    // 0=glass skyscraper, 1=stratified canyon/cliff rock, 2=highway gantry arch, 3=shipping container stack,
    // 4=alpine/coastal pine tree, 5=solar panel array, 6=modern street kiosk/bus stop, 7=mid-rise modern office/apartment,
    // 8=curve chevron sign, 9=stadium floodlight mast, 10=modern LED billboard, 11=harbor gantry crane,
    // 12=concrete warehouse depot, 13=lower cross-road under bridge, 14=overhead highway overpass deck,
    // 15=modern hillside glass villa (set far back), 16=modern service station canopy, 17=branch fork/merge portal arch,
    // 18=sleek white wind turbine, 19=coastal lighthouse tower, 20=palm/cypress tree, 21=skywalk pedestrian bridge
    val kind: Int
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
    val branches: List<BranchRoute>
    val minimapPoints: List<Pair<Float, Float>>
    val waterLevelY: Float

    companion object {
        const val DOUBLE_ROAD_MEDIAN_HALF_WIDTH = 0.58f
    }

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
        val ravines = buildRavineZones(trackId, count)
        val doubles = buildDoubleRoadZones(trackId, count)
        val branchSpecs = buildBranchSpecs(trackId, count)
        tunnelZones = tunnels
        bridgeZones = bridges
        ravineZones = ravines
        doubleZones = doubles

        // Compute temporary centerline frame to build real diverging branches cleanly
        val tempForward = Array(count) { i ->
            val prev = rawSamples[(i - 1 + count) % count]
            val next = rawSamples[(i + 1) % count]
            (next - prev).normalized()
        }
        val tempRight = Array(count) { i ->
            tempForward[i].cross(Vec3(0f, 1f, 0f)).normalized()
        }
        val tempS = FloatArray(count)
        var accTmp = 0f
        for (i in 1 until count) {
            accTmp += (rawSamples[i] - rawSamples[i - 1]).length()
            tempS[i] = accTmp
        }
        val closingDist = (rawSamples.first() - rawSamples.last()).length()
        totalLength = accTmp + closingDist

        // Build physically separate branching routes!
        val builtBranches = ArrayList<BranchRoute>()
        val junctionOpenings = ArrayList<SideZone>()
        for ((idx, spec) in branchSpecs.withIndex()) {
            val eIdx = spec.entryIdx.coerceIn(2, count - 16)
            val xIdx = spec.exitIdx.coerceIn(eIdx + 10, count - 2)
            val bHalfW = when (spec.kind) {
                BranchKind.UNDERGROUND_TUNNEL -> 7.6f
                BranchKind.ELEVATED_BYPASS -> 7.2f
                BranchKind.SHORTCUT_CHORD -> 7.8f
            }
            val br = buildBranchRoute(
                id = idx + 1,
                name = spec.name,
                entryIdx = eIdx,
                exitIdx = xIdx,
                sideSign = spec.sideSign,
                kind = spec.kind,
                offsetMeters = spec.offsetMeters,
                verticalDelta = spec.verticalDelta,
                branchHalfWidth = bHalfW,
                rawSamples = rawSamples,
                tempForward = tempForward,
                tempRight = tempRight,
                tempS = tempS
            )
            builtBranches.add(br)
            // Open side barriers ONLY at the fork mouth and merge mouth (NOT glued along the whole road!)
            junctionOpenings.add(SideZone(eIdx, (eIdx + 5).coerceAtMost(xIdx - 1), spec.sideSign))
            junctionOpenings.add(SideZone((xIdx - 5).coerceAtLeast(eIdx + 1), xIdx, spec.sideSign))
        }
        branches = builtBranches
        shortcutZones = junctionOpenings

        fun idxIn(idx: Int, zones: List<StructureZone>): Boolean =
            zones.any { idx in it.startIdx..it.endIdx }

        fun sideIn(idx: Int, zones: List<SideZone>): Int =
            zones.firstOrNull { idx in it.startIdx..it.endIdx }?.sideSign ?: 0

        val built = ArrayList<TrackSample>(count)
        for (i in 0 until count) {
            val prev = rawSamples[(i - 1 + count) % count]
            val curr = rawSamples[i]
            val next = rawSamples[(i + 1) % count]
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
                    s = tempS[i],
                    pos = curr,
                    forward = forward,
                    right = right,
                    up = up,
                    curvature = curvature,
                    bank = bank,
                    inTunnel = idxIn(i, tunnels),
                    onBridge = idxIn(i, bridges),
                    shortcutSide = sideIn(i, junctionOpenings),
                    ravineSide = sideIn(i, ravines),
                    inDoubleRoad = idxIn(i, doubles)
                )
            )
        }
        samples = built

        val minY = samples.minOf { it.pos.y }
        waterLevelY = when (trackId) {
            TrackId.SKY_BRIDGE -> minY - 14f
            TrackId.STORM_COAST -> minY - 11f
            TrackId.MIDNIGHT_DOCKS -> minY - 9f
            else -> minY - 18f
        }

        // Minimap normalized points (0..1)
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

        boostPads = emptyList()

        // Tactical Blur-style pickup pods along the main track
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

        val props = ArrayList<BreakablePropDef>()
        var bId = 1
        for (i in 0 until 48) {
            val baseS = ((i + 0.6f) / 48f) * totalLength
            val side = if (i % 2 == 0) -0.86f else 0.86f
            props.add(BreakablePropDef(bId++, baseS, side, isBarrel = (i % 3 != 0)))
        }
        breakables = props

        scenery = buildScenery(trackId, samples, branches)
    }

    private data class BranchSpec(
        val name: String,
        val entryIdx: Int,
        val exitIdx: Int,
        val sideSign: Int,
        val kind: BranchKind,
        val offsetMeters: Float,
        val verticalDelta: Float
    )

    /** Each track gets 3 TRUE diverging alternate routes (early fork, underground tunnel bypass, & chord/viaduct!). */
    private fun buildBranchSpecs(id: TrackId, count: Int): List<BranchSpec> = when (id) {
        TrackId.NEON_BAY -> listOf(
            BranchSpec("ALLÉE NÉON", (count * 0.04f).toInt(), (count * 0.14f).toInt(), 1, BranchKind.SHORTCUT_CHORD, 46f, 0f),
            BranchSpec("MÉTRO SOUS-SOL", (count * 0.39f).toInt(), (count * 0.54f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 32f, -11.5f),
            BranchSpec("VIADUC EXPRESS", (count * 0.74f).toInt(), (count * 0.86f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 50f, 10.5f)
        )
        TrackId.CANYON_RUN -> listOf(
            BranchSpec("CANAL BAS", (count * 0.04f).toInt(), (count * 0.14f).toInt(), -1, BranchKind.SHORTCUT_CHORD, 52f, -2.5f),
            BranchSpec("TUNNEL ROCHE", (count * 0.45f).toInt(), (count * 0.59f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 38f, -10.5f),
            BranchSpec("CORNICHE HAUTE", (count * 0.70f).toInt(), (count * 0.80f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 44f, 8.5f)
        )
        TrackId.MIDNIGHT_DOCKS -> listOf(
            BranchSpec("QUAI CONTENEURS", (count * 0.04f).toInt(), (count * 0.15f).toInt(), -1, BranchKind.SHORTCUT_CHORD, 48f, 0f),
            BranchSpec("GALERIE PORT", (count * 0.40f).toInt(), (count * 0.55f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 30f, -10.8f),
            BranchSpec("RAMPE GRUES", (count * 0.83f).toInt(), (count * 0.94f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 44f, 10.0f)
        )
        TrackId.REDLINE_GORGE -> listOf(
            BranchSpec("RACCOURCI PINÈDE", (count * 0.04f).toInt(), (count * 0.14f).toInt(), 1, BranchKind.SHORTCUT_CHORD, 54f, 1.5f),
            BranchSpec("GALERIE ALPINE", (count * 0.36f).toInt(), (count * 0.50f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 36f, -11.0f),
            BranchSpec("VIADUC GORGE", (count * 0.67f).toInt(), (count * 0.78f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 48f, 10.5f)
        )
        TrackId.METRO_TUNNEL -> listOf(
            BranchSpec("VOIE MÉTRO B", (count * 0.03f).toInt(), (count * 0.15f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 38f, -11.5f),
            BranchSpec("SORTIE SURFACE", (count * 0.28f).toInt(), (count * 0.41f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 44f, 11.5f),
            BranchSpec("SOUS-VOIE SUD", (count * 0.61f).toInt(), (count * 0.76f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 42f, -12.0f)
        )
        TrackId.SKY_BRIDGE -> listOf(
            BranchSpec("RAMPE BAIE", (count * 0.03f).toInt(), (count * 0.12f).toInt(), 1, BranchKind.SHORTCUT_CHORD, 44f, 0f),
            BranchSpec("TUNNEL IMMERGÉ", (count * 0.48f).toInt(), (count * 0.61f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 34f, -11.5f),
            BranchSpec("PONT SUPÉRIEUR", (count * 0.86f).toInt(), (count * 0.96f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 42f, 10.5f)
        )
        TrackId.SOLAR_DESERT -> listOf(
            BranchSpec("PISTE SOLAIRE", (count * 0.04f).toInt(), (count * 0.15f).toInt(), 1, BranchKind.SHORTCUT_CHORD, 58f, 0f),
            BranchSpec("SOUS-SOL BASE", (count * 0.46f).toInt(), (count * 0.61f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 36f, -10.8f),
            BranchSpec("RAMPE TURBINES", (count * 0.76f).toInt(), (count * 0.88f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 50f, 9.5f)
        )
        TrackId.STORM_COAST -> listOf(
            BranchSpec("DIGUE CÔTIÈRE", (count * 0.04f).toInt(), (count * 0.14f).toInt(), -1, BranchKind.SHORTCUT_CHORD, 48f, -1.5f),
            BranchSpec("TUNNEL FALAISE", (count * 0.35f).toInt(), (count * 0.48f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 34f, -11.0f),
            BranchSpec("PASSERELLE PHARE", (count * 0.68f).toInt(), (count * 0.79f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 46f, 10.2f)
        )
    }

    private fun buildBranchRoute(
        id: Int,
        name: String,
        entryIdx: Int,
        exitIdx: Int,
        sideSign: Int,
        kind: BranchKind,
        offsetMeters: Float,
        verticalDelta: Float,
        branchHalfWidth: Float,
        rawSamples: List<Vec3>,
        tempForward: Array<Vec3>,
        tempRight: Array<Vec3>,
        tempS: FloatArray
    ): BranchRoute {
        val ePos = rawSamples[entryIdx]
        val eFwd = tempForward[entryIdx]
        val eRight = tempRight[entryIdx]
        val xPos = rawSamples[exitIdx]
        val xFwd = tempForward[exitIdx]
        val xRight = tempRight[exitIdx]

        // Pick 3 intermediate points along main span and deflect them PHYSICALLY AWAY by offsetMeters!
        val i2 = entryIdx + ((exitIdx - entryIdx) * 0.25f).toInt()
        val i3 = entryIdx + ((exitIdx - entryIdx) * 0.50f).toInt()
        val i4 = entryIdx + ((exitIdx - entryIdx) * 0.75f).toInt()

        val sideF = sideSign.toFloat()
        val mouthOff = roadHalfWidth + branchHalfWidth * 0.62f

        // Smooth departure & merge points right alongside the open main barrier
        val pStart = ePos + eRight * (sideF * (roadHalfWidth - 1.2f)) - eFwd * 16f
        val pEntry = ePos + eRight * (sideF * mouthOff) + eFwd * 12f
        val p2 = if (kind == BranchKind.UNDERGROUND_TUNNEL) {
            // Dive underground & swing smoothly under city blocks or cross beneath main road!
            rawSamples[i2] + tempRight[i2] * (sideF * offsetMeters * 0.85f) + Vec3(0f, verticalDelta * 0.78f, 0f)
        } else {
            rawSamples[i2] + tempRight[i2] * (sideF * offsetMeters * 0.82f) + Vec3(0f, verticalDelta * 0.72f, 0f)
        }
        val p3 = if (kind == BranchKind.UNDERGROUND_TUNNEL) {
            // Pass underneath the opposite edge / deep subterranean chamber!
            rawSamples[i3] + tempRight[i3] * (sideF * (-offsetMeters * 0.18f)) + Vec3(0f, verticalDelta, 0f)
        } else {
            rawSamples[i3] + tempRight[i3] * (sideF * offsetMeters) + Vec3(0f, verticalDelta, 0f)
        }
        val p4 = if (kind == BranchKind.UNDERGROUND_TUNNEL) {
            rawSamples[i4] + tempRight[i4] * (sideF * offsetMeters * 0.78f) + Vec3(0f, verticalDelta * 0.72f, 0f)
        } else {
            rawSamples[i4] + tempRight[i4] * (sideF * offsetMeters * 0.80f) + Vec3(0f, verticalDelta * 0.70f, 0f)
        }
        val pExit = xPos + xRight * (sideF * mouthOff) - xFwd * 12f
        val pEnd = xPos + xRight * (sideF * (roadHalfWidth - 1.2f)) + xFwd * 16f

        val ctrl = listOf(pStart, pEntry, p2, p3, p4, pExit, pEnd)
        val pts = ArrayList<Vec3>()
        val subDivs = 10
        for (k in 0 until ctrl.size - 1) {
            val c0 = ctrl[(k - 1).coerceAtLeast(0)]
            val c1 = ctrl[k]
            val c2 = ctrl[k + 1]
            val c3 = ctrl[(k + 2).coerceAtMost(ctrl.lastIndex)]
            for (j in 0 until subDivs) {
                val t = j.toFloat() / subDivs
                pts.add(catmullRom(c0, c1, c2, c3, t))
            }
        }
        pts.add(ctrl.last())

        val bSamples = ArrayList<TrackSample>(pts.size)
        var acc = 0f
        for (k in pts.indices) {
            if (k > 0) acc += (pts[k] - pts[k - 1]).length()
            val prev = pts[(k - 1).coerceAtLeast(0)]
            val curr = pts[k]
            val next = pts[(k + 1).coerceAtMost(pts.lastIndex)]
            val fwd = (next - prev).normalized()
            val worldUp = Vec3(0f, 1f, 0f)
            val right = fwd.cross(worldUp).normalized()
            val up = right.cross(fwd).normalized()
            val frac = k.toFloat() / pts.lastIndex.coerceAtLeast(1)
            val inTun = (kind == BranchKind.UNDERGROUND_TUNNEL) && frac in 0.14f..0.86f
            val onBr = (kind == BranchKind.ELEVATED_BYPASS) && frac in 0.14f..0.86f
            bSamples.add(
                TrackSample(
                    s = acc,
                    pos = curr,
                    forward = fwd,
                    right = right,
                    up = up,
                    curvature = 0f,
                    bank = 0f,
                    inTunnel = inTun,
                    onBridge = onBr,
                    shortcutSide = sideSign,
                    ravineSide = 0,
                    inDoubleRoad = false
                )
            )
        }
        val mainSpan = (tempS[exitIdx] - tempS[entryIdx]).coerceAtLeast(1f)
        return BranchRoute(
            id = id,
            name = name,
            entryIdx = entryIdx,
            exitIdx = exitIdx,
            sideSign = sideSign,
            kind = kind,
            roadHalfWidth = branchHalfWidth,
            samples = bSamples,
            totalLength = acc,
            entryS = tempS[entryIdx],
            exitS = tempS[exitIdx],
            mainSpanDist = mainSpan
        )
    }

    private fun buildTunnelZones(id: TrackId, count: Int): List<StructureZone> = when (id) {
        TrackId.NEON_BAY -> listOf(
            StructureZone((count * 0.18f).toInt(), (count * 0.25f).toInt()),
            StructureZone((count * 0.62f).toInt(), (count * 0.72f).toInt())
        )
        TrackId.CANYON_RUN -> listOf(
            StructureZone((count * 0.34f).toInt(), (count * 0.43f).toInt())
        )
        TrackId.MIDNIGHT_DOCKS -> listOf(
            StructureZone((count * 0.58f).toInt(), (count * 0.68f).toInt())
        )
        TrackId.REDLINE_GORGE -> listOf(
            StructureZone((count * 0.24f).toInt(), (count * 0.34f).toInt()),
            StructureZone((count * 0.80f).toInt(), (count * 0.86f).toInt())
        )
        TrackId.METRO_TUNNEL -> listOf(
            StructureZone((count * 0.08f).toInt(), (count * 0.26f).toInt()),
            StructureZone((count * 0.44f).toInt(), (count * 0.58f).toInt()),
            StructureZone((count * 0.78f).toInt(), (count * 0.90f).toInt())
        )
        TrackId.SKY_BRIDGE -> listOf(
            StructureZone((count * 0.51f).toInt(), (count * 0.58f).toInt())
        )
        TrackId.SOLAR_DESERT -> listOf(
            StructureZone((count * 0.66f).toInt(), (count * 0.74f).toInt())
        )
        TrackId.STORM_COAST -> listOf(
            StructureZone((count * 0.52f).toInt(), (count * 0.64f).toInt())
        )
    }

    private fun buildBridgeZones(id: TrackId, count: Int): List<StructureZone> = when (id) {
        TrackId.NEON_BAY -> listOf(
            StructureZone((count * 0.28f).toInt(), (count * 0.38f).toInt()),
            StructureZone((count * 0.88f).toInt(), (count * 0.95f).toInt())
        )
        TrackId.CANYON_RUN -> listOf(StructureZone((count * 0.61f).toInt(), (count * 0.68f).toInt()))
        TrackId.MIDNIGHT_DOCKS -> listOf(
            StructureZone((count * 0.22f).toInt(), (count * 0.36f).toInt()),
            StructureZone((count * 0.72f).toInt(), (count * 0.81f).toInt())
        )
        TrackId.REDLINE_GORGE -> listOf(StructureZone((count * 0.54f).toInt(), (count * 0.65f).toInt()))
        TrackId.METRO_TUNNEL -> listOf(StructureZone((count * 0.42f).toInt(), (count * 0.49f).toInt()))
        TrackId.SKY_BRIDGE -> listOf(
            StructureZone((count * 0.14f).toInt(), (count * 0.46f).toInt()),
            StructureZone((count * 0.63f).toInt(), (count * 0.84f).toInt())
        )
        TrackId.SOLAR_DESERT -> listOf(StructureZone((count * 0.30f).toInt(), (count * 0.42f).toInt()))
        TrackId.STORM_COAST -> listOf(StructureZone((count * 0.16f).toInt(), (count * 0.33f).toInt()))
    }

    /** Double-road split expressways with SOLID center concrete medians! */
    private fun buildDoubleRoadZones(id: TrackId, count: Int): List<StructureZone> = when (id) {
        TrackId.NEON_BAY -> listOf(
            StructureZone((count * 0.15f).toInt(), (count * 0.27f).toInt()),
            StructureZone((count * 0.56f).toInt(), (count * 0.68f).toInt())
        )
        TrackId.MIDNIGHT_DOCKS -> listOf(
            StructureZone((count * 0.17f).toInt(), (count * 0.28f).toInt()),
            StructureZone((count * 0.57f).toInt(), (count * 0.69f).toInt())
        )
        TrackId.SOLAR_DESERT -> listOf(
            StructureZone((count * 0.17f).toInt(), (count * 0.28f).toInt()),
            StructureZone((count * 0.62f).toInt(), (count * 0.74f).toInt())
        )
        else -> listOf(
            StructureZone((count * 0.16f).toInt(), (count * 0.27f).toInt()),
            StructureZone((count * 0.60f).toInt(), (count * 0.70f).toInt())
        )
    }

    /** Mountain & coastal cliffside ravines where losing control plunges off the road! */
    private fun buildRavineZones(id: TrackId, count: Int): List<SideZone> = when (id) {
        TrackId.CANYON_RUN -> listOf(
            SideZone((count * 0.22f).toInt(), (count * 0.32f).toInt(), 1),
            SideZone((count * 0.83f).toInt(), (count * 0.92f).toInt(), -1)
        )
        TrackId.REDLINE_GORGE -> listOf(
            SideZone((count * 0.19f).toInt(), (count * 0.23f).toInt(), 1),
            SideZone((count * 0.87f).toInt(), (count * 0.94f).toInt(), 1)
        )
        TrackId.STORM_COAST -> listOf(
            SideZone((count * 0.49f).toInt(), (count * 0.51f).toInt(), 1),
            SideZone((count * 0.82f).toInt(), (count * 0.91f).toInt(), -1)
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

    fun sampleBranchAtDistance(branch: BranchRoute, distance: Float): TrackSample {
        val d = distance.coerceIn(0f, branch.totalLength)
        val bPts = branch.samples
        var low = 0
        var high = bPts.size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (bPts[mid].s <= d) low = mid + 1 else high = mid - 1
        }
        val idx0 = high.coerceIn(0, bPts.lastIndex)
        val idx1 = (idx0 + 1).coerceAtMost(bPts.lastIndex)
        val a = bPts[idx0]
        val b = bPts[idx1]
        val segLen = (b.s - a.s).coerceAtLeast(1e-4f)
        val t = ((d - a.s) / segLen).coerceIn(0f, 1f)
        val pos = a.pos * (1f - t) + b.pos * t
        val fwd = (a.forward * (1f - t) + b.forward * t).normalized()
        val right = (a.right * (1f - t) + b.right * t).normalized()
        val up = right.cross(fwd).normalized()
        return TrackSample(
            s = d, pos = pos, forward = fwd, right = right, up = up,
            curvature = 0f, bank = 0f,
            inTunnel = if (t < 0.5f) a.inTunnel else b.inTunnel,
            onBridge = if (t < 0.5f) a.onBridge else b.onBridge,
            shortcutSide = branch.sideSign,
            ravineSide = 0,
            inDoubleRoad = false
        )
    }

    fun worldPos(distance: Float, lateralOffset: Float, heightOffset: Float = 0f): Vec3 {
        val sample = sampleAtDistance(distance)
        return sample.pos + sample.right * (lateralOffset * roadHalfWidth) + sample.up * heightOffset
    }

    data class TrackProjection(
        val s: Float,
        val lateralNorm: Float,
        val lateralMeters: Float,
        val sample: TrackSample
    )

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

    fun projectOntoBranch(branch: BranchRoute, worldX: Float, worldZ: Float): TrackProjection {
        val bPts = branch.samples
        var bestIdx = 0
        var bestDistSq = Float.MAX_VALUE
        for (i in bPts.indices) {
            val p = bPts[i].pos
            val dx = worldX - p.x
            val dz = worldZ - p.z
            val d2 = dx * dx + dz * dz
            if (d2 < bestDistSq) {
                bestDistSq = d2
                bestIdx = i
            }
        }
        val a = bPts[bestIdx]
        val next = bPts[(bestIdx + 1).coerceAtMost(bPts.lastIndex)]
        val segLen = (next.s - a.s).coerceAtLeast(0.5f)
        val flatFwd = Vec3(a.forward.x, 0f, a.forward.z).normalized()
        val relX = worldX - a.pos.x
        val relZ = worldZ - a.pos.z
        val along = (relX * flatFwd.x + relZ * flatFwd.z).coerceIn(-segLen, segLen)
        val sDist = (a.s + along).coerceIn(0f, branch.totalLength)
        val interp = sampleBranchAtDistance(branch, sDist)
        val flatRight = Vec3(interp.right.x, 0f, interp.right.z).normalized()
        val latMeters = (worldX - interp.pos.x) * flatRight.x + (worldZ - interp.pos.z) * flatRight.z
        return TrackProjection(
            s = sDist,
            lateralNorm = latMeters / branch.roadHalfWidth,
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

    /** True per-track modern architecture & geography — zero village houses lined up on the road! */
    private fun buildScenery(
        id: TrackId,
        pts: List<TrackSample>,
        branchList: List<BranchRoute>
    ): List<SceneryProp> {
        val list = ArrayList<SceneryProp>()
        var seed = 17 + id.ordinal * 41
        fun nextRand(): Float {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            return (seed % 10000) / 10000f
        }

        // Start/Finish grand gantry & highway overhead sign arches
        for (i in pts.indices step 22) {
            val s = pts[i]
            if (i != 0 && (s.inTunnel || s.onBridge)) continue
            val yaw = atan2(s.forward.x, s.forward.z)
            val accent = when {
                i == 0 -> floatArrayOf(1f, 0.22f, 0.22f)
                id == TrackId.NEON_BAY -> if ((i / 22) % 2 == 0) floatArrayOf(0f, 0.90f, 1f) else floatArrayOf(1f, 0.20f, 0.62f)
                id == TrackId.SOLAR_DESERT -> floatArrayOf(1f, 0.72f, 0.12f)
                id == TrackId.REDLINE_GORGE -> floatArrayOf(1f, 0.26f, 0.36f)
                else -> floatArrayOf(0.18f, 0.84f, 1f)
            }
            list.add(
                SceneryProp(
                    pos = s.pos, yaw = yaw,
                    width = roadHalfWidth * 2.15f,
                    height = if (i == 0) 9.8f else 9.0f,
                    depth = if (i == 0) 2.5f else 1.5f,
                    colorRgb = floatArrayOf(0.14f, 0.16f, 0.20f),
                    accentRgb = accent, kind = 2
                )
            )
            if (!s.inTunnel && !s.onBridge && (i == 0 || i % 44 == 0)) {
                for (side in listOf(-1f, 1f)) {
                    val fPos = s.pos + s.right * (side * (roadHalfWidth + 6.8f))
                    list.add(
                        SceneryProp(
                            Vec3(fPos.x, fPos.y - 0.5f, fPos.z),
                            yaw + (if (side < 0f) 0.4f else -0.4f),
                            5.4f, 18.5f, 1.4f,
                            floatArrayOf(0.24f, 0.27f, 0.32f),
                            floatArrayOf(0.98f, 0.96f, 0.90f),
                            9
                        )
                    )
                }
            }
        }

        // Sharp outer-corner chevron arrows for clear Blur-style sightlines
        for (i in pts.indices step 2) {
            val s = pts[i]
            if (s.inTunnel) continue
            if (abs(s.curvature) > 0.26f) {
                val outerSide = if (s.curvature > 0f) 1f else -1f
                if (s.shortcutSide != 0 && s.shortcutSide == outerSide.toInt()) continue
                val cp = s.pos + s.right * (outerSide * (roadHalfWidth + 1.25f))
                val yaw = atan2(s.forward.x, s.forward.z) + (if (outerSide > 0f) -0.25f else 0.25f)
                val chevronColor = when (id) {
                    TrackId.SOLAR_DESERT, TrackId.CANYON_RUN -> floatArrayOf(1.0f, 0.68f, 0.08f)
                    TrackId.REDLINE_GORGE -> floatArrayOf(1.0f, 0.22f, 0.36f)
                    else -> floatArrayOf(1.0f, 0.86f, 0.12f)
                }
                list.add(
                    SceneryProp(
                        Vec3(cp.x, cp.y + 0.15f, cp.z), yaw, 2.3f, 1.9f, 0.26f,
                        floatArrayOf(0.08f, 0.09f, 0.12f), chevronColor, 8
                    )
                )
            }
        }

        // Glowing fork-entry and merge-exit portals for EVERY REAL BranchRoute!
        for (br in branchList) {
            val bStart = br.samples[1]
            val bEnd = br.samples[(br.samples.size - 2).coerceAtLeast(1)]
            val bAccent = when (br.kind) {
                BranchKind.UNDERGROUND_TUNNEL -> floatArrayOf(0.0f, 0.92f, 1.0f) // bright cyan subterranean portal
                BranchKind.ELEVATED_BYPASS -> floatArrayOf(1.0f, 0.72f, 0.08f)   // golden viaduct ramp
                BranchKind.SHORTCUT_CHORD -> floatArrayOf(0.18f, 1.0f, 0.48f)    // crisp emerald shortcut fork
            }
            val portalH = if (br.kind == BranchKind.UNDERGROUND_TUNNEL) 7.4f else 6.8f
            list.add(
                SceneryProp(
                    pos = bStart.pos, yaw = atan2(bStart.forward.x, bStart.forward.z),
                    width = br.roadHalfWidth * 2.15f, height = portalH, depth = 1.9f,
                    colorRgb = floatArrayOf(0.10f, 0.14f, 0.20f), accentRgb = bAccent, kind = 17
                )
            )
            list.add(
                SceneryProp(
                    pos = bEnd.pos, yaw = atan2(bEnd.forward.x, bEnd.forward.z),
                    width = br.roadHalfWidth * 2.15f, height = portalH, depth = 1.6f,
                    colorRgb = floatArrayOf(0.10f, 0.14f, 0.20f), accentRgb = bAccent, kind = 17
                )
            )
        }

        // Overhead elevated expressway overpasses crossing directly ABOVE city/highway tracks (multi-level depth!)
        val overFracs = when (id) {
            TrackId.NEON_BAY, TrackId.METRO_TUNNEL -> listOf(0.09f, 0.27f, 0.50f, 0.66f, 0.84f)
            TrackId.MIDNIGHT_DOCKS -> listOf(0.12f, 0.44f, 0.64f)
            TrackId.SKY_BRIDGE -> listOf(0.08f, 0.92f)
            else -> listOf(0.20f, 0.56f)
        }
        for (frac in overFracs) {
            val idx = (pts.size * frac).toInt().coerceIn(2, pts.lastIndex - 2)
            val s = pts[idx]
            if (s.inTunnel || s.onBridge || s.shortcutSide != 0) continue
            val crossYaw = atan2(s.right.x, s.right.z)
            list.add(
                SceneryProp(
                    pos = Vec3(s.pos.x, s.pos.y + 11.2f, s.pos.z),
                    yaw = crossYaw,
                    width = 15.0f, height = 11.2f, depth = 148f,
                    colorRgb = floatArrayOf(0.22f, 0.24f, 0.28f),
                    accentRgb = if (id == TrackId.NEON_BAY) floatArrayOf(0.0f, 0.88f, 1.0f) else floatArrayOf(1.0f, 0.82f, 0.34f),
                    kind = 14
                )
            )
        }

        // Lower cross-roads underneath elevated bridge spans
        for (zone in bridgeZones) {
            val midIdx = ((zone.startIdx + zone.endIdx) / 2).coerceIn(0, pts.lastIndex)
            val s = pts[midIdx]
            val lowerPos = Vec3(s.pos.x, (s.pos.y - 13.0f).coerceAtLeast(waterLevelY + 2f), s.pos.z)
            list.add(
                SceneryProp(
                    pos = lowerPos, yaw = atan2(s.right.x, s.right.z),
                    width = 16.5f, height = 0.6f, depth = 170f,
                    colorRgb = floatArrayOf(0.11f, 0.12f, 0.15f),
                    accentRgb = floatArrayOf(0.95f, 0.80f, 0.35f), kind = 13
                )
            )
        }

        // Helper: keep buildings clear of all diverging BranchRoute corridors!
        fun clearOfBranches(p: Vec3, minClear: Float): Boolean {
            for (br in branchList) {
                for (k in 0 until br.samples.size step 3) {
                    val bp = br.samples[k].pos
                    val dx = p.x - bp.x
                    val dz = p.z - bp.z
                    if (dx * dx + dz * dz < minClear * minClear && abs(p.y - bp.y) < 12f) return false
                }
            }
            return true
        }

        // Illuminated city billboards on urban/port tracks only (sparing natural cliffs/deserts)
        if (id == TrackId.NEON_BAY || id == TrackId.MIDNIGHT_DOCKS || id == TrackId.METRO_TUNNEL || id == TrackId.SKY_BRIDGE) {
            for (i in 6 until pts.size step 14) {
                val s = pts[i]
                if (s.inTunnel || s.onBridge || s.shortcutSide != 0) continue
                val side = if ((i / 14) % 2 == 0) -1f else 1f
                val bp = s.pos + s.right * (side * (roadHalfWidth + 10.5f))
                if (!clearOfBranches(bp, 14f)) continue
                val yaw = atan2(s.forward.x, s.forward.z) + (if (side < 0f) 0.32f else -0.32f)
                val accent = when ((i / 14) % 3) {
                    0 -> floatArrayOf(0.0f, 0.88f, 1.0f)
                    1 -> floatArrayOf(1.0f, 0.22f, 0.54f)
                    else -> floatArrayOf(1.0f, 0.78f, 0.16f)
                }
                list.add(
                    SceneryProp(
                        Vec3(bp.x, bp.y - 0.5f, bp.z), yaw, 9.8f, 12.2f, 0.7f,
                        floatArrayOf(0.09f, 0.12f, 0.18f), accent, 10
                    )
                )
            }
        }

        // Iconic Giant Shipping Cranes for MIDNIGHT_DOCKS & STORM_COAST
        if (id == TrackId.MIDNIGHT_DOCKS || id == TrackId.STORM_COAST) {
            val step = if (id == TrackId.MIDNIGHT_DOCKS) 14 else 32
            for (i in 6 until pts.size step step) {
                val s = pts[i]
                if (s.inTunnel) continue
                val side = if ((i / step) % 2 == 0) -1f else 1f
                val cp = s.pos + s.right * (side * (roadHalfWidth + 16.5f))
                if (!clearOfBranches(cp, 18f)) continue
                val craneCol = if (id == TrackId.MIDNIGHT_DOCKS) floatArrayOf(0.84f, 0.36f, 0.12f) else floatArrayOf(0.76f, 0.62f, 0.18f)
                list.add(
                    SceneryProp(
                        Vec3(cp.x, cp.y - 1.0f, cp.z), atan2(s.forward.x, s.forward.z),
                        8.2f, 34f, 18f, craneCol, floatArrayOf(1.0f, 0.90f, 0.65f), 11
                    )
                )
            }
        }

        // DISTINCT PER-TRACK MULTI-DEPTH ENVIRONMENT (Front row + Deep skyline/cliff back row!)
        for (i in pts.indices) {
            val s = pts[i]
            if (s.inTunnel) continue
            val yaw = atan2(s.forward.x, s.forward.z)

            for (side in listOf(-1f, 1f)) {
                if (s.ravineSide != 0 && s.ravineSide == side.toInt()) continue
                val sideOpen = (s.shortcutSide != 0 && s.shortcutSide == side.toInt())

                when (id) {
                    TrackId.NEON_BAY -> {
                        if (s.onBridge) {
                            // Distant dramatic skyline across the bay
                            if (i % 3 == 0) {
                                val dp = s.pos + s.right * (side * (56f + nextRand() * 34f))
                                list.add(SceneryProp(Vec3(dp.x, waterLevelY, dp.z), yaw, 16f + nextRand() * 12f, 52f + nextRand() * 68f, 16f + nextRand() * 12f, floatArrayOf(0.14f, 0.20f, 0.30f), floatArrayOf(0f, 0.88f, 1f), 0))
                            }
                            continue
                        }
                        if (!sideOpen && i % 8 != 3) { // deliberate cross-street gaps!
                            val fDist = roadHalfWidth + 13.5f + nextRand() * 6f
                            val fp = s.pos + s.right * (side * fDist)
                            if (clearOfBranches(fp, 15f)) {
                                if (nextRand() < 0.68f) {
                                    val tone = 0.16f + nextRand() * 0.12f
                                    val glow = if (side < 0f) floatArrayOf(0f, 0.90f, 1f) else floatArrayOf(1f, 0.24f, 0.58f)
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 1f, fp.z), yaw, 11f + nextRand() * 6f, 22f + nextRand() * 36f, 12f + nextRand() * 6f, floatArrayOf(tone, tone * 1.16f, tone * 1.38f), glow, 0))
                                } else {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 10.5f + nextRand() * 4f, 14f + nextRand() * 12f, 11f + nextRand() * 4f, floatArrayOf(0.24f, 0.27f, 0.34f), floatArrayOf(0.95f, 0.86f, 0.58f), 7))
                                }
                            }
                        }
                        // Back-row supertall Tokyo/LA skyscrapers for huge 3D depth!
                        if (i % 2 == 0) {
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 36f + nextRand() * 24f))
                            if (clearOfBranches(bp, 18f)) {
                                val t = 0.12f + nextRand() * 0.10f
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 2f, bp.z), yaw, 15f + nextRand() * 11f, 48f + nextRand() * 62f, 15f + nextRand() * 11f, floatArrayOf(t, t * 1.15f, t * 1.45f), floatArrayOf(0f, 0.92f, 1f), 0))
                            }
                        }
                        // Overhead pedestrian glass skywalks spanning between skyscrapers!
                        if (side > 0f && !sideOpen && i % 19 == 5) {
                            list.add(SceneryProp(Vec3(s.pos.x, s.pos.y + 13.5f, s.pos.z), yaw, roadHalfWidth * 2f + 28f, 3.6f, 5.2f, floatArrayOf(0.24f, 0.34f, 0.44f), floatArrayOf(0f, 0.92f, 1f), 21))
                        }
                    }

                    TrackId.CANYON_RUN -> {
                        // Hollywood Hills / LA River: stratified red-ochre canyon cliffs, palm/cypress trees & modern hillside villas set far back!
                        if (!sideOpen) {
                            val roll = nextRand()
                            val fp = s.pos + s.right * (side * (roadHalfWidth + 10.5f + nextRand() * 8f))
                            if (clearOfBranches(fp, 14f)) {
                                if (roll < 0.48f) {
                                    // Tall layered sandstone rock wall
                                    val rw = 0.42f + nextRand() * 0.16f
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 2f, fp.z), yaw + nextRand() * 0.35f, 14f + nextRand() * 12f, 18f + nextRand() * 28f, 14f + nextRand() * 12f, floatArrayOf(rw * 1.15f, rw * 0.72f, rw * 0.50f), floatArrayOf(0.68f, 0.44f, 0.28f), 1))
                                } else if (roll < 0.80f) {
                                    // Palm / tall Mediterranean cypress tree
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 4.2f, 12f + nextRand() * 7f, 4.2f, floatArrayOf(0.16f, 0.38f, 0.18f), floatArrayOf(0.36f, 0.26f, 0.18f), 20))
                                } else {
                                    // Modern sleek hillside glass villa set back on terrace
                                    val vp = s.pos + s.right * (side * (roadHalfWidth + 18f + nextRand() * 10f))
                                    list.add(SceneryProp(Vec3(vp.x, vp.y + 1.5f, vp.z), yaw, 13f, 8.5f, 10f, floatArrayOf(0.84f, 0.83f, 0.80f), floatArrayOf(0.95f, 0.82f, 0.52f), 15))
                                }
                            }
                        }
                        if (i % 2 == 0) {
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 36f + nextRand() * 22f))
                            if (clearOfBranches(bp, 18f)) {
                                val rw = 0.38f + nextRand() * 0.16f
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 2f, bp.z), yaw + nextRand() * 0.4f, 22f + nextRand() * 16f, 34f + nextRand() * 44f, 20f + nextRand() * 14f, floatArrayOf(rw * 1.12f, rw * 0.68f, rw * 0.48f), floatArrayOf(0.58f, 0.36f, 0.22f), 1))
                            }
                        }
                    }

                    TrackId.MIDNIGHT_DOCKS -> {
                        if (!sideOpen) {
                            val fp = s.pos + s.right * (side * (roadHalfWidth + 11.5f + nextRand() * 6f))
                            if (clearOfBranches(fp, 14f)) {
                                if (nextRand() < 0.62f) {
                                    val cCol = when ((i + (if (side > 0f) 1 else 0)) % 4) {
                                        0 -> floatArrayOf(0.66f, 0.18f, 0.16f)
                                        1 -> floatArrayOf(0.14f, 0.34f, 0.58f)
                                        2 -> floatArrayOf(0.76f, 0.50f, 0.12f)
                                        else -> floatArrayOf(0.24f, 0.32f, 0.36f)
                                    }
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 7.2f, 8.5f + nextRand() * 14f, 13.5f, cCol, floatArrayOf(1f, 0.78f, 0.25f), 3))
                                } else {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 16f, 11f + nextRand() * 6f, 22f, floatArrayOf(0.28f, 0.31f, 0.36f), floatArrayOf(0.95f, 0.62f, 0.18f), 12))
                                }
                            }
                        }
                        if (i % 3 == 0) {
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 34f + nextRand() * 20f))
                            if (clearOfBranches(bp, 18f)) {
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 1f, bp.z), yaw, 18f, 16f + nextRand() * 22f, 26f, floatArrayOf(0.22f, 0.26f, 0.32f), floatArrayOf(0.18f, 0.85f, 1f), 0))
                            }
                        }
                    }

                    TrackId.REDLINE_GORGE -> {
                        if (!sideOpen) {
                            val fp = s.pos + s.right * (side * (roadHalfWidth + 10.5f + nextRand() * 8f))
                            if (clearOfBranches(fp, 14f)) {
                                if (nextRand() < 0.58f) {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.6f, fp.z), yaw, 5.0f, 12f + nextRand() * 10f, 5.0f, floatArrayOf(0.09f, 0.30f, 0.16f), floatArrayOf(0.28f, 0.19f, 0.12f), 4))
                                } else {
                                    val rock = 0.24f + nextRand() * 0.14f
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 2f, fp.z), yaw + nextRand() * 0.5f, 15f + nextRand() * 10f, 22f + nextRand() * 32f, 15f + nextRand() * 10f, floatArrayOf(rock * 0.96f, rock, rock * 1.12f), floatArrayOf(0.45f, 0.48f, 0.54f), 1))
                                }
                            }
                        }
                        if (i % 2 == 0) {
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 34f + nextRand() * 24f))
                            if (clearOfBranches(bp, 18f)) {
                                val rock = 0.22f + nextRand() * 0.14f
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 3f, bp.z), yaw + nextRand() * 0.4f, 26f + nextRand() * 18f, 44f + nextRand() * 58f, 24f + nextRand() * 14f, floatArrayOf(rock * 0.92f, rock * 0.98f, rock * 1.15f), floatArrayOf(0.55f, 0.60f, 0.68f), 1))
                            }
                        }
                    }

                    TrackId.METRO_TUNNEL -> {
                        if (!sideOpen) {
                            val fp = s.pos + s.right * (side * (roadHalfWidth + 13f + nextRand() * 6f))
                            if (clearOfBranches(fp, 15f)) {
                                val tone = 0.20f + nextRand() * 0.12f
                                list.add(SceneryProp(Vec3(fp.x, fp.y - 1f, fp.z), yaw, 13f + nextRand() * 6f, 24f + nextRand() * 32f, 13f + nextRand() * 6f, floatArrayOf(tone, tone * 1.12f, tone * 1.28f), floatArrayOf(0f, 0.92f, 1f), 0))
                            }
                        }
                        if (i % 2 == 0) {
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 35f + nextRand() * 18f))
                            if (clearOfBranches(bp, 18f)) {
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 2f, bp.z), yaw, 16f, 44f + nextRand() * 48f, 16f, floatArrayOf(0.16f, 0.20f, 0.28f), floatArrayOf(0f, 0.88f, 1f), 0))
                            }
                        }
                    }

                    TrackId.SKY_BRIDGE -> {
                        if (s.onBridge) {
                            if (i % 4 == 0) {
                                // Distant modern coastal skyline across the bay
                                val bp = s.pos + s.right * (side * (78f + nextRand() * 52f))
                                list.add(SceneryProp(Vec3(bp.x, waterLevelY, bp.z), yaw, 18f + nextRand() * 14f, 46f + nextRand() * 72f, 18f + nextRand() * 14f, floatArrayOf(0.28f, 0.36f, 0.48f), floatArrayOf(0.95f, 0.88f, 0.68f), 0))
                            }
                        } else if (!sideOpen) {
                            val fp = s.pos + s.right * (side * (roadHalfWidth + 14.5f + nextRand() * 8f))
                            if (clearOfBranches(fp, 15f)) {
                                if (nextRand() < 0.72f) {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 1f, fp.z), yaw, 13f + nextRand() * 6f, 24f + nextRand() * 44f, 13f + nextRand() * 6f, floatArrayOf(0.24f, 0.32f, 0.44f), floatArrayOf(0.98f, 0.90f, 0.68f), 0))
                                } else {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 4.4f, 12f + nextRand() * 6f, 4.4f, floatArrayOf(0.16f, 0.40f, 0.22f), floatArrayOf(0.36f, 0.26f, 0.18f), 20))
                                }
                            }
                        }
                    }

                    TrackId.SOLAR_DESERT -> {
                        if (!sideOpen) {
                            val roll = nextRand()
                            val fp = s.pos + s.right * (side * (roadHalfWidth + 13f + nextRand() * 12f))
                            if (clearOfBranches(fp, 14f)) {
                                when {
                                    roll < 0.48f -> list.add(SceneryProp(Vec3(fp.x, fp.y - 0.4f, fp.z), yaw, 10.5f, 5.5f, 8.2f, floatArrayOf(0.10f, 0.28f, 0.58f), floatArrayOf(0.84f, 0.90f, 0.98f), 5))
                                    roll < 0.74f -> list.add(SceneryProp(Vec3(fp.x, fp.y - 0.4f, fp.z), yaw, 6.0f, 36f + nextRand() * 16f, 6.0f, floatArrayOf(0.90f, 0.92f, 0.95f), floatArrayOf(0.22f, 0.58f, 0.95f), 18))
                                    else -> {
                                        val w = 0.58f + nextRand() * 0.14f
                                        list.add(SceneryProp(Vec3(fp.x, fp.y - 1.5f, fp.z), yaw + nextRand() * 0.4f, 16f + nextRand() * 14f, 18f + nextRand() * 28f, 16f + nextRand() * 12f, floatArrayOf(w * 1.12f, w * 0.80f, w * 0.56f), floatArrayOf(0.76f, 0.54f, 0.34f), 1))
                                    }
                                }
                            }
                        }
                        if (i % 3 == 0) {
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 46f + nextRand() * 28f))
                            if (clearOfBranches(bp, 18f)) {
                                val w = 0.54f + nextRand() * 0.14f
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 2f, bp.z), yaw + nextRand() * 0.3f, 30f + nextRand() * 20f, 28f + nextRand() * 38f, 26f + nextRand() * 18f, floatArrayOf(w * 1.10f, w * 0.78f, w * 0.56f), floatArrayOf(0.72f, 0.50f, 0.32f), 1))
                            }
                        }
                    }

                    TrackId.STORM_COAST -> {
                        if (i == 18 && side > 0f) {
                            // Iconic coastal lighthouse!
                            val lp = s.pos + s.right * (roadHalfWidth + 24f)
                            list.add(SceneryProp(Vec3(lp.x, lp.y - 1f, lp.z), yaw, 7.5f, 34f, 7.5f, floatArrayOf(0.88f, 0.89f, 0.92f), floatArrayOf(0.82f, 0.18f, 0.18f), 19))
                        } else if (!sideOpen) {
                            val fp = s.pos + s.right * (side * (roadHalfWidth + 12f + nextRand() * 9f))
                            if (clearOfBranches(fp, 14f)) {
                                val roll = nextRand()
                                when {
                                    roll < 0.42f -> list.add(SceneryProp(Vec3(fp.x, fp.y - 0.6f, fp.z), yaw, 4.8f, 11f + nextRand() * 8f, 4.8f, floatArrayOf(0.08f, 0.24f, 0.16f), floatArrayOf(0.24f, 0.18f, 0.14f), 4))
                                    roll < 0.76f -> {
                                        val rock = 0.22f + nextRand() * 0.12f
                                        list.add(SceneryProp(Vec3(fp.x, fp.y - 2f, fp.z), yaw + nextRand() * 0.3f, 16f + nextRand() * 10f, 16f + nextRand() * 26f, 14f + nextRand() * 10f, floatArrayOf(rock * 0.92f, rock, rock * 1.18f), floatArrayOf(0.36f, 0.42f, 0.48f), 1))
                                    }
                                    else -> list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 11f, 14f + nextRand() * 10f, 12f, floatArrayOf(0.28f, 0.31f, 0.36f), floatArrayOf(0.85f, 0.80f, 0.62f), 7))
                                }
                            }
                        }
                    }
                }
            }
        }
        return list
    }
}
