package com.example.network

import com.example.game.BallState
import com.example.game.ConnectionState
import com.example.game.ControlInput
import com.example.game.LobbyPlayerSlot
import com.example.game.MatchPhase
import com.example.game.MatchState
import com.example.game.PlayerEntity
import com.example.game.RoomLobbyState
import com.example.game.defaultPlayers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface MultiplayerEvent {
    data class MatchStarted(val roomCode: String, val homeName: String, val awayName: String) : MultiplayerEvent
    data class GoalScored(val team: Int, val scoreHome: Int, val scoreAway: Int) : MultiplayerEvent
    data class MatchOver(val scoreHome: Int, val scoreAway: Int) : MultiplayerEvent
    data class MatchForfeit(val winnerTeam: Int, val reason: String) : MultiplayerEvent
    data class OpponentBanner(val message: String, val connected: Boolean) : MultiplayerEvent
    data class ErrorMessage(val code: String, val message: String) : MultiplayerEvent
}

class SoccerWebSocketClient(
    private val scope: CoroutineScope,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var pingJob: Job? = null
    private var reconnectJob: Job? = null
    private var lastServerUrl: String = ""
    private var lastPingSentAt: Long = 0L
    private var shouldAutoReconnect = false
    private var pendingCommand: JSONObject? = null

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _latencyMs = MutableStateFlow<Int?>(null)
    val latencyMs: StateFlow<Int?> = _latencyMs.asStateFlow()

    private val _networkError = MutableStateFlow<String?>(null)
    val networkError: StateFlow<String?> = _networkError.asStateFlow()

    private val _lobbyState = MutableStateFlow(RoomLobbyState())
    val lobbyState: StateFlow<RoomLobbyState> = _lobbyState.asStateFlow()

    private val _matchState = MutableStateFlow(MatchState())
    val matchState: StateFlow<MatchState> = _matchState.asStateFlow()

    private val _events = MutableSharedFlow<MultiplayerEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<MultiplayerEvent> = _events.asSharedFlow()

    fun clearError() {
        _networkError.value = null
    }

    fun connectAndSend(serverUrl: String, initialCommand: JSONObject?) {
        val normalized = normalizeWsUrl(serverUrl)
        if (normalized == null) {
            _connectionState.value = ConnectionState.ERROR
            _networkError.value = "Invalid server URL. Use ws:// or wss:// (e.g. ws://10.0.2.2:8080)."
            return
        }

        lastServerUrl = normalized
        pendingCommand = initialCommand
        shouldAutoReconnect = true

        if (_connectionState.value == ConnectionState.CONNECTED && webSocket != null) {
            initialCommand?.let { sendJson(it) }
            pendingCommand = null
            return
        }

        openSocket(normalized)
    }

    private fun openSocket(url: String) {
        reconnectJob?.cancel()
        pingJob?.cancel()
        webSocket?.close(1000, "Reopening")

        _connectionState.value = ConnectionState.CONNECTING
        _networkError.value = null

        val request = try {
            Request.Builder().url(url).build()
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.ERROR
            _networkError.value = "Malformed WebSocket address: ${e.message}"
            return
        }

        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _connectionState.value = ConnectionState.CONNECTED
                    _networkError.value = null

                    val lobby = _lobbyState.value
                    val cmd = pendingCommand
                    pendingCommand = null

                    if (cmd != null) {
                        sendJson(cmd)
                    } else if (lobby.roomCode.isNotBlank() && lobby.playerToken.isNotBlank()) {
                        sendJson(
                            JSONObject().apply {
                                put("type", "reconnect")
                                put("roomCode", lobby.roomCode)
                                put("playerToken", lobby.playerToken)
                            }
                        )
                    }
                    startPingLoop()
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleServerMessage(text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    pingJob?.cancel()
                    if (shouldAutoReconnect && _lobbyState.value.roomCode.isNotBlank()) {
                        scheduleReconnect()
                    } else {
                        _connectionState.value = ConnectionState.DISCONNECTED
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    pingJob?.cancel()
                    val friendly = when {
                        t.message?.contains("ECONNREFUSED", ignoreCase = true) == true ->
                            "Connection refused at $lastServerUrl. Make sure the multiplayer server is running."
                        t.message?.contains("Unable to resolve host", ignoreCase = true) == true ->
                            "Host not reachable. Check your internet connection or server URL."
                        t.message?.contains("timeout", ignoreCase = true) == true ->
                            "Server connection timed out. Free-tier hosts may take ~30s to wake up—tap Retry."
                        else -> "Network error: ${t.message ?: "Unable to reach server"}"
                    }
                    _networkError.value = friendly
                    if (shouldAutoReconnect && _lobbyState.value.roomCode.isNotBlank()) {
                        scheduleReconnect()
                    } else {
                        _connectionState.value = ConnectionState.ERROR
                    }
                }
            }
        )
    }

    private fun scheduleReconnect() {
        if (reconnectJob?.isActive == true) return
        _connectionState.value = ConnectionState.RECONNECTING
        reconnectJob = scope.launch(Dispatchers.IO) {
            delay(2500)
            if (isActive && shouldAutoReconnect && lastServerUrl.isNotBlank()) {
                openSocket(lastServerUrl)
            }
        }
    }

    private fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                lastPingSentAt = System.currentTimeMillis()
                sendJson(JSONObject().put("type", "ping"))
                delay(4000)
            }
        }
    }

    fun createRoom(serverUrl: String, nickname: String) {
        _lobbyState.value = RoomLobbyState(isQuickMatch = false, statusText = "Creating room...")
        connectAndSend(
            serverUrl,
            JSONObject().apply {
                put("type", "create_room")
                put("nickname", nickname)
            }
        )
    }

    fun joinRoom(serverUrl: String, roomCode: String, nickname: String) {
        val code = roomCode.trim().uppercase()
        _lobbyState.value = RoomLobbyState(roomCode = code, isQuickMatch = false, statusText = "Joining $code...")
        connectAndSend(
            serverUrl,
            JSONObject().apply {
                put("type", "join_room")
                put("roomCode", code)
                put("nickname", nickname)
            }
        )
    }

    fun startQuickMatch(serverUrl: String, nickname: String) {
        _lobbyState.value = RoomLobbyState(isQuickMatch = true, isQueueWaiting = true, statusText = "Searching for 1v1 opponent...")
        connectAndSend(
            serverUrl,
            JSONObject().apply {
                put("type", "quick_match")
                put("nickname", nickname)
            }
        )
    }

    fun setReady(ready: Boolean) {
        sendJson(
            JSONObject().apply {
                put("type", "set_ready")
                put("ready", ready)
            }
        )
    }

    fun sendPlayerInput(input: ControlInput) {
        if (_connectionState.value != ConnectionState.CONNECTED) return
        sendJson(
            JSONObject().apply {
                put("type", "player_input")
                put("moveX", input.moveX.toDouble())
                put("moveY", input.moveY.toDouble())
                put("sprint", input.sprint)
                if (input.passPressed) put("pass", true)
                if (input.shootPressed) put("shoot", true)
                if (input.switchPressed) put("switchPlayer", true)
            }
        )
    }

    fun leaveRoomAndDisconnect() {
        shouldAutoReconnect = false
        reconnectJob?.cancel()
        pingJob?.cancel()
        sendJson(JSONObject().put("type", "leave_room"))
        webSocket?.close(1000, "Left room")
        webSocket = null
        _lobbyState.value = RoomLobbyState()
        _connectionState.value = ConnectionState.DISCONNECTED
        _latencyMs.value = null
    }

    private fun sendJson(obj: JSONObject) {
        webSocket?.send(obj.toString())
    }

    private fun handleServerMessage(raw: String) {
        val msg = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (msg.optString("type")) {
            "pong" -> {
                if (lastPingSentAt > 0L) {
                    _latencyMs.value = (System.currentTimeMillis() - lastPingSentAt).toInt().coerceAtLeast(1)
                }
            }

            "queue_waiting" -> {
                _lobbyState.value = _lobbyState.value.copy(
                    isQueueWaiting = true,
                    statusText = msg.optString("message", "Searching for opponent..."),
                )
            }

            "room_joined" -> {
                _lobbyState.value = _lobbyState.value.copy(
                    roomCode = msg.optString("roomCode"),
                    myTeam = msg.optInt("team", 0),
                    playerToken = msg.optString("playerToken"),
                    isQueueWaiting = false,
                    statusText = "Connected to room ${msg.optString("roomCode")}",
                )
            }

            "room_lobby" -> {
                val arr = msg.optJSONArray("players")
                val slots = mutableListOf<LobbyPlayerSlot?>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i)
                        if (obj == null) {
                            slots.add(null)
                        } else {
                            slots.add(
                                LobbyPlayerSlot(
                                    team = obj.optInt("team", i),
                                    nickname = obj.optString("nickname", "Player"),
                                    ready = obj.optBoolean("ready", false),
                                    connected = obj.optBoolean("connected", true),
                                )
                            )
                        }
                    }
                }
                while (slots.size < 2) slots.add(null)
                _lobbyState.value = _lobbyState.value.copy(
                    roomCode = msg.optString("roomCode", _lobbyState.value.roomCode),
                    slots = slots.take(2),
                    isQueueWaiting = false,
                )
            }

            "match_started" -> {
                _events.tryEmit(
                    MultiplayerEvent.MatchStarted(
                        roomCode = msg.optString("roomCode"),
                        homeName = msg.optString("homeName", "HOME"),
                        awayName = msg.optString("awayName", "AWAY"),
                    )
                )
            }

            "match_state" -> {
                _matchState.value = parseMatchState(msg)
            }

            "goal_scored" -> {
                _events.tryEmit(
                    MultiplayerEvent.GoalScored(
                        team = msg.optInt("team", 0),
                        scoreHome = msg.optInt("scoreHome", 0),
                        scoreAway = msg.optInt("scoreAway", 0),
                    )
                )
            }

            "match_over" -> {
                _events.tryEmit(
                    MultiplayerEvent.MatchOver(
                        scoreHome = msg.optInt("scoreHome", 0),
                        scoreAway = msg.optInt("scoreAway", 0),
                    )
                )
            }

            "match_forfeit" -> {
                _events.tryEmit(
                    MultiplayerEvent.MatchForfeit(
                        winnerTeam = msg.optInt("winnerTeam", 0),
                        reason = msg.optString("reason", "Opponent disconnected."),
                    )
                )
            }

            "opponent_status" -> {
                _events.tryEmit(
                    MultiplayerEvent.OpponentBanner(
                        message = msg.optString("message", ""),
                        connected = msg.optBoolean("connected", true),
                    )
                )
            }

            "error" -> {
                val errMsg = msg.optString("message", "Server rejected action.")
                _networkError.value = errMsg
                _events.tryEmit(
                    MultiplayerEvent.ErrorMessage(
                        code = msg.optString("code", "ERROR"),
                        message = errMsg,
                    )
                )
            }
        }
    }

    private fun parseMatchState(msg: JSONObject): MatchState {
        val phase = when (msg.optString("phase")) {
            "countdown" -> MatchPhase.COUNTDOWN
            "goal" -> MatchPhase.GOAL
            "finished" -> MatchPhase.FINISHED
            else -> MatchPhase.PLAYING
        }
        val activeArr = msg.optJSONArray("activePlayerIds")
        val activeHome = activeArr?.optInt(0, 0) ?: 0
        val activeAway = activeArr?.optInt(1, 4) ?: 4

        val bObj = msg.optJSONObject("ball")
        val ball = if (bObj != null) {
            BallState(
                x = bObj.optDouble("x", 0.0).toFloat(),
                y = bObj.optDouble("y", 0.45).toFloat(),
                z = bObj.optDouble("z", 0.0).toFloat(),
                vx = bObj.optDouble("vx", 0.0).toFloat(),
                vy = bObj.optDouble("vy", 0.0).toFloat(),
                vz = bObj.optDouble("vz", 0.0).toFloat(),
            )
        } else {
            BallState()
        }

        val defaults = defaultPlayers()
        val pArr = msg.optJSONArray("players")
        val players = if (pArr != null && pArr.length() == defaults.size) {
            (0 until pArr.length()).map { i ->
                val pObj = pArr.getJSONObject(i)
                val base = defaults[i]
                base.copy(
                    x = pObj.optDouble("x", base.x.toDouble()).toFloat(),
                    z = pObj.optDouble("z", base.z.toDouble()).toFloat(),
                    vx = pObj.optDouble("vx", 0.0).toFloat(),
                    vz = pObj.optDouble("vz", 0.0).toFloat(),
                    yaw = pObj.optDouble("yaw", base.yaw.toDouble()).toFloat(),
                    stamina = pObj.optDouble("stamina", 1.0).toFloat(),
                    kickTimer = pObj.optDouble("kickTimer", 0.0).toFloat(),
                )
            }
        } else {
            defaults
        }

        return MatchState(
            phase = phase,
            phaseTimer = msg.optDouble("phaseTimer", 0.0).toFloat(),
            timeRemaining = msg.optDouble("timeRemaining", 120.0).toFloat(),
            scoreHome = msg.optInt("scoreHome", 0),
            scoreAway = msg.optInt("scoreAway", 0),
            lastScorerTeam = msg.optInt("lastScorerTeam", -1),
            activeHomeId = activeHome,
            activeAwayId = activeAway,
            homeName = msg.optString("homeName", "HOME"),
            awayName = msg.optString("awayName", "AWAY"),
            ball = ball,
            players = players,
        )
    }

    private fun normalizeWsUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.startsWith("ws://") || trimmed.startsWith("wss://")) return trimmed
        if (trimmed.startsWith("http://")) return "ws://" + trimmed.removePrefix("http://")
        if (trimmed.startsWith("https://")) return "wss://" + trimmed.removePrefix("https://")
        return null
    }
}
