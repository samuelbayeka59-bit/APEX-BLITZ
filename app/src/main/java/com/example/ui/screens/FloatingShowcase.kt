package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay

/** Data model for one interactive floating showcase slide (image + badge + button). */
data class FloatingShowcaseSlide(
    val id: String,
    @DrawableRes val imageRes: Int,
    val badge: String,
    val title: String,
    val subtitle: String,
    val actionLabel: String,
    val actionIcon: ImageVector,
    val accent: Color,
    val secondaryAccent: Color,
    val metaTag: String = "",
    val onAction: () -> Unit
)

/**
 * Floating AAA racing showcase carousel:
 * automatically cycles artwork, pills, headlines, and interactive CTA buttons with
 * subtle parallax motion, animated luminous edge sweep, and manual navigation.
 */
@Composable
fun FloatingShowcaseCard(
    slides: List<FloatingShowcaseSlide>,
    modifier: Modifier = Modifier,
    intervalMs: Long = 4600L,
    compact: Boolean = false,
    testTagPrefix: String = "floating_showcase"
) {
    if (slides.isEmpty()) return
    var currentIdx by remember(slides.size) { mutableIntStateOf(0) }
    val safeIdx = currentIdx.coerceIn(0, slides.lastIndex)
    val slide = slides[safeIdx]

    LaunchedEffect(slides.size, intervalMs) {
        if (slides.size <= 1) return@LaunchedEffect
        while (true) {
            delay(intervalMs)
            currentIdx = (currentIdx + 1) % slides.size
        }
    }

    val inf = rememberInfiniteTransition(label = "showcase_fx")
    val sweep by inf.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep"
    )
    val floatY by inf.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "floatY"
    )
    val pulseGlow by inf.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.96f,
        animationSpec = infiniteRepeatable(tween(1150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulseGlow"
    )

    val shape = RoundedCornerShape(if (compact) 16.dp else 20.dp)

    Box(
        modifier = modifier
            .graphicsLayer { translationY = floatY }
            .clip(shape)
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    listOf(
                        slide.accent.copy(alpha = pulseGlow),
                        Color.White.copy(alpha = 0.35f),
                        slide.secondaryAccent.copy(alpha = pulseGlow * 0.85f)
                    )
                ),
                shape = shape
            )
            .clickable { slide.onAction() }
            .testTag("${testTagPrefix}_${slide.id}")
    ) {
        // Cross-fading full-bleed hero artwork
        AnimatedContent(
            targetState = slide,
            transitionSpec = {
                (fadeIn(tween(420)) + scaleIn(tween(520), initialScale = 1.06f)) togetherWith
                    fadeOut(tween(320))
            },
            modifier = Modifier.fillMaxSize(),
            label = "showcase_img"
        ) { active ->
            Image(
                painter = painterResource(active.imageRes),
                contentDescription = active.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layered dark motorsport vignette for crisp typography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x66050B16),
                        0.38f to Color(0x38050B16),
                        0.72f to Color(0xBB060D1B),
                        1.0f to Color(0xF0050A14)
                    )
                )
        )

        // Subtle sweeping diagonal light reflection
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width * sweep
            drawLine(
                brush = Brush.linearGradient(
                    listOf(Color.Transparent, slide.accent.copy(alpha = 0.16f), Color.Transparent),
                    start = Offset(sx - 120f, size.height),
                    end = Offset(sx + 120f, 0f)
                ),
                start = Offset(sx - 120f, size.height),
                end = Offset(sx + 120f, 0f),
                strokeWidth = 76f
            )
        }

        // Top floating pill row + manual prev/next arrows
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 8.dp else 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = slide.badge to slide.accent,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "showcase_badge"
            ) { (badgeText, badgeCol) ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(ObsidianBg.copy(alpha = 0.78f))
                        .border(1.dp, badgeCol.copy(alpha = 0.85f), RoundedCornerShape(50.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(badgeCol.copy(alpha = pulseGlow))
                    )
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (compact) 9.sp else 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        ),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            if (slides.size > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { currentIdx = (safeIdx - 1 + slides.size) % slides.size },
                        modifier = Modifier.testTag("${testTagPrefix}_prev")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(ObsidianBg.copy(alpha = 0.68f))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Précédent",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { currentIdx = (safeIdx + 1) % slides.size },
                        modifier = Modifier.testTag("${testTagPrefix}_next")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(ObsidianBg.copy(alpha = 0.68f))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Suivant",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom floating copy + dynamic action button + slide dots
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                AnimatedContent(
                    targetState = slide,
                    transitionSpec = {
                        (fadeIn(tween(300)) + slideInHorizontally(tween(300)) { it / 6 }) togetherWith
                            (fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { -it / 6 })
                    },
                    modifier = Modifier.weight(1f),
                    label = "showcase_copy"
                ) { active ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (active.metaTag.isNotBlank()) {
                            Text(
                                text = active.metaTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = active.secondaryAccent,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = active.title,
                            style = (if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall).copy(
                                fontWeight = FontWeight.Black,
                                fontStyle = FontStyle.Italic,
                                letterSpacing = 0.8.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = active.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 10.sp else 11.sp),
                            color = active.accent.copy(alpha = 0.96f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                AnimatedContent(
                    targetState = slide,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                    label = "showcase_cta"
                ) { active ->
                    Box(
                        modifier = Modifier
                            .height(if (compact) 48.dp else 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(listOf(active.accent, active.secondaryAccent))
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .clickable { active.onAction() }
                            .padding(horizontal = if (compact) 12.dp else 16.dp)
                            .testTag("${testTagPrefix}_cta_${active.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = active.actionIcon,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = active.actionLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.8.sp
                                ),
                                color = ObsidianBg,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (slides.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slides.forEachIndexed { idx, s ->
                        val active = idx == safeIdx
                        val dotW by animateDpAsState(
                            targetValue = if (active) 22.dp else 7.dp,
                            animationSpec = tween(260),
                            label = "dot_w_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .height(5.dp)
                                .width(dotW)
                                .clip(RoundedCornerShape(50.dp))
                                .background(
                                    if (active) s.accent else Color.White.copy(alpha = 0.34f)
                                )
                        )
                    }
                }
            }
        }
    }
}

/** Compact floating live-status ticker pill cycling motorsport callouts across menu headers. */
@Composable
fun FloatingTickerPill(
    messages: List<String>,
    accent: Color = NeonCyan,
    modifier: Modifier = Modifier
) {
    if (messages.isEmpty()) return
    var idx by remember(messages.size) { mutableIntStateOf(0) }
    LaunchedEffect(messages.size) {
        while (true) {
            delay(3400L)
            idx = (idx + 1) % messages.size
        }
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50.dp))
            .background(ObsidianBg.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(50.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(NitroAmber)
        )
        AnimatedContent(
            targetState = messages[idx.coerceIn(0, messages.lastIndex)],
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(220)) },
            label = "ticker_pill"
        ) { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                ),
                color = Color.White.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Subtle animated ambient neon racing streaks behind menus for cohesive AAA depth. */
@Composable
fun FloatingAmbientBackdrop(
    accentA: Color = NeonCyan,
    accentB: Color = PlasmaMagenta,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "menu_ambient")
    val drift by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift"
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentA.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.width * (0.18f + drift * 0.16f), size.height * 0.22f),
                radius = size.width * 0.36f
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentB.copy(alpha = 0.11f), Color.Transparent),
                center = Offset(size.width * (0.82f - drift * 0.14f), size.height * 0.78f),
                radius = size.width * 0.38f
            )
        )
        // Diagonal subtle racing grid hairlines
        val lineStep = 140f
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(
                color = Color.White.copy(alpha = 0.025f),
                start = Offset(x, size.height),
                end = Offset(x + size.height * 0.55f, 0f),
                strokeWidth = 1.5f
            )
            x += lineStep
        }
    }
}
