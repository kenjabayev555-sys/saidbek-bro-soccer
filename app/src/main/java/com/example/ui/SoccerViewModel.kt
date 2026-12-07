package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiDifficulty
import com.example.data.CameraAngle
import com.example.data.GraphicsQuality
import com.example.data.SettingsRepository
import com.example.data.UserSettings
import com.example.game.AppScreen
import com.example.game.ConnectionState
import com.example.game.ControlInput
import com.example.game.GameMode
import com.example.game.LocalMatchEngine
import com.example.game.MatchPhase
import com.example.game.MatchState
import com.example.game.RoomLobbyState
import com.example.game.StadiumFeedbackController
import com.example.network.MultiplayerEvent
import com.example.network.SoccerWebSocketClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

class SoccerViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepo = SettingsRepository(application)
    private val feedback = StadiumFeedbackController(application)
    private val wsClient = SoccerWebSocketClient(viewModelScope)

    val settings: StateFlow<UserSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings(),
    )

    private val _currentScreen = MutableStateFlow(AppScreen.SPLASH)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _currentMode = MutableStateFlow(GameMode.OFFLINE_MATCH)
    val currentMode: StateFlow<GameMode> = _currentMode.asStateFlow()

    private val _localMatchState = MutableStateFlow(MatchState())
    val matchState: StateFlow<MatchState> = _localMatchState.asStateFlow()

    val lobbyState: StateFlow<RoomLobbyState> = wsClient.lobbyState
    val connectionState: StateFlow<ConnectionState> = wsClient.connectionState
    val latencyMs: StateFlow<Int?> = wsClient.latencyMs
    val networkError: StateFlow<String?> = wsClient.networkError

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _forfeitMessage = MutableStateFlow<String?>(null)
    val forfeitMessage: StateFlow<String?> = _forfeitMessage.asStateFlow()

    private val _serverTestStatus = MutableStateFlow<String?>(null)
    val serverTestStatus: StateFlow<String?> = _serverTestStatus.asStateFlow()

    // Lock-free input state shared with 60Hz loop & OpenGL renderer
    @Volatile
    private var joystickX = 0f

    @Volatile
    private var joystickY = 0f

    @Volatile
    private var sprintHeld = false

    private val pendingPass = AtomicBoolean(false)
    private val pendingShoot = AtomicBoolean(false)
    private val pendingLob = AtomicBoolean(false)
    private val pendingSwitch = AtomicBoolean(false)

    @Volatile
    private var pendingShotPower = 0.75f

    @Volatile
    private var latestRenderMatchState: MatchState = MatchState()

    private var localEngine: LocalMatchEngine? = null
    private var matchLoopJob: Job? = null
    private var introJob: Job? = null

    init {
        viewModelScope.launch {
            wsClient.events.collect { event ->
                when (event) {
                    is MultiplayerEvent.MatchStarted -> {
                        _forfeitMessage.value = null
                        _bannerMessage.value = null
                        _isPaused.value = false
                        startMatchIntro(fromOnline = true)
                    }

                    is MultiplayerEvent.GoalScored -> {
                        val s = settings.value
                        feedback.playGoal(s.soundEnabled, s.vibrationEnabled)
                    }

                    is MultiplayerEvent.MatchOver -> {
                        feedback.playWhistle(settings.value.soundEnabled)
                    }

                    is MultiplayerEvent.MatchForfeit -> {
                        _forfeitMessage.value = event.reason
                    }

                    is MultiplayerEvent.OpponentBanner -> {
                        if (event.message.isNotBlank()) {
                            _bannerMessage.value = event.message
                            viewModelScope.launch {
                                delay(4000)
                                _bannerMessage.value = null
                            }
                        }
                    }

                    is MultiplayerEvent.ErrorMessage -> {
                        _bannerMessage.value = event.message
                    }
                }
            }
        }

        // Keep OpenGL render snapshot in sync when playing online
        viewModelScope.launch {
            wsClient.matchState.collect { onlineState ->
                if (_currentMode.value == GameMode.ONLINE_1V1 || _currentMode.value == GameMode.FRIEND_MATCH) {
                    latestRenderMatchState = onlineState
                    _localMatchState.value = onlineState
                }
            }
        }
    }

    fun getRenderMatchState(): MatchState = latestRenderMatchState

    fun finishSplash() {
        if (_currentScreen.value == AppScreen.SPLASH) {
            _currentScreen.value = AppScreen.MAIN_MENU
        }
    }

    fun openSettings() {
        _serverTestStatus.value = null
        _currentScreen.value = AppScreen.SETTINGS
    }

    fun openSquadCards() {
        _currentScreen.value = AppScreen.SQUAD_CARDS
    }

    fun selectFormation(formationId: String) {
        viewModelScope.launch { settingsRepo.updateFormation(formationId) }
    }

    fun swapSquadPlayers(
        firstIsReserve: Boolean,
        firstIndex: Int,
        secondIsReserve: Boolean,
        secondIndex: Int,
    ) {
        val current = settings.value
        val starters = current.startingIds.toMutableList()
        val reserves = current.reserveIds.toMutableList()
        if (firstIsReserve && firstIndex !in reserves.indices) return
        if (!firstIsReserve && firstIndex !in starters.indices) return
        if (secondIsReserve && secondIndex !in reserves.indices) return
        if (!secondIsReserve && secondIndex !in starters.indices) return

        val firstId = if (firstIsReserve) reserves[firstIndex] else starters[firstIndex]
        val secondId = if (secondIsReserve) reserves[secondIndex] else starters[secondIndex]

        if (firstIsReserve) reserves[firstIndex] = secondId else starters[firstIndex] = secondId
        if (secondIsReserve) reserves[secondIndex] = firstId else starters[secondIndex] = firstId

        viewModelScope.launch { settingsRepo.updateSquadLineup(starters, reserves) }
    }

    fun navigateToMainMenu() {
        stopMatchLoop()
        introJob?.cancel()
        wsClient.leaveRoomAndDisconnect()
        _isPaused.value = false
        _isReady.value = false
        _forfeitMessage.value = null
        _bannerMessage.value = null
        _currentScreen.value = AppScreen.MAIN_MENU
    }

    fun updateNickname(name: String) {
        viewModelScope.launch { settingsRepo.updateNickname(name) }
    }

    fun updateServerUrl(url: String) {
        viewModelScope.launch { settingsRepo.updateServerUrl(url) }
    }

    fun updateSound(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSound(enabled) }
    }

    fun updateVibration(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateVibration(enabled) }
    }

    fun updateGraphicsQuality(quality: GraphicsQuality) {
        viewModelScope.launch { settingsRepo.updateGraphicsQuality(quality) }
    }

    fun updateAiDifficulty(difficulty: AiDifficulty) {
        viewModelScope.launch { settingsRepo.updateAiDifficulty(difficulty) }
    }

    fun updateCameraAngle(angle: CameraAngle) {
        viewModelScope.launch { settingsRepo.updateCameraAngle(angle) }
    }

    fun testServerConnection(rawUrl: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _serverTestStatus.value = "Testing server..."
            val httpBase = rawUrl.trim()
                .replaceFirst("ws://", "http://")
                .replaceFirst("wss://", "https://")
                .trimEnd('/')
            val result = runCatching {
                val url = URL("$httpBase/health")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4500
                    readTimeout = 4500
                    requestMethod = "GET"
                }
                val code = conn.responseCode
                val body = conn.inputStream.bufferedReader().readText()
                conn.disconnect()
                if (code in 200..299) {
                    val json = JSONObject(body)
                    "Online! Active rooms: ${json.optInt("activeRooms", 0)}"
                } else {
                    "Server returned HTTP $code"
                }
            }.getOrElse { err ->
                "Unreachable: ${err.message ?: "Connection failed"}"
            }
            _serverTestStatus.value = result
        }
    }

    // --- Online Modes ---

    fun startQuickMatch() {
        _currentMode.value = GameMode.ONLINE_1V1
        _isReady.value = false
        _forfeitMessage.value = null
        wsClient.clearError()
        _currentScreen.value = AppScreen.ONLINE_LOBBY
        wsClient.startQuickMatch(settings.value.serverUrl, settings.value.nickname)
    }

    fun createFriendRoom() {
        _currentMode.value = GameMode.FRIEND_MATCH
        _isReady.value = false
        _forfeitMessage.value = null
        wsClient.clearError()
        _currentScreen.value = AppScreen.ONLINE_LOBBY
        wsClient.createRoom(settings.value.serverUrl, settings.value.nickname)
    }

    fun joinFriendRoom(code: String) {
        val clean = code.trim().uppercase()
        if (clean.length != 6) {
            _bannerMessage.value = "Enter a valid 6-character room code."
            return
        }
        _currentMode.value = GameMode.FRIEND_MATCH
        _isReady.value = false
        _forfeitMessage.value = null
        wsClient.clearError()
        _currentScreen.value = AppScreen.ONLINE_LOBBY
        wsClient.joinRoom(settings.value.serverUrl, clean, settings.value.nickname)
    }

    fun toggleReady() {
        val next = !_isReady.value
        _isReady.value = next
        wsClient.setReady(next)
    }

    fun retryOnlineConnection() {
        val lobby = lobbyState.value
        when {
            _currentMode.value == GameMode.ONLINE_1V1 -> startQuickMatch()
            lobby.roomCode.isNotBlank() -> joinFriendRoom(lobby.roomCode)
            else -> createFriendRoom()
        }
    }

    // --- Offline & Training Modes ---

    fun startOfflineMatch() {
        wsClient.leaveRoomAndDisconnect()
        _currentMode.value = GameMode.OFFLINE_MATCH
        _isPaused.value = false
        _forfeitMessage.value = null
        val s = settings.value
        localEngine = LocalMatchEngine(
            isTraining = false,
            difficulty = s.aiDifficulty,
            playerNickname = s.nickname,
            startingIds = s.startingIds,
            formationId = s.formationId,
        )
        localEngine?.getState()?.let {
            latestRenderMatchState = it
            _localMatchState.value = it
        }
        startMatchIntro(fromOnline = false)
    }

    fun startTrainingMode() {
        wsClient.leaveRoomAndDisconnect()
        _currentMode.value = GameMode.TRAINING
        _isPaused.value = false
        _forfeitMessage.value = null
        val s = settings.value
        localEngine = LocalMatchEngine(
            isTraining = true,
            difficulty = AiDifficulty.NORMAL,
            playerNickname = s.nickname,
            startingIds = s.startingIds,
            formationId = s.formationId,
        )
        localEngine?.getState()?.let {
            latestRenderMatchState = it
            _localMatchState.value = it
        }
        _currentScreen.value = AppScreen.MATCH_PLAY
        startLocalSimulationLoop()
    }

    fun resetTrainingBall() {
        localEngine?.resetTrainingBall()
        localEngine?.getState()?.let {
            latestRenderMatchState = it
            _localMatchState.value = it
        }
    }

    private fun startMatchIntro(fromOnline: Boolean) {
        introJob?.cancel()
        _currentScreen.value = AppScreen.MATCH_INTRO
        introJob = viewModelScope.launch {
            delay(1800)
            _currentScreen.value = AppScreen.MATCH_PLAY
            feedback.playWhistle(settings.value.soundEnabled)
            if (fromOnline) {
                startOnlineInputLoop()
            } else {
                startLocalSimulationLoop()
            }
        }
    }

    private fun startLocalSimulationLoop() {
        stopMatchLoop()
        matchLoopJob = viewModelScope.launch(Dispatchers.Default) {
            var lastNs = System.nanoTime()
            while (isActive) {
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000.0).toFloat()
                lastNs = nowNs

                if (!_isPaused.value) {
                    val engine = localEngine ?: break
                    val input = ControlInput(
                        moveX = joystickX,
                        moveY = joystickY,
                        sprint = sprintHeld,
                        passPressed = pendingPass.getAndSet(false),
                        shootPressed = pendingShoot.getAndSet(false),
                        lobPressed = pendingLob.getAndSet(false),
                        shootPower = pendingShotPower,
                        switchPressed = pendingSwitch.getAndSet(false),
                    )
                    val s = settings.value
                    val updated = engine.step(
                        input = input,
                        dtRaw = dt,
                        onGoal = { feedback.playGoal(s.soundEnabled, s.vibrationEnabled) },
                        onKick = { feedback.playKick(s.soundEnabled, s.vibrationEnabled) },
                        onMatchOver = { feedback.playWhistle(s.soundEnabled) },
                    )
                    latestRenderMatchState = updated
                    _localMatchState.value = updated
                }
                delay(16L)
            }
        }
    }

    private fun startOnlineInputLoop() {
        stopMatchLoop()
        matchLoopJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val lobUsed = pendingLob.getAndSet(false)
                val input = ControlInput(
                    moveX = joystickX,
                    moveY = joystickY,
                    sprint = sprintHeld,
                    passPressed = pendingPass.getAndSet(false) || lobUsed,
                    shootPressed = pendingShoot.getAndSet(false),
                    lobPressed = lobUsed,
                    shootPower = pendingShotPower,
                    switchPressed = pendingSwitch.getAndSet(false),
                )
                if (input.passPressed || input.shootPressed) {
                    feedback.playKick(settings.value.soundEnabled, settings.value.vibrationEnabled)
                }
                wsClient.sendPlayerInput(input)
                delay(33L)
            }
        }
    }

    private fun stopMatchLoop() {
        matchLoopJob?.cancel()
        matchLoopJob = null
    }

    // --- Touch Control Hooks ---

    fun setJoystick(x: Float, y: Float) {
        joystickX = x.coerceIn(-1f, 1f)
        joystickY = y.coerceIn(-1f, 1f)
    }

    fun setSprint(held: Boolean) {
        sprintHeld = held
    }

    fun triggerPass() {
        pendingPass.set(true)
    }

    fun triggerLobPass() {
        pendingLob.set(true)
    }

    fun triggerShoot(power: Float = 0.75f) {
        pendingShotPower = power.coerceIn(0.25f, 1f)
        pendingShoot.set(true)
    }

    fun triggerSwitch() {
        pendingSwitch.set(true)
    }

    fun togglePause() {
        if (_currentMode.value == GameMode.OFFLINE_MATCH || _currentMode.value == GameMode.TRAINING) {
            _isPaused.value = !_isPaused.value
        } else {
            // Online matches stay live on server; open pause/leave overlay without stopping server clock
            _isPaused.value = !_isPaused.value
        }
    }

    fun rematchOffline() {
        if (_currentMode.value == GameMode.TRAINING) {
            startTrainingMode()
        } else {
            startOfflineMatch()
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopMatchLoop()
        wsClient.leaveRoomAndDisconnect()
        feedback.release()
    }
}
