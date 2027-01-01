package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.AdMobManager
import com.example.data.CarSpec
import com.example.data.ControlMode
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.PlayerProfile
import com.example.data.RacerNameGenerator
import com.example.data.TextureQualityTier
import com.example.data.TimeOfDayWeather
import com.example.data.TrackId
import com.example.data.UiState
import com.example.util.SeasonalEvents
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.DangerCrimson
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
import com.example.util.LocalAppStrings
import com.example.util.NotificationHelper
import com.example.util.V1013Strings
import com.example.viewmodel.AppScreen
import com.example.viewmodel.AppViewModel

@Composable
fun HomeHubScreen(
    viewModel: AppViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val nexusState by viewModel.nexusAccountState.collectAsStateWithLifecycle()
    val ownedCarsState by viewModel.ownedCarsState.collectAsStateWithLifecycle()
    val musicMuted by viewModel.musicMuted.collectAsStateWithLifecycle()
    val sfxMuted by viewModel.sfxMuted.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val lang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val langCode by viewModel.languageCode.collectAsStateWithLifecycle()
    val controlMode by viewModel.controlMode.collectAsStateWithLifecycle()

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

    val showcaseSlides = remember(carSpec.id, profile.level, isOnline, s.langCode) {
        listOf(
            FloatingShowcaseSlide(
                id = "quick",
                imageRes = R.drawable.img_hero_race,
                badge = s.homeQuickRace.uppercase(),
                metaTag = s.homeQuickRaceDesc,
                title = "APEX BLITZ • ${s.homeQuickRace.uppercase()}",
                subtitle = s.splashSubtitle,
                actionLabel = s.play.uppercase(),
                actionIcon = Icons.Filled.PlayArrow,
                accent = NeonCyan,
                secondaryAccent = NeonEmerald,
                onAction = { selectedTrackForLaunch = TrackId.NEON_BAY }
            ),
            FloatingShowcaseSlide(
                id = "career",
                imageRes = RacerNameGenerator.trackDrawableRes(TrackId.CANYON_RUN),
                badge = s.careerHeader,
                metaTag = "5 × 50 • 30${s.careerRacersShort}",
                title = s.homeCareerCta.uppercase(),
                subtitle = s.homeTracksLabel,
                actionLabel = s.play.uppercase(),
                actionIcon = Icons.Filled.EmojiEvents,
                accent = NitroAmber,
                secondaryAccent = PlasmaMagenta,
                onAction = { viewModel.navigateTo(AppScreen.CAREER) }
            ),
            FloatingShowcaseSlide(
                id = "online",
                imageRes = RacerNameGenerator.trackDrawableRes(TrackId.MIDNIGHT_DOCKS),
                badge = if (isOnline) s.mpLiveBadge else s.offlineBadge,
                metaTag = "10 ${s.mpPlayersCount}",
                title = s.mpTitle,
                subtitle = s.friends,
                actionLabel = s.navOnline.uppercase(),
                actionIcon = Icons.Filled.Public,
                accent = PlasmaMagenta,
                secondaryAccent = NeonCyan,
                onAction = { viewModel.navigateTo(AppScreen.MULTIPLAYER) }
            ),
            FloatingShowcaseSlide(
                id = "garage",
                imageRes = R.drawable.img_garage_bay,
                badge = "${s.garageTitle} 3D",
                metaTag = "$carsOwnedCount/${GameCatalog.cars.size} • ${carSpec.category}",
                title = carSpec.name.uppercase(),
                subtitle = "${GameCatalog.topSpeedKmh(stats)} km/h • ${s.shopTitle}",
                actionLabel = s.garageTitle,
                actionIcon = Icons.Filled.DirectionsCar,
                accent = paintColor,
                secondaryAccent = NeonCyan,
                onAction = { viewModel.navigateTo(AppScreen.GARAGE) }
            )
        )
    }

    val activeSeasonalEvent = remember { SeasonalEvents.getActiveEvent() }

    Box(modifier = modifier.fillMaxSize()) {
        FloatingAmbientBackdrop(accentA = NeonCyan, accentB = PlasmaMagenta)
        if (activeSeasonalEvent != null) {
            SeasonalParticleOverlay(event = activeSeasonalEvent)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp)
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
                        text = "${profile.displayName} • ${s.levelShort} ${profile.level}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = s.homeUpdatePseudo,
                        tint = NeonCyan,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        .testTag("home_packs_pro_button"),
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
                    modifier = Modifier.testTag("home_powerup_shop_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ShoppingCart,
                        contentDescription = "Boutique Pouvoirs",
                        tint = NeonCyan
                    )
                }
                HeaderStatPill(s.fans, "${profile.fans}", PlasmaMagenta)
                HeaderStatPill(s.wins, "${profile.wins}", NeonEmerald)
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

        Spacer(Modifier.height(4.dp))
        FloatingTickerPill(
            messages = com.example.util.ExtraUiStrings.homeTicker(s.langCode),
            accent = NeonCyan,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(5.dp))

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

                // Scrollable 15-Track Strip with Free/Paid badges & dedicated artwork
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(70.dp),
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
                                Text(s.careerHeader, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    if (isOnline) "5 × 50 • 30${s.careerRacersShort}" else s.offlineBadge,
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
                            contentDescription = s.navOnline,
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
                                    Icon(Icons.Filled.WifiOff, contentDescription = s.offlineBadge, tint = PlasmaMagenta, modifier = Modifier.size(14.dp))
                                }
                            }
                            Column {
                                Text(s.navOnline.uppercase(), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    if (isOnline) "10 ${s.mpPlayersCount} • ${s.friends}" else s.offlineBadge,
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
                        Text(s.garageTitle, style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMeterRow(s.garageSpeed, stats[0], NeonCyan, Modifier.weight(1f))
                        StatMeterRow(s.garageAccel, stats[1], PlasmaMagenta, Modifier.weight(1f))
                        StatMeterRow(s.garageNitro, stats[4], NitroAmber, Modifier.weight(1f))
                    }
                }
            }
        }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                title = "Offre Partenaire",
                subtitle = "Apex Blitz • Sponsor",
                modifier = Modifier.weight(if (activeSeasonalEvent != null) 0.85f else 1f)
            )
        }
        Spacer(Modifier.height(3.dp))
        AdBannerBar()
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
        SettingsFullScreenOverlay(
            lang = lang,
            selectedCode = langCode,
            profile = profile,
            controlMode = controlMode,
            musicMuted = musicMuted,
            sfxMuted = sfxMuted,
            adMobManager = viewModel.adMobManager,
            onToggleMusic = { viewModel.toggleMusic() },
            onToggleSfx = { viewModel.toggleSfx() },
            onSelectControlMode = { viewModel.setControlMode(it) },
            onSelectLanguage = { code -> viewModel.setLanguage(code) },
            onSignOut = {
                showSettingsDialog = false
                onSignOut()
            },
            onReplayTutorial = {
                showSettingsDialog = false
                viewModel.startTutorialRace()
            },
            onDismiss = { showSettingsDialog = false }
        )
    }
}

/** Live Cloudflare URL hosting /site/ (bilingual EN/FR legal documents & official homepage). */
private const val OFFICIAL_SITE_BASE_URL = "https://apex-blitz.samuelbayeka59.workers.dev"

@Composable
private fun SettingsFullScreenOverlay(
    lang: AppLanguage,
    selectedCode: String,
    profile: PlayerProfile,
    controlMode: ControlMode,
    musicMuted: Boolean,
    sfxMuted: Boolean,
    adMobManager: AdMobManager?,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onSelectControlMode: (ControlMode) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSignOut: () -> Unit,
    onReplayTutorial: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val vtx = remember(selectedCode) { V1013Strings.forLang(selectedCode) }
    val notifGranted = remember { NotificationHelper.hasNotificationPermission(context) }
    var legalNotice by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onDismiss)

    fun openSitePage(path: String) {
        val base = OFFICIAL_SITE_BASE_URL.trim().trimEnd('/')
        if (base.startsWith("https://")) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$base/$path")))
            }.onFailure {
                legalNotice = vtx.websiteNotConfigured
            }
        } else {
            legalNotice = vtx.websiteNotConfigured
        }
    }

    fun openContactEmail() {
        val supportEmail = "samuelbayeka59@gmail.com"
        val gmailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$supportEmail")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(supportEmail))
            putExtra(Intent.EXTRA_SUBJECT, "Apex Blitz - Support")
            setPackage("com.google.android.gm")
        }
        val startedGmail = runCatching { context.startActivity(gmailIntent) }.isSuccess
        if (!startedGmail) {
            val genericIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$supportEmail")
                putExtra(Intent.EXTRA_EMAIL, arrayOf(supportEmail))
                putExtra(Intent.EXTRA_SUBJECT, "Apex Blitz - Support")
            }
            val startedMail = runCatching {
                context.startActivity(Intent.createChooser(genericIntent, vtx.contactUs))
            }.isSuccess
            if (!startedMail) {
                openSitePage("contact.html")
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070C16), Color(0xFF0B1424), Color(0xFF060A12))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("settings_fullscreen_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CarbonSurface.copy(alpha = 0.88f))
                    .border(1.dp, CarbonBorder)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = lang.close, tint = NeonCyan)
                    }
                    Text(
                        text = vtx.settingsTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(ObsidianBg.copy(alpha = 0.90f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.50f), RoundedCornerShape(50.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${vtx.versionLabel} ${com.example.BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = NeonCyan
                    )
                }
            }

            // Scrollable Settings Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Audio & Notifications
                SettingsSectionCard(title = vtx.settingsAudio, icon = Icons.Filled.MusicNote, accent = NeonCyan) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingsTogglePill(
                            label = lang.music,
                            active = !musicMuted,
                            activeColor = NeonCyan,
                            icon = if (musicMuted) Icons.Filled.MusicOff else Icons.Filled.MusicNote,
                            testTag = "settings_music_toggle",
                            onClick = onToggleMusic,
                            modifier = Modifier.weight(1f)
                        )
                        SettingsTogglePill(
                            label = lang.soundFx,
                            active = !sfxMuted,
                            activeColor = NitroAmber,
                            icon = if (sfxMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            testTag = "settings_sfx_toggle",
                            onClick = onToggleSfx,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianBg.copy(alpha = 0.72f))
                            .border(1.dp, if (notifGranted) NeonEmerald.copy(alpha = 0.55f) else CarbonBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, tint = if (notifGranted) NeonEmerald else TextMuted, modifier = Modifier.size(18.dp))
                            Text(vtx.settingsNotifications, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                        Text(
                            text = if (notifGranted) "ON" else "OFF",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (notifGranted) NeonEmerald else TextMuted
                        )
                    }
                }

                // 2. Controls & Graphics
                SettingsSectionCard(title = vtx.settingsControls, icon = Icons.Filled.SportsEsports, accent = PlasmaMagenta) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple(ControlMode.TOUCH, "Touch", Icons.Filled.TouchApp),
                            Triple(ControlMode.JOYSTICK, "Joystick", Icons.Filled.SportsEsports),
                            Triple(ControlMode.TILT, "Tilt", Icons.Filled.ScreenRotation)
                        ).forEach { (mode, label, ic) ->
                            val selected = controlMode == mode
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) PlasmaMagenta.copy(alpha = 0.24f) else ObsidianBg)
                                    .border(1.dp, if (selected) PlasmaMagenta else CarbonBorder, RoundedCornerShape(10.dp))
                                    .clickable { onSelectControlMode(mode) }
                                    .testTag("settings_control_${mode.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(ic, contentDescription = null, tint = if (selected) PlasmaMagenta else TextSecondary, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else TextSecondary, maxLines = 1)
                            }
                        }
                    }
                    val adStateFlow = remember(adMobManager) {
                        adMobManager?.state ?: kotlinx.coroutines.flow.MutableStateFlow(com.example.data.AdUiState())
                    }
                    val adState by adStateFlow.collectAsStateWithLifecycle()
                    val unlockedTiers = adState.unlockedTextureTiers
                    val selectedTier = adState.selectedTextureTier
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                            Text(vtx.settingsGraphics, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextureQualityTier.entries.forEach { tier ->
                                val isUnlocked = unlockedTiers.contains(tier.id)
                                val isSelected = selectedTier == tier
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> NeonCyan.copy(alpha = 0.22f)
                                                else -> ObsidianBg.copy(alpha = 0.80f)
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) NeonCyan else if (isUnlocked) CarbonBorder else NitroAmber.copy(alpha = 0.55f),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            if (isUnlocked) {
                                                adMobManager?.selectTextureTier(tier)
                                            } else {
                                                adMobManager?.launchRewardedTextureUnlock(tier)
                                            }
                                        }
                                        .padding(horizontal = 8.dp)
                                        .testTag("settings_texture_${tier.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = tier.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) NeonCyan else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!isUnlocked) {
                                        Spacer(Modifier.width(5.dp))
                                        AdIconBadge(tint = NitroAmber, size = 14.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Language Selector (all 20 languages, synced automatically with device language)
                SettingsSectionCard(title = "${vtx.settingsLanguage} (20)", icon = Icons.Filled.Public, accent = NitroAmber) {
                    val rows = remember { AppLocale.supportedLanguages.chunked(2) }
                    rows.forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { option ->
                                val isSelected = option.code == selectedCode
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) NeonCyan.copy(alpha = 0.20f) else ObsidianBg.copy(alpha = 0.76f))
                                        .border(1.dp, if (isSelected) NeonCyan else CarbonBorder, RoundedCornerShape(10.dp))
                                        .clickable { onSelectLanguage(option.code) }
                                        .padding(horizontal = 10.dp)
                                        .testTag("lang_option_${option.code}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = option.nativeName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) NeonCyan else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // 4. Legal & Official Website (Privacy, Terms, Data Deletion, Contact, Website — NO AdMob policy yet!)
                SettingsSectionCard(title = vtx.settingsLegal, icon = Icons.Filled.Policy, accent = NeonEmerald) {
                    Text(
                        text = vtx.siteLanguageNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    SettingsActionRow(vtx.privacyPolicy, Icons.Filled.Policy, NeonEmerald, "settings_privacy_btn") { openSitePage("privacy.html") }
                    SettingsActionRow(vtx.termsOfUse, Icons.Filled.Description, NeonCyan, "settings_terms_btn") { openSitePage("terms.html") }
                    SettingsActionRow(vtx.dataDeletion, Icons.Filled.DeleteOutline, NitroAmber, "settings_data_deletion_btn") { openSitePage("data-deletion.html") }
                    SettingsActionRow(vtx.contactUs, Icons.Filled.SupportAgent, PlasmaMagenta, "settings_contact_support_btn") { openSitePage("contact.html") }
                    SettingsActionRow(V1013Strings.emailUsLabel(selectedCode), Icons.Filled.MailOutline, NitroAmber, "settings_contact_btn") { openContactEmail() }
                    SettingsActionRow(vtx.officialWebsite, Icons.Filled.Public, NeonCyan, "settings_website_btn") { openSitePage("index.html") }
                    SettingsActionRow("Revoir le tutoriel (10 s)", Icons.Filled.PlayArrow, NeonEmerald, "settings_replay_tutorial_btn") { onReplayTutorial() }
                    if (legalNotice != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NitroAmber.copy(alpha = 0.14f))
                                .border(1.dp, NitroAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("settings_legal_notice")
                        ) {
                            Text(legalNotice!!, style = MaterialTheme.typography.labelSmall, color = NitroAmber)
                        }
                    }
                }

                // 5. Account & Cloud Sync
                SettingsSectionCard(title = vtx.settingsAccount, icon = Icons.Filled.Person, accent = NeonCyan) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                            Text("${lang.credits}: ${profile.credits} • ${lang.fans}: ${profile.fans} • ${lang.wins}: ${profile.wins}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DangerCrimson.copy(alpha = 0.22f))
                                .border(1.dp, DangerCrimson.copy(alpha = 0.70f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onSignOut)
                                .padding(horizontal = 14.dp)
                                .testTag("settings_signout_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = DangerCrimson, modifier = Modifier.size(16.dp))
                                Text("Déconnexion", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CarbonElevated.copy(alpha = 0.85f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(title.uppercase(), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = accent)
        }
        content()
    }
}

@Composable
private fun SettingsTogglePill(
    label: String,
    active: Boolean,
    activeColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) activeColor.copy(alpha = 0.18f) else ObsidianBg)
            .border(1.dp, if (active) activeColor else CarbonBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (active) activeColor else TextMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) Color.White else TextSecondary, maxLines = 1)
    }
}

@Composable
private fun SettingsActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg.copy(alpha = 0.78f))
            .border(1.dp, CarbonBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
    }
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
        TrackId.CORAL_BEACH -> "PLAGE"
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

