package com.pocketquest.launcher.keyboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the board tells the keyboard. */
interface KeyTaps {
    /** A finger came down on [key]: time for its sound. */
    fun touched(key: Key)

    /** Do what a key does. False when nobody listens any more, so that nothing repeats. */
    fun press(press: Press): Boolean

    /** The language key was held. */
    fun pickKeyboard()
}

/** A [key] and its share of the board, in screen pixels. The shares touch, so there are no gaps to miss into. */
class Spot(val key: Key, val rect: Rect) {
    /** Read only while drawing, so that a tap lays nothing out again. */
    var pressed by mutableStateOf(false)
        internal set
}

/** Where the keys of a page are, and the [extras] around them: the tabs of the emoji and PASTE. */
class KeyGrid(
    rows: List<List<Key>>,
    width: Float,
    private val left: Float,
    private val top: Float,
    private val rowHeight: Float,
    private val extras: List<Spot> = emptyList(),
) {
    private val lines: List<List<Spot>> = run {
        val columns = rows.maxOf { row -> row.sumOf { it.width.toDouble() } }.toFloat()
        val column = width / columns
        rows.mapIndexed { y, row ->
            var x = left + (columns - row.sumOf { it.width.toDouble() }.toFloat()) / 2 * column
            row.map { key ->
                Spot(key, Rect(x, top + y * rowHeight, x + key.width * column, top + (y + 1) * rowHeight)).also { x += key.width * column }
            }
        }
    }
    val spots: List<Spot> = lines.flatten() + extras

    /** The key at [place], or the nearest in its row; none well above the keys. */
    fun at(place: Offset): Spot? {
        extras.firstOrNull { it.rect.contains(place) }?.let { return it }
        if (place.y < top - rowHeight / 4) return null
        val line = lines[floor((place.y - top) / rowHeight).toInt().coerceIn(lines.indices)]
        return line.firstOrNull { place.x < it.rect.right } ?: line.last()
    }
}

/** The open choices of a held key: a row of [columns], or two, the first choice above the finger. */
class Hold(val spot: Spot, private val from: Offset) {
    val choices = spot.key.holds
    val columns = if (choices.size <= MOST_IN_ROW) choices.size else ceil(choices.size / 2f).toInt()
    var picked by mutableIntStateOf(0)
        private set

    /** On the right half of the board they run to the left, so they fit. */
    fun runsLeft(boardWidth: Float) = spot.rect.center.x > boardWidth / 2

    fun follow(to: Offset, cell: Float, boardWidth: Float) {
        val along = ((to.x - from.x) / cell).roundToInt() * if (runsLeft(boardWidth)) -1 else 1
        val up = ((from.y - to.y) / cell).roundToInt()
        val row = up.coerceIn(0, (choices.size - 1) / columns)
        picked = (row * columns + along.coerceIn(0, columns - 1)).coerceAtMost(choices.lastIndex)
    }

    companion object {
        const val MOST_IN_ROW = 6
    }
}

/**
 * Turns fingers into keys. Quick typing overlaps: the next finger is often down before the last one is up.
 * So the board is one touch surface, and a second finger types the first one's key at once.
 */
class BoardTouch(private val scope: CoroutineScope, private val taps: KeyTaps, private val slack: Float, private val cell: Float) {
    private class Finger(var spot: Spot, val from: Offset) {
        var job: Job? = null

        /** Its key has done its work; the finger only has to leave. */
        var done = false
    }

    private val fingers = LinkedHashMap<Long, Finger>()

    /** The key to show big, while a finger is on it. */
    var bubble by mutableStateOf<Spot?>(null)
        private set
    var hold by mutableStateOf<Hold?>(null)
        private set

    fun down(id: Long, at: Offset, grid: KeyGrid) {
        fingers.values.toList().forEach(::finish)
        val spot = grid.at(at) ?: return
        val finger = Finger(spot, at)
        fingers[id] = finger
        taps.touched(spot.key)
        light(finger, at)
    }

    /** The finger is on its key: show it, and wait for a hold. */
    private fun light(finger: Finger, at: Offset) {
        val spot = finger.spot
        spot.pressed = true
        bubble = spot.takeIf { it.key.press is Press.Type }
        finger.job?.cancel()
        finger.job = when (spot.key.press) {
            Press.Shift -> {
                finger.done = true
                taps.press(Press.Shift)
                null
            }
            Press.Delete -> {
                finger.done = true
                taps.press(Press.Delete)
                scope.launch {
                    delay(REPEAT_AFTER_MILLIS)
                    while (taps.press(Press.Delete)) delay(REPEAT_MILLIS)
                }
            }
            Press.Language -> scope.launch {
                delay(HOLD_MILLIS)
                finger.done = true
                taps.pickKeyboard()
            }
            is Press.Type -> if (spot.key.holds.isEmpty()) null else scope.launch {
                delay(HOLD_MILLIS)
                bubble = null
                hold = Hold(spot, at)
            }
            else -> null
        }
    }

    fun move(id: Long, to: Offset, grid: KeyGrid, boardWidth: Float) {
        val finger = fingers[id] ?: return
        val open = hold
        if (open != null && open.spot === finger.spot) {
            open.follow(to, cell, boardWidth)
            return
        }
        if (finger.spot.rect.inflate(slack).contains(to)) return
        when (finger.spot.key.press) {
            // The finger landed beside the key it meant, and slides over.
            is Press.Type -> if (!finger.done) {
                val next = grid.at(to)?.takeIf { it.key.press is Press.Type } ?: return
                if (next === finger.spot) return
                finger.spot.pressed = false
                finger.spot = next
                light(finger, to)
            }
            // Sliding off any other key takes it back.
            else -> {
                finger.done = true
                rest(finger)
            }
        }
    }

    fun up(id: Long) {
        val finger = fingers.remove(id) ?: return
        finish(finger)
        rest(finger)
    }

    /** Android took the fingers away: they type nothing. */
    fun cancel() {
        fingers.values.forEach(::rest)
        fingers.clear()
        hold = null
        bubble = null
    }

    private fun finish(finger: Finger) {
        finger.job?.cancel()
        if (finger.done) return
        finger.done = true
        val open = hold?.takeIf { it.spot === finger.spot }
        if (open != null) {
            hold = null
            taps.press(Press.Type(open.choices[open.picked].text))
        } else {
            taps.press(finger.spot.key.press)
        }
    }

    private fun rest(finger: Finger) {
        finger.job?.cancel()
        val spot = finger.spot
        scope.launch {
            // A quick tap would be over before anyone could see it.
            delay(SEEN_MILLIS)
            if (fingers.values.any { it.spot === spot }) return@launch
            spot.pressed = false
            if (bubble === spot) bubble = null
        }
    }

    companion object {
        const val HOLD_MILLIS = 350L
        const val REPEAT_AFTER_MILLIS = 400L
        const val REPEAT_MILLIS = 50L
        private const val SEEN_MILLIS = 60L
    }
}
