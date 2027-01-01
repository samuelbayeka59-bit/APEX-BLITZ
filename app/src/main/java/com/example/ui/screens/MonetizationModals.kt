package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ActiveAdType
import com.example.data.AdMobTestIds
import com.example.data.BlockingReason
import com.example.data.CreditPackOffer
import com.example.data.CreditShopCatalog
import com.example.data.UpdateGateState
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.ActiveSeasonalEvent
import com.example.util.SeasonalParticleStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// FORCED UPDATE & INSTALL-ORIGIN BLOCKING MODAL (NO CLOSE BUTTON)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ForcedUpdateBlockingModal(
    state: UpdateGateState,
    onUpdateClick: () -> Unit
) {
    val isOriginBlock = state.reason == BlockingReason.UNAUTHORIZED_INSTALL_ORIGIN
    val titleText = if (isOriginBlock) "SOURCE NON OFFICIELLE" else "MISE À JOUR REQUISE"
    val bodyText = if (isOriginBlock) {
        "Cette copie d'Apex Blitz ne provient pas d'une boutique officielle. Téléchargez la version officielle pour continuer à jouer (votre progression est sauvegardée)."
    } else {
        state.config.message
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.96f))
            .clickable(enabled = true, onClick = {}) // Blocks clicks underneath
            .testTag("forced_update_modal"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .border(
                    width = 1.5.dp,
                    brush = Brush.horizontalGradient(listOf(NeonCyan, PlasmaMagenta)),
                    shape = RoundedCornerShape(22.dp)
                ),
            shape = RoundedCornerShape(22.dp),
            color = CarbonSurface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Car artwork left column
                Box(
                    modifier = Modifier
                        .weight(0.45f)
                        .height(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_update_modal_car),
                        contentDescription = "Hypercar néon Apex Blitz",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .background(ObsidianBg.copy(alpha = 0.82f), RoundedCornerShape(8.dp))
                            .border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "v${state.config.latestVersion}",
                            color = NeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                // Update details & CTA right column
                Column(
                    modifier = Modifier.weight(0.55f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isOriginBlock) Icons.Default.Security else Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = if (isOriginBlock) NitroAmber else NeonCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = titleText,
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    }

                    Text(
                        text = bodyText,
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )

                    if (state.isDownloadingApk) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { state.downloadProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = NeonCyan,
                                trackColor = CarbonElevated
                            )
                            Text(
                                text = "Téléchargement officiel… ${state.downloadPercent}%",
                                color = NeonCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    state.statusError?.let { err ->
                        Text(
                            text = err,
                            color = NitroAmber,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }

                    Button(
                        onClick = onUpdateClick,
                        enabled = !state.isDownloadingApk,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("forced_update_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isDownloadingApk) "TÉLÉCHARGEMENT…" else "METTRE À JOUR",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ADMOB TEST INTERSTITIAL (5s) & REWARDED OVERLAY
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AdOverlayHost(
    activeAdType: ActiveAdType,
    purposeLabel: String,
    onCompleted: () -> Unit,
    onCancel: () -> Unit
) {
    if (activeAdType == ActiveAdType.NONE) return

    val totalSeconds = 5
    var remainingSeconds by remember(activeAdType) { mutableIntStateOf(totalSeconds) }
    val isRewarded = activeAdType == ActiveAdType.REWARDED_DOUBLE_RACE ||
        activeAdType == ActiveAdType.REWARDED_TEXTURE_UNLOCK

    LaunchedEffect(activeAdType) {
        remainingSeconds = totalSeconds
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
        }
        if (!isRewarded) {
            onCompleted()
        }
    }

    val unitId = if (isRewarded) AdMobTestIds.REWARDED else AdMobTestIds.INTERSTITIAL

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5050810))
            .clickable(enabled = true, onClick = {})
            .testTag("ad_overlay_host"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.86f)
                .border(
                    1.5.dp,
                    Brush.horizontalGradient(listOf(NeonCyan, PlasmaMagenta)),
                    RoundedCornerShape(20.dp)
                ),
            shape = RoundedCornerShape(20.dp),
            color = CarbonSurface
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = NeonCyan.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.border(0.8.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    ) {
                        Text(
                            text = if (isRewarded) "VIDÉO BONUS" else "ANNONCE",
                            color = NeonCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Text(
                        text = if (remainingSeconds > 0) "${remainingSeconds}s" else "PRÊT",
                        color = if (remainingSeconds > 0) NitroAmber else NeonEmerald,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(PlasmaMagenta.copy(alpha = 0.45f), CarbonElevated)
                            )
                        )
                        .border(1.5.dp, NeonCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRewarded) Icons.Default.PlayCircle else Icons.Outlined.Campaign,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = purposeLabel.ifBlank { "Annonce Apex Blitz" },
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Emplacement AdMob Test • $unitId",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                LinearProgressIndicator(
                    progress = { ((totalSeconds - remainingSeconds).toFloat() / totalSeconds).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = NeonCyan,
                    trackColor = CarbonElevated
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isRewarded) {
                        Button(
                            onClick = onCancel,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarbonElevated,
                                contentColor = TextSecondary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ad_cancel_button")
                        ) {
                            Text("FERMER", fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = onCompleted,
                        enabled = remainingSeconds == 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonEmerald,
                            contentColor = ObsidianBg,
                            disabledContainerColor = CarbonElevated,
                            disabledContentColor = TextSecondary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(if (isRewarded) 1.4f else 1f)
                            .height(48.dp)
                            .testTag("ad_continue_button")
                    ) {
                        Text(
                            text = when {
                                remainingSeconds > 0 -> "PATIENTEZ (${remainingSeconds}s)"
                                isRewarded -> "RÉCUPÉRER"
                                else -> "CONTINUER"
                            },
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// REUSABLE NATIVE AD CARD ("Annonce" badge + thin cyan/pink neon border)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun NeonNativeAdCard(
    modifier: Modifier = Modifier,
    title: String = "Espace Partenaire",
    subtitle: String = "Contenu sponsorisé • AdMob Native Test",
    compact: Boolean = false
) {
    Surface(
        modifier = modifier
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(NeonCyan.copy(alpha = 0.78f), PlasmaMagenta.copy(alpha = 0.78f))
                ),
                shape = RoundedCornerShape(14.dp)
            )
            .testTag("native_ad_card"),
        shape = RoundedCornerShape(14.dp),
        color = CarbonSurface.copy(alpha = 0.92f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 26.dp else 40.dp)
                    .clip(RoundedCornerShape(if (compact) 7.dp else 10.dp))
                    .background(CarbonElevated)
                    .border(1.dp, PlasmaMagenta.copy(alpha = 0.55f), RoundedCornerShape(if (compact) 7.dp else 10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Campaign,
                    contentDescription = "Annonce sponsorisée",
                    tint = NeonCyan,
                    modifier = Modifier.size(if (compact) 15.dp else 22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(PlasmaMagenta.copy(alpha = 0.22f), RoundedCornerShape(4.dp))
                            .border(0.6.dp, PlasmaMagenta.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "Annonce",
                            color = PlasmaMagenta,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontSize = if (compact) 11.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ADMOB BANNER (Full bottom bar for menus, compact centered rect for race)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AdBannerBar(
    modifier: Modifier = Modifier,
    compactInRace: Boolean = false
) {
    Surface(
        modifier = modifier
            .then(
                if (compactInRace) Modifier.widthIn(min = 180.dp, max = 240.dp).height(28.dp)
                else Modifier.fillMaxWidth().height(30.dp)
            )
            .border(
                width = 0.8.dp,
                brush = Brush.horizontalGradient(
                    listOf(NeonCyan.copy(alpha = 0.55f), PlasmaMagenta.copy(alpha = 0.55f))
                ),
                shape = RoundedCornerShape(if (compactInRace) 8.dp else 0.dp)
            )
            .testTag(if (compactInRace) "race_compact_banner_ad" else "menu_banner_ad"),
        shape = RoundedCornerShape(if (compactInRace) 8.dp else 0.dp),
        color = Color(0xD9080E1B)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .background(NeonCyan.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "PUB",
                    color = NeonCyan,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (compactInRace) "Bannière AdMob Test" else "Bannière AdMob Test • ${AdMobTestIds.BANNER}",
                color = TextSecondary,
                fontSize = if (compactInRace) 9.sp else 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// PREMIUM HORIZONTAL PACKS PRO STORE (72h Welcome Offer + Upright Portrait Cards)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun CreditShopOverlay(
    currentCredits: Long,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val expiryMs = remember { CreditShopCatalog.getWelcomeOfferExpiryMs(context) }
    var remainingMs by remember { mutableLongStateOf((expiryMs - System.currentTimeMillis()).coerceAtLeast(0L)) }
    var comingSoonNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(expiryMs) {
        while (true) {
            remainingMs = (expiryMs - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    val welcomeOffer = CreditShopCatalog.WELCOME_OFFER
    val packs = CreditShopCatalog.STANDARD_PACKS

    fun notifyComingSoon(offer: CreditPackOffer) {
        comingSoonNotice = "Paiement Google Play vérifié par serveur bientôt disponible — ${offer.title} (${offer.priceDisplay})"
        scope.launch {
            delay(3000L)
            if (comingSoonNotice?.contains(offer.title) == true) {
                comingSoonNotice = null
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.94f))
            .clickable(enabled = true, onClick = {})
            .testTag("credit_shop_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .widthIn(max = 880.dp)
                .border(
                    1.5.dp,
                    Brush.horizontalGradient(listOf(NitroAmber, PlasmaMagenta, NeonCyan)),
                    RoundedCornerShape(22.dp)
                ),
            shape = RoundedCornerShape(22.dp),
            color = CarbonSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(listOf(NitroAmber.copy(alpha = 0.30f), PlasmaMagenta.copy(alpha = 0.25f))))
                                .border(1.dp, NitroAmber, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = NitroAmber,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "PACKS PRO & OFFRES SPÉCIALES",
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Solde : %,d CR • Validation serveur Google Play".format(currentCredits).replace(',', ' '),
                                color = NitroAmber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("credit_shop_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fermer Packs Pro",
                            tint = TextPrimary
                        )
                    }
                }

                // Prominent 72-Hour Welcome Special Offer Banner
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.6.dp,
                            Brush.horizontalGradient(listOf(NitroAmber, Color(0xFFFF6D00), PlasmaMagenta)),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { notifyComingSoon(welcomeOffer) }
                        .testTag("credit_pack_${welcomeOffer.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1F162A)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(NitroAmber.copy(alpha = 0.16f), Color.Transparent, PlasmaMagenta.copy(alpha = 0.14f))
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CreditStackArtwork(
                            tierLevel = 5,
                            accent = NitroAmber,
                            modifier = Modifier.size(width = 72.dp, height = 52.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(NitroAmber)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "OFFRE 72H",
                                        color = ObsidianBg,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Text(
                                    text = welcomeOffer.title,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = welcomeOffer.creditsFormatted,
                                    color = NitroAmber,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "Expire dans ${CreditShopCatalog.formatCountdown(remainingMs)}",
                                    color = Color(0xFFFFAB40),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            color = NitroAmber.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(1.3.dp, NitroAmber, RoundedCornerShape(10.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(welcomeOffer.priceDisplay, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
                                Text("Bientôt", color = NitroAmber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = comingSoonNotice != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    comingSoonNotice?.let { msg ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NitroAmber.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
                            shape = RoundedCornerShape(10.dp),
                            color = NitroAmber.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(16.dp))
                                Text(msg, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                            }
                        }
                    }
                }

                // Horizontal scrollable upright portrait rectangular premium cards!
                LazyRow(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("credit_packs_horizontal_row"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(packs, key = { _, it -> it.id }) { idx, offer ->
                        PremiumUprightPackCard(
                            offer = offer,
                            tierLevel = (idx + 1).coerceIn(1, 8),
                            onClick = { notifyComingSoon(offer) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PremiumUprightPackCard(
    offer: CreditPackOffer,
    tierLevel: Int,
    onClick: () -> Unit
) {
    val accent = Color(offer.accentHex)
    Surface(
        modifier = Modifier
            .width(154.dp)
            .fillMaxHeight()
            .border(
                width = if (offer.badge != null) 1.8.dp else 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(accent, accent.copy(alpha = 0.35f), accent.copy(alpha = 0.85f))
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .testTag("credit_pack_${offer.id}"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF10192B)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.18f), Color(0xFF0D1422), accent.copy(alpha = 0.12f))
                    )
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top: Pack name + optional badge
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (offer.badge != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(accent)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = offer.badge,
                            color = ObsidianBg,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(14.dp))
                }
                Text(
                    text = offer.title,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Center: Escalating layered credit/coin stack illustration
            CreditStackArtwork(
                tierLevel = tierLevel,
                accent = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 4.dp)
            )

            // Lower: Bold credit total + Bottom: Price button
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = offer.creditsFormatted,
                    color = accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.2.dp, accent, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = offer.priceDisplay,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 14.sp
                        )
                        Text(
                            text = "Bientôt",
                            color = accent,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 9.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditStackArtwork(
    tierLevel: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.52f

        // Radial glow aura
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.42f), Color(0xFFFFD54F).copy(alpha = 0.16f), Color.Transparent),
                center = Offset(cx, cy),
                radius = minOf(w, h) * 0.56f
            ),
            center = Offset(cx, cy),
            radius = minOf(w, h) * 0.56f
        )

        val coinGold = Color(0xFFFFD54F)
        val coinRim = Color(0xFFFF9800)
        val coinHighlight = Color(0xFFFFF8E1)

        // Number of stacked coin columns escalates visually with pack value (1..8)
        val columns = when {
            tierLevel <= 1 -> listOf(0f to 2)
            tierLevel == 2 -> listOf(-0.18f to 2, 0.18f to 3)
            tierLevel == 3 -> listOf(-0.26f to 2, 0f to 4, 0.26f to 3)
            tierLevel == 4 -> listOf(-0.30f to 3, -0.08f to 5, 0.14f to 4, 0.32f to 2)
            tierLevel == 5 -> listOf(-0.32f to 3, -0.11f to 5, 0.11f to 6, 0.32f to 4)
            else -> listOf(-0.36f to 4, -0.18f to 6, 0f to 7, 0.18f to 6, 0.36f to 4)
        }

        val coinW = w * 0.28f
        val coinH = h * 0.14f
        val stepY = (coinH * 0.62f).coerceAtLeast(4f)
        val baseY = h * 0.78f

        columns.forEach { (xFrac, count) ->
            val colX = cx + xFrac * w
            for (i in 0 until count) {
                val y = baseY - i * stepY
                // Side edge depth
                drawOval(
                    color = coinRim,
                    topLeft = Offset(colX - coinW * 0.5f, y - coinH * 0.38f + 3f),
                    size = Size(coinW, coinH)
                )
                // Gold face
                drawOval(
                    color = coinGold,
                    topLeft = Offset(colX - coinW * 0.5f, y - coinH * 0.5f),
                    size = Size(coinW, coinH)
                )
                // Specular glint
                drawOval(
                    color = coinHighlight.copy(alpha = 0.72f),
                    topLeft = Offset(colX - coinW * 0.32f, y - coinH * 0.36f),
                    size = Size(coinW * 0.38f, coinH * 0.35f)
                )
            }
        }

        // Sparkle stars around higher tiers
        val sparkCount = (tierLevel + 1).coerceIn(2, 7)
        for (i in 0 until sparkCount) {
            val angle = (i.toFloat() / sparkCount) * 2f * kotlin.math.PI.toFloat() + 0.4f
            val rx = cx + cos(angle) * (w * 0.36f)
            val ry = cy + sin(angle) * (h * 0.34f)
            drawCircle(color = coinHighlight.copy(alpha = 0.90f), radius = 2.6f, center = Offset(rx, ry))
            drawCircle(color = accent.copy(alpha = 0.55f), radius = 5.2f, center = Offset(rx, ry))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// SEASONAL EVENT BANNER + PARTICLE OVERLAY
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun SeasonalEventBanner(
    event: ActiveSeasonalEvent,
    modifier: Modifier = Modifier
) {
    val accent = Color(event.accentHex)
    val secondary = Color(event.secondaryHex)
    Surface(
        modifier = modifier
            .border(
                1.dp,
                Brush.horizontalGradient(listOf(accent, secondary)),
                RoundedCornerShape(12.dp)
            )
            .testTag("seasonal_event_banner"),
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg.copy(alpha = 0.84f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = event.badge,
                        color = accent,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = event.title,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = event.subtitle,
                    color = TextSecondary,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SeasonalParticleOverlay(
    event: ActiveSeasonalEvent,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "seasonal_particles")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )
    val c1 = Color(event.accentHex)
    val c2 = Color(event.secondaryHex)
    Canvas(modifier = modifier.fillMaxSize()) {
        val count = 18
        for (i in 0 until count) {
            val seed = i * 0.173f
            val xFrac = ((seed * 3.17f) + sin((phase * 6.28f) + i) * 0.03f).let {
                ((it % 1f) + 1f) % 1f
            }
            val yFrac = ((phase + seed * 1.9f) % 1f)
            val color = if (i % 2 == 0) c1 else c2
            val radius = when (event.particleStyle) {
                SeasonalParticleStyle.SNOW -> 4f + (i % 3) * 1.5f
                SeasonalParticleStyle.CONFETTI, SeasonalParticleStyle.SPARKS -> 4.5f
                SeasonalParticleStyle.HEARTS, SeasonalParticleStyle.PUMPKINS -> 5.5f
                SeasonalParticleStyle.PETALS, SeasonalParticleStyle.SUNRAYS -> 4f + cos(i.toFloat()) * 1.5f
            }
            drawCircle(
                color = color.copy(alpha = 0.34f),
                radius = radius.coerceAtLeast(2.5f),
                center = Offset(size.width * xFrac, size.height * yFrac)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// PRE-RACE LOADING SCREEN (artwork + JOUEUR roster + tips + checkered wipe)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun PreRaceLoadingOverlay(
    trackName: String,
    modeLabel: String,
    rosterNames: List<String>,
    progress: Float,
    wipeFraction: Float = 0f
) {
    val tip = remember(trackName, modeLabel) {
        val tips = listOf(
            "Conseils : Restez bien aligné avant de plonger dans les raccourcis sous-sol.",
            "Conseils : Le rayon Plasma suit automatiquement un rival proche !",
            "Conseils : Adaptez votre vitesse avant les tremplins pour contrôler la hauteur de saut.",
            "Conseils : En mode sans pouvoir, seuls les 3 premiers passent à la manche suivante.",
            "Conseils : Utilisez le nitro sur les lignes droites et anticipez les chevrons dorés."
        )
        val h1 = trackName.hashCode().toLong() and 0x7FFFFFFFL
        val h2 = modeLabel.hashCode().toLong() and 0x7FFFFFFFL
        tips[((h1 + h2) % tips.size.toLong()).toInt()]
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("pre_race_loading_overlay")
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_loading_banner),
            contentDescription = "Aperçu du circuit",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Neon dark gradient veil for readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ObsidianBg.copy(alpha = 0.90f),
                            ObsidianBg.copy(alpha = 0.56f),
                            ObsidianBg.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Track title + Tip + Progress bar
            Column(
                modifier = Modifier.weight(1.15f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = NeonCyan.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.border(1.dp, NeonCyan, RoundedCornerShape(6.dp))
                ) {
                    Text(
                        text = modeLabel.uppercase(),
                        color = NeonCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Text(
                    text = trackName.uppercase(),
                    color = TextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = tip,
                    color = NitroAmber,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "CHARGEMENT DE LA PISTE…",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${(progress * 100f).toInt().coerceIn(0, 100)}%",
                        color = NeonCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = NeonCyan,
                    trackColor = CarbonElevated
                )
            }

            // Right: JOUEUR Roster Card
            Surface(
                modifier = Modifier
                    .weight(0.85f)
                    .border(
                        1.2.dp,
                        Brush.verticalGradient(listOf(NeonCyan.copy(alpha = 0.8f), PlasmaMagenta.copy(alpha = 0.7f))),
                        RoundedCornerShape(16.dp)
                    ),
                shape = RoundedCornerShape(16.dp),
                color = CarbonSurface.copy(alpha = 0.90f)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Verified,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "JOUEUR",
                            color = NeonCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.5.sp
                        )
                    }
                    rosterNames.take(8).forEachIndexed { idx, name ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (idx == 0) NeonCyan.copy(alpha = 0.14f) else Color.Transparent,
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}. $name",
                                color = if (idx == 0) NeonCyan else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (idx == 0) FontWeight.Black else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (idx == 0) {
                                Text(
                                    text = "VOUS",
                                    color = NeonEmerald,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }
        }

        // Checkered flag wipe transition when loading completes
        if (wipeFraction > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cols = 14
                val rows = 8
                val cellW = size.width / cols
                val cellH = size.height / rows
                val revealX = size.width * wipeFraction
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val x = c * cellW
                        if (x <= revealX) {
                            val isWhite = (r + c) % 2 == 0
                            drawRect(
                                color = (if (isWhite) Color.White else Color(0xFF060912)).copy(
                                    alpha = (1f - (wipeFraction - 0.5f).coerceAtLeast(0f) * 1.4f).coerceIn(0f, 0.92f)
                                ),
                                topLeft = Offset(x, r * cellH),
                                size = Size(cellW + 1f, cellH + 1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdIconBadge(modifier: Modifier = Modifier, tint: Color = NitroAmber, size: Dp = 18.dp) {
    Icon(
        imageVector = Icons.Default.PlayCircle,
        contentDescription = "Vidéo publicitaire",
        tint = tint,
        modifier = modifier.size(size)
    )
}
