package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.AppScreen
import com.example.ui.SoccerViewModel
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MatchHudScreen
import com.example.ui.screens.MatchIntroScreen
import com.example.ui.screens.RoomLobbyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.SaidbekSoccerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Immersive landscape sports game presentation
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        setContent {
            SaidbekSoccerTheme {
                val vm: SoccerViewModel = viewModel()
                val screen by vm.currentScreen.collectAsStateWithLifecycle()
                val mode by vm.currentMode.collectAsStateWithLifecycle()
                val settings by vm.settings.collectAsStateWithLifecycle()
                val matchState by vm.matchState.collectAsStateWithLifecycle()
                val lobbyState by vm.lobbyState.collectAsStateWithLifecycle()
                val connectionState by vm.connectionState.collectAsStateWithLifecycle()
                val latencyMs by vm.latencyMs.collectAsStateWithLifecycle()
                val networkError by vm.networkError.collectAsStateWithLifecycle()
                val isPaused by vm.isPaused.collectAsStateWithLifecycle()
                val isReady by vm.isReady.collectAsStateWithLifecycle()
                val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()
                val forfeitMessage by vm.forfeitMessage.collectAsStateWithLifecycle()
                val serverTestStatus by vm.serverTestStatus.collectAsStateWithLifecycle()

                when (screen) {
                    AppScreen.SPLASH -> SplashScreen(
                        onFinished = { vm.finishSplash() },
                    )

                    AppScreen.MAIN_MENU -> MainMenuScreen(
                        settings = settings,
                        onPlayOnline = { vm.startQuickMatch() },
                        onCreateRoom = { vm.createFriendRoom() },
                        onJoinRoom = { code -> vm.joinFriendRoom(code) },
                        onOfflineMatch = { vm.startOfflineMatch() },
                        onTraining = { vm.startTrainingMode() },
                        onSquadCards = { vm.openSquadCards() },
                        onSettings = { vm.openSettings() },
                        onSaveNickname = { name -> vm.updateNickname(name) },
                    )

                    AppScreen.SQUAD_CARDS -> com.example.ui.screens.SquadScreen(
                        formationId = settings.formationId,
                        startingIds = settings.startingIds,
                        reserveIds = settings.reserveIds,
                        onSelectFormation = { id -> vm.selectFormation(id) },
                        onSwapPlayers = { r1, i1, r2, i2 -> vm.swapSquadPlayers(r1, i1, r2, i2) },
                        onBack = { vm.navigateToMainMenu() },
                    )

                    AppScreen.ONLINE_LOBBY -> RoomLobbyScreen(
                        lobbyState = lobbyState,
                        connectionState = connectionState,
                        latencyMs = latencyMs,
                        networkError = networkError,
                        isReady = isReady,
                        onToggleReady = { vm.toggleReady() },
                        onRetry = { vm.retryOnlineConnection() },
                        onOpenSettings = { vm.openSettings() },
                        onPlayOfflineFallback = { vm.startOfflineMatch() },
                        onLeave = { vm.navigateToMainMenu() },
                    )

                    AppScreen.MATCH_INTRO -> MatchIntroScreen(
                        mode = mode,
                        matchState = matchState,
                    )

                    AppScreen.MATCH_PLAY -> MatchHudScreen(
                        mode = mode,
                        settings = settings,
                        matchState = matchState,
                        renderStateProvider = { vm.getRenderMatchState() },
                        connectionState = connectionState,
                        latencyMs = latencyMs,
                        isPaused = isPaused,
                        bannerMessage = bannerMessage,
                        forfeitMessage = forfeitMessage,
                        myOnlineTeam = lobbyState.myTeam,
                        onJoystickMove = { x, y -> vm.setJoystick(x, y) },
                        onSprintChanged = { held -> vm.setSprint(held) },
                        onPass = { vm.triggerPass() },
                        onLobPass = { vm.triggerLobPass() },
                        onShoot = { power -> vm.triggerShoot(power) },
                        onSwitchPlayer = { vm.triggerSwitch() },
                        onTogglePause = { vm.togglePause() },
                        onResetTrainingBall = { vm.resetTrainingBall() },
                        onRematch = { vm.rematchOffline() },
                        onExitToMenu = { vm.navigateToMainMenu() },
                    )

                    AppScreen.SETTINGS -> SettingsScreen(
                        settings = settings,
                        serverTestStatus = serverTestStatus,
                        onUpdateNickname = { vm.updateNickname(it) },
                        onUpdateServerUrl = { vm.updateServerUrl(it) },
                        onTestServer = { vm.testServerConnection(it) },
                        onUpdateSound = { vm.updateSound(it) },
                        onUpdateVibration = { vm.updateVibration(it) },
                        onUpdateGraphics = { vm.updateGraphicsQuality(it) },
                        onUpdateDifficulty = { vm.updateAiDifficulty(it) },
                        onUpdateCamera = { vm.updateCameraAngle(it) },
                        onBack = { vm.navigateToMainMenu() },
                    )
                }
            }
        }
    }
}
