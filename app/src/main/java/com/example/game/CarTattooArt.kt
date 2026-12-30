package com.example.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates crisp transparent racing tattoo / vinyl decal Bitmaps for cars (hood, roof & doors)
 * plus Power-Of-Two (1024x128) continuous stadium LED ribbon textures for GLES 2.0 GL_REPEAT scrolling.
 */
object CarTattooArt {

    private data class TattooPalette(val main: Int, val secondary: Int, val stroke: Int)

    private fun paletteFor(index: Int): TattooPalette = when (index % 10) {
        1 -> TattooPalette(Color.rgb(255, 58, 36), Color.rgb(255, 206, 48), Color.rgb(32, 8, 8))
        2 -> TattooPalette(Color.rgb(255, 118, 22), Color.rgb(255, 232, 86), Color.rgb(36, 12, 6))
        3 -> TattooPalette(Color.rgb(245, 248, 255), Color.rgb(235, 32, 64), Color.rgb(18, 24, 38))
        4 -> TattooPalette(Color.rgb(255, 214, 52), Color.rgb(255, 64, 88), Color.rgb(24, 14, 24))
        5 -> TattooPalette(Color.rgb(0, 235, 255), Color.rgb(168, 82, 255), Color.rgb(10, 14, 28))
        6 -> TattooPalette(Color.rgb(56, 224, 255), Color.rgb(255, 255, 255), Color.rgb(10, 28, 56))
        7 -> TattooPalette(Color.rgb(255, 168, 24), Color.rgb(255, 68, 52), Color.rgb(32, 16, 12))
        8 -> TattooPalette(Color.rgb(255, 142, 198), Color.rgb(248, 250, 255), Color.rgb(42, 16, 36))
        9 -> TattooPalette(Color.rgb(52, 255, 134), Color.rgb(14, 196, 255), Color.rgb(8, 28, 20))
        else -> TattooPalette(Color.rgb(255, 196, 48), Color.rgb(255, 255, 255), Color.rgb(20, 22, 32))
    }

    /** Creates a 256x256 transparent ARGB_8888 racing tattoo decal (motif chosen by liveryIndex 1..49). */
    fun createTattooBitmap(liveryIndex: Int, isSide: Boolean): Bitmap {
        val w = 256
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (liveryIndex <= 0) return bmp

        val pal = paletteFor(liveryIndex)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), pal.main, pal.secondary, Shader.TileMode.CLAMP)
        }
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = pal.stroke
            strokeWidth = 5f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = pal.secondary
        }
        val darkFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = pal.stroke
        }
        val motif = (liveryIndex - 1) % 15

        when (motif) {
            0, 14 -> {
                // Dragon / Wyrm sweep silhouette
                val p = Path().apply {
                    moveTo(14f, 92f)
                    cubicTo(54f, 18f, 108f, 16f, 144f, 52f)
                    cubicTo(174f, 82f, 206f, 34f, 242f, 28f)
                    lineTo(222f, 56f)
                    lineTo(246f, 70f)
                    cubicTo(196f, 98f, 152f, 106f, 118f, 72f)
                    cubicTo(86f, 44f, 56f, 76f, 26f, 108f)
                    close()
                }
                c.drawPath(p, outline)
                c.drawPath(p, fill)
                // Dragon eye & wing spikes
                c.drawCircle(214f, 48f, 5f, accent)
                c.drawPath(Path().apply {
                    moveTo(88f, 32f); lineTo(106f, 8f); lineTo(116f, 34f); close()
                    moveTo(120f, 36f); lineTo(140f, 14f); lineTo(146f, 42f); close()
                }, accent)
            }
            1 -> {
                // Aggressive tribal flames
                val p = Path().apply {
                    moveTo(10f, 98f)
                    cubicTo(48f, 22f, 92f, 10f, 134f, 30f)
                    cubicTo(104f, 36f, 100f, 54f, 152f, 46f)
                    cubicTo(188f, 40f, 214f, 24f, 248f, 22f)
                    cubicTo(210f, 58f, 188f, 72f, 148f, 70f)
                    cubicTo(176f, 82f, 196f, 92f, 226f, 96f)
                    cubicTo(154f, 114f, 78f, 112f, 10f, 98f)
                    close()
                }
                c.drawPath(p, outline)
                c.drawPath(p, fill)
            }
            2 -> {
                // Roaring shark mouth with teeth
                val jaw = Path().apply {
                    moveTo(18f, 64f)
                    cubicTo(62f, 16f, 168f, 14f, 238f, 60f)
                    cubicTo(180f, 114f, 68f, 116f, 18f, 64f)
                    close()
                }
                c.drawPath(jaw, darkFill)
                c.drawPath(jaw, outline)
                val tooth = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
                for (i in 0 until 7) {
                    val tx = 44f + i * 24f
                    c.drawPath(Path().apply { moveTo(tx, 30f); lineTo(tx + 10f, 60f); lineTo(tx + 20f, 30f); close() }, tooth)
                    c.drawPath(Path().apply { moveTo(tx + 6f, 98f); lineTo(tx + 14f, 70f); lineTo(tx + 22f, 98f); close() }, tooth)
                }
                // Fierce eye above jaw
                c.drawPath(Path().apply { moveTo(182f, 18f); lineTo(216f, 10f); lineTo(206f, 28f); close() }, accent)
            }
            3, 12, 13 -> {
                // Bold racing number badge + dynamic speed slash
                val badge = Path().apply {
                    moveTo(22f, 102f); lineTo(68f, 24f); lineTo(234f, 24f); lineTo(188f, 102f); close()
                }
                c.drawPath(badge, darkFill)
                c.drawPath(badge, outline)
                val slash = Path().apply {
                    moveTo(8f, 88f); lineTo(248f, 12f); lineTo(248f, 30f); lineTo(8f, 106f); close()
                }
                c.drawPath(slash, fill)
                val label = when (motif) {
                    3 -> if (liveryIndex > 25) "龍" else "07"
                    12 -> if (liveryIndex > 25) "77" else "01"
                    else -> if (liveryIndex > 25) "24" else "99"
                }
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = if (label == "龍") 66f else 60f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
                    textAlign = Paint.Align.CENTER
                }
                c.drawText(label, 128f, 86f, Paint(tp).apply { style = Paint.Style.STROKE; strokeWidth = 8f; color = pal.stroke })
                c.drawText(label, 128f, 86f, tp)
            }
            4 -> {
                // Cyber skull emblem + side flares
                val flare = Path().apply {
                    moveTo(8f, 68f); lineTo(92f, 34f); lineTo(86f, 94f); close()
                    moveTo(248f, 68f); lineTo(164f, 34f); lineTo(170f, 94f); close()
                }
                c.drawPath(flare, fill)
                c.drawCircle(128f, 54f, 34f, darkFill)
                c.drawCircle(128f, 54f, 34f, outline)
                c.drawRect(104f, 74f, 152f, 102f, darkFill)
                c.drawPath(Path().apply { moveTo(108f, 48f); lineTo(124f, 54f); lineTo(110f, 62f); close() }, accent)
                c.drawPath(Path().apply { moveTo(148f, 48f); lineTo(132f, 54f); lineTo(146f, 62f); close() }, accent)
                for (tx in 112..144 step 10) c.drawLine(tx.toFloat(), 84f, tx.toFloat(), 98f, Paint().apply { color = Color.WHITE; strokeWidth = 3f })
            }
            5 -> {
                // Jagged lightning bolt GT
                val p = Path().apply {
                    moveTo(18f, 96f); lineTo(92f, 20f); lineTo(118f, 58f)
                    lineTo(176f, 14f); lineTo(156f, 64f); lineTo(242f, 28f)
                    lineTo(136f, 114f); lineTo(122f, 74f); lineTo(58f, 110f); close()
                }
                c.drawPath(p, outline)
                c.drawPath(p, fill)
            }
            6, 7 -> {
                // Sakura wave / Koi swirl arcs
                val wave = Path().apply {
                    moveTo(10f, 92f)
                    cubicTo(60f, 18f, 128f, 12f, 168f, 60f)
                    cubicTo(192f, 92f, 224f, 78f, 248f, 32f)
                    lineTo(248f, 106f); lineTo(10f, 106f); close()
                }
                c.drawPath(wave, fill)
                c.drawPath(wave, outline)
                // Sakura blossoms
                for (cx in listOf(78f, 142f, 202f)) {
                    val cy = if (cx == 142f) 38f else 54f
                    for (k in 0 until 5) {
                        val ang = k * Math.PI * 2.0 / 5.0
                        val px = cx + (cos(ang) * 10f).toFloat()
                        val py = cy + (sin(ang) * 10f).toFloat()
                        c.drawCircle(px, py, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                    }
                    c.drawCircle(cx, cy, 4f, accent)
                }
            }
            8, 9 -> {
                // Viper fangs / Phoenix wings symmetrical spread
                val leftWing = Path().apply {
                    moveTo(128f, 84f)
                    lineTo(12f, 20f); lineTo(52f, 54f); lineTo(18f, 52f)
                    lineTo(68f, 78f); lineTo(38f, 94f); lineTo(128f, 102f); close()
                }
                val rightWing = Path().apply {
                    moveTo(128f, 84f)
                    lineTo(244f, 20f); lineTo(204f, 54f); lineTo(238f, 52f)
                    lineTo(188f, 78f); lineTo(218f, 94f); lineTo(128f, 102f); close()
                }
                c.drawPath(leftWing, outline); c.drawPath(leftWing, fill)
                c.drawPath(rightWing, outline); c.drawPath(rightWing, fill)
                c.drawCircle(128f, 74f, 11f, accent)
            }
            10 -> {
                // Diagonal GT checkered drift flag burst
                val cell = 22f
                for (r in 0..4) {
                    for (col in 0..10) {
                        val x = col * cell + r * 8f - 16f
                        val y = 12f + r * cell
                        if (x < -10f || x > w - 10f) continue
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if ((r + col) % 2 == 0) pal.main else Color.rgb(20, 22, 30)
                            alpha = (255 - col * 14).coerceIn(85, 255)
                        }
                        c.drawRect(x, y, x + cell - 2f, y + cell - 2f, p)
                    }
                }
            }
            else -> {
                // Triple beast claw slash marks
                for (k in 0..2) {
                    val ox = 46f + k * 46f
                    val claw = Path().apply {
                        moveTo(ox, 114f)
                        quadTo(ox + 26f, 56f, ox + 78f, 12f)
                        quadTo(ox + 38f, 72f, ox + 22f, 114f)
                        close()
                    }
                    c.drawPath(claw, outline)
                    c.drawPath(claw, if (k == 1) accent else fill)
                }
            }
        }
        if (!isSide) {
            // Subtle crisp border chevron on hood/roof emblem
            val chev = Path().apply {
                moveTo(96f, 114f); lineTo(128f, 96f); lineTo(160f, 114f)
            }
            c.drawPath(chev, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 5f; color = pal.secondary
            })
        }
        return bmp
    }

    /** Creates a Power-Of-Two 2048x256 (8:1 aspect) seamless football-stadium LED ribbon banner for GL_REPEAT scrolling! */
    fun createStadiumLedRibbonBitmap(): Bitmap {
        val w = 2048
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val grad = LinearGradient(
            0f, 0f, w.toFloat(), 0f,
            intArrayOf(
                Color.rgb(6, 24, 54),
                Color.rgb(0, 108, 188),
                Color.rgb(14, 20, 46),
                Color.rgb(198, 106, 12),
                Color.rgb(22, 14, 48),
                Color.rgb(196, 28, 86),
                Color.rgb(6, 24, 54)
            ),
            null,
            Shader.TileMode.REPEAT
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = grad })

        // Subtle horizontal LED matrix scanline texture backdrop for authentic stadium look
        val linePaint = Paint().apply { color = Color.argb(38, 0, 0, 0); strokeWidth = 2f }
        var ly = 20f
        while (ly < h - 16f) {
            c.drawLine(0f, ly, w.toFloat(), ly, linePaint)
            ly += 10f
        }

        // Bright horizontal top & bottom LED borders
        c.drawRect(0f, 0f, w.toFloat(), 14f, Paint().apply { color = Color.rgb(0, 232, 255) })
        c.drawRect(0f, h - 14f, w.toFloat(), h.toFloat(), Paint().apply { color = Color.rgb(255, 210, 62) })

        // Crisp compact typography so ENTIRE phrases are clearly readable on each board at racing speed
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.04f
        }
        val glowPaint = Paint(labelPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f
            color = Color.argb(190, 4, 10, 22)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 232, 128)
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        val subStroke = Paint(subPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.argb(175, 4, 10, 22)
        }
        val banners = listOf(
            Triple("APEX BLITZ", "COURSE DE COMBAT", 340f),
            Triple("ATELIER DES MERVEILLES", "BOUTIQUE OFFICIELLE", 1024f),
            Triple("NFG STUDIO", "NEXUS FORGE GAMES", 1708f)
        )
        for ((title, sub, cx) in banners) {
            c.drawText(title, cx, 118f, glowPaint)
            c.drawText(title, cx, 118f, labelPaint)
            c.drawText(sub, cx, 182f, subStroke)
            c.drawText(sub, cx, 182f, subPaint)
        }
        // Crisp glowing separator chevrons between sponsors
        val sep = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 224, 88)
            strokeWidth = 8f
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
        for (sx in listOf(682f, 1366f, 2036f)) {
            c.drawPath(Path().apply { moveTo(sx - 18f, 52f); lineTo(sx + 12f, 128f); lineTo(sx - 18f, 204f) }, sep)
        }
        return bmp
    }
}
