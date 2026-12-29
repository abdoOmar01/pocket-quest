package com.pocketquest.launcher.pixel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class PixelArtTest {
    private val red = 0xFFE03838.toInt()

    /** A red disc on a clear background, like a round adaptive icon. */
    private fun disc(size: Int): IntArray = IntArray(size * size) { i ->
        val x = i % size; val y = i / size
        if (hypot(x - size / 2.0 + 0.5, y - size / 2.0 + 0.5) < size * 0.42) red else 0
    }

    @Test fun `nearest color of a palette color is itself`() {
        PixelArt.PALETTE.forEach { assertEquals(it, PixelArt.nearest(it)) }
    }

    /** A picture of [size]x[size] where [color] says what is where. */
    private fun picture(size: Int, color: (Int, Int) -> Int) = IntArray(size * size) { color(it % size, it / size) }
    private val yellow = 0xFFF8D030.toInt()
    private val brown = 0xFF5C1820.toInt()

    @Test fun `sample uses only colors that are in the picture`() {
        // Checks of yellow and brown finer than the squares: an average would be a third color.
        val checks = picture(108) { x, y -> if ((x / 4 + y / 4) % 2 == 0) yellow else brown }
        assertTrue(PixelArt.sample(checks, 108, 108, 18).all { it == yellow || it == brown })
        assertEquals(setOf(PixelArt.nearest(red)), PixelArt.sample(picture(64) { _, _ -> red }, 64, 64, 8).toSet())
    }

    @Test fun `sample counts dark shades together, so that eyes stay`() {
        val black = PixelArt.INK
        // 40% yellow is the most common, but 60% are dark.
        val eye = PixelArt.sample(picture(20) { x, _ -> if (x < 8) yellow else if (x < 15) brown else black }, 20, 20, 1).single()
        assertEquals(brown, eye)
        assertEquals(yellow, PixelArt.sample(picture(20) { x, _ -> if (x < 10) yellow else if (x < 15) brown else black }, 20, 20, 1).single())
    }

    @Test fun `a face off the grid is framed, and the same on both sides`() {
        // 95 pixels wide with two eyes, from pixel 6 on: no edge is on the grid.
        val face = picture(108) { x, y ->
            val far = hypot(x - 53.0, y - 53.0)
            if (far > 47.3) 0 else if (y in 35..50 && (x in 33..39 || x in 67..73)) brown else yellow
        }
        val frame = PixelArt.frame(face, 108, 108)
        assertEquals(listOf(6f, 6f, 95f), listOf(frame.left, frame.top, frame.side))
        val out = PixelArt.pixelate(face, 108, 108, frame, PixelArt::rim)
        val g = PixelArt.GRID
        val rows = out.toList().chunked(g)
        assertEquals(rows, rows.map { it.reversed() })
        assertTrue(brown in out)
        // The rim is closed: nothing solid touches what is clear.
        for (i in out.indices) if (out[i] == yellow || out[i] == brown) assertTrue(listOf(i - 1, i + 1, i - g, i + g).none { out[it] == 0 })
        assertEquals(108f, PixelArt.frame(IntArray(108 * 108), 108, 108).side)
    }

    @Test fun `sample makes soft edges solid or clear`() {
        assertEquals(listOf(0, 0xFFF8F8F8.toInt()), PixelArt.sample(intArrayOf(0x40FFFFFF, 0xC0FFFFFF.toInt(), 0, 0xFFFFFFFF.toInt()), 2, 2, 2).take(2))
        assertEquals(0, PixelArt.sample(picture(10) { x, _ -> if (x < 4) red else 0 }, 10, 10, 1).single())
        assertEquals(PixelArt.nearest(red), PixelArt.sample(picture(10) { x, _ -> if (x < 5) red else 0 }, 10, 10, 1).single())
    }

    private fun drawn(vararg rows: String) = rows.joinToString("").map { mapOf('.' to 0, 'y' to yellow, 'b' to brown).getValue(it) }.toIntArray()

    @Test fun `tidy takes off nubs on every side, and leaves ears and tips`() {
        val clean = drawn("........", "........", "..yyyy..", "..yyyy..", "..yyyy..", "..yyyy..", "........", "........")
        assertEquals(clean.toList(), PixelArt.tidy(clean, 8).toList())
        val wide = drawn("..y.....", "yyyyyyyy", "yyyyyyyy", "yyyyyyyy", "yyyyyyyy", "yyyyyyyy", "yyyyyyyy", "...yy...")
        assertEquals(drawn("........", *Array(6) { "yyyyyyyy" }, "........").toList(), PixelArt.tidy(wide, 8).toList())
        assertEquals(48, PixelArt.tidy(wide.toList().transposed().toIntArray(), 8).count { it != 0 })
        val tip = drawn("...yy...", "..yyyy..", ".yyyyyy.", "yyyyyyyy", "yyyyyyyy", "yyyyyyyy", "yyyyyyyy", "yyyyyyyy")
        assertEquals(tip.toList(), PixelArt.tidy(tip, 8).toList())
    }

    private fun List<Int>.transposed() = indices.map { this[it % 8 * 8 + it / 8] }

    @Test fun `tidy recolors a lone pixel on the edge but none inside`() {
        val out = PixelArt.tidy(drawn("yyyyyyyy", "byyyyyyy", "yyyyyyyy", "yyybyyyy", *Array(4) { "yyyyyyyy" }), 8)
        assertEquals(yellow, out[8])
        assertEquals(brown, out[27])
    }

    @Test fun `a rim differs from its color and from the ink of the keys`() {
        for (color in PixelArt.PALETTE) {
            val rim = PixelArt.rim(color)
            assertTrue(rim in PixelArt.PALETTE && rim != color && rim != PixelArt.INK)
        }
    }

    @Test fun `outline rings opaque pixels in ink`() {
        val size = 3
        val center = IntArray(size * size).also { it[4] = red }
        val out = PixelArt.outline(center, size)
        listOf(1, 3, 5, 7).forEach { assertEquals(PixelArt.INK, out[it]) }   // edges touch the center
        listOf(0, 2, 6, 8).forEach { assertEquals(0, out[it]) }               // corners do not
        assertEquals(red, out[4])
    }

    @Test fun `pixelate makes a GRID sprite with a clear border, ink ring and palette fill`() {
        val out = PixelArt.pixelate(disc(108), 108, 108)
        val g = PixelArt.GRID
        assertEquals(g * g, out.size)
        // The outermost row and column stay clear (the disc never reaches them).
        for (i in 0 until g) {
            assertEquals(0, out[i])
            assertEquals(0, out[i * g])
        }
        val mid = out[(g / 2) * g + g / 2]
        assertEquals(PixelArt.nearest(red), mid)
        assertTrue("disc should be outlined in ink", out.count { it == PixelArt.INK } > 8)
        val palette = PixelArt.PALETTE.toSet()
        out.forEach { assertTrue(it == 0 || it in palette) }
    }
}
