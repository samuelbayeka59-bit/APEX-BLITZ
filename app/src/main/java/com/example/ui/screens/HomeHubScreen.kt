package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GameCatalog
import com.example.data.PlayerProfile
import com.example.data.TrackId
import com.example.data.UiState
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AppScreen
import com.example.viewmodel.AppViewModel

@Composable
fun HomeHubScreen(
    viewModel: AppViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val nexusState by viewModel.nexusAccountState.collectAsStateWithLifecycle()
    val ownedCarsState by viewModel.ownedCarsState.collectAsStateWithLifecycle()
    val musicMuted by viewModel.musicMuted.collectAsStateWithLifecycle()
    val sfxMuted by viewModel.sfxMuted.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: PlayerProfile()
    val nexus = (nexusState as? UiState.Success)?.data
    val (carSpec, ownedCar) = viewModel.currentSelectedCarPair()
    val stats = GameCatalog.effectiveStats(carSpec, ownedCar)
    val carsOwnedCount = (ownedCarsState as? UiState.Success)?.data?.size ?: 1
    val paintColor = parseHexColor(ownedCar.paintHex, NeonCyan)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Compact Landscape Header with Nexus & Game IDs + Music/SFX Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "APEX BLITZ",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonCyan
                    )
                    if (nexus != null && nexus.nexusId.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(NitroAmber.copy(alpha = 0.16f))
                                .border(1.dp, NitroAmber.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = nexus.nexusId,
                                style = MaterialTheme.typography.labelSmall,
                                color = NitroAmber,
                                maxLines = 1
                            )
                        }
                    }
                    if (profile.gamePlayerId.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(NeonCyan.copy(alpha = 0.14f))
                                .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = profile.gamePlayerId,
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = "Pilote : ${profile.displayName} • Niv. ${profile.level}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HeaderStatPill("Crédits", "${profile.credits} CR", NitroAmber)
                HeaderStatPill("Fans", "${profile.fans}", PlasmaMagenta)
                HeaderStatPill("Vict.", "${profile.wins}", NeonEmerald)
                IconButton(
                    onClick = { viewModel.toggleMusic() },
                    modifier = Modifier.testTag("home_music_button")
                ) {
                    Icon(
                        imageVector = if (musicMuted) Icons.Filled.MusicOff else Icons.Filled.MusicNote,
                        contentDescription = stringResource(R.string.cd_music_toggle),
                        tint = if (musicMuted) TextMuted else NitroAmber
                    )
                }
                IconButton(
                    onClick = { viewModel.toggleSfx() },
                    modifier = Modifier.testTag("home_mute_button")
                ) {
                    Icon(
                        imageVector = if (sfxMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(R.string.cd_sfx_toggle),
                        tint = if (sfxMuted) TextMuted else NeonCyan
                    )
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = stringResource(R.string.sign_out),
                        tint = TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 2-COLUMN LANDSCAPE BODY
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // LEFT COLUMN: Hero Quick Race + Quick Circuit Selector
            Column(
                modifier = Modifier
                    .weight(1.18f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .clickable { viewModel.launchQuickRace(TrackId.NEON_BAY) }
                        .testTag("quick_race_hero_card")
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_hero_race),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.38f to ObsidianBg.copy(alpha = 0.45f),
                                    1f to ObsidianBg.copy(alpha = 0.94f)
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50.dp))
                                    .background(PlasmaMagenta.copy(alpha = 0.9f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Bolt, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ACTION IMMÉDIATE", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "COURSE RAPIDE 3D",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Baie Néon • 2 Tours • 8 Bonus",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NeonCyan
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(NeonCyan),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(28.dp))
                        }
                    }
                }

                // Quick Track Strip
                Row(
                    modifier = Modifier.fillMaxWidth().height(76.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrackPreviewTile(
                        trackId = TrackId.NEON_BAY,
                        drawableRes = R.drawable.img_track_neon_bay,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.launchQuickRace(TrackId.NEON_BAY) }
                    )
                    TrackPreviewTile(
                        trackId = TrackId.CANYON_RUN,
                        drawableRes = R.drawable.img_track_canyon_run,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.launchQuickRace(TrackId.CANYON_RUN) }
                    )
                    TrackPreviewTile(
                        trackId = TrackId.MIDNIGHT_DOCKS,
                        drawableRes = R.drawable.img_track_neon_bay,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.launchQuickRace(TrackId.MIDNIGHT_DOCKS) }
                    )
                    TrackPreviewTile(
                        trackId = TrackId.REDLINE_GORGE,
                        drawableRes = R.drawable.img_track_canyon_run,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.launchQuickRace(TrackId.REDLINE_GORGE) }
                    )
                }
            }

            // RIGHT COLUMN: Career / Online + Equipped Car
            Column(
                modifier = Modifier
                    .weight(0.88f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(0.95f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("home_career_card"),
                        borderColor = NitroAmber,
                        accentGlow = NitroAmber,
                        onClick = { viewModel.navigateTo(AppScreen.CAREER) }
                    ) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.weight(1f))
                        Text("CARRIÈRE", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("4 Ligues • 12 Épreuves", style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                    }

                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("home_multiplayer_card"),
                        borderColor = PlasmaMagenta,
                        accentGlow = PlasmaMagenta,
                        onClick = { viewModel.navigateTo(AppScreen.MULTIPLAYER) }
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = PlasmaMagenta, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.weight(1f))
                        Text("EN LIGNE", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Salons & Classement", style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                    }
                }

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.05f)
                        .testTag("home_garage_card"),
                    borderColor = paintColor,
                    onClick = { viewModel.navigateTo(AppScreen.GARAGE) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(paintColor.copy(alpha = 0.2f))
                                    .border(1.dp, paintColor, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = paintColor, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(carSpec.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
                                Text(
                                    "$carsOwnedCount/${GameCatalog.cars.size} débloquées",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Text("GARAGE", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMeterRow("Vitesse", stats[0], NeonCyan, Modifier.weight(1f))
                        StatMeterRow("Accél.", stats[1], PlasmaMagenta, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackPreviewTile(
    trackId: TrackId,
    drawableRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, CarbonBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("track_quick_${trackId.name.lowercase()}")
    ) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = stringResource(R.string.cd_track_preview),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.90f))))
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(7.dp)
        ) {
            Text(
                trackId.label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Speed, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(10.dp))
                Spacer(Modifier.width(3.dp))
                Text("Jouer", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
            }
        }
    }
}
