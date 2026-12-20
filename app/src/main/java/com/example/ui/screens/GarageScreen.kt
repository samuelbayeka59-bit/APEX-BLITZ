package com.example.ui.screens

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GameCatalog
import com.example.data.OwnedCar
import com.example.data.PlayerProfile
import com.example.data.UiState
import com.example.game.Race3DRenderer
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AppViewModel

@Composable
fun GarageScreen(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler { viewModel.navigateBack() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val ownedCarsState by viewModel.ownedCarsState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: PlayerProfile()
    val ownedCars = (ownedCarsState as? UiState.Success)?.data ?: emptyList()

    var selectedCarIdx by remember {
        mutableIntStateOf(GameCatalog.cars.indexOfFirst { it.id == profile.selectedCarId }.coerceAtLeast(0))
    }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Style, 1 = Perf

    val spec = GameCatalog.cars[selectedCarIdx]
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

    val stats = GameCatalog.effectiveStats(spec, previewCar)
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(Unit) {
        onDispose { glViewRef?.onPause() }
    }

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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("GARAGE 3D", style = MaterialTheme.typography.headlineMedium, color = NeonCyan)
                Text("Glissez pour tourner • Son moteur unique", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            }
            HeaderStatPill("Crédits", "${profile.credits} CR", NitroAmber)
        }

        Spacer(Modifier.height(8.dp))

        // 2-COLUMN LANDSCAPE SHOWROOM
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // LEFT COLUMN: 3D Turntable + Car Carousel
            Column(
                modifier = Modifier.weight(1.05f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, parseHexColor(draftGlow, NeonCyan).copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .background(ObsidianBg)
                ) {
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
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(54.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.90f))))
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(spec.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text("Catégorie ${spec.category}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isEquipped) NeonEmerald.copy(alpha = 0.22f) else CarbonElevated.copy(alpha = 0.85f))
                                .border(1.dp, if (isEquipped) NeonEmerald else CarbonBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = when {
                                    isEquipped -> "ÉQUIPÉE"
                                    isOwned -> "POSSÉDÉE"
                                    else -> "${spec.unlockCost} CR"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isEquipped) NeonEmerald else if (isOwned) TextPrimary else NitroAmber
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GameCatalog.cars.indices.toList()) { idx ->
                        val item = GameCatalog.cars[idx]
                        val itemOwned = ownedCars.any { it.carModelId == item.id }
                        val selected = idx == selectedCarIdx
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) NeonCyan.copy(alpha = 0.2f) else CarbonElevated)
                                .border(1.dp, if (selected) NeonCyan else CarbonBorder, RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedCarIdx = idx
                                    viewModel.audioEngine.playCarRev(item.bodyStyle)
                                }
                                .padding(horizontal = 12.dp)
                                .testTag("garage_car_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!itemOwned) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(item.name, style = MaterialTheme.typography.labelMedium, color = if (selected) NeonCyan else TextPrimary)
                            }
                        }
                    }
                }
            }

            // RIGHT COLUMN: Actions + Stats + Customization
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isOwned) {
                    NeonActionButton(
                        text = "Acheter • ${spec.unlockCost} CR",
                        icon = Icons.Filled.ShoppingCart,
                        accent = NitroAmber,
                        secondaryAccent = PlasmaMagenta,
                        enabled = profile.credits >= spec.unlockCost,
                        testTag = "garage_buy_button",
                        onClick = { viewModel.buyCar(spec) },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (!isEquipped) {
                    NeonActionButton(
                        text = "Équiper ce véhicule",
                        icon = Icons.Filled.Check,
                        accent = NeonEmerald,
                        secondaryAccent = NeonCyan,
                        testTag = "garage_equip_button",
                        onClick = { viewModel.selectCar(spec) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "PERFORMANCES",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            "${GameCatalog.topSpeedKmh(stats)} km/h • 0-100 : ${GameCatalog.zeroToHundredSec(stats)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NitroAmber
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMeterRow("Vitesse", stats[0], NeonCyan, Modifier.weight(1f))
                        StatMeterRow("Accél.", stats[1], PlasmaMagenta, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMeterRow("Tenue", stats[2], NitroAmber, Modifier.weight(1f))
                        StatMeterRow("Blindage", stats[3], NeonEmerald, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    StatMeterRow("Nitro", stats[4], PlasmaMagenta, Modifier.fillMaxWidth())
                }

                if (isOwned && owned != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GarageTabButton("Style & Néon", Icons.Filled.Palette, activeTab == 0, Modifier.weight(1f), "tab_style") {
                            viewModel.audioEngine.playUiClick()
                            activeTab = 0
                        }
                        GarageTabButton("Moteur & Perf", Icons.Filled.Build, activeTab == 1, Modifier.weight(1f), "tab_perf") {
                            viewModel.audioEngine.playUiClick()
                            activeTab = 1
                        }
                    }

                    if (activeTab == 0) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("PEINTURE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Spacer(Modifier.height(4.dp))
                            ColorSwatchRow(GameCatalog.paintPalette, draftPaint) { draftPaint = it }
                            Spacer(Modifier.height(8.dp))
                            Text("JANTES", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Spacer(Modifier.height(4.dp))
                            ColorSwatchRow(GameCatalog.rimPalette, draftRim) { draftRim = it }
                            Spacer(Modifier.height(8.dp))
                            Text("NÉON SOUS CHÂSSIS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Spacer(Modifier.height(4.dp))
                            ColorSwatchRow(GameCatalog.underglowPalette, draftGlow) { draftGlow = it }
                            Spacer(Modifier.height(8.dp))
                            Text("LIVRÉE RACING", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GameCatalog.liveryNames.forEachIndexed { idx, name ->
                                    val selected = draftLivery == idx
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) PlasmaMagenta.copy(alpha = 0.25f) else ObsidianBg)
                                            .border(1.dp, if (selected) PlasmaMagenta else CarbonBorder, RoundedCornerShape(8.dp))
                                            .clickable { draftLivery = idx }
                                            .testTag("livery_$idx"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(name, style = MaterialTheme.typography.labelSmall, color = if (selected) TextPrimary else TextSecondary)
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            NeonActionButton(
                                text = "Enregistrer le style",
                                icon = Icons.Filled.Save,
                                accent = NeonCyan,
                                secondaryAccent = PlasmaMagenta,
                                testTag = "save_style_button",
                                onClick = { viewModel.saveCarCustomization(spec.id, draftPaint, draftRim, draftGlow, draftLivery) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        val upgrades = listOf(
                            Triple("Moteur", "engineLevel", owned.engineLevel.toInt()),
                            Triple("Turbo", "turboLevel", owned.turboLevel.toInt()),
                            Triple("Blindage", "armorLevel", owned.armorLevel.toInt()),
                            Triple("Tenue de route", "handlingLevel", owned.handlingLevel.toInt())
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            upgrades.forEach { (label, field, lvl) ->
                                val cost = GameCatalog.upgradeCost(lvl)
                                val maxed = lvl >= 5
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text("Niveau $lvl / 5", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                        }
                                        NeonActionButton(
                                            text = if (maxed) "MAX" else "$cost CR",
                                            accent = if (maxed) NeonEmerald else NitroAmber,
                                            secondaryAccent = if (maxed) NeonCyan else PlasmaMagenta,
                                            enabled = !maxed && profile.credits >= cost,
                                            testTag = "upgrade_$field",
                                            onClick = { viewModel.upgradeStat(owned, field) },
                                            modifier = Modifier.width(120.dp)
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
}

@Composable
private fun GarageTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) NeonCyan else CarbonElevated)
            .border(1.dp, if (active) NeonCyan else CarbonBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (active) ObsidianBg else TextSecondary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(title, style = MaterialTheme.typography.labelMedium, color = if (active) ObsidianBg else TextPrimary)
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
                    .size(34.dp)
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
