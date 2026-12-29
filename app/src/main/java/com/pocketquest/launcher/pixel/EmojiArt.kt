package com.pocketquest.launcher.pixel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The phone's own emoji as pictures: in pixels like the app icons, or as they are. Kept in memory only. */
object EmojiArt {
    private const val SOURCE_SIZE = 108
    private const val MOST_BYTES = 4 * 1024 * 1024

    /** The two darkest colors of [PixelArt.PALETTE], and a light gray from it. */
    private val DARK = PixelArt.PALETTE.take(2)
    private val LIGHT = PixelArt.PALETTE[3]

    private val memory = object : LruCache<String, ImageBitmap>(MOST_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    private fun keyOf(text: String, pixel: Boolean) = if (pixel) "px$text" else "og$text"

    /** The picture, if it was made before. */
    fun ready(text: String, pixel: Boolean): ImageBitmap? = memory.get(keyOf(text, pixel))

    suspend fun of(text: String, pixel: Boolean): ImageBitmap = ready(text, pixel) ?: withContext(Dispatchers.Default) {
        val source = draw(text)
        val picture = if (pixel) pixelate(source) else source
        picture.asImageBitmap().also { memory.put(keyOf(text, pixel), it) }
    }

    private fun draw(emoji: String): Bitmap {
        // Some, like the football, are also in fonts for text. U+FE0F asks for the picture; a skin color does so by itself.
        val text = if (emoji.codePointCount(0, emoji.length) == 1) "$emoji\uFE0F" else emoji
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textSize = SOURCE_SIZE * 0.8f }
        val box = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
        // As big as fits: phones' emoji fonts leave different margins.
        if (!box.isEmpty) paint.textSize *= SOURCE_SIZE / maxOf(box.width(), box.height()).toFloat()
        paint.getTextBounds(text, 0, text.length, box)
        return createBitmap(SOURCE_SIZE, SOURCE_SIZE).also {
            Canvas(it).drawText(text, SOURCE_SIZE / 2f - box.exactCenterX(), SOURCE_SIZE / 2f - box.exactCenterY(), paint)
        }
    }

    private fun pixelate(source: Bitmap): Bitmap {
        val argb = IntArray(SOURCE_SIZE * SOURCE_SIZE)
        source.getPixels(argb, 0, SOURCE_SIZE, 0, 0, SOURCE_SIZE, SOURCE_SIZE)
        val grid = PixelArt.GRID
        val pixels = PixelArt.pad(PixelArt.quantize(PixelArt.downsample(argb, SOURCE_SIZE, SOURCE_SIZE, grid - 2)), grid - 2, grid)
        // Like an app icon's, the outline is ink. But so are the keys: around the black heart it has to be light.
        val dark = pixels.all { it == 0 || it in DARK }
        return createBitmap(grid, grid).apply { setPixels(PixelArt.outline(pixels, grid, if (dark) LIGHT else PixelArt.INK), 0, grid, 0, 0, grid, grid) }
    }
}
