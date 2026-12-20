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
    val items = listOf(
        Triple(AppScreen.HOME, "Accueil", Pair(Icons.Filled.Home, Icons.Outlined.Home)),
        Triple(AppScreen.CAREER, "Carrière", Pair(Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)),
        Triple(AppScreen.GARAGE, "Garage", Pair(Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar)),
        Triple(AppScreen.MULTIPLAYER, "En ligne", Pair(Icons.Filled.Public, Icons.Outlined.Public))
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
    val items = listOf(
        Triple(AppScreen.HOME, "Accueil", Pair(Icons.Filled.Home, Icons.Outlined.Home)),
        Triple(AppScreen.CAREER, "Carrière", Pair(Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)),
        Triple(AppScreen.GARAGE, "Garage", Pair(Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar)),
        Triple(AppScreen.MULTIPLAYER, "En ligne", Pair(Icons.Filled.Public, Icons.Outlined.Public))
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
    PowerUpType.NITRO -> Icons.Filled.Speed
    PowerUpType.SHUNT -> Icons.Filled.Whatshot
    PowerUpType.BOLT -> Icons.Filled.Bolt
    PowerUpType.BARGE -> Icons.Filled.Star
    PowerUpType.MINE -> Icons.Filled.Whatshot
    PowerUpType.SHIELD -> Icons.Filled.Shield
    PowerUpType.REPAIR -> Icons.Filled.Build
    PowerUpType.SHOCK -> Icons.Filled.Bolt
}

/** Custom illustrated glowing glyph for each of the 8 combat power-ups. */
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
            PowerUpType.NITRO -> {
                // Flame / jet boost icon
                val outer = Path().apply {
                    moveTo(cx, h * 0.08f)
                    cubicTo(w * 0.90f, h * 0.42f, w * 0.85f, h * 0.85f, cx, h * 0.94f)
                    cubicTo(w * 0.15f, h * 0.85f, w * 0.10f, h * 0.42f, cx, h * 0.08f)
                    close()
                }
                drawPath(outer, color = accent)
                val inner = Path().apply {
                    moveTo(cx, h * 0.34f)
                    cubicTo(w * 0.72f, h * 0.56f, w * 0.68f, h * 0.82f, cx, h * 0.90f)
                    cubicTo(w * 0.32f, h * 0.82f, w * 0.28f, h * 0.56f, cx, h * 0.34f)
                    close()
                }
                drawPath(inner, color = Color(0xFFFFEA00))
            }
            PowerUpType.SHUNT -> {
                // Homing missile pointing up-right with fins & flame
                val body = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.66f, h * 0.36f)
                    lineTo(w * 0.64f, h * 0.72f)
                    lineTo(w * 0.84f, h * 0.84f)
                    lineTo(w * 0.62f, h * 0.84f)
                    lineTo(w * 0.38f, h * 0.84f)
                    lineTo(w * 0.16f, h * 0.84f)
                    lineTo(w * 0.36f, h * 0.72f)
                    lineTo(w * 0.34f, h * 0.36f)
                    close()
                }
                drawPath(body, color = Color.White)
                val nose = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.66f, h * 0.36f)
                    lineTo(w * 0.34f, h * 0.36f)
                    close()
                }
                drawPath(nose, color = accent)
                drawCircle(color = Color(0xFFFFB300), radius = w * 0.13f, center = Offset(cx, h * 0.90f))
            }
            PowerUpType.BOLT -> {
                // Classic jagged lightning bolt
                val bolt = Path().apply {
                    moveTo(w * 0.62f, h * 0.06f)
                    lineTo(w * 0.20f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.34f, h * 0.94f)
                    lineTo(w * 0.80f, h * 0.42f)
                    lineTo(w * 0.52f, h * 0.42f)
                    close()
                }
                drawPath(bolt, color = accent)
                drawPath(bolt, color = Color.White, style = Stroke(width = w * 0.06f))
            }
            PowerUpType.BARGE -> {
                // Shockwave blast rings
                drawCircle(color = accent, radius = w * 0.44f, style = Stroke(width = w * 0.08f))
                drawCircle(color = accent.copy(alpha = 0.8f), radius = w * 0.28f, style = Stroke(width = w * 0.07f))
                drawCircle(color = Color(0xFFFFEA00), radius = w * 0.14f)
            }
            PowerUpType.MINE -> {
                // Spiked naval mine
                val r = w * 0.26f
                for (i in 0 until 8) {
                    val ang = (i.toFloat() / 8f) * 2f * PI.toFloat()
                    drawLine(
                        color = accent,
                        start = Offset(cx + cos(ang) * r * 0.8f, cy + sin(ang) * r * 0.8f),
                        end = Offset(cx + cos(ang) * w * 0.46f, cy + sin(ang) * h * 0.46f),
                        strokeWidth = w * 0.09f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(color = Color(0xFF1F161D), radius = r)
                drawCircle(color = accent, radius = r, style = Stroke(width = w * 0.06f))
                drawCircle(color = Color(0xFFFFEA00), radius = w * 0.08f)
            }
            PowerUpType.SHIELD -> {
                // Iconic heraldic shield dome
                val shield = Path().apply {
                    moveTo(cx, h * 0.08f)
                    lineTo(w * 0.86f, h * 0.22f)
                    lineTo(w * 0.80f, h * 0.62f)
                    lineTo(cx, h * 0.94f)
                    lineTo(w * 0.20f, h * 0.62f)
                    lineTo(w * 0.14f, h * 0.22f)
                    close()
                }
                drawPath(shield, color = accent.copy(alpha = 0.88f))
                drawPath(shield, color = Color.White, style = Stroke(width = w * 0.07f))
            }
            PowerUpType.REPAIR -> {
                // Bold medical repair cross
                val bar = w * 0.28f
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(cx - bar * 0.5f, h * 0.10f),
                    size = Size(bar, h * 0.80f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.10f, cy - bar * 0.5f),
                    size = Size(w * 0.80f, bar),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            PowerUpType.SHOCK -> {
                // EMP storm orb + tilted orbits
                drawCircle(color = accent.copy(alpha = 0.85f), radius = w * 0.42f, style = Stroke(width = w * 0.07f))
                val zap = Path().apply {
                    moveTo(w * 0.58f, h * 0.18f)
                    lineTo(w * 0.34f, h * 0.52f)
                    lineTo(w * 0.54f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.82f)
                    lineTo(w * 0.68f, h * 0.46f)
                    lineTo(w * 0.48f, h * 0.46f)
                    close()
                }
                drawPath(zap, color = Color.White)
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
