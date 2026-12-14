package com.example.game

import android.graphics.*
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.model.GameMapId
import kotlin.random.Random

enum class TexKind {
    FLOOR_SANDSTONE,
    WALL_SANDSTONE,
    FLOOR_PROVINCE,
    WALL_PROVINCE,
    FLOOR_RUST,
    WALL_RUST,
    CRATE_WOOD,
    CONTAINER_STEEL,
    SITE_PAD,
    WEAPON_DETAIL
}

class OpenGlTexturePack {
    private val textureIds = mutableMapOf<TexKind, Int>()

    fun initAll() {
        textureIds[TexKind.FLOOR_SANDSTONE] = uploadBitmap(createStoneTileBitmap(0xBBA078, 0xB0956E, 0x8B7352, grid = 4))
        textureIds[TexKind.WALL_SANDSTONE] = uploadBitmap(createBrickPlasterBitmap(0xCCB48E, 0xC1A882, 0x8A6F4E))
        textureIds[TexKind.FLOOR_PROVINCE] = uploadBitmap(createStoneTileBitmap(0x88847C, 0x7A766E, 0x57544E, grid = 5))
        textureIds[TexKind.WALL_PROVINCE] = uploadBitmap(createBrickPlasterBitmap(0xC5B69C, 0xB7A78D, 0x766450))
        textureIds[TexKind.FLOOR_RUST] = uploadBitmap(createConcreteBitmap(0x5E646C, 0x535961, 0x3D4248))
        textureIds[TexKind.WALL_RUST] = uploadBitmap(createCorrugatedMetalBitmap(0x6D493D, 0x5E3E33, 0x3E2821))
        textureIds[TexKind.CRATE_WOOD] = uploadBitmap(createWoodenCrateBitmap())
        textureIds[TexKind.CONTAINER_STEEL] = uploadBitmap(createCorrugatedMetalBitmap(0x3D5E7A, 0x335068, 0x1F3242))
        textureIds[TexKind.SITE_PAD] = uploadBitmap(createBombSitePadBitmap())
        textureIds[TexKind.WEAPON_DETAIL] = uploadBitmap(createWeaponBrushedMetalBitmap())
    }

    fun get(kind: TexKind): Int = textureIds[kind] ?: 0

    fun floorFor(mapId: GameMapId): Int = when (mapId) {
        GameMapId.SANDSTONE -> get(TexKind.FLOOR_SANDSTONE)
        GameMapId.PROVINCE -> get(TexKind.FLOOR_PROVINCE)
        GameMapId.RUST -> get(TexKind.FLOOR_RUST)
    }

    fun wallFor(mapId: GameMapId): Int = when (mapId) {
        GameMapId.SANDSTONE -> get(TexKind.WALL_SANDSTONE)
        GameMapId.PROVINCE -> get(TexKind.WALL_PROVINCE)
        GameMapId.RUST -> get(TexKind.WALL_RUST)
    }

    private fun uploadBitmap(bmp: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return id
    }

    private fun createStoneTileBitmap(c1: Int, c2: Int, grout: Int, grid: Int): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF000000.toInt() or grout)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tile = size / grid
        val rnd = Random(42)
        for (gx in 0 until grid) {
            for (gy in 0 until grid) {
                val base = if ((gx + gy) % 2 == 0) c1 else c2
                p.color = jitterRgb(base, rnd, 5)
                canvas.drawRect(
                    gx * tile + 1.5f,
                    gy * tile + 1.5f,
                    (gx + 1) * tile - 1.5f,
                    (gy + 1) * tile - 1.5f,
                    p
                )
            }
        }
        addGrain(bmp, 7, rnd)
        return bmp
    }

    private fun createBrickPlasterBitmap(c1: Int, c2: Int, trim: Int): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF000000.toInt() or c1)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(101)
        val rows = 8
        val rowH = size / rows
        for (r in 0 until rows) {
            val cols = 4
            val colW = size / cols
            val stagger = if (r % 2 == 0) 0 else colW / 2
            for (c in -1..cols) {
                p.color = jitterRgb(if ((r + c) % 2 == 0) c1 else c2, rnd, 5)
                val x0 = (c * colW + stagger).toFloat()
                canvas.drawRect(x0 + 1f, r * rowH + 1f, x0 + colW - 1f, (r + 1) * rowH - 1f, p)
            }
        }
        p.shader = LinearGradient(
            0f, size * 0.78f, 0f, size.toFloat(),
            0x00000000, 0x44000000 or trim, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, size * 0.78f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        addGrain(bmp, 8, rnd)
        return bmp
    }

    private fun createConcreteBitmap(c1: Int, c2: Int, seam: Int): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF000000.toInt() or c1)
        val p = Paint()
        val rnd = Random(77)
        p.color = 0xFF000000.toInt() or c2
        canvas.drawRect(2f, 2f, 126f, 126f, p)
        canvas.drawRect(130f, 130f, 254f, 254f, p)
        p.color = 0x66000000 or seam
        p.strokeWidth = 2.5f
        canvas.drawLine(0f, 128f, 256f, 128f, p)
        canvas.drawLine(128f, 0f, 128f, 256f, p)
        addGrain(bmp, 9, rnd)
        return bmp
    }

    private fun createWoodenCrateBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF9A6F44.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = Random(303)

        for (i in 0 until 6) {
            p.color = jitterRgb(0x966A3E, rnd, 6)
            val y = i * (size / 6f)
            canvas.drawRect(0f, y, size.toFloat(), y + size / 6f - 1.5f, p)
            p.color = 0x664A2F15
            canvas.drawLine(0f, y + size / 6f - 1f, size.toFloat(), y + size / 6f - 1f, p)
        }

        p.color = 0xFF7D532B.toInt()
        p.style = Paint.Style.STROKE
        p.strokeWidth = 22f
        canvas.drawRect(11f, 11f, size - 11f, size - 11f, p)
        p.strokeWidth = 18f
        canvas.drawLine(16f, 16f, size - 16f, size - 16f, p)
        p.color = 0x883A230E.toInt()
        p.strokeWidth = 2.5f
        canvas.drawRect(22f, 22f, size - 22f, size - 22f, p)
        addGrain(bmp, 6, rnd)
        return bmp
    }

    private fun createCorrugatedMetalBitmap(c1: Int, c2: Int, dark: Int): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF000000.toInt() or c1)
        val p = Paint()
        val rnd = Random(505)
        val ribs = 16
        val w = size.toFloat() / ribs
        for (i in 0 until ribs) {
            p.color = 0xFF000000.toInt() or (if (i % 2 == 0) c1 else c2)
            canvas.drawRect(i * w, 0f, (i + 1) * w, size.toFloat(), p)
            p.color = 0x44000000 or dark
            canvas.drawLine(i * w, 0f, i * w, size.toFloat(), p)
        }
        p.color = 0xFF000000.toInt() or dark
        p.style = Paint.Style.STROKE
        p.strokeWidth = 8f
        canvas.drawRect(4f, 4f, size - 4f, size - 4f, p)
        addGrain(bmp, 6, rnd)
        return bmp
    }

    private fun createBombSitePadBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF4B5058.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFFD28722.toInt()
        p.style = Paint.Style.STROKE
        p.strokeWidth = 14f
        canvas.drawRect(10f, 10f, size - 10f, size - 10f, p)
        p.color = 0xFFB83A3A.toInt()
        p.strokeWidth = 6f
        canvas.drawLine(34f, 34f, size - 34f, size - 34f, p)
        canvas.drawLine(size - 34f, 34f, 34f, size - 34f, p)
        addGrain(bmp, 7, Random(99))
        return bmp
    }

    private fun createWeaponBrushedMetalBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFFE8EAEE.toInt())
        val p = Paint()
        val rnd = Random(17)
        for (y in 0 until size) {
            val shade = 230 + rnd.nextInt(24)
            p.color = Color.rgb(shade, shade, shade)
            canvas.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
        }
        return bmp
    }

    private fun jitterRgb(rgb: Int, rnd: Random, amount: Int): Int {
        val r = (((rgb shr 16) and 0xFF) + rnd.nextInt(-amount, amount + 1)).coerceIn(0, 255)
        val g = (((rgb shr 8) and 0xFF) + rnd.nextInt(-amount, amount + 1)).coerceIn(0, 255)
        val b = ((rgb and 0xFF) + rnd.nextInt(-amount, amount + 1)).coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun addGrain(bmp: Bitmap, strength: Int, rnd: Random) {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val c = px[i]
            val delta = rnd.nextInt(-strength, strength + 1)
            val r = (Color.red(c) + delta).coerceIn(0, 255)
            val g = (Color.green(c) + delta).coerceIn(0, 255)
            val b = (Color.blue(c) + delta).coerceIn(0, 255)
            px[i] = Color.argb(Color.alpha(c), r, g, b)
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
    }
}
