package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CarSpec
import com.example.data.CareerResult
import com.example.data.ControlMode
import com.example.data.FriendCode
import com.example.data.FriendEntry
import com.example.data.GameCatalog
import com.example.data.GameRepository
import com.example.data.LeaderboardEntry
import com.example.data.NexusAccount
import com.example.data.OnlineRacer
import com.example.data.OnlineRoom
import com.example.data.OwnedCar
import com.example.data.PlayerProfile
import com.example.data.RaceConfig
import com.example.data.RaceOutcome
import com.example.data.TrackId
import com.example.data.UiState
import com.example.game.AudioEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    CAREER,
    GARAGE,
    MULTIPLAYER,
    RACE
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    private val repository: GameRepository,
    val currentUserId: String,
    initialDisplayName: String?
) : ViewModel() {

    val audioEngine = AudioEngine()

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _previousScreen = MutableStateFlow(AppScreen.HOME)

    private val _activeRaceConfig = MutableStateFlow<RaceConfig?>(null)
    val activeRaceConfig: StateFlow<RaceConfig?> = _activeRaceConfig.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    private val _controlMode = MutableStateFlow(ControlMode.TOUCH)
    val controlMode: StateFlow<ControlMode> = _controlMode.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _musicMuted = MutableStateFlow(false)
    val musicMuted: StateFlow<Boolean> = _musicMuted.asStateFlow()

    private val _sfxMuted = MutableStateFlow(false)
    val sfxMuted: StateFlow<Boolean> = _sfxMuted.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _matchmakingActive = MutableStateFlow(false)
    val matchmakingActive: StateFlow<Boolean> = _matchmakingActive.asStateFlow()

    private val _matchmakingCountdownSec = MutableStateFlow(15)
    val matchmakingCountdownSec: StateFlow<Int> = _matchmakingCountdownSec.asStateFlow()

    private var matchmakingJob: kotlinx.coroutines.Job? = null

    val nexusAccountState: StateFlow<UiState<NexusAccount?>> = repository.observeNexusAccount(currentUserId)
        .map<NexusAccount?, UiState<NexusAccount?>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeNexusAccount") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val profileState: StateFlow<UiState<PlayerProfile?>> = repository.observeProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile?>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeProfile") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val ownedCarsState: StateFlow<UiState<List<OwnedCar>>> = repository.observeOwnedCars(currentUserId)
        .map<List<OwnedCar>, UiState<List<OwnedCar>>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeOwnedCars") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val careerResultsState: StateFlow<UiState<List<CareerResult>>> = repository.observeCareerResults(currentUserId)
        .map<List<CareerResult>, UiState<List<CareerResult>>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeCareerResults") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val waitingRoomsState: StateFlow<UiState<List<OnlineRoom>>> = repository.observeWaitingRooms(currentUserId)
        .map<List<OnlineRoom>, UiState<List<OnlineRoom>>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeWaitingRooms") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard(currentUserId)
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeLeaderboard") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val friendsState: StateFlow<UiState<List<FriendEntry>>> = repository.observeFriends(currentUserId)
        .map<List<FriendEntry>, UiState<List<FriendEntry>>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeFriends") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myFriendCodeState: StateFlow<UiState<FriendCode?>> = repository.observeMyFriendCode(currentUserId)
        .map<FriendCode?, UiState<FriendCode?>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeMyFriendCode") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(null))

    val activeRoomState: StateFlow<UiState<OnlineRoom?>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(UiState.Success(null))
            else repository.observeRoom(roomId, currentUserId)
                .map<OnlineRoom?, UiState<OnlineRoom?>> { UiState.Success(it) }
                .catch { error -> unwrapOrRethrow(error, "observeRoom") { emit(UiState.Error(it)) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(null))

    val activeRoomRacersState: StateFlow<UiState<List<OnlineRacer>>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeRoomRacers(roomId, currentUserId)
                .map<List<OnlineRacer>, UiState<List<OnlineRacer>>> { UiState.Success(it) }
                .catch { error -> unwrapOrRethrow(error, "observeRoomRacers") { emit(UiState.Error(it)) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    init {
        viewModelScope.launch {
            repository.ensurePlayerInitialized(currentUserId)
                .onFailure { _statusMessage.value = "Synchronisation profil indisponible." }
        }
        audioEngine.startMenuMusic()
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }

    fun navigateTo(screen: AppScreen) {
        if (screen != _currentScreen.value && _currentScreen.value != AppScreen.RACE) {
            _previousScreen.value = _currentScreen.value
        }
        audioEngine.playNavSwoosh()
        if (screen != AppScreen.RACE) {
            audioEngine.stopEngine()
            audioEngine.startMenuMusic()
        }
        _currentScreen.value = screen
    }

    fun navigateBack() {
        audioEngine.playUiClick()
        when (_currentScreen.value) {
            AppScreen.RACE -> {
                _activeRaceConfig.value = null
                audioEngine.stopEngine()
                audioEngine.startMenuMusic()
                _currentScreen.value = _previousScreen.value
            }
            AppScreen.CAREER, AppScreen.GARAGE, AppScreen.MULTIPLAYER -> {
                _currentScreen.value = AppScreen.HOME
            }
            AppScreen.HOME -> Unit
        }
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        audioEngine.isMuted = next
    }

    fun toggleMusic() {
        val next = !_musicMuted.value
        _musicMuted.value = next
        audioEngine.musicMuted = next
    }

    fun toggleSfx() {
        val next = !_sfxMuted.value
        _sfxMuted.value = next
        audioEngine.sfxMuted = next
    }

    fun toggleControlMode() {
        audioEngine.playUiClick()
        _controlMode.value = if (_controlMode.value == ControlMode.TOUCH) ControlMode.TILT else ControlMode.TOUCH
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun currentProfile(): PlayerProfile =
        (profileState.value as? UiState.Success)?.data ?: PlayerProfile(userId = currentUserId)

    fun currentOwnedCars(): List<OwnedCar> =
        (ownedCarsState.value as? UiState.Success)?.data ?: emptyList()

    fun currentSelectedCarPair(): Pair<CarSpec, OwnedCar> {
        val profile = currentProfile()
        val spec = GameCatalog.carById(profile.selectedCarId)
        val owned = currentOwnedCars().firstOrNull { it.carModelId == spec.id } ?: OwnedCar(
            userId = currentUserId,
            carModelId = spec.id,
            paintHex = spec.defaultPaint,
            rimHex = spec.defaultRim,
            underglowHex = spec.defaultUnderglow
        )
        return Pair(spec, owned)
    }

    fun launchQuickRace(trackId: TrackId = TrackId.NEON_BAY) {
        val (spec, owned) = currentSelectedCarPair()
        val profile = currentProfile()
        _previousScreen.value = _currentScreen.value
        _activeRaceConfig.value = RaceConfig(
            trackId = trackId,
            laps = 2,
            carSpec = spec,
            ownedCar = owned,
            playerName = profile.displayName
        )
        _currentScreen.value = AppScreen.RACE
    }

    fun launchCareerEvent(eventId: String) {
        val event = GameCatalog.careerEvents.firstOrNull { it.id == eventId } ?: return
        val (spec, owned) = currentSelectedCarPair()
        val profile = currentProfile()
        _previousScreen.value = AppScreen.CAREER
        _activeRaceConfig.value = RaceConfig(
            trackId = event.trackId,
            laps = event.laps,
            carSpec = spec,
            ownedCar = owned,
            eventDef = event,
            playerName = profile.displayName
        )
        _currentScreen.value = AppScreen.RACE
    }

    fun launchOnlineRace(room: OnlineRoom) {
        val (spec, owned) = currentSelectedCarPair()
        val profile = currentProfile()
        val isFriendly = room.roomName.startsWith("Amical •")
        _previousScreen.value = AppScreen.MULTIPLAYER
        _activeRaceConfig.value = RaceConfig(
            trackId = TrackId.fromRaw(room.trackId),
            laps = room.laps.toInt().coerceIn(1, 5),
            carSpec = spec,
            ownedCar = owned,
            onlineRoomId = room.id,
            isOnlineHost = room.hostUid == currentUserId,
            onlineMemberUids = room.memberUids,
            playerName = profile.displayName,
            isFriendlyRace = isFriendly,
            totalRacersCount = if (isFriendly) room.maxPlayers.toInt().coerceIn(2, 10) else 10
        )
        _currentScreen.value = AppScreen.RACE
    }

    fun submitRaceOutcome(outcome: RaceOutcome) {
        val profile = currentProfile()
        viewModelScope.launch {
            repository.recordRaceOutcome(currentUserId, profile, outcome)
                .onFailure { _statusMessage.value = "Impossible de sauvegarder le résultat." }
            val roomId = outcome.config.onlineRoomId
            if (roomId != null && outcome.position == 1) {
                repository.finishOnlineRoom(currentUserId, roomId, profile.displayName)
            }
        }
    }

    fun publishOnlineTelemetry(
        roomId: String,
        memberUids: List<String>,
        progress: Double,
        lap: Int,
        lateralOffset: Double,
        speedKmh: Double,
        heading: Double,
        shieldActive: Boolean,
        finished: Boolean,
        finishTimeMs: Long
    ) {
        val (_, owned) = currentSelectedCarPair()
        val profile = currentProfile()
        viewModelScope.launch {
            repository.publishRacerTelemetry(
                userId = currentUserId,
                roomId = roomId,
                memberUids = memberUids,
                displayName = profile.displayName,
                car = owned,
                progress = progress,
                lap = lap,
                lateralOffset = lateralOffset,
                speedKmh = speedKmh,
                heading = heading,
                shieldActive = shieldActive,
                finished = finished,
                finishTimeMs = finishTimeMs
            )
        }
    }

    // --- GARAGE ACTIONS ---

    fun buyCar(spec: CarSpec) {
        val profile = currentProfile()
        if (profile.credits < spec.unlockCost) {
            _statusMessage.value = "Crédits insuffisants (${spec.unlockCost} requis)."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.buyCar(currentUserId, spec, profile.credits)
                .onSuccess {
                    audioEngine.playPurchaseChime()
                    audioEngine.playCarRev(spec.bodyStyle)
                    _statusMessage.value = "${spec.name} débloquée et équipée !"
                }
                .onFailure { _statusMessage.value = "Achat impossible pour le moment." }
            _isBusy.value = false
        }
    }

    fun selectCar(spec: CarSpec) {
        audioEngine.playCarRev(spec.bodyStyle)
        viewModelScope.launch {
            repository.selectCar(currentUserId, spec)
                .onSuccess { _statusMessage.value = "${spec.name} équipée." }
                .onFailure { _statusMessage.value = "Sélection impossible." }
        }
    }

    fun saveCarCustomization(
        carModelId: String,
        paintHex: String,
        rimHex: String,
        underglowHex: String,
        liveryIndex: Int
    ) {
        viewModelScope.launch {
            repository.customizeCar(currentUserId, carModelId, paintHex, rimHex, underglowHex, liveryIndex)
                .onSuccess {
                    audioEngine.playPurchaseChime()
                    _statusMessage.value = "Personnalisation enregistrée."
                }
                .onFailure { _statusMessage.value = "Sauvegarde de la peinture impossible." }
        }
    }

    fun upgradeStat(car: OwnedCar, statField: String) {
        val profile = currentProfile()
        viewModelScope.launch {
            _isBusy.value = true
            repository.upgradeCarStat(currentUserId, car, statField, profile.credits)
                .onSuccess {
                    audioEngine.playPurchaseChime()
                    _statusMessage.value = "Amélioration installée !"
                }
                .onFailure { _statusMessage.value = it.message ?: "Crédits insuffisants." }
            _isBusy.value = false
        }
    }

    fun updateCallsign(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateDisplayName(currentUserId, name)
                .onSuccess { _statusMessage.value = "Pseudo mis à jour." }
                .onFailure { _statusMessage.value = "Modification impossible." }
        }
    }

    // --- ONLINE MULTIPLAYER LOBBY ACTIONS ---

    fun createRoom(roomName: String, trackId: TrackId, laps: Int, maxPlayers: Int) {
        val profile = currentProfile()
        val (_, owned) = currentSelectedCarPair()
        viewModelScope.launch {
            _isBusy.value = true
            repository.createOnlineRoom(currentUserId, profile.displayName, roomName, trackId, laps, maxPlayers, owned)
                .onSuccess { roomId ->
                    _activeRoomId.value = roomId
                    _statusMessage.value = "Salon créé ! En attente de pilotes..."
                }
                .onFailure { _statusMessage.value = "Création du salon impossible." }
            _isBusy.value = false
        }
    }

    fun joinRoom(room: OnlineRoom) {
        val profile = currentProfile()
        val (_, owned) = currentSelectedCarPair()
        viewModelScope.launch {
            _isBusy.value = true
            repository.joinOnlineRoom(currentUserId, profile.displayName, room, owned)
                .onSuccess { _activeRoomId.value = room.id }
                .onFailure { _statusMessage.value = "Impossible de rejoindre ce salon." }
            _isBusy.value = false
        }
    }

    fun leaveRoom(room: OnlineRoom?) {
        matchmakingJob?.cancel()
        matchmakingJob = null
        _matchmakingActive.value = false
        val idToLeave = room?.id ?: _activeRoomId.value
        _activeRoomId.value = null
        if (room != null && idToLeave != null) {
            viewModelScope.launch {
                repository.leaveOnlineRoom(currentUserId, room)
            }
        }
    }

    fun startRoom(room: OnlineRoom) {
        matchmakingJob?.cancel()
        matchmakingJob = null
        _matchmakingActive.value = false
        viewModelScope.launch {
            _isBusy.value = true
            repository.startOnlineRoom(currentUserId, room.id)
                .onFailure { _statusMessage.value = "Démarrage impossible." }
            _isBusy.value = false
        }
    }

    /**
     * Real Firebase 10-player matchmaking:
     * Joins an existing waiting room or creates a 10-player room, counts down 15s
     * while real humans join, then auto-launches with bots filling remaining seats!
     */
    fun startQuickMatchmaking(preferredTrack: TrackId = TrackId.NEON_BAY) {
        val profile = currentProfile()
        val (_, owned) = currentSelectedCarPair()
        matchmakingJob?.cancel()
        _matchmakingActive.value = true
        _matchmakingCountdownSec.value = 15
        matchmakingJob = viewModelScope.launch {
            _isBusy.value = true
            val res = repository.findOrCreateMatchmakingRoom(
                userId = currentUserId,
                displayName = profile.displayName,
                preferredTrack = preferredTrack,
                car = owned
            )
            _isBusy.value = false
            val roomId = res.getOrNull()
            if (roomId == null) {
                _matchmakingActive.value = false
                _statusMessage.value = "Recherche en ligne impossible. Vérifiez Internet."
                return@launch
            }
            _activeRoomId.value = roomId
            for (sec in 15 downTo 0) {
                _matchmakingCountdownSec.value = sec
                val room = (activeRoomState.value as? UiState.Success)?.data
                if (room != null && room.status == "racing") {
                    _matchmakingActive.value = false
                    return@launch
                }
                if (room != null && room.memberUids.size >= 10) {
                    if (room.hostUid == currentUserId) {
                        repository.startOnlineRoom(currentUserId, room.id)
                    }
                    _matchmakingActive.value = false
                    return@launch
                }
                kotlinx.coroutines.delay(1000L)
            }
            val finalRoom = (activeRoomState.value as? UiState.Success)?.data
            _matchmakingActive.value = false
            if (finalRoom != null && finalRoom.status == "waiting") {
                if (finalRoom.hostUid == currentUserId) {
                    repository.startOnlineRoom(currentUserId, finalRoom.id)
                } else {
                    launchOnlineRace(finalRoom)
                }
            }
        }
    }

    fun cancelMatchmaking() {
        val room = (activeRoomState.value as? UiState.Success)?.data
        leaveRoom(room)
    }

    // --- FRIENDS & FRIENDLY RACES ---

    fun generateMyFriendCode() {
        val profile = currentProfile()
        val (spec, _) = currentSelectedCarPair()
        viewModelScope.launch {
            _isBusy.value = true
            repository.generateFriendCode(
                userId = currentUserId,
                displayName = profile.displayName,
                gamePlayerId = profile.gamePlayerId,
                carName = spec.name
            ).onSuccess { code ->
                audioEngine.playPurchaseChime()
                _statusMessage.value = "Code ami prêt : $code"
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Impossible de générer le code."
            }
            _isBusy.value = false
        }
    }

    fun redeemFriendCode(rawCode: String) {
        if (rawCode.isBlank()) {
            _statusMessage.value = "Collez d'abord le code ami reçu."
            return
        }
        val profile = currentProfile()
        val (spec, _) = currentSelectedCarPair()
        viewModelScope.launch {
            _isBusy.value = true
            repository.redeemFriendCode(
                userId = currentUserId,
                displayName = profile.displayName,
                carName = spec.name,
                rawCode = rawCode
            ).onSuccess { friend ->
                audioEngine.playPurchaseChime()
                _statusMessage.value = "${friend.friendName} est maintenant votre ami !"
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Code ami invalide ou introuvable."
            }
            _isBusy.value = false
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            repository.removeFriend(currentUserId, friendUid)
                .onSuccess { _statusMessage.value = "Ami retiré de la liste." }
                .onFailure { _statusMessage.value = "Impossible de retirer cet ami." }
        }
    }

    fun createFriendlyRoom(trackId: TrackId, laps: Int, opponentCount: Int) {
        val totalPlayers = (opponentCount + 1).coerceIn(2, 10)
        val profile = currentProfile()
        val (_, owned) = currentSelectedCarPair()
        val shortTag = java.util.UUID.randomUUID().toString().replace("-", "").take(4).uppercase()
        viewModelScope.launch {
            _isBusy.value = true
            repository.createOnlineRoom(
                userId = currentUserId,
                hostName = profile.displayName,
                roomName = "Amical • $shortTag",
                trackId = trackId,
                laps = laps,
                maxPlayers = totalPlayers,
                car = owned
            ).onSuccess { roomId ->
                _activeRoomId.value = roomId
                _statusMessage.value = "Course amicale créée ($totalPlayers pilotes) !"
            }.onFailure {
                _statusMessage.value = "Création de la course amicale impossible."
            }
            _isBusy.value = false
        }
    }

    private suspend fun unwrapOrRethrow(
        error: Throwable,
        tag: String,
        onError: suspend (String) -> Unit
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w("AppViewModel", "Error in $tag", root)
        onError(root.message ?: "Erreur réseau Firestore")
    }
}
