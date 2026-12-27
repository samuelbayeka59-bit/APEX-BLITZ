package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.example.data.PowerUpType
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.LocalAppStrings
import com.example.viewmodel.AppScreen

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = CarbonBorder,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val bgBrush = if (accentGlow != null) {
        Brush.verticalGradient(listOf(accentGlow.copy(alpha = 0.14f), CarbonSurface.copy(alpha = 0.92f)))
    } else {
        Brush.verticalGradient(listOf(CarbonElevated.copy(alpha = 0.88f), CarbonSurface.copy(alpha = 0.94f)))
    }
    Surface(
        modifier = modifier
            .clip(shape)
            .background(bgBrush, shape)
            .border(BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)), shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        color = Color.Transparent,
        shape = shape
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun NeonActionButton(
    text: String,
    icon: ImageVector? = null,
    accent: Color = NeonCyan,
    secondaryAccent: Color = PlasmaMagenta,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(accent, secondaryAccent))
    } else {
        Brush.horizontalGradient(listOf(CarbonBorder, CarbonElevated))
    }
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(brush, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) ObsidianBg else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) ObsidianBg else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatMeterRow(
    label: String,
    value: Float, // 0..120
    accent: Color = NeonCyan,
    modifier: Modifier = Modifier
) {
    val fraction = (value / 118f).coerceIn(0.05f, 1f)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Text(
                text = value.toInt().toString(),
                style = MaterialTheme.typography.labelLarge,
                color = accent
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ObsidianBg.copy(alpha = 0.85f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.65f), accent)))
            )
        }
    }
}

@Composable
fun ApexBottomNavBar(
    currentScreen: AppScreen,
    onNavigate: (AppScreen) -> Unit
) {
    val s = LocalAppStrings.current
    val items = listOf(
        Triple(AppScreen.HOME, s.navHome, Pair(Icons.Filled.Home, Icons.Outlined.Home)),
        Triple(AppScreen.CAREER, s.navCareer, Pair(Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)),
        Triple(AppScreen.GARAGE, s.navGarage, Pair(Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar)),
        Triple(AppScreen.MULTIPLAYER, s.navOnline, Pair(Icons.Filled.Public, Icons.Outlined.Public))
    )
    Surface(
        color = CarbonSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, CarbonBorder.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(68.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (screen, label, icons) ->
                val active = currentScreen == screen
                val color = if (active) NeonCyan else TextSecondary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onNavigate(screen) }
                        .testTag("nav_${screen.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) NeonCyan.copy(alpha = 0.16f) else Color.Transparent)
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (active) icons.first else icons.second,
                            contentDescription = label,
                            tint = color,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = color,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ApexLandscapeNavRail(
    currentScreen: AppScreen,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val items = listOf(
        Triple(AppScreen.HOME, s.navHome, Pair(Icons.Filled.Home, Icons.Outlined.Home)),
        Triple(AppScreen.CAREER, s.navCareer, Pair(Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)),
        Triple(AppScreen.GARAGE, s.navGarage, Pair(Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar)),
        Triple(AppScreen.MULTIPLAYER, s.navOnline, Pair(Icons.Filled.Public, Icons.Outlined.Public))
    )
    Surface(
        color = CarbonSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, CarbonBorder.copy(alpha = 0.55f)),
        modifier = modifier.width(78.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { (screen, label, icons) ->
                val active = currentScreen == screen
                val color = if (active) NeonCyan else TextSecondary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) NeonCyan.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onNavigate(screen) }
                        .testTag("nav_${screen.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (active) icons.first else icons.second,
                        contentDescription = label,
                        tint = color,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

fun powerUpIcon(type: PowerUpType): ImageVector = when (type) {
    PowerUpType.ARC_VOLT -> Icons.Filled.Bolt
    PowerUpType.PLASMA_LANCE -> Icons.Filled.Whatshot
    PowerUpType.VORTEX_SLAM -> Icons.Filled.Star
    PowerUpType.MAGMA_TRAP -> Icons.Filled.Whatshot
    PowerUpType.HYPER_SURGE -> Icons.Filled.Speed
    PowerUpType.REPAIR_KIT -> Icons.Filled.Build
    PowerUpType.AEGIS_SHIELD -> Icons.Filled.Shield
    PowerUpType.CRYO_PULSE -> Icons.Filled.Bolt
    PowerUpType.RAIL_STRIKE -> Icons.Filled.Bolt
    PowerUpType.SHOCK_MINE -> Icons.Filled.Bolt
    PowerUpType.GRAVITY_WELL -> Icons.Filled.Star
    PowerUpType.PHASE_SHIFT -> Icons.Filled.Speed
    PowerUpType.CRYO_LOCK -> Icons.Filled.Shield
    PowerUpType.POWER_CUT -> Icons.Filled.Bolt
    PowerUpType.VOLT_STORM -> Icons.Filled.Bolt
}

/** Custom illustrated glowing glyph for all 10 Apex Blitz combat power-ups. */
@Composable
fun PowerUpGlyphCanvas(
    type: PowerUpType,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        when (type) {
            PowerUpType.ARC_VOLT -> {
                val leftArc = Path().apply {
                    moveTo(w * 0.28f, h * 0.08f)
                    lineTo(w * 0.14f, h * 0.48f)
                    lineTo(w * 0.42f, h * 0.48f)
                    lineTo(w * 0.24f, h * 0.92f)
                }
                val rightArc = Path().apply {
                    moveTo(w * 0.72f, h * 0.08f)
                    lineTo(w * 0.58f, h * 0.48f)
                    lineTo(w * 0.86f, h * 0.48f)
                    lineTo(w * 0.68f, h * 0.92f)
                }
                drawPath(leftArc, color = accent, style = Stroke(width = w * 0.11f, cap = StrokeCap.Round))
                drawPath(rightArc, color = accent, style = Stroke(width = w * 0.11f, cap = StrokeCap.Round))
                drawPath(leftArc, color = Color.White, style = Stroke(width = w * 0.05f, cap = StrokeCap.Round))
                drawPath(rightArc, color = Color.White, style = Stroke(width = w * 0.05f, cap = StrokeCap.Round))
                drawCircle(color = Color.White, radius = w * 0.11f, center = Offset(cx, cy))
            }
            PowerUpType.PLASMA_LANCE -> {
                val lance = Path().apply {
                    moveTo(cx, h * 0.06f)
                    lineTo(w * 0.80f, h * 0.52f)
                    lineTo(cx, h * 0.40f)
                    lineTo(w * 0.20f, h * 0.52f)
                    close()
                }
                drawPath(lance, color = accent)
                drawCircle(color = accent.copy(alpha = 0.75f), radius = w * 0.24f, center = Offset(cx, h * 0.66f))
                drawCircle(color = Color(0xFFFFEA00), radius = w * 0.13f, center = Offset(cx, h * 0.66f))
                drawCircle(color = Color.White, radius = w * 0.07f, center = Offset(cx, h * 0.62f))
            }
            PowerUpType.VORTEX_SLAM -> {
                drawCircle(color = accent, radius = w * 0.44f, style = Stroke(width = w * 0.09f))
                drawCircle(color = Color(0xFF00E5FF), radius = w * 0.28f, style = Stroke(width = w * 0.07f))
                for (i in 0 until 4) {
                    val ang = (i * 0.5f + 0.25f) * PI.toFloat()
                    drawLine(
                        color = Color.White,
                        start = Offset(cx + cos(ang) * w * 0.12f, cy + sin(ang) * h * 0.12f),
                        end = Offset(cx + cos(ang) * w * 0.46f, cy + sin(ang) * h * 0.46f),
                        strokeWidth = w * 0.07f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(color = Color.White, radius = w * 0.12f)
            }
            PowerUpType.MAGMA_TRAP -> {
                val flame = Path().apply {
                    moveTo(cx, h * 0.08f)
                    cubicTo(w * 0.84f, h * 0.36f, w * 0.88f, h * 0.78f, cx, h * 0.90f)
                    cubicTo(w * 0.12f, h * 0.78f, w * 0.16f, h * 0.36f, cx, h * 0.08f)
                    close()
                }
                drawPath(flame, color = accent)
                drawCircle(color = Color(0xFF2B1208), radius = w * 0.23f, center = Offset(cx, h * 0.68f))
                drawCircle(color = Color(0xFFFFEA00), radius = w * 0.14f, center = Offset(cx, h * 0.68f))
            }
            PowerUpType.HYPER_SURGE -> {
                val topChev = Path().apply {
                    moveTo(w * 0.16f, h * 0.46f)
                    lineTo(cx, h * 0.12f)
                    lineTo(w * 0.84f, h * 0.46f)
                    lineTo(w * 0.70f, h * 0.56f)
                    lineTo(cx, h * 0.32f)
                    lineTo(w * 0.30f, h * 0.56f)
                    close()
                }
                val botChev = Path().apply {
                    moveTo(w * 0.18f, h * 0.82f)
                    lineTo(cx, h * 0.48f)
                    lineTo(w * 0.82f, h * 0.82f)
                    lineTo(w * 0.68f, h * 0.92f)
                    lineTo(cx, h * 0.68f)
                    lineTo(w * 0.32f, h * 0.92f)
                    close()
                }
                drawPath(topChev, color = accent)
                drawPath(botChev, color = Color.White)
            }
            PowerUpType.REPAIR_KIT -> {
                drawCircle(color = accent.copy(alpha = 0.25f), radius = w * 0.44f)
                drawCircle(color = accent, radius = w * 0.44f, style = Stroke(width = w * 0.08f))
                drawLine(Color.White, Offset(cx, h * 0.22f), Offset(cx, h * 0.78f), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.22f, cy), Offset(w * 0.78f, cy), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
            }
            PowerUpType.AEGIS_SHIELD -> {
                val shield = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.84f, h * 0.26f)
                    lineTo(w * 0.76f, h * 0.66f)
                    lineTo(cx, h * 0.92f)
                    lineTo(w * 0.24f, h * 0.66f)
                    lineTo(w * 0.16f, h * 0.26f)
                    close()
                }
                drawPath(shield, color = accent.copy(alpha = 0.32f))
                drawPath(shield, color = accent, style = Stroke(width = w * 0.09f))
                drawCircle(Color.White, radius = w * 0.12f, center = Offset(cx, h * 0.48f))
            }
            PowerUpType.CRYO_PULSE -> {
                for (i in 0 until 3) {
                    val ang = (i * PI.toFloat() / 3f)
                    drawLine(
                        color = accent,
                        start = Offset(cx - cos(ang) * w * 0.42f, cy - sin(ang) * h * 0.42f),
                        end = Offset(cx + cos(ang) * w * 0.42f, cy + sin(ang) * h * 0.42f),
                        strokeWidth = w * 0.10f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(Color.White, radius = w * 0.14f)
            }
            PowerUpType.RAIL_STRIKE -> {
                drawLine(accent, Offset(w * 0.10f, h * 0.86f), Offset(w * 0.90f, h * 0.14f), strokeWidth = w * 0.16f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.10f, h * 0.86f), Offset(w * 0.90f, h * 0.14f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
                drawCircle(accent, radius = w * 0.20f, center = Offset(w * 0.78f, h * 0.24f), style = Stroke(width = w * 0.06f))
            }
            PowerUpType.SHOCK_MINE -> {
                drawCircle(accent.copy(alpha = 0.30f), radius = w * 0.36f)
                drawCircle(accent, radius = w * 0.36f, style = Stroke(width = w * 0.08f))
                for (i in 0 until 6) {
                    val ang = i * (PI.toFloat() / 3f)
                    drawLine(
                        Color.White,
                        Offset(cx + cos(ang) * w * 0.28f, cy + sin(ang) * h * 0.28f),
                        Offset(cx + cos(ang) * w * 0.48f, cy + sin(ang) * h * 0.48f),
                        strokeWidth = w * 0.07f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(Color(0xFF00E5FF), radius = w * 0.12f)
            }
            PowerUpType.GRAVITY_WELL -> {
                drawCircle(Color(0xFF1A0836), radius = w * 0.24f)
                drawCircle(accent, radius = w * 0.44f, style = Stroke(width = w * 0.08f))
                drawCircle(Color.White, radius = w * 0.31f, style = Stroke(width = w * 0.05f))
                drawCircle(accent, radius = w * 0.10f)
            }
            PowerUpType.PHASE_SHIFT -> {
                val p = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.88f, cy)
                    lineTo(cx, h * 0.92f)
                    lineTo(w * 0.12f, cy)
                    close()
                }
                drawPath(p, color = accent.copy(alpha = 0.28f))
                drawPath(p, color = accent, style = Stroke(width = w * 0.09f))
                drawCircle(Color.White, radius = w * 0.14f)
            }
            PowerUpType.CRYO_LOCK -> {
                drawRoundRect(
                    color = accent.copy(alpha = 0.30f),
                    topLeft = Offset(w * 0.16f, h * 0.16f),
                    size = Size(w * 0.68f, h * 0.68f),
                    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.16f, h * 0.16f),
                    size = Size(w * 0.68f, h * 0.68f),
                    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                    style = Stroke(width = w * 0.08f)
                )
                drawLine(Color.White, Offset(w * 0.28f, h * 0.28f), Offset(w * 0.72f, h * 0.72f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(w * 0.72f, h * 0.28f), Offset(w * 0.28f, h * 0.72f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            }
            PowerUpType.POWER_CUT -> {
                val bolt = Path().apply {
                    moveTo(w * 0.56f, h * 0.08f)
                    lineTo(w * 0.24f, h * 0.52f)
                    lineTo(w * 0.50f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.92f)
                    lineTo(w * 0.76f, h * 0.46f)
                    lineTo(w * 0.50f, h * 0.46f)
                    close()
                }
                drawPath(bolt, color = accent)
                drawLine(Color(0xFFFF3358), Offset(w * 0.14f, h * 0.14f), Offset(w * 0.86f, h * 0.86f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
            }
            PowerUpType.VOLT_STORM -> {
                for (dx in listOf(0.24f, 0.50f, 0.76f)) {
                    val bolt = Path().apply {
                        moveTo(w * (dx + 0.06f), h * 0.14f)
                        lineTo(w * (dx - 0.06f), h * 0.52f)
                        lineTo(w * (dx + 0.05f), h * 0.52f)
                        lineTo(w * (dx - 0.05f), h * 0.88f)
                    }
                    drawPath(bolt, color = if (dx == 0.50f) Color.White else accent, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
                }
            }
        }
    }
}

fun parseHexColor(hex: String, fallback: Color = NeonCyan): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

fun formatRaceTime(ms: Long): String {
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val tenths = (ms % 1000L) / 100L
    return String.format("%d:%02d.%d", mins, secs, tenths)
}

@Composable
fun HeaderStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg.copy(alpha = 0.78f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(6.dp))
        Column {
            Text(text = label.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(text = value, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
        }
    }
}
