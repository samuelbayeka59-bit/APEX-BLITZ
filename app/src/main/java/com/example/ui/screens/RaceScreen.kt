package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.GLSurfaceView
import android.os.Build
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ControlMode
import com.example.data.GameCatalog
import com.example.data.RaceConfig
import com.example.data.UiState
import com.example.game.Race3DRenderer
import com.example.game.RaceEngine
import com.example.game.RaceFinishRules
import com.example.game.RaceHudSnapshot
import com.example.game.TrackGeometry
import com.example.util.V1013Strings
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.HapticManager
import com.example.util.LocalAppStrings
import com.example.util.NotificationHelper
import com.example.viewmodel.AppViewModel
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RaceScreen(
    config: RaceConfig,
    viewModel: AppViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val controlMode by viewModel.controlMode.collectAsStateWithLifecycle()
    val hasChosenControls by viewModel.hasChosenControls.collectAsStateWithLifecycle()
    val musicMuted by viewModel.musicMuted.collectAsStateWithLifecycle()
    val sfxMuted by viewModel.sfxMuted.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val onlineRacersState by viewModel.activeRoomRacersState.collectAsStateWithLifecycle()
    val adSlotsState by viewModel.adSlots.collectAsStateWithLifecycle()

    val track = remember(config.raceSessionId, config.trackId) { TrackGeometry(config.trackId) }
    val engine = remember(config.raceSessionId, config.trackId) { RaceEngine(config, track, viewModel.audioEngine, viewModel.currentUserId) }
    val renderer = remember(engine, context) {
        Race3DRenderer(
            engine = engine,
            track = track,
            context = context,
            adSlotsProvider = { adSlotsState }
        )
    }
    val adFlow = viewModel.adMobManager?.state
    val adTierState = if (adFlow != null) adFlow.collectAsStateWithLifecycle().value.selectedTextureTier else null
    LaunchedEffect(renderer, adTierState) {
        renderer.qualityTier = adTierState?.ordinal ?: 0
    }
    val hapticManager = remember(context) { HapticManager(context) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )
    LaunchedEffect(config.onlineRoomId) {
        if (config.onlineRoomId != null) {
            NotificationHelper.ensureChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
                runCatching { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
        }
    }

    // Launch track-specific racing music + per-car continuous engine synthesis
    DisposableEffect(config.trackId, config.carSpec.bodyStyle) {
        viewModel.audioEngine.startRaceMusic(config.trackId)
        viewModel.audioEngine.startEngine(config.carSpec.bodyStyle)
        onDispose {
            viewModel.audioEngine.stopEngine()
            renderer.releaseVideoPlayers()
        }
    }

    var hud by remember { mutableStateOf(engine.snapshot()) }
    var outcomeSaved by remember { mutableStateOf(false) }
    var doubleRewardsClaimed by remember(config.raceSessionId) { mutableStateOf(false) }
    var showPreRaceLoading by remember(config.raceSessionId) { mutableStateOf(!config.isTutorial) }
    var loadingProgress by remember(config.raceSessionId) { mutableFloatStateOf(if (config.isTutorial) 1f else 0f) }
    var loadingWipe by remember(config.raceSessionId) { mutableFloatStateOf(if (config.isTutorial) 1f else 0f) }
    var offlineSecondsLeft by remember { mutableIntStateOf(60) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    var quitBannerText by remember { mutableStateOf<String?>(null) }
    val seenQuitUids = remember(config.raceSessionId) { HashSet<String>() }
    val roomEmotes by viewModel.activeRoomEmotes.collectAsStateWithLifecycle()
    val seenEmoteIds = remember(config.raceSessionId) { HashSet<String>() }
    var activeEmoteBanner by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showStickerDrawer by remember { mutableStateOf(false) }

    // 10-second interactive tutorial clock (0..10_000ms) & animated glowing pulse factor
    var tutorialElapsedMs by remember(config.raceSessionId) { mutableLongStateOf(0L) }
    var tutorialDone by remember(config.raceSessionId) { mutableStateOf(false) }
    val tutorialPulseInf = rememberInfiniteTransition(label = "tutorial_pulse")
    val tutorialPulse by tutorialPulseInf.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "tutorial_pulse_alpha"
    )
    val tutorialStep = if (!config.isTutorial) -1 else when {
        tutorialElapsedMs < 2500L -> 0 // GAZ
        tutorialElapsedMs < 5000L -> 1 // GAUCHE / DROITE
        tutorialElapsedMs < 7500L -> 2 // POUVOIR (Surcharge / Boule de Feu)
        else -> 3                      // FREIN / DRIFT & Plage Corail
    }
    LaunchedEffect(config.raceSessionId, config.isTutorial) {
        if (!config.isTutorial) return@LaunchedEffect
        engine.isPaused = false
        while (tutorialElapsedMs < 10_000L) {
            delay(100L)
            if (!engine.isPaused) {
                tutorialElapsedMs = (tutorialElapsedMs + 100L).coerceAtMost(10_000L)
            }
        }
        tutorialDone = true
        engine.isPaused = true
        delay(1600L)
        viewModel.completeTutorialRace()
    }

    // Pre-race loading banner & checkered-flag wipe transition before 3-2-1-GO orbiting pan
    LaunchedEffect(config.raceSessionId) {
        if (config.isTutorial) {
            showPreRaceLoading = false
            engine.isPaused = false
            return@LaunchedEffect
        }
        if (config.onlineRoomId == null && !config.isFriendlyRace) {
            engine.isPaused = true
        }
        val totalMs = 5000L
        val stepMs = 30L
        var elapsed = 0L
        while (elapsed < totalMs) {
            loadingProgress = (elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
            delay(stepMs)
            elapsed += stepMs
        }
        loadingProgress = 1f
        if (config.onlineRoomId == null && !config.isFriendlyRace) {
            engine.isPaused = false
        }
        var wipeElapsed = 0L
        val wipeMs = 420L
        while (wipeElapsed < wipeMs) {
            loadingWipe = (wipeElapsed.toFloat() / wipeMs).coerceIn(0f, 1f)
            delay(16L)
            wipeElapsed += 16L
        }
        loadingWipe = 1f
        showPreRaceLoading = false
    }

    LaunchedEffect(roomEmotes) {
        if (config.onlineRoomId == null) return@LaunchedEffect
        val latest = roomEmotes.firstOrNull() ?: return@LaunchedEffect
        if (latest.id.isNotBlank() && seenEmoteIds.add(latest.id)) {
            val sIdx = latest.stickerId.toInt().coerceIn(0, GameCatalog.stickers.lastIndex)
            val (emoji, _) = GameCatalog.stickers[sIdx]
            activeEmoteBanner = emoji to latest.senderName
        }
    }
    LaunchedEffect(hud.botStickerSeq) {
        val sender = hud.botStickerSender ?: return@LaunchedEffect
        if (config.onlineRoomId == null || hud.botStickerSeq <= 0 || sender.isBlank()) return@LaunchedEffect
        val sIdx = hud.botStickerId.coerceIn(0, GameCatalog.stickers.lastIndex)
        val (emoji, _) = GameCatalog.stickers[sIdx]
        activeEmoteBanner = emoji to sender
    }
    LaunchedEffect(activeEmoteBanner) {
        if (activeEmoteBanner != null) {
            delay(3500L)
            activeEmoteBanner = null
        }
    }

    // Enforce strict 60-second offline lockout for Career & Online modes:
    // ONLY the player's car locks/stops; ALL rivals keep advancing on track!
    LaunchedEffect(isOnline, config.requiresInternet, hud.finished) {
        if (!config.requiresInternet || hud.finished) {
            engine.isPlayerLockedOffline = false
            offlineSecondsLeft = 60
            return@LaunchedEffect
        }
        if (!isOnline) {
            delay(800L)
            if (!viewModel.networkMonitor.checkCurrentlyOnline()) {
                engine.isPaused = false
                engine.isPlayerLockedOffline = true
                var rem = 60
                while (rem > 0) {
                    offlineSecondsLeft = rem
                    delay(1000L)
                    rem--
                }
                offlineSecondsLeft = 0
                engine.forfeitOffline()
            } else {
                engine.isPlayerLockedOffline = false
                offlineSecondsLeft = 60
            }
        } else {
            engine.isPlayerLockedOffline = false
            offlineSecondsLeft = 60
        }
    }

    // Keep control mode synced with engine and pause during first-race control chooser
    LaunchedEffect(controlMode) {
        engine.useTiltControls = (controlMode == ControlMode.TILT)
        engine.useJoystickControls = (controlMode == ControlMode.JOYSTICK)
        if (controlMode != ControlMode.JOYSTICK) engine.joystickSteerValue = 0f
        if (controlMode != ControlMode.TOUCH) {
            engine.steerLeftHeld = false
            engine.steerRightHeld = false
        }
    }
    LaunchedEffect(hasChosenControls, config.isTutorial) {
        if (!hasChosenControls && !config.isTutorial) {
            engine.isPaused = true
        }
    }

    // Back button pauses race cleanly
    BackHandler {
        if (hud.finished) {
            val adMgr = viewModel.adMobManager
            if (adMgr != null) {
                adMgr.showPendingInterstitialIfReady { viewModel.quitRace() }
            } else {
                viewModel.quitRace()
            }
        } else {
            engine.isPaused = !engine.isPaused
        }
    }

    // Sync online rivals into the 3D scene & detect opponent quits (finished=true, finishTimeMs=0L)
    LaunchedEffect(onlineRacersState) {
        if (config.onlineRoomId != null && onlineRacersState is UiState.Success) {
            val remoteList = (onlineRacersState as UiState.Success).data
            engine.syncRemoteRacers(remoteList)
            for (r in remoteList) {
                if (r.userId != viewModel.currentUserId && r.finished && r.finishTimeMs == 0L && seenQuitUids.add(r.userId)) {
                    val safeName = r.displayName.ifBlank { "Un pilote" }
                    quitBannerText = "$safeName a démissionné"
                    NotificationHelper.showOpponentQuitNotification(context, safeName)
                }
            }
        }
    }
    LaunchedEffect(quitBannerText) {
        if (quitBannerText != null) {
            delay(4500L)
            quitBannerText = null
        }
    }

    // Lightweight 30Hz HUD snapshot polling + haptics playback + quota-friendly online telemetry every 950ms (~75% fewer Firebase writes/reads)
    LaunchedEffect(engine) {
        var teleTimer = 0L
        var netTimer = 0L
        var finalTelemetrySent = false
        while (true) {
            val snap = engine.snapshot()
            hud = snap
            val haptics = engine.consumeHaptics()
            if (haptics.isNotEmpty()) {
                haptics.forEach { hapticManager.trigger(it) }
            }
            if (snap.finished && snap.outcome != null && !outcomeSaved && !config.isTutorial) {
                outcomeSaved = true
                viewModel.submitRaceOutcome(snap.outcome)
                viewModel.adMobManager?.recordCompletedRace()
            }
            val p = engine.player
            val onlineRoomId = config.onlineRoomId
            val shouldSendTelemetry = onlineRoomId != null && engine.raceStarted &&
                !finalTelemetrySent && (teleTimer >= 950L || (p.finished && !finalTelemetrySent))
            if (shouldSendTelemetry) {
                teleTimer = 0L
                if (p.finished) finalTelemetrySent = true
                viewModel.publishOnlineTelemetry(
                    roomId = onlineRoomId,
                    memberUids = config.onlineMemberUids,
                    progress = (p.totalDistance / track.totalLength).toDouble(),
                    lap = p.lap,
                    lateralOffset = p.lateral.toDouble(),
                    speedKmh = (p.speedMs * 3.6f).toDouble(),
                    heading = p.steeringInput.toDouble(),
                    shieldActive = p.shieldTimer > 0f,
                    finished = p.finished,
                    finishTimeMs = p.finishTimeMs
                )
            }
            if (config.requiresInternet && !hud.finished && netTimer >= 990L) {
                netTimer = 0L
                viewModel.networkMonitor.checkCurrentlyOnline()
            }
            delay(33L)
            teleTimer += 33L
            netTimer += 33L
        }
    }

    // Separate GLSurfaceView lifecycle from controlMode so switching controllers NEVER pauses/freezes OpenGL!
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val onlineNow = viewModel.networkMonitor.checkCurrentlyOnline()
                    if (config.requiresInternet && !onlineNow && !engine.player.finished) {
                        engine.isPlayerLockedOffline = true
                    }
                    glViewRef?.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (config.onlineRoomId == null && !config.isFriendlyRace && !engine.player.finished) {
                        engine.isPaused = true
                    }
                    glViewRef?.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glViewRef?.onPause()
        }
    }

    // Optional Gyroscope/Accelerometer steering listener (ONLY manages the sensor, never glViewRef!)
    DisposableEffect(controlMode, engine) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
        var smoothedTilt = 0f
        val listener = object : SensorEventListener {
            @Suppress("DEPRECATION")
            override fun onSensorChanged(event: SensorEvent) {
                val rotation = try {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        context.display.rotation
                    } else {
                        wm?.defaultDisplay?.rotation ?: android.view.Surface.ROTATION_90
                    }
                } catch (_: Throwable) {
                    android.view.Surface.ROTATION_90
                }
                // In landscape, tilting left/right moves values[1] (device Y axis), NOT values[0]!
                val rawAxis = when (rotation) {
                    android.view.Surface.ROTATION_90 -> event.values[1]
                    android.view.Surface.ROTATION_270 -> -event.values[1]
                    android.view.Surface.ROTATION_180 -> event.values[0]
                    else -> -event.values[0]
                }
                val normalized = (rawAxis / 6.8f).coerceIn(-1f, 1f)
                val deadzoned = if (kotlin.math.abs(normalized) < 0.09f) 0f else {
                    val sign = if (normalized > 0f) 1f else -1f
                    sign * ((kotlin.math.abs(normalized) - 0.09f) / 0.91f)
                }
                smoothedTilt += (deadzoned - smoothedTilt) * 0.22f
                if (deadzoned == 0f && kotlin.math.abs(smoothedTilt) < 0.02f) smoothedTilt = 0f
                engine.tiltSteerValue = if (engine.isPlayerLockedOffline) 0f else smoothedTilt.coerceIn(-1f, 1f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (controlMode == ControlMode.TILT && accel != null) {
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        } else {
            engine.tiltSteerValue = 0f
        }
        onDispose {
            sm.unregisterListener(listener)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        // FULL-BLEED 3D OpenGL ES 2.0 VIEWPORT (key(engine) guarantees GLSurfaceView never binds a stale frozen renderer!)
        androidx.compose.runtime.key(engine) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(2)
                        setRenderer(renderer)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        glViewRef = this
                    }
                }
            )
        }

        // Speed lines + impact flash overlay Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (hud.nitroActive || hud.speedKmh > 205) {
                val intensity = if (hud.nitroActive) 0.55f else ((hud.speedKmh - 205) / 120f).coerceIn(0f, 0.35f)
                val cx = size.width * 0.5f
                val cy = size.height * 0.45f
                val outerR = size.maxDimension * 0.65f
                val innerR = size.minDimension * 0.38f
                for (i in 0 until 18) {
                    val ang = (i.toFloat() / 18f) * 2f * PI.toFloat()
                    val sx = cx + cos(ang) * innerR
                    val sy = cy + sin(ang) * innerR
                    val ex = cx + cos(ang) * outerR
                    val ey = cy + sin(ang) * outerR
                    drawLine(
                        color = if (hud.nitroActive) NeonCyan.copy(alpha = intensity) else Color.White.copy(alpha = intensity * 0.7f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (hud.nitroActive) 3.5f else 2f,
                        cap = StrokeCap.Round
                    )
                }
            }
            if (hud.impactFlash > 0.02f) {
                drawRect(color = PlasmaMagenta.copy(alpha = hud.impactFlash * 0.36f))
            }
            if (hud.shieldActive) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, NeonCyan.copy(alpha = 0.24f)),
                        radius = size.maxDimension * 0.7f
                    )
                )
            }
        }

        // 3D-Projected Overhead Pseudo Labels above every car + rivals' held weapon badges!
        if (!hud.finished && hud.nameTags.isNotEmpty()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val wPx = constraints.maxWidth.toFloat()
                val hPx = constraints.maxHeight.toFloat()
                hud.nameTags.forEach { tag ->
                    val cx = (tag.screenX * wPx).roundToInt()
                    val cy = (tag.screenY * hPx).roundToInt()
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(x = (cx - 64.dp.toPx()).roundToInt(), y = (cy - 18.dp.toPx()).roundToInt()) }
                            .width(128.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            // Vertical 3-slot power-up bar glued right beside every car (zero text over head!)
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ObsidianBg.copy(alpha = 0.70f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                                    .padding(2.dp)
                                    .testTag(if (tag.isPlayer) "player_power_bar" else "rival_power_bar")
                            ) {
                                // Top-to-bottom visually corresponds to slot 2, 1, 0 so slots fill bottom-to-top!
                                for (slotIdx in 2 downTo 0) {
                                    val colHex = tag.weaponColors.getOrNull(slotIdx)
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                if (colHex != null) Color(colHex)
                                                else Color.White.copy(alpha = 0.08f)
                                            )
                                            .border(
                                                0.75.dp,
                                                if (colHex != null) Color.White.copy(alpha = 0.85f)
                                                else Color.White.copy(alpha = 0.28f),
                                                RoundedCornerShape(2.dp)
                                            )
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (tag.isPlayer) NeonCyan.copy(alpha = 0.24f)
                                        else ObsidianBg.copy(alpha = 0.68f)
                                    )
                                    .border(
                                        1.dp,
                                        if (tag.isPlayer) NeonCyan.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = tag.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (tag.isPlayer) Color.White else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3D-Projected Target Lock Reticles (classic Blur targeting!)
        if (!hud.finished && !hud.paused && hud.reticles.isNotEmpty()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val wPx = constraints.maxWidth.toFloat()
                val hPx = constraints.maxHeight.toFloat()
                hud.reticles.forEach { ret ->
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (ret.screenX * wPx - 24.dp.toPx()).roundToInt(),
                                    y = (ret.screenY * hPx - 24.dp.toPx()).roundToInt()
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .border(2.dp, PlasmaMagenta, RoundedCornerShape(8.dp))
                            )
                            Text(
                                text = "${ret.distanceM}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = PlasmaMagenta
                            )
                        }
                    }
                }
            }
        }

        // Live Rear-View Mirror Bezel (aligned pixel-perfectly with OpenGL glViewport/glScissor!)
        if (!hud.finished && !hud.paused) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                val viewW = constraints.maxWidth.toFloat()
                val viewH = constraints.maxHeight.toFloat()
                val mW = (viewW * com.example.game.Race3DRenderer.MIRROR_WIDTH_FRAC).coerceIn(96f, (viewW - 24f).coerceAtLeast(96f))
                val mH = minOf(mW * com.example.game.Race3DRenderer.MIRROR_HEIGHT_RATIO, viewH * com.example.game.Race3DRenderer.MIRROR_MAX_HEIGHT_FRAC).coerceAtLeast(48f)
                val mX = (viewW - mW) * 0.5f
                val mY = (viewH * com.example.game.Race3DRenderer.MIRROR_TOP_FRAC)
                val mWDp = with(density) { mW.toDp() }
                val mHDp = with(density) { mH.toDp() }
                val mXDp = with(density) { mX.toDp() }
                val mYDp = with(density) { mY.toDp() }
                val borderCol = if (hud.incomingThreat) DangerCrimson else NeonCyan.copy(alpha = 0.78f)
                Box(
                    modifier = Modifier
                        .offset(x = mXDp, y = mYDp)
                        .size(width = mWDp, height = mHDp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(if (hud.incomingThreat) 2.5.dp else 1.5.dp, borderCol, RoundedCornerShape(10.dp))
                        .testTag("rear_view_mirror")
                ) {
                    Text(
                        text = if (hud.incomingThreat) s.raceIncomingThreat else s.raceMirror,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (hud.incomingThreat) Color.White else NeonCyan.copy(alpha = 0.90f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background((if (hud.incomingThreat) DangerCrimson else ObsidianBg).copy(alpha = 0.72f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                // Compact Top-Center Status / Sticker Banner anchored tightly BELOW the rear-view mirror (never hides the car!)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = mYDp + mHDp + 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val vtxTop = remember(s.langCode) { V1013Strings.forLang(s.langCode) }
                    if (hud.countdownValue >= 0) {
                        Text(
                            text = if (hud.countdownValue == 0) s.raceGo else "${hud.countdownValue}",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 62.sp),
                            color = if (hud.countdownValue == 0) NeonEmerald else NitroAmber
                        )
                    } else if (hud.playerEliminated) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(DangerCrimson.copy(alpha = 0.92f))
                                .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(50.dp))
                                .padding(horizontal = 16.dp, vertical = 5.dp)
                                .testTag("hud_player_eliminated_banner")
                        ) {
                            Text(vtxTop.eliminatedBanner, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black), color = Color.White)
                        }
                    } else if (hud.isWrecked) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(DangerCrimson.copy(alpha = 0.90f))
                                .padding(horizontal = 16.dp, vertical = 5.dp)
                        ) {
                            Text(s.raceDefeat, style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    } else if (hud.isElimination && !hud.eliminatedName.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(Color(0xE87F1D1D))
                                .border(1.5.dp, DangerCrimson, RoundedCornerShape(50.dp))
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .testTag("hud_elim_event_banner")
                        ) {
                            Text(
                                "${vtxTop.eliminatedBanner} ${hud.eliminatedName}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    } else if (activeEmoteBanner != null) {
                        val (emoji, senderPseudo) = activeEmoteBanner!!
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(Color(0xE80C1B33))
                                .border(1.5.dp, NeonCyan, RoundedCornerShape(50.dp))
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .testTag("active_sticker_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(emoji, fontSize = 20.sp)
                            Text(senderPseudo, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White, maxLines = 1)
                        }
                    } else if (hud.fanPopup != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(PlasmaMagenta.copy(alpha = 0.88f))
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            Text(hud.fanPopup ?: "", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                    if (hud.isElimination && !hud.playerEliminated && hud.countdownValue < 0) {
                        val urgencyColor = if (hud.eliminationCountdownSec <= 3) DangerCrimson else NitroAmber
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(Color(0xE6101726))
                                .border(1.5.dp, urgencyColor, RoundedCornerShape(50.dp))
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .testTag("hud_elim_countdown_badge"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${vtxTop.eliminationNextIn}: ${hud.eliminationCountdownSec}s",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                color = urgencyColor
                            )
                            Text(
                                text = "• ${hud.activeRacersCount} ${vtxTop.lastSurvivor.take(4)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    if (hud.frozenActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(Color(0xE00C4A6E))
                                .border(1.5.dp, Color(0xFF7DD3FC), RoundedCornerShape(50.dp))
                                .padding(horizontal = 14.dp, vertical = 3.dp)
                                .testTag("hud_frozen_badge")
                        ) {
                            Text(s.raceFrozenBadge, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black), color = Color(0xFFE0F2FE))
                        }
                    }
                    if (hud.powerCutActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(Color(0xE0451A03))
                                .border(1.5.dp, NitroAmber, RoundedCornerShape(50.dp))
                                .padding(horizontal = 14.dp, vertical = 3.dp)
                                .testTag("hud_powercut_badge")
                        ) {
                            Text(s.racePowerCutBadge, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black), color = NitroAmber)
                        }
                    }
                    if (hud.phaseActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(Color(0xE01E1B4B))
                                .border(1.5.dp, PlasmaMagenta, RoundedCornerShape(50.dp))
                                .padding(horizontal = 14.dp, vertical = 3.dp)
                                .testTag("hud_phase_badge")
                        ) {
                            Text(s.racePhaseBadge, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black), color = Color(0xFFE9D5FF))
                        }
                    }
                    if (quitBannerText != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(Color(0xE0101D33))
                                .border(1.dp, NitroAmber.copy(alpha = 0.85f), RoundedCornerShape(50.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(quitBannerText ?: "", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                    }
                    if (hud.incomingThreat) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(DangerCrimson.copy(alpha = 0.88f))
                                .padding(horizontal = 12.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.raceIncomingThreat, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }
        }

        // SAFE AREA HUD LAYER
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Top Telemetry Bar
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Left HUD: Sleek progress %, position/lap, armor bar & circular fork-aware minimap
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularForkMinimap(
                        track = track,
                        racers = hud.racersMinimap,
                        modifier = Modifier.size(74.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        // Sleek Progress % & Position badge
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBg.copy(alpha = 0.66f))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(NitroAmber)
                                )
                                Text(
                                    text = "${hud.progressPct} %",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(18.dp)
                                    .background(Color.White.copy(alpha = 0.22f))
                            )
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${hud.position}",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = NeonCyan
                                )
                                Text(
                                    text = "/${if (hud.isElimination) hud.activeRacersCount else hud.totalRacers}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                        }
                        // Lap + time + compact armor bar
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val vtxHud = remember(s.langCode) { V1013Strings.forLang(s.langCode) }
                            val elimUrgent = hud.isElimination && hud.eliminationCountdownSec <= 3
                            Text(
                                text = if (hud.isElimination) {
                                    "${vtxHud.eliminationLabel} • ${hud.activeRacersCount}/${hud.totalRacers} • ${hud.eliminationCountdownSec}s"
                                } else {
                                    "T${hud.lap}/${hud.totalLaps} • ${formatRaceTime(hud.elapsedMs)}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (hud.isElimination) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = when {
                                    elimUrgent -> DangerCrimson
                                    hud.isElimination -> NitroAmber
                                    else -> Color.White.copy(alpha = 0.92f)
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ObsidianBg.copy(alpha = if (elimUrgent) 0.82f else 0.62f))
                                    .then(
                                        if (elimUrgent) Modifier.border(1.dp, DangerCrimson.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                        else Modifier
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("hud_main_timer")
                            )
                            Box(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ObsidianBg.copy(alpha = 0.78f))
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                            ) {
                                val barColor = when {
                                    hud.integrityRatio > 0.55f -> NeonEmerald
                                    hud.integrityRatio > 0.28f -> NitroAmber
                                    else -> DangerCrimson
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(hud.integrityRatio)
                                        .height(7.dp)
                                        .background(barColor)
                                )
                            }
                        }
                        // Context badges: car class, tunnel/bridge, online pack size
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val myClass = remember(config.carSpec) { GameCatalog.carClass(config.carSpec) }
                            MiniBadge(myClass.label.uppercase(), Color(myClass.hexColor))
                            if (config.onlineRoomId != null) {
                                MiniBadge(
                                    if (config.isFriendlyRace) "AMICAL • ${hud.totalRacers}"
                                    else "EN LIGNE • ${hud.totalRacers}",
                                    NeonCyan
                                )
                            }
                            if (hud.inTunnel) MiniBadge("TUNNEL", NitroAmber)
                            if (hud.onBridge) MiniBadge("PONT", PlasmaMagenta)
                            if (hud.slipstreamActive) MiniBadge("ASPIRATION", NeonEmerald)
                            if (hud.isWetTrack) MiniBadge("PLUIE", NeonCyan)
                            if (hud.isDesertTrack) MiniBadge("SABLE", NitroAmber)
                            if (hud.overtakeActive) MiniBadge("DÉPASSEMENT !", NitroAmber)
                            if (hud.bestLapMs > 0L) MiniBadge("MT ${formatRaceTime(hud.bestLapMs)}", NeonEmerald)
                        }
                    }
                }

                // Right HUD: Sleek Arc Tachometer + Utility Icons
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArcTachometer(
                        speedKmh = hud.speedKmh,
                        nitroActive = hud.nitroActive,
                        modifier = Modifier.size(102.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { viewModel.toggleControlMode() },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ObsidianBg.copy(alpha = 0.70f))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                .testTag("race_tilt_toggle")
                        ) {
                            Icon(
                                imageVector = when (controlMode) {
                                    ControlMode.TILT -> Icons.Filled.ScreenRotation
                                    ControlMode.JOYSTICK -> Icons.Filled.SwapHoriz
                                    ControlMode.TOUCH -> Icons.Filled.TouchApp
                                },
                                contentDescription = stringResource(R.string.cd_tilt_toggle),
                                tint = NeonCyan
                            )
                        }
                        IconButton(
                            onClick = { engine.isPaused = !engine.isPaused },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(ObsidianBg.copy(alpha = 0.70f))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                                .testTag("race_pause_button")
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.pause), tint = TextPrimary)
                        }
                        if (config.onlineRoomId != null && !hud.finished) {
                            IconButton(
                                onClick = { showStickerDrawer = !showStickerDrawer },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(ObsidianBg.copy(alpha = 0.74f))
                                    .border(1.dp, if (showStickerDrawer) NitroAmber else NeonCyan.copy(alpha = 0.75f), CircleShape)
                                    .testTag("online_sticker_toggle")
                            ) {
                                Text(
                                    text = GameCatalog.stickers.first().first,
                                    fontSize = 22.sp
                                )
                            }
                        }
                    }
                }
            }

            // Compact Top-Right Unfolding Sticker Drawer (2 rows × 5 emojis, zero obstruction over road/car!)
            if (config.onlineRoomId != null && !hud.finished && showStickerDrawer) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 112.dp, end = 54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBg.copy(alpha = 0.92f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.70f), RoundedCornerShape(16.dp))
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    GameCatalog.stickers.chunked(5).forEachIndexed { rowIdx, rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            rowItems.forEachIndexed { colIdx, (emoji, _) ->
                                val idx = rowIdx * 5 + colIdx
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            viewModel.sendRoomSticker(config.onlineRoomId, config.onlineMemberUids, idx)
                                            showStickerDrawer = false
                                        }
                                        .testTag("sticker_btn_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Racing Controls + Speedometer + Blur 3-Slot Power-Up Deck
            if (!hud.finished && !hud.paused) {
                Column(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Right-aligned 3-Slot Power-Up Deck (speedometer moved cleanly to top-right arc tachometer)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Blur 3-Slot Power-Up Deck
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                // Swap Slot Button
                                if (hud.slots.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(ObsidianBg.copy(alpha = 0.78f))
                                            .border(1.dp, CarbonBorder, CircleShape)
                                            .clickable { engine.swapActiveSlot() }
                                            .testTag("swap_powerup_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.SwapHoriz, contentDescription = stringResource(R.string.cd_swap_powerup), tint = TextPrimary)
                                    }
                                }
                                // Rear Fire Button
                                val activeSlot = hud.slots.getOrNull(hud.activeSlotIndex)
                                if (activeSlot != null && activeSlot.type.canFireRear) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(DangerCrimson.copy(alpha = 0.35f))
                                            .border(1.5.dp, DangerCrimson, CircleShape)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                engine.triggerPowerUp(reverse = true)
                                            }
                                            .testTag("reverse_fire_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.ArrowDownward, contentDescription = stringResource(R.string.cd_fire_reverse), tint = Color.White)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (i in 0 until 3) {
                                    val slot = hud.slots.getOrNull(i)
                                    val active = i == hud.activeSlotIndex && slot != null
                                    val col = if (slot != null) Color(slot.type.hexColor) else CarbonBorder
                                    val tutPowerGlow = (tutorialStep == 2 && active)
                                    Box(
                                        modifier = Modifier
                                            .size(if (active) 62.dp else 50.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (tutPowerGlow) NitroAmber.copy(alpha = 0.25f + 0.35f * tutorialPulse)
                                                else if (slot != null) col.copy(alpha = if (active) 0.35f else 0.16f)
                                                else ObsidianBg.copy(alpha = 0.5f)
                                            )
                                            .border(
                                                width = if (tutPowerGlow) 4.dp else if (active) 2.5.dp else 1.dp,
                                                color = if (tutPowerGlow) Color.White.copy(alpha = tutorialPulse) else col,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable(enabled = slot != null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                engine.selectSlot(i)
                                            }
                                            .testTag("powerup_slot_$i"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (slot != null) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                PowerUpGlyphCanvas(
                                                    type = slot.type,
                                                    accent = col,
                                                    modifier = Modifier.size(if (active) 30.dp else 24.dp)
                                                )
                                                Text(
                                                    text = if (slot.charges > 1) "${slot.type.shortLabel} x${slot.charges}" else slot.type.shortLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Touch Controls Row (Steering Left + Manual Brake/Drift & Accelerate Pedals Right)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        when (controlMode) {
                            ControlMode.TOUCH -> {
                                val tutSteerGlow = tutorialStep == 1
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = if (tutSteerGlow) {
                                        Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(NeonCyan.copy(alpha = 0.16f + 0.22f * tutorialPulse))
                                            .border(3.5.dp, NeonCyan.copy(alpha = tutorialPulse), RoundedCornerShape(20.dp))
                                            .padding(4.dp)
                                    } else Modifier
                                ) {
                                    SteeringHoldButton(
                                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDesc = stringResource(R.string.cd_steer_left),
                                        tag = "steer_left_button",
                                        onHeld = { engine.steerLeftHeld = it }
                                    )
                                    SteeringHoldButton(
                                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDesc = stringResource(R.string.cd_steer_right),
                                        tag = "steer_right_button",
                                        onHeld = { engine.steerRightHeld = it }
                                    )
                                }
                            }
                            ControlMode.JOYSTICK -> {
                                SteeringJoystick(
                                    onSteerChange = { engine.joystickSteerValue = it }
                                )
                            }
                            ControlMode.TILT -> {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ObsidianBg.copy(alpha = 0.65f))
                                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text("INCLINEZ POUR TOURNER", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                }
                            }
                        }

                        // Compact centered banner safely between steering and gas/brake controls
                        AdBannerBar(
                            compactInRace = true,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )

                        // Right side: Brake/Drift pedal + Manual Accelerate pedal (true multi-touch isolated per button!)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            var brakePressed by remember { mutableStateOf(false) }
                            DisposableEffect(Unit) {
                                onDispose {
                                    engine.brakeHeld = false
                                    engine.driftHeld = false
                                }
                            }
                            val tutBrakeGlow = tutorialStep == 3
                            Box(
                                modifier = Modifier
                                    .height(62.dp)
                                    .width(96.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (tutBrakeGlow) PlasmaMagenta.copy(alpha = 0.28f + 0.36f * tutorialPulse)
                                        else if (brakePressed || hud.driftActive) PlasmaMagenta.copy(alpha = 0.72f)
                                        else ObsidianBg.copy(alpha = 0.76f)
                                    )
                                    .border(
                                        if (tutBrakeGlow) 4.dp else 2.dp,
                                        if (tutBrakeGlow) Color.White.copy(alpha = tutorialPulse) else PlasmaMagenta,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            brakePressed = true
                                            engine.brakeHeld = true
                                            engine.driftHeld = true
                                            try {
                                                do {
                                                    val ev = awaitPointerEvent()
                                                    val active = ev.changes.firstOrNull { it.id == down.id }
                                                } while (active != null && active.pressed)
                                            } finally {
                                                brakePressed = false
                                                engine.brakeHeld = false
                                                engine.driftHeld = false
                                            }
                                        }
                                    }
                                    .testTag("drift_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(s.raceBrake, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(s.raceDrift, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = PlasmaMagenta)
                                }
                            }

                            var gasPressed by remember { mutableStateOf(false) }
                            DisposableEffect(Unit) {
                                onDispose {
                                    engine.throttleHeld = false
                                }
                            }
                            val tutGasGlow = tutorialStep == 0
                            Box(
                                modifier = Modifier
                                    .height(84.dp)
                                    .width(104.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (tutGasGlow) NeonEmerald.copy(alpha = 0.28f + 0.42f * tutorialPulse)
                                        else if (gasPressed) NeonEmerald.copy(alpha = 0.72f)
                                        else ObsidianBg.copy(alpha = 0.78f)
                                    )
                                    .border(
                                        if (tutGasGlow) 4.5.dp else 2.5.dp,
                                        if (tutGasGlow) Color.White.copy(alpha = tutorialPulse) else NeonEmerald,
                                        RoundedCornerShape(18.dp)
                                    )
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            gasPressed = true
                                            engine.throttleHeld = true
                                            try {
                                                do {
                                                    val ev = awaitPointerEvent()
                                                    val active = ev.changes.firstOrNull { it.id == down.id }
                                                } while (active != null && active.pressed)
                                            } finally {
                                                gasPressed = false
                                                engine.throttleHeld = false
                                            }
                                        }
                                    }
                                    .testTag("throttle_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = s.raceGas, tint = if (gasPressed) Color.White else NeonEmerald, modifier = Modifier.size(26.dp))
                                    Text(s.raceGas, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 10-SECOND INTERACTIVE TUTORIAL COACHING BANNER (Top Center)
        if (config.isTutorial) {
            val secsLeft = ((10_000L - tutorialElapsedMs) / 1000L).coerceIn(0L, 10L)
            val (stepTitle, stepDesc, stepColor) = when (tutorialStep) {
                0 -> Triple("1/4 • ACCÉLÉRATION", "Maintenez le bouton GAZ vert qui brille pour démarrer vite !", NeonEmerald)
                1 -> Triple("2/4 • DIRECTION", "Utilisez GAUCHE / DROITE pour doubler les rivaux !", NeonCyan)
                2 -> Triple("3/4 • POUVOIRS & FEU", "Touchez la case brillante pour lancer Surcharge ou Boule de Feu !", NitroAmber)
                else -> Triple("4/4 • DRIFT & PLAGE", "Freinez en virage et suivez le couloir turquoise sur le sable !", PlasmaMagenta)
            }
            if (!tutorialDone) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBg.copy(alpha = 0.88f))
                        .border(2.dp, stepColor.copy(alpha = 0.55f + 0.45f * tutorialPulse), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("tutorial_coaching_banner"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stepTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                            color = stepColor
                        )
                        Text(
                            text = "${secsLeft}s",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CarbonSurface)
                                .clickable { viewModel.completeTutorialRace() }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("tutorial_skip_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Passer", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Text(
                        text = stepDesc,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                    // Crisp live progress bar across the 10-second tutorial
                    Box(
                        modifier = Modifier
                            .width(280.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((tutorialElapsedMs / 10_000f).coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(3.dp))
                                .background(stepColor)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB8040A16)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(CarbonSurface)
                            .border(2.dp, NeonEmerald, RoundedCornerShape(22.dp))
                            .padding(horizontal = 28.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "TUTORIEL TERMINÉ !",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
                            color = NeonEmerald
                        )
                        Text(
                            text = "Direction le menu principal pour vos premières courses !",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Button(
                            onClick = { viewModel.completeTutorialRace() },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonEmerald, contentColor = ObsidianBg),
                            modifier = Modifier.testTag("tutorial_done_button")
                        ) {
                            Text("C'EST PARTI !", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        // SLEEK DARK-GLASS OFFLINE LOCKOUT OVERLAY (no harsh red box, no penalty warning text!)
        if (config.requiresInternet && !isOnline && !hud.finished) {
            val isLiveMp = config.onlineRoomId != null
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xDA060D1A))
                    .pointerInput(Unit) {
                        // Absorb ALL stray taps/drags so player cannot steer/accelerate behind overlay
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false).consume()
                        }
                    }
                    .testTag("offline_lockout_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.64f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xF0101C30), Color(0xF4080F1E))
                            )
                        )
                        .border(1.5.dp, NeonCyan.copy(alpha = 0.62f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(NeonCyan.copy(alpha = 0.14f))
                            .border(1.5.dp, NitroAmber.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = "Signal interrompu",
                            tint = NitroAmber,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "CONNEXION PERDUE",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${offlineSecondsLeft}s",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp),
                        color = NitroAmber
                    )
                    Text(
                        text = if (isLiveMp) "En attente du réseau. La course en direct continue."
                        else "La course est en pause en attendant le retour du réseau.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    NeonActionButton(
                        text = s.raceExit,
                        accent = NeonCyan,
                        secondaryAccent = NitroAmber,
                        testTag = "offline_forfeit_button",
                        onClick = { viewModel.quitRace() },
                        modifier = Modifier.width(180.dp)
                    )
                }
            }
        }

        // FIRST-RACE CONTROL MODE CHOOSER (shown once before first race!)
        if (!hasChosenControls && !config.isTutorial && !hud.finished && !(config.requiresInternet && !isOnline)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.90f))
                    .testTag("first_race_controls_dialog"),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(0.84f),
                    borderColor = NeonCyan,
                    accentGlow = NeonCyan
                ) {
                    Text(
                        text = "CHOISISSEZ VOS COMMANDES",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonCyan,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "À droite : pédales GAZ et FREIN / DRIFT. Choisissez comment tourner :",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ControlChoiceCard(
                            title = "Boutons G / D",
                            subtitle = "Flèches gauche et droite",
                            icon = Icons.Filled.TouchApp,
                            accent = NeonCyan,
                            testTag = "choose_controls_touch",
                            onClick = {
                                viewModel.setControlMode(ControlMode.TOUCH)
                                engine.isPaused = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ControlChoiceCard(
                            title = "Joystick",
                            subtitle = "Stick directionnel fluide",
                            icon = Icons.Filled.SwapHoriz,
                            accent = NeonEmerald,
                            testTag = "choose_controls_joystick",
                            onClick = {
                                viewModel.setControlMode(ControlMode.JOYSTICK)
                                engine.isPaused = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ControlChoiceCard(
                            title = "Inclinaison",
                            subtitle = "Tournez le téléphone",
                            icon = Icons.Filled.ScreenRotation,
                            accent = NitroAmber,
                            testTag = "choose_controls_tilt",
                            onClick = {
                                viewModel.setControlMode(ControlMode.TILT)
                                engine.isPaused = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // PRO MOTORSPORT PAUSE OVERLAY (shows live notice during Online/Amical!)
        if (hasChosenControls && hud.paused && !hud.finished && !(config.requiresInternet && !isOnline)) {
            val isLiveMp = config.onlineRoomId != null
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(ObsidianBg.copy(alpha = 0.84f), Color(0xE8060B16))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xF0121E32), Color(0xF20A1220))))
                        .border(1.5.dp, if (isLiveMp) NitroAmber.copy(alpha = 0.85f) else NeonCyan.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = s.racePausedTitle,
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (isLiveMp) NitroAmber else NeonCyan
                            )
                            Text(
                                text = "${config.trackId.label.uppercase()} • ${if (config.eventDef != null) "S${config.eventDef.chapter}" else if (isLiveMp) s.raceOnlineTag else s.homeQuickRace.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeaderStatPill("POS", "P${hud.position}/${if (hud.isElimination) hud.activeRacersCount else hud.totalRacers}", NitroAmber)
                            HeaderStatPill(s.careerLapsShort, "${hud.lap}/${hud.totalLaps}", NeonCyan)
                            HeaderStatPill(s.raceTime.uppercase(), formatRaceTime(hud.elapsedMs), NeonEmerald)
                        }
                    }

                    if (isLiveMp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(NitroAmber.copy(alpha = 0.16f))
                                .border(1.dp, NitroAmber.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = "COURSE EN DIRECT — Les autres pilotes continuent de rouler pendant votre pause !",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = NitroAmber
                            )
                        }
                    }

                    // Quick 3-mode steering selector
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ControlMode.entries.forEach { mode ->
                            val active = controlMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) NeonCyan.copy(alpha = 0.28f) else ObsidianBg.copy(alpha = 0.72f))
                                    .border(if (active) 2.dp else 1.dp, if (active) NeonCyan else CarbonBorder, RoundedCornerShape(12.dp))
                                    .clickable { viewModel.setControlMode(mode) }
                                    .testTag("pause_control_${mode.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) Color.White else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        NeonActionButton(
                            text = if (musicMuted) "Mus. Off" else "Mus. On",
                            icon = if (musicMuted) Icons.Filled.MusicOff else Icons.Filled.MusicNote,
                            accent = NitroAmber,
                            secondaryAccent = NeonCyan,
                            testTag = "pause_music_button",
                            onClick = { viewModel.toggleMusic() },
                            modifier = Modifier.weight(1f)
                        )
                        NeonActionButton(
                            text = if (sfxMuted) "SFX Off" else "SFX On",
                            icon = if (sfxMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            accent = NeonCyan,
                            secondaryAccent = PlasmaMagenta,
                            testTag = "pause_mute_button",
                            onClick = { viewModel.toggleSfx() },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        NeonActionButton(
                            text = s.raceExit,
                            accent = DangerCrimson,
                            secondaryAccent = PlasmaMagenta,
                            testTag = "pause_exit_button",
                            onClick = { viewModel.quitRace() },
                            modifier = Modifier.weight(0.45f)
                        )
                        NeonActionButton(
                            text = s.raceResume,
                            icon = Icons.Filled.PlayArrow,
                            accent = NeonEmerald,
                            secondaryAccent = NeonCyan,
                            testTag = "pause_resume_button",
                            onClick = { engine.isPaused = false },
                            modifier = Modifier.weight(0.55f)
                        )
                    }
                }
            }
        }

        // CINEMATIC SLOW-MO FINISH CELEBRATION -> SEQUENTIAL 3-STAR REVEAL -> PRO FIN DE COURSE OVERLAY
        if (hud.finished && hud.outcome != null) {
            val out = hud.outcome!!
            val win = out.position == 1 && !out.forfeitedOffline
            val ev = config.eventDef
            val starFlags = remember(out, ev) {
                if (ev != null) ev.evaluateStarFlags(out)
                else Triple(out.position <= 3, out.position <= 2, out.position == 1)
            }
            val earnedCount = listOf(starFlags.first, starFlags.second, starFlags.third).count { it }
            var skipCinematic by remember(out) { mutableStateOf(false) }
            val showMenu = out.forfeitedOffline || skipCinematic || hud.finishCinematicTime >= 3.65f
            var revealedStars by remember(out) { mutableIntStateOf(0) }
            LaunchedEffect(out, starFlags) {
                if (!out.forfeitedOffline) {
                    val flags = listOf(starFlags.first, starFlags.second, starFlags.third)
                    val delays = listOf(650L, 760L, 760L)
                    for (i in flags.indices) {
                        kotlinx.coroutines.delay(delays[i])
                        if (flags[i]) {
                            revealedStars = i + 1
                            viewModel.audioEngine.playStarEarned(i)
                        }
                    }
                }
            }
            val accent = when {
                out.forfeitedOffline -> DangerCrimson
                win -> NitroAmber
                out.position <= 3 -> NeonEmerald
                else -> NeonCyan
            }

            if (!showMenu) {
                // Phase 1: Full unobstructed 3D swooping front camera + popping golden stars at top!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { skipCinematic = true }
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Sleek top finish ribbon
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xD90A1424), accent.copy(alpha = 0.28f), Color(0xD90A1424))
                                    )
                                )
                                .border(1.5.dp, accent.copy(alpha = 0.90f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 24.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = when {
                                    win -> "${s.raceVictory} • P1"
                                    out.position <= 3 -> "PODIUM • P${out.position}"
                                    else -> "${s.raceFinish} • P${out.position}"
                                },
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    letterSpacing = 1.4.sp
                                ),
                                color = accent
                            )
                        }

                        // Sequential animated 3 golden stars popping in one-by-one!
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val flags = listOf(starFlags.first, starFlags.second, starFlags.third)
                            flags.forEachIndexed { idx, earned ->
                                val lit = earned && revealedStars > idx
                                val starScale by androidx.compose.animation.core.animateFloatAsState(
                                    targetValue = if (lit) 1.0f else 0.72f,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = 0.42f,
                                        stiffness = 380f
                                    ),
                                    label = "finishStar$idx"
                                )
                                val sizeDp = if (idx == 1) 46.dp else 38.dp
                                Box(
                                    modifier = Modifier
                                        .size(sizeDp)
                                        .graphicsLayer(scaleX = starScale, scaleY = starScale)
                                        .clip(CircleShape)
                                        .background(if (lit) NitroAmber.copy(alpha = 0.28f) else Color(0x990A1220))
                                        .border(
                                            width = if (lit) 2.dp else 1.dp,
                                            color = if (lit) NitroAmber else Color.White.copy(alpha = 0.25f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Étoile ${idx + 1}",
                                        tint = if (lit) NitroAmber else Color.White.copy(alpha = 0.22f),
                                        modifier = Modifier.size(if (idx == 1) 30.dp else 24.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Subtle tap-to-skip pill at bottom center
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xAA08101E))
                            .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(50))
                            .padding(horizontal = 18.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Toucher pour passer",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            } else {
                // Phase 2: Sleek glassmorphic Fin de Course overlay framing the heroic car orbit behind
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xA6050B16), Color(0xCC060C18))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xE813223A), Color(0xEE09111E))))
                            .border(2.dp, accent.copy(alpha = 0.90f), RoundedCornerShape(24.dp))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Hero Rank Banner + Gold Stars badge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(accent.copy(alpha = 0.24f))
                                        .border(1.5.dp, accent, RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (out.forfeitedOffline) Icons.Filled.WifiOff else Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = when {
                                                out.forfeitedOffline -> "FORFAIT HORS LIGNE"
                                                win -> "VICTOIRE • P1 !"
                                                out.position <= 3 -> "PODIUM • P${out.position}"
                                                else -> "FIN DE COURSE • P${out.position}"
                                            },
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                            ),
                                            color = accent
                                        )
                                        if (!out.forfeitedOffline) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                repeat(3) { i ->
                                                    Icon(
                                                        imageVector = Icons.Filled.Star,
                                                        contentDescription = null,
                                                        tint = if (i < earnedCount) NitroAmber else Color.White.copy(alpha = 0.20f),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${config.trackId.label} • Temps : ${formatRaceTime(out.raceTimeMs)} • Dérapage : ${out.driftScore} pts • K.O. : ${out.takedowns}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                HeaderStatPill("Crédits", "+${out.creditsEarned}", NitroAmber)
                                HeaderStatPill("Fans", "+${out.fansEarned}", PlasmaMagenta)
                                HeaderStatPill("XP", "+${out.xpEarned}", NeonEmerald)
                            }
                        }

                        // Career 3-Star Conditions Breakdown
                        if (ev != null) {
                            val conditions = listOf(
                                Triple(0, ev.star1Label, starFlags.first),
                                Triple(1, ev.star2Label, starFlags.second),
                                Triple(2, ev.star3Label, starFlags.third)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                conditions.forEach { (_, label, earned) ->
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (earned) NitroAmber.copy(alpha = 0.20f) else ObsidianBg.copy(alpha = 0.65f))
                                            .border(1.dp, if (earned) NitroAmber else CarbonBorder, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = if (earned) NitroAmber else Color.White.copy(alpha = 0.20f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = if (earned) Color.White else TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Real-time Standings Arrivals + 5s Continue Lock for Online Races (no fake auto-fill!)
                        val isOnlineRace = config.onlineRoomId != null
                        val vtxFin = remember(s.langCode) { V1013Strings.forLang(s.langCode) }
                        var finishElapsedSec by remember(config.raceSessionId) { mutableStateOf(0f) }
                        var liveStandings by remember(config.raceSessionId) { mutableStateOf(out.standings) }
                        LaunchedEffect(config.raceSessionId, isOnlineRace) {
                            if (!isOnlineRace) return@LaunchedEffect
                            val startMs = System.currentTimeMillis()
                            while (true) {
                                finishElapsedSec = ((System.currentTimeMillis() - startMs) / 1000f).coerceAtLeast(0f)
                                liveStandings = engine.liveStandings()
                                if (liveStandings.isNotEmpty() && liveStandings.all { it.finished || it.isPlayer } && finishElapsedSec >= 6f) {
                                    break
                                }
                                delay(250L)
                            }
                        }
                        val sourceStandings = if (isOnlineRace) liveStandings else out.standings
                        val shownStandings = remember(sourceStandings, isOnlineRace, finishElapsedSec) {
                            RaceFinishRules.visibleStandings(sourceStandings, isOnlineRace, finishElapsedSec)
                        }
                        val waitingForOthers = isOnlineRace && shownStandings.size < sourceStandings.size
                        val continueRemSec = RaceFinishRules.continueSecondsRemaining(isOnlineRace, finishElapsedSec)
                        val continueEnabled = RaceFinishRules.isContinueEnabled(isOnlineRace, finishElapsedSec)

                        // Full Scrollable Standings Table
                        if (sourceStandings.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp, max = 140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianBg.copy(alpha = 0.72f))
                                    .border(1.dp, CarbonBorder, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    items(shownStandings, key = { "${it.position}_${it.name}" }) { row ->
                                        val rowColor = when (row.position) {
                                            1 -> NitroAmber
                                            2 -> TextPrimary
                                            3 -> PlasmaMagenta
                                            else -> TextSecondary
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (row.isPlayer) NeonCyan.copy(alpha = 0.22f)
                                                    else Color.Transparent
                                                )
                                                .border(
                                                    if (row.isPlayer) 1.dp else 0.dp,
                                                    if (row.isPlayer) NeonCyan.copy(alpha = 0.7f) else Color.Transparent,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "P${row.position}",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = rowColor,
                                                modifier = Modifier.width(34.dp)
                                            )
                                            Text(
                                                text = row.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (row.isPlayer) Color.White else TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1.0f)
                                            )
                                            Text(
                                                text = row.carName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonCyan,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(0.95f)
                                            )
                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                modifier = Modifier.width(86.dp)
                                            ) {
                                                Text(
                                                    text = when {
                                                        row.timeMs > 0L && row.finished -> formatRaceTime(row.timeMs)
                                                        row.timeMs > 0L -> "~${formatRaceTime(row.timeMs)}"
                                                        else -> formatRaceTime(out.raceTimeMs)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (row.position == 1) NitroAmber else Color.White,
                                                    textAlign = TextAlign.End,
                                                    maxLines = 1
                                                )
                                                if (row.position > 1 && row.gapMs > 0L) {
                                                    Text(
                                                        text = "+${formatGapMs(row.gapMs)}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                        color = TextSecondary,
                                                        textAlign = TextAlign.End,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (waitingForOthers) {
                                        item(key = "waiting_racers_footer") {
                                            Text(
                                                text = "${vtxFin.waitingRacers} (${shownStandings.size}/${sourceStandings.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NitroAmber,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Rewarded Ad ×2 button: ONLY ad/video icon + "RÉCOMPENSES ×2"
                        val outcomeForBonus = hud.outcome
                        if (outcomeForBonus != null && !outcomeForBonus.forfeitedOffline &&
                            !doubleRewardsClaimed && viewModel.adMobManager != null &&
                            (outcomeForBonus.creditsEarned > 0 || outcomeForBonus.fansEarned > 0)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(NitroAmber.copy(alpha = 0.25f), PlasmaMagenta.copy(alpha = 0.25f))
                                        )
                                    )
                                    .border(1.5.dp, NitroAmber, RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.adMobManager.launchRewardedDoubleRewards {
                                            doubleRewardsClaimed = true
                                            viewModel.claimDoubleRaceRewards(
                                                extraCredits = outcomeForBonus.creditsEarned,
                                                extraFans = outcomeForBonus.fansEarned
                                            )
                                        }
                                    }
                                    .testTag("rewarded_double_rewards_button"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AdIconBadge(tint = NitroAmber, size = 20.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "RÉCOMPENSES ×2",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = NitroAmber
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            if (config.onlineRoomId == null && config.eventDef == null) {
                                NeonActionButton(
                                    text = "Rejouer",
                                    icon = Icons.Filled.Refresh,
                                    accent = NeonCyan,
                                    secondaryAccent = PlasmaMagenta,
                                    testTag = "finish_restart_button",
                                    onClick = { viewModel.launchQuickRace(config.trackId, config.weatherOverride) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            NeonActionButton(
                                text = if (!continueEnabled) {
                                    String.format(vtxFin.continueCountdownFmt, continueRemSec)
                                } else {
                                    "Continuer"
                                },
                                icon = Icons.Filled.PlayArrow,
                                accent = NeonEmerald,
                                secondaryAccent = NeonCyan,
                                enabled = continueEnabled,
                                testTag = "finish_continue_button",
                                onClick = {
                                    val adMgr = viewModel.adMobManager
                                    if (adMgr != null) {
                                        adMgr.showPendingInterstitialIfReady { viewModel.quitRace() }
                                    } else {
                                        viewModel.quitRace()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (showPreRaceLoading) {
            val modeTitle = when {
                config.isElimination -> "ÉLIMINATION"
                config.eventDef != null -> config.eventDef.mode.label.uppercase()
                config.isFriendlyRace -> "AMICAL"
                config.onlineRoomId != null -> "EN LIGNE"
                else -> "COURSE RAPIDE"
            }
            val roster = remember(config.raceSessionId) {
                engine.racersSnapshot().map { it.name }.ifEmpty { listOf(config.playerName) }
            }
            PreRaceLoadingOverlay(
                trackName = config.trackId.label,
                modeLabel = modeTitle,
                rosterNames = roster,
                progress = loadingProgress,
                wipeFraction = loadingWipe
            )
        }
    }
}

private fun formatGapMs(gapMs: Long): String {
    val totalTenths = (gapMs.coerceAtLeast(0L) / 100L)
    val secs = totalTenths / 10L
    val tenths = totalTenths % 10L
    return "${secs}.${tenths}s"
}

@Composable
private fun SteeringHoldButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    tag: String,
    onHeld: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose { onHeld(false) }
    }
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(if (pressed) NeonCyan.copy(alpha = 0.36f) else ObsidianBg.copy(alpha = 0.72f))
            .border(2.dp, NeonCyan.copy(alpha = if (pressed) 1f else 0.85f), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onHeld(true)
                    try {
                        do {
                            val ev = awaitPointerEvent()
                            val active = ev.changes.firstOrNull { it.id == down.id }
                        } while (active != null && active.pressed)
                    } finally {
                        pressed = false
                        onHeld(false)
                    }
                }
            }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDesc, tint = if (pressed) Color.White else NeonCyan, modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun ControlChoiceCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.5.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun SteeringJoystick(
    onSteerChange: (Float) -> Unit
) {
    var targetX by remember { mutableStateOf(0f) }
    var targetY by remember { mutableStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var sizePx by remember { mutableStateOf(androidx.compose.ui.unit.IntSize(300, 300)) }

    // Smoothly spring the handle straight back to exact center (0, 0) the instant the thumb lifts!
    val animatedX by animateFloatAsState(
        targetValue = targetX,
        animationSpec = if (isDragging) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "joystick_x"
    )
    val animatedY by animateFloatAsState(
        targetValue = targetY,
        animationSpec = if (isDragging) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "joystick_y"
    )

    DisposableEffect(Unit) {
        onDispose {
            targetX = 0f
            targetY = 0f
            onSteerChange(0f)
        }
    }

    Box(
        modifier = Modifier
            .size(120.dp)
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.65f))
            .border(2.dp, NeonEmerald.copy(alpha = if (isDragging) 1f else 0.72f), CircleShape)
            .onSizeChanged { sizePx = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    fun applyPos(pos: Offset) {
                        val halfW = (sizePx.width * 0.5f).coerceAtLeast(1f)
                        val halfH = (sizePx.height * 0.5f).coerceAtLeast(1f)
                        val rawX = ((pos.x - halfW) / (halfW * 0.80f)).coerceIn(-1f, 1f)
                        val rawY = ((pos.y - halfH) / (halfH * 0.80f)).coerceIn(-0.40f, 0.40f)
                        // Subtle deadzone + progressive sensitivity curve for smooth straight driving
                        val absX = kotlin.math.abs(rawX)
                        val curvedSteer = if (absX < 0.10f) 0f else {
                            val t = ((absX - 0.10f) / 0.90f).coerceIn(0f, 1f)
                            kotlin.math.sign(rawX) * (t * t * 0.65f + t * 0.35f) * 0.72f
                        }
                        targetX = rawX
                        targetY = rawY
                        onSteerChange(curvedSteer)
                    }
                    applyPos(down.position)
                    try {
                        do {
                            val ev = awaitPointerEvent()
                            val active = ev.changes.firstOrNull { it.id == down.id }
                            if (active != null && active.pressed) {
                                active.consume()
                                applyPos(active.position)
                            }
                        } while (active != null && active.pressed)
                    } finally {
                        isDragging = false
                        targetX = 0f
                        targetY = 0f
                        onSteerChange(0f)
                    }
                }
            }
            .testTag("steering_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val maxMove = size.width * 0.30f
            drawCircle(
                color = NeonEmerald.copy(alpha = 0.14f),
                radius = size.width * 0.38f,
                center = c
            )
            // Subtle center guide ring so the neutral deadzone is clearly visible
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = size.width * 0.08f,
                center = c,
                style = Stroke(width = 2f)
            )
            val knob = Offset(c.x + animatedX * maxMove, c.y + animatedY * maxMove * 0.35f)
            drawCircle(
                color = NeonEmerald.copy(alpha = if (isDragging) 1f else 0.88f),
                radius = size.width * 0.20f,
                center = knob
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = size.width * 0.20f,
                center = knob,
                style = Stroke(width = 3f)
            )
        }
    }
}

@Composable
private fun MiniBadge(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianBg.copy(alpha = 0.78f))
            .border(1.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
    }
}

@Composable
private fun CircularForkMinimap(
    track: TrackGeometry,
    racers: List<Triple<Float, Float, Boolean>>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.56f))
            .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
            .padding(8.dp)
    ) {
        // Draw diverging shortcut / underground / elevated branch forks
        track.minimapBranches.forEach { pts ->
            if (pts.size >= 2) {
                val bPath = Path()
                pts.forEachIndexed { i, (px, pz) ->
                    val x = px * size.width
                    val y = pz * size.height
                    if (i == 0) bPath.moveTo(x, y) else bPath.lineTo(x, y)
                }
                drawPath(bPath, color = Color.Black.copy(alpha = 0.55f), style = Stroke(width = 5.5f, cap = StrokeCap.Round))
                drawPath(bPath, color = NitroAmber.copy(alpha = 0.90f), style = Stroke(width = 2.6f, cap = StrokeCap.Round))
            }
        }
        // Main closed circuit loop
        if (track.minimapPoints.size >= 2) {
            val path = Path()
            track.minimapPoints.forEachIndexed { i, (px, pz) ->
                val x = px * size.width
                val y = pz * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = Color.Black.copy(alpha = 0.6f), style = Stroke(width = 6.5f))
            drawPath(path, color = Color.White.copy(alpha = 0.88f), style = Stroke(width = 3.2f))

            // Start / Finish checkered bar perpendicular to circuit heading at index 0
            val p0 = track.minimapPoints[0]
            val p1 = track.minimapPoints[1]
            val dx = (p1.first - p0.first) * size.width
            val dy = (p1.second - p0.second) * size.height
            val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val nx = -dy / len
            val ny = dx / len
            val sx = p0.first * size.width
            val sy = p0.second * size.height
            val halfBar = 6.5f
            drawLine(
                color = Color.Black,
                start = Offset(sx - nx * halfBar, sy - ny * halfBar),
                end = Offset(sx + nx * halfBar, sy + ny * halfBar),
                strokeWidth = 5.5f,
                cap = StrokeCap.Butt
            )
            drawLine(
                color = Color.White,
                start = Offset(sx - nx * halfBar, sy - ny * halfBar),
                end = Offset(sx, sy),
                strokeWidth = 3.6f,
                cap = StrokeCap.Butt
            )
            drawLine(
                color = NeonEmerald,
                start = Offset(sx, sy),
                end = Offset(sx + nx * halfBar, sy + ny * halfBar),
                strokeWidth = 3.6f,
                cap = StrokeCap.Butt
            )
        }
        // Rivals then player on top
        racers.forEach { (px, pz, isPlayer) ->
            if (!isPlayer) {
                drawCircle(
                    color = PlasmaMagenta,
                    radius = 3.8f,
                    center = Offset(px * size.width, pz * size.height)
                )
            }
        }
        racers.firstOrNull { it.third }?.let { (px, pz, _) ->
            val center = Offset(px * size.width, pz * size.height)
            drawCircle(color = Color.White, radius = 6.8f, center = center)
            drawCircle(color = DangerCrimson, radius = 4.6f, center = center)
        }
    }
}

@Composable
private fun ArcTachometer(
    speedKmh: Int,
    nitroActive: Boolean,
    modifier: Modifier = Modifier
) {
    // Realistic 7-speed gear & RPM curve driven directly by live vehicle speed
    val clampedSpeed = speedKmh.coerceAtLeast(0)
    val gear = when {
        clampedSpeed < 45 -> 1
        clampedSpeed < 85 -> 2
        clampedSpeed < 130 -> 3
        clampedSpeed < 175 -> 4
        clampedSpeed < 220 -> 5
        clampedSpeed < 270 -> 6
        else -> 7
    }
    val gearStart = when (gear) {
        1 -> 0f; 2 -> 42f; 3 -> 82f; 4 -> 125f; 5 -> 170f; 6 -> 215f; else -> 265f
    }
    val gearEnd = when (gear) {
        1 -> 50f; 2 -> 92f; 3 -> 136f; 4 -> 182f; 5 -> 228f; 6 -> 278f; else -> 360f
    }
    val rpmNorm = if (clampedSpeed == 0) 0.08f else {
        (0.28f + ((clampedSpeed - gearStart) / (gearEnd - gearStart)).coerceIn(0f, 1f) * 0.70f).coerceIn(0.08f, 0.99f)
    }
    val smoothRpm by animateFloatAsState(
        targetValue = rpmNorm,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "rpm_needle"
    )
    val nitroArc = (clampedSpeed / 310f).coerceIn(0.12f, 1f)

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.56f))
            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val startDeg = 135f
            val sweepTotal = 270f
            val outerStroke = 5.5f
            val outerPad = 3f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - outerPad * 2f, size.height - outerPad * 2f)
            val topLeft = Offset(outerPad, outerPad)

            // Outer cyan speed / nitro arc
            drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = startDeg,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = if (nitroActive) NeonCyan else Color(0xFF4ADFFF).copy(alpha = 0.88f),
                startAngle = startDeg,
                sweepAngle = sweepTotal * nitroArc,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )

            // Inner RPM scale track with redline sector
            val innerPad = 14f
            val innerSize = androidx.compose.ui.geometry.Size(size.width - innerPad * 2f, size.height - innerPad * 2f)
            val innerTL = Offset(innerPad, innerPad)
            drawArc(
                color = Color.White.copy(alpha = 0.35f),
                startAngle = startDeg,
                sweepAngle = sweepTotal * 0.78f,
                useCenter = false,
                topLeft = innerTL,
                size = innerSize,
                style = Stroke(width = 2.6f)
            )
            drawArc(
                color = DangerCrimson,
                startAngle = startDeg + sweepTotal * 0.78f,
                sweepAngle = sweepTotal * 0.22f,
                useCenter = false,
                topLeft = innerTL,
                size = innerSize,
                style = Stroke(width = 4.2f)
            )

            // Radial tick marks 0..10
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val outerR = size.minDimension * 0.5f - innerPad
            for (t in 0..10) {
                val frac = t / 10f
                val deg = startDeg + frac * sweepTotal
                val rad = deg * (PI.toFloat() / 180f)
                val len = if (t % 2 == 0) 9f else 5.5f
                drawLine(
                    color = if (t >= 8) DangerCrimson else Color.White.copy(alpha = 0.82f),
                    start = Offset(cx + cos(rad) * (outerR - len), cy + sin(rad) * (outerR - len)),
                    end = Offset(cx + cos(rad) * outerR, cy + sin(rad) * outerR),
                    strokeWidth = if (t % 2 == 0) 2.2f else 1.3f,
                    cap = StrokeCap.Round
                )
            }

            // Sweeping glowing orange-red needle
            val needleDeg = startDeg + smoothRpm * sweepTotal
            val nRad = needleDeg * (PI.toFloat() / 180f)
            val needleEnd = Offset(cx + cos(nRad) * (outerR - 2f), cy + sin(nRad) * (outerR - 2f))
            val needleStart = Offset(cx + cos(nRad) * (outerR * 0.42f), cy + sin(nRad) * (outerR * 0.42f))
            drawLine(
                color = if (smoothRpm > 0.78f) DangerCrimson else Color(0xFFFF9636),
                start = needleStart,
                end = needleEnd,
                strokeWidth = 3.8f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = needleStart,
                end = needleEnd,
                strokeWidth = 1.4f,
                cap = StrokeCap.Round
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clampedSpeed",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = if (nitroActive) NeonCyan else Color.White
            )
            Text(
                text = "KM/H",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 1.sp),
                color = Color.White.copy(alpha = 0.72f)
            )
        }
        // Bottom-right gear badge inside tachometer
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 14.dp)
                .size(20.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(NitroAmber.copy(alpha = 0.24f))
                .border(1.dp, NitroAmber.copy(alpha = 0.85f), RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$gear",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = NitroAmber
            )
        }
    }
}
