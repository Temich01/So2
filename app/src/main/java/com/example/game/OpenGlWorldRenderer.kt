package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.WeaponGeometryStyle
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class OpenGlWorldRenderer(
    private val simulation: GameSimulation,
    private val onHudTick: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private lateinit var shader: OpenGlPrimitives.ShaderProgram
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val fpProjMatrix = FloatArray(16)
    private val fpViewMatrix = FloatArray(16)
    private val fpVpMatrix = FloatArray(16)

    private var lastFrameNs = System.nanoTime()
    private var lastHudEmitMs = 0L
    private var aspect = 1.6f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        shader = OpenGlPrimitives.ShaderProgram()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / max(1, height).toFloat()
        Matrix.perspectiveM(fpProjMatrix, 0, 58f, aspect, 0.05f, 10f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs

        // Step physics, AI, and networking
        simulation.step(dt)

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastHudEmitMs >= 50L) {
            lastHudEmitMs = nowMs
            onHudTick(simulation.buildHudSnapshot())
        }

        val p = simulation.localEntity
        val fov = if (p.isScoped) 28f else 68f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.1f, 140f)

        // Sky clear color from current map
        val skyRgb = simulation.map.id.skyBottomColor
        val sr = ((skyRgb shr 16) and 0xFF) / 255f
        val sg = ((skyRgb shr 8) and 0xFF) / 255f
        val sb = (skyRgb and 0xFF) / 255f
        GLES20.glClearColor(sr, sg, sb, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        shader.beginFrame()

        // Camera View
        val camX = p.x
        val camY = p.y + p.eyeHeight() + sin(p.walkBobPhase) * (if (hypot(p.vx, p.vz) > 0.5f) 0.03f else 0f)
        val camZ = p.z

        val effYaw = p.yaw + p.recoilKickYaw * 0.45f
        val effPitch = (p.pitch + p.recoilKickPitch * 0.55f).coerceIn(-80f, 80f)
        val yawRad = Math.toRadians(effYaw.toDouble())
        val pitchRad = Math.toRadians(effPitch.toDouble())

        val lookDx = (-sin(yawRad) * cos(pitchRad)).toFloat()
        val lookDy = sin(pitchRad).toFloat()
        val lookDz = (cos(yawRad) * cos(pitchRad)).toFloat()

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            camX + lookDx, camY + lookDy, camZ + lookDz,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 1. Floor
        val map = simulation.map
        val size = map.halfSize * 2f
        shader.drawBox(
            vpMatrix, null,
            0f, -0.1f, 0f,
            size, 0.2f, size,
            map.id.floorColor, map.id.trimColor, map.id.floorColor,
            checkerScale = 0.5f
        )

        // 2. Map Architecture & Crates
        for (b in map.boxes) {
            val checker = when (b.material) {
                MaterialKind.CRATE -> 1.6f
                MaterialKind.WALL -> 0.4f
                MaterialKind.METAL_CONTAINER -> 0.8f
                else -> 0f
            }
            val emissive = if (b.material == MaterialKind.SITE_MARKER) 0.25f else 0f
            shader.drawBox(
                vpMatrix, null,
                b.centerX, b.centerY, b.centerZ,
                b.width, b.height, b.depth,
                b.colorRgb, b.colorRgb, b.colorRgb,
                checkerScale = checker,
                emissive = emissive
            )
        }

        // 3. Bomb C4 (Dropped or Planted)
        if (simulation.bombState == BombState.PLANTED || simulation.bombState == BombState.DROPPED) {
            val bombMat = FloatArray(16)
            Matrix.setIdentityM(bombMat, 0)
            Matrix.translateM(bombMat, 0, simulation.bombX, 0.06f, simulation.bombZ)
            val blink = if (simulation.bombState == BombState.PLANTED && (nowMs / 350L) % 2L == 0L) 1 else 0
            shader.drawBox(
                vpMatrix, bombMat, 0f, 0f, 0f, 0.28f, 0.11f, 0.20f, 0x3D4635
            )
            shader.drawBox(
                vpMatrix, bombMat, 0.04f, 0.065f, 0f, 0.06f, 0.02f, 0.06f,
                if (blink == 1) 0xFF1744 else 0x550000,
                emissive = if (blink == 1) 1.0f else 0f
            )
        }

        // 4. Remote Players & Bots
        for (entity in simulation.entities) {
            if (entity.isLocal || !entity.alive) continue
            OpenGlPrimitives.drawPlayerCharacter(shader, vpMatrix, entity, nowMs)
        }

        // 5. Bullet Tracers
        for (tr in simulation.tracers) {
            val mx = (tr.x1 + tr.x2) * 0.5f
            val my = (tr.y1 + tr.y2) * 0.5f
            val mz = (tr.z1 + tr.z2) * 0.5f
            val dx = tr.x2 - tr.x1
            val dy = tr.y2 - tr.y1
            val dz = tr.z2 - tr.z1
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f)
            val yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val pitch = -Math.toDegrees(asin((dy / len).coerceIn(-1f, 1f).toDouble())).toFloat()
            shader.drawBox(
                vpMatrix, null,
                mx, my, mz,
                0.025f, 0.025f, len,
                tr.colorRgb, tr.colorRgb, tr.colorRgb,
                emissive = 1.0f,
                rotY = yaw, rotX = pitch
            )
        }

        // 6. First-Person Viewmodel (hide if scoped in AWM)
        if (p.alive && !p.isScoped) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            Matrix.setLookAtM(fpViewMatrix, 0, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 0f)
            Matrix.multiplyMM(fpVpMatrix, 0, fpProjMatrix, 0, fpViewMatrix, 0)

            val bobX = sin(p.walkBobPhase) * 0.012f
            val bobY = abs(cos(p.walkBobPhase)) * 0.014f
            val recoilZ = -p.recoilKickPitch * 0.015f
            val reloadDrop = if (p.isReloading) -0.18f else 0f
            val inspectRot = if (nowMs < p.inspectUntilMs) {
                sin(((p.inspectUntilMs - nowMs) / 1800f) * PI).toFloat() * 48f
            } else 0f

            val vmMat = FloatArray(16)
            Matrix.setIdentityM(vmMat, 0)
            // Position weapon in lower right of screen facing forward (+Z)
            Matrix.translateM(vmMat, 0, 0.22f + bobX, -0.22f - bobY + reloadDrop, 0.42f + recoilZ)
            Matrix.rotateM(vmMat, 0, -4f + inspectRot, 0f, 1f, 0f)
            Matrix.rotateM(vmMat, 0, p.recoilKickPitch * 2.2f, 1f, 0f, 0f)

            // Draw stylized tactical glove / forearm
            val gloveCol = if (p.team == com.example.model.TeamSide.CT) 0x212B38 else 0x3E2C22
            shader.drawBox(fpVpMatrix, vmMat, -0.02f, -0.09f, -0.16f, 0.08f, 0.08f, 0.24f, gloveCol)

            if (p.isPlantingOrDefusingView()) {
                OpenGlPrimitives.drawWeaponModel(shader, fpVpMatrix, vmMat, WeaponGeometryStyle.C4_BOMB, p.currentSkin())
            } else {
                val def = p.currentWeaponDef()
                OpenGlPrimitives.drawWeaponModel(shader, fpVpMatrix, vmMat, def.geometryStyle, p.currentSkin())
                // Muzzle Flash
                if (nowMs < p.muzzleFlashUntilMs && p.activeSlot != 2) {
                    shader.drawBox(
                        fpVpMatrix, vmMat,
                        0f, 0.02f, 0.78f,
                        0.09f, 0.09f, 0.09f,
                        0xFFD54F, 0xFF6D00, 0xFFFFFF,
                        emissive = 1.0f,
                        rotZ = (nowMs % 90).toFloat()
                    )
                }
            }
        }
    }

    private fun CombatEntity.isPlantingOrDefusingView(): Boolean {
        return plantProgress > 0.01f || defuseProgress > 0.01f
    }
}
