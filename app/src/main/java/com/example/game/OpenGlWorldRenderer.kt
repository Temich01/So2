package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.TeamSide
import com.example.model.WeaponGeometryStyle
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class OpenGlWorldRenderer(
    private val simulation: GameSimulation,
    private val onHudTick: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private lateinit var shader: OpenGlPrimitives.ShaderProgram
    private val textures = OpenGlTexturePack()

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
        textures.initAll()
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

        simulation.step(dt)

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastHudEmitMs >= 50L) {
            lastHudEmitMs = nowMs
            onHudTick(simulation.buildHudSnapshot())
        }

        val p = simulation.localEntity
        val isSpectating = simulation.isLocalSpectating()
        val specTarget = if (isSpectating) simulation.getSpectatedEntity() else null
        val viewEntity = if (!isSpectating) p else specTarget

        val isScoped = viewEntity?.isScoped == true &&
            (!isSpectating || simulation.spectatorMode == SpectatorCameraMode.FIRST_PERSON)
        val fov = if (isScoped) 28f else 68f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.1f, 180f)

        val fogRgb = simulation.map.id.skyBottomColor
        val skyTopRgb = simulation.map.id.skyTopColor
        val sr = ((fogRgb shr 16) and 0xFF) / 255f
        val sg = ((fogRgb shr 8) and 0xFF) / 255f
        val sb = (fogRgb and 0xFF) / 255f
        GLES20.glClearColor(sr, sg, sb, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val camX: Float
        val camY: Float
        val camZ: Float
        val lookDx: Float
        val lookDy: Float
        val lookDz: Float
        var hiddenEntityId: String? = if (!isSpectating) p.id else null

        if (!isSpectating) {
            camX = p.x
            camY = p.y + p.eyeHeight() + sin(p.walkBobPhase) * (if (hypot(p.vx, p.vz) > 0.5f) 0.03f else 0f)
            camZ = p.z
            val effYaw = p.yaw + p.recoilKickYaw * 0.45f
            val effPitch = (p.pitch + p.recoilKickPitch * 0.55f).coerceIn(-80f, 80f)
            val yawRad = Math.toRadians(effYaw.toDouble())
            val pitchRad = Math.toRadians(effPitch.toDouble())
            lookDx = (-sin(yawRad) * cos(pitchRad)).toFloat()
            lookDy = sin(pitchRad).toFloat()
            lookDz = (cos(yawRad) * cos(pitchRad)).toFloat()
        } else if (specTarget != null && simulation.spectatorMode == SpectatorCameraMode.FIRST_PERSON) {
            hiddenEntityId = specTarget.id
            camX = specTarget.x
            camY = specTarget.y + specTarget.eyeHeight() + sin(specTarget.walkBobPhase) * (if (hypot(specTarget.vx, specTarget.vz) > 0.5f) 0.025f else 0f)
            camZ = specTarget.z
            val yawRad = Math.toRadians((specTarget.yaw + specTarget.recoilKickYaw * 0.4f).toDouble())
            val pitchRad = Math.toRadians((specTarget.pitch + specTarget.recoilKickPitch * 0.5f).coerceIn(-80f, 80f).toDouble())
            lookDx = (-sin(yawRad) * cos(pitchRad)).toFloat()
            lookDy = sin(pitchRad).toFloat()
            lookDz = (cos(yawRad) * cos(pitchRad)).toFloat()
        } else if (specTarget != null && simulation.spectatorMode == SpectatorCameraMode.THIRD_PERSON) {
            hiddenEntityId = null
            val targetX = specTarget.x
            val targetY = specTarget.y + 1.45f
            val targetZ = specTarget.z
            val orbitYaw = Math.toRadians((specTarget.yaw + simulation.orbitYawOffset).toDouble())
            val orbitPitch = Math.toRadians(simulation.orbitPitchOffset.toDouble())
            val backDx = (-sin(orbitYaw) * cos(orbitPitch)).toFloat()
            val backDy = sin(orbitPitch).toFloat()
            val backDz = (cos(orbitYaw) * cos(orbitPitch)).toFloat()
            val dist = 3.2f
            camX = (targetX - backDx * dist).coerceIn(-simulation.map.halfSize + 0.8f, simulation.map.halfSize - 0.8f)
            camY = max(0.75f, targetY + backDy * dist)
            camZ = (targetZ - backDz * dist).coerceIn(-simulation.map.halfSize + 0.8f, simulation.map.halfSize - 0.8f)
            val vx = targetX - camX
            val vy = targetY - camY
            val vz = targetZ - camZ
            val vLen = max(0.01f, sqrt(vx * vx + vy * vy + vz * vz))
            lookDx = vx / vLen
            lookDy = vy / vLen
            lookDz = vz / vLen
        } else {
            hiddenEntityId = null
            camX = simulation.freeCamX
            camY = simulation.freeCamY
            camZ = simulation.freeCamZ
            val yawRad = Math.toRadians(simulation.freeCamYaw.toDouble())
            val pitchRad = Math.toRadians(simulation.freeCamPitch.toDouble())
            lookDx = (-sin(yawRad) * cos(pitchRad)).toFloat()
            lookDy = sin(pitchRad).toFloat()
            lookDz = (cos(yawRad) * cos(pitchRad)).toFloat()
        }

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            camX + lookDx, camY + lookDy, camZ + lookDz,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        shader.beginFrame(camX, camY, camZ, fogRgb, skyTopRgb, fogEnabled = true)

        // 0. Smooth Sky Dome with horizon haze & sun glow
        shader.drawSkyBox(vpMatrix, camX, camY, camZ)

        // 1. Textured Floor (world-space triplanar UVs — never stretches!)
        val map = simulation.map
        val size = map.halfSize * 2f
        shader.drawBox(
            vpMatrix, null,
            0f, -0.1f, 0f,
            size, 0.2f, size,
            0xFFFFFF,
            metallic = 0.04f,
            textureId = textures.floorFor(map.id),
            worldUvScale = 0.38f
        )

        // 2. Distant Skyline Silhouettes outside arena
        val wallTex = textures.wallFor(map.id)
        for (sb in map.skylineBoxes) {
            shader.drawBox(
                vpMatrix, null,
                sb.centerX, sb.centerY, sb.centerZ,
                sb.width, sb.height, sb.depth,
                sb.colorRgb,
                metallic = 0.05f,
                textureId = wallTex,
                worldUvScale = 0.18f,
                ambientOcclusion = false
            )
        }

        // 3. Textured Map Architecture, Crates, Containers & Soft Contact Shadows
        val crateTex = textures.get(TexKind.CRATE_WOOD)
        val containerTex = textures.get(TexKind.CONTAINER_STEEL)
        val padTex = textures.get(TexKind.SITE_PAD)

        for (b in map.boxes) {
            val isCrateOrMetal = b.material == MaterialKind.CRATE || b.material == MaterialKind.METAL_CONTAINER
            if (isCrateOrMetal && b.minY <= 0.1f) {
                // Soft ground contact shadow pad slightly wider than base
                shader.drawBox(
                    vpMatrix, null,
                    b.centerX + 0.14f, 0.008f, b.centerZ + 0.14f,
                    b.width + 0.34f, 0.014f, b.depth + 0.34f,
                    0x171A20,
                    metallic = 0f
                )
            }

            val texId = when (b.material) {
                MaterialKind.WALL, MaterialKind.PILLAR -> wallTex
                MaterialKind.CRATE -> crateTex
                MaterialKind.METAL_CONTAINER -> containerTex
                MaterialKind.SITE_MARKER -> padTex
            }
            val worldUv = when (b.material) {
                MaterialKind.WALL, MaterialKind.PILLAR -> 0.42f
                else -> 0f
            }
            val tint = if (b.material == MaterialKind.CRATE || b.material == MaterialKind.SITE_MARKER) 0xFFFFFF else b.colorRgb
            val metal = if (b.material == MaterialKind.METAL_CONTAINER) 0.42f else 0.06f
            val emissive = if (b.material == MaterialKind.SITE_MARKER) 0.10f else 0f

            shader.drawBox(
                vpMatrix, null,
                b.centerX, b.centerY, b.centerZ,
                b.width, b.height, b.depth,
                tint,
                metallic = metal,
                emissive = emissive,
                textureId = texId,
                uvTileX = 1f,
                uvTileY = 1f,
                worldUvScale = worldUv,
                ambientOcclusion = b.material != MaterialKind.SITE_MARKER
            )
        }

        // 4. Bomb C4 (Dropped or Planted)
        if (simulation.bombState == BombState.PLANTED || simulation.bombState == BombState.DROPPED) {
            val bombMat = FloatArray(16)
            Matrix.setIdentityM(bombMat, 0)
            Matrix.translateM(bombMat, 0, simulation.bombX, 0.06f, simulation.bombZ)
            val blink = if (simulation.bombState == BombState.PLANTED && (nowMs / 350L) % 2L == 0L) 1 else 0
            shader.drawBox(vpMatrix, bombMat, 0f, 0f, 0f, 0.28f, 0.11f, 0.20f, 0x3D4635)
            shader.drawBox(
                vpMatrix, bombMat, 0.04f, 0.065f, 0f, 0.06f, 0.02f, 0.06f,
                if (blink == 1) 0xFF1744 else 0x550000,
                emissive = if (blink == 1) 1.0f else 0f
            )
        }

        // 5. Players & Bots (skip only whichever player is currently in 1st-person POV)
        for (entity in simulation.entities) {
            if (!entity.alive || entity.team == TeamSide.SPECTATOR || entity.id == hiddenEntityId) continue
            OpenGlPrimitives.drawPlayerCharacter(shader, vpMatrix, entity, nowMs)
        }

        // 6. Bullet Tracers & Impact Sparks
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
                0.022f, 0.022f, len,
                tr.colorRgb, tr.colorRgb, tr.colorRgb,
                emissive = 1.0f,
                rotY = yaw, rotX = pitch
            )
        }
        for (sp in simulation.sparks) {
            shader.drawBox(
                vpMatrix, null,
                sp.x, sp.y, sp.z,
                0.11f, 0.11f, 0.11f,
                sp.colorRgb, sp.colorRgb, 0xFFFFFF,
                emissive = 1.0f,
                rotY = (nowMs % 90).toFloat(),
                rotX = 35f
            )
        }

        // 7. First-Person Viewmodel (shown for alive local player OR 1st-person spectator POV)
        val fpEntity = if (!isSpectating) p else if (simulation.spectatorMode == SpectatorCameraMode.FIRST_PERSON) specTarget else null
        if (fpEntity != null && fpEntity.alive && !fpEntity.isScoped) {
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            Matrix.setLookAtM(fpViewMatrix, 0, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 1f, 0f)
            Matrix.multiplyMM(fpVpMatrix, 0, fpProjMatrix, 0, fpViewMatrix, 0)
            shader.beginFrame(0f, 0f, 0f, fogRgb, skyTopRgb, fogEnabled = false)

            val bobX = sin(fpEntity.walkBobPhase) * 0.012f
            val bobY = abs(cos(fpEntity.walkBobPhase)) * 0.014f
            val recoilZ = -fpEntity.recoilKickPitch * 0.015f
            val reloadDrop = if (fpEntity.isReloading) -0.18f else 0f
            val inspectRot = if (nowMs < fpEntity.inspectUntilMs) {
                sin(((fpEntity.inspectUntilMs - nowMs) / 1800f) * PI).toFloat() * 48f
            } else 0f

            val vmMat = FloatArray(16)
            Matrix.setIdentityM(vmMat, 0)
            Matrix.translateM(vmMat, 0, -0.22f - bobX, -0.22f - bobY + reloadDrop, 0.44f + recoilZ)
            Matrix.rotateM(vmMat, 0, 5f + inspectRot, 0f, 1f, 0f)
            Matrix.rotateM(vmMat, 0, -fpEntity.recoilKickPitch * 2.2f, 1f, 0f, 0f)

            val gloveCol = if (fpEntity.team == TeamSide.CT) 0x212B38 else 0x3E2C22
            shader.drawBox(fpVpMatrix, vmMat, 0.02f, -0.09f, -0.16f, 0.08f, 0.08f, 0.24f, gloveCol)

            if (fpEntity.plantProgress > 0.01f || fpEntity.defuseProgress > 0.01f) {
                OpenGlPrimitives.drawWeaponModel(shader, fpVpMatrix, vmMat, WeaponGeometryStyle.C4_BOMB, fpEntity.currentSkin())
            } else {
                val def = fpEntity.currentWeaponDef()
                OpenGlPrimitives.drawWeaponModel(shader, fpVpMatrix, vmMat, def.geometryStyle, fpEntity.currentSkin())
                if (nowMs < fpEntity.muzzleFlashUntilMs && fpEntity.activeSlot != 2) {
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
}
