package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.CameraAngle
import com.example.data.GraphicsQuality
import com.example.data.UserSettings
import com.example.game.ConnectionState
import com.example.game.GameMode
import com.example.game.MatchPhase
import com.example.game.MatchState
import com.example.game.PitchConstants
import com.example.game.PlayerCardCatalog
import com.example.render.StadiumGlView
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleBright
import com.example.ui.theme.MatchCoralRed
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PitchEmeraldCard
import com.example.ui.theme.PitchTurfBright
import com.example.ui.theme.PitchTurfGlow
import com.example.ui.theme.StadiumGold
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun MatchHudScreen(
    mode: GameMode,
    settings: UserSettings,
    matchState: MatchState,
    renderStateProvider: () -> MatchState,
    connectionState: ConnectionState,
    latencyMs: Int?,
    isPaused: Boolean,
    bannerMessage: String?,
    forfeitMessage: String?,
    myOnlineTeam: Int,
    onJoystickMove: (Float, Float) -> Unit,
    onSprintChanged: (Boolean) -> Unit,
    onPass: () -> Unit,
    onLobPass: () -> Unit,
    onShoot: (Float) -> Unit,
    onSwitchPlayer: () -> Unit,
    onTogglePause: () -> Unit,
    onResetTrainingBall: () -> Unit,
    onRematch: () -> Unit,
    onExitToMenu: () -> Unit,
) {
    BackHandler { onTogglePause() }

    val isOnline = mode == GameMode.ONLINE_1V1 || mode == GameMode.FRIEND_MATCH
    val myTeam = if (isOnline && myOnlineTeam == 1) 1 else 0
    val controlledId = if (myTeam == 1) matchState.activeAwayId else matchState.activeHomeId
    val controlledPlayer = matchState.players.firstOrNull { it.id == controlledId }
    val stamina = controlledPlayer?.stamina ?: 1f
    val activeCard = if (controlledPlayer?.cardId?.isNotBlank() == true) {
        PlayerCardCatalog.findById(controlledPlayer.cardId)
    } else {
        PlayerCardCatalog.findById(settings.selectedCaptainId)
    }
    val hasPossession = matchState.ball.ownerId == controlledId ||
        (controlledPlayer != null && hypot(matchState.ball.x - controlledPlayer.x, matchState.ball.z - controlledPlayer.z) < 2.2f)

    var chargingPower by remember { mutableFloatStateOf(0f) }
    var isChargingShot by remember { mutableStateOf(false) }

    LaunchedEffect(isChargingShot) {
        if (isChargingShot) {
            chargingPower = 0.25f
            while (isChargingShot && chargingPower < 1.0f) {
                delay(24)
                chargingPower = (chargingPower + 0.045f).coerceAtMost(1.0f)
            }
        } else {
            chargingPower = 0f
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 3D OpenGL ES 3.0 Stadium & Smooth DLS Athletes
        StadiumGlView(
            stateProvider = renderStateProvider,
            highQualityProvider = { settings.graphicsQuality == GraphicsQuality.HIGH },
            closeCameraProvider = { settings.cameraAngle == CameraAngle.DYNAMIC },
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            // Top Broadcast Scoreboard & Timer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (isOnline) {
                    ConnectionStatusPill(connectionState = connectionState, latencyMs = latencyMs)
                } else {
                    Surface(
                        color = PitchBlack.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, PitchTurfGlow.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = mode.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = PitchTurfGlow,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                BroadcastScoreboard(
                    homeName = matchState.homeName,
                    awayName = matchState.awayName,
                    scoreHome = matchState.scoreHome,
                    scoreAway = matchState.scoreAway,
                    timeRemaining = matchState.timeRemaining,
                    isTraining = mode == GameMode.TRAINING,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (mode == GameMode.TRAINING) {
                        Surface(
                            color = ElectricPurple.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("btn_reset_ball"),
                        ) {
                            IconButton(onClick = onResetTrainingBall) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Reset ball",
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    Surface(
                        color = PitchBlack.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    ) {
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier.testTag("btn_pause_match"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Pause match",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }

            if (bannerMessage != null) {
                Surface(
                    color = StadiumGold.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 54.dp),
                ) {
                    Text(
                        text = bannerMessage,
                        style = MaterialTheme.typography.labelLarge,
                        color = PitchBlack,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            // Bottom-Left: Active Star Player Card + DLS Virtual Joystick
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = PitchBlack.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StadiumGold.copy(alpha = 0.8f)),
                    modifier = Modifier.testTag("active_player_card_hud"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(id = activeCard.portraitRes),
                            contentDescription = activeCard.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${activeCard.rating}",
                            style = MaterialTheme.typography.titleLarge,
                            color = StadiumGold,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${activeCard.shortName} #${activeCard.jerseyNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }

                VirtualJoystick(
                    onMove = onJoystickMove,
                    modifier = Modifier.testTag("virtual_joystick"),
                )
            }

            // Bottom-Center: DLS-Style Live Tactical Mini-Radar
            DlsMiniRadar(
                matchState = matchState,
                controlledId = controlledId,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .testTag("dls_mini_radar"),
            )

            // Bottom-Right: DLS A / B / C + Sprint/Switch Action Cluster + Shot Power Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Shot Power Charge Bar (appears when charging) + Stamina Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isChargingShot) {
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(PitchBlack.copy(alpha = 0.78f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(chargingPower)
                                    .height(8.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(PitchTurfGlow, StadiumGold, ElectricPurple)
                                        )
                                    ),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(PitchBlack.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Stamina",
                            tint = if (stamina > 0.25f) PitchTurfGlow else MatchCoralRed,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(stamina.coerceIn(0f, 1f))
                                    .height(6.dp)
                                    .background(if (stamina > 0.25f) PitchTurfGlow else MatchCoralRed),
                            )
                        }
                    }
                }

                // Top Row: SWITCH + SPRINT + CROSS/LOB (C)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TacticalHoldButton(
                        label = "SWITCH",
                        color = Color(0xFF334155),
                        size = 56.dp,
                        testTag = "btn_switch",
                        onPress = onSwitchPlayer,
                        onRelease = null,
                        onHoldChanged = null,
                    )
                    TacticalHoldButton(
                        label = "SPRINT",
                        color = StadiumGold,
                        contentColor = PitchBlack,
                        size = 56.dp,
                        testTag = "btn_sprint",
                        onPress = null,
                        onRelease = null,
                        onHoldChanged = onSprintChanged,
                    )
                    TacticalHoldButton(
                        label = "LOB",
                        color = Color(0xFF0EA5E9),
                        contentColor = Color.White,
                        size = 60.dp,
                        testTag = "btn_lob",
                        onPress = onLobPass,
                        onRelease = null,
                        onHoldChanged = null,
                    )
                }

                // Bottom Row: PASS (B) + SHOOT/TACKLE (A)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TacticalHoldButton(
                        label = "PASS",
                        color = PitchTurfBright,
                        contentColor = PitchBlack,
                        size = 66.dp,
                        testTag = "btn_pass",
                        onPress = onPass,
                        onRelease = null,
                        onHoldChanged = null,
                    )
                    TacticalHoldButton(
                        label = if (hasPossession) "SHOOT" else "TACKLE",
                        color = if (hasPossession) ElectricPurple else MatchCoralRed,
                        contentColor = Color.White,
                        size = 76.dp,
                        testTag = "btn_shoot",
                        onPress = null,
                        onRelease = {
                            val power = chargingPower.coerceAtLeast(0.45f)
                            isChargingShot = false
                            onShoot(power)
                        },
                        onHoldChanged = { held ->
                            if (held) isChargingShot = true
                        },
                    )
                }
            }

            if (matchState.phase == MatchPhase.COUNTDOWN) {
                val countNum = (matchState.phaseTimer.toInt() + 1).coerceIn(1, 3)
                Surface(
                    color = PitchBlack.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(2.dp, ElectricPurpleBright),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "KICKOFF IN",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricPurpleBright,
                        )
                        Text(
                            text = "$countNum",
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = matchState.phase == MatchPhase.GOAL,
                enter = scaleIn() + fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                val isHomeGoal = matchState.lastScorerTeam == 0
                Surface(
                    color = (if (isHomeGoal) ElectricPurple else StadiumGold).copy(alpha = 0.94f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(2.dp, Color.White),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SportsSoccer,
                            contentDescription = "Goal celebration",
                            tint = if (isHomeGoal) Color.White else PitchBlack,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "GOAL!!!",
                                style = MaterialTheme.typography.displayMedium,
                                color = if (isHomeGoal) Color.White else PitchBlack,
                            )
                            Text(
                                text = if (isHomeGoal) "${matchState.homeName} SCORES!" else "${matchState.awayName} SCORES!",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isHomeGoal) Color.White else PitchBlack,
                            )
                        }
                    }
                }
            }
        }

        if (isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PitchBlack.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = PitchEmeraldCard,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, ElectricPurpleBright),
                    modifier = Modifier.width(340.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "MATCH PAUSED",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Button(
                            onClick = onTogglePause,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_resume_match"),
                        ) {
                            Text("RESUME MATCH")
                        }
                        OutlinedButton(
                            onClick = onExitToMenu,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_exit_to_menu"),
                        ) {
                            Text("EXIT TO MAIN MENU")
                        }
                    }
                }
            }
        }

        if (matchState.phase == MatchPhase.FINISHED || forfeitMessage != null) {
            val headline = if (forfeitMessage != null) {
                "MATCH ENDED"
            } else when {
                matchState.scoreHome > matchState.scoreAway -> "${matchState.homeName} WINS!"
                matchState.scoreAway > matchState.scoreHome -> "${matchState.awayName} WINS!"
                else -> "DRAW MATCH!"
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PitchBlack.copy(alpha = 0.84f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = PitchEmeraldCard,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(2.dp, StadiumGold),
                    modifier = Modifier.width(380.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Match trophy",
                            tint = StadiumGold,
                            modifier = Modifier.size(42.dp),
                        )
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        if (forfeitMessage != null) {
                            Text(
                                text = forfeitMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${matchState.homeName}  ${matchState.scoreHome} - ${matchState.scoreAway}  ${matchState.awayName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = ElectricPurpleBright,
                            modifier = Modifier.testTag("final_score_text"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (!isOnline) {
                                Button(
                                    onClick = onRematch,
                                    colors = ButtonDefaults.buttonColors(containerColor = PitchTurfBright),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("btn_rematch"),
                                ) {
                                    Text("REMATCH", color = PitchBlack, fontWeight = FontWeight.Bold)
                                }
                            }
                            Button(
                                onClick = onExitToMenu,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("btn_result_menu"),
                            ) {
                                Text("MAIN MENU")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DlsMiniRadar(
    matchState: MatchState,
    controlledId: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .width(164.dp)
            .height(96.dp),
        color = PitchBlack.copy(alpha = 0.56f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val w = size.width
            val h = size.height
            val lineCol = Color.White.copy(alpha = 0.35f)
            drawRect(color = Color(0xFF0F3D21).copy(alpha = 0.65f), size = Size(w, h))
            drawRect(color = lineCol, size = Size(w, h), style = Stroke(width = 1.dp.toPx()))
            drawLine(color = lineCol, start = Offset(w * 0.5f, 0f), end = Offset(w * 0.5f, h), strokeWidth = 1.dp.toPx())
            drawCircle(color = lineCol, radius = h * 0.2f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = 1.dp.toPx()))

            fun toRadar(px: Float, pz: Float): Offset {
                val nx = ((px + PitchConstants.HALF_X) / (PitchConstants.HALF_X * 2f)).coerceIn(0f, 1f)
                val nz = ((pz + PitchConstants.HALF_Z) / (PitchConstants.HALF_Z * 2f)).coerceIn(0f, 1f)
                return Offset(nx * w, nz * h)
            }

            for (p in matchState.players) {
                val pos = toRadar(p.x, p.z)
                val dotColor = if (p.team == 0) ElectricPurpleBright else StadiumGold
                if (p.id == controlledId) {
                    drawCircle(color = Color.White, radius = 4.2.dp.toPx(), center = pos)
                }
                drawCircle(color = dotColor, radius = 2.8.dp.toPx(), center = pos)
            }

            val ballPos = toRadar(matchState.ball.x, matchState.ball.z)
            drawCircle(color = Color.White, radius = 3.2.dp.toPx(), center = ballPos)
        }
    }
}

@Composable
private fun BroadcastScoreboard(
    homeName: String,
    awayName: String,
    scoreHome: Int,
    scoreAway: Int,
    timeRemaining: Float,
    isTraining: Boolean,
) {
    val totalSec = timeRemaining.toInt().coerceAtLeast(0)
    val timerText = if (isTraining) {
        "FREE"
    } else {
        "%02d:%02d".format(totalSec / 60, totalSec % 60)
    }

    Surface(
        color = PitchBlack.copy(alpha = 0.86f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.65f)),
        modifier = Modifier.testTag("scoreboard_bar"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = homeName.take(10),
                style = MaterialTheme.typography.labelLarge,
                color = ElectricPurpleBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                color = ElectricPurple.copy(alpha = 0.25f),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = "$scoreHome - $scoreAway",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }
            Text(
                text = awayName.take(10),
                style = MaterialTheme.typography.labelLarge,
                color = StadiumGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = timerText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(134.dp)
            .pointerInput(Unit) {
                val maxRadius = size.width * 0.36f
                val center = Offset(size.width / 2f, size.height / 2f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun updateFromPos(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = hypot(dx, dy)
                        val clamped = if (dist > maxRadius && dist > 0f) {
                            Offset(dx / dist * maxRadius, dy / dist * maxRadius)
                        } else {
                            Offset(dx, dy)
                        }
                        knobOffset = clamped
                        onMove(clamped.x / maxRadius, clamped.y / maxRadius)
                    }

                    updateFromPos(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!pointer.pressed || event.type == PointerEventType.Release) {
                            break
                        }
                        updateFromPos(pointer.position)
                        pointer.consume()
                    }
                    knobOffset = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = size.minDimension * 0.45f
            drawCircle(
                color = PitchBlack.copy(alpha = 0.46f),
                radius = outerRadius,
                center = center,
            )
            drawCircle(
                color = ElectricPurpleBright.copy(alpha = 0.55f),
                radius = outerRadius,
                center = center,
                style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
                color = ElectricPurple.copy(alpha = 0.88f),
                radius = 24.dp.toPx(),
                center = center + knobOffset,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = 24.dp.toPx(),
                center = center + knobOffset,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun TacticalHoldButton(
    label: String,
    color: Color,
    contentColor: Color = Color.White,
    size: Dp,
    testTag: String,
    onPress: (() -> Unit)?,
    onRelease: (() -> Unit)?,
    onHoldChanged: ((Boolean) -> Unit)?,
) {
    var pressed by remember { mutableStateOf(false) }

    Surface(
        color = color.copy(alpha = if (pressed) 0.98f else 0.80f),
        shape = CircleShape,
        border = BorderStroke(2.dp, Color.White.copy(alpha = if (pressed) 0.95f else 0.55f)),
        modifier = Modifier
            .size(size)
            .testTag(testTag)
            .pointerInput(label) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPress?.invoke()
                    onHoldChanged?.invoke(true)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed || event.type == PointerEventType.Release) break
                        change.consume()
                    }
                    pressed = false
                    onHoldChanged?.invoke(false)
                    onRelease?.invoke()
                }
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (label == "SWITCH") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor,
                    )
                }
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                )
            }
        }
    }
}
