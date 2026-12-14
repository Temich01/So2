package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.WeaponDef
import com.example.model.WeaponSkin
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class WeaponInspectRenderer(
    initialWeapon: WeaponDef,
    initialSkin: WeaponSkin
) : GLSurfaceView.Renderer {

    @Volatile var weapon: WeaponDef = initialWeapon
    @Volatile var skin: WeaponSkin = initialSkin
    @Volatile var userYawOffset: Float = 38f
    @Volatile var userPitchOffset: Float = 12f
    @Volatile var autoRotate: Boolean = true

    private lateinit var shader: OpenGlPrimitives.ShaderProgram
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMat = FloatArray(16)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        shader = OpenGlPrimitives.ShaderProgram()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 42f, aspect, 0.1f, 20f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClearColor(0.06f, 0.08f, 0.12f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        shader.beginFrame(0f, 0.15f, -1.15f, 0x0F141E, fogEnabled = false)

        if (autoRotate) {
            userYawOffset = (userYawOffset + 0.55f) % 360f
        }

        Matrix.setLookAtM(viewMatrix, 0, 0f, 0.15f, -1.15f, 0f, 0f, 0.1f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Pedestal disc
        shader.drawBox(vpMatrix, null, 0f, -0.26f, 0.1f, 0.85f, 0.03f, 0.85f, 0x1A2130, 0x2B3548, 0xFFB300, metallic = 0.4f)

        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, 0f, 0f, 0.1f)
        Matrix.rotateM(modelMat, 0, userYawOffset, 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, userPitchOffset, 1f, 0f, 0f)
        Matrix.translateM(modelMat, 0, 0f, 0f, -0.15f)

        OpenGlPrimitives.drawWeaponModel(shader, vpMatrix, modelMat, weapon.geometryStyle, skin)
    }
}

@Composable
fun Weapon3DInspectView(
    weapon: WeaponDef,
    skin: WeaponSkin,
    modifier: Modifier = Modifier
) {
    val renderer = remember { WeaponInspectRenderer(weapon, skin) }
    LaunchedEffect(weapon, skin) {
        renderer.weapon = weapon
        renderer.skin = skin
    }

    AndroidView(
        factory = { ctx ->
            GLSurfaceView(ctx).apply {
                setEGLContextClientVersion(2)
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            }
        },
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                renderer.autoRotate = false
                renderer.userYawOffset += dragAmount.x * 0.6f
                renderer.userPitchOffset = (renderer.userPitchOffset - dragAmount.y * 0.4f).coerceIn(-35f, 45f)
            }
        }
    )
}
