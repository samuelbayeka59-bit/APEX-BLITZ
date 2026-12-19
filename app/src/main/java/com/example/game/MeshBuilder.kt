package com.example.game

import android.graphics.Color
import com.example.data.BodyStyle
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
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
    private var data = FloatArray(1024 * GlMesh.FLOATS_PER_VERTEX)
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

        quad(v0, v1, v2, v3, r, g, b, a, emissive, Vec3(0f, 0f, 1f))   // front
        quad(v5, v4, v7, v6, r, g, b, a, emissive, Vec3(0f, 0f, -1f))  // back
        quad(v3, v2, v6, v7, r, g, b, a, emissive, Vec3(0f, 1f, 0f))   // top
        quad(v4, v5, v1, v0, r, g, b, a, emissive, Vec3(0f, -1f, 0f))  // bottom
        quad(v1, v5, v6, v2, r, g, b, a, emissive, Vec3(1f, 0f, 0f))   // right
        quad(v4, v0, v3, v7, r, g, b, a, emissive, Vec3(-1f, 0f, 0f))  // left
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
        val asphaltDark = floatArrayOf(0.09f, 0.11f, 0.16f)
        val asphaltWet = floatArrayOf(0.13f, 0.16f, 0.23f)

        for (i in 0 until count) {
            val a = pts[i]
            val b = pts[(i + 1) % count]
            val col = if (i % 2 == 0) asphaltDark else asphaltWet

            // Road surface deck
            val aL = a.pos - a.right * hw
            val aR = a.pos + a.right * hw
            val bL = b.pos - b.right * hw
            val bR = b.pos + b.right * hw
            acc.quad(aL, aR, bR, bL, col[0], col[1], col[2], 1f, emissive = -0.2f, customNormal = a.up)

            // Center dashed lane markings
            if (i % 2 == 0) {
                val mw = 0.22f
                val off = 0.03f
                acc.quad(
                    a.pos - a.right * mw + a.up * off,
                    a.pos + a.right * mw + a.up * off,
                    b.pos + b.right * mw + b.up * off,
                    b.pos - b.right * mw + b.up * off,
                    0.75f, 0.85f, 0.98f, 1f, emissive = 0.2f, customNormal = a.up
                )
            }

            // Secondary subtle lane stripes
            if (i % 3 == 0) {
                for (laneX in listOf(-hw * 0.42f, hw * 0.42f)) {
                    val mw = 0.10f
                    acc.quad(
                        a.pos + a.right * (laneX - mw) + a.up * 0.025f,
                        a.pos + a.right * (laneX + mw) + a.up * 0.025f,
                        b.pos + b.right * (laneX + mw) + b.up * 0.025f,
                        b.pos + b.right * (laneX - mw) + b.up * 0.025f,
                        0.42f, 0.56f, 0.72f, 1f, emissive = 0.05f, customNormal = a.up
                    )
                }
            }

            // Start / Finish checkered line at index 0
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

            // Glowing neon left rail (cyan) & right rail (magenta / amber)
            val railH = 1.05f
            val curbW = 0.7f
            val isCorner = kotlin.math.abs(a.curvature) > 0.25f
            val leftCol = if (isCorner && a.curvature < 0f) floatArrayOf(1f, 0.65f, 0f) else floatArrayOf(0f, 0.90f, 1f)
            val rightCol = if (isCorner && a.curvature > 0f) floatArrayOf(1f, 0.65f, 0f) else floatArrayOf(1f, 0.12f, 0.54f)

            // Left outer barrier + emissive top ribbon
            acc.quad(
                aL, aL + a.up * railH, bL + b.up * railH, bL,
                0.10f, 0.13f, 0.22f, 1f, emissive = 0f, customNormal = a.right
            )
            acc.quad(
                aL + a.right * 0.08f + a.up * (railH - 0.26f),
                aL + a.right * 0.08f + a.up * (railH + 0.06f),
                bL + b.right * 0.08f + b.up * (railH + 0.06f),
                bL + b.right * 0.08f + b.up * (railH - 0.26f),
                leftCol[0], leftCol[1], leftCol[2], 1f, emissive = 1f, customNormal = a.right
            )
            // Left wet curb strip
            acc.quad(
                aL, aL + a.right * curbW + a.up * 0.02f, bL + b.right * curbW + b.up * 0.02f, bL,
                leftCol[0] * 0.45f, leftCol[1] * 0.45f, leftCol[2] * 0.45f, 1f, emissive = 0.6f, customNormal = a.up
            )

            // Right outer barrier + emissive top ribbon
            acc.quad(
                aR, bR, bR + b.up * railH, aR + a.up * railH,
                0.10f, 0.13f, 0.22f, 1f, emissive = 0f, customNormal = a.right * -1f
            )
            acc.quad(
                aR - a.right * 0.08f + a.up * (railH - 0.26f),
                bR - b.right * 0.08f + b.up * (railH - 0.26f),
                bR - b.right * 0.08f + b.up * (railH + 0.06f),
                aR - a.right * 0.08f + a.up * (railH + 0.06f),
                rightCol[0], rightCol[1], rightCol[2], 1f, emissive = 1f, customNormal = a.right * -1f
            )
            // Right wet curb strip
            acc.quad(
                aR - a.right * curbW + a.up * 0.02f, aR, bR, bR - b.right * curbW + b.up * 0.02f,
                rightCol[0] * 0.45f, rightCol[1] * 0.45f, rightCol[2] * 0.45f, 1f, emissive = 0.6f, customNormal = a.up
            )

            // Shoulder ground apron so track floats solidly above the city/canyon
            val apronW = 18f
            acc.quad(
                aL - a.right * apronW - a.up * 0.5f, aL - a.up * 0.5f,
                bL - b.up * 0.5f, bL - b.right * apronW - b.up * 0.5f,
                0.04f, 0.06f, 0.10f, 1f, customNormal = a.up
            )
            acc.quad(
                aR - a.up * 0.5f, aR + a.right * apronW - a.up * 0.5f,
                bR + b.right * apronW - b.up * 0.5f, bR - b.up * 0.5f,
                0.04f, 0.06f, 0.10f, 1f, customNormal = a.up
            )
        }

        // Boost pads inlaid directly on road surface
        for (pad in track.boostPads) {
            val s0 = track.sampleAtDistance(pad.s)
            val s1 = track.sampleAtDistance(pad.s + 11f)
            val cx0 = s0.pos + s0.right * (pad.lane * hw) + s0.up * 0.07f
            val cx1 = s1.pos + s1.right * (pad.lane * hw) + s1.up * 0.07f
            val pw = 2.0f
            acc.quad(
                cx0 - s0.right * pw, cx0 + s0.right * pw,
                cx1 + s1.right * pw, cx1 - s1.right * pw,
                0.0f, 0.95f, 1.0f, 1f, emissive = 1f, customNormal = s0.up
            )
            val inner = 1.1f
            acc.quad(
                cx0 - s0.right * inner + s0.up * 0.01f, cx0 + s0.right * inner + s0.up * 0.01f,
                cx1 + s1.right * inner + s1.up * 0.01f, cx1 - s1.right * inner + s1.up * 0.01f,
                0.75f, 1.0f, 1.0f, 1f, emissive = 1f, customNormal = s0.up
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
                    // Neon gantry arch over the road
                    val half = prop.width * 0.5f
                    val h = prop.height
                    val pL = base - right * half
                    val pR = base + right * half
                    // Left pillar
                    addOrientedBox(acc, pL + Vec3(0f, h * 0.5f, 0f), right, forward, 1.1f, h, 1.1f, prop.colorRgb, 0f)
                    // Right pillar
                    addOrientedBox(acc, pR + Vec3(0f, h * 0.5f, 0f), right, forward, 1.1f, h, 1.1f, prop.colorRgb, 0f)
                    // Overhead beam
                    addOrientedBox(acc, base + Vec3(0f, h, 0f), right, forward, prop.width + 1.4f, 1.2f, 1.4f, prop.colorRgb, 0f)
                    // Emissive light bar
                    addOrientedBox(acc, base + Vec3(0f, h - 0.5f, 0f), right, forward, prop.width, 0.45f, 1.55f, prop.accentRgb, 1f)
                }
                0 -> {
                    // Skyscraper with glowing horizontal neon trim windows
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.5f, 0f), right, forward, prop.width, prop.height, prop.depth, prop.colorRgb, 0f)
                    val floors = (prop.height / 7f).toInt().coerceIn(2, 6)
                    for (f in 1..floors) {
                        val fy = f * (prop.height / (floors + 1f))
                        addOrientedBox(
                            acc, base + Vec3(0f, fy, 0f), right, forward,
                            prop.width + 0.16f, 0.55f, prop.depth + 0.16f,
                            prop.accentRgb, 0.9f
                        )
                    }
                }
                1 -> {
                    // Stepped canyon / alpine mesa cliff
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.35f, 0f), right, forward, prop.width, prop.height * 0.7f, prop.depth, prop.colorRgb, 0f)
                    addOrientedBox(acc, base + Vec3(0f, prop.height * 0.8f, 0f), right, forward, prop.width * 0.65f, prop.height * 0.4f, prop.depth * 0.65f, prop.colorRgb, 0f)
                    addOrientedBox(acc, base + Vec3(0f, 3.2f, 0f), right, forward, prop.width * 0.2f, 0.7f, prop.depth + 0.25f, prop.accentRgb, 1f)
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
        val dark = floatArrayOf(0.06f, 0.08f, 0.12f)
        val glass = floatArrayOf(0.04f, 0.12f, 0.22f)

        val (width, length, bodyH, cabinH, wingH) = when (style) {
            BodyStyle.COUPE_GT -> floatArrayOf(2.05f, 4.55f, 0.58f, 0.50f, 0.48f)
            BodyStyle.HYPER_WEDGE -> floatArrayOf(2.15f, 4.70f, 0.48f, 0.44f, 0.42f)
            BodyStyle.MUSCLE_BEAST -> floatArrayOf(2.18f, 4.65f, 0.68f, 0.52f, 0.34f)
            BodyStyle.PROTO_X -> floatArrayOf(2.22f, 4.85f, 0.44f, 0.40f, 0.60f)
            BodyStyle.CYBER_GT -> floatArrayOf(2.16f, 4.68f, 0.52f, 0.46f, 0.52f)
            BodyStyle.TRACK_MONSTER -> floatArrayOf(2.26f, 4.90f, 0.48f, 0.42f, 0.66f)
        }

        // Underglow pool on ground plane
        acc.quad(
            Vec3(-width * 0.62f, 0.05f, -length * 0.54f),
            Vec3(width * 0.62f, 0.05f, -length * 0.54f),
            Vec3(width * 0.62f, 0.05f, length * 0.54f),
            Vec3(-width * 0.62f, 0.05f, length * 0.54f),
            glow[0], glow[1], glow[2], 0.52f, emissive = 1f, customNormal = Vec3(0f, 1f, 0f)
        )

        // Lower carbon splitter + side skirts
        acc.box(0f, 0.34f, 0f, width * 1.02f, 0.16f, length * 1.01f, dark[0], dark[1], dark[2], 1f, emissive = -0.6f)
        // Main metallic chassis
        acc.taperedBox(0f, 0.40f, 0f, width, width * 0.90f, bodyH, length, length * 0.90f, -0.05f, p[0], p[1], p[2], 1f, emissive = -0.8f)

        // Livery racing stripes
        when (liveryIndex) {
            1 -> acc.box(0f, 0.41f + bodyH, 0.05f, 0.38f, 0.025f, length * 0.88f, 0.98f, 0.98f, 1f, 1f, emissive = 0.25f)
            2 -> {
                acc.box(-0.28f, 0.41f + bodyH, 0.05f, 0.16f, 0.025f, length * 0.88f, glow[0], glow[1], glow[2], 1f, emissive = 0.6f)
                acc.box(0.28f, 0.41f + bodyH, 0.05f, 0.16f, 0.025f, length * 0.88f, glow[0], glow[1], glow[2], 1f, emissive = 0.6f)
            }
            3 -> {
                acc.box(0f, 0.41f + bodyH, 0.18f, 0.55f, 0.025f, length * 0.72f, dark[0], dark[1], dark[2], 1f, emissive = -0.5f)
                acc.box(-0.34f, 0.41f + bodyH, 0.18f, 0.09f, 0.03f, length * 0.76f, glow[0], glow[1], glow[2], 1f, emissive = 0.85f)
                acc.box(0.34f, 0.41f + bodyH, 0.18f, 0.09f, 0.03f, length * 0.76f, glow[0], glow[1], glow[2], 1f, emissive = 0.85f)
            }
        }

        // Sleek sculpted glass cockpit canopy
        acc.taperedBox(
            0f, 0.40f + bodyH, -0.22f,
            width * 0.78f, width * 0.58f, cabinH,
            length * 0.52f, length * 0.28f, -0.18f,
            glass[0], glass[1], glass[2], 1f, emissive = -0.9f
        )

        // Widebody wheel arches
        val wheelZ = length * 0.31f
        val wheelX = width * 0.47f
        for (sz in listOf(-wheelZ, wheelZ)) {
            for (sx in listOf(-wheelX, wheelX)) {
                acc.box(sx, 0.38f, sz, 0.36f, 0.68f, 0.74f, dark[0], dark[1], dark[2], 1f, emissive = 0f)
                // Metallic rim face on outer side
                val outerX = if (sx < 0f) sx - 0.19f else sx + 0.19f
                acc.box(outerX, 0.38f, sz, 0.04f, 0.44f, 0.44f, rim[0], rim[1], rim[2], 1f, emissive = 0.45f)
            }
        }

        // GT Rear Wing Spoiler
        val wingY = 0.40f + bodyH + wingH
        val wingZ = -length * 0.43f
        acc.box(-width * 0.30f, 0.40f + bodyH + wingH * 0.45f, wingZ, 0.09f, wingH, 0.28f, dark[0], dark[1], dark[2], 1f)
        acc.box(width * 0.30f, 0.40f + bodyH + wingH * 0.45f, wingZ, 0.09f, wingH, 0.28f, dark[0], dark[1], dark[2], 1f)
        acc.box(0f, wingY, wingZ, width * 1.04f, 0.08f, 0.46f, p[0], p[1], p[2], 1f, emissive = -0.7f)
        // Wing tip glow
        acc.box(-width * 0.52f, wingY, wingZ, 0.06f, 0.26f, 0.48f, glow[0], glow[1], glow[2], 1f, emissive = 1f)
        acc.box(width * 0.52f, wingY, wingZ, 0.06f, 0.26f, 0.48f, glow[0], glow[1], glow[2], 1f, emissive = 1f)

        // Glowing LED headlights (front +Z)
        acc.box(-width * 0.32f, 0.58f, length * 0.49f, 0.42f, 0.12f, 0.08f, 0.72f, 0.98f, 1.0f, 1f, emissive = 1f)
        acc.box(width * 0.32f, 0.58f, length * 0.49f, 0.42f, 0.12f, 0.08f, 0.72f, 0.98f, 1.0f, 1f, emissive = 1f)

        // Full-width glowing plasma tail light bar (rear -Z)
        acc.box(0f, 0.68f, -length * 0.49f, width * 0.84f, 0.13f, 0.08f, 1.0f, 0.12f, 0.24f, 1f, emissive = 1f)
        acc.box(-width * 0.28f, 0.40f, -length * 0.50f, 0.18f, 0.12f, 0.08f, 0.8f, 0.85f, 0.95f, 1f, emissive = 0.2f)
        acc.box(width * 0.28f, 0.40f, -length * 0.50f, 0.18f, 0.12f, 0.08f, 0.8f, 0.85f, 0.95f, 1f, emissive = 0.2f)

        return acc.build()
    }

    fun buildDiamondMesh(): GlMesh {
        val acc = MeshAccumulator()
        val top = Vec3(0f, 1.2f, 0f)
        val bot = Vec3(0f, -1.2f, 0f)
        val segs = 6
        val r = 0.85f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val p0 = Vec3(cos(a0) * r, 0f, sin(a0) * r)
            val p1 = Vec3(cos(a1) * r, 0f, sin(a1) * r)
            val nTop = (p0 - top).cross(p1 - top).normalized()
            acc.vertex(top.x, top.y, top.z, nTop.x, nTop.y, nTop.z, 1f, 1f, 1f, 0.92f, 1f)
            acc.vertex(p1.x, p1.y, p1.z, nTop.x, nTop.y, nTop.z, 1f, 1f, 1f, 0.92f, 1f)
            acc.vertex(p0.x, p0.y, p0.z, nTop.x, nTop.y, nTop.z, 1f, 1f, 1f, 0.92f, 1f)

            val nBot = (p1 - bot).cross(p0 - bot).normalized()
            acc.vertex(bot.x, bot.y, bot.z, nBot.x, nBot.y, nBot.z, 1f, 1f, 1f, 0.92f, 1f)
            acc.vertex(p0.x, p0.y, p0.z, nBot.x, nBot.y, nBot.z, 1f, 1f, 1f, 0.92f, 1f)
            acc.vertex(p1.x, p1.y, p1.z, nBot.x, nBot.y, nBot.z, 1f, 1f, 1f, 0.92f, 1f)
        }
        return acc.build()
    }

    fun buildUnitCubeMesh(): GlMesh {
        val acc = MeshAccumulator()
        acc.box(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, emissive = 1f)
        return acc.build()
    }

    fun buildShieldDomeMesh(): GlMesh {
        val acc = MeshAccumulator()
        val segs = 12
        val rings = 6
        val rad = 3.0f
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
        val rad = 320f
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
}
