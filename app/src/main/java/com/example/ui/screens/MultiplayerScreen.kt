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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FriendEntry
import com.example.data.GameCatalog
import com.example.data.LeaderboardEntry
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
import com.example.viewmodel.AppViewModel

@Composable
fun MultiplayerScreen(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler { viewModel.navigateBack() }

    val roomsState by viewModel.waitingRoomsState.collectAsStateWithLifecycle()
    val activeRoomState by viewModel.activeRoomState.collectAsStateWithLifecycle()
    val roomRacersState by viewModel.activeRoomRacersState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val myFriendCodeState by viewModel.myFriendCodeState.collectAsStateWithLifecycle()
    val matchmakingActive by viewModel.matchmakingActive.collectAsStateWithLifecycle()
    val matchmakingCountdown by viewModel.matchmakingCountdownSec.collectAsStateWithLifecycle()

    val activeRoom = (activeRoomState as? UiState.Success)?.data
    val roomRacers = (roomRacersState as? UiState.Success)?.data ?: emptyList()
    val friends = (friendsState as? UiState.Success)?.data ?: emptyList()
    val myCode = (myFriendCodeState as? UiState.Success)?.data?.code

    // 0 = Monde (10J), 1 = Amis & Amical
    var activeTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showFriendlyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(activeRoom?.id, activeRoom?.status) {
        if (activeRoom != null && activeRoom.status == "racing") {
            viewModel.launchOnlineRace(activeRoom)
        }
    }

    Column(
        modifier = modifier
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
                Text("EN LIGNE", style = MaterialTheme.typography.headlineMedium, color = PlasmaMagenta)
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(NeonEmerald))
                if (activeRoom == null) {
                    ModeTabPill(
                        label = "Monde (10J)",
                        icon = Icons.Filled.Public,
                        selected = activeTab == 0,
                        accent = NeonCyan,
                        testTag = "mp_tab_world",
                        onClick = { activeTab = 0 }
                    )
                    ModeTabPill(
                        label = "Amis & Amical (${friends.size})",
                        icon = Icons.Filled.Groups,
                        selected = activeTab == 1,
                        accent = NitroAmber,
                        testTag = "mp_tab_friends",
                        onClick = { activeTab = 1 }
                    )
                }
            }

            if (activeRoom == null) {
                if (activeTab == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        NeonActionButton(
                            text = "Match rapide 10J",
                            icon = Icons.Filled.Bolt,
                            accent = NeonEmerald,
                            secondaryAccent = NeonCyan,
                            testTag = "quick_matchmaking_button",
                            onClick = { viewModel.startQuickMatchmaking() }
                        )
                        NeonActionButton(
                            text = "Salon",
                            icon = Icons.Filled.Add,
                            accent = PlasmaMagenta,
                            secondaryAccent = NeonCyan,
                            testTag = "create_room_button",
                            onClick = { showCreateDialog = true }
                        )
                    }
                } else {
                    NeonActionButton(
                        text = "Course Amicale",
                        icon = Icons.Filled.SportsEsports,
                        accent = NitroAmber,
                        secondaryAccent = PlasmaMagenta,
                        testTag = "create_friendly_room_button",
                        onClick = { showFriendlyDialog = true }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (activeRoom != null) {
            ActiveRoomStagingView(
                room = activeRoom,
                racers = roomRacers,
                isHost = activeRoom.hostUid == viewModel.currentUserId,
                matchmakingActive = matchmakingActive,
                matchmakingCountdownSec = matchmakingCountdown,
                onStart = { viewModel.startRoom(activeRoom) },
                onLeave = {
                    if (matchmakingActive) viewModel.cancelMatchmaking()
                    else viewModel.leaveRoom(activeRoom)
                }
            )
        } else if (activeTab == 0) {
            // WORLD ONLINE: Public rooms (excluding Amical rooms) + Leaderboard
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1.1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = PlasmaMagenta, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PARTIES MONDIALES (10 PILOTES)", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                    when (val state = roomsState) {
                        is UiState.Loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = NeonCyan)
                        }
                        is UiState.Error -> GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = PlasmaMagenta) {
                            Text("Connexion aux salons impossible", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        is UiState.Success -> {
                            val worldRooms = state.data.filterNot { it.roomName.startsWith("Amical •") }
                            if (worldRooms.isEmpty()) {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(28.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text("Aucune partie en attente", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text("Appuyez sur Match rapide 10J pour lancer une course mondiale !", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(worldRooms, key = { it.id }) { room ->
                                        RoomLobbyCard(room = room, onJoin = { viewModel.joinRoom(room) })
                                    }
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(0.9f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CLASSEMENT MONDIAL", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                    LeaderboardSection(leaderboardState, modifier = Modifier.weight(1f))
                }
            }
        } else {
            // FRIENDS & AMICAL ONLINE TAB
            FriendsAndFriendlyTab(
                myCode = myCode,
                friends = friends,
                friendlyRooms = ((roomsState as? UiState.Success)?.data ?: emptyList())
                    .filter {
                        it.roomName.startsWith("Amical •") &&
                            (it.hostUid == viewModel.currentUserId || friends.any { f -> f.friendUid == it.hostUid })
                    },
                onGenerateCode = { viewModel.generateMyFriendCode() },
                onRedeemCode = { code -> viewModel.redeemFriendCode(code) },
                onRemoveFriend = { uid -> viewModel.removeFriend(uid) },
                onJoinRoom = { room -> viewModel.joinRoom(room) },
                onCreateFriendly = { showFriendlyDialog = true },
                onNotifyCopied = { viewModel.audioEngine.playUiClick() },
                modifier = Modifier.weight(1f)
            )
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
            onCreate = { trackId, laps, opponentCount ->
                showFriendlyDialog = false
                viewModel.createFriendlyRoom(trackId, laps, opponentCount)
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
    friends: List<FriendEntry>,
    friendlyRooms: List<OnlineRoom>,
    onGenerateCode: () -> Unit,
    onRedeemCode: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onJoinRoom: (OnlineRoom) -> Unit,
    onCreateFriendly: () -> Unit,
    onNotifyCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var codeInput by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }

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
                    Text("GÉNÉRER UN CODE AMI", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Partagez ce code à votre ami pour qu'il vous ajoute instantanément.",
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
                            .border(1.dp, NitroAmber.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = myCode,
                            style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 4.sp, fontWeight = FontWeight.Bold),
                            color = NitroAmber
                        )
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
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copier", tint = NitroAmber, modifier = Modifier.size(16.dp))
                            Text(if (copiedNotice) "Copié !" else "Copier", style = MaterialTheme.typography.labelSmall, color = NitroAmber)
                        }
                    }
                } else {
                    NeonActionButton(
                        text = "Générer un code",
                        icon = Icons.Filled.Add,
                        accent = NeonCyan,
                        secondaryAccent = NitroAmber,
                        testTag = "generate_friend_code_button",
                        onClick = onGenerateCode,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = NitroAmber) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(18.dp))
                    Text("RECEVOIR UN CODE AMI", style = MaterialTheme.typography.labelLarge, color = NitroAmber)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12) },
                    label = { Text("Collez le code reçu") },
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
                    text = "Ajouter cet ami",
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
                Text("MES AMIS (${friends.size})", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Text(
                    "Course privée en ligne",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonEmerald
                )
            }

            if (friendlyRooms.isNotEmpty()) {
                Text("SALONS AMICAUX OUVERTS", style = MaterialTheme.typography.labelSmall, color = NitroAmber)
                friendlyRooms.forEach { room ->
                    RoomLobbyCard(room = room, onJoin = { onJoinRoom(room) })
                }
            }

            if (friends.isEmpty()) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = NitroAmber, modifier = Modifier.size(28.dp))
                        Column {
                            Text("Aucun ami ajouté", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Générez un code ou recevez celui d'un ami pour jouer en amical.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(friends, key = { it.friendUid }) { friend ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = CarbonBorder) {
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
                                    TextButton(onClick = onCreateFriendly) {
                                        Text("Défier", color = NeonEmerald)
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

@Composable
private fun ActiveRoomStagingView(
    room: OnlineRoom,
    racers: List<OnlineRacer>,
    isHost: Boolean,
    matchmakingActive: Boolean,
    matchmakingCountdownSec: Int,
    onStart: () -> Unit,
    onLeave: () -> Unit
) {
    val track = TrackId.fromRaw(room.trackId)
    val isFriendly = room.roomName.startsWith("Amical •")
    val realCount = room.memberUids.size
    val targetTotal = if (isFriendly) room.maxPlayers.toInt().coerceIn(2, 10) else 10
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard(
            modifier = Modifier.weight(0.9f).fillMaxHeight(),
            borderColor = if (isFriendly) NitroAmber else NeonCyan,
            accentGlow = if (isFriendly) NitroAmber else NeonCyan
        ) {
            Text(room.roomName.uppercase(), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text("${track.label} • ${room.laps} tours", style = MaterialTheme.typography.bodyMedium, color = NeonCyan)
            Spacer(Modifier.height(6.dp))
            Text(
                "$realCount / $targetTotal pilotes prêts",
                style = MaterialTheme.typography.titleMedium,
                color = NeonEmerald
            )
            Text(
                if (isFriendly) "Course amicale en ligne • ${targetTotal - 1} adversaires"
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
                        .background(NitroAmber.copy(alpha = 0.16f))
                        .border(1.dp, NitroAmber.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NitroAmber, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Départ auto dans ${matchmakingCountdownSec}s...",
                        style = MaterialTheme.typography.labelLarge,
                        color = NitroAmber
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (isHost) {
                NeonActionButton(
                    text = if (isFriendly) "Lancer (${targetTotal} pilotes)" else "Lancer la course",
                    icon = Icons.Filled.PlayArrow,
                    accent = NeonEmerald,
                    secondaryAccent = NeonCyan,
                    testTag = "start_online_race_button",
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NeonCyan, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("En attente du départ...", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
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

        GlassCard(modifier = Modifier.weight(1.1f).fillMaxHeight()) {
            Text("PILOTES EN SALON", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(Modifier.height(8.dp))
            if (racers.isEmpty()) {
                Text("Synchronisation de la grille...", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Column {
                                Text(r.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(spec.name, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Text(
                                text = if (r.userId == room.hostUid) "HÔTE" else "PRÊT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (r.userId == room.hostUid) NitroAmber else NeonEmerald
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomLobbyCard(room: OnlineRoom, onJoin: () -> Unit) {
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
                Text("${track.label} • ${room.laps} tours • ${room.memberUids.size}/${room.maxPlayers}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                Text("Hôte : ${room.hostName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            NeonActionButton(
                text = if (full) "Complet" else "Rejoindre",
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
    when (state) {
        is UiState.Loading -> Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NitroAmber)
        }
        is UiState.Error -> GlassCard(modifier = modifier.fillMaxWidth(), borderColor = PlasmaMagenta) {
            Text("Classement indisponible", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                GlassCard(modifier = modifier.fillMaxWidth()) {
                    Text("Terminez votre première course pour apparaître ici !", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            } else {
                LazyColumn(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.data, key = { _, e -> e.userId }) { idx, entry ->
                        val rankColor = when (idx) {
                            0 -> NitroAmber
                            1 -> TextPrimary
                            2 -> PlasmaMagenta
                            else -> TextSecondary
                        }
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (idx < 3) rankColor else CarbonBorder
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Text("#${idx + 1}", style = MaterialTheme.typography.titleLarge, color = rankColor, modifier = Modifier.width(38.dp))
                                    Column {
                                        Text(entry.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
                                        Text("${entry.carName} • Niv. ${entry.level} • ${entry.wins}V", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${entry.fans}", style = MaterialTheme.typography.titleMedium, color = PlasmaMagenta)
                                    Text("FANS", style = MaterialTheme.typography.labelSmall, color = TextMuted)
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
    onCreate: (TrackId, Int, Int) -> Unit
) {
    var track by remember { mutableStateOf(TrackId.NEON_BAY) }
    var laps by remember { mutableIntStateOf(2) }
    var opponentCount by remember { mutableIntStateOf(1) } // 1..9 opponents -> 2..10 total racers

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        title = { Text("Créer une Course Amicale", style = MaterialTheme.typography.titleLarge, color = NitroAmber) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

                Text("Nombre d'adversaires (${opponentCount + 1} pilotes au total)", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (opponentCount > 1) opponentCount-- },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CarbonElevated)
                            .testTag("friendly_opp_minus")
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Moins", tint = TextPrimary)
                    }
                    Text(
                        text = "$opponentCount adversaire${if (opponentCount > 1) "s" else ""}",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonCyan
                    )
                    IconButton(
                        onClick = { if (opponentCount < 9) opponentCount++ },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CarbonElevated)
                            .testTag("friendly_opp_plus")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Plus", tint = TextPrimary)
                    }
                }
            }
        },
        confirmButton = {
            NeonActionButton(
                text = "Créer (${opponentCount + 1}J)",
                accent = NitroAmber,
                secondaryAccent = NeonEmerald,
                testTag = "confirm_create_friendly_button",
                onClick = { onCreate(track, laps, opponentCount) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler", color = TextSecondary) }
        }
    )
}
