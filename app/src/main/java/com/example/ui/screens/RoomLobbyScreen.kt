package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.ConnectionState
import com.example.game.LobbyPlayerSlot
import com.example.game.RoomLobbyState
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleBright
import com.example.ui.theme.MatchCoralRed
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PitchEmeraldCard
import com.example.ui.theme.PitchEmeraldDeep
import com.example.ui.theme.PitchTurfBright
import com.example.ui.theme.PitchTurfGlow
import com.example.ui.theme.StadiumGold

@Composable
fun RoomLobbyScreen(
    lobbyState: RoomLobbyState,
    connectionState: ConnectionState,
    latencyMs: Int?,
    networkError: String?,
    isReady: Boolean,
    onToggleReady: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayOfflineFallback: () -> Unit,
    onLeave: () -> Unit,
) {
    BackHandler { onLeave() }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val bothJoined = lobbyState.slots[0] != null && lobbyState.slots[1] != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(PitchBlack, PitchEmeraldDeep, PitchBlack))
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onLeave,
                        modifier = Modifier.testTag("lobby_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Leave lobby",
                            tint = Color.White,
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (lobbyState.isQuickMatch) "ONLINE 1 VS 1 LOBBY" else "FRIEND MATCH ROOM",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                ConnectionStatusPill(connectionState = connectionState, latencyMs = latencyMs)
            }

            if (networkError != null) {
                Surface(
                    color = MatchCoralRed.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MatchCoralRed.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = networkError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("lobby_server_settings_btn"),
                            ) {
                                Text("SERVER URL")
                            }
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                                modifier = Modifier.testTag("lobby_retry_btn"),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("RETRY")
                            }
                            OutlinedButton(
                                onClick = onPlayOfflineFallback,
                                modifier = Modifier.testTag("lobby_offline_fallback_btn"),
                            ) {
                                Text("OFFLINE AI")
                            }
                        }
                    }
                }
            }

            // Main 2-Pane Lobby Content
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Left Pane: Room Code & Share
                Surface(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                    color = PitchEmeraldCard.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (lobbyState.isQueueWaiting) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.weight(1f),
                            ) {
                                CircularProgressIndicator(color = ElectricPurpleBright)
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "SEARCHING OPPONENT...",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = lobbyState.statusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "ROOM CODE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricPurpleBright,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = lobbyState.roomCode.ifBlank { "------" },
                                    style = MaterialTheme.typography.displayLarge,
                                    color = Color.White,
                                    modifier = Modifier.testTag("lobby_room_code"),
                                )
                                Text(
                                    text = if (bothJoined) "Both players connected!" else "Share this code with your friend",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (lobbyState.roomCode.isNotBlank()) {
                                            clipboard.setText(AnnotatedString(lobbyState.roomCode))
                                        }
                                    },
                                    enabled = lobbyState.roomCode.isNotBlank(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("copy_room_code_btn"),
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("COPY")
                                }
                                Button(
                                    onClick = {
                                        val shareText = "Join my SAIDBEK BRO SOCCER match! Room code: ${lobbyState.roomCode}"
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Room Code"))
                                    },
                                    enabled = lobbyState.roomCode.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("share_room_code_btn"),
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("SHARE")
                                }
                            }
                        }
                    }
                }

                // Right Pane: Player Slots & Ready Toggle
                Surface(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    color = PitchEmeraldCard.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, PitchTurfGlow.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PlayerLobbySlotRow(
                                label = "HOME TEAM (PURPLE)",
                                slot = lobbyState.slots[0],
                                isMe = lobbyState.myTeam == 0 && lobbyState.roomCode.isNotBlank(),
                                teamAccent = ElectricPurpleBright,
                            )
                            PlayerLobbySlotRow(
                                label = "AWAY TEAM (GOLD)",
                                slot = lobbyState.slots[1],
                                isMe = lobbyState.myTeam == 1 && lobbyState.roomCode.isNotBlank(),
                                teamAccent = StadiumGold,
                            )
                        }

                        Button(
                            onClick = onToggleReady,
                            enabled = connectionState == ConnectionState.CONNECTED && lobbyState.roomCode.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isReady) PitchTurfBright else ElectricPurple,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("lobby_ready_btn"),
                        ) {
                            Text(
                                text = when {
                                    isReady && !bothJoined -> "READY (WAITING FOR OPPONENT...)"
                                    isReady -> "READY — STARTING MATCH!"
                                    else -> "TAP WHEN READY"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isReady) PitchBlack else Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectionStatusPill(
    connectionState: ConnectionState,
    latencyMs: Int?,
) {
    val (label, color, icon) = when (connectionState) {
        ConnectionState.CONNECTED -> Triple(
            if (latencyMs != null) "ONLINE • ${latencyMs}ms" else "ONLINE",
            PitchTurfGlow,
            Icons.Filled.Wifi,
        )
        ConnectionState.CONNECTING -> Triple("CONNECTING...", StadiumGold, Icons.Filled.HourglassTop)
        ConnectionState.RECONNECTING -> Triple("RECONNECTING...", StadiumGold, Icons.Filled.HourglassTop)
        ConnectionState.ERROR -> Triple("CONNECTION ERROR", MatchCoralRed, Icons.Filled.WifiOff)
        ConnectionState.DISCONNECTED -> Triple("OFFLINE", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Filled.WifiOff)
    }

    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        modifier = Modifier.testTag("connection_status_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@Composable
private fun PlayerLobbySlotRow(
    label: String,
    slot: LobbyPlayerSlot?,
    isMe: Boolean,
    teamAccent: Color,
) {
    Surface(
        color = PitchBlack.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (slot != null) teamAccent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                slot == null -> Color.Gray
                                slot.connected -> PitchTurfGlow
                                else -> MatchCoralRed
                            }
                        ),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(text = label, style = MaterialTheme.typography.labelSmall, color = teamAccent)
                    Text(
                        text = if (slot != null) "${slot.nickname}${if (isMe) " (YOU)" else ""}" else "Waiting for player...",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (slot != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (slot != null) {
                Surface(
                    color = if (slot.ready) PitchTurfBright.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (slot.ready) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Ready",
                                tint = PitchTurfGlow,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = if (slot.ready) "READY" else "NOT READY",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (slot.ready) PitchTurfGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
