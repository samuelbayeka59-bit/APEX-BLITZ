package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CareerMode
import com.example.data.CareerResult
import com.example.data.EventType
import com.example.data.GameCatalog
import com.example.data.PlayerProfile
import com.example.data.RacerNameGenerator
import com.example.data.TrackId
import com.example.data.UiState
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.IconButton
import com.example.util.LocalAppStrings
import com.example.util.SeasonalEvents
import com.example.viewmodel.AppViewModel

@Composable
fun CareerScreen(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    BackHandler { viewModel.navigateBack() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val resultsState by viewModel.careerResultsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: PlayerProfile()
    val resultsMap = ((resultsState as? UiState.Success)?.data ?: emptyList<CareerResult>())
        .associateBy { it.eventId }

    val lang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    var selectedMode by remember { androidx.compose.runtime.mutableStateOf(CareerMode.HISTOIRE) }
    val modeEvents = remember(selectedMode) {
        GameCatalog.careerEvents.filter { it.mode == selectedMode }
    }
    val resultsLoaded = resultsState !is UiState.Loading
    val nextEvent = remember(resultsMap, modeEvents) {
        modeEvents.firstOrNull { (resultsMap[it.id]?.stars ?: 0L) < 1L }
    }
    val nextSector = nextEvent?.chapter ?: 1
    val nextTier = (nextSector - 1) / 10

    var selectedTier by remember { mutableIntStateOf(nextTier) } // 0..4 (each has 10 sectors)
    var selectedSector by remember { mutableIntStateOf(nextSector) } // 1..50

    LaunchedEffect(nextEvent?.id, selectedMode, resultsState is UiState.Success) {
        if (resultsState is UiState.Success && nextEvent != null) {
            selectedSector = nextEvent.chapter
            selectedTier = (nextEvent.chapter - 1) / 10
        } else if (nextEvent == null) {
            selectedSector = 1
            selectedTier = 0
        }
    }

    val nextTransition = rememberInfiniteTransition(label = "career_next_glow")
    val glowPulse by nextTransition.animateFloat(
        initialValue = 0.52f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "career_glow_pulse"
    )

    val sectorsInTier = remember(selectedTier) {
        val start = selectedTier * 10 + 1
        (start..(start + 9)).toList()
    }
    val events = remember(selectedSector, modeEvents) {
        modeEvents.filter { it.chapter == selectedSector }
    }
    val totalStars = modeEvents.sumOf { resultsMap[it.id]?.stars ?: 0L }
    val maxStars = modeEvents.size * 3
    val bannerRes = RacerNameGenerator.trackDrawableRes(events.firstOrNull()?.trackId ?: TrackId.NEON_BAY)
    val tierAccent = when (selectedTier) {
        0 -> NeonCyan
        1 -> NeonEmerald
        2 -> NitroAmber
        3 -> PlasmaMagenta
        else -> Color(0xFFFF4D6D)
    }

    val showcaseSlides = remember(selectedSector, selectedTier, events, resultsMap, nextEvent?.id, resultsLoaded) {
        val raw = if (events.isNotEmpty()) events else GameCatalog.careerEvents.take(1)
        val base = raw.sortedByDescending { resultsLoaded && it.id == nextEvent?.id }
        base.mapIndexed { idx, ev ->
            val unlocked = viewModel.isCareerEventUnlocked(ev.id, resultsMap)
            val completed = (resultsMap[ev.id]?.stars ?: 0L) >= 1L
            val isNext = resultsLoaded && unlocked && !completed && ev.id == nextEvent?.id
            val sColor = when (ev.type) {
                EventType.RACE -> NeonCyan
                EventType.DESTRUCTION -> PlasmaMagenta
                EventType.TIME_ATTACK -> NitroAmber
                EventType.BOSS -> NeonEmerald
            }
            FloatingShowcaseSlide(
                id = "career_slide_${ev.id}",
                imageRes = RacerNameGenerator.trackDrawableRes(ev.trackId),
                badge = if (isNext) "${s.careerNext} • S${selectedSector.toString().padStart(2, '0')}" else "S${selectedSector.toString().padStart(2, '0')} • ${idx + 1}/${base.size}",
                metaTag = s.careerTierName(selectedTier).uppercase(),
                title = ev.title.uppercase(),
                subtitle = "${ev.type.label} • ${ev.laps}${s.careerLapsShort} • +${ev.rewardCredits} CR",
                actionLabel = when {
                    !unlocked -> s.careerLocked
                    isNext -> s.careerPlay
                    completed -> s.careerReplay
                    else -> s.careerPlay
                },
                actionIcon = when {
                    !unlocked -> Icons.Filled.Lock
                    completed -> Icons.Filled.Replay
                    else -> Icons.Filled.PlayArrow
                },
                accent = if (isNext) sColor else if (completed) NeonEmerald.copy(alpha = 0.5f) else CarbonBorder,
                secondaryAccent = if (isNext) NeonCyan else CarbonElevated,
                onAction = { if (unlocked) viewModel.launchCareerEvent(ev.id) }
            )
        }
    }

    val activeSeasonalEvent = remember { SeasonalEvents.getActiveEvent() }

    Box(modifier = modifier.fillMaxSize()) {
        FloatingAmbientBackdrop(accentA = tierAccent, accentB = NitroAmber)
        if (activeSeasonalEvent != null) {
            SeasonalParticleOverlay(event = activeSeasonalEvent)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
        // Header with championship stats & tier progress
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${s.careerHeader} • ${s.careerModeLabel(selectedMode.idPrefix)}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(selectedMode.accentHex),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NitroAmber.copy(alpha = 0.14f))
                        .border(1.dp, NitroAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(12.dp))
                    Text("$totalStars / $maxStars", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NitroAmber)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NeonCyan.copy(alpha = 0.14f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${GameCatalog.careerEvents.size} ÉPREUVES",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                        color = NeonCyan,
                        maxLines = 1
                    )
                }
                Text("${profile.fans} ${s.fans}", style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isOnline) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(PlasmaMagenta.copy(alpha = 0.22f))
                            .border(1.dp, PlasmaMagenta.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.WifiOff, contentDescription = null, tint = PlasmaMagenta, modifier = Modifier.size(14.dp))
                        Text(s.offlineBadge, style = MaterialTheme.typography.labelSmall, color = PlasmaMagenta)
                    }
                }
                HeaderStatPill(s.credits, "${profile.credits} CR", NitroAmber)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.horizontalGradient(listOf(NitroAmber.copy(alpha = 0.28f), PlasmaMagenta.copy(alpha = 0.24f))))
                        .border(1.2.dp, NitroAmber, RoundedCornerShape(8.dp))
                        .clickable { viewModel.openCreditShop() }
                        .padding(horizontal = 8.dp)
                        .testTag("career_packs_pro_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "PACKS PRO",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Black),
                        color = NitroAmber,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = { viewModel.openPowerUpBoutique() },
                    modifier = Modifier.testTag("career_powerup_shop_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ShoppingCart,
                        contentDescription = "Boutique Pouvoirs",
                        tint = NeonCyan
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // 5 Career Modes Bar (each with 50 sectors x 3 events = 750 total events!)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(CareerMode.entries) { mode ->
                val isActiveMode = mode == selectedMode
                val mAccent = Color(mode.accentHex)
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isActiveMode) mAccent.copy(alpha = 0.24f) else ObsidianBg.copy(alpha = 0.72f))
                        .border(if (isActiveMode) 1.5.dp else 1.dp, if (isActiveMode) mAccent else CarbonBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            viewModel.audioEngine.playUiClick()
                            selectedMode = mode
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("career_mode_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = s.careerModeLabel(mode.idPrefix),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isActiveMode) Color.White else TextSecondary,
                            maxLines = 1
                        )
                        Text(
                            text = if (mode == CareerMode.GRILLE_30) "30${s.careerRacersShort} • S1–S50" else "S1–S50",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = if (isActiveMode) mAccent else TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Championship Tier Selector Tabs (5 tiers × 10 sectors = 50 sectors!)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(GameCatalog.careerTierNames.indices.toList()) { tIdx ->
                val active = tIdx == selectedTier
                val isNextTierTab = resultsLoaded && nextEvent != null && tIdx == nextTier
                val tColor = when (tIdx) {
                    0 -> NeonCyan; 1 -> NeonEmerald; 2 -> NitroAmber; 3 -> PlasmaMagenta; else -> Color(0xFFFF4D6D)
                }
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                isNextTierTab -> tColor.copy(alpha = if (active) 0.28f else 0.14f + 0.08f * glowPulse)
                                active -> CarbonElevated
                                else -> CarbonElevated.copy(alpha = 0.72f)
                            }
                        )
                        .border(
                            if (isNextTierTab || active) 1.5.dp else 1.dp,
                            when {
                                isNextTierTab -> tColor.copy(alpha = glowPulse)
                                active -> Color.White.copy(alpha = 0.45f)
                                else -> CarbonBorder
                            },
                            RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            viewModel.audioEngine.playUiClick()
                            selectedTier = tIdx
                            selectedSector = if (tIdx == nextTier && nextEvent != null) nextEvent.chapter else tIdx * 10 + 1
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("career_tier_$tIdx"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (isNextTierTab) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(tColor.copy(alpha = glowPulse))
                            )
                        }
                        Text(
                            text = "${tIdx + 1}. ${s.careerTierName(tIdx).uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active || isNextTierTab) FontWeight.Bold else FontWeight.Medium),
                            color = if (active || isNextTierTab) Color.White else TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT COLUMN: Clear Sector Label + Full-height Scrollable Sector Grid (S01–S50, 10 per tier)
            Column(
                modifier = Modifier.weight(0.76f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianBg.copy(alpha = 0.78f))
                        .border(1.dp, tierAccent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SECTEURS S${sectorsInTier.first().toString().padStart(2, '0')}–S${sectorsInTier.last().toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = tierAccent,
                        maxLines = 1
                    )
                    Text(
                        text = "${modeEvents.size} courses",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = TextSecondary,
                        maxLines = 1
                    )
                }

                // 10 Sectors in current Tier (2 per row) — always visible & replayable!
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(sectorsInTier.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pair.forEach { sec ->
                                val secEvents = modeEvents.filter { it.chapter == sec }
                                val secStars = secEvents.sumOf { resultsMap[it.id]?.stars ?: 0L }
                                val secFirstEvent = secEvents.firstOrNull()
                                val secUnlocked = secFirstEvent != null && viewModel.isCareerEventUnlocked(secFirstEvent.id, resultsMap)
                                val isNextSector = resultsLoaded && nextEvent != null && sec == nextEvent.chapter
                                val isCompletedSector = secEvents.isNotEmpty() && secEvents.all { (resultsMap[it.id]?.stars ?: 0L) >= 1L }
                                val active = sec == selectedSector
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .then(
                                            if (isNextSector) {
                                                Modifier.shadow(
                                                    elevation = (4f + 6f * glowPulse).dp,
                                                    shape = RoundedCornerShape(10.dp),
                                                    ambientColor = tierAccent,
                                                    spotColor = tierAccent
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isNextSector -> tierAccent.copy(alpha = 0.22f + 0.14f * glowPulse)
                                                active -> CarbonElevated
                                                isCompletedSector -> ObsidianBg.copy(alpha = 0.85f)
                                                else -> CarbonElevated.copy(alpha = 0.72f)
                                            }
                                        )
                                        .border(
                                            if (isNextSector || active) 1.5.dp else 1.dp,
                                            when {
                                                isNextSector -> tierAccent.copy(alpha = glowPulse)
                                                active -> Color.White.copy(alpha = 0.45f)
                                                isCompletedSector -> NeonEmerald.copy(alpha = 0.30f)
                                                else -> CarbonBorder
                                            },
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            viewModel.audioEngine.playUiClick()
                                            selectedSector = sec
                                        }
                                        .padding(horizontal = 8.dp)
                                        .testTag("career_chapter_$sec"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        when {
                                            isNextSector -> Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(tierAccent.copy(alpha = glowPulse))
                                            )
                                            isCompletedSector -> Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(12.dp))
                                            !secUnlocked -> Icon(Icons.Filled.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(12.dp))
                                        }
                                        Text(
                                            text = "S${sec.toString().padStart(2, '0')}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = when {
                                                isNextSector || active -> Color.White
                                                isCompletedSector -> TextSecondary
                                                secUnlocked -> TextPrimary
                                                else -> TextMuted
                                            },
                                            maxLines = 1
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Icon(
                                            Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = if (secStars > 0L) NitroAmber else CarbonBorder,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = "$secStars/9",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = if (secStars >= 9L) NeonEmerald else TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT COLUMN: Animated 3 Events with explicit 3-star conditions
            AnimatedContent(
                targetState = selectedSector,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1.20f).fillMaxHeight(),
                label = "sector_events"
            ) { _ ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(events, key = { it.id }) { ev ->
                        val unlocked = viewModel.isCareerEventUnlocked(ev.id, resultsMap)
                        val result = resultsMap[ev.id]
                        val completed = (result?.stars ?: 0L) >= 1L
                        val isNextEvent = resultsLoaded && unlocked && !completed && ev.id == nextEvent?.id
                        val typeColor = when (ev.type) {
                            EventType.RACE -> NeonCyan
                            EventType.DESTRUCTION -> PlasmaMagenta
                            EventType.TIME_ATTACK -> NitroAmber
                            EventType.BOSS -> NeonEmerald
                        }
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isNextEvent) {
                                        Modifier.shadow(
                                            elevation = (6f + 8f * glowPulse).dp,
                                            shape = RoundedCornerShape(16.dp),
                                            ambientColor = typeColor,
                                            spotColor = typeColor
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .testTag("career_event_${ev.id}"),
                            borderColor = when {
                                isNextEvent -> typeColor.copy(alpha = 0.72f + 0.28f * glowPulse)
                                completed -> NeonEmerald.copy(alpha = 0.28f)
                                unlocked -> typeColor.copy(alpha = 0.40f)
                                else -> CarbonBorder
                            },
                            accentGlow = if (isNextEvent) typeColor else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Image(
                                        painter = painterResource(RacerNameGenerator.trackDrawableRes(ev.trackId)),
                                        contentDescription = stringResource(R.string.cd_track_preview),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 66.dp, height = 52.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(
                                                1.dp,
                                                when {
                                                    isNextEvent -> typeColor.copy(alpha = glowPulse)
                                                    completed -> NeonEmerald.copy(alpha = 0.35f)
                                                    unlocked -> typeColor.copy(alpha = 0.35f)
                                                    else -> CarbonBorder
                                                },
                                                RoundedCornerShape(8.dp)
                                            )
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(typeColor.copy(alpha = if (isNextEvent) 0.28f else 0.14f))
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    ev.type.label.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                    color = if (completed) typeColor.copy(alpha = 0.72f) else typeColor
                                                )
                                            }
                                            if (ev.totalRacers >= 30) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(NitroAmber.copy(alpha = 0.22f))
                                                        .border(1.dp, NitroAmber.copy(alpha = 0.85f), RoundedCornerShape(5.dp))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        "30 PILOTES",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold),
                                                        color = NitroAmber
                                                    )
                                                }
                                            }
                                            if (ev.noPowerUps) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(Color(0xFFFF4D6D).copy(alpha = 0.22f))
                                                        .border(1.dp, Color(0xFFFF4D6D).copy(alpha = 0.75f), RoundedCornerShape(5.dp))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = "TOP 3 • ${s.careerNoPowerUps} (1er:1★ 2e:2★ 3e:3★)",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold),
                                                        color = Color(0xFFFFC1CC)
                                                    )
                                                }
                                            }
                                            if (isNextEvent) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(typeColor.copy(alpha = 0.26f + 0.20f * glowPulse))
                                                        .border(1.dp, typeColor.copy(alpha = glowPulse), RoundedCornerShape(5.dp))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        s.careerNext,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold),
                                                        color = Color.White
                                                    )
                                                }
                                            } else if (completed) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(NeonEmerald.copy(alpha = 0.12f))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(9.dp))
                                                    Text(
                                                        "TERMINÉ",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                                        color = NeonEmerald
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.weight(1f))
                                            repeat(3) { idx ->
                                                Icon(
                                                    imageVector = Icons.Filled.Star,
                                                    contentDescription = null,
                                                    tint = if ((result?.stars ?: 0L) > idx) NitroAmber else CarbonBorder,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                ev.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = when {
                                                    isNextEvent -> Color.White
                                                    completed -> TextSecondary
                                                    unlocked -> TextPrimary
                                                    else -> TextMuted
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                "${ev.laps}${s.careerLapsShort} • +${ev.rewardCredits} CR",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                                color = if (completed) TextSecondary else NitroAmber,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        // Explicit 3-Star Conditions Strip
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            StarGoalChip(1, ev.star1Label, (result?.stars ?: 0L) >= 1L)
                                            StarGoalChip(2, ev.star2Label, (result?.stars ?: 0L) >= 2L)
                                            StarGoalChip(3, ev.star3Label, (result?.stars ?: 0L) >= 3L)
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                when {
                                    isNextEvent -> {
                                        Box(
                                            modifier = Modifier
                                                .shadow(
                                                    elevation = (8f + 10f * glowPulse).dp,
                                                    shape = RoundedCornerShape(14.dp),
                                                    ambientColor = typeColor,
                                                    spotColor = NeonCyan
                                                )
                                                .border(
                                                    width = 2.dp,
                                                    brush = Brush.horizontalGradient(
                                                        listOf(
                                                            Color.White.copy(alpha = 0.4f + 0.55f * glowPulse),
                                                            typeColor.copy(alpha = glowPulse),
                                                            NeonCyan.copy(alpha = glowPulse)
                                                        )
                                                    ),
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                        ) {
                                            NeonActionButton(
                                                text = s.careerPlay,
                                                icon = Icons.Filled.PlayArrow,
                                                accent = typeColor,
                                                secondaryAccent = NeonCyan,
                                                testTag = "launch_event_${ev.id}",
                                                onClick = { viewModel.launchCareerEvent(ev.id) },
                                                modifier = Modifier.width(116.dp)
                                            )
                                        }
                                    }
                                    unlocked -> {
                                        // Completed (or secondary unlocked): calm flat outlined button so only the next level glows!
                                        Row(
                                            modifier = Modifier
                                                .width(116.dp)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(CarbonElevated.copy(alpha = 0.78f))
                                                .border(1.dp, if (completed) NeonEmerald.copy(alpha = 0.35f) else CarbonBorder, RoundedCornerShape(12.dp))
                                                .clickable { viewModel.launchCareerEvent(ev.id) }
                                                .testTag("launch_event_${ev.id}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = if (completed) Icons.Filled.Replay else Icons.Filled.PlayArrow,
                                                contentDescription = null,
                                                tint = if (completed) TextSecondary else TextPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = if (completed) s.careerReplay else s.careerPlay,
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                                color = if (completed) TextSecondary else TextPrimary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    else -> {
                                        Row(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(ObsidianBg.copy(alpha = 0.72f))
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Filled.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                                            Text("Épreuve préc.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item(key = "career_footer_banners") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (activeSeasonalEvent != null) {
                                SeasonalEventBanner(
                                    event = activeSeasonalEvent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            NeonNativeAdCard(
                                compact = true,
                                title = "Sponsor Carrière",
                                subtitle = "Apex Blitz • Partenaire",
                                modifier = Modifier.weight(if (activeSeasonalEvent != null) 0.9f else 1f)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        AdBannerBar()
        }
    }
}

@Composable
private fun StarGoalChip(index: Int, text: String, achieved: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background((if (achieved) NitroAmber else Color.White).copy(alpha = if (achieved) 0.16f else 0.06f))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Icon(
            Icons.Filled.Star,
            contentDescription = null,
            tint = if (achieved) NitroAmber else TextMuted,
            modifier = Modifier.size(9.dp)
        )
        Text(
            text = "$index:$text",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            color = if (achieved) NitroAmber else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
