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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.GameRepository
import com.example.data.NexusAuthCheckResult
import com.example.data.attemptAutoSignIn
import com.example.data.launchNexusEmailPicker
import com.example.data.signOutImmediately
import com.example.game.AudioEngine
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NitroAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlasmaMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onAuthSuccess: (displayName: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val repository = remember { GameRepository(context) }
    val menuAudio = remember { AudioEngine() }

    // 0 = Créer un compte, 1 = Se connecter
    var activeTab by remember { mutableIntStateOf(0) }
    var pseudo by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsWarning by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        menuAudio.startMenuMusic()
        onDispose {
            menuAudio.release()
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthenticatedUser = { user ->
                scope.launch {
                    when (val res = repository.verifyAndLinkExistingNexusAccount(user.uid)) {
                        is NexusAuthCheckResult.Success -> onAuthSuccess(res.account.displayName)
                        is NexusAuthCheckResult.AccountNotFound -> {
                            signOutImmediately(credentialManager)
                        }
                        else -> Unit
                    }
                }
            },
            onUnauthenticated = { },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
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
                    Brush.horizontalGradient(
                        0f to ObsidianBg.copy(alpha = 0.80f),
                        0.45f to ObsidianBg.copy(alpha = 0.86f),
                        1f to ObsidianBg.copy(alpha = 0.96f)
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .widthIn(max = 1040.dp)
                .align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT PANEL: Brand & Nexus Family Showcase
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(NitroAmber.copy(alpha = 0.16f))
                        .border(1.dp, NitroAmber.copy(alpha = 0.7f), RoundedCornerShape(50.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.nexus_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = NitroAmber,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "APEX BLITZ",
                    style = MaterialTheme.typography.displayLarge,
                    color = TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(3.dp)
                        .background(Brush.horizontalGradient(listOf(NitroAmber, NeonCyan)))
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.nexus_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.auth_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeatureBadge("8 Bonus", Icons.Filled.Bolt, NeonCyan)
                    FeatureBadge("Garage 3D", Icons.Filled.DirectionsCar, NitroAmber)
                    FeatureBadge("En ligne", Icons.Filled.Public, PlasmaMagenta)
                }
            }

            // RIGHT PANEL: Compte Nexus Card (NO Guest Button)
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(20.dp))
                    .background(CarbonSurface.copy(alpha = 0.94f))
                    .border(1.dp, CarbonBorder, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 2-Tab Selector matching Atelier des Merveilles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg.copy(alpha = 0.72f))
                ) {
                    NexusAuthTab(
                        title = stringResource(R.string.nexus_create_tab),
                        active = activeTab == 0,
                        modifier = Modifier.weight(1f),
                        testTag = "nexus_tab_create"
                    ) {
                        menuAudio.playUiClick()
                        activeTab = 0
                        feedbackMessage = null
                    }
                    NexusAuthTab(
                        title = stringResource(R.string.nexus_login_tab),
                        active = activeTab == 1,
                        modifier = Modifier.weight(1f),
                        testTag = "nexus_tab_login"
                    ) {
                        menuAudio.playUiClick()
                        activeTab = 1
                        feedbackMessage = null
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (activeTab == 0) {
                    Text(
                        text = "Nouveau Pilote Nexus",
                        style = MaterialTheme.typography.titleLarge,
                        color = NitroAmber,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Choisissez votre pseudo puis sélectionnez votre adresse e-mail vérifiée pour rejoindre la famille Nexus.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pseudo,
                        onValueChange = { pseudo = it.take(32) },
                        label = { Text(stringResource(R.string.nexus_pseudo_hint)) },
                        leadingIcon = {
                            Icon(Icons.Filled.Badge, contentDescription = null, tint = NitroAmber)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nexus_pseudo_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NitroAmber,
                            unfocusedBorderColor = CarbonBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = NitroAmber,
                            unfocusedLabelColor = TextSecondary
                        )
                    )
                } else {
                    Text(
                        text = "Connexion Membre Nexus",
                        style = MaterialTheme.typography.titleLarge,
                        color = NitroAmber,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Appuyez ci-dessous et choisissez votre adresse e-mail Nexus. Vos sauvegardes Apex Blitz sont isolées dans leur propre dossier.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (feedbackMessage != null) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background((if (feedbackIsWarning) NitroAmber else DangerCrimson).copy(alpha = 0.16f))
                            .border(
                                1.dp,
                                (if (feedbackIsWarning) NitroAmber else DangerCrimson).copy(alpha = 0.72f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Text(
                            text = feedbackMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Primary Gold CTA Button
                val isCreate = activeTab == 0
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isLoading) CarbonElevated else NitroAmber)
                        .clickable(enabled = !isLoading) {
                            menuAudio.playUiClick()
                            feedbackMessage = null
                            if (isCreate && pseudo.trim().isEmpty()) {
                                feedbackIsWarning = true
                                feedbackMessage = "Veuillez saisir votre pseudo Nexus avant de continuer."
                                return@clickable
                            }
                            isLoading = true
                            launchNexusEmailPicker(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthenticatedUser = { user ->
                                    if (isCreate) {
                                        when (val res = repository.registerNexusAccount(user.uid, pseudo, user.email)) {
                                            is NexusAuthCheckResult.Success -> {
                                                isLoading = false
                                                onAuthSuccess(res.account.displayName)
                                            }
                                            is NexusAuthCheckResult.AlreadyExistsInFamily -> {
                                                signOutImmediately(credentialManager)
                                                isLoading = false
                                                activeTab = 1
                                                feedbackIsWarning = true
                                                feedbackMessage = "Ce compte appartient déjà à la famille Nexus ! Utilisez l'onglet Se connecter."
                                            }
                                            is NexusAuthCheckResult.Error -> {
                                                signOutImmediately(credentialManager)
                                                isLoading = false
                                                feedbackIsWarning = false
                                                feedbackMessage = res.message
                                            }
                                            is NexusAuthCheckResult.AccountNotFound -> {
                                                signOutImmediately(credentialManager)
                                                isLoading = false
                                                feedbackIsWarning = false
                                                feedbackMessage = "Erreur inattendue. Réessayez."
                                            }
                                        }
                                    } else {
                                        when (val res = repository.verifyAndLinkExistingNexusAccount(user.uid)) {
                                            is NexusAuthCheckResult.Success -> {
                                                isLoading = false
                                                onAuthSuccess(res.account.displayName)
                                            }
                                            is NexusAuthCheckResult.AccountNotFound -> {
                                                signOutImmediately(credentialManager)
                                                isLoading = false
                                                activeTab = 0
                                                feedbackIsWarning = true
                                                feedbackMessage = "Aucun Compte Nexus trouvé pour cette adresse. Créez votre compte dans l'onglet Créer un compte."
                                            }
                                            is NexusAuthCheckResult.Error -> {
                                                signOutImmediately(credentialManager)
                                                isLoading = false
                                                feedbackIsWarning = false
                                                feedbackMessage = res.message
                                            }
                                            is NexusAuthCheckResult.AlreadyExistsInFamily -> {
                                                isLoading = false
                                            }
                                        }
                                    }
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    feedbackIsWarning = false
                                    feedbackMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        }
                        .testTag(if (isCreate) "nexus_create_button" else "nexus_login_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = NitroAmber,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isCreate) Icons.Filled.PersonAdd else Icons.Filled.Login,
                                contentDescription = null,
                                tint = ObsidianBg,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(if (isCreate) R.string.nexus_create_cta else R.string.nexus_login_cta),
                                style = MaterialTheme.typography.labelLarge,
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Info note matching screenshot (no guest/visitor option!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NeonCyan.copy(alpha = 0.08f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.MarkEmailRead,
                        contentDescription = null,
                        tint = NitroAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Sélecteur d'adresse automatique : un seul Compte Nexus pour toute la famille, avec sauvegardes et ID dédiés pour Apex Blitz.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun NexusAuthTab(
    title: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(3.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) NitroAmber else TextSecondary,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (active) NitroAmber else Color.Transparent)
        )
    }
}

@Composable
private fun FeatureBadge(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            maxLines = 1
        )
    }
}
