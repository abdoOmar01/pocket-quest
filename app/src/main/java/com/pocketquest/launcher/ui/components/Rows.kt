package com.pocketquest.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.pocketquest.launcher.ui.theme.Retro
import kotlin.math.max
import kotlin.math.roundToInt

/** Between buttons, side by side and one below the other. */
val BUTTON_GAP = 4.dp

/**
 * A row on the grid of five columns that ITEMS' buttons stand in, so that rows below each other line up.
 * Each child is as many columns wide as [spans] says.
 */
@Composable
fun FiveColumns(vararg spans: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { children, constraints ->
        val width = constraints.maxWidth
        val gap = BUTTON_GAP.roundToPx()
        fun edge(column: Int) = ((width + gap) * column / 5f).roundToInt()
        var column = 0
        val placed = children.mapIndexed { i, child ->
            val from = edge(column)
            column += spans[i]
            from to child.measure(Constraints.fixedWidth(edge(column) - gap - from))
        }
        val height = placed.maxOf { it.second.height }
        layout(width, height) { placed.forEach { (x, child) -> child.placeRelative(x, (height - child.height) / 2) } }
    }
}

/**
 * Buttons on as many lines as they need. The room left over on a line is shared out among its buttons, so that every
 * line reaches both edges. Inside something that scrolls sideways there is one line, at least as wide as what shows of it.
 */
@Composable
fun FilledRows(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { children, constraints ->
        val gap = BUTTON_GAP.roundToPx()
        val scrolls = !constraints.hasBoundedWidth
        val seen = if (scrolls) constraints.minWidth else constraints.maxWidth
        val natural = children.map { it.maxIntrinsicWidth(Constraints.Infinity).let { w -> if (scrolls) w else w.coerceAtMost(seen) } }
        val lines = mutableListOf<List<Int>>()
        var line = emptyList<Int>()
        fun wide(line: List<Int>) = line.sumOf { natural[it] } + gap * (line.size - 1)
        for (i in children.indices) {
            if (!scrolls && line.isNotEmpty() && wide(line + i) > seen) {
                lines += line
                line = emptyList()
            }
            line = line + i
        }
        if (line.isNotEmpty()) lines += line

        val x = IntArray(children.size)
        val y = IntArray(children.size)
        var top = 0
        var right = 0
        val placed = arrayOfNulls<Placeable>(children.size)
        for (buttons in lines) {
            val spare = max(0, seen - wide(buttons))
            var left = 0
            buttons.forEachIndexed { n, i ->
                // Whole pixels, shared so that they add up.
                val more = spare * (n + 1) / buttons.size - spare * n / buttons.size
                x[i] = left
                y[i] = top
                placed[i] = children[i].measure(Constraints.fixedWidth(natural[i] + more))
                left += natural[i] + more + gap
            }
            top += buttons.maxOf { placed[it]!!.height } + gap
            right = max(right, left - gap)
        }
        layout(if (scrolls) right else seen, max(0, top - gap)) {
            placed.forEachIndexed { i, button -> button!!.placeRelative(x[i], y[i]) }
        }
    }
}

/** One line of [FilledRows], which scrolls once its buttons need more room than there is. A small arrow shows where there is more. */
@Composable
fun FilledLine(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    FilledRows(
        modifier
            .drawWithContent {
                drawContent()
                if (scroll.canScrollBackward) sideArrow(left = true)
                if (scroll.canScrollForward) sideArrow(left = false)
            }
            .horizontalScroll(scroll),
        content,
    )
}

/** Three blocks wide, to fit in the room between a button's frame and its text. */
private fun DrawScope.sideArrow(left: Boolean) {
    val px = 2.dp.toPx()
    val middle = (size.height / px / 2).roundToInt()
    fun column(n: Int, half: Int, color: Color) {
        val x = if (left) n * px else size.width - (n + 1) * px
        drawRect(color, Offset(x, (middle - half) * px), Size(px, 2 * half * px))
    }
    for (n in 0..3) column(n, n + 2, Retro.Ink)
    for (n in 0..2) column(n, n + 1, Retro.Gold)
}

/** Scrolls to this while it is [chosen], also when the room around it changes. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.keptInView(chosen: Boolean): Modifier {
    val view = remember { BringIntoViewRequester() }
    if (chosen) {
        LaunchedEffect(Unit) {
            // The row has its size, and can scroll, only after the first frame.
            withFrameNanos { }
            view.bringIntoView()
        }
    }
    return bringIntoViewRequester(view)
}
