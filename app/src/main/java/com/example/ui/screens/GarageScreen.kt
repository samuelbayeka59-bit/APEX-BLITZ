package com.example.ui.screens

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.PlayerProfile
import com.example.data.PowerUpTier
import com.example.data.PowerUpType
import com.example.data.UiState
import com.example.game.Race3DRenderer
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.LocalAppStrings
import com.example.util.SeasonalEvents
import com.example.util.V1013Strings
import com.example.viewmodel.AppViewModel
import kotlin.math.roundToInt

private enum class GaragePanel { NONE, CARS, PAINT, SHOP }

@Composable
fun GarageScreen(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var openPanel by remember { mutableStateOf(GaragePanel.NONE) }
    BackHandler {
        if (openPanel != GaragePanel.NONE) openPanel = GaragePanel.NONE
        else viewModel.navigateBack()
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val ownedCarsState by viewModel.ownedCarsState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: PlayerProfile()
    val ownedCars = (ownedCarsState as? UiState.Success)?.data ?: emptyList()

    var selectedCarIdx by remember {
        mutableIntStateOf(GameCatalog.cars.indexOfFirst { it.id == profile.selectedCarId }.coerceAtLeast(0))
    }
    var infoTab by remember { mutableIntStateOf(0) } // 0 = STATS, 1 = INFOS

    val lang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val spec = GameCatalog.cars[selectedCarIdx]
    val carClass = remember(spec) { GameCatalog.carClass(spec) }
    val owned = ownedCars.firstOrNull { it.carModelId == spec.id }
    val isOwned = owned != null
    val isEquipped = profile.selectedCarId == spec.id

    var draftPaint by remember(spec.id, owned?.paintHex) { mutableStateOf(owned?.paintHex ?: spec.defaultPaint) }
    var draftRim by remember(spec.id, owned?.rimHex) { mutableStateOf(owned?.rimHex ?: spec.defaultRim) }
    var draftGlow by remember(spec.id, owned?.underglowHex) { mutableStateOf(owned?.underglowHex ?: spec.defaultUnderglow) }
    var draftLivery by remember(spec.id, owned?.liveryIndex) { mutableIntStateOf((owned?.liveryIndex ?: 0L).toInt()) }

    val previewCar = remember(spec.id, draftPaint, draftRim, draftGlow, draftLivery, owned) {
        (owned ?: OwnedCar(carModelId = spec.id)).copy(
            carModelId = spec.id,
            paintHex = draftPaint,
            rimHex = draftRim,
            underglowHex = draftGlow,
            liveryIndex = draftLivery.toLong()
        )
    }

    val previewHolder = remember { mutableStateOf(previewCar) }
    LaunchedEffect(previewCar) { previewHolder.value = previewCar }

    val renderer = remember {
        Race3DRenderer(
            engine = null,
            track = null,
            turntableCar = { previewHolder.value }
        )
    }
    val adFlow = viewModel.adMobManager?.state
    val adTierState = if (adFlow != null) adFlow.collectAsStateWithLifecycle().value.selectedTextureTier else null
    LaunchedEffect(renderer, adTierState) {
        renderer.qualityTier = adTierState?.ordinal ?: 0
    }

    val stats = GameCatalog.effectiveStats(spec, previewCar)
    val perfRating = (stats.average() * 9.8).roundToInt().coerceIn(220, 999)
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(Unit) {
        onDispose { glViewRef?.onPause() }
    }

    fun stepCar(delta: Int) {
        val next = (selectedCarIdx + delta + GameCatalog.cars.size) % GameCatalog.cars.size
        selectedCarIdx = next
        viewModel.audioEngine.playCarRev(GameCatalog.cars[next].bodyStyle)
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF0E131B))) {
        // FULL-BLEED ENCLOSED 3D MOTORSPORT SHOWROOM HANGAR
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                var lastX = 0f
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    setOnTouchListener { _, event ->
                        when (event.action) {
                            MotionEvent.ACTION_DOWN -> {
                                lastX = event.x
                                renderer.autoSpin = false
                                true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val dx = event.x - lastX
                                lastX = event.x
                                renderer.turntableYawDeg = (renderer.turntableYawDeg + dx * 0.6f) % 360f
                                true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                renderer.autoSpin = true
                                true
                            }
                            else -> false
                        }
                    }
                    glViewRef = this
                }
            }
        )

        // Subtle dark metallic edge shading so crisp white HUD text pops cleanly over bright hangar daylight
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(Brush.verticalGradient(listOf(Color(0xB80E1E2E), Color.Transparent)))
        )

        val activeSeasonalEvent = remember { SeasonalEvents.getActiveEvent() }
        if (activeSeasonalEvent != null) {
            SeasonalParticleOverlay(event = activeSeasonalEvent)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // TOP SLEEK SHOWROOM BAR (matching Screenshot 7!)
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { viewModel.navigateBack() },
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC0E2236))
                            .border(1.dp, NitroAmber.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                            .testTag("garage_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = NitroAmber)
                    }
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xD80A1826))
                            .border(1.dp, Color(carClass.hexColor).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("${s.garageTitle} 3D", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                        Text("${ownedCars.size}/${GameCatalog.cars.size}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    }
                }

                // Credits & Status Pill
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(carClass.hexColor).copy(alpha = 0.25f))
                            .border(1.5.dp, Color(carClass.hexColor), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = carClass.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isEquipped) NeonEmerald.copy(alpha = 0.85f) else Color(0xCC0E2236))
                            .border(1.dp, if (isEquipped) Color.White else NitroAmber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = when {
                                isEquipped -> s.garageSelected.uppercase()
                                isOwned -> s.shopOwned
                                else -> s.careerLocked
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isEquipped) ObsidianBg else NitroAmber
                        )
                    }
                    HeaderStatPill(s.credits.uppercase(), "${profile.credits} CR", NitroAmber)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.horizontalGradient(listOf(NitroAmber.copy(alpha = 0.28f), PlasmaMagenta.copy(alpha = 0.24f))))
                            .border(1.2.dp, NitroAmber, RoundedCornerShape(8.dp))
                            .clickable { viewModel.openCreditShop() }
                            .padding(horizontal = 8.dp)
                            .testTag("garage_packs_pro_button"),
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
                        onClick = { openPanel = if (openPanel == GaragePanel.SHOP) GaragePanel.NONE else GaragePanel.SHOP },
                        modifier = Modifier.testTag("garage_powerup_shop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingCart,
                            contentDescription = "Boutique Pouvoirs",
                            tint = NeonCyan
                        )
                    }
                }
            }

            // LEFT FLOATING PREMIUM GLASS STAT CARD
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(top = 8.dp, bottom = 14.dp)
                    .width(226.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xD80A1726), Color(0xCC08101C))
                        )
                    )
                    .border(1.2.dp, Color(carClass.hexColor).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                AnimatedContent(
                    targetState = Triple(spec.name, spec.category, perfRating),
                    transitionSpec = { (fadeIn() + slideInVertically { -it / 4 }).togetherWith(fadeOut() + slideOutVertically { it / 4 }) },
                    label = "showroom_car_header"
                ) { (carName, carCat, rating) ->
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = carName.uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(carClass.hexColor).copy(alpha = 0.25f))
                                    .border(1.dp, Color(carClass.hexColor), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = carClass.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                    color = Color.White
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0A1622))
                                .border(1.dp, NitroAmber.copy(alpha = 0.34f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(carCat.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NeonCyan)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(14.dp))
                                Text("$rating", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                            }
                        }
                    }
                }
                // Floating tab toggle inside showroom stat card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(s.garageTabSpecs.uppercase(), "INFO").forEachIndexed { idx, label ->
                        val active = infoTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(32.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) NeonCyan.copy(alpha = 0.25f) else Color(0xFF0A1622))
                                .border(1.dp, if (active) NeonCyan else Color.White.copy(alpha = 0.16f), RoundedCornerShape(7.dp))
                                .clickable { infoTab = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = if (active) NeonCyan else TextSecondary
                            )
                        }
                    }
                }
                AnimatedContent(
                    targetState = infoTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "garage_info_tab"
                ) { tab ->
                    if (tab == 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShowroomStatBar(s.garageSpeed, "${GameCatalog.topSpeedKmh(stats)} km/h", stats[0] / 100f, NeonCyan)
                            ShowroomStatBar(s.garageAccel, GameCatalog.zeroToHundredSec(stats), stats[1] / 100f, PlasmaMagenta)
                            ShowroomStatBar(s.garageHandling, "${stats[2].roundToInt()} / 100", stats[2] / 100f, NitroAmber)
                            ShowroomStatBar(s.garageArmor, "${stats[3].roundToInt()} / 100", stats[3] / 100f, NeonEmerald)
                            ShowroomStatBar(s.garageNitro, "${stats[4].roundToInt()} / 100", stats[4] / 100f, Color(0xFF38BDF8))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(spec.bodyStyle.name.replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = Color.White)
                            Text("${spec.category} • $perfRating", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                            Text(
                                text = "${spec.unlockCost} CR",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (isOwned) NeonEmerald else NitroAmber
                            )
                        }
                    }
                }
            }

            // LEFT / RIGHT CAR SWITCHER ARROWS flanking the turntable car (Screenshot 7!)
            IconButton(
                onClick = { stepCar(-1) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 236.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB80E2236))
                    .border(1.dp, NitroAmber.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                    .testTag("garage_prev_car")
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Précédent", tint = NitroAmber, modifier = Modifier.size(28.dp))
            }
            IconButton(
                onClick = { stepCar(1) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xB80E2236))
                    .border(1.dp, NitroAmber.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                    .testTag("garage_next_car")
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Suivant", tint = NitroAmber, modifier = Modifier.size(28.dp))
            }

            // Compact Native Ad card on top-right side above the carousel arrow (never blocks 3D car)
            if (openPanel == GaragePanel.NONE) {
                NeonNativeAdCard(
                    compact = true,
                    title = "Sponsor Garage",
                    subtitle = "Partenaire",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 56.dp, end = 2.dp)
                        .width(188.dp)
                )
            }

            // BOTTOM COMPACT ACTION BAR + BANNER AD
            if (openPanel == GaragePanel.NONE) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShowroomBottomButton(
                            label = s.navGarage.uppercase(),
                            icon = Icons.Filled.DirectionsCar,
                            accent = Color(0xFF14B8F0),
                            testTag = "garage_open_cars",
                            onClick = { openPanel = GaragePanel.CARS }
                        )
                        if (!isOwned) {
                            ShowroomBottomButton(
                                label = "${s.garageBuy.uppercase()} • ${spec.unlockCost} CR",
                                icon = Icons.Filled.ShoppingCart,
                                accent = NitroAmber,
                                enabled = profile.credits >= spec.unlockCost,
                                testTag = "garage_buy_button",
                                onClick = { viewModel.buyCar(spec) }
                            )
                        } else if (!isEquipped) {
                            ShowroomBottomButton(
                                label = s.garageSelect.uppercase(),
                                icon = Icons.Filled.Check,
                                accent = NeonEmerald,
                                testTag = "garage_equip_button",
                                onClick = { viewModel.selectCar(spec) }
                            )
                        }
                        if (owned != null) {
                            ShowroomBottomButton(
                                label = s.garageTabColors.uppercase(),
                                icon = Icons.Filled.Palette,
                                accent = Color(0xFF14B8F0),
                                testTag = "garage_open_paint",
                                onClick = { openPanel = GaragePanel.PAINT }
                            )
                        }
                        ShowroomBottomButton(
                            label = s.garageTabShop.uppercase(),
                            icon = Icons.Filled.Storefront,
                            accent = PlasmaMagenta,
                            testTag = "garage_open_shop",
                            onClick = { openPanel = GaragePanel.SHOP }
                        )
                    }
                    AdBannerBar()
                }
            }

            // SLIM BOTTOM DRAWER: CAR CATALOG
            AnimatedVisibility(
                visible = openPanel == GaragePanel.CARS,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE00E1F2E))
                        .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("CHOIX DE LA VOITURE", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                        IconButton(onClick = { openPanel = GaragePanel.NONE }) {
                            Icon(Icons.Filled.Close, contentDescription = "Fermer", tint = Color.White)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(GameCatalog.cars.indices.toList()) { idx ->
                            val item = GameCatalog.cars[idx]
                            val itemOwned = ownedCars.any { it.carModelId == item.id }
                            val selected = idx == selectedCarIdx
                            Box(
                                modifier = Modifier
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) NeonCyan.copy(alpha = 0.28f) else Color(0xFF172D40))
                                    .border(1.5.dp, if (selected) NeonCyan else CarbonBorder, RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedCarIdx = idx
                                        viewModel.audioEngine.playCarRev(item.bodyStyle)
                                    }
                                    .padding(horizontal = 12.dp)
                                    .testTag("garage_car_${item.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        val itemClass = GameCatalog.carClass(item)
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(Color(itemClass.hexColor).copy(alpha = 0.25f))
                                                .border(1.dp, Color(itemClass.hexColor), RoundedCornerShape(5.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(itemClass.shortLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Black), color = Color.White)
                                        }
                                        if (!itemOwned) {
                                            Icon(Icons.Filled.Lock, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(13.dp))
                                        }
                                        Column {
                                            Text(item.name, style = MaterialTheme.typography.labelMedium, color = if (selected) NeonCyan else Color.White, maxLines = 1)
                                            Text(
                                                text = if (itemOwned) item.category else "${item.unlockCost} CR",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (itemOwned) NeonEmerald else NitroAmber,
                                                maxLines = 1
                                            )
                                        }
                                    }
                            }
                        }
                    }
                }
            }

            // SLIM BOTTOM DRAWER: PAINT & LIVERY
            AnimatedVisibility(
                visible = openPanel == GaragePanel.PAINT && owned != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE00E1F2E))
                        .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${s.garagePaint.uppercase()} • ${s.garageRims.uppercase()} • ${s.garageLivery.uppercase()}", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NeonCyan.copy(alpha = 0.25f))
                                    .border(1.5.dp, NeonCyan, RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.saveCarCustomization(spec.id, draftPaint, draftRim, draftGlow, draftLivery)
                                        openPanel = GaragePanel.NONE
                                    }
                                    .padding(horizontal = 14.dp)
                                    .testTag("save_style_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Icon(Icons.Filled.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text(s.save.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                }
                            }
                            IconButton(onClick = { openPanel = GaragePanel.NONE }) {
                                Icon(Icons.Filled.Close, contentDescription = s.close, tint = Color.White)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.garagePaint.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            ColorSwatchRow(GameCatalog.paintPalette, draftPaint) { draftPaint = it }
                        }
                        Column(modifier = Modifier.weight(0.75f)) {
                            Text(s.garageRims.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            ColorSwatchRow(GameCatalog.rimPalette, draftRim) { draftRim = it }
                        }
                    }
                    val vtx = remember(s.langCode) { V1013Strings.forLang(s.langCode) }
                    val tattooHeader = remember(s.langCode) { V1013Strings.tattooHeaderLabel(s.langCode) }
                    val tattooAccentPalette = remember {
                        listOf(
                            Color(0xFFFF4D6D), Color(0xFFFF9E00), Color(0xFF00E5FF), Color(0xFFE040FB),
                            Color(0xFF00E676), Color(0xFFFFD600), Color(0xFFFF5252), Color(0xFF40C4FF),
                            Color(0xFFFF6E40), Color(0xFF69F0AE), Color(0xFFEA80FC), Color(0xFFFFFF00),
                            Color(0xFF18FFFF), Color(0xFFFF80AB), Color(0xFFB388FF)
                        )
                    }
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${tattooHeader.uppercase()} (${draftLivery + 1}/${GameCatalog.liveryNames.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                vtx.freeTextureBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = NeonEmerald
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth().testTag("livery_texture_row")
                        ) {
                            itemsIndexed(GameCatalog.liveryNames) { idx, name ->
                                val selected = draftLivery == idx
                                val accentDot = tattooAccentPalette[idx % tattooAccentPalette.size]
                                Row(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) PlasmaMagenta.copy(alpha = 0.34f) else Color(0xFF172D40))
                                        .border(if (selected) 1.5.dp else 1.dp, if (selected) accentDot else CarbonBorder, RoundedCornerShape(8.dp))
                                        .clickable { draftLivery = idx }
                                        .padding(horizontal = 12.dp)
                                        .testTag("livery_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(androidx.compose.foundation.shape.CircleShape)
                                            .background(accentDot)
                                            .border(1.dp, Color.White.copy(alpha = 0.7f), androidx.compose.foundation.shape.CircleShape)
                                    )
                                    Text(
                                        text = "${idx + 1}. $name",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // SLIM BOTTOM DRAWER: PREMIUM POWER-UP SHOP (5 Base + 10 Legendary, 5-level upgrade bars)
            AnimatedVisibility(
                visible = openPanel == GaragePanel.SHOP,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            ) {
                PowerUpShopDrawer(
                    profile = profile,
                    onUnlock = { viewModel.unlockPowerUp(it) },
                    onUpgrade = { viewModel.upgradePowerUp(it) },
                    onClose = { openPanel = GaragePanel.NONE }
                )
            }
        }
    }
}

@Composable
private fun ShowroomStatBar(label: String, valueText: String, progress: Float, barColor: Color) {
    val animProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.06f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "stat_bar_$label"
    )
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = Color.White.copy(alpha = 0.88f))
            Text(valueText, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = Color.White)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.16f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animProgress)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Brush.horizontalGradient(listOf(barColor.copy(alpha = 0.72f), barColor)))
            )
        }
    }
}

@Composable
private fun ShowroomBottomButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) Color(0xD8145072) else Color(0x99252C36))
            .border(1.5.dp, if (enabled) accent else CarbonBorder, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = if (enabled) accent else TextSecondary, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                color = if (enabled) Color.White else TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    palette: List<String>,
    selectedHex: String,
    onSelect: (String) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(palette) { hex ->
            val col = parseHexColor(hex, NeonCyan)
            val selected = hex.equals(selectedHex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(col)
                    .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else CarbonBorder, CircleShape)
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = if (hex == "#F4F7FF" || hex == "#FACC15") ObsidianBg else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun PowerUpShopDrawer(
    profile: PlayerProfile,
    onUnlock: (PowerUpType) -> Unit,
    onUpgrade: (PowerUpType) -> Unit,
    onClose: () -> Unit
) {
    val s = LocalAppStrings.current
    val allPowers = remember { PowerUpType.basePowers + PowerUpType.legendaryPowers }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xEE0B1726))
            .border(1.5.dp, PlasmaMagenta.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("powerup_shop_drawer"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = PlasmaMagenta, modifier = Modifier.size(18.dp))
                    Text(s.shopTitle, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                    Text("• ${s.shopSubtitle}", style = MaterialTheme.typography.labelSmall, color = NeonCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(s.shopCapRuleNote, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = NitroAmber, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onClose, modifier = Modifier.testTag("shop_close_button")) {
                Icon(Icons.Filled.Close, contentDescription = s.close, tint = Color.White)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(allPowers, key = { it.name }) { type ->
                val isBase = type.tier == PowerUpTier.BASE
                val isUnlocked = isBase || profile.unlockedPowerUps.contains(type.name)
                val level = (profile.powerUpLevels[type.name] ?: 1L).toInt().coerceIn(1, 5)
                val capVal = type.capacityAtLevel(level).roundToInt()
                val upgradeCost = type.upgradeCostFrom(level)
                val tierAccent = if (isBase) NeonCyan else NitroAmber
                val canUnlock = !isUnlocked && profile.credits >= type.unlockCost
                val canUpgrade = isUnlocked && level < 5 && profile.credits >= upgradeCost

                Column(
                    modifier = Modifier
                        .width(198.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF102033))
                        .border(1.2.dp, if (isUnlocked) tierAccent.copy(alpha = 0.72f) else CarbonBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                        .testTag("shop_card_${type.name}"),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(tierAccent.copy(alpha = 0.22f))
                                .border(1.dp, tierAccent, RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isBase) s.shopBaseTier else s.shopLegendaryTier,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Black),
                                color = tierAccent
                            )
                        }
                        Text(
                            text = "${s.shopCapLabel} $capVal",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = powerUpIcon(type),
                            contentDescription = null,
                            tint = Color(type.hexColor),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = GameCatalog.powerUpName(type, s.langCode),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = GameCatalog.powerUpDescription(type, s.langCode),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 12.sp),
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Segmented 5-level colored upgrade bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (seg in 1..5) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        when {
                                            !isUnlocked -> Color.White.copy(alpha = 0.10f)
                                            seg <= level -> Color(type.hexColor)
                                            else -> Color.White.copy(alpha = 0.18f)
                                        }
                                    )
                            )
                        }
                        Text(
                            text = "${s.levelShort}$level/5",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = if (isUnlocked) tierAccent else TextSecondary
                        )
                    }

                    // Action Button
                    when {
                        !isUnlocked -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (canUnlock) NitroAmber.copy(alpha = 0.25f) else Color(0xFF1A2533))
                                    .border(1.dp, if (canUnlock) NitroAmber else CarbonBorder, RoundedCornerShape(8.dp))
                                    .clickable(enabled = canUnlock) { onUnlock(type) }
                                    .testTag("shop_unlock_${type.name}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = if (canUnlock) NitroAmber else TextSecondary, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "${s.shopUnlock} • ${type.unlockCost} CR",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = if (canUnlock) NitroAmber else TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        level >= 5 -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(NeonEmerald.copy(alpha = 0.16f))
                                    .border(1.dp, NeonEmerald.copy(alpha = 0.65f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = s.shopMaxLevel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                    color = NeonEmerald
                                )
                            }
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (canUpgrade) NeonCyan.copy(alpha = 0.22f) else Color(0xFF1A2533))
                                    .border(1.dp, if (canUpgrade) NeonCyan else CarbonBorder, RoundedCornerShape(8.dp))
                                    .clickable(enabled = canUpgrade) { onUpgrade(type) }
                                    .testTag("shop_upgrade_${type.name}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Filled.Upgrade, contentDescription = null, tint = if (canUpgrade) NeonCyan else TextSecondary, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = "${s.shopUpgrade} • $upgradeCost CR",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = if (canUpgrade) Color.White else TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
