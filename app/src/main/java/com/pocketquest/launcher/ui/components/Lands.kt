package com.pocketquest.launcher.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.pocketquest.launcher.model.Land
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The five lands of EQUIP > SCENE. Each has three layers that pass at BACK, MIDDLE and FRONT speed.
 * Every shape comes from its column (or its number in a row of trees or houses) alone, so the land
 * goes on without end and a hill looks the same each time it is drawn. Heights are in blocks.
 */

/** How fast the layers pass, in dp a second. */
private const val BACK = 3
private const val MIDDLE = 8
private const val FRONT = 18

/**
 * The lowest the back layer of the newer lands gets. The sun and moon come up and go down behind
 * it: at the ends of their way their tops are 57 blocks up.
 */
internal const val HORIZON = 58

/** A number from 0 to 1 that belongs to thing [n] of a kind ([salt]); always the same one. */
internal fun roll(n: Int, salt: Int): Float {
    var h = n * 0x27D4EB2D + salt * 0x165667B1
    h = (h xor (h ushr 15)) * 0x2C1B3C6D
    h = (h xor (h ushr 12)) * 0x297A2D39
    h = h xor (h ushr 15)
    return (h ushr 8) / 0x1000000.toFloat()
}

/** How high the back layer of [land] is at [column]. */
internal fun backHeight(land: Land, column: Int): Double {
    val x = column.toDouble()
    return when (land) {
        Land.PEAKS -> 63 + 8 * sin(x / 13 + 2) + 4 * sin(x / 5.1)
        Land.SEA -> maxOf(HORIZON.toDouble(), island(column))
        Land.DESERT -> maxOf(59 + 1.0 * sin(x / 21), mesa(column))
        Land.FOREST -> 67 + 6 * sin(x / 19 + 1) + 3 * sin(x / 7.3)
        Land.TOWN -> 65 + 5 * sin(x / 23 + 4) + 2 * sin(x / 8.1)
    }
}

/** Islands on the horizon, one in each stretch of 80 columns; 0 where there is only sea. */
private fun island(column: Int): Double {
    val n = column.floorDiv(80)
    val half = 11 + roll(n, 1) * 9
    val from = column.mod(80) - (22 + roll(n, 2) * 36)
    val across = from / half
    if (abs(across) >= 1) return 0.0
    val peak = 6 + roll(n, 3) * 7
    return HORIZON + peak * (1 - across * across) + 1.5 * sin(column / 2.1)
}

/** Flat-topped rocks with a step on either side; 0 between them. */
private fun mesa(column: Int): Double {
    val n = column.floorDiv(54)
    val half = 9 + (roll(n, 4) * 9).toInt()
    val from = abs(column.mod(54) - 26)
    val top = 67 + (roll(n, 5) * 8).toInt()
    return when {
        from <= half -> top.toDouble()
        from <= half + 2 -> top - 4.0
        from <= half + 5 -> 62.0
        else -> 0.0
    }
}

private fun dune(column: Int): Double = 50 + 5 * sin(column / 17.0) + 2 * sin(column / 7.3)

private fun nearDune(column: Int): Double = 38 + 5 * sin(column / 13.0 + 1) + 1.5 * sin(column / 4.1)

/** A row of pines, one every [every] columns, standing on [ground]: each a point with [tier] rows to a branch. */
private fun pines(column: Int, every: Int, ground: Int, least: Int, more: Int, tier: Int, salt: Int): Int {
    // Trees reach into their neighbours' room, so the highest of three counts.
    var best = ground
    val home = column.floorDiv(every)
    for (n in home - 1..home + 1) {
        val tall = least + (roll(n, salt) * more).toInt()
        val from = abs(column - (n * every + every / 2 + (roll(n, salt + 1) * 3).toInt() - 1))
        // Straight sides that step in at each branch.
        val reach = from * 2 + (if (from % 2 == 1) tier else 0)
        best = maxOf(best, ground + tall - reach)
    }
    return best
}

/** Draws the land of this scene behind the fog that rolls [between] its middle and its front. */
internal fun Scene.drawLand(between: () -> Unit) {
    when (view.land) {
        Land.PEAKS -> peaks(between)
        Land.SEA -> sea(between)
        Land.DESERT -> desert(between)
        Land.FOREST -> forest(between)
        Land.TOWN -> town(between)
    }
}

private fun Scene.peaks(between: () -> Unit) {
    // At night it is the moon that lights the snow.
    val snow = lerp(lerp(look.far, Color(0xFFC0D0F8), 0.4f), Color(0xFFF0F6FF), light * (1f - 0.65f * view.kind.gloom))
    peaks(far(), lerp(far(), snow, 0.55f), BACK, snowFrom = 69, shade = 0.12f) { backHeight(Land.PEAKS, it) }
    peaks(look.far, snow, MIDDLE, snowFrom = 60, shade = 0.3f) { 54 + 11 * sin(it / 9.0) + 4 * sin(it / 3.7) }
    between()
    peaks(look.near, lerp(look.near, snow, 0.8f), FRONT, snowFrom = 52, shade = 0.3f) { 46 + 8 * sin(it / 6.0 + 1) + 4 * sin(it / 2.3) }
    // Small pines on the near slopes, down where no window covers them on the lock screen.
    val pine = lerp(look.near, Color.Black, 0.3f)
    things(FRONT, every = 7, wide = 5) { n, x ->
        val foot = 3 + (roll(n, 16) * 26).toInt()
        bar(pine, x, foot, 5)
        box(pine, x + block, foot + 1, 3, 2)
        box(pine, x + 2 * block, foot + 3, 1, 2)
    }
}

/** Mountains with one side in the shade ([shade]: how much darker) and snow on what is higher than [snowFrom]. */
private inline fun Scene.peaks(color: Color, snow: Color, speed: Int, snowFrom: Int, shade: Float, profile: (Int) -> Double) {
    val dark = lerp(color, look.near, if (color == look.near) 0f else shade).let { if (color == look.near) lerp(color, Color.Black, shade * 0.6f) else it }
    val snowShade = lerp(snow, color, 0.45f)
    val slope = slope(speed, profile)
    fill(color, slope)
    columns(speed) { column, x ->
        val up = slope[column]
        val top = up.roundToInt()
        // The side that falls to the right lies in the shade, deeper where it is steeper.
        val drop = ((slope[column - 2] - up) * 4).roundToInt()
        if (drop > 0) box(dark, x, top - drop, 1, drop)
        // The snow line is jagged, but the same each time.
        val lies = top - snowFrom + (roll(column, 17) * 3).toInt()
        if (top > snowFrom && lies > 0) box(if (drop > 0) snowShade else snow, x, top - lies, 1, lies)
    }
}

private fun Scene.sea(between: () -> Unit) {
    ridge(tone(far(), Color(0xFF5C9A8C)), BACK) { island(it) }
    val open = tone(far(), Color(0xFF3C8CD0))
    band(open, HORIZON)
    // Water gets deeper, and darker, towards you.
    val deep = tone(look.near, Color(0xFF1C5CA8))
    band(lerp(open, deep, 0.35f), 52)
    band(lerp(open, deep, 0.7f), 44)
    glitter()
    things(MIDDLE, every = 170, wide = 16) { n, x -> ship(x, 47 + (roll(n, 11) * 3).toInt()) }
    between()
    val foam = lerp(deep, Color(0xFFE8F4FF), 0.25f + 0.45f * light)
    waves(lerp(open, deep, 0.85f), lerp(deep, foam, 0.6f), 12) { 37 + 2 * sin(it / 5.0) + 1.2 * sin(it / 2.3) }
    waves(deep, foam, FRONT) { 29 + 3 * sin(it / 6.0 + 2) + 1.5 * sin(it / 2.7) }
    // The water at your feet.
    val ripple = lerp(deep, foam, 0.3f)
    val dark = lerp(deep, Color.Black, 0.12f)
    things(FRONT, every = 8, wide = 7) { n, x ->
        bar(if (n.mod(2) == 0) ripple else dark, x, 1 + (roll(n, 18) * 22).toInt(), 3 + (roll(n, 19) * 5).toInt())
    }
    if (light > 0.6f && view.kind.gloom < 0.5f) things(5, every = 74, wide = 9) { n, x -> gull(x + (roll(n, 23) * 30).toInt() * block, 78 + (roll(n, 24) * 12).toInt(), n) }
}

/** A gull seven blocks wide. It beats its wings, each in its own time. */
private fun Scene.gull(x: Float, up: Int, n: Int) {
    val white = Color(0xFFF8F8F8)
    val tip = Color(0xFF687090)
    val raised = !twinkling || (millis / 260 + n * 3).mod(4L) != 0L
    val wing = if (raised) 1 else -1
    box(white, x + 2 * block, up, 3, 1)
    bar(white, x + 1 * block, up + wing, 1)
    bar(white, x + 5 * block, up + wing, 1)
    bar(tip, x, up + wing * (if (raised) 2 else 1), 1)
    bar(tip, x + 6 * block, up + wing * (if (raised) 2 else 1), 1)
}

/** Short bars of light on the water: some anywhere, most under the sun or moon. */
private fun Scene.glitter() {
    val shine = if (moment.sun != null) Color(0xFFFFF0B0) else Color(0xFFD8DCF0)
    val seen = 1f - view.kind.gloom
    val beat = if (twinkling) (millis / 700).toInt() else 0
    things(MIDDLE, every = 13, wide = 4) { n, x ->
        if ((n + beat).mod(3) != 0) bar(lerp(look.far, Color.White, 0.55f).copy(alpha = 0.35f), x, 40 + (roll(n, 12) * 15).toInt(), 2 + (roll(n, 13) * 3).toInt())
    }
    if (seen <= 0f) return
    val x = bodyX()
    for (row in 0 until 12) {
        val wide = 3 + row / 2 + (roll(row + beat, 14) * 4).toInt()
        if (roll(row + beat, 15) > 0.25f) bar(shine.copy(alpha = 0.6f * seen), x - (wide / 2) * block, HORIZON - 1 - row * 2, wide)
    }
}

private fun Scene.ship(x: Float, water: Int) {
    val hull = tone(look.near, Color(0xFF6A3A20))
    val sail = tone(look.far, Color(0xFFF4ECD8))
    for (row in 0..2) bar(hull, x + (2 - row) * block, water + row, 12 + row * 2 - 2)
    box(hull, x + 7 * block, water + 3, 1, 13)
    for (row in 0..9) {
        bar(sail, x + 8 * block, water + 4 + row, 6 - row / 2)
        if (row < 7) bar(sail, x + (3 + row / 2) * block, water + 4 + row, 4 - row / 2)
    }
}

/** A ridge of water with a light edge. */
private inline fun Scene.waves(color: Color, foam: Color, speed: Int, profile: (Int) -> Double) {
    val slope = slope(speed, profile)
    fill(color, slope)
    // Foam only on the side that climbs.
    columns(speed) { column, x -> if (slope[column - 1] <= slope[column]) box(foam, x, slope[column].roundToInt() - 1, 1, 1) }
}

private fun Scene.desert(between: () -> Unit) {
    val rock = tone(far(), Color(0xFFC07850))
    val rockShade = lerp(rock, look.near, 0.2f)
    ridge(rock, BACK) { backHeight(Land.DESERT, it) }
    // The side away from the light is darker, and so is every step down.
    columns(BACK) { column, x -> if (mesa(column) > mesa(column + 3)) column(rockShade, x, backHeight(Land.DESERT, column).roundToInt()) }
    sand(tone(look.far, Color(0xFFE8B868)), MIDDLE, ::dune)
    between()
    val near = tone(look.near, Color(0xFFC88C48))
    val cactus = tone(look.near, Color(0xFF2E6A3C))
    things(FRONT, every = 52, wide = 9) { n, x ->
        val at = (roll(n, 21) * 30).toInt()
        cactus(cactus, x + at * block, nearDune(n * 52 + at + 4).roundToInt() - 2, 9 + (roll(n, 22) * 6).toInt())
    }
    sand(near, FRONT, ::nearDune)
    // Ripples and pebbles in the near sand, and dry grass on its crest.
    val ripple = lerp(near, look.near, 0.22f)
    val lit = lerp(near, Color(0xFFFFE8B0), 0.3f * light + 0.05f)
    val grass = tone(look.near, Color(0xFF8A7A30))
    things(FRONT, every = 9, wide = 8) { n, x ->
        bar(ripple, x, 2 + (roll(n, 25) * 24).toInt(), 4 + (roll(n, 26) * 5).toInt())
        if (n.mod(3) == 0) {
            val foot = 1 + (roll(n, 27) * 22).toInt()
            box(ripple, x + 4 * block, foot, 3, 1)
            box(lit, x + 4 * block, foot + 1, 2, 1)
        }
        if (n.mod(4) == 1) {
            val foot = nearDune(n * 9 + 2).roundToInt() - 1
            box(grass, x, foot, 1, 2)
            box(grass, x + 2 * block, foot, 1, 4)
            box(grass, x + 4 * block, foot, 1, 3)
        }
    }
}

/** Dunes, lit on the side that climbs. */
private inline fun Scene.sand(color: Color, speed: Int, profile: (Int) -> Double) {
    val shade = lerp(color, look.near, 0.28f)
    val slope = slope(speed, profile)
    fill(color, slope)
    columns(speed) { column, x ->
        val up = slope[column]
        // The shaded side is a wedge below the crest, as deep as the slope is steep.
        val drop = ((slope[column - 2] - up) * 5).roundToInt()
        if (drop > 0) box(shade, x, up.roundToInt() - drop, 1, drop)
    }
}

/** A saguaro nine blocks wide with its two arms at different heights. */
private fun Scene.cactus(color: Color, x: Float, foot: Int, tall: Int) {
    box(color, x + 3 * block, foot, 3, tall)
    box(color, x, foot + tall / 2, 2, 4)
    box(color, x, foot + tall / 2, 4, 1)
    box(color, x + 7 * block, foot + tall / 2 - 2, 2, 5)
    box(color, x + 5 * block, foot + tall / 2 - 2, 4, 1)
}

private fun Scene.forest(between: () -> Unit) {
    ridge(tone(far(), Color(0xFF7CAE94)), BACK) { backHeight(Land.FOREST, it) }
    ridge(tone(look.far, Color(0xFF3C8058)), MIDDLE) { pines(it, every = 6, ground = 45, least = 9, more = 8, tier = 1, salt = 31).toDouble() }
    between()
    val near = tone(look.near, Color(0xFF1C5038))
    val lit = lerp(near, tone(look.far, Color(0xFF58A070)), 0.45f)
    val trees = slope(FRONT) { pines(it, every = 11, ground = 28, least = 15, more = 13, tier = 2, salt = 33).toDouble() }
    fill(near, trees)
    // Light catches the branches on the left.
    columns(FRONT) { column, x -> if (trees[column] > 29 && trees[column - 1] < trees[column]) box(lit, x, trees[column].toInt() - 2, 1, 2) }
    val trunk = tone(look.near, Color(0xFF4A3020))
    val moss = tone(look.near, Color(0xFF2C6A3C))
    val fern = lerp(moss, lit, 0.5f)
    things(FRONT, every = 11, wide = 11) { n, x -> box(trunk, x + (5 + (roll(n, 34) * 3).toInt() - 1) * block, 18, 2, 11) }
    ridge(moss, FRONT) { 20 + 2 * sin(it / 5.0) + sin(it / 1.9) }
    things(FRONT, every = 6, wide = 5) { n, x ->
        val foot = 1 + (roll(n, 35) * 16).toInt()
        box(fern, x, foot + 1, 3, 1)
        box(fern, x + block, foot, 1, 3)
    }
    if (light < 0.5f && view.kind.drops == 0) fireflies()
}

/** Points of light over the moss that come and go. */
private fun Scene.fireflies() {
    val beat = if (twinkling) millis / 450 else 0
    things(FRONT, every = 17, wide = 3) { n, x ->
        val phase = (beat + (roll(n, 36) * 6).toInt()).mod(6L).toInt()
        if (phase < 4) {
            val sway = if (phase % 2 == 0) 0 else 1
            val up = 18 + (roll(n, 37) * 20).toInt() + sway
            box(Color(0x40E8F870), x - block, up - 1, 3, 3)
            box(Color(0xFFF0F890), x, up, 1, 1)
        }
    }
}

private fun Scene.town(between: () -> Unit) {
    ridge(tone(far(), Color(0xFF80B08C)), BACK) { backHeight(Land.TOWN, it) }
    val windows = if (light < 0.6f) Color(0xFFF8D070) else tone(look.near, Color(0xFF405878))
    castle()
    // The far side of town: walls and gables that touch.
    val farWall = tone(look.far, Color(0xFFB8A890))
    val farRoof = tone(look.far, Color(0xFF9A6458))
    band(farWall, 44)
    things(MIDDLE, every = 13, wide = 15) { n, x ->
        val wall = 45 + (roll(n, 41) * 6).toInt()
        house(x, wide = 13, wall, farWall, farRoof)
        if (roll(n, 62) > 0.35f) box(windows, x + (3 + (roll(n, 63) * 5).toInt()) * block, wall - 4, 2, 2)
    }
    between()
    val ground = tone(look.near, Color(0xFF4C7C48))
    val bush = lerp(ground, look.near, 0.3f)
    things(FRONT, every = 34, wide = 38) { n, x ->
        val wall = 35 + (roll(n, 44) * 5).toInt()
        val paint = HOUSES[(roll(n, 45) * HOUSES.size).toInt()]
        val roof = tone(look.near, ROOFS[(roll(n, 46) * ROOFS.size).toInt()])
        // A round tree in the garden next to it.
        val tree = 27 * block + x
        box(tone(look.near, Color(0xFF5A3C28)), tree + 2 * block, 26, 1, 6)
        for ((row, inset) in intArrayOf(1, 0, 0, 0, 1, 2).withIndex()) bar(bush, tree + (inset - 1) * block, 31 + row, 7 - 2 * inset)
        // Smoke would be too much; a chimney will do.
        box(roof, x + 17 * block, wall + 3, 3, 7)
        house(x, wide = 23, wall, tone(look.near, paint), roof)
        for (i in 0..2) {
            // At night someone has always gone to bed.
            val lit = light >= 0.6f || roll(n * 3 + i, 47) > 0.3f
            box(if (lit) windows else lerp(look.near, Color.Black, 0.3f), x + (3 + i * 7) * block, wall - 6, 3, 3)
        }
    }
    band(ground, 26)
    street(ground, bush)
}

/** In front of the houses: a picket fence, flowers, a cobbled street and its lamps. */
private fun Scene.street(ground: Color, bush: Color) {
    val night = light < 0.6f
    val fence = tone(look.near, Color(0xFFE8E0D0))
    things(FRONT, every = 34, wide = 38) { n, x ->
        if (roll(n, 52) < 0.6f) {
            box(fence, x + 23 * block, 25, 11, 1)
            for (i in 0..5) box(fence, x + (23 + i * 2) * block, 23, 1, 5)
        }
    }
    val flowers = FLOWERS.map { tone(look.near, it) }
    things(FRONT, every = 5, wide = 3) { n, x ->
        val foot = 19 + (roll(n, 53) * 5).toInt()
        val kind = roll(n, 54)
        if (kind < 0.4f) {
            box(bush, x, foot, 1, 2)
            box(flowers[(kind * 7.4f).toInt().coerceAtMost(flowers.lastIndex)], x, foot + 2, 1, 1)
        } else {
            box(bush, x, foot, 1, 1)
            box(bush, x + 2 * block, foot, 1, 2)
        }
    }
    val stone = tone(look.near, Color(0xFF9A9488))
    val gap = lerp(stone, look.near, 0.35f)
    band(stone, 16)
    box(lerp(stone, Color.White, 0.18f), 0f, 15, (width / block).toInt() + 1, 1)
    for (row in 0..3) {
        val up = 12 - row * 3
        things(FRONT, every = 7, wide = 6) { n, x -> bar(gap, x + (if (row % 2 == 0) 0 else 3) * block, up, 5) }
    }
    box(lerp(ground, look.near, 0.2f), 0f, 0, (width / block).toInt() + 1, 3)
    val iron = lerp(look.near, Color.Black, 0.45f)
    things(FRONT, every = 68, wide = 12) { _, x ->
        val post = x + 26 * block
        box(iron, post, 14, 1, 17)
        box(iron, post - block, 14, 3, 1)
        box(iron, post - block, 31, 3, 1)
        box(if (night) Color(0xFFFFE8A0) else tone(look.near, Color(0xFFC8D8E0)), post - block, 32, 3, 3)
        box(iron, post - block, 35, 3, 1)
        box(iron, post, 36, 1, 1)
        if (night) {
            box(Color(0x22F8D070), post - 4 * block, 30, 9, 8)
            box(Color(0x22F8D070), post - 6 * block, 32, 13, 4)
            box(Color(0x28F8D070), post - 6 * block, 13, 13, 2)
        }
    }
}

private val FLOWERS = arrayOf(Color(0xFFF07080), Color(0xFFF8E070), Color(0xFFF8F8F8))

private val HOUSES = arrayOf(Color(0xFFE8D8B0), Color(0xFFD0B8A0), Color(0xFFB8C4D0))
private val ROOFS = arrayOf(Color(0xFFB04C3C), Color(0xFF8C5038), Color(0xFF4C6490))

/** Walls from the ground up to [wall] with a stepped gable that sticks out a block on both sides. */
private fun Scene.house(x: Float, wide: Int, wall: Int, paint: Color, roof: Color) {
    box(paint, x, 24, wide, wall - 24)
    var row = 0
    while (wide + 2 - 2 * row > 0) {
        bar(roof, x + (row - 1) * block, wall + row, wide + 2 - 2 * row)
        row++
    }
}

/** A castle on the hills behind the roofs, every now and then. */
private fun Scene.castle() {
    val stone = tone(far(), Color(0xFF98A0B4))
    val dark = lerp(stone, look.near, 0.45f)
    val flag = tone(look.far, Color(0xFFD84848))
    things(5, every = 150, wide = 40) { n, start ->
        val x = start + (roll(n, 51) * 60).toInt() * block
        fun tower(at: Int, wide: Int, top: Int) {
            box(stone, x + at * block, 40, wide, top - 40)
            for (i in 0..wide step 2) box(stone, x + (at + i - if (i == wide) 1 else 0) * block, top, 1, 2)
            box(dark, x + (at + wide / 2) * block, top - 6, 1, 3)
        }
        box(stone, x + 4 * block, 40, 26, 25)
        for (i in 0 until 26 step 3) box(stone, x + (4 + i) * block, 65, 2, 2)
        tower(0, 7, 74)
        tower(13, 8, 80)
        tower(27, 7, 72)
        box(dark, x + 17 * block, 82, 1, 6)
        box(flag, x + 18 * block, 85, 5, 3)
    }
}

/** The color of the farthest hills: the haze takes almost half of it. */
private fun Scene.far(): Color = lerp(look.far, look.bottom, 0.45f)

/**
 * What [day], a color as it is at noon, turns to now. [base] is what the mountains have at this depth;
 * at night, at dawn and dusk and under grey skies everything leans towards it.
 */
private fun Scene.tone(base: Color, day: Color): Color {
    val night = lerp(base, lerp(Color.Black, day, 0.3f), 0.45f)
    return lerp(night, day, light * (1f - 0.65f * view.kind.gloom))
}

private val Scene.light: Float get() = moment.light

// ---- Brushes ------------------------------------------------------------------------------

/** Calls [draw] for each column in view of a layer that passes at [dpPerSecond]. */
private inline fun Scene.columns(dpPerSecond: Int, draw: (column: Int, x: Float) -> Unit) {
    val scrolled = scrolled(dpPerSecond)
    val first = floor(scrolled / block).toInt()
    for (column in first..first + (width / block).toInt() + 1) draw(column, (column * block.toDouble() - scrolled).toFloat())
}

/** Calls [draw] for each thing in view, [wide] blocks at most, of a row with one [every] so many blocks. */
private inline fun Scene.things(dpPerSecond: Int, every: Int, wide: Int, draw: (n: Int, x: Float) -> Unit) {
    val scrolled = scrolled(dpPerSecond)
    // A thing may start up to one place further on (see the castle), so look one back as well.
    val first = floor((scrolled / block - wide) / every).toInt() - 1
    val last = floor((scrolled + width) / block / every).toInt()
    for (n in first..last) draw(n, (n.toDouble() * every * block - scrolled).toFloat())
}

/** How high a layer is at each column in view and at the two before the [first]. */
private class Slope(val dpPerSecond: Int, private val first: Int, private val ups: DoubleArray) {
    operator fun get(column: Int): Double = ups[column - first + 2]
}

private inline fun Scene.slope(dpPerSecond: Int, profile: (Int) -> Double): Slope {
    val first = floor(scrolled(dpPerSecond) / block).toInt()
    return Slope(dpPerSecond, first, DoubleArray((width / block).toInt() + 4) { profile(first - 2 + it) })
}

/** Paints a layer from the bottom of the screen up. Columns as high as each other are one box: that is much quicker. */
private fun Scene.fill(color: Color, slope: Slope) {
    var from = 0f
    var high = Float.NaN
    columns(slope.dpPerSecond) { column, x ->
        val top = top(slope[column])
        if (top != high) {
            if (high < height) to.drawRect(color, Offset(from, high), Size(x - from + 0.5f, height - high))
            from = x
            high = top
        }
    }
    if (high < height) to.drawRect(color, Offset(from, high), Size(width - from, height - high))
}

private inline fun Scene.ridge(color: Color, dpPerSecond: Int, profile: (Int) -> Double) = fill(color, slope(dpPerSecond, profile))

/** One column from the bottom of the screen to [up] blocks high. */
private fun Scene.column(color: Color, x: Float, up: Int) {
    val top = top(up.toDouble())
    if (top < height) to.drawRect(color, Offset(x, top), Size(block + 0.5f, height - top))
}

/** Everything below [up] blocks. */
private fun Scene.band(color: Color, up: Int) {
    val top = top(up.toDouble())
    to.drawRect(color, Offset(0f, top), Size(width, height - top))
}

/** A box [wide] blocks by [tall], its foot [foot] blocks up. */
private fun Scene.box(color: Color, x: Float, foot: Int, wide: Int, tall: Int) {
    if (x > width || x + wide * block < 0) return
    val top = top((foot + tall).toDouble())
    // On whole screen pixels, so boxes that touch leave no seam between them.
    val left = floor(x)
    to.drawRect(color, Offset(left, top), Size(floor(x + wide * block) - left, top(foot.toDouble()) - top))
}

private fun Scene.bar(color: Color, x: Float, foot: Int, wide: Int) = box(color, x, foot, wide, 1)

private fun Scene.top(up: Double): Float = floor(height - (up * scale).roundToInt() * block)
