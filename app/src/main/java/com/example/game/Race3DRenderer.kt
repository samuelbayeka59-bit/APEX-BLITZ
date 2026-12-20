package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.PowerUpType
import com.example.data.TimeOfDayWeather
import com.example.data.TrackId
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.atan2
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
    private var structuresMesh: GlMesh? = null
    private var sceneryMesh: GlMesh? = null
    private val powerUpMeshes = HashMap<PowerUpType, GlMesh>()
    private var barrelMesh: GlMesh? = null
    private var coneMesh: GlMesh? = null
    private var missileMesh: GlMesh? = null
    private var mineMesh: GlMesh? = null
    private var cubeMesh: GlMesh? = null
    private var shieldMesh: GlMesh? = null
    private var ringMesh: GlMesh? = null
    private var skyBuf: FloatBuffer? = null
    private var skyVertCount = 0

    private val carMeshCache = HashMap<String, GlMesh>()
    private val wheelMeshCache = HashMap<String, GlMesh>()
    private val viewMatrix = FloatArray(16)
    private val wheelMatrix = FloatArray(16)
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

        // Prebuild all 8 distinct 3D power-up emblem meshes!
        PowerUpType.entries.forEach { t -> powerUpMeshes[t] = MeshBuilder.buildPowerUpMesh(t) }
        barrelMesh = MeshBuilder.buildBarrelMesh()
        coneMesh = MeshBuilder.buildConeMesh()
        missileMesh = MeshBuilder.buildMissileMesh()
        mineMesh = MeshBuilder.buildSpikedMineMesh()
        cubeMesh = MeshBuilder.buildUnitCubeMesh()
        shieldMesh = MeshBuilder.buildShieldDomeMesh()
        ringMesh = MeshBuilder.buildRingMesh(0.76f, 1.0f)

        val sky = MeshBuilder.buildSkyDome()
        skyBuf = sky
        skyVertCount = sky.capacity() / 3

        if (track != null) {
            trackMesh = MeshBuilder.buildTrackMesh(track)
            structuresMesh = MeshBuilder.buildStructuresMesh(track)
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
        val camPos = Vec3(0f, 2.25f, 6.4f)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x, camPos.y, camPos.z, 0f, 0.65f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawSky(TrackId.NEON_BAY, camPos)

        GLES20.glUseProgram(litProgram)
        setLighting(TrackId.NEON_BAY, camPos)

        ringMesh?.let { ring ->
            val glow = MeshBuilder.hexToRgb(owned.underglowHex, floatArrayOf(0f, 0.9f, 1f))
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0.02f, 0f)
            Matrix.scaleM(modelMatrix, 0, 3.35f, 1f, 3.35f)
            drawMeshTinted(ring, modelMatrix, glow[0], glow[1], glow[2], 0.88f)
        }

        val spec = GameCatalog.carById(owned.carModelId)
        val key = "${spec.id}|${owned.paintHex}|${owned.rimHex}|${owned.underglowHex}|${owned.liveryIndex}"
        val mesh = carMeshCache.getOrPut(key) {
            MeshBuilder.buildCarMesh(spec.bodyStyle, owned.paintHex, owned.rimHex, owned.underglowHex, owned.liveryIndex.toInt(), includeWheels = false)
        }
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, turntableYawDeg, 0f, 1f, 0f)
        drawMesh(mesh, modelMatrix)
        drawCarWheels(spec.bodyStyle, owned.rimHex, modelMatrix, spinRad = 0f, steerDeg = 0f)
    }

    private fun drawCarWheels(
        style: com.example.data.BodyStyle,
        rimHex: String,
        parentMatrix: FloatArray,
        spinRad: Float,
        steerDeg: Float
    ) {
        val wl = MeshBuilder.carWheelLayout(style)
        val spinDeg = Math.toDegrees(spinRad.toDouble()).toFloat()
        for (sz in listOf(-wl.wheelZ, wl.wheelZ)) {
            val isFront = sz > 0f
            val wR = if (isFront) wl.wheelR else wl.rearR
            val wW = if (isFront) wl.frontW else wl.rearW
            val wKey = "${wR}_${wW}_$rimHex"
            val wMesh = wheelMeshCache.getOrPut(wKey) {
                MeshBuilder.buildWheelMesh(wR, wW, rimHex)
            }
            for (sx in listOf(-wl.wheelX, wl.wheelX)) {
                Matrix.setIdentityM(wheelMatrix, 0)
                Matrix.translateM(wheelMatrix, 0, sx, wR, sz)
                if (isFront && kotlin.math.abs(steerDeg) > 0.1f) {
                    Matrix.rotateM(wheelMatrix, 0, steerDeg, 0f, 1f, 0f)
                }
                Matrix.rotateM(wheelMatrix, 0, spinDeg, 1f, 0f, 0f)
                val finalWheel = FloatArray(16)
                Matrix.multiplyMM(finalWheel, 0, parentMatrix, 0, wheelMatrix, 0)
                drawMesh(wMesh, finalWheel)
            }
        }
    }

    private fun renderRaceScene(engine: RaceEngine, track: TrackGeometry) {
        val p = engine.player
        val pSample = track.sampleAtDistance(p.totalDistance)
        val pPos = pSample.pos + pSample.right * (p.lateral * track.roadHalfWidth)

        // Closer cinematic Blur-style chase camera so sculpted 3D cars fill the frame cleanly
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val speedNorm = (p.speedMs / 75f).coerceIn(0f, 1.35f)
        val baseFov = if (aspect < 1f) 62f else 52f
        val fov = baseFov + speedNorm * 8f + (if (p.nitroTimer > 0f) 9f else 0f)
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.35f, 460f)

        val camDistBack = (if (pSample.inTunnel) 5.65f else 6.25f) + (if (p.nitroTimer > 0f) 0.95f else 0f)
        val camHeight = (if (pSample.inTunnel) 2.20f else 2.48f) + (if (aspect < 1f) 0.38f else 0f)
        val desiredCam = pPos - pSample.forward * camDistBack + pSample.up * camHeight + pSample.right * (-p.steeringInput * 0.55f)
        val desiredLook = pPos + pSample.forward * 18f + pSample.up * 1.05f + pSample.right * (p.steeringInput * 0.62f)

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

        val weather = engine.config.weatherOverride
        drawSky(track.trackId, smoothCamPos, weather)

        GLES20.glUseProgram(litProgram)
        setLighting(track.trackId, smoothCamPos, weather)

        // Draw track, tunnels, suspension bridges + water, and city/nature scenery
        Matrix.setIdentityM(modelMatrix, 0)
        trackMesh?.let { drawMesh(it, modelMatrix) }
        structuresMesh?.let { drawMesh(it, modelMatrix) }
        sceneryMesh?.let { drawMesh(it, modelMatrix) }

        // Draw breakable roadside barrels & traffic cones
        val bMesh = barrelMesh
        val cMesh = coneMesh
        if (bMesh != null && cMesh != null) {
            for (bp in track.breakables) {
                if (engine.destroyedProps.contains(bp.id)) continue
                val wp = track.worldPos(bp.s, bp.lane, 0.04f)
                if ((wp - smoothCamPos).length() > 165f) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
                drawMesh(if (bp.isBarrel) bMesh else cMesh, modelMatrix)
            }
        }

        // Draw 8 DISTINCT spinning 3D power-up emblems!
        val ring = ringMesh
        for (sp in track.powerUpSpawns) {
            if (engine.spawnCooldowns.containsKey(sp.id)) continue
            val wp = track.worldPos(sp.s, sp.lane, 1.55f + sin(timeSec * 3.5f + sp.id) * 0.25f)
            if ((wp - smoothCamPos).length() > 175f) continue
            val pMesh = powerUpMeshes[sp.type] ?: continue
            val rgb = hexLongToRgb(sp.type.hexColor)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
            Matrix.rotateM(modelMatrix, 0, timeSec * 115f + sp.id * 35f, 0f, 1f, 0f)
            drawMesh(pMesh, modelMatrix)
            if (ring != null) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y - 1.38f, wp.z)
                Matrix.scaleM(modelMatrix, 0, 1.65f, 1f, 1.65f)
                drawMeshTinted(ring, modelMatrix, rgb[0], rgb[1], rgb[2], 0.72f)
            }
        }

        // Draw spiked mines & EMP traps
        val mMesh = mineMesh
        if (mMesh != null && ring != null) {
            for (m in engine.mines) {
                val wp = track.worldPos(m.totalDist, m.lateral, 0.1f)
                val rgb = hexLongToRgb(m.type.hexColor)
                val pulse = 1.0f + 0.25f * sin(timeSec * 12f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y + 0.08f, wp.z)
                Matrix.scaleM(modelMatrix, 0, 1.9f * pulse, 1f, 1.9f * pulse)
                drawMeshTinted(ring, modelMatrix, rgb[0], rgb[1], rgb[2], 0.92f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
                Matrix.rotateM(modelMatrix, 0, timeSec * 160f, 0f, 1f, 0f)
                drawMesh(mMesh, modelMatrix)
            }
        }

        // Draw 3D homing missiles & lightning bolts
        val mis = missileMesh
        val cube = cubeMesh
        for (pr in engine.projectiles) {
            val s = track.sampleAtDistance(pr.totalDist)
            val wp = s.pos + s.right * (pr.lateral * track.roadHalfWidth) + s.up * 1.15f
            val yawDeg = Math.toDegrees(atan2(s.forward.x, s.forward.z).toDouble()).toFloat()
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
            Matrix.rotateM(modelMatrix, 0, yawDeg + (if (pr.dirSign < 0f) 180f else 0f), 0f, 1f, 0f)
            if (pr.type == PowerUpType.SHUNT && mis != null) {
                drawMesh(mis, modelMatrix)
            } else {
                val bolt = powerUpMeshes[PowerUpType.BOLT]
                if (bolt != null) {
                    Matrix.scaleM(modelMatrix, 0, 0.72f, 0.72f, 1.3f)
                    drawMesh(bolt, modelMatrix)
                }
            }
        }

        // Shockwave ring
        if (engine.shockwaveTimer > 0f && ring != null) {
            val t = 1f - (engine.shockwaveTimer / 0.55f).coerceIn(0f, 1f)
            val rad = 3f + t * 24f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, engine.shockwavePos.x, engine.shockwavePos.y, engine.shockwavePos.z)
            Matrix.scaleM(modelMatrix, 0, rad, 1f, rad)
            drawMeshTinted(ring, modelMatrix, engine.shockwaveColor[0], engine.shockwaveColor[1], engine.shockwaveColor[2], (1f - t) * 0.9f)
        }

        // Draw all sculpted 3D cars with natural steering, body roll, pitch, damage effects & overhead pseudo labels!
        val reticles = ArrayList<TargetReticleHud>()
        val nameTags = ArrayList<NameTagHud>()
        val targetAhead = engine.findTargetAhead(p)
        for (r in engine.racers) {
            val s = track.sampleAtDistance(r.totalDistance)
            val wp = s.pos + s.right * (r.lateral * track.roadHalfWidth)
            val yawDeg = Math.toDegrees(atan2(s.forward.x, s.forward.z).toDouble()).toFloat()

            // Planted grip yaw: front tires visibly steer into corners while chassis stays grounded (no ice skating!)
            val slipDeg = Math.toDegrees((r.driftSlip * 0.45f + r.steeringInput * 0.095f).toDouble()).toFloat()
            val frontSteerDeg = -(r.steeringInput * 26f)
            val bankDeg = Math.toDegrees(s.bank.toDouble()).toFloat()
            val dmgRatio = (1f - (r.integrity / r.maxIntegrity)).coerceIn(0f, 1f)
            val wobble = if (r.damageWobble > 0.01f) sin(timeSec * 36f) * r.damageWobble * 4.5f else 0f
            val rollDeg = (r.steeringInput * 2.6f) + (dmgRatio * 2.8f) + wobble
            val pitchDeg = (if (r.nitroTimer > 0f) -1.9f else if (r.brakingNow) 2.1f else 0f) + (if (r.wreckTimer > 0f) -6f else 0f)

            val spec = GameCatalog.carById(r.carModelId)
            val key = "${spec.id}|${r.paintHex}|${r.rimHex}|${r.underglowHex}|${r.liveryIndex}"
            val mesh = carMeshCache.getOrPut(key) {
                MeshBuilder.buildCarMesh(spec.bodyStyle, r.paintHex, r.rimHex, r.underglowHex, r.liveryIndex, includeWheels = false)
            }

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wp.x, wp.y + 0.02f, wp.z)
            Matrix.rotateM(modelMatrix, 0, yawDeg - slipDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, -bankDeg + rollDeg, 0f, 0f, 1f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)

            val carTransform = modelMatrix.copyOf()
            if (r.wreckTimer > 0f) {
                drawMeshTinted(mesh, carTransform, 0.22f, 0.14f, 0.12f, 0.95f)
            } else if (r.hitFlash > 0.25f) {
                drawMeshTinted(mesh, carTransform, 1f, 0.42f, 0.25f, 1f)
            } else {
                drawMesh(mesh, carTransform)
            }
            // Draw 4 live rolling wheels with front steering angle!
            drawCarWheels(spec.bodyStyle, r.rimHex, carTransform, spinRad = r.wheelSpinRad, steerDeg = frontSteerDeg)

            // Dynamic glowing brake lights when braking or drifting
            if (r.brakingNow && cube != null) {
                val bPos = wp - s.forward * 2.38f + s.up * 0.72f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, bPos.x, bPos.y, bPos.z)
                Matrix.rotateM(modelMatrix, 0, yawDeg - slipDeg, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 1.85f, 0.22f, 0.16f)
                drawMeshTinted(cube, modelMatrix, 1f, 0.08f, 0.12f, 0.95f)
            }

            // Nitro exhaust twin flames
            if (r.nitroTimer > 0f && cube != null) {
                for (ex in listOf(-0.46f, 0.46f)) {
                    val fPos = wp - s.forward * 2.95f + s.right * ex + s.up * 0.44f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, fPos.x, fPos.y, fPos.z)
                    Matrix.rotateM(modelMatrix, 0, yawDeg - slipDeg, 0f, 1f, 0f)
                    val flameLen = 1.6f + Random.nextFloat() * 1.45f
                    Matrix.scaleM(modelMatrix, 0, 0.32f, 0.24f, flameLen)
                    drawMeshTinted(cube, modelMatrix, 0.0f, 0.95f, 1.0f, 0.92f)
                }
            }

            // Shield dome
            if (r.shieldTimer > 0f && shieldMesh != null) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y + 0.1f, wp.z)
                Matrix.rotateM(modelMatrix, 0, yawDeg + timeSec * 40f, 0f, 1f, 0f)
                drawMesh(shieldMesh!!, modelMatrix)
            }

            // Target reticle
            if (!r.isPlayer && r.id == targetAhead?.id) {
                val distM = (r.totalDistance - p.totalDistance).toInt()
                if (distM in 6..135) {
                    val screenPt = projectToScreen(wp + Vec3(0f, 1.6f, 0f))
                    if (screenPt != null) {
                        reticles.add(TargetReticleHud(screenPt.first, screenPt.second, distM, r.name))
                    }
                }
            }
            // Overhead pseudo label projected above every car (within 130m)
            val distFromCam = (wp - smoothCamPos).length()
            if (r.isPlayer || distFromCam < 130f) {
                val roofPt = projectToScreen(wp + Vec3(0f, if (r.isPlayer) 2.25f else 2.38f, 0f))
                if (roofPt != null) {
                    nameTags.add(
                        NameTagHud(
                            screenX = roofPt.first,
                            screenY = roofPt.second,
                            name = r.name,
                            isPlayer = r.isPlayer,
                            isRemote = r.isRemoteOnline
                        )
                    )
                }
            }
        }
        engine.latestReticles = reticles
        engine.latestNameTags = nameTags

        // 3D Rain streaks (respect custom weather override!)
        val showRain = if (weather == TimeOfDayWeather.AUTO) track.trackId.hasRain else weather.isRain
        if (showRain && !pSample.inTunnel && cube != null) {
            val drops = if (weather == TimeOfDayWeather.STORM) 64 else 42
            for (i in 0 until drops) {
                val rx = smoothCamPos.x + ((Random.nextFloat() - 0.5f) * 32f)
                val ry = smoothCamPos.y + ((Random.nextFloat() - 0.1f) * 16f)
                val rz = smoothCamPos.z + (Random.nextFloat() * 32f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, rx, ry, rz)
                Matrix.scaleM(modelMatrix, 0, 0.04f, 1.35f, 0.04f)
                drawMeshTinted(cube, modelMatrix, 0.65f, 0.85f, 1.0f, 0.42f)
            }
        }

        // Particles (sparks, debris, smoke, fire, explosions!)
        if (cube != null) {
            for (pt in engine.particles) {
                val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pt.x, pt.y, pt.z)
                Matrix.scaleM(modelMatrix, 0, pt.size * (0.4f + alpha * 0.6f), pt.size * (0.4f + alpha * 0.6f), pt.size * (0.4f + alpha * 0.6f))
                drawMeshTinted(cube, modelMatrix, pt.r, pt.g, pt.b, alpha)
            }
        }
    }

    private fun drawSky(trackId: TrackId, camPos: Vec3, weather: TimeOfDayWeather = TimeOfDayWeather.AUTO) {
        val buf = skyBuf ?: return
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProgram)

        val (zenith, horizon, glow) = when (weather) {
            TimeOfDayWeather.DAY -> Triple(floatArrayOf(0.14f, 0.46f, 0.88f), floatArrayOf(0.76f, 0.86f, 0.96f), floatArrayOf(1.0f, 0.95f, 0.72f))
            TimeOfDayWeather.DAWN -> Triple(floatArrayOf(0.22f, 0.28f, 0.56f), floatArrayOf(0.95f, 0.58f, 0.36f), floatArrayOf(1.0f, 0.82f, 0.44f))
            TimeOfDayWeather.DUSK -> Triple(floatArrayOf(0.12f, 0.07f, 0.22f), floatArrayOf(0.76f, 0.28f, 0.18f), floatArrayOf(1.0f, 0.58f, 0.14f))
            TimeOfDayWeather.NIGHT -> Triple(floatArrayOf(0.01f, 0.02f, 0.08f), floatArrayOf(0.05f, 0.10f, 0.22f), floatArrayOf(0.0f, 0.76f, 1.0f))
            TimeOfDayWeather.RAIN -> Triple(floatArrayOf(0.08f, 0.12f, 0.18f), floatArrayOf(0.22f, 0.28f, 0.36f), floatArrayOf(0.55f, 0.72f, 0.88f))
            TimeOfDayWeather.STORM -> Triple(floatArrayOf(0.02f, 0.04f, 0.08f), floatArrayOf(0.09f, 0.14f, 0.22f), floatArrayOf(0.38f, 0.68f, 1.0f))
            TimeOfDayWeather.AUTO -> when (trackId) {
                TrackId.NEON_BAY -> Triple(floatArrayOf(0.02f, 0.04f, 0.11f), floatArrayOf(0.08f, 0.14f, 0.28f), floatArrayOf(0.0f, 0.78f, 1.0f))
                TrackId.CANYON_RUN -> Triple(floatArrayOf(0.11f, 0.06f, 0.22f), floatArrayOf(0.68f, 0.28f, 0.18f), floatArrayOf(1.0f, 0.62f, 0.08f))
                TrackId.MIDNIGHT_DOCKS -> Triple(floatArrayOf(0.02f, 0.06f, 0.09f), floatArrayOf(0.07f, 0.18f, 0.24f), floatArrayOf(1.0f, 0.45f, 0.12f))
                TrackId.REDLINE_GORGE -> Triple(floatArrayOf(0.06f, 0.03f, 0.14f), floatArrayOf(0.45f, 0.09f, 0.24f), floatArrayOf(1.0f, 0.15f, 0.48f))
                TrackId.METRO_TUNNEL -> Triple(floatArrayOf(0.01f, 0.02f, 0.06f), floatArrayOf(0.04f, 0.09f, 0.18f), floatArrayOf(0.0f, 0.95f, 1.0f))
                TrackId.SKY_BRIDGE -> Triple(floatArrayOf(0.18f, 0.34f, 0.62f), floatArrayOf(0.95f, 0.62f, 0.38f), floatArrayOf(1.0f, 0.85f, 0.45f))
                TrackId.SOLAR_DESERT -> Triple(floatArrayOf(0.16f, 0.48f, 0.85f), floatArrayOf(0.96f, 0.82f, 0.56f), floatArrayOf(1.0f, 0.92f, 0.55f))
                TrackId.STORM_COAST -> Triple(floatArrayOf(0.03f, 0.05f, 0.10f), floatArrayOf(0.12f, 0.18f, 0.26f), floatArrayOf(0.45f, 0.72f, 1.0f))
            }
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

    private fun setLighting(trackId: TrackId, camPos: Vec3, weather: TimeOfDayWeather = TimeOfDayWeather.AUTO) {
        val fogCol = when (weather) {
            TimeOfDayWeather.DAY -> floatArrayOf(0.68f, 0.78f, 0.90f)
            TimeOfDayWeather.DAWN -> floatArrayOf(0.64f, 0.44f, 0.36f)
            TimeOfDayWeather.DUSK -> floatArrayOf(0.32f, 0.14f, 0.20f)
            TimeOfDayWeather.NIGHT -> floatArrayOf(0.04f, 0.07f, 0.16f)
            TimeOfDayWeather.RAIN -> floatArrayOf(0.18f, 0.22f, 0.28f)
            TimeOfDayWeather.STORM -> floatArrayOf(0.06f, 0.10f, 0.16f)
            TimeOfDayWeather.AUTO -> when (trackId) {
                TrackId.NEON_BAY -> floatArrayOf(0.05f, 0.09f, 0.19f)
                TrackId.CANYON_RUN -> floatArrayOf(0.28f, 0.14f, 0.22f)
                TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.05f, 0.12f, 0.16f)
                TrackId.REDLINE_GORGE -> floatArrayOf(0.22f, 0.07f, 0.16f)
                TrackId.METRO_TUNNEL -> floatArrayOf(0.02f, 0.05f, 0.12f)
                TrackId.SKY_BRIDGE -> floatArrayOf(0.55f, 0.44f, 0.42f)
                TrackId.SOLAR_DESERT -> floatArrayOf(0.76f, 0.66f, 0.48f)
                TrackId.STORM_COAST -> floatArrayOf(0.08f, 0.13f, 0.20f)
            }
        }
        val lightCol = when (weather) {
            TimeOfDayWeather.DAY -> floatArrayOf(1.0f, 0.98f, 0.90f)
            TimeOfDayWeather.DAWN, TimeOfDayWeather.DUSK -> floatArrayOf(1.0f, 0.78f, 0.56f)
            TimeOfDayWeather.RAIN, TimeOfDayWeather.STORM -> floatArrayOf(0.72f, 0.84f, 0.98f)
            TimeOfDayWeather.NIGHT -> floatArrayOf(0.76f, 0.88f, 1.0f)
            TimeOfDayWeather.AUTO -> when (trackId) {
                TrackId.CANYON_RUN -> floatArrayOf(1.0f, 0.78f, 0.56f)
                TrackId.REDLINE_GORGE -> floatArrayOf(1.0f, 0.55f, 0.72f)
                TrackId.SKY_BRIDGE -> floatArrayOf(1.0f, 0.88f, 0.66f)
                TrackId.SOLAR_DESERT -> floatArrayOf(1.0f, 0.96f, 0.82f)
                else -> floatArrayOf(0.78f, 0.92f, 1.0f)
            }
        }
        val ambient = when (weather) {
            TimeOfDayWeather.DAY -> floatArrayOf(0.58f, 0.58f, 0.56f)
            TimeOfDayWeather.DAWN -> floatArrayOf(0.48f, 0.42f, 0.44f)
            TimeOfDayWeather.RAIN -> floatArrayOf(0.38f, 0.42f, 0.46f)
            TimeOfDayWeather.NIGHT, TimeOfDayWeather.STORM -> floatArrayOf(0.30f, 0.34f, 0.44f)
            TimeOfDayWeather.DUSK -> floatArrayOf(0.38f, 0.32f, 0.38f)
            TimeOfDayWeather.AUTO -> when (trackId) {
                TrackId.SOLAR_DESERT -> floatArrayOf(0.55f, 0.52f, 0.46f)
                TrackId.SKY_BRIDGE -> floatArrayOf(0.46f, 0.44f, 0.48f)
                else -> floatArrayOf(0.32f, 0.36f, 0.46f)
            }
        }
        val fogDensity = when (weather) {
            TimeOfDayWeather.STORM -> 0.0074f
            TimeOfDayWeather.RAIN -> 0.0060f
            TimeOfDayWeather.DAY -> 0.0032f
            else -> when (trackId) {
                TrackId.STORM_COAST -> 0.0068f
                TrackId.SOLAR_DESERT -> 0.0038f
                else -> 0.0048f
            }
        }
        val lightDir = floatArrayOf(0.45f, 0.82f, 0.38f)

        GLES20.glUniform3f(uCamPos, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform3fv(uLightDir, 1, lightDir, 0)
        GLES20.glUniform3fv(uLightColor, 1, lightCol, 0)
        GLES20.glUniform3fv(uAmbient, 1, ambient, 0)
        GLES20.glUniform3fv(uFogColor, 1, fogCol, 0)
        GLES20.glUniform1f(uFogDensity, fogDensity)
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
