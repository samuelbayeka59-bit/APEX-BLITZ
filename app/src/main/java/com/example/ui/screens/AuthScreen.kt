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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.GameRepository
import com.example.data.NexusAuthCheckResult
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
import com.example.util.LocalAppStrings
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    currentLanguageCode: String = "fr",
    onLanguageChanged: (String) -> Unit = {},
    onAuthSuccess: (displayName: String) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val repository = remember { GameRepository(context) }
    val menuAudio = remember { AudioEngine() }

    // 0 = Créer un compte, 1 = Se connecter (par défaut sur Se connecter pour éviter les créations accidentelles)
    var activeTab by remember { mutableIntStateOf(1) }
    var pseudo by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsWarning by remember { mutableStateOf(false) }
    var showLangPicker by remember { mutableStateOf(false) }
    var acceptedLegalTerms by remember { mutableStateOf(false) }
    var highlightLegalError by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        menuAudio.startMenuMusic()
        onDispose {
            menuAudio.release()
        }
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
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
                            text = s.authBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = NitroAmber,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                // Compact Language Selector Button opening all 20 supported languages
                val currentLangObj = remember(currentLanguageCode) {
                    com.example.util.AppLocale.byCode(currentLanguageCode)
                }
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg.copy(alpha = 0.80f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .clickable {
                            menuAudio.playUiClick()
                            showLangPicker = true
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("auth_lang_picker_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.Public,
                        contentDescription = s.language,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${currentLangObj.nativeName} (${currentLangObj.code.uppercase()})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = NeonCyan,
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
                    text = s.authTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = s.authSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeatureBadge(com.example.util.ExtraUiStrings.authBadgePowers(s.langCode), Icons.Filled.Bolt, NeonCyan)
                    FeatureBadge(com.example.util.ExtraUiStrings.authBadgeGarage(s.langCode), Icons.Filled.DirectionsCar, NitroAmber)
                    FeatureBadge(s.navOnline, Icons.Filled.Public, PlasmaMagenta)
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
                        title = s.authTabCreate,
                        active = activeTab == 0,
                        modifier = Modifier.weight(1f),
                        testTag = "nexus_tab_create"
                    ) {
                        menuAudio.playUiClick()
                        activeTab = 0
                        feedbackMessage = null
                    }
                    NexusAuthTab(
                        title = s.authTabLogin,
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
                        text = com.example.util.ExtraUiStrings.authCreateHeading(s.langCode),
                        style = MaterialTheme.typography.titleLarge,
                        color = NitroAmber,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = com.example.util.ExtraUiStrings.authCreateBody(s.langCode),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pseudo,
                        onValueChange = { pseudo = it.take(32) },
                        label = { Text(s.authPseudoHint) },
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
                        text = com.example.util.ExtraUiStrings.authLoginHeading(s.langCode),
                        style = MaterialTheme.typography.titleLarge,
                        color = NitroAmber,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = com.example.util.ExtraUiStrings.authLoginBody(s.langCode),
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

                Spacer(Modifier.height(10.dp))

                // Mandatory legal consent checkbox with clickable Privacy Policy & Terms links (all 20 languages)
                val legalText = remember(s.langCode) {
                    com.example.util.V1013Strings.legalConsent(s.langCode)
                }
                val linkBlue = Color(0xFF60A5FA)
                val legalAnnotated = remember(legalText) {
                    buildAnnotatedString {
                        append(legalText.prefix)
                        withLink(
                            LinkAnnotation.Url(
                                url = "https://apex-blitz.samuelbayeka59.workers.dev/privacy.html",
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = linkBlue,
                                        textDecoration = TextDecoration.Underline,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            )
                        ) {
                            append(legalText.privacy)
                        }
                        append(legalText.andWord)
                        withLink(
                            LinkAnnotation.Url(
                                url = "https://apex-blitz.samuelbayeka59.workers.dev/terms.html",
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = linkBlue,
                                        textDecoration = TextDecoration.Underline,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            )
                        ) {
                            append(legalText.terms)
                        }
                        append(legalText.suffix)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (highlightLegalError && !acceptedLegalTerms) DangerCrimson.copy(alpha = 0.14f)
                            else CarbonElevated.copy(alpha = 0.55f)
                        )
                        .border(
                            width = if (highlightLegalError && !acceptedLegalTerms) 1.5.dp else 1.dp,
                            color = when {
                                highlightLegalError && !acceptedLegalTerms -> NitroAmber
                                acceptedLegalTerms -> NeonCyan.copy(alpha = 0.55f)
                                else -> CarbonBorder
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = acceptedLegalTerms,
                        onCheckedChange = { checked ->
                            menuAudio.playUiClick()
                            acceptedLegalTerms = checked
                            if (checked) {
                                highlightLegalError = false
                                if (feedbackMessage == legalText.mustAcceptError) {
                                    feedbackMessage = null
                                }
                            }
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = NeonCyan,
                            uncheckedColor = if (highlightLegalError) NitroAmber else TextSecondary,
                            checkmarkColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("legal_consent_checkbox")
                    )
                    Text(
                        text = legalAnnotated,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp, top = 4.dp, bottom = 4.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Primary Gold CTA Button
                val isCreate = activeTab == 0
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            when {
                                isLoading -> CarbonElevated
                                !acceptedLegalTerms -> NitroAmber.copy(alpha = 0.45f)
                                else -> NitroAmber
                            }
                        )
                        .clickable(enabled = !isLoading) {
                            menuAudio.playUiClick()
                            feedbackMessage = null
                            if (!acceptedLegalTerms) {
                                highlightLegalError = true
                                feedbackIsWarning = true
                                feedbackMessage = legalText.mustAcceptError
                                return@clickable
                            }
                            if (isCreate && pseudo.trim().isEmpty()) {
                                feedbackIsWarning = true
                                feedbackMessage = com.example.util.ExtraUiStrings.authErrEnterName(s.langCode)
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
                                                feedbackMessage = com.example.util.ExtraUiStrings.authErrAlreadyExists(s.langCode)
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
                                                feedbackMessage = com.example.util.ExtraUiStrings.authErrUnexpected(s.langCode)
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
                                                feedbackMessage = com.example.util.ExtraUiStrings.authErrNotFound(s.langCode)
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = NitroAmber,
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = s.authConnecting,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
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
                                text = if (isCreate) s.authCreateCta else s.authLoginCta,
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
                        text = s.authFastNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        if (showLangPicker) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showLangPicker = false },
                containerColor = CarbonSurface,
                title = {
                    Text(
                        text = s.language,
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonCyan
                    )
                },
                text = {
                    val rows = remember { com.example.util.AppLocale.supportedLanguages.chunked(2) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { lang ->
                                    val active = currentLanguageCode.equals(lang.code, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) NeonCyan.copy(alpha = 0.24f) else ObsidianBg)
                                            .border(1.dp, if (active) NeonCyan else CarbonBorder, RoundedCornerShape(10.dp))
                                            .clickable {
                                                menuAudio.playUiClick()
                                                onLanguageChanged(lang.code)
                                                showLangPicker = false
                                            }
                                            .padding(horizontal = 8.dp)
                                            .testTag("auth_lang_${lang.code}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = lang.nativeName,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (active) NeonCyan else TextPrimary,
                                            maxLines = 1
                                        )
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
                    androidx.compose.material3.TextButton(
                        onClick = { showLangPicker = false },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(s.close, color = NitroAmber)
                    }
                }
            )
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
