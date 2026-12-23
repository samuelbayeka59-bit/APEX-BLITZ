package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    isOnline: Boolean,
    onRetryNetwork: () -> Unit,
    onFinished: () -> Unit
) {
    val stages = remember {
        listOf(
            "Initialisation du moteur 3D...",
            "Chargement des véhicules haute définition...",
            "Préparation des ${com.example.data.TrackId.entries.size} circuits & 6 types de raccourcis...",
            "Synchronisation des 50 secteurs carrière...",
            "Calibration physique, relief & éclairage...",
            "Vérification de la connexion..."
        )
    }
    val previewTracks = remember { com.example.data.TrackId.entries }
    var previewIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1800L)
            previewIdx = (previewIdx + 1) % previewTracks.size
        }
    }
    val tickerMessages = remember {
        listOf(
            "Astuce : 6 types de raccourcis : tunnel, viaduc, off-road, saut, double voie & coupé",
            "Combat : tir avant droit devant, bouton arrière pour viser derrière",
            "Nouveau : Réparation, Bouclier Électrique, Cryo, Canon Rail & Mine IEM",
            "Avertissement : surveillez votre rétroviseur contre les attaques rivales",
            "© 2026 Nexus Forge Games • Tous droits réservés"
        )
    }
    var stageIdx by remember { mutableIntStateOf(0) }
    var tickerIdx by remember { mutableIntStateOf(0) }
    var targetProgress by remember { mutableFloatStateOf(0.03f) }
    var waitingForNet by remember { mutableIntStateOf(0) }
    val latestOnline by androidx.compose.runtime.rememberUpdatedState(isOnline)

    LaunchedEffect(Unit) {
        while (true) {
            delay(2800L)
            tickerIdx = (tickerIdx + 1) % tickerMessages.size
        }
    }

    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "splash_progress"
    )

    val inf = rememberInfiniteTransition(label = "splash_fx")
    val kenBurnsScale by inf.animateFloat(
        initialValue = 1.02f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ken_burns_scale"
    )
    val shimmerX by inf.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val glowPulse by inf.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    LaunchedEffect(Unit) {
        val minDurationMs = 15_000L
        val startMs = android.os.SystemClock.elapsedRealtime()
        while (true) {
            val elapsed = android.os.SystemClock.elapsedRealtime() - startMs
            val timeFrac = (elapsed.toFloat() / minDurationMs.toFloat()).coerceIn(0f, 1f)
            stageIdx = when {
                timeFrac < 0.17f -> 0
                timeFrac < 0.35f -> 1
                timeFrac < 0.54f -> 2
                timeFrac < 0.72f -> 3
                timeFrac < 0.88f -> 4
                else -> 5
            }
            if (elapsed < minDurationMs) {
                // Smoothly climb toward 0.94f across the FULL 15 seconds even when Wi-Fi is fast
                val capped = (timeFrac * 0.94f).coerceIn(0.03f, 0.94f)
                targetProgress = capped
                waitingForNet = if (timeFrac >= 0.88f && !latestOnline) 1 else 0
                delay(120L)
            } else if (!latestOnline) {
                // Hold firmly at 92% until real internet connectivity is available
                targetProgress = 0.92f
                waitingForNet = 1
                delay(250L)
            } else {
                waitingForNet = 0
                targetProgress = 1.0f
                delay(420L)
                onFinished()
                break
            }
        }
    }

    val versionLabel = remember {
        try {
            "v${BuildConfig.VERSION_NAME}"
        } catch (_: Throwable) {
            "v2.5.0"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("splash_screen")
    ) {
        // Full-bleed animated hero key art
        Image(
            painter = painterResource(R.drawable.img_splash_hero_1797900222283),
            contentDescription = "Apex Blitz",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = kenBurnsScale
                    scaleY = kenBurnsScale
                }
        )

        // Cinematic dark vignette gradient for crisp typography legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xAA060B14),
                        0.32f to Color(0x33060B14),
                        0.68f to Color(0x88060B14),
                        1.0f to Color(0xF0050911)
                    )
                )
        )

        // Diagonal animated energy light streaks across the hero art
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width * shimmerX
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, NeonCyan.copy(alpha = 0.20f), Color.Transparent),
                    start = Offset(sx - 180f, size.height),
                    end = Offset(sx + 180f, 0f)
                ),
                start = Offset(sx - 180f, size.height),
                end = Offset(sx + 180f, 0f),
                strokeWidth = 90f
            )
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, NitroAmber.copy(alpha = 0.14f), Color.Transparent),
                    start = Offset(sx - 260f, size.height),
                    end = Offset(sx + 100f, 0f)
                ),
                start = Offset(sx - 260f, size.height),
                end = Offset(sx + 100f, 0f),
                strokeWidth = 36f
            )
        }

        // Safe-area content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            // Top bar: large crisp Nexus Forge Games logo on left, Version pill centered, bold large NFG badge on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xF5FFFFFF), Color(0xE6E8F2FF))
                            )
                        )
                        .border(2.dp, NeonCyan.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                        .padding(6.dp)
                        .testTag("splash_nfg_logo"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo_nfg),
                        contentDescription = "Nexus Forge Games",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(ObsidianBg.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(NeonEmerald.copy(alpha = glowPulse))
                    )
                    Text(
                        text = "VERSION $versionLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xE00C1628), Color(0xE01A2844))
                            )
                        )
                        .border(2.dp, NitroAmber.copy(alpha = 0.88f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .testTag("splash_nfg_wordmark"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "NFG",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            letterSpacing = 4.sp
                        ),
                        color = Color.White
                    )
                }
            }

            // Floating cycling circuit preview card (right side under large NFG badge)
            AnimatedContent(
                targetState = previewTracks[previewIdx],
                transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(320)) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = 36.dp),
                label = "splash_circuit_preview"
            ) { tr ->
                Row(
                    modifier = Modifier
                        .width(228.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBg.copy(alpha = 0.78f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(com.example.data.RacerNameGenerator.trackDrawableRes(tr)),
                        contentDescription = tr.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 68.dp, height = 46.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(9.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "CIRCUIT ${previewIdx + 1}/${previewTracks.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 1.2.sp),
                            color = NitroAmber,
                            maxLines = 1
                        )
                        Text(
                            text = tr.label.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = tr.timeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = NeonCyan,
                            maxLines = 1
                        )
                    }
                }
            }

            // Center-bottom Title & Animated Loading Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.72f)
                    .padding(bottom = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "APEX BLITZ",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 5.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "COMBAT RACING 3D",
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 4.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = NeonCyan.copy(alpha = glowPulse)
                )

                Spacer(Modifier.height(6.dp))

                // Glowing dual-tone progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(50.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(50.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(NeonCyan, Color(0xFF4ADFFF), NitroAmber)
                                )
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (waitingForNet == 1) "En attente de connexion..." else stages[stageIdx],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (waitingForNet == 1) NitroAmber else TextSecondary
                    )
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (waitingForNet == 1) NitroAmber else NeonCyan
                    )
                }
                if (waitingForNet == 1) {
                    Spacer(Modifier.height(4.dp))
                    NeonActionButton(
                        text = "Réessayer",
                        icon = Icons.Filled.Refresh,
                        accent = NeonCyan,
                        secondaryAccent = NitroAmber,
                        testTag = "splash_retry_network_button",
                        onClick = onRetryNetwork,
                        modifier = Modifier.width(180.dp)
                    )
                }
            }

            // Rotating bottom ticker: tips, warnings & © 2026 Nexus Forge Games
            AnimatedContent(
                targetState = tickerMessages[tickerIdx],
                transitionSpec = { fadeIn(tween(380)) togetherWith fadeOut(tween(260)) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                label = "splash_ticker"
            ) { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = if (msg.startsWith("©")) Color.White.copy(alpha = 0.70f) else NeonCyan.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Gorgeous full-screen animated "Connexion Internet Requise" gate shown across the entire app
 * whenever the device loses network connectivity.
 */
@Composable
fun OfflineRequiredOverlay(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "offline_radar")
    val ring1 by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "ring1"
    )
    val ring2 by inf.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "ring2"
    )
    val pulseAlpha by inf.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xF2050912))
            .testTag("offline_required_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle atmospheric background image
        Image(
            painter = painterResource(R.drawable.img_splash_hero_1797900222283),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.18f,
            modifier = Modifier.fillMaxSize()
        )
        // Animated expanding sleek cyan/amber signal rings
        Canvas(modifier = Modifier.size(300.dp)) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val maxR = size.minDimension * 0.48f
            drawCircle(
                color = NeonCyan.copy(alpha = (1f - ring1) * 0.40f),
                radius = maxR * ring1,
                center = c,
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )
            drawCircle(
                color = NitroAmber.copy(alpha = (1f - ring2) * 0.32f),
                radius = maxR * ring2,
                center = c,
                style = Stroke(width = 2f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth(0.60f)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xE8101C30), Color(0xF0080F1E))
                    )
                )
                .border(1.5.dp, NeonCyan.copy(alpha = 0.58f), RoundedCornerShape(24.dp))
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(NeonCyan.copy(alpha = 0.14f))
                    .border(1.5.dp, NitroAmber.copy(alpha = pulseAlpha), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.WifiOff,
                    contentDescription = "Signal interrompu",
                    tint = NitroAmber,
                    modifier = Modifier.size(30.dp)
                )
            }

            Text(
                text = "SIGNAL INTERROMPU",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Vérifiez votre Wi-Fi ou vos données mobiles pour reprendre la session.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(NeonCyan.copy(alpha = 0.12f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.42f), RoundedCornerShape(50.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NitroAmber.copy(alpha = pulseAlpha))
                )
                Text(
                    text = "RECHERCHE DU RÉSEAU...",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = NeonCyan
                )
            }

            Spacer(Modifier.height(2.dp))

            NeonActionButton(
                text = "Réessayer",
                icon = Icons.Filled.Refresh,
                accent = NeonCyan,
                secondaryAccent = NitroAmber,
                testTag = "offline_retry_button",
                onClick = onRetry,
                modifier = Modifier.width(196.dp)
            )
        }

        // Tiny studio credit
        Text(
            text = "© 2026 Nexus Forge Games",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.6.sp),
            color = Color.White.copy(alpha = 0.48f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}
