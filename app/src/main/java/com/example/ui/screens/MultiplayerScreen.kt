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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GameCatalog
import com.example.data.LeaderboardEntry
import com.example.data.OnlineRacer
import com.example.data.OnlineRoom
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

    val activeRoom = (activeRoomState as? UiState.Success)?.data
    val roomRacers = (roomRacersState as? UiState.Success)?.data ?: emptyList()

    var showCreateDialog by remember { mutableStateOf(false) }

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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("MULTIJOUEUR EN LIGNE", style = MaterialTheme.typography.headlineMedium, color = PlasmaMagenta)
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(NeonEmerald))
                Text("Live Internet", style = MaterialTheme.typography.labelMedium, color = NeonEmerald)
            }
            if (activeRoom == null) {
                NeonActionButton(
                    text = "Créer un salon",
                    icon = Icons.Filled.Add,
                    accent = PlasmaMagenta,
                    secondaryAccent = NeonCyan,
                    testTag = "create_room_button",
                    onClick = { showCreateDialog = true }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (activeRoom != null) {
            ActiveRoomStagingView(
                room = activeRoom,
                racers = roomRacers,
                isHost = activeRoom.hostUid == viewModel.currentUserId,
                onStart = { viewModel.startRoom(activeRoom) },
                onLeave = { viewModel.leaveRoom(activeRoom) }
            )
        } else {
            // 2-COLUMN LANDSCAPE: Salons Live LEFT + Classement RIGHT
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
                        Text("SALONS OUVERTS", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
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
                            if (state.data.isEmpty()) {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Groups, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(28.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text("Aucun salon ouvert", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text("Créez le premier salon en ligne !", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(state.data, key = { it.id }) { room ->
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
                        Text("CLASSEMENT APEX BLITZ", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                    LeaderboardSection(leaderboardState, modifier = Modifier.weight(1f))
                }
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
}

@Composable
private fun ActiveRoomStagingView(
    room: OnlineRoom,
    racers: List<OnlineRacer>,
    isHost: Boolean,
    onStart: () -> Unit,
    onLeave: () -> Unit
) {
    val track = TrackId.fromRaw(room.trackId)
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard(
            modifier = Modifier.weight(0.9f).fillMaxHeight(),
            borderColor = NeonCyan,
            accentGlow = NeonCyan
        ) {
            Text(room.roomName.uppercase(), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text("${track.label} • ${room.laps} tours", style = MaterialTheme.typography.bodyMedium, color = NeonCyan)
            Text("${room.memberUids.size}/${room.maxPlayers} pilotes connectés", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.weight(1f))
            if (isHost) {
                NeonActionButton(
                    text = "Lancer la course",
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
                    Text("En attente de l'hôte...", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = onLeave,
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("leave_room_button")
            ) {
                Text("Quitter le salon", color = PlasmaMagenta)
            }
        }

        GlassCard(modifier = Modifier.weight(1.1f).fillMaxHeight()) {
            Text("PILOTES CONNECTÉS", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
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
        title = { Text("Nouveau salon en ligne", style = MaterialTheme.typography.titleLarge, color = TextPrimary) },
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
                text = "Créer",
                testTag = "confirm_create_room_button",
                onClick = { onCreate(name, track, laps, 6) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler", color = TextSecondary) }
        }
    )
}
