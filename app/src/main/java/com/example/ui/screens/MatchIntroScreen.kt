package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameMode
import com.example.game.MatchState
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleBright
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PitchEmeraldCard
import com.example.ui.theme.PitchEmeraldDeep
import com.example.ui.theme.PitchTurfGlow
import com.example.ui.theme.StadiumGold

@Composable
fun MatchIntroScreen(
    mode: GameMode,
    matchState: MatchState,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_stadium_hero_1796658417668),
            contentDescription = "Stadium match intro",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            PitchBlack.copy(alpha = 0.82f),
                            PitchEmeraldDeep.copy(alpha = 0.72f),
                            PitchBlack.copy(alpha = 0.92f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 32.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                color = ElectricPurple.copy(alpha = 0.25f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ElectricPurpleBright),
            ) {
                Text(
                    text = mode.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(0.82f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TeamCrestCard(
                    teamLabel = "HOME • PURPLE",
                    playerName = matchState.homeName,
                    accent = ElectricPurpleBright,
                    modifier = Modifier.weight(1f),
                )

                Text(
                    text = "VS",
                    style = MaterialTheme.typography.displayLarge,
                    color = StadiumGold,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )

                TeamCrestCard(
                    teamLabel = "AWAY • GOLD",
                    playerName = matchState.awayName,
                    accent = StadiumGold,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "ENTERING STADIUM • PREPARE FOR KICKOFF...",
                style = MaterialTheme.typography.labelLarge,
                color = PitchTurfGlow,
            )
        }
    }
}

@Composable
private fun TeamCrestCard(
    teamLabel: String,
    playerName: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = PitchEmeraldCard.copy(alpha = 0.88f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = teamLabel,
                    tint = accent,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = teamLabel, style = MaterialTheme.typography.labelSmall, color = accent)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = playerName,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}
