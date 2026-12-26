package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import com.example.data.CarSpec
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.PlayerProfile
import com.example.data.RacerNameGenerator
import com.example.data.TimeOfDayWeather
import com.example.data.TrackId
import com.example.data.UiState
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.AppLanguage
import com.example.util.AppLocale
import com.example.util.NotificationHelper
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
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val lang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val langCode by viewModel.languageCode.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: viewModel.currentProfile()
    val nexus = (nexusState as? UiState.Success)?.data
    val ownedCars = (ownedCarsState as? UiState.Success)?.data ?: emptyList()
    val (carSpec, ownedCar) = viewModel.currentSelectedCarPair()
    val stats = GameCatalog.effectiveStats(carSpec, ownedCar)
    val carsOwnedCount = ownedCars.size.coerceAtLeast(1)
    val paintColor = parseHexColor(ownedCar.paintHex, NeonCyan)

    var selectedTrackForLaunch by remember { mutableStateOf<TrackId?>(null) }
    var showEditPseudoDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val hubPulse = rememberInfiniteTransition(label = "hub_pulse")
    val playScale by hubPulse.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "play_scale"
    )
    val heroGlowAlpha by hubPulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "hero_glow"
    )

    val showcaseSlides = remember(carSpec.id, profile.level, isOnline) {
        listOf(
            FloatingShowcaseSlide(
                id = "quick",
                imageRes = R.drawable.img_hero_race,
                badge = "COURSE RAPIDE 3D",
                metaTag = "10 PILOTES • 10 CIRCUITS • MÉTÉO",
                title = "APEX BLITZ • CIRCUIT LIBRE",
                subtitle = "Tunnels, viaducs, off-road, sauts, double voie & coupés",
                actionLabel = "JOUER",
                actionIcon = Icons.Filled.PlayArrow,
                accent = NeonCyan,
                secondaryAccent = NeonEmerald,
                onAction = { selectedTrackForLaunch = TrackId.NEON_BAY }
            ),
            FloatingShowcaseSlide(
                id = "career",
                imageRes = RacerNameGenerator.trackDrawableRes(TrackId.CANYON_RUN),
                badge = "CHAMPIONNAT",
                metaTag = "50 SECTEURS • 150 ÉPREUVES",
                title = "MODE CARRIÈRE PRO",
                subtitle = "Débloquez 7 circuits exclusifs & battez les Boss",
                actionLabel = "DÉFIER",
                actionIcon = Icons.Filled.EmojiEvents,
                accent = NitroAmber,
                secondaryAccent = PlasmaMagenta,
                onAction = { viewModel.navigateTo(AppScreen.CAREER) }
            ),
            FloatingShowcaseSlide(
                id = "online",
                imageRes = RacerNameGenerator.trackDrawableRes(TrackId.MIDNIGHT_DOCKS),
                badge = if (isOnline) "SERVEUR LIVE" else "HORS LIGNE",
                metaTag = "10 JOUEURS • AMIS & CLASSEMENT",
                title = "ARÈNE MONDIALE",
                subtitle = "Matchmaking temps réel & courses privées sur invitation",
                actionLabel = "EN LIGNE",
                actionIcon = Icons.Filled.Public,
                accent = PlasmaMagenta,
                secondaryAccent = NeonCyan,
                onAction = { viewModel.navigateTo(AppScreen.MULTIPLAYER) }
            ),
            FloatingShowcaseSlide(
                id = "garage",
                imageRes = R.drawable.img_garage_bay,
                badge = "SHOWROOM 3D",
                metaTag = "$carsOwnedCount/${GameCatalog.cars.size} VÉHICULES • ${carSpec.category}",
                title = carSpec.name.uppercase(),
                subtitle = "${GameCatalog.topSpeedKmh(stats)} km/h • Peinture, livrées & jantes",
                actionLabel = "GARAGE",
                actionIcon = Icons.Filled.DirectionsCar,
                accent = paintColor,
                secondaryAccent = NeonCyan,
                onAction = { viewModel.navigateTo(AppScreen.GARAGE) }
            )
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        FloatingAmbientBackdrop(accentA = NeonCyan, accentB = PlasmaMagenta)
        Column(
            modifier = Modifier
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
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showEditPseudoDialog = true }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                        .testTag("edit_pseudo_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Pilote : ${profile.displayName} • Niv. ${profile.level}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Modifier le pseudo",
                        tint = NeonCyan,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HeaderStatPill(lang.credits, "${profile.credits} CR", NitroAmber)
                HeaderStatPill(lang.fans, "${profile.fans}", PlasmaMagenta)
                HeaderStatPill(lang.wins, "${profile.wins}", NeonEmerald)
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
                    onClick = { showSettingsDialog = true },
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = lang.settings,
                        tint = NeonCyan
                    )
                }
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg.copy(alpha = 0.65f))
                        .border(1.dp, CarbonBorder, RoundedCornerShape(10.dp))
                        .clickable(onClick = onSignOut)
                        .padding(horizontal = 8.dp)
                        .testTag("sign_out_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = lang.account,
                        tint = NitroAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = lang.account,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        FloatingTickerPill(
            messages = listOf(
                "15 circuits pros avec dénivelé, banking et 6 types de raccourcis",
                "Nouveaux pouvoirs : Réparation, Bouclier Électrique, Cryo, Canon Rail & Mine IEM",
                "Course rapide : 3 circuits libres immédiats • 12 à débloquer en Carrière",
                "Mode En Ligne : affrontez 9 pilotes en direct ou invitez vos amis"
            ),
            accent = NeonCyan,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        // 2-COLUMN LANDSCAPE BODY
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // LEFT COLUMN: Hero Quick Race + Scrollable 8-Circuit Selector
            Column(
                modifier = Modifier
                    .weight(1.18f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FloatingShowcaseCard(
                    slides = showcaseSlides,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("quick_race_hero_card"),
                    intervalMs = 4600L,
                    testTagPrefix = "home_spotlight"
                )

                // Scrollable 8-Track Strip with Free/Paid badges & dedicated artwork
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(TrackId.entries) { tid ->
                        TrackPreviewTile(
                            trackId = tid,
                            drawableRes = RacerNameGenerator.trackDrawableRes(tid),
                            modifier = Modifier.width(126.dp),
                            onClick = {
                                if (tid.quickRaceFree) {
                                    selectedTrackForLaunch = tid
                                } else {
                                    viewModel.launchQuickRace(tid)
                                }
                            }
                        )
                    }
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
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, if (isOnline) NitroAmber else CarbonBorder, RoundedCornerShape(16.dp))
                            .clickable { viewModel.navigateTo(AppScreen.CAREER) }
                            .testTag("home_career_card")
                    ) {
                        Image(
                            painter = painterResource(RacerNameGenerator.trackDrawableRes(TrackId.REDLINE_GORGE)),
                            contentDescription = "Mode Carrière",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(ObsidianBg.copy(alpha = 0.42f), ObsidianBg.copy(alpha = 0.94f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(NitroAmber.copy(alpha = 0.24f))
                                        .border(1.dp, NitroAmber, RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(18.dp))
                                }
                                if (!isOnline) {
                                    Icon(Icons.Filled.WifiOff, contentDescription = "Hors ligne", tint = PlasmaMagenta, modifier = Modifier.size(14.dp))
                                }
                            }
                            Column {
                                Text(lang.career.uppercase(), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    if (isOnline) "5 Modes • 50 Secteurs • 30J" else lang.offlineRequired,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOnline) NitroAmber else PlasmaMagenta,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, if (isOnline) PlasmaMagenta else CarbonBorder, RoundedCornerShape(16.dp))
                            .clickable { viewModel.navigateTo(AppScreen.MULTIPLAYER) }
                            .testTag("home_multiplayer_card")
                    ) {
                        Image(
                            painter = painterResource(RacerNameGenerator.trackDrawableRes(TrackId.SKY_BRIDGE)),
                            contentDescription = "Mode En Ligne",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(ObsidianBg.copy(alpha = 0.42f), ObsidianBg.copy(alpha = 0.94f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(PlasmaMagenta.copy(alpha = 0.24f))
                                        .border(1.dp, PlasmaMagenta, RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Public, contentDescription = null, tint = PlasmaMagenta, modifier = Modifier.size(18.dp))
                                }
                                if (!isOnline) {
                                    Icon(Icons.Filled.WifiOff, contentDescription = "Hors ligne", tint = PlasmaMagenta, modifier = Modifier.size(14.dp))
                                }
                            }
                            Column {
                                Text("EN LIGNE", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    if (isOnline) "10 Joueurs Live • Amis" else "Internet requis",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOnline) NeonCyan else PlasmaMagenta,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.05f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.5.dp, paintColor.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                        .clickable { viewModel.navigateTo(AppScreen.GARAGE) }
                        .testTag("home_garage_card")
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_garage_bay),
                        contentDescription = "Garage 3D",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(ObsidianBg.copy(alpha = 0.45f), ObsidianBg.copy(alpha = 0.94f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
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
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(carSpec.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
                                    val cClass = GameCatalog.carClass(carSpec)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color(cClass.hexColor).copy(alpha = 0.24f))
                                            .border(1.dp, Color(cClass.hexColor), RoundedCornerShape(5.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = cClass.label.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold),
                                            color = Color.White
                                        )
                                    }
                                }
                                Text(
                                    "$carsOwnedCount/${GameCatalog.cars.size} • ${GameCatalog.topSpeedKmh(stats)} km/h",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Text(lang.garage.uppercase(), style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMeterRow("Vitesse", stats[0], NeonCyan, Modifier.weight(1f))
                        StatMeterRow("Accél.", stats[1], PlasmaMagenta, Modifier.weight(1f))
                        StatMeterRow("Nitro", stats[4], NitroAmber, Modifier.weight(1f))
                    }
                }
            }
        }
        }
    }
    }

    selectedTrackForLaunch?.let { trackId ->
        PreRaceCarPickerDialog(
            trackId = trackId,
            credits = profile.credits,
            currentSelectedId = profile.selectedCarId,
            ownedCars = ownedCars,
            onDismiss = { selectedTrackForLaunch = null },
            onStartRace = { spec, weather ->
                if (spec.id != profile.selectedCarId) {
                    viewModel.selectCar(spec)
                }
                selectedTrackForLaunch = null
                viewModel.launchQuickRace(trackId, weather)
            }
        )
    }

    if (showEditPseudoDialog) {
        EditPseudoDialog(
            currentName = profile.displayName,
            onDismiss = { showEditPseudoDialog = false },
            onSave = { newName ->
                showEditPseudoDialog = false
                viewModel.updatePlayerDisplayName(newName)
            }
        )
    }

    if (showSettingsDialog) {
        SettingsLanguageDialog(
            lang = lang,
            selectedCode = langCode,
            musicMuted = musicMuted,
            sfxMuted = sfxMuted,
            onToggleMusic = { viewModel.toggleMusic() },
            onToggleSfx = { viewModel.toggleSfx() },
            onSelectLanguage = { code -> viewModel.setLanguage(code) },
            onDismiss = { showSettingsDialog = false }
        )
    }
}

@Composable
private fun SettingsLanguageDialog(
    lang: AppLanguage,
    selectedCode: String,
    musicMuted: Boolean,
    sfxMuted: Boolean,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val notifGranted = remember { NotificationHelper.hasNotificationPermission(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonElevated,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lang.settings.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(ObsidianBg.copy(alpha = 0.85f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(50.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = com.example.BuildConfig.VERSION_NAME,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (!musicMuted) NeonCyan.copy(alpha = 0.16f) else ObsidianBg)
                            .border(1.dp, if (!musicMuted) NeonCyan else CarbonBorder, RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleMusic)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(if (musicMuted) Icons.Filled.MusicOff else Icons.Filled.MusicNote, contentDescription = null, tint = if (musicMuted) TextMuted else NeonCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(lang.music, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (!sfxMuted) NitroAmber.copy(alpha = 0.16f) else ObsidianBg)
                            .border(1.dp, if (!sfxMuted) NitroAmber else CarbonBorder, RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleSfx)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(if (sfxMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = if (sfxMuted) TextMuted else NitroAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(lang.soundFx, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                    }
                }
                Text(
                    text = "${lang.notifications} : ${if (notifGranted) "ON" else "OFF"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (notifGranted) NeonEmerald else TextMuted
                )
                Text(
                    text = "${lang.language.uppercase()} (20)",
                    style = MaterialTheme.typography.labelLarge,
                    color = NitroAmber
                )
                val rows = remember { AppLocale.supportedLanguages.chunked(2) }
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { option ->
                            val isSelected = option.code == selectedCode
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) NeonCyan.copy(alpha = 0.20f) else ObsidianBg.copy(alpha = 0.72f))
                                    .border(1.dp, if (isSelected) NeonCyan else CarbonBorder, RoundedCornerShape(10.dp))
                                    .clickable { onSelectLanguage(option.code) }
                                    .padding(horizontal = 10.dp)
                                    .testTag("lang_option_${option.code}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = option.nativeName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) NeonCyan else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(lang.close, color = NeonCyan)
            }
        }
    )
}

@Composable
private fun EditPseudoDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember(currentName) { mutableStateOf(currentName) }
    val trimmed = text.trim()
    val valid = trimmed.length in 3..20

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonElevated,
        title = {
            Text(
                text = "MODIFIER MON PSEUDO",
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Votre nouveau pseudo sera synchronisé dans ce jeu et sur tous vos autres jeux liés au compte.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 20) text = it },
                    singleLine = true,
                    label = { Text("Nouveau pseudo") },
                    supportingText = {
                        Text(
                            text = if (valid) "${trimmed.length}/20 caractères" else "Entre 3 et 20 caractères",
                            color = if (valid) TextMuted else NitroAmber
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = CarbonBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = NeonCyan
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_pseudo_input")
                )
            }
        },
        confirmButton = {
            NeonActionButton(
                text = "ENREGISTRER",
                icon = Icons.Filled.Check,
                accent = NeonEmerald,
                secondaryAccent = NeonCyan,
                testTag = "save_pseudo_button",
                onClick = { if (valid) onSave(trimmed) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun TrackPreviewTile(
    trackId: TrackId,
    drawableRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLocked = !trackId.quickRaceFree
    val biomeTag = when (trackId) {
        TrackId.NEON_BAY -> "CÔTE"
        TrackId.HIGHWAY_SIERRA -> "SIERRA"
        TrackId.CANYON_RUN -> "CANYON"
        TrackId.MIDNIGHT_DOCKS -> "CRÉPUSC."
        TrackId.CONTAINER_PORT -> "CONTEN."
        TrackId.REDLINE_GORGE -> "ALPES"
        TrackId.ALPINE_SNOW -> "NEIGE"
        TrackId.METRO_TUNNEL -> "MÉTRO"
        TrackId.SKY_BRIDGE -> "PONT"
        TrackId.SOLAR_DESERT -> "COUCHANT"
        TrackId.SUNSET_SUBURBS -> "QUARTIER"
        TrackId.STORM_COAST -> "ORAGE"
        TrackId.SAKURA_PASS -> "SAKURA"
        TrackId.EMERALD_JUNGLE -> "JUNGLE"
        TrackId.REDWOOD_FOREST -> "FORÊT"
    }
    val borderTint = when {
        isLocked -> CarbonBorder
        trackId.hasRain -> NeonCyan.copy(alpha = 0.72f)
        trackId.hasTunnel -> NitroAmber.copy(alpha = 0.72f)
        trackId.hasBridge -> PlasmaMagenta.copy(alpha = 0.72f)
        else -> NeonEmerald.copy(alpha = 0.72f)
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, borderTint, RoundedCornerShape(12.dp))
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
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBg.copy(alpha = if (isLocked) 0.56f else 0.16f),
                            ObsidianBg.copy(alpha = if (isLocked) 0.96f else 0.94f)
                        )
                    )
                )
        )
        // Top-left circuit biome badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(5.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(ObsidianBg.copy(alpha = 0.84f))
                .border(1.dp, borderTint, RoundedCornerShape(6.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = biomeTag,
                style = MaterialTheme.typography.labelSmall,
                color = if (isLocked) TextMuted else NeonCyan,
                maxLines = 1
            )
        }
        // Top-right lock badge for Career-only tracks OR time / weather tag
        if (isLocked) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianBg.copy(alpha = 0.88f))
                    .border(1.dp, NitroAmber.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(9.dp))
                Text("CARRIÈRE", style = MaterialTheme.typography.labelSmall, color = NitroAmber, maxLines = 1)
            }
        } else {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianBg.copy(alpha = 0.78f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (trackId.hasRain) {
                    Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(9.dp))
                    Spacer(Modifier.width(2.dp))
                }
                Text(trackId.timeLabel, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
            }
        }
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
                Text(
                    trackId.featureTags.joinToString(" • ").ifBlank { "5 Raccourcis" },
                    style = MaterialTheme.typography.labelSmall,
                    color = NitroAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PreRaceCarPickerDialog(
    trackId: TrackId,
    credits: Long,
    currentSelectedId: String,
    ownedCars: List<OwnedCar>,
    onDismiss: () -> Unit,
    onStartRace: (CarSpec, TimeOfDayWeather) -> Unit
) {
    val garageCars = remember(ownedCars) {
        val list = ownedCars.map { owned -> GameCatalog.carById(owned.carModelId) to owned }
        if (list.isNotEmpty()) list
        else {
            val fallback = GameCatalog.carById("apex_gtr")
            listOf(
                fallback to OwnedCar(
                    carModelId = fallback.id,
                    paintHex = fallback.defaultPaint,
                    rimHex = fallback.defaultRim,
                    underglowHex = fallback.defaultUnderglow
                )
            )
        }
    }

    var pickedId by remember(currentSelectedId, garageCars) {
        mutableStateOf(
            garageCars.firstOrNull { it.first.id == currentSelectedId }?.first?.id
                ?: garageCars.first().first.id
        )
    }
    var selectedWeather by remember { mutableStateOf(TimeOfDayWeather.AUTO) }

    val (spec, owned) = garageCars.firstOrNull { it.first.id == pickedId } ?: garageCars.first()
    val stats = GameCatalog.effectiveStats(spec, owned)
    val accent = parseHexColor(owned.paintHex, NeonCyan)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PRÉPARATION COURSE RAPIDE", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        "${garageCars.size} véhicule${if (garageCars.size > 1) "s" else ""} dans votre garage • 10 pilotes",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
                HeaderStatPill("Crédits", "$credits CR", NitroAmber)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // TOP: Only owned vehicles + selected vehicle stats
                Text("VOS VÉHICULES (${garageCars.size})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(garageCars, key = { it.first.id }) { (car, carOwned) ->
                        val selected = car.id == pickedId
                        val chipAccent = parseHexColor(carOwned.paintHex, NeonCyan)
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) chipAccent.copy(alpha = 0.24f) else CarbonElevated)
                                .border(1.dp, if (selected) chipAccent else CarbonBorder, RoundedCornerShape(10.dp))
                                .clickable { pickedId = car.id }
                                .padding(horizontal = 12.dp)
                                .testTag("picker_car_${car.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    car.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) TextPrimary else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg.copy(alpha = 0.80f))
                        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(spec.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("Catégorie ${spec.category}", style = MaterialTheme.typography.labelSmall, color = accent)
                            }
                            Text(
                                text = "${GameCatalog.topSpeedKmh(stats)} km/h • 0-100 : ${GameCatalog.zeroToHundredSec(stats)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NitroAmber
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatMeterRow("Vitesse", stats[0], NeonCyan, Modifier.weight(1f))
                            StatMeterRow("Accél.", stats[1], PlasmaMagenta, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatMeterRow("Tenue", stats[2], NitroAmber, Modifier.weight(1f))
                            StatMeterRow("Blindage", stats[3], NeonEmerald, Modifier.weight(1f))
                            StatMeterRow("Nitro", stats[4], PlasmaMagenta, Modifier.weight(1f))
                        }
                    }
                }

                // MIDDLE: Weather & Time-of-Day selector
                Text("MÉTÉO & MOMENT", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TimeOfDayWeather.entries) { w ->
                        val active = w == selectedWeather
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) NeonCyan else CarbonElevated)
                                .border(1.dp, if (active) NeonCyan else CarbonBorder, RoundedCornerShape(10.dp))
                                .clickable { selectedWeather = w }
                                .padding(horizontal = 10.dp)
                                .testTag("weather_${w.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                w.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ObsidianBg else TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // BOTTOM: Large Circuit Image Preview
                Text("CIRCUIT SÉLECTIONNÉ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                ) {
                    Image(
                        painter = painterResource(RacerNameGenerator.trackDrawableRes(trackId)),
                        contentDescription = stringResource(R.string.cd_track_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(ObsidianBg.copy(alpha = 0.15f), ObsidianBg.copy(alpha = 0.90f))))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(trackId.label.uppercase(), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "${trackId.subtitle} • ${trackId.featureTags.joinToString(" • ").ifBlank { "Circuit 3D" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }
            }
        },
        confirmButton = {
            NeonActionButton(
                text = "DÉMARRER",
                icon = Icons.Filled.PlayArrow,
                accent = NeonEmerald,
                secondaryAccent = NeonCyan,
                testTag = "picker_start_race_button",
                onClick = { onStartRace(spec, selectedWeather) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}

