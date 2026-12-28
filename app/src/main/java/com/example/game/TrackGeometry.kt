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
    SHORTCUT_CHORD,     // Fast paved inside-corner cut (emerald)
    UNDERGROUND_TUNNEL, // Subterranean lit gallery beneath main road (cyan)
    ELEVATED_BYPASS,    // High viaduct bridge rising above main road (gold)
    CANYON_CUT,         // Dusty off-road / cobble cut with chevron cones (orange)
    JUMP_RAMP,          // Arched high-speed jump crest / launch ramp (sky-blue)
    SPLIT_HIGHWAY       // Parallel expressway bypass lane (plasma magenta)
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
    val minimapBranches: List<List<Pair<Float, Float>>>
    val waterLevelY: Float

    companion object {
        const val DOUBLE_ROAD_MEDIAN_HALF_WIDTH = 0.58f

        /**
         * Exact worst-case horizontal outer radius (in meters) rendered by MeshBuilder.addSculptedMountain
         * including ridge wobble (max 1.24x) and any secondary shoulder ridge offset.
         */
        fun mountainMaxHorizontalRadius(width: Float, depth: Float): Float {
            val baseRx = maxOf(width, depth) * 0.50f
            return baseRx * 1.24f
        }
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
            TrackId.SAKURA_PASS -> 9.7f
            TrackId.EMERALD_JUNGLE -> 10.2f
            TrackId.HIGHWAY_SIERRA -> 10.1f
            TrackId.ALPINE_SNOW -> 10.4f
            TrackId.REDWOOD_FOREST -> 10.3f
            TrackId.CONTAINER_PORT -> 9.8f
            TrackId.SUNSET_SUBURBS -> 9.6f
        }
        val controlPts = rawCtrl.map { Vec3(it.x * xzScale, it.y * 2.4f, it.z * xzScale) }
        val rawSamples = ArrayList<Vec3>()
        val n = controlPts.size
        val subDivs = 36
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

        // Each circuit receives its own driving profile.
        // Lateral waves create additional sweeping bends.
        // Vertical waves create crests, dips and roller-coaster sections.
        val profile = when (trackId) {
            TrackId.NEON_BAY -> floatArrayOf(5.0f, 3.2f, 2.4f, 3.1f)
            TrackId.CANYON_RUN -> floatArrayOf(7.0f, 5.0f, 4.5f, 2.8f)
            TrackId.METRO_TUNNEL -> floatArrayOf(4.2f, 2.8f, 3.8f, 2.2f)
            TrackId.SOLAR_DESERT -> floatArrayOf(6.5f, 4.0f, 3.5f, 2.5f)
            TrackId.MIDNIGHT_DOCKS -> floatArrayOf(5.5f, 3.5f, 3.0f, 2.5f)
            TrackId.SKY_BRIDGE -> floatArrayOf(4.0f, 2.5f, 6.0f, 3.5f)
            TrackId.STORM_COAST -> floatArrayOf(7.0f, 4.5f, 5.0f, 3.0f)
            TrackId.REDLINE_GORGE -> floatArrayOf(8.0f, 5.5f, 5.5f, 3.5f)
            TrackId.SAKURA_PASS -> floatArrayOf(6.0f, 3.8f, 4.0f, 2.5f)
            TrackId.EMERALD_JUNGLE -> floatArrayOf(5.5f, 4.0f, 4.5f, 3.0f)
            TrackId.HIGHWAY_SIERRA -> floatArrayOf(7.0f, 4.0f, 5.0f, 3.0f)
            TrackId.ALPINE_SNOW -> floatArrayOf(6.5f, 4.5f, 5.5f, 3.5f)
            TrackId.REDWOOD_FOREST -> floatArrayOf(5.0f, 3.5f, 3.5f, 2.5f)
            TrackId.CONTAINER_PORT -> floatArrayOf(4.5f, 3.0f, 2.8f, 2.0f)
            TrackId.SUNSET_SUBURBS -> floatArrayOf(4.0f, 2.8f, 2.5f, 2.0f)
        }
        val lateralAmplitude1 = profile[0]
        val lateralAmplitude2 = profile[1]
        val verticalAmplitude1 = profile[2]
        val verticalAmplitude2 = profile[3]
        val sampleCount = rawSamples.size
        val originalSamples = rawSamples.toList()
        for (i in 0 until sampleCount) {
            val previous = originalSamples[(i - 1 + sampleCount) % sampleCount]
            val next = originalSamples[(i + 1) % sampleCount]
            val forward = (next - previous).normalized()
            val right = forward.cross(Vec3(0f, 1f, 0f)).normalized()
            val progress = i.toFloat() / sampleCount.toFloat()
            val angle = (2.0 * PI * progress).toFloat()
            val lateral =
                sin(angle * 2f + 0.35f) * lateralAmplitude1 +
                    sin(angle * 5f + 1.15f) * lateralAmplitude2
            val elevation =
                sin(angle * 2f + 0.65f) * verticalAmplitude1 +
                    sin(angle * 4f + 1.8f) * verticalAmplitude2
            val original = originalSamples[i]
            rawSamples[i] = Vec3(
                original.x + right.x * lateral,
                original.y + elevation,
                original.z + right.z * lateral
            )
        }

        // APEX BLITZ — ADVANCED TRACK FEATURES
        // Add this block AFTER the first track-profile deformation block.
        // Do not remove the existing branches, tunnels or bridges.
        val featureProfile = when (trackId) {
            TrackId.NEON_BAY -> floatArrayOf(12f, -10f, 8f, -7f, 5f, 4f)
            TrackId.CANYON_RUN -> floatArrayOf(-17f, 15f, -12f, 11f, 9f, 7f)
            TrackId.METRO_TUNNEL -> floatArrayOf(10f, -13f, 11f, -9f, 6f, 5f)
            TrackId.SOLAR_DESERT -> floatArrayOf(15f, -12f, 9f, -14f, 8f, 6f)
            TrackId.MIDNIGHT_DOCKS -> floatArrayOf(-13f, 11f, -10f, 8f, 7f, 5f)
            TrackId.SKY_BRIDGE -> floatArrayOf(11f, -9f, 8f, -7f, 13f, 9f)
            TrackId.STORM_COAST -> floatArrayOf(-16f, 13f, -11f, 14f, 10f, 8f)
            TrackId.REDLINE_GORGE -> floatArrayOf(18f, -16f, 14f, -12f, 12f, 9f)
            TrackId.SAKURA_PASS -> floatArrayOf(13f, -11f, 9f, -10f, 8f, 6f)
            TrackId.EMERALD_JUNGLE -> floatArrayOf(-14f, 12f, -10f, 11f, 9f, 7f)
            TrackId.HIGHWAY_SIERRA -> floatArrayOf(16f, -13f, 12f, -10f, 11f, 8f)
            TrackId.ALPINE_SNOW -> floatArrayOf(-15f, 13f, -12f, 10f, 12f, 9f)
            TrackId.REDWOOD_FOREST -> floatArrayOf(12f, -10f, 9f, -8f, 7f, 5f)
            TrackId.CONTAINER_PORT -> floatArrayOf(-11f, 9f, -8f, 7f, 6f, 4f)
            TrackId.SUNSET_SUBURBS -> floatArrayOf(10f, -8f, 7f, -6f, 5f, 4f)
        }
        val featureCount = rawSamples.size
        val featureSource = rawSamples.toList()
        val featureCenters = floatArrayOf(0.16f, 0.37f, 0.59f, 0.81f)
        for (i in 0 until featureCount) {
            val previous = featureSource[(i - 1 + featureCount) % featureCount]
            val next = featureSource[(i + 1) % featureCount]
            val forward = (next - previous).normalized()
            val right = forward.cross(Vec3(0f, 1f, 0f)).normalized()
            val progress = i.toFloat() / featureCount.toFloat()
            var lateralOffset = 0f
            var verticalOffset = 0f
            for (j in 0 until 4) {
                var distance = abs(progress - featureCenters[j])
                distance = minOf(distance, 1f - distance)
                val width = when (j) {
                    0, 2 -> 0.035f
                    else -> 0.025f
                }
                val influence = kotlin.math.exp(
                    -(distance * distance) / (2f * width * width)
                )
                lateralOffset += featureProfile[j] * influence
                verticalOffset += featureProfile[4] * influence *
                    kotlin.math.sin(distance / width * PI.toFloat()).let {
                        kotlin.math.max(0f, it)
                    } * 0.35f
            }
            val original = featureSource[i]
            rawSamples[i] = Vec3(
                original.x + right.x * lateralOffset,
                original.y + verticalOffset,
                original.z + right.z * lateralOffset
            )
        }

        val count = rawSamples.size
        val rawTunnels = buildTunnelZones(trackId, count)
        val bridges = buildBridgeZones(trackId, count)
        val ravines = buildRavineZones(trackId, count)
        val rawDoubles = buildDoubleRoadZones(trackId, count)
        val branchSpecs = buildBranchSpecs(trackId, count)

        // Compute branch junction safety buffers so NO main tunnel wall or median ever closes off a fork mouth or collides with a bridge!
        val branchJunctionBuffers = ArrayList<IntRange>()
        for (spec in branchSpecs) {
            val eIdx = spec.entryIdx.coerceIn(2, count - 16)
            val xIdx = spec.exitIdx.coerceIn(eIdx + 10, count - 2)
            branchJunctionBuffers.add((eIdx - 6).coerceAtLeast(0)..(eIdx + 9).coerceAtMost(count - 1))
            branchJunctionBuffers.add((xIdx - 9).coerceAtLeast(0)..(xIdx + 6).coerceAtMost(count - 1))
        }
        val bridgeRanges = bridges.map { it.startIdx..it.endIdx }
        val tunnelExclusions = branchJunctionBuffers + bridgeRanges

        fun subtractRanges(zones: List<StructureZone>, excluded: List<IntRange>, minLen: Int): List<StructureZone> {
            val blocked = BooleanArray(count)
            for (r in excluded) {
                val lo = r.first.coerceIn(0, count - 1)
                val hi = r.last.coerceIn(0, count - 1)
                for (k in lo..hi) blocked[k] = true
            }
            val result = ArrayList<StructureZone>()
            for (z in zones) {
                val lo = z.startIdx.coerceIn(0, count - 1)
                val hi = z.endIdx.coerceIn(lo, count - 1)
                var runStart = -1
                for (k in lo..hi) {
                    if (!blocked[k]) {
                        if (runStart < 0) runStart = k
                    } else if (runStart >= 0) {
                        if (k - runStart >= minLen) result.add(StructureZone(runStart, k - 1))
                        runStart = -1
                    }
                }
                if (runStart >= 0 && (hi - runStart + 1) >= minLen) {
                    result.add(StructureZone(runStart, hi))
                }
            }
            return result
        }

        val tunnels = subtractRanges(rawTunnels, tunnelExclusions, minLen = 4)
        val doubleExclusions = branchJunctionBuffers + tunnels.map { (it.startIdx - 2).coerceAtLeast(0)..(it.endIdx + 2).coerceAtMost(count - 1) }
        val doubles = subtractRanges(rawDoubles, doubleExclusions, minLen = 4)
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
                BranchKind.CANYON_CUT -> 8.2f
                BranchKind.JUMP_RAMP -> 7.0f
                BranchKind.SPLIT_HIGHWAY -> 8.4f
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
            // Open side barriers generously across the fork mouth and merge mouth so the ramp is 100% visible!
            junctionOpenings.add(SideZone((eIdx - 2).coerceAtLeast(0), (eIdx + 8).coerceAtMost(xIdx - 1), spec.sideSign))
            junctionOpenings.add(SideZone((xIdx - 8).coerceAtLeast(eIdx + 1), (xIdx + 2).coerceAtMost(count - 1), spec.sideSign))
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
            // APEX BLITZ — ADVANCED RACING BANKING SYSTEM
            val bankingMultiplier = when (trackId) {
                TrackId.NEON_BAY -> 1.45f
                TrackId.CANYON_RUN -> 1.85f
                TrackId.METRO_TUNNEL -> 1.35f
                TrackId.SOLAR_DESERT -> 1.65f
                TrackId.MIDNIGHT_DOCKS -> 1.45f
                TrackId.SKY_BRIDGE -> 1.75f
                TrackId.STORM_COAST -> 1.85f
                TrackId.REDLINE_GORGE -> 2.0f
                TrackId.SAKURA_PASS -> 1.65f
                TrackId.EMERALD_JUNGLE -> 1.55f
                TrackId.HIGHWAY_SIERRA -> 1.8f
                TrackId.ALPINE_SNOW -> 1.9f
                TrackId.REDWOOD_FOREST -> 1.5f
                TrackId.CONTAINER_PORT -> 1.3f
                TrackId.SUNSET_SUBURBS -> 1.25f
            }
            val curvatureStrength = abs(curvature)
            val bankResponse = (curvatureStrength / 0.42f).coerceIn(0f, 1f)
            val targetBank = (
                curvature *
                    0.34f *
                    bankingMultiplier *
                    (0.65f + 0.35f * bankResponse)
                ).coerceIn(-0.48f, 0.48f)
            // Taper banking smoothly to 0 across all branch/tunnel junctions so entry & exit ramps meet flush (zero step/gap!)
            var bankScale = 1f
            for (jo in junctionOpenings) {
                val pad = 5
                val d = when {
                    i in jo.startIdx..jo.endIdx -> 0f
                    i in (jo.startIdx - pad) until jo.startIdx -> (jo.startIdx - i).toFloat() / pad
                    i in (jo.endIdx + 1)..(jo.endIdx + pad) -> (i - jo.endIdx).toFloat() / pad
                    else -> 1f
                }
                if (d < bankScale) {
                    bankScale = d * d * (3f - 2f * d) // smoothstep
                }
            }
            val bank = (targetBank * bankScale).coerceIn(-0.34f, 0.34f)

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
        val minBranchY = branches.flatMap { it.samples }.minOfOrNull { it.pos.y } ?: minY
        val lowestDeckY = minOf(minY, minBranchY)
        waterLevelY = when (trackId) {
            TrackId.SKY_BRIDGE -> lowestDeckY - 12f
            TrackId.STORM_COAST -> lowestDeckY - 11f
            TrackId.MIDNIGHT_DOCKS -> lowestDeckY - 11f
            TrackId.EMERALD_JUNGLE -> lowestDeckY - 12f
            else -> lowestDeckY - 18f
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
        minimapBranches = branches.map { br ->
            br.samples.filterIndexed { idx, _ -> idx % 2 == 0 || idx == br.samples.lastIndex }.map {
                Pair((it.pos.x - minX + offX) / span, (it.pos.z - minZ + offZ) / span)
            }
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

    /** Each track gets 5 DISTINCT diverging shortcut types (tunnels, viaducts, off-road cuts, jump ramps, split highways & chords!). */
    private fun buildBranchSpecs(id: TrackId, count: Int): List<BranchSpec> = when (id) {
        TrackId.NEON_BAY -> listOf(
            BranchSpec("ALLÉE CÔTIÈRE", (count * 0.08f).toInt(), (count * 0.17f).toInt(), 1, BranchKind.SHORTCUT_CHORD, 46f, 0f),
            BranchSpec("VIADUC PLAZA", (count * 0.22f).toInt(), (count * 0.32f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 44f, 11.5f),
            BranchSpec("TUNNEL SOUS-SOL", (count * 0.39f).toInt(), (count * 0.52f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 34f, -10.5f),
            BranchSpec("RAMPE MARINA", (count * 0.59f).toInt(), (count * 0.70f).toInt(), 1, BranchKind.JUMP_RAMP, 48f, 13.5f),
            BranchSpec("VOIE EXPRESS", (count * 0.77f).toInt(), (count * 0.88f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 52f, 2.5f)
        )
        TrackId.CANYON_RUN -> listOf(
            BranchSpec("PISTE ROUGE", (count * 0.08f).toInt(), (count * 0.17f).toInt(), -1, BranchKind.CANYON_CUT, 50f, -2.0f),
            BranchSpec("RAVIN ROUGE", (count * 0.23f).toInt(), (count * 0.33f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 44f, 10.5f),
            BranchSpec("TUNNEL GRÈS", (count * 0.41f).toInt(), (count * 0.54f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 38f, -10.0f),
            BranchSpec("RAMPE FALAISE", (count * 0.61f).toInt(), (count * 0.72f).toInt(), -1, BranchKind.JUMP_RAMP, 46f, 14.0f),
            BranchSpec("CANYON EXPRESS", (count * 0.79f).toInt(), (count * 0.90f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 54f, 1.5f)
        )
        TrackId.MIDNIGHT_DOCKS -> listOf(
            BranchSpec("QUAI EST", (count * 0.08f).toInt(), (count * 0.17f).toInt(), -1, BranchKind.SHORTCUT_CHORD, 48f, 0f),
            BranchSpec("ARCHE NORD", (count * 0.23f).toInt(), (count * 0.33f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 44f, 12.0f),
            BranchSpec("GALERIE PORT", (count * 0.41f).toInt(), (count * 0.54f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 34f, -10.2f),
            BranchSpec("DÉTOUR GRAVIER", (count * 0.60f).toInt(), (count * 0.71f).toInt(), -1, BranchKind.CANYON_CUT, 50f, -1.5f),
            BranchSpec("RAMPE CRÉPUSCULE", (count * 0.79f).toInt(), (count * 0.90f).toInt(), -1, BranchKind.JUMP_RAMP, 46f, 13.0f)
        )
        TrackId.REDLINE_GORGE -> listOf(
            BranchSpec("PISTE SAPINS", (count * 0.08f).toInt(), (count * 0.17f).toInt(), 1, BranchKind.CANYON_CUT, 52f, 1.5f),
            BranchSpec("CRÊTE GLACÉE", (count * 0.23f).toInt(), (count * 0.33f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 46f, 11.5f),
            BranchSpec("GALERIE ALPINE", (count * 0.40f).toInt(), (count * 0.53f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 36f, -10.5f),
            BranchSpec("SAUT GLACIER", (count * 0.60f).toInt(), (count * 0.70f).toInt(), 1, BranchKind.JUMP_RAMP, 50f, 14.5f),
            BranchSpec("COL DOUBLE", (count * 0.77f).toInt(), (count * 0.88f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 48f, 3.0f)
        )
        TrackId.METRO_TUNNEL -> listOf(
            BranchSpec("VOIE MÉTRO B", (count * 0.08f).toInt(), (count * 0.18f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 38f, -10.5f),
            BranchSpec("SORTIE SURFACE", (count * 0.24f).toInt(), (count * 0.35f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 44f, 12.0f),
            BranchSpec("CORRIDOR CENTRAL", (count * 0.43f).toInt(), (count * 0.55f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 46f, -1.0f),
            BranchSpec("COUPE GRAVIER", (count * 0.62f).toInt(), (count * 0.73f).toInt(), 1, BranchKind.CANYON_CUT, 44f, -2.5f),
            BranchSpec("RAMPE GARE", (count * 0.80f).toInt(), (count * 0.90f).toInt(), -1, BranchKind.JUMP_RAMP, 44f, 13.0f)
        )
        TrackId.SKY_BRIDGE -> listOf(
            BranchSpec("RAMPE BAIE", (count * 0.08f).toInt(), (count * 0.17f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 46f, 1.5f),
            BranchSpec("PONT HAUT", (count * 0.23f).toInt(), (count * 0.34f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 48f, 13.2f),
            BranchSpec("TUNNEL IMMERGÉ", (count * 0.41f).toInt(), (count * 0.54f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 34f, -10.5f),
            BranchSpec("SAUT OCÉAN", (count * 0.62f).toInt(), (count * 0.73f).toInt(), 1, BranchKind.JUMP_RAMP, 50f, 14.5f),
            BranchSpec("COUPE PORT", (count * 0.80f).toInt(), (count * 0.91f).toInt(), 1, BranchKind.SHORTCUT_CHORD, 44f, 0.5f)
        )
        TrackId.SOLAR_DESERT -> listOf(
            BranchSpec("DUNES OFF-ROAD", (count * 0.08f).toInt(), (count * 0.17f).toInt(), 1, BranchKind.CANYON_CUT, 56f, 0f),
            BranchSpec("VIADUC MESA", (count * 0.24f).toInt(), (count * 0.34f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 46f, 11.8f),
            BranchSpec("SOUS-SOL BASE", (count * 0.42f).toInt(), (count * 0.55f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 36f, -10.2f),
            BranchSpec("LIGNE MIRAGE", (count * 0.62f).toInt(), (count * 0.73f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 54f, 1.0f),
            BranchSpec("SAUT SOLEIL", (count * 0.80f).toInt(), (count * 0.90f).toInt(), 1, BranchKind.JUMP_RAMP, 50f, 13.5f)
        )
        TrackId.STORM_COAST -> listOf(
            BranchSpec("DIGUE CÔTIÈRE", (count * 0.08f).toInt(), (count * 0.17f).toInt(), -1, BranchKind.CANYON_CUT, 48f, -1.5f),
            BranchSpec("CRÊTE TEMPÊTE", (count * 0.23f).toInt(), (count * 0.33f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 46f, 12.0f),
            BranchSpec("TUNNEL FALAISE", (count * 0.41f).toInt(), (count * 0.53f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 34f, -10.2f),
            BranchSpec("CORNICHE MARINE", (count * 0.60f).toInt(), (count * 0.70f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 50f, 0.5f),
            BranchSpec("SAUT PHARE", (count * 0.78f).toInt(), (count * 0.89f).toInt(), 1, BranchKind.JUMP_RAMP, 46f, 13.8f)
        )
        TrackId.SAKURA_PASS -> listOf(
            BranchSpec("ALLÉE CERISIERS", (count * 0.08f).toInt(), (count * 0.17f).toInt(), 1, BranchKind.SHORTCUT_CHORD, 48f, 0.5f),
            BranchSpec("BELVÉDÈRE TORII", (count * 0.23f).toInt(), (count * 0.33f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 44f, 11.6f),
            BranchSpec("SANCTUAIRE SOUS-SOL", (count * 0.41f).toInt(), (count * 0.53f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 36f, -10.4f),
            BranchSpec("CHEMIN BAMBOUS", (count * 0.60f).toInt(), (count * 0.71f).toInt(), -1, BranchKind.CANYON_CUT, 50f, 0.2f),
            BranchSpec("SAUT FUJI", (count * 0.78f).toInt(), (count * 0.89f).toInt(), 1, BranchKind.JUMP_RAMP, 46f, 13.2f)
        )
        TrackId.EMERALD_JUNGLE -> listOf(
            BranchSpec("SENTIER BAMBOU", (count * 0.08f).toInt(), (count * 0.17f).toInt(), -1, BranchKind.CANYON_CUT, 50f, -1.2f),
            BranchSpec("ARCHE MOUSSEUSE", (count * 0.23f).toInt(), (count * 0.33f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 48f, 12.2f),
            BranchSpec("GROTTE CASCADE", (count * 0.41f).toInt(), (count * 0.53f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 38f, -10.6f),
            BranchSpec("AUTOROUTE TEMPLE", (count * 0.60f).toInt(), (count * 0.71f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 52f, 1.0f),
            BranchSpec("SAUT CANOPÉE", (count * 0.78f).toInt(), (count * 0.89f).toInt(), 1, BranchKind.JUMP_RAMP, 48f, 14.0f)
        )
        TrackId.HIGHWAY_SIERRA -> listOf(
            BranchSpec("CORNICHE SIERRA", (count * 0.08f).toInt(), (count * 0.17f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 50f, 1.8f),
            BranchSpec("VIADUC ROCHEUX", (count * 0.24f).toInt(), (count * 0.34f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 46f, 12.4f),
            BranchSpec("TUNNEL SIERRA", (count * 0.42f).toInt(), (count * 0.55f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 42f, -10.8f),
            BranchSpec("PISTE ROUGE", (count * 0.62f).toInt(), (count * 0.73f).toInt(), 1, BranchKind.CANYON_CUT, 54f, -1.0f),
            BranchSpec("SAUT CRÊTE", (count * 0.80f).toInt(), (count * 0.90f).toInt(), 1, BranchKind.JUMP_RAMP, 48f, 13.8f)
        )
        TrackId.ALPINE_SNOW -> listOf(
            BranchSpec("ALLÉE SAPINS", (count * 0.08f).toInt(), (count * 0.17f).toInt(), -1, BranchKind.SHORTCUT_CHORD, 48f, 0.8f),
            BranchSpec("VIADUC NEIGES", (count * 0.23f).toInt(), (count * 0.33f).toInt(), 1, BranchKind.ELEVATED_BYPASS, 48f, 12.5f),
            BranchSpec("GALERIE SOMMET", (count * 0.41f).toInt(), (count * 0.54f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 42f, -10.8f),
            BranchSpec("PISTE GLACIER", (count * 0.61f).toInt(), (count * 0.72f).toInt(), -1, BranchKind.CANYON_CUT, 52f, -1.2f),
            BranchSpec("SAUT ALPESTRE", (count * 0.79f).toInt(), (count * 0.89f).toInt(), 1, BranchKind.JUMP_RAMP, 46f, 14.2f)
        )
        TrackId.REDWOOD_FOREST -> listOf(
            BranchSpec("SENTIER BOISÉ", (count * 0.08f).toInt(), (count * 0.17f).toInt(), 1, BranchKind.CANYON_CUT, 52f, -0.8f),
            BranchSpec("PONT CANOPÉE", (count * 0.23f).toInt(), (count * 0.33f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 46f, 11.8f),
            BranchSpec("TUNNEL SÉQUOIA", (count * 0.41f).toInt(), (count * 0.54f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 42f, -10.6f),
            BranchSpec("ALLÉE RANGER", (count * 0.61f).toInt(), (count * 0.72f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 50f, 1.2f),
            BranchSpec("SAUT CLAIRIÈRE", (count * 0.79f).toInt(), (count * 0.89f).toInt(), 1, BranchKind.JUMP_RAMP, 48f, 13.6f)
        )
        TrackId.CONTAINER_PORT -> listOf(
            BranchSpec("COULOIR QUAI", (count * 0.08f).toInt(), (count * 0.17f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 46f, 0.5f),
            BranchSpec("PASSERELLE PORT", (count * 0.23f).toInt(), (count * 0.34f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 46f, 12.0f),
            BranchSpec("SOUS-SOL DÉPÔT", (count * 0.41f).toInt(), (count * 0.54f).toInt(), 1, BranchKind.UNDERGROUND_TUNNEL, 40f, -10.8f),
            BranchSpec("COUR CONTENEURS", (count * 0.61f).toInt(), (count * 0.72f).toInt(), -1, BranchKind.SHORTCUT_CHORD, 48f, 0.2f),
            BranchSpec("RAMPE GRUE", (count * 0.79f).toInt(), (count * 0.89f).toInt(), 1, BranchKind.JUMP_RAMP, 46f, 13.4f)
        )
        TrackId.SUNSET_SUBURBS -> listOf(
            BranchSpec("RUE VILLAS", (count * 0.08f).toInt(), (count * 0.17f).toInt(), 1, BranchKind.SHORTCUT_CHORD, 46f, 0.2f),
            BranchSpec("VIADUC MÉTRO", (count * 0.23f).toInt(), (count * 0.34f).toInt(), -1, BranchKind.ELEVATED_BYPASS, 44f, 11.5f),
            BranchSpec("PASSAGE SOUS-SOL", (count * 0.41f).toInt(), (count * 0.54f).toInt(), -1, BranchKind.UNDERGROUND_TUNNEL, 42f, -10.6f),
            BranchSpec("BOULEVARD PARC", (count * 0.61f).toInt(), (count * 0.72f).toInt(), 1, BranchKind.SPLIT_HIGHWAY, 48f, 1.0f),
            BranchSpec("RAMPE BELVÉDÈRE", (count * 0.79f).toInt(), (count * 0.89f).toInt(), 1, BranchKind.JUMP_RAMP, 46f, 13.2f)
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

        // Smooth departure & merge points aligned FLUSH with the opened main-road barrier mouth so drivers clearly see the ramp ahead!
        val pStart = ePos + eRight * (sideF * (roadHalfWidth - 1.0f))
        val pEntry = ePos + eRight * (sideF * mouthOff) + eFwd * 24f + Vec3(0f, verticalDelta * 0.06f, 0f)
        val p2 = if (kind == BranchKind.UNDERGROUND_TUNNEL) {
            rawSamples[i2] + tempRight[i2] * (sideF * offsetMeters * 0.88f) + Vec3(0f, verticalDelta * 0.58f, 0f)
        } else {
            rawSamples[i2] + tempRight[i2] * (sideF * offsetMeters * 0.84f) + Vec3(0f, verticalDelta * 0.56f, 0f)
        }
        val p3 = if (kind == BranchKind.UNDERGROUND_TUNNEL) {
            // Keep underground tunnel offset cleanly outside main road apron (zero floating overlap!)
            rawSamples[i3] + tempRight[i3] * (sideF * offsetMeters * 0.65f) + Vec3(0f, verticalDelta, 0f)
        } else {
            rawSamples[i3] + tempRight[i3] * (sideF * offsetMeters) + Vec3(0f, verticalDelta, 0f)
        }
        val p4 = if (kind == BranchKind.UNDERGROUND_TUNNEL) {
            rawSamples[i4] + tempRight[i4] * (sideF * offsetMeters * 0.82f) + Vec3(0f, verticalDelta * 0.58f, 0f)
        } else {
            rawSamples[i4] + tempRight[i4] * (sideF * offsetMeters * 0.82f) + Vec3(0f, verticalDelta * 0.56f, 0f)
        }
        val pExit = xPos + xRight * (sideF * mouthOff) - xFwd * 24f + Vec3(0f, verticalDelta * 0.06f, 0f)
        val pEnd = xPos + xRight * (sideF * (roadHalfWidth - 1.0f))

        val ctrl = listOf(pStart, pEntry, p2, p3, p4, pExit, pEnd)
        val tangents = Array(ctrl.size) { k ->
            when (k) {
                0 -> eFwd
                ctrl.lastIndex -> xFwd
                else -> {
                    val dPrev = (ctrl[k] - ctrl[k - 1]).normalized()
                    val dNext = (ctrl[k + 1] - ctrl[k]).normalized()
                    val blended = dPrev + dNext
                    if (blended.length() > 1e-4f) blended.normalized() else dNext
                }
            }
        }
        val pts = ArrayList<Vec3>()
        val subDivs = 10
        for (k in 0 until ctrl.size - 1) {
            val c1 = ctrl[k]
            val c2 = ctrl[k + 1]
            val segLen = (c2 - c1).length()
            val m1 = tangents[k] * segLen
            val m2 = tangents[k + 1] * segLen
            for (j in 0 until subDivs) {
                val t = j.toFloat() / subDivs
                val t2 = t * t
                val t3 = t2 * t
                val h00 = 2f * t3 - 3f * t2 + 1f
                val h10 = t3 - 2f * t2 + t
                val h01 = -2f * t3 + 3f * t2
                val h11 = t3 - t2
                pts.add(c1 * h00 + m1 * h10 + c2 * h01 + m2 * h11)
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
            val onBr = (kind == BranchKind.ELEVATED_BYPASS || kind == BranchKind.JUMP_RAMP) && frac in 0.14f..0.86f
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
        TrackId.SAKURA_PASS -> listOf(
            StructureZone((count * 0.44f).toInt(), (count * 0.52f).toInt())
        )
        TrackId.EMERALD_JUNGLE -> listOf(
            StructureZone((count * 0.36f).toInt(), (count * 0.45f).toInt())
        )
        TrackId.HIGHWAY_SIERRA -> listOf(
            StructureZone((count * 0.32f).toInt(), (count * 0.40f).toInt())
        )
        TrackId.ALPINE_SNOW -> listOf(
            StructureZone((count * 0.26f).toInt(), (count * 0.35f).toInt()),
            StructureZone((count * 0.76f).toInt(), (count * 0.84f).toInt())
        )
        TrackId.REDWOOD_FOREST -> listOf(
            StructureZone((count * 0.48f).toInt(), (count * 0.56f).toInt())
        )
        TrackId.CONTAINER_PORT -> listOf(
            StructureZone((count * 0.34f).toInt(), (count * 0.42f).toInt())
        )
        TrackId.SUNSET_SUBURBS -> listOf(
            StructureZone((count * 0.28f).toInt(), (count * 0.35f).toInt())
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
        TrackId.SAKURA_PASS -> listOf(StructureZone((count * 0.62f).toInt(), (count * 0.73f).toInt()))
        TrackId.EMERALD_JUNGLE -> listOf(
            StructureZone((count * 0.18f).toInt(), (count * 0.30f).toInt()),
            StructureZone((count * 0.70f).toInt(), (count * 0.82f).toInt())
        )
        TrackId.HIGHWAY_SIERRA -> listOf(
            StructureZone((count * 0.54f).toInt(), (count * 0.64f).toInt())
        )
        TrackId.ALPINE_SNOW -> listOf(
            StructureZone((count * 0.52f).toInt(), (count * 0.62f).toInt())
        )
        TrackId.REDWOOD_FOREST -> listOf(
            StructureZone((count * 0.20f).toInt(), (count * 0.29f).toInt())
        )
        TrackId.CONTAINER_PORT -> listOf(
            StructureZone((count * 0.66f).toInt(), (count * 0.76f).toInt())
        )
        TrackId.SUNSET_SUBURBS -> listOf(
            StructureZone((count * 0.50f).toInt(), (count * 0.59f).toInt())
        )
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
        val searchHalf = 42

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
        // Only fall back to a global search if genuinely very far off the road (>125m) to avoid teleporting at close crossings
        if (bestDistSq > 15625f) {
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
        // 1. Coastal Harbor L-Sweep (ultra-wide eastern bay arc + fast western boulevard)
        TrackId.NEON_BAY -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(0f, 4f, 190f),
            Vec3(10f, 11f, 340f),
            Vec3(135f, 16f, 375f),
            Vec3(270f, 10f, 340f),
            Vec3(350f, 2f, 240f),
            Vec3(305f, -3f, 130f),
            Vec3(165f, 3f, 80f),
            Vec3(110f, 6f, -95f),
            Vec3(18f, 2f, -155f)
        )
        // 2. Red-Rock Canyon Z-Switchback (sharp canyon zig-zag cutting west then deep north!)
        TrackId.CANYON_RUN -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(15f, 10f, 150f),
            Vec3(-115f, 22f, 215f),
            Vec3(-220f, 32f, 325f),
            Vec3(-95f, 36f, 425f),
            Vec3(65f, 20f, 375f),
            Vec3(155f, 8f, 250f),
            Vec3(195f, -4f, 95f),
            Vec3(120f, 4f, -105f),
            Vec3(-15f, 6f, -145f)
        )
        // 3. Urban Port Grid (crisp city blocks & long straight waterfront return!)
        TrackId.MIDNIGHT_DOCKS -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(0f, 4f, 220f),
            Vec3(18f, 14f, 390f),
            Vec3(205f, 18f, 405f),
            Vec3(375f, 12f, 385f),
            Vec3(390f, 2f, 185f),
            Vec3(365f, -4f, -10f),
            Vec3(210f, 4f, -15f),
            Vec3(180f, 10f, -175f),
            Vec3(15f, 3f, -165f)
        )
        // 4. Alpine Ridge Boot (long climb north, high west shelf, dramatic hairpin return!)
        TrackId.REDLINE_GORGE -> listOf(
            Vec3(0f, 8f, 0f),
            Vec3(-20f, 20f, 195f),
            Vec3(-115f, 34f, 345f),
            Vec3(-265f, 42f, 310f),
            Vec3(-315f, 28f, 145f),
            Vec3(-210f, 12f, 30f),
            Vec3(-135f, -2f, -120f),
            Vec3(-15f, 6f, -225f),
            Vec3(110f, 14f, -165f),
            Vec3(65f, 12f, -65f)
        )
        // 5. Twin-Lobe Subterranean Metro (distinct double-lobe hourglass loop!)
        TrackId.METRO_TUNNEL -> listOf(
            Vec3(0f, 2f, 0f),
            Vec3(30f, -8f, 140f),
            Vec3(145f, -14f, 235f),
            Vec3(115f, -4f, 390f),
            Vec3(-35f, 10f, 420f),
            Vec3(-125f, 14f, 275f),
            Vec3(-40f, 2f, 140f),
            Vec3(-155f, -10f, 15f),
            Vec3(-125f, -6f, -165f),
            Vec3(-10f, 2f, -145f)
        )
        // 6. Gigantic Ocean Suspension Triangle-Speedway (massive flat-out straights!)
        TrackId.SKY_BRIDGE -> listOf(
            Vec3(0f, 8f, 0f),
            Vec3(0f, 24f, 280f),
            Vec3(25f, 34f, 520f),
            Vec3(215f, 24f, 490f),
            Vec3(395f, 10f, 330f),
            Vec3(455f, 4f, 130f),
            Vec3(375f, 16f, -95f),
            Vec3(205f, 26f, -220f),
            Vec3(45f, 16f, -195f),
            Vec3(5f, 10f, -105f)
        )
        // 7. Blazing Desert Tri-Oval Speedway (wide sweeping banked triangle!)
        TrackId.SOLAR_DESERT -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(-15f, 8f, 245f),
            Vec3(15f, 18f, 470f),
            Vec3(195f, 26f, 440f),
            Vec3(375f, 16f, 265f),
            Vec3(435f, 4f, 65f),
            Vec3(330f, -4f, -110f),
            Vec3(165f, 6f, -155f),
            Vec3(45f, 10f, -135f),
            Vec3(-5f, 2f, -75f)
        )
        // 8. Stormy Coastal Cliff S-Serpentine (alternating dramatic sweeping bays!)
        TrackId.STORM_COAST -> listOf(
            Vec3(0f, 6f, 0f),
            Vec3(75f, 18f, 155f),
            Vec3(190f, 28f, 250f),
            Vec3(105f, 20f, 395f),
            Vec3(-45f, 8f, 415f),
            Vec3(-155f, -2f, 265f),
            Vec3(-90f, 6f, 105f),
            Vec3(-215f, 16f, -45f),
            Vec3(-115f, 18f, -185f),
            Vec3(-15f, 10f, -125f)
        )
        // 9. Japanese Sakura Mountain Touge Snake (real serpentine hairpin climb!)
        TrackId.SAKURA_PASS -> listOf(
            Vec3(0f, 4f, 0f),
            Vec3(18f, 16f, 145f),
            Vec3(145f, 26f, 195f),
            Vec3(55f, 36f, 315f),
            Vec3(195f, 42f, 385f),
            Vec3(305f, 30f, 265f),
            Vec3(225f, 16f, 125f),
            Vec3(330f, 4f, -15f),
            Vec3(210f, -4f, -150f),
            Vec3(45f, 6f, -145f)
        )
        // 10. Emerald Jungle Hook & Basin (deep eastern loop curling back through rainforest gorge!)
        TrackId.EMERALD_JUNGLE -> listOf(
            Vec3(0f, 6f, 0f),
            Vec3(-35f, 18f, 195f),
            Vec3(10f, 32f, 360f),
            Vec3(165f, 28f, 430f),
            Vec3(345f, 14f, 375f),
            Vec3(425f, 2f, 215f),
            Vec3(335f, -4f, 65f),
            Vec3(215f, 10f, -55f),
            Vec3(135f, 20f, -205f),
            Vec3(12f, 10f, -160f)
        )
        // 11. Highway Sierra Grand Wing (extended west-to-east mountain crossing!)
        TrackId.HIGHWAY_SIERRA -> listOf(
            Vec3(0f, 4f, 0f),
            Vec3(5f, 12f, 165f),
            Vec3(-95f, 24f, 295f),
            Vec3(-245f, 32f, 250f),
            Vec3(-310f, 22f, 95f),
            Vec3(-225f, 8f, -55f),
            Vec3(-305f, 16f, -210f),
            Vec3(-165f, 24f, -290f),
            Vec3(-15f, 14f, -220f),
            Vec3(22f, 6f, -105f)
        )
        // 12. Alpine Snow Wide Crescent (sweeping western snow ridge dome!)
        TrackId.ALPINE_SNOW -> listOf(
            Vec3(0f, 12f, 0f),
            Vec3(22f, 24f, 180f),
            Vec3(-30f, 38f, 355f),
            Vec3(-195f, 44f, 415f),
            Vec3(-355f, 32f, 315f),
            Vec3(-375f, 16f, 145f),
            Vec3(-280f, 4f, 25f),
            Vec3(-175f, 16f, -110f),
            Vec3(-65f, 24f, -175f),
            Vec3(-5f, 16f, -100f)
        )
        // 13. Redwood Forest Double-Apex Horseshoe (curved timber sweep!)
        TrackId.REDWOOD_FOREST -> listOf(
            Vec3(0f, 2f, 0f),
            Vec3(45f, 10f, 185f),
            Vec3(185f, 20f, 240f),
            Vec3(345f, 14f, 290f),
            Vec3(405f, 2f, 155f),
            Vec3(325f, -4f, -10f),
            Vec3(185f, 8f, -40f),
            Vec3(135f, 16f, -185f),
            Vec3(15f, 10f, -205f),
            Vec3(-30f, 4f, -105f)
        )
        // 14. Container Port Industrial Hammer (long dock straight + tight quay hairpin!)
        TrackId.CONTAINER_PORT -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(0f, 0f, 270f),
            Vec3(12f, 4f, 470f),
            Vec3(175f, 12f, 470f),
            Vec3(260f, 6f, 340f),
            Vec3(210f, 0f, 195f),
            Vec3(365f, 4f, 140f),
            Vec3(395f, 12f, -35f),
            Vec3(215f, 6f, -165f),
            Vec3(22f, 0f, -140f)
        )
        // 15. Sunset Suburbs Boulevard Ring (broad west-east civic avenue + flowing chicanes!)
        TrackId.SUNSET_SUBURBS -> listOf(
            Vec3(0f, 0f, 0f),
            Vec3(-18f, 6f, 195f),
            Vec3(85f, 16f, 325f),
            Vec3(265f, 18f, 315f),
            Vec3(375f, 8f, 215f),
            Vec3(355f, 0f, 60f),
            Vec3(215f, 8f, -15f),
            Vec3(295f, 14f, -165f),
            Vec3(125f, 6f, -235f),
            Vec3(-12f, 0f, -135f)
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

        // Continuous Blur-style glowing outer-corner chevron arrows for dramatic, unmistakable turn sightlines
        for (i in pts.indices) {
            val s = pts[i]
            if (s.inTunnel) continue
            if (abs(s.curvature) > 0.22f) {
                val outerSide = if (s.curvature > 0f) 1f else -1f
                if (s.shortcutSide != 0 && s.shortcutSide == outerSide.toInt()) continue
                val cp = s.pos + s.right * (outerSide * (roadHalfWidth + 1.05f))
                val yaw = atan2(s.forward.x, s.forward.z) + (if (outerSide > 0f) -PI.toFloat() * 0.44f else PI.toFloat() * 0.44f)
                val chevronColor = when (id) {
                    TrackId.SOLAR_DESERT, TrackId.CANYON_RUN -> floatArrayOf(1.0f, 0.72f, 0.10f)
                    TrackId.REDLINE_GORGE -> floatArrayOf(1.0f, 0.28f, 0.36f)
                    TrackId.NEON_BAY, TrackId.METRO_TUNNEL -> floatArrayOf(0.95f, 0.98f, 1.0f)
                    else -> floatArrayOf(1.0f, 0.90f, 0.16f)
                }
                list.add(
                    SceneryProp(
                        Vec3(cp.x, cp.y + 0.25f, cp.z), yaw, 3.6f, 2.5f, 0.24f,
                        floatArrayOf(0.06f, 0.08f, 0.11f), chevronColor, 8
                    )
                )
            }
        }

        // Glowing fork-entry and merge-exit portals for EVERY REAL BranchRoute!
        for (br in branchList) {
            val bStart = br.samples[1]
            val bEnd = br.samples[(br.samples.size - 2).coerceAtLeast(1)]
            val bAccent = when (br.kind) {
                BranchKind.UNDERGROUND_TUNNEL -> floatArrayOf(0.86f, 0.92f, 0.98f) // crisp tunnel white-blue
                BranchKind.ELEVATED_BYPASS -> floatArrayOf(0.95f, 0.74f, 0.22f)    // realistic highway amber
                BranchKind.SHORTCUT_CHORD -> floatArrayOf(0.24f, 0.76f, 0.44f)     // highway green exit sign
                BranchKind.CANYON_CUT -> floatArrayOf(0.90f, 0.56f, 0.22f)         // desert dusty amber
                BranchKind.JUMP_RAMP -> floatArrayOf(0.94f, 0.68f, 0.18f)          // motorsport warning gold
                BranchKind.SPLIT_HIGHWAY -> floatArrayOf(0.88f, 0.90f, 0.94f)      // crisp white expressway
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

        // Overhead elevated expressway overpasses crossing directly ABOVE city/highway tracks (raised for clean camera sightlines!)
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
                    pos = Vec3(s.pos.x, s.pos.y + 14.8f, s.pos.z),
                    yaw = crossYaw,
                    width = 15.0f, height = 14.8f, depth = 156f,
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
            val lowerPos = Vec3(s.pos.x, (s.pos.y - 14.5f).coerceAtLeast(waterLevelY + 2f), s.pos.z)
            list.add(
                SceneryProp(
                    pos = lowerPos, yaw = atan2(s.right.x, s.right.z),
                    width = 16.5f, height = 0.6f, depth = 170f,
                    colorRgb = floatArrayOf(0.11f, 0.12f, 0.15f),
                    accentRgb = floatArrayOf(0.95f, 0.80f, 0.35f), kind = 13
                )
            )
        }

        // Helper: keep props completely clear of ALL diverging BranchRoute corridors!
        fun clearOfBranches(p: Vec3, minClear: Float): Boolean {
            for (br in branchList) {
                for (k in 0 until br.samples.size step 2) {
                    val bp = br.samples[k].pos
                    val dx = p.x - bp.x
                    val dz = p.z - bp.z
                    if (dx * dx + dz * dz < minClear * minClear && abs(p.y - bp.y) < 18f) return false
                }
            }
            return true
        }

        // Helper: keep props (especially wide rocks/mesas!) completely clear of ALL main road segments!
        fun clearOfMainRoad(p: Vec3, minClear: Float): Boolean {
            val mc2 = minClear * minClear
            for (k in 0 until pts.size step 2) {
                val mp = pts[k].pos
                val dx = p.x - mp.x
                val dz = p.z - mp.z
                if (dx * dx + dz * dz < mc2 && abs(p.y - mp.y) < 28f) return false
            }
            return true
        }

        // Prominent lower & larger NFG / APEX BLITZ / ATELIER DES MERVEILLES advertising billboards across ALL 15 tracks!
        val bbStep = if (id == TrackId.NEON_BAY || id == TrackId.SUNSET_SUBURBS || id == TrackId.HIGHWAY_SIERRA || id == TrackId.CONTAINER_PORT || id == TrackId.MIDNIGHT_DOCKS) 9 else 12
        for (i in 4 until pts.size step bbStep) {
            val s = pts[i]
            if (s.inTunnel || s.onBridge || s.shortcutSide != 0) continue
            val side = if ((i / bbStep) % 2 == 0) -1f else 1f
            val bp = s.pos + s.right * (side * (roadHalfWidth + 8.4f))
            if (!clearOfBranches(bp, 14f) || !clearOfMainRoad(bp, roadHalfWidth + 4.8f)) continue
            val yaw = atan2(s.forward.x, s.forward.z) + (if (side < 0f) 0.24f else -0.24f)
            val accent = when ((i / bbStep) % 3) {
                0 -> floatArrayOf(0.0f, 0.88f, 1.0f)
                1 -> floatArrayOf(1.0f, 0.72f, 0.14f)
                else -> floatArrayOf(0.95f, 0.96f, 0.98f)
            }
            list.add(
                SceneryProp(
                    Vec3(bp.x, bp.y - 0.35f, bp.z), yaw, 17.8f, 8.6f, 0.95f,
                    floatArrayOf(0.09f, 0.12f, 0.18f), accent, 10
                )
            )
        }

        // Giant overhead TV advertising arches showcasing Atelier des Merveilles logo + left text
        val tvFracs = listOf(0.08f, 0.28f, 0.50f, 0.72f, 0.90f)
        for (frac in tvFracs) {
            val idx = (pts.size * frac).toInt().coerceIn(3, pts.lastIndex - 3)
            val s = pts[idx]
            if (s.inTunnel || s.shortcutSide != 0) continue
            val yaw = atan2(s.forward.x, s.forward.z)
            list.add(
                SceneryProp(
                    pos = s.pos,
                    yaw = yaw,
                    width = roadHalfWidth * 2.15f,
                    height = 9.4f,
                    depth = 1.1f,
                    colorRgb = floatArrayOf(0.07f, 0.10f, 0.16f),
                    accentRgb = floatArrayOf(1.0f, 0.78f, 0.24f),
                    kind = 30
                )
            )
        }

        // Football-stadium-style animated perimeter LED advertising boards along deserving stretches
        val hasStadiumBoards = id in setOf(
            TrackId.NEON_BAY, TrackId.SUNSET_SUBURBS, TrackId.HIGHWAY_SIERRA,
            TrackId.CONTAINER_PORT, TrackId.MIDNIGHT_DOCKS, TrackId.SKY_BRIDGE,
            TrackId.STORM_COAST, TrackId.SAKURA_PASS, TrackId.REDLINE_GORGE,
            TrackId.SOLAR_DESERT
        )
        if (hasStadiumBoards) {
            val boardRanges = listOf(0..14, (pts.size / 3)..(pts.size / 3 + 14), (2 * pts.size / 3)..(2 * pts.size / 3 + 14))
            for (range in boardRanges) {
                for (i in range) {
                    if (i < 1 || i >= pts.size - 1) continue
                    val s = pts[i]
                    if (s.inTunnel || s.shortcutSide != 0) continue
                    val segLen = (pts[(i + 1) % pts.size].pos - s.pos).length().coerceIn(5.5f, 14.5f)
                    val yaw = atan2(s.forward.x, s.forward.z)
                    for (side in listOf(-1f, 1f)) {
                        if (s.ravineSide == side.toInt()) continue
                        val lp = s.pos + s.right * (side * (roadHalfWidth + 0.85f))
                        if (!clearOfBranches(lp, 2.8f)) continue
                        list.add(
                            SceneryProp(
                                pos = Vec3(lp.x, lp.y + 0.1f, lp.z),
                                yaw = yaw + (if (side < 0f) PI.toFloat() * 0.5f else -PI.toFloat() * 0.5f),
                                width = segLen * 0.96f,
                                height = 1.95f,
                                depth = 0.28f,
                                colorRgb = floatArrayOf(0.05f, 0.08f, 0.14f),
                                accentRgb = floatArrayOf(0.0f, 0.90f, 1.0f),
                                kind = 31
                            )
                        )
                    }
                }
            }
        }

        // Iconic Giant Shipping Cranes for MIDNIGHT_DOCKS, STORM_COAST & CONTAINER_PORT
        if (id == TrackId.MIDNIGHT_DOCKS || id == TrackId.STORM_COAST || id == TrackId.CONTAINER_PORT) {
            val step = if (id == TrackId.STORM_COAST) 32 else 14
            for (i in 6 until pts.size step step) {
                val s = pts[i]
                if (s.inTunnel) continue
                val side = if ((i / step) % 2 == 0) -1f else 1f
                val cp = s.pos + s.right * (side * (roadHalfWidth + 24f))
                if (!clearOfBranches(cp, 24f) || !clearOfMainRoad(cp, roadHalfWidth + 16f)) continue
                val craneCol = if (id == TrackId.MIDNIGHT_DOCKS) floatArrayOf(0.84f, 0.36f, 0.12f) else floatArrayOf(0.86f, 0.64f, 0.14f)
                list.add(
                    SceneryProp(
                        Vec3(cp.x, cp.y - 1.0f, cp.z), atan2(s.forward.x, s.forward.z),
                        8.2f, 34f, 18f, craneCol, floatArrayOf(1.0f, 0.90f, 0.65f), 11
                    )
                )
            }
        }

        // DISTINCT PER-TRACK MULTI-DEPTH ENVIRONMENT (Full footprint clearance so NO rock or tower EVER clips the road!)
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
                            if (i % 3 == 0) {
                                val w = 16f + nextRand() * 12f
                                val dp = s.pos + s.right * (side * (62f + nextRand() * 32f))
                                if (clearOfMainRoad(dp, roadHalfWidth + w * 0.9f + 10f)) {
                                    list.add(SceneryProp(Vec3(dp.x, waterLevelY, dp.z), yaw, w, 52f + nextRand() * 68f, w, floatArrayOf(0.28f, 0.38f, 0.52f), floatArrayOf(0f, 0.88f, 1f), 0))
                                }
                            }
                            continue
                        }
                        if (!sideOpen) {
                            if (i % 2 == 0) {
                                val pp = s.pos + s.right * (side * (roadHalfWidth + 8.5f + nextRand() * 3.5f))
                                if (clearOfBranches(pp, 14f) && clearOfMainRoad(pp, roadHalfWidth + 5.5f)) {
                                    list.add(SceneryProp(Vec3(pp.x, pp.y - 0.3f, pp.z), yaw, 4.4f, 11.5f + nextRand() * 5.5f, 4.4f, floatArrayOf(0.14f, 0.44f, 0.16f), floatArrayOf(0.42f, 0.30f, 0.20f), 20))
                                }
                            }
                            if (i % 5 == 0) {
                                val w = 14f + nextRand() * 8f
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 24f + w * 0.7f + nextRand() * 10f))
                                if (clearOfBranches(fp, w + 10f) && clearOfMainRoad(fp, roadHalfWidth + w * 0.75f + 8f)) {
                                    val tone = 0.24f + nextRand() * 0.14f
                                    val glow = if (side < 0f) floatArrayOf(0f, 0.90f, 1f) else floatArrayOf(1f, 0.32f, 0.54f)
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 1f, fp.z), yaw, w, 28f + nextRand() * 44f, w, floatArrayOf(tone, tone * 1.18f, tone * 1.42f), glow, 0))
                                }
                            }
                        }
                        if (i % 3 == 0) {
                            val w = 22f + nextRand() * 12f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 58f + w * 0.8f + nextRand() * 24f))
                            if (clearOfBranches(bp, w + 14f) && clearOfMainRoad(bp, roadHalfWidth + w * 0.9f + 16f)) {
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 2f, bp.z), yaw, w, 52f + nextRand() * 68f, w * 0.9f, floatArrayOf(0.32f, 0.44f, 0.62f), floatArrayOf(0.68f, 0.80f, 0.96f), if (i % 6 == 0) 1 else 0))
                            }
                        }
                        if (side > 0f && !sideOpen && i % 19 == 5) {
                            list.add(SceneryProp(Vec3(s.pos.x, s.pos.y + 15.2f, s.pos.z), yaw, roadHalfWidth * 2f + 28f, 3.6f, 5.2f, floatArrayOf(0.28f, 0.40f, 0.54f), floatArrayOf(0f, 0.92f, 1f), 21))
                        }
                    }

                    TrackId.CANYON_RUN -> {
                        if (!sideOpen) {
                            val roll = nextRand()
                            if (roll < 0.74f) {
                                val mw = 16f + nextRand() * 12f
                                val footprint = mw * 0.88f
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 14f + footprint + nextRand() * 10f))
                                if (clearOfBranches(fp, footprint + 10f) && clearOfMainRoad(fp, roadHalfWidth + footprint + 9f)) {
                                    val rw = 0.54f + nextRand() * 0.16f
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 2f, fp.z), yaw + nextRand() * 0.5f, mw, 22f + nextRand() * 32f, mw * 0.9f, floatArrayOf(rw * 1.15f, rw * 0.72f, rw * 0.46f), floatArrayOf(0.76f, 0.48f, 0.28f), 1))
                                }
                            } else {
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 9f + nextRand() * 6f))
                                if (clearOfBranches(fp, 12f) && clearOfMainRoad(fp, roadHalfWidth + 5.5f)) {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 4.0f, 8.5f + nextRand() * 4.5f, 4.0f, floatArrayOf(0.24f, 0.40f, 0.18f), floatArrayOf(0.42f, 0.30f, 0.20f), 20))
                                }
                            }
                        }
                        if (i % 2 == 0) {
                            val mw = 28f + nextRand() * 16f
                            val footprint = mw * 0.88f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 36f + footprint + nextRand() * 20f))
                            if (clearOfBranches(bp, footprint + 14f) && clearOfMainRoad(bp, roadHalfWidth + footprint + 16f)) {
                                val rw = 0.50f + nextRand() * 0.16f
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 3f, bp.z), yaw + nextRand() * 0.5f, mw, 40f + nextRand() * 48f, mw * 0.88f, floatArrayOf(rw * 1.12f, rw * 0.68f, rw * 0.44f), floatArrayOf(0.72f, 0.44f, 0.24f), 1))
                            }
                        }
                    }

                    TrackId.MIDNIGHT_DOCKS -> {
                        if (!sideOpen) {
                            if (i % 2 == 0) {
                                val pp = s.pos + s.right * (side * (roadHalfWidth + 10f + nextRand() * 5f))
                                if (clearOfBranches(pp, 14f) && clearOfMainRoad(pp, roadHalfWidth + 6f)) {
                                    list.add(SceneryProp(Vec3(pp.x, pp.y - 0.5f, pp.z), yaw, 4.4f, 10f + nextRand() * 6f, 4.4f, floatArrayOf(0.14f, 0.24f, 0.16f), floatArrayOf(0.28f, 0.20f, 0.14f), 4))
                                }
                            }
                        }
                        if (i % 3 == 0) {
                            val w = 18f + nextRand() * 10f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 40f + w * 0.7f + nextRand() * 24f))
                            if (clearOfBranches(bp, w + 12f) && clearOfMainRoad(bp, roadHalfWidth + w * 0.8f + 12f)) {
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 2f, bp.z), yaw, w, 34f + nextRand() * 56f, w, floatArrayOf(0.14f, 0.18f, 0.28f), floatArrayOf(0.0f, 0.88f, 1.0f), 0))
                            }
                        }
                    }

                    TrackId.REDLINE_GORGE -> {
                        if (!sideOpen) {
                            if (nextRand() < 0.70f) {
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 9.5f + nextRand() * 7.5f))
                                if (clearOfBranches(fp, 14f) && clearOfMainRoad(fp, roadHalfWidth + 6f)) {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 5.2f, 11f + nextRand() * 10f, 5.2f, floatArrayOf(0.12f, 0.34f, 0.20f), floatArrayOf(0.30f, 0.22f, 0.15f), 4))
                                }
                            } else {
                                val mw = 16f + nextRand() * 10f
                                val footprint = mw * 0.90f
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 16f + footprint + nextRand() * 8f))
                                if (clearOfBranches(fp, footprint + 10f) && clearOfMainRoad(fp, roadHalfWidth + footprint + 10f)) {
                                    val rock = 0.36f + nextRand() * 0.14f
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 2f, fp.z), yaw + nextRand() * 0.5f, mw, 26f + nextRand() * 34f, mw * 0.9f, floatArrayOf(rock * 0.94f, rock, rock * 1.12f), floatArrayOf(0.56f, 0.64f, 0.74f), 1))
                                }
                            }
                        }
                        if (i % 2 == 0) {
                            val mw = 30f + nextRand() * 18f
                            val footprint = mw * 0.90f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 40f + footprint + nextRand() * 20f))
                            if (clearOfBranches(bp, footprint + 14f) && clearOfMainRoad(bp, roadHalfWidth + footprint + 18f)) {
                                val rock = 0.34f + nextRand() * 0.14f
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 4f, bp.z), yaw + nextRand() * 0.4f, mw, 52f + nextRand() * 64f, mw * 0.9f, floatArrayOf(rock * 0.92f, rock * 0.98f, rock * 1.14f), floatArrayOf(0.68f, 0.74f, 0.84f), 1))
                            }
                        }
                    }

                    TrackId.METRO_TUNNEL -> {
                        if (!sideOpen && i % 3 == 0) {
                            val w = 14f + nextRand() * 6f
                            val fp = s.pos + s.right * (side * (roadHalfWidth + 18f + w * 0.6f + nextRand() * 8f))
                            if (clearOfBranches(fp, w + 10f) && clearOfMainRoad(fp, roadHalfWidth + w * 0.75f + 7f)) {
                                val tone = 0.18f + nextRand() * 0.12f
                                list.add(SceneryProp(Vec3(fp.x, fp.y - 1f, fp.z), yaw, w, 28f + nextRand() * 42f, w, floatArrayOf(tone, tone * 1.16f, tone * 1.38f), floatArrayOf(0f, 0.92f, 1f), 0))
                            }
                        }
                        if (i % 3 == 0) {
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 46f + nextRand() * 18f))
                            if (clearOfBranches(bp, 22f) && clearOfMainRoad(bp, roadHalfWidth + 28f)) {
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 2f, bp.z), yaw, 16f, 48f + nextRand() * 48f, 16f, floatArrayOf(0.14f, 0.20f, 0.32f), floatArrayOf(0f, 0.88f, 1f), 0))
                            }
                        }
                    }

                    TrackId.SKY_BRIDGE -> {
                        if (s.onBridge) {
                            if (i % 4 == 0) {
                                val bp = s.pos + s.right * (side * (84f + nextRand() * 48f))
                                if (clearOfMainRoad(bp, roadHalfWidth + 32f)) {
                                    list.add(SceneryProp(Vec3(bp.x, waterLevelY, bp.z), yaw, 18f + nextRand() * 14f, 48f + nextRand() * 72f, 18f + nextRand() * 14f, floatArrayOf(0.32f, 0.42f, 0.56f), floatArrayOf(0.98f, 0.92f, 0.72f), 0))
                                }
                            }
                        } else if (!sideOpen) {
                            if (i % 2 == 0) {
                                val pp = s.pos + s.right * (side * (roadHalfWidth + 8.5f + nextRand() * 4f))
                                if (clearOfBranches(pp, 14f) && clearOfMainRoad(pp, roadHalfWidth + 5.5f)) {
                                    list.add(SceneryProp(Vec3(pp.x, pp.y - 0.5f, pp.z), yaw, 4.4f, 13f + nextRand() * 6f, 4.4f, floatArrayOf(0.16f, 0.42f, 0.20f), floatArrayOf(0.42f, 0.30f, 0.20f), 20))
                                }
                            }
                            if (i % 5 == 0) {
                                val w = 14f + nextRand() * 6f
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 28f + w * 0.6f + nextRand() * 12f))
                                if (clearOfBranches(fp, w + 10f) && clearOfMainRoad(fp, roadHalfWidth + w * 0.75f + 9f)) {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 1f, fp.z), yaw, w, 28f + nextRand() * 46f, w, floatArrayOf(0.28f, 0.36f, 0.48f), floatArrayOf(0.98f, 0.90f, 0.68f), 0))
                                }
                            }
                        }
                    }

                    TrackId.SOLAR_DESERT -> {
                        if (!sideOpen) {
                            if (i % 3 == 0) {
                                val cp = s.pos + s.right * (side * (roadHalfWidth + 7.5f + nextRand() * 4f))
                                if (clearOfBranches(cp, 12f) && clearOfMainRoad(cp, roadHalfWidth + 5f)) {
                                    list.add(SceneryProp(Vec3(cp.x, cp.y - 0.3f, cp.z), yaw + nextRand() * 1.2f, 2.2f, 5.2f + nextRand() * 2.8f, 1.4f, floatArrayOf(0.18f, 0.42f, 0.16f), floatArrayOf(0.12f, 0.30f, 0.12f), 25))
                                }
                            }
                            if (i % 16 == 0 && side > 0f) {
                                val wp = s.pos + s.right * (roadHalfWidth + 32f)
                                if (clearOfBranches(wp, 18f) && clearOfMainRoad(wp, roadHalfWidth + 16f)) {
                                    list.add(SceneryProp(Vec3(wp.x, wp.y - 1f, wp.z), yaw, 8f, 36f, 8f, floatArrayOf(0.92f, 0.94f, 0.96f), floatArrayOf(1.0f, 0.62f, 0.12f), 18))
                                }
                            }
                            val mw = 24f + nextRand() * 14f
                            val footprint = mw * 0.88f
                            val fp = s.pos + s.right * (side * (roadHalfWidth + 20f + footprint + nextRand() * 14f))
                            if (i % 4 == 0 && clearOfBranches(fp, footprint + 10f) && clearOfMainRoad(fp, roadHalfWidth + footprint + 12f)) {
                                val w = 0.62f + nextRand() * 0.14f
                                list.add(SceneryProp(Vec3(fp.x, fp.y - 1.5f, fp.z), yaw + nextRand() * 0.4f, mw, 18f + nextRand() * 22f, mw * 0.86f, floatArrayOf(w * 1.12f, w * 0.78f, w * 0.54f), floatArrayOf(0.80f, 0.54f, 0.36f), 1))
                            }
                        }
                        if (i % 3 == 0) {
                            val mw = 34f + nextRand() * 18f
                            val footprint = mw * 0.88f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 48f + footprint + nextRand() * 22f))
                            if (clearOfBranches(bp, footprint + 14f) && clearOfMainRoad(bp, roadHalfWidth + footprint + 18f)) {
                                val w = 0.58f + nextRand() * 0.14f
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 2f, bp.z), yaw + nextRand() * 0.3f, mw, 28f + nextRand() * 28f, mw * 0.85f, floatArrayOf(w * 1.10f, w * 0.74f, w * 0.52f), floatArrayOf(0.76f, 0.50f, 0.34f), 1))
                            }
                        }
                    }

                    TrackId.STORM_COAST -> {
                        if (i == 18 && side > 0f) {
                            val lp = s.pos + s.right * (roadHalfWidth + 28f)
                            if (clearOfMainRoad(lp, roadHalfWidth + 14f)) {
                                list.add(SceneryProp(Vec3(lp.x, lp.y - 1f, lp.z), yaw, 7.5f, 34f, 7.5f, floatArrayOf(0.88f, 0.89f, 0.92f), floatArrayOf(0.82f, 0.18f, 0.18f), 19))
                            }
                        } else if (!sideOpen) {
                            if (nextRand() < 0.55f) {
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 11f + nextRand() * 8f))
                                if (clearOfBranches(fp, 14f) && clearOfMainRoad(fp, roadHalfWidth + 6.5f)) {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.6f, fp.z), yaw, 4.8f, 11f + nextRand() * 8f, 4.8f, floatArrayOf(0.10f, 0.28f, 0.18f), floatArrayOf(0.28f, 0.20f, 0.14f), 4))
                                }
                            } else {
                                val mw = 16f + nextRand() * 10f
                                val footprint = mw * 0.90f
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 18f + footprint + nextRand() * 8f))
                                if (clearOfBranches(fp, footprint + 10f) && clearOfMainRoad(fp, roadHalfWidth + footprint + 10f)) {
                                    val rock = 0.26f + nextRand() * 0.14f
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 2f, fp.z), yaw + nextRand() * 0.3f, mw, 20f + nextRand() * 32f, mw * 0.9f, floatArrayOf(rock * 0.92f, rock, rock * 1.18f), floatArrayOf(0.40f, 0.46f, 0.54f), 1))
                                }
                            }
                        }
                    }

                    TrackId.SAKURA_PASS -> {
                        if (side > 0f && !sideOpen && !s.onBridge && i % 26 == 8) {
                            list.add(
                                SceneryProp(
                                    Vec3(s.pos.x, s.pos.y - 0.2f, s.pos.z), yaw,
                                    roadHalfWidth * 2.24f, 13.8f, 1.8f,
                                    floatArrayOf(0.84f, 0.16f, 0.12f),
                                    floatArrayOf(0.10f, 0.09f, 0.11f), 22
                                )
                            )
                        }
                        if (!sideOpen && i % 2 == 0) {
                            val sp = s.pos + s.right * (side * (roadHalfWidth + 8.5f + nextRand() * 7.5f))
                            if (clearOfBranches(sp, 14f) && clearOfMainRoad(sp, roadHalfWidth + 6.5f)) {
                                val treeRoll = nextRand()
                                when {
                                    treeRoll < 0.38f -> {
                                        // Natural pale blush & cream cherry blossom sprays (NOT harsh neon pink!)
                                        val r = 0.90f + nextRand() * 0.08f
                                        val g = 0.72f + nextRand() * 0.12f
                                        val b = 0.77f + nextRand() * 0.11f
                                        list.add(SceneryProp(Vec3(sp.x, sp.y - 0.4f, sp.z), yaw + nextRand() * 1.5f, 7.6f + nextRand() * 2.4f, 10.5f + nextRand() * 4.5f, 7.6f, floatArrayOf(r, g, b), floatArrayOf(0.24f, 0.16f, 0.12f), 23))
                                    }
                                    treeRoll < 0.68f -> {
                                        // Deep Japanese cedar pine
                                        list.add(SceneryProp(Vec3(sp.x, sp.y - 0.4f, sp.z), yaw, 5.8f + nextRand() * 1.4f, 13.5f + nextRand() * 7.0f, 5.8f, floatArrayOf(0.12f, 0.30f + nextRand() * 0.08f, 0.18f), floatArrayOf(0.25f, 0.17f, 0.12f), 4))
                                    }
                                    else -> {
                                        // Rich emerald mountain broadleaf/maple
                                        list.add(SceneryProp(Vec3(sp.x, sp.y - 0.4f, sp.z), yaw + nextRand() * 2.0f, 7.8f + nextRand() * 2.2f, 11.2f + nextRand() * 5.0f, 7.8f, floatArrayOf(0.18f, 0.38f + nextRand() * 0.10f, 0.18f), floatArrayOf(0.24f, 0.16f, 0.12f), 24))
                                    }
                                }
                            }
                        }
                        if (i % 3 == 0) {
                            val mw = 38f + nextRand() * 24f
                            val footprint = mw * 0.88f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 46f + footprint + nextRand() * 24f))
                            if (clearOfBranches(bp, footprint + 14f) && clearOfMainRoad(bp, roadHalfWidth + footprint + 16f)) {
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 4f, bp.z), yaw + nextRand() * 0.4f, mw, 48f + nextRand() * 52f, mw * 0.9f, floatArrayOf(0.26f, 0.30f, 0.36f), floatArrayOf(0.76f, 0.80f, 0.86f), 1))
                            }
                        }
                    }

                    TrackId.EMERALD_JUNGLE -> {
                        if (side > 0f && !sideOpen && !s.onBridge && i % 30 == 12) {
                            list.add(
                                SceneryProp(
                                    Vec3(s.pos.x, s.pos.y - 0.5f, s.pos.z), yaw,
                                    roadHalfWidth * 2.4f + 24f, 15.8f, 8.2f,
                                    floatArrayOf(0.36f, 0.40f, 0.34f),
                                    floatArrayOf(0.20f, 0.38f, 0.18f), 26
                                )
                            )
                        }
                        if (!sideOpen && i % 2 == 0) {
                            val jp = s.pos + s.right * (side * (roadHalfWidth + 9.5f + nextRand() * 8.5f))
                            if (clearOfBranches(jp, 14f) && clearOfMainRoad(jp, roadHalfWidth + 6.5f)) {
                                val g = 0.34f + nextRand() * 0.18f
                                list.add(SceneryProp(Vec3(jp.x, jp.y - 0.4f, jp.z), yaw + nextRand() * 2.0f, 8.6f + nextRand() * 3.4f, 12.8f + nextRand() * 7.5f, 8.6f, floatArrayOf(0.10f + nextRand() * 0.08f, g, 0.14f + nextRand() * 0.06f), floatArrayOf(0.26f, 0.19f, 0.13f), 24))
                            }
                        }
                        if (i % 3 == 0) {
                            val mw = 30f + nextRand() * 18f
                            val footprint = mw * 0.90f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 40f + footprint + nextRand() * 22f))
                            if (clearOfBranches(bp, footprint + 14f) && clearOfMainRoad(bp, roadHalfWidth + footprint + 16f)) {
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 3f, bp.z), yaw + nextRand() * 0.5f, mw, 32f + nextRand() * 36f, mw * 0.9f, floatArrayOf(0.16f, 0.32f, 0.20f), floatArrayOf(0.28f, 0.42f, 0.24f), 1))
                            }
                        }
                    }

                    TrackId.HIGHWAY_SIERRA -> {
                        if (!sideOpen) {
                            if (i % 3 == 0) {
                                val cp = s.pos + s.right * (side * (roadHalfWidth + 8.5f + nextRand() * 5f))
                                if (clearOfBranches(cp, 12f) && clearOfMainRoad(cp, roadHalfWidth + 5.5f)) {
                                    list.add(SceneryProp(Vec3(cp.x, cp.y - 0.3f, cp.z), yaw + nextRand(), 2.2f, 5.4f + nextRand() * 2.8f, 1.4f, floatArrayOf(0.20f, 0.42f, 0.18f), floatArrayOf(0.14f, 0.32f, 0.14f), 25))
                                }
                            }
                            if (i % 5 == 0) {
                                val mw = 22f + nextRand() * 14f
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 24f + mw * 0.85f + nextRand() * 10f))
                                if (clearOfBranches(fp, mw + 10f) && clearOfMainRoad(fp, roadHalfWidth + mw * 0.85f + 10f)) {
                                    val rw = 0.56f + nextRand() * 0.14f
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 2f, fp.z), yaw + nextRand() * 0.4f, mw, 26f + nextRand() * 32f, mw * 0.9f, floatArrayOf(rw * 1.12f, rw * 0.82f, rw * 0.56f), floatArrayOf(0.76f, 0.56f, 0.38f), 1))
                                }
                            }
                            if (i % 18 == 0 && side > 0f) {
                                val wp = s.pos + s.right * (roadHalfWidth + 34f)
                                if (clearOfBranches(wp, 18f) && clearOfMainRoad(wp, roadHalfWidth + 16f)) {
                                    list.add(SceneryProp(Vec3(wp.x, wp.y - 1f, wp.z), yaw, 8f, 36f, 8f, floatArrayOf(0.92f, 0.94f, 0.96f), floatArrayOf(1.0f, 0.68f, 0.16f), 18))
                                }
                            }
                        }
                        if (i % 2 == 0) {
                            val mw = 36f + nextRand() * 20f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 56f + mw * 0.85f + nextRand() * 24f))
                            if (clearOfBranches(bp, mw + 14f) && clearOfMainRoad(bp, roadHalfWidth + mw * 0.85f + 16f)) {
                                val rw = 0.48f + nextRand() * 0.14f
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 3f, bp.z), yaw + nextRand() * 0.4f, mw, 52f + nextRand() * 54f, mw * 0.9f, floatArrayOf(rw * 1.05f, rw * 0.78f, rw * 0.58f), floatArrayOf(0.68f, 0.52f, 0.38f), 1))
                            }
                        }
                    }

                    TrackId.ALPINE_SNOW -> {
                        if (!sideOpen) {
                            if (i % 2 == 0) {
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 9.0f + nextRand() * 7.5f))
                                if (clearOfBranches(fp, 13f) && clearOfMainRoad(fp, roadHalfWidth + 6.0f)) {
                                    list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 5.4f, 12f + nextRand() * 9f, 5.4f, floatArrayOf(0.14f, 0.34f, 0.22f), floatArrayOf(0.28f, 0.20f, 0.14f), 4))
                                }
                            }
                            if (i % 7 == 0) {
                                val hp = s.pos + s.right * (side * (roadHalfWidth + 22f + nextRand() * 10f))
                                if (clearOfBranches(hp, 16f) && clearOfMainRoad(hp, roadHalfWidth + 14f)) {
                                    list.add(SceneryProp(Vec3(hp.x, hp.y - 0.4f, hp.z), yaw + (if (side < 0f) 1.57f else -1.57f), 12f, 8.8f, 9.5f, floatArrayOf(0.76f, 0.68f, 0.58f), floatArrayOf(0.84f, 0.88f, 0.94f), 27))
                                }
                            }
                        }
                        if (i % 2 == 0) {
                            val mw = 34f + nextRand() * 20f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 46f + mw * 0.88f + nextRand() * 22f))
                            if (clearOfBranches(bp, mw + 14f) && clearOfMainRoad(bp, roadHalfWidth + mw * 0.90f + 16f)) {
                                val rock = 0.38f + nextRand() * 0.14f
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 4f, bp.z), yaw + nextRand() * 0.4f, mw, 58f + nextRand() * 68f, mw * 0.9f, floatArrayOf(rock * 0.94f, rock, rock * 1.12f), floatArrayOf(0.88f, 0.92f, 0.98f), 1))
                            }
                        }
                    }

                    TrackId.REDWOOD_FOREST -> {
                        if (!sideOpen) {
                            if (i % 2 == 0) {
                                val fp = s.pos + s.right * (side * (roadHalfWidth + 8.5f + nextRand() * 7.0f))
                                if (clearOfBranches(fp, 13f) && clearOfMainRoad(fp, roadHalfWidth + 6.0f)) {
                                    val isPine = nextRand() < 0.72f
                                    if (isPine) {
                                        list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw, 6.4f + nextRand() * 2.0f, 16f + nextRand() * 14f, 6.4f, floatArrayOf(0.11f, 0.32f + nextRand() * 0.10f, 0.16f), floatArrayOf(0.32f, 0.21f, 0.13f), 4))
                                    } else {
                                        list.add(SceneryProp(Vec3(fp.x, fp.y - 0.5f, fp.z), yaw + nextRand(), 7.8f + nextRand() * 2.6f, 12.5f + nextRand() * 7f, 7.8f, floatArrayOf(0.15f, 0.40f + nextRand() * 0.12f, 0.16f), floatArrayOf(0.30f, 0.20f, 0.13f), 24))
                                    }
                                }
                            }
                            if (i % 9 == 0) {
                                val hp = s.pos + s.right * (side * (roadHalfWidth + 24f + nextRand() * 10f))
                                if (clearOfBranches(hp, 16f) && clearOfMainRoad(hp, roadHalfWidth + 14f)) {
                                    list.add(SceneryProp(Vec3(hp.x, hp.y - 0.4f, hp.z), yaw + (if (side < 0f) 1.57f else -1.57f), 11f, 7.6f, 8.8f, floatArrayOf(0.46f, 0.30f, 0.19f), floatArrayOf(0.24f, 0.18f, 0.14f), 27))
                                }
                            }
                        }
                        if (i % 2 == 0) {
                            val mw = 32f + nextRand() * 18f
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 46f + mw * 0.88f + nextRand() * 20f))
                            if (clearOfBranches(bp, mw + 14f) && clearOfMainRoad(bp, roadHalfWidth + mw * 0.88f + 16f)) {
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 3f, bp.z), yaw + nextRand() * 0.5f, mw, 44f + nextRand() * 48f, mw * 0.9f, floatArrayOf(0.18f, 0.30f, 0.20f), floatArrayOf(0.30f, 0.42f, 0.28f), 1))
                            }
                        }
                    }

                    TrackId.CONTAINER_PORT -> {
                        if (!sideOpen) {
                            if (i % 2 == 0) {
                                val cp = s.pos + s.right * (side * (roadHalfWidth + 12f + nextRand() * 6f))
                                if (clearOfBranches(cp, 15f) && clearOfMainRoad(cp, roadHalfWidth + 9.5f)) {
                                    val cTone = when ((i + (if (side > 0) 1 else 0)) % 4) {
                                        0 -> floatArrayOf(0.76f, 0.18f, 0.14f) // cargo red
                                        1 -> floatArrayOf(0.14f, 0.36f, 0.66f) // marine blue
                                        2 -> floatArrayOf(0.86f, 0.62f, 0.12f) // safety yellow
                                        else -> floatArrayOf(0.16f, 0.52f, 0.44f) // seafoam teal
                                    }
                                    list.add(SceneryProp(Vec3(cp.x, cp.y - 0.3f, cp.z), yaw, 4.4f, 6.2f + (if (i % 4 == 0) 3.0f else 0f), 11.2f, cTone, floatArrayOf(0.90f, 0.56f, 0.12f), 28))
                                }
                            }
                            if (i % 6 == 0) {
                                val wp = s.pos + s.right * (side * (roadHalfWidth + 28f + nextRand() * 8f))
                                if (clearOfBranches(wp, 20f) && clearOfMainRoad(wp, roadHalfWidth + 16f)) {
                                    list.add(SceneryProp(Vec3(wp.x, wp.y - 0.4f, wp.z), yaw + (if (side < 0f) 1.57f else -1.57f), 20f, 11.5f, 13f, floatArrayOf(0.46f, 0.50f, 0.56f), floatArrayOf(0.92f, 0.68f, 0.16f), 29))
                                }
                            }
                        }
                        if (i % 4 == 0) {
                            val bp = s.pos + s.right * (side * (roadHalfWidth + 56f + nextRand() * 20f))
                            if (clearOfBranches(bp, 22f) && clearOfMainRoad(bp, roadHalfWidth + 24f)) {
                                list.add(SceneryProp(Vec3(bp.x, bp.y - 1f, bp.z), yaw, 18f, 36f + nextRand() * 44f, 18f, floatArrayOf(0.24f, 0.30f, 0.38f), floatArrayOf(0.95f, 0.72f, 0.22f), 0))
                            }
                        }
                    }

                    TrackId.SUNSET_SUBURBS -> {
                        if (!sideOpen) {
                            if (i % 3 == 0) {
                                val hp = s.pos + s.right * (side * (roadHalfWidth + 16f + nextRand() * 7f))
                                if (clearOfBranches(hp, 16f) && clearOfMainRoad(hp, roadHalfWidth + 12f)) {
                                    val wall = when ((i / 3 + (if (side > 0) 1 else 0)) % 4) {
                                        0 -> floatArrayOf(0.90f, 0.86f, 0.78f) // warm cream stucco
                                        1 -> floatArrayOf(0.86f, 0.74f, 0.62f) // sunlit peach villa
                                        2 -> floatArrayOf(0.76f, 0.82f, 0.86f) // coastal pale blue
                                        else -> floatArrayOf(0.84f, 0.80f, 0.74f) // modern sandstone
                                    }
                                    val roof = if ((i / 3) % 2 == 0) floatArrayOf(0.68f, 0.28f, 0.18f) else floatArrayOf(0.26f, 0.30f, 0.36f)
                                    list.add(SceneryProp(Vec3(hp.x, hp.y - 0.3f, hp.z), yaw + (if (side < 0f) 1.57f else -1.57f), 12.5f, 8.2f, 10.0f, wall, roof, 27))
                                }
                            }
                            if (i % 2 == 0) {
                                val tp = s.pos + s.right * (side * (roadHalfWidth + 8.5f + nextRand() * 3.5f))
                                if (clearOfBranches(tp, 12f) && clearOfMainRoad(tp, roadHalfWidth + 5.5f)) {
                                    list.add(SceneryProp(Vec3(tp.x, tp.y - 0.3f, tp.z), yaw, 4.4f, 10.5f + nextRand() * 4.5f, 4.4f, floatArrayOf(0.16f, 0.44f, 0.18f), floatArrayOf(0.38f, 0.26f, 0.16f), if (i % 4 == 0) 20 else 24))
                                }
                            }
                        }
                        if (side > 0f && !sideOpen && i % 22 == 6) {
                            list.add(SceneryProp(Vec3(s.pos.x, s.pos.y + 15.0f, s.pos.z), yaw, roadHalfWidth * 2f + 28f, 3.6f, 5.2f, floatArrayOf(0.34f, 0.38f, 0.44f), floatArrayOf(0.95f, 0.40f, 0.22f), 21))
                        }
                        if (i % 4 == 0) {
                            val hp = s.pos + s.right * (side * (roadHalfWidth + 40f + nextRand() * 14f))
                            if (clearOfBranches(hp, 18f) && clearOfMainRoad(hp, roadHalfWidth + 24f)) {
                                list.add(SceneryProp(Vec3(hp.x, hp.y - 0.5f, hp.z), yaw, 13f, 8.5f + nextRand() * 5f, 10.5f, floatArrayOf(0.84f, 0.80f, 0.72f), floatArrayOf(0.62f, 0.28f, 0.20f), 27))
                            }
                        }
                    }
                }
            }
        }
        // Final airtight safety post-filter: mathematically guarantee NO mountain, skyscraper,
        // warehouse, container, house, or crane EVER clips any main road, tunnel mouth, or branch route!
        val mainMouthIndices = HashSet<Int>()
        for (tz in tunnelZones) {
            for (k in (tz.startIdx - 4)..(tz.startIdx + 4)) if (k in pts.indices) mainMouthIndices.add(k)
            for (k in (tz.endIdx - 4)..(tz.endIdx + 4)) if (k in pts.indices) mainMouthIndices.add(k)
        }
        val branchMouthPoints = ArrayList<Vec3>()
        for (br in branchList) {
            val firstTun = br.samples.indexOfFirst { it.inTunnel }
            val lastTun = br.samples.indexOfLast { it.inTunnel }
            if (firstTun >= 0) branchMouthPoints.add(br.samples[firstTun].pos)
            if (lastTun >= 0) branchMouthPoints.add(br.samples[lastTun].pos)
            if (br.samples.isNotEmpty()) {
                branchMouthPoints.add(br.samples.first().pos)
                branchMouthPoints.add(br.samples.last().pos)
            }
        }

        return list.filter { prop ->
            val footprint = when (prop.kind) {
                1 -> mountainMaxHorizontalRadius(prop.width, prop.depth)
                0, 7, 11, 12, 27, 28, 29 -> kotlin.math.hypot(prop.width, prop.depth) * 0.56f
                else -> return@filter true
            }
            val extraMainPad = if (prop.kind == 1) 8.0f else 4.5f
            val extraBranchPad = if (prop.kind == 1) 7.5f else 4.0f
            val vertWindow = if (prop.kind == 1) maxOf(prop.height + 16f, 48f) else 34f
            // 1) Check EVERY main road sample
            for (k in pts.indices) {
                val mp = pts[k].pos
                val dx = prop.pos.x - mp.x
                val dz = prop.pos.z - mp.z
                val isMouth = k in mainMouthIndices
                val req = roadHalfWidth + footprint + (if (isMouth && prop.kind == 1) 14f else extraMainPad)
                if (dx * dx + dz * dz < req * req) {
                    val vLim = if (isMouth) vertWindow + 24f else vertWindow
                    if (abs(prop.pos.y - mp.y) < vLim) return@filter false
                }
            }
            // 2) Check EVERY branch sample
            for (br in branchList) {
                val req = br.roadHalfWidth + footprint + extraBranchPad
                val req2 = req * req
                for (bpSample in br.samples) {
                    val bp = bpSample.pos
                    val dx = prop.pos.x - bp.x
                    val dz = prop.pos.z - bp.z
                    if (dx * dx + dz * dz < req2 && abs(prop.pos.y - bp.y) < vertWindow) {
                        return@filter false
                    }
                }
            }
            // 3) Extra strict clearance bubble around every branch tunnel portal mouth
            if (prop.kind == 1) {
                val mouthReq = footprint + 22f
                val mouthReq2 = mouthReq * mouthReq
                for (mp in branchMouthPoints) {
                    val dx = prop.pos.x - mp.x
                    val dz = prop.pos.z - mp.z
                    if (dx * dx + dz * dz < mouthReq2) return@filter false
                }
            }
            true
        }
    }
}
