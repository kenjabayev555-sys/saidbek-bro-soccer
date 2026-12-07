package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UserSettings
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleBright
import com.example.ui.theme.ElectricPurpleContainer
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PitchEmeraldCard
import com.example.ui.theme.PitchEmeraldDeep
import com.example.ui.theme.PitchTurfBright
import com.example.ui.theme.PitchTurfGlow
import com.example.ui.theme.StadiumGold

@Composable
fun MainMenuScreen(
    settings: UserSettings,
    onPlayOnline: () -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onOfflineMatch: () -> Unit,
    onTraining: () -> Unit,
    onSquadCards: () -> Unit,
    onSettings: () -> Unit,
    onSaveNickname: (String) -> Unit,
) {
    var showJoinDialog by remember { mutableStateOf(false) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var joinCodeInput by remember { mutableStateOf("") }
    var nicknameInput by remember(settings.nickname) { mutableStateOf(settings.nickname) }
    val captainCard = com.example.game.PlayerCardCatalog.findById(settings.selectedCaptainId)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_stadium_hero_1796658417668),
            contentDescription = "Stadium arena background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            PitchBlack.copy(alpha = 0.92f),
                            PitchEmeraldDeep.copy(alpha = 0.80f),
                            PitchBlack.copy(alpha = 0.88f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left Hero Identity, Guest Profile & Captain Card Column
                Surface(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                    color = PitchEmeraldCard.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(ElectricPurple),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SportsSoccer,
                                        contentDescription = "Club emblem",
                                        tint = Color.White,
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = stringResource(id = R.string.brand_title),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(id = R.string.brand_subtitle),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricPurpleBright,
                                    )
                                }
                            }

                            // Account-free Guest Nickname Card
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        nicknameInput = settings.nickname
                                        showNicknameDialog = true
                                    }
                                    .testTag("edit_nickname_card"),
                                color = PitchBlack.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PitchTurfGlow.copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "GUEST PLAYER (NO SIGN-IN)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PitchTurfGlow,
                                        )
                                        Text(
                                            text = settings.nickname,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Change nickname",
                                        tint = ElectricPurpleBright,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        Text(
                            text = "SERVER: ${settings.serverUrl}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Right 2x3 Action Grid
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MenuActionTile(
                            title = stringResource(id = R.string.menu_play_online),
                            subtitle = "1v1 Quick Match",
                            icon = Icons.Filled.Public,
                            accentColor = ElectricPurple,
                            isPrimary = true,
                            testTag = "btn_play_online",
                            onClick = onPlayOnline,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        MenuActionTile(
                            title = stringResource(id = R.string.menu_create_room),
                            subtitle = "Host 6-Code Match",
                            icon = Icons.Filled.AddCircle,
                            accentColor = PitchTurfBright,
                            isPrimary = false,
                            testTag = "btn_create_room",
                            onClick = onCreateRoom,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MenuActionTile(
                            title = stringResource(id = R.string.menu_join_room),
                            subtitle = "Enter Friend Code",
                            icon = Icons.Filled.GroupAdd,
                            accentColor = ElectricPurpleBright,
                            isPrimary = false,
                            testTag = "btn_join_room",
                            onClick = { showJoinDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        MenuActionTile(
                            title = stringResource(id = R.string.menu_offline_match),
                            subtitle = "Vs ${settings.aiDifficulty.label} AI",
                            icon = Icons.Filled.SportsEsports,
                            accentColor = StadiumGold,
                            isPrimary = false,
                            testTag = "btn_offline_match",
                            onClick = onOfflineMatch,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MenuActionTile(
                            title = stringResource(id = R.string.menu_training),
                            subtitle = "Practice Shots & Pass",
                            icon = Icons.Filled.FitnessCenter,
                            accentColor = PitchTurfGlow,
                            isPrimary = false,
                            testTag = "btn_training",
                            onClick = onTraining,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                        MenuActionTile(
                            title = stringResource(id = R.string.menu_settings),
                            subtitle = "Audio, Server, Cam",
                            icon = Icons.Filled.Settings,
                            accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            isPrimary = false,
                            testTag = "btn_settings",
                            onClick = onSettings,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }

            // Bottom MY TEAM Bar (Formations 4-1-2-3 + Player Cards + Substitutes)
            val startingCards = settings.startingIds.map { com.example.game.PlayerCardCatalog.findById(it) }
            val teamOvr = if (startingCards.isNotEmpty()) startingCards.sumOf { it.rating } / startingCards.size else 88
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onSquadCards)
                    .testTag("btn_my_team"),
                color = ElectricPurpleContainer.copy(alpha = 0.92f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, StadiumGold.copy(alpha = 0.8f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = StadiumGold,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "$teamOvr OVR",
                                style = MaterialTheme.typography.labelLarge,
                                color = PitchBlack,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "MY TEAM",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Formation ${settings.formationId} • ${captainCard.shortName} (${captainCard.rating}) & 16 Stars",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricPurpleBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        startingCards.take(4).forEach { star ->
                            Image(
                                painter = painterResource(id = star.portraitRes),
                                contentDescription = star.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = PitchTurfBright,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "OPEN LINEUP",
                                style = MaterialTheme.typography.labelSmall,
                                color = PitchBlack,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showJoinDialog) {
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("JOIN FRIEND ROOM", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your friend's 6-character room code:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = joinCodeInput,
                        onValueChange = { joinCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
                        singleLine = true,
                        placeholder = { Text("e.g. K7M2XP") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_room_code_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showJoinDialog = false
                        onJoinRoom(joinCodeInput)
                    },
                    enabled = joinCodeInput.length == 6,
                    modifier = Modifier.testTag("confirm_join_room_btn"),
                ) {
                    Text("JOIN")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showJoinDialog = false }) {
                    Text("CANCEL")
                }
            },
        )
    }

    if (showNicknameDialog) {
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            title = { Text("CHOOSE NICKNAME", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Instant Guest Mode — saved locally on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = nicknameInput,
                        onValueChange = { nicknameInput = it.take(16) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nickname_dialog_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveNickname(nicknameInput)
                        showNicknameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                    modifier = Modifier.testTag("save_nickname_btn"),
                ) {
                    Text("SAVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNicknameDialog = false }) {
                    Text("CANCEL")
                }
            },
        )
    }
}

@Composable
private fun MenuActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    isPrimary: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (isPrimary) ElectricPurpleContainer else PitchEmeraldCard.copy(alpha = 0.88f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isPrimary) 1.5.dp else 1.dp,
            color = accentColor.copy(alpha = if (isPrimary) 0.9f else 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
