package com.example

import com.example.data.AiDifficulty
import com.example.game.ControlInput
import com.example.game.LocalMatchEngine
import com.example.game.MatchPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalMatchEngineTest {

    @Test
    fun `player movement, switch, and shot advance state accurately`() {
        val engine = LocalMatchEngine(
            isTraining = true,
            difficulty = AiDifficulty.NORMAL,
            playerNickname = "Saidbek",
        )

        val initial = engine.getState()
        assertEquals(MatchPhase.PLAYING, initial.phase)
        val initialActive = initial.activeHomeId

        // Move toward ball and switch player
        val moved = engine.step(
            input = ControlInput(moveX = 1f, moveY = 0f, sprint = true, switchPressed = true),
            dtRaw = 0.016f,
            onGoal = {},
            onKick = {},
            onMatchOver = {},
        )
        assertNotEquals(initialActive, moved.activeHomeId)

        // Reset training ball places it forward
        engine.resetTrainingBall()
        assertTrue(engine.getState().ball.x > 0f)
    }

    @Test
    fun `offline match counts down from countdown to playing`() {
        val engine = LocalMatchEngine(
            isTraining = false,
            difficulty = AiDifficulty.PRO,
            playerNickname = "Saidbek",
        )
        assertEquals(MatchPhase.COUNTDOWN, engine.getState().phase)

        repeat(60) {
            engine.step(
                input = ControlInput(),
                dtRaw = 0.05f,
                onGoal = {},
                onKick = {},
                onMatchOver = {},
            )
        }
        assertEquals(MatchPhase.PLAYING, engine.getState().phase)
    }

    @Test
    fun `squad catalog has 4-1-2-3 formation, haaland 92, ronaldo 85, messi 85, and portraits`() {
        val haaland = com.example.game.PlayerCardCatalog.findById("haaland")
        val ronaldo = com.example.game.PlayerCardCatalog.findById("ronaldo")
        val messi = com.example.game.PlayerCardCatalog.findById("messi")
        val formation = com.example.game.PlayerCardCatalog.findFormation("4-1-2-3")

        assertEquals(92, haaland.rating)
        assertEquals(85, ronaldo.rating)
        assertEquals(85, messi.rating)
        assertEquals(11, formation.slots.size)
        assertTrue(com.example.game.PlayerCardCatalog.cards.all { it.portraitRes != 0 })

        val customStarting = com.example.game.PlayerCardCatalog.defaultStartingIds.toMutableList().apply {
            this[1] = "ronaldo"
        }
        val engine = LocalMatchEngine(
            isTraining = false,
            difficulty = AiDifficulty.NORMAL,
            playerNickname = "Saidbek",
            startingIds = customStarting,
        )
        assertEquals(22, engine.getState().players.size)
        assertEquals("C. RONALDO", engine.getState().players[1].displayName)
    }

    @Test
    fun `dls dribbling traps ball and charged shot launches ball toward goal`() {
        val engine = LocalMatchEngine(
            isTraining = true,
            difficulty = AiDifficulty.NORMAL,
            playerNickname = "Saidbek",
        )
        // Step forward so active striker reaches and magnetically traps center ball
        repeat(35) {
            engine.step(
                input = ControlInput(moveX = 1f, moveY = 0f, sprint = true),
                dtRaw = 0.02f,
                onGoal = {},
                onKick = {},
                onMatchOver = {},
            )
        }
        val dribblingState = engine.getState()
        assertEquals(dribblingState.activeHomeId, dribblingState.ball.ownerId)

        var kicked = false
        val afterShot = engine.step(
            input = ControlInput(moveX = 1f, moveY = 0f, shootPressed = true, shootPower = 0.95f),
            dtRaw = 0.02f,
            onGoal = {},
            onKick = { kicked = true },
            onMatchOver = {},
        )
        assertTrue(kicked)
        assertEquals(-1, afterShot.ball.ownerId)
        assertTrue(afterShot.ball.vx > 20f)
    }
}
