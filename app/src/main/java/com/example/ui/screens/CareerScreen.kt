package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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

    var selectedChapter by remember { mutableIntStateOf(1) }
    val chapters = listOf(1 to "Rue Néon", 2 to "Canyon", 3 to "Docks", 4 to "Ligne Rouge")
    val events = remember(selectedChapter) {
        GameCatalog.careerEvents.filter { it.chapter == selectedChapter }
    }
    val totalStars = resultsMap.values.sumOf { it.stars }
    val maxStars = GameCatalog.careerEvents.size * 3
    val bannerRes = RacerNameGenerator.trackDrawableRes(events.firstOrNull()?.trackId ?: TrackId.NEON_BAY)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("MODE CARRIÈRE", style = MaterialTheme.typography.headlineMedium, color = NeonCyan)
                Text("${profile.fans} Fans • $totalStars/$maxStars Étoiles", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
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

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // LEFT COLUMN: Chapter Banner + Selector List
            Column(
                modifier = Modifier.weight(0.78f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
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
                            .background(Brush.verticalGradient(listOf(ObsidianBg.copy(alpha = 0.30f), ObsidianBg.copy(alpha = 0.92f))))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Text("LIGUE $selectedChapter / 4", style = MaterialTheme.typography.labelSmall, color = NitroAmber)
                        Text(
                            text = events.firstOrNull()?.chapterName?.uppercase() ?: "",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = events.firstOrNull()?.trackId?.subtitle ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    chapters.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pair.forEach { (num, title) ->
                                val active = num == selectedChapter
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) NeonCyan else CarbonElevated)
                                        .border(1.dp, if (active) NeonCyan else CarbonBorder, RoundedCornerShape(10.dp))
                                        .clickable {
                                            viewModel.audioEngine.playUiClick()
                                            selectedChapter = num
                                        }
                                        .padding(horizontal = 8.dp)
                                        .testTag("career_chapter_$num"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$num. $title",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) ObsidianBg else TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT COLUMN: Scrollable Events List
            LazyColumn(
                modifier = Modifier.weight(1.22f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(events, key = { it.id }) { ev ->
                    val unlocked = profile.fans >= ev.requiredFans || ev.chapter == 1 && ev.requiredFans == 0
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
                                        .size(width = 64.dp, height = 46.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, if (unlocked) typeColor.copy(alpha = 0.6f) else CarbonBorder, RoundedCornerShape(8.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(typeColor.copy(alpha = 0.2f))
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(ev.type.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = typeColor)
                                        }
                                    Spacer(Modifier.width(8.dp))
                                    Text("${ev.laps} tours", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    if (result != null) {
                                        Spacer(Modifier.width(8.dp))
                                        repeat(3) { idx ->
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = null,
                                                tint = if (idx < result.stars) NitroAmber else CarbonBorder,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(ev.title, style = MaterialTheme.typography.titleMedium, color = if (unlocked) TextPrimary else TextMuted)
                                    Text(
                                        text = "+${ev.rewardCredits} CR • +${ev.rewardFans} Fans",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (unlocked) TextSecondary else TextMuted
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            if (unlocked) {
                                NeonActionButton(
                                    text = if (result != null) "Rejouer" else "Jouer",
                                    icon = Icons.Filled.PlayArrow,
                                    accent = typeColor,
                                    secondaryAccent = NeonCyan,
                                    testTag = "launch_event_${ev.id}",
                                    onClick = { viewModel.launchCareerEvent(ev.id) },
                                    modifier = Modifier.width(126.dp)
                                )
                            } else {
                                Row(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ObsidianBg.copy(alpha = 0.7f))
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${ev.requiredFans}", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
