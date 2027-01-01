package com.example.game

import android.graphics.Color
import com.example.data.BodyStyle
import com.example.data.PowerUpType
import com.example.data.TrackId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(data: FloatArray, floatCount: Int = data.size) {
    val vertexCount: Int = floatCount / FLOATS_PER_VERTEX
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(floatCount * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            if (floatCount > 0) put(data, 0, floatCount)
            position(0)
        }

    companion object {
        // x,y,z (3) + nx,ny,nz (3) + r,g,b,a (4) + emissive (1) = 11 floats
        const val FLOATS_PER_VERTEX = 11
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

class MeshAccumulator(initialVertices: Int = 2048) {
    private var data = FloatArray(initialVertices * GlMesh.FLOATS_PER_VERTEX)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > data.size) {
            var next = data.size + (data.size ushr 1)
            if (next < size + extra) next = size + extra + 4096 * GlMesh.FLOATS_PER_VERTEX
            data = data.copyOf(next)
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f
    ) {
        ensure(GlMesh.FLOATS_PER_VERTEX)
        val i = size
        data[i] = x; data[i + 1] = y; data[i + 2] = z
        data[i + 3] = nx; data[i + 4] = ny; data[i + 5] = nz
        data[i + 6] = r; data[i + 7] = g; data[i + 8] = b; data[i + 9] = a
        data[i + 10] = emissive
        size += GlMesh.FLOATS_PER_VERTEX
    }

    fun tri(
        p0: Vec3, p1: Vec3, p2: Vec3,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f,
        customNormal: Vec3? = null
    ) {
        val n = customNormal ?: (p1 - p0).cross(p2 - p0).normalized()
        vertex(p0.x, p0.y, p0.z, n.x, n.y, n.z, r, g, b, a, emissive)
        vertex(p1.x, p1.y, p1.z, n.x, n.y, n.z, r, g, b, a, emissive)
        vertex(p2.x, p2.y, p2.z, n.x, n.y, n.z, r, g, b, a, emissive)
    }

    fun quad(
        p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f,
        customNormal: Vec3? = null
    ) {
        val n = customNormal ?: (p1 - p0).cross(p2 - p0).normalized()
        vertex(p0.x, p0.y, p0.z, n.x, n.y, n.z, r, g, b, a, emissive)
        vertex(p1.x, p1.y, p1.z, n.x, n.y, n.z, r, g, b, a, emissive)
        vertex(p2.x, p2.y, p2.z, n.x, n.y, n.z, r, g, b, a, emissive)

        vertex(p0.x, p0.y, p0.z, n.x, n.y, n.z, r, g, b, a, emissive)
        vertex(p2.x, p2.y, p2.z, n.x, n.y, n.z, r, g, b, a, emissive)
        vertex(p3.x, p3.y, p3.z, n.x, n.y, n.z, r, g, b, a, emissive)
    }

    fun box(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f
    ) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val v0 = Vec3(cx - hx, cy - hy, cz + hz)
        val v1 = Vec3(cx + hx, cy - hy, cz + hz)
        val v2 = Vec3(cx + hx, cy + hy, cz + hz)
        val v3 = Vec3(cx - hx, cy + hy, cz + hz)
        val v4 = Vec3(cx - hx, cy - hy, cz - hz)
        val v5 = Vec3(cx + hx, cy - hy, cz - hz)
        val v6 = Vec3(cx + hx, cy + hy, cz - hz)
        val v7 = Vec3(cx - hx, cy + hy, cz - hz)

        quad(v0, v1, v2, v3, r, g, b, a, emissive, Vec3(0f, 0f, 1f))
        quad(v5, v4, v7, v6, r, g, b, a, emissive, Vec3(0f, 0f, -1f))
        quad(v3, v2, v6, v7, r, g, b, a, emissive, Vec3(0f, 1f, 0f))
        quad(v4, v5, v1, v0, r, g, b, a, emissive, Vec3(0f, -1f, 0f))
        quad(v1, v5, v6, v2, r, g, b, a, emissive, Vec3(1f, 0f, 0f))
        quad(v4, v0, v3, v7, r, g, b, a, emissive, Vec3(-1f, 0f, 0f))
    }

    fun taperedBox(
        cx: Float, cy: Float, cz: Float,
        botW: Float, topW: Float, h: Float, botL: Float, topL: Float,
        topZOffset: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f
    ) {
        val bw = botW * 0.5f; val tw = topW * 0.5f
        val bl = botL * 0.5f; val tl = topL * 0.5f
        val by = cy; val ty = cy + h
        val v0 = Vec3(cx - bw, by, cz + bl)
        val v1 = Vec3(cx + bw, by, cz + bl)
        val v2 = Vec3(cx + tw, ty, cz + tl + topZOffset)
        val v3 = Vec3(cx - tw, ty, cz + tl + topZOffset)
        val v4 = Vec3(cx - bw, by, cz - bl)
        val v5 = Vec3(cx + bw, by, cz - bl)
        val v6 = Vec3(cx + tw, ty, cz - tl + topZOffset)
        val v7 = Vec3(cx - tw, ty, cz - tl + topZOffset)

        quad(v0, v1, v2, v3, r, g, b, a, emissive)
        quad(v5, v4, v7, v6, r, g, b, a, emissive)
        quad(v3, v2, v6, v7, r, g, b, a, emissive)
        quad(v1, v5, v6, v2, r, g, b, a, emissive)
        quad(v4, v0, v3, v7, r, g, b, a, emissive)
    }

    /** Cylinder oriented along X axis (for realistic car wheels & rims) */
    fun cylinderX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float, segs: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f
    ) {
        val hw = width * 0.5f
        val centerL = Vec3(cx - hw, cy, cz)
        val centerR = Vec3(cx + hw, cy, cz)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val y0 = cy + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val y1 = cy + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            val p0L = Vec3(cx - hw, y0, z0)
            val p1L = Vec3(cx - hw, y1, z1)
            val p0R = Vec3(cx + hw, y0, z0)
            val p1R = Vec3(cx + hw, y1, z1)
            val midA = (a0 + a1) * 0.5f
            val nOut = Vec3(0f, cos(midA), sin(midA))
            quad(p0L, p0R, p1R, p1L, r, g, b, a, emissive, nOut)
            tri(centerL, p1L, p0L, r * 0.9f, g * 0.9f, b * 0.9f, a, emissive, Vec3(-1f, 0f, 0f))
            tri(centerR, p0R, p1R, r * 0.9f, g * 0.9f, b * 0.9f, a, emissive, Vec3(1f, 0f, 0f))
        }
    }

    /** Cylinder oriented along Y axis (for barrels, pylons, tree trunks) */
    fun cylinderY(
        cx: Float, cy: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float, segs: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f
    ) {
        val topC = Vec3(cx, cy + height, cz)
        val botC = Vec3(cx, cy, cz)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val p0B = Vec3(cx + cos(a0) * radiusBottom, cy, cz + sin(a0) * radiusBottom)
            val p1B = Vec3(cx + cos(a1) * radiusBottom, cy, cz + sin(a1) * radiusBottom)
            val p0T = Vec3(cx + cos(a0) * radiusTop, cy + height, cz + sin(a0) * radiusTop)
            val p1T = Vec3(cx + cos(a1) * radiusTop, cy + height, cz + sin(a1) * radiusTop)
            val midA = (a0 + a1) * 0.5f
            quad(p0B, p1B, p1T, p0T, r, g, b, a, emissive, Vec3(cos(midA), 0.15f, sin(midA)).normalized())
            if (radiusTop > 0.01f) tri(topC, p1T, p0T, r, g, b, a, emissive, Vec3(0f, 1f, 0f))
            if (radiusBottom > 0.01f) tri(botC, p0B, p1B, r * 0.8f, g * 0.8f, b * 0.8f, a, emissive, Vec3(0f, -1f, 0f))
        }
    }

    /** Cylinder oriented along Z axis (for exhaust pipes, missiles, cannons) */
    fun cylinderZ(
        cx: Float, cy: Float, cz: Float,
        radiusBack: Float, radiusFront: Float, length: Float, segs: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f
    ) {
        val hl = length * 0.5f
        val backC = Vec3(cx, cy, cz - hl)
        val frontC = Vec3(cx, cy, cz + hl)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val p0B = Vec3(cx + cos(a0) * radiusBack, cy + sin(a0) * radiusBack, cz - hl)
            val p1B = Vec3(cx + cos(a1) * radiusBack, cy + sin(a1) * radiusBack, cz - hl)
            val p0F = Vec3(cx + cos(a0) * radiusFront, cy + sin(a0) * radiusFront, cz + hl)
            val p1F = Vec3(cx + cos(a1) * radiusFront, cy + sin(a1) * radiusFront, cz + hl)
            val midA = (a0 + a1) * 0.5f
            quad(p0B, p0F, p1F, p1B, r, g, b, a, emissive, Vec3(cos(midA), sin(midA), 0f))
            if (radiusFront > 0.01f) tri(frontC, p0F, p1F, r, g, b, a, emissive, Vec3(0f, 0f, 1f))
            if (radiusBack > 0.01f) tri(backC, p1B, p0B, r * 0.85f, g * 0.85f, b * 0.85f, a, emissive, Vec3(0f, 0f, -1f))
        }
    }

    /** UV sphere for mines, EMP orbs, plasma cores */
    fun sphere(
        cx: Float, cy: Float, cz: Float,
        radius: Float, segs: Int, rings: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
        emissive: Float = 0f
    ) {
        for (y in 0 until rings) {
            val phi0 = (-0.5f + y.toFloat() / rings) * PI.toFloat()
            val phi1 = (-0.5f + (y + 1).toFloat() / rings) * PI.toFloat()
            for (x in 0 until segs) {
                val th0 = (x.toFloat() / segs) * 2f * PI.toFloat()
                val th1 = ((x + 1).toFloat() / segs) * 2f * PI.toFloat()
                val p0 = Vec3(cx + cos(th0) * cos(phi0) * radius, cy + sin(phi0) * radius, cz + sin(th0) * cos(phi0) * radius)
                val p1 = Vec3(cx + cos(th1) * cos(phi0) * radius, cy + sin(phi0) * radius, cz + sin(th1) * cos(phi0) * radius)
                val p2 = Vec3(cx + cos(th1) * cos(phi1) * radius, cy + sin(phi1) * radius, cz + sin(th1) * cos(phi1) * radius)
                val p3 = Vec3(cx + cos(th0) * cos(phi1) * radius, cy + sin(phi1) * radius, cz + sin(th0) * cos(phi1) * radius)
                quad(p0, p1, p2, p3, r, g, b, a, emissive)
            }
        }
    }

    /** Smooth-shaded quad with per-vertex normals and per-vertex colors (eliminates flat low-poly faceting!). */
    fun smoothQuad(
        p0: Vec3, n0: Vec3, c0: FloatArray,
        p1: Vec3, n1: Vec3, c1: FloatArray,
        p2: Vec3, n2: Vec3, c2: FloatArray,
        p3: Vec3, n3: Vec3, c3: FloatArray,
        a: Float = 1f, emissive: Float = 0f
    ) {
        vertex(p0.x, p0.y, p0.z, n0.x, n0.y, n0.z, c0[0], c0[1], c0[2], a, emissive)
        vertex(p1.x, p1.y, p1.z, n1.x, n1.y, n1.z, c1[0], c1[1], c1[2], a, emissive)
        vertex(p2.x, p2.y, p2.z, n2.x, n2.y, n2.z, c2[0], c2[1], c2[2], a, emissive)

        vertex(p0.x, p0.y, p0.z, n0.x, n0.y, n0.z, c0[0], c0[1], c0[2], a, emissive)
        vertex(p2.x, p2.y, p2.z, n2.x, n2.y, n2.z, c2[0], c2[1], c2[2], a, emissive)
        vertex(p3.x, p3.y, p3.z, n3.x, n3.y, n3.z, c3[0], c3[1], c3[2], a, emissive)
    }

    /** Organic smooth-normal ellipsoid with gentle lobe modulation (used for natural foliage & blossom clusters). */
    fun smoothEllipsoid(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        segs: Int, rings: Int,
        r: Float, g: Float, b: Float,
        seed: Float = 0f,
        emissive: Float = -3.05f
    ) {
        fun lobePt(th: Float, phi: Float): Pair<Vec3, Vec3> {
            val cp = cos(phi)
            val sp = sin(phi)
            val dx = cos(th) * cp
            val dz = sin(th) * cp
            val wobble = 1f + 0.14f * sin(th * 3f + seed) * cp + 0.10f * cos(phi * 2.5f - seed * 0.7f) + 0.08f * sin(th * 5f + phi * 3f + seed * 1.3f) * cp
            val p = Vec3(cx + dx * rx * wobble, cy + sp * ry * wobble, cz + dz * rz * wobble)
            val n = Vec3(dx / rx.coerceAtLeast(0.1f), sp / ry.coerceAtLeast(0.1f), dz / rz.coerceAtLeast(0.1f)).normalized()
            return p to n
        }
        fun shadeFor(n: Vec3): FloatArray {
            val vGrad = (0.76f + 0.30f * (n.y * 0.5f + 0.5f)).coerceIn(0.68f, 1.08f)
            return floatArrayOf((r * vGrad).coerceIn(0f, 1f), (g * vGrad).coerceIn(0f, 1f), (b * vGrad).coerceIn(0f, 1f))
        }
        for (y in 0 until rings) {
            val phi0 = (-0.5f + y.toFloat() / rings) * PI.toFloat()
            val phi1 = (-0.5f + (y + 1).toFloat() / rings) * PI.toFloat()
            val isBottomCap = (y == 0)
            val isTopCap = (y == rings - 1)
            for (x in 0 until segs) {
                val th0 = (x.toFloat() / segs) * 2f * PI.toFloat()
                val th1 = ((x + 1).toFloat() / segs) * 2f * PI.toFloat()
                val (p0, n0) = lobePt(th0, phi0)
                val (p1, n1) = lobePt(th1, phi0)
                val (p2, n2) = lobePt(th1, phi1)
                val (p3, n3) = lobePt(th0, phi1)
                val c0 = shadeFor(n0)
                val c1 = shadeFor(n1)
                val c2 = shadeFor(n2)
                val c3 = shadeFor(n3)
                when {
                    isBottomCap -> {
                        vertex(p0.x, p0.y, p0.z, n0.x, n0.y, n0.z, c0[0], c0[1], c0[2], 1f, emissive)
                        vertex(p2.x, p2.y, p2.z, n2.x, n2.y, n2.z, c2[0], c2[1], c2[2], 1f, emissive)
                        vertex(p3.x, p3.y, p3.z, n3.x, n3.y, n3.z, c3[0], c3[1], c3[2], 1f, emissive)
                    }
                    isTopCap -> {
                        vertex(p0.x, p0.y, p0.z, n0.x, n0.y, n0.z, c0[0], c0[1], c0[2], 1f, emissive)
                        vertex(p1.x, p1.y, p1.z, n1.x, n1.y, n1.z, c1[0], c1[1], c1[2], 1f, emissive)
                        vertex(p2.x, p2.y, p2.z, n2.x, n2.y, n2.z, c2[0], c2[1], c2[2], 1f, emissive)
                    }
                    else -> {
                        smoothQuad(p0, n0, c0, p1, n1, c1, p2, n2, c2, p3, n3, c3, 1f, emissive)
                    }
                }
            }
        }
    }

    fun build(): GlMesh {
        val mesh = GlMesh(data, size)
        data = FloatArray(0)
        size = 0
        return mesh
    }
}

object MeshBuilder {
    fun hexToRgb(hex: String, fallback: FloatArray = floatArrayOf(0f, 0.9f, 1f)): FloatArray {
        return try {
            val c = Color.parseColor(hex)
            floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
        } catch (_: Exception) {
            fallback
        }
    }

    fun buildTrackMesh(track: TrackGeometry): GlMesh {
        val acc = MeshAccumulator()
        val pts = track.samples
        val count = pts.size
        val hw = track.roadHalfWidth
        val isDesert = track.trackId == TrackId.SOLAR_DESERT
        val isWet = track.trackId.hasRain

        val asphaltA = when (track.trackId) {
            TrackId.SOLAR_DESERT -> floatArrayOf(0.30f, 0.25f, 0.20f)     // warm sunlit sand-dusted desert tarmac
            TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.28f, 0.27f, 0.25f)   // sunlit mountain granite highway
            TrackId.CANYON_RUN -> floatArrayOf(0.31f, 0.22f, 0.19f)       // red-rock terracotta canyon asphalt
            TrackId.REDLINE_GORGE -> floatArrayOf(0.25f, 0.30f, 0.36f)    // crisp icy alpine slate tarmac
            TrackId.ALPINE_SNOW -> floatArrayOf(0.29f, 0.34f, 0.42f)      // high-altitude frost-blue road
            TrackId.NEON_BAY -> floatArrayOf(0.16f, 0.18f, 0.24f)         // sleek midnight coastal neon tarmac
            TrackId.SUNSET_SUBURBS -> floatArrayOf(0.27f, 0.26f, 0.27f)   // bright warm residential street asphalt
            TrackId.SKY_BRIDGE -> floatArrayOf(0.19f, 0.23f, 0.30f)       // steel-blue suspension bridge deck
            TrackId.STORM_COAST -> floatArrayOf(0.13f, 0.16f, 0.21f)      // drenched dark storm coastal road
            TrackId.SAKURA_PASS -> floatArrayOf(0.18f, 0.17f, 0.20f)      // deep charcoal Japanese touge asphalt
            TrackId.EMERALD_JUNGLE -> floatArrayOf(0.17f, 0.22f, 0.17f)   // mossy damp rainforest road
            TrackId.REDWOOD_FOREST -> floatArrayOf(0.22f, 0.20f, 0.18f)   // warm pine-needle forest parkway
            TrackId.CONTAINER_PORT -> floatArrayOf(0.24f, 0.25f, 0.27f)   // weathered industrial port concrete
            TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.14f, 0.15f, 0.19f)   // wet night harbor dockyard tarmac
            TrackId.METRO_TUNNEL -> floatArrayOf(0.16f, 0.18f, 0.22f)     // subterranean reinforced concrete road
            TrackId.CORAL_BEACH -> floatArrayOf(0.28f, 0.29f, 0.31f)      // sun-warmed coastal promenade tarmac
        }
        val asphaltB = floatArrayOf(
            (asphaltA[0] + 0.025f).coerceAtMost(1f),
            (asphaltA[1] + 0.025f).coerceAtMost(1f),
            (asphaltA[2] + 0.028f).coerceAtMost(1f)
        )
        val apronCol = when (track.trackId) {
            TrackId.SOLAR_DESERT -> floatArrayOf(0.68f, 0.48f, 0.32f)
            TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.54f, 0.43f, 0.31f)  // warm sun-baked mountain shoulder
            TrackId.CANYON_RUN -> floatArrayOf(0.62f, 0.39f, 0.25f)
            TrackId.REDLINE_GORGE -> floatArrayOf(0.84f, 0.88f, 0.94f)   // crisp alpine snowbanks
            TrackId.ALPINE_SNOW -> floatArrayOf(0.86f, 0.90f, 0.96f)     // fresh snowfield banks
            TrackId.NEON_BAY -> floatArrayOf(0.28f, 0.31f, 0.32f)        // refined coastal concrete & plaza turf
            TrackId.SUNSET_SUBURBS -> floatArrayOf(0.26f, 0.36f, 0.22f)  // trimmed residential lawns
            TrackId.SKY_BRIDGE -> floatArrayOf(0.20f, 0.30f, 0.24f)
            TrackId.SAKURA_PASS -> floatArrayOf(0.24f, 0.30f, 0.22f)     // natural mossy mountain earth (zero pink wash!)
            TrackId.EMERALD_JUNGLE -> floatArrayOf(0.16f, 0.28f, 0.15f)  // deep mossy jungle floor
            TrackId.REDWOOD_FOREST -> floatArrayOf(0.19f, 0.28f, 0.16f)  // mossy pine needle forest floor
            TrackId.CONTAINER_PORT -> floatArrayOf(0.32f, 0.34f, 0.37f)  // industrial port concrete yard
            TrackId.CORAL_BEACH -> floatArrayOf(0.92f, 0.80f, 0.56f)     // warm golden tropical beach sand
            else -> floatArrayOf(0.20f, 0.24f, 0.28f)
        }
        // Carve clean open corridors in the main-road embankment around ALL branch ramps & main tunnel mouths
        val tunnelCutL = BooleanArray(count)
        val tunnelCutR = BooleanArray(count)
        for (br in track.branches) {
            val lo = (br.entryIdx - 10).coerceAtLeast(0)
            val hi = (br.exitIdx + 10).coerceAtMost(count - 1)
            for (idx in lo..hi) {
                if (br.sideSign < 0) tunnelCutL[idx] = true else tunnelCutR[idx] = true
            }
        }
        for (tz in track.tunnelZones) {
            for (idx in (tz.startIdx - 4)..(tz.startIdx + 2)) {
                if (idx in 0 until count) { tunnelCutL[idx] = true; tunnelCutR[idx] = true }
            }
            for (idx in (tz.endIdx - 2)..(tz.endIdx + 4)) {
                if (idx in 0 until count) { tunnelCutL[idx] = true; tunnelCutR[idx] = true }
            }
        }
        fun flatRightOf(s: TrackSample): Vec3 {
            val f = Vec3(s.right.x, 0f, s.right.z)
            return if (f.length() > 1e-4f) f.normalized() else Vec3(1f, 0f, 0f)
        }
        fun clearEmbankmentOuter(p: Vec3, ownerIdx: Int, excludeBranch: BranchRoute? = null): Boolean {
            val mainReq2 = (hw + 4.2f) * (hw + 4.2f)
            for (k in 0 until count step 2) {
                val dk = kotlin.math.abs(k - ownerIdx)
                val wrapDk = kotlin.math.min(dk, count - dk)
                if (wrapDk < 14) continue
                val mp = pts[k].pos
                val dx = p.x - mp.x
                val dz = p.z - mp.z
                if (dx * dx + dz * dz < mainReq2 && kotlin.math.abs(p.y - mp.y) < 24f) return false
            }
            for (br in track.branches) {
                if (br === excludeBranch) continue
                val pad = if (br.kind == BranchKind.UNDERGROUND_TUNNEL) 6.5f else 4.5f
                val bReq2 = (br.roadHalfWidth + pad) * (br.roadHalfWidth + pad)
                val maxY = if (br.kind == BranchKind.UNDERGROUND_TUNNEL) 28f else 20f
                for (bpS in br.samples) {
                    val bp = bpS.pos
                    val dx = p.x - bp.x
                    val dz = p.z - bp.z
                    if (dx * dx + dz * dz < bReq2 && kotlin.math.abs(p.y - bp.y) < maxY) return false
                }
            }
            return true
        }
        val concrete = when (track.trackId) {
            TrackId.SOLAR_DESERT -> floatArrayOf(0.78f, 0.62f, 0.42f)     // carved desert sandstone curb
            TrackId.CANYON_RUN -> floatArrayOf(0.70f, 0.42f, 0.28f)       // red-rock canyon stone plinth
            TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.68f, 0.62f, 0.52f)   // warm sierra granite barrier base
            TrackId.ALPINE_SNOW -> floatArrayOf(0.86f, 0.90f, 0.96f)      // crisp alpine snow-white barrier
            TrackId.REDLINE_GORGE -> floatArrayOf(0.80f, 0.85f, 0.92f)    // icy ridge concrete jersey wall
            TrackId.SAKURA_PASS -> floatArrayOf(0.32f, 0.30f, 0.33f)      // dark volcanic Japanese stone wall
            TrackId.SUNSET_SUBURBS -> floatArrayOf(0.86f, 0.82f, 0.75f)   // cream residential sidewalk curb
            TrackId.EMERALD_JUNGLE -> floatArrayOf(0.30f, 0.40f, 0.26f)   // mossy weathered jungle stone wall
            TrackId.REDWOOD_FOREST -> floatArrayOf(0.42f, 0.34f, 0.26f)   // mossy stone forest parkway curb
            TrackId.CONTAINER_PORT -> floatArrayOf(0.34f, 0.35f, 0.37f)   // heavy industrial dock concrete
            TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.28f, 0.30f, 0.35f)   // wet slate harbor seawall
            TrackId.SKY_BRIDGE -> floatArrayOf(0.76f, 0.80f, 0.86f)       // sleek aerodynamic viaduct concrete
            TrackId.STORM_COAST -> floatArrayOf(0.36f, 0.40f, 0.46f)      // weathered coastal sea-wall
            TrackId.METRO_TUNNEL -> floatArrayOf(0.24f, 0.27f, 0.33f)     // dark subway concrete plinth
            TrackId.NEON_BAY -> floatArrayOf(0.22f, 0.24f, 0.30f)         // sleek midnight urban barrier base
            TrackId.CORAL_BEACH -> floatArrayOf(0.86f, 0.72f, 0.48f)      // weathered timber boardwalk & sandstone curb
        }
        val steelPost = when (track.trackId) {
            TrackId.SAKURA_PASS -> floatArrayOf(0.78f, 0.16f, 0.16f)      // signature vermilion torii-red mountain rail
            TrackId.SUNSET_SUBURBS -> floatArrayOf(0.74f, 0.71f, 0.65f)   // calm cream neighborhood garden rail
            TrackId.ALPINE_SNOW -> floatArrayOf(0.92f, 0.44f, 0.14f)      // high-contrast alpine safety orange rail
            TrackId.REDLINE_GORGE -> floatArrayOf(0.84f, 0.20f, 0.24f)    // alpine motorsport crimson rail
            TrackId.REDWOOD_FOREST -> floatArrayOf(0.48f, 0.30f, 0.16f)   // warm cedar timber guardrail
            TrackId.EMERALD_JUNGLE -> floatArrayOf(0.56f, 0.46f, 0.24f)   // weathered bamboo-bronze rail
            TrackId.SOLAR_DESERT -> floatArrayOf(0.86f, 0.66f, 0.28f)     // sunlit golden desert rail
            TrackId.CANYON_RUN -> floatArrayOf(0.76f, 0.40f, 0.22f)       // canyon ochre steel rail
            TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.78f, 0.62f, 0.36f)   // golden sierra guardrail
            TrackId.CONTAINER_PORT -> floatArrayOf(0.90f, 0.72f, 0.12f)   // industrial hazard yellow rail
            TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.82f, 0.34f, 0.16f)   // dockyard rust-orange rail
            TrackId.SKY_BRIDGE -> floatArrayOf(0.86f, 0.90f, 0.96f)       // sleek white suspension bridge rail
            TrackId.STORM_COAST -> floatArrayOf(0.72f, 0.78f, 0.84f)      // storm-reflective brushed steel rail
            TrackId.METRO_TUNNEL -> floatArrayOf(0.16f, 0.78f, 0.94f)     // luminous cyan subway guide rail
            TrackId.NEON_BAY -> floatArrayOf(0.28f, 0.86f, 0.96f)         // electric cyan urban expressway rail
            TrackId.CORAL_BEACH -> floatArrayOf(0.94f, 0.96f, 0.98f)      // crisp white coastal boardwalk rail
        }
        val railEmissive = when (track.trackId) {
            TrackId.NEON_BAY, TrackId.METRO_TUNNEL -> 0.55f
            else -> -1.04f
        }
        val centerCol = when (track.trackId) {
            TrackId.NEON_BAY -> floatArrayOf(0.12f, 0.92f, 1.0f)
            TrackId.METRO_TUNNEL -> floatArrayOf(0.24f, 0.88f, 1.0f)
            TrackId.SOLAR_DESERT -> floatArrayOf(0.96f, 0.76f, 0.22f)
            TrackId.CANYON_RUN -> floatArrayOf(0.95f, 0.52f, 0.20f)
            TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.94f, 0.62f, 0.18f)
            TrackId.SKY_BRIDGE -> floatArrayOf(0.46f, 0.82f, 1.0f)
            TrackId.STORM_COAST -> floatArrayOf(0.96f, 0.88f, 0.24f)
            TrackId.REDLINE_GORGE -> floatArrayOf(0.92f, 0.22f, 0.24f)
            TrackId.SAKURA_PASS -> floatArrayOf(0.94f, 0.28f, 0.24f)
            TrackId.EMERALD_JUNGLE -> floatArrayOf(0.76f, 0.90f, 0.28f)
            TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.92f, 0.74f, 0.26f)
            TrackId.ALPINE_SNOW -> floatArrayOf(0.28f, 0.72f, 0.98f)
            TrackId.REDWOOD_FOREST -> floatArrayOf(0.90f, 0.70f, 0.34f)
            TrackId.CONTAINER_PORT -> floatArrayOf(0.96f, 0.82f, 0.14f)
            TrackId.SUNSET_SUBURBS -> floatArrayOf(0.92f, 0.92f, 0.94f)
            TrackId.CORAL_BEACH -> floatArrayOf(0.08f, 0.84f, 0.94f)      // bright turquoise exit lane stripe
        }
        val edgeCol = when (track.trackId) {
            TrackId.ALPINE_SNOW -> floatArrayOf(0.95f, 0.48f, 0.18f)
            TrackId.SOLAR_DESERT -> floatArrayOf(0.96f, 0.88f, 0.68f)
            TrackId.CONTAINER_PORT, TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.95f, 0.78f, 0.16f)
            TrackId.NEON_BAY -> floatArrayOf(0.96f, 0.28f, 0.72f)
            else -> floatArrayOf(0.86f, 0.88f, 0.90f)
        }
        val centerEmissive = when (track.trackId) {
            TrackId.NEON_BAY, TrackId.METRO_TUNNEL -> 0.78f
            TrackId.SKY_BRIDGE -> 0.32f
            else -> 0.05f
        }
        val curbRed = floatArrayOf(0.82f, 0.16f, 0.16f)
        val curbWhite = floatArrayOf(0.92f, 0.93f, 0.96f)
        val lampWarm = floatArrayOf(1.0f, 0.88f, 0.62f)

        for (i in 0 until count) {
            val a = pts[i]
            val b = pts[(i + 1) % count]
            val col = if (i % 2 == 0) asphaltA else asphaltB

            val inJumpGap = track.jumpGapAtIndex(i)
            if (inJumpGap != null) {
                // Real sunken concrete/gravel floor below broken-bridge gap with climb-out ramp on far edge!
                val dropDepth = 4.2f
                val isLastGapSeg = (i == inJumpGap.endIdx - 1)
                val dropA = dropDepth
                val dropB = if (isLastGapSeg) 0f else dropDepth
                val lowAL = a.pos - a.right * hw - a.up * dropA
                val lowAR = a.pos + a.right * hw - a.up * dropA
                val lowBL = b.pos - b.right * hw - b.up * dropB
                val lowBR = b.pos + b.right * hw - b.up * dropB
                val lowCol = if (isLastGapSeg) floatArrayOf(0.46f, 0.44f, 0.36f) else floatArrayOf(0.32f, 0.30f, 0.27f)
                acc.quad(lowAL, lowAR, lowBR, lowBL, lowCol[0], lowCol[1], lowCol[2], 1f, emissive = -0.32f, customNormal = a.up)
                // Low retaining curbs along the sunken recovery bed
                val curbH = 1.6f
                acc.quad(lowAL, lowBL, lowBL + b.up * curbH, lowAL + a.up * curbH, 0.28f, 0.30f, 0.34f, 1f, -1.04f, a.right)
                acc.quad(lowAR, lowAR + a.up * curbH, lowBR + b.up * curbH, lowBR, 0.28f, 0.30f, 0.34f, 1f, -1.04f, a.right * -1f)
                // Glowing warning beacons on the sheared upper bridge edges!
                if (i == inJumpGap.startIdx || i == inJumpGap.endIdx - 1) {
                    val edgeP = if (i == inJumpGap.startIdx) a else b
                    val beaconCol = if (i == inJumpGap.startIdx) floatArrayOf(1.0f, 0.34f, 0.12f) else floatArrayOf(0.10f, 0.94f, 0.62f)
                    for (side in listOf(-1f, 1f)) {
                        val bp = edgeP.pos + edgeP.right * (side * (hw - 0.8f)) + edgeP.up * 1.4f
                        addOrientedBox(acc, bp, edgeP.right, edgeP.forward, 0.9f, 2.8f, 0.9f, floatArrayOf(0.18f, 0.22f, 0.28f), -0.99f)
                        addOrientedBox(acc, bp + edgeP.up * 1.6f, edgeP.right, edgeP.forward, 1.35f, 0.85f, 1.35f, beaconCol, 1.0f)
                    }
                }
                continue
            }

            val rampZone = track.launchRampAtIndex(i)
            val rampLiftA = if (rampZone != null) {
                val span = (rampZone.startIdx - rampZone.launchRampIdx).coerceAtLeast(1).toFloat()
                val t = ((i - rampZone.launchRampIdx).toFloat() / span).coerceIn(0f, 1f)
                t * t * rampZone.rampHeight
            } else 0f
            val rampLiftB = if (rampZone != null) {
                val span = (rampZone.startIdx - rampZone.launchRampIdx).coerceAtLeast(1).toFloat()
                val t = (((i + 1) - rampZone.launchRampIdx).toFloat() / span).coerceIn(0f, 1f)
                t * t * rampZone.rampHeight
            } else 0f
            val aDeckPos = a.pos + a.up * rampLiftA
            val bDeckPos = b.pos + b.up * rampLiftB

            val aL = aDeckPos - a.right * hw
            val aR = aDeckPos + a.right * hw
            val bL = bDeckPos - b.right * hw
            val bR = bDeckPos + b.right * hw
            if (rampZone != null) {
                // Bright yellow/orange caution stunt launch ramp with glowing takeoff chevrons!
                val rc = if (i % 2 == 0) floatArrayOf(0.95f, 0.68f, 0.14f) else floatArrayOf(0.24f, 0.26f, 0.30f)
                acc.quad(aL, aR, bR, bL, rc[0], rc[1], rc[2], 1f, emissive = if (i % 2 == 0) 0.42f else -0.35f, customNormal = a.up)
                // Steel support trusses beneath ramp lip
                acc.quad(aL, bL, b.pos - b.right * hw, a.pos - a.right * hw, 0.28f, 0.30f, 0.34f, 1f, -1.04f, a.right * -1f)
                acc.quad(aR, a.pos + a.right * hw, b.pos + b.right * hw, bR, 0.28f, 0.30f, 0.34f, 1f, -1.04f, a.right)
                continue
            }
            // Procedural wet asphalt shader tag (-0.38f wet rain, -0.28f damp night city)
            val segFrac = i.toFloat() / count.coerceAtLeast(1)
            val isCoralBeachSand = CoralBeachWaterSpec.isBeachProgress(track.trackId, segFrac) && !a.onBridge
            if (isCoralBeachSand) {
                val drySandR = if (i % 2 == 0) 0.91f else 0.88f
                val drySandG = if (i % 2 == 0) 0.79f else 0.76f
                val drySandB = if (i % 2 == 0) 0.56f else 0.53f
                val wetSandX = hw * CoralBeachWaterSpec.WATER_EDGE_NORM
                val aWetEdge = aDeckPos + a.right * wetSandX
                val bWetEdge = bDeckPos + b.right * wetSandX
                // Golden dry sand racing surface (left -> shoreline edge)
                acc.quad(aL, aWetEdge, bWetEdge, bL, drySandR, drySandG, drySandB, 1f, emissive = -0.22f, customNormal = a.up)
                // Damp darker golden sand transition band right before the turquoise surf
                val foamW = 1.15f
                val aFoam = aDeckPos + a.right * (wetSandX + foamW)
                val bFoam = bDeckPos + b.right * (wetSandX + foamW)
                acc.quad(aWetEdge, aFoam, bFoam, bWetEdge, 0.94f, 0.98f, 1.0f, 0.95f, emissive = 0.18f, customNormal = a.up)
                // Translucent shallow turquoise water covering the right shoreline lane + stretching into the lagoon
                val lagoonOuterX = hw + 38f
                val aLagoon = aDeckPos + a.right * lagoonOuterX - a.up * 0.08f
                val bLagoon = bDeckPos + b.right * lagoonOuterX - b.up * 0.08f
                acc.quad(aFoam + a.up * 0.02f, aLagoon, bLagoon, bFoam + b.up * 0.02f, 0.06f, 0.72f, 0.84f, 0.88f, emissive = -0.18f, customNormal = a.up)
                // Bright turquoise/white exit corridor guide stripe steering drivers smoothly off the water edge!
                if (i % 2 == 0) {
                    val exC = hw * CoralBeachWaterSpec.EXIT_LANE_CENTER_NORM
                    val ew = 0.34f
                    acc.quad(
                        aDeckPos + a.right * (exC - ew) + a.up * 0.04f,
                        aDeckPos + a.right * (exC + ew) + a.up * 0.04f,
                        bDeckPos + b.right * (exC + ew) + b.up * 0.04f,
                        bDeckPos + b.right * (exC - ew) + b.up * 0.04f,
                        0.08f, 0.92f, 0.96f, 1f, emissive = 0.42f, customNormal = a.up
                    )
                }
                // Warm wooden beach boardwalk plank trim on the inland (-left) edge
                acc.quad(
                    aL - a.right * 2.8f + a.up * 0.08f,
                    aL + a.up * 0.08f,
                    bL + b.up * 0.08f,
                    bL - b.right * 2.8f + b.up * 0.08f,
                    0.62f, 0.44f, 0.26f, 1f, emissive = -0.35f, customNormal = a.up
                )
            } else {
                acc.quad(aL, aR, bR, bL, col[0], col[1], col[2], 1f, emissive = if (isWet) -0.42f else -0.30f, customNormal = a.up)
            }
            // Glowing emerald landing chevron right after a broken-bridge gap!
            if (track.jumpGapZones.any { i == it.endIdx }) {
                acc.quad(aL + a.up * 0.05f, aR + a.up * 0.05f, bR + b.up * 0.05f, bL + b.up * 0.05f, 0.12f, 0.92f, 0.64f, 1f, emissive = 0.65f, customNormal = a.up)
            }

            // World-themed road edge solid shoulder lines
            val edgeW = 0.18f
            val edgeOff = 0.48f
            for (side in listOf(-1f, 1f)) {
                val xIn = side * (hw - edgeOff - edgeW)
                val xOut = side * (hw - edgeOff)
                acc.quad(
                    a.pos + a.right * xIn + a.up * 0.025f,
                    a.pos + a.right * xOut + a.up * 0.025f,
                    b.pos + b.right * xOut + b.up * 0.025f,
                    b.pos + b.right * xIn + b.up * 0.025f,
                    edgeCol[0], edgeCol[1], edgeCol[2], 1f, emissive = if (track.trackId == TrackId.NEON_BAY) 0.45f else 0.06f, customNormal = a.up
                )
            }

            // Realistic broken white highway lane lines (3 clean lanes)
            if (i % 3 != 0 && track.trackId != TrackId.SUNSET_SUBURBS) {
                for (laneX in listOf(-hw * 0.33f, hw * 0.33f)) {
                    val mw = 0.08f
                    acc.quad(
                        a.pos + a.right * (laneX - mw) + a.up * 0.025f,
                        a.pos + a.right * (laneX + mw) + a.up * 0.025f,
                        b.pos + b.right * (laneX + mw) + b.up * 0.025f,
                        b.pos + b.right * (laneX - mw) + b.up * 0.025f,
                        0.76f, 0.78f, 0.82f, 1f, emissive = 0.04f, customNormal = a.up
                    )
                }
            }

            // World-specific center line style (residential dashed white, touge alternating red/white,
            // hazard yellow/black port, glowing cyan metro/neon, twin solid desert/mountain)
            when (track.trackId) {
                TrackId.SUNSET_SUBURBS -> {
                    // Single crisp dashed white neighborhood street centerline + zebra crosswalks
                    if (i % 2 == 0) {
                        val mw = 0.14f
                        acc.quad(
                            a.pos - a.right * mw + a.up * 0.026f,
                            a.pos + a.right * mw + a.up * 0.026f,
                            b.pos + b.right * mw + b.up * 0.026f,
                            b.pos - b.right * mw + b.up * 0.026f,
                            0.92f, 0.92f, 0.94f, 1f, emissive = 0.04f, customNormal = a.up
                        )
                    }
                    if (i > 12 && i % 44 == 0 && !a.onBridge && !a.inTunnel) {
                        val midFwd = (b.pos - a.pos).normalized()
                        val stripes = 9
                        val sw = (hw * 1.72f) / stripes
                        for (st in 0 until stripes step 2) {
                            val x0 = -hw * 0.86f + st * sw
                            val x1 = x0 + sw * 0.72f
                            acc.quad(
                                a.pos + a.right * x0 + a.up * 0.032f,
                                a.pos + a.right * x1 + a.up * 0.032f,
                                a.pos + a.right * x1 + midFwd * 2.8f + a.up * 0.032f,
                                a.pos + a.right * x0 + midFwd * 2.8f + a.up * 0.032f,
                                0.94f, 0.94f, 0.96f, 1f, emissive = 0.05f, customNormal = a.up
                            )
                        }
                    }
                }
                TrackId.SAKURA_PASS -> {
                    // Alternating vermilion/white mountain touge hairpin centerline
                    val mw = 0.13f
                    val useRed = (i % 2 == 0)
                    val cr = if (useRed) 0.92f else 0.94f
                    val cg = if (useRed) 0.22f else 0.93f
                    val cb = if (useRed) 0.20f else 0.92f
                    acc.quad(
                        a.pos - a.right * mw + a.up * 0.026f,
                        a.pos + a.right * mw + a.up * 0.026f,
                        b.pos + b.right * mw + b.up * 0.026f,
                        b.pos - b.right * mw + b.up * 0.026f,
                        cr, cg, cb, 1f, emissive = 0.06f, customNormal = a.up
                    )
                }
                TrackId.CONTAINER_PORT, TrackId.METRO_TUNNEL, TrackId.STORM_COAST -> {
                    // High-contrast dashed industrial / subway / storm centerline
                    if (i % 2 == 0) {
                        val mw = 0.15f
                        acc.quad(
                            a.pos - a.right * mw + a.up * 0.026f,
                            a.pos + a.right * mw + a.up * 0.026f,
                            b.pos + b.right * mw + b.up * 0.026f,
                            b.pos - b.right * mw + b.up * 0.026f,
                            centerCol[0], centerCol[1], centerCol[2], 1f, emissive = centerEmissive, customNormal = a.up
                        )
                    }
                }
                else -> {
                    // Twin solid world-colored highway center stripes
                    val sep = 0.18f
                    val mw = 0.07f
                    for (side in listOf(-sep, sep)) {
                        acc.quad(
                            a.pos + a.right * (side - mw) + a.up * 0.025f,
                            a.pos + a.right * (side + mw) + a.up * 0.025f,
                            b.pos + b.right * (side + mw) + b.up * 0.025f,
                            b.pos + b.right * (side - mw) + b.up * 0.025f,
                            centerCol[0], centerCol[1], centerCol[2], 1f, emissive = centerEmissive, customNormal = a.up
                        )
                    }
                }
            }

            // Crisp realistic Start / Finish checkered strip (thin 2-row racing grid, zero blinding blocks!)
            if (i == 0) {
                val cells = 16
                val cw = (hw * 2f) / cells
                val midPos = (a.pos + b.pos) * 0.5f
                val midRight = (a.right + b.right).normalized()
                val midFwd = (b.pos - a.pos).normalized()
                val rowDepth = 0.72f
                for (row in 0..1) {
                    val f0 = row * rowDepth
                    val f1 = f0 + rowDepth
                    for (c in 0 until cells) {
                        val x0 = -hw + c * cw
                        val x1 = x0 + cw
                        val white = (c + row) % 2 == 0
                        val cr = if (white) 0.86f else 0.10f
                        val cg = if (white) 0.87f else 0.11f
                        val cb = if (white) 0.89f else 0.12f
                        acc.quad(
                            a.pos + a.right * x0 + midFwd * f0 + a.up * 0.035f,
                            a.pos + a.right * x1 + midFwd * f0 + a.up * 0.035f,
                            a.pos + midRight * x1 + midFwd * f1 + a.up * 0.035f,
                            a.pos + midRight * x0 + midFwd * f1 + a.up * 0.035f,
                            cr, cg, cb, 1f, emissive = 0.02f, customNormal = a.up
                        )
                    }
                }
                // Crisp white start box line just behind checkered strip
                acc.quad(
                    midPos - midRight * (hw - 0.5f) - midFwd * 0.4f + a.up * 0.03f,
                    midPos + midRight * (hw - 0.5f) - midFwd * 0.4f + a.up * 0.03f,
                    midPos + midRight * (hw - 0.5f) - midFwd * 0.12f + a.up * 0.03f,
                    midPos - midRight * (hw - 0.5f) - midFwd * 0.12f + a.up * 0.03f,
                    0.88f, 0.89f, 0.91f, 1f, emissive = 0.03f, customNormal = a.up
                )
            }

            // Realistic galvanized steel W-beam highway guardrail + concrete base + posts (matches ref screenshots!)
            val railH = if (a.onBridge) 1.24f else 0.94f
            val curbW = 0.78f
            val isCorner = kotlin.math.abs(a.curvature) > 0.22f
            val stripeWhite = (i % 2 == 0)

            // Guardrails (open ONLY at shortcut exit mouth or cliffside ravine)
            val openLeft = (a.shortcutSide == -1) || (a.ravineSide == -1)
            val openRight = (a.shortcutSide == 1) || (a.ravineSide == 1)
            if (!openLeft) {
                // World-themed lower plinth
                acc.quad(aL, aL + a.up * 0.36f, bL + b.up * 0.36f, bL, concrete[0], concrete[1], concrete[2], 1f, -1.25f, a.right)
                // World-themed upper guardrail
                acc.quad(aL + a.up * 0.46f, aL + a.up * railH, bL + b.up * railH, bL + b.up * 0.46f, steelPost[0], steelPost[1], steelPost[2], 1f, railEmissive, a.right)
                acc.quad(aL - a.right * 0.26f + a.up * railH, aL + a.up * railH, bL + b.up * railH, bL - b.right * 0.26f + b.up * railH, (steelPost[0] * 1.08f).coerceAtMost(1f), (steelPost[1] * 1.08f).coerceAtMost(1f), (steelPost[2] * 1.08f).coerceAtMost(1f), 1f, railEmissive, a.up)
                if (i % 2 == 0) {
                    addOrientedBox(acc, aL - a.right * 0.14f + a.up * (railH * 0.5f), a.right, a.forward, 0.16f, railH, 0.18f, concrete, -1.04f)
                }
            }
            if (!openRight) {
                acc.quad(aR, bR, bR + b.up * 0.36f, aR + a.up * 0.36f, concrete[0], concrete[1], concrete[2], 1f, -1.25f, a.right * -1f)
                acc.quad(aR + a.up * 0.46f, bR + b.up * 0.46f, bR + b.up * railH, aR + a.up * railH, steelPost[0], steelPost[1], steelPost[2], 1f, railEmissive, a.right * -1f)
                acc.quad(aR + a.up * railH, aR + a.right * 0.26f + a.up * railH, bR + b.right * 0.26f + b.up * railH, bR + b.up * railH, (steelPost[0] * 1.08f).coerceAtMost(1f), (steelPost[1] * 1.08f).coerceAtMost(1f), (steelPost[2] * 1.08f).coerceAtMost(1f), 1f, railEmissive, a.up)
                if (i % 2 == 0) {
                    addOrientedBox(acc, aR + a.right * 0.14f + a.up * (railH * 0.5f), a.right, a.forward, 0.16f, railH, 0.18f, concrete, -1.04f)
                }
            }

            // Raised double-road median divider splitting the highway into twin carriageways (skip exact transition sample to prevent slivers)
            if (a.inDoubleRoad && b.inDoubleRoad && !a.onBridge && !b.onBridge) {
                val medHalf = TrackGeometry.DOUBLE_ROAD_MEDIAN_HALF_WIDTH
                val medH = 0.72f
                val mL = -medHalf; val mR = medHalf
                acc.quad(a.pos + a.right * mL, a.pos + a.right * mL + a.up * medH, b.pos + b.right * mL + b.up * medH, b.pos + b.right * mL, 0.34f, 0.36f, 0.40f, 1f, -1.25f, a.right * -1f)
                acc.quad(a.pos + a.right * mR, b.pos + b.right * mR, b.pos + b.right * mR + b.up * medH, a.pos + a.right * mR + a.up * medH, 0.34f, 0.36f, 0.40f, 1f, -1.25f, a.right)
                acc.quad(a.pos + a.right * mL + a.up * medH, a.pos + a.right * mR + a.up * medH, b.pos + b.right * mR + b.up * medH, b.pos + b.right * mL + b.up * medH, 0.14f, 0.28f, 0.16f, 1f, 0f, a.up)
                if (i % 3 == 0) {
                    val cBase = a.pos + a.up * medH
                    addOrientedBox(acc, cBase + a.up * 4.2f, a.right, a.forward, 0.24f, 8.4f, 0.24f, steelPost, -0.2f)
                    addOrientedBox(acc, cBase + a.up * 8.4f, a.right, a.forward, 4.4f, 0.18f, 0.20f, steelPost, -0.2f)
                    addOrientedBox(acc, cBase - a.right * 2.0f + a.up * 8.28f, a.right, a.forward, 0.72f, 0.16f, 0.34f, lampWarm, 1.0f)
                    addOrientedBox(acc, cBase + a.right * 2.0f + a.up * 8.28f, a.right, a.forward, 0.72f, 0.16f, 0.34f, lampWarm, 1.0f)
                }
                if (i % 2 == 0) {
                    val refl = if ((i / 2) % 2 == 0) floatArrayOf(1f, 0.76f, 0.14f) else floatArrayOf(0.95f, 0.96f, 1f)
                    addOrientedBox(acc, a.pos + a.up * (medH + 0.16f), a.right, a.forward, 0.22f, 0.22f, 0.45f, refl, 0.95f)
                }
            }

            // Realistic dashed white/amber highway exit striping at fork mouths (ZERO blinding cyan/green blocks!)
            if (a.shortcutSide != 0 && i % 2 == 0) {
                val sSign = a.shortcutSide.toFloat()
                val seamIn = sSign * (hw - 0.50f)
                val seamOut = sSign * (hw - 0.14f)
                acc.quad(
                    a.pos + a.right * seamIn + a.up * 0.03f,
                    a.pos + a.right * seamOut + a.up * 0.03f,
                    b.pos + b.right * seamOut + b.up * 0.03f,
                    b.pos + b.right * seamIn + b.up * 0.03f,
                    0.92f, 0.74f, 0.24f, 1f, emissive = 0.08f, customNormal = a.up
                )
            }

            // Dramatic cliffside drop-off rock wall on ravine edges!
            if (a.ravineSide != 0) {
                val rSign = a.ravineSide.toFloat()
                val edgeA = a.pos + a.right * (rSign * (hw + 0.9f))
                val edgeB = b.pos + b.right * (rSign * (hw + 0.9f))
                val dropY = 38f
                acc.quad(
                    edgeA, edgeA - a.up * dropY + a.right * (rSign * 6f),
                    edgeB - b.up * dropY + b.right * (rSign * 6f), edgeB,
                    0.34f, 0.24f, 0.18f, 1f, -1.28f, a.right * rSign
                )
                if (i % 2 == 0) {
                    val lipPos = a.pos + a.right * (rSign * (hw + 0.25f)) + a.up * 0.22f
                    addOrientedBox(acc, lipPos, a.right, a.forward, 0.22f, 0.36f, 0.55f, floatArrayOf(1.0f, 0.25f, 0.18f), 0.95f)
                }
            }

            // Alternating red/white apex rumble curbs in corners, subtle grey curb elsewhere
            val curbColL = if (isCorner && a.curvature > 0f) (if (stripeWhite) curbRed else curbWhite) else floatArrayOf(0.24f, 0.26f, 0.30f)
            val curbColR = if (isCorner && a.curvature < 0f) (if (stripeWhite) curbRed else curbWhite) else floatArrayOf(0.24f, 0.26f, 0.30f)
            acc.quad(aL, aL + a.right * curbW + a.up * 0.04f, bL + b.right * curbW + a.up * 0.04f, bL, curbColL[0], curbColL[1], curbColL[2], 1f, 0f, a.up)
            acc.quad(aR - a.right * curbW + a.up * 0.04f, aR, bR, bR - b.right * curbW + a.up * 0.04f, curbColR[0], curbColR[1], curbColR[2], 1f, 0f, a.up)

            // Small corner reflector studs
            if (isCorner && i % 2 == 0) {
                val reflCol = floatArrayOf(1.0f, 0.68f, 0.14f)
                if (a.curvature > 0f) {
                    addOrientedBox(acc, aL + a.right * 0.08f + a.up * (railH * 0.65f), a.right, a.forward, 0.10f, 0.22f, 0.45f, reflCol, 0.9f)
                } else {
                    addOrientedBox(acc, aR - a.right * 0.08f + a.up * (railH * 0.65f), a.right, a.forward, 0.10f, 0.22f, 0.45f, reflCol, 0.9f)
                }
            }

            // Real 3D curved speed bumps (dos d'âne) are emitted smoothly after the main loop via CitySpeedBumpSpec.

            // Realistic highway steel streetlamp poles arcing over the road every 4 segments
            if (!a.inTunnel && !a.onBridge && i % 4 == 0) {
                val side = if ((i / 4) % 2 == 0) -1f else 1f
                val poleBase = a.pos + a.right * (side * (hw + 0.65f))
                val lampH = 8.4f
                addOrientedBox(acc, poleBase + a.up * (lampH * 0.5f), a.right, a.forward, 0.22f, lampH, 0.22f, steelPost, -0.2f)
                addOrientedBox(acc, poleBase - a.right * (side * 1.6f) + a.up * lampH, a.right, a.forward, 3.2f, 0.18f, 0.18f, steelPost, -0.2f)
                addOrientedBox(acc, poleBase - a.right * (side * 2.95f) + a.up * (lampH - 0.12f), a.right, a.forward, 0.85f, 0.16f, 0.36f, lampWarm, 1.0f)
            }

            // Under-bridge steel girder underside
            if (a.onBridge) {
                val deckDepth = 1.6f
                acc.quad(aL - a.up * deckDepth, aL, bL, bL - b.up * deckDepth, 0.18f, 0.21f, 0.26f, 1f, -1.04f, a.right * -1f)
                acc.quad(aR, aR - a.up * deckDepth, bR - b.up * deckDepth, bR, 0.18f, 0.21f, 0.26f, 1f, -1.04f, a.right)
                acc.quad(aR - a.up * deckDepth, aL - a.up * deckDepth, bL - b.up * deckDepth, bR - b.up * deckDepth, 0.12f, 0.14f, 0.19f, 1f, -1.04f, a.up * -1f)
            } else if (a.inTunnel) {
                // Solid concrete sidewalk ledges filling the full gap from road edge (±hw) to tunnel wall (±hw + 2.35f) + hazard curb striping!
                val ledgeW = 2.45f
                val curbH = 0.26f
                val hazardCol = if (i % 2 == 0) floatArrayOf(0.95f, 0.72f, 0.12f) else floatArrayOf(0.10f, 0.11f, 0.13f)
                val swTunnelCol = floatArrayOf(0.30f, 0.31f, 0.34f)
                acc.quad(aL - a.right * ledgeW + a.up * curbH, aL + a.up * curbH, bL + b.up * curbH, bL - b.right * ledgeW + b.up * curbH, swTunnelCol[0], swTunnelCol[1], swTunnelCol[2], 1f, -1.25f, a.up)
                acc.quad(aL, aL + a.up * curbH, bL + b.up * curbH, bL, hazardCol[0], hazardCol[1], hazardCol[2], 1f, if (i % 2 == 0) 0.18f else 0f, a.right)
                acc.quad(aR + a.up * curbH, aR + a.right * ledgeW + a.up * curbH, bR + b.right * ledgeW + b.up * curbH, bR + b.up * curbH, swTunnelCol[0], swTunnelCol[1], swTunnelCol[2], 1f, -1.25f, a.up)
                acc.quad(aR + a.up * curbH, aR, bR, bR + b.up * curbH, hazardCol[0], hazardCol[1], hazardCol[2], 1f, if (i % 2 == 0) 0.18f else 0f, a.right * -1f)
            } else {
                // Compact horizontal downward-sloped road embankment (NEVER tilted into sky on banked turns,
                // NEVER slices across neighboring lanes, branches, or tunnel mouths!)
                val swW = 3.2f
                val apronW = 9.0f
                val slopeDrop = -4.2f
                val swCol = floatArrayOf(0.24f, 0.25f, 0.28f)
                val aFlatR = flatRightOf(a)
                val bFlatR = flatRightOf(b)
                val cutL = tunnelCutL[i]
                val cutR = tunnelCutR[i]
                val aOuterL = aL - aFlatR * (swW + apronW) + Vec3(0f, slopeDrop, 0f)
                val bOuterL = bL - bFlatR * (swW + apronW) + Vec3(0f, slopeDrop, 0f)
                val aOuterR = aR + aFlatR * (swW + apronW) + Vec3(0f, slopeDrop, 0f)
                val bOuterR = bR + bFlatR * (swW + apronW) + Vec3(0f, slopeDrop, 0f)
                val aMidL = (aL - aFlatR * swW + aOuterL) * 0.5f
                val aMidR = (aR + aFlatR * swW + aOuterR) * 0.5f
                if (a.shortcutSide != -1 && b.shortcutSide != -1) {
                    acc.quad(aL - aFlatR * swW - Vec3(0f, 0.08f, 0f), aL + a.up * 0.04f, bL + b.up * 0.04f, bL - bFlatR * swW - Vec3(0f, 0.08f, 0f), swCol[0], swCol[1], swCol[2], 1f, -1.25f, customNormal = Vec3(0f, 1f, 0f))
                    if (!cutL && clearEmbankmentOuter(aOuterL, i) && clearEmbankmentOuter(bOuterL, (i + 1) % count) && clearEmbankmentOuter(aMidL, i)) {
                        acc.quad(
                            aOuterL, aL - aFlatR * swW - Vec3(0f, 0.08f, 0f),
                            bL - bFlatR * swW - Vec3(0f, 0.08f, 0f), bOuterL,
                            apronCol[0], apronCol[1], apronCol[2], 1f, -1.28f, customNormal = (aFlatR * -0.45f + Vec3(0f, 0.9f, 0f)).normalized()
                        )
                    } else if (cutL) {
                        val edgeDrop = 4.2f
                        acc.quad(
                            aL - aFlatR * swW - Vec3(0f, edgeDrop, 0f), aL - aFlatR * swW - Vec3(0f, 0.08f, 0f),
                            bL - bFlatR * swW - Vec3(0f, 0.08f, 0f), bL - bFlatR * swW - Vec3(0f, edgeDrop, 0f),
                            0.32f, 0.34f, 0.38f, 1f, -1.25f, aFlatR * -1f
                        )
                    }
                }
                if (a.shortcutSide != 1 && b.shortcutSide != 1) {
                    acc.quad(aR + a.up * 0.04f, aR + aFlatR * swW - Vec3(0f, 0.08f, 0f), bR + bFlatR * swW - Vec3(0f, 0.08f, 0f), bR + b.up * 0.04f, swCol[0], swCol[1], swCol[2], 1f, -1.25f, customNormal = Vec3(0f, 1f, 0f))
                    if (!cutR && clearEmbankmentOuter(aOuterR, i) && clearEmbankmentOuter(bOuterR, (i + 1) % count) && clearEmbankmentOuter(aMidR, i)) {
                        acc.quad(
                            aR + aFlatR * swW - Vec3(0f, 0.08f, 0f), aOuterR,
                            bOuterR, bR + bFlatR * swW - Vec3(0f, 0.08f, 0f),
                            apronCol[0], apronCol[1], apronCol[2], 1f, -1.28f, customNormal = (aFlatR * 0.45f + Vec3(0f, 0.9f, 0f)).normalized()
                        )
                    } else if (cutR) {
                        val edgeDrop = 4.2f
                        acc.quad(
                            aR + aFlatR * swW - Vec3(0f, 0.08f, 0f), aR + aFlatR * swW - Vec3(0f, edgeDrop, 0f),
                            bR + bFlatR * swW - Vec3(0f, edgeDrop, 0f), bR + bFlatR * swW - Vec3(0f, 0.08f, 0f),
                            0.32f, 0.34f, 0.38f, 1f, -1.25f, aFlatR
                        )
                    }
                }
            }
        }

        // --- RENDER ALL PHYSICALLY SEPARATE DIVERGING BRANCH ROUTES ---
        for (br in track.branches) {
            val bPts = br.samples
            val bhw = br.roadHalfWidth
            val bCol = when (br.kind) {
                BranchKind.UNDERGROUND_TUNNEL -> floatArrayOf(0.16f, 0.17f, 0.19f)
                BranchKind.ELEVATED_BYPASS -> floatArrayOf(0.21f, 0.22f, 0.24f)
                BranchKind.SHORTCUT_CHORD -> floatArrayOf(0.19f, 0.20f, 0.22f)
                BranchKind.CANYON_CUT -> floatArrayOf(0.54f, 0.34f, 0.21f)
                BranchKind.JUMP_RAMP -> floatArrayOf(0.22f, 0.24f, 0.27f)
                BranchKind.SPLIT_HIGHWAY -> floatArrayOf(0.18f, 0.19f, 0.21f)
            }
            val bCenterCol = when (br.kind) {
                BranchKind.CANYON_CUT -> floatArrayOf(0.76f, 0.56f, 0.34f)
                BranchKind.SPLIT_HIGHWAY, BranchKind.ELEVATED_BYPASS -> floatArrayOf(0.84f, 0.66f, 0.22f)
                BranchKind.JUMP_RAMP -> floatArrayOf(0.90f, 0.68f, 0.18f)
                else -> floatArrayOf(0.82f, 0.84f, 0.86f)
            }
            val bEdgeCol = when (br.kind) {
                BranchKind.CANYON_CUT -> floatArrayOf(0.66f, 0.44f, 0.26f)
                else -> floatArrayOf(0.82f, 0.84f, 0.86f)
            }
            val bWallCol = when (br.kind) {
                BranchKind.CANYON_CUT -> floatArrayOf(0.48f, 0.30f, 0.18f)
                BranchKind.SPLIT_HIGHWAY, BranchKind.ELEVATED_BYPASS -> floatArrayOf(0.54f, 0.58f, 0.64f)
                BranchKind.JUMP_RAMP -> floatArrayOf(0.46f, 0.50f, 0.56f)
                else -> floatArrayOf(0.48f, 0.50f, 0.54f)
            }
            val bRoadEmissive = if (br.kind == BranchKind.CANYON_CUT) -1.28f else -0.32f
            for (k in 0 until bPts.size - 1) {
                val a = bPts[k]
                val b = bPts[k + 1]
                val aL = a.pos - a.right * bhw
                val aR = a.pos + a.right * bhw
                val bL = b.pos - b.right * bhw
                val bR = b.pos + b.right * bhw
                acc.quad(aL, aR, bR, bL, bCol[0], bCol[1], bCol[2], 1f, emissive = bRoadEmissive, customNormal = a.up)

                // Realistic asphalt shoulder lines + centerline dashes (NO glowing neon cartoon edges!)
                if (k % 2 == 0) {
                    val centerW = if (br.kind == BranchKind.JUMP_RAMP) 0.24f else 0.09f
                    acc.quad(
                        a.pos - a.right * centerW + a.up * 0.025f, a.pos + a.right * centerW + a.up * 0.025f,
                        b.pos + b.right * centerW + b.up * 0.025f, b.pos - b.right * centerW + b.up * 0.025f,
                        bCenterCol[0], bCenterCol[1], bCenterCol[2], 1f, emissive = 0.04f, customNormal = a.up
                    )
                }
                val edgeStripe = 0.16f
                acc.quad(aL + a.right * 0.26f + a.up * 0.025f, aL + a.right * (0.26f + edgeStripe) + a.up * 0.025f, bL + b.right * (0.26f + edgeStripe) + b.up * 0.025f, bL + b.right * 0.26f + b.up * 0.025f, bEdgeCol[0], bEdgeCol[1], bEdgeCol[2], 1f, 0.04f, a.up)
                acc.quad(aR - a.right * (0.26f + edgeStripe) + a.up * 0.025f, aR - a.right * 0.26f + a.up * 0.025f, bR - b.right * 0.26f + b.up * 0.025f, bR - b.right * (0.26f + edgeStripe) + b.up * 0.025f, bEdgeCol[0], bEdgeCol[1], bEdgeCol[2], 1f, 0.04f, a.up)

                // Narrow horizontal downward-sloped shoulder under ground-level branches, skipped near fork/merge mouths & main road!
                val bFrac = k.toFloat() / (bPts.size - 1).coerceAtLeast(1)
                if (br.kind != BranchKind.ELEVATED_BYPASS && br.kind != BranchKind.UNDERGROUND_TUNNEL && br.kind != BranchKind.JUMP_RAMP) {
                    val skirtW = 4.6f
                    val bDrop = -2.2f
                    val baFlatR = flatRightOf(a)
                    val bbFlatR = flatRightOf(b)
                    val skipInner = bFrac < 0.16f || bFrac > 0.84f
                    val aSkL = aL - baFlatR * skirtW + Vec3(0f, bDrop, 0f)
                    val bSkL = bL - bbFlatR * skirtW + Vec3(0f, bDrop, 0f)
                    val aSkR = aR + baFlatR * skirtW + Vec3(0f, bDrop, 0f)
                    val bSkR = bR + bbFlatR * skirtW + Vec3(0f, bDrop, 0f)
                    val aSkMidL = (aL + aSkL) * 0.5f
                    val aSkMidR = (aR + aSkR) * 0.5f
                    if (!(skipInner && br.sideSign > 0) && clearEmbankmentOuter(aSkL, -999, br) && clearEmbankmentOuter(bSkL, -999, br) && clearEmbankmentOuter(aSkMidL, -999, br)) {
                        acc.quad(aSkL, aL - Vec3(0f, 0.08f, 0f), bL - Vec3(0f, 0.08f, 0f), bSkL, apronCol[0], apronCol[1], apronCol[2], 1f, -1.28f, (baFlatR * -0.45f + Vec3(0f, 0.9f, 0f)).normalized())
                    }
                    if (!(skipInner && br.sideSign < 0) && clearEmbankmentOuter(aSkR, -999, br) && clearEmbankmentOuter(bSkR, -999, br) && clearEmbankmentOuter(aSkMidR, -999, br)) {
                        acc.quad(aR - Vec3(0f, 0.08f, 0f), aSkR, bSkR, bR - Vec3(0f, 0.08f, 0f), apronCol[0], apronCol[1], apronCol[2], 1f, -1.28f, (baFlatR * 0.45f + Vec3(0f, 0.9f, 0f)).normalized())
                    }
                }

                // Galvanized steel guardrails / earthen berms (keep fork/merge mouths open AND never intrude onto main road lanes!)
                val openInner = (bFrac < 0.20f || bFrac > 0.80f)
                val wallH = if (br.kind == BranchKind.CANYON_CUT) 0.68f else 0.94f
                val wallEmissive = if (br.kind == BranchKind.CANYON_CUT) -1.28f else -1.04f
                fun wallClearsMain(p: Vec3): Boolean {
                    val minR = hw + 1.25f
                    val minR2 = minR * minR
                    for (m in pts) {
                        if (kotlin.math.abs(p.y - m.pos.y) > 4.5f) continue
                        val dx = p.x - m.pos.x
                        val dz = p.z - m.pos.z
                        if (dx * dx + dz * dz < minR2) return false
                    }
                    return true
                }
                val drawLeft = !(openInner && br.sideSign > 0) && wallClearsMain(aL) && wallClearsMain(bL)
                val drawRight = !(openInner && br.sideSign < 0) && wallClearsMain(aR) && wallClearsMain(bR)
                if (drawLeft) {
                    acc.quad(aL, aL + a.up * wallH, bL + b.up * wallH, bL, bWallCol[0], bWallCol[1], bWallCol[2], 1f, wallEmissive, a.right)
                }
                if (drawRight) {
                    acc.quad(aR, bR, bR + b.up * wallH, aR + a.up * wallH, bWallCol[0], bWallCol[1], bWallCol[2], 1f, wallEmissive, a.right * -1f)
                }

                // Solid full-span elevated bypass / jump ramp deck underside, abutment wing-walls & piers (thickened to eliminate seam gaps!)
                if (br.kind == BranchKind.ELEVATED_BYPASS || br.kind == BranchKind.JUMP_RAMP) {
                    val isApproach = bFrac < 0.22f || bFrac > 0.78f
                    val dH = if (isApproach) 5.2f else if (br.kind == BranchKind.JUMP_RAMP) 1.85f else 2.05f
                    val underCol = floatArrayOf(0.26f, 0.29f, 0.34f)
                    acc.quad(aL - a.up * dH, aL + a.up * 0.06f, bL + b.up * 0.06f, bL - b.up * dH, underCol[0], underCol[1], underCol[2], 1f, -1.25f, a.right * -1f)
                    acc.quad(aR + a.up * 0.06f, aR - a.up * dH, bR - b.up * dH, bR + b.up * 0.06f, underCol[0], underCol[1], underCol[2], 1f, -1.25f, a.right)
                    acc.quad(aR - a.up * dH, aL - a.up * dH, bL - b.up * dH, bR - b.up * dH, underCol[0] * 0.65f, underCol[1] * 0.65f, underCol[2] * 0.72f, 1f, -1.25f, a.up * -1f)
                    if (bFrac in 0.08f..0.92f && k % 4 == 0) {
                        addOrientedBox(acc, a.pos - a.up * 8.5f, a.right, a.forward, 2.4f, 16.0f, 2.4f, underCol, -1.25f)
                    }
                    // High-contrast golden guide chevrons flanking bridge ramp entrance so the driver clearly sees the route climbing!
                    if (bFrac < 0.22f && k % 2 == 0) {
                        val guideSide = if (br.sideSign > 0) 1f else -1f
                        addOrientedBox(acc, a.pos + a.right * (guideSide * (bhw - 0.14f)) + a.up * 1.45f, a.right, a.forward, 0.28f, 0.72f, 1.45f, floatArrayOf(1.0f, 0.80f, 0.12f), 0.95f)
                    }
                }
            }
        }

        // Real 3D curved consecutive speed bumps (dos d'âne): smooth sinusoidal arched humps across the full road!
        if (CitySpeedBumpSpec.isCityBumpTrack(track.trackId)) {
            val slices = 4
            val stripes = 6
            val totalW = hw * 1.94f
            val stripeW = totalW / stripes
            val yellowCol = floatArrayOf(1.0f, 0.80f, 0.08f)
            val darkCol = floatArrayOf(0.09f, 0.10f, 0.13f)
            var zoneStart = 0f
            while (zoneStart < track.totalLength) {
                for (offset in CitySpeedBumpSpec.BUMP_OFFSETS_M) {
                    val sStart = zoneStart + offset
                    if (sStart + CitySpeedBumpSpec.BUMP_LENGTH_M >= track.totalLength) continue
                    val midSample = track.sampleAtDistance(sStart + CitySpeedBumpSpec.BUMP_LENGTH_M * 0.5f)
                    if (midSample.onBridge || midSample.inTunnel) continue
                    val rampClear = track.jumpGapZones.none { gap ->
                        val gStart = track.samples[gap.launchRampIdx].s - 6f
                        val gEnd = track.samples[gap.endIdx].s + 6f
                        sStart + CitySpeedBumpSpec.BUMP_LENGTH_M >= gStart && sStart <= gEnd
                    }
                    if (!rampClear) continue
                    val segLen = CitySpeedBumpSpec.BUMP_LENGTH_M / slices
                    for (k in 0 until slices) {
                        val u0 = k.toFloat() / slices
                        val u1 = (k + 1).toFloat() / slices
                        val h0 = sin(u0 * PI.toFloat()) * CitySpeedBumpSpec.PEAK_HEIGHT_M
                        val h1 = sin(u1 * PI.toFloat()) * CitySpeedBumpSpec.PEAK_HEIGHT_M
                        val sp0 = track.sampleAtDistance(sStart + u0 * CitySpeedBumpSpec.BUMP_LENGTH_M)
                        val sp1 = track.sampleAtDistance(sStart + u1 * CitySpeedBumpSpec.BUMP_LENGTH_M)
                        val slopeAng = kotlin.math.atan2(h1 - h0, segLen)
                        val n = (sp0.up * cos(slopeAng) - sp0.forward * sin(slopeAng)).normalized()
                        for (si in 0 until stripes) {
                            val x0 = -hw * 0.97f + si * stripeW
                            val x1 = x0 + stripeW
                            val col = if (si % 2 == 0) yellowCol else darkCol
                            val em = if (si % 2 == 0) CitySpeedBumpSpec.EMISSIVE_YELLOW else CitySpeedBumpSpec.EMISSIVE_BLACK
                            val p0L = sp0.pos + sp0.right * x0 + sp0.up * h0
                            val p0R = sp0.pos + sp0.right * x1 + sp0.up * h0
                            val p1R = sp1.pos + sp1.right * x1 + sp1.up * h1
                            val p1L = sp1.pos + sp1.right * x0 + sp1.up * h1
                            acc.quad(p0L, p0R, p1R, p1L, col[0], col[1], col[2], 1f, em, n)
                            // Solid outer side skirts so curved arch looks completely grounded from low angles
                            if (si == 0) {
                                acc.quad(
                                    sp0.pos + sp0.right * x0,
                                    p0L,
                                    p1L,
                                    sp1.pos + sp1.right * x0,
                                    darkCol[0], darkCol[1], darkCol[2], 1f, 0f, sp0.right * -1f
                                )
                            } else if (si == stripes - 1) {
                                acc.quad(
                                    p0R,
                                    sp0.pos + sp0.right * x1,
                                    sp1.pos + sp1.right * x1,
                                    p1R,
                                    darkCol[0], darkCol[1], darkCol[2], 1f, 0f, sp0.right
                                )
                            }
                        }
                    }
                }
                zoneStart += CitySpeedBumpSpec.PERIOD_M
            }
        }

        return acc.build()
    }

    /** Builds dramatic 3D curved tunnels (main + underground branches!), vaulted ribs, LED ceiling strips, suspension bridges, cables, and ocean water! */
    fun buildStructuresMesh(track: TrackGeometry): GlMesh {
        val acc = MeshAccumulator()
        val pts = track.samples
        val hw = track.roadHalfWidth

        // --- DISTINCT PER-TRACK 3D TUNNELS (main track + underground branches!) ---
        val archSegs = 8
        val tunnelWallR = hw + 2.1f
        val tunnelWallH = when (track.trackId) {
            TrackId.METRO_TUNNEL -> 13.4f
            TrackId.CANYON_RUN -> 12.2f
            TrackId.REDLINE_GORGE, TrackId.ALPINE_SNOW -> 11.8f
            TrackId.NEON_BAY, TrackId.CONTAINER_PORT -> 12.6f
            TrackId.HIGHWAY_SIERRA, TrackId.REDWOOD_FOREST -> 12.8f
            else -> 12.4f
        }
        val isBoxTunnel = track.trackId == TrackId.NEON_BAY ||
            track.trackId == TrackId.METRO_TUNNEL ||
            track.trackId == TrackId.REDLINE_GORGE ||
            track.trackId == TrackId.ALPINE_SNOW ||
            track.trackId == TrackId.CONTAINER_PORT ||
            track.trackId == TrackId.SUNSET_SUBURBS
        val tunnelLightCol = when (track.trackId) {
            TrackId.CANYON_RUN -> floatArrayOf(1f, 0.72f, 0.30f)
            TrackId.HIGHWAY_SIERRA -> floatArrayOf(1f, 0.84f, 0.48f)
            TrackId.METRO_TUNNEL -> floatArrayOf(0.0f, 0.94f, 1.0f)
            TrackId.REDLINE_GORGE -> floatArrayOf(1f, 0.34f, 0.44f)
            TrackId.ALPINE_SNOW -> floatArrayOf(0.76f, 0.92f, 1.0f)
            TrackId.STORM_COAST -> floatArrayOf(0.55f, 0.88f, 1.0f)
            TrackId.SAKURA_PASS -> floatArrayOf(1.0f, 0.62f, 0.74f)
            TrackId.EMERALD_JUNGLE, TrackId.REDWOOD_FOREST -> floatArrayOf(0.32f, 0.94f, 0.58f)
            TrackId.CONTAINER_PORT -> floatArrayOf(1.0f, 0.76f, 0.24f)
            TrackId.SUNSET_SUBURBS -> floatArrayOf(1.0f, 0.86f, 0.64f)
            TrackId.SOLAR_DESERT -> floatArrayOf(1.0f, 0.80f, 0.35f)
            else -> floatArrayOf(0.94f, 0.96f, 1.0f)
        }
        val wallCol = when (track.trackId) {
            TrackId.CANYON_RUN, TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.38f, 0.26f, 0.19f)
            TrackId.REDLINE_GORGE, TrackId.ALPINE_SNOW -> floatArrayOf(0.32f, 0.35f, 0.40f)
            TrackId.SAKURA_PASS -> floatArrayOf(0.24f, 0.18f, 0.20f)
            TrackId.EMERALD_JUNGLE, TrackId.REDWOOD_FOREST -> floatArrayOf(0.20f, 0.24f, 0.19f)
            TrackId.METRO_TUNNEL -> floatArrayOf(0.14f, 0.18f, 0.26f)
            TrackId.NEON_BAY, TrackId.SUNSET_SUBURBS -> floatArrayOf(0.24f, 0.26f, 0.31f)
            TrackId.CONTAINER_PORT -> floatArrayOf(0.26f, 0.27f, 0.29f)
            else -> floatArrayOf(0.18f, 0.20f, 0.24f)
        }

        val hazardYel = floatArrayOf(0.98f, 0.74f, 0.12f)
        val hazardBlk = floatArrayOf(0.08f, 0.08f, 0.10f)
        val caveShellCol = when (track.trackId) {
            TrackId.CANYON_RUN, TrackId.HIGHWAY_SIERRA, TrackId.SOLAR_DESERT -> floatArrayOf(0.56f, 0.37f, 0.24f)
            TrackId.EMERALD_JUNGLE, TrackId.REDWOOD_FOREST -> floatArrayOf(0.20f, 0.30f, 0.18f)
            TrackId.REDLINE_GORGE, TrackId.ALPINE_SNOW -> floatArrayOf(0.76f, 0.80f, 0.86f)
            else -> floatArrayOf(0.28f, 0.31f, 0.35f)
        }
        val wallShellThick = 2.4f
        val roofThick = 1.6f
        val floorSkirtDrop = 1.8f

        for (zone in track.tunnelZones) {
            for (i in zone.startIdx until zone.endIdx.coerceAtMost(pts.size - 1)) {
                val a = pts[i]
                val b = pts[i + 1]
                val shade = if (i % 2 == 0) 1.0f else 0.90f
                val drawLeftWall = !(a.shortcutSide == -1 && b.shortcutSide == -1)
                val drawRightWall = !(a.shortcutSide == 1 && b.shortcutSide == 1)

                if (isBoxTunnel) {
                    // Double-walled solid tiled concrete highway tunnel (matches clean urban masonry tunnels!)
                    val hTop = tunnelWallH
                    val aBL = a.pos - a.right * tunnelWallR - a.up * floorSkirtDrop
                    val aBR = a.pos + a.right * tunnelWallR - a.up * floorSkirtDrop
                    val aTL = a.pos - a.right * tunnelWallR + a.up * hTop
                    val aTR = a.pos + a.right * tunnelWallR + a.up * hTop
                    val bBL = b.pos - b.right * tunnelWallR - b.up * floorSkirtDrop
                    val bBR = b.pos + b.right * tunnelWallR - b.up * floorSkirtDrop
                    val bTL = b.pos - b.right * tunnelWallR + b.up * hTop
                    val bTR = b.pos + b.right * tunnelWallR + b.up * hTop
                    val aOBL = aBL - a.right * wallShellThick
                    val aOBR = aBR + a.right * wallShellThick
                    val aOTL = aTL - a.right * wallShellThick + a.up * roofThick
                    val aOTR = aTR + a.right * wallShellThick + a.up * roofThick
                    val bOBL = bBL - b.right * wallShellThick
                    val bOBR = bBR + b.right * wallShellThick
                    val bOTL = bTL - b.right * wallShellThick + b.up * roofThick
                    val bOTR = bTR + b.right * wallShellThick + b.up * roofThick

                    // Interior tiled masonry walls (-1.42f shader!) + solid exterior concrete shell
                    if (drawLeftWall) {
                        acc.quad(aBL, aTL, bTL, bBL, wallCol[0] * shade, wallCol[1] * shade, wallCol[2] * shade, 1f, -1.42f, a.right)
                        acc.quad(aOBL, bOBL, bOTL, aOTL, caveShellCol[0], caveShellCol[1], caveShellCol[2], 1f, -1.28f, a.right * -1f)
                    }
                    if (drawRightWall) {
                        acc.quad(aTR, aBR, bBR, bTR, wallCol[0] * shade, wallCol[1] * shade, wallCol[2] * shade, 1f, -1.42f, a.right * -1f)
                        acc.quad(aOBR, aOTR, bOTR, bOBR, caveShellCol[0], caveShellCol[1], caveShellCol[2], 1f, -1.28f, a.right)
                    }
                    // Interior ceiling + thick exterior roof cap
                    acc.quad(aTL, aTR, bTR, bTL, wallCol[0] * 0.78f * shade, wallCol[1] * 0.78f * shade, wallCol[2] * 0.82f * shade, 1f, -1.42f, a.up * -1f)
                    acc.quad(aOTL, bOTL, bOTR, aOTR, caveShellCol[0], caveShellCol[1], caveShellCol[2], 1f, -1.28f, a.up)

                    // Twin parallel wide LED ceiling light banks for modern highway clarity
                    for (lx in listOf(-hw * 0.48f, hw * 0.48f)) {
                        if (i % 2 == 0) {
                            acc.quad(
                                a.pos + a.right * (lx - 0.85f) + a.up * (hTop - 0.14f),
                                a.pos + a.right * (lx + 0.85f) + a.up * (hTop - 0.14f),
                                b.pos + b.right * (lx + 0.85f) + b.up * (hTop - 0.14f),
                                b.pos + b.right * (lx - 0.85f) + b.up * (hTop - 0.14f),
                                tunnelLightCol[0], tunnelLightCol[1], tunnelLightCol[2], 1f, 1.0f, a.up * -1f
                            )
                        }
                    }
                    // Heavy steel roof cross-beams & vertical pilasters every 2 segments
                    if ((i - zone.startIdx) % 2 == 0) {
                        val beamCol = if (track.trackId == TrackId.REDLINE_GORGE) floatArrayOf(0.82f, 0.22f, 0.24f) else floatArrayOf(0.14f, 0.17f, 0.22f)
                        addOrientedBox(acc, a.pos + a.up * (hTop - 0.45f), a.right, a.forward, tunnelWallR * 2f, 0.72f, 0.95f, beamCol, -1.04f)
                        if (drawLeftWall) addOrientedBox(acc, a.pos - a.right * (tunnelWallR - 0.25f) + a.up * (hTop * 0.5f), a.right, a.forward, 0.55f, hTop, 0.85f, beamCol, -1.04f)
                        if (drawRightWall) addOrientedBox(acc, a.pos + a.right * (tunnelWallR - 0.25f) + a.up * (hTop * 0.5f), a.right, a.forward, 0.55f, hTop, 0.85f, beamCol, -1.04f)
                    }
                } else {
                    // Solid double-walled natural rock cave arch tunnel with thick exterior stone carapace!
                    for (k in 0 until archSegs) {
                        val th0 = (k.toFloat() / archSegs) * PI.toFloat()
                        val th1 = ((k + 1).toFloat() / archSegs) * PI.toFloat()
                        val midTh = (th0 + th1) * 0.5f
                        // Keep upper/lower arch sealed continuously; only open exact low entry bay at mouth
                        if (cos(midTh) < -0.78f && sin(midTh) < 0.35f && !drawLeftWall) continue
                        if (cos(midTh) > 0.78f && sin(midTh) < 0.35f && !drawRightWall) continue
                        val rockBump0 = 0.94f + 0.08f * sin(k * 2.1f + i * 0.9f)
                        val rockBump1 = 0.94f + 0.08f * sin((k + 1) * 2.1f + i * 0.9f)
                        val p0a = a.pos + a.right * (cos(th0) * tunnelWallR * rockBump0) + a.up * (sin(th0) * tunnelWallH * rockBump0 - (if (k == 0) floorSkirtDrop else 0f))
                        val p1a = a.pos + a.right * (cos(th1) * tunnelWallR * rockBump1) + a.up * (sin(th1) * tunnelWallH * rockBump1 - (if (k == archSegs - 1) floorSkirtDrop else 0f))
                        val p0b = b.pos + b.right * (cos(th0) * tunnelWallR * rockBump0) + b.up * (sin(th0) * tunnelWallH * rockBump0 - (if (k == 0) floorSkirtDrop else 0f))
                        val p1b = b.pos + b.right * (cos(th1) * tunnelWallR * rockBump1) + b.up * (sin(th1) * tunnelWallH * rockBump1 - (if (k == archSegs - 1) floorSkirtDrop else 0f))
                        val inwardN = (a.right * (-cos(midTh)) + a.up * (-sin(midTh))).normalized()
                        acc.quad(p0a, p1a, p1b, p0b, wallCol[0] * shade, wallCol[1] * shade, wallCol[2] * shade, 1f, emissive = -1.28f, customNormal = inwardN)
                        // Outer thick mountain rock shell so cave never looks transparent from outside!
                        val oR = tunnelWallR + 3.8f
                        val oH = tunnelWallH + 4.2f
                        val o0a = a.pos + a.right * (cos(th0) * oR * rockBump0) + a.up * (sin(th0) * oH * rockBump0 - (if (k == 0) floorSkirtDrop else 0f))
                        val o1a = a.pos + a.right * (cos(th1) * oR * rockBump1) + a.up * (sin(th1) * oH * rockBump1 - (if (k == archSegs - 1) floorSkirtDrop else 0f))
                        val o0b = b.pos + b.right * (cos(th0) * oR * rockBump0) + b.up * (sin(th0) * oH * rockBump0 - (if (k == 0) floorSkirtDrop else 0f))
                        val o1b = b.pos + b.right * (cos(th1) * oR * rockBump1) + b.up * (sin(th1) * oH * rockBump1 - (if (k == archSegs - 1) floorSkirtDrop else 0f))
                        acc.quad(o0a, o0b, o1b, o1a, caveShellCol[0] * shade, caveShellCol[1] * shade, caveShellCol[2] * shade, 1f, emissive = -1.28f, customNormal = inwardN * -1f)
                    }
                    // Warm hanging cave lamps / overhead guidance strip
                    val c0 = a.pos + a.up * (tunnelWallH - 0.55f)
                    val c1 = b.pos + b.up * (tunnelWallH - 0.55f)
                    acc.quad(
                        c0 - a.right * 0.65f, c0 + a.right * 0.65f,
                        c1 + b.right * 0.65f, c1 - b.right * 0.65f,
                        tunnelLightCol[0], tunnelLightCol[1], tunnelLightCol[2], 1f,
                        emissive = 1f, customNormal = a.up * -1f
                    )
                }
                // Glowing side guidance strips pushed cleanly inward (0.30m) so ZERO z-fighting with masonry walls!
                val sideStripY = 2.8f
                if (drawLeftWall) {
                    acc.quad(
                        a.pos - a.right * (tunnelWallR - 0.30f) + a.up * sideStripY,
                        a.pos - a.right * (tunnelWallR - 0.30f) + a.up * (sideStripY + 0.34f),
                        b.pos - b.right * (tunnelWallR - 0.30f) + b.up * (sideStripY + 0.34f),
                        b.pos - b.right * (tunnelWallR - 0.30f) + b.up * sideStripY,
                        tunnelLightCol[0], tunnelLightCol[1], tunnelLightCol[2], 1f, 0.9f, a.right
                    )
                }
                if (drawRightWall) {
                    acc.quad(
                        a.pos + a.right * (tunnelWallR - 0.30f) + a.up * (sideStripY + 0.34f),
                        a.pos + a.right * (tunnelWallR - 0.30f) + a.up * sideStripY,
                        b.pos + b.right * (tunnelWallR - 0.30f) + b.up * sideStripY,
                        b.pos + b.right * (tunnelWallR - 0.30f) + b.up * (sideStripY + 0.34f),
                        tunnelLightCol[0], tunnelLightCol[1], tunnelLightCol[2], 1f, 0.9f, a.right * -1f
                    )
                }
                // Monumental solid concrete/rock entrance & exit portal headwalls seated FLUSH OUTSIDE tunnel lip (fixes portal overlap/transparency bug!)
                if (i == zone.startIdx || i == zone.endIdx - 1) {
                    val isEntrance = (i == zone.startIdx)
                    val outSign = if (isEntrance) -1f else 1f
                    val pEdge = if (isEntrance) a else b
                    val pHead = pEdge.pos + pEdge.forward * (outSign * 2.1f)
                    val headMat = if (isBoxTunnel) -1.42f else -1.28f
                    val headRgb = if (isBoxTunnel) floatArrayOf(0.42f, 0.44f, 0.48f) else caveShellCol
                    for (side in listOf(-1f, 1f)) {
                        addOrientedBox(acc, pHead + pEdge.right * (side * (tunnelWallR + 2.8f)) + pEdge.up * ((tunnelWallH + 4.8f) * 0.5f - floorSkirtDrop * 0.7f), pEdge.right, pEdge.forward, 5.4f, tunnelWallH + 4.8f + floorSkirtDrop * 1.4f, 3.0f, headRgb, headMat)
                    }
                    addOrientedBox(acc, pHead + pEdge.up * (tunnelWallH + 2.8f), pEdge.right, pEdge.forward, (tunnelWallR + 5.5f) * 2f, 5.2f, 3.0f, headRgb, headMat)
                    val chevCount = 12
                    val chevW = (tunnelWallR * 2f) / chevCount
                    for (ci in 0 until chevCount) {
                        val cx = -tunnelWallR + (ci + 0.5f) * chevW
                        val cCol = if (ci % 2 == 0) hazardYel else hazardBlk
                        addOrientedBox(acc, pHead + pEdge.forward * (outSign * 1.78f) + pEdge.right * cx + pEdge.up * (tunnelWallH - 0.15f), pEdge.right, pEdge.forward, chevW * 0.96f, 0.85f, 0.36f, cCol, if (ci % 2 == 0) 0.55f else 0f)
                    }
                }
            }
        }

        // --- 3D TUNNELS FOR UNDERGROUND BRANCH ROUTES (solid retaining ramps + monumental concrete entrance/exit portals + interior ribs!) ---
        for (br in track.branches) {
            if (br.kind != BranchKind.UNDERGROUND_TUNNEL) continue
            val bPts = br.samples
            if (bPts.size < 4) continue
            val rW = br.roadHalfWidth + 1.5f
            val rH = 7.6f
            val concreteHead = floatArrayOf(0.46f, 0.48f, 0.52f)
            val concreteDark = floatArrayOf(0.24f, 0.26f, 0.30f)
            val hazardYellow = floatArrayOf(0.98f, 0.74f, 0.12f)
            val hazardBlack = floatArrayOf(0.08f, 0.08f, 0.10f)

            val firstTunIdx = bPts.indexOfFirst { it.inTunnel }.coerceAtLeast(1)
            val lastTunIdx = bPts.indexOfLast { it.inTunnel }.coerceAtMost(bPts.lastIndex - 1)

            // 1) Solid concrete retaining walls along the descending entry ramp and ascending exit ramp
            for (k in 0 until bPts.size - 1) {
                val a = bPts[k]
                val b = bPts[k + 1]
                val isEntryRamp = k < firstTunIdx
                val isExitRamp = k > lastTunIdx
                if (isEntryRamp || isExitRamp) {
                    val tA = if (isEntryRamp) (k.toFloat() / firstTunIdx).coerceIn(0f, 1f) else ((bPts.lastIndex - k).toFloat() / (bPts.lastIndex - lastTunIdx).coerceAtLeast(1)).coerceIn(0f, 1f)
                    val tB = if (isEntryRamp) ((k + 1).toFloat() / firstTunIdx).coerceIn(0f, 1f) else ((bPts.lastIndex - (k + 1)).toFloat() / (bPts.lastIndex - lastTunIdx).coerceAtLeast(1)).coerceIn(0f, 1f)
                    val wHA = 1.4f + tA * (rH + 1.2f)
                    val wHB = 1.4f + tB * (rH + 1.2f)
                    val shade = if (k % 2 == 0) 1.0f else 0.90f
                    val aBL = a.pos - a.right * rW
                    val aBR = a.pos + a.right * rW
                    val bBL = b.pos - b.right * rW
                    val bBR = b.pos + b.right * rW
                    // Outer concrete cut-wall always solid unless touching main road; inner wall open at road merge mouth & clear of main road
                    val openInnerMouth = (isEntryRamp && k < 3) || (isExitRamp && k > bPts.size - 5)
                    fun rampWallClearsMain(p: Vec3): Boolean {
                        val minR = hw + 0.35f
                        val minR2 = minR * minR
                        for (m in pts) {
                            if (kotlin.math.abs(p.y - m.pos.y) > 8.0f) continue
                            val dx = p.x - m.pos.x
                            val dz = p.z - m.pos.z
                            if (dx * dx + dz * dz < minR2) return false
                        }
                        return true
                    }
                    if (!(openInnerMouth && br.sideSign > 0) && rampWallClearsMain(aBL) && rampWallClearsMain(bBL)) {
                        acc.quad(aBL - a.up * 1.4f, aBL + a.up * wHA, bBL + b.up * wHB, bBL - b.up * 1.4f, concreteHead[0] * shade, concreteHead[1] * shade, concreteHead[2] * shade, 1f, -1.25f, a.right)
                        acc.quad(aBL + a.up * wHA, aBL - a.right * 1.6f + a.up * wHA, bBL - b.right * 1.6f + b.up * wHB, bBL + b.up * wHB, concreteDark[0], concreteDark[1], concreteDark[2], 1f, -1.25f, a.up)
                    }
                    if (!(openInnerMouth && br.sideSign < 0) && rampWallClearsMain(aBR) && rampWallClearsMain(bBR)) {
                        acc.quad(aBR + a.up * wHA, aBR - a.up * 1.4f, bBR - b.up * 1.4f, bBR + b.up * wHB, concreteHead[0] * shade, concreteHead[1] * shade, concreteHead[2] * shade, 1f, -1.25f, a.right * -1f)
                        acc.quad(aBR + a.right * 1.6f + a.up * wHA, aBR + a.up * wHA, bBR + b.up * wHB, bBR + b.right * 1.6f + b.up * wHB, concreteDark[0], concreteDark[1], concreteDark[2], 1f, -1.25f, a.up)
                    }
                    // Amber chevron guide bollards along the descent/ascent ramp wall (only where clear of main road)
                    if (k % 2 == 0) {
                        val sideVec = a.right * (if (br.sideSign < 0) -1f else 1f)
                        val bollardPt = a.pos + sideVec * (rW - 0.25f) + a.up * 2.2f
                        if (rampWallClearsMain(bollardPt)) {
                            addOrientedBox(acc, bollardPt, a.right, a.forward, 0.22f, 0.52f, 0.85f, hazardYellow, 0.85f)
                        }
                    }
                    continue
                }

                // 2) Solid enclosed subterranean concrete box gallery with outer roof embankment top!
                val shade = if (k % 2 == 0) 1.0f else 0.84f
                val aBL = a.pos - a.right * rW
                val aBR = a.pos + a.right * rW
                val aTL = aBL + a.up * rH
                val aTR = aBR + a.up * rH
                val bBL = b.pos - b.right * rW
                val bBR = b.pos + b.right * rW
                val bTL = bBL + b.up * rH
                val bTR = bBR + b.up * rH
                // Interior tiled masonry concrete walls & ceiling
                acc.quad(aBL - a.up * 1.4f, aTL, bTL, bBL - b.up * 1.4f, 0.28f * shade, 0.30f * shade, 0.34f * shade, 1f, -1.42f, a.right)
                acc.quad(aTR, aBR - a.up * 1.4f, bBR - b.up * 1.4f, bTR, 0.28f * shade, 0.30f * shade, 0.34f * shade, 1f, -1.42f, a.right * -1f)
                acc.quad(aTL, aTR, bTR, bTL, 0.18f * shade, 0.20f * shade, 0.25f * shade, 1f, -1.42f, a.up * -1f)
                // Solid exterior concrete roof slab & outer backing walls (extended deep below road so ZERO transparent gap exists!)
                val roofCapCol = when (track.trackId) {
                    TrackId.SOLAR_DESERT -> floatArrayOf(0.68f, 0.48f, 0.32f)
                    TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.54f, 0.43f, 0.31f)
                    TrackId.CANYON_RUN -> floatArrayOf(0.62f, 0.39f, 0.25f)
                    TrackId.REDLINE_GORGE, TrackId.ALPINE_SNOW -> floatArrayOf(0.84f, 0.88f, 0.94f)
                    TrackId.SUNSET_SUBURBS -> floatArrayOf(0.26f, 0.36f, 0.22f)
                    TrackId.EMERALD_JUNGLE, TrackId.REDWOOD_FOREST -> floatArrayOf(0.18f, 0.28f, 0.16f)
                    TrackId.SAKURA_PASS -> floatArrayOf(0.24f, 0.30f, 0.22f)
                    TrackId.CONTAINER_PORT -> floatArrayOf(0.32f, 0.34f, 0.37f)
                    else -> floatArrayOf(0.28f, 0.31f, 0.35f)
                }
                acc.quad(aTL + a.up * 0.85f, bTL + b.up * 0.85f, bTR + b.up * 0.85f, aTR + a.up * 0.85f, roofCapCol[0], roofCapCol[1], roofCapCol[2], 1f, -1.28f, a.up)
                acc.quad(aBL - a.right * 1.85f - a.up * 1.8f, bBL - b.right * 1.85f - b.up * 1.8f, bTL - b.right * 1.85f + b.up * 0.85f, aTL - a.right * 1.85f + a.up * 0.85f, concreteDark[0], concreteDark[1], concreteDark[2], 1f, -1.28f, a.right * -1f)
                acc.quad(aBR + a.right * 1.85f - a.up * 1.8f, aTR + a.right * 1.85f + a.up * 0.85f, bTR + b.right * 1.85f + b.up * 0.85f, bBR + b.right * 1.85f - b.up * 1.8f, concreteDark[0], concreteDark[1], concreteDark[2], 1f, -1.28f, a.right)
                // Structural concrete ceiling ribs every 3 segments + twin bright white/cyan LED banks
                if ((k - firstTunIdx) % 3 == 0) {
                    addOrientedBox(acc, a.pos + a.up * (rH - 0.35f), a.right, a.forward, rW * 2f, 0.65f, 0.85f, concreteDark, -1.04f)
                    addOrientedBox(acc, a.pos - a.right * (rW - 0.35f) + a.up * (rH * 0.5f), a.right, a.forward, 0.65f, rH, 0.85f, concreteDark, -1.04f)
                    addOrientedBox(acc, a.pos + a.right * (rW - 0.35f) + a.up * (rH * 0.5f), a.right, a.forward, 0.65f, rH, 0.85f, concreteDark, -1.04f)
                }
                for (lx in listOf(-br.roadHalfWidth * 0.45f, br.roadHalfWidth * 0.45f)) {
                    if (k % 2 == 0) {
                        acc.quad(
                            a.pos + a.right * (lx - 0.55f) + a.up * (rH - 0.24f),
                            a.pos + a.right * (lx + 0.55f) + a.up * (rH - 0.24f),
                            b.pos + b.right * (lx + 0.55f) + b.up * (rH - 0.24f),
                            b.pos + b.right * (lx - 0.55f) + b.up * (rH - 0.24f),
                            0.86f, 0.96f, 1.0f, 1f, 1.0f, a.up * -1f
                        )
                    }
                }
                // Warm cyan emergency side marker strip pushed inward (0.30m) so ZERO z-fighting with walls!
                acc.quad(
                    a.pos - a.right * (rW - 0.30f) + a.up * 1.9f,
                    a.pos - a.right * (rW - 0.30f) + a.up * 2.18f,
                    b.pos - b.right * (rW - 0.30f) + b.up * 2.18f,
                    b.pos - b.right * (rW - 0.30f) + b.up * 1.9f,
                    0.0f, 0.88f, 1.0f, 1f, 0.95f, a.right
                )
                acc.quad(
                    a.pos + a.right * (rW - 0.30f) + a.up * 2.18f,
                    a.pos + a.right * (rW - 0.30f) + a.up * 1.9f,
                    b.pos + b.right * (rW - 0.30f) + b.up * 1.9f,
                    b.pos + b.right * (rW - 0.30f) + b.up * 2.18f,
                    0.0f, 0.88f, 1.0f, 1f, 0.95f, a.right * -1f
                )
            }

            // 3) MONUMENTAL 3D CONCRETE TUNNEL ENTRANCE & EXIT PORTALS (pushed flush outside mouth!)
            for ((pIdx, isEntrance) in listOf(firstTunIdx to true, lastTunIdx to false)) {
                val p = bPts[pIdx]
                val outSign = if (isEntrance) -1f else 1f
                val headCenter = p.pos + p.forward * (outSign * 2.0f)
                // Massive left & right concrete portal buttress piers
                for (side in listOf(-1f, 1f)) {
                    addOrientedBox(acc, headCenter + p.right * (side * (rW + 2.5f)) + p.up * ((rH + 5.2f) * 0.5f), p.right, p.forward, 4.9f, rH + 5.2f, 2.8f, concreteHead, -1.25f)
                    // Angled concrete side collar chamfer framing the door
                    addOrientedBox(acc, headCenter + p.right * (side * (rW + 0.1f)) + p.up * (rH * 0.5f), p.right, p.forward, 1.1f, rH, 2.9f, concreteDark, -1.04f)
                }
                // Heavy concrete headwall slab spanning across the top of the doorway
                addOrientedBox(acc, headCenter + p.up * (rH + 2.7f), p.right, p.forward, (rW + 5.0f) * 2f, 5.2f, 2.8f, concreteHead, -1.25f)
                // Recessed concrete overhang brow above door mouth
                addOrientedBox(acc, headCenter + p.forward * (outSign * 1.4f) + p.up * (rH + 0.55f), p.right, p.forward, (rW + 0.8f) * 2f, 1.2f, 1.4f, concreteDark, -1.04f)
                // High-contrast alternating yellow & black hazard clearance chevron lintel!
                val chevCount = 10
                val chevSpan = rW * 2.0f
                val chevW = chevSpan / chevCount
                for (ci in 0 until chevCount) {
                    val cx = -rW + (ci + 0.5f) * chevW
                    val cCol = if (ci % 2 == 0) hazardYellow else hazardBlack
                    addOrientedBox(acc, headCenter + p.forward * (outSign * 1.8f) + p.right * cx + p.up * (rH + 0.4f), p.right, p.forward, chevW * 0.96f, 0.95f, 0.35f, cCol, if (ci % 2 == 0) 0.55f else 0f)
                }
                // Portal floodlights + glowing green/cyan OPEN lane beacons above doorway!
                for (bx in listOf(-rW * 0.55f, 0f, rW * 0.55f)) {
                    addOrientedBox(acc, headCenter + p.forward * (outSign * 1.65f) + p.right * bx + p.up * (rH + 1.65f), p.right, p.forward, 2.1f, 0.55f, 0.45f, floatArrayOf(1.0f, 0.95f, 0.82f), 1.0f)
                }
                val beaconCol = if (isEntrance) floatArrayOf(0.08f, 0.95f, 0.58f) else floatArrayOf(0.18f, 0.88f, 1.0f)
                addOrientedBox(acc, headCenter + p.forward * (outSign * 1.55f) + p.up * (rH + 3.2f), p.right, p.forward, rW * 1.25f, 0.48f, 0.42f, beaconCol, 0.95f)
            }
        }

        // --- 3D SUSPENSION BRIDGES ---
        val pylonCol = when (track.trackId) {
            TrackId.SKY_BRIDGE -> floatArrayOf(0.82f, 0.24f, 0.18f)
            TrackId.SOLAR_DESERT -> floatArrayOf(0.76f, 0.68f, 0.54f)
            else -> floatArrayOf(0.24f, 0.28f, 0.36f)
        }
        val beaconCol = floatArrayOf(1f, 0.2f, 0.2f)
        val cableCol = floatArrayOf(0.62f, 0.72f, 0.86f)

        for (zone in track.bridgeZones) {
            val zLen = (zone.endIdx - zone.startIdx).coerceAtLeast(1)
            val towerA = zone.startIdx + (zLen * 0.28f).toInt()
            val towerB = zone.startIdx + (zLen * 0.72f).toInt()
            val towerIndices = listOf(towerA, towerB).filter { it in pts.indices }
            val towerH = 34f

            for (tIdx in towerIndices) {
                val s = pts[tIdx]
                val yaw = atan2(s.forward.x, s.forward.z)
                val c = cos(yaw); val si = sin(yaw)
                val right = Vec3(c, 0f, -si)
                val fwd = Vec3(si, 0f, c)
                val pL = s.pos - right * (hw + 1.2f)
                val pR = s.pos + right * (hw + 1.2f)
                val isArchBridge = (track.trackId == TrackId.MIDNIGHT_DOCKS || track.trackId == TrackId.STORM_COAST || track.trackId == TrackId.NEON_BAY)
                if (isArchBridge) {
                    // Sweeping twin steel tied-arch bridge ribs + vertical suspender cables (Screenshot 6!)
                    val archHalfLen = 36f
                    val archH = 26f
                    val segs = 12
                    val archCol = floatArrayOf(0.22f, 0.25f, 0.30f)
                    for (side in listOf(-1f, 1f)) {
                        val sOff = right * (side * (hw + 1.15f))
                        for (k in 0 until segs) {
                            val t0 = -1f + 2f * k / segs
                            val t1 = -1f + 2f * (k + 1) / segs
                            val y0 = (1f - t0 * t0) * archH
                            val y1 = (1f - t1 * t1) * archH
                            val q0 = s.pos + sOff + fwd * (t0 * archHalfLen) + Vec3(0f, y0, 0f)
                            val q1 = s.pos + sOff + fwd * (t1 * archHalfLen) + Vec3(0f, y1, 0f)
                            val mid = (q0 + q1) * 0.5f
                            val segLen = (q1 - q0).length()
                            addOrientedBox(acc, mid, right, (q1 - q0).normalized(), 1.45f, 1.85f, segLen * 1.06f, archCol, -1.04f)
                            // Vertical steel suspender hanger cable down to deck
                            if (k in 1 until segs) {
                                addOrientedBox(acc, s.pos + sOff + fwd * (t0 * archHalfLen) + Vec3(0f, y0 * 0.5f, 0f), right, fwd, 0.16f, y0, 0.16f, cableCol, 0.1f)
                            }
                        }
                    }
                    // Overhead cross-tie struts connecting the two curved steel arches
                    for (tf in listOf(-0.45f, 0f, 0.45f)) {
                        val ay = (1f - tf * tf) * archH
                        addOrientedBox(acc, s.pos + fwd * (tf * archHalfLen) + Vec3(0f, ay, 0f), right, fwd, (hw + 1.2f) * 2f, 1.0f, 1.2f, archCol, -1.04f)
                    }
                } else {
                    // Dramatic X-braced suspension highway bridge towers (Screenshot 2!)
                    addOrientedBox(acc, pL + Vec3(0f, towerH * 0.5f - 10f, 0f), right, fwd, 2.5f, towerH + 20f, 3.0f, pylonCol, -1.04f)
                    addOrientedBox(acc, pR + Vec3(0f, towerH * 0.5f - 10f, 0f), right, fwd, 2.5f, towerH + 20f, 3.0f, pylonCol, -1.04f)
                    addOrientedBox(acc, s.pos + Vec3(0f, towerH - 2f, 0f), right, fwd, (hw + 2.6f) * 2f, 2.6f, 2.8f, pylonCol, -1.04f)
                    addOrientedBox(acc, s.pos + Vec3(0f, towerH * 0.58f, 0f), right, fwd, (hw + 2.2f) * 2f, 2.0f, 2.2f, pylonCol, -1.04f)
                    // Diagonal X-brace cross-members for authentic engineering silhouette
                    val dA = s.pos - right * (hw + 0.6f) + Vec3(0f, towerH * 0.58f, 0f)
                    val dB = s.pos + right * (hw + 0.6f) + Vec3(0f, towerH - 2.5f, 0f)
                    val dC = s.pos + right * (hw + 0.6f) + Vec3(0f, towerH * 0.58f, 0f)
                    val dD = s.pos - right * (hw + 0.6f) + Vec3(0f, towerH - 2.5f, 0f)
                    addOrientedBox(acc, (dA + dB) * 0.5f, (dB - dA).normalized(), fwd, (dB - dA).length(), 1.1f, 1.2f, pylonCol, -1.04f)
                    addOrientedBox(acc, (dC + dD) * 0.5f, (dD - dC).normalized(), fwd, (dD - dC).length(), 1.1f, 1.2f, pylonCol, -1.04f)
                    addOrientedBox(acc, pL + Vec3(0f, towerH + 1.2f, 0f), right, fwd, 1.0f, 1.2f, 1.0f, beaconCol, 1f)
                    addOrientedBox(acc, pR + Vec3(0f, towerH + 1.2f, 0f), right, fwd, 1.0f, 1.2f, 1.0f, beaconCol, 1f)
                }
            }

            for (i in zone.startIdx until zone.endIdx.coerceAtMost(pts.size - 1)) {
                val a = pts[i]
                if (i % 2 == 0) {
                    val nearestTower = towerIndices.minByOrNull { kotlin.math.abs(it - i) }
                    for (side in listOf(-1f, 1f)) {
                        val deckPt = a.pos + a.right * (side * (hw + 1.65f))
                        if (nearestTower != null) {
                            val ts = pts[nearestTower]
                            val towerTop = ts.pos + ts.right * (side * (hw + 1.65f)) + Vec3(0f, towerH - 2f, 0f)
                            val anchorPt = deckPt + Vec3(0f, 1.15f, 0f)
                            val spanClear = (zone.startIdx..zone.endIdx.coerceAtMost(pts.lastIndex)).all { idx ->
                                var ok = true
                                for (step in 1..5) {
                                    val midT = step * 0.16f
                                    val mA = anchorPt * (1f - midT) + towerTop * midT
                                    val dx = mA.x - pts[idx].pos.x
                                    val dz = mA.z - pts[idx].pos.z
                                    val dy = mA.y - pts[idx].pos.y
                                    if (dy <= 5.8f && dx * dx + dz * dz < (hw + 0.6f) * (hw + 0.6f)) {
                                        ok = false
                                        break
                                    }
                                }
                                ok
                            }
                            if (spanClear) {
                                val thick = a.forward * 0.20f
                                acc.quad(anchorPt - thick, anchorPt + thick, towerTop + thick, towerTop - thick, cableCol[0], cableCol[1], cableCol[2], 0.9f, emissive = 0.15f)
                            }
                        }
                        addOrientedBox(acc, deckPt + Vec3(0f, 4.2f, 0f), a.right, a.forward, 0.25f, 6.2f, 0.25f, floatArrayOf(0.22f, 0.26f, 0.34f), 0f)
                        addOrientedBox(acc, deckPt + Vec3(0f, 7.2f, 0f), a.right, a.forward, 0.9f, 0.35f, 0.5f, floatArrayOf(1f, 0.92f, 0.72f), 1f)
                    }
                }
                if ((i - zone.startIdx) % 6 == 0) {
                    val pierH = (a.pos.y - track.waterLevelY).coerceAtLeast(10f)
                    for (side in listOf(-0.6f, 0.6f)) {
                        val pp = a.pos + a.right * (side * hw)
                        addOrientedBox(acc, pp - Vec3(0f, pierH * 0.5f + 1.4f, 0f), a.right, a.forward, 2.2f, pierH, 2.2f, floatArrayOf(0.24f, 0.26f, 0.30f), -1.25f)
                    }
                }
            }
        }

        // --- OCEAN WATER FOR COASTAL/BRIDGE TRACKS OR NATURAL BIOME GROUND FOR LAND TRACKS ---
        val isOceanTrack = track.trackId == TrackId.SKY_BRIDGE ||
            track.trackId == TrackId.STORM_COAST ||
            track.trackId == TrackId.MIDNIGHT_DOCKS ||
            track.trackId == TrackId.CONTAINER_PORT ||
            track.trackId == TrackId.EMERALD_JUNGLE ||
            track.trackId == TrackId.CORAL_BEACH
        val floorY = track.waterLevelY
        val floorCol = if (isOceanTrack) {
            when (track.trackId) {
                TrackId.SKY_BRIDGE -> floatArrayOf(0.08f, 0.28f, 0.48f)
                TrackId.STORM_COAST -> floatArrayOf(0.06f, 0.14f, 0.22f)
                TrackId.EMERALD_JUNGLE -> floatArrayOf(0.09f, 0.24f, 0.18f)
                TrackId.CONTAINER_PORT -> floatArrayOf(0.08f, 0.18f, 0.28f)
                TrackId.CORAL_BEACH -> floatArrayOf(0.06f, 0.56f, 0.72f)
                else -> floatArrayOf(0.06f, 0.13f, 0.24f)
            }
        } else {
            when (track.trackId) {
                TrackId.SOLAR_DESERT -> floatArrayOf(0.64f, 0.44f, 0.29f)   // warm golden desert basin
                TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.52f, 0.40f, 0.28f) // sunny Sierra valley floor
                TrackId.CANYON_RUN -> floatArrayOf(0.56f, 0.34f, 0.22f)     // red-rock canyon floor
                TrackId.REDLINE_GORGE -> floatArrayOf(0.76f, 0.81f, 0.88f)  // alpine snowfield
                TrackId.ALPINE_SNOW -> floatArrayOf(0.84f, 0.88f, 0.95f)    // crisp snowy alpine basin
                TrackId.SAKURA_PASS -> floatArrayOf(0.28f, 0.27f, 0.24f)    // misty mountain valley
                TrackId.REDWOOD_FOREST -> floatArrayOf(0.16f, 0.24f, 0.14f) // deep evergreen forest bed
                TrackId.SUNSET_SUBURBS -> floatArrayOf(0.24f, 0.32f, 0.20f) // leafy suburban hills
                TrackId.METRO_TUNNEL -> floatArrayOf(0.16f, 0.17f, 0.20f)   // urban foundation
                else -> floatArrayOf(0.19f, 0.25f, 0.20f)                   // coastal park/hills
            }
        }
        val span = 6500f
        acc.quad(
            Vec3(-span, floorY, -span), Vec3(span, floorY, -span),
            Vec3(span, floorY, span), Vec3(-span, floorY, span),
            floorCol[0], floorCol[1], floorCol[2], if (isOceanTrack) 0.94f else 1f,
            emissive = if (isOceanTrack) -0.42f else -1.28f, customNormal = Vec3(0f, 1f, 0f)
        )

        return acc.build()
    }

    fun buildSceneryMesh(track: TrackGeometry): GlMesh {
        val acc = MeshAccumulator()
        for (prop in track.scenery) {
            val c = cos(prop.yaw); val s = sin(prop.yaw)
            val right = Vec3(c, 0f, -s)
            val forward = Vec3(s, 0f, c)
            val base = prop.pos
            when (prop.kind) {
                2 -> {
                    val half = prop.width * 0.5f
                    val h = prop.height
                    val pL = base - right * half
                    val pR = base + right * half
                    val isStartArch = prop.depth > 2.0f
                    addOrientedBox(acc, pL + Vec3(0f, h * 0.5f, 0f), right, forward, 1.25f, h, 1.25f, prop.colorRgb, -1.04f)
                    addOrientedBox(acc, pR + Vec3(0f, h * 0.5f, 0f), right, forward, 1.25f, h, 1.25f, prop.colorRgb, -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, h, 0f), right, forward, prop.width + 2.0f, 1.55f, prop.depth, prop.colorRgb, -1.04f)
                    addOrientedBox(acc, base - right * (prop.width * 0.22f) + Vec3(0f, h - 0.1f, 0f), right, forward, prop.width * 0.36f, 2.3f, 0.50f, floatArrayOf(0.08f, 0.24f, 0.42f), 0.18f)
                    addOrientedBox(acc, base + right * (prop.width * 0.22f) + Vec3(0f, h - 0.1f, 0f), right, forward, prop.width * 0.36f, 2.3f, 0.50f, floatArrayOf(0.08f, 0.24f, 0.42f), 0.18f)
                    if (isStartArch) {
                        for (pod in -2..2) {
                            val px = pod * (prop.width * 0.15f)
                            val lightCol = if (pod == 0) floatArrayOf(0.10f, 0.96f, 0.45f) else floatArrayOf(1.0f, 0.18f, 0.18f)
                            addOrientedBox(acc, base + right * px + Vec3(0f, h - 1.55f, 0f), right, forward, 1.1f, 0.8f, 0.7f, floatArrayOf(0.05f, 0.05f, 0.07f), 0f)
                            addOrientedBox(acc, base + right * px + Vec3(0f, h - 1.55f, 0f), right, forward, 0.65f, 0.48f, 0.85f, lightCol, 1.0f)
                        }
                    } else {
                        addOrientedBox(acc, base + Vec3(0f, h - 0.95f, 0f), right, forward, prop.width, 0.32f, 1.85f, prop.accentRgb, 0.95f)
                    }
                }
                0 -> {
                    // Modern reflective glass curtain-wall skyscraper with podium, setback tier & spire
                    val towerH = prop.height * 1.40f
                    val facadeCol = floatArrayOf(
                        prop.colorRgb[0].coerceIn(0.12f, 0.36f),
                        prop.colorRgb[1].coerceIn(0.16f, 0.40f),
                        prop.colorRgb[2].coerceIn(0.22f, 0.48f)
                    )
                    val trimDark = floatArrayOf(0.12f, 0.14f, 0.18f)
                    addOrientedBox(acc, base + Vec3(0f, 3.2f, 0f), right, forward, prop.width * 1.08f, 6.4f, prop.depth * 1.08f, trimDark, -1.25f)
                    addOrientedBox(acc, base + Vec3(0f, towerH * 0.5f, 0f), right, forward, prop.width, towerH, prop.depth, facadeCol, -2.0f)
                    val tierH = towerH * 0.22f
                    addOrientedBox(acc, base + Vec3(0f, towerH + tierH * 0.5f, 0f), right, forward, prop.width * 0.72f, tierH, prop.depth * 0.72f, facadeCol, -2.0f)
                    addOrientedBox(acc, base + Vec3(0f, towerH + tierH + 4.5f, 0f), right, forward, 0.36f, 9.0f, 0.36f, floatArrayOf(0.52f, 0.56f, 0.62f), 0f)
                    addOrientedBox(acc, base + Vec3(0f, towerH + tierH + 9.2f, 0f), right, forward, 0.65f, 0.65f, 0.65f, floatArrayOf(1f, 0.18f, 0.18f), 1f)
                }
                1 -> {
                    // Smooth sculpted ridged mountains & flat-topped stratified mesas strictly bounded to TrackGeometry.mountainMaxHorizontalRadius!
                    val rx = prop.width * 0.50f
                    val rz = prop.depth * 0.50f
                    val h = prop.height
                    val seed = (prop.pos.x * 0.13f + prop.pos.z * 0.17f)
                    when (track.trackId) {
                        TrackId.CANYON_RUN, TrackId.SOLAR_DESERT -> {
                            addSculptedMountain(acc, base, right, forward, rx, rz, h, prop.colorRgb, prop.accentRgb, isMesa = true, isSnowCapped = false, seed = seed)
                        }
                        TrackId.REDLINE_GORGE, TrackId.ALPINE_SNOW -> {
                            addSculptedMountain(acc, base, right, forward, rx, rz, h, prop.colorRgb, floatArrayOf(0.93f, 0.96f, 1.0f), isMesa = false, isSnowCapped = true, seed = seed)
                            // Secondary ridge strictly tucked inside the SAME horizontal footprint (0.18 + 0.62 = 0.80 <= 1.0)
                            addSculptedMountain(acc, base + right * (rx * 0.18f), right, forward, rx * 0.62f, rz * 0.60f, h * 0.78f, prop.colorRgb, floatArrayOf(0.90f, 0.94f, 0.99f), isMesa = false, isSnowCapped = true, seed = seed + 2.3f, segs = 7, rings = 2)
                        }
                        TrackId.SAKURA_PASS -> {
                            addSculptedMountain(acc, base, right, forward, rx, rz, h, prop.colorRgb, floatArrayOf(0.86f, 0.90f, 0.95f), isMesa = false, isSnowCapped = true, seed = seed)
                        }
                        else -> {
                            addSculptedMountain(acc, base, right, forward, rx, rz, h, prop.colorRgb, prop.accentRgb, isMesa = false, isSnowCapped = false, seed = seed)
                        }
                    }
                }
                3 -> {
                    // Stacked corrugated shipping containers (-1.04f ribbed steel shader!)
                    val boxH = 3.2f
                    val layers = (prop.height / boxH).toInt().coerceIn(2, 6)
                    for (l in 0 until layers) {
                        val shade = 0.85f + (l % 2) * 0.20f
                        val cCol = floatArrayOf(prop.colorRgb[0] * shade, prop.colorRgb[1] * shade, prop.colorRgb[2] * shade)
                        val zShift = if (l % 2 == 1) 0.35f else -0.35f
                        addOrientedBox(acc, base + forward * zShift + Vec3(0f, l * boxH + boxH * 0.5f, 0f), right, forward, prop.width, boxH - 0.12f, prop.depth, cCol, -1.04f)
                    }
                    addOrientedBox(acc, base + Vec3(0f, layers * boxH + 0.2f, 0f), right, forward, prop.width * 0.96f, 0.25f, prop.depth * 0.96f, prop.accentRgb, 0.18f)
                }
                4 -> {
                    // Organic scalloped evergreen conifer pine / cedar / giant redwood (smooth blended normals, NO sharp cones!)
                    val isSnowy = track.trackId == TrackId.REDLINE_GORGE || track.trackId == TrackId.ALPINE_SNOW
                    val seed = (prop.pos.x * 0.21f - prop.pos.z * 0.13f)
                    addSculptedPine(acc, base, prop.height, prop.width * 0.72f, prop.accentRgb, prop.colorRgb, isSnowy, seed)
                }
                5 -> {
                    // Modern photovoltaic desert solar panel array
                    addOrientedBox(acc, base + Vec3(0f, 1.8f, 0f), right, forward, 0.6f, 3.6f, 0.6f, floatArrayOf(0.55f, 0.58f, 0.62f), -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, 3.8f, 0f), right, forward, prop.width, 0.35f, prop.depth, prop.colorRgb, -0.88f)
                    addOrientedBox(acc, base + Vec3(0f, 4.02f, 0f), right, forward, prop.width * 0.94f, 0.12f, prop.depth * 0.92f, prop.accentRgb, 0.15f)
                }
                7 -> {
                    // Modern mid-rise glass office/apartment block (replaces flat village-style shop!)
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.5f, 0f), right, forward, prop.width, prop.height, prop.depth, prop.colorRgb, -2.0f)
                    // Ground-floor dark concrete lobby & subtle lit glazing band
                    addOrientedBox(acc, base + Vec3(0f, 1.8f, 0f), right, forward, prop.width * 1.04f, 3.6f, prop.depth * 1.04f, floatArrayOf(0.16f, 0.18f, 0.22f), -1.25f)
                    addOrientedBox(acc, base + Vec3(0f, 1.6f, 0f), right, forward, prop.width * 1.06f, 1.4f, prop.depth * 0.72f, prop.accentRgb, 0.45f)
                    // Clean modern rooftop parapet & AC penthouse unit
                    addOrientedBox(acc, base + Vec3(0f, prop.height + 0.5f, 0f), right, forward, prop.width * 1.02f, 0.9f, prop.depth * 1.02f, floatArrayOf(0.18f, 0.20f, 0.24f), -1.25f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height + 1.8f, 0f), right, forward, prop.width * 0.45f, 1.8f, prop.depth * 0.45f, floatArrayOf(0.28f, 0.30f, 0.34f), -1.04f)
                }
                8 -> {
                    // Bright horizontal glowing curve chevron arrows (<<< / >>>) pointing strictly LEFT or RIGHT into the turn!
                    // Uses lightweight emissive quads for razor-sharp glowing chevrons with minimal GPU vertex overhead.
                    val h = prop.height * 1.42f
                    val w = prop.width * 1.48f
                    val d = prop.depth
                    val panelY = h * 0.62f
                    val panelH = h * 0.80f
                    val glowCol = prop.accentRgb
                    val arrowSign = if (prop.turnDir < 0) -1f else 1f
                    val arrowDir = right * arrowSign
                    val upDir = Vec3(0f, 1f, 0f)
                    val fwdFront = forward * (d * 0.56f)
                    val fwdBack = forward * (-d * 0.56f)

                    // Dark high-contrast backing panel
                    addOrientedBox(acc, base + upDir * panelY, right, forward, w, panelH, d, floatArrayOf(0.05f, 0.07f, 0.11f), 0f)

                    // Glowing horizontal top & bottom border strips (front & back)
                    val hwPanel = w * 0.49f
                    val hhPanel = panelH * 0.48f
                    val stripH = 0.14f
                    for (ySign in listOf(-1f, 1f)) {
                        val yc = panelY + ySign * hhPanel
                        acc.quad(
                            base - right * hwPanel + upDir * (yc - stripH * 0.5f) + fwdFront,
                            base + right * hwPanel + upDir * (yc - stripH * 0.5f) + fwdFront,
                            base + right * hwPanel + upDir * (yc + stripH * 0.5f) + fwdFront,
                            base - right * hwPanel + upDir * (yc + stripH * 0.5f) + fwdFront,
                            glowCol[0], glowCol[1], glowCol[2], 1f, 1.25f, forward
                        )
                        acc.quad(
                            base + right * hwPanel + upDir * (yc - stripH * 0.5f) + fwdBack,
                            base - right * hwPanel + upDir * (yc - stripH * 0.5f) + fwdBack,
                            base - right * hwPanel + upDir * (yc + stripH * 0.5f) + fwdBack,
                            base + right * hwPanel + upDir * (yc + stripH * 0.5f) + fwdBack,
                            glowCol[0], glowCol[1], glowCol[2], 1f, 1.0f, forward * -1f
                        )
                    }

                    // 2 crisp nested horizontal chevron arrows pointing horizontally into the curve (<<< or >>>)
                    val wingLen = w * 0.22f
                    val wingH = panelH * 0.36f
                    val barHalf = 0.21f
                    for (slotOffset in listOf(-0.18f, 0.22f)) {
                        val tip = base + arrowDir * (slotOffset * w + wingLen * 0.45f) + upDir * panelY
                        val topTail = tip - arrowDir * wingLen + upDir * wingH
                        val botTail = tip - arrowDir * wingLen - upDir * wingH
                        val topIn = tip - arrowDir * (barHalf * 1.45f)
                        val botIn = topIn
                        // Front glowing chevron (facing approaching driver)
                        acc.quad(topTail + fwdFront, topTail + arrowDir * barHalf + fwdFront, tip + arrowDir * barHalf + fwdFront, topIn + fwdFront, glowCol[0], glowCol[1], glowCol[2], 1f, 1.60f, forward)
                        acc.quad(botTail + fwdFront, botIn + fwdFront, tip + arrowDir * barHalf + fwdFront, botTail + arrowDir * barHalf + fwdFront, glowCol[0], glowCol[1], glowCol[2], 1f, 1.60f, forward)
                        // Back glowing chevron (rearview mirror)
                        acc.quad(topTail + arrowDir * barHalf + fwdBack, topTail + fwdBack, topIn + fwdBack, tip + arrowDir * barHalf + fwdBack, glowCol[0], glowCol[1], glowCol[2], 1f, 1.15f, forward * -1f)
                        acc.quad(botIn + fwdBack, botTail + fwdBack, botTail + arrowDir * barHalf + fwdBack, tip + arrowDir * barHalf + fwdBack, glowCol[0], glowCol[1], glowCol[2], 1f, 1.15f, forward * -1f)
                    }

                    // Twin galvanized steel support posts
                    addOrientedBox(acc, base - right * (w * 0.34f) + upDir * (panelY * 0.36f), right, forward, 0.22f, panelY * 0.85f, 0.22f, floatArrayOf(0.45f, 0.48f, 0.52f), 0f)
                    addOrientedBox(acc, base + right * (w * 0.34f) + upDir * (panelY * 0.36f), right, forward, 0.22f, panelY * 0.85f, 0.22f, floatArrayOf(0.45f, 0.48f, 0.52f), 0f)
                }
                9 -> {
                    val h = prop.height
                    addOrientedBox(acc, base + Vec3(0f, h * 0.5f, 0f), right, forward, 0.75f, h, 0.75f, prop.colorRgb, -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, h + 0.3f, 0f), right, forward, prop.width, 1.85f, 0.9f, floatArrayOf(0.14f, 0.16f, 0.20f), 0f)
                    addOrientedBox(acc, base + Vec3(0f, h + 0.3f, 0f), right, forward, prop.width * 0.92f, 1.25f, 1.02f, prop.accentRgb, 1.0f)
                }
                10 -> {
                    // Lower sturdy poles + larger clearly visible LED advertising panel
                    val h = prop.height
                    val panelH = 6.1f
                    val panelY = h * 0.56f
                    val poleX = prop.width * 0.28f
                    addOrientedBox(acc, base - right * poleX + Vec3(0f, panelY * 0.5f, 0f), right, forward, 0.62f, panelY, 0.62f, floatArrayOf(0.24f, 0.27f, 0.32f), -1.04f)
                    addOrientedBox(acc, base + right * poleX + Vec3(0f, panelY * 0.5f, 0f), right, forward, 0.62f, panelY, 0.62f, floatArrayOf(0.24f, 0.27f, 0.32f), -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, panelY, 0f), right, forward, prop.width, panelH, prop.depth * 0.90f, prop.colorRgb, -0.25f)
                    addOrientedBox(acc, base + Vec3(0f, panelY, 0f), right, forward, prop.width + 0.35f, panelH + 0.32f, prop.depth * 0.65f, prop.accentRgb, 0.72f)
                }
                11 -> {
                    val h = prop.height
                    val span = prop.depth
                    val legOffset = prop.width * 0.46f
                    val steelDark = floatArrayOf(0.24f, 0.26f, 0.30f)
                    for (sx in listOf(-legOffset, legOffset)) {
                        for (sz in listOf(-4.2f, 4.2f)) {
                            addOrientedBox(acc, base + right * sx + forward * sz + Vec3(0f, h * 0.5f, 0f), right, forward, 1.35f, h, 1.35f, prop.colorRgb, -1.04f)
                        }
                    }
                    addOrientedBox(acc, base + Vec3(0f, h * 0.82f, 0f), right, forward, prop.width + 2f, 2.2f, span * 2.1f, prop.colorRgb, -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, h * 0.98f, 0f), right, forward, 1.8f, 6.2f, 1.8f, steelDark, -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, h * 0.76f, 0f), right, forward, 3.2f, 2.4f, 4.2f, steelDark, 0f)
                    addOrientedBox(acc, base + Vec3(0f, h * 1.1f, 0f), right, forward, 1.4f, 1.4f, 1.4f, prop.accentRgb, 1.0f)
                }
                12 -> {
                    // Modern corrugated steel industrial warehouse depot + loading bay doors
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.5f, 0f), right, forward, prop.width, prop.height, prop.depth, prop.colorRgb, -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height + 0.4f, 0f), right, forward, prop.width * 1.04f, 0.8f, prop.depth * 1.04f, floatArrayOf(0.18f, 0.20f, 0.24f), -1.25f)
                    addOrientedBox(acc, base - right * (prop.width * 0.50f + 0.1f) + Vec3(0f, 2.4f, 0f), right, forward, 0.25f, 3.8f, prop.depth * 0.65f, floatArrayOf(0.12f, 0.14f, 0.16f), 0f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height - 1.2f, 0f), right, forward, prop.width + 0.2f, 0.6f, prop.depth * 0.9f, prop.accentRgb, 0.55f)
                }
                13 -> {
                    addOrientedBox(acc, base, right, forward, prop.width, prop.height, prop.depth, prop.colorRgb, -0.32f)
                    addOrientedBox(acc, base + Vec3(0f, 0.36f, 0f), right, forward, 0.35f, 0.08f, prop.depth, prop.accentRgb, 0.25f)
                    addOrientedBox(acc, base - right * (prop.width * 0.5f) + Vec3(0f, 0.6f, 0f), right, forward, 0.6f, 1.1f, prop.depth, floatArrayOf(0.32f, 0.34f, 0.38f), -1.25f)
                    addOrientedBox(acc, base + right * (prop.width * 0.5f) + Vec3(0f, 0.6f, 0f), right, forward, 0.6f, 1.1f, prop.depth, floatArrayOf(0.32f, 0.34f, 0.38f), -1.25f)
                }
                14 -> {
                    // Overhead elevated highway overpass deck crossing directly above main track
                    val deckH = 1.6f
                    val pierH = prop.height
                    addOrientedBox(acc, base, right, forward, prop.width, deckH, prop.depth, prop.colorRgb, -1.25f)
                    addOrientedBox(acc, base - right * (prop.width * 0.48f) + Vec3(0f, 1.35f, 0f), right, forward, 0.65f, 1.25f, prop.depth, floatArrayOf(0.34f, 0.36f, 0.40f), -1.25f)
                    addOrientedBox(acc, base + right * (prop.width * 0.48f) + Vec3(0f, 1.35f, 0f), right, forward, 0.65f, 1.25f, prop.depth, floatArrayOf(0.34f, 0.36f, 0.40f), -1.25f)
                    addOrientedBox(acc, base - right * (prop.width * 0.50f) - Vec3(0f, 0.45f, 0f), right, forward, 0.35f, 0.35f, 24f, prop.accentRgb, 0.95f)
                    addOrientedBox(acc, base + right * (prop.width * 0.50f) - Vec3(0f, 0.45f, 0f), right, forward, 0.35f, 0.35f, 24f, prop.accentRgb, 0.95f)
                    for (pz in listOf(-22.5f, 22.5f, -50f, 50f)) {
                        addOrientedBox(acc, base + forward * pz - Vec3(0f, pierH * 0.5f, 0f), right, forward, prop.width * 0.72f, pierH, 2.6f, floatArrayOf(0.26f, 0.28f, 0.32f), -1.25f)
                    }
                    for (lz in listOf(-36f, -12f, 12f, 36f)) {
                        addOrientedBox(acc, base + forward * lz + Vec3(0f, 4.8f, 0f), right, forward, 0.28f, 6.2f, 0.28f, floatArrayOf(0.28f, 0.30f, 0.36f), -1.04f)
                        addOrientedBox(acc, base + forward * lz + Vec3(0f, 7.9f, 0f), right, forward, 2.2f, 0.28f, 0.55f, floatArrayOf(1.0f, 0.92f, 0.74f), 1.0f)
                    }
                    addOrientedBox(acc, base - right * 2.5f + forward * 6f + Vec3(0f, 1.3f, 0f), right, forward, 1.8f, 0.75f, 5.2f, floatArrayOf(0.95f, 0.98f, 1.0f), 0.95f)
                    addOrientedBox(acc, base + right * 2.5f - forward * 14f + Vec3(0f, 1.3f, 0f), right, forward, 1.8f, 0.75f, 5.2f, floatArrayOf(1.0f, 0.14f, 0.18f), 0.95f)
                }
                15 -> {
                    // Sleek modern cantilevered Hollywood Hills glass villa (set back on elevated rock slope)
                    addOrientedBox(acc, base - Vec3(0f, 1.5f, 0f), right, forward, prop.width * 1.15f, 3.0f, prop.depth * 1.15f, floatArrayOf(0.26f, 0.28f, 0.32f), -1.25f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.35f, 0f), right, forward, prop.width, prop.height * 0.7f, prop.depth, prop.colorRgb, 0f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.38f, 0f), right, forward, prop.width + 0.16f, prop.height * 0.42f, prop.depth * 0.72f, floatArrayOf(0.18f, 0.28f, 0.40f), -2.0f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.78f, 0f), right, forward, prop.width * 1.18f, 0.85f, prop.depth * 1.12f, floatArrayOf(0.86f, 0.86f, 0.88f), 0f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.28f, 0f), right, forward, prop.width + 0.20f, 0.65f, prop.depth * 0.38f, prop.accentRgb, 0.48f)
                }
                17 -> {
                    // Realistic dark-steel highway EXIT / Fork Gantry Sign framing EVERY diverging BranchRoute!
                    val half = prop.width * 0.5f
                    val h = prop.height
                    val steelG = floatArrayOf(0.30f, 0.33f, 0.38f)
                    addOrientedBox(acc, base - right * half + Vec3(0f, h * 0.5f, 0f), right, forward, 0.65f, h, 0.72f, steelG, -1.04f)
                    addOrientedBox(acc, base + right * half + Vec3(0f, h * 0.5f, 0f), right, forward, 0.65f, h, 0.72f, steelG, -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, h, 0f), right, forward, prop.width + 1.1f, 1.65f, prop.depth * 0.78f, floatArrayOf(0.10f, 0.28f, 0.20f), -0.15f)
                    // Clean slim overhead accent strip (matches authentic highway signage, zero neon box glare!)
                    addOrientedBox(acc, base + Vec3(0f, h - 0.56f, 0f), right, forward, prop.width * 0.90f, 0.26f, prop.depth * 0.84f, prop.accentRgb, 0.28f)
                    addOrientedBox(acc, base + Vec3(0f, h + 0.16f, 0f), right, forward, prop.width * 0.72f, 0.42f, prop.depth * 0.84f, floatArrayOf(0.90f, 0.92f, 0.94f), 0.12f)
                }
                18 -> {
                    // Sleek modern white Wind Turbine tower + rotor blades
                    val h = prop.height
                    acc.cylinderY(base.x, base.y, base.z, 1.2f, 0.55f, h, 8, prop.colorRgb[0], prop.colorRgb[1], prop.colorRgb[2], 1f, -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, h, 0f), right, forward, 1.8f, 1.6f, 3.8f, prop.colorRgb, 0f)
                    val hub = base + Vec3(0f, h, 0f) + forward * 1.9f
                    for (b in 0..2) {
                        val ang = b * (2f * PI.toFloat() / 3f) + 0.4f
                        val bDir = right * cos(ang) + Vec3(0f, 1f, 0f) * sin(ang)
                        addOrientedBox(acc, hub + bDir * 6.5f, bDir, forward, 13.0f, 0.65f, 0.28f, prop.colorRgb, 0f)
                    }
                    addOrientedBox(acc, hub, right, forward, 0.9f, 0.9f, 0.9f, prop.accentRgb, 0.8f)
                }
                19 -> {
                    // Iconic Coastal Lighthouse Tower with red/white bands & bright rotating beacon lantern
                    val h = prop.height
                    val bands = 4
                    val bh = h / bands
                    for (bi in 0 until bands) {
                        val col = if (bi % 2 == 0) prop.colorRgb else prop.accentRgb
                        val rBot = 3.8f - bi * 0.45f
                        val rTop = 3.8f - (bi + 1) * 0.45f
                        acc.cylinderY(base.x, base.y + bi * bh, base.z, rBot, rTop, bh, 10, col[0], col[1], col[2], 1f, -1.25f)
                    }
                    acc.cylinderY(base.x, base.y + h, base.z, 2.4f, 2.4f, 3.0f, 10, 1.0f, 0.96f, 0.80f, 1f, 1.0f)
                    acc.cylinderY(base.x, base.y + h + 3.0f, base.z, 2.7f, 0.2f, 2.4f, 10, 0.14f, 0.16f, 0.20f, 1f, 0f)
                }
                20 -> {
                    // Lush curved sunlit Palm Tree with gently arching drooping fronds (compact mobile geometry)
                    val h = prop.height
                    acc.cylinderY(base.x, base.y, base.z, 0.40f, 0.24f, h * 0.50f, 5, prop.accentRgb[0], prop.accentRgb[1], prop.accentRgb[2], 1f, -1.25f)
                    acc.cylinderY(base.x + 0.14f, base.y + h * 0.48f, base.z - 0.10f, 0.25f, 0.16f, h * 0.40f, 5, prop.accentRgb[0] * 1.06f, prop.accentRgb[1] * 1.04f, prop.accentRgb[2] * 1.02f, 1f, -1.25f)
                    val top = base + Vec3(0.14f, h * 0.87f, -0.10f)
                    val frondCount = 7
                    for (f in 0 until frondCount) {
                        val ang = f * (2f * PI.toFloat() / frondCount) + 0.25f
                        val dir = Vec3(cos(ang), 0f, sin(ang))
                        val side = Vec3(-dir.z, 0f, dir.x)
                        val pMid = top + dir * 2.1f + Vec3(0f, 0.55f, 0f)
                        val pTip = top + dir * 4.4f - Vec3(0f, 1.05f, 0f)
                        val lightG = floatArrayOf((prop.colorRgb[0] * 1.08f).coerceAtMost(1f), (prop.colorRgb[1] * 1.15f).coerceAtMost(1f), (prop.colorRgb[2] * 0.92f).coerceAtMost(1f))
                        val darkG = floatArrayOf(prop.colorRgb[0] * 0.78f, prop.colorRgb[1] * 0.90f, prop.colorRgb[2] * 0.74f)
                        acc.quad(top - side * 0.34f, top + side * 0.34f, pMid + side * 0.72f, pMid - side * 0.72f, lightG[0], lightG[1], lightG[2], 1f, 0f)
                        acc.tri(pMid - side * 0.68f, pMid + side * 0.68f, pTip, darkG[0], darkG[1], darkG[2], 1f, 0f)
                    }
                    acc.smoothEllipsoid(top.x, top.y - 0.15f, top.z, 0.50f, 0.45f, 0.50f, 5, 3, 0.28f, 0.20f, 0.12f, 0f, -0.25f)
                }
                21 -> {
                    // Overhead glass pedestrian skywalk spanning across urban boulevard
                    addOrientedBox(acc, base, right, forward, prop.width, prop.height, prop.depth, prop.colorRgb, -2.0f)
                    addOrientedBox(acc, base - Vec3(0f, prop.height * 0.5f, 0f), right, forward, prop.width, 0.55f, prop.depth * 1.06f, floatArrayOf(0.18f, 0.20f, 0.24f), -1.04f)
                    addOrientedBox(acc, base - Vec3(0f, prop.height * 0.42f, 0f), right, forward, prop.width * 0.96f, 0.28f, prop.depth + 0.18f, prop.accentRgb, 0.90f)
                }
                22 -> {
                    // Iconic Vermilion Japanese Torii Gate spanning the dawn mountain pass
                    val half = prop.width * 0.46f
                    val h = prop.height
                    val darkStone = floatArrayOf(0.14f, 0.14f, 0.17f)
                    val red = prop.colorRgb
                    val blackCap = prop.accentRgb
                    for (side in listOf(-1f, 1f)) {
                        val px = base + right * (side * half)
                        acc.cylinderY(px.x, px.y, px.z, 0.86f, 0.72f, 1.8f, 10, darkStone[0], darkStone[1], darkStone[2], 1f, -1.25f)
                        acc.cylinderY(px.x, px.y + 1.8f, px.z, 0.62f, 0.52f, h - 1.8f, 10, red[0], red[1], red[2], 1f, -0.35f)
                    }
                    // Lower tie beam (nuki)
                    addOrientedBox(acc, base + Vec3(0f, h * 0.76f, 0f), right, forward, prop.width * 1.16f, 0.68f, 0.62f, red, -0.35f)
                    // Upper lintel (kasagi) + slightly upswept black roof cap
                    addOrientedBox(acc, base + Vec3(0f, h - 0.1f, 0f), right, forward, prop.width * 1.24f, 0.88f, 1.05f, red, -0.35f)
                    addOrientedBox(acc, base + Vec3(0f, h + 0.52f, 0f), right, forward, prop.width * 1.32f, 0.48f, 1.32f, blackCap, -0.25f)
                    // Center tablet plaque (gakuzuka)
                    addOrientedBox(acc, base + Vec3(0f, h * 0.87f, 0f), right, forward, 1.35f, 1.75f, 0.72f, blackCap, -0.25f)
                    addOrientedBox(acc, base + Vec3(0f, h * 0.87f, 0f), right, forward, 0.82f, 1.18f, 0.82f, floatArrayOf(0.95f, 0.76f, 0.24f), 0.35f)
                }
                23 -> {
                    // Organic branching Sakura Cherry Tree with pale blush/cream layered blossom sprays (smooth normals, ZERO low-poly pink balls!)
                    val seed = (prop.pos.x * 0.17f + prop.pos.z * 0.23f)
                    addBranchingTree(acc, base, prop.height, prop.width * 0.56f, prop.accentRgb, prop.colorRgb, isBlossom = true, seed = seed)
                }
                24 -> {
                    // Lush branching emerald broadleaf/maple/rainforest canopy tree with smooth shaded multi-puff crown
                    val seed = (prop.pos.x * 0.19f - prop.pos.z * 0.11f)
                    addBranchingTree(acc, base, prop.height, prop.width * 0.58f, prop.accentRgb, prop.colorRgb, isBlossom = false, seed = seed)
                }
                25 -> {
                    // Iconic Desert Saguaro Cactus with twin curved upward arms (compact mobile geometry)
                    val h = prop.height
                    val g = prop.colorRgb
                    acc.cylinderY(base.x, base.y, base.z, 0.42f, 0.38f, h, 5, g[0], g[1], g[2], 1f, -0.15f)
                    acc.cylinderY(base.x, base.y + h, base.z, 0.38f, 0.08f, 0.32f, 5, g[0], g[1], g[2], 1f, -0.15f)
                    // Right arm
                    val armRBase = base + right * 0.72f + Vec3(0f, h * 0.42f, 0f)
                    addOrientedBox(acc, base + right * 0.40f + Vec3(0f, h * 0.42f, 0f), right, forward, 0.78f, 0.52f, 0.52f, g, -0.15f)
                    acc.cylinderY(armRBase.x, armRBase.y, armRBase.z, 0.28f, 0.24f, h * 0.36f, 5, g[0], g[1], g[2], 1f, -0.15f)
                    // Left arm
                    val armLBase = base - right * 0.68f + Vec3(0f, h * 0.56f, 0f)
                    addOrientedBox(acc, base - right * 0.38f + Vec3(0f, h * 0.56f, 0f), right, forward, 0.72f, 0.48f, 0.48f, g, -0.15f)
                    acc.cylinderY(armLBase.x, armLBase.y, armLBase.z, 0.26f, 0.22f, h * 0.28f, 5, g[0], g[1], g[2], 1f, -0.15f)
                }
                26 -> {
                    // Ancient Mossy Stone Viaduct Arch spanning over tropical rainforest gorge
                    val half = prop.width * 0.40f
                    val h = prop.height
                    val stone = prop.colorRgb
                    val moss = prop.accentRgb
                    for (side in listOf(-1f, 1f)) {
                        addOrientedBox(acc, base + right * (side * half) + Vec3(0f, h * 0.5f, 0f), right, forward, 4.4f, h, prop.depth, stone, -1.28f)
                        addOrientedBox(acc, base + right * (side * (half - 1.4f)) + Vec3(0f, h * 0.80f, 0f), right, forward, 3.0f, 2.2f, prop.depth * 0.94f, stone, -1.28f)
                    }
                    // Heavy stone upper bridge deck + parapet
                    addOrientedBox(acc, base + Vec3(0f, h, 0f), right, forward, prop.width, 2.4f, prop.depth * 1.05f, stone, -1.28f)
                    addOrientedBox(acc, base + Vec3(0f, h + 1.45f, 0f), right, forward, prop.width * 1.02f, 0.85f, prop.depth * 1.08f, moss, -0.25f)
                    // Lush hanging moss drape strips
                    for (mx in listOf(-half * 0.55f, -half * 0.15f, half * 0.28f, half * 0.62f)) {
                        addOrientedBox(acc, base + right * mx + forward * (prop.depth * 0.55f) + Vec3(0f, h - 1.4f, 0f), right, forward, 1.8f, 2.8f, 0.45f, moss, 0f)
                        addOrientedBox(acc, base + right * mx - forward * (prop.depth * 0.55f) + Vec3(0f, h - 1.4f, 0f), right, forward, 1.8f, 2.8f, 0.45f, moss, 0f)
                    }
                }
                27 -> {
                    // Detailed residential house / suburban villa / alpine chalet with pitched roof, porch, windows & garden wall
                    val w = prop.width
                    val h = prop.height
                    val d = prop.depth
                    val wall = prop.colorRgb
                    val roof = prop.accentRgb
                    // Low stone plinth + garden hedge base
                    addOrientedBox(acc, base + Vec3(0f, 0.45f, 0f), right, forward, w * 1.12f, 0.9f, d * 1.12f, floatArrayOf(0.40f, 0.39f, 0.37f), -1.25f)
                    // Main house body
                    addOrientedBox(acc, base + Vec3(0f, h * 0.5f, 0f), right, forward, w, h, d, wall, -0.25f)
                    // Pitched gabled roof (sloped frustum with overhanging eaves!)
                    addFrustum(acc, base + Vec3(0f, h - 0.1f, 0f), right, forward, w * 0.58f, d * 0.58f, w * 0.10f, d * 0.52f, h * 0.52f, roof, -1.25f)
                    // Warm lit glass windows on front & rear facades
                    val winCol = floatArrayOf(0.22f, 0.32f, 0.44f)
                    val warmWin = floatArrayOf(1.0f, 0.88f, 0.62f)
                    for (sideZ in listOf(-1f, 1f)) {
                        for (wx in listOf(-w * 0.28f, w * 0.28f)) {
                            addOrientedBox(acc, base + right * wx + forward * (sideZ * (d * 0.50f + 0.06f)) + Vec3(0f, h * 0.62f, 0f), right, forward, w * 0.22f, h * 0.24f, 0.12f, if (track.trackId == TrackId.SUNSET_SUBURBS) warmWin else winCol, if (track.trackId == TrackId.SUNSET_SUBURBS) 0.42f else -0.6f)
                        }
                    }
                    // Timber front door + garage bay trim
                    addOrientedBox(acc, base - forward * (d * 0.50f + 0.07f) + Vec3(0f, 1.35f, 0f), right, forward, 1.55f, 2.7f, 0.16f, floatArrayOf(0.28f, 0.18f, 0.12f), 0f)
                }
                28 -> {
                    // Authentic stacked industrial shipping container yard block (corrugated ribbed steel -1.04f)
                    val boxH = 3.1f
                    val layers = (prop.height / boxH).toInt().coerceIn(2, 4)
                    val palette = arrayOf(
                        floatArrayOf(0.78f, 0.20f, 0.16f),
                        floatArrayOf(0.14f, 0.40f, 0.72f),
                        floatArrayOf(0.92f, 0.66f, 0.14f),
                        floatArrayOf(0.14f, 0.56f, 0.46f)
                    )
                    val baseIdx = ((base.x * 0.13f + base.z * 0.17f).toInt() and 0x7fffffff) % palette.size
                    for (l in 0 until layers) {
                        val cCol = if (l == 0) prop.colorRgb else palette[(baseIdx + l) % palette.size]
                        val center = base + Vec3(0f, l * boxH + boxH * 0.5f, 0f)
                        addOrientedBox(acc, center, right, forward, prop.width, boxH - 0.14f, prop.depth, cCol, -1.04f)
                        // Steel corner castings + vertical cargo door locking bars
                        for (cx in listOf(-1f, 1f)) {
                            addOrientedBox(acc, center + right * (cx * (prop.width * 0.49f)) + forward * (prop.depth * 0.50f), right, forward, 0.24f, boxH - 0.10f, 0.24f, floatArrayOf(0.22f, 0.24f, 0.28f), -1.04f)
                            addOrientedBox(acc, center + right * (cx * (prop.width * 0.49f)) - forward * (prop.depth * 0.50f), right, forward, 0.24f, boxH - 0.10f, 0.24f, floatArrayOf(0.22f, 0.24f, 0.28f), -1.04f)
                        }
                        addOrientedBox(acc, center + forward * (prop.depth * 0.51f) - right * (prop.width * 0.12f), right, forward, 0.10f, boxH * 0.86f, 0.10f, floatArrayOf(0.76f, 0.78f, 0.82f), -0.6f)
                        addOrientedBox(acc, center + forward * (prop.depth * 0.51f) + right * (prop.width * 0.12f), right, forward, 0.10f, boxH * 0.86f, 0.10f, floatArrayOf(0.76f, 0.78f, 0.82f), -0.6f)
                    }
                }
                29 -> {
                    // Wide industrial port logistics warehouse with loading bay roll-up doors & skylight strip
                    val w = prop.width
                    val h = prop.height
                    val d = prop.depth
                    addOrientedBox(acc, base + Vec3(0f, h * 0.5f, 0f), right, forward, w, h, d, prop.colorRgb, -1.04f)
                    addFrustum(acc, base + Vec3(0f, h, 0f), right, forward, w * 0.52f, d * 0.52f, w * 0.48f, d * 0.24f, 2.6f, floatArrayOf(0.26f, 0.28f, 0.32f), -1.04f)
                    // 3 recessed dark loading dock doors
                    for (dx in listOf(-w * 0.30f, 0f, w * 0.30f)) {
                        addOrientedBox(acc, base + right * dx - forward * (d * 0.50f + 0.08f) + Vec3(0f, 2.6f, 0f), right, forward, w * 0.20f, 4.8f, 0.18f, floatArrayOf(0.14f, 0.16f, 0.19f), -1.04f)
                        addOrientedBox(acc, base + right * dx - forward * (d * 0.50f + 0.18f) + Vec3(0f, 5.2f, 0f), right, forward, w * 0.22f, 0.35f, 0.28f, prop.accentRgb, 0.65f)
                    }
                    // Clerestory bright safety band along upper facade
                    addOrientedBox(acc, base + Vec3(0f, h - 1.5f, 0f), right, forward, w + 0.16f, 1.1f, d + 0.16f, prop.accentRgb, 0.28f)
                }
                30 -> {
                    // Wide overhead TV screen gantry for Atelier des Merveilles
                    val w = prop.width
                    val h = prop.height
                    val halfSpan = w * 0.50f
                    val steel = floatArrayOf(0.18f, 0.21f, 0.26f)
                    addOrientedBox(acc, base - right * halfSpan + Vec3(0f, h * 0.5f, 0f), right, forward, 1.1f, h, 1.1f, steel, -1.04f)
                    addOrientedBox(acc, base + right * halfSpan + Vec3(0f, h * 0.5f, 0f), right, forward, 1.1f, h, 1.1f, steel, -1.04f)
                    addOrientedBox(acc, base + Vec3(0f, h * 0.94f, 0f), right, forward, w + 1.4f, 0.85f, 1.25f, steel, -1.04f)
                    // TV housing frame hanging cleanly above road clearance (recessed behind ad quads!)
                    addOrientedBox(acc, base + Vec3(0f, h * 0.82f, 0f), right, forward, w * 0.86f, 5.2f, prop.depth * 0.88f, prop.colorRgb, -0.25f)
                    addOrientedBox(acc, base + Vec3(0f, h * 0.82f, 0f), right, forward, w * 0.88f, 5.45f, prop.depth * 0.62f, prop.accentRgb, 0.75f)
                }
                31 -> {
                    // Continuous football-stadium LED perimeter board backing on steel legs (bright frame, never dead black!)
                    val legH = 1.15f
                    val legCol = floatArrayOf(0.32f, 0.36f, 0.44f)
                    val legX = prop.width * 0.40f
                    addOrientedBox(acc, base - right * legX + Vec3(0f, legH * 0.5f, 0f), right, forward, 0.24f, legH, 0.24f, legCol, -1.04f)
                    addOrientedBox(acc, base + right * legX + Vec3(0f, legH * 0.5f, 0f), right, forward, 0.24f, legH, 0.24f, legCol, -1.04f)
                    val cy = legH + prop.height * 0.5f
                    addOrientedBox(acc, base + Vec3(0f, cy, 0f), right, forward, prop.width, prop.height, prop.depth * 0.52f, prop.colorRgb, -0.99f)
                    addOrientedBox(acc, base + Vec3(0f, legH + prop.height + 0.08f, 0f), right, forward, prop.width, 0.14f, prop.depth * 0.85f, prop.accentRgb, 0.92f)
                    addOrientedBox(acc, base + Vec3(0f, legH - 0.06f, 0f), right, forward, prop.width, 0.12f, prop.depth * 0.80f, prop.accentRgb, 0.80f)
                }
                32 -> {
                    // Realistic colorful beach umbrella + white lounge chair on golden sand
                    val poleH = prop.height * 0.82f
                    acc.cylinderY(base.x, base.y, base.z, 0.09f, 0.08f, poleH, 5, 0.78f, 0.78f, 0.82f, 1f, -0.35f)
                    val topY = base.y + poleH
                    val canopyR = prop.width * 0.48f
                    acc.cylinderY(base.x, topY - 0.72f, base.z, canopyR, 0.18f, 0.92f, 8, prop.colorRgb[0], prop.colorRgb[1], prop.colorRgb[2], 1f, 0.05f)
                    // Striped cream inner trim ring
                    acc.cylinderY(base.x, topY - 0.76f, base.z, canopyR * 1.02f, canopyR * 0.90f, 0.16f, 8, prop.accentRgb[0], prop.accentRgb[1], prop.accentRgb[2], 1f, 0.08f)
                    // Lounger chair beside umbrella
                    addOrientedBox(acc, base + right * 1.45f + Vec3(0f, 0.36f, 0f), right, forward, 1.0f, 0.28f, 2.3f, prop.accentRgb, -0.25f)
                }
                33 -> {
                    // Iconic coastal Lifeguard Watchtower on wooden stilts with cyan pitched roof
                    val stiltH = prop.height * 0.44f
                    val cw = prop.width * 0.62f
                    val cd = prop.depth * 0.62f
                    val wood = floatArrayOf(0.84f, 0.72f, 0.56f)
                    for (sx in listOf(-1f, 1f)) {
                        for (sz in listOf(-1f, 1f)) {
                            addOrientedBox(acc, base + right * (sx * cw * 0.44f) + forward * (sz * cd * 0.44f) + Vec3(0f, stiltH * 0.5f, 0f), right, forward, 0.36f, stiltH, 0.36f, wood, -0.45f)
                        }
                    }
                    // Deck platform
                    addOrientedBox(acc, base + Vec3(0f, stiltH + 0.18f, 0f), right, forward, prop.width * 0.94f, 0.36f, prop.depth * 0.94f, wood, -0.35f)
                    // White cabin body
                    val cabH = prop.height * 0.36f
                    addOrientedBox(acc, base + Vec3(0f, stiltH + 0.36f + cabH * 0.5f, 0f), right, forward, cw, cabH, cd, prop.colorRgb, -0.15f)
                    // Panoramic blue glass observation band
                    addOrientedBox(acc, base + Vec3(0f, stiltH + 0.36f + cabH * 0.62f, 0f), right, forward, cw * 1.02f, cabH * 0.32f, cd * 1.02f, floatArrayOf(0.18f, 0.58f, 0.78f), 0.15f)
                    // Turquoise sloped roof
                    addFrustum(acc, base + Vec3(0f, stiltH + 0.36f + cabH, 0f), right, forward, cw * 0.66f, cd * 0.66f, cw * 0.14f, cd * 0.24f, prop.height * 0.20f, prop.accentRgb, -0.10f)
                }
                34 -> {
                    // Coastal granite/coral boulder peeking out of turquoise water with white sea-foam skirt
                    acc.cylinderY(base.x, base.y + 0.6f, base.z, prop.width * 0.56f, prop.width * 0.44f, 0.22f, 7, prop.accentRgb[0], prop.accentRgb[1], prop.accentRgb[2], 1f, 0.22f)
                    acc.smoothEllipsoid(base.x, base.y + prop.height * 0.45f, base.z, prop.width * 0.44f, prop.height * 0.52f, prop.depth * 0.44f, 6, 4, prop.colorRgb[0], prop.colorRgb[1], prop.colorRgb[2], 0f, -1.25f)
                }
                else -> {
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.5f, 0f), right, forward, prop.width, prop.height, prop.depth, prop.colorRgb, -1.04f)
                }
            }
        }
        return acc.build()
    }

    /** Smooth ridged organic mountain or stratified flat-topped mesa with per-vertex normals & elevation colors. */
    private fun addSculptedMountain(
        acc: MeshAccumulator,
        base: Vec3, right: Vec3, forward: Vec3,
        rx: Float, rz: Float, h: Float,
        lowCol: FloatArray, highCol: FloatArray,
        isMesa: Boolean, isSnowCapped: Boolean, seed: Float,
        segs: Int = 9, rings: Int = 3
    ) {
        val up = Vec3(0f, 1f, 0f)
        val broadRx = rx
        val broadRz = rz
        val naturalH = if (isMesa) h * 0.48f else h * 0.68f
        fun ringRadiusFactor(t: Float): Float = if (isMesa) {
            when {
                t < 0.30f -> 1.0f - t * 0.22f
                t < 0.62f -> 0.93f - (t - 0.30f) * 0.18f
                t < 0.82f -> 0.87f - (t - 0.62f) * 0.12f
                else -> 0.85f - (t - 0.82f) * 0.14f
            }
        } else {
            // Broad natural parabolic mountain shoulders with rounded ridgeline crest (never sharp cones!)
            val shoulder = (1f - t * t * 0.82f).coerceAtLeast(0.22f)
            val taper = (1f - t * 0.62f).coerceAtLeast(0.24f)
            (shoulder * 0.62f + taper * 0.38f).coerceAtLeast(0.22f)
        }
        fun vertexAt(segIdx: Int, ringIdx: Int): Pair<Vec3, FloatArray> {
            val ang = (segIdx.toFloat() / segs) * 2f * PI.toFloat()
            val t = ringIdx.toFloat() / rings
            val ridge = (1f +
                0.14f * sin(ang * 2f + seed) +
                0.08f * cos(ang * 4f - seed * 1.3f + t * 1.7f) +
                0.04f * sin(ang * 6f + seed * 0.7f - t * 2.2f)).coerceIn(0.76f, 1.24f)
            val rf = ringRadiusFactor(t) * ridge
            val hWobble = if (isMesa && ringIdx == rings) 0f else (sin(ang * 2f + seed * 0.6f) * 0.09f + cos(ang * 3f - seed) * 0.05f) * naturalH * t * (1f - t * 0.25f)
            val py = (t * naturalH + hWobble).coerceAtLeast(0f)
            val p = base + right * (cos(ang) * broadRx * rf) + forward * (sin(ang) * broadRz * rf) + up * py
            val snowBlend = when {
                isMesa -> (t * 0.75f).coerceIn(0f, 1f)
                isSnowCapped -> ((t - 0.52f) / 0.28f).coerceIn(0f, 1f)
                else -> (t * 0.85f).coerceIn(0f, 1f)
            }
            val col = floatArrayOf(
                (lowCol[0] * (1f - snowBlend) + highCol[0] * snowBlend).coerceIn(0f, 1f),
                (lowCol[1] * (1f - snowBlend) + highCol[1] * snowBlend).coerceIn(0f, 1f),
                (lowCol[2] * (1f - snowBlend) + highCol[2] * snowBlend).coerceIn(0f, 1f)
            )
            return p to col
        }
        fun normalAt(segIdx: Int, ringIdx: Int): Vec3 {
            val ang = (segIdx.toFloat() / segs) * 2f * PI.toFloat()
            val slope = if (isMesa) 0.24f else 0.58f
            return (right * cos(ang) + forward * sin(ang) + up * slope).normalized()
        }
        for (ri in 0 until rings) {
            for (si in 0 until segs) {
                val (p0, c0) = vertexAt(si, ri)
                val (p1, c1) = vertexAt(si + 1, ri)
                val (p2, c2) = vertexAt(si + 1, ri + 1)
                val (p3, c3) = vertexAt(si, ri + 1)
                val n0 = normalAt(si, ri)
                val n1 = normalAt(si + 1, ri)
                val n2 = normalAt(si + 1, ri + 1)
                val n3 = normalAt(si, ri + 1)
                acc.smoothQuad(p0, n0, c0, p1, n1, c1, p2, n2, c2, p3, n3, c3, 1f, -1.28f)
            }
        }
        // Cap plateau / peak summit cleanly
        val topCenter = base + up * (naturalH + if (isMesa) 0f else naturalH * 0.06f)
        val topCol = if (isMesa) {
            floatArrayOf((highCol[0] * 1.04f).coerceAtMost(1f), (highCol[1] * 0.98f).coerceAtMost(1f), (highCol[2] * 0.92f).coerceAtMost(1f))
        } else highCol
        for (si in 0 until segs) {
            val (p0, c0) = vertexAt(si, rings)
            val (p1, c1) = vertexAt(si + 1, rings)
            acc.vertex(topCenter.x, topCenter.y, topCenter.z, 0f, 1f, 0f, topCol[0], topCol[1], topCol[2], 1f, -1.28f)
            acc.vertex(p1.x, p1.y, p1.z, 0f, 1f, 0f, c1[0], c1[1], c1[2], 1f, -1.28f)
            acc.vertex(p0.x, p0.y, p0.z, 0f, 1f, 0f, c0[0], c0[1], c0[2], 1f, -1.28f)
        }
    }

    /** Organic branching tree with tapered trunk, angled limbs & layered dappled foliage/blossom clusters (mobile-budgeted). */
    private fun addBranchingTree(
        acc: MeshAccumulator,
        base: Vec3, h: Float, crownR: Float,
        trunkCol: FloatArray, leafCol: FloatArray,
        isBlossom: Boolean, seed: Float
    ) {
        val leanX = sin(seed) * 0.30f
        val leanZ = cos(seed * 1.3f) * 0.30f
        acc.cylinderY(base.x, base.y, base.z, 0.44f, 0.22f, h * 0.56f, 5, trunkCol[0], trunkCol[1], trunkCol[2], 1f, -1.28f)
        val mid = Vec3(base.x + leanX * 0.45f, base.y + h * 0.46f, base.z + leanZ * 0.45f)
        val branchCount = 3
        val brightCol = if (isBlossom) {
            floatArrayOf((leafCol[0] * 1.04f).coerceAtMost(1f), (leafCol[1] * 1.18f).coerceAtMost(1f), (leafCol[2] * 1.16f).coerceAtMost(1f))
        } else {
            floatArrayOf((leafCol[0] * 1.24f).coerceAtMost(1f), (leafCol[1] * 1.18f).coerceAtMost(1f), (leafCol[2] * 1.10f).coerceAtMost(1f))
        }
        val shadeCol = if (isBlossom) {
            floatArrayOf(leafCol[0] * 0.88f, leafCol[1] * 0.78f, leafCol[2] * 0.84f)
        } else {
            floatArrayOf(leafCol[0] * 0.72f, leafCol[1] * 0.78f, leafCol[2] * 0.70f)
        }
        for (bi in 0 until branchCount) {
            val ang = bi * (2f * PI.toFloat() / branchCount) + seed * 0.8f
            val dir = Vec3(cos(ang), 0.72f, sin(ang)).normalized()
            val limbEnd = mid + dir * (crownR * 0.62f) + Vec3(0f, h * 0.14f, 0f)
            val rightAxis = Vec3(-sin(ang), 0f, cos(ang)) * 0.14f
            val sideUp = Vec3(0f, 0.14f, 0f)
            acc.quad(mid - rightAxis, mid + rightAxis, limbEnd + rightAxis * 0.6f, limbEnd - rightAxis * 0.6f, trunkCol[0], trunkCol[1], trunkCol[2], 1f, -1.28f)
            acc.quad(mid - sideUp, mid + sideUp, limbEnd + sideUp * 0.6f, limbEnd - sideUp * 0.6f, trunkCol[0] * 0.88f, trunkCol[1] * 0.88f, trunkCol[2] * 0.88f, 1f, -1.28f)
            val puffCol = if (bi % 2 == 0) leafCol else shadeCol
            acc.smoothEllipsoid(
                limbEnd.x, limbEnd.y + crownR * 0.12f, limbEnd.z,
                crownR * 0.74f, crownR * 0.48f, crownR * 0.70f,
                segs = 6, rings = 3,
                puffCol[0], puffCol[1], puffCol[2], seed + bi * 1.7f, -3.05f
            )
        }
        // Full sunlit upper canopy crest bridging the limbs seamlessly
        acc.smoothEllipsoid(
            mid.x, base.y + h * 0.78f, mid.z,
            crownR * 0.96f, crownR * 0.56f, crownR * 0.92f,
            segs = 6, rings = 3,
            brightCol[0], brightCol[1], brightCol[2], seed + 4.1f, -3.05f
        )
    }

    /** Organic scalloped evergreen conifer pine with smooth blended normals & optional snow caps (mobile-budgeted). */
    private fun addSculptedPine(
        acc: MeshAccumulator,
        base: Vec3, h: Float, baseR: Float,
        trunkCol: FloatArray, leafCol: FloatArray,
        isSnowy: Boolean, seed: Float
    ) {
        acc.cylinderY(base.x, base.y, base.z, 0.52f, 0.30f, h * 0.34f, 5, trunkCol[0], trunkCol[1], trunkCol[2], 1f, -1.28f)
        val tiers = 3
        val segs = 6
        val up = Vec3(0f, 1f, 0f)
        for (ti in 0 until tiers) {
            val frac = ti.toFloat() / tiers
            val ty = base.y + h * (0.20f + frac * 0.50f)
            val th = h * (0.40f - frac * 0.05f)
            val rBot = baseR * (1.02f - frac * 0.26f)
            val rTop = if (ti == tiers - 1) 0.08f else rBot * 0.26f
            val tone = 0.84f + frac * 0.24f
            val col = floatArrayOf((leafCol[0] * tone).coerceAtMost(1f), (leafCol[1] * tone).coerceAtMost(1f), (leafCol[2] * tone).coerceAtMost(1f))
            val topCol = if (isSnowy) floatArrayOf(0.92f, 0.96f, 1.0f) else floatArrayOf((col[0] * 1.14f).coerceAtMost(1f), (col[1] * 1.14f).coerceAtMost(1f), (col[2] * 1.10f).coerceAtMost(1f))
            val apex = Vec3(base.x, ty + th, base.z)
            for (si in 0 until segs) {
                val a0 = (si.toFloat() / segs) * 2f * PI.toFloat()
                val a1 = ((si + 1).toFloat() / segs) * 2f * PI.toFloat()
                val s0 = 0.86f + 0.18f * sin(a0 * 3f + seed + ti * 1.2f)
                val s1 = 0.86f + 0.18f * sin(a1 * 3f + seed + ti * 1.2f)
                val p0 = Vec3(base.x + cos(a0) * rBot * s0, ty - 0.35f * (1f - s0), base.z + sin(a0) * rBot * s0)
                val p1 = Vec3(base.x + cos(a1) * rBot * s1, ty - 0.35f * (1f - s1), base.z + sin(a1) * rBot * s1)
                val q0 = Vec3(base.x + cos(a0) * rTop, ty + th, base.z + sin(a0) * rTop)
                val q1 = Vec3(base.x + cos(a1) * rTop, ty + th, base.z + sin(a1) * rTop)
                val n0 = Vec3(cos(a0), 0.42f, sin(a0)).normalized()
                val n1 = Vec3(cos(a1), 0.42f, sin(a1)).normalized()
                val nTop = (up * 0.85f + n0 * 0.15f).normalized()
                if (ti == tiers - 1) {
                    acc.vertex(p0.x, p0.y, p0.z, n0.x, n0.y, n0.z, col[0], col[1], col[2], 1f, -3.05f)
                    acc.vertex(p1.x, p1.y, p1.z, n1.x, n1.y, n1.z, col[0], col[1], col[2], 1f, -3.05f)
                    acc.vertex(apex.x, apex.y, apex.z, 0f, 1f, 0f, topCol[0], topCol[1], topCol[2], 1f, -3.05f)
                } else {
                    acc.smoothQuad(p0, n0, col, p1, n1, col, q1, nTop, topCol, q0, nTop, topCol, 1f, -3.05f)
                }
            }
        }
    }

    /** Helper for natural multi-tier stepped mesas, ridges & mountain massifs (replaces pointy pyramids). */
    private fun addFrustum(
        acc: MeshAccumulator,
        base: Vec3, right: Vec3, forward: Vec3,
        brx: Float, brz: Float, trx: Float, trz: Float,
        h: Float, rgb: FloatArray, emissive: Float
    ) {
        val top = base + Vec3(0f, h, 0f)
        val b0 = base - right * brx - forward * brz
        val b1 = base + right * brx - forward * brz
        val b2 = base + right * brx + forward * brz
        val b3 = base - right * brx + forward * brz
        val t0 = top - right * trx - forward * trz
        val t1 = top + right * trx - forward * trz
        val t2 = top + right * trx + forward * trz
        val t3 = top - right * trx + forward * trz
        acc.quad(b0, b1, t1, t0, rgb[0] * 0.94f, rgb[1] * 0.94f, rgb[2] * 0.94f, 1f, emissive)
        acc.quad(b1, b2, t2, t1, rgb[0] * 0.86f, rgb[1] * 0.86f, rgb[2] * 0.86f, 1f, emissive)
        acc.quad(b2, b3, t3, t2, rgb[0] * 0.98f, rgb[1] * 0.98f, rgb[2] * 0.98f, 1f, emissive)
        acc.quad(b3, b0, t0, t3, rgb[0] * 0.88f, rgb[1] * 0.88f, rgb[2] * 0.88f, 1f, emissive)
        acc.quad(t0, t1, t2, t3, (rgb[0] * 1.06f).coerceAtMost(1f), (rgb[1] * 1.06f).coerceAtMost(1f), (rgb[2] * 1.06f).coerceAtMost(1f), 1f, emissive, Vec3(0f, 1f, 0f))
    }

    private fun addOrientedBox(
        acc: MeshAccumulator,
        center: Vec3, right: Vec3, forward: Vec3,
        w: Float, h: Float, d: Float,
        rgb: FloatArray, emissive: Float
    ) {
        val up = Vec3(0f, 1f, 0f)
        val rx = right * (w * 0.5f)
        val ry = up * (h * 0.5f)
        val rz = forward * (d * 0.5f)
        val v0 = center - rx - ry + rz
        val v1 = center + rx - ry + rz
        val v2 = center + rx + ry + rz
        val v3 = center - rx + ry + rz
        val v4 = center - rx - ry - rz
        val v5 = center + rx - ry - rz
        val v6 = center + rx + ry - rz
        val v7 = center - rx + ry - rz

        acc.quad(v0, v1, v2, v3, rgb[0], rgb[1], rgb[2], 1f, emissive, forward)
        acc.quad(v5, v4, v7, v6, rgb[0], rgb[1], rgb[2], 1f, emissive, forward * -1f)
        acc.quad(v3, v2, v6, v7, rgb[0], rgb[1], rgb[2], 1f, emissive, up)
        acc.quad(v1, v5, v6, v2, rgb[0], rgb[1], rgb[2], 1f, emissive, right)
        acc.quad(v4, v0, v3, v7, rgb[0], rgb[1], rgb[2], 1f, emissive, right * -1f)
    }

    data class CarWheelLayout(
        val wheelZ: Float,
        val wheelX: Float,
        val wheelR: Float,
        val rearR: Float,
        val frontW: Float,
        val rearW: Float,
        val isF1: Boolean
    )

    private fun carDims(style: BodyStyle): FloatArray = when (style) {
        BodyStyle.COUPE_GT -> floatArrayOf(2.08f, 4.58f, 0.48f, 0.44f, 0.36f, 0.37f)
        BodyStyle.HYPER_WEDGE -> floatArrayOf(2.20f, 4.78f, 0.40f, 0.37f, 0.34f, 0.36f)
        BodyStyle.MUSCLE_BEAST -> floatArrayOf(2.18f, 4.72f, 0.56f, 0.46f, 0.24f, 0.39f)
        BodyStyle.PROTO_X -> floatArrayOf(2.26f, 4.92f, 0.36f, 0.33f, 0.50f, 0.37f)
        BodyStyle.CYBER_GT -> floatArrayOf(2.18f, 4.72f, 0.44f, 0.40f, 0.42f, 0.37f)
        BodyStyle.TRACK_MONSTER -> floatArrayOf(2.28f, 4.94f, 0.42f, 0.37f, 0.58f, 0.38f)
        BodyStyle.DRIFT_COUPE -> floatArrayOf(2.06f, 4.54f, 0.46f, 0.42f, 0.48f, 0.36f)
        BodyStyle.RALLY_HATCH -> floatArrayOf(2.02f, 4.24f, 0.58f, 0.52f, 0.30f, 0.38f)
        BodyStyle.ARMORED_SUV -> floatArrayOf(2.30f, 4.86f, 0.80f, 0.60f, 0.10f, 0.46f)
        BodyStyle.FORMULA_OPEN -> floatArrayOf(2.24f, 5.08f, 0.30f, 0.24f, 0.54f, 0.38f)
    }

    fun carWheelLayout(style: BodyStyle): CarWheelLayout {
        val d = carDims(style)
        val width = d[0]
        val length = d[1]
        val wheelR = d[5]
        val isF1 = style == BodyStyle.FORMULA_OPEN
        return CarWheelLayout(
            wheelZ = length * 0.305f,
            wheelX = if (isF1) width * 0.46f else width * 0.465f,
            wheelR = wheelR,
            rearR = if (isF1) wheelR * 1.08f else wheelR,
            frontW = if (isF1) 0.36f else 0.32f,
            rearW = if (isF1) 0.48f else 0.36f,
            isF1 = isF1
        )
    }

    /** Exact shared loft profile parameters so car bodywork and curved vinyl decals match identically on all 10 BodyStyles. */
    private data class CarBodyProfile(
        val width: Float,
        val length: Float,
        val bodyH: Float,
        val cabinH: Float,
        val wingH: Float,
        val wheelR: Float,
        val wl: CarWheelLayout,
        val isF1: Boolean,
        val isSuv: Boolean,
        val isHatch: Boolean,
        val hw: Float,
        val hl: Float,
        val baseY: Float,
        val topY: Float,
        val sleekCabinH: Float,
        val cabRearZ: Float,
        val cabFrontZ: Float,
        val cabW: Float,
        val roofY: Float,
        val bodyRings: List<List<Vec3>>,
        val roofRings: List<List<Vec3>>
    )

    private fun carBodyProfile(style: BodyStyle): CarBodyProfile {
        val dims = carDims(style)
        val width = dims[0]
        val length = dims[1]
        val bodyH = dims[2]
        val cabinH = dims[3]
        val wingH = dims[4]
        val wheelR = dims[5]
        val wl = carWheelLayout(style)

        val isF1 = wl.isF1
        val isSuv = style == BodyStyle.ARMORED_SUV
        val isHatch = style == BodyStyle.RALLY_HATCH
        val hw = if (isF1) width * 0.25f else width * 0.50f
        val hl = length * 0.50f
        val baseY = wheelR * 0.44f
        val topY = baseY + bodyH

        val rearArchBulge = if (isF1) 1.16f else if (isSuv) 1.03f else 1.09f
        val frontArchBulge = if (isF1) 0.72f else if (isSuv) 1.01f else 1.03f
        val waistPinch = if (isF1) 0.83f else if (isSuv) 0.98f else 0.87f
        val bodyRings = listOf(
            // Smooth rounded rear bumper & wide diffuser tail (no pointed wedge!)
            carRing(-hl, hw * 0.90f, baseY + 0.12f, baseY + bodyH * 0.56f, topY - 0.04f, topY - 0.02f, 0.94f, 0.03f),
            carRing(-hl * 0.93f, hw * 0.96f, baseY + 0.06f, baseY + bodyH * 0.55f, topY, topY + 0.02f, 0.92f, 0.035f),
            carRing(-hl * 0.82f, hw * 1.01f, baseY + 0.03f, baseY + bodyH * 0.54f, topY + 0.03f, topY + 0.055f, 0.90f, 0.04f),
            // Muscular wide rear haunches over rear wheel arch
            carRing(-wl.wheelZ - 0.36f, hw * rearArchBulge, baseY, baseY + bodyH * 0.56f, topY + 0.05f, topY + 0.08f, 0.88f, 0.05f),
            carRing(-wl.wheelZ, hw * (rearArchBulge * 1.025f), baseY, baseY + bodyH * 0.56f, topY + 0.06f, topY + 0.09f, 0.87f, 0.06f),
            carRing(-wl.wheelZ + 0.32f, hw * rearArchBulge, baseY, baseY + bodyH * 0.52f, topY + 0.04f, topY + 0.07f, 0.87f, 0.05f),
            // Sculpted coke-bottle waisted doors between axles
            carRing(-0.48f, hw * waistPinch, baseY - 0.01f, baseY + bodyH * 0.45f, topY - 0.01f, topY + 0.05f, 0.86f, 0.03f),
            carRing(0.0f, hw * waistPinch, baseY - 0.01f, baseY + bodyH * 0.45f, topY - 0.02f, topY + 0.04f, 0.86f, 0.03f),
            carRing(0.45f, hw * waistPinch, baseY - 0.01f, baseY + bodyH * 0.46f, topY - 0.02f, topY + 0.03f, 0.86f, 0.03f),
            // Sculpted front fenders over front wheel arch
            carRing(wl.wheelZ - 0.32f, hw * frontArchBulge, baseY, baseY + bodyH * 0.50f, topY, topY + 0.03f, 0.87f, 0.03f),
            carRing(wl.wheelZ, hw * (frontArchBulge * 1.015f), baseY, baseY + bodyH * 0.49f, topY - 0.02f, topY, 0.87f, 0.03f),
            carRing(wl.wheelZ + 0.34f, hw * frontArchBulge, baseY, baseY + bodyH * 0.46f, topY - 0.06f, topY - 0.04f, 0.89f, 0.03f),
            // Smooth rounded aerodynamic hood & curved front bumper
            carRing(hl * 0.78f, hw * 0.94f, baseY, baseY + bodyH * 0.42f, topY - 0.11f, topY - 0.10f, 0.90f, 0.035f),
            carRing(hl * 0.92f, hw * 0.88f, baseY + 0.01f, baseY + bodyH * 0.34f, baseY + bodyH * 0.62f, baseY + bodyH * 0.60f, 0.91f, 0.025f),
            carRing(hl, hw * 0.80f, baseY + 0.03f, baseY + bodyH * 0.24f, baseY + bodyH * 0.46f, baseY + bodyH * 0.44f, 0.89f, 0.015f)
        )

        val sleekCabinH = if (isSuv || isHatch) cabinH * 0.96f else cabinH * 0.88f
        val cabRearZ = if (isSuv) -hl * 0.86f else if (isHatch) -hl * 0.82f else if (isF1) -0.58f else -hl * 0.70f
        val cabFrontZ = if (isF1) 0.45f else if (isSuv) hl * 0.34f else hl * 0.28f
        val cabW = if (isF1) hw * 0.66f else hw * 0.80f
        val roofY = topY + sleekCabinH
        val roofRings = if (isF1) emptyList() else listOf(
            carRing(cabRearZ * 0.78f, cabW * 0.62f, topY + sleekCabinH * 0.48f, topY + sleekCabinH * 0.58f, topY + sleekCabinH * 0.68f, topY + sleekCabinH * 0.72f, 0.90f, 0.03f),
            carRing(cabRearZ * 0.54f, cabW * 0.70f, roofY - 0.07f, roofY - 0.04f, roofY - 0.01f, roofY + 0.01f, 0.89f, 0.03f),
            carRing(-0.18f, cabW * 0.74f, roofY - 0.04f, roofY - 0.01f, roofY + 0.015f, roofY + 0.035f, 0.88f, 0.03f),
            carRing(0.18f, cabW * 0.70f, roofY - 0.045f, roofY - 0.015f, roofY + 0.01f, roofY + 0.025f, 0.88f, 0.03f),
            carRing(cabFrontZ * 0.36f, cabW * 0.60f, roofY - 0.09f, roofY - 0.06f, roofY - 0.035f, roofY - 0.02f, 0.90f, 0.02f)
        )

        return CarBodyProfile(
            width = width, length = length, bodyH = bodyH, cabinH = cabinH, wingH = wingH, wheelR = wheelR,
            wl = wl, isF1 = isF1, isSuv = isSuv, isHatch = isHatch,
            hw = hw, hl = hl, baseY = baseY, topY = topY,
            sleekCabinH = sleekCabinH, cabRearZ = cabRearZ, cabFrontZ = cabFrontZ, cabW = cabW, roofY = roofY,
            bodyRings = bodyRings, roofRings = roofRings
        )
    }

    /** Returns [halfW, halfLen, sideCenterY, hoodY, roofY] matching actual sculpted loft geometry. */
    fun carTattooBounds(style: BodyStyle): FloatArray {
        val prof = carBodyProfile(style)
        val doorHalfW = prof.hw * (if (prof.isF1) 0.83f else if (prof.isSuv) 0.98f else 0.87f)
        return floatArrayOf(doorHalfW, prof.hl, prof.baseY + prof.bodyH * 0.45f, prof.topY + 0.01f, prof.roofY + 0.035f)
    }

    /** Interleaved [x, y, z, u, v] curved vinyl decal meshes conforming skin-tight to doors, hood & roof. */
    data class CarTattooMeshes(
        val sideBuffer: java.nio.FloatBuffer,
        val sideVertexCount: Int,
        val topBuffer: java.nio.FloatBuffer,
        val topVertexCount: Int
    )

    private fun sampleLoftPoint(rings: List<List<Vec3>>, zTarget: Float, jFloat: Float): Vec3 {
        val maxRing = rings.lastIndex
        var rIdx = 0
        for (i in 0 until maxRing) {
            if (zTarget >= rings[i][0].z && zTarget <= rings[i + 1][0].z) {
                rIdx = i
                break
            }
            if (zTarget > rings[i + 1][0].z) rIdx = i + 1
        }
        val i0 = rIdx.coerceIn(0, maxRing - 1)
        val i1 = (i0 + 1).coerceAtMost(maxRing)
        val z0 = rings[i0][0].z
        val z1 = rings[i1][0].z
        val tz = if (kotlin.math.abs(z1 - z0) > 1e-4f) ((zTarget - z0) / (z1 - z0)).coerceIn(0f, 1f) else 0f

        val count = rings[0].size
        val jc = jFloat.coerceIn(0f, (count - 1).toFloat())
        val j0 = jc.toInt().coerceIn(0, count - 1)
        val j1 = (j0 + 1).coerceAtMost(count - 1)
        val tj = jc - j0

        val a = rings[i0][j0] * (1f - tj) + rings[i0][j1] * tj
        val b = rings[i1][j0] * (1f - tj) + rings[i1][j1] * tj
        return a * (1f - tz) + b * tz
    }

    private fun packPosUvBuffer(floats: ArrayList<Float>): java.nio.FloatBuffer {
        val bb = java.nio.ByteBuffer.allocateDirect(floats.size * 4).order(java.nio.ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        for (v in floats) fb.put(v)
        fb.position(0)
        return fb
    }

    private fun buildMergedKnots(start: Float, end: Float, interior: List<Float>, minSegs: Int): List<Float> {
        val knots = ArrayList<Float>()
        for (i in 0..minSegs) {
            knots.add(start + (end - start) * (i.toFloat() / minSegs))
        }
        for (v in interior) {
            if (v > start + 1e-3f && v < end - 1e-3f) knots.add(v)
        }
        knots.sort()
        val dedup = ArrayList<Float>(knots.size)
        for (v in knots) {
            if (dedup.isEmpty() || kotlin.math.abs(v - dedup.last()) > 1e-3f) dedup.add(v)
        }
        return dedup
    }

    private fun appendCurvedPatch(
        out: ArrayList<Float>,
        rings: List<List<Vec3>>,
        zStart: Float,
        zEnd: Float,
        jStart: Float,
        jEnd: Float,
        zSegs: Int,
        jSegs: Int,
        uAtStart: Float,
        uAtEnd: Float,
        vAtJStart: Float,
        vAtJEnd: Float,
        normalOffset: Float,
        outwardHint: Vec3
    ) {
        val zKnots = buildMergedKnots(zStart, zEnd, rings.map { it[0].z }, zSegs)
        val jInterior = (0 until rings[0].size).map { it.toFloat() }
        val jKnots = buildMergedKnots(jStart, jEnd, jInterior, jSegs)
        val zSpan = (zEnd - zStart).coerceAtLeast(1e-4f)
        val jSpan = (jEnd - jStart).coerceAtLeast(1e-4f)
        val epsZ = 0.008f
        val epsJ = 0.02f

        fun vertexAt(z: Float, j: Float): FloatArray {
            val fz = ((z - zStart) / zSpan).coerceIn(0f, 1f)
            val fj = ((j - jStart) / jSpan).coerceIn(0f, 1f)
            val p = sampleLoftPoint(rings, z, j)
            val zHi = (z + epsZ).coerceAtMost(rings.last()[0].z)
            val zLo = (z - epsZ).coerceAtLeast(rings.first()[0].z)
            val pz = sampleLoftPoint(rings, zHi, j) - sampleLoftPoint(rings, zLo, j)
            val pj = sampleLoftPoint(rings, z, j + epsJ) - sampleLoftPoint(rings, z, j - epsJ)
            var n = pj.cross(pz).normalized()
            if (n.x * outwardHint.x + n.y * outwardHint.y + n.z * outwardHint.z < 0f) {
                n = n * -1f
            }
            val off = p + n * normalOffset
            val u = uAtStart + (uAtEnd - uAtStart) * fz
            val v = vAtJStart + (vAtJEnd - vAtJStart) * fj
            return floatArrayOf(off.x, off.y, off.z, u, v)
        }
        val grid = Array(zKnots.size) { iz ->
            Array(jKnots.size) { ij ->
                vertexAt(zKnots[iz], jKnots[ij])
            }
        }
        for (iz in 0 until zKnots.lastIndex) {
            for (ij in 0 until jKnots.lastIndex) {
                val p00 = grid[iz][ij]
                val p10 = grid[iz + 1][ij]
                val p11 = grid[iz + 1][ij + 1]
                val p01 = grid[iz][ij + 1]
                out.add(p00[0]); out.add(p00[1]); out.add(p00[2]); out.add(p00[3]); out.add(p00[4])
                out.add(p10[0]); out.add(p10[1]); out.add(p10[2]); out.add(p10[3]); out.add(p10[4])
                out.add(p11[0]); out.add(p11[1]); out.add(p11[2]); out.add(p11[3]); out.add(p11[4])
                out.add(p00[0]); out.add(p00[1]); out.add(p00[2]); out.add(p00[3]); out.add(p00[4])
                out.add(p11[0]); out.add(p11[1]); out.add(p11[2]); out.add(p11[3]); out.add(p11[4])
                out.add(p01[0]); out.add(p01[1]); out.add(p01[2]); out.add(p01[3]); out.add(p01[4])
            }
        }
    }

    /** Builds skin-tight curved door, hood & roof vinyl decal meshes directly from the car's exact loft rings. */
    fun buildCarTattooMeshes(style: BodyStyle): CarTattooMeshes? {
        if (style == BodyStyle.FORMULA_OPEN) return null
        val prof = carBodyProfile(style)
        val sideFloats = ArrayList<Float>()
        val topFloats = ArrayList<Float>()

        // Exact door bay strictly between rear & front wheel wells (zero floating over tires or arches!)
        val clearHalfBay = (prof.wl.wheelZ - prof.wheelR - 0.10f).coerceAtLeast(0.42f)
        val doorZStart = -clearHalfBay
        val doorZEnd = clearHalfBay

        // Right door (+X): j = 2.35 (lower crease) .. 4.95 (shoulder crease), rear -> front (u = 0..1)
        appendCurvedPatch(
            out = sideFloats,
            rings = prof.bodyRings,
            zStart = doorZStart, zEnd = doorZEnd,
            jStart = 2.35f, jEnd = 4.95f,
            zSegs = 6, jSegs = 4,
            uAtStart = 0f, uAtEnd = 1f,
            vAtJStart = 1f, vAtJEnd = 0f,
            normalOffset = 0.013f,
            outwardHint = Vec3(1f, 0.1f, 0f)
        )
        // Left door (-X): same forward orientation (u = 0 rear .. 1 front) so motifs face forward on both sides!
        appendCurvedPatch(
            out = sideFloats,
            rings = prof.bodyRings,
            zStart = doorZStart, zEnd = doorZEnd,
            jStart = 11.05f, jEnd = 13.65f,
            zSegs = 6, jSegs = 4,
            uAtStart = 0f, uAtEnd = 1f,
            vAtJStart = 0f, vAtJEnd = 1f,
            normalOffset = 0.013f,
            outwardHint = Vec3(-1f, 0.1f, 0f)
        )

        // Sculpted sloping hood conforming tightly to bodyRings top crown (j = 6.95..9.05)
        val hoodStart = prof.cabFrontZ + 0.08f
        val hoodEnd = (prof.hl * 0.86f).coerceAtLeast(hoodStart + 0.35f)
        if (hoodEnd <= prof.hl * 0.94f) {
            appendCurvedPatch(
                out = topFloats,
                rings = prof.bodyRings,
                zStart = hoodStart, zEnd = hoodEnd,
                jStart = 6.95f, jEnd = 9.05f,
                zSegs = 6, jSegs = 4,
                uAtStart = 0f, uAtEnd = 1f,
                vAtJStart = 1f, vAtJEnd = 0f,
                normalOffset = 0.014f,
                outwardHint = Vec3(0f, 1f, 0.15f)
            )
        }

        // Rear deck / trunk vinyl patch visible straight from the rear chase camera!
        val trunkStart = (-prof.hl * 0.96f)
        val trunkEnd = (prof.cabRearZ - 0.06f).coerceAtLeast(trunkStart + 0.22f)
        if (trunkEnd > trunkStart + 0.18f) {
            appendCurvedPatch(
                out = topFloats,
                rings = prof.bodyRings,
                zStart = trunkStart, zEnd = trunkEnd,
                jStart = 6.95f, jEnd = 9.05f,
                zSegs = 4, jSegs = 4,
                uAtStart = 0f, uAtEnd = 1f,
                vAtJStart = 1f, vAtJEnd = 0f,
                normalOffset = 0.014f,
                outwardHint = Vec3(0f, 1f, -0.15f)
            )
        }

        // Crowned painted roof panel conforming tightly to roofRings (j = 7.05..8.95)
        if (prof.roofRings.isNotEmpty()) {
            val rMin = (prof.roofRings[1][0].z + 0.04f).coerceAtLeast(-0.56f)
            val rMax = (prof.roofRings[prof.roofRings.lastIndex][0].z - 0.04f).coerceAtMost(0.24f)
            if (rMax > rMin + 0.25f) {
                appendCurvedPatch(
                    out = topFloats,
                    rings = prof.roofRings,
                    zStart = rMin, zEnd = rMax,
                    jStart = 7.05f, jEnd = 8.95f,
                    zSegs = 4, jSegs = 4,
                    uAtStart = 0f, uAtEnd = 1f,
                    vAtJStart = 1f, vAtJEnd = 0f,
                    normalOffset = 0.014f,
                    outwardHint = Vec3(0f, 1f, 0f)
                )
            }
        }

        return CarTattooMeshes(
            sideBuffer = packPosUvBuffer(sideFloats),
            sideVertexCount = sideFloats.size / 5,
            topBuffer = packPosUvBuffer(topFloats),
            topVertexCount = topFloats.size / 5
        )
    }

    /** APEX BLITZ — PREMIUM ARCADE RACING WHEELS & ALLOY RIMS */
    fun buildWheelMesh(radius: Float, width: Float, rimHex: String): GlMesh {
        val acc = MeshAccumulator()
        val tire = floatArrayOf(0.035f, 0.038f, 0.045f)
        val sidewall = floatArrayOf(0.075f, 0.080f, 0.090f)
        val rim = hexToRgb(rimHex, floatArrayOf(0.88f, 0.90f, 0.96f))
        val dark = floatArrayOf(0.025f, 0.030f, 0.040f)
        val steel = floatArrayOf(0.38f, 0.42f, 0.48f)
        val red = floatArrayOf(0.88f, 0.055f, 0.045f)
        // 32-sided high-detail rubber tire
        acc.cylinderX(
            0f, 0f, 0f, radius, width, 32,
            tire[0], tire[1], tire[2], 1f, 0f
        )
        // Raised tire shoulder bands and subtle tread rings
        for (side in listOf(-1f, 1f)) {
            acc.cylinderX(
                side * width * 0.34f, 0f, 0f,
                radius * 0.985f, width * 0.12f, 24,
                0.055f, 0.058f, 0.065f, 1f, 0f
            )
            acc.cylinderX(
                side * width * 0.5f, 0f, 0f,
                radius * 0.88f, 0.018f, 24,
                sidewall[0], sidewall[1], sidewall[2], 1f, 0f
            )
            val faceX = side * (width * 0.5f + 0.012f)
            // Deep black alloy barrel
            acc.cylinderX(
                faceX, 0f, 0f,
                radius * 0.70f, 0.025f, 24,
                dark[0], dark[1], dark[2], 1f, 0f
            )
            // Ventilated metallic brake disc (smooth metallic tag -0.60f)
            acc.cylinderX(
                faceX + side * 0.012f, 0f, 0f,
                radius * 0.53f, 0.018f, 24,
                steel[0], steel[1], steel[2], 1f, -0.60f
            )
            // Brake-disc ventilation holes
            for (h in 0 until 12) {
                val a = h.toFloat() / 12f * 2f * PI.toFloat()
                val hy = cos(a) * radius * 0.43f
                val hz = sin(a) * radius * 0.43f
                acc.sphere(
                    faceX + side * 0.025f, hy, hz,
                    radius * 0.025f, 5, 4,
                    0.025f, 0.030f, 0.040f, 1f, 0f
                )
            }
            // Sport brake caliper
            acc.box(
                faceX + side * 0.035f,
                radius * 0.20f,
                radius * 0.40f,
                0.045f,
                radius * 0.42f,
                radius * 0.18f,
                red[0], red[1], red[2], 1f, 0.05f
            )
            // Polished outer rim lip (smooth alloy tag -0.64f)
            acc.cylinderX(
                faceX + side * 0.030f, 0f, 0f,
                radius * 0.72f, 0.018f, 32,
                rim[0], rim[1], rim[2], 1f, -0.64f
            )
            // Dark recessed inner ring
            acc.cylinderX(
                faceX + side * 0.040f, 0f, 0f,
                radius * 0.61f, 0.012f, 28,
                dark[0], dark[1], dark[2], 1f, 0f
            )
            val spokeX = faceX + side * 0.055f
            // Ten aggressive split-spoke alloy pairs
            for (k in 0 until 10) {
                val base = (k.toFloat() / 10f) * 2f * PI.toFloat()
                for (fork in listOf(-0.10f, 0.10f)) {
                    val angle = base + fork
                    val innerY = cos(base) * radius * 0.13f
                    val innerZ = sin(base) * radius * 0.13f
                    val outerY = cos(angle) * radius * 0.60f
                    val outerZ = sin(angle) * radius * 0.60f
                    val sideOffsetY = -sin(angle) * radius * 0.035f
                    val sideOffsetZ = cos(angle) * radius * 0.035f
                    val p0 = Vec3(
                        spokeX,
                        innerY - sideOffsetY,
                        innerZ - sideOffsetZ
                    )
                    val p1 = Vec3(
                        spokeX,
                        innerY + sideOffsetY,
                        innerZ + sideOffsetZ
                    )
                    val p2 = Vec3(
                        spokeX,
                        outerY + sideOffsetY * 0.55f,
                        outerZ + sideOffsetZ * 0.55f
                    )
                    val p3 = Vec3(
                        spokeX,
                        outerY - sideOffsetY * 0.55f,
                        outerZ - sideOffsetZ * 0.55f
                    )
                    acc.quad(
                        p0, p1, p2, p3,
                        rim[0], rim[1], rim[2],
                        1f, -0.65f, Vec3(side, 0f, 0f)
                    )
                }
            }
            // Central hub and racing lock nut (smooth alloy tag -0.68f)
            acc.cylinderX(
                spokeX + side * 0.010f, 0f, 0f,
                radius * 0.19f, 0.035f, 16,
                rim[0], rim[1], rim[2], 1f, -0.68f
            )
            acc.cylinderX(
                spokeX + side * 0.032f, 0f, 0f,
                radius * 0.105f, 0.025f, 12,
                dark[0], dark[1], dark[2], 1f, 0f
            )
            // Five visible wheel bolts (smooth bright metal tag -0.70f)
            for (b in 0 until 5) {
                val a = b.toFloat() / 5f * 2f * PI.toFloat()
                acc.sphere(
                    spokeX + side * 0.035f,
                    cos(a) * radius * 0.145f,
                    sin(a) * radius * 0.145f,
                    radius * 0.025f, 6, 4,
                    0.92f, 0.93f, 0.98f, 1f, -0.70f
                )
            }
        }
        return acc.build()
    }

    /**
     * Smoothly lofted cross-section ring helper for realistic curved 3D supercars (NO Minecraft boxiness!).
     * Computes averaged vertex normals across rings so clearcoat reflections flow smoothly over fenders, hood & roofline.
     */
    private fun loftClosedProfile(
        acc: MeshAccumulator,
        rings: List<List<Vec3>>,
        rgb: FloatArray,
        emissive: Float,
        alpha: Float = 1f
    ) {
        val ringCount = rings.size
        val ptsPerRing = rings[0].size
        // Compute averaged smooth vertex normals per vertex (ring, j)
        val normals = Array(ringCount) { Array(ptsPerRing) { Vec3(0f, 0f, 0f) } }
        for (i in 0 until ringCount - 1) {
            for (j in 0 until ptsPerRing) {
                val jNext = (j + 1) % ptsPerRing
                val p00 = rings[i][j]
                val p10 = rings[i + 1][j]
                val p11 = rings[i + 1][jNext]
                val p01 = rings[i][jNext]
                // Outward-facing normal: tangent along ring (p01-p00) crossed with forward (p10-p00)
                val n = (p01 - p00).cross(p10 - p00).normalized()
                normals[i][j] = normals[i][j] + n
                normals[i + 1][j] = normals[i + 1][j] + n
                normals[i + 1][jNext] = normals[i + 1][jNext] + n
                normals[i][jNext] = normals[i][jNext] + n
            }
        }
        for (i in 0 until ringCount) {
            for (j in 0 until ptsPerRing) {
                normals[i][j] = normals[i][j].normalized()
            }
        }
        // Emit smooth-shaded triangles
        for (i in 0 until ringCount - 1) {
            for (j in 0 until ptsPerRing) {
                val jNext = (j + 1) % ptsPerRing
                val p00 = rings[i][j]; val n00 = normals[i][j]
                val p10 = rings[i + 1][j]; val n10 = normals[i + 1][j]
                val p11 = rings[i + 1][jNext]; val n11 = normals[i + 1][jNext]
                val p01 = rings[i][jNext]; val n01 = normals[i][jNext]
                acc.vertex(p00.x, p00.y, p00.z, n00.x, n00.y, n00.z, rgb[0], rgb[1], rgb[2], alpha, emissive)
                acc.vertex(p10.x, p10.y, p10.z, n10.x, n10.y, n10.z, rgb[0], rgb[1], rgb[2], alpha, emissive)
                acc.vertex(p11.x, p11.y, p11.z, n11.x, n11.y, n11.z, rgb[0], rgb[1], rgb[2], alpha, emissive)
                acc.vertex(p00.x, p00.y, p00.z, n00.x, n00.y, n00.z, rgb[0], rgb[1], rgb[2], alpha, emissive)
                acc.vertex(p11.x, p11.y, p11.z, n11.x, n11.y, n11.z, rgb[0], rgb[1], rgb[2], alpha, emissive)
                acc.vertex(p01.x, p01.y, p01.z, n01.x, n01.y, n01.z, rgb[0], rgb[1], rgb[2], alpha, emissive)
            }
        }
        // Cap front and rear ends cleanly
        val frontCenter = rings.last().fold(Vec3(0f, 0f, 0f)) { a, b -> a + b } * (1f / ptsPerRing)
        val backCenter = rings.first().fold(Vec3(0f, 0f, 0f)) { a, b -> a + b } * (1f / ptsPerRing)
        val frontRing = rings.last()
        val backRing = rings.first()
        for (j in 0 until ptsPerRing) {
            val jNext = (j + 1) % ptsPerRing
            acc.tri(frontCenter, frontRing[j], frontRing[jNext], rgb[0] * 0.85f, rgb[1] * 0.85f, rgb[2] * 0.85f, alpha, emissive, Vec3(0f, 0f, 1f))
            acc.tri(backCenter, backRing[jNext], backRing[j], rgb[0] * 0.80f, rgb[1] * 0.80f, rgb[2] * 0.80f, alpha, emissive, Vec3(0f, 0f, -1f))
        }
    }

    /** Generates one sculpted symmetrical car cross-section ring (16 smooth curved points clockwise facing +Z). */
    private fun carRing(z: Float, halfW: Float, baseY: Float, midY: Float, shoulderY: Float, deckY: Float, pinchSide: Float = 0.90f, crown: Float = 0.04f): List<Vec3> {
        val h1 = baseY + (midY - baseY) * 0.46f
        val h2 = midY + (shoulderY - midY) * 0.52f
        val d1 = shoulderY + (deckY - shoulderY) * 0.62f
        return listOf(
            Vec3(0f, baseY, z),
            Vec3(halfW * 0.66f, baseY + 0.01f, z),
            Vec3(halfW * 0.92f, h1, z),
            Vec3(halfW, midY, z),
            Vec3(halfW * (0.98f * 0.5f + pinchSide * 0.5f), h2, z),
            Vec3(halfW * pinchSide, shoulderY, z),
            Vec3(halfW * (pinchSide * 0.78f), d1, z),
            Vec3(halfW * 0.44f, deckY + crown * 0.65f, z),
            Vec3(0f, deckY + crown, z),
            Vec3(-halfW * 0.44f, deckY + crown * 0.65f, z),
            Vec3(-halfW * (pinchSide * 0.78f), d1, z),
            Vec3(-halfW * pinchSide, shoulderY, z),
            Vec3(-halfW * (0.98f * 0.5f + pinchSide * 0.5f), h2, z),
            Vec3(-halfW, midY, z),
            Vec3(-halfW * 0.92f, h1, z),
            Vec3(-halfW * 0.66f, baseY + 0.01f, z)
        )
    }

    /**
     * Smooth curved 3D supercar / racecar body generator for all 10 BodyStyles:
     * - Lofted multi-station aerodynamic fuselage with averaged vertex normals (continuous glossy highlights!)
     * - Smooth curved wraparound glass canopy + fastback rear glass
     * - Subtle soft dark contact shadow (NO colored carpet!)
     * - Recessed dark wheel arch wells framing 16-sided spinning/steerable wheels
     * - Thin sleek LED headlights & full-width LED tailbar, swan-neck carbon wing, quad chrome exhausts
     */
    fun buildCarMesh(
        style: BodyStyle,
        paintHex: String,
        rimHex: String,
        underglowHex: String,
        liveryIndex: Int,
        includeWheels: Boolean = false,
        includeDriver: Boolean = true
    ): GlMesh {
        val acc = MeshAccumulator()
        val p = hexToRgb(paintHex, floatArrayOf(0.80f, 0.14f, 0.18f))
        val accent = hexToRgb(underglowHex, floatArrayOf(0.92f, 0.94f, 0.98f))
        val dark = floatArrayOf(0.05f, 0.055f, 0.068f)
        val carbon = floatArrayOf(0.08f, 0.09f, 0.105f)
        val glass = floatArrayOf(0.025f, 0.06f, 0.11f)
        val chrome = floatArrayOf(0.82f, 0.85f, 0.90f)
        val caliper = floatArrayOf(0.90f, 0.12f, 0.14f)

        val prof = carBodyProfile(style)
        val width = prof.width
        val length = prof.length
        val bodyH = prof.bodyH
        val cabinH = prof.cabinH
        val wingH = prof.wingH
        val wheelR = prof.wheelR
        val wl = prof.wl

        val isF1 = prof.isF1
        val isSuv = prof.isSuv
        val isHatch = prof.isHatch
        val hw = prof.hw
        val hl = prof.hl
        val baseY = prof.baseY
        val topY = prof.topY

        // Soft elliptical dark ambient contact shadow directly beneath the car (zero neon carpet!)
        val shSegs = 16
        val shC = Vec3(0f, 0.02f, 0f)
        for (i in 0 until shSegs) {
            val a0 = (i.toFloat() / shSegs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / shSegs) * 2f * PI.toFloat()
            val rx = width * 0.58f
            val rz = length * 0.52f
            acc.tri(
                shC,
                Vec3(cos(a0) * rx, 0.02f, sin(a0) * rz),
                Vec3(cos(a1) * rx, 0.02f, sin(a1) * rz),
                0.015f, 0.015f, 0.02f, 0.62f, emissive = 0f, customNormal = Vec3(0f, 1f, 0f)
            )
        }

        loftClosedProfile(acc, prof.bodyRings, p, emissive = -0.72f)

        // Smooth sleek fastback wraparound glass canopy
        val sleekCabinH = prof.sleekCabinH
        val cabRearZ = prof.cabRearZ
        val cabFrontZ = prof.cabFrontZ
        val cabW = prof.cabW
        val roofY = prof.roofY

        // Detailed 3D racing driver inside cockpit (bucket seat, shoulders, arms reaching steering wheel, helmet & visor)
        // Omitted inside the 3D Garage turntable showcase per design!
        if (includeDriver) {
            val seatY = topY + 0.06f
            val drvX = if (isF1) 0f else -cabW * 0.24f
            val drvZ = -0.10f
            val seatCol = floatArrayOf(0.07f, 0.08f, 0.11f)
            val suitCol = floatArrayOf(0.16f, 0.19f, 0.26f)
            val helmetCol = floatArrayOf(0.95f, 0.96f, 0.99f)
            val wheelCol = floatArrayOf(0.10f, 0.11f, 0.14f)
            if (!isF1) {
                acc.box(-cabW * 0.24f, seatY + 0.26f, drvZ - 0.19f, 0.22f, 0.28f, 0.09f, seatCol[0], seatCol[1], seatCol[2], 1f, 0f)
                acc.box(cabW * 0.24f, seatY + 0.26f, drvZ - 0.19f, 0.22f, 0.28f, 0.09f, seatCol[0], seatCol[1], seatCol[2], 1f, 0f)
            }
            // Torso + shoulders + racing suit stripe
            acc.box(drvX, seatY + 0.15f, drvZ, 0.36f, 0.24f, 0.22f, suitCol[0], suitCol[1], suitCol[2], 1f, 0f)
            acc.box(drvX, seatY + 0.22f, drvZ + 0.02f, 0.42f, 0.09f, 0.16f, accent[0], accent[1], accent[2], 1f, -0.35f)
            // Racing arms & gloved hands gripping the steering wheel
            acc.box(drvX - 0.17f, seatY + 0.18f, drvZ + 0.16f, 0.09f, 0.09f, 0.28f, suitCol[0], suitCol[1], suitCol[2], 1f, 0f)
            acc.box(drvX + 0.17f, seatY + 0.18f, drvZ + 0.16f, 0.09f, 0.09f, 0.28f, suitCol[0], suitCol[1], suitCol[2], 1f, 0f)
            acc.cylinderZ(drvX, seatY + 0.19f, drvZ + 0.31f, 0.14f, 0.14f, 0.045f, 12, wheelCol[0], wheelCol[1], wheelCol[2], 1f, -0.25f)
            acc.box(drvX, seatY + 0.22f, drvZ + 0.32f, 0.05f, 0.04f, 0.05f, accent[0], accent[1], accent[2], 1f, 0.75f)
            // Full-face racing helmet + tinted aerodynamic visor
            acc.sphere(drvX, seatY + 0.35f, drvZ + 0.02f, 0.145f, 10, 8, helmetCol[0], helmetCol[1], helmetCol[2], 1f, 0.28f)
            acc.box(drvX, seatY + 0.36f, drvZ + 0.145f, 0.185f, 0.07f, 0.055f, accent[0], accent[1], accent[2], 1f, 0.85f)
        }

        val glassRings = listOf(
            carRing(cabRearZ, cabW * 0.72f, topY - 0.02f, topY + 0.03f, topY + 0.06f, topY + 0.07f, 0.88f, 0.02f),
            carRing(cabRearZ * 0.70f, cabW * 0.88f, topY - 0.02f, topY + sleekCabinH * 0.44f, roofY - 0.09f, roofY - 0.05f, 0.83f, 0.04f),
            carRing(-0.20f, cabW * 0.94f, topY - 0.02f, topY + sleekCabinH * 0.52f, roofY - 0.03f, roofY, 0.81f, 0.05f),
            carRing(0.18f, cabW * 0.91f, topY - 0.02f, topY + sleekCabinH * 0.50f, roofY - 0.04f, roofY - 0.01f, 0.81f, 0.05f),
            carRing(cabFrontZ * 0.66f, cabW * 0.82f, topY - 0.03f, topY + sleekCabinH * 0.30f, topY + sleekCabinH * 0.48f, topY + sleekCabinH * 0.50f, 0.84f, 0.03f),
            carRing(cabFrontZ, cabW * 0.70f, topY - 0.05f, topY - 0.01f, topY + 0.02f, topY + 0.03f, 0.90f, 0.02f)
        )
        loftClosedProfile(acc, glassRings, glass, emissive = -0.92f, alpha = 0.54f)

        // Integrated fastback painted roof cap (blends smoothly down into rear deck & A-pillars!)
        if (!isF1) {
            loftClosedProfile(acc, prof.roofRings, p, emissive = -0.72f)
        } else {
            // F1 front wing + airbox + halo bar
            acc.box(0f, baseY + 0.04f, hl - 0.06f, width * 1.06f, 0.055f, 0.48f, carbon[0], carbon[1], carbon[2], 1f, -0.35f)
            acc.box(-width * 0.53f, baseY + 0.13f, hl - 0.06f, 0.04f, 0.22f, 0.50f, p[0], p[1], p[2], 1f, -0.70f)
            acc.box(width * 0.53f, baseY + 0.13f, hl - 0.06f, 0.04f, 0.22f, 0.50f, p[0], p[1], p[2], 1f, -0.70f)
            acc.box(0f, topY + 0.32f, -0.42f, 0.20f, 0.38f, 0.72f, p[0], p[1], p[2], 1f, -0.70f)
        }

        // Clean metallic side-skirt trim accents (artistic racing TATTOO decals are projected directly on hood, roof & doors in Race3DRenderer!)
        val livIdx = liveryIndex.coerceIn(0, 49)
        if (livIdx > 0) {
            val trimPalette = arrayOf(
                accent,
                floatArrayOf(0.98f, 0.76f, 0.14f),
                floatArrayOf(0.10f, 0.88f, 1.0f),
                floatArrayOf(1.0f, 0.20f, 0.40f),
                floatArrayOf(0.94f, 0.96f, 0.98f),
                floatArrayOf(0.16f, 0.92f, 0.52f),
                floatArrayOf(0.74f, 0.36f, 1.0f),
                floatArrayOf(1.0f, 0.54f, 0.14f)
            )
            val tc = trimPalette[livIdx % trimPalette.size]
            val glowEm = if (livIdx >= 30) 0.62f else 0.12f
            for (sx in listOf(-1f, 1f)) {
                acc.box(sx * hw * 0.99f, baseY + 0.08f, 0f, 0.032f, 0.055f, hl * 1.18f, tc[0], tc[1], tc[2], 1f, glowEm)
            }
        }

        // Front carbon splitter, dive-plane canards, hood vent, side skirts & dark radiator grille recess
        if (!isF1) {
            acc.box(0f, baseY - 0.015f, hl * 0.97f, hw * 1.78f, 0.055f, 0.34f, carbon[0], carbon[1], carbon[2], 1f, -0.45f)
            acc.box(0f, baseY + 0.15f, hl * 0.96f, hw * 0.98f, 0.18f, 0.06f, dark[0], dark[1], dark[2], 1f, 0f)
            // Front brake cooling ducts + aggressive corner canards
            for (sx in listOf(-1f, 1f)) {
                acc.box(sx * hw * 0.72f, baseY + 0.16f, hl * 0.93f, 0.28f, 0.16f, 0.08f, dark[0], dark[1], dark[2], 1f, 0f)
                acc.box(sx * hw * 0.88f, baseY + 0.18f, hl * 0.90f, 0.18f, 0.03f, 0.24f, carbon[0], carbon[1], carbon[2], 1f, -0.45f)
                // Carbon side skirts & rear aero finlet between wheel arches
                acc.box(sx * hw * 0.96f, baseY + 0.02f, -0.05f, 0.14f, 0.055f, wl.wheelZ * 1.48f, carbon[0], carbon[1], carbon[2], 1f, -0.45f)
                acc.box(sx * hw * 1.00f, baseY + 0.11f, -wl.wheelZ * 0.56f, 0.045f, 0.19f, 0.24f, carbon[0], carbon[1], carbon[2], 1f, -0.45f)
                // Side fender air-extractor louver behind front wheels
                acc.box(sx * hw * 0.94f, baseY + bodyH * 0.62f, wl.wheelZ * 0.44f, 0.05f, 0.24f, 0.34f, dark[0], dark[1], dark[2], 1f, -0.25f)
            }
            // Sculpted recessed carbon hood extractor vent
            if (style != BodyStyle.ARMORED_SUV) {
                acc.box(0f, topY - 0.04f, hl * 0.56f, hw * 0.66f, 0.035f, 0.58f, dark[0], dark[1], dark[2], 1f, -0.35f)
                acc.box(0f, topY - 0.025f, hl * 0.56f, hw * 0.52f, 0.015f, 0.06f, carbon[0], carbon[1], carbon[2], 1f, -0.45f)
            }
            // Side mirrors on sleek stems
            val mirY = topY + 0.08f
            val mirZ = cabFrontZ * 0.48f
            acc.box(-hw * 0.96f, mirY, mirZ, 0.20f, 0.075f, 0.15f, carbon[0], carbon[1], carbon[2], 1f, -0.68f)
            acc.box(hw * 0.96f, mirY, mirZ, 0.20f, 0.075f, 0.15f, carbon[0], carbon[1], carbon[2], 1f, -0.68f)
        }

        // Recessed dark wheel arch wells + red Brembo-style brake calipers
        for (sz in listOf(-wl.wheelZ, wl.wheelZ)) {
            val isRear = sz < 0f
            val wR = if (isRear) wl.rearR else wl.wheelR
            val wW = if (isRear) wl.rearW else wl.frontW
            for (sx in listOf(-wl.wheelX, wl.wheelX)) {
                val sign = if (sx < 0f) -1f else 1f
                if (!isF1) {
                    acc.cylinderX(sx - sign * 0.14f, wR, sz, wR * 1.07f, wW * 0.95f, 12, dark[0], dark[1], dark[2], 1f, 0f)
                }
                acc.box(sx - sign * 0.02f, wR + 0.04f, sz - wR * 0.26f, 0.075f, 0.18f, 0.14f, caliper[0], caliper[1], caliper[2], 1f, -0.55f)
            }
        }

        // Aggressive rear carbon diffuser + 6 vertical strakes
        acc.box(0f, baseY + 0.08f, -hl * 0.95f, hw * 1.66f, 0.18f, 0.28f, dark[0], dark[1], dark[2], 1f, -0.25f)
        for (fx in listOf(-0.42f, -0.25f, -0.08f, 0.08f, 0.25f, 0.42f)) {
            acc.box(fx * hw * 1.72f, baseY + 0.12f, -hl * 0.99f, 0.032f, 0.20f, 0.24f, carbon[0], carbon[1], carbon[2], 1f, -0.40f)
        }

        // Slim twin-pylon swan-neck carbon GT / F1 rear wing with razor-thin swept endplates
        if (!isSuv) {
            val hWing = (wingH * 0.68f).coerceAtLeast(0.17f)
            val wingY = topY + hWing
            val wingZ = -hl * 0.87f
            val wingW = if (isF1) width * 0.88f else width * 0.96f
            // Slimmer swan-neck upright pylons
            acc.box(-wingW * 0.20f, topY + hWing * 0.46f, wingZ + 0.03f, 0.028f, hWing, 0.11f, carbon[0], carbon[1], carbon[2], 1f, -0.52f)
            acc.box(wingW * 0.20f, topY + hWing * 0.46f, wingZ + 0.03f, 0.028f, hWing, 0.11f, carbon[0], carbon[1], carbon[2], 1f, -0.52f)
            // Thin top crossbar & sleek aerodynamic foil blade
            acc.box(0f, wingY, wingZ, wingW, 0.032f, 0.28f, carbon[0], carbon[1], carbon[2], 1f, -0.75f)
            acc.box(0f, wingY + 0.012f, wingZ - 0.08f, wingW * 0.98f, 0.022f, 0.07f, accent[0] * 0.65f, accent[1] * 0.65f, accent[2] * 0.65f, 1f, -0.60f)
            // Compact swept carbon endplates
            acc.box(-wingW * 0.49f, wingY - 0.01f, wingZ - 0.01f, 0.022f, 0.14f, 0.30f, carbon[0], carbon[1], carbon[2], 1f, -0.62f)
            acc.box(wingW * 0.49f, wingY - 0.01f, wingZ - 0.01f, 0.022f, 0.14f, 0.30f, carbon[0], carbon[1], carbon[2], 1f, -0.62f)
        }

        // Recessed razor-sharp multi-element LED headlight blades + ice-blue DRL eyebrows (+Z front)
        for (sx in listOf(-1f, 1f)) {
            acc.box(sx * hw * 0.57f, baseY + bodyH * 0.48f, hl * 0.945f, 0.44f, 0.095f, 0.055f, dark[0], dark[1], dark[2], 1f, -0.8f)
            acc.box(sx * hw * 0.57f, baseY + bodyH * 0.48f, hl * 0.96f, 0.36f, 0.05f, 0.04f, 0.96f, 0.99f, 1.0f, 1f, 1f)
            acc.box(sx * hw * 0.60f, baseY + bodyH * 0.54f, hl * 0.955f, 0.34f, 0.025f, 0.04f, 0.48f, 0.88f, 1.0f, 1f, 1f)
        }

        // Iconic recessed multi-element glowing red LED taillights (-Z rear, matching pro screenshots!)
        acc.box(0f, topY - 0.11f, -hl * 0.975f, hw * 1.62f, 0.19f, 0.05f, dark[0], dark[1], dark[2], 1f, -0.88f)
        if (style == BodyStyle.MUSCLE_BEAST) {
            // Mustang-style triple vertical red taillight blades with bright inner LED cores
            for (sx in listOf(-1f, 1f)) {
                for (bx in listOf(0.45f, 0.58f, 0.71f)) {
                    acc.box(sx * hw * bx, topY - 0.11f, -hl * 0.995f, 0.052f, 0.15f, 0.04f, 1.0f, 0.06f, 0.10f, 1f, 1f)
                    acc.box(sx * hw * bx, topY - 0.11f, -hl * 1.005f, 0.024f, 0.11f, 0.028f, 1.0f, 0.42f, 0.24f, 1f, 1f)
                }
            }
        } else if (style == BodyStyle.COUPE_GT || style == BodyStyle.DRIFT_COUPE) {
            // Dual recessed twin-halo horizontal LED taillight housings
            for (sx in listOf(-1f, 1f)) {
                acc.box(sx * hw * 0.56f, topY - 0.11f, -hl * 0.992f, 0.44f, 0.105f, 0.042f, 1.0f, 0.06f, 0.10f, 1f, 1f)
                acc.box(sx * hw * 0.56f, topY - 0.11f, -hl * 1.004f, 0.30f, 0.042f, 0.032f, 1.0f, 0.48f, 0.24f, 1f, 1f)
            }
        } else {
            // Hypercar full-width blazing red LED taillight blade with twin bright corner cores
            acc.box(0f, topY - 0.095f, -hl * 0.992f, hw * 1.66f, 0.060f, 0.042f, 1.0f, 0.05f, 0.10f, 1f, 1f)
            acc.box(-hw * 0.54f, topY - 0.095f, -hl * 1.004f, 0.28f, 0.034f, 0.028f, 1.0f, 0.48f, 0.24f, 1f, 1f)
            acc.box(hw * 0.54f, topY - 0.095f, -hl * 1.004f, 0.28f, 0.034f, 0.028f, 1.0f, 0.48f, 0.24f, 1f, 1f)
        }

        // Crisp white metallic rear license plate in dark frame (adds instant realism!)
        acc.box(0f, baseY + bodyH * 0.36f, -hl * 0.995f, 0.44f, 0.16f, 0.03f, dark[0], dark[1], dark[2], 1f, 0f)
        acc.box(0f, baseY + bodyH * 0.36f, -hl * 1.008f, 0.39f, 0.125f, 0.025f, 0.92f, 0.94f, 0.97f, 1f, 0.18f)

        // Slimmer tucked quad chrome/titanium exhaust tips nested cleanly inside rear diffuser fins
        val tipMetal = floatArrayOf(0.58f, 0.62f, 0.68f)
        val innerBore = floatArrayOf(0.025f, 0.025f, 0.032f)
        for (ex in listOf(-hw * 0.43f, -hw * 0.29f, hw * 0.29f, hw * 0.43f)) {
            acc.cylinderZ(ex, baseY + 0.13f, -hl * 0.948f, 0.044f, 0.046f, 0.09f, 10, tipMetal[0], tipMetal[1], tipMetal[2], 1f, -0.58f)
            acc.cylinderZ(ex, baseY + 0.13f, -hl * 0.980f, 0.033f, 0.033f, 0.04f, 10, innerBore[0], innerBore[1], innerBore[2], 1f, 0f)
        }

        // Optional static wheels only if explicitly requested
        if (includeWheels) {
            val tire = floatArrayOf(0.045f, 0.048f, 0.056f)
            val rim = hexToRgb(rimHex, floatArrayOf(0.84f, 0.88f, 0.94f))
            for (sz in listOf(-wl.wheelZ, wl.wheelZ)) {
                val isRear = sz < 0f
                val wR = if (isRear) wl.rearR else wl.wheelR
                val wW = if (isRear) wl.rearW else wl.frontW
                for (sx in listOf(-wl.wheelX, wl.wheelX)) {
                    val sign = if (sx < 0f) -1f else 1f
                    acc.cylinderX(sx, wR, sz, wR, wW, 14, tire[0], tire[1], tire[2], 1f, 0f)
                    acc.cylinderX(sx + sign * (wW * 0.5f + 0.01f), wR, sz, wR * 0.64f, 0.03f, 12, rim[0], rim[1], rim[2], 1f, -0.45f)
                }
            }
        }

        // Body-specific iconic details
        val cabMidZ = (cabRearZ + cabFrontZ) * 0.5f
        val cabSpan = (cabFrontZ - cabRearZ).coerceAtLeast(0.6f)
        when (style) {
            BodyStyle.ARMORED_SUV -> {
                acc.box(0f, baseY + 0.22f, hl + 0.08f, width * 0.78f, 0.34f, 0.14f, chrome[0], chrome[1], chrome[2], 1f, -0.35f)
                acc.box(0f, roofY + 0.04f, cabMidZ - 0.1f, width * 0.62f, 0.07f, cabSpan * 0.72f, carbon[0], carbon[1], carbon[2], 1f, 0f)
                acc.box(0f, roofY + 0.10f, cabFrontZ - 0.22f, width * 0.54f, 0.08f, 0.12f, 1f, 0.96f, 0.78f, 1f, 1f)
            }
            BodyStyle.RALLY_HATCH -> {
                acc.box(0f, roofY + 0.05f, cabMidZ + 0.08f, 0.36f, 0.10f, 0.42f, p[0], p[1], p[2], 1f, -0.72f)
                for (lx in listOf(-0.42f, -0.15f, 0.15f, 0.42f)) {
                    acc.cylinderZ(lx, baseY + 0.30f, hl + 0.04f, 0.09f, 0.09f, 0.08f, 10, 1f, 0.96f, 0.80f, 1f, 1f)
                }
            }
            BodyStyle.MUSCLE_BEAST -> {
                acc.box(0f, topY + 0.08f, hl * 0.42f, 0.44f, 0.20f, 0.56f, chrome[0], chrome[1], chrome[2], 1f, -0.45f)
                acc.box(0f, topY + 0.18f, hl * 0.54f, 0.38f, 0.10f, 0.10f, 0.95f, 0.16f, 0.18f, 1f, 0.5f)
            }
            else -> Unit
        }

        // APEX BLITZ — EXTREME ARCADE RACING BODY KITS
        // Original aerodynamic details for all 10 vehicle body styles (smooth clearcoat/metallic tags -0.62f..-0.72f).
        val aeroDark = floatArrayOf(0.035f, 0.045f, 0.060f)
        val aeroMetal = floatArrayOf(0.28f, 0.32f, 0.38f)
        // Wider racing arches, lower splitters and model-specific aero equipment.
        when (style) {
            BodyStyle.COUPE_GT -> {
                // Wide GT fenders and aggressive front splitter.
                for (sx in listOf(-1f, 1f)) {
                    for (z in listOf(-wl.wheelZ, wl.wheelZ)) {
                        acc.box(
                            sx * hw * 0.94f, baseY + 0.30f, z,
                            0.16f, 0.16f, 0.82f,
                            carbon[0], carbon[1], carbon[2], 1f, -0.62f
                        )
                    }
                    acc.box(
                        sx * hw * 1.02f, baseY + 0.12f, 0f,
                        0.12f, 0.10f, 1.65f,
                        aeroDark[0], aeroDark[1], aeroDark[2], 1f, -0.60f
                    )
                }
                acc.box(
                    0f, baseY + 0.02f, hl * 1.04f,
                    hw * 1.95f, 0.045f, 0.42f,
                    carbon[0], carbon[1], carbon[2], 1f, -0.62f
                )
            }
            BodyStyle.HYPER_WEDGE -> {
                // Low hypercar nose, deep side intakes and rear aero fins.
                for (sx in listOf(-1f, 1f)) {
                    acc.box(
                        sx * hw * 0.78f, baseY + bodyH * 0.48f,
                        hl * 0.50f, 0.30f, 0.18f, 0.72f,
                        aeroDark[0], aeroDark[1], aeroDark[2], 1f, -0.60f
                    )
                    acc.box(
                        sx * hw * 1.02f, baseY + 0.18f,
                        -hl * 0.50f, 0.10f, 0.24f, 0.80f,
                        carbon[0], carbon[1], carbon[2], 1f, -0.62f
                    )
                }
                acc.box(
                    0f, baseY + 0.02f, hl * 1.05f,
                    hw * 2.05f, 0.05f, 0.48f,
                    carbon[0], carbon[1], carbon[2], 1f, -0.62f
                )
            }
            BodyStyle.MUSCLE_BEAST -> {
                // Powerful muscle-car hood scoop and broad rear haunches.
                acc.box(
                    0f, topY + 0.035f, hl * 0.43f,
                    hw * 0.72f, 0.12f, 0.78f,
                    carbon[0], carbon[1], carbon[2], 1f, -0.62f
                )
                acc.box(
                    0f, topY + 0.105f, hl * 0.43f,
                    hw * 0.48f, 0.035f, 0.50f,
                    aeroDark[0], aeroDark[1], aeroDark[2], 1f, 0f
                )
                for (sx in listOf(-1f, 1f)) {
                    acc.box(
                        sx * hw * 0.98f, baseY + 0.24f,
                        -wl.wheelZ, 0.18f, 0.22f, 0.90f,
                        carbon[0], carbon[1], carbon[2], 1f, -0.62f
                    )
                }
            }
            BodyStyle.PROTO_X -> {
                // Prototype endurance racer: huge splitter and sculpted side aero.
                acc.box(
                    0f, baseY + 0.015f, hl * 1.06f,
                    width * 1.12f, 0.06f, 0.58f,
                    carbon[0], carbon[1], carbon[2], 1f, -0.62f
                )
                for (sx in listOf(-1f, 1f)) {
                    acc.box(
                        sx * hw * 1.02f, baseY + 0.20f,
                        0f, 0.16f, 0.26f, 1.90f,
                        aeroDark[0], aeroDark[1], aeroDark[2], 1f, -0.60f
                    )
                    acc.box(
                        sx * hw * 1.08f, baseY + 0.28f,
                        -hl * 0.62f, 0.06f, 0.40f, 0.55f,
                        carbon[0], carbon[1], carbon[2], 1f, -0.62f
                    )
                }
            }
            BodyStyle.CYBER_GT -> {
                // Futuristic electric hypercar with luminous side blades.
                for (sx in listOf(-1f, 1f)) {
                    acc.box(
                        sx * hw * 1.015f, baseY + bodyH * 0.48f,
                        0f, 0.055f, 0.055f, 2.10f,
                        accent[0], accent[1], accent[2], 1f, 1f
                    )
                    acc.box(
                        sx * hw * 0.88f, baseY + bodyH * 0.42f,
                        hl * 0.55f, 0.28f, 0.14f, 0.50f,
                        aeroDark[0], aeroDark[1], aeroDark[2], 1f, -0.60f
                    )
                }
                acc.box(
                    0f, baseY + 0.015f, hl * 1.04f,
                    width * 0.92f, 0.045f, 0.42f,
                    carbon[0], carbon[1], carbon[2], 1f, -0.62f
                )
            }
            BodyStyle.TRACK_MONSTER -> {
                // Extreme circuit aero package and oversized racing splitter.
                acc.box(
                    0f, baseY + 0.015f, hl * 1.08f,
                    width * 1.20f, 0.065f, 0.62f,
                    carbon[0], carbon[1], carbon[2], 1f, -0.62f
                )
                for (sx in listOf(-1f, 1f)) {
                    acc.box(
                        sx * hw * 1.06f, baseY + 0.25f,
                        -wl.wheelZ, 0.12f, 0.34f, 1.05f,
                        carbon[0], carbon[1], carbon[2], 1f, -0.62f
                    )
                    acc.box(
                        sx * hw * 1.12f, topY + 0.12f,
                        -hl * 0.84f, 0.045f, wingH * 0.72f, 0.36f,
                        aeroDark[0], aeroDark[1], aeroDark[2], 1f, -0.60f
                    )
                }
            }
            BodyStyle.DRIFT_COUPE -> {
                // Drift setup: wide side skirts, front canards and low stance details.
                for (sx in listOf(-1f, 1f)) {
                    acc.box(
                        sx * hw * 1.02f, baseY + 0.08f,
                        0f, 0.16f, 0.08f, 2.05f,
                        carbon[0], carbon[1], carbon[2], 1f, -0.62f
                    )
                    acc.box(
                        sx * hw * 0.92f, baseY + 0.23f,
                        hl * 0.82f, 0.28f, 0.08f, 0.42f,
                        accent[0], accent[1], accent[2], 1f, 0.25f
                    )
                }
            }
            BodyStyle.RALLY_HATCH -> {
                // Rally roof scoop, protective lower body and auxiliary lamps.
                acc.box(
                    0f, roofY + 0.07f, cabMidZ,
                    0.48f, 0.16f, 0.62f,
                    carbon[0], carbon[1], carbon[2], 1f, -0.62f
                )
                for (sx in listOf(-1f, 1f)) {
                    acc.box(
                        sx * hw * 1.02f, baseY + 0.10f,
                        0f, 0.12f, 0.22f, 1.80f,
                        aeroDark[0], aeroDark[1], aeroDark[2], 1f, -0.60f
                    )
                    acc.box(
                        sx * hw * 0.42f, baseY + bodyH * 0.48f,
                        hl * 1.01f, 0.18f, 0.15f, 0.07f,
                        1f, 0.92f, 0.72f, 1f, 0.8f
                    )
                }
            }
            BodyStyle.ARMORED_SUV -> {
                // Armored performance SUV: reinforced bumpers and side protection.
                acc.box(
                    0f, baseY + 0.12f, hl * 1.04f,
                    width * 0.92f, 0.28f, 0.22f,
                    aeroMetal[0], aeroMetal[1], aeroMetal[2], 1f, -0.66f
                )
                acc.box(
                    0f, baseY + 0.12f, -hl * 1.04f,
                    width * 0.92f, 0.28f, 0.22f,
                    aeroMetal[0], aeroMetal[1], aeroMetal[2], 1f, -0.66f
                )
                for (sx in listOf(-1f, 1f)) {
                    acc.box(
                        sx * hw * 1.02f, baseY + 0.30f,
                        0f, 0.15f, 0.34f, 2.10f,
                        carbon[0], carbon[1], carbon[2], 1f, -0.62f
                    )
                    acc.box(
                        sx * hw * 0.88f, roofY + 0.12f,
                        cabMidZ, 0.07f, 0.08f, cabSpan,
                        aeroMetal[0], aeroMetal[1], aeroMetal[2], 1f, -0.66f
                    )
                }
            }
            BodyStyle.FORMULA_OPEN -> {
                // Open-wheel racing details and aerodynamic sidepods.
                for (sx in listOf(-1f, 1f)) {
                    acc.box(
                        sx * width * 0.34f, baseY + 0.12f,
                        -0.05f, 0.48f, 0.28f, 1.35f,
                        p[0], p[1], p[2], 1f, -0.72f
                    )
                    acc.box(
                        sx * width * 0.48f, baseY + 0.04f,
                        hl * 1.04f, 0.12f, 0.07f, 0.48f,
                        carbon[0], carbon[1], carbon[2], 1f, -0.62f
                    )
                }
                acc.box(
                    0f, baseY + 0.02f, -hl * 1.02f,
                    width * 0.94f, 0.06f, 0.42f,
                    carbon[0], carbon[1], carbon[2], 1f, -0.62f
                )
            }
        }

        return acc.build()
    }

    /**
     * 5 DISTINCT, ORIGINAL 3D APEX BLITZ COMBAT WEAPON EMBLEM MESHES!
     */
    fun buildPowerUpMesh(type: PowerUpType): GlMesh {
        val acc = MeshAccumulator()
        val rgb = longToRgb(type.hexColor)
        val r = rgb[0]; val g = rgb[1]; val b = rgb[2]

        when (type) {
            PowerUpType.ARC_VOLT -> {
                // Twin high-voltage Tesla coils with crackling energy arc core
                acc.cylinderY(-0.56f, -0.35f, 0f, 0.22f, 0.14f, 1.35f, 8, 0.18f, 0.26f, 0.36f, 1f, -0.3f)
                acc.cylinderY(0.56f, -0.35f, 0f, 0.22f, 0.14f, 1.35f, 8, 0.18f, 0.26f, 0.36f, 1f, -0.3f)
                acc.sphere(-0.56f, 0.85f, 0f, 0.26f, 8, 6, r, g, b, 1f, 1f)
                acc.sphere(0.56f, 0.85f, 0f, 0.26f, 8, 6, r, g, b, 1f, 1f)
                acc.box(0f, 0.55f, 0f, 1.05f, 0.18f, 0.18f, 1f, 1f, 1f, 1f, 1f)
                acc.box(0f, 0.15f, 0f, 0.85f, 0.16f, 0.16f, r, g, b, 1f, 1f)
            }
            PowerUpType.PLASMA_LANCE -> {
                // Glowing crimson plasma orb framed by spearhead blades
                acc.sphere(0f, 0f, 0f, 0.56f, 10, 6, r, g, b, 1f, 1f)
                acc.sphere(0f, 0f, 0f, 0.36f, 8, 5, 1f, 0.92f, 0.32f, 1f, 1f)
                acc.cylinderZ(0f, 0f, 0.72f, 0.30f, 0.03f, 0.95f, 8, r, g, b, 1f, 1f)
                acc.box(0f, 0f, -0.35f, 1.55f, 0.10f, 0.38f, 0.92f, 0.96f, 1f, 1f, 0.65f)
            }
            PowerUpType.VORTEX_SLAM -> {
                // Electric violet shockwave ring + orbiting discharge spikes
                acc.sphere(0f, 0f, 0f, 0.42f, 10, 6, 1f, 1f, 1f, 1f, 1f)
                for (i in 0 until 8) {
                    val ang = (i.toFloat() / 8f) * 2f * PI.toFloat()
                    acc.box(cos(ang) * 0.92f, 0f, sin(ang) * 0.92f, 0.30f, 0.24f, 0.30f, r, g, b, 1f, 1f)
                    acc.box(cos(ang) * 0.70f, sin(ang) * 0.70f, 0f, 0.20f, 0.20f, 0.20f, 0f, 0.92f, 1f, 1f, 1f)
                }
            }
            PowerUpType.MAGMA_TRAP -> {
                // Molten armored fire canister with blazing crown
                acc.cylinderY(0f, -0.45f, 0f, 0.56f, 0.64f, 0.72f, 10, 0.22f, 0.14f, 0.10f, 1f, 0.1f)
                acc.sphere(0f, 0.25f, 0f, 0.52f, 10, 6, r, g, b, 1f, 1f)
                acc.cylinderY(0f, 0.55f, 0f, 0.44f, 0.04f, 0.95f, 8, 1f, 0.90f, 0.18f, 1f, 1f)
                for (i in 0 until 4) {
                    val ang = (i.toFloat() / 4f) * 2f * PI.toFloat()
                    acc.box(cos(ang) * 0.68f, -0.10f, sin(ang) * 0.68f, 0.22f, 0.55f, 0.22f, r, g, b, 1f, 1f)
                }
            }
            PowerUpType.HYPER_SURGE -> {
                // Aggressive twin neon-gold turbo ram chevrons
                acc.cylinderZ(0f, -0.25f, 0f, 0.36f, 0.48f, 1.35f, 10, 0.18f, 0.20f, 0.26f, 1f, -0.2f)
                acc.cylinderZ(0f, -0.25f, 0.90f, 0.48f, 0.05f, 0.85f, 10, r, g, b, 1f, 1f)
                acc.box(-0.58f, 0.25f, 0f, 0.26f, 0.42f, 1.05f, r, g, b, 1f, 1f)
                acc.box(0.58f, 0.25f, 0f, 0.26f, 0.42f, 1.05f, r, g, b, 1f, 1f)
                acc.cylinderZ(0f, -0.25f, -1.0f, 0.04f, 0.34f, 0.90f, 8, 1f, 0.55f, 0.08f, 1f, 1f)
            }
            PowerUpType.REPAIR_KIT -> {
                // Glowing emerald cross repair module inside clean ring
                acc.box(0f, 0.15f, 0f, 1.15f, 0.36f, 0.36f, r, g, b, 1f, 1f)
                acc.box(0f, 0.15f, 0f, 0.36f, 1.15f, 0.36f, r, g, b, 1f, 1f)
                for (i in 0 until 8) {
                    val ang = (i.toFloat() / 8f) * 2f * PI.toFloat()
                    acc.box(cos(ang) * 0.88f, 0.15f + sin(ang) * 0.88f, 0f, 0.18f, 0.18f, 0.18f, 0.85f, 1f, 0.92f, 1f, 1f)
                }
            }
            PowerUpType.AEGIS_SHIELD -> {
                // Oval glowing electric shield badge
                acc.sphere(0f, 0.12f, 0f, 0.62f, 12, 6, r, g, b, 0.85f, 1f)
                for (i in 0 until 10) {
                    val ang = (i.toFloat() / 10f) * 2f * PI.toFloat()
                    acc.box(cos(ang) * 0.95f, 0.12f + sin(ang) * 0.72f, 0f, 0.22f, 0.22f, 0.20f, 0.92f, 0.98f, 1f, 1f, 1f)
                }
            }
            PowerUpType.CRYO_PULSE -> {
                // Crisp freezing ice-crystal starburst
                acc.sphere(0f, 0.15f, 0f, 0.34f, 8, 5, 1f, 1f, 1f, 1f, 1f)
                for (i in 0 until 6) {
                    val ang = (i.toFloat() / 6f) * 2f * PI.toFloat()
                    acc.box(cos(ang) * 0.68f, 0.15f, sin(ang) * 0.68f, 0.72f, 0.16f, 0.18f, r, g, b, 1f, 1f)
                }
                acc.cylinderY(0f, -0.58f, 0f, 0.12f, 0.04f, 0.70f, 6, r, g, b, 1f, 1f)
                acc.cylinderY(0f, 0.18f, 0f, 0.16f, 0.04f, 0.72f, 6, r, g, b, 1f, 1f)
            }
            PowerUpType.RAIL_STRIKE -> {
                // Twin golden electromagnetic rail barrels with bright core
                acc.cylinderZ(-0.34f, 0.12f, 0f, 0.16f, 0.12f, 1.85f, 8, 0.24f, 0.26f, 0.30f, 1f, -0.3f)
                acc.cylinderZ(0.34f, 0.12f, 0f, 0.16f, 0.12f, 1.85f, 8, 0.24f, 0.26f, 0.30f, 1f, -0.3f)
                acc.cylinderZ(0f, 0.12f, 0.18f, 0.14f, 0.06f, 2.05f, 8, r, g, b, 1f, 1f)
                acc.box(0f, 0.12f, -0.50f, 0.92f, 0.42f, 0.48f, r, g, b, 1f, 1f)
            }
            PowerUpType.SHOCK_MINE -> {
                // Pulsing magenta-violet EMP orb with orbiting prongs
                acc.sphere(0f, 0.10f, 0f, 0.48f, 10, 6, r, g, b, 1f, 1f)
                for (i in 0 until 6) {
                    val ang = (i.toFloat() / 6f) * 2f * PI.toFloat()
                    acc.box(cos(ang) * 0.80f, 0.10f, sin(ang) * 0.80f, 0.22f, 0.22f, 0.22f, 1f, 0.96f, 1f, 1f, 1f)
                }
            }
            PowerUpType.GRAVITY_WELL -> {
                // Dark core singularity ringed by violet gravitational horizon cubes
                acc.sphere(0f, 0.10f, 0f, 0.40f, 10, 6, 0.12f, 0.04f, 0.25f, 1f, 0.8f)
                for (i in 0 until 10) {
                    val ang = (i.toFloat() / 10f) * 2f * PI.toFloat()
                    acc.box(cos(ang) * 0.88f, 0.10f, sin(ang) * 0.88f, 0.20f, 0.12f, 0.28f, r, g, b, 1f, 1f)
                    acc.box(cos(ang) * 0.62f, 0.10f + sin(ang) * 0.34f, sin(ang) * 0.62f, 0.14f, 0.14f, 0.14f, 0.82f, 0.72f, 1f, 1f, 1f)
                }
            }
            PowerUpType.PHASE_SHIFT -> {
                // Translucent spectral diamond chassis with twin cyan wings
                acc.sphere(0f, 0.14f, 0f, 0.46f, 10, 6, r, g, b, 0.78f, 1f)
                acc.box(-0.74f, 0.14f, 0f, 0.56f, 0.16f, 0.95f, 1f, 1f, 1f, 0.82f, 1f)
                acc.box(0.74f, 0.14f, 0f, 0.56f, 0.16f, 0.95f, 1f, 1f, 1f, 0.82f, 1f)
                acc.cylinderZ(0f, 0.14f, 0.62f, 0.26f, 0.05f, 0.78f, 8, r, g, b, 0.9f, 1f)
            }
            PowerUpType.CRYO_LOCK -> {
                // Heavy glowing absolute-zero ice prison crystal
                acc.box(0f, 0.12f, 0f, 0.96f, 0.96f, 0.96f, r, g, b, 0.88f, 1f)
                acc.sphere(0f, 0.12f, 0f, 0.36f, 8, 5, 1f, 1f, 1f, 1f, 1f)
                for (sx in listOf(-0.62f, 0.62f)) {
                    for (sy in listOf(-0.48f, 0.72f)) {
                        acc.box(sx, sy, 0f, 0.20f, 0.26f, 0.20f, 0.85f, 0.99f, 1f, 1f, 1f)
                    }
                }
            }
            PowerUpType.POWER_CUT -> {
                // Cracked amber high-voltage circuit breaker emblem
                acc.box(0f, 0.12f, 0f, 0.92f, 0.58f, 0.36f, 0.16f, 0.14f, 0.10f, 1f, 0.2f)
                acc.box(-0.24f, 0.22f, 0.24f, 0.28f, 0.68f, 0.16f, r, g, b, 1f, 1f)
                acc.box(0.24f, -0.02f, 0.24f, 0.28f, 0.68f, 0.16f, 1f, 0.88f, 0.20f, 1f, 1f)
                acc.sphere(0f, 0.58f, 0f, 0.22f, 8, 5, r, g, b, 1f, 1f)
            }
            PowerUpType.VOLT_STORM -> {
                // Triple golden storm crown radiating lightning prongs
                acc.sphere(0f, 0.26f, 0f, 0.42f, 10, 6, 1f, 1f, 1f, 1f, 1f)
                for (i in 0 until 6) {
                    val ang = (i.toFloat() / 6f) * 2f * PI.toFloat()
                    acc.cylinderY(cos(ang) * 0.72f, -0.45f, sin(ang) * 0.72f, 0.14f, 0.04f, 1.35f, 6, r, g, b, 1f, 1f)
                }
                acc.box(0f, 0.26f, 0f, 1.65f, 0.16f, 0.16f, r, g, b, 1f, 1f)
            }
        }
        return acc.build()
    }

    /** Roadside breakable barrel / traffic cone mesh */
    fun buildBarrelMesh(): GlMesh {
        val acc = MeshAccumulator()
        acc.cylinderY(0f, 0f, 0f, 0.52f, 0.52f, 1.15f, 10, 1.0f, 0.28f, 0.10f, 1f, 0.2f)
        acc.cylinderY(0f, 0.42f, 0f, 0.54f, 0.54f, 0.24f, 10, 1.0f, 0.92f, 0.22f, 1f, 0.65f)
        return acc.build()
    }

    fun buildConeMesh(): GlMesh {
        val acc = MeshAccumulator()
        acc.box(0f, 0.06f, 0f, 0.82f, 0.12f, 0.82f, 0.12f, 0.12f, 0.15f, 1f, 0f)
        acc.cylinderY(0f, 0.12f, 0f, 0.34f, 0.08f, 0.95f, 8, 1.0f, 0.42f, 0.05f, 1f, 0.4f)
        acc.cylinderY(0f, 0.45f, 0f, 0.26f, 0.20f, 0.22f, 8, 1.0f, 1.0f, 1.0f, 1f, 0.85f)
        return acc.build()
    }

    /** 3D plasma lance projectile mesh */
    fun buildMissileMesh(): GlMesh {
        val acc = MeshAccumulator()
        acc.sphere(0f, 0f, 0.25f, 0.46f, 10, 6, 1f, 0.18f, 0.34f, 1f, 1f)
        acc.sphere(0f, 0f, 0.25f, 0.28f, 8, 5, 1f, 0.94f, 0.38f, 1f, 1f)
        acc.cylinderZ(0f, 0f, -0.55f, 0.06f, 0.36f, 1.55f, 8, 1f, 0.48f, 0.08f, 1f, 1f)
        acc.box(0f, 0f, -0.25f, 1.15f, 0.08f, 0.45f, 1f, 0.20f, 0.38f, 1f, 1f)
        return acc.build()
    }

    /** Large blazing red-orange fireball orb mesh for dropped MAGMA_TRAP hazards */
    fun buildSpikedMineMesh(): GlMesh {
        val acc = MeshAccumulator()
        // White-yellow superheated core
        acc.sphere(0f, 0f, 0f, 0.52f, 10, 7, 1f, 0.96f, 0.52f, 1f, emissive = 1.0f)
        // Bright molten orange-red main fireball body
        acc.sphere(0f, 0f, 0f, 0.88f, 12, 8, 1f, 0.36f, 0.04f, 0.94f, emissive = 1.0f)
        // Fiery crimson outer corona flare tongues (8 alternating blazing spikes)
        for (i in 0 until 8) {
            val a = (i.toFloat() / 8f) * 2f * PI.toFloat()
            val yOff = if (i % 2 == 0) 0.28f else -0.22f
            val tx = cos(a) * 0.96f
            val tz = sin(a) * 0.96f
            acc.sphere(tx, yOff, tz, 0.32f, 7, 5, 1f, 0.56f, 0.06f, 0.92f, emissive = 1.0f)
            acc.box(cos(a) * 1.18f, yOff * 1.35f, sin(a) * 1.18f, 0.24f, 0.42f, 0.24f, 1f, 0.16f, 0.03f, 0.90f, emissive = 1.0f)
        }
        // Upward flame crown peaks
        acc.cylinderY(0f, 0.92f, 0f, 0.48f, 0.06f, 0.95f, 8, 1f, 0.72f, 0.12f, 0.92f, emissive = 1.0f)
        acc.cylinderY(0f, -0.78f, 0f, 0.06f, 0.42f, 0.65f, 8, 1f, 0.22f, 0.02f, 0.88f, emissive = 1.0f)
        return acc.build()
    }

    fun buildDiamondMesh(): GlMesh = buildPowerUpMesh(PowerUpType.ARC_VOLT)

    fun buildUnitCubeMesh(): GlMesh {
        val acc = MeshAccumulator()
        acc.box(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, emissive = 1f)
        return acc.build()
    }

    fun buildShieldDomeMesh(): GlMesh {
        val acc = MeshAccumulator()
        val segs = 16
        val rings = 8
        val radX = 3.25f
        val radY = 2.15f
        val radZ = 4.05f
        for (y in 0 until rings) {
            val phi0 = (-0.10f + (y.toFloat() / rings) * 0.62f) * PI.toFloat()
            val phi1 = (-0.10f + ((y + 1).toFloat() / rings) * 0.62f) * PI.toFloat()
            for (x in 0 until segs) {
                val th0 = (x.toFloat() / segs) * 2f * PI.toFloat()
                val th1 = ((x + 1).toFloat() / segs) * 2f * PI.toFloat()
                val p0 = Vec3(cos(th0) * cos(phi0) * radX, sin(phi0) * radY + 0.65f, sin(th0) * cos(phi0) * radZ)
                val p1 = Vec3(cos(th1) * cos(phi0) * radX, sin(phi0) * radY + 0.65f, sin(th1) * cos(phi0) * radZ)
                val p2 = Vec3(cos(th1) * cos(phi1) * radX, sin(phi1) * radY + 0.65f, sin(th1) * cos(phi1) * radZ)
                val p3 = Vec3(cos(th0) * cos(phi1) * radX, sin(phi1) * radY + 0.65f, sin(th0) * cos(phi1) * radZ)
                acc.quad(p0, p1, p2, p3, 0.25f, 0.88f, 1.0f, 0.20f, emissive = 1f)
            }
        }
        // Electric crackling rib meridian arcs around the oval dome
        for (m in 0 until 3) {
            val rot = m * (PI.toFloat() / 3f)
            val cR = cos(rot); val sR = sin(rot)
            for (i in 0 until 12) {
                val a = (i.toFloat() / 12f) * PI.toFloat()
                val px = cos(a) * radX * cR
                val pz = cos(a) * radZ * sR
                val py = sin(a) * radY + 0.65f
                acc.box(px, py, pz, 0.14f, 0.14f, 0.14f, 0.86f, 0.98f, 1.0f, 0.78f, emissive = 1f)
            }
        }
        return acc.build()
    }

    fun buildRingMesh(innerR: Float = 0.75f, outerR: Float = 1.0f): GlMesh {
        val acc = MeshAccumulator()
        val segs = 20
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val p0 = Vec3(cos(a0) * innerR, 0f, sin(a0) * innerR)
            val p1 = Vec3(cos(a0) * outerR, 0f, sin(a0) * outerR)
            val p2 = Vec3(cos(a1) * outerR, 0f, sin(a1) * outerR)
            val p3 = Vec3(cos(a1) * innerR, 0f, sin(a1) * innerR)
            acc.quad(p0, p1, p2, p3, 1f, 1f, 1f, 0.85f, emissive = 1f, customNormal = Vec3(0f, 1f, 0f))
        }
        return acc.build()
    }

    fun buildSkyDome(): FloatBuffer {
        val verts = ArrayList<Float>()
        val segs = 16
        val rings = 8
        val rad = 360f
        fun push(p: Vec3) {
            verts.add(p.x); verts.add(p.y); verts.add(p.z)
        }
        for (y in 0 until rings) {
            val phi0 = (y.toFloat() / rings - 0.15f) * PI.toFloat() * 0.65f
            val phi1 = ((y + 1).toFloat() / rings - 0.15f) * PI.toFloat() * 0.65f
            for (x in 0 until segs) {
                val th0 = (x.toFloat() / segs) * 2f * PI.toFloat()
                val th1 = ((x + 1).toFloat() / segs) * 2f * PI.toFloat()
                val p0 = Vec3(cos(th0) * cos(phi0) * rad, sin(phi0) * rad, sin(th0) * cos(phi0) * rad)
                val p1 = Vec3(cos(th1) * cos(phi0) * rad, sin(phi0) * rad, sin(th1) * cos(phi0) * rad)
                val p2 = Vec3(cos(th1) * cos(phi1) * rad, sin(phi1) * rad, sin(th1) * cos(phi1) * rad)
                val p3 = Vec3(cos(th0) * cos(phi1) * rad, sin(phi1) * rad, sin(th0) * cos(phi1) * rad)
                push(p0); push(p1); push(p2)
                push(p0); push(p2); push(p3)
            }
        }
        val arr = verts.toFloatArray()
        return ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(arr); position(0)
        }
    }

    /**
     * Bright industrial-modern 3D Garage Showroom hangar matching reference screenshot:
     * - Light-gray polished concrete floor with painted white turntable rings
     * - Ribbed steel columns & roof trusses with bright rectangular skylights
     * - Back wall open sunlit bay door + twin circular industrial exhaust fans
     * - Frosted side glass grid windows & subtle translucent volumetric sunbeams
     */
    fun buildGarageShowroomMesh(): GlMesh {
        val acc = MeshAccumulator()
        val floorCol = floatArrayOf(0.18f, 0.21f, 0.26f)
        val wallCol = floatArrayOf(0.14f, 0.17f, 0.22f)
        val wallLight = floatArrayOf(0.24f, 0.28f, 0.35f)
        val steelCol = floatArrayOf(0.10f, 0.12f, 0.16f)
        val shutterSlate = floatArrayOf(0.20f, 0.23f, 0.28f)

        // Wide dark polished showroom concrete floor (-2.75f triggers glossy showroom concrete shader!)
        acc.quad(
            Vec3(-18f, 0f, -14f), Vec3(18f, 0f, -14f),
            Vec3(18f, 0f, 14f), Vec3(-18f, 0f, 14f),
            floorCol[0], floorCol[1], floorCol[2], 1f, emissive = -2.75f, customNormal = Vec3(0f, 1f, 0f)
        )
        // Elevated sleek central turntable plinth with beveled graphite rim
        val segs = 40
        acc.cylinderY(0f, -0.02f, 0f, 3.38f, 3.28f, 0.06f, segs, 0.08f, 0.10f, 0.14f, 1f, -0.45f)
        acc.cylinderY(0f, 0.01f, 0f, 3.12f, 3.12f, 0.04f, segs, 0.22f, 0.25f, 0.31f, 1f, -2.75f)
        // Glowing cyan precision turntable calibration ring + subtle amber corner ticks
        for (radPair in listOf(Triple(3.02f, 3.10f, true), Triple(3.38f, 3.44f, false))) {
            val rIn = radPair.first
            val rOut = radPair.second
            val isCyan = radPair.third
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
                val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
                val cr = if (isCyan) 0.10f else 0.98f
                val cg = if (isCyan) 0.88f else 0.68f
                val cb = if (isCyan) 1.0f else 0.18f
                acc.quad(
                    Vec3(cos(a0) * rIn, 0.045f, sin(a0) * rIn),
                    Vec3(cos(a0) * rOut, 0.045f, sin(a0) * rOut),
                    Vec3(cos(a1) * rOut, 0.045f, sin(a1) * rOut),
                    Vec3(cos(a1) * rIn, 0.045f, sin(a1) * rIn),
                    cr, cg, cb, if (isCyan) 0.95f else 0.72f, emissive = 0.92f, customNormal = Vec3(0f, 1f, 0f)
                )
            }
        }

        // Back wall (-Z = -9.5f): fully enclosed modern garage with dark slatted metallic shutter door!
        val bz = -9.5f
        acc.box(-8.5f, 4.2f, bz, 11f, 8.4f, 0.5f, wallCol[0], wallCol[1], wallCol[2], 1f, -1.04f)
        acc.box(8.5f, 4.2f, bz, 11f, 8.4f, 0.5f, wallCol[0], wallCol[1], wallCol[2], 1f, -1.04f)
        acc.box(0f, 7.1f, bz, 6.6f, 2.6f, 0.5f, wallLight[0], wallLight[1], wallLight[2], 1f, -1.04f)
        // Closed ribbed metallic roller shutter door (eliminates blinding sky/void appearance!)
        acc.quad(
            Vec3(-3.05f, 0f, bz + 0.04f), Vec3(3.05f, 0f, bz + 0.04f),
            Vec3(3.05f, 5.8f, bz + 0.04f), Vec3(-3.05f, 5.8f, bz + 0.04f),
            shutterSlate[0] * 0.78f, shutterSlate[1] * 0.78f, shutterSlate[2] * 0.80f, 1f, emissive = -0.55f, customNormal = Vec3(0f, 0f, 1f)
        )
        for (slat in 0..16) {
            val sy = 0.20f + slat * 0.34f
            val shade = if (slat % 2 == 0) 1.0f else 0.82f
            acc.box(0f, sy, bz + 0.14f, 6.0f, 0.24f, 0.10f, shutterSlate[0] * shade, shutterSlate[1] * shade, shutterSlate[2] * shade, 1f, -0.45f)
        }
        // Subtle narrow top transom window band above the shutter door
        acc.box(0f, 5.95f, bz + 0.22f, 5.6f, 0.22f, 0.12f, 0.12f, 0.82f, 1.0f, 1f, 0.78f)
        acc.box(-3.2f, 3.0f, bz + 0.30f, 0.42f, 6.2f, 0.55f, steelCol[0], steelCol[1], steelCol[2], 1f, -1.04f)
        acc.box(3.2f, 3.0f, bz + 0.30f, 0.42f, 6.2f, 0.55f, steelCol[0], steelCol[1], steelCol[2], 1f, -1.04f)
        // Glowing vertical cyan LED accents flanking the closed shutter bay door
        acc.box(-3.46f, 3.0f, bz + 0.46f, 0.09f, 5.4f, 0.08f, 0.08f, 0.88f, 1.0f, 1f, 1.0f)
        acc.box(3.46f, 3.0f, bz + 0.46f, 0.09f, 5.4f, 0.08f, 0.08f, 0.88f, 1.0f, 1f, 1.0f)

        // Overhead rolled garage door casing
        for (s in 0..2) {
            acc.box(0f, 6.20f + s * 0.24f, bz + 0.34f, 6.3f, 0.20f, 0.20f, 0.26f, 0.29f, 0.34f, 1f, -1.04f)
        }
        // Twin circular industrial exhaust fans on back wall left & right
        for (fx in listOf(-5.8f, 5.8f)) {
            acc.cylinderZ(fx, 4.9f, bz + 0.26f, 1.55f, 1.55f, 0.24f, 16, steelCol[0], steelCol[1], steelCol[2], 1f, -1.04f)
            acc.cylinderZ(fx, 4.9f, bz + 0.34f, 1.32f, 1.32f, 0.14f, 16, 0.24f, 0.28f, 0.34f, 1f, -0.35f)
            for (b in 0..3) {
                val ang = b * (PI.toFloat() * 0.5f) + 0.35f
                acc.box(fx + cos(ang) * 0.52f, 4.9f + sin(ang) * 0.52f, bz + 0.42f, 0.24f, 1.05f, 0.08f, steelCol[0], steelCol[1], steelCol[2], 1f, 0f)
            }
        }

        // Pro Motorsport Garage Equipment along the back corners: Red/Charcoal Rolling Tool Cabinets & Tire Racks!
        for (side in listOf(-1f, 1f)) {
            val tx = side * 6.2f
            // Multi-drawer red motorsport tool chest
            acc.box(tx, 0.95f, bz + 1.05f, 2.8f, 1.75f, 0.95f, 0.72f, 0.12f, 0.15f, 1f, -0.55f)
            acc.box(tx, 1.86f, bz + 1.05f, 2.9f, 0.12f, 1.02f, 0.18f, 0.20f, 0.24f, 1f, -0.45f)
            for (d in 0..4) {
                acc.box(tx, 0.35f + d * 0.30f, bz + 1.54f, 2.4f, 0.05f, 0.05f, 0.86f, 0.89f, 0.94f, 1f, -0.35f)
            }
            // Stacked spare slick tires on a steel rack next to the tool chest
            val rx = side * 9.0f
            acc.box(rx, 1.45f, bz + 1.0f, 2.1f, 0.12f, 0.95f, steelCol[0], steelCol[1], steelCol[2], 1f, -0.5f)
            for (k in 0..2) {
                val tireX = rx - 0.62f + k * 0.62f
                acc.cylinderX(tireX, 1.98f, bz + 1.0f, 0.44f, 0.36f, 12, 0.06f, 0.065f, 0.075f, 1f, 0f)
                acc.cylinderX(tireX + 0.18f, 1.98f, bz + 1.0f, 0.24f, 0.04f, 10, 0.82f, 0.86f, 0.92f, 1f, -0.45f)
                acc.cylinderX(tireX, 0.56f, bz + 1.0f, 0.44f, 0.36f, 12, 0.06f, 0.065f, 0.075f, 1f, 0f)
            }
        }

        // Left & Right enclosed showroom concrete walls with sleek tinted glass clerestory bands & glowing LED strips
        for (side in listOf(-1f, 1f)) {
            val wx = side * 12.2f
            acc.box(wx, 1.3f, 0f, 0.5f, 2.6f, 24f, wallCol[0], wallCol[1], wallCol[2], 1f, -1.04f)
            acc.box(wx, 7.2f, 0f, 0.5f, 2.4f, 24f, wallCol[0], wallCol[1], wallCol[2], 1f, -1.04f)
            acc.box(wx - side * 0.05f, 4.3f, 0f, 0.14f, 3.4f, 20f, 0.16f, 0.21f, 0.28f, 1f, -0.35f)
            acc.box(wx - side * 0.28f, 2.55f, 0f, 0.08f, 0.12f, 21f, if (side < 0f) 0.10f else 1.0f, if (side < 0f) 0.86f else 0.64f, if (side < 0f) 1.0f else 0.18f, 1f, 1.0f)
            for (wz in -9..9 step 3) {
                acc.box(wx - side * 0.22f, 4.2f, wz.toFloat(), 0.28f, 8.4f, 0.32f, steelCol[0], steelCol[1], steelCol[2], 1f, -1.04f)
            }
        }
        // Enclosed rear camera wall (+Z = +12.5f) so 360° camera rotation NEVER sees empty sky!
        acc.box(0f, 4.2f, 12.5f, 25f, 8.6f, 0.5f, wallCol[0], wallCol[1], wallCol[2], 1f, -1.04f)
        acc.box(0f, 2.55f, 12.22f, 22f, 0.12f, 0.08f, 0.10f, 0.86f, 1.0f, 1f, 0.92f)

        // Steel roof ceiling deck + structural trusses + bright overhead linear LED studio light boxes
        acc.quad(
            Vec3(-13f, 8.2f, -11f), Vec3(13f, 8.2f, -11f),
            Vec3(13f, 8.2f, 13f), Vec3(-13f, 8.2f, 13f),
            0.12f, 0.14f, 0.18f, 1f, emissive = -1.04f, customNormal = Vec3(0f, -1f, 0f)
        )
        for (tz in listOf(-6.8f, -3.2f, 0.4f, 4.0f)) {
            acc.box(0f, 7.85f, tz, 25f, 0.52f, 0.36f, steelCol[0], steelCol[1], steelCol[2], 1f, -1.04f)
        }
        for (lx in listOf(-4.2f, 0f, 4.2f)) {
            for (lz in listOf(-4.8f, -1.2f, 2.4f)) {
                acc.box(lx, 8.06f, lz, 2.8f, 0.10f, 0.9f, 0.96f, 0.98f, 1.0f, 1f, 1.0f)
            }
        }
        // Subtle moody cyan & warm spotlight cones over the hero turntable
        acc.quad(
            Vec3(-4.2f, 7.4f, -4.2f), Vec3(-2.4f, 7.4f, -4.2f),
            Vec3(-0.8f, 0.05f, -0.5f), Vec3(-3.2f, 0.05f, -0.5f),
            0.18f, 0.85f, 1.0f, 0.07f, emissive = 1.0f, customNormal = Vec3(0f, 0.6f, 0.8f)
        )
        acc.quad(
            Vec3(2.4f, 7.4f, -4.2f), Vec3(4.2f, 7.4f, -4.2f),
            Vec3(3.2f, 0.05f, -0.5f), Vec3(0.8f, 0.05f, -0.5f),
            1.0f, 0.92f, 0.78f, 0.06f, emissive = 1.0f, customNormal = Vec3(0f, 0.6f, 0.8f)
        )
        return acc.build()
    }

    private fun longToRgb(hex: Long): FloatArray = floatArrayOf(
        ((hex shr 16) and 0xFF) / 255f,
        ((hex shr 8) and 0xFF) / 255f,
        (hex and 0xFF) / 255f
    )
}
