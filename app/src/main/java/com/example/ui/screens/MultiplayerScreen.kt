package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FriendEntry
import com.example.data.FriendInvite
import com.example.data.GameCatalog
import com.example.data.LeaderboardEntry
import com.example.data.MatchmakingSeat
import com.example.data.OnlineRacer
import com.example.data.OnlineRoom
import com.example.data.TrackId
import com.example.data.UiState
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
import com.example.util.LocalAppStrings
import com.example.util.V1013Strings
import kotlinx.coroutines.launch
import com.example.viewmodel.AppViewModel

@Composable
fun MultiplayerScreen(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    BackHandler { viewModel.navigateBack() }

    val roomsState by viewModel.waitingRoomsState.collectAsStateWithLifecycle()
    val activeRoomState by viewModel.activeRoomState.collectAsStateWithLifecycle()
    val roomRacersState by viewModel.activeRoomRacersState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val myFriendCodeState by viewModel.myFriendCodeState.collectAsStateWithLifecycle()
    val incomingInvitesState by viewModel.incomingInvitesState.collectAsStateWithLifecycle()
    val matchmakingActive by viewModel.matchmakingActive.collectAsStateWithLifecycle()
    val isSearchingMatch by viewModel.isSearchingMatch.collectAsStateWithLifecycle()
    val matchmakingSeats by viewModel.matchmakingSeats.collectAsStateWithLifecycle()
    val friendPresence by viewModel.friendPresence.collectAsStateWithLifecycle()

    val activeRoom = (activeRoomState as? UiState.Success)?.data
    val roomRacers = (roomRacersState as? UiState.Success)?.data ?: emptyList()
    val friends = (friendsState as? UiState.Success)?.data ?: emptyList()
    val incomingInvites = (incomingInvitesState as? UiState.Success)?.data ?: emptyList()
    val myFriendCode = (myFriendCodeState as? UiState.Success)?.data
    val myCode = myFriendCode?.code

    // 0 = Monde (10J), 1 = Amis & Amical
    var activeTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showFriendlyDialog by remember { mutableStateOf(false) }

    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val activeRaceConfig by viewModel.activeRaceConfig.collectAsStateWithLifecycle()

    LaunchedEffect(activeRoom?.id, activeRoom?.status, activeRoom?.memberUids?.size, currentScreen, activeRaceConfig) {
        val room = activeRoom ?: return@LaunchedEffect
        val isFriendlyRoom = room.roomName.startsWith("Amical •")
        if (
            currentScreen == com.example.viewmodel.AppScreen.MULTIPLAYER &&
            activeRaceConfig == null &&
            room.status == "racing" &&
            !viewModel.isRoomDismissed(room.id) &&
            !matchmakingActive
        ) {
            viewModel.launchOnlineRace(room)
        } else if (
            currentScreen == com.example.viewmodel.AppScreen.MULTIPLAYER &&
            activeRaceConfig == null &&
            !isFriendlyRoom &&
            room.status == "waiting" &&
            room.hostUid == viewModel.currentUserId &&
            room.memberUids.size >= room.maxPlayers &&
            !matchmakingActive
        ) {
            // Auto-start simultaneously for all participants as soon as the 10-racer grid is full!
            viewModel.startRoom(room)
        }
    }

    val arenaSlides = remember(s.langCode, isSearchingMatch) {
        listOf(
            FloatingShowcaseSlide(
                id = "mp_world",
                imageRes = com.example.data.RacerNameGenerator.trackDrawableRes(TrackId.NEON_BAY),
                badge = "10 ${s.mpPlayersCount.uppercase()}",
                metaTag = s.mpLiveBadge,
                title = s.mpTitle,
                subtitle = "10 ${s.mpPlayersCount} • ${s.homeTracksLabel}",
                actionLabel = if (isSearchingMatch) s.searching.uppercase() else s.mpSearchBtn.uppercase(),
                actionIcon = Icons.Filled.Bolt,
                accent = NeonEmerald,
                secondaryAccent = NeonCyan,
                onAction = { if (!isSearchingMatch) viewModel.startQuickMatchmaking() }
            ),
            FloatingShowcaseSlide(
                id = "mp_friends",
                imageRes = com.example.data.RacerNameGenerator.trackDrawableRes(TrackId.SAKURA_PASS),
                badge = s.mpFriendlyRoom.uppercase(),
                metaTag = s.friends.uppercase(),
                title = s.friends.uppercase(),
                subtitle = s.homeNoFriends,
                actionLabel = s.friends.uppercase(),
                actionIcon = Icons.Filled.Groups,
                accent = NitroAmber,
                secondaryAccent = PlasmaMagenta,
                onAction = { activeTab = 1 }
            ),
            FloatingShowcaseSlide(
                id = "mp_night",
                imageRes = com.example.data.RacerNameGenerator.trackDrawableRes(TrackId.SKY_BRIDGE),
                badge = s.mpLiveBadge,
                metaTag = s.homeTracksLabel.uppercase(),
                title = "APEX BLITZ",
                subtitle = s.splashSubtitle,
                actionLabel = s.play.uppercase(),
                actionIcon = Icons.Filled.PlayArrow,
                accent = PlasmaMagenta,
                secondaryAccent = NeonCyan,
                onAction = { if (!isSearchingMatch) viewModel.startQuickMatchmaking() }
            )
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        FloatingAmbientBackdrop(accentA = PlasmaMagenta, accentB = NeonCyan)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
        // Header + Mode Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.navOnline.uppercase(), style = MaterialTheme.typography.headlineMedium, color = PlasmaMagenta)
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(NeonEmerald))
                if (activeRoom == null) {
                    ModeTabPill(
                        label = s.mpSearch10,
                        icon = Icons.Filled.Public,
                        selected = activeTab == 0,
                        accent = NeonCyan,
                        testTag = "mp_tab_world",
                        onClick = { activeTab = 0 }
                    )
                    ModeTabPill(
                        label = if (incomingInvites.isNotEmpty()) "${s.friends} (${incomingInvites.size})" else "${s.friends} (${friends.size})",
                        icon = Icons.Filled.Groups,
                        selected = activeTab == 1,
                        accent = if (incomingInvites.isNotEmpty()) NeonEmerald else NitroAmber,
                        testTag = "mp_tab_friends",
                        onClick = { activeTab = 1 }
                    )
                }
            }

            if (activeRoom == null && activeTab == 0) {
                if (isSearchingMatch) {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(NeonCyan.copy(alpha = 0.16f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp)
                            .testTag("quick_matchmaking_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NeonCyan, strokeWidth = 2.dp)
                        Text(s.searching, style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    }
                } else {
                    NeonActionButton(
                        text = s.mpSearch10,
                        icon = Icons.Filled.Bolt,
                        accent = NeonEmerald,
                        secondaryAccent = NeonCyan,
                        testTag = "quick_matchmaking_button",
                        onClick = { viewModel.startQuickMatchmaking() }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (activeRoom != null) {
            ActiveRoomStagingView(
                room = activeRoom,
                racers = roomRacers,
                matchmakingSeats = matchmakingSeats,
                friends = friends,
                friendPresence = friendPresence,
                isHost = activeRoom.hostUid == viewModel.currentUserId,
                matchmakingActive = matchmakingActive,
                onInviteFriend = { friend ->
                    viewModel.inviteFriendToFriendlyRace(
                        friend = friend,
                        trackId = TrackId.fromRaw(activeRoom.trackId),
                        laps = activeRoom.laps.toInt().coerceIn(1, 5)
                    )
                },
                onStart = { viewModel.startRoom(activeRoom) },
                onLeave = {
                    if (matchmakingActive) viewModel.cancelMatchmaking()
                    else viewModel.leaveRoom(activeRoom)
                }
            )
        } else if (activeTab == 0) {
            // WORLD ONLINE: Clean 1-tap real-player search + Global Leaderboard
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1.0f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FloatingShowcaseCard(
                        slides = arenaSlides,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        intervalMs = 4500L,
                        testTagPrefix = "mp_spotlight"
                    )
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonEmerald, accentGlow = NeonCyan) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.mpTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = if (isSearchingMatch) s.mpSearchingMatch else "10 ${s.mpPlayersCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSearchingMatch) NeonCyan else NeonEmerald
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            if (isSearchingMatch) {
                                Row(
                                    modifier = Modifier
                                        .width(156.dp)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(NeonCyan.copy(alpha = 0.16f))
                                        .border(1.dp, NeonCyan.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                        .testTag("world_start_search_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NeonCyan, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(s.searching, style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                                }
                            } else {
                                NeonActionButton(
                                    text = s.mpSearchBtn,
                                    icon = Icons.Filled.Bolt,
                                    accent = NeonEmerald,
                                    secondaryAccent = NeonCyan,
                                    testTag = "world_start_search_button",
                                    onClick = { viewModel.startQuickMatchmaking() },
                                    modifier = Modifier.width(156.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1.0f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.mpLeaderboardTitle.uppercase(), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                    LeaderboardSection(leaderboardState, modifier = Modifier.weight(1f))
                }
            }
        } else {
            // FRIENDS & INVITE TAB (live En ligne / Hors ligne status + auto-created rooms upon invite accept!)
            FriendsAndFriendlyTab(
                myCode = myCode,
                myCodeExpiresAtMs = myFriendCode?.expiresAtMs ?: 0L,
                friends = friends,
                friendPresence = friendPresence,
                incomingInvites = incomingInvites,
                onGenerateCode = { viewModel.generateMyFriendCode() },
                onRedeemCode = { code -> viewModel.redeemFriendCode(code) },
                onRemoveFriend = { uid -> viewModel.removeFriend(uid) },
                onInviteFriend = { friend -> viewModel.inviteFriendToFriendlyRace(friend, TrackId.entries.random(), 2) },
                onAcceptInvite = { invite -> viewModel.acceptFriendInvite(invite) },
                onDeclineInvite = { invite -> viewModel.declineFriendInvite(invite) },
                onNotifyCopied = { viewModel.audioEngine.playUiClick() },
                modifier = Modifier.weight(1f)
            )
        }
        }
    }

    if (showCreateDialog) {
        CreateRoomDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, trackId, laps, maxPlayers ->
                showCreateDialog = false
                viewModel.createRoom(name, trackId, laps, maxPlayers)
            }
        )
    }

    if (showFriendlyDialog) {
        CreateFriendlyRoomDialog(
            onDismiss = { showFriendlyDialog = false },
            onCreate = { trackId, laps ->
                showFriendlyDialog = false
                viewModel.createFriendlyRoom(trackId, laps)
            }
        )
    }
}

@Composable
private fun ModeTabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else CarbonElevated)
            .border(1.dp, if (selected) accent else CarbonBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) accent else TextSecondary, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) TextPrimary else TextSecondary, maxLines = 1)
    }
}

@Composable
private fun FriendsAndFriendlyTab(
    myCode: String?,
    myCodeExpiresAtMs: Long,
    friends: List<FriendEntry>,
    friendPresence: Map<String, Boolean>,
    incomingInvites: List<FriendInvite>,
    onGenerateCode: () -> Unit,
    onRedeemCode: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onInviteFriend: (FriendEntry) -> Unit,
    onAcceptInvite: (FriendInvite) -> Unit,
    onDeclineInvite: (FriendInvite) -> Unit,
    onNotifyCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    var codeInput by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }
    var remainingSec by remember(myCode, myCodeExpiresAtMs) {
        mutableIntStateOf(
            if (myCodeExpiresAtMs > 0L) ((myCodeExpiresAtMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            else 0
        )
    }

    LaunchedEffect(myCode, myCodeExpiresAtMs) {
        copiedNotice = false
        if (myCode == null || myCodeExpiresAtMs <= 0L) {
            remainingSec = 0
            return@LaunchedEffect
        }
        while (true) {
            val left = ((myCodeExpiresAtMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            remainingSec = left
            if (left <= 0) break
            kotlinx.coroutines.delay(1000L)
        }
    }
    val codeIsExpired = myCode != null && myCodeExpiresAtMs > 0L && remainingSec <= 0
    val countdownLabel = remember(remainingSec) {
        val m = remainingSec / 60
        val sec = remainingSec % 60
        "%02d:%02d".format(m, sec)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // LEFT: Generate code & Receive code
        Column(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonCyan) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                    Text(s.generateCode.uppercase(), style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    com.example.util.ExtraUiStrings.friendCodeExpiryNote(s.langCode),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                if (myCode != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianBg.copy(alpha = 0.85f))
                            .border(
                                1.dp,
                                if (codeIsExpired) DangerCrimson.copy(alpha = 0.7f) else NitroAmber.copy(alpha = 0.7f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = myCode,
                                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 4.sp, fontWeight = FontWeight.Bold),
                                color = if (codeIsExpired) TextMuted else NitroAmber
                            )
                            if (myCodeExpiresAtMs > 0L) {
                                Text(
                                    text = if (codeIsExpired) s.codeExpired else "5m • $countdownLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (codeIsExpired) DangerCrimson else NeonEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (!codeIsExpired) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NitroAmber.copy(alpha = 0.2f))
                                    .clickable {
                                        clipboard.setText(AnnotatedString(myCode))
                                        copiedNotice = true
                                        onNotifyCopied()
                                    }
                                    .padding(horizontal = 10.dp)
                                    .testTag("copy_friend_code_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = s.copyCode, tint = NitroAmber, modifier = Modifier.size(16.dp))
                                Text(if (copiedNotice) "OK" else s.copyCode, style = MaterialTheme.typography.labelSmall, color = NitroAmber)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                NeonActionButton(
                    text = if (myCode == null) s.generateCode else s.regenerateCode,
                    icon = Icons.Filled.Add,
                    accent = if (codeIsExpired || myCode == null) NeonCyan else NitroAmber,
                    secondaryAccent = NeonEmerald,
                    testTag = "generate_friend_code_button",
                    onClick = onGenerateCode,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NitroAmber) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(18.dp))
                    Text(s.addFriend.uppercase(), style = MaterialTheme.typography.labelLarge, color = NitroAmber)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12) },
                    label = { Text(s.friendCodeHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("redeem_friend_code_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NitroAmber,
                        unfocusedBorderColor = CarbonBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(Modifier.height(8.dp))
                NeonActionButton(
                    text = s.addFriend,
                    icon = Icons.Filled.GroupAdd,
                    accent = NitroAmber,
                    secondaryAccent = NeonEmerald,
                    enabled = codeInput.length >= 4,
                    testTag = "redeem_friend_code_button",
                    onClick = {
                        onRedeemCode(codeInput)
                        codeInput = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // RIGHT: Friendly Rooms + Friends List
        Column(
            modifier = Modifier.weight(1.05f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${s.friends.uppercase()} (${friends.size})", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Text(
                    s.mpFriendlyRoom,
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonEmerald
                )
            }

            if (incomingInvites.isNotEmpty()) {
                Text("${s.homeInvites.uppercase()} (${incomingInvites.size})", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                incomingInvites.forEach { inv ->
                    val invTrack = TrackId.fromRaw(inv.trackId)
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NeonEmerald, accentGlow = NeonEmerald) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.MailOutline, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(22.dp))
                                Column {
                                    Text(inv.fromName, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
                                    Text("${invTrack.label} • ${inv.laps}${s.careerLapsShort}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(
                                    onClick = { onAcceptInvite(inv) },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(NeonEmerald.copy(alpha = 0.22f))
                                        .testTag("accept_invite_${inv.id}")
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = s.homeAccept, tint = NeonEmerald)
                                }
                                IconButton(
                                    onClick = { onDeclineInvite(inv) },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(DangerCrimson.copy(alpha = 0.2f))
                                        .testTag("decline_invite_${inv.id}")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = s.homeDecline, tint = DangerCrimson)
                                }
                            }
                        }
                    }
                }
            }

            if (friends.isEmpty()) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(28.dp))
                        Column {
                            Text(s.friends, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(s.homeNoFriends, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(friends, key = { it.friendUid }) { friend ->
                        val online = friendPresence[friend.friendUid] == true
                        val badgeColor = if (online) NeonEmerald else TextMuted
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onInviteFriend(friend) }
                                .testTag("friend_row_${friend.friendUid}"),
                            borderColor = if (online) NeonEmerald.copy(alpha = 0.65f) else CarbonBorder
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Live status badge at the TOP of each friend card
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(badgeColor)
                                    )
                                    Text(
                                        text = if (online) "En ligne" else "Hors ligne",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(friend.friendName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text("${friend.friendCarName} • Code ${friend.friendCode}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            onClick = { onInviteFriend(friend) },
                                            modifier = Modifier.testTag("invite_friend_${friend.friendUid}")
                                        ) {
                                            Text(
                                                text = if (online) "Inviter" else "Inviter",
                                                color = if (online) NeonEmerald else TextSecondary
                                            )
                                        }
                                        IconButton(onClick = { onRemoveFriend(friend.friendUid) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Retirer", tint = DangerCrimson)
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
}

@Composable
private fun ActiveRoomStagingView(
    room: OnlineRoom,
    racers: List<OnlineRacer>,
    matchmakingSeats: List<MatchmakingSeat>,
    friends: List<FriendEntry>,
    friendPresence: Map<String, Boolean>,
    isHost: Boolean,
    matchmakingActive: Boolean,
    onInviteFriend: (FriendEntry) -> Unit,
    onStart: () -> Unit,
    onLeave: () -> Unit
) {
    val s = LocalAppStrings.current
    val track = TrackId.fromRaw(room.trackId)
    val isFriendly = room.roomName.startsWith("Amical •")
    val showListedSeats = !isFriendly && matchmakingSeats.isNotEmpty()
    val displayedCount = when {
        showListedSeats -> matchmakingSeats.size
        isFriendly -> racers.size.coerceAtLeast(room.memberUids.size)
        else -> racers.size.coerceAtLeast(room.memberUids.size)
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // LEFT PANEL: JOUEURS LISTÉS (only pseudo + car name)
        GlassCard(
            modifier = Modifier.weight(1.08f).fillMaxHeight(),
            borderColor = if (isFriendly) NitroAmber else NeonCyan
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.mpWaitingRooms.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isFriendly) NitroAmber else NeonCyan
                )
                Text(
                    text = if (isFriendly) "$displayedCount ${s.mpPlayersCount}" else "$displayedCount / 10",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonEmerald
                )
            }
            Spacer(Modifier.height(8.dp))
            if (showListedSeats) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(matchmakingSeats, key = { it.id }) { seat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBg.copy(alpha = 0.72f))
                                .border(1.dp, parseHexColor(seat.paintHex, NeonCyan).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = seat.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = seat.carName,
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else if (racers.isEmpty()) {
                Text(
                    if (isFriendly) "En attente de vos amis..." else "Synchronisation de la grille...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(racers, key = { it.userId }) { r ->
                        val spec = GameCatalog.carById(r.carModelId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBg.copy(alpha = 0.72f))
                                .border(1.dp, parseHexColor(r.paintHex, NeonCyan).copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = r.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = spec.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (r.userId == room.hostUid) NitroAmber else NeonCyan,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // RIGHT PANEL: Track Details, Invites (in Amical), Silent Search Spinner, Start/Leave
        GlassCard(
            modifier = Modifier.weight(0.92f).fillMaxHeight(),
            borderColor = if (isFriendly) NitroAmber else NeonCyan,
            accentGlow = if (isFriendly) NitroAmber else NeonCyan
        ) {
            Text(room.roomName.uppercase(), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            val trackLabel = if (room.trackId == "PENDING") "Circuit attribué à 10 pilotes" else track.label
            Text("$trackLabel • ${room.laps} tours", style = MaterialTheme.typography.bodyMedium, color = NeonCyan)
            Spacer(Modifier.height(6.dp))
            Text(
                if (isFriendly) "Uniquement vos amis invités"
                else "Recherche de pilotes dans le monde...",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )

            if (matchmakingActive && !isFriendly) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(NeonCyan.copy(alpha = 0.14f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NeonCyan, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Recherche d'adversaires...",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonCyan
                    )
                }
            }

            if (isFriendly && friends.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("INVITER D'AUTRES AMIS", style = MaterialTheme.typography.labelSmall, color = NitroAmber)
                Spacer(Modifier.height(4.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(friends, key = { it.friendUid }) { f ->
                        val alreadyIn = room.memberUids.contains(f.friendUid)
                        val online = friendPresence[f.friendUid] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianBg.copy(alpha = 0.65f))
                                .clickable(enabled = !alreadyIn) { onInviteFriend(f) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (online) NeonEmerald else TextMuted)
                                )
                                Text(f.friendName, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1)
                            }
                            Text(
                                text = when {
                                    alreadyIn -> "Présent"
                                    online -> "En ligne • Inviter"
                                    else -> "Hors ligne"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    alreadyIn -> NeonEmerald
                                    online -> NitroAmber
                                    else -> TextMuted
                                }
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            if (isFriendly && isHost) {
                NeonActionButton(
                    text = "Lancer ($displayedCount pilote${if (displayedCount > 1) "s" else ""})",
                    icon = Icons.Filled.PlayArrow,
                    accent = NeonEmerald,
                    secondaryAccent = NeonCyan,
                    testTag = "start_online_race_button",
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // Online rooms auto-start simultaneously once all 10 participants are ready (no manual Start button!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NeonCyan.copy(alpha = 0.14f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NeonEmerald, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isFriendly) "En attente de l'hôte..."
                        else if (displayedCount >= 10) "Grille complète ! Départ imminent..."
                        else "Départ automatique dès 10/10 ($displayedCount/10)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (displayedCount >= 10) NeonEmerald else NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = onLeave,
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("leave_room_button")
            ) {
                Text(if (matchmakingActive) "Annuler la recherche" else "Quitter le salon", color = PlasmaMagenta)
            }
        }
    }
}

@Composable
private fun RoomLobbyCard(room: OnlineRoom, onJoin: () -> Unit) {
    val s = LocalAppStrings.current
    val track = TrackId.fromRaw(room.trackId)
    val full = room.memberUids.size >= room.maxPlayers
    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = CarbonBorder) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(room.roomName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                val trackLabel = if (room.trackId == "PENDING") "Circuit à 10J" else track.label
                Text("$trackLabel • ${room.laps}${s.careerLapsShort} • ${room.memberUids.size}/${room.maxPlayers}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                Text("${s.mpHostBadge} : ${room.hostName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            NeonActionButton(
                text = s.mpJoin,
                enabled = !full,
                accent = NeonCyan,
                secondaryAccent = PlasmaMagenta,
                testTag = "join_room_${room.id}",
                onClick = onJoin,
                modifier = Modifier.width(120.dp)
            )
        }
    }
}

@Composable
private fun LeaderboardSection(
    state: UiState<List<LeaderboardEntry>>,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val vtx = remember(s.langCode) { V1013Strings.forLang(s.langCode) }
    var searchQuery by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    when (state) {
        is UiState.Loading -> Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NitroAmber)
        }
        is UiState.Error -> GlassCard(modifier = modifier.fillMaxWidth(), borderColor = PlasmaMagenta) {
            Text(s.mpLeaderboardTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                GlassCard(modifier = modifier.fillMaxWidth()) {
                    Text(s.homeNoLeaderboard, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            } else {
                val queryTrim = searchQuery.trim()
                val firstMatchIdx = remember(queryTrim, state.data) {
                    if (queryTrim.isBlank()) -1
                    else state.data.indexOfFirst { it.displayName.contains(queryTrim, ignoreCase = true) }
                }
                LaunchedEffect(firstMatchIdx) {
                    if (firstMatchIdx >= 0) {
                        listState.animateScrollToItem(firstMatchIdx)
                    }
                }
                Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(28) },
                        placeholder = { Text(vtx.searchDriverHint, style = MaterialTheme.typography.bodySmall, color = TextMuted) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = NeonCyan) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = s.close, tint = TextSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("leaderboard_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = CarbonBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    if (queryTrim.isNotBlank() && firstMatchIdx == -1) {
                        Text(
                            text = vtx.driverNotFound,
                            style = MaterialTheme.typography.labelSmall,
                            color = NitroAmber,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(state.data, key = { _, e -> e.userId }) { idx, entry ->
                            val isMatch = queryTrim.isNotBlank() && entry.displayName.contains(queryTrim, ignoreCase = true)
                            val rankColor = when (idx) {
                                0 -> NitroAmber
                                1 -> TextPrimary
                                2 -> PlasmaMagenta
                                else -> TextSecondary
                            }
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isMatch) scope.launch { listState.animateScrollToItem(idx) }
                                    },
                                borderColor = when {
                                    isMatch -> NeonCyan
                                    idx < 3 -> rankColor
                                    else -> CarbonBorder
                                },
                                accentGlow = if (isMatch) NeonCyan else null
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Text("#${idx + 1}", style = MaterialTheme.typography.titleLarge, color = rankColor, modifier = Modifier.width(38.dp))
                                        Column {
                                            Text(
                                                entry.displayName,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = if (isMatch) FontWeight.ExtraBold else FontWeight.SemiBold
                                                ),
                                                color = if (isMatch) NeonCyan else TextPrimary,
                                                maxLines = 1
                                            )
                                            Text("${entry.carName} • ${s.levelShort} ${entry.level} • ${entry.wins}W", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("${entry.fans}", style = MaterialTheme.typography.titleMedium, color = PlasmaMagenta)
                                        Text(s.fans.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextMuted)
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
private fun CreateRoomDialog(
    onDismiss: () -> Unit,
    onCreate: (String, TrackId, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf("Nocturne Blitz") }
    var track by remember { mutableStateOf(TrackId.NEON_BAY) }
    var laps by remember { mutableIntStateOf(2) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        title = { Text("Nouveau salon mondial", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(36) },
                    label = { Text("Nom du salon") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = CarbonBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TrackId.entries) { tid ->
                        val active = tid == track
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) NeonCyan else CarbonElevated)
                                .clickable { track = tid }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(tid.label, style = MaterialTheme.typography.labelSmall, color = if (active) ObsidianBg else TextPrimary)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { l ->
                        val active = laps == l
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) PlasmaMagenta else CarbonElevated)
                                .clickable { laps = l },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$l tours", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            NeonActionButton(
                text = "Créer (10J)",
                testTag = "confirm_create_room_button",
                onClick = { onCreate(name, track, laps, 10) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler", color = TextSecondary) }
        }
    )
}

@Composable
private fun CreateFriendlyRoomDialog(
    onDismiss: () -> Unit,
    onCreate: (TrackId, Int) -> Unit
) {
    var track by remember { mutableStateOf(TrackId.NEON_BAY) }
    var laps by remember { mutableIntStateOf(2) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        title = { Text("Créer une Course Amicale", style = MaterialTheme.typography.titleLarge, color = NitroAmber) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Vos adversaires seront uniquement les amis que vous invitez dans le salon (aucun bot).",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonEmerald
                )
                Text("Circuit", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TrackId.entries) { tid ->
                        val active = tid == track
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) NitroAmber else CarbonElevated)
                                .clickable { track = tid }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(tid.label, style = MaterialTheme.typography.labelSmall, color = if (active) ObsidianBg else TextPrimary)
                        }
                    }
                }

                Text("Nombre de tours", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { l ->
                        val active = laps == l
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) PlasmaMagenta else CarbonElevated)
                                .clickable { laps = l },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$l tours", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            NeonActionButton(
                text = "Créer le salon",
                accent = NitroAmber,
                secondaryAccent = NeonEmerald,
                testTag = "confirm_create_friendly_button",
                onClick = { onCreate(track, laps) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler", color = TextSecondary) }
        }
    )
}
