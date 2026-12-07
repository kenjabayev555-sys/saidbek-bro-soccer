package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.FootballerCard
import com.example.game.PlayerCardCatalog
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElectricPurpleBright
import com.example.ui.theme.ElectricPurpleContainer
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PitchEmeraldCard
import com.example.ui.theme.PitchEmeraldDeep
import com.example.ui.theme.PitchTurfBright
import com.example.ui.theme.PitchTurfGlow
import com.example.ui.theme.StadiumGold

private data class SelectedSlot(val isReserve: Boolean, val index: Int)

@Composable
fun SquadScreen(
    formationId: String,
    startingIds: List<String>,
    reserveIds: List<String>,
    onSelectFormation: (String) -> Unit,
    onSwapPlayers: (Boolean, Int, Boolean, Int) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val formation = PlayerCardCatalog.findFormation(formationId)
    val startingCards = startingIds.map { PlayerCardCatalog.findById(it) }
    val reserveCards = reserveIds.map { PlayerCardCatalog.findById(it) }
    val teamOvr = if (startingCards.isNotEmpty()) startingCards.sumOf { it.rating } / startingCards.size else 88

    var selectedSlot by remember { mutableStateOf<SelectedSlot?>(null) }
    val inspectedCard = selectedSlot?.let { sel ->
        if (sel.isReserve) reserveCards.getOrNull(sel.index) else startingCards.getOrNull(sel.index)
    }

    fun handleCardTap(isReserve: Boolean, index: Int) {
        val current = selectedSlot
        if (current == null) {
            selectedSlot = SelectedSlot(isReserve, index)
        } else if (current.isReserve == isReserve && current.index == index) {
            selectedSlot = null
        } else {
            onSwapPlayers(current.isReserve, current.index, isReserve, index)
            selectedSlot = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PitchBlack, PitchEmeraldDeep, PitchBlack))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Top Bar: Title + OVR + Formation Chips + Active Player Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("squad_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to menu",
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = "MY TEAM",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        color = StadiumGold,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "$teamOvr OVR",
                            style = MaterialTheme.typography.labelLarge,
                            color = PitchBlack,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                // Formations Switcher (4-1-2-3, 4-3-3, 4-4-2)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "SXEMA:",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricPurpleBright,
                    )
                    PlayerCardCatalog.formations.forEach { preset ->
                        val active = preset.id == formation.id
                        FilterChip(
                            selected = active,
                            onClick = { onSelectFormation(preset.id) },
                            label = {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricPurple,
                                selectedLabelColor = Color.White,
                            ),
                            modifier = Modifier.testTag("formation_${preset.id}"),
                        )
                    }
                }
            }

            // Main Split: Center Tactical Pitch (Starting 11) + Right Side Reserves (Zaxira)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Center / Left: 4-1-2-3 Formation Pitch with 11 Player Cards
                Surface(
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight()
                        .testTag("formation_pitch_board"),
                    color = PitchEmeraldCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, PitchTurfGlow.copy(alpha = 0.45f)),
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val boardW = maxWidth
                        val boardH = maxHeight

                        // Tactical Pitch Lines Canvas
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val stripes = 8
                            val stripeH = h / stripes
                            for (i in 0 until stripes) {
                                drawRect(
                                    color = if (i % 2 == 0) Color(0xFF0E3D22) else Color(0xFF134B2B),
                                    topLeft = Offset(0f, i * stripeH),
                                    size = Size(w, stripeH),
                                )
                            }
                            val lineColor = Color.White.copy(alpha = 0.28f)
                            val stroke = Stroke(width = 2.dp.toPx())
                            drawRect(
                                color = lineColor,
                                topLeft = Offset(14.dp.toPx(), 10.dp.toPx()),
                                size = Size(w - 28.dp.toPx(), h - 20.dp.toPx()),
                                style = stroke,
                            )
                            // Halfway line & center circle
                            drawLine(
                                color = lineColor,
                                start = Offset(14.dp.toPx(), h * 0.5f),
                                end = Offset(w - 14.dp.toPx(), h * 0.5f),
                                strokeWidth = 2.dp.toPx(),
                            )
                            drawCircle(
                                color = lineColor,
                                radius = minOf(w, h) * 0.13f,
                                center = Offset(w * 0.5f, h * 0.5f),
                                style = stroke,
                            )
                            // Top & Bottom Penalty Boxes
                            val boxW = w * 0.42f
                            val boxH = h * 0.14f
                            drawRect(
                                color = lineColor,
                                topLeft = Offset((w - boxW) * 0.5f, 10.dp.toPx()),
                                size = Size(boxW, boxH),
                                style = stroke,
                            )
                            drawRect(
                                color = lineColor,
                                topLeft = Offset((w - boxW) * 0.5f, h - 10.dp.toPx() - boxH),
                                size = Size(boxW, boxH),
                                style = stroke,
                            )
                        }

                        // Render 11 Starting Players on Pitch
                        val cardW = 66.dp
                        val cardH = 62.dp
                        formation.slots.forEach { slot ->
                            val player = startingCards.getOrNull(slot.slotIndex) ?: return@forEach
                            val isSelected = selectedSlot?.isReserve == false && selectedSlot?.index == slot.slotIndex
                            val xPos = (boardW - cardW) * slot.xFraction
                            val yPos = (boardH - cardH) * slot.yFraction

                            PitchPlayerCard(
                                card = player,
                                slotLabel = slot.label,
                                isSelected = isSelected,
                                onClick = { handleCardTap(isReserve = false, index = slot.slotIndex) },
                                modifier = Modifier
                                    .offset(x = xPos, y = yPos)
                                    .width(cardW)
                                    .height(cardH)
                                    .testTag("pitch_slot_${slot.slotIndex}_${player.id}"),
                            )
                        }

                        // Selected hint pill at bottom-left of pitch
                        if (inspectedCard != null) {
                            Surface(
                                color = PitchBlack.copy(alpha = 0.86f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StadiumGold),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapHoriz,
                                        contentDescription = "Swap",
                                        tint = StadiumGold,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${inspectedCard.shortName} (${inspectedCard.rating}) • Tap another to swap",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }

                // Right Side: Substitutes / Zaxira Bench
                Surface(
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight()
                        .testTag("reserves_panel"),
                    color = PitchEmeraldCard.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.55f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "ZAXIRA (BENCH)",
                                style = MaterialTheme.typography.titleLarge,
                                color = ElectricPurpleBright,
                            )
                            Text(
                                text = "${reserveCards.size} PLAYERS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            itemsIndexed(reserveCards) { idx, card ->
                                val isSelected = selectedSlot?.isReserve == true && selectedSlot?.index == idx
                                ReservePlayerRow(
                                    card = card,
                                    isSelected = isSelected,
                                    onClick = { handleCardTap(isReserve = true, index = idx) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PitchPlayerCard(
    card: FootballerCard,
    slotLabel: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tierColor = when {
        card.rating >= 90 -> StadiumGold
        card.rating >= 86 -> ElectricPurpleBright
        else -> PitchTurfGlow
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = if (isSelected) ElectricPurpleContainer else PitchBlack.copy(alpha = 0.86f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (isSelected) 2.dp else 1.2.dp, if (isSelected) Color.White else tierColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${card.rating}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = tierColor,
                        lineHeight = 12.sp,
                    )
                    Text(
                        text = slotLabel,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        lineHeight = 9.sp,
                    )
                }
                Image(
                    painter = painterResource(id = card.portraitRes),
                    contentDescription = card.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
            }
            Text(
                text = card.shortName,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 10.sp,
            )
        }
    }
}

@Composable
private fun ReservePlayerRow(
    card: FootballerCard,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val tierColor = when {
        card.rating >= 90 -> StadiumGold
        card.rating >= 86 -> ElectricPurpleBright
        else -> PitchTurfGlow
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("reserve_card_${card.id}"),
        color = if (isSelected) ElectricPurpleContainer else PitchBlack.copy(alpha = 0.58f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) Color.White else tierColor.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Rating + Position Badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(32.dp),
            ) {
                Text(
                    text = "${card.rating}",
                    style = MaterialTheme.typography.titleLarge,
                    color = tierColor,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = card.position,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }

            Spacer(Modifier.width(6.dp))

            // Player's Own Portrait
            Image(
                painter = painterResource(id = card.portraitRes),
                contentDescription = card.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )

            Spacer(Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.shortName,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "PAC ${card.pace} • SHO ${card.shooting} • DRI ${card.dribbling}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
