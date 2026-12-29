package com.pocketquest.launcher.ui

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.pocketquest.launcher.ui.home.besideFinger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where the commands go for a finger that holds the sky. */
class BesideFingerTest {
    private val upright = IntRect(10, 30, 380, 810)
    private val onItsSide = IntRect(40, 10, 800, 370)
    private val list = IntSize(200, 300)

    private fun at(x: Int, y: Int, room: IntRect = upright, window: IntSize = list) = besideFinger(IntOffset(x, y), window, room, 24)

    @Test fun `low on the screen they go above the finger, in line with it`() = assertEquals(IntOffset(95, 376), at(195, 700))

    @Test fun `high on the screen they go below it`() = assertEquals(IntOffset(95, 124), at(195, 100))

    @Test fun `near a side they stay on the screen`() {
        assertEquals(IntOffset(10, 376), at(15, 700))
        assertEquals(IntOffset(180, 376), at(375, 700))
    }

    @Test fun `with no room above or below they go beside it, where there is more room`() {
        assertEquals(IntOffset(224, 50), at(200, 200, onItsSide))
        assertEquals(IntOffset(476, 50), at(700, 200, onItsSide))
    }

    @Test fun `under the bars at an edge they stay clear of them`() = assertEquals(IntOffset(95, 510), at(195, 840))

    @Test fun `every place on the screen keeps all of them on it`() {
        for (room in listOf(upright, onItsSide)) for (x in 0..850 step 25) for (y in 0..850 step 25) {
            val p = at(x, y, room)
            assertTrue("$x, $y: $p", p.x >= room.left && p.y >= room.top && p.x + list.width <= room.right && p.y + list.height <= room.bottom)
        }
    }

    @Test fun `a list bigger than its room starts at the top left`() {
        assertEquals(IntOffset(10, 30), at(195, 400, window = IntSize(500, 900)))
    }
}
