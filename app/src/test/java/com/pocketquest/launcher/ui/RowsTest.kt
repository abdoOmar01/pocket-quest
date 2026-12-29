package com.pocketquest.launcher.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.pocketquest.launcher.model.Letter
import com.pocketquest.launcher.model.LetterAction
import com.pocketquest.launcher.model.Menu
import com.pocketquest.launcher.model.Pouch
import com.pocketquest.launcher.model.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** That the buttons stand in line: see `Rows.kt`. */
class RowsTest : ScreenCase() {
    private val names = listOf("GAMES", "TRAVEL", "WORK STUFF", "PHOTOS", "MUSIC", "READING")
    private fun bag(pouches: Int, open: Int? = null) = base.copy(menu = Menu.ITEMS, pouches = names.take(pouches).mapIndexed { i, n -> Pouch(i + 1, n, emptySet()) }, openPouch = open)

    private fun at(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot
    private fun text(text: String) = at(rule.onNodeWithText(text))

    private fun assertAbove(what: String, upper: Rect, lower: Rect) =
        assertEquals("$what: left, right, height", Triple(lower.left, lower.right, lower.height), Triple(upper.left, upper.right, upper.height))

    @Test fun pouchToolsStandAboveInfoAndDrop() {
        show(bag(2, open = 2))
        assertAbove("+ NEW", text("+ NEW"), text("INFO"))
        assertAbove("EDIT", text("EDIT"), text("DROP"))
        assertEquals(text("USE").left, text("ALL").left)
        assertEquals("the pouches reach up to + NEW", text("HIDE").right, text("TRAVEL").right)
    }

    @Test fun withoutAnOpenPouchNewIsLast() {
        show(bag(2))
        assertAbove("+ NEW", text("+ NEW"), text("DROP"))
        assertEquals(text("INFO").right, text("TRAVEL").right)
    }

    @Test fun withoutPouchesNewFillsTheRow() {
        show(bag(0))
        assertEquals(text("USE").left to text("DROP").right, text("+ NEW POUCH").let { it.left to it.right })
    }

    @Test fun theOpenPouchIsInViewAmongMany() {
        show(bag(6, open = 6))
        rule.onNodeWithText("READING").assertIsDisplayed()
        assertTrue(text("READING").right <= text("+ NEW").left)
        assertAbove("+ NEW", text("+ NEW"), text("INFO"))
        snap("91-pouches-many")
    }

    @Test fun editingKeepsTheColumns() {
        show(bag(2, open = 2).copy(editingPouch = true))
        assertAbove("DONE", text("DONE"), text("INFO"))
        assertAbove("DELETE", text("DELETE"), text("DROP"))
    }

    @Test fun theLongPressWindowKeepsTheColumns() {
        show(bag(2).copy(menu = null, actionTarget = base.apps[3], choosingPouch = true))
        assertAbove("+ NEW", text("+ NEW"), text("DROP"))
        assertEquals(text("USE").left, text("GAMES").left)
        assertEquals(text("INFO").right, text("TRAVEL").right)
    }

    private fun lettersWith(vararg actions: String): UiState {
        val letter = Letter(key = "chat", packageName = "messages", userSerial = 0, appName = "Messages", postedMillis = 0, title = "Ana", text = "Lunch?", preview = "Lunch?", actions = actions.mapIndexed { i, a -> LetterAction(i, a) }, canOpen = true, canReply = true)
        return base.copy(menu = Menu.LETTERS, letters = listOf(letter), letterCursor = "chat")
    }

    private fun assertEveryLineReachesBothEdges(names: List<String>): Int {
        val all = names.map { text(it) }
        val lines = all.groupBy { it.top }.values
        val left = all.minOf { it.left }
        val right = all.maxOf { it.right }
        for (line in lines) {
            assertEquals("starts at the left", left, line.minOf { it.left })
            assertEquals("ends at the right", right, line.maxOf { it.right })
            line.sortedBy { it.left }.zipWithNext { a, b -> assertEquals("one gap", 8f, b.left - a.right) }
        }
        return lines.size
    }

    @Test fun letterButtonsFillTheirLines() {
        show(lettersWith("Mark as read"))
        assertEquals(1, assertEveryLineReachesBothEdges(listOf("OPEN", "REPLY", "MARK AS READ", "DISMISS")))
    }

    @Test fun manyLetterButtonsFillEveryLine() {
        show(lettersWith("Mark as read", "Mute for one hour", "Archive"))
        assertEquals(2, assertEveryLineReachesBothEdges(listOf("OPEN", "REPLY", "MARK AS READ", "MUTE FOR ONE HOUR", "ARCHIVE", "DISMISS")))
        snap("92-letters-many-buttons")
    }

    @Test fun oneVeryLongButtonStaysInside() {
        show(lettersWith("Remind me about this tomorrow morning at nine"))
        assertTrue(assertEveryLineReachesBothEdges(listOf("OPEN", "REPLY", "REMIND ME ABOUT THIS TOMORROW MORNING AT NINE", "DISMISS")) >= 2)
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun largeTextKeepsTheColumns() {
        RuntimeEnvironment.setFontScale(1.3f)
        show(bag(3, open = 3))
        assertAbove("+ NEW", text("+ NEW"), text("INFO"))
        assertAbove("EDIT", text("EDIT"), text("DROP"))
        rule.onNodeWithText("WORK STUFF").assertIsDisplayed()
        snap("93-pouches-large-text")
    }

    @Test @Config(qualifiers = "w844dp-h390dp-land-xhdpi") fun pouchesOnItsSide() {
        show(bag(6, open = 4))
        rule.onNodeWithText("PHOTOS").assertIsDisplayed()
        snap("94-pouches-landscape")
    }
}
