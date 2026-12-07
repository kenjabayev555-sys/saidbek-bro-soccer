package com.example.game

import com.example.data.AiDifficulty
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class LocalMatchEngine(
    private val isTraining: Boolean,
    private val difficulty: AiDifficulty,
    private val playerNickname: String,
    private val startingIds: List<String> = PlayerCardCatalog.defaultStartingIds,
    private val formationId: String = "4-1-2-3",
) {
    private var state: MatchState = createInitialState()
    private var aiDecisionCooldown = 0f
    private var kickGraceTimer = 0f
    private var lastKickerId = -1

    private fun createInitialState(): MatchState {
        val base = defaultPlayers(startingIds, formationId)
        val players = if (isTraining) {
            // Training: full 11 Home stars vs Away Goalkeeper (id = 21)
            base.filter { it.team == 0 || it.id == 21 }
        } else {
            base
        }
        return MatchState(
            phase = if (isTraining) MatchPhase.PLAYING else MatchPhase.COUNTDOWN,
            phaseTimer = if (isTraining) 0f else 2.2f,
            timeRemaining = if (isTraining) 999f else 120f,
            scoreHome = 0,
            scoreAway = 0,
            lastScorerTeam = -1,
            activeHomeId = 1, // Center Striker (e.g. Haaland 92)
            activeAwayId = if (isTraining) 21 else 12,
            homeName = playerNickname.ifBlank { "SAIDBEK" },
            awayName = if (isTraining) "TRAINING GK" else "RIVAL FC (${difficulty.name})",
            ball = BallState(),
            players = players,
        )
    }

    fun getState(): MatchState = state

    fun resetTrainingBall() {
        if (!isTraining) return
        kickGraceTimer = 0f
        lastKickerId = -1
        state = state.copy(
            ball = BallState(x = 8f, y = PitchConstants.BALL_RADIUS, z = 0f, ownerId = -1),
            phase = MatchPhase.PLAYING,
        )
    }

    fun step(
        input: ControlInput,
        dtRaw: Float,
        onGoal: (team: Int) -> Unit,
        onKick: () -> Unit,
        onMatchOver: () -> Unit,
    ): MatchState {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        val players = state.players.toMutableList()
        var ball = state.ball
        var phase = state.phase
        var phaseTimer = state.phaseTimer
        var timeRemaining = state.timeRemaining
        var scoreHome = state.scoreHome
        var scoreAway = state.scoreAway
        var lastScorer = state.lastScorerTeam
        var activeHomeId = state.activeHomeId
        var activeAwayId = state.activeAwayId

        if (kickGraceTimer > 0f) {
            kickGraceTimer = max(0f, kickGraceTimer - dt)
        }

        if (phase == MatchPhase.FINISHED) return state

        if (phase == MatchPhase.COUNTDOWN) {
            phaseTimer -= dt
            if (phaseTimer <= 0f) {
                phase = MatchPhase.PLAYING
                phaseTimer = 0f
            }
            state = state.copy(phase = phase, phaseTimer = phaseTimer)
            return state
        }

        if (phase == MatchPhase.GOAL) {
            phaseTimer -= dt
            ball = stepBallPhysics(ball, dt, inGoalNetOnly = true).first
            if (phaseTimer <= 0f) {
                kickGraceTimer = 0f
                lastKickerId = -1
                val fresh = createInitialState()
                state = fresh.copy(
                    phase = MatchPhase.PLAYING,
                    phaseTimer = 0f,
                    timeRemaining = timeRemaining,
                    scoreHome = scoreHome,
                    scoreAway = scoreAway,
                    lastScorerTeam = -1,
                )
                return state
            }
            state = state.copy(phaseTimer = phaseTimer, ball = ball)
            return state
        }

        if (!isTraining) {
            timeRemaining = max(0f, timeRemaining - dt)
            if (timeRemaining <= 0f) {
                state = state.copy(phase = MatchPhase.FINISHED, timeRemaining = 0f)
                onMatchOver()
                return state
            }
        }

        if (input.switchPressed) {
            activeHomeId = findClosestOutfielder(players, 0, activeHomeId, ball.x, ball.z)
        }

        // Auto-switch to teammate who receives pass/loose ball
        if (ball.ownerId in 0..9 && ball.ownerId != activeHomeId) {
            activeHomeId = ball.ownerId
        }

        if (!isTraining) {
            aiDecisionCooldown -= dt
            if (aiDecisionCooldown <= 0f) {
                aiDecisionCooldown = 0.30f
                activeAwayId = if (ball.ownerId in 11..20) {
                    ball.ownerId
                } else {
                    findClosestOutfielder(players, 1, -1, ball.x, ball.z)
                }
            }
        }

        var didKick = false
        val aiSpeedScale = if (difficulty == AiDifficulty.PRO) 1.02f else 0.84f

        for (idx in players.indices) {
            var p = players[idx]
            val newKickTimer = max(0f, p.kickTimer - dt)
            val isHumanActive = p.team == 0 && p.id == activeHomeId
            val hasBall = ball.ownerId == p.id

            var dirX = 0f
            var dirZ = 0f
            var sprint = false

            if (isHumanActive) {
                dirX = input.moveX.coerceIn(-1f, 1f)
                dirZ = input.moveY.coerceIn(-1f, 1f)
                val mag = hypot(dirX, dirZ)
                if (mag > 1f) {
                    dirX /= mag
                    dirZ /= mag
                }
                sprint = input.sprint && p.stamina > 0.08f && mag > 0.1f
            } else if (p.team == 1 && !isTraining && p.id == activeAwayId) {
                if (hasBall) {
                    // AI attacks left goal (-45, 0)
                    val targetX = -PitchConstants.HALF_X
                    val targetZ = sin((timeRemaining * 1.1f).toDouble()).toFloat() * 2.4f
                    val dx = targetX - p.x
                    val dz = targetZ - p.z
                    val d = max(0.1f, hypot(dx, dz))
                    dirX = dx / d
                    dirZ = dz / d
                    sprint = difficulty == AiDifficulty.PRO

                    if (p.x < -17f && newKickTimer <= 0f) {
                        ball = performChargedShot(p, ball, -PitchConstants.HALF_X, targetZ * 0.6f, 0.78f)
                        p = p.copy(kickTimer = 0.42f)
                        kickGraceTimer = 0.22f
                        lastKickerId = p.id
                        didKick = true
                    } else if (p.x > 6f && difficulty == AiDifficulty.PRO && newKickTimer <= 0f) {
                        val nearestThreat = players.filter { it.team == 0 }.minOfOrNull { hypot(it.x - p.x, it.z - p.z) } ?: 10f
                        if (nearestThreat < 3.0f) {
                            val (passedBall, _) = performDirectionalPass(p, players, ball, -1f, 0f, lofted = false)
                            ball = passedBall
                            p = p.copy(kickTimer = 0.35f)
                            kickGraceTimer = 0.22f
                            lastKickerId = p.id
                            didKick = true
                        }
                    }
                } else {
                    val dx = ball.x - p.x
                    val dz = ball.z - p.z
                    val d = max(0.01f, hypot(dx, dz))
                    dirX = (dx / d) * aiSpeedScale
                    dirZ = (dz / d) * aiSpeedScale
                    sprint = d > 6f && difficulty == AiDifficulty.PRO
                }
            } else {
                val aiMove = computeTacticalPosition(p, ball, activeHomeId)
                dirX = aiMove.first
                dirZ = aiMove.second
                sprint = aiMove.third
            }

            val newStamina = if (sprint) {
                max(0f, p.stamina - 0.30f * dt)
            } else {
                min(1f, p.stamina + 0.24f * dt)
            }

            val cardPaceFactor = if (p.cardId.isNotBlank()) {
                val card = PlayerCardCatalog.findById(p.cardId)
                0.92f + (card.pace / 100f) * 0.16f
            } else {
                1.0f
            }
            val baseSpeed = (if (p.role == "GK") 9.4f else 10.8f) * cardPaceFactor
            val dribbleFactor = if (hasBall) 0.93f else 1.0f
            val speed = (if (sprint) baseSpeed * 1.38f else baseSpeed) * dribbleFactor

            val targetVx = dirX * speed
            val targetVz = dirZ * speed
            val blend = min(1f, 12f * dt)
            val vx = p.vx + (targetVx - p.vx) * blend
            val vz = p.vz + (targetVz - p.vz) * blend

            val nx = (p.x + vx * dt).coerceIn(-PitchConstants.HALF_X - 1.2f, PitchConstants.HALF_X + 1.2f)
            val nz = (p.z + vz * dt).coerceIn(-PitchConstants.HALF_Z - 1.2f, PitchConstants.HALF_Z + 1.2f)
            val yaw = if (hypot(vx, vz) > 0.45f) atan2(vx, vz) else p.yaw

            p = p.copy(
                x = nx,
                z = nz,
                vx = vx,
                vz = vz,
                yaw = yaw,
                stamina = newStamina,
                kickTimer = newKickTimer,
            )

            // DLS-style magnetic ball trap & dribble control
            val distToBall = hypot(ball.x - p.x, ball.z - p.z)
            val canTrap = (kickGraceTimer <= 0f || p.id != lastKickerId) && ball.y < 1.45f
            if (ball.ownerId == p.id) {
                // Keep ball smoothly tucked in front of dribbler's feet
                val lead = 0.88f
                val bx = p.x + sin(p.yaw) * lead
                val bz = p.z + cos(p.yaw) * lead
                ball = ball.copy(
                    x = bx,
                    y = PitchConstants.BALL_RADIUS,
                    z = bz,
                    vx = p.vx,
                    vy = 0f,
                    vz = p.vz,
                    lastTouchTeam = p.team,
                )
            } else if (canTrap && distToBall < 1.18f) {
                val currentOwner = players.firstOrNull { it.id == ball.ownerId }
                if (currentOwner == null) {
                    // Goalkeeper clears/passes automatically or claims loose ball
                    if (p.role == "GK") {
                        val passDirX = if (p.team == 0) 1f else -1f
                        val (cleared, _) = performDirectionalPass(p, players, ball, passDirX, 0f, lofted = true)
                        ball = cleared
                        p = p.copy(kickTimer = 0.35f)
                        kickGraceTimer = 0.30f
                        lastKickerId = p.id
                        didKick = true
                    } else {
                        ball = ball.copy(ownerId = p.id, lastTouchTeam = p.team)
                        if (p.team == 0) activeHomeId = p.id
                    }
                } else if (currentOwner.team != p.team && newKickTimer <= 0f) {
                    // Clean dispossession tackle!
                    ball = ball.copy(ownerId = p.id, lastTouchTeam = p.team)
                    p = p.copy(kickTimer = 0.25f)
                    kickGraceTimer = 0.18f
                    lastKickerId = p.id
                    if (p.team == 0) activeHomeId = p.id
                    didKick = true
                }
            }

            // Human actions (Shoot / Pass / Lob / Tackle)
            if (isHumanActive) {
                val reach = hypot(ball.x - p.x, ball.z - p.z)
                val controlsBall = ball.ownerId == p.id || (reach < 2.2f && ball.y < 1.9f && (ball.ownerId == -1 || players.firstOrNull { it.id == ball.ownerId }?.team == 0))
                if (controlsBall) {
                    if (input.shootPressed) {
                        val aimZ = (input.moveY * 3.8f + cos(p.yaw) * 1.4f).coerceIn(-PitchConstants.GOAL_HALF_Z + 0.6f, PitchConstants.GOAL_HALF_Z - 0.6f)
                        ball = performChargedShot(p, ball, PitchConstants.HALF_X, aimZ, input.shootPower)
                        p = p.copy(kickTimer = 0.38f)
                        kickGraceTimer = 0.24f
                        lastKickerId = p.id
                        didKick = true
                    } else if (input.lobPressed) {
                        val (lobBall, receiverId) = performDirectionalPass(p, players, ball, input.moveX, input.moveY, lofted = true)
                        ball = lobBall
                        if (receiverId != -1) activeHomeId = receiverId
                        p = p.copy(kickTimer = 0.32f)
                        kickGraceTimer = 0.24f
                        lastKickerId = p.id
                        didKick = true
                    } else if (input.passPressed) {
                        val (passBall, receiverId) = performDirectionalPass(p, players, ball, input.moveX, input.moveY, lofted = false)
                        ball = passBall
                        if (receiverId != -1) activeHomeId = receiverId
                        p = p.copy(kickTimer = 0.26f)
                        kickGraceTimer = 0.22f
                        lastKickerId = p.id
                        didKick = true
                    }
                } else if (input.shootPressed && newKickTimer <= 0f) {
                    // Defensive Tackle Lunge toward ball!
                    val dx = ball.x - p.x
                    val dz = ball.z - p.z
                    val d = max(0.1f, hypot(dx, dz))
                    p = p.copy(
                        vx = (dx / d) * 18.5f,
                        vz = (dz / d) * 18.5f,
                        yaw = atan2(dx, dz),
                        kickTimer = 0.35f,
                    )
                    if (d < 2.1f) {
                        ball = ball.copy(ownerId = p.id, lastTouchTeam = 0)
                        didKick = true
                    }
                }
            }

            players[idx] = p
        }

        // Separate overlapping players
        for (i in players.indices) {
            for (j in i + 1 until players.size) {
                val a = players[i]
                val b = players[j]
                val dx = b.x - a.x
                val dz = b.z - a.z
                val d = hypot(dx, dz)
                val minSep = PitchConstants.PLAYER_RADIUS * 2f
                if (d > 0.001f && d < minSep) {
                    val push = (minSep - d) * 0.45f
                    val nx = dx / d
                    val nz = dz / d
                    players[i] = a.copy(x = a.x - nx * push, z = a.z - nz * push)
                    players[j] = b.copy(x = b.x + nx * push, z = b.z + nz * push)
                }
            }
        }

        // Only simulate free ball physics when no player currently holds possession
        var scoredTeam = -1
        if (ball.ownerId == -1) {
            val (updatedBall, goalTeam) = stepBallPhysics(ball, dt, inGoalNetOnly = false)
            ball = updatedBall
            scoredTeam = goalTeam
        } else {
            // Even when dribbled, check if carried across goal line!
            val inMouthZ = abs(ball.z) < PitchConstants.GOAL_HALF_Z - PitchConstants.BALL_RADIUS * 0.3f
            if (ball.x > PitchConstants.HALF_X + PitchConstants.BALL_RADIUS && inMouthZ) scoredTeam = 0
            if (ball.x < -PitchConstants.HALF_X - PitchConstants.BALL_RADIUS && inMouthZ) scoredTeam = 1
        }

        if (scoredTeam != -1) {
            if (scoredTeam == 0) scoreHome += 1 else scoreAway += 1
            lastScorer = scoredTeam
            phase = MatchPhase.GOAL
            phaseTimer = 2.8f
            ball = ball.copy(ownerId = -1)
            onGoal(scoredTeam)
        } else if (didKick) {
            onKick()
        }

        state = state.copy(
            phase = phase,
            phaseTimer = phaseTimer,
            timeRemaining = timeRemaining,
            scoreHome = scoreHome,
            scoreAway = scoreAway,
            lastScorerTeam = lastScorer,
            activeHomeId = activeHomeId,
            activeAwayId = activeAwayId,
            ball = ball,
            players = players,
        )
        return state
    }

    private fun computeTacticalPosition(
        p: PlayerEntity,
        ball: BallState,
        activeHomeId: Int,
    ): Triple<Float, Float, Boolean> {
        val attackDir = if (p.team == 0) 1f else -1f
        if (p.role == "GK") {
            val homeX = if (p.team == 0) -42.5f else 42.5f
            val targetZ = (ball.z * 0.65f).coerceIn(-PitchConstants.GOAL_HALF_Z + 0.5f, PitchConstants.GOAL_HALF_Z - 0.5f)
            val dx = homeX - p.x
            val dz = targetZ - p.z
            val d = hypot(dx, dz)
            if (d < 0.25f) return Triple(0f, 0f, false)
            return Triple(dx / d, dz / d, abs(dz) > 1.2f)
        }

        // Shift formation dynamically with ball position like real football
        val teamHasBall = ball.lastTouchTeam == p.team
        val ballShiftX = (ball.x * 0.48f) + (if (teamHasBall) attackDir * 7.5f else -attackDir * 5.0f)
        val anchorX = (p.homeX + ballShiftX).coerceIn(-38f, 38f)
        val anchorZ = (p.homeZ + ball.z * 0.22f).coerceIn(-24f, 24f)

        // Avoid crowding active human carrier
        val activePlayer = state.players.firstOrNull { it.id == activeHomeId }
        val finalX = if (p.team == 0 && activePlayer != null && hypot(anchorX - activePlayer.x, anchorZ - activePlayer.z) < 6f) {
            (anchorX + 8f).coerceIn(-36f, 38f)
        } else {
            anchorX
        }

        val dx = finalX - p.x
        val dz = anchorZ - p.z
        val dist = hypot(dx, dz)
        if (dist < 1.2f) return Triple(0f, 0f, false)
        return Triple(dx / dist, dz / dist, dist > 11f)
    }

    private fun findClosestOutfielder(
        players: List<PlayerEntity>,
        team: Int,
        excludeId: Int,
        refX: Float,
        refZ: Float,
    ): Int {
        var bestId = excludeId
        var bestDist = Float.MAX_VALUE
        for (p in players) {
            if (p.team != team || p.role == "GK" || p.id == excludeId) continue
            val d = hypot(p.x - refX, p.z - refZ)
            if (d < bestDist) {
                bestDist = d
                bestId = p.id
            }
        }
        return if (bestId == -1) players.firstOrNull { it.team == team }?.id ?: 0 else bestId
    }

    private fun performDirectionalPass(
        p: PlayerEntity,
        players: List<PlayerEntity>,
        ball: BallState,
        joyX: Float,
        joyY: Float,
        lofted: Boolean,
    ): Pair<BallState, Int> {
        val aimMag = hypot(joyX, joyY)
        val aimDirX = if (aimMag > 0.2f) joyX / aimMag else sin(p.yaw)
        val aimDirZ = if (aimMag > 0.2f) joyY / aimMag else cos(p.yaw)

        var bestMate: PlayerEntity? = null
        var bestScore = -Float.MAX_VALUE
        for (mate in players) {
            if (mate.team != p.team || mate.id == p.id) continue
            val dx = mate.x - p.x
            val dz = mate.z - p.z
            val d = hypot(dx, dz)
            if (d < 2f) continue
            val align = (dx / d) * aimDirX + (dz / d) * aimDirZ
            val gkPenalty = if (mate.role == "GK") -1.5f else 0f
            val score = align * 2.5f - d * 0.018f + gkPenalty
            if (score > bestScore) {
                bestScore = score
                bestMate = mate
            }
        }

        return if (bestMate != null) {
            val leadSec = if (lofted) 0.45f else 0.22f
            val dx = bestMate.x + bestMate.vx * leadSec - ball.x
            val dz = bestMate.z + bestMate.vz * leadSec - ball.z
            val dist = max(0.1f, hypot(dx, dz))
            val speed = if (lofted) (15.5f + dist * 0.34f).coerceIn(16f, 26f) else (15.5f + dist * 0.42f).coerceIn(16f, 27f)
            ball.copy(
                vx = (dx / dist) * speed,
                vz = (dz / dist) * speed,
                vy = if (lofted) 7.6f else 1.4f,
                lastTouchTeam = p.team,
                ownerId = -1,
            ) to bestMate.id
        } else {
            val speed = if (lofted) 22f else 19f
            ball.copy(
                vx = aimDirX * speed,
                vz = aimDirZ * speed,
                vy = if (lofted) 7.4f else 1.5f,
                lastTouchTeam = p.team,
                ownerId = -1,
            ) to -1
        }
    }

    private fun performChargedShot(
        p: PlayerEntity,
        ball: BallState,
        goalX: Float,
        aimZ: Float,
        power: Float,
    ): BallState {
        val clampedPower = power.coerceIn(0.25f, 1.0f)
        val shotBonus = if (p.cardId.isNotBlank()) {
            val card = PlayerCardCatalog.findById(p.cardId)
            0.94f + (card.shooting / 100f) * 0.14f
        } else {
            1.0f
        }
        val dx = goalX - ball.x
        val dz = aimZ - ball.z
        val dist = max(0.1f, hypot(dx, dz))
        val speed = (22f + clampedPower * 13.5f) * shotBonus
        return ball.copy(
            vx = (dx / dist) * speed,
            vz = (dz / dist) * speed,
            vy = 2.6f + clampedPower * 5.8f,
            lastTouchTeam = p.team,
            ownerId = -1,
        )
    }

    private fun stepBallPhysics(
        ball: BallState,
        dt: Float,
        inGoalNetOnly: Boolean,
    ): Pair<BallState, Int> {
        var x = ball.x + ball.vx * dt
        var vy = ball.vy - 21f * dt
        var y = ball.y + vy * dt
        var z = ball.z + ball.vz * dt
        var vx = ball.vx
        var vz = ball.vz

        if (y < PitchConstants.BALL_RADIUS) {
            y = PitchConstants.BALL_RADIUS
            vy = if (vy < -1.5f) -vy * 0.56f else 0f
            val groundDamp = exp((-1.05f * dt).toDouble()).toFloat()
            vx *= groundDamp
            vz *= groundDamp
        } else {
            val airDamp = exp((-0.20f * dt).toDouble()).toFloat()
            vx *= airDamp
            vz *= airDamp
        }

        if (z > PitchConstants.HALF_Z - PitchConstants.BALL_RADIUS) {
            z = PitchConstants.HALF_Z - PitchConstants.BALL_RADIUS
            vz = -abs(vz) * 0.72f
        } else if (z < -PitchConstants.HALF_Z + PitchConstants.BALL_RADIUS) {
            z = -PitchConstants.HALF_Z + PitchConstants.BALL_RADIUS
            vz = abs(vz) * 0.72f
        }

        if (inGoalNetOnly) {
            x = x.coerceIn(
                -(PitchConstants.HALF_X + PitchConstants.GOAL_DEPTH - PitchConstants.BALL_RADIUS),
                PitchConstants.HALF_X + PitchConstants.GOAL_DEPTH - PitchConstants.BALL_RADIUS,
            )
            z = z.coerceIn(
                -(PitchConstants.GOAL_HALF_Z - PitchConstants.BALL_RADIUS),
                PitchConstants.GOAL_HALF_Z - PitchConstants.BALL_RADIUS,
            )
            return ball.copy(x = x, y = y, z = z, vx = vx, vy = vy, vz = vz) to -1
        }

        val inMouthZ = abs(z) < PitchConstants.GOAL_HALF_Z - PitchConstants.BALL_RADIUS * 0.3f
        val underBar = y < PitchConstants.GOAL_HEIGHT

        if (x > PitchConstants.HALF_X + PitchConstants.BALL_RADIUS && inMouthZ && underBar) {
            return ball.copy(x = x, y = y, z = z, vx = vx, vy = vy, vz = vz) to 0
        }
        if (x < -PitchConstants.HALF_X - PitchConstants.BALL_RADIUS && inMouthZ && underBar) {
            return ball.copy(x = x, y = y, z = z, vx = vx, vy = vy, vz = vz) to 1
        }

        if (x > PitchConstants.HALF_X - PitchConstants.BALL_RADIUS && (!inMouthZ || !underBar)) {
            x = PitchConstants.HALF_X - PitchConstants.BALL_RADIUS
            vx = -abs(vx) * 0.72f
        } else if (x < -PitchConstants.HALF_X + PitchConstants.BALL_RADIUS && (!inMouthZ || !underBar)) {
            x = -PitchConstants.HALF_X + PitchConstants.BALL_RADIUS
            vx = abs(vx) * 0.72f
        }

        return ball.copy(x = x, y = y, z = z, vx = vx, vy = vy, vz = vz) to -1
    }
}
