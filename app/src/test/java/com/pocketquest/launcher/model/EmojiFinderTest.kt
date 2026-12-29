package com.pocketquest.launcher.model

import com.pocketquest.launcher.keyboard.Emoji
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs with Android's own regular expressions, which differ a little from Java's. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EmojiFinderTest {
    private fun found(text: String) = EmojiFinder.find(text).map { text.substring(it) }

    @Test fun `every emoji of the keyboard is found whole, in every skin color`() {
        for (key in Emoji.sheets.flatMap { it.rows }.flatten()) {
            for (text in listOf(key.label) + key.holds.map { it.text }) assertEquals(listOf(text), found("a${text}b"))
        }
    }

    @Test fun `joined ones, flags and keycaps are one`() {
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        val heart = "\u2764\uFE0F\u200D\uD83D\uDD25"
        val doctor = "\uD83D\uDC69\uD83C\uDFFD\u200D\u2695\uFE0F"
        val flags = listOf("\uD83C\uDDEA\uD83C\uDDEC", "\uD83C\uDDF5\uD83C\uDDF8")
        val scotland = "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC73\uDB40\uDC63\uDB40\uDC74\uDB40\uDC7F"
        val keycap = "1\uFE0F\u20E3"
        assertEquals(listOf(family, heart, doctor) + flags + scotland + keycap, found("hi $family$heart $doctor${flags.joinToString("")}$scotland 2$keycap"))
    }

    @Test fun `plain text and signs are left alone`() {
        for (text in listOf("", "Call 911 #1 *", "\u00A9 2026 \u2122", "a \u2192 b \u2713", "\u2764", "\u2615\uFE0E", "\u0645\u0631\u062D\u0628\u0627", "\u4F60\u597D")) {
            assertEquals(text, emptyList<String>(), found(text))
        }
        assertEquals(listOf("\uD83D\uDE00"), found("\u0645\u0631\u062D\u0628\u0627 \uD83D\uDE00"))
    }

    @Test fun `cut leaves no half behind`() {
        val text = "ab\uD83D\uDC4D\uD83C\uDFFDc"
        assertEquals(listOf("", "a", "ab", "ab", "ab", "ab", text.dropLast(1), text, text), (0..8).map { EmojiFinder.cut(text, it) })
        // Other letters outside the first 65,536 are not cut either.
        assertEquals("", EmojiFinder.cut("\uD835\uDD04b", 1))
    }
}
