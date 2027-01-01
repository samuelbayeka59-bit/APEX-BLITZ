package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AdMobManager
import com.example.data.ActiveAdType
import com.example.data.AppUpdateManager
import com.example.data.BlockingReason
import com.example.data.GameRepository
import com.example.data.NetworkMonitor
import com.example.data.performSignOut
import com.example.ui.screens.AdOverlayHost
import com.example.ui.screens.ApexLandscapeNavRail
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CareerScreen
import com.example.ui.screens.CreditShopOverlay
import com.example.ui.screens.ForcedUpdateBlockingModal
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.MultiplayerScreen
import com.example.ui.screens.OfflineRequiredOverlay
import com.example.ui.screens.RaceScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ApexBlitzTheme
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.util.AppLocale
import com.example.util.AppStrings
import com.example.util.EngagementJobService
import com.example.util.LocalAppStrings
import com.example.util.NotificationHelper
import com.example.viewmodel.AppScreen
import com.example.viewmodel.AppViewModel
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.data.FriendInvite
import com.example.data.TrackId
import com.example.data.UiState
import com.example.util.V1013Strings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        EngagementJobService.schedulePeriodicOnly(this)
        setContent {
            ApexBlitzTheme {
                ApexBlitzRoot()
            }
        }
    }
}

@Composable
private fun ApexBlitzRoot() {
    val context = LocalContext.current
    var rootLanguageCode by remember { mutableStateOf(AppLocale.getSavedLanguageCode(context)) }
    val sessionPrefs = remember {
        context.getSharedPreferences("apex_blitz_session", android.content.Context.MODE_PRIVATE)
    }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isNexusVerified by remember {
        val u = Firebase.auth.currentUser
        val cachedUid = sessionPrefs.getString("verified_uid", null)
        mutableStateOf(u != null && cachedUid == u.uid)
    }
    var verifiedDisplayName by remember {
        mutableStateOf(sessionPrefs.getString("verified_display_name", null))
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val u = auth.currentUser
            currentUser = u
            if (u == null) {
                isNexusVerified = false
                verifiedDisplayName = null
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val splashNetMonitor = remember(context) { NetworkMonitor(context.applicationContext) }
    val splashIsOnline by splashNetMonitor.isOnline.collectAsStateWithLifecycle()
    DisposableEffect(splashNetMonitor) {
        onDispose { splashNetMonitor.release() }
    }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_LOCALE_CHANGED) {
                    rootLanguageCode = AppLocale.syncWithSystemLanguage(context)
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_LOCALE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    var splashDone by remember { mutableStateOf(false) }
    var lastBackgroundMs by remember { mutableStateOf(0L) }
    val bgLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(bgLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> lastBackgroundMs = System.currentTimeMillis()
                Lifecycle.Event.ON_RESUME -> {
                    rootLanguageCode = AppLocale.syncWithSystemLanguage(context)
                    val awayMs = if (lastBackgroundMs > 0L) System.currentTimeMillis() - lastBackgroundMs else 0L
                    if (lastBackgroundMs > 0L && awayMs >= 10L * 60_000L) {
                        splashDone = false
                        lastBackgroundMs = 0L
                    }
                }
                else -> Unit
            }
        }
        bgLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { bgLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val user = currentUser
    CompositionLocalProvider(LocalAppStrings provides AppStrings.forCode(rootLanguageCode)) {
        if (!splashDone) {
            SplashScreen(
                isOnline = splashIsOnline,
                onRetryNetwork = { splashNetMonitor.checkCurrentlyOnline() },
                onFinished = { splashDone = true }
            )
        } else if (user == null || !isNexusVerified) {
            AuthScreen(
                currentLanguageCode = rootLanguageCode,
                onLanguageChanged = { newCode ->
                    AppLocale.saveLanguageCode(context, newCode)
                    rootLanguageCode = newCode
                },
                onAuthSuccess = { displayName ->
                    val activeUid = Firebase.auth.currentUser?.uid
                    if (activeUid != null) {
                        sessionPrefs.edit()
                            .putString("verified_uid", activeUid)
                            .putString("verified_display_name", displayName)
                            .apply()
                    }
                    verifiedDisplayName = displayName
                    currentUser = Firebase.auth.currentUser
                    isNexusVerified = true
                }
            )
        } else {
            key(user.uid) {
                val viewModel: AppViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val nexusDatabaseId = app.getString(R.string.nexus_firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            val nexusDb = FirebaseFirestore.getInstance(nexusDatabaseId)
                            AppViewModel(
                                repository = GameRepository(db = db, nexusDb = nexusDb),
                                networkMonitor = NetworkMonitor(app),
                                currentUserId = user.uid,
                                initialDisplayName = verifiedDisplayName ?: user.displayName,
                                adMobManager = AdMobManager(app),
                                appUpdateManager = AppUpdateManager(app)
                            )
                        }
                    }
                )
                val vmLang by viewModel.languageCode.collectAsStateWithLifecycle()
                LaunchedEffect(vmLang) {
                    if (vmLang != rootLanguageCode) rootLanguageCode = vmLang
                }
                CompositionLocalProvider(LocalAppStrings provides AppStrings.forCode(vmLang)) {
                    ApexBlitzAuthenticatedApp(
                        viewModel = viewModel,
                        onSignedOut = {
                            sessionPrefs.edit().clear().apply()
                            isNexusVerified = false
                            verifiedDisplayName = null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ApexBlitzAuthenticatedApp(
    viewModel: AppViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val activeRaceConfig by viewModel.activeRaceConfig.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    // Request POST_NOTIFICATIONS runtime permission on Android 13+ once per launch
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && isOnline) {
            NotificationHelper.flushPendingNotifications(context)
        }
    }
    LaunchedEffect(Unit) {
        NotificationHelper.ensureChannel(context)
        EngagementJobService.schedulePeriodicOnly(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.appUpdateManager?.checkForUpdateAndOrigin()
    }

    // Pause / resume audio streams AND force immediate connectivity check on resume!
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    EngagementJobService.isAppInForeground = false
                    viewModel.audioEngine.pauseAudio()
                    // Arm OS network-connect job with zero extra latency so Android wakes the service
                    // when the phone connects to internet while closed (NotificationHelper enforces cooldown!).
                    EngagementJobService.schedulePeriodicOnly(context)
                    EngagementJobService.scheduleOnNextConnect(context, delayMs = 0L)
                }
                Lifecycle.Event.ON_RESUME -> {
                    EngagementJobService.isAppInForeground = true
                    EngagementJobService.cancelConnectJob(context)
                    viewModel.syncSystemLanguage()
                    viewModel.audioEngine.resumeAudio()
                    viewModel.verifyFirebaseConnection()
                    EngagementJobService.schedulePeriodicOnly(context)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(statusMsg) {
        val msg = statusMsg
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val hasCompletedTutorial by viewModel.hasCompletedTutorial.collectAsStateWithLifecycle()
    val profileLoadedState by viewModel.profileState.collectAsStateWithLifecycle()
    var tutorialAutoTriggered by remember { mutableStateOf(false) }
    LaunchedEffect(hasCompletedTutorial, profileLoadedState, screen, activeRaceConfig) {
        if (!tutorialAutoTriggered &&
            !hasCompletedTutorial &&
            profileLoadedState is UiState.Success &&
            screen == AppScreen.HOME &&
            activeRaceConfig == null
        ) {
            tutorialAutoTriggered = true
            viewModel.startTutorialRace()
        }
    }

    if (screen == AppScreen.RACE && activeRaceConfig != null) {
        RaceScreen(config = activeRaceConfig!!, viewModel = viewModel)
    } else {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = CarbonSurface,
                        contentColor = TextPrimary,
                        actionColor = NeonCyan
                    )
                }
            }
        ) { _ ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.Horizontal
                        )
                    )
            ) {
                ApexLandscapeNavRail(
                    currentScreen = screen,
                    onNavigate = { viewModel.navigateTo(it) },
                    modifier = Modifier.fillMaxHeight()
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (screen) {
                        AppScreen.HOME -> HomeHubScreen(
                            viewModel = viewModel,
                            onSignOut = {
                                performSignOut(credentialManager, scope) {
                                    onSignedOut()
                                }
                            }
                        )
                        AppScreen.CAREER -> CareerScreen(viewModel = viewModel)
                        AppScreen.GARAGE -> GarageScreen(viewModel = viewModel)
                        AppScreen.MULTIPLAYER -> MultiplayerScreen(viewModel = viewModel)
                        AppScreen.RACE -> Unit
                    }
                }
            }
            if (!isOnline) {
                OfflineRequiredOverlay(
                    onRetry = {
                        viewModel.audioEngine.playUiClick()
                        viewModel.verifyFirebaseConnection()
                    }
                )
            }

            // Global incoming friend invite popup shown on ANY non-racing menu screen
            val incomingInvitesState by viewModel.incomingInvitesState.collectAsStateWithLifecycle()
            val pendingInvite = (incomingInvitesState as? UiState.Success)
                ?.data
                ?.firstOrNull { it.status == "pending" }
            val vmLangCode by viewModel.languageCode.collectAsStateWithLifecycle()
            if (pendingInvite != null && isOnline && activeRaceConfig == null) {
                val tx = V1013Strings.forLang(vmLangCode)
                GlobalFriendInviteDialog(
                    invite = pendingInvite,
                    title = tx.inviteReceivedTitle,
                    joinLabel = tx.inviteJoin,
                    declineLabel = tx.inviteDecline,
                    onAccept = {
                        viewModel.audioEngine.playUiClick()
                        viewModel.acceptFriendInvite(pendingInvite)
                    },
                    onDecline = {
                        viewModel.audioEngine.playUiClick()
                        viewModel.declineFriendInvite(pendingInvite)
                    }
                )
            }
        }
    }

    // Global overlays: Packs Pro Credit Store, Power-Up Boutique, AdMob host, and Forced Update gate
    val showCreditShop by viewModel.showCreditShop.collectAsStateWithLifecycle()
    val showPowerUpBoutique by viewModel.showPowerUpBoutique.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val activeProfile = (profileState as? UiState.Success)?.data ?: viewModel.currentProfile()
    if (showCreditShop) {
        CreditShopOverlay(
            currentCredits = activeProfile.credits,
            onDismiss = { viewModel.closeCreditShop() }
        )
    }
    if (showPowerUpBoutique) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color(0xB8040812))
                .clickable(enabled = true, onClick = { viewModel.closePowerUpBoutique() })
                .padding(horizontal = 12.dp, vertical = 14.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(modifier = Modifier.fillMaxWidth().clickable(enabled = true, onClick = {})) {
                com.example.ui.screens.PowerUpShopDrawer(
                    profile = activeProfile,
                    onUnlock = { viewModel.unlockPowerUp(it) },
                    onUpgrade = { viewModel.upgradePowerUp(it) },
                    onClose = { viewModel.closePowerUpBoutique() }
                )
            }
        }
    }

    val adManager = viewModel.adMobManager
    if (adManager != null) {
        val adState by adManager.state.collectAsStateWithLifecycle()
        if (adState.activeAd != ActiveAdType.NONE) {
            AdOverlayHost(
                activeAdType = adState.activeAd,
                purposeLabel = adState.adPurposeLabel,
                onCompleted = { adManager.completeActiveAd() },
                onCancel = { adManager.cancelActiveAd() }
            )
        }
    }

    val updateManager = viewModel.appUpdateManager
    if (updateManager != null) {
        val updateState by updateManager.state.collectAsStateWithLifecycle()
        if (updateState.reason != BlockingReason.NONE) {
            ForcedUpdateBlockingModal(
                state = updateState,
                onUpdateClick = {
                    scope.launch { updateManager.triggerUpdateAction() }
                }
            )
        }
    }
}

@Composable
private fun GlobalFriendInviteDialog(
    invite: FriendInvite,
    title: String,
    joinLabel: String,
    declineLabel: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val trackLabel = TrackId.fromRaw(invite.trackId).label
    Dialog(onDismissRequest = onDecline) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(18.dp),
            color = CarbonSurface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.GroupAdd,
                    contentDescription = title,
                    tint = NeonCyan
                )
                Text(
                    text = title,
                    color = NeonCyan,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "${invite.fromName} • $trackLabel (${invite.laps}T)",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("global_invite_decline_button")
                    ) {
                        Text(declineLabel, color = Color(0xFFFF6B8A), fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("global_invite_accept_button")
                    ) {
                        Text(joinLabel, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
