package com.example.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.MatchPhase
import com.example.game.MatchState
import com.example.game.PitchConstants
import com.example.game.PlayerEntity
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class StadiumRenderer(
    private val stateProvider: () -> MatchState,
    private val highQualityProvider: () -> Boolean,
    private val closeCameraProvider: () -> Boolean,
) : GLSurfaceView.Renderer {

    private var stdProgram = 0
    private var netProgram = 0
    private var pitchProgram = 0
    private var ballProgram = 0

    private lateinit var boxMesh: MeshData
    private lateinit var cylinderMesh: MeshData
    private lateinit var sphereMesh: MeshData
    private lateinit var discMesh: MeshData
    private lateinit var ringOutlineMesh: MeshData
    private lateinit var pitchMesh: MeshData

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var camX = 0f
    private var camZ = 34f
    private var lookX = 0f
    private var lookZ = 0f
    private var ballSpinX = 0f
    private var ballSpinZ = 0f
    private var timeSec = 0f
    private var lastFrameNs = System.nanoTime()

    private class MeshData(val vbo: Int, val vertexCount: Int)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.025f, 0.045f, 0.035f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        stdProgram = linkProgram(StadiumShaders.STANDARD_VERT, StadiumShaders.STANDARD_FRAG)
        netProgram = linkProgram(StadiumShaders.STANDARD_VERT, StadiumShaders.NET_FRAG)
        pitchProgram = linkProgram(StadiumShaders.PITCH_VERT, StadiumShaders.PITCH_FRAG)
        ballProgram = linkProgram(StadiumShaders.STANDARD_VERT, StadiumShaders.BALL_FRAG)

        boxMesh = uploadMesh(buildCubeVertices())
        cylinderMesh = uploadMesh(buildCylinderVertices(12))
        sphereMesh = uploadMesh(buildSphereVertices(10, 14))
        discMesh = uploadMesh(buildDiscVertices(20))
        ringOutlineMesh = uploadMesh(buildRingBandVertices(24, 0.72f, 1.0f))
        pitchMesh = uploadMesh(buildPitchQuadVertices(54f, 36f))
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 42f, ratio, 1f, 240f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs
        timeSec += dt

        val state = stateProvider()
        val highQuality = highQualityProvider()
        val closeCam = closeCameraProvider()

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // DLS-style Tele Broadcast Camera (follows ball with attack lookahead & smooth penalty box zoom)
        val lookAheadX = (state.ball.vx * 0.16f).coerceIn(-4f, 4f)
        val targetLookX = ((state.ball.x + lookAheadX) * 0.78f).coerceIn(-28f, 28f)
        val targetLookZ = (state.ball.z * 0.56f).coerceIn(-15f, 15f)
        val nearGoalZoom = (abs(state.ball.x) - 24f).coerceAtLeast(0f) / 21f * 3.5f
        val camDistZ = (if (closeCam) 27f else 34f) - nearGoalZoom
        val camHeight = (if (closeCam) 17.5f else 22.5f) - nearGoalZoom * 0.5f

        val targetCamX = targetLookX * 0.90f
        val targetCamZ = targetLookZ + camDistZ

        val camSmooth = (dt * 6.0f).coerceAtMost(1f)
        camX += (targetCamX - camX) * camSmooth
        camZ += (targetCamZ - camZ) * camSmooth
        lookX += (targetLookX - lookX) * camSmooth
        lookZ += (targetLookZ - lookZ) * camSmooth

        Matrix.setLookAtM(viewMatrix, 0, camX, camHeight, camZ, lookX, 0.4f, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawPitch(highQuality)
        drawStadium(highQuality)
        drawCornerFlags()
        drawGoals()
        drawPlayers(state)
        drawBall(state, dt)

        if (state.phase == MatchPhase.GOAL && highQuality) {
            drawGoalConfetti(state.lastScorerTeam)
        }
    }

    private fun drawPitch(highQuality: Boolean) {
        GLES30.glUseProgram(pitchProgram)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(pitchProgram, "uMvpMatrix"), 1, false, vpMatrix, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(pitchProgram, "uHighQuality"), if (highQuality) 1f else 0f)
        drawMesh(pitchMesh)
    }

    private fun drawStadium(highQuality: Boolean) {
        GLES30.glUseProgram(stdProgram)
        // Perimeter glowing LED boards
        drawBox(0f, 0.55f, -31.5f, 96f, 1.1f, 0.5f, 0.46f, 0.22f, 0.90f, 1f, 0.5f)
        drawBox(-49.5f, 0.55f, 0f, 0.5f, 1.1f, 64f, 0.46f, 0.22f, 0.90f, 1f, 0.5f)
        drawBox(49.5f, 0.55f, 0f, 0.5f, 1.1f, 64f, 0.46f, 0.22f, 0.90f, 1f, 0.5f)

        // Tiered spectator stands
        for (tier in 0..2) {
            val y = 1.6f + tier * 2.2f
            val offset = tier * 3.4f
            val shade = 0.09f + tier * 0.03f
            drawBox(0f, y, -35f - offset, 102f + offset * 2f, 2.0f, 3.6f, shade, shade + 0.04f, shade + 0.02f, 1f, 0f)
            drawBox(-53f - offset, y, 0f, 3.6f, 2.0f, 66f + offset * 2f, shade, shade + 0.04f, shade + 0.02f, 1f, 0f)
            drawBox(53f + offset, y, 0f, 3.6f, 2.0f, 66f + offset * 2f, shade, shade + 0.04f, shade + 0.02f, 1f, 0f)
        }

        // Stadium roof overhang
        drawBox(0f, 11.5f, -43f, 118f, 0.8f, 10f, 0.07f, 0.08f, 0.11f, 1f, 0f)
        drawBox(-61f, 11.5f, 0f, 10f, 0.8f, 84f, 0.07f, 0.08f, 0.11f, 1f, 0f)
        drawBox(61f, 11.5f, 0f, 10f, 0.8f, 84f, 0.07f, 0.08f, 0.11f, 1f, 0f)

        if (highQuality) {
            val corners = listOf(-56f to -38f, 56f to -38f, -56f to 36f, 56f to 36f)
            for ((cx, cz) in corners) {
                drawCylinder(cx, 12f, cz, 0.6f, 24f, 0.6f, 0.20f, 0.22f, 0.26f, 1f, 0f)
                drawBox(cx, 24.5f, cz, 4.8f, 2.2f, 1.4f, 0.96f, 0.96f, 1.0f, 1f, 0.95f)
            }
        }
    }

    private fun drawCornerFlags() {
        GLES30.glUseProgram(stdProgram)
        val corners = listOf(
            -PitchConstants.HALF_X to -PitchConstants.HALF_Z,
            PitchConstants.HALF_X to -PitchConstants.HALF_Z,
            -PitchConstants.HALF_X to PitchConstants.HALF_Z,
            PitchConstants.HALF_X to PitchConstants.HALF_Z,
        )
        val flutter = sin(timeSec * 5f) * 0.14f
        for ((fx, fz) in corners) {
            drawCylinder(fx, 0.7f, fz, 0.06f, 1.4f, 0.06f, 0.95f, 0.95f, 0.98f, 1f, 0.2f)
            drawBox(fx + 0.25f, 1.25f, fz + flutter, 0.45f, 0.28f, 0.05f, 0.65f, 0.30f, 0.98f, 1f, 0.45f)
        }
    }

    private fun drawGoals() {
        for (side in listOf(-1f, 1f)) {
            val gx = side * PitchConstants.HALF_X
            val backX = gx + side * PitchConstants.GOAL_DEPTH
            val hz = PitchConstants.GOAL_HALF_Z
            val h = PitchConstants.GOAL_HEIGHT
            val postR = 0.13f

            // Cylindrical white goalposts & crossbar
            GLES30.glUseProgram(stdProgram)
            drawCylinder(gx, h * 0.5f, -hz, postR, h, postR, 0.97f, 0.98f, 1f, 1f, 0.25f)
            drawCylinder(gx, h * 0.5f, hz, postR, h, postR, 0.97f, 0.98f, 1f, 1f, 0.25f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, gx, h, 0f)
            Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, postR, hz * 2f + postR * 2f, postR)
            drawMeshColored(cylinderMesh, 0.97f, 0.98f, 1f, 1f, 0.25f)

            // Back frame supports
            drawCylinder(backX, h * 0.5f, -hz, 0.08f, h, 0.08f, 0.8f, 0.85f, 0.9f, 1f, 0.1f)
            drawCylinder(backX, h * 0.5f, hz, 0.08f, h, 0.08f, 0.8f, 0.85f, 0.9f, 1f, 0.1f)

            // Woven procedural goal net panels
            GLES30.glUseProgram(netProgram)
            val midX = (gx + backX) * 0.5f
            drawNetPanel(backX, h * 0.5f, 0f, 0.04f, h, hz * 2f)
            drawNetPanel(midX, h * 0.5f, -hz, PitchConstants.GOAL_DEPTH, h, 0.04f)
            drawNetPanel(midX, h * 0.5f, hz, PitchConstants.GOAL_DEPTH, h, 0.04f)
            drawNetPanel(midX, h, 0f, PitchConstants.GOAL_DEPTH, 0.04f, hz * 2f)
        }
    }

    private fun drawNetPanel(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(netProgram, "uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(netProgram, "uModelMatrix"), 1, false, modelMatrix, 0)
        drawMesh(boxMesh)
    }

    private fun drawPlayers(state: MatchState) {
        GLES30.glUseProgram(stdProgram)
        for (p in state.players) {
            val isActive = (p.team == 0 && p.id == state.activeHomeId) ||
                (p.team == 1 && p.id == state.activeAwayId)
            drawSmoothAthlete(p, isActive)
        }
    }

    // Smooth DLS-style rounded athletic player (spheres + cylinders, ZERO blocky cubes!)
    private fun drawSmoothAthlete(p: PlayerEntity, isActive: Boolean) {
        // Soft circular shadow on turf
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, p.x, 0.03f, p.z)
        Matrix.scaleM(modelMatrix, 0, 0.58f, 1f, 0.58f)
        drawMeshColored(discMesh, 0f, 0f, 0f, 0.36f, 0f)

        // DLS-style crisp selection ring around active controlled player
        if (isActive) {
            val pulse = 1.0f + 0.08f * sin(timeSec * 7f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, 0.05f, p.z)
            Matrix.scaleM(modelMatrix, 0, 1.05f * pulse, 1f, 1.05f * pulse)
            if (p.team == 0) {
                drawMeshColored(ringOutlineMesh, 0.58f, 0.36f, 0.98f, 0.95f, 0.85f)
            } else {
                drawMeshColored(ringOutlineMesh, 0.98f, 0.68f, 0.14f, 0.90f, 0.85f)
            }
        }

        val speed = hypot(p.vx, p.vz)
        val stridePhase = timeSec * (4.5f + speed * 0.92f) + p.id * 1.3f
        val legSwing = if (speed > 0.5f) sin(stridePhase) * 32f else 0f
        val kickLift = if (p.kickTimer > 0f) sin((p.kickTimer / 0.35f) * PI).toFloat() * 62f else 0f
        val forwardLean = (speed * 1.1f).coerceAtMost(14f)
        val bounceY = if (speed > 0.5f) abs(sin(stridePhase)) * 0.06f else 0f
        val yawDeg = Math.toDegrees(p.yaw.toDouble()).toFloat()

        // Team Kits (Home = Electric Purple & White, Away = Gold & Obsidian, GK = Emerald/Crimson)
        val (shirtR, shirtG, shirtB) = when {
            p.role == "GK" && p.team == 0 -> Triple(0.08f, 0.78f, 0.62f)
            p.role == "GK" && p.team == 1 -> Triple(0.92f, 0.20f, 0.28f)
            p.team == 0 -> Triple(0.50f, 0.25f, 0.92f)
            else -> Triple(0.96f, 0.64f, 0.10f)
        }
        val (shortR, shortG, shortB) = if (p.team == 0) Triple(0.96f, 0.97f, 1.0f) else Triple(0.10f, 0.11f, 0.15f)
        val (skinR, skinG, skinB) = when (p.id % 3) {
            0 -> Triple(0.92f, 0.74f, 0.60f)
            1 -> Triple(0.76f, 0.55f, 0.40f)
            else -> Triple(0.42f, 0.28f, 0.20f)
        }
        val (hairR, hairG, hairB) = if (p.cardId == "haaland" || p.cardId == "debruyne") {
            Triple(0.86f, 0.72f, 0.38f)
        } else {
            Triple(0.10f, 0.08f, 0.07f)
        }

        // Torso (smooth rounded cylinder + chest collar + shoulders)
        drawAthletePart(cylinderMesh, p.x, 1.24f + bounceY, p.z, yawDeg, forwardLean, 0f, 0f, 0.28f, 0.66f, 0.19f, shirtR, shirtG, shirtB)
        // Rounded shoulders
        drawAthletePart(sphereMesh, p.x, 1.52f + bounceY, p.z, yawDeg, forwardLean, -0.27f, 0f, 0.11f, 0.11f, 0.11f, shirtR, shirtG, shirtB)
        drawAthletePart(sphereMesh, p.x, 1.52f + bounceY, p.z, yawDeg, forwardLean, 0.27f, 0f, 0.11f, 0.11f, 0.11f, shirtR, shirtG, shirtB)

        // Pelvis / Shorts (smooth cylinder + hip spheres)
        drawAthletePart(cylinderMesh, p.x, 0.84f + bounceY, p.z, yawDeg, forwardLean * 0.5f, 0f, 0f, 0.25f, 0.26f, 0.18f, shortR, shortG, shortB)

        // Neck & Smooth Spherical Head + Hair Cap
        drawAthletePart(cylinderMesh, p.x, 1.62f + bounceY, p.z, yawDeg, forwardLean, 0f, 0f, 0.08f, 0.14f, 0.08f, skinR, skinG, skinB)
        drawAthletePart(sphereMesh, p.x, 1.82f + bounceY, p.z, yawDeg, forwardLean, 0f, 0f, 0.19f, 0.21f, 0.19f, skinR, skinG, skinB)
        drawAthletePart(sphereMesh, p.x, 1.90f + bounceY, p.z, yawDeg, forwardLean, 0f, -0.02f, 0.195f, 0.16f, 0.195f, hairR, hairG, hairB)

        // Smooth Cylindrical Arms (sleeves + skin forearms + GK gloves if GK)
        drawAthleteLimb(p.x, 1.50f + bounceY, p.z, yawDeg, -0.31f, -legSwing * 0.7f + forwardLean, 0.075f, 0.24f, shirtR, shirtG, shirtB, 0f)
        drawAthleteLimb(p.x, 1.50f + bounceY, p.z, yawDeg, -0.31f, -legSwing * 0.7f + forwardLean, 0.065f, 0.26f, skinR, skinG, skinB, -0.24f)

        drawAthleteLimb(p.x, 1.50f + bounceY, p.z, yawDeg, 0.31f, legSwing * 0.7f + forwardLean, 0.075f, 0.24f, shirtR, shirtG, shirtB, 0f)
        drawAthleteLimb(p.x, 1.50f + bounceY, p.z, yawDeg, 0.31f, legSwing * 0.7f + forwardLean, 0.065f, 0.26f, skinR, skinG, skinB, -0.24f)

        // Smooth Cylindrical Legs (thigh shorts + socks + football cleats!)
        // Left Leg
        drawAthleteLimb(p.x, 0.74f + bounceY, p.z, yawDeg, -0.13f, legSwing, 0.095f, 0.30f, shortR, shortG, shortB, 0f)
        drawAthleteLimb(p.x, 0.74f + bounceY, p.z, yawDeg, -0.13f, legSwing, 0.075f, 0.34f, shirtR, shirtG, shirtB, -0.30f)
        drawAthleteBoot(p.x, 0.74f + bounceY, p.z, yawDeg, -0.13f, legSwing, -0.66f, 0.10f, 0.10f, 0.12f)

        // Right Leg (kicking leg)
        drawAthleteLimb(p.x, 0.74f + bounceY, p.z, yawDeg, 0.13f, -legSwing + kickLift, 0.095f, 0.30f, shortR, shortG, shortB, 0f)
        drawAthleteLimb(p.x, 0.74f + bounceY, p.z, yawDeg, 0.13f, -legSwing + kickLift, 0.075f, 0.34f, shirtR, shirtG, shirtB, -0.30f)
        drawAthleteBoot(p.x, 0.74f + bounceY, p.z, yawDeg, 0.13f, -legSwing + kickLift, -0.66f, 0.98f, 0.98f, 1.0f)
    }

    private fun drawAthletePart(
        mesh: MeshData,
        px: Float,
        py: Float,
        pz: Float,
        yawDeg: Float,
        leanDeg: Float,
        localX: Float,
        localZ: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        r: Float,
        g: Float,
        b: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, px, py, pz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, leanDeg, 1f, 0f, 0f)
        if (localX != 0f || localZ != 0f) Matrix.translateM(modelMatrix, 0, localX, 0f, localZ)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMeshColored(mesh, r, g, b, 1f, 0f)
    }

    private fun drawAthleteLimb(
        px: Float,
        pivotY: Float,
        pz: Float,
        yawDeg: Float,
        localX: Float,
        swingDeg: Float,
        radius: Float,
        length: Float,
        r: Float,
        g: Float,
        b: Float,
        offsetY: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, px, pivotY, pz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, localX, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, swingDeg, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, 0f, offsetY - length * 0.5f, 0f)
        Matrix.scaleM(modelMatrix, 0, radius, length, radius)
        drawMeshColored(cylinderMesh, r, g, b, 1f, 0f)
    }

    private fun drawAthleteBoot(
        px: Float,
        pivotY: Float,
        pz: Float,
        yawDeg: Float,
        localX: Float,
        swingDeg: Float,
        offsetY: Float,
        r: Float,
        g: Float,
        b: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, px, pivotY, pz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.translateM(modelMatrix, 0, localX, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, swingDeg, 1f, 0f, 0f)
        Matrix.translateM(modelMatrix, 0, 0f, offsetY, 0.05f)
        Matrix.scaleM(modelMatrix, 0, 0.09f, 0.07f, 0.16f)
        drawMeshColored(sphereMesh, r, g, b, 1f, 0f)
    }

    private fun drawBall(state: MatchState, dt: Float) {
        val b = state.ball
        ballSpinX += b.vz * dt * 120f
        ballSpinZ -= b.vx * dt * 120f

        GLES30.glUseProgram(stdProgram)
        val shadowScale = (0.50f - b.y * 0.035f).coerceIn(0.20f, 0.50f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, b.x, 0.03f, b.z)
        Matrix.scaleM(modelMatrix, 0, shadowScale, 1f, shadowScale)
        drawMeshColored(discMesh, 0f, 0f, 0f, 0.45f, 0f)

        GLES30.glUseProgram(ballProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, b.x, b.y, b.z)
        Matrix.rotateM(modelMatrix, 0, ballSpinX, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, ballSpinZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, PitchConstants.BALL_RADIUS, PitchConstants.BALL_RADIUS, PitchConstants.BALL_RADIUS)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(ballProgram, "uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(ballProgram, "uModelMatrix"), 1, false, modelMatrix, 0)
        drawMesh(sphereMesh)
    }

    private fun drawGoalConfetti(scorerTeam: Int) {
        GLES30.glUseProgram(stdProgram)
        val goalX = if (scorerTeam == 0) PitchConstants.HALF_X else -PitchConstants.HALF_X
        for (i in 0 until 24) {
            val angle = i * 0.65f + timeSec * 2.5f
            val radius = 1.5f + (i % 5) * 1.1f
            val cx = goalX + cos(angle) * radius * 0.6f
            val cy = 1.8f + abs(sin(timeSec * 3.5f + i)) * 5.2f
            val cz = sin(angle) * radius
            val isPurple = i % 3 == 0
            val isGold = i % 3 == 1
            val r = if (isPurple) 0.65f else if (isGold) 1.0f else 0.98f
            val g = if (isPurple) 0.30f else if (isGold) 0.80f else 0.98f
            val b = if (isPurple) 0.98f else if (isGold) 0.15f else 1.0f
            drawBox(cx, cy, cz, 0.30f, 0.30f, 0.12f, r, g, b, 0.95f, 0.75f)
        }
    }

    private fun drawBox(
        x: Float,
        y: Float,
        z: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        r: Float,
        g: Float,
        b: Float,
        a: Float,
        emissive: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMeshColored(boxMesh, r, g, b, a, emissive)
    }

    private fun drawCylinder(
        x: Float,
        y: Float,
        z: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        r: Float,
        g: Float,
        b: Float,
        a: Float,
        emissive: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMeshColored(cylinderMesh, r, g, b, a, emissive)
    }

    private fun drawMeshColored(mesh: MeshData, r: Float, g: Float, b: Float, a: Float, emissive: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(stdProgram, "uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(stdProgram, "uModelMatrix"), 1, false, modelMatrix, 0)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(stdProgram, "uColor"), r, g, b, a)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(stdProgram, "uEmissive"), emissive)
        drawMesh(mesh)
    }

    private fun drawMesh(mesh: MeshData) {
        val stride = 6 * 4
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, mesh.vbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun uploadMesh(data: FloatArray): MeshData {
        val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data)
        buffer.position(0)

        val vbos = IntArray(1)
        GLES30.glGenBuffers(1, vbos, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buffer, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        return MeshData(vbos[0], data.size / 6)
    }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        return shader
    }

    private fun buildPitchQuadVertices(hx: Float, hz: Float): FloatArray = floatArrayOf(
        -hx, 0f, -hz, 0f, 1f, 0f,
        -hx, 0f, hz, 0f, 1f, 0f,
        hx, 0f, hz, 0f, 1f, 0f,
        -hx, 0f, -hz, 0f, 1f, 0f,
        hx, 0f, hz, 0f, 1f, 0f,
        hx, 0f, -hz, 0f, 1f, 0f,
    )

    private fun buildDiscVertices(segments: Int): FloatArray {
        val out = FloatArray(segments * 3 * 6)
        var idx = 0
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            val verts = listOf(
                Triple(0f, 0f, 0f),
                Triple(cos(a0), 0f, sin(a0)),
                Triple(cos(a1), 0f, sin(a1)),
            )
            for ((vx, vy, vz) in verts) {
                out[idx++] = vx; out[idx++] = vy; out[idx++] = vz
                out[idx++] = 0f; out[idx++] = 1f; out[idx++] = 0f
            }
        }
        return out
    }

    private fun buildRingBandVertices(segments: Int, innerR: Float, outerR: Float): FloatArray {
        val out = FloatArray(segments * 6 * 6)
        var idx = 0
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val verts = listOf(
                Triple(c0 * innerR, 0f, s0 * innerR),
                Triple(c0 * outerR, 0f, s0 * outerR),
                Triple(c1 * outerR, 0f, s1 * outerR),
                Triple(c0 * innerR, 0f, s0 * innerR),
                Triple(c1 * outerR, 0f, s1 * outerR),
                Triple(c1 * innerR, 0f, s1 * innerR),
            )
            for ((vx, vy, vz) in verts) {
                out[idx++] = vx; out[idx++] = vy; out[idx++] = vz
                out[idx++] = 0f; out[idx++] = 1f; out[idx++] = 0f
            }
        }
        return out
    }

    private fun buildCylinderVertices(segments: Int): FloatArray {
        val list = ArrayList<Float>(segments * 12 * 6)
        val halfH = 0.5f
        for (i in 0 until segments) {
            val a0 = (i * 2.0 * PI / segments).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segments).toFloat()
            val x0 = cos(a0); val z0 = sin(a0)
            val x1 = cos(a1); val z1 = sin(a1)

            fun push(vx: Float, vy: Float, vz: Float, nx: Float, ny: Float, nz: Float) {
                list.add(vx); list.add(vy); list.add(vz)
                list.add(nx); list.add(ny); list.add(nz)
            }

            // Side wall
            push(x0, -halfH, z0, x0, 0f, z0)
            push(x0, halfH, z0, x0, 0f, z0)
            push(x1, halfH, z1, x1, 0f, z1)

            push(x0, -halfH, z0, x0, 0f, z0)
            push(x1, halfH, z1, x1, 0f, z1)
            push(x1, -halfH, z1, x1, 0f, z1)

            // Top cap
            push(0f, halfH, 0f, 0f, 1f, 0f)
            push(x0, halfH, z0, 0f, 1f, 0f)
            push(x1, halfH, z1, 0f, 1f, 0f)

            // Bottom cap
            push(0f, -halfH, 0f, 0f, -1f, 0f)
            push(x1, -halfH, z1, 0f, -1f, 0f)
            push(x0, -halfH, z0, 0f, -1f, 0f)
        }
        return list.toFloatArray()
    }

    private fun buildSphereVertices(stacks: Int, slices: Int): FloatArray {
        val list = ArrayList<Float>(stacks * slices * 6 * 6)
        for (i in 0 until stacks) {
            val lat0 = (PI * (-0.5 + i.toDouble() / stacks)).toFloat()
            val lat1 = (PI * (-0.5 + (i + 1).toDouble() / stacks)).toFloat()
            for (j in 0 until slices) {
                val lon0 = (2.0 * PI * j.toDouble() / slices).toFloat()
                val lon1 = (2.0 * PI * (j + 1).toDouble() / slices).toFloat()

                fun addVertex(lat: Float, lon: Float) {
                    val x = cos(lat) * cos(lon)
                    val y = sin(lat)
                    val z = cos(lat) * sin(lon)
                    list.add(x); list.add(y); list.add(z)
                    list.add(x); list.add(y); list.add(z)
                }

                addVertex(lat0, lon0); addVertex(lat1, lon0); addVertex(lat1, lon1)
                addVertex(lat0, lon0); addVertex(lat1, lon1); addVertex(lat0, lon1)
            }
        }
        return list.toFloatArray()
    }

    private fun buildCubeVertices(): FloatArray {
        val p = 0.5f
        val faces = listOf(
            listOf(Triple(-p, -p, p), Triple(p, -p, p), Triple(p, p, p), Triple(-p, p, p)) to Triple(0f, 0f, 1f),
            listOf(Triple(p, -p, -p), Triple(-p, -p, -p), Triple(-p, p, -p), Triple(p, p, -p)) to Triple(0f, 0f, -1f),
            listOf(Triple(-p, p, p), Triple(p, p, p), Triple(p, p, -p), Triple(-p, p, -p)) to Triple(0f, 1f, 0f),
            listOf(Triple(-p, -p, -p), Triple(p, -p, -p), Triple(p, -p, p), Triple(-p, -p, p)) to Triple(0f, -1f, 0f),
            listOf(Triple(p, -p, p), Triple(p, -p, -p), Triple(p, p, -p), Triple(p, p, p)) to Triple(1f, 0f, 0f),
            listOf(Triple(-p, -p, -p), Triple(-p, -p, p), Triple(-p, p, p), Triple(-p, p, -p)) to Triple(-1f, 0f, 0f),
        )
        val out = FloatArray(6 * 6 * 6)
        var i = 0
        for ((q, n) in faces) {
            val order = listOf(q[0], q[1], q[2], q[0], q[2], q[3])
            for (v in order) {
                out[i++] = v.first; out[i++] = v.second; out[i++] = v.third
                out[i++] = n.first; out[i++] = n.second; out[i++] = n.third
            }
        }
        return out
    }
}
