package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.PowerUpType
import com.example.data.TrackId
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class Race3DRenderer(
    private val engine: RaceEngine?,
    private val track: TrackGeometry?,
    private val turntableCar: (() -> OwnedCar)? = null
) : GLSurfaceView.Renderer {

    @Volatile var turntableYawDeg: Float = 32f
    @Volatile var autoSpin: Boolean = true

    private var litProgram = 0
    private var skyProgram = 0

    // Lit shader handles
    private var aPos = 0; private var aNormal = 0; private var aColor = 0; private var aEmissive = 0
    private var uMVP = 0; private var uModel = 0; private var uCamPos = 0
    private var uLightDir = 0; private var uLightColor = 0; private var uAmbient = 0
    private var uFogColor = 0; private var uFogDensity = 0; private var uTime = 0

    // Sky shader handles
    private var sPos = 0; private var sMVP = 0
    private var sZenith = 0; private var sHorizon = 0; private var sGlow = 0

    private var trackMesh: GlMesh? = null
    private var sceneryMesh: GlMesh? = null
    private var diamondMesh: GlMesh? = null
    private var cubeMesh: GlMesh? = null
    private var shieldMesh: GlMesh? = null
    private var ringMesh: GlMesh? = null
    private var skyBuf: FloatBuffer? = null
    private var skyVertCount = 0

    private val carMeshCache = HashMap<String, GlMesh>()
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var smoothCamPos = Vec3(0f, 5f, -10f)
    private var smoothLookAt = Vec3(0f, 1f, 20f)
    private var viewportW = 1
    private var viewportH = 1
    private var timeSec = 0f
    private var lastFrameNs = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.03f, 0.05f, 0.09f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        litProgram = GlShaders.createLitProgram()
        skyProgram = GlShaders.createSkyProgram()

        aPos = GLES20.glGetAttribLocation(litProgram, "aPosition")
        aNormal = GLES20.glGetAttribLocation(litProgram, "aNormal")
        aColor = GLES20.glGetAttribLocation(litProgram, "aColor")
        aEmissive = GLES20.glGetAttribLocation(litProgram, "aEmissive")
        uMVP = GLES20.glGetUniformLocation(litProgram, "uMVPMatrix")
        uModel = GLES20.glGetUniformLocation(litProgram, "uModelMatrix")
        uCamPos = GLES20.glGetUniformLocation(litProgram, "uCamPos")
        uLightDir = GLES20.glGetUniformLocation(litProgram, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(litProgram, "uLightColor")
        uAmbient = GLES20.glGetUniformLocation(litProgram, "uAmbientColor")
        uFogColor = GLES20.glGetUniformLocation(litProgram, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(litProgram, "uFogDensity")
        uTime = GLES20.glGetUniformLocation(litProgram, "uTime")

        sPos = GLES20.glGetAttribLocation(skyProgram, "aPosition")
        sMVP = GLES20.glGetUniformLocation(skyProgram, "uMVPMatrix")
        sZenith = GLES20.glGetUniformLocation(skyProgram, "uZenithColor")
        sHorizon = GLES20.glGetUniformLocation(skyProgram, "uHorizonColor")
        sGlow = GLES20.glGetUniformLocation(skyProgram, "uGlowColor")

        diamondMesh = MeshBuilder.buildDiamondMesh()
        cubeMesh = MeshBuilder.buildUnitCubeMesh()
        shieldMesh = MeshBuilder.buildShieldDomeMesh()
        ringMesh = MeshBuilder.buildRingMesh(0.76f, 1.0f)
        val sky = MeshBuilder.buildSkyDome()
        skyBuf = sky
        skyVertCount = sky.capacity() / 3

        if (track != null) {
            trackMesh = MeshBuilder.buildTrackMesh(track)
            sceneryMesh = MeshBuilder.buildSceneryMesh(track)
        }
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        timeSec += dt

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        if (engine != null && track != null) {
            engine.step(dt)
            renderRaceScene(engine, track)
        } else if (turntableCar != null) {
            renderGarageTurntable(turntableCar.invoke(), dt)
        }
    }

    private fun renderGarageTurntable(owned: OwnedCar, dt: Float) {
        if (autoSpin) turntableYawDeg = (turntableYawDeg + dt * 22f) % 360f
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.2f, 120f)
        val camPos = Vec3(0f, 2.35f, 6.2f)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x, camPos.y, camPos.z, 0f, 0.65f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSky(TrackId.NEON_BAY, camPos)

        GLES20.glUseProgram(litProgram)
        setLighting(TrackId.NEON_BAY, camPos)

        // Glowing showroom turntable ring underneath the car
        ringMesh?.let { ring ->
            val glow = MeshBuilder.hexToRgb(owned.underglowHex, floatArrayOf(0f, 0.9f, 1f))
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0.02f, 0f)
            Matrix.scaleM(modelMatrix, 0, 3.25f, 1f, 3.25f)
            drawMeshTinted(ring, modelMatrix, glow[0], glow[1], glow[2], 0.85f)
        }

        // Supercar mesh rotated interactively
        val spec = GameCatalog.carById(owned.carModelId)
        val key = "${spec.id}|${owned.paintHex}|${owned.rimHex}|${owned.underglowHex}|${owned.liveryIndex}"
        val mesh = carMeshCache.getOrPut(key) {
            MeshBuilder.buildCarMesh(spec.bodyStyle, owned.paintHex, owned.rimHex, owned.underglowHex, owned.liveryIndex.toInt())
        }
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, turntableYawDeg, 0f, 1f, 0f)
        drawMesh(mesh, modelMatrix)
    }

    private fun renderRaceScene(engine: RaceEngine, track: TrackGeometry) {
        val p = engine.player
        val pSample = track.sampleAtDistance(p.totalDistance)
        val pPos = pSample.pos + pSample.right * (p.lateral * track.roadHalfWidth)

        // Dynamic Blur chase camera with speed FOV punch & banking shake
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val speedNorm = (p.speedMs / 85f).coerceIn(0f, 1.35f)
        val baseFov = if (aspect < 1f) 70f else 58f
        val fov = baseFov + speedNorm * 9f + (if (p.nitroTimer > 0f) 10f else 0f)
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.35f, 360f)

        val camDistBack = 8.4f + (if (p.nitroTimer > 0f) 1.5f else 0f)
        val camHeight = 3.55f + (if (aspect < 1f) 0.65f else 0f)
        val desiredCam = pPos - pSample.forward * camDistBack + pSample.up * camHeight
        val desiredLook = pPos + pSample.forward * 24f + pSample.up * 1.15f

        val lerp = 0.24f
        smoothCamPos = smoothCamPos * (1f - lerp) + desiredCam * lerp
        smoothLookAt = smoothLookAt * (1f - lerp) + desiredLook * lerp

        val shake = engine.shakeIntensity * 0.45f
        val sx = if (shake > 0.01f) (Random.nextFloat() - 0.5f) * shake else 0f
        val sy = if (shake > 0.01f) (Random.nextFloat() - 0.5f) * shake else 0f

        Matrix.setLookAtM(
            viewMatrix, 0,
            smoothCamPos.x + sx, smoothCamPos.y + sy, smoothCamPos.z,
            smoothLookAt.x, smoothLookAt.y, smoothLookAt.z,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSky(track.trackId, smoothCamPos)

        GLES20.glUseProgram(litProgram)
        setLighting(track.trackId, smoothCamPos)

        // Draw track road + curbs + neon rails + boost pads
        Matrix.setIdentityM(modelMatrix, 0)
        trackMesh?.let { drawMesh(it, modelMatrix) }
        sceneryMesh?.let { drawMesh(it, modelMatrix) }

        // Draw spinning 3D power-up orbs
        val diam = diamondMesh
        val ring = ringMesh
        if (diam != null) {
            for (sp in track.powerUpSpawns) {
                if (engine.spawnCooldowns.containsKey(sp.id)) continue
                val wp = track.worldPos(sp.s, sp.lane, 1.45f + sin(timeSec * 3.5f + sp.id) * 0.25f)
                if ((wp - smoothCamPos).length() > 175f) continue
                val rgb = hexLongToRgb(sp.type.hexColor)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
                Matrix.rotateM(modelMatrix, 0, timeSec * 120f + sp.id * 30f, 0f, 1f, 0f)
                drawMeshTinted(diam, modelMatrix, rgb[0], rgb[1], rgb[2], 0.92f)
                if (ring != null) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, wp.x, wp.y - 1.3f, wp.z)
                    Matrix.scaleM(modelMatrix, 0, 1.55f, 1f, 1.55f)
                    drawMeshTinted(ring, modelMatrix, rgb[0], rgb[1], rgb[2], 0.65f)
                }
            }
        }

        // Draw mines & EMP shocks
        val cube = cubeMesh
        if (cube != null && ring != null) {
            for (m in engine.mines) {
                val wp = track.worldPos(m.totalDist, m.lateral, 0.35f)
                val rgb = hexLongToRgb(m.type.hexColor)
                val pulse = 1.0f + 0.25f * sin(timeSec * 12f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
                Matrix.scaleM(modelMatrix, 0, 1.8f * pulse, 1f, 1.8f * pulse)
                drawMeshTinted(ring, modelMatrix, rgb[0], rgb[1], rgb[2], 0.95f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y + 0.35f, wp.z)
                Matrix.rotateM(modelMatrix, 0, timeSec * 200f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.9f, 0.7f, 0.9f)
                drawMeshTinted(cube, modelMatrix, rgb[0], rgb[1], rgb[2], 1f)
            }
        }

        // Draw projectiles (Shunt spheres / Bolt streaks)
        if (diam != null && cube != null) {
            for (pr in engine.projectiles) {
                val wp = track.worldPos(pr.totalDist, pr.lateral, 1.15f)
                val rgb = hexLongToRgb(pr.type.hexColor)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
                Matrix.rotateM(modelMatrix, 0, timeSec * 360f, 1f, 1f, 0f)
                val sc = if (pr.type == PowerUpType.SHUNT) 1.35f else 0.72f
                Matrix.scaleM(modelMatrix, 0, sc, sc, sc * 1.4f)
                drawMeshTinted(diam, modelMatrix, rgb[0], rgb[1], rgb[2], 1f)
            }
        }

        // Draw shockwave pulse ring
        if (engine.shockwaveTimer > 0f && ring != null) {
            val t = 1f - (engine.shockwaveTimer / 0.55f).coerceIn(0f, 1f)
            val rad = 3f + t * 24f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, engine.shockwavePos.x, engine.shockwavePos.y, engine.shockwavePos.z)
            Matrix.scaleM(modelMatrix, 0, rad, 1f, rad)
            drawMeshTinted(ring, modelMatrix, engine.shockwaveColor[0], engine.shockwaveColor[1], engine.shockwaveColor[2], (1f - t) * 0.9f)
        }

        // Draw all racers & collect 2D projected target reticles
        val reticles = ArrayList<TargetReticleHud>()
        val targetAhead = engine.findTargetAhead(p)
        for (r in engine.racers) {
            val s = track.sampleAtDistance(r.totalDistance)
            val wp = s.pos + s.right * (r.lateral * track.roadHalfWidth)
            val yawDeg = Math.toDegrees(atan2(s.forward.x, s.forward.z).toDouble()).toFloat()
            val slipDeg = Math.toDegrees((r.driftSlip * 0.95f + r.steeringInput * 0.12f).toDouble()).toFloat()
            val bankDeg = Math.toDegrees(s.bank.toDouble()).toFloat()

            val spec = GameCatalog.carById(r.carModelId)
            val key = "${spec.id}|${r.paintHex}|${r.rimHex}|${r.underglowHex}|${r.liveryIndex}"
            val mesh = carMeshCache.getOrPut(key) {
                MeshBuilder.buildCarMesh(spec.bodyStyle, r.paintHex, r.rimHex, r.underglowHex, r.liveryIndex)
            }

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wp.x, wp.y + 0.08f, wp.z)
            Matrix.rotateM(modelMatrix, 0, yawDeg + slipDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, bankDeg, 0f, 0f, 1f)
            drawMesh(mesh, modelMatrix)

            // Nitro exhaust twin flames behind car
            if (r.nitroTimer > 0f && cube != null) {
                for (ex in listOf(-0.48f, 0.48f)) {
                    val fPos = wp - s.forward * 2.95f + s.right * ex + s.up * 0.45f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, fPos.x, fPos.y, fPos.z)
                    Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                    val flameLen = 1.6f + Random.nextFloat() * 1.4f
                    Matrix.scaleM(modelMatrix, 0, 0.34f, 0.28f, flameLen)
                    drawMeshTinted(cube, modelMatrix, 0.0f, 0.95f, 1.0f, 0.9f)
                }
            }

            // Shield energy dome
            if (r.shieldTimer > 0f && shieldMesh != null) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y + 0.1f, wp.z)
                Matrix.rotateM(modelMatrix, 0, yawDeg + timeSec * 40f, 0f, 1f, 0f)
                drawMesh(shieldMesh!!, modelMatrix)
            }

            // Project lock reticle onto screen for target ahead
            if (!r.isPlayer && r.id == targetAhead?.id) {
                val distM = (r.totalDistance - p.totalDistance).toInt()
                if (distM in 6..135) {
                    val screenPt = projectToScreen(wp + Vec3(0f, 1.5f, 0f))
                    if (screenPt != null) {
                        reticles.add(TargetReticleHud(screenPt.first, screenPt.second, distM, r.name))
                    }
                }
            }
        }
        engine.latestReticles = reticles

        // Draw spark / explosion particles
        if (cube != null) {
            for (pt in engine.particles) {
                val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pt.x, pt.y, pt.z)
                Matrix.scaleM(modelMatrix, 0, pt.size * alpha, pt.size * alpha, pt.size * alpha)
                drawMeshTinted(cube, modelMatrix, pt.r, pt.g, pt.b, alpha)
            }
        }
    }

    private fun drawSky(trackId: TrackId, camPos: Vec3) {
        val buf = skyBuf ?: return
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProgram)

        val (zenith, horizon, glow) = when (trackId) {
            TrackId.NEON_BAY -> Triple(floatArrayOf(0.02f, 0.04f, 0.11f), floatArrayOf(0.08f, 0.14f, 0.28f), floatArrayOf(0.0f, 0.78f, 1.0f))
            TrackId.CANYON_RUN -> Triple(floatArrayOf(0.11f, 0.06f, 0.22f), floatArrayOf(0.68f, 0.28f, 0.18f), floatArrayOf(1.0f, 0.62f, 0.08f))
            TrackId.MIDNIGHT_DOCKS -> Triple(floatArrayOf(0.02f, 0.06f, 0.09f), floatArrayOf(0.07f, 0.18f, 0.24f), floatArrayOf(1.0f, 0.45f, 0.12f))
            TrackId.REDLINE_GORGE -> Triple(floatArrayOf(0.06f, 0.03f, 0.14f), floatArrayOf(0.45f, 0.09f, 0.24f), floatArrayOf(1.0f, 0.15f, 0.48f))
        }
        GLES20.glUniform3fv(sZenith, 1, zenith, 0)
        GLES20.glUniform3fv(sHorizon, 1, horizon, 0)
        GLES20.glUniform3fv(sGlow, 1, glow, 0)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camPos.x, camPos.y, camPos.z)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(sMVP, 1, false, mvpMatrix, 0)

        buf.position(0)
        GLES20.glEnableVertexAttribArray(sPos)
        GLES20.glVertexAttribPointer(sPos, 3, GLES20.GL_FLOAT, false, 12, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, skyVertCount)
        GLES20.glDisableVertexAttribArray(sPos)
        GLES20.glDepthMask(true)
    }

    private fun setLighting(trackId: TrackId, camPos: Vec3) {
        val fogCol = when (trackId) {
            TrackId.NEON_BAY -> floatArrayOf(0.05f, 0.09f, 0.19f)
            TrackId.CANYON_RUN -> floatArrayOf(0.28f, 0.14f, 0.22f)
            TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.05f, 0.12f, 0.16f)
            TrackId.REDLINE_GORGE -> floatArrayOf(0.22f, 0.07f, 0.16f)
        }
        val lightCol = when (trackId) {
            TrackId.CANYON_RUN -> floatArrayOf(1.0f, 0.78f, 0.56f)
            TrackId.REDLINE_GORGE -> floatArrayOf(1.0f, 0.55f, 0.72f)
            else -> floatArrayOf(0.75f, 0.92f, 1.0f)
        }
        val ambient = floatArrayOf(0.30f, 0.34f, 0.44f)
        val lightDir = floatArrayOf(0.45f, 0.80f, 0.38f)

        GLES20.glUniform3f(uCamPos, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform3fv(uLightDir, 1, lightDir, 0)
        GLES20.glUniform3fv(uLightColor, 1, lightCol, 0)
        GLES20.glUniform3fv(uAmbient, 1, ambient, 0)
        GLES20.glUniform3fv(uFogColor, 1, fogCol, 0)
        GLES20.glUniform1f(uFogDensity, 0.0052f)
        GLES20.glUniform1f(uTime, timeSec)
    }

    private fun drawMesh(mesh: GlMesh, model: FloatArray) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)

        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
        buf.position(6)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
        buf.position(10)
        GLES20.glEnableVertexAttribArray(aEmissive)
        GLES20.glVertexAttribPointer(aEmissive, 1, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNormal)
        GLES20.glDisableVertexAttribArray(aColor)
        GLES20.glDisableVertexAttribArray(aEmissive)
    }

    private fun drawMeshTinted(mesh: GlMesh, model: FloatArray, r: Float, g: Float, b: Float, a: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)

        val buf = mesh.buffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
        GLES20.glDisableVertexAttribArray(aColor)
        GLES20.glVertexAttrib4f(aColor, r, g, b, a)
        GLES20.glDisableVertexAttribArray(aEmissive)
        GLES20.glVertexAttrib1f(aEmissive, 1.0f)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNormal)
    }

    private fun projectToScreen(world: Vec3): Pair<Float, Float>? {
        val inVec = floatArrayOf(world.x, world.y, world.z, 1f)
        val outVec = FloatArray(4)
        Matrix.multiplyMV(outVec, 0, vpMatrix, 0, inVec, 0)
        if (outVec[3] <= 0.1f) return null
        val ndcX = outVec[0] / outVec[3]
        val ndcY = outVec[1] / outVec[3]
        if (ndcX < -0.95f || ndcX > 0.95f || ndcY < -0.95f || ndcY > 0.95f) return null
        return Pair((ndcX + 1f) * 0.5f, (1f - ndcY) * 0.5f)
    }

    private fun hexLongToRgb(hex: Long): FloatArray = floatArrayOf(
        ((hex shr 16) and 0xFF) / 255f,
        ((hex shr 8) and 0xFF) / 255f,
        (hex and 0xFF) / 255f
    )
}
