package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
            "Préparation des 10 lieux & raccourcis...",
            "Synchronisation des 50 secteurs carrière...",
            "Vérification de la connexion..."
        )
    }
    var stageIdx by remember { mutableIntStateOf(0) }
    var targetProgress by remember { mutableFloatStateOf(0.03f) }
    var waitingForNet by remember { mutableIntStateOf(0) }
    val latestOnline by androidx.compose.runtime.rememberUpdatedState(isOnline)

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
        val minDurationMs = 10_000L
        val startMs = android.os.SystemClock.elapsedRealtime()
        while (true) {
            val elapsed = android.os.SystemClock.elapsedRealtime() - startMs
            val timeFrac = (elapsed.toFloat() / minDurationMs.toFloat()).coerceIn(0f, 1f)
            stageIdx = when {
                timeFrac < 0.22f -> 0
                timeFrac < 0.46f -> 1
                timeFrac < 0.68f -> 2
                timeFrac < 0.86f -> 3
                else -> 4
            }
            if (elapsed < minDurationMs) {
                // Smoothly climb toward 0.92f across the full 10 seconds so it never stalls early or rushes on fast Wi-Fi
                val capped = (timeFrac * 0.92f).coerceIn(0.03f, 0.92f)
                targetProgress = capped
                waitingForNet = if (timeFrac >= 0.86f && !latestOnline) 1 else 0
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
            // Game version neatly displayed in a small pill at the TOP
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(50.dp))
                    .background(ObsidianBg.copy(alpha = 0.62f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50.dp))
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(NeonEmerald.copy(alpha = glowPulse))
                )
                Text(
                    text = "VERSION $versionLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White.copy(alpha = 0.86f)
                )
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

            // Very small studio credit centered at the VERY BOTTOM
            Text(
                text = "Nexus Forge Games",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
            )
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
        // Animated expanding radar rings
        Canvas(modifier = Modifier.size(300.dp)) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val maxR = size.minDimension * 0.48f
            drawCircle(
                color = DangerCrimson.copy(alpha = (1f - ring1) * 0.45f),
                radius = maxR * ring1,
                center = c,
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )
            drawCircle(
                color = PlasmaMagenta.copy(alpha = (1f - ring2) * 0.35f),
                radius = maxR * ring2,
                center = c,
                style = Stroke(width = 2f)
            )
        }

        GlassCard(
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .border(1.5.dp, DangerCrimson.copy(alpha = 0.72f), RoundedCornerShape(22.dp)),
            borderColor = DangerCrimson,
            accentGlow = DangerCrimson
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(DangerCrimson.copy(alpha = 0.22f))
                        .border(2.dp, DangerCrimson.copy(alpha = pulseAlpha), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.WifiOff,
                        contentDescription = "Hors ligne",
                        tint = DangerCrimson,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = "CONNEXION INTERNET REQUISE",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Impossible de se connecter. Vérifiez votre Wi-Fi ou vos données mobiles et réessayez pour accéder aux courses, au garage et à votre profil.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(DangerCrimson.copy(alpha = 0.16f))
                        .border(1.dp, DangerCrimson.copy(alpha = 0.5f), RoundedCornerShape(50.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(DangerCrimson.copy(alpha = pulseAlpha))
                    )
                    Text(
                        text = "EN ATTENTE DU RÉSEAU...",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = DangerCrimson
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
        }

        // Tiny studio credit
        Text(
            text = "Nexus Forge Games",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.6.sp),
            color = Color.White.copy(alpha = 0.42f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}
