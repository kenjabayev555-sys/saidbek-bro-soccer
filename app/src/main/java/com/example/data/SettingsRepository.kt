package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.PlayerCardCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.soccerDataStore: DataStore<Preferences> by preferencesDataStore(name = "saidbek_soccer_prefs")

enum class GraphicsQuality(val label: String) {
    HIGH("High (60 FPS)"),
    BALANCED("Balanced (Battery)"),
}

enum class AiDifficulty(val label: String) {
    NORMAL("Normal"),
    PRO("Pro"),
}

enum class CameraAngle(val label: String) {
    BROADCAST("Broadcast"),
    DYNAMIC("Dynamic Close"),
}

data class UserSettings(
    val nickname: String = "SaidbekBro",
    val serverUrl: String = DEFAULT_SERVER_URL,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val aiDifficulty: AiDifficulty = AiDifficulty.NORMAL,
    val cameraAngle: CameraAngle = CameraAngle.BROADCAST,
    val formationId: String = "4-1-2-3",
    val startingIds: List<String> = PlayerCardCatalog.defaultStartingIds,
    val reserveIds: List<String> = PlayerCardCatalog.defaultReserveIds,
) {
    val selectedCaptainId: String
        get() = startingIds.getOrNull(1) ?: startingIds.firstOrNull() ?: "haaland"

    companion object {
        // Default points to Android Emulator host bridge; users can set LAN IP or wss:// Render URL in Settings.
        const val DEFAULT_SERVER_URL = "ws://10.0.2.2:8080"
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val NICKNAME = stringPreferencesKey("nickname")
        val SERVER_URL = stringPreferencesKey("server_url")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
        val GRAPHICS = stringPreferencesKey("graphics_quality")
        val DIFFICULTY = stringPreferencesKey("ai_difficulty")
        val CAMERA = stringPreferencesKey("camera_angle")
        val FORMATION = stringPreferencesKey("formation_id")
        val STARTING_IDS = stringPreferencesKey("starting_ids")
        val RESERVE_IDS = stringPreferencesKey("reserve_ids")
    }

    val settingsFlow: Flow<UserSettings> = context.soccerDataStore.data.map { prefs ->
        val rawStart = prefs[Keys.STARTING_IDS]?.split(",")?.filter { it.isNotBlank() }
            ?: PlayerCardCatalog.defaultStartingIds
        val rawBench = prefs[Keys.RESERVE_IDS]?.split(",")?.filter { it.isNotBlank() }
            ?: PlayerCardCatalog.defaultReserveIds
        val (starting, reserves) = PlayerCardCatalog.normalizeSquad(rawStart, rawBench)

        UserSettings(
            nickname = prefs[Keys.NICKNAME]?.takeIf { it.isNotBlank() } ?: "SaidbekBro",
            serverUrl = prefs[Keys.SERVER_URL]?.takeIf { it.isNotBlank() } ?: UserSettings.DEFAULT_SERVER_URL,
            soundEnabled = prefs[Keys.SOUND] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
            graphicsQuality = runCatching {
                GraphicsQuality.valueOf(prefs[Keys.GRAPHICS] ?: GraphicsQuality.HIGH.name)
            }.getOrDefault(GraphicsQuality.HIGH),
            aiDifficulty = runCatching {
                AiDifficulty.valueOf(prefs[Keys.DIFFICULTY] ?: AiDifficulty.NORMAL.name)
            }.getOrDefault(AiDifficulty.NORMAL),
            cameraAngle = runCatching {
                CameraAngle.valueOf(prefs[Keys.CAMERA] ?: CameraAngle.BROADCAST.name)
            }.getOrDefault(CameraAngle.BROADCAST),
            formationId = prefs[Keys.FORMATION]?.takeIf { it.isNotBlank() } ?: "4-1-2-3",
            startingIds = starting,
            reserveIds = reserves,
        )
    }

    suspend fun updateFormation(formationId: String) {
        context.soccerDataStore.edit { it[Keys.FORMATION] = formationId }
    }

    suspend fun updateSquadLineup(startingIds: List<String>, reserveIds: List<String>) {
        val (cleanStart, cleanBench) = PlayerCardCatalog.normalizeSquad(startingIds, reserveIds)
        context.soccerDataStore.edit {
            it[Keys.STARTING_IDS] = cleanStart.joinToString(",")
            it[Keys.RESERVE_IDS] = cleanBench.joinToString(",")
        }
    }

    suspend fun updateNickname(nickname: String) {
        val sanitized = nickname.replace(Regex("[^a-zA-Z0-9_\\- ]"), "").trim().take(16)
            .ifBlank { "GuestPro" }
        context.soccerDataStore.edit { it[Keys.NICKNAME] = sanitized }
    }

    suspend fun updateServerUrl(url: String) {
        val clean = url.trim().ifBlank { UserSettings.DEFAULT_SERVER_URL }
        context.soccerDataStore.edit { it[Keys.SERVER_URL] = clean }
    }

    suspend fun updateSound(enabled: Boolean) {
        context.soccerDataStore.edit { it[Keys.SOUND] = enabled }
    }

    suspend fun updateVibration(enabled: Boolean) {
        context.soccerDataStore.edit { it[Keys.VIBRATION] = enabled }
    }

    suspend fun updateGraphicsQuality(quality: GraphicsQuality) {
        context.soccerDataStore.edit { it[Keys.GRAPHICS] = quality.name }
    }

    suspend fun updateAiDifficulty(difficulty: AiDifficulty) {
        context.soccerDataStore.edit { it[Keys.DIFFICULTY] = difficulty.name }
    }

    suspend fun updateCameraAngle(angle: CameraAngle) {
        context.soccerDataStore.edit { it[Keys.CAMERA] = angle.name }
    }
}
