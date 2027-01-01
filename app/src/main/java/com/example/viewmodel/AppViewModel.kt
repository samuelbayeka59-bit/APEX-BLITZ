package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdMobManager
import com.example.data.AdSlot
import com.example.data.AppUpdateManager
import com.example.data.CarSpec
import com.example.data.CareerMode
import com.example.data.CareerResult
import com.example.data.ControlMode
import com.example.data.FriendCode
import com.example.data.FriendEntry
import com.example.data.FriendInvite
import com.example.data.GameCatalog
import com.example.data.GameRepository
import com.example.data.GlobalAnnouncement
import com.example.data.LeaderboardEntry
import com.example.data.LocalProfileCache
import com.example.data.MatchmakingSeat
import com.example.data.NetworkMonitor
import com.example.data.NexusAccount
import com.example.data.OnlineRacer
import com.example.data.OnlineRoom
import com.example.data.OwnedCar
import com.example.data.PlayerProfile
import com.example.data.PowerUpType
import com.example.data.RaceConfig
import com.example.data.RaceOutcome
import com.example.data.RacerNameGenerator
import com.example.data.RoomEmote
import com.example.data.TimeOfDayWeather
import com.example.data.TrackId
import com.example.data.UiState
import com.example.game.AudioEngine
import com.example.util.AppLanguage
import com.example.util.AppLocale
import com.example.util.AppStrings
import com.example.util.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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
    val networkMonitor: NetworkMonitor,
    val currentUserId: String,
    private val initialDisplayName: String?,
    val adMobManager: AdMobManager? = null,
    val appUpdateManager: AppUpdateManager? = null
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val audioEngine = AudioEngine()

    private val _showCreditShop = MutableStateFlow(false)
    val showCreditShop: StateFlow<Boolean> = _showCreditShop.asStateFlow()

    private val _showPowerUpBoutique = MutableStateFlow(false)
    val showPowerUpBoutique: StateFlow<Boolean> = _showPowerUpBoutique.asStateFlow()

    fun openCreditShop() {
        audioEngine.playUiClick()
        _showPowerUpBoutique.value = false
        _showCreditShop.value = true
    }

    fun closeCreditShop() {
        audioEngine.playUiClick()
        _showCreditShop.value = false
    }

    fun openPowerUpBoutique() {
        audioEngine.playUiClick()
        _showCreditShop.value = false
        _showPowerUpBoutique.value = true
    }

    fun closePowerUpBoutique() {
        audioEngine.playUiClick()
        _showPowerUpBoutique.value = false
    }

    fun menuTrackFor(screen: AppScreen): AudioEngine.MenuMusicTrack = when (screen) {
        AppScreen.HOME -> AudioEngine.MenuMusicTrack.HOME
        AppScreen.CAREER -> AudioEngine.MenuMusicTrack.CAREER
        AppScreen.GARAGE -> AudioEngine.MenuMusicTrack.GARAGE
        AppScreen.MULTIPLAYER -> AudioEngine.MenuMusicTrack.MULTIPLAYER
        AppScreen.RACE -> AudioEngine.MenuMusicTrack.HOME
    }

    fun claimDoubleRaceRewards(extraCredits: Int, extraFans: Int) {
        viewModelScope.launch {
            repository.awardAdDoubleBonus(currentUserId, extraCredits, extraFans, adUnitType = "double_race_reward")
                .onSuccess {
                    audioEngine.playPurchaseChime()
                    _statusMessage.value = "Validation serveur AdMob en cours (+$extraCredits CR • +$extraFans Fans)."
                }
                .onFailure {
                    _statusMessage.value = "Bonus indisponible pour l'instant."
                }
        }
    }

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _previousScreen = MutableStateFlow(AppScreen.HOME)

    private val _activeRaceConfig = MutableStateFlow<RaceConfig?>(null)
    val activeRaceConfig: StateFlow<RaceConfig?> = _activeRaceConfig.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    private val prefs = try {
        networkMonitor.appContextOrNull?.getSharedPreferences("apex_blitz_prefs", android.content.Context.MODE_PRIVATE)
    } catch (_: Throwable) {
        null
    }

    private val _controlMode = MutableStateFlow(
        run {
            val saved = prefs?.getString("control_mode", null)
            ControlMode.entries.firstOrNull { it.name == saved } ?: ControlMode.TOUCH
        }
    )
    val controlMode: StateFlow<ControlMode> = _controlMode.asStateFlow()

    private val _hasChosenControls = MutableStateFlow(prefs?.getBoolean("has_chosen_controls", false) ?: false)
    val hasChosenControls: StateFlow<Boolean> = _hasChosenControls.asStateFlow()

    private val _hasCompletedTutorial = MutableStateFlow(prefs?.getBoolean("tutorial_completed", false) ?: false)
    val hasCompletedTutorial: StateFlow<Boolean> = _hasCompletedTutorial.asStateFlow()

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

    private val _isSearchingMatch = MutableStateFlow(false)
    val isSearchingMatch: StateFlow<Boolean> = _isSearchingMatch.asStateFlow()

    private val _matchmakingActive = MutableStateFlow(false)
    val matchmakingActive: StateFlow<Boolean> = _matchmakingActive.asStateFlow()

    // Left-side "JOUEURS LISTÉS" panel — no countdown numbers shown to the player!
    private val _matchmakingSeats = MutableStateFlow<List<MatchmakingSeat>>(emptyList())
    val matchmakingSeats: StateFlow<List<MatchmakingSeat>> = _matchmakingSeats.asStateFlow()

    private var matchmakingJob: kotlinx.coroutines.Job? = null

    private val _languageCode = MutableStateFlow(
        networkMonitor.appContextOrNull?.let { AppLocale.getSavedLanguageCode(it) } ?: AppLocale.detectDeviceLanguageCode()
    )
    val languageCode: StateFlow<String> = _languageCode.asStateFlow()

    val currentLanguage: StateFlow<AppLanguage> = _languageCode
        .map { AppLocale.byCode(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLocale.byCode(_languageCode.value))

    private val profileCache = networkMonitor.appContextOrNull?.let { LocalProfileCache(it) }
    private val cachedProfile: PlayerProfile? = profileCache?.loadProfile(currentUserId)
    private val cachedCars: List<OwnedCar>? = profileCache?.loadOwnedCars(currentUserId)
    private val cachedCareerResults: List<CareerResult>? = profileCache?.loadCareerResults(currentUserId)

    // Guard against stale Firestore room snapshots auto-relaunching a race after the player exits
    private val _dismissedRoomIds = mutableSetOf<String>()

    fun isRoomDismissed(roomId: String): Boolean = _dismissedRoomIds.contains(roomId)

    fun syncSystemLanguage() {
        val ctx = networkMonitor.appContextOrNull ?: return
        val synced = AppLocale.syncWithSystemLanguage(ctx)
        if (synced != _languageCode.value) {
            _languageCode.value = synced
        }
    }

    fun setLanguage(code: String) {
        _languageCode.value = code
        networkMonitor.appContextOrNull?.let { AppLocale.saveLanguageCode(it, code) }
        audioEngine.playUiClick()
    }

    // Optimistic local overrides so career unlocks & nickname edits appear INSTANTLY before Firestore snapshot round-trips
    private val _localCareerResults = MutableStateFlow<Map<String, CareerResult>>(
        cachedCareerResults?.associateBy { it.eventId } ?: emptyMap()
    )
    private val _optimisticDisplayName = MutableStateFlow<String?>(null)

    val nexusAccountState: StateFlow<UiState<NexusAccount?>> = repository.observeNexusAccount(currentUserId)
        .map<NexusAccount?, UiState<NexusAccount?>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeNexusAccount") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val profileState: StateFlow<UiState<PlayerProfile?>> = combine(
        repository.observeProfile(currentUserId),
        _optimisticDisplayName
    ) { remote, optName ->
        val base = remote ?: cachedProfile
        val merged = if (base != null && !optName.isNullOrBlank()) base.copy(displayName = optName) else base
        if (merged != null && remote != null) {
            profileCache?.saveProfile(currentUserId, merged)
        }
        UiState.Success(merged) as UiState<PlayerProfile?>
    }
        .catch { error -> unwrapOrRethrow(error, "observeProfile") { emit(UiState.Error(it)) } }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            if (cachedProfile != null) UiState.Success(cachedProfile) else UiState.Loading
        )

    val ownedCarsState: StateFlow<UiState<List<OwnedCar>>> = repository.observeOwnedCars(currentUserId)
        .map<List<OwnedCar>, UiState<List<OwnedCar>>> { remote ->
            if (remote.isNotEmpty()) {
                profileCache?.saveOwnedCars(currentUserId, remote)
                UiState.Success(remote)
            } else if (!cachedCars.isNullOrEmpty()) {
                UiState.Success(cachedCars)
            } else {
                UiState.Success(emptyList())
            }
        }
        .catch { error -> unwrapOrRethrow(error, "observeOwnedCars") { emit(UiState.Error(it)) } }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            if (!cachedCars.isNullOrEmpty()) UiState.Success(cachedCars) else UiState.Loading
        )

    val careerResultsState: StateFlow<UiState<List<CareerResult>>> = combine(
        repository.observeCareerResults(currentUserId),
        _localCareerResults
    ) { remoteList, localMap ->
        val merged = remoteList.associateBy { it.eventId }.toMutableMap()
        for ((evId, localRes) in localMap) {
            val prev = merged[evId]
            if (prev == null || localRes.stars > prev.stars || localRes.bestPosition < prev.bestPosition) {
                merged[evId] = localRes
            }
        }
        val list = merged.values.toList()
        if (list.isNotEmpty()) {
            profileCache?.saveCareerResults(currentUserId, list)
        }
        UiState.Success(list) as UiState<List<CareerResult>>
    }
        .catch { error -> unwrapOrRethrow(error, "observeCareerResults") { emit(UiState.Error(it)) } }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            if (!cachedCareerResults.isNullOrEmpty()) UiState.Success(cachedCareerResults) else UiState.Loading
        )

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

    val incomingInvitesState: StateFlow<UiState<List<FriendInvite>>> = repository.observeIncomingInvites(currentUserId)
        .map<List<FriendInvite>, UiState<List<FriendInvite>>> { UiState.Success(it) }
        .catch { error -> unwrapOrRethrow(error, "observeIncomingInvites") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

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

    // Live in-race stickers / emotes across ALL online modes (world + friendly)
    val activeRoomEmotes: StateFlow<List<RoomEmote>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeRoomEmotes(roomId, currentUserId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Dynamic Firebase billboard/TV/stadium ad slots (zero APK update needed!)
    val adSlots: StateFlow<Map<String, AdSlot>> = repository.observeAdSlots(currentUserId)
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private fun strings(): AppStrings = AppStrings.forCode(_languageCode.value)

    private fun formatFirestoreError(err: Throwable): String {
        val code = (err as? FirebaseFirestoreException)?.code
        return when (code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> "PERMISSION_DENIED"
            FirebaseFirestoreException.Code.UNAVAILABLE -> "UNAVAILABLE"
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> "TIMEOUT"
            FirebaseFirestoreException.Code.FAILED_PRECONDITION -> "PRECONDITION"
            else -> err.message?.take(48)?.ifBlank { null } ?: "NETWORK"
        }
    }

    // Live friend online presence map (friendUid -> isOnline)
    private val _friendPresence = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val friendPresence: StateFlow<Map<String, Boolean>> = _friendPresence.asStateFlow()

    fun verifyFirebaseConnection() {
        viewModelScope.launch {
            if (!networkMonitor.checkCurrentlyOnline()) {
                networkMonitor.markServerReachability(false)
                return@launch
            }
            val reachable = repository.verifyFirebaseOnline(currentUserId)
            networkMonitor.markServerReachability(reachable)
            if (reachable) {
                networkMonitor.appContextOrNull?.let { ctx ->
                    NotificationHelper.flushPendingNotifications(ctx)
                }
            }
        }
    }

    fun sendRoomSticker(roomId: String, memberUids: List<String>, stickerId: Int) {
        val profile = currentProfile()
        viewModelScope.launch {
            repository.sendRoomEmote(
                userId = currentUserId,
                roomId = roomId,
                memberUids = memberUids,
                senderName = profile.displayName,
                stickerId = stickerId
            ).onFailure {
                _statusMessage.value = "Envoi du sticker impossible."
            }
        }
    }

    init {
        viewModelScope.launch {
            repository.ensurePlayerInitialized(currentUserId)
                .onFailure { _statusMessage.value = "Synchronisation profil indisponible." }
            verifyFirebaseConnection()
        }
        // Listen for global broadcast announcements authored in Firebase Console (games/apex_blitz/announcements).
        // Seed the first snapshot silently so opening the app never triggers a burst notification;
        // background EngagementJobService delivers missed announcements when the phone connects to internet.
        viewModelScope.launch {
            var seeded = false
            repository.observeGlobalAnnouncements(currentUserId).collect { list ->
                val latest = list.firstOrNull() ?: return@collect
                val keyToken = "${latest.id}_${latest.version}_${latest.updatedAt?.seconds ?: 0L}"
                if (!seeded) {
                    seeded = true
                    prefs?.edit()?.putString("last_broadcast_key", keyToken)?.apply()
                    return@collect
                }
                val lastSeen = prefs?.getString("last_broadcast_key", null)
                if (keyToken != lastSeen && latest.body.isNotBlank()) {
                    prefs?.edit()?.putString("last_broadcast_key", keyToken)?.apply()
                    networkMonitor.appContextOrNull?.let { ctx ->
                        NotificationHelper.showBroadcastNotification(
                            context = ctx,
                            title = latest.title,
                            body = latest.body,
                            notifId = 8800 + (kotlin.math.abs(latest.id.hashCode()) % 50)
                        )
                    }
                }
            }
        }
        // Periodic online presence heartbeat + friend online status refresh
        viewModelScope.launch {
            while (true) {
                if (networkMonitor.checkCurrentlyOnline()) {
                    repository.updateUserPresence(currentUserId, online = true)
                    val friendList = (friendsState.value as? UiState.Success)?.data ?: emptyList()
                    if (friendList.isNotEmpty()) {
                        val map = repository.fetchFriendsPresence(friendList.map { it.friendUid })
                        _friendPresence.value = map
                    }
                }
                kotlinx.coroutines.delay(20_000L)
            }
        }
        // Flush any offline-queued notifications immediately when internet returns
        viewModelScope.launch {
            var wasOnline = networkMonitor.isOnline.value
            networkMonitor.isOnline.collect { online ->
                if (online && !wasOnline) {
                    networkMonitor.appContextOrNull?.let { ctx ->
                        NotificationHelper.flushPendingNotifications(ctx)
                    }
                }
                wasOnline = online
            }
        }
        audioEngine.startMenuMusic()
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
        networkMonitor.release()
    }

    fun navigateTo(screen: AppScreen) {
        if (!networkMonitor.checkCurrentlyOnline()) {
            _statusMessage.value = "Connexion internet requise."
            return
        }
        if (screen != _currentScreen.value && _currentScreen.value != AppScreen.RACE) {
            _previousScreen.value = _currentScreen.value
        }
        audioEngine.playNavSwoosh()
        if (screen != AppScreen.RACE) {
            audioEngine.stopEngine()
            audioEngine.startMenuMusic(menuTrackFor(screen))
        }
        _currentScreen.value = screen
    }

    private var currentRaceFinished = false

    fun quitRace() {
        val room = (activeRoomState.value as? UiState.Success)?.data
        val roomIdToLeave = _activeRaceConfig.value?.onlineRoomId ?: room?.id ?: _activeRoomId.value
        val wasOnline = _activeRaceConfig.value?.onlineRoomId != null || _activeRoomId.value != null
        val hadFinished = currentRaceFinished
        currentRaceFinished = false
        if (roomIdToLeave != null) {
            _dismissedRoomIds.add(roomIdToLeave)
        }
        matchmakingJob?.cancel()
        matchmakingJob = null
        _matchmakingActive.value = false
        _matchmakingSeats.value = emptyList()
        _activeRaceConfig.value = null
        _activeRoomId.value = null
        audioEngine.stopEngine()
        val targetScreen = if (wasOnline) AppScreen.MULTIPLAYER else _previousScreen.value
        audioEngine.startMenuMusic(menuTrackFor(targetScreen))
        _currentScreen.value = targetScreen
        if (roomIdToLeave != null && wasOnline) {
            viewModelScope.launch {
                if (!hadFinished) {
                    runCatching { repository.publishRacerQuit(currentUserId, roomIdToLeave) }
                }
                if (room != null) {
                    runCatching { repository.leaveOnlineRoom(currentUserId, room) }
                }
            }
        }
    }

    fun navigateBack() {
        audioEngine.playUiClick()
        when (_currentScreen.value) {
            AppScreen.RACE -> quitRace()
            AppScreen.CAREER, AppScreen.GARAGE, AppScreen.MULTIPLAYER -> {
                audioEngine.startMenuMusic(AudioEngine.MenuMusicTrack.HOME)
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

    fun setControlMode(mode: ControlMode) {
        audioEngine.playUiClick()
        _controlMode.value = mode
        _hasChosenControls.value = true
        prefs?.edit()
            ?.putString("control_mode", mode.name)
            ?.putBoolean("has_chosen_controls", true)
            ?.apply()
    }

    fun toggleControlMode() {
        val next = when (_controlMode.value) {
            ControlMode.TOUCH -> ControlMode.JOYSTICK
            ControlMode.JOYSTICK -> ControlMode.TILT
            ControlMode.TILT -> ControlMode.TOUCH
        }
        setControlMode(next)
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun currentProfile(): PlayerProfile =
        (profileState.value as? UiState.Success)?.data
            ?: PlayerProfile(
                userId = currentUserId,
                displayName = initialDisplayName?.takeIf { it.isNotBlank() } ?: "Pilote"
            )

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

    private var nextRaceSessionId = 1L

    fun isCareerEventUnlocked(eventId: String, resultsMap: Map<String, CareerResult>): Boolean {
        val target = GameCatalog.careerEvents.firstOrNull { it.id == eventId } ?: return false
        val modeEvents = GameCatalog.careerEvents.filter { it.mode == target.mode }
        val idx = modeEvents.indexOfFirst { it.id == eventId }
        if (idx <= 0) return idx == 0
        val prevEvent = modeEvents[idx - 1]
        val prevRes = resultsMap[prevEvent.id] ?: return false
        return prevRes.stars >= 1L
    }

    fun launchQuickRace(trackId: TrackId = TrackId.NEON_BAY, weather: TimeOfDayWeather = TimeOfDayWeather.AUTO) {
        if (!trackId.quickRaceFree) {
            _statusMessage.value = "Ce lieu se débloque en mode Carrière."
            return
        }
        if (!networkMonitor.checkCurrentlyOnline()) {
            _statusMessage.value = "Connexion internet requise pour la course rapide."
            return
        }
        val (spec, owned) = currentSelectedCarPair()
        val profile = currentProfile()
        currentRaceFinished = false
        _previousScreen.value = _currentScreen.value
        _activeRaceConfig.value = RaceConfig(
            trackId = trackId,
            laps = 2,
            carSpec = spec,
            ownedCar = owned,
            playerName = profile.displayName,
            weatherOverride = weather,
            requiresInternet = true,
            unlockedPowerUps = profile.unlockedPowerUpTypes().toSet(),
            powerUpLevels = PowerUpType.entries.associateWith { profile.powerUpLevel(it) },
            raceSessionId = nextRaceSessionId++
        )
        _currentScreen.value = AppScreen.RACE
    }

    /** Launches the 10-second interactive onboarding tutorial race on Coral Beach against bots. */
    fun startTutorialRace() {
        val (spec, owned) = currentSelectedCarPair()
        val profile = currentProfile()
        currentRaceFinished = false
        _previousScreen.value = AppScreen.HOME
        _activeRaceConfig.value = RaceConfig(
            trackId = TrackId.CORAL_BEACH,
            laps = 1,
            carSpec = spec,
            ownedCar = owned,
            playerName = profile.displayName,
            totalRacersCount = 6,
            weatherOverride = TimeOfDayWeather.DAY,
            requiresInternet = false,
            unlockedPowerUps = PowerUpType.basePowers.toSet(),
            powerUpLevels = PowerUpType.entries.associateWith { profile.powerUpLevel(it) },
            raceSessionId = nextRaceSessionId++,
            isTutorial = true
        )
        _currentScreen.value = AppScreen.RACE
    }

    fun completeTutorialRace() {
        prefs?.edit()?.putBoolean("tutorial_completed", true)?.apply()
        _hasCompletedTutorial.value = true
        _previousScreen.value = AppScreen.HOME
        quitRace()
    }

    fun launchCareerEvent(eventId: String) {
        if (!networkMonitor.checkCurrentlyOnline()) {
            _statusMessage.value = "Connexion internet requise pour le mode Carrière."
            return
        }
        val resultsMap = ((careerResultsState.value as? UiState.Success)?.data ?: emptyList())
            .associateBy { it.eventId }
        if (!isCareerEventUnlocked(eventId, resultsMap)) {
            _statusMessage.value = "Terminez l'épreuve précédente pour débloquer celle-ci."
            return
        }
        val event = GameCatalog.careerEvents.firstOrNull { it.id == eventId } ?: return
        val (spec, owned) = currentSelectedCarPair()
        val profile = currentProfile()
        currentRaceFinished = false
        _previousScreen.value = AppScreen.CAREER
        _activeRaceConfig.value = RaceConfig(
            trackId = event.trackId,
            laps = event.laps,
            carSpec = spec,
            ownedCar = owned,
            eventDef = event,
            playerName = profile.displayName,
            totalRacersCount = event.totalRacers,
            weatherOverride = TimeOfDayWeather.AUTO,
            requiresInternet = true,
            unlockedPowerUps = profile.unlockedPowerUpTypes().toSet(),
            powerUpLevels = PowerUpType.entries.associateWith { profile.powerUpLevel(it) },
            raceSessionId = nextRaceSessionId++,
            isElimination = event.isElimination
        )
        _currentScreen.value = AppScreen.RACE
    }

    fun launchOnlineRace(room: OnlineRoom, preAssignedRivals: List<MatchmakingSeat> = emptyList()) {
        // Never restart or swap track over an already active race session, and never re-enter a dismissed room!
        if (_currentScreen.value == AppScreen.RACE && _activeRaceConfig.value != null) {
            return
        }
        if (_dismissedRoomIds.contains(room.id) || room.status == "finished") {
            if (_activeRoomId.value == room.id) _activeRoomId.value = null
            return
        }
        if (!networkMonitor.checkCurrentlyOnline()) {
            _statusMessage.value = "Connexion internet requise pour jouer en ligne."
            return
        }
        val (spec, owned) = currentSelectedCarPair()
        val profile = currentProfile()
        val isFriendly = room.roomName.startsWith("Amical •")
        currentRaceFinished = false
        _previousScreen.value = AppScreen.MULTIPLAYER
        val weatherChoices = listOf(
            TimeOfDayWeather.DAY,
            TimeOfDayWeather.DAWN,
            TimeOfDayWeather.DUSK,
            TimeOfDayWeather.NIGHT,
            TimeOfDayWeather.RAIN,
            TimeOfDayWeather.STORM
        )
        val roomWeather = weatherChoices[kotlin.math.abs(room.id.hashCode()) % weatherChoices.size]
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
            totalRacersCount = if (isFriendly) room.memberUids.size.coerceAtLeast(1) else 10,
            weatherOverride = roomWeather,
            preAssignedRivals = if (isFriendly) emptyList() else preAssignedRivals,
            requiresInternet = true,
            unlockedPowerUps = profile.unlockedPowerUpTypes().toSet(),
            powerUpLevels = PowerUpType.entries.associateWith { profile.powerUpLevel(it) },
            raceSessionId = nextRaceSessionId++
        )
        _currentScreen.value = AppScreen.RACE
    }

    fun submitRaceOutcome(outcome: RaceOutcome) {
        currentRaceFinished = true
        val profile = currentProfile()
        val evDef = outcome.config.eventDef
        if (evDef != null && !outcome.forfeitedOffline) {
            val starsEarned = evDef.evaluateStars(outcome).coerceIn(0L, 3L)
            val prev = _localCareerResults.value[evDef.id]
            val bestPos = if (prev != null) minOf(prev.bestPosition, outcome.position.toLong()) else outcome.position.toLong()
            val bestStars = if (prev != null) maxOf(prev.stars, starsEarned) else starsEarned
            val bestTime = if (prev != null && prev.bestTimeMs > 0L) minOf(prev.bestTimeMs, outcome.raceTimeMs) else outcome.raceTimeMs
            val updatedMap = _localCareerResults.value + (
                evDef.id to CareerResult(
                    id = evDef.id,
                    userId = currentUserId,
                    eventId = evDef.id,
                    bestPosition = bestPos,
                    bestTimeMs = bestTime,
                    stars = bestStars
                )
            )
            _localCareerResults.value = updatedMap
            profileCache?.saveCareerResults(currentUserId, updatedMap.values.toList())
        }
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
        val s = strings()
        if (profile.credits < spec.unlockCost) {
            _statusMessage.value = "${s.shopNotEnoughCredits} (${spec.unlockCost} CR)"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.buyCar(currentUserId, spec)
                .onSuccess {
                    audioEngine.playPurchaseChime()
                    audioEngine.playCarRev(spec.bodyStyle)
                    _statusMessage.value = "${spec.name} — ${s.msgCarBought}"
                }
                .onFailure { err ->
                    _statusMessage.value = "${s.msgCarBuyError} ${formatFirestoreError(err)}"
                }
            _isBusy.value = false
        }
    }

    fun unlockPowerUp(type: PowerUpType) {
        val s = strings()
        val profile = currentProfile()
        if (profile.isPowerUpUnlocked(type)) return
        if (profile.credits < type.unlockCost) {
            _statusMessage.value = "${s.shopNotEnoughCredits} (${type.unlockCost} CR)"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.unlockPowerUp(currentUserId, type)
                .onSuccess {
                    audioEngine.playPurchaseChime()
                    _statusMessage.value = "${GameCatalog.powerUpName(type, s.langCode)} — ${s.shopPowerUnlocked}"
                }
                .onFailure { err ->
                    _statusMessage.value = "${s.msgCarBuyError} ${formatFirestoreError(err)}"
                }
            _isBusy.value = false
        }
    }

    fun upgradePowerUp(type: PowerUpType) {
        val s = strings()
        val profile = currentProfile()
        if (!profile.isPowerUpUnlocked(type)) return
        val curLevel = profile.powerUpLevel(type)
        if (curLevel >= type.maxLevel) return
        val cost = type.upgradeCostFrom(curLevel)
        if (profile.credits < cost) {
            _statusMessage.value = "${s.shopNotEnoughCredits} ($cost CR)"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.upgradePowerUp(currentUserId, type)
                .onSuccess { (newLvl, _) ->
                    audioEngine.playPurchaseChime()
                    _statusMessage.value = "${GameCatalog.powerUpName(type, s.langCode)} → ${s.levelShort}$newLvl !"
                }
                .onFailure { err ->
                    _statusMessage.value = "${s.msgCarBuyError} ${formatFirestoreError(err)}"
                }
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

    // Upgrades intentionally removed: each car keeps its factory stats so players earn toward better models.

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
            val assigned = if (room.trackId == "PENDING") TrackId.entries.random() else null
            val assignedName = assigned?.let { "Match 10J • ${it.label}".take(40) }
            repository.startOnlineRoom(currentUserId, room.id, assignedTrackId = assigned, roomName = assignedName)
                .onFailure { _statusMessage.value = "Démarrage impossible." }
            _isBusy.value = false
        }
    }

    /**
     * Real Firebase 10-player matchmaking:
     * - No countdown seconds shown in UI.
     * - Waits at least 20 seconds searching for real humans in Firestore.
     * - Populates left-side "JOUEURS LISTÉS" panel immediately with real players.
     * - After 20s, trickles remaining seats up to 10 one by one with unique names from the 10k generator.
     */
    fun startQuickMatchmaking(preferredTrack: TrackId? = null) {
        val s = strings()
        if (!networkMonitor.checkCurrentlyOnline()) {
            _statusMessage.value = s.offlineTitle
            return
        }
        val chosenTrack = preferredTrack ?: TrackId.entries.random()
        val profile = currentProfile()
        val (spec, owned) = currentSelectedCarPair()
        matchmakingJob?.cancel()
        _isSearchingMatch.value = true
        _matchmakingActive.value = true
        _matchmakingSeats.value = listOf(
            MatchmakingSeat(
                id = currentUserId,
                displayName = profile.displayName,
                carModelId = spec.id,
                carName = spec.name,
                paintHex = owned.paintHex,
                isReal = true
            )
        )
        matchmakingJob = viewModelScope.launch {
            _isBusy.value = true
            val res = repository.findOrCreateMatchmakingRoom(
                userId = currentUserId,
                displayName = profile.displayName,
                preferredTrack = chosenTrack,
                car = owned
            )
            _isBusy.value = false
            val roomId = res.getOrNull()
            if (roomId == null) {
                val err = res.exceptionOrNull()
                _isSearchingMatch.value = false
                _matchmakingActive.value = false
                _matchmakingSeats.value = emptyList()
                _statusMessage.value = "${s.msgMatchSearchError} ${err?.let { formatFirestoreError(it) } ?: "NETWORK"}"
                return@launch
            }
            _isSearchingMatch.value = false
            _activeRoomId.value = roomId

            // Phase 1: silent 20-second search for real players
            val searchTicks = 20
            for (tick in 0 until searchTicks) {
                val room = (activeRoomState.value as? UiState.Success)?.data
                val remoteRacers = (activeRoomRacersState.value as? UiState.Success)?.data ?: emptyList()
                val realSeats = ArrayList<MatchmakingSeat>()
                realSeats.add(
                    MatchmakingSeat(
                        id = currentUserId,
                        displayName = profile.displayName,
                        carModelId = spec.id,
                        carName = spec.name,
                        paintHex = owned.paintHex,
                        isReal = true
                    )
                )
                remoteRacers.filter { it.userId != currentUserId }.forEach { rr ->
                    val rSpec = GameCatalog.carById(rr.carModelId)
                    realSeats.add(
                        MatchmakingSeat(
                            id = rr.userId,
                            displayName = rr.displayName,
                            carModelId = rSpec.id,
                            carName = rSpec.name,
                            paintHex = rr.paintHex,
                            isReal = true
                        )
                    )
                }
                _matchmakingSeats.value = realSeats.take(10)

                if (room != null && room.status == "racing") {
                    _matchmakingActive.value = false
                    val rivals = _matchmakingSeats.value.filter { it.id != currentUserId }
                    launchOnlineRace(room, preAssignedRivals = rivals)
                    return@launch
                }
                if (realSeats.size >= 10 && room != null) {
                    val launchRoom = if (room.trackId == "PENDING") {
                        val picked = preferredTrack ?: TrackId.entries.random()
                        val updatedName = "Match 10J • ${picked.label}".take(40)
                        if (room.hostUid == currentUserId) {
                            repository.startOnlineRoom(currentUserId, room.id, assignedTrackId = picked, roomName = updatedName)
                            room.copy(trackId = picked.name, roomName = updatedName, status = "racing")
                        } else {
                            // Brief wait so non-host receives the host's authoritative assigned trackId
                            kotlinx.coroutines.delay(900L)
                            (activeRoomState.value as? UiState.Success)?.data ?: room.copy(trackId = picked.name, roomName = updatedName)
                        }
                    } else {
                        if (room.hostUid == currentUserId) {
                            repository.startOnlineRoom(currentUserId, room.id)
                        }
                        room
                    }
                    _matchmakingActive.value = false
                    launchOnlineRace(launchRoom, preAssignedRivals = realSeats.filter { it.id != currentUserId })
                    return@launch
                }
                kotlinx.coroutines.delay(1000L)
            }

            // Phase 2: trickle remaining open seats up to 10 one by one with unique realistic handles
            val currentList = _matchmakingSeats.value.toMutableList()
            val needed = (10 - currentList.size).coerceAtLeast(0)
            val generatedNames = RacerNameGenerator.generateUniqueOnlineNames(
                count = needed,
                seed = System.currentTimeMillis()
            )
            val carPool = GameCatalog.cars.shuffled()
            for (i in 0 until needed) {
                if (!_matchmakingActive.value) return@launch
                kotlinx.coroutines.delay(850L + (i % 3) * 320L)
                val carPick = carPool[(i * 3 + 2) % carPool.size]
                currentList.add(
                    MatchmakingSeat(
                        id = "ol_${System.nanoTime()}_$i",
                        displayName = generatedNames[i],
                        carModelId = carPick.id,
                        carName = carPick.name,
                        paintHex = carPick.defaultPaint,
                        isReal = false
                    )
                )
                _matchmakingSeats.value = currentList.toList()
            }
            kotlinx.coroutines.delay(650L)

            val finalRoom = (activeRoomState.value as? UiState.Success)?.data
            val rivals = _matchmakingSeats.value.filter { it.id != currentUserId }
            _matchmakingActive.value = false
            if (finalRoom != null) {
                val resolvedRoom = if (finalRoom.trackId == "PENDING") {
                    val picked = preferredTrack ?: TrackId.entries.random()
                    val updatedName = "Match 10J • ${picked.label}".take(40)
                    if (finalRoom.hostUid == currentUserId && finalRoom.status == "waiting") {
                        repository.startOnlineRoom(currentUserId, finalRoom.id, assignedTrackId = picked, roomName = updatedName)
                        finalRoom.copy(trackId = picked.name, roomName = updatedName, status = "racing")
                    } else {
                        kotlinx.coroutines.delay(700L)
                        (activeRoomState.value as? UiState.Success)?.data ?: finalRoom.copy(trackId = picked.name, roomName = updatedName)
                    }
                } else {
                    if (finalRoom.hostUid == currentUserId && finalRoom.status == "waiting") {
                        repository.startOnlineRoom(currentUserId, finalRoom.id)
                    }
                    finalRoom
                }
                launchOnlineRace(resolvedRoom, preAssignedRivals = rivals)
            }
        }
    }

    fun cancelMatchmaking() {
        _matchmakingSeats.value = emptyList()
        val room = (activeRoomState.value as? UiState.Success)?.data
        leaveRoom(room)
    }

    // --- FRIENDS & FRIENDLY RACES (ZERO BOTS, LIVE INVITES ONLY) ---

    fun generateMyFriendCode() {
        val s = strings()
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
                _statusMessage.value = "${s.msgCodeGenerated} ($code)"
            }.onFailure { err ->
                _statusMessage.value = "${s.msgCodeError} ${formatFirestoreError(err)}"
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

    fun createFriendlyRoom(trackId: TrackId, laps: Int) {
        if (!networkMonitor.checkCurrentlyOnline()) {
            _statusMessage.value = "Connexion internet requise."
            return
        }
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
                maxPlayers = 10,
                car = owned
            ).onSuccess { roomId ->
                _activeRoomId.value = roomId
                _statusMessage.value = "Salon amical prêt ! Invitez vos amis."
            }.onFailure {
                _statusMessage.value = "Création du salon amical impossible."
            }
            _isBusy.value = false
        }
    }

    fun inviteFriendToFriendlyRace(friend: FriendEntry, trackId: TrackId, laps: Int) {
        if (!networkMonitor.checkCurrentlyOnline()) {
            _statusMessage.value = "Connexion internet requise."
            return
        }
        val profile = currentProfile()
        val (_, owned) = currentSelectedCarPair()
        viewModelScope.launch {
            _isBusy.value = true
            val existingRoom = (activeRoomState.value as? UiState.Success)?.data
                ?.takeIf { it.roomName.startsWith("Amical •") && it.status == "waiting" }
            val targetRoomId = existingRoom?.id ?: run {
                val shortTag = java.util.UUID.randomUUID().toString().replace("-", "").take(4).uppercase()
                val created = repository.createOnlineRoom(
                    userId = currentUserId,
                    hostName = profile.displayName,
                    roomName = "Amical • $shortTag",
                    trackId = trackId,
                    laps = laps,
                    maxPlayers = 10,
                    car = owned
                ).getOrNull()
                if (created != null) _activeRoomId.value = created
                created
            }
            if (targetRoomId == null) {
                _statusMessage.value = "Impossible de créer le salon amical."
                _isBusy.value = false
                return@launch
            }
            val roomName = existingRoom?.roomName ?: "Amical"
            repository.sendFriendInvite(
                fromUid = currentUserId,
                fromName = profile.displayName,
                toUid = friend.friendUid,
                roomId = targetRoomId,
                roomName = roomName,
                trackId = trackId,
                laps = laps
            ).onSuccess {
                audioEngine.playUiClick()
                _statusMessage.value = "Invitation envoyée à ${friend.friendName} !"
            }.onFailure {
                _statusMessage.value = "Envoi de l'invitation impossible."
            }
            _isBusy.value = false
        }
    }

    fun acceptFriendInvite(invite: FriendInvite) {
        val profile = currentProfile()
        val (_, owned) = currentSelectedCarPair()
        viewModelScope.launch {
            _isBusy.value = true
            repository.respondToInvite(currentUserId, invite, true, profile.displayName, owned)
                .onSuccess { joinedRoomId ->
                    if (joinedRoomId != null) {
                        _dismissedRoomIds.remove(joinedRoomId)
                        _activeRoomId.value = joinedRoomId
                        _currentScreen.value = AppScreen.MULTIPLAYER
                        audioEngine.playPurchaseChime()
                        _statusMessage.value = "Invitation acceptée ! Vous êtes dans le salon."
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.message ?: "Impossible de rejoindre le salon."
                }
            _isBusy.value = false
        }
    }

    fun declineFriendInvite(invite: FriendInvite) {
        val profile = currentProfile()
        val (_, owned) = currentSelectedCarPair()
        viewModelScope.launch {
            repository.respondToInvite(currentUserId, invite, false, profile.displayName, owned)
                .onSuccess { _statusMessage.value = "Invitation refusée." }
        }
    }

    fun updatePlayerDisplayName(newName: String) {
        val clean = newName.trim().take(20)
        if (clean.length < 3) {
            _statusMessage.value = "Le pseudo doit contenir au moins 3 caractères."
            return
        }
        val previousName = _optimisticDisplayName.value
        // Optimistic instant UI update so the user feels zero lag!
        _optimisticDisplayName.value = clean
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateDisplayName(currentUserId, clean)
                .onSuccess {
                    audioEngine.playPurchaseChime()
                    _statusMessage.value = "Pseudo mis à jour : $clean (synchronisé sur tous vos jeux)"
                }
                .onFailure { err ->
                    _optimisticDisplayName.value = previousName
                    val rawMsg = err.message.orEmpty()
                    if (rawMsg.contains("déjà pris", ignoreCase = true)) {
                        _statusMessage.value = rawMsg
                    } else {
                        val detail = when (err) {
                            is FirebaseFirestoreException -> when (err.code) {
                                FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Accès refusé par le serveur."
                                FirebaseFirestoreException.Code.UNAVAILABLE -> "Serveur temporairement indisponible."
                                else -> "Erreur serveur (${err.code.name})."
                            }
                            else -> rawMsg.ifBlank { "Vérifiez votre connexion." }
                        }
                        _statusMessage.value = "Impossible de modifier le pseudo : $detail"
                    }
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
