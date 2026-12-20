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

class GlMesh(data: FloatArray) {
    val vertexCount: Int = data.size / FLOATS_PER_VERTEX
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }

    companion object {
        // x,y,z (3) + nx,ny,nz (3) + r,g,b,a (4) + emissive (1) = 11 floats
        const val FLOATS_PER_VERTEX = 11
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

class MeshAccumulator {
    private var data = FloatArray(2048 * GlMesh.FLOATS_PER_VERTEX)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > data.size) {
            var next = data.size * 2
            while (next < size + extra) next *= 2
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

    fun build(): GlMesh = GlMesh(data.copyOf(size))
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

        val asphaltA = when {
            isDesert -> floatArrayOf(0.16f, 0.16f, 0.19f)
            isWet -> floatArrayOf(0.07f, 0.10f, 0.15f)
            else -> floatArrayOf(0.09f, 0.11f, 0.16f)
        }
        val asphaltB = when {
            isDesert -> floatArrayOf(0.20f, 0.20f, 0.23f)
            isWet -> floatArrayOf(0.10f, 0.14f, 0.21f)
            else -> floatArrayOf(0.12f, 0.15f, 0.22f)
        }
        val apronCol = when (track.trackId) {
            TrackId.SOLAR_DESERT -> floatArrayOf(0.68f, 0.50f, 0.28f)
            TrackId.CANYON_RUN -> floatArrayOf(0.32f, 0.16f, 0.12f)
            TrackId.REDLINE_GORGE -> floatArrayOf(0.12f, 0.16f, 0.12f)
            TrackId.SKY_BRIDGE -> floatArrayOf(0.05f, 0.14f, 0.22f)
            else -> floatArrayOf(0.04f, 0.06f, 0.11f)
        }

        for (i in 0 until count) {
            val a = pts[i]
            val b = pts[(i + 1) % count]
            val col = if (i % 2 == 0) asphaltA else asphaltB

            val aL = a.pos - a.right * hw
            val aR = a.pos + a.right * hw
            val bL = b.pos - b.right * hw
            val bR = b.pos + b.right * hw
            acc.quad(aL, aR, bR, bL, col[0], col[1], col[2], 1f, emissive = if (isWet) -0.45f else -0.2f, customNormal = a.up)

            // Double-road median / twin dashed center stripes
            if (i % 2 == 0) {
                val off = 0.03f
                val sep = 0.42f
                val mw = 0.14f
                for (side in listOf(-sep, sep)) {
                    acc.quad(
                        a.pos + a.right * (side - mw) + a.up * off,
                        a.pos + a.right * (side + mw) + a.up * off,
                        b.pos + b.right * (side + mw) + b.up * off,
                        b.pos + b.right * (side - mw) + b.up * off,
                        0.95f, 0.78f, 0.22f, 1f, emissive = 0.18f, customNormal = a.up
                    )
                }
            }

            // Secondary subtle lane dividers (3 lanes!)
            if (i % 3 == 0) {
                for (laneX in listOf(-hw * 0.36f, hw * 0.36f)) {
                    val mw = 0.10f
                    acc.quad(
                        a.pos + a.right * (laneX - mw) + a.up * 0.025f,
                        a.pos + a.right * (laneX + mw) + a.up * 0.025f,
                        b.pos + b.right * (laneX + mw) + b.up * 0.025f,
                        b.pos + b.right * (laneX - mw) + b.up * 0.025f,
                        0.45f, 0.60f, 0.78f, 1f, emissive = 0.08f, customNormal = a.up
                    )
                }
            }

            // Start / Finish checkered line
            if (i == 0) {
                val cells = 12
                val cw = (hw * 2f) / cells
                for (c in 0 until cells) {
                    val x0 = -hw + c * cw
                    val x1 = x0 + cw
                    val white = c % 2 == 0
                    val cr = if (white) 0.98f else 0.08f
                    val cg = if (white) 0.98f else 0.08f
                    val cb = if (white) 1.0f else 0.12f
                    acc.quad(
                        a.pos + a.right * x0 + a.up * 0.05f,
                        a.pos + a.right * x1 + a.up * 0.05f,
                        b.pos + b.right * x1 + b.up * 0.05f,
                        b.pos + b.right * x0 + b.up * 0.05f,
                        cr, cg, cb, 1f, emissive = if (white) 0.65f else 0f, customNormal = a.up
                    )
                }
            }

            // Glowing rails + corner warning chevrons
            val railH = if (a.onBridge) 1.35f else 1.05f
            val curbW = 0.72f
            val isCorner = kotlin.math.abs(a.curvature) > 0.25f
            val leftCol = if (isCorner && a.curvature > 0f) floatArrayOf(1f, 0.65f, 0f) else floatArrayOf(0f, 0.90f, 1f)
            val rightCol = if (isCorner && a.curvature < 0f) floatArrayOf(1f, 0.65f, 0f) else floatArrayOf(1f, 0.12f, 0.54f)

            acc.quad(aL, aL + a.up * railH, bL + b.up * railH, bL, 0.11f, 0.14f, 0.22f, 1f, 0f, a.right)
            acc.quad(
                aL + a.right * 0.08f + a.up * (railH - 0.26f),
                aL + a.right * 0.08f + a.up * (railH + 0.06f),
                bL + b.right * 0.08f + b.up * (railH + 0.06f),
                bL + b.right * 0.08f + b.up * (railH - 0.26f),
                leftCol[0], leftCol[1], leftCol[2], 1f, 1f, a.right
            )
            acc.quad(
                aL, aL + a.right * curbW + a.up * 0.02f, bL + b.right * curbW + b.up * 0.02f, bL,
                leftCol[0] * 0.45f, leftCol[1] * 0.45f, leftCol[2] * 0.45f, 1f, 0.55f, a.up
            )

            acc.quad(aR, bR, bR + b.up * railH, aR + a.up * railH, 0.11f, 0.14f, 0.22f, 1f, 0f, a.right * -1f)
            acc.quad(
                aR - a.right * 0.08f + a.up * (railH - 0.26f),
                bR - b.right * 0.08f + b.up * (railH - 0.26f),
                bR - b.right * 0.08f + b.up * (railH + 0.06f),
                aR - a.right * 0.08f + a.up * (railH + 0.06f),
                rightCol[0], rightCol[1], rightCol[2], 1f, 1f, a.right * -1f
            )
            acc.quad(
                aR - a.right * curbW + a.up * 0.02f, aR, bR, bR - b.right * curbW + b.up * 0.02f,
                rightCol[0] * 0.45f, rightCol[1] * 0.45f, rightCol[2] * 0.45f, 1f, 0.55f, a.up
            )

            // Under-bridge steel girder underside so bridges look thick & structural
            if (a.onBridge) {
                val deckDepth = 1.6f
                acc.quad(aL - a.up * deckDepth, aL, bL, bL - b.up * deckDepth, 0.16f, 0.19f, 0.26f, 1f, 0f, a.right * -1f)
                acc.quad(aR, aR - a.up * deckDepth, bR - b.up * deckDepth, bR, 0.16f, 0.19f, 0.26f, 1f, 0f, a.right)
                acc.quad(aR - a.up * deckDepth, aL - a.up * deckDepth, bL - b.up * deckDepth, bR - b.up * deckDepth, 0.10f, 0.12f, 0.18f, 1f, 0f, a.up * -1f)
            } else if (!a.inTunnel) {
                // Ground shoulder apron
                val apronW = 24f
                acc.quad(
                    aL - a.right * apronW - a.up * 0.5f, aL - a.up * 0.5f,
                    bL - b.up * 0.5f, bL - b.right * apronW - b.up * 0.5f,
                    apronCol[0], apronCol[1], apronCol[2], 1f, customNormal = a.up
                )
                acc.quad(
                    aR - a.up * 0.5f, aR + a.right * apronW - a.up * 0.5f,
                    bR + b.right * apronW - b.up * 0.5f, bR - b.up * 0.5f,
                    apronCol[0], apronCol[1], apronCol[2], 1f, customNormal = a.up
                )
            }
        }

        return acc.build()
    }

    /** Builds dramatic 3D curved tunnels, vaulted ribs, LED ceiling strips, suspension bridges, towers, cables, and ocean water! */
    fun buildStructuresMesh(track: TrackGeometry): GlMesh {
        val acc = MeshAccumulator()
        val pts = track.samples
        val hw = track.roadHalfWidth

        // --- 3D TUNNELS ---
        val archSegs = 8
        val tunnelWallR = hw + 1.4f
        val tunnelWallH = 10.6f
        val tunnelLightCol = when (track.trackId) {
            TrackId.CANYON_RUN -> floatArrayOf(1f, 0.68f, 0.25f)
            TrackId.METRO_TUNNEL -> floatArrayOf(0.0f, 0.95f, 1.0f)
            TrackId.REDLINE_GORGE -> floatArrayOf(1f, 0.25f, 0.42f)
            TrackId.STORM_COAST -> floatArrayOf(0.45f, 0.9f, 1.0f)
            else -> floatArrayOf(0.95f, 0.95f, 1.0f)
        }
        val wallCol = floatArrayOf(0.11f, 0.13f, 0.18f)

        for (zone in track.tunnelZones) {
            for (i in zone.startIdx until zone.endIdx.coerceAtMost(pts.size - 1)) {
                val a = pts[i]
                val b = pts[i + 1]
                // Vaulted arch inner wall
                for (k in 0 until archSegs) {
                    val th0 = (k.toFloat() / archSegs) * PI.toFloat()
                    val th1 = ((k + 1).toFloat() / archSegs) * PI.toFloat()
                    val p0a = a.pos + a.right * (cos(th0) * tunnelWallR) + a.up * (sin(th0) * tunnelWallH)
                    val p1a = a.pos + a.right * (cos(th1) * tunnelWallR) + a.up * (sin(th1) * tunnelWallH)
                    val p0b = b.pos + b.right * (cos(th0) * tunnelWallR) + b.up * (sin(th0) * tunnelWallH)
                    val p1b = b.pos + b.right * (cos(th1) * tunnelWallR) + b.up * (sin(th1) * tunnelWallH)
                    val shade = if (i % 2 == 0) 1.0f else 0.78f
                    val inwardN = (a.right * (-cos((th0 + th1) * 0.5f)) + a.up * (-sin((th0 + th1) * 0.5f))).normalized()
                    acc.quad(
                        p0a, p1a, p1b, p0b,
                        wallCol[0] * shade, wallCol[1] * shade, wallCol[2] * shade, 1f,
                        emissive = 0f, customNormal = inwardN
                    )
                }
                // Glowing ceiling strip light every segment
                val c0 = a.pos + a.up * (tunnelWallH - 0.15f)
                val c1 = b.pos + b.up * (tunnelWallH - 0.15f)
                acc.quad(
                    c0 - a.right * 0.55f, c0 + a.right * 0.55f,
                    c1 + b.right * 0.55f, c1 - b.right * 0.55f,
                    tunnelLightCol[0], tunnelLightCol[1], tunnelLightCol[2], 1f,
                    emissive = 1f, customNormal = a.up * -1f
                )
                // Side amber/cyan guide strips inside tunnel
                val sideStripY = 2.6f
                acc.quad(
                    a.pos - a.right * (tunnelWallR - 0.15f) + a.up * sideStripY,
                    a.pos - a.right * (tunnelWallR - 0.15f) + a.up * (sideStripY + 0.35f),
                    b.pos - b.right * (tunnelWallR - 0.15f) + b.up * (sideStripY + 0.35f),
                    b.pos - b.right * (tunnelWallR - 0.15f) + b.up * sideStripY,
                    tunnelLightCol[0], tunnelLightCol[1], tunnelLightCol[2], 1f, 1f, a.right
                )
                acc.quad(
                    a.pos + a.right * (tunnelWallR - 0.15f) + a.up * (sideStripY + 0.35f),
                    a.pos + a.right * (tunnelWallR - 0.15f) + a.up * sideStripY,
                    b.pos + a.right * (tunnelWallR - 0.15f) + b.up * sideStripY,
                    b.pos + a.right * (tunnelWallR - 0.15f) + b.up * (sideStripY + 0.35f),
                    tunnelLightCol[0], tunnelLightCol[1], tunnelLightCol[2], 1f, 1f, a.right * -1f
                )
                // Structural concrete rib arches every 3 segments
                if ((i - zone.startIdx) % 3 == 0) {
                    val ribCol = if (i == zone.startIdx || i == zone.endIdx - 1) floatArrayOf(0.85f, 0.58f, 0.12f) else floatArrayOf(0.06f, 0.08f, 0.12f)
                    val sB = track.sampleAtDistance(a.s + 0.9f)
                    for (k in 0 until archSegs) {
                        val th0 = (k.toFloat() / archSegs) * PI.toFloat()
                        val th1 = ((k + 1).toFloat() / archSegs) * PI.toFloat()
                        val rIn = tunnelWallR - 0.55f
                        acc.quad(
                            a.pos + a.right * (cos(th0) * rIn) + a.up * (sin(th0) * (tunnelWallH - 0.5f)),
                            a.pos + a.right * (cos(th1) * rIn) + a.up * (sin(th1) * (tunnelWallH - 0.5f)),
                            sB.pos + sB.right * (cos(th1) * rIn) + sB.up * (sin(th1) * (tunnelWallH - 0.5f)),
                            sB.pos + sB.right * (cos(th0) * rIn) + sB.up * (sin(th0) * (tunnelWallH - 0.5f)),
                            ribCol[0], ribCol[1], ribCol[2], 1f,
                            emissive = if (i == zone.startIdx) 0.55f else 0f
                        )
                    }
                }
            }
        }

        // --- 3D SUSPENSION BRIDGES ---
        val pylonCol = when (track.trackId) {
            TrackId.SKY_BRIDGE -> floatArrayOf(0.82f, 0.24f, 0.18f) // iconic golden-gate vermilion
            TrackId.SOLAR_DESERT -> floatArrayOf(0.76f, 0.68f, 0.52f)
            else -> floatArrayOf(0.20f, 0.24f, 0.34f)
        }
        val beaconCol = floatArrayOf(1f, 0.2f, 0.2f)
        val cableCol = floatArrayOf(0.55f, 0.68f, 0.85f)

        for (zone in track.bridgeZones) {
            val zLen = (zone.endIdx - zone.startIdx).coerceAtLeast(1)
            val towerA = zone.startIdx + (zLen * 0.28f).toInt()
            val towerB = zone.startIdx + (zLen * 0.72f).toInt()
            val towerIndices = listOf(towerA, towerB).filter { it in pts.indices }
            val towerH = 34f

            // Suspension bridge twin towers
            for (tIdx in towerIndices) {
                val s = pts[tIdx]
                val yaw = atan2(s.forward.x, s.forward.z)
                val c = cos(yaw); val si = sin(yaw)
                val right = Vec3(c, 0f, -si)
                val fwd = Vec3(si, 0f, c)
                val pL = s.pos - right * (hw + 1.2f)
                val pR = s.pos + right * (hw + 1.2f)
                // Twin tall steel pylons plunging down into the water
                addOrientedBox(acc, pL + Vec3(0f, towerH * 0.5f - 10f, 0f), right, fwd, 2.4f, towerH + 20f, 3.0f, pylonCol, 0f)
                addOrientedBox(acc, pR + Vec3(0f, towerH * 0.5f - 10f, 0f), right, fwd, 2.4f, towerH + 20f, 3.0f, pylonCol, 0f)
                // Cross-bracing beams
                addOrientedBox(acc, s.pos + Vec3(0f, towerH - 2f, 0f), right, fwd, (hw + 2.5f) * 2f, 2.6f, 2.8f, pylonCol, 0f)
                addOrientedBox(acc, s.pos + Vec3(0f, towerH * 0.55f, 0f), right, fwd, (hw + 2.2f) * 2f, 1.8f, 2.2f, pylonCol, 0f)
                // Glowing red aviation beacon atop each pylon
                addOrientedBox(acc, pL + Vec3(0f, towerH + 1.2f, 0f), right, fwd, 1.0f, 1.2f, 1.0f, beaconCol, 1f)
                addOrientedBox(acc, pR + Vec3(0f, towerH + 1.2f, 0f), right, fwd, 1.0f, 1.2f, 1.0f, beaconCol, 1f)
            }

            // Diagonal stay cables & steel side trusses along bridge deck
            for (i in zone.startIdx until zone.endIdx.coerceAtMost(pts.size - 1)) {
                val a = pts[i]
                val b = pts[i + 1]
                // Vertical truss posts every 2 segments
                if (i % 2 == 0) {
                    val nearestTower = towerIndices.minByOrNull { kotlin.math.abs(it - i) }
                    for (side in listOf(-1f, 1f)) {
                        val deckPt = a.pos + a.right * (side * (hw + 0.85f))
                        if (nearestTower != null) {
                            val ts = pts[nearestTower]
                            val towerTop = ts.pos + ts.right * (side * (hw + 1.2f)) + Vec3(0f, towerH - 2f, 0f)
                            val thick = a.forward * 0.22f
                            acc.quad(deckPt - thick, deckPt + thick, towerTop + thick, towerTop - thick, cableCol[0], cableCol[1], cableCol[2], 0.9f, emissive = 0.15f)
                        }
                        // Lamp post along bridge railing
                        addOrientedBox(acc, deckPt + Vec3(0f, 4.2f, 0f), a.right, a.forward, 0.25f, 6.2f, 0.25f, floatArrayOf(0.16f, 0.2f, 0.28f), 0f)
                        addOrientedBox(acc, deckPt + Vec3(0f, 7.2f, 0f), a.right, a.forward, 0.9f, 0.35f, 0.5f, floatArrayOf(1f, 0.86f, 0.52f), 1f)
                    }
                }
                // Support piers under bridge every 6 segments
                if ((i - zone.startIdx) % 6 == 0) {
                    val pierH = (a.pos.y - track.waterLevelY).coerceAtLeast(10f)
                    for (side in listOf(-0.6f, 0.6f)) {
                        val pp = a.pos + a.right * (side * hw)
                        addOrientedBox(acc, pp - Vec3(0f, pierH * 0.5f + 1.4f, 0f), a.right, a.forward, 2.2f, pierH, 2.2f, floatArrayOf(0.16f, 0.18f, 0.24f), 0f)
                    }
                }
            }
        }

        // --- OCEAN / WATER PLANE UNDER BRIDGES ---
        if (track.trackId.hasBridge) {
            val wy = track.waterLevelY
            val wCol = when (track.trackId) {
                TrackId.SKY_BRIDGE -> floatArrayOf(0.06f, 0.26f, 0.48f)
                TrackId.SOLAR_DESERT -> floatArrayOf(0.08f, 0.36f, 0.46f)
                TrackId.STORM_COAST -> floatArrayOf(0.04f, 0.11f, 0.20f)
                else -> floatArrayOf(0.02f, 0.08f, 0.18f)
            }
            val span = 1800f
            acc.quad(
                Vec3(-span, wy, -span), Vec3(span, wy, -span),
                Vec3(span, wy, span), Vec3(-span, wy, span),
                wCol[0], wCol[1], wCol[2], 0.94f, emissive = -0.55f, customNormal = Vec3(0f, 1f, 0f)
            )
        }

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
                    addOrientedBox(acc, pL + Vec3(0f, h * 0.5f, 0f), right, forward, 1.1f, h, 1.1f, prop.colorRgb, 0f)
                    addOrientedBox(acc, pR + Vec3(0f, h * 0.5f, 0f), right, forward, 1.1f, h, 1.1f, prop.colorRgb, 0f)
                    addOrientedBox(acc, base + Vec3(0f, h, 0f), right, forward, prop.width + 1.4f, 1.25f, 1.45f, prop.colorRgb, 0f)
                    addOrientedBox(acc, base + Vec3(0f, h - 0.5f, 0f), right, forward, prop.width, 0.48f, 1.6f, prop.accentRgb, 1f)
                }
                0 -> {
                    // Realistic tower with alternating warm/cool lit window bands + rooftop beacon
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.5f, 0f), right, forward, prop.width, prop.height, prop.depth, prop.colorRgb, 0f)
                    val floors = (prop.height / 5.5f).toInt().coerceIn(3, 9)
                    for (f in 1..floors) {
                        val fy = f * (prop.height / (floors + 1f))
                        val winCol = if (f % 3 == 0) floatArrayOf(1.0f, 0.84f, 0.52f) else prop.accentRgb
                        addOrientedBox(acc, base + Vec3(0f, fy, 0f), right, forward, prop.width + 0.16f, 0.72f, prop.depth + 0.16f, winCol, if (f % 2 == 0) 0.75f else 0.35f)
                    }
                    addOrientedBox(acc, base + Vec3(0f, prop.height + 2.5f, 0f), right, forward, 0.45f, 5.0f, 0.45f, prop.accentRgb, 1f)
                }
                1 -> {
                    // Stepped canyon / alpine mesa cliff
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.35f, 0f), right, forward, prop.width, prop.height * 0.7f, prop.depth, prop.colorRgb, 0f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.8f, 0f), right, forward, prop.width * 0.65f, prop.height * 0.4f, prop.depth * 0.65f, prop.colorRgb, 0f)
                    addOrientedBox(acc, base + Vec3(0f, 3.2f, 0f), right, forward, prop.width * 0.2f, 0.7f, prop.depth + 0.25f, prop.accentRgb, 1f)
                }
                4 -> {
                    // Layered pine tree
                    acc.cylinderY(base.x, base.y, base.z, 0.65f, 0.45f, 3.2f, 6, prop.accentRgb[0], prop.accentRgb[1], prop.accentRgb[2], 1f, 0f)
                    acc.cylinderY(base.x, base.y + 2.8f, base.z, 3.2f, 0.2f, prop.height * 0.48f, 7, prop.colorRgb[0], prop.colorRgb[1], prop.colorRgb[2], 1f, 0f)
                    acc.cylinderY(base.x, base.y + 2.8f + prop.height * 0.30f, base.z, 2.3f, 0.05f, prop.height * 0.42f, 7, prop.colorRgb[0] * 1.15f, prop.colorRgb[1] * 1.15f, prop.colorRgb[2] * 1.15f, 1f, 0f)
                }
                5 -> {
                    // Desert solar panel array
                    addOrientedBox(acc, base + Vec3(0f, 1.8f, 0f), right, forward, 0.6f, 3.6f, 0.6f, floatArrayOf(0.5f, 0.52f, 0.56f), 0f)
                    addOrientedBox(acc, base + Vec3(0f, 3.8f, 0f), right, forward, prop.width, 0.35f, prop.depth, prop.colorRgb, -0.5f)
                    addOrientedBox(acc, base + Vec3(0f, 4.02f, 0f), right, forward, prop.width * 0.94f, 0.12f, prop.depth * 0.92f, prop.accentRgb, 0.4f)
                }
                6 -> {
                    // Covered street market stall with wooden poles, counter, colorful striped awning & warm hanging lantern
                    val wood = floatArrayOf(0.32f, 0.20f, 0.11f)
                    val white = floatArrayOf(0.95f, 0.92f, 0.85f)
                    val hw = prop.width * 0.44f
                    val hd = prop.depth * 0.44f
                    // Base display counter
                    addOrientedBox(acc, base + Vec3(0f, 0.95f, 0f), right, forward, prop.width * 0.92f, 1.9f, prop.depth * 0.65f, prop.colorRgb, 0f)
                    // 4 corner posts
                    for (sx in listOf(-hw, hw)) {
                        for (sz in listOf(-hd, hd)) {
                            addOrientedBox(acc, base + right * sx + forward * sz + Vec3(0f, 2.2f, 0f), right, forward, 0.24f, 4.4f, 0.24f, wood, 0f)
                        }
                    }
                    // Colorful striped awning roof
                    addOrientedBox(acc, base + Vec3(0f, 4.35f, 0f), right, forward, prop.width * 1.15f, 0.32f, prop.depth * 1.12f, prop.accentRgb, 0.15f)
                    addOrientedBox(acc, base + Vec3(0f, 4.54f, 0f), right, forward, prop.width * 0.42f, 0.16f, prop.depth * 1.14f, white, 0.1f)
                    // Warm hanging market lantern glow
                    addOrientedBox(acc, base + Vec3(0f, 3.65f, 0f), right, forward, 0.55f, 0.55f, 0.55f, floatArrayOf(1.0f, 0.82f, 0.34f), 1.0f)
                }
                7 -> {
                    // Lit urban house / corner shop with warm glowing storefront + upstairs windows + pitched roof
                    val warmWin = floatArrayOf(1.0f, 0.84f, 0.48f)
                    val roofCol = floatArrayOf(0.18f, 0.14f, 0.16f)
                    // Main body
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.5f, 0f), right, forward, prop.width, prop.height, prop.depth, prop.colorRgb, 0f)
                    // Warm glowing ground-floor shopfront band
                    addOrientedBox(acc, base + Vec3(0f, 2.1f, 0f), right, forward, prop.width + 0.18f, 2.0f, prop.depth + 0.18f, prop.accentRgb, 0.85f)
                    // Upstairs illuminated residential windows
                    if (prop.height > 6.5f) {
                        addOrientedBox(acc, base + Vec3(0f, prop.height * 0.68f, 0f), right, forward, prop.width + 0.16f, 1.3f, prop.depth * 0.34f, warmWin, 0.9f)
                        addOrientedBox(acc, base + forward * (prop.depth * 0.25f) + Vec3(0f, prop.height * 0.68f, 0f), right, forward, prop.width + 0.16f, 1.3f, prop.depth * 0.22f, warmWin, 0.8f)
                    }
                    // Stepped pitched roof cap
                    addOrientedBox(acc, base + Vec3(0f, prop.height + 0.65f, 0f), right, forward, prop.width * 1.08f, 1.1f, prop.depth * 1.08f, roofCol, 0f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height + 1.55f, 0f), right, forward, prop.width * 0.72f, 0.9f, prop.depth * 0.72f, roofCol, 0f)
                }
                else -> {
                    // Docklands container stack + crane strip
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.5f, 0f), right, forward, prop.width, prop.height, prop.depth, prop.colorRgb, 0f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height + 0.3f, 0f), right, forward, prop.width * 1.05f, 0.4f, prop.depth * 1.05f, prop.accentRgb, 1f)
                }
            }
        }
        return acc.build()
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

    /**
     * Real multi-part sculpted 3D car generator for all 10 distinct BodyStyles:
     * - 12-sided cylindrical rubber tires + recessed deep-dish alloy spoke rims + glowing brake calipers
     * - Sculpted low splitter, flared fenders, sloped hood + vents, angled glass cabin + windshield
     * - Side mirrors, rear diffuser, dual/quad exhaust pipes, LED headlights & full plasma taillight bar
     * - Body-specific wings, bullbar/roof rack (SUV), F1 open wheels & halo (FORMULA_OPEN), rally lightbar & roof scoop!
     */
    fun buildCarMesh(
        style: BodyStyle,
        paintHex: String,
        rimHex: String,
        underglowHex: String,
        liveryIndex: Int
    ): GlMesh {
        val acc = MeshAccumulator()
        val p = hexToRgb(paintHex, floatArrayOf(0f, 0.9f, 1f))
        val rim = hexToRgb(rimHex, floatArrayOf(0.92f, 0.95f, 1f))
        val glow = hexToRgb(underglowHex, floatArrayOf(1f, 0.12f, 0.54f))
        val dark = floatArrayOf(0.06f, 0.08f, 0.11f)
        val tire = floatArrayOf(0.04f, 0.045f, 0.055f)
        val glass = floatArrayOf(0.04f, 0.13f, 0.24f)
        val chrome = floatArrayOf(0.76f, 0.80f, 0.88f)
        val caliper = floatArrayOf(1.0f, 0.18f, 0.24f)

        val dims = when (style) {
            BodyStyle.COUPE_GT -> floatArrayOf(2.06f, 4.55f, 0.52f, 0.48f, 0.44f, 0.37f)
            BodyStyle.HYPER_WEDGE -> floatArrayOf(2.18f, 4.75f, 0.42f, 0.40f, 0.38f, 0.36f)
            BodyStyle.MUSCLE_BEAST -> floatArrayOf(2.18f, 4.68f, 0.60f, 0.48f, 0.28f, 0.40f)
            BodyStyle.PROTO_X -> floatArrayOf(2.24f, 4.88f, 0.38f, 0.36f, 0.56f, 0.37f)
            BodyStyle.CYBER_GT -> floatArrayOf(2.16f, 4.70f, 0.46f, 0.43f, 0.48f, 0.37f)
            BodyStyle.TRACK_MONSTER -> floatArrayOf(2.26f, 4.92f, 0.44f, 0.40f, 0.64f, 0.38f)
            BodyStyle.DRIFT_COUPE -> floatArrayOf(2.02f, 4.50f, 0.48f, 0.45f, 0.56f, 0.36f)
            BodyStyle.RALLY_HATCH -> floatArrayOf(2.00f, 4.22f, 0.60f, 0.54f, 0.34f, 0.39f)
            BodyStyle.ARMORED_SUV -> floatArrayOf(2.28f, 4.82f, 0.84f, 0.62f, 0.12f, 0.47f)
            BodyStyle.FORMULA_OPEN -> floatArrayOf(2.20f, 5.05f, 0.32f, 0.26f, 0.58f, 0.38f)
        }
        val width = dims[0]
        val length = dims[1]
        val bodyH = dims[2]
        val cabinH = dims[3]
        val wingH = dims[4]
        val wheelR = dims[5]

        // Underglow pool
        acc.quad(
            Vec3(-width * 0.62f, 0.05f, -length * 0.54f),
            Vec3(width * 0.62f, 0.05f, -length * 0.54f),
            Vec3(width * 0.62f, 0.05f, length * 0.54f),
            Vec3(-width * 0.62f, 0.05f, length * 0.54f),
            glow[0], glow[1], glow[2], 0.48f, emissive = 1f, customNormal = Vec3(0f, 1f, 0f)
        )

        val isF1 = style == BodyStyle.FORMULA_OPEN
        val isSuv = style == BodyStyle.ARMORED_SUV
        val chassisW = if (isF1) width * 0.48f else width * 0.96f
        val bodyBaseY = wheelR * 0.88f

        // Carbon floorpan + aggressive front splitter & side skirts
        acc.box(0f, bodyBaseY - 0.06f, 0f, if (isF1) width * 0.88f else width * 1.04f, 0.12f, length * 1.02f, dark[0], dark[1], dark[2], 1f, emissive = -0.35f)

        // Sculpted main body shell
        acc.taperedBox(
            0f, bodyBaseY, -0.05f,
            chassisW, chassisW * 0.91f, bodyH,
            length * 0.98f, length * 0.86f, -0.08f,
            p[0], p[1], p[2], 1f, emissive = -0.8f
        )

        // Sculpted sloped front nose/hood bumper section (+Z)
        acc.taperedBox(
            0f, bodyBaseY, length * 0.30f,
            chassisW * 0.96f, chassisW * 0.82f, bodyH * 0.78f,
            length * 0.40f, length * 0.28f, -0.06f,
            p[0], p[1], p[2], 1f, emissive = -0.8f
        )
        // Hood air intake scoop / vent
        if (isF1) {
            // F1 front wing
            acc.box(0f, bodyBaseY + 0.02f, length * 0.48f, width * 1.04f, 0.07f, 0.50f, p[0], p[1], p[2], 1f, -0.7f)
            acc.box(-width * 0.52f, bodyBaseY + 0.10f, length * 0.48f, 0.05f, 0.22f, 0.52f, glow[0], glow[1], glow[2], 1f, 1f)
            acc.box(width * 0.52f, bodyBaseY + 0.10f, length * 0.48f, 0.05f, 0.22f, 0.52f, glow[0], glow[1], glow[2], 1f, 1f)
        } else {
            acc.box(0f, bodyBaseY + bodyH * 0.90f, length * 0.22f, chassisW * 0.32f, 0.09f, length * 0.18f, dark[0], dark[1], dark[2], 1f, -0.3f)
        }

        // Rear diffuser fins
        for (fx in listOf(-0.34f, -0.17f, 0f, 0.17f, 0.34f)) {
            acc.box(fx * chassisW, bodyBaseY + 0.08f, -length * 0.49f, 0.04f, 0.18f, 0.22f, dark[0], dark[1], dark[2], 1f)
        }

        // Livery racing stripes across hood & roof
        when (liveryIndex) {
            1 -> acc.box(0f, bodyBaseY + bodyH + 0.01f, 0.06f, 0.36f, 0.025f, length * 0.86f, 0.98f, 0.98f, 1f, 1f, 0.25f)
            2 -> {
                acc.box(-0.26f, bodyBaseY + bodyH + 0.01f, 0.06f, 0.15f, 0.025f, length * 0.86f, glow[0], glow[1], glow[2], 1f, 0.65f)
                acc.box(0.26f, bodyBaseY + bodyH + 0.01f, 0.06f, 0.15f, 0.025f, length * 0.86f, glow[0], glow[1], glow[2], 1f, 0.65f)
            }
            3 -> {
                acc.box(0f, bodyBaseY + bodyH + 0.01f, 0.12f, 0.54f, 0.025f, length * 0.72f, dark[0], dark[1], dark[2], 1f, -0.4f)
                acc.box(-0.32f, bodyBaseY + bodyH + 0.015f, 0.12f, 0.08f, 0.025f, length * 0.76f, glow[0], glow[1], glow[2], 1f, 0.85f)
                acc.box(0.32f, bodyBaseY + bodyH + 0.015f, 0.12f, 0.08f, 0.025f, length * 0.76f, glow[0], glow[1], glow[2], 1f, 0.85f)
            }
        }

        // Sleek cockpit canopy + windshield glass + pillars
        val cabZ = if (isSuv) -0.28f else if (style == BodyStyle.RALLY_HATCH) -0.32f else -0.20f
        val cabLen = if (isSuv) length * 0.68f else if (style == BodyStyle.RALLY_HATCH) length * 0.62f else if (isF1) length * 0.28f else length * 0.50f
        val cabTopLen = if (isSuv) length * 0.54f else if (style == BodyStyle.RALLY_HATCH) length * 0.44f else if (isF1) length * 0.14f else length * 0.26f
        val cabW = if (isF1) chassisW * 0.62f else chassisW * 0.82f

        // Outer glass shell
        acc.taperedBox(
            0f, bodyBaseY + bodyH - 0.02f, cabZ,
            cabW, cabW * 0.76f, cabinH,
            cabLen, cabTopLen, if (isSuv) -0.10f else -0.16f,
            glass[0], glass[1], glass[2], 1f, emissive = -0.92f
        )
        // Painted roof cap over glass canopy
        if (!isF1) {
            acc.box(
                0f, bodyBaseY + bodyH + cabinH - 0.03f, cabZ - (if (isSuv) 0.10f else 0.16f),
                cabW * 0.75f, 0.06f, cabTopLen * 0.96f,
                p[0], p[1], p[2], 1f, emissive = -0.8f
            )
        } else {
            // F1 airbox / halo bar
            acc.box(0f, bodyBaseY + bodyH + 0.30f, -0.45f, 0.22f, 0.42f, 0.75f, p[0], p[1], p[2], 1f, -0.75f)
            acc.box(0f, bodyBaseY + bodyH + 0.28f, 0.15f, 0.07f, 0.07f, 0.70f, dark[0], dark[1], dark[2], 1f, 0f)
        }

        // Side mirrors (realistic car detail!)
        if (!isF1) {
            val mirY = bodyBaseY + bodyH + 0.08f
            val mirZ = cabZ + cabLen * 0.34f
            acc.box(-chassisW * 0.54f, mirY, mirZ, 0.18f, 0.09f, 0.15f, p[0], p[1], p[2], 1f, -0.7f)
            acc.box(chassisW * 0.54f, mirY, mirZ, 0.18f, 0.09f, 0.15f, p[0], p[1], p[2], 1f, -0.7f)
        }

        // Flared wheel arches + 12-sided REAL CYLINDRICAL TIRES + alloy rims + glowing brake calipers!
        val wheelZ = length * 0.32f
        val wheelX = if (isF1) width * 0.46f else width * 0.47f
        for (sz in listOf(-wheelZ, wheelZ)) {
            val isRear = sz < 0f
            val wR = if (isF1 && isRear) wheelR * 1.08f else wheelR
            val wW = if (isF1 && isRear) 0.48f else 0.34f
            for (sx in listOf(-wheelX, wheelX)) {
                // Rubber tire (12 sides!)
                acc.cylinderX(sx, wR, sz, wR, wW, 12, tire[0], tire[1], tire[2], 1f, 0f)
                // Metallic alloy rim dish
                val outerX = sx + (if (sx < 0f) -wW * 0.5f - 0.01f else wW * 0.5f + 0.01f)
                acc.cylinderX(outerX, wR, sz, wR * 0.64f, 0.04f, 10, rim[0], rim[1], rim[2], 1f, 0.25f)
                // Center hub nut
                acc.cylinderX(outerX + (if (sx < 0f) -0.02f else 0.02f), wR, sz, wR * 0.20f, 0.04f, 8, dark[0], dark[1], dark[2], 1f, 0f)
                // Glowing spoke cross accent
                acc.box(outerX + (if (sx < 0f) -0.015f else 0.015f), wR, sz, 0.03f, wR * 1.15f, 0.08f, rim[0], rim[1], rim[2], 1f, 0.5f)
                acc.box(outerX + (if (sx < 0f) -0.015f else 0.015f), wR, sz, 0.03f, 0.08f, wR * 1.15f, rim[0], rim[1], rim[2], 1f, 0.5f)
                // Red brake caliper visible inside rim
                acc.box(outerX + (if (sx < 0f) 0.02f else -0.02f), wR, sz - wR * 0.32f, 0.06f, 0.16f, 0.14f, caliper[0], caliper[1], caliper[2], 1f, 0.6f)
                // Flared fender arch above tire (skip for open-wheel F1)
                if (!isF1) {
                    acc.box(sx * 0.96f, bodyBaseY + bodyH * 0.52f, sz, 0.28f, 0.14f, wR * 2.15f, p[0], p[1], p[2], 1f, -0.78f)
                }
            }
        }

        // Body-specific iconic details
        when (style) {
            BodyStyle.ARMORED_SUV -> {
                // Heavy front bullbar + roof rack + LED lightbar
                acc.box(0f, bodyBaseY + 0.18f, length * 0.52f, width * 0.78f, 0.38f, 0.16f, chrome[0], chrome[1], chrome[2], 1f, -0.3f)
                acc.box(0f, bodyBaseY + bodyH + cabinH + 0.04f, cabZ - 0.1f, width * 0.62f, 0.08f, length * 0.42f, dark[0], dark[1], dark[2], 1f, 0f)
                acc.box(0f, bodyBaseY + bodyH + cabinH + 0.10f, cabZ + cabLen * 0.24f, width * 0.54f, 0.10f, 0.12f, 1f, 0.96f, 0.7f, 1f, 1f)
            }
            BodyStyle.RALLY_HATCH -> {
                // Roof intake scoop + quad rally fog lamps on bumper
                acc.box(0f, bodyBaseY + bodyH + cabinH + 0.06f, cabZ + 0.10f, 0.40f, 0.12f, 0.42f, p[0], p[1], p[2], 1f, -0.7f)
                for (lx in listOf(-0.42f, -0.15f, 0.15f, 0.42f)) {
                    acc.cylinderZ(lx, bodyBaseY + 0.30f, length * 0.51f, 0.11f, 0.11f, 0.08f, 8, 1f, 0.96f, 0.78f, 1f, 1f)
                }
            }
            BodyStyle.MUSCLE_BEAST -> {
                // Exposed supercharger blower popping through the hood
                acc.box(0f, bodyBaseY + bodyH + 0.10f, length * 0.20f, 0.50f, 0.24f, 0.58f, chrome[0], chrome[1], chrome[2], 1f, -0.4f)
                acc.box(0f, bodyBaseY + bodyH + 0.22f, length * 0.28f, 0.44f, 0.12f, 0.12f, 1f, 0.15f, 0.2f, 1f, 0.8f)
            }
            else -> Unit
        }

        // GT / F1 Rear Wing Spoiler
        if (!isSuv) {
            val wingY = bodyBaseY + bodyH + wingH
            val wingZ = -length * 0.44f
            val wingW = if (isF1) width * 0.82f else width * 1.04f
            acc.box(-wingW * 0.28f, bodyBaseY + bodyH + wingH * 0.45f, wingZ, 0.08f, wingH, 0.28f, dark[0], dark[1], dark[2], 1f)
            acc.box(wingW * 0.28f, bodyBaseY + bodyH + wingH * 0.45f, wingZ, 0.08f, wingH, 0.28f, dark[0], dark[1], dark[2], 1f)
            acc.box(0f, wingY, wingZ, wingW, 0.08f, 0.46f, p[0], p[1], p[2], 1f, -0.7f)
            // Endplates with glow
            acc.box(-wingW * 0.50f, wingY, wingZ, 0.06f, 0.28f, 0.50f, glow[0], glow[1], glow[2], 1f, 1f)
            acc.box(wingW * 0.50f, wingY, wingZ, 0.06f, 0.28f, 0.50f, glow[0], glow[1], glow[2], 1f, 1f)
        }

        // Glowing LED headlights (+Z front)
        acc.box(-chassisW * 0.34f, bodyBaseY + bodyH * 0.55f, length * 0.495f, 0.40f, 0.11f, 0.07f, 0.82f, 0.98f, 1.0f, 1f, 1f)
        acc.box(chassisW * 0.34f, bodyBaseY + bodyH * 0.55f, length * 0.495f, 0.40f, 0.11f, 0.07f, 0.82f, 0.98f, 1.0f, 1f, 1f)

        // Full-width plasma taillight bar (-Z rear)
        acc.box(0f, bodyBaseY + bodyH * 0.68f, -length * 0.495f, chassisW * 0.88f, 0.11f, 0.08f, 1.0f, 0.12f, 0.20f, 1f, 1f)

        // Metallic dual / quad exhaust pipes
        for (ex in listOf(-chassisW * 0.26f, -chassisW * 0.16f, chassisW * 0.16f, chassisW * 0.26f)) {
            acc.cylinderZ(ex, bodyBaseY + 0.12f, -length * 0.51f, 0.06f, 0.065f, 0.18f, 8, chrome[0], chrome[1], chrome[2], 1f, -0.3f)
        }

        return acc.build()
    }

    /**
     * 8 DISTINCT, RECOGNIZABLE 3D POWER-UP EMBLEM MESHES!
     * No more boring identical diamonds!
     */
    fun buildPowerUpMesh(type: PowerUpType): GlMesh {
        val acc = MeshAccumulator()
        val rgb = longToRgb(type.hexColor)
        val r = rgb[0]; val g = rgb[1]; val b = rgb[2]

        when (type) {
            PowerUpType.NITRO -> {
                // Sleek 3D rocket flame / twin jet booster chevron pointing UP
                acc.cylinderY(0f, -0.45f, 0f, 0.42f, 0.58f, 0.95f, 10, 0.18f, 0.26f, 0.36f, 1f, -0.4f)
                acc.cylinderY(0f, 0.50f, 0f, 0.58f, 0.04f, 0.72f, 10, r, g, b, 1f, 1f)
                // Bright flame plume below
                acc.cylinderY(0f, -1.25f, 0f, 0.04f, 0.38f, 0.85f, 8, 1f, 0.85f, 0.2f, 1f, 1f)
                // Side fins
                acc.box(-0.56f, -0.15f, 0f, 0.32f, 0.52f, 0.12f, r, g, b, 1f, 1f)
                acc.box(0.56f, -0.15f, 0f, 0.32f, 0.52f, 0.12f, r, g, b, 1f, 1f)
            }
            PowerUpType.SHUNT -> {
                // Aggressive 3D homing missile with red warhead & 4 fins
                acc.cylinderZ(0f, 0f, -0.1f, 0.32f, 0.32f, 1.55f, 10, 0.92f, 0.94f, 0.98f, 1f, 0.3f)
                acc.cylinderZ(0f, 0f, 0.98f, 0.32f, 0.02f, 0.70f, 10, r, g, b, 1f, 1f)
                acc.box(0f, 0f, -0.78f, 1.25f, 0.08f, 0.42f, r, g, b, 1f, 1f)
                acc.box(0f, 0f, -0.78f, 0.08f, 1.25f, 0.42f, r, g, b, 1f, 1f)
            }
            PowerUpType.BOLT -> {
                // Classic jagged 3D lightning bolt!
                acc.quad(Vec3(-0.35f, 1.20f, 0.12f), Vec3(0.45f, 1.20f, 0.12f), Vec3(0.05f, 0.12f, 0.12f), Vec3(-0.58f, 0.12f, 0.12f), r, g, b, 1f, 1f)
                acc.quad(Vec3(-0.35f, 1.20f, -0.12f), Vec3(-0.58f, 0.12f, -0.12f), Vec3(0.05f, 0.12f, -0.12f), Vec3(0.45f, 1.20f, -0.12f), r, g, b, 1f, 1f)
                acc.box(-0.08f, 0.65f, 0f, 0.62f, 1.05f, 0.24f, r, g, b, 1f, 1f)
                acc.quad(Vec3(-0.05f, 0.28f, 0.12f), Vec3(0.62f, 0.28f, 0.12f), Vec3(-0.28f, -1.25f, 0.12f), Vec3(-0.42f, -1.25f, 0.12f), 1f, 0.95f, 1f, 1f, 1f)
                acc.box(0.08f, -0.25f, 0f, 0.42f, 1.05f, 0.24f, 1f, 0.95f, 1f, 1f, 1f)
            }
            PowerUpType.BARGE -> {
                // Explosive plasma core surrounded by 2 perpendicular shock rings
                acc.sphere(0f, 0f, 0f, 0.56f, 10, 6, 1f, 0.72f, 0.12f, 1f, 1f)
                for (i in 0 until 8) {
                    val ang = (i.toFloat() / 8f) * 2f * PI.toFloat()
                    acc.box(cos(ang) * 0.95f, 0f, sin(ang) * 0.95f, 0.34f, 0.18f, 0.34f, r, g, b, 1f, 1f)
                    acc.box(cos(ang) * 0.78f, sin(ang) * 0.78f, 0f, 0.24f, 0.24f, 0.24f, 1f, 0.92f, 0.45f, 1f, 1f)
                }
            }
            PowerUpType.MINE -> {
                // Spiked naval mine sphere!
                acc.sphere(0f, 0f, 0f, 0.62f, 10, 6, 0.18f, 0.10f, 0.12f, 1f, 0.1f)
                val dirs = listOf(
                    Vec3(1f, 0f, 0f), Vec3(-1f, 0f, 0f),
                    Vec3(0f, 1f, 0f), Vec3(0f, -1f, 0f),
                    Vec3(0f, 0f, 1f), Vec3(0f, 0f, -1f),
                    Vec3(0.7f, 0.7f, 0f), Vec3(-0.7f, 0.7f, 0f),
                    Vec3(0f, 0.7f, 0.7f), Vec3(0f, 0.7f, -0.7f)
                )
                for (d in dirs) {
                    acc.box(d.x * 0.76f, d.y * 0.76f, d.z * 0.76f, 0.26f, 0.26f, 0.26f, r, g, b, 1f, 1f)
                }
            }
            PowerUpType.SHIELD -> {
                // Thick iconic 3D heraldic shield crest
                acc.box(0f, 0.35f, 0f, 1.30f, 0.95f, 0.28f, r, g, b, 0.95f, 0.95f)
                acc.taperedBox(0f, -0.95f, 0f, 0.24f, 1.30f, 0.90f, 0.24f, 0.28f, 0f, r, g, b, 0.95f, 0.95f)
                acc.box(0f, 0.12f, 0.16f, 0.80f, 0.80f, 0.10f, 1f, 1f, 1f, 1f, 1f)
            }
            PowerUpType.REPAIR -> {
                // Bold 3D glowing emerald medical cross
                acc.box(0f, 0f, 0f, 0.56f, 1.75f, 0.42f, r, g, b, 1f, 1f)
                acc.box(0f, 0f, 0f, 1.75f, 0.56f, 0.42f, r, g, b, 1f, 1f)
                acc.box(0f, 0f, 0.23f, 0.34f, 1.35f, 0.08f, 0.85f, 1f, 0.92f, 1f, 1f)
                acc.box(0f, 0f, 0.23f, 1.35f, 0.34f, 0.08f, 0.85f, 1f, 0.92f, 1f, 1f)
            }
            PowerUpType.SHOCK -> {
                // Electric Tesla EMP storm core + orbiting zap nodes
                acc.sphere(0f, 0f, 0f, 0.46f, 10, 6, 1f, 0.98f, 0.45f, 1f, 1f)
                for (i in 0 until 6) {
                    val a = (i.toFloat() / 6f) * 2f * PI.toFloat()
                    acc.box(cos(a) * 0.96f, sin(a * 2f) * 0.32f, sin(a) * 0.96f, 0.28f, 0.58f, 0.28f, r, g, b, 1f, 1f)
                }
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

    /** 3D missile projectile mesh */
    fun buildMissileMesh(): GlMesh {
        val acc = MeshAccumulator()
        acc.cylinderZ(0f, 0f, 0f, 0.26f, 0.26f, 1.85f, 10, 0.92f, 0.95f, 1f, 1f, 0.4f)
        acc.cylinderZ(0f, 0f, 1.25f, 0.26f, 0.02f, 0.72f, 10, 1f, 0.12f, 0.54f, 1f, 1f)
        acc.box(0f, 0f, -0.78f, 1.15f, 0.07f, 0.42f, 1f, 0.12f, 0.54f, 1f, 1f)
        acc.box(0f, 0f, -0.78f, 0.07f, 1.15f, 0.42f, 1f, 0.12f, 0.54f, 1f, 1f)
        // Bright rocket exhaust tail
        acc.cylinderZ(0f, 0f, -1.25f, 0.04f, 0.22f, 0.75f, 8, 1f, 0.78f, 0.12f, 1f, 1f)
        return acc.build()
    }

    /** 3D spiked mine mesh for dropped mines on the road */
    fun buildSpikedMineMesh(): GlMesh {
        val acc = MeshAccumulator()
        acc.sphere(0f, 0.45f, 0f, 0.62f, 10, 6, 0.14f, 0.10f, 0.12f, 1f, 0.1f)
        for (i in 0 until 8) {
            val a = (i.toFloat() / 8f) * 2f * PI.toFloat()
            acc.box(cos(a) * 0.72f, 0.48f, sin(a) * 0.72f, 0.24f, 0.24f, 0.24f, 1f, 0.18f, 0.30f, 1f, 1f)
        }
        acc.box(0f, 1.12f, 0f, 0.26f, 0.26f, 0.26f, 1f, 0.95f, 0.2f, 1f, 1f)
        return acc.build()
    }

    fun buildDiamondMesh(): GlMesh = buildPowerUpMesh(PowerUpType.BOLT)

    fun buildUnitCubeMesh(): GlMesh {
        val acc = MeshAccumulator()
        acc.box(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, emissive = 1f)
        return acc.build()
    }

    fun buildShieldDomeMesh(): GlMesh {
        val acc = MeshAccumulator()
        val segs = 12
        val rings = 6
        val rad = 3.05f
        for (y in 0 until rings) {
            val phi0 = (y.toFloat() / rings) * (PI.toFloat() * 0.55f)
            val phi1 = ((y + 1).toFloat() / rings) * (PI.toFloat() * 0.55f)
            for (x in 0 until segs) {
                val th0 = (x.toFloat() / segs) * 2f * PI.toFloat()
                val th1 = ((x + 1).toFloat() / segs) * 2f * PI.toFloat()
                val p0 = Vec3(cos(th0) * cos(phi0) * rad, sin(phi0) * rad * 0.72f, sin(th0) * cos(phi0) * rad * 1.15f)
                val p1 = Vec3(cos(th1) * cos(phi0) * rad, sin(phi0) * rad * 0.72f, sin(th1) * cos(phi0) * rad * 1.15f)
                val p2 = Vec3(cos(th1) * cos(phi1) * rad, sin(phi1) * rad * 0.72f, sin(th1) * cos(phi1) * rad * 1.15f)
                val p3 = Vec3(cos(th0) * cos(phi1) * rad, sin(phi1) * rad * 0.72f, sin(th0) * cos(phi1) * rad * 1.15f)
                acc.quad(p0, p1, p2, p3, 0.45f, 0.92f, 1.0f, 0.24f, emissive = 1f)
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

    private fun longToRgb(hex: Long): FloatArray = floatArrayOf(
        ((hex shr 16) and 0xFF) / 255f,
        ((hex shr 8) and 0xFF) / 255f,
        (hex and 0xFF) / 255f
    )
}
