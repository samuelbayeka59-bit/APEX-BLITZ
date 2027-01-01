package com.example.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.view.Surface
import com.example.R
import com.example.data.AdSlot
import com.example.data.AdSlotCatalog
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.PowerUpType
import com.example.data.TimeOfDayWeather
import com.example.data.TrackId
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
    private val turntableCar: (() -> OwnedCar)? = null,
    private val context: Context? = null,
    private val adSlotsProvider: () -> Map<String, AdSlot> = { emptyMap() }
) : GLSurfaceView.Renderer {

    companion object {
        const val MIRROR_TOP_FRAC = 0.025f
        const val MIRROR_WIDTH_FRAC = 0.26f
        const val MIRROR_HEIGHT_RATIO = 0.38f
        const val MIRROR_MAX_HEIGHT_FRAC = 0.175f
    }

    @Volatile var turntableYawDeg: Float = 32f
    @Volatile var autoSpin: Boolean = true
    @Volatile var qualityTier: Int = 0 // 0 = Standard, 1 = HD, 2 = Ultra 4K

    private var litProgram = 0
    private var skyProgram = 0
    private var particleProgram = 0
    private var texturedProgram = 0

    // Lit shader handles
    private var aPos = 0; private var aNormal = 0; private var aColor = 0; private var aEmissive = 0
    private var uMVP = 0; private var uModel = 0; private var uCamPos = 0
    private var uLightDir = 0; private var uLightColor = 0; private var uAmbient = 0
    private var uFogColor = 0; private var uFogDensity = 0; private var uTime = 0
    private var uQualityLevel = 0

    // Sky shader handles
    private var sPos = 0; private var sMVP = 0
    private var sZenith = 0; private var sHorizon = 0; private var sGlow = 0

    // Soft billboard particle shader handles
    private var pPos = 0; private var pUV = 0; private var pMVP = 0
    private var pColor = 0; private var pKind = 0
    private var quadBuf: FloatBuffer? = null

    // Textured quad shader handles (NFG billboards & APEX BLITZ license plates)
    private var tPos = 0; private var tUV = 0; private var tMVP = 0
    private var tTex = 0; private var tAlpha = 0; private var tGlow = 0
    private var tTime = 0; private var tAnimMode = 0; private var tScrollOffset = 0
    private var extTexturedProgram = 0
    private var etPos = 0; private var etUV = 0; private var etMVP = 0
    private var etTexMatrix = 0
    private var etTex = 0; private var etAlpha = 0; private var etGlow = 0
    private val identityTexMat = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private var texQuadBuf: FloatBuffer? = null
    private var nfgApexTexId = 0
    private var nfgAtelierTexId = 0
    private var nfgStudioTexId = 0
    private var atelierOverheadTexId = 0
    private var stadiumLedRibbonTexId = 0
    private var plateTexId = 0
    private var blackTexId = 0
    private val remoteAdTexCache = HashMap<String, Int>()
    private val tattooTexCache = HashMap<Int, Int>()
    private val videoAdCache = HashMap<String, VideoAdSlotPlayer>()
    private val failedVideoUrls = HashSet<String>()
    private val billboardProps by lazy { track?.scenery?.filter { it.kind == 10 } ?: emptyList() }
    private val overheadTvProps by lazy { track?.scenery?.filter { it.kind == 30 } ?: emptyList() }
    private val stadiumBoardProps by lazy { track?.scenery?.filter { it.kind == 31 } ?: emptyList() }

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
    private var garageMesh: GlMesh? = null
    private var skyBuf: FloatBuffer? = null
    private var skyVertCount = 0

    // LRU cache (cap 64) prevents 30-car grids from clearing and rebuilding all VBOs every frame!
    private val carMeshCache = object : LinkedHashMap<String, GlMesh>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, GlMesh>?): Boolean {
            if (size <= 64) return false
            val oldMesh = eldest?.value
            if (oldMesh != null) {
                val vboId = vboCache.remove(oldMesh)
                if (vboId != null && vboId > 0) {
                    vboIdScratch[0] = vboId
                    GLES20.glDeleteBuffers(1, vboIdScratch, 0)
                }
            }
            return true
        }
    }
    private val wheelMeshCache = HashMap<String, GlMesh>()
    private val viewMatrix = FloatArray(16)
    private val wheelMatrix = FloatArray(16)
    private val scratchMatA = FloatArray(16)
    private val scratchMatB = FloatArray(16)
    private val carTransformMat = FloatArray(16)
    private val billMat = FloatArray(16)
    private val faceMat = FloatArray(16)
    private val plateDrawPool = Array(12) { FloatArray(16) }
    private val plateDrawsBuffer = ArrayList<FloatArray>(12)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var smoothCamPos = Vec3(0f, 5f, -10f)
    private var smoothLookAt = Vec3(0f, 1f, 20f)
    private var smoothCamRoll = 0f
    private var viewportW = 1
    private var viewportH = 1
    private var timeSec = 0f
    private var lastFrameNs = 0L

    private val vboCache = HashMap<GlMesh, Int>()
    private val vboIdScratch = IntArray(1)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        vboCache.clear()
        releaseVideoPlayers()
        failedVideoUrls.clear()
        remoteAdTexCache.clear()
        tattooTexCache.clear()
        GLES20.glClearColor(0.03f, 0.05f, 0.09f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDepthMask(true)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        litProgram = GlShaders.createLitProgram()
        skyProgram = GlShaders.createSkyProgram()
        particleProgram = GlShaders.createParticleProgram()
        texturedProgram = GlShaders.createTexturedProgram()
        extTexturedProgram = GlShaders.createExternalTexturedProgram()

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
        uQualityLevel = GLES20.glGetUniformLocation(litProgram, "uQualityLevel")

        sPos = GLES20.glGetAttribLocation(skyProgram, "aPosition")
        sMVP = GLES20.glGetUniformLocation(skyProgram, "uMVPMatrix")
        sZenith = GLES20.glGetUniformLocation(skyProgram, "uZenithColor")
        sHorizon = GLES20.glGetUniformLocation(skyProgram, "uHorizonColor")
        sGlow = GLES20.glGetUniformLocation(skyProgram, "uGlowColor")

        pPos = GLES20.glGetAttribLocation(particleProgram, "aPosition")
        pUV = GLES20.glGetAttribLocation(particleProgram, "aUV")
        pMVP = GLES20.glGetUniformLocation(particleProgram, "uMVPMatrix")
        pColor = GLES20.glGetUniformLocation(particleProgram, "uColor")
        pKind = GLES20.glGetUniformLocation(particleProgram, "uKind")

        tPos = GLES20.glGetAttribLocation(texturedProgram, "aPosition")
        tUV = GLES20.glGetAttribLocation(texturedProgram, "aUV")
        tMVP = GLES20.glGetUniformLocation(texturedProgram, "uMVPMatrix")
        tTex = GLES20.glGetUniformLocation(texturedProgram, "uTexture")
        tAlpha = GLES20.glGetUniformLocation(texturedProgram, "uAlpha")
        tGlow = GLES20.glGetUniformLocation(texturedProgram, "uGlow")
        tTime = GLES20.glGetUniformLocation(texturedProgram, "uTime")
        tAnimMode = GLES20.glGetUniformLocation(texturedProgram, "uAnimMode")
        tScrollOffset = GLES20.glGetUniformLocation(texturedProgram, "uScrollOffset")

        etPos = GLES20.glGetAttribLocation(extTexturedProgram, "aPosition")
        etUV = GLES20.glGetAttribLocation(extTexturedProgram, "aUV")
        etMVP = GLES20.glGetUniformLocation(extTexturedProgram, "uMVPMatrix")
        etTexMatrix = GLES20.glGetUniformLocation(extTexturedProgram, "uTexMatrix")
        etTex = GLES20.glGetUniformLocation(extTexturedProgram, "uTexture")
        etAlpha = GLES20.glGetUniformLocation(extTexturedProgram, "uAlpha")
        etGlow = GLES20.glGetUniformLocation(extTexturedProgram, "uGlow")

        // Reusable unit billboard quad (x, y, z, u, v) for soft smoke/ember/spark rendering
        val qData = floatArrayOf(
            -0.5f, -0.5f, 0f, 0f, 0f,
             0.5f, -0.5f, 0f, 1f, 0f,
             0.5f,  0.5f, 0f, 1f, 1f,
            -0.5f, -0.5f, 0f, 0f, 0f,
             0.5f,  0.5f, 0f, 1f, 1f,
            -0.5f,  0.5f, 0f, 0f, 1f
        )
        quadBuf = ByteBuffer.allocateDirect(qData.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(qData)
            position(0)
        }

        // Upright textured quad with Android Bitmap top-left UV origin (v=0 top, v=1 bottom)
        val tData = floatArrayOf(
            -0.5f, -0.5f, 0f, 0f, 1f,
             0.5f, -0.5f, 0f, 1f, 1f,
             0.5f,  0.5f, 0f, 1f, 0f,
            -0.5f, -0.5f, 0f, 0f, 1f,
             0.5f,  0.5f, 0f, 1f, 0f,
            -0.5f,  0.5f, 0f, 0f, 0f
        )
        texQuadBuf = ByteBuffer.allocateDirect(tData.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(tData)
            position(0)
        }

        // Upload 3 crisp high-contrast NFG / Apex Blitz / Atelier des merveilles billboard textures & rear license plate
        nfgApexTexId = createBrandBillboardTexture(
            line1 = "APEX BLITZ",
            line2 = "NEXUS FORGE GAMES",
            bgColor = Color.rgb(8, 16, 32),
            borderColor = Color.rgb(0, 229, 255),
            accentColor = Color.rgb(255, 196, 46),
            line1Size = 50f
        )
        nfgAtelierTexId = createBrandBillboardTexture(
            line1 = "ATELIER DES",
            line2 = "MERVEILLES",
            bgColor = Color.rgb(10, 22, 42),
            borderColor = Color.rgb(255, 200, 62),
            accentColor = Color.rgb(255, 232, 168),
            line1Size = 42f,
            line2BoldLarge = true,
            logoResId = R.drawable.logo_atelier,
            useLightBadge = false
        )
        nfgStudioTexId = createBrandBillboardTexture(
            line1 = "NFG STUDIO",
            line2 = "NEXUS FORGE GAMES",
            bgColor = Color.rgb(12, 18, 28),
            borderColor = Color.rgb(255, 118, 42),
            accentColor = Color.rgb(255, 222, 150),
            line1Size = 48f
        )
        atelierOverheadTexId = createAtelierOverheadTvTexture()
        stadiumLedRibbonTexId = uploadBitmapTextureRepeat(CarTattooArt.createStadiumLedRibbonBitmap())
        tattooTexCache.clear()
        plateTexId = createLicensePlateTexture()
        blackTexId = createSolidBlackTexture()

        // Prebuild all 10 distinct 3D power-up emblem meshes!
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
        } else {
            garageMesh = MeshBuilder.buildGarageShowroomMesh()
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
        if (autoSpin) turntableYawDeg = (turntableYawDeg + dt * 15f) % 360f
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 36f, aspect, 0.2f, 120f)
        // Dramatic showroom framing: closer 3/4 heroic view so car fills the bright hangar like reference screenshot!
        val camBob = sin(timeSec * 0.55f) * 0.06f
        val camPos = Vec3(-1.05f, 1.44f + camBob, 5.25f)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x, camPos.y, camPos.z, -0.25f, 0.72f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClearColor(0.07f, 0.09f, 0.13f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(litProgram)
        // Moody enclosed motorsport showroom spotlighting tuned for glossy metallic paint reflections
        GLES20.glUniform3f(uCamPos, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform3fv(uLightDir, 1, floatArrayOf(0.36f, 0.90f, 0.42f), 0)
        GLES20.glUniform3fv(uLightColor, 1, floatArrayOf(1.0f, 0.97f, 0.93f), 0)
        GLES20.glUniform3fv(uAmbient, 1, floatArrayOf(0.46f, 0.50f, 0.58f), 0)
        GLES20.glUniform3fv(uFogColor, 1, floatArrayOf(0.08f, 0.10f, 0.15f), 0)
        GLES20.glUniform1f(uFogDensity, 0.0085f)
        GLES20.glUniform1f(uTime, timeSec)

        // Draw upgraded AAA motorsport hangar showroom
        Matrix.setIdentityM(modelMatrix, 0)
        garageMesh?.let { drawMesh(it, modelMatrix) }

        val spec = GameCatalog.carById(owned.carModelId)
        val key = "garage|${spec.id}|${owned.paintHex}|${owned.rimHex}|${owned.underglowHex}|${owned.liveryIndex}"
        val mesh = carMeshCache.getOrPut(key) {
            MeshBuilder.buildCarMesh(spec.bodyStyle, owned.paintHex, owned.rimHex, owned.underglowHex, owned.liveryIndex.toInt(), includeWheels = false, includeDriver = false)
        }
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 0.05f, 0f)
        Matrix.rotateM(modelMatrix, 0, turntableYawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, 1.08f, 1.08f, 1.08f)
        drawMesh(mesh, modelMatrix)
        drawCarWheels(spec.bodyStyle, owned.rimHex, modelMatrix, spinRad = 0f, steerDeg = -14f)
        val lIdx = owned.liveryIndex.toInt()
        if (lIdx > 0) {
            drawCarTattoos(modelMatrix, spec.bodyStyle, lIdx)
        }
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
                Matrix.multiplyMM(scratchMatA, 0, parentMatrix, 0, wheelMatrix, 0)
                drawMesh(wMesh, scratchMatA)
            }
        }
    }

    private fun renderRaceScene(engine: RaceEngine, track: TrackGeometry) {
        val p = engine.player
        val pActiveBranch = if (p.activeBranchId > 0) track.branches.firstOrNull { it.id == p.activeBranchId } else null
        val pSample = if (pActiveBranch != null) track.sampleBranchAtDistance(pActiveBranch, p.branchS) else track.sampleAtDistance(p.lastTrackS)
        val pPos = Vec3(p.worldX, p.worldY, p.worldZ)
        val pFwd = Vec3(sin(p.headingRad), 0f, cos(p.headingRad))
        val pRight = Vec3(-cos(p.headingRad), 0f, sin(p.headingRad))
        val upVec = Vec3(0f, 1f, 0f)

        val inUndergroundBranch = (pActiveBranch?.kind == BranchKind.UNDERGROUND_TUNNEL)
        val inAnyTunnel = pSample.inTunnel || inUndergroundBranch

        // Closer cinematic NFS-style chase camera (OR swooping front finish-line cinematic!)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val speedNorm = (p.speedMs / 75f).coerceIn(0f, 1.35f)
        val baseFov = if (aspect < 1f) 60f else 52f
        val nearPassPunch = engine.nearPassIntensity * 2.2f
        val fov = if (p.finished) {
            if (aspect < 1f) 46f else 40f
        } else {
            baseFov + speedNorm * 8f + (if (p.nitroTimer > 0f) 8f else 0f) + nearPassPunch
        }
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.60f, 960f)

        val desiredCam: Vec3
        val desiredLook: Vec3
        val lerp: Float
        if (p.finished) {
            val ct = engine.finishCinematicTime
            // Swoop from rear (PI rad) -> side -> heroic low front 3/4 view showing front bumper, windshield & driver!
            val angle = if (ct < 1.35f) {
                val u = (ct / 1.35f).coerceIn(0f, 1f)
                val smooth = u * u * (3f - 2f * u)
                PI.toFloat() * (1f - 0.56f * smooth)
            } else if (ct < 3.55f) {
                val u = ((ct - 1.35f) / 2.20f).coerceIn(0f, 1f)
                val smooth = u * u * (3f - 2f * u)
                PI.toFloat() * 0.44f - (PI.toFloat() * 0.62f * smooth)
            } else {
                -0.36f + sin((ct - 3.55f) * 0.55f) * 0.28f
            }
            val orbitDist = if (ct < 1.35f) 6.4f else 5.2f
            val orbitH = if (ct < 1.35f) 2.15f else 1.56f
            desiredCam = pPos + pFwd * (cos(angle) * orbitDist) + pRight * (sin(angle) * orbitDist) + upVec * orbitH
            desiredLook = pPos + pFwd * 0.35f + upVec * 1.12f
            lerp = 0.24f
        } else if (!engine.raceStarted && engine.countdownTimer > 0f) {
            // Pre-race 3-2-1-GO cinematic orbiting camera pan swooping cleanly down behind the player car!
            val cdProgress = (1f - (engine.countdownTimer / 3.2f)).coerceIn(0f, 1f)
            val orbitAngle = (1f - cdProgress) * 1.65f + PI.toFloat()
            val orbitDist = 5.4f + (1f - cdProgress) * 1.8f
            val orbitH = 1.85f + (1f - cdProgress) * 0.95f
            desiredCam = pPos + pFwd * (cos(orbitAngle) * orbitDist) + pRight * (sin(orbitAngle) * orbitDist) + upVec * orbitH
            desiredLook = pPos + pFwd * (3.5f + cdProgress * 10f) + upVec * 1.0f
            lerp = 0.14f
        } else {
            // Closer heroic chase camera so the player clearly sees their car (matching the crisp tunnel framing!)
            val camDistBack = (if (inAnyTunnel) 4.15f else 4.65f) + (if (p.nitroTimer > 0f) 0.55f else 0f)
            val camHeight = (if (inAnyTunnel) 1.56f else 1.82f) + (if (aspect < 1f) 0.22f else 0f)
            desiredCam = pPos - pFwd * camDistBack + upVec * camHeight + pRight * (-p.steeringInput * 0.32f)
            desiredLook = pPos + pFwd * 15f + upVec * (if (inAnyTunnel) 0.88f else 0.94f) + pRight * (p.steeringInput * 0.28f)
            lerp = if (inAnyTunnel) 0.40f else 0.28f
        }

        if ((smoothCamPos - desiredCam).length() > 40f) {
            smoothCamPos = desiredCam
            smoothLookAt = desiredLook
        } else {
            smoothCamPos = smoothCamPos * (1f - lerp) + desiredCam * lerp
            smoothLookAt = smoothLookAt * (1f - lerp) + desiredLook * lerp
        }
        // Prevent chase camera from dipping beneath asphalt, rising above tunnel roof, OR clipping laterally through tunnel portals/walls!
        val nearMainTunnelPortal = track.tunnelZones.any { z ->
            val startS = track.samples.getOrNull(z.startIdx)?.s ?: return@any false
            val endS = track.samples.getOrNull(z.endIdx)?.s ?: return@any false
            kotlin.math.abs(p.lastTrackS - startS) < 14f || kotlin.math.abs(p.lastTrackS - endS) < 14f
        }
        val clampTunnelCam = inAnyTunnel || nearMainTunnelPortal
        val minCamY = pPos.y + 1.25f
        val maxCamY = if (clampTunnelCam && !p.finished) pPos.y + 3.85f else Float.MAX_VALUE
        if (smoothCamPos.y < minCamY || smoothCamPos.y > maxCamY) {
            smoothCamPos = Vec3(smoothCamPos.x, smoothCamPos.y.coerceIn(minCamY, maxCamY), smoothCamPos.z)
        }
        if (clampTunnelCam && !p.finished) {
            val br = if (p.activeBranchId > 0) track.branches.firstOrNull { it.id == p.activeBranchId } else null
            if (br != null) {
                val camProj = track.projectOntoBranch(br, smoothCamPos.x, smoothCamPos.z)
                val maxLat = (br.roadHalfWidth - 0.55f).coerceAtLeast(1.8f)
                if (kotlin.math.abs(camProj.lateralMeters) > maxLat) {
                    val sBr = track.sampleBranchAtDistance(br, camProj.s)
                    val clampedX = sBr.pos.x + sBr.right.x * camProj.lateralMeters.coerceIn(-maxLat, maxLat)
                    val clampedZ = sBr.pos.z + sBr.right.z * camProj.lateralMeters.coerceIn(-maxLat, maxLat)
                    smoothCamPos = Vec3(clampedX, smoothCamPos.y, clampedZ)
                }
            } else {
                val camProj = track.projectOntoTrack(smoothCamPos.x, smoothCamPos.z, p.lastTrackS)
                val maxLat = (track.roadHalfWidth - 0.15f).coerceAtLeast(3.0f)
                if (kotlin.math.abs(camProj.lateralMeters) > maxLat) {
                    val sMain = camProj.sample
                    val clampedX = sMain.pos.x + sMain.right.x * camProj.lateralMeters.coerceIn(-maxLat, maxLat)
                    val clampedZ = sMain.pos.z + sMain.right.z * camProj.lateralMeters.coerceIn(-maxLat, maxLat)
                    smoothCamPos = Vec3(clampedX, smoothCamPos.y, clampedZ)
                }
            }
        }

        val shake = if (p.finished) 0f else (engine.shakeIntensity * 0.45f + engine.nearPassIntensity * 0.055f)
        val sx = if (shake > 0.01f) (Random.nextFloat() - 0.5f) * shake else 0f
        val sy = if (shake > 0.01f) (Random.nextFloat() - 0.5f) * shake else 0f

        // Subtle cinematic cornering camera banking (always keeps horizon clear & readable!)
        val targetCamRoll = if (p.finished) 0f else (-p.steeringInput * 0.042f * speedNorm.coerceIn(0f, 1f))
        smoothCamRoll += (targetCamRoll - smoothCamRoll) * 0.14f
        val camUpX = sin(smoothCamRoll)
        val camUpY = cos(smoothCamRoll)

        Matrix.setLookAtM(
            viewMatrix, 0,
            smoothCamPos.x + sx, smoothCamPos.y + sy, smoothCamPos.z,
            smoothLookAt.x, smoothLookAt.y, smoothLookAt.z,
            camUpX, camUpY, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Full-screen main camera pass
        drawWorldScene(engine, track, smoothCamPos, pFwd, pRight, pSample, collectHudOverlays = !p.finished, showRainDrops = !inAnyTunnel)

        // LIVE REAR-VIEW MIRROR PASS (top center scissored viewport with true optical X-mirror!)
        if (!engine.isPaused && !engine.player.finished && viewportW > 64 && viewportH > 64) {
            val mW = (viewportW * MIRROR_WIDTH_FRAC).toInt().coerceIn(96, viewportW - 24)
            val mH = minOf((mW * MIRROR_HEIGHT_RATIO).toInt(), (viewportH * MIRROR_MAX_HEIGHT_FRAC).toInt()).coerceAtLeast(48)
            val mX = (viewportW - mW) / 2
            val mY = (viewportH - mH - (viewportH * MIRROR_TOP_FRAC).toInt()).coerceIn(0, viewportH - mH)

            val mAspect = mW.toFloat() / mH.toFloat()
            // Narrower vertical FOV (30°) gives true undistorted rear-view mirror proportions!
            Matrix.perspectiveM(projMatrix, 0, 30f, mAspect, 0.60f, 480f)
            // Real car rear-view mirror reflection: flip horizontal X so left stays left!
            projMatrix[0] = -projMatrix[0]

            val mirrorCam = pPos + upVec * 1.95f - pFwd * 2.0f
            val mirrorLook = pPos - pFwd * 38f + upVec * 1.15f
            Matrix.setLookAtM(
                viewMatrix, 0,
                mirrorCam.x, mirrorCam.y, mirrorCam.z,
                mirrorLook.x, mirrorLook.y, mirrorLook.z,
                0f, 1f, 0f
            )
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

            GLES20.glViewport(mX, mY, mW, mH)
            GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
            GLES20.glScissor(mX, mY, mW, mH)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            drawWorldScene(engine, track, mirrorCam, pFwd * -1f, pRight * -1f, pSample, collectHudOverlays = false, showRainDrops = false)

            GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            GLES20.glViewport(0, 0, viewportW, viewportH)
        }
    }

    private fun drawWorldScene(
        engine: RaceEngine,
        track: TrackGeometry,
        camPos: Vec3,
        pFwd: Vec3,
        pRight: Vec3,
        pSample: TrackSample,
        collectHudOverlays: Boolean,
        showRainDrops: Boolean
    ) {
        val p = engine.player
        val weather = engine.config.weatherOverride
        drawSky(track.trackId, camPos, weather)

        GLES20.glUseProgram(litProgram)
        setLighting(track.trackId, camPos, weather)

        // Opaque world geometry pass: keep GL_BLEND OFF and depth writes ON to kill tunnel/bridge transparency bugs!
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDepthMask(true)
        Matrix.setIdentityM(modelMatrix, 0)
        trackMesh?.let { drawMesh(it, modelMatrix) }
        structuresMesh?.let { drawMesh(it, modelMatrix) }
        sceneryMesh?.let { drawMesh(it, modelMatrix) }

        // Take thread-safe snapshots once per frame to prevent ConcurrentModification crashes on pickups/hits!
        val destroyedSnap = engine.destroyedPropsSnapshot()
        val cooldownSnap = engine.spawnCooldownsSnapshot()
        val minesSnap = engine.minesSnapshot()
        val projectilesSnap = engine.projectilesSnapshot()
        val arcBeamsSnap = engine.arcBeamsSnapshot()
        val racersSnap = engine.racersSnapshot()
        val particlesSnap = engine.particlesSnapshot()

        // Draw breakable roadside barrels & traffic cones
        val bMesh = barrelMesh
        val cMesh = coneMesh
        if (bMesh != null && cMesh != null) {
            for (bp in track.breakables) {
                if (destroyedSnap.contains(bp.id)) continue
                val wp = track.worldPos(bp.s, bp.lane, 0.04f)
                if ((wp - camPos).length() > 165f) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
                drawMesh(if (bp.isBarrel) bMesh else cMesh, modelMatrix)
            }
        }

        // Re-enable GL_BLEND for translucent power-up halos, shields, shockwaves, rain & particles
        GLES20.glEnable(GLES20.GL_BLEND)
        val ring = ringMesh
        val unlockedSet = engine.config.unlockedPowerUps
        if (engine.config.eventDef?.noPowerUps != true) {
            for (sp in engine.activeSpawns) {
                if (cooldownSnap.contains(sp.id)) continue
                val wp = track.worldPos(sp.s, sp.lane, 1.55f + sin(timeSec * 3.5f + sp.id) * 0.25f)
                if ((wp - camPos).length() > 175f) continue
                val pMesh = powerUpMeshes[sp.type] ?: continue
                val rgb = hexLongToRgb(sp.type.hexColor)
                val owned = sp.type in unlockedSet
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
                Matrix.rotateM(modelMatrix, 0, timeSec * 115f + sp.id * 35f, 0f, 1f, 0f)
                if (owned) {
                    drawMesh(pMesh, modelMatrix)
                } else {
                    drawMeshTinted(pMesh, modelMatrix, rgb[0] * 0.6f, rgb[1] * 0.6f, rgb[2] * 0.6f, 0.30f)
                }
                if (ring != null) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, wp.x, wp.y - 1.38f, wp.z)
                    Matrix.scaleM(modelMatrix, 0, 1.65f, 1f, 1.65f)
                    drawMeshTinted(ring, modelMatrix, rgb[0], rgb[1], rgb[2], if (owned) 0.78f else 0.22f)
                }
            }
        }

        // Draw blazing rotating red-orange fireball hazard orbs (large, vivid, unmistakable!)
        val mMesh = mineMesh
        val cubeFire = cubeMesh
        if (mMesh != null && ring != null) {
            for (m in minesSnap) {
                val wp = track.worldPos(m.totalDist, m.lateral, 0.25f)
                val isFire = m.type == PowerUpType.MAGMA_TRAP
                val rgb = if (isFire) floatArrayOf(1.0f, 0.34f, 0.04f) else hexLongToRgb(m.type.hexColor)
                val pulse = 1.0f + 0.22f * sin(timeSec * 12f + m.totalDist * 0.1f)
                // Ground glowing lava ring
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y - 0.14f, wp.z)
                Matrix.scaleM(modelMatrix, 0, (if (isFire) 2.55f else 1.95f) * pulse, 1f, (if (isFire) 2.55f else 1.95f) * pulse)
                drawMeshTinted(ring, modelMatrix, rgb[0], rgb[1], rgb[2], 0.96f)
                // Spinning main fireball sphere
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y + (if (isFire) 1.05f + 0.18f * sin(timeSec * 9f) else 0.35f), wp.z)
                if (isFire) {
                    Matrix.rotateM(modelMatrix, 0, timeSec * 220f, 0.35f, 1f, 0.25f)
                    Matrix.scaleM(modelMatrix, 0, 1.48f * pulse, 1.48f * pulse, 1.48f * pulse)
                } else {
                    Matrix.rotateM(modelMatrix, 0, timeSec * 180f, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1.15f, 1.15f, 1.15f)
                }
                drawMesh(mMesh, modelMatrix)
                // Rising glowing fire sparks / orbiting ember specks around MAGMA_TRAP
                if (isFire && cubeFire != null) {
                    for (spIdx in 0 until 6) {
                        val phase = (timeSec * 2.4f + spIdx * 0.166f + m.totalDist * 0.03f) % 1f
                        val ang = timeSec * 5.2f + spIdx * 1.0472f
                        val rad = 0.85f + 0.55f * (1f - phase * 0.3f)
                        val sx = wp.x + cos(ang) * rad
                        val sy = wp.y + 0.35f + phase * 2.55f
                        val sz = wp.z + sin(ang) * rad
                        val sSize = 0.20f * (1f - phase * 0.65f)
                        Matrix.setIdentityM(scratchMatB, 0)
                        Matrix.translateM(scratchMatB, 0, sx, sy, sz)
                        Matrix.rotateM(scratchMatB, 0, timeSec * 360f + spIdx * 45f, 1f, 1f, 0f)
                        Matrix.scaleM(scratchMatB, 0, sSize, sSize, sSize)
                        val sparkG = 0.45f + 0.50f * (1f - phase)
                        drawMeshTinted(cubeFire, scratchMatB, 1.0f, sparkG, 0.08f, (1f - phase) * 0.95f)
                    }
                }
            }
        }

        // Draw terrifying enlarged pulsing PLASMA_LANCE homing bolts (clearly visible in rearview mirror!)
        val mis = missileMesh
        val cube = cubeMesh
        for (pr in projectilesSnap) {
            val s = track.sampleAtDistance(pr.totalDist)
            val wp = s.pos + s.right * (pr.lateral * track.roadHalfWidth) + s.up * 1.25f
            val yawDeg = Math.toDegrees(atan2(s.forward.x, s.forward.z).toDouble()).toFloat()
            val pulse = 1.95f + 0.30f * sin(timeSec * 28f + pr.totalDist * 0.25f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wp.x, wp.y, wp.z)
            Matrix.rotateM(modelMatrix, 0, yawDeg + (if (pr.dirSign < 0f) 180f else 0f), 0f, 1f, 0f)
            if (mis != null) {
                Matrix.scaleM(modelMatrix, 0, pulse, pulse, pulse * 1.25f)
                drawMesh(mis, modelMatrix)
            }
            if (cube != null) {
                val glowW = 0.72f + 0.26f * sin(timeSec * 42f + pr.totalDist)
                Matrix.setIdentityM(scratchMatB, 0)
                Matrix.translateM(scratchMatB, 0, wp.x, wp.y, wp.z)
                Matrix.rotateM(scratchMatB, 0, yawDeg + (if (pr.dirSign < 0f) 180f else 0f), 0f, 1f, 0f)
                Matrix.scaleM(scratchMatB, 0, glowW, glowW, 3.8f)
                drawMeshTinted(cube, scratchMatB, 0.22f, 0.92f, 1.0f, 0.72f)
            }
        }

        // Draw crackling 3D electric arc lightning beams!
        if (cube != null && arcBeamsSnap.isNotEmpty()) {
            drawArcBeams(arcBeamsSnap, cube)
        }

        // Shockwave ring
        if (engine.shockwaveTimer > 0f && ring != null) {
            val t = 1f - (engine.shockwaveTimer / 0.72f).coerceIn(0f, 1f)
            val rad = 3.5f + t * 28f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, engine.shockwavePos.x, engine.shockwavePos.y, engine.shockwavePos.z)
            Matrix.scaleM(modelMatrix, 0, rad, 1f, rad)
            drawMeshTinted(ring, modelMatrix, engine.shockwaveColor[0], engine.shockwaveColor[1], engine.shockwaveColor[2], (1f - t) * 0.92f)
        }

        // Draw all sculpted 3D cars in TRUE WORLD SPACE (1.12x NFS road presence!)
        val reticles = if (collectHudOverlays) ArrayList<TargetReticleHud>() else null
        val rawNameTags = if (collectHudOverlays) ArrayList<Pair<Float, NameTagHud>>() else null
        val targetAhead = if (collectHudOverlays) engine.findTargetAhead(p) else null
        plateDrawsBuffer.clear()
        var plateDrawCount = 0
        for (r in racersSnap) {
            val s = track.sampleAtDistance(r.lastTrackS)
            val wp = Vec3(r.worldX, r.worldY, r.worldZ)
            val yawDeg = Math.toDegrees(r.headingRad.toDouble()).toFloat()

            val frontSteerDeg = -Math.toDegrees(r.steerAngleRad.toDouble()).toFloat().coerceIn(-28f, 28f)
            val driftVisualDeg = -Math.toDegrees((r.driftSlip * 0.55f).toDouble()).toFloat()
            val bankDeg = if (r.activeBranchId > 0) 0f else Math.toDegrees(s.bank.toDouble()).toFloat()
            val dmgRatio = (1f - (r.integrity / r.maxIntegrity)).coerceIn(0f, 1f)
            val dmgIdleShudder = if (dmgRatio > 0.35f) sin(timeSec * (16f + dmgRatio * 18f) + r.worldX) * dmgRatio * 1.6f else 0f
            val wobble = if (r.damageWobble > 0.01f) sin(timeSec * 36f) * r.damageWobble * 3.8f else 0f
            val rollDeg = r.suspRollDeg + (dmgRatio * 3.6f) + dmgIdleShudder + wobble
            val slopePitchDeg = -Math.toDegrees(r.worldPitchRad.toDouble()).toFloat()
            val pitchDeg = slopePitchDeg + r.suspPitchDeg + r.airPitchDeg

            // Tumbling explosive lift/roll animation when wrecked (NO stiff frozen black car!)
            val isWreck = r.wreckTimer > 0f
            var wreckLiftY = 0f
            var wreckRollDeg = 0f
            var wreckYawSpin = 0f
            var wreckPitchDeg = 0f
            if (isWreck) {
                val elapsed = (1.95f - r.wreckTimer).coerceIn(0f, 1.95f)
                val hopT = (elapsed / 0.72f).coerceIn(0f, 1f)
                wreckLiftY = sin(hopT * PI.toFloat()) * 1.45f * (1f - (elapsed / 1.95f) * 0.5f)
                wreckRollDeg = r.wreckSpinSeed * sin((elapsed / 1.3f).coerceIn(0f, 1f) * PI.toFloat()) * 32f
                wreckYawSpin = r.wreckSpinSeed * elapsed * 58f
                wreckPitchDeg = sin(hopT * PI.toFloat()) * -14f
            }

            val dxCam = r.worldX - smoothCamPos.x
            val dzCam = r.worldZ - smoothCamPos.z
            val distCamSq = dxCam * dxCam + dzCam * dzCam
            // Distance culling keeps 30-car grids smooth without dropping visible rivals
            if (!r.isPlayer && distCamSq > 260f * 260f) continue
            val highDetailCar = r.isPlayer || distCamSq < 110f * 110f

            val spec = GameCatalog.carById(r.carModelId)
            val key = "${spec.id}|${r.paintHex}|${r.rimHex}|${r.underglowHex}|${r.liveryIndex}"
            val mesh = carMeshCache.getOrPut(key) {
                MeshBuilder.buildCarMesh(spec.bodyStyle, r.paintHex, r.rimHex, r.underglowHex, r.liveryIndex, includeWheels = false, includeDriver = true)
            }

            Matrix.setIdentityM(modelMatrix, 0)
            // +0.16f suspension clearance + airOffsetY + landing squash + progressive realistic crash deformation!
            val bounceSquash = 1f - r.landingBounce * 0.10f
            val deform = r.damageDeform.coerceIn(0f, 1f)
            val deformLen = 1f - deform * 0.14f
            val deformWid = 1f + deform * 0.08f
            val deformH = 1f - deform * 0.07f
            val bentYaw = if (deform > 0.25f) (if (r.id.hashCode() % 2 == 0) 1f else -1f) * deform * 3.8f else 0f
            Matrix.translateM(modelMatrix, 0, wp.x, wp.y + 0.16f + wreckLiftY, wp.z)
            Matrix.rotateM(modelMatrix, 0, yawDeg + driftVisualDeg + wreckYawSpin + bentYaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, -bankDeg + rollDeg + wreckRollDeg, 0f, 0f, 1f)
            Matrix.rotateM(modelMatrix, 0, pitchDeg + wreckPitchDeg, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 1.18f * deformWid, 1.18f * bounceSquash * deformH, 1.18f * deformLen)

            System.arraycopy(modelMatrix, 0, carTransformMat, 0, 16)
            GLES20.glDisable(GLES20.GL_BLEND)
            if (isWreck) {
                // Flickering warm firelight tint keeps car visible inside flames (never flat dead black!)
                val flicker = 0.76f + 0.24f * sin(timeSec * 34f + r.worldX)
                drawMeshTinted(mesh, carTransformMat, (0.95f * flicker).coerceAtMost(1f), (0.50f * flicker).coerceAtMost(1f), 0.24f, 0.96f)
            } else {
                drawMesh(mesh, carTransformMat)
                // Dark torn-door recess markers & detached flying door panels for progressive damage realism!
                if (cube != null && (r.leftDoorDetached || r.rightDoorDetached)) {
                    val rgbBody = hexLongToRgb(r.paintHex.removePrefix("#").toLongOrNull(16) ?: 0x00E5FFL)
                    if (r.leftDoorDetached) {
                        Matrix.setIdentityM(scratchMatB, 0)
                        Matrix.translateM(scratchMatB, 0, -0.96f, 0.62f, 0.05f)
                        Matrix.scaleM(scratchMatB, 0, 0.06f, 0.52f, 1.25f)
                        Matrix.multiplyMM(scratchMatA, 0, carTransformMat, 0, scratchMatB, 0)
                        drawMeshTinted(cube, scratchMatA, 0.08f, 0.08f, 0.11f, 1f)
                        val ageS = ((engine.elapsedMs - r.leftDoorDetachedAtMs) / 1000f).coerceIn(0f, 3f)
                        if (ageS < 2.2f) {
                            Matrix.setIdentityM(scratchMatB, 0)
                            Matrix.translateM(scratchMatB, 0, -1.2f - ageS * 4.2f, 0.65f + kotlin.math.abs(sin(ageS * 6f)) * 1.1f, -ageS * 7.5f)
                            Matrix.rotateM(scratchMatB, 0, ageS * 310f, 1f, 0.6f, 0.4f)
                            Matrix.scaleM(scratchMatB, 0, 0.08f, 0.52f, 1.20f)
                            Matrix.multiplyMM(scratchMatA, 0, carTransformMat, 0, scratchMatB, 0)
                            drawMeshTinted(cube, scratchMatA, rgbBody[0], rgbBody[1], rgbBody[2], 1f)
                        }
                    }
                    if (r.rightDoorDetached) {
                        Matrix.setIdentityM(scratchMatB, 0)
                        Matrix.translateM(scratchMatB, 0, 0.96f, 0.62f, 0.05f)
                        Matrix.scaleM(scratchMatB, 0, 0.06f, 0.52f, 1.25f)
                        Matrix.multiplyMM(scratchMatA, 0, carTransformMat, 0, scratchMatB, 0)
                        drawMeshTinted(cube, scratchMatA, 0.08f, 0.08f, 0.11f, 1f)
                        val ageS = ((engine.elapsedMs - r.rightDoorDetachedAtMs) / 1000f).coerceIn(0f, 3f)
                        if (ageS < 2.2f) {
                            Matrix.setIdentityM(scratchMatB, 0)
                            Matrix.translateM(scratchMatB, 0, 1.2f + ageS * 4.2f, 0.65f + kotlin.math.abs(sin(ageS * 6f)) * 1.1f, -ageS * 7.5f)
                            Matrix.rotateM(scratchMatB, 0, -ageS * 290f, 1f, -0.5f, 0.5f)
                            Matrix.scaleM(scratchMatB, 0, 0.08f, 0.52f, 1.20f)
                            Matrix.multiplyMM(scratchMatA, 0, carTransformMat, 0, scratchMatB, 0)
                            drawMeshTinted(cube, scratchMatA, rgbBody[0], rgbBody[1], rgbBody[2], 1f)
                        }
                    }
                }
                if (plateTexId != 0 && plateDrawCount < plateDrawPool.size) {
                    Matrix.setIdentityM(scratchMatB, 0)
                    Matrix.translateM(scratchMatB, 0, 0f, 0.50f, -2.36f)
                    Matrix.rotateM(scratchMatB, 0, 180f, 0f, 1f, 0f)
                    Matrix.scaleM(scratchMatB, 0, 0.88f, 0.24f, 1f)
                    val dst = plateDrawPool[plateDrawCount++]
                    Matrix.multiplyMM(dst, 0, carTransformMat, 0, scratchMatB, 0)
                    plateDrawsBuffer.add(dst)
                }
            }
            if (highDetailCar) {
                drawCarWheels(spec.bodyStyle, r.rimHex, carTransformMat, spinRad = r.wheelSpinRad, steerDeg = frontSteerDeg)
                if (!isWreck && r.liveryIndex > 0) {
                    drawCarTattoos(carTransformMat, spec.bodyStyle, r.liveryIndex)
                }
                // Dynamic glowing brake lights
                if (r.brakingNow && cube != null && !isWreck) {
                    Matrix.setIdentityM(scratchMatB, 0)
                    Matrix.translateM(scratchMatB, 0, 0f, 0.72f, -2.30f)
                    Matrix.scaleM(scratchMatB, 0, 1.72f, 0.14f, 0.10f)
                    Matrix.multiplyMM(scratchMatA, 0, carTransformMat, 0, scratchMatB, 0)
                    drawMeshTinted(cube, scratchMatA, 1f, 0.08f, 0.12f, 0.96f)
                }
            }
            GLES20.glEnable(GLES20.GL_BLEND)

            // Large oval crackling electric shield dome or golden Hyper Surge ram aura
            if ((r.shieldTimer > 0f || r.nitroTimer > 0f) && shieldMesh != null && !isWreck) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, wp.x, wp.y + 0.16f, wp.z)
                val spinSpeed = if (r.nitroTimer > 0f) 110f else 68f
                Matrix.rotateM(modelMatrix, 0, yawDeg + timeSec * spinSpeed, 0f, 1f, 0f)
                if (r.nitroTimer > 0f) {
                    drawMeshTinted(shieldMesh!!, modelMatrix, 1.0f, 0.88f, 0.16f, 0.34f)
                } else {
                    val crackle = 0.78f + 0.22f * sin(timeSec * 28f + r.worldX)
                    drawMeshTinted(shieldMesh!!, modelMatrix, 0.22f * crackle, 0.90f, 1.0f, 0.32f + 0.12f * crackle)
                }
            }

            // Target reticle & overhead pseudo labels (with rivals' held weapon badges!)
            if (collectHudOverlays) {
                if (!r.isPlayer && r.id == targetAhead?.id) {
                    val distM = (r.totalDistance - p.totalDistance).toInt()
                    if (distM in 6..135) {
                        val screenPt = projectToScreen(wp + Vec3(0f, 1.8f, 0f))
                        if (screenPt != null) {
                            reticles?.add(TargetReticleHud(screenPt.first, screenPt.second, distM, r.name))
                        }
                    }
                }
                val distFromCam = (wp - camPos).length()
                if (r.isPlayer || distFromCam < 110f) {
                    val roofPt = projectToScreen(wp + Vec3(0f, if (r.isPlayer) 1.48f else 1.58f, 0f))
                    if (roofPt != null) {
                        val heldColors = if (r.isPlayer) {
                            engine.slots.take(3).map { it.type.hexColor }
                        } else {
                            r.aiSlots.take(3).map { it.type.hexColor }
                        }
                        val held = if (!r.isPlayer) r.aiSlots.firstOrNull()?.type else null
                        rawNameTags?.add(
                            distFromCam to NameTagHud(
                                screenX = roofPt.first,
                                screenY = roofPt.second,
                                name = r.name,
                                isPlayer = r.isPlayer,
                                isRemote = r.isRemoteOnline,
                                weaponShort = held?.shortLabel,
                                weaponColorHex = held?.hexColor ?: 0xFF00E5FF,
                                weaponColors = heldColors
                            )
                        )
                    }
                }
            }
        }
        // Render textured "APEX BLITZ" rear plates + NFG logo billboards
        drawTexturedQuads(plateDrawsBuffer, camPos)

        if (collectHudOverlays) {
            engine.latestReticles = reticles ?: emptyList()
            // Cap to player + closest 2 rivals ahead and vertically separate overlapping tags
            val playerTag = rawNameTags?.firstOrNull { it.second.isPlayer }?.second
            val rivalTags = rawNameTags
                ?.filter { !it.second.isPlayer }
                ?.sortedBy { it.first }
                ?.take(2)
                ?.map { it.second }
                ?: emptyList()
            val placed = ArrayList<NameTagHud>()
            if (playerTag != null) placed.add(playerTag)
            for (tag in rivalTags) {
                var adjY = tag.screenY
                var iter = 0
                while (iter < 4 && placed.any { kotlin.math.abs(it.screenX - tag.screenX) < 0.14f && kotlin.math.abs(it.screenY - adjY) < 0.055f }) {
                    adjY -= 0.058f
                    iter++
                }
                placed.add(tag.copy(screenY = adjY.coerceIn(0.16f, 0.84f)))
            }
            engine.latestNameTags = placed
        }

        // 3D Rain streaks & alpine falling snowflakes (Screenshot 5!)
        if (showRainDrops && !pSample.inTunnel && cube != null) {
            val showRain = if (weather == TimeOfDayWeather.AUTO) track.trackId.hasRain else weather.isRain
            val showSnow = ((track.trackId == TrackId.REDLINE_GORGE || track.trackId == TrackId.ALPINE_SNOW) && !weather.isRain)
            if (showSnow) {
                for (i in 0 until 72) {
                    val seed = i * 19.7f
                    val fall = ((timeSec * 4.5f + seed) % 14f)
                    val lat = ((sin(seed * 1.7f + timeSec * 0.4f)) * 16f)
                    val ahead = 4f + ((i * 7.3f) % 28f)
                    val rp = camPos + pFwd * ahead + pRight * lat + Vec3(0f, 10f - fall, 0f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, rp.x, rp.y, rp.z)
                    Matrix.scaleM(modelMatrix, 0, 0.14f, 0.14f, 0.14f)
                    drawMeshTinted(cube, modelMatrix, 0.96f, 0.98f, 1.0f, 0.85f)
                }
            } else if (showRain) {
                val drops = if (weather == TimeOfDayWeather.STORM) 64 else 40
                for (i in 0 until drops) {
                    val lat = (Random.nextFloat() - 0.5f) * 28f
                    val ahead = 4f + Random.nextFloat() * 28f
                    val rp = camPos + pFwd * ahead + pRight * lat + Vec3(0f, (Random.nextFloat() - 0.15f) * 14f, 0f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, rp.x, rp.y, rp.z)
                    Matrix.scaleM(modelMatrix, 0, 0.03f, 1.25f, 0.03f)
                    drawMeshTinted(cube, modelMatrix, 0.65f, 0.85f, 1.0f, 0.36f)
                }
            }
        }

        // Soft camera-facing radial billboard fire, smoke plumes & sparks!
        drawBillboardParticles(racersSnap, particlesSnap)
    }

    /** Renders crackling jagged 3D lightning bolts between attackers and zapped rivals. */
    private fun drawArcBeams(beams: List<ArcBeamEntity>, cube: GlMesh) {
        val segs = 6
        for (ab in beams) {
            val alpha = (ab.life / ab.maxLife).coerceIn(0f, 1f)
            val dx = ab.x2 - ab.x1
            val dy = ab.y2 - ab.y1
            val dz = ab.z2 - ab.z1
            var prevX = ab.x1
            var prevY = ab.y1
            var prevZ = ab.z1
            for (i in 1..segs) {
                val t = i.toFloat() / segs
                val jitter = if (i < segs) 0.95f else 0f
                val nx = ab.x1 + dx * t + (Random.nextFloat() - 0.5f) * jitter
                val ny = ab.y1 + dy * t + (Random.nextFloat() - 0.5f) * jitter * 0.7f
                val nz = ab.z1 + dz * t + (Random.nextFloat() - 0.5f) * jitter
                val mx = (prevX + nx) * 0.5f
                val my = (prevY + ny) * 0.5f
                val mz = (prevZ + nz) * 0.5f
                val sdx = nx - prevX
                val sdy = ny - prevY
                val sdz = nz - prevZ
                val len = kotlin.math.sqrt(sdx * sdx + sdy * sdy + sdz * sdz).coerceAtLeast(0.1f)
                val yawDeg = Math.toDegrees(atan2(sdx.toDouble(), sdz.toDouble())).toFloat()
                val flatLen = kotlin.math.sqrt(sdx * sdx + sdz * sdz).coerceAtLeast(0.001f)
                val pitchDeg = -Math.toDegrees(atan2(sdy.toDouble(), flatLen.toDouble())).toFloat()

                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, mx, my, mz)
                Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.24f, 0.24f, len * 1.08f)
                drawMeshTinted(cube, modelMatrix, ab.r, ab.g, ab.b, alpha * 0.95f)
                Matrix.scaleM(modelMatrix, 0, 0.45f, 0.45f, 1.02f)
                drawMeshTinted(cube, modelMatrix, 1f, 1f, 1f, alpha)

                prevX = nx; prevY = ny; prevZ = nz
            }
        }
    }

    private fun drawBillboardParticles(racers: List<RacerEntity>, particles: List<ParticleEntity>) {
        val buf = quadBuf ?: return
        val hasSpeedFx = racers.any { it.nitroTimer > 0f || it.speedMs >= 28f }
        val hasDrift = racers.any { (kotlin.math.abs(it.driftSlip) >= 0.12f || it.brakingNow) && it.speedMs >= 12f }
        val hasCrash = racers.any { it.wreckTimer > 0f || it.damageWobble > 0.08f }
        if (particles.isEmpty() && !hasSpeedFx && !hasDrift && !hasCrash) return

        // Camera basis vectors extracted from row-major viewMatrix (OpenGL column-major storage)
        val camRightX = viewMatrix[0]; val camRightY = viewMatrix[4]; val camRightZ = viewMatrix[8]
        val camUpX = viewMatrix[1]; val camUpY = viewMatrix[5]; val camUpZ = viewMatrix[9]
        val camFwdX = viewMatrix[2]; val camFwdY = viewMatrix[6]; val camFwdZ = viewMatrix[10]

        GLES20.glUseProgram(particleProgram)
        GLES20.glDepthMask(false)

        buf.position(0)
        GLES20.glEnableVertexAttribArray(pPos)
        GLES20.glVertexAttribPointer(pPos, 3, GLES20.GL_FLOAT, false, 20, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(pUV)
        GLES20.glVertexAttribPointer(pUV, 2, GLES20.GL_FLOAT, false, 20, buf)

        fun renderOne(x: Float, y: Float, z: Float, sx: Float, sy: Float, r: Float, g: Float, b: Float, a: Float, kind: Float) {
            billMat[0] = camRightX * sx; billMat[1] = camRightY * sx; billMat[2] = camRightZ * sx; billMat[3] = 0f
            billMat[4] = camUpX * sy;    billMat[5] = camUpY * sy;    billMat[6] = camUpZ * sy;    billMat[7] = 0f
            billMat[8] = camFwdX;        billMat[9] = camFwdY;        billMat[10] = camFwdZ;       billMat[11] = 0f
            billMat[12] = x;             billMat[13] = y;             billMat[14] = z;             billMat[15] = 1f
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, billMat, 0)
            GLES20.glUniformMatrix4fv(pMVP, 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(pColor, r, g, b, a)
            GLES20.glUniform1f(pKind, kind)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        }

        // Pass 1: Soft translucent wispy smoke (normal alpha blending)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        for (pt in particles) {
            if (pt.kind != 0) continue
            val t = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val fade = t * (1f - (1f - t) * 0.4f)
            renderOne(pt.x, pt.y, pt.z, pt.size, pt.size, pt.r, pt.g, pt.b, pt.alpha * fade, 0f)
        }
        // DRIFT SMOKE: TWO REAR TIRES
        for (r in racers) {
            val drift = kotlin.math.abs(r.driftSlip)
            val braking = r.brakingNow
            if (r.speedMs < 12f || (drift < 0.12f && !braking)) continue
            val fx = sin(r.headingRad)
            val fz = cos(r.headingRad)
            val rx = -cos(r.headingRad)
            val rz = sin(r.headingRad)
            val driftPower = ((drift - 0.10f) / 0.55f).coerceIn(0f, 1f)
            val brakePower = if (braking) 0.45f else 0f
            val smokePower = (driftPower + brakePower).coerceIn(0f, 1f)
            if (smokePower < 0.08f) continue
            val driftDirection = if (r.driftSlip >= 0f) 1f else -1f
            for (side in listOf(-1f, 1f)) {
                val tireX = r.worldX - fx * 1.20f + rx * side * 0.72f
                val tireY = r.worldY + 0.16f
                val tireZ = r.worldZ - fz * 1.20f + rz * side * 0.72f
                for (i in 0 until 2) {
                    val age = i.toFloat()
                    val spread = driftDirection * (0.35f + age * 0.45f)
                    val px = tireX - fx * (0.35f + age * 0.75f) + rx * spread
                    val py = tireY + 0.25f + age * 0.20f
                    val pz = tireZ - fz * (0.35f + age * 0.75f) + rz * spread
                    val pulse = 0.82f + 0.18f * sin(timeSec * 9f + age + side)
                    val size = (0.42f + age * 0.22f) * (0.75f + smokePower * 0.65f)
                    renderOne(
                        px, py, pz,
                        size, size * 0.78f,
                        0.58f, 0.61f, 0.66f,
                        smokePower * pulse * 0.34f,
                        0f
                    )
                }
            }
        }

        // Pass 2: Additive glow for embers, nitro plumes & thin bright metal spark streaks
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        // Blazing dual electric-blue & amber exhaust nitro jet flames
        for (r in racers) {
            if (r.nitroTimer <= 0f && r.speedMs < 24f) continue
            val isNitro = r.nitroTimer > 0f
            if (!isNitro && !r.isPlayer && r.speedMs < 36f) continue
            val fx = sin(r.headingRad); val fz = cos(r.headingRad)
            val rx = -cos(r.headingRad); val rz = sin(r.headingRad)
            val scale = if (isNitro) 1.0f else 0.45f
            for (ex in listOf(-0.50f, 0.50f)) {
                val base = Vec3(r.worldX - fx * 2.75f + rx * ex, r.worldY + 0.44f, r.worldZ - fz * 2.75f + rz * ex)
                val sz = (0.58f + Random.nextFloat() * 0.30f) * scale
                if (isNitro) {
                    renderOne(base.x, base.y, base.z, sz * 1.15f, sz * 0.82f, 0.14f, 0.72f, 1.0f, 0.95f, 1f)
                    renderOne(base.x - fx * 0.48f, base.y, base.z - fz * 0.48f, sz * 1.38f, sz * 0.92f, 0.52f, 0.28f, 1.0f, 0.72f, 1f)
                    renderOne(base.x - fx * 0.86f, base.y, base.z - fz * 0.86f, sz * 0.92f, sz * 0.65f, 1.0f, 0.54f, 0.12f, 0.68f, 1f)
                } else if (Random.nextFloat() < 0.22f) {
                    renderOne(base.x, base.y, base.z, sz * 0.85f, sz * 0.65f, 1.0f, 0.58f, 0.14f, 0.75f, 1f)
                }
            }
        }
        // APEX BLITZ — HIGH SPEED VISUAL FX
        // Electric speed trails, nitro energy pulses and racing streaks.
        for (r in racers) {
            if (r.speedMs < 28f && r.nitroTimer <= 0f) continue
            val isNitro = r.nitroTimer > 0f
            val speedFactor = ((r.speedMs - 22f) / 55f).coerceIn(0f, 1f)
            val power = if (isNitro) 1.0f else speedFactor * 0.55f
            val fx = sin(r.headingRad)
            val fz = cos(r.headingRad)
            val rx = -cos(r.headingRad)
            val rz = sin(r.headingRad)
            // Long glowing trails behind both rear sides
            for (side in listOf(-1f, 1f)) {
                val sideX = rx * side * 0.48f
                val sideZ = rz * side * 0.48f
                for (i in 0 until 3) {
                    val distance = 3.0f + i * 1.15f
                    val fade = (1f - i * 0.25f) * power
                    val pulse = 0.82f + 0.18f * sin(timeSec * 18f + i * 2f + side)
                    val tx = r.worldX - fx * distance + sideX
                    val ty = r.worldY + 0.36f + sin(timeSec * 12f + i) * 0.045f
                    val tz = r.worldZ - fz * distance + sideZ
                    if (isNitro) {
                        renderOne(
                            tx, ty, tz,
                            0.22f + power * 0.16f,
                            0.13f + power * 0.10f,
                            0.08f, 0.66f, 1.0f,
                            fade * pulse * 0.68f, 1f
                        )
                    } else {
                        renderOne(
                            tx, ty, tz,
                            0.12f + speedFactor * 0.10f,
                            0.07f + speedFactor * 0.06f,
                            0.22f, 0.48f, 1.0f,
                            fade * pulse * 0.38f, 1f
                        )
                    }
                }
            }
            // Electric nitro energy pulses around the rear of the car
            if (isNitro) {
                val pulse = 0.72f + 0.28f * sin(timeSec * 24f + r.worldX)
                for (i in 0 until 5) {
                    val spread = (i - 2).toFloat() * 0.24f
                    val px = r.worldX - fx * (2.3f + i * 0.16f) + rx * spread
                    val py = r.worldY + 0.48f + sin(timeSec * 20f + i) * 0.12f
                    val pz = r.worldZ - fz * (2.3f + i * 0.16f) + rz * spread
                    renderOne(
                        px, py, pz,
                        0.34f + pulse * 0.12f,
                        0.24f + pulse * 0.10f,
                        0.12f, 0.78f, 1.0f,
                        0.52f * pulse, 1f
                    )
                }
            }
            // Fast metallic sparks close to the road
            if (speedFactor > 0.55f && Random.nextFloat() < 0.28f) {
                val sx = r.worldX - fx * 1.7f + rx * (Random.nextFloat() - 0.5f) * 1.8f
                val sy = r.worldY + 0.12f
                val sz = r.worldZ - fz * 1.7f + rz * (Random.nextFloat() - 0.5f) * 1.8f
                renderOne(
                    sx, sy, sz,
                    0.20f, 0.055f,
                    1.0f, 0.72f, 0.22f,
                    0.72f * speedFactor, 2f
                )
            }
        }
        // PROGRESSIVE VISUAL DAMAGE (smoke -> dark smoke -> flames + heavy sparks) & WRECK FX
        for (r in racers) {
            val dmgRatio = (1f - (r.integrity / r.maxIntegrity)).coerceIn(0f, 1f)
            if (r.wreckTimer <= 0f && r.damageWobble <= 0.08f && dmgRatio < 0.25f) continue
            val fx = sin(r.headingRad)
            val fz = cos(r.headingRad)
            val rx = -cos(r.headingRad)
            val rz = sin(r.headingRad)
            val wreckPower = (r.wreckTimer / 2.5f).coerceIn(0f, 1f)
            val damagePower = maxOf(r.damageWobble.coerceIn(0f, 1f), dmgRatio)
            val power = maxOf(wreckPower, damagePower)

            // Sparks on fresh impacts or heavy body damage
            if ((r.damageWobble > 0.08f || dmgRatio > 0.55f || r.wreckTimer > 0f) && Random.nextFloat() < (0.45f + power * 0.42f)) {
                val side = if (Random.nextBoolean()) 1f else -1f
                val forward = Random.nextFloat() * 2.4f - 0.8f
                val lateral = side * (0.45f + Random.nextFloat() * 0.75f)
                val sx = r.worldX + fx * forward + rx * lateral
                val sy = r.worldY + 0.30f + Random.nextFloat() * 0.65f
                val sz = r.worldZ + fz * forward + rz * lateral
                renderOne(
                    sx, sy, sz,
                    0.12f + power * 0.14f,
                    0.045f + power * 0.055f,
                    1.0f, 0.62f, 0.16f,
                    0.65f + power * 0.30f,
                    2f
                )
            }

            // Stage 1: light hood smoke (> 25% damage) -> Stage 2: thick dark smoke (> 50% damage)
            if (dmgRatio >= 0.25f || r.wreckTimer > 0f) {
                val hoodX = r.worldX + fx * 1.15f + rx * (sin(timeSec * 6f + r.worldX) * 0.16f)
                val hoodZ = r.worldZ + fz * 1.15f + rz * (sin(timeSec * 6f + r.worldZ) * 0.16f)
                val smokePulse = 0.65f + 0.35f * sin(timeSec * 7f + r.worldX)
                val smokeLum = when {
                    r.wreckTimer > 0f || dmgRatio >= 0.68f -> 0.14f
                    dmgRatio >= 0.48f -> 0.30f
                    else -> 0.68f
                }
                val smokeSize = 0.28f + dmgRatio * 0.56f + wreckPower * 0.36f
                renderOne(
                    hoodX,
                    r.worldY + 0.96f + smokePulse * 0.24f,
                    hoodZ,
                    smokeSize,
                    smokeSize * 1.25f,
                    smokeLum, smokeLum, smokeLum + 0.02f,
                    (0.24f + dmgRatio * 0.38f + wreckPower * 0.28f).coerceAtMost(0.76f) * smokePulse,
                    0f
                )
            }

            // Stage 3: bright flickering engine flames (> 72% damage or wrecked!)
            if (dmgRatio >= 0.72f || r.wreckTimer > 0f) {
                val flamePower = maxOf(wreckPower, ((dmgRatio - 0.65f) / 0.35f).coerceIn(0f, 1f))
                val hoodX = r.worldX + fx * 1.20f
                val hoodZ = r.worldZ + fz * 1.20f
                val flick = 0.75f + 0.25f * sin(timeSec * 28f + r.worldX)
                renderOne(
                    hoodX,
                    r.worldY + 0.86f + Random.nextFloat() * 0.24f,
                    hoodZ,
                    0.26f + flamePower * 0.30f,
                    0.34f + flamePower * 0.36f,
                    1.0f, 0.44f + flick * 0.28f, 0.06f,
                    (0.58f + flamePower * 0.34f) * flick,
                    1f
                )
            }
        }
        for (pt in particles) {
            if (pt.kind == 0) continue
            val t = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            if (pt.kind == 2) {
                renderOne(pt.x, pt.y, pt.z, pt.size * 2.8f, pt.size * 0.75f, pt.r, pt.g, pt.b, pt.alpha * t, 2f)
            } else {
                renderOne(pt.x, pt.y, pt.z, pt.size, pt.size, pt.r, pt.g, pt.b, pt.alpha * t, 1f)
            }
        }

        GLES20.glDisableVertexAttribArray(pPos)
        GLES20.glDisableVertexAttribArray(pUV)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    private fun drawSky(trackId: TrackId, camPos: Vec3, weather: TimeOfDayWeather = TimeOfDayWeather.AUTO) {
        val buf = skyBuf ?: return
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProgram)

        val (zenith, horizon, glow) = when (weather) {
            TimeOfDayWeather.DAY -> Triple(floatArrayOf(0.11f, 0.42f, 0.90f), floatArrayOf(0.68f, 0.84f, 0.98f), floatArrayOf(1.0f, 0.97f, 0.88f))
            TimeOfDayWeather.DAWN -> Triple(floatArrayOf(0.18f, 0.28f, 0.62f), floatArrayOf(0.76f, 0.66f, 0.80f), floatArrayOf(1.0f, 0.78f, 0.56f))
            TimeOfDayWeather.DUSK -> Triple(floatArrayOf(0.08f, 0.12f, 0.34f), floatArrayOf(0.32f, 0.34f, 0.56f), floatArrayOf(1.0f, 0.60f, 0.34f))
            TimeOfDayWeather.NIGHT -> Triple(floatArrayOf(0.01f, 0.03f, 0.11f), floatArrayOf(0.06f, 0.12f, 0.26f), floatArrayOf(0.24f, 0.78f, 1.0f))
            TimeOfDayWeather.RAIN -> Triple(floatArrayOf(0.14f, 0.20f, 0.28f), floatArrayOf(0.34f, 0.42f, 0.52f), floatArrayOf(0.72f, 0.84f, 0.96f))
            TimeOfDayWeather.STORM -> Triple(floatArrayOf(0.04f, 0.07f, 0.14f), floatArrayOf(0.14f, 0.20f, 0.30f), floatArrayOf(0.45f, 0.72f, 1.0f))
            TimeOfDayWeather.AUTO -> when (trackId) {
                TrackId.NEON_BAY -> Triple(floatArrayOf(0.06f, 0.42f, 0.94f), floatArrayOf(0.66f, 0.88f, 1.0f), floatArrayOf(1.0f, 0.96f, 0.86f))       // Crisp sunny coastal blue (Screenshot 1!)
                TrackId.HIGHWAY_SIERRA -> Triple(floatArrayOf(0.09f, 0.46f, 0.96f), floatArrayOf(0.72f, 0.88f, 1.0f), floatArrayOf(1.0f, 0.96f, 0.82f)) // Bright sunny Sierra highway (215747!)
                TrackId.CANYON_RUN -> Triple(floatArrayOf(0.18f, 0.48f, 0.88f), floatArrayOf(0.84f, 0.74f, 0.66f), floatArrayOf(1.0f, 0.82f, 0.56f))     // Sunlit red-rock canyon
                TrackId.MIDNIGHT_DOCKS -> Triple(floatArrayOf(0.02f, 0.04f, 0.14f), floatArrayOf(0.08f, 0.13f, 0.28f), floatArrayOf(0.22f, 0.72f, 1.0f)) // True illuminated night city!
                TrackId.CONTAINER_PORT -> Triple(floatArrayOf(0.14f, 0.34f, 0.62f), floatArrayOf(0.76f, 0.72f, 0.66f), floatArrayOf(1.0f, 0.82f, 0.54f)) // Crisp coastal industrial port golden hour
                TrackId.REDLINE_GORGE -> Triple(floatArrayOf(0.14f, 0.46f, 0.88f), floatArrayOf(0.82f, 0.92f, 1.0f), floatArrayOf(1.0f, 0.98f, 0.94f))
                TrackId.ALPINE_SNOW -> Triple(floatArrayOf(0.12f, 0.48f, 0.94f), floatArrayOf(0.88f, 0.94f, 1.0f), floatArrayOf(1.0f, 0.99f, 0.98f))   // Crisp alpine winter daylight (215731!)
                TrackId.METRO_TUNNEL -> Triple(floatArrayOf(0.01f, 0.03f, 0.10f), floatArrayOf(0.05f, 0.10f, 0.22f), floatArrayOf(0.0f, 0.90f, 1.0f))
                TrackId.SKY_BRIDGE -> Triple(floatArrayOf(0.08f, 0.46f, 0.92f), floatArrayOf(0.68f, 0.86f, 1.0f), floatArrayOf(1.0f, 0.92f, 0.76f))
                TrackId.SOLAR_DESERT -> Triple(floatArrayOf(0.28f, 0.42f, 0.72f), floatArrayOf(0.98f, 0.70f, 0.46f), floatArrayOf(1.0f, 0.84f, 0.48f))   // Vibrant golden sunset highway
                TrackId.SUNSET_SUBURBS -> Triple(floatArrayOf(0.24f, 0.44f, 0.86f), floatArrayOf(0.92f, 0.82f, 0.76f), floatArrayOf(1.0f, 0.88f, 0.68f)) // Bright residential sunny-afternoon (215817!)
                TrackId.STORM_COAST -> Triple(floatArrayOf(0.14f, 0.20f, 0.32f), floatArrayOf(0.36f, 0.44f, 0.56f), floatArrayOf(0.72f, 0.86f, 1.0f))
                TrackId.SAKURA_PASS -> Triple(floatArrayOf(0.18f, 0.40f, 0.78f), floatArrayOf(0.76f, 0.84f, 0.94f), floatArrayOf(1.0f, 0.88f, 0.78f))    // Crisp mountain dawn with soft sunrise warmth (zero pink wash!)
                TrackId.EMERALD_JUNGLE -> Triple(floatArrayOf(0.10f, 0.48f, 0.62f), floatArrayOf(0.68f, 0.90f, 0.84f), floatArrayOf(1.0f, 0.96f, 0.78f)) // Humid sunlit tropical canopy sky
                TrackId.REDWOOD_FOREST -> Triple(floatArrayOf(0.14f, 0.44f, 0.74f), floatArrayOf(0.74f, 0.88f, 0.80f), floatArrayOf(1.0f, 0.94f, 0.74f)) // Sunlit misty evergreen forest
                TrackId.CORAL_BEACH -> Triple(floatArrayOf(0.05f, 0.50f, 0.98f), floatArrayOf(0.62f, 0.92f, 0.98f), floatArrayOf(1.0f, 0.97f, 0.82f))    // Vivid sunny tropical beach sky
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
            TimeOfDayWeather.DAY -> floatArrayOf(0.68f, 0.82f, 0.96f)
            TimeOfDayWeather.DAWN -> floatArrayOf(0.56f, 0.56f, 0.72f)
            TimeOfDayWeather.DUSK -> floatArrayOf(0.24f, 0.26f, 0.44f)
            TimeOfDayWeather.NIGHT -> floatArrayOf(0.05f, 0.10f, 0.22f)
            TimeOfDayWeather.RAIN -> floatArrayOf(0.28f, 0.36f, 0.46f)
            TimeOfDayWeather.STORM -> floatArrayOf(0.11f, 0.16f, 0.26f)
            TimeOfDayWeather.AUTO -> when (trackId) {
                TrackId.NEON_BAY -> floatArrayOf(0.66f, 0.86f, 0.98f)
                TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.72f, 0.86f, 0.98f)
                TrackId.CANYON_RUN -> floatArrayOf(0.80f, 0.72f, 0.66f)
                TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.06f, 0.10f, 0.22f)
                TrackId.CONTAINER_PORT -> floatArrayOf(0.72f, 0.70f, 0.68f)
                TrackId.REDLINE_GORGE -> floatArrayOf(0.78f, 0.88f, 0.98f)
                TrackId.ALPINE_SNOW -> floatArrayOf(0.86f, 0.92f, 0.98f)
                TrackId.METRO_TUNNEL -> floatArrayOf(0.05f, 0.09f, 0.20f)
                TrackId.SKY_BRIDGE -> floatArrayOf(0.66f, 0.84f, 0.98f)
                TrackId.SOLAR_DESERT -> floatArrayOf(0.92f, 0.68f, 0.46f)
                TrackId.SUNSET_SUBURBS -> floatArrayOf(0.84f, 0.78f, 0.76f)
                TrackId.STORM_COAST -> floatArrayOf(0.32f, 0.40f, 0.52f)
                TrackId.SAKURA_PASS -> floatArrayOf(0.74f, 0.82f, 0.90f)
                TrackId.EMERALD_JUNGLE -> floatArrayOf(0.56f, 0.78f, 0.72f)
                TrackId.REDWOOD_FOREST -> floatArrayOf(0.68f, 0.82f, 0.74f)
                TrackId.CORAL_BEACH -> floatArrayOf(0.64f, 0.90f, 0.96f)
            }
        }
        val lightCol = when (weather) {
            TimeOfDayWeather.DAY -> floatArrayOf(1.0f, 0.99f, 0.96f)
            TimeOfDayWeather.DAWN -> floatArrayOf(1.0f, 0.88f, 0.76f)
            TimeOfDayWeather.DUSK -> floatArrayOf(1.0f, 0.80f, 0.64f)
            TimeOfDayWeather.RAIN, TimeOfDayWeather.STORM -> floatArrayOf(0.80f, 0.88f, 0.98f)
            TimeOfDayWeather.NIGHT -> floatArrayOf(0.82f, 0.92f, 1.0f)
            TimeOfDayWeather.AUTO -> when (trackId) {
                TrackId.NEON_BAY, TrackId.HIGHWAY_SIERRA -> floatArrayOf(1.0f, 0.99f, 0.96f)
                TrackId.CANYON_RUN, TrackId.CONTAINER_PORT -> floatArrayOf(1.0f, 0.94f, 0.84f)
                TrackId.REDLINE_GORGE, TrackId.ALPINE_SNOW -> floatArrayOf(0.98f, 0.99f, 1.0f)
                TrackId.SKY_BRIDGE, TrackId.SUNSET_SUBURBS -> floatArrayOf(1.0f, 0.96f, 0.88f)
                TrackId.SOLAR_DESERT -> floatArrayOf(1.0f, 0.86f, 0.70f)
                TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.78f, 0.88f, 1.0f)
                TrackId.STORM_COAST -> floatArrayOf(0.86f, 0.92f, 1.0f)
                TrackId.SAKURA_PASS -> floatArrayOf(1.0f, 0.96f, 0.90f)
                TrackId.EMERALD_JUNGLE, TrackId.REDWOOD_FOREST -> floatArrayOf(1.0f, 0.98f, 0.86f)
                TrackId.CORAL_BEACH -> floatArrayOf(1.0f, 0.98f, 0.92f)
                else -> floatArrayOf(0.78f, 0.88f, 1.0f)
            }
        }
        val ambient = when (weather) {
            TimeOfDayWeather.DAY -> floatArrayOf(0.60f, 0.64f, 0.70f)
            TimeOfDayWeather.DAWN -> floatArrayOf(0.46f, 0.48f, 0.56f)
            TimeOfDayWeather.RAIN -> floatArrayOf(0.44f, 0.48f, 0.54f)
            TimeOfDayWeather.NIGHT, TimeOfDayWeather.STORM -> floatArrayOf(0.30f, 0.36f, 0.48f)
            TimeOfDayWeather.DUSK -> floatArrayOf(0.36f, 0.38f, 0.48f)
            TimeOfDayWeather.AUTO -> when (trackId) {
                TrackId.NEON_BAY, TrackId.HIGHWAY_SIERRA -> floatArrayOf(0.62f, 0.68f, 0.76f)
                TrackId.SOLAR_DESERT, TrackId.SUNSET_SUBURBS -> floatArrayOf(0.62f, 0.54f, 0.54f)
                TrackId.SKY_BRIDGE, TrackId.CONTAINER_PORT -> floatArrayOf(0.58f, 0.64f, 0.70f)
                TrackId.CANYON_RUN -> floatArrayOf(0.60f, 0.56f, 0.54f)
                TrackId.REDLINE_GORGE, TrackId.ALPINE_SNOW -> floatArrayOf(0.68f, 0.74f, 0.82f)
                TrackId.MIDNIGHT_DOCKS -> floatArrayOf(0.28f, 0.34f, 0.48f)
                TrackId.STORM_COAST -> floatArrayOf(0.44f, 0.50f, 0.58f)
                TrackId.SAKURA_PASS -> floatArrayOf(0.56f, 0.62f, 0.70f)
                TrackId.EMERALD_JUNGLE, TrackId.REDWOOD_FOREST -> floatArrayOf(0.52f, 0.64f, 0.56f)
                TrackId.CORAL_BEACH -> floatArrayOf(0.64f, 0.76f, 0.80f)
                else -> floatArrayOf(0.26f, 0.32f, 0.44f)
            }
        }
        val fogDensity = when (weather) {
            TimeOfDayWeather.STORM -> 0.0032f
            TimeOfDayWeather.RAIN -> 0.0026f
            TimeOfDayWeather.DAY -> 0.0014f
            else -> when (trackId) {
                TrackId.STORM_COAST -> 0.0026f
                TrackId.EMERALD_JUNGLE, TrackId.REDWOOD_FOREST -> 0.0018f
                TrackId.NEON_BAY, TrackId.HIGHWAY_SIERRA, TrackId.SOLAR_DESERT, TrackId.SKY_BRIDGE, TrackId.REDLINE_GORGE, TrackId.ALPINE_SNOW, TrackId.SAKURA_PASS, TrackId.SUNSET_SUBURBS, TrackId.CORAL_BEACH -> 0.0012f
                TrackId.CANYON_RUN, TrackId.CONTAINER_PORT -> 0.0015f
                else -> 0.0022f
            }
        }
        val lightDir = floatArrayOf(0.45f, 0.82f, 0.38f)

        val fogScale = when (qualityTier) {
            2 -> 0.55f // Ultra 4K: crystal-clear horizon & distant detail
            1 -> 0.78f // HD
            else -> 1.0f
        }
        GLES20.glUniform3f(uCamPos, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform3fv(uLightDir, 1, lightDir, 0)
        GLES20.glUniform3fv(uLightColor, 1, lightCol, 0)
        GLES20.glUniform3fv(uAmbient, 1, ambient, 0)
        GLES20.glUniform3fv(uFogColor, 1, fogCol, 0)
        GLES20.glUniform1f(uFogDensity, fogDensity * fogScale)
        GLES20.glUniform1f(uTime, timeSec % 120f)
        if (uQualityLevel >= 0) {
            GLES20.glUniform1f(uQualityLevel, qualityTier.toFloat().coerceIn(0f, 2f))
        }
    }

    private fun getOrCreateVbo(mesh: GlMesh): Int {
        if (mesh.vertexCount <= 0) return -1
        vboCache[mesh]?.let { return it }
        vboIdScratch[0] = 0
        GLES20.glGenBuffers(1, vboIdScratch, 0)
        val id = vboIdScratch[0]
        if (id <= 0) {
            vboCache[mesh] = -1
            return -1
        }
        val buf = mesh.buffer
        buf.position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id)
        GLES20.glBufferData(
            GLES20.GL_ARRAY_BUFFER,
            mesh.vertexCount * GlMesh.STRIDE_BYTES,
            buf,
            GLES20.GL_STATIC_DRAW
        )
        val err = GLES20.glGetError()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        return if (err == GLES20.GL_NO_ERROR) {
            vboCache[mesh] = id
            id
        } else {
            vboIdScratch[0] = id
            GLES20.glDeleteBuffers(1, vboIdScratch, 0)
            vboCache[mesh] = -1
            -1
        }
    }

    private fun drawMesh(mesh: GlMesh, model: FloatArray) {
        if (mesh.vertexCount <= 0) return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)

        val vbo = getOrCreateVbo(mesh)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glEnableVertexAttribArray(aEmissive)
        if (vbo > 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 0)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 12)
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 24)
            GLES20.glVertexAttribPointer(aEmissive, 1, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 40)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            val buf = mesh.buffer
            buf.position(0)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
            buf.position(3)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
            buf.position(6)
            GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
            buf.position(10)
            GLES20.glVertexAttribPointer(aEmissive, 1, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        }

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNormal)
        GLES20.glDisableVertexAttribArray(aColor)
        GLES20.glDisableVertexAttribArray(aEmissive)
    }

    private fun drawMeshTinted(mesh: GlMesh, model: FloatArray, r: Float, g: Float, b: Float, a: Float) {
        if (mesh.vertexCount <= 0) return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)

        val vbo = getOrCreateVbo(mesh)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glDisableVertexAttribArray(aColor)
        GLES20.glVertexAttrib4f(aColor, r, g, b, a)
        GLES20.glDisableVertexAttribArray(aEmissive)
        GLES20.glVertexAttrib1f(aEmissive, 1.0f)

        if (vbo > 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 0)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, 12)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            val buf = mesh.buffer
            buf.position(0)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
            buf.position(3)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, GlMesh.STRIDE_BYTES, buf)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        }

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNormal)
    }

    private fun drawTexturedQuads(plateDraws: List<FloatArray>, camPos: Vec3) {
        val buf = texQuadBuf ?: return
        val hasBillboards = billboardProps.isNotEmpty() && (nfgApexTexId != 0 || nfgAtelierTexId != 0 || nfgStudioTexId != 0)
        val hasOverhead = overheadTvProps.isNotEmpty() && atelierOverheadTexId != 0
        val hasStadium = stadiumBoardProps.isNotEmpty() && (nfgApexTexId != 0 || nfgAtelierTexId != 0 || nfgStudioTexId != 0)
        if (plateDraws.isEmpty() && !hasBillboards && !hasOverhead && !hasStadium) return

        GLES20.glUseProgram(texturedProgram)
        buf.position(0)
        GLES20.glEnableVertexAttribArray(tPos)
        GLES20.glVertexAttribPointer(tPos, 3, GLES20.GL_FLOAT, false, 20, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(tUV)
        GLES20.glVertexAttribPointer(tUV, 2, GLES20.GL_FLOAT, false, 20, buf)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(tTex, 0)

        val safeTime = (timeSec % 60f)
        GLES20.glUniform1f(tTime, safeTime)
        GLES20.glUniform1f(tAnimMode, 0.0f)
        GLES20.glUniform1f(tScrollOffset, 0.0f)

        // Car rear "APEX BLITZ" license plates
        if (plateTexId != 0 && plateDraws.isNotEmpty()) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, plateTexId)
            GLES20.glUniform1f(tAlpha, 1.0f)
            GLES20.glUniform1f(tGlow, 1.08f)
            for (m in plateDraws) {
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, m, 0)
                GLES20.glUniformMatrix4fv(tMVP, 1, false, mvpMatrix, 0)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
        }

        val remoteSlots = adSlotsProvider()
        val activeTrackId = track?.trackId ?: TrackId.NEON_BAY
        val nowMs = System.currentTimeMillis()

        // Evict any failed video players immediately so decoder slots never starve TV billboards
        val failedIter = videoAdCache.entries.iterator()
        while (failedIter.hasNext()) {
            val entry = failedIter.next()
            if (entry.key in failedVideoUrls || entry.value.isReleased) {
                entry.value.release()
                if (entry.value.oesTexId != 0) {
                    val del = intArrayOf(entry.value.oesTexId)
                    GLES20.glDeleteTextures(1, del, 0)
                }
                failedIter.remove()
            } else {
                entry.value.updateFrameIfReady()
            }
        }

        val localPromoKey = "res://promo_montage"

        // Returns Triple(textureId, glow, mediaType): 0 = static 2D, 1 = animated own-app 2D, 2 = external OES video texture
        var activeVideoTexMatrix = identityTexMat
        fun resolveAdMedia(placement: String, idx: Int): Triple<Int, Float, Int> {
            val slot = AdSlotCatalog.resolveSlot(remoteSlots, activeTrackId, placement, idx, nowMs)
            // 1. Remote HTTPS video ad takes priority if valid & supported
            val videoUrl = slot?.videoUrl?.trim().orEmpty()
            if (videoUrl.startsWith("https://") && videoUrl !in failedVideoUrls && extTexturedProgram != 0) {
                val player = getOrCreateVideoPlayer(videoUrl)
                if (player != null && player.isFrameReady) {
                    activeVideoTexMatrix = player.texMatrix
                    return Triple(player.oesTexId, 1.20f, 2)
                }
            }
            // 2. Permanent own-app billboards: play the bundled looping MP4 promo montage on rotating panels!
            if (slot == null || slot.isPermanentOwnApp) {
                val showMontage = (placement == AdSlotCatalog.PLACEMENT_OVERHEAD_CENTER) ||
                    (placement == AdSlotCatalog.PLACEMENT_ROADSIDE && idx % 2 == 0)
                if (showMontage && extTexturedProgram != 0 && context != null && localPromoKey !in failedVideoUrls) {
                    val uriStr = "android.resource://${context.packageName}/${R.raw.promo_montage}"
                    val localPlayer = getOrCreateVideoPlayer(localPromoKey, localUri = Uri.parse(uriStr), priority = true)
                    if (localPlayer != null && localPlayer.isFrameReady) {
                        activeVideoTexMatrix = localPlayer.texMatrix
                        return Triple(localPlayer.oesTexId, 1.24f, 2)
                    }
                }
                val ownTid = when (slot?.sponsorId) {
                    AdSlotCatalog.OWN_APP_APEX -> nfgApexTexId
                    AdSlotCatalog.OWN_APP_ATELIER -> if (placement == AdSlotCatalog.PLACEMENT_OVERHEAD_CENTER) atelierOverheadTexId else nfgAtelierTexId
                    AdSlotCatalog.OWN_APP_NFG -> nfgStudioTexId
                    else -> when (idx % 3) {
                        0 -> nfgApexTexId
                        1 -> if (placement == AdSlotCatalog.PLACEMENT_OVERHEAD_CENTER) atelierOverheadTexId else nfgAtelierTexId
                        else -> nfgStudioTexId
                    }
                }
                return if (ownTid != 0) Triple(ownTid, 1.26f, 1) else Triple(nfgApexTexId, 1.22f, 1)
            }
            // 3. Remote HTTPS image ad
            val url = slot.imageUrl.trim()
            if (url.startsWith("https://")) {
                val existing = remoteAdTexCache[url]
                if (existing != null && existing != 0) return Triple(existing, 1.22f, 0)
                val bmp = AdTextureCache.getOrRequestBitmap(url)
                if (bmp != null && !bmp.isRecycled) {
                    val uploaded = uploadBitmapTexture(bmp)
                    if (uploaded != 0) {
                        remoteAdTexCache[url] = uploaded
                        return Triple(uploaded, 1.22f, 0)
                    }
                }
            }
            // Never show dark/dead boards while remote sponsor media loads: fall back to own-app animated banner!
            val fallbackTid = when (idx % 3) {
                0 -> nfgApexTexId
                1 -> nfgAtelierTexId
                else -> nfgStudioTexId
            }
            return if (fallbackTid != 0) Triple(fallbackTid, 1.20f, 1) else Triple(blackTexId, 0.0f, 0)
        }

        fun drawAdQuad(tid: Int, glow: Float, mode: Int, mvp: FloatArray) {
            if (tid == 0) return
            if (mode == 2 && extTexturedProgram != 0) {
                GLES20.glUseProgram(extTexturedProgram)
                buf.position(0)
                GLES20.glEnableVertexAttribArray(etPos)
                GLES20.glVertexAttribPointer(etPos, 3, GLES20.GL_FLOAT, false, 20, buf)
                buf.position(3)
                GLES20.glEnableVertexAttribArray(etUV)
                GLES20.glVertexAttribPointer(etUV, 2, GLES20.GL_FLOAT, false, 20, buf)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tid)
                GLES20.glUniform1i(etTex, 0)
                GLES20.glUniform1f(etAlpha, 1.0f)
                GLES20.glUniform1f(etGlow, glow)
                GLES20.glUniformMatrix4fv(etTexMatrix, 1, false, activeVideoTexMatrix, 0)
                GLES20.glUniformMatrix4fv(etMVP, 1, false, mvp, 0)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                GLES20.glDisableVertexAttribArray(etPos)
                GLES20.glDisableVertexAttribArray(etUV)
                // Restore standard 2D textured program and reset ALL shader uniforms cleanly
                GLES20.glUseProgram(texturedProgram)
                buf.position(0)
                GLES20.glEnableVertexAttribArray(tPos)
                GLES20.glVertexAttribPointer(tPos, 3, GLES20.GL_FLOAT, false, 20, buf)
                buf.position(3)
                GLES20.glEnableVertexAttribArray(tUV)
                GLES20.glVertexAttribPointer(tUV, 2, GLES20.GL_FLOAT, false, 20, buf)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glUniform1i(tTex, 0)
                GLES20.glUniform1f(tTime, safeTime)
                GLES20.glUniform1f(tAlpha, 1.0f)
                GLES20.glUniform1f(tAnimMode, 0.0f)
                GLES20.glUniform1f(tScrollOffset, 0.0f)
            } else {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tid)
                GLES20.glUniform1f(tGlow, glow)
                GLES20.glUniform1f(tAnimMode, if (mode == 1) 1.0f else 0.0f)
                GLES20.glUniform1f(tScrollOffset, 0.0f)
                GLES20.glUniformMatrix4fv(tMVP, 1, false, mvp, 0)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
        }

        // Lower & larger roadside billboards (connected to Firebase ad_slots + local looping promo montage!)
        if (billboardProps.isNotEmpty()) {
            GLES20.glUniform1f(tAlpha, 1.0f)
            for ((idx, prop) in billboardProps.withIndex()) {
                if ((prop.pos - camPos).length() > 420f) continue
                val (tid, glow, mode) = resolveAdMedia(AdSlotCatalog.PLACEMENT_ROADSIDE, idx)
                if (tid == 0) continue
                val yawDeg = Math.toDegrees(prop.yaw.toDouble()).toFloat()
                val cy = prop.pos.y + prop.height * 0.56f
                val faceOff = prop.depth * 0.5f + 0.28f
                for (sign in listOf(-1f, 1f)) {
                    Matrix.setIdentityM(faceMat, 0)
                    Matrix.translateM(faceMat, 0, prop.pos.x, cy, prop.pos.z)
                    Matrix.rotateM(faceMat, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.translateM(faceMat, 0, 0f, 0f, sign * faceOff)
                    if (sign < 0f) Matrix.rotateM(faceMat, 0, 180f, 0f, 1f, 0f)
                    Matrix.scaleM(faceMat, 0, prop.width * 0.96f, 6.0f, 1f)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, faceMat, 0)
                    drawAdQuad(tid, glow, mode, mvpMatrix)
                }
            }
        }

        // Giant overhead TV screens (connected to Firebase ad_slots + local looping promo montage!)
        if (overheadTvProps.isNotEmpty()) {
            GLES20.glUniform1f(tAlpha, 1.0f)
            for ((idx, prop) in overheadTvProps.withIndex()) {
                if ((prop.pos - camPos).length() > 460f) continue
                val (tid, baseGlow, mode) = resolveAdMedia(AdSlotCatalog.PLACEMENT_OVERHEAD_CENTER, idx)
                if (tid == 0) continue
                val pulseGlow = if (baseGlow > 0f) baseGlow + 0.10f * sin(safeTime * 3.2f) else 0.0f
                val yawDeg = Math.toDegrees(prop.yaw.toDouble()).toFloat()
                val cy = prop.pos.y + prop.height * 0.82f
                val faceOff = prop.depth * 0.5f + 0.30f
                for (sign in listOf(-1f, 1f)) {
                    Matrix.setIdentityM(faceMat, 0)
                    Matrix.translateM(faceMat, 0, prop.pos.x, cy, prop.pos.z)
                    Matrix.rotateM(faceMat, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.translateM(faceMat, 0, 0f, 0f, sign * faceOff)
                    if (sign < 0f) Matrix.rotateM(faceMat, 0, 180f, 0f, 1f, 0f)
                    Matrix.scaleM(faceMat, 0, prop.width * 0.84f, 4.95f, 1f)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, faceMat, 0)
                    drawAdQuad(tid, pulseGlow, mode, mvpMatrix)
                }
            }
        }

        // Continuous football-stadium LED perimeter ribbons (POT 2048x256 GL_REPEAT with CPU-wrapped [0,1) scroll!)
        if (stadiumBoardProps.isNotEmpty() && stadiumLedRibbonTexId != 0) {
            // Compute gentle smooth scrolling phase strictly in [0, 1) using Double precision so lap 2+ NEVER degrades!
            val ledPhase = ((timeSec.toDouble() * 0.065) % 1.0).toFloat()
            GLES20.glUniform1f(tAlpha, 1.0f)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, stadiumLedRibbonTexId)
            GLES20.glUniform1f(tAnimMode, 2.0f)
            for ((idx, prop) in stadiumBoardProps.withIndex()) {
                if ((prop.pos - camPos).length() > 360f) continue
                val ledPulse = 1.16f + 0.12f * sin(safeTime * 4.0f + (idx % 12) * 0.35f)
                val yawDeg = Math.toDegrees(prop.yaw.toDouble()).toFloat()
                val cy = prop.pos.y + 1.15f + prop.height * 0.5f
                val faceOff = prop.depth * 0.5f + 0.16f
                // Keep uScrollOffset strictly in [0.0, 1.0) on every single board regardless of segment index
                val boardPhase = (((idx / 2) % 4) * 0.25f - ledPhase + 2.0f) % 1.0f
                GLES20.glUniform1f(tGlow, ledPulse)
                GLES20.glUniform1f(tScrollOffset, boardPhase)
                for (sign in listOf(-1f, 1f)) {
                    Matrix.setIdentityM(faceMat, 0)
                    Matrix.translateM(faceMat, 0, prop.pos.x, cy, prop.pos.z)
                    Matrix.rotateM(faceMat, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.translateM(faceMat, 0, 0f, 0f, sign * faceOff)
                    if (sign < 0f) Matrix.rotateM(faceMat, 0, 180f, 0f, 1f, 0f)
                    Matrix.scaleM(faceMat, 0, prop.width * 1.01f, prop.height * 0.90f, 1f)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, faceMat, 0)
                    GLES20.glUniformMatrix4fv(tMVP, 1, false, mvpMatrix, 0)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                }
            }
            GLES20.glUniform1f(tAnimMode, 0.0f)
            GLES20.glUniform1f(tScrollOffset, 0.0f)
        }

        GLES20.glDisableVertexAttribArray(tPos)
        GLES20.glDisableVertexAttribArray(tUV)
        GLES20.glUseProgram(litProgram)
    }

    private fun getOrCreateVideoPlayer(key: String, localUri: Uri? = null, priority: Boolean = false): VideoAdSlotPlayer? {
        videoAdCache[key]?.let { if (!it.isReleased) return it }
        if (videoAdCache.size >= 3) {
            if (!priority) return null
            // Make room for the bundled local promo montage TV screen by evicting one remote player
            val evictKey = videoAdCache.keys.firstOrNull { it != key }
            if (evictKey != null) {
                val old = videoAdCache.remove(evictKey)
                old?.release()
                if (old != null && old.oesTexId != 0) {
                    val del = intArrayOf(old.oesTexId)
                    GLES20.glDeleteTextures(1, del, 0)
                }
            } else {
                return null
            }
        }
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val oesTexId = texIds[0]
        if (oesTexId == 0) return null
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val player = VideoAdSlotPlayer(context, key, localUri, oesTexId) {
            failedVideoUrls.add(key)
        }
        videoAdCache[key] = player
        return player
    }

    fun releaseVideoPlayers() {
        videoAdCache.values.forEach { it.release() }
        videoAdCache.clear()
    }

    private class VideoAdSlotPlayer(
        ctx: Context?,
        url: String,
        localUri: Uri?,
        val oesTexId: Int,
        onError: () -> Unit
    ) {
        private val lock = Any()
        private val surfaceTexture = SurfaceTexture(oesTexId)
        private val surface = Surface(surfaceTexture)
        private var mediaPlayer: MediaPlayer? = null
        val texMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
        @Volatile private var frameAvailable = false
        @Volatile var isFrameReady = false
            private set
        @Volatile var isReleased = false
            private set

        init {
            surfaceTexture.setOnFrameAvailableListener {
                if (!isReleased) frameAvailable = true
            }
            runCatching {
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                mp.setVolume(0f, 0f)
                mp.isLooping = true
                mp.setSurface(surface)
                if (localUri != null && ctx != null) {
                    mp.setDataSource(ctx, localUri)
                } else {
                    mp.setDataSource(url)
                }
                mp.setOnPreparedListener { prepared ->
                    synchronized(lock) {
                        if (!isReleased) runCatching { prepared.start() }
                    }
                }
                // Explicit loop fallback for codecs that ignore isLooping=true with SurfaceTexture
                mp.setOnCompletionListener { finished ->
                    synchronized(lock) {
                        if (!isReleased) {
                            runCatching {
                                finished.seekTo(0)
                                finished.start()
                            }
                        }
                    }
                }
                mp.setOnErrorListener { _, _, _ ->
                    onError()
                    release()
                    true
                }
                mp.prepareAsync()
                mediaPlayer = mp
            }.onFailure {
                onError()
                release()
            }
        }

        fun updateFrameIfReady() {
            if (isReleased || !frameAvailable) return
            synchronized(lock) {
                if (isReleased || !frameAvailable) return
                frameAvailable = false
                runCatching {
                    surfaceTexture.updateTexImage()
                    surfaceTexture.getTransformMatrix(texMatrix)
                    isFrameReady = true
                }
            }
        }

        fun release() {
            synchronized(lock) {
                if (isReleased) return
                isReleased = true
                frameAvailable = false
                isFrameReady = false
                runCatching { mediaPlayer?.stop() }
                runCatching { mediaPlayer?.release() }
                mediaPlayer = null
                runCatching { surface.release() }
                runCatching { surfaceTexture.release() }
            }
        }
    }

    private fun createSolidBlackTexture(): Int {
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.BLACK)
        val id = uploadBitmapTexture(bmp)
        bmp.recycle()
        return id
    }

    private fun uploadBitmapTexture(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        if (texId == 0) return 0
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        return texId
    }

    private fun uploadBitmapTextureRepeat(bitmap: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        if (texId == 0) return 0
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
        return texId
    }

    private fun getOrCreateTattooTex(liveryIndex: Int, isSide: Boolean): Int {
        val key = liveryIndex * 2 + (if (isSide) 1 else 0)
        tattooTexCache[key]?.let { return it }
        if (tattooTexCache.size > 48) {
            val ids = tattooTexCache.values.filter { it != 0 }.toIntArray()
            if (ids.isNotEmpty()) GLES20.glDeleteTextures(ids.size, ids, 0)
            tattooTexCache.clear()
        }
        val bmp = CarTattooArt.createTattooBitmap(liveryIndex, isSide)
        val id = uploadBitmapTexture(bmp)
        bmp.recycle()
        tattooTexCache[key] = id
        return id
    }

    private val tattooMeshCache = HashMap<com.example.data.BodyStyle, MeshBuilder.CarTattooMeshes?>()

    private fun getOrCreateTattooMeshes(style: com.example.data.BodyStyle): MeshBuilder.CarTattooMeshes? {
        if (tattooMeshCache.containsKey(style)) return tattooMeshCache[style]
        val built = MeshBuilder.buildCarTattooMeshes(style)
        tattooMeshCache[style] = built
        return built
    }

    /** Renders skin-tight body-conforming racing tattoo decals onto doors, sloping hood & curved roof of a 3D car. */
    private fun drawCarTattoos(parentMat: FloatArray, style: com.example.data.BodyStyle, liveryIndex: Int) {
        val meshes = getOrCreateTattooMeshes(style) ?: return
        val sideTex = getOrCreateTattooTex(liveryIndex, isSide = true)
        val topTex = getOrCreateTattooTex(liveryIndex, isSide = false)
        if (sideTex == 0 && topTex == 0) return

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, parentMat, 0)

        GLES20.glUseProgram(texturedProgram)
        GLES20.glEnableVertexAttribArray(tPos)
        GLES20.glEnableVertexAttribArray(tUV)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(tTex, 0)
        GLES20.glUniformMatrix4fv(tMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(tTime, timeSec % 60f)
        GLES20.glUniform1f(tAlpha, 0.96f)
        GLES20.glUniform1f(tGlow, if (liveryIndex >= 30) 1.24f else 1.05f)
        GLES20.glUniform1f(tAnimMode, 0.0f)
        GLES20.glUniform1f(tScrollOffset, 0.0f)

        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(-2.0f, -2.0f)

        if (sideTex != 0 && meshes.sideVertexCount > 0) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sideTex)
            meshes.sideBuffer.position(0)
            GLES20.glVertexAttribPointer(tPos, 3, GLES20.GL_FLOAT, false, 20, meshes.sideBuffer)
            meshes.sideBuffer.position(3)
            GLES20.glVertexAttribPointer(tUV, 2, GLES20.GL_FLOAT, false, 20, meshes.sideBuffer)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, meshes.sideVertexCount)
        }
        if (topTex != 0 && meshes.topVertexCount > 0) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, topTex)
            meshes.topBuffer.position(0)
            GLES20.glVertexAttribPointer(tPos, 3, GLES20.GL_FLOAT, false, 20, meshes.topBuffer)
            meshes.topBuffer.position(3)
            GLES20.glVertexAttribPointer(tUV, 2, GLES20.GL_FLOAT, false, 20, meshes.topBuffer)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, meshes.topVertexCount)
        }

        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glDepthMask(true)
        GLES20.glDisableVertexAttribArray(tPos)
        GLES20.glDisableVertexAttribArray(tUV)
        GLES20.glUseProgram(litProgram)
    }

    private fun createBrandBillboardTexture(
        line1: String,
        line2: String,
        bgColor: Int,
        borderColor: Int,
        accentColor: Int,
        line1Size: Float,
        line2BoldLarge: Boolean = false,
        logoResId: Int = R.drawable.logo_nfg,
        useLightBadge: Boolean = true
    ): Int {
        val bmp = Bitmap.createBitmap(640, 224, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bgColor)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        c.drawRect(5f, 5f, 635f, 219f, borderPaint)

        // Light backing for logo_nfg (dark lettering); dark rounded gold-rimmed badge for logo_atelier
        val badgeRect = RectF(22f, 22f, 198f, 202f)
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (useLightBadge) Color.rgb(248, 250, 255) else Color.rgb(8, 18, 34)
        }
        c.drawRoundRect(badgeRect, 18f, 18f, badgeBg)

        val ctx = context
        val logo = if (ctx != null) runCatching { BitmapFactory.decodeResource(ctx.resources, logoResId) }.getOrNull() else null
        if (logo != null) {
            val pad = if (useLightBadge) 10f else 4f
            val inner = RectF(badgeRect.left + pad, badgeRect.top + pad, badgeRect.right - pad, badgeRect.bottom - pad)
            if (useLightBadge) {
                c.drawBitmap(logo, Rect(0, 0, logo.width, logo.height), inner, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            } else {
                val clipPath = android.graphics.Path().apply { addRoundRect(inner, 16f, 16f, android.graphics.Path.Direction.CW) }
                c.save()
                c.clipPath(clipPath)
                c.drawBitmap(logo, Rect(0, 0, logo.width, logo.height), inner, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                c.restore()
                val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColor
                    style = Paint.Style.STROKE
                    strokeWidth = 3.5f
                }
                c.drawRoundRect(badgeRect, 18f, 18f, badgeBorder)
            }
            logo.recycle()
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = line1Size
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = if (line2BoldLarge) 44f else 24f
            typeface = Typeface.create(Typeface.DEFAULT, if (line2BoldLarge) Typeface.BOLD_ITALIC else Typeface.BOLD)
            letterSpacing = if (line2BoldLarge) 0.04f else 0.12f
        }
        if (line2BoldLarge) {
            c.drawText(line1, 224f, 96f, titlePaint)
            c.drawText(line2, 224f, 152f, subPaint)
        } else {
            c.drawText(line1, 224f, 110f, titlePaint)
            c.drawText(line2, 226f, 150f, subPaint)
        }
        val id = uploadBitmapTexture(bmp)
        bmp.recycle()
        return id
    }

    /** Wide overhead highway TV screen with "Atelier des merveilles" on the left and the official logo BIG on the right. */
    private fun createAtelierOverheadTvTexture(): Int {
        val w = 1024
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(8, 18, 36))
        val grad = android.graphics.LinearGradient(
            0f, 0f, w.toFloat(), 0f,
            Color.rgb(6, 16, 36), Color.rgb(18, 36, 68),
            android.graphics.Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = grad })
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 200, 56)
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        c.drawRect(6f, 6f, w - 6f, h - 6f, borderPaint)

        // Left side: crisp bold title "Atelier des merveilles"
        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 66f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 212, 86)
            textSize = 72f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
        }
        c.drawText("Atelier des", 48f, 112f, topPaint)
        c.drawText("merveilles", 48f, 198f, subPaint)

        // Right side: BIG official logo_atelier emblem with rounded gold frame
        val badgeRect = RectF(748f, 18f, 998f, 238f)
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(6, 14, 28) }
        c.drawRoundRect(badgeRect, 22f, 22f, badgeBg)
        val ctx = context
        val logo = if (ctx != null) runCatching { BitmapFactory.decodeResource(ctx.resources, R.drawable.logo_atelier) }.getOrNull() else null
        if (logo != null) {
            val inner = RectF(badgeRect.left + 6f, badgeRect.top + 6f, badgeRect.right - 6f, badgeRect.bottom - 6f)
            val clipPath = android.graphics.Path().apply { addRoundRect(inner, 18f, 18f, android.graphics.Path.Direction.CW) }
            c.save()
            c.clipPath(clipPath)
            c.drawBitmap(logo, Rect(0, 0, logo.width, logo.height), inner, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            c.restore()
            logo.recycle()
        }
        c.drawRoundRect(badgeRect, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 200, 56)
            style = Paint.Style.STROKE
            strokeWidth = 5f
        })
        val id = uploadBitmapTexture(bmp)
        bmp.recycle()
        return id
    }

    private fun createLicensePlateTexture(): Int {
        val bmp = Bitmap.createBitmap(256, 72, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(236, 240, 246))
        val strip = Paint().apply { color = Color.rgb(12, 92, 196) }
        c.drawRect(0f, 0f, 28f, 72f, strip)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 30, 44)
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        c.drawRect(2f, 2f, 254f, 70f, border)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 24, 38)
            textSize = 31f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText("APEX BLITZ", 142f, 47f, text)
        val id = uploadBitmapTexture(bmp)
        bmp.recycle()
        return id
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
