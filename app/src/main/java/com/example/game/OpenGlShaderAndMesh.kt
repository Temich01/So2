package com.example.game

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.model.SkinPattern
import com.example.model.TeamSide
import com.example.model.WeaponGeometryStyle
import com.example.model.WeaponSkin
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.sin

object OpenGlPrimitives {

    private const val VERTEX_SHADER = """
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        varying vec3 vNormalWorld;
        varying vec3 vLocalPos;
        varying vec3 vWorldPos;
        void main() {
            vec4 wp = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = wp.xyz;
            vLocalPos = aPosition;
            vNormalWorld = normalize(mat3(uModelMatrix) * aNormal);
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    private const val FRAGMENT_SHADER = """
        precision mediump float;
        uniform vec3 uColorPrimary;
        uniform vec3 uColorSecondary;
        uniform vec3 uColorAccent;
        uniform int uPatternMode;
        uniform float uMetallic;
        uniform float uEmissive;
        uniform float uCheckerScale;
        varying vec3 vNormalWorld;
        varying vec3 vLocalPos;
        varying vec3 vWorldPos;

        void main() {
            vec3 sunDir = normalize(vec3(0.45, 0.85, 0.35));
            float ndotl = max(dot(normalize(vNormalWorld), sunDir), 0.0);
            float hemi = 0.42 + 0.20 * vNormalWorld.y;
            float light = hemi + ndotl * 0.68;

            vec3 base = uColorPrimary;
            if (uCheckerScale > 0.0) {
                float cx = floor(vWorldPos.x * uCheckerScale);
                float cz = floor(vWorldPos.z * uCheckerScale);
                float cy = floor(vWorldPos.y * uCheckerScale);
                float modVal = mod(cx + cy + cz, 2.0);
                base = mix(uColorPrimary, uColorSecondary, modVal * 0.22);
            } else if (uPatternMode == 1) { // Carbon
                float weave = mod(floor(vLocalPos.x * 28.0) + floor(vLocalPos.y * 28.0), 2.0);
                base = mix(uColorPrimary, uColorSecondary, weave * 0.45);
            } else if (uPatternMode == 2) { // Dragon / Cyber / Neon
                float stripe = sin((vLocalPos.x + vLocalPos.y * 0.7) * 26.0);
                base = mix(uColorPrimary, uColorAccent, smoothstep(0.4, 0.85, stripe));
            } else if (uPatternMode == 3) { // Tiger / Camo
                float wave = sin(vLocalPos.x * 18.0 + sin(vLocalPos.z * 14.0));
                base = mix(uColorPrimary, uColorSecondary, step(0.15, wave));
            } else if (uPatternMode == 4) { // Gold
                float spec = pow(max(dot(normalize(vNormalWorld), normalize(vec3(0.3, 0.9, 0.5))), 0.0), 12.0);
                base = mix(uColorPrimary, uColorAccent, 0.35) + vec3(0.35, 0.28, 0.08) * spec;
            }

            vec3 lit = base * light + base * uEmissive;
            if (uMetallic > 0.1) {
                float rim = pow(1.0 - abs(vNormalWorld.z), 3.0) * uMetallic * 0.28;
                lit += uColorAccent * rim;
            }
            gl_FragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
        }
    """

    // Unit cube centered at (0,0,0) of size 1x1x1 (36 vertices * 6 floats: x,y,z,nx,ny,nz)
    private val CUBE_DATA = floatArrayOf(
        // Front (+Z)
        -0.5f,-0.5f, 0.5f,  0f, 0f, 1f,   0.5f,-0.5f, 0.5f,  0f, 0f, 1f,   0.5f, 0.5f, 0.5f,  0f, 0f, 1f,
        -0.5f,-0.5f, 0.5f,  0f, 0f, 1f,   0.5f, 0.5f, 0.5f,  0f, 0f, 1f,  -0.5f, 0.5f, 0.5f,  0f, 0f, 1f,
        // Back (-Z)
         0.5f,-0.5f,-0.5f,  0f, 0f,-1f,  -0.5f,-0.5f,-0.5f,  0f, 0f,-1f,  -0.5f, 0.5f,-0.5f,  0f, 0f,-1f,
         0.5f,-0.5f,-0.5f,  0f, 0f,-1f,  -0.5f, 0.5f,-0.5f,  0f, 0f,-1f,   0.5f, 0.5f,-0.5f,  0f, 0f,-1f,
        // Left (-X)
        -0.5f,-0.5f,-0.5f, -1f, 0f, 0f,  -0.5f,-0.5f, 0.5f, -1f, 0f, 0f,  -0.5f, 0.5f, 0.5f, -1f, 0f, 0f,
        -0.5f,-0.5f,-0.5f, -1f, 0f, 0f,  -0.5f, 0.5f, 0.5f, -1f, 0f, 0f,  -0.5f, 0.5f,-0.5f, -1f, 0f, 0f,
        // Right (+X)
         0.5f,-0.5f, 0.5f,  1f, 0f, 0f,   0.5f,-0.5f,-0.5f,  1f, 0f, 0f,   0.5f, 0.5f,-0.5f,  1f, 0f, 0f,
         0.5f,-0.5f, 0.5f,  1f, 0f, 0f,   0.5f, 0.5f,-0.5f,  1f, 0f, 0f,   0.5f, 0.5f, 0.5f,  1f, 0f, 0f,
        // Top (+Y)
        -0.5f, 0.5f, 0.5f,  0f, 1f, 0f,   0.5f, 0.5f, 0.5f,  0f, 1f, 0f,   0.5f, 0.5f,-0.5f,  0f, 1f, 0f,
        -0.5f, 0.5f, 0.5f,  0f, 1f, 0f,   0.5f, 0.5f,-0.5f,  0f, 1f, 0f,  -0.5f, 0.5f,-0.5f,  0f, 1f, 0f,
        // Bottom (-Y)
        -0.5f,-0.5f,-0.5f,  0f,-1f, 0f,   0.5f,-0.5f,-0.5f,  0f,-1f, 0f,   0.5f,-0.5f, 0.5f,  0f,-1f, 0f,
        -0.5f,-0.5f,-0.5f,  0f,-1f, 0f,   0.5f,-0.5f, 0.5f,  0f,-1f, 0f,  -0.5f,-0.5f, 0.5f,  0f,-1f, 0f
    )

    class ShaderProgram {
        val programId: Int
        val aPosition: Int
        val aNormal: Int
        val uMvpMatrix: Int
        val uModelMatrix: Int
        val uColorPrimary: Int
        val uColorSecondary: Int
        val uColorAccent: Int
        val uPatternMode: Int
        val uMetallic: Int
        val uEmissive: Int
        val uCheckerScale: Int
        val cubeBuffer: FloatBuffer

        private val modelMatrix = FloatArray(16)
        private val mvpMatrix = FloatArray(16)

        init {
            val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
            val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
            programId = GLES20.glCreateProgram().also {
                GLES20.glAttachShader(it, vs)
                GLES20.glAttachShader(it, fs)
                GLES20.glLinkProgram(it)
            }
            aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
            aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
            uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
            uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
            uColorPrimary = GLES20.glGetUniformLocation(programId, "uColorPrimary")
            uColorSecondary = GLES20.glGetUniformLocation(programId, "uColorSecondary")
            uColorAccent = GLES20.glGetUniformLocation(programId, "uColorAccent")
            uPatternMode = GLES20.glGetUniformLocation(programId, "uPatternMode")
            uMetallic = GLES20.glGetUniformLocation(programId, "uMetallic")
            uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
            uCheckerScale = GLES20.glGetUniformLocation(programId, "uCheckerScale")

            cubeBuffer = ByteBuffer.allocateDirect(CUBE_DATA.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(CUBE_DATA)
                    position(0)
                }
        }

        fun beginFrame() {
            GLES20.glUseProgram(programId)
            cubeBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPosition)
            GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 24, cubeBuffer)
            cubeBuffer.position(3)
            GLES20.glEnableVertexAttribArray(aNormal)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 24, cubeBuffer)
        }

        fun drawBox(
            vpMatrix: FloatArray,
            parentMatrix: FloatArray?,
            x: Float, y: Float, z: Float,
            sx: Float, sy: Float, sz: Float,
            rgbPrimary: Int,
            rgbSecondary: Int = rgbPrimary,
            rgbAccent: Int = rgbPrimary,
            patternMode: Int = 0,
            metallic: Float = 0f,
            emissive: Float = 0f,
            checkerScale: Float = 0f,
            rotX: Float = 0f,
            rotY: Float = 0f,
            rotZ: Float = 0f
        ) {
            Matrix.setIdentityM(modelMatrix, 0)
            if (parentMatrix != null) {
                val local = FloatArray(16)
                Matrix.setIdentityM(local, 0)
                Matrix.translateM(local, 0, x, y, z)
                if (rotY != 0f) Matrix.rotateM(local, 0, rotY, 0f, 1f, 0f)
                if (rotX != 0f) Matrix.rotateM(local, 0, rotX, 1f, 0f, 0f)
                if (rotZ != 0f) Matrix.rotateM(local, 0, rotZ, 0f, 0f, 1f)
                Matrix.scaleM(local, 0, sx, sy, sz)
                Matrix.multiplyMM(modelMatrix, 0, parentMatrix, 0, local, 0)
            } else {
                Matrix.translateM(modelMatrix, 0, x, y, z)
                if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
                if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
                if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
                Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            }

            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvpMatrix, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(uModelMatrix, 1, false, modelMatrix, 0)

            setRgb(uColorPrimary, rgbPrimary)
            setRgb(uColorSecondary, rgbSecondary)
            setRgb(uColorAccent, rgbAccent)
            GLES20.glUniform1i(uPatternMode, patternMode)
            GLES20.glUniform1f(uMetallic, metallic)
            GLES20.glUniform1f(uEmissive, emissive)
            GLES20.glUniform1f(uCheckerScale, checkerScale)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        }

        private fun setRgb(location: Int, rgb: Int) {
            val r = ((rgb shr 16) and 0xFF) / 255f
            val g = ((rgb shr 8) and 0xFF) / 255f
            val b = (rgb and 0xFF) / 255f
            GLES20.glUniform3f(location, r, g, b)
        }

        private fun compileShader(type: Int, src: String): Int {
            return GLES20.glCreateShader(type).also {
                GLES20.glShaderSource(it, src)
                GLES20.glCompileShader(it)
            }
        }
    }

    fun patternModeForSkin(skin: WeaponSkin): Int {
        return when (skin.pattern) {
            SkinPattern.MATTE -> 0
            SkinPattern.CARBON -> 1
            SkinPattern.DRAGON, SkinPattern.CYBER, SkinPattern.NEON, SkinPattern.GRADIENT -> 2
            SkinPattern.TIGER, SkinPattern.CAMO -> 3
            SkinPattern.GOLD -> 4
        }
    }

    /**
     * Draws a detailed multi-part 3D weapon aligned along +Z (barrel forward, +Y up).
     */
    fun drawWeaponModel(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        weaponTransform: FloatArray,
        style: WeaponGeometryStyle,
        skin: WeaponSkin
    ) {
        val pCol = skin.primaryColor
        val sCol = skin.secondaryColor
        val aCol = skin.accentColor
        val pMode = patternModeForSkin(skin)
        val metal = if (skin.pattern == SkinPattern.GOLD || skin.pattern == SkinPattern.CYBER) 0.9f else 0.45f
        val darkSteel = 0x1A1E26

        when (style) {
            WeaponGeometryStyle.AK_RIFLE -> {
                // Receiver
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0f, 0.05f, 0.06f, 0.085f, 0.38f, pCol, sCol, aCol, pMode, metal)
                // Dust cover top
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.048f, 0.03f, 0.052f, 0.025f, 0.32f, darkSteel, darkSteel, aCol, pMode, 0.6f)
                // Handguard
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.005f, 0.34f, 0.054f, 0.07f, 0.24f, sCol, pCol, aCol, pMode, 0.3f)
                // Gas tube + Barrel
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.025f, 0.45f, 0.024f, 0.024f, 0.36f, darkSteel, darkSteel, aCol, 0, 0.7f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.004f, 0.56f, 0.022f, 0.022f, 0.40f, darkSteel, darkSteel, aCol, 0, 0.8f)
                // Front sight
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.03f, 0.70f, 0.015f, 0.045f, 0.02f, darkSteel)
                // Curved AK Banana Magazine
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.10f, 0.14f, 0.036f, 0.14f, 0.07f, aCol, sCol, aCol, pMode, 0.4f, rotX = 14f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.20f, 0.18f, 0.035f, 0.10f, 0.068f, aCol, sCol, aCol, pMode, 0.4f, rotX = 28f)
                // Grip & Stock
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.09f, -0.05f, 0.04f, 0.13f, 0.055f, sCol, darkSteel, aCol, 0, rotX = -18f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.02f, -0.24f, 0.048f, 0.095f, 0.28f, sCol, pCol, aCol, pMode, 0.2f, rotX = 4f)
            }

            WeaponGeometryStyle.M4_RIFLE, WeaponGeometryStyle.FAMAS_RIFLE -> {
                // Upper + Lower Receiver
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0f, 0.05f, 0.062f, 0.09f, 0.36f, pCol, sCol, aCol, pMode, metal)
                // Quad-Rail Handguard
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.008f, 0.34f, 0.058f, 0.068f, 0.28f, sCol, pCol, aCol, pMode, 0.5f)
                // Tactical Suppressor / Barrel
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.01f, 0.62f, 0.042f, 0.042f, 0.30f, darkSteel, aCol, aCol, pMode, 0.7f)
                // Holographic Optic on Picatinny Rail
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.072f, 0.06f, 0.044f, 0.046f, 0.11f, darkSteel, aCol, aCol, 0, 0.6f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.074f, 0.06f, 0.012f, 0.012f, 0.02f, aCol, aCol, aCol, 0, 0f, emissive = 0.8f)
                // Straight Magazine
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.13f, 0.13f, 0.036f, 0.18f, 0.075f, aCol, darkSteel, aCol, pMode, 0.4f, rotX = 8f)
                // Grip & Tactical Crane Stock
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.09f, -0.04f, 0.038f, 0.12f, 0.05f, darkSteel, sCol, aCol, 0, rotX = -20f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.0f, -0.25f, 0.052f, 0.10f, 0.26f, pCol, sCol, aCol, pMode, 0.3f)
            }

            WeaponGeometryStyle.AWM_SNIPER -> {
                // Heavy Chassis
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.005f, 0.08f, 0.065f, 0.09f, 0.52f, pCol, sCol, aCol, pMode, metal)
                // Long Sniper Barrel + Muzzle Brake
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.025f, 0.56f, 0.026f, 0.026f, 0.55f, darkSteel, darkSteel, aCol, 0, 0.85f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.025f, 0.85f, 0.04f, 0.036f, 0.08f, aCol, darkSteel, aCol, 0, 0.8f)
                // Sniper Scope Tube + Front Bell
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.085f, 0.12f, 0.038f, 0.038f, 0.32f, darkSteel, aCol, aCol, 0, 0.75f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.085f, 0.28f, 0.052f, 0.052f, 0.09f, aCol, darkSteel, aCol, pMode, 0.7f)
                // Stock & Magazine
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.015f, -0.26f, 0.052f, 0.11f, 0.28f, pCol, sCol, aCol, pMode, 0.3f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.09f, 0.14f, 0.038f, 0.10f, 0.085f, darkSteel)
            }

            WeaponGeometryStyle.P90_SMG, WeaponGeometryStyle.UMP_SMG -> {
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0f, 0.08f, 0.065f, 0.11f, 0.40f, pCol, sCol, aCol, pMode, metal)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.068f, 0.12f, 0.048f, 0.035f, 0.26f, aCol, sCol, aCol, pMode, 0.5f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.01f, 0.33f, 0.028f, 0.028f, 0.16f, darkSteel, darkSteel, aCol, 0, 0.7f)
                if (style == WeaponGeometryStyle.UMP_SMG) {
                    shader.drawBox(vpMatrix, weaponTransform, 0f, -0.14f, 0.16f, 0.032f, 0.19f, 0.048f, darkSteel)
                }
            }

            WeaponGeometryStyle.DEAGLE_PISTOL, WeaponGeometryStyle.USP_PISTOL, WeaponGeometryStyle.GLOCK_PISTOL -> {
                // Slide
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.025f, 0.10f, 0.042f, 0.048f, 0.24f, pCol, sCol, aCol, pMode, metal)
                // Frame
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.008f, 0.08f, 0.038f, 0.026f, 0.20f, sCol, darkSteel, aCol, pMode, 0.4f)
                // Grip
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.075f, 0.0f, 0.036f, 0.12f, 0.056f, sCol, darkSteel, aCol, 0, rotX = -16f)
                if (style == WeaponGeometryStyle.USP_PISTOL) {
                    // Suppressor
                    shader.drawBox(vpMatrix, weaponTransform, 0f, 0.022f, 0.30f, 0.034f, 0.034f, 0.18f, darkSteel, aCol, aCol, pMode, 0.7f)
                }
            }

            WeaponGeometryStyle.COMBAT_KNIFE, WeaponGeometryStyle.KARAMBIT_KNIFE,
            WeaponGeometryStyle.BUTTERFLY_KNIFE, WeaponGeometryStyle.BAYONET_KNIFE -> {
                // Handle
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0f, 0.0f, 0.032f, 0.042f, 0.14f, sCol, darkSteel, aCol, pMode, 0.4f)
                // Guard
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.01f, 0.08f, 0.045f, 0.07f, 0.02f, darkSteel)
                // Blade
                val bladeAngle = if (style == WeaponGeometryStyle.KARAMBIT_KNIFE) 26f else 0f
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.015f, 0.22f, 0.012f, 0.048f, 0.24f, pCol, aCol, aCol, pMode, 0.95f, rotX = bladeAngle)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.025f, 0.34f, 0.01f, 0.025f, 0.06f, aCol, pCol, aCol, pMode, 1.0f, rotX = bladeAngle + 12f)
            }

            WeaponGeometryStyle.C4_BOMB -> {
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0f, 0f, 0.22f, 0.09f, 0.16f, 0x3E4637)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.055f, 0f, 0.14f, 0.02f, 0.10f, 0x1A1E26)
                shader.drawBox(vpMatrix, weaponTransform, 0.04f, 0.068f, -0.02f, 0.03f, 0.015f, 0.03f, 0xFF1744, 0xFF1744, 0xFF1744, 0, 0f, emissive = 0.9f)
            }
        }
    }

    fun drawPlayerCharacter(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        entity: CombatEntity,
        nowMs: Long
    ) {
        val isCt = entity.team == TeamSide.CT
        val uniformRgb = if (isCt) 0x283E56 else 0x5B4636
        val armorRgb = if (isCt) 0x1C2833 else 0x4A2525
        val accentRgb = if (isCt) 0x00E5FF else 0xFF5252
        val hurtFlash = if (nowMs < entity.hurtFlashUntilMs) 0.5f else 0f

        val root = FloatArray(16)
        Matrix.setIdentityM(root, 0)
        Matrix.translateM(root, 0, entity.x, entity.y, entity.z)
        Matrix.rotateM(root, 0, entity.yaw, 0f, 1f, 0f)

        val crouchOffset = if (entity.isCrouching) -0.35f else 0f
        val walkSwing = sin(entity.walkBobPhase) * 24f

        // Legs
        shader.drawBox(vpMatrix, root, -0.14f, 0.38f + crouchOffset * 0.4f, 0f, 0.18f, 0.72f, 0.20f, uniformRgb, armorRgb, accentRgb, emissive = hurtFlash, rotX = walkSwing)
        shader.drawBox(vpMatrix, root, 0.14f, 0.38f + crouchOffset * 0.4f, 0f, 0.18f, 0.72f, 0.20f, uniformRgb, armorRgb, accentRgb, emissive = hurtFlash, rotX = -walkSwing)

        // Torso + Tactical Vest
        shader.drawBox(vpMatrix, root, 0f, 1.06f + crouchOffset, 0f, 0.48f, 0.64f, 0.28f, armorRgb, uniformRgb, accentRgb, emissive = hurtFlash)
        // Team stripe on chest/shoulders
        shader.drawBox(vpMatrix, root, 0f, 1.24f + crouchOffset, 0f, 0.54f, 0.12f, 0.30f, uniformRgb, armorRgb, accentRgb, emissive = hurtFlash)

        // Head / Helmet / Visor
        val headRgb = if (isCt) 0x222D38 else 0x2B211E
        shader.drawBox(vpMatrix, root, 0f, 1.56f + crouchOffset, 0f, 0.28f, 0.30f, 0.28f, headRgb, headRgb, accentRgb, emissive = hurtFlash)
        // Visor / Goggles facing +Z
        shader.drawBox(vpMatrix, root, 0f, 1.58f + crouchOffset, 0.145f, 0.22f, 0.08f, 0.03f, accentRgb, accentRgb, accentRgb, emissive = 0.65f)

        // Held Weapon
        val gunMat = FloatArray(16)
        Matrix.setIdentityM(gunMat, 0)
        Matrix.translateM(gunMat, 0, 0.24f, 1.15f + crouchOffset, 0.22f)
        Matrix.rotateM(gunMat, 0, entity.pitch * 0.6f, 1f, 0f, 0f)
        val combined = FloatArray(16)
        Matrix.multiplyMM(combined, 0, root, 0, gunMat, 0)
        val def = entity.currentWeaponDef()
        drawWeaponModel(shader, vpMatrix, combined, def.geometryStyle, entity.currentSkin())
    }
}
