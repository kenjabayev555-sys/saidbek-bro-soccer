package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AiDifficulty
import com.example.data.CameraAngle
import com.example.data.GraphicsQuality
import com.example.data.UserSettings
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleBright
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PitchEmeraldCard
import com.example.ui.theme.PitchEmeraldDeep
import com.example.ui.theme.PitchTurfGlow

@Composable
fun SettingsScreen(
    settings: UserSettings,
    serverTestStatus: String?,
    onUpdateNickname: (String) -> Unit,
    onUpdateServerUrl: (String) -> Unit,
    onTestServer: (String) -> Unit,
    onUpdateSound: (Boolean) -> Unit,
    onUpdateVibration: (Boolean) -> Unit,
    onUpdateGraphics: (GraphicsQuality) -> Unit,
    onUpdateDifficulty: (AiDifficulty) -> Unit,
    onUpdateCamera: (CameraAngle) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    var nicknameDraft by remember(settings.nickname) { mutableStateOf(settings.nickname) }
    var serverDraft by remember(settings.serverUrl) { mutableStateOf(settings.serverUrl) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PitchBlack, PitchEmeraldDeep, PitchBlack))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to menu",
                            tint = Color.White,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "GAME SETTINGS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                }

                Text(
                    text = "GUEST MODE • SAVED LOCALLY",
                    style = MaterialTheme.typography.labelSmall,
                    color = PitchTurfGlow,
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Left Column: Guest Profile & Multiplayer Server
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    color = PitchEmeraldCard.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "PROFILE & MULTIPLAYER",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricPurpleBright,
                        )

                        OutlinedTextField(
                            value = nicknameDraft,
                            onValueChange = { nicknameDraft = it.take(16) },
                            label = { Text("Guest Nickname") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_nickname_input"),
                        )

                        Button(
                            onClick = { onUpdateNickname(nicknameDraft) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                            modifier = Modifier.testTag("settings_save_nickname_btn"),
                        ) {
                            Text("SAVE NICKNAME")
                        }

                        Spacer(Modifier.height(4.dp))

                        OutlinedTextField(
                            value = serverDraft,
                            onValueChange = { serverDraft = it },
                            label = { Text("Multiplayer Server URL (ws:// or wss://)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_server_url_input"),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onUpdateServerUrl(serverDraft) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                                modifier = Modifier.testTag("settings_save_server_btn"),
                            ) {
                                Text("SAVE URL")
                            }
                            OutlinedButton(
                                onClick = {
                                    onUpdateServerUrl(serverDraft)
                                    onTestServer(serverDraft)
                                },
                                modifier = Modifier.testTag("settings_test_server_btn"),
                            ) {
                                Text("TEST SERVER")
                            }
                        }

                        if (serverTestStatus != null) {
                            Text(
                                text = serverTestStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = PitchTurfGlow,
                            )
                        }
                    }
                }

                // Right Column: Match, Camera, Graphics, Audio
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    color = PitchEmeraldCard.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, PitchTurfGlow.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "GAMEPLAY & PERFORMANCE (6GB RAM OPTIMIZED)",
                            style = MaterialTheme.typography.labelLarge,
                            color = PitchTurfGlow,
                        )

                        Text("Offline AI Difficulty", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiDifficulty.entries.forEach { diff ->
                                FilterChip(
                                    selected = settings.aiDifficulty == diff,
                                    onClick = { onUpdateDifficulty(diff) },
                                    label = { Text(diff.label) },
                                )
                            }
                        }

                        Text("3D Camera Angle", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CameraAngle.entries.forEach { cam ->
                                FilterChip(
                                    selected = settings.cameraAngle == cam,
                                    onClick = { onUpdateCamera(cam) },
                                    label = { Text(cam.label) },
                                )
                            }
                        }

                        Text("Graphics Profile", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GraphicsQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = settings.graphicsQuality == q,
                                    onClick = { onUpdateGraphics(q) },
                                    label = { Text(q.label) },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Stadium Sound Cues", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = settings.soundEnabled,
                                onCheckedChange = onUpdateSound,
                                modifier = Modifier.testTag("settings_sound_switch"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Kick & Goal Vibration", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = settings.vibrationEnabled,
                                onCheckedChange = onUpdateVibration,
                                modifier = Modifier.testTag("settings_vibration_switch"),
                            )
                        }
                    }
                }
            }
        }
    }
}
