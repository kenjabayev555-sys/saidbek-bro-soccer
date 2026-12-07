package com.example.game

enum class AppScreen {
    SPLASH,
    MAIN_MENU,
    SQUAD_CARDS,
    ONLINE_LOBBY,
    MATCH_INTRO,
    MATCH_PLAY,
    SETTINGS,
}

enum class GameMode(val title: String) {
    ONLINE_1V1("ONLINE 1 VS 1"),
    FRIEND_MATCH("FRIEND MATCH"),
    OFFLINE_MATCH("OFFLINE MATCH"),
    TRAINING("TRAINING MODE"),
}

enum class MatchPhase {
    COUNTDOWN,
    PLAYING,
    GOAL,
    FINISHED,
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR,
}

data class BallState(
    val x: Float = 0f,
    val y: Float = 0.45f,
    val z: Float = 0f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val vz: Float = 0f,
    val lastTouchTeam: Int = -1,
    val ownerId: Int = -1,
)

data class PlayerEntity(
    val id: Int,
    val team: Int, // 0 = Home (Purple/White), 1 = Away (Gold/Obsidian)
    val role: String,
    val number: Int,
    val x: Float,
    val z: Float,
    val homeX: Float = x,
    val homeZ: Float = z,
    val vx: Float = 0f,
    val vz: Float = 0f,
    val yaw: Float = 0f,
    val stamina: Float = 1f,
    val kickTimer: Float = 0f,
    val displayName: String = "",
    val cardId: String = "",
)

data class MatchState(
    val phase: MatchPhase = MatchPhase.COUNTDOWN,
    val phaseTimer: Float = 2.5f,
    val timeRemaining: Float = 120f,
    val scoreHome: Int = 0,
    val scoreAway: Int = 0,
    val lastScorerTeam: Int = -1,
    val activeHomeId: Int = 1,
    val activeAwayId: Int = 12,
    val homeName: String = "HOME",
    val awayName: String = "AWAY",
    val ball: BallState = BallState(),
    val players: List<PlayerEntity> = defaultPlayers(),
)

data class LobbyPlayerSlot(
    val team: Int,
    val nickname: String,
    val ready: Boolean,
    val connected: Boolean,
)

data class RoomLobbyState(
    val roomCode: String = "",
    val myTeam: Int = 0,
    val playerToken: String = "",
    val isQuickMatch: Boolean = false,
    val isQueueWaiting: Boolean = false,
    val statusText: String = "",
    val slots: List<LobbyPlayerSlot?> = listOf(null, null),
)

data class ControlInput(
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val sprint: Boolean = false,
    val passPressed: Boolean = false,
    val shootPressed: Boolean = false,
    val shootPower: Float = 0.7f,
    val lobPressed: Boolean = false,
    val switchPressed: Boolean = false,
)

object PitchConstants {
    const val HALF_X = 45f
    const val HALF_Z = 28f
    const val GOAL_HALF_Z = 4.6f
    const val GOAL_HEIGHT = 2.8f
    const val GOAL_DEPTH = 2.4f
    const val BALL_RADIUS = 0.45f
    const val PLAYER_RADIUS = 0.66f
}

fun defaultPlayers(
    startingIds: List<String> = PlayerCardCatalog.defaultStartingIds,
    formationId: String = "4-1-2-3",
): List<PlayerEntity> {
    val preset = PlayerCardCatalog.findFormation(formationId)
    val homePlayers = preset.slots.map { slot ->
        val card = PlayerCardCatalog.findById(startingIds.getOrNull(slot.slotIndex) ?: "haaland")
        // Convert formation (0=top/attack .. 1=bottom/GK) to Home half-pitch X [-42 .. -4], Z [-23 .. +23]
        val pitchX = (-42.5f + (1f - slot.yFraction) * 41f).coerceIn(-42.5f, -3.5f)
        val pitchZ = ((slot.xFraction - 0.5f) * 44f).coerceIn(-23f, 23f)
        PlayerEntity(
            id = slot.slotIndex,
            team = 0,
            role = slot.label,
            number = card.jerseyNumber,
            x = pitchX,
            z = pitchZ,
            homeX = pitchX,
            homeZ = pitchZ,
            yaw = (Math.PI / 2.0).toFloat(), // Facing +X toward opponent goal
            displayName = card.shortName,
            cardId = card.id,
        )
    }

    val awayFormation = PlayerCardCatalog.findFormation("4-1-2-3")
    val awayPlayers = awayFormation.slots.map { slot ->
        val pitchX = (42.5f - (1f - slot.yFraction) * 41f).coerceIn(3.5f, 42.5f)
        val pitchZ = ((0.5f - slot.xFraction) * 44f).coerceIn(-23f, 23f)
        PlayerEntity(
            id = 11 + slot.slotIndex,
            team = 1,
            role = slot.label,
            number = slot.slotIndex + 1,
            x = pitchX,
            z = pitchZ,
            homeX = pitchX,
            homeZ = pitchZ,
            yaw = -(Math.PI / 2.0).toFloat(), // Facing -X
            displayName = "RIVAL ${slot.label}",
            cardId = "",
        )
    }

    return homePlayers + awayPlayers
}
