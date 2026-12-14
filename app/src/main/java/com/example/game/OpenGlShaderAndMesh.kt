package com.example.game

import android.opengl.GLES20
import android.opengl.Matrix
import android.util.Log
import com.example.model.SkinPattern
import com.example.model.TeamSide
import com.example.model.WeaponGeometryStyle
import com.example.model.WeaponSkin
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.sin

object OpenGlPrimitives {

    private const val TAG = "OpenGlShaders"

    // Strictly GLSL ES 1.00 compatible vertex & fragment shaders (no mat3(mat4) casts!)
    private const val VERTEX_SHADER = """
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        uniform vec2 uUvTile;
        uniform vec3 uBoxScale;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;
        varying vec3 vNormalWorld;
        varying vec3 vLocalPos;
        varying vec3 vWorldPos;
        varying vec2 vTexCoord;
        void main() {
            vec4 wp = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = wp.xyz;
            vLocalPos = aPosition;
            mat3 modelRot = mat3(
                uModelMatrix[0].xyz,
                uModelMatrix[1].xyz,
                uModelMatrix[2].xyz
            );
            vec3 safeNormal = aNormal / max(uBoxScale, vec3(0.001));
            vNormalWorld = normalize(modelRot * safeNormal);
            vTexCoord = aTexCoord * uUvTile;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    private const val FRAGMENT_SHADER = """
        precision mediump float;
        uniform sampler2D uTexture;
        uniform int uUseTexture;
        uniform int uWorldUvMode;
        uniform int uSkyMode;
        uniform float uWorldUvScale;
        uniform vec3 uColorPrimary;
        uniform vec3 uColorSecondary;
        uniform vec3 uColorAccent;
        uniform int uPatternMode;
        uniform float uMetallic;
        uniform float uEmissive;
        uniform float uAmbientOcclusion;
        uniform vec3 uCamPos;
        uniform vec3 uFogColor;
        uniform vec3 uSkyTopColor;
        uniform float uFogEnabled;
        varying vec3 vNormalWorld;
        varying vec3 vLocalPos;
        varying vec3 vWorldPos;
        varying vec2 vTexCoord;

        void main() {
            vec3 sunDir = normalize(vec3(0.45, 0.72, 0.52));

            if (uSkyMode == 1) {
                vec3 rayDir = normalize(vWorldPos - uCamPos);
                float h = clamp(rayDir.y * 0.95 + 0.08, 0.0, 1.0);
                vec3 skyCol = mix(uFogColor, uSkyTopColor, pow(h, 0.75));
                float sunDot = max(dot(rayDir, sunDir), 0.0001);
                float halo = pow(sunDot, 14.0) * 0.42 + pow(sunDot, 160.0) * 0.95;
                skyCol += vec3(1.0, 0.92, 0.76) * halo;
                gl_FragColor = vec4(clamp(skyCol, 0.0, 1.0), 1.0);
                return;
            }

            vec3 n = normalize(vNormalWorld);
            vec3 fillDir = normalize(vec3(-0.5, 0.4, -0.6));

            float ndotl = max(dot(n, sunDir), 0.0);
            float fill = max(dot(n, fillDir), 0.0);

            vec3 sunLight = vec3(1.0, 0.95, 0.87) * ndotl * 0.75;
            vec3 skyFill = vec3(0.46, 0.58, 0.75) * (0.44 + 0.24 * n.y + 0.18 * fill);
            vec3 totalLight = skyFill + sunLight;

            vec3 base = uColorPrimary;
            if (uUseTexture == 1) {
                vec2 uv = vTexCoord;
                if (uWorldUvMode == 1) {
                    vec3 an = abs(n);
                    if (an.y >= an.x && an.y >= an.z) {
                        uv = vWorldPos.xz * uWorldUvScale;
                    } else if (an.x >= an.z) {
                        uv = vec2(vWorldPos.z, -vWorldPos.y) * uWorldUvScale;
                    } else {
                        uv = vec2(vWorldPos.x, -vWorldPos.y) * uWorldUvScale;
                    }
                }
                vec3 tex = texture2D(uTexture, uv).rgb;
                base = tex * mix(vec3(1.0), uColorPrimary * 1.12, 0.28);
            } else if (uPatternMode == 1) {
                float weave = mod(floor(vLocalPos.x * 30.0) + floor(vLocalPos.y * 30.0), 2.0);
                base = mix(uColorPrimary, uColorSecondary, weave * 0.42);
            } else if (uPatternMode == 2) {
                float stripe = sin((vLocalPos.x + vLocalPos.y * 0.7 + vLocalPos.z * 0.4) * 24.0);
                base = mix(uColorPrimary, uColorAccent, smoothstep(0.42, 0.85, stripe));
            } else if (uPatternMode == 3) {
                float wave = sin(vLocalPos.x * 16.0 + sin(vLocalPos.z * 12.0));
                base = mix(uColorPrimary, uColorSecondary, step(0.15, wave));
            } else if (uPatternMode == 4) {
                base = mix(uColorPrimary, uColorAccent, 0.32);
            }

            float ao = 1.0;
            if (uAmbientOcclusion > 0.5) {
                ao = mix(0.68, 1.0, smoothstep(0.0, 0.85, vWorldPos.y));
            }

            vec3 viewDir = normalize(uCamPos - vWorldPos);
            vec3 halfVec = normalize(sunDir + viewDir);
            float specPow = mix(12.0, 48.0, uMetallic);
            float specDot = max(dot(n, halfVec), 0.0001);
            float spec = pow(specDot, specPow) * (0.06 + uMetallic * 0.52);

            vec3 lit = base * totalLight * ao + vec3(1.0, 0.96, 0.88) * spec + base * uEmissive;
            if (uMetallic > 0.15) {
                float fresnelDot = clamp(1.0 - max(dot(n, viewDir), 0.0), 0.0001, 1.0);
                float fresnel = pow(fresnelDot, 3.0) * uMetallic * 0.24;
                lit += uColorAccent * fresnel;
            }

            if (uFogEnabled > 0.5) {
                float dist = length(uCamPos - vWorldPos);
                float fog = clamp((dist - 20.0) / 56.0, 0.0, 0.72);
                lit = mix(lit, uFogColor, fog);
            }

            gl_FragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
        }
    """

    // Unit cube: 36 vertices * 8 floats (x, y, z, nx, ny, nz, u, v)
    private val CUBE_DATA = floatArrayOf(
        // Front (+Z)
        -0.5f,-0.5f, 0.5f,  0f, 0f, 1f,  0f, 1f,
         0.5f,-0.5f, 0.5f,  0f, 0f, 1f,  1f, 1f,
         0.5f, 0.5f, 0.5f,  0f, 0f, 1f,  1f, 0f,
        -0.5f,-0.5f, 0.5f,  0f, 0f, 1f,  0f, 1f,
         0.5f, 0.5f, 0.5f,  0f, 0f, 1f,  1f, 0f,
        -0.5f, 0.5f, 0.5f,  0f, 0f, 1f,  0f, 0f,
        // Back (-Z)
         0.5f,-0.5f,-0.5f,  0f, 0f,-1f,  0f, 1f,
        -0.5f,-0.5f,-0.5f,  0f, 0f,-1f,  1f, 1f,
        -0.5f, 0.5f,-0.5f,  0f, 0f,-1f,  1f, 0f,
         0.5f,-0.5f,-0.5f,  0f, 0f,-1f,  0f, 1f,
        -0.5f, 0.5f,-0.5f,  0f, 0f,-1f,  1f, 0f,
         0.5f, 0.5f,-0.5f,  0f, 0f,-1f,  0f, 0f,
        // Left (-X)
        -0.5f,-0.5f,-0.5f, -1f, 0f, 0f,  0f, 1f,
        -0.5f,-0.5f, 0.5f, -1f, 0f, 0f,  1f, 1f,
        -0.5f, 0.5f, 0.5f, -1f, 0f, 0f,  1f, 0f,
        -0.5f,-0.5f,-0.5f, -1f, 0f, 0f,  0f, 1f,
        -0.5f, 0.5f, 0.5f, -1f, 0f, 0f,  1f, 0f,
        -0.5f, 0.5f,-0.5f, -1f, 0f, 0f,  0f, 0f,
        // Right (+X)
         0.5f,-0.5f, 0.5f,  1f, 0f, 0f,  0f, 1f,
         0.5f,-0.5f,-0.5f,  1f, 0f, 0f,  1f, 1f,
         0.5f, 0.5f,-0.5f,  1f, 0f, 0f,  1f, 0f,
         0.5f,-0.5f, 0.5f,  1f, 0f, 0f,  0f, 1f,
         0.5f, 0.5f,-0.5f,  1f, 0f, 0f,  1f, 0f,
         0.5f, 0.5f, 0.5f,  1f, 0f, 0f,  0f, 0f,
        // Top (+Y)
        -0.5f, 0.5f, 0.5f,  0f, 1f, 0f,  0f, 1f,
         0.5f, 0.5f, 0.5f,  0f, 1f, 0f,  1f, 1f,
         0.5f, 0.5f,-0.5f,  0f, 1f, 0f,  1f, 0f,
        -0.5f, 0.5f, 0.5f,  0f, 1f, 0f,  0f, 1f,
         0.5f, 0.5f,-0.5f,  0f, 1f, 0f,  1f, 0f,
        -0.5f, 0.5f,-0.5f,  0f, 1f, 0f,  0f, 0f,
        // Bottom (-Y)
        -0.5f,-0.5f,-0.5f,  0f,-1f, 0f,  0f, 1f,
         0.5f,-0.5f,-0.5f,  0f,-1f, 0f,  1f, 1f,
         0.5f,-0.5f, 0.5f,  0f,-1f, 0f,  1f, 0f,
        -0.5f,-0.5f,-0.5f,  0f,-1f, 0f,  0f, 1f,
         0.5f,-0.5f, 0.5f,  0f,-1f, 0f,  1f, 0f,
        -0.5f,-0.5f, 0.5f,  0f,-1f, 0f,  0f, 0f
    )

    class ShaderProgram {
        val programId: Int
        val aPosition: Int
        val aNormal: Int
        val aTexCoord: Int
        val uMvpMatrix: Int
        val uModelMatrix: Int
        val uUvTile: Int
        val uBoxScale: Int
        val uTexture: Int
        val uUseTexture: Int
        val uWorldUvMode: Int
        val uSkyMode: Int
        val uWorldUvScale: Int
        val uColorPrimary: Int
        val uColorSecondary: Int
        val uColorAccent: Int
        val uPatternMode: Int
        val uMetallic: Int
        val uEmissive: Int
        val uAmbientOcclusion: Int
        val uCamPos: Int
        val uFogColor: Int
        val uSkyTopColor: Int
        val uFogEnabled: Int
        val cubeBuffer: FloatBuffer

        private val modelMatrix = FloatArray(16)
        private val localMatrix = FloatArray(16)
        private val mvpMatrix = FloatArray(16)

        init {
            val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
            val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
            programId = GLES20.glCreateProgram().also {
                GLES20.glAttachShader(it, vs)
                GLES20.glAttachShader(it, fs)
                GLES20.glLinkProgram(it)
                val linkStatus = IntArray(1)
                GLES20.glGetProgramiv(it, GLES20.GL_LINK_STATUS, linkStatus, 0)
                if (linkStatus[0] == 0) {
                    Log.e(TAG, "Program link failed: ${GLES20.glGetProgramInfoLog(it)}")
                }
            }
            aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
            aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
            aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")
            uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
            uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
            uUvTile = GLES20.glGetUniformLocation(programId, "uUvTile")
            uBoxScale = GLES20.glGetUniformLocation(programId, "uBoxScale")
            uTexture = GLES20.glGetUniformLocation(programId, "uTexture")
            uUseTexture = GLES20.glGetUniformLocation(programId, "uUseTexture")
            uWorldUvMode = GLES20.glGetUniformLocation(programId, "uWorldUvMode")
            uSkyMode = GLES20.glGetUniformLocation(programId, "uSkyMode")
            uWorldUvScale = GLES20.glGetUniformLocation(programId, "uWorldUvScale")
            uColorPrimary = GLES20.glGetUniformLocation(programId, "uColorPrimary")
            uColorSecondary = GLES20.glGetUniformLocation(programId, "uColorSecondary")
            uColorAccent = GLES20.glGetUniformLocation(programId, "uColorAccent")
            uPatternMode = GLES20.glGetUniformLocation(programId, "uPatternMode")
            uMetallic = GLES20.glGetUniformLocation(programId, "uMetallic")
            uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
            uAmbientOcclusion = GLES20.glGetUniformLocation(programId, "uAmbientOcclusion")
            uCamPos = GLES20.glGetUniformLocation(programId, "uCamPos")
            uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
            uSkyTopColor = GLES20.glGetUniformLocation(programId, "uSkyTopColor")
            uFogEnabled = GLES20.glGetUniformLocation(programId, "uFogEnabled")

            cubeBuffer = ByteBuffer.allocateDirect(CUBE_DATA.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(CUBE_DATA)
                    position(0)
                }
        }

        fun beginFrame(
            camX: Float,
            camY: Float,
            camZ: Float,
            fogRgb: Int,
            skyTopRgb: Int = 0x3A6EA5,
            fogEnabled: Boolean = true
        ) {
            GLES20.glUseProgram(programId)
            val stride = 32
            cubeBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPosition)
            GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, stride, cubeBuffer)
            cubeBuffer.position(3)
            GLES20.glEnableVertexAttribArray(aNormal)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, cubeBuffer)
            cubeBuffer.position(6)
            GLES20.glEnableVertexAttribArray(aTexCoord)
            GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, stride, cubeBuffer)

            GLES20.glUniform3f(uCamPos, camX, camY, camZ)
            setRgb(uFogColor, fogRgb)
            setRgb(uSkyTopColor, skyTopRgb)
            GLES20.glUniform1f(uFogEnabled, if (fogEnabled) 1f else 0f)
            GLES20.glUniform1i(uTexture, 0)
            GLES20.glUniform1i(uSkyMode, 0)
        }

        fun drawSkyBox(vpMatrix: FloatArray, camX: Float, camY: Float, camZ: Float) {
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glDepthMask(false)
            GLES20.glUniform1i(uSkyMode, 1)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, camX, camY, camZ)
            Matrix.scaleM(modelMatrix, 0, 120f, 120f, 120f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMvpMatrix, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(uModelMatrix, 1, false, modelMatrix, 0)
            GLES20.glUniform3f(uBoxScale, 120f, 120f, 120f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
            GLES20.glUniform1i(uSkyMode, 0)
            GLES20.glDepthMask(true)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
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
            metallic: Float = 0.1f,
            emissive: Float = 0f,
            textureId: Int = 0,
            uvTileX: Float = 1f,
            uvTileY: Float = 1f,
            worldUvScale: Float = 0f,
            ambientOcclusion: Boolean = false,
            rotX: Float = 0f,
            rotY: Float = 0f,
            rotZ: Float = 0f
        ) {
            Matrix.setIdentityM(modelMatrix, 0)
            if (parentMatrix != null) {
                Matrix.setIdentityM(localMatrix, 0)
                Matrix.translateM(localMatrix, 0, x, y, z)
                if (rotY != 0f) Matrix.rotateM(localMatrix, 0, rotY, 0f, 1f, 0f)
                if (rotX != 0f) Matrix.rotateM(localMatrix, 0, rotX, 1f, 0f, 0f)
                if (rotZ != 0f) Matrix.rotateM(localMatrix, 0, rotZ, 0f, 0f, 1f)
                Matrix.scaleM(localMatrix, 0, sx, sy, sz)
                Matrix.multiplyMM(modelMatrix, 0, parentMatrix, 0, localMatrix, 0)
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
            GLES20.glUniform3f(uBoxScale, sx, sy, sz)

            if (textureId != 0) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
                GLES20.glUniform1i(uUseTexture, 1)
            } else {
                GLES20.glUniform1i(uUseTexture, 0)
            }
            GLES20.glUniform1i(uWorldUvMode, if (worldUvScale > 0f) 1 else 0)
            GLES20.glUniform1f(uWorldUvScale, worldUvScale)
            GLES20.glUniform2f(uUvTile, uvTileX, uvTileY)

            setRgb(uColorPrimary, rgbPrimary)
            setRgb(uColorSecondary, rgbSecondary)
            setRgb(uColorAccent, rgbAccent)
            GLES20.glUniform1i(uPatternMode, patternMode)
            GLES20.glUniform1f(uMetallic, metallic)
            GLES20.glUniform1f(uEmissive, emissive)
            GLES20.glUniform1f(uAmbientOcclusion, if (ambientOcclusion) 1f else 0f)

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
                val status = IntArray(1)
                GLES20.glGetShaderiv(it, GLES20.GL_COMPILE_STATUS, status, 0)
                if (status[0] == 0) {
                    Log.e(TAG, "Shader compile error ($type): ${GLES20.glGetShaderInfoLog(it)}")
                }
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
        val metal = if (skin.pattern == SkinPattern.GOLD || skin.pattern == SkinPattern.CYBER) 0.92f else 0.55f
        val darkSteel = 0x1A1E26

        when (style) {
            WeaponGeometryStyle.AK_RIFLE -> {
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0f, 0.05f, 0.06f, 0.085f, 0.38f, pCol, sCol, aCol, pMode, metal)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.048f, 0.03f, 0.052f, 0.025f, 0.32f, darkSteel, darkSteel, aCol, pMode, 0.65f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.005f, 0.34f, 0.054f, 0.07f, 0.24f, sCol, pCol, aCol, pMode, 0.35f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.025f, 0.45f, 0.024f, 0.024f, 0.36f, darkSteel, darkSteel, aCol, 0, 0.75f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.004f, 0.56f, 0.022f, 0.022f, 0.40f, darkSteel, darkSteel, aCol, 0, 0.85f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.03f, 0.70f, 0.015f, 0.045f, 0.02f, darkSteel)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.10f, 0.14f, 0.036f, 0.14f, 0.07f, aCol, sCol, aCol, pMode, 0.45f, rotX = 14f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.20f, 0.18f, 0.035f, 0.10f, 0.068f, aCol, sCol, aCol, pMode, 0.45f, rotX = 28f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.09f, -0.05f, 0.04f, 0.13f, 0.055f, sCol, darkSteel, aCol, 0, rotX = -18f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.02f, -0.24f, 0.048f, 0.095f, 0.28f, sCol, pCol, aCol, pMode, 0.25f, rotX = 4f)
            }

            WeaponGeometryStyle.M4_RIFLE, WeaponGeometryStyle.FAMAS_RIFLE -> {
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0f, 0.05f, 0.062f, 0.09f, 0.36f, pCol, sCol, aCol, pMode, metal)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.008f, 0.34f, 0.058f, 0.068f, 0.28f, sCol, pCol, aCol, pMode, 0.55f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.01f, 0.62f, 0.042f, 0.042f, 0.30f, darkSteel, aCol, aCol, pMode, 0.75f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.072f, 0.06f, 0.044f, 0.046f, 0.11f, darkSteel, aCol, aCol, 0, 0.65f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.074f, 0.06f, 0.012f, 0.012f, 0.02f, aCol, aCol, aCol, 0, 0f, emissive = 0.8f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.13f, 0.13f, 0.036f, 0.18f, 0.075f, aCol, darkSteel, aCol, pMode, 0.45f, rotX = 8f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.09f, -0.04f, 0.038f, 0.12f, 0.05f, darkSteel, sCol, aCol, 0, rotX = -20f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.0f, -0.25f, 0.052f, 0.10f, 0.26f, pCol, sCol, aCol, pMode, 0.35f)
            }

            WeaponGeometryStyle.AWM_SNIPER -> {
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.005f, 0.08f, 0.065f, 0.09f, 0.52f, pCol, sCol, aCol, pMode, metal)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.025f, 0.56f, 0.026f, 0.026f, 0.55f, darkSteel, darkSteel, aCol, 0, 0.85f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.025f, 0.85f, 0.04f, 0.036f, 0.08f, aCol, darkSteel, aCol, 0, 0.85f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.085f, 0.12f, 0.038f, 0.038f, 0.32f, darkSteel, aCol, aCol, 0, 0.8f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.085f, 0.28f, 0.052f, 0.052f, 0.09f, aCol, darkSteel, aCol, pMode, 0.75f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.015f, -0.26f, 0.052f, 0.11f, 0.28f, pCol, sCol, aCol, pMode, 0.35f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.09f, 0.14f, 0.038f, 0.10f, 0.085f, darkSteel)
            }

            WeaponGeometryStyle.P90_SMG, WeaponGeometryStyle.UMP_SMG -> {
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0f, 0.08f, 0.065f, 0.11f, 0.40f, pCol, sCol, aCol, pMode, metal)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.068f, 0.12f, 0.048f, 0.035f, 0.26f, aCol, sCol, aCol, pMode, 0.55f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.01f, 0.33f, 0.028f, 0.028f, 0.16f, darkSteel, darkSteel, aCol, 0, 0.75f)
                if (style == WeaponGeometryStyle.UMP_SMG) {
                    shader.drawBox(vpMatrix, weaponTransform, 0f, -0.14f, 0.16f, 0.032f, 0.19f, 0.048f, darkSteel)
                }
            }

            WeaponGeometryStyle.DEAGLE_PISTOL, WeaponGeometryStyle.USP_PISTOL, WeaponGeometryStyle.GLOCK_PISTOL -> {
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.025f, 0.10f, 0.042f, 0.048f, 0.24f, pCol, sCol, aCol, pMode, metal)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.008f, 0.08f, 0.038f, 0.026f, 0.20f, sCol, darkSteel, aCol, pMode, 0.45f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, -0.075f, 0.0f, 0.036f, 0.12f, 0.056f, sCol, darkSteel, aCol, 0, rotX = -16f)
                if (style == WeaponGeometryStyle.USP_PISTOL) {
                    shader.drawBox(vpMatrix, weaponTransform, 0f, 0.022f, 0.30f, 0.034f, 0.034f, 0.18f, darkSteel, aCol, aCol, pMode, 0.75f)
                }
            }

            WeaponGeometryStyle.COMBAT_KNIFE, WeaponGeometryStyle.KARAMBIT_KNIFE,
            WeaponGeometryStyle.BUTTERFLY_KNIFE, WeaponGeometryStyle.BAYONET_KNIFE -> {
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0f, 0.0f, 0.032f, 0.042f, 0.14f, sCol, darkSteel, aCol, pMode, 0.45f)
                shader.drawBox(vpMatrix, weaponTransform, 0f, 0.01f, 0.08f, 0.045f, 0.07f, 0.02f, darkSteel)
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
        val uniformRgb = if (isCt) 0x2A3F55 else 0x5B4737
        val armorRgb = if (isCt) 0x1B2632 else 0x452626
        val accentRgb = if (isCt) 0x29B6F6 else 0xFF5252
        val gearRgb = 0x1A1D22
        val hurtFlash = if (nowMs < entity.hurtFlashUntilMs) 0.55f else 0f

        // Ground contact shadow
        shader.drawBox(vpMatrix, null, entity.x, 0.015f, entity.z, 0.78f, 0.02f, 0.78f, 0x12151B, metallic = 0f)

        val root = FloatArray(16)
        Matrix.setIdentityM(root, 0)
        Matrix.translateM(root, 0, entity.x, entity.y, entity.z)
        Matrix.rotateM(root, 0, -entity.yaw, 0f, 1f, 0f)

        val crouchOffset = if (entity.isCrouching) -0.35f else 0f
        val walkSwing = sin(entity.walkBobPhase) * 24f

        // Legs + tactical boots
        shader.drawBox(vpMatrix, root, -0.14f, 0.38f + crouchOffset * 0.4f, 0f, 0.17f, 0.70f, 0.19f, uniformRgb, armorRgb, accentRgb, metallic = 0.15f, emissive = hurtFlash, rotX = walkSwing)
        shader.drawBox(vpMatrix, root, 0.14f, 0.38f + crouchOffset * 0.4f, 0f, 0.17f, 0.70f, 0.19f, uniformRgb, armorRgb, accentRgb, metallic = 0.15f, emissive = hurtFlash, rotX = -walkSwing)
        shader.drawBox(vpMatrix, root, -0.14f, 0.09f, 0.02f, 0.19f, 0.18f, 0.25f, gearRgb, gearRgb, accentRgb, metallic = 0.25f, rotX = walkSwing)
        shader.drawBox(vpMatrix, root, 0.14f, 0.09f, 0.02f, 0.19f, 0.18f, 0.25f, gearRgb, gearRgb, accentRgb, metallic = 0.25f, rotX = -walkSwing)

        // Armored torso + shoulder pads + backpack
        shader.drawBox(vpMatrix, root, 0f, 1.06f + crouchOffset, 0f, 0.48f, 0.64f, 0.28f, armorRgb, uniformRgb, accentRgb, metallic = 0.3f, emissive = hurtFlash)
        shader.drawBox(vpMatrix, root, 0f, 1.24f + crouchOffset, 0f, 0.56f, 0.14f, 0.32f, uniformRgb, armorRgb, accentRgb, metallic = 0.25f, emissive = hurtFlash)
        shader.drawBox(vpMatrix, root, 0f, 1.10f + crouchOffset, -0.19f, 0.34f, 0.42f, 0.14f, gearRgb, armorRgb, accentRgb, metallic = 0.2f)

        // Head / Helmet + Visor
        val headRgb = if (isCt) 0x222D38 else 0x2B211E
        shader.drawBox(vpMatrix, root, 0f, 1.56f + crouchOffset, 0f, 0.28f, 0.30f, 0.28f, headRgb, headRgb, accentRgb, metallic = 0.25f, emissive = hurtFlash)
        if (isCt) {
            // Tactical helmet crown
            shader.drawBox(vpMatrix, root, 0f, 1.66f + crouchOffset, -0.01f, 0.32f, 0.15f, 0.32f, 0x1E2A38, 0x1E2A38, accentRgb, metallic = 0.35f)
        }
        shader.drawBox(vpMatrix, root, 0f, 1.58f + crouchOffset, 0.145f, 0.22f, 0.08f, 0.03f, accentRgb, accentRgb, accentRgb, emissive = 0.75f)

        val gunMat = FloatArray(16)
        Matrix.setIdentityM(gunMat, 0)
        Matrix.translateM(gunMat, 0, -0.24f, 1.15f + crouchOffset, 0.22f)
        Matrix.rotateM(gunMat, 0, -entity.pitch * 0.6f, 1f, 0f, 0f)
        val combined = FloatArray(16)
        Matrix.multiplyMM(combined, 0, root, 0, gunMat, 0)
        val def = entity.currentWeaponDef()
        drawWeaponModel(shader, vpMatrix, combined, def.geometryStyle, entity.currentSkin())
    }
}
