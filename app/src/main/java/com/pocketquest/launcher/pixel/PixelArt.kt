package com.pocketquest.launcher.pixel

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Turns an app icon into a small pixel-art sprite. Works on plain ARGB int arrays so
 * it runs (and is tested) without Android graphics.
 *
 * Pipeline: [sample] the full-size icon in the colors of [PALETTE], [tidy] its edge,
 * then [outline] it in ink.
 */
object PixelArt {
    /** Size of the finished sprite, including a 1px border for the outline. */
    const val GRID = 20

    const val INK = 0xFF080820.toInt()

    /** 32 colors in a 16-bit console spirit. Shared by every icon so they look like one set. */
    val PALETTE: IntArray = longArrayOf(
        0xFF080820, 0xFF303050, 0xFF586078, 0xFF8890A8, 0xFFB8C0D8, 0xFFF8F8F8,
        0xFF5C1820, 0xFFA82830, 0xFFE04040, 0xFFF89090,
        0xFF8A4A18, 0xFFE07028, 0xFFF8A040,
        0xFFB08818, 0xFFF8D030, 0xFFF8F0A0,
        0xFF1C5A28, 0xFF2C9A40, 0xFF60D060, 0xFFB8F0A0,
        0xFF145A6A, 0xFF28A0B0, 0xFF80E0E0,
        0xFF182878, 0xFF3060D8, 0xFF58A8F8, 0xFFA8D8FF,
        0xFF482080, 0xFF8848D0, 0xFFC890F8,
        0xFFC04888, 0xFFF0B090,
    ).map { it.toInt() }.toIntArray()

    fun alpha(c: Int) = (c ushr 24) and 0xFF
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF

    /** Perceptual-ish RGB distance ("redmean"), cheap and good enough for 32 colors. */
    fun distance(c1: Int, c2: Int): Int {
        val rm = (red(c1) + red(c2)) / 2
        val dr = red(c1) - red(c2)
        val dg = green(c1) - green(c2)
        val db = blue(c1) - blue(c2)
        return ((512 + rm) * dr * dr shr 8) + 4 * dg * dg + ((767 - rm) * db * db shr 8)
    }

    fun nearest(c: Int, palette: IntArray = PALETTE): Int {
        var best = palette[0]
        var bestD = Int.MAX_VALUE
        for (p in palette) {
            val d = distance(c, p)
            if (d < bestD) { bestD = d; best = p }
        }
        return best
    }

    /** The square of a picture that is made small, in pixels. Sides can go through the middle of one. */
    class Frame(val left: Float, val top: Float, val side: Float)

    /** The smallest square around what is solid in [src], with that in its middle: so a round face is as round on both sides. */
    fun frame(src: IntArray, srcW: Int, srcH: Int): Frame {
        var left = srcW; var right = -1; var top = srcH; var bottom = -1
        for (y in 0 until srcH) for (x in 0 until srcW) {
            if (alpha(src[y * srcW + x]) < 128) continue
            left = minOf(left, x); right = maxOf(right, x); top = minOf(top, y); bottom = y
        }
        if (right < 0) return Frame(0f, 0f, srcW.toFloat())
        val side = maxOf(right - left, bottom - top) + 1f
        return Frame((left + right + 1 - side) / 2, (top + bottom + 1 - side) / 2, side)
    }

    /**
     * Makes what is in [frame] of a [srcW]x[srcH] image [dst]x[dst] small. Every source pixel takes its nearest
     * palette color first, and each square the color that most of it has: an average would be a muddy one that is
     * nowhere in the picture. Squares that are mostly clear stay clear, the rest are solid.
     */
    fun sample(src: IntArray, srcW: Int, srcH: Int, dst: Int, frame: Frame = Frame(0f, 0f, srcW.toFloat())): IntArray {
        require(src.size == srcW * srcH) { "src size ${src.size} != $srcW x $srcH" }
        val indexed = indexed(src)
        val step = frame.side / dst
        val shares = FloatArray(PALETTE.size)
        return IntArray(dst * dst) { i ->
            val x0 = frame.left + i % dst * step
            val y0 = frame.top + i / dst * step
            shares.fill(0f)
            // Pixels that are only partly in this square count for that part.
            for (y in covered(y0, step, srcH)) for (x in covered(x0, step, srcW)) {
                val color = indexed[y * srcW + x]
                if (color >= 0) shares[color] += overlap(x, x0, step) * overlap(y, y0, step)
            }
            val solid = shares.sum()
            if (solid < step * step * 0.499f) 0 else PALETTE[pick(shares, solid)]
        }
    }

    private fun covered(from: Float, step: Float, size: Int) = floor(from).toInt().coerceAtLeast(0) until ceil(from + step).toInt().coerceAtMost(size)

    private fun overlap(pixel: Int, from: Float, step: Float) = (minOf(pixel + 1f, from + step) - maxOf(pixel.toFloat(), from)).coerceAtLeast(0f)

    /** For each pixel its nearest color's place in [PALETTE], or -1 where it is more clear than solid. */
    private fun indexed(src: IntArray): IntArray {
        var last = 0
        var lastIndex = -1
        return IntArray(src.size) { i ->
            val c = src[i]
            if (alpha(c) < 128) return@IntArray -1
            // Next to each other are mostly the same colors.
            if (c != last || lastIndex < 0) {
                last = c
                lastIndex = PALETTE.indices.minBy { distance(c, PALETTE[it]) }
            }
            lastIndex
        }
    }

    /** The most common color. Much darker ones, however many shades of them, count as one: those are eyes, mouths and letters. */
    private fun pick(shares: FloatArray, solid: Float): Int {
        val most = shares.indices.maxBy { shares[it] }
        val dark = shares.indices.filter { shares[it] > 0 && LIGHT[it] < LIGHT[most] - MUCH_DARKER }
        return if (dark.isEmpty() || dark.sumOf { shares[it].toDouble() } < solid * DARK_SHARE) most else dark.maxBy { shares[it] }
    }

    private val LIGHT = IntArray(PALETTE.size) { (red(PALETTE[it]) * 30 + green(PALETTE[it]) * 59 + blue(PALETTE[it]) * 11) / 100 }
    private const val MUCH_DARKER = 60
    private const val DARK_SHARE = 0.55f

    /** Cleans the edge of a [size]x[size] image: takes off what sticks out of a round side, and gives odd pixels a color from beside them. */
    fun tidy(pixels: IntArray, size: Int): IntArray {
        val out = pixels.copyOf()
        // Each side in turn: [at] reads and writes the image as if that side was up.
        val sides = listOf<(Int, Int) -> Int>(
            { x, y -> y * size + x },
            { x, y -> (size - 1 - y) * size + x },
            { x, y -> x * size + y },
            { x, y -> x * size + size - 1 - y },
        )
        for (at in sides) dropNubs(out, size, at)
        val before = out.copyOf()
        for (y in 0 until size) for (x in 0 until size) {
            val color = before[y * size + x]
            if (color == 0) continue
            val beside = neighbors(before, size, x, y)
            if (beside.size == 4 || beside.isEmpty()) continue
            val corners = listOf(x - 1 to y - 1, x + 1 to y - 1, x - 1 to y + 1, x + 1 to y + 1)
                .filter { (cx, cy) -> cx in 0 until size && cy in 0 until size }.map { (cx, cy) -> before[cy * size + cx] }
            if (color !in beside && color !in corners) out[y * size + x] = mostCommon(beside)
        }
        return out
    }

    /** Removes up to [NUB] pixels in a row that stick out by one from a much wider row under them. */
    private fun dropNubs(pixels: IntArray, size: Int, at: (Int, Int) -> Int) {
        fun solid(x: Int, y: Int) = x in 0 until size && y in 0 until size && pixels[at(x, y)] != 0
        for (y in 0 until size - 1) {
            var x = 0
            while (x < size) {
                val from = x
                while (solid(x, y)) x++
                val wide = x - from
                if (wide in 1..NUB && (from - 2..x + 1).all { solid(it, y + 1) } && (from - 1..x).none { solid(it, y - 1) }) {
                    for (nub in from until x) pixels[at(nub, y)] = 0
                }
                x++
            }
        }
    }

    private const val NUB = 3

    /** The solid pixels above, below and on both sides. */
    private fun neighbors(pixels: IntArray, size: Int, x: Int, y: Int): List<Int> = buildList(4) {
        val i = y * size + x
        if (y > 0) add(pixels[i - size])
        if (y < size - 1) add(pixels[i + size])
        if (x > 0) add(pixels[i - 1])
        if (x < size - 1) add(pixels[i + 1])
    }.filter { it != 0 }

    private fun mostCommon(colors: List<Int>): Int = colors.maxBy { c -> colors.count { it == c } }

    /** Clear pixels that touch a solid one (up, down, left, right) take a color from [ink], given the one that most of those have. */
    fun outline(pixels: IntArray, size: Int, ink: (Int) -> Int = { INK }): IntArray = IntArray(pixels.size) { i ->
        if (pixels[i] != 0) return@IntArray pixels[i]
        val touched = neighbors(pixels, size, i % size, i / size)
        if (touched.isEmpty()) 0 else ink(mostCommon(touched))
    }

    /** What an outline around [color] can be where ink would not be seen, as on ink itself: a darker one, or a lighter one around the dark. */
    fun rim(color: Int): Int = RIMS[color] ?: INK

    private val RIMS: Map<Int, Int> = mapOf(
        0xFF080820 to 0xFF8890A8, 0xFF303050 to 0xFF8890A8, 0xFF586078 to 0xFF303050, 0xFF8890A8 to 0xFF586078, 0xFFB8C0D8 to 0xFF586078, 0xFFF8F8F8 to 0xFF8890A8,
        0xFF5C1820 to 0xFFE04040, 0xFFA82830 to 0xFF5C1820, 0xFFE04040 to 0xFF5C1820, 0xFFF89090 to 0xFFA82830,
        0xFF8A4A18 to 0xFFE07028, 0xFFE07028 to 0xFF8A4A18, 0xFFF8A040 to 0xFF8A4A18,
        0xFFB08818 to 0xFF8A4A18, 0xFFF8D030 to 0xFF8A4A18, 0xFFF8F0A0 to 0xFFB08818,
        0xFF1C5A28 to 0xFF2C9A40, 0xFF2C9A40 to 0xFF1C5A28, 0xFF60D060 to 0xFF1C5A28, 0xFFB8F0A0 to 0xFF2C9A40,
        0xFF145A6A to 0xFF28A0B0, 0xFF28A0B0 to 0xFF145A6A, 0xFF80E0E0 to 0xFF145A6A,
        0xFF182878 to 0xFF3060D8, 0xFF3060D8 to 0xFF182878, 0xFF58A8F8 to 0xFF182878, 0xFFA8D8FF to 0xFF3060D8,
        0xFF482080 to 0xFF8848D0, 0xFF8848D0 to 0xFF482080, 0xFFC890F8 to 0xFF482080,
        0xFFC04888 to 0xFF482080, 0xFFF0B090 to 0xFF8A4A18,
    ).entries.associate { (color, rim) -> color.toInt() to rim.toInt() }

    /** Places a [size]x[size] image in the middle of a larger empty canvas. */
    fun pad(pixels: IntArray, size: Int, newSize: Int): IntArray {
        val out = IntArray(newSize * newSize)
        val off = (newSize - size) / 2
        for (y in 0 until size) for (x in 0 until size) out[(y + off) * newSize + x + off] = pixels[y * size + x]
        return out
    }

    /** The whole pipeline: an ARGB picture in, [GRID]x[GRID] sprite out, of what is in [frame] and outlined as [outline] says. */
    fun pixelate(src: IntArray, srcW: Int, srcH: Int, frame: Frame = Frame(0f, 0f, srcW.toFloat()), ink: (Int) -> Int = { INK }): IntArray {
        val inner = GRID - 2
        val small = tidy(sample(src, srcW, srcH, inner, frame), inner)
        return outline(pad(small, inner, GRID), GRID, ink)
    }
}
