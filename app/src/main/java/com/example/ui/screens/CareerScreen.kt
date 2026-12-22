package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.viewmodel.AppViewModel

@Composable
fun CareerScreen(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler { viewModel.navigateBack() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val resultsState by viewModel.careerResultsState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: PlayerProfile()
    val resultsMap = ((resultsState as? UiState.Success)?.data ?: emptyList<CareerResult>())
        .associateBy { it.eventId }

    var selectedTier by remember { mutableIntStateOf(0) } // 0..4 (each has 10 sectors)
    var selectedSector by remember { mutableIntStateOf(1) } // 1..50

    val sectorsInTier = remember(selectedTier) {
        val start = selectedTier * 10 + 1
        (start..(start + 9)).toList()
    }
    val events = remember(selectedSector) {
        GameCatalog.careerEvents.filter { it.chapter == selectedSector }
    }
    val totalStars = resultsMap.values.sumOf { it.stars }
    val maxStars = GameCatalog.careerEvents.size * 3
    val bannerRes = RacerNameGenerator.trackDrawableRes(events.firstOrNull()?.trackId ?: TrackId.NEON_BAY)
    val tierAccent = when (selectedTier) {
        0 -> NeonCyan
        1 -> NeonEmerald
        2 -> NitroAmber
        3 -> PlasmaMagenta
        else -> Color(0xFFFF4D6D)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Header with championship stats & tier progress
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "CARRIÈRE • 50 SECTEURS",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = tierAccent
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NitroAmber.copy(alpha = 0.14f))
                        .border(1.dp, NitroAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(13.dp))
                    Text("$totalStars / $maxStars", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NitroAmber)
                }
                Text("${profile.fans} Fans", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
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
                        Text("HORS LIGNE", style = MaterialTheme.typography.labelSmall, color = PlasmaMagenta)
                    }
                }
                HeaderStatPill("Crédits", "${profile.credits} CR", NitroAmber)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Championship Tier Selector Tabs (5 tiers × 10 sectors = 50 sectors!)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(GameCatalog.careerTierNames.indices.toList()) { tIdx ->
                val active = tIdx == selectedTier
                val tColor = when (tIdx) {
                    0 -> NeonCyan; 1 -> NeonEmerald; 2 -> NitroAmber; 3 -> PlasmaMagenta; else -> Color(0xFFFF4D6D)
                }
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) tColor.copy(alpha = 0.24f) else CarbonElevated.copy(alpha = 0.85f))
                        .border(if (active) 1.5.dp else 1.dp, if (active) tColor else CarbonBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            viewModel.audioEngine.playUiClick()
                            selectedTier = tIdx
                            selectedSector = tIdx * 10 + 1
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("career_tier_$tIdx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${tIdx + 1}. ${GameCatalog.careerTierNames[tIdx].uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                        color = if (active) Color.White else TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // LEFT COLUMN: Sector Hero Banner + Scrollable Sector Grid (10 sectors per tier)
            Column(
                modifier = Modifier.weight(0.80f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, tierAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                ) {
                    Image(
                        painter = painterResource(bannerRes),
                        contentDescription = stringResource(R.string.cd_track_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(ObsidianBg.copy(alpha = 0.25f), ObsidianBg.copy(alpha = 0.94f))))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "SECTEUR ${selectedSector.toString().padStart(2, '0')} / 50 • ${GameCatalog.careerTierNames[selectedTier].uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = NitroAmber
                        )
                        Text(
                            text = events.firstOrNull()?.chapterName?.uppercase() ?: "",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 10 Sectors in current Tier (2 per row)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(sectorsInTier.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pair.forEach { sec ->
                                val secEvents = GameCatalog.careerEvents.filter { it.chapter == sec }
                                val secStars = secEvents.sumOf { resultsMap[it.id]?.stars ?: 0L }
                                val secFirstEvent = secEvents.firstOrNull()
                                val secUnlocked = secFirstEvent != null && viewModel.isCareerEventUnlocked(secFirstEvent.id, resultsMap)
                                val active = sec == selectedSector
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) tierAccent.copy(alpha = 0.28f) else CarbonElevated.copy(alpha = 0.85f))
                                        .border(if (active) 1.5.dp else 1.dp, if (active) tierAccent else CarbonBorder, RoundedCornerShape(10.dp))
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
                                        if (!secUnlocked) {
                                            Icon(Icons.Filled.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(12.dp))
                                        }
                                        Text(
                                            text = "S${sec.toString().padStart(2, '0')}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (active) Color.White else if (secUnlocked) TextPrimary else TextMuted,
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
                        val typeColor = when (ev.type) {
                            EventType.RACE -> NeonCyan
                            EventType.DESTRUCTION -> PlasmaMagenta
                            EventType.TIME_ATTACK -> NitroAmber
                            EventType.BOSS -> NeonEmerald
                        }
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("career_event_${ev.id}"),
                            borderColor = if (unlocked) typeColor else CarbonBorder,
                            accentGlow = if (unlocked && ev.type == EventType.BOSS) typeColor else null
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
                                            .border(1.dp, if (unlocked) typeColor.copy(alpha = 0.65f) else CarbonBorder, RoundedCornerShape(8.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(typeColor.copy(alpha = 0.22f))
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                            ) {
                                                Text(ev.type.label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = typeColor)
                                            }
                                            Text("${ev.laps}T • +${ev.rewardCredits} CR", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = NitroAmber)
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
                                        Text(
                                            ev.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (unlocked) TextPrimary else TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        // Explicit 3-Star Conditions Strip
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            StarGoalChip(1, ev.star1Label, (result?.stars ?: 0L) >= 1L)
                                            StarGoalChip(2, ev.star2Label, (result?.stars ?: 0L) >= 2L)
                                            StarGoalChip(3, ev.star3Label, (result?.stars ?: 0L) >= 3L)
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                if (unlocked) {
                                    NeonActionButton(
                                        text = if (result != null) "Rejouer" else "Jouer",
                                        icon = Icons.Filled.PlayArrow,
                                        accent = typeColor,
                                        secondaryAccent = NeonCyan,
                                        testTag = "launch_event_${ev.id}",
                                        onClick = { viewModel.launchCareerEvent(ev.id) },
                                        modifier = Modifier.width(116.dp)
                                    )
                                } else {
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
            }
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
