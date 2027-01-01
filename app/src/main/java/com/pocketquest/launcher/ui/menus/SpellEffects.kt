package com.pocketquest.launcher.ui.menus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketquest.launcher.model.Casting
import com.pocketquest.launcher.model.Spell
import com.pocketquest.launcher.pixel.Sprites
import com.pocketquest.launcher.ui.components.SpriteImage
import com.pocketquest.launcher.ui.components.Txt
import com.pocketquest.launcher.ui.components.calm
import com.pocketquest.launcher.ui.components.inset
import com.pocketquest.launcher.ui.components.retroClick
import com.pocketquest.launcher.ui.theme.Retro
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private fun spellSprite(spell: Spell, lit: Boolean) = when (spell) {
    Spell.LIGHT -> if (lit) Sprites.lightOn else Sprites.light
    Spell.ALARM -> Sprites.alarm
    Spell.SNAP -> Sprites.camera
    Spell.SCRY -> Sprites.orb
    Spell.SUMMON -> Sprites.phone
}

/** Behind each spell's picture: dark enough for its colors, light enough for its outline. */
private fun spellColor(spell: Spell, lit: Boolean) = when (spell) {
    Spell.LIGHT -> if (lit) Color(0xFF7A5C10) else Color(0xFF5A4410)
    Spell.ALARM -> Color(0xFF5A1820)
    Spell.SNAP -> Color(0xFF183C78)
    Spell.SCRY -> Color(0xFF3A1C6A)
    Spell.SUMMON -> Color(0xFF124A2A)
}

/** Each spell has an effect of its own, in this many steps. Together they take as long as a spell waits before it opens its app. */
const val SPELL_STEPS = 8
private const val SPELL_STEP_MILLIS = Casting.MILLIS / SPELL_STEPS

/** A spell in MAGIC. [casting] is the spell being cast right now, whichever it is. */
@Composable
fun SpellRow(spell: Spell, torchOn: Boolean, casting: Casting?, onCast: () -> Unit) {
    val still = calm()
    val mine = casting?.takeIf { it.spell == spell && !still }
    var step by remember { mutableIntStateOf(SPELL_STEPS) }
    LaunchedEffect(mine) {
        if (mine != null) {
            for (next in 0 until SPELL_STEPS) {
                step = next
                delay(SPELL_STEP_MILLIS)
            }
        }
        step = SPELL_STEPS
    }
    SpellRow(spell, torchOn, step.takeIf { it < SPELL_STEPS }, mine?.on ?: true, onCast)
}

/** [step] of the spell's effect, or null while it rests. [on] is false for a light that goes out. */
@Composable
internal fun SpellRow(spell: Spell, torchOn: Boolean, step: Int?, on: Boolean, onCast: () -> Unit) {
    val lit = spell == Spell.LIGHT && torchOn
    val tile = spellColor(spell, lit)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .inset()
            .border(2.dp, Retro.Steel, RoundedCornerShape(4.dp))
            .retroClick("Cast ${spell.title}", onClick = onCast)
            .drawWithContent {
                // The effect starts at the tile and runs along the row, under the words.
                val edge = 2.dp.toPx()
                if (step != null) clipRect(edge, edge, size.width - edge, size.height - edge) { blocks(ROW_PADDING + TILE / 2) { alongRow(spell, step, on) } }
                drawContent()
                if (step != null) clipRect(edge, edge, size.width - edge, size.height - edge) { blocks(ROW_PADDING + TILE / 2) { overTile(spell, step, on) } }
            }
            .padding(horizontal = ROW_PADDING, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .background(tile, RoundedCornerShape(3.dp))
                .border(2.dp, lerp(tile, Color.White, 0.35f), RoundedCornerShape(3.dp))
                .padding(2.dp)
                // Only the handset may jump out of its tile.
                .then(if (spell == Spell.SUMMON) Modifier else Modifier.clipToBounds()),
        ) {
            val (x, y) = step?.let { sway(spell, it) } ?: (0 to 0)
            val swayed = Modifier.offset { IntOffset(x * 2.dp.roundToPx(), y * 2.dp.roundToPx()) }.size(TILE - 4.dp)
            if (spell == Spell.SUMMON) {
                SpriteImage(Sprites.phone, Modifier.size(TILE - 4.dp))
                SpriteImage(Sprites.handset, swayed)
            } else {
                SpriteImage(spellSprite(spell, lit), swayed)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(spell.title, Retro.label(11.sp, Retro.Gold))
            Txt(spell.description, Retro.body(20.sp, Retro.Mist))
        }
        if (spell == Spell.LIGHT) {
            Txt(if (torchOn) "ON" else "OFF", Retro.label(9.sp, if (torchOn) Retro.Gold else Retro.Mist))
        }
    }
}

private val ROW_PADDING = 10.dp
private val TILE = 44.dp

/** Half a tile, in blocks. */
private const val HALF = 11

/** How far the picture itself is moved, in blocks: the clock shakes, and the handset jumps off its telephone at each ring. */
private fun sway(spell: Spell, step: Int): Pair<Int, Int> = when (spell) {
    Spell.ALARM -> listOf(-1, 1, -1, 1, -1, 1, -1, 0)[step] to listOf(0, -1, 0, -1, 0, 0, 0, 0)[step]
    Spell.SUMMON -> listOf(-1, 1, -1, 0, 1, -1, 1, 0)[step] to listOf(-2, -3, -3, 0, -2, -3, -3, -1)[step]
    else -> 0 to 0
}

/** Draws in blocks of 2dp, a sprite's pixels, counted from the middle of the tile towards the [end] of the row. */
private class Blocks(private val scope: DrawScope, private val middle: Float, private val top: Float, private val px: Float) {
    val end = ((scope.size.width - middle) / px).toInt()

    /** On a phone that reads from the right, the tile is at the right too. */
    private val mirrored = scope.layoutDirection == LayoutDirection.Rtl

    fun box(x: Int, y: Int, width: Int, height: Int, color: Color) {
        val left = if (mirrored) scope.size.width - middle - (x + width) * px else middle + x * px
        scope.drawRect(color, Offset(left, top + y * px), Size(width * px, height * px))
    }

    fun dot(x: Int, y: Int, color: Color) = box(x, y, 1, 1, color)

    /** A part of a circle, one block wide. The degrees run clockwise, from 0 at the right. */
    fun arc(x: Int, y: Int, radius: Int, from: Int, to: Int, color: Color) {
        val seen = HashSet<Pair<Int, Int>>()
        for (degree in from..to step if (radius < 28) 2 else 1) {
            val a = degree * PI / 180
            val at = (x + cos(a) * radius).roundToInt() to (y + sin(a) * radius).roundToInt()
            if (seen.add(at)) dot(at.first, at.second, color)
        }
    }
}

private fun DrawScope.blocks(middle: Dp, draw: Blocks.() -> Unit) =
    Blocks(this, middle.toPx(), size.height / 2, 2.dp.toPx()).draw()

private val GLOW = Color(0xFFFFF8D0)
private val AMBER = Color(0xFFB08A18)

/** SUMMON's call: its head, and what it leaves behind. */
private val CALL = listOf(Color(0xFFA0F0A8), Retro.Green, Color(0xFF1F7A3C))

/** It is at the end of the row after this many steps. */
private const val CALL_STEPS = 6

private fun Blocks.alongRow(spell: Spell, step: Int, on: Boolean) = when (spell) {
    Spell.LIGHT -> {
        // Rays fly out of the tile when it lights up, and are drawn back in when it goes out.
        val at = if (on) step else SPELL_STEPS - 1 - step
        val near = listOf(6, 7, 9, 12, 16, 24, 36, 50)[at]
        val far = near + listOf(6, 10, 15, 20, 24, 24, 20, 14)[at]
        for (ray in 0 until 48) {
            // The odd ones fill the gaps that open further out, and every other ray is shorter.
            if (ray % 2 == 1 && near < 20) continue
            val a = ray * PI / 24
            val end = if (ray % 4 == 0) far else (near + far) / 2
            for (r in near..end) {
                val color = when {
                    !on -> AMBER
                    at < 4 -> GLOW
                    at < 5 -> Retro.Gold
                    else -> AMBER
                }
                dot((cos(a) * r).roundToInt(), (sin(a) * r).roundToInt(), color)
            }
        }
    }
    Spell.SCRY -> for (ring in 0..2) {
        // Three rings, one after the other.
        val age = step - ring * 2
        if (age >= 0) arc(0, 0, 12 + age * 7, 0, 360, listOf(Color(0xFFD8A8F8), Color(0xFFA868E8), Color(0xFF7840C0))[(age / 2).coerceAtMost(2)])
    }
    Spell.SUMMON -> {
        // The call runs along the row as a wave. Each step goes on where the last one ended, which stays behind as its tail.
        val far = end - 12
        fun reached(step: Int) = HALF + 1 + (far - HALF - 1) * step.coerceIn(0, CALL_STEPS) / CALL_STEPS
        for (age in 2 downTo 0) for (x in reached(step - age) until reached(step - age + 1)) {
            box(x, (sin((x - HALF) / 5.0) * 4).roundToInt() - 1, 1, if (age == 2) 1 else 2, CALL[age])
        }
        // Where it arrives, sparks fly.
        val spark = step - CALL_STEPS
        for (ray in 0 until if (spark >= 0) 8 else 0) {
            val a = ray * PI / 4
            for (r in spark * 3 + 2..spark * 4 + 4) dot(far + (cos(a) * r).roundToInt(), (sin(a) * r).roundToInt(), if (spark == 0) GLOW else CALL[spark])
        }
    }
    Spell.ALARM -> {
        // Outside the tile the ringing goes on, on both sides.
        val far = step % 3
        val color = if (step % 2 == 0) Retro.Gold else Retro.Red
        arc(0, 0, 14 + far * 3, -42, 42, color)
        arc(0, 0, 14 + far * 3, 138, 222, color)
    }
    Spell.SNAP -> if (step == 2) box(-HALF - 4, -40, 400, 80, Color(0xFF586078)) else Unit
}

private fun Blocks.overTile(spell: Spell, step: Int, on: Boolean) = when (spell) {
    Spell.LIGHT -> if (on && step < 2) {
        // The tile itself flares up first.
        val r = 10 - step * 3
        for (y in -r until r) for (x in -r until r) if ((x + y) % 2 == 0) dot(x, y, GLOW)
        Unit
    } else {
        Unit
    }
    Spell.ALARM -> {
        // Small arcs that jump off the two bells, by turns.
        val far = step % 2
        arc(-6, -7, 5 + far * 2, 190, 260, Retro.Gold)
        arc(5, -7, 5 + far * 2, 280, 350, Retro.Gold)
    }
    Spell.SNAP -> {
        when (step) {
            0, 1, 3 -> {
                // The shutter: two halves that meet in the middle.
                val shut = if (step == 1) 10 else 5
                box(-HALF + 1, -HALF + 1, 20, shut, Retro.Ink)
                box(-HALF + 1, HALF - 1 - shut, 20, shut, Retro.Ink)
                box(-HALF + 1, -HALF + shut, 20, 1, Retro.Slate)
                box(-HALF + 1, HALF - 1 - shut, 20, 1, Retro.Slate)
            }
            2 -> box(-HALF, -HALF, 2 * HALF, 2 * HALF, Retro.White)
            else -> {
                // The picture is taken: corner marks close in on it.
                val out = listOf(3, 1, 0, 0)[step - 4]
                val color = if (step < 7) Retro.White else Retro.Steel
                val from = -HALF - out
                val to = HALF + out
                for (x in listOf(from, to - 5)) for (y in listOf(from, to - 1)) box(x, y, 5, 1, color)
                for (x in listOf(from, to - 1)) for (y in listOf(from, to - 5)) box(x, y, 1, 5, color)
            }
        }
    }
    Spell.SCRY -> for (mote in 0 until 5) {
        // Motes that circle the ball, each with a tail.
        for (tail in 0..2) {
            val a = (mote * 72 + step * 24 - tail * 12) * PI / 180
            dot((cos(a) * 9).roundToInt(), (sin(a) * 9).roundToInt() - 1, listOf(Retro.White, Color(0xFFD8A8F8), Color(0xFFA868E8))[tail])
        }
    }
    Spell.SUMMON -> if (step != 3 && step != 7) {
        // Ringing off both ends of the handset, while it is up.
        val far = step % 2 * 2
        arc(-7, -7, 6 + far, 145, 215, CALL[0])
        arc(6, -7, 6 + far, -35, 35, CALL[0])
    } else {
        Unit
    }
}
