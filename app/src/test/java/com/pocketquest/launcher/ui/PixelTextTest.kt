package com.pocketquest.launcher.ui

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.pocketquest.launcher.model.Letter
import com.pocketquest.launcher.model.Menu
import com.pocketquest.launcher.model.Pouch
import com.pocketquest.launcher.model.Reply
import com.pocketquest.launcher.model.UiEvent
import com.pocketquest.launcher.pixel.EmojiArt
import com.pocketquest.launcher.pixel.PixelArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Emoji in the launcher's own text and text fields, in pixels like those on the keyboard. */
class PixelTextTest : ScreenCase() {
    private val mail = listOf(
        Letter("chat", "com.example.messages", 0, "messages", "Ana", "", System.currentTimeMillis() - 245_000).copy(canReply = true),
        Letter("mail", "com.example.mail", 0, "mail", "Your parcel", "It arrives tomorrow.", System.currentTimeMillis() - 2_300_000),
    )
    private val letters = base.copy(menu = Menu.LETTERS, letters = mail)
    private val pouched = base.copy(menu = Menu.ITEMS, pouches = listOf(Pouch(1, "GAMES", setOf("app.Clock")), Pouch(2, "TRAVEL", setOf("app.Maps"))))

    private fun drawn(vararg emoji: String) {
        rule.waitUntil(20_000) { emoji.all { EmojiArt.ready(it, pixel = true) != null } }
        rule.waitForIdle()
    }

    private val rimOfAFace = PixelArt.rim(0xFFF8D030.toInt())

    @Test fun emojiInLetters() {
        val smiling = mail.toMutableList().also {
            it[0] = it[0].copy(title = "Ana \uD83D\uDE00", text = "Lunch? \uD83C\uDF55\uD83D\uDC4D\uD83C\uDFFD See you \u2764\uFE0F\nThe place by the river \uD83D\uDE0E has a table at one \uD83C\uDF89\uD83C\uDF89")
            it[1] = it[1].copy(title = "A very long line that will not fit in here \uD83D\uDE00")
        }
        show(letters.copy(letters = smiling, letterCursor = "chat", settings = noCrt))
        drawn("\uD83D\uDE00", "\uD83C\uDF55", "\uD83D\uDC4D\uD83C\uDFFD", "\u2764\uFE0F", "\uD83D\uDE0E", "\uD83C\uDF89")
        snap("64-letters-emoji")
        val name = rule.onNodeWithText("Ana \uD83D\uDE00")
        assertTrue(rimOfAFace in colorsIn(name))
        // What the ellipsis stands for is not drawn.
        assertFalse(rimOfAFace in colorsIn(rule.onNodeWithText("A very long line", substring = true)))
    }

    @Test fun emojiStayThePhonesOwnWithOriginalIcons() {
        show(letters.copy(letters = mail.map { it.copy(title = "\uD83D\uDE00") }, settings = noCrt.copy(pixelIcons = false)))
        rule.waitForIdle()
        snap("65-letters-emoji-original")
        assertFalse(rimOfAFace in colorsIn(rule.onAllNodesWithText("\uD83D\uDE00")[0]))
    }

    @Test fun emojiWhileSearching() {
        val now = typing(base.copy(menu = Menu.ITEMS, settings = noCrt)) { s, e -> if (e is UiEvent.Query) s.copy(query = e.text) else s }
        val field = rule.onNodeWithContentDescription("Find item")
        field.performTextInput("\uD83D\uDE00 \u0645\u0631\u062D\u0628\u0627 ma")
        drawn("\uD83D\uDE00")
        assertEquals("\uD83D\uDE00 \u0645\u0631\u062D\u0628\u0627 ma", now().query)
        assertTrue(rimOfAFace in colorsIn(field))
        snap("66-search-emoji")
        // So long that it scrolls: the face at the start leaves, one at the end comes into view.
        field.performTextInput("something that is much too long to fit in there")
        rule.waitForIdle()
        snap("66-search-emoji-gone")
        assertFalse(rimOfAFace in colorsIn(field))
        field.performTextInput("\uD83D\uDE00")
        rule.waitForIdle()
        assertTrue(rimOfAFace in colorsIn(field))
        snap("66-search-emoji-long")
        field.performImeAction()
        assertEquals(UiEvent.UseTopResult, events.last())
    }

    @Test fun aFieldFollowsItsValue() {
        val now = typing(base.copy(menu = Menu.ITEMS, query = "maps")) { s, e -> if (e is UiEvent.Query) s.copy(query = if (e.text.length > 6) "" else e.text) else s }
        val field = rule.onNodeWithContentDescription("Find item")
        field.assertTextEquals("maps")
        field.performTextInput("123") // cleared from outside
        rule.waitForIdle()
        assertEquals("", now().query)
        rule.onNodeWithText("type a name").assertExists()
        field.performTextInput("ca")
        rule.waitForIdle()
        assertEquals("ca", now().query)
    }

    @Test fun emojiInAPouchName() {
        val now = typing(pouched.copy(openPouch = 2, editingPouch = true, settings = noCrt)) { s, e ->
            if (e is UiEvent.RenamePouch) s.copy(pouches = s.pouches.map { if (it.id == e.id) it.copy(name = e.name) else it }) else s
        }
        val field = rule.onNodeWithContentDescription("Pouch name")
        field.performTextReplacement("12345678901\uD83D\uDE00")
        rule.waitForIdle()
        assertEquals("no half emoji", "12345678901", now().pouches.first { it.id == 2 }.name)
        field.performTextReplacement("FUN \uD83D\uDE00")
        drawn("\uD83D\uDE00")
        field.performImeAction()
        assertEquals(UiEvent.ToggleEditPouch, events.last())
        assertTrue(rimOfAFace in colorsIn(field))
        snap("67-pouch-emoji")
    }

    @Test fun emojiInAReply() {
        val now = typing(letters.copy(reply = Reply("chat"), settings = noCrt)) { s, e -> if (e is UiEvent.EditReply) s.copy(reply = s.reply?.copy(draft = e.text)) else s }
        val field = rule.onNodeWithContentDescription("Reply")
        field.performTextInput("Yes!\nOn my way\nwith cake\nand more \uD83D\uDE00")
        drawn("\uD83D\uDE00")
        assertTrue(rimOfAFace in colorsIn(field))
        // It scrolled to the last line.
        snap("68-reply-emoji")
        assertEquals("Yes!\nOn my way\nwith cake\nand more \uD83D\uDE00", now().reply?.draft)
    }
}
